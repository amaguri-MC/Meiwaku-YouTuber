"""全アイテム・ブロック・電車を並べた sheet.png（agent/tasks/venue/）を出力。平面アイテム=ドット絵、ブロック・電車=モデルのアイソメ図。"""
import os
from PIL import Image, ImageDraw, ImageFont
from lib import ASSETS, TASKDIR, mk
import preview

FLAT = ['medal', 'karaage', 'nikuman', 'drink_cup', 'mystery_drink', 'train_rail_marker']
BLOCKS = ['auto_door_lower', 'auto_door_upper', 'auto_door_lower_open', 'hot_snack_case', 'drink_bar', 'call_button', 'noise_meter_0', 'noise_meter_2', 'noise_meter_4',
          'vault_box', 'gym_mat', 'ticket_gate_0', 'ticket_gate_2', 'fountain_core', 'fountain_core_loaded', 'ufo_catcher_lower', 'ufo_catcher_upper_0',
          'ufo_catcher_upper_1', 'ufo_catcher_upper_2', 'punching_machine', 'medal_pusher', 'movie_seat', 'movie_screen']
TRAINS = ['train_body_closed', 'train_body_half', 'train_body_open', 'train_cab']


def main():
    cell, cols = 112, 6
    entries = [('item', n, n) for n in FLAT] + [('block', n, n) for n in BLOCKS] + [('train', n, n) for n in TRAINS]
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
        elif kind == 'block':
            r = preview.render_model(os.path.join(ASSETS, 'models', 'block', model + '.json'), size=104, rot=2)
            im.paste(r, (x + 4, y + 2), r)
        else:
            r = preview.render_model(os.path.join(ASSETS, 'models', 'item', model + '.json'), size=104, rot=1, span=84.0)
            im.paste(r, (x + 4, y + 2), r)
        d.text((x + 6, y + cell - 2), ident, fill=(255, 255, 255, 255), font=font)
    im.save(mk(os.path.join(TASKDIR, 'sheet.png')))
    print('sheet', im.size, len(entries))


if __name__ == '__main__':
    main()
