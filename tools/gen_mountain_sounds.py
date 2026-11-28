"""The Mountain of Smiling Bodies' sounds and Smile's, synthesized (no game audio is shipped; LobCorp's Danggo_* clips didn't even
export, so only their names guided the set). Its voice is many voices at once: low moaning tones on different vowels, slightly
out of step, with wet breath; its body is wet flesh: gurgles (bubbles), squelches, crunching bone, tearing.

    python tools/gen_mountain_sounds.py

  mountain.breathe   contained: a wet breath drawn by many throats      mountain.murmur   murmured laughter, many voices, under the breath
  mountain.step      its spindly legs scuttling                         mountain.bite     a wet chomp of teeth
  mountain.roar      a roar of many voices, screaming over a growl      mountain.slam     a heavy body crashing down, bone crunching
  mountain.vomit     a retch and a gush of bile                         mountain.grow     flesh tearing open, a choir of moans
  mountain.shrink    a body wrenched off, a wet splat                   mountain.collapse it falls into a heap, moaning out
  mountain.eat       a gut burst: crunch and squelch
  smile.chomp        the hammer's mouth biting                          smile.slam        the hammer slamming the ground
  smile.screech      Horrid Screech: a shriek of many voices            smile.vomit       Putrid Vomit: retch and spray
  smile.moan         the coat, rarely: a painful moan
"""
import json
import os

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, SR
from gen_onesin_sounds import voice
from gen_scorched_sounds import sweep, crackle, env

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
ROOM = ((0.03, 0.3), (0.07, 0.2), (0.12, 0.12), (0.19, 0.07))
HALL = ((0.06, 0.4), (0.13, 0.3), (0.22, 0.22), (0.35, 0.15), (0.52, 0.09))
VOWELS = [((600, 120), (1000, 160), (2500, 220)), ((450, 110), (850, 150), (2400, 220)), ((350, 100), (700, 140), (2300, 200)),
          ((700, 130), (1200, 170), (2600, 230)), ((300, 90), (2200, 200), (3000, 250))]


def bend(f0, f1, d):
    """A pitch line from f0 to f1 (log), for voice glides."""
    t = t_(d)
    return f0 * (f1 / f0) ** (t / d)


def glide_voice(f0, f1, d, r, vowel, vib=5.0, att=0.08, rel=0.2, rough=0.0):
    """A voice gliding in pitch (the onesin voice holds one pitch: this one follows a line), roughened if asked."""
    t = t_(d)
    f = bend(f0, f1, d) * (1 + 0.012 * np.sin(2 * np.pi * vib * t + r.uniform(0, 6)))
    if rough:
        f = f * (1 + rough * band(noise(d, r, 0), 20, 90) * 3)
    ph = 2 * np.pi * np.cumsum(f) / SR
    tone = sum(np.sin(k * ph) / k for k in range(1, 26))
    X = np.fft.rfft(tone)
    fr = np.fft.rfftfreq(len(tone), 1 / SR)
    shape = sum(np.exp(-0.5 * ((fr - c) / w) ** 2) * g for (c, w), g in zip(vowel, (1.0, 0.7, 0.25))) + 0.02
    y = np.fft.irfft(X * shape, len(tone))
    e = np.clip(np.minimum(1, t / att) * np.minimum(1, (d - t) / rel), 0, 1)
    return y / (np.max(np.abs(y)) + 1e-9) * e


def crowd(d, r, n, lo, hi, fall=0.85, rough=0.0, spread=0.25, att=0.1, rel=0.3):
    """Many voices together, each its own pitch, vowel and start (slightly out of step), gliding down a little."""
    y = np.zeros(int(d * SR))
    for _ in range(n):
        s = r.uniform(0, spread)
        dd = d - s
        f0 = r.uniform(lo, hi)
        at(y, glide_voice(f0, f0 * fall * r.uniform(0.9, 1.1), dd, r, VOWELS[r.integers(len(VOWELS))], vib=r.uniform(3, 7), att=att, rel=rel,
                          rough=rough) * r.uniform(0.5, 1.0), s)
    return y


def bubbles(d, r, rate=20, lo=150, hi=700):
    """Gurgling: little rising chirps (bubbles in something wet)."""
    y = np.zeros(int(d * SR))
    t = 0.0
    while True:
        t += r.exponential(1 / rate)
        if t >= d:
            break
        ln = r.uniform(0.02, 0.07)
        tt = t_(ln)
        f0 = r.uniform(lo, hi)
        c = np.sin(2 * np.pi * np.cumsum(f0 * (1 + 1.5 * tt / ln)) / SR) * np.exp(-tt / ln * 3)
        at(y, c * r.uniform(0.2, 1.0), t)
    return y


def squelch(d, r):
    """A wet squelch: a low thick thump with a smear of mid noise."""
    t = t_(d)
    return np.sin(2 * np.pi * 70 * t) * np.exp(-14 * t) * 0.8 + band(noise(d, r, 1), 200, 1800) * np.exp(-9 * t) * 0.9 + bubbles(d, r, 60) * np.exp(-6 * t) * 0.5


def crunch(d, r, rate=70):
    return crackle(d, r, rate=rate, lo=500, hi=3500)


def breath(d, r, inhale=True):
    t = t_(d)
    k = t / d
    shape = np.sin(np.pi * k) ** 1.5
    return sweep(d, 400 if inhale else 1400, 1400 if inhale else 400, r, width=0.7, colour=1) * shape


# ---------------------------------------------------------------- the Mountain
def breathe(seed):
    r = np.random.default_rng(seed)
    d = 3.2
    y = np.zeros(int(d * SR))
    at(y, breath(1.4, r) * 0.6, 0)
    at(y, breath(1.6, r, False) * 0.5, 1.5)
    at(y, crowd(d, r, 6, 70, 130, fall=0.92, att=0.6, rel=0.9) * 0.18, 0)        # many throats, a low hum under the breath
    at(y, bubbles(d, r, 8) * 0.25, 0)
    return fade(norm(verb(y, ROOM), 0.45), 0.4)


def murmur(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = np.zeros(int(d * SR))
    # laughter: short "ha" pulses from several voices, out of step, falling, breathy
    for v in range(5):
        f0 = r.uniform(110, 230)
        t0 = r.uniform(0, 0.5)
        for k in range(r.integers(4, 8)):
            ln = r.uniform(0.09, 0.15)
            ha = glide_voice(f0 * (1 - k * 0.03), f0 * (0.9 - k * 0.03), ln, r, VOWELS[3], att=0.01, rel=0.05)
            ha = ha * 0.6 + band(noise(ln, r, 0), 800, 3500) * env(ln, 0.01, 0.05) * 0.4
            at(y, ha * r.uniform(0.4, 0.9) * (1 - k * 0.08), t0 + k * r.uniform(0.15, 0.2))
    y += bubbles(d, r, 6) * 0.15
    return fade(norm(verb(y, ROOM), 0.5), 0.3)


def step(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    y = np.zeros(int(d * SR))
    for k in range(3):                                                # three legs, one after another: clicking tips, a fleshy pad
        t = t_(0.12)
        tick = band(noise(0.12, r, 0), 1500, 6000) * np.exp(-90 * t) * 0.8 + np.sin(2 * np.pi * 120 * t) * np.exp(-40 * t) * 0.5
        at(y, tick * r.uniform(0.6, 1.0), k * r.uniform(0.09, 0.13))
    return fade(norm(y, 0.4), 0.05)


def bite(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    t = t_(d)
    y = np.zeros_like(t)
    at(y, band(noise(0.25, r, 1), 300, 2500) * env(0.25, 0.15, 0.03) * 0.5, 0)        # the mouth opening, a wet rush in
    clack = band(noise(0.03, r, 0), 1500, 7000) * np.exp(-t_(0.03) * 120)
    at(y, clack * 1.0, 0.25)
    at(y, squelch(0.5, r) * 0.9, 0.25)
    at(y, crunch(0.4, r) * 0.6, 0.27)
    return fade(norm(verb(y, ROOM), 0.85), 0.2)


def roar(seed):
    r = np.random.default_rng(seed)
    d = 2.4
    t = t_(d)
    shape = np.minimum(1, t / 0.25) * np.exp(-np.maximum(0, t - 1.4) * 2.5)
    voices = crowd(d, r, 10, 140, 420, fall=0.75, rough=0.06, spread=0.12, att=0.08, rel=0.6)          # screams of many
    growl = glide_voice(55, 45, d, r, VOWELS[2], rough=0.15, att=0.1, rel=0.6) * 1.2                   # the growl under them
    rasp = band(noise(d, r, 1), 300, 3000) * shape * 0.7
    y = (voices * 0.7 + growl + rasp) * shape
    return fade(norm(verb(y, HALL), 0.95), 0.4)


def slam(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    t = t_(d)
    boom = np.sin(2 * np.pi * 42 * t) * np.exp(-4 * t) * 1.5 + np.sin(2 * np.pi * 75 * t) * np.exp(-8 * t) * 0.7
    thud = band(noise(d, r, 2), 30, 900) * np.exp(-5 * t) * 1.3
    y = boom + thud + crunch(d, r, 90) * np.exp(-4 * t) * 0.8 + squelch(d, r) * 0.6
    return fade(norm(verb(y, HALL), 0.95), 0.3)


def vomit(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    t = t_(d)
    y = np.zeros_like(t)
    retch = glide_voice(130, 90, 0.45, r, VOWELS[0], rough=0.2, att=0.04, rel=0.1)                   # a heave
    at(y, retch * 0.8, 0)
    gush = band(noise(1.5, r, 1), 150, 2500) * env(1.5, 0.05, 0.6) * 1.1                            # the gush
    at(y, gush, 0.4)
    at(y, bubbles(1.6, r, 45, 120, 500) * env(1.6, 0.05, 0.6) * 0.7, 0.4)
    at(y, sweep(1.2, 2500, 600, r, width=0.6) * env(1.2, 0.05, 0.6) * 0.5, 0.45)                    # spatter
    return fade(norm(verb(y, HALL), 0.9), 0.3)


def tear(d, r):
    """Flesh tearing: a jagged mid rasp, amplitude jittering."""
    t = t_(d)
    jag = np.clip(1 + band(noise(d, r, 0), 15, 60) * 25, 0, 2)
    return band(noise(d, r, 1), 400, 4000) * jag * env(d, 0.05, 0.2)


def grow(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = np.zeros(int(d * SR))
    at(y, tear(1.1, r) * 0.8, 0.05)
    at(y, squelch(0.6, r) * 0.9, 0.9)
    at(y, crunch(0.8, r, 60) * 0.5, 0.2)
    moans = crowd(1.8, r, 8, 90, 200, fall=0.8, att=0.4, rel=0.8)                                    # a choir of moans swelling
    at(y, moans * 0.6, 0.7)
    return fade(norm(verb(y, HALL), 0.9), 0.4)


def shrink(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    y = np.zeros(int(d * SR))
    at(y, tear(0.6, r) * 1.0, 0)
    at(y, squelch(0.7, r) * 1.0, 0.5)
    at(y, bubbles(1.0, r, 30) * 0.4, 0.55)
    at(y, crowd(0.9, r, 4, 120, 220, fall=0.6, att=0.05, rel=0.5) * 0.5, 0.1)                       # a cry, falling
    return fade(norm(verb(y, HALL), 0.85), 0.3)


def collapse(seed):
    r = np.random.default_rng(seed)
    d = 3.4
    t = t_(d)
    y = np.zeros_like(t)
    for k in range(4):                                                # the bodies sliding down into a heap, one after another
        at(y, squelch(0.6, r) * (1 - k * 0.15), 0.1 + k * r.uniform(0.25, 0.35))
    at(y, (np.sin(2 * np.pi * 40 * t_(1.0)) * np.exp(-4 * t_(1.0)) * 1.2), 0.15)
    at(y, crowd(3.0, r, 8, 80, 180, fall=0.55, att=0.1, rel=1.6) * 0.5, 0.2)                         # moaning out, sinking
    return fade(norm(verb(y, HALL), 0.9), 0.6)


def eat(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    y = np.zeros(int(d * SR))
    at(y, squelch(0.5, r) * 1.0, 0)
    at(y, crunch(0.5, r, 120) * 0.8, 0.05)
    at(y, squelch(0.4, r) * 0.6, 0.35)
    return fade(norm(verb(y, ROOM), 0.8), 0.2)


# ---------------------------------------------------------------- Smile
def chomp(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    y = np.zeros(int(d * SR))
    clack = band(noise(0.03, r, 0), 1800, 8000) * np.exp(-t_(0.03) * 130)
    at(y, clack, 0.0)
    at(y, squelch(0.35, r) * 0.6, 0.0)
    at(y, crunch(0.25, r, 80) * 0.4, 0.02)
    return fade(norm(verb(y, ROOM), 0.7), 0.1)


def smile_slam(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    t = t_(d)
    y = np.sin(2 * np.pi * 55 * t) * np.exp(-6 * t) * 1.3 + band(noise(d, r, 2), 30, 1200) * np.exp(-7 * t) * 1.1
    y += crunch(d, r, 80) * np.exp(-5 * t) * 0.6 + squelch(d, r) * 0.4
    at(y, crowd(0.6, r, 4, 160, 260, fall=0.7, att=0.02, rel=0.3) * 0.25, 0.05)                     # the faces gasp
    return fade(norm(verb(y, HALL), 0.9), 0.3)


def screech(seed):
    r = np.random.default_rng(seed)
    d = 2.0
    t = t_(d)
    shape = np.minimum(1, t / 0.08) * np.exp(-np.maximum(0, t - 1.0) * 3)
    voices = crowd(d, r, 12, 300, 700, fall=0.7, rough=0.08, spread=0.06, att=0.03, rel=0.5)
    hiss = band(noise(d, r, 0), 2000, 7000) * shape * 0.4
    low = glide_voice(80, 60, d, r, VOWELS[2], rough=0.2, att=0.05, rel=0.5) * 0.5
    y = (voices + hiss + low) * shape
    return fade(norm(verb(y, HALL), 0.95), 0.3)


def smile_vomit(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    y = np.zeros(int(d * SR))
    at(y, glide_voice(150, 100, 0.35, r, VOWELS[0], rough=0.25, att=0.03, rel=0.08) * 0.7, 0)
    at(y, band(noise(1.3, r, 1), 200, 3000) * env(1.3, 0.03, 0.5) * 1.0, 0.3)
    at(y, sweep(1.1, 3000, 500, r, width=0.6) * env(1.1, 0.03, 0.5) * 0.7, 0.32)
    at(y, bubbles(1.3, r, 50, 150, 600) * env(1.3, 0.05, 0.5) * 0.6, 0.35)
    return fade(norm(verb(y, ROOM), 0.85), 0.3)


def moan(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    y = glide_voice(r.uniform(130, 170), r.uniform(95, 115), d, r, VOWELS[r.integers(3)], vib=4, att=0.4, rel=0.9, rough=0.03)
    y = y * 0.8 + band(noise(d, r, 0), 600, 3000) * env(d, 0.4, 0.9) * 0.15
    return fade(norm(verb(y, ROOM), 0.35), 0.4)


SOUNDS = {
    'mountain': {'breathe': (breathe, 2), 'murmur': (murmur, 3), 'step': (step, 3), 'bite': (bite, 2), 'roar': (roar, 2), 'slam': (slam, 2),
                 'vomit': (vomit, 1), 'grow': (grow, 1), 'shrink': (shrink, 1), 'collapse': (collapse, 1), 'eat': (eat, 2)},
    'smile': {'chomp': (chomp, 3), 'slam': (smile_slam, 1), 'screech': (screech, 1), 'vomit': (smile_vomit, 1), 'moan': (moan, 2)},
}
SUBTITLES = {
    'mountain.breathe': 'Many throats breathe', 'mountain.murmur': 'Faces murmur and laugh', 'mountain.step': 'Spindly legs scuttle',
    'mountain.bite': 'Teeth chomp', 'mountain.roar': 'Many voices roar', 'mountain.slam': 'A heavy body slams down', 'mountain.vomit': 'Something retches',
    'mountain.grow': 'Flesh tears; moans swell', 'mountain.shrink': 'A body tears loose', 'mountain.collapse': 'Bodies collapse into a heap',
    'mountain.eat': 'Something is devoured', 'smile.chomp': 'Smile bites', 'smile.slam': 'Smile slams the ground', 'smile.screech': 'A horrid screech',
    'smile.vomit': 'Bile sprays', 'smile.moan': 'A painful moan',
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(7500 + 31 * v + sum(map(ord, name)))
                sf.write(os.path.join(A, "sounds", folder, f"{name}{v + 1}.ogg"), y.astype(np.float32), SR, format="OGG", subtype="VORBIS")
                entry["sounds"].append({"name": f"{NS}:{folder}/{name}{v + 1}"})
            data[f"{folder}.{name}"] = entry
            print(f"{folder}.{name}: {variants} x {len(y) / SR:.2f}s peak {np.max(np.abs(y)):.2f}")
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
