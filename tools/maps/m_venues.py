"""第2弾の舞台8つ: convenience / family_restaurant / library / school / station / park / arcade / cinema。
どれも入口は南壁（扉は anchor の x を中心に幅8）。anchor は敷地の南端の行、扉の中央。"""
from lib import *

WH = sp('white_concrete'); GL = sp('light_blue_stained_glass'); QP = sp('quartz_pillar', axis='y')
LAMP = sp('sea_lantern')
FLOWERS = ['poppy', 'dandelion', 'azure_bluet', 'blue_orchid', 'allium', 'oxeye_daisy', 'cornflower', 'pink_tulip']


def pl(m, y, x, z, name, **kw):
    m.put(x, y, z, P(name, **kw))


def base(m, ax, apron=2):
    """芝＋入口前の舗装。"""
    m.fill(0, 0, 0, m.W - 1, 0, m.D - 1, sp('grass_block'))
    m.fill(0, 0, m.D - apron, m.W - 1, 0, m.D - 1, sp('stone_bricks'))
    m.fill(ax - 6, 0, m.D - apron, ax + 5, 0, m.D - 1, sp('smooth_quartz'))
    m.anchor = (ax, 1, m.D - 1)


def building(m, x0, z0, x1, z1, h, ax, wall=None, accent=None, glass=None, ceil=None, lights=True, auto=True, step=6):
    """x0..x1 / z0..z1 が外壁。内側の自由高さは y=1..h-1（y=h が壁の帯）、天井 y=h+1、パラペット y=h+2。扉は南壁(z1)の ax-4..ax+3。"""
    wall = wall or sp('white_concrete'); accent = accent or sp('gray_concrete'); glass = glass or GL; ceil = ceil or sp('smooth_quartz')
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not (x in (x0, x1) or z in (z0, z1)):
                continue
            along = x - x0 if z in (z0, z1) else z - z0
            pil = along % step == 0
            for y in range(1, h + 1):
                if pil or y == 1: b = accent
                elif y == h: b = accent
                else: b = glass
                m.put(x, y, z, b)
    m.fill(x0 + 1, h + 1, z0 + 1, x1 - 1, h + 1, z1 - 1, ceil)
    m.fill(x0, h + 1, z0, x1, h + 1, z1, accent)
    m.ring(x0, z0, x1, z1, h + 2, h + 2, wall)
    m.clear(ax - 4, 1, z1, ax + 3, h - 1, z1)
    m.fill(ax - 5, 1, z1, ax - 5, h + 2, z1, QP); m.fill(ax + 4, 1, z1, ax + 4, h + 2, z1, QP)
    if auto:
        for x in range(ax - 4, ax + 4):
            pl(m, 1, x, z1, 'auto_door', facing='south')
    if lights:
        for z in range(z0 + 2, z1 - 1):
            for x in range(x0 + 2, x1 - 1):
                if x % step == 3 and z % step == 3:
                    m.put(x, h + 1, z, LAMP)
    m.fill(ax - 6, h, z1 + 1, ax + 5, h, z1 + 1, sp('smooth_quartz_slab', type='top'))   # 庇
    m.fill(ax - 6, h, z1 + 1, ax + 5, h, z1 + 2, sp('smooth_quartz_slab', type='top'))


def sign(m, text, cx, z, y0, fg, bg, view='S', px=9):
    """屋上の看板壁（日本語）。高さ = 文字の高さ+2。y0 が看板の下端。"""
    tw, th = Map.jsize(text, px)
    x0 = cx - tw // 2
    m.fill(x0 - 2, y0, z, x0 + tw + 1, y0 + th + 1, z, bg)
    m.fill(x0 - 2, y0, z, x0 + tw + 1, y0, z, fg)
    m.jtext(text, x0, y0 + 1, z + 1, fg, view, px=px)


def tree(m, x, z, hgt=4):
    m.fill(x, 1, z, x, hgt, z, sp('oak_log', axis='y'))
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for dy in range(0, 4):
                if abs(dx) + abs(dz) + abs(dy - 1) <= 3 and not (dx == 0 and dz == 0 and dy < 1):
                    m.put(x + dx, hgt - 1 + dy, z + dz, sp('oak_leaves', persistent=True, distance=7))


def lamp(m, x, z, hgt=4):
    m.fill(x, 1, z, x, hgt, z, sp('oak_fence')); m.put(x, hgt + 1, z, sp('lantern'))


def table_set(m, x, z, w=2, d=1, y=1, button=False, chairs=True, kind='chair'):
    """w×d の卓。まわりに椅子（卓を向く）。"""
    for dx in range(w):
        for dz in range(d):
            m.put(x + dx, y, z + dz, sp('spruce_slab', type='top'))
    if button:
        pl(m, y + 1, x, z, 'call_button')
    if not chairs:
        return
    for dz in range(d):
        pl(m, y, x - 1, z + dz, kind, facing='east'); pl(m, y, x + w, z + dz, kind, facing='west')
    for dx in range(w):
        pl(m, y, x + dx, z - 1, kind, facing='south'); pl(m, y, x + dx, z + d, kind, facing='north')


# =============================================================== コンビニ
def convenience():
    """約24×18 の建物。正面は「3色ストライプの帯＋白い店名」を建物の幅いっぱいに。屋根より上へは出さない
    （店内の天井は y=5 の下げ天井、その上は使わない空間）。駐車場側にポール看板を1本。"""
    m = Map('convenience', 28, 13, 30)
    ax = 14
    base(m, ax)
    m.fill(0, 0, 20, 27, 0, 27, sp('gray_concrete'))                       # 駐車場
    for x in (1, 5, 9, 19, 23, 26):
        m.fill(x, 0, 21, x, 0, 26, WH)
    m.fill(10, 0, 20, 17, 0, 27, sp('gray_concrete'))                      # 中央の通路
    m.fill(10, 0, 28, 17, 0, 29, sp('stone_bricks'))
    m.fill(2, 0, 2, 25, 0, 19, sp('smooth_quartz'))
    m.checker(0, 3, 3, 24, 18, sp('smooth_quartz'), sp('light_gray_concrete'), 2)
    HH = 10
    building(m, 2, 2, 25, 19, HH, ax, wall=sp('white_concrete'), accent=sp('white_concrete'), step=6, lights=False)
    white = sp('white_concrete'); blue = sp('blue_concrete')
    stripes = [sp('lime_concrete'), sp('orange_concrete'), sp('red_concrete')]
    for x in range(2, 26):
        for z in (2, 19):
            for y in range(5, 10):
                m.put(x, y, z, blue if z == 19 else white)          # 看板ゾーン（正面は青地に白文字）
            for k, y in enumerate((10, 11, 12)):
                m.put(x, y, z, stripes[k])
    for z in range(3, 19):
        for x in (2, 25):
            for y in range(5, 10):
                m.put(x, y, z, white)
            for k, y in enumerate((10, 11, 12)):
                m.put(x, y, z, stripes[k])
    m.clear(ax - 6, HH, 20, ax + 5, HH, 21)                                 # building() の庇は正面の看板をさえぎるので外す
    m.fill(ax - 4, 5, 19, ax + 3, 9, 19, blue)                              # 入口上の看板ゾーンも青
    tw, th = Map.jsize('マート', 6)
    m.jtext('マート', 14 - tw // 2 + 1, 5 + (5 - th) // 2, 19, white, px=6)
    m.fill(3, 5, 3, 24, 5, 18, sp('smooth_quartz'))                         # 店内の下げ天井（その上は空洞）
    m.fill(3, 6, 3, 24, 10, 18, sp('white_concrete'))                      # 下げ天井の上は埋める（行けない空洞を作らない）
    # 棚（飲料の冷蔵ケース＝奥の壁）
    for x in range(4, 24):
        for y in (1, 2, 3):
            pl(m, y, x, 3, 'product_shelf', facing='south', product=m.rng.choice(['drink', 'drink', 'cola', 'snack']))
    for z, fc in [(7, 'north'), (8, 'south')]:
        for x in list(range(5, 11)) + list(range(14, 23)):
            for y in (1, 2):
                pl(m, y, x, z, 'product_shelf', facing=fc, product=m.rng.choice(['snack', 'snack', 'toilet_paper', 'toy', 'drink', 'empty']))
    for z in range(4, 11):                                                  # 雑誌ラック（東壁）
        pl(m, 1, 24, z, 'product_shelf', facing='west', product='toy'); pl(m, 2, 24, z, 'product_shelf', facing='west', product='toy')
    for z in range(5, 12):                                                  # 日用品（西壁）
        pl(m, 1, 3, z, 'product_shelf', facing='east', product='toilet_paper'); pl(m, 2, 3, z, 'product_shelf', facing='east', product='snack')
    # レジ・ホットスナック（手前の右。入口の通路 x10..17 は空ける）
    m.fill(18, 0, 13, 23, 0, 16, sp('gray_concrete'))
    for x in range(18, 24):
        m.put(x, 1, 14, sp('smooth_quartz'))
    m.put(19, 1, 14, P('cash_register', facing='south')); m.put(21, 1, 14, P('cash_register', facing='south'))
    m.put(20, 1, 14, P('hot_snack_case', facing='south')); m.put(22, 1, 14, P('hot_snack_case', facing='south'))
    m.put(23, 1, 14, sp('smooth_quartz'))
    m.fill(18, 4, 13, 23, 4, 13, sp('red_concrete'))
    # イートイン（窓際）
    for x in (4, 7):
        m.put(x, 1, 16, sp('spruce_slab', type='top')); m.put(x, 1, 17, P('chair', facing='north'))
    # 外: 街灯・ポール看板（駐車場側）・自販機
    lamp(m, 1, 21); lamp(m, 26, 28)
    for i in range(1, 7):
        m.put(26, i, 24, sp('stone_brick_wall'))
    m.put(26, 7, 24, sp('red_concrete')); m.put(27, 7, 24, sp('white_concrete'))
    m.put(26, 8, 24, sp('lime_concrete')); m.put(27, 8, 24, sp('orange_concrete'))
    m.put(27, 6, 24, sp('stone_brick_wall'))
    m.npc('CONVENIENCE_CLERK', 20, 1, 13, 2); m.npc('CONVENIENCE_CLERK', 8, 1, 5, 4)
    for (x, z) in [(12, 6), (12, 10), (16, 11), (6, 12), (13, 16), (4, 15)]:
        m.npc('SHOPPER', x, 1, z, 5)
    m.exit(ax, 1, 29); m.spawn(ax, 1, 24)
    return m


# =============================================================== ファミレス
def family_restaurant():
    m = Map('family_restaurant', 40, 14, 28)
    base(m, 20)
    m.checker(0, 2, 2, 37, 25, sp('birch_planks'), sp('oak_planks'), 2)
    m.fill(16, 0, 18, 23, 0, 25, sp('smooth_quartz'))
    building(m, 2, 2, 37, 25, 5, 20, wall=sp('orange_concrete'), accent=sp('red_concrete'), step=5)
    sign(m, 'ファミレス', 20, 25, 8, sp('white_concrete'), sp('red_concrete'))
    # ボックス席: 西側 3列×4行（sofa 向かい合わせ＋卓＋呼び出しボタン）
    for bx in (4, 10, 16):
        for bz in (4, 9, 14, 19):
            if bz == 19 and 16 <= bx <= 23 + 3: continue
            m.fill(bx, 0, bz - 1, bx + 3, 0, bz + 2, sp('red_wool') if (bx + bz) % 2 else sp('light_gray_wool'))
            for dz in (0, 1):
                m.put(bx, 1, bz + dz, P('sofa', facing='east'))
                m.put(bx + 3, 1, bz + dz, P('sofa', facing='west'))
                m.put(bx + 1, 1, bz + dz, sp('spruce_slab', type='top')); m.put(bx + 2, 1, bz + dz, sp('spruce_slab', type='top'))
            m.put(bx + 1, 2, bz, P('call_button')); m.put(bx + 2, 2, bz + 1, P('call_button'))
            m.fill(bx + 4, 1, bz, bx + 4, 3, bz + 1, sp('white_concrete')) if bx == 16 and False else None
    # 中央の4人席（chair）
    for (tx, tz) in [(24, 5), (24, 10), (24, 15)]:
        table_set(m, tx, tz, 2, 2, button=True)
    # ドリンクバー（北東）
    m.fill(28, 0, 3, 36, 0, 6, sp('light_blue_concrete'))
    for x in range(28, 36):
        pl(m, 1, x, 4, 'drink_bar', facing='south')
    m.fill(28, 2, 3, 36, 4, 3, sp('white_concrete')); m.fill(28, 3, 3, 36, 3, 3, sp('light_blue_stained_glass'))
    # 厨房（東の壁の中）と入口
    for z in range(9, 20):
        for y in range(1, 5):
            m.put(31, y, z, sp('white_concrete'))
    m.clear(31, 1, 13, 31, 3, 14)
    m.fill(31, 4, 13, 31, 4, 14, sp('yellow_concrete'))
    m.fill(32, 0, 9, 36, 0, 19, sp('white_terracotta'))
    for z in range(10, 19):
        m.put(36, 1, z, sp('smooth_quartz')); m.put(36, 2, z, sp('quartz_slab', type='bottom'))
    m.put(34, 1, 10, sp('blast_furnace', facing='west', lit=False)); m.put(34, 1, 17, sp('smoker', facing='west', lit=False))
    m.fill(33, 1, 12, 33, 1, 15, sp('smooth_quartz'))
    # レジ・待合
    for x in (27, 29):
        m.put(x, 1, 22, sp('smooth_quartz')); pl(m, 1, x, 22, 'cash_register', facing='south')
    m.fill(26, 1, 22, 30, 1, 22, sp('smooth_quartz'))
    m.put(27, 1, 22, P('cash_register', facing='south')); m.put(29, 1, 22, P('cash_register', facing='south'))
    for x in range(5, 10):
        m.put(x, 1, 24, P('sofa', facing='north'))
    for (x, z) in [(3, 3), (36, 24), (12, 23)]:
        m.put(x, 1, z, sp('potted_fern'))
    lamp(m, 1, 26); lamp(m, 38, 26)
    for (x, z) in [(6, 5), (12, 10), (30, 21), (33, 14), (30, 6)]:
        m.npc('WAITER', x, 1, z, 6)
    m.npc('WAITER', 33, 1, 11, 2)
    for (x, z) in [(5, 6), (12, 6), (18, 11), (5, 16), (24, 6), (25, 11), (18, 16), (12, 20), (6, 25)]:
        m.npc('SHOPPER', x, 1, z, 3)
    m.exit(20, 1, 27); m.spawn(20, 1, 22)
    return m


# =============================================================== 図書館
def library():
    m = Map('library', 48, 14, 36)
    base(m, 24)
    m.fill(2, 0, 2, 45, 0, 33, sp('spruce_planks'))
    m.fill(20, 0, 28, 28, 0, 33, sp('smooth_quartz'))
    building(m, 2, 2, 45, 33, 6, 24, wall=sp('white_concrete'), accent=sp('brown_concrete'), glass=GL, step=6)
    sign(m, '図書館', 24, 33, 9, sp('white_concrete'), sp('brown_concrete'))
    # 本棚の迷路 x 4..30 / z 4..22（セル13×9、壁は本棚 高さ3）
    cw, ch, X0, Z0 = 13, 9, 4, 4
    seen = {(0, 0)}; stack = [(0, 0)]; open_ = set()
    while stack:
        i, j = stack[-1]
        nb = [(i + a, j + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)) if 0 <= i + a < cw and 0 <= j + b < ch and (i + a, j + b) not in seen]
        if not nb:
            stack.pop(); continue
        n = m.rng.choice(nb); seen.add(n); open_.add(((i, j), n)); stack.append(n)
    def passable(x, z):
        gx, gz = x - X0, z - Z0
        if gx % 2 == 1 and gz % 2 == 1:
            return True
        if gx % 2 == 0 and gz % 2 == 0:
            return False
        if gx % 2 == 1:   # 縦の壁セグメント（セルの上下の間）
            a, b = (gx // 2, gz // 2 - 1), (gx // 2, gz // 2)
        else:
            a, b = (gx // 2 - 1, gz // 2), (gx // 2, gz // 2)
        return (a, b) in open_ or (b, a) in open_
    m.fill(X0, 0, Z0, X0 + 2 * cw, 0, Z0 + 2 * ch, sp('dark_oak_planks'))
    for z in range(Z0, Z0 + 2 * ch + 1):
        for x in range(X0, X0 + 2 * cw + 1):
            if not passable(x, z):
                for y in (1, 2, 3):
                    m.put(x, y, z, sp('bookshelf') if (x + z + y) % 5 else sp('chiseled_bookshelf', facing='south'))
    m.clear(X0 + 1, 1, Z0 + 2 * ch, X0 + 1, 3, Z0 + 2 * ch)             # 迷路の入口（南西）
    m.put(X0 + 2 * cw - 1, 1, Z0 + 2 * ch - 1, sp('lantern'))              # ゴール
    m.put(X0 + 2 * cw - 1, 0, Z0 + 2 * ch - 1, sp('gold_block'))
    # 静かに！メーター（壁数か所）
    for (x, z, fc) in [(8, 3, 'south'), (20, 3, 'south'), (34, 3, 'south'), (43, 3, 'south'), (3, 10, 'east'), (3, 26, 'east'), (44, 12, 'west'), (44, 26, 'west')]:
        m.put(x, 4, z, P('noise_meter', facing=fc)); m.put(x, 3, z, sp('black_concrete'))
    # 閲覧エリア（東）
    m.fill(33, 0, 4, 44, 0, 22, sp('light_gray_wool'))
    for tz in (5, 11, 17):
        for tx in (34, 40):
            table_set(m, tx, tz, 3, 2, kind='chair')
            m.put(tx + 1, 2, tz, sp('lantern'))
    # 読み聞かせコーナー・ソファ（南東）
    m.fill(33, 0, 25, 44, 0, 31, sp('green_wool'))
    for x in range(34, 38): m.put(x, 1, 30, P('sofa', facing='north'))
    for x in range(40, 44): m.put(x, 1, 30, P('sofa', facing='north'))
    m.put(36, 1, 27, sp('spruce_slab', type='top')); m.put(41, 1, 27, sp('spruce_slab', type='top'))
    # カウンター（司書）
    for x in range(12, 33):
        m.put(x, 1, 27, sp('smooth_quartz')); m.put(x, 2, 27, sp('quartz_slab', type='bottom'))
    m.clear(24, 1, 27, 25, 2, 27)
    for x in (16, 20, 28):
        m.put(x, 1, 28, P('office_chair', facing='north'))
    for x in range(3, 12):                                                   # 返却棚（低め）
        pl(m, 1, x, 31, 'product_shelf', facing='north', product='empty')
    for (x, z) in [(3, 24), (3, 4), (31, 25), (45 - 1, 31)]:
        m.put(x, 1, z, sp('potted_fern'))
    lamp(m, 1, 34); lamp(m, 46, 34)
    for (x, z) in [(16, 28), (28, 28), (22, 29)]:
        m.npc('LIBRARIAN', x, 1, z, 2)
    for (x, z) in [(35, 7), (41, 13), (36, 19), (38, 30), (22, 10), (12, 16), (26, 18), (8, 7), (20, 31)]:
        m.npc('SHOPPER', x, 1, z, 5)
    m.exit(24, 1, 35); m.spawn(24, 1, 30)
    return m


# =============================================================== 学校（体育館・教室・廊下。東の壁から既存 staffroom へつながる）
def school():
    m = Map('school', 40, 16, 28)
    ax = 19
    base(m, ax)
    # 外壁 x 2..39（東は敷地の端まで）, z 2..24
    m.fill(2, 0, 2, 39, 0, 24, sp('light_gray_terracotta'))
    building(m, 2, 2, 39, 24, 7, ax, wall=sp('white_concrete'), accent=sp('green_concrete'), step=5, auto=False, lights=False)
    m.fill(ax - 4, 1, 24, ax + 3, 1, 24, AIR)
    sign(m, '体育館', ax, 24, 10, sp('white_concrete'), sp('green_concrete'))
    # 廊下・玄関ホール z 14..23
    m.checker(0, 3, 14, 38, 23, sp('light_gray_terracotta'), sp('white_terracotta'), 2)
    for x in list(range(3, 13)) + list(range(26, 38)):
        for y in (1, 2, 3):
            m.put(x, y, 23, sp('chiseled_bookshelf', facing='north'))
    m.fill(39, 1, 14, 39, 6, 18, AIR)                                         # staffroom への廊下（開口）
    m.fill(39, 0, 14, 39, 0, 18, sp('light_gray_terracotta'))
    # 体育館 x 3..24 / z 3..12、教室 x 26..38 / z 3..12。仕切り z=13
    for x in range(3, 39):
        for y in range(1, 7):
            m.put(x, y, 13, sp('white_concrete'))
    for z in range(3, 13):
        for y in range(1, 7):
            m.put(25, y, z, sp('white_concrete'))
    m.clear(12, 1, 13, 13, 4, 13); m.clear(31, 1, 13, 32, 4, 13); m.clear(25, 1, 8, 25, 4, 9)
    # 体育館の床とコートのライン
    m.fill(3, 0, 3, 24, 0, 12, sp('birch_planks'))
    for z in range(4, 12): m.put(14, 0, z, WH)
    for x in range(4, 24): m.put(x, 0, 4, WH); m.put(x, 0, 11, WH)
    for z in range(4, 12): m.put(4, 0, z, WH); m.put(23, 0, z, WH)
    for x in (5, 6, 7): 
        for z in (6, 9): m.put(x, 0, z, sp('blue_concrete')); m.put(x + 14, 0, z, sp('blue_concrete')) if x + 14 < 24 else None
    # バスケゴール（飾り）
    for (bx, fc) in [(3, 'east'), (24, 'west')]:
        m.fill(bx, 4, 7, bx, 6, 9, WH)
        m.put(bx, 3, 8, sp('iron_bars'))
        m.put(bx + (1 if fc == 'east' else -1), 4, 8, sp('orange_concrete'))
    # 舞台（北壁）
    m.fill(8, 1, 3, 19, 1, 5, sp('spruce_planks'))
    for x in range(8, 20):
        for y in (2, 3, 4, 5):
            if x in (8, 9, 18, 19): m.put(x, y, 3, sp('red_wool'))
        m.put(x, 5, 3, sp('red_wool'))
    for x in range(12, 16): m.put(x, 1, 6, sp('spruce_stairs', facing='south', half='bottom', shape='straight'))
    # 跳び箱・マット
    for i, hgt in enumerate((1, 2, 3)):
        m.fill(5 + i * 2, 1, 11, 5 + i * 2, hgt, 11, P('vault_box'))
    for x in range(10, 14):
        for z in (9, 10):
            m.put(x, 1, z, P('gym_mat'))
    for x in range(18, 23):
        m.put(x, 1, 10, P('gym_mat'))
    # 照明
    for x in range(5, 25, 5):
        for z in (5, 10): m.put(x, 8, z, LAMP)
    for x in range(5, 39, 6):
        m.put(x, 8, 18, LAMP)
    # 教室
    m.fill(26, 0, 3, 38, 0, 12, sp('birch_planks'))
    m.fill(29, 2, 3, 35, 4, 3, sp('green_concrete')); m.fill(29, 1, 3, 35, 1, 3, sp('quartz_slab', type='top'))
    m.put(32, 1, 5, P('teacher_desk', facing='north'))
    m.put(32, 1, 4, P('chair', facing='south'))
    for cx in (28, 30, 32, 34, 36):
        for cz in (7, 10):
            m.put(cx, 1, cz, sp('birch_slab', type='top')); m.put(cx, 1, cz + 1, P('school_chair', facing='north'))
    m.put(26, 1, 3, sp('potted_fern')); m.put(38, 1, 3, sp('potted_cornflower'))
    m.npc('PE_TEACHER', 14, 1, 8, 6)
    for (x, z) in [(8, 7), (11, 9), (17, 6), (20, 9), (6, 8)]:
        m.npc('STUDENT', x, 1, z, 5)
    for (x, z) in [(28, 8), (30, 8), (34, 8), (36, 8), (30, 11), (36, 11)]:
        m.npc('STUDENT', x, 1, z, 2)
    m.npc('TEACHER', 32, 1, 5, 3)
    m.npc('STUDENT', 20, 1, 17, 8); m.npc('STUDENT', 8, 1, 18, 6)
    lamp(m, 1, 26)
    m.exit(ax, 1, 27); m.spawn(ax, 1, 20)
    return m


# =============================================================== 駅
def station():
    m = Map('station', 80, 15, 24)
    ax = 40
    base(m, ax)
    m.fill(0, 0, 0, 79, 0, 21, sp('stone_bricks'))
    # 線路 z 8..12（バラスト）: レール z=9, 11 / マーカー z=10
    m.fill(0, 0, 8, 79, 0, 12, sp('gravel'))
    for x in range(0, 80):
        m.put(x, 1, 9, sp('rail', shape='east_west')); m.put(x, 1, 11, sp('rail', shape='east_west'))
    for i in range(16):
        x = 2 + i * 5
        m.put(x, 1, 10, (sp('meiwaku:train_rail_marker', index=i), 'minecraft:light[level=0]'))
        m.train_marker(i, x, 1, 10)
    # ホーム1（南 z 13..16）とホーム2（北 z 3..7）
    for (z0, z1) in [(13, 16), (3, 7)]:
        m.fill(0, 0, z0, 79, 0, z1, sp('smooth_stone'))
    for x in range(80):
        m.put(x, 0, 13, sp('yellow_concrete') if x % 2 == 0 else sp('black_concrete')); m.put(x, 0, 7, sp('yellow_concrete') if x % 2 == 0 else sp('black_concrete'))
    # 屋根（キャノピー）
    for (z0, z1) in [(13, 16), (3, 7)]:
        for x in range(4, 76):
            for z in range(z0, z1 + 1):
                m.put(x, 7, z, sp('smooth_stone_slab', type='bottom'))
        for x in range(8, 76, 10):
            for z in (z0, z1):
                if x == 68 or (x == 38 and z == 16):          # 跨線橋の階段と改札の前は柱を立てない
                    continue
                m.fill(x, 1, z, x, 6, z, sp('light_gray_concrete'))
    for x in range(8, 76, 10):
        for z in (4, 14): m.put(x, 6, z, sp('lantern', hanging=True))
    # ベンチ（chair）・駅名標
    for x in (14, 18, 24, 56, 62, 66):
        m.put(x, 1, 15, P('chair', facing='north')); m.put(x, 1, 5, P('chair', facing='south'))
    for x in (20, 40, 60):
        m.fill(x, 1, 14, x, 3, 14, sp('iron_bars')); m.fill(x - 1, 4, 14, x + 1, 5, 14, sp('blue_concrete'))
        m.fill(x, 1, 6, x, 3, 6, sp('iron_bars')); m.fill(x - 1, 4, 6, x + 1, 5, 6, sp('blue_concrete'))
    # 跨線橋: x 11..13 / z 3..16。階段 北上り: z=16-k (k=1..4) y=k、デッキ z 12..8 y=4、下り z 7..4 y=4..1
    for bx in (10, 66):
        for k in range(1, 5):
            for x in range(bx, bx + 3):
                m.put(x, k, 16 - k + 0, sp('quartz_stairs', facing='north', half='bottom', shape='straight')) if k <= 4 else None
                if k > 1: m.fill(x, 1, 16 - k, x, k - 1, 16 - k, sp('smooth_quartz'))
        for z in range(8, 13):
            for x in range(bx, bx + 3):
                m.put(x, 4, z, sp('smooth_quartz')); m.fill(x, 1, z, x, 3, z, AIR)
        for k in range(4):
            z = 7 - k
            for x in range(bx, bx + 3):
                m.put(x, 4 - k, z, sp('quartz_stairs', facing='south', half='bottom', shape='straight'))
                if 4 - k > 1: m.fill(x, 1, z, x, 3 - k, z, sp('smooth_quartz'))
        for z in range(4, 17):
            top = 5
            for x in (bx - 1, bx + 3):
                if 8 <= z <= 12: m.put(x, 5, z, sp('iron_bars')); m.put(x, 6, z, sp('iron_bars'))
    # 駅舎（コンコース）z 17..21
    for x in range(2, 78):
        for z in range(17, 22):
            for y in range(1, 7):
                edge = x in (2, 77) or z in (17, 21)
                if edge:
                    pil = x % 6 == 2
                    m.put(x, y, z, sp('gray_concrete') if (pil or y in (1, 6)) else GL)
    m.fill(3, 6, 18, 76, 6, 20, sp('smooth_quartz'))
    m.fill(2, 7, 17, 77, 7, 21, sp('light_gray_concrete')); m.ring(2, 17, 77, 21, 8, 8, WH)
    for x in range(8, 76, 6): m.put(x, 6, 19, LAMP)
    m.fill(3, 0, 18, 76, 0, 20, sp('polished_andesite'))
    m.clear(ax - 4, 1, 21, ax + 3, 5, 21)
    m.fill(ax - 5, 1, 21, ax - 5, 8, 21, QP); m.fill(ax + 4, 1, 21, ax + 4, 8, 21, QP)
    # 改札（z=17 の壁を開けて ticket_gate を並べる。通る向き=north）
    m.clear(32, 1, 17, 47, 5, 17)
    for x in range(32, 48, 2):
        m.put(x, 1, 17, P('ticket_gate', facing='north'))
    m.fill(33, 0, 17, 46, 0, 17, sp('light_gray_concrete'))
    # 券売機（飾り）
    for x in range(8, 24, 3):
        m.fill(x, 1, 18, x + 1, 2, 18, sp('blue_concrete')); m.put(x, 2, 18, GL); m.put(x + 1, 2, 18, GL)
        m.put(x, 3, 18, sp('light_blue_concrete')); m.put(x + 1, 3, 18, sp('light_blue_concrete'))
    # 駅員室・ベンチ
    m.fill(58, 1, 18, 64, 2, 18, sp('white_concrete')); m.fill(58, 3, 18, 64, 3, 18, GL)
    for x in (68, 70, 72): m.put(x, 1, 19, P('chair', facing='north'))
    sign(m, 'メイワク駅', ax, 21, 9, sp('white_concrete'), sp('blue_concrete'))
    lamp(m, 1, 22); lamp(m, 78, 22)
    for (x, z) in [(36, 19), (46, 19), (61, 19), (40, 14), (40, 6)]:
        m.npc('STATION_STAFF', x, 1, z, 4)
    for (x, z) in [(20, 15), (30, 14), (50, 15), (70, 14), (24, 5), (45, 5), (60, 4), (36, 19), (14, 19), (55, 19)]:
        m.npc('PEDESTRIAN', x, 1, z, 8)
    m.exit(ax, 1, 23); m.spawn(ax, 1, 19)
    return m


# =============================================================== 公園
def park():
    m = Map('park', 56, 14, 56)
    ax = 28
    base(m, ax)
    m.fill(0, 0, 0, 55, 0, 53, sp('grass_block'))
    PATH = sp('stone_bricks')
    m.fill(27, 0, 20, 28, 0, 53, PATH); m.fill(4, 0, 27, 51, 0, 28, PATH)
    m.fill(24, 0, 24, 31, 0, 31, PATH)
    # 噴水（中央）
    cx, cz = 28, 28
    for dx in range(-4, 5):
        for dz in range(-4, 5):
            d = max(abs(dx), abs(dz))
            if d == 4: m.put(cx + dx - 0, 1, cz + dz, sp('quartz_block'))
            elif d <= 3: m.put(cx + dx, 1, cz + dz, sp('water', level=0))
            m.put(cx + dx, 0, cz + dz, sp('light_blue_concrete') if d <= 3 else sp('smooth_quartz'))
    m.put(cx, 1, cz, P('fountain_core'))
    for dx, dz in [(-4, -4), (4, -4), (-4, 4), (4, 4)]: m.put(cx + dx, 2, cz + dz, sp('lantern'))
    for dx in range(-5, 6):
        for dz in (-5, 5): m.put(cx + dx, 0, cz + dz, sp('smooth_quartz'))
    # ベンチ（chair は通路を向く）
    for (x, z, fc) in [(25, 36, 'east'), (30, 36, 'west'), (25, 44, 'east'), (30, 44, 'west'), (10, 26, 'south'), (16, 26, 'south'), (40, 26, 'south'), (46, 26, 'south'),
                       (10, 29, 'north'), (16, 29, 'north'), (40, 29, 'north'), (46, 29, 'north'), (24, 22, 'east'), (31, 22, 'west')]:
        m.put(x, 1, z, P('chair', facing=fc))
    # 木・花壇
    for (x, z) in [(6, 6), (14, 8), (22, 5), (34, 6), (42, 9), (50, 6), (6, 18), (48, 18), (8, 38), (46, 40), (6, 48), (50, 48), (16, 46), (38, 48), (20, 14), (36, 16)]:
        tree(m, x, z)
    for (x0, z0, x1, z1) in [(16, 20, 22, 24), (34, 20, 40, 24), (16, 32, 22, 36), (34, 32, 40, 36)]:
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                m.put(x, 1, z, sp(m.rng.choice(FLOWERS)))
        m.ring(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 1, 1, sp('stone_brick_slab', type='bottom'))
    # 遊具（北西）: ブランコ・すべり台・砂場・ジャングルジム・シーソー
    m.fill(3, 0, 3, 3, 0, 3, sp('grass_block'))
    for x0 in (8, 13):                                  # ブランコ
        m.fill(x0, 1, 12, x0, 4, 12, sp('oak_fence')); m.fill(x0 + 4, 1, 12, x0 + 4, 4, 12, sp('oak_fence'))
        m.fill(x0, 5, 12, x0 + 4, 5, 12, sp('oak_log', axis='x'))
        for sx in (x0 + 1, x0 + 3):
            m.put(sx, 4, 12, sp('chain')); m.put(sx, 3, 12, sp('chain')); m.put(sx, 2, 12, sp('spruce_slab', type='top'))
    m.fill(30, 0, 8, 38, 0, 14, sp('sand'))                                    # 砂場
    m.ring(30, 8, 38, 14, 1, 1, sp('oak_planks'))
    for k in range(5):                                                         # すべり台
        m.put(44, 1 + k, 14, sp('oak_planks')) if k < 4 else None
    m.fill(44, 1, 14, 44, 4, 14, sp('oak_fence')); m.put(44, 5, 14, sp('oak_slab', type='bottom')); m.put(45, 5, 14, sp('oak_slab', type='bottom'))
    for k in range(5):
        m.put(45 + k // 1, 5 - k, 14 + 0, sp('birch_stairs', facing='west', half='bottom', shape='straight')) if k < 5 and False else None
    for k in range(4):
        m.put(46 + k, 4 - k, 14, sp('quartz_slab', type='bottom'))
        m.fill(46 + k, 1, 14, 46 + k, 3 - k, 14, AIR)
    # ジャングルジム
    for y in range(1, 5):
        for (x, z) in [(6, 36), (6, 40), (10, 36), (10, 40)]:
            m.put(x, y, z, sp('iron_bars'))
    for x in range(6, 11):
        for z in range(36, 41):
            m.put(x, 4, z, sp('iron_bars'))
    m.fill(44, 1, 40, 52, 1, 40, AIR)
    m.put(46, 1, 42, sp('oak_planks')); m.put(46, 2, 42, sp('oak_slab', type='bottom')); m.put(45, 1, 42, sp('oak_stairs', facing='east', half='bottom', shape='straight')); m.put(47, 1, 42, sp('oak_stairs', facing='west', half='bottom', shape='straight'))  # シーソー
    # 入口ゲート
    for x in (24, 31):
        m.fill(x, 1, 52, x, 4, 52, QP)
    m.fill(24, 5, 52, 31, 5, 52, sp('green_concrete'))
    for x in range(0, 56):
        for z in (0, 53):
            if not (24 <= x <= 31 and z == 53):
                m.put(x, 1, z, sp('oak_leaves', persistent=True, distance=7)) if x % 1 == 0 else None
    for z in range(0, 54):
        for x in (0, 55):
            m.put(x, 1, z, sp('oak_leaves', persistent=True, distance=7))
    m.fill(24, 1, 53, 31, 1, 53, AIR); m.fill(24, 2, 53, 31, 2, 53, AIR)
    sign(m, '公園', 28, 53, 7, sp('white_concrete'), sp('green_concrete'))
    for (x, z) in [(26, 46), (30, 40), (22, 28), (34, 28), (28, 22), (12, 28), (44, 28), (30, 10), (10, 14), (46, 44), (8, 42), (28, 50)]:
        m.npc('PARK_VISITOR', x, 1, z, 8)
    m.exit(ax, 1, 55); m.spawn(ax, 1, 48)
    return m


# =============================================================== ゲームセンター
def arcade():
    m = Map('arcade', 36, 13, 28)
    ax = 18
    base(m, ax)
    m.checker(0, 2, 2, 33, 25, sp('black_concrete'), sp('purple_concrete'), 2)
    building(m, 2, 2, 33, 25, 6, ax, wall=sp('black_concrete'), accent=sp('magenta_concrete'), glass=sp('magenta_stained_glass'), ceil=sp('black_concrete'), lights=False, step=5)
    sign(m, 'ゲーセン', ax, 25, 9, sp('yellow_concrete'), sp('black_concrete'))
    neon = [sp('pearlescent_froglight', axis='y'), sp('verdant_froglight', axis='y'), sp('ochre_froglight', axis='y'), sp('sea_lantern')]
    for i, x in enumerate(range(4, 32, 3)):
        for z in range(4, 25, 4):
            m.put(x, 7, z, neon[(i + z // 4) % 4])
    for z in range(3, 25, 2):                                               # 壁のネオンライン
        m.put(3, 5, z, neon[(z // 2) % 4]); m.put(32, 5, z, neon[(z // 2 + 1) % 4])
    # UFOキャッチャー: 2列背中合わせ
    for z0 in (6, 12):
        for x in range(4, 31):
            if x in (16, 17, 18, 19): continue
            m.put(x, 1, z0, P('ufo_catcher', facing='north')); m.put(x, 1, z0 + 1, P('ufo_catcher', facing='south'))
    # パンチングマシン（東壁）
    for z in (4, 8, 12, 16):
        m.put(32, 1, z, P('punching_machine', facing='west'))
    # メダルゲーム（南西）と丸椅子
    for x in range(4, 14, 2):
        m.put(x, 1, 18, P('medal_pusher', facing='south'))
        m.put(x, 1, 19, P('chair', facing='north'))
    for x in range(20, 30, 2):
        m.put(x, 1, 18, P('medal_pusher', facing='south'))
        m.put(x, 1, 19, P('chair', facing='north'))
    # 景品カウンター
    for x in range(4, 14):
        m.put(x, 1, 22, sp('smooth_quartz')); m.put(x, 2, 22, sp('quartz_slab', type='bottom'))
    for x in range(4, 14):
        pl(m, 1, x, 24, 'product_shelf', facing='north', product='toy'); pl(m, 2, x, 24, 'product_shelf', facing='north', product='toy'); pl(m, 3, x, 24, 'product_shelf', facing='north', product='toy')
    m.put(8, 1, 22, P('cash_register', facing='north'))
    lamp(m, 1, 26); lamp(m, 34, 26)
    for (x, z) in [(8, 23), (11, 23), (24, 14), (30, 10)]:
        m.npc('ARCADE_STAFF', x, 1, z, 3)
    for (x, z) in [(16, 4), (18, 10), (17, 16), (10, 16), (26, 16), (6, 16), (30, 20), (22, 4), (12, 10)]:
        m.npc('SHOPPER', x, 1, z, 5)
    m.exit(ax, 1, 27); m.spawn(ax, 1, 21)
    return m


# =============================================================== 映画館
def cinema():
    m = Map('cinema', 40, 15, 32)
    ax = 20
    base(m, ax)
    m.fill(2, 0, 2, 37, 0, 29, sp('red_wool'))
    building(m, 2, 2, 37, 29, 9, ax, wall=sp('black_concrete'), accent=sp('red_concrete'), glass=sp('gray_stained_glass'), ceil=sp('black_concrete'), lights=False, step=6)
    # 前面のガラス: ロビー側だけ明るく
    m.fill(3, 2, 29, 37 - 1, 4, 29, GL)
    m.clear(ax - 4, 1, 29, ax + 3, 8, 29)
    for x in range(ax - 4, ax + 4):
        pl(m, 1, x, 29, 'auto_door', facing='south')
    sign(m, 'シネマ', ax, 29, 12, sp('yellow_concrete'), sp('red_concrete'))
    # ロビー z 20..28
    m.checker(0, 3, 20, 36, 28, sp('red_wool'), sp('black_wool'), 2)
    for x in range(3, 38):
        for y in range(1, 9):
            m.put(x, y, 19, sp('black_concrete'))
    m.clear(19, 1, 19, 22, 5, 19)
    for x in range(8, 36, 6):
        m.put(x, 9, 24, sp('pearlescent_froglight', axis='y')); m.put(x, 9, 21, sp('ochre_froglight', axis='y'))
    # 売店: カウンター z=24 x 5..17（店員は北 z=23、客は南）
    for x in range(5, 18):
        m.put(x, 1, 24, sp('smooth_quartz')); m.put(x, 2, 24, sp('quartz_slab', type='bottom'))
    for x in (6, 8, 10):
        m.put(x, 1, 24, P('hot_snack_case', facing='north'))
    for x in (13, 15):
        m.put(x, 1, 24, P('cash_register', facing='north'))
    for x in range(5, 18):
        for y in (1, 2, 3):
            pl(m, y, x, 21, 'product_shelf', facing='south', product=m.rng.choice(['snack', 'cola', 'drink', 'snack']))
    m.fill(5, 5, 22, 17, 5, 22, sp('red_concrete'))
    # チケットカウンター（東）
    for x in range(27, 35):
        m.put(x, 1, 24, sp('smooth_quartz')); m.put(x, 2, 24, sp('quartz_slab', type='bottom'))
    m.put(29, 1, 24, P('cash_register', facing='north')); m.put(32, 1, 24, P('cash_register', facing='north'))
    # ポスター・待合
    for i, c in enumerate(['yellow', 'light_blue', 'lime', 'orange', 'pink', 'purple']):
        x = 4 + i * 6
    for i, c in enumerate(['yellow', 'light_blue', 'lime', 'orange', 'pink', 'purple']):
        x = 3 if i < 3 else 36
        z = 22 + (i % 3) * 2
        m.fill(x, 3, z, x, 6, z + 1, sp(c + '_concrete'))
    for x in range(5, 10): m.put(x, 1, 27, P('sofa', facing='north'))
    for x in range(30, 35): m.put(x, 1, 27, P('sofa', facing='north'))
    for (x, z) in [(4, 20), (36, 20), (4, 28), (36, 28)]:
        m.put(x, 1, z, sp('potted_fern'))
    # シアター z 3..18: スクリーン z=3。座席は北向きで、後ろほど高い（1列ごとに1段）。
    # 出入口は前方の両脇の廊下（x3-4 と x35-36、床の高さ0）から入り、中央の階段通路（x20-21）で後ろへ上がる。
    m.fill(3, 0, 3, 36, 0, 18, sp('black_wool'))
    m.fill(8, 3, 3, 31, 8, 3, sp('black_concrete'))
    for x in range(7, 33):
        for y in range(2, 10):
            if x in (7, 32) or y in (2, 9):
                m.put(x, y, 4, P('movie_screen', facing='south'))
    for y in range(3, 9):
        m.put(6, y, 4, sp('red_wool')); m.put(33, y, 4, sp('red_wool'))
    XS = list(range(5, 20)) + list(range(22, 35))
    for r in range(6):
        z = 7 + 2 * r
        for zz in (z, z + 1):
            for x in range(5, 35):
                if x in (20, 21):
                    continue
                m.fill(x, 0, zz, x, r, zz, sp('red_wool') if x % 2 else sp('black_wool'))
        for x in XS:
            m.put(x, r + 1, z, P('movie_seat', facing='north'))
        for x in (20, 21):                                                # 階段通路: 1列目のマスが階段、2マス目が踊り場
            if r > 0:
                m.fill(x, 0, z, x, r - 1, z, sp('gray_concrete'))
            m.put(x, r, z, sp('quartz_stairs', facing='south', half='bottom', shape='straight'))
            m.fill(x, 0, z + 1, x, r, z + 1, sp('gray_concrete'))
        for x in (19, 22):                                                # 通路灯（段の側面）
            pass
    for r in range(6):                                                    # 通路灯: 各列の通路ぎわの床に埋め込み
        z = 7 + 2 * r
        m.put(19, r, z + 1, sp('sea_lantern')); m.put(22, r, z + 1, sp('sea_lantern'))
    for x in range(5, 36, 6): m.put(x, 10, 10, sp('shroomlight')); m.put(x, 10, 15, sp('shroomlight'))
    # 後方の壁の出入口（前方の脇廊下へ）を作り直す: 後壁 z=19 は x3-4 と x35-36 だけ開ける
    for x in range(3, 38):
        for y in range(1, 9):
            m.put(x, y, 19, sp('black_concrete'))
    m.clear(3, 1, 19, 4, 4, 19); m.clear(35, 1, 19, 36, 4, 19)
    m.fill(3, 4, 19, 4, 4, 19, sp('green_concrete', ) if False else AIR)
    for x in (3, 4, 35, 36):                                              # 廊下の床（高さ0）
        m.fill(x, 0, 3, x, 0, 19, sp('red_wool'))
        m.fill(x, 1, 5, x, 5, 18, AIR)
    m.put(3, 5, 19, sp('verdant_froglight', axis='y')); m.put(36, 5, 19, sp('verdant_froglight', axis='y'))   # 非常口灯
    for (x, z) in [(10, 5), (30, 5)]:
        m.put(x, 1, z, sp('sea_lantern'))
    for (x, z) in [(8, 22), (12, 22), (14, 22), (30, 22)]:
        m.npc('THEATER_STAFF', x, 1, z, 2)
    m.npc('THEATER_STAFF', 20, 1, 8, 3)
    for (x, z, r) in [(8, 7, 0), (10, 9, 1), (12, 11, 2), (26, 11, 2), (30, 13, 3), (24, 9, 1), (9, 15, 4), (28, 17, 5)]:
        m.npc('SHOPPER', x, r + 1, z, 1)
    for (x, z) in [(10, 26), (16, 26), (22, 26), (31, 26), (7, 26)]:
        m.npc('SHOPPER', x, 1, z, 3)
    m.exit(ax, 1, 31); m.spawn(ax, 1, 26)
    return m


BUILDERS = [('convenience', convenience), ('family_restaurant', family_restaurant), ('library', library), ('school', school),
            ('station', station), ('park', park), ('arcade', arcade), ('cinema', cinema)]
