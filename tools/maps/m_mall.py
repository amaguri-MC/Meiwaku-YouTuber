from lib import *

W, H, D = 96, 16, 72
CEIL1, FL2, ROOF = 6, 7, 13       # 1階天井層 / 2階の床層 / 屋根の天井層
XA0, XA1 = 40, 53                 # 吹き抜け（x）
ZV0 = 8                           # 吹き抜け（z 8..52）
F2_FRONT = 52                     # 2階の南端
DOOR0, DOOR1 = 42, 53


def build():
    m = Map('mall', W, H, D)
    m.anchor = (47, 1, 71)
    R = m.rng
    glass = sp('light_blue_stained_glass')
    qp = sp('quartz_pillar', axis='y')
    white = sp('white_concrete'); red = sp('red_concrete'); yel = sp('yellow_concrete')

    # ---------- 地面・外構 ----------
    m.fill(0, 0, 0, W - 1, 0, D - 1, sp('grass_block'))
    m.fill(0, 0, 70, W - 1, 0, 71, sp('stone_bricks'))
    for x in range(0, W, 6):                       # 駐車ライン
        m.fill(x, 0, 70, x, 0, 71, sp('white_concrete'))
    m.fill(DOOR0 - 2, 0, 70, DOOR1 + 2, 0, 71, sp('smooth_quartz'))
    # 床（1階）
    m.checker(0, 2, 2, 93, 69, sp('smooth_quartz'), sp('polished_diorite'), 2)
    # ---------- 外壁 ----------
    def wall_cell(i, y, along_x):
        if i % 8 == 0 or y == 15:
            return qp
        if y == 1: return sp('smooth_quartz')
        if 2 <= y <= 5: return glass
        if y in (6, 7): return red
        if y == 8: return white
        if y in (9, 12): return sp('white_concrete') if y == 9 else sp('light_gray_concrete')
        if y in (10, 11): return glass
        if y == 13: return red
        if y == 14: return white
        return AIR
    for x in range(2, 94):
        for y in range(1, 16):
            for z in (2, 69):
                b = wall_cell(x - 2, y, True)
                if y == 15 and (x - 2) % 8 != 0: b = AIR
                m.put(x, y, z, b)
    for z in range(2, 70):
        for y in range(1, 16):
            for x in (2, 93):
                b = wall_cell(z - 2, y, False)
                if y == 15 and (z - 2) % 8 != 0: b = AIR
                m.put(x, y, z, b)
    # 入口（南壁の中央）
    m.clear(DOOR0, 1, 69, DOOR1, 5, 69)
    m.fill(DOOR0 - 1, 1, 69, DOOR0 - 1, 7, 69, qp)
    m.fill(DOOR1 + 1, 1, 69, DOOR1 + 1, 7, 69, qp)
    m.fill(DOOR0, 6, 69, DOOR1, 7, 69, red)
    m.fill(DOOR0, 8, 69, DOOR1, 13, 69, white)
    # 南面: 前面だけ高い看板壁にして、白い壁に大きな店名（メイワクモール）。両端は横長の窓の帯のまま
    m.fill(2, 14, 69, 93, 16, 69, white)
    m.fill(2, 17, 69, 93, 17, 69, red)
    m.fill(DOOR0 - 1, 8, 69, DOOR1 + 1, 16, 69, white)
    m.fill(14, 7, 69, 81, 7, 69, red)
    m.fill(14, 8, 69, 81, 16, 69, white)
    sw_, sh_ = Map.jsize('メイワクモール', 9)
    m.jtext('メイワクモール', 47 - sw_ // 2 + 1, 8, 69, red, px=9)
    # 庇（入口の上）
    m.fill(DOOR0 - 2, 6, 70, DOOR1 + 2, 6, 71, sp('smooth_quartz_slab', type='top'))
    for x in (DOOR0 - 2, DOOR1 + 2):
        m.fill(x, 1, 71, x, 5, 71, qp)
    for x in range(DOOR0, DOOR1 + 1, 3):
        m.put(x, 5, 70, sp('lantern', hanging=True))
    # 街灯・植え込み
    for (x, z) in [(1, 70), (94, 70), (1, 1), (94, 1), (20, 71), (75, 71)]:
        m.fill(x, 1, z, x, 4, z, sp('oak_fence'))
        m.put(x, 5, z, sp('lantern'))
    for x in (10, 28, 66, 84):
        for z in (0, 1):
            m.put(x, 1, z, sp('oak_leaves', persistent=True, distance=7))
    # ---------- 1階の天井 / 2階の床 / 屋根 ----------
    m.fill(3, CEIL1, 3, 92, CEIL1, F2_FRONT, white)
    m.fill(3, FL2, 3, 92, FL2, F2_FRONT, sp('smooth_stone'))
    m.fill(3, ROOF, 3, 92, ROOF, 68, sp('stone_bricks'))
    m.ring(2, 2, 93, 69, 14, 14, white)
    # 屋上設備
    for (x, z) in [(10, 8), (14, 8), (70, 10), (74, 10), (80, 40), (84, 40)]:
        m.fill(x, 14, z, x + 2, 15, z + 2, sp('iron_block'))
        m.fill(x, 15, z, x + 2, 15, z + 2, sp('iron_trapdoor', facing='north', half='bottom', open=False))
    # ---------- 吹き抜け（2階の床と天井をくり抜く） ----------
    m.clear(XA0, CEIL1, ZV0, XA1, FL2, F2_FRONT)
    m.fill(XA0, ROOF, ZV0, XA1, ROOF, F2_FRONT + 2, sp('light_blue_stained_glass'))   # トップライト
    # ---------- 1階の照明（天井） ----------
    for z in range(3, 53):
        for x in range(3, 93):
            if m.get(x, CEIL1, z) != AIR and x % 8 == 3 and z % 8 == 3:
                m.put(x, CEIL1, z, sp('sea_lantern'))
    for z in range(53, 69):
        for x in range(3, 93):
            if x % 8 == 3 and z % 8 == 5:
                m.put(x, ROOF, z, sp('sea_lantern'))
    # 2階の天井照明
    for z in range(3, 53):
        for x in range(3, 93):
            if x % 8 == 3 and z % 8 == 3 and m.get(x, ROOF, z) != glass:
                m.put(x, ROOF, z, sp('sea_lantern'))
    # ---------- 1階：食品スーパー ----------
    PR_ROWS = {  # z行 -> (facing, product配分)
        12: ('north', ['snack'] * 5 + ['empty']),
        13: ('south', ['drink'] * 4 + ['cola'] + ['empty']),
        20: ('north', ['veggie'] * 6 + ['empty']),
        21: ('south', ['veggie'] * 4 + ['toilet_paper'] * 2),
        28: ('north', ['toilet_paper'] * 4 + ['toy'] + ['empty']),
        29: ('south', ['snack'] * 3 + ['drink'] * 3),
        36: ('north', ['snack'] * 3 + ['cola'] * 2 + ['empty']),
        37: ('south', ['drink'] * 5 + ['empty']),
        44: ('north', ['drink'] * 3 + ['snack'] * 3),
        45: ('south', ['snack'] * 4 + ['toilet_paper'] * 2 + ['empty']),
    }
    SEG = [(8, 21), (24, 37), (58, 71), (74, 87)]
    for z, (fc, prods) in PR_ROWS.items():
        for (xa, xb) in SEG:
            for x in range(xa, xb + 1):
                for y in (1, 2):
                    m.put(x, y, z, P('product_shelf', facing=fc, product=R.choice(prods)))
    # 棚の背面の飾り（通路の入口に看板）
    sign_cols = {12: red, 20: sp('green_concrete'), 28: sp('blue_concrete'), 36: sp('orange_concrete'), 44: sp('purple_concrete')}
    for z, c in sign_cols.items():
        for xa in (8, 58):
            m.fill(xa, 4, z, xa + 5, 4, z + 1, c)
    # 壁面の棚（冷蔵ケース風）
    for z in range(12, 46):
        for y in (1, 2, 3):
            m.put(3, y, z, P('product_shelf', facing='east', product=R.choice(['drink', 'drink', 'cola', 'snack'])))
            m.put(92, y, z, P('product_shelf', facing='west', product=R.choice(['drink', 'drink', 'snack', 'empty'])))
    # 生鮮コーナー（北西）：島＋壁棚
    for x in range(8, 38):
        for y in (1, 2, 3):
            m.put(x, y, 3, P('product_shelf', facing='south', product='veggie' if x < 24 else 'snack'))
    for x in range(10, 36, 5):
        m.fill(x, 1, 6, x + 3, 1, 6, sp('oak_trapdoor', facing='south', half='bottom', open=False))
        for xx in range(x, x + 4):
            m.put(xx, 1, 6, P('product_shelf', facing='south', product='veggie'))
    m.fill(8, 0, 4, 37, 0, 9, sp('white_terracotta'))
    m.fill(8, 4, 3, 37, 5, 3, sp('lime_concrete'))
    # ---- コーラ棚コーナー（北東の赤い区画） ----
    m.fill(58, 0, 3, 90, 0, 9, red)
    m.fill(58, 0, 3, 90, 0, 3, sp('white_concrete'))
    for x in range(58, 91):
        for y in (1, 2, 3):
            m.put(x, y, 3, P('product_shelf', facing='south', product='cola'))
    m.fill(58, 4, 3, 90, 5, 3, white)
    for x in (62, 70, 78, 86):
        for dx in range(0, 3):
            m.put(x + dx, 1, 7, sp('smooth_quartz'))
            m.put(x + dx, 2, 7, P('cola_bottle'))
        m.put(x + 1, 3, 7, P('cola_bottle'))
    for x in (60, 88):
        m.fill(x, 1, 5, x, 3, 5, sp('red_concrete'))
        m.put(x, 4, 5, sp('sea_lantern'))
    # ---- 中央の吹き抜け広場 ----
    m.fill(38, 0, 4, 57, 0, 52, sp('polished_andesite'))
    m.checker(0, 40, 6, 55, 52, sp('smooth_quartz'), sp('light_blue_concrete'), 4)
    for x in range(38, 58):
        m.put(x, 0, 4, sp('red_concrete'))
    # 噴水
    fx0, fx1, fz0, fz1 = 43, 50, 38, 45
    m.fill(fx0, 1, fz0, fx1, 1, fz1, sp('quartz_block'))
    m.fill(fx0 + 1, 1, fz0 + 1, fx1 - 1, 1, fz1 - 1, sp('water', level=0))
    m.fill(fx0, 2, fz0, fx1, 2, fz1, sp('quartz_slab', type='bottom'))
    m.fill(fx0 + 1, 2, fz0 + 1, fx1 - 1, 2, fz1 - 1, AIR)
    m.fill(46, 1, 41, 47, 5, 42, sp('smooth_quartz'))
    m.put(46, 6, 41, sp('sea_lantern')); m.put(47, 6, 42, sp('sea_lantern'))
    # コーラタワー（モデルと同じ高さ。ここでメントスを…）
    cx, cz = 46, 27
    m.fill(cx - 3, 1, cz - 3, cx + 4, 1, cz + 4, sp('red_concrete'))
    for lv, (a, b) in enumerate([(-2, 3), (-1, 2), (0, 1)]):
        for x in range(cx + a, cx + b + 1):
            for z in range(cz + a, cz + b + 1):
                m.put(x, 2 + lv, z, P('cola_bottle'))
    m.put(cx, 5, cz, P('cola_bottle'))
    # 特売島
    for (x, z, pr) in [(41, 12, 'snack'), (41, 18, 'toy'), (50, 12, 'drink'), (50, 18, 'toilet_paper')]:
        for dx in range(0, 4):
            for y in (1, 2):
                m.put(x + dx, y, z, P('product_shelf', facing='south', product=pr))
                m.put(x + dx, y, z + 1, P('product_shelf', facing='north', product=pr))
    for (x, z) in [(39, 8), (56, 8), (39, 50), (56, 50), (39, 31), (56, 31)]:
        m.fill(x, 1, z, x, 5, z, qp)
        m.put(x, 1, z + 1, sp('potted_fern')); m.put(x - 1 if x < 47 else x + 1, 1, z, sp('potted_bamboo'))
    # ---- 出入口ロビー ----
    m.checker(0, 3, 53, 92, 68, sp('gray_concrete'), sp('light_gray_concrete'), 2)
    m.fill(DOOR0 - 1, 0, 53, DOOR1 + 1, 0, 68, sp('red_concrete'))
    m.fill(DOOR0 + 1, 0, 53, DOOR1 - 1, 0, 68, sp('yellow_concrete'))
    # カート置き場（左右）
    def corral(x0, x1, z0, z1, open_side):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    m.put(x, 1, z, sp('iron_bars'))
        if open_side == 'east':
            m.clear(x1, 1, z0 + 2, x1, 1, z1 - 2)
        else:
            m.clear(x0, 1, z0 + 2, x0, 1, z1 - 2)
    corral(3, 16, 60, 67, 'east'); corral(79, 92, 60, 67, 'west')
    m.fill(4, 0, 61, 15, 0, 66, sp('light_gray_concrete')); m.fill(80, 0, 61, 91, 0, 66, sp('light_gray_concrete'))
    for i, x in enumerate((5, 7, 9, 11, 13)):
        m.cart(x, 1, 63)
    for x in (82, 85, 88):
        m.cart(x, 1, 63)
    # 案内カウンター（入口の正面をあけるため左に寄せる）
    m.fill(24, 1, 62, 31, 1, 62, sp('smooth_quartz'))
    m.fill(24, 2, 62, 31, 2, 62, sp('quartz_slab', type='bottom'))
    m.put(26, 1, 63, P('office_chair', facing='north')); m.put(29, 1, 63, P('office_chair', facing='north'))
    m.fill(24, 5, 62, 31, 5, 62, sp('blue_concrete'))
    # プランター
    for (x, z) in [(20, 66), (28, 66), (68, 66), (76, 66), (20, 54), (76, 54)]:
        m.fill(x, 1, z, x + 1, 1, z + 1, sp('stone_bricks'))
        m.put(x, 2, z, sp('oak_leaves', persistent=True, distance=7)); m.put(x + 1, 2, z + 1, sp('flowering_azalea_leaves', persistent=True, distance=7))
    # ---- レジ（6台） ----
    regs = [14, 22, 30, 66, 74, 82]
    for i, rx in enumerate(regs):
        m.fill(rx - 2, 0, 54, rx + 2, 0, 59, sp('gray_concrete'))
        m.put(rx, 1, 57, P('cash_register', facing='south'))
        m.put(rx - 1, 1, 57, sp('smooth_quartz')); m.put(rx + 1, 1, 57, sp('smooth_quartz'))
        m.fill(rx - 1, 1, 56, rx + 1, 1, 56, sp('polished_blackstone_slab', type='bottom'))
        m.fill(rx - 3, 1, 55, rx - 3, 4, 55, sp('iron_bars')); m.fill(rx + 3, 1, 55, rx + 3, 4, 55, sp('iron_bars'))
        m.fill(rx - 3, 5, 55, rx + 3, 11, 55, sp('blue_concrete'))
        m.text(str(i + 1), rx + 2, 6, 54, white, view='N')
        m.put(rx - 2, 1, 56, sp('iron_bars')); m.put(rx + 2, 1, 56, sp('iron_bars'))
        m.fill(rx - 1, 4, 57, rx + 1, 4, 57, sp('lime_concrete') if i % 2 == 0 else sp('light_blue_concrete'))
        m.fill(rx, 5, 57, rx, 5, 57, sp('sea_lantern'))
        m.npc('CLERK', rx, 1, 58, 2)
    # ---------- 階段・スロープ ----------
    # 階段（東）：x 88..91, k=1..7
    for k in range(1, 8):
        z = 59 - k
        for x in range(88, 92):
            m.fill(x, 1, z, x, k - 1, z, sp('smooth_quartz')) if k > 1 else None
            m.put(x, k, z, sp('quartz_stairs', facing='north', half='bottom', shape='straight'))
        m.fill(87, 1, z, 87, k + 1, z, sp('smooth_quartz')); m.fill(92, 1, z, 92, k + 1, z, sp('smooth_quartz'))
    # スロープ（西）：x 4..7、j=0..13
    for j in range(14):
        z = 59 - j
        if j % 2 == 0:
            top = 1 + j // 2; blk = sp('smooth_quartz_slab', type='bottom')
        else:
            top = (j + 1) // 2; blk = sp('smooth_quartz')
        for x in range(4, 8):
            m.fill(x, 1, z, x, 12, z, AIR) if z <= 52 else None
            if top > 1: m.fill(x, 1, z, x, top - 1, z, sp('smooth_quartz'))
            m.put(x, top, z, blk)
            if z <= 52 and top < 7:
                m.clear(x, top + 1, z, x, 12, z)
        m.fill(8, 1, z, 8, top + 1, z, sp('smooth_quartz'))
    for x in range(4, 8):          # スロープ頂上のつなぎ
        m.put(x, FL2, 46, sp('smooth_stone'))
    # ---------- 2階 ----------
    # 手すり（吹き抜けと南端）
    def rail(x, z, ax):
        if ax == 'x': m.put(x, 8, z, sp('glass_pane', east=True, west=True)); m.put(x, 9, z, sp('iron_bars', east=True, west=True))
        else: m.put(x, 8, z, sp('glass_pane', north=True, south=True)); m.put(x, 9, z, sp('iron_bars', north=True, south=True))
    for z in range(ZV0, F2_FRONT):
        rail(XA0 - 1, z, 'z'); rail(XA1 + 1, z, 'z')
    for x in range(XA0, XA1 + 1):
        rail(x, ZV0 - 1, 'x')
    for x in range(3, 93):
        if XA0 <= x <= XA1: continue
        if 4 <= x <= 7 or 88 <= x <= 91: continue
        rail(x, F2_FRONT, 'x')
    # ガラスの橋（北側の通路は床のまま、中ほどに橋）
    for z in range(30, 34):
        for x in range(XA0, XA1 + 1):
            m.put(x, FL2, z, sp('light_blue_stained_glass')); m.put(x, CEIL1, z, AIR)
    for x in range(XA0, XA1 + 1):
        m.put(x, 8, 29, sp('glass_pane', east=True, west=True)); m.put(x, 8, 34, sp('glass_pane', east=True, west=True))
    for z in range(30, 34):
        m.put(XA0 - 1, 8, z, AIR); m.put(XA1 + 1, 8, z, AIR); m.put(XA0 - 1, 9, z, AIR); m.put(XA1 + 1, 9, z, AIR)
    # --- おもちゃ売り場（北西）---
    m.checker(FL2, 3, 3, 38, 24, sp('red_concrete'), sp('yellow_concrete'), 3)
    for z0 in (8, 14):
        for x in range(5, 24):
            for y in (8, 9):
                m.put(x, y, z0, P('product_shelf', facing='north', product=R.choice(['toy'] * 6 + ['empty'])))
                m.put(x, y, z0 + 1, P('product_shelf', facing='south', product=R.choice(['toy'] * 6 + ['empty'])))
    for x in range(5, 38):
        for y in (8, 9, 10):
            m.put(x, y, 3, P('product_shelf', facing='south', product=R.choice(['toy'] * 5 + ['empty'])))
    # ボールプール
    m.fill(25, FL2, 14, 37, FL2, 23, sp('white_concrete'))
    m.ring(25, 14, 37, 23, 8, 8, sp('blue_concrete'))
    for x in range(26, 37):
        for z in range(15, 23):
            m.put(x, FL2, z, R.choice([sp('red_concrete'), sp('yellow_concrete'), sp('lime_concrete'), sp('light_blue_concrete'), sp('pink_concrete'), sp('orange_concrete')]))
    m.clear(25, 8, 18, 25, 8, 19)
    # ぬいぐるみ
    for (x, z, c) in [(28, 6, 'pink'), (31, 6, 'white'), (34, 6, 'yellow'), (28, 10, 'brown'), (32, 10, 'light_blue')]:
        m.fill(x, 8, z, x + 1, 9, z + 1, sp(c + '_wool')); m.put(x, 10, z, sp(c + '_wool')); m.put(x + 1, 10, z, sp(c + '_wool'))
    # --- 雑貨（南西）---
    m.checker(FL2, 3, 25, 38, 51, sp('birch_planks'), sp('oak_planks'), 2)
    for z0 in (30, 38):
        for x in range(5, 24):
            for y in (8, 9):
                m.put(x, y, z0, P('product_shelf', facing='north', product=R.choice(['toilet_paper', 'toy', 'empty', 'snack'])))
                m.put(x, y, z0 + 1, P('product_shelf', facing='south', product=R.choice(['toilet_paper', 'toy', 'empty', 'snack'])))
    for z in range(26, 51):
        for y in (8, 9):
            m.put(3, y, z, P('product_shelf', facing='east', product=R.choice(['toy', 'empty', 'snack', 'toilet_paper'])))
    for (x, z) in [(28, 30), (28, 38), (32, 44), (26, 47)]:
        m.fill(x, 8, z, x + 4, 8, z + 2, sp('spruce_slab', type='top'))
        m.put(x + 1, 9, z + 1, sp('potted_azalea_bush')); m.put(x + 3, 9, z + 1, sp('potted_cornflower'))
    # --- 家電（北東）---
    m.fill(54, FL2, 3, 92, FL2, 28, sp('light_gray_concrete'))
    m.checker(FL2, 54, 3, 92, 28, sp('light_gray_concrete'), sp('gray_concrete'), 4)
    for x in range(58, 91, 4):                     # 壁のテレビ
        for lv in range(0, 3):
            m.fill(x, 8 + lv * 1, 3, x + 2, 8 + lv, 3, sp('black_concrete'))
        m.fill(x, 9, 3, x + 2, 9, 3, sp('blue_stained_glass') if x % 8 == 2 else sp('cyan_stained_glass'))
    for z0 in (11, 19):
        for x in range(58, 88):
            for y in (8, 9):
                m.put(x, y, z0, P('product_shelf', facing='north', product=R.choice(['appliance'] * 5 + ['empty'])))
                m.put(x, y, z0 + 1, P('product_shelf', facing='south', product=R.choice(['appliance'] * 5 + ['empty'])))
    for x in range(57, 90, 2):                      # 洗濯機・冷蔵庫の展示（壁際）
        m.fill(x, 8, 27, x, 9, 27, sp('white_concrete')); m.put(x, 9, 27, sp('iron_trapdoor', facing='north', half='bottom', open=False)) if x % 4 == 1 else m.put(x, 9, 27, sp('white_concrete'))
        m.put(x, 10, 27, sp('light_gray_concrete'))
    # --- フードコート（南東）---
    m.checker(FL2, 54, 29, 92, 52, sp('orange_terracotta'), sp('white_terracotta'), 2)
    for ti, (tx, tz) in enumerate([(x, z) for z in (34, 40, 46) for x in (58, 64, 70, 76)]):
        m.fill(tx, 8, tz, tx + 1, 8, tz, sp('spruce_slab', type='top'))
        m.put(tx - 1, 8, tz, P('chair', facing='east')); m.put(tx + 2, 8, tz, P('chair', facing='west'))
        for dx in (0, 1):
            m.put(tx + dx, 8, tz - 1, P('chair', facing='south')); m.put(tx + dx, 8, tz + 1, P('chair', facing='north'))
    for i, c in enumerate(['red', 'orange', 'yellow', 'lime']):          # 屋台
        z0 = 31 + i * 5
        m.fill(89, 8, z0, 90, 8, z0 + 3, sp('smooth_quartz'))
        m.fill(89, 9, z0, 89, 9, z0 + 3, sp('quartz_slab', type='bottom'))
        m.fill(88, 11, z0, 90, 11, z0 + 3, sp(c + '_concrete'))
        m.fill(91, 8, z0, 92, 11, z0 + 3, sp(c + '_terracotta'))
        m.npc('CLERK', 91, 8, z0 + 1, 1)
    m.fill(91, 8, 29, 92, 12, 29, sp('white_concrete')); m.fill(91, 8, 51, 92, 12, 51, sp('white_concrete'))
    # 植物
    for (x, z) in [(56, 30), (56, 50), (92, 30)]:
        m.put(x, 8, z, sp('potted_fern'))
    # ---------- NPC ----------
    for (x, z) in [(10, 18), (30, 24), (66, 16), (84, 24), (20, 40), (74, 40)]:
        m.npc('CLERK', x, 1, z, 8)
    for (x, z) in [(46, 66), (50, 66), (30, 63), (66, 63)]:
        m.npc('SECURITY', x, 1, z, 6)
    shoppers = [(14, 16), (26, 16), (14, 24), (34, 32), (12, 40), (28, 48), (62, 16), (76, 16), (66, 32), (80, 32), (70, 48), (84, 48),
                (47, 20), (47, 33), (47, 47), (60, 60), (36, 60), (20, 58), (12, 8), (30, 8), (70, 8), (84, 8), (47, 8), (47, 60)]
    for (x, z) in shoppers:
        m.npc('SHOPPER', x, 1, z, 9)
    for (x, z) in [(10, 12), (20, 20), (30, 12), (14, 30), (24, 45)]:
        m.npc('SHOPPER', x, 8, z, 8)
    for (x, z) in [(62, 10), (74, 24), (84, 12), (60, 36), (68, 42), (76, 36), (62, 48), (80, 48)]:
        m.npc('SHOPPER', x, 8, z, 8)
    for (x, z) in [(22, 12), (66, 24), (46, 6)]:
        m.npc('CLERK', x, 8, z, 8)
    m.npc('SECURITY', 30, 8, 40, 14); m.npc('SECURITY', 72, 8, 30, 14)
    m.exit(47, 1, 71)
    m.spawn(47, 1, 66)
    return m
