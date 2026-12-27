"""Faust's Mirror terminal: the textures the screen draws (client/identity/MirrorScreen), all drawn here at 2x.

Out: textures/gui/mirror/*.png and the preview run-tour/gifs/mirror_ui_preview.png.
- vignette: soft dark edges, stretched over the screen
- grain: film grain, tiled and jittered
- glow: a soft round light, tinted when drawn (dust, sparks, flares)
- emblem: the red round sinner-style emblem (a coffin under a crown of thorns)
- lock: a small gold padlock for the worlds the Mirror can't reach
- card_front / card_back: the Wild Hunt Identity Card, for the extract
"""
import math
import os
import sys
import random

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projectminecraft', 'textures', 'gui', 'mirror')
FONT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projectminecraft', 'font', 'oswald.ttf')
SS = 4

GOLD = (242, 193, 78)
GOLD_HI = (255, 236, 176)
GOLD_DK = (150, 98, 30)
RED = (178, 34, 38)
RED_DK = (96, 14, 18)
RED_HI = (230, 76, 64)
BONE = (240, 230, 214)
NAVY = (30, 40, 70)
NAVY_DK = (14, 18, 36)
PINK = (226, 146, 206)


def canvas(w, h=None):
    return Image.new('RGBA', (w * SS, (h or w) * SS), (0, 0, 0, 0))


def down(im, w, h=None):
    return im.resize((w, h or w), Image.LANCZOS)


def save(im, name):
    os.makedirs(OUT, exist_ok=True)
    im.save(os.path.join(OUT, name + '.png'))
    return im


def vignette():
    n = 256
    im = Image.new('L', (n, n))
    px = im.load()
    for y in range(n):
        for x in range(n):
            dx, dy = (x + 0.5) / n * 2 - 1, (y + 0.5) / n * 2 - 1
            r = math.sqrt(dx * dx * 0.8 + dy * dy)
            a = max(0.0, min(1.0, (r - 0.45) / 0.75))
            px[x, y] = int(255 * a ** 1.6)
    out = Image.new('RGBA', (n, n), (0, 0, 0, 0))
    out.putalpha(im)
    return save(out, 'vignette')


def grain():
    n = 128
    rnd = random.Random(7)
    im = Image.new('RGBA', (n, n))
    px = im.load()
    for y in range(n):
        for x in range(n):
            v = rnd.random()
            if v > 0.5:
                px[x, y] = (255, 240, 220, int((v - 0.5) * 2 * 90))
            else:
                px[x, y] = (0, 0, 0, int((0.5 - v) * 2 * 110))
    return save(im, 'grain')


def glow():
    n = 64
    im = Image.new('RGBA', (n, n), (255, 255, 255, 0))
    a = Image.new('L', (n, n))
    px = a.load()
    for y in range(n):
        for x in range(n):
            r = math.hypot(x + 0.5 - n / 2, y + 0.5 - n / 2) / (n / 2)
            px[x, y] = int(255 * max(0.0, 1 - r) ** 2.2)
    im.putalpha(a)
    return save(im, 'glow')


def thorns(d, cx, cy, r, w, col, n, seed):
    """A ring of thorny vine round (cx, cy)."""
    rnd = random.Random(seed)
    pts = []
    for i in range(181):
        a = i / 180 * 2 * math.pi
        rr = r + math.sin(a * 7 + seed) * w * 0.6
        pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr * 0.42))
    d.line(pts, fill=col, width=int(w), joint='curve')
    for i in range(n):
        a = i / n * 2 * math.pi + rnd.random() * 0.3
        x, y = cx + math.cos(a) * r, cy + math.sin(a) * r * 0.42
        out = 1 if rnd.random() < 0.5 else -1
        tx, ty = x + math.cos(a) * w * 2.4 * out, y + (math.sin(a) * 0.42 * out - 0.8) * w * 2.4
        d.polygon([(x - w * 0.7, y), (x + w * 0.7, y), (tx, ty)], fill=col)


def disc():
    """The red round sinner-style badge every Identity's emblem sits on."""
    n = 128
    im = canvas(n)
    d = ImageDraw.Draw(im)
    s = SS
    c = n * s / 2
    # the red disc, a darker rim, a fine bone ring
    d.ellipse([2 * s, 2 * s, (n - 2) * s, (n - 2) * s], fill=RED_DK + (255,))
    d.ellipse([7 * s, 7 * s, (n - 7) * s, (n - 7) * s], fill=RED + (255,))
    glow_l = Image.new('L', im.size, 0)
    ImageDraw.Draw(glow_l).ellipse([20 * s, 14 * s, (n - 36) * s, (n - 50) * s], fill=90)
    glow_l = glow_l.filter(ImageFilter.GaussianBlur(14 * s))
    hi = Image.new('RGBA', im.size, RED_HI + (0,))
    hi.putalpha(glow_l)
    im.alpha_composite(hi)
    d = ImageDraw.Draw(im)
    d.ellipse([10 * s, 10 * s, (n - 10) * s, (n - 10) * s], outline=BONE + (230,), width=int(2.2 * s))
    return im, d, s, c, n


def emblem():
    im, d, s, c, n = disc()
    # a coffin, standing
    cw, ch, cy = 30 * s, 58 * s, c + 12 * s
    coffin = [(c - cw * 0.32, cy - ch / 2), (c + cw * 0.32, cy - ch / 2), (c + cw / 2, cy - ch * 0.22),
              (c + cw * 0.3, cy + ch / 2), (c - cw * 0.3, cy + ch / 2), (c - cw / 2, cy - ch * 0.22)]
    d.polygon(coffin, fill=(28, 10, 12, 255))
    d.line(coffin + [coffin[0]], fill=BONE + (255,), width=int(2.4 * s), joint='curve')
    # its cross
    d.line([(c, cy - ch * 0.3), (c, cy + ch * 0.26)], fill=BONE + (255,), width=int(2.6 * s))
    d.line([(c - cw * 0.22, cy - ch * 0.12), (c + cw * 0.22, cy - ch * 0.12)], fill=BONE + (255,), width=int(2.6 * s))
    # the crown of thorns over it
    thorns(d, c, cy - ch / 2 - 4 * s, 24 * s, 2.6 * s, BONE + (255,), 14, 3)
    return save(down(im, n), 'emblem')


def emblem_middle():
    """The Middle: a clenched fist raised, knuckles out, under a bar of tally marks (every debt counted)."""
    im, d, s, c, n = disc()
    ink, bone = (28, 10, 12, 255), BONE + (255,)
    # the wrist and forearm up from the bottom
    d.rounded_rectangle([c - 13 * s, c + 8 * s, c + 13 * s, c + 44 * s], radius=int(4 * s), fill=ink, outline=bone, width=int(2.4 * s))
    # the fist: the back of the hand, four knuckles on top, the thumb wrapped across
    d.rounded_rectangle([c - 22 * s, c - 18 * s, c + 22 * s, c + 14 * s], radius=int(7 * s), fill=ink, outline=bone, width=int(2.4 * s))
    for i in range(4):
        x = c - 22 * s + i * 11 * s
        d.rounded_rectangle([x + 1 * s, c - 30 * s, x + 11 * s, c - 12 * s], radius=int(5 * s), fill=ink, outline=bone, width=int(2.2 * s))
    d.rounded_rectangle([c - 24 * s, c - 6 * s, c + 8 * s, c + 4 * s], radius=int(5 * s), fill=ink, outline=bone, width=int(2.2 * s))
    # the tally over it
    for i in range(4):
        x = c - 15 * s + i * 8 * s
        d.line([(x, c - 46 * s), (x, c - 36 * s)], fill=bone, width=int(2.6 * s))
    d.line([(c - 19 * s, c - 37 * s), (c + 13 * s, c - 45 * s)], fill=bone, width=int(2.6 * s))
    return save(down(im, n), 'emblem_middle')


def emblem_thumb():
    """The Thumb: a thumb raised from a fist, a cartridge standing beside it, over a band of tiger stripes."""
    im, d, s, c, n = disc()
    ink, bone = (28, 10, 12, 255), BONE + (255,)
    cx = c - 6 * s
    # the thumb, up
    tx = cx - 11 * s
    d.rounded_rectangle([tx - 7 * s, c - 38 * s, tx + 7 * s, c - 4 * s], radius=int(7 * s), fill=ink, outline=bone, width=int(2.4 * s))
    d.line([(tx - 4 * s, c - 29 * s), (tx + 4 * s, c - 29 * s)], fill=bone, width=int(1.8 * s))
    # the fist under it, fingers curled (the four knuckle lines)
    d.rounded_rectangle([cx - 18 * s, c - 10 * s, cx + 14 * s, c + 22 * s], radius=int(7 * s), fill=ink, outline=bone, width=int(2.4 * s))
    for i in range(1, 4):
        y = c - 10 * s + i * 8 * s
        d.line([(cx - 2 * s, y), (cx + 14 * s, y)], fill=bone, width=int(1.8 * s))
    # a round standing beside it
    bx = c + 24 * s
    d.rectangle([bx - 5 * s, c - 12 * s, bx + 5 * s, c + 20 * s], fill=GOLD + (255,), outline=ink, width=int(1.2 * s))
    d.polygon([(bx - 5 * s, c - 12 * s), (bx, c - 26 * s), (bx + 5 * s, c - 12 * s)], fill=GOLD_HI + (255,))
    d.rectangle([bx - 6.5 * s, c + 18 * s, bx + 6.5 * s, c + 22 * s], fill=GOLD_DK + (255,))
    # tiger stripes along the bottom
    for i in range(5):
        x = c - 30 * s + i * 14 * s
        d.polygon([(x, c + 30 * s), (x + 8 * s, c + 30 * s), (x + 3 * s, c + 42 * s - abs(i - 2) * 3 * s)], fill=bone)
    return save(down(im, n), 'emblem_thumb')


def lock():
    n = 32
    im = canvas(n)
    d = ImageDraw.Draw(im)
    s = SS
    d.arc([9 * s, 3 * s, 23 * s, 19 * s], 180, 360, fill=GOLD_DK + (255,), width=int(3.4 * s))
    d.arc([9 * s, 3 * s, 23 * s, 19 * s], 180, 360, fill=GOLD + (255,), width=int(2 * s))
    d.line([(9.8 * s, 11 * s), (9.8 * s, 15 * s)], fill=GOLD + (255,), width=int(2 * s))
    d.line([(22.2 * s, 11 * s), (22.2 * s, 15 * s)], fill=GOLD + (255,), width=int(2 * s))
    d.rounded_rectangle([5 * s, 14 * s, 27 * s, 30 * s], radius=3 * s, fill=GOLD_DK + (255,))
    d.rounded_rectangle([6 * s, 15 * s, 26 * s, 29 * s], radius=2.4 * s, fill=GOLD + (255,))
    d.rectangle([6 * s, 15 * s, 26 * s, 17.4 * s], fill=GOLD_HI + (255,))
    d.ellipse([14 * s, 19 * s, 18 * s, 23 * s], fill=(40, 24, 10, 255))
    d.polygon([(15 * s, 22 * s), (17 * s, 22 * s), (17.6 * s, 27 * s), (14.4 * s, 27 * s)], fill=(40, 24, 10, 255))
    return save(down(im, n), 'lock')


def frame(d, w, h, s, inset=0):
    """The card's double gold frame with notched corners."""
    o = (4 + inset) * s
    notch = 9 * s
    pts = [(o + notch, o), (w * s - o - notch, o), (w * s - o, o + notch), (w * s - o, h * s - o - notch),
           (w * s - o - notch, h * s - o), (o + notch, h * s - o), (o, h * s - o - notch), (o, o + notch)]
    d.line(pts + [pts[0]], fill=GOLD_DK + (255,), width=int(4 * s), joint='curve')
    d.line(pts + [pts[0]], fill=GOLD + (255,), width=int(2.2 * s), joint='curve')
    o2 = o + 5 * s
    d.rectangle([o2, o2, w * s - o2, h * s - o2], outline=GOLD + (150,), width=int(0.9 * s))


def card_front():
    w, h = 128, 192
    s = SS
    im = canvas(w, h)
    d = ImageDraw.Draw(im)
    # night-blue ground fading darker down
    for y in range(h * s):
        t = y / (h * s)
        col = tuple(int(NAVY[i] * (1 - t) + NAVY_DK[i] * t) for i in range(3))
        d.line([(0, y), (w * s, y)], fill=col + (255,))
    rnd = random.Random(11)
    # a pale moon and the hunt's thorny sky
    d.ellipse([70 * s, 18 * s, 106 * s, 54 * s], fill=(200, 210, 230, 60))
    d.ellipse([74 * s, 22 * s, 102 * s, 50 * s], fill=(220, 228, 240, 90))
    for i in range(40):
        x, y = rnd.random() * w * s, rnd.random() * h * 0.6 * s
        r = (0.4 + rnd.random() * 0.8) * s
        d.ellipse([x - r, y - r, x + r, y + r], fill=(230, 236, 255, int(120 + rnd.random() * 120)))
    # the coffin, slung on the back, dark
    cx, cy = 54 * s, 104 * s
    cw, ch = 44 * s, 92 * s
    coffin = [(cx - cw * 0.32, cy - ch / 2), (cx + cw * 0.32, cy - ch / 2), (cx + cw / 2, cy - ch * 0.22),
              (cx + cw * 0.3, cy + ch / 2), (cx - cw * 0.3, cy + ch / 2), (cx - cw / 2, cy - ch * 0.22)]
    d.polygon(coffin, fill=(52, 30, 26, 255))
    d.line(coffin + [coffin[0]], fill=(110, 70, 52, 255), width=int(2.4 * s), joint='curve')
    d.line([(cx, cy - ch * 0.32), (cx, cy + ch * 0.3)], fill=(150, 104, 70, 255), width=int(3 * s))
    d.line([(cx - cw * 0.24, cy - ch * 0.12), (cx + cw * 0.24, cy - ch * 0.12)], fill=(150, 104, 70, 255), width=int(3 * s))
    # the thorned greatsword across it, pink
    a, b = (28 * s, 166 * s), (108 * s, 38 * s)
    d.line([a, b], fill=(120, 60, 110, 255), width=int(9 * s))
    d.line([a, b], fill=PINK + (255,), width=int(6 * s))
    d.line([(a[0] + 2 * s, a[1] - 2 * s), (b[0] + 1 * s, b[1] + 1 * s)], fill=(250, 214, 240, 255), width=int(1.6 * s))
    for i in range(9):
        t = 0.15 + i * 0.09
        x, y = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
        side = 1 if i % 2 else -1
        d.polygon([(x - 2 * s, y), (x + 2 * s, y - 2 * s), (x + side * 7 * s, y + side * 5 * s)], fill=(250, 214, 240, 255))
    # hilt and guard
    d.line([(20 * s, 178 * s), (32 * s, 158 * s)], fill=(60, 36, 30, 255), width=int(5 * s))
    d.line([(22 * s, 152 * s), (42 * s, 168 * s)], fill=GOLD + (255,), width=int(4 * s))
    # the name plate
    d.rectangle([12 * s, 150 * s, 116 * s, 172 * s], fill=(10, 8, 12, 210))
    f = ImageFont.truetype(FONT, int(15 * s))
    t = 'WILD HUNT'
    tw = d.textlength(t, font=f)
    d.text(((w * s - tw) / 2, 150.5 * s), t, font=f, fill=GOLD_HI + (255,))
    frame(d, w, h, s)
    return save(down(im, w, h), 'card_front')


def card_front_middle():
    """The Middle Big Brother's Identity Card: purple leopard, a chain-wrapped fist, the shades."""
    w, h = 128, 192
    s = SS
    im = canvas(w, h)
    d = ImageDraw.Draw(im)
    top, bot = (92, 34, 120), (34, 10, 48)
    for y in range(h * s):
        t = y / (h * s)
        col = tuple(int(top[i] * (1 - t) + bot[i] * t) for i in range(3))
        d.line([(0, y), (w * s, y)], fill=col + (255,))
    rnd = random.Random(23)
    # leopard rosettes over the ground
    for i in range(46):
        x, y = rnd.random() * w * s, rnd.random() * h * s
        r = (3 + rnd.random() * 4) * s
        for k in range(5):
            a = k / 5 * math.tau + rnd.random() * 0.6
            px, py = x + math.cos(a) * r, y + math.sin(a) * r * 0.8
            q = (0.9 + rnd.random() * 0.8) * s
            d.ellipse([px - q, py - q, px + q, py + q], fill=(22, 6, 30, 170))
        d.ellipse([x - r * 0.45, y - r * 0.4, x + r * 0.45, y + r * 0.4], fill=(150, 70, 170, 90))
    # purple lightning behind the fist
    for i in range(7):
        x, y = 64 * s, 92 * s
        pts = [(x, y)]
        a = rnd.random() * math.tau
        for j in range(5):
            a += (rnd.random() - 0.5) * 1.2
            x += math.cos(a) * 11 * s
            y += math.sin(a) * 11 * s
            pts.append((x, y))
        d.line(pts, fill=(200, 120, 255, 150), width=int(2.2 * s), joint='curve')
        d.line(pts, fill=(245, 220, 255, 220), width=int(0.8 * s), joint='curve')
    # the fist, knuckles forward
    cx, cy = 64 * s, 96 * s
    skin, skin_dk = (120, 78, 56), (78, 48, 34)
    d.rounded_rectangle([cx - 26 * s, cy - 22 * s, cx + 26 * s, cy + 20 * s], radius=10 * s, fill=skin + (255,), outline=skin_dk + (255,), width=int(2 * s))
    for k in range(4):
        x0 = cx - 24 * s + k * 12.5 * s
        d.rounded_rectangle([x0, cy - 24 * s, x0 + 11 * s, cy - 6 * s], radius=4 * s, fill=(138, 92, 66, 255), outline=skin_dk + (255,), width=int(1.4 * s))
        d.line([(x0 + 2 * s, cy - 21 * s), (x0 + 9 * s, cy - 21 * s)], fill=(170, 120, 92, 255), width=int(1.2 * s))
    d.rounded_rectangle([cx - 30 * s, cy - 6 * s, cx - 14 * s, cy + 12 * s], radius=5 * s, fill=(130, 86, 62, 255), outline=skin_dk + (255,), width=int(1.4 * s))
    # gold chain wound round the wrist and up the back of the hand
    for row in range(3):
        y0 = cy + 20 * s + row * 9 * s
        for k in range(6):
            x0 = cx - 27 * s + k * 9 * s + (row % 2) * 4.5 * s
            d.ellipse([x0, y0, x0 + 10 * s, y0 + 7 * s], outline=GOLD_DK + (255,), width=int(3 * s))
            d.ellipse([x0, y0, x0 + 10 * s, y0 + 7 * s], outline=GOLD + (255,), width=int(1.8 * s))
            d.arc([x0 + 1 * s, y0 + 0.5 * s, x0 + 9 * s, y0 + 5 * s], 200, 320, fill=GOLD_HI + (255,), width=int(0.9 * s))
    for k in range(5):
        x0 = cx - 24 * s + k * 10 * s
        y0 = cy - 4 * s + (k % 2) * 3 * s
        d.ellipse([x0, y0, x0 + 9 * s, y0 + 6 * s], outline=GOLD_DK + (255,), width=int(2.6 * s))
        d.ellipse([x0, y0, x0 + 9 * s, y0 + 6 * s], outline=GOLD + (255,), width=int(1.5 * s))
    # the shades, up top
    gy = 34 * s
    for gx in (44 * s, 84 * s):
        d.ellipse([gx - 17 * s, gy - 9 * s, gx + 17 * s, gy + 9 * s], fill=(70, 20, 96, 255), outline=GOLD + (255,), width=int(2.2 * s))
        d.ellipse([gx - 12 * s, gy - 6 * s, gx - 2 * s, gy - 1 * s], fill=(210, 150, 240, 140))
    d.line([(61 * s, gy - 2 * s), (67 * s, gy - 2 * s)], fill=GOLD + (255,), width=int(2.4 * s))
    # the name plate
    d.rectangle([12 * s, 150 * s, 116 * s, 172 * s], fill=(10, 6, 14, 210))
    f = ImageFont.truetype(FONT, int(15 * s))
    t = 'THE MIDDLE'
    tw = d.textlength(t, font=f)
    d.text(((w * s - tw) / 2, 150.5 * s), t, font=f, fill=GOLD_HI + (255,))
    frame(d, w, h, s)
    return save(down(im, w, h), 'card_front_middle')


def card_front_thumb():
    """The Thumb East Capo IIII's Identity Card: rose-crimson with the coat's gold flower print, the Tiantui Star's Blade across
    it (gold bands, the revolver cylinder, the exhaust pipes), the aviators and the fedora going up in flames over them."""
    w, h = 128, 192
    s = SS
    im = canvas(w, h)
    d = ImageDraw.Draw(im)
    top, bot = (122, 18, 34), (38, 6, 12)
    for y in range(h * s):
        t = y / (h * s)
        col = tuple(int(top[i] * (1 - t) + bot[i] * t) for i in range(3))
        d.line([(0, y), (w * s, y)], fill=col + (255,))
    rnd = random.Random(41)
    # the coat's print: small gold five-petal flowers scattered over the ground
    for i in range(30):
        x, y = rnd.random() * w * s, rnd.random() * h * s
        r = (2.6 + rnd.random() * 2.2) * s
        for k in range(5):
            a = k / 5 * math.tau + rnd.random() * 0.3
            px, py = x + math.cos(a) * r * 0.75, y + math.sin(a) * r * 0.75
            d.ellipse([px - r * 0.5, py - r * 0.5, px + r * 0.5, py + r * 0.5], fill=(214, 160, 64, 70))
        d.ellipse([x - r * 0.3, y - r * 0.3, x + r * 0.3, y + r * 0.3], fill=(250, 210, 120, 110))
    # embers rising
    for i in range(40):
        x, y = rnd.random() * w * s, (60 + rnd.random() * 120) * s
        q = (0.5 + rnd.random() * 1.1) * s
        d.ellipse([x - q, y - q, x + q, y + q], fill=(255, 140 + rnd.randrange(80), 40, 120 + rnd.randrange(100)))
    # the blade, corner to corner: hilt low left, the point up right
    def along(u, v):
        ax, ay, bx, by = 22, 140, 112, 66
        L = math.hypot(bx - ax, by - ay)
        ux, uy = (bx - ax) / L, (by - ay) / L
        return ((ax + ux * u - uy * v) * s, (ay + uy * u + ux * v) * s)
    # the grip and its ring pommel
    d.line([along(-6, 0), along(18, 0)], fill=(70, 12, 22, 255), width=int(7 * s))
    for u in range(-4, 18, 4):
        d.line([along(u, -3.2), along(u + 2, 3.2)], fill=(150, 34, 50, 255), width=int(1.2 * s))
    cx, cy = along(-10, 0)
    d.ellipse([cx - 6 * s, cy - 6 * s, cx + 6 * s, cy + 6 * s], outline=GOLD + (255,), width=int(2.4 * s))
    # the guard and the revolver cylinder
    d.polygon([along(18, -9), along(24, -9), along(24, 9), along(18, 9)], fill=GOLD_DK + (255,))
    d.polygon([along(24, -7), along(36, -7), along(36, 7), along(24, 7)], fill=(70, 64, 70, 255), outline=(30, 26, 30, 255))
    for k in range(3):
        px, py = along(27 + k * 3.5, -3 + k * 3)
        d.ellipse([px - 1.6 * s, py - 1.6 * s, px + 1.6 * s, py + 1.6 * s], fill=(214, 160, 64, 255))
    # the broad blade, the edge (+v) gold, the spine dark with its rungs, the exhaust pipes along the back
    blade = [along(36, -6), along(118, -8.5), along(126, -2), along(118, 9.5), along(36, 7)]
    d.polygon(blade, fill=(150, 26, 44, 255), outline=(40, 6, 12, 255))
    d.polygon([along(36, 4.5), along(118, 7), along(124, 0), along(118, 9.5), along(36, 7)], fill=GOLD + (255,))
    d.line([along(40, 5), along(118, 7.6)], fill=GOLD_HI + (255,), width=int(0.9 * s))
    for u in range(42, 116, 12):
        d.polygon([along(u, -6), along(u + 5, -6.3), along(u + 5, 4), along(u, 4)], fill=(196, 52, 70, 130))
        d.line([along(u + 7, -6.4), along(u + 7, -2)], fill=GOLD + (255,), width=int(1.3 * s))
    for u in (48, 70, 92):
        p0, p1 = along(u, -11), along(u + 9, -11)
        d.line([p0, p1], fill=(84, 76, 82, 255), width=int(3.2 * s))
        d.ellipse([p1[0] - 1.8 * s, p1[1] - 1.8 * s, p1[0] + 1.8 * s, p1[1] + 1.8 * s], fill=(30, 24, 28, 255))
        d.line([along(u + 2, -9), along(u + 2, -6)], fill=(84, 76, 82, 255), width=int(1.4 * s))
    # the fedora up top, bursting into flame, the aviators under it
    hx, hy = 64 * s, 38 * s
    for i in range(16):
        a = math.pi + i / 15 * math.pi
        fx, fy = hx + math.cos(a) * 30 * s, hy - 8 * s + math.sin(a) * 18 * s
        hgt = (10 + rnd.random() * 14) * s
        d.polygon([(fx - 4 * s, fy + 4 * s), (fx + rnd.uniform(-3, 3) * s, fy - hgt), (fx + 4 * s, fy + 4 * s)], fill=(255, 120 + rnd.randrange(60), 30, 200))
        d.polygon([(fx - 2 * s, fy + 3 * s), (fx, fy - hgt * 0.6), (fx + 2 * s, fy + 3 * s)], fill=(255, 230, 140, 220))
    d.ellipse([hx - 34 * s, hy - 6 * s, hx + 34 * s, hy + 8 * s], fill=(110, 18, 30, 255), outline=(40, 6, 12, 255), width=int(1.4 * s))
    d.rounded_rectangle([hx - 20 * s, hy - 24 * s, hx + 20 * s, hy + 2 * s], radius=8 * s, fill=(138, 24, 40, 255), outline=(40, 6, 12, 255), width=int(1.4 * s))
    d.line([(hx - 6 * s, hy - 24 * s), (hx, hy - 17 * s), (hx + 6 * s, hy - 24 * s)], fill=(70, 10, 20, 255), width=int(2 * s))
    d.rectangle([hx - 20 * s, hy - 6 * s, hx + 20 * s, hy - 1 * s], fill=(236, 214, 170, 255))
    gy = hy + 18 * s
    for gx in (hx - 15 * s, hx + 15 * s):
        d.rounded_rectangle([gx - 12 * s, gy - 6 * s, gx + 12 * s, gy + 8 * s], radius=5 * s, fill=(24, 18, 22, 255), outline=GOLD + (255,), width=int(1.6 * s))
        d.polygon([(gx - 9 * s, gy - 3 * s), (gx - 2 * s, gy - 3 * s), (gx - 7 * s, gy + 4 * s)], fill=(255, 210, 140, 110))
    d.line([(hx - 3 * s, gy - 2 * s), (hx + 3 * s, gy - 2 * s)], fill=GOLD + (255,), width=int(1.8 * s))
    # the name plate
    d.rectangle([12 * s, 150 * s, 116 * s, 172 * s], fill=(14, 4, 8, 210))
    f = ImageFont.truetype(FONT, int(15 * s))
    t = 'THE THUMB'
    tw = d.textlength(t, font=f)
    d.text(((w * s - tw) / 2, 150.5 * s), t, font=f, fill=GOLD_HI + (255,))
    frame(d, w, h, s)
    return save(down(im, w, h), 'card_front_thumb')


def card_back():
    w, h = 128, 192
    s = SS
    im = canvas(w, h)
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, w * s, h * s], fill=(20, 14, 12, 255))
    # fine diagonal hatching
    for k in range(-h, w + h, 6):
        d.line([(k * s, 0), ((k + h) * s, h * s)], fill=(46, 32, 22, 255), width=int(1 * s))
    # the mirror: a ring of shards round a cracked round glass
    c = (w * s / 2, h * s / 2)
    rnd = random.Random(5)
    for i in range(16):
        a0 = i / 16 * 2 * math.pi
        a1 = (i + 1) / 16 * 2 * math.pi
        r0, r1 = 34 * s, (44 + rnd.random() * 6) * s
        d.polygon([(c[0] + math.cos(a0) * r0, c[1] + math.sin(a0) * r0),
                   (c[0] + math.cos((a0 + a1) / 2) * r1, c[1] + math.sin((a0 + a1) / 2) * r1),
                   (c[0] + math.cos(a1) * r0, c[1] + math.sin(a1) * r0)], fill=GOLD_DK + (255,), outline=GOLD + (255,))
    d.ellipse([c[0] - 33 * s, c[1] - 33 * s, c[0] + 33 * s, c[1] + 33 * s], fill=(40, 60, 76, 255), outline=GOLD + (255,), width=int(2 * s))
    d.ellipse([c[0] - 27 * s, c[1] - 27 * s, c[0] + 27 * s, c[1] + 27 * s], fill=(70, 100, 120, 255))
    d.pieslice([c[0] - 27 * s, c[1] - 27 * s, c[0] + 27 * s, c[1] + 27 * s], 200, 250, fill=(160, 196, 214, 255))
    for i in range(7):
        a = i / 7 * 2 * math.pi + 0.3
        x, y = c[0] + 6 * s, c[1] - 8 * s
        pts = [(x, y)]
        for k in range(5):
            a += (rnd.random() - 0.5) * 0.7
            x += math.cos(a) * 5 * s
            y += math.sin(a) * 5 * s
            if math.hypot(x - c[0], y - c[1]) > 26 * s:
                break
            pts.append((x, y))
        if len(pts) > 1:
            d.line(pts, fill=(230, 244, 255, 230), width=int(1 * s))
    f = ImageFont.truetype(FONT, int(10 * s))
    for t, y in (('FAUST', 24), ('MIRROR WORLD', 160)):
        tw = d.textlength(t, font=f)
        d.text(((w * s - tw) / 2, y * s), t, font=f, fill=GOLD + (255,))
    frame(d, w, h, s)
    return save(down(im, w, h), 'card_back')


# ---------------------------------------------------------------- the uptie: chains, a padlock, seven-sided fields (like Limbus's tier-up)
IRON = (120, 118, 124)
IRON_HI = (214, 214, 222)
IRON_DK = (40, 38, 44)


def chain():
    """Two links side by side (left: face on, a ring; right: edge on, a bar), drawn along a chain in turn."""
    w, h = 128, 32
    s = SS
    im = canvas(w, h)
    d = ImageDraw.Draw(im)
    # face-on link: a rounded ring
    box = [3 * s, 5 * s, 61 * s, 27 * s]
    d.rounded_rectangle(box, radius=11 * s, fill=IRON_DK + (255,))
    d.rounded_rectangle([5 * s, 7 * s, 59 * s, 25 * s], radius=9 * s, fill=IRON + (255,))
    d.rounded_rectangle([7 * s, 8 * s, 57 * s, 13 * s], radius=4 * s, fill=IRON_HI + (255,))
    d.rounded_rectangle([13 * s, 12.5 * s, 51 * s, 19.5 * s], radius=3.5 * s, fill=IRON_DK + (255,))
    d.rounded_rectangle([15 * s, 13.5 * s, 49 * s, 18.5 * s], radius=2.5 * s, fill=(0, 0, 0, 0))
    # edge-on link: a bar with rounded ends
    d.rounded_rectangle([66 * s, 12 * s, 126 * s, 20 * s], radius=4 * s, fill=IRON_DK + (255,))
    d.rounded_rectangle([67.5 * s, 13 * s, 124.5 * s, 19 * s], radius=3 * s, fill=IRON + (255,))
    d.rounded_rectangle([69 * s, 13.6 * s, 123 * s, 15.4 * s], radius=1 * s, fill=IRON_HI + (255,))
    # scuffs
    rnd = random.Random(9)
    for _ in range(40):
        x, y = rnd.uniform(6, 122) * s, rnd.uniform(8, 24) * s
        d.point((x, y), fill=(60, 56, 60, 200))
    return save(down(im, w, h), 'chain')


def hept(c, r, rot=-math.pi / 2):
    return [(c + math.cos(rot + i / 7 * 2 * math.pi) * r, c + math.sin(rot + i / 7 * 2 * math.pi) * r) for i in range(7)]


def rope(d, pts, w, col, s):
    """A twisted rope along a closed polygon: little slanted strokes."""
    for i in range(len(pts)):
        a, b = pts[i], pts[(i + 1) % len(pts)]
        ln = math.hypot(b[0] - a[0], b[1] - a[1])
        n = int(ln / (w * 0.9))
        ux, uy = (b[0] - a[0]) / ln, (b[1] - a[1]) / ln
        nx, ny = -uy, ux
        for k in range(n):
            t = (k + 0.5) / n
            x, y = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
            p0 = (x - ux * w * 0.5 - nx * w * 0.5, y - uy * w * 0.5 - ny * w * 0.5)
            p1 = (x + ux * w * 0.5 + nx * w * 0.5, y + uy * w * 0.5 + ny * w * 0.5)
            d.line([p0, p1], fill=col, width=int(w * 0.45))


def field_rope():
    """The outer field: a glowing rope heptagon between two fine lines (white: tinted when drawn)."""
    n = 512
    s = SS
    im = canvas(n)
    d = ImageDraw.Draw(im)
    c = n * s / 2
    d.line(hept(c, 246 * s) + [hept(c, 246 * s)[0]], fill=(255, 255, 255, 150), width=int(3 * s), joint='curve')
    d.line(hept(c, 232 * s) + [hept(c, 232 * s)[0]], fill=(255, 255, 255, 110), width=int(2 * s), joint='curve')
    rope(d, hept(c, 214 * s), 10 * s, (255, 255, 255, 255), s)
    d.line(hept(c, 198 * s) + [hept(c, 198 * s)[0]], fill=(255, 255, 255, 120), width=int(2 * s), joint='curve')
    im = down(im, n)
    g = im.filter(ImageFilter.GaussianBlur(6))
    out = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out.alpha_composite(g)
    out.alpha_composite(im)
    return save(out, 'field_rope')


def field_rune():
    """The middle field: a rough, chipped heptagon with rune ticks round it."""
    n = 512
    s = SS
    im = canvas(n)
    d = ImageDraw.Draw(im)
    c = n * s / 2
    rnd = random.Random(21)
    pts = hept(c, 200 * s, -math.pi / 2 + math.pi / 7)
    for i in range(7):
        a, b = pts[i], pts[(i + 1) % 7]
        for k in range(40):
            t0, t1 = k / 40, (k + 1) / 40
            if rnd.random() < 0.12:
                continue
            j = rnd.uniform(-2, 2) * s
            d.line([(a[0] + (b[0] - a[0]) * t0 + j, a[1] + (b[1] - a[1]) * t0 + j), (a[0] + (b[0] - a[0]) * t1, a[1] + (b[1] - a[1]) * t1)],
                   fill=(255, 255, 255, 230), width=int(rnd.uniform(3, 6) * s))
    for i in range(70):
        a = i / 70 * 2 * math.pi
        r0 = 176 * s
        r1 = r0 - (14 if i % 5 == 0 else 7) * s
        d.line([(c + math.cos(a) * r0, c + math.sin(a) * r0), (c + math.cos(a) * r1, c + math.sin(a) * r1)], fill=(255, 255, 255, 200), width=int(2 * s))
    d.line(hept(c, 160 * s, -math.pi / 2 + math.pi / 7) + [hept(c, 160 * s, -math.pi / 2 + math.pi / 7)[0]], fill=(255, 255, 255, 140), width=int(2 * s), joint='curve')
    im = down(im, n)
    out = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out.alpha_composite(im.filter(ImageFilter.GaussianBlur(4)))
    out.alpha_composite(im)
    return save(out, 'field_rune')


def field_core():
    """The core: a small heptagon with spokes and the twisted Thread (two strands round each other) in it."""
    n = 256
    s = SS
    im = canvas(n)
    d = ImageDraw.Draw(im)
    c = n * s / 2
    for r, w, a in ((118, 4, 255), (106, 2, 160)):
        p = hept(c, r * s)
        d.line(p + [p[0]], fill=(255, 255, 255, a), width=int(w * s), joint='curve')
    for q in hept(c, 106 * s):
        d.line([(c, c), q], fill=(255, 255, 255, 70), width=int(1.4 * s))
    # the Thread: two strands twisting along a diagonal, rungs between
    ang = -math.pi / 4
    ux, uy = math.cos(ang), math.sin(ang)
    nx, ny = -uy, ux
    L, A = 74 * s, 17 * s
    for strand in (0, 1):
        pts = []
        for i in range(121):
            t = i / 120 * 2 - 1
            off = math.sin(t * math.pi * 1.5 + strand * math.pi) * A * (1 - abs(t) ** 3 * 0.6)
            pts.append((c + ux * L * t + nx * off, c + uy * L * t + ny * off))
        d.line(pts, fill=(255, 255, 255, 255), width=int(9 * s), joint='curve')
        d.line(pts, fill=(255, 255, 255, 255), width=int(5 * s), joint='curve')
    for i in range(1, 12):
        t = i / 12 * 2 - 1
        o0 = math.sin(t * math.pi * 1.5) * A
        o1 = -o0
        if abs(o0) > A * 0.3:
            d.line([(c + ux * L * t + nx * o0, c + uy * L * t + ny * o0), (c + ux * L * t + nx * o1, c + uy * L * t + ny * o1)], fill=(255, 255, 255, 170), width=int(2 * s))
    im = down(im, n)
    out = Image.new('RGBA', im.size, (0, 0, 0, 0))
    out.alpha_composite(im.filter(ImageFilter.GaussianBlur(5)))
    out.alpha_composite(im)
    return save(out, 'field_core')


def lock_body():
    """The padlock's heavy body: dark iron, gold trim, a keyhole."""
    n = 128
    s = SS
    im = canvas(n)
    d = ImageDraw.Draw(im)
    body = [(14 * s, 40 * s), (114 * s, 40 * s), (120 * s, 52 * s), (120 * s, 112 * s), (108 * s, 124 * s), (20 * s, 124 * s), (8 * s, 112 * s), (8 * s, 52 * s)]
    d.polygon(body, fill=IRON_DK + (255,))
    inner = [(18 * s, 46 * s), (110 * s, 46 * s), (114 * s, 55 * s), (114 * s, 109 * s), (105 * s, 118 * s), (23 * s, 118 * s), (14 * s, 109 * s), (14 * s, 55 * s)]
    d.polygon(inner, fill=(78, 74, 82, 255))
    d.polygon([(18 * s, 46 * s), (110 * s, 46 * s), (114 * s, 55 * s), (14 * s, 55 * s)], fill=(150, 146, 156, 255))
    d.line(inner + [inner[0]], fill=GOLD + (255,), width=int(2.5 * s), joint='curve')
    d.line(body + [body[0]], fill=GOLD_DK + (255,), width=int(2 * s), joint='curve')
    # keyhole in a gold plate
    d.ellipse([46 * s, 62 * s, 82 * s, 98 * s], fill=GOLD_DK + (255,))
    d.ellipse([49 * s, 65 * s, 79 * s, 95 * s], fill=GOLD + (255,))
    d.ellipse([57 * s, 70 * s, 71 * s, 84 * s], fill=(16, 10, 8, 255))
    d.polygon([(60 * s, 80 * s), (68 * s, 80 * s), (70 * s, 93 * s), (58 * s, 93 * s)], fill=(16, 10, 8, 255))
    # rivets
    for x, y in ((20, 60), (108, 60), (20, 106), (108, 106)):
        d.ellipse([(x - 3) * s, (y - 3) * s, (x + 3) * s, (y + 3) * s], fill=GOLD_HI + (255,))
    rnd = random.Random(3)
    for _ in range(120):
        x, y = rnd.uniform(16, 112) * s, rnd.uniform(56, 116) * s
        d.point((x, y), fill=(40, 36, 44, 160))
    return save(down(im, n), 'lock_body')


def lock_shackle():
    """The padlock's shackle (its legs end at the bottom of the texture; it sits on the body's top)."""
    n = 128
    s = SS
    im = canvas(n)
    d = ImageDraw.Draw(im)
    d.arc([22 * s, 10 * s, 106 * s, 94 * s], 180, 360, fill=IRON_DK + (255,), width=int(16 * s))
    d.arc([25 * s, 13 * s, 103 * s, 91 * s], 180, 360, fill=IRON + (255,), width=int(10 * s))
    d.arc([27 * s, 15 * s, 101 * s, 89 * s], 200, 300, fill=IRON_HI + (255,), width=int(3 * s))
    for x in (22, 90):
        d.rectangle([x * s, 52 * s, (x + 16) * s, 128 * s], fill=IRON_DK + (255,))
        d.rectangle([(x + 3) * s, 52 * s, (x + 13) * s, 128 * s], fill=IRON + (255,))
        d.rectangle([(x + 4) * s, 52 * s, (x + 7) * s, 128 * s], fill=IRON_HI + (255,))
    return save(down(im, n), 'lock_shackle')


# ---------------------------------------------------------------- the Limbus ID screen's furniture (white, tinted when drawn)

W = (255, 255, 255, 255)


def glyph(name, draw, n=64):
    """A white glyph drawn by draw(d, S) on an n-px canvas (S = n * SS)."""
    im = canvas(n)
    d = ImageDraw.Draw(im)
    draw(d, n * SS)
    return save(down(im, n), name)


def arrowhead(d, tip, ang, size, col=W):
    a1, a2 = ang + math.pi * 0.8, ang - math.pi * 0.8
    d.polygon([tip, (tip[0] + math.cos(a1) * size, tip[1] + math.sin(a1) * size),
               (tip[0] + math.cos(a2) * size, tip[1] + math.sin(a2) * size)], fill=col)


def icon_back(d, S):
    d.rectangle([S * 0.36, S * 0.42, S * 0.84, S * 0.58], fill=W)
    d.polygon([(S * 0.12, S * 0.5), (S * 0.44, S * 0.2), (S * 0.44, S * 0.8)], fill=W)


def icon_info(d, S):
    d.ellipse([S * 0.41, S * 0.12, S * 0.59, S * 0.3], fill=W)
    d.polygon([(S * 0.32, S * 0.38), (S * 0.6, S * 0.38), (S * 0.6, S * 0.78), (S * 0.68, S * 0.78), (S * 0.68, S * 0.88),
               (S * 0.32, S * 0.88), (S * 0.32, S * 0.78), (S * 0.41, S * 0.78), (S * 0.41, S * 0.48), (S * 0.32, S * 0.48)], fill=W)


def icon_eyepatch(d, S):
    d.line([(S * 0.06, S * 0.3), (S * 0.94, S * 0.62)], fill=W, width=int(S * 0.07))
    d.ellipse([S * 0.24, S * 0.3, S * 0.66, S * 0.74], fill=W)
    d.ellipse([S * 0.33, S * 0.4, S * 0.57, S * 0.64], fill=(255, 255, 255, 120))


def icon_swap(d, S):
    w = int(S * 0.09)
    d.arc([S * 0.16, S * 0.16, S * 0.84, S * 0.84], 200, 330, fill=W, width=w)
    d.arc([S * 0.16, S * 0.16, S * 0.84, S * 0.84], 20, 150, fill=W, width=w)
    r = S * 0.34
    for a_deg, d_ang in ((330, 1), (150, 1)):
        a = math.radians(a_deg)
        tip = (S / 2 + math.cos(a) * r, S / 2 + math.sin(a) * r)
        arrowhead(d, tip, a + math.pi / 2 * d_ang, S * 0.2)


def icon_expand(d, S):
    w = int(S * 0.08)
    for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
        a = (S / 2 + sx * S * 0.12, S / 2 + sy * S * 0.12)
        b = (S / 2 + sx * S * 0.38, S / 2 + sy * S * 0.38)
        d.line([a, b], fill=W, width=w)
        arrowhead(d, (S / 2 + sx * S * 0.42, S / 2 + sy * S * 0.42), math.atan2(sy, sx), S * 0.2)


def icon_heart(d, S):
    d.ellipse([S * 0.1, S * 0.16, S * 0.52, S * 0.58], fill=W)
    d.ellipse([S * 0.48, S * 0.16, S * 0.9, S * 0.58], fill=W)
    d.polygon([(S * 0.12, S * 0.44), (S * 0.88, S * 0.44), (S * 0.5, S * 0.9)], fill=W)


def icon_shield(d, S):
    pts = [(S * 0.5, S * 0.08), (S * 0.86, S * 0.2), (S * 0.82, S * 0.56), (S * 0.5, S * 0.92), (S * 0.18, S * 0.56), (S * 0.14, S * 0.2)]
    d.polygon(pts, fill=W)
    # Limbus's quartered shield
    d.polygon([(S * 0.5, S * 0.16), (S * 0.78, S * 0.25), (S * 0.77, S * 0.5), (S * 0.5, S * 0.5)], fill=(255, 255, 255, 110))
    d.polygon([(S * 0.5, S * 0.5), (S * 0.23, S * 0.5), (S * 0.27, S * 0.6), (S * 0.5, S * 0.83)], fill=(255, 255, 255, 110))


def icon_sword(d, S):
    d.polygon([(S * 0.86, S * 0.1), (S * 0.9, S * 0.14), (S * 0.38, S * 0.66), (S * 0.32, S * 0.6)], fill=W)
    d.line([(S * 0.2, S * 0.56), (S * 0.44, S * 0.8)], fill=W, width=int(S * 0.08))
    d.line([(S * 0.3, S * 0.7), (S * 0.12, S * 0.88)], fill=W, width=int(S * 0.09))


def coffin_pts(cx, cy, w, h):
    return [(cx - w * 0.3, cy - h / 2), (cx + w * 0.3, cy - h / 2), (cx + w / 2, cy - h * 0.2), (cx + w * 0.32, cy + h / 2),
            (cx - w * 0.32, cy + h / 2), (cx - w / 2, cy - h * 0.2)]


def icon_coffin(d, S):
    d.polygon(coffin_pts(S / 2, S / 2, S * 0.56, S * 0.86), fill=W)
    d.rectangle([S * 0.47, S * 0.2, S * 0.53, S * 0.6], fill=(255, 255, 255, 90))
    d.rectangle([S * 0.36, S * 0.3, S * 0.64, S * 0.36], fill=(255, 255, 255, 90))


def icon_chevron(d, S):
    w = int(S * 0.13)
    for y in (0.42, 0.7):
        d.line([(S * 0.14, S * y + S * 0.12), (S * 0.5, S * y - S * 0.22), (S * 0.86, S * y + S * 0.12)], fill=W, width=w, joint='curve')


def icon_plus(d, S):
    d.rectangle([S * 0.08, S * 0.46, S * 0.66, S * 0.62], fill=W)
    d.rectangle([S * 0.29, S * 0.25, S * 0.45, S * 0.83], fill=W)
    d.rectangle([S * 0.66, S * 0.17, S * 0.94, S * 0.25], fill=W)
    d.rectangle([S * 0.76, S * 0.07, S * 0.84, S * 0.35], fill=W)


def coin():
    """Limbus's coin pip: a gold disc, a dark ring, a small notch star."""
    n = 32
    im = canvas(n)
    d = ImageDraw.Draw(im)
    S = n * SS
    d.ellipse([S * 0.04, S * 0.04, S * 0.96, S * 0.96], fill=(70, 46, 16, 255))
    d.ellipse([S * 0.1, S * 0.1, S * 0.9, S * 0.9], fill=GOLD_DK + (255,))
    d.ellipse([S * 0.16, S * 0.14, S * 0.84, S * 0.82], fill=GOLD + (255,))
    d.ellipse([S * 0.3, S * 0.28, S * 0.7, S * 0.68], outline=GOLD_DK + (255,), width=int(S * 0.06))
    d.ellipse([S * 0.22, S * 0.18, S * 0.46, S * 0.36], fill=GOLD_HI + (200,))
    return save(down(im, n), 'coin')


def badge_frame():
    """A skill's seven-sided badge frame, white (tinted to the skill's sin): a thick rim with notches and a fine inner line."""
    n = 128
    im = canvas(n)
    d = ImageDraw.Draw(im)
    S = n * SS
    c = S / 2
    d.polygon(hept(c, S * 0.48), fill=(255, 255, 255, 255))
    d.polygon(hept(c, S * 0.4), fill=(0, 0, 0, 0))
    d.polygon(hept(c, S * 0.43), outline=(40, 40, 40, 255), width=int(S * 0.012))
    for (x, y) in hept(c, S * 0.48):
        d.ellipse([x - S * 0.035, y - S * 0.035, x + S * 0.035, y + S * 0.035], fill=(255, 255, 255, 255))
    d.polygon(hept(c, S * 0.37), outline=(255, 255, 255, 200), width=int(S * 0.01))
    # a darker lower half to the rim, like light from above
    shade = canvas(n)
    sd = ImageDraw.Draw(shade)
    sd.polygon(hept(c, S * 0.48), fill=(0, 0, 0, 90))
    sd.polygon(hept(c, S * 0.4), fill=(0, 0, 0, 0))
    sd.rectangle([0, 0, S, c], fill=(0, 0, 0, 0))
    im.alpha_composite(shade)
    return save(down(im, n), 'badge_frame')


def badge_fill():
    """The badge's inside: dark, warm-lit from the middle (drawn untinted under the glyph)."""
    n = 128
    im = canvas(n)
    S = n * SS
    c = S / 2
    mask = canvas(n)
    ImageDraw.Draw(mask).polygon(hept(c, S * 0.41), fill=W)
    grad = Image.new('RGBA', im.size)
    gp = ImageDraw.Draw(grad)
    for i in range(40, 0, -1):
        k = i / 40
        col = (int(18 + 46 * (1 - k)), int(14 + 30 * (1 - k)), int(14 + 20 * (1 - k)), 255)
        gp.ellipse([c - S * 0.45 * k, c - S * 0.45 * k, c + S * 0.45 * k, c + S * 0.45 * k], fill=col)
    im.paste(grad, (0, 0), mask)
    return save(down(im, n), 'badge_fill')


def horse_head(d, S, ox=0.0, oy=0.0, k=1.0, col=W):
    P = [(0.47, 0.04), (0.55, 0.17), (0.7, 0.3), (0.85, 0.49), (0.93, 0.61), (0.89, 0.7), (0.74, 0.71), (0.62, 0.59),
         (0.56, 0.62), (0.57, 0.93), (0.17, 0.93), (0.23, 0.6), (0.33, 0.3), (0.39, 0.15), (0.38, 0.04), (0.44, 0.12)]
    d.polygon([(S * (ox + x * k), S * (oy + y * k)) for x, y in P], fill=col)


def skill_glyphs():
    def beheading(d, S):
        d.polygon([(S * 0.8, S * 0.1), (S * 0.9, S * 0.16), (S * 0.36, S * 0.7), (S * 0.28, S * 0.62)], fill=W)
        d.line([(S * 0.18, S * 0.56), (S * 0.42, S * 0.8)], fill=W, width=int(S * 0.07))
        d.line([(S * 0.28, S * 0.7), (S * 0.12, S * 0.86)], fill=W, width=int(S * 0.08))
        d.arc([S * 0.1, S * 0.08, S * 0.98, S * 0.96], 200, 300, fill=(255, 255, 255, 170), width=int(S * 0.04))

    def procession(d, S):
        d.polygon(coffin_pts(S * 0.58, S * 0.5, S * 0.42, S * 0.74), fill=W)
        for i, y in enumerate((0.3, 0.5, 0.7)):
            d.line([(S * 0.08, S * y), (S * (0.3 - i * 0.04), S * y)], fill=(255, 255, 255, 170), width=int(S * 0.04))

    def requiem(d, S):
        d.polygon(coffin_pts(S * 0.6, S * 0.58, S * 0.42, S * 0.7), fill=W)
        for i in range(5):
            x, y = S * (0.12 + i * 0.075), S * (0.12 + i * 0.075)
            d.ellipse([x - S * 0.045, y - S * 0.03, x + S * 0.045, y + S * 0.03], outline=W, width=int(S * 0.025))

    def lament(d, S):
        horse_head(d, S, 0.0, 0.06, 0.86)
        d.ellipse([S * 0.5, S * 0.3, S * 0.58, S * 0.36], fill=(0, 0, 0, 0))
        d.polygon([(S * 0.86, S * 0.04), (S * 0.66, S * 0.42), (S * 0.78, S * 0.42), (S * 0.62, S * 0.9), (S * 0.96, S * 0.36),
                   (S * 0.82, S * 0.36), (S * 0.96, S * 0.04)], fill=W)

    def dullahan(d, S):
        horse_head(d, S, 0.04, 0.04, 0.94)
        # a ghostly mane streaming back
        for i in range(5):
            y = S * (0.2 + i * 0.13)
            d.polygon([(S * 0.36 - i * S * 0.02, y), (S * 0.04, y - S * 0.06), (S * 0.3 - i * S * 0.02, y + S * 0.08)], fill=(255, 255, 255, 150))

    for name, fn in (('beheading', beheading), ('procession', procession), ('requiem', requiem), ('lament', lament), ('dullahan', dullahan)):
        yield glyph('skill_' + name, fn, 96)


def fist(d, S, cx, cy, k, col=W):
    """A clenched fist from the side, knuckles forward (right)."""
    d.rounded_rectangle([S * (cx - 0.2 * k), S * (cy - 0.15 * k), S * (cx + 0.2 * k), S * (cy + 0.17 * k)], radius=int(S * 0.06 * k), fill=col)
    for i in range(4):
        y = cy - 0.13 * k + i * 0.075 * k
        d.ellipse([S * (cx + 0.12 * k), S * y, S * (cx + 0.25 * k), S * (y + 0.085 * k)], fill=col)
    d.rectangle([S * (cx - 0.34 * k), S * (cy - 0.08 * k), S * (cx - 0.18 * k), S * (cy + 0.13 * k)], fill=col)


def middle_glyphs():
    """The Middle Big Brother's skills (MirrorScreen's second world): Kicking, Watch Your Back!, MY HAIR COUPONS!!!,
    COMPLETE AND TOTAL EXTERMINATION!!!, Payback."""
    def kicking(d, S):
        # a leg swung out in a roundhouse, the fire ring behind it
        d.arc([S * 0.06, S * 0.3, S * 0.94, S * 0.78], 180, 360, fill=(255, 255, 255, 170), width=int(S * 0.05))
        d.line([(S * 0.3, S * 0.92), (S * 0.46, S * 0.56)], fill=W, width=int(S * 0.12))
        d.line([(S * 0.46, S * 0.56), (S * 0.86, S * 0.4)], fill=W, width=int(S * 0.11))
        d.polygon([(S * 0.82, S * 0.32), (S * 0.97, S * 0.36), (S * 0.92, S * 0.48), (S * 0.84, S * 0.47)], fill=W)

    def watch_back(d, S):
        # a curved arrow leaping over, landing behind
        d.arc([S * 0.12, S * 0.14, S * 0.88, S * 0.9], 190, 350, fill=W, width=int(S * 0.08))
        arrowhead(d, (S * 0.86, S * 0.6), math.pi * 0.45, S * 0.18)
        fist(d, S, 0.36, 0.72, 0.62)

    def coupons(d, S):
        # a fist driven down, the ground cracking under it
        # (knuckles down: the fist upright, wrist above)
        d.rounded_rectangle([S * 0.36, S * 0.2, S * 0.64, S * 0.52], radius=int(S * 0.05), fill=W)
        for i in range(4):
            x = 0.37 + i * 0.065
            d.ellipse([S * x, S * 0.46, S * (x + 0.075), S * 0.6], fill=W)
        d.rectangle([S * 0.42, S * 0.02, S * 0.6, S * 0.22], fill=W)
        d.line([(S * 0.06, S * 0.8), (S * 0.94, S * 0.8)], fill=W, width=int(S * 0.05))
        for x0, x1, y1 in ((0.5, 0.36, 0.96), (0.5, 0.64, 0.97), (0.5, 0.2, 0.9), (0.5, 0.8, 0.9)):
            d.line([(S * x0, S * 0.8), (S * x1, S * y1)], fill=W, width=int(S * 0.035))
        for x in (0.18, 0.82):
            d.polygon([(S * x, S * 0.74), (S * (x - 0.07), S * 0.6), (S * (x + 0.06), S * 0.66)], fill=(255, 255, 255, 190))

    def extermination(d, S):
        # a comet coming down out of a spiral
        for i in range(3):
            r = 0.16 + i * 0.12
            d.arc([S * (0.5 - r), S * (0.62 - r * 0.45), S * (0.5 + r), S * (0.62 + r * 0.45)], 20 + i * 40, 300 + i * 40,
                  fill=(255, 255, 255, 200 - i * 40), width=int(S * 0.035))
        d.polygon([(S * 0.5, S * 0.7), (S * 0.86, S * 0.04), (S * 0.98, S * 0.12)], fill=(255, 255, 255, 170))
        d.ellipse([S * 0.4, S * 0.56, S * 0.62, S * 0.78], fill=W)

    def payback(d, S):
        # two forearms crossed in a guard
        d.line([(S * 0.18, S * 0.86), (S * 0.74, S * 0.24)], fill=W, width=int(S * 0.13))
        d.line([(S * 0.82, S * 0.86), (S * 0.26, S * 0.24)], fill=W, width=int(S * 0.13))
        d.ellipse([S * 0.66, S * 0.1, S * 0.88, S * 0.32], fill=W)
        d.ellipse([S * 0.12, S * 0.1, S * 0.34, S * 0.32], fill=W)

    def tattoo(d, S):
        # the Middle's tattoo mark: a stripe pair and a dot (the HUD's and the Status box's mark)
        d.polygon([(S * 0.2, S * 0.1), (S * 0.42, S * 0.1), (S * 0.3, S * 0.9), (S * 0.08, S * 0.9)], fill=W)
        d.polygon([(S * 0.58, S * 0.1), (S * 0.8, S * 0.1), (S * 0.68, S * 0.9), (S * 0.46, S * 0.9)], fill=W)
        d.ellipse([S * 0.78, S * 0.66, S * 0.96, S * 0.84], fill=W)

    out = [glyph('skill_' + n, fn, 96) for n, fn in (('kicking', kicking), ('watch_back', watch_back), ('coupons', coupons),
                                                    ('extermination', extermination), ('payback', payback))]
    out.append(glyph('icon_tattoo', tattoo))
    return out


def thumb_glyphs():
    """The Thumb East Capo IIII's skills (MirrorScreen's third world): Double Slash - Blast, Triple Slash - Blast, Tanglecleaver,
    Savage Tigerslayer's Perfected Flurry of Blades, "I'm Burning Up."; and a Tigermark Round for the Status box."""
    def cut(d, S, x0, y0, x1, y1, w):
        # a slash: a tapered sliver from (x0, y0) to (x1, y1), widest in the middle
        mx, my = (x0 + x1) / 2, (y0 + y1) / 2
        nx, ny = -(y1 - y0), x1 - x0
        L = math.hypot(nx, ny) or 1
        nx, ny = nx / L * w, ny / L * w
        d.polygon([(S * x0, S * y0), (S * (mx + nx), S * (my + ny)), (S * x1, S * y1), (S * (mx - nx * 0.4), S * (my - ny * 0.4))], fill=W)

    def burst(d, S, cx, cy, r, n=8):
        pts = []
        for i in range(n * 2):
            a = i / (n * 2) * math.tau
            rr = r if i % 2 == 0 else r * 0.45
            pts.append((S * (cx + math.cos(a) * rr), S * (cy + math.sin(a) * rr)))
        d.polygon(pts, fill=W)

    def double_slash(d, S):
        cut(d, S, 0.1, 0.2, 0.78, 0.86, 0.09)
        cut(d, S, 0.1, 0.62, 0.9, 0.38, 0.08)
        burst(d, S, 0.76, 0.3, 0.17)

    def triple_slash(d, S):
        cut(d, S, 0.06, 0.3, 0.7, 0.92, 0.075)
        cut(d, S, 0.06, 0.58, 0.94, 0.5, 0.07)
        cut(d, S, 0.32, 0.06, 0.92, 0.82, 0.075)
        burst(d, S, 0.8, 0.22, 0.15)

    def tanglecleaver(d, S):
        # the ring of Mang, and one cleave straight down through it
        d.ellipse([S * 0.08, S * 0.5, S * 0.92, S * 0.92], outline=(255, 255, 255, 200), width=int(S * 0.05))
        d.ellipse([S * 0.2, S * 0.6, S * 0.8, S * 0.84], outline=(255, 255, 255, 120), width=int(S * 0.03))
        d.polygon([(S * 0.44, S * 0.02), (S * 0.6, S * 0.06), (S * 0.56, S * 0.8), (S * 0.5, S * 0.96), (S * 0.46, S * 0.8)], fill=W)
        d.line([(S * 0.36, S * 0.16), (S * 0.68, S * 0.16)], fill=W, width=int(S * 0.06))

    def flurry(d, S):
        # cut after cut round a burning centre
        for i in range(6):
            a = i / 6 * math.tau + 0.3
            r0, r1 = 0.18, 0.46
            x0, y0 = 0.5 + math.cos(a) * r0, 0.52 + math.sin(a) * r0
            x1, y1 = 0.5 + math.cos(a + 0.9) * r1, 0.52 + math.sin(a + 0.9) * r1
            cut(d, S, x0, y0, x1, y1, 0.045)
        d.polygon([(S * 0.5, S * 0.3), (S * 0.62, S * 0.58), (S * 0.5, S * 0.7), (S * 0.38, S * 0.58)], fill=W)

    def burning_up(d, S):
        # the blade held up and out in a guard, flames climbing behind it
        for x, hgt in ((0.22, 0.5), (0.38, 0.66), (0.56, 0.58), (0.74, 0.46)):
            d.polygon([(S * (x - 0.09), S * 0.94), (S * x, S * (0.94 - hgt)), (S * (x + 0.09), S * 0.94)], fill=(255, 255, 255, 140))
        d.polygon([(S * 0.18, S * 0.82), (S * 0.86, S * 0.1), (S * 0.94, S * 0.18), (S * 0.26, S * 0.9)], fill=W)
        d.line([(S * 0.1, S * 0.74), (S * 0.34, S * 0.98)], fill=W, width=int(S * 0.07))

    def round_(d, S):
        # a Tigermark Round standing up: the case, the bullet
        d.rectangle([S * 0.34, S * 0.36, S * 0.66, S * 0.94], fill=W)
        d.polygon([(S * 0.34, S * 0.36), (S * 0.5, S * 0.04), (S * 0.66, S * 0.36)], fill=W)
        d.rectangle([S * 0.3, S * 0.86, S * 0.7, S * 0.96], fill=W)

    out = [glyph('skill_' + n, fn, 96) for n, fn in (('double_slash', double_slash), ('triple_slash', triple_slash), ('tanglecleaver', tanglecleaver),
                                                    ('flurry', flurry), ('burning_up', burning_up))]
    out.append(glyph('icon_round', round_))
    return out


def emblem_ring():
    """The Ring: the coiled silver band (three loops) with three claw rakes torn down across it, a paint drop beneath."""
    im, d, s, c, n = disc()
    ink, bone = (28, 10, 12, 255), BONE + (255,)
    silver, silver_dk = (226, 230, 238, 255), (150, 156, 170, 255)
    for k in range(3):                                    # the three coils, stacked
        cy = c + 14 * s - k * 11 * s
        d.ellipse([c - 30 * s, cy - 9 * s, c + 30 * s, cy + 9 * s], outline=ink, width=int(7 * s))
        d.ellipse([c - 30 * s, cy - 9 * s, c + 30 * s, cy + 9 * s], outline=silver if k != 1 else silver_dk, width=int(4 * s))
    for k in range(3):                                    # the claw rakes
        x0 = c - 16 * s + k * 14 * s
        d.polygon([(x0 - 2 * s, c - 40 * s), (x0 + 3 * s, c - 40 * s), (x0 + 11 * s, c + 26 * s), (x0 + 7 * s, c + 30 * s)], fill=ink)
        d.polygon([(x0 - 0.5 * s, c - 38 * s), (x0 + 1.8 * s, c - 38 * s), (x0 + 9 * s, c + 25 * s), (x0 + 7.5 * s, c + 27 * s)], fill=bone)
    d.ellipse([c - 5 * s, c + 30 * s, c + 5 * s, c + 40 * s], fill=bone)        # the drop
    d.polygon([(c - 4.5 * s, c + 33 * s), (c, c + 24 * s), (c + 4.5 * s, c + 33 * s)], fill=bone)
    return save(down(im, n), 'emblem_ring')


def card_front_ring():
    """The Ring Fauvist Docent's Identity Card: a white canvas ground thrown with red, blue and yellow paint, the blue-furred bear
    arm raking across it (gold bands, five gold claws), the white wolf mask over it with its horns and its gold strap."""
    w, h = 128, 192
    s = SS
    im = canvas(w, h)
    d = ImageDraw.Draw(im)
    top, bot = (236, 234, 228), (176, 182, 196)
    for y in range(h * s):
        t = y / (h * s)
        col = tuple(int(top[i] * (1 - t) + bot[i] * t) for i in range(3))
        d.line([(0, y), (w * s, y)], fill=col + (255,))
    rnd = random.Random(73)
    # thrown paint: big splashes, then drips and spatter
    for col, n in (((176, 20, 30), 7), ((38, 64, 170), 6), ((236, 186, 60), 3)):
        for i in range(n):
            x, y, r = rnd.random() * w * s, rnd.random() * h * s, (6 + rnd.random() * 14) * s
            d.ellipse([x - r, y - r * 0.7, x + r, y + r * 0.7], fill=col + (200,))
            for k in range(6):
                a = rnd.random() * math.tau
                q = (1 + rnd.random() * 2.5) * s
                px, py = x + math.cos(a) * r * (1.1 + rnd.random() * 0.7), y + math.sin(a) * r * (0.8 + rnd.random() * 0.6)
                d.ellipse([px - q, py - q, px + q, py + q], fill=col + (220,))
            d.line([(x, y), (x + rnd.uniform(-2, 2) * s, y + (10 + rnd.random() * 22) * s)], fill=col + (200,), width=int(2.2 * s))
    # the bear arm, low left to the claws up right
    def along(u, v):
        ax, ay, bx, by = 8, 176, 104, 92
        L = math.hypot(bx - ax, by - ay)
        ux, uy = (bx - ax) / L, (by - ay) / L
        return ((ax + ux * u - uy * v) * s, (ay + uy * u + ux * v) * s)
    fur, fur_dk, fur_hi = (38, 54, 94, 255), (20, 30, 60, 255), (62, 86, 136, 255)
    d.polygon([along(0, -16), along(78, -21), along(96, -15), along(96, 16), along(78, 21), along(0, 15)], fill=fur, outline=fur_dk)
    for i in range(26):                                       # the fur's tufts
        u, v = rnd.uniform(4, 92), rnd.uniform(-15, 15)
        d.line([along(u, v), along(u + 5, v + rnd.uniform(-2, 2))], fill=fur_hi if i % 3 else fur_dk, width=int(1.4 * s))
    for u in (30, 60):                                        # the black bands with their gold brushwork
        d.polygon([along(u, -19), along(u + 8, -20), along(u + 8, 20), along(u, 19)], fill=(20, 20, 26, 255))
        for v in range(-16, 17, 6):
            d.line([along(u + 1, v), along(u + 7, v + 3)], fill=GOLD + (255,), width=int(1.2 * s))
    for k in range(5):                                        # five gold claws
        v = -14 + k * 7
        base, tip = along(96, v), along(116 - abs(k - 2) * 3, v * 1.4)
        nx, ny = -(tip[1] - base[1]), tip[0] - base[0]
        L = math.hypot(nx, ny) or 1
        nx, ny = nx / L * 2.6 * s, ny / L * 2.6 * s
        d.polygon([(base[0] + nx, base[1] + ny), tip, (base[0] - nx, base[1] - ny)], fill=GOLD + (255,), outline=GOLD_DK + (255,))
    # the wolf mask: white fur, two pairs of horns, the muzzle strapped shut with gold
    mx, my = 64 * s, 48 * s
    horn = (232, 236, 242, 255)
    for side in (-1, 1):
        d.polygon([(mx + side * 14 * s, my - 14 * s), (mx + side * 30 * s, my - 40 * s), (mx + side * 36 * s, my - 36 * s), (mx + side * 20 * s, my - 8 * s)],
                  fill=horn, outline=(140, 150, 166, 255))
        d.polygon([(mx + side * 20 * s, my - 4 * s), (mx + side * 40 * s, my - 14 * s), (mx + side * 42 * s, my - 8 * s), (mx + side * 22 * s, my + 4 * s)],
                  fill=(200, 206, 216, 255), outline=(140, 150, 166, 255))
    d.ellipse([mx - 24 * s, my - 22 * s, mx + 24 * s, my + 18 * s], fill=(240, 242, 246, 255), outline=(150, 160, 176, 255), width=int(1.4 * s))
    d.polygon([(mx - 13 * s, my + 2 * s), (mx + 13 * s, my + 2 * s), (mx + 9 * s, my + 30 * s), (mx - 9 * s, my + 30 * s)], fill=(232, 236, 242, 255),
              outline=(150, 160, 176, 255))
    d.rectangle([mx - 12 * s, my + 13 * s, mx + 12 * s, my + 18 * s], fill=GOLD + (255,))
    d.ellipse([mx - 4 * s, my + 25 * s, mx + 4 * s, my + 31 * s], fill=(26, 22, 28, 255))
    for side in (-1, 1):
        d.polygon([(mx + side * 6 * s, my - 6 * s), (mx + side * 16 * s, my - 9 * s), (mx + side * 14 * s, my - 3 * s)], fill=(20, 22, 30, 255))
    # the name plate
    d.rectangle([12 * s, 150 * s, 116 * s, 172 * s], fill=(14, 12, 18, 210))
    f = ImageFont.truetype(FONT, int(15 * s))
    t = 'THE RING'
    tw = d.textlength(t, font=f)
    d.text(((w * s - tw) / 2, 150.5 * s), t, font=f, fill=(236, 238, 244, 255))
    frame(d, w, h, s)
    return save(down(im, w, h), 'card_front_ring')


def ring_glyphs():
    """The Ring Fauvist Docent's skills (MirrorScreen's fourth world): Vehement Overpainting, Expression of Primary Colors,
    Déchaînement Brutal, Burst Forth the Pulsing Crimson, Trimming the Medium."""
    def rake(d, S, x0, y0, x1, y1, w, n=3, gap=0.1):
        # n claw marks side by side, each a tapered sliver
        nx, ny = -(y1 - y0), x1 - x0
        L = math.hypot(nx, ny) or 1
        nx, ny = nx / L, ny / L
        for k in range(n):
            o = (k - (n - 1) / 2) * gap
            ax, ay, bx, by = x0 + nx * o, y0 + ny * o, x1 + nx * o, y1 + ny * o
            mx, my = (ax + bx) / 2, (ay + by) / 2
            d.polygon([(S * ax, S * ay), (S * (mx + nx * w), S * (my + ny * w)), (S * bx, S * by), (S * (mx - nx * w * 0.4), S * (my - ny * w * 0.4))], fill=W)

    def overpainting(d, S):
        # a dash streaking through, the rake left behind it
        for y, a in ((0.36, 120), (0.5, 200), (0.64, 120)):
            d.polygon([(S * 0.04, S * y), (S * 0.62, S * (y - 0.03)), (S * 0.62, S * (y + 0.03))], fill=(255, 255, 255, a))
        rake(d, S, 0.56, 0.12, 0.9, 0.88, 0.05, 3, 0.12)

    def primary_colors(d, S):
        # the rising crescent and the cut down into the floor
        d.arc([S * 0.08, S * 0.1, S * 0.92, S * 0.94], 200, 330, fill=W, width=int(S * 0.08))
        d.polygon([(S * 0.5, S * 0.3), (S * 0.6, S * 0.34), (S * 0.56, S * 0.86), (S * 0.5, S * 0.96), (S * 0.46, S * 0.86)], fill=W)
        d.rectangle([S * 0.14, S * 0.9, S * 0.86, S * 0.95], fill=(255, 255, 255, 170))

    def dechainement(d, S):
        # the paw print, swollen: a broad pad, four toes, a claw curving off each, threads drawn tight across the pad
        d.ellipse([S * 0.2, S * 0.46, S * 0.8, S * 0.94], fill=W)
        for k, (cx, cy) in enumerate(((0.16, 0.36), (0.36, 0.2), (0.62, 0.2), (0.84, 0.36))):
            d.ellipse([S * (cx - 0.1), S * (cy - 0.1), S * (cx + 0.1), S * (cy + 0.1)], fill=W)
            a = math.atan2(cy - 0.66, cx - 0.5)
            tx, ty = cx + math.cos(a) * 0.2, cy + math.sin(a) * 0.2
            d.polygon([(S * (cx - 0.04), S * (cy - 0.02)), (S * tx, S * ty), (S * (cx + 0.04), S * (cy - 0.02))], fill=W)
        for y in (0.62, 0.72, 0.82):
            d.line([(S * 0.16, S * (y + 0.05)), (S * 0.84, S * (y - 0.03))], fill=(0, 0, 0, 0), width=int(S * 0.035))

    def burst_forth(d, S):
        # the wolf's head with its horns, threads streaming out of its mouth
        d.ellipse([S * 0.26, S * 0.2, S * 0.74, S * 0.62], fill=W)
        for side in (-1, 1):
            d.polygon([(S * (0.5 + side * 0.14), S * 0.26), (S * (0.5 + side * 0.36), S * 0.02), (S * (0.5 + side * 0.4), S * 0.08),
                       (S * (0.5 + side * 0.2), S * 0.32)], fill=W)
        d.polygon([(S * 0.4, S * 0.5), (S * 0.6, S * 0.5), (S * 0.56, S * 0.72), (S * 0.44, S * 0.72)], fill=W)
        for k in range(5):
            x = 0.3 + k * 0.1
            d.line([(S * 0.5, S * 0.72), (S * x, S * 0.98)], fill=(255, 255, 255, 200), width=int(S * 0.025))

    def trimming(d, S):
        # a counter: a hooked arrow turned back, a claw cut down over it
        d.arc([S * 0.12, S * 0.3, S * 0.72, S * 0.9], 180, 360, fill=(255, 255, 255, 190), width=int(S * 0.06))
        d.polygon([(S * 0.06, S * 0.6), (S * 0.2, S * 0.48), (S * 0.24, S * 0.7)], fill=(255, 255, 255, 190))
        rake(d, S, 0.42, 0.06, 0.86, 0.9, 0.05, 2, 0.14)

    def coil(d, S):
        # one loop of The Ring, seen from a little above
        d.ellipse([S * 0.06, S * 0.24, S * 0.94, S * 0.8], outline=W, width=int(S * 0.16))
    glyph('icon_coil', coil)

    return [glyph('skill_' + n, fn, 96) for n, fn in (('overpainting', overpainting), ('primary_colors', primary_colors),
                                                      ('dechainement', dechainement), ('burst_forth', burst_forth), ('trimming', trimming))]


def guandao_up(d, x, y0, y1, s, k=1.0):
    """The Lord's guandao stood upright: butt at (x, y1), the tip at y0 (all in px, scaled by s)."""
    H = y1 - y0
    shaft, dark, steel, hi, black, crim = (150, 104, 54, 255), (92, 58, 28, 255), (150, 148, 158, 255), (236, 232, 238, 255), (20, 12, 18, 255), (150, 28, 42, 255)
    P = lambda *pts: [((x + a * k) * s, (y1 - b * H) * s) for a, b in pts]
    d.polygon(P((-1.6, 0.05), (0, 0), (1.6, 0.05), (1.6, 0.08), (-1.6, 0.08)), fill=hi)
    d.polygon(P((-1.7, 0.08), (1.7, 0.08), (1.7, 0.56), (-1.7, 0.56)), fill=shaft)
    for i in range(12):
        b = 0.09 + i * 0.039
        d.line(P((-1.7, b), (1.7, b + 0.02)), fill=dark, width=max(1, int(0.8 * s)))
    d.polygon(P((-3.4, 0.55), (3.4, 0.55), (4.6, 0.62), (3.4, 0.66), (-3.4, 0.66), (-4.4, 0.61)), fill=steel)
    d.polygon(P((3.0, 0.62), (9.5, 0.55), (4.6, 0.65)), fill=steel)                       # the horns, swept back
    d.polygon(P((3.0, 0.585), (8.0, 0.51), (4.2, 0.61)), fill=steel)
    blade = ((-5.4, 0.645), (-7.4, 0.74), (-7.0, 0.84), (-3.8, 0.93), (4.2, 1.0), (1.6, 0.9), (2.6, 0.85), (0.6, 0.82), (3.4, 0.76), (3.2, 0.655))
    d.polygon(P(*blade), fill=black, outline=crim)
    d.polygon(P((-3.0, 0.67), (-4.2, 0.75), (-3.8, 0.83), (-0.8, 0.91), (0.6, 0.93), (-0.4, 0.86), (-0.8, 0.8), (0.6, 0.74), (0.8, 0.67)), fill=crim)
    d.line(P(*blade[:5]), fill=hi, width=max(1, int(1.3 * s)))


def emblem_pinky():
    """The Pinky: the gold guan pin over a knot of black hair, two crossed talisman strips, the hare's ears behind."""
    im, d, s, c, n = disc()
    ink, bone, gold, gold_dk = (24, 10, 12, 255), BONE + (255,), GOLD + (255,), GOLD_DK + (255,)
    for side in (-1, 1):                                                                  # the hare's ears
        d.polygon([(c + side * 6 * s, c + 2 * s), (c + side * 10 * s, c - 44 * s), (c + side * 19 * s, c - 42 * s), (c + side * 24 * s, c - 4 * s)], fill=ink)
        d.polygon([(c + side * 10 * s, c - 4 * s), (c + side * 13 * s, c - 38 * s), (c + side * 18 * s, c - 34 * s), (c + side * 20 * s, c - 6 * s)], fill=bone)
    for a in (-1, 1):                                                                     # the strips, crossed
        pts = [(-7, -34), (7, -34), (7, 34), (-7, 34)]
        r = math.radians(38 * a)
        d.polygon([(c + (x * math.cos(r) - y * math.sin(r)) * s, c + 14 * s + (x * math.sin(r) + y * math.cos(r)) * s) for x, y in pts], fill=bone, outline=ink)
        for k in range(4):
            y = -24 + k * 16
            d.line([(c + (x * math.cos(r) - y * math.sin(r)) * s, c + 14 * s + (x * math.sin(r) + y * math.cos(r)) * s) for x in (-4, 4)], fill=RED + (255,), width=int(2.4 * s))
    d.ellipse([c - 17 * s, c - 8 * s, c + 17 * s, c + 24 * s], fill=ink)                    # the knot
    d.polygon([(c - 34 * s, c + 7 * s), (c + 30 * s, c + 5.4 * s), (c + 38 * s, c + 8 * s), (c + 30 * s, c + 10.6 * s), (c - 34 * s, c + 9 * s)], fill=gold, outline=gold_dk)
    d.polygon([(c - 13 * s, c + 14 * s), (c - 15 * s, c - 4 * s), (c - 6 * s, c + 1 * s), (c, c - 11 * s), (c + 6 * s, c + 1 * s), (c + 15 * s, c - 4 * s), (c + 13 * s, c + 14 * s)],
              fill=gold, outline=gold_dk)
    d.ellipse([c - 3.4 * s, c + 3 * s, c + 3.4 * s, c + 9.8 * s], fill=RED + (255,))
    return save(down(im, n), 'emblem_pinky')


def card_front_pinky():
    """The Lord of Hongyuan's Identity Card: night over Hongyuan's roofs, a red moon, the guandao stood up before it, red petals
    and black falling, the hares' ears along the foot."""
    w, h, s = 128, 192, SS
    im = canvas(w, h)
    d = ImageDraw.Draw(im)
    top, bot = (16, 8, 14), (74, 12, 20)
    for y in range(h * s):
        t = y / (h * s)
        d.line([(0, y), (w * s, y)], fill=tuple(int(top[i] * (1 - t) + bot[i] * t) for i in range(3)) + (255,))
    rnd = random.Random(41)
    for r, a in ((48, 40), (43, 70), (38, 255)):                                          # the moon
        d.ellipse([(64 - r) * s, (66 - r) * s, (64 + r) * s, (66 + r) * s], fill=(188, 24, 34, a) if a < 255 else (196, 28, 38, 255))
    for i in range(14):
        a, q = rnd.random() * math.tau, rnd.random() * 30
        x, y, r = 64 + math.cos(a) * q, 66 + math.sin(a) * q, 1.5 + rnd.random() * 5
        d.ellipse([(x - r) * s, (y - r) * s, (x + r) * s, (y + r) * s], fill=(170, 18, 30, 255))
    for bx, by, bw in ((-14, 132, 70), (66, 126, 84)):                                    # roofs, eaves turned up
        d.polygon([(bx * s, by * s), ((bx + 6) * s, (by - 3) * s), ((bx + bw * 0.3) * s, (by - 16) * s), ((bx + bw * 0.7) * s, (by - 16) * s),
                   ((bx + bw - 6) * s, (by - 3) * s), ((bx + bw) * s, by * s), ((bx + bw - 9) * s, (by + 4) * s), ((bx + 9) * s, (by + 4) * s)], fill=(12, 8, 14, 255))
        d.rectangle([(bx + 12) * s, (by + 3) * s, (bx + bw - 12) * s, h * s], fill=(12, 8, 14, 255))
        d.line([((bx + bw * 0.3) * s, (by - 16) * s), ((bx + bw * 0.7) * s, (by - 16) * s)], fill=GOLD_DK + (255,), width=int(1.6 * s))
    guandao_up(d, 64, 12, 148, s, 2.0)
    for i in range(34):                                                                   # petals
        x, y, a, r = rnd.random() * w, rnd.random() * 146, rnd.random() * math.tau, 2 + rnd.random() * 3
        col = (222, 40, 52, 255) if i % 3 else (14, 6, 10, 255)
        d.polygon([((x + math.cos(a) * r) * s, (y + math.sin(a) * r) * s), ((x + math.cos(a + 1.7) * r * 0.5) * s, (y + math.sin(a + 1.7) * r * 0.5) * s),
                   ((x - math.cos(a) * r) * s, (y - math.sin(a) * r) * s), ((x + math.cos(a - 1.7) * r * 0.5) * s, (y + math.sin(a - 1.7) * r * 0.5) * s)], fill=col)
    for x in (16, 34, 92, 110):                                                           # the hares, waiting
        d.ellipse([(x - 6) * s, 142 * s, (x + 6) * s, 154 * s], fill=(8, 5, 9, 255))
        for side in (-1, 1):
            d.polygon([((x + side * 1.5) * s, 145 * s), ((x + side * 3) * s, 130 * s), ((x + side * 5.4) * s, 131 * s), ((x + side * 5) * s, 146 * s)], fill=(214, 176, 60, 255))
    d.rectangle([12 * s, 150 * s, 116 * s, 172 * s], fill=(14, 8, 12, 225))
    f = ImageFont.truetype(FONT, int(15 * s))
    t = 'THE PINKY'
    d.text(((w * s - d.textlength(t, font=f)) / 2, 150.5 * s), t, font=f, fill=(244, 226, 220, 255))
    frame(d, w, h, s)
    return save(down(im, w, h), 'card_front_pinky')


def pinky_glyphs():
    """The Lord of Hongyuan's skills (MirrorScreen's fifth world): I Wish to Open the Path, Tarnished Blood's Absolute Cleaver, Answer
    Me, Heishou Packs, I Carve the Path of a Lord, Heishou Keenclaw."""
    def crescent(d, S, cx, cy, r, a0, a1, w, fill=W):
        # tapered at both ends, thickest in the middle
        out, inn = [], []
        for i in range(25):
            u = i / 24
            a = math.radians(a0 + (a1 - a0) * u)
            out.append((S * (cx + math.cos(a) * r), S * (cy + math.sin(a) * r)))
            q = r - w * math.sin(u * math.pi)
            inn.append((S * (cx + math.cos(a) * q), S * (cy + math.sin(a) * q)))
        d.polygon(out + inn[::-1], fill=fill)

    def polearm(d, S, x0, y0, x1, y1, k=1.0):
        # butt at 0, tip at 1: shaft, head, the curved blade
        L = math.hypot(x1 - x0, y1 - y0)
        ux, uy = (x1 - x0) / L, (y1 - y0) / L
        P = lambda *pts: [(S * (x0 + ux * L * a - uy * b * k), S * (y0 + uy * L * a + ux * b * k)) for a, b in pts]
        d.polygon(P((0, 0), (0.05, 0.028), (0.62, 0.02), (0.62, -0.02), (0.05, -0.028)), fill=W)
        d.polygon(P((0.6, 0.05), (0.66, 0.05), (0.66, -0.05), (0.6, -0.05), (0.52, -0.13)), fill=W)
        d.polygon(P((0.68, 0.06), (0.78, 0.115), (0.9, 0.08), (1.0, -0.07), (0.88, -0.03), (0.84, -0.06), (0.8, -0.02), (0.68, -0.05)), fill=W)

    def open_path(d, S):
        # the shaft upright, a flat sweep opening round its foot
        polearm(d, S, 0.5, 0.96, 0.5, 0.04)
        d.arc([S * 0.06, S * 0.56, S * 0.94, S * 0.9], 200, 340, fill=(255, 255, 255, 120), width=int(S * 0.035))
        crescent(d, S, 0.5, 0.52, 0.45, 20, 160, 0.12)

    def absolute_cleaver(d, S):
        # three cuts, the last the heaviest, straight down
        crescent(d, S, 0.62, 0.42, 0.42, 150, 250, 0.08, (255, 255, 255, 130))
        crescent(d, S, 0.62, 0.5, 0.5, 140, 235, 0.09, (255, 255, 255, 190))
        crescent(d, S, 0.24, 0.62, 0.62, 275, 372, 0.2)
        d.polygon([(S * 0.62, S * 0.96), (S * 0.98, S * 0.96), (S * 0.86, S * 0.78)], fill=W)

    def answer_me(d, S):
        # the guandao planted; the four Adepts round it, in their straw hats
        for dx, top, k, a in ((0.39, 0.5, 0.75, 150), (0.23, 0.42, 1.0, 255)):                    # (the back two fainter)
            for side in (-1, 1):
                cx = 0.5 + side * dx
                if a == 255:
                    d.polygon([(S * (cx - 0.17), S * (top + 0.15)), (S * cx, S * (top - 0.04)), (S * (cx + 0.17), S * (top + 0.15)), (S * (cx + 0.14), S * 0.9), (S * (cx - 0.14), S * 0.9)], fill=(0, 0, 0, 0))
                d.polygon([(S * (cx - 0.15 * k), S * (top + 0.13)), (S * cx, S * top), (S * (cx + 0.15 * k), S * (top + 0.13))], fill=(255, 255, 255, a))
                d.polygon([(S * (cx - 0.06 * k), S * (top + 0.17)), (S * (cx + 0.06 * k), S * (top + 0.17)), (S * (cx + 0.12 * k), S * 0.88), (S * (cx - 0.12 * k), S * 0.88)], fill=(255, 255, 255, a))
        polearm(d, S, 0.5, 0.94, 0.5, 0.04, 0.9)
        d.rectangle([S * 0.12, S * 0.9, S * 0.88, S * 0.94], fill=(255, 255, 255, 170))

    def carve_path(d, S):
        # two crescents crossing from both sides, and the path struck straight through them
        crescent(d, S, 0.86, 0.5, 0.62, 130, 230, 0.13)
        crescent(d, S, 0.14, 0.5, 0.62, -50, 50, 0.13)
        d.polygon([(S * 0.5, S * 0.02), (S * 0.58, S * 0.5), (S * 0.5, S * 0.98), (S * 0.42, S * 0.5)], fill=W)

    def keenclaw(d, S):
        # the shaft held across in guard, a blow turned back off it
        polearm(d, S, 0.1, 0.92, 0.84, 0.1)
        d.arc([S * 0.36, S * 0.36, S * 0.96, S * 0.96], 330, 480, fill=(255, 255, 255, 200), width=int(S * 0.06))
        d.polygon([(S * 0.94, S * 0.5), (S * 0.78, S * 0.56), (S * 0.96, S * 0.72)], fill=(255, 255, 255, 220))

    def bolus(d, S):
        # the Jin Gang Bolus: a round pill, a light on it, a band round it
        d.ellipse([S * 0.1, S * 0.1, S * 0.9, S * 0.9], fill=W)
        d.arc([S * 0.1, S * 0.3, S * 0.9, S * 0.78], 8, 172, fill=(255, 255, 255, 70), width=int(S * 0.08))
        d.ellipse([S * 0.26, S * 0.22, S * 0.44, S * 0.38], fill=(255, 255, 255, 110))
    glyph('icon_bolus', bolus)

    return [glyph('skill_' + n, fn, 96) for n, fn in (('open_path', open_path), ('absolute_cleaver', absolute_cleaver), ('answer_me', answer_me),
                                                      ('carve_path', carve_path), ('keenclaw', keenclaw))]


def aconite(d, x, y, s, pet, hi, dk, vein):
    """The Index's flower: the hood over, two round petals at the sides, two hanging, pale stamens in the dark of it."""
    P = lambda pts: [(x + a * s, y + b * s) for a, b in pts]
    for side in (-1, 1):                                                                  # the two that hang
        d.polygon(P([(side * 1, 8), (side * 13, 12), (side * 16, 26), (side * 11, 40), (side * 5, 34), (side * 1, 20)]), fill=pet, outline=dk)
        d.line(P([(side * 5, 14), (side * 10, 34)]), fill=vein, width=max(1, int(1.2 * s)))
    for side in (-1, 1):                                                                  # the round ones
        pts = [(side * (19 + math.cos(a) * 15), 5 + math.sin(a) * 17) for a in [i / 24 * math.tau for i in range(24)]]
        d.polygon(P(pts), fill=pet, outline=dk)
        for k in (-7, 0, 7):
            d.line(P([(side * 9, 5 + k * 0.5), (side * 29, 5 + k)]), fill=vein, width=max(1, int(1.1 * s)))
    hood = [(-20, 6), (-22, -8), (-19, -24), (-11, -36), (0, -42), (11, -36), (19, -24), (22, -8), (20, 6), (12, -1), (0, -4), (-12, -1)]
    d.polygon(P(hood), fill=hi, outline=dk)
    d.polygon(P([(-14, -2), (-15, -14), (-11, -27), (-3, -35), (-7, -22), (-8, -8), (-6, -3)]), fill=pet)
    for k in (-1, 0, 1):
        d.line(P([(k * 10, -4), (k * 8, -20), (k * 3, -35)]), fill=vein, width=max(1, int(1.1 * s)))
    d.ellipse([x - 9 * s, y - 4 * s, x + 9 * s, y + 13 * s], fill=dk)
    for k in range(7):
        a = math.radians(20 + k * 23)
        d.ellipse([x + math.cos(a) * 6 * s - 1.7 * s, y + 3 * s + math.sin(a) * 6 * s - 1.7 * s, x + math.cos(a) * 6 * s + 1.7 * s, y + 3 * s + math.sin(a) * 6 * s + 1.7 * s], fill=BONE + (255,))


def emblem_index():
    """The Index: its aconite, over a slip of paper with its orders on it, a chain drawn round behind."""
    im, d, s, c, n = disc()
    ink, bone = (16, 18, 30, 255), BONE + (255,)
    for k in range(22):                                                                   # the chain
        a = k / 22 * math.tau
        x, y = c + math.cos(a) * 43 * s, c + math.sin(a) * 43 * s
        r, q = (5.6, 3) if k % 2 else (4.4, 1.6)
        pts = [(math.cos(b) * r, math.sin(b) * q) for b in [i / 14 * math.tau for i in range(14)]]
        t = a + math.pi / 2
        d.polygon([(x + (u * math.cos(t) - v * math.sin(t)) * s, y + (u * math.sin(t) + v * math.cos(t)) * s) for u, v in pts], outline=GOLD + (255,), fill=GOLD_DK + (255,), width=int(1.4 * s))
    d.polygon([(c - 15 * s, c - 47 * s), (c + 15 * s, c - 47 * s), (c + 15 * s, c + 43 * s), (c + 10 * s, c + 47 * s), (c + 4 * s, c + 43 * s), (c - 3 * s, c + 48 * s),
               (c - 9 * s, c + 44 * s), (c - 15 * s, c + 47 * s)], fill=bone, outline=ink)
    for k, y in enumerate((36, 40.5)):
        d.line([(c - 10 * s, c + y * s), (c + (8 if k == 0 else 2) * s, c + y * s)], fill=ink, width=int(1.6 * s))
    aconite(d, c, c - 1 * s, s * 0.98, (52, 92, 190, 255), (92, 140, 226, 255), ink, (28, 50, 120, 255))
    return save(down(im, n), 'emblem_index')


def chained_sword(d, x, y0, y1, s, k=1.0):
    """The Messenger's greatsword point down: grip at y0, the point at y1; its chains, and the lock where they meet."""
    H = y1 - y0
    P = lambda *pts: [((x + a * k) * s, (y0 + b * H) * s) for a, b in pts]
    edge, body, dark, gold, gdk = (222, 232, 244, 255), (92, 104, 128, 255), (34, 38, 54, 255), GOLD + (255,), GOLD_DK + (255,)
    d.polygon(P((-8, 0.27), (8, 0.27), (8, 0.9), (0, 1.0), (-8, 0.9)), fill=body, outline=edge)
    d.polygon(P((-8, 0.27), (-5, 0.27), (-5, 0.915), (-8, 0.9)), fill=edge)
    d.polygon(P((-1.6, 0.29), (2.6, 0.29), (2.6, 0.86), (0.5, 0.92), (-1.6, 0.86)), fill=dark)
    for i in range(9):                                                                    # the letters down it
        d.rectangle([*P((-0.8, 0.33 + i * 0.056))[0], *P((1.8 - (i * 3 % 4) * 0.4, 0.352 + i * 0.056))[0]], fill=(120, 200, 255, 255))
    d.polygon(P((-2, 0.03), (2, 0.03), (2, 0.24), (-2, 0.24)), fill=dark, outline=gdk)
    d.polygon(P((-3, 0.0), (3, 0.0), (3.6, 0.03), (-3.6, 0.03)), fill=gold)
    d.polygon(P((-17, 0.215), (0, 0.235), (17, 0.215), (15, 0.265), (4, 0.285), (-4, 0.285), (-15, 0.265)), fill=gold, outline=gdk)
    for a, b in (((-10, 0.36), (10, 0.52)), ((10, 0.36), (-10, 0.52)), ((-10, 0.6), (10, 0.76)), ((10, 0.6), (-10, 0.76))):
        for i in range(8):
            u = (i + 0.5) / 8
            px, py = P((a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u))[0]
            r = (2.1 if i % 2 else 1.5) * s
            d.ellipse([px - r, py - r * 0.7, px + r, py + r * 0.7], outline=gold, fill=gdk, width=max(1, int(0.7 * s)))
    lx, ly = P((0, 0.44))[0]
    d.arc([lx - 5 * s, ly - 10 * s, lx + 5 * s, ly + 3 * s], 180, 360, fill=gold, width=int(2 * s))
    d.rounded_rectangle([lx - 7.5 * s, ly - 3.5 * s, lx + 7.5 * s, ly + 9 * s], 2 * s, fill=gold, outline=gdk, width=int(0.9 * s))
    d.ellipse([lx - 1.9 * s, ly - 0.6 * s, lx + 1.9 * s, ly + 3.2 * s], fill=dark)
    d.rectangle([lx - 0.9 * s, ly + 2 * s, lx + 0.9 * s, ly + 6.4 * s], fill=dark)


def card_front_index():
    """The Messenger's Identity Card: the dark over the loom, a great wheel, its threads drawn tight and blue, the chained sword stood
    before it, slips coming down, ink along the foot."""
    w, h, s = 128, 192, SS
    im = canvas(w, h)
    d = ImageDraw.Draw(im)
    top, bot = (10, 14, 28), (58, 82, 124)
    for y in range(h * s):
        t = (y / (h * s)) ** 1.3
        d.line([(0, y), (w * s, y)], fill=tuple(int(top[i] * (1 - t) + bot[i] * t) for i in range(3)) + (255,))
    rnd = random.Random(57)
    cx, cy = 64, 62
    glow_l = Image.new('L', im.size, 0)
    ImageDraw.Draw(glow_l).ellipse([(cx - 44) * s, (cy - 44) * s, (cx + 44) * s, (cy + 44) * s], fill=130)
    hi = Image.new('RGBA', im.size, (110, 170, 240, 0))
    hi.putalpha(glow_l.filter(ImageFilter.GaussianBlur(16 * s)))
    im.alpha_composite(hi)
    d = ImageDraw.Draw(im)
    for i in range(15):                                                                   # the threads
        a = math.radians(-168 + i * 24 + rnd.random() * 6)
        d.line([(cx * s, cy * s), ((cx + math.cos(a) * 150) * s, (cy + math.sin(a) * 150) * s)], fill=(120, 200, 255, 150 if i % 2 else 80), width=max(1, int((0.8 if i % 2 else 0.5) * s)))
    bone = (226, 230, 238, 255)                                                           # the wheel
    d.ellipse([(cx - 46) * s, (cy - 46) * s, (cx + 46) * s, (cy + 46) * s], outline=bone, width=int(4.4 * s))
    d.ellipse([(cx - 39) * s, (cy - 39) * s, (cx + 39) * s, (cy + 39) * s], outline=GOLD_DK + (255,), width=int(1.4 * s))
    for i in range(12):
        a = i / 12 * math.tau + 0.13
        d.line([((cx + math.cos(a) * 9) * s, (cy + math.sin(a) * 9) * s), ((cx + math.cos(a) * 43) * s, (cy + math.sin(a) * 43) * s)], fill=bone, width=int(2 * s))
        x, y = cx + math.cos(a) * 49.5, cy + math.sin(a) * 49.5
        d.ellipse([(x - 2) * s, (y - 2) * s, (x + 2) * s, (y + 2) * s], fill=bone)
    d.ellipse([(cx - 11) * s, (cy - 11) * s, (cx + 11) * s, (cy + 11) * s], fill=GOLD_DK + (255,), outline=bone, width=int(1.6 * s))
    for i in range(12):                                                                   # the slips
        x, y, a = 12 + rnd.random() * 104, 14 + rnd.random() * 124, (rnd.random() - 0.5) * 1.3
        if abs(x - 64) < 18:
            x += 30 * (1 if x > 64 else -1)
        R = lambda u, v: ((x + u * math.cos(a) - v * math.sin(a)) * s, (y + u * math.sin(a) + v * math.cos(a)) * s)
        d.polygon([R(-3.4, -8), R(3.4, -8), R(3.4, 8), R(-3.4, 8)], fill=(240, 236, 224, 255), outline=(20, 24, 40, 255))
        for k in range(4):
            d.line([R(-1.8, -5 + k * 3), R(1.8 - (k * 5 % 3) * 0.8, -5 + k * 3)], fill=(30, 44, 84, 255), width=max(1, int(0.8 * s)))
    pts = [(0, h)]                                                                        # the ink, risen
    for i in range(33):
        pts.append((i * 4, 141 + 5 * math.sin(i * 0.9) + rnd.random() * 5))
    d.polygon([(a * s, b * s) for a, b in pts + [(w, h)]], fill=(8, 10, 18, 255))
    chained_sword(d, 64, 14, 149, s, 1.25)
    d.rectangle([12 * s, 150 * s, 116 * s, 172 * s], fill=(8, 10, 18, 235))
    f = ImageFont.truetype(FONT, int(15 * s))
    t = 'THE INDEX'
    d.text(((w * s - d.textlength(t, font=f)) / 2, 150.5 * s), t, font=f, fill=(226, 238, 250, 255))
    frame(d, w, h, s)
    return save(down(im, w, h), 'card_front_index')


def index_glyphs():
    """The Index Messenger's skills (MirrorScreen's sixth world): Sword of Volition, The Will of the City, Baleful Brand, Distortion, Blind Faith."""
    def crescent(d, S, cx, cy, r, a0, a1, w, fill=W):
        out, inn = [], []
        for i in range(25):
            u = i / 24
            a = math.radians(a0 + (a1 - a0) * u)
            q = r - w * math.sin(u * math.pi)
            out.append((S * (cx + math.cos(a) * r), S * (cy + math.sin(a) * r)))
            inn.append((S * (cx + math.cos(a) * q), S * (cy + math.sin(a) * q)))
        d.polygon(out + inn[::-1], fill=fill)

    def sword(d, S, x0, y0, x1, y1, k=1.0):
        # pommel at 0, point at 1: grip, the wide guard, the broad blade
        L = math.hypot(x1 - x0, y1 - y0)
        ux, uy = (x1 - x0) / L, (y1 - y0) / L
        P = lambda *pts: [(S * (x0 + ux * L * a - uy * b * k), S * (y0 + uy * L * a + ux * b * k)) for a, b in pts]
        d.polygon(P((0, 0.025), (0.22, 0.025), (0.22, -0.025), (0, -0.025)), fill=W)
        d.polygon(P((0.2, 0.15), (0.27, 0.13), (0.27, -0.13), (0.2, -0.15)), fill=W)
        d.polygon(P((0.3, 0.07), (0.86, 0.07), (1, 0), (0.86, -0.07), (0.3, -0.07)), fill=W)

    def volition(d, S):
        # a rising cut, one brought down, a long thrust through both
        crescent(d, S, 0.4, 0.56, 0.46, 165, 285, 0.12, (255, 255, 255, 150))
        crescent(d, S, 0.44, 0.5, 0.46, -70, 60, 0.13, (255, 255, 255, 200))
        sword(d, S, 0.04, 0.9, 0.96, 0.12)

    def will(d, S):
        # the sword across in guard; the letters it leaves hanging
        crescent(d, S, 0.5, 0.36, 0.5, 20, 160, 0.12, (255, 255, 255, 150))
        sword(d, S, 0.06, 0.5, 0.96, 0.5)
        for i, (x, y) in enumerate(((0.16, 0.14), (0.36, 0.06), (0.58, 0.14), (0.78, 0.05), (0.88, 0.24))):
            r = 0.055
            d.line([(S * (x - r), S * y), (S * (x + r), S * y)], fill=W, width=int(S * 0.03))
            d.line([(S * (x + (r if i % 2 else -r)), S * (y - r)), (S * (x + (r if i % 2 else -r)), S * (y + r * 1.6))], fill=W, width=int(S * 0.03))
            if i % 2 == 0:
                d.line([(S * x, S * (y + r * 1.4)), (S * (x + r), S * (y + r * 1.4))], fill=W, width=int(S * 0.03))

    def brand(d, S):
        # the mark they write, its ring not quite closed, the ink still running down off it
        d.arc([S * 0.09, S * 0.02, S * 0.91, S * 0.84], -62, 278, fill=W, width=int(S * 0.075))
        T = lambda x, y: (S * (0.5 + (x - 0.41) * 1.18), S * (0.43 + (y - 0.41) * 1.18))
        for a in ((0.41, 0.14, 0.41, 0.68), (0.22, 0.28, 0.6, 0.28), (0.24, 0.5, 0.58, 0.42), (0.26, 0.28, 0.2, 0.44), (0.41, 0.56, 0.58, 0.62)):
            d.line([T(a[0], a[1]), T(a[2], a[3])], fill=W, width=int(S * 0.065))
        for x, y0, y1, r in ((0.24, 0.7, 0.88, 0.025), (0.41, 0.8, 0.95, 0.03), (0.66, 0.77, 0.9, 0.025)):
            d.rectangle([S * (x - r * 0.6), S * y0, S * (x + r * 0.6), S * y1], fill=W)
            d.ellipse([S * (x - r * 1.3), S * (y1 - r * 1.3), S * (x + r * 1.3), S * (y1 + r * 1.3)], fill=W)

    def distortion(d, S):
        # the padlock shut over a face, its teeth under it; a claw to each side
        d.arc([S * 0.34, S * 0.04, S * 0.66, S * 0.46], 180, 360, fill=W, width=int(S * 0.06))
        d.rounded_rectangle([S * 0.29, S * 0.25, S * 0.71, S * 0.6], S * 0.05, fill=W)
        d.ellipse([S * 0.45, S * 0.32, S * 0.55, S * 0.42], fill=(0, 0, 0, 0))
        d.polygon([(S * 0.475, S * 0.4), (S * 0.525, S * 0.4), (S * 0.545, S * 0.53), (S * 0.455, S * 0.53)], fill=(0, 0, 0, 0))
        for i in range(5):
            x = 0.33 + i * 0.07
            d.polygon([(S * x, S * 0.64), (S * (x + 0.055), S * 0.64), (S * (x + 0.045), S * 0.75), (S * (x + 0.01), S * 0.75)], fill=W)
        for side in (-1, 1):
            X = lambda u: S * (0.5 + side * u)
            d.polygon([(X(0.24), S * 0.9), (X(0.4), S * 0.78), (X(0.49), S * 0.84), (X(0.44), S * 0.97), (X(0.3), S * 0.98)], fill=W)
            for k, (bx, tx, ty) in enumerate(((0.27, 0.27, 0.7), (0.35, 0.33, 0.52), (0.42, 0.4, 0.44), (0.48, 0.47, 0.54))):
                d.polygon([(X(bx - 0.035), S * 0.86), (X(tx), S * ty), (X(bx + 0.02), S * 0.86)], fill=W)

    def faith(d, S):
        # a shield, and on it an eye that's shut
        d.polygon([(S * 0.5, S * 0.03), (S * 0.9, S * 0.16), (S * 0.87, S * 0.56), (S * 0.5, S * 0.97), (S * 0.13, S * 0.56), (S * 0.1, S * 0.16)], fill=W)
        d.polygon([(S * 0.5, S * 0.11), (S * 0.82, S * 0.215), (S * 0.795, S * 0.53), (S * 0.5, S * 0.865), (S * 0.205, S * 0.53), (S * 0.18, S * 0.215)], fill=(0, 0, 0, 0))
        d.arc([S * 0.26, S * 0.18, S * 0.74, S * 0.56], 15, 165, fill=W, width=int(S * 0.06))
        for a in (35, 62, 90, 118, 145):
            r = math.radians(a)
            d.line([(S * (0.5 + math.cos(r) * 0.21), S * (0.37 + math.sin(r) * 0.16)), (S * (0.5 + math.cos(r) * 0.29), S * (0.37 + math.sin(r) * 0.28))], fill=W, width=int(S * 0.045))

    return [glyph('skill_' + n, fn, 96) for n, fn in (('volition', volition), ('will', will), ('brand', brand), ('distortion', distortion), ('faith', faith))]


def furniture():
    out = [glyph('icon_' + k, f) for k, f in (('back', icon_back), ('info', icon_info), ('eyepatch', icon_eyepatch), ('swap', icon_swap),
                                             ('expand', icon_expand), ('heart', icon_heart), ('shield', icon_shield), ('sword', icon_sword),
                                             ('coffin', icon_coffin), ('chevron', icon_chevron), ('plus', icon_plus))]
    out += [coin(), badge_frame(), badge_fill()]
    out += list(skill_glyphs())
    out += middle_glyphs()
    out += thumb_glyphs()
    out += ring_glyphs()
    out += pinky_glyphs()
    out += index_glyphs()
    return out



def main():
    if 'emblems' in sys.argv:
        ims = [emblem(), emblem_middle(), emblem_thumb()]
        sheet = Image.new('RGBA', (3 * 136, 136), (60, 54, 50, 255))
        for i, e in enumerate(ims):
            sheet.alpha_composite(e, (4 + i * 136, 4))
        sheet.save(os.path.join(ROOT, 'run-tour', 'gifs', 'emblems_preview.png'))
        return
    if 'middle_card' in sys.argv:
        card_front_middle()
        return
    if 'ring' in sys.argv or 'pinky' in sys.argv:
        ims = [emblem_ring(), card_front_ring()] + ring_glyphs() if 'ring' in sys.argv else [emblem_pinky(), card_front_pinky()] + pinky_glyphs()
        sheet = Image.new('RGBA', (sum(i.width + 8 for i in ims), 208), (60, 54, 50, 255))
        x = 4
        for i in ims:
            sheet.alpha_composite(i, (x, 4))
            x += i.width + 8
        sheet.save(os.path.join(ROOT, 'run-tour', 'gifs', ('ring' if 'ring' in sys.argv else 'pinky') + '_mirror_preview.png'))
        return
    if 'index' in sys.argv:
        ims = [emblem_index(), card_front_index()] + index_glyphs()
        sheet = Image.new('RGBA', (sum(i.width + 8 for i in ims), 208), (60, 54, 50, 255))
        x = 4
        for i in ims:
            sheet.alpha_composite(i, (x, 4))
            x += i.width + 8
        sheet.save(os.path.join(ROOT, 'run-tour', 'gifs', 'index_mirror_preview.png'))
        return
    if 'thumb' in sys.argv:
        card_front_thumb()
        thumb_glyphs()
        return
    ims = [vignette(), grain(), glow(), emblem(), lock(), card_front(), card_back(), chain(), field_rope(), field_rune(), field_core(), lock_body(), lock_shackle()] + furniture()
    def fit(i):
        return i if i.height <= 200 else i.resize((i.width * 200 // i.height, 200))
    sheet = Image.new('RGBA', (sum(max(fit(i).width, 64) + 8 for i in ims), 208), (60, 54, 50, 255))  # (wide)
    x = 4
    for i in ims:
        sheet.alpha_composite(fit(i), (x, 4))
        x += max(fit(i).width, 64) + 8
    p = os.path.join(ROOT, 'run-tour', 'gifs', 'mirror_ui_preview.png')
    os.makedirs(os.path.dirname(p), exist_ok=True)
    sheet.save(p)
    print('wrote', OUT, p)


if __name__ == '__main__':
    main()
