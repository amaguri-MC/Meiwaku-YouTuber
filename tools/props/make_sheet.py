"""全アイテムを並べた sheet.png（agent/tasks/props/）を出力。平面アイテム=ドット絵、ブロック=モデルのアイソメ図。"""
import os, json
from PIL import Image, ImageDraw, ImageFont
from lib import ASSETS, TASKDIR, mk
import preview

FLAT = ['mentos', 'cola', 'whoopee_cushion', 'banana_peel', 'toy_spider', 'air_horn', 'party_popper',
        'paint_balloon', 'megaphone', 'fire_extinguisher']
BLOCKS = ['product_shelf:product_shelf_snack', 'product_shelf:product_shelf_cola', 'product_shelf:product_shelf_toy',
          'product_shelf:product_shelf_appliance', 'chair', 'office_chair', 'sofa', 'school_chair', 'office_desk',
          'teacher_desk', 'cash_register', 'cash_register:cash_register_open', 'copy_machine', 'cola_bottle',
          'cola_bottle:cola_bottle_foam', 'whoopee_cushion', 'banana_peel', 'toy_spider', 'shopping_cart:@item']


def main():
    cell, cols = 112, 6
    entries = [('item', n, n) for n in FLAT] + [('block', b.split(':')[0], b.split(':')[-1]) for b in BLOCKS]
    rows = (len(entries) + cols - 1) // cols
    im = Image.new('RGBA', (cols * cell, rows * (cell + 16)), (92, 160, 96, 255))
    d = ImageDraw.Draw(im)
    font = ImageFont.load_default()
    for i, (kind, ident, model) in enumerate(entries):
        x, y = (i % cols) * cell, (i // cols) * (cell + 16)
        d.rectangle([x + 2, y + 2, x + cell - 3, y + cell + 12], fill=(60, 120, 70, 255), outline=(255, 255, 255, 255))
        if kind == 'item':
            t = Image.open(os.path.join(ASSETS, 'textures', 'item', ident + '.png')).convert('RGBA').resize((80, 80), Image.NEAREST)
            im.paste(t, (x + 16, y + 8), t)
        else:
            if model == '@item':
                path = os.path.join(ASSETS, 'models', 'item', 'shopping_cart.json')
            else:
                path = os.path.join(ASSETS, 'models', 'block', model + '.json')
            r = preview.render_model(path, size=104, rot=2)
            im.paste(r, (x + 4, y + 2), r)
        d.text((x + 6, y + cell - 2), ident if (kind == 'item' or model == '@item') else model, fill=(255, 255, 255, 255), font=font)
    im.save(mk(os.path.join(TASKDIR, 'sheet.png')))
    print('sheet', im.size, len(entries))


if __name__ == '__main__':
    main()
