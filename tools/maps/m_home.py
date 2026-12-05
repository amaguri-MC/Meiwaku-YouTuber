"""YouTuber の家（home）と、隣の普通の家（house1〜3）。入口は南壁、anchor は玄関前の舗装の行。"""
from lib import *
from m_venues import tree, lamp, FLOWERS

WH = sp('white_concrete'); GL = sp('light_blue_stained_glass')


def gable(m, x0, z0, x1, z1, y0, stairs, wall):
    """切妻屋根（棟は x 方向）。y0 = 屋根の最下段の層。壁面の妻側は wall で埋める。"""
    half = (z1 - z0 + 1) // 2
    for k in range(half):
        y = y0 + k
        for x in range(x0 - 1, x1 + 2):
            m.put(x, y, z0 + k - 0, sp(stairs, facing='south', half='bottom', shape='straight'))
            m.put(x, y, z1 - k, sp(stairs, facing='north', half='bottom', shape='straight'))
        for x in (x0, x1):                                   # 妻壁
            for z in range(z0 + k + 1, z1 - k):
                m.put(x, y, z, wall)
            m.put(x, y - 0, z0 + k, wall) if False else None
        for x in range(x0 + 1, x1):                          # 屋根裏は埋める（行けない空洞を作らない）
            for z in range(z0 + k + 1, z1 - k):
                m.put(x, y, z, sp('white_concrete'))


def house_shell(m, x0, z0, x1, z1, h, ax, wall, plinth, roof, trim):
    """壁 y=1..h-1、天井 y=h。窓（ガラス＋雨戸）と玄関扉の穴（ax-2..ax+1）。"""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not (x in (x0, x1) or z in (z0, z1)):
                continue
            for y in range(1, h):
                m.put(x, y, z, plinth if y <= 1 else wall)
            m.put(x, h, z, trim)
    # 窓
    def win(x, z, ax_):
        for dy in (2, 3):
            for d in (0, 1):
                (m.put(x + d, dy, z, GL) if ax_ == 'x' else m.put(x, dy, z + d, GL))
        # 雨戸
        if ax_ == 'x':
            m.put(x - 1, 2, z, sp('spruce_trapdoor', facing='south', half='bottom', open=True)) if False else None
    for x in range(x0 + 3, x1 - 2, 4):
        if ax - 3 <= x <= ax + 2: continue
        for dy in (2, 3):
            for d in (0, 1):
                m.put(x + d, dy, z1, GL); m.put(x + d, dy, z0, GL)
        for dy in (2, 3):
            m.put(x - 1, dy, z1 + 1, sp('spruce_trapdoor', facing='south', half='bottom', open=True))
            m.put(x + 2, dy, z1 + 1, sp('spruce_trapdoor', facing='south', half='bottom', open=True))
        m.put(x, 1, z1 + 1, sp('stone_brick_slab', type='top')); m.put(x + 1, 1, z1 + 1, sp('stone_brick_slab', type='top'))
    for z in range(z0 + 3, z1 - 2, 4):
        for dy in (2, 3):
            for d in (0, 1):
                m.put(x0, dy, z + d, GL); m.put(x1, dy, z + d, GL)
    m.fill(x0 + 1, h, z0 + 1, x1 - 1, h, z1 - 1, sp('smooth_quartz'))
    # 扉
    m.fill(ax - 1, 1, z1, ax, 3, z1, AIR)
    for d, hinge in ((0, 'left'), (1, 'right')):
        m.put(ax - 1 + d, 1, z1, sp('spruce_door', facing='south', half='lower', hinge=hinge, open=False, powered=False))
        m.put(ax - 1 + d, 2, z1, sp('spruce_door', facing='south', half='upper', hinge=hinge, open=False, powered=False))
    m.put(ax - 2, 3, z1, trim); m.put(ax + 1, 3, z1, trim); m.fill(ax - 2, 3, z1, ax + 1, 3, z1, trim)
    m.fill(ax - 2, 1, z1, ax - 2, 2, z1, trim); m.fill(ax + 1, 1, z1, ax + 1, 2, z1, trim)
    # 玄関のひさし・ポーチ
    m.fill(ax - 2, 4, z1 + 1, ax + 1, 4, z1 + 2, sp(roof.replace('_stairs', '') + '_slab', type='bottom') if False else sp('dark_oak_slab', type='bottom'))
    for x in (ax - 2, ax + 1):
        m.fill(x, 1, z1 + 2, x, 3, z1 + 2, sp('spruce_fence'))
    m.fill(ax - 2, 0, z1 + 1, ax + 1, 0, z1 + 3, sp('stone_bricks'))
    m.put(ax - 3, 3, z1 + 1, sp('lantern', hanging=False)) if False else None
    m.put(ax + 2, 2, z1 + 1, sp('lantern'))
    m.put(ax + 2, 1, z1 + 1, sp('stone_brick_wall'))


def garden(m, ax, z0, z1, w, flowers=True):
    """z0..z1 の庭: 芝・花壇・フェンス・小道。"""
    m.fill(0, 0, z0, w - 1, 0, z1, sp('grass_block'))
    m.fill(ax - 1, 0, z0, ax, 0, z1, sp('stone_bricks'))
    for x in range(0, w):
        if not (ax - 2 <= x <= ax + 1):
            m.put(x, 1, z1, sp('oak_fence', east=True, west=True))
    for z in range(z0, z1 + 1):
        m.put(0, 1, z, sp('oak_fence', north=True, south=True)); m.put(w - 1, 1, z, sp('oak_fence', north=True, south=True))
    if flowers:
        for x in list(range(2, ax - 2)) + list(range(ax + 2, w - 2)):
            m.put(x, 1, z0 + 1, sp(m.rng.choice(FLOWERS)))
    m.put(ax + 3, 1, z1 - 0, sp('oak_fence')) if False else None


def mailbox(m, x, z):
    m.put(x, 1, z, sp('oak_fence')); m.put(x, 2, z, sp('red_concrete'))


def home():
    m = Map('home', 22, 18, 22)
    ax = 10
    m.anchor = (ax, 1, 21)
    m.fill(0, 0, 0, 21, 0, 21, sp('grass_block'))
    m.fill(0, 0, 20, 21, 0, 21, sp('stone_bricks'))
    garden(m, ax, 16, 19, 22)
    mailbox(m, 19, 18)
    for (x, z) in [(2, 18), (20, 17)]:
        tree(m, x, z, 3) if x == 20 else m.put(x, 1, z, sp('flowering_azalea_leaves', persistent=True, distance=7))
    m.fill(2, 0, 2, 19, 0, 15, sp('oak_planks'))
    house_shell(m, 2, 2, 19, 15, 5, ax, sp('white_concrete'), sp('stone_bricks'), 'brick_stairs', sp('dark_oak_planks'))
    # 2階: 床の層 y=5（天井兼用）、2階の天井 y=10
    m.fill(3, 5, 3, 18, 5, 14, sp('spruce_planks'))
    for y in range(6, 10):
        for x in range(2, 20):
            for z in (2, 15):
                m.put(x, y, z, sp('white_concrete') if (y in (6, 9) or (x - 2) % 4 in (0, 3)) else GL)
        for z in range(2, 16):
            for x in (2, 19):
                m.put(x, y, z, sp('white_concrete') if (y in (6, 9) or (z - 2) % 4 in (0, 3)) else GL)
    m.fill(2, 5, 2, 19, 5, 2, sp('dark_oak_planks')); m.fill(2, 5, 15, 19, 5, 15, sp('dark_oak_planks'))
    m.fill(2, 5, 2, 2, 5, 15, sp('dark_oak_planks')); m.fill(19, 5, 2, 19, 5, 15, sp('dark_oak_planks'))
    m.fill(3, 10, 3, 18, 10, 14, sp('smooth_quartz'))
    m.fill(2, 10, 2, 19, 10, 15, sp('dark_oak_planks')) if False else None
    m.fill(2, 10, 2, 19, 10, 2, sp('dark_oak_planks')); m.fill(2, 10, 15, 19, 10, 15, sp('dark_oak_planks'))
    m.fill(2, 10, 2, 2, 10, 15, sp('dark_oak_planks')); m.fill(19, 10, 2, 19, 10, 15, sp('dark_oak_planks'))
    gable(m, 2, 2, 19, 15, 11, 'brick_stairs', sp('white_concrete'))
    m.put(10, 17, 2, sp('white_concrete')) if False else None
    # 階段: x 3..4, k=1..5 → z=15-k（14..10）、屋根裏へは行かない
    for k in range(1, 6):
        z = 15 - k
        for x in (3, 4):
            m.put(x, k, z, sp('oak_stairs', facing='north', half='bottom', shape='straight'))
            if k > 1: m.fill(x, 1, z, x, k - 1, z, sp('oak_planks'))
    for z in range(11, 15):
        for x in (3, 4):
            if m.get(x, 5, z) != AIR: m.put(x, 5, z, AIR)
    for z in range(11, 15):
        m.put(5, 6, z, sp('spruce_fence', north=True, south=True)) if False else None
    for x in (3, 4):
        pass
    m.fill(5, 6, 11, 5, 6, 14, sp('spruce_fence', north=True, south=True))
    m.fill(3, 6, 15, 4, 6, 15, AIR) if False else None
    # ---- 1階 ----
    # 間仕切り: x=10（リビング | 撮影部屋）、z=12（撮影部屋の南）
    for y in range(1, 5):
        for z in range(3, 12):
            m.put(10, y, z, sp('white_concrete'))
        for x in range(10, 19):
            m.put(x, y, 12, sp('white_concrete'))
    m.clear(10, 1, 6, 10, 3, 7)                              # リビングとの出入口
    m.clear(13, 1, 12, 14, 3, 12)                            # 玄関ホールとの出入口
    for (x, y) in [(10, 4), (11, 4)]: pass
    # リビング: x 3..9, z 3..14
    m.fill(3, 0, 3, 9, 0, 14, sp('birch_planks'))
    m.fill(5, 0, 5, 9, 0, 10, sp('light_blue_wool'))
    m.fill(5, 1, 3, 8, 3, 3, sp('black_concrete')); m.fill(6, 2, 3, 7, 2, 3, sp('cyan_stained_glass'))     # テレビ
    m.fill(5, 1, 4, 8, 1, 4, sp('smooth_quartz'))
    for x in (5, 6, 7):
        m.put(x, 1, 8, P('sofa', facing='north'))
    m.put(8, 1, 8, P('sofa', facing='west')) if False else None
    m.put(4, 1, 8, P('sofa', facing='east')); m.put(8, 1, 8, P('sofa', facing='west'))
    m.fill(5, 1, 6, 7, 1, 6, sp('spruce_slab', type='top'))
    m.put(9, 1, 4, sp('potted_fern')); m.put(3, 1, 4, sp('potted_azalea_bush'))
    for z in range(3, 7): m.put(3, 1, z, sp('bookshelf')); m.put(3, 2, z, sp('bookshelf'))
    # ダイニング（南東寄り）: x 6..9, z 11..13
    m.fill(7, 1, 12, 8, 1, 12, sp('spruce_slab', type='top'))
    m.put(6, 1, 12, P('chair', facing='east')); m.put(9, 1, 12, P('chair', facing='west'))
    m.put(7, 1, 11, P('chair', facing='south')); m.put(8, 1, 11, P('chair', facing='south')) if False else None
    m.put(7, 1, 13, P('chair', facing='north')); m.put(8, 1, 13, P('chair', facing='north'))
    # 玄関ホール z 13..14 x 11..18、下駄箱
    m.fill(11, 0, 13, 18, 0, 14, sp('stone_bricks'))
    m.fill(ax + 1, 0, 13, ax + 3, 0, 14, sp('stone_bricks'))
    for x in range(15, 19):
        m.put(x, 1, 14, sp('chiseled_bookshelf', facing='north')); m.put(x, 2, 14, sp('chiseled_bookshelf', facing='north'))
    m.put(11, 1, 14, sp('potted_fern'))
    # 撮影部屋: x 11..18, z 3..11
    m.fill(11, 0, 3, 18, 0, 11, sp('gray_concrete'))
    m.fill(12, 0, 5, 17, 0, 10, sp('black_wool'))
    # 壁の吸音材風の模様（北・東・西）
    foam = [sp('black_wool'), sp('gray_wool'), sp('light_gray_wool')]
    for x in range(11, 19):
        for y in range(1, 5):
            m.put(x, y, 3, foam[(x + y * 2) % 3])
    for z in range(4, 12):
        for y in range(1, 5):
            m.put(18, y, z, foam[(z * 2 + y) % 3])
            if z not in (6, 7): m.put(11, y, z, foam[(z + y) % 3])
    # グリーンバック（東の壁の一部）
    m.fill(18, 1, 6, 18, 4, 8, sp('lime_concrete'))
    # 机＋アップロードPC（facing=使う人が立つ側＝南）、椅子（北向き）
    for x in (13, 14, 15):
        m.put(x, 1, 4, P('office_desk', facing='south'))
    m.put(14, 2, 4, P('upload_pc', facing='south'))
    m.put(13, 2, 4, sp('lantern')) if False else None
    m.put(15, 2, 4, sp('potted_cornflower'))
    m.put(14, 1, 5, P('office_chair', facing='north'))
    m.put(13, 1, 5, P('chair', facing='north')) if False else None
    # リングライト（3×3の輪＋三脚）。使う人（机）に向けて北向きの面
    for (cx) in (12, 16):
        for dx in (-1, 0, 1):
            for dy in (0, 1, 2):
                if dx == 0 and dy == 1: m.put(cx + dx, 3 + dy, 9, sp('black_concrete')); continue
                m.put(cx + dx, 3 + dy, 9, sp('sea_lantern'))
        m.fill(cx, 1, 9, cx, 2, 9, sp('iron_bars')); m.put(cx - 1, 1, 9, sp('light_gray_concrete')); m.put(cx + 1, 1, 9, sp('light_gray_concrete'))
    # カメラ三脚＆撮影用の台
    m.fill(14, 1, 10, 14, 2, 10, sp('iron_bars')); m.put(14, 3, 10, sp('black_concrete'))
    m.fill(17, 1, 4, 17, 1, 5, sp('spruce_slab', type='top')); m.put(17, 2, 4, sp('potted_fern'))
    # ネオン看板
    m.fill(12, 3, 3, 16, 3, 3, sp('pearlescent_froglight', axis='y')) if False else None
    for x in (12, 14, 16): m.put(x, 4, 3, sp('pearlescent_froglight', axis='y'))
    m.put(12, 4, 4, sp('sea_lantern')) if False else None
    # 照明（天井）
    for (x, z) in [(6, 5), (6, 11), (14, 7), (16, 11), (14, 13), (7, 13)]:
        m.put(x, 4, z, sp('sea_lantern'))
    # ---- 2階 ----
    # 寝室 x 3..10 / z 3..14（東の区画は納戸＋ゲーム机）、仕切り x=11
    for y in range(6, 10):
        for z in range(3, 15):
            m.put(11, y, z, sp('white_concrete'))
    m.clear(11, 6, 8, 11, 8, 9)
    m.fill(3, 5, 3, 10, 5, 14, sp('spruce_planks'))
    for z in range(11, 15):                                   # 階段の吹き抜けは床を張らない
        for x in (3, 4):
            m.put(x, 5, z, AIR)
    m.fill(5, 5, 3, 9, 5, 9, sp('blue_wool'))
    m.put(6, 6, 4, sp('blue_bed', facing='south', part='head', occupied=False))
    m.put(6, 6, 3, sp('blue_bed', facing='south', part='foot', occupied=False)) if False else None
    m.put(7, 6, 4, sp('blue_bed', facing='south', part='head', occupied=False)); m.put(7, 6, 3, sp('blue_bed', facing='south', part='foot', occupied=False))
    m.put(6, 6, 3, sp('blue_bed', facing='south', part='foot', occupied=False))
    m.put(5, 6, 3, sp('spruce_slab', type='bottom')); m.put(8, 6, 3, sp('spruce_slab', type='bottom'))
    m.put(5, 7, 3, sp('lantern')); m.put(8, 7, 3, sp('lantern'))
    for z in range(9, 15):                       # クローゼット
        for y in (6, 7, 8): m.put(10, y, z, sp('dark_oak_planks') if (z + y) % 2 else sp('spruce_planks'))
    m.put(9, 6, 13, sp('potted_azalea_bush'))
    # 東: ゲーム机コーナー
    m.fill(12, 5, 3, 18, 5, 14, sp('light_gray_wool'))
    for x in (13, 14, 15):
        m.put(x, 6, 4, P('office_desk', facing='south'))
    m.put(14, 6 + 1, 4, sp('black_concrete')); m.put(14, 8, 4, sp('cyan_stained_glass'))
    m.put(14, 6, 5, P('office_chair', facing='north'))
    for x in range(12, 18): m.put(x, 6, 13, P('sofa', facing='north'))
    for (x, z) in [(6, 6), (14, 9)]:
        m.put(x, 9, z, sp('sea_lantern'))
    # ---- NPC なし。立ち位置 ----
    m.exit(ax, 1, 21)
    m.spawn(14, 1, 8)
    return m


def plain_house(name, wall, plinth, roof, trim, flower=True):
    """隣の普通の家（18×18）。1階建て＋切妻屋根。中にソファ・卓・ベッドを少し。"""
    m = Map(name, 18, 14, 18)
    ax = 9
    m.anchor = (ax, 1, 17)
    m.fill(0, 0, 0, 17, 0, 17, sp('grass_block'))
    m.fill(0, 0, 16, 17, 0, 17, sp('stone_bricks'))
    garden(m, ax, 12, 15, 18, flowers=flower)
    mailbox(m, 15, 14)
    tree(m, 2, 14, 3)
    m.fill(2, 0, 2, 15, 0, 11, sp('oak_planks'))
    house_shell(m, 2, 2, 15, 11, 5, ax, wall, plinth, roof, trim)
    gable(m, 2, 2, 15, 11, 6, roof, wall)
    m.fill(2, 5, 2, 15, 5, 11, trim)
    m.fill(3, 5, 3, 14, 5, 10, sp('smooth_quartz'))
    m.fill(3, 0, 3, 14, 0, 10, sp('birch_planks'))
    for x in (4, 5, 6):
        m.put(x, 1, 6, P('sofa', facing='north'))
    m.fill(4, 1, 4, 6, 1, 4, sp('black_concrete')); m.fill(4, 1, 3, 6, 3, 3, sp('black_concrete')) if False else None
    m.fill(10, 1, 4, 11, 1, 4, sp('spruce_slab', type='top'))
    m.put(9, 1, 4, P('chair', facing='east')); m.put(12, 1, 4, P('chair', facing='west'))
    m.put(10, 1, 5, P('chair', facing='north')); m.put(11, 1, 5, P('chair', facing='north'))
    m.put(14, 1, 9, sp('red_bed', facing='north', part='foot', occupied=False)); m.put(14, 1, 8, sp('red_bed', facing='north', part='head', occupied=False))
    m.put(3, 1, 9, sp('potted_fern')); m.put(8, 1, 9, sp('potted_cornflower'))
    for x in (4, 5): m.put(x, 5, 6, sp('sea_lantern'))
    m.put(11, 5, 7, sp('sea_lantern'))
    m.exit(ax, 1, 17); m.spawn(ax, 1, 9)
    return m


HOUSES = [
    ('house1', ('light_gray_concrete', 'stone_bricks', 'brick_stairs', 'dark_oak_planks')),
    ('house2', ('yellow_concrete', 'stone_bricks', 'spruce_stairs', 'spruce_planks')),
    ('house3', ('light_blue_concrete', 'stone_bricks', 'dark_prismarine_stairs', 'dark_oak_planks')),
]


def houses():
    out = []
    for name, (w, p, r, t) in HOUSES:
        out.append((name, lambda name=name, w=w, p=p, r=r, t=t: plain_house(name, sp(w), sp(p), r, sp(t))))
    return out


BUILDERS = [('home', home)] + houses()
