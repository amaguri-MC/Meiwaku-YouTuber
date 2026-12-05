from lib import *

W, H, D = 72, 16, 56
DOOR0, DOOR1 = 30, 41           # 入口（南壁 z=53）
CEIL = 9


def arrow(m, x, z, d, b):
    """幅3の通路に床の矢印（シェブロン）。d は進行方向。"""
    dx, dz = VEC[d]
    px, pz = -dz, dx   # 横方向
    # 先端 (2,0)、羽 (1,±1)、軸 (0,0)(-1,0)
    cells = [(2, 0), (1, 1), (1, -1), (0, 0), (-1, 0)]
    for a, c in cells:
        m.put(x + dx * a + px * c, 0, z + dz * a + pz * c, b)


def path_h(m, z, x0, x1, d, base, mark):
    m.fill(min(x0, x1), 0, z - 1, max(x0, x1), 0, z + 1, base)
    step = 1 if x1 > x0 else -1
    for x in range(x0 + 3 * step, x1, 7 * step):
        arrow(m, x, z, d, mark)


def path_v(m, x, z0, z1, d, base, mark):
    m.fill(x - 1, 0, min(z0, z1), x + 1, 0, max(z0, z1), base)
    step = 1 if z1 > z0 else -1
    for z in range(z0 + 3 * step, z1, 7 * step):
        arrow(m, x, z, d, mark)


def build():
    m = Map('furniture', W, H, D)
    m.anchor = (35, 1, 55)
    R = m.rng
    blue = sp('blue_concrete'); yel = sp('yellow_concrete'); white = sp('white_concrete')
    qp = sp('quartz_pillar', axis='y')
    # ---------- 地面・外壁 ----------
    m.fill(0, 0, 0, W - 1, 0, D - 1, sp('grass_block'))
    m.fill(0, 0, 54, W - 1, 0, 55, sp('stone_bricks'))
    m.fill(DOOR0 - 2, 0, 54, DOOR1 + 2, 0, 55, sp('smooth_quartz'))
    m.fill(2, 0, 2, 69, 0, 53, sp('light_gray_concrete'))
    for y in range(1, 10):
        for x in range(2, 70):
            for z in (2, 53):
                c = yel if y == 6 else (blue if y != 9 else white)
                if y in (7, 8) and (x - 2) % 8 in (3, 4, 5) and z == 53 and not (DOOR0 - 1 <= x <= DOOR1 + 1):
                    c = sp('light_blue_stained_glass')
                m.put(x, y, z, c)
        for z in range(2, 54):
            for x in (2, 69):
                c = yel if y == 6 else (blue if y != 9 else white)
                if y in (7, 8) and (z - 2) % 8 in (3, 4, 5):
                    c = sp('light_blue_stained_glass')
                m.put(x, y, z, c)
    m.clear(DOOR0, 1, 53, DOOR1, 5, 53)
    m.fill(DOOR0 - 1, 1, 53, DOOR0 - 1, 9, 53, qp); m.fill(DOOR1 + 1, 1, 53, DOOR1 + 1, 9, 53, qp)
    m.fill(DOOR0, 6, 53, DOOR1, 6, 53, yel)
    m.fill(DOOR0, 7, 53, DOOR1, 8, 53, sp('light_blue_stained_glass'))
    m.fill(2, CEIL, 2, 69, CEIL, 53, sp('smooth_stone'))
    m.ring(2, 2, 69, 53, 10, 10, white)
    # 出口（東壁）
    m.clear(69, 1, 4, 69, 4, 7)
    m.fill(69, 5, 4, 69, 5, 7, sp('green_concrete'))
    m.fill(70, 0, 3, 71, 0, 8, sp('stone_bricks'))
    # 看板 FURNITURE（屋上の文字壁）
    tw = Map.text_width('FURNITURE')
    sx = 36 - tw // 2
    m.fill(sx - 2, 11, 54, sx + tw + 1, 15, 54, blue)
    m.fill(sx - 2, 11, 54, sx + tw + 1, 11, 54, yel); m.fill(sx - 2, 15, 54, sx + tw + 1, 15, 54, yel)
    for x in (sx - 2, sx + tw + 1):
        m.fill(x, 11, 53, x, 15, 54, yel)
    m.fill(sx - 2, 11, 53, sx + tw + 1, 15, 53, blue)
    m.text('FURNITURE', sx, 11, 55, yel)
    # 照明
    for z in range(4, 52, 8):
        for x in range(4, 69, 8):
            m.put(x, CEIL, z, sp('sea_lantern'))
    for x in range(DOOR0 - 2, DOOR1 + 3, 3):
        m.put(x, 5, 54, sp('lantern', hanging=True)); m.put(x, 6, 54, sp('smooth_quartz_slab', type='top'))
    m.fill(DOOR0 - 2, 6, 54, DOOR1 + 2, 6, 55, sp('smooth_quartz_slab', type='top'))
    for (x, z) in [(1, 54), (70, 54)]:
        m.fill(x, 1, z, x, 4, z, sp('oak_fence')); m.put(x, 5, z, sp('lantern'))
    # ---------- 順路（矢印の床） ----------
    base = sp('gray_concrete'); mark = sp('yellow_concrete')
    path_v(m, 35, 52, 46, 'north', base, mark)                # 入口から
    path_h(m, 46, 35, 65, 'east', base, mark)                 # 南の通路を東へ
    path_v(m, 65, 46, 27, 'north', base, mark)                # 東の縦
    path_h(m, 27, 65, 5, 'west', base, mark)                  # 北の通路を西へ
    path_v(m, 5, 27, 5, 'north', base, mark)                  # 西の縦
    path_h(m, 5, 5, 54, 'east', base, mark)                   # 倉庫の通路を東へ
    m.fill(5, 0, 26, 5, 0, 28, base)
    for (x, z) in [(35, 46), (65, 46), (65, 27), (5, 27), (5, 5)]:
        m.fill(x - 1, 0, z - 1, x + 1, 0, z + 1, base)
    # ---------- 入口ホール（z 48..52）----------
    m.fill(3, 0, 47, 68, 0, 52, sp('smooth_quartz'))
    path_v(m, 35, 52, 46, 'north', base, mark)
    for (x, z) in [(6, 50), (65, 50)]:
        m.fill(x, 1, z, x + 1, 1, z + 1, sp('stone_bricks'))
        m.put(x, 2, z, sp('oak_leaves', persistent=True, distance=7)); m.put(x + 1, 2, z + 1, sp('flowering_azalea_leaves', persistent=True, distance=7))
    for x in (10, 12, 14, 16):
        m.cart(x, 1, 50)
    m.fill(8, 1, 48, 18, 1, 52, AIR)
    for x in range(8, 19):
        for z in (48, 52):
            m.put(x, 1, z, sp('iron_bars'))
    for z in range(48, 53):
        m.put(8, 1, z, sp('iron_bars'))
    m.clear(18, 1, 49, 18, 1, 51)
    m.fill(24, 1, 49, 30, 1, 49, sp('smooth_quartz')); m.fill(24, 2, 49, 30, 2, 49, sp('quartz_slab', type='bottom'))
    m.put(26, 1, 50, P('chair', facing='north')); m.put(28, 1, 50, P('chair', facing='north'))
    # ---------- 南の通路と壁（z 44..47）の下部装飾 ----------
    # ---------- 展示室 行1（z 29..44）：寝室 / リビング / 子ども部屋 ----------
    def room_shell(x0, x1, z0, z1, front='south', door_w=(0, 0)):
        for x in range(x0, x1 + 1):
            for y in range(1, 9):
                m.put(x, y, z0, white)
        for z in range(z0, z1 + 1):
            for y in range(1, 9):
                m.put(x0, y, z, white); m.put(x1, y, z, white)
        # 前面（開口・柱）
        zf = z1 if front == 'south' else z0
        for x in range(x0, x1 + 1):
            for y in range(1, 9):
                m.put(x, y, zf, AIR)
        for x in (x0, x1, (x0 + x1) // 2):
            m.fill(x, 1, zf, x, 8, zf, qp)
        m.fill(x0, 7, zf, x1, 8, zf, yel)
        m.fill(x0, 8, zf, x1, 8, zf, blue)
    # 寝室
    room_shell(3, 22, 29, 44)
    m.fill(4, 0, 30, 21, 0, 43, sp('birch_planks'))
    m.fill(8, 0, 32, 17, 0, 39, sp('light_blue_wool'))
    def bed(x, z, face, color):
        # head は face の向きの先、foot が手前
        dx, dz = VEC[face]
        m.put(x, 1, z, sp(color + '_bed', facing=face, part='foot', occupied=False))
        m.put(x + dx, 1, z + dz, sp(color + '_bed', facing=face, part='head', occupied=False))
    bed(11, 34, 'north', 'red'); bed(12, 34, 'north', 'red')
    m.fill(10, 1, 33, 10, 1, 33, sp('spruce_slab', type='bottom')); m.fill(14, 1, 33, 14, 1, 33, sp('spruce_slab', type='bottom'))
    m.put(10, 2, 33, sp('lantern')); m.put(14, 2, 33, sp('lantern'))
    bed(18, 41, 'north', 'yellow')
    for z in range(31, 36):                                  # クローゼット
        for y in (1, 2, 3):
            m.put(4, y, z, sp('dark_oak_planks') if (z + y) % 2 else sp('spruce_planks'))
    m.put(5, 1, 41, P('chair', facing='west')); m.fill(4, 1, 40, 4, 1, 42, sp('birch_slab', type='top'))
    m.put(8, 1, 43, sp('potted_fern')); m.put(21, 1, 31, sp('potted_azalea_bush'))
    # リビング
    room_shell(24, 43, 29, 44)
    m.fill(25, 0, 30, 42, 0, 43, sp('oak_planks'))
    m.fill(28, 0, 34, 39, 0, 41, sp('red_wool'))
    m.fill(31, 1, 38, 36, 1, 38, sp('spruce_slab', type='top'))            # ローテーブル(手前)
    m.fill(31, 1, 36, 36, 1, 36, sp('black_concrete'))                       # テレビ台
    m.fill(31, 2, 36, 36, 4, 36, sp('black_concrete')); m.fill(32, 3, 36, 35, 3, 36, sp('light_blue_stained_glass'))
    m.fill(31, 1, 40, 36, 1, 40, AIR)
    for x in range(31, 37):
        m.put(x, 1, 41, P('sofa', facing='north'))
    for z in range(38, 42):
        m.put(30, 1, z, P('sofa', facing='east')) if z >= 40 else None
    m.put(38, 1, 40, P('sofa', facing='west')); m.put(38, 1, 41, P('sofa', facing='west'))
    for z in range(30, 34):
        for y in (1, 2, 3, 4):
            m.put(25, y, z, sp('bookshelf'))
    m.put(41, 1, 31, sp('potted_bamboo')); m.put(26, 1, 43, sp('potted_fern'))
    m.put(34, 6, 38, sp('chain')); m.put(34, 5, 38, sp('lantern', hanging=True))
    # 子ども部屋
    room_shell(45, 62, 29, 44)
    m.checker(0, 46, 30, 61, 43, sp('yellow_concrete'), sp('lime_concrete'), 2)
    m.fill(52, 0, 35, 58, 0, 41, sp('light_blue_concrete'))
    for (x, z) in [(47, 31), (47, 35)]:           # 二段ベッド
        m.put(x, 1, z, sp('oak_fence')); m.put(x, 2, z, sp('oak_fence')); m.put(x, 3, z, sp('oak_fence'))
        m.put(x, 1, z + 1, sp('red_bed', facing='south', part='foot', occupied=False))
    bed(47, 31, 'south', 'blue'); bed(48, 31, 'south', 'pink')
    m.fill(47, 3, 31, 48, 3, 33, sp('oak_slab', type='bottom'))
    m.put(49, 1, 31, sp('oak_fence')); m.put(49, 2, 31, sp('oak_fence')); m.put(49, 3, 31, sp('oak_fence')); m.put(49, 1, 33, sp('oak_fence')); m.put(49, 2, 33, sp('oak_fence')); m.put(49, 3, 33, sp('oak_fence'))
    for z in range(30, 36):                                   # おもちゃ棚
        for y in (1, 2):
            m.put(61, y, z, P('product_shelf', facing='west', product=R.choice(['toy', 'toy', 'empty'])))
    m.fill(54, 1, 38, 58, 1, 38, sp('red_wool')); m.fill(55, 2, 38, 57, 2, 38, sp('red_wool')); m.put(56, 3, 38, sp('yellow_wool'))   # テント
    for (x, c) in [(52, 'pink'), (53, 'yellow'), (59, 'lime')]:
        m.put(x, 1, 33, sp(c + '_wool'))
    m.put(46, 1, 43, sp('potted_cornflower'))
    # ---------- 展示室 行2（z 10..25）：キッチン / ソファ売り場 ----------
    # キッチン
    room_shell(8, 28, 10, 25, front='south')
    m.fill(9, 0, 11, 27, 0, 24, sp('white_terracotta'))
    m.checker(0, 9, 11, 27, 24, sp('white_terracotta'), sp('light_gray_terracotta'), 2)
    for x in range(9, 28):                                     # 北壁のカウンターとシンク
        m.put(x, 1, 11, sp('smooth_quartz')); m.put(x, 2, 11, sp('quartz_slab', type='bottom'))
        if x % 3 != 0: m.put(x, 4, 11, sp('spruce_planks'))
    m.put(14, 2, 11, sp('cauldron')); m.put(18, 1, 11, sp('smoker', facing='south', lit=False)) 
    m.put(22, 1, 11, sp('blast_furnace', facing='south', lit=False))
    m.fill(9, 1, 12, 9, 3, 13, sp('iron_block'))                  # 冷蔵庫
    m.fill(15, 1, 17, 21, 1, 18, sp('smooth_quartz')); m.fill(15, 2, 17, 21, 2, 18, sp('quartz_slab', type='bottom'))   # アイランド
    for x in (16, 18, 20):
        m.put(x, 1, 19, P('chair', facing='north'))
    m.put(18, 6, 17, sp('chain')); m.put(18, 5, 17, sp('lantern', hanging=True))
    m.fill(23, 1, 18, 25, 1, 19, sp('spruce_slab', type='top'))            # ダイニング
    m.put(22, 1, 18, P('chair', facing='east')); m.put(26, 1, 18, P('chair', facing='west'))
    m.put(24, 1, 20, P('chair', facing='north')); m.put(24, 1, 17, P('chair', facing='south'))
    m.put(10, 1, 24, sp('potted_fern'))
    # ソファ売り場（壁なしの広い展示）
    m.fill(30, 0, 10, 68, 0, 25, sp('light_gray_concrete'))
    m.checker(0, 30, 10, 68, 25, sp('light_gray_concrete'), sp('white_concrete'), 4)
    for x in range(30, 69):
        for y in range(1, 5):
            m.put(x, y, 10, AIR)
    groups = [(31, 13, 'red', 'south'), (40, 13, 'blue', 'south'), (49, 13, 'green', 'south'), (58, 13, 'yellow', 'south'),
              (33, 21, 'gray', 'north'), (43, 21, 'pink', 'north'), (53, 21, 'orange', 'north'), (62, 21, 'cyan', 'north')]
    for (gx, gz, col, fc) in groups:
        m.fill(gx, 0, gz - 1, gx + 6, 0, gz + 4, sp(col + '_wool'))
        # L字ソファ: 背面側にソファ3 + 側面2
        back = gz if fc == 'south' else gz + 3
        for x in range(gx + 1, gx + 6):
            m.put(x, 1, back, P('sofa', facing=fc))
        m.put(gx + 1, 1, back + (1 if fc == 'south' else -1), P('sofa', facing='east'))
        m.put(gx + 5, 1, back + (1 if fc == 'south' else -1), P('sofa', facing='west'))
        m.put(gx + 3, 1, back + (2 if fc == 'south' else -2), sp('spruce_slab', type='top'))
        m.put(gx, 1, back, sp('potted_fern') if col in ('red', 'green') else sp('potted_cornflower'))
    for x in range(31, 68, 6):
        m.put(x, 5, 12, sp('chain')); m.put(x, 4, 12, sp('lantern', hanging=True))
    # ---------- 倉庫（z 3..9）：高い棚 ----------
    m.fill(3, 0, 3, 68, 0, 9, sp('gray_concrete'))
    path_h(m, 5, 5, 54, 'east', base, mark)
    for x in range(8, 56):
        for y in range(1, 8):
            m.put(x, y, 3, P('product_shelf', facing='south', product=R.choice(['empty', 'empty', 'appliance', 'toy', 'snack'])))
    for z, fc in [(7, 'north'), (8, 'south')]:
        for x in range(8, 56):
            if x in (31, 32): continue
            for y in range(1, 8):
                m.put(x, y, z, P('product_shelf', facing=fc, product=R.choice(['empty', 'appliance', 'toy', 'snack', 'empty'])))
    for x in range(10, 55, 8):                      # 棚の上の箱
        for z in (3, 7):
            m.put(x, 8, z, sp('barrel', facing='up', open=False))
    # 会計（レジ3台）と出口への誘導
    m.fill(57, 0, 3, 68, 0, 9, sp('white_concrete'))
    for rx in (59, 62, 65):
        m.put(rx, 1, 7, P('cash_register', facing='south'))
        m.put(rx - 1, 1, 7, sp('smooth_quartz')); m.put(rx + 1, 1, 7, sp('smooth_quartz'))
        m.fill(rx - 1, 1, 6, rx + 1, 1, 6, sp('polished_blackstone_slab', type='bottom'))
        m.npc('FURNITURE_STAFF', rx, 1, 8, 1)
    # 倉庫の看板
    m.fill(10, 9, 3, 53, 9, 3, yel)
    # 照明を追加（部屋内）
    for (x, z) in [(12, 36), (34, 36), (53, 36), (18, 17), (49, 18)]:
        m.put(x, CEIL - 1, z, sp('sea_lantern'))
    # ---------- NPC ----------
    for (x, z, r) in [(12, 38, 5), (34, 40, 5), (54, 40, 5), (16, 15, 5), (48, 16, 8), (60, 22, 6), (30, 6, 8), (45, 6, 8), (35, 49, 4)]:
        m.npc('FURNITURE_STAFF', x, 1, z, r)
    m.npc('SECURITY', 33, 1, 51, 4)
    shop = [(35, 48), (35, 44), (50, 46), (62, 46), (65, 38), (65, 30), (58, 27), (40, 27), (20, 27), (8, 20), (5, 12), (14, 38),
            (30, 42), (52, 41), (22, 18), (44, 17), (56, 22), (38, 23), (20, 5), (40, 5)]
    for (x, z) in shop:
        m.npc('SHOPPER', x, 1, z, 7)
    m.exit(35, 1, 55)
    m.spawn(35, 1, 51)
    return m
