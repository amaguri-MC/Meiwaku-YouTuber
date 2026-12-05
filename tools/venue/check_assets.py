#!/usr/bin/env python3
"""全アイテム・ブロック・実体・音のリソース（items/models/blockstates/textures/lang/loot/sounds）が揃っているか確認する。
出力: agent/tasks/venue/assets_check.txt （終了コード 0=全部OK）"""
import json, os, re, sys
from lib import ROOT, ASSETS, DATA, TASKDIR, mk

JAVA = os.path.join(ROOT, 'src', 'venue', 'main', 'java', 'dev', 'meiwaku', 'venue')
out, bad = [], 0


def log(ok, msg):
    global bad
    if not ok: bad += 1
    out.append(('OK   ' if ok else 'NG   ') + msg)


def ids(java, pat):
    return re.findall(pat, open(os.path.join(JAVA, java), encoding='utf-8').read())


items = ids('VenueItems.java', r'(?:reg|block)\("([a-z_]+)"')
blocks = ids('VenueBlocks.java', r'reg\("([a-z_]+)"')
entities = ids('VenueEntities.java', r'reg\("([a-z_]+)"')
sounds = ids('VenueSounds.java', r'reg\("([a-z_]+)"')
lang = json.load(open(os.path.join(ROOT, 'agent', 'lang', 'venue.json'), encoding='utf-8'))
sjson = json.load(open(os.path.join(ROOT, 'agent', 'sounds', 'venue.json'), encoding='utf-8'))
out.append(f'items={len(items)} blocks={len(blocks)} entities={len(entities)} sounds={len(sounds)}')


def rid(s):
    ns, _, p = s.partition(':')
    return (ns if _ else 'minecraft'), p


def model_ok(model_id):
    ns, p = rid(model_id)
    if ns == 'minecraft': return True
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
    if 'parent' in j: good = model_ok(j['parent']) and good
    return good


for n in items:
    f = os.path.join(ASSETS, 'items', n + '.json')
    if not os.path.exists(f):
        log(False, f'item {n}: items/{n}.json が無い'); continue
    m = json.load(open(f, encoding='utf-8'))['model']['model']
    log(model_ok(m), f'item {n}: items/{n}.json → {m}')
    log('item.meiwaku.' + n in lang, f'item {n}: lang item.meiwaku.{n}')

for n in blocks:
    f = os.path.join(ASSETS, 'blockstates', n + '.json')
    if not os.path.exists(f):
        log(False, f'block {n}: blockstates/{n}.json が無い'); continue
    j = json.load(open(f, encoding='utf-8'))
    models = set(e['model'] for v in j['variants'].values() for e in (v if isinstance(v, list) else [v]))
    log(all(model_ok(m) for m in models), f'block {n}: blockstate → {len(models)} モデル（{len(j["variants"])} 状態）')
    if n != 'train_rail_marker':
        log(os.path.exists(os.path.join(DATA, 'loot_table', 'blocks', n + '.json')), f'block {n}: loot_table')
    log(n in items, f'block {n}: アイテムあり')
    log('block.meiwaku.' + n in lang, f'block {n}: lang block.meiwaku.{n}')

# blockstate のキーが、ブロックの状態定義と一致するか（Java のプロパティ宣言から）
PROPS = {'auto_door': {'facing': 4, 'open': 2, 'upper': 2}, 'noise_meter': {'facing': 4, 'level': 5}, 'ticket_gate': {'facing': 4, 'gate': 3},
         'fountain_core': {'phase': 3}, 'ufo_catcher': {'facing': 4, 'upper': 2, 'crane': 3}, 'train_rail_marker': {'index': 16},
         'hot_snack_case': {'facing': 4}, 'drink_bar': {'facing': 4}, 'punching_machine': {'facing': 4}, 'medal_pusher': {'facing': 4},
         'movie_seat': {'facing': 4}, 'movie_screen': {'facing': 4}, 'call_button': {}, 'vault_box': {}, 'gym_mat': {}}
for n, props in PROPS.items():
    j = json.load(open(os.path.join(ASSETS, 'blockstates', n + '.json'), encoding='utf-8'))
    need = 1
    for c in props.values(): need *= c
    log(len(j['variants']) == need, f'blockstate {n}: 状態数 {len(j["variants"])} == {need}')

for n in entities:
    log('entity.meiwaku.' + n in lang, f'entity {n}: lang')
    if n == 'train':
        for m in ('train_cab', 'train_body_closed', 'train_body_half', 'train_body_open'):
            log(os.path.exists(os.path.join(ASSETS, 'items', m + '.json')) and model_ok('meiwaku:item/' + m), f'entity train: 描画に使う item モデル {m}')

for n in sounds:
    ev = 'venue.' + n
    log(ev in sjson, f'sound {n}: agent/sounds/venue.json に {ev}')
    for s in (sjson.get(ev, {}).get('sounds') or []):
        nm = s['name'] if isinstance(s, dict) else s
        log(os.path.exists(os.path.join(ASSETS, 'sounds', rid(nm)[1] + '.ogg')), f'sound {n}: ogg {rid(nm)[1]}.ogg')
    sub = sjson.get(ev, {}).get('subtitle')
    if sub: log(sub in lang, f'sound {n}: subtitle lang {sub}')

log(os.path.exists(os.path.join(TASKDIR, 'sheet.png')), 'sheet.png')
log(os.path.exists(os.path.join(TASKDIR, 'seats_add.md')), 'seats_add.md（meiwaku:seats への追加）')
mix = json.load(open(os.path.join(ROOT, 'src', 'venue', 'main', 'resources', 'meiwaku.venue.mixins.json')))
for m in mix['mixins']:
    log(os.path.exists(os.path.join(JAVA, 'mixin', m + '.java')), f'mixin {m}')
out.append(f'--- 失敗 {bad} 件 ---')
open(mk(os.path.join(TASKDIR, 'assets_check.txt')), 'w', encoding='utf-8').write('\n'.join(out) + '\n')
print(out[-1], len(out), 'lines')
sys.exit(1 if bad else 0)
