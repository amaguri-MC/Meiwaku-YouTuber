#!/usr/bin/env python3
"""camera 担当のテクスチャ（camera / camera_rec / sd_card）と効果音（ogg）を生成する。
使い方: python3 tools/camera/gen_assets.py   （Pillow と ffmpeg が必要）
縁取りは黒一色にせず、隣の色を暗くした同系色を自動で付ける。
"""
import math, os, struct, subprocess, tempfile, wave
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
    print('generated into', RES)


if __name__ == '__main__':
    main()
