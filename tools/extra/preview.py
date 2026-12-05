"""モデルJSON(elements)から、UV どおりにテクスチャを貼ったアイソメ図（北東から見下ろし。北面=右・東面=左・上面）を描く。"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image
from lib import ASSETS

C30, S30 = math.cos(math.radians(30)), math.sin(math.radians(30))
R2 = math.sqrt(2.0)


def load_tex(ref):
    ns, p = ref.split(':')
    return Image.open(os.path.join(ASSETS, 'textures', p + '.png')).convert('RGBA')


def rot_vec(v, angle, axis):
    a = math.radians(angle)
    c, s = math.cos(a), math.sin(a)
    x, y, z = v
    if axis == 'x':
        return (x, y * c - z * s, y * s + z * c)
    if axis == 'y':
        return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def face_geom(name, f, t):
    (x1, y1, z1), (x2, y2, z2) = f, t
    if name == 'north':
        return (x2, y2, z1), (-(x2 - x1), 0, 0), (0, -(y2 - y1), 0)
    if name == 'east':
        return (x2, y2, z2), (0, 0, -(z2 - z1)), (0, -(y2 - y1), 0)
    return (x1, y2, z1), (x2 - x1, 0, 0), (0, 0, z2 - z1)   # up


SHADE = {'up': 1.0, 'north': 0.82, 'east': 0.64}


def render_model(path, size=160, sc=None, fit=True):
    j = path if isinstance(path, dict) else json.load(open(path, encoding='utf-8'))
    tex = load_tex(j['textures']['0'])
    tsz = j.get('texture_size', [16, 16])[0]
    k = tex.width / tsz
    S = 3
    W = size * S
    sc = (sc or 6.6) * S * size / 160
    im = Image.new('RGBA', (W, W), (0, 0, 0, 0))
    px = im.load()
    cx, cy = W / 2, W * 0.62

    def proj(p):
        x, y, z = p[0] - 8, p[1], p[2] - 8
        sx = -(x + z) / R2
        sy = -y * C30 - ((-x + z) / R2) * S30
        return cx + sx * sc, cy + sy * sc

    def depth(p):
        x, y, z = p[0] - 8, p[1], p[2] - 8
        return (x - z) * C30 / R2 + y * S30

    faces = []
    for e in j.get('elements', []):
        rot = e.get('rotation')
        for name in ('north', 'east', 'up'):
            fd = e['faces'].get(name)
            if not fd:
                continue
            A, U, V = face_geom(name, e['from'], e['to'])
            if rot:
                o = rot['origin']
                rel = (A[0] - o[0], A[1] - o[1], A[2] - o[2])
                r = rot_vec(rel, rot['angle'], rot['axis'])
                A = (r[0] + o[0], r[1] + o[1], r[2] + o[2])
                U = rot_vec(U, rot['angle'], rot['axis'])
                V = rot_vec(V, rot['angle'], rot['axis'])
            ctr = (A[0] + (U[0] + V[0]) / 2, A[1] + (U[1] + V[1]) / 2, A[2] + (U[2] + V[2]) / 2)
            faces.append((depth(ctr), name, A, U, V, fd['uv']))
    faces.sort(key=lambda t: t[0])
    for _, name, A, U, V, uv in faces:
        lu = math.sqrt(sum(c * c for c in U)); lv = math.sqrt(sum(c * c for c in V))
        n, m = max(2, int(lu * sc / S * 2.2)), max(2, int(lv * sc / S * 2.2))
        u0, v0, u1, v1 = uv
        sh = SHADE[name]
        for i in range(n):
            a = (i + 0.5) / n
            for jj in range(m):
                b = (jj + 0.5) / m
                p = (A[0] + U[0] * a + V[0] * b, A[1] + U[1] * a + V[1] * b, A[2] + U[2] * a + V[2] * b)
                tx = min(tex.width - 1, int((u0 + (u1 - u0) * a) * k))
                ty = min(tex.height - 1, int((v0 + (v1 - v0) * b) * k))
                r, g, bl, al = tex.getpixel((tx, ty))
                if al == 0:
                    continue
                sx, sy = proj(p)
                col = (int(r * sh), int(g * sh), int(bl * sh), al)
                for dx in (0, 1):
                    for dy in (0, 1):
                        X, Y = int(sx) + dx, int(sy) + dy
                        if 0 <= X < W and 0 <= Y < W:
                            if al == 255 or px[X, Y][3] == 0:
                                px[X, Y] = col
                            else:
                                o = px[X, Y]
                                t = al / 255.0
                                px[X, Y] = tuple(int(o[q] * (1 - t) + col[q] * t) for q in range(3)) + (max(o[3], al),)
    if fit:
        bb = im.getbbox()
        if bb:
            im = im.crop(bb)
            k2 = min((size * S * 0.92) / im.width, (size * S * 0.92) / im.height)
            im = im.resize((max(1, int(im.width * k2)), max(1, int(im.height * k2))), Image.NEAREST)
            canvas = Image.new('RGBA', (size * S, size * S), (0, 0, 0, 0))
            canvas.paste(im, ((size * S - im.width) // 2, (size * S - im.height) // 2), im)
            im = canvas
    return im.resize((size, size), Image.LANCZOS)
