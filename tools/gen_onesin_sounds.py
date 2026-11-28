"""One Sin and Hundreds of Good Deeds' sounds and Penitence's, synthesized (no game audio is shipped; LobCorp's oneBad_enter,
oneBad_special and oneBad_special_sry were only measured for length and feel). The voices are a small formant choir (saw-rich
tones shaped by an "ah" vowel's formants, a few detuned singers with vibrato); "Dies Irae" is the public-domain Gregorian
melody (13th century), sung by that choir.

    python tools/gen_onesin_sounds.py

  onesin.ambient      a low choir hum (contained, now and then)        onesin.click       his teeth clicking
  onesin.dies_irae    "Dies irae, dies illa" (now and then at work)    onesin.benediction a rising choir chord, a bell, light
  onesin.indifferent  a hollow tone sinking                            onesin.confess     a whisper and a chime (Confess, Confession)
  onesin.flash        the level-3 sin: a blinding burst                onesin.blackout    the power failing
  onesin.display      a single soft chant note (the figure)            penitence.hit      the mace: a heavy bell-thud
  penitence.smash     Skullbuster landing                              penitence.flash    the resonance's holy flash
  penitence.stage     Penitence reaching Periphery or Confession
"""
import json
import os

import numpy as np
import soundfile as sf

from gen_dreaming_sounds import band, noise, bell, at, verb, norm, fade, note, t_, SR

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, "..", "src", "main", "resources", "assets", "projectminecraft")
NS = "projectminecraft"
CHURCH = ((0.07, 0.45), (0.15, 0.36), (0.26, 0.28), (0.41, 0.2), (0.6, 0.13), (0.85, 0.08))


def voice(f0, d, r, vowel=((700, 130), (1150, 160), (2600, 220)), vib=5.2, att=0.25, rel=0.4):
    """One singer: a bright harmonic tone with vibrato, shaped by vowel formants (centre, width) in the spectrum."""
    t = t_(d)
    f = f0 * (1 + 0.006 * np.sin(2 * np.pi * vib * t + r.uniform(0, 6)) + r.uniform(-0.004, 0.004))
    ph = 2 * np.pi * np.cumsum(f) / SR
    tone = sum(np.sin(k * ph) / k for k in range(1, 30))
    X = np.fft.rfft(tone)
    fr = np.fft.rfftfreq(len(tone), 1 / SR)
    env = sum(np.exp(-0.5 * ((fr - c) / w) ** 2) * g for (c, w), g in zip(vowel, (1.0, 0.7, 0.25))) + 0.02
    y = np.fft.irfft(X * env, len(tone))
    e = np.minimum(1, t / att) * np.minimum(1, (d - t) / rel)
    return y / (np.max(np.abs(y)) + 1e-9) * np.clip(e, 0, 1)


def choir(freqs, d, r, singers=3, **kw):
    y = np.zeros(int(d * SR))
    for f in freqs:
        for _ in range(singers):
            y += voice(f * (1 + r.uniform(-0.006, 0.006)), d, r, **kw)
    return y


def ambient(seed):
    r = np.random.default_rng(seed)
    d = 4.5
    y = choir([note('D3'), note('A3'), note('D4')], d, r, singers=2, att=1.4, rel=1.6)
    y += band(noise(d, r, 1), 80, 500) * 0.04
    return fade(norm(verb(y, CHURCH), 0.55), 0.6)


def click(seed):
    r = np.random.default_rng(seed)
    d = 0.45
    y = np.zeros(int(d * SR))
    for s_ in (0.0, 0.12):
        c = band(noise(0.03, r, 0), 1400, 5000) * np.exp(-np.arange(int(0.03 * SR)) / SR * 140)
        c += np.sin(2 * np.pi * 1900 * t_(0.03)) * np.exp(-t_(0.03) * 120) * 0.6
        at(y, c * (1.0 if s_ == 0 else 0.8), s_)
    return fade(norm(verb(y, ((0.04, 0.3), (0.09, 0.18))), 0.7), 0.05)


# Dies irae, dies illa, / solvet saeclum in favilla (the chant's first two lines, in its mode: F E F D E C D D ...)
DIES = [('F3', 1), ('E3', 1), ('F3', 1), ('D3', 1), ('E3', 1), ('C3', 1), ('D3', 2),
        ('F3', 1), ('F3', 1), ('G3', 1), ('F3', 1), ('E3', 1), ('D3', 1), ('C3', 1), ('D3', 2)]


def dies_irae(seed):
    r = np.random.default_rng(seed)
    beat = 0.42
    d = sum(b for _, b in DIES) * beat + 1.6
    y = np.zeros(int(d * SR))
    s = 0.2
    for n, b in DIES:
        dur = b * beat + 0.12
        f = note(n)
        at(y, choir([f, f / 2], dur, r, singers=3, att=0.06, rel=0.12) * 0.5, s)   # men's voices, in octaves
        s += b * beat
    return fade(norm(verb(y, CHURCH), 0.6), 1.0)


def benediction(seed):
    r = np.random.default_rng(seed)
    d = 3.8
    t = t_(d)
    y = choir([note('D4'), note('F#4'), note('A4'), note('D5')], d, r, singers=2, att=1.6, rel=1.4)
    y *= np.minimum(1, t / 1.8) ** 1.5
    for i, n in enumerate(['A5', 'D6', 'F#6']):
        at(y, bell(note(n), 2.0, 0.5, 1.8), 1.7 + i * 0.12)
    y += band(noise(d, r, 0), 5000, 12000) * np.exp(-((t - 2.0) / 0.6) ** 2) * 0.25   # the light
    return fade(norm(verb(y, CHURCH), 0.75), 0.6)


def indifferent(seed):
    r = np.random.default_rng(seed)
    d = 1.6
    t = t_(d)
    f = 140 * np.exp(-0.5 * t)
    y = (np.sin(2 * np.pi * np.cumsum(f) / SR) + 0.3 * np.sin(4 * np.pi * np.cumsum(f) / SR)) * np.exp(-1.8 * t)
    y += band(noise(d, r, 1), 100, 600) * np.exp(-2 * t) * 0.15
    return fade(norm(verb(y, CHURCH), 0.6), 0.3)


def confess(seed):
    r = np.random.default_rng(seed)
    d = 2.2
    t = t_(d)
    whisper = band(noise(d, r, 1), 900, 4500) * (0.5 + 0.5 * np.sin(2 * np.pi * 3.1 * t) ** 2) * np.minimum(1, t / 0.3) * np.exp(-1.2 * t) * 0.5
    y = whisper
    at(y, bell(note('E5'), 1.6, 0.6, 2.2), 0.9)
    at(y, bell(note('B5'), 1.4, 0.4, 2.6), 1.05)
    return fade(norm(verb(y, CHURCH), 0.65), 0.3)


def flash(seed):
    r = np.random.default_rng(seed)
    d = 2.4
    t = t_(d)
    burst = noise(d, r, 0) * np.exp(-6 * t) * 1.2
    boom = np.sin(2 * np.pi * 45 * t) * np.exp(-2.2 * t)
    ring = sum(np.sin(2 * np.pi * f * t) * np.exp(-1.5 * t) * g for f, g in ((2093, 0.5), (3136, 0.35), (4186, 0.25)))
    return fade(norm(verb(burst + boom + ring, CHURCH), 0.9), 0.4)


def blackout(seed):
    r = np.random.default_rng(seed)
    d = 2.6
    t = t_(d)
    f = 120 * np.exp(-1.4 * t) + 18
    hum = (np.sin(2 * np.pi * np.cumsum(f) / SR) + 0.5 * np.sin(6 * np.pi * np.cumsum(f) / SR)) * np.exp(-0.9 * t)
    y = hum
    at(y, band(noise(0.05, r, 0), 300, 3000), 0.0)                 # the breaker
    at(y, band(noise(0.08, r, 0), 80, 600) * 1.4, 1.9)             # the last thud
    return fade(norm(verb(y), 0.8), 0.3)


def display(seed):
    r = np.random.default_rng(seed)
    d = 1.4
    y = choir([note('D4')], d, r, singers=3, att=0.15, rel=0.8)
    return fade(norm(verb(y, CHURCH), 0.5), 0.3)


def hit(seed):
    r = np.random.default_rng(seed)
    d = 0.9
    t = t_(d)
    thud = np.sin(2 * np.pi * 70 * t) * np.exp(-14 * t) + band(noise(d, r, 1), 150, 1500) * np.exp(-25 * t) * 0.8
    ring = sum(np.sin(2 * np.pi * f * t) * np.exp(-a * t) * g for f, a, g in ((523, 5, 0.35), (1340, 7, 0.22), (2210, 9, 0.12)))
    return fade(norm(verb(thud + ring), 0.85), 0.15)


def smash(seed):
    r = np.random.default_rng(seed)
    d = 1.8
    t = t_(d)
    boom = np.sin(2 * np.pi * 50 * t) * np.exp(-4.5 * t) * 1.3 + band(noise(d, r, 1), 60, 900) * np.exp(-6 * t)
    debris = np.zeros_like(t)
    for _ in range(18):
        at(debris, band(noise(0.04, r, 0), 1500, 7000) * r.uniform(0.2, 0.6), r.uniform(0.05, 0.9))
    ring = sum(np.sin(2 * np.pi * f * t) * np.exp(-a * t) * g for f, a, g in ((392, 3, 0.4), (988, 4, 0.25), (1661, 6, 0.15)))
    return fade(norm(verb(boom + debris + ring, CHURCH), 0.9), 0.3)


def holy_flash(seed):
    r = np.random.default_rng(seed)
    d = 2.0
    t = t_(d)
    y = np.zeros_like(t)
    for n in ('D5', 'F#5', 'A5', 'D6'):
        at(y, bell(note(n), 1.8, 0.4, 2.0), 0.0)
    y += band(noise(d, r, 0), 3000, 12000) * np.exp(-4 * t) * 0.8
    y += np.sin(2 * np.pi * 60 * t) * np.exp(-3 * t) * 0.6
    return fade(norm(verb(y, CHURCH), 0.85), 0.4)


def stage(seed):
    d = 1.0
    y = np.zeros(int(d * SR))
    at(y, bell(note('A5'), 0.9, 0.5, 3.0), 0)
    at(y, bell(note('E6'), 0.8, 0.4, 3.5), 0.08)
    return fade(norm(verb(y, CHURCH), 0.6), 0.2)


SOUNDS = {
    'onesin': {'ambient': (ambient, 2), 'click': (click, 2), 'dies_irae': (dies_irae, 1), 'benediction': (benediction, 1),
               'indifferent': (indifferent, 1), 'confess': (confess, 1), 'flash': (flash, 1), 'blackout': (blackout, 1), 'display': (display, 1)},
    'penitence': {'hit': (hit, 3), 'smash': (smash, 2), 'flash': (holy_flash, 1), 'stage': (stage, 1)},
}
SUBTITLES = {
    'onesin.ambient': 'A low choir hums', 'onesin.click': 'Teeth click', 'onesin.dies_irae': 'A choir chants', 'onesin.benediction': 'A benediction',
    'onesin.indifferent': 'One Sin turns away', 'onesin.confess': 'A confession', 'onesin.flash': 'A blinding flash', 'onesin.blackout': 'The power fails',
    'onesin.display': 'A soft chant', 'penitence.hit': 'Mace strikes', 'penitence.smash': 'Skullbuster', 'penitence.flash': 'A holy flash',
    'penitence.stage': 'Penitence deepens',
}


def main():
    sp = os.path.join(A, "sounds.json")
    data = json.load(open(sp, encoding="utf8"))
    for folder, items in SOUNDS.items():
        os.makedirs(os.path.join(A, "sounds", folder), exist_ok=True)
        for name, (fn, variants) in items.items():
            entry = {"subtitle": f"subtitles.{NS}.{folder}.{name}", "sounds": []}
            for v in range(variants):
                y = fn(2000 + 31 * v + sum(map(ord, name)))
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
