#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
从 1.20.1 的资源生成 1.12.2 的资源（语言、模型、方块状态、配方、声音表、指南，贴图和声音原样拷）。

用法（在仓库根目录）：
    python tools/res/build_res.py                  # 读 KUVA_BASE（默认 ../KuvaLich-1.20.1）写 src/main/resources
    python tools/res/build_res.py --check          # 只核对现有资源和生成结果是否一致，不写
    python tools/res/build_res.py --manifest 清单   # 另写一份「逐字相同」文件清单（相对路径 + sha1）

管的目录：lang、models、blockstates、recipes、sounds、guide、textures（不含 R0b 出的 glyph 和 damage_icon）、
sounds.json、sound_ranges.json。生成之外的旧文件会被删掉。动画、几何、着色器、字体图集不归这里管。

1.20.1 里这几样 1.12.2 用不上，不带：font/（TTF 字体）、particles/（粒子定义）、shaders/、animations/、geo/（后三者另有脚本）、
data/ 下的标签、战利品修饰、群系修饰和 GameTest 用的 empty.nbt（对应的逻辑在代码里）。
"""
import argparse
import hashlib
import io
import json
import os
import re
import struct
import sys
from collections import OrderedDict

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, '..', '..'))
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'kuvalich')
GUIDE_RULES = os.path.join(HERE, 'guide-overrides-1.12.2.json')
BASE_ROOT = os.environ.get('KUVA_BASE', '../KuvaLich-1.20.1')

sys.path.insert(0, os.path.join(ROOT, 'tools', 'lang'))
import json2lang  # noqa: E402

TEXT_EXT = ('.json', '.mcmeta')
# 不归这里管的子目录（R0b 出的），清理旧文件时跳过
UNMANAGED = ('textures/gui/hover_card/glyph', 'textures/gui/damage_icon')
MANAGED_DIRS = ('lang', 'models', 'blockstates', 'recipes', 'sounds', 'guide', 'textures')
MANAGED_FILES = ('sounds.json', 'sound_ranges.json')

VANILLA_PARENTS = {'item/generated', 'item/handheld', 'block/cube_all', 'builtin/entity', 'item/spawn_egg'}
RECIPE_ITEM_MAP = {
    'minecraft:echo_shard': 'minecraft:shulker_shell',
    'minecraft:heart_of_the_sea': 'minecraft:nether_star',
}
RECIPE_VANILLA_OK = {'minecraft:obsidian', 'minecraft:book', 'minecraft:dragon_breath',
                     'minecraft:shulker_shell', 'minecraft:nether_star'}
DISPLAY_KEYS = {'thirdperson_righthand', 'thirdperson_lefthand', 'firstperson_righthand',
                'firstperson_lefthand', 'head', 'gui', 'ground', 'fixed'}
SPAWN_EGGS = ('kuva_larvling_spawn_egg', 'kuva_master_spawn_egg', 'kuva_slave_spawn_egg')


UNKNOWN_DISPLAY = set()


class BuildError(Exception):
    pass


def fail(msg):
    raise BuildError(msg)


def src_assets():
    return os.path.join(BASE_ROOT, 'common', 'src', 'main', 'resources', 'assets', 'kuvalich')


def src_recipes():
    return os.path.join(BASE_ROOT, 'common', 'src', 'main', 'resources', 'data', 'kuvalich', 'recipes')


def read_bytes(path):
    with open(path, 'rb') as f:
        return f.read()


def norm(path, data):
    if path.endswith(TEXT_EXT):
        return data.replace(b'\r\n', b'\n')
    return data


def dump_json(obj):
    return (json.dumps(obj, ensure_ascii=False, indent=2) + '\n').encode('utf-8')


def load_json(data, what):
    try:
        return json.loads(data.decode('utf-8'), object_pairs_hook=OrderedDict)
    except ValueError as e:
        fail('JSON 读不出：%s：%s' % (what, e))


def walk_files(root):
    for dp, dn, fn in os.walk(root):
        dn.sort()
        for f in sorted(fn):
            full = os.path.join(dp, f)
            yield os.path.relpath(full, root).replace(os.sep, '/')


class Plan(object):
    def __init__(self):
        self.files = OrderedDict()      # 相对 OUT 的路径 -> bytes
        self.identical = []             # 原样拷的（相对路径）

    def put(self, rel, data, identical=False):
        if rel in self.files:
            fail('重复生成：' + rel)
        self.files[rel] = data
        if identical:
            self.identical.append(rel)


# ---------------------------------------------------------------- 原样拷

def copy_tree(plan, sub):
    root = os.path.join(src_assets(), sub)
    if not os.path.isdir(root):
        fail('1.20.1 没有 ' + sub)
    n = 0
    for rel in walk_files(root):
        full_rel = sub + '/' + rel
        for u in UNMANAGED:
            if full_rel.startswith(u + '/'):
                fail('1.20.1 里出现了 R0b 的目录：' + full_rel)
        plan.put(full_rel, norm(rel, read_bytes(os.path.join(root, rel))), identical=True)
        n += 1
    return n


# ---------------------------------------------------------------- 模型

def check_model(name, model, models, tex_refs, where):
    """1.12.2 的模型解析比 1.20.1 严的几处：位置范围、旋转角、面旋转"""
    for el in model.get('elements', []):
        for k in ('from', 'to'):
            v = el[k]
            if len(v) != 3 or any(x < -16 or x > 32 for x in v):
                fail('%s：元素坐标越界 %s' % (where, v))
        rot = el.get('rotation')
        if rot:
            a = rot.get('angle', 0)
            if abs(a) not in (0, 22.5, 45):
                fail('%s：旋转角 %s 不是 0 / ±22.5 / ±45' % (where, a))
        for fname, face in el.get('faces', {}).items():
            if fname not in ('down', 'up', 'north', 'south', 'west', 'east'):
                fail('%s：面名 %s' % (where, fname))
            if 'uv' in face and len(face['uv']) != 4:
                fail('%s：uv 不是四个数' % where)
            if face.get('rotation', 0) not in (0, 90, 180, 270):
                fail('%s：面旋转 %s' % (where, face.get('rotation')))
    for k in model.get('display', {}):
        if k not in DISPLAY_KEYS:
            # 1.12.2 只读自己认的几个键，多出来的忽略
            UNKNOWN_DISPLAY.add((where, k))
    for k, v in model.get('textures', {}).items():
        if not v.startswith('#'):
            tex_refs.add((where, v))
    parent = model.get('parent')
    if parent:
        p = parent.replace('minecraft:', '')
        if p.startswith('kuvalich:'):
            if p.split(':', 1)[1] not in models:
                fail('%s：父模型不存在 %s' % (where, parent))
        elif p not in VANILLA_PARENTS:
            fail('%s：父模型 %s 不在已知的原版模型里' % (where, parent))
    for ov in model.get('overrides', []):
        m = ov['model']
        if not m.startswith('kuvalich:') or m.split(':', 1)[1] not in models:
            fail('%s：overrides 指向不存在的模型 %s' % (where, m))


def build_models(plan):
    root = os.path.join(src_assets(), 'models')
    models = OrderedDict()
    tex_refs = set()
    for sub in ('item', 'block', 'mercy'):
        d = os.path.join(root, sub)
        # 3.0 起 item 下有子目录（kuva_gui/ 界面图标）
        for f in walk_files(d):
            if not f.endswith('.json'):
                fail('models 里有非 json：%s/%s' % (sub, f))
            data = norm(f, read_bytes(os.path.join(d, f)))
            models['%s/%s' % (sub, f[:-5])] = (data, load_json(data, sub + '/' + f))
    n_changed = 0
    for key, (data, model) in models.items():
        sub, name = key.split('/', 1)
        where = 'models/' + key
        if sub == 'mercy':
            plan.put('models/%s.json' % key, data, identical=True)
            continue
        if name in SPAWN_EGGS and sub == 'item':
            # 1.12.2 没有 template_spawn_egg；刷怪蛋是原版 spawn_egg 物品，这里留一份原版样子的模型
            if model.get('parent') != 'minecraft:item/template_spawn_egg':
                fail(where + '：刷怪蛋模型的父模型变了')
            plan.put('models/item/%s.json' % name, dump_json(OrderedDict([('parent', 'item/spawn_egg')])))
            n_changed += 1
            continue
        check_model(name, model, models, tex_refs, where)
        plan.put('models/%s.json' % key, data, identical=True)
    return models, tex_refs, n_changed


def build_blockstates(plan, models):
    root = os.path.join(src_assets(), 'blockstates')
    for f in sorted(os.listdir(root)):
        name = f[:-5]
        bs = load_json(read_bytes(os.path.join(root, f)), 'blockstates/' + f)
        if set(bs.keys()) != {'variants'}:
            fail('blockstates/%s：只认 variants 写法' % f)
        out = OrderedDict()
        for vk, var in bs['variants'].items():
            vk2 = vk if vk else 'normal'
            v2 = OrderedDict(var)
            m = var['model']
            if not m.startswith('kuvalich:block/'):
                fail('blockstates/%s：模型路径 %s' % (f, m))
            mname = m[len('kuvalich:block/'):]
            if 'block/' + mname not in models:
                fail('blockstates/%s：模型不存在 %s' % (f, m))
            # 1.12.2 的方块状态会自己在模型名前加 block/
            v2['model'] = 'kuvalich:' + mname
            out[vk2] = v2
        plan.put('blockstates/%s' % f, dump_json(OrderedDict([('variants', out)])))


# ---------------------------------------------------------------- 配方

def conv_ingredient(ing, items, where):
    if isinstance(ing, list):
        return [conv_ingredient(x, items, where) for x in ing]
    if 'item' not in ing:
        fail('%s：配方原料只认 item 写法：%s' % (where, ing))
    it = ing['item']
    it = RECIPE_ITEM_MAP.get(it, it)
    if it.startswith('kuvalich:'):
        if it.split(':', 1)[1] not in items:
            fail('%s：没有这个物品 %s' % (where, it))
    elif it not in RECIPE_VANILLA_OK:
        fail('%s：原版物品 %s 没核过 1.12.2 的写法' % (where, it))
    out = OrderedDict([('item', it)])
    for k in ing:
        if k != 'item':
            fail('%s：原料里有没处理的字段 %s' % (where, k))
    return out


def build_recipes(plan, models):
    items = set(k.split('/')[1] for k in models if k.startswith('item/'))
    root = src_recipes()
    n = 0
    for f in sorted(os.listdir(root)):
        r = load_json(read_bytes(os.path.join(root, f)), 'recipes/' + f)
        where = 'recipes/' + f
        t = r['type']
        out = OrderedDict()
        if t == 'minecraft:crafting_shaped':
            out['type'] = t
            out['pattern'] = r['pattern']
            out['key'] = OrderedDict((k, conv_ingredient(v, items, where)) for k, v in r['key'].items())
            allowed = {'type', 'category', 'pattern', 'key', 'result'}
        elif t == 'minecraft:crafting_shapeless':
            out['type'] = t
            out['ingredients'] = [conv_ingredient(v, items, where) for v in r['ingredients']]
            allowed = {'type', 'category', 'ingredients', 'result'}
        else:
            fail('%s：没处理过的配方类型 %s' % (where, t))
        extra = set(r.keys()) - allowed
        if extra:
            fail('%s：没处理的字段 %s' % (where, sorted(extra)))
        res = r['result']
        if not res['item'].startswith('kuvalich:') or res['item'].split(':', 1)[1] not in items:
            fail('%s：产物不是本模组物品 %s' % (where, res['item']))
        out['result'] = OrderedDict(res)
        plan.put('recipes/' + f, dump_json(out))
        n += 1
    return n


# ---------------------------------------------------------------- 声音表

def build_sounds(plan):
    data = load_json(read_bytes(os.path.join(src_assets(), 'sounds.json')), 'sounds.json')
    out = OrderedDict()
    ranges = OrderedDict()
    for event, ent in data.items():
        e2 = OrderedDict()
        for k, v in ent.items():
            if k != 'sounds':
                e2[k] = v
        sounds = []
        dist = set()
        for s in ent['sounds']:
            if isinstance(s, dict):
                s2 = OrderedDict((k, v) for k, v in s.items() if k not in ('preload', 'attenuation_distance'))
                if 'attenuation_distance' in s:
                    dist.add(s['attenuation_distance'])
                sounds.append(s2['name'] if list(s2.keys()) == ['name'] else s2)
            else:
                sounds.append(s)
        if len(dist) > 1:
            fail('sounds.json：%s 里的衰减距离不统一' % event)
        if dist:
            ranges[event] = dist.pop()
        e2['sounds'] = sounds
        out[event] = e2
    plan.put('sounds.json', dump_json(out))
    plan.put('sound_ranges.json', dump_json(ranges))
    return len(out), len(ranges)


# ---------------------------------------------------------------- 指南

def apply_text_rule(node, rule, lang, counter, in_if=False):
    scope = rule.get('scope', 'text')
    pairs = rule[lang] if lang in rule else rule.get('all', [])
    use_re = rule.get('regex', False)

    def sub(s):
        for old, new in pairs:
            if use_re:
                s2, c = re.subn(old, new, s)
            else:
                c = s.count(old)
                s2 = s.replace(old, new) if c else s
            if c:
                counter[old] = counter.get(old, 0) + c
                s = s2
        return s

    if isinstance(node, dict):
        out = OrderedDict()
        for k, v in node.items():
            if k.startswith('_'):
                out[k] = v
            elif k == 'if':
                out[k] = apply_text_rule(v, rule, lang, counter, True) if scope == 'if' else v
            else:
                out[k] = apply_text_rule(v, rule, lang, counter, False) if k not in ('id', 'icon', 'item', 'type') else v
        return out
    if isinstance(node, list):
        return [apply_text_rule(x, rule, lang, counter, in_if) for x in node]
    if isinstance(node, str):
        if scope == 'if':
            return sub(node) if in_if else node
        return node if in_if else sub(node)
    return node


def build_guide(plan):
    rules = load_json(read_bytes(GUIDE_RULES), 'guide-overrides')['rules']
    root = os.path.join(src_assets(), 'guide')
    changed = 0
    hit_log = OrderedDict()
    for lang in sorted(os.listdir(root)):
        for f in sorted(os.listdir(os.path.join(root, lang))):
            rel = 'guide/%s/%s' % (lang, f)
            raw = norm(f, read_bytes(os.path.join(root, lang, f)))
            node = None
            for ri, rule in enumerate(rules):
                if rule.get('files') and f not in rule['files']:
                    continue
                if lang not in rule and 'all' not in rule:
                    continue
                if node is None:
                    node = load_json(raw, rel)
                counter = {}
                node = apply_text_rule(node, rule, lang, counter)
                for old, c in counter.items():
                    hit_log[(ri, lang, old)] = hit_log.get((ri, lang, old), 0) + c
            if node is None:
                plan.put(rel, raw, identical=True)
            else:
                out = dump_json(node)
                if out == raw:
                    plan.put(rel, raw, identical=True)
                else:
                    plan.put(rel, out)
                    changed += 1
    # 每条规则在每种适用的语言里都要命中
    for ri, rule in enumerate(rules):
        langs = [l for l in json2lang.LOCALES if l in rule] or (list(json2lang.LOCALES) if 'all' in rule else [])
        for lang in langs:
            for old, new in (rule[lang] if lang in rule else rule['all']):
                if hit_log.get((ri, lang, old), 0) == 0:
                    fail('指南规则没命中：第 %d 条（%s）%s %r' % (ri + 1, rule.get('why', ''), lang, old))
    return changed, hit_log


# ---------------------------------------------------------------- 总装和校验

def png_size(data):
    return struct.unpack('>II', data[16:24])


def verify(plan, tex_refs):
    names = plan.files
    # 模型里引用的贴图都在
    for where, ref in sorted(tex_refs):
        ns, _, path = ref.partition(':')
        if not path or ns != 'kuvalich':
            continue
        if 'textures/%s.png' % path not in names:
            fail('%s：贴图不存在 %s' % (where, ref))
    # sounds.json 引用的声音文件都在
    sj = json.loads(names['sounds.json'].decode('utf-8'))
    for event, ent in sj.items():
        for s in ent['sounds']:
            nm = s if isinstance(s, str) else s['name']
            ns, _, path = nm.partition(':')
            if ns != 'kuvalich' or 'sounds/%s.ogg' % path not in names:
                fail('sounds.json：%s 的声音文件不存在 %s' % (event, nm))
    # 语言：四种语言键集一致，百分号白名单
    keysets = {}
    for lg in json2lang.LOCALES:
        text = names['lang/%s.lang' % lg].decode('utf-8')
        keys = []
        for line in text.split('\n')[1:]:
            if not line:
                continue
            k, _, v = line.partition('=')
            keys.append(k)
        if len(keys) != len(set(keys)):
            fail('lang/%s.lang 有重复键' % lg)
        keysets[lg] = set(keys)
        bad = scan_percent(text)
        if bad:
            fail('lang/%s.lang 的百分号不合规：%s' % (lg, bad[:5]))
    ref_keys = keysets['zh_cn']
    for lg, ks in keysets.items():
        if ks != ref_keys:
            fail('lang/%s.lang 和 zh_cn 的键集不同' % lg)


def scan_percent(text):
    bad = []
    pat = re.compile(r'%%|%(\d+\$)?(s|d|\.\d+f)')
    for line in text.split('\n')[1:]:
        _, _, v = line.partition('=')
        rest = pat.sub('', v)
        if '%' in rest:
            bad.append(line[:80])
    return bad


def build_all():
    plan = Plan()
    stats = OrderedDict()
    lang_files, lang_stats = json2lang.generate(os.path.join(src_assets(), 'lang'))
    for name, data in lang_files.items():
        plan.put('lang/' + name, data)
    stats['lang'] = lang_stats
    models, tex_refs, n_eggs = build_models(plan)
    stats['models'] = (len(models), n_eggs)
    build_blockstates(plan, models)
    stats['recipes'] = build_recipes(plan, models)
    stats['sounds'] = build_sounds(plan)
    stats['guide_changed'], hits = build_guide(plan)
    stats['hits'] = hits
    for sub in ('textures', 'sounds'):
        stats['copy_' + sub] = copy_tree(plan, sub)
    stats['copy_guide'] = sum(1 for k in plan.files if k.startswith('guide/'))
    verify(plan, tex_refs)
    return plan, stats


def same_file(rel, data):
    p = os.path.join(OUT, rel)
    if not os.path.isfile(p):
        return False
    cur = read_bytes(p)
    if rel.endswith(TEXT_EXT + ('.lang',)):
        cur = cur.replace(b'\r\n', b'\n')
    return cur == data


def existing_managed():
    found = []
    for d in MANAGED_DIRS:
        root = os.path.join(OUT, d)
        if os.path.isdir(root):
            for rel in walk_files(root):
                full_rel = d + '/' + rel
                if any(full_rel.startswith(u + '/') for u in UNMANAGED):
                    continue
                found.append(full_rel)
    for f in MANAGED_FILES:
        if os.path.isfile(os.path.join(OUT, f)):
            found.append(f)
    return found


def main():
    global BASE_ROOT
    ap = argparse.ArgumentParser(description='1.20.1 资源 → 1.12.2 资源')
    ap.add_argument('--base', help='1.20.1 工作树根目录（默认取环境变量 KUVA_BASE）')
    ap.add_argument('--check', action='store_true')
    ap.add_argument('--manifest', help='把「逐字相同」的文件清单写到这个文件')
    args = ap.parse_args()
    if args.base:
        BASE_ROOT = args.base
        json2lang_base = os.path.join(BASE_ROOT, json2lang.LANG_SUBDIR)
        assert os.path.isdir(json2lang_base)
    try:
        plan, stats = build_all()
    except BuildError as e:
        print('失败：%s' % e)
        sys.exit(2)

    existing = set(existing_managed())
    want = set(plan.files.keys())
    stale = sorted(existing - want)
    diff = [rel for rel, data in plan.files.items() if not same_file(rel, data)]
    print('生成 %d 个文件；要写 %d 个，要删 %d 个' % (len(want), len(diff), len(stale)))
    if args.check:
        for r in diff[:20]:
            print('  不一致：' + r)
        for r in stale[:20]:
            print('  多余：' + r)
        sys.exit(1 if (diff or stale) else 0)
    for rel in diff:
        p = os.path.join(OUT, rel)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, 'wb') as f:
            f.write(plan.files[rel])
    for rel in stale:
        os.remove(os.path.join(OUT, rel))
    # 清掉删空的目录
    for d in MANAGED_DIRS:
        root = os.path.join(OUT, d)
        for dp, dn, fn in os.walk(root, topdown=False):
            if not os.listdir(dp):
                os.rmdir(dp)
    if args.manifest:
        with io.open(args.manifest, 'w', encoding='utf-8', newline='\n') as f:
            for rel in sorted(plan.identical):
                f.write('%s  %s\n' % (hashlib.sha1(plan.files[rel]).hexdigest(), rel))
    lang = stats['lang']
    print('语言：' + '，'.join('%s %d' % (k, v['total']) for k, v in lang.items()))
    print('模型 %d 个（刷怪蛋改写 %d 个）；配方 %d 条；声音事件 %d 个（带衰减距离 %d 个）；指南改写 %d 个文件'
          % (stats['models'][0], stats['models'][1], stats['recipes'], stats['sounds'][0], stats['sounds'][1],
             stats['guide_changed']))
    print('逐字相同 %d 个' % len(plan.identical))
    if UNKNOWN_DISPLAY:
        print('display 里 1.12.2 不认的键（忽略）：%s' % sorted(UNKNOWN_DISPLAY))
    for (ri, lg, old), c in stats['hits'].items():
        print('  指南规则 %d %s %r：%d 处' % (ri + 1, lg, old, c))


if __name__ == '__main__':
    main()
