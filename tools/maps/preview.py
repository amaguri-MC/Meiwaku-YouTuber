"""プレビュー画像: 階ごとの真上図 + 斜め上からの簡易立体図。ブロックの色表を持つ。"""
from PIL import Image, ImageDraw, ImageFont

COL = {'white': (233, 236, 236), 'orange': (240, 118, 19), 'magenta': (189, 68, 179), 'light_blue': (58, 175, 217),
       'yellow': (248, 197, 39), 'lime': (112, 185, 25), 'pink': (237, 141, 172), 'gray': (62, 68, 71),
       'light_gray': (142, 142, 134), 'cyan': (21, 137, 145), 'purple': (121, 42, 172), 'blue': (53, 57, 157),
       'brown': (114, 71, 40), 'green': (84, 109, 27), 'red': (160, 39, 34), 'black': (20, 21, 25)}
WOOD = {'oak': (162, 130, 78), 'spruce': (104, 78, 47), 'birch': (196, 176, 118), 'dark_oak': (66, 43, 20),
        'acacia': (168, 90, 50), 'jungle': (160, 115, 80), 'cherry': (226, 178, 172), 'crimson': (112, 49, 70), 'bamboo': (200, 180, 70)}
BASE = {'stone': (125, 125, 125), 'smooth_stone': (158, 158, 158), 'stone_bricks': (122, 122, 122), 'polished_andesite': (132, 135, 134), 'polished_diorite': (196, 196, 198), 'diorite': (190, 190, 192),
        'andesite': (136, 136, 136), 'quartz_block': (236, 230, 223), 'smooth_quartz': (236, 230, 223), 'quartz_pillar': (234, 229, 221),
        'quartz': (236, 230, 223), 'sandstone': (216, 203, 155), 'grass_block': (94, 157, 52), 'dirt': (134, 96, 67),
        'gravel': (131, 127, 126), 'water': (50, 90, 200), 'iron_block': (216, 216, 216), 'iron_bars': (150, 150, 155),
        'iron_trapdoor': (200, 200, 205), 'gold_block': (246, 208, 61), 'sea_lantern': (172, 199, 190), 'glowstone': (255, 210, 110),
        'lantern': (255, 190, 90), 'bookshelf': (140, 100, 60), 'glass': (200, 232, 240), 'glass_pane': (200, 232, 240),
        'oak_leaves': (60, 130, 40), 'azalea_leaves': (80, 140, 50), 'flowering_azalea_leaves': (120, 150, 70),
        'potted_fern': (70, 140, 60), 'potted_bamboo': (90, 150, 60), 'potted_azalea_bush': (100, 150, 60), 'potted_cornflower': (110, 130, 220),
        'dark_prismarine': (52, 92, 76), 'polished_blackstone_slab': (50, 46, 54), 'polished_blackstone_stairs': (50, 46, 54),
        'polished_blackstone': (50, 46, 54), 'deepslate': (80, 80, 84), 'cobblestone': (127, 127, 127), 'stone_brick_wall': (125, 125, 125),
        'lectern': (150, 115, 70), 'barrel': (140, 105, 60), 'cauldron': (60, 60, 64), 'furnace': (110, 110, 110), 'smoker': (120, 100, 80),
        'blast_furnace': (95, 95, 100), 'chiseled_bookshelf': (160, 120, 70), 'bell': (240, 200, 60), 'redstone_lamp': (230, 180, 110),
        'shroomlight': (240, 150, 70), 'torch': (255, 200, 80), 'rail': (140, 120, 90), 'flower_pot': (140, 80, 60), 'clock': (240, 240, 240),
        'ice': (140, 180, 250), 'blue_ice': (110, 160, 240), 'snow_block': (245, 250, 250), 'hay_block': (190, 160, 20), 'melon': (110, 160, 40),
        'pumpkin': (210, 120, 20), 'tinted_glass': (70, 60, 80), 'light': (255, 255, 200), 'terracotta': (152, 94, 68), 'cobweb': (230, 230, 230),
        'mud_bricks': (140, 105, 80), 'bricks': (150, 85, 70), 'nether_bricks': (60, 30, 35), 'prismarine': (99, 171, 158), 'sponge': (190, 190, 70),
        'lightning_rod': (200, 120, 90), 'chain': (60, 70, 80), 'end_rod': (240, 240, 240), 'scaffolding': (200, 170, 100), 'ladder': (170, 130, 80),
        'oak_sign': (162, 130, 78), 'white_banner': (235, 235, 235), 'cake': (240, 220, 220), 'bamboo_block': (200, 180, 70), 'composter': (110, 80, 40),
        'ochre_froglight': (250, 220, 120), 'verdant_froglight': (160, 240, 170), 'pearlescent_froglight': (240, 170, 240), 'sand': (219, 207, 163), 'poppy': (220, 30, 30), 'dandelion': (250, 220, 40), 'azure_bluet': (240, 240, 230), 'blue_orchid': (40, 170, 230), 'allium': (190, 90, 230), 'oxeye_daisy': (245, 245, 245), 'cornflower': (70, 90, 220), 'pink_tulip': (240, 130, 170), 'tinted_glass': (70, 60, 80), 'ladder': (170, 130, 80), 'rail': (140, 120, 90), 'smooth_sandstone': (222, 208, 160), 'cut_sandstone': (216, 203, 155), 'red_sandstone': (180, 100, 40), 'tuff': (110, 110, 100), 'calcite': (225, 225, 220)}
PROP = {'product_shelf': {'snack': (240, 150, 40), 'drink': (70, 170, 230), 'cola': (200, 30, 30), 'toy': (240, 100, 180),
                          'toilet_paper': (245, 245, 235), 'veggie': (70, 180, 60), 'appliance': (130, 140, 160), 'empty': (170, 140, 90)},
        'chair': (200, 150, 70), 'office_chair': (40, 40, 50), 'sofa': (200, 50, 70), 'school_chair': (210, 180, 110),
        'office_desk': (225, 205, 160), 'teacher_desk': (150, 100, 60), 'cash_register': (230, 230, 70), 'copy_machine': (235, 235, 240),
        'cola_bottle': (220, 20, 30), 'upload_pc': (60, 220, 255), 'auto_door': (170, 220, 235), 'drink_bar': (60, 160, 220), 'call_button': (250, 60, 60),
        'hot_snack_case': (240, 170, 60), 'ufo_catcher': (255, 120, 200), 'punching_machine': (230, 40, 40), 'medal_pusher': (250, 210, 40),
        'movie_seat': (170, 20, 40), 'movie_screen': (20, 20, 24), 'ticket_gate': (110, 120, 130), 'vault_box': (150, 100, 60),
        'gym_mat': (60, 110, 220), 'fountain_core': (120, 200, 255), 'noise_meter': (255, 230, 80), 'train_rail_marker': (255, 0, 255), 'whoopee_cushion': (255, 150, 200), 'banana_peel': (250, 230, 60), 'toy_spider': (30, 30, 30)}
TRANSPARENT = ('glass', 'pane', 'iron_bars', 'water', 'ice')


def color_of(state):
    base = state.split('[')[0]
    ns, name = (base.split(':') + [''])[:2] if ':' in base else ('minecraft', base)
    props = {}
    if '[' in state:
        for kv in state[state.index('[') + 1:-1].split(','):
            k, _, v = kv.partition('=')
            props[k] = v
    if ns == 'meiwaku':
        c = PROP.get(name)
        if isinstance(c, dict):
            return c.get(props.get('product', 'empty'), (170, 140, 90))
        return c or (200, 0, 200)
    if name in BASE:
        return BASE[name]
    for col in sorted(COL, key=lambda s: -len(s)):
        if name.startswith(col + '_'):
            return COL[col]
    for w in WOOD:
        if name.startswith(w + '_') or name == w:
            return WOOD[w]
    for k in BASE:
        if name.startswith(k):
            return BASE[k]
    if 'leaves' in name: return (60, 130, 40)
    if 'potted' in name: return (90, 150, 60)
    if 'stone' in name or 'brick' in name: return (125, 125, 125)
    return (150, 150, 150)


def _shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def is_transparent(state):
    n = state.split('[')[0].split(':')[-1]
    return any(t in n for t in TRANSPARENT) and 'stained_glass' not in n or 'glass' in n


def decode(m):
    """Map -> 色の3次元配列（y,z,x）とパレット色。"""
    cols = [None if st == 'minecraft:air' else color_of(st) for st, fb in m.pal]
    tr = [False if st == 'minecraft:air' else is_transparent(st) for st, fb in m.pal]
    return cols, tr


def top_view(m, ymin, ymax, scale=6, label=None):
    cols, tr = decode(m)
    W, D = m.W, m.D
    img = Image.new('RGB', (W * scale, D * scale), (30, 30, 36))
    px = img.load()
    d = ImageDraw.Draw(img)
    for z in range(D):
        for x in range(W):
            found = None
            for y in range(ymax, -1, -1):
                pid = m.cells[(y * D + z) * W + x]
                if pid and cols[pid]:
                    found = (y, pid)
                    if not tr[pid] or y <= ymin:
                        break
                    # ガラス: 下を探して混ぜる
            if found:
                y, pid = found
                c = cols[pid]
                f = 0.82 + 0.18 * min(1.0, y / max(1, ymax))
                if y < ymin: f *= 0.62          # 吹き抜けから見える下の階は暗く
                c = _shade(c, f)
                d.rectangle([x * scale, z * scale, (x + 1) * scale - 1, (z + 1) * scale - 1], fill=c)
                # ブロックの縁を少し暗く（物の境目が見えるように）
                if y > ymin + 0 and scale >= 6:
                    d.rectangle([x * scale, (z + 1) * scale - 1, (x + 1) * scale - 1, (z + 1) * scale - 1], fill=_shade(c, 0.8))
    return img


def iso_view(m, ymax, S=4, bg=(190, 220, 245)):
    cols, tr = decode(m)
    W, H, D = m.W, min(m.H, ymax + 1), m.D
    cells = m.cells
    def at(x, y, z):
        if 0 <= x < W and 0 <= y < H and 0 <= z < D:
            return cells[(y * D + z) * W + x]
        return 0
    width = (W + D) * S + 20
    height = (W + D) * S // 2 + H * S + 30
    img = Image.new('RGB', (width, height), bg)
    d = ImageDraw.Draw(img)
    ox = D * S + 10
    oy = H * S + 10
    order = sorted(((x + z, y, x, z) for z in range(D) for x in range(W) for y in range(H)))
    for s, y, x, z in order:
        pid = cells[(y * D + z) * W + x]
        if not pid or not cols[pid]:
            continue
        top_open = not at(x, y + 1, z) or tr[at(x, y + 1, z)]
        s_open = not at(x, y, z + 1) or tr[at(x, y, z + 1)]
        e_open = not at(x + 1, y, z) or tr[at(x + 1, y, z)]
        if not (top_open or s_open or e_open):
            continue
        c = cols[pid]
        sx = ox + (x - z) * S
        sy = oy + (x + z) * S // 2 - y * S
        # 上面（菱形）
        if top_open:
            d.polygon([(sx, sy - S), (sx + S, sy - S // 2), (sx, sy), (sx - S, sy - S // 2)], fill=_shade(c, 1.05))
        if s_open:   # 南面（左下）
            d.polygon([(sx - S, sy - S // 2), (sx, sy), (sx, sy + S), (sx - S, sy + S // 2)], fill=_shade(c, 0.78))
        if e_open:   # 東面（右下）
            d.polygon([(sx, sy), (sx + S, sy - S // 2), (sx + S, sy + S // 2), (sx, sy + S)], fill=_shade(c, 0.58))
    return img


def sheet(m, floors, iso_ymax, path, S=4, scale=6, title=None):
    """floors: [(ラベル, ymin, ymax)]。真上図（階ごと）+ 外観の立体図 + 屋根を外した立体図。"""
    tops = [(lab, top_view(m, a, b, scale)) for lab, a, b in floors]
    isos = [('isometric: exterior (south-east view)', iso_view(m, m.H - 1, max(2, S - 1))),
            ('isometric: cutaway, roof removed (south-east view)', iso_view(m, iso_ymax, S))]
    font = ImageFont.load_default()
    pad = 10
    colw = max([t.width for _, t in tops] + [i.width for _, i in isos])
    total_h = sum(t.height + 22 for _, t in tops) + sum(i.height + 22 for _, i in isos) + pad * 2 + 22
    img = Image.new('RGB', (colw + pad * 2, total_h), (24, 24, 30))
    d = ImageDraw.Draw(img)
    y = pad
    d.text((pad, y), title or m.name, fill=(255, 235, 90), font=font)
    y += 22
    for lab, t in tops + isos:
        d.text((pad, y), lab, fill=(230, 230, 230), font=font)
        y += 14
        img.paste(t, (pad, y))
        y += t.height + 8
    img.save(path)
    return img
