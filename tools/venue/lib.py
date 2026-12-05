"""venue 担当の共通ヘルパー（パス・ドット絵キャンバス・素材スウォッチ・JSON 出力）。"""
import json, os
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src', 'venue', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', 'meiwaku')
DATA = os.path.join(RES, 'data', 'meiwaku')
TASKDIR = os.path.join(ROOT, 'agent', 'tasks', 'venue')


def mk(path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    return path


def wjson(path, obj):
    with open(mk(path), 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent='\t')


def hexrgb(h):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3])


class Canvas:
    """16x16 のドット絵。None が透明。縁取りは隣の色を暗くした同系色（黒一色にしない）。"""

    def __init__(self, n=16):
        self.n = n
        self.p = [[None] * n for _ in range(n)]

    def px(self, x, y, c):
        if 0 <= x < self.n and 0 <= y < self.n:
            self.p[y][x] = hexrgb(c) if isinstance(c, str) else c

    def rect(self, x1, y1, x2, y2, c):
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1):
                self.px(x, y, c)

    def ellipse(self, cx, cy, rx, ry, c):
        for y in range(self.n):
            for x in range(self.n):
                if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1.0:
                    self.px(x, y, c)

    def outline(self):
        add = {}
        for y in range(self.n):
            for x in range(self.n):
                if self.p[y][x] is not None:
                    continue
                cols = []
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < self.n and 0 <= ny < self.n and self.p[ny][nx] is not None:
                        cols.append(self.p[ny][nx])
                if cols:
                    m = tuple(sum(c[i] for c in cols) // len(cols) for i in range(3))
                    add[(x, y)] = shade(m, 0.38)
        for (x, y), c in add.items():
            self.p[y][x] = c

    def image(self):
        im = Image.new('RGBA', (self.n, self.n), (0, 0, 0, 0))
        for y in range(self.n):
            for x in range(self.n):
                if self.p[y][x] is not None:
                    im.putpixel((x, y), self.p[y][x] + (255,))
        return im


def M(h, pat='flat'):
    return (h, pat)


def draw_swatch(im, ox, oy, base, pat):
    c = hexrgb(base)
    for y in range(4):
        for x in range(4):
            f = 1.0
            if pat == 'grain':
                f = 0.93 if y in (1, 3) else 1.0
                if (x, y) in ((1, 0), (3, 2)): f = 0.85
            elif pat == 'fabric':
                f = 1.0 if (x + y) % 2 == 0 else 0.92
            elif pat == 'metal':
                f = 1.12 if y == 0 else (0.82 if y == 3 else 1.0)
            elif pat == 'bright':
                f = 1.15 if (x, y) == (0, 0) else (0.88 if y == 3 else 1.0)
            a = 255
            if pat == 'glass':
                a = 175 if (x + y) in (1, 2) and x < 3 else 110      # 半透明（斜めのハイライトだけ濃い）
                f = 1.1 if a > 110 else 1.0
            im.putpixel((ox + x, oy + y), shade(c, f) + (a,))


class TexGroup:
    """素材→4x4 スウォッチ（16x16 に最大16種）。モデルの各面はスウォッチに UV を向ける。"""

    def __init__(self, name):
        self.name = name
        self.mats = []

    def slot(self, m):
        if m not in self.mats:
            assert len(self.mats) < 16, self.name
            self.mats.append(m)
        return self.mats.index(m)

    def uv(self, m):
        i = self.slot(m)
        cx, cy = (i % 4) * 4, (i // 4) * 4
        return [cx, cy, cx + 4, cy + 4]

    def save(self, kind='block'):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        for i, (h, pat) in enumerate(self.mats):
            draw_swatch(im, (i % 4) * 4, (i // 4) * 4, h, pat)
        im.save(mk(os.path.join(ASSETS, 'textures', kind, self.name + '.png')))


def model_json(tex, boxes, texref, parent='minecraft:block/block'):
    """boxes: (x1,y1,z1,x2,y2,z2,mat[,rot]) rot = (angle, axis, (ox,oy,oz))"""
    els = []
    for b in boxes:
        x1, y1, z1, x2, y2, z2, m = b[:7]
        uv = tex.uv(m)
        faces = {f: {'uv': uv, 'texture': '#0'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}
        e = {'from': [x1, y1, z1], 'to': [x2, y2, z2], 'faces': faces}
        if len(b) > 7:
            ang, axis, origin = b[7]
            e['rotation'] = {'angle': ang, 'axis': axis, 'origin': list(origin)}
        els.append(e)
    j = {'textures': {'0': texref, 'particle': texref}, 'elements': els}
    if parent:
        j = {'parent': parent, **j}
    return j
