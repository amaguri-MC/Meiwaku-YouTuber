#!/usr/bin/env python3
"""車のテクスチャ（256x128）を色8種で生成する。
使い方（リポジトリのルートで）: python3 tools/npc/gen_car.py
出力: src/npc/main/resources/assets/meiwaku/textures/entity/car/car_<0..7>.png
BOXES は CarModel.java の addBox / texOffs と同じ配置にすること（u, v, w=x幅, h=高さ, d=奥行き）。
左右・前後で意味が変わらないよう、側面の絵は前後対称にしてある。
"""
import os
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "src/npc/main/resources/assets/meiwaku/textures/entity/car")

BODY = (0, 0, 28, 8, 56)
CABIN = (0, 64, 24, 10, 26)
BUMPER_F = (110, 64, 28, 3, 2)
BUMPER_R = (110, 74, 28, 3, 2)
LIGHT_F = (170, 20, 6, 3, 1)
LIGHT_R = (190, 20, 6, 3, 1)
WHEEL = (170, 0, 4, 8, 8)

COLORS = ["e04040", "3a70d8", "f0c830", "f0f0f0", "3aa060", "3a3a46", "f08a2a", "f08ab8"]


def hexc(s):
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (255,)


def faces(box):
    u, v, w, h, d = box
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
    }


class Canvas:
    def __init__(self):
        self.img = Image.new("RGBA", (256, 128), (0, 0, 0, 0))
        self.px = self.img.load()

    def rect(self, box, face, x, y, w, h, c):
        fx, fy, fw, fh = faces(box)[face]
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                if 0 <= xx < fw and 0 <= yy < fh:
                    self.px[fx + xx, fy + yy] = c

    def whole(self, box, face, c):
        fx, fy, fw, fh = faces(box)[face]
        self.rect(box, face, 0, 0, fw, fh, c)

    def outline(self, box, face, f=0.82):
        fx, fy, fw, fh = faces(box)[face]
        for x in range(fw):
            for y in (0, fh - 1):
                self.px[fx + x, fy + y] = shade(self.px[fx + x, fy + y], f)
        for y in range(fh):
            for x in (0, fw - 1):
                self.px[fx + x, fy + y] = shade(self.px[fx + x, fy + y], f)


def build(color_hex):
    base = hexc(color_hex)
    light = shade(base, 1.15)
    dark = shade(base, 0.78)
    darker = shade(base, 0.6)
    glass = (150, 205, 235, 255)
    glass_hi = (205, 235, 250, 255)
    glass_lo = (110, 165, 200, 255)
    c = Canvas()

    # --- 車体
    c.whole(BODY, "top", light)
    c.whole(BODY, "bottom", shade(base, 0.45))
    for f in ("right", "left"):
        c.whole(BODY, f, base)
        c.rect(BODY, f, 0, 0, 56, 1, light)               # 上端のつや
        c.rect(BODY, f, 0, 5, 56, 3, dark)                # 下の帯
        for x in (16, 40):                                # ドアの継ぎ目（前後対称）
            c.rect(BODY, f, x, 0, 1, 5, darker)
        for x in (19, 36):                                # ドアノブ
            c.rect(BODY, f, x, 1, 2, 1, (225, 225, 235, 255))
        c.rect(BODY, f, 2, 7, 52, 1, shade(base, 0.6))    # 下端の影
    c.whole(BODY, "front", base)
    c.rect(BODY, "front", 5, 2, 18, 4, (40, 40, 48, 255))   # グリル
    for y in (3, 5):
        c.rect(BODY, "front", 5, y, 18, 1, (88, 88, 100, 255))
    c.rect(BODY, "front", 0, 6, 28, 2, dark)
    c.whole(BODY, "back", base)
    c.rect(BODY, "back", 9, 2, 10, 4, (235, 235, 240, 255))  # ナンバープレート
    c.rect(BODY, "back", 10, 3, 8, 1, (60, 80, 150, 255))
    c.rect(BODY, "back", 10, 4, 8, 1, (120, 120, 140, 255))
    c.rect(BODY, "back", 0, 6, 28, 2, dark)

    # --- キャビン
    c.whole(CABIN, "top", light)
    c.rect(CABIN, "top", 3, 3, 18, 20, shade(base, 1.05))
    c.whole(CABIN, "bottom", dark)
    for f in ("right", "left"):
        c.whole(CABIN, f, base)
        c.rect(CABIN, f, 0, 0, 26, 1, light)
        for x0, x1 in ((2, 10), (15, 23)):                   # 窓2枚（Bピラーは中央）
            c.rect(CABIN, f, x0, 1, x1 - x0 + 1, 7, glass)
            c.rect(CABIN, f, x0, 1, 2, 1, glass_hi)
            c.rect(CABIN, f, x0 + 1, 2, 1, 1, glass_hi)
            c.rect(CABIN, f, x0, 7, x1 - x0 + 1, 1, glass_lo)
        c.rect(CABIN, f, 0, 9, 26, 1, dark)
    c.whole(CABIN, "front", base)
    c.rect(CABIN, "front", 2, 1, 20, 7, glass)                # フロントガラス
    c.rect(CABIN, "front", 3, 2, 3, 1, glass_hi)
    c.rect(CABIN, "front", 2, 7, 20, 1, glass_lo)
    c.rect(CABIN, "front", 0, 9, 24, 1, dark)
    c.whole(CABIN, "back", base)
    c.rect(CABIN, "back", 3, 1, 18, 6, glass)                 # リアガラス
    c.rect(CABIN, "back", 4, 2, 3, 1, glass_hi)
    c.rect(CABIN, "back", 3, 6, 18, 1, glass_lo)
    c.rect(CABIN, "back", 0, 9, 24, 1, dark)

    # --- バンパー・ライト・タイヤ
    chrome = (206, 208, 218, 255)
    for box in (BUMPER_F, BUMPER_R):
        for f in faces(box):
            c.whole(box, f, chrome if f != "bottom" else (120, 120, 130, 255))
        c.rect(box, "front" if box is BUMPER_F else "back", 0, 2, 28, 1, (150, 152, 165, 255))
    for box, col in ((LIGHT_F, (255, 244, 170, 255)), (LIGHT_R, (232, 48, 48, 255))):
        for f in faces(box):
            c.whole(box, f, col)
        c.rect(box, "front" if box is LIGHT_F else "back", 0, 0, 6, 1, shade(col, 1.0))
    tire = (36, 36, 42, 255)
    for f in faces(WHEEL):
        c.whole(WHEEL, f, tire)
    for f in ("right", "left"):
        c.rect(WHEEL, f, 2, 2, 4, 4, (70, 70, 80, 255))
        c.rect(WHEEL, f, 3, 3, 2, 2, (190, 192, 205, 255))   # ホイール
    c.rect(WHEEL, "top", 0, 0, 4, 8, (28, 28, 34, 255))

    # 面ごとにふちを少し暗く（黒一色の縁取りにはしない）
    for box in (BODY, CABIN):
        for f in faces(box):
            c.outline(box, f, 0.86)
    return c.img


def main():
    os.makedirs(OUT, exist_ok=True)
    for i, col in enumerate(COLORS):
        build(col).save(os.path.join(OUT, f"car_{i}.png"))
    print("cars:", len(COLORS), "->", OUT)


if __name__ == "__main__":
    main()
