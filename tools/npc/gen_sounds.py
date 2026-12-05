#!/usr/bin/env python3
"""NPC・車の音を合成して ogg にする（声っぽい短いもの・クラクション・ブレーキ）。
使い方（リポジトリのルートで）: python3 tools/npc/gen_sounds.py
出力: src/npc/main/resources/assets/meiwaku/sounds/npc/*.ogg（定義は agent/sounds/npc.json）
声は「声帯の波（のこぎり波）＋ 母音のフォルマント共鳴」で作る。実在の声の録音は使わない。
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy.signal import lfilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "src/npc/main/resources/assets/meiwaku/sounds/npc")
SR = 32000

FORMANTS = {  # (F1, F2, F3) Hz
    "a": (800, 1200, 2800),
    "o": (500, 900, 2600),
    "u": (330, 1100, 2500),
    "e": (480, 1900, 2700),
    "i": (300, 2200, 3000),
}


def resonator(x, f, bw):
    """2極の共鳴フィルタ（フォルマント）。"""
    r = np.exp(-np.pi * bw / SR)
    th = 2 * np.pi * f / SR
    b = [1 - r]
    a = [1, -2 * r * np.cos(th), r * r]
    return lfilter(b, a, x)


def glottal(f0_curve, rough=0.0, rng=None):
    """f0 の時間変化（Hz の配列）から声帯の波を作る。"""
    phase = np.cumsum(f0_curve) / SR
    saw = 2.0 * (phase - np.floor(phase + 0.5))
    # のこぎり波をなまらせて「ぶーん」とした声帯波に
    x = lfilter([1.0], [1.0, -0.92], saw)
    if rough > 0:
        rng = rng or np.random.default_rng(0)
        x = x * (1.0 + rough * rng.standard_normal(len(x)) * 0.5)
    return x


def vowel(x, v, mix=None):
    f1, f2, f3 = FORMANTS[v] if mix is None else mix
    y = resonator(x, f1, 90) * 1.0 + resonator(x, f2, 110) * 0.7 + resonator(x, f3, 160) * 0.35
    return y


def env(n, a=0.02, r=0.08, curve=1.0):
    e = np.ones(n)
    na = max(1, int(a * SR))
    nr = max(1, int(r * SR))
    e[:na] = np.linspace(0, 1, na) ** curve
    e[-nr:] = np.minimum(e[-nr:], np.linspace(1, 0, nr))
    return e


def syllable(dur, f0_a, f0_b, v, rough=0.0, vib=0.0, breath=0.0, rng=None, a=0.02, r=0.06):
    n = int(dur * SR)
    t = np.arange(n) / SR
    f0 = np.linspace(f0_a, f0_b, n) * (1 + vib * np.sin(2 * np.pi * 6.5 * t))
    x = glottal(f0, rough, rng)
    y = vowel(x, v)
    if breath > 0:
        rng = rng or np.random.default_rng(1)
        y = y + breath * vowel(rng.standard_normal(n), v)
    return y * env(n, a, r)


def silence(dur):
    return np.zeros(int(dur * SR))


def norm(y, peak=0.8):
    m = np.max(np.abs(y)) or 1.0
    return y / m * peak


def lowpass(x, fc):
    a = np.exp(-2 * np.pi * fc / SR)
    return lfilter([1 - a], [1, -a], x)


def bandpass_noise(n, lo, hi, rng):
    x = rng.standard_normal(n)
    x = lowpass(x, hi) - lowpass(x, lo)
    return x


def save(name, y):
    y = norm(y)
    os.makedirs(OUT, exist_ok=True)
    with tempfile.TemporaryDirectory() as td:
        wav = os.path.join(td, name + ".wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes((np.clip(y, -1, 1) * 32767).astype(np.int16).tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4",
                        os.path.join(OUT, name + ".ogg")], check=True)


# ---------------------------------------------------------------- 声
def startled(seed):
    """「ひゃっ！」: 息を吸うような短い声が一気に上がる。"""
    rng = np.random.default_rng(seed)
    base = 330 + 40 * seed
    y = np.concatenate([
        syllable(0.05, base * 0.9, base * 1.1, "i", breath=0.6, rng=rng, a=0.005, r=0.02),
        syllable(0.30, base * 1.25, base * 2.0, "a", vib=0.02, breath=0.12, rng=rng, a=0.01, r=0.12),
    ])
    return y


def startled_long(seed):
    """「うわあっ！」"""
    rng = np.random.default_rng(10 + seed)
    base = 200 + 30 * seed
    return np.concatenate([
        syllable(0.07, base, base * 1.5, "u", rng=rng, a=0.01, r=0.01),
        syllable(0.32, base * 1.9, base * 1.3, "a", vib=0.03, breath=0.1, rng=rng, a=0.01, r=0.14),
    ])


def angry(seed):
    """「こらっ！」: 低く、ざらついた2音。"""
    rng = np.random.default_rng(20 + seed)
    base = 150 + 12 * seed
    k = bandpass_noise(int(0.03 * SR), 1500, 5000, rng) * 0.6
    ko = np.concatenate([k, syllable(0.16, base * 1.3, base * 1.2, "o", rough=0.7, rng=rng, a=0.004, r=0.03)])
    ra = syllable(0.22, base * 1.25, base * 0.9, "a", rough=0.8, rng=rng, a=0.01, r=0.08)
    y = np.concatenate([ko, silence(0.03), ra])
    y = y / (np.max(np.abs(y)) or 1.0)
    return np.tanh(y * 1.3)


def laugh(seed):
    """「あはは！」: 息まじりの母音を f0 を下げながら繰り返す。"""
    rng = np.random.default_rng(30 + seed)
    base = 300 + 25 * seed
    parts = []
    n = 4 + seed
    for i in range(n):
        f = base * (1.0 - 0.07 * i)
        parts.append(syllable(0.075, f * 1.1, f * 0.95, "a", breath=0.5, vib=0.02, rng=rng, a=0.006, r=0.05))
        parts.append(silence(0.055))
    return np.concatenate(parts)


def embarrassed(seed):
    """「あわわ…」: 声が震えながら上ずる。"""
    rng = np.random.default_rng(40 + seed)
    base = 340 + 20 * seed
    return np.concatenate([
        syllable(0.14, base, base * 1.15, "a", vib=0.06, breath=0.15, rng=rng, a=0.01, r=0.03),
        syllable(0.12, base * 1.15, base * 1.05, "u", vib=0.08, breath=0.15, rng=rng, a=0.01, r=0.02),
        syllable(0.26, base * 1.2, base * 0.85, "a", vib=0.09, breath=0.1, rng=rng, a=0.01, r=0.12),
    ])


# ---------------------------------------------------------------- 車
def square_horn(freqs, dur, a=0.015, r=0.05):
    n = int(dur * SR)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for f in freqs:
        for h, amp in ((1, 1.0), (2, 0.35), (3, 0.5), (4, 0.15), (5, 0.25), (7, 0.1)):
            y += amp * np.sign(np.sin(2 * np.pi * f * h * t)) * 0.4 + 0.0 * t
    y = lowpass(y, 3800) * env(n, a, r)
    return y


def honk(seed):
    f = (410, 505) if seed == 1 else (380, 480)
    if seed == 1:  # 短く「ププッ」
        return np.concatenate([square_horn(f, 0.16), silence(0.07), square_horn(f, 0.22, r=0.08)])
    return square_horn(f, 0.55, r=0.1)  # 長く「プーッ」


def brake(seed):
    """キキーッ: 高いところで共鳴するノイズが下がっていく。"""
    rng = np.random.default_rng(50 + seed)
    n = int((0.85 + 0.15 * seed) * SR)
    t = np.arange(n) / SR
    noise = rng.standard_normal(n)
    out = np.zeros(n)
    # 共鳴周波数を 3.6kHz → 2.2kHz へゆっくり下げながらブロックごとにフィルタ
    block = 512
    zi = None
    for i in range(0, n, block):
        f = 3600 - 1400 * (i / n) + 80 * np.sin(i / SR * 40)
        r = np.exp(-np.pi * 180 / SR)
        th = 2 * np.pi * f / SR
        b = [1 - r]
        a = [1, -2 * r * np.cos(th), r * r]
        seg = noise[i:i + block]
        if zi is None:
            zi = np.zeros(2)
        out[i:i + block], zi = lfilter(b, a, seg, zi=zi)
    out *= (1 + 0.25 * np.sin(2 * np.pi * 55 * t))
    rumble = lowpass(rng.standard_normal(n), 220) * 1.5
    y = out * 3.0 + rumble * np.linspace(1, 0.2, n)
    return y * env(n, 0.04, 0.35)


def main():
    for i in (1, 2):
        save(f"startled{i}", startled(i) if i == 1 else startled_long(i))
        save(f"angry{i}", angry(i))
        save(f"laugh{i}", laugh(i))
        save(f"embarrassed{i}", embarrassed(i))
        save(f"car_honk{i}", honk(i))
        save(f"car_brake{i}", brake(i))
    print("sounds ->", OUT)


if __name__ == "__main__":
    main()
