"""The Middle's sounds (Ricardo, the Siblings, the Middle Big Brother Identity), synthesized: never the game's audio.

    python tools/gen_middle_sounds.py   (from the project folder)

  middle.jab / kick / swish        fists and feet through the air, and landing     middle.hit / hit_big   meat and bone
  middle.fire_kick                 the fire-ring kick: a whoosh bursting into flame middle.coat           the fur coat thrown about
  middle.chain / chain_wrap / chain_break   gold links rattling, wound tight, snapping
  middle.charge                    purple lightning gathering in a fist             middle.zap            a crack of it
  middle.flash                     the purple screen-flash sting                    middle.shatter        the ground bursting into crystal
  middle.crash                     EXTERMINATION coming down                        middle.launch / dive  up out of sight, and back down
  middle.block / guard             Payback: arms taking the hit, the stance         middle.leap           a big jump
  middle.whistle                   two fingers, calling the Siblings                middle.taunt          a stamp and the chains shaken
  middle.book / tattoo / coupon / shades    the Book scribbling, ink glowing, a ticket, the shades going on
  middle.theme                     our own Middle-style EDM loop (Ricardo's fight)
"""
import json
import os
import subprocess

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, at, verb, norm, fade, t_, SR
from gen_scorched_sounds import sweep, crackle, env
from gen_toad_sounds import tine, thump, pad, finish, ROOM
from gen_mirror_sounds import tick, clank, rattle, shards, HALL

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"


def whoosh(d, r, f0, f1, k=1.0, colour=1):
    return sweep(d, f0, f1, r, width=0.5, colour=colour) * env(d, d * 0.35, d * 0.5) * k


def smack(d, r, f=85, k=1.0, lo=250, hi=3500, decay=20):
    """Flesh struck: a body thud and a slap."""
    t = t_(d)
    return (thump(d, f, 1.0, decay) + band(noise(d, r, 0), lo, hi) * np.exp(-60 * t) * 0.9 + tick(d, r, 1500, 6000, 0.4)) * k


def saw(f, d, detune=0.0):
    t = t_(d)
    ph = np.cumsum(np.full(len(t), f * (1 + detune))) / SR
    return 2 * (ph % 1) - 1


def zapper(d, r, k=1.0):
    """Lightning: a white crack, a sizzle, a knock under it."""
    t = t_(d)
    y = band(noise(d, r, 0), 1500, 12000) * np.exp(-25 * t) * 1.0
    y += crackle(d, r, 260, 2500, 11000) * np.exp(-6 * t) * 0.8
    y += thump(d, 60, 0.7, 12)
    return y * k


# ---------------------------------------------------------------- fists and feet
def s_jab(seed):
    r = np.random.default_rng(seed)
    d = 0.35
    y = pad(whoosh(0.12, r, 1200, 3200, 0.5), d)
    at(y, smack(0.28, r, 95 * r.uniform(0.9, 1.1)), 0.06)
    return finish(y, ROOM, 0.85, 0.08)


def s_kick(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    y = pad(whoosh(0.22, r, 500, 2400, 0.7), d)
    at(y, smack(0.35, r, 70 * r.uniform(0.9, 1.1), 1.2, 200, 2500, 16), 0.14)
    return finish(y, ROOM, 0.88, 0.1)


def s_fire_kick(seed):
    r = np.random.default_rng(seed)
    d = 0.95
    t = t_(0.75)
    y = pad(whoosh(0.2, r, 500, 2600, 0.7), d)
    at(y, smack(0.4, r, 62, 1.3, 200, 3000, 12), 0.13)
    burst = sweep(0.75, 250, 3200, r, width=0.6, colour=1) * env(0.75, 0.02, 0.6) * 0.6
    burst += crackle(0.75, r, 70, 1500, 8000) * np.exp(-3 * t) * 0.6
    burst += band(noise(0.75, r, 2), 60, 500) * np.exp(-6 * t) * 0.8     # the roar of it catching
    at(y, burst, 0.13)
    return finish(y, HALL, 0.9, 0.2)


def s_swish(seed):
    r = np.random.default_rng(seed)
    d = 0.25
    return fade(norm(whoosh(d, r, 800 * r.uniform(0.9, 1.1), 3600, 1.0), 0.7), 0.05)


def s_hit(seed):
    r = np.random.default_rng(seed)
    d = 0.3
    return finish(smack(d, r, 85 * r.uniform(0.85, 1.15)), ROOM, 0.85, 0.06)


def s_hit_big(seed):
    r = np.random.default_rng(seed)
    d = 0.7
    t = t_(d)
    y = thump(d, 52, 1.4, 8) + thump(d, 110, 0.6, 18) + band(noise(d, r, 1), 150, 5000) * np.exp(-28 * t) * 1.1
    y += tick(d, r, 1000, 7000, 0.9)
    y += crackle(d, r, 120, 1500, 6000) * np.exp(-14 * t) * 0.4      # bone, grit
    return finish(y, HALL, 0.92, 0.2)


def s_leap(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = whoosh(d, r, 250, 1600, 1.0, colour=2) + whoosh(d, r, 900, 3000, 0.3)
    at(y, thump(0.3, 60, 0.6, 14), 0.0)
    return finish(y, ROOM, 0.8, 0.15)


def s_coat(seed):
    r = np.random.default_rng(seed)
    d = 0.5
    t = t_(d)
    y = sweep(d, 220, 950, r, width=0.6, colour=2) * env(d, 0.08, 0.3) * (0.75 + 0.25 * np.sin(2 * np.pi * 17 * t))
    y += band(noise(d, r, 1), 1500, 5000) * env(d, 0.1, 0.25) * 0.12    # the fur brushing
    return finish(y, ROOM, 0.75, 0.12)


# ---------------------------------------------------------------- chains
def s_chain(seed):
    r = np.random.default_rng(seed)
    d = 0.55
    y = pad(clank(0.3, r, r.uniform(1100, 1500), 0.6), d) + rattle(d, r, 10, 0.8)
    return finish(y, ROOM, 0.75, 0.12)


def s_chain_wrap(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    y = sweep(d, 600, 2600, r, width=0.4, colour=1) * env(d, 0.2, 0.3) * 0.15
    for i in range(6):
        at(y, clank(0.25, r, 900 + i * 110, 0.35 + i * 0.08), 0.05 + i * 0.13)
    at(y, pad(thump(0.3, 95, 0.6, 16), 0.3), 0.8)
    return finish(y, ROOM, 0.82, 0.15)


def s_chain_break(seed):
    r = np.random.default_rng(seed)
    d = 1.3
    t = t_(d)
    y = thump(d, 55, 1.2, 6) + clank(d, r, 700, 1.2) + rattle(d, r, 26, 0.9)
    y += band(noise(d, r, 0), 900, 9000) * np.exp(-14 * t) * 0.5
    return finish(y, HALL, 0.9, 0.35)


# ---------------------------------------------------------------- the power
def s_charge(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    t = t_(d)
    k = t / d
    hum = np.sin(2 * np.pi * np.cumsum(70 + 170 * k ** 1.5) / SR)
    hum = band(np.sign(hum) * np.abs(hum) ** 0.6, 50, 2500) * (0.8 + 0.2 * np.sin(2 * np.pi * (8 + 14 * k) * t))
    y = hum * k ** 1.2 * 0.6
    y += crackle(d, r, 40, 2000, 10000, grow=6) * (0.2 + k) * 0.5
    y += sweep(d, 200, 4500, r, width=0.5, colour=1, curve=1.6) * k ** 2 * 0.35
    for _ in range(5):
        s = r.uniform(0.3, d - 0.35)
        at(y, zapper(0.3, r, 0.25 + 0.3 * s / d), s)
    return finish(y * env(d, 0.05, 0.05), HALL, 0.85, 0.05)


def s_zap(seed):
    r = np.random.default_rng(seed)
    return finish(zapper(0.7, r), HALL, 0.88, 0.25)


def s_flash(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    t = t_(d)
    y = np.zeros(len(t))
    chord = sum(saw(f, d, dt) for f in (659.3, 987.8, 1318.5) for dt in (-0.006, 0.0, 0.007))
    y += band(chord, 300, 7000) * np.exp(-3.5 * t) * env(d, 0.004, 0.5) * 0.18
    y += band(noise(d, r, 0), 4000, 14000) * np.exp(-9 * t) * 0.35          # the white of it
    y += thump(d, 48, 1.0, 5)
    for i, f in enumerate((2637, 3136, 3951)):
        at(y, tine(f, 0.9, 0.25, decay=5), 0.01 * i)
    return finish(y, HALL, 0.9, 0.4)


def s_shatter(seed):
    r = np.random.default_rng(seed)
    d = 2.4
    t = t_(d)
    y = thump(d, 38, 1.6, 3.5) + thump(d, 76, 0.7, 9)
    y += band(noise(d, r, 2), 20, 220) * env(d, 0.01, 1.8) * 1.3            # the ground going
    y += band(noise(d, r, 1), 200, 4000) * np.exp(-10 * t) * 0.9
    y += crackle(d, r, 160, 800, 5000) * np.exp(-3 * t) * 0.5               # rock breaking
    y += shards(d, r, 34, 2200, 6500, 0.8, 0.8)                             # crystal
    at(y, zapper(0.6, r, 0.5), 0.05)
    return finish(y, HALL, 0.95, 0.6)


def s_crash(seed):
    r = np.random.default_rng(seed)
    d = 3.2
    t = t_(d)
    y = thump(d, 32, 1.8, 2.6) + thump(d, 64, 0.9, 7)
    y += band(noise(d, r, 2), 18, 200) * env(d, 0.005, 2.6) * 1.6
    y += band(noise(d, r, 0), 300, 12000) * np.exp(-8 * t) * 1.0
    y += crackle(d, r, 200, 800, 6000) * np.exp(-2.2 * t) * 0.6
    y += shards(d, r, 55, 2000, 7500, 0.9, 1.0)
    y += sweep(d, 3000, 120, r, width=0.6, colour=1) * env(d, 0.005, 2.0) * 0.4
    for s in (0.0, 0.12):
        at(y, zapper(0.7, r, 0.6), s)
    return finish(y, HALL, 0.97, 0.8)


def s_launch(seed):
    r = np.random.default_rng(seed)
    d = 1.1
    t = t_(d)
    y = sweep(d, 250, 5500, r, width=0.5, colour=1, curve=0.7) * env(d, 0.02, 0.6) * 1.0
    y += thump(d, 50, 1.2, 7) + crackle(d, r, 90, 2000, 9000) * np.exp(-3 * t) * 0.4
    return finish(y, HALL, 0.9, 0.3)


def s_dive(seed):
    r = np.random.default_rng(seed)
    d = 1.3
    t = t_(d)
    k = t / d
    whistle = np.sin(2 * np.pi * np.cumsum(2600 * (500 / 2600) ** k) / SR) * 0.25
    y = whistle * env(d, 0.3, 0.1) + sweep(d, 3500, 350, r, width=0.6, colour=1) * k ** 1.5 * 0.9
    return finish(y * env(d, 0.2, 0.03), ROOM, 0.85, 0.03)


# ---------------------------------------------------------------- Payback
def s_block(seed):
    r = np.random.default_rng(seed)
    d = 0.4
    t = t_(d)
    y = thump(d, 120, 1.0, 22) + band(noise(d, r, 1), 200, 1600) * np.exp(-45 * t) * 0.8
    y += pad(clank(0.2, r, 1300, 0.35), d)            # the chains on his forearms
    return finish(y, ROOM, 0.85, 0.08)


def s_guard(seed):
    r = np.random.default_rng(seed)
    d = 0.6
    y = pad(sweep(0.3, 300, 1200, r, width=0.5, colour=2) * env(0.3, 0.05, 0.2) * 0.6, d)
    y += rattle(d, r, 7, 0.5)
    at(y, thump(0.3, 80, 0.5, 14), 0.18)
    return finish(y, ROOM, 0.75, 0.12)


# ---------------------------------------------------------------- the rest
def s_whistle(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    t = t_(d)
    f = np.where(t < 0.38, 2350 + 300 * np.minimum(1, t / 0.08), 2950 + 120 * np.sin(2 * np.pi * 6 * t))
    gate = env(d, 0.02, 0.25) * np.clip(np.abs(t - 0.38) * 40, 0.25, 1)
    y = np.sin(2 * np.pi * np.cumsum(f) / SR) * gate * 0.6
    y += band(noise(d, r, 0), 2000, 6000) * gate * 0.08               # breath
    return finish(y, HALL, 0.75, 0.2)


def s_taunt(seed):
    r = np.random.default_rng(seed)
    d = 1.0
    t = t_(d)
    y = thump(d, 44, 1.5, 6) + band(noise(d, r, 1), 100, 2000) * np.exp(-20 * t) * 0.7
    y += rattle(d, r, 14, 0.7)
    y += band(noise(d, r, 2), 50, 260) * env(d, 0.05, 0.6) * (0.7 + 0.3 * np.sin(2 * np.pi * 23 * t)) * 0.8   # a growl of a crowd
    return finish(y, HALL, 0.88, 0.3)


def s_book(seed):
    r = np.random.default_rng(seed)
    d = 0.75
    y = np.zeros(len(t_(d)))
    s = 0.02
    while s < d - 0.12:
        ln = r.uniform(0.05, 0.14)
        stroke = band(noise(ln, r, 0), 2500, 8000) * np.sin(np.pi * t_(ln) / ln) * r.uniform(0.3, 0.7)
        at(y, stroke, s)
        s += ln + r.uniform(0.01, 0.05)
    at(y, pad(band(noise(0.15, r, 1), 300, 3000) * env(0.15, 0.01, 0.1) * 0.3, 0.15), 0.0)   # a page
    return finish(y, ROOM, 0.6, 0.08)


def s_tattoo(seed):
    r = np.random.default_rng(seed)
    d = 1.1
    t = t_(d)
    y = sweep(d, 400, 3000, r, width=0.4, colour=1) * env(d, 0.3, 0.6) * 0.18
    for i, f in enumerate((659.3, 830.6, 987.8, 1318.5)):
        at(y, tine(f, 0.9, 0.3, decay=4), 0.06 * i)
    y += np.sin(2 * np.pi * 82.4 * t) * env(d, 0.2, 0.6) * 0.2
    return finish(y, HALL, 0.7, 0.3)


def s_coupon(seed):
    r = np.random.default_rng(seed)
    d = 0.45
    t = t_(d)
    y = band(noise(d, r, 1), 1500, 8000) * env(d, 0.02, 0.3) * (0.6 + 0.4 * np.abs(np.sin(2 * np.pi * 9 * t))) * 0.5
    y += crackle(d, r, 50, 3000, 9000) * 0.3
    return finish(y, ROOM, 0.55, 0.08)


def s_shades(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    t = t_(d)
    y = pad(tick(0.06, r, 2000, 9000, 0.8), d)                      # the shades clicking down
    drop = sum(saw(f * (1 - 0.35 * np.minimum(1, t / 0.6)), d, dt)[:len(t)] for f in (82.4, 164.8) for dt in (-0.005, 0.005))
    hit = band(drop, 30, 1800) * env(d, 0.005, 0.9) * 0.35
    at(y, hit, 0.12)
    at(y, thump(1.0, 46, 1.4, 4), 0.12)
    at(y, band(noise(1.2, r, 0), 5000, 14000) * env(1.2, 0.002, 1.0) * np.exp(-3 * t_(1.2)) * 0.3, 0.12)
    return finish(y, HALL, 0.9, 0.35)


# ---------------------------------------------------------------- the loop
def s_theme(seed):
    """140 bpm, E minor, 8 bars: four-on-the-floor, offbeat saw bass, supersaw stabs, an arp in the back half. Seamless."""
    r = np.random.default_rng(seed)
    bpm = 140
    beat = 60 / bpm
    bars = 8
    d = bars * 4 * beat
    n = len(t_(d))
    y = np.zeros(n)
    side = np.ones(n)
    roots = [82.41, 82.41, 65.41, 65.41, 73.42, 73.42, 61.74, 61.74]       # E E C C D D B B
    chords = {82.41: (329.6, 392.0, 493.9), 65.41: (261.6, 329.6, 392.0), 73.42: (293.7, 370.0, 440.0), 61.74: (246.9, 311.1, 370.0)}
    kick_d = 0.35
    kt = t_(kick_d)
    kick = np.sin(2 * np.pi * np.cumsum(45 + 110 * np.exp(-28 * kt)) / SR) * np.exp(-9 * kt) + tick(kick_d, r, 2000, 7000, 0.25)
    clap = band(noise(0.25, r, 0), 900, 5000) * np.exp(-26 * t_(0.25))
    hat = band(noise(0.06, r, 0), 7000, 15000) * np.exp(-70 * t_(0.06))
    for b in range(bars * 4):
        s = b * beat
        at(y, kick * 0.9, s)
        i = int(s * SR)
        g = 1 - 0.75 * np.exp(-np.arange(min(int(beat * SR), n - i)) / SR * 11)
        side[i:i + len(g)] = np.minimum(side[i:i + len(g)], g)
        if b % 2 == 1:
            for f, off in enumerate((0, 0.012, 0.024)):
                at(y, clap * (0.5 - f * 0.1), s + off)
        at(y, hat * 0.25, s + beat / 2)
        at(y, hat * 0.12, s + beat * 0.75)
    music = np.zeros(n)
    for bar in range(bars):
        root = roots[bar]
        for q in range(4):                                       # offbeat bass
            s = (bar * 4 + q + 0.5) * beat
            ln = beat * 0.45
            note = sum(saw(root * m, ln, dt) for m, dt in ((1, 0), (2, 0.004), (1, -0.003))) * env(ln, 0.005, 0.06)
            at(music, band(note, 35, 900) * 0.32, s)
        for st in (0, 3, 6, 10, 12, 14):                         # stabs, in sixteenths
            s = bar * 4 * beat + st * beat / 4
            ln = beat * 0.22
            stab = sum(saw(f, ln, dt) for f in chords[root] for dt in (-0.008, -0.003, 0.0, 0.004, 0.009))
            at(music, band(stab, 250, 6500) * env(ln, 0.003, 0.08) * 0.05, s)
        if bar >= 4:                                             # the arp
            ch = chords[root]
            seq = (ch[0] * 2, ch[1] * 2, ch[2] * 2, ch[1] * 2)
            for st in range(16):
                s = bar * 4 * beat + st * beat / 4
                ln = beat / 4
                pl = saw(seq[st % 4], ln) * np.exp(-14 * t_(ln))
                at(music, band(pl, 400, 8000) * 0.06, s)
    y += music * side
    # a short room, wrapped round so the loop's seam stays clean
    yy = np.concatenate([y, y])
    yy = verb(yy, ((0.05, 0.18), (0.11, 0.12), (0.19, 0.07)))
    y = yy[n:]
    return norm(y, 0.8)


SOUNDS = {
    "middle": {
        "jab": (s_jab, 2), "kick": (s_kick, 2), "fire_kick": (s_fire_kick, 2), "swish": (s_swish, 3), "hit": (s_hit, 3), "hit_big": (s_hit_big, 2),
        "leap": (s_leap, 1), "coat": (s_coat, 2), "chain": (s_chain, 3), "chain_wrap": (s_chain_wrap, 1), "chain_break": (s_chain_break, 1),
        "charge": (s_charge, 1), "zap": (s_zap, 2), "flash": (s_flash, 1), "shatter": (s_shatter, 1), "crash": (s_crash, 1), "launch": (s_launch, 1),
        "dive": (s_dive, 1), "block": (s_block, 2), "guard": (s_guard, 1), "whistle": (s_whistle, 1), "taunt": (s_taunt, 2), "book": (s_book, 2),
        "tattoo": (s_tattoo, 1), "coupon": (s_coupon, 2), "shades": (s_shades, 1), "theme": (s_theme, 1),
    },
}
STREAM = {"theme"}
FFMPEG = os.environ.get("PM_FFMPEG", "C:/Users/ahmet/AppData/Local/Programs/Python/Python311/Lib/site-packages/imageio_ffmpeg/binaries/ffmpeg-win-x86_64-v7.1.exe")


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(9300 + 41 * v + sum(map(ord, name)))
                out = os.path.join(A, "sounds", folder, f"{name}{v + 1}.ogg")
                if name in STREAM:
                    # (libsndfile's vorbis writer dies on long clips: through ffmpeg instead)
                    wav = out[:-4] + ".tmp.wav"
                    sf.write(wav, y.astype(np.float32), SR, subtype="PCM_16")
                    subprocess.run([FFMPEG, "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "5", out], check=True)
                    os.remove(wav)
                else:
                    sf.write(out, y.astype(np.float32), SR, format="OGG", subtype="VORBIS")
                s = {"name": f"{NS}:{folder}/{name}{v + 1}"}
                if name in STREAM:
                    s["stream"] = True
                entry["sounds"].append(s)
                print(f"{folder}.{name}{v + 1}: {len(y) / SR:.2f}s peak {np.max(np.abs(y)):.2f}")
            data[f"{folder}.{name}"] = entry
    json.dump(data, open(sp, "w", encoding="utf8"), indent=2)


if __name__ == "__main__":
    main()
