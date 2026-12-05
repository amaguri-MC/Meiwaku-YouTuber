#!/usr/bin/env python3
"""全アイテム・ブロック・実体・音のリソース（items/models/blockstates/textures/lang/loot/recipe/sounds）が揃っているか確認する。
出力: agent/tasks/props/assets_check.txt （終了コード 0=全部OK）"""
import json, os, re, sys
from lib import ROOT, ASSETS, DATA, TASKDIR, mk

JAVA = os.path.join(ROOT, 'src', 'props', 'main', 'java', 'dev', 'meiwaku', 'props')
out, bad = [], 0


def log(ok, msg):
    global bad
    if not ok: bad += 1
    out.append(('OK   ' if ok else 'NG   ') + msg)


def ids(java, pat):
    return re.findall(pat, open(os.path.join(JAVA, java), encoding='utf-8').read())


items = ids('ModItems.java', r'(?:reg|block)\("([a-z_]+)"')
blocks = ids('ModBlocks.java', r'reg\("([a-z_]+)"')
entities = ids('ModEntities.java', r'reg\("([a-z_]+)"')
sounds = ids('ModSounds.java', r'reg\("([a-z_]+)"')
lang = json.load(open(os.path.join(ROOT, 'agent', 'lang', 'props.json'), encoding='utf-8'))
sjson = json.load(open(os.path.join(ROOT, 'agent', 'sounds', 'props.json'), encoding='utf-8'))
out.append(f'items={len(items)} blocks={len(blocks)} entities={len(entities)} sounds={len(sounds)}')


def rid(s):
    ns, _, p = s.partition(':')
    return (ns if _ else 'minecraft'), p


def model_ok(model_id, seen=None):
    ns, p = rid(model_id)
    if ns == 'minecraft':
        return True  # バニラの親モデル（item/generated, block/block 等）
    f = os.path.join(ASSETS, 'models', p + '.json')
    if not os.path.exists(f):
        log(False, f'モデルが無い: {model_id}'); return False
    j = json.load(open(f, encoding='utf-8'))
    good = True
    for k, t in j.get('textures', {}).items():
        if t.startswith('#'): continue
        tn, tp = rid(t)
        if tn == 'meiwaku' and not os.path.exists(os.path.join(ASSETS, 'textures', tp + '.png')):
            log(False, f'テクスチャが無い: {t}（{model_id}）'); good = False
    if 'parent' in j:
        good = model_ok(j['parent']) and good
    return good


for n in items:
    f = os.path.join(ASSETS, 'items', n + '.json')
    if not os.path.exists(f):
        log(False, f'item {n}: items/{n}.json が無い'); continue
    j = json.load(open(f, encoding='utf-8'))
    m = j['model']['model']
    log(model_ok(m), f'item {n}: items/{n}.json → {m}')
    key = ('block.meiwaku.' if n in blocks else 'item.meiwaku.') + n
    log(key in lang, f'item {n}: lang {key}')
    if n in blocks:
        log('item.meiwaku.' + n in lang, f'item {n}: lang item.meiwaku.{n}')

for n in blocks:
    f = os.path.join(ASSETS, 'blockstates', n + '.json')
    if not os.path.exists(f):
        log(False, f'block {n}: blockstates/{n}.json が無い'); continue
    j = json.load(open(f, encoding='utf-8'))
    models = set()
    if 'variants' in j:
        for v in j['variants'].values():
            for e in (v if isinstance(v, list) else [v]):
                models.add(e['model'])
    for part in j.get('multipart', []):
        for e in (part['apply'] if isinstance(part['apply'], list) else [part['apply']]):
            models.add(e['model'])
    log(all(model_ok(m) for m in models), f'block {n}: blockstate → {len(models)} モデル')
    log(os.path.exists(os.path.join(DATA, 'loot_table', 'blocks', n + '.json')), f'block {n}: loot_table')
    log(n in items, f'block {n}: アイテムあり')
    log('block.meiwaku.' + n in lang, f'block {n}: lang block.meiwaku.{n}')

for n in entities:
    log('entity.meiwaku.' + n in lang, f'entity {n}: lang')
    if n == 'shopping_cart':
        for part in ('', '_body', '_fork', '_wheel'):
            log(model_ok('meiwaku:item/shopping_cart' + part), f'entity shopping_cart: 描画に使う item モデル shopping_cart{part}')
            log(os.path.exists(os.path.join(ASSETS, 'items', 'shopping_cart' + part + '.json')), f'entity shopping_cart: items/shopping_cart{part}.json')
        from PIL import Image as _I
        log(_I.open(os.path.join(ASSETS, 'textures', 'item', 'shopping_cart.png')).size == (64, 64), 'entity shopping_cart: テクスチャ 64x64')
    if n == 'paint_balloon':
        log(os.path.exists(os.path.join(ASSETS, 'items', 'paint_balloon.json')), 'entity paint_balloon: 描画に使う item 定義')

for n in sounds:
    ev = 'props.' + n
    log(ev in sjson, f'sound {n}: agent/sounds/props.json に {ev}')
    for s in (sjson.get(ev, {}).get('sounds') or []):
        nm = s['name'] if isinstance(s, dict) else s
        p = rid(nm)[1]
        log(os.path.exists(os.path.join(ASSETS, 'sounds', p + '.ogg')), f'sound {n}: ogg {p}.ogg')
    sub = sjson.get(ev, {}).get('subtitle')
    if sub: log(sub in lang, f'sound {n}: subtitle lang {sub}')

rd = os.path.join(DATA, 'recipe')
for f in sorted(os.listdir(rd)):
    j = json.load(open(os.path.join(rd, f), encoding='utf-8'))
    r = j['result']['id'].split(':')[1]
    log(r in items, f'recipe {f}: 結果 {r}')
tag = json.load(open(os.path.join(DATA, 'tags', 'block', 'seats.json')))
for v in tag['values']:
    if v.startswith('meiwaku:'):
        log(v.split(':')[1] in blocks, f'tag seats: {v}')
log(os.path.exists(os.path.join(TASKDIR, 'sheet.png')), 'sheet.png')

out.append(f'--- 失敗 {bad} 件 ---')
open(mk(os.path.join(TASKDIR, 'assets_check.txt')), 'w', encoding='utf-8').write('\n'.join(out) + '\n')
print('\n'.join(out[-1:]), len(out), 'lines')
sys.exit(1 if bad else 0)
