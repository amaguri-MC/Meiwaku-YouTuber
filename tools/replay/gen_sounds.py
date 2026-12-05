#!/usr/bin/env python3
"""replay 担当の効果音を合成して ogg にする（標準ライブラリ + ffmpeg）。
出力: src/replay/main/resources/assets/meiwaku/sounds/replay/{switch,end}.ogg
  switch = クリップ切替の「シュッ」(ノイズのスイープ + 短い上昇音)
  end    = 終了カードの「ちゃんちゃん♪」(明るい 3 音のファンファーレ)
"""
import math, os, random, struct, subprocess, tempfile, wave

RATE = 44100
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "src", "replay", "main", "resources", "assets", "meiwaku", "sounds", "replay")


def write_wav(path, samples):
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", max(-32767, min(32767, int(s * 32767)))) for s in samples))


def to_ogg(samples, name):
    os.makedirs(OUT, exist_ok=True)
    with tempfile.TemporaryDirectory() as td:
        wav = os.path.join(td, name + ".wav")
        write_wav(wav, samples)
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4",
                        os.path.join(OUT, name + ".ogg")], check=True)


def switch():
    random.seed(7)
    n = int(RATE * 0.35)
    out = []
    lp = 0.0
    for i in range(n):
        t = i / RATE
        env = math.sin(math.pi * min(1.0, i / n)) ** 1.5
        # ノイズを高域寄りにして、スイープさせる
        a = 0.05 + 0.9 * (i / n)
        lp += a * (random.uniform(-1, 1) - lp)
        noise = (random.uniform(-1, 1) - lp) * 0.5
        f = 400 + 1800 * (i / n) ** 2
        tone = math.sin(2 * math.pi * f * t) * 0.25
        out.append((noise + tone) * env * 0.8)
    to_ogg(out, "switch")


def note(freq, dur, vol=0.5):
    n = int(RATE * dur)
    s = []
    for i in range(n):
        t = i / RATE
        env = min(1.0, i / (RATE * 0.005)) * math.exp(-3.2 * t / dur)
        v = (math.sin(2 * math.pi * freq * t) + 0.4 * math.sin(2 * math.pi * freq * 2 * t)
             + 0.2 * math.sin(2 * math.pi * freq * 3 * t))
        s.append(v * env * vol / 1.6)
    return s


def end():
    seq = [(523.25, 0.14), (659.25, 0.14), (783.99, 0.14), (1046.5, 0.55)]
    out = []
    for f, d in seq:
        out.extend(note(f, d))
    # 最後は和音で締める
    tail = [a + b + c for a, b, c in zip(note(523.25, 0.55, 0.35), note(659.25, 0.55, 0.35), note(783.99, 0.55, 0.35))]
    for i, v in enumerate(tail):
        pos = len(out) - len(tail) + i
        if pos >= 0:
            out[pos] += v
        else:
            out.append(v)
    to_ogg(out, "end")


if __name__ == "__main__":
    switch()
    end()
    print("wrote", OUT)
