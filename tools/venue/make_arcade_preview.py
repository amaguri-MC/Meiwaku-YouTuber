"""ゲーセン筐体3種の3方向プレビュー（UV どおりにテクスチャを貼る描画）→ agent/tasks/venue/arcade_preview.png"""
import os
from PIL import Image, ImageDraw, ImageFont
from lib import ASSETS, TASKDIR, mk
import preview

B = lambda n: os.path.join(ASSETS, 'models', 'block', n + '.json')
MODELS = [('ufo_catcher (crane idle)', [(B('ufo_catcher_lower'), 0), (B('ufo_catcher_upper_0'), 16)], 60.0),
          ('ufo_catcher (crane down)', [(B('ufo_catcher_lower'), 0), (B('ufo_catcher_upper_1'), 16)], 60.0),
          ('punching_machine', [(B('punching_machine'), 0)], 34.0),
          ('medal_pusher', [(B('medal_pusher'), 0)], 34.0)]
ROTS = [2, 3, 1]   # 正面寄り・右から・左から


def main():
    cell = 300
    im = Image.new('RGBA', (cell * len(ROTS), (cell + 20) * len(MODELS)), (150, 205, 235, 255))
    d = ImageDraw.Draw(im)
    font = ImageFont.load_default()
    for r, (label, models, span) in enumerate(MODELS):
        for c, rot in enumerate(ROTS):
            x, y = c * cell, r * (cell + 20)
            d.rectangle([x + 2, y + 2, x + cell - 3, y + cell + 16], fill=(120, 185, 215, 255), outline=(255, 255, 255, 255))
            img = preview.render_textured(models, size=cell - 8, rot=rot, span=span)
            im.paste(img, (x + 4, y + 2), img)
            d.text((x + 8, y + cell + 4), f'{label}  view {c + 1}', fill=(255, 255, 255, 255), font=font)
    im.save(mk(os.path.join(TASKDIR, 'arcade_preview.png')))
    print('arcade_preview', im.size)


if __name__ == '__main__':
    main()
