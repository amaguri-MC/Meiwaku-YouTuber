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


# ---------------------------------------------------------------- UV どおりにテクスチャを貼る描画（半透明・要素の回転に対応）
def _rotate_pt(p, rot):
    ang, axis, o = rot['angle'], rot['axis'], rot['origin']
    a = math.radians(ang)
    x, y, z = (p[0] - o[0], p[1] - o[1], p[2] - o[2])
    c, s = math.cos(a), math.sin(a)
    if axis == 'x': y, z = y * c - z * s, y * s + z * c
    elif axis == 'y': x, z = x * c + z * s, -x * s + z * c
    else: x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def _faces(e):
    (x1, y1, z1), (x2, y2, z2) = e['from'], e['to']
    # 面: (名前, 原点, u 方向の辺, v 方向の辺, 外向き法線)
    F = {
        'north': ((x2, y2, z1), (x1 - x2, 0, 0), (0, y1 - y2, 0), (0, 0, -1)),
        'south': ((x1, y2, z2), (x2 - x1, 0, 0), (0, y1 - y2, 0), (0, 0, 1)),
        'east': ((x2, y2, z2), (0, 0, z1 - z2), (0, y1 - y2, 0), (1, 0, 0)),
        'west': ((x1, y2, z1), (0, 0, z2 - z1), (0, y1 - y2, 0), (-1, 0, 0)),
        'up': ((x1, y2, z1), (x2 - x1, 0, 0), (0, 0, z2 - z1), (0, 1, 0)),
        'down': ((x1, y1, z2), (x2 - x1, 0, 0), (0, 0, z1 - z2), (0, -1, 0)),
    }
    return F


def render_textured(models, size=256, rot=0, span=40.0, yshift=None):
    """models: [(path, y_offset)] を重ねて描く。"""
    S = 3
    W = size * S
    base = Image.new('RGBA', (W, W), (0, 0, 0, 0))
    cx, cy = W / 2, W * 0.66
    sc = W / span
    faces = []
    for path, dy in models:
        j = path if isinstance(path, dict) else json.load(open(path))
        tex_ref = j['textures']['0']
        tex = load_tex(tex_ref)
        for e in j['elements']:
            r = e.get('rotation')
            for fname, (o, du, dv, n) in _faces(e).items():
                if fname not in e['faces']: continue
                uv = e['faces'][fname].get('uv', [0, 0, 16, 16])
                pts = {}
                def P(i, k):
                    p = (o[0] + du[0] * i / 4 + dv[0] * k / 4, o[1] + du[1] * i / 4 + dv[1] * k / 4 + 0, o[2] + du[2] * i / 4 + dv[2] * k / 4)
                    if r: p = _rotate_pt(p, r)
                    return (p[0], p[1] + dy, p[2])
                nrm = n
                if r:
                    z0 = _rotate_pt((0, 0, 0), r); n2 = _rotate_pt(n, r)
                    nrm = (n2[0] - z0[0], n2[1] - z0[1], n2[2] - z0[2])
                nx, nz = nrm[0], nrm[2]
                for _ in range(rot): nx, nz = -nz, nx
                vis = nx + nrm[1] + nz
                if vis <= 0.05: continue
                shade_f = 1.08 if nrm[1] > 0.7 else 0.85 if nx + nz > 0 and nx > nz else 0.7
                cells = []
                for i in range(4):
                    for k in range(4):
                        tx = int(uv[0] + (uv[2] - uv[0]) * (i + 0.5) / 4); ty = int(uv[1] + (uv[3] - uv[1]) * (k + 0.5) / 4)
                        col = tex.getpixel((min(tx, tex.width - 1), min(ty, tex.height - 1)))
                        quad = [P(i, k), P(i + 1, k), P(i + 1, k + 1), P(i, k + 1)]
                        cells.append((quad, col))
                mid = [sum(c) / 4 for c in zip(*[q for q, _ in cells for q in [q[0]]])]
                ctr = [(cells[5][0][0][a] + cells[10][0][2][a]) / 2 for a in range(3)]
                x, z = ctr[0] - 8, ctr[2] - 8
                for _ in range(rot): x, z = -z, x
                depth = x + z + ctr[1]
                glass = any(c[3] < 250 for _, c in cells)
                faces.append((glass, depth, cells, shade_f, rot))
    faces.sort(key=lambda f: (f[0], f[1]))

    def proj(p):
        x, y, z = p[0] - 8, p[1], p[2] - 8
        for _ in range(rot): x, z = -z, x
        return (cx + (x - z) * math.cos(math.radians(30)) * sc, cy + ((x + z) * 0.5 - y) * sc)

    for glass, depth, cells, shf, _ in faces:
        layer = Image.new('RGBA', (W, W), (0, 0, 0, 0)) if glass else None
        d = ImageDraw.Draw(layer if glass else base)
        for quad, col in cells:
            fill = tuple(min(255, int(v * shf)) for v in col[:3]) + (col[3],)
            d.polygon([proj(p) for p in quad], fill=fill)
        if glass: base = Image.alpha_composite(base, layer)
    return base.resize((size, size), Image.LANCZOS)
