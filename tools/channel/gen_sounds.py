#!/usr/bin/env python3
"""channel の効果音を合成して ogg にする（正弦波・矩形波・ノイズ + エンベロープ）。
 - coin.ogg    : 通知の「チャリン」
 - fanfare.ogg : アップ完了の短いファンファーレ
 - ban.ogg     : チャンネル停止の「ブーッ」ブザー
使い方: python3 tools/channel/gen_sounds.py（ffmpeg が必要）"""
import math
import random
import struct
import subprocess
import tempfile
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "src/channel/main/resources/assets/meiwaku/sounds/channel"
SR = 44100


def tone(freq, dur, harmonics=((1, 1.0),), decay=6.0, attack=0.004, wave_type="sin", vib=0.0):
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        env = min(1.0, t / attack) * math.exp(-decay * t)
        f = freq * (1 + vib * math.sin(2 * math.pi * 6 * t))
        v = 0.0
        for mult, amp in harmonics:
            ph = 2 * math.pi * f * mult * t
            if wave_type == "square":
                v += amp * (1.0 if math.sin(ph) >= 0 else -1.0)
            else:
                v += amp * math.sin(ph)
        out.append(v * env)
    return out


def mix(*tracks):
    n = max(len(t) for t in tracks)
    out = [0.0] * n
    for t in tracks:
        for i, v in enumerate(t):
            out[i] += v
    return out


def delay(track, sec):
    return [0.0] * int(SR * sec) + track


def normalize(track, peak=0.85):
    m = max(1e-9, max(abs(v) for v in track))
    return [v / m * peak for v in track]


def write_wav(path, track):
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, v)) * 32767)) for v in track))


def coin():
    metal = ((1, 1.0), (2.0, 0.45), (3.01, 0.25), (5.4, 0.12))
    a = tone(1319, 0.12, metal, decay=14)             # E6
    b = tone(1760, 0.45, metal, decay=7)              # A6
    return normalize(mix(a, delay(b, 0.07)))


def fanfare():
    brass = ((1, 1.0), (2, 0.5), (3, 0.33), (4, 0.2))
    notes = [(523.25, 0.0, 0.14), (659.25, 0.14, 0.14), (783.99, 0.28, 0.14), (1046.5, 0.42, 0.7)]  # C5 E5 G5 C6
    tracks = []
    for f, start, dur in notes:
        tracks.append(delay(tone(f, dur, brass, decay=3.0 if dur > 0.2 else 5.0, attack=0.01, wave_type="square", vib=0.004), start))
    chord = mix(tone(523.25, 0.7, brass, decay=3.0, wave_type="square"), tone(659.25, 0.7, brass, decay=3.0, wave_type="square"),
                tone(783.99, 0.7, brass, decay=3.0, wave_type="square"))
    tracks.append([v * 0.4 for v in delay(chord, 0.42)])
    return normalize(mix(*tracks), 0.8)


def ban():
    random.seed(7)
    tracks = []
    for start in (0.0, 0.55):
        buzz = mix(tone(150, 0.45, ((1, 1.0), (1.5, 0.6)), decay=0.6, attack=0.005, wave_type="square"),
                   tone(157, 0.45, ((1, 1.0),), decay=0.6, attack=0.005, wave_type="square"))
        # トレモロ + ざらざら
        buzz = [v * (0.75 + 0.25 * math.sin(2 * math.pi * 30 * i / SR)) + random.uniform(-0.15, 0.15) for i, v in enumerate(buzz)]
        tracks.append(delay(buzz, start))
    return normalize(mix(*tracks), 0.8)


def to_ogg(track, name):
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as d:
        wav = Path(d) / (name + ".wav")
        write_wav(wav, track)
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "4", str(OUT / (name + ".ogg"))], check=True)
    print("wrote", OUT / (name + ".ogg"))


if __name__ == "__main__":
    to_ogg(coin(), "coin")
    to_ogg(fanfare(), "fanfare")
    to_ogg(ban(), "ban")
