"""目線の高さの透視図（レイキャスト）。入口から中を見る図と、道から外観を見る図。numpy のみ。"""
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import preview

EMIT = ('sea_lantern', 'glowstone', 'froglight', 'lantern', 'redstone_lamp', 'shroomlight', 'light')
SKY = np.array([150, 195, 235], float)


def _tables(m):
    n = len(m.pal)
    col = np.zeros((n, 3), float); tr = np.zeros(n, bool); em = np.zeros(n, bool)
    for i, (st, fb) in enumerate(m.pal):
        if st == 'minecraft:air':
            continue
        col[i] = preview.color_of(st)
        base = st.split('[')[0].split(':')[-1]
        tr[i] = 'glass' in base or base in ('iron_bars', 'chain') or base.endswith('_pane')
        em[i] = any(e in base for e in EMIT)
    return col, tr, em


def render(m, pos, target, fov=78, w=960, h=540, maxd=170.0, ground=(70, 72, 78)):
    col, tr, em = _tables(m)
    G = np.array(m.cells, np.int32).reshape(m.H, m.D, m.W)
    pos = np.array(pos, float)
    f = np.array(target, float) - pos; f /= np.linalg.norm(f)
    r = np.cross(f, [0, 1, 0]); r /= np.linalg.norm(r)
    u = np.cross(r, f)
    asp = w / h
    tf = np.tan(np.radians(fov) / 2)
    xs = (np.arange(w) + 0.5) / w * 2 - 1
    ys = 1 - (np.arange(h) + 0.5) / h * 2
    X, Y = np.meshgrid(xs * tf, ys * tf / asp)
    d = f[None, None, :] + X[..., None] * r + Y[..., None] * u
    d = d.reshape(-1, 3)
    d /= np.linalg.norm(d, axis=1, keepdims=True)
    N = d.shape[0]
    d[np.abs(d) < 1e-9] = 1e-9
    cell = np.floor(np.tile(pos, (N, 1))).astype(np.int64)
    step = np.where(d > 0, 1, -1)
    tdelta = np.abs(1.0 / d)
    tmax = ((cell + (step > 0)) - pos) / d
    out = np.tile(SKY, (N, 1))
    done = np.zeros(N, bool)
    tint = np.zeros((N, 3)); talpha = np.zeros(N)
    result = np.tile(SKY, (N, 1))
    tcur = np.zeros(N)
    face = np.zeros(N, int)
    for _ in range(420):
        act = ~done
        if not act.any():
            break
        idx = np.nonzero(act)[0]
        tm = tmax[idx]
        ax = np.argmin(tm, axis=1)
        tcur[idx] = tm[np.arange(len(idx)), ax]
        cell[idx, ax] += step[idx, ax]
        tmax[idx, ax] += tdelta[idx, ax]
        face[idx] = ax
        c = cell[idx]
        inside = (c[:, 0] >= 0) & (c[:, 0] < m.W) & (c[:, 1] >= 0) & (c[:, 1] < m.H) & (c[:, 2] >= 0) & (c[:, 2] < m.D)
        pid = np.zeros(len(idx), np.int64)
        ii = np.nonzero(inside)[0]
        pid[ii] = G[c[ii, 1], c[ii, 2], c[ii, 0]]
        # 地面（マップ外の y=0）
        gnd = (~inside) & (c[:, 1] <= 0)
        solid = (pid > 0) & ~tr[pid]
        glass = (pid > 0) & tr[pid]
        # ガラス
        gi = idx[glass]
        if len(gi):
            tint[gi] = (tint[gi] * talpha[gi, None] + col[pid[glass]] * 0.5) / np.maximum(talpha[gi, None] + 0.5, 1e-6) if False else col[pid[glass]]
            talpha[gi] = np.minimum(0.85, talpha[gi] + 0.28)
        hit = solid | gnd
        hi = idx[hit]
        if len(hi):
            t = tcur[hi]
            p = pos + d[hi] * t[:, None]
            a = face[hi]
            base = np.where(gnd[hit][:, None], np.array(ground, float), col[pid[hit]])
            # 面の明るさ
            fac = np.where(a == 1, np.where(d[hi, 1] < 0, 1.0, 0.45), np.where(a == 0, 0.82, 0.68))
            # ブロックの縁
            uv = np.stack([np.where(a == 0, p[:, 2], p[:, 0]), np.where(a == 1, p[:, 2], p[:, 1])], 1)
            fr = uv - np.floor(uv)
            edge = np.minimum(fr, 1 - fr).min(1) < 0.035
            cc = cell[hi]
            noise = ((cc[:, 0] * 73856093) ^ (cc[:, 1] * 19349663) ^ (cc[:, 2] * 83492791)) % 17 / 17.0
            fac = fac * (0.94 + 0.1 * noise) * np.where(edge, 0.86, 1.0)
            isem = np.zeros(len(hi), bool)
            pp = pid[hit]
            isem[~gnd[hit]] = em[pp[~gnd[hit]]]
            fac = np.where(isem, 1.15, fac)
            fog = np.exp(-t / 140.0)
            colr = base * fac[:, None]
            colr = colr * fog[:, None] + SKY * (1 - fog[:, None]) * 0.6
            colr = np.where(isem[:, None], base * 1.1, colr)
            result[hi] = colr
            done[hi] = True
        # 範囲外に出た光線は空
        far = (tcur[idx] > maxd)
        out_up = (~inside) & (c[:, 1] > m.H) & (d[idx, 1] > 0)
        dn = idx[far | out_up]
        done[dn] = True
    img = result.copy()
    m2 = talpha > 0
    # ガラス越し: 手前のガラス色を薄く重ねる
    img[m2] = img[m2] * (1 - talpha[m2, None] * 0.35) + tint[m2] * (talpha[m2, None] * 0.35)
    img = np.clip(img, 0, 255).astype(np.uint8).reshape(h, w, 3)
    return Image.fromarray(img)


def entrance_views(m, ax, z1, title, path, doorh=4, size=(960, 540)):
    """入口から中を見る図（扉の位置・目線 1.62）と、道から外観を見る図を縦に並べて保存。"""
    eye = 1 + 1.62
    inside = render(m, (ax + 0.5, eye, z1 + 0.5), (ax + 0.5, eye - 0.2, z1 - 20), fov=84, w=size[0], h=size[1])
    cx = (m.W - 1) / 2
    outside = render(m, (cx + 0.12 * m.W, eye + 2.0, m.D + max(24.0, 0.8 * m.W)), (cx, min(6.0, m.H * 0.3), z1 - 8), fov=62, w=size[0], h=size[1], maxd=260.0)
    font = ImageFont.load_default()
    sheet = Image.new('RGB', (size[0] + 20, size[1] * 2 + 70), (24, 24, 30))
    d = ImageDraw.Draw(sheet)
    d.text((10, 8), title, fill=(255, 235, 90), font=font)
    d.text((10, 26), 'eye level from the entrance (looking inside)', fill=(230, 230, 230), font=font)
    sheet.paste(inside, (10, 40))
    d.text((10, size[1] + 46), 'eye level from the street (exterior)', fill=(230, 230, 230), font=font)
    sheet.paste(outside, (10, size[1] + 60))
    sheet.save(path)
    return sheet
