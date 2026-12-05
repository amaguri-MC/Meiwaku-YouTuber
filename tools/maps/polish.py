"""作り込み（第3弾）: 完成した Map に外装・内装の細かい部品を足す。
通路（幅2以上）とカートの走る通路はふさがない: 足すのは壁沿い・天井・床の材質替え・薄いトラップドア等。"""
from lib import *

FL = ['poppy', 'dandelion', 'azure_bluet', 'blue_orchid', 'allium', 'oxeye_daisy', 'cornflower', 'pink_tulip']


def nm(b):
    return b.split('[')[0].replace('minecraft:', '')


def glassy(b):
    n = nm(b)
    return 'glass' in n


def walk_ok(m, x, z, yf=0):
    return m.get(x, yf, z) != AIR and m.get(x, yf + 1, z) == AIR and m.get(x, yf + 2, z) == AIR and 'water' not in m.get(x, yf, z)


def free(m, x, y, z, h=1):
    return all(m.get(x, y + i, z) == AIR for i in range(h)) and m.get(x, y - 1, z) != AIR


# ---------------------------------------------------------------- 設定
# shell=(x0,z0,x1,z1) 外壁 / door=(d0,d1) 南壁の入口 / doorh 入口の高さ / roof 屋根の天井層 y
# ceil=[(y,{ベース})] / floors=[(y,{ベース})] / walk=(b1,b2,s) 通路の床 / occ=売り場・置き物の下の床
# awn=(階段A,階段B,y) / quoin=(A,B) / plinth / trim=トラップドア材 / zone=吊り看板の色 / posters / tank
CFG = {
    'mall': dict(shell=(2, 2, 93, 69), door=(42, 53), doorh=5, roof=13, ceil=[(6, {'white_concrete'}), (13, {'stone_bricks'})],
                 floors=[(0, {'smooth_quartz', 'polished_diorite'}), (7, {'smooth_stone'})],
                 walk=('smooth_quartz', 'polished_diorite', 2), occ='red_concrete', walk2=('smooth_quartz', 'light_gray_concrete', 2),
                 awn=('red_nether_brick_stairs', 'quartz_stairs', 5), quoin=('red_concrete', 'white_concrete'), plinth='stone_bricks',
                 trim='birch_trapdoor', grid='light_gray_concrete', light='sea_lantern',
                 zone=['red', 'orange', 'yellow', 'lime', 'light_blue'], poster=('crimson', 'warped'), tank=True, ac=False, wc=True),
    'furniture': dict(shell=(2, 2, 69, 53), door=(30, 41), doorh=5, roof=9, ceil=[(9, {'smooth_stone'})], floors=[(0, {'light_gray_concrete'})],
                      walk=('oak_planks', 'birch_planks', 2), occ='light_gray_concrete',
                      awn=('birch_stairs', 'oak_stairs', 5), quoin=('oak_log', 'yellow_concrete'), plinth='oak_planks',
                      trim='oak_trapdoor', grid='stone_bricks', light='glowstone',
                      zone=['yellow', 'orange', 'lime', 'light_blue', 'brown'], poster=('jungle', 'oak'), tank=True, ac=True, wc=True),
    'office': dict(shell=(2, 2, 53, 37), door=(22, 33), doorh=5, roof=7, ceil=[(6, {'smooth_quartz'})], floors=[(0, {'light_gray_wool'})],
                   walk=('gray_wool', 'light_gray_wool', 2), occ='blue_wool',
                   awn=('stone_brick_stairs', 'andesite_stairs', 5), quoin=('gray_concrete', 'light_gray_concrete'), plinth='gray_concrete',
                   trim='iron_trapdoor', grid='light_gray_concrete', light='sea_lantern',
                   zone=['blue', 'light_blue', 'cyan', 'gray', 'blue'], poster=('warped', 'dark_oak'), tank=True, ac=True, wc=True),
    'staffroom': dict(shell=(1, 1, 46, 32), door=(18, 29), doorh=5, roof=7, ceil=[(6, {'smooth_quartz'})], floors=[(0, {'oak_planks', 'light_gray_terracotta'})],
                      walk=('oak_planks', 'spruce_planks', 1), occ='dark_oak_planks',
                      awn=('spruce_stairs', 'green_concrete_powder', 5), quoin=('green_concrete', 'white_concrete'), plinth='stone_bricks',
                      trim='spruce_trapdoor', grid='light_gray_concrete', light='sea_lantern',
                      zone=['green', 'lime', 'white', 'green'], poster=('warped', 'birch'), tank=False, ac=True, wc=True),
    'convenience': dict(shell=(2, 2, 25, 19), door=(10, 17), doorh=4, roof=11, ceil=[(5, {'smooth_quartz'})], floors=[(0, {'smooth_quartz', 'light_gray_concrete'})],
                        walk=('smooth_quartz', 'white_concrete', 1), occ='light_gray_concrete',
                        awn=('dark_prismarine_stairs', 'quartz_stairs', 4), quoin=('blue_concrete', 'white_concrete'), plinth='stone_bricks',
                        trim='iron_trapdoor', grid='light_gray_concrete', light='sea_lantern',
                        zone=['lime', 'blue', 'white'], poster=('warped', 'crimson'), tank=False, ac=True, wc=True, gum=True),
    'family_restaurant': dict(shell=(2, 2, 37, 25), door=(16, 23), doorh=4, roof=6, ceil=[(6, {'smooth_quartz'})], floors=[(0, None)],
                              walk=('spruce_planks', 'oak_planks', 2), occ='dark_oak_planks',
                              awn=('red_nether_brick_stairs', 'quartz_stairs', 4), quoin=('red_concrete', 'white_concrete'), plinth='bricks',
                              trim='spruce_trapdoor', grid='light_gray_concrete', light='glowstone',
                              zone=['red', 'orange', 'yellow'], poster=('crimson', 'warped'), tank=False, ac=True, wc=True, gum=True),
    'library': dict(shell=(2, 2, 45, 33), door=(20, 27), doorh=5, roof=7, ceil=[(7, {'smooth_quartz'})], floors=[(0, None)],
                    walk=('spruce_planks', 'dark_oak_planks', 1), occ='dark_oak_planks',
                    awn=('dark_oak_stairs', 'spruce_stairs', 5), quoin=('brown_concrete', 'white_concrete'), plinth='dark_oak_planks',
                    trim='dark_oak_trapdoor', grid='brown_concrete', light='lantern_none',
                    zone=['brown', 'green', 'brown'], poster=('crimson', 'jungle'), tank=False, ac=True, wc=True),
    'school': dict(shell=(2, 2, 39, 24), door=(15, 22), doorh=6, roof=8, ceil=[(8, {'smooth_quartz'})], floors=[(0, None)],
                   walk=None, occ=None,
                   awn=('green_concrete_powder', 'stone_brick_stairs', 6), quoin=('green_concrete', 'white_concrete'), plinth='stone_bricks',
                   trim='spruce_trapdoor', grid='light_gray_concrete', light='sea_lantern',
                   zone=['green', 'yellow'], poster=('warped', 'birch'), tank=True, ac=True, wc=False),
    'arcade': dict(shell=(2, 2, 33, 25), door=(14, 21), doorh=5, roof=7, ceil=[(7, {'black_concrete'})], floors=[(0, None)],
                   walk=('black_concrete', 'gray_concrete', 1), occ='black_concrete',
                   awn=('purple_concrete_powder', 'blackstone_stairs', 5), quoin=('magenta_concrete', 'black_concrete'), plinth='polished_blackstone',
                   trim='crimson_trapdoor', grid='purple_concrete', light='sea_lantern',
                   zone=['magenta', 'cyan', 'yellow', 'lime'], poster=('crimson', 'warped'), tank=False, ac=True, wc=False, neon=True),
    'cinema': dict(shell=(2, 2, 37, 29), door=(16, 23), doorh=8, roof=10, ceil=[(10, {'black_concrete'})], floors=[(0, None)],
                   walk=('red_concrete', 'red_nether_bricks', 1), occ='black_concrete',
                   awn=('red_nether_brick_stairs', 'nether_brick_stairs', 6), quoin=('red_concrete', 'black_concrete'), plinth='red_nether_bricks',
                   trim='crimson_trapdoor', grid='red_nether_bricks', light='sea_lantern',
                   zone=['red', 'yellow', 'red'], poster=('crimson', 'dark_oak'), tank=False, ac=True, wc=True),
}


# ---------------------------------------------------------------- 外装
def corner_quoins(m, c):
    x0, z0, x1, z1 = c['shell']
    top = c['roof'] + 1
    a, b = c['quoin']
    for (x, z) in [(x0, z0), (x1, z0), (x0, z1), (x1, z1)]:
        for y in range(1, top + 1):
            if m.get(x, y, z) != AIR and not glassy(m.get(x, y, z)):
                m.put(x, y, z, sp(a) if y % 2 == 0 else sp(b))


def plinth(m, c):
    x0, z0, x1, z1 = c['shell']
    d0, d1 = c['door']
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not (x in (x0, x1) or z in (z0, z1)):
                continue
            b = m.get(x, 1, z)
            if b == AIR or glassy(b) or 'quartz_pillar' in b or b.startswith('meiwaku') or 'door' in nm(b):
                continue
            m.put(x, 1, z, sp(c['plinth']))


def sills(m, c):
    """窓の下に出っ張り（北・東・西面）。"""
    x0, z0, x1, z1 = c['shell']
    for x in range(x0 + 1, x1):
        for (z, dz) in ((z0, -1),):
            for y in range(2, 6):
                if glassy(m.get(x, y, z)) and not glassy(m.get(x, y - 1, z)) and m.get(x, y, z + dz) == AIR:
                    m.put(x, y, z + dz, sp('stone_brick_slab', type='bottom'))
    for z in range(z0 + 1, z1):
        for (x, dx) in ((x0, -1), (x1, 1)):
            for y in range(2, 6):
                if glassy(m.get(x, y, z)) and not glassy(m.get(x, y - 1, z)) and m.get(x + dx, y, z) == AIR:
                    m.put(x + dx, y, z, sp('stone_brick_slab', type='bottom'))


def awning(m, c):
    x0, z0, x1, z1 = c['shell']
    d0, d1 = c['door']
    a, b, y = c['awn']
    for x in range(x0 + 1, x1):
        if d0 - 2 <= x <= d1 + 2:
            continue
        if m.get(x, y, z1 + 1) != AIR or z1 + 1 >= m.D or m.get(x, y - 1, z1 + 1) != AIR:
            continue
        n = a if (x // 2) % 2 == 0 else b
        if n.endswith('_stairs'):
            m.put(x, y, z1 + 1, sp(n, facing='north', half='bottom', shape='straight'))
        else:
            m.put(x, y, z1 + 1, sp(n))


def vestibule(m, c):
    """入口の風除室（ひさし＋左右のガラス。正面は開けたまま）。"""
    x0, z0, x1, z1 = c['shell']
    d0, d1 = c['door']
    ry = min(c['doorh'], 4) + 1
    depth = min(2, m.D - 1 - z1)
    for k in range(1, depth + 1):
        z = z1 + k
        for x in (d0 - 1, d1 + 1):
            for y in range(1, ry):
                m.put(x, y, z, sp('light_blue_stained_glass'))
        for x in range(d0 - 1, d1 + 2):
            if 'slab' not in m.get(x, ry + 1, z):             # もとの庇がすぐ上にあれば二重にしない
                m.put(x, ry, z, sp('smooth_quartz_slab', type='bottom'))
    m.put(d0 - 1, ry, z1 + depth, sp('lantern', hanging=True)) if False else None
    m.put(d0, ry - 1, z1 + depth, sp('lantern', hanging=True)) if False else None
    m.put((d0 + d1) // 2, ry - 1, z1 + 1, sp('sea_lantern'))
    m.put((d0 + d1) // 2 + 1, ry - 1, z1 + 1, sp('sea_lantern'))


def rooftop(m, c):
    x0, z0, x1, z1 = c['shell']
    y = c['roof']
    def deck(x, z):
        b = m.get(x, y, z)
        return b != AIR and not glassy(b) and m.get(x, y + 1, z) == AIR
    R = random.Random(m.name + 'roof')
    done = 0
    if c.get('ac'):
        tries = 0
        n = 0
        while n < 4 and tries < 200:
            tries += 1
            x = R.randrange(x0 + 3, x1 - 4); z = R.randrange(z0 + 3, z1 - 8) if z1 - z0 > 14 else R.randrange(z0 + 2, z1 - 3)
            if all(deck(x + i, z + j) for i in range(3) for j in range(2)):
                for i in range(3):
                    for j in range(2):
                        m.put(x + i, y + 1, z + j, sp('iron_block'))
                        m.put(x + i, y + 2, z + j, sp('iron_trapdoor', facing='north', half='bottom', open=False))
                m.put(x + 1, y + 2, z, sp('iron_bars')); m.put(x + 1, y + 2, z + 1, sp('iron_bars'))
                n += 1
        done = n
    if c.get('tank'):
        for _ in range(200):
            x = R.randrange(x1 - 8, x1 - 3); z = R.randrange(z0 + 3, z0 + 8)
            if all(deck(x + i, z + j) for i in range(3) for j in range(3)):
                for (i, j) in [(0, 0), (2, 0), (0, 2), (2, 2)]:
                    m.put(x + i, y + 1, z + j, sp('stone_brick_wall'))
                for i in range(3):
                    for j in range(3):
                        if (i, j) not in [(0, 0), (2, 0), (0, 2), (2, 2)] or True:
                            m.put(x + i, y + 2, z + j, sp('light_gray_concrete'))
                            m.put(x + i, y + 3, z + j, sp('white_concrete'))
                m.put(x + 1, y + 4, z + 1, sp('iron_trapdoor', facing='north', half='bottom', open=False))
                m.put(x + 1, y + 5, z + 1, sp('lightning_rod', facing='up'))
                break
    # フェンス（パラペットの上）
    top = y + 1
    for x in range(x0, x1 + 1):
        for z in (z0, z1):
            if m.get(x, top, z) != AIR and m.get(x, top + 1, z) == AIR and (x - x0) % 2 == 0:
                m.put(x, top + 1, z, sp('iron_bars'))
    for z in range(z0, z1 + 1):
        for x in (x0, x1):
            if m.get(x, top, z) != AIR and m.get(x, top + 1, z) == AIR and (z - z0) % 2 == 0:
                m.put(x, top + 1, z, sp('iron_bars'))


def outdoor_props(m, c):
    """入口脇の植え込み・自販機・駐輪場（壁ぎわ。入口の幅は空ける）。"""
    x0, z0, x1, z1 = c['shell']
    d0, d1 = c['door']
    z = z1 + 1
    if z >= m.D:
        return
    def ok(x, w=1, h=1):
        return all(0 < x + i < m.W - 1 and free(m, x + i, 1, z, h) for i in range(w))
    # 植え込み（左）
    px = d0 - 6
    if ok(px, 3):
        for i in range(3):
            m.put(px + i, 1, z, sp('dark_oak_planks')); m.put(px + i, 2, z, sp('flowering_azalea_leaves', persistent=True, distance=7))
    # 自販機（右、2台）
    vx = d1 + 3
    if ok(vx, 2, 3):
        for i, col in enumerate(('red_concrete', 'blue_concrete')):
            m.put(vx + i, 1, z, sp(col)); m.put(vx + i, 2, z, sp('light_blue_stained_glass')); m.put(vx + i, 3, z, sp('white_concrete'))
        m.put(vx + 2, 1, z, sp('cauldron')) if ok(vx + 2) else None
    # 駐輪場
    bx = d0 - 12
    if ok(bx, 4):
        for i in range(4):
            m.put(bx + i, 1, z, sp('iron_bars'))
            m.put(bx + i, 1, z + 1, sp('stone_button', face='floor', facing='north')) if free(m, bx + i, 1, z + 1) and False else None
        m.fill(bx, 0, z, bx + 3, 0, z, sp('smooth_stone')) if m.get(bx, 0, z) != AIR else None


# ---------------------------------------------------------------- 内装
def floor_pattern(m, c):
    x0, z0, x1, z1 = c['shell']
    walk = c.get('walk')
    if not walk:
        return
    b1, b2, s = walk
    for (yf, bases) in c['floors']:
        w1, w2 = (c.get('walk2') or walk)[:2] if yf > 0 else (b1, b2)
        for x in range(x0 + 1, x1):
            for z in range(z0 + 1, z1):
                cur = m.get(x, yf, z)
                if cur == AIR:
                    continue
                if bases is not None and nm(cur) not in bases:
                    continue
                if bases is None and nm(cur) in ('water', 'grass_block'):
                    continue
                if bases is None and ('wool' in nm(cur) and False):
                    continue
                if walk_ok(m, x, z, yf):
                    m.put(x, yf, z, sp(w1) if ((x // s) + (z // s)) % 2 == 0 else sp(w2))
                elif c.get('occ') and m.get(x, yf + 1, z) != AIR:
                    m.put(x, yf, z, sp(c['occ']))


def ceiling(m, c):
    x0, z0, x1, z1 = c['shell']
    lt = c['light']
    for (yc, bases) in c['ceil']:
        for x in range(x0 + 1, x1):
            for z in range(z0 + 1, z1):
                cur = m.get(x, yc, z)
                if cur == AIR or nm(cur) not in bases:
                    continue
                if x % 4 == 0 or z % 4 == 0:
                    m.put(x, yc, z, sp(c['grid']))
                if lt != 'lantern_none' and z % 8 == 4 and 1 <= x % 6 <= 3 and 'stone_bricks' not in nm(cur):
                    m.put(x, yc, z, sp(lt))
                if x % 8 == 6 and z % 8 == 0 and yc - 1 >= 4 and m.get(x, yc - 1, z) == AIR and 'stone_bricks' not in nm(cur):
                    m.put(x, yc - 1, z, sp('iron_trapdoor', facing='north', half='top', open=False))


def baseboard(m, c):
    """巾木: 壁ぎわの床を色違いの材で縁取る（トラップドアは使わない。入口の柵に見えるため）。"""
    x0, z0, x1, z1 = c['shell']
    edge = sp(c.get('edge') or c.get('plinth') or 'stone_bricks')
    cells = [(x, z0 + 1) for x in range(x0 + 1, x1)] + [(x, z1 - 1) for x in range(x0 + 1, x1)] + \
            [(x0 + 1, z) for z in range(z0 + 1, z1)] + [(x1 - 1, z) for z in range(z0 + 1, z1)]
    for (x, z) in cells:
        b = m.get(x, 0, z)
        if b != AIR and 'water' not in b and not b.startswith('meiwaku') and 'grass' not in b:
            m.put(x, 0, z, edge)


def posters(m, c):
    """額縁風のポスター（トラップドア3×2）。壁の内側に薄く貼る。"""
    x0, z0, x1, z1 = c['shell']
    d0, d1 = c['door']
    a, b = c['poster']
    R = random.Random(m.name + 'poster')
    walls = []
    for x in range(x0 + 3, x1 - 4, 11):
        walls.append(((x, z0 + 1), (1, 0), 'south'))
    for x in range(x0 + 3, x1 - 4, 13):
        if not (d0 - 4 <= x <= d1 + 2):
            walls.append(((x, z1 - 1), (1, 0), 'north'))
    for z in range(z0 + 4, z1 - 4, 12):
        walls.append(((x0 + 1, z), (0, 1), 'east')); walls.append(((x1 - 1, z), (0, 1), 'west'))
    for (px, pz), (dx, dz), fc in walls:
        cells = [(px + dx * i, pz + dz * i) for i in range(3)]
        # 手前に3マス以上の空きがあること（通路をふさがない）
        if not all(m.get(cx, y, cz) == AIR for (cx, cz) in cells for y in (2, 3)):
            continue
        wd = OPP[fc]
        if not all(m.get(cx + VEC[wd][0], 2, cz + VEC[wd][1]) != AIR for (cx, cz) in cells):
            continue
        for i, (cx, cz) in enumerate(cells):
            for j, y in enumerate((2, 3)):
                m.put(cx, y, cz, sp((a if (i + j) % 2 == 0 else b) + '_trapdoor', facing=fc, half='bottom', open=True))


def hanging_signs(m, c):
    x0, z0, x1, z1 = c['shell']
    zone = c['zone']
    for (yc, bases) in c['ceil'][:1]:
        yy = yc - 2
        n = 0
        for z in range(z0 + 6, z1 - 3, 9):
            for x in range(x0 + 6, x1 - 6, 12):
                cells = [(x + i, z) for i in range(3)]
                if not all(m.get(cx, yy, cz) == AIR and m.get(cx, yy + 1, cz) == AIR and m.get(cx, yc, cz) != AIR for (cx, cz) in cells):
                    continue
                col = zone[n % len(zone)]
                n += 1
                for (cx, cz) in cells:
                    m.put(cx, yy, cz, sp(col + '_concrete'))
                m.put(x, yy + 1, z, sp('chain', axis='y')); m.put(x + 2, yy + 1, z, sp('chain', axis='y'))


def gum_shelf(m, c):
    for y in range(m.H):
        for z in range(m.D):
            for x in range(m.W):
                b = m.get(x, y, z)
                if b.startswith('meiwaku:cash_register'):
                    f = b.split('facing=')[1].split(',')[0].rstrip(']')
                    for (dx, dz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        nb = m.get(x + dx, y, z + dz)
                        if nb != AIR and not nb.startswith('meiwaku') and m.get(x + dx, y + 1, z + dz) == AIR and (dx, dz) in ((1, 0), (-1, 0)):
                            m.put(x + dx, y + 1, z + dz, P('product_shelf', facing=f, product='snack'))
                            break


def corners(m, c):
    """観葉植物・ゴミ箱・消火器・非常口の緑ランプ。"""
    x0, z0, x1, z1 = c['shell']
    d0, d1 = c['door']
    plants = ['potted_fern', 'potted_azalea_bush', 'potted_bamboo']
    spots = [(d0, z1 - 1), (d1, z1 - 1), (x0 + 1, z0 + 1), (x1 - 1, z0 + 1)]
    for i, (x, z) in enumerate(spots):
        if free(m, x, 1, z):
            m.put(x, 1, z, sp(plants[i % 3]))
    for (x, z) in [(d0 + 1, z1 - 1), (d1 - 1, z1 - 1)]:
        if free(m, x, 1, z):
            m.put(x, 1, z, sp('cauldron'))
    for (x, z) in [(x0 + 1, z1 - 1), (x1 - 1, z1 - 1), (x1 - 1, z0 + 6)]:
        if free(m, x, 1, z):
            m.put(x, 1, z, sp('red_candle', candles=1, lit=False))
    ty = c['doorh'] + 1
    for x in (d0 + 1, d1 - 1):
        if m.get(x, ty, z1) != AIR:
            m.put(x, ty, z1, sp('verdant_froglight', axis='y'))
    # 非常口サインを内側にも
    for x in (d0 + 1, d1 - 1):
        if m.get(x, ty - 1, z1 - 1) == AIR and False:
            pass


def back_doors(m, c):
    """北壁の内側: 男子・女子トイレの入口と従業員用の扉。"""
    x0, z0, x1, z1 = c['shell']
    if not c.get('wc'):
        return
    items = [(x0 + 7, 'cyan', 'blue', 'oak_door'), (x0 + 11, 'pink', 'red', 'oak_door'), (x0 + 16, 'yellow', 'gray', 'iron_door')]
    for (x, plate, col, door) in items:
        if x >= x1 - 2:
            continue
        if not all(m.get(x, y, z0 + 1) == AIR for y in (1, 2, 3)) or not all(m.get(x + dx, 1, z0 + 1) == AIR for dx in (-1, 0, 1)):
            continue
        if any(m.get(x + dx, y, z0 + 1) != AIR for dx in (-1, 1) for y in (1, 2)) and False:
            continue
        for dx in (-1, 0, 1):
            for yy in (1, 2, 3, 4):
                if 'slab' in m.get(x + dx, yy, z0 - 1): m.put(x + dx, yy, z0 - 1, AIR)      # 窓台が扉の前をふさがないように
        m.put(x, 1, z0, sp(door, facing='south', half='lower', hinge='left', open=False, powered=False))
        m.put(x, 2, z0, sp(door, facing='south', half='upper', hinge='left', open=False, powered=False))
        m.put(x, 3, z0, sp(plate + '_concrete'))
        m.put(x - 1, 3, z0, sp(col + '_concrete')); m.put(x + 1, 3, z0, sp(col + '_concrete'))
        m.put(x - 1, 1, z0, sp('light_gray_concrete')); m.put(x + 1, 1, z0, sp('light_gray_concrete'))
        m.put(x - 1, 2, z0, sp('light_gray_concrete')); m.put(x + 1, 2, z0, sp('light_gray_concrete'))


def neon(m, c):
    x0, z0, x1, z1 = c['shell']
    cols = ['magenta', 'cyan', 'lime', 'yellow']
    ty = c['roof'] - 1
    for x in range(x0 + 1, x1):
        if m.get(x, ty, z0 + 1) == AIR and m.get(x, ty + 1, z0 + 1) != AIR and x % 3 == 0:
            m.put(x, ty, z0 + 1, sp('sea_lantern')) if False else m.put(x, ty, z0 + 1, sp(cols[(x // 3) % 4] + '_stained_glass'))
    for z in range(z0 + 1, z1):
        for x in (x0 + 1, x1 - 1):
            if m.get(x, ty, z) == AIR and z % 3 == 0:
                m.put(x, ty, z, sp(cols[(z // 3) % 4] + '_stained_glass'))
    for x in range(x0 + 1, x1):                         # ネオンの帯（壁の中ほど）
        for z in (z0, z1):
            b = m.get(x, 4, z)
            if glassy(b):
                m.put(x, 4, z, sp(cols[(x // 2) % 4] + '_stained_glass'))


def extras(name, m):
    """外壁の無い舞台（駅・公園）の細かい飾り。立てる場所だけに置く。"""
    ax = m.anchor[0]
    R = random.Random(name + 'ex')
    if name == 'park':
        for z in range(8, m.D - 6, 8):                      # 参道の街灯
            for x in (ax - 3, ax + 3):
                if free(m, x, 1, z, 5) and m.get(x, 0, z) == 'minecraft:grass_block':
                    m.fill(x, 1, z, x, 4, z, sp('stone_brick_wall')); m.put(x, 5, z, sp('lantern'))
        for x in range(ax - 14, ax - 9):                    # 駐輪場
            if free(m, x, 1, m.D - 4):
                m.put(x, 1, m.D - 4, sp('iron_bars'))
        for x in range(ax + 9, ax + 14):                    # 入口脇の花壇
            for z in (m.D - 4, m.D - 5):
                if free(m, x, 1, z):
                    m.put(x, 1, z, sp(R.choice(FL)))
        for (x, z) in [(ax - 8, m.D - 6), (ax + 8, m.D - 6)]:  # 水飲み場
            if free(m, x, 1, z, 2):
                m.put(x, 1, z, sp('stone_brick_wall')); m.put(x, 2, z, sp('cauldron'))
    if name == 'station':
        z = m.D - 3
        for i, x in enumerate((ax - 16, ax - 15, ax + 14, ax + 15)):
            if free(m, x, 1, z, 3):
                m.put(x, 1, z, sp(('red', 'blue')[i % 2] + '_concrete')); m.put(x, 2, z, sp('light_blue_stained_glass')); m.put(x, 3, z, sp('white_concrete'))
        for x in (ax - 20, ax + 20):
            if free(m, x, 1, z):
                m.put(x, 1, z, sp('potted_fern'))
        for x in range(ax + 22, ax + 27):
            if free(m, x, 1, z):
                m.put(x, 1, z, sp('iron_bars'))


def eaves(m, c):
    """屋根のひさし: 壁の外側に1マス張り出す薄い帯（北・東・西。南は庇・看板があるので入口まわりを避ける）。"""
    x0, z0, x1, z1 = c['shell']
    y = c['roof']
    d0, d1 = c['door']
    for x in range(x0 - 1, x1 + 2):
        for z in (z0 - 1, z1 + 1):
            if z == z1 + 1 and (d0 - 2 <= x <= d1 + 2):
                continue
            if m.get(x, y, z) == AIR and m.get(x, y - 1, z) == AIR:
                m.put(x, y, z, sp('stone_brick_slab', type='bottom'))
    for z in range(z0, z1 + 1):
        for x in (x0 - 1, x1 + 1):
            if m.get(x, y, z) == AIR and m.get(x, y - 1, z) == AIR:
                m.put(x, y, z, sp('stone_brick_slab', type='bottom'))


HOUSES = {
    'home': dict(shell=(2, 2, 19, 15), edge='dark_oak_planks'),
    'house1': dict(shell=(2, 2, 15, 11), edge='dark_oak_planks'),
    'house2': dict(shell=(2, 2, 15, 11), edge='dark_oak_planks'),
    'house3': dict(shell=(2, 2, 15, 11), edge='dark_oak_planks'),
}


def fix_tall(m):
    """2段の meiwaku ブロック（ufo_catcher / auto_door）の上段（upper=true）を明示的に置く（MapBuilder の setBlock では自動で付かない）。"""
    for (i, (st, fb)) in enumerate(list(m.pal)):
        if not (st.startswith('meiwaku:ufo_catcher') or st.startswith('meiwaku:auto_door')) or 'upper=' in st:
            continue
        name = st.split('[')[0]
        props = {}
        if '[' in st:
            for kv in st[st.index('[') + 1:-1].split(','):
                k, _, v = kv.partition('=')
                props[k] = v
        props.setdefault('open' if 'auto_door' in name else 'crane', 'false' if 'auto_door' in name else '0')
        low = dict(props); low['upper'] = 'false'
        m.pal[i] = (sp(name, **low), fb)                  # 下段も upper=false などを明示（two_tall.md）
        props['upper'] = 'true'
        up = (sp(name, **props), fb)
        for y in range(m.H - 1):
            for z in range(m.D):
                for x in range(m.W):
                    if m.cells[(y * m.D + z) * m.W + x] == i and m.get(x, y + 1, z) == AIR:
                        m.put(x, y + 1, z, up)


def apply(name, m):
    if name in HOUSES:
        baseboard(m, HOUSES[name])
        return
    if name in ('station', 'park'):
        extras(name, m)
    c = CFG.get(name)
    if not c:
        return
    corner_quoins(m, c)
    plinth(m, c)
    sills(m, c)
    outdoor_props(m, c)
    awning(m, c)
    vestibule(m, c)
    rooftop(m, c)
    eaves(m, c)
    floor_pattern(m, c)
    ceiling(m, c)
    baseboard(m, c)
    posters(m, c)
    hanging_signs(m, c)
    if c.get('gum'):
        gum_shelf(m, c)
    corners(m, c)
    back_doors(m, c)
    if c.get('neon'):
        neon(m, c)
