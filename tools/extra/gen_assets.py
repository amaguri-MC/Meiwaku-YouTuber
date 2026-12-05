#!/usr/bin/env python3
"""extra 担当のテクスチャ・モデル・blockstate・items・装備モデル・レシピ・lang を生成する。
使い方: python3 tools/extra/gen_assets.py   （音は gen_sounds.py、確認は check_assets.py、プレビューは make_sheet.py）"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image
from lib import *  # noqa

TEX_ITEM = os.path.join(ASSETS, 'textures', 'item')
TEX_BLOCK = os.path.join(ASSETS, 'textures', 'block')
TEX_EQUIP = os.path.join(ASSETS, 'textures', 'entity', 'equipment', 'humanoid')


def save16(cv, kind, name):
    path = mk(os.path.join(ASSETS, 'textures', kind, name + '.png'))
    cv.image().save(path)


# ================================================================ アイテムのドット絵
def art_pa_microphone():
    c = Canvas()
    # 持ち手（斜め）
    c.line(7, 8, 13, 14, '#33333c'); c.line(8, 8, 14, 14, '#4a4a56'); c.line(7, 9, 12, 14, '#26262e')
    c.line(10, 11, 11, 12, '#d8281f'); c.line(11, 11, 12, 12, '#f2503f')   # 赤い帯
    # ヘッド（金網の球）
    c.ellipse(5, 5, 3.6, 3.6, '#a9afb9')
    for (x, y) in ((3, 4), (5, 3), (7, 5), (4, 6), (6, 7), (5, 5), (3, 6)):
        c.px(x, y, '#6f7581')
    c.px(4, 3, '#e6e9ee'); c.px(3, 4, '#d3d7de')
    c.ellipse(6.5, 8, 1.6, 1.0, '#555b66')                                    # 首
    c.px(14, 15, '#33333c')
    c.outline()
    save16(c, 'item', 'pa_microphone')


def art_staff_uniform():
    c = Canvas()
    G, GD, GL = '#2fa34a', '#1f7a36', '#58c46d'
    c.line(5, 2, 7, 0, GD); c.line(10, 2, 8, 0, GD)                                   # 首ひも（V 字）
    c.rect(5, 2, 10, 7, G)                                                            # 胸当て
    c.poly([(3, 8), (12, 8), (13, 15), (2, 15)], G); c.rect(4, 7, 11, 8, G)           # スカート
    c.line(4, 7, 11, 7, GD)                                                           # ウエスト
    c.line(2, 7, 3, 7, GD); c.line(12, 7, 13, 7, GD); c.px(1, 8, GD); c.px(14, 8, GD)  # 腰ひも
    c.rect(6, 3, 7, 4, '#f4f4f4'); c.px(6, 3, '#d8281f')                              # 名札
    c.rect(5, 10, 10, 12, GL); c.line(5, 10, 10, 10, GD); c.line(7, 11, 7, 12, GD)     # ポケット
    c.line(5, 15, 10, 15, GD)
    c.outline()
    save16(c, 'item', 'staff_uniform')


def art_cardboard_box():
    c = Canvas()
    B, BD, BL, T = '#c9965a', '#9c6e3a', '#e0b078', '#ecd9a6'
    c.rect(2, 6, 13, 14, B)
    c.line(2, 14, 13, 14, BD); c.line(13, 6, 13, 14, BD)
    c.line(2, 6, 13, 6, BL)
    c.poly([(2, 6), (7, 3), (7, 6)], BL); c.poly([(13, 6), (8, 3), (8, 6)], '#b98746')   # フラップ
    c.rect(7, 3, 8, 14, T)                                                                 # テープ
    c.rect(3, 9, 6, 12, '#f4f4f4'); c.line(4, 10, 4, 11, '#d8281f'); c.px(5, 10, '#d8281f'); c.px(5, 11, '#d8281f')
    c.px(10, 11, BD); c.px(11, 11, BD); c.px(12, 10, BD)
    c.outline()
    save16(c, 'item', 'cardboard_box')


def art_slime_bucket():
    c = Canvas()
    S, SL, SD = '#6fd64a', '#a6f27f', '#3fa02b'
    c.line(3, 6, 4, 3, '#555b66'); c.line(4, 3, 8, 2, '#555b66'); c.line(8, 2, 12, 3, '#555b66'); c.line(12, 3, 13, 6, '#555b66')
    c.poly([(3, 6), (13, 6), (12, 14), (4, 14)], '#9aa1ab')
    c.rect(4, 8, 12, 9, '#7d848e'); c.line(3, 6, 12, 6, '#c9ced6')
    c.ellipse(8, 6, 5.2, 1.7, SD); c.ellipse(8, 5.6, 4.6, 1.3, S)                    # 口いっぱいのスライム
    c.rect(5, 7, 6, 11, S); c.rect(10, 7, 10, 12, S); c.px(5, 12, S); c.px(10, 13, S)  # たれ
    c.px(6, 5, SL); c.px(7, 5, SL); c.px(9, 6, SL)
    c.outline()
    save16(c, 'item', 'slime_bucket')


def art_smoke_bomb():
    c = Canvas()
    c.ellipse(7.5, 9.5, 5.6, 5.6, '#4a3f6b')
    for y in range(16):                                  # 虹色の斜め帯
        for x in range(16):
            if c.get(x, y) is None:
                continue
            k = (x + y) % 12
            col = {0: '#ff4a4a', 1: '#ff4a4a', 3: '#ffd23b', 4: '#ffd23b', 6: '#4cd964', 7: '#4cd964', 9: '#35b8ff', 10: '#35b8ff'}.get(k)
            if col and 6 <= y <= 12:
                c.px(x, y, col)
    c.ellipse(5.5, 7.5, 1.6, 1.2, '#ffffff', 190)
    c.rect(7, 3, 8, 4, '#6b4a2b')                        # 口
    c.line(9, 3, 11, 1, '#9a7a4a'); c.px(12, 1, '#ffb52e'); c.px(13, 0, '#ffe45e'); c.px(11, 0, '#ff7a2e'); c.px(13, 2, '#ffe45e')
    c.outline()
    save16(c, 'item', 'smoke_bomb')


# ================================================================ ブロック・立体モデルのテクスチャ
def steel(cv, hi='#d5dae1', lo='#6a7078'):
    pass


def build_pa_console():
    s = Sheet('pa_console', 'block')
    s.flat('steel_d', '#4a5058', 'metal'); s.flat('steel', '#8d949e', 'metal'); s.flat('steel_l', '#b9bfc8', 'metal')
    s.flat('rubber', '#26262c')

    def faders(cv):
        cv.rect(0, 0, 7, 7, '#2e323a')
        for i, col in enumerate(('#ff4a4a', '#ffd23b', '#4cd964', '#35b8ff')):
            x = 1 + i * 2
            cv.line(x, 1, x, 6, '#12141a')
            cv.px(x, 2 + (i * 3) % 4, col); cv.px(x, 3 + (i * 3) % 4, col)
    s.paint('faders', faders)

    def front(cv):
        cv.rect(0, 0, 7, 7, '#59606a')
        for x in (1, 3, 5):
            cv.px(x, 2, '#d8281f' if x == 1 else '#f2d12a' if x == 3 else '#4cd964'); cv.px(x, 5, '#2b2e35'); cv.px(x + 1 if x < 7 else x, 5, '#2b2e35')
        cv.line(0, 0, 7, 0, '#7a828d')
    s.paint('front', front)

    def lamp(cv):
        cv.rect(0, 0, 7, 7, '#ff4a4a')
        cv.rect(1, 1, 6, 6, '#ff2b2b'); cv.px(2, 2, '#ffd0d0'); cv.px(3, 2, '#ffd0d0')
    s.paint('lamp', lamp)

    def onair(cv):
        cv.rect(0, 0, 7, 7, '#7a1010')
        cv.rect(1, 2, 6, 5, '#f4f4f4')
        for x in (1, 3, 5): cv.px(x, 3, '#d8281f')
        for x in (2, 4, 6): cv.px(x, 4, '#d8281f')
    s.paint('onair', onair)

    def mesh(cv):
        cv.rect(0, 0, 7, 7, '#9aa0aa')
        for y in range(8):
            for x in range(8):
                if (x + y) % 2 == 0: cv.px(x, y, '#6f7581')
        cv.px(1, 1, '#e6e9ee')
    s.paint('mesh', mesh)
    s.save()
    t = lambda k: s.uv(k)
    els = [
        box([0, 0, 3], [16, 8, 16], {'sides': t('steel_d'), 'up': t('steel_d'), 'down': t('rubber'), 'north': t('front')}),
        box([0, 8, 3], [16, 10, 16], {'sides': t('steel'), 'up': t('steel_l'), 'down': t('steel_d')}),
        box([1, 10, 5], [15, 11, 12], {'up': t('faders'), 'sides': t('steel')}),
        box([1, 10, 12], [15, 12, 14], {'sides': t('steel'), 'up': t('steel_l'), 'north': t('front')}),
        box([1, 11, 5], [4, 12, 8], {'all': t('lamp')}),
        box([5, 11, 3], [11, 13, 4], {'north': t('onair'), 'sides': t('steel_d'), 'up': t('steel_d')}),
        box([11, 10, 13], [14, 11, 16], {'all': t('rubber')}),
        box([12, 11, 14], [13, 15, 15], {'all': t('rubber')}),
        box([11, 14, 13], [14, 16, 16], {'all': t('mesh')}),
        box([1, 8, 3], [3, 9, 4], {'all': t('lamp')}),
    ]
    write_json(os.path.join(ASSETS, 'models', 'block', 'pa_console.json'), model('meiwaku:block/pa_console', els))


def build_elevator_panel():
    s = Sheet('elevator_panel', 'block')
    # 盤面: 10x14（モデルの 10x14 ドットと 1:1）
    def face(cv):
        cv.rect(0, 0, 9, 13, '#8e959f')
        cv.rect(0, 0, 9, 0, '#c4cad2'); cv.rect(0, 13, 9, 13, '#5e656e'); cv.rect(0, 0, 0, 13, '#aab0b9'); cv.rect(9, 0, 9, 13, '#6c737c')
        cv.rect(2, 1, 7, 3, '#12161c')                                    # 階数表示
        for x, y in ((3, 2), (4, 2), (5, 2), (6, 2), (5, 1), (5, 3)):
            cv.px(x, y, '#ff7a2e')
        cv.rect(2, 5, 7, 7, '#2b2f37'); cv.rect(3, 5, 6, 6, '#ffe45e')    # 上ボタン（点灯）
        cv.line(4, 6, 5, 6, '#7a5a00'); cv.px(4, 5, '#7a5a00'); cv.px(5, 5, '#7a5a00')
        cv.rect(2, 8, 7, 10, '#2b2f37'); cv.rect(3, 8, 6, 9, '#c9ced6')   # 下ボタン
        cv.px(4, 9, '#5e656e'); cv.px(5, 9, '#5e656e')
        cv.rect(4, 11, 5, 12, '#d8281f'); cv.px(4, 11, '#ff7a6a')          # 非常ベル
    s.region('face', 0, 0, 10, 14, face)
    # 側面・背面のセルは 8x8 を右側（x=16,24）に置く
    for name, color, ox in (('side', '#6e757f', 16), ('back', '#4a5058', 24)):
        cv = Canvas(8)
        c = hexrgb(color)
        for y in range(8):
            for x in range(8):
                cv.px(x, y, shade(c, shade_for('metal', x, y)))
        s.im.paste(cv.image(), (ox, 0))
        s.cells[name] = (ox, 0, 8, 8)
    s.save()
    els = [
        box([3, 1, 14], [13, 15, 16], {'north': s.uv('face'), 'sides': s.uv('side'), 'up': s.uv('side'), 'down': s.uv('side'), 'south': s.uv('back')}),
    ]
    write_json(os.path.join(ASSETS, 'models', 'block', 'elevator_panel.json'), model('meiwaku:block/elevator_panel', els))


def build_alarm_clock():
    s = Sheet('alarm_clock', 'block')
    s.flat('red', '#d8281f', 'bright'); s.flat('red_d', '#8e1a14'); s.flat('bell', '#f2c12a', 'metal'); s.flat('bell_d', '#a8801a', 'metal')
    s.flat('gray', '#555b66', 'metal'); s.flat('dark', '#2b2b32')

    def clock_face(cv):
        cv.rect(0, 0, 7, 7, '#d8281f')
        cv.ellipse(3.5, 3.5, 3.4, 3.4, '#f7f4ea')
        for (x, y) in ((3, 0), (4, 0), (3, 7), (4, 7), (0, 3), (0, 4), (7, 3), (7, 4)):
            cv.px(x, y, '#2b2b32')
        cv.line(3, 3, 3, 1, '#2b2b32'); cv.line(4, 3, 5, 4, '#d8281f'); cv.px(3, 4, '#2b2b32'); cv.px(4, 3, '#2b2b32')
    s.paint('face', clock_face)

    def clock_face_ring(cv):
        cv.rect(0, 0, 7, 7, '#d8281f')
        cv.ellipse(3.5, 3.5, 3.4, 3.4, '#fff3c4')
        cv.line(3, 3, 6, 1, '#d8281f'); cv.line(4, 4, 1, 6, '#d8281f'); cv.px(3, 3, '#2b2b32'); cv.px(4, 4, '#2b2b32')
        for (x, y) in ((0, 3), (7, 4), (3, 0), (4, 7)): cv.px(x, y, '#ff7a2e')
    s.paint('face_ring', clock_face_ring)

    def lines(cv):
        cv.rect(0, 0, 7, 7, '#ffe45e'); cv.line(0, 7, 7, 0, '#ff7a2e'); cv.line(0, 6, 6, 0, '#ff7a2e')
    s.paint('shake', lines)
    s.save()
    t = s.uv
    def clock(face, tilt=None):
        rot = {'angle': tilt, 'axis': 'z', 'origin': [8, 0, 8]} if tilt else None
        def b(frm, to, tex):
            e = box(frm, to, tex)
            if rot: e['rotation'] = rot
            return e
        return [
            b([4, 1, 5], [12, 9, 11], {'sides': t('red'), 'up': t('red_d'), 'down': t('dark'), 'north': t(face)}),
            b([3, 0, 5.5], [5, 1, 6.5], {'all': t('dark')}), b([11, 0, 5.5], [13, 1, 6.5], {'all': t('dark')}),
            b([3, 0, 9.5], [5, 1, 10.5], {'all': t('dark')}), b([11, 0, 9.5], [13, 1, 10.5], {'all': t('dark')}),
            b([4, 9, 6], [7, 11, 10], {'all': t('bell')}), b([9, 9, 6], [12, 11, 10], {'all': t('bell_d')}),
            b([7.5, 10, 7.5], [8.5, 12, 8.5], {'all': t('gray')}), b([6.5, 11.5, 7], [9.5, 12.5, 9], {'all': t('dark')}),
            b([4, 8, 4.5], [12, 9, 5], {'all': t('red_d')}),
        ]
    write_json(os.path.join(ASSETS, 'models', 'block', 'alarm_clock.json'), model('meiwaku:block/alarm_clock', clock('face')))
    ring = clock('face_ring', 8)
    ring += [box([1, 8, 7], [3, 9, 9], {'all': t('shake')}), box([13, 8, 7], [15, 9, 9], {'all': t('shake')}),
             box([2, 11, 7], [3, 12, 9], {'all': t('shake')}), box([13, 11, 7], [14, 12, 9], {'all': t('shake')})]
    write_json(os.path.join(ASSETS, 'models', 'block', 'alarm_clock_ringing.json'), model('meiwaku:block/alarm_clock', ring))
    write_json(os.path.join(ASSETS, 'blockstates', 'alarm_clock.json'), {'multipart': [
        {'when': {'ringing': 'false'}, 'apply': {'model': 'meiwaku:block/alarm_clock'}},
        {'when': {'ringing': 'true'}, 'apply': {'model': 'meiwaku:block/alarm_clock_ringing'}},
    ]})


def art_trash_bag():
    c = Canvas()
    K, KD, KL = '#3b3f4a', '#23262e', '#5a6070'
    c.ellipse(8, 10, 5.6, 4.8, K)
    c.poly([(5, 7), (11, 7), (10, 3), (6, 3)], K)
    c.line(6, 3, 5, 1, KD); c.line(10, 3, 11, 1, KD); c.line(7, 3, 8, 1, KD)     # 結び口
    c.line(6, 5, 10, 5, '#d8281f'); c.line(6, 6, 10, 6, '#a81c14')               # しばるひも
    c.px(5, 9, KL); c.px(5, 10, KL); c.px(6, 8, KL); c.px(11, 12, KD); c.px(10, 13, KD)
    c.px(9, 10, '#d9dce4'); c.px(10, 9, '#9aa0aa')                               # はみ出たゴミ
    c.outline()
    save16(c, 'item', 'trash_bag')


def build_trash():
    s = Sheet('trash', 'block')
    s.flat('can', '#b8bfc9', 'metal'); s.flat('can_d', '#6a7078', 'metal'); s.flat('red', '#d8281f', 'bright')
    s.flat('paper', '#ecebe4', 'fabric'); s.flat('paper_d', '#bdbcb2', 'fabric')
    s.flat('bottle', '#7fc8e8', 'bright'); s.flat('cap', '#2f6fd8', 'bright')
    def bag(cv):
        cv.rect(0, 0, 7, 7, '#f2c12a')
        cv.rect(1, 2, 6, 5, '#d8281f'); cv.px(3, 3, '#fff3c4'); cv.px(4, 4, '#fff3c4')
    s.paint('bag', bag)
    s.flat('bag_d', '#a8801a', 'metal')
    s.save()
    t = s.uv
    kinds = {
        'can': [box([6, 0, 6.5], [9.5, 4, 10], {'sides': t('can'), 'up': t('can_d'), 'down': t('can_d')}),
                box([6, 1.2, 6.4], [9.6, 2.8, 10.1], {'sides': t('red')}),
                box([4, 0, 3], [7.5, 3.5, 4.8], {'all': t('can')})],
        'paper': [box([5, 0, 5], [9, 3, 9], {'all': t('paper')}), box([6, 3, 6], [8.5, 4, 8.5], {'all': t('paper_d')}),
                  box([9, 0, 7], [11.5, 2, 9.5], {'all': t('paper_d')}), box([3, 0, 8], [5, 1.5, 10], {'all': t('paper')})],
        'bottle': [box([3, 0, 6], [11, 2.5, 9.5], {'all': t('bottle')}), box([11, 0.7, 7], [13, 1.9, 8.4], {'all': t('cap')}),
                   box([6, 0.2, 5.9], [8, 2.3, 9.6], {'all': t('paper')})],
        'snack': [box([3.5, 0, 4], [12.5, 0.8, 11], {'up': t('bag'), 'sides': t('bag_d'), 'down': t('bag_d')}),
                  box([3.5, 0.8, 4], [12.5, 1.6, 4.8], {'all': t('bag_d')}), box([3.5, 0.8, 10.2], [12.5, 1.6, 11], {'all': t('bag_d')})],
    }
    variants = {}
    for k, els in kinds.items():
        write_json(os.path.join(ASSETS, 'models', 'block', 'trash_' + k + '.json'), model('meiwaku:block/trash', els))
        variants['kind=' + k] = {'model': 'meiwaku:block/trash_' + k}
    write_json(os.path.join(ASSETS, 'blockstates', 'trash.json'), {'variants': variants})


def build_slime_floor():
    cv = Canvas()
    base = (110, 214, 74)
    import random
    rnd = random.Random(7)
    for y in range(16):
        for x in range(16):
            a = 150 + rnd.randint(-12, 12)
            cv.px(x, y, base, a)
    for (x, y, r) in ((3, 4, 2.2), (11, 3, 1.6), (8, 10, 2.6), (13, 12, 1.5), (3, 13, 1.7)):
        cv.ellipse(x, y, r, r * 0.8, (170, 244, 130), 190)
        cv.px(round(x - r * 0.5), round(y - r * 0.4), (235, 255, 220), 235)
    cv.rect(0, 0, 15, 0, (70, 170, 50), 180); cv.rect(0, 15, 15, 15, (70, 170, 50), 180)
    cv.rect(0, 0, 0, 15, (70, 170, 50), 180); cv.rect(15, 0, 15, 15, (70, 170, 50), 180)
    save16(cv, 'block', 'slime_floor')
    face = lambda uv: {'uv': uv, 'texture': '#0'}
    el = {'from': [0, 0, 0], 'to': [16, 1, 16], 'faces': {
        'up': face([0, 0, 16, 16]), 'down': face([0, 0, 16, 16]),
        'north': face([0, 0, 16, 1]), 'south': face([0, 0, 16, 1]), 'east': face([0, 0, 16, 1]), 'west': face([0, 0, 16, 1])}}
    write_json(os.path.join(ASSETS, 'models', 'block', 'slime_floor.json'), {
        'parent': 'minecraft:block/block', 'textures': {'0': 'meiwaku:block/slime_floor', 'particle': 'meiwaku:block/slime_floor'},
        'elements': [el]})
    write_json(os.path.join(ASSETS, 'blockstates', 'slime_floor.json'), {'variants': {'': {'model': 'meiwaku:block/slime_floor'}}})


def build_rolling_chair():
    s = Sheet('rolling_chair', 'item')
    s.flat('seat', '#2f6fd8', 'fabric'); s.flat('seat_d', '#214d9a', 'fabric'); s.flat('seat_l', '#5b93f0', 'fabric')
    s.flat('metal', '#a3a9b0', 'metal'); s.flat('metal_d', '#5e646b', 'metal'); s.flat('black', '#26262c'); s.flat('wheel', '#3a3a42')
    s.flat('red', '#d8281f', 'bright')
    s.save()
    t = s.uv
    els = [
        box([7, 2, 7], [9, 4, 9], {'all': t('metal_d')}),                                  # ハブ
        box([1, 2, 7.2], [15, 3, 8.8], {'all': t('metal')}), box([7.2, 2, 1], [8.8, 3, 15], {'all': t('metal')}),   # 脚（十字）
        box([0.5, 0, 6.8], [2.5, 2, 9.2], {'all': t('wheel')}), box([13.5, 0, 6.8], [15.5, 0 + 2, 9.2], {'all': t('wheel')}),
        box([6.8, 0, 0.5], [9.2, 2, 2.5], {'all': t('wheel')}), box([6.8, 0, 13.5], [9.2, 2, 15.5], {'all': t('wheel')}),
        box([7.2, 4, 7.2], [8.8, 8, 8.8], {'all': t('metal')}),                            # ガスシリンダー
        box([3, 8, 3], [13, 10, 13], {'up': t('seat_l'), 'sides': t('seat'), 'down': t('seat_d')}),   # 座面
        box([4, 10, 2], [12, 16, 4], {'sides': t('seat'), 'north': t('seat_d'), 'south': t('seat_l'), 'up': t('seat_l'), 'down': t('seat_d')}),  # 背もたれ（北側）
        box([2, 10, 5], [3, 12, 11], {'all': t('black')}), box([13, 10, 5], [14, 12, 11], {'all': t('black')}),     # 肘掛け
        box([2, 9, 6], [3, 10, 8], {'all': t('metal_d')}), box([13, 9, 6], [14, 10, 8], {'all': t('metal_d')}),
        box([7.5, 6, 7.5], [8.5, 7, 8.5], {'all': t('red')}),                                                    # レバー
    ]
    write_json(os.path.join(ASSETS, 'models', 'item', 'rolling_chair.json'),
               model('meiwaku:item/rolling_chair', els, display=DISPLAY_ENTITY))


# ================================================================ 装備（エプロン・段ボール）
def build_equipment():
    G, GD, GL = (47, 163, 74, 255), (31, 122, 54, 255), (88, 196, 109, 255)
    im = Image.new('RGBA', (64, 32), (0, 0, 0, 0))

    def rect(x1, y1, x2, y2, c):
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1):
                im.putpixel((x, y), c)
    # 体: 前 (20,20)-(27,31)、右 (16,20)-(19,31)、左 (28,20)-(31,31)、後 (32,20)-(39,31)
    rect(20, 20, 27, 31, G)                       # 前面（エプロン）
    rect(22, 21, 25, 22, (244, 244, 244, 255)); im.putpixel((23, 21), (216, 40, 31, 255)); im.putpixel((24, 21), (216, 40, 31, 255))  # 名札
    rect(21, 26, 26, 29, GL); rect(21, 26, 26, 26, GD)                                              # ポケット
    rect(20, 24, 27, 24, GD)                       # ウエスト
    rect(16, 24, 19, 31, G); rect(28, 24, 31, 31, G)    # 横（スカート側のみ）
    rect(16, 24, 19, 24, GD); rect(28, 24, 31, 24, GD)
    rect(32, 24, 39, 24, GD); rect(32, 25, 39, 25, G)     # 背中: 腰ひもだけ
    rect(34, 20, 35, 23, GD); rect(37, 20, 38, 23, GD)    # 背中の首ひも
    rect(20, 16, 27, 19, G)                       # 肩の上（首ひも）
    rect(21, 16, 22, 19, GD); rect(25, 16, 26, 19, GD)
    mk(os.path.join(TEX_EQUIP, 'staff_uniform.png')); im.save(os.path.join(TEX_EQUIP, 'staff_uniform.png'))
    write_json(os.path.join(ASSETS, 'equipment', 'staff_uniform.json'), {'layers': {'humanoid': [{'texture': 'meiwaku:staff_uniform'}]}})

    # 段ボール: 頭 (0,8)-(31,15) の側面、(8,0)-(15,7) 上、(16,0)-(23,7) 下
    B, BD, BL, T = (201, 150, 90, 255), (156, 110, 58, 255), (224, 176, 120, 255), (236, 217, 166, 255)
    im2 = Image.new('RGBA', (64, 32), (0, 0, 0, 0))

    def rect2(x1, y1, x2, y2, c):
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1):
                im2.putpixel((x, y), c)
    rect2(0, 8, 31, 15, B)
    for x in range(0, 32):
        im2.putpixel((x, 8), BL); im2.putpixel((x, 15), BD)
    for x0 in (0, 8, 16, 24):
        for y in range(8, 16): im2.putpixel((x0 if x0 else 0, y), BD) if x0 else None
    rect2(8, 0, 15, 7, BL); rect2(11, 0, 12, 7, T); rect2(8, 3, 15, 4, T)          # 上: テープの十字
    rect2(16, 0, 23, 7, BD)
    rect2(11, 8, 12, 12, T)                                                          # 前: テープ
    rect2(9, 12, 14, 14, (244, 244, 244, 255)); rect2(10, 13, 13, 13, (216, 40, 31, 255))  # ワレモノ札
    rect2(9, 10, 14, 10, (46, 30, 18, 255))                                          # のぞき穴（細いスリット）
    rect2(2, 11, 5, 13, (244, 244, 244, 255)); rect2(2, 11, 5, 11, (216, 40, 31, 255))        # 横の札
    rect2(26, 9, 29, 11, T)
    im2.save(os.path.join(TEX_EQUIP, 'cardboard_box.png'))
    write_json(os.path.join(ASSETS, 'equipment', 'cardboard_box.json'), {'layers': {'humanoid': [{'texture': 'meiwaku:cardboard_box'}]}})

    # 手に持った/インベントリ用の立体モデル（段ボール箱）
    s = Sheet('cardboard_box_model', 'item')
    s.flat('box', '#c9965a', 'grain'); s.flat('box_d', '#9c6e3a', 'grain'); s.flat('box_l', '#e0b078', 'grain'); s.flat('tape', '#ecd9a6', 'bright')

    def label(cv):
        cv.rect(0, 0, 7, 7, '#c9965a'); cv.rect(1, 2, 6, 6, '#f4f4f4'); cv.rect(1, 2, 6, 2, '#d8281f'); cv.px(3, 4, '#d8281f'); cv.px(4, 4, '#d8281f')
    s.paint('label', label)
    s.save()
    t = s.uv
    els = [box([1, 0, 1], [15, 12, 15], {'sides': t('box'), 'up': t('box_l'), 'down': t('box_d'), 'north': t('label')}),
           box([7, 12, 1], [9, 12.2, 15], {'all': t('tape')}), box([1, 12, 7], [15, 12.2, 9], {'all': t('tape')}),
           box([0.8, 6, 7], [15.2, 7, 9], {'sides': t('tape'), 'up': None, 'down': None}),
           box([1, 12, 1], [8, 13, 8], {'all': t('box_l')}), box([8, 12, 8], [15, 13, 15], {'all': t('box_l')})]
    write_json(os.path.join(ASSETS, 'models', 'item', 'cardboard_box.json'),
               model('meiwaku:item/cardboard_box_model', els, display={
                   'gui': {'rotation': [30, 225, 0], 'translation': [0, -1, 0], 'scale': [0.62, 0.62, 0.62]},
                   'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.4, 0.4, 0.4]},
                   'fixed': {'rotation': [0, 0, 0], 'translation': [0, -3, 0], 'scale': [0.5, 0.5, 0.5]},
                   'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]},
                   'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 2, 0], 'scale': [0.4, 0.4, 0.4]},
                   'head': {'rotation': [0, 0, 0], 'translation': [0, 14, 0], 'scale': [1, 1, 1]}}))


# ================================================================ モデル/アイテム定義/blockstate
def flat_item_model(name):
    write_json(os.path.join(ASSETS, 'models', 'item', name + '.json'),
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'meiwaku:item/' + name}})


def item_def(name, model_id):
    write_json(os.path.join(ASSETS, 'items', name + '.json'), {'model': {'type': 'minecraft:model', 'model': model_id}})


def facing_blockstate(name):
    write_json(os.path.join(ASSETS, 'blockstates', name + '.json'), {'variants': {
        'facing=north': {'model': 'meiwaku:block/' + name, 'y': 0},
        'facing=east': {'model': 'meiwaku:block/' + name, 'y': 90},
        'facing=south': {'model': 'meiwaku:block/' + name, 'y': 180},
        'facing=west': {'model': 'meiwaku:block/' + name, 'y': 270}}})


def build_defs():
    for n in ('pa_microphone', 'staff_uniform', 'slime_bucket', 'smoke_bomb', 'trash_bag'):
        flat_item_model(n); item_def(n, 'meiwaku:item/' + n)
    item_def('cardboard_box', 'meiwaku:item/cardboard_box')
    item_def('rolling_chair', 'meiwaku:item/rolling_chair')
    for n in ('pa_console', 'elevator_panel', 'alarm_clock'):
        item_def(n, 'meiwaku:block/' + n)
    facing_blockstate('pa_console'); facing_blockstate('elevator_panel')


def recipes():
    def shaped(name, pattern, key, count=1, cat='misc'):
        write_json(os.path.join(DATA, 'recipe', name + '.json'), {
            'type': 'minecraft:crafting_shaped', 'category': cat, 'pattern': pattern, 'key': key,
            'result': {'id': 'meiwaku:' + name, 'count': count}})

    def shapeless(name, ingredients, count=1):
        write_json(os.path.join(DATA, 'recipe', name + '.json'), {
            'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': ingredients,
            'result': {'id': 'meiwaku:' + name, 'count': count}})
    shaped('pa_microphone', [' I ', ' S ', ' R '], {'I': 'minecraft:iron_ingot', 'S': 'minecraft:stick', 'R': 'minecraft:redstone'})
    shaped('pa_console', ['III', 'RNR', 'III'], {'I': 'minecraft:iron_ingot', 'R': 'minecraft:redstone', 'N': 'minecraft:note_block'})
    shaped('staff_uniform', ['W W', 'WGW', 'WWW'], {'W': 'minecraft:white_wool', 'G': 'minecraft:green_dye'})
    shaped('elevator_panel', [' B ', 'IRI', ' I '], {'B': 'minecraft:stone_button', 'I': 'minecraft:iron_ingot', 'R': 'minecraft:redstone'})
    shaped('rolling_chair', ['WW', 'WW', 'II'], {'W': 'minecraft:white_wool', 'I': 'minecraft:iron_ingot'})
    shaped('cardboard_box', ['PPP', 'P P', 'PPP'], {'P': 'minecraft:paper'})
    shaped('alarm_clock', [' B ', 'ICI', ' I '], {'B': 'minecraft:bell', 'C': 'minecraft:clock', 'I': 'minecraft:iron_ingot'})
    shapeless('slime_bucket', ['minecraft:bucket', 'minecraft:slime_ball', 'minecraft:slime_ball', 'minecraft:slime_ball', 'minecraft:slime_ball'])
    shapeless('smoke_bomb', ['minecraft:gunpowder', 'minecraft:gunpowder', 'minecraft:red_dye', 'minecraft:yellow_dye', 'minecraft:blue_dye'], 2)


def lang():
    from gen_sounds import SOUNDS
    d = {
        'item.meiwaku.pa_microphone': '放送用マイク',
        'item.meiwaku.staff_uniform': '店員のエプロン',
        'item.meiwaku.cardboard_box': '段ボール箱',
        'item.meiwaku.slime_bucket': 'スライムバケツ',
        'item.meiwaku.smoke_bomb': '煙玉',
        'item.meiwaku.trash_bag': 'ゴミ袋',
        'block.meiwaku.trash': 'ゴミ',
        'meiwaku.extra.trash.picked': 'ゴミを拾った！',
        'meiwaku.extra.trash.empty': 'ゴミ袋はからっぽだ',
        'meiwaku.extra.cleanup.shelf': '商品棚を元に戻した！',
        'item.meiwaku.rolling_chair': 'キャスター椅子',
        'item.meiwaku.pa_console': '放送卓',
        'item.meiwaku.elevator_panel': 'エレベーター操作盤',
        'item.meiwaku.alarm_clock': '爆音目覚まし',
        'block.meiwaku.pa_console': '放送卓',
        'block.meiwaku.elevator_panel': 'エレベーター操作盤',
        'block.meiwaku.alarm_clock': '爆音目覚まし',
        'block.meiwaku.slime_floor': 'スライム床',
        'entity.meiwaku.rolling_chair': 'キャスター椅子',
        'entity.meiwaku.smoke_bomb': '煙玉',
        'meiwaku.extra.pa.on': '放送中！ 30秒間、チャットが館内に流れる',
        'meiwaku.extra.pa.off': '放送終了',
        'meiwaku.extra.pa.hint': '放送用マイクを持って右クリックで館内放送を始める',
        'meiwaku.extra.disguise.on': '店員になりすました！',
        'meiwaku.extra.disguise.busted': '偽店員だ！',
        'meiwaku.extra.quiz.none': '…今は誰にも質問されていない',
        'meiwaku.extra.elevator.single': 'エレベーターには操作盤が2か所以上（別の階にも）必要だ',
        'meiwaku.extra.elevator.moving': 'かごは移動中だ',
        'meiwaku.extra.elevator.all': '全階押した！',
        'meiwaku.extra.alarm.stopped': '目覚ましを止めた',
        'meiwaku.extra.cardboard.on': '段ボールをかぶった…動くな',
        'meiwaku.extra.cardboard.found': '…段ボールが動いた！？',
    }
    for name, (fn, sub) in SOUNDS.items():
        d['meiwaku.extra.sub.' + name] = sub
    write_json(os.path.join(LANGDIR, 'extra.json'), d)


def main():
    art_pa_microphone(); art_staff_uniform(); art_slime_bucket(); art_trash_bag(); build_trash(); art_smoke_bomb()
    build_pa_console(); build_elevator_panel(); build_alarm_clock(); build_slime_floor(); build_rolling_chair()
    build_equipment(); build_defs(); recipes(); lang()
    print('generated')


if __name__ == '__main__':
    main()
