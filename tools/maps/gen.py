#!/usr/bin/env python3
"""街マップを決定的に生成する。
出力:
  src/maps/main/resources/data/meiwaku/maps/<name>.mwmap   マップデータ（gzip・独自形式。MapData.java が読む）
  src/maps/main/resources/data/meiwaku/maps/town.txt      街の配置（位置関係）
  tools/maps/out/manifest.json                            ブロック数・マーカー数（Java テストが照合）
  agent/tasks/maps/preview_<name>.png                     プレビュー画像
使い方: python3 tools/maps/gen.py
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
OUT_RES = os.path.join(ROOT, 'src', 'maps', 'main', 'resources', 'data', 'meiwaku', 'maps')
OUT_MAN = os.path.join(HERE, 'out')
OUT_PREV = os.path.join(ROOT, 'agent', 'tasks', 'maps')

import eye, m_mall, m_furniture, m_road, m_office, m_staffroom, m_venues, m_home, polish, flavor, preview
from PIL import Image, ImageDraw, ImageFont

class _V:
    def __init__(self, f): self.build = f

# 街で道路を延長する区間（コマンドでは建てない）。広場の位置は街座標の GAPS から決まる
MODS = [('mall', m_mall), ('furniture', m_furniture), ('road', m_road), ('office', m_office), ('staffroom', m_staffroom)] + \
    [(n, _V(f)) for n, f in m_venues.BUILDERS] + [(n, _V(f)) for n, f in m_home.BUILDERS]


# 街の配置: 道路を背骨に、北側に mall・office、南側（180°回して入口を道路へ向ける）に furniture・staffroom。
# (名前, 回転(90°時計回りの回数), 左上のx, 左上のz)  ※街座標: 道路の左上が (0,0)、x=東, z=南
TOWN = [('road', 0, 0, 0), ('road2', 0, 160, 0), ('road3', 0, 320, 0),
        ('mall', 0, 0, -72), ('office', 0, 100, -40), ('library', 0, 160, -36), ('cinema', 0, 212, -32), ('station', 0, 400, -24), ('arcade', 0, 270, -28),
        ('furniture', 2, 0, 40), ('staffroom', 2, 80, 40), ('school', 2, 128, 40), ('family_restaurant', 2, 172, 40),
        ('convenience', 2, 212, 40), ('park', 2, 240, 40),
        ('home', 2, 316, 40), ('house1', 2, 340, 40), ('house2', 2, 364, 40), ('house3', 2, 388, 40)]
# 道路の広場（街座標のx範囲）。建物の入口（anchor）の左右に幅12
GAPS_N = [(42, 53), (122, 133), (179, 190), (227, 238), (283, 294), (435, 446)]
GAPS_S = [(30, 41), (98, 109), (143, 154), (186, 197), (220, 231), (262, 273), (322, 333), (343, 354), (367, 378), (391, 402)]
TOWN_CUT = {'road': 11, 'road2': 11, 'road3': 11, 'mall': 12, 'furniture': 8, 'office': 5, 'staffroom': 5, 'convenience': 4, 'family_restaurant': 4,
            'library': 5, 'school': 6, 'station': 13, 'park': 13, 'arcade': 5, 'cinema': 9, 'home': 4, 'house1': 4, 'house2': 4, 'house3': 4}   # 街の俯瞰図は屋根を外して中身を見せる
SHEETS = {
    'mall': ([('floor 1 (y 0-5)', 0, 5), ('floor 2 (y 7-12, atrium shows floor 1 darker)', 7, 12)], 12, 4, 6),
    'furniture': ([('floor (route arrows / model rooms / sofas / warehouse)', 0, 8)], 8, 5, 8),
    'road': ([('street (roofs and signs)', 0, 11), ('street (roofs removed)', 0, 4)], 4, 3, 5),
    'office': ([('floor', 0, 5)], 5, 5, 8),
    'staffroom': ([('floor', 0, 5)], 5, 5, 8),
    'convenience': ([('floor / parking', 0, 4)], 4, 6, 12),
    'family_restaurant': ([('floor: booths (sofa+call_button), drink bar, kitchen, registers', 0, 4)], 4, 5, 9),
    'library': ([('floor: bookshelf maze, reading desks, counter', 0, 5)], 5, 5, 8),
    'school': ([('floor: gym / classroom / corridor (east opening joins staffroom)', 0, 6)], 6, 5, 8),
    'station': ([('platforms, rails, train_rail_marker x16 (magenta), concourse', 0, 13)], 13, 4, 8),
    'park': ([('park (fountain_core in the middle)', 0, 13)], 13, 4, 8),
    'arcade': ([('floor: ufo_catcher rows, punching, medal', 0, 5)], 5, 5, 8),
    'home': ([('1F: living / shooting room (upload_pc) / entrance', 0, 4), ('2F: bedroom / game corner', 5, 9)], 10, 6, 12),
    'house1': ([('floor', 0, 5)], 6, 6, 12), 'house2': ([('floor', 0, 5)], 6, 6, 12), 'house3': ([('floor', 0, 5)], 6, 6, 12),
    'cinema': ([('floor: lobby + theater (stepped movie_seat)', 0, 9)], 9, 5, 8),
}


def rot_cell(k, x, z):
    for _ in range(k % 4):
        x, z = -z - 1, x
    return x, z


def main():
    os.makedirs(OUT_RES, exist_ok=True); os.makedirs(OUT_MAN, exist_ok=True); os.makedirs(OUT_PREV, exist_ok=True)
    maps = {}
    manifest = {}
    for name, mod in MODS:
        m = mod.build()
        polish.apply(name, m)
        flavor.apply(name, m)
        polish.fix_tall(m)
        seen_sec = False                                    # 警備員は1施設に最大1人。ほかは客（オフィスは社員）に置き換える
        for k, (t, s, v) in enumerate(m.markers):
            if t == 'npc' and s == 'SECURITY':
                if seen_sec:
                    m.markers[k] = (t, 'OFFICE_WORKER' if name == 'office' else 'SHOPPER', v)
                seen_sec = True
        moved = m.snap_markers()
        if moved:
            print('  %s: %d 件のマーカーを立てる場所へずらした' % (name, moved))
        m.markers.append(('bounds', '', [0, 0, 0, m.W - 1, m.H - 1, m.D - 1]))
        runs = m.write(os.path.join(OUT_RES, name + '.mwmap'))
        man = m.manifest(); man['runs'] = runs
        manifest[name] = man
        maps[name] = m
        fl, iso, S, sc = SHEETS[name]
        preview.sheet(m, fl, iso, os.path.join(OUT_PREV, 'preview_%s.png' % name), S=S, scale=sc, title='%s  (%dx%dx%d)' % (name, m.W, m.D, m.H))
        print('%-10s %3dx%3dx%2d  blocks=%6d  palette=%3d  markers=%s' % (name, m.W, m.D, m.H, man['nonair'], man['palette'], man['markers']))
    # ---- 道路の延長区間（街専用）----
    for nm, ox in (('road2', 160), ('road3', 320)):
        gn = [(a - ox, b - ox) for a, b in GAPS_N if ox <= a and b < ox + 160]
        gs = [(a - ox, b - ox) for a, b in GAPS_S if ox <= a and b < ox + 160]
        m = m_road.build(nm, gn, gs)
        m.markers.append(('bounds', '', [0, 0, 0, m.W - 1, m.H - 1, m.D - 1]))
        m.snap_markers()
        runs = m.write(os.path.join(OUT_RES, nm + '.mwmap'))
        man = m.manifest(); man['runs'] = runs
        manifest[nm] = man; maps[nm] = m
    # ---- 入口から見た目線の高さの透視図 ----
    for nm_, ax_, z1_ in (('mall', 47, 69), ('furniture', 35, 53), ('convenience', 14, 19)):
        eye.entrance_views(maps[nm_], ax_, z1_, nm_ + ' (eye level)', os.path.join(OUT_PREV, 'preview_%s_eye.png' % nm_), size=(960, 540))
    # ---- 街 ----
    lines = ['# town: 道路を背骨に両側へ建物を並べる。item <map> <回転> <offX> <offZ>',
             '# 街座標のセル = rotCell(回転, ローカルセル) + (offX, offZ)。回転は90度時計回りの回数。',
             'anchor road']
    for name, k, tx, tz in TOWN:
        m = maps[name]
        # 回転後の左上が (tx,tz) になる平行移動
        xs = [rot_cell(k, x, z)[0] for x in (0, m.W - 1) for z in (0, m.D - 1)]
        zs = [rot_cell(k, x, z)[1] for x in (0, m.W - 1) for z in (0, m.D - 1)]
        offx, offz = tx - min(xs), tz - min(zs)
        lines.append('item %s %d %d %d' % (name, k, offx, offz))
    for a, b in GAPS_N: lines.append('gap N %d %d' % (a, b))
    for a, b in GAPS_S: lines.append('gap S %d %d' % (a, b))
    open(os.path.join(OUT_RES, 'town.txt'), 'w', encoding='utf-8').write('\n'.join(lines) + '\n')
    # ---- 街の俯瞰プレビュー ----
    sc = 3
    minx, minz, maxx, maxz = 0, -72, 480, 96
    img = Image.new('RGB', ((maxx - minx) * sc, (maxz - minz) * sc), (30, 30, 36))
    for name, k, tx, tz in TOWN:
        m = maps[name]
        t = preview.top_view(m, 0, TOWN_CUT[name], sc)
        if k == 2:
            t = t.rotate(180)
        img.paste(t, ((tx - minx) * sc, (tz - minz) * sc))
    d = ImageDraw.Draw(img)
    f = ImageFont.load_default()
    for name, k, tx, tz in TOWN:
        d.text(((tx - minx) * sc + 6, (tz - minz) * sc + 6), name, fill=(255, 255, 0), font=f)
    sheet = Image.new('RGB', (img.width + 20, img.height + 40), (24, 24, 30))
    ImageDraw.Draw(sheet).text((10, 10), 'town (480 x 168): road in the middle; north: mall office library cinema arcade (empty lot) station(east end, 64+ blocks clear of rails); south: furniture staffroom school family_restaurant convenience park houses', fill=(255, 235, 90), font=f)
    sheet.paste(img, (10, 30))
    sheet.save(os.path.join(OUT_PREV, 'preview_town.png'))
    # Java テスト用の単純な行形式（key value）
    ml = []
    for name, man in manifest.items():
        ml.append('%s size %d %d %d' % (name, man['w'], man['h'], man['d']))
        ml.append('%s palette %d' % (name, man['palette']))
        ml.append('%s nonair %d' % (name, man['nonair']))
        for k, v in sorted(man['markers'].items()):
            ml.append('%s marker %s %d' % (name, k, v))
        for k, v in sorted(man['npc_roles'].items()):
            ml.append('%s role %s %d' % (name, k, v))
        for k, v in sorted(man['blocks'].items()):
            ml.append('%s block %s %d' % (name, k, v))
    open(os.path.join(OUT_MAN, 'manifest.txt'), 'w', encoding='utf-8').write('\n'.join(ml) + '\n')
    json.dump(manifest, open(os.path.join(OUT_MAN, 'manifest.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1, sort_keys=True)
    print('town.txt:', len(lines), 'lines')


if __name__ == '__main__':
    main()
