from lib import *

W, H, D = 48, 13, 36
DOOR0, DOOR1 = 18, 29


def build():
    m = Map('staffroom', W, H, D)
    m.anchor = (24, 1, 35)
    R = m.rng
    white = sp('white_concrete'); glass = sp('light_blue_stained_glass'); qp = sp('quartz_pillar', axis='y')
    wall = sp('white_concrete'); band = sp('green_concrete')
    # ---------- 地面・外壁 ----------
    m.fill(0, 0, 0, W - 1, 0, D - 1, sp('grass_block'))
    m.fill(0, 0, 33, W - 1, 0, 35, sp('sand'))                      # 校庭
    m.fill(DOOR0 - 2, 0, 33, DOOR1 + 2, 0, 35, sp('stone_bricks'))
    m.fill(1, 0, 1, 46, 0, 32, sp('light_gray_terracotta'))
    for x in range(1, 47):
        for y in range(1, 7):
            for z in (1, 32):
                pil = (x - 1) % 5 == 0
                m.put(x, y, z, wall if (pil or y in (1, 6)) else glass)
    for z in range(1, 33):
        for y in range(1, 7):
            for x in (1, 46):
                pil = (z - 1) % 5 == 0
                m.put(x, y, z, wall if (pil or y in (1, 6)) else glass)
    m.clear(DOOR0, 1, 32, DOOR1, 5, 32)
    m.fill(DOOR0 - 1, 1, 32, DOOR0 - 1, 7, 32, qp); m.fill(DOOR1 + 1, 1, 32, DOOR1 + 1, 7, 32, qp)
    m.fill(DOOR0, 6, 32, DOOR1, 6, 32, band)
    m.fill(1, 7, 1, 46, 7, 32, sp('stone_bricks'))
    m.ring(1, 1, 46, 32, 8, 8, white)
    m.fill(DOOR0 - 1, 6, 33, DOOR1 + 1, 6, 34, sp('smooth_quartz_slab', type='top'))
    for x in (DOOR0 - 1, DOOR1 + 1):
        m.fill(x, 1, 34, x, 5, 34, qp)
    tw, th = Map.jsize('メイワク学園', 9); sx = 24 - tw // 2
    m.fill(sx - 2, 8, 32, sx + tw + 1, 8 + th + 1, 32, sp('green_concrete'))
    m.fill(sx - 2, 8, 32, sx + tw + 1, 8, 32, sp('white_concrete')); m.fill(sx - 2, 8 + th + 1, 32, sx + tw + 1, 8 + th + 1, 32, sp('white_concrete'))
    m.jtext('メイワク学園', sx, 9, 33, white, px=9)
    # 国旗ポール・校庭
    m.fill(6, 1, 34, 6, 8, 34, sp('iron_bars')); m.fill(7, 7, 34, 9, 8, 34, sp('white_wool')); m.put(8, 7, 34, sp('red_wool'))
    m.fill(40, 1, 34, 40, 4, 34, sp('oak_fence')); m.put(40, 5, 34, sp('lantern'))
    # 天井と照明
    m.fill(2, 6, 2, 45, 6, 31, sp('smooth_quartz'))
    for z in range(2, 32):
        for x in range(2, 46):
            if x % 6 == 2 and z % 6 == 2:
                m.put(x, 6, z, sp('sea_lantern'))
    # ---------- 廊下＋玄関（z 22..31）----------
    m.checker(0, 2, 22, 45, 31, sp('light_gray_terracotta'), sp('white_terracotta'), 2)
    m.fill(DOOR0, 0, 26, DOOR1, 0, 31, sp('smooth_quartz'))
    # 下駄箱
    for x in list(range(3, 15)) + list(range(33, 45)):
        for y in (1, 2, 3):
            m.put(x, y, 31, sp('chiseled_bookshelf', facing='north'))
    m.fill(3, 0, 29, 14, 0, 30, sp('spruce_planks')); m.fill(33, 0, 29, 44, 0, 30, sp('spruce_planks'))
    # ---------- 仕切り壁（z=21）と x=29 ----------
    for x in range(2, 46):
        for y in range(1, 6):
            m.put(x, y, 21, white if (y in (1, 5) or x % 5 == 0) else glass)
    m.clear(20, 1, 21, 21, 3, 21)                                    # 職員室の入口
    m.clear(36, 1, 21, 37, 3, 21)                                    # 教室の入口
    m.fill(20, 4, 21, 21, 4, 21, sp('light_gray_concrete')); m.fill(36, 4, 21, 37, 4, 21, sp('light_gray_concrete'))
    for z in range(2, 21):
        for y in range(1, 6):
            m.put(29, y, z, white)
    # ---------- 職員室 ----------
    m.fill(2, 0, 2, 28, 0, 20, sp('oak_planks'))
    m.fill(3, 0, 6, 24, 0, 17, sp('light_gray_wool'))
    cols = [4, 11, 18]
    for cx in cols:
        for cz in (8, 14):
            for dx in range(4):
                x = cx + dx
                m.put(x, 1, cz - 1, P('school_chair', facing='south'))
                m.put(x, 1, cz, P('teacher_desk', facing='north'))
                m.put(x, 1, cz + 1, P('teacher_desk', facing='south'))
                m.put(x, 1, cz + 2, P('school_chair', facing='north'))
            m.put(cx + 4, 1, cz, sp('potted_fern')) if cx < 18 else None
    # 教頭の席
    for x in range(12, 15):
        m.put(x, 1, 4, P('teacher_desk', facing='north'))
    m.put(13, 1, 3, P('chair', facing='south'))
    m.fill(10, 0, 3, 16, 0, 5, sp('red_wool'))
    m.fill(10, 1, 3, 10, 3, 4, sp('bookshelf')); m.fill(16, 1, 3, 16, 3, 4, sp('bookshelf'))
    m.put(14, 2, 4, sp('potted_cornflower'))
    # ホワイトボード（東の壁）
    m.fill(28, 2, 5, 28, 4, 16, sp('white_concrete'))
    for z in (5, 16):
        m.fill(28, 2, z, 28, 4, z, sp('iron_bars'))
    m.fill(28, 2, 5, 28, 2, 16, sp('light_gray_concrete'))
    m.put(28, 4, 8, sp('red_concrete')); m.put(28, 4, 9, sp('red_concrete')); m.put(28, 3, 12, sp('blue_concrete')); m.put(28, 3, 13, sp('blue_concrete'))
    # 本棚・コピー・給湯
    for x in list(range(3, 10)) + list(range(18, 28)):
        for y in (1, 2, 3):
            m.put(x, y, 2, sp('bookshelf'))
    for x in (3, 5):
        m.put(x, 1, 19, P('copy_machine', facing='north'))
    m.put(8, 1, 19, sp('cauldron'))
    m.fill(24, 0, 15, 27, 0, 19, sp('red_wool'))
    for z in range(15, 19):
        m.put(27, 1, z, P('sofa', facing='west'))
    m.put(25, 1, 19, P('sofa', facing='north')); m.put(26, 1, 19, P('sofa', facing='north'))
    m.fill(24, 1, 16, 25, 1, 17, sp('spruce_slab', type='top'))
    m.put(2, 1, 12, sp('potted_azalea_bush')); m.put(2, 1, 18, sp('potted_fern'))
    # ---------- 教室 ----------
    m.fill(30, 0, 2, 45, 0, 20, sp('birch_planks'))
    m.fill(33, 2, 2, 42, 4, 2, sp('green_concrete'))                       # 黒板
    m.fill(33, 1, 2, 42, 1, 2, sp('quartz_slab', type='top'))
    m.fill(33, 2, 2, 33, 4, 2, sp('dark_oak_planks')); m.fill(42, 2, 2, 42, 4, 2, sp('dark_oak_planks'))
    m.put(36, 3, 2, sp('white_concrete')); m.put(37, 3, 2, sp('white_concrete')); m.put(38, 3, 2, sp('white_concrete')); m.put(39, 4, 2, sp('white_concrete'))
    m.put(37, 1, 4, P('teacher_desk', facing='north')); m.put(37, 1, 3, P('chair', facing='south'))
    for cx in (32, 34, 36, 38, 40, 42, 44):
        for cz in (8, 11, 14, 17):
            m.put(cx, 1, cz, sp('birch_slab', type='top'))
            m.put(cx, 1, cz + 1, P('school_chair', facing='north'))
    for x in list(range(30, 36)) + list(range(39, 46)):                     # 後ろのロッカー（教室の入口 x36-37 はあける）
        m.put(x, 1, 20, sp('light_gray_concrete')); m.put(x, 2, 20, sp('light_gray_concrete')); m.put(x, 3, 20, sp('light_blue_concrete'))
    m.put(30, 1, 3, sp('potted_fern')); m.put(45, 1, 3, sp('potted_cornflower'))
    # ---------- 体育館棟（school）への渡り廊下: 西の壁（街では180度回って東側）を廊下の高さだけ開ける ----------
    m.fill(1, 1, 22, 1, 5, 26, AIR)
    m.fill(0, 0, 22, 0, 0, 26, sp('light_gray_terracotta'))
    m.fill(0, 1, 21, 0, 5, 21, white); m.fill(0, 1, 27, 0, 5, 27, white)
    m.fill(0, 6, 21, 0, 6, 27, sp('smooth_quartz'))
    # ---------- NPC ----------
    picks = [(4, 7), (6, 7), (11, 7), (13, 7), (18, 7), (20, 7), (5, 13), (12, 13), (19, 13), (21, 16)]
    for (x, z) in picks:
        m.npc('TEACHER', x, 1, z, 3)
    m.npc('PRINCIPAL', 13, 1, 3, 3)
    m.npc('TEACHER', 37, 1, 5, 5)
    m.npc('TEACHER', 25, 1, 24, 8)
    m.npc('TEACHER', 8, 1, 18, 3)
    m.exit(24, 1, 35)
    m.spawn(24, 1, 29)
    return m
