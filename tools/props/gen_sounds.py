"""効果音の合成（numpy）→ wav → ogg(libvorbis)。agent/sounds/props.json も出力。"""
import json, os, subprocess, wave, tempfile
import numpy as np
from lib import ROOT, RES, mk

SR = 44100
rng = np.random.default_rng(20260605)
OUT = os.path.join(RES, 'assets', 'meiwaku', 'sounds', 'props')


def t_(d):
    return np.arange(int(SR * d)) / SR


def lowpass(x, k):
    """単純な移動平均（k サンプル）"""
    if k <= 1:
        return x
    c = np.cumsum(np.insert(x, 0, 0.0))
    y = (c[k:] - c[:-k]) / k
    return np.concatenate([np.full(k - 1, y[0]), y])


def env(n, a=0.01, r=0.1, curve=1.0):
    e = np.ones(n)
    na, nr = int(SR * a), int(SR * r)
    if na > 0:
        e[:na] = np.linspace(0, 1, na) ** curve
    if nr > 0:
        e[-nr:] *= np.linspace(1, 0, nr) ** curve
    return e


def noise(n):
    return rng.uniform(-1, 1, n)


def saw(freq):
    ph = np.cumsum(freq) / SR
    return 2 * (ph - np.floor(ph + 0.5))


def sine(freq):
    return np.sin(2 * np.pi * np.cumsum(freq) / SR)


def fart(dur, f0, f1, wob, rough, seed):
    r = np.random.default_rng(seed)
    t = t_(dur)
    n = len(t)
    f = np.linspace(f0, f1, n) * (1 + 0.18 * np.sin(2 * np.pi * wob * t) + 0.06 * r.uniform(-1, 1, n).cumsum() / np.sqrt(np.arange(1, n + 1)))
    # 破裂音っぽいパルス列 + 低域ノイズ
    pulse = np.sign(np.sin(2 * np.pi * np.cumsum(f) / SR)) * (0.6 + 0.4 * r.uniform(0, 1, n))
    body = lowpass(pulse, 6) * 0.8 + lowpass(r.uniform(-1, 1, n), 10) * rough
    flutter = 0.55 + 0.45 * np.sin(2 * np.pi * (wob * 3.1) * t + 1)
    return lowpass(body, 3) * flutter * env(n, 0.02, 0.12)


def whistle(dur, f0, f1, vib=0.0):
    t = t_(dur)
    f = np.linspace(f0, f1, len(t)) * (1 + vib * np.sin(2 * np.pi * 7 * t))
    return sine(f) * env(len(t), 0.02, 0.08)


def jet():
    n = int(SR * 1.2)
    x = noise(n)
    hi = x - lowpass(x, 6)        # ハイパス寄り
    return (hi * 0.8 + lowpass(x, 3) * 0.3) * env(n, 0.05, 0.3) * (0.8 + 0.2 * np.sin(2 * np.pi * 31 * t_(1.2)))


def geyser():
    n = int(SR * 1.8)
    t = t_(1.8)
    x = noise(n)
    wh = (x - lowpass(x, 8)) * np.exp(-t * 1.3)
    rumble = lowpass(noise(n), 60) * 3 * np.exp(-t * 1.6)
    fizz = (x - lowpass(x, 4)) * 0.25 * (np.sin(2 * np.pi * 47 * t) > 0)
    return (wh + rumble + fizz) * env(n, 0.03, 0.3)


def fizz():
    n = int(SR * 1.1)
    x = noise(n)
    pops = (rng.uniform(0, 1, n) > 0.985).astype(float)
    return ((x - lowpass(x, 5)) * 0.35 * (0.6 + 0.4 * np.sin(2 * np.pi * 23 * t_(1.1))) + lowpass(pops * noise(n), 3) * 0.8) * env(n, 0.05, 0.3)


def crash():
    n = int(SR * 1.4)
    t = t_(1.4)
    x = noise(n)
    burst = (x - lowpass(x, 3)) * np.exp(-t * 9)
    clang = np.zeros(n)
    for f, d in ((523, 5), (831, 6), (1245, 7), (1874, 9), (2711, 11), (3420, 13)):
        clang += np.sin(2 * np.pi * f * t * (1 + 0.003 * rng.uniform())) * np.exp(-t * d) * 0.35
    thud = np.sin(2 * np.pi * 70 * t) * np.exp(-t * 14) * 1.2
    # ガシャーン（遅れて追加の金属音）
    late = np.roll(clang, int(SR * 0.09)) * 0.6
    late[: int(SR * 0.09)] = 0
    return (burst * 0.9 + clang + late + thud) * env(n, 0.002, 0.2)


def airhorn():
    dur = 1.3
    t = t_(dur)
    n = len(t)
    v = 1 + 0.004 * np.sin(2 * np.pi * 5 * t)
    x = (saw(np.full(n, 392.0) * v) + saw(np.full(n, 494.0) * v * 1.002) + saw(np.full(n, 587.0) * v * 0.998)) / 3
    x = x * 0.9 + lowpass(noise(n), 2) * 0.12
    return x * env(n, 0.012, 0.18)


def popper():
    n = int(SR * 1.2)
    t = t_(1.2)
    pop = noise(n) * np.exp(-t * 90) * 1.4
    thump = np.sin(2 * np.pi * 120 * t * np.exp(-t * 20)) * np.exp(-t * 25)
    crack = np.zeros(n)
    idx = rng.integers(int(SR * 0.03), int(SR * 0.7), 40)
    crack[idx] = rng.uniform(-1, 1, 40)
    crack = lowpass(crack, 2) * 1.5 * np.exp(-t * 3)
    wh = np.zeros(n)
    wl = int(SR * 0.35)
    wh[:wl] = whistle(0.35, 1800, 3200)[:wl] * 0.15
    return pop + thump * 0.8 + crack * 0.6 + wh


def splat():
    n = int(SR * 0.45)
    t = t_(0.45)
    x = lowpass(noise(n), 5)
    sq = np.sin(2 * np.pi * np.cumsum(np.linspace(520, 110, n)) / SR) * 0.4
    return (x * 1.2 + sq) * np.exp(-t * 7) * env(n, 0.002, 0.08) + lowpass(noise(n), 30) * np.exp(-t * 15) * 0.6


def slip():
    n = int(SR * 0.7)
    t = t_(0.7)
    sl = whistle(0.5, 1500, 380, vib=0.02)
    th = np.zeros(n)
    st = int(SR * 0.45)
    d = np.sin(2 * np.pi * 85 * t[: n - st]) * np.exp(-t[: n - st] * 16) * 1.4
    th[st:] = d
    th[st: st + 400] += noise(400) * 0.5
    out = np.zeros(n)
    out[: len(sl)] += sl * 0.6
    return out + th


def cart_roll():
    n = int(SR * 0.7)
    t = t_(0.7)
    base = lowpass(noise(n), 40) * 1.6
    rattle = lowpass(noise(n), 6) * (np.sin(2 * np.pi * 26 * t) > 0.6) * 0.7
    click = np.zeros(n)
    for k in range(0, 8):
        i = int(SR * (0.05 + 0.085 * k))
        click[i: i + 300] += noise(300) * np.exp(-np.arange(300) / 60) * 0.7
    return (base + rattle + click) * env(n, 0.04, 0.12)


def register():
    n = int(SR * 1.3)
    t = t_(1.3)
    b = (np.sin(2 * np.pi * 2093 * t) * np.exp(-t * 4) + np.sin(2 * np.pi * 3136 * t) * np.exp(-t * 5) * 0.7 +
         np.sin(2 * np.pi * 4186 * t) * np.exp(-t * 7) * 0.4)
    ck = np.zeros(n)
    ck[:600] = noise(600) * np.exp(-np.arange(600) / 90)
    drawer = np.zeros(n)
    s = int(SR * 0.0)
    return (b * 0.8 + ck * 0.8) * env(n, 0.001, 0.2)


def megaphone():
    n = int(SR * 0.6)
    t = t_(0.6)
    sq = np.sign(np.sin(2 * np.pi * np.cumsum(np.where(t < 0.25, 880.0, np.where(t < 0.3, 0.0, 1175.0))) / SR))
    sq = np.where((t > 0.27) & (t < 0.3), 0, sq)
    return (lowpass(sq, 2) * 0.55 + (noise(n) - lowpass(noise(n), 4)) * 0.05) * env(n, 0.005, 0.1)


def paper():
    n = int(SR * 0.5)
    t = t_(0.5)
    x = noise(n)
    return (x - lowpass(x, 4)) * (0.5 + 0.5 * np.sin(2 * np.pi * 14 * t) ** 2) * env(n, 0.02, 0.2) * 0.8


SOUNDS = {
    'fart1': lambda: fart(0.45, 130, 85, 6, 0.5, 1),
    'fart2': lambda: fart(0.7, 160, 70, 11, 0.4, 2),
    'fart3': lambda: fart(0.35, 220, 120, 4, 0.6, 3),
    'fart4': lambda: fart(0.95, 110, 55, 15, 0.35, 4),
    'jet': jet, 'geyser': geyser, 'fizz': fizz, 'crash': crash, 'airhorn': airhorn, 'popper': popper,
    'splat': splat, 'slip': slip, 'cart_roll': cart_roll, 'register': register, 'megaphone': megaphone, 'paper': paper,
}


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
            subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '4',
                            os.path.join(OUT, name + '.ogg')], check=True)
    fart_names = ['fart1', 'fart2', 'fart3', 'fart4']
    events['props.whoopee'] = {'sounds': [{'name': f'meiwaku:props/{n}', 'pitch': 1.0} for n in fart_names], 'subtitle': 'meiwaku.props.sub.whoopee'}
    for n in SOUNDS:
        if n.startswith('fart'):
            continue
        events[f'props.{n}'] = {'sounds': [f'meiwaku:props/{n}'], 'subtitle': f'meiwaku.props.sub.{n}'}
    with open(mk(os.path.join(ROOT, 'agent', 'sounds', 'props.json')), 'w', encoding='utf-8') as f:
        json.dump(events, f, ensure_ascii=False, indent='\t')
    print('sounds', len(SOUNDS), sorted(events))


if __name__ == '__main__':
    main()
