"""
伤害数字后面的 10 个元素图标（基本多文种平面之外的表情符号，1.12.2 的字体画不出）照 1.20.1 原版字体里的字形
截成一张贴图，写进 src/main/resources/assets/kuvalich/textures/gui/damage_icon/elements.png / elements.json。

字形来源和 1.20.1 运行时一样按原版 default 字体的顺序找：先找 include/default.json 里的点阵图
（nonlatin_european.png 有 4 个），找不到再找 unifont（unifont.zip 里的 .hex）。度量照 1.20.1 的
BitmapProvider / UnihexProvider 算。

贴图：每个图标一格，按 GUI 像素的两倍存（unifont 本来就是两倍精度，点阵图按最近邻放大两倍），白色，
颜色靠顶点色给（1.20.1 里是跟在前面的 § 颜色码）。格与格之间留 2 像素透明。
json 的 icons 按下面 ICONS 的顺序，每项：
  cp、char、u / v / w / h（贴图像素）、advance（GUI 像素，画完 x 往后挪多少）、
  width（GUI 像素，画多宽 = w / 2，高固定 8，顶边和同一行文字的顶边对齐）、shadow（阴影偏移，点阵 1、unifont 0.5）

用法：python tools/font/bake_damage_icons.py [--jar <1.20.1 client 或 client-extra jar>] [--unifont <unifont.zip>] [--dst ...] [--check]
"""

import argparse
import io
import json
import os
import shutil
import sys
import tempfile
import zipfile

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..'))
DEFAULT_DST = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'kuvalich')
DEFAULT_JAR = 'G:/.gradle/caches/forge_gradle/minecraft_repo/versions/1.20.1/client-extra.jar'
ASSETS = 'G:/.gradle/caches/forge_gradle/assets'
OUT_DIR = 'textures/gui/damage_icon'

# 顺序：火、冲击、毒气、磁力、腐蚀、爆炸、病毒、宠物和女仆的前缀、护盾、执刑者匕首
ICONS = (0x1F525, 0x1F528, 0x1F4A8, 0x1F9F2, 0x1F9EA, 0x1F4A5, 0x1F9A0, 0x1F380, 0x1F6E1, 0x1F5E1)
CELL = 16
GAP = 2


def default_unifont():
    idx = json.load(open(os.path.join(ASSETS, 'indexes', '5.json')))['objects']
    h = idx['minecraft/font/unifont.zip']['hash']
    return os.path.join(ASSETS, 'objects', h[:2], h)


def bitmap_glyphs(jar):
    """码位 -> (16 行、每行若干 0/1 的位图 —— 已按两倍放大, advance, 点阵宽度)"""
    out = {}
    with zipfile.ZipFile(jar) as z:
        defs = json.loads(z.read('assets/minecraft/font/include/default.json').decode('utf-8'))
        for p in defs['providers']:
            if p['type'] != 'bitmap':
                continue
            ns, path = p['file'].split(':') if ':' in p['file'] else ('minecraft', p['file'])
            img = Image.open(io.BytesIO(z.read('assets/%s/textures/%s' % (ns, path)))).convert('RGBA')
            rows = p['chars']
            cols = len(rows[0])
            cw, ch = img.width // cols, img.height // len(rows)
            height = p.get('height', 8)
            ascent = p['ascent']
            f = height / ch
            for r, row in enumerate(rows):
                for c, char in enumerate(row):
                    cp = ord(char) if len(char) == 1 else int.from_bytes(char.encode('utf-32-be'), 'big')
                    if cp not in ICONS or cp in out:
                        continue
                    if height != 8 or ascent != 7 or f != 1:
                        sys.exit('unexpected bitmap metrics for U+%X' % cp)
                    alpha = [[img.getpixel((c * cw + x, r * ch + y))[3] for x in range(cw)] for y in range(ch)]
                    actual = 0
                    for x in range(cw - 1, -1, -1):
                        if any(alpha[y][x] for y in range(ch)):
                            actual = x + 1
                            break
                    advance = int(0.5 + actual * f) + 1
                    bits = [[1 if alpha[y // 2][x // 2] else 0 for x in range(cw * 2)] for y in range(ch * 2)]
                    out[cp] = (bits, float(advance), 1.0)
    return out


def unihex_glyphs(path, wanted):
    out = {}
    with zipfile.ZipFile(path) as z:
        for name in z.namelist():
            if not name.endswith('.hex'):
                continue
            for line in z.read(name).decode('ascii').splitlines():
                cp_s, _, data = line.partition(':')
                cp = int(cp_s, 16)
                if cp not in wanted:
                    continue
                bw = len(data) * 4 // 16
                rows = [int(data[i * len(data) // 16:(i + 1) * len(data) // 16], 16) for i in range(16)]
                mask = 0
                for v in rows:
                    mask |= v
                if mask == 0:
                    left, right = 0, bw - 1
                else:
                    left = min(x for x in range(bw) if mask >> (bw - 1 - x) & 1)
                    right = max(x for x in range(bw) if mask >> (bw - 1 - x) & 1)
                width = right - left + 1
                bits = [[v >> (bw - 1 - x) & 1 for x in range(left, right + 1)] for v in rows]
                out[cp] = (bits, float(width // 2 + 1), 0.5)
    return out


def bake(args, out):
    glyphs = bitmap_glyphs(args.jar)
    glyphs.update({k: v for k, v in unihex_glyphs(args.unifont, set(ICONS) - set(glyphs)).items()})
    missing = [hex(c) for c in ICONS if c not in glyphs]
    if missing:
        sys.exit('missing glyphs: ' + ', '.join(missing))
    w = GAP + len(ICONS) * (CELL + GAP)
    tw = 1
    while tw < w:
        tw *= 2
    th = 1
    while th < CELL + 2 * GAP:
        th *= 2
    img = Image.new('RGBA', (tw, th), (255, 255, 255, 0))
    icons = []
    for i, cp in enumerate(ICONS):
        bits, advance, shadow = glyphs[cp]
        u, v = GAP + i * (CELL + GAP), GAP
        gw = len(bits[0])
        for y, row in enumerate(bits):
            for x, b in enumerate(row):
                if b:
                    img.putpixel((u + x, v + y), (255, 255, 255, 255))
        icons.append({'cp': cp, 'char': chr(cp), 'u': u, 'v': v, 'w': gw, 'h': 16,
                      'advance': advance, 'width': gw / 2, 'shadow': shadow})
    img.save(os.path.join(out, 'elements.png'), optimize=False)
    with open(os.path.join(out, 'elements.json'), 'w', encoding='utf-8', newline='\n') as fp:
        json.dump({'width': tw, 'height': th, 'icons': icons}, fp, ensure_ascii=False, indent=1)
        fp.write('\n')
    with zipfile.ZipFile(args.unifont) as z:
        lic = z.read('LICENSE.txt').replace(b'\r\n', b'\n')
    with open(os.path.join(out, 'unifont-license.txt'), 'wb') as fp:
        fp.write(lic)
    for ic in icons:
        print('U+%X advance %.1f width %.1f shadow %.1f' % (ic['cp'], ic['advance'], ic['width'], ic['shadow']))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--jar', default=DEFAULT_JAR)
    ap.add_argument('--unifont', default=None)
    ap.add_argument('--dst', default=DEFAULT_DST)
    ap.add_argument('--check', action='store_true')
    args = ap.parse_args()
    args.unifont = args.unifont or default_unifont()
    dst = os.path.join(args.dst, *OUT_DIR.split('/'))
    if args.check:
        out = tempfile.mkdtemp(prefix='kl-dmgicon-')
        try:
            bake(args, out)
            want, have = sorted(os.listdir(out)), sorted(os.listdir(dst)) if os.path.isdir(dst) else []
            bad = [f for f in sorted(set(want) | set(have)) if f not in want or f not in have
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
