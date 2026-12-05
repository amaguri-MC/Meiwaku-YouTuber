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


def render_model(path, size=128, rot=0, span=40.0):
    j = json.load(open(path))
    tex = load_tex(j['textures']['0'])
    els = j['elements']

    def proj(x, y, z):
        x -= 8; z -= 8
        for _ in range(rot):
            x, z = -z, x
        return (x - z) * math.cos(math.radians(30)), (x + z) * 0.5 - y * 1.0

    def depth(e):
        (x1, y1, z1), (x2, y2, z2) = e['from'], e['to']
        x = (x1 + x2) / 2 - 8; z = (z1 + z2) / 2 - 8
        for _ in range(rot):
            x, z = -z, x
        return x + z

    items = sorted(els, key=lambda e: (depth(e), e['from'][1]))
    S = 4
    im = Image.new('RGBA', (size * S, size * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    cx, cy = size * S / 2, size * S * 0.62
    sc = size * S / span

    def P(x, y, z):
        a, b = proj(x, y, z)
        return (cx + a * sc, cy + b * sc)

    for e in items:
        (x1, y1, z1), (x2, y2, z2) = e['from'], e['to']
        col = face_color(tex, e['faces']['up']['uv'])
        shd = lambda f: tuple(min(255, int(c * f)) for c in col)
        top = [P(x1, y2, z1), P(x2, y2, z1), P(x2, y2, z2), P(x1, y2, z2)]
        cand = {
            'south': ([P(x1, y1, z2), P(x2, y1, z2), P(x2, y2, z2), P(x1, y2, z2)], (0, 1)),
            'north': ([P(x1, y1, z1), P(x2, y1, z1), P(x2, y2, z1), P(x1, y2, z1)], (0, -1)),
            'east': ([P(x2, y1, z1), P(x2, y1, z2), P(x2, y2, z2), P(x2, y2, z1)], (1, 0)),
            'west': ([P(x1, y1, z1), P(x1, y1, z2), P(x1, y2, z2), P(x1, y2, z1)], (-1, 0)),
        }
        for poly, (nx, nz) in cand.values():
            rx, rz = nx, nz
            for _ in range(rot):
                rx, rz = -rz, rx
            if rx + rz > 0:
                d.polygon(poly, fill=shd(0.78 if rx > rz else 0.58 if rx < rz else 0.7) + (255,))
        d.polygon(top, fill=shd(1.05) + (255,))
    return im.resize((size, size), Image.LANCZOS)
