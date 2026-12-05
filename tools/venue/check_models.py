#!/usr/bin/env python3
"""venue の全ブロック・アイテム・実体のモデル/テクスチャ突き合わせ（item/block モデルの検証）。
- 要素の座標が -16〜32 に収まる（外れるとモデルが読めず「テクスチャが反映されない」＝紫黒になる）
- 面の UV が 0〜16、face の texture が #参照で解決でき、実在する png が item/ か block/ にある（アトラス対象外のフォルダは不可）
- UV の範囲が png のサイズ内、回転の角度が 22.5 刻みで ±45 以内
- blockstate → model → texture、items 定義 → model、電車が使う item モデルまで連鎖で確認
出力: agent/tasks/venue/model_check.txt（終了コード 0=OK）"""
import json, os, sys
from PIL import Image
from lib import ASSETS, TASKDIR, mk

out, bad = [], 0


def log(ok, msg):
    global bad
    if not ok: bad += 1
    out.append(('OK   ' if ok else 'NG   ') + msg)


def rid(s):
    ns, _, p = s.partition(':')
    return (ns if _ else 'minecraft'), p


def check_model(mid, seen):
    ns, p = rid(mid)
    if ns == 'minecraft' or mid in seen: return
    seen.add(mid)
    f = os.path.join(ASSETS, 'models', p + '.json')
    if not os.path.exists(f):
        log(False, f'モデルが無い: {mid}'); return
    j = json.load(open(f, encoding='utf-8'))
    tex = j.get('textures', {})
    sizes = {}
    for k, t in tex.items():
        if t.startswith('#'): continue
        tn, tp = rid(t)
        if tn != 'meiwaku': continue
        top = tp.split('/')[0]
        ok = top in ('item', 'block') and os.path.exists(os.path.join(ASSETS, 'textures', tp + '.png'))
        log(ok, f'{mid}: texture {k}={t}（アトラス対象の item/ か block/ にある png）')
        if ok: sizes[k] = Image.open(os.path.join(ASSETS, 'textures', tp + '.png')).size
    nb = 0
    for i, e in enumerate(j.get('elements', [])):
        for v in e['from'] + e['to']:
            if v < -16 or v > 32:
                nb += 1; log(False, f'{mid}: element {i} の座標 {v} が -16〜32 の外（モデル読み込み失敗の原因）'); break
        for fname, face in e['faces'].items():
            r = face['texture']
            key = r[1:] if r.startswith('#') else None
            if key is None or key not in tex: log(False, f'{mid}: element {i} {fname} の texture {r} が未定義'); nb += 1; continue
            uv = face.get('uv')
            if uv and key in sizes:
                w, h = sizes[key]
                if min(uv) < 0 or max(uv[0], uv[2]) > 16 or max(uv[1], uv[3]) > 16 or uv[2] * w / 16 > w or uv[3] * h / 16 > h:
                    log(False, f'{mid}: element {i} {fname} の uv {uv} が範囲外'); nb += 1
        rot = e.get('rotation')
        if rot and (rot['angle'] not in (-45, -22.5, 0, 22.5, 45) or rot['axis'] not in 'xyz'):
            log(False, f'{mid}: element {i} の rotation {rot} が不正'); nb += 1
    log(nb == 0, f'{mid}: {len(j.get("elements", []))} 要素 / 座標・UV・回転 OK')
    if 'parent' in j: check_model(j['parent'], seen)


seen = set()
for f in sorted(os.listdir(os.path.join(ASSETS, 'items'))):
    j = json.load(open(os.path.join(ASSETS, 'items', f), encoding='utf-8'))
    check_model(j['model']['model'], seen)
for f in sorted(os.listdir(os.path.join(ASSETS, 'blockstates'))):
    j = json.load(open(os.path.join(ASSETS, 'blockstates', f), encoding='utf-8'))
    for v in j['variants'].values():
        for e in (v if isinstance(v, list) else [v]): check_model(e['model'], seen)
# 電車の描画（TrainRenderer）が使う item モデル（ITEM_MODEL コンポーネント → items/<id>.json）
src = open(os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'venue', 'client', 'java', 'dev', 'meiwaku', 'venue', 'client', 'TrainRenderer.java'), encoding='utf-8').read()
for m in ('train_cab', 'train_body_closed', 'train_body_half', 'train_body_open'):
    log(m in src and os.path.exists(os.path.join(ASSETS, 'items', m + '.json')), f'TrainRenderer が使う {m}: items/{m}.json あり')
out.append(f'--- 失敗 {bad} 件 ---')
open(mk(os.path.join(TASKDIR, 'model_check.txt')), 'w', encoding='utf-8').write('\n'.join(out) + '\n')
print('\n'.join(l for l in out if l.startswith('NG'))[:3000]); print(out[-1], len(out), 'lines')
sys.exit(1 if bad else 0)
