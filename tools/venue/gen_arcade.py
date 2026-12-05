"""ゲーセンの筐体 3種（ufo_catcher / punching_machine / medal_pusher）の作り直し。
UFOキャッチャー: パステルピンク＋白＋金のふち。下段=前面に景品取り出し口と、台形に出っ張る操作盤（ボタン・レバー）、
上段=四方ガラス（半透明）のショーケース（ぬいぐるみの山）・天井に3本爪のクレーン・てっぺんに光る看板（ピンク・水色のネオン）。"""
import os
from lib import *
import gen_models as G

PINK_P = M('#ffc2dc', 'bright'); PINK_D = M('#f08fb8', 'fabric'); WHITE = M('#fbfbfd', 'bright'); GOLD = M('#f2c230', 'metal')
GLASS = M('#bfeaff', 'glass'); NAVY = M('#23264d'); NPINK = M('#ff4fae', 'bright'); NCYAN = M('#4ff0ff', 'bright')
STEEL = M('#c3c9cf', 'metal'); BLACK = M('#24262c'); YELLOW = M('#ffe14a', 'bright'); RED = M('#e03232', 'bright')
BLUE = M('#3b7ee8', 'bright'); LIME = M('#8fe04a', 'bright'); PURPLE = M('#a06be0', 'bright'); ORANGE = M('#ff9a2e', 'bright')
GRAY_D = M('#5a6068', 'metal')


def plush(x, z, w, h, d, m, ears=True, y0=1.5):
    """ぬいぐるみ 1体: 体＋頭＋耳＋目。"""
    b = [(x, y0, z, x + w, y0 + h, z + d, m), (x + w * 0.15, y0 + h, z + d * 0.1, x + w * 0.85, y0 + h + h * 0.55, z + d * 0.9, m),
         (x + w * 0.3, y0 + h + h * 0.25, z + d * 0.02 - 0.15, x + w * 0.42, y0 + h + h * 0.38, z + d * 0.02 + 0.1, BLACK),
         (x + w * 0.6, y0 + h + h * 0.25, z + d * 0.02 - 0.15, x + w * 0.72, y0 + h + h * 0.38, z + d * 0.02 + 0.1, BLACK)]
    if ears:
        b += [(x + w * 0.15, y0 + h + h * 0.55, z + d * 0.25, x + w * 0.35, y0 + h + h * 0.95, z + d * 0.45, m),
              (x + w * 0.65, y0 + h + h * 0.55, z + d * 0.25, x + w * 0.85, y0 + h + h * 0.95, z + d * 0.45, m)]
    return b


def ufo():
    t = TexGroup('ufo_catcher')
    corners = [(0, 0, 0), (15, 0, 0), (0, 0, 15), (15, 0, 15)]
    # ---- 下段（前面 z=0 側が使う人）
    lower = [(0, 0, 0, 16, 1.5, 16, GOLD), (0, 1.5, 1, 16, 16, 16, PINK_P), (0, 1.5, 0, 16, 9, 1, PINK_P),
             (0, 0, 0, 1, 16, 1, GOLD), (15, 0, 0, 16, 16, 1, GOLD), (0, 0, 15, 1, 16, 16, GOLD), (15, 0, 15, 16, 16, 16, GOLD),
             (0, 15, 0, 16, 16, 16, WHITE),
             # 景品取り出し口（前面の下）
             (3, 2.5, -0.8, 13, 8, 0, GOLD), (3.8, 3.2, -1.0, 12.2, 7.3, -0.8, BLACK), (4.2, 3.6, -1.3, 11.8, 4.2, -1.0, STEEL),
             # 操作盤（台形に少し出っ張る＝前に傾いた箱）
             (0.5, 9, -2.8, 15.5, 11, 5, PINK_D, (22.5, 'x', (8, 10, 1))), (0.5, 8.6, -2.2, 15.5, 11.2, 0.6, WHITE),
             (1.5, 8.2, -2.6, 14.5, 9, 0, GOLD)]
    # 操作盤の上: レバー・ボタン・コイン投入口（台の傾きに合わせて回す）
    tilt = (22.5, 'x', (8, 10, 1))
    lower += [(3.4, 11, -0.9, 4.6, 14, 0.3, STEEL, tilt), (2.8, 13.8, -1.4, 5.2, 16, 1.0, RED, tilt),
              (8, 11, -1.4, 10, 11.8, 0.6, BLUE, tilt), (11, 11, -1.4, 13, 11.8, 0.6, YELLOW, tilt),
              (7.2, 11, 2.2, 8.8, 11.8, 3.8, GOLD, tilt), (7.7, 11.8, 2.4, 8.3, 12.2, 3.6, BLACK, tilt)]
    t_lower = lower
    # ---- 上段（ショーケース）
    def upper(crane):
        b = [(0, 0, 0, 16, 1.5, 16, WHITE), (0, 0, 0, 16, 0.6, 16, GOLD)]
        for (x, y, z) in corners: b.append((x, 0, z, x + 1, 12, z + 1, GOLD))
        b += [(0, 11.5, 0, 16, 13, 16, GOLD), (0, 12.4, 0, 16, 13, 16, WHITE)]
        # ガラス（半透明）四方
        b += [(1, 1.5, 0.3, 15, 11.5, 0.8, GLASS), (1, 1.5, 15.2, 15, 11.5, 15.7, GLASS), (0.3, 1.5, 1, 0.8, 11.5, 15, GLASS), (15.2, 1.5, 1, 15.7, 11.5, 15, GLASS)]
        # ぬいぐるみの山
        b += plush(1.8, 2.0, 3.4, 2.6, 3.0, NPINK) + plush(5.6, 1.6, 3.2, 3.0, 3.2, YELLOW) + plush(9.4, 2.2, 3.4, 2.4, 3.0, NCYAN)
        b += plush(12.2, 4.8, 2.6, 2.6, 2.6, ORANGE) + plush(2.2, 6.6, 3.2, 2.8, 3.0, LIME) + plush(6.4, 6.0, 3.4, 3.2, 3.2, PURPLE)
        b += plush(10.0, 7.6, 3.2, 2.6, 3.0, RED) + plush(3.4, 10.4, 3.0, 2.4, 2.4, BLUE) + plush(7.4, 10.2, 3.2, 2.2, 2.6, NPINK)
        b += plush(11.2, 11.0, 2.8, 2.2, 2.4, YELLOW) + plush(2.4, 2.6, 2.4, 1.4, 2.4, NCYAN, y0=4.6) + plush(6.6, 3.2, 2.6, 1.2, 2.4, LIME, y0=4.8)
        # クレーン: 天井レール＋台車＋細いアーム＋3本爪
        cx, top = [(3.8, 8.5), (8.0, 3.5), (12.0, 8.5)][crane]
        b += [(1, 10.4, 7, 15, 11.5, 9, STEEL), (cx - 1.6, 9.6, 6.4, cx + 1.6, 10.4, 9.6, GOLD)]
        b += [(cx - 0.25, top + 1.2, 7.75, cx + 0.25, 9.6, 8.25, STEEL), (cx - 0.9, top + 0.5, 7.1, cx + 0.9, top + 1.3, 8.9, GOLD)]
        hub = (cx, top + 0.5, 8.0)
        b += [(cx - 0.2, top - 2.2, 7.8, cx + 0.2, top + 0.5, 8.2, STEEL, (22.5, 'z', hub)), (cx - 0.2, top - 2.2, 7.8, cx + 0.2, top + 0.5, 8.2, STEEL, (-22.5, 'z', hub)),
              (cx - 0.2, top - 2.2, 7.8, cx + 0.2, top + 0.5, 8.2, STEEL, (22.5, 'x', hub))]
        if crane == 2: b += plush(cx - 1.0, 7.0, 2.0, 1.4, 2.0, NPINK, y0=top - 3.4)
        # てっぺんの光る看板（ピンク・水色のネオン）
        b += [(1.5, 13, 6.4, 14.5, 16, 9.6, NAVY), (1.5, 13, 6.2, 14.5, 13.5, 9.8, GOLD), (1.5, 15.5, 6.2, 14.5, 16, 9.8, GOLD),
              (2.5, 14.7, 6.0, 13.5, 15.2, 6.4, NPINK), (2.5, 13.8, 6.0, 13.5, 14.3, 6.4, NCYAN), (7, 13.6, 6.0, 9, 15.4, 6.4, YELLOW),
              (2.5, 14.7, 9.6, 13.5, 15.2, 10.0, NPINK), (2.5, 13.8, 9.6, 13.5, 14.3, 10.0, NCYAN), (7, 13.6, 9.6, 9, 15.4, 10.0, YELLOW)]
        return b
    G.tex_model(t, t_lower, 'ufo_catcher_lower')
    for c in range(3): G.tex_model(t, upper(c), f'ufo_catcher_upper_{c}')
    t.save()
    v = {}
    for f, y in G.FACING_Y.items():
        for c in range(3):
            v[f'crane={c},facing={f},upper=false'] = {'model': 'meiwaku:block/ufo_catcher_lower', 'y': y}
            v[f'crane={c},facing={f},upper=true'] = {'model': f'meiwaku:block/ufo_catcher_upper_{c}', 'y': y}
    G.blockstate('ufo_catcher', v)
    G.item_def('ufo_catcher', 'meiwaku:block/ufo_catcher_lower')
    G.loot('ufo_catcher', True)


def seg7(x0, y0, z, m, w=2.0, h=3.0, th=0.5):
    """7セグの '8'（点数表示板）。"""
    b = []
    for yy in (y0, y0 + h, y0 + 2 * h):
        b.append((x0, yy, z, x0 + w, yy + th, z + 0.4, m))
    for yy in (y0, y0 + h):
        b.append((x0, yy, z, x0 + th, yy + h + th, z + 0.4, m)); b.append((x0 + w - th, yy, z, x0 + w, yy + h + th, z + 0.4, m))
    return b


def punching():
    t = TexGroup('punching_machine')
    RED_D = M('#a81f1f', 'fabric'); RED_M = M('#e03232', 'fabric'); WHITE_ = M('#fbfbfd', 'bright'); BLK = M('#1b1c22'); DG = M('#5a6068', 'metal')
    YEL = M('#ffe14a', 'bright'); LED = M('#ff3b30', 'bright'); GLD = M('#f2c230', 'metal'); ST = M('#c3c9cf', 'metal'); BL = M('#3b7ee8', 'bright')
    b = [(0, 0, 0, 16, 2, 16, DG), (0, 0, 0, 16, 0.6, 16, GLD), (2, 2, 6, 14, 12, 15, BL), (1.5, 10, 5, 14.5, 12, 15.5, WHITE_),
         # 大きな赤いミット（本体・親指・手のひらの的）
         (2.5, 3, 0.8, 13.5, 11, 6.5, RED_M), (11.5, 4.2, 1.0, 15.2, 8.6, 5.2, RED_M, (22.5, 'z', (12, 6, 3))), (2.5, 3, 0.8, 13.5, 4, 6.5, RED_D),
         (3.5, 4.6, 0.2, 12.5, 9.8, 1.0, RED_D), (5.2, 5.8, -0.1, 10.8, 8.6, 0.3, WHITE_), (6.6, 6.5, -0.4, 9.4, 7.9, 0.0, RED_M),
         (6, 4, 6.5, 10, 8, 9, ST),
         # 点数表示板（黒い板に赤い7セグ「888」）と看板
         (1, 12, 4, 15, 16, 9, BLK), (1, 15.2, 3.6, 15, 16, 9.4, YEL), (1, 12, 3.6, 15, 12.5, 9.4, YEL)]
    for x0 in (2.6, 6.6, 10.6): b += seg7(x0, 12.8, 3.5, LED, w=2.2, h=1.1, th=0.4)
    b += [(0, 2, 2, 1.6, 11, 6, DG), (14.4, 2, 2, 16, 11, 6, DG), (6.8, 2.5, -1.2, 9.2, 3.2, 0.6, GLD), (7.4, 2.7, -1.6, 8.6, 3.0, -1.2, BLK)]
    G.tex_model(t, b, 'punching_machine'); t.save()
    G.blockstate('punching_machine', G.facing_variants(lambda e: 'punching_machine'))
    G.item_def('punching_machine', 'meiwaku:block/punching_machine'); G.loot('punching_machine')


def medal():
    t = TexGroup('medal_pusher')
    BL = M('#2f6fd8', 'bright'); BLD = M('#244a96', 'fabric'); GLD = M('#f2c230', 'metal'); GLD2 = M('#ffdf6a', 'bright'); ST = M('#c3c9cf', 'metal')
    GL = M('#a8f0ff', 'glass'); PUR = M('#8a52c8', 'bright'); PK = M('#ff4fae', 'bright'); YL = M('#ffe14a', 'bright'); BLK = M('#1b1c22'); WH = M('#fbfbfd', 'bright')
    b = [(0, 0, 0, 16, 6.5, 16, BL), (0, 0, 0, 16, 1.2, 16, BLD), (0, 6, 0, 16, 7, 16, GLD),
         # 段差のあるメダルの台（奥ほど高い3段）＋押し出しバー
         (1, 7, 1, 15, 8.2, 15, ST), (1, 8.2, 5, 15, 9.4, 15, ST), (1, 9.4, 9.5, 15, 10.6, 15, ST),
         (1, 7, 1, 15, 8.6, 3, WH), (1, 7, 3, 15, 7.6, 5, GLD2)]
    for (x, y, z) in [(2, 8.2, 6), (5, 8.2, 7), (8, 8.2, 6.2), (11, 8.2, 7.2), (13, 8.2, 6), (3, 9.4, 10.5), (6, 9.4, 11), (9, 9.4, 10.4), (12, 9.4, 11.2),
                      (3.5, 10.6, 12), (7, 10.6, 12.5), (10.5, 10.6, 12)]:
        b.append((x, y, z, x + 2.2, y + 0.9, z + 2.2, GLD)); b.append((x + 0.4, y + 0.9, z + 0.4, x + 1.8, y + 1.3, z + 1.8, GLD2))
    # 光るガラス（水色の半透明）と枠・電飾
    b += [(0.4, 7, 0.4, 15.6, 14, 0.9, GL), (0.4, 7, 15.1, 15.6, 14, 15.6, GL), (0.4, 7, 0.9, 0.9, 14, 15.1, GL), (15.1, 7, 0.9, 15.6, 14, 15.1, GL),
          (0, 7, 0, 0.6, 14.4, 0.6, GLD), (15.4, 7, 0, 16, 14.4, 0.6, GLD), (0, 7, 15.4, 0.6, 14.4, 16, GLD), (15.4, 7, 15.4, 16, 14.4, 16, GLD),
          (0, 14, 0, 16, 15, 1, PUR), (0, 14, 15, 16, 15, 16, PUR), (0, 14, 1, 1, 15, 15, PUR), (15, 14, 1, 16, 15, 15, PUR), (0, 14, 0, 16, 14.5, 16, GL), (0, 15, 0, 16, 16, 1.2, GLD)]
    for i in range(8):
        b.append((1 + i * 1.8, 15.2, -0.2, 1 + i * 1.8 + 1.1, 16, 0.6, PK if i % 2 else YL))
    b += [(5, 2.5, -0.5, 11, 5.5, 0.4, BLK), (7.3, 3.4, -0.8, 8.7, 4.8, -0.5, ST), (1.5, 1.8, -0.3, 4.5, 3.6, 0.3, GLD), (11.5, 1.8, -0.3, 14.5, 3.6, 0.3, GLD)]
    G.tex_model(t, b, 'medal_pusher'); t.save()
    G.blockstate('medal_pusher', G.facing_variants(lambda e: 'medal_pusher'))
    G.item_def('medal_pusher', 'meiwaku:block/medal_pusher'); G.loot('medal_pusher')


def main():
    ufo(); punching(); medal()
    print('arcade done')


if __name__ == '__main__':
    main()
