"""
Der Fluchschütze's gear and drops, painted at 2x (no game art is used):
  item icons (32 px)       fell_bullet, fell_bullet_helmet, fell_bullet_coat, pendant_of_nostalgia, torn_bandolier,
                           spent_fell_cartridge, scorched_uniform_scrap, crimson_flame_wisp, torn_memory, gcorp_dog_tag
  models/armor/fell_bullet_layer_1.png   the coat (FellGearModels.Coat: 128x64 layout at 256x128)
  entity/fluchschutze/trinkets.png       the pendant and the bandolier (64x32 at 128x64)
  entity/fluchschutze/fell_heart.png     the Fell Bullet's chained flame heart (128 px)
  mob_effect/fell_bullet.png             the buff's icon
and the item models. Colours from his own sheet: dark olive khaki, black cloth, crimson.
Run: python tools/gen_fell_gear.py
"""
import json
import math
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
T = os.path.join(ROOT, 'textures')
R = random.Random(1222)


def h2(x, y, s=1):
    v = (x * 73856093 ^ y * 19349663 ^ s * 83492791) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return (v & 0xFFFF) / 65535.0


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def sh(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + ((c[3],) if len(c) > 3 else (255,))


KHAKI = (78, 72, 52, 255)
KHAKI_L = (104, 96, 70, 255)
KHAKI_D = (50, 46, 34, 255)
LEATHER = (82, 54, 32, 255)
LEATHER_D = (52, 34, 20, 255)
BRASS = (196, 160, 82, 255)
BRASS_L = (238, 210, 132, 255)
BRASS_D = (120, 92, 40, 255)
BLACK = (22, 20, 20, 255)
BLACK_L = (44, 40, 40, 255)
RED = (170, 24, 28, 255)
RED_L = (226, 54, 46, 255)
RED_D = (96, 12, 16, 255)
STEEL = (120, 124, 130, 255)
STEEL_D = (66, 70, 76, 255)
STEEL_L = (186, 190, 196, 255)


def camo(x, y):
    """His khaki: mottled olive, soft patches of lighter and darker cloth."""
    n = 0.5 * h2(x // 3, y // 3, 1) + 0.3 * h2(x // 7, y // 6, 2) + 0.2 * h2(x, y, 3)
    c = mix(KHAKI_D, KHAKI_L, n)
    return c


# ------------------------------------------------------------------ box-UV painting

def boxfaces(img, u, v, w, h, d, paint, px=2):
    """Paints a box-UV net at (u, v) for a w x h x d box: paint(face, x, y, fw, fh) -> colour or None, in image pixels.
    Faces: 'top', 'bottom', 'right' (-x side, first in the row), 'front', 'left', 'back'."""
    P = img.load()
    rects = {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
             'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}
    for f, (x0, y0, fw, fh) in rects.items():
        X0, Y0, FW, FH = int(round(x0 * px)), int(round(y0 * px)), max(1, int(round(fw * px))), max(1, int(round(fh * px)))
        for y in range(FH):
            for x in range(FW):
                c = paint(f, x, y, FW, FH)
                if c is not None and 0 <= X0 + x < img.width and 0 <= Y0 + y < img.height:
                    P[X0 + x, Y0 + y] = c


# ------------------------------------------------------------------ the suit (256x128): Yi Sang's greatcoat and scarf

COAT = (66, 44, 38, 255)
COAT_L = (94, 64, 54, 255)
COAT_D = (40, 26, 23, 255)
INK = (16, 12, 12, 255)
SHIRT = (26, 23, 25, 255)
TROUSER = (34, 28, 28, 255)
GLOVE = (18, 16, 18, 255)
SILVER = (176, 176, 184, 255)
WOOL = (28, 23, 24, 255)
WOOL_D = (13, 11, 12, 255)
WOOL_L = (46, 38, 40, 255)


def coatcloth(x, y, k=0):
    """His coat's brown: soft vertical folds, the odd pale scratch of wear."""
    fold = 0.5 + 0.5 * math.sin((x + 7 * h2(x // 5, 0, 30 + k)) * 0.55)
    c = mix(COAT_D, COAT_L, 0.25 + 0.45 * fold * (0.75 + 0.25 * h2(x // 2, y // 3, 31 + k)))
    if (x + 2 * y) % 41 == 0 and h2(x, y, 33) > 0.5:
        c = sh(COAT_L, 1.1)                                    # a scratch of wear
    return c


def ragged(x, depth, seed):
    """How far up from the bottom the torn hem reaches at column x."""
    return int(depth * (0.25 + 0.75 * h2(x // 2, seed, 34)) * (0.6 + 0.4 * (0.5 + 0.5 * math.sin(x * 0.9 + seed))))


def coat_sheet():
    img = Image.new('RGBA', (256, 128), (0, 0, 0, 0))

    def shirt(f, x, y, w, h):
        c = mix(SHIRT, (40, 36, 40, 255), h2(x // 2, y // 2, 35) * 0.5)
        if 15 <= y <= 17:                                      # the belt
            c = INK
            if f == 'front' and abs(x - w // 2) <= 2:
                c = SILVER if abs(x - w // 2) == 2 or y in (15, 17) else INK
        if f == 'front' and x == w // 2 and y < 15 and y % 5 == 2:
            c = (70, 66, 70, 255)                              # buttons
        return c

    boxfaces(img, 0, 0, 8, 12, 4, shirt)

    def coat(f, x, y, w, h):
        if f == 'top':
            return COAT_D
        mid = abs(x - (w - 1) / 2)
        if f == 'front' and mid < 3.2:
            return None                                        # open down the middle: the shirt shows
        c = coatcloth(x + (hash(f) & 63), y)
        if f == 'front' and abs(mid - 3.7) < 0.8:
            c = COAT_D                                         # the lapels' edge
        elif f == 'front' and mid < 6 and y < 10:
            c = sh(c, 1.08)                                    # the lapels catch the light
        if y <= 1:
            c = COAT_D                                         # the shoulder seam
        if f == 'back' and x == w // 2:
            c = COAT_D
        return c

    boxfaces(img, 24, 0, 8, 12, 4, coat)

    def collar(f, x, y, w, h):
        if f == 'front' and abs(x - (w - 1) / 2) < 3:
            return None                                        # it opens at the front
        c = coatcloth(x + 11, y + 3)
        if y == 0:
            c = COAT_L
        return c

    boxfaces(img, 48, 0, 9, 3, 6, collar)
    boxfaces(img, 78, 0, 1, 1.4, 0.6, lambda f, x, y, w, h: (210, 34, 40, 255) if (x + y) % 3 else (255, 90, 90, 255))

    def skirt(seed, vent=False):
        def paint(f, x, y, w, h):
            if f in ('top', 'bottom'):
                return COAT_D
            tear = ragged(x, 6, seed)
            if y >= h - tear:
                return None                                    # the torn hem
            if vent and f in ('front', 'back') and abs(x - (w - 1) / 2) < 1 and y > h * 0.45:
                return None                                    # the back vent
            c = coatcloth(x + seed * 13, y + 24, seed)
            if y >= h - tear - 2:
                c = COAT_D
            return c
        return paint

    boxfaces(img, 0, 16, 9, 11, 1, skirt(1, True))
    boxfaces(img, 20, 16, 2.6, 11, 1, skirt(2))
    boxfaces(img, 28, 16, 2.6, 11, 1, skirt(3))
    boxfaces(img, 36, 16, 1, 11, 5, skirt(4))
    boxfaces(img, 48, 16, 1, 11, 5, skirt(5))

    def sleeve(f, x, y, w, h):
        if y >= h - 7 or f == 'bottom':
            c = mix(GLOVE, (40, 36, 40, 255), h2(x, y, 36) * 0.4)   # the gloved hand
            if y == h - 7 and f != 'bottom':
                c = INK
            return c
        c = coatcloth(x + 40 + (hash(f) & 15), y)
        if f in ('front', 'back') and y in (h // 2 - 2, h // 2 - 1):
            c = COAT_D                                         # the elbow crease
        return c

    boxfaces(img, 64, 16, 4, 12, 4, sleeve)
    boxfaces(img, 80, 16, 4, 12, 4, sleeve)
    boxfaces(img, 96, 16, 3, 12, 4, sleeve)
    boxfaces(img, 110, 16, 3, 12, 4, sleeve)

    def cuff(f, x, y, w, h):
        if f in ('top', 'bottom') or y >= h - ragged(x, 3, 9):
            return None
        return mix(COAT_D, COAT, 0.4 + 0.3 * h2(x, y, 37))

    boxfaces(img, 64, 32, 4, 3, 4, cuff)
    boxfaces(img, 80, 32, 3, 3, 4, cuff)

    def wool(f, x, y, w, h):
        band = (y + x // 3) % 6
        c = mix(WOOL_D, WOOL_L, 0.35 + 0.3 * h2(x // 2, y, 38))
        if f in ('front', 'back', 'left', 'right') and y == 0:
            return (70, 60, 62, 255)                           # the fold's top edge, catching the light
        if band == 0:
            c = WOOL_D
        if band == 1:
            c = sh(c, 1.15)
        return c

    boxfaces(img, 0, 32, 9, 3.6, 9, wool)
    boxfaces(img, 36, 32, 7, 1.8, 7, wool)

    def tail(f, x, y, w, h):
        if y > h - 4 and (x % 2 == 0 or y > h - 2):
            return None if y > h - 2 or h2(x, y, 39) > 0.5 else WOOL_D   # the fringe
        return wool(f, x, y + 3, w, h)

    boxfaces(img, 96, 32, 2.5, 7, 0.8, tail)

    def trousers(f, x, y, w, h):
        if y >= h - 8 or f == 'bottom':
            c = mix(INK, (36, 32, 32, 255), h2(x, y, 40) * 0.5)      # the boots
            if y == h - 8:
                c = (48, 42, 40, 255)
            if f == 'front' and y in (h - 6, h - 4) and abs(x - w // 2) < 2:
                c = (60, 56, 52, 255)                          # laces
            return c
        c = mix(TROUSER, (48, 40, 38, 255), 0.3 * h2(x // 2, y // 3, 41))
        if f == 'front' and x == w // 2:
            c = sh(c, 0.82)                                    # the crease
        return c

    boxfaces(img, 0, 48, 4, 12, 4, trousers)
    boxfaces(img, 16, 48, 4, 12, 4, trousers)

    def strap(f, x, y, w, h):
        c = INK if y > 0 else (40, 36, 36, 255)
        if f == 'right' and abs(x - w // 2) <= 1:
            c = SILVER
        return c

    boxfaces(img, 32, 48, 4, 1.5, 4, strap)
    out = os.path.join(T, 'models', 'armor', 'fell_bullet_layer_1.png')
    os.makedirs(os.path.dirname(out), exist_ok=True)
    img.save(out)


# ------------------------------------------------------------------ his rifle (64x64 laid out, at 128)

WOOD = (72, 40, 30, 255)
WOOD_L = (98, 58, 42, 255)
WOOD_D = (44, 24, 18, 255)
GUN = (54, 54, 60, 255)
GUN_L = (100, 100, 108, 255)
GUN_D = (30, 30, 34, 255)


def rifle_sheet():
    img = Image.new('RGBA', (128, 128), (0, 0, 0, 0))

    def wood(f, x, y, w, h):
        grain = 0.5 + 0.5 * math.sin((y if f not in ('top', 'bottom') else x) * 0.45 + 3 * h2(x // 3, 0, 42))
        c = mix(WOOD_D, WOOD_L, 0.25 + 0.5 * grain * (0.7 + 0.3 * h2(x, y // 4, 43)))
        if x == 0 or x == w - 1:
            c = sh(c, 0.75)
        return c

    def gun(f, x, y, w, h):
        c = mix(GUN, GUN_L, 0.25 * h2(x, y, 44))
        if x == 0 or y == 0:
            c = GUN_L
        if x == w - 1 or y == h - 1:
            c = GUN_D
        return c

    def receiver(f, x, y, w, h):
        c = gun(f, x, y, w, h)
        if f in ('left', 'right') and 3 <= y < h - 3 and 2 <= x < w - 2:
            c = (118, 116, 120, 255) if (y // 3) % 2 == 0 else (92, 90, 96, 255)   # the pale plate on its side
        return c

    def suppressor(f, x, y, w, h):
        c = mix((36, 36, 40, 255), (66, 66, 72, 255), 0.3 + 0.2 * h2(x, y, 45))
        if y % 6 == 0:
            c = (24, 24, 28, 255)
        if x == 1:
            c = (80, 80, 88, 255)
        return c

    boxfaces(img, 0, 0, 3, 14, 5, wood)
    boxfaces(img, 16, 0, 3, 8, 3.5, wood)
    boxfaces(img, 29, 0, 3.2, 10, 4, receiver)
    boxfaces(img, 44, 0, 2.6, 5, 5, gun)
    boxfaces(img, 0, 19, 3, 26, 3.5, wood)
    boxfaces(img, 13, 19, 2.4, 18, 1.2, wood)
    boxfaces(img, 21, 19, 1.8, 14, 1.8, gun)
    boxfaces(img, 29, 19, 3, 12, 3, suppressor)
    boxfaces(img, 41, 19, 3.4, 1, 4, gun)
    boxfaces(img, 44, 26, 2, 2, 2, gun)
    boxfaces(img, 52, 26, 2, 2, 2, lambda f, x, y, w, h: GUN_D)
    boxfaces(img, 44, 32, 2, 2, 2, lambda f, x, y, w, h: GUN_L)
    boxfaces(img, 52, 32, 2, 2, 2, lambda f, x, y, w, h: (140, 140, 148, 255))
    boxfaces(img, 41, 34, 3.2, 1, 5.2, lambda f, x, y, w, h: INK)
    img.save(os.path.join(T, 'entity', 'fluchschutze', 'fell_rifle.png'))


# ------------------------------------------------------------------ the trinkets (128x64)

def trinkets_sheet():
    img = Image.new('RGBA', (128, 64), (0, 0, 0, 0))

    def chain(f, x, y, w, h):
        return BRASS_L if (x + y) % 2 == 0 else BRASS_D

    boxfaces(img, 0, 0, 0.4, 5.2, 0.4, chain)
    boxfaces(img, 0, 0, 5.2, 0.4, 0.4, chain)

    def locket(f, x, y, w, h):
        c = mix(BRASS, BRASS_L, 0.3 + 0.4 * (1 - y / max(1, h)))
        if f == 'front':
            cx, cy = (w - 1) / 2, (h - 1) / 2
            r = math.hypot((x - cx) / (w / 2), (y - cy) / (h / 2))
            if r > 0.9:
                c = BRASS_D                                    # its rim
            elif r < 0.42:
                c = RED_L if r < 0.2 else RED                  # the stone
            elif abs(r - 0.66) < 0.08:
                c = BRASS_D                                    # the engraved ring
            if x == int(w * 0.65) and y < h * 0.4:
                c = BRASS_D                                    # a crack across it
        return c

    boxfaces(img, 4, 0, 2.2, 2.6, 0.7, locket)
    boxfaces(img, 4, 6, 1.2, 0.6, 0.4, chain)

    def strap(f, x, y, w, h):
        c = mix(LEATHER, LEATHER_D, h2(x, y // 2, 22) * 0.6)
        if f in ('front', 'back') and (x == 0 or x == w - 1):
            c = LEATHER_D
        if f in ('front', 'back') and x in (1, w - 2) and y % 3 == 0:
            c = (150, 120, 80, 255)                            # the stitching
        return c

    boxfaces(img, 0, 10, 1.8, 14.8, 0.6, strap)
    boxfaces(img, 8, 10, 1.8, 14.8, 0.6, strap)

    def rnd(f, x, y, w, h):
        if f == 'top' or y < h * 0.3:
            return (190, 60, 50, 255)                          # the bullet's tip
        return BRASS_L if x == 0 else BRASS

    boxfaces(img, 16, 10, 0.9, 1.5, 0.45, rnd)

    def buckle(f, x, y, w, h):
        return BRASS_L if (x in (0, w - 1) or y in (0, h - 1)) else LEATHER_D

    boxfaces(img, 16, 14, 2.4, 1.4, 0.4, buckle)
    img.save(os.path.join(T, 'entity', 'fluchschutze', 'trinkets.png'))


# ------------------------------------------------------------------ the heart (128 px)

def heart():
    S = 4
    W = 128 * S
    img = Image.new('RGBA', (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    def P(x, y):
        return (x * S, y * S)

    # flames licking up off it, behind
    for i in range(16):
        a = -math.pi / 2 + (i - 7.5) * 0.17
        bx, by = 64 + math.cos(a) * 30, 62 + math.sin(a) * 34
        L = 22 + 18 * R.random()
        tip = (bx + math.cos(a) * L + R.uniform(-8, 8), by + math.sin(a) * L)
        sw = 6 + 4 * R.random()
        nx, ny = -math.sin(a), math.cos(a)
        col = [RED_D, RED, RED_L][i % 3]
        d.polygon([P(bx + nx * sw, by + ny * sw), P(*tip), P(bx - nx * sw, by - ny * sw)], fill=col[:3] + (255,))
    # the heart: two lobes and the point, its vessels standing up out of the top
    out = (16, 6, 8, 255)
    for (x, w, h) in ((50, 9, 22), (63, 8, 26), (75, 8, 18)):
        d.rounded_rectangle([P(x - w / 2, 22 - h + 22), P(x + w / 2, 46)], radius=3 * S, fill=out)
        d.rounded_rectangle([P(x - w / 2 + 1.5, 24 - h + 22), P(x + w / 2 - 1.5, 46)], radius=2 * S, fill=RED_D)
    body = [P(64, 108), P(30, 78), P(24, 58), P(32, 42), P(48, 38), P(64, 48), P(80, 38), P(96, 42), P(104, 58), P(98, 78)]
    d.polygon(body, fill=out)
    inner = [P(64, 102), P(34, 76), P(29, 59), P(35, 46), P(48, 43), P(64, 53), P(80, 43), P(93, 46), P(99, 59), P(94, 76)]
    d.polygon(inner, fill=RED)
    # shading: a darker right side, a highlight on the left lobe, the grooves of its vessels
    d.polygon([P(64, 102), P(94, 76), P(99, 59), P(93, 46), P(82, 48), P(72, 62), P(66, 84)], fill=RED_D)
    d.ellipse([P(36, 50), P(50, 66)], fill=RED_L)
    d.ellipse([P(39, 53), P(45, 59)], fill=(255, 120, 100, 255))
    d.line([P(64, 56), P(58, 74), P(62, 92)], fill=out, width=2 * S)
    d.line([P(80, 52), P(84, 70)], fill=(70, 8, 12, 255), width=S + 1)
    # the chain wound across it, and the locket hanging from it
    for k in range(9):
        cx, cy = 26 + k * 9.5, 84 - k * 5.6
        bb = [P(cx - 5, cy - 3), P(cx + 5, cy + 3)] if k % 2 == 0 else [P(cx - 3, cy - 4), P(cx + 3, cy + 4)]
        d.ellipse(bb, outline=(40, 40, 46, 255), width=3 * S)
        d.ellipse(bb, outline=STEEL[:3] + (255,), width=S + 1)
    for k in range(4):
        cy = 104 + k * 4.5
        d.ellipse([P(61.5, cy - 2.5), P(66.5, cy + 2.5)], outline=STEEL_L[:3] + (255,), width=S)
    d.ellipse([P(56, 120), P(72, 127)], fill=BRASS_D)
    d.ellipse([P(57.5, 121), P(70.5, 126)], fill=BRASS)
    img = img.resize((128, 128), Image.LANCZOS)
    img.save(os.path.join(T, 'entity', 'fluchschutze', 'fell_heart.png'))


# ------------------------------------------------------------------ icons (32 px, painted at 4x then reduced crisp)

def icon(name, draw_fn):
    S = 4
    big = Image.new('RGBA', (32 * S, 32 * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    draw_fn(d, lambda x, y: (x * S, y * S), S)
    small = big.resize((32, 32), Image.NEAREST)
    # a dark outline round the shape, as the vanilla icons have
    px = small.load()
    out = small.copy()
    op = out.load()
    for y in range(32):
        for x in range(32):
            if px[x, y][3] == 0 and any(0 <= x + dx < 32 and 0 <= y + dy < 32 and px[x + dx, y + dy][3] > 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                op[x, y] = (18, 12, 10, 255)
    out.save(os.path.join(T, 'item', name + '.png'))


def flame(d, P, cx, by, h, w, cols):
    for k, c in enumerate(cols):
        f = 1 - k * 0.28
        pts = [P(cx - w * f, by), P(cx - w * f * 0.9, by - h * f * 0.45), P(cx - w * f * 0.35, by - h * f * 0.7),
               P(cx - w * f * 0.1, by - h * f), P(cx + w * f * 0.3, by - h * f * 0.62), P(cx + w * f * 0.55, by - h * f * 0.82),
               P(cx + w * f * 0.85, by - h * f * 0.4), P(cx + w * f, by)]
        d.polygon(pts, fill=c[:3] + (255,))


def rifle_icon(d, P, S):
    # his rifle corner to corner: the butt, the wrist, the receiver and its box magazine, the long fore-end, the suppressor
    d.polygon([P(1, 29), P(3, 31), P(10, 24), P(7, 21)], fill=(88, 48, 34, 255))
    d.polygon([P(2, 28.5), P(3, 29.5), P(9, 23.5), P(8, 22.5)], fill=(118, 70, 48, 255))
    d.line([P(8, 22), P(24, 6)], fill=(88, 48, 34, 255), width=3 * S)
    d.line([P(9, 21), P(23, 7)], fill=(118, 70, 48, 255), width=S)
    d.line([P(9, 22), P(13, 18)], fill=(80, 80, 88, 255), width=3 * S)
    d.polygon([P(11, 21), P(14, 18), P(16, 21), P(13, 24)], fill=(54, 54, 60, 255))
    d.line([P(23, 7), P(27, 3)], fill=(54, 54, 60, 255), width=2 * S)
    d.line([P(26, 4), P(30.5, -0.5)], fill=(36, 36, 40, 255), width=3 * S)
    d.line([P(12, 17), P(14, 15)], fill=(140, 140, 148, 255), width=S)


def helmet_icon(d, P, S):
    # his scarf: dark wool wound in a loop, its two ends hanging, the fringe
    d.ellipse([P(4, 5), P(28, 21)], fill=(25, 18, 17, 255))
    d.ellipse([P(9, 9), P(23, 17)], fill=(0, 0, 0, 0))
    for k in range(5):
        d.arc([P(4 + k * 0.5, 5 + k * 0.6), P(28 - k * 0.5, 21 - k * 0.6)], 200, 340, fill=(60, 44, 40, 255) if k % 2 else (40, 30, 28, 255), width=S)
    d.polygon([P(16, 17), P(21, 17), P(22, 28), P(17, 29)], fill=(40, 30, 28, 255))
    d.polygon([P(11, 17), P(16, 17), P(14, 27), P(9, 26)], fill=(32, 24, 22, 255))
    for x in (17.5, 19, 20.5):
        d.line([P(x, 28.5), P(x, 30.5)], fill=(40, 30, 28, 255), width=S)
    d.line([P(12, 20), P(19, 20)], fill=(60, 44, 40, 255), width=S)


def coat_icon(d, P, S):
    # his greatcoat: long and brown, the collar up, open over the black shirt and belt, the red pendant, torn at the hem
    d.polygon([P(8, 4), P(24, 4), P(28, 12), P(26, 14), P(25, 31), P(21, 29), P(18, 31), P(14, 29), P(11, 31), P(7, 29), P(6, 14), P(4, 12)], fill=(66, 44, 38, 255))
    d.polygon([P(13, 4), P(19, 4), P(18.5, 29), P(13.5, 29)], fill=(26, 23, 25, 255))
    d.line([P(13, 5), P(14, 29)], fill=(40, 26, 23, 255), width=S)
    d.line([P(19, 5), P(18, 29)], fill=(40, 26, 23, 255), width=S)
    d.polygon([P(9, 2), P(13, 4), P(12, 8), P(8, 6)], fill=(94, 64, 54, 255))
    d.polygon([P(23, 2), P(19, 4), P(20, 8), P(24, 6)], fill=(94, 64, 54, 255))
    d.rectangle([P(13.5, 15), P(18.5, 16.5)], fill=(16, 12, 12, 255))
    d.rectangle([P(15.3, 15), P(16.7, 16.5)], fill=(176, 176, 184, 255))
    d.rectangle([P(20, 9), P(21.5, 11)], fill=(210, 34, 40, 255))
    d.line([P(7, 14), P(9, 28)], fill=(40, 26, 23, 255), width=S)
    d.line([P(25, 14), P(23, 28)], fill=(40, 26, 23, 255), width=S)


def pendant_icon(d, P, S):
    for k in range(9):
        a = math.pi * (0.15 + 0.7 * k / 8)
        x, y = 16 + math.cos(a) * 11, 4 + math.sin(a) * 9
        d.ellipse([P(x - 1, y - 1), P(x + 1, y + 1)], fill=BRASS_L if k % 2 else BRASS_D)
    d.ellipse([P(9, 13), P(23, 29)], fill=BRASS_D)
    d.ellipse([P(10, 14), P(22, 28)], fill=BRASS)
    d.ellipse([P(12, 16), P(20, 26)], fill=BRASS_L)
    d.ellipse([P(13.5, 18), P(18.5, 24)], fill=RED)
    d.ellipse([P(14.5, 19), P(16.5, 21)], fill=RED_L)
    d.line([P(19, 14), P(17, 19)], fill=BRASS_D, width=S)


def bandolier_icon(d, P, S):
    # a strap hanging in a U, its loops of rounds along it (one empty), the buckle at the bottom
    d.arc([P(1, -6), P(31, 28)], 20, 160, fill=LEATHER_D, width=7 * S)
    d.arc([P(2, -5), P(30, 27)], 20, 160, fill=LEATHER, width=5 * S)
    for k in range(7):
        a = math.radians(32 + k * 19.3)
        x, y = 16 + math.cos(a) * 13.5, 11 + math.sin(a) * 15.5
        if k == 2:
            d.ellipse([P(x - 1, y - 1), P(x + 1, y + 1)], fill=LEATHER_D)
            continue
        d.rectangle([P(x - 1.2, y - 3), P(x + 1.2, y + 1.5)], fill=BRASS)
        d.rectangle([P(x - 1.2, y - 4.2), P(x + 1.2, y - 3)], fill=(190, 60, 50, 255))
    d.rectangle([P(12.5, 24), P(19.5, 29)], fill=BRASS_D)
    d.rectangle([P(14, 25.5), P(18, 27.5)], fill=LEATHER_D)


def cartridge_icon(d, P, S):
    for ox, oy, ang in ((0, 0, -0.7), (6, 7, -0.9)):
        cx, cy = 13 + ox, 16 + oy
        ux, uy = math.cos(ang), math.sin(ang)
        nx, ny = -uy, ux
        L, w = 10, 2.6
        body = [P(cx - ux * L + nx * w, cy - uy * L + ny * w), P(cx + ux * L * 0.5 + nx * w, cy + uy * L * 0.5 + ny * w),
                P(cx + ux * L + nx * w * 0.55, cy + uy * L + ny * w * 0.55), P(cx + ux * L - nx * w * 0.55, cy + uy * L - ny * w * 0.55),
                P(cx + ux * L * 0.5 - nx * w, cy + uy * L * 0.5 - ny * w), P(cx - ux * L - nx * w, cy - uy * L - ny * w)]
        d.polygon(body, fill=BRASS)
        d.line([P(cx - ux * L + nx * w * 0.4, cy - uy * L + ny * w * 0.4), P(cx + ux * L * 0.5 + nx * w * 0.4, cy + uy * L * 0.5 + ny * w * 0.4)], fill=BRASS_L, width=S)
        d.ellipse([P(cx + ux * L - 1.5, cy + uy * L - 1.5), P(cx + ux * L + 1.5, cy + uy * L + 1.5)], fill=(30, 22, 18, 255))
        d.line([P(cx - ux * L + nx * w, cy - uy * L + ny * w), P(cx - ux * L - nx * w, cy - uy * L - ny * w)], fill=BRASS_D, width=S * 2)


def scrap_icon(d, P, S):
    pts = [P(4, 8), P(11, 4), P(16, 7), P(24, 3), P(29, 10), P(26, 16), P(30, 24), P(22, 29), P(15, 25), P(8, 29), P(3, 21), P(6, 15)]
    d.polygon(pts, fill=(36, 22, 14, 255))
    inner = [P(6, 9), P(11, 6), P(16, 9), P(23, 5.5), P(27, 10.5), P(24, 16), P(27.5, 23), P(21.5, 27), P(15, 23), P(9, 27), P(5.5, 20.5), P(8, 15)]
    d.polygon(inner, fill=KHAKI)
    d.polygon([P(11, 11), P(20, 9), P(22, 17), P(14, 20)], fill=KHAKI_L)
    d.line([P(9, 14), P(24, 12)], fill=KHAKI_D, width=S)
    d.line([P(10, 22), P(22, 20)], fill=KHAKI_D, width=S)
    for x, y in ((6, 9), (24, 6), (27, 23), (9, 26)):
        d.ellipse([P(x - 1.5, y - 1.5), P(x + 1.5, y + 1.5)], fill=(230, 110, 40, 255))
    d.rectangle([P(17, 13), P(18, 14)], fill=BRASS)


def wisp_icon(d, P, S):
    flame(d, P, 16, 30, 27, 9, [RED_D, RED, RED_L, (255, 190, 110, 255)])
    d.ellipse([P(13, 22), P(19, 28)], fill=(255, 236, 200, 255))
    for x, y in ((7, 9), (25, 6), (23, 14)):
        d.rectangle([P(x, y), P(x + 1, y + 1)], fill=(255, 120, 80, 255))


def memory_icon(d, P, S):
    d.polygon([P(5, 4), P(26, 3), P(28, 28), P(6, 29)], fill=(232, 220, 190, 255))
    d.polygon([P(7, 6), P(24.5, 5.5), P(26, 22), P(8, 23)], fill=(150, 126, 92, 255))
    # a face you almost remember: a soft silhouette in the old photograph
    d.ellipse([P(13, 8), P(20, 15)], fill=(92, 72, 52, 255))
    d.polygon([P(10, 23), P(12, 16), P(21, 16), P(24, 22)], fill=(92, 72, 52, 255))
    # torn away across one corner, the edge burning
    d.polygon([P(15, 30), P(18, 22), P(22, 19), P(25, 13), P(30, 9), P(31, 31)], fill=(0, 0, 0, 0))
    d.line([P(15, 30), P(18, 22), P(22, 19), P(25, 13), P(28.5, 9.5)], fill=RED_L, width=S + 2)
    d.line([P(16, 29), P(19, 22.5), P(22.5, 19.5), P(25.5, 13.5)], fill=(255, 190, 110, 255), width=S)


def tag_icon(d, P, S):
    for k in range(7):
        x, y = 4 + k * 2.2, 3 + k * 1.6
        d.ellipse([P(x - 1, y - 1), P(x + 1, y + 1)], fill=STEEL_L if k % 2 else STEEL_D)
    d.rounded_rectangle([P(10, 8), P(28, 22)], radius=4 * S, fill=STEEL_D)
    d.rounded_rectangle([P(11, 9), P(27, 21)], radius=3 * S, fill=STEEL)
    d.ellipse([P(12, 11), P(15, 14)], fill=(30, 30, 34, 255))
    for y in (14, 17):
        d.line([P(17, y), P(25, y)], fill=STEEL_D, width=S)
    d.line([P(14, 19), P(22, 19)], fill=STEEL_D, width=S)
    d.line([P(20, 9), P(26, 20)], fill=STEEL_L, width=S)
    d.rounded_rectangle([P(6, 16), P(22, 29)], radius=3 * S, fill=STEEL_D)
    d.rounded_rectangle([P(7, 17), P(21, 28)], radius=2 * S, fill=(150, 152, 158, 255))
    d.line([P(10, 21), P(18, 21)], fill=STEEL_D, width=S)
    d.line([P(10, 24), P(16, 24)], fill=STEEL_D, width=S)


def effect_icon():
    S = 4
    big = Image.new('RGBA', (18 * S, 18 * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    P = lambda x, y: (x * S, y * S)
    flame(d, P, 9, 17, 15, 6, [RED_D, RED, RED_L])
    d.polygon([P(7, 4), P(11, 4), P(11, 12), P(7, 12)], fill=BRASS[:3] + (255,))
    d.polygon([P(7, 4), P(9, 1), P(11, 4)], fill=(200, 70, 60, 255))
    big.resize((18, 18), Image.NEAREST).save(os.path.join(T, 'mob_effect', 'fell_bullet.png'))
    # Designated Execution: a red sight
    big = Image.new('RGBA', (18 * S, 18 * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    d.ellipse([P(2, 2), P(16, 16)], outline=(200, 30, 36, 255), width=2 * S)
    for a, b in (((9, 0.5), (9, 6)), ((9, 12), (9, 17.5)), ((0.5, 9), (6, 9)), ((12, 9), (17.5, 9))):
        d.line([P(*a), P(*b)], fill=(230, 60, 50, 255), width=2 * S)
    d.ellipse([P(7.5, 7.5), P(10.5, 10.5)], fill=(255, 220, 200, 255))
    big.resize((18, 18), Image.NEAREST).save(os.path.join(T, 'mob_effect', 'designated_execution.png'))


def models():
    def dump(path, obj):
        p = os.path.join(ROOT, path)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, 'w', encoding='utf8') as f:
            json.dump(obj, f, indent=2)
            f.write('\n')
    for n in ('fell_bullet_helmet', 'fell_bullet_coat', 'pendant_of_nostalgia', 'torn_bandolier', 'spent_fell_cartridge',
              'scorched_uniform_scrap', 'crimson_flame_wisp', 'torn_memory', 'gcorp_dog_tag'):
        dump(f'models/item/{n}.json', {"parent": "minecraft:item/generated", "textures": {"layer0": f"projectminecraft:item/{n}"}})
    # the rifle: drawn in 3D (FellGearClient.RifleItem) with Magic Bullet's placings; a flat icon in the inventory
    with open(os.path.join(ROOT, 'models', 'item', 'magic_bullet_3d.json'), encoding='utf8') as f:
        three = json.load(f)
    dump('models/item/fell_bullet_3d.json', three)
    dump('models/item/fell_bullet.json', {"loader": "neoforge:separate_transforms", "base": {"parent": "projectminecraft:item/fell_bullet_3d"},
                                          "perspectives": {"gui": {"parent": "minecraft:item/generated", "textures": {"layer0": "projectminecraft:item/fell_bullet"}}}})


coat_sheet()
rifle_sheet()
trinkets_sheet()
heart()
for n, fn in (('fell_bullet', rifle_icon), ('fell_bullet_helmet', helmet_icon), ('fell_bullet_coat', coat_icon), ('pendant_of_nostalgia', pendant_icon),
              ('torn_bandolier', bandolier_icon), ('spent_fell_cartridge', cartridge_icon), ('scorched_uniform_scrap', scrap_icon),
              ('crimson_flame_wisp', wisp_icon), ('torn_memory', memory_icon), ('gcorp_dog_tag', tag_icon)):
    icon(n, fn)
effect_icon()
models()
print('ok')
