"""Der Fluchschütze's fight sounds, synthesized (no game audio is shipped).

    python tools/gen_fell_sounds.py

Writes sounds/fell/*.ogg and their sounds.json entries (fell.*):
  shot    the Lee-Enfield's crack and its echo off the ruins         bolt    the bolt worked: lift, back, forward, down
  spread  Front Line Fire's wide blast                               aim     the aim locking on: a thin rising tone
  stagger him reeling (a heavy thud and a ring)                       summon  a trench whistle: the soldiers climb out
  mark    Designate Target: a low bell with a hiss of fire           scream  the pendant opened: a ragged wail in the flame
"""
import collections
import json
import os

import numpy as np
import soundfile as sf

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
SR = 44100


def t_(dur):
    return np.arange(int(dur * SR)) / SR


def lowpass(x, a):
    y = np.zeros_like(x)
    acc = 0.0
    for i in range(len(x)):
        acc += a * (x[i] - acc)
        y[i] = acc
    return y


def highpass(x, a):
    return x - lowpass(x, a)


def verb(x, taps):
    out = np.copy(x)
    for d, g in taps:
        n = int(d * SR)
        if n < len(x):
            out[n:] += x[:-n] * g
    return out


def norm(x, peak=0.9):
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def pad(x, dur):
    n = int(dur * SR)
    return np.concatenate([x, np.zeros(max(0, n - len(x)))])[:max(n, len(x))]


def shot(seed):
    r = np.random.default_rng(seed)
    t = t_(1.6)
    n = len(t)
    noise = r.normal(0, 1, n)
    crack = highpass(noise, 0.25) * np.exp(-t * 90)                         # the supersonic crack
    body = lowpass(noise, 0.12) * np.exp(-t * 22) * 2.2                     # the muzzle blast
    thump = np.sin(2 * np.pi * (90 - 40 * t) * t) * np.exp(-t * 18) * 0.9
    x = crack * 1.4 + body + thump
    x = verb(x, ((0.11, 0.42), (0.23, 0.3), (0.41, 0.2), (0.66, 0.12), (0.95, 0.07)))  # off the ruined towers
    return norm(x)


def bolt(seed):
    r = np.random.default_rng(seed)
    x = np.zeros(int(0.75 * SR))

    def click(at, pitch, k=1.0, slide=0.0):
        s = int(at * SR)
        tl = t_(0.06 + slide)
        c = (np.sin(2 * np.pi * pitch * tl) * 0.5 + highpass(r.normal(0, 1, len(tl)), 0.4)) * np.exp(-tl * (70 if slide == 0 else 18)) * k
        x[s:s + len(c)] += c[:len(x) - s]

    click(0.02, 2600, 0.8)           # the handle lifts
    click(0.10, 1800, 0.6, 0.12)     # the bolt drawn back (a slide)
    click(0.30, 2100, 0.7, 0.10)     # pushed forward, chambering
    click(0.45, 3000, 1.0)           # locked down
    return norm(x, 0.8)


def spread(seed):
    r = np.random.default_rng(seed)
    t = t_(1.8)
    n = len(t)
    noise = r.normal(0, 1, n)
    blast = lowpass(noise, 0.2) * np.exp(-t * 14) * 2.5 + highpass(noise, 0.3) * np.exp(-t * 60)
    boom = np.sin(2 * np.pi * (65 - 25 * t) * t) * np.exp(-t * 9) * 1.4
    x = verb(blast + boom, ((0.09, 0.45), (0.2, 0.32), (0.38, 0.22), (0.62, 0.14), (0.9, 0.08)))
    return norm(x)


def aim(seed):
    t = t_(0.9)
    f = 700 + 900 * t / 0.9
    tone = np.sin(2 * np.pi * np.cumsum(f) / SR) * 0.6 + np.sin(4 * np.pi * np.cumsum(f) / SR) * 0.15
    env = np.minimum(1, t * 30) * np.exp(-np.maximum(0, t - 0.75) * 30)
    trem = 0.75 + 0.25 * np.sin(2 * np.pi * 18 * t)
    return norm(tone * env * trem, 0.55)


def stagger(seed):
    r = np.random.default_rng(seed)
    t = t_(1.4)
    thud = np.sin(2 * np.pi * (70 - 30 * t) * t) * np.exp(-t * 10) * 1.5 + lowpass(r.normal(0, 1, len(t)), 0.05) * np.exp(-t * 12) * 3
    ring = sum(np.sin(2 * np.pi * f * t) * a for f, a in ((540, 0.3), (1370, 0.18), (2210, 0.1))) * np.exp(-t * 3.5)
    return norm(thud + ring * (t > 0.03))


def summon(seed):
    r = np.random.default_rng(seed)
    t = t_(2.4)
    f = np.where(t < 0.25, 2200 + 900 * t / 0.25, 3100 - 300 * np.clip((t - 0.25) / 2, 0, 1))
    trill = 1 + 0.04 * np.sin(2 * np.pi * 26 * t)  # the pea in the whistle
    ph = np.cumsum(f * trill) / SR
    tone = np.sin(2 * np.pi * ph) + 0.25 * np.sin(4 * np.pi * ph)
    breath = highpass(r.normal(0, 1, len(t)), 0.5) * 0.15
    env = np.minimum(1, t * 25) * np.where(t > 1.9, np.exp(-(t - 1.9) * 9), 1)
    x = verb((tone + breath) * env, ((0.15, 0.4), (0.33, 0.25), (0.6, 0.12)))
    return norm(x, 0.75)


def mark(seed):
    r = np.random.default_rng(seed)
    t = t_(2.0)
    bell = sum(np.sin(2 * np.pi * f * t) * a for f, a in ((196, 0.6), (392 * 1.01, 0.3), (587, 0.18), (933, 0.1))) * np.exp(-t * 1.8)
    hiss = lowpass(r.normal(0, 1, len(t)), 0.3) * np.exp(-t * 3) * 0.4
    return norm(bell * np.minimum(1, t * 200) + hiss, 0.8)


def scream(seed):
    r = np.random.default_rng(seed)
    t = t_(2.8)
    f = 520 - 260 * (t / 2.8) ** 0.7 + 25 * np.sin(2 * np.pi * 6 * t)
    ph = np.cumsum(f) / SR
    voice = np.tanh(3 * (np.sin(2 * np.pi * ph) + 0.5 * np.sin(4 * np.pi * ph) + 0.3 * np.sin(6 * np.pi * ph)))
    rasp = lowpass(r.normal(0, 1, len(t)), 0.25) * 0.6
    roar = lowpass(r.normal(0, 1, len(t)), 0.03) * 3 * (0.6 + 0.4 * np.sin(2 * np.pi * 1.3 * t))
    env = np.minimum(1, t * 8) * np.where(t > 2.2, np.exp(-(t - 2.2) * 5), 1)
    x = verb((voice * (0.7 + rasp) + roar) * env, ((0.12, 0.35), (0.27, 0.25), (0.5, 0.12)))
    return norm(x, 0.85)


SOUNDS = {"shot": (shot, 3), "bolt": (bolt, 2), "spread": (spread, 2), "aim": (aim, 1), "stagger": (stagger, 1),
          "summon": (summon, 1), "mark": (mark, 1), "scream": (scream, 1)}
RANGE = {"shot": 96, "spread": 80, "summon": 64, "scream": 64}


def main():
    out = os.path.join(A, "sounds", "fell")
    os.makedirs(out, exist_ok=True)
    sp = os.path.join(A, "sounds.json")
    sounds = json.load(open(sp, encoding="utf8"), object_pairs_hook=collections.OrderedDict)
    for name, (fn, k) in SOUNDS.items():
        for i in range(k):
            sf.write(os.path.join(out, f"{name}{i + 1}.ogg"), fn(300 + i).astype(np.float32), SR, format="OGG", subtype="VORBIS")
        entry = {"subtitle": f"subtitles.{NS}.fell.{name}", "sounds": []}
        for i in range(k):
            snd = {"name": f"{NS}:fell/{name}{i + 1}"}
            if name in RANGE:
                snd["attenuation_distance"] = RANGE[name]
            entry["sounds"].append(snd)
        sounds[f"fell.{name}"] = entry
    with open(sp, "w", encoding="utf8") as f:
        json.dump(sounds, f, indent=2)
        f.write("\n")
    print("ok", list(SOUNDS))


if __name__ == "__main__":
    main()
