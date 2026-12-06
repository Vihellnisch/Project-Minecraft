"""The Blubbering Toad's sounds and Cavernous Wailing's, synthesized (no game audio is shipped). The toad is a huge stone toad that
never stops crying: a low croaking voice (a pulsed throat, "croo-hoo"), wet hitching sobs, blue resin squelching and gushing, its
stone body thudding; the cave drips and echoes. The gear is its rock and resin: Tremor a rumbling quake, the croak a bass wave.

    python tools/gen_toad_sounds.py   (from the project folder)

  toad.sob         idle crying, wet hitching croaks          toad.croohoo     its cry, "croo-hoo" (Croohoo, and waking)
  toad.wake        a long sob swelling into its cry           toad.wail        "Who will stop its cry": a long rising wail
  toad.wail_pulse  the wail throbbing on                      toad.cry_stopped the wail choked off, stone cracking
  toad.cry_fills   its cry fills the cave                     toad.tongue      the tongue lashing out
  toad.slap        the tongue slapping down                   toad.gloomy      a soft heavy slap (Gloomy Slap)
  toad.eye_smash   an eye smashing down (Melty Eyeball)       toad.gush        resin gushing (Gushing Gloom)
  toad.weight_rise both eyes rising (Eyeball Weight)          toad.weight_slam both eyes slamming down
  toad.clash       Eyeball Weight fails                       toad.hop         its stone body landing
  toad.grab        the tongue grabs                           toad.gulp        a swallow
  toad.spit        spat out, drenched                         toad.eye_hurt    an eye struck, a whimper
  toad.eye_break   an eye bursts                              toad.hurt        its stone body struck, a sob
  toad.death       a last long sob                            toad.melt        its body melting into resin
  toad.shrink      shrinking into its egg                     toad.offer       it offers its eye
  toad.drip        resin dripping in the cave                 toad.cave        the cave: far sobbing, echoing
  cavernous_wailing.hit          the maul's stone blow        cavernous_wailing.sob          Hong Lu's: it sobs
  cavernous_wailing.slam         Sinclair's: the swing round  cavernous_wailing.bubble_sob   the bubble sobbing
  cavernous_wailing.blob_burst   Hong Lu's bubble bursts      cavernous_wailing.ground_burst Sinclair's burst
  cavernous_wailing.tremor_burst a Tremor Burst               cavernous_wailing.bubble_pop   a Blubberbubble pops
  cavernous_wailing.gift         the gift answers a blow      cavernous_wailing.croak        Endless Croohoo
  cavernous_wailing.reverb       Reverb: the bass croak
"""
import json
import os

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, bell, bloop, SR
from gen_scorched_sounds import sweep, crackle, env
from gen_mountain_sounds import glide_voice, bubbles, crunch, VOWELS

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
CAVE = ((0.05, 0.42), (0.11, 0.33), (0.19, 0.26), (0.3, 0.19), (0.46, 0.13), (0.7, 0.08), (1.0, 0.04))
ROOM = ((0.03, 0.3), (0.07, 0.2), (0.12, 0.12), (0.19, 0.07))
OO, OH, AH = VOWELS[2], VOWELS[1], VOWELS[0]
UH = ((380, 110), (900, 150), (2300, 210))


# ---------------------------------------------------------------- the toad's voice and its wet
def croak(f0, f1, d, r, vowel=OO, pulse=24.0, k=1.0, rough=0.08, att=0.05, rel=0.15):
    """The toad's throat: a low voice gliding, chopped by a fast pulse (a croak's buzz), a little rough."""
    t = t_(d)
    v = glide_voice(f0, f1, d, r, vowel, vib=4.0, att=att, rel=rel, rough=rough)
    pr = pulse * (1 + 0.15 * np.sin(2 * np.pi * 1.3 * t))
    ph = 2 * np.pi * np.cumsum(pr) / SR
    chop = 0.35 + 0.65 * (0.5 + 0.5 * np.sin(ph)) ** 2
    sub = np.sin(2 * np.pi * np.cumsum(f0 * (f1 / f0) ** (t / d) * 0.5) / SR) * 0.35 * env(d, att, rel)
    return band(v * chop + sub, 35, 3500) * env(d, min(att, 0.03), min(rel, 0.05)) * k   # (enveloped again: the filter's ringing ends at zero)


def hitch(r, k=0.25):
    """A wet hitching breath in."""
    d = 0.16
    return band(noise(d, r, 1), 500, 3500) * env(d, 0.04, 0.05) * k


def squelch(d, r, lo=70, hi=1600, k=1.0):
    """Something wet and heavy: a low gloop, mud-like noise, little bubbles."""
    t = t_(d)
    y = bloop(r.uniform(160, 220), r.uniform(50, 70), min(d, 0.35), 1.0)
    y = np.concatenate([y, np.zeros(max(0, len(t) - len(y)))])[:len(t)]
    y += band(noise(d, r, 1), lo, hi) * np.exp(-9 * t) * 0.9
    y += bubbles(d, r, 25, 120, 600) * np.exp(-4 * t) * 0.4
    return y * k


def splat(d, r, k=1.0, big=1.0):
    """Resin hitting the ground: a wet slap, a thump under it, droplets after."""
    t = t_(d)
    y = band(noise(d, r, 0), 300, 6000) * np.exp(-30 * t) * 1.2
    y += band(noise(d, r, 1), 80, 1200) * np.exp(-10 / big * t) * 1.0
    y += thump(d, 55 / big ** 0.3, 1.0 * big, 7 / big)
    for _ in range(int(8 * big)):
        at(y, bloop(r.uniform(500, 1200), r.uniform(1500, 2800), 0.06, r.uniform(0.1, 0.3)), r.uniform(0.05, d * 0.7))
    return y * k


def pad(y, d):
    """y, padded (or cut) to exactly d seconds."""
    n = len(t_(d))
    return np.concatenate([y, np.zeros(max(0, n - len(y)))])[:n]


def tine(f, d, k=1.0, decay=3.0):
    """A bell that fades right out by its end (no click when it's cut)."""
    return bell(f, d, k=k, decay=decay) * env(d, 0.001, d * 0.4)


def thump(d, f=50, k=1.0, decay=6.0):
    t = t_(d)
    return (np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * f * 1.9 * t) * np.exp(-3 * t)) * np.exp(-decay * t) * np.minimum(1, t * 300) * k


def stone(d, r, k=1.0, f=60):
    """Stone struck: a dull crack, grit, a deep knock."""
    t = t_(d)
    y = band(noise(d, r, 1), 150, 2500) * np.exp(-28 * t) * 1.2
    y += crunch(d, r, 90) * np.exp(-9 * t) * 0.6
    y += thump(d, f, 1.0, 9)
    return y * k


def quake(d, r, k=1.0):
    """The ground shaking: a deep rumble swelling and settling, rocks grinding."""
    t = t_(d)
    y = band(noise(d, r, 2), 20, 180) * (0.7 + 0.3 * np.sin(2 * np.pi * 9 * t)) * env(d, 0.03, d * 0.7) * 1.5
    y += crunch(d, r, 60) * env(d, 0.02, d * 0.6) * 0.5
    return y * k


def gloop_stream(d, r, k=1.0):
    """Resin pouring: a thick gurgling stream."""
    t = t_(d)
    y = band(noise(d, r, 1), 150, 1800) * (0.7 + 0.3 * np.sin(2 * np.pi * 7 * t)) * 0.8
    y += bubbles(d, r, 45, 100, 500) * 0.7
    return y * k


def finish(y, taps=CAVE, peak=0.9, out=0.3):
    return fade(norm(verb(y, taps), peak), out)


# ---------------------------------------------------------------- the toad
def sob(seed):
    r = np.random.default_rng(seed)
    d = 3.0
    y = np.zeros(int(d * SR))
    s = 0.05
    for i in range(r.integers(2, 4)):
        at(y, hitch(r), s)
        f = r.uniform(95, 120)
        at(y, croak(f, f * 0.8, r.uniform(0.35, 0.55), r, OO if i % 2 else UH, k=0.9 - 0.15 * i), s + 0.16)
        s += r.uniform(0.75, 0.95)
    y += bubbles(d, r, 6, 150, 500) * 0.15
    return finish(y, out=0.8)


def croohoo(seed):
    r = np.random.default_rng(seed)
    d = 2.4
    y = np.zeros(int(d * SR))
    f = r.uniform(90, 110)
    at(y, croak(f, f * 1.35, 0.55, r, OO, pulse=28, k=1.0), 0.0)                                    # "croo"
    at(y, croak(f * 1.3, f * 0.85, 0.9, r, OO, pulse=18, k=0.85, rough=0.04, att=0.08, rel=0.5), 0.5)   # "hoo", breathy, falling
    at(y, band(noise(0.9, r, 1), 300, 1500) * env(0.9, 0.1, 0.5) * 0.15, 0.5)
    return finish(y, out=0.8)


def wake(seed):
    r = np.random.default_rng(seed)
    d = 3.6
    y = np.zeros(int(d * SR))
    at(y, stone(0.8, r, 0.6, 45), 0)                                                                 # its bulk shifting
    at(y, quake(1.4, r, 0.5), 0)
    for i, s in enumerate((0.3, 0.75, 1.1)):
        at(y, hitch(r, 0.3), s)
        at(y, croak(85 + i * 8, 80 + i * 10, 0.3, r, UH, k=0.6 + 0.1 * i), s + 0.15)
    at(y, croohoo(seed + 1) * 0.9, 1.5)
    return finish(y, out=1.0)


def wail(seed):
    r = np.random.default_rng(seed)
    d = 4.5
    t = t_(d)
    y = croak(90, 170, d, r, AH, pulse=30, k=1.0, rough=0.15, att=0.4, rel=0.8)                      # rising, anguished
    y += croak(60, 110, d, r, OO, pulse=22, k=0.6, rough=0.2, att=0.6, rel=0.8)
    y += band(noise(d, r, 2), 25, 120) * env(d, 1.0, 1.0) * 0.5                                       # the cave trembling with it
    y *= 0.8 + 0.2 * np.sin(2 * np.pi * 2.2 * t)
    return finish(y, peak=0.95, out=1.0)


def wail_pulse(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    y = croak(130, 120, 0.6, r, AH, pulse=30, k=0.8, rough=0.15)
    y = pad(y, d)
    y += thump(d, 38, 0.8, 5)
    return finish(y, out=0.4)


def cry_stopped(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    y = np.zeros(int(d * SR))
    at(y, croak(150, 70, 0.35, r, AH, k=1.0, rough=0.25, rel=0.05), 0)                               # choked off
    at(y, stone(1.2, r, 1.3, 50), 0.25)
    at(y, crackle(1.2, r, rate=120, lo=800, hi=5000) * env(1.2, 0.01, 0.8) * 0.6, 0.25)
    at(y, croak(80, 60, 1.0, r, UH, k=0.45, rough=0.1, att=0.2, rel=0.6), 0.9)                       # a dazed groan
    return finish(y, out=0.6)


def cry_fills(seed):
    r = np.random.default_rng(seed)
    d = 4.0
    y = croak(140, 90, 2.8, r, AH, pulse=26, k=1.2, rough=0.2, att=0.05, rel=1.2)
    y = pad(y, d)
    y += thump(d, 30, 1.5, 1.6)
    y += sweep(d, 200, 2500, r, width=0.6) * env(d, 0.05, 2.5) * 0.5                                  # the wave of it washing over
    return finish(verb(y, CAVE), peak=0.95, out=1.4)


def tongue(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    y = sweep(d, 300, 3000, r, width=0.5, curve=0.6) * env(d, 0.02, 0.4) * 1.1                       # a wet whip out
    y += band(noise(d, r, 1), 400, 3000) * env(d, 0.01, 0.3) * 0.3
    at(y, bloop(300, 900, 0.1, 0.5), 0.02)
    return finish(y, ROOM, out=0.2)


def slap(seed):
    r = np.random.default_rng(seed)
    return finish(splat(1.0, r, 1.0, 1.0), out=0.4)


def gloomy(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    y = squelch(d, r, 60, 900, 1.0) + thump(d, 45, 0.9, 6)
    at(y, croak(95, 75, 0.5, r, UH, k=0.4), 0.15)                                                    # it sobs as it slaps
    return finish(y, out=0.4)


def eye_smash(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = splat(d, r, 1.2, 1.6)
    at(y, sweep(0.35, 1500, 300, r, width=0.5) * env(0.35, 0.2, 0.05) * 0.5, 0)
    return finish(y, peak=0.95, out=0.5)


def gush(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    y = gloop_stream(d, r, 1.0) * env(d, 0.05, 0.25)
    return finish(y, ROOM, out=0.2)


def weight_rise(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    y = np.zeros(int(d * SR))
    for i, s in enumerate((0.0, 0.55, 1.05, 1.5, 1.9)):                                               # throbs quickening
        at(y, thump(0.4, 42, 1.0 + 0.1 * i, 9), s)
        at(y, squelch(0.3, r, 80, 800, 0.35), s + 0.05)
    y += sweep(d, 120, 600, r, width=0.6) * env(d, 0.4, 0.3) * 0.35                                   # stretching up
    return finish(y, out=0.3)


def weight_slam(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = splat(d, r, 1.3, 2.4) + thump(d, 32, 1.6, 2.5) + quake(d, r, 0.6)
    return finish(y, peak=0.95, out=0.9)


def clash(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    y = stone(d, r, 1.2, 55)
    at(y, crackle(1.0, r, rate=150, lo=1000, hi=6000) * env(1.0, 0.01, 0.6) * 0.5, 0)
    at(y, croak(170, 90, 0.7, r, AH, k=0.7, rough=0.3), 0.1)                                          # a startled squeal
    return finish(y, out=0.5)


def hop(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    y = thump(d, 40, 1.4, 5) + stone(d, r, 0.5, 45) + squelch(d, r, 60, 700, 0.35)
    return finish(y, out=0.4)


def grab(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = squelch(d, r, 120, 2000, 1.0)
    y += band(noise(d, r, 1), 800, 4000) * np.exp(-12 * t_(d)) * 0.4                                  # sticky
    return finish(y, ROOM, out=0.3)


def gulp(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    y = np.zeros(int(d * SR))
    at(y, bloop(220, 70, 0.4, 1.0), 0.05)
    at(y, bloop(180, 60, 0.35, 0.8), 0.4)
    y += band(noise(d, r, 2), 60, 500) * env(d, 0.1, 0.4) * 0.4
    return finish(y, ROOM, out=0.3)


def spit(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    y = sweep(d, 600, 2500, r, width=0.6) * env(d, 0.01, 0.5) * 0.9                                   # a wet sputter out
    y += splat(d, r, 0.9, 1.0)
    y += bubbles(d, r, 40, 200, 900) * env(d, 0.01, 0.8) * 0.4
    return finish(y, out=0.4)


def eye_hurt(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = squelch(d, r, 150, 2500, 0.8)
    at(y, croak(r.uniform(170, 200), 140, 0.35, r, OO, pulse=32, k=0.6, rough=0.15), 0.05)           # a whimper
    return finish(y, ROOM, out=0.3)


def eye_break(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = np.zeros(int(d * SR))
    at(y, splat(1.4, r, 1.3, 1.5), 0)                                                                 # it bursts
    at(y, crackle(0.6, r, rate=200, lo=2000, hi=8000) * 0.4, 0)
    at(y, croak(200, 110, 1.6, r, AH, pulse=30, k=0.9, rough=0.3, att=0.02, rel=0.9), 0.15)          # and it howls
    return finish(y, peak=0.95, out=0.8)


def hurt(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    y = stone(d, r, 0.9, 55)
    at(y, croak(r.uniform(100, 125), 85, 0.45, r, UH, k=0.55, rough=0.15), 0.06)
    return finish(y, out=0.3)


def death(seed):
    r = np.random.default_rng(seed)
    d = 6.0
    y = np.zeros(int(d * SR))
    for i, s in enumerate((0.0, 0.9, 1.9)):
        at(y, hitch(r, 0.3), s)
        at(y, croak(110 - i * 12, 80 - i * 10, 0.6 + 0.3 * i, r, OO, k=0.9 - 0.2 * i, rough=0.1, rel=0.4), s + 0.15)
    at(y, croak(80, 45, 2.6, r, OO, pulse=14, k=0.5, rough=0.05, att=0.3, rel=1.8), 3.0)             # fading away
    return finish(y, out=2.0)


def melt(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = gloop_stream(d, r, 1.0) * env(d, 0.05, 1.6)
    y += splat(d, r, 0.8, 2.0)
    return finish(y, out=1.0)


def shrink(seed):
    r = np.random.default_rng(seed)
    d = 2.4
    y = sweep(d, 2500, 200, r, width=0.5) * env(d, 0.1, 0.8) * 0.8                                    # sucking down small
    y += bubbles(d, r, 30, 300, 1400) * env(d, 0.05, 1.0) * 0.5
    for i, f in enumerate((1318, 988, 784, 659)):                                                      # a last cold chime as the egg closes
        at(y, tine(f, 1.2, k=0.3, decay=3.0), 1.0 + i * 0.12)
    return finish(y, out=0.8)


def offer(seed):
    r = np.random.default_rng(seed)
    d = 2.0
    y = squelch(1.0, r, 100, 1500, 0.6)
    y = pad(y, d)
    at(y, croak(100, 120, 0.8, r, OO, pulse=16, k=0.6, rough=0.03, att=0.15, rel=0.5), 0.6)           # a soft, gentle croak
    return finish(y, out=0.6)


def drip(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = np.zeros(int(d * SR))
    at(y, bloop(r.uniform(700, 1100), r.uniform(1800, 2600), 0.09, 0.8), 0.02)
    at(y, bloop(r.uniform(300, 450), r.uniform(600, 900), 0.12, 0.4), 0.03)
    return finish(y, CAVE, peak=0.5, out=0.8)


def cave(seed):
    r = np.random.default_rng(seed)
    d = 7.0
    y = band(noise(d, r, 2), 25, 160) * env(d, 2.0, 2.5) * 0.6                                        # the cave's breath
    s = r.uniform(0.8, 1.5)
    while s < d - 2:
        f = r.uniform(85, 110)
        at(y, croak(f, f * 0.8, r.uniform(0.4, 0.7), r, OO, k=0.35, rough=0.06), s)                    # far off, crying
        s += r.uniform(1.0, 1.8)
    for _ in range(4):
        at(y, drip(int(r.integers(1 << 30))) * 0.3, r.uniform(0, d - 1.5))
    y = band(verb(verb(y, CAVE), CAVE), 25, 2500)
    return fade(norm(y, 0.45), 1.5)


# ---------------------------------------------------------------- Cavernous Wailing
def g_hit(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = stone(d, r, 1.0, 60) + squelch(d, r, 120, 1500, 0.25)
    return finish(y, ROOM, out=0.25)


def g_sob(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = np.zeros(int(d * SR))
    at(y, hitch(r, 0.3), 0)
    at(y, croak(150, 120, 0.5, r, OO, pulse=26, k=0.8), 0.15)
    at(y, croak(140, 105, 0.45, r, UH, pulse=22, k=0.6), 0.7)
    return finish(y, ROOM, out=0.4)


def g_slam(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = sweep(d, 150, 1000, r, width=0.6, curve=0.7) * env(d, 0.3, 0.4) * 1.1                         # the heavy stone swung round
    y += squelch(d, r, 100, 1200, 0.5) * env(d, 0.4, 0.6)
    y += bubbles(d, r, 30, 150, 700) * env(d, 0.5, 0.5) * 0.4                                         # the bubble swelling
    return finish(y, ROOM, out=0.4)


def g_bubble_sob(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    f = r.uniform(130, 160)
    y = croak(f, f * 0.8, 0.5, r, OO, pulse=24, k=0.8)
    y = pad(y, d)
    y = band(y, 40, 1400)                                                                              # muffled, in the resin
    y += bubbles(d, r, 10, 150, 500) * 0.25
    return finish(y, ROOM, peak=0.6, out=0.3)


def g_blob_burst(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = np.zeros(int(d * SR))
    at(y, band(noise(0.05, r, 0), 300, 8000) * env(0.05, 0.002, 0.03) * 1.2, 0)                                                 # the skin bursts
    at(y, splat(1.5, r, 1.2, 1.3), 0.01)
    at(y, crackle(0.8, r, rate=120, lo=1500, hi=7000) * 0.4, 0.05)
    return finish(y, ROOM, peak=0.95, out=0.5)


def g_ground_burst(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    y = thump(d, 36, 1.5, 3) + splat(d, r, 1.0, 2.0)
    y += sweep(d, 200, 3000, r, width=0.6) * env(d, 0.02, 1.2) * 0.6                                  # blasting outward
    y += bubbles(d, r, 40, 120, 700) * env(d, 0.05, 1.4) * 0.5
    return finish(y, ROOM, peak=0.95, out=0.7)


def g_tremor_burst(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = quake(d, r, 1.0) + thump(d, 44, 1.3, 4.5)
    at(y, crackle(0.5, r, rate=160, lo=600, hi=4000) * 0.7, 0)                                         # stone cracking loose
    at(y, tine(r.uniform(180, 220), 0.9, k=0.25, decay=5), 0)                                          # a dull seismic ring
    return finish(y, ROOM, peak=0.92, out=0.4)


def g_bubble_pop(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    y = np.zeros(int(d * SR))
    at(y, bloop(400, 1600, 0.12, 1.0), 0)
    at(y, band(noise(0.04, r, 0), 1000, 8000) * env(0.04, 0.002, 0.025) * 0.8, 0)
    at(y, splat(0.9, r, 0.6, 0.7), 0.02)
    return finish(y, ROOM, out=0.3)


def g_gift(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    y = squelch(d, r, 150, 1800, 0.6)
    t = t_(d)
    y += np.sin(2 * np.pi * 110 * t) * env(d, 0.05, 0.6) * 0.3                                        # a low hum, steeling
    return finish(y, ROOM, out=0.3)


def g_croak(seed):
    r = np.random.default_rng(seed)
    d = 1.2
    f = r.uniform(75, 90)
    y = croak(f, f * 0.9, 0.55, r, OO, pulse=20, k=1.0, rough=0.05)
    y = pad(y, d)
    y = band(y, 30, 700)                                                                               # muffled, felt more than heard
    return finish(y, ROOM, peak=0.7, out=0.4)


def g_reverb(seed):
    r = np.random.default_rng(seed)
    d = 3.2
    t = t_(d)
    y = croak(70, 52, 1.6, r, OO, pulse=18, k=1.3, rough=0.08, att=0.03, rel=0.8)
    y = pad(y, d)
    y += np.sin(2 * np.pi * np.cumsum(55 * (0.7 + 0.3 * np.exp(-2 * t))) / SR) * np.exp(-1.6 * t) * np.minimum(1, t * 200) * 1.4   # the bass drop
    y += thump(d, 30, 1.2, 2.0)
    for i in range(3):                                                                                 # the wave rolling out, echoing
        at(y, sweep(1.2, 250, 1800, r, width=0.5) * env(1.2, 0.02, 0.9) * (0.5 - 0.12 * i), 0.05 + i * 0.35)
    return finish(y, CAVE, peak=0.97, out=1.0)


SOUNDS = {
    'toad': {'sob': (sob, 3), 'croohoo': (croohoo, 2), 'wake': (wake, 1), 'wail': (wail, 1), 'wail_pulse': (wail_pulse, 2),
             'cry_stopped': (cry_stopped, 1), 'cry_fills': (cry_fills, 1), 'tongue': (tongue, 2), 'slap': (slap, 2), 'gloomy': (gloomy, 2),
             'eye_smash': (eye_smash, 1), 'gush': (gush, 3), 'weight_rise': (weight_rise, 1), 'weight_slam': (weight_slam, 1),
             'clash': (clash, 1), 'hop': (hop, 2), 'grab': (grab, 1), 'gulp': (gulp, 1), 'spit': (spit, 1), 'eye_hurt': (eye_hurt, 3),
             'eye_break': (eye_break, 1), 'hurt': (hurt, 3), 'death': (death, 1), 'melt': (melt, 1), 'shrink': (shrink, 1),
             'offer': (offer, 1), 'drip': (drip, 4), 'cave': (cave, 2)},
    'cavernous_wailing': {'hit': (g_hit, 3), 'sob': (g_sob, 1), 'slam': (g_slam, 1), 'bubble_sob': (g_bubble_sob, 3),
                          'blob_burst': (g_blob_burst, 1), 'ground_burst': (g_ground_burst, 1), 'tremor_burst': (g_tremor_burst, 2),
                          'bubble_pop': (g_bubble_pop, 2), 'gift': (g_gift, 1), 'croak': (g_croak, 2), 'reverb': (g_reverb, 1)},
}
SUBTITLES = {
    'toad.sob': 'A huge toad sobs', 'toad.croohoo': 'Croohoo...', 'toad.wake': 'The Blubbering Toad wakes, crying',
    'toad.wail': 'The toad wails', 'toad.wail_pulse': 'The wail throbs', 'toad.cry_stopped': 'Its cry is choked off',
    'toad.cry_fills': 'Its cry fills the cave', 'toad.tongue': 'A tongue lashes', 'toad.slap': 'A tongue slaps down',
    'toad.gloomy': 'A gloomy slap', 'toad.eye_smash': 'An eye smashes down', 'toad.gush': 'Resin gushes',
    'toad.weight_rise': 'Its eyes rise, throbbing', 'toad.weight_slam': 'Both eyes slam down', 'toad.clash': 'Eyeball Weight fails',
    'toad.hop': 'A stone body lands', 'toad.grab': 'A tongue grabs', 'toad.gulp': 'Something is swallowed', 'toad.spit': 'Spat out, drenched',
    'toad.eye_hurt': 'An eye whimpers', 'toad.eye_break': 'An eye bursts', 'toad.hurt': 'The toad sobs, struck',
    'toad.death': 'The toad sobs its last', 'toad.melt': 'Resin pours', 'toad.shrink': 'The toad shrinks into its egg',
    'toad.offer': 'The toad offers its eye', 'toad.drip': 'Resin drips', 'toad.cave': 'Far-off crying echoes',
    'cavernous_wailing.hit': 'A stone maul strikes', 'cavernous_wailing.sob': 'The maul sobs', 'cavernous_wailing.slam': 'A maul swings round',
    'cavernous_wailing.bubble_sob': 'A bubble sobs', 'cavernous_wailing.blob_burst': 'A resin bubble bursts',
    'cavernous_wailing.ground_burst': 'Resin bursts outward', 'cavernous_wailing.tremor_burst': 'Tremor Burst',
    'cavernous_wailing.bubble_pop': 'A Blubberbubble pops', 'cavernous_wailing.gift': 'The Melted Eyeball weeps',
    'cavernous_wailing.croak': 'A muffled croak', 'cavernous_wailing.reverb': 'Reverb: a deep croak booms',
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(9300 + 37 * v + sum(map(ord, name)))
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
