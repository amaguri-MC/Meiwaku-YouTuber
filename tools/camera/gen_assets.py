#!/usr/bin/env python3
"""camera 担当のテクスチャ（camera / camera_rec / sd_card）と効果音（ogg）を生成する。
使い方: python3 tools/camera/gen_assets.py   （Pillow と ffmpeg が必要）
縁取りは黒一色にせず、隣の色を暗くした同系色を自動で付ける。
"""
import json, math, os, random, struct, subprocess, tempfile, wave
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
RES = os.path.join(ROOT, 'src', 'camera', 'main', 'resources', 'assets', 'meiwaku')


def hexc(v):
    return ((v >> 16) & 255, (v >> 8) & 255, v & 255, 255)


def darker(c, k=0.5):
    return (int(c[0] * k), int(c[1] * k), int(c[2] * k), 255)


class Canvas:
    def __init__(self):
        self.px = {}

    def set(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.px[(x, y)] = hexc(c) if isinstance(c, int) else c

    def rect(self, x1, y1, x2, y2, c):
        for y in range(y1, y2 + 1):
            for x in range(x1, x2 + 1):
                self.set(x, y, c)

    def disc(self, cx, cy, r, c):
        for y in range(16):
            for x in range(16):
                if (x - cx) ** 2 + (y - cy) ** 2 <= r * r:
                    self.set(x, y, c)

    def image(self):
        img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        out = dict(self.px)
        # 外側の縁: 透明ピクセルで、4近傍に絵がある所に、その近傍色を暗くした色を置く
        for y in range(16):
            for x in range(16):
                if (x, y) in self.px:
                    continue
                best = None
                for dx, dy in ((0, 1), (1, 0), (0, -1), (-1, 0)):
                    n = self.px.get((x + dx, y + dy))
                    if n is not None and (best is None or sum(n[:3]) < sum(best[:3])):
                        best = n
                if best is not None:
                    out[(x, y)] = darker(best, 0.5)
        for (x, y), c in out.items():
            img.putpixel((x, y), c)
        return img


def camera(rec):
    cv = Canvas()
    body, light, shade = 0x5B6379, 0x8790AA, 0x3E4559
    # 本体
    cv.rect(1, 5, 14, 12, body)
    cv.rect(1, 5, 14, 5, light)
    cv.rect(1, 12, 14, 12, shade)
    # ファインダーの出っ張り（左上）とフラッシュ窓（右上）
    cv.rect(2, 3, 6, 4, body)
    cv.rect(2, 3, 6, 3, light)
    cv.rect(10, 3, 13, 4, 0xFFD84A)
    cv.rect(10, 3, 13, 3, 0xFFF0A0)
    # レンズ
    cv.disc(7.0, 8.5, 3.4, 0xB7C0D6)
    cv.disc(7.0, 8.5, 2.3, 0x1A2748)
    cv.set(6, 7, 0x9CC8FF)
    cv.set(7, 7, 0x6FA0E8)
    cv.set(6, 8, 0x4C78C8)
    # グリップの縞
    for y in (8, 10):
        cv.rect(11, y, 13, y, shade)
    # RECランプ（2x2）。点灯時は明るい赤とにじみ
    if rec:
        cv.rect(12, 6, 13, 7, 0xFF2D3D)
        cv.set(12, 6, 0xFF8A94)
        cv.set(11, 6, 0xC9404E)
        cv.set(11, 7, 0xC9404E)
    else:
        cv.rect(12, 6, 13, 7, 0x6E2230)
        cv.set(12, 6, 0x8E3040)
    return cv.image()


def sd_card():
    cv = Canvas()
    blue, blue_l, blue_d = 0x2F6FD8, 0x5A93F0, 0x2150A0
    cv.rect(3, 1, 12, 14, blue)
    cv.rect(3, 1, 3, 14, blue_l)
    cv.rect(12, 1, 12, 14, blue_d)
    # 右上の欠け
    for p in ((10, 1), (11, 1), (12, 1), (11, 2), (12, 2), (12, 3)):
        cv.px.pop(p, None)
    # ラベル
    cv.rect(5, 3, 10, 8, 0xF4F4F4)
    cv.rect(5, 3, 10, 3, 0xE8344A)
    cv.rect(5, 5, 9, 5, 0xB8B8C8)
    cv.rect(5, 7, 8, 7, 0xB8B8C8)
    # 端子
    for i, x in enumerate(range(4, 12)):
        cv.rect(x, 11, x, 14, 0xE8C040 if i % 2 == 0 else 0xA88418)
    # ロックスイッチ
    cv.set(3, 5, blue_d)
    cv.set(3, 6, blue_d)
    return cv.image()


# ---- 効果音（合成 → wav → ogg） ----
SR = 44100


def env(t, dur, attack=0.004, release=0.04):
    if t < attack:
        return t / attack
    if t > dur - release:
        return max(0.0, (dur - t) / release)
    return 1.0


def beep(freq, dur, vol=0.6, harm=0.25):
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        s = math.sin(2 * math.pi * freq * t) + harm * math.sin(2 * math.pi * freq * 2 * t)
        out.append(s * env(t, dur) * vol / (1 + harm))
    return out


def silence(dur):
    return [0.0] * int(SR * dur)


def buzz(freq, dur, vol=0.55):
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        s = 0.0
        for k, f in enumerate((freq, freq * 1.012)):  # わずかにずらして濁らせる
            ph = (f * t) % 1.0
            s += (1.0 if ph < 0.5 else -1.0) * 0.5      # 矩形波
            s += (2 * ph - 1.0) * 0.5                   # のこぎり波
        out.append(max(-1.0, min(1.0, s * 0.5)) * env(t, dur, 0.006, 0.03) * vol)
    # ざっくりローパス（移動平均）で耳に痛くしない
    k = 6
    sm = []
    acc = 0.0
    for i, v in enumerate(out):
        acc += v
        if i >= k:
            acc -= out[i - k]
        sm.append(acc / k)
    return sm


def write_ogg(name, samples):
    d = os.path.join(RES, 'sounds', 'camera')
    os.makedirs(d, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, name + '.wav')
        with wave.open(wav, 'wb') as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(b''.join(struct.pack('<h', int(max(-1.0, min(1.0, s)) * 32000)) for s in samples))
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '4',
                        os.path.join(d, name + '.ogg')], check=True)


# ---- ドローン（item drone: 立体モデル JSON + テクスチャ + 音） ----
SWATCH = {  # 16x16 のテクスチャを 4x4 のベタ塗りに分けて使う: 色名 -> (u, v)
    'body': (0, 0, 0x3A3F4D), 'light': (4, 0, 0x6C7590), 'red': (8, 0, 0xE5192E), 'black': (12, 0, 0x15171C),
    'lens': (0, 4, 0x1E3A7A), 'prop': (4, 4, 0xB9C0D0), 'yellow': (8, 4, 0xFFD21E), 'white': (12, 4, 0xF0F0F0),
}


def drone_texture():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for name, (u, v, c) in SWATCH.items():
        shade = hexc(c)
        for y in range(4):
            for x in range(4):
                # ほんの少し濃淡（ベタ塗りだと平板なので端を暗く）
                k = 0.88 if (x in (0, 3) or y in (0, 3)) else 1.0
                img.putpixel((u + x, v + y), (int(shade[0] * k), int(shade[1] * k), int(shade[2] * k), 255))
    return img


def box(frm, to, color, rot=None, faces=None):
    u, v, _ = SWATCH[color]
    el = {'from': [round(x, 3) for x in frm], 'to': [round(x, 3) for x in to], 'faces': {}}
    for f in ('north', 'south', 'east', 'west', 'up', 'down'):
        c = (faces or {}).get(f)
        uu, vv, _ = SWATCH[c] if c else (u, v, 0)
        el['faces'][f] = {'uv': [uu, vv, uu + 4, vv + 4], 'texture': '#0'}
    if rot:
        el['rotation'] = {'angle': rot, 'axis': 'y', 'origin': [8, 8, 8]}
    return el


def drone_model():
    els = []
    # 機体（南=+Z が前）
    els.append(box((5, 6, 4.5), (11, 9, 11.5), 'body', faces={'up': 'light'}))
    els.append(box((5.5, 9, 5), (10.5, 9.5, 10), 'light'))
    els.append(box((6.5, 9.5, 4.5), (9.5, 10.2, 7), 'yellow'))          # 電池
    els.append(box((6, 7, 11.5), (10, 8, 11.8), 'red'))                  # 前の目印（赤）
    # ジンバルカメラ（下front）
    els.append(box((6.8, 4.6, 10.5), (9.2, 6, 12.8), 'black', faces={'south': 'lens'}))
    # アーム（X 字）
    els.append(box((1.5, 7, 7.4), (14.5, 8.2, 8.6), 'light', rot=45))
    els.append(box((1.5, 7, 7.4), (14.5, 8.2, 8.6), 'light', rot=-45))
    # モーターとプロペラ（4隅）
    d = 6.5 * math.cos(math.radians(45))
    for sx in (-1, 1):
        for sz in (-1, 1):
            cx, cz = 8 + sx * d, 8 + sz * d
            front = sz > 0
            els.append(box((cx - 1, 7, cz - 1), (cx + 1, 9.6, cz + 1), 'red' if front else 'black'))
            els.append(box((cx - 2.6, 9.6, cz - 0.5), (cx + 2.6, 10, cz + 0.5), 'prop', faces={'up': 'white'}))
            els.append(box((cx - 0.5, 9.6, cz - 2.6), (cx + 0.5, 9.9, cz + 2.6), 'prop', faces={'up': 'white'}))
    # 着陸スキッド
    for sx in (5.3, 10.7):
        els.append(box((sx - 0.3, 3.2, 3.5), (sx + 0.3, 3.8, 12.5), 'black'))
        els.append(box((sx - 0.3, 3.8, 5), (sx + 0.3, 6, 5.6), 'black'))
        els.append(box((sx - 0.3, 3.8, 10.4), (sx + 0.3, 6, 11), 'black'))
    disp = lambda rot, sc, tr=(0, 0, 0): {'rotation': list(rot), 'translation': list(tr), 'scale': [sc, sc, sc]}
    return {
        'textures': {'0': 'meiwaku:item/drone', 'particle': 'meiwaku:item/drone'},
        'elements': els,
        'gui_light': 'side',
        'display': {
            'gui': disp((30, 225, 0), 1.0, (0, -1, 0)),
            'ground': disp((0, 0, 0), 0.6),
            'fixed': disp((0, 0, 0), 1.0),
            'thirdperson_righthand': disp((10, 0, 0), 0.5),
            'firstperson_righthand': disp((10, 160, 0), 0.5, (0, 2, 0)),
        },
    }


def hum(dur, freqs, vol=0.5, seed=1):
    """つなぎ目のないブーンという音。周波数は 1/dur の整数倍にして位相をそろえる。"""
    rnd = random.Random(seed)
    n = int(SR * dur)
    noise = [rnd.uniform(-1, 1) for _ in range(n)]
    out = []
    lp = 0.0
    for i in range(n):
        t = i / SR
        s = 0.0
        for k, f in enumerate(freqs):
            s += math.sin(2 * math.pi * f * t) * (1.0 / (k + 1))
            ph = (f * t) % 1.0
            s += (2 * ph - 1.0) * 0.25 / (k + 1)
        lp += 0.25 * (noise[i] - lp)  # ローパスのかかった風切りノイズ
        out.append((s * 0.45 + lp * 0.5) * vol)
    # 周波数が 1/dur の整数倍なので正弦波は継ぎ目なし。ノイズだけ末尾を先頭へクロスフェード
    fade = int(SR * 0.03)
    for i in range(fade):
        a = i / fade
        out[n - fade + i] = out[n - fade + i] * (1 - a) + out[i] * a
    return out


def crash_sound():
    rnd = random.Random(7)
    dur = 0.9
    n = int(SR * dur)
    out = []
    lp = 0.0
    for i in range(n):
        t = i / SR
        lp += 0.35 * (rnd.uniform(-1, 1) - lp)
        thud = math.sin(2 * math.pi * (90 - 50 * t) * t) * math.exp(-t * 7)
        crack = rnd.uniform(-1, 1) * math.exp(-t * 28)
        # 金属のガチャガチャ（高めの減衰する音をいくつか）
        metal = 0.0
        for k, (f, t0) in enumerate(((1900, 0.02), (2650, 0.07), (1250, 0.13), (3100, 0.21))):
            if t > t0:
                metal += math.sin(2 * math.pi * f * (t - t0)) * math.exp(-(t - t0) * 30) * 0.25
        out.append((thud * 0.9 + crack * 0.6 + lp * math.exp(-t * 9) * 0.5 + metal) * 0.7)
    return out


def drone_assets():
    tex = os.path.join(RES, 'textures', 'item')
    drone_texture().save(os.path.join(tex, 'drone.png'))
    with open(os.path.join(RES, 'models', 'item', 'drone.json'), 'w', encoding='utf-8') as f:
        json.dump(drone_model(), f, ensure_ascii=False, indent='\t')
        f.write('\n')
    # 0.5 秒ちょうど（10 tick）。周波数は 2 の倍数 Hz で位相がそろう
    write_ogg('drone_prop', hum(0.5, (120, 240, 362 - 2)))
    write_ogg('drone_crash', crash_sound())


# ---- カメラスタンド（三脚＋小さなカメラ）と遠隔録画ボタン ----
STAND_SWATCH = {
    'metal': (0, 0, 0x5A6070), 'metal_d': (4, 0, 0x343845), 'body': (8, 0, 0x4A5066), 'black': (12, 0, 0x15171C),
    'lens': (0, 4, 0x1E3A7A), 'lamp_off': (4, 4, 0x6E2230), 'lamp_on': (8, 4, 0xFF2D3D), 'light': (12, 4, 0x8790AA),
}


def stand_texture():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for name, (u, v, c) in STAND_SWATCH.items():
        col = hexc(c)
        for y in range(4):
            for x in range(4):
                k = 0.88 if (x in (0, 3) or y in (0, 3)) else 1.0
                img.putpixel((u + x, v + y), (int(col[0] * k), int(col[1] * k), int(col[2] * k), 255))
    return img


def sbox(frm, to, color, rot=None, axis='x', faces=None):
    u, v, _ = STAND_SWATCH[color]
    el = {'from': [round(x, 3) for x in frm], 'to': [round(x, 3) for x in to], 'faces': {}}
    for f in ('north', 'south', 'east', 'west', 'up', 'down'):
        c = (faces or {}).get(f)
        uu, vv, _ = STAND_SWATCH[c] if c else (u, v, 0)
        el['faces'][f] = {'uv': [uu, vv, uu + 4, vv + 4], 'texture': '#0'}
    if rot:
        el['rotation'] = {'angle': rot, 'axis': axis, 'origin': [8, 12, 8]}
    return el


def stand_model(rec):
    els = []
    # 三脚の脚: 後ろ（+Z が前なので -Z 側）と左右。上端の台座(y=11)から広がる
    els.append(sbox((7.4, 0.5, 6.6), (8.6, 12, 7.8), 'metal', rot=22.5, axis='x'))    # 後ろ脚（後ろへ開く）
    els.append(sbox((7.4, 0.5, 7.4), (8.6, 12, 8.6), 'metal', rot=-22.5, axis='z'))   # 右脚
    els.append(sbox((7.4, 0.5, 7.4), (8.6, 12, 8.6), 'metal', rot=22.5, axis='z'))    # 左脚
    els.append(sbox((6.5, 10.5, 6.5), (9.5, 12, 9.5), 'metal_d'))                      # 台座
    els.append(sbox((7.5, 12, 7.5), (8.5, 13, 8.5), 'black'))                          # 雲台
    # カメラ本体
    els.append(sbox((5.5, 13, 5.5), (10.5, 16, 10.5), 'body', faces={'up': 'light'}))
    els.append(sbox((6.7, 13.6, 10.5), (9.3, 15.4, 12.6), 'black', faces={'south': 'lens'}))  # レンズ
    lamp = 'lamp_on' if rec else 'lamp_off'
    els.append(sbox((9, 14.6, 5.2), (10, 15.4, 5.6), lamp))                            # 後ろの REC ランプ
    if rec:
        els.append(sbox((8.8, 14.4, 4.8), (10.2, 15.6, 5.2), 'lamp_on'))               # 点灯のにじみ
    els.append(sbox((6, 13.5, 11.2), (6.6, 14.3, 11.6), 'lamp_on' if rec else 'lamp_off'))  # 前面の小ランプ
    disp = lambda rot, sc, tr=(0, 0, 0): {'rotation': list(rot), 'translation': list(tr), 'scale': [sc, sc, sc]}
    return {
        'textures': {'0': 'meiwaku:item/camera_stand', 'particle': 'meiwaku:item/camera_stand'},
        'elements': els,
        'gui_light': 'side',
        'display': {
            'gui': disp((25, 215, 0), 0.8),
            'ground': disp((0, 0, 0), 0.5),
            'fixed': disp((0, 0, 0), 0.9),
            'thirdperson_righthand': disp((10, 0, 0), 0.4),
            'firstperson_righthand': disp((10, 160, 0), 0.4, (0, 2, 0)),
        },
    }


def remote_button():
    cv = Canvas()
    cv.rect(5, 1, 10, 14, 0x4A5066)
    cv.rect(5, 1, 5, 14, 0x6C7590)
    cv.rect(10, 1, 10, 14, 0x343845)
    cv.rect(7, 2, 8, 2, 0x8FD0FF)                 # 小さなアンテナ灯
    cv.disc(7.5, 6.5, 2.6, 0xB01624)              # 大きな赤ボタン（縁）
    cv.disc(7.5, 6.5, 1.8, 0xFF3045)
    cv.set(6, 5, 0xFF9AA4)
    for y in (10, 12):
        cv.rect(6, y, 9, y, 0x9AA3B8)
    return cv.image()


def stand_assets():
    tex = os.path.join(RES, 'textures', 'item')
    stand_texture().save(os.path.join(tex, 'camera_stand.png'))
    remote_button().save(os.path.join(tex, 'remote_button.png'))
    for name, rec in (('camera_stand', False), ('camera_stand_rec', True)):
        with open(os.path.join(RES, 'models', 'item', name + '.json'), 'w', encoding='utf-8') as f:
            json.dump(stand_model(rec), f, ensure_ascii=False, indent='\t')
            f.write('\n')


def main():
    tex = os.path.join(RES, 'textures', 'item')
    os.makedirs(tex, exist_ok=True)
    camera(False).save(os.path.join(tex, 'camera.png'))
    camera(True).save(os.path.join(tex, 'camera_rec.png'))
    sd_card().save(os.path.join(tex, 'sd_card.png'))
    # REC開始: ピッ
    write_ogg('rec_start', beep(1760, 0.14))
    # 停止: ピピッ（下がる2音）
    write_ogg('rec_stop', beep(1480, 0.07) + silence(0.04) + beep(1110, 0.10))
    # SD満杯: ブブー
    write_ogg('sd_full', buzz(150, 0.16) + silence(0.07) + buzz(150, 0.42))
    drone_assets()
    stand_assets()
    print('generated into', RES)


if __name__ == '__main__':
    main()
