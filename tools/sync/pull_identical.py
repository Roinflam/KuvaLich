#!/usr/bin/env python3
"""把「逐字相同」那类文件从 1.20.1 的某个提交直接覆盖到 1.12.2 工作树。

用法：
  python tools/sync/pull_identical.py <1.20.1 提交> [--new <1.12.2 工作树>] [--list identical.txt] [--dry-run]

清单 identical.txt 一行一个「1.12.2 路径<TAB>1.20.1 路径」，默认取主工作树 docs-local/port-1.12.2/data/ 下的。
1.20.1 的文件用 git show 取（仓库里存的是 LF），所以 1.12.2 工作树要和 1.20.1 在同一个仓库里或共享对象。
只写内容不同的文件，不 git add；1.20.1 那边已经删掉的文件只列出来，不删。
"""
import argparse
import os
import subprocess
import sys


def git(repo, *args):
    r = subprocess.run(["git", "-C", repo, *args], capture_output=True, text=True, encoding="utf-8")
    if r.returncode != 0:
        sys.exit(f"git {' '.join(args)} 失败（{repo}）：{r.stderr.strip()}")
    return r.stdout


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("commit", help="1.20.1 的提交")
    ap.add_argument("--new", default=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))),
                    help="1.12.2 工作树，默认是本脚本所在的仓库")
    ap.add_argument("--list", help="identical.txt")
    ap.add_argument("--dry-run", action="store_true", help="只列出会改哪些文件")
    a = ap.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")

    common = git(a.new, "rev-parse", "--path-format=absolute", "--git-common-dir").strip()
    lst = a.list or os.path.join(os.path.dirname(common.rstrip("/\\")), "docs-local", "port-1.12.2", "data", "identical.txt")
    sha = git(a.new, "rev-parse", a.commit + "^{commit}").strip()

    pairs = []
    with open(lst, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n")
            if line and not line.startswith("#"):
                new_path, old_path = line.split("\t")
                pairs.append((new_path, old_path))

    # 一次取全部 blob，逐个 git show 一千多个文件太慢
    req = "".join(f"{sha}:{old}\n" for _, old in pairs).encode("utf-8")
    out = subprocess.run(["git", "-C", a.new, "cat-file", "--batch"], input=req, capture_output=True, check=True).stdout
    pos = 0
    blobs = []
    for _ in pairs:
        nl = out.index(b"\n", pos)
        header = out[pos:nl].split()
        pos = nl + 1
        if header[-1] == b"missing":
            blobs.append(None)
            continue
        size = int(header[2])
        blobs.append(out[pos:pos + size])
        pos += size + 1

    written, gone = [], []
    for (new_path, old_path), data in zip(pairs, blobs):
        if data is None:
            gone.append(f"{new_path}（1.20.1 {old_path} 已不在）")
            continue
        dest = os.path.join(a.new, new_path)
        if os.path.exists(dest):
            with open(dest, "rb") as f:
                cur = f.read()
            # 二进制原样比；文本检出成 CRLF 的按 LF 比
            if cur == data or cur.replace(b"\r\n", b"\n") == data:
                continue
        written.append(new_path)
        if not a.dry_run:
            os.makedirs(os.path.dirname(dest), exist_ok=True)
            with open(dest, "wb") as f:
                f.write(data)

    verb = "会覆盖" if a.dry_run else "覆盖了"
    print(f"1.20.1 {sha[:8]}，清单 {len(pairs)} 个文件：{verb} {len(written)} 个，1.20.1 已删除 {len(gone)} 个")
    for p in written:
        print(f"  {p}")
    for p in gone:
        print(f"  删除？{p}")


if __name__ == "__main__":
    main()
