"""Scorched Girl's sounds and Fourth Match Flame's, synthesized (no game audio is shipped; LobCorp's matchgirl_enter, _ability,
_attack and _ability_damage were only measured for length and feel). Her voice is a small, breathy child's voice (a formant
tone, high and unsteady); the fire is shaped noise: swept bands for whooshes, crackle for embers, low rumble for the roar.

    python tools/gen_scorched_sounds.py

  scorched.sob        quiet sobbing (in her unit now and then, on her walk)   scorched.line     a murmured, wordless line ("Warmth...")
  scorched.step       her soft, ashy footsteps                                 scorched.flare    the match flaring (a failed box, the meltdown)
  scorched.ignite     the 5 s before the blast: a roar building                scorched.explode  her blast
  scorched.ash        crumbling to ash (suppressed)                            scorched.display  the figure, crackling
  fourth_match.shot   the cannon: a deep boom, a fiery whoosh                  fourth_match.reload the next match struck and loaded
  fourth_match.draw   the match drawn out burning (Strike the Match)           fourth_match.thrust Yi Sang's lunge
  fourth_match.crescent Rodion's sweep of fire                                 fourth_match.slam  Ryoshu's slam
  fourth_match.burnout the match burnt out
"""
import json
import os

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, SR
from gen_onesin_sounds import voice

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
ROOM = ((0.03, 0.3), (0.07, 0.2), (0.12, 0.12), (0.19, 0.07))
HALL = ((0.06, 0.4), (0.13, 0.3), (0.22, 0.22), (0.35, 0.15), (0.52, 0.09))


def sweep(d, f0, f1, r, width=0.5, colour=1, curve=1.0):
    """Noise through a band that slides from f0 to f1 Hz (a whoosh), block by block with overlap-add."""
    x = noise(d, r, colour)
    n, hop = 2048, 512
    out = np.zeros(len(x) + n)
    win = np.hanning(n)
    fr = np.fft.rfftfreq(n, 1 / SR)
    for i in range(0, len(x), hop):
        seg = np.zeros(n)
        chunk = x[i:i + n]
        seg[:len(chunk)] = chunk
        k = min(1.0, i / max(1, len(x) - 1)) ** curve
        fc = f0 * (f1 / f0) ** k
        g = np.exp(-0.5 * (np.log(np.maximum(fr, 1) / fc) / width) ** 2)
        out[i:i + n] += np.fft.irfft(np.fft.rfft(seg * win) * g, n) * win
    return out[:len(x)]


def crackle(d, r, rate=30, lo=2000, hi=9000, grow=None):
    """Embers popping: short bright clicks at random, rate per second (rising over the clip if grow)."""
    y = np.zeros(int(d * SR))
    t = 0.0
    while t < d:
        k = t / d
        rr = rate * (1 + (grow or 0) * k)
        t += r.exponential(1 / rr)
        if t >= d:
            break
        ln = r.uniform(0.002, 0.008)
        c = band(noise(ln + 0.01, r, 0), lo, hi)[:int(ln * SR)] * np.exp(-np.arange(int(ln * SR)) / SR * 600)
        at(y, c * r.uniform(0.2, 1.0), t)
    return y


def env(d, att, rel):
    t = t_(d)
    return np.clip(np.minimum(t / max(att, 1e-4), 1) * np.minimum((d - t) / max(rel, 1e-4), 1), 0, 1)


# ---------------------------------------------------------------- her
def child(f0, d, r, fall=0.0, vowel=((500, 120), (1000, 180), (2600, 260)), breath=0.15):
    """A small breathy voice: a high, wavering tone shaped like a vowel, falling a little, with breath mixed in."""
    y = voice(f0, d, r, vowel=vowel, vib=6.5, att=0.05, rel=0.12)
    t = t_(d)
    if fall:
        # pitch fall by resampling the tone slightly slower at the end (cheap: blend with a lower copy)
        lo = voice(f0 * (1 - fall), d, r, vowel=vowel, vib=6.5, att=0.05, rel=0.12)
        k = np.clip(t / d, 0, 1)
        y = y * (1 - k) + lo * k
    b = band(noise(d, r, 0), 1200, 5000) * env(d, 0.03, 0.15) * 0.5
    return band(y * (1 - breath) + b * breath, 150, 4200)


def sob(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = np.zeros(int(d * SR))
    t0 = 0.05
    for i in range(3):
        # a hitching breath in, then a small cry falling away
        inh = band(noise(0.18, r, 0), 1500, 4500) * env(0.18, 0.06, 0.05) * 0.12
        at(y, inh, t0)
        cry = child(r.uniform(390, 460), r.uniform(0.32, 0.5), r, fall=0.12, vowel=((420, 110), (900, 160), (2500, 240)))
        at(y, cry * (0.9 - 0.15 * i), t0 + 0.2)
        t0 += r.uniform(0.7, 0.85)
    return fade(norm(verb(y, ROOM), 0.45), 0.2)


def line(seed):
    r = np.random.default_rng(seed)
    d = 1.5
    y = np.zeros(int(d * SR))
    # two murmured syllables, the second longer and falling ("Warm-th...", "Peo-ple...")
    at(y, child(r.uniform(340, 380), 0.28, r, fall=0.05, vowel=((560, 120), (1050, 170), (2500, 240)), breath=0.25), 0.05)
    at(y, child(r.uniform(320, 350), 0.75, r, fall=0.2, vowel=((420, 110), (820, 150), (2400, 230)), breath=0.28), 0.38)
    return fade(norm(verb(y, ROOM), 0.5), 0.3)


def step(seed):
    r = np.random.default_rng(seed)
    d = 0.3
    t = t_(d)
    y = np.sin(2 * np.pi * 85 * t) * np.exp(-40 * t) * 0.8 + band(noise(d, r, 1), 300, 2500) * np.exp(-30 * t) * 0.5
    y += crackle(d, r, rate=40, lo=3000, hi=9000) * 0.25            # ash crunching underfoot
    return fade(norm(y, 0.4), 0.05)


def flare(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    t = t_(d)
    scrape = band(noise(0.12, r, 0), 1500, 8000) * env(0.12, 0.01, 0.04)
    y = np.zeros_like(t)
    at(y, scrape * 0.7, 0)
    y += sweep(d, 300, 2500, r, width=0.6, curve=0.5) * env(d, 0.05, 0.7) * 1.2     # the whoosh of the flame catching
    y += np.sin(2 * np.pi * 60 * t) * np.exp(-6 * t) * 0.4
    y += crackle(d, r, rate=25) * np.exp(-1.5 * t) * 0.5
    return fade(norm(verb(y, ROOM), 0.8), 0.2)


def ignite(seed):
    r = np.random.default_rng(seed)
    d = 5.0
    t = t_(d)
    k = t / d
    roar = sweep(d, 120, 900, r, width=0.9, colour=2, curve=1.4) * (0.15 + 0.85 * k ** 1.6) * 2.2
    hiss = sweep(d, 1500, 5000, r, width=0.6, colour=0, curve=1.2) * (0.05 + 0.6 * k ** 2)
    whine = np.sin(2 * np.pi * np.cumsum(180 + 420 * k ** 2) / SR) * (k ** 2.5) * 0.12          # something straining, rising
    rumble = np.sin(2 * np.pi * 42 * t) * (0.1 + 0.6 * k ** 2)
    y = roar + hiss + whine + rumble + crackle(d, r, rate=10, grow=8) * 0.6
    return fade(norm(verb(y, HALL), 0.85), 0.05)


def explode(seed):
    r = np.random.default_rng(seed)
    d = 2.8
    t = t_(d)
    boom = np.sin(2 * np.pi * 38 * t) * np.exp(-3.2 * t) * 1.4 + np.sin(2 * np.pi * 70 * t) * np.exp(-6 * t) * 0.6
    blast = band(noise(d, r, 1), 40, 3000) * np.exp(-3.5 * t) * 1.2
    fire = sweep(d, 2500, 250, r, width=0.8, curve=0.6) * np.exp(-1.6 * t) * 0.9
    y = boom + blast + fire + crackle(d, r, rate=60) * np.exp(-1.2 * t) * 0.6
    return fade(norm(verb(y, HALL), 0.95), 0.4)


def ash(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    t = t_(d)
    y = sweep(d, 3000, 700, r, width=0.7, colour=0, curve=0.8) * np.exp(-2.2 * t) * 0.9      # a sizzle settling
    y += crackle(d, r, rate=30, lo=2500, hi=7000) * np.exp(-2.5 * t) * 0.6
    y += np.sin(2 * np.pi * 55 * t) * np.exp(-5 * t) * 0.3
    return fade(norm(verb(y, ROOM), 0.6), 0.3)


def display(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    t = t_(d)
    y = crackle(d, r, rate=45) * np.exp(-3 * t) + sweep(d, 600, 1600, r, width=0.6) * np.exp(-6 * t) * 0.4
    return fade(norm(y, 0.45), 0.1)


# ---------------------------------------------------------------- the weapon and the skill
def shot(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    t = t_(d)
    boom = np.sin(2 * np.pi * 46 * t) * np.exp(-5 * t) * 1.5 + np.sin(2 * np.pi * 92 * t) * np.exp(-9 * t) * 0.6
    crack = band(noise(0.06, r, 0), 800, 9000) * env(0.06, 0.001, 0.05)
    y = boom + band(noise(d, r, 1), 60, 2500) * np.exp(-7 * t) * 0.9
    at(y, crack * 1.3, 0)
    y += sweep(d, 3000, 400, r, width=0.7, curve=0.5) * np.exp(-2.6 * t) * 0.8                  # the burning match flying off
    y += crackle(d, r, rate=30) * np.exp(-2 * t) * 0.4
    return fade(norm(verb(y, HALL), 0.95), 0.3)


def reload(seed):
    r = np.random.default_rng(seed)
    d = 0.75
    t = t_(d)
    y = np.zeros_like(t)
    at(y, band(noise(0.1, r, 0), 1500, 8000) * env(0.1, 0.01, 0.03) * 0.6, 0.0)                # struck
    at(y, sweep(0.35, 400, 1800, r, width=0.6) * env(0.35, 0.03, 0.2) * 0.7, 0.06)             # catching
    clunk = (np.sin(2 * np.pi * 180 * t_(0.2)) * 0.7 + band(noise(0.2, r, 0), 500, 3500) * 0.6) * np.exp(-t_(0.2) * 35)
    at(y, clunk, 0.42)                                                                          # loaded
    return fade(norm(verb(y, ROOM), 0.7), 0.05)


def draw(seed):
    r = np.random.default_rng(seed)
    d = 1.1
    t = t_(d)
    y = np.zeros_like(t)
    at(y, band(noise(0.16, r, 0), 1800, 9000) * env(0.16, 0.01, 0.06) * 0.8, 0.0)              # a long scrape out of the cannon
    y += sweep(d, 200, 3200, r, width=0.6, curve=0.4) * env(d, 0.08, 0.6) * 1.2                 # and it flares
    y += crackle(d, r, rate=35, grow=1) * 0.5
    return fade(norm(verb(y, ROOM), 0.8), 0.2)


def thrust(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    t = t_(d)
    y = sweep(d, 4000, 500, r, width=0.5, curve=0.5) * env(d, 0.02, 0.45) * 1.3
    y += band(noise(d, r, 2), 60, 600) * env(d, 0.01, 0.4) * 0.8
    y += crackle(d, r, rate=40) * 0.35
    return fade(norm(verb(y, ROOM), 0.85), 0.1)


def crescent(seed):
    r = np.random.default_rng(seed)
    d = 1.1
    t = t_(d)
    y = sweep(d, 350, 2600, r, width=0.7, curve=0.7) * np.sin(np.pi * np.clip(t / 0.75, 0, 1)) * 1.4   # the sweep through the air
    y += band(noise(d, r, 2), 50, 400) * np.sin(np.pi * np.clip(t / 0.8, 0, 1)) * 1.0                 # the roar under it
    y += crackle(d, r, rate=50) * np.exp(-2 * t) * 0.5
    return fade(norm(verb(y, HALL), 0.9), 0.25)


def slam(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    t = t_(d)
    y = np.sin(2 * np.pi * 55 * t) * np.exp(-6 * t) * 1.4 + band(noise(d, r, 1), 80, 2000) * np.exp(-9 * t)
    for _ in range(14):
        at(y, band(noise(0.03, r, 0), 2000, 8000) * r.uniform(0.2, 0.5), r.uniform(0.02, 0.6))
    y += sweep(d, 1800, 300, r, width=0.7) * np.exp(-3 * t) * 0.6
    return fade(norm(verb(y, HALL), 0.9), 0.3)


def burnout(seed):
    r = np.random.default_rng(seed)
    d = 1.3
    t = t_(d)
    y = sweep(d, 4500, 900, r, width=0.6, colour=0, curve=0.6) * np.exp(-2.6 * t) * 0.9          # the fizzle
    y += crackle(d, r, rate=25, lo=2500, hi=7000) * np.exp(-3 * t) * 0.5
    return fade(norm(verb(y, ROOM), 0.6), 0.3)


SOUNDS = {
    'scorched': {'sob': (sob, 2), 'line': (line, 3), 'step': (step, 3), 'flare': (flare, 1), 'ignite': (ignite, 1), 'explode': (explode, 2),
                 'ash': (ash, 1), 'display': (display, 1)},
    'fourth_match': {'shot': (shot, 2), 'reload': (reload, 1), 'draw': (draw, 1), 'thrust': (thrust, 2), 'crescent': (crescent, 2),
                     'slam': (slam, 1), 'burnout': (burnout, 1)},
}
SUBTITLES = {
    'scorched.sob': 'A girl sobs', 'scorched.line': 'Scorched Girl murmurs', 'scorched.step': 'Small footsteps', 'scorched.flare': 'A match flares',
    'scorched.ignite': 'A fire roars, building', 'scorched.explode': 'Scorched Girl explodes', 'scorched.ash': 'Ash settles',
    'scorched.display': 'A match crackles', 'fourth_match.shot': 'Fourth Match Flame fires', 'fourth_match.reload': 'A match is loaded',
    'fourth_match.draw': 'A match is drawn, burning', 'fourth_match.thrust': 'A burning thrust', 'fourth_match.crescent': 'A sweep of fire',
    'fourth_match.slam': 'A burning slam', 'fourth_match.burnout': 'The match burns out',
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(4000 + 31 * v + sum(map(ord, name)))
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
