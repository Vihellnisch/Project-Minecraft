"""Cavernous Wailing's own effects: particle sprites and the effect icons (Tremor, Gloominess, Blubberbubble).

Tremor is drawn in Limbus's language for it (amber, a seismograph spike between sound waves; the burst a starburst round it),
painted here from scratch; the resin is the toad's blue. Everything is drawn 4x and brought down, at 2x the vanilla size.

  particles: tremor_spike, tremor_burst, tremor_wave (flat), croak_ring (flat), croak_hit, stun_star, resin_drop, resin_bubble
  icons:     mob_effect/tremor, gloominess, blubberbubble
Writes textures/particle/*.png, particles/*.json, textures/mob_effect/*.png and run-tour/gifs/toad_fx_preview.png.
"""
import json, math, os, random
from PIL import Image, ImageDraw, ImageFilter

A = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
SS = 4
AMBER_CORE, AMBER, AMBER_DEEP, AMBER_GLOW = (255, 242, 210), (255, 178, 66), (226, 104, 18), (255, 128, 10)
BLUE_HI, BLUE, BLUE_DEEP, BLUE_DARK = (150, 222, 246), (52, 92, 214), (30, 50, 150), (16, 24, 70)


def canvas(n):
    return Image.new('RGBA', (n * SS, n * SS), (0, 0, 0, 0))


def down(im, n):
    return im.resize((n, n), Image.LANCZOS)


def glow(shape, color, radius, strength=1.0):
    """A soft glow of `color` from the alpha of `shape` (big canvas)."""
    a = shape.getchannel('A').filter(ImageFilter.GaussianBlur(radius * SS))
    a = a.point(lambda v: min(255, int(v * 1.8 * strength)))
    g = Image.new('RGBA', shape.size, color + (0,))
    g.putalpha(a)
    return g


def soft(n, draw, color, blur):
    """A soft fill: `draw(ImageDraw)` paints a mask (0-255) that's blurred, in one colour (no dark fringes)."""
    m = Image.new('L', (n * SS, n * SS), 0)
    draw(ImageDraw.Draw(m))
    g = Image.new('RGBA', m.size, color + (0,))
    g.putalpha(m.filter(ImageFilter.GaussianBlur(blur * SS)))
    return g


def stack(*layers):
    out = Image.new('RGBA', layers[0].size, (0, 0, 0, 0))
    for l in layers: out.alpha_composite(l)
    return out


def fade(im, k):
    im = im.copy()
    im.putalpha(im.getchannel('A').point(lambda v: int(v * k)))
    return im


def waveform(n, cx, cy, w, h, seed, peaks=(0.35, 1.0, 0.55)):
    """A seismograph line across, its peaks in the middle (points in big-canvas px)."""
    rnd = random.Random(seed)
    pts = []
    steps = 13
    for i in range(steps + 1):
        t = i / steps
        x = cx - w / 2 + w * t
        env = math.exp(-((t - 0.5) / 0.2) ** 2)
        if i in (0, steps): y = cy
        else:
            amp = h / 2 * env * (peaks[i % 3] * (0.75 + 0.5 * rnd.random()))
            y = cy + (amp if i % 2 else -amp)
        pts.append((x * SS, y * SS))
    return pts


def line(d, pts, color, width):
    d.line(pts, fill=color, width=max(1, int(width * SS)), joint='curve')
    r = width * SS / 2
    for x, y in pts: d.ellipse([x - r, y - r, x + r, y + r], fill=color)


# ------------------------------------------------------------------ Tremor

def tremor_spike(f):
    n = 16
    im = canvas(n)
    d = ImageDraw.Draw(im)
    pts = waveform(n, 8, 8, 13, 12, 10 + f)
    line(d, pts, AMBER_DEEP + (255,), 2.2)
    line(d, pts, AMBER + (255,), 1.4)
    line(d, pts, AMBER_CORE + (255,), 0.6)
    return down(stack(glow(im, AMBER_GLOW, 1.2), im), n)


def star(cx, cy, ro, ri, k, rot=0.0):
    pts = []
    for i in range(k * 2):
        a = rot + i * math.pi / k
        r = ro if i % 2 == 0 else ri * (0.85 + 0.3 * ((i * 7) % 3) / 2)
        pts.append(((cx + math.cos(a) * r) * SS, (cy + math.sin(a) * r) * SS))
    return pts


def tremor_burst(f):
    n = 32
    im = canvas(n)
    d = ImageDraw.Draw(im)
    grow = [0.45, 0.78, 1.0, 1.08, 1.14, 1.2][f]
    ro, ri = 14.5 * grow, 8.2 * grow
    if f <= 3:
        d.polygon(star(16, 16, ro, ri, 9, 0.2), fill=AMBER_DEEP + (255,))
        d.polygon(star(16, 16, ro - 1.6, ri - 1.4, 9, 0.2), fill=AMBER + (255,))
        d.polygon(star(16, 16, (ro - 1.6) * 0.62, (ri - 1.4) * 0.62, 9, 0.2), fill=AMBER_CORE + (230,))
        pts = waveform(n, 16, 16, 18 * min(1, grow), 14 * min(1, grow), 3 + f)
        line(d, pts, AMBER_DEEP + (255,), 1.8)
        line(d, pts, (255, 255, 240, 255), 0.8)
        if f == 3: im = fade(im, 0.75)
    else:
        # it breaks apart: the star's points flung out as shards
        for i in range(9):
            a = 0.2 + i * 2 * math.pi / 9
            r0, r1 = ri * 0.9, ro
            p = [((16 + math.cos(a) * r1) * SS, (16 + math.sin(a) * r1) * SS),
                 ((16 + math.cos(a + 0.16) * r0) * SS, (16 + math.sin(a + 0.16) * r0) * SS),
                 ((16 + math.cos(a - 0.16) * r0) * SS, (16 + math.sin(a - 0.16) * r0) * SS)]
            d.polygon(p, fill=AMBER + (255,), outline=AMBER_DEEP + (255,))
        im = fade(im, 0.7 if f == 4 else 0.35)
    return down(stack(glow(im, AMBER_GLOW, 2.0), im), n)


def tremor_wave(f):
    """Flat on the ground: a jagged ring of amber, cracks running out of it."""
    n = 64
    im = canvas(n)
    d = ImageDraw.Draw(im)
    rnd = random.Random(40 + f)
    pts = []
    k = 44
    for i in range(k + 1):
        a = i / k * 2 * math.pi
        r = 26 + (2.4 if i % 2 else -2.4) * (0.6 + 0.6 * rnd.random())
        pts.append(((32 + math.cos(a) * r) * SS, (32 + math.sin(a) * r) * SS))
    line(d, pts, AMBER_DEEP + (220,), 2.6)
    line(d, pts, AMBER + (255,), 1.5)
    line(d, pts, AMBER_CORE + (255,), 0.6)
    for i in range(7):
        a = rnd.random() * 2 * math.pi
        r = 22 + rnd.random() * 3
        c = [((32 + math.cos(a) * r) * SS, (32 + math.sin(a) * r) * SS)]
        for j in range(3):
            r += 2.2 + rnd.random() * 1.5
            a += (rnd.random() - 0.5) * 0.25
            c.append(((32 + math.cos(a) * r) * SS, (32 + math.sin(a) * r) * SS))
        line(d, c, AMBER + (200,), 0.8)
    inner = soft(n, lambda m: m.ellipse([10 * SS, 10 * SS, 54 * SS, 54 * SS], outline=80, width=int(5 * SS)), AMBER_GLOW, 3)
    return down(stack(inner, glow(im, AMBER_GLOW, 2.2), im), n)


def stun_star(f):
    n = 16
    im = canvas(n)
    d = ImageDraw.Draw(im)
    s = [0.55, 1.0, 0.8, 0.6][f]
    d.polygon(star(8, 8, 7 * s, 1.9 * s, 4, -math.pi / 2 + f * 0.25), fill=AMBER + (255,), outline=AMBER_DEEP + (255,))
    d.polygon(star(8, 8, 4 * s, 1.0 * s, 4, -math.pi / 2 + f * 0.25), fill=AMBER_CORE + (255,))
    out = down(stack(glow(im, AMBER_GLOW, 1.0), im), n)
    return fade(out, 0.55) if f == 3 else out


# ------------------------------------------------------------------ the croak, the resin

def croak_ring(f):
    """Flat: a ring of the toad's resin rolling out, beads of it along the edge (128: it grows ten blocks wide)."""
    n = 128
    im = canvas(n)
    d = ImageDraw.Draw(im)
    d.ellipse([4 * SS, 4 * SS, 124 * SS, 124 * SS], outline=BLUE_DEEP + (200,), width=int(3.4 * SS))
    d.ellipse([4.8 * SS, 4.8 * SS, 123.2 * SS, 123.2 * SS], outline=BLUE + (255,), width=int(1.9 * SS))
    d.ellipse([5.3 * SS, 5.3 * SS, 122.7 * SS, 122.7 * SS], outline=BLUE_HI + (230,), width=int(0.7 * SS))
    rnd = random.Random(70 + f)
    for i in range(28):
        a = i / 28 * 2 * math.pi + rnd.random() * 0.15
        r = 60.6 + (rnd.random() - 0.5) * 1.6
        x, y, rr = 64 + math.cos(a) * r, 64 + math.sin(a) * r, 1.0 + rnd.random() * 0.8
        d.ellipse([(x - rr) * SS, (y - rr) * SS, (x + rr) * SS, (y + rr) * SS], fill=BLUE + (255,), outline=BLUE_DARK + (255,))
        d.ellipse([(x - rr * 0.4) * SS, (y - rr * 0.6) * SS, (x) * SS, (y - rr * 0.1) * SS], fill=BLUE_HI + (255,))
    inner = soft(n, lambda m: m.ellipse([12 * SS, 12 * SS, 116 * SS, 116 * SS], outline=60, width=int(6 * SS)), BLUE, 4)
    return down(stack(inner, glow(im, BLUE, 1.5, 0.7), im), n)


def croak_hit(f):
    """Facing you: the croak's waves round what it strikes."""
    n = 32
    im = canvas(n)
    d = ImageDraw.Draw(im)
    for j in range(3):
        r = 4 + j * 4.2 + f * 1.6
        if r > 15: continue
        a = 255 if j == 0 else 200 - j * 40
        a = int(a * (1 - f / 5))
        for ang0 in (-50, 130):
            box = [(16 - r) * SS, (16 - r) * SS, (16 + r) * SS, (16 + r) * SS]
            d.arc(box, ang0, ang0 + 100, fill=BLUE_DEEP + (a,), width=int(2.4 * SS))
            d.arc(box, ang0 + 4, ang0 + 96, fill=BLUE_HI + (a,), width=int(1.0 * SS))
    return down(stack(glow(im, BLUE, 1.4, 0.8), im), n)


def resin_drop(f):
    n = 16
    im = canvas(n)
    d = ImageDraw.Draw(im)
    if f == 0:      # a falling tear of resin
        tear = [((8 + 3.6 * math.sin(t) * math.sin(t / 2)) * SS, (2 + 5.6 * (1 - math.cos(t))) * SS) for t in [i / 40 * 2 * math.pi for i in range(41)]]
        d.polygon(tear, fill=BLUE + (255,), outline=BLUE_DARK + (255,), width=SS)
        d.ellipse([6 * SS, 7.5 * SS, 8 * SS, 9.6 * SS], fill=BLUE_HI + (255,))
    elif f == 1:    # round
        d.ellipse([4 * SS, 4.5 * SS, 12 * SS, 12.5 * SS], fill=BLUE + (255,), outline=BLUE_DARK + (255,), width=SS)
        d.ellipse([5.6 * SS, 6 * SS, 8 * SS, 8.4 * SS], fill=BLUE_HI + (255,))
    else:           # splat
        k = 1.0 if f == 2 else 0.8
        d.ellipse([(8 - 6.5 * k) * SS, 9 * SS, (8 + 6.5 * k) * SS, 13 * SS], fill=BLUE_DEEP + (255,), outline=BLUE_DARK + (255,), width=SS)
        d.ellipse([(8 - 4 * k) * SS, 9.6 * SS, (8 + 2 * k) * SS, 11 * SS], fill=BLUE + (255,))
        for x, y in ((2.5, 6), (13, 5.5), (8, 4)):
            yy = y + (1.5 if f == 3 else 0)
            d.ellipse([(x - 1) * SS, (yy - 1) * SS, (x + 1) * SS, (yy + 1) * SS], fill=BLUE + (255,))
        if f == 3: im = fade(im, 0.6)
    return down(im, n)


def resin_bubble(f):
    n = 16
    im = canvas(n)
    d = ImageDraw.Draw(im)
    if f < 2:
        w = 0.4 if f else 0
        d.ellipse([(2.5 - w) * SS, (2.5 + w) * SS, (13.5 + w) * SS, (13.5 - w) * SS], fill=BLUE + (120,), outline=BLUE_DEEP + (255,), width=int(1.2 * SS))
        d.ellipse([(3.5 - w) * SS, (3.5 + w) * SS, (12.5 + w) * SS, (12.5 - w) * SS], outline=BLUE_HI + (150,), width=int(0.6 * SS))
        d.ellipse([4.6 * SS, 4.4 * SS, 7.6 * SS, 7.2 * SS], fill=(235, 250, 255, 255))
        d.ellipse([9.6 * SS, 9.8 * SS, 10.8 * SS, 11 * SS], fill=BLUE_HI + (220,))
    else:
        r = 6.5 if f == 2 else 7.5
        for i in range(8):
            a = i / 8 * 2 * math.pi + 0.3
            x, y = 8 + math.cos(a) * r, 8 + math.sin(a) * r
            rr = 1.1 if f == 2 else 0.7
            d.ellipse([(x - rr) * SS, (y - rr) * SS, (x + rr) * SS, (y + rr) * SS], fill=BLUE_HI + (255,))
        if f == 2: d.ellipse([3 * SS, 3 * SS, 13 * SS, 13 * SS], outline=BLUE_HI + (140,), width=int(0.6 * SS))
        else: im = fade(im, 0.6)
    return down(im, n)


# ------------------------------------------------------------------ the icons (36: 2x the GUI's 18)

def icon_tremor():
    n = 36
    im = canvas(n)
    d = ImageDraw.Draw(im)
    for side in (-1, 1):
        for j, r in enumerate((11, 15.5)):
            box = [(18 - r) * SS, (18 - r) * SS, (18 + r) * SS, (18 + r) * SS]
            a0 = 140 if side < 0 else -40
            d.arc(box, a0, a0 + 80, fill=AMBER_DEEP + (255,), width=int(3.2 * SS))
            d.arc(box, a0 + 3, a0 + 77, fill=AMBER + (255,), width=int(1.8 * SS))
    pts = waveform(n, 18, 18, 15, 26, 7, peaks=(0.45, 1.0, 0.6))
    line(d, pts, AMBER_DEEP + (255,), 3.0)
    line(d, pts, AMBER + (255,), 1.9)
    line(d, pts, AMBER_CORE + (255,), 0.8)
    return down(stack(glow(im, AMBER_GLOW, 1.4, 0.9), im), n)


def icon_gloominess():
    """A tear of the toad's resin, its slit eye shut downcast."""
    n = 36
    im = canvas(n)
    d = ImageDraw.Draw(im)
    d.polygon([(18 * SS, 3 * SS), (28 * SS, 20 * SS), (8 * SS, 20 * SS)], fill=BLUE_DEEP + (255,))
    d.ellipse([7.5 * SS, 12 * SS, 28.5 * SS, 33 * SS], fill=BLUE_DEEP + (255,))
    d.polygon([(18 * SS, 5.5 * SS), (26 * SS, 20 * SS), (10 * SS, 20 * SS)], fill=BLUE + (255,))
    d.ellipse([9.5 * SS, 14 * SS, 26.5 * SS, 31 * SS], fill=BLUE + (255,))
    d.ellipse([11.5 * SS, 15 * SS, 16 * SS, 20 * SS], fill=BLUE_HI + (255,))
    d.arc([12 * SS, 18 * SS, 24 * SS, 27 * SS], 200, 340, fill=BLUE_DARK + (255,), width=int(1.8 * SS))
    d.polygon([(17 * SS, 24 * SS), (19 * SS, 24 * SS), (18 * SS, 29.5 * SS)], fill=BLUE_DARK + (255,))
    return down(stack(glow(im, BLUE_DARK, 1.2), im), n)


def icon_blubberbubble():
    n = 36
    im = canvas(n)
    d = ImageDraw.Draw(im)
    d.ellipse([3 * SS, 3 * SS, 33 * SS, 33 * SS], fill=BLUE + (150,), outline=BLUE_DEEP + (255,), width=int(2.4 * SS))
    d.ellipse([5.5 * SS, 5.5 * SS, 30.5 * SS, 30.5 * SS], outline=BLUE_HI + (170,), width=int(1.0 * SS))
    d.ellipse([8 * SS, 7.5 * SS, 15.5 * SS, 14 * SS], fill=(235, 250, 255, 255))
    d.ellipse([22 * SS, 23 * SS, 25.5 * SS, 26.5 * SS], fill=BLUE_HI + (230,))
    for x, y, r in ((24, 9, 1.6), (9, 24, 1.2)):
        d.ellipse([(x - r) * SS, (y - r) * SS, (x + r) * SS, (y + r) * SS], fill=BLUE_HI + (200,))
    return down(stack(glow(im, BLUE, 1.2, 0.7), im), n)


PARTICLES = {
    'tremor_spike': (tremor_spike, 4), 'tremor_burst': (tremor_burst, 6), 'tremor_wave': (tremor_wave, 3),
    'stun_star': (stun_star, 4), 'croak_ring': (croak_ring, 2), 'croak_hit': (croak_hit, 4),
    'resin_drop': (resin_drop, 4), 'resin_bubble': (resin_bubble, 4),
}
ICONS = {'tremor': icon_tremor, 'gloominess': icon_gloominess, 'blubberbubble': icon_blubberbubble}

if __name__ == '__main__':
    os.makedirs(os.path.join(A, 'textures', 'particle'), exist_ok=True)
    os.makedirs(os.path.join(A, 'particles'), exist_ok=True)
    os.makedirs(os.path.join(A, 'textures', 'mob_effect'), exist_ok=True)
    rows = []
    for name, (fn, k) in PARTICLES.items():
        frames = [fn(f) for f in range(k)]
        for f, im in enumerate(frames): im.save(os.path.join(A, 'textures', 'particle', '%s_%d.png' % (name, f)))
        with open(os.path.join(A, 'particles', name + '.json'), 'w') as fh:
            json.dump({'textures': ['projectminecraft:%s_%d' % (name, f) for f in range(k)]}, fh, indent=2)
        rows.append(frames)
    icons = [fn() for fn in ICONS.values()]
    for (name, _), im in zip(ICONS.items(), icons): im.save(os.path.join(A, 'textures', 'mob_effect', name + '.png'))
    # preview: each particle's frames at 96 px, on dark and light; the icons
    cell = 96
    sheet = Image.new('RGBA', (cell * 6 * 2, cell * (len(rows) + 1)), (0, 0, 0, 255))
    for bg, x0 in (((34, 34, 42, 255), 0), ((200, 196, 186, 255), cell * 6)):
        ImageDraw.Draw(sheet).rectangle([x0, 0, x0 + cell * 6, sheet.height], fill=bg)
        for r, frames in enumerate(rows + [icons]):
            for c, im in enumerate(frames):
                sheet.alpha_composite(im.resize((cell, cell), Image.NEAREST), (x0 + c * cell, r * cell))
    os.makedirs(os.path.join(os.path.dirname(__file__), '..', 'run-tour', 'gifs'), exist_ok=True)
    sheet.save(os.path.join(os.path.dirname(__file__), '..', 'run-tour', 'gifs', 'toad_fx_preview.png'))
    print('toad fx written:', ', '.join(PARTICLES), '+ icons', ', '.join(ICONS))
