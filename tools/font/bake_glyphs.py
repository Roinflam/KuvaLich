"""
把展开卡的两份字体（1.20.1 的 font/hover_card/sans.ttf、sans_bold.ttf，build_assets.py 按语言文件里卡名、
词条、提示的键收的子集）烘成字形图集，写进 src/main/resources/assets/kuvalich/textures/gui/hover_card/glyph/。
1.12.2 没有 TTF 字体源，卡内小字由客户端照图集自己画。这个目录整个由本脚本生成。

每份字体按 --sizes 给的像素档各烘一张（默认 20、40 两档），文件名 r<档>.png / r<档>.json、b<档>.png / b<档>.json。
字号取 1.20.1 同名字体 json（font/hover_card/r<档>.json）里的 size，光栅化走 LWJGL 3.3.1 的 stb_truetype，
和 1.20.1 运行时是同一个库、同一套算法（BakeGlyphs.java）。

json：size、px（像素档）、ascent、unitsHeight（字体的 ascent - descent，字体单位）、sizes（9～40 号各自的 size，
从 minSize 起，抄 1.20.1 的字体 json）、width / height（图集尺寸），glyphs 每项
  [码位, 字体单位的 advance, advance, bearingX, bearingY, u, v, w, h]
数值是这一档像素下的，和 1.20.1 TrueTypeGlyphProvider 的 Glyph 字段一一对应。画 f 号字时：
  字宽和 1.20.1 逐位相同的算法：advance(f) = (float) 字体单位 advance * (sizes[f - minSize] / (float) unitsHeight)，全用 float；
  别拿 advance * f / px，浮点误差会让整行宽度取整时差出 1。
  字形整体乘 k = f / px：左 = x + bearingX * k，上 = y + bearingY * k - 3，宽高 = w * k、h * k。
  这个 3 是 1.20.1 BakedGlyph 里固定减的，不跟着缩放。w、h 为 0 的只有 advance（空格）。
贴图白色、透明度是覆盖率，颜色靠顶点色给。

用法：python tools/font/bake_glyphs.py [--src <1.20.1 的 assets/kuvalich>] [--dst <输出的 assets/kuvalich>]
        [--sizes 20,40] [--java <JDK 17 的 java>] [--lwjgl <放 LWJGL 3.3.1 jar 的 Gradle 缓存目录>] [--check]
  --check 烘到临时目录和现有文件逐字节比，一样时退出码 0。
"""

import argparse
import glob
import json
import os
import shutil
import subprocess
import sys
import tempfile

from fontTools.ttLib import TTFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..'))
DEFAULT_SRC = '../KuvaLich-1.20.1/common/src/main/resources/assets/kuvalich'
DEFAULT_DST = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'kuvalich')
DEFAULT_JAVA = 'C:/Program Files/Eclipse Adoptium/jdk-17.0.19.10-hotspot/bin/java.exe'
DEFAULT_LWJGL = 'G:/.gradle/caches/modules-2/files-2.1/org.lwjgl'
LWJGL_VERSION = '3.3.1'
OUT_DIR = 'textures/gui/hover_card/glyph'
WEIGHTS = (('r', 'sans.ttf'), ('b', 'sans_bold.ttf'))


def lwjgl_classpath(root):
    jars = []
    for mod in ('lwjgl', 'lwjgl-stb'):
        for suffix in ('', '-natives-windows'):
            name = '%s-%s%s.jar' % (mod, LWJGL_VERSION, suffix)
            hits = sorted(glob.glob(os.path.join(root, mod, LWJGL_VERSION, '*', name)))
            if not hits:
                sys.exit('missing ' + name + ' under ' + root)
            jars.append(hits[0])
    return os.pathsep.join(jars)


def font_size(src, weight, px):
    p = os.path.join(src, 'font', 'hover_card', '%s%d.json' % (weight, px))
    if os.path.isfile(p):
        for prov in json.load(open(p, encoding='utf-8'))['providers']:
            if prov.get('type') == 'ttf':
                return prov['size']
    # 1.20.1 没有这一档的字体 json 时照 build_assets.py 的算法：size = 像素 × (ascent - descent) / unitsPerEm
    f = TTFont(os.path.join(src, 'font', 'hover_card', dict(WEIGHTS)[weight]))
    return round(px * (f['hhea'].ascent - f['hhea'].descent) / f['head'].unitsPerEm, 4)


def bake(args, out):
    sizes = [int(s) for s in args.sizes.split(',')]
    jobs = []
    tmp = tempfile.mkdtemp(prefix='kl-glyph-')
    try:
        for weight, file in WEIGHTS:
            ttf = os.path.join(args.src, 'font', 'hover_card', file)
            cps = sorted(TTFont(ttf).getBestCmap())
            chars = os.path.join(tmp, weight + '.txt')
            with open(chars, 'w', encoding='utf-8') as fp:
                fp.write('\n'.join(str(c) for c in cps) + '\n')
            table = ','.join(repr(float(font_size(args.src, weight, f))) for f in range(9, 41))
            for px in sizes:
                jobs += [ttf, chars, repr(float(font_size(args.src, weight, px))), str(px), os.path.join(out, '%s%d' % (weight, px)), table]
        cmd = [args.java, '-Djava.awt.headless=true', '-cp', lwjgl_classpath(args.lwjgl), os.path.join(HERE, 'BakeGlyphs.java')] + jobs
        subprocess.run(cmd, check=True)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)
    with open(os.path.join(args.src, 'font', 'hover_card', 'ofl.txt'), 'rb') as fp:
        lic = fp.read().replace(b'\r\n', b'\n')
    with open(os.path.join(out, 'ofl.txt'), 'wb') as fp:
        fp.write(lic)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--src', default=os.environ.get('KL_BASE_ASSETS', DEFAULT_SRC))
    ap.add_argument('--dst', default=DEFAULT_DST)
    ap.add_argument('--sizes', default='20,40')
    ap.add_argument('--java', default=DEFAULT_JAVA)
    ap.add_argument('--lwjgl', default=DEFAULT_LWJGL)
    ap.add_argument('--check', action='store_true')
    args = ap.parse_args()
    dst = os.path.join(args.dst, *OUT_DIR.split('/'))
    if args.check:
        out = tempfile.mkdtemp(prefix='kl-glyph-check-')
        try:
            bake(args, out)
            want, have = sorted(os.listdir(out)), sorted(os.listdir(dst)) if os.path.isdir(dst) else []
            bad = [f for f in sorted(set(want) | set(have))
                   if f not in want or f not in have
                   or open(os.path.join(out, f), 'rb').read() != open(os.path.join(dst, f), 'rb').read()]
            for f in bad:
                print('differs:', f)
            print('check', 'OK' if not bad else 'FAILED (%d)' % len(bad))
            sys.exit(1 if bad else 0)
        finally:
            shutil.rmtree(out, ignore_errors=True)
    if os.path.isdir(dst):
        shutil.rmtree(dst)
    os.makedirs(dst)
    bake(args, dst)


if __name__ == '__main__':
    main()
