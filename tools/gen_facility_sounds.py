"""The facility PC's and the Enkephalin tap's sounds, synthesized: an old CRT workstation booting, its keys, LC-OS's blips,
and Enkephalin poured and overdosed on.

    python tools/gen_facility_sounds.py   (from the project folder)

  pc.boot        the PC switched on: the CRT's thump and whine, the drive spinning up, a two-note chime
  pc.key         a chunky mechanical key (clicks on the screen)
  pc.open        LC-OS opening a window: a short square-wave blip up
  pc.buy         an upgrade installed: an ascending three-note arpeggio and a soft confirm tone
  pc.deny        refused: a low double buzz
  pc.recall      Emergency Recall: a rising electric whoosh into a zap
  tap.pour       Enkephalin poured: a valve squeak, a thick glugging pour into glass, a drip
  enkephalin.heartbeat  a heavy, slow heartbeat, muffled (Intoxication, the overdose)
"""
import json
import os

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, bell, SR
from gen_scorched_sounds import sweep, env

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
ROOM = ((0.017, 0.25), (0.035, 0.16), (0.06, 0.09), (0.09, 0.04))


def finish(y, taps=ROOM, peak=0.8, out=0.08):
    return fade(norm(verb(y, taps), peak), out)


def square(f, d, duty=0.5):
    t = t_(d)
    return np.where((t * f) % 1 < duty, 1.0, -1.0)


def boot(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    y = np.zeros(int(d * SR))
    t = t_(0.25)
    at(y, np.sin(2 * np.pi * 55 * t) * np.exp(-14 * t) * 1.0 + band(noise(0.25, r, 2), 40, 400) * np.exp(-18 * t) * 0.6, 0.0)   # the relay's thump
    tt = t_(d)
    whine = np.sin(2 * np.pi * 15734 / 2 * tt) * 0.02 * np.minimum(1, tt * 3)                       # the CRT's flyback, faint
    y += whine
    spin = t_(1.3)
    fr = 60 + 140 * (1 - np.exp(-2.5 * spin))
    ph = 2 * np.pi * np.cumsum(fr) / SR
    at(y, (np.sin(ph) * 0.25 + band(noise(1.3, r, 1), 300, 2500) * 0.12) * env(1.3, 0.3, 0.4), 0.15)    # the drive spinning up
    for i in range(6):
        at(y, band(noise(0.03, r, 0), 1500, 6000) * np.exp(-90 * t_(0.03)) * 0.25, 0.4 + i * 0.11 + r.uniform(0, 0.04))   # its head seeking
    for i, f in enumerate((784, 1175)):
        at(y, bell(f, 0.9, k=0.5, decay=3.5), 1.2 + i * 0.18)                                            # the chime
    return finish(y, out=0.3)


def key(seed):
    r = np.random.default_rng(seed)
    d = 0.12
    t = t_(d)
    y = band(noise(d, r, 0), 1800, 9000) * np.exp(-120 * t) * 0.8
    y += np.sin(2 * np.pi * r.uniform(380, 460) * t) * np.exp(-60 * t) * 0.5                             # the key's body
    at(y, band(noise(0.04, r, 0), 2500, 8000) * np.exp(-150 * t_(0.04)) * 0.4, 0.045)                    # it bottoms out
    return finish(y, out=0.02)


def blip(seed):
    d = 0.16
    y = np.zeros(int(d * SR))
    for i, f in enumerate((660, 990)):
        s = square(f, 0.06, 0.35) * env(0.06, 0.003, 0.02) * 0.4
        at(y, s, i * 0.06)
    return finish(band(y, 150, 7000), out=0.03)


def buy(seed):
    d = 0.9
    y = np.zeros(int(d * SR))
    for i, f in enumerate((523, 659, 784, 1047)):
        s = square(f, 0.09, 0.25) * env(0.09, 0.003, 0.04) * 0.3
        at(y, s, i * 0.075)
    at(y, bell(1568, 0.6, k=0.4, decay=4.5), 0.3)
    return finish(band(y, 150, 8000), out=0.2)


def deny(seed):
    d = 0.4
    y = np.zeros(int(d * SR))
    for i in range(2):
        s = (square(140, 0.13, 0.5) * 0.5 + square(147, 0.13, 0.5) * 0.4) * env(0.13, 0.004, 0.03)
        at(y, s, i * 0.17)
    return finish(band(y, 80, 3000), out=0.05)


def recall(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = sweep(d, 300, 6000, r, width=0.3, colour=1, curve=2.0) * env(d, 0.9, 0.3) * 0.6
    tt = t_(d)
    fr = 120 + 900 * (tt / d) ** 2
    y += np.sin(2 * np.pi * np.cumsum(fr) / SR) * env(d, 0.8, 0.3) * 0.25
    zap = band(noise(0.35, r, 0), 800, 12000) * np.exp(-12 * t_(0.35)) * (1 + 0.6 * np.sin(2 * np.pi * 60 * t_(0.35)))
    at(y, zap * 0.9, 1.0)
    return finish(y, out=0.2)


def pour(seed):
    r = np.random.default_rng(seed)
    d = 1.5
    y = np.zeros(int(d * SR))
    sq = t_(0.18)
    at(y, np.sin(2 * np.pi * np.cumsum(900 + 500 * np.sin(2 * np.pi * 7 * sq)) / SR) * np.exp(-10 * sq) * 0.15, 0.0)   # the valve
    flow = band(noise(1.0, r, 1), 300, 3000) * env(1.0, 0.08, 0.25) * 0.35                                      # the stream
    at(y, flow, 0.15)
    for i in range(9):                                                                                           # thick glugs, rising as it fills
        s = 0.2 + i * 0.1 + r.uniform(-0.02, 0.02)
        g = t_(0.08)
        f = 180 + i * 35 + r.uniform(-15, 15)
        at(y, np.sin(2 * np.pi * np.cumsum(f * (1 + 1.6 * g / 0.08)) / SR) * np.exp(-30 * g) * 0.5, s)
    dt = t_(0.12)
    at(y, np.sin(2 * np.pi * np.cumsum(1300 + 1800 * dt / 0.12) / SR) * np.exp(-35 * dt) * 0.35, 1.3)          # a last drip
    return finish(y, out=0.1)


def heartbeat(seed):
    d = 1.1
    y = np.zeros(int(d * SR))
    for s, k in ((0.0, 1.0), (0.24, 0.7)):
        t = t_(0.25)
        f = 48 * (1 + 0.6 * np.exp(-30 * t))
        at(y, np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-14 * t) * k, s)
    return fade(norm(band(y, 20, 400), 0.9), 0.1)


SOUNDS = {
    "pc": {"boot": (boot, 1), "key": (key, 4), "open": (blip, 1), "buy": (buy, 1), "deny": (deny, 1), "recall": (recall, 1)},
    "tap": {"pour": (pour, 2)},
    "enkephalin": {"heartbeat": (heartbeat, 1)},
}
SUBTITLES = {
    'pc.boot': 'A computer boots', 'pc.key': 'Keys click', 'pc.open': 'LC-OS blips', 'pc.buy': 'Upgrade installed',
    'pc.deny': 'LC-OS buzzes', 'pc.recall': 'Emergency Recall', 'tap.pour': 'Enkephalin pours', 'enkephalin.heartbeat': 'Heart pounds',
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(5200 + 37 * v + sum(map(ord, name)))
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
