"""電車の車内が見える断面図（屋根なし・壁を低く切った状態）を3方向で → agent/tasks/venue/train_preview.png
ロングシート（左右の壁沿い・座る人は中央を向く）、つり革、手すり、ドア部分は座席なしを確認する。"""
import copy, json, os
from PIL import Image, ImageDraw, ImageFont
from lib import ASSETS, TASKDIR, mk
import preview

MODELS = [('body (doors closed)', 'train_body_closed'), ('body (doors open)', 'train_body_open'), ('cab (front)', 'train_cab')]
ROTS = [1, 2, 3]


def cutaway(name):
    j = json.load(open(os.path.join(ASSETS, 'models', 'item', name + '.json')))
    els = []
    for e in j['elements']:
        e = copy.deepcopy(e)
        (x1, y1, z1), (x2, y2, z2) = e['from'], e['to']
        if y1 >= 28: continue                                  # 屋根・ランプ
        wall = x1 >= 29.9 or x2 <= -13.9 or z1 <= -13.5       # 側面の壁・前面
        if wall:
            if y1 > -4: continue
            e['to'][1] = min(y2, -4)
        els.append(e)
    j['elements'] = els
    return j


def main():
    cell = 300
    im = Image.new('RGBA', (cell * len(ROTS), (cell + 20) * len(MODELS)), (150, 205, 235, 255))
    d = ImageDraw.Draw(im)
    font = ImageFont.load_default()
    for r, (label, name) in enumerate(MODELS):
        j = cutaway(name)
        for c, rot in enumerate(ROTS):
            x, y = c * cell, r * (cell + 20)
            d.rectangle([x + 2, y + 2, x + cell - 3, y + cell + 16], fill=(120, 185, 215, 255), outline=(255, 255, 255, 255))
            img = preview.render_textured([(j, 0)], size=cell - 8, rot=rot, span=84.0)
            im.paste(img, (x + 4, y + 2), img)
            d.text((x + 8, y + cell + 4), f'{label}  view {c + 1}', fill=(255, 255, 255, 255), font=font)
    im.save(mk(os.path.join(TASKDIR, 'train_preview.png')))
    print('train_preview', im.size)


if __name__ == '__main__':
    main()
