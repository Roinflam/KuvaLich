#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
从 1.20.1 的语言 JSON 生成 1.12.2 的 .lang（en_us、zh_cn、zh_tw、zh_hk）。

用法（在仓库根目录）：
    python tools/lang/json2lang.py                      # 读默认的 1.20.1 资源目录，写 src/main/resources/assets/kuvalich/lang
    python tools/lang/json2lang.py --base <1.20.1 的 lang 目录>
    python tools/lang/json2lang.py --check              # 只核对现有 .lang 和生成结果是否一致，不写文件

1.20.1 的 lang 目录默认取环境变量 KUVA_BASE（1.20.1 工作树根）下的
common/src/main/resources/assets/kuvalich/lang。

规则：
- 跳过 _comment 开头的键，其余全部保留，顺序和 JSON 相同；
- 第一行写 #PARSE_ESCAPES，不写 BOM；值里的换行写成 \\n，开头的空格写成 "\\ "，反斜杠写成 \\\\；
- 1.12.2 的 I18n.format 一律走 String.format：只保留 %s、%d、%.Nf（可带 n$），其余的 % 写成 %%
  （原文里已经是 %% 的不动）；
- 再套 overrides-1.12.2.json：
    replace  对已有的键做文字替换（1.12.2 上说法不一样的几处），每条规则必须命中，没命中就报错
             （带 lenient 的规则允许个别键没有那段文字，但整条规则至少要命中一处）；
    add      1.20.1 里没有、1.12.2 要有的键（老存档的卡名）；
    alias    原版自己拼键的地方（实体、附魔）多出来的同义键，值和源键相同；
- 脚本最后自检：每个 % 要么是 %%、要么是白名单占位符；键里没有 : = 空白，不以 # ! 开头。
"""
import argparse
import json
import os
import re
import sys
from collections import OrderedDict

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..'))
OUT_DIR = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'kuvalich', 'lang')
OVERRIDES = os.path.join(HERE, 'overrides-1.12.2.json')
LOCALES = ('en_us', 'zh_cn', 'zh_tw', 'zh_hk')
DEFAULT_BASE_ROOT = '../KuvaLich-1.20.1'
LANG_SUBDIR = 'common/src/main/resources/assets/kuvalich/lang'

# 严格占位符：%s、%d、%.2f，可带 1$ 这类位置参数；不带标志、不带宽度
PLACEHOLDER = re.compile(r'%(\d+\$)?(s|d|\.\d+f)')


def default_base():
    return os.path.join(os.environ.get('KUVA_BASE', DEFAULT_BASE_ROOT), LANG_SUBDIR)


def load_json_text(text):
    return json.loads(text, object_pairs_hook=OrderedDict)


def read_json(path):
    with open(path, 'rb') as f:
        return load_json_text(f.read().decode('utf-8'))


def escape_percent(value):
    out = []
    i = 0
    n = len(value)
    while i < n:
        c = value[i]
        if c != '%':
            out.append(c)
            i += 1
            continue
        if i + 1 < n and value[i + 1] == '%':
            out.append('%%')
            i += 2
            continue
        m = PLACEHOLDER.match(value, i)
        if m:
            out.append(m.group(0))
            i = m.end()
        else:
            out.append('%%')
            i += 1
    return ''.join(out)


def escape_properties(value):
    v = value.replace('\\', '\\\\').replace('\n', '\\n').replace('\r', '\\r').replace('\t', '\\t')
    if v.startswith(' '):
        v = '\\' + v
    return v


def check_value(key, value):
    i = 0
    n = len(value)
    while i < n:
        if value[i] == '%':
            if i + 1 < n and value[i + 1] == '%':
                i += 2
                continue
            m = PLACEHOLDER.match(value, i)
            if not m:
                raise SystemExit('自检失败：%s 的值里有不合规的 %%：%r' % (key, value))
            i = m.end()
            continue
        i += 1


def check_key(key):
    if re.search(r'[:=\s]', key) or key[:1] in '#!':
        raise SystemExit('自检失败：键不合规：%r' % key)


def apply_replace(entries, locale, rules):
    for rule in rules:
        pairs = rule.get(locale)
        if not pairs:
            continue
        lenient = rule.get('lenient', False)
        hits = {}
        for key in rule['keys']:
            if key not in entries:
                raise SystemExit('replace 的键不存在：%s' % key)
            for old, new in pairs:
                if old not in entries[key]:
                    if lenient:
                        continue
                    raise SystemExit('replace 没命中：%s（%s）里找不到 %r' % (key, locale, old))
                entries[key] = entries[key].replace(old, new)
                hits[old] = hits.get(old, 0) + 1
        for old, new in pairs:
            if hits.get(old, 0) == 0:
                raise SystemExit('replace 一处都没命中（%s）：%r' % (locale, old))


def build(locale, source, overrides):
    entries = OrderedDict()
    for k, v in source.items():
        if k.startswith('_comment'):
            continue
        if not isinstance(v, str):
            raise SystemExit('%s 的 %s 不是字符串' % (locale, k))
        entries[k] = v
    base_count = len(entries)

    apply_replace(entries, locale, overrides.get('replace', []))

    added = 0
    for k, per_locale in overrides.get('add', {}).items():
        if k.startswith('_comment'):
            continue
        if k in entries:
            raise SystemExit('add 的键已经在 1.20.1 里：%s（该删掉这一条覆盖）' % k)
        if locale not in per_locale:
            raise SystemExit('add 的 %s 缺少 %s' % (k, locale))
        entries[k] = per_locale[locale]
        added += 1

    # 别名紧跟在源键后面，重排一遍
    aliases = overrides.get('alias', [])
    alias_map = OrderedDict()
    for a in aliases:
        if a['from'] not in entries:
            raise SystemExit('alias 的源键不存在：%s' % a['from'])
        alias_map.setdefault(a['from'], []).extend(a['as'])
    ordered = OrderedDict()
    alias_count = 0
    for k, v in entries.items():
        ordered[k] = v
        for nk in alias_map.get(k, []):
            if nk in entries or nk in ordered:
                raise SystemExit('alias 的新键已存在：%s' % nk)
            ordered[nk] = v
            alias_count += 1

    lines = ['#PARSE_ESCAPES']
    for k, v in ordered.items():
        check_key(k)
        v2 = escape_percent(v)
        check_value(k, v2)
        lines.append('%s=%s' % (k, escape_properties(v2)))
    text = '\n'.join(lines) + '\n'
    return text, {'base': base_count, 'add': added, 'alias': alias_count, 'total': len(ordered)}


def generate(base_dir):
    overrides = read_json(OVERRIDES)
    result = OrderedDict()
    stats = OrderedDict()
    for locale in LOCALES:
        source = read_json(os.path.join(base_dir, locale + '.json'))
        text, st = build(locale, source, overrides)
        result[locale + '.lang'] = text.encode('utf-8')
        stats[locale] = st
    return result, stats


def main():
    ap = argparse.ArgumentParser(description='1.20.1 json 语言文件 → 1.12.2 .lang')
    ap.add_argument('--base', default=default_base(), help='放 en_us.json 等的目录')
    ap.add_argument('--out', default=OUT_DIR, help='输出目录')
    ap.add_argument('--check', action='store_true', help='只核对，不写文件')
    args = ap.parse_args()

    files, stats = generate(args.base)
    failed = False
    for name, data in files.items():
        path = os.path.join(args.out, name)
        if args.check:
            try:
                with open(path, 'rb') as f:
                    current = f.read().replace(b'\r\n', b'\n')
            except IOError:
                current = None
            if current != data:
                print('不一致：%s' % path)
                failed = True
        else:
            os.makedirs(args.out, exist_ok=True)
            with open(path, 'wb') as f:
                f.write(data)
    for locale, st in stats.items():
        print('%s：%d 条（1.20.1 原有 %d，补回 %d，别名 %d）' % (locale, st['total'], st['base'], st['add'], st['alias']))
    if failed:
        sys.exit(1)
    print('自检通过')


if __name__ == '__main__':
    main()
