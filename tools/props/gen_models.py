"""ブロック（家具・商品棚・小物）の立体モデルと16x16テクスチャ、blockstate、items、lang、レシピ、ルートテーブル、タグを生成。
テクスチャは 4x4 のスウォッチ(素材)を最大16種並べたもの。モデルの各面はスウォッチに UV を向ける。
向きの基準は facing=north（座る人・正面が北を向く、背もたれは南側 z 大）。"""
import json, os
from PIL import Image
from lib import ASSETS, DATA, RES, mk, hexrgb, shade

# ---------------------------------------------------------------- 素材
def M(h, pat='flat'):
    return (h, pat)

WOOD = M('#c8955a', 'grain'); WOOD_D = M('#8b5a2b', 'grain'); WOOD_P = M('#e6c58e', 'grain')
METAL = M('#a3a9b0', 'metal'); METAL_D = M('#5e646b', 'metal'); BLACK = M('#2b2b32', 'flat')
WHITE = M('#f0f0f2', 'bright'); GRAY = M('#8a8f99', 'fabric'); GRAY_L = M('#c9ccd4', 'bright')
RED_F = M('#c8372d', 'fabric'); BLUE_F = M('#3a66c4', 'fabric'); GREEN_F = M('#3f9a58', 'fabric')
ORANGE = M('#e8872b', 'bright'); YELLOW = M('#f7d62b', 'bright'); SCREEN = M('#5fd0e6', 'bright')
SCREEN_D = M('#1f3a52', 'flat'); PINK = M('#e8607f', 'bright'); RED = M('#d8281f', 'bright')
BROWN = M('#4b2a16', 'bright'); CREAM = M('#fff2c8', 'bright'); GLASS = M('#b8e3f0', 'bright')
DARK_G = M('#2f6a3c', 'flat'); PURPLE = M('#8a52c8', 'bright'); TAN = M('#d9b27a', 'fabric')
BLUE = M('#2f6fd8', 'bright'); LIME = M('#7fd63f', 'bright'); CARROT = M('#f08a2a', 'bright')
SPIDER = M('#16161c', 'flat'); EYE = M('#ff3030', 'flat'); BANANA = M('#f2d12a', 'bright')
BANANA_D = M('#9a7a24', 'flat'); LINE = M('#fbe9a8', 'flat')


def draw_swatch(im, ox, oy, base, pat):
    c = hexrgb(base)
    for y in range(4):
        for x in range(4):
            f = 1.0
            if pat == 'grain':
                f = 0.93 if y in (1, 3) else 1.0
                if (x, y) in ((1, 0), (3, 2)): f = 0.85
            elif pat == 'fabric':
                f = 1.0 if (x + y) % 2 == 0 else 0.92
            elif pat == 'metal':
                f = 1.12 if y == 0 else (0.82 if y == 3 else 1.0)
            elif pat == 'bright':
                f = 1.15 if (x, y) == (0, 0) else (0.88 if y == 3 else 1.0)
            im.putpixel((ox + x, oy + y), shade(c, f) + (255,))


class TexGroup:
    """素材名→スウォッチ位置。最大16。"""

    def __init__(self, name):
        self.name = name
        self.mats = []

    def slot(self, m):
        if m not in self.mats:
            assert len(self.mats) < 16, self.name
            self.mats.append(m)
        return self.mats.index(m)

    def uv(self, m):
        i = self.slot(m)
        cx, cy = (i % 4) * 4, (i // 4) * 4
        return [cx, cy, cx + 4, cy + 4]

    def save(self, kind='block'):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        for i, (h, pat) in enumerate(self.mats):
            draw_swatch(im, (i % 4) * 4, (i // 4) * 4, h, pat)
        im.save(mk(os.path.join(ASSETS, 'textures', kind, self.name + '.png')))
        return im


def model_json(tex, boxes, texref, parent='minecraft:block/block', display=None):
    els = []
    for b in boxes:
        x1, y1, z1, x2, y2, z2, m = b
        uv = tex.uv(m)
        faces = {f: {'uv': uv, 'texture': '#0'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}
        els.append({'from': [x1, y1, z1], 'to': [x2, y2, z2], 'faces': faces})
    j = {'textures': {'0': texref, 'particle': texref}, 'elements': els}
    if parent:
        j = {'parent': parent, **j}
    if display:
        j['display'] = display
    return j


def wjson(path, obj):
    with open(mk(path), 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent='\t')


# ---------------------------------------------------------------- 家具の箱（north 基準）
def chair():
    w = WOOD
    b = [(2, 7, 2, 14, 9, 14, w)]
    for x, z in ((2, 2), (12, 2), (2, 12), (12, 12)):
        b.append((x, 0, z, x + 2, 7, z + 2, WOOD_D))
    b += [(2, 9, 12, 4, 16, 14, WOOD_D), (12, 9, 12, 14, 16, 14, WOOD_D), (4, 10, 12, 12, 15, 14, w),
          (3, 9, 3, 13, 10, 13, RED_F)]
    return b


def office_chair():
    b = [(7, 0, 7, 9, 6, 9, METAL_D), (2, 1, 7, 14, 2, 9, BLACK), (7, 1, 2, 9, 2, 14, BLACK),
         (3, 6, 3, 13, 8, 13, BLUE_F), (3, 8, 12, 13, 16, 14, BLUE_F), (4, 9, 14, 12, 15, 15, GRAY),
         (2, 8, 4, 3, 11, 10, BLACK), (13, 8, 4, 14, 11, 10, BLACK), (2, 11, 4, 4, 12, 10, METAL_D),
         (12, 11, 4, 14, 12, 10, METAL_D)]
    for x, z in ((2, 7), (13, 7), (7, 2), (7, 13)):
        b.append((x - 1 if x in (2, 13) else x, 0, z - 1 if z in (2, 13) else z, x + 1 if x in (2, 13) else x + 2, 1, z + 1 if z in (2, 13) else z + 2, METAL_D))
    return b


def sofa():
    return [(0, 0, 1, 16, 4, 16, WOOD_D), (0, 4, 12, 16, 16, 16, GREEN_F), (0, 4, 2, 3, 10, 12, GREEN_F),
            (13, 4, 2, 16, 10, 12, GREEN_F), (3, 4, 2, 13, 8, 12, DARK_G), (3, 8, 11, 13, 14, 12, DARK_G),
            (0, 10, 2, 3, 11, 12, GREEN_F), (13, 10, 2, 16, 11, 12, GREEN_F), (1, 0, 1, 3, 1, 3, BLACK),
            (13, 0, 1, 15, 1, 3, BLACK)]


def school_chair():
    b = [(3, 7, 3, 13, 8, 13, ORANGE), (3, 8, 11, 13, 14, 12, ORANGE)]
    for x, z in ((3, 3), (12, 3), (3, 12), (12, 12)):
        b.append((x, 0, z, x + 1, 7, z + 1, METAL))
    b += [(3, 3, 3, 13, 4, 4, METAL_D), (3, 3, 12, 13, 4, 13, METAL_D), (3, 7, 11, 4, 8, 12, METAL),
          (12, 7, 11, 13, 8, 12, METAL)]
    return b


def office_desk():
    b = [(0, 13, 0, 16, 15, 16, WOOD_P), (0, 15, 0, 16, 16, 16, GRAY_L)]
    for x, z in ((1, 1), (13, 1), (1, 13), (13, 13)):
        b.append((x, 0, z, x + 2, 13, z + 2, METAL))
    b += [(1, 5, 12, 15, 13, 13, GRAY), (3, 12, 3, 8, 13, 9, METAL_D)]
    return b


def teacher_desk():
    return [(0, 12, 0, 16, 14, 16, WOOD), (0, 14, 0, 16, 16, 16, WOOD_D), (1, 0, 2, 5, 12, 14, WOOD_D),
            (11, 0, 2, 15, 12, 14, WOOD_D), (5, 2, 12, 11, 12, 14, WOOD), (1, 8, 1, 5, 11, 2, METAL),
            (11, 8, 1, 15, 11, 2, METAL), (1, 3, 1, 5, 6, 2, METAL), (11, 3, 1, 15, 6, 2, METAL),
            (6, 16, 6, 10, 17, 10, GREEN_F), (2, 16, 2, 5, 17, 4, WHITE), (11, 16, 3, 14, 18, 5, BLUE_F)]


def cash_register(open_=False):
    b = [(1, 0, 2, 15, 7, 14, GRAY), (1, 0, 2, 15, 1, 14, METAL_D), (2, 7, 3, 14, 9, 10, METAL),
         (3, 9, 3, 13, 10, 8, BLACK), (4, 10, 10, 12, 14, 12, METAL_D), (5, 11, 12, 11, 14, 13, SCREEN),
         (3, 7, 3, 5, 9, 4, RED), (6, 7, 3, 8, 9, 4, YELLOW), (9, 7, 3, 11, 9, 4, LIME)]
    if open_:
        b += [(3, 2, -4, 13, 4, 2, METAL), (4, 4, -3, 12, 5, 1, GREEN_F), (4, 4, -3, 12, 6, -2, WHITE)]
    else:
        b += [(3, 2, 1, 13, 4, 2, METAL_D)]
    return b


def copy_machine():
    return [(1, 0, 2, 15, 11, 14, WHITE), (1, 0, 2, 15, 2, 14, METAL_D), (1, 11, 2, 15, 13, 14, GRAY),
            (2, 13, 3, 14, 14, 12, SCREEN_D), (2, 13, 3, 14, 14, 4, GRAY), (10, 11, 1, 14, 12, 4, BLACK),
            (11, 12, 2, 12, 13, 3, RED), (13, 12, 2, 14, 13, 3, LIME), (3, 5, 0, 13, 6, 2, WHITE),
            (4, 6, 0, 12, 7, 2, CREAM), (3, 7, 1, 8, 9, 3, BLACK), (2, 3, 1, 14, 4, 2, GRAY)]


def cola_bottle(phase):
    liquid = BROWN if phase < 2 else GLASS
    b = [(5, 0, 5, 11, 9, 11, liquid), (6, 9, 6, 10, 11, 10, liquid), (7, 11, 7, 9, 13, 9, liquid),
         (4.9, 3, 4.9, 11.1, 7, 11.1, RED), (5.5, 4, 4.7, 10.5, 6, 4.9, WHITE)]
    if phase < 2:
        b.append((6.5, 13, 6.5, 9.5, 14.5, 9.5, RED))
    if phase == 1:
        b += [(6, 13, 6, 10, 16, 10, CREAM), (5, 13, 7, 6, 15, 9, CREAM), (10, 13, 7, 11, 15, 9, CREAM)]
    return b


def whoopee(inflated):
    if inflated:
        return [(2, 0, 3, 14, 3, 13, PINK), (3, 3, 4, 13, 4, 12, PINK), (14, 1, 7, 15, 2, 9, BROWN),
                (7, 3, 3, 9, 4, 13, RED)]
    return [(1, 0, 2, 15, 1, 14, PINK), (15, 0, 7, 16, 1, 9, BROWN), (4, 1, 5, 12, 1.4, 11, RED)]


def banana_peel_boxes():
    return [(6, 0, 2, 10, 0.6, 14, BANANA), (2, 0, 6, 14, 0.6, 10, BANANA), (4, 0.6, 7, 12, 1.2, 9, BANANA),
            (7, 0.6, 3, 9, 1.2, 13, BANANA), (7, 0.6, 7, 9, 2, 9, LINE), (2, 0, 6, 3, 0.8, 7, BANANA_D),
            (13, 0, 9, 14, 0.8, 10, BANANA_D), (7, 0, 2, 9, 0.8, 3, BANANA_D), (9, 0.6, 11, 10, 1.3, 12, BANANA_D)]


def toy_spider_boxes():
    b = [(5.5, 0, 5.5, 10.5, 3.5, 10.5, SPIDER), (6, 1, 3.5, 10, 3, 5.5, SPIDER), (6.5, 2, 3.3, 7.5, 2.8, 3.5, EYE),
         (8.5, 2, 3.3, 9.5, 2.8, 3.5, EYE)]
    for s in (0, 1):
        for i, z in enumerate((5.5, 7, 8.5, 10)):
            if s == 0:
                b += [(1.5, 0.3, z, 5.5, 0.9, z + 0.6, METAL_D), (0.5, 0, z, 1.5, 2, z + 0.6, METAL_D)]
            else:
                b += [(10.5, 0.3, z, 14.5, 0.9, z + 0.6, METAL_D), (14.5, 0, z, 15.5, 2, z + 0.6, METAL_D)]
    return b


# ---------------------------------------------------------------- 商品棚
PRODUCTS = ['snack', 'drink', 'cola', 'toy', 'toilet_paper', 'veggie', 'appliance', 'empty']
LEVELS = (1, 6, 11)


def shelf_frame():
    b = [(0, 0, 2, 1, 16, 16, WOOD_D), (15, 0, 2, 16, 16, 16, WOOD_D), (1, 0, 14, 15, 16, 16, WOOD)]
    for y in (0, 5, 10, 15):
        b.append((1, y, 2, 15, y + 1, 14, METAL))
    for y in (1, 6, 11):
        b.append((1, y, 2, 15, y + 1, 3, RED))  # プライスレール
    return b


def goods(product):
    b = []
    for y in LEVELS:
        y0 = y + 1  # 棚板の上
        if product == 'snack':
            cols = (RED, YELLOW, BLUE, ORANGE)
            for i, x in enumerate((2, 6, 10)):
                b.append((x, y0, 4, x + 3.6, y0 + 4, 6, cols[(i + y) % 4]))
                b.append((x + 0.5, y0, 7, x + 4, y0 + 3.5, 9, cols[(i + y + 1) % 4]))
        elif product == 'drink':
            cols = (BLUE, GREEN_F, ORANGE, PURPLE)
            for i, x in enumerate((2.5, 6.5, 10.5)):
                b.append((x, y0, 4, x + 3, y0 + 4, 7, cols[(i + y) % 4]))
                b.append((x, y0, 8, x + 3, y0 + 4, 11, cols[(i + y + 2) % 4]))
        elif product == 'cola':
            for i, x in enumerate((2.5, 6.5, 10.5)):
                b.append((x, y0, 4, x + 3, y0 + 4, 7, BROWN))
                b.append((x - 0.1, y0 + 1, 3.9, x + 3.1, y0 + 3, 7.1, RED))
                b.append((x, y0, 8, x + 3, y0 + 4, 11, BROWN))
                b.append((x - 0.1, y0 + 1, 7.9, x + 3.1, y0 + 3, 11.1, RED))
        elif product == 'toy':
            cols = (PINK, LIME, BLUE, YELLOW)
            for i, x in enumerate((2, 6, 10)):
                b.append((x, y0, 4, x + 3.6, y0 + 3.6, 7.6, cols[(i + y) % 4]))
                b.append((x + 0.4, y0, 8, x + 3.2, y0 + 3, 10.8, cols[(i + y + 1) % 4]))
        elif product == 'toilet_paper':
            for i, x in enumerate((2, 6, 10)):
                b.append((x, y0, 4, x + 3.6, y0 + 3.6, 7.6, WHITE))
                b.append((x, y0, 8, x + 3.6, y0 + 3.6, 11.6, WHITE))
                b.append((x + 0.4, y0 + 3.6, 5, x + 3.2, y0 + 4.2, 7, GRAY_L))
        elif product == 'veggie':
            cols = (CARROT, LIME, RED, DARK_G)
            for i, x in enumerate((2, 6, 10)):
                b.append((x, y0, 4, x + 3.6, y0 + 3.4, 7.2, cols[(i + y) % 4]))
                b.append((x + 0.3, y0, 8, x + 3.3, y0 + 3.4, 11.2, cols[(i + y + 1) % 4]))
        elif product == 'appliance':
            for i, x in enumerate((2, 8)):
                b.append((x, y0, 4, x + 5.5, y0 + 3.6, 11, METAL))
                b.append((x + 0.5, y0 + 0.5, 3.9, x + 3.5, y0 + 2.8, 4, SCREEN_D))
                b.append((x + 4, y0 + 1, 3.9, x + 5, y0 + 2, 4, RED))
    return b


def shelf_tex_name(p):
    return 'product_shelf_' + p


# ---------------------------------------------------------------- 実体カート（アイテムモデル）
def cart_boxes():
    b = [(2, 3, 1, 14, 4, 13, METAL), (2, 3, 1, 14, 4, 2, METAL_D)]
    b += [(2, 4, 12, 14, 11, 13, GRAY_L), (2, 4, 1, 3, 11, 13, GRAY_L), (13, 4, 1, 14, 11, 13, GRAY_L)]
    b += [(3, 4, 12.2, 13, 5, 12.8, METAL_D), (3, 7, 12.2, 13, 8, 12.8, METAL_D), (3, 10, 12.2, 13, 11, 12.8, METAL_D),
          (2.8, 4, 4, 3, 11, 5, METAL_D), (2.8, 4, 8, 3, 11, 9, METAL_D), (13, 4, 4, 13.2, 11, 5, METAL_D),
          (13, 4, 8, 13.2, 11, 9, METAL_D)]
    b += [(2, 4, 0, 3, 13, 1, RED), (13, 4, 0, 14, 13, 1, RED), (2, 13, 0, 14, 14, 1, RED), (3, 3, 1, 4, 4, 2, RED)]
    for x, z in ((2, 1), (12, 1), (2, 10), (12, 10)):
        b += [(x, 1, z, x + 2, 3, z + 2, METAL_D), (x, 0, z, x + 2, 1, z + 2, BLACK)]
    b += [(6, 4, 4, 10, 6, 8, ORANGE), (7, 6, 5, 9, 8, 7, YELLOW)]  # 荷物（おもちゃのブロック風）
    return b


def main():
    # ---------- 3Dブロックモデル ----------
    furn = {
        'chair': chair(), 'office_chair': office_chair(), 'sofa': sofa(), 'school_chair': school_chair(),
        'office_desk': office_desk(), 'teacher_desk': teacher_desk(), 'copy_machine': copy_machine(),
    }
    for name, boxes in furn.items():
        t = TexGroup(name)
        j = model_json(t, boxes, 'meiwaku:block/' + name)
        t.save()
        wjson(os.path.join(ASSETS, 'models', 'block', name + '.json'), j)
        wjson(os.path.join(ASSETS, 'blockstates', name + '.json'), {'variants': facing_variants('meiwaku:block/' + name)})
    # cash_register（facing × open）
    t = TexGroup('cash_register')
    jc = model_json(t, cash_register(False), 'meiwaku:block/cash_register')
    jo = model_json(t, cash_register(True), 'meiwaku:block/cash_register')
    t.save()
    wjson(os.path.join(ASSETS, 'models', 'block', 'cash_register.json'), jc)
    wjson(os.path.join(ASSETS, 'models', 'block', 'cash_register_open.json'), jo)
    v = {}
    for f, y in FACING_Y.items():
        v[f'facing={f},open=false'] = {'model': 'meiwaku:block/cash_register', 'y': y}
        v[f'facing={f},open=true'] = {'model': 'meiwaku:block/cash_register_open', 'y': y}
    wjson(os.path.join(ASSETS, 'blockstates', 'cash_register.json'), {'variants': v})
    # cola_bottle（phase 0/1/2）
    t = TexGroup('cola_bottle')
    names = ['cola_bottle', 'cola_bottle_foam', 'cola_bottle_empty']
    for ph in range(3):
        wjson(os.path.join(ASSETS, 'models', 'block', names[ph] + '.json'),
              model_json(t, cola_bottle(ph), 'meiwaku:block/cola_bottle'))
    t.save()
    wjson(os.path.join(ASSETS, 'blockstates', 'cola_bottle.json'),
          {'variants': {f'phase={i}': {'model': 'meiwaku:block/' + names[i]} for i in range(3)}})
    # whoopee_cushion（inflated × lowered。lowered=椅子などの座面の上に載せるとき 7px 下げる）
    t = TexGroup('whoopee_cushion')
    def shifted(boxes, dy):
        return [(a, b + dy, c, d, e + dy, f, m) for (a, b, c, d, e, f, m) in boxes]
    for nm, bx in (('whoopee_cushion', whoopee(True)), ('whoopee_cushion_flat', whoopee(False)),
                   ('whoopee_cushion_low', shifted(whoopee(True), -7)), ('whoopee_cushion_flat_low', shifted(whoopee(False), -7))):
        wjson(os.path.join(ASSETS, 'models', 'block', nm + '.json'), model_json(t, bx, 'meiwaku:block/whoopee_cushion'))
    t.save()
    wjson(os.path.join(ASSETS, 'blockstates', 'whoopee_cushion.json'),
          {'variants': {'inflated=true,lowered=false': {'model': 'meiwaku:block/whoopee_cushion'},
                        'inflated=false,lowered=false': {'model': 'meiwaku:block/whoopee_cushion_flat'},
                        'inflated=true,lowered=true': {'model': 'meiwaku:block/whoopee_cushion_low'},
                        'inflated=false,lowered=true': {'model': 'meiwaku:block/whoopee_cushion_flat_low'}}})
    # banana_peel / toy_spider
    for name, boxes in (('banana_peel', banana_peel_boxes()), ('toy_spider', toy_spider_boxes())):
        t = TexGroup(name)
        wjson(os.path.join(ASSETS, 'models', 'block', name + '.json'), model_json(t, boxes, 'meiwaku:block/' + name))
        t.save()
        wjson(os.path.join(ASSETS, 'blockstates', name + '.json'), {'variants': {'': {'model': 'meiwaku:block/' + name}}})
    # product_shelf（facing × product × stock は multipart）
    parts = []
    for p in PRODUCTS:
        t = TexGroup(shelf_tex_name(p))
        boxes = shelf_frame() + goods(p)
        wjson(os.path.join(ASSETS, 'models', 'block', 'product_shelf_' + p + '.json'),
              model_json(t, boxes, 'meiwaku:block/' + shelf_tex_name(p)))
        t.save()
        for f, y in FACING_Y.items():
            parts.append({'when': {'facing': f, 'product': p}, 'apply': {'model': 'meiwaku:block/product_shelf_' + p, 'y': y}})
    wjson(os.path.join(ASSETS, 'blockstates', 'product_shelf.json'), {'multipart': parts})
    # shopping_cart（エンティティ描画にも使うアイテムモデル。自前の display を持つ）
    t = TexGroup('shopping_cart')
    disp = {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.62, 0.62, 0.62]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.4, 0.4, 0.4]},
        'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.4, 0.4, 0.4]},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 2, 0], 'scale': [0.4, 0.4, 0.4]},
        'head': {'rotation': [0, 0, 0], 'translation': [0, 12, 0], 'scale': [0.5, 0.5, 0.5]},
    }
    wjson(os.path.join(ASSETS, 'models', 'item', 'shopping_cart.json'),
          model_json(t, cart_boxes(), 'meiwaku:item/shopping_cart', parent=None, display=disp))
    t.save('item')


FACING_Y = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def facing_variants(model):
    return {f'facing={f}': {'model': model, 'y': y} for f, y in FACING_Y.items()}


if __name__ == '__main__':
    main()
