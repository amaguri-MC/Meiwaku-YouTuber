#!/usr/bin/env python3
"""extra 担当の効果音を合成して ogg にする（numpy + ffmpeg）。
出力: src/extra/main/resources/assets/meiwaku/sounds/extra/*.ogg、agent/sounds/extra.json（sounds.json の断片）。
"""
import json, os, subprocess, tempfile, wave
import numpy as np

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'src', 'extra', 'main', 'resources', 'assets', 'meiwaku', 'sounds', 'extra')
FRAG = os.path.join(ROOT, 'agent', 'sounds', 'extra.json')
SR = 44100
rng = np.random.default_rng(20261205)


def t_axis(sec):
    return np.arange(int(SR * sec)) / SR


def env_exp(n, decay, attack=0.003):
    t = np.arange(n) / SR
    e = np.exp(-t * decay)
    a = np.minimum(1.0, t / max(attack, 1e-4))
    return e * a


def bell(freq, sec, decay=5.0, vol=1.0):
    t = t_axis(sec)
    # 鐘のような部分音（少し非整数倍）
    s = (np.sin(2 * np.pi * freq * t) * 1.0
         + np.sin(2 * np.pi * freq * 2.01 * t) * 0.35 * np.exp(-t * decay * 0.8)
         + np.sin(2 * np.pi * freq * 3.02 * t) * 0.15 * np.exp(-t * decay * 1.4)
         + np.sin(2 * np.pi * freq * 0.5 * t) * 0.12)
    return s * env_exp(len(t), decay) * vol


def mix(parts, total):
    out = np.zeros(int(SR * total))
    for start, sig in parts:
        i = int(SR * start)
        n = min(len(sig), len(out) - i)
        if n > 0:
            out[i:i + n] += sig[:n]
    return out


def lowpass(x, k):
    # 単純な移動平均（k サンプル）
    if k <= 1:
        return x
    c = np.cumsum(np.insert(x, 0, 0.0))
    y = (c[k:] - c[:-k]) / k
    return np.concatenate([np.full(k - 1, y[0]), y])


def norm(x, peak=0.85):
    m = np.max(np.abs(x)) or 1.0
    return x / m * peak


def fade_out(x, sec=0.01):
    n = int(SR * sec)
    x = x.copy()
    x[-n:] *= np.linspace(1, 0, n)
    return x


# ---------------------------------------------------------------- 各音
def pa_chime():
    # ピン(C6) ポン(G5) パン(A5) ポーン(E5, 長め)
    notes = [(0.00, 1046.5, 0.8, 7.0), (0.40, 784.0, 0.8, 7.0), (0.80, 880.0, 0.8, 7.0), (1.20, 659.3, 1.5, 3.2)]
    return mix([(s, bell(f, d, dec, 0.9)) for s, f, d, dec in notes], 2.7)


def mic_on():
    t = t_axis(0.16)
    s = np.sin(2 * np.pi * 1300 * t) * env_exp(len(t), 28)
    click = rng.normal(0, 1, len(t)) * np.exp(-t * 400) * 0.5
    return s + click


def pon():
    return bell(1174.7, 1.1, 4.2) * 0.9 + bell(1568.0, 1.1, 5.0) * 0.25


def door():
    t = t_axis(0.95)
    noise = rng.normal(0, 1, len(t))
    # 開く: 0〜0.55 のあいだスライドする擦れ音（バンドパス風に移動平均を2段）
    slide = lowpass(noise, 6) - lowpass(noise, 40)
    sweep = np.concatenate([np.hanning(int(SR * 0.55)), np.zeros(len(t) - int(SR * 0.55))])
    slide = slide * sweep * 1.8
    # 最後に「コトン」
    thump_t = t_axis(0.3)
    thump = np.sin(2 * np.pi * (95 - 40 * thump_t / 0.3) * thump_t) * env_exp(len(thump_t), 18) * 1.2
    tick = bell(1900, 0.3, 28, 0.25)
    return mix([(0, slide), (0.55, thump), (0.57, tick)], 0.95)


def alarm():
    # ジリリリ…: 2 つのベルを高速に叩く（28Hz で振幅変調）
    t = t_axis(1.0)
    car = np.sin(2 * np.pi * 2350 * t) + 0.5 * np.sin(2 * np.pi * 2350 * 2.4 * t) + 0.35 * np.sin(2 * np.pi * 1760 * t)
    hammer = (np.sign(np.sin(2 * np.pi * 26 * t)) * 0.5 + 0.5)
    hammer = lowpass(hammer, 80)
    e = np.minimum(1, t / 0.01) * np.minimum(1, (1.0 - t) / 0.05)
    clatter = rng.normal(0, 1, len(t)) * hammer * 0.12
    return (car * hammer * 0.7 + clatter) * e


def crash():
    t = t_axis(0.75)
    noise = rng.normal(0, 1, len(t)) * np.exp(-t * 9)
    hi = noise - lowpass(noise, 8)
    metal = np.zeros(len(t))
    for f in (610, 1130, 1790, 2570, 3340, 4210):
        f2 = f * (1 + rng.uniform(-0.03, 0.03))
        metal += np.sin(2 * np.pi * f2 * t + rng.uniform(0, 6.28)) * np.exp(-t * rng.uniform(6, 14)) * 0.25
    thump = np.sin(2 * np.pi * 70 * t) * np.exp(-t * 20)
    # 2 回目の小さなガシャ
    sig = hi * 1.2 + metal + thump * 0.9
    sig2 = np.roll(sig, int(SR * 0.09)) * 0.45
    sig2[:int(SR * 0.09)] = 0
    return sig + sig2


def puff():
    t = t_axis(0.7)
    noise = rng.normal(0, 1, len(t))
    body = lowpass(noise, 30) * np.exp(-t * 5.5) * np.minimum(1, t / 0.004)
    thump = np.sin(2 * np.pi * (75 - 30 * t) * t) * np.exp(-t * 14) * 0.9
    hiss = (noise - lowpass(noise, 6)) * np.exp(-t * 12) * 0.25
    return body * 2.6 + thump + hiss


def nuru():
    t = t_axis(0.5)
    f = 420 - 280 * (t / 0.5) ** 0.6 + 40 * np.sin(2 * np.pi * 14 * t)
    ph = 2 * np.pi * np.cumsum(f) / SR
    tone = np.sin(ph) * np.minimum(1, t / 0.02) * np.exp(-t * 4.5)
    wet = lowpass(rng.normal(0, 1, len(t)), 14) * np.exp(-t * 6) * 0.9
    pop = np.sin(2 * np.pi * 900 * t) * np.exp(-(t - 0.3) ** 2 * 3000) * 0.4
    return tone * 0.9 + wet + pop


def shaka():
    # 紙・ビニールのシャカッ: 帯域ノイズを 2 回短く
    t = t_axis(0.4)
    n = rng.normal(0, 1, len(t))
    hi = n - lowpass(n, 5)
    e = np.exp(-t * 22) + 0.7 * np.exp(-np.clip(t - 0.11, 0, None) * 26) * (t > 0.11)
    return hi * e * np.minimum(1, t / 0.002)


SOUNDS = {
    'shaka': (shaka, 'ゴミを拾う'),
    'pa_chime': (pa_chime, 'ピンポンパンポーン♪'),
    'mic_on': (mic_on, 'マイクのスイッチ'),
    'pon': (pon, 'エレベーターのポーン'),
    'door': (door, 'ドアが開閉する'),
    'alarm': (alarm, '目覚ましがジリリリ'),
    'crash': (crash, '椅子がガシャン'),
    'puff': (puff, '煙玉がボフッ'),
    'nuru': (nuru, 'ヌルッ'),
}


def write_ogg(name, sig):
    sig = fade_out(norm(sig))
    pcm = (np.clip(sig, -1, 1) * 32767).astype('<i2')
    os.makedirs(OUT, exist_ok=True)
    with tempfile.TemporaryDirectory() as td:
        wav = os.path.join(td, name + '.wav')
        with wave.open(wav, 'wb') as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
        dst = os.path.join(OUT, name + '.ogg')
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '4', dst], check=True)
    return dst


def main():
    frag = {}
    for name, (fn, sub) in SOUNDS.items():
        dst = write_ogg(name, fn())
        print('wrote', os.path.relpath(dst, ROOT), os.path.getsize(dst), 'bytes')
        frag['extra.' + name] = {'sounds': [{'name': 'meiwaku:extra/' + name, 'pitch': 1.0}], 'subtitle': 'meiwaku.extra.sub.' + name}
    os.makedirs(os.path.dirname(FRAG), exist_ok=True)
    with open(FRAG, 'w', encoding='utf-8') as f:
        json.dump(frag, f, ensure_ascii=False, indent=2)
        f.write('\n')
    print('wrote', os.path.relpath(FRAG, ROOT))
    return {name: sub for name, (fn, sub) in SOUNDS.items()}


if __name__ == '__main__':
    main()
