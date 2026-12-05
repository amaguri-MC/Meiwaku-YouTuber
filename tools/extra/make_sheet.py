"""全アイテム・ブロックを並べた sheet.png（agent/tasks/extra/）を出力。平面アイテム=ドット絵、立体=UV どおりのアイソメ図。"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image, ImageDraw, ImageFont
from lib import ASSETS, TASKDIR, mk
import preview

FLAT = ['pa_microphone', 'staff_uniform', 'slime_bucket', 'smoke_bomb', 'trash_bag']
MODELS = [('block', 'pa_console', '放送卓 pa_console'), ('block', 'elevator_panel', '操作盤 elevator_panel'),
          ('block', 'alarm_clock', '目覚まし alarm_clock'), ('block', 'alarm_clock_ringing', '鳴動中 (ringing=true)'),
          ('item', 'rolling_chair', '椅子 rolling_chair'), ('item', 'cardboard_box', '段ボール箱 cardboard_box'),
          ('block', 'slime_floor', 'スライム床 slime_floor'),
          ('block', 'trash_can', '空き缶 trash kind=can'), ('block', 'trash_paper', '紙くず kind=paper'),
          ('block', 'trash_bottle', 'ペットボトル kind=bottle'), ('block', 'trash_snack', 'お菓子の袋 kind=snack')]
FONT = '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'


def equip_mock(name):
    """装備テクスチャを体（胴 8x12x4）/頭（8x8x8）に貼った見た目の確認用モデル。"""
    face = lambda uv: {'uv': uv, 'texture': '#0'}
    ref = 'meiwaku:entity/equipment/humanoid/' + name
    if name == 'staff_uniform':
        els = [{'from': [4, 0, 6], 'to': [12, 12, 10], 'faces': {'north': face([20, 20, 28, 32]), 'east': face([28, 20, 32, 32]), 'up': face([20, 16, 28, 20])}}]
    else:
        els = [{'from': [3.5, 0, 3.5], 'to': [12.5, 9, 12.5], 'faces': {'north': face([8, 8, 16, 16]), 'east': face([16, 8, 24, 16]), 'up': face([8, 0, 16, 8])}}]
    return {'texture_size': [64, 32], 'textures': {'0': ref, 'particle': ref}, 'elements': els}


def main():
    cell, cols = 176, 4
    font = ImageFont.truetype(FONT, 13) if os.path.exists(FONT) else ImageFont.load_default()
    entries = [('flat', n, n) for n in FLAT] + [('model', f'{k}/{n}', lab) for k, n, lab in MODELS] + [('equip', n, '装備 ' + n) for n in ('staff_uniform', 'cardboard_box')]
    rows = (len(entries) + cols - 1) // cols
    BG = (92, 160, 96, 255)
    im = Image.new('RGBA', (cols * cell, rows * (cell + 22)), BG)
    d = ImageDraw.Draw(im)
    for i, (kind, ident, label) in enumerate(entries):
        x, y = (i % cols) * cell, (i // cols) * (cell + 22)
        d.rectangle([x + 3, y + 3, x + cell - 4, y + cell + 17], fill=(60, 120, 70, 255), outline=(255, 255, 255, 255))
        if kind == 'flat':
            t = Image.open(os.path.join(ASSETS, 'textures', 'item', ident + '.png')).convert('RGBA').resize((128, 128), Image.NEAREST)
            im.paste(t, (x + 24, y + 12), t)
        elif kind == 'model':
            sub, name = ident.split('/')
            r = preview.render_model(os.path.join(ASSETS, 'models', sub, name + '.json'), size=cell - 12)
            if name == 'slime_floor':
                # 薄い膜なので拡大して床の上に敷いたように見せる
                r = preview.render_model(os.path.join(ASSETS, 'models', sub, name + '.json'), size=cell - 12, sc=11.0)
            im.paste(r, (x + 6, y + 4), r)
        else:
            r = preview.render_model(equip_mock(ident), size=cell - 12)
            im.paste(r, (x + 6, y + 4), r)
        d.text((x + 8, y + cell - 2), label, fill=(255, 255, 255, 255), font=font)
    path = mk(os.path.join(TASKDIR, 'sheet.png'))
    im.save(path)
    print('sheet', im.size, len(entries), path)


if __name__ == '__main__':
    main()
