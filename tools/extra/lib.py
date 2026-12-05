"""extra 担当の共通ヘルパー（パス・ドット絵キャンバス・縁取り・スウォッチシート・モデル JSON）。"""
import json
import os
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src', 'extra', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', 'meiwaku')
DATA = os.path.join(RES, 'data', 'meiwaku')
TASKDIR = os.path.join(ROOT, 'agent', 'tasks', 'extra')
LANGDIR = os.path.join(ROOT, 'agent', 'lang')


def mk(path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    return path


def hexrgb(h):
    if not isinstance(h, str):
        return tuple(h[:3])
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


def shade(c, f):
    c = hexrgb(c)
    return tuple(max(0, min(255, int(v * f))) for v in c[:3])


def write_json(path, obj):
    with open(mk(path), 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent='\t')
        f.write('\n')


class Canvas:
    """n x n のドット絵。None が透明。"""

    def __init__(self, w=16, h=None):
        self.w = w
        self.h = h or w
        self.p = [[None] * self.w for _ in range(self.h)]

    def px(self, x, y, c, a=255):
        x, y = int(x), int(y)
        if 0 <= x < self.w and 0 <= y < self.h:
            self.p[y][x] = hexrgb(c) + (a,)

    def rect(self, x1, y1, x2, y2, c, a=255):
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1):
                self.px(x, y, c, a)

    def ellipse(self, cx, cy, rx, ry, c, a=255):
        for y in range(self.h):
            for x in range(self.w):
                if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1.0:
                    self.px(x, y, c, a)

    def line(self, x1, y1, x2, y2, c, a=255):
        n = max(abs(x2 - x1), abs(y2 - y1), 1)
        for i in range(n + 1):
            self.px(round(x1 + (x2 - x1) * i / n), round(y1 + (y2 - y1) * i / n), c, a)

    def poly(self, pts, c):
        ys = [p[1] for p in pts]
        for y in range(int(min(ys)), int(max(ys)) + 1):
            xs = []
            for i in range(len(pts)):
                (xa, ya), (xb, yb) = pts[i], pts[(i + 1) % len(pts)]
                if ya == yb:
                    continue
                if min(ya, yb) <= y + 0.5 < max(ya, yb):
                    xs.append(xa + (y + 0.5 - ya) * (xb - xa) / (yb - ya))
            xs.sort()
            for i in range(0, len(xs) - 1, 2):
                for x in range(round(xs[i]), round(xs[i + 1])):
                    self.px(x, y, c)

    def get(self, x, y):
        return self.p[y][x] if 0 <= x < self.w and 0 <= y < self.h else None

    def outline(self):
        """透明マスのうち塗りに隣接するものを、隣の色を暗くした同系色で縁取る（黒一色にしない）。"""
        add = {}
        for y in range(self.h):
            for x in range(self.w):
                if self.p[y][x] is not None:
                    continue
                cols = []
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    q = self.get(x + dx, y + dy)
                    if q is not None:
                        cols.append(q)
                if cols:
                    m = tuple(sum(c[i] for c in cols) // len(cols) for i in range(3))
                    add[(x, y)] = shade(m, 0.38) + (255,)
        for (x, y), c in add.items():
            self.p[y][x] = c

    def image(self):
        im = Image.new('RGBA', (self.w, self.h), (0, 0, 0, 0))
        for y in range(self.h):
            for x in range(self.w):
                if self.p[y][x] is not None:
                    im.putpixel((x, y), self.p[y][x])
        return im


PATTERNS = ('flat', 'grain', 'fabric', 'metal', 'bright')


def shade_for(pat, x, y, n=8):
    if pat == 'grain':
        f = 0.93 if y % 3 == 1 else 1.0
        if (x * 3 + y) % 7 == 0:
            f = 0.86
        return f
    if pat == 'fabric':
        return 1.0 if (x + y) % 2 == 0 else 0.93
    if pat == 'metal':
        return 1.12 if y == 0 else (0.82 if y == n - 1 else 1.0 - 0.02 * (y % 2))
    if pat == 'bright':
        return 1.15 if (x, y) == (0, 0) else (0.88 if y == n - 1 else 1.0)
    return 1.0


class Sheet:
    """32x32 のテクスチャ。8x8 のセルを最大16個並べ、モデルの各面はセルに UV を向ける。"""

    def __init__(self, name, kind='block', size=32, cell=8):
        self.name, self.kind, self.size, self.cell = name, kind, size, cell
        self.im = Image.new('RGBA', (size, size), (0, 0, 0, 0))
        self.cells = {}
        self.per = size // cell

    def _slot(self, name):
        i = len(self.cells)
        assert i < self.per * self.per, self.name
        self.cells[name] = (i % self.per * self.cell, i // self.per * self.cell)
        return self.cells[name]

    def flat(self, name, color, pat='flat'):
        ox, oy = self._slot(name)
        c = hexrgb(color)
        for y in range(self.cell):
            for x in range(self.cell):
                self.im.putpixel((ox + x, oy + y), shade(c, shade_for(pat, x, y, self.cell)) + (255,))

    def paint(self, name, fn, base=None, pat='flat'):
        """セルに自由に描く。fn(canvas8)。base があれば先に塗る。"""
        ox, oy = self._slot(name)
        cv = Canvas(self.cell)
        if base:
            c = hexrgb(base)
            for y in range(self.cell):
                for x in range(self.cell):
                    cv.px(x, y, shade(c, shade_for(pat, x, y, self.cell)))
        fn(cv)
        self.im.paste(cv.image(), (ox, oy))

    def region(self, name, x, y, w, h, fn, base=None):
        """セルとは別の任意の矩形に描く（板の正面など）。UV は uv(name) で。"""
        cv = Canvas(w, h)
        if base:
            cv.rect(0, 0, w - 1, h - 1, base)
        fn(cv)
        self.im.paste(cv.image(), (x, y))
        self.cells[name] = (x, y, w, h)

    def uv(self, name):
        c = self.cells[name]
        if len(c) == 4:
            return [c[0], c[1], c[0] + c[2], c[1] + c[3]]
        return [c[0], c[1], c[0] + self.cell, c[1] + self.cell]

    def save(self):
        path = mk(os.path.join(ASSETS, 'textures', self.kind, self.name + '.png'))
        self.im.save(path)
        return path


FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def box(frm, to, tex, **kw):
    """tex: str|list(uv) → 全面同じ / dict(面→uv or 面名リスト'sides','all')。kw: rotation（モデルの element rotation）"""
    faces = {}
    spec = tex if isinstance(tex, dict) else {'all': tex}
    for key in ('all', 'sides'):
        if key in spec:
            names = FACES if key == 'all' else ('north', 'south', 'east', 'west')
            for f in names:
                faces[f] = spec[key]
    for f in FACES:
        if f in spec:
            faces[f] = spec[f]
    el = {'from': list(frm), 'to': list(to), 'faces': {}}
    for f, uv in faces.items():
        if uv is None:
            continue
        el['faces'][f] = {'uv': uv, 'texture': '#0'}
    if 'rotation' in kw:
        el['rotation'] = kw['rotation']
    return el


def model(tex_ref, elements, parent='minecraft:block/block', size=32, display=None):
    # 26.2 の CuboidModel は texture_size を読まない（apidump のフィールドに無い）。UV は常に 0〜16 の範囲＝テクスチャ全体。
    # そこでシート上の座標（0〜size）を 16/size 倍して書く。
    k = 16.0 / size
    for e in elements:
        for f in e['faces'].values():
            f['uv'] = [round(v * k, 4) for v in f['uv']]
    m = {'parent': parent,
         'textures': {'0': tex_ref, 'particle': tex_ref}, 'elements': elements}
    if display:
        m['display'] = display
    return m


# 持ち物・実体描画用の display（props のカートと同じ）
DISPLAY_ENTITY = {
    'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.62, 0.62, 0.62]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.4, 0.4, 0.4]},
    'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.4, 0.4, 0.4]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 2, 0], 'scale': [0.4, 0.4, 0.4]},
    'head': {'rotation': [0, 0, 0], 'translation': [0, 12, 0], 'scale': [0.5, 0.5, 0.5]},
}
