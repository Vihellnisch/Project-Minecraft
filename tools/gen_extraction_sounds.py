"""The Extraction machine's sounds, synthesized (no game audio is shipped).

    python tools/gen_extraction_sounds.py

Writes sounds/extract/*.ogg and their sounds.json entries (extract.*):
  hatch  the input hatch: a shutter rattling up, a clank as it locks
  pump   one stroke of the PE pump: a hydraulic push and a gurgle of liquid
  hum    the chamber running: a rising electric hum with a shimmer (played every 2 s)
  hiss   done: steam venting as the glass slides open, and a bright chime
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


def norm(x, peak=0.9):
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def hatch(seed):
    r = np.random.default_rng(seed)
    t = t_(0.9)
    rattle = highpass(r.normal(0, 1, len(t)), 0.3) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 38 * t))) * np.where(t < 0.55, 1, 0) * 0.35
    clank_t = t - 0.58
    clank = (np.sin(2 * np.pi * 320 * clank_t) * 0.6 + np.sin(2 * np.pi * 1130 * clank_t) * 0.3 + highpass(r.normal(0, 1, len(t)), 0.4) * 0.5) \
        * np.exp(-np.maximum(clank_t, 0) * 30) * (clank_t > 0)
    return norm(rattle + clank, 0.75)


def pump(seed):
    r = np.random.default_rng(seed)
    t = t_(0.45)
    push = lowpass(r.normal(0, 1, len(t)), 0.05) * np.exp(-t * 8) * 3
    thunk = np.sin(2 * np.pi * (110 - 50 * t) * t) * np.exp(-t * 16)
    gurgle = sum(np.sin(2 * np.pi * f * t + r.uniform(0, 6)) * np.exp(-((t - c) ** 2) / 0.0008)
                 for f, c in ((620, 0.12), (880, 0.18), (540, 0.25), (760, 0.31)))
    return norm(push + thunk + gurgle * 0.25, 0.7)


def hum(seed):
    t = t_(2.1)
    base = 60
    f = base + 8 * t
    ph = np.cumsum(f) / SR
    tone = np.sin(2 * np.pi * ph) + 0.5 * np.sin(4 * np.pi * ph) + 0.25 * np.sin(6 * np.pi * ph) + 0.12 * np.sin(10 * np.pi * ph)
    shimmer = sum(np.sin(2 * np.pi * fr * t) * a for fr, a in ((1320, 0.05), (1980, 0.035), (2640, 0.02))) * (0.6 + 0.4 * np.sin(2 * np.pi * 3 * t))
    env = np.minimum(1, t * 6) * np.minimum(1, (2.1 - t) * 6)
    return norm((tone * 0.6 + shimmer) * env, 0.55)


def hiss(seed):
    r = np.random.default_rng(seed)
    t = t_(2.0)
    steam = highpass(r.normal(0, 1, len(t)), 0.35) * np.minimum(1, t * 30) * np.exp(-t * 1.6)
    slide = lowpass(r.normal(0, 1, len(t)), 0.08) * np.where(t < 0.5, 1, np.exp(-(t - 0.5) * 12)) * 1.5
    ct = t - 0.35
    chime = sum(np.sin(2 * np.pi * f * ct) * a for f, a in ((1046, 0.5), (1568, 0.3), (2093, 0.2))) * np.exp(-np.maximum(ct, 0) * 2.5) * (ct > 0)
    return norm(steam * 0.6 + slide * 0.4 + chime * 0.7, 0.85)


SOUNDS = {"hatch": (hatch, 1), "pump": (pump, 2), "hum": (hum, 1), "hiss": (hiss, 1)}


def main():
    out = os.path.join(A, "sounds", "extract")
    os.makedirs(out, exist_ok=True)
    sp = os.path.join(A, "sounds.json")
    sounds = json.load(open(sp, encoding="utf8"), object_pairs_hook=collections.OrderedDict)
    for name, (fn, k) in SOUNDS.items():
        for i in range(k):
            sf.write(os.path.join(out, f"{name}{i + 1}.ogg"), fn(500 + i).astype(np.float32), SR, format="OGG", subtype="VORBIS")
        sounds[f"extract.{name}"] = {"subtitle": f"subtitles.{NS}.extract.{name}",
                                     "sounds": [{"name": f"{NS}:extract/{name}{i + 1}"} for i in range(k)]}
    with open(sp, "w", encoding="utf8") as f:
        json.dump(sounds, f, indent=2)
        f.write("\n")
    print("ok", list(SOUNDS))


if __name__ == "__main__":
    main()
