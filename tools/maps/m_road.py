from lib import *

W, H, D = 160, 12, 40
GAPS_N = [(42, 53), (122, 133)]      # 北側の広場（建物の入口に合わせる）
GAPS_S = [(30, 41), (98, 109)]
CROSS = [(18, 21), (66, 69), (112, 115), (146, 149)]
ROAD0, ROAD1 = 10, 29


def in_ranges(x, rs, pad=0):
    return any(a - pad <= x <= b + pad for a, b in rs)


SHOPS = {
    # 名前: (壁色, 屋根色, 日よけ色, 内装, 看板文字候補, 看板色)
    'ramen': ('red', 'white', 'red', 'stools', ['ラーメン', '麺'], 'yellow'),
    'cafe': ('brown', 'white', 'orange', 'tables', ['カフェ', '茶'], 'white'),
    'mart': ('white', 'blue', 'lime', 'shelves', ['マート'], 'lime'),
    'drug': ('white', 'green', 'green', 'shelves', ['ドラッグ', '薬'], 'white'),
    'bakery': ('orange', 'yellow', 'yellow', 'shelves', ['パン'], 'white'),
    'bar': ('black', 'gray', 'red', 'stools', ['バー'], 'yellow'),
    'book': ('light_gray', 'brown', 'blue', 'shelves', ['ブック', '本'], 'white'),
    'game': ('purple', 'magenta', 'magenta', 'shelves', ['ゲーム'], 'yellow'),
    'hair': ('white', 'red', 'cyan', 'tables', ['ヘア'], 'red'),
    'sushi': ('light_blue', 'white', 'blue', 'stools', ['スシ', '寿司'], 'white'),
}
def make_shops(gaps, w, types):
    """広場（gaps）を除いた区間を 20〜30 幅の店に割る。"""
    segs, x = [], 0
    for a, b in sorted(gaps) + [(w + 1, w + 1)]:
        if a - 1 - x + 1 >= 14:
            segs.append((x, a - 1))
        x = b + 1
    out, i = [], 0
    for a, b in segs:
        n = max(1, round((b - a + 1) / 25))
        wd = (b - a + 1) // n
        for k in range(n):
            x0 = a + k * wd
            x1 = b if k == n - 1 else x0 + wd - 1
            out.append((x0, x1, types[i % len(types)])); i += 1
    return out


def build(name='road', gaps_n=None, gaps_s=None):
    global GAPS_N, GAPS_S
    GAPS_N = gaps_n if gaps_n is not None else [(42, 53), (122, 133)]
    GAPS_S = gaps_s if gaps_s is not None else [(30, 41), (98, 109), (143, 154)]
    N_SHOPS = make_shops(GAPS_N, W, ['bar', 'bakery', 'cafe', 'mart', 'ramen', 'game', 'book'])
    S_SHOPS = make_shops(GAPS_S, W, ['drug', 'sushi', 'book', 'hair', 'cafe', 'bakery', 'ramen'])
    m = Map(name, W, H, D)
    m.anchor = (80, 1, 33)
    R = m.rng
    gray = sp('gray_concrete'); white = sp('white_concrete'); yel = sp('yellow_concrete')
    walk = sp('smooth_stone'); brick = sp('stone_bricks')
    # ---------- 地面 ----------
    m.fill(0, 0, 0, W - 1, 0, D - 1, brick)
    m.fill(0, 0, ROAD0, W - 1, 0, ROAD1, gray)
    for z in (5, 6, 7, 8, 31, 32, 33, 34):
        for x in range(W):
            m.put(x, 0, z, walk if (x + z) % 7 else sp('polished_andesite'))
    # 路面標示
    for x in range(W):
        m.put(x, 0, ROAD0, white); m.put(x, 0, ROAD1, white)               # 外側線（実線）
        m.put(x, 0, 19, yel); m.put(x, 0, 20, yel)                         # センターライン（黄・二重）
        if (x // 4) % 2 == 0 and not in_ranges(x, CROSS, 2):               # 車線の破線
            m.put(x, 0, 15, white); m.put(x, 0, 24, white)
    for (a, b) in CROSS:                                                   # 横断歩道
        for z in range(ROAD0 + 1, ROAD1):
            for x in range(a, b + 1):
                m.put(x, 0, z, white if z % 2 == 0 else gray)
        for x in range(a, b + 1):                                          # 歩道側の点字ブロック
            for z in (8, 31):
                m.put(x, 0, z, yel)
        m.fill(a - 2, 0, ROAD0 + 1, a - 2, 0, 18, white)
    # ---------- ガードレール ----------
    def guard(z):
        for x in range(W):
            if in_ranges(x, CROSS, 0) or in_ranges(x, [(76, 87), (52, 63)]) or in_ranges(x, GAPS_N + GAPS_S, 0):
                continue
            m.put(x, 1, z, sp('smooth_stone_slab', type='top'))
            if x % 4 == 0:
                m.put(x, 1, z, sp('iron_bars'))
    guard(9); guard(30)
    # ---------- 広場（建物の入口前） ----------
    for (a, b), side in [(g, 'N') for g in GAPS_N] + [(g, 'S') for g in GAPS_S]:
        zs = range(0, 5) if side == 'N' else range(35, 40)
        for z in zs:
            for x in range(a, b + 1):
                m.put(x, 0, z, sp('smooth_quartz') if (x + z) % 2 else sp('polished_diorite'))
        zf = 4 if side == 'N' else 35
        for x in (a - 1, b + 1):
            for z in zs:
                m.fill(x, 1, z, x, 1, z, sp('stone_brick_wall'))
        for x in (a, b):
            m.fill(x, 1, zf, x, 4, zf, sp('quartz_pillar', axis='y'))
            m.put(x, 5, zf, sp('lantern'))
        zp = 0 if side == 'N' else 39
        for x in (a + 2, b - 2):
            m.put(x, 1, zp, sp('potted_fern'))
    BUS = [(75, 87, 'N'), (52, 64, 'S')]
    DOORS = []
    # ---------- 小さな店 ----------
    def shop(x0, x1, kind, side):
        wall, roof, awn, interior, texts, scol = SHOPS[kind]
        wallb = sp(wall + '_concrete'); roofb = sp(roof + '_concrete'); awnb = sp(awn + '_wool')
        zb = (lambda d: d) if side == 'N' else (lambda d: 39 - d)
        out = 'south' if side == 'N' else 'north'
        back, front = zb(0), zb(4)
        step = 1 if side == 'N' else -1
        m.fill(x0, 0, min(back, front), x1, 0, max(back, front), sp('oak_planks') if interior != 'shelves' else sp('smooth_quartz'))
        for x in range(x0, x1 + 1):
            for y in range(1, 5):
                m.put(x, y, back, wallb)
                is_edge = x in (x0, x1)
                m.put(x, y, front, wallb if is_edge or y == 4 or (x - x0) % 6 == 0 else sp('light_blue_stained_glass'))
            m.put(x, 5, back, roofb)
            for d in range(0, 5):
                m.put(x, 5, zb(d), roofb)
        for d in range(0, 5):
            for y in range(1, 5):
                m.put(x0, y, zb(d), wallb); m.put(x1, y, zb(d), wallb)
        # ドア
        cx = (x0 + x1) // 2
        for (ba, bb, bs) in BUS:                                              # バス停の屋根と重ならないよう入口をずらす
            if bs == side and cx - 2 <= bb and cx + 3 >= ba:
                cx = x0 + 4 if (ba - x0) >= 7 else x1 - 5
        DOORS.append((cx, front + step, side))
        for dx in (0, 1):
            m.put(cx + dx, 1, front, sp('oak_door', facing=out, half='lower', hinge='left' if dx == 0 else 'right', open=False, powered=False))
            m.put(cx + dx, 2, front, sp('oak_door', facing=out, half='upper', hinge='left' if dx == 0 else 'right', open=False, powered=False))
        m.put(cx - 1, 3, front, sp('light_blue_stained_glass')); m.put(cx + 2, 3, front, sp('light_blue_stained_glass'))
        # 日よけ
        az = front + step
        for x in range(x0, x1 + 1):
            m.put(x, 4, az, awnb if (x - x0) % 2 == 0 else sp('white_wool'))
        # 看板（屋根の上、道路向き）
        sw = x1 - x0 + 1
        txt = [t for t in texts if Map.jsize(t, 6)[0] + 2 <= sw]
        m.fill(x0, 6, front, x1, 12, front, sp(wall + '_concrete') if wall != 'white' else sp('gray_concrete'))
        m.fill(x0, 6, front, x1, 6, front, sp(scol + '_concrete')); m.fill(x0, 12, front, x1, 12, front, sp(scol + '_concrete'))
        if txt:
            t = txt[0]
            tw = Map.jsize(t, 6)[0]
            if side == 'N':
                m.jtext(t, x0 + (sw - tw) // 2, 7, front + 1, sp(scol + '_concrete'), view='S', px=6)
            else:
                m.jtext(t, x1 - (sw - tw) // 2, 7, front - 1, sp(scol + '_concrete'), view='N', px=6)
        # 内装
        mid = zb(2); nb = zb(1); fr = zb(3)
        if interior == 'stools':
            for x in range(x0 + 2, x1 - 1):
                m.put(x, 1, mid, sp('spruce_slab', type='top'))
                if (x - x0) % 3 == 1:
                    m.put(x, 1, fr, P('chair', facing='north' if side == 'N' else 'south'))
            for x in range(x0 + 1, x1):
                m.put(x, 1, nb, sp('smooth_quartz'))
        elif interior == 'shelves':
            for x in range(x0 + 1, x1):
                for y in (1, 2):
                    m.put(x, y, back + step, P('product_shelf', facing=out, product=R.choice(['snack', 'drink', 'toilet_paper', 'toy', 'veggie'])))
            for x in range(x0 + 3, x1 - 2, 4):
                m.put(x, 1, mid, P('product_shelf', facing=out, product=R.choice(['snack', 'drink', 'toy'])))
        else:  # tables
            for tx in range(x0 + 3, x1 - 2, 6):
                m.put(tx, 1, mid, sp('spruce_slab', type='top'))
                m.put(tx - 1, 1, mid, P('chair', facing='east')); m.put(tx + 1, 1, mid, P('chair', facing='west'))
        # 外装の細かい飾り: 角の柱・屋上の室外機・入口脇の植木鉢と看板灯
        for x in (x0, x1):
            for y in range(1, 6):
                m.put(x, y, front, sp('stone_bricks') if y % 2 else wallb)
        cxx = (x0 + x1) // 2
        if x1 - x0 > 8:
            for (ax_) in (x0 + 2, x1 - 4):
                for dx in (0, 1):
                    m.put(ax_ + dx, 6, mid, sp('iron_block')); m.put(ax_ + dx, 7, mid, sp('iron_trapdoor', facing='north', half='bottom', open=False))
        for px in (cxx - 3, cxx + 4):
            if x0 + 1 < px < x1 - 1 and m.get(px, 1, front + step) == AIR:
                m.put(px, 1, front + step, sp('potted_fern') if px < cxx else sp('potted_azalea_bush'))
        m.put(x0 + 2, 4, mid, sp('sea_lantern'))
        m.put(x1 - 2, 4, mid, sp('sea_lantern'))
        m.npc('CLERK', (x0 + x1) // 2 + 2, 1, nb, 2)
    for (a, b, k) in N_SHOPS:
        shop(a, b, k, 'N')
    for (a, b, k) in S_SHOPS:
        shop(a, b, k, 'S')
    # ---------- 街灯・街路樹・自販機・ベンチ ----------
    for x in range(8, W, 16):
        for z in (8, 31):
            if in_ranges(x, CROSS, 1) or in_ranges(x, [(76, 87), (52, 63)]):
                continue
            m.fill(x, 1, z, x, 5, z, sp('stone_brick_wall'))
            m.put(x, 6, z, sp('lantern'))
            dz = 1 if z == 8 else -1
    for x in range(14, W, 20):
        for z in (6, 33):
            if in_ranges(x, CROSS, 3) or in_ranges(x, GAPS_N + GAPS_S, 2) or in_ranges(x, [(74, 90), (50, 65)], 0):
                continue
            m.fill(x, 1, z, x, 3, z, sp('oak_log', axis='y'))
            for dx in range(-2, 3):
                for dz in range(-2, 3):
                    for dy in range(3, 6):
                        if abs(dx) + abs(dz) + abs(dy - 4) <= 3 and not (dx == 0 and dz == 0 and dy < 4):
                            m.put(x + dx, dy + 1 if dy >= 4 else dy, z + dz, sp('oak_leaves', persistent=True, distance=7))
            m.put(x, 7, z, sp('oak_leaves', persistent=True, distance=7))
    # 自販機
    vend = [(10, 5, 'red'), (51, 34, 'blue'), (100, 5, 'orange'), (101, 5, 'red'), (111, 34, 'blue'), (145, 5, 'lime'), (30, 5, 'blue'), (80, 34, 'red')]
    for (x, z, c) in vend:
        if any(abs(x - dxx) <= 2 and z == dzz for (dxx, dzz, _s) in DOORS) or any(a <= x <= b and (z == 34 if s == 'S' else z == 5) for (a, b, s) in BUS):
            continue
        m.put(x, 1, z, sp(c + '_concrete')); m.put(x, 2, z, sp('light_blue_stained_glass'))
        m.put(x, 3, z, sp('white_concrete'))
    # ベンチ（chair は seats タグ）
    for (x, z, fc) in [(24, 7, 'south'), (25, 7, 'south'), (45, 33, 'north'), (46, 33, 'north'), (92, 7, 'south'), (93, 7, 'south'), (150, 33, 'north'), (105, 7, 'south'), (141, 7, 'south'), (11, 33, 'north')]:
        if any(abs(x - dxx) <= 2 and abs(z - dzz) <= 1 for (dxx, dzz, _s) in DOORS):
            continue
        m.put(x, 1, z, P('chair', facing=fc))
    # ---------- 信号機（飾り） ----------
    for (a, b) in CROSS:
        for (x, z) in [(a - 1, 8), (b + 1, 31), (a - 1, 31), (b + 1, 8)]:
            m.fill(x, 1, z, x, 4, z, sp('light_gray_concrete'))
            m.put(x, 5, z, sp('lime_concrete')); m.put(x, 6, z, sp('yellow_concrete')); m.put(x, 7, z, sp('red_concrete'))
            m.put(x, 8, z, sp('black_concrete'))
    # 信号機の腕（道路の上、飾り）: 中央にぶら下げる灯
    # ---------- バス停 ----------
    def bus_stop(x0, x1, side):
        z0 = 5 if side == 'N' else 31
        zb, zf = (5, 8) if side == 'N' else (34, 31)
        step = 1 if side == 'N' else -1
        out = 'south' if side == 'N' else 'north'
        for x in range(x0, x1 + 1):
            m.put(x, 4, zb, sp('smooth_stone_slab', type='bottom')); m.put(x, 4, zb + step, sp('smooth_stone_slab', type='bottom'))
            m.put(x, 4, zb + 2 * step, sp('smooth_stone_slab', type='bottom')); m.put(x, 4, zb + 3 * step, sp('smooth_stone_slab', type='bottom'))
            for y in (1, 2, 3):
                m.put(x, y, zb, sp('light_blue_stained_glass'))
        for x in (x0, x1):
            m.fill(x, 1, zf, x, 3, zf, sp('iron_bars'))
            m.fill(x, 1, zb, x, 3, zb, sp('light_gray_concrete'))
        for x in range(x0 + 2, x1 - 1):
            m.put(x, 1, zb + step, P('chair', facing=out))
        m.put(x0 + 1, 4, zb + 2 * step, sp('sea_lantern'))
        m.fill(x1 + 2, 1, zf, x1 + 2, 4, zf, sp('iron_bars'))
        m.fill(x1 + 1, 5, zf, x1 + 3, 6, zf, sp('red_concrete'))
    bus_stop(76, 84, 'N'); bus_stop(53, 61, 'S')
    # ---------- 車レーン（上下線×内外）----------
    def loop(xa, xb, za, zb, n=16):
        pts = []
        xs = list(range(xa, xb + 1, n)); xs = xs if xs[-1] == xb else xs + [xb]
        for x in xs: pts.append((x, 1, za))
        pts.append((xb, 1, (za + zb) // 2))
        for x in reversed(xs): pts.append((x, 1, zb))
        pts.append((xa, 1, (za + zb) // 2))
        return pts
    outer = loop(3, 157, 12, 27); inner = loop(8, 152, 17, 22)
    def rot(l, k): return l[k:] + l[:k]
    for i in range(3):
        m.lane(i, rot(outer, i * len(outer) // 3))
        m.lane(3 + i, rot(inner, i * len(inner) // 3))
    # ---------- 通行人 ----------
    for i, x in enumerate(range(8, 156, 9)):
        m.npc('PEDESTRIAN', x, 1, 6 if i % 2 == 0 else 33, 14)
    m.npc('PEDESTRIAN', 80, 1, 7, 10); m.npc('PEDESTRIAN', 64, 1, 32, 10)
    m.exit(80, 1, 7)
    m.spawn(80, 1, 33)
    return m
