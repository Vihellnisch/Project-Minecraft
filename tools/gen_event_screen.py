"""The event screen Jia Qiu talks on (client/pinky/QuestionScreen): every picture on it, painted here.

Out: textures/gui/event/*.png and the preview run-tour/gifs/event_ui_preview.png.
- scene: a lesson room at night, its moon gate blazing, in dry brush strokes
- veil: over the scene and whoever stands in it: the dark the words are on, scanlines, the corners
- frame: the bronze rails and side bars of a hanging screen, and what it hangs by; chain: one link of that, tiled upwards
- choice / choice_on: an option's box; strip: the torn bronze stroke behind the heading; skip: the plate of the skip button
"""
import math
import os

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projectminecraft', 'textures', 'gui', 'event')
SS = 3
W, H = 880, 568                       # the screen inside the frame
PIC = 318                             # where the picture gives way to the words
R = np.random.default_rng(90)
CREAM = (232, 201, 160)


def save(im, n):
    os.makedirs(OUT, exist_ok=True)
    im.save(os.path.join(OUT, n + '.png'), optimize=True)
    with open(os.path.join(OUT, n + '.png.mcmeta'), 'w') as f:
        f.write('{"texture": {"blur": true, "clamp": true}}\n')
    return im


def noise(w, h, cx, cy, seed):
    """Smooth noise, cells of cx by cy pixels, 0..1."""
    r = np.random.default_rng(seed)
    a = r.random((max(2, h // cy + 2), max(2, w // cx + 2)))
    im = Image.fromarray((a * 255).astype('uint8')).resize((w + 2 * cx, h + 2 * cy), Image.BICUBIC)
    return np.asarray(im.crop((cx // 2, cy // 2, cx // 2 + w, cy // 2 + h)), float) / 255


def scene():
    # worked in light (0..1) and only tinted at the end
    im = Image.new('L', (W * 2, H * 2), 10)
    d = ImageDraw.Draw(im)
    s = lambda *p: [(x * 2, y * 2) for x, y in p]
    vx, vy = 440, 205
    bx0, by0, bx1, by1 = 226, 22, 654, 306                        # the back wall
    d.rectangle(s((bx0, by0), (bx1, by1)), fill=34)
    d.polygon(s((0, -60), (bx0, by0), (bx0, by1), (0, 470)), fill=20)          # side walls
    d.polygon(s((W, -60), (bx1, by0), (bx1, by1), (W, 470)), fill=17)
    d.polygon(s((0, 470), (bx0, by1), (bx1, by1), (W, 470), (W, H), (0, H)), fill=26)      # floor
    d.polygon(s((0, 0), (bx0, by0), (bx1, by0), (W, 0)), fill=9)
    # beams along the ceiling, posts on the walls
    for t in (0.0, 0.34, 0.62, 0.84):
        y = by0 - 74 * (1 - t) ** 1.2 * 1.3
        x0, x1 = bx0 * t - 30 * (1 - t), bx1 + (W - bx1) * (1 - t) + 30 * (1 - t)
        k = 1 - t * 0.55
        d.rectangle(s((x0, y + 30), (x1, y + 30 + 13 * k)), fill=5)
        for side in (0, 1):
            x = bx0 * t if side == 0 else W - (W - bx1) * t
            yy = by1 + (470 - by1) * (1 - t)
            d.rectangle(s((x - 8 * k, 0), (x + 8 * k, yy)), fill=6)
    # lattice on the left wall, shelves with scrolls on the right
    for i in range(9):
        t = 0.1 + i * 0.095
        x = bx0 * t
        d.line(s((x, 70 + 20 * t), (x, 250 + 20 * (1 - t))), fill=40, width=3)
    for j in range(6):
        f = j / 5
        d.line(s((bx0 * 0.1, 66 + f * 196), (bx0 * 0.88, 84 + f * 168)), fill=38, width=3)
    for j in range(4):
        f = j / 3
        d.line(s((bx1 + 22, 92 + f * 150), (W, 58 + f * 236)), fill=44, width=5)
        for i in range(11):
            t = 0.06 + i * 0.085 + R.random() * 0.02
            x = bx1 + 22 + (W - bx1 - 22) * t
            y = (92 + f * 150) + ((58 + f * 236) - (92 + f * 150)) * t
            h = (9 + 11 * t) * (0.6 + 0.5 * R.random())
            d.ellipse(s((x, y - h), (x + h, y)), fill=int(24 + 44 * R.random()))
    # hanging scrolls either side of the gate, written on
    for x in (254, 590):
        d.rectangle(s((x, 62), (x + 38, 222)), fill=88)
        d.rectangle(s((x - 3, 56), (x + 41, 63)), fill=16)
        d.rectangle(s((x - 3, 221), (x + 41, 228)), fill=16)
        for k in range(5):
            cy = 82 + k * 28
            for _ in range(6):
                a = R.choice([0, math.pi / 2, 0.8, -0.8])
                l = 5 + R.random() * 8
                ox, oy = x + 19 + R.normal(0, 4), cy + R.normal(0, 5)
                d.line(s((ox - math.cos(a) * l, oy - math.sin(a) * l), (ox + math.cos(a) * l, oy + math.sin(a) * l)), fill=18, width=int(3 + 4 * R.random()))
    # the moon gate: a round of light in the wall, a dark rim round it
    gx, gy, gr = vx, 176, 118
    d.ellipse(s((gx - gr - 13, gy - gr - 13), (gx + gr + 13, gy + gr + 13)), fill=12)
    d.ellipse(s((gx - gr - 8, gy - gr - 8), (gx + gr + 8, gy + gr + 8)), fill=60)
    d.ellipse(s((gx - gr, gy - gr), (gx + gr, gy + gr)), fill=255)
    a = np.asarray(im.filter(ImageFilter.GaussianBlur(1.2)).resize((W, H), Image.LANCZOS), float) / 255

    # bamboo beyond it, against the light
    bam = Image.new('L', (W * 2, H * 2), 0)
    b = ImageDraw.Draw(bam)
    for x, lean, w in ((352, 10, 9), (372, -6, 6), (512, -14, 10), (536, 6, 6), (496, 4, 4)):
        b.line(s((x, 300), (x + lean, 40)), fill=200, width=w)
        for k in range(7):
            y = 290 - k * 38
            xx = x + lean * (300 - y) / 260
            b.line(s((xx - w * 0.5, y), (xx + w * 0.5, y)), fill=0, width=3)
            for _ in range(3):
                an = R.uniform(0.2, 1.0) * R.choice([1, -1]) + (math.pi if R.random() < 0.5 else 0)
                l = R.uniform(18, 34)
                ex, ey = xx + math.cos(an) * l, y - 12 + abs(math.sin(an)) * l
                mx, my = (xx + ex) / 2, (y - 12 + ey) / 2 - 3
                b.polygon(s((xx, y - 12), (mx - 1.5, my - 2.5), (ex, ey), (mx + 1.5, my + 2.5)), fill=170)
    yy, xx = np.mgrid[0:H, 0:W].astype(float)
    inside = np.clip((gr - np.hypot(xx - gx, yy - gy)) / 2, 0, 1)
    bm = np.asarray(bam.filter(ImageFilter.GaussianBlur(1.6)).resize((W, H), Image.LANCZOS), float) / 255
    a = a * (1 - bm * inside * 0.72)

    # light off the floor: the gate's own shape, drawn out towards us
    fy = np.clip((yy - 300) / 240, 0, 1)
    half = 96 + 330 * fy
    spill = np.clip(1 - np.abs(xx - gx) / half, 0, 1) ** 0.7 * (yy > 300) * (1 - fy) ** 1.5
    a = a + spill * 0.85
    boards = np.abs(((xx - gx) / (0.35 + 1.9 * np.clip((yy - 180) / 300, 0.05, 2)) / 46) % 1 - 0.5)
    a = np.where((yy > 306) & (boards > 0.47), a * 0.45, a)
    # and into the air about it
    rad = np.hypot((xx - gx), (yy - gy) * 1.05)
    a = a + 0.42 * np.exp(-np.clip(rad - gr, 0, None) / 62) * (rad > gr)
    for ang, wd, st in ((0.55, 0.05, 0.16), (0.95, 0.035, 0.12), (2.25, 0.06, 0.15), (2.7, 0.03, 0.1)):     # shafts
        th = np.arctan2(yy - gy, xx - gx)
        a = a + st * np.exp(-((th - ang) / wd) ** 2) * np.exp(-rad / 300) * (rad > gr)

    # dry brush: streaks that run with each surface
    def streak(length, seed, flat):
        n = np.random.default_rng(seed).random((H, W))
        im2 = Image.fromarray((n * 255).astype('uint8'))
        k = np.asarray(im2.resize((W, max(4, H // length)), Image.BOX).resize((W, H), Image.BICUBIC) if not flat else im2.resize((max(4, W // length), H), Image.BOX).resize((W, H), Image.BICUBIC), float) / 255
        return (k - k.mean()) / (k.std() + 1e-6)
    up, along = streak(46, 3, False), streak(60, 4, True)
    floor = yy > np.where(xx < bx0, 470 - (470 - by1) * xx / bx0, np.where(xx > bx1, by1 + (470 - by1) * (xx - bx1) / (W - bx1), by1))
    st = np.where(floor, along, up)
    st = np.clip(st, -1.8, 1.8) * (1 - 0.72 * inside)
    a = a * (1 + 0.15 * st) + 0.010 * st
    a = a * (0.72 + 0.55 * noise(W, H, 90, 60, 5))
    rough = streak(14, 8, True)
    edge = np.exp(-((rad - gr) / 5) ** 2)
    a = a - edge * np.clip(rough, 0, 2) * 0.25                     # (the light's edge, torn)

    # in front, on the floor: a low desk, books, a brush pot
    fr = Image.new('L', (W * 2, H * 2), 0)
    f = ImageDraw.Draw(fr)
    f.polygon(s((612, 300), (806, 306), (824, 326), (604, 318)), fill=255)
    for x in (622, 796):
        f.polygon(s((x, 316), (x + 13, 316), (x + 11, 372), (x + 2, 372)), fill=255)
    for k, (x, w) in enumerate(((636, 62), (640, 55), (634, 60), (643, 50))):
        f.rectangle(s((x, 292 - k * 9), (x + w, 299 - k * 9)), fill=255)
    f.rectangle(s((748, 274), (768, 303)), fill=255)
    for dx, t in ((-6, 236), (2, 228), (8, 240)):
        f.line(s((758, 276), (758 + dx, t)), fill=255, width=4)
    f.polygon(s((60, 330), (196, 322), (204, 334), (52, 346)), fill=255)
    for x in (66, 184):
        f.rectangle(s((x, 334), (x + 9, 384)), fill=255)
    f.ellipse(s((96, 300), (140, 330)), fill=255)
    m = np.asarray(fr.resize((W, H), Image.LANCZOS), float) / 255
    rim = np.clip(m - np.asarray(Image.fromarray((m * 255).astype('uint8')).transform((W, H), Image.AFFINE, (1, 0, 0, 0, 1, -2)), float) / 255, 0, 1)
    a = a * (1 - m * 0.93) + rim * 0.34 * np.exp(-np.abs(xx - gx) / 330)
    # lanterns, unlit, from the beams
    ln = Image.new('L', (W * 2, H * 2), 0)
    l = ImageDraw.Draw(ln)
    for x, y, k in ((168, 62, 1.25), (716, 50, 1.4), (236, 30, 0.8), (648, 28, 0.8)):
        l.line(s((x, 0), (x, y)), fill=255, width=3)
        l.ellipse(s((x - 20 * k, y), (x + 20 * k, y + 40 * k)), fill=255)
        l.rectangle(s((x - 9 * k, y - 3), (x + 9 * k, y + 2)), fill=255)
        for q in (-4, 0, 4):
            l.line(s((x + q * k, y + 40 * k), (x + q * k, y + 58 * k)), fill=255, width=2)
    lm = np.asarray(ln.resize((W, H), Image.LANCZOS), float) / 255
    lr = np.clip(lm - np.roll(lm, 2 * 1, axis=1), 0, 1) * (xx > gx) + np.clip(lm - np.roll(lm, -2, axis=1), 0, 1) * (xx < gx)
    a = a * (1 - lm * 0.86) + lr * 0.0 + np.roll(lr, 0) * 0.3

    a = np.clip(a, 0, 1) ** 1.12
    a = np.clip(a + R.normal(0, 0.012, a.shape), 0, 1)
    dark, mid, hi = np.array([6, 7, 7.]), np.array([116, 122, 108.]), np.array([250, 252, 244.])
    k = a[..., None]
    rgb = np.where(k < 0.5, dark + (mid - dark) * k * 2, mid + (hi - mid) * (k - 0.5) * 2)
    # (the lanterns' cloth is the one thing with any red left in it)
    rgb = rgb + lm[..., None] * np.array([34, 6, 4.])
    return save(Image.fromarray(np.clip(rgb, 0, 255).astype('uint8')).convert('RGBA'), 'scene')


def veil():
    yy, xx = np.mgrid[0:H, 0:W].astype(float)
    down = np.clip((yy - (PIC - 74)) / 92, 0, 1)
    down = down * down * (3 - 2 * down)
    edge = np.clip(np.maximum(np.abs(xx / W * 2 - 1) ** 7, (1 - yy / H) ** 14), 0, 1)
    al = np.maximum(down * 0.9, edge * 0.85)
    line = ((yy // 2) % 2 == 0)
    roll = 0.5 + 0.5 * np.sin(yy / 23 * math.pi * 2)
    base = np.stack([22 + 12 * roll * down, 22 + 11 * roll * down, 17 + 4 * roll * down], -1)
    al = np.clip(al + np.where(line, 0.07, 0), 0, 1)
    out = np.concatenate([base * np.where(line, 0.78, 1)[..., None], al[..., None] * 255], -1)
    return save(Image.fromarray(np.clip(out, 0, 255).astype('uint8'), 'RGBA'), 'veil')


def poly(d, pts, fill=None, line=None, w=1):
    p = [(x * SS, y * SS) for x, y in pts]
    if fill is not None:
        d.polygon(p, fill=fill)
    if line is not None:
        d.line(p + [p[0], p[1]], fill=line, width=int(w * SS), joint='curve')


def cut(x0, y0, x1, y1, c):
    return [(x0 + c, y0), (x1 - c, y0), (x1, y0 + c), (x1, y1 - c), (x1 - c, y1), (x0 + c, y1), (x0, y1 - c), (x0, y0 + c)]


def worn(im, seed, amount=0.3, chips=0.94):
    """Scuffed metal: darker and lighter in streaks, a few chips."""
    w, h = im.size
    a = np.asarray(im, float)
    n = noise(w, h, 40, 3, seed) * 0.6 + noise(w, h, 7, 5, seed + 1) * 0.4
    chip = noise(w, h, 5, 4, seed + 2) > chips
    a[..., :3] *= (1 - amount + amount * 2 * n)[..., None]
    a[..., :3] = np.where(chip[..., None], a[..., :3] * 0.5, a[..., :3])
    return Image.fromarray(np.clip(a, 0, 255).astype('uint8'), 'RGBA')


BZ, BZ_HI, BZ_DK, BLACK = (138, 92, 58, 255), (196, 146, 102, 255), (60, 38, 24, 255), (9, 8, 8, 255)
FW, FH, TOP = 936, 712, 92            # the whole frame; the screen's top-left corner in it is (28, TOP + 26)


def frame():
    im = Image.new('RGBA', (FW * SS, FH * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    y0, y1 = TOP, FH - 2
    # side bars
    for x in (18, FW - 28):
        poly(d, [(x, y0 + 20), (x + 10, y0 + 20), (x + 10, y1 - 20), (x, y1 - 20)], BLACK)
        q = x if x < 99 else x + 8
        poly(d, [(q, y0 + 30), (q + 2, y0 + 30), (q + 2, y1 - 30), (q, y1 - 30)], (84, 66, 50, 255))
    # the thin line round the screen itself
    poly(d, cut(24, y0 + 20, FW - 24, y1 - 20, 9), None, (74, 72, 66, 255), 2)
    # a rail at the top, and the same the other way up: a bar, and a cut corner hooked down at each end
    for flip in (False, True):
        f = (lambda y: y0 + y) if not flip else (lambda y: y1 - y)
        hook = [(10, f(0)), (FW - 10, f(0)), (FW, f(10)), (FW, f(28)), (FW - 10, f(38)), (FW - 17, f(38)), (FW - 17, f(22)), (FW - 24, f(15)), (24, f(15)), (17, f(22)), (17, f(38)), (10, f(38)), (0, f(28)), (0, f(10))]
        poly(d, hook, BZ_DK)
        poly(d, hook, None, BZ, 3)
        d.line([(12 * SS, f(2) * SS), ((FW - 12) * SS, f(2) * SS)], fill=BZ_HI, width=2 * SS)
        d.line([(24 * SS, f(9) * SS), ((FW - 24) * SS, f(9) * SS)], fill=BLACK, width=2 * SS)
        for x in (8, FW - 8):
            d.line([(x * SS, f(13) * SS), (x * SS, f(27) * SS)], fill=BZ_HI, width=2 * SS)
    # what it hangs by: a plate, half a cog, a ring
    cx = FW / 2
    poly(d, [(cx - 54, y0 - 6), (cx + 54, y0 - 6), (cx + 54, y0 + 7), (cx - 54, y0 + 7)], BZ_DK, BZ, 2)
    d.rectangle([(cx - 30) * SS, (y0 - 4) * SS, (cx + 30) * SS, (y0 + 4) * SS], fill=(190, 142, 76, 255))
    poly(d, [(cx - 36, y0 - 9), (cx - 24, y0 - 15), (cx + 24, y0 - 15), (cx + 36, y0 - 9)], BZ, BZ_HI, 1.5)
    for k in range(9):
        a = math.pi * (1 + k / 8)
        x, y = cx + math.cos(a) * 21, y0 - 20 + math.sin(a) * 18
        d.rectangle([(x - 3) * SS, (y - 3) * SS, (x + 3) * SS, (y + 3) * SS], fill=BZ)
    d.ellipse([(cx - 18) * SS, (y0 - 39) * SS, (cx + 18) * SS, (y0 - 5) * SS], fill=BZ)
    d.ellipse([(cx - 11) * SS, (y0 - 32) * SS, (cx + 11) * SS, (y0 - 11) * SS], fill=BLACK)
    d.ellipse([(cx - 7) * SS, (y0 - 28) * SS, (cx + 7) * SS, (y0 - 15) * SS], fill=BZ_HI)
    d.rectangle([(cx - 4) * SS, (y0 - 60) * SS, (cx + 4) * SS, (y0 - 38) * SS], fill=BZ)
    return save(worn(im.resize((FW, FH), Image.LANCZOS), 21), 'frame')


def chain():
    w, h = 32, 56
    im = Image.new('RGBA', (w * SS, h * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rectangle([13 * SS, 0, 19 * SS, 17 * SS], fill=BZ)
    d.rectangle([13 * SS, 41 * SS, 19 * SS, h * SS], fill=BZ)
    d.ellipse([3 * SS, 16 * SS, 29 * SS, 42 * SS], fill=BZ)
    d.ellipse([7.5 * SS, 20.5 * SS, 24.5 * SS, 37.5 * SS], fill=(0, 0, 0, 0))
    d.rectangle([14 * SS, 20 * SS, 18 * SS, 38 * SS], fill=BZ_HI)
    return save(worn(im.resize((w, h), Image.LANCZOS), 31), 'chain')


CW, CH = 720, 122


def choice(on):
    im = Image.new('RGBA', (CW * SS, CH * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    poly(d, cut(1, 1, CW - 1, CH - 1, 13), (40, 37, 35, 255))
    c = CREAM + (255,)
    # the light edge: along the top, down the left most of the way and the right half way (all round when it's pointed at)
    l, r = (CH - 14, CH - 14) if on else (84, 61)
    d.line([(3 * SS, l * SS), (3 * SS, 14 * SS), (14 * SS, 3 * SS), ((CW - 14) * SS, 3 * SS), ((CW - 3) * SS, 14 * SS), ((CW - 3) * SS, r * SS)], fill=c, width=5 * SS, joint='curve')
    if on:
        d.line([(3 * SS, l * SS), (14 * SS, (CH - 3) * SS), ((CW - 14) * SS, (CH - 3) * SS), ((CW - 3) * SS, r * SS)], fill=c, width=3 * SS, joint='curve')
    poly(d, cut(10, 10, CW - 10, CH - 10, 11), (74, 30, 26, 255) if on else (42, 19, 19, 255))
    poly(d, cut(10, 10, CW - 10, CH - 10, 11), None, (214, 186, 150, 255) if on else (134, 126, 116, 255), 3)
    a = np.asarray(im.resize((CW, CH), Image.LANCZOS), float)
    yy, xx = np.mgrid[0:CH, 0:CW]
    fill = (xx > 15) & (xx < CW - 15) & (yy > 14) & (yy < CH - 14)
    k = np.where((yy // 2) % 2 == 0, 0.84, 1.06) * (0.86 + 0.28 * noise(CW, CH, 200, 6, 41 + on))
    a[..., :3] = np.where(fill[..., None], a[..., :3] * k[..., None], a[..., :3] * (0.9 + 0.2 * noise(CW, CH, 30, 3, 44))[..., None])
    return save(Image.fromarray(np.clip(a, 0, 255).astype('uint8'), 'RGBA'), 'choice_on' if on else 'choice')


def strip():
    w, h = 280, 76
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    mid = 42 - (xx - 20) * 0.075                                  # (it climbs to the right)
    n = noise(w, h, 70, 2, 51)
    half = 22 + 5 * (n - 0.5) * 2 - 5 * np.clip((xx - 190) / 90, 0, 1)
    body = np.clip((half - np.abs(yy - mid)) / 1.5, 0, 1)
    fade = np.clip(xx / 46, 0, 1) * np.clip((w - xx) / 92, 0, 1)
    dry = np.clip((fade * 1.5 - 0.5 * n - 0.06) * 3, 0, 1)
    t = np.clip(1 - np.abs(xx - 96) / 150, 0, 1)
    lum = (0.72 + 0.5 * noise(w, h, 60, 2, 52)) * (0.9 + 0.2 * noise(w, h, 4, 3, 53))
    rgb = (np.array([58, 24, 16.]) + (np.array([184, 120, 70.]) - np.array([58, 24, 16.])) * t[..., None]) * lum[..., None]
    return save(Image.fromarray(np.concatenate([np.clip(rgb, 0, 255), (body * dry * 255)[..., None]], -1).astype('uint8'), 'RGBA'), 'strip')


def skip():
    w, h = 96, 42
    im = Image.new('RGBA', (w * SS, h * SS), CREAM + (255,))
    d = ImageDraw.Draw(im)
    for x in (60, 73):
        poly(d, [(x, 11), (x + 14, 21), (x, 31)], (22, 16, 12, 255))
    return save(worn(im.resize((w, h), Image.LANCZOS), 61, 0.06, 2), 'skip')


if __name__ == '__main__':
    sc, ve, fr, ch, c0, c1, st, sk = scene(), veil(), frame(), chain(), choice(False), choice(True), strip(), skip()
    p = Image.new('RGBA', (1920, 860), (0, 0, 0, 255))
    sc = Image.alpha_composite(sc, ve)
    p.alpha_composite(sc, (58 + 28, 50 + TOP + 26 - 1))
    p.alpha_composite(fr, (58, 50))
    p.alpha_composite(ch, (58 + FW // 2 - 16, 50 - 24 + 0))
    p.alpha_composite(st, (1010, 150))
    for i, c in enumerate((c0, c1, c0)):
        p.alpha_composite(c, (1032, 242 + 138 * i))
    p.alpha_composite(sk, (858, 430))
    os.makedirs(os.path.join(ROOT, 'run-tour', 'gifs'), exist_ok=True)
    p.convert('RGB').save(os.path.join(ROOT, 'run-tour', 'gifs', 'event_ui_preview.png'))
