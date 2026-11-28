"""The tool abnormalities' sounds, synthesized (no game audio is shipped). Old Faith and Promise is a glass-and-marble orb:
it rings, rattles as it shakes, chimes gold or drops hollow into silence. The Backward Clock is brass clockwork in a mahogany
box: a ratchet wound, ticking, and time run backwards.

    python tools/gen_tool_sounds.py   (from the project folder)

  old_faith.ring     the orb's clear marble ring (an item given, taken back)   old_faith.start    a small orb dropped in, swallowed
  old_faith.rattle   one shake of the orb, glassy, a marble rolling inside     old_faith.success  faith rewarded: a bright gold chime rising
  old_faith.failure  betrayal: a hollow drop, the ring choked off into silence
  backward_clock.wind    the key wound: a ratchet clicking faster, gears turning   backward_clock.rewind  a tick-tock run backwards and a deep sweep down
  backward_clock.refuse  a few dull ticks and a clunk: it won't turn
"""
import json
import os

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, bell, bloop, SR
from gen_scorched_sounds import sweep, env

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
ROOM = ((0.023, 0.4), (0.051, 0.3), (0.089, 0.22), (0.14, 0.15), (0.21, 0.09), (0.33, 0.05))   # a small bare containment unit


def glass_tone(f, d, k=1.0, decay=1.5):
    """A rubbed-glass ring: a pure tone with a slightly sharp upper partial and a slow shimmer."""
    t = t_(d)
    sh = 1 + 0.004 * np.sin(2 * np.pi * 5.5 * t)
    y = np.sin(2 * np.pi * f * sh * t) + 0.35 * np.sin(2 * np.pi * f * 2.76 * t) * np.exp(-2 * t) + 0.18 * np.sin(2 * np.pi * f * 5.4 * t) * np.exp(-5 * t)
    return y * np.minimum(1, t * 300) * np.exp(-decay * t) * k


def roll(d, r, k=1.0):
    """A marble rolling round inside glass: soft rumble and tiny ticks."""
    t = t_(d)
    y = band(noise(d, r, 1), 400, 2500) * (0.5 + 0.5 * np.sin(2 * np.pi * 7 * t)) * 0.4
    for _ in range(int(d * 30)):
        at(y, bell(r.uniform(2500, 5000), 0.05, k=r.uniform(0.1, 0.3), decay=60), r.uniform(0, d))
    return y * k


def tick(f=1800, k=1.0, wood=0.6):
    """One clockwork tick: a bright brass click over a hollow knock of the box."""
    d = 0.12
    t = t_(d)
    y = bell(f, d, k=0.8, decay=70) + np.sin(2 * np.pi * 320 * t) * np.exp(-60 * t) * wood
    return y * k


def finish(y, taps=ROOM, peak=0.85, out=0.2):
    return fade(norm(verb(y, taps), peak), out)


# ---------------------------------------------------------------- Old Faith and Promise
def ring(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    f = r.uniform(620, 700)
    y = glass_tone(f, d, 1.0, 1.8) + glass_tone(f * 1.5, d, 0.4, 2.6) + glass_tone(f * 2.01, d, 0.25, 3.5)
    return finish(y, out=0.5)


def start(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = np.zeros(int(d * SR))
    at(y, bloop(900, 300, 0.25, 0.6), 0.0)                                                    # the small orb drops in
    at(y, glass_tone(r.uniform(440, 480), 1.3, 0.9, 2.2), 0.18)                               # the big one takes it with a ring
    at(y, roll(1.0, r, 0.8), 0.2)
    return finish(y, out=0.5)


def rattle(seed):
    r = np.random.default_rng(seed)
    d = 0.45
    y = roll(d, r, 1.2) * env(d, 0.01, 0.2)
    at(y, glass_tone(r.uniform(700, 900), 0.4, 0.5, 8), 0.0)
    for _ in range(3):
        at(y, bell(r.uniform(1500, 2600), 0.15, k=0.5, decay=30), r.uniform(0, 0.25))      # the marble knocking the glass
    return finish(y, out=0.1)


def success(seed):
    r = np.random.default_rng(seed)
    d = 3.0
    y = np.zeros(int(d * SR))
    for i, semis in enumerate((0, 4, 7, 12, 16)):                                            # a major arpeggio, rising
        f = 523.25 * 2 ** (semis / 12)
        at(y, bell(f, d - i * 0.09, k=0.8, decay=1.6), i * 0.09)
        at(y, glass_tone(f * 2, d - i * 0.09, 0.25, 1.4), i * 0.09)
    t = t_(d)
    y += band(noise(d, r, 0), 6000, 12000) * env(d, 0.3, 2.0) * 0.08                          # sparkle
    return finish(y, out=0.9)


def failure(seed):
    r = np.random.default_rng(seed)
    d = 3.2
    t = t_(d)
    choke = np.where(t < 0.35, 1.0, np.exp(-30 * (t - 0.35)))
    y = glass_tone(r.uniform(460, 500), d, 1.0, 1.0) * choke                                  # the ring, choked off
    y += np.sin(2 * np.pi * (70 * np.exp(-0.5 * t)) * t) * np.exp(-1.5 * t) * env(d, 0.3, 1.5) * 0.9   # a hollow drop
    y += band(noise(d, r, 2), 40, 300) * np.exp(-2.5 * np.maximum(0, t - 0.3)) * (t > 0.3) * 0.5      # air going out of it
    return finish(y, out=1.2)


# ---------------------------------------------------------------- the Backward Clock
def wind(seed):
    r = np.random.default_rng(seed)
    d = 2.1
    y = np.zeros(int(d * SR))
    s = 0.0
    gap = 0.16
    while s < 1.9:                                                                             # the ratchet, faster and faster
        at(y, tick(r.uniform(2600, 3200), 0.9, 0.3), s)
        s += gap
        gap = max(0.045, gap * 0.9)
    t = t_(d)
    y += band(noise(d, r, 1), 200, 1200) * env(d, 0.2, 0.4) * 0.15                             # gears turning in the box
    y += np.sin(2 * np.pi * (60 + 30 * t / d) * t) * env(d, 0.3, 0.4) * 0.15                   # the spring tightening
    return finish(y, out=0.2)


def rewind(seed):
    r = np.random.default_rng(seed)
    d = 4.5
    y = np.zeros(int(d * SR))
    for i in range(16):                                                                        # tock-tick, reversed: swelling in, cut off
        s = 0.25 + i * 0.25 * (1 - i / 40)
        c = tick(1500 if i % 2 else 1100, 1.0)[::-1]
        at(y, c * 0.8, s)
    t = t_(d)
    y += sweep(d, 3000, 120, r, width=0.5, colour=2) * env(d, 0.6, 1.0) * 0.6                  # the rewind: everything rushing back
    y += np.sin(2 * np.pi * (160 * np.exp(-0.6 * t)) * t) * env(d, 1.2, 1.5) * 0.35            # a deep pitch falling
    y[: int(0.6 * SR)] *= np.linspace(0, 1, int(0.6 * SR)) ** 2                                # reversed: it swells in
    return finish(y, peak=0.9, out=1.0)


def refuse(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    y = np.zeros(int(d * SR))
    for i in range(3):
        at(y, tick(r.uniform(1200, 1400), 0.6, 0.8), i * 0.13)
    t = t_(0.4)
    at(y, (np.sin(2 * np.pi * 110 * t) + 0.5 * np.sin(2 * np.pi * 230 * t)) * np.exp(-14 * t) * 0.9, 0.42)   # a clunk: it won't go
    return finish(y, out=0.2)


SOUNDS = {
    "old_faith": {"ring": (ring, 2), "start": (start, 1), "rattle": (rattle, 3), "success": (success, 1), "failure": (failure, 1)},
    "backward_clock": {"wind": (wind, 1), "rewind": (rewind, 1), "refuse": (refuse, 1)},
}
SUBTITLES = {
    'old_faith.ring': 'Old Faith and Promise rings', 'old_faith.start': 'An offering drops into the orb', 'old_faith.rattle': 'The orb shakes',
    'old_faith.success': 'Faith is rewarded', 'old_faith.failure': 'Faith is betrayed',
    'backward_clock.wind': 'The Backward Clock is wound', 'backward_clock.rewind': 'Time runs backward', 'backward_clock.refuse': 'The Backward Clock won’t turn',
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(9700 + 37 * v + sum(map(ord, name)))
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
