"""平面アイテムのドット絵 16x16（medal / karaage / nikuman / drink_cup / mystery_drink / train_rail_marker）と models/items。"""
import os
from lib import *


def medal():
    c = Canvas()
    c.ellipse(7.5, 7.5, 6, 6, '#f2c230'); c.ellipse(7.5, 7.5, 4.6, 4.6, '#ffe27a'); c.ellipse(7.5, 7.5, 3.6, 3.6, '#f2c230')
    for (x, y) in [(7, 4), (8, 4), (7, 5), (8, 5), (4, 7), (5, 7), (6, 7), (9, 7), (10, 7), (11, 7), (6, 8), (7, 8), (8, 8), (9, 8), (6, 9), (9, 9), (5, 10), (10, 10), (7, 6), (8, 6)]:
        c.px(x, y, '#b8841a')
    for (x, y) in [(3, 5), (4, 4)]: c.px(x, y, '#fff3b0')
    c.outline()
    return c


def karaage():
    c = Canvas()
    for (cx, cy, r) in [(5, 9, 3.6), (10.5, 8, 3.8), (8, 4.5, 3.2)]:
        c.ellipse(cx, cy, r, r * 0.85, '#d9892b')
        c.ellipse(cx - 0.6, cy - 0.8, r * 0.6, r * 0.5, '#f2b14a')
    for (x, y) in [(4, 10), (6, 9), (9, 9), (11, 8), (8, 5), (10, 10), (5, 12)]: c.px(x, y, '#a85f1a')
    c.rect(12, 11, 13, 12, '#7bc043'); c.rect(11, 12, 12, 13, '#7bc043')   # レモン風の飾り
    c.outline()
    return c


def nikuman():
    c = Canvas()
    c.ellipse(7.5, 9.5, 6.2, 5, '#f7f0e2'); c.ellipse(7.5, 8.2, 5, 3.2, '#ffffff')
    c.rect(6, 3, 9, 4, '#f7f0e2'); c.rect(7, 2, 8, 3, '#efe3cc')
    for (x, y) in [(5, 5), (10, 5), (7, 4), (8, 4)]: c.px(x, y, '#d9c9aa')
    for x in range(3, 13): c.px(x, 13, '#e0d2b4')
    c.rect(4, 14, 11, 14, '#c9b48a')
    c.outline()
    return c


def cup(liquid, liquid_hi, straw, bubbles=False):
    c = Canvas()
    for y in range(4, 14):
        w = 4.5 + (y - 4) * 0.0 - (y - 4) * 0.12
        for x in range(16):
            if abs(x - 7.5) <= w: c.px(x, y, '#dff1f8')
    for y in range(6, 14):
        w = 3.6 - (y - 6) * 0.1
        for x in range(16):
            if abs(x - 7.5) <= w: c.px(x, y, liquid)
    c.rect(4, 6, 6, 7, liquid_hi)
    c.rect(4, 4, 11, 4, '#ffffff')
    c.rect(9, 0, 9, 8, straw); c.rect(10, 0, 11, 0, straw)
    if bubbles:
        for (x, y) in [(6, 9), (9, 11), (7, 12), (10, 8)]: c.px(x, y, '#e8c8ff')
        c.px(8, 5, '#e8c8ff')
    c.outline()
    return c


def marker():
    c = Canvas()
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) + abs(y - 7.5)
            if d <= 7: c.px(x, y, '#e03bd0')
            if d <= 5: c.px(x, y, '#ffe7fb')
    for (x, y) in [(7, 4), (8, 4), (7, 5), (8, 5), (7, 6), (8, 6), (7, 8), (8, 8), (7, 9), (8, 9), (7, 11), (8, 11), (5, 7), (6, 7), (9, 7), (10, 7)]:
        c.px(x, y, '#9b1f8f')
    c.outline()
    return c


ITEMS = {'medal': medal, 'karaage': karaage, 'nikuman': nikuman,
         'drink_cup': lambda: cup('#ffa21f', '#ffd27a', '#e84a3a'),
         'mystery_drink': lambda: cup('#7a2fb8', '#b57af0', '#3fb85a', True),
         'train_rail_marker': marker}


def main():
    for n, fn in ITEMS.items():
        fn().image().save(mk(os.path.join(ASSETS, 'textures', 'item', n + '.png')))
        wjson(os.path.join(ASSETS, 'models', 'item', n + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'meiwaku:item/{n}'}})
        wjson(os.path.join(ASSETS, 'items', n + '.json'), {'model': {'type': 'minecraft:model', 'model': f'meiwaku:item/{n}'}})
    print('items', len(ITEMS))


if __name__ == '__main__':
    main()
