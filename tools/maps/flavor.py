"""作り込み（第3弾の続き）: 場所らしさの部品。polish.apply のあとに呼ぶ。
どれも壁ぎわ・天井・床・空き地だけに置き、歩く幅（2以上）をふさがない。"""
from lib import *


def air(m, x, y, z):
    return m.get(x, y, z) == AIR


def put_if(m, x, y, z, b):
    if m.get(x, y, z) == AIR:
        m.put(x, y, z, b)
        return True
    return False


def area_free(m, x0, z0, x1, z1, h, ground=('grass_block',)):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if not (0 < x < m.W - 1 and 0 < z < m.D - 1):
                return False
            if m.get(x, 0, z).replace('minecraft:', '') not in ground:
                return False
            if any(m.get(x, y, z) != AIR for y in range(1, h + 1)):
                return False
    return True


def find_spot(m, w, d, h, cands, margin=1):
    for (x, z) in cands:
        if area_free(m, x - margin, z - margin, x + w - 1 + margin, z + d - 1 + margin, h):
            return (x, z)
    return None


def vending(m, x, y, z, color='red'):
    m.put(x, y, z, sp(color + '_concrete')); m.put(x, y + 1, z, sp('light_blue_stained_glass')); m.put(x, y + 2, z, sp('white_concrete'))


def locker(m, x, z, h=3, col='light_gray'):
    for y in range(1, h + 1):
        m.put(x, y, z, sp(col + '_concrete'))
    m.put(x, 2, z, sp('iron_trapdoor', facing='south', half='bottom', open=True)) if False else None


# ---------------------------------------------------------------- 学校（体育館）
def school(m):
    # 体育館の東壁（x=25）にスコアボード
    for z in range(10, 13):
        for y in (5, 6):
            m.put(25, y, z, sp('black_concrete'))
    m.put(25, 6, 10, sp('redstone_lamp')); m.put(25, 6, 12, sp('redstone_lamp')); m.put(25, 5, 11, sp('ochre_froglight', axis='y'))
    m.fill(25, 4, 10, 25, 4, 12, sp('iron_bars'))
    # 教室: 掃除用具入れ・学級目標・時間割・生徒用ロッカー
    for z in (11, 12):
        for y in (1, 2, 3):
            put_if(m, 26, y, z, sp('light_gray_concrete'))
        m.put(26, 2, z, sp('iron_trapdoor', facing='east', half='bottom', open=True))
    m.put(26, 4, 11, sp('yellow_concrete')); m.put(26, 4, 12, sp('yellow_concrete'))
    for x in range(29, 36):
        m.put(x, 5, 3, sp('orange_wool') if x % 2 else sp('yellow_wool'))               # 学級目標（黒板の上）
    for i, x in enumerate((27, 28)):
        for y in (2, 3):
            m.put(x, y, 2, sp('white_concrete'))                                        # 時間割（北壁）
        m.put(x, 3, 2, sp('light_blue_concrete') if i else sp('lime_concrete'))
    # 時間割は壁に貼る額縁
    for x in range(36, 39):
        m.put(x, 4, 2, sp('crimson_trapdoor', facing='south', half='bottom', open=True))
    # 体育館: 床のセンターサークル
    cx, cz = 14, 8
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if abs(dx) + abs(dz) in (3, 4) and m.get(cx + dx, 0, cz + dz) != AIR:
                m.put(cx + dx, 0, cz + dz, sp('white_concrete'))
    # 体育倉庫の入口（体育館の西壁）
    for z in range(5, 8):
        for y in (1, 2, 3):
            put_if(m, 3, y, z, sp('brown_terracotta'))
    m.put(3, 4, 5, sp('yellow_concrete')); m.put(3, 4, 7, sp('yellow_concrete'))


# ---------------------------------------------------------------- 映画館
def cinema(m):
    # 売店のポップコーン機（カウンターの上）と飲料ディスペンサー
    for x in (5, 17):
        m.put(x, 3, 24, sp('yellow_stained_glass')); m.put(x, 4, 24, sp('red_concrete'))
        m.put(x, 2, 24, sp('quartz_block'))
    for x in (12, 14):
        m.put(x, 3, 24, sp('light_blue_stained_glass')); m.put(x, 4, 24, sp('white_concrete'))
    # 映写室（ロビーの上、後方の壁ごし）: 窓＋箱＋脚
    for x in range(18, 24):
        for z in (20, 21):
            for y in (6, 7, 8):
                m.put(x, y, z, sp('black_concrete'))
    for x in (18, 23):
        m.fill(x, 1, 20, x, 5, 20, sp('black_concrete'))
    for x in range(19, 23):
        for y in (7, 8):
            m.put(x, y, 19, sp('gray_stained_glass'))                                   # 客席側から見える映写窓
    m.put(20, 7, 20, sp('dispenser', facing='north')); m.put(21, 7, 20, sp('dispenser', facing='north'))
    m.fill(19, 6, 19, 22, 6, 19, sp('red_concrete'))
    # ロビーの赤いカーペット（入口からまっすぐ）
    for z in range(20, 29):
        for x in range(19, 23):
            if m.get(x, 1, z) == AIR and m.get(x, 0, z) != AIR:
                m.put(x, 1, z, sp('red_carpet'))
    # ロビーのガラスのドリンクケース・ポスターの額
    for x in range(5, 11):
        put_if(m, x, 4, 20, sp('dark_oak_trapdoor', facing='south', half='bottom', open=True))
    # 客席の通路灯（左右の壁）
    for r in range(6):
        z = 8 + 2 * r
        m.put(5, r + 1, z, sp('sea_lantern')) if air(m, 5, r + 1, z) and False else None
        m.put(34, r, z - 0, sp('sea_lantern')) if False else None


# ---------------------------------------------------------------- ゲーセン
def arcade(m):
    # 両替機（東壁）
    for z in (20, 22):
        m.put(32, 1, z, sp('light_gray_concrete')); m.put(32, 2, z, sp('lime_stained_glass')); m.put(32, 3, z, sp('yellow_concrete'))
    # プリクラ風の箱（南東の角）
    x0, z0 = 27, 22
    for x in range(x0, x0 + 3):
        for z in range(z0, z0 + 3):
            if x in (x0, x0 + 2) or z in (z0, z0 + 2):
                for y in (1, 2, 3):
                    m.put(x, y, z, sp('pink_concrete') if (x + z + y) % 2 else sp('magenta_concrete'))
            m.put(x, 4, z, sp('white_concrete'))
    m.clear(x0 + 1, 1, z0, x0 + 1, 2, z0)
    m.put(x0 + 1, 3, z0, sp('pink_concrete'))
    m.put(x0 + 1, 1, z0 + 1, sp('sea_lantern'))
    # ダンスゲームの光る床
    cols = ['lime', 'magenta', 'cyan', 'yellow']
    for x in range(21, 28):
        for z in range(15, 18):
            m.put(x, 0, z, sp(cols[(x + z) % 4] + '_concrete'))
    # 景品カウンターの上の吊り看板
    for x in range(4, 14):
        m.put(x, 5, 24, sp('yellow_concrete') if x % 2 else sp('magenta_concrete'))
        m.put(x, 4, 24, sp('black_concrete'))
    # 奥の壁のネオン帯
    for x in range(4, 32):
        if air(m, x, 4, 3) and m.get(x, 3, 3) != AIR or m.get(x, 4, 3) == AIR:
            m.put(x, 4, 3, sp(cols[(x // 2) % 4] + '_stained_glass'))


# ---------------------------------------------------------------- 駅
def station(m):
    # ホームの点字ブロック（黄）と白線
    for x in range(80):
        m.put(x, 0, 13, sp('yellow_concrete')); m.put(x, 0, 14, sp('white_concrete'))
        m.put(x, 0, 7, sp('yellow_concrete')); m.put(x, 0, 6, sp('white_concrete'))
    # 時刻表（コンコースの壁）
    for x in range(24, 31):
        for y in range(2, 6):
            m.put(x, y, 17, sp('blue_concrete'))
    m.text('TIME', 25, 3, 17, sp('white_concrete'), 'S')
    for x in range(50, 57):
        for y in range(2, 6):
            m.put(x, y, 17, sp('blue_concrete'))
    m.text('MAP', 51, 3, 17, sp('white_concrete'), 'S')
    # 自販機（ホーム南の壁ぎわ）
    for x, c in ((52, 'red'), (53, 'blue'), (24, 'red'), (25, 'orange')):
        if all(air(m, x, y, 16) for y in (1, 2, 3)):
            vending(m, x, 1, 16, c)
    # 北ホームの自販機とごみ箱
    for x, c in ((52, 'blue'), (53, 'red')):
        if all(air(m, x, y, 3) for y in (1, 2, 3)):
            vending(m, x, 1, 3, c)
    for x in (30, 48, 58):
        put_if(m, x, 1, 16, sp('cauldron'))
    # 発車ベル（柱の飾り灯）
    for x in range(8, 76, 10):
        for z in (13, 16, 3, 7):
            if m.get(x, 6, z) != AIR and air(m, x, 5, z):
                m.put(x, 5, z, sp('redstone_lamp'))


# ---------------------------------------------------------------- 公園
def park(m):
    # 時計塔
    spot = find_spot(m, 3, 3, 10, [(44, 32), (8, 22), (44, 22), (10, 44), (36, 12), (18, 40)])
    if spot:
        x0, z0 = spot
        for x in range(x0, x0 + 3):
            for z in range(z0, z0 + 3):
                m.put(x, 1, z, sp('stone_bricks'))
        for y in range(2, 8):
            m.put(x0 + 1, y, z0 + 1, sp('stone_bricks'))
            for (dx, dz) in ((0, 0), (2, 0), (0, 2), (2, 2)):
                m.put(x0 + dx, y, z0 + dz, sp('stone_brick_wall')) if y < 5 else None
        for y in range(6, 9):
            for x in range(x0, x0 + 3):
                for z in range(z0, z0 + 3):
                    m.put(x, y, z, sp('white_concrete'))
        m.fill(x0 + 1, 7, z0 + 2, x0 + 1, 7, z0 + 2, sp('black_concrete'))
        for (dx, dz) in ((1, 3), (1, -1), (3, 1), (-1, 1)):
            m.put(x0 + dx, 7, z0 + dz, sp('black_concrete')) if air(m, x0 + dx, 7, z0 + dz) else None
        m.fill(x0, 9, z0, x0 + 2, 9, z0 + 2, sp('red_nether_bricks'))
        m.put(x0 + 1, 10, z0 + 1, sp('lightning_rod', facing='up'))
    # 公衆トイレ（東の端）
    spot = find_spot(m, 6, 5, 5, [(46, 6), (44, 46), (40, 44), (46, 30), (4, 44), (8, 28)], margin=0)
    if spot:
        x0, z0 = spot
        for x in range(x0, x0 + 6):
            for z in range(z0, z0 + 5):
                edge = x in (x0, x0 + 5) or z in (z0, z0 + 4)
                m.put(x, 0, z, sp('stone_bricks'))
                for y in (1, 2, 3):
                    if edge:
                        m.put(x, y, z, sp('white_concrete') if y > 1 else sp('stone_bricks'))
                m.put(x, 4, z, sp('smooth_quartz_slab', type='bottom'))
        m.clear(x0 + 1, 1, z0 + 4, x0 + 2, 2, z0 + 4); m.clear(x0 + 3, 1, z0 + 4, x0 + 4, 2, z0 + 4)
        m.put(x0 + 1, 3, z0 + 4, sp('blue_concrete')); m.put(x0 + 2, 3, z0 + 4, sp('blue_concrete'))
        m.put(x0 + 3, 3, z0 + 4, sp('red_concrete')); m.put(x0 + 4, 3, z0 + 4, sp('red_concrete'))
    # 自販機（入口の脇）
    for x, c in ((20, 'red'), (21, 'blue')):
        if area_free(m, x, 50, x, 50, 3):
            vending(m, x, 1, 50, c)
    # ベンチの後ろにごみ箱
    for y in range(1, 3):
        for x in range(m.W):
            for z in range(m.D):
                b = m.get(x, y, z)
                if b.startswith('meiwaku:chair') and 'facing=south' in b and air(m, x, y, z - 1) and m.get(x, 0, z - 1) != AIR:
                    put_if(m, x + 1, 1, z, sp('cauldron')) if air(m, x + 1, 1, z) and m.get(x + 1, 0, z) != AIR else None


# ---------------------------------------------------------------- そのほか
def convenience(m):
    for x in range(4, 8):                                            # 雑誌の立ち読み台の足元の床マット
        m.put(x, 0, 16, sp('blue_concrete'))
    m.put(24, 3, 12, sp('yellow_concrete')); m.put(24, 3, 13, sp('yellow_concrete'))
    m.put(3, 3, 12, sp('lime_concrete'))
    for z in (4, 5, 6):                                              # 窓の貼り紙
        put_if(m, 25, 3, z, sp('orange_stained_glass'))


def library(m):
    for x in range(8, 16):                                           # カウンター上の返却ボックス
        put_if(m, x, 3, 27, sp('barrel', facing='up')) if x % 3 == 0 else None


def home(m):
    pass


FLAVOR = {'school': school, 'cinema': cinema, 'arcade': arcade, 'station': station, 'park': park, 'convenience': convenience}


def apply(name, m):
    f = FLAVOR.get(name)
    if f:
        f(m)
