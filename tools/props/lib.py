"""props 担当の共通ヘルパー（パス・ドット絵キャンバス・縁取り）。"""
import os
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src', 'props', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', 'meiwaku')
DATA = os.path.join(RES, 'data', 'meiwaku')
TASKDIR = os.path.join(ROOT, 'agent', 'tasks', 'props')


def mk(path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    return path


def hexrgb(h):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3])


class Canvas:
    """16x16 のドット絵。None が透明。"""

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

    def line(self, x1, y1, x2, y2, c):
        n = max(abs(x2 - x1), abs(y2 - y1), 1)
        for i in range(n + 1):
            self.px(round(x1 + (x2 - x1) * i / n), round(y1 + (y2 - y1) * i / n), c)

    def poly(self, pts, c):
        # 単純な走査線塗り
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

    def outline(self):
        """透明マスのうち塗りに隣接するものを、隣の色を暗くした同系色で縁取る（黒一色にしない）。"""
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
