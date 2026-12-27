"""What stands in the loom vault, what Yan leaves behind, and the marks his fight makes (client/index/LoomRenderer, YanFx, GreatswordItem).

  python -E tools/gen_loom.py            models (loom_wheel, loom_stand, loom_pendulum, loom_press, greatsword), item icons, effect icons, marks
"""
import json
import math
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
import gen_yan as gy
import gen_you_adept as ya
import index_kit as ik
from adept_kit import add, begin, facing, hexc, noise
from gen_index_models import A, MOD, TEX, burning
from gen_you_adept import Rx, Ry, Rz

I0, I1, I2, I3 = hexc(0x171A17), hexc(0x2A2F29), hexc(0x454B40), hexc(0x6B7160)            # old iron, a little green
D0, D1, D2, D3 = hexc(0x1C1510), hexc(0x33271C), hexc(0x4C3B29), hexc(0x6A553B)            # old wood
GLYPH = ['1110010111', '0111101001', '1010111110', '1100111011', '0101101111']


def iron(seed=0):
    return lambda f, x, y, W, H: I0 if f == 'bottom' else I3 if (x + y + seed) % 9 == 0 or f == 'top' and x % 3 else I1 if noise(x, y, seed) < .4 else I2


def wood(seed=0):
    def p(f, x, y, W, H):
        g = noise(x if H > W else 0, y if H <= W else x, seed)
        return D0 if (y if H <= W else x) % 5 == 4 else D3 if g > .82 else D2 if g > .4 else D1
    return p


def ring(name, parent, r, w, d, n, paint, at=(0, 0, 0)):
    add(name, parent, at, [])
    for i in range(n):
        a = 2 * math.pi * i / n
        L = 2 * r * math.tan(math.pi / n) + .2
        add(f'{name}_{i}', name, (r * math.sin(a), -r * math.cos(a), 0), [((-L / 2, -w / 2, -d / 2), (L, w, d + .02 * (i % 2)), paint(i))], Rz(a))


def wheel():
    """The turning part, about its own hub: a double rim with a groove, ten turned spokes."""
    P = begin(64)
    add('wheel', 'body', (0, 0, 0), [((-1.4, -1.4, -1.2), (2.8, 2.8, 2.4), ik.gold(2)), ((-.6, -.6, -2.6), (1.2, 1.2, 5.2), iron(1))])
    ring('rim', 'wheel', 11.0, 1.1, 1.0, 20, lambda i: iron(i))
    ring('inner', 'wheel', 9.4, .6, .6, 16, lambda i: iron(i + 3))
    for i in range(10):
        a = 2 * math.pi * i / 10
        add(f'spoke_{i}', 'wheel', (0, 0, 0), [((-.3, -10.8, -.3), (.6, 9.6, .6), iron(i)), ((-.55, -7.4, -.55), (1.1, 1.4, 1.1), iron(i + 4)), ((-.5, -3.6, -.5), (1.0, .8, 1.0), ik.gold(i))], Rz(a))
    return P.s, P.parts


def stand():
    """What it stands on: a sloped bench on three legs, two uprights for the hub (12 above the floor), the flyer with its cone of thread."""
    P = begin(64)
    add('stand', 'body', (0, 24, 0), [])
    add('bench', 'stand', (0, -5.4, 0), [((-14, -.8, -1.6), (24, 1.6, 3.2), wood(1))], Rz(-.13))
    for i, (x, z, tx, tz) in enumerate(((-11.5, 0, .2, 0), (8, -1.4, -.12, -.26), (8, 1.4, -.12, .26))):
        add(f'leg_{i}', 'stand', (x, -6, z), [((-.6, 0, -.6), (1.2, 7.4, 1.2), wood(2 + i))], Rx(tz) @ Rz(tx))
    for s in (-1, 1):
        add(f'post_{s + 1}', 'stand', (0, -13.2, s * 1.9), [((-.6, -.6, -.4), (1.2, 8.6, .8), wood(6)), ((-.9, -1.0, -.5), (1.8, 1.8, 1.0), ik.gold(1))], Rx(-s * .03))
    add('flyer', 'stand', (-12.6, -9.6, 0), [((-.4, -.4, -2.4), (.8, .8, 4.8), iron(4)), ((-.5, 0, -.5), (1.0, 4.4, 1.0), wood(9))])
    add('cone', 'flyer', (0, -.6, 0), [((-1.1, -1.4, -1.8), (2.2, 2.2, 3.6), lambda f, x, y, W, H: ik.W0 if (x if f in ('left', 'right') else y) % 2 else ik.W2)])
    return P.s, P.parts


def pendulum():
    """A long gold spindle hung from a chain, its point writing; its length is the renderer's."""
    P = begin(64)
    add('pend', 'body', (0, 0, 0), [])
    prof = [(0, .5), (2, .9), (4, 1.5), (7, 2.5), (10, 3.3), (12, 2.9), (15, 2.0), (18, 1.2), (21, .7), (24, .25)]
    for i, ((y0, r0), (y1, r1)) in enumerate(zip(prof, prof[1:])):
        r = (r0 + r1) / 2
        for k in range(2):
            add(f'bob_{i}_{k}', 'pend', (0, y0, 0), [((-r, 0, -r), (2 * r, y1 - y0, 2 * r + .02 * k), lambda f, x, y, W, H, i=i: ik.A4 if x == W // 3 else ik.A1 if x == W - 1 else ik.A3 if (x + i) % 3 else ik.A2)], Ry(math.pi / 4 * k))
    ring('eye', 'pend', 1.3, .6, .7, 10, lambda i: ik.gold(i), (0, -1.3, 0))
    add('nib', 'pend', (0, 24, 0), [((-.2, 0, -.2), (.4, 1.6, .4), lambda *a: ik.INK)])
    return P.s, P.parts


def press():
    """Where they're stamped: an iron table, a bank of keys, and the seal on its arm over the paper."""
    P = begin(128)
    key = lambda f, x, y, W, H: ik.W1 if f == 'top' and 0 < x < W - 1 else ik.A2 if f == 'top' else I0
    add('table', 'body', (0, 24, 0), [((-14, -13, -7), (28, 1.6, 14), wood(3)), ((-13, -11.4, -6), (26, 2.0, 12), iron(5))])
    for i, (x, z) in enumerate(((-12, -5), (12, -5), (-12, 5), (12, 5))):
        add(f'tleg_{i}', 'table', (x, -10, z), [((-.8, 0, -.8), (1.6, 10, 1.6), iron(i)), ((-1.1, 9, -1.1), (2.2, 1, 2.2), ik.gold(i))])
    add('keys', 'table', (6.5, -13, 0), [((-6, -3.0, -4), (12, 3.0, 9), iron(8)), ((-5.4, -5.4, 2.4), (10.8, 2.6, 2.2), ik.gold(3)), ((-4.6, -9, 3.2), (9.2, 4.4, .3), lambda f, x, y, W, H: ik.INK if y % 3 == 1 and 1 < x < W - 2 and noise(x, y, 5) > .4 else ik.W0)])
    for r in range(3):
        add(f'row_{r}', 'keys', (0, -3.0 - .5 * r, -2.8 + 1.7 * r), [((-5 + k * 1.45 + .3 * r, -.7, -.5), (1.0, .8, 1.0), key) for k in range(7)])
    add('arm', 'table', (-7, -13, 5), [((-1, -9, -1), (2, 9, 2), iron(6)), ((-.8, -9.4, -8), (1.6, 1.6, 9), iron(7)), ((-1.2, -9.8, -8.4), (2.4, 2.2, 2.4), ik.gold(5))])
    add('seal', 'arm', (0, -7.8, -7.2), [((-.6, 0, -.6), (1.2, 3.6, 1.2), iron(2)), ((-1.8, 3.4, -1.8), (3.6, 1.4, 3.6), ik.gold(7))])
    add('sheet', 'table', (-7, -13.1, -2), [((-3.4, -.1, -4), (6.8, .2, 9), lambda f, x, y, W, H: ik.INK if f == 'top' and y % 3 == 1 and 2 < x < W - 3 and noise(x, y, 2) > .35 else ik.W0)])
    return P.s, P.parts


def sword():
    P = begin(gy.UNITS)
    add('r_hand', 'body', (0, 0, 0), [])
    gy.greatsword(False)
    return P.s, P.parts


FIGURES = {'loom_wheel': wheel, 'loom_stand': stand, 'loom_pendulum': pendulum, 'loom_press': press, 'greatsword': sword}


# ------------------------------------------------------------------------------------------------ flat things
def art(rows, pal, name, folder='item', size=None):
    im = Image.new('RGBA', (len(rows[0]), len(rows)))
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            if c in pal:
                im.putpixel((x, y), (*pal[c], 255))
    im.save(os.path.join(A, 'textures', folder, name + '.png'))


def sword_icon(name, lit):
    """The blade corner to corner, the chain across it (gone, and its heart blue, once it's off)."""
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    BL = [hexc(0x1846EB), hexc(0x6EB4FF), hexc(0xEBFAFF)]
    for y in range(32):
        for x in range(32):
            u, v = (x + 31 - y) / 2, (x - (31 - y)) / 2                                      # along it, across it
            if 11 <= u <= 29.5 and abs(v) <= min(3.2, (30 - u) * .6):
                e = abs(v)
                c = ik.INK if e > 2.4 or u > 28.8 else ik.B4 if e > 1.9 else (BL[2] if e < .6 else BL[1] if e < 1.3 else BL[0]) if lit else (ik.W4 if e < .3 else ik.W0 if e < 1.0 else ik.W2)
                px[x, y] = (*c, 255)
            elif 8.5 <= u < 11 and abs(v) <= 5:
                px[x, y] = (*(ik.INK if abs(v) > 4.2 else ik.A4 if v < -2 else ik.A3 if v < 1.5 else ik.A1), 255)
            elif 2 <= u < 8.5 and abs(v) <= 1:
                px[x, y] = (*(ik.A3 if u < 3.4 else ik.B3 if int(u + v) % 2 else ik.INK), 255)
    if not lit:
        for i in range(9):                                                                   # links down its middle, a lock at the root
            u = 13.5 + i * 1.6
            x, y = round(u), round(31 - u)
            for dx, dy in ((0, 0), (1, 0), (0, 1)):
                if 0 <= x + dx < 32 and 0 <= y + dy < 32:
                    px[x + dx, y + dy] = (*(ik.A4 if i % 2 else ik.A2), 255)
        for dx in range(-3, 4):
            for dy in range(-3, 4):
                if abs(dx) + abs(dy) <= 4:
                    px[13 + dx, 18 + dy] = (*(ik.INK if abs(dx) + abs(dy) == 4 or dx == 0 and -1 <= dy <= 1 else ik.A4 if dx + dy < -1 else ik.A3 if dx + dy < 2 else ik.A1), 255)
    im.save(os.path.join(A, 'textures', 'item', name + '.png'))


def stamp_icon():
    """A gold seal on a turned black handle; one petal of what it prints is missing."""
    im = Image.new('RGBA', (32, 32))
    d = ImageDraw.Draw(im)
    o = (*ik.INK, 255)
    d.ellipse((11, 1, 20, 9), fill=(*ik.B2, 255), outline=o)
    d.point([(13, 3), (14, 3), (13, 4)], fill=(*ik.B4, 255))
    d.rectangle((13, 9, 18, 17), fill=(*ik.B2, 255), outline=o)
    d.line((14, 10, 14, 16), fill=(*ik.B4, 255))
    d.rectangle((12, 11, 19, 12), fill=(*ik.A3, 255))
    d.polygon([(10, 17), (21, 17), (25, 22), (6, 22)], fill=(*ik.A2, 255), outline=o)
    d.line((11, 18, 19, 18), fill=(*ik.A4, 255))
    d.rectangle((5, 22, 26, 25), fill=(*ik.A3, 255), outline=o)
    d.line((6, 23, 20, 23), fill=(*ik.A4, 255))
    for x in range(7, 25):
        im.putpixel((x, 26), (*(hexc(0x1B4A8C) if x % 3 else hexc(0x0F2344)), 255))
    for x0, h in ((9, 2), (16, 4), (22, 1)):                                                 # it's still wet
        for y in range(h):
            im.putpixel((x0, 27 + y), (*hexc(0x0F2344), 255))
    im.save(os.path.join(A, 'textures', 'item', 'forgers_stamp.png'))


def unsent_icon():
    """A slip folded twice, never opened, tied with a blue thread; a line of it shows."""
    im = Image.new('RGBA', (32, 32))
    d = ImageDraw.Draw(im)
    o = (*ik.INK, 255)
    d.polygon([(6, 5), (24, 3), (27, 26), (9, 29)], fill=(*ik.W1, 255), outline=o)
    d.polygon([(6, 5), (24, 3), (25, 12), (7, 14)], fill=(*ik.W0, 255), outline=(*ik.W3, 255))
    d.line((8, 22, 26, 20), fill=(*ik.W3, 255))
    for i, y in enumerate((7, 9)):
        for x in range(9, 22):
            if noise(x, i, 4) > .35:
                im.putpixel((x, y - (x - 9) // 9), o)
    for t in range(24):                                                                      # the thread, once each way
        im.putpixel((16 + t // 12, 3 + t), (*(hexc(0x43D2F4) if t % 3 else hexc(0xC4FBFF)), 255))
    for t in range(20):
        im.putpixel((7 + t, 18 - t // 9), (*(hexc(0x1E8CF0) if t % 3 else hexc(0xC4FBFF)), 255))
    for dx, dy in ((-2, -2), (-3, -1), (-2, 0), (2, -2), (3, -1), (2, 0), (-1, 1), (1, 1), (-2, 3), (2, 3), (0, 0)):
        im.putpixel((17 + dx, 17 + dy), (*hexc(0x43D2F4), 255))
    im.save(os.path.join(A, 'textures', 'item', 'unsent_prescript.png'))


def effects():
    I, B, L, G, g = ik.INK, hexc(0x1E4FB4), hexc(0x43D2F4), ik.A3, ik.A1
    pal = dict(i=I, b=B, l=L, g=G, d=g, w=ik.W0, W=ik.W2)
    art(['..................', '......iiiiii......', '....iiwwwwwwii....', '...iwwwwwwwWWWi...', '...iwwwiiwwwWWi...', '..iwwwiiiiwwwWWi..', '..iwwiiiiiiiwwWi..', '..iwwwiiiiiiiWWi..', '..iwwiiiiwiiiiWi..', '..iwwwiiiiiiiWWi..', '..iWwiiliiiiwWWi..',
         '...iWiiliwiiWWi...', '...iWWibwwilWWi...', '....iibiWWibii....', '.....ibi..ibi.....', '......i....i......', '......i...........', '..................'], pal, 'erosion', 'mob_effect')
    art(['..................', '.....iiiiiiii.....', '....igggggggdi....', '...iggiiiiiigdi...', '...igi......idi...', '...igi......idi...', '...igi......idi...', '..iiiiiiiiiiiiii..', '..iggggggggggddi..', '..iggggiiiiggddi..', '..igggiiiiiigddi..',
         '..iggggiiiiggddi..', '..igggggiigggddi..', '..iggggiiiiggddi..', '..iggggggggggddi..', '..iddddddddddddi..', '..iiiiiiiiiiiiii..', '..................'], pal, 'index_lock', 'mob_effect')


def marks():
    """Black and white, tinted as they're drawn: brand (what the finger writes), ring (where the blade comes down), script (bands of writing), blot (ink on the floor)."""
    out = os.path.join(A, 'textures', 'entity', 'index')
    S = 256
    rng = np.random.default_rng(7)

    def save(im, n):
        a = np.asarray(im.resize((im.width // 2, im.height // 2), Image.LANCZOS))
        Image.fromarray(np.dstack([np.full(a.shape, 255, np.uint8)] * 3 + [a]).astype(np.uint8), 'RGBA').save(os.path.join(out, n + '.png'))
    # our own letters: strokes on a small grid, nobody's alphabet
    def letter(d, x, y, s, w, r):
        pts = [(0, 0), (1, 0), (2, 0), (0, 1), (1, 1), (2, 1), (0, 2), (1, 2), (2, 2), (0, 3), (1, 3), (2, 3)]
        at = pts[r.integers(12)]
        for _ in range(r.integers(4, 7)):
            to = pts[r.integers(12)]
            d.line((x + at[0] * s / 2, y + at[1] * s / 2, x + to[0] * s / 2, y + to[1] * s / 2), fill=255, width=w)
            at = to
    im = Image.new('L', (S * 2, S * 2))
    d = ImageDraw.Draw(im)
    c = S
    for r, w in ((236, 9), (214, 4), (120, 6)):
        d.ellipse((c - r, c - r, c + r, c + r), outline=255, width=w)
    for i in range(5):                                                                       # five strokes across it, as the finger goes
        a, b = 2 * math.pi * i / 5 - math.pi / 2, 2 * math.pi * (i + 2) / 5 - math.pi / 2
        d.line((c + 205 * math.cos(a), c + 205 * math.sin(a), c + 205 * math.cos(b), c + 205 * math.sin(b)), fill=255, width=13)
    for i in range(12):
        a = 2 * math.pi * i / 12
        letter(d, c + 166 * math.cos(a) - 14, c + 166 * math.sin(a) - 20, 26, 5, rng)
    d.ellipse((c - 26, c - 40, c + 26, c + 12), fill=255)
    d.polygon([(c - 10, c), (c + 10, c), (c + 20, c + 52), (c - 20, c + 52)], fill=255)      # a keyhole
    save(im, 'fx_brand')
    im = Image.new('L', (S * 2, S * 2))
    d = ImageDraw.Draw(im)
    for r, w in ((246, 10), (190, 5)):
        d.ellipse((c - r, c - r, c + r, c + r), outline=255, width=w)
    for i in range(24):
        a = 2 * math.pi * i / 24
        letter(d, c + 217 * math.cos(a) - 9, c + 217 * math.sin(a) - 14, 18, 4, rng)
    for i in range(4):
        a = math.pi / 2 * i
        q = lambda r, da: (c + r * math.cos(a + da), c + r * math.sin(a + da))
        d.polygon([q(186, -.14), q(186, .14), q(96, 0)], fill=255)
    d.line((c - 60, c, c + 60, c), fill=255, width=6)
    d.line((c, c - 60, c, c + 60), fill=255, width=6)
    save(im, 'fx_ring')
    im = Image.new('L', (S * 8, S))
    d = ImageDraw.Draw(im)
    for row in range(4):
        x = 0
        while x < S * 8 - 40:
            s = int(rng.integers(22, 40))
            if rng.random() > .12:
                letter(d, x, 8 + row * 62, s, int(rng.integers(3, 7)), rng)
            x += s + int(rng.integers(6, 14))
    for _ in range(90):
        x, y, l = rng.integers(0, S * 8), rng.integers(0, S), rng.integers(60, 420)
        d.line((x, y, x + l, y + rng.integers(-14, 14)), fill=int(rng.integers(90, 220)), width=int(rng.integers(1, 4)))
    save(im, 'fx_script')
    # the letters one at a time (8 by 2): black, burning blue round the edge
    im, own = Image.new('L', (512, 128)), np.random.default_rng(16)
    d = ImageDraw.Draw(im)
    for i in range(16):
        letter(d, i % 8 * 64 + 19, i // 8 * 64 + 13, 25, 6, own)
    core = np.asarray(im).astype(float) / 255
    halo = np.clip(np.asarray(im.filter(ImageFilter.MaxFilter(7)).filter(ImageFilter.GaussianBlur(3))).astype(float) / 255 * 1.25, 0, 1)
    rgb = np.array((6., 12, 34)) * core[..., None] + np.array((46., 132, 255)) * (1 - core[..., None])
    Image.fromarray(np.dstack([rgb, np.maximum(core, halo) * 255]).astype(np.uint8), 'RGBA').save(os.path.join(TEX, 'fx_letters.png'))
    im = Image.new('L', (S, S))
    a = np.zeros((S, S))
    yy, xx = np.mgrid[0:S, 0:S] - S / 2 + .5
    th, rr = np.arctan2(yy, xx), np.hypot(xx, yy)
    edge = 92 + sum(k * np.sin(n * th + p) for n, k, p in ((3, 6, .4), (5, 7, 2), (9, 5, 1), (14, 4, 3), (23, 3, .3)))
    a[rr < edge] = 235
    for i in range(26):
        t, r0, s = rng.random() * 6.28, rng.uniform(98, 122), rng.uniform(1.5, 6)
        a[np.hypot(xx - r0 * math.cos(t), yy - r0 * math.sin(t)) < s] = 235
    save(Image.fromarray(a.astype(np.uint8)), 'fx_blot')


def main():
    for name, fn in FIGURES.items():
        ps, ls = fn()
        px = np.asarray(ps.px).copy()
        assert (ya.P.v + ya.P.row) * 2 <= px.shape[0], (name, ya.P.v + ya.P.row)
        Image.fromarray(px, 'RGBA').save(os.path.join(TEX, name + '_parts.png'))
        if name == 'greatsword':
            burning(name, px, ls)
        json.dump({'texture': f'projectminecraft:textures/entity/index/{name}_parts.png', 'parts': ls, 'sheet': px.shape[0] // 2}, open(os.path.join(MOD, name + '_parts.json'), 'w'), indent=1)
        print(name, len(ls), 'parts, sheet', px.shape[0])
    sword_icon('locked_greatsword', False)
    sword_icon('locked_greatsword_open', True)
    stamp_icon()
    unsent_icon()
    effects()
    marks()
    hand = lambda rot, tr, sc: {'rotation': rot, 'translation': tr, 'scale': [sc] * 3}
    items = os.path.join(A, 'models', 'item')
    dump = lambda o, n: json.dump(o, open(os.path.join(items, n + '.json'), 'w'), indent=1)
    # (it hangs from the fist with its point behind and down, as he drags it; in first person it stands up from the hand)
    dump({'parent': 'minecraft:builtin/entity', 'gui_light': 'front', 'display': {'thirdperson_righthand': hand([-62, 0, 0], [0, 0, 1], 1.2), 'thirdperson_lefthand': hand([-62, 0, 0], [0, 0, 1], 1.2),
          'firstperson_righthand': hand([62, 0, -6], [1.5, 1.5, -1], .55), 'firstperson_lefthand': hand([62, 0, 6], [1.5, 1.5, -1], .55)}}, 'locked_greatsword_3d')
    for n in ('locked_greatsword', 'locked_greatsword_open'):
        flat = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}
        o = {'loader': 'neoforge:separate_transforms', 'base': {'parent': 'projectminecraft:item/locked_greatsword_3d'}, 'perspectives': {k: flat for k in ('gui', 'ground', 'fixed')}}
        if n == 'locked_greatsword':
            o['overrides'] = [{'predicate': {'projectminecraft:open': 1}, 'model': 'projectminecraft:item/locked_greatsword_open'}]
        dump(o, n)
    for n in ('forgers_stamp', 'unsent_prescript'):
        dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, n)


if __name__ == '__main__':
    main()
