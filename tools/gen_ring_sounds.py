"""The Ring's sounds (Rufo, the Fauvist Students, the Corridor and its museum, the blood brush, the Docent Identity), synthesized:
never the game's audio.

    python tools/gen_ring_sounds.py   (from the project folder)

  ring.claw        the bear paw raking through the air: a heavy whoosh, three claws tearing
  ring.dash        a low rush through them, a wet smear trailing          ring.splat      paint thrown off a hit
  ring.slam        the paw driven into the floor: a boom, the floor cracking, paint
  ring.punch       the giant paw's punch                                   ring.threads    red threads drawn taut
  ring.swell       the arm swelling red: a heartbeat speeding, a rumble rising
  ring.critique    the cuts coming late: a brush flick, a sour glassy chord
  ring.counter     the stance taking a blow                                ring.palette    Palette Vibrante forming
  ring.growl       a beast's growl behind the decorum                      ring.howl       the wolf mask's howl
  ring.mask        the mask strapped on
  ring.door_open / door_close / door_break   the Corridor's white door       ring.alarm      the museum's bell
  ring.coil        a coil added to the Ring                                ring.crack      the Ring cracking
  ring.brush       a wet stroke                ring.fill   blood drawn up into the brush      ring.sign   a signature
  ring.grade_good / grade_mid / grade_bad      the Students' verdict
  ring.wing        a bird Student's wings      ring.death  Rufo bursting into paint
  ring.theme       our own Rufo fight loop: a fierce waltz in E minor, pizzicato, a bowed line, brass stabs
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, SR
from gen_scorched_sounds import sweep, crackle, env
from gen_toad_sounds import tine, thump, finish, ROOM
from gen_mirror_sounds import tick, clank, string, shards, HALL
from gen_mountain_sounds import glide_voice, bubbles, breath, VOWELS
import gen_middle_sounds as gm

saw = gm.saw
whoosh = gm.whoosh
smack = gm.smack
GALLERY = ((0.05, 0.34), (0.12, 0.25), (0.21, 0.18), (0.34, 0.12), (0.52, 0.08), (0.8, 0.05))     # high white halls


def pad(y, d):
    n = len(t_(d))
    return np.concatenate([y, np.zeros(max(0, n - len(y)))])[:n]


def rake(d, r, k=1.0):
    """Three claws tearing in quick succession: bright scratches falling in pitch."""
    y = np.zeros(len(t_(d)))
    for i in range(3):
        ln = 0.09
        f0 = 5200 - 700 * i + r.uniform(-300, 300)
        s = sweep(ln, f0, f0 * 0.45, r, width=0.35, colour=0) * env(ln, 0.004, ln * 0.7)
        at(y, s * (0.9 - 0.15 * i), 0.025 * i)
    return y * k


def wet(d, r, k=1.0, lo=120, hi=1600):
    """Something thick and wet thrown: a slop and a few gloops."""
    t = t_(d)
    y = band(noise(d, r, 1), lo, hi) * np.exp(-14 * t) * 0.8
    y += bubbles(d, r, 35, 180, 650)[:len(y)] * 0.35
    return y * env(d, 0.003, d * 0.5) * k


# ---------------------------------------------------------------- the claw and the paint
def s_claw(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = whoosh(0.45, r, 220 + r.uniform(0, 80), 1800, 1.0)
    y = pad(y, d)
    at(y, rake(0.2, r, 0.55), 0.17)
    return finish(y, ROOM, 0.85, 0.12)


def s_dash(seed):
    r = np.random.default_rng(seed)
    d = 0.75
    y = pad(whoosh(0.5, r, 120 + r.uniform(0, 40), 1400, 1.1, colour=1), d)
    at(y, band(noise(0.4, r, 1), 200, 900) * env(0.4, 0.02, 0.3) * 0.3, 0.0)              # the rush of her coat
    at(y, wet(0.35, r, 0.35), 0.3)
    return finish(y, ROOM, 0.85, 0.15)


def s_splat(seed):
    r = np.random.default_rng(seed)
    d = 0.45
    y = smack(d, r, 90 + r.uniform(-10, 10), 0.8, 200, 2500, 24)
    at(y, wet(0.38, r, 0.8), 0.005)
    return finish(y, ROOM, 0.85, 0.12)


def s_slam(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = np.zeros(len(t_(d)))
    at(y, whoosh(0.3, r, 150, 2200, 0.8), 0.0)
    at(y, thump(1.3, 42, 1.4, 5), 0.25)
    at(y, band(noise(1.2, r, 2), 30, 400) * env(1.2, 0.005, 1.0) * 0.9, 0.25)
    at(y, crackle(0.8, r, 70, 600, 4000) * env(0.8, 0.005, 0.6) * 0.6, 0.27)               # the floor cracking
    at(y, wet(0.6, r, 0.7), 0.28)
    at(y, rake(0.2, r, 0.4), 0.22)
    return finish(y, ROOM, 0.92, 0.4)


def s_punch(seed):
    r = np.random.default_rng(seed)
    d = 1.3
    y = np.zeros(len(t_(d)))
    at(y, whoosh(0.28, r, 100, 1600, 1.0), 0.0)
    at(y, smack(0.9, r, 55, 1.4, 150, 2000, 7), 0.24)
    at(y, band(noise(0.9, r, 2), 25, 300) * env(0.9, 0.005, 0.8) * 0.8, 0.24)
    at(y, wet(0.5, r, 0.6), 0.26)
    return finish(y, ROOM, 0.92, 0.35)


def s_threads(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    t = t_(d)
    # a taut fibre pulled: a bowed creak climbing, a squeak at the top
    f = 330 * (1 + 0.6 * (t / d) ** 1.5)
    ph = 2 * np.pi * np.cumsum(f) / SR
    grain = 1 + 0.6 * band(noise(d, r, 0), 30, 120) * 4
    y = band(np.sin(ph) * grain + 0.4 * np.sin(2 * ph) * grain, 200, 4000) * env(d, 0.08, 0.2) * 0.45
    y += band(noise(d, r, 0), 2500, 7000) * env(d, 0.1, 0.3) * 0.1
    at(y, string(990 + r.uniform(-60, 60), 0.3, r, 0.4, 5), d - 0.32)
    return finish(y, ROOM, 0.8, 0.2)


def s_swell(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    y = np.zeros(len(t_(d)))
    s, gap = 0.0, 0.42
    while s < d - 0.25:                                                                       # a heartbeat speeding up
        at(y, thump(0.25, 48, 1.0, 16), s)
        at(y, thump(0.2, 44, 0.6, 18), s + 0.12)
        s += gap
        gap = max(0.17, gap * 0.8)
    t = t_(d)
    y += band(noise(d, r, 2), 30, 260) * (t / d) ** 2 * 0.8                                   # the rumble rising
    y += sweep(d, 200, 1200, r, width=0.4, colour=1) * (t / d) ** 3 * 0.35
    return finish(y, ROOM, 0.88, 0.2)


def s_critique(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = np.zeros(len(t_(d)))
    at(y, sweep(0.12, 5000, 1500, r, width=0.4, colour=0) * env(0.12, 0.005, 0.08) * 0.6, 0.0)   # the brush flicked
    for i, f in enumerate((660.0, 933.4, 990.0)):                                              # a sour chord, glassy
        at(y, tine(f, 1.3, 0.45, 2.5), 0.05 + 0.015 * i)
    at(y, shards(1.0, r, 8, 3000, 7000, k=0.3), 0.08)
    return finish(y, GALLERY, 0.8, 0.4)


def s_counter(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = smack(d, r, 70, 1.0, 150, 1800, 20)
    at(y, rake(0.2, r, 0.35), 0.03)
    return finish(y, ROOM, 0.85, 0.15)


def s_palette(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = np.zeros(len(t_(d)))
    for i, f in enumerate((523.3, 659.3, 784.0, 1046.5)):                                     # bright, all at once
        at(y, tine(f, 1.1, 0.35, 3.0), 0.03 * i)
    at(y, wet(0.5, r, 0.6), 0.0)
    at(y, sweep(0.8, 1500, 7000, r, width=0.3, colour=0) * env(0.8, 0.05, 0.6) * 0.2, 0.05)
    return finish(y, GALLERY, 0.85, 0.35)


# ---------------------------------------------------------------- her voice (no words: the words are in chat)
UH = ((380, 110), (900, 150), (2300, 210))


def s_growl(seed):
    r = np.random.default_rng(seed)
    d = 0.9 + r.uniform(0, 0.3)
    y = glide_voice(92 + r.uniform(-6, 6), 78, d, r, UH, vib=7, att=0.08, rel=0.3, rough=0.12) * 0.8
    y += glide_voice(46, 40, d, r, UH, vib=4, att=0.1, rel=0.3, rough=0.2) * 0.4                # the chest under it
    y += band(noise(d, r, 0), 600, 3000) * env(d, 0.06, 0.3) * 0.12
    return finish(y, ROOM, 0.85, 0.25)


def s_howl(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    t = t_(d)
    up, hold = 0.5, 1.5
    f = np.where(t < up, 330 + 230 * (t / up), np.where(t < hold, 560 - 30 * ((t - up) / (hold - up)), 530 - 230 * np.clip((t - hold) / (d - hold), 0, 1) ** 1.3))
    f = f * (1 + 0.01 * np.sin(2 * np.pi * 5.5 * t))
    ph = 2 * np.pi * np.cumsum(f) / SR
    y = (np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.12 * np.sin(3 * ph)) * env(d, 0.15, 0.7) * 0.6
    y += band(noise(d, r, 0), 700, 2500) * env(d, 0.15, 0.7) * 0.06                            # breath in it
    return finish(y, GALLERY, 0.85, 0.6)


def s_mask(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    y = np.zeros(len(t_(d)))
    at(y, band(noise(0.35, r, 1), 300, 2200) * env(0.35, 0.05, 0.2) * 0.5, 0.0)               # the leather strap drawn
    at(y, string(180, 0.3, r, 0.25, 8), 0.05)                                                  # its creak
    at(y, clank(0.25, r, 2400, 0.55), 0.42)                                                    # the buckle
    at(y, clank(0.2, r, 3100, 0.4), 0.5)
    at(y, thump(0.3, 70, 0.4, 25), 0.42)
    return finish(y, ROOM, 0.8, 0.2)


# ---------------------------------------------------------------- the Corridor and the museum
def door_tone(d, k=1.0):
    """The Corridor's hum: a low pure chord, as if the hall answered."""
    t = t_(d)
    return sum(np.sin(2 * np.pi * f * t) * a for f, a in ((110.0, 0.5), (164.8, 0.3), (220.0, 0.2))) * env(d, d * 0.3, d * 0.5) * k


def s_door_open(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    y = np.zeros(len(t_(d)))
    at(y, clank(0.25, r, 1400, 0.5), 0.0)                                                      # the latch
    cr = sweep(0.9, 180, 420, r, width=0.25, colour=1) * (1 + 0.8 * np.sin(2 * np.pi * 23 * t_(0.9))) * env(0.9, 0.1, 0.3)
    at(y, cr * 0.4, 0.1)                                                                       # the hinge, slow
    at(y, door_tone(1.6, 0.35), 0.2)
    return finish(y, GALLERY, 0.85, 0.4)


def s_door_close(seed):
    r = np.random.default_rng(seed)
    d = 1.3
    y = np.zeros(len(t_(d)))
    at(y, thump(0.6, 60, 1.0, 9), 0.0)
    at(y, band(noise(0.3, r, 1), 100, 1200) * np.exp(-25 * t_(0.3)) * 0.6, 0.0)
    at(y, clank(0.25, r, 1700, 0.5), 0.08)
    at(y, door_tone(1.1, 0.25), 0.05)
    return finish(y, GALLERY, 0.88, 0.35)


def s_door_break(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    y = np.zeros(len(t_(d)))
    at(y, thump(0.8, 50, 1.3, 7), 0.0)
    at(y, crackle(1.2, r, 140, 800, 5000) * env(1.2, 0.003, 1.0) * 0.8, 0.0)                    # the wood splitting
    at(y, band(noise(1.0, r, 1), 80, 1500) * env(1.0, 0.005, 0.8) * 0.6, 0.0)
    for i in range(5):                                                                         # pieces falling
        at(y, smack(0.2, r, 120 + 30 * i, 0.3, 300, 2500, 35), 0.35 + i * r.uniform(0.08, 0.16))
    at(y, door_tone(1.2, 0.2) * np.linspace(1, 0.3, len(t_(1.2))), 0.0)
    return finish(y, GALLERY, 0.9, 0.5)


def s_alarm(seed):
    r = np.random.default_rng(seed)
    d = 3.2
    y = np.zeros(len(t_(d)))
    for i in range(3):                                                                         # a gallery bell, struck three times
        s = i * 0.9
        at(y, tine(392.0, 2.0, 0.55, 1.4), s)
        at(y, tine(554.4, 2.0, 0.35, 1.6), s + 0.01)                                          # (a tritone over it: wrong)
        at(y, tine(196.0, 2.0, 0.3, 1.2), s)
        at(y, clank(0.2, r, 1100, 0.3), s)
    return finish(y, GALLERY, 0.88, 0.8)


def s_coil(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = np.zeros(len(t_(d)))
    for i in range(6):                                                                         # the band wound round, ticking up
        at(y, clank(0.12, r, 1800 + 260 * i, 0.35 + 0.05 * i), 0.06 * i)
    for i, f in enumerate((783.99, 987.77, 1174.66)):
        at(y, tine(f, 1.2, 0.4, 2.2), 0.42 + 0.08 * i)
    return finish(y, GALLERY, 0.85, 0.4)


def s_crack(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    y = np.zeros(len(t_(d)))
    at(y, tick(0.1, r, 1500, 9000, 1.3), 0.0)
    at(y, clank(0.4, r, 1300, 0.8), 0.0)
    at(y, tine(1046.5, 0.9, 0.3, 3), 0.02)
    at(y, tine(1108.7, 0.9, 0.3, 3), 0.02)                                                     # a ring with a flaw in it
    at(y, shards(0.8, r, 6, 3000, 8000, k=0.4), 0.05)
    return finish(y, ROOM, 0.85, 0.35)


# ---------------------------------------------------------------- the brush and the canvas
def s_brush(seed):
    r = np.random.default_rng(seed)
    d = 0.35
    t = t_(d)
    y = band(noise(d, r, 1), 300, 3500) * np.sin(np.pi * t / d) ** 1.5 * 0.6
    y += band(noise(d, r, 0), 3000, 7000) * np.sin(np.pi * t / d) ** 3 * 0.12                 # the bristles
    y += bubbles(d, r, 25, 250, 700)[:len(y)] * 0.15
    return finish(y, ROOM, 0.6, 0.1)


def s_fill(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = sweep(d, 150, 700, r, width=0.4, colour=1) * env(d, 0.05, 0.3) * 0.5
    y += bubbles(d, r, 40, 200, 800)[:len(y)] * 0.5
    return finish(y, ROOM, 0.7, 0.2)


def s_sign(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    y = np.zeros(len(t_(d)))
    s = 0.0
    for i in range(5):                                                                         # a nib's scratches, then the flourish
        ln = r.uniform(0.06, 0.12) if i < 4 else 0.25
        at(y, band(noise(ln, r, 0), 2500, 8000) * env(ln, 0.005, ln * 0.4) * 0.4, s)
        s += ln + r.uniform(0.02, 0.05)
    return finish(y, ROOM, 0.6, 0.15)


def s_grade_good(seed):
    d = 1.4
    y = np.zeros(len(t_(d)))
    for i, f in enumerate((523.3, 659.3, 784.0, 1046.5)):
        at(y, tine(f, 1.0, 0.45, 2.6), 0.09 * i)
    return finish(y, GALLERY, 0.75, 0.35)


def s_grade_mid(seed):
    d = 1.0
    y = np.zeros(len(t_(d)))
    at(y, tine(587.3, 0.8, 0.45, 3), 0.0)
    at(y, tine(523.3, 0.8, 0.45, 3), 0.14)
    return finish(y, GALLERY, 0.7, 0.3)


def s_grade_bad(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    t = t_(d)
    y = (saw(98, d) + saw(103.8, d)) * env(d, 0.01, 0.6) * 0.25                                # a flat, sour buzz
    y = band(y, 60, 1200)
    at(y, thump(0.5, 55, 0.6, 10), 0.0)
    return finish(y, ROOM, 0.75, 0.3)


# ---------------------------------------------------------------- the Students, her end
def s_wing(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = np.zeros(len(t_(d)))
    for i in range(3):
        ln = 0.16
        at(y, band(noise(ln, r, 1), 150, 1500) * np.sin(np.pi * t_(ln) / ln) ** 2 * (0.7 - 0.15 * i), i * 0.16)
    return finish(y, ROOM, 0.75, 0.15)


def s_death(seed):
    r = np.random.default_rng(seed)
    d = 3.0
    y = np.zeros(len(t_(d)))
    at(y, glide_voice(170, 95, 0.9, r, VOWELS[0], vib=5, att=0.03, rel=0.5, rough=0.05) * 0.45, 0.0)   # a last breath out
    at(y, thump(1.2, 45, 1.2, 4), 0.55)
    at(y, wet(1.4, r, 1.0, 100, 2000), 0.55)                                                    # paint, everywhere
    at(y, sweep(1.6, 2500, 300, r, width=0.5, colour=1) * env(1.6, 0.02, 1.2) * 0.35, 0.55)
    at(y, bubbles(1.5, r, 30, 150, 500) * 0.3, 0.9)
    return finish(y, GALLERY, 0.9, 0.9)


# ---------------------------------------------------------------- her fight's loop
def pluck(f, d, k=1.0):
    """A pizzicato string: a quick, woody pluck."""
    t = t_(d)
    y = sum(np.sin(2 * np.pi * f * h * t) / h * np.exp(-(9 + 4 * h) * t) for h in range(1, 6))
    return y * np.minimum(1, t * 800) * k


def bowed(f, d, k=1.0):
    """A bowed line: a saw with vibrato coming in late, filtered warm."""
    t = t_(d)
    vib = 1 + 0.006 * np.sin(2 * np.pi * 5.8 * t) * np.minimum(1, t / 0.25)
    ph = np.cumsum(f * vib) / SR
    y = 2 * (ph % 1) - 1
    return band(y, 180, 3500) * env(d, 0.06, min(0.12, d * 0.3)) * k


def s_theme(seed):
    """A fierce waltz, 3/4 at 168 bpm, E minor, 16 bars: pizzicato oom-pah-pah, timpani, brass stabs on the off-beats, a bowed
    line over it that climbs and breaks. Our own tune. Seamless."""
    r = np.random.default_rng(seed)
    bpm = 168
    beat = 60 / bpm
    bars = 16
    d = bars * 3 * beat
    n = len(t_(d))
    y = np.zeros(n)
    E2, B1, C2, D2, A1, G2, Fs2 = 82.41, 61.74, 65.41, 73.42, 55.0, 98.0, 92.5
    roots = [E2, E2, C2, C2, A1, A1, B1, B1, E2, E2, G2, G2, A1, C2, B1, B1]
    chord = {E2: (164.8, 196.0, 246.9), C2: (130.8, 164.8, 196.0), A1: (110.0, 130.8, 164.8), B1: (123.5, 155.6, 185.0),
             G2: (146.8, 196.0, 246.9)}
    melody = [  # (bar, beat, beats, Hz): our own line
        (0, 0, 2, 329.6), (0, 2, 1, 370.0), (1, 0, 3, 392.0),
        (2, 0, 1, 392.0), (2, 1, 1, 370.0), (2, 2, 1, 329.6), (3, 0, 3, 261.6),
        (4, 0, 2, 293.7), (4, 2, 1, 329.6), (5, 0, 2, 261.6), (5, 2, 1, 246.9),
        (6, 0, 3, 246.9), (7, 0, 1, 311.1), (7, 1, 1, 370.0), (7, 2, 1, 440.0),
        (8, 0, 2, 493.9), (8, 2, 1, 440.0), (9, 0, 2, 392.0), (9, 2, 1, 370.0),
        (10, 0, 2, 392.0), (10, 2, 1, 440.0), (11, 0, 3, 493.9),
        (12, 0, 1, 523.3), (12, 1, 1, 493.9), (12, 2, 1, 440.0), (13, 0, 2, 392.0), (13, 2, 1, 329.6),
        (14, 0, 2, 370.0), (14, 2, 1, 311.1), (15, 0, 3, 329.6),
    ]
    kd = 0.5
    timp = lambda f: (np.sin(2 * np.pi * np.cumsum(f * (1 + 0.12 * np.exp(-25 * t_(kd)))) / SR) * np.exp(-6 * t_(kd))
                      + band(noise(kd, r, 1), 80, 500) * np.exp(-30 * t_(kd)) * 0.3)
    for bar in range(bars):
        root = roots[bar]
        s0 = bar * 3 * beat
        at(y, pluck(root, beat * 0.95, 0.55), s0)                                               # oom
        at(y, pluck(root * 2, beat * 0.9, 0.2), s0)
        for b in (1, 2):                                                                        # pah pah
            for f in chord[root]:
                at(y, pluck(f, beat * 0.8, 0.13), s0 + b * beat)
        at(y, timp(root * (2 if root < 70 else 1)) * 0.55, s0)
        if bar % 4 == 3:                                                                        # brass stabs, the last two beats
            for b in (1, 2):
                ln = beat * 0.6
                br = sum(saw(f, ln, dt) for f in chord[root] for dt in (-0.004, 0.0, 0.005))
                at(y, band(br, 150, 2800) * env(ln, 0.01, ln * 0.6) * 0.05, s0 + b * beat)
        if bar == 15:                                                                           # a timpani roll into the top
            for i in range(6):
                at(y, timp(E2 * 2) * (0.15 + 0.05 * i), s0 + beat + i * beat / 3)
    for bar, b, ln, f in melody:
        at(y, bowed(f, ln * beat * 0.98, 0.14), (bar * 3 + b) * beat)
        at(y, bowed(f / 2, ln * beat * 0.98, 0.06), (bar * 3 + b) * beat)                     # doubled an octave down
    yy = np.concatenate([y, y])
    yy = verb(yy, ((0.05, 0.22), (0.12, 0.15), (0.21, 0.09), (0.34, 0.05)))
    y = yy[n:]
    return norm(y, 0.8)


SOUNDS = {
    "ring": {
        "claw": (s_claw, 3), "dash": (s_dash, 3), "splat": (s_splat, 3), "slam": (s_slam, 1), "punch": (s_punch, 1),
        "threads": (s_threads, 2), "swell": (s_swell, 1), "critique": (s_critique, 1), "counter": (s_counter, 1),
        "palette": (s_palette, 1), "growl": (s_growl, 2), "howl": (s_howl, 1), "mask": (s_mask, 1),
        "door_open": (s_door_open, 1), "door_close": (s_door_close, 1), "door_break": (s_door_break, 1), "alarm": (s_alarm, 1),
        "coil": (s_coil, 1), "crack": (s_crack, 1), "brush": (s_brush, 2), "fill": (s_fill, 1), "sign": (s_sign, 1),
        "grade_good": (s_grade_good, 1), "grade_mid": (s_grade_mid, 1), "grade_bad": (s_grade_bad, 1),
        "wing": (s_wing, 2), "death": (s_death, 1), "theme": (s_theme, 1),
    },
}

if __name__ == "__main__":
    gm.SOUNDS = SOUNDS
    gm.STREAM = {"theme"}
    gm.main()
