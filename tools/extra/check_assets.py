#!/usr/bin/env python3
"""登録された全アイテム・ブロック・実体・音に、モデル/blockstate/items/テクスチャ/lang/レシピ/ogg が揃っているか確認する。
Java の登録（ExtraItems/ExtraBlocks/ExtraEntities/ExtraSounds）を正規表現で読み、結果を agent/tasks/extra/assets_check.txt に出す。"""
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from lib import ROOT, ASSETS, DATA, TASKDIR, LANGDIR

JAVA = os.path.join(ROOT, 'src', 'extra', 'main', 'java', 'dev', 'meiwaku', 'extra')
OUT_LINES = []
bad = 0


def rd(name):
    return open(os.path.join(JAVA, name), encoding='utf-8').read()


def ok(msg):
    OUT_LINES.append('OK   ' + msg)


def ng(msg):
    global bad
    bad += 1
    OUT_LINES.append('NG   ' + msg)


def jload(path):
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def tex_exists(ref):
    ns, p = ref.split(':')
    return os.path.exists(os.path.join(ASSETS, 'textures', p + '.png'))


def model_path(ref):
    ns, p = ref.split(':')
    return os.path.join(ASSETS, 'models', p + '.json')


def check_model(ref, ctx):
    path = model_path(ref)
    if not os.path.exists(path):
        ng(f'{ctx}: model {ref} が無い')
        return
    m = jload(path)
    texs = m.get('textures', {})
    if not texs and 'parent' in m:
        ok(f'{ctx}: model {ref}（parent のみ）')
        return
    for k, v in texs.items():
        if v.startswith('#'):
            continue
        (ok if tex_exists(v) else ng)(f'{ctx}: model {ref} の texture {k}={v}' + ('' if tex_exists(v) else ' が無い'))
    n = len(m.get('elements', []))
    if 'elements' in m:
        # 全面の uv がテクスチャの範囲内か
        ts = 16
        if 'texture_size' in m:
            ng(f'{ctx}: model {ref} に texture_size がある（26.2 の CuboidModel は無視する→UV がずれて未テクスチャ表示になる）')
        badf = 0
        for e in m['elements']:
            for f in e['faces'].values():
                u = f['uv']
                if min(u) < 0 or max(u) > ts:
                    badf += 1
        (ok if badf == 0 else ng)(f'{ctx}: model {ref} elements={n}, uv 範囲外={badf}')


def main():
    lang = jload(os.path.join(LANGDIR, 'extra.json'))
    items = re.findall(r'(?:reg|block)\("([a-z_]+)"', rd('ExtraItems.java'))
    blocks = re.findall(r'reg\("([a-z_]+)"', rd('ExtraBlocks.java'))
    ents = re.findall(r'reg\("([a-z_]+)"', rd('ExtraEntities.java'))
    sounds = re.findall(r'reg\("([a-z_]+)"', rd('ExtraSounds.java'))
    OUT_LINES.append(f'items={len(items)} blocks={len(blocks)} entities={len(ents)} sounds={len(sounds)}')
    block_items = set(re.findall(r'block\("([a-z_]+)"', rd('ExtraItems.java')))

    for n in items:
        p = os.path.join(ASSETS, 'items', n + '.json')
        if not os.path.exists(p):
            ng(f'item {n}: items/{n}.json が無い')
            continue
        d = jload(p)
        ref = d['model']['model']
        ok(f'item {n}: items/{n}.json → {ref}')
        check_model(ref, f'item {n}')
        key = ('block.' if n in block_items else 'item.') + 'meiwaku.' + n
        (ok if key in lang else ng)(f'item {n}: lang {key}')
        if n in block_items:
            k2 = 'item.meiwaku.' + n
            (ok if k2 in lang else ng)(f'item {n}: lang {k2}')
        rp = os.path.join(DATA, 'recipe', n + '.json')
        if n == 'trash_bag':
            ok('item trash_bag: レシピ無し（ショップで 50 円。channel の ShopCatalog に ID meiwaku:trash_bag を登録）')
        else:
            (ok if os.path.exists(rp) else ng)(f'item {n}: recipe')
        # 装備
        if n in ('staff_uniform', 'cardboard_box'):
            ep = os.path.join(ASSETS, 'equipment', n + '.json')
            if os.path.exists(ep):
                e = jload(ep)
                for layer in e['layers']['humanoid']:
                    t = layer['texture']
                    path = os.path.join(ASSETS, 'textures', 'entity', 'equipment', 'humanoid', t.split(':')[1] + '.png')
                    (ok if os.path.exists(path) else ng)(f'item {n}: equipment/{n}.json → texture {t}')
            else:
                ng(f'item {n}: equipment/{n}.json が無い')

    for n in blocks:
        p = os.path.join(ASSETS, 'blockstates', n + '.json')
        if not os.path.exists(p):
            ng(f'block {n}: blockstates/{n}.json が無い')
            continue
        d = jload(p)
        refs = []
        if 'variants' in d:
            for v in d['variants'].values():
                for x in (v if isinstance(v, list) else [v]):
                    refs.append(x['model'])
        for part in d.get('multipart', []):
            a = part['apply']
            for x in (a if isinstance(a, list) else [a]):
                refs.append(x['model'])
        ok(f'block {n}: blockstates/{n}.json → {sorted(set(refs))}')
        for r in sorted(set(refs)):
            check_model(r, f'block {n}')
        key = 'block.meiwaku.' + n
        (ok if key in lang else ng)(f'block {n}: lang {key}')

    for n in ents:
        key = 'entity.meiwaku.' + n
        (ok if key in lang else ng)(f'entity {n}: lang {key}')
        if n == 'smoke_bomb':
            (ok if os.path.exists(os.path.join(ASSETS, 'items', 'smoke_bomb.json')) else ng)('entity smoke_bomb: 描画はアイテム smoke_bomb のモデル')
        if n == 'rolling_chair':
            (ok if os.path.exists(os.path.join(ASSETS, 'models', 'item', 'rolling_chair.json')) else ng)('entity rolling_chair: 描画はアイテム rolling_chair の立体モデル')

    sj = jload(os.path.join(ROOT, 'agent', 'sounds', 'extra.json'))
    for n in sounds:
        ev = 'extra.' + n
        if ev not in sj:
            ng(f'sound {n}: agent/sounds/extra.json に {ev} が無い')
            continue
        for s in sj[ev]['sounds']:
            name = s['name'] if isinstance(s, dict) else s
            f = os.path.join(ASSETS, 'sounds', name.split(':')[1] + '.ogg')
            (ok if os.path.exists(f) else ng)(f'sound {n}: {name}.ogg' + ('' if os.path.exists(f) else ' が無い'))
        sub = sj[ev].get('subtitle')
        (ok if sub in lang else ng)(f'sound {n}: lang {sub}')

    # Java で使っている translatable キーが lang にあるか
    keys = set()
    for dirpath, _, files in os.walk(JAVA):
        for fn in files:
            if fn.endswith('.java'):
                keys |= set(re.findall(r'translatable\("([^"]+)"', open(os.path.join(dirpath, fn), encoding='utf-8').read()))
    for k in sorted(keys):
        (ok if k in lang else ng)(f'lang {k}（Java の translatable）')

    OUT_LINES.append(f'--- NG: {bad} 件 ---')
    with open(os.path.join(TASKDIR, 'assets_check.txt'), 'w', encoding='utf-8') as f:
        f.write('\n'.join(OUT_LINES) + '\n')
    print('\n'.join(l for l in OUT_LINES if l.startswith('NG') or l.startswith('---') or l.startswith('items')))
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
