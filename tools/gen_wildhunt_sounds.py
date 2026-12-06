"""The Wild Hunt's sounds and the Identities', synthesized (no game audio is shipped): the Mirror's glass, the Erlking's horn,
Dullahan's ghostly hooves and whinny, the iron-maiden coffin, the risen dead, and wordless barks for both Heathcliffs (their
words are in chat).

    python tools/gen_wildhunt_sounds.py   (from the project folder)

  identity.shatter     a mirror shattering: a crack, then shards raining down ringing (changing ID, extracting, the vision)
  identity.open        the PDA's pane of glass forming: a rising shimmer and a chime (the ID select screen opens)
  wild_hunt.horn       the hunting horn: two long brass calls over open moor
  wild_hunt.gallop     ghostly hooves: a gallop's beat, hollow, a cold wind through it
  wild_hunt.whinny     a ghost horse's whinny, warbling down, breathy
  wild_hunt.coffin_slam  the iron-maiden coffin brought down: a deep thud, an iron clang, chain rattling
  wild_hunt.coffin_creak the coffin's door: a rusted hinge groaning open or shut
  wild_hunt.wisp       a ghost risen or gone: a breathy rising whoosh with a faint cold choir
  heathcliff.bark      Heathcliff calling out (gruff, short)       heathcliff.hurt   his grunt when hit
  erlking.bark         the Erlking speaking (deep, hoarse, a ghostly double under it)
"""
import json
import os

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, bell, SR
from gen_scorched_sounds import sweep, env
from gen_mountain_sounds import glide_voice, VOWELS

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
MOOR = ((0.09, 0.35), (0.19, 0.26), (0.31, 0.19), (0.47, 0.13), (0.68, 0.08), (0.95, 0.05))    # open ground, far echoes
SMALL = ((0.02, 0.3), (0.045, 0.2), (0.08, 0.12), (0.13, 0.06))


def finish(y, taps=SMALL, peak=0.85, out=0.2):
    return fade(norm(verb(y, taps), peak), out)


def glass_ping(f, k, r):
    """One small shard: a bright inharmonic ping."""
    d = 0.35
    t = t_(d)
    y = sum(np.sin(2 * np.pi * f * m * t + r.uniform(0, 6)) * g * np.exp(-dec * t) for m, g, dec in ((1, 1, 16), (2.32, 0.5, 24), (4.1, 0.3, 34)))
    return y * np.minimum(1, t * 3000) * k


# ---------------------------------------------------------------- the Mirror's glass
def shatter(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = np.zeros(int(d * SR))
    t = t_(0.18)
    at(y, band(noise(0.18, r, 0), 1500, 12000) * np.exp(-28 * t) * 1.4, 0.0)                 # the crack
    at(y, np.sin(2 * np.pi * 95 * t) * np.exp(-22 * t) * 0.8, 0.0)                              # its weight
    for i in range(70):                                                                        # shards raining down, thinning out
        s = 0.02 + r.exponential(0.25)
        if s < d - 0.3:
            at(y, glass_ping(r.uniform(2500, 7500), r.uniform(0.08, 0.35) * np.exp(-s * 1.5), r), s)
    tt = t_(d)
    y += band(noise(d, r, 0), 3000, 10000) * np.exp(-5 * tt) * 0.25                            # glitter of dust
    y += np.sin(2 * np.pi * r.uniform(880, 990) * tt) * np.exp(-2.4 * tt) * 0.12               # the mirror's ring, dying
    return finish(y, out=0.4)


def pane(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    t = t_(d)
    y = sweep(d, 900, 5000, r, width=0.25, colour=0) * env(d, 0.5, 0.35) * 0.35               # a shimmer rising as the pane forms
    for i, f in enumerate((1318, 1760, 2637)):
        at(y, bell(f, 0.8, k=0.35 - i * 0.06, decay=4), 0.45 + i * 0.05)
    return finish(y, out=0.3)


# ---------------------------------------------------------------- the hunt
def horn_note(f, d, r):
    """A long brass call: a buzzing tone, bright as it swells, a slow vibrato."""
    t = t_(d)
    sw = np.clip(t / 0.35, 0, 1)
    fr = f * (1 + 0.006 * np.sin(2 * np.pi * 4.8 * t) * sw) * (1 - 0.03 * np.exp(-12 * t))     # it lips up into the note
    ph = 2 * np.pi * np.cumsum(fr) / SR
    y = sum(np.sin(k * ph) * (1 / k) ** (1.6 - 0.7 * sw) for k in range(1, 16))
    y = band(y, 60, 4000)
    return y * np.minimum(1, t / 0.12) * np.clip((d - t) / 0.5, 0, 1)


def horn(seed):
    r = np.random.default_rng(seed)
    d = 4.2
    y = np.zeros(int(d * SR))
    at(y, horn_note(146.8, 1.2, r) * 0.8, 0.0)                                                 # D
    at(y, horn_note(220.0, 2.4, r), 1.25)                                                      # up to A, held
    at(y, horn_note(110.0, 2.4, r) * 0.35, 1.25)                                               # a second horn under it
    return finish(y, MOOR, peak=0.9, out=0.8)


def hoof(r, k):
    """One hoof on the ground: a low thud and a dull knock."""
    d = 0.22
    t = t_(d)
    y = np.sin(2 * np.pi * r.uniform(70, 90) * t) * np.exp(-22 * t) + band(noise(d, r, 1), 200, 1400) * np.exp(-45 * t) * 0.6
    return y * k


def gallop(seed):
    r = np.random.default_rng(seed)
    d = 0.75
    y = np.zeros(int(d * SR))
    for s, k in ((0.0, 0.8), (0.09, 0.7), (0.19, 1.0), (0.42, 0.75)):                         # da-da-DUM ... da
        at(y, hoof(r, k), max(0.0, s + r.uniform(-0.01, 0.01)))
    t = t_(d)
    y += band(noise(d, r, 1), 300, 1800) * (0.5 + 0.5 * np.sin(2 * np.pi * 1.3 * t)) * 0.12    # a cold wind through it
    return finish(y, SMALL, out=0.2)


def whinny(seed):
    r = np.random.default_rng(seed)
    d = 1.5
    y = glide_voice(r.uniform(820, 900), 420, d, r, ((750, 160), (1300, 200), (2900, 300)), vib=11, att=0.05, rel=0.5, rough=0.012)
    t = t_(d)
    y = y * (0.65 + 0.35 * np.sin(2 * np.pi * 9 * t))                                         # the whinny's shudder
    y += band(noise(d, r, 0), 1500, 6000) * env(d, 0.05, 0.6) * 0.1                            # breath
    hollow = np.concatenate([np.zeros(int(0.03 * SR)), y])[: len(y)] * 0.5                    # a ghostly double, just behind
    return finish(y + hollow, MOOR, out=0.5)


# ---------------------------------------------------------------- the coffin
def clang(f, d, r, k=1.0):
    t = t_(d)
    parts = ((1, 1, 6), (2.76, 0.6, 9), (5.4, 0.35, 14), (8.93, 0.2, 20), (1.51, 0.4, 7))
    return sum(np.sin(2 * np.pi * f * m * t + r.uniform(0, 6)) * g * np.exp(-dec * t) for m, g, dec in parts) * np.minimum(1, t * 2000) * k


def chains(d, r, k):
    y = np.zeros(int(d * SR))
    for _ in range(int(d * 35)):
        s = r.uniform(0, d * 0.8)
        at(y, glass_ping(r.uniform(1800, 4200), r.uniform(0.1, 0.3) * np.exp(-s * 3), r), s)
    return y * k


def coffin_slam(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = np.zeros(int(d * SR))
    t = t_(0.6)
    at(y, np.sin(2 * np.pi * (55 + 40 * np.exp(-20 * t)) * t) * np.exp(-6 * t) * 1.3, 0.0)    # the deep thud into the ground
    at(y, band(noise(0.25, r, 1), 80, 2500) * np.exp(-18 * t_(0.25)), 0.0)                   # dirt and impact
    at(y, clang(r.uniform(150, 190), 1.2, r, 0.7), 0.005)                                     # the iron ringing
    at(y, chains(0.8, r, 0.6), 0.03)
    return finish(y, SMALL, peak=0.9, out=0.4)


def coffin_creak(seed):
    r = np.random.default_rng(seed)
    d = 1.3
    t = t_(d)
    f = 180 + 120 * np.sin(np.pi * t / d) + 30 * np.sin(2 * np.pi * 3.1 * t)
    stick = (np.sin(2 * np.pi * 23 * t + 3 * np.sin(2 * np.pi * 7 * t)) > 0.2)                # the hinge sticking and slipping
    ph = 2 * np.pi * np.cumsum(f) / SR
    tone = sum(np.sin(k * ph) / k for k in range(1, 12))
    y = band(tone, 150, 3500) * (0.4 + 0.6 * stick) * env(d, 0.1, 0.3) * 0.7
    y += np.sin(2 * np.pi * 62 * t) * env(d, 0.2, 0.4) * 0.3                                   # the heavy door's groan
    at(y, clang(r.uniform(220, 260), 0.5, r, 0.35), d - 0.35)                                  # it comes to rest
    return finish(y, SMALL, out=0.3)


def wisp(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    t = t_(d)
    y = sweep(d, 300, 2200, r, width=0.6, colour=0) * env(d, 0.4, 0.8) * 0.6                   # a breath rising away
    for f in (r.uniform(400, 460), r.uniform(600, 680)):
        y += glide_voice(f, f * 0.94, d, r, VOWELS[2], vib=4, att=0.5, rel=0.8) * 0.08          # a faint cold choir
    return finish(y, MOOR, out=0.6)


# ---------------------------------------------------------------- the two Heathcliffs (no words: the words are in chat)
SYLLABLES = [((700, 130), (1100, 170), (2500, 230)), ((550, 120), (900, 150), (2400, 220)), ((450, 110), (1700, 180), (2500, 230))]


def gruff(f0, f1, d, r, vowel, rough, k=1.0):
    y = glide_voice(f0, f1, d, r, vowel, vib=r.uniform(4, 6), att=0.02, rel=d * 0.4, rough=rough)
    y += band(noise(d, r, 0), 800, 4000) * env(d, 0.01, d * 0.6) * 0.15                       # the rasp in it
    return y * k


def bark(seed):
    """A short gruff call ("Oi!", "Hah!", "Oy, mate!"): one to three syllables, falling."""
    r = np.random.default_rng(seed)
    n = 1 + seed % 3
    d = 0.25 + 0.2 * n
    y = np.zeros(int((d + 0.3) * SR))
    s = 0.0
    for i in range(n):
        dd = r.uniform(0.14, 0.26) if i < n - 1 else r.uniform(0.25, 0.4)
        f = r.uniform(150, 175) * (1.12 if i == 0 else 1.0)
        at(y, gruff(f, f * r.uniform(0.75, 0.9), dd, r, SYLLABLES[r.integers(3)], 0.02), s)
        s += dd + r.uniform(0.02, 0.06)
    return finish(y, SMALL, out=0.15)


def hurt(seed):
    r = np.random.default_rng(seed)
    d = 0.35
    y = gruff(r.uniform(130, 150), 105, d, r, ((400, 100), (800, 150), (2300, 220)), 0.04)
    return finish(y, SMALL, out=0.1)


def erlking(seed):
    """The Erlking: lower, hoarser, slower, an octave-down ghost under his voice and the moor behind him."""
    r = np.random.default_rng(seed)
    n = 1 + seed % 3
    d = 0.4 + 0.3 * n
    y = np.zeros(int((d + 0.6) * SR))
    s = 0.0
    for i in range(n):
        dd = r.uniform(0.25, 0.4) if i < n - 1 else r.uniform(0.45, 0.65)
        f = r.uniform(100, 115)
        v = SYLLABLES[r.integers(3)]
        at(y, gruff(f, f * r.uniform(0.7, 0.85), dd, r, v, 0.05), s)
        at(y, glide_voice(f / 2, f / 2 * 0.8, dd, r, v, vib=3, att=0.05, rel=dd * 0.5) * 0.45, s + 0.02)   # the ghost beneath
        s += dd + r.uniform(0.04, 0.1)
    return finish(y, MOOR, out=0.4)


SOUNDS = {
    "identity": {"shatter": (shatter, 2), "open": (pane, 1)},
    "wild_hunt": {"horn": (horn, 1), "gallop": (gallop, 3), "whinny": (whinny, 2), "coffin_slam": (coffin_slam, 3),
                  "coffin_creak": (coffin_creak, 2), "wisp": (wisp, 3)},
    "heathcliff": {"bark": (bark, 6), "hurt": (hurt, 2)},
    "erlking": {"bark": (erlking, 6)},
}
SUBTITLES = {
    'identity.shatter': 'A mirror shatters', 'identity.open': 'Glass shimmers',
    'wild_hunt.horn': 'The Wild Hunt’s horn sounds', 'wild_hunt.gallop': 'Ghostly hooves', 'wild_hunt.whinny': 'Dullahan whinnies',
    'wild_hunt.coffin_slam': 'The coffin slams down', 'wild_hunt.coffin_creak': 'The coffin creaks', 'wild_hunt.wisp': 'A ghost stirs',
    'heathcliff.bark': 'Heathcliff shouts', 'heathcliff.hurt': 'Heathcliff grunts', 'erlking.bark': 'The Erlking speaks',
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(4100 + 37 * v + sum(map(ord, name)) if folder not in ("heathcliff", "erlking") else 4100 + v)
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
