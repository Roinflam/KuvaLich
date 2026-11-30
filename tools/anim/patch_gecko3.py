"""
从 1.20.1 的动画和几何文件生成 1.12.2（GeckoLib 3.0.31）读得了的那份，写进
src/main/resources/assets/kuvalich/{animations,geo}/。这两个目录整个由本脚本生成，不手改：
改动画改 1.20.1 那边的 tools/anim 脚本，再跑这个。

GeckoLib 3 和 4 读法不同的几处：
- "loop": "hold_on_last_frame" 在 3.0.31 里是播一次，播完回默认姿势。给每段生成一段只有末帧、
  循环的定格段 <名>_hold，播完接上它。原段的 loop 字段照留。
- 关键帧 {"post": ..., "lerp_mode": "catmullrom"} 读不到值，而且解析出错被它自己吞掉、整个通道静默丢失。
  改成 {"vector": ...}，插值变成线性。
- 几何只认 format_version 1.12.0；riven_sliver 是 1.21.20 导出的，结构一样，只改版本号。
- 循环判的是 loop 的字符串和 "true" 是不是同一个对象，只有布尔 true 能循环，写成字符串 "true" 的会变成播一次。

用法：python tools/anim/patch_gecko3.py [--src <1.20.1 的 assets/kuvalich>] [--dst <输出的 assets/kuvalich>] [--check]
  --check 不写文件，只核输出和现有文件是否一致（重跑结果不变时退出码 0）。
"""

import argparse
import json
import os
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..'))
DEFAULT_SRC = '../KuvaLich-1.20.1/common/src/main/resources/assets/kuvalich'
DEFAULT_DST = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'kuvalich')

HOLD_SUFFIX = '_hold'
# 定格段每圈的长度。值不变，长短只影响多久重头一次
HOLD_LENGTH = 0.05


def last_vector(channel):
    if isinstance(channel, list):
        return channel
    if 'vector' in channel and not isinstance(channel['vector'], dict):
        return channel['vector']
    t = max(channel, key=float)
    return frame_vector(channel[t])


def frame_vector(kf):
    if isinstance(kf, list):
        return kf
    if 'vector' in kf:
        return kf['vector']
    if 'post' in kf:
        p = kf['post']
        return p['vector'] if isinstance(p, dict) else p
    raise ValueError('unknown keyframe %r' % (kf,))


def patch_channel(channel, stats):
    if isinstance(channel, list):
        return channel
    if 'vector' in channel and not isinstance(channel['vector'], dict):
        return channel
    out = {}
    keys = list(channel)
    if keys != sorted(keys, key=float):
        stats['resorted'] += 1
        keys.sort(key=float)
    for t in keys:
        kf = channel[t]
        if isinstance(kf, dict) and 'vector' not in kf:
            if kf.get('lerp_mode', 'linear') != 'linear':
                stats['catmullrom'] += 1
            nk = {'vector': frame_vector(kf)}
            if 'easing' in kf:
                nk['easing'] = kf['easing']
            stats['post'] += 1
            kf = nk
        out[t] = kf
    return out


def patch_animations(doc, stats):
    anims = doc['animations']
    out = {}
    for name, a in anims.items():
        if name.endswith(HOLD_SUFFIX) and name[:-len(HOLD_SUFFIX)] in anims \
                and anims[name[:-len(HOLD_SUFFIX)]].get('loop') == 'hold_on_last_frame':
            raise ValueError('segment name clashes with a generated hold segment: ' + name)
        na = dict(a)
        bones = {}
        for bn, bone in a.get('bones', {}).items():
            bones[bn] = {ch: patch_channel(c, stats) for ch, c in bone.items()}
        na['bones'] = bones
        out[name] = na
        if a.get('loop') == 'hold_on_last_frame':
            hold = {'loop': True, 'animation_length': HOLD_LENGTH, 'bones': {}}
            for bn, bone in a.get('bones', {}).items():
                hold['bones'][bn] = {ch: last_vector(c) for ch, c in bone.items()}
            out[name + HOLD_SUFFIX] = hold
            stats['hold'] += 1
    nd = dict(doc)
    nd['animations'] = out
    return nd


def patch_geo(doc):
    nd = dict(doc)
    if nd.get('format_version') != '1.12.0':
        nd['format_version'] = '1.12.0'
    return nd


def dump(obj):
    return json.dumps(obj, ensure_ascii=False, separators=(',', ':')) + '\n'


def build(src):
    files = {}
    report = []
    for f in sorted(os.listdir(os.path.join(src, 'animations'))):
        if not f.endswith('.json'):
            continue
        stats = dict(hold=0, post=0, catmullrom=0, resorted=0)
        doc = json.load(open(os.path.join(src, 'animations', f), encoding='utf-8'))
        files['animations/' + f] = dump(patch_animations(doc, stats)).encode('utf-8')
        report.append('animations/%s  %d segments  %s' % (f, len(doc['animations']), stats))
    for f in sorted(os.listdir(os.path.join(src, 'geo'))):
        if not f.endswith('.json'):
            continue
        raw = open(os.path.join(src, 'geo', f), 'rb').read().replace(b'\r\n', b'\n')
        doc = json.loads(raw.decode('utf-8'))
        if doc.get('format_version') == '1.12.0':
            files['geo/' + f] = raw
            report.append('geo/%s  copied' % f)
        else:
            files['geo/' + f] = dump(patch_geo(doc)).encode('utf-8')
            report.append('geo/%s  %s -> 1.12.0' % (f, doc.get('format_version')))
    return files, report


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--src', default=os.environ.get('KL_BASE_ASSETS', DEFAULT_SRC))
    ap.add_argument('--dst', default=DEFAULT_DST)
    ap.add_argument('--check', action='store_true')
    args = ap.parse_args()
    files, report = build(args.src)
    for line in report:
        print(line)
    if args.check:
        bad = 0
        for sub in ('animations', 'geo'):
            d = os.path.join(args.dst, sub)
            have = {sub + '/' + f for f in os.listdir(d)} if os.path.isdir(d) else set()
            want = {k for k in files if k.startswith(sub + '/')}
            for k in sorted(have ^ want):
                print('extra or missing:', k)
                bad += 1
        for k, data in files.items():
            p = os.path.join(args.dst, k)
            if os.path.isfile(p) and open(p, 'rb').read() != data:
                print('differs:', k)
                bad += 1
        print('check', 'OK' if bad == 0 else 'FAILED (%d)' % bad)
        sys.exit(1 if bad else 0)
    for sub in ('animations', 'geo'):
        d = os.path.join(args.dst, sub)
        if os.path.isdir(d):
            shutil.rmtree(d)
        os.makedirs(d)
    for k, data in files.items():
        with open(os.path.join(args.dst, k), 'wb') as fp:
            fp.write(data)
    print('wrote', len(files), 'files to', args.dst)


if __name__ == '__main__':
    main()
