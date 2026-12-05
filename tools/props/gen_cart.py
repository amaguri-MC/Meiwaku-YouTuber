"""ショッピングカート（実体）のモデル・テクスチャ・プレビューを生成する。
  models/item/shopping_cart.json        … アイテム用（かご＋静止した4輪）
  models/item/shopping_cart_body.json   … 実体用の本体（キャスター無し）
  models/item/shopping_cart_fork.json   … キャスターの首振り部（原点=旋回軸）
  models/item/shopping_cart_wheel.json  … 車輪（原点=車軸。X軸まわりに回す）
  items/shopping_cart_{body,fork,wheel}.json … 実体描画で ITEM_MODEL に指定する定義
  textures/item/shopping_cart.png       … 64x64。金網=透明抜き、金属の光沢、赤い樹脂、ロゴ札
  agent/tasks/props/cart_preview.png    … 3方向（斜め前・横・斜め後ろ）。モデル JSON を UV どおりに貼って描画
座標はモデル px（16 = 1ブロック）。前=+z、カートの足元=y 0。実体の描画（ShoppingCartRenderer）と同じ組み立て。"""
import json, math, os
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from lib import ASSETS, TASKDIR, mk

TEX = 'meiwaku:item/shopping_cart'
REG = {  # 名前: (x, y, w, h) 64x64 テクスチャ上の領域（px）
    'MESH': (0, 0, 32, 32), 'CHROME': (32, 0, 16, 16), 'RED': (48, 0, 16, 16), 'TREAD': (32, 16, 16, 16),
    'PLAST': (48, 16, 16, 16), 'LOGO': (0, 32, 32, 16), 'SEAT': (0, 48, 32, 16), 'HUB': (32, 32, 16, 16),
    'STEEL': (48, 32, 16, 16), 'SEATB': (32, 48, 16, 16),
}
PIVOT_Y = 3.5      # キャスター旋回軸の高さ
AXLE_Y = 1.4       # 車軸（車輪中心）の高さ
WHEELS = [(3.0, -0.5, False), (13.0, -0.5, False), (3.5, 18.0, True), (12.5, 18.0, True)]  # x, z, 前輪(首振り)か

# ------------------------------------------------------------------ テクスチャ
def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def paint_texture():
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px = im.load()

    def region(name):
        x, y, w, h = REG[name]
        return x, y, w, h

    # --- 金網（透明抜き）: 針金 2px、8px 周期。針金は左・下の縁に寄せる（面の切り出しは左下基準）
    x0, y0, w, h = region('MESH')
    HI, MID, LO = (236, 241, 247), (186, 194, 205), (104, 114, 130)
    for y in range(h):
        for x in range(w):
            vx, vy = x % 8, y % 8
            wireV, wireH = vx in (0, 1), vy in (6, 7)
            if not (wireV or wireH):
                continue
            c = MID
            if wireV and not wireH:
                c = HI if vx == 0 else LO
            elif wireH and not wireV:
                c = HI if vy == 6 else LO
            else:
                c = (250, 252, 255) if (vx == 0 and vy == 6) else MID
            px[x0 + x, y0 + y] = c + (255,)
    # --- クローム（縦グラデ＋ハイライト帯＋床の映り込み。縁は暗い青鋼色で黒一色にしない）
    x0, y0, w, h = region('CHROME')
    rows = [(62, 72, 90), (246, 249, 252), (222, 230, 240), (190, 202, 216), (160, 174, 192), (138, 152, 172),
            (120, 134, 154), (108, 122, 142), (104, 118, 138), (112, 124, 140), (132, 136, 142), (156, 150, 140),
            (176, 164, 146), (150, 150, 156), (110, 120, 138), (58, 66, 84)]
    for y in range(h):
        for x in range(w):
            c = rows[y]
            if x in (0, w - 1):
                c = lerp(c, (58, 66, 84), 0.55)
            elif x in (1, w - 2):
                c = lerp(c, (255, 255, 255), 0.08) if y < 8 else lerp(c, (40, 50, 70), 0.12)
            px[x0 + x, y0 + y] = c + (255,)
    # --- 赤い樹脂（持ち手）
    x0, y0, w, h = region('RED')
    rrows = [(112, 16, 24), (214, 46, 44), (246, 118, 104), (255, 190, 170), (236, 92, 82), (214, 48, 46), (198, 34, 38),
             (186, 28, 34), (176, 24, 32), (168, 22, 32), (160, 22, 34), (152, 20, 34), (160, 24, 36), (176, 34, 42),
             (150, 22, 34), (96, 12, 24)]
    for y in range(h):
        for x in range(w):
            c = rrows[y]
            if x in (0, w - 1):
                c = lerp(c, (96, 12, 24), 0.5)
            px[x0 + x, y0 + y] = c + (255,)
    # --- ゴム（タイヤ）
    x0, y0, w, h = region('TREAD')
    for y in range(h):
        for x in range(w):
            c = (52, 56, 66) if (x % 4) else (70, 76, 90)
            if y in (0, h - 1):
                c = (34, 38, 50)
            elif y in (1, 2):
                c = lerp(c, (110, 118, 134), 0.35)
            px[x0 + x, y0 + y] = c + (255,)
    # --- 灰色の樹脂
    x0, y0, w, h = region('PLAST')
    for y in range(h):
        for x in range(w):
            t = y / (h - 1)
            c = lerp((206, 212, 222), (128, 136, 152), t)
            if y == 0 or y == h - 1 or x in (0, w - 1):
                c = (76, 84, 102)
            elif y == 1:
                c = (232, 237, 244)
            px[x0 + x, y0 + y] = c + (255,)
    # --- ハブ（車輪の側面）: 銀の円板に切り欠き（回転が見える）
    x0, y0, w, h = region('HUB')
    for y in range(h):
        for x in range(w):
            c = lerp((176, 186, 202), (110, 120, 140), y / (h - 1))
            d = math.hypot(x - 7.5, y - 7.5)
            if d > 7.2:
                c = (64, 72, 90)
            elif d > 5.2:
                c = lerp(c, (60, 66, 82), 0.35)
            if d < 2.2:
                c = (232, 238, 246)
            if abs(x - 7.5) < 1.2 and 2.0 < (7.5 - y) < 6.0:   # 上向きの目印（黄）
                c = (240, 200, 60)
            px[x0 + x, y0 + y] = c + (255,)
    # --- 暗い鋼（首振りフォーク）
    x0, y0, w, h = region('STEEL')
    for y in range(h):
        for x in range(w):
            c = lerp((142, 152, 170), (76, 86, 106), y / (h - 1))
            if y in (0, h - 1) or x in (0, w - 1):
                c = (52, 60, 78)
            elif y == 1:
                c = (190, 200, 214)
            px[x0 + x, y0 + y] = c + (255,)
    # --- 子ども座席（淡い青の樹脂。足穴は透明、ベルト付き）
    x0, y0, w, h = region('SEAT')
    for y in range(h):
        for x in range(w):
            c = lerp((142, 196, 240), (84, 140, 206), y / (h - 1))
            if y in (0, h - 1) or x in (0, w - 1):
                c = (48, 86, 138)
            elif y == 1:
                c = (206, 232, 252)
            elif x == 1:
                c = lerp(c, (230, 244, 255), 0.35)
            px[x0 + x, y0 + y] = c + (255,)
    for cx in (9.5, 22.5):                      # 足穴
        for y in range(h):
            for x in range(w):
                if ((x - cx) / 5.2) ** 2 + ((y - 10.5) / 3.7) ** 2 <= 1.0:
                    px[x0 + x, y0 + y] = (0, 0, 0, 0)
                elif ((x - cx) / 6.2) ** 2 + ((y - 10.5) / 4.6) ** 2 <= 1.0:
                    px[x0 + x, y0 + y] = (44, 78, 126, 255)
    for x in range(2, w - 2):                   # ベルト
        px[x0 + x, y0 + 4] = (250, 214, 70, 255)
        px[x0 + x, y0 + 5] = (214, 164, 30, 255)
    for y in (3, 4, 5, 6):                      # バックル
        for x in (15, 16):
            px[x0 + x, y0 + y] = (232, 238, 246, 255)
    # --- 反対側の面用（座席の裏）
    x0, y0, w, h = region('SEATB')
    for y in range(h):
        for x in range(w):
            c = lerp((120, 170, 220), (70, 118, 184), y / (h - 1))
            if y in (0, h - 1) or x in (0, w - 1):
                c = (44, 78, 126)
            px[x0 + x, y0 + y] = c + (255,)
    # --- 店のロゴ札（白地・赤縁・「迷」「惑」の札）
    x0, y0, w, h = region('LOGO')
    tag = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    td = ImageDraw.Draw(tag)
    td.rectangle([0, 0, w - 1, h - 1], fill=(206, 40, 46, 255))
    td.rectangle([1, 1, w - 2, h - 2], fill=(250, 246, 236, 255))
    td.rectangle([1, 1, w - 2, 1], fill=(255, 255, 255, 255))
    td.rectangle([1, h - 2, w - 2, h - 2], fill=(226, 218, 200, 255))
    font = None
    for fp in ('/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc', '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'):
        if os.path.exists(fp):
            font = ImageFont.truetype(fp, 12, index=0)
            break
    for i, (ch, bg) in enumerate((('迷', (206, 40, 46)), ('惑', (34, 64, 120)))):
        bx = 2 + i * 15
        td.rectangle([bx, 2, bx + 13, h - 3], fill=bg + (255,))
        td.rectangle([bx, 2, bx + 13, 2], fill=lerp(bg, (255, 255, 255), 0.35) + (255,))
        if font:
            m = Image.new('L', (w, h), 0)
            ImageDraw.Draw(m).text((bx + 7, 8), ch, font=font, fill=255, anchor='mm')
            tag.paste(Image.new('RGBA', (w, h), (255, 255, 255, 255)), (0, 0), m)
    im.paste(tag, (x0, y0))
    path = mk(os.path.join(ASSETS, 'textures', 'item', 'shopping_cart.png'))
    im.save(path)
    return im


# ------------------------------------------------------------------ モデル（箱の組み立て）
def uvreg(name):
    x, y, w, h = REG[name]
    return [x / 4.0, y / 4.0, (x + w) / 4.0, (y + h) / 4.0]


FACES = ['north', 'east', 'south', 'west', 'up', 'down']


def box(a, b, mat, faces=None, rot=None, uv=None):
    """a, b: 対角の点。mat: 領域名。MESH は面の大きさに合わせて左下基準で切り出す（8uv=32px 以内）。"""
    (x1, y1, z1), (x2, y2, z2) = a, b
    size = {'north': (x2 - x1, y2 - y1), 'south': (x2 - x1, y2 - y1), 'east': (z2 - z1, y2 - y1),
            'west': (z2 - z1, y2 - y1), 'up': (x2 - x1, z2 - z1), 'down': (x2 - x1, z2 - z1)}
    f = {}
    for name in (faces or FACES):
        m = (uv or {}).get(name, mat) if isinstance((uv or {}).get(name, mat), str) else mat
        if m == 'MESH':
            ul, vh = size[name]
            assert ul <= 8.001 and vh <= 8.001, (a, b, name, ul, vh)
            f[name] = {'uv': [0, round(8 - vh, 3), round(ul, 3), 8], 'texture': '#0'}
        else:
            u = (uv or {}).get(name)
            f[name] = {'uv': u if isinstance(u, list) else uvreg(m), 'texture': '#0'}
    e = {'from': [round(v, 3) for v in a], 'to': [round(v, 3) for v in b], 'faces': f}
    if rot:
        e['rotation'] = rot
    return e


def body_elements():
    """前後 約26px・高さ 約18px・幅 約14px。側面は水平な上辺の1枚の金網板（底は前へ緩く上がる。0.1px 刻みの目に見えない継ぎ目）。"""
    E = []
    CH, RD = 'CHROME', 'RED'
    N = 11                      # 側面・底の分割数（2px 刻み）
    Z0 = -2.5                   # かごの後端
    TOP = 13.8                  # 側面の上辺（水平）
    for i in range(N):
        z0 = Z0 + 2.0 * i
        z1 = z0 + 2.0
        inset = 0.1 * i                     # 後ろ幅14 → 前幅12
        yt = 6.4 + 0.1 * i                  # 底面の上面（前へ 1px 上がる）
        wl, er = 1.0 + inset, 14.5 - inset  # 左右の壁の外側の位置
        E.append(box((wl, yt - 0.4, z0), (wl + 0.5, TOP, z1), 'MESH', faces=['east', 'west']))
        E.append(box((er, yt - 0.4, z0), (er + 0.5, TOP, z1), 'MESH', faces=['east', 'west']))
        E.append(box((wl - 0.1, TOP, z0), (wl + 0.6, TOP + 0.7, z1), CH))   # 上縁のパイプ（左）
        E.append(box((er - 0.1, TOP, z0), (er + 0.6, TOP + 0.7, z1), CH))   # 上縁のパイプ（右）
        for xa, xb in ((wl + 0.5, 8.0), (8.0, er)):                         # 底（金網）
            E.append(box((xa, yt - 0.4, z0), (xb, yt, z1), 'MESH', faces=['up', 'down']))
    # 後ろの壁（幅14）と上縁、前の扉（低く狭い・幅12）
    for xa, xb in ((1.5, 8.0), (8.0, 14.5)):
        E.append(box((xa, 6.0, -3.0), (xb, TOP, -2.5), 'MESH', faces=['north', 'south']))
    E.append(box((1.0, TOP, -3.4), (15.0, TOP + 0.7, -2.6), CH))
    for xa, xb in ((2.5, 8.0), (8.0, 13.5)):
        E.append(box((xa, 7.0, 19.5), (xb, 11.5, 20.0), 'MESH', faces=['north', 'south']))
    E.append(box((2.0, 11.5, 19.4), (14.0, 12.1, 20.1), CH))
    # 下のフレーム（レール）・バンパー
    for x in (2.2, 12.8):
        E.append(box((x, 4.9, -3.6), (x + 1.0, 5.7, 19.5), CH))
    E.append(box((2.2, 4.9, -4.0), (13.8, 5.7, -3.0), CH))
    E.append(box((2.2, 4.9, 18.6), (13.8, 5.7, 19.5), CH))
    E.append(box((2.4, 5.0, 19.5), (13.6, 5.6, 20.4), CH))
    for x in (2.2, 12.8):                                                    # 前の支柱（フレーム→かごの底）
        E.append(box((x, 5.7, 18.6), (x + 0.9, 6.9, 19.5), CH))
    # 下段の荷台（車輪の少し上、前後いっぱいの水平な網棚）
    for xa, xb in ((4.3, 8.0), (8.0, 11.7)):
        for k in range(5):
            z0 = -1.5 + 4.0 * k
            E.append(box((xa, 3.6, z0), (xb, 4.0, z0 + 4.0), 'MESH', faces=['up', 'down']))
    for x in (4.0, 11.4):
        E.append(box((x, 3.5, -1.5), (x + 0.6, 4.3, 18.5), CH))
        for z in (-1.5, 17.9):
            E.append(box((x, 4.3, z), (x + 0.6, 4.9, z + 0.6), CH))
    # 車輪とフレームをつなぐ細い金具（1px）
    for (wx, wz, _f) in WHEELS:
        E.append(box((wx - 0.45, PIVOT_Y, wz - 0.45), (wx + 0.45, 4.9, wz + 0.45), CH))
    # 後ろの柱（細く）と持ち手の赤いバー
    for x in (1.0, 14.1):
        E.append(box((x, 5.7, -4.3), (x + 0.9, 16.0, -3.4), CH))
    E.append(box((2.2, 16.0, -5.0), (13.8, 17.2, -3.0), RD))
    E.append(box((2.8, 17.2, -4.6), (13.2, 17.5, -3.4), RD))
    for x in (1.0, 13.8):
        E.append(box((x, 16.0, -5.0), (x + 1.2, 17.2, -3.0), CH))
    # 子ども用の折りたたみ座席（後ろ側のかごの内側に畳んだ板。足穴は透明）
    E.append(box((4.0, 8.6, -2.5), (12.0, 12.6, -1.9), 'SEAT', faces=['south'], uv={'south': uvreg('SEAT')}))
    E.append(box((4.0, 8.6, -2.5), (12.0, 12.6, -1.9), 'SEATB', faces=['north', 'east', 'west', 'up', 'down']))
    E.append(box((3.8, 12.6, -2.6), (12.2, 13.2, -1.6), CH))
    # 店のロゴ札（側面の後ろ寄りに小さく）
    E.append(box((15.0, 8.6, 0.5), (15.25, 11.6, 6.5), 'LOGO', faces=['east'], uv={'east': uvreg('LOGO')}))
    E.append(box((15.0, 8.6, 0.5), (15.25, 11.6, 6.5), 'PLAST', faces=['west', 'north', 'south', 'up', 'down']))
    E.append(box((0.75, 8.6, 0.5), (1.0, 11.6, 6.5), 'LOGO', faces=['west'], uv={'west': uvreg('LOGO')}))
    E.append(box((0.75, 8.6, 0.5), (1.0, 11.6, 6.5), 'PLAST', faces=['east', 'north', 'south', 'up', 'down']))
    return E


def fork_elements():
    """首振り部。原点（8,8,8）=旋回軸。上の板の上面が y=8、車軸は 8-(PIVOT_Y-AXLE_Y)。"""
    ax = 8 - (PIVOT_Y - AXLE_Y)
    E = [box((7.1, 7.5, 7.1), (8.9, 8.0, 8.9), 'STEEL')]
    for s in (-1, 1):
        x0, x1 = (8 + 0.9, 8 + 1.2) if s > 0 else (8 - 1.2, 8 - 0.9)
        E.append(box((x0, ax - 0.4, 7.5), (x1, 7.5, 8.5), 'STEEL'))
    return E


def wheel_elements():
    """小さな車輪（直径 約3.5px）。四角2枚を45度ずらした輪郭＋スポーク。原点=車軸。"""
    tr = ['north', 'south', 'up', 'down']
    E = []
    for half, ang in ((1.3, 0), (1.05, 45)):
        e = box((7.45, 8 - half, 8 - half), (8.55, 8 + half, 8 + half), 'TREAD', faces=tr)
        e['faces']['east'] = {'uv': uvreg('HUB'), 'texture': '#0'}
        e['faces']['west'] = {'uv': uvreg('HUB'), 'texture': '#0'}
        if ang:
            e['rotation'] = {'angle': ang, 'axis': 'x', 'origin': [8, 8, 8]}
        E.append(e)
    E.append(box((7.2, 7.7, 7.2), (8.8, 8.3, 8.8), 'CHROME'))
    return E


def shifted(elements, dx, dy, dz):
    out = []
    for e in elements:
        n = json.loads(json.dumps(e))
        n['from'] = [round(n['from'][i] + d, 3) for i, d in enumerate((dx, dy, dz))]
        n['to'] = [round(n['to'][i] + d, 3) for i, d in enumerate((dx, dy, dz))]
        if 'rotation' in n:
            n['rotation']['origin'] = [round(n['rotation']['origin'][i] + d, 3) for i, d in enumerate((dx, dy, dz))]
        out.append(n)
    return out


def model(elements, display):
    return {'textures': {'0': TEX, 'particle': TEX}, 'elements': elements, 'display': display}


IDENT = {'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]}}
ITEM_DISPLAY = {
    'gui': {'rotation': [30, 225, 0], 'translation': [0, -1, 0], 'scale': [0.5, 0.5, 0.5]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.4, 0.4, 0.4]},
    'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.34, 0.34, 0.34]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 2, 0], 'scale': [0.34, 0.34, 0.34]},
    'head': {'rotation': [0, 0, 0], 'translation': [0, 12, 0], 'scale': [0.5, 0.5, 0.5]},
}


def wj(path, obj):
    with open(mk(path), 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=1)


def write_models():
    body, fork, wheel = body_elements(), fork_elements(), wheel_elements()
    full = list(body)
    for (x, z, _front) in WHEELS:
        full += shifted(fork, x - 8, PIVOT_Y - 8, z - 8)
        full += shifted(wheel, x - 8, AXLE_Y - 8, z - 8)
    mdir = os.path.join(ASSETS, 'models', 'item')
    wj(os.path.join(mdir, 'shopping_cart.json'), model(full, ITEM_DISPLAY))
    wj(os.path.join(mdir, 'shopping_cart_body.json'), model(body, IDENT))
    wj(os.path.join(mdir, 'shopping_cart_fork.json'), model(fork, IDENT))
    wj(os.path.join(mdir, 'shopping_cart_wheel.json'), model(wheel, IDENT))
    for n in ('shopping_cart', 'shopping_cart_body', 'shopping_cart_fork', 'shopping_cart_wheel'):
        wj(os.path.join(ASSETS, 'items', n + '.json'), {'model': {'type': 'minecraft:model', 'model': 'meiwaku:item/' + n}})
    return len(full), len(body), len(fork), len(wheel)


# ------------------------------------------------------------------ プレビュー（モデル JSON を UV どおりに貼って描画）
SHADE = {'up': 1.0, 'down': 0.55, 'north': 0.82, 'south': 0.82, 'east': 0.68, 'west': 0.68}


def corners(e):
    (x1, y1, z1), (x2, y2, z2) = e['from'], e['to']
    return {
        'north': [(x2, y2, z1), (x1, y2, z1), (x1, y1, z1), (x2, y1, z1)],
        'south': [(x1, y2, z2), (x2, y2, z2), (x2, y1, z2), (x1, y1, z2)],
        'east': [(x2, y2, z2), (x2, y2, z1), (x2, y1, z1), (x2, y1, z2)],
        'west': [(x1, y2, z1), (x1, y2, z2), (x1, y1, z2), (x1, y1, z1)],
        'up': [(x1, y2, z1), (x2, y2, z1), (x2, y2, z2), (x1, y2, z2)],
        'down': [(x1, y1, z2), (x2, y1, z2), (x2, y1, z1), (x1, y1, z1)],
    }


def rot_pt(p, rot):
    if not rot:
        return p
    a = math.radians(rot['angle'])
    o = rot['origin']
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    c, s = math.cos(a), math.sin(a)
    if rot['axis'] == 'x':
        y, z = y * c - z * s, y * s + z * c
    elif rot['axis'] == 'y':
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def quads_from_model(m, xf=None):
    """xf: 点を変換する関数。戻り値: [(face名, 4隅3D, uv)]"""
    out = []
    for e in m['elements']:
        cs = corners(e)
        for fname, f in e['faces'].items():
            pts = [rot_pt(p, e.get('rotation')) for p in cs[fname]]
            if xf:
                pts = [xf(p) for p in pts]
            out.append((fname, pts, f['uv']))
    return out


def rotm(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    if axis == 'x':
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == 'y':
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def assemble(mdir, swivel=0.0, roll=0.0):
    """実体描画と同じ組み立て: 本体 + 4つの (首振りフォーク + 車輪)。swivel は前輪の首振り角（度）。"""
    body = json.load(open(os.path.join(mdir, 'shopping_cart_body.json')))
    fork = json.load(open(os.path.join(mdir, 'shopping_cart_fork.json')))
    wheel = json.load(open(os.path.join(mdir, 'shopping_cart_wheel.json')))
    quads = quads_from_model(body)
    for (x, z, front) in WHEELS:
        R = rotm('y', -(swivel if front else 0.0))
        def fx(p, x=x, z=z, R=R):
            v = R @ np.array([p[0] - 8, p[1] - 8, p[2] - 8])
            return (v[0] + x, v[1] + PIVOT_Y, v[2] + z)
        quads += quads_from_model(fork, fx)
        Rr = rotm('x', roll)
        def wx(p, x=x, z=z, R=R, Rr=Rr):
            v = Rr @ np.array([p[0] - 8, p[1] - 8, p[2] - 8])
            v = R @ (v + np.array([0, AXLE_Y - PIVOT_Y, 0]))
            return (v[0] + x, v[1] + PIVOT_Y, v[2] + z)
        quads += quads_from_model(wheel, wx)
    return quads


def render_view(quads, tex, theta, phi, size=560, ss=2):
    th, ph = math.radians(theta), math.radians(phi)
    c = np.array([math.sin(th) * math.cos(ph), math.sin(ph), math.cos(th) * math.cos(ph)])
    r = np.array([math.cos(th), 0.0, -math.sin(th)])
    u = np.cross(c, r)
    ctr = np.array([8.0, 8.5, 8.0])
    N = size * ss
    scale = N / 33.0
    zb = np.full((N, N), -1e9)
    img = np.zeros((N, N, 4), dtype=np.uint8)
    T = np.array(tex)
    for fname, pts, uv in quads:
        P = [np.array(p) - ctr for p in pts]
        sx = [(p @ r) * scale + N / 2 for p in P]
        sy = [N / 2 + N * 0.02 - (p @ u) * scale for p in P]
        dz = [p @ c for p in P]
        x0, x1 = int(max(0, min(sx))), int(min(N - 1, max(sx) + 1))
        y0, y1 = int(max(0, min(sy))), int(min(N - 1, max(sy) + 1))
        if x1 <= x0 or y1 <= y0:
            continue
        a = np.array([sx[1] - sx[0], sy[1] - sy[0]])
        b = np.array([sx[3] - sx[0], sy[3] - sy[0]])
        det = a[0] * b[1] - a[1] * b[0]
        if abs(det) < 1e-6:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
        px_, py_ = gx - sx[0], gy - sy[0]
        s = (px_ * b[1] - py_ * b[0]) / det
        t = (a[0] * py_ - a[1] * px_) / det
        m = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
        if not m.any():
            continue
        depth = dz[0] + s * (dz[1] - dz[0]) + t * (dz[3] - dz[0])
        tu = (uv[0] + s * (uv[2] - uv[0])) * 4.0
        tv = (uv[1] + t * (uv[3] - uv[1])) * 4.0
        ix = np.clip(tu.astype(int), 0, 63)
        iy = np.clip(tv.astype(int), 0, 63)
        col = T[iy, ix]
        m &= col[..., 3] > 128
        m &= depth > zb[y0:y1 + 1, x0:x1 + 1]
        if not m.any():
            continue
        shade = SHADE[fname]
        rgb = (col[..., :3].astype(float) * shade).clip(0, 255).astype(np.uint8)
        sub = img[y0:y1 + 1, x0:x1 + 1]
        sub[m, :3] = rgb[m]
        sub[m, 3] = 255
        zb[y0:y1 + 1, x0:x1 + 1][m] = depth[m]
    return Image.fromarray(img, 'RGBA').resize((size, size), Image.LANCZOS)


def cart_preview(path=None):
    mdir = os.path.join(ASSETS, 'models', 'item')
    tex = Image.open(os.path.join(ASSETS, 'textures', 'item', 'shopping_cart.png')).convert('RGBA')
    quads = assemble(mdir, swivel=0.0)
    views = [('斜め前', 35, 22), ('横', 90, 7), ('斜め後ろ', 145, 22)]
    S = 560
    W, H = S * 3, S + 70
    bg = Image.new('RGBA', (W, H), (0, 0, 0, 255))
    px = bg.load()
    for y in range(H):
        t = y / H
        row = lerp((226, 232, 242), (170, 184, 204), t)
        for x in range(W):
            px[x, y] = row + (255,)
    d = ImageDraw.Draw(bg)
    font = None
    for fp in ('/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc',):
        if os.path.exists(fp):
            font = ImageFont.truetype(fp, 26, index=0)
    for i, (label, th, ph) in enumerate(views):
        im = render_view(quads, tex, th, ph, size=S)
        # 影（足元の楕円）
        sh = Image.new('RGBA', (S, S), (0, 0, 0, 0))
        ImageDraw.Draw(sh).ellipse([S * 0.2, S * 0.74, S * 0.8, S * 0.9], fill=(30, 40, 60, 70))
        bg.alpha_composite(sh, (i * S, 60))
        bg.alpha_composite(im, (i * S, 60))
        d.text((i * S + 20, 14), label, fill=(40, 52, 76, 255), font=font)
        if i:
            d.line([(i * S, 0), (i * S, H)], fill=(255, 255, 255, 160), width=2)
    out = path or os.path.join(TASKDIR, 'cart_preview.png')
    bg.convert('RGB').save(mk(out))
    return out


def render_tile(size=104):
    """sheet.png 用の小さな1枚（斜め前）。"""
    mdir = os.path.join(ASSETS, 'models', 'item')
    tex = Image.open(os.path.join(ASSETS, 'textures', 'item', 'shopping_cart.png')).convert('RGBA')
    return render_view(assemble(mdir), tex, 35, 22, size=size)


def main():
    paint_texture()
    print('elements full/body/fork/wheel:', write_models())
    print(cart_preview())


if __name__ == '__main__':
    main()
