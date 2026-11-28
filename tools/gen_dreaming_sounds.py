"""The Dreaming Current's sounds, synthesized (no game audio is shipped; LobCorp's clips were only measured for length,
loudness shape and brightness).

    python tools/gen_dreaming_sounds.py

Writes sounds/dreaming/*.ogg and their sounds.json entries and subtitles:
  dreaming.idle       low bubbling, a gurgle (contained, now and then)    dreaming.breach   a wet roar under a detuned music box
  dreaming.cast       a rising wet swirl and a music-box run              dreaming.dash_start an inhale and a thump
  dreaming.dash       rushing water past you                              dreaming.attack   a wet chomp and a splash
  dreaming.delay      a slow music-box lullaby, soft sobbing              dreaming.dead     a bubble deflating, the tune fading
  dreaming.hurt       a wet squeak                                        dreaming.pop      a bubble popping
  dreaming.pool       the sea's shimmer and fizz                          dreaming.candy    a wrapper crinkling
  dreaming.squeak     a toy's squeak (the display)                        ecstasy.shot      a wet bloop out of the gauntlet
  ecstasy.reload      breathing in (a slurp, bubbles)                     ecstasy.grape     Grape Day: a happy chime
  ecstasy.mark        Candy landing: a sparkle                            ecstasy.bless     the resonance's blessing: a bright bell
  ecstasy.dash        the resonance's dash: a whoosh and a bloop          ecstasy.ocean     Seeing the Ocean: a dreamy swell
  ecstasy.wake        waking from it: falling notes
"""
import json
import os

import numpy as np
import soundfile as sf

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
SR = 44100


def t_(d):
    return np.arange(int(d * SR)) / SR


def band(x, lo, hi):
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    X[(f < lo) | (f > hi)] = 0
    return np.fft.irfft(X, len(x))


def noise(d, r, colour=0.0):
    """White (0), pink (1) or brown (2) noise."""
    n = r.standard_normal(int(d * SR))
    if colour:
        X = np.fft.rfft(n)
        f = np.fft.rfftfreq(len(n), 1 / SR)
        X[1:] /= f[1:] ** (colour / 2)
        X[0] = 0
        n = np.fft.irfft(X, len(n))
    return n / (np.max(np.abs(n)) + 1e-9)


def sweep_band(x, f0, f1, width=0.5, chunks=40):
    """A band-pass whose centre glides from f0 to f1 (block by block, overlapped)."""
    out = np.zeros_like(x)
    n = len(x)
    hop = n // chunks
    win = np.hanning(hop * 2)
    for i in range(chunks):
        a = max(0, i * hop - hop // 2)
        seg = x[a:a + hop * 2]
        if len(seg) < 8:
            continue
        c = f0 * (f1 / f0) ** (i / max(1, chunks - 1))
        y = band(seg, c * (1 - width), c * (1 + width))
        out[a:a + len(seg)] += y * win[:len(seg)]
    return out


def bell(freq, d, k=1.0, decay=3.0):
    """A music-box tine: a few inharmonic partials, quick attack, ringing decay."""
    t = t_(d)
    env = np.minimum(1, t * 400) * np.exp(-decay * t)
    y = (np.sin(2 * np.pi * freq * t) + 0.45 * np.sin(2 * np.pi * freq * 2.76 * t) * np.exp(-2 * decay * t)
         + 0.25 * np.sin(2 * np.pi * freq * 5.4 * t) * np.exp(-4 * decay * t))
    return y * env * k


def bloop(f0, f1, d, k=1.0):
    """A bubble: a sine whose pitch climbs as it rises, dying fast."""
    t = t_(d)
    f = f0 + (f1 - f0) * np.minimum(1, t / d)
    ph = 2 * np.pi * np.cumsum(f) / SR
    return np.sin(ph) * np.minimum(1, t * 600) * np.exp(-7 / d * t) * k


def at(buf, x, sec):
    i = int(sec * SR)
    if i >= len(buf):
        return
    n = min(len(x), len(buf) - i)
    buf[i:i + n] += x[:n]


def verb(x, taps=((0.031, 0.35), (0.067, 0.25), (0.113, 0.18), (0.181, 0.12), (0.29, 0.07))):
    out = np.copy(x)
    for d, g in taps:
        n = int(d * SR)
        out[n:] += x[:-n] * g
    return out


def norm(x, peak=0.85):
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def fade(x, out=0.15):
    n = int(out * SR)
    x = np.copy(x)
    x[-n:] *= np.linspace(1, 0, n)
    return x


def note(name):
    names = {'C': -9, 'D': -7, 'E': -5, 'F': -4, 'G': -2, 'A': 0, 'B': 2}
    return 440 * 2 ** ((names[name[0]] + 12 * (int(name[-1]) - 4)) / 12)


# ---------------------------------------------------------------------------------------------------- him

def idle(seed):
    r = np.random.default_rng(seed)
    d = 3.0
    y = band(noise(d, r, 2), 40, 320) * 0.5 * (0.6 + 0.4 * np.sin(2 * np.pi * 0.7 * t_(d) + r.uniform(0, 6)))
    for _ in range(r.integers(6, 10)):
        f = r.uniform(180, 520)
        at(y, bloop(f, f * r.uniform(1.6, 2.4), r.uniform(0.05, 0.12), r.uniform(0.4, 0.9)), r.uniform(0, d - 0.2))
    return fade(norm(verb(y), 0.6), 0.5)


def breach(seed):
    r = np.random.default_rng(seed)
    d = 3.4
    t = t_(d)
    roar = band(noise(d, r, 1), 60, 900) * np.minimum(1, t * 3) * np.exp(-0.7 * t)
    rumble = np.sin(2 * np.pi * (48 + 8 * np.sin(2 * np.pi * 0.5 * t)) * t) * np.exp(-0.5 * t) * 0.8
    y = roar * 1.2 + rumble
    for i, n in enumerate(['A5', 'E5', 'G#5'.replace('#', ''), 'C6', 'B5', 'A5']):
        f = note(n) * (1 + 0.012 * np.sin(i))                            # a little out of tune
        at(y, bell(f, 1.6, 0.45, 2.2) + bell(f * 1.013, 1.6, 0.25, 2.2), 0.25 + i * 0.42)
    for _ in range(12):
        at(y, bloop(r.uniform(150, 400), r.uniform(500, 900), 0.1, 0.4), r.uniform(0.1, 2.8))
    return fade(norm(verb(y)), 0.6)


def cast(seed):
    r = np.random.default_rng(seed)
    d = 3.2
    t = t_(d)
    swirl = sweep_band(noise(d, r, 1), 260, 2600, 0.35) * np.minimum(1, t / 2.6) ** 1.5 * 1.6
    y = swirl
    run = ['C6', 'E6', 'G6', 'A6', 'C7', 'A6', 'G6', 'E6', 'G6', 'C7']
    for i, n in enumerate(run):
        at(y, bell(note(n), 1.0, 0.5 + 0.03 * i, 3.5), 0.15 + i * 0.29)
    for _ in range(18):
        at(y, bloop(r.uniform(300, 700), r.uniform(900, 1600), 0.06, 0.25), r.uniform(0.2, d - 0.2))
    return fade(norm(verb(y)), 0.3)


def dash_start(seed):
    r = np.random.default_rng(seed)
    d = 1.5
    t = t_(d)
    inhale = band(noise(d, r, 1), 700, 3200) * np.where(t < 0.6, (t / 0.6) ** 2, np.exp(-25 * (t - 0.6)))
    thump = np.sin(2 * np.pi * 160 * t) * np.where(t > 0.58, np.exp(-9 * (t - 0.58)), 0) * 1.2
    y = inhale + thump
    at(y, bloop(200, 700, 0.15, 0.7), 0.6)
    return fade(norm(verb(y)), 0.2)


def dash(seed):
    r = np.random.default_rng(seed)
    d = 2.0
    t = t_(d)
    flutter = 0.65 + 0.35 * np.sin(2 * np.pi * (9 + 3 * np.sin(2 * np.pi * 0.8 * t)) * t)
    water = band(noise(d, r, 1), 380, 1300) * flutter
    hiss = band(noise(d, r, 0), 2500, 7000) * 0.25
    env = np.minimum(1, t * 8) * np.exp(-0.9 * t)
    y = (water + hiss) * env
    for _ in range(14):
        at(y, bloop(r.uniform(250, 600), r.uniform(700, 1400), 0.07, 0.35), r.uniform(0, 1.6))
    return fade(norm(verb(y)), 0.4)


def attack(seed):
    r = np.random.default_rng(seed)
    d = 1.3
    t = t_(d)
    thud = (np.sin(2 * np.pi * 99 * t) + 0.6 * np.sin(2 * np.pi * 139 * t)) * np.exp(-9 * t)
    splash = band(noise(d, r, 0), 2800, 12000) * np.exp(-6 * t) * 0.9
    click = band(noise(0.02, r, 0), 1500, 6000)
    y = thud + splash
    at(y, click * 1.4, 0.0)
    at(y, click * 1.0, 0.05)                                              # teeth closing twice
    return fade(norm(verb(y)), 0.4)


def delay(seed):
    r = np.random.default_rng(seed)
    d = 5.2
    t = t_(d)
    hum = np.sin(2 * np.pi * 123 * t) * 0.12 * (0.5 + 0.5 * np.sin(2 * np.pi * 0.3 * t))
    y = hum
    tune = [('A5', 0), ('G5', 0.6), ('E5', 1.2), ('C5', 1.8), ('D5', 2.4), ('E5', 3.0), ('A4', 3.7)]
    for n, s in tune:
        f = note(n)
        vib = 1 + 0.004 * np.sin(2 * np.pi * 5 * t_(1.6))
        tone = bell(f, 1.6, 0.6, 2.0) * vib
        at(y, tone, 0.2 + s)
    # soft sobs: breathy vowel pulses
    for s in (0.9, 2.1, 3.3, 4.2):
        sob_t = t_(0.45)
        breath = band(noise(0.45, r, 1), 380, 650) + 0.5 * band(noise(0.45, r, 1), 1300, 1700)
        env = np.sin(np.pi * sob_t / 0.45) ** 2 * (0.6 + 0.4 * np.sin(2 * np.pi * 14 * sob_t))
        at(y, breath * env * 0.35, s)
    return fade(norm(verb(y, ((0.05, 0.4), (0.12, 0.3), (0.21, 0.2), (0.35, 0.12))), 0.7), 0.8)


def dead(seed):
    r = np.random.default_rng(seed)
    d = 4.0
    t = t_(d)
    f = 200 * np.exp(-0.9 * t) + 50
    wob = 1 + 0.06 * np.sin(2 * np.pi * 6 * t)
    deflate = np.sin(2 * np.pi * np.cumsum(f * wob) / SR) * np.exp(-0.8 * t)
    fizz = band(noise(d, r, 0), 1500, 6000) * np.exp(-1.2 * t) * 0.3
    y = deflate + fizz
    for i, n in enumerate(['E5', 'C5', 'A4']):
        at(y, bell(note(n), 1.8, 0.35 * (0.8 ** i), 1.6), 1.2 + i * 0.8)
    return fade(norm(verb(y)), 0.8)


def hurt(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    t = t_(d)
    f = 950 - 380 * t / d + 40 * np.sin(2 * np.pi * 22 * t)
    squeak = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-6 * t)
    splash = band(noise(d, r, 0), 2000, 8000) * np.exp(-14 * t) * 0.5
    return fade(norm(verb(squeak + splash)), 0.1)


def pop(seed):
    r = np.random.default_rng(seed)
    d = 0.3
    t = t_(d)
    f0 = r.uniform(1800, 3200)
    y = bloop(f0 * 0.6, f0, 0.05, 1.0)
    y = np.concatenate([y, np.zeros(int(d * SR) - len(y))])
    y += band(noise(d, r, 0), 2000, 9000) * np.exp(-60 * t) * 0.6
    return fade(norm(y, 0.8), 0.05)


def pool(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    t = t_(d)
    y = band(noise(d, r, 0), 4000, 11000) * np.exp(-2.5 * t) * 0.35
    for _ in range(9):
        at(y, bell(r.uniform(1800, 4200), 0.6, r.uniform(0.2, 0.45), 6), r.uniform(0, 0.7))
    return fade(norm(verb(y), 0.7), 0.2)


def candy(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = np.zeros(int(d * SR))
    for _ in range(40):
        c = band(noise(0.012, r, 0), 3000, 12000) * r.uniform(0.3, 1.0)
        at(y, c, r.uniform(0, 0.65) ** 1.3)
    return fade(norm(y, 0.7), 0.1)


def squeak(seed):
    r = np.random.default_rng(seed)
    d = 0.42
    t = t_(d)
    f = 1500 + 700 * np.sin(np.pi * t / d)
    y = (np.sin(2 * np.pi * np.cumsum(f) / SR) + 0.3 * np.sin(4 * np.pi * np.cumsum(f) / SR)) * np.sin(np.pi * t / d)
    y += band(noise(d, r, 0), 3000, 8000) * 0.08
    return fade(norm(y, 0.7), 0.05)


# ---------------------------------------------------------------------------------------------------- Ecstasy

def shot(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    t = t_(d)
    y = np.zeros(int(d * SR))
    f = r.uniform(220, 300)
    at(y, bloop(f, f * 3.6, 0.16, 1.0), 0)
    at(y, pop(seed + 7)[:int(0.2 * SR)] * 0.5, 0.12)
    y += band(noise(d, r, 1), 300, 1200) * np.exp(-18 * t) * 0.5
    return fade(norm(verb(y), 0.8), 0.1)


def reload(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    t = t_(d)
    y = sweep_band(noise(d, r, 1), 2400, 500, 0.4, 20) * np.sin(np.pi * np.minimum(1, t / 0.6)) * 1.2
    for i in range(4):
        at(y, bloop(250 + 80 * i, 700 + 120 * i, 0.08, 0.5), 0.45 + i * 0.09)
    return fade(norm(verb(y), 0.7), 0.1)


def grape(seed):
    d = 1.1
    y = np.zeros(int(d * SR))
    for i, n in enumerate(['C6', 'E6', 'G6', 'C7']):
        at(y, bell(note(n), 0.8, 0.6, 4), i * 0.07)
    return fade(norm(verb(y), 0.7), 0.2)


def mark(seed):
    d = 0.6
    y = np.zeros(int(d * SR))
    at(y, bell(note('E7'), 0.4, 0.6, 8), 0)
    at(y, bell(note('B7') * 0.5 * 2, 0.4, 0.5, 8), 0.06)
    return fade(norm(verb(y), 0.6), 0.1)


def bless(seed):
    d = 1.0
    y = np.zeros(int(d * SR))
    for n in ('A5', 'C6', 'E6', 'A6'):
        at(y, bell(note(n), 0.9, 0.45, 3.2), 0)
    return fade(norm(verb(y), 0.75), 0.2)


def gdash(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    t = t_(d)
    y = sweep_band(noise(d, r, 1), 600, 2600, 0.45, 16) * np.sin(np.pi * t / d) * 1.3
    at(y, bloop(180, 650, 0.14, 0.6), 0.05)
    return fade(norm(verb(y), 0.8), 0.1)


def ocean(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    t = t_(d)
    env = np.sin(np.pi * np.minimum(1, t / d)) ** 0.7
    pad_ = sum(np.sin(2 * np.pi * note(n) * (1 + 0.003 * np.sin(2 * np.pi * 4.5 * t + i)) * t) for i, n in enumerate(['A3', 'C4', 'E4', 'G4', 'B4']))
    y = pad_ * env * 0.25 + band(noise(d, r, 1), 200, 900) * env * 0.25
    for _ in range(14):
        at(y, bloop(r.uniform(200, 500), r.uniform(600, 1200), 0.1, 0.3), r.uniform(0.2, d - 0.3))
    return fade(norm(verb(y, ((0.06, 0.4), (0.14, 0.3), (0.24, 0.2), (0.4, 0.12))), 0.7), 0.4)


def wake(seed):
    d = 1.3
    y = np.zeros(int(d * SR))
    for i, n in enumerate(['E5', 'C5', 'A4', 'E4']):
        at(y, bell(note(n) * (1 - 0.01 * i), 0.8, 0.5, 3), i * 0.16)
    return fade(norm(verb(y), 0.6), 0.3)


SOUNDS = {
    'dreaming': {'idle': (idle, 3), 'breach': (breach, 1), 'cast': (cast, 1), 'dash_start': (dash_start, 1), 'dash': (dash, 2),
                 'attack': (attack, 2), 'delay': (delay, 1), 'dead': (dead, 1), 'hurt': (hurt, 3), 'pop': (pop, 3), 'pool': (pool, 2),
                 'candy': (candy, 2), 'squeak': (squeak, 2)},
    'ecstasy': {'shot': (shot, 3), 'reload': (reload, 1), 'grape': (grape, 1), 'mark': (mark, 1), 'bless': (bless, 1), 'dash': (gdash, 2),
                'ocean': (ocean, 1), 'wake': (wake, 1)},
}
SUBTITLES = {
    'dreaming.idle': 'Something bubbles', 'dreaming.breach': 'The Dreaming Current breaches', 'dreaming.cast': 'The Dreaming Current gathers',
    'dreaming.dash_start': 'The Dreaming Current breathes in', 'dreaming.dash': 'The Dreaming Current rushes', 'dreaming.attack': 'The Dreaming Current bites',
    'dreaming.delay': 'A music box plays; someone cries', 'dreaming.dead': 'The Dreaming Current deflates', 'dreaming.hurt': 'The Dreaming Current hurts',
    'dreaming.pop': 'Bubble pops', 'dreaming.pool': 'The rainbow sea shimmers', 'dreaming.candy': 'Candy unwrapped', 'dreaming.squeak': 'Toy squeaks',
    'ecstasy.shot': 'Ecstasy spits a bubble', 'ecstasy.reload': 'Ecstasy breathes in', 'ecstasy.grape': 'Grape bubble', 'ecstasy.mark': 'Candy sticks',
    'ecstasy.bless': 'A blessing', 'ecstasy.dash': 'Rainbow dash', 'ecstasy.ocean': 'You see the ocean', 'ecstasy.wake': 'You wake up',
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(1000 + 17 * v + sum(map(ord, name)))
                path = os.path.join(A, "sounds", folder, f"{name}{v + 1}.ogg")
                sf.write(path, y.astype(np.float32), SR, format="OGG", subtype="VORBIS")
                entry["sounds"].append({"name": f"{NS}:{folder}/{name}{v + 1}"})
            data[f"{folder}.{name}"] = entry
            print(f"{folder}.{name}: {variants} x {len(y) / SR:.2f}s")
    json.dump(data, open(sp, "w", encoding="utf8"), indent=2)
    lp = os.path.join(A, "lang", "en_us.json")
    L = json.load(open(lp, encoding="utf8"))
    for k, v in SUBTITLES.items():
        L[f"subtitles.{NS}.{k}"] = v
    with open(lp, "w", encoding="utf8") as f:
        json.dump(L, f, indent=2, ensure_ascii=False)
        f.write("\n")


if __name__ == "__main__":
    main()
