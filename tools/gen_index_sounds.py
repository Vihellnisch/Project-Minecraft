"""The Index's sounds (Yan, the Proselytes and Proxies, the loom, the Index Messenger Identity), synthesized: never the game's audio.

    python tools/gen_index_sounds.py [name ...]   (from the project folder; names: only those)

  paper and ink   index.page / slip / notice (a Prescript comes) / stamp (obeyed) / grace / blot (failed) / write / tear / knock / unnail
                  take (yours, now theirs) / ash / ink (gone) / bell (the hunt)
  the sword       index.swing / swing_heavy / thrust / guard / parry / dash / letters / cut / cut_quick / slam / shield
  the brand, lock index.brand / brand_burst / chain / chain_snap / lock / unlock
  the great blade index.blade_call / blade_fall / blade_end (the form's last)
  the Proselytes  index.club / the Proxies: esther, hubert, gloria (_swing, _hit), release (the lock off)
  Yan come apart  index.unravel / born / order / repair / hands / fist / claw / palm / hand_hurt / hand_fall / padlock / padlock_open / endure
  the vault       index.stairs / arrive / pendulum / loom (a loop)
  index.theme     our own fight loop for Yan: a pendulum, a typewriter and low strings in E, an order given again and again
"""
import json
import os
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
import soundfile as sf

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_dreaming_sounds import band, noise, at, verb, norm, t_, bloop, SR
from gen_scorched_sounds import sweep, crackle, env
from gen_toad_sounds import thump, finish, ROOM
from gen_mirror_sounds import tick, HALL
from gen_mountain_sounds import glide_voice, VOWELS
from gen_middle_sounds import whoosh, A, NS, FFMPEG
from gen_pinky_sounds import blank, drum, block, cue, paper, cloth, wall, punch, tear, press, weight

VAULT = ((0.07, 0.34), (0.15, 0.27), (0.27, 0.2), (0.44, 0.13), (0.7, 0.08), (1.05, 0.04))     # stone, a long way up


# ---------------------------------------------------------------- what it's all made of
def iron(d, r, f=300, k=1.0, damp=26):
    """Heavy iron struck and held: a knock with uneven, short-lived partials (it never rings on)."""
    t = t_(d)
    y = band(noise(d, r, 0), 250, 5000) * np.exp(-70 * t) * 1.1
    for m, a, dc in ((1, 1, 1), (1.83, 0.7, 1.3), (2.71, 0.6, 1.7), (4.13, 0.4, 2.2), (6.37, 0.25, 3)):
        y += a * 0.6 * np.sin(2 * np.pi * f * m * r.uniform(0.97, 1.03) * t + r.uniform(0, 6)) * np.exp(-damp * dc * t)
    return y * np.minimum(1, t * 2500) * k


def links(d, r, rate=24, k=1.0, size=1.0, thin=0.5):
    """A chain on the move: many small dull knocks, thinning out; size: 1 a sword's, 2 one that holds a hand up."""
    y = blank(d)
    s = 0.0
    while s < d - 0.07:
        at(y, iron(0.07, r, r.uniform(700, 1500) / size, r.uniform(0.25, 0.8) * (1 - thin * s / d), 60 / size), s)
        s += r.exponential(1 / rate)
    return y * k


def key(d, r, k=1.0):
    """A typewriter's key: the lever, the type on the paper, the platen behind it."""
    y = blank(d)
    at(y, tick(0.03, r, 1800, 9000, 0.5), 0)
    at(y, iron(0.09, r, 420 * r.uniform(0.93, 1.07), 0.8, 60) + thump(0.09, 125, 0.9, 40), 0.012)
    return y * k


def nib(d, r, k=1.0):
    """A nib over rough paper: one stroke."""
    t = t_(d)
    y = sweep(d, 2300 * r.uniform(0.8, 1.2), 4200 * r.uniform(0.8, 1.2), r, width=0.4, colour=0) * np.sin(np.pi * t / d) ** 0.7
    return y * (0.55 + 0.45 * np.sign(np.sin(2 * np.pi * r.uniform(60, 95) * t))) * k


def wet(d, r, k=1.0, f=190):
    """Ink: a low swallow of it, and what spatters."""
    y = band(noise(d, r, 1), 90, 1400) * env(d, 0.012, d * 0.8) * np.exp(-6 * t_(d)) * 0.9
    at(y, bloop(f, f * 0.42, min(d, 0.3), 0.9), 0)
    for _ in range(int(5 + 6 * d)):
        at(y, bloop(r.uniform(260, 520), r.uniform(600, 1100), 0.05, r.uniform(0.06, 0.2)), r.uniform(0.03, d * 0.6))
    return y * k


def toll(f, d, r, k=1.0, decay=1.1):
    """An old bell, a low one: two strikes' worth of partials beating against each other."""
    t = t_(d)
    y = np.zeros(len(t))
    for m, a, dc in ((0.5, 0.6, 0.6), (1, 1, 1), (1.19, 0.6, 1.3), (1.5, 0.35, 1.6), (2.0, 0.5, 2.0), (2.67, 0.22, 3), (4.1, 0.12, 5)):
        for x in (-0.0017, 0.0017):
            y += a * 0.5 * np.sin(2 * np.pi * f * m * (1 + x) * t + r.uniform(0, 6)) * np.exp(-decay * dc * t)
    return (y * np.minimum(1, t * 500) + tick(d, r, 300, 2500, 0.3)) * env(d, 0.001, d * 0.4) * k


def under(d, r, f=41, k=1.0, att=0.02):
    """What you feel more than hear."""
    t = t_(d)
    return np.tanh(1.8 * np.sin(2 * np.pi * f * t + 0.6 * np.sin(2 * np.pi * 5.3 * t))) * env(d, att, d * 0.7) * k


# ---------------------------------------------------------------- paper and ink
def s_page(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = blank(d)
    at(y, sweep(0.34, 900, 3600, r, width=0.6, colour=0) * np.sin(np.pi * t_(0.34) / 0.34) ** 1.4 * 0.7, 0)
    at(y, paper(0.3, r, 36, 0.5), 0.14)
    at(y, thump(0.15, 150, 0.35, 40) + tick(0.15, r, 600, 4000, 0.4), 0.33)                      # laid flat
    return finish(y, ROOM, 0.62, 0.1)


def s_slip(seed):
    """One slides in from nowhere, and something a long way off counts it: tock."""
    r = np.random.default_rng(seed)
    d = 1.0
    y = blank(d)
    at(y, sweep(0.26, 700, 5200, r, width=0.5, colour=0) * env(0.26, 0.14, 0.05) * 0.9, 0)
    at(y, paper(0.2, r, 50, 0.5), 0.06)
    at(y, key(0.12, r, 0.7), 0.25)
    at(y, block(0.3, r, 410, 0.5) + thump(0.3, 98, 0.8, 16), 0.27)
    return finish(y, HALL, 0.72, 0.3)


def s_notice(seed):
    """A Prescript: the page, and under it the pendulum and one low bell."""
    r = np.random.default_rng(seed)
    d = 3.0
    y = blank(d)
    at(y, s_page(seed + 1) * 0.8, 0)
    at(y, block(0.3, r, 330, 0.6) + thump(0.3, 82, 0.9, 12), 0.36)
    at(y, toll(123.5, 2.6, r, 0.55, 1.3), 0.37)
    return finish(y, HALL, 0.75, 0.8)


def s_stamp(seed):
    """Obeyed: a heavy stamp, once."""
    r = np.random.default_rng(seed)
    d = 0.55
    y = blank(d)
    at(y, tick(0.05, r, 900, 5000, 0.35), 0)
    at(y, wall(0.5, r, (-6, -1, -6, -10, -16, -20, -22), (0.09, 0.1, 0.07, 0.04, 0.03, 0.03, 0.03)) + punch(0.5, r, 170, 78, 2.6, 0.085), 0.03)
    at(y, block(0.2, r, 230, 0.8), 0.03)
    at(y, paper(0.12, r, 30, 0.2), 0.2)
    return press(y, (-14, -2, -6, -11, -18, -21, -24), 1.4, ROOM, 0.82, 0.12, 0.3)


def s_grace(seed):
    """What it was worth: a stopped bowl. (The game pitches it up as they add up.)"""
    r = np.random.default_rng(seed)
    d = 0.9
    t = t_(d)
    y = blank(d)
    for m, a, dc in ((1, 1, 5), (2.02, 0.45, 8), (2.99, 0.2, 11), (0.5, 0.5, 6)):
        y += a * np.sin(2 * np.pi * 330 * m * t) * np.exp(-dc * t) * np.minimum(1, t / 0.006)
    at(y, sweep(0.4, 1500, 6000, r, width=0.4, colour=0) * env(0.4, 0.1, 0.25) * 0.15, 0)
    return finish(y, HALL, 0.6, 0.3)


def s_blot(seed):
    """Failed: the ink comes up through the paper."""
    r = np.random.default_rng(seed)
    d = 1.1
    y = wet(d, r, 1.0, 170)
    at(y, sweep(0.8, 1600, 220, r, width=0.6, colour=1) * env(0.8, 0.03, 0.6) * 0.8, 0.02)
    at(y, under(0.9, r, 55, 0.35), 0)
    return finish(weight(y, 2.2, 0.5), ROOM, 0.74, 0.3)


def s_write(seed):
    r = np.random.default_rng(seed)
    d = 0.42
    y = blank(d)
    s = 0.0
    for _ in range(r.integers(3, 5)):
        ln = r.uniform(0.06, 0.12)
        at(y, nib(ln, r, r.uniform(0.6, 1)), s)
        s += ln * r.uniform(0.85, 1.15)
    at(y, thump(0.1, 170, 0.12, 40), max(0, s - 0.05))
    return finish(y, ROOM, 0.5, 0.08)


def s_tear(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = blank(d)
    t = t_(0.34)
    at(y, sweep(0.34, 1300, 5200, r, width=0.7, colour=0) * env(0.34, 0.02, 0.05) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * (38 + 60 * t) * t))) * 0.9, 0)
    at(y, tear(0.35, r, 40, 0.7, 1000, 9000), 0)
    at(y, paper(0.22, r, 40, 0.4), 0.33)
    return finish(y, ROOM, 0.66, 0.1)


def s_knock(seed):
    """Two knuckles on a door. Nobody's there."""
    r = np.random.default_rng(seed)
    d = 0.9
    y = blank(d)
    for i, s in enumerate((0.0, 0.24)):
        at(y, block(0.25, r, 210 * r.uniform(0.95, 1.05), 0.9) + thump(0.25, 105, 1.1, 22) + tick(0.25, r, 500, 3000, 0.5), s)
    return finish(y, HALL, 0.8, 0.25)


def s_unnail(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    y = blank(d)
    t = t_(0.14)
    at(y, band(np.sign(np.sin(2 * np.pi * (240 + 900 * t) * t)) + noise(0.14, r, 0), 600, 4000) * env(0.14, 0.02, 0.03) * 0.35, 0)
    at(y, iron(0.1, r, 900, 0.5, 60) + thump(0.1, 160, 0.4, 40), 0.14)
    at(y, paper(0.25, r, 40, 0.5), 0.16)
    return finish(y, ROOM, 0.65, 0.1)


def s_take(seed):
    """A hand in your things, and out again."""
    r = np.random.default_rng(seed)
    d = 0.45
    y = blank(d)
    at(y, cloth(0.3, r, 0.9, 19), 0)
    at(y, tick(0.05, r, 400, 2500, 0.5) + thump(0.05, 180, 0.6, 50), 0.05)
    at(y, whoosh(0.22, r, 500, 2200, 0.5), 0.14)
    return finish(y, ROOM, 0.62, 0.1)


def s_ash(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = sweep(d, 3200, 500, r, width=0.6, colour=1) * env(d, 0.02, 0.7)
    at(y, crackle(0.7, r, 40, 1200, 6000) * env(0.7, 0.01, 0.6) * 0.8, 0)
    return finish(y, ROOM, 0.5, 0.2)


def s_ink(seed):
    """Someone isn't there any more, only ink where they stood."""
    r = np.random.default_rng(seed)
    d = 0.95
    y = wet(d, r, 0.9, 230)
    at(y, whoosh(0.5, r, 1300, 180, 0.9, 1), 0)
    at(y, cloth(0.35, r, 0.4), 0.02)
    return finish(weight(y, 2.0, 0.5), ROOM, 0.7, 0.3)


def s_bell(seed):
    """They're coming: a cracked bell, three streets away, and it isn't telling the hour."""
    r = np.random.default_rng(seed)
    d = 5.2
    y = blank(d)
    for s, k in ((0.0, 1.0), (1.7, 0.75)):
        at(y, toll(92.5, 3.4, r, k, 0.9) + toll(98.0 * 1.005, 3.4, r, k * 0.35, 1.2) + thump(3.4, 46, 0.7 * k, 3), s)
    return finish(y, VAULT, 0.84, 1.6)


# ---------------------------------------------------------------- the sword
def s_swing(seed):
    """The greatsword through the air, the chain on it dragging behind."""
    r = np.random.default_rng(seed)
    d = 0.6
    y = blank(d)
    at(y, whoosh(0.45, r, 150 + r.uniform(-20, 50), 1300, 1.1), 0)
    at(y, whoosh(0.28, r, 1100, 5200, 0.4, 0), 0.11)
    at(y, links(0.3, r, 26, 0.22), 0.16)
    return finish(cue(y, 0.09), ROOM, 0.7, 0.12)


def s_swing_heavy(seed):
    r = np.random.default_rng(seed)
    d = 0.85
    y = blank(d)
    at(y, whoosh(0.7, r, 80 + r.uniform(-10, 20), 900, 1.5, 1), 0)
    at(y, whoosh(0.4, r, 800, 4600, 0.45, 0), 0.2)
    at(y, band(noise(0.6, r, 2), 40, 150) * env(0.6, 0.22, 0.34) * 1.2, 0.02)
    at(y, links(0.4, r, 26, 0.25), 0.25)
    return finish(cue(y, 0.15), ROOM, 0.78, 0.18)


def s_thrust(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = blank(d)
    at(y, whoosh(0.24, r, 220, 3600, 1.0), 0)
    at(y, band(noise(0.45, r, 1), 45, 240) * env(0.45, 0.01, 0.4) * np.exp(-9 * t_(0.45)) * 2.4, 0.09)
    at(y, sweep(0.3, 4800, 700, r, width=0.6, colour=0) * env(0.3, 0.004, 0.25) * 0.6, 0.09)
    at(y, links(0.22, r, 30, 0.25), 0.12)
    return finish(cue(y, 0.03), ROOM, 0.74, 0.15)


def hit(seed, d, levels, falls, top, f, k, fall, late, extra, tone, peak=0.78, squash=1.4, taps=ROOM):
    """A blow landing: a breath of the edge, then every band at once, the most of it under 120 Hz."""
    r = np.random.default_rng(seed)
    y = blank(d)
    at(y, wall(d, r, [v + r.uniform(-1.2, 1.2) for v in levels], falls), 0.01)
    at(y, punch(d, r, top * r.uniform(0.9, 1.1), f * r.uniform(0.93, 1.07), k, fall, late), 0.01)
    extra(y, r)
    return press(y, tone, squash, taps, peak)


def s_cut(seed):
    """Yan's greatsword, and yours: a slab of steel, and the ink off it."""
    def more(y, r):
        at(y, sweep(0.12, 1300, 7500, r, width=0.6, colour=0) * env(0.12, 0.02, 0.08) * 1.4, 0)
        at(y, tear(0.45, r, 24, 1.3), 0.02)
        at(y, wet(0.5, r, 0.9, 150), 0.03)
        at(y, links(0.3, r, 24, 0.5), 0.05)
    return hit(seed, 1.1, (-1, -2, -5, -9, -10, -10, -9), (0.25, 0.23, 0.16, 0.12, 0.1, 0.1, 0.13), 172, 56, 2.8, 0.16, 0.35, more, (-7, -5, -7, -11, -11, -11, -9))


def s_cut_quick(seed):
    """The same when another's right behind it."""
    def more(y, r):
        at(y, sweep(0.1, 1600, 8000, r, width=0.6, colour=0) * env(0.1, 0.02, 0.06) * 1.3, 0)
        at(y, tear(0.25, r, 26, 1.1), 0.015)
        at(y, wet(0.25, r, 0.6, 170), 0.02)
    return hit(seed, 0.5, (-4, -2, -5, -9, -10, -10, -9), (0.1, 0.1, 0.08, 0.07, 0.06, 0.07, 0.09), 185, 56, 2.5, 0.08, 0, more, (-10, -5, -6, -10, -11, -10, -8))


def s_slam(seed):
    """The flat of it, and all its weight, into the floor."""
    r = np.random.default_rng(seed)
    d = 1.8
    y = wall(d, r, (0, 0, -5, -8, -10, -11, -10), (0.42, 0.36, 0.2, 0.15, 0.11, 0.12, 0.15)) + punch(d, r, 200, 44, 3.6, 0.28, 0.9)
    at(y, iron(0.4, r, 210, 1.3, 16), 0)
    at(y, crackle(1.1, r, 80, 500, 8000) * env(1.1, 0.01, 1.0) * 2.2, 0.03)
    at(y, links(0.5, r, 26, 0.7), 0.06)
    return press(y, (-6, -4, -7, -10, -12, -13, -11), 1.6, HALL, 0.9, 0.5, 0.3)


def s_guard(seed):
    """Across you, both hands on it: steel settling, chain after it."""
    r = np.random.default_rng(seed)
    d = 0.7
    y = blank(d)
    at(y, whoosh(0.2, r, 350, 1500, 0.5), 0)
    at(y, iron(0.4, r, 260, 1.0, 18) + thump(0.4, 88, 0.8, 18), 0.13)
    at(y, links(0.35, r, 26, 0.45), 0.17)
    return finish(y, ROOM, 0.76, 0.15)


def s_parry(seed):
    """Turned: iron on iron, and no give in it."""
    r = np.random.default_rng(seed)
    d = 0.9
    y = wall(d, r, (-9, -3, -7, -8, -8, -9, -9), (0.12, 0.13, 0.09, 0.07, 0.07, 0.08, 0.1)) * 0.9 + punch(d, r, 200, 66, 1.8, 0.1)
    at(y, iron(0.6, r, 340, 2.4, 13), 0)
    at(y, links(0.4, r, 28, 0.9), 0.04)
    return press(y, (-12, -4, -8, -8, -10, -11, -11), 1.4, ROOM, 0.82, 0.2)


def s_dash(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = blank(d)
    at(y, thump(0.3, 64, 0.9, 14), 0)
    at(y, whoosh(0.45, r, 200, 1500, 0.8, 1), 0.01)
    at(y, cloth(0.5, r, 0.5, 17), 0.03)
    at(y, wet(0.35, r, 0.35, 200), 0)
    return finish(y, ROOM, 0.74, 0.12)


def s_letters(seed):
    """What the sword wrote goes off, a letter at a time but nearly all at once."""
    r = np.random.default_rng(seed)
    d = 1.3
    y = wall(d, r, (-3, -2, -5, -8, -9, -9, -7), (0.24, 0.2, 0.14, 0.12, 0.1, 0.12, 0.15)) + punch(d, r, 210, 52, 2.6, 0.17, 0.6)
    for i in range(9):
        at(y, key(0.12, r, r.uniform(1.0, 2.0)) + tick(0.12, r, 2000, 11000, r.uniform(0.4, 1.0)), 0.018 * i + r.uniform(0, 0.02))
    at(y, paper(0.6, r, 60, 1.3), 0.03)
    return press(y, (-8, -5, -7, -10, -10, -10, -8), 1.5, HALL, 0.84, 0.35, 0.3)


def s_shield(seed):
    """Faith takes it for you: a dull pane of something, giving a little."""
    r = np.random.default_rng(seed)
    d = 0.7
    t = t_(d)
    y = wall(d, r, (-10, -4, -5, -7, -9, -11, -10), (0.12, 0.13, 0.1, 0.07, 0.06, 0.07, 0.09)) * 0.7 + punch(d, r, 220, 82, 1.7, 0.1)
    for f in (277, 415, 622):
        y += np.sin(2 * np.pi * f * r.uniform(0.98, 1.02) * t) * np.exp(-11 * t) * 0.5
    at(y, crackle(0.4, r, 60, 2500, 9000) * 1.4, 0.01)
    return press(y, (-13, -5, -7, -6, -10, -12, -11), 1.3, HALL, 0.74, 0.2, 0.3)


# ---------------------------------------------------------------- the brand, the lock
def s_brand(seed):
    """The mark being called for: something heavy drawn over stone, and the ink running to it."""
    r = np.random.default_rng(seed)
    d = 1.02
    t = t_(d)
    y = sweep(d, 160, 1500, r, width=0.5, colour=1) * (t / d) ** 1.3 * env(d, 0.05, 0.12) * 1.0
    y += under(d, r, 49, 0.6, 0.3) * (t / d)
    for i in range(5):
        at(y, nib(0.13, r, 0.45), 0.06 + 0.17 * i)
    return finish(weight(y, 2.2, 0.6), HALL, 0.76, 0.2)


def s_brand_burst(seed):
    """And it goes off under you."""
    r = np.random.default_rng(seed)
    d = 1.6
    y = wall(d, r, (0, 0, -5, -9, -11, -11, -9), (0.36, 0.3, 0.18, 0.14, 0.12, 0.13, 0.16)) + punch(d, r, 190, 52, 3.2, 0.24, 0.45)
    at(y, wet(0.9, r, 1.6, 140), 0.01)
    at(y, sweep(0.7, 700, 5000, r, width=0.6, colour=0) * env(0.7, 0.01, 0.6) * 1.2, 0.01)
    return press(y, (-5, -4, -7, -11, -12, -12, -10), 1.5, HALL, 0.86, 0.45, 0.3)


def s_chain(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = links(d, r, 30, 0.9, 1.1, 0.7) * env(d, 0.02, 0.35)
    at(y, band(noise(0.6, r, 1), 120, 900) * env(0.6, 0.15, 0.35) * 0.4, 0.05)
    return finish(y, ROOM, 0.72, 0.18)


def s_chain_snap(seed):
    """One of them lets go."""
    r = np.random.default_rng(seed)
    d = 0.9
    y = wall(d, r, (-8, -4, -6, -7, -8, -8, -9), (0.13, 0.13, 0.09, 0.06, 0.05, 0.06, 0.08)) * 0.8 + punch(d, r, 230, 70, 1.9, 0.09)
    at(y, iron(0.35, r, 480, 2.0, 20), 0)
    at(y, links(0.7, r, 22, 1.4, 1.0, 0.8), 0.08)
    return press(y, (-12, -5, -8, -8, -9, -10, -11), 1.4, ROOM, 0.8, 0.25)


def s_lock(seed):
    """A chain pulled to, and a padlock shut on it."""
    r = np.random.default_rng(seed)
    d = 1.0
    y = blank(d)
    at(y, links(0.3, r, 45, 1.2, 1.2, 0.0), 0)
    at(y, wall(0.6, r, (-6, -2, -5, -7, -10, -12, -12), (0.14, 0.14, 0.1, 0.06, 0.05, 0.05, 0.06)) * 0.9 + punch(0.6, r, 190, 60, 2.2, 0.11), 0.24)
    at(y, iron(0.5, r, 235, 2.0, 18), 0.24)
    at(y, iron(0.12, r, 900, 0.9, 50), 0.33)
    return press(y, (-9, -4, -7, -8, -11, -13, -13), 1.4, ROOM, 0.84, 0.2, 0.4, 0.2)


def s_unlock(seed):
    """The last chain: the hasp, the weight of it falling, and the sword breathing out."""
    r = np.random.default_rng(seed)
    d = 1.9
    y = blank(d)
    at(y, iron(0.12, r, 760, 1.2, 45), 0)
    at(y, iron(0.35, r, 250, 1.8, 18), 0.09)
    at(y, wall(1.5, r, (-1, -1, -6, -9, -11, -11, -9), (0.32, 0.27, 0.16, 0.12, 0.1, 0.12, 0.16)) + punch(1.5, r, 200, 46, 3.0, 0.22, 0.8), 0.17)
    at(y, links(0.9, r, 26, 1.3, 1.2, 0.8), 0.2)
    at(y, sweep(1.2, 500, 4500, r, width=0.6, colour=0) * env(1.2, 0.03, 1.0) * 1.0, 0.18)
    return press(y, (-7, -4, -7, -10, -11, -12, -10), 1.5, HALL, 0.88, 0.5, 0.35, 0.15)


# ---------------------------------------------------------------- the great blade
def s_blade_call(seed):
    """Something the size of a house is on its way down."""
    r = np.random.default_rng(seed)
    d = 1.34
    t = t_(d)
    y = sweep(d, 2600, 190, r, width=0.5, colour=1) * (0.15 + (t / d) ** 2) * env(d, 0.08, 0.1) * 1.2
    ph = 2 * np.pi * np.cumsum(96 - 52 * (t / d)) / SR
    y += np.tanh(2 * np.sin(ph)) * (t / d) ** 1.6 * env(d, 0.05, 0.08) * 0.7
    at(y, links(1.2, r, 14, 0.5, 2.2, 0.0), 0.05)
    return finish(weight(y, 2.2, 0.6), VAULT, 0.82, 0.12)


def s_blade_fall(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = wall(d, r, (1, 1, -4, -8, -11, -12, -10), (0.6, 0.48, 0.28, 0.2, 0.16, 0.17, 0.22)) + punch(d, r, 210, 50, 4.0, 0.33, 0.6)
    at(y, iron(0.8, r, 128, 2.2, 8), 0)
    at(y, crackle(1.8, r, 90, 400, 8000) * env(1.8, 0.01, 1.7) * 2.4, 0.04)
    at(y, wet(1.2, r, 1.4, 120), 0.05)
    return norm(weight(press(y, (-6, -4, -7, -11, -13, -14, -12), 1.7, VAULT, 0.95, 0.8, 0.3), 2.0, 0.8), 0.95)


def s_blade_end(seed):
    """The Distorted Blade, the last one: the city's own weight behind it."""
    r = np.random.default_rng(seed)
    d = 4.4
    y = blank(d)
    at(y, whoosh(0.16, r, 260, 5000, 1.6, 0), 0)
    at(y, wall(4.2, r, (2, 1, -4, -8, -11, -11, -9), (0.95, 0.7, 0.4, 0.28, 0.22, 0.24, 0.3)), 0.12)
    at(y, punch(4.2, r, 230, 37, 4.6, 0.55, 1.2), 0.12)
    at(y, punch(2.0, r, 150, 50, 2.4, 0.3), 0.25)
    at(y, iron(1.4, r, 104, 2.6, 5), 0.12)
    at(y, crackle(2.8, r, 100, 400, 9000) * env(2.8, 0.01, 2.6) * 2.6, 0.16)
    at(y, tear(1.0, r, 34, 1.8), 0.13)
    at(y, toll(61.7, 4.0, r, 1.2, 0.7), 0.13)
    at(y, paper(2.2, r, 26, 0.7), 0.7)
    return press(y, (-4, -3, -7, -11, -13, -13, -10), 1.8, VAULT, 0.97, 1.4, 0.3, 0.1)


# ---------------------------------------------------------------- the ones who carry it out
def s_club(seed):
    """A Proselyte's swing: quick, and not much of a sword."""
    r = np.random.default_rng(seed)
    d = 0.36
    y = blank(d)
    at(y, whoosh(0.28, r, 330 + r.uniform(-40, 60), 2600, 1.0), 0)
    at(y, cloth(0.25, r, 0.4, 20), 0.04)
    return finish(cue(y, 0.04), ROOM, 0.58, 0.08)


def s_esther_swing(seed):
    """Esther's rapier: a line drawn with a ruler."""
    r = np.random.default_rng(seed)
    d = 0.34
    y = blank(d)
    at(y, whoosh(0.2, r, 700 + r.uniform(-80, 120), 6800, 0.9, 0), 0)
    at(y, whoosh(0.22, r, 260, 1100, 0.8), 0.01)
    return finish(cue(y, 0.02), ROOM, 0.6, 0.07)


def s_esther_hit(seed):
    """Narrow, deep, exact."""
    def more(y, r):
        at(y, sweep(0.16, 7500, 2000, r, width=0.6, colour=0) * env(0.16, 0.002, 0.13) * 1.8, 0.006)
        at(y, tick(0.08, r, 1500, 12000, 2.0), 0)
        at(y, tear(0.35, r, 26, 1.2), 0.02)
    return hit(seed, 0.85, (-3, -4, -6, -8, -8, -8, -7), (0.16, 0.15, 0.11, 0.08, 0.08, 0.1, 0.13), 200, 54, 2.4, 0.12, 0.5, more, (-7, -8, -9, -10, -9, -8, -7), 0.76)


def s_hubert_swing(seed):
    """Hubert's fists, and the iron on them."""
    r = np.random.default_rng(seed)
    d = 0.5
    y = blank(d)
    at(y, whoosh(0.36, r, 120 + r.uniform(-15, 30), 900, 1.3, 1), 0)
    at(y, cloth(0.35, r, 0.6, 14), 0.05)
    at(y, iron(0.08, r, 620, 0.2, 50), 0.05)
    return finish(cue(y, 0.06), ROOM, 0.7, 0.12)


def s_hubert_hit(seed):
    """All knuckle: blunt, low, and it goes through you."""
    def more(y, r):
        at(y, iron(0.25, r, 190, 1.6, 26), 0.005)
        at(y, band(noise(0.4, r, 1), 80, 700) * np.exp(-14 * t_(0.4)) * 2.4, 0.01)
    return hit(seed, 1.1, (-2, 0, -4, -8, -11, -13, -13), (0.24, 0.25, 0.16, 0.1, 0.07, 0.06, 0.08), 200, 58, 3.4, 0.17, 0.7, more, (-8, -3, -7, -11, -13, -13, -13), 0.8)


def s_gloria_swing(seed):
    """Gloria's chain-blade let out: a long pull of links, and the tip."""
    r = np.random.default_rng(seed)
    d = 0.7
    y = blank(d)
    at(y, whoosh(0.34, r, 220, 3200, 1.0), 0)
    at(y, links(0.5, r, 48, 0.8, 0.9, 0.6), 0.02)
    at(y, tick(0.08, r, 1200, 10000, 1.0), 0.17)
    return finish(cue(y, 0.06), ROOM, 0.7, 0.14)


def s_gloria_hit(seed):
    """Teeth on a chain: it catches, and it keeps on catching."""
    def more(y, r):
        for i in range(12):
            at(y, iron(0.05, r, r.uniform(800, 1600), r.uniform(0.7, 1.6), 60) + tear(0.05, r, 60, 1.0), 0.01 + 0.026 * i)
    return hit(seed, 0.9, (-6, -2, -5, -8, -9, -8, -6), (0.15, 0.17, 0.12, 0.1, 0.12, 0.13, 0.15), 180, 60, 2.4, 0.13, 0.5, more, (-12, -6, -8, -10, -10, -8, -5), 0.76)


def s_release(seed):
    """A Proxy's lock off: they've been told they may."""
    r = np.random.default_rng(seed)
    d = 2.2
    y = blank(d)
    at(y, iron(0.3, r, 330, 1.6, 22), 0)
    at(y, wall(1.9, r, (1, 0, -7, -11, -12, -11, -8), (0.42, 0.34, 0.16, 0.12, 0.12, 0.16, 0.22)) + punch(1.9, r, 200, 47, 3.4, 0.3, 0.9), 0.06)
    at(y, links(1.1, r, 30, 1.2, 1.0, 0.8), 0.08)
    at(y, sweep(1.4, 6500, 700, r, width=0.6, colour=0) * env(1.4, 0.005, 1.2) * 1.3, 0.06)
    return press(y, (-4, -4, -10, -13, -13, -12, -8), 1.6, HALL, 0.9, 0.6, 0.3, 0.05)


# ---------------------------------------------------------------- Yan come apart
def s_unravel(seed):
    """It's coming up from inside: a heart, and threads going one after another."""
    r = np.random.default_rng(seed)
    d = 1.42
    t = t_(d)
    y = blank(d)
    for i, s in enumerate((0.0, 0.17, 0.62, 0.77, 1.12, 1.25)):
        at(y, thump(0.4, 48, (1.3, 0.9)[i % 2] * (1 + 0.1 * i), 11), s)
    y += sweep(d, 140, 1900, r, width=0.6, colour=1) * (t / d) ** 2 * env(d, 0.1, 0.05) * 1.1
    s = 0.15
    while s < 1.3:                                                                              # threads: short, dry, each a little higher
        at(y, tick(0.12, r, 900 + 700 * s, 5000 + 2200 * s, 0.8) + links(0.12, r, 40, 0.5), s)
        s += 0.25 * (1 - s / 2)
    return finish(weight(y, 2.4, 0.6), HALL, 0.86, 0.08)


def s_born(seed):
    """What's inside is outside."""
    r = np.random.default_rng(seed)
    d = 3.2
    y = blank(d)
    at(y, wall(3.0, r, (1, 1, -4, -8, -10, -10, -8), (0.7, 0.5, 0.3, 0.22, 0.18, 0.2, 0.26)) + punch(3.0, r, 220, 40, 4.0, 0.42, 1.1), 0.02)
    at(y, tear(0.9, r, 34, 1.8), 0.02)
    at(y, links(1.6, r, 34, 1.4, 2.0, 0.8), 0.05)
    at(y, glide_voice(74, 52, 2.2, r, VOWELS[1], vib=4, att=0.05, rel=1.2, rough=0.25) * 1.3, 0.05)
    at(y, paper(1.6, r, 40, 0.9), 0.2)
    return press(y, (-5, -4, -7, -10, -12, -12, -10), 1.6, VAULT, 0.94, 0.9, 0.3)


def s_order(seed):
    """An order for the hands: keys, keys, keys, and the carriage thrown back."""
    r = np.random.default_rng(seed)
    d = 1.3
    y = blank(d)
    s = 0.0
    for i in range(9):
        at(y, key(0.14, r, r.uniform(0.7, 1.15)), s)
        s += r.choice((0.055, 0.07, 0.11))
    for i in range(9):                                                                          # the ratchet
        at(y, iron(0.04, r, 820, 0.35, 90), s + 0.05 + 0.014 * i)
    at(y, iron(0.3, r, 240, 1.3, 20) + thump(0.3, 76, 1.5, 14), s + 0.19)
    return finish(weight(y, 2.0, 0.6), HALL, 0.84, 0.25)


def s_repair(seed):
    """Wound back up: a ratchet under load, then it holds."""
    r = np.random.default_rng(seed)
    d = 1.7
    y = blank(d)
    for i in range(11):
        at(y, iron(0.12, r, 300 + 12 * i, 0.6 + 0.05 * i, 34) + thump(0.12, 110, 0.4, 30), 0.1 * i + r.uniform(0, 0.012))
    t = t_(1.1)
    at(y, band(np.sin(2 * np.pi * np.cumsum(62 + 26 * t) / SR) + 0.6 * noise(1.1, r, 1), 55, 700) * env(1.1, 0.4, 0.1) * 0.7, 0)
    at(y, iron(0.5, r, 190, 1.7, 13) + thump(0.5, 62, 1.6, 9), 1.13)
    return finish(weight(y, 2.0, 0.6), HALL, 0.84, 0.3)


def s_hands(seed):
    """The hands on the move: chains as thick as an arm."""
    r = np.random.default_rng(seed)
    d = 1.5
    y = links(d, r, 20, 1.0, 2.6, 0.5) * env(d, 0.05, 0.6)
    at(y, band(noise(1.3, r, 2), 35, 260) * env(1.3, 0.3, 0.8) * 1.1, 0)
    at(y, links(1.0, r, 14, 0.4, 1.3), 0.1)
    return finish(weight(y, 2.2, 0.6), HALL, 0.82, 0.4)


def s_fist(seed):
    """One of them thrown: a slow start, and a lot of air."""
    r = np.random.default_rng(seed)
    d = 0.85
    y = blank(d)
    at(y, whoosh(0.65, r, 62 + r.uniform(-6, 10), 620, 1.7, 1), 0)
    at(y, whoosh(0.35, r, 500, 2800, 0.4, 0), 0.2)
    at(y, links(0.5, r, 20, 0.4, 2.4), 0.12)
    return finish(cue(y, 0.12), ROOM, 0.8, 0.18)


def s_claw(seed):
    """Four fingers of it, landing."""
    def more(y, r):
        for i in range(4):
            at(y, tear(0.22, r, 34, 1.4) + sweep(0.22, 5200, 900, r, width=0.6, colour=0) * env(0.22, 0.003, 0.18) * 1.0, 0.004 + 0.028 * i)
        at(y, wet(0.5, r, 0.8, 130), 0.03)
    return hit(seed, 1.3, (0, -1, -5, -9, -10, -10, -9), (0.3, 0.27, 0.18, 0.13, 0.12, 0.13, 0.16), 165, 52, 3.1, 0.19, 0.45, more, (-6, -4, -8, -11, -11, -11, -9), 0.8)


def s_palm(seed):
    """The flat of it, on the floor, on whoever's on the floor."""
    r = np.random.default_rng(seed)
    d = 1.9
    y = wall(d, r, (0, 1, -3, -8, -12, -14, -14), (0.46, 0.4, 0.2, 0.13, 0.09, 0.1, 0.13)) + punch(d, r, 175, 52, 3.8, 0.28, 0.6)
    at(y, links(0.9, r, 18, 1.0, 2.4, 0.8), 0.05)
    at(y, crackle(1.1, r, 60, 300, 5000) * env(1.1, 0.01, 1.0) * 2.0, 0.04)
    return press(y, (-5, -3, -6, -11, -15, -16, -15), 1.6, HALL, 0.92, 0.5, 0.3)


def s_hand_hurt(seed):
    r = np.random.default_rng(seed)
    d = 0.4
    y = iron(d, r, 170 * r.uniform(0.92, 1.08), 1.2, 22) + thump(d, 84, 0.9, 20) + links(d, r, 22, 0.35, 2)
    return finish(y, ROOM, 0.66, 0.1)


def s_hand_fall(seed):
    """Limp: the chain lets it go, and there's a lot of it to land."""
    r = np.random.default_rng(seed)
    d = 2.1
    y = blank(d)
    at(y, iron(0.4, r, 280, 1.8, 18) + punch(0.4, r, 200, 70, 1.6, 0.08), 0)
    at(y, links(0.7, r, 40, 1.3, 2.4, 0.2), 0.04)
    at(y, wall(1.6, r, (0, 0, -4, -8, -12, -14, -14), (0.4, 0.34, 0.2, 0.14, 0.1, 0.1, 0.12)) + punch(1.6, r, 160, 46, 3.4, 0.27, 0.9), 0.4)
    at(y, links(0.8, r, 18, 1.0, 2.4, 0.9), 0.55)
    return press(y, (-6, -4, -6, -10, -13, -15, -15), 1.5, HALL, 0.88, 0.5, 0.3, 0.3)


def s_padlock(seed):
    """It shuts over the face."""
    r = np.random.default_rng(seed)
    d = 1.7
    y = blank(d)
    at(y, iron(0.1, r, 640, 0.9, 50), 0)
    at(y, wall(1.4, r, (-2, 0, -4, -7, -10, -13, -14), (0.3, 0.27, 0.17, 0.1, 0.07, 0.07, 0.09)) + punch(1.4, r, 190, 52, 3.2, 0.2, 0.7), 0.07)
    at(y, iron(1.1, r, 146, 3.0, 9), 0.07)
    return press(y, (-7, -3, -6, -8, -13, -16, -16), 1.4, VAULT, 0.92, 0.5, 0.35, 0.05)


def s_padlock_open(seed):
    """And opens. It's been a long time."""
    r = np.random.default_rng(seed)
    d = 2.6
    y = blank(d)
    for i, s in enumerate((0.0, 0.16, 0.4)):
        at(y, iron(0.15, r, 420 - 60 * i, 0.9, 36) + thump(0.15, 120, 0.4, 30), s)
    t = t_(0.5)
    at(y, band(np.sin(2 * np.pi * np.cumsum(190 + 60 * np.sin(2 * np.pi * 3 * t) + 120 * t) / SR) + 0.5 * noise(0.5, r, 1), 150, 1800) * env(0.5, 0.15, 0.15) * 0.5, 0.45)
    at(y, iron(1.4, r, 138, 2.0, 7) + thump(1.4, 52, 2.0, 5), 0.95)
    at(y, links(1.1, r, 16, 0.6, 2.2, 0.9), 1.05)
    return finish(weight(y, 2.0, 0.6), VAULT, 0.88, 0.7)


def s_endure(seed):
    """Both hands round you, finger over finger."""
    r = np.random.default_rng(seed)
    d = 1.5
    y = blank(d)
    at(y, whoosh(0.4, r, 90, 700, 1.2, 1), 0)
    for i in range(5):
        at(y, iron(0.25, r, 230 - 14 * i, 1.0 + 0.15 * i, 24) + thump(0.25, 78, 0.9, 18), 0.22 + 0.055 * i)
    at(y, wall(0.9, r, (-3, 0, -4, -8, -13, -16, -16), (0.24, 0.24, 0.14, 0.08, 0.05, 0.05, 0.06)) + punch(0.9, r, 160, 55, 2.6, 0.16), 0.5)
    at(y, links(0.7, r, 20, 0.7, 2.4, 0.8), 0.55)
    return press(y, (-8, -3, -6, -9, -13, -16, -16), 1.4, HALL, 0.86, 0.35, 0.3, 0.45)


# ---------------------------------------------------------------- the vault
def s_stairs(seed):
    """The floor of the forest moves over, a slab at a time."""
    r = np.random.default_rng(seed)
    d = 3.6
    t = t_(d)
    y = band(noise(d, r, 2), 28, 220) * env(d, 0.3, 1.0) * (0.75 + 0.25 * np.sin(2 * np.pi * 7 * t)) * 1.2
    y += band(noise(d, r, 1), 250, 1800) * env(d, 0.4, 1.2) * (0.5 + 0.5 * band(noise(d, r, 0), 3, 14) * 4).clip(0, 1.4) * 0.45
    for i in range(6):
        at(y, thump(0.6, 58, 1.6, 9), 0.35 + 0.42 * i)
        at(y, block(0.3, r, 170 * r.uniform(0.9, 1.1), 1.0), 0.35 + 0.42 * i)
        at(y, crackle(0.4, r, 60, 400, 4000) * 0.8, 0.38 + 0.42 * i)
    return finish(weight(y, 2.0, 0.6), VAULT, 0.88, 0.8)


def s_arrive(seed):
    """All that room, at once: one door, a long way back."""
    r = np.random.default_rng(seed)
    d = 4.0
    y = blank(d)
    at(y, thump(1.8, 49, 1.8, 3.5) + iron(1.8, r, 96, 1.0, 6), 0)
    at(y, sweep(3.2, 260, 90, r, width=0.6, colour=2) * env(3.2, 0.5, 2.2) * 0.7, 0.05)
    at(y, block(0.3, r, 300, 0.5) + thump(0.3, 82, 0.7, 14), 1.5)                                # it's still counting
    return finish(weight(y, 1.8, 0.7), VAULT, 0.82, 1.5)


def s_pendulum(seed):
    """It goes by, and it counts."""
    r = np.random.default_rng(seed)
    d = 1.6
    y = blank(d)
    at(y, sweep(1.1, 70, 210, r, width=0.6, colour=2) * np.sin(np.pi * t_(1.1) / 1.1) ** 2 * 0.8, 0)
    at(y, block(0.4, r, 285 if seed % 2 else 250, 0.7) + thump(0.4, 74, 1.1, 13) + tick(0.4, r, 900, 4000, 0.25), 0.5)
    return finish(weight(y, 1.8, 0.6), VAULT, 0.7, 0.6)


def s_loom(seed):
    """
    The room itself, 16 s and round again: wheels as big as houses turning over, thread running through everything, and the shuttle
    a long way in. What rings over the end is laid over the start.
    """
    r = np.random.default_rng(seed)
    loop = 16.0
    n = int(loop * SR)
    y = np.zeros(n + 4 * SR)
    k = lambda f: round(f * loop) / loop                                                         # (whole turns, so it meets itself)
    t = np.arange(n) / SR
    bed = np.zeros(n)
    for f, a in ((41.2, 0.3), (61.7, 0.4), (82.4, 0.5), (123.5, 0.3), (164.8, 0.1)):
        bed += a * np.sin(2 * np.pi * k(f) * t + r.uniform(0, 6)) * (0.75 + 0.25 * np.sin(2 * np.pi * r.integers(1, 4) / loop * t + r.uniform(0, 6)))
    X = np.fft.rfft(r.standard_normal(n))                                                        # (circular noise: no seam)
    f = np.fft.rfftfreq(n, 1 / SR)
    air = np.fft.irfft(X * np.exp(-0.5 * (np.log(np.maximum(f, 1) / 180) / 0.7) ** 2), n)
    hiss = np.fft.irfft(np.roll(X, 7) * np.exp(-0.5 * (np.log(np.maximum(f, 1) / 3400) / 0.35) ** 2), n)
    y[:n] += bed * 0.42 + air / np.max(np.abs(air)) * 0.6 + hiss / np.max(np.abs(hiss)) * 0.14 * (0.6 + 0.4 * np.sin(2 * np.pi * 8 / loop * t))
    for i in range(16):                                                                         # the shuttle, over and back
        s = i * 1.0 + (0.42 if i % 2 else 0)
        at(y, (block(0.25, r, 240 if i % 2 else 205, 0.5) + thump(0.25, 92, 0.5, 22)) * r.uniform(0.7, 0.95), s)
        at(y, sweep(0.35, 700, 1500, r, width=0.4, colour=1) * env(0.35, 0.12, 0.15) * 0.1, s + 0.05)
    for s in (2.3, 7.9, 12.6):                                                                  # an axle
        dd = 1.4
        tt = t_(dd)
        at(y, band(np.sin(2 * np.pi * np.cumsum(r.uniform(88, 120) + 14 * np.sin(2 * np.pi * 1.1 * tt)) / SR) + 0.4 * noise(dd, r, 1), 70, 700) * env(dd, 0.5, 0.6) * 0.16, s)
    y = verb(y, VAULT)
    out = y[:n].copy()
    out[:len(y) - n] += y[n:]
    return norm(out - out.mean(), 0.6)


# ---------------------------------------------------------------- Yan's fight
E1, B1, C2, D2, E2, F2, FS2, G2, A2, B2, C3, D3, E3, F3, FS3, G3, A3, B3, C4, D4, DS4, E4, F4, FS4, G4, A4, B4, C5, D5, DS5, E5, F5, G5 = (
    41.2, 61.74, 65.41, 73.42, 82.41, 87.31, 92.5, 98.0, 110.0, 123.47, 130.81, 146.83, 164.81, 174.61, 185.0, 196.0, 220.0, 246.94, 261.63, 293.66, 311.13,
    329.63, 349.23, 369.99, 392.0, 440.0, 493.88, 523.25, 587.33, 622.25, 659.26, 698.46, 783.99)
A1 = 55.0


def bow(f, d, r, k=1.0, bright=1800, att=0.05, vib=0.0045):
    """A section of low strings: a few bows a hair apart, brighter as they lean in."""
    t = t_(d)
    y = np.zeros(len(t))
    for dt in (-0.0035, 0.0012, 0.004):
        fr = f * (1 + dt) * (1 + vib * np.sin(2 * np.pi * r.uniform(4.6, 5.6) * t + r.uniform(0, 6)) * np.clip((t - 0.12) / 0.3, 0, 1))
        y += 2 * ((np.cumsum(fr) / SR + r.uniform()) % 1) - 1
    lo = band(y, f * 0.7, bright * 0.45)
    hi = band(y, bright * 0.45, bright * 2)
    lean = np.clip(t / max(0.08, d * 0.4), 0, 1)
    y = lo + hi * (0.25 + 0.5 * lean) + band(noise(d, r, 0), 1500, 5000) * 0.05
    return y / 3 * env(d, att, min(0.12, d * 0.3)) * k


def spic(f, d, r, k=1.0, bright=1600):
    """The same, off the string: short and dug in."""
    t = t_(d)
    return bow(f, d, r, 1.0, bright, 0.006, 0) * np.exp(-9 * t) * k + tick(d, r, 700, 4000, 0.06 * k)


def horn(f, d, r, k=1.0, blare=0.5):
    """Low brass: it opens as it's blown."""
    t = t_(d)
    o = np.clip(t / 0.09, 0, 1) * (0.55 + 0.45 * np.clip(t / max(0.2, d * 0.7), 0, 1))
    ph = 2 * np.pi * np.cumsum(f * (1 + 0.003 * np.sin(2 * np.pi * 4.8 * t))) / SR
    y = sum(np.sin(m * ph) / m ** (1.9 - blare * o) for m in range(1, 13))
    return y * env(d, 0.04, min(0.16, d * 0.3)) * 0.4 * k


def s_theme(seed):
    """
    112 bpm, E minor with the F leaning on it, 32 bars (68 s). A pendulum on one and three all the way through; a typewriter over it.
      0-7    the order, read out: low strings alone
      8-15   carried out: drums in threes and a two, like a loom, the strings digging
      16-23  nobody there: the pendulum, one thread of a high string, the bass gone to a single held note, and up again
      24-31  the order again, in brass, all of them under it; the last bar stops with it half given
    The order is five notes, E B C B F-sharp, and it's never answered. Our own tune. Seamless.
    """
    r = np.random.default_rng(seed)
    beat = 60 / 112
    bar = 4 * beat
    bars = 32
    n = int(round(bars * bar * SR))
    y = np.zeros(n + 5 * SR)
    put = lambda x, b, bt, k=1.0: at(y, x * k, b * bar + bt * beat)
    roots = [E2, E2, C2, C2, A1, A1, B1, B1] + [E2, E2, F2, F2, C2, A1, B1, B1] + [E1] * 4 + [C2, C2, A1, B1] + [E2, F2, E2, C2, A1, F2, B1, B1]
    third = {E2: G2, E1: G2, C2: E2, A1: C2, B1: DS4 / 4, F2: A2}
    fifth = {E2: B2, E1: B1, C2: G2, A1: E2, B1: FS2, F2: C3}

    # the order: (bar, beat, beats, note)
    said = [(0, 0, 1.5, E3), (0, 1.5, .5, B3), (0, 2, 1, C4), (0, 3, 1, B3), (1, 0, 3.5, FS3),
            (2, 0, 1.5, E3), (2, 1.5, .5, B3), (2, 2, 1, C4), (2, 3, 1, D4), (3, 0, 3.5, B3),
            (4, 0, 1.5, E3), (4, 1.5, .5, C4), (4, 2, 1, D4), (4, 3, 1, C4), (5, 0, 2, A3), (5, 2, 1.5, G3),
            (6, 0, 1.5, FS3), (6, 1.5, .5, B3), (6, 2, 1, C4), (6, 3, 1, B3), (7, 0, 2.5, DS4), (7, 2.5, 1.2, B3)]
    for b, bt, ln, f in said:
        put(bow(f, ln * beat * 1.02, r, 0.30, 1500), b, bt)
        put(bow(f / 2, ln * beat * 1.02, r, 0.22, 900), b, bt)
    done = [(8, 0, 1.5, E4), (8, 1.5, .5, B3), (8, 2, 1, C4), (8, 3, 1, B3), (9, 0, 1.5, G4), (9, 1.5, .5, FS4), (9, 2, 2, E4),
            (10, 0, 1.5, F4), (10, 1.5, .5, C4), (10, 2, 1, D4), (10, 3, 1, C4), (11, 0, 1.5, A4), (11, 1.5, .5, G4), (11, 2, 2, F4),
            (12, 0, 1.5, E4), (12, 1.5, .5, G4), (12, 2, 1, A4), (12, 3, 1, G4), (13, 0, 1.5, E4), (13, 1.5, .5, C4), (13, 2, 2, A3),
            (14, 0, 1.5, FS4), (14, 1.5, .5, B3), (14, 2, 1, C4), (14, 3, 1, B3), (15, 0, 3, DS4)]
    for b, bt, ln, f in done:
        put(bow(f, ln * beat * 1.02, r, 0.24, 2300), b, bt)
        put(bow(f / 2, ln * beat * 1.02, r, 0.24, 1500), b, bt)
    thread = [(16, 2, 5.5, B4), (18, 0, 3, C5), (18, 3, 4.5, B4), (20, 0, 3, G4), (20, 3, 1, A4), (21, 0, 4, B4), (22, 0, 2, C5), (22, 2, 2, E5), (23, 0, 3.8, DS5)]
    for b, bt, ln, f in thread:
        put(bow(f, ln * beat, r, 0.10, 3000, 0.25, 0.007), b, bt)
        put(bow(f * 2, ln * beat, r, 0.022, 5000, 0.4, 0.006), b, bt)
    again = [(24, 0, 1.5, E3), (24, 1.5, .5, B3), (24, 2, 1, C4), (24, 3, 1, B3), (25, 0, 1.5, F3), (25, 1.5, .5, C4), (25, 2, 2, A3),
             (26, 0, 1.5, E3), (26, 1.5, .5, B3), (26, 2, 1, C4), (26, 3, 1, D4), (27, 0, 1.5, E4), (27, 1.5, .5, D4), (27, 2, 1, C4), (27, 3, 1, G3),
             (28, 0, 1.5, A3), (28, 1.5, .5, C4), (28, 2, 1, E4), (28, 3, 1, D4), (29, 0, 1.5, C4), (29, 1.5, .5, A3), (29, 2, 2, F3),
             (30, 0, 1.5, FS3), (30, 1.5, .5, B3), (30, 2, 1, C4), (30, 3, 1, B3), (31, 0, 1.5, E3), (31, 1.5, .5, B3)]
    for b, bt, ln, f in again:
        put(horn(f, ln * beat, r, 0.30, 0.7), b, bt)
        put(horn(f / 2, ln * beat, r, 0.26, 0.5), b, bt)
        put(bow(f * 2, ln * beat * 1.02, r, 0.13, 3200), b, bt)

    # under it
    for b, f in enumerate(roots):
        quiet, last = b < 8, b >= 24
        if b == 31:
            put(bow(f, beat * 1.9, r, 0.3, 700, 0.02), b, 0)
            continue
        put(bow(f, bar * 1.03, r, 0.26 if quiet else 0.2, 380, 0.09, 0.002), b, 0)
        put(under(bar * 1.02, r, f, 0.055, 0.08), b, 0)
        if 16 <= b < 20:
            continue
        figure = (f, f, fifth[f], f, f * 2, f, third[f] * (2 if f < 60 else 1), fifth[f]) if not last else (f * 2, f, fifth[f] * 2, f, f * 2, f, third[f] * 2, fifth[f] * 2)
        many = 8 if b < 24 else 16
        for i in range(many):
            v = figure[i % 8] if many == 8 else figure[(i // 2) % 8]
            grow = 1 if b < 20 or last else 0.4 + 0.2 * (b - 20)
            accent = 1.35 if (i % 8 in (0, 3, 6) if many == 8 else i % 16 in (0, 6, 12)) else 0.8
            put(spic(v, beat * (0.5 if many == 8 else 0.27), r, (0.16 if quiet else 0.34 if not last else 0.27) * accent * grow, 900 if quiet else 1900), b, i * 4 / many)

    # the pendulum: on one and on three, whatever else is going on
    for b in range(bars):
        for bt, f in ((0, 285), (2, 245)):
            if b == 31 and bt == 2:
                continue
            put(block(0.3, r, f, 0.34) + thump(0.3, 82 if bt == 0 else 73, 0.3, 16), b, bt, 1.0 if b < 8 or 16 <= b < 24 else 0.7)

    # the typewriter: lines of it, never the same twice, thrown back at the end of each
    for b in range(bars):
        if b in (0, 1, 16, 17):
            continue
        much = 0.36 if b < 8 or 16 <= b < 24 else 0.55
        on = r.random(16) < (0.45 if b < 8 or 16 <= b < 22 else 0.62)
        for i in range(16):
            if b == 31 and i >= 6:
                break
            if on[i] and not (b % 4 == 3 and i >= 12):
                put(key(0.12, r, much * r.uniform(0.6, 1.1)), b, i * 0.25)
        if b % 4 == 3 and b != 31:
            for i in range(8):
                put(iron(0.04, r, 820, 0.10, 90), b, 3 + i * 0.05)
            put(iron(0.2, r, 250, 0.35, 24), b, 3.5)

    # drums: three, three and two, over and over, as the loom has it
    for b in range(8, bars):
        if 16 <= b < 20:
            if b == 16:
                put(drum(49, 1.6, r, 0.7, 0.4, 0.3), b, 0)
            continue
        if 20 <= b < 24:
            put(drum(52, 1.0, r, 0.45 + 0.05 * (b - 20), 0.4, 0.3), b, 0)
            if b == 23:
                for i in range(12):
                    put(drum(66 + 2 * i, 0.35, r, 0.16 + 0.035 * i), b, 1 + i * 0.25)
            continue
        if b == 31:
            put(drum(49, 1.4, r, 0.95), b, 0)
            put(drum(58, 0.6, r, 0.6), b, 1.5)
            continue
        full = b >= 24
        for bt, k, f in ((0, 1, 52), (1.5, 0.75, 58), (3, 0.6, 66)):
            put(drum(f, 0.9, r, 0.66 * k * (1.12 if full else 1)), b, bt)
        for bt in ((2,) if not full else (1, 2, 2.75)):                                           # the beater
            put(iron(0.2, r, 205, 0.4, 24) + band(noise(0.2, r, 0), 300, 3500) * np.exp(-26 * t_(0.2)) * 0.35, b, bt)
        if full:
            for i in range(16):
                put(band(noise(0.06, r, 0), 4500, 11000) * np.exp(-70 * t_(0.06)) * (0.10 if i % 4 == 2 else 0.05), b, i * 0.25)
        if b % 4 == 3:
            for i in range(4):
                put(drum(74 - 6 * i, 0.4, r, 0.42), b, 3 + i * 0.25)
    for b, k in ((8, 0.35), (16, 0.42), (24, 0.5), (28, 0.35)):
        put(toll(82.4, 4.2, r, k, 0.9), b, 0)
    put(sweep(bar * 2, 200, 2600, r, width=0.5, colour=1) * (t_(bar * 2) / (bar * 2)) ** 2 * 0.3 * env(bar * 2, 0.1, 0.03), 22, 0)

    y = verb(y, ((0.053, 0.2), (0.117, 0.15), (0.197, 0.1), (0.33, 0.06)))
    out = y[:n].copy()
    out[:len(y) - n] += y[n:]
    F = np.fft.rfft(out)                                                                        # (a little daylight on the top of it)
    fr = np.fft.rfftfreq(n, 1 / SR)
    out = np.fft.irfft(F * 10 ** (np.interp(np.log(np.maximum(fr, 20)), np.log([20, 45, 80, 500, 1500, 4000, 16000]), [-9, -4, 0, 1, 5, 8, 9]) / 20), n)
    out = np.tanh(out / np.max(np.abs(out)) * 1.8)
    return norm(out - out.mean(), 0.8)


SOUNDS = {
    "page": (s_page, 3, "A page unfolds"), "slip": (s_slip, 2, "A slip of paper slides in"), "notice": (s_notice, 1, "A Prescript arrives"),
    "stamp": (s_stamp, 3, "A stamp comes down"), "grace": (s_grace, 1, "Grace is counted"), "blot": (s_blot, 2, "Ink runs"), "write": (s_write, 4, "A nib scratches"),
    "tear": (s_tear, 2, "Paper tears"), "knock": (s_knock, 1, "A knock at the door"), "unnail": (s_unnail, 1, "A slip is pulled down"),
    "take": (s_take, 2, "Something is taken"), "ash": (s_ash, 1, "Something turns to ash"), "ink": (s_ink, 3, "Someone vanishes in ink"), "bell": (s_bell, 1, "A cracked bell tolls"),
    "swing": (s_swing, 3, "A greatsword swings"), "swing_heavy": (s_swing_heavy, 2, "A greatsword swings wide"), "thrust": (s_thrust, 2, "A greatsword thrusts"),
    "cut": (s_cut, 4, "A greatsword cuts deep"), "cut_quick": (s_cut_quick, 3, "Quick cuts land"), "slam": (s_slam, 2, "A greatsword slams down"),
    "guard": (s_guard, 2, "A greatsword is raised"), "parry": (s_parry, 2, "A blow is turned aside"), "dash": (s_dash, 2, "Someone rushes in"),
    "letters": (s_letters, 2, "Letters burst"), "shield": (s_shield, 3, "Blind faith holds"),
    "brand": (s_brand, 1, "A brand is called"), "brand_burst": (s_brand_burst, 2, "A brand bursts"), "chain": (s_chain, 3, "A chain rattles"),
    "chain_snap": (s_chain_snap, 3, "A chain gives way"), "lock": (s_lock, 2, "A lock shuts"), "unlock": (s_unlock, 1, "The lock falls away"),
    "blade_call": (s_blade_call, 1, "Something vast falls"), "blade_fall": (s_blade_fall, 2, "The Distorted Blade lands"), "blade_end": (s_blade_end, 1, "The Distorted Blade comes down"),
    "club": (s_club, 3, "A Proselyte swings"),
    "esther_swing": (s_esther_swing, 4, "Esther's blade cuts the air"), "esther_hit": (s_esther_hit, 4, "Esther's blade lands"),
    "hubert_swing": (s_hubert_swing, 3, "Hubert swings"), "hubert_hit": (s_hubert_hit, 4, "Hubert's fists land"),
    "gloria_swing": (s_gloria_swing, 3, "Gloria's chain-blade lashes"), "gloria_hit": (s_gloria_hit, 4, "Gloria's chain-blade bites"),
    "release": (s_release, 1, "A Proxy's lock comes off"),
    "unravel": (s_unravel, 1, "Threads come loose"), "born": (s_born, 1, "Something breaks out"), "order": (s_order, 2, "An order is typed"),
    "repair": (s_repair, 1, "A hand is wound back up"), "hands": (s_hands, 2, "Great chains drag"), "fist": (s_fist, 3, "A great hand swings"),
    "claw": (s_claw, 4, "Claws land"), "palm": (s_palm, 2, "A great palm slams down"), "hand_hurt": (s_hand_hurt, 3, "A great hand is struck"),
    "hand_fall": (s_hand_fall, 1, "A great hand falls limp"), "padlock": (s_padlock, 1, "A padlock shuts"), "padlock_open": (s_padlock_open, 1, "A padlock opens"),
    "endure": (s_endure, 1, "Great hands close"),
    "stairs": (s_stairs, 1, "The ground opens"), "arrive": (s_arrive, 1, "A vault echoes"), "pendulum": (s_pendulum, 2, "A pendulum passes"), "loom": (s_loom, 1, "The loom works"),
    "theme": (s_theme, 1, "Yan's fight music"),
}
STREAM = {"theme", "loom"}


def make(job):
    name, v = job
    y = SOUNDS[name][0](21700 + 41 * v + sum(map(ord, name)))
    out = os.path.join(A, "sounds", "index", f"{name}{v + 1}.ogg")
    if name in STREAM:
        # (libsndfile's vorbis writer dies on long clips: through ffmpeg instead)
        wav = out[:-4] + ".tmp.wav"
        sf.write(wav, y.astype(np.float32), SR, subtype="PCM_16")
        subprocess.run([FFMPEG, "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "5", out], check=True)
        os.remove(wav)
    else:
        sf.write(out, y.astype(np.float32), SR, format="OGG", subtype="VORBIS")
    return f"index.{name}{v + 1}: {len(y) / SR:.2f}s peak {np.max(np.abs(y)):.2f}{'' if np.isfinite(y).all() else '  NOT FINITE'}"


if __name__ == "__main__":
    only = set(sys.argv[1:]) or set(SOUNDS)
    os.makedirs(os.path.join(A, "sounds", "index"), exist_ok=True)
    with ProcessPoolExecutor(8) as ex:
        for line in ex.map(make, [(k, v) for k in SOUNDS if k in only for v in range(SOUNDS[k][1])]):
            print(line)
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for k, (_, many, _) in SOUNDS.items():
        data[f"index.{k}"] = {"subtitle": f"subtitles.{NS}.index.{k}", "sounds": [{"name": f"{NS}:index/{k}{v + 1}", **({"stream": True} if k in STREAM else {})} for v in range(many)]}
    json.dump(data, open(sp, "w", encoding="utf8"), indent=2)
