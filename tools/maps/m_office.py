from lib import *

W, H, D = 56, 13, 40
DOOR0, DOOR1 = 22, 33


def build():
    m = Map('office', W, H, D)
    m.anchor = (28, 1, 39)
    R = m.rng
    gray = sp('gray_concrete'); lg = sp('light_gray_concrete'); glass = sp('light_blue_stained_glass'); white = sp('white_concrete')
    glass_ps = lambda **k: sp('glass_pane', **k)
    # ---------- 地面・外壁 ----------
    m.fill(0, 0, 0, W - 1, 0, D - 1, sp('grass_block'))
    m.fill(0, 0, 38, W - 1, 0, 39, sp('stone_bricks'))
    m.fill(DOOR0 - 2, 0, 38, DOOR1 + 2, 0, 39, sp('smooth_quartz'))
    m.fill(2, 0, 2, 53, 0, 37, sp('light_gray_wool'))
    for (a, b, c) in [(2, 53, 2), (2, 53, 37)]:
        for x in range(a, b + 1):
            for y in range(1, 7):
                pil = (x - 2) % 6 == 0
                m.put(x, y, c, gray if (pil or y in (1, 6)) else glass)
    for z in range(2, 38):
        for y in range(1, 7):
            pil = (z - 2) % 6 == 0
            for x in (2, 53):
                m.put(x, y, z, gray if (pil or y in (1, 6)) else glass)
    m.clear(DOOR0, 1, 37, DOOR1, 5, 37)
    m.fill(DOOR0 - 1, 1, 37, DOOR0 - 1, 7, 37, sp('quartz_pillar', axis='y')); m.fill(DOOR1 + 1, 1, 37, DOOR1 + 1, 7, 37, sp('quartz_pillar', axis='y'))
    m.fill(DOOR0, 6, 37, DOOR1, 6, 37, gray)
    m.fill(2, 7, 2, 53, 7, 37, sp('stone_bricks'))
    m.ring(2, 2, 53, 37, 8, 8, white)
    # 玄関ひさし
    m.fill(DOOR0 - 1, 6, 38, DOOR1 + 1, 6, 39, sp('smooth_quartz_slab', type='top'))
    for x in (DOOR0 - 1, DOOR1 + 1):
        m.fill(x, 1, 39, x, 5, 39, sp('quartz_pillar', axis='y'))
    for x in range(DOOR0 + 1, DOOR1, 3):
        m.put(x, 5, 38, sp('lantern', hanging=True))
    # 屋上看板（オフィス）
    tw, th = Map.jsize('メイワク商事', 9); sx = 28 - tw // 2
    m.fill(sx - 2, 8, 37, sx + tw + 1, 8 + th + 1, 37, sp('blue_concrete'))
    m.fill(sx - 2, 8, 37, sx + tw + 1, 8, 37, sp('light_gray_concrete'))
    m.jtext('メイワク商事', sx, 9, 38, white, px=9)
    # 屋上設備
    for (x, z) in [(8, 8), (14, 8), (40, 20), (46, 20)]:
        m.fill(x, 8, z, x + 2, 9, z + 2, sp('iron_block'))
    # 天井と照明
    m.fill(3, 6, 3, 52, 6, 36, sp('smooth_quartz'))
    for z in range(3, 37):
        for x in range(3, 53):
            if x % 6 == 3 and z % 6 == 3:
                m.put(x, 6, z, sp('sea_lantern'))
    for (x, z) in [(1, 38), (54, 38)]:
        m.fill(x, 1, z, x, 4, z, sp('oak_fence')); m.put(x, 5, z, sp('lantern'))
    # ---------- ロビー（z 29..36）----------
    m.checker(0, 3, 29, 52, 36, sp('polished_andesite'), sp('smooth_quartz'), 2)
    m.fill(DOOR0 - 1, 0, 29, DOOR1 + 1, 0, 36, sp('gray_wool'))
    # 間仕切り（z=28）
    for x in range(3, 53):
        for y in range(1, 6):
            if 19 <= x <= 36:
                m.put(x, y, 28, gray)
            elif x in (14, 18, 37, 41, 3, 52) or y == 1 or y == 5:
                m.put(x, y, 28, gray)
            else:
                m.put(x, y, 28, glass)
    for gx in ((15, 17), (38, 40)):                  # セキュリティゲート
        m.clear(gx[0], 1, 28, gx[1], 5, 28)
        m.put(gx[0] - 1, 2, 29, sp('iron_bars')); m.put(gx[1] + 1, 2, 29, sp('iron_bars'))
        m.fill(gx[0], 1, 29, gx[0], 2, 30, sp('smooth_quartz')); m.fill(gx[1], 1, 29, gx[1], 2, 30, sp('smooth_quartz'))
        m.put(gx[0], 3, 30, sp('lime_concrete')); m.put(gx[1], 3, 30, sp('red_concrete'))
    m.text('INC', 19, 1, 29, white, view='S')           # ロゴ
    # 受付カウンター
    m.fill(24, 1, 32, 31, 1, 32, sp('smooth_quartz')); m.fill(24, 2, 32, 31, 2, 32, sp('quartz_slab', type='bottom'))
    m.put(26, 1, 31, P('office_chair', facing='south')); m.put(29, 1, 31, P('office_chair', facing='south'))
    # エレベーター（東壁）
    for z in (30, 34):
        m.fill(51, 1, z, 52, 4, z + 1, sp('iron_block'))
        m.fill(51, 1, z, 51, 3, z + 1, sp('light_gray_stained_glass'))
        m.put(50, 2, z, sp('sea_lantern'))
    # 待合ソファ
    for x in range(5, 9):
        m.put(x, 1, 34, P('sofa', facing='north'))
    m.put(6, 1, 32, sp('spruce_slab', type='top')); m.put(7, 1, 32, sp('spruce_slab', type='top'))
    for x in range(43, 47):
        m.put(x, 1, 34, P('sofa', facing='north'))
    m.put(44, 1, 32, sp('spruce_slab', type='top')); m.put(45, 1, 32, sp('spruce_slab', type='top'))
    for (x, z) in [(4, 30), (49, 30), (4, 36), (49, 36), (21, 36), (35, 36)]:
        m.put(x, 1, z, sp('potted_fern') if (x + z) % 2 else sp('potted_bamboo'))
    for z in range(30, 36):                               # 郵便受け
        m.put(3, 1, z, sp('chiseled_bookshelf', facing='east')); m.put(3, 2, z, sp('chiseled_bookshelf', facing='east'))
    # ---------- オフィスフロア（z 3..27）----------
    m.checker(0, 3, 3, 52, 27, sp('light_gray_wool'), sp('gray_wool'), 3)
    cols = [5, 14, 23, 32]
    workers = []
    for (cz, ) in [(8,), (16,)]:
        for cx in cols:
            for dx in range(3):
                x = cx + dx
                m.put(x, 1, cz, P('office_chair', facing='south'))
                m.put(x, 1, cz + 1, P('office_desk', facing='north'))
                m.put(x, 1, cz + 2, P('office_desk', facing='south'))
                m.put(x, 1, cz + 3, P('office_chair', facing='north'))
                workers.append((x, cz)); workers.append((x, cz + 3))
            m.put(cx + 3, 1, cz + 1, sp('potted_fern') if cz == 8 else sp('potted_cornflower'))
    for cx in cols:
        for cz in (8, 16):
            m.fill(cx - 1, 0, cz, cx + 3, 0, cz + 3, sp('blue_wool'))
            for dx in range(3):
                x = cx + dx
                m.put(x, 1, cz, P('office_chair', facing='south')); m.put(x, 1, cz + 3, P('office_chair', facing='north'))
                m.put(x, 1, cz + 1, P('office_desk', facing='north')); m.put(x, 1, cz + 2, P('office_desk', facing='south'))
    for xx in (15, 24):                                             # 仕切りぎわの中央の席は座れない（隣が席だけ）ので、席を外して机は飾りの天板にする
        m.put(xx, 1, 19, AIR); m.put(xx, 1, 18, sp('spruce_slab', type='top'))
    # 部長席
    m.fill(24, 0, 3, 32, 0, 6, sp('red_wool'))
    for x in range(26, 31):
        m.put(x, 1, 5, P('office_desk', facing='north'))
    m.put(28, 1, 4, P('office_chair', facing='south'))
    m.put(26, 2, 5, sp('potted_cornflower'))
    m.fill(22, 1, 3, 22, 3, 5, sp('bookshelf')); m.fill(34, 1, 3, 34, 3, 5, sp('bookshelf'))
    m.put(28, 3, 3, sp('gold_block'))
    # 会議室（北東）
    m.fill(41, 0, 3, 52, 0, 13, sp('light_blue_wool'))
    for z in range(3, 14):
        for y in range(1, 6):
            m.put(41, y, z, glass if y in (2, 3, 4) else gray)
    for x in range(41, 53):
        for y in range(1, 6):
            m.put(x, y, 14, glass if y in (2, 3, 4) else gray)
    m.clear(44, 1, 14, 45, 3, 14)
    m.fill(43, 1, 8, 50, 1, 8, sp('spruce_slab', type='top')); m.fill(43, 1, 7, 50, 1, 7, sp('spruce_slab', type='top')); m.fill(43, 1, 9, 50, 1, 9, sp('spruce_slab', type='top'))
    for x in range(43, 51):
        m.put(x, 1, 6, P('office_chair', facing='south')); m.put(x, 1, 10, P('office_chair', facing='north'))
    m.put(42, 1, 8, P('office_chair', facing='east')); m.put(51, 1, 8, P('office_chair', facing='west'))
    m.fill(44, 2, 3, 49, 4, 3, sp('white_concrete')); m.fill(43, 2, 3, 43, 4, 3, sp('iron_bars')); m.fill(50, 2, 3, 50, 4, 3, sp('iron_bars'))
    m.fill(52, 2, 5, 52, 4, 11, sp('black_concrete'))              # スクリーン
    # コピー機コーナー（南西）
    m.fill(3, 0, 21, 12, 0, 27, sp('white_concrete'))
    for x in (4, 6, 8):
        m.put(x, 1, 22, P('copy_machine', facing='south'))
    m.fill(10, 1, 22, 12, 1, 22, sp('smooth_quartz'))
    for x in range(3, 13):
        m.put(x, 1, 27, sp('bookshelf')); m.put(x, 2, 27, sp('bookshelf')); m.put(x, 3, 27, sp('bookshelf'))
    m.put(12, 1, 25, sp('cauldron')); m.put(3, 1, 24, sp('cauldron'))
    m.fill(5, 1, 25, 8, 1, 25, sp('spruce_slab', type='top'))
    m.fill(3, 4, 21, 12, 4, 21, sp('green_concrete'))
    # 給湯室（南寄り・壁で囲う）
    m.fill(14, 0, 21, 24, 0, 27, sp('white_terracotta'))
    for x in range(14, 25):
        for y in range(1, 6):
            m.put(x, y, 20, white)
    m.clear(18, 1, 20, 19, 3, 20)
    for z in range(20, 28):
        for y in range(1, 6):
            m.put(14, y, z, white); m.put(24, y, z, white)
    for x in range(15, 24):
        m.put(x, 1, 27, sp('smooth_quartz')); m.put(x, 2, 27, sp('quartz_slab', type='bottom'))
    m.put(17, 2, 27, sp('cauldron'))
    m.fill(15, 1, 25, 15, 3, 26, sp('iron_block'))
    m.fill(20, 1, 23, 22, 1, 23, sp('spruce_slab', type='top'))
    m.put(19, 1, 23, P('chair', facing='east')); m.put(23, 1, 23, P('chair', facing='west'))
    m.put(21, 1, 22, P('chair', facing='south')); m.put(21, 1, 24, P('chair', facing='north'))
    m.put(16, 1, 22, sp('potted_fern'))
    # 観葉植物と掲示板
    for (x, z) in [(3, 3), (52, 17), (3, 17), (38, 25), (34, 3), (20, 3)]:
        m.put(x, 1, z, sp('potted_azalea_bush'))
    m.fill(3, 2, 8, 3, 4, 14, sp('white_concrete'))
    # ---------- NPC ----------
    picks = [(5, 8), (6, 8), (7, 11), (14, 8), (15, 11), (16, 11), (23, 8), (24, 11), (33, 8), (34, 11), (5, 16), (7, 19), (14, 19), (24, 16), (32, 16), (34, 19)]
    for (x, z) in picks:
        m.npc('OFFICE_WORKER', x, 1, z, 3)
    m.npc('BOSS', 28, 1, 4, 3)
    for (x, z) in [(45, 6), (48, 10)]:
        m.npc('OFFICE_WORKER', x, 1, z, 2)
    m.npc('OFFICE_WORKER', 6, 1, 24, 3); m.npc('OFFICE_WORKER', 19, 1, 22, 2); m.npc('OFFICE_WORKER', 26, 1, 31, 1)
    m.npc('SECURITY', 30, 1, 35, 4)
    m.npc('OFFICE_WORKER', 10, 1, 33, 5)
    m.exit(28, 1, 39)
    m.spawn(28, 1, 34)
    return m
