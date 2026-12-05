#!/usr/bin/env python3
"""channel のテクスチャ生成: upload_pc ブロック(32x32 アトラス)・smartphone アイテム(16x16)。
使い方: python3 tools/channel/gen_textures.py
縁取りは黒一色にせず、隣の色を暗くした同系色にする。"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "src/channel/main/resources/assets/meiwaku/textures"


def rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def darker(c, f=0.55):
    return (int(c[0] * f), int(c[1] * f), int(c[2] * f), 255)


def lighter(c, f=1.25):
    return (min(255, int(c[0] * f)), min(255, int(c[1] * f)), min(255, int(c[2] * f)), 255)


def rect(img, x0, y0, x1, y1, c):
    """x0..x1, y0..y1 を含む矩形を塗る。"""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            img.putpixel((x, y), c)


def block_texture():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    case = rgb("#4b4f66")
    # --- A: モニター前面 (0,0)-(13,9) 14x10 ---
    rect(img, 0, 0, 13, 9, case)
    rect(img, 0, 0, 13, 0, lighter(case, 1.3))      # 上の縁を明るく
    rect(img, 0, 9, 13, 9, darker(case, 0.7))
    sc_dark = rgb("#0d2a6b")
    rect(img, 1, 1, 12, 8, sc_dark)                 # 画面の枠
    rect(img, 1, 1, 12, 7, rgb("#2f80ff"))          # 青い画面
    # サムネ（黄色い背景＋ギザギザ＋再生ボタン）
    rect(img, 2, 2, 7, 6, rgb("#ffd60a"))
    for i, x in enumerate(range(2, 8)):
        img.putpixel((x, 2 if i % 2 == 0 else 3), rgb("#ff3d9a"))
    for (x, y) in [(4, 3), (4, 4), (4, 5), (5, 4)]:
        img.putpixel((x, y), rgb("#e5322d"))
    img.putpixel((6, 4), rgb("#e5322d"))
    # コメント欄（右の白・緑・ピンクの帯）
    rect(img, 9, 2, 11, 2, rgb("#ffffff"))
    rect(img, 9, 4, 11, 4, rgb("#43e97b"))
    rect(img, 9, 6, 10, 6, rgb("#ff8ad8"))
    # 再生バー
    rect(img, 1, 8, 12, 8, rgb("#1a1a2e"))
    rect(img, 1, 8, 7, 8, rgb("#ff3b30"))

    # --- B: モニター背面 (16,0)-(29,9) ---
    back = rgb("#3d4057")
    rect(img, 16, 0, 29, 9, back)
    for y in (2, 4, 6):                              # 通気口
        rect(img, 19, y, 26, y, darker(back, 0.6))
    rect(img, 16, 0, 29, 0, lighter(back, 1.25))
    img.putpixel((28, 8), rgb("#ff3b30"))            # 電源ランプ

    # --- C: キーボード上面 (0,12)-(9,15) 10x4 ---
    base = rgb("#2c2f45")
    rect(img, 0, 12, 9, 15, base)
    key = rgb("#a9b0cf")
    for y in (12, 13):
        for x in range(0, 10):
            if x % 2 == 0:
                img.putpixel((x, y), key)
                if x + 1 < 10:
                    img.putpixel((x + 1, y), key)
    for x in range(0, 10):                            # 1段目: 隙間をあける
        if x % 3 == 2:
            img.putpixel((x, 12), base)
            img.putpixel((x, 13), base)
    rect(img, 1, 15, 8, 15, rgb("#d6dbf5"))           # スペースバー
    rect(img, 0, 14, 9, 14, darker(base, 0.8))        # 段の隙間

    # --- D: 無地 4x4 ---
    rect(img, 12, 12, 15, 15, rgb("#5a5e7a"))         # D1 中間グレー（モニター側面）
    rect(img, 16, 12, 19, 15, rgb("#34374d"))         # D2 暗いグレー（スタンド）
    rect(img, 20, 12, 23, 15, rgb("#8d92b3"))         # D3 明るいグレー（キーボード側面）
    rect(img, 24, 12, 27, 15, rgb("#e5322d"))         # D4 赤（マウス）
    return img


def phone_texture():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    case = rgb("#e5322d")
    edge = darker(case, 0.5)
    # 本体 8x13（x4..11, y1..13）
    rect(img, 4, 1, 11, 13, edge)
    rect(img, 5, 2, 10, 12, case)
    rect(img, 5, 2, 10, 2, lighter(case, 1.3))
    # 画面
    sc = rgb("#4aa3ff")
    rect(img, 5, 3, 10, 11, darker(sc, 0.5))
    rect(img, 6, 4, 9, 10, sc)
    rect(img, 6, 4, 9, 4, lighter(sc, 1.2))
    # 再生ボタン（黄色）
    for (x, y) in [(7, 6), (7, 7), (7, 8), (8, 7)]:
        img.putpixel((x, y), rgb("#ffd60a"))
    img.putpixel((9, 4), rgb("#ff3d9a"))              # 通知の点
    # カメラ穴とホームボタン
    img.putpixel((7, 2), darker(case, 0.45))
    rect(img, 7, 12, 8, 12, lighter(case, 1.3))
    # ハイライト
    img.putpixel((4, 1), lighter(edge, 1.6))
    return img


def play_button(base, name):
    """盾のような楯形の再生ボタン（銀/金）。16x16。縁は同系色の暗色。"""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    edge = darker(base, 0.5)
    # 楯の輪郭: 上は平ら、下は尖る
    rows = {1: (2, 13), 2: (1, 14), 3: (1, 14), 4: (1, 14), 5: (1, 14), 6: (1, 14), 7: (1, 14), 8: (1, 14),
            9: (2, 13), 10: (3, 12), 11: (4, 11), 12: (5, 10), 13: (6, 9), 14: (7, 8)}
    for y, (x0, x1) in rows.items():
        for x in range(x0, x1 + 1):
            img.putpixel((x, y), edge)
    for y, (x0, x1) in rows.items():
        if y in (1, 14):
            continue
        for x in range(x0 + 1, x1):
            if y == 13 and not (x0 + 1 < x < x1 - 0):
                continue
            img.putpixel((x, y), base)
    for x in range(3, 13):                              # 上辺のハイライト
        img.putpixel((x, 2), lighter(base, 1.3))
    for y in range(3, 9):                               # 左側のハイライト
        img.putpixel((2, y), lighter(base, 1.2))
    # 再生マーク（赤の三角）
    red = rgb("#e5322d")
    for (x, y) in [(6, 4), (6, 5), (6, 6), (6, 7), (6, 8), (7, 5), (7, 6), (7, 7), (8, 6)]:
        img.putpixel((x, y), red)
    for (x, y) in [(5, 3), (5, 4), (5, 5), (5, 6), (5, 7), (5, 8), (5, 9), (6, 9), (7, 8), (8, 7), (9, 6), (8, 5), (7, 4), (6, 3)]:
        if img.getpixel((x, y)) == base:
            img.putpixel((x, y), darker(red, 0.55))
    img.save(OUT / "item" / (name + ".png"))


def main():
    (OUT / "block").mkdir(parents=True, exist_ok=True)
    (OUT / "item").mkdir(parents=True, exist_ok=True)
    block_texture().save(OUT / "block/upload_pc.png")
    phone_texture().save(OUT / "item/smartphone.png")
    play_button(rgb("#c9d1e0"), "silver_play_button")
    play_button(rgb("#ffc61a"), "gold_play_button")
    print("wrote", OUT / "block/upload_pc.png", OUT / "item/smartphone.png")


if __name__ == "__main__":
    main()
