"""The Pinky's sounds (Jia Qiu, Zilu, the Mao hares, the four Adepts, the Lord of Hongyuan Identity), synthesized: never the game's audio.

    python tools/gen_pinky_sounds.py [name ...]   (from the project folder; names: only those)

  Jia Qiu      pinky.glide (the coat streaming)   draw (power gathering in the staff)   thrust / spin / sweep / plant (the staff)
               eruption / fire_wave (his fire)    seal (the red burst: Bind, Halt)      deluge (every Deathrite cashed in)
               point (his order: two clappers)    form (Tiangang Star: the great gong)  reveal / smoke (robes off; gone)
  the story    pinky.page / notice / slip         the Jin Gang Bolus: bolus_eat / bolus_tier / bolus_harden
  the hares    pinky.hare_growl / hare_dash / hare_leap / hare_land / hare_hurt
  steel        pinky.step (out of the shadows)    blade / parry / clang
  the Adepts   pinky.hooves / neigh (Wu)          wings / ember / stomp (You)           chain / lash / bind (Si)    burst (a last blow)
  the Lord     pinky.guandao / guandao_heavy / butt / slam / planted / answer / leap / guard / crit / tarnished
  the Carve    pinky.cutin / flash / carve, and each cut that lands: cut / cut_quick (yours) / cut_mao / cut_wu / cut_you / cut_si / cut_zilu
  pinky.theme  our own fight loop for Jia Qiu: a question and its answer in D minor pentatonic, guzheng and bamboo flute, then drums
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_dreaming_sounds import band, noise, at, verb, norm, t_, SR
from gen_scorched_sounds import sweep, crackle, env
from gen_toad_sounds import tine, thump, finish, ROOM
from gen_mirror_sounds import tick, clank, rattle, HALL
from gen_mountain_sounds import glide_voice, breath, VOWELS
from gen_thumb_sounds import flame, ring
import gen_middle_sounds as gm

whoosh = gm.whoosh
smack = gm.smack
COURT = ((0.043, 0.28), (0.091, 0.2), (0.157, 0.14), (0.26, 0.09), (0.41, 0.05))          # a walled yard at night


def blank(d):
    return np.zeros(len(t_(d)))


# ---------------------------------------------------------------- instruments
def pluck(f, d, r, k=1.0, bright=0.5, damp=0.996, bend=0.0, bend_at=0.12):
    """A plucked silk-and-steel string (a loop of noise wearing down, period by period); bend: semitones it's pressed up by."""
    n = max(2, int(SR / (f * 1.0) - 0.5))
    ln = int((d * 1.3 + 0.1) * SR) // n + 2
    x = r.uniform(-1, 1, n)
    x = bright * x + (1 - bright) * np.convolve(np.concatenate([x[-8:], x]), np.ones(9) / 9, "valid")[:n]
    x -= x.mean()
    x -= 0.9 * np.roll(x, max(1, n // 7))                                                     # where it's plucked
    out = np.empty(n * ln)
    prev, tail = x, x[-1]
    for i in range(ln):
        out[i * n:(i + 1) * n] = prev
        sh = np.concatenate([[tail], prev[:-1]])
        tail = prev[-1]
        prev = damp * 0.5 * (prev + sh)
    t = t_(d)
    rate = f / (SR / (n + 0.5)) * 2 ** (bend / 12 * np.clip((t - bend_at) / 0.09, 0, 1))
    y = np.interp(np.cumsum(rate) - rate[0], np.arange(len(out)), out)
    y /= np.max(np.abs(y)) + 1e-9
    return y * np.minimum(1, t * 1500) * env(d, 0.0005, min(0.08, d * 0.3)) * k


def flute(f, d, r, k=1.0, slide=0.0, buzz=0.0):
    """A bamboo flute: breath, a slide into the note, vibrato that comes late; buzz: the dizi's membrane."""
    t = t_(d)
    p = f * 2 ** (slide / 12 * np.exp(-t / 0.035)) * (1 + 0.008 * np.sin(2 * np.pi * 5.2 * t) * np.clip((t - 0.18) / 0.3, 0, 1))
    ph = 2 * np.pi * np.cumsum(p) / SR
    y = np.sin(ph) + 0.28 * np.sin(2 * ph) + 0.12 * np.sin(3 * ph) + 0.04 * np.sin(4 * ph)
    if buzz:
        y += buzz * band(np.tanh(4 * np.sin(ph + 0.3 * np.sin(3 * ph))), 1500, 7000)
    e = env(d, 0.045, min(0.13, d * 0.35)) * (1 + 0.1 * np.sin(2 * np.pi * 5.2 * t + 1) * np.clip((t - 0.18) / 0.3, 0, 1))
    y = y * e * 0.6 + band(noise(d, r, 0), f * 0.9, f * 4) * e * 0.05
    chiff = min(d, 0.07)
    at(y, band(noise(chiff, r, 0), 1200, 6000) * env(chiff, 0.004, 0.05) * 0.12, 0)
    return y * k


def drum(f, d, r, k=1.0, drop=0.5, skin=0.5):
    """A big hide drum: the pitch sags as the skin settles, a slap of the stick."""
    t = t_(d)
    ph = 2 * np.pi * np.cumsum(f * (1 + drop * np.exp(-22 * t))) / SR
    y = np.sin(ph) * np.exp(-5.5 * t) + 0.35 * np.sin(1.59 * ph) * np.exp(-10 * t)
    y += band(noise(d, r, 1), 120, 1800) * np.exp(-38 * t) * skin
    return y * env(d, 0.0008, d * 0.4) * k


def gong(f, d, r, k=1.0, fall=0.06, decay=1.5, wash=0.25):
    """A bronze gong: uneven partials that bloom late, the whole of it sagging (fall > 0) or springing up (fall < 0)."""
    t = t_(d)
    g = 1 + fall * np.exp(-3.5 * t)
    y = np.zeros(len(t))
    for m, a, dc, bl in ((1, 1, 1, 0), (1.48, 0.55, 1.2, 0.01), (2.09, 0.5, 1.5, 0.03), (2.74, 0.35, 1.8, 0.05), (3.76, 0.28, 2.2, 0.08), (5.13, 0.2, 2.8, 0.1), (6.9, 0.12, 3.4, 0.1)):
        ph = 2 * np.pi * np.cumsum(f * m * r.uniform(0.994, 1.006) * g) / SR + r.uniform(0, 6)
        y += a * np.sin(ph) * np.exp(-decay * dc * t) * (1 - np.exp(-t / (bl + 0.002)))
    y += band(noise(d, r, 0), f * 4, 9000) * np.exp(-decay * 2.5 * t) * wash * (1 - np.exp(-t / 0.04))
    y += tick(d, r, 500, 4000, 0.4)
    return y * env(d, 0.0008, d * 0.5) * k


def block(d, r, f=950, k=1.0):
    """A wooden clapper: dry, two hard knocks' worth of wood."""
    t = t_(d)
    return (np.sin(2 * np.pi * f * t) * np.exp(-60 * t) + 0.6 * np.sin(2 * np.pi * f * 2.42 * t) * np.exp(-85 * t) + tick(d, r, 1500, 8000, 0.6)) * k


def cue(y, s):
    """From {s} seconds in: a whoosh that's already moving, so its weight falls on the blow."""
    y = y[int(s * SR):].copy()
    n = int(0.012 * SR)
    y[:n] *= np.linspace(0, 1, n)
    return y


def paper(d, r, rate=26, k=1.0):
    """Talisman strips and coat tails snapping in the wind."""
    y = blank(d)
    s = 0.0
    while s < d - 0.02:
        ln = min(r.uniform(0.03, 0.07), d - s)
        y[int(s * SR):int(s * SR) + len(t_(ln))] += (band(noise(ln, r, 0), 1400, 7500) * np.sin(np.pi * t_(ln) / ln) ** 2 * r.uniform(0.4, 1))[:len(y) - int(s * SR)]
        s += r.exponential(1 / rate)
    return y * env(d, d * 0.15, d * 0.45) * k


def cloth(d, r, k=1.0, flap=15):
    t = t_(d)
    return sweep(d, 200, 1000, r, width=0.6, colour=2) * env(d, d * 0.2, d * 0.6) * (0.7 + 0.3 * np.sin(2 * np.pi * flap * t)) * k


def boom(d, r, f=46, k=1.0):
    """The ground taking it."""
    return (thump(d, f, 1.2, 6) + band(noise(d, r, 2), 28, 320) * env(d, 0.004, d * 0.85) * np.exp(-2.5 * t_(d)) * 0.8) * k


def weight(y, drive=2.6, low=0.4):
    """The bottom turned down and driven, so its overtones carry it on small speakers too."""
    y = y / (np.max(np.abs(y)) + 1e-9)
    lows = band(y, 25, 170)
    return (y - lows) * 1.5 + band(np.tanh(drive * lows / (np.max(np.abs(lows)) + 1e-9)), 90, 1400) * 0.75 + lows * low


BANDS = ((26, 60), (60, 120), (120, 250), (250, 700), (700, 2000), (2000, 5000), (5000, 16000))


def wall(d, r, levels, falls):
    """A blow as a wall of noise: every band at once from the first instant, each at its level (dB) and dying at its own pace (s)."""
    t = t_(d)
    y = np.zeros(len(t))
    for (lo, hi), db, fall in zip(BANDS, levels, falls):
        x = band(noise(d, r, 0), lo, hi)
        x /= np.sqrt(np.mean(x[:int(0.3 * SR)] ** 2)) + 1e-9
        y += x * 10 ** (db / 20) * np.exp(-t / fall) * np.minimum(1, t / (0.012 if hi <= 250 else 0.0012))
    return y


def punch(d, r, top=170, f=48, k=1.0, fall=0.2, late=0.0):
    """The weight behind it: a drop from {top} to {f} Hz in a few hundredths of a second, driven till it growls; late: a second, lower swell."""
    t = t_(d)
    ph = 2 * np.pi * np.cumsum(f + (top - f) * np.exp(-t / 0.022)) / SR
    y = np.tanh(2.2 * np.sin(ph)) * np.exp(-t / fall) * np.minimum(1, t / 0.002)
    if late:
        b = max(0, int(0.09 * SR))
        ph2 = 2 * np.pi * np.cumsum(f * 0.86 * (1 + 0.05 * band(noise(d, r, 0), 2, 12) * 3)) / SR
        sw = np.sin(ph2) * np.minimum(1, t / 0.05) * np.exp(-t / (fall * 2.2))
        y[b:] += late * sw[:len(y) - b]
    return y * k


def tear(d, r, rate=24, k=1.0, lo=900, hi=12000):
    """Cloth and worse coming apart: ragged little rips, thick at first."""
    y = blank(d)
    s = 0.0
    while s < d * 0.8:
        ln = r.uniform(0.012, 0.045)
        at(y, band(noise(ln + 0.01, r, 0), lo, hi)[:int(ln * SR)] * np.hanning(int(ln * SR)) ** 0.5 * r.uniform(0.3, 1) * np.exp(-s / (d * 0.4)), s)
        s += r.exponential(1 / rate)
    return y * k


def shares(y):
    """How a blow's strongest tenth-and-a-half of a second is split over BANDS (dB of the whole)."""
    w = int(0.02 * SR)
    e = np.convolve(y ** 2, np.ones(w), "valid")[::w // 4]
    i = max(0, int(np.argmax(e)) * (w // 4) - int(0.01 * SR))
    x = y[i:i + int(0.15 * SR)]
    X = np.abs(np.fft.rfft(x * np.minimum(1, np.linspace(2, 0, len(x))))) ** 2
    f = np.fft.rfftfreq(len(x), 1 / SR)
    P = np.array([X[(f >= lo) & (f < hi)].sum() for lo, hi in BANDS])
    return 10 * np.log10(P / P.sum() + 1e-9)


def press(y, tone, drive=1.3, taps=ROOM, peak=0.95, out=0.12, wet=0.4, since=0.0):
    """Squashed till it's dense, set in a room, and balanced: {tone} is how much of it each of BANDS gets
    (dB of the whole), from {since} seconds in."""
    y = np.tanh(drive * y / (np.max(np.abs(y)) + 1e-9))
    y = verb(y, tuple((a, g * wet) for a, g in taps))
    f = np.fft.rfftfreq(len(y), 1 / SR)
    mid = [np.log(np.sqrt(lo * hi)) for lo, hi in BANDS]
    for _ in range(5):
        g = np.clip(np.array(tone) - shares(y[int(since * SR):]), -12, 12)
        y = np.fft.irfft(np.fft.rfft(y) * 10 ** (np.interp(np.log(np.maximum(f, 20)), mid, g) / 20) * (f > 24), len(y))
    y = np.tanh(1.1 * y / (np.max(np.abs(y)) + 1e-9))
    n = int(out * SR)
    y[-n:] *= np.linspace(1, 0, n)
    return norm(y, peak)


def grit(d, r, k=1.0):
    return crackle(d, r, 80, 700, 4500) * env(d, 0.003, d * 0.8) * k


# ---------------------------------------------------------------- Jia Qiu
def s_glide(seed):
    r = np.random.default_rng(seed)
    d = 0.75
    y = blank(d)
    at(y, whoosh(0.55, r, 180 + r.uniform(0, 60), 1100, 0.8, 1), 0)
    at(y, cloth(0.7, r, 0.5), 0.02)
    at(y, paper(0.6, r, 30, 0.35), 0.06)
    return finish(y, ROOM, 0.8, 0.15)


def s_draw(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    t = t_(d)
    y = sweep(d, 180, 2600, r, width=0.35, colour=1) * (t / d) ** 2 * env(d, 0.05, 0.06) * 0.8
    f = 98 * (1 + 0.5 * (t / d) ** 2)
    ph = 2 * np.pi * np.cumsum(f) / SR
    y += (np.sin(ph) + 0.4 * np.sin(2.01 * ph) + 0.2 * np.sin(3.03 * ph)) * (t / d) ** 1.5 * env(d, 0.05, 0.05) * 0.4
    at(y, paper(0.7, r, 45, 0.35), 0.08)
    return finish(y, ROOM, 0.75, 0.06)


def s_thrust(seed):
    """Driven straight out: the air gives with a thump, talismans snapping. (What it goes through is staff_hit.)"""
    r = np.random.default_rng(seed)
    d = 0.75
    y = blank(d)
    at(y, whoosh(0.24, r, 260, 4200, 1.0), 0)
    at(y, band(noise(0.5, r, 1), 45, 260) * env(0.5, 0.01, 0.45) * np.exp(-9 * t_(0.5)) * 2.6, 0.09)
    at(y, sweep(0.3, 5500, 900, r, width=0.6, colour=0) * env(0.3, 0.004, 0.25) * 0.7, 0.09)
    at(y, paper(0.4, r, 45, 0.5), 0.1)
    return finish(cue(y, 0.04), COURT, 0.8, 0.2)


def s_spin(seed):
    r = np.random.default_rng(seed)
    d = 0.32
    y = whoosh(d, r, 420 + r.uniform(0, 160), 1500, 0.9)
    at(y, paper(0.25, r, 50, 0.3), 0.03)
    return finish(y, ROOM, 0.6, 0.06)


def s_sweep(seed):
    """The whole staff brought round."""
    r = np.random.default_rng(seed)
    d = 0.8
    y = blank(d)
    at(y, whoosh(0.6, r, 110 + r.uniform(0, 40), 1500, 1.2, 1), 0)
    at(y, whoosh(0.35, r, 900, 5500, 0.45, 0), 0.12)
    at(y, band(noise(0.55, r, 2), 40, 170) * env(0.55, 0.2, 0.33) * 1.1, 0.02)
    at(y, paper(0.5, r, 40, 0.4), 0.12)
    return finish(cue(y, 0.1), COURT, 0.8, 0.15)


def s_staff_hit(seed):
    """Jia Qiu's staff landing: a great length of wood with all of them behind it, and the fire in it."""
    r = np.random.default_rng(seed)
    d = 1.0
    y = wall(d, r, [v + r.uniform(-1.2, 1.2) for v in (-4, -2, -5, -8, -11, -11, -9)], (0.22, 0.2, 0.13, 0.1, 0.08, 0.1, 0.13))
    y += punch(d, r, 200 * r.uniform(0.9, 1.1), 55 * r.uniform(0.93, 1.07), 2.8, 0.16, 0.7)
    at(y, block(0.25, r, 240 * r.uniform(0.9, 1.1), 1.0), 0)
    at(y, tear(0.4, r, 26, 1.0), 0.01)
    at(y, crackle(0.7, r, 70, 1200, 9000) * env(0.7, 0.01, 0.6) * 1.6, 0.03)
    return press(y, (-9, -4, -7, -10, -12, -12, -9), 1.5, ROOM, 0.78)


def s_plant(seed):
    """The staff stood in the floor, for everyone to hear."""
    r = np.random.default_rng(seed)
    d = 1.8
    y = wall(d, r, (-2, -1, -5, -8, -12, -14, -13), (0.45, 0.36, 0.2, 0.14, 0.09, 0.09, 0.12)) + punch(d, r, 160, 50, 3.0, 0.26, 0.9)
    at(y, block(0.25, r, 300, 1.4), 0)
    at(y, paper(0.7, r, 30, 0.9), 0.04)
    return press(y, (-8, -4, -6, -9, -12, -14, -13), 1.5, COURT, 0.84, 0.5, 0.35)


def s_eruption(seed):
    """The staff down, and fire up out of the ground."""
    r = np.random.default_rng(seed)
    d = 2.1
    y = wall(d, r, (1, 0, -4, -7, -10, -11, -10), (0.5, 0.42, 0.26, 0.2, 0.16, 0.16, 0.2)) + punch(d, r, 200, 42, 3.8, 0.32, 1.0)
    at(y, flame(1.7, r, 2.2), 0.03)
    at(y, crackle(1.5, r, 90, 700, 9000) * env(1.5, 0.01, 1.4) * 2.2, 0.03)
    return press(y, (-5, -4, -7, -10, -12, -12, -10), 1.6, COURT, 0.9, 0.55, 0.35)


def s_fire_wave(seed):
    """Fire running along the ground, the ground shaking under it."""
    r = np.random.default_rng(seed)
    d = 0.9
    t = t_(d)
    y = wall(d, r, (-6, -3, -4, -6, -10, -13, -13), (0.3, 0.28, 0.24, 0.22, 0.2, 0.18, 0.18)) * np.minimum(1, t / 0.03)
    y += flame(d, r, 1.6)
    at(y, crackle(0.8, r, 70, 1000, 8000) * env(0.8, 0.02, 0.7) * 1.5, 0.02)
    return press(y, (-9, -5, -6, -7, -11, -13, -12), 1.4, ROOM, 0.68, 0.25)


def s_seal(seed):
    """A seal slammed down on them: the stamp, and all the paper there is going up."""
    r = np.random.default_rng(seed)
    d = 1.7
    y = wall(d, r, (-2, -1, -5, -8, -10, -10, -7), (0.36, 0.3, 0.17, 0.13, 0.11, 0.13, 0.17)) + punch(d, r, 210, 48, 3.0, 0.22, 0.8)
    at(y, tick(0.1, r, 1200, 9000, 1.6), 0)
    at(y, sweep(0.6, 6000, 500, r, width=0.6, colour=0) * env(0.6, 0.005, 0.5) * 1.6, 0)
    at(y, paper(0.7, r, 60, 1.8), 0.02)
    at(y, gong(98, 1.5, r, 0.5, 0.06, 1.8, 0.3), 0.01)                                          # (low, where the bright bell was)
    return press(y, (-8, -4, -7, -10, -11, -11, -8), 1.5, COURT, 0.86, 0.45, 0.35)


def s_deluge(seed):
    """Each rite struck off the string, wood on wood and lower each time; then all of them at once."""
    r = np.random.default_rng(seed)
    d = 3.1
    y = blank(d)
    for i in range(8):
        at(y, block(0.16, r, 900 - 80 * i, 0.9 + 0.12 * i) + thump(0.16, 130 - 8 * i, 0.5 + 0.08 * i, 30), 0.045 * i)
    at(y, wall(2.7, r, (1, 1, -4, -8, -10, -10, -8), (0.65, 0.5, 0.3, 0.22, 0.18, 0.2, 0.25)), 0.36)
    at(y, punch(2.7, r, 230, 40, 4.2, 0.4, 1.1), 0.36)
    at(y, sweep(1.2, 5000, 200, r, width=0.7, colour=1) * env(1.2, 0.01, 1.0) * 1.4, 0.36)
    at(y, tear(0.8, r, 30, 1.6), 0.37)
    at(y, gong(73.4, 2.6, r, 0.9, 0.08, 1.4, 0.5), 0.36)
    return press(y, (-6, -4, -7, -10, -12, -12, -9), 1.6, HALL, 0.94, 0.9, 0.3, 0.36)


def s_point(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    y = blank(d)
    at(y, block(0.2, r, 1050, 0.9), 0)
    at(y, block(0.2, r, 1180, 1.0), 0.13)
    at(y, whoosh(0.4, r, 700, 3200, 0.35), 0.18)
    return finish(y, COURT, 0.8, 0.25)


def s_form(seed):
    r = np.random.default_rng(seed)
    d = 3.4
    y = blank(d)
    at(y, gong(92.5, 3.2, r, 1.0, 0.07, 1.1, 0.35), 0)
    at(y, drum(55, 1.0, r, 0.8), 0)
    at(y, sweep(1.6, 150, 1800, r, width=0.5, colour=1) * (t_(1.6) / 1.6) ** 2 * env(1.6, 0.1, 0.1) * 0.35, 0.1)
    return finish(y, HALL, 0.92, 1.0)


def s_reveal(seed):
    r = np.random.default_rng(seed)
    d = 1.9
    y = blank(d)
    at(y, band(noise(0.18, r, 0), 900, 6000) * env(0.18, 0.02, 0.1) * 0.5, 0)                   # the robe torn off
    at(y, cloth(0.8, r, 0.9, 11), 0.04)
    at(y, paper(1.0, r, 34, 0.5), 0.15)
    at(y, gong(123.5, 1.6, r, 0.45, 0.05, 1.8, 0.15), 0.32)
    at(y, drum(65, 0.7, r, 0.6), 0.32)
    return finish(y, COURT, 0.88, 0.5)


def s_smoke(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    y = thump(d, 95, 0.5, 22) + sweep(d, 1500, 250, r, width=0.7, colour=1) * env(d, 0.008, 0.75) * 0.8
    at(y, cloth(0.4, r, 0.35), 0)
    return finish(y, ROOM, 0.75, 0.25)


# ---------------------------------------------------------------- the story, the bolus
def s_page(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    y = blank(d)
    at(y, sweep(0.32, 1800, 4500, r, width=0.5, colour=0) * np.sin(np.pi * t_(0.32) / 0.32) ** 1.5 * 0.6, 0)
    at(y, paper(0.2, r, 40, 0.5), 0.2)
    return finish(y, ROOM, 0.6, 0.1)


def s_notice(seed):
    """Someone has noticed you: one low string, pressed up a little sour, a drum a long way off."""
    r = np.random.default_rng(seed)
    d = 3.2
    y = blank(d)
    at(y, drum(52, 1.0, r, 0.6, 0.3, 0.2), 0)
    at(y, pluck(73.4, 2.8, r, 0.8, 0.5, 0.998), 0)
    at(y, pluck(146.8, 2.4, r, 0.6, 0.4, 0.998, 1.0, 0.35), 0.5)
    at(y, flute(293.7, 1.3, r, 0.12, -2), 1.1)
    return finish(y, HALL, 0.8, 0.9)


def s_slip(seed):
    """An Unanswered Question torn in two; its answer: a gong, somewhere near."""
    r = np.random.default_rng(seed)
    d = 2.4
    y = blank(d)
    at(y, band(noise(0.3, r, 0), 1200, 8000) * env(0.3, 0.02, 0.1) * (0.6 + 0.4 * np.sign(np.sin(2 * np.pi * 45 * t_(0.3)))) * 0.7, 0)
    at(y, gong(130.8, 2.0, r, 0.4, 0.05, 1.6, 0.15), 0.38)
    at(y, pluck(293.7, 1.2, r, 0.35), 0.38)
    return finish(y, COURT, 0.8, 0.6)


def s_bolus_eat(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    y = blank(d)
    at(y, smack(0.12, r, 160, 0.4, 500, 3500, 45), 0)                                           # bitten through
    at(y, grit(0.14, r, 0.8), 0.02)
    at(y, glide_voice(150, 95, 0.16, r, VOWELS[2], att=0.02, rel=0.08) * 0.4, 0.3)               # swallowed
    at(y, thump(0.3, 75, 0.7, 18), 0.32)
    at(y, tine(220, 1.1, 0.4, 2.5) + tine(331, 1.1, 0.25, 3), 0.45)                              # and it sets, like metal
    return finish(y, ROOM, 0.8, 0.4)


def s_bolus_tier(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = blank(d)
    at(y, gong(146.8, 2.4, r, 0.5, 0.02, 1.3, 0.12), 0)
    for i, f in enumerate((293.7, 349.2, 440.0, 587.3, 698.5)):
        at(y, pluck(f, 1.8, r, 0.5, 0.6, 0.998), 0.1 + 0.085 * i)
    at(y, tine(1174.7, 1.4, 0.2, 2), 0.55)
    return finish(y, HALL, 0.85, 0.7)


def s_bolus_harden(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    y = tine(392 * r.uniform(0.97, 1.03), d, 0.5, 9) + tine(1070, d, 0.25, 14) + thump(d, 110, 0.6, 26) + tick(d, r, 1500, 6000, 0.4)
    return finish(y, ROOM, 0.7, 0.12)


# ---------------------------------------------------------------- the hares
def s_hare_growl(seed):
    r = np.random.default_rng(seed)
    d = 0.65
    y = glide_voice(150 + r.uniform(-12, 12), 105, d, r, VOWELS[1], vib=9, att=0.04, rel=0.25, rough=0.14) * 0.7
    y += band(noise(d, r, 0), 1500, 5000) * env(d, 0.03, 0.4) * 0.2                              # through the teeth
    return finish(y, ROOM, 0.75, 0.15)


def s_hare_dash(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    y = blank(d)
    for i in range(3):                                                                          # quick soft feet
        at(y, thump(0.1, 120, 0.4, 45) + band(noise(0.1, r, 1), 300, 2500) * np.exp(-50 * t_(0.1)) * 0.3, 0.055 * i)
    at(y, whoosh(0.35, r, 700, 3000, 0.7), 0.08)
    return finish(y, ROOM, 0.75, 0.1)


def s_hare_leap(seed):
    r = np.random.default_rng(seed)
    d = 0.55
    y = blank(d)
    at(y, thump(0.2, 85, 0.7, 24) + band(noise(0.2, r, 1), 200, 1800) * np.exp(-30 * t_(0.2)) * 0.4, 0)
    at(y, whoosh(0.45, r, 350, 2000, 0.6), 0.03)
    return finish(y, ROOM, 0.75, 0.12)


def s_hare_land(seed):
    """Down out of the air, both blades crossed into the ground. (What they land in is cut_mao.)"""
    r = np.random.default_rng(seed)
    d = 0.95
    y = wall(d, r, (-5, -2, -6, -9, -10, -9, -8), (0.18, 0.18, 0.11, 0.08, 0.08, 0.1, 0.13)) + punch(d, r, 190, 58, 2.4, 0.13, 0.5)
    at(y, sweep(0.2, 5500, 1600, r, width=0.6, colour=0) * env(0.2, 0.003, 0.16) * 1.4, 0)
    at(y, grit(0.5, r, 1.2), 0.03)
    return press(y, (-10, -4, -7, -10, -11, -11, -9), 1.5, ROOM, 0.8, 0.2)


def s_hare_hurt(seed):
    r = np.random.default_rng(seed)
    d = 0.35
    y = glide_voice(290 + r.uniform(-20, 20), 190, d, r, VOWELS[0], vib=8, att=0.01, rel=0.2, rough=0.08) * 0.6 + breath(d, r, False) * 0.3
    return finish(y, ROOM, 0.7, 0.1)


# ---------------------------------------------------------------- steel
def s_step(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = blank(d)
    at(y, sweep(0.35, 300, 1400, r, width=0.7, colour=1) * env(0.35, 0.12, 0.2) * 0.6, 0)
    at(y, cloth(0.4, r, 0.4), 0.05)
    at(y, sweep(0.25, 2500, 6500, r, width=0.25, colour=0) * env(0.25, 0.03, 0.06) * 0.35, 0.24)    # drawn
    at(y, ring(0.45, r, 2350 + r.uniform(-150, 150), 0.35, 7), 0.4)
    return finish(y, ROOM, 0.8, 0.2)


def s_blade(seed):
    """Short blades through the air (what they land in is cut_mao, cut_zilu)."""
    r = np.random.default_rng(seed)
    d = 0.34
    y = blank(d)
    at(y, whoosh(0.24, r, 500 + r.uniform(-80, 120), 5200, 1.0, 0), 0)
    at(y, whoosh(0.2, r, 260, 900, 0.7), 0.02)
    return finish(y, ROOM, 0.6, 0.08)


def s_parry(seed):
    r = np.random.default_rng(seed)
    d = 0.8
    y = clank(d, r, 1500 + r.uniform(-120, 120), 0.9) + ring(d, r, 2600 + r.uniform(-200, 200), 0.35, 6)
    y += thump(d, 100, 0.35, 28)
    return finish(y, ROOM, 0.82, 0.25)


def s_clang(seed):
    """A blow turned: short, no give in it."""
    r = np.random.default_rng(seed)
    d = 0.4
    y = clank(d, r, 1900 + r.uniform(-150, 150), 0.7) + block(d, r, 700, 0.3)
    return finish(y, ROOM, 0.7, 0.1)


# ---------------------------------------------------------------- the Adepts
def s_hooves(seed):
    r = np.random.default_rng(seed)
    d = 0.95
    y = blank(d)
    for s in (0, 0.09, 0.2, 0.42, 0.51, 0.62):                                                  # a gallop: three and a gap
        f = r.uniform(85, 115)
        at(y, thump(0.16, f, 0.9, 32) + block(0.16, r, 330 + r.uniform(-40, 40), 0.35) + band(noise(0.16, r, 1), 150, 1400) * np.exp(-40 * t_(0.16)) * 0.4, s)
    y += whoosh(d, r, 180, 900, 0.3)
    return finish(y, ROOM, 0.85, 0.12)


def s_neigh(seed):
    """Not a horse: an iron helm shaped like one, and someone roaring in it."""
    r = np.random.default_rng(seed)
    d = 1.25
    t = t_(d)
    y = glide_voice(620, 230, d, r, ((900, 260), (1900, 380), (3100, 420)), vib=13, att=0.04, rel=0.5, rough=0.1)
    y *= 0.65 + 0.35 * np.sin(2 * np.pi * 13 * t)
    y += glide_voice(155, 90, d, r, VOWELS[0], vib=6, att=0.06, rel=0.5, rough=0.12) * 0.5
    y += band(noise(d, r, 0), 1500, 6000) * env(d, 0.05, 0.7) * 0.12
    y = verb(y, ((0.0021, 0.6), (0.0043, 0.4), (0.0067, 0.25)))                                 # the helm
    return finish(y, COURT, 0.82, 0.35)


def s_wings(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    y = blank(d)
    at(y, sweep(0.3, 900, 180, r, width=0.7, colour=1) * env(0.3, 0.04, 0.2) * 1.0, 0)
    at(y, thump(0.25, 70, 0.4, 18), 0.03)
    at(y, sweep(0.3, 1000, 220, r, width=0.7, colour=1) * env(0.3, 0.05, 0.2) * 0.7, 0.26)
    at(y, paper(0.55, r, 60, 0.3), 0.05)                                                        # the feathers
    return finish(y, ROOM, 0.82, 0.12)


def s_ember(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    y = blank(d)
    at(y, whoosh(0.24, r, 350 + r.uniform(0, 120), 2600, 0.8), 0)
    at(y, flame(0.6, r, 0.6), 0.06)
    return finish(y, ROOM, 0.7, 0.15)


def s_stomp(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    y = wall(d, r, (-3, -2, -6, -9, -13, -15, -14), (0.24, 0.2, 0.12, 0.09, 0.07, 0.07, 0.09)) + punch(d, r, 170, 50, 2.6, 0.17, 0.5)
    at(y, grit(0.6, r, 1.6), 0.02)
    return press(y, (-8, -4, -6, -10, -12, -13, -11), 1.5, ROOM, 0.75, 0.2)


def s_chain(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    y = rattle(d, r, 16, 0.9) * env(d, 0.02, 0.3)
    at(y, sweep(0.5, 3500, 7000, r, width=0.35, colour=0) * env(0.5, 0.1, 0.3) * 0.18, 0.05)      # hissing over the links
    return finish(y, ROOM, 0.75, 0.15)


def s_lash(seed):
    """The chain let out: air and dull links, and its tip's crack."""
    r = np.random.default_rng(seed)
    d = 0.5
    y = blank(d)
    at(y, whoosh(0.22, r, 350, 5000, 0.9, 0), 0)
    at(y, tick(0.1, r, 1500, 12000, 1.0), 0.15)
    for i in range(6):
        ln = 0.045
        at(y, band(noise(ln, r, 0), 900, 6000) * np.exp(-75 * t_(ln)) * r.uniform(0.3, 0.7), 0.05 + 0.045 * i + r.uniform(0, 0.015))
    return finish(cue(y, 0.08), ROOM, 0.68, 0.12)


def s_bind(seed):
    r = np.random.default_rng(seed)
    d = 1.3
    y = blank(d)
    for i in range(8):                                                                          # wound round and round them, faster
        at(y, clank(0.22, r, 850 + i * 90, 0.35 + i * 0.05), 0.3 * (1 - (1 - i / 8) ** 1.6))
    at(y, rattle(0.8, r, 18, 0.5), 0)
    at(y, clank(0.4, r, 620, 0.9), 0.36)
    at(y, thump(0.4, 66, 0.7, 14), 0.36)
    return finish(y, COURT, 0.88, 0.3)


def s_burst(seed):
    """The floor giving under an Adept's last blow."""
    r = np.random.default_rng(seed)
    d = 1.3
    y = wall(d, r, (-1, -1, -6, -9, -11, -12, -11), (0.34, 0.28, 0.16, 0.13, 0.1, 0.1, 0.13)) + punch(d, r, 180, 47, 3.0, 0.22, 0.8)
    at(y, crackle(0.9, r, 80, 500, 8000) * env(0.9, 0.01, 0.8) * 2, 0.03)
    return press(y, (-7, -4, -7, -10, -12, -12, -10), 1.5, ROOM, 0.8, 0.3)


# ---------------------------------------------------------------- the Lord of Hongyuan
def s_guandao(seed):
    """The long blade through the air: wind, and its wrappings. No ringing: what it lands in is cut."""
    r = np.random.default_rng(seed)
    d = 0.55
    y = blank(d)
    at(y, whoosh(0.45, r, 180 + r.uniform(-30, 60), 1600, 1.0), 0)
    at(y, whoosh(0.3, r, 1200, 6500, 0.45, 0), 0.1)
    at(y, cloth(0.4, r, 0.25, 21), 0.08)
    return finish(cue(y, 0.09), ROOM, 0.7, 0.12)


def s_guandao_heavy(seed):
    """All of it swung round: the air itself has weight."""
    r = np.random.default_rng(seed)
    d = 0.8
    y = blank(d)
    at(y, whoosh(0.65, r, 90 + r.uniform(-10, 20), 1100, 1.4, 1), 0)
    at(y, whoosh(0.35, r, 900, 5500, 0.5, 0), 0.2)
    at(y, band(noise(0.6, r, 2), 40, 160) * env(0.6, 0.22, 0.34) * 1.1, 0.02)
    return finish(cue(y, 0.15), ROOM, 0.78, 0.18)


def s_butt(seed):
    """The shaft's end driven into them: blunt, all body."""
    r = np.random.default_rng(seed)
    d = 0.7
    y = wall(d, r, (-6, -2, -4, -7, -12, -15, -15), (0.14, 0.15, 0.1, 0.06, 0.04, 0.04, 0.05)) + punch(d, r, 210, 58, 2.6, 0.11, 0.4)
    at(y, block(0.3, r, 300, 0.8), 0)
    return press(y, (-10, -4, -5, -8, -12, -13, -12), 1.5, ROOM, 0.8)


def s_slam(seed):
    """The guandao down into the floor, and the floor's answer."""
    r = np.random.default_rng(seed)
    d = 2.0
    y = wall(d, r, (0, 0, -5, -8, -10, -10, -8), (0.5, 0.4, 0.22, 0.16, 0.12, 0.14, 0.18)) + punch(d, r, 210, 43, 3.8, 0.3, 1.0)
    at(y, tear(0.5, r, 28, 1.6), 0.01)
    at(y, crackle(1.3, r, 90, 500, 9000) * env(1.3, 0.01, 1.2) * 2.4, 0.03)
    return press(y, (-6, -4, -7, -11, -12, -12, -9), 1.6, COURT, 0.92, 0.5, 0.35)


def s_planted(seed):
    """Stood in the floor, and what comes up out of it."""
    r = np.random.default_rng(seed)
    d = 1.9
    y = wall(d, r, (-1, -1, -5, -8, -12, -14, -13), (0.55, 0.42, 0.24, 0.16, 0.1, 0.1, 0.13)) + punch(d, r, 150, 46, 3.2, 0.32, 1.0)
    at(y, block(0.2, r, 260, 1.0), 0)
    return press(y, (-6, -4, -6, -9, -13, -14, -12), 1.5, COURT, 0.85, 0.5, 0.35)


def s_answer(seed):
    """Answer me: the guandao planted, and the great drum the packs come to."""
    r = np.random.default_rng(seed)
    d = 2.3
    y = blank(d)
    at(y, clank(0.3, r, 700, 0.5), 0)
    at(y, drum(58, 1.2, r, 1.0), 0)
    at(y, gong(116.5, 2.1, r, 0.5, 0.06, 1.7, 0.2), 0.01)
    at(y, drum(74, 0.6, r, 0.5), 0.22)
    at(y, drum(74, 0.6, r, 0.65), 0.34)
    return finish(y, HALL, 0.9, 0.6)


def s_leap(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = blank(d)
    at(y, thump(0.3, 68, 0.7, 16), 0)
    at(y, whoosh(0.5, r, 240, 1700, 0.7, 1), 0.02)
    at(y, cloth(0.5, r, 0.45), 0.04)
    return finish(y, ROOM, 0.78, 0.12)


def s_guard(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = blank(d)
    at(y, whoosh(0.2, r, 500, 1800, 0.4), 0)
    at(y, clank(0.35, r, 1050, 0.55) + block(0.35, r, 420, 0.4), 0.13)
    at(y, cloth(0.3, r, 0.25), 0.1)
    return finish(y, ROOM, 0.75, 0.12)


def s_crit(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = wall(d, r, (-8, -3, -6, -10, -9, -7, -6), (0.1, 0.12, 0.09, 0.05, 0.05, 0.07, 0.1)) + punch(d, r, 230, 64, 2.2, 0.09)
    at(y, tick(0.1, r, 2500, 14000, 2.0), 0)
    return press(y, (-12, -5, -6, -10, -10, -8, -7), 1.5, ROOM, 0.9)


def s_tarnished(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    y = blank(d)
    at(y, sweep(0.5, 3000, 200, r, width=0.6, colour=1) * env(0.5, 0.01, 0.4) * 0.6, 0)
    for i, s in enumerate((0.0, 0.17, 0.75, 0.92)):                                              # a heart that doesn't stop
        at(y, thump(0.4, 47, (1.2, 0.8, 1.3, 0.9)[i], 11), s)
    at(y, glide_voice(82, 118, 1.4, r, VOWELS[0], vib=6, att=0.35, rel=0.5, rough=0.15) * 0.45, 0.7)
    at(y, gong(98, 1.7, r, 0.45, -0.05, 1.6, 0.2), 0.75)
    return finish(weight(y), HALL, 0.9, 0.7)


# ---------------------------------------------------------------- I Carve the Path of a Lord
# (Measured against how the game's own hits are built, none of it taken from them: all of the range at once, the most of it under
# 120 Hz and swelling just after the crack, no clear note anywhere, squashed flat.)
def s_cutin(seed):
    r = np.random.default_rng(seed)
    d = 1.9
    y = blank(d)
    at(y, wall(1.4, r, (-4, -4, -9, -12, -15, -16, -15), (0.34, 0.28, 0.16, 0.1, 0.07, 0.06, 0.09)), 0)
    at(y, punch(1.6, r, 200, 44, 3.2, 0.28, 0.8), 0)
    at(y, gong(116.5, 1.8, r, 0.9, 0.1, 2.0, 0.5), 0.02)
    at(y, tear(0.4, r, 30, 0.8), 0.01)
    return press(y, (-6, -4, -7, -8, -12, -12, -11), 1.5, HALL, 0.95, 0.5, 0.35)


def cut(seed, d, levels, falls, top, f, k, fall, late, extra, tone):
    """One cut that lands: the edge going by, and everything else at once."""
    r = np.random.default_rng(seed)
    y = blank(d)
    at(y, wall(d, r, [v + r.uniform(-1.2, 1.2) for v in levels], falls), 0.012)
    at(y, punch(d, r, top * r.uniform(0.9, 1.1), f * r.uniform(0.93, 1.07), k, fall, late), 0.012)
    at(y, sweep(0.12, 1500, 9000, r, width=0.6, colour=0) * env(0.12, 0.02, 0.08) * 1.6, 0)
    at(y, tear(min(d, 0.45), r, 26, 1.3), 0.02)
    extra(y, r)
    return press(y, tone, peak=0.76)     # (the last blow has to have somewhere to go)


def s_cut(seed):
    """Yours: the guandao's weight, the edge scraping through."""
    def more(y, r):
        at(y, sweep(0.3, 3800, 1300, r, width=0.5, colour=0) * env(0.3, 0.004, 0.25) * 1.2, 0.015)
    return cut(seed, 0.95, (-3, -2, -7, -9, -10, -9, -8), (0.2, 0.2, 0.13, 0.1, 0.1, 0.12, 0.15), 180, 50, 2.6, 0.15, 0.7, more, (-9, -5, -8, -10, -11, -10, -7))


def s_cut_quick(seed):
    """The same in a flurry: as hard, sooner gone (the next is on its heels)."""
    def more(y, r):
        at(y, sweep(0.14, 4500, 1800, r, width=0.5, colour=0) * env(0.14, 0.003, 0.11) * 1.2, 0.012)
    return cut(seed, 0.42, (-5, -2, -6, -9, -10, -9, -8), (0.08, 0.09, 0.07, 0.06, 0.06, 0.07, 0.09), 190, 58, 2.4, 0.075, 0, more, (-12, -5, -6, -9, -10, -9, -7))


def s_cut_mao(seed):
    """Two short blades, one just behind the other."""
    def more(y, r):
        at(y, wall(0.4, r, (-12, -6, -6, -8, -9, -7, -6), (0.08, 0.09, 0.07, 0.06, 0.07, 0.08, 0.1)) * 0.8, 0.06)
        at(y, punch(0.4, r, 170, 66, 1.4, 0.08), 0.06)
    return cut(seed, 0.8, (-6, -3, -6, -9, -9, -7, -6), (0.13, 0.14, 0.1, 0.08, 0.09, 0.1, 0.13), 200, 62, 2.1, 0.11, 0.4, more, (-12, -6, -7, -9, -10, -8, -6))


def s_cut_wu(seed):
    """The horse's glaive: the heaviest of them."""
    def more(y, r):
        at(y, band(noise(0.6, r, 2), 60, 500) * env(0.6, 0.01, 0.5) * 2.2, 0.02)
        at(y, sweep(0.35, 2200, 700, r, width=0.6, colour=0) * env(0.35, 0.006, 0.28) * 1.2, 0.015)
    return cut(seed, 1.15, (0, -1, -6, -9, -11, -10, -9), (0.28, 0.25, 0.16, 0.12, 0.1, 0.12, 0.15), 160, 43, 3.0, 0.2, 0.9, more, (-5, -4, -8, -11, -12, -11, -8))


def s_cut_you(seed):
    """The rooster's: it lands and it catches."""
    def more(y, r):
        at(y, band(noise(0.8, r, 1), 180, 3500) * env(0.8, 0.03, 0.7) * np.exp(-3.5 * t_(0.8)) * 2.6, 0.03)
        at(y, crackle(0.8, r, 110, 1800, 11000) * env(0.8, 0.01, 0.6) * 2.4, 0.03)
    return cut(seed, 0.95, (-4, -2, -6, -8, -10, -10, -8), (0.18, 0.18, 0.13, 0.12, 0.1, 0.1, 0.13), 175, 52, 2.4, 0.14, 0.6, more, (-9, -5, -7, -8, -10, -10, -8))


def s_cut_si(seed):
    """The snake's: the chain's crack, and what it hits."""
    def more(y, r):
        at(y, tick(0.1, r, 1500, 14000, 3.0), 0.0)
        for i in range(7):                                                                      # links, dull and short: no ringing
            ln = 0.05
            at(y, band(noise(ln, r, 0), 1200, 7500) * np.exp(-70 * t_(ln)) * r.uniform(0.8, 1.8), 0.04 + 0.035 * i + r.uniform(0, 0.015))
    return cut(seed, 0.85, (-5, -2, -6, -9, -9, -8, -6), (0.15, 0.15, 0.11, 0.08, 0.08, 0.1, 0.12), 190, 56, 2.4, 0.12, 0.5, more, (-10, -5, -8, -10, -10, -9, -6))


def s_cut_zilu(seed):
    """Zilu's one blade: lighter than the Lord's, the weight of it higher up (~140 Hz) and the edge brighter."""
    def more(y, r):
        at(y, sweep(0.2, 6500, 2200, r, width=0.6, colour=0) * env(0.2, 0.003, 0.16) * 1.6, 0.012)
    return cut(seed, 0.7, (-10, -4, -3, -7, -8, -7, -5), (0.12, 0.13, 0.12, 0.08, 0.09, 0.1, 0.13), 240, 76, 2.1, 0.1, 0.4, more, (-14, -6, -6, -10, -10, -8, -6))


def s_flash(seed):
    """Everything drawn in, a beat with nothing under it, and the one long cut across it all."""
    r = np.random.default_rng(seed)
    d = 1.9
    rise = 0.45
    k = t_(rise) / rise
    y = blank(d)
    at(y, sweep(rise, 200, 5000, r, width=0.7, colour=1) * k ** 2.5 * 2.2, 0)
    ph = 2 * np.pi * np.cumsum(38 + 50 * k ** 2) / SR
    at(y, np.tanh(2 * np.sin(ph)) * k ** 2 * env(rise, 0.05, 0.03) * 1.2, 0)
    at(y, wall(1.4, r, (-1, -2, -9, -11, -10, -7, -5), (0.32, 0.26, 0.14, 0.12, 0.16, 0.22, 0.26)), rise)
    at(y, punch(1.4, r, 240, 41, 3.2, 0.26, 0.9), rise)
    at(y, sweep(0.6, 9000, 900, r, width=0.6, colour=0) * env(0.6, 0.004, 0.5) * 2.2, rise)
    return press(y, (-6, -5, -9, -12, -11, -8, -6), 1.5, HALL, 0.95, 0.4, 0.3, rise)


def s_carve(seed):
    """The last of it: both blades and the ground."""
    r = np.random.default_rng(seed)
    d = 3.4
    y = blank(d)
    at(y, whoosh(0.14, r, 300, 6000, 1.6, 0), 0)
    at(y, wall(3.2, r, (1, 1, -4, -8, -10, -9, -7), (0.7, 0.55, 0.34, 0.24, 0.2, 0.22, 0.28)), 0.1)
    at(y, punch(3.2, r, 230, 40, 4.2, 0.42, 1.1), 0.1)
    at(y, punch(1.6, r, 150, 52, 2.2, 0.25), 0.2)                                               # and again, under it
    at(y, tear(0.9, r, 32, 1.8), 0.11)
    at(y, crackle(2.0, r, 90, 500, 9000) * env(2.0, 0.01, 1.8) * 2.4, 0.14)                      # stone
    at(y, gong(73.4, 3.0, r, 0.8, 0.08, 1.2, 0.6), 0.1)
    return press(y, (-5, -3, -7, -11, -12, -12, -9), 1.8, HALL, 0.97, 1.2, 0.35)


# ---------------------------------------------------------------- his fight's loop
D2, F2, G2, A2, C3, D3, F3, G3, A3, C4, D4, F4, G4, A4, C5, D5, F5, G5, A5, C6 = (
    73.42, 87.31, 98.0, 110.0, 130.81, 146.83, 174.61, 196.0, 220.0, 261.63, 293.66, 349.23, 392.0, 440.0, 523.25, 587.33, 698.46, 783.99, 880.0, 1046.5)
BB1, C2, A1 = 58.27, 65.41, 55.0


def s_theme(seed):
    """
    126 bpm, D minor pentatonic, 24 bars (46 s). Eight bars of talk: the guzheng asks, the flute answers, never quite the same
    thing; eight with the drums in and the strings running under it; eight at full tilt, both of them at once. Our own tune.
    Seamless: what rings over the end is laid back over the start.
    """
    r = np.random.default_rng(seed)
    beat = 60 / 126
    bar = 4 * beat
    bars = 24
    loop = bars * bar
    n = int(round(loop * SR))
    y = np.zeros(n + 4 * SR)
    put = lambda x, b, bt: at(y, x, b * bar + bt * beat)
    roots = [D2, D2, BB1, C2, D2, D2, F2, A1] + [D2, D2, BB1, BB1, C2, C2, A1, A1] + [BB1, C2, D2, D2, BB1, C2, A1, A1]

    # the question (guzheng) and the answer (flute): (bar, beat, beats, note, press or slide)
    ask = [(0, 0, 1, D4, 0), (0, 1, .5, F4, 0), (0, 1.5, .5, G4, 0), (0, 2, 2, A4, 2),
           (2, 0, 1, D5, 0), (2, 1, .5, C5, 0), (2, 1.5, .5, A4, 0), (2, 2, 1, G4, 2), (2, 3, 1, F4, 0),
           (4, 0, 1, D4, 0), (4, 1, .5, F4, 0), (4, 1.5, .5, G4, 0), (4, 2, 1, C5, 2), (4, 3, 1, A4, 0),
           (6, 0, .5, F4, 0), (6, .5, .5, G4, 0), (6, 1, .5, A4, 0), (6, 1.5, .5, C5, 0), (6, 2, 2, D5, 2)]
    reply = [(1, 1, 1.5, A4, -2), (1, 2.5, .5, G4, 0), (1, 3, 1, F4, 0),
             (3, .5, .5, G4, 0), (3, 1, 1.5, A4, -2), (3, 2.5, .5, C5, 0), (3, 3, 1, A4, 0),
             (5, .5, .5, A4, 0), (5, 1, 1, C5, -2), (5, 2, 2, D5, -2),
             (7, 0, 1, C5, 0), (7, 1, 1, A4, -2), (7, 2, 2, G4, -2)]
    for b, bt, ln, f, bend in ask:
        put(pluck(f, max(1.0, ln * beat * 1.4), r, 0.6, 0.6, 0.997, bend, 0.16), b, bt)
        put(pluck(f / 2, max(1.0, ln * beat * 1.4), r, 0.16, 0.4, 0.997), b, bt)
    for b, bt, ln, f, sl in reply:
        put(flute(f, ln * beat * 0.98, r, 0.17, sl), b, bt)

    # with the drums in: the same talk, tighter
    line2 = [(8, 0, 1.5, D5, -2), (8, 1.5, .5, C5, 0), (8, 2, 1, A4, 0), (8, 3, 1, G4, 0), (9, 0, 3, A4, -2), (9, 3, 1, C5, 0),
             (10, 0, 1.5, D5, 0), (10, 1.5, .5, F5, 0), (10, 2, 2, D5, -2), (11, 0, 1, C5, 0), (11, 1, 1, A4, 0), (11, 2, 2, F4, 0),
             (12, 0, 1.5, G4, -2), (12, 1.5, .5, A4, 0), (12, 2, 1, C5, 0), (12, 3, 1, D5, 0), (13, 0, 2, C5, -2), (13, 2, 1, G4, 0), (13, 3, 1, A4, 0),
             (14, 0, 3, A4, -2), (14, 3, .5, G4, 0), (14, 3.5, .5, A4, 0), (15, 0, 1, C5, 0), (15, 1, 1, D5, 0), (15, 2, 2, F5, -2)]
    for b, bt, ln, f, sl in line2:
        put(flute(f, ln * beat * 0.98, r, 0.17, sl, 0.05), b, bt)

    # both at once, an octave up, the guzheng on the off-beats
    line3 = [(16, 0, 1, F5, -2), (16, 1, .5, D5, 0), (16, 1.5, .5, C5, 0), (16, 2, 2, D5, 0), (17, 0, 1, G5, -2), (17, 1, .5, F5, 0), (17, 1.5, .5, D5, 0), (17, 2, 2, C5, 0),
             (18, 0, 1.5, A5, -2), (18, 1.5, .5, G5, 0), (18, 2, 1, F5, 0), (18, 3, 1, D5, 0), (19, 0, 2, F5, 0), (19, 2, 2, A5, -2),
             (20, 0, 1, F5, 0), (20, 1, 1, D5, 0), (20, 2, 1, C5, 0), (20, 3, 1, D5, 0), (21, 0, 1, G5, -2), (21, 1, 1, F5, 0), (21, 2, 1, D5, 0), (21, 3, 1, C5, 0),
             (22, 0, 2, A4, 0), (22, 2, 1, C5, 0), (22, 3, 1, D5, 0), (23, 0, 2, A4, -2)]
    for b, bt, ln, f, sl in line3:
        put(flute(f, ln * beat * 0.98, r, 0.16, sl, 0.09), b, bt)
        put(flute(f / 2, ln * beat * 0.98, r, 0.07, sl), b, bt)

    # the strings' running figure (each note a little different in weight), over each bar's root
    fig = {D2: (D3, A3, D4, F4, D4, A3, F3, A3), BB1: (D3, F3, D4, F4, D4, F3, D3, F3), C2: (C3, G3, C4, G4, C4, G3, C3, G3),
           F2: (F3, C4, F4, A4, F4, C4, A3, C4), A1: (A2, A3, C4, G4, C4, A3, G3, A3)}
    for b in range(8, bars):
        for i, f in enumerate(fig[roots[b]]):
            put(pluck(f, beat * 0.9, r, (0.15 if i % 4 else 0.22) * (1.15 if b >= 16 else 1), 0.7, 0.993), b, i * 0.5)
        if b >= 16:                                                                             # picked fast on the last eight
            for i in range(16):
                put(pluck(fig[roots[b]][3] * (1 if i % 8 < 4 else 0.75 if roots[b] == A1 else 1), beat * 0.24, r, 0.075, 0.9, 0.98), b, i * 0.25)

    # the bottom: a low bowed string holding the root, plucked at the start of each bar while they talk
    for b, f in enumerate(roots):
        d = bar * 1.02
        t = t_(d)
        saw = sum(2 * ((f * m * (1 + dt) * t + p) % 1) - 1 for m, dt, p in ((1, 0, 0), (1, .004, .3), (2, -.003, .6)))
        put(band(saw, 40, 900) * env(d, 0.06, 0.1) * (0.035 if b < 8 else 0.07 if b < 16 else 0.085), b, 0)
        if b < 8:
            put(pluck(f * 2, 1.6, r, 0.24, 0.1, 0.993), b, 0)

    # drums, clappers, gongs
    for b in range(bars):
        if b < 8:
            put(drum(58, 1.0, r, 0.4, 0.4, 0.2), b, 0)
            if b % 2:
                put(block(0.12, r, 1000, 0.13), b, 2)
                put(drum(74, 0.6, r, 0.2, 0.4, 0.2), b, 3.5)
            if b == 7:                                                                          # they've stopped being polite
                for i in range(8):
                    put(drum(74 + 3 * i, 0.4, r, 0.14 + 0.05 * i), b, 2 + i * 0.25)
        else:
            full = b >= 16
            hits = ((0, 1, 58), (1.5, .55, 74), (2, .45, 74), (2.5, .85, 58), (3.5, .5, 74)) if not full else \
                ((0, 1, 58), (.75, .4, 74), (1.5, .7, 58), (2, .5, 74), (2.5, .9, 58), (3, .5, 74), (3.5, .6, 74), (3.75, .4, 88))
            for bt, k, f in hits:
                put(drum(f, 0.8 if f < 60 else 0.45, r, 0.62 * k), b, bt)
            for bt in ((1, 3) if not full else (1, 2.25, 3)):
                put(block(0.12, r, 1050, 0.24), b, bt)
            for i in range(8 if full else 4):                                                    # small cymbals
                bt = i * 0.5 if full else i + 0.5
                put(band(noise(0.1, r, 0), 5000, 13000) * np.exp(-45 * t_(0.1)) * (0.09 if i % 2 else 0.06), b, bt)
            if b % 4 == 3 and b != 23:
                for i in range(4):
                    put(drum(88 - 6 * i, 0.4, r, 0.4), b, 3 + i * 0.25)
        if b in (8, 16, 20):
            put(gong(92.5, 3.6, r, 0.36 if b != 20 else 0.24, 0.07, 1.2, 0.3), b, 0)
        if b >= 16 and b % 2:
            put(gong(420, 0.8, r, 0.1, -0.12, 4.5, 0.15), b, 3)                                   # the little gong, springing up
    # the last bar stops dead on a question: one bent note, and round again
    put(pluck(A4, 1.6, r, 0.4, 0.6, 0.997, 2, 0.2), 23, 2)
    put(block(0.12, r, 1100, 0.3), 23, 3)
    put(block(0.12, r, 1100, 0.35), 23, 3.5)

    y = verb(y, ((0.047, 0.2), (0.101, 0.14), (0.173, 0.09), (0.29, 0.055)))
    out = y[:n].copy()
    out[:len(y) - n] += y[n:]
    out = np.tanh(out / np.max(np.abs(out)) * 1.6)                                              # the peaks of the drums rounded off
    return norm(out - out.mean(), 0.8)


SOUNDS = {
    "pinky": {
        "glide": (s_glide, 2), "draw": (s_draw, 2), "thrust": (s_thrust, 2), "spin": (s_spin, 3), "sweep": (s_sweep, 2), "staff_hit": (s_staff_hit, 4), "plant": (s_plant, 1),
        "eruption": (s_eruption, 2), "fire_wave": (s_fire_wave, 2), "seal": (s_seal, 1), "deluge": (s_deluge, 1), "point": (s_point, 1),
        "form": (s_form, 1), "reveal": (s_reveal, 1), "smoke": (s_smoke, 2),
        "page": (s_page, 2), "notice": (s_notice, 1), "slip": (s_slip, 1), "bolus_eat": (s_bolus_eat, 1), "bolus_tier": (s_bolus_tier, 1),
        "bolus_harden": (s_bolus_harden, 2),
        "hare_growl": (s_hare_growl, 2), "hare_dash": (s_hare_dash, 2), "hare_leap": (s_hare_leap, 2), "hare_land": (s_hare_land, 2),
        "hare_hurt": (s_hare_hurt, 2),
        "step": (s_step, 2), "blade": (s_blade, 4), "parry": (s_parry, 2), "clang": (s_clang, 2),
        "hooves": (s_hooves, 2), "neigh": (s_neigh, 1), "wings": (s_wings, 2), "ember": (s_ember, 3), "stomp": (s_stomp, 1), "chain": (s_chain, 2),
        "lash": (s_lash, 3), "bind": (s_bind, 1), "burst": (s_burst, 2),
        "guandao": (s_guandao, 3), "guandao_heavy": (s_guandao_heavy, 2), "butt": (s_butt, 2), "slam": (s_slam, 2), "planted": (s_planted, 1),
        "answer": (s_answer, 1), "leap": (s_leap, 2), "guard": (s_guard, 1), "crit": (s_crit, 2), "tarnished": (s_tarnished, 1),
        "cutin": (s_cutin, 1), "flash": (s_flash, 1), "carve": (s_carve, 1),
        "cut": (s_cut, 4), "cut_quick": (s_cut_quick, 4), "cut_mao": (s_cut_mao, 4), "cut_wu": (s_cut_wu, 3), "cut_you": (s_cut_you, 4), "cut_si": (s_cut_si, 4), "cut_zilu": (s_cut_zilu, 4),
        "theme": (s_theme, 1),
    },
}

if __name__ == "__main__":
    only = set(sys.argv[1:])
    gm.SOUNDS = {"pinky": {k: v for k, v in SOUNDS["pinky"].items() if not only or k in only}}
    gm.STREAM = {"theme"}
    gm.main()
