"""The Thumb's sounds (Lei Heng, the Soldati, the Capo IIII Identity), synthesized: never the game's audio.

    python tools/gen_thumb_sounds.py   (from the project folder)

  thumb.cut          the dadao through the air: a heavy whoosh and the edge's ring
  thumb.blast        a Tigermark Round going off in the blade: a bang, a burst of flame
  thumb.cylinder     the cylinder turned a notch: ratchet clicks
  thumb.hinge_open / hinge_close   the hilt broken open for a strip; snapped shut and cocked
  thumb.hiss         the exhaust pipes venting                thumb.mang        the gold ring flaring: a rising hum
  thumb.cleave       Tanglecleaver coming down: a roar of a whoosh into a boom
  thumb.lighter      a cigar lit: the flint, the flame        thumb.whistle     a Soldato calling his squad
  thumb.stab         a bayonet going in                       thumb.parry       steel on steel, the counter stance
  thumb.hat_burn     the fedora going up in flame
  thumb.theme        our own Thumb fight loop (Lei Heng's fight): a tango in D minor, tremolo strings and brass
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, SR
from gen_scorched_sounds import sweep, crackle, env
from gen_toad_sounds import tine, thump, finish, ROOM
from gen_mirror_sounds import tick, clank
import gen_middle_sounds as gm

saw = gm.saw
whoosh = gm.whoosh


def bang(d, r, k=1.0, f=55):
    """A propellant charge: a hard crack, a low punch, a ragged tail."""
    t = t_(d)
    y = band(noise(d, r, 0), 600, 9000) * np.exp(-55 * t) * 1.2
    y += band(noise(d, r, 1), 80, 1200) * np.exp(-9 * t) * 0.8
    y += thump(d, f, 1.2, 14)
    y += tick(d, r, 2500, 11000, 0.8)
    return y * k


def flame(d, r, k=1.0):
    """A burst of fire: a roaring rush and embers."""
    return (band(noise(d, r, 1), 150, 3000) * env(d, 0.02, d * 0.7) * 0.7 + crackle(d, r, 90, 2500, 9000) * env(d, 0.01, d * 0.6) * 0.5) * k


def ring(d, r, f, k=1.0, decay=7.0):
    """A blade's edge singing: two near partials beating."""
    return (tine(f, d, 0.5, decay) + tine(f * 1.007, d, 0.4, decay) + tine(f * 2.76, d, 0.15, decay * 1.6)) * k


# ---------------------------------------------------------------- the blade
def s_cut(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    y = whoosh(d, r, 300 + r.uniform(0, 120), 2400, 1.0)
    at(y, ring(0.4, r, 1650 + r.uniform(-120, 120), 0.18), 0.16)
    return finish(y, ROOM, 0.85, 0.12)


def s_blast(seed):
    r = np.random.default_rng(seed)
    d = 1.1
    y = bang(d, r, 1.0, 50 + r.uniform(-6, 6))
    at(y, flame(0.8, r, 0.45), 0.02)
    return finish(y, ROOM, 0.9, 0.3)


def s_cylinder(seed):
    r = np.random.default_rng(seed)
    d = 0.32
    y = np.zeros(len(t_(d)))
    for i, s in enumerate((0, 0.07, 0.15)):
        at(y, clank(0.12, r, 2400 + 300 * i, 0.6 - 0.1 * i), s)
    return finish(y, ROOM, 0.7, 0.06)


def s_hinge_open(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = np.zeros(len(t_(d)))
    at(y, clank(0.3, r, 900, 0.9), 0.0)
    at(y, band(noise(0.25, r, 1), 400, 3000) * env(0.25, 0.02, 0.15) * 0.3, 0.05)    # the hinge sliding
    at(y, clank(0.25, r, 650, 0.7), 0.2)
    at(y, band(noise(0.3, r, 0), 2000, 9000) * env(0.3, 0.01, 0.25) * 0.25, 0.2)       # a puff of spent gas
    return finish(y, ROOM, 0.8, 0.12)


def s_hinge_close(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = np.zeros(len(t_(d)))
    at(y, clank(0.3, r, 700, 1.0), 0.0)
    at(y, thump(0.3, 90, 0.5, 20), 0.0)
    at(y, clank(0.15, r, 2600, 0.5), 0.2)
    at(y, clank(0.15, r, 3100, 0.6), 0.27)                                              # cocked
    return finish(y, ROOM, 0.85, 0.12)


def s_hiss(seed):
    r = np.random.default_rng(seed)
    d = 1.3
    y = sweep(d, 6000, 2500, r, width=0.8, colour=0) * env(d, 0.03, 1.0) * 0.8
    y += band(noise(d, r, 1), 200, 900) * env(d, 0.02, 0.8) * 0.25
    return finish(y, ROOM, 0.7, 0.3)


def s_mang(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    t = t_(d)
    f = 110 * (1 + 1.2 * (t / d) ** 2)
    ph = 2 * np.pi * np.cumsum(f) / SR
    y = (np.sin(ph) + 0.5 * np.sin(2 * ph) + 0.3 * np.sin(3.01 * ph)) * env(d, 0.4, 0.15) * 0.5
    y += sweep(d, 400, 5000, r, width=0.4, colour=1) * env(d, d * 0.8, 0.1) * 0.4
    at(y, ring(0.6, r, 1320, 0.25, 4), d - 0.55)
    return finish(y, ROOM, 0.85, 0.15)


def s_cleave(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    y = np.zeros(len(t_(d)))
    at(y, whoosh(0.5, r, 150, 3000, 1.2, colour=1), 0.0)
    at(y, bang(1.6, r, 1.3, 38), 0.4)
    at(y, flame(1.4, r, 0.5), 0.42)
    at(y, band(noise(1.5, r, 2), 30, 300) * env(1.5, 0.01, 1.3) * 0.9, 0.4)              # the ground giving
    return finish(y, ROOM, 0.92, 0.5)


def s_lighter(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    y = np.zeros(len(t_(d)))
    at(y, clank(0.1, r, 3500, 0.4), 0.0)                                                  # the lid
    at(y, band(noise(0.08, r, 0), 2500, 9000) * np.exp(-50 * t_(0.08)) * 0.8, 0.18)       # the wheel
    at(y, crackle(0.1, r, 300, 3000, 10000) * 0.4, 0.18)
    at(y, band(noise(0.6, r, 1), 200, 2500) * env(0.6, 0.03, 0.45) * 0.35, 0.22)         # the flame catching
    return finish(y, ROOM, 0.7, 0.2)


def s_whistle(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    t = t_(d)
    # two fingers: up, then a falling call
    f = np.where(t < 0.35, 1900 + 900 * (t / 0.35), 2800 - 900 * ((t - 0.35) / 0.65))
    y = np.sin(2 * np.pi * np.cumsum(f) / SR) * env(d, 0.03, 0.25) * 0.6
    y += band(noise(d, r, 0), 2000, 5000) * env(d, 0.03, 0.25) * 0.08
    return finish(y, ROOM, 0.75, 0.2)


def s_stab(seed):
    r = np.random.default_rng(seed)
    d = 0.4
    y = whoosh(0.18, r, 800, 3500, 0.6)
    y = np.concatenate([y, np.zeros(len(t_(d)) - len(y))])
    at(y, gm.smack(0.25, r, 110, 0.9, 300, 3000, 30), 0.12)
    at(y, clank(0.12, r, 2000, 0.3), 0.12)
    return finish(y, ROOM, 0.8, 0.1)


def s_parry(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    y = clank(d, r, 1200 + r.uniform(-100, 100), 1.0)
    y += ring(d, r, 2100 + r.uniform(-150, 150), 0.35, 5)
    y += thump(d, 80, 0.4, 25)
    return finish(y, ROOM, 0.85, 0.3)


def s_hat_burn(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = np.zeros(len(t_(d)))
    at(y, band(noise(0.5, r, 1), 60, 1500) * env(0.5, 0.01, 0.4) * 0.9, 0.0)              # whump
    at(y, flame(1.4, r, 0.8), 0.02)
    at(y, crackle(1.2, r, 40, 2000, 8000, grow=None) * env(1.2, 0.1, 0.8) * 0.4, 0.3)
    return finish(y, ROOM, 0.85, 0.4)


# ---------------------------------------------------------------- the fight's loop
def tremolo(f, d, rate=14, k=1.0):
    """A plucked string picked fast: mandolin-ish."""
    n = len(t_(d))
    y = np.zeros(n)
    step = 1 / rate
    i = 0
    while i * step < d:
        ln = min(step * 1.5, d - i * step)
        tt = t_(ln)
        note = (saw(f, ln) * 0.4 + np.sin(2 * np.pi * f * tt) * 0.6) * np.exp(-18 * tt)
        at(y, band(note, 200, 5000) * (0.8 + 0.2 * (i % 2)), i * step)
        i += 1
    return y * env(d, 0.01, 0.08) * k


def s_theme(seed):
    """112 bpm, D minor, 8 bars: a habanera bass, timpani and a snare, brass swells, a tremolo melody over it. Seamless."""
    r = np.random.default_rng(seed)
    bpm = 112
    beat = 60 / bpm
    bars = 8
    d = bars * 4 * beat
    n = len(t_(d))
    y = np.zeros(n)
    roots = [73.42, 73.42, 58.27, 58.27, 65.41, 65.41, 55.0, 55.0]            # D D Bb Bb C C A A
    chords = {73.42: (293.7, 349.2, 440.0), 58.27: (233.1, 293.7, 349.2), 65.41: (261.6, 329.6, 392.0), 55.0: (220.0, 277.2, 329.6)}
    melody = [  # (bar, beat, length in beats, Hz): our own line
        (0, 0, 1.5, 587.3), (0, 1.5, 0.5, 554.4), (0, 2, 2, 587.3),
        (1, 0, 1, 698.5), (1, 1, 1, 659.3), (1, 2, 1, 587.3), (1, 3, 1, 554.4),
        (2, 0, 1.5, 466.2), (2, 1.5, 0.5, 440.0), (2, 2, 2, 466.2),
        (3, 0, 1, 587.3), (3, 1, 1, 523.3), (3, 2, 2, 466.2),
        (4, 0, 1.5, 523.3), (4, 1.5, 0.5, 493.9), (4, 2, 2, 523.3),
        (5, 0, 1, 659.3), (5, 1, 1, 587.3), (5, 2, 1, 523.3), (5, 3, 1, 466.2),
        (6, 0, 2, 440.0), (6, 2, 1, 554.4), (6, 3, 1, 659.3),
        (7, 0, 3, 587.3), (7, 3, 1, 554.4),
    ]
    kd = 0.6
    timp = lambda f: (np.sin(2 * np.pi * np.cumsum(f * (1 + 0.15 * np.exp(-20 * t_(kd)))) / SR) * np.exp(-5 * t_(kd))
                      + band(noise(kd, r, 1), 80, 600) * np.exp(-30 * t_(kd)) * 0.3)
    snare = band(noise(0.2, r, 0), 1500, 8000) * np.exp(-22 * t_(0.2)) + np.sin(2 * np.pi * 190 * t_(0.2)) * np.exp(-30 * t_(0.2)) * 0.5
    for bar in range(bars):
        root = roots[bar]
        s0 = bar * 4 * beat
        # habanera: 1, the "and" of 2 (dotted), 3, 4
        for b, k in ((0, 1.0), (1.5, 0.7), (2, 0.85), (3, 0.7)):
            ln = beat * 0.9
            note = sum(saw(root * m, ln, dt) for m, dt in ((1, 0), (2, 0.003))) * env(ln, 0.005, 0.2)
            at(y, band(note, 30, 700) * 0.35 * k, s0 + b * beat)
        at(y, timp(root) * 0.7, s0)
        if bar % 2 == 1:
            at(y, timp(root * 1.5) * 0.5, s0 + 2 * beat)
        for b in (1, 3):
            at(y, snare * 0.35, s0 + b * beat)
        if bar == 7:                                                          # a roll into the top
            for i in range(8):
                at(y, snare * (0.12 + 0.03 * i), s0 + 3 * beat + i * beat / 8)
        # brass swell on the chord
        ln = 4 * beat
        br = sum(saw(f, ln, dt) for f in chords[root] for dt in (-0.004, 0.0, 0.005))
        at(y, band(br, 150, 2500) * env(ln, beat * 1.5, beat * 1.2) * 0.045, s0)
    for bar, b, ln, f in melody:
        at(y, tremolo(f, ln * beat, 15, 0.11), (bar * 4 + b) * beat)
    yy = np.concatenate([y, y])
    yy = verb(yy, ((0.05, 0.2), (0.11, 0.13), (0.19, 0.08), (0.3, 0.04)))
    y = yy[n:]
    return norm(y, 0.8)


SOUNDS = {
    "thumb": {
        "cut": (s_cut, 3), "blast": (s_blast, 3), "cylinder": (s_cylinder, 2), "hinge_open": (s_hinge_open, 1), "hinge_close": (s_hinge_close, 1),
        "hiss": (s_hiss, 2), "mang": (s_mang, 1), "cleave": (s_cleave, 1), "lighter": (s_lighter, 1), "whistle": (s_whistle, 1),
        "stab": (s_stab, 2), "parry": (s_parry, 2), "hat_burn": (s_hat_burn, 1), "theme": (s_theme, 1),
    },
}

if __name__ == "__main__":
    gm.SOUNDS = SOUNDS
    gm.STREAM = {"theme"}
    gm.main()
