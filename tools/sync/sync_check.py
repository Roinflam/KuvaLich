#!/usr/bin/env python3
"""列出 1.20.1 在同步点之后改过、1.12.2 对应文件还没跟着动的文件。

用法：
  python tools/sync/sync_check.py --old <1.20.1 工作树> [--old-ref HEAD] [--new <1.12.2 工作树>] [--new-ref HEAD]
                                  [--since <提交>] [--data <MAP.csv 所在目录>] [--sync SYNC.md] [--diff DIFF.md] [-v]

同步点默认从 SYNC.md 里「1.12.2 已同步到 1.20.1 的 `<提交>`」那一行读。只看 1.20.1 的 common/、forge/。
1.20.1 的路径按 MAP.csv 换成 1.12.2 的，逐个文件判断：
  逐字相同   两边内容现在已经一样就算带过了，不一样的用 pull_identical.py 覆盖
  同名改写   1.12.2 在那次 1.20.1 提交之后动过这个文件就算带过了（只看时间，内容要人核）
  生成的     列出生成脚本，重跑
  不带       MAP.csv 里标了不带的，只列不算问题
  MAP 里没有 1.20.1 新加的文件，按新类处理
1.12.2 的提交说明里写了「cherry picked from commit <完整提交号>」的，那个 1.20.1 提交整个算带过了。

输出：什么都没打印 = 没有要带的。退出码 0 = 没有，1 = 有。
--data、--sync、--diff 默认取主工作树的 docs-local/port-1.12.2/ 下的（不进仓库，分离工作树里没有）。
"""
import argparse
import csv
import os
import re
import subprocess
import sys

WATCHED = ("common/", "forge/")


def git(repo, *args, check=True):
    r = subprocess.run(["git", "-C", repo, *args], capture_output=True, text=True, encoding="utf-8")
    if check and r.returncode != 0:
        sys.exit(f"git {' '.join(args)} 失败（{repo}）：{r.stderr.strip()}")
    return r.stdout


def git_bytes(repo, *args):
    r = subprocess.run(["git", "-C", repo, *args], capture_output=True)
    return r.stdout if r.returncode == 0 else None


def main_worktree(repo):
    common = git(repo, "rev-parse", "--path-format=absolute", "--git-common-dir").strip()
    return os.path.dirname(common.rstrip("/\\"))


def load_map(path):
    by_old = {}
    with open(path, encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            old = row["1.20.1 文件"]
            if old:
                by_old[old] = (row["类"], row["1.12.2 文件"], row["说明"])
    return by_old


def read_sync_point(sync_md):
    if not os.path.exists(sync_md):
        return None
    with open(sync_md, encoding="utf-8") as f:
        for line in f:
            m = re.search(r"1\.12\.2 已同步到 1\.20\.1 的 `([^`]+)`", line)
            if m:
                return m.group(1)
    return None


def lf(data):
    # 两边都从仓库取，本来就是 LF；二进制里碰巧有 \r\n 也两边一起换，不影响比较
    return data.replace(b"\r\n", b"\n") if data is not None else None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--old", required=True, help="1.20.1 工作树")
    ap.add_argument("--old-ref", default="HEAD")
    ap.add_argument("--new", default=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))),
                    help="1.12.2 工作树，默认是本脚本所在的仓库")
    ap.add_argument("--new-ref", default="HEAD")
    ap.add_argument("--since", help="同步点，默认读 SYNC.md")
    ap.add_argument("--data", help="MAP.csv 所在目录")
    ap.add_argument("--sync")
    ap.add_argument("--diff")
    ap.add_argument("-v", action="store_true", help="另往 stderr 打汇总")
    a = ap.parse_args()
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8")

    docs = os.path.join(main_worktree(a.new), "docs-local", "port-1.12.2")
    data = a.data or os.path.join(docs, "data")
    sync_md = a.sync or os.path.join(docs, "SYNC.md")
    diff_md = a.diff or os.path.join(docs, "DIFF.md")
    since = a.since or read_sync_point(sync_md)
    if not since:
        sys.exit("没给 --since，SYNC.md 里也没找到同步点")
    by_old = load_map(os.path.join(data, "MAP.csv"))
    diff_text = open(diff_md, encoding="utf-8").read() if os.path.exists(diff_md) else ""

    old_head = git(a.old, "rev-parse", a.old_ref).strip()
    new_head = git(a.new, "rev-parse", a.new_ref).strip()
    since_sha = git(a.old, "rev-parse", since + "^{commit}").strip()
    commits = git(a.old, "rev-list", "--reverse", f"{since_sha}..{old_head}", "--", *WATCHED).split()

    picked = set(re.findall(r"cherry picked from commit ([0-9a-f]{40})", git(a.new, "log", "--format=%B", new_head)))
    # 1.20.1 路径 → 改过它的提交（按先后），整个带过的提交不算
    changed = {}
    for c in commits:
        if c in picked:
            continue
        for f in git(a.old, "show", "--name-only", "--format=", c).split():
            if f.startswith(WATCHED):
                changed.setdefault(f, []).append(c)

    touched_cache = {}

    def touched_since(date, path):
        key = (date, path)
        if key not in touched_cache:
            touched_cache[key] = bool(git(a.new, "log", "-1", f"--since={date}", "--format=%h", new_head, "--", path).strip())
        return touched_cache[key]

    todo, skipped = [], []
    for old_path in sorted(changed):
        shas = changed[old_path]
        last = shas[-1]
        date = git(a.old, "log", "-1", "--format=%cI", last).strip()
        who = " ".join(s[:8] for s in shas)
        kind, new_path, note = by_old.get(old_path, (None, None, None))
        old_blob = lf(git_bytes(a.old, "show", f"{old_head}:{old_path}"))
        if kind is None:
            state = "1.20.1 已删除" if old_blob is None else "1.20.1 新加的文件，MAP.csv 里没有"
            todo.append(f"  {old_path}  [{state}]  {who}")
            continue
        if kind == "只在一边有":
            skipped.append(f"  {old_path}  [{note or '不带'}]  {who}")
            continue
        new_blob = lf(git_bytes(a.new, "show", f"{new_head}:{new_path}"))
        if kind == "逐字相同":
            if old_blob is not None and old_blob == new_blob:
                continue
            state = "逐字相同类，内容已不同：pull_identical.py 覆盖"
        elif kind == "生成的":
            if touched_since(date, new_path):
                continue
            state = f"生成的，重跑 {note}"
        else:
            if touched_since(date, new_path):
                continue
            state = "同名改写，1.12.2 没动：三方合并"
        if new_blob is None:
            state += "；1.12.2 没有这个文件"
        base = os.path.splitext(os.path.basename(new_path))[0]
        if len(base) > 3 and base in diff_text:
            state += "；DIFF.md 提到了它，看一眼"
        todo.append(f"  {old_path} -> {new_path}  [{state}]  {who}")

    if todo:
        print(f"同步点 {since}（{since_sha[:8]}），1.20.1 {old_head[:8]}，1.12.2 {new_head[:8]}；要带的文件：")
        print("\n".join(todo))
    if skipped and a.v:
        print("标了不带的（只列）：\n" + "\n".join(skipped), file=sys.stderr)
    if a.v:
        print(f"同步点 {since_sha[:8]}；1.20.1 动过 common/forge 的提交 {len(commits)} 个（整个带过 "
              f"{len([c for c in commits if c in picked])} 个），涉及文件 {len(changed)} 个，要带 {len(todo)} 个，"
              f"不带 {len(skipped)} 个", file=sys.stderr)
    sys.exit(1 if todo else 0)


if __name__ == "__main__":
    main()
