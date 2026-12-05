"""venue のブロック・電車の立体モデル（block model の elements）、blockstate、items 定義、ルートテーブルを生成。
向きの基準は facing=north（使う人が北側に立つ。背面は南 z 大）。"""
import os
from lib import *

# ---------------------------------------------------------------- 素材
WHITE = M('#eef0f2', 'bright'); GRAY = M('#9aa1a9', 'metal'); GRAY_D = M('#5a6068', 'metal'); STEEL = M('#c3c9cf', 'metal')
BLACK = M('#24262c'); GLASS = M('#a9dcef', 'bright'); GLASS_D = M('#4f7c99', 'bright'); RED = M('#d8332a', 'bright')
ORANGE = M('#f08a1c', 'bright'); YELLOW = M('#f7d62b', 'bright'); GREEN = M('#3fb85a', 'bright'); BLUE = M('#2f6fd8', 'bright')
BLUE_D = M('#244a96', 'fabric'); PINK = M('#e8607f', 'bright'); PURPLE = M('#7a45b8', 'bright'); BROWN = M('#8b5a2b', 'grain')
WOOD = M('#c8955a', 'grain'); TAN = M('#e0b273', 'bright'); CREAM = M('#fff2c8', 'bright'); GOLD = M('#f2c230', 'metal')
LEATHER = M('#7a3b22', 'fabric'); RED_V = M('#b02a3a', 'fabric'); STONE = M('#b9bcc2', 'flat'); STONE_D = M('#8c9097', 'flat')
LIME = M('#8fe04a', 'bright'); CYAN = M('#35c6d8', 'bright'); MAGENTA = M('#e03bd0', 'bright'); COLA = M('#5b3015', 'flat')
FACING_Y = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
BS = []  # (name, kind) 生成したブロックの記録


def tex_model(group, boxes, name, kind='block', parent='minecraft:block/block'):
    wjson(os.path.join(ASSETS, 'models', kind, name + '.json'),
          model_json(group, boxes, f'meiwaku:block/{group.name}', parent))


def fv(model_for):
    """facing 4 方向の variants。model_for(facing) は model 名。"""
    return {f'facing={f}': {'model': f'meiwaku:block/{m}', 'y': y} for f, y in FACING_Y.items() for m in [model_for]}


def facing_variants(fn, extra=None):
    """fn(extra_props_dict) -> model 名。extra は {キー文字列: {...}} の列挙。"""
    out = {}
    for f, y in FACING_Y.items():
        for ekey, eprops in (extra or {'': {}}).items():
            key = f'facing={f}' + (',' + ekey if ekey else '')
            out[key] = {'model': 'meiwaku:block/' + fn(eprops), 'y': y}
    return out


def blockstate(name, variants):
    wjson(os.path.join(ASSETS, 'blockstates', name + '.json'), {'variants': variants})


def item_def(name, model):
    wjson(os.path.join(ASSETS, 'items', name + '.json'), {'model': {'type': 'minecraft:model', 'model': model}})


def loot(name, cond_lower=False):
    pool = {'rolls': 1, 'bonus_rolls': 0,
            'conditions': [{'condition': 'minecraft:survives_explosion'}],
            'entries': [{'type': 'minecraft:item', 'name': f'meiwaku:{name}'}]}
    if cond_lower:
        pool['conditions'].append({'condition': 'minecraft:block_state_property', 'block': f'meiwaku:{name}', 'properties': {'upper': 'false'}})
    wjson(os.path.join(DATA, 'loot_table', 'blocks', name + '.json'),
          {'type': 'minecraft:block', 'pools': [pool], 'random_sequence': f'meiwaku:blocks/{name}'})


# ---------------------------------------------------------------- 自動ドア（下・上 × 閉・開）
def auto_door():
    t = TexGroup('auto_door')
    def frame(lower, open_):
        b = []
        b += [(0, 0, 6, 16, 1, 10, GRAY)] if lower else [(0, 15, 6, 16, 16, 10, GRAY)]
        b += [(0, 0, 6, 1, 16, 10, GRAY), (15, 0, 6, 16, 16, 10, GRAY)]
        if not lower:
            b += [(5.5, 11, 4.5, 10.5, 14, 6, BLACK), (7.2, 12, 4.2, 8.8, 13, 4.5, RED)]   # センサー
        if open_:
            b += [(1, 1 if lower else 0, 7, 4, 16 if not lower else 16, 9, GLASS)]
            b += [(1, 1 if lower else 0, 9, 3, 16, 10, GLASS_D)]
        else:
            y1, y2 = (1, 16) if lower else (0, 15)
            b += [(1, y1, 7, 7.8, y2, 9, GLASS), (8.2, y1, 7, 15, y2, 9, GLASS), (7.8, y1, 6.6, 8.2, y2, 9.4, GRAY_D)]
            if lower: b += [(1, 7, 6.8, 7.8, 9, 9.2, ORANGE), (8.2, 7, 6.8, 15, 9, 9.2, ORANGE)]   # 目印の帯
        return b
    names = {}
    for lower in (True, False):
        for open_ in (False, True):
            n = ('auto_door_' + ('lower' if lower else 'upper') + ('_open' if open_ else ''))
            tex_model(t, frame(lower, open_), n)
            names[(lower, open_)] = n
    t.save()
    v = {}
    for f, y in FACING_Y.items():
        for lower in (True, False):
            for open_ in (False, True):
                v[f'facing={f},open={str(open_).lower()},upper={str(not lower).lower()}'] = {'model': 'meiwaku:block/' + names[(lower, open_)], 'y': y}
    blockstate('auto_door', v)
    item_def('auto_door', 'meiwaku:block/auto_door_lower')
    loot('auto_door', True)


def simple_facing(name, boxes, tex=None, item_model=None):
    t = TexGroup(name)
    tex_model(t, boxes(t) if callable(boxes) else boxes, name)
    t.save()
    blockstate(name, facing_variants(lambda e: name))
    item_def(name, 'meiwaku:block/' + (item_model or name))
    loot(name)


def hot_snack_case():
    simple_facing('hot_snack_case', [
        (0, 0, 3, 16, 6, 13, STEEL), (0, 0, 3, 16, 1, 13, GRAY_D),
        (1, 6, 4, 15, 13, 12, GLASS), (0, 13, 3, 16, 14, 13, STEEL),
        (2, 6, 5, 14, 7, 11, ORANGE),
        (3, 7, 6, 6, 9.5, 9, TAN), (4, 9.5, 7, 6.5, 11, 9, TAN), (8, 7, 7, 11, 9.5, 10, TAN), (12, 7, 6, 14, 9, 8, BROWN),
        (6, 14, 6, 10, 16, 8, RED), (7, 14.5, 5.8, 9, 15.5, 6, YELLOW),
        (0, 6, 3, 1, 13, 4, STEEL), (15, 6, 3, 16, 13, 4, STEEL)])


def drink_bar():
    simple_facing('drink_bar', [
        (0, 0, 2, 16, 10, 14, WHITE), (0, 0, 2, 16, 1.5, 14, GRAY_D),
        (0, 10, 2, 16, 11, 7, GRAY_D), (1, 11, 8, 15, 16, 14, GRAY),
        (3, 11, 4.5, 5, 13, 6.5, ORANGE), (6, 11, 4.5, 8, 13, 6.5, GREEN), (9, 11, 4.5, 11, 13, 6.5, COLA), (12, 11, 4.5, 14, 13, 6.5, RED),
        (2, 13, 7, 4, 15, 8.4, ORANGE), (5, 13, 7, 7, 15, 8.4, GREEN), (8, 13, 7, 10, 15, 8.4, COLA), (11, 13, 7, 13, 15, 8.4, RED),
        (5, 11, 2.5, 11, 11.4, 6.5, BLACK), (6.5, 11.4, 3, 9.5, 14, 4, GLASS), (7, 11.4, 3.2, 9, 12.6, 3.8, ORANGE),
        (1, 4, 1.6, 15, 6, 2, BLUE)])


def call_button():
    simple_facing('call_button', [(4, 0, 4, 12, 2, 12, WHITE), (5, 2, 5, 11, 3, 11, GRAY), (6, 3, 6, 10, 4.4, 10, RED), (6.5, 4.4, 6.5, 9.5, 4.8, 9.5, RED)])
    # facing なしのブロックなので blockstate を単一にする
    blockstate('call_button', {'': {'model': 'meiwaku:block/call_button'}})


def noise_meter():
    t = TexGroup('noise_meter')
    angs = [-45, -22.5, 0, 22.5, 45]
    lamp = [GREEN, LIME, YELLOW, ORANGE, RED]
    for lv in range(5):
        b = [(1, 2, 13, 15, 14, 16, BROWN), (2, 3, 12.5, 14, 13, 13, CREAM),
             (2.5, 3.5, 12, 5.5, 5, 12.5, GREEN), (5.5, 3.5, 12, 8.5, 5, 12.5, LIME), (8.5, 3.5, 12, 11.5, 5, 12.5, YELLOW),
             (11.5, 3.5, 12, 13.5, 5, 12.5, ORANGE), (13.5, 3.5, 12, 14, 5, 12.5, RED),
             (7.4, 5, 11.6, 8.6, 7, 12.4, GRAY_D),
             (7.7, 6, 11.7, 8.3, 11.5, 12.1, RED if lv >= 3 else BLACK, (angs[lv], 'z', (8, 6, 12))),
             (6.5, 11.8, 12, 9.5, 12.8, 12.6, lamp[lv]),
             (3, 5.6, 12.1, 5, 6.2, 12.4, GREEN), (11, 5.6, 12.1, 13, 6.2, 12.4, RED)]
        tex_model(t, b, f'noise_meter_{lv}')
    t.save()
    v = {}
    for f, y in FACING_Y.items():
        for lv in range(5):
            v[f'facing={f},level={lv}'] = {'model': f'meiwaku:block/noise_meter_{lv}', 'y': y}
    blockstate('noise_meter', v)
    item_def('noise_meter', 'meiwaku:block/noise_meter_0')
    loot('noise_meter')


def plain(name, boxes):
    t = TexGroup(name)
    tex_model(t, boxes, name)
    t.save()
    blockstate(name, {'': {'model': f'meiwaku:block/{name}'}})
    item_def(name, f'meiwaku:block/{name}')
    loot(name)


def vault_box():
    plain('vault_box', [
        (1, 0, 1, 15, 4, 15, WOOD), (0.5, 4, 0.5, 15.5, 4.6, 15.5, BROWN), (1, 4.6, 1, 15, 8, 15, WOOD),
        (0.5, 8, 0.5, 15.5, 8.6, 15.5, BROWN), (1, 8.6, 1, 15, 12, 15, WOOD),
        (0, 12, 0, 16, 16, 16, LEATHER), (0, 12, 0, 16, 12.5, 16, BROWN), (2, 15.9, 2, 14, 16, 14, RED_V)])


def gym_mat():
    plain('gym_mat', [(0, 0, 0, 16, 5, 16, BLUE_D), (0.4, 4.4, 0.4, 15.6, 5, 15.6, BLUE),
                      (7.4, 0.4, -0.3, 8.6, 2.4, 0.3, YELLOW), (0, 0, 7.6, 0.4, 5, 8.4, GRAY), (15.6, 0, 7.6, 16, 5, 8.4, GRAY)])


def marker():
    plain('train_rail_marker', [(5, 5, 5, 11, 11, 11, MAGENTA), (6, 6, 6, 10, 10, 10, WHITE)])
    os.remove(os.path.join(DATA, 'loot_table', 'blocks', 'train_rail_marker.json'))
    blockstate('train_rail_marker', {f'index={i}': {'model': 'meiwaku:block/train_rail_marker'} for i in range(16)})
    item_def('train_rail_marker', 'minecraft:item/generated'.replace('minecraft:item/generated', 'meiwaku:item/train_rail_marker'))


def ticket_gate():
    t = TexGroup('ticket_gate')
    def base(extra):
        return [(0, 0, 2, 3, 14, 14, GRAY), (13, 0, 2, 16, 14, 14, GRAY), (0, 14, 2, 3, 15, 14, GRAY_D), (13, 14, 2, 16, 15, 14, GRAY_D),
                (0, 0, 2, 3, 1.5, 14, BLACK), (13, 0, 2, 16, 1.5, 14, BLACK),
                (3, 12, 4, 3.8, 14, 7, BLUE), (12.2, 12, 4, 13, 14, 7, BLUE),
                (0.3, 15, 4, 2.7, 15.4, 12, extra), (13.3, 15, 4, 15.7, 15.4, 12, extra),
                (0.4, 9, 2.3, 2.6, 12, 3, BLACK), (13.4, 9, 2.3, 15.6, 12, 3, BLACK)]
    tex_model(t, base(GREEN) + [(3, 7, 4.5, 3.6, 10, 8.5, WHITE), (12.4, 7, 4.5, 13, 10, 8.5, WHITE)], 'ticket_gate_0')
    tex_model(t, base(CYAN) + [(3, 7, 4.5, 3.6, 10, 8.5, WHITE), (12.4, 7, 4.5, 13, 10, 8.5, WHITE)], 'ticket_gate_1')
    tex_model(t, base(RED) + [(3, 3, 6.4, 8, 12, 9.6, RED), (8, 3, 6.4, 13, 12, 9.6, RED), (7.7, 3, 6, 8.3, 12, 10, GRAY_D)], 'ticket_gate_2')
    t.save()
    v = {}
    for f, y in FACING_Y.items():
        for g in range(3):
            v[f'facing={f},gate={g}'] = {'model': f'meiwaku:block/ticket_gate_{g}', 'y': y}
    blockstate('ticket_gate', v)
    item_def('ticket_gate', 'meiwaku:block/ticket_gate_0')
    loot('ticket_gate')


def fountain_core():
    t = TexGroup('fountain_core')
    base = [(3, 0, 3, 13, 2, 13, STONE_D), (4, 2, 4, 12, 3, 12, STONE), (6, 3, 6, 10, 8, 10, STONE), (5, 8, 5, 11, 9, 11, STONE_D),
            (7, 9, 7, 9, 11, 9, STEEL), (6.5, 10.5, 6.5, 9.5, 11, 9.5, GRAY), (7.4, 11, 7.4, 8.6, 11.6, 8.6, CYAN)]
    tex_model(t, base, 'fountain_core')
    tex_model(t, base[:-1] + [(6.5, 10.5, 6.5, 9.5, 11.4, 9.5, COLA), (7.4, 11.4, 7.4, 8.6, 12.4, 8.6, COLA)], 'fountain_core_loaded')
    t.save()
    blockstate('fountain_core', {'phase=0': {'model': 'meiwaku:block/fountain_core'},
                                 'phase=1': {'model': 'meiwaku:block/fountain_core_loaded'},
                                 'phase=2': {'model': 'meiwaku:block/fountain_core_loaded'}})
    item_def('fountain_core', 'meiwaku:block/fountain_core')
    loot('fountain_core')


def ufo_catcher():
    t = TexGroup('ufo_catcher')
    lower = [(0, 0, 0, 16, 10, 16, PURPLE), (0, 0, 0, 16, 1.5, 16, BLACK), (1, 10, 0, 15, 12, 6, BLACK), (0, 12, 0, 16, 16, 2, PURPLE),
             (3.5, 12, 2.5, 4.5, 15, 3.5, GRAY), (3, 15, 2, 5, 16, 4, RED), (8, 12, 2.5, 10, 12.6, 4.5, GREEN), (11, 12, 2.5, 13, 12.6, 4.5, YELLOW),
             (5, 1.5, -0.4, 11, 6, 0.4, BLACK), (6, 2.5, -0.6, 10, 5, -0.4, GRAY_D), (12, 6, -0.3, 14, 7.6, 0.3, YELLOW),
             (0, 12, 2, 16, 16, 16, PURPLE), (1, 12.2, 2.2, 15, 16, 15.8, BLACK)]
    # 下半分の上側は「操作盤」。実際のガラスの筐体は上半分。
    lower = lower[:-2] + [(0, 10, 6, 16, 16, 16, PURPLE)]
    prizes = [(2, 2, 2, 5, 5, 5, PINK), (6, 2, 3, 9, 6, 6, YELLOW), (10, 2, 2, 14, 4, 5, CYAN), (2, 2, 8, 6, 6, 12, ORANGE), (8, 2, 9, 11, 5, 12, LIME),
              (12, 2, 9, 14, 5, 13, RED), (4, 2, 12, 8, 4, 14, BLUE)]
    def upper(crane):
        b = [(0, 0, 0, 1, 16, 1, PINK), (15, 0, 0, 16, 16, 1, PINK), (0, 0, 15, 1, 16, 16, PINK), (15, 0, 15, 16, 16, 16, PINK),
             (0, 15, 0, 16, 16, 16, PINK), (0, 0, 0, 16, 1.5, 16, BLACK),
             (1, 1.5, 0.4, 15, 15, 1, GLASS), (1, 1.5, 15, 15, 15, 15.6, GLASS), (0.4, 1.5, 1, 1, 15, 15, GLASS), (15, 1.5, 1, 15.6, 15, 15, GLASS),
             (1, 13.4, 7, 15, 14.6, 9, GRAY)] + [(x1, y1 + 0.0, z1, x2, y2, z2, m) for (x1, y1, z1, x2, y2, z2, m) in prizes]
        cx = [3.5, 8.0, 12.0][crane]
        top = [12.0, 5.0, 11.0][crane]       # 爪の本体の下面の高さ
        b += [(cx - 0.4, top + 1.6, 7.6, cx + 0.4, 13.4, 8.4, STEEL), (cx - 1.8, top, 6.2, cx + 1.8, top + 1.6, 9.8, GRAY_D),
              (cx - 2.4, top - 2.2, 6.2, cx - 1.6, top, 9.8, STEEL), (cx + 1.6, top - 2.2, 6.2, cx + 2.4, top, 9.8, STEEL)]
        if crane == 2: b += [(cx - 1.4, top - 3.0, 7, cx + 1.4, top - 0.6, 9, PINK)]
        return b
    tex_model(t, lower, 'ufo_catcher_lower')
    for c in range(3): tex_model(t, upper(c), f'ufo_catcher_upper_{c}')
    t.save()
    v = {}
    for f, y in FACING_Y.items():
        for c in range(3):
            v[f'crane={c},facing={f},upper=false'] = {'model': 'meiwaku:block/ufo_catcher_lower', 'y': y}
            v[f'crane={c},facing={f},upper=true'] = {'model': f'meiwaku:block/ufo_catcher_upper_{c}', 'y': y}
    blockstate('ufo_catcher', v)
    item_def('ufo_catcher', 'meiwaku:block/ufo_catcher_lower')
    loot('ufo_catcher', True)


def punching_machine():
    simple_facing('punching_machine', [
        (1, 0, 1, 15, 2, 15, BLACK), (3, 2, 7, 13, 14, 15, RED), (3, 14, 5, 13, 16, 15, RED),
        (4, 3, 5.4, 12, 11, 7, YELLOW), (5, 4, 5, 11, 10, 5.4, ORANGE), (6.5, 5.5, 4.6, 9.5, 8.5, 5, RED),
        (4, 11.5, 5, 12, 15, 7, BLACK), (5, 12.2, 4.6, 6, 14.4, 5, RED), (7, 12.2, 4.6, 8, 14.4, 5, RED), (9, 12.2, 4.6, 10, 14.4, 5, RED), (11, 12.2, 4.6, 12, 14.4, 5, RED),
        (2, 0, 3, 3, 5, 7, GRAY_D), (13, 0, 3, 14, 5, 7, GRAY_D)])


def medal_pusher():
    simple_facing('medal_pusher', [
        (0, 0, 0, 16, 8, 16, BLUE), (0, 0, 0, 16, 1.5, 16, BLACK), (0, 8, 0, 16, 9, 16, BLUE_D),
        (0.5, 9, 0.5, 15.5, 14, 1.2, GLASS), (0.5, 9, 14.8, 15.5, 14, 15.5, GLASS), (0.5, 9, 1.2, 1.2, 14, 14.8, GLASS), (14.8, 9, 1.2, 15.5, 14, 14.8, GLASS),
        (0, 14, 0, 16, 14.8, 16, PURPLE), (1, 9, 2, 15, 9.8, 5, STEEL), (2, 9.8, 6, 14, 10.6, 14, GOLD), (4, 10.6, 8, 12, 11.4, 13, GOLD),
        (3, 9.8, 5.5, 5.5, 10.4, 6.5, GOLD), (9, 9.8, 5.5, 11, 10.4, 6.5, GOLD),
        (5, 3, -0.4, 11, 6, 0.4, BLACK), (7.4, 4.0, -0.6, 8.6, 5.5, -0.4, GRAY_D), (2, 2, -0.3, 4, 3.6, 0.3, GOLD), (12, 2, -0.3, 14, 3.6, 0.3, GOLD)])


def movie_seat():
    simple_facing('movie_seat', [
        (2, 0, 2, 14, 4, 14, BLACK), (1, 4, 1, 15, 8, 14, RED_V), (1, 8, 1, 15, 9, 13, RED_V),
        (1, 9, 11, 15, 17, 15, RED_V), (2, 10, 10.6, 14, 16, 11, RED), (0, 4, 1, 1, 10, 14, BLACK), (15, 4, 1, 16, 10, 14, BLACK),
        (14.2, 10, 3, 15, 10.6, 6, GRAY_D)])


def movie_screen():
    simple_facing('movie_screen', [
        (0, 0, 14, 16, 16, 16, BLACK), (0, 14, 12, 16, 16, 16, RED_V), (0, 0, 12, 16, 2, 16, RED_V), (0, 2, 12, 2, 14, 16, RED_V), (14, 2, 12, 16, 14, 16, RED_V),
        (2, 12, 12.4, 14, 12.8, 13, GOLD), (2, 3.2, 12.4, 14, 3.6, 13, GOLD), (2, 3.6, 12.4, 2.4, 12.4, 13, GOLD), (13.6, 3.6, 12.4, 14, 12.4, 13, GOLD),
        (2.4, 3.6, 13, 13.6, 12.4, 14, M('#dfe6ee', 'bright'))])


# ---------------------------------------------------------------- 電車（item モデル。区画 3 ブロック長 × 幅 3 × 高さ 3、範囲 -16〜32）
def train():
    t = TexGroup('train')
    W = M('#e9edf0', 'bright'); R = M('#98a4b0', 'metal'); G = GLASS_D; D = M('#2a2d33'); F = M('#6b6f77', 'metal')
    WHITE_RING = M('#f4f4f4', 'bright'); DOOR = M('#c6ced6', 'metal'); IN = M('#3a3f48'); SEAT = M('#2f5fa8', 'fabric'); LAMP = M('#fff6d0', 'bright'); STR = ORANGE
    X0, X1, Z0, Z1, Y0, Y1 = -16, 32, -16, 32, -16, 32

    def wall(side, door_state):
        """side=+1 東（x=30..32）/ -1 西（x=-16..-14）。door_state: closed/half/open"""
        xa, xb = (30, 32) if side > 0 else (-16, -14)
        xi = (xa + 0.0, xb) if side > 0 else (xa, xb)
        out = []
        for (za, zb) in ((-16, -10), (4, 12), (26, 32)):          # 柱
            out.append((xa, Y0, za, xb, 29, zb, W))
        out.append((xa, 24, -10, xb, 29, 4, W)); out.append((xa, 24, 12, xb, 29, 26, W))   # ドア上の帯
        for (za, zb) in ((-14.5, -11.5), (5.5, 10.5), (27.5, 30.5)):   # 柱の窓
            ox = (xb, xb + 0.3) if side > 0 else (xa - 0.3, xa)
            out.append((ox[0], -2, za, ox[1], 20, zb, G))
        # オレンジの帯（柱）
        for (za, zb) in ((-16, -10), (4, 12), (26, 32)):
            ox = (xb, xb + 0.3) if side > 0 else (xa - 0.3, xa)
            out.append((ox[0], 6, za, ox[1], 10, zb, STR))
        for (z0, z1) in ((-10, 4), (12, 26)):
            if door_state == 'closed':
                out.append((xa, Y0, z0, xb, 24, z1, DOOR))
                ox = (xb, xb + 0.3) if side > 0 else (xa - 0.3, xa)
                out.append((ox[0], -2, z0 + 3, ox[1], 20, z1 - 3, G)); out.append((ox[0], 6, z0, ox[1], 10, z1, STR))
                out.append((ox[0], Y0, (z0 + z1) / 2 - 0.3, ox[1], 24, (z0 + z1) / 2 + 0.3, R))
            elif door_state == 'half':
                zc = (z0 + z1) / 2
                out.append((xa, Y0, z0, xb, 24, zc - 3.5, DOOR)); out.append((xa, Y0, zc + 3.5, xb, 24, z1, DOOR))
                ox = (xb, xb + 0.3) if side > 0 else (xa - 0.3, xa)
                out.append((ox[0], 6, z0, ox[1], 10, zc - 3.5, STR)); out.append((ox[0], 6, zc + 3.5, ox[1], 10, z1, STR))
            else:   # open: 戸は柱の戸袋へ
                ox = (xa - 0.4, xa) if side > 0 else (xb, xb + 0.4)
                out.append((ox[0], Y0, z0 - 0.0, ox[1], 24, z0 + 1.6, DOOR)); out.append((ox[0], Y0, z1 - 1.6, ox[1], 24, z1, DOOR))
                out.append((xa, Y0, z0, xb, -13, z1, F))                                   # 敷居
        return out

    def interior():
        """日本の通勤電車: 左右の壁沿いに長いベンチ（ロングシート）。座る人は車内の中央（反対側の壁）を向く。ドアの所は座席なし。
        背もたれは壁側（東は x=28〜30、西は x=-14〜-12）、座面は壁から中央へ張り出す。"""
        out = [(X0, Y0, Z0, X1, -13, Z1, F)]
        for (za, zb) in ((-16, -10), (4, 12), (26, 32)):       # ドアとドアの間・車端（柱の間）だけが座席
            out.append((21, -13, za, 30, -11, zb, D))             # 東: 座面の下の台
            out.append((21.5, -11, za, 28, -7.5, zb, SEAT))       # 座面（中央側へ張り出す）
            out.append((28, -11, za, 30, 7, zb, SEAT))            # 背もたれ（壁側）
            out.append((-14, -13, za, -5, -11, zb, D))            # 西
            out.append((-12, -11, za, -5.5, -7.5, zb, SEAT))
            out.append((-14, -11, za, -12, 7, zb, SEAT))
        # 天井の手すり（長手方向）とつり革（座席の前の列とドア前）
        out += [(5.2, 25, Z0, 5.8, 25.6, Z1, R), (10.2, 25, Z0, 10.8, 25.6, Z1, R)]
        for zc in (-12, -6, 0, 6, 12, 18, 24, 30):
            for xc in (5.5, 10.5):
                out.append((xc - 0.12, 15, zc - 0.12, xc + 0.12, 25, zc + 0.12, R))                 # ひも
                out.append((xc - 0.9, 13.4, zc - 0.5, xc + 0.9, 15.2, zc + 0.5, WHITE_RING))     # 輪
        for zc in (-10, 4, 12, 26):                                # 座席の端（ドア側）の縦の手すり。天井の手すりまで届く
            out.append((20.3, -13, zc - 0.3, 21.0, 25.6, zc + 0.3, R)); out.append((-5.0, -13, zc - 0.3, -4.3, 25.6, zc + 0.3, R))
        return out

    def fx(x):
        """側面の出っ張り（x=32.3 / -16.3）をモデルの有効範囲 -16〜32 に収める（範囲外だとモデルが読めず紫黒になる）。"""
        if x > 30: return 30 + (x - 30) * (2.0 / 2.3)
        if x < -14: return -14 + (x + 14) * (2.0 / 2.3)
        return x

    def fz_front(z):
        return -14 + (z + 14) * (2.0 / 2.6) if z < -14 else z

    def fit(boxes, front=False):
        out = []
        for b in boxes:
            b = list(b)
            b[0], b[3] = fx(b[0]), fx(b[3])
            if front: b[2], b[5] = fz_front(b[2]), fz_front(b[5])
            out.append(tuple(b))
        return out

    def roof():
        return [(X0, 29, Z0, X1, 31, Z1, W), (-12, 31, Z0, 28, 32, Z1, R), (-14, 28.4, Z0, 30, 29, Z1, LAMP), (X0, 29, Z0, X0 + 1, 31, Z1, STR), (X1 - 1, 29, Z0, X1, 31, Z1, STR)]

    def body(state):
        return interior() + roof() + wall(1, state) + wall(-1, state)

    for st in ('closed', 'half', 'open'):
        wjson(os.path.join(ASSETS, 'models', 'item', f'train_body_{st}.json'), model_json(t, fit(body(st)), 'meiwaku:item/train', None))
        item_def(f'train_body_{st}', f'meiwaku:item/train_body_{st}')
    # 先頭車（前面 z=-16 側が運転台）
    cab = interior() + roof()
    cab += [(30, Y0, -16, 32, 29, 4, W), (-16, Y0, -16, -14, 29, 4, W)]
    cab += [(30.0, Y0, 12, 32, 24, 26, DOOR), (-16, Y0, 12, -14, 24, 26, DOOR), (30, 24, 4, 32, 29, 32, W), (-16, 24, 4, -14, 29, 32, W),
            (30, Y0, 4, 32, 29, 12, W), (-16, Y0, 4, -14, 29, 12, W), (30, Y0, 26, 32, 29, 32, W), (-16, Y0, 26, -14, 29, 32, W)]
    cab += [(32, 6, -16, 32.3, 10, 32, STR), (-16.3, 6, -16, -16, 10, 32, STR)]
    cab += [(X0, Y0, -16, X1, 29, -14, W), (X0, Y0, -16.4, X1, -8, -14, STR), (-12, 6, -16.4, 28, 10, -14, STR),
            (-11, 11, -16.4, 27, 25, -14.0, G), (-1, 11, -16.6, 17, 25, -16.4, D),
            (-14, -6, -16.6, -8, -2, -16.4, YELLOW), (24, -6, -16.6, 30, -2, -16.4, YELLOW), (-8, 26, -16.4, 24, 29, -14, D), (-2, 26.4, -16.6, 18, 28.6, -16.4, ORANGE),
            (-16, Y0, -16.5, 32, -13, -14, D)]
    wjson(os.path.join(ASSETS, 'models', 'item', 'train_cab.json'), model_json(t, fit(cab, True), 'meiwaku:item/train', None))
    item_def('train_cab', 'meiwaku:item/train_cab')
    t.save('item')


def main():
    for fn in (auto_door, hot_snack_case, drink_bar, call_button, noise_meter, vault_box, gym_mat, marker, ticket_gate,
               fountain_core, movie_seat, movie_screen, train):
        fn()
    import gen_arcade
    gen_arcade.main()    # ufo_catcher / punching_machine / medal_pusher（作り直し版）
    print('models done')


if __name__ == '__main__':
    main()
