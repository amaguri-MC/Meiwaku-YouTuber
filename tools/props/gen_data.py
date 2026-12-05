"""items 定義・モデル(平面)・lang・サウンド断片・レシピ・ルートテーブル・タグを生成。"""
import json, os
from lib import ASSETS, DATA, ROOT, mk

FLAT_ITEMS = ['mentos', 'cola', 'whoopee_cushion', 'banana_peel', 'toy_spider', 'air_horn', 'party_popper',
              'paint_balloon', 'megaphone', 'fire_extinguisher']
BLOCK_ITEMS = ['product_shelf', 'chair', 'office_chair', 'sofa', 'school_chair', 'office_desk', 'teacher_desk',
               'cash_register', 'copy_machine', 'cola_bottle']
# アイテムとして平面ドット絵を使うブロック（インベントリ表示はドット絵）
FLAT_BLOCKS = ['whoopee_cushion', 'banana_peel', 'toy_spider']
ITEM_3D_MODEL = {'product_shelf': 'product_shelf_snack', 'cash_register': 'cash_register', 'cola_bottle': 'cola_bottle'}


def wjson(path, obj):
    with open(mk(path), 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent='\t')


def item_def(model):
    return {'model': {'type': 'minecraft:model', 'model': model}}


def main():
    # ---- items/*.json と平面モデル
    for n in FLAT_ITEMS:
        wjson(f'{ASSETS}/items/{n}.json', item_def(f'meiwaku:item/{n}'))
        parent = 'minecraft:item/handheld' if n in ('megaphone', 'fire_extinguisher', 'air_horn') else 'minecraft:item/generated'
        wjson(f'{ASSETS}/models/item/{n}.json', {'parent': parent, 'textures': {'layer0': f'meiwaku:item/{n}'}})
    wjson(f'{ASSETS}/items/shopping_cart.json', item_def('meiwaku:item/shopping_cart'))
    for n in BLOCK_ITEMS:
        if n in FLAT_BLOCKS:
            continue
        wjson(f'{ASSETS}/items/{n}.json', item_def('meiwaku:block/' + ITEM_3D_MODEL.get(n, n)))
    for n in FLAT_BLOCKS:
        pass  # FLAT_ITEMS に含まれている（上で生成済み）
    # product_shelf のアイテム（block モデルを参照）。cash_register はクローズ状態
    # ---- lang（日本語のみ）
    names = {
        'mentos': 'メントス', 'cola': 'コーラ', 'whoopee_cushion': 'ブーブークッション', 'shopping_cart': 'ショッピングカート',
        'banana_peel': 'バナナの皮', 'air_horn': 'エアホーン', 'party_popper': 'クラッカー', 'paint_balloon': 'ペンキ風船',
        'toy_spider': 'おもちゃのクモ', 'megaphone': '拡声器', 'fire_extinguisher': '消火器',
        'product_shelf': '商品棚', 'chair': '椅子', 'office_chair': 'オフィスチェア', 'sofa': 'ソファ',
        'school_chair': '学校の椅子', 'office_desk': 'オフィスデスク', 'teacher_desk': '先生の机',
        'cash_register': 'レジ', 'copy_machine': 'コピー機', 'cola_bottle': '置いたコーラ',
    }
    lang = {}
    for k, v in names.items():
        lang[f'item.meiwaku.{k}'] = v
        if k in BLOCK_ITEMS or k in FLAT_BLOCKS:
            lang[f'block.meiwaku.{k}'] = v
    lang['entity.meiwaku.shopping_cart'] = 'ショッピングカート'
    lang['entity.meiwaku.seat'] = '座席'
    lang['entity.meiwaku.paint_balloon'] = 'ペンキ風船'
    lang.update({
        'meiwaku.props.megaphone.ready': '拡声器：次のチャットを大声で叫ぶ！',
        'meiwaku.props.megaphone.shout': '%s：%s',
        'meiwaku.props.shelf.take': '%sを1個取った',
        'meiwaku.props.shelf.cycled': '商品棚の商品を切り替えた：%s',
        'meiwaku.props.cart.pickup': 'カートを回収した',
        'meiwaku.props.seat.occupied': 'すでに誰かが座っている',
        'meiwaku.props.cola.foam': 'シュワシュワ…！',
        'meiwaku.props.rocket': '人間ロケット発射！',
        'meiwaku.props.product.snack': 'お菓子', 'meiwaku.props.product.drink': '飲み物',
        'meiwaku.props.product.cola': 'コーラ', 'meiwaku.props.product.toy': 'おもちゃ',
        'meiwaku.props.product.toilet_paper': 'トイレットペーパー', 'meiwaku.props.product.veggie': '野菜',
        'meiwaku.props.product.appliance': '家電', 'meiwaku.props.product.empty': '空',
    })
    for k, v in {'whoopee': 'ブーッ！', 'airhorn': 'エアホーンが鳴る', 'cart_roll': 'カートが走る', 'crash': 'ガシャーン！',
                 'fizz': 'コーラが泡立つ', 'geyser': 'コーラが噴射する', 'jet': '噴射音', 'megaphone': '拡声器',
                 'paper': '紙が舞う', 'popper': 'パーン！', 'register': 'チーン！', 'slip': 'ツルッ！', 'splat': 'ベチャッ！'}.items():
        lang[f'meiwaku.props.sub.{k}'] = v
    wjson(f'{ROOT}/agent/lang/props.json', lang)
    # ---- タグ
    wjson(f'{DATA}/tags/block/seats.json', {'values': [
        'meiwaku:chair', 'meiwaku:office_chair', 'meiwaku:sofa', 'meiwaku:school_chair',
        'meiwaku:whoopee_cushion', '#minecraft:stairs']})
    # ---- ルートテーブル（自分自身をドロップ）
    for n in BLOCK_ITEMS + FLAT_BLOCKS:
        wjson(f'{DATA}/loot_table/blocks/{n}.json', {
            'type': 'minecraft:block',
            'pools': [{'rolls': 1, 'bonus_rolls': 0, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
                       'entries': [{'type': 'minecraft:item', 'name': f'meiwaku:{n}'}]}],
            'random_sequence': f'meiwaku:blocks/{n}'})
    # ---- レシピ
    def shaped(name, pattern, key, count=1):
        wjson(f'{DATA}/recipe/{name}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc',
              'pattern': pattern, 'key': key, 'result': {'id': f'meiwaku:{name}', 'count': count}})

    def shapeless(name, ings, count=1):
        wjson(f'{DATA}/recipe/{name}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
              'ingredients': ings, 'result': {'id': f'meiwaku:{name}', 'count': count}})

    P = '#minecraft:planks'
    shapeless('mentos', ['minecraft:sugar', 'minecraft:sugar', 'minecraft:paper'], 4)
    shapeless('cola', ['minecraft:glass_bottle', 'minecraft:sugar', 'minecraft:cocoa_beans'], 1)
    shapeless('whoopee_cushion', ['minecraft:leather', 'minecraft:leather', 'minecraft:bone_meal'])
    shaped('shopping_cart', ['I  ', 'III', 'N N'], {'I': 'minecraft:iron_ingot', 'N': 'minecraft:iron_nugget'})
    shapeless('banana_peel', ['minecraft:yellow_dye', 'minecraft:paper'])
    shapeless('air_horn', ['minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:copper_ingot', 'minecraft:redstone'])
    shapeless('party_popper', ['minecraft:paper', 'minecraft:gunpowder', 'minecraft:yellow_dye'], 2)
    shapeless('paint_balloon', ['minecraft:paper', 'minecraft:string', 'minecraft:red_dye', 'minecraft:blue_dye'], 2)
    shapeless('toy_spider', ['minecraft:string', 'minecraft:string', 'minecraft:black_dye', 'minecraft:spider_eye'])
    shaped('megaphone', ['II ', 'III', ' I '], {'I': 'minecraft:iron_ingot'})
    shaped('fire_extinguisher', [' N ', 'IRI', 'III'], {'N': 'minecraft:iron_nugget', 'I': 'minecraft:iron_ingot', 'R': 'minecraft:red_dye'})
    shaped('chair', ['P  ', 'PPP', 'S S'], {'P': P, 'S': 'minecraft:stick'})
    shapeless('office_chair', ['meiwaku:chair', 'minecraft:iron_ingot', 'minecraft:black_wool'])
    shaped('sofa', ['RRR', 'PPP', 'P P'], {'R': 'minecraft:red_wool', 'P': P})
    shaped('school_chair', ['P  ', 'PPP', 'N N'], {'P': P, 'N': 'minecraft:iron_nugget'})
    shaped('office_desk', ['PPP', 'P P', 'S S'], {'P': P, 'S': 'minecraft:stick'})
    shaped('teacher_desk', ['PPP', 'PCP', 'P P'], {'P': P, 'C': 'minecraft:chest'})
    shaped('cash_register', ['III', 'IRI', 'ICI'], {'I': 'minecraft:iron_ingot', 'R': 'minecraft:redstone', 'C': 'minecraft:chest'})
    shaped('copy_machine', ['III', 'IGI', 'IPI'], {'I': 'minecraft:iron_ingot', 'G': 'minecraft:glass_pane', 'P': 'minecraft:paper'})
    shaped('product_shelf', ['PSP', 'PSP', 'PSP'], {'P': P, 'S': 'minecraft:stick'})
    shapeless('cola_bottle', ['meiwaku:cola'])
    print('data ok')


if __name__ == '__main__':
    main()
