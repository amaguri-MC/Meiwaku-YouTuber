"""アイテムのドット絵（16x16）を生成。縁取りは隣色を暗くした同系色。"""
import os
from lib import Canvas, ASSETS, mk, shade, hexrgb


def mentos():
    c = Canvas()
    c.rect(2, 5, 11, 10, '#2f6fd8')           # 包み紙
    c.rect(2, 5, 11, 5, '#5b95f0')            # ハイライト
    c.rect(2, 10, 11, 10, '#2455ab')
    c.rect(5, 5, 8, 10, '#f4f6fb')            # 白帯
    c.rect(5, 5, 8, 5, '#ffffff')
    c.px(6, 7, '#e23b3b'); c.px(7, 7, '#e23b3b'); c.px(6, 8, '#e23b3b'); c.px(7, 8, '#e23b3b')
    for y in (6, 7, 8, 9):                    # ねじり口
        c.px(1, y, '#8fb4f5'); c.px(12, y, '#8fb4f5')
    c.px(0, 5, '#8fb4f5'); c.px(0, 10, '#8fb4f5'); c.px(13, 5, '#8fb4f5'); c.px(13, 10, '#8fb4f5')
    c.ellipse(13.5, 12, 1.8, 1.8, '#fafafa')  # 飛び出したキャンディ
    c.px(13, 11, '#ffffff'); c.px(14, 13, '#d7dce6')
    c.outline(); return c


def cola():
    c = Canvas()
    c.rect(5, 6, 10, 14, '#4b2a16')           # ボトル
    c.rect(5, 6, 5, 14, '#6d4026')
    c.rect(10, 6, 10, 14, '#321c0e')
    c.rect(6, 4, 9, 5, '#4b2a16')
    c.rect(7, 2, 8, 3, '#4b2a16')
    c.rect(6, 1, 9, 2, '#d8281f')             # キャップ
    c.px(6, 1, '#f0584d')
    c.rect(5, 8, 10, 11, '#d8281f')           # ラベル
    c.rect(5, 8, 10, 8, '#f0584d')
    c.rect(6, 9, 9, 10, '#fff4f0')
    c.px(7, 9, '#d8281f'); c.px(8, 10, '#d8281f')
    c.px(6, 5, '#8a5a3a')
    c.outline(); return c


def whoopee_cushion():
    c = Canvas()
    c.ellipse(7.5, 8.5, 6.2, 4.6, '#e8607f')
    c.ellipse(6.5, 7.0, 4.2, 2.4, '#f58aa3')  # ハイライト
    c.line(3, 11, 11, 11, '#c0405f')
    c.line(2, 8, 4, 10, '#c0405f'); c.line(12, 8, 10, 10, '#c0405f')
    c.rect(13, 8, 14, 9, '#8a6a4a')           # 吹き口
    c.px(14, 8, '#b08a62')
    c.px(5, 6, '#ffd0dc'); c.px(6, 5, '#ffd0dc')
    c.outline(); return c


def banana_peel():
    c = Canvas()
    y1, y2 = '#f7d62b', '#d9a817'
    c.poly([(7, 8), (2, 3), (4, 2), (9, 7)], y1)       # 皮3枚
    c.poly([(8, 8), (14, 4), (13, 2), (7, 7)], y1)
    c.poly([(7, 9), (4, 14), (7, 14), (9, 9)], y1)
    c.line(3, 3, 7, 7, y2); c.line(13, 3, 8, 7, y2); c.line(5, 13, 8, 9, y2)
    c.ellipse(7.5, 8, 1.7, 1.5, '#ffe970')
    c.px(2, 3, '#7a5a1a'); c.px(14, 4, '#7a5a1a')
    c.px(11, 8, '#9a7a24'); c.px(12, 9, '#9a7a24')   # 黒い斑点
    c.outline(); return c


def toy_spider():
    c = Canvas()
    leg = '#3b3b46'
    for side in (-1, 1):
        cx = 8
        for i, (dy, tip) in enumerate(((-3, -6), (-1, -7), (1, -7), (3, -6))):
            x1 = cx + side * 2; y1 = 8 + dy // 2
            x2 = cx + side * 6; y2 = 8 + dy
            x3 = cx + side * 7; y3 = 8 + dy + (3 if dy > 0 else -2)
            c.line(x1, y1, x2, y2, leg); c.line(x2, y2, x3, y3, leg)
    c.ellipse(8, 9, 3.3, 3.0, '#16161c')
    c.ellipse(8, 6, 2.0, 1.8, '#26262e')
    c.px(7, 5, '#ff3030'); c.px(9, 5, '#ff3030')
    c.px(7, 9, '#4b4b5a'); c.px(8, 8, '#4b4b5a')
    c.outline(); return c


def air_horn():
    c = Canvas()
    c.rect(3, 7, 8, 14, '#d8281f')            # 缶
    c.rect(3, 7, 3, 14, '#f0584d'); c.rect(8, 7, 8, 14, '#9e1b15')
    c.rect(3, 6, 8, 6, '#b8bcc4')             # 金属ふた
    c.rect(4, 5, 7, 5, '#8c9098')
    c.rect(4, 10, 7, 12, '#ffe04a')           # ラベル
    c.px(5, 11, '#d8281f'); c.px(6, 11, '#d8281f')
    c.poly([(7, 5), (8, 3), (15, 0), (15, 7)], '#22222a')  # ホーン
    c.poly([(8, 4), (14, 2), (14, 5), (8, 5)], '#44444f')
    c.rect(9, 4, 9, 4, '#7a7a88')
    c.outline(); return c


def party_popper():
    c = Canvas()
    c.poly([(2, 14), (6, 5), (11, 10)], '#ff4d6d')   # 円錐
    c.poly([(4, 11), (6, 6), (9, 9)], '#ffd23f')
    c.poly([(5, 8), (6, 5), (8, 7)], '#3fa7ff')
    c.line(2, 14, 11, 10, '#c0304c')
    c.line(2, 13, 6, 6, '#ff8aa0')
    for (x, y, col) in ((9, 3, '#ffd23f'), (12, 5, '#3fe08a'), (13, 2, '#ff4d6d'), (10, 6, '#3fa7ff'),
                        (7, 1, '#ff8a3f'), (14, 8, '#b06bff'), (4, 2, '#3fe08a'), (12, 11, '#ffd23f')):
        c.px(x, y, col)
    c.line(8, 4, 9, 2, '#ff4d6d'); c.line(11, 4, 12, 7, '#3fa7ff')
    c.outline(); return c


def paint_balloon():
    c = Canvas()
    c.ellipse(7.5, 6.5, 5.3, 5.5, '#ff4fa3')
    c.ellipse(6.3, 4.8, 2.4, 2.6, '#ff8cc6')
    c.ellipse(9.5, 8.5, 2.6, 2.6, '#d93588')
    c.px(5, 3, '#ffd6ec'); c.px(6, 3, '#ffd6ec'); c.px(5, 4, '#ffd6ec')
    c.px(7, 12, '#d93588'); c.px(8, 12, '#d93588'); c.px(7, 13, '#d93588')  # 結び目
    c.line(8, 13, 9, 15, '#e8e0d0')
    c.px(11, 3, '#3fa7ff'); c.px(12, 4, '#3fa7ff'); c.px(3, 9, '#ffd23f'); c.px(4, 10, '#ffd23f')
    c.outline(); return c


def megaphone():
    c = Canvas()
    c.poly([(2, 6), (11, 2), (11, 12), (2, 9)], '#f2f2f4')   # ラッパ
    c.poly([(2, 6), (11, 2), (11, 4), (2, 7)], '#ffffff')
    c.poly([(2, 8), (11, 10), (11, 12), (2, 9)], '#c9ccd4')
    c.rect(11, 1, 13, 13, '#e0302a')                         # 先端
    c.rect(11, 1, 11, 13, '#ff6a5e'); c.rect(13, 1, 13, 13, '#a81f1a')
    c.rect(5, 6, 7, 7, '#e0302a')                            # 赤い帯
    c.rect(3, 9, 5, 14, '#33333c')                           # 持ち手
    c.rect(3, 9, 3, 14, '#52525e')
    c.px(4, 11, '#ffd23f')
    c.outline(); return c


def fire_extinguisher():
    c = Canvas()
    c.rect(4, 6, 10, 14, '#d8281f')
    c.rect(4, 6, 5, 14, '#f0584d'); c.rect(10, 6, 10, 14, '#9e1b15')
    c.rect(5, 9, 9, 11, '#f6f1e6')                          # 白ラベル
    c.px(6, 10, '#d8281f'); c.px(7, 10, '#d8281f')
    c.rect(6, 3, 8, 5, '#2a2a31')                           # バルブ
    c.rect(5, 3, 10, 3, '#4a4a55')
    c.rect(9, 4, 12, 4, '#2a2a31')                          # レバー
    c.line(10, 5, 13, 9, '#2a2a31'); c.line(11, 5, 14, 9, '#2a2a31')  # ホース
    c.rect(13, 9, 14, 11, '#2a2a31')
    c.px(8, 7, '#f4d03f')                                   # ゲージ
    c.rect(4, 14, 10, 14, '#7d1a14')
    c.outline(); return c


ICONS = {
    'mentos': mentos, 'cola': cola, 'whoopee_cushion': whoopee_cushion, 'banana_peel': banana_peel,
    'toy_spider': toy_spider, 'air_horn': air_horn, 'party_popper': party_popper,
    'paint_balloon': paint_balloon, 'megaphone': megaphone, 'fire_extinguisher': fire_extinguisher,
}


def main():
    for name, fn in ICONS.items():
        fn().image().save(mk(os.path.join(ASSETS, 'textures', 'item', name + '.png')))
    print('items:', len(ICONS))


if __name__ == '__main__':
    main()
