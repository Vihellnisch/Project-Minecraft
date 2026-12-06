"""Faust's Mirror terminal's sounds, synthesized: glass and gold. Ticks and clicks for the buttons, a shimmer when it opens,
Threads whipping and a heavy slam for an uptie, the mirror shattering and a card turning for an extract.

    python tools/gen_mirror_sounds.py   (from the project folder)

  mirror.open          the terminal wakes: a glassy shimmer rising    mirror.hover        a tiny glass tick
  mirror.click         a firm click                                    mirror.tab          a page sliding over
  mirror.crack         glass cracking                                  mirror.thread_whip  a taut Thread whipping in
  mirror.uptie_slam    the numeral slams down: a deep blow, a clang    mirror.uptie_banner a seal stamping down
  mirror.extract_shatter  the mirror bursting into shards             mirror.card         a card flicked over
  mirror.chain_bind    an iron chain snapping taut                     mirror.chain_strain chains groaning, heating
  mirror.lock          a heavy padlock clamping shut                   mirror.chain_break  the lock bursts, chains fly apart
"""
import json
import os

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, bell, SR
from gen_scorched_sounds import sweep, crackle, env
from gen_toad_sounds import tine, thump, pad, finish, ROOM

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
HALL = ((0.04, 0.36), (0.09, 0.27), (0.16, 0.2), (0.26, 0.14), (0.4, 0.09), (0.6, 0.05))


def tick(d, r, lo=2500, hi=9000, k=1.0):
    """A short bright transient."""
    t = t_(d)
    return band(noise(d, r, 0), lo, hi) * np.exp(-90 * t) * env(d, 0.0005, d * 0.5) * k


def string(f, d, r, k=1.0, decay=4.0):
    """A plucked taut string: a bright saw-ish tone settling, a little bend."""
    t = t_(d)
    ph = 2 * np.pi * np.cumsum(f * (1 + 0.03 * np.exp(-12 * t))) / SR
    y = sum(np.sin(ph * h) / h * np.exp(-decay * h ** 0.5 * t) for h in range(1, 9))
    return band(y, 80, 7000) * env(d, 0.002, d * 0.4) * k


def shards(d, r, n, lo=2500, hi=7000, spread=1.0, k=1.0):
    """Glass tinkling down: little high bells at random."""
    y = np.zeros(len(t_(d)))
    for _ in range(n):
        at_s = r.uniform(0, d * 0.7 * spread) ** 1.4 / (d * 0.7 * spread) ** 0.4
        ln = r.uniform(0.08, 0.3)
        if at_s + ln >= d:
            continue
        at(y, tine(r.uniform(lo, hi), ln, r.uniform(0.15, 0.5), decay=r.uniform(8, 18)), at_s)
    return y * k


# ---------------------------------------------------------------- the terminal
def s_open(seed):
    r = np.random.default_rng(seed)
    d = 1.1
    y = sweep(d, 220, 1600, r, width=0.6, colour=1) * env(d, 0.25, 0.6) * 0.25
    for i, f in enumerate((1318, 1661, 1975, 2637, 3322)):
        at(y, tine(f * r.uniform(0.995, 1.005), 0.7, 0.3, decay=4), 0.05 + i * 0.07)
    t = t_(d)
    y += np.sin(2 * np.pi * 110 * t) * 0.08 * env(d, 0.3, 0.5)
    return finish(y, HALL, 0.75, 0.3)


def s_hover(seed):
    r = np.random.default_rng(seed)
    d = 0.09
    y = tick(d, r, 4000, 10000, 0.5) + tine(3600 * r.uniform(0.97, 1.03), d, 0.4, decay=40)
    return fade(norm(y, 0.45), 0.03)


def s_click(seed):
    r = np.random.default_rng(seed)
    d = 0.3
    y = tick(d, r, 1200, 6000, 1.0) + thump(d, 140, 0.7, 30) + pad(tine(1900, 0.22, 0.35, decay=14), d)
    return finish(y, ROOM, 0.7, 0.08)


def s_tab(seed):
    r = np.random.default_rng(seed)
    d = 0.22
    y = sweep(d, 900, 3600, r, width=0.5, colour=0) * env(d, 0.02, 0.15) * 0.6
    at(y, tick(0.05, r, 2000, 7000, 0.6), 0.12)
    return finish(y, ROOM, 0.6, 0.06)


def s_crack(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    t = t_(d)
    y = crackle(d, r, rate=90, lo=2500, hi=10000, grow=-0.8) * 0.8
    y += band(noise(d, r, 0), 2000, 9000) * np.exp(-14 * t) * 0.35
    y += tick(d, r, 1500, 8000, 1.0)
    y += tine(4400, d, 0.2, decay=10)
    return finish(y * env(d, 0.001, 0.2), ROOM, 0.75, 0.1)


def s_thread_whip(seed):
    r = np.random.default_rng(seed)
    d = 0.75
    y = sweep(d, 300, 5000, r, width=0.35, colour=0, curve=2.0) * env(d, 0.1, 0.45) * 0.7
    at(y, string(196 * r.uniform(0.98, 1.02), 0.6, r, 0.6, 3), 0.12)
    at(y, string(294 * r.uniform(0.98, 1.02), 0.55, r, 0.4, 3.5), 0.16)
    at(y, tick(0.06, r, 1500, 7000, 0.8), 0.12)
    return finish(y, HALL, 0.8, 0.2)


def s_uptie_slam(seed):
    r = np.random.default_rng(seed)
    d = 2.4
    t = t_(d)
    y = thump(d, 42, 1.4, 2.6)                                                    # the blow
    y += band(noise(d, r, 1), 40, 600) * np.exp(-7 * t) * env(d, 0.001, 1.0) * 0.9
    y += tick(d, r, 800, 9000, 1.4)
    for f, k in ((392, 0.5), (1046, 0.32), (2311, 0.18), (3530, 0.1)):            # a gold clang, unevenly tuned
        y += tine(f, d, k, decay=1.3)
    y += crackle(d, r, rate=60, lo=3000, hi=10000, grow=-1) * np.exp(-3 * t) * 0.3
    y += shards(d, r, 26, 2800, 7500, 0.6, 0.6)                                   # glass falling
    y += sweep(d, 3000, 200, r, width=0.6, colour=1) * env(d, 0.01, 1.6) * 0.18   # the air pushed out
    return finish(y * env(d, 0.001, 0.8), HALL, 0.92, 0.6)


def s_uptie_banner(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    t = t_(d)
    y = thump(d, 75, 1.0, 9)
    y += band(noise(d, r, 0), 200, 5000) * np.exp(-30 * t) * env(d, 0.001, 0.4) * 0.8
    y += tick(d, r, 1000, 8000, 0.9)
    for f, k in ((523, 0.25), (784, 0.18), (1568, 0.1)):
        y += tine(f, d, k, decay=3)
    return finish(y, HALL, 0.85, 0.3)


def s_extract_shatter(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    t = t_(d)
    y = tick(d, r, 800, 10000, 1.4) + thump(d, 70, 0.8, 8)
    y += band(noise(d, r, 0), 1500, 11000) * np.exp(-9 * t) * env(d, 0.001, 0.8) * 0.7
    y += crackle(d, r, rate=140, lo=2500, hi=11000, grow=-0.95) * np.exp(-2.5 * t) * 0.5
    y += shards(d, r, 60, 2400, 8000, 1.0, 0.9)
    return finish(y * env(d, 0.001, 0.6), HALL, 0.9, 0.5)


def s_card(seed):
    r = np.random.default_rng(seed)
    d = 0.4
    y = sweep(d, 600, 3000, r, width=0.5, colour=1) * env(d, 0.05, 0.25) * 0.7
    at(y, band(noise(0.05, r, 0), 2000, 7000) * env(0.05, 0.002, 0.04) * 0.6, 0.18)
    return finish(y, ROOM, 0.65, 0.1)


def clank(d, r, f=900, k=1.0):
    """Iron on iron: a hard tick and a short, unevenly tuned ring."""
    t = t_(d)
    y = tick(d, r, 600, 7000, 1.2) + band(noise(d, r, 0), 400, 3000) * np.exp(-60 * t) * 0.5
    for m, a in ((1.0, 0.5), (2.76, 0.3), (5.4, 0.15)):
        y += tine(f * m * r.uniform(0.98, 1.02), d, a, decay=9)
    return y * env(d, 0.0005, d * 0.3) * k


def rattle(d, r, n=12, k=1.0):
    """Links rattling: little clanks scattered, thinning out."""
    y = np.zeros(len(t_(d)))
    for i in range(n):
        at_s = (i / n) ** 1.6 * d * 0.8
        if at_s + 0.12 >= d:
            break
        at(y, clank(0.12, r, r.uniform(1200, 2600), r.uniform(0.2, 0.5) * (1 - i / n * 0.6)), at_s)
    return y * k


def s_chain_bind(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    y = sweep(d, 2500, 400, r, width=0.4, colour=1) * env(d, 0.01, 0.1) * 0.15
    y += pad(np.zeros(1), d)
    at(y, clank(0.5, r, 820, 1.0) + pad(thump(0.5, 90, 0.6, 18), 0.5), 0.04)
    at(y, rattle(0.6, r, 8, 0.6), 0.08)
    return finish(y, ROOM, 0.8, 0.15)


def s_chain_strain(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    t = t_(d)
    groan = np.sin(2 * np.pi * np.cumsum(70 + 40 * t / d + 6 * np.sin(2 * np.pi * 7 * t)) / SR)
    y = band(groan + 0.4 * noise(d, r, 1), 60, 900) * env(d, 0.4, 0.15) * 0.6
    y += rattle(d, r, 16, 0.5) * np.linspace(0.3, 1, len(t))
    y += sweep(d, 300, 2400, r, width=0.5, colour=1) * env(d, 0.6, 0.1) * 0.2
    return finish(y, HALL, 0.75, 0.15)


def s_lock(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = thump(d, 65, 1.2, 10) + clank(d, r, 520, 0.9)
    at(y, clank(0.3, r, 1400, 0.5), 0.07)
    return finish(y, HALL, 0.85, 0.3)


def s_chain_break(seed):
    r = np.random.default_rng(seed)
    d = 2.0
    t = t_(d)
    y = thump(d, 50, 1.3, 4) + clank(d, r, 640, 1.2)
    y += band(noise(d, r, 0), 800, 9000) * np.exp(-12 * t) * env(d, 0.001, 0.6) * 0.6
    y += rattle(d, r, 30, 0.9)
    y += sweep(d, 3500, 250, r, width=0.6, colour=1) * env(d, 0.01, 1.4) * 0.2
    return finish(y * env(d, 0.001, 0.6), HALL, 0.92, 0.5)


SOUNDS = {
    "mirror": {
        "open": (s_open, 1), "hover": (s_hover, 3), "click": (s_click, 2), "tab": (s_tab, 2), "crack": (s_crack, 3),
        "thread_whip": (s_thread_whip, 2), "uptie_slam": (s_uptie_slam, 1), "uptie_banner": (s_uptie_banner, 1),
        "extract_shatter": (s_extract_shatter, 1), "card": (s_card, 2),
        "chain_bind": (s_chain_bind, 3), "chain_strain": (s_chain_strain, 1), "lock": (s_lock, 1), "chain_break": (s_chain_break, 1),
    },
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(7100 + 41 * v + sum(map(ord, name)))
                sf.write(os.path.join(A, "sounds", folder, f"{name}{v + 1}.ogg"), y.astype(np.float32), SR, format="OGG", subtype="VORBIS")
                entry["sounds"].append({"name": f"{NS}:{folder}/{name}{v + 1}"})
                hi = band(y, 9000, SR / 2 - 1)
                print(f"{folder}.{name}{v + 1}: {len(y) / SR:.2f}s peak {np.max(np.abs(y)):.2f} high-band peak {np.max(np.abs(hi)):.3f}")
            data[f"{folder}.{name}"] = entry
    json.dump(data, open(sp, "w", encoding="utf8"), indent=2)


if __name__ == "__main__":
    main()
