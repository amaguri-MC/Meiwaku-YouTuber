"""自動検査: out の mwmap を読み、全マップと town を検査して agent/tasks/maps/check.txt に出す。
歩行の連結 / 階段 / ドア / 浮き・埋まり / town（線路の貫通・建物の重なり・道路との連結）。"""
import gzip, os, struct, sys
from collections import deque

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', '..', 'src', 'maps', 'main', 'resources', 'data', 'meiwaku', 'maps')
OUT = os.path.join(HERE, '..', '..', 'agent', 'tasks', 'maps', 'check.txt')
VEC = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
DIRL = ['north', 'east', 'south', 'west']


class MW:
    pass


def read(path):
    b = gzip.open(path, 'rb').read()
    p = [0]
    def rd(fmt):
        n = struct.calcsize(fmt); v = struct.unpack_from(fmt, b, p[0]); p[0] += n; return v
    def s():
        n = rd('>H')[0]; t = b[p[0]:p[0] + n].decode('utf-8'); p[0] += n; return t
    rd('>iH'); m = MW(); m.name = s()
    m.W, m.H, m.D = rd('>iii'); m.anchor = rd('>iii')
    m.pal = []
    for _ in range(rd('>i')[0]):
        m.pal.append((s(), s()))
    m.markers = []
    for _ in range(rd('>i')[0]):
        t = s(); st = s(); n = rd('>i')[0]
        m.markers.append((t, st, list(rd('>%di' % n))))
    cells = []
    for _ in range(rd('>i')[0]):
        n, c = rd('>iH'); cells.extend([c] * n)
    m.cells = cells
    info = []
    for st, fb in m.pal:
        nm, pr = parse(st)
        info.append((nm, pr))
    m.info = info
    return m


def parse(st):
    nm = st.split('[')[0]
    pr = {}
    if '[' in st:
        for kv in st[st.index('[') + 1:-1].split(','):
            k, _, v = kv.partition('=')
            pr[k] = v
    return nm, pr


PASS_PROPS = {'meiwaku:call_button', 'meiwaku:train_rail_marker', 'meiwaku:auto_door', 'meiwaku:gym_mat', 'meiwaku:whoopee_cushion',
              'meiwaku:banana_peel', 'meiwaku:toy_spider', 'meiwaku:cola_bottle'}
PASS_SUB = ('carpet', 'button', 'banner', 'sign', 'torch', 'lever', 'rail', 'pressure_plate', 'candle', 'potted_', 'fern', 'tulip',
            'chain', 'lantern', 'ladder', 'poppy', 'dandelion', 'azure_bluet', 'blue_orchid', 'allium', 'oxeye_daisy', 'cornflower',
            '_door', 'bed')
NOFLOOR_SUB = ('fence', '_wall', 'iron_bars', 'water', 'lava', 'cactus', 'leaves', 'glass_pane', 'chain', 'lantern', 'bamboo')
SEATS = {'meiwaku:chair', 'meiwaku:office_chair', 'meiwaku:sofa', 'meiwaku:school_chair', 'meiwaku:movie_seat'}
USER_FACING = {'meiwaku:product_shelf', 'meiwaku:office_desk', 'meiwaku:teacher_desk', 'meiwaku:cash_register', 'meiwaku:copy_machine',
               'meiwaku:ufo_catcher', 'meiwaku:punching_machine', 'meiwaku:medal_pusher', 'meiwaku:drink_bar', 'meiwaku:hot_snack_case',
               'meiwaku:upload_pc', 'meiwaku:ticket_gate'}


class Grid:
    def __init__(self, m):
        self.m = m
        n = len(m.pal)
        self.ps = [False] * n; self.fl = [False] * n; self.air = [False] * n; self.stair = [False] * n; self.slab = [False] * n
        for i, (nm, pr) in enumerate(m.info):
            a = nm == 'minecraft:air'
            self.air[i] = a
            short = nm.split(':')[-1]
            p = a or nm in PASS_PROPS or short in ('light', 'short_grass', 'tall_grass', 'snow', 'cobweb', 'vine') or any(t in short for t in PASS_SUB)
            if 'trapdoor' in short and pr.get('open') == 'true':
                p = True
            if 'bed' in short and False:
                p = False
            if short.endswith('_door') or short == 'bell':
                p = True
            if 'glass' in short and 'pane' not in short or 'iron_bars' in short or 'fence' in short or short.endswith('_wall'):
                p = False
            if 'leaves' in short:
                p = False
            if 'lantern' in short and 'sea_' in short:
                p = False
            if short.endswith('froglight'):
                p = False
            self.ps[i] = p
            self.fl[i] = (not p) and not any(t in short for t in NOFLOOR_SUB if not (t == 'lantern' and short == 'sea_lantern')) and not a
            if 'iron_bars' in short: self.fl[i] = False
            self.stair[i] = short.endswith('_stairs')
            self.slab[i] = short.endswith('_slab')

    def idx(self, x, y, z):
        m = self.m
        if 0 <= x < m.W and 0 <= y < m.H and 0 <= z < m.D:
            return m.cells[(y * m.D + z) * m.W + x]
        return 0 if y >= 0 else -1

    def passable(self, x, y, z):
        i = self.idx(x, y, z)
        if i == -1: return False
        return self.ps[i]

    def floor_ok(self, x, fy, z):
        i = self.idx(x, fy, z)
        if i == -1 or i == 0: return False
        if not self.fl[i]: return False
        return self.passable(x, fy + 1, z) and self.passable(x, fy + 2, z)

    def lift(self, x, fy, z):
        i = self.idx(x, fy, z)
        return i > 0 and (self.stair[i] or self.slab[i])


def bfs(g, starts, limit_y=None):
    seen = set()
    q = deque()
    for s in starts:
        if s not in seen: seen.add(s); q.append(s)
    while q:
        x, fy, z = q.popleft()
        for dx, dz in VEC.values():
            nx, nz = x + dx, z + dz
            for ny in (fy + 1, fy, fy - 1, fy - 2, fy - 3):
                if (nx, ny, nz) in seen: continue
                if not g.floor_ok(nx, ny, nz): continue
                if ny == fy + 1 and not (g.lift(nx, ny, nz) or g.lift(x, fy, z)): continue
                if ny == fy + 1 and not g.passable(x, fy + 3, z): continue
                if ny < fy and not (g.passable(nx, fy + 1, nz) and g.passable(nx, fy + 2, nz)): continue
                seen.add((nx, ny, nz)); q.append((nx, ny, nz))
                break
    return seen


def nodes_at(g, x, y, z):
    """マーカー(足元 y)の立つ床ノード。"""
    for fy in (y - 1, y - 2, y):
        if g.floor_ok(x, fy, z): return (x, fy, z)
    return None


def check_map(m, issues):
    g = Grid(m)
    W, H, D = m.W, m.H, m.D
    ex = [v for t, s, v in m.markers if t == 'exit']
    if not ex:
        issues.append('exit マーカーが無い'); return
    ex = ex[0]
    st = nodes_at(g, ex[0], ex[1], ex[2])
    if not st:
        issues.append('exit(%d,%d,%d) が立てる床でない' % tuple(ex)); return
    seen = bfs(g, [st])
    reach_xz = {}
    for (x, fy, z) in seen: reach_xz.setdefault((x, z), []).append(fy)
    # 参考: 幅1の細い通路になっている歩行マス（2x2 のどれにも入らない）の数
    narrow = 0
    for (x, fy, z) in seen:
        okk = False
        for ox in (0, -1):
            for oz in (0, -1):
                if all((x + ox + a, fy, z + oz + b) in seen for a in (0, 1) for b in (0, 1)): okk = True
        if not okk: narrow += 1
    m.narrow = narrow
    # マーカー
    for t, s, v in m.markers:
        if t in ('npc', 'cart', 'spawn'):
            n = nodes_at(g, v[0], v[1], v[2])
            ci = g.idx(v[0], v[1], v[2])
            if ci > 0 and m.info[ci][0] in SEATS:            # 座って待つ役は、座席の隣に歩いて行ければよい
                if any((v[0] + dx, fy, v[2] + dz) in seen for dx, dz in VEC.values() for fy in (v[1] - 1, v[1] - 2, v[1])):
                    continue
            if not n or n not in seen:
                issues.append('歩いて届かない %s%s (%d,%d,%d)' % (t, ':' + s if s else '', v[0], v[1], v[2]))
    # 床ノードのうち届かない領域（屋内＝頭上8以内に天井がある所だけ）
    un = []
    for z in range(D):
        for x in range(W):
            for fy in range(0, H - 2):
                if (x, fy, z) in seen: continue
                if not g.floor_ok(x, fy, z): continue
                if m.info[g.idx(x, fy, z)][0].startswith('meiwaku:'): continue
                if any((x, f2, z) in seen and all(g.idx(x, yy, z) > 0 and not g.ps[g.idx(x, yy, z)] for yy in range(f2 + 1, fy)) for f2 in range(max(0, fy - 6), fy)):
                    continue                               # 棚・カウンター・箱の天板（歩ける床の上に積んだもの）
                if fy >= 1 and g.passable(x, fy - 1, z) and (g.slab[g.idx(x, fy, z)] or g.stair[g.idx(x, fy, z)]): continue   # ひさし・屋根
                if fy <= 4 and all(g.idx(x, yy, z) > 0 and not g.ps[g.idx(x, yy, z)] for yy in range(0, fy)):
                    continue
                roofed = any(g.idx(x, y, z) > 0 and not g.ps[g.idx(x, y, z)] for y in range(fy + 3, min(H, fy + 10)))
                if roofed: un.append((x, fy, z))
    unset = set(un)
    done = set(); comps = []
    for n in un:
        if n in done: continue
        comp = []; q = deque([n]); done.add(n)
        while q:
            c = q.popleft(); comp.append(c)
            for dx, dz in VEC.values():
                for dy in (-1, 0, 1):
                    nn = (c[0] + dx, c[1] + dy, c[2] + dz)
                    if nn in unset and nn not in done: done.add(nn); q.append(nn)
        comps.append(comp)
    for comp in comps:
        xs0 = [c[0] for c in comp]; zs0 = [c[2] for c in comp]
        cs_ = {(c[0], c[2]) for c in comp}
        fat = sum(1 for (cx_, cz_) in cs_ if sum(((cx_ + dx_, cz_ + dz_) in cs_) for dx_, dz_ in VEC.values()) >= 3)
        if len(comp) >= 9 and fat >= 4:
            xs = [c[0] for c in comp]; zs = [c[2] for c in comp]; ys = [c[1] for c in comp]
            issues.append('届かない屋内の床 %d マス x%d-%d z%d-%d y%d（部屋につながる扉/階段が無い？）' % (len(comp), min(xs), max(xs), min(zs), max(zs), min(ys)))
    # 椅子・向く側
    for z in range(D):
        for y in range(H):
            for x in range(W):
                i = m.cells[(y * D + z) * W + x]
                if not i: continue
                nm, pr = m.info[i]
                if nm in SEATS:
                    ok = False
                    for dx, dz in VEC.values():
                        for fy in (y - 1, y, y - 2):
                            if (x + dx, fy, z + dz) in seen: ok = True
                    if not ok:
                        issues.append('椅子/座席に歩いて近づけない %s (%d,%d,%d)' % (nm.split(':')[1], x, y, z))
                if nm in USER_FACING and nm != 'meiwaku:product_shelf' or (nm == 'meiwaku:product_shelf' and y == 1):
                    f = pr.get('facing')
                    if f in VEC:
                        dx, dz = VEC[f]
                        ok = any((x + dx, fy, z + dz) in seen for fy in (y - 1, y - 2, y))
                        sj = g.idx(x + dx, y, z + dz)
                        if sj > 0 and m.info[sj][0] in SEATS: ok = True
                        sj = g.idx(x + dx, y - 1, z + dz)
                        if sj > 0 and m.info[sj][0] in SEATS: ok = True            # 机の上の物（PC）の手前の椅子
                        if not ok and nm != 'meiwaku:product_shelf':
                            issues.append('%s の使う側が空いていない/届かない (%d,%d,%d) facing=%s' % (nm.split(':')[1], x, y, z, f))
    # 階段
    for z in range(D):
        for y in range(1, H):
            for x in range(W):
                i = m.cells[(y * D + z) * W + x]
                if not i or not g.stair[i]: continue
                nm, pr = m.info[i]
                f = pr.get('facing'); half = pr.get('half', 'bottom')
                if half != 'bottom' or f not in VEC: continue
                below = g.idx(x, y - 1, z)
                if below <= 0 or g.ps[below]: continue        # 浮いた階段は飾り（ひさし等）
                if not (g.passable(x, y + 1, z) and g.passable(x, y + 2, z)):
                    issues.append('階段の頭上がふさがっている (%d,%d,%d)' % (x, y, z)); continue
                dx, dz = VEC[f]
                up = any(g.floor_ok(x + dx, fy, z + dz) for fy in (y, y + 1))
                dn = any(g.floor_ok(x - dx, fy, z - dz) for fy in (y - 1, y))
                roofed_ = any(g.idx(x, yy, z) > 0 and not g.ps[g.idx(x, yy, z)] for yy in range(y + 3, min(H, y + 12)))
                if roofed_ and (x, y, z) not in seen and not any((x + ddx, ff, z + ddz) in seen for ddx, ddz in VEC.values() for ff in (y - 1, y, y + 1)):
                    issues.append('階段に歩いて届かない (%d,%d,%d) facing=%s' % (x, y, z, f))
                if not (up or dn):
                    continue                                   # 段の途中だけ見ても仕方ない（連結は BFS が見る）
                if up and not dn and (x, y, z) in seen:
                    continue
    # ドア
    for z in range(D):
        for y in range(H):
            for x in range(W):
                i = m.cells[(y * D + z) * W + x]
                if not i: continue
                nm, pr = m.info[i]
                if not nm.endswith('_door') or pr.get('half') != 'lower': continue
                f = pr.get('facing')
                LV = {'north': (-1, 0), 'east': (0, -1), 'south': (1, 0), 'west': (0, 1)}[f]
                jn = g.idx(x + LV[0], y, z + LV[1])
                if jn > 0 and m.info[jn][0] == nm and m.info[jn][1].get('facing') == f and m.info[jn][1].get('half') == 'lower':
                    if not (pr.get('hinge') == 'right' and m.info[jn][1].get('hinge') == 'left'):
                        issues.append('両開きのドアの蝶番が逆（取っ手が外側） (%d,%d,%d) 左のドアは hinge=left・右は hinge=right' % (x, y, z))
                up = g.idx(x, y + 1, z)
                if up <= 0 or m.info[up][0] != nm or m.info[up][1].get('half') != 'upper':
                    issues.append('ドアの上段が無い (%d,%d,%d)' % (x, y, z))
                dx, dz = VEC[f]
                px, pz = -dz, dx
                for s in (1, -1):
                    for yy in (y, y + 1):
                        j = g.idx(x + px * s, yy, z + pz * s)
                        if j > 0 and m.info[j][0] == nm and m.info[j][1].get('facing') == f:
                            continue                       # 両開き
                        if j <= 0 or g.ps[j]:
                            issues.append('ドアの横が壁でない (%d,%d,%d) 横(%d,%d,%d)' % (x, y, z, x + px * s, yy, z + pz * s)); break
                if g.idx(x, y - 1, z) <= 0 or g.ps[g.idx(x, y - 1, z)]:
                    issues.append('ドアの足元に床が無い (%d,%d,%d)' % (x, y, z))
                sides_seen = [any((x + dx * s, fy, z + dz * s) in seen for fy in (y - 1, y - 2, y)) for s in (1, -1)]
                if not any(sides_seen):
                    issues.append('ドアの両側とも歩いて届かない (%d,%d,%d)' % (x, y, z))
                for s in (1, -1):
                    ax_, az_ = x + dx * s, z + dz * s
                    if not any(g.floor_ok(ax_, fy, az_) for fy in (y - 1, y - 2, y)) :
                        issues.append('ドアの前後が空いていない/床が無い (%d,%d,%d) 側(%d,%d)' % (x, y, z, ax_, az_))
    # 2段のブロック（ufo_catcher / auto_door）は上段（upper=true）が要る
    for z in range(D):
        for y in range(H):
            for x in range(W):
                i = m.cells[(y * D + z) * W + x]
                if not i: continue
                nm, pr = m.info[i]
                if nm in ('meiwaku:ufo_catcher', 'meiwaku:auto_door') and pr.get('upper') != 'true':
                    j = g.idx(x, y + 1, z)
                    if j <= 0 or m.info[j][0] != nm or m.info[j][1].get('upper') != 'true':
                        issues.append('%s の上段(upper=true)が無い (%d,%d,%d)' % (nm.split(':')[1], x, y, z))
    # 入口・通路にトラップドアの柵を置かない（床から2段以内で3つ以上連続）
    for z in range(D):
        for x in range(W):
            run = 0
            for x2 in range(x, min(W, x + 3)):
                j = g.idx(x2, 1, z)
                if j > 0 and 'trapdoor' in m.info[j][0] and m.info[j][1].get('open') == 'true' and m.info[j][1].get('half') == 'bottom': run += 1
            if run == 3 and x % 1 == 0 and (x == 0 or not (g.idx(x - 1, 1, z) > 0 and 'trapdoor' in m.info[g.idx(x - 1, 1, z)][0])):
                issues.append('床ぎわにトラップドアが3つ以上並ぶ（柵のように見える） (%d,1,%d)' % (x, z))
    # 浮き
    FLOATERS = ('meiwaku:', '_door', 'bed', 'potted_', 'chair')
    for z in range(D):
        for y in range(1, H):
            for x in range(W):
                i = m.cells[(y * D + z) * W + x]
                if not i: continue
                nm, pr = m.info[i]
                short = nm.split(':')[-1]
                if nm in ('meiwaku:call_button', 'meiwaku:noise_meter', 'meiwaku:train_rail_marker', 'meiwaku:movie_screen', 'meiwaku:punching_machine') or 'trapdoor' in short or 'button' in short or 'banner' in short or 'sign' in short:
                    continue
                if nm.startswith('meiwaku:') or short.endswith('_door') or short.endswith('_bed') or short.startswith('potted_'):
                    if pr.get('half') == 'upper': continue
                    below = g.idx(x, y - 1, z)
                    if below <= 0 or (g.ps[below] and not m.info[below][0].endswith('_carpet') and 'meiwaku' not in m.info[below][0] and 'slab' not in m.info[below][0]):
                        if below > 0 and nm.startswith('meiwaku:') and m.info[below][0].startswith('meiwaku:'):
                            continue
                        issues.append('宙に浮いている %s (%d,%d,%d)' % (short, x, y, z))
    return g


def town_check(maps, issues):
    items = []
    for ln in open(os.path.join(RES, 'town.txt'), encoding='utf-8'):
        t = ln.split()
        if t and t[0] == 'item': items.append((t[1], int(t[2]), int(t[3]), int(t[4])))
    gaps = {'N': [], 'S': []}
    for ln in open(os.path.join(RES, 'town.txt'), encoding='utf-8'):
        t = ln.split()
        if t and t[0] == 'gap': gaps[t[1]].append((int(t[2]), int(t[3])))
    def rot(k, x, z):
        for _ in range(k % 4): x, z = -z - 1, x
        return x, z
    boxes = {}
    xf = {}
    for name, k, ox, oz in items:
        m = maps[name]
        cs = [rot(k, x, z) for x in (0, m.W - 1) for z in (0, m.D - 1)]
        boxes[name] = (min(c[0] for c in cs) + ox, max(c[0] for c in cs) + ox, min(c[1] for c in cs) + oz, max(c[1] for c in cs) + oz)
        xf[name] = (k, ox, oz)
    names = list(boxes)
    for i, a in enumerate(names):
        for b in names[i + 1:]:
            A, B = boxes[a], boxes[b]
            if A[0] <= B[1] and B[0] <= A[1] and A[2] <= B[3] and B[2] <= A[3]:
                issues.append('town: 建物が重なる %s %s と %s %s' % (a, A, b, B))
    # 線路の通り道（marker の列＋両端に 64 ブロック。幅3×高さ3）
    MARGIN = 64
    for name in names:
        m = maps[name]
        rails = [v for t, s, v in m.markers if t == 'train_rail']
        if not rails: continue
        k, ox, oz = xf[name]
        pts = []
        for idx, x, y, z in rails:
            a, b = rot(k, x, z); pts.append((a + ox, y, b + oz))
        xs = [p[0] for p in pts]; zs = [p[2] for p in pts]
        along_x = (max(xs) - min(xs)) >= (max(zs) - min(zs))
        if along_x:
            cz = sorted(zs)[len(zs) // 2]
            box = (min(xs) - MARGIN, max(xs) + MARGIN, cz - 1, cz + 1)
        else:
            cx = sorted(xs)[len(xs) // 2]
            box = (cx - 1, cx + 1, min(zs) - MARGIN, max(zs) + MARGIN)
        for o in names:
            if o == name: continue
            B = boxes[o]
            if o.startswith('road'):
                continue
            if box[0] <= B[1] and B[0] <= box[1] and box[2] <= B[3] and B[2] <= box[3]:
                issues.append('town: 線路の通り道 x%d-%d z%d-%d が %s %s と交差（電車が貫通）' % (box[0], box[1], box[2], box[3], o, B))
    # 入口と道路
    road = maps['road']
    rk, rox, roz = xf['road']
    gr = Grid(road)
    for name in names:
        if name.startswith('road'): continue
        m = maps[name]
        ex = [v for t, s, v in m.markers if t == 'exit'][0]
        k, ox, oz = xf[name]
        a, b = rot(k, ex[0], ex[2]); tx, tz = a + ox, b + oz
        side = 'N' if tz < 0 else 'S'
        if not any(lo <= tx <= hi for lo, hi in gaps[side]):
            issues.append('town: %s の入口 x=%d が道路の広場に入っていない' % (name, tx)); continue
        # 道路側のセル（0 行または 39 行）が歩ける床か（road2/3 は x を引く）
        rn = 'road' if tx < 160 else ('road2' if tx < 320 else 'road3')
        rm = maps[rn]; gx = tx - (0 if rn == 'road' else (160 if rn == 'road2' else 320))
        gg = Grid(rm)
        rz = 0 if side == 'N' else rm.D - 1
        if not any(gg.floor_ok(gx, fy, rz) for fy in (0, 1)):
            issues.append('town: %s の入口前の道路 (x=%d,z=%d) が歩ける床でない' % (name, tx, rz))
        if tz not in (-1, 40):
            issues.append('town: %s の入口が道路に隣接していない z=%d' % (name, tz))


def main():
    names = sorted(f[:-6] for f in os.listdir(RES) if f.endswith('.mwmap'))
    maps = {n: read(os.path.join(RES, n + '.mwmap')) for n in names}
    out = []
    total = 0
    for n in names:
        issues = []
        check_map(maps[n], issues)
        # 同じ種類をまとめる
        out.append('== %s (%dx%dx%d): %d 件   [参考: 幅1の歩行マス %d]' % (n, maps[n].W, maps[n].D, maps[n].H, len(issues), getattr(maps[n], 'narrow', 0)))
        for s in issues[:60]: out.append('  - ' + s)
        if len(issues) > 60: out.append('  ... ほか %d 件' % (len(issues) - 60))
        total += len(issues)
    issues = []
    town_check(maps, issues)
    out.append('== town: %d 件' % len(issues))
    for s in issues: out.append('  - ' + s)
    total += len(issues)
    out.append('合計 %d 件' % total)
    open(OUT, 'w', encoding='utf-8').write('\n'.join(out) + '\n')
    print('\n'.join(out[-3:]), 'total', total)
    return total


if __name__ == '__main__':
    sys.exit(1 if main() else 0)
