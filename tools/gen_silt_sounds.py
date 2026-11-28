"""The Dream-Devouring Siltcurrent's sounds and Blind Obsession's, synthesized (no game audio is shipped). The fish is a whale of
the abyss: low moaning calls with long tails, water and silt churning, heavy wet bodies; its tubes are glass that rings and shatters.
The anchor is black iron on a chain.

    python tools/gen_silt_sounds.py   (from the project folder)

  siltcurrent.call     a far whale-like call, gliding down               siltcurrent.swim     silt churning under the ground
  siltcurrent.surface  it bursts up out of the silt                       siltcurrent.dive     it plunges back under, a sucking rush
  siltcurrent.headbutt a heavy skull blow                                 siltcurrent.pound    its body slamming down, a deep boom
  siltcurrent.press    a crushing weight, the ground groaning             siltcurrent.sweep    its tail whipping through, water spraying
  siltcurrent.charge   Blind Obsession: a roaring call as it charges      siltcurrent.crash    it rams wreckage: timber smashing, a boom
  siltcurrent.flood    Crashing Siltcurrent: the sea crashes in           siltcurrent.stagger  a long dazed groan
  siltcurrent.wriggle  it thrashes free                                   siltcurrent.tubes    its tubes shatter (Expanding Oxygen)
  siltcurrent.hurt     a low grunt                                        siltcurrent.death    a last call, sinking away
  siltcurrent.flotsam  wreckage splintering
  blind_obsession.swing   the anchor's heavy swing       blind_obsession.throw   thrown out on its rattling chain
  blind_obsession.hook    its flukes bite in             blind_obsession.charge  full Charge: light swelling up
  blind_obsession.shatter a tube on your back breaks     blind_obsession.grow    tubes sprouting out of something
  blind_obsession.reso    Ishmael's E.G.O: chain hauled back, the swing all round
"""
import json
import os

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, bell, bloop, SR
from gen_scorched_sounds import sweep, crackle, env
from gen_mountain_sounds import glide_voice, bubbles, crunch, VOWELS, HALL

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
DEEP = ((0.09, 0.45), (0.19, 0.35), (0.33, 0.27), (0.52, 0.2), (0.78, 0.14), (1.1, 0.09))   # a vast space under water


def whale(f0, f1, d, r, k=1.0, rough=0.0):
    """A whale-like call: a low voice gliding, its upper harmonics swelling and fading, a slow wobble, muffled."""
    t = t_(d)
    f = f0 * (f1 / f0) ** (t / d) * (1 + 0.02 * np.sin(2 * np.pi * 1.7 * t))
    if rough:
        f = f * (1 + rough * band(noise(d, r, 0), 15, 60) * 4)
    ph = 2 * np.pi * np.cumsum(f) / SR
    swell = np.sin(np.pi * np.clip(t / d, 0, 1)) ** 0.8
    y = np.sin(ph) + 0.6 * np.sin(2 * ph) * swell + 0.35 * np.sin(3 * ph) * swell ** 2 + 0.2 * np.sin(5 * ph) * swell ** 3
    y = band(y, 30, 1600)
    return y * env(d, 0.25, d * 0.4) * k


def water(d, r, lo=150, hi=2500, k=1.0):
    """Rushing water: brown noise through a wide band, wavering."""
    t = t_(d)
    w = band(noise(d, r, 2), lo, hi) * (0.75 + 0.25 * np.sin(2 * np.pi * 0.9 * t + r.uniform(0, 6)))
    return w * k


def boom(d, f=40, k=1.0, decay=4.0):
    t = t_(d)
    return (np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * f * 1.9 * t) * np.exp(-3 * t)) * np.exp(-decay * t) * k


def glass(d, r, n=14, lo=1800, hi=6500, k=1.0):
    """Glass shattering: a bright crackle of breaking, and shards ringing as they fall."""
    y = crackle(d, r, rate=260, lo=2500, hi=11000) * env(d, 0.002, d * 0.7) * 1.3
    for _ in range(n):
        s = r.uniform(0, d * 0.6)
        at(y, bell(r.uniform(lo, hi), min(0.6, d - s), k=r.uniform(0.15, 0.4), decay=r.uniform(6, 14)), s)
    return y * k


def links(d, r, rate=28, k=1.0):
    """A chain rattling: quick metal clinks, irregular."""
    y = np.zeros(int(d * SR))
    t = 0.0
    while True:
        t += r.exponential(1 / rate)
        if t >= d:
            break
        at(y, bell(r.uniform(2200, 4200), 0.08, k=r.uniform(0.2, 0.6), decay=40), t)
        at(y, band(noise(0.02, r, 0), 1500, 6000) * 0.3, t)
    return y * k


def timber(d, r, k=1.0):
    """Wood splintering: a crack, low crunching, a hollow knock."""
    t = t_(d)
    y = crackle(d, r, rate=140, lo=300, hi=3000) * np.exp(-4 * t) * 1.4
    y += band(noise(d, r, 1), 120, 900) * np.exp(-9 * t) * 1.0
    y += np.sin(2 * np.pi * 180 * t) * np.exp(-25 * t) * 0.6
    return y * k


def finish(y, taps=DEEP, peak=0.9, out=0.3):
    return fade(norm(verb(y, taps), peak), out)


# ---------------------------------------------------------------- the Siltcurrent
def call(seed):
    r = np.random.default_rng(seed)
    d = 5.0
    f0 = r.uniform(95, 130)
    y = np.concatenate([whale(f0, f0 * r.uniform(0.55, 0.7), 3.4, r), np.zeros(int((d - 3.4) * SR))])
    at(y, whale(f0 * 1.5, f0 * 1.1, 1.6, r, 0.4), 1.6)
    return finish(band(y, 30, 1200), out=1.2)


def swim(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    t = t_(d)
    y = band(noise(d, r, 2), 30, 400) * (0.7 + 0.3 * np.sin(2 * np.pi * 1.3 * t)) * 1.3          # the ground churning
    y += crackle(d, r, rate=50, lo=400, hi=2500) * 0.4                                              # grit
    y += bubbles(d, r, 10, 80, 300) * 0.3
    return fade(norm(y * env(d, 0.4, 0.6), 0.75), 0.4)


def surface(seed):
    r = np.random.default_rng(seed)
    d = 2.0
    t = t_(d)
    y = boom(d, 38, 1.4, 3.0)
    y += water(d, r, 200, 4000) * env(d, 0.02, 1.2) * 1.4                                          # water and silt erupting
    y += sweep(d, 300, 2500, r, width=0.6) * env(d, 0.03, 1.0) * 0.8
    y += crackle(d, r, rate=90, lo=500, hi=3000) * np.exp(-2 * t) * 0.6                             # silt raining back down
    return finish(y)


def dive(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = sweep(d, 2500, 200, r, width=0.6) * env(d, 0.05, 0.7) * 1.2                                 # a sucking rush down
    y += water(d, r, 100, 1500) * env(d, 0.05, 0.9)
    y += bubbles(d, r, 40, 80, 400) * env(d, 0.1, 0.8) * 0.6
    at(y, boom(0.9, 45, 0.8, 5), 0.3)
    return finish(y)


def headbutt(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    t = t_(d)
    y = boom(d, 48, 1.6, 6) + band(noise(d, r, 2), 40, 1200) * np.exp(-10 * t) * 1.4
    y += crunch(d, r, 80) * np.exp(-8 * t) * 0.7
    at(y, sweep(0.35, 400, 1500, r, width=0.5) * env(0.35, 0.2, 0.05) * 0.6, 0)
    return finish(y, taps=HALL)


def pound(seed):
    r = np.random.default_rng(seed)
    d = 2.0
    t = t_(d)
    y = boom(d, 34, 2.0, 3.0) + boom(d, 60, 0.8, 7)
    y += band(noise(d, r, 2), 30, 900) * np.exp(-5 * t) * 1.5
    y += water(d, r, 300, 3000) * np.exp(-3 * t) * 0.7
    return finish(y, peak=0.95)


def press(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    t = t_(d)
    y = boom(d, 30, 1.6, 2.0)
    y += band(noise(d, r, 2), 25, 300) * env(d, 0.05, 1.2) * 1.4                                    # the ground groaning under it
    y += crunch(d, r, 60) * env(d, 0.05, 1.0) * 0.6
    y += whale(70, 55, d, r, 0.4, rough=0.1)
    return finish(y)


def sweep_tail(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = sweep(d, 200, 1800, r, width=0.7, curve=0.6) * env(d, 0.15, 0.6) * 1.3                      # the tail whipping through
    y += water(d, r, 500, 5000) * env(d, 0.3, 0.8) * 0.9                                            # spray
    at(y, boom(0.8, 55, 0.9, 6), 0.45)
    return finish(y)


def charge(seed):
    r = np.random.default_rng(seed)
    d = 3.0
    y = whale(160, 90, d, r, 1.2, rough=0.12)                                                        # a roaring call
    y += whale(80, 50, d, r, 0.8, rough=0.2)
    y += water(d, r, 200, 3000) * env(d, 0.6, 1.0) * 0.8                                             # the rush as it comes
    return finish(y, peak=0.95, out=0.6)


def crash(seed):
    r = np.random.default_rng(seed)
    d = 2.4
    y = timber(d, r, 1.4) + boom(d, 36, 1.8, 3.0)
    at(y, whale(130, 70, 1.6, r, 0.6, rough=0.15), 0.25)                                             # it bellows, dazed
    return finish(y, peak=0.95)


def flood(seed):
    r = np.random.default_rng(seed)
    d = 5.0
    t = t_(d)
    y = water(d, r, 60, 3000) * env(d, 0.6, 2.2) * 1.6                                               # the sea crashing in
    y += sweep(d, 150, 1200, r, width=0.8, curve=0.5) * env(d, 0.4, 2.5) * 1.0
    y += boom(d, 28, 1.5, 0.8)
    y += bubbles(d, r, 35, 60, 400) * env(d, 1.0, 2.0) * 0.5
    at(y, whale(110, 60, 3.0, r, 0.6), 0.4)
    return finish(y, peak=0.95, out=1.5)


def stagger(seed):
    r = np.random.default_rng(seed)
    d = 3.0
    y = whale(90, 55, d, r, 1.0, rough=0.08)
    y += bubbles(d, r, 12, 60, 250) * 0.4
    return finish(y, out=1.0)


def wriggle(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    y = np.zeros(int(d * SR))
    for s in (0.0, 0.3, 0.55, 0.85, 1.1):
        at(y, sweep(0.35, 300, 1500, r, width=0.6) * env(0.35, 0.05, 0.2) * 0.9, s)
        at(y, boom(0.5, 50, 0.8, 9), s + 0.1)
        at(y, water(0.4, r, 400, 4000) * env(0.4, 0.02, 0.3) * 0.6, s + 0.1)
    at(y, timber(1.0, r, 0.8), 0.6)
    return finish(y)


def tubes(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = glass(d, r, 26, 1200, 5500, 1.3)
    t = t_(d)
    y += (np.sin(2 * np.pi * 880 * t) + np.sin(2 * np.pi * 1318 * t)) * np.exp(-1.5 * t) * env(d, 0.1, 1.5) * 0.15   # the light ringing out
    y += sweep(d, 4000, 800, r, width=0.6) * env(d, 0.05, 1.5) * 0.3                                  # air rushing out
    return finish(y, out=0.8)


def hurt(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    y = whale(r.uniform(90, 120), 70, d, r, 1.0, rough=0.2)
    y += boom(d, 50, 0.6, 9)
    return finish(y, out=0.3)


def death(seed):
    r = np.random.default_rng(seed)
    d = 6.0
    y = whale(110, 40, 4.5, r, 1.2, rough=0.05)
    y = np.concatenate([y, np.zeros(int((d - 4.5) * SR))])
    at(y, bubbles(4.0, r, 20, 50, 300) * env(4.0, 0.5, 2.0) * 0.6, 1.5)
    at(y, sweep(3.5, 1200, 100, r, width=0.7) * env(3.5, 0.5, 2.0) * 0.5, 2.0)                        # sinking away
    return finish(y, out=2.0)


def flotsam(seed):
    r = np.random.default_rng(seed)
    return finish(timber(1.0, r, 1.0), taps=HALL, out=0.3)


# ---------------------------------------------------------------- Blind Obsession
def swing(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = sweep(d, 180, 900, r, width=0.6, curve=0.7) * env(d, 0.25, 0.3) * 1.3                         # a heavy iron weight through the air
    y += links(d, r, 18, 0.25)
    return finish(y, taps=HALL, out=0.2)


def throw(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    y = sweep(d, 300, 1500, r, width=0.5) * env(d, 0.05, 0.6) * 1.0
    y += links(d, r, 45, 0.9) * env(d, 0.01, 0.8)                                                     # the chain paying out
    return finish(y, taps=HALL, out=0.3)


def hook(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    t = t_(d)
    y = bell(r.uniform(300, 420), d, k=0.9, decay=7) + bell(r.uniform(900, 1300), d, k=0.4, decay=12)   # iron clanking
    y += band(noise(d, r, 1), 200, 3000) * np.exp(-25 * t) * 1.0
    at(y, links(0.5, r, 30, 0.4), 0)
    return finish(y, taps=HALL, out=0.3)


def charge_full(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    t = t_(d)
    y = np.zeros(int(d * SR))
    for i, f in enumerate((440, 554, 659, 880, 1108)):                                                  # light swelling up, chord rising
        at(y, bell(f, d - i * 0.08, k=0.35, decay=1.6), i * 0.08)
    y += sweep(d, 300, 4000, r, width=0.5) * env(d, 0.6, 0.8) * 0.4
    y += whale(70, 90, d, r, 0.35)
    return finish(y, out=0.7)


def shatter(seed):
    r = np.random.default_rng(seed)
    return finish(glass(1.2, r, 9, 2000, 6500, 1.0), out=0.4)


def grow(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = np.zeros(int(d * SR))
    for i in range(7):                                                                                  # glass pushing out, one by one
        s = i * 0.14 + r.uniform(0, 0.04)
        at(y, bloop(r.uniform(500, 900), r.uniform(1800, 3200), 0.25, 0.5), s)
        at(y, crackle(0.15, r, rate=200, lo=2500, hi=8000) * 0.35, s)
        at(y, bell(r.uniform(1500, 3000), 0.4, k=0.15, decay=9), s + 0.1)
    return finish(y, out=0.3)


def reso(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = np.zeros(int(d * SR))
    at(y, links(0.9, r, 40, 1.0), 0)                                                                    # the chain hauled back
    at(y, sweep(0.9, 1500, 300, r, width=0.5) * env(0.9, 0.1, 0.2) * 0.6, 0)
    at(y, charge_full(seed + 1) * 0.4, 0.1)
    at(y, sweep(0.6, 150, 1200, r, width=0.7) * env(0.6, 0.3, 0.1) * 1.3, 0.9)                          # brought round
    at(y, boom(1.4, 40, 1.6, 3.5), 1.05)                                                                 # the blow
    at(y, glass(1.2, r, 12, 1500, 5000, 0.6), 1.1)
    return finish(y, peak=0.95, out=0.5)


SOUNDS = {
    'siltcurrent': {'call': (call, 3), 'swim': (swim, 2), 'surface': (surface, 2), 'dive': (dive, 2), 'headbutt': (headbutt, 2), 'pound': (pound, 2),
                    'press': (press, 1), 'sweep': (sweep_tail, 2), 'charge': (charge, 1), 'crash': (crash, 1), 'flood': (flood, 1),
                    'stagger': (stagger, 1), 'wriggle': (wriggle, 1), 'tubes': (tubes, 1), 'hurt': (hurt, 3), 'death': (death, 1),
                    'flotsam': (flotsam, 2)},
    'blind_obsession': {'swing': (swing, 3), 'throw': (throw, 2), 'hook': (hook, 2), 'charge': (charge_full, 1), 'shatter': (shatter, 2),
                        'grow': (grow, 2), 'reso': (reso, 1)},
}
SUBTITLES = {
    'siltcurrent.call': 'A whale-like call from the deep', 'siltcurrent.swim': 'Silt churns underground', 'siltcurrent.surface': 'Something bursts from the silt',
    'siltcurrent.dive': 'Something plunges under', 'siltcurrent.headbutt': 'A heavy blow', 'siltcurrent.pound': 'A huge body slams down',
    'siltcurrent.press': 'A crushing weight', 'siltcurrent.sweep': 'A tail whips through', 'siltcurrent.charge': 'The Siltcurrent roars and charges',
    'siltcurrent.crash': 'Wreckage smashes', 'siltcurrent.flood': 'The sea floods in', 'siltcurrent.stagger': 'The Siltcurrent groans, dazed',
    'siltcurrent.wriggle': 'The Siltcurrent thrashes', 'siltcurrent.tubes': 'Tubes shatter', 'siltcurrent.hurt': 'The Siltcurrent grunts',
    'siltcurrent.death': 'The Siltcurrent sinks away', 'siltcurrent.flotsam': 'Wreckage splinters',
    'blind_obsession.swing': 'An anchor swings', 'blind_obsession.throw': 'An anchor is thrown', 'blind_obsession.hook': 'An anchor bites',
    'blind_obsession.charge': 'Blind Obsession lights up', 'blind_obsession.shatter': 'A tube breaks', 'blind_obsession.grow': 'Tubes sprout',
    'blind_obsession.reso': "Ishmael's E.G.O",
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(9100 + 37 * v + sum(map(ord, name)))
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
