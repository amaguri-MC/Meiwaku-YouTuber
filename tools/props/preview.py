"""モデルJSON(elements)から簡易アイソメ図を描く。sheet.png と確認用。"""
import json, os, math
from PIL import Image, ImageDraw
from lib import ASSETS


def load_tex(ref):
    ns, p = ref.split(':')
    return Image.open(os.path.join(ASSETS, 'textures', p + '.png')).convert('RGBA')


def face_color(tex, uv):
    x1, y1, x2, y2 = [int(v) for v in uv]
    px = [tex.getpixel((x, y)) for x in range(x1, x2) for y in range(y1, y2)]
    n = len(px)
    return tuple(sum(p[i] for p in px) // n for i in range(3))


def render_model(path, size=128, rot=0):
    j = json.load(open(path))
    tex = load_tex(j['textures']['0'])
    els = j['elements']
    # アイソメ投影（rot: 90度刻み）
    def proj(x, y, z):
        x -= 8; z -= 8
        for _ in range(rot):
            x, z = -z, x
        sx = (x - z) * math.cos(math.radians(30))
        sy = (x + z) * 0.5 - y * 1.0
        return sx, sy
    # 描画順: 奥から手前（x+z が大きい=手前）。底面→上
    items = sorted(els, key=lambda e: (_depth(e, rot), e['from'][1]))
    S = 4
    im = Image.new('RGBA', (size * S, size * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    cx, cy = size * S / 2, size * S * 0.62
    sc = size * S / 40

    def P(x, y, z):
        a, b = proj(x, y, z)
        return (cx + a * sc, cy + b * sc)

    for e in items:
        (x1, y1, z1), (x2, y2, z2) = e['from'], e['to']
        col = face_color(tex, e['faces']['up']['uv'])
        shd = lambda f: tuple(int(c * f) for c in col)
        # 回転後の手前に見える2側面を選ぶ
        faces_top = [P(x1, y2, z1), P(x2, y2, z1), P(x2, y2, z2), P(x1, y2, z2)]
        # 側面: 視点は (+x,+z) 方向手前（rot で回転）。south(+z) と east(+x) を見せる（rot=0）
        sides = [
            ([P(x1, y1, z2), P(x2, y1, z2), P(x2, y2, z2), P(x1, y2, z2)], 0.78),
            ([P(x2, y1, z1), P(x2, y1, z2), P(x2, y2, z2), P(x2, y2, z1)], 0.58),
        ]
        if rot:
            sides = _rot_sides(rot, x1, y1, z1, x2, y2, z2, P)
        for poly, f in sides:
            d.polygon(poly, fill=shd(f) + (255,))
        d.polygon(faces_top, fill=shd(1.05) + (255,))
    return im.resize((size, size), Image.LANCZOS)


def _depth(e, rot):
    (x1, y1, z1), (x2, y2, z2) = e['from'], e['to']
    x = (x1 + x2) / 2 - 8; z = (z1 + z2) / 2 - 8
    for _ in range(rot):
        x, z = -z, x
    return x + z


def _rot_sides(rot, x1, y1, z1, x2, y2, z2, P):
    # 回転後に手前になる面を選ぶ
    cand = {
        'south': ([P(x1, y1, z2), P(x2, y1, z2), P(x2, y2, z2), P(x1, y2, z2)], (0, 1)),
        'north': ([P(x1, y1, z1), P(x2, y1, z1), P(x2, y2, z1), P(x1, y2, z1)], (0, -1)),
        'east': ([P(x2, y1, z1), P(x2, y1, z2), P(x2, y2, z2), P(x2, y2, z1)], (1, 0)),
        'west': ([P(x1, y1, z1), P(x1, y1, z2), P(x1, y2, z2), P(x1, y2, z1)], (-1, 0)),
    }
    out = []
    for poly, (nx, nz) in cand.values():
        rx, rz = nx, nz
        for _ in range(rot):
            rx, rz = -rz, rx
        if rx + rz > 0:
            out.append((poly, 0.78 if rx > rz else 0.58 if rx < rz else 0.7))
    return out
