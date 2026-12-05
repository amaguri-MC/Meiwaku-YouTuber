"""街マップ用の共通ライブラリ（決定的生成）。
ローカル座標: x=東, y=上, z=南。y=0 は地面/床の表面ブロック層。入口は z が大きい側（南）。
"""
import gzip, io, random, struct

DIRS = ['north', 'east', 'south', 'west']
OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
VEC = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}

# ---- 小道具ブロックの代わりのバニラ（props が無いとき） ----
def _fb(name, pr):
    f = pr.get('facing', 'north')
    if name == 'product_shelf':
        return 'minecraft:bookshelf'
    if name in ('chair', 'school_chair'):
        # チェアの facing は「座った人が向く向き」。階段の facing は上り方向（背もたれ側）なので逆にする
        return 'minecraft:%s[facing=%s,half=bottom]' % ('oak_stairs' if name == 'chair' else 'birch_stairs', OPP[f])
    if name == 'office_chair':
        return 'minecraft:polished_blackstone_stairs[facing=%s,half=bottom]' % OPP[f]
    if name == 'sofa':
        return 'minecraft:crimson_stairs[facing=%s,half=bottom]' % OPP[f]
    if name == 'office_desk':
        return 'minecraft:birch_slab[type=top]'
    if name == 'teacher_desk':
        return 'minecraft:spruce_slab[type=top]'
    if name == 'cash_register':
        return 'minecraft:lectern[facing=%s]' % f
    if name == 'copy_machine':
        return 'minecraft:iron_block'
    if name == 'cola_bottle':
        return 'minecraft:red_candle'
    if name == 'upload_pc':
        return 'minecraft:lectern[facing=%s]' % f
    if name == 'movie_seat':
        return 'minecraft:crimson_stairs[facing=%s,half=bottom]' % OPP[f]
    if name == 'auto_door': return 'minecraft:light_gray_stained_glass'
    if name == 'drink_bar': return 'minecraft:blast_furnace[facing=%s]' % f
    if name == 'call_button': return 'minecraft:stone_button[face=floor,facing=north]'
    if name == 'hot_snack_case': return 'minecraft:glass'
    if name == 'ufo_catcher': return 'minecraft:pink_stained_glass'
    if name == 'punching_machine': return 'minecraft:red_concrete'
    if name == 'medal_pusher': return 'minecraft:yellow_concrete'
    if name == 'movie_screen': return 'minecraft:black_concrete'
    if name == 'ticket_gate': return 'minecraft:iron_bars'
    if name == 'vault_box': return 'minecraft:brown_terracotta'
    if name == 'gym_mat': return 'minecraft:blue_carpet'
    if name == 'fountain_core': return 'minecraft:quartz_pillar[axis=y]'
    if name == 'noise_meter': return 'minecraft:redstone_lamp'
    if name == 'train_rail_marker': return 'minecraft:light[level=0]'
    if name == 'whoopee_cushion':
        return 'minecraft:pink_carpet'
    return 'minecraft:stone'


LEFT = {'north': (-1, 0), 'east': (0, -1), 'south': (1, 0), 'west': (0, 1)}   # facing を向いた人の左手の方向


def put_door(m, x, y, z, kind, facing, hinge, h=2):
    """ドア（下段・上段）。hinge は facing を向いた人から見て left / right。"""
    m.put(x, y, z, sp(kind, facing=facing, half='lower', hinge=hinge, open=False, powered=False))
    m.put(x, y + 1, z, sp(kind, facing=facing, half='upper', hinge=hinge, open=False, powered=False))


def put_double_door(m, xa, za, y, kind, facing):
    """隣り合う2マス (xa,za),(xa+1,za) か (xa,za),(xa,za+1) の両開き。左のドアは hinge=left、右のドアは hinge=right（取っ手が真ん中）。"""
    lx, lz = LEFT[facing]
    cells = [(xa, za), (xa + (1 if lx or not lz else 0), za + (1 if lz else 0))]
    # facing の左手側にあるほうが「左のドア」
    cells.sort(key=lambda c: c[0] * lx + c[1] * lz, reverse=True)
    put_door(m, cells[0][0], y, cells[0][1], kind, facing, 'left')
    put_door(m, cells[1][0], y, cells[1][1], kind, facing, 'right')


def sp(state_name, **props):
    """バニラのブロック状態文字列。"""
    n = state_name if ':' in state_name else 'minecraft:' + state_name
    if props:
        n += '[' + ','.join('%s=%s' % (k, str(v).lower() if isinstance(v, bool) else v) for k, v in sorted(props.items())) + ']'
    return n


def P(name, **props):
    """meiwaku の小道具ブロック（状態, 代わりのバニラ）。"""
    return (sp('meiwaku:' + name, **props), _fb(name, props))


AIR = 'minecraft:air'


class Map:
    def __init__(self, name, W, H, D):
        self.name, self.W, self.H, self.D = name, W, H, D
        self.cells = [0] * (W * H * D)
        self.pal = [(AIR, '')]
        self.pidx = {(AIR, ''): 0}
        self.markers = []   # (type, str, [ints])
        self.anchor = (W // 2, 1, D - 1)
        self.rng = random.Random(name)

    # ---- パレット ----
    def pid(self, spec):
        if isinstance(spec, tuple):
            key = spec
        else:
            key = (spec, '')
        if key not in self.pidx:
            self.pidx[key] = len(self.pal)
            self.pal.append(key)
        return self.pidx[key]

    def grow(self, H):
        """高さを H まで広げる（y が最外側の添字なので末尾に足すだけ）。"""
        if H > self.H:
            self.cells.extend([0] * ((H - self.H) * self.D * self.W))
            self.H = H

    def put(self, x, y, z, b):
        if y >= self.H and 0 <= x < self.W and 0 <= z < self.D and y < 40 and b != AIR:
            self.grow(y + 1)
        if 0 <= x < self.W and 0 <= y < self.H and 0 <= z < self.D:
            self.cells[(y * self.D + z) * self.W + x] = self.pid(b)

    def get(self, x, y, z):
        if 0 <= x < self.W and 0 <= y < self.H and 0 <= z < self.D:
            return self.pal[self.cells[(y * self.D + z) * self.W + x]][0]
        return AIR

    def fill(self, x0, y0, z0, x1, y1, z1, b):
        if x0 > x1: x0, x1 = x1, x0
        if y0 > y1: y0, y1 = y1, y0
        if z0 > z1: z0, z1 = z1, z0
        i = self.pid(b)
        if y1 >= self.H and b != AIR and y1 < 40:
            self.grow(y1 + 1)
        for y in range(max(0, y0), min(self.H - 1, y1) + 1):
            for z in range(max(0, z0), min(self.D - 1, z1) + 1):
                base = (y * self.D + z) * self.W
                for x in range(max(0, x0), min(self.W - 1, x1) + 1):
                    self.cells[base + x] = i

    def clear(self, x0, y0, z0, x1, y1, z1):
        self.fill(x0, y0, z0, x1, y1, z1, AIR)

    def ring(self, x0, z0, x1, z1, y0, y1, b):
        """外周の壁（中は触らない）。"""
        self.fill(x0, y0, z0, x1, y1, z0, b)
        self.fill(x0, y0, z1, x1, y1, z1, b)
        self.fill(x0, y0, z0, x0, y1, z1, b)
        self.fill(x1, y0, z0, x1, y1, z1, b)

    def checker(self, y, x0, z0, x1, z1, b1, b2, s=1):
        for z in range(z0, z1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, z, b1 if ((x // s) + (z // s)) % 2 == 0 else b2)

    def scatter(self, y, x0, z0, x1, z1, choices):
        for z in range(z0, z1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, z, self.rng.choice(choices))

    # ---- マーカー ----
    def npc(self, role, x, y, z, r):
        self.markers.append(('npc', role, [x, y, z, r]))

    def cart(self, x, y, z):
        self.markers.append(('cart', '', [x, y, z]))

    def lane(self, color, pts):
        v = [color]
        for p in pts:
            v += list(p)
        self.markers.append(('car_lane', '', v))

    def train_marker(self, idx, x, y, z):
        self.markers.append(('train_rail', '', [idx, x, y, z]))

    def exit(self, x, y, z):
        self.markers.append(('exit', '', [x, y, z]))

    def spawn(self, x, y, z):
        self.markers.append(('spawn', '', [x, y, z]))

    # ---- 文字（5x5） ----
    def text(self, s, x, y, z, b, view='S', gap=1):
        """y は文字の最下段。view = 読む人がいる側(S/N/E/W)。x,z は読み始め（左端）のセル。"""
        c = 0
        for ch in s:
            g = FONT.get(ch)
            if g is None:
                c += 3
                continue
            for r, row in enumerate(g):
                for k, v in enumerate(row):
                    if v == '#':
                        cc = c + k
                        yy = y + (4 - r)
                        if view == 'S': self.put(x + cc, yy, z, b)
                        elif view == 'N': self.put(x - cc, yy, z, b)
                        elif view == 'E': self.put(x, yy, z - cc, b)
                        else: self.put(x, yy, z + cc, b)
            c += 5 + gap
        return c - gap

    def jtext(self, s, x, y, z, b, view='S', px=8):
        """日本語（カタカナ・漢字）の看板文字。y は最下段、x,z は左端。幅と高さを返す。"""
        bm = jbitmap(s, px)
        h = len(bm)
        for r, row in enumerate(bm):
            for k, v in enumerate(row):
                if not v:
                    continue
                yy = y + (h - 1 - r)
                if view == 'S': self.put(x + k, yy, z, b)
                elif view == 'N': self.put(x - k, yy, z, b)
                elif view == 'E': self.put(x, yy, z - k, b)
                else: self.put(x, yy, z + k, b)
        return len(bm[0]), h

    @staticmethod
    def jsize(s, px=8):
        bm = jbitmap(s, px)
        return len(bm[0]), len(bm)

    @staticmethod
    def text_width(s, gap=1):
        return sum((5 if ch in FONT else 2) + gap for ch in s) - gap

    # ---- マーカーの足場チェック ----
    SEATS = ('meiwaku:chair', 'meiwaku:office_chair', 'meiwaku:sofa', 'meiwaku:school_chair')

    def _standable(self, x, y, z):
        here = self.get(x, y, z)
        ok_here = here == AIR or here.split('[')[0] in self.SEATS
        return ok_here and self.get(x, y + 1, z) == AIR and self.get(x, y - 1, z) != AIR \
            and 'water' not in self.get(x, y - 1, z)

    def snap_markers(self, radius=5):
        """npc / cart が立てない場所（棚の中など）にあれば、近くの立てる場所へずらす。ずらした数を返す。"""
        moved = 0
        for i, (t, s, v) in enumerate(self.markers):
            if t not in ('npc', 'cart'):
                continue
            x, y, z = v[0], v[1], v[2]
            if self._standable(x, y, z):
                continue
            best = None
            for r in range(1, radius + 1):
                cand = [(x + dx, z + dz) for dx in range(-r, r + 1) for dz in range(-r, r + 1) if max(abs(dx), abs(dz)) == r]
                cand = [(cx, cz) for cx, cz in cand if self._standable(cx, y, cz)]
                if cand:
                    best = min(cand, key=lambda c: (abs(c[0] - x) + abs(c[1] - z), c))
                    break
            if best is None:
                raise ValueError('%s: %s の置き場が無い %s' % (self.name, t, (x, y, z)))
            nv = list(v); nv[0], nv[2] = best
            self.markers[i] = (t, s, nv)
            moved += 1
        return moved

    # ---- 書き出し ----
    def nonair(self):
        return sum(1 for c in self.cells if c)

    def write(self, path):
        buf = io.BytesIO()
        def u(s):
            bs = s.encode('utf-8')
            buf.write(struct.pack('>H', len(bs)) + bs)
        buf.write(struct.pack('>iH', 0x4D574D50, 1))
        u(self.name)
        buf.write(struct.pack('>iii', self.W, self.H, self.D))
        buf.write(struct.pack('>iii', *self.anchor))
        buf.write(struct.pack('>i', len(self.pal)))
        for st, fb in self.pal:
            u(st); u(fb)
        buf.write(struct.pack('>i', len(self.markers)))
        for t, s, v in self.markers:
            u(t); u(s)
            buf.write(struct.pack('>i', len(v)))
            for n in v:
                buf.write(struct.pack('>i', n))
        runs = []
        prev, n = None, 0
        for c in self.cells:
            if c == prev:
                n += 1
            else:
                if prev is not None: runs.append((n, prev))
                prev, n = c, 1
        runs.append((n, prev))
        buf.write(struct.pack('>i', len(runs)))
        for n, c in runs:
            buf.write(struct.pack('>iH', n, c))
        with gzip.GzipFile(path, 'wb', mtime=0) as f:
            f.write(buf.getvalue())
        return len(runs)

    def manifest(self):
        cnt = {}
        for t, s, v in self.markers:
            cnt[t] = cnt.get(t, 0) + 1
        # ブロック種別ごとの数（props の主要なものだけ）
        blocks = {}
        for c in self.cells:
            if c:
                st = self.pal[c][0]
                base = st.split('[')[0]
                blocks[base] = blocks.get(base, 0) + 1
        return {'name': self.name, 'w': self.W, 'h': self.H, 'd': self.D, 'palette': len(self.pal),
                'nonair': self.nonair(), 'markers': cnt, 'blocks': blocks,
                'npc_roles': _roles(self.markers)}


def _roles(markers):
    r = {}
    for t, s, v in markers:
        if t == 'npc':
            r[s] = r.get(s, 0) + 1
    return r


_G = {
 'A': [" ### ", "#   #", "#####", "#   #", "#   #"], 'B': ["#### ", "#   #", "#### ", "#   #", "#### "],
 'C': [" ####", "#    ", "#    ", "#    ", " ####"], 'D': ["#### ", "#   #", "#   #", "#   #", "#### "],
 'E': ["#####", "#    ", "#### ", "#    ", "#####"], 'F': ["#####", "#    ", "#### ", "#    ", "#    "],
 'G': [" ####", "#    ", "# ###", "#   #", " ####"], 'H': ["#   #", "#   #", "#####", "#   #", "#   #"],
 'I': ["#####", "  #  ", "  #  ", "  #  ", "#####"], 'J': ["  ###", "   # ", "   # ", "#  # ", " ##  "],
 'K': ["#   #", "#  # ", "###  ", "#  # ", "#   #"], 'L': ["#    ", "#    ", "#    ", "#    ", "#####"],
 'M': ["#   #", "## ##", "# # #", "#   #", "#   #"], 'N': ["#   #", "##  #", "# # #", "#  ##", "#   #"],
 'O': [" ### ", "#   #", "#   #", "#   #", " ### "], 'P': ["#### ", "#   #", "#### ", "#    ", "#    "],
 'R': ["#### ", "#   #", "#### ", "#  # ", "#   #"], 'S': [" ####", "#    ", " ### ", "    #", "#### "],
 'T': ["#####", "  #  ", "  #  ", "  #  ", "  #  "], 'U': ["#   #", "#   #", "#   #", "#   #", " ### "],
 'V': ["#   #", "#   #", "#   #", " # # ", "  #  "], 'W': ["#   #", "#   #", "# # #", "## ##", "#   #"],
 'X': ["#   #", " # # ", "  #  ", " # # ", "#   #"], 'Y': ["#   #", " # # ", "  #  ", "  #  ", "  #  "],
 'Z': ["#####", "   # ", "  #  ", " #   ", "#####"], '!': ["  #  ", "  #  ", "  #  ", "     ", "  #  "],
 '1': ["  #  ", " ##  ", "  #  ", "  #  ", " ### "], '2': [" ### ", "#   #", "  ## ", " #   ", "#####"],
 '3': ["#### ", "    #", " ### ", "    #", "#### "], '4': ["#  # ", "#  # ", "#####", "   # ", "   # "],
 '5': ["#####", "#    ", "#### ", "    #", "#### "], '6': [" ### ", "#    ", "#### ", "#   #", " ### "],
 '-': ["     ", "     ", "#####", "     ", "     "], ' ': ["  ", "  ", "  ", "  ", "  "],
}
FONT = _G

_JF = {}


def jbitmap(s, px, th=100):
    """日本語の文字列を px ピクセル高さのビットマップ（行のリスト）にする（生成時だけ使う）。"""
    key = (s, px, th)
    if key in _JF:
        return _JF[key]
    from PIL import Image, ImageDraw, ImageFont
    f = ImageFont.truetype('/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc', px, index=0)
    w = int(f.getlength(s)) + 6
    im = Image.new('L', (w, px + 8), 0)
    ImageDraw.Draw(im).text((2, 2), s, font=f, fill=255)
    im = im.point(lambda v: 255 if v > th else 0)
    im = im.crop(im.getbbox())
    bm = [[1 if im.getpixel((x, y)) else 0 for x in range(im.width)] for y in range(im.height)]
    _JF[key] = bm
    return bm

