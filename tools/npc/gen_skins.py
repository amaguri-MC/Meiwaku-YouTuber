#!/usr/bin/env python3
"""NPC のスキン（64x64・クラシック配置）を役ごとに生成する。
使い方（リポジトリのルートで）: python3 tools/npc/gen_skins.py
出力: src/npc/main/resources/assets/meiwaku/textures/entity/npc/<role>_<n>.png と agent/tasks/npc/skins_preview.png
枚数は NpcSkins.count（Java）と揃えること。顔は「シンプルでかわいく」。
UV 配置: 頭(0,0) 帽子/髪(32,0) 胴(16,16) 腕(40,16) 脚(0,16)。左腕・左脚は右の鏡像なので左右同じ絵になる。
"""
import os
import random
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "src/npc/main/resources/assets/meiwaku/textures/entity/npc")
PREVIEW = os.path.join(ROOT, "agent/tasks/npc/skins_preview.png")

# (u, v, w, h, d)
HEAD = (0, 0, 8, 8, 8)
HAT = (32, 0, 8, 8, 8)
BODY = (16, 16, 8, 12, 4)
ARM = (40, 16, 4, 12, 4)
LEG = (0, 16, 4, 12, 4)


def faces(box):
    u, v, w, h, d = box
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h),
        "back": (u + 2 * d + w, v + d, w, h),
    }


def hexc(s):
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255)


def shade(c, f):
    return (max(0, min(255, int(c[0] * f))), max(0, min(255, int(c[1] * f))), max(0, min(255, int(c[2] * f))), c[3])


class Skin:
    def __init__(self):
        self.img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.px = self.img.load()

    def put(self, box, face, x, y, c, shaded=True):
        fx, fy, fw, fh = faces(box)[face]
        if not (0 <= x < fw and 0 <= y < fh):
            return
        if shaded:
            c = shade(c, {"top": 1.08, "bottom": 0.72, "right": 0.9, "left": 0.9, "back": 0.85, "front": 1.0}[face])
        self.px[fx + x, fy + y] = c

    def rect(self, box, face, x, y, w, h, c, shaded=True):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.put(box, face, xx, yy, c, shaded)

    def fill_box(self, box, c, rows=None):
        """箱の全面を塗る（rows=(y0,y1) なら側面・正面・背面の指定行だけ。top/bottom は全体を塗る）。"""
        for f, (fx, fy, fw, fh) in faces(box).items():
            if f in ("top", "bottom"):
                if rows is None or rows[0] == 0 and f == "top":
                    self.rect(box, f, 0, 0, fw, fh, c)
                elif rows is not None and rows[1] >= box[3] and f == "bottom":
                    self.rect(box, f, 0, 0, fw, fh, c)
            else:
                y0, y1 = (0, fh) if rows is None else rows
                self.rect(box, f, 0, y0, fw, max(0, y1 - y0), c)

    def sides(self, box, x, y, w, h, c):
        """側面4面（右・正面・左・背面）の同じ位置を塗る（腕・脚の模様用）。"""
        for f in ("right", "front", "left", "back"):
            self.rect(box, f, x, y, w, h, c)


SKIN_TONES = ["f7d7c0", "f1c9a5", "e8b894", "d9a37c", "f9e0cf", "c68f66"]
HAIR_COLORS = ["2b2018", "4a3426", "7a5230", "a9763f", "d8b45a", "1d1d26", "8a2f2f", "6b6b78", "e6a8b8", "3d4f8a"]


def draw_face(s, tone, rnd, eye="3a2a22", glasses=None, mood="smile", mustache=False):
    """かわいくシンプルな顔: 大きめの目（ハイライト付き）・ほっぺ・小さな口。
    目は列 1-2 と 5-6 の行 3-5、ほっぺは行 6 の両端、口は行 6（ひげ付きは行 7）。"""
    tone = hexc(tone)
    s.fill_box(HEAD, tone)
    eyec = hexc(eye)
    white = (255, 255, 255, 255)
    for ex in (1, 5):
        s.rect(HEAD, "front", ex, 3, 2, 3, eyec, False)
        s.put(HEAD, "front", ex, 3, white, False)  # ハイライト
    cheek = (min(255, tone[0]), int(tone[1] * 0.78), int(tone[2] * 0.78), 255)
    for cx in (0, 6):
        s.rect(HEAD, "front", cx, 6, 2, 1, cheek, False)
    mouth = hexc("b04a4a")
    my = 7 if mustache else 6
    s.put(HEAD, "front", 3, my, mouth, False)
    s.put(HEAD, "front", 4, my, mouth, False)
    if mustache:
        s.rect(HEAD, "front", 2, 6, 4, 1, hexc("4a3a30"), False)
    if glasses:
        g = hexc(glasses)
        for x0 in (0, 4):
            s.rect(HEAD, "front", x0, 2, 4, 1, g, False)      # 上
            s.rect(HEAD, "front", x0, 3, 1, 3, g, False)      # 左
            s.rect(HEAD, "front", x0 + 3, 3, 1, 3, g, False)  # 右
        for x in (0, 1, 2, 5, 6, 7):
            s.put(HEAD, "front", x, 6, g, False)              # 下（口は避ける）
        s.put(HEAD, "right", 3, 3, g, False)
        s.put(HEAD, "left", 4, 3, g, False)


def draw_hair(s, color, style, rnd):
    c = hexc(color)
    hi = shade(c, 1.25)
    lo = shade(c, 0.8)

    def layer(box):
        if style == "bald_top":  # 薄毛: てっぺんは地肌、まわりだけ残る
            s.rect(box, "back", 0, 0, 8, 4, c)
            s.rect(box, "right", 5, 2, 3, 3, c)
            s.rect(box, "left", 0, 2, 3, 3, c)
            s.rect(box, "right", 0, 0, 8, 1, c) if False else None
            for (x, y) in ((2, 0), (4, 1), (5, 0), (3, 1)):
                s.put(box, "top", x, y, c)
            s.rect(box, "top", 0, 2, 8, 6, c) if False else None
            s.rect(box, "top", 0, 5, 8, 3, c)
            s.rect(box, "front", 0, 0, 1, 2, c)
            s.rect(box, "front", 7, 0, 1, 2, c)
            return
        s.rect(box, "top", 0, 0, 8, 8, c)
        s.rect(box, "back", 0, 0, 8, 8 if style in ("long", "bob", "ponytail") else 5, c)
        side_h = {"short": 3, "spiky": 3, "bob": 6, "long": 8, "ponytail": 4, "sidepart": 3, "cap": 3}[style]
        for f in ("right", "left"):
            s.rect(box, f, 0, 0, 8, side_h, c)
            s.rect(box, f, 5, 0, 3, 8 if style in ("long", "bob") else 5, c) if f == "right" else s.rect(box, f, 0, 0, 3, 8 if style in ("long", "bob") else 5, c)
        # 前髪
        if style == "short":
            s.rect(box, "front", 0, 0, 8, 2, c)
            s.put(box, "front", 3, 2, c)
            s.put(box, "front", 4, 2, c)
            s.put(box, "front", 0, 2, c)
            s.put(box, "front", 7, 2, c)
        elif style == "spiky":
            s.rect(box, "front", 0, 0, 8, 1, c)
            for x in (0, 2, 5, 7):
                s.put(box, "front", x, 1, c)
        elif style in ("bob", "long", "ponytail"):
            s.rect(box, "front", 0, 0, 8, 2, c)
            s.rect(box, "front", 0, 2, 1, 4, c)
            s.rect(box, "front", 7, 2, 1, 4, c)
        elif style == "sidepart":
            s.rect(box, "front", 0, 0, 8, 2, c)
            s.rect(box, "front", 0, 2, 3, 1, c)
        # つや
        s.rect(box, "top", 1, 1, 3, 1, hi, False)
        s.rect(box, "top", 5, 6, 2, 1, lo, False)

    layer(HEAD)
    if style != "cap":
        # 髪の外側（帽子レイヤー）は輪郭だけふくらませる
        layer(HAT)
        if style == "ponytail":
            s.rect(HAT, "back", 3, 2, 2, 6, hi)
        if style == "spiky":
            for x in (1, 4, 6):
                s.put(HAT, "top", x, 0, (0, 0, 0, 0), False)


def draw_torso(s, kind, c1, c2="ffffff", c3="000000", tone="f7d7c0"):
    """胴と腕。kind ごとの服。"""
    c1, c2, c3, tone = hexc(c1), hexc(c2), hexc(c3), hexc(tone)
    white = hexc("ffffff")
    s.fill_box(BODY, c1)
    s.fill_box(ARM, c1)
    if kind == "tshirt":
        s.sides(ARM, 0, 4, 4, 8, tone)
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
        s.rect(BODY, "front", 3, 0, 2, 1, tone)  # 首元
        s.rect(BODY, "front", 3, 5, 2, 2, c2) if c2 != white else None
    elif kind == "hoodie":
        s.rect(BODY, "front", 3, 0, 2, 1, shade(c1, 0.8))
        s.rect(BODY, "front", 1, 7, 6, 3, shade(c1, 0.85))  # ポケット
        s.put(BODY, "front", 3, 1, white, False)
        s.put(BODY, "front", 4, 1, white, False)
        s.rect(BODY, "back", 1, 0, 6, 3, shade(c1, 0.85))  # フード
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
        s.sides(ARM, 0, 11, 4, 1, shade(c1, 0.75))
    elif kind == "suit":  # c1=上着 c2=シャツ c3=ネクタイ
        s.rect(BODY, "front", 3, 0, 2, 5, c2)
        s.put(BODY, "front", 3, 0, tone, False)
        s.put(BODY, "front", 4, 0, tone, False)
        s.rect(BODY, "front", 3, 1, 2, 1, c3)
        s.rect(BODY, "front", 3, 2, 2, 3, shade(c3, 0.9))
        s.put(BODY, "front", 3, 5, shade(c3, 0.8))
        s.put(BODY, "front", 4, 5, shade(c3, 0.8))
        for y in range(0, 6):  # ラペル
            s.put(BODY, "front", 2, y, shade(c1, 0.8))
            s.put(BODY, "front", 5, y, shade(c1, 0.8))
        s.rect(BODY, "front", 3, 6, 2, 6, shade(c1, 0.92))
        s.put(BODY, "front", 6, 8, shade(c1, 0.75))
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
        s.sides(ARM, 0, 11, 4, 1, tone)  # 手
        s.sides(ARM, 0, 10, 4, 1, c2)  # 袖口
    elif kind == "apron":  # c1=シャツ c2=エプロン
        s.sides(ARM, 0, 5, 4, 7, tone)
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
        s.rect(BODY, "front", 3, 0, 2, 1, tone)
        s.rect(BODY, "front", 1, 2, 6, 10, c2)
        s.rect(BODY, "front", 1, 0, 1, 2, c2)
        s.rect(BODY, "front", 6, 0, 1, 2, c2)
        s.rect(BODY, "front", 2, 7, 4, 2, shade(c2, 0.85))  # ポケット
        s.rect(BODY, "front", 5, 3, 2, 1, white)  # 名札
        s.rect(BODY, "back", 1, 3, 6, 1, c2)  # 腰ひも
    elif kind == "uniform":  # 警備員 c1=紺 c2=金 c3=水色
        s.rect(BODY, "front", 3, 0, 2, 2, c3)
        s.put(BODY, "front", 3, 0, tone, False)
        s.put(BODY, "front", 4, 0, tone, False)
        s.rect(BODY, "front", 3, 2, 2, 1, shade(c1, 0.7))
        s.rect(BODY, "front", 1, 3, 1, 1, c2)  # バッジ
        s.rect(BODY, "front", 6, 3, 1, 1, c3)  # 無線
        s.rect(BODY, "front", 0, 9, 8, 1, hexc("1a1a1f"))  # ベルト
        s.put(BODY, "front", 3, 9, c2, False)
        s.put(BODY, "front", 4, 9, c2, False)
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
        s.sides(ARM, 0, 0, 4, 2, c3)  # 肩章
        s.sides(ARM, 0, 11, 4, 1, hexc("e8e8ee"))  # 手袋
        s.rect(BODY, "front", 3, 3, 2, 6, shade(c1, 0.9))
    elif kind == "polo":  # c1=黄 c2=襟
        s.rect(BODY, "front", 2, 0, 4, 1, c2)
        s.rect(BODY, "front", 3, 1, 2, 1, tone)
        s.put(BODY, "front", 3, 2, shade(c1, 0.8))
        s.put(BODY, "front", 4, 2, shade(c1, 0.8))
        s.put(BODY, "front", 3, 3, shade(c1, 0.8))
        s.put(BODY, "front", 4, 3, shade(c1, 0.8))
        s.rect(BODY, "front", 5, 4, 2, 1, c2)  # ロゴ
        s.rect(BODY, "back", 1, 3, 6, 4, shade(c1, 0.92))
        s.sides(ARM, 0, 4, 4, 8, tone)
        s.sides(ARM, 0, 3, 4, 1, c2)  # 袖の縁
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
    elif kind == "jersey":  # c1=ジャージ c2=ライン
        s.rect(BODY, "front", 3, 0, 2, 12, shade(c1, 0.9))
        s.rect(BODY, "front", 3, 0, 1, 12, c2)
        s.rect(BODY, "front", 2, 0, 4, 1, c2)
        s.put(BODY, "front", 3, 0, tone, False)
        s.put(BODY, "front", 4, 0, tone, False)
        s.sides(ARM, 0, 0, 1, 12, c2)
        s.sides(ARM, 3, 0, 1, 12, c2)
        s.rect(ARM, "front", 1, 0, 2, 12, c1)
        s.sides(ARM, 0, 11, 4, 1, tone)
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
    elif kind == "cardigan":  # c1=カーディガン c2=インナー
        s.rect(BODY, "front", 2, 0, 4, 9, c2)
        s.put(BODY, "front", 3, 0, tone, False)
        s.put(BODY, "front", 4, 0, tone, False)
        s.rect(BODY, "front", 3, 9, 2, 3, shade(c1, 0.92))
        for y in (3, 5, 7):
            s.put(BODY, "front", 3, y, shade(c1, 0.7), False)
        s.rect(BODY, "front", 1, 0, 1, 12, shade(c1, 0.9))
        s.rect(BODY, "front", 6, 0, 1, 12, shade(c1, 0.9))
        s.sides(ARM, 0, 10, 4, 2, tone)
        s.sides(ARM, 0, 9, 4, 1, shade(c1, 0.85))
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
    elif kind == "sweater":  # c1=地 c2=縞
        for y in range(2, 12, 4):
            s.rect(BODY, "front", 0, y, 8, 1, c2)
            s.rect(BODY, "back", 0, y, 8, 1, c2)
            s.rect(BODY, "right", 0, y, 4, 1, c2)
            s.rect(BODY, "left", 0, y, 4, 1, c2)
            s.sides(ARM, 0, y, 4, 1, c2)
        s.rect(BODY, "front", 2, 0, 4, 1, shade(c1, 0.85))
        s.rect(BODY, "front", 3, 0, 2, 1, tone)
        s.sides(ARM, 0, 11, 4, 1, tone)
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
    elif kind == "dress":  # ワンピース: 胴と腕は半袖
        s.sides(ARM, 0, 4, 4, 8, tone)
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
        s.rect(BODY, "front", 2, 0, 4, 1, tone)
        s.rect(BODY, "front", 0, 4, 8, 1, c2)  # ベルト
        s.put(BODY, "front", 3, 0, tone, False)
    elif kind == "coat":  # 長めのコート + マフラー
        s.rect(BODY, "front", 3, 0, 2, 12, shade(c1, 0.88))
        s.rect(BODY, "front", 0, 0, 8, 2, c2)  # マフラー
        s.rect(BODY, "back", 0, 0, 8, 2, c2)
        s.rect(BODY, "right", 0, 0, 4, 2, c2)
        s.rect(BODY, "left", 0, 0, 4, 2, c2)
        s.rect(BODY, "front", 5, 6, 2, 1, shade(c1, 0.7))
        s.sides(ARM, 0, 11, 4, 1, tone)
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)
    elif kind == "jacket":
        s.rect(BODY, "front", 3, 0, 1, 12, shade(c1, 0.8))
        s.rect(BODY, "front", 2, 0, 4, 1, c2)
        s.put(BODY, "front", 3, 0, tone, False)
        s.put(BODY, "front", 4, 0, tone, False)
        s.rect(BODY, "front", 1, 8, 2, 1, shade(c1, 0.75))
        s.rect(BODY, "front", 5, 8, 2, 1, shade(c1, 0.75))
        s.sides(ARM, 0, 10, 4, 2, shade(c1, 0.8))
        s.sides(ARM, 0, 11, 4, 1, tone)
        s.rect(ARM, "bottom", 0, 0, 4, 4, tone)


def draw_legs(s, kind, c1, shoe="3a3a44", tone="f7d7c0", c2="ffffff"):
    c1, shoe, tone, c2 = hexc(c1), hexc(shoe), hexc(tone), hexc(c2)
    s.fill_box(LEG, c1)
    if kind == "shorts":
        s.sides(LEG, 0, 5, 4, 7, tone)
        s.rect(LEG, "bottom", 0, 0, 4, 4, shoe)
        s.sides(LEG, 0, 10, 4, 2, shoe)
        s.sides(LEG, 0, 9, 4, 1, c2)  # 靴下
        return
    if kind == "skirt":
        s.sides(LEG, 0, 5, 4, 7, tone)
        s.sides(LEG, 0, 9, 4, 1, c2)
        s.sides(LEG, 0, 10, 4, 2, shoe)
        s.rect(LEG, "bottom", 0, 0, 4, 4, shoe)
        return
    if kind == "jersey":
        s.sides(LEG, 3, 0, 1, 12, c2)
    if kind == "jeans":
        s.sides(LEG, 0, 10, 4, 1, shade(c1, 1.25))
    s.sides(LEG, 0, 10, 4, 2, shoe)
    s.rect(LEG, "bottom", 0, 0, 4, 4, shoe)


def draw_skirt_overlay(s, c, rows=5):
    """ワンピース・スカートの裾を胴の下の脚（上部）に塗る（左右の脚は同じ UV）。"""
    c = hexc(c)
    s.sides(LEG, 0, 0, 4, rows, c)
    s.rect(LEG, "top", 0, 0, 4, 4, c)


# ---------------------------------------------------------------- 役ごとの定義
def person(tone_i, hair_i, style, rnd_seed):
    rnd = random.Random(rnd_seed)
    return SKIN_TONES[tone_i % len(SKIN_TONES)], HAIR_COLORS[hair_i % len(HAIR_COLORS)], style, rnd


def build(role, idx):
    s = Skin()
    seed = f"{role}-{idx}"
    r = random.Random(seed)

    def pick(lst):
        return lst[r.randrange(len(lst))]

    tone = pick(SKIN_TONES)
    hair = pick(HAIR_COLORS[:7])
    hair_style = pick(["short", "short", "spiky", "sidepart", "bob", "long", "ponytail"])
    eye = pick(["3a2a22", "2a3a55", "3a4a2a", "4a2a3a"])
    glasses = None
    mustache = False
    cap = None

    if role == "CLERK":
        aprons = ["3fae6a", "e0603a", "3a78d0", "e8b030"]
        shirts = ["ffffff", "fff3d0", "e8f0ff", "ffffff"]
        draw_torso(s, "apron", shirts[idx % 4], aprons[idx % 4], tone=tone)
        draw_legs(s, "pants", pick(["2d3a55", "3a3a44", "55463a"]), tone=tone)
        hair_style = ["short", "ponytail", "bob", "spiky"][idx % 4]
    elif role == "SECURITY":
        navy = ["1f2f5a", "28324a", "202226"][idx % 3]
        draw_torso(s, "uniform", navy, "d8b04a", "8fb4e8", tone=tone)
        draw_legs(s, "pants", shade_hex(navy, 0.85), shoe="141418", tone=tone)
        cap = (navy, "d8b04a")
        hair_style = "cap"
        if idx == 2:
            mustache = True
    elif role == "FURNITURE_STAFF":
        yellow = ["f5d033", "f7c820", "f2dc4a"][idx % 3]
        collar = ["2a5fb0", "2a2a30", "3a9a5a"][idx % 3]
        draw_torso(s, "polo", yellow, collar, tone=tone)
        draw_legs(s, "pants", ["2a3a6a", "6a5a40", "2a2a30"][idx % 3], tone=tone)
        hair_style = ["short", "ponytail", "spiky"][idx % 3]
    elif role == "OFFICE_WORKER":
        jackets = ["3a3d4a", "232a44", "55524e", "40384a"]
        ties = ["c83a3a", "2a62c8", "2f9a52", "e0b020"]
        draw_torso(s, "suit", jackets[idx % 4], "ffffff", ties[idx % 4], tone=tone)
        draw_legs(s, "pants", shade_hex(jackets[idx % 4], 0.9), shoe="1c1c22", tone=tone)
        hair_style = ["short", "sidepart", "spiky", "bob"][idx % 4]
        if idx == 3:  # スーツの女性
            draw_legs(s, "skirt", shade_hex(jackets[idx % 4], 0.9), shoe="1c1c22", tone=tone, c2="2a2a30")
            hair_style = "long"
    elif role == "BOSS":
        jackets = ["1d1d24", "34343c", "2a3050"][idx % 3]
        draw_torso(s, "suit", jackets, "ffffff", ["b8202a", "d8b04a", "2a8a5a"][idx % 3], tone=tone)
        if idx == 1:  # 縞々スーツ
            for x in range(0, 8, 2):
                s.rect(BODY, "front", x, 6, 1, 6, shade(hexc(jackets), 1.3), False)
            for x in range(0, 4, 2):
                s.sides(ARM, x, 0, 1, 10, shade(hexc(jackets), 1.3))
        draw_legs(s, "pants", shade_hex(jackets, 0.9), shoe="141418", tone=tone)
        hair = pick(["2b2018", "6b6b78", "1d1d26"])
        hair_style = ["sidepart", "short", "sidepart"][idx % 3]
        glasses = ["222233", "3a2a1a", "222233"][idx % 3]
        mustache = idx == 2
    elif role == "TEACHER":
        if idx == 0:
            draw_torso(s, "jersey", "d83a3a", "ffffff", tone=tone)
            draw_legs(s, "jersey", "c03030", tone=tone, c2="ffffff")
        elif idx == 1:
            draw_torso(s, "jersey", "2a4a9a", "ffffff", tone=tone)
            draw_legs(s, "jersey", "233f86", tone=tone, c2="ffffff")
            hair_style = "short"
        else:
            draw_torso(s, "cardigan", "d8b08a", "ffffff", tone=tone)
            draw_legs(s, "pants", "4a4a5a", tone=tone)
            hair_style = "bob"
        if idx == 0:
            hair_style = "ponytail"
    elif role == "PRINCIPAL":
        jackets = ["4a3a2e", "55555e", "2a2f3a"][idx % 3]
        draw_torso(s, "suit", jackets, "f4f4f4", ["3a5a9a", "8a2a2a", "5a7a3a"][idx % 3], tone=tone)
        draw_legs(s, "pants", shade_hex(jackets, 0.9), shoe="1c1c22", tone=tone)
        hair = pick(["6b6b78", "8a8a96", "4a4a52"])
        hair_style = "bald_top"
        glasses = ["5a4a2a", None, "3a3a44"][idx % 3]
        mustache = idx == 1
    elif role == "SHOPPER":
        combos = [
            ("tshirt", "e0603a", "2a3a6a", "jeans"),
            ("hoodie", "3a78d0", "3a3a44", "pants"),
            ("dress", "e86a9a", "ffffff", "skirt"),
            ("sweater", "f0e0c0", "c8503a", "jeans"),
            ("jacket", "5a8a4a", "e8e0d0", "pants"),
            ("tshirt", "f2c030", "3a3a44", "shorts"),
            ("hoodie", "9a5ad0", "2a2a34", "jeans"),
            ("coat", "a86a3a", "e84a4a", "pants"),
        ]
        k, c1, c2, lk = combos[idx % len(combos)]
        draw_torso(s, k, c1, c2, tone=tone)
        if k == "dress":
            draw_legs(s, "skirt", "e86a9a", tone=tone, c2="ffffff")
            draw_skirt_overlay(s, "e86a9a", 6)
            draw_legs_shoes_only(s, tone)
            hair_style = "long"
        else:
            draw_legs(s, lk, ["2a3a6a", "3a3a44", "5a4a3a"][idx % 3] if lk != "shorts" else "4a6aa0", tone=tone, c2="ffffff")
        if idx in (1, 6):
            hair_style = pick(["short", "spiky"])
        hair = HAIR_COLORS[(idx * 3 + 1) % len(HAIR_COLORS)]
    elif role == "PEDESTRIAN":
        combos = [
            ("coat", "6a4a3a", "c83a3a", "pants"),
            ("jacket", "2a7a9a", "e8e0d0", "jeans"),
            ("sweater", "d8d0c0", "5a7ab0", "pants"),
            ("tshirt", "e8e8f0", "d83a3a", "jeans"),
            ("hoodie", "3a3a44", "ffffff", "pants"),
            ("coat", "3a5a3a", "e8c040", "pants"),
        ]
        k, c1, c2, lk = combos[idx % len(combos)]
        draw_torso(s, k, c1, c2, tone=tone)
        draw_legs(s, lk, ["2a3a5a", "4a4a54", "55463a"][idx % 3], tone=tone, c2="ffffff")
        hair = HAIR_COLORS[(idx * 2 + 4) % len(HAIR_COLORS)]
    elif role == "CONVENIENCE_CLERK":
        if idx == 0:
            draw_torso(s, "polo", "3aa86a", "e0463a", tone=tone)
            hair_style = "short"
        elif idx == 1:
            draw_torso(s, "sweater", "f4f4f8", "2a62c8", tone=tone)
            hair_style = "ponytail"
        else:
            draw_torso(s, "polo", "e8782a", "ffffff", tone=tone)
            cap = ("e8782a", "ffffff")
            hair_style = "cap"
        draw_legs(s, "pants", ["2d3a55", "3a3a44", "2a2a30"][idx % 3], tone=tone)
    elif role == "WAITER":
        if idx == 2:
            draw_torso(s, "apron", "ffffff", "2a2a30", tone=tone)
            draw_legs(s, "pants", "2a2a30", shoe="141418", tone=tone)
            hair_style = "ponytail"
        else:
            vest = ["26262c", "5a1f2a"][idx % 2]
            draw_torso(s, "suit", vest, "ffffff", ["c83a3a", "e0b020"][idx % 2], tone=tone)
            draw_legs(s, "pants", "1c1c22", shoe="141418", tone=tone)
            hair_style = ["sidepart", "short"][idx % 2]
    elif role == "LIBRARIAN":
        cards = [("6a8a5a", "f4ecd8"), ("8a6a4a", "e8e0d0"), ("7a5a8a", "f0e8f0")][idx % 3]
        draw_torso(s, "cardigan", cards[0], cards[1], tone=tone)
        draw_legs(s, "skirt" if idx != 1 else "pants", ["4a4a5a", "5a4a3a", "3a3a4a"][idx % 3], tone=tone, c2="e8e8ee")
        hair_style = ["bob", "sidepart", "ponytail"][idx % 3]
        glasses = ["3a2a1a", "222233", "8a3a3a"][idx % 3]
        if idx == 2:
            hair = pick(["6b6b78", "8a8a96"])
    elif role == "STUDENT":
        if idx == 0:  # 学ラン風
            draw_torso(s, "jacket", "1f2a55", "e8e8f0", tone=tone)
            draw_legs(s, "pants", "1c2448", shoe="141418", tone=tone)
            hair_style = "short"
        elif idx == 1:  # セーラー風
            draw_torso(s, "tshirt", "f4f4fa", "2a3a8a", tone=tone)
            s.rect(BODY, "front", 1, 1, 6, 2, hexc("2a3a8a"))
            s.rect(BODY, "front", 3, 3, 2, 2, hexc("c83a3a"))
            draw_legs(s, "skirt", "2a3a6a", tone=tone, c2="ffffff")
            draw_skirt_overlay(s, "2a3a6a", 5)
            draw_legs_shoes_only(s, tone)
            hair_style = "bob"
        else:  # 体操服
            draw_torso(s, "tshirt", "f4f4fa", "d83a3a", tone=tone)
            s.rect(BODY, "front", 2, 0, 4, 1, hexc("d83a3a"))
            draw_legs(s, "shorts", "2a3a8a", tone=tone, c2="ffffff")
            hair_style = "spiky"
    elif role == "PE_TEACHER":
        combos = [("2a9a5a", "ffffff", "jersey"), ("1e1e24", "f08a2a", "jersey"), ("e8e8f0", "d83a3a", "tshirt")][idx % 3]
        draw_torso(s, combos[2], combos[0], combos[1], tone=tone)
        if combos[2] == "jersey":
            draw_legs(s, "jersey", shade_hex(combos[0], 0.92), tone=tone, c2=combos[1])
        else:
            draw_legs(s, "shorts", "2a3a6a", tone=tone, c2="ffffff")
        s.put(BODY, "front", 4, 2, hexc("f2d030"), False)  # ホイッスル
        s.put(BODY, "front", 4, 3, hexc("f2d030"), False)
        hair_style = ["short", "spiky", "short"][idx % 3]
        glasses = "1a1a22" if idx == 1 else None
        mustache = idx == 2
    elif role == "STATION_STAFF":
        navy = ["2a4a8a", "3a4a5a", "28324a"][idx % 3]
        draw_torso(s, "uniform", navy, "e8e8ee", "e8e8ee", tone=tone)
        draw_legs(s, "pants", shade_hex(navy, 0.8), shoe="141418", tone=tone)
        cap = (shade_hex(navy, 0.9), ["e0463a", "d8b04a", "e0463a"][idx % 3])
        hair_style = "cap"
        mustache = idx == 1
    elif role == "ARCADE_STAFF":
        if idx == 0:
            draw_torso(s, "polo", "8a4ad0", "f0d020", tone=tone)
            draw_legs(s, "jeans", "2a3a6a", tone=tone)
            hair_style = "spiky"
        elif idx == 1:
            draw_torso(s, "tshirt", "20c0d0", "f050a0", tone=tone)
            draw_legs(s, "jeans", "3a3a44", tone=tone)
            hair_style = "ponytail"
        else:
            draw_torso(s, "apron", "2a2a3a", "e0309a", tone=tone)
            draw_legs(s, "pants", "2a2a30", tone=tone)
            hair_style = "short"
            hair = "e6a8b8"
    elif role == "THEATER_STAFF":
        if idx == 2:
            draw_torso(s, "suit", "1d1d24", "ffffff", "c83a3a", tone=tone)
            cap = ("7a1f2e", "d8b04a")
            hair_style = "cap"
        else:
            draw_torso(s, "suit", ["7a1f2e", "1d1d24"][idx % 2], "ffffff", "d8b04a", tone=tone)
            hair_style = ["bob", "sidepart"][idx % 2]
        draw_legs(s, "pants", "1c1c22", shoe="141418", tone=tone)
    elif role == "PARK_VISITOR":
        if idx == 0:
            draw_torso(s, "tshirt", "f2c030", "3a3a44", tone=tone)
            draw_legs(s, "shorts", "4a6aa0", tone=tone, c2="ffffff")
            hair_style = "ponytail"
        elif idx == 1:
            draw_torso(s, "sweater", "c8b090", "8a6a4a", tone=tone)
            draw_legs(s, "pants", "5a4a3a", tone=tone)
            hair = pick(["8a8a96", "6b6b78"])
            hair_style = "bald_top"
            glasses = "5a4a2a"
        else:
            draw_torso(s, "hoodie", "2aa0a0", "3a3a44", tone=tone)
            draw_legs(s, "jeans", "2a3a5a", tone=tone)
            hair_style = "short"
    else:
        raise ValueError(role)

    draw_face(s, tone, r, eye, glasses, "smile", mustache)
    draw_hair(s, hair, hair_style, r)
    if cap:
        draw_cap(s, cap[0], cap[1])
    return s


def draw_legs_shoes_only(s, tone):
    shoe = hexc("5a3a2a")
    s.sides(LEG, 0, 10, 4, 2, shoe)
    s.rect(LEG, "bottom", 0, 0, 4, 4, shoe)


def draw_cap(s, color, badge):
    """警備員の帽子（帽子レイヤー）。前面に金のバッジ、つば。"""
    c = hexc(color)
    b = hexc(badge)
    for f, rows in (("right", 3), ("left", 3), ("back", 3), ("front", 3)):
        s.rect(HAT, f, 0, 0, 8, rows, c)
    s.rect(HAT, "top", 0, 0, 8, 8, shade(c, 1.1))
    s.rect(HAT, "front", 0, 2, 8, 1, shade(c, 0.7))  # つば
    s.rect(HAT, "front", 3, 0, 2, 2, b)
    s.put(HAT, "front", 3, 0, shade(b, 1.2), False)
    s.rect(HAT, "top", 0, 7, 8, 1, shade(c, 0.7))
    # ベース層（頭）にも帽子の色を（隙間対策）
    s.rect(HEAD, "top", 0, 0, 8, 8, c)
    for f in ("right", "left", "back"):
        s.rect(HEAD, f, 0, 0, 8, 2, c)


def shade_hex(h, f):
    c = shade(hexc(h), f)
    return "%02x%02x%02x" % c[:3]


COUNTS = {
    "SHOPPER": 8, "PEDESTRIAN": 6, "CLERK": 4, "OFFICE_WORKER": 4,
    "SECURITY": 3, "FURNITURE_STAFF": 3, "BOSS": 3, "TEACHER": 3, "PRINCIPAL": 3,
    "CONVENIENCE_CLERK": 3, "WAITER": 3, "LIBRARIAN": 3, "STUDENT": 3, "PE_TEACHER": 3,
    "STATION_STAFF": 3, "ARCADE_STAFF": 3, "THEATER_STAFF": 3, "PARK_VISITOR": 3,
}
LABELS = {
    "SHOPPER": "買い物客", "PEDESTRIAN": "通行人", "CLERK": "店員", "OFFICE_WORKER": "会社員",
    "SECURITY": "警備員", "FURNITURE_STAFF": "家具屋", "BOSS": "部長", "TEACHER": "先生", "PRINCIPAL": "教頭",
    "CONVENIENCE_CLERK": "コンビニ", "WAITER": "ウェイター", "LIBRARIAN": "司書", "STUDENT": "生徒", "PE_TEACHER": "体育教師",
    "STATION_STAFF": "駅員", "ARCADE_STAFF": "ゲーセン", "THEATER_STAFF": "映画館", "PARK_VISITOR": "公園の人",
}
ORDER = ["SHOPPER", "CLERK", "SECURITY", "FURNITURE_STAFF", "OFFICE_WORKER", "BOSS", "TEACHER", "PRINCIPAL", "PEDESTRIAN",
         "CONVENIENCE_CLERK", "WAITER", "LIBRARIAN", "STUDENT", "PE_TEACHER", "STATION_STAFF", "ARCADE_STAFF", "THEATER_STAFF", "PARK_VISITOR"]


def front_view(img, scale=6):
    """正面の人型に組み立てた絵（プレビュー用）。"""
    W, H = 16, 32
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))

    def paste(box_face, dst):
        out.alpha_composite(img.crop((box_face[0], box_face[1], box_face[0] + box_face[2], box_face[1] + box_face[3])), dst)

    paste(faces(HEAD)["front"], (4, 0))
    paste(faces(BODY)["front"], (4, 8))
    paste(faces(ARM)["front"], (0, 8))
    left_arm = img.crop((faces(ARM)["front"][0], faces(ARM)["front"][1], faces(ARM)["front"][0] + 4, faces(ARM)["front"][1] + 12)).transpose(Image.FLIP_LEFT_RIGHT)
    out.alpha_composite(left_arm, (12, 8))
    paste(faces(LEG)["front"], (4, 20))
    leg = img.crop((faces(LEG)["front"][0], faces(LEG)["front"][1], faces(LEG)["front"][0] + 4, faces(LEG)["front"][1] + 12)).transpose(Image.FLIP_LEFT_RIGHT)
    out.alpha_composite(leg, (8, 20))
    # 髪・帽子レイヤーを頭に重ねる
    hat = img.crop((faces(HAT)["front"][0], faces(HAT)["front"][1], faces(HAT)["front"][0] + 8, faces(HAT)["front"][1] + 8))
    out.alpha_composite(hat, (4, 0))
    return out.resize((W * scale, H * scale), Image.NEAREST)


def main():
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(os.path.dirname(PREVIEW), exist_ok=True)
    skins = {}
    for role in ORDER:
        for i in range(COUNTS[role]):
            s = build(role, i)
            path = os.path.join(OUT, f"{role.lower()}_{i}.png")
            s.img.save(path)
            skins[(role, i)] = s.img
    # プレビュー
    scale = 5
    cell_w, cell_h = 16 * scale + 8, 32 * scale + 8
    max_n = max(COUNTS.values())
    label_w = 120
    sheet = Image.new("RGBA", (label_w + cell_w * max_n, cell_h * len(ORDER)), (236, 240, 246, 255))
    d = ImageDraw.Draw(sheet)
    font = None
    for p in ("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"):
        if os.path.exists(p):
            try:
                font = ImageFont.truetype(p, 18)
                break
            except Exception:
                pass
    for ri, role in enumerate(ORDER):
        y = ri * cell_h
        d.rectangle([0, y, sheet.width, y + cell_h - 1], fill=(236, 240, 246, 255) if ri % 2 == 0 else (224, 230, 240, 255))
        d.text((8, y + cell_h // 2 - 22), LABELS[role], fill=(30, 30, 50, 255), font=font)
        d.text((8, y + cell_h // 2 + 2), f"{role.lower()} x{COUNTS[role]}", fill=(90, 90, 110, 255), font=ImageFont.load_default())
        for i in range(COUNTS[role]):
            fv = front_view(skins[(role, i)], scale)
            sheet.alpha_composite(fv, (label_w + i * cell_w + 4, y + 4))
    sheet.convert("RGB").save(PREVIEW)
    print("skins:", sum(COUNTS.values()), "->", OUT)
    print("preview:", PREVIEW)


if __name__ == "__main__":
    main()
