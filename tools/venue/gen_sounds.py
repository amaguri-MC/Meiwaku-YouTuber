"""効果音の合成（numpy）→ wav → ogg(libvorbis)。agent/sounds/venue.json も出力。"""
import json, os, subprocess, wave, tempfile
import numpy as np
from lib import ROOT, RES, mk

SR = 44100
rng = np.random.default_rng(20261205)
OUT = os.path.join(RES, 'assets', 'meiwaku', 'sounds', 'venue')


def t_(d): return np.arange(int(SR * d)) / SR
def noise(n): return rng.uniform(-1, 1, n)


def lowpass(x, k):
    if k <= 1: return x
    c = np.cumsum(np.insert(x, 0, 0.0)); y = (c[k:] - c[:-k]) / k
    return np.concatenate([np.full(k - 1, y[0]), y])


def highpass(x, k): return x - lowpass(x, k)


def env(n, a=0.005, r=0.1, curve=1.0):
    e = np.ones(n); na, nr = int(SR * a), int(SR * r)
    if na > 0: e[:na] = np.linspace(0, 1, na) ** curve
    if nr > 0: e[-nr:] *= np.linspace(1, 0, nr) ** curve
    return e


def bell(freq, dur, decay=6.0, vol=1.0):
    t = t_(dur)
    x = np.sin(2 * np.pi * freq * t) + 0.35 * np.sin(2 * np.pi * freq * 2.0 * t) + 0.12 * np.sin(2 * np.pi * freq * 3.01 * t)
    return vol * x * np.exp(-decay * t) * env(len(t), 0.003, 0.02)


def place(parts, total):
    out = np.zeros(int(SR * total))
    for start, x in parts:
        i = int(SR * start); out[i:i + len(x)] += x[:len(out) - i]
    return out


NOTE = {'C5': 523.25, 'D5': 587.33, 'E5': 659.25, 'F5': 698.46, 'G5': 783.99, 'A5': 880.0, 'B5': 987.77, 'C6': 1046.5, 'D6': 1174.7, 'E6': 1318.5, 'G6': 1568.0,
        'G4': 392.0, 'A4': 440.0, 'B4': 493.88, 'C4': 261.63, 'E4': 329.63, 'F4': 349.23}


def door_chime():     # ピロリロリン
    seq = ['E6', 'C6', 'E6', 'G6', 'E6', 'C6']
    return place([(i * 0.085, bell(NOTE[n], 0.5, 7.0, 0.8)) for i, n in enumerate(seq)], 1.0)


def ding_dong():      # ピンポーン
    return place([(0.0, bell(880.0, 0.7, 5.0)), (0.42, bell(659.25, 1.1, 3.4))], 1.6)


def shh():            # シーッ
    n = int(SR * 1.3)
    x = highpass(noise(n), 6) - 0.3 * highpass(noise(n), 40)
    x = lowpass(x, 2)
    return x * np.sin(np.linspace(0, np.pi, n)) ** 1.5 * 0.9


def train_melody():   # 発車メロディ（自作の短いチャイム 3.5 秒）
    seq = [('E5', 0.0), ('G5', 0.28), ('C6', 0.56), ('G5', 0.84), ('A5', 1.2), ('C6', 1.48), ('E6', 1.76), ('D6', 2.2), ('C6', 2.5), ('G5', 2.8), ('C6', 3.1)]
    parts = []
    for n, s in seq:
        t = t_(0.7)
        x = np.sin(2 * np.pi * NOTE[n] * t) * 0.8 + np.sin(2 * np.pi * NOTE[n] * 2 * t) * 0.25 + np.sin(2 * np.pi * NOTE[n] * 0.5 * t) * 0.2
        parts.append((s, x * np.exp(-3.2 * t) * env(len(t), 0.004, 0.05)))
    return place(parts, 4.3)


def train_door():     # ドア開閉のチャイム（ピンポン）＋エア音
    ch = place([(0.0, bell(1046.5, 0.45, 8.0, 0.8)), (0.2, bell(784.0, 0.5, 8.0, 0.8))], 0.9)
    n = int(SR * 0.9)
    air = lowpass(noise(n), 3) * np.linspace(0.0, 1, n) ** 0.5 * np.exp(-3 * t_(0.9)) * 0.5
    return ch + air


def train_rumble():   # 近づく電車
    n = int(SR * 3.5); t = t_(3.5)
    low = lowpass(noise(n), 60) * 4.0
    clack = np.zeros(n)
    for k in range(0, int(3.5 * 9)):
        i = int(SR * k / 9.0)
        if i + 800 < n: clack[i:i + 800] += noise(800) * np.exp(-np.linspace(0, 9, 800)) * 0.5
    x = (low + clack + 0.4 * np.sin(2 * np.pi * 55 * t)) * np.linspace(0.2, 1.0, n) ** 1.3
    return x * env(n, 0.3, 0.8)


def gate_beep():      # ピッ
    t = t_(0.09)
    return np.sin(2 * np.pi * 1850 * t) * env(len(t), 0.003, 0.02)


def gate_slam():      # バタン
    n = int(SR * 0.7); t = t_(0.7)
    thud = np.sin(2 * np.pi * (140 * np.exp(-6 * t) + 45) * t) * np.exp(-7 * t) * 1.2
    clang = (np.sin(2 * np.pi * 620 * t) + np.sin(2 * np.pi * 947 * t) * 0.6) * np.exp(-14 * t) * 0.35
    return thud + clang + highpass(noise(n), 8) * np.exp(-40 * t) * 0.7


def buzzer():         # 警告ブザー
    t = t_(1.0)
    sq = np.sign(np.sin(2 * np.pi * 190 * t)) * 0.6 + np.sign(np.sin(2 * np.pi * 197 * t)) * 0.4
    gate = (np.sin(2 * np.pi * 7 * t) > 0).astype(float)
    return sq * (0.35 + 0.65 * gate) * env(len(t), 0.005, 0.08)


def punch():          # ドン
    n = int(SR * 0.6); t = t_(0.6)
    body = np.sin(2 * np.pi * (170 * np.exp(-9 * t) + 38) * t) * np.exp(-6 * t) * 1.4
    snap = lowpass(noise(n), 3) * np.exp(-35 * t) * 0.9
    return body + snap


def medals():         # ジャラジャラ
    parts = []
    for _ in range(46):
        f = rng.uniform(2600, 5200)
        t = t_(0.14)
        x = (np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * f * 1.52 * t)) * np.exp(-26 * t)
        parts.append((rng.uniform(0, 1.5), x * rng.uniform(0.2, 0.7)))
    return place(parts, 1.8)


def coin():           # チャリン
    return place([(0.0, bell(2093.0, 0.35, 11.0, 0.7)), (0.06, bell(2793.0, 0.5, 9.0, 0.7))], 0.7)


def fountain():       # ザー
    n = int(SR * 2.4)
    x = lowpass(noise(n), 3) * 1.4 + highpass(noise(n), 16) * 0.6
    wob = 0.75 + 0.25 * np.sin(2 * np.pi * 3.1 * t_(2.4) + 1.0)
    return x * wob * env(n, 0.2, 0.5)


def pour():           # ゴボゴボ
    n = int(SR * 1.2); out = lowpass(noise(n), 5) * 0.5
    for k in range(14):
        i = int(SR * k * 0.08); t = t_(0.09)
        f = rng.uniform(380, 900)
        out[i:i + len(t)] += np.sin(2 * np.pi * (f + 900 * t) * t) * np.exp(-30 * t) * 0.6 if i + len(t) <= n else 0
    return out * env(n, 0.02, 0.2)


def crane():          # クレーンのモーター
    t = t_(1.6)
    f = 150 + 22 * np.sin(2 * np.pi * 2.0 * t)
    ph = np.cumsum(f) / SR
    x = 2 * (ph - np.floor(ph + 0.5)) * 0.5 + np.sin(2 * np.pi * np.cumsum(f * 2.01) / SR) * 0.2
    return lowpass(x, 3) * env(len(t), 0.05, 0.25) + lowpass(noise(len(t)), 8) * 0.15


def boing():          # ぼよーん
    t = t_(0.7)
    f = 260 + 220 * np.exp(-3 * t) * np.sin(2 * np.pi * 9 * t) + 120 * np.exp(-2 * t)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-3.5 * t) * env(len(t), 0.004, 0.05)


def thud():           # ドスン
    t = t_(0.5)
    return np.sin(2 * np.pi * (110 * np.exp(-8 * t) + 40) * t) * np.exp(-9 * t) * 1.3 + lowpass(noise(len(t)), 6) * np.exp(-30 * t)


SOUNDS = {'door_chime': door_chime, 'ding_dong': ding_dong, 'shh': shh, 'train_melody': train_melody, 'train_door': train_door,
          'train_rumble': train_rumble, 'gate_beep': gate_beep, 'gate_slam': gate_slam, 'buzzer': buzzer, 'punch': punch,
          'medals': medals, 'coin': coin, 'fountain': fountain, 'pour': pour, 'crane': crane, 'boing': boing, 'thud': thud}


def main():
    os.makedirs(OUT, exist_ok=True)
    events = {}
    for name, fn in SOUNDS.items():
        x = np.asarray(fn(), dtype=float)
        x = x / (np.max(np.abs(x)) + 1e-9) * 0.85
        pcm = (x * 32767).astype('<i2')
        with tempfile.TemporaryDirectory() as td:
            wav = os.path.join(td, name + '.wav')
            with wave.open(wav, 'wb') as w:
                w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
            subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '4', os.path.join(OUT, name + '.ogg')], check=True)
        events[f'venue.{name}'] = {'sounds': [f'meiwaku:venue/{name}'], 'subtitle': f'meiwaku.venue.sub.{name}'}
    with open(mk(os.path.join(ROOT, 'agent', 'sounds', 'venue.json')), 'w', encoding='utf-8') as f:
        json.dump(events, f, ensure_ascii=False, indent='\t')
    print('sounds', len(SOUNDS))


if __name__ == '__main__':
    main()
