"""The Middle (1.5), painted here after the Limbus sprites and art in _ref/ricardo (reference only, all painted here):

  ricardo       Big Brother Ricardo: hot pink swept-back spikes over a dark undercut, gold-rimmed purple sunglasses, black
                stripe tattoos on his face, a bare chest under one big blackwork piece, gold chains round his neck, both
                forearms and both shins, a gold belt with the Book of Vengeance hung off it on a chain, white trousers,
                purple leopard shoes; the purple leopard fur coat worn as a cape off the shoulders, a big black spiky feather
                collar, its hem ragged black fur.
  sibling_a     a Little Brother: black slicked hair, an open purple palm-print shirt over a tattooed chest, a gold neck
                chain, gold rings and an earring, white ripped trousers, purple shoes, a lump of chain round his left forearm.
  sibling_b     a Little Brother: a buzz cut with a shaved line, a big tattoo down his left cheek, a purple palm-print tank
                top, his right arm sleeved in tattoos, chain round his left upper arm and forearm, black shoes.
  middle_gear   what the Middle Big Brother Identity wears over the player's own skin (parts only): the coat cape, the collar,
                the fur over the shoulders, sunglasses (worn, or pushed up on the head), the Book on the belt.
  middle_chains the chain stages anyone can wrap (parts on the player's own arms and legs): forearms, upper arms (the Big
                Brother's cap), and with the Identity the shins and a drape round the neck.
  tattoo_*      the tattoo tree's nodes, each a skin-layout overlay (and a _glow copy for when they burn purple).
  items         gold_chain_link, enhancement_ink, hair_coupon, book_of_vengeance, middle_thread, middle_card, middle_knuckles.

Each figure is a PlayerModel (wide arms) skin, declared 64x64 and painted at 128x128 (two pixels a unit), plus parts on their
own 128x128 sheet as a JSON spec (models/entity/<name>_parts.json, Java model space, y down, each part on a PlayerModel part).
Run from the project folder: python tools/gen_middle.py [--preview]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_heathcliff as gh  # noqa: E402  (Sheet, box layout, bbmodel writer)

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
TEX = os.path.join(A, 'textures', 'entity', 'middle')
K = gh.K
Sheet, hexc, sh, mix, noise = gh.Sheet, gh.hexc, gh.sh, gh.mix, gh.noise

# ------------------------------------------------------------------------------------------------- palettes
R_SKIN, R_SKIN_D, R_SKIN_DD, R_SKIN_L = hexc(0xC29A88), hexc(0xA47E70), hexc(0x7E5E54), hexc(0xD6B2A0)
M_SKIN, M_SKIN_D, M_SKIN_DD, M_SKIN_L = hexc(0x9C6A4E), hexc(0x80543C), hexc(0x5E3C2A), hexc(0xB07E60)
INK, INK_L = hexc(0x1C1020), hexc(0x3A2440)
GLOW, GLOW_L = hexc(0xB040FF), hexc(0xE8A8FF)
PINK, PINK_D, PINK_DD, PINK_L = hexc(0xE8338A), hexc(0xB81E66), hexc(0x7A1044), hexc(0xFF7AB8)
UNDER, UNDER_D = hexc(0x3E3440), hexc(0x2A222C)
BLACKH, BLACKH_D, BLACKH_L = hexc(0x1E1A20), hexc(0x121014), hexc(0x38323C)
GOLD, GOLD_L, GOLD_LL, GOLD_D, GOLD_DD = hexc(0xE0AE3E), hexc(0xF6D26E), hexc(0xFFF0B0), hexc(0xA8741E), hexc(0x5A3A10)
LEO, LEO_L, LEO_D, LEO_DD, LEO_SPOT = hexc(0x8A2FA8), hexc(0xA64CC4), hexc(0x66208A), hexc(0x44145E), hexc(0x2A0C3A)
FEATH, FEATH_D, FEATH_L, FEATH_S = hexc(0x16111A), hexc(0x0C080E), hexc(0x2E2236), hexc(0x52386A)
WHITE, WHITE_D, WHITE_DD, WHITE_L = hexc(0xE8E6DC), hexc(0xC6C4B8), hexc(0x9E9C92), hexc(0xF8F7F0)
PALM, PALM_D, PALM_L = hexc(0x6A2A86), hexc(0x4C1C62), hexc(0x8A3CA8)
LEAF, LEAF_D = hexc(0xECE8F2), hexc(0xBEB6CC)
SHOE_K, SHOE_KL = hexc(0x18161A), hexc(0x2E2A32)
LENS, LENS_L, LENS_G = hexc(0x2E0840), hexc(0x9A1CC8), hexc(0xFF8AF0)
EYE_R = hexc(0xE02838)
BOOK, BOOK_L, BOOK_D, BOOK_V = hexc(0x5A2470), hexc(0x8A48A0), hexc(0x341040), hexc(0xC898D8)
PAGE, PAGE_D = hexc(0xEDE2C6), hexc(0xC2B496)


def gold_px(x, y, W, H):
    """Plain polished gold: lit at the top, darker below."""
    t = y / max(1, H - 1)
    return GOLD_L if t < 0.3 else (GOLD if t < 0.75 else GOLD_D)


# ------------------------------------------------------------------------------------------------- materials
def leopard(x, y, seed):
    """Purple leopard fur: jittered rosettes (a dark broken ring, a darker middle) on short soft fur."""
    best, bd = None, 99.0
    cx0, cy0 = x // 8, y // 8
    for cx in (cx0 - 1, cx0, cx0 + 1):
        for cy in (cy0 - 1, cy0, cy0 + 1):
            if noise(cx, cy, seed + 11) < 0.25:
                continue                                # not every cell has a rosette
            px = cx * 8 + 2 + noise(cx, cy, seed) * 4
            py = cy * 8 + 2 + noise(cx, cy, seed + 9) * 4
            d = math.hypot((x - px) * 0.85, y - py)
            if d < bd:
                bd, best = d, (cx, cy, px, py)
    if best:
        cx, cy, px, py = best
        ang = math.atan2(y - py, x - px)
        if 1.5 < bd < 2.5 and math.sin(ang * 3 + noise(cx, cy, seed + 3) * 6) > -0.2:
            return LEO_SPOT
        if bd < 1.2:
            return LEO_D
    t = noise(x, y // 2, seed + 5)
    c = LEO_L if t > 0.82 else (LEO_D if t < 0.18 else LEO)
    return c


def chain_wrap(x, y, seed=0):
    """Thick gold chain wound round and round: rows of links 4 px tall, flat ovals and side-on bars by turns, the flat ones
    hollow (see-through), each row offset so the wraps run on a slant."""
    row, ly = y // 4, y % 4
    lx = (x + row * 3 + seed) % 6
    if row % 2 == 0:
        if lx in (2, 3) and ly in (1, 2):
            return None
        if ly == 0 or lx == 0:
            return GOLD_LL if (lx == 1 and ly == 0) else GOLD_L
        if ly == 3 or lx == 5:
            return GOLD_D if lx != 5 or ly != 3 else GOLD_DD
        return GOLD
    if ly in (0, 3):
        return GOLD_DD if lx in (0, 5) else (GOLD_D if ly == 3 else GOLD)
    return GOLD_L if ly == 1 and lx not in (0, 5) else (GOLD_DD if lx in (0, 5) else GOLD)


def chain_line(x, y, pts, width=1.4):
    """A chain of links following a polyline (list of (x, y)), or None."""
    acc = 0.0
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        dx, dy = x1 - x0, y1 - y0
        L = math.hypot(dx, dy) or 1
        t = ((x - x0) * dx + (y - y0) * dy) / (L * L)
        if 0 <= t <= 1:
            d = abs((x - x0) * dy - (y - y0) * dx) / L
            if d <= width:
                link = int((acc + t * L) / 2.0)
                if link % 2 == 0:
                    return GOLD_D if d > width - 0.6 else (GOLD_LL if (int((acc + t * L) * 2) % 4 == 0) else GOLD_L)
                return GOLD_DD if d < 0.5 else GOLD
        acc += L
    return None


def feathers(x, y, W, H, seed, up=True):
    """Black feather spikes: a solid base and sharp spikes cut out of the top (or the bottom), purple sheen on some."""
    col = x
    period = 4 if W >= 16 else 3
    k = col % period
    amp = int(H * 0.62)
    tip = amp * (1 - abs(k - (period - 1) / 2) / ((period + 1) / 2))
    tip = int(tip * (0.6 + 0.4 * noise(col // period, 0, seed)))
    edge = (H - 1 - y) if not up else y
    if edge < amp - tip:
        return None
    c = FEATH if (col // period) % 3 else FEATH_L
    if k == period // 2 and noise(col // period, 1, seed) > 0.5:
        c = FEATH_S
    if noise(x, y, seed + 2) > 0.92:
        c = FEATH_D
    return c


def palm(x, y, seed):
    """Purple palm-print: pale fronds on a purple ground (one frond a cell, each at its own angle, leaflets along it)."""
    cx, cy = x // 9, y // 9
    best = None
    for ox in (-1, 0, 1):
        for oy in (-1, 0, 1):
            gx, gy = cx + ox, cy + oy
            px = gx * 9 + 2 + noise(gx, gy, seed) * 5
            py = gy * 9 + 2 + noise(gx, gy, seed + 4) * 5
            a = noise(gx, gy, seed + 8) * math.pi * 2
            u = (x - px) * math.cos(a) + (y - py) * math.sin(a)
            v = -(x - px) * math.sin(a) + (y - py) * math.cos(a)
            if -4.5 < u < 4.5:
                half = 1.7 * (1 - abs(u) / 4.5) + 0.2
                if abs(v) < half and (abs(v) < 0.5 or int(u * 1.3 + 9) % 2 == 0):
                    best = LEAF if v < 0 else LEAF_D
    if best:
        return best
    t = noise(x, y, seed + 2)
    return PALM_L if t > 0.9 else (PALM_D if t < 0.12 else PALM)


def trousers(x, y, W, seed, rips=False):
    k = min(x, W - 1 - x)
    c = WHITE_D if k == 0 else WHITE
    fold = math.sin(y * 0.7 + x * 0.3 + seed)
    if fold > 0.8:
        c = WHITE_L
    elif fold < -0.85:
        c = WHITE_D
    if rips and noise(x // 3, y // 2, seed) > 0.965 and x % 3 == 1:
        c = INK if noise(x, y, seed + 1) > 0.3 else WHITE_DD
    return c


def tattoo_band(x, y, seed):
    """Blackwork on an arm: tribal hooks and bands."""
    v = math.sin((x * 0.8 + y * 0.55) * 1.1 + seed)                    # slanted bands ...
    w = 0.5 + 0.5 * math.sin(y * 0.33 + x * 0.12 + seed * 2)          # ... swelling and thinning along the arm
    hook = math.sin(x * 1.7 - y * 0.4 + seed * 3) > 0.92 and v > 0.2  # a barb off a band now and then
    return v > 1 - 0.6 * w or hook


# ===================================================================================================== Ricardo
R_FACE = [
    "PPPPPPPPPPPPPPPP",
    "PPpPPPLPPPpPPPLP",
    "UPPPPPPPPPPPPPPU",
    "UsSSSPSSSSPSSSsU",
    "USSSSSSSSSSSSSSU",
    "USSSSSSSSSSSSSSU",
    "UTBBBSSSSSSBBBTU",
    "UTSRRSSSSSSRRSTU",
    "USTSSSSSSSSSSTSU",
    "UTSSSSSNNSSSSSTU",
    "STTSSSSSSSSSSTTS",
    "sSTSSSSSSSSSSTSs",
    "sSSTSMMMMMMSTSSs",
    "sSSSSWWWWWWSSSSs",
    "sSSSSSMMMMSSSSSs",
    "ssSSSSSSSSSSSSss",
]
R_PAL = {'P': PINK, 'p': PINK_D, 'L': PINK_L, 'U': UNDER, 'S': R_SKIN, 's': R_SKIN_D, 'T': INK, 'B': PINK_DD, 'R': EYE_R,
         'N': R_SKIN_D, 'M': hexc(0x3A1418), 'W': hexc(0xF2EEE6)}


def pink_strands(x, y, seed):
    t = noise(x // 2, y // 3, seed)
    c = PINK_D if t < 0.28 else (PINK_L if t > 0.86 else PINK)
    if x % 2 and noise(x, y, seed + 1) > 0.7:
        c = mix(c, PINK_DD, 0.5)
    return c


def undercut(x, y, seed):
    return UNDER_D if noise(x, y, seed) > 0.6 else UNDER


def r_head(f, x, y, W, H):
    if f == 'front':
        c = R_PAL[R_FACE[y][x]]
        if R_FACE[y][x] in 'Pp':
            return pink_strands(x, y, 3) if R_FACE[y][x] == 'P' else PINK_D
        return c
    if f == 'top':
        return pink_strands(x, y, 1)
    if f == 'bottom':
        return R_SKIN_D
    if f == 'back':
        return pink_strands(x, y, 2) if y < 7 else undercut(x, y, 4)
    # the sides: the undercut, an ear at the front, a stripe tattoo by the temple
    edge = x if f == 'left' else W - 1 - x
    if y < 3:
        return pink_strands(x, y, 5)
    if edge < 3 and 7 <= y <= 11:
        return R_SKIN_D if edge == 0 else R_SKIN
    if 3 <= edge <= 4 and 8 <= y <= 13:
        return INK
    return undercut(x, y, 6)


def r_hat(f, x, y, W, H):
    if f == 'front':
        return pink_strands(x, y, 13) if y < 2 or (y == 2 and noise(x, 2, 14) > 0.6) else None
    if f == 'top':
        return pink_strands(x, y, 11)
    if f == 'back':
        return pink_strands(x, y, 12) if y < 6 + int(noise(x // 2, 0, 15) * 3) else None
    if f in ('left', 'right'):
        return pink_strands(x, y, 16) if y < 2 else None
    return None


# the chest piece, half of it (8 columns from his right side to the middle), rows 2 to 14 of the torso's front
CHEST = [
    "........",
    ".TT....T",
    "T..T..TT",
    "T.TTTTT.",
    ".TT.TTTT",
    "..TTT.TT",
    ".T.TTTTT",
    ".TT..TT.",
    "..TTTT.T",
    "...TT.TT",
    "....TTT.",
    ".....T.T",
    "......TT",
]


def chest_ink(x, y):
    r = y - 2
    if 0 <= r < len(CHEST):
        cx = x if x < 8 else 15 - x
        return CHEST[r][cx] == 'T'
    return False


def r_body(f, x, y, W, H):
    if f == 'top':
        return R_SKIN_D
    if f == 'bottom':
        return WHITE_D
    if y >= 20:
        return trousers(x, y, W, 1)
    if 18 <= y <= 19:                                   # the gold belt, a square Middle buckle
        c = GOLD_L if y == 18 else GOLD_D
        if f == 'front' and 6 <= x <= 9:
            c = GOLD_LL if (x in (6, 9) or y == 18) else INK
        return c
    c = R_SKIN if (x + y) % 9 else R_SKIN_L
    if f == 'front':
        if chest_ink(x, y):
            return INK
        if y in (15, 16) and x in (5, 10):
            return R_SKIN_D                             # abs
        if x in (7, 8) and 14 <= y <= 17:
            return R_SKIN_D
        return c
    if f == 'back':
        return INK if tattoo_band(x, y, 7) and 2 <= y <= 16 else c
    return INK if (y % 5 == 1 and 3 < y < 16) else c


def r_arm(f, x, y, W, H, left):
    if f == 'top':
        return R_SKIN_D
    if f == 'bottom':
        return R_SKIN_DD
    c = R_SKIN if (x + y) % 7 else R_SKIN_L
    if y >= H - 3:                                      # fists: knuckles, gold rings
        if y == H - 2 and f == 'front' and x % 2 == 0:
            return GOLD_L
        return R_SKIN_D if y == H - 1 else c
    if tattoo_band(x + (W if f in ('left', 'back') else 0), y, 11 + left):
        return INK
    return c


def r_leg(f, x, y, W, H, left):
    if f == 'top':
        return WHITE
    if f == 'bottom':
        return LEO_DD
    if y >= H - 6:                                      # purple leopard shoes, a black sole
        if y == H - 1:
            return SHOE_K
        return leopard(x + (0 if f == 'front' else W * 2), y * 2, 30 + left)
    return trousers(x, y, W, 3 + left)


def ricardo_skin():
    s = Sheet()
    s.box(0, 0, 8, 8, 8, r_head)
    s.box(32, 0, 8, 8, 8, r_hat)
    s.box(16, 16, 8, 12, 4, r_body)
    s.box(40, 16, 4, 12, 4, lambda f, x, y, W, H: r_arm(f, x, y, W, H, 0))
    s.box(32, 48, 4, 12, 4, lambda f, x, y, W, H: r_arm(f, x, y, W, H, 1))
    s.box(0, 16, 4, 12, 4, lambda f, x, y, W, H: r_leg(f, x, y, W, H, 0))
    s.box(16, 48, 4, 12, 4, lambda f, x, y, W, H: r_leg(f, x, y, W, H, 1))
    return s


def ricardo_glow():
    """His tattoos burning purple: the skin's ink pixels lit (the rest clear), drawn over him full-bright, faded in and out."""
    return ink_glow(ricardo_skin().px)


def ink_glow(skin):
    """A skin's ink pixels lit purple, the rest clear (Ricardo's tattoos burning, a Little Brother's Vengeance Tattoo)."""
    out = np.zeros_like(skin)
    ink = (skin[:, :, 0] == INK[0]) & (skin[:, :, 1] == INK[1]) & (skin[:, :, 2] == INK[2]) & (skin[:, :, 3] > 0)
    out[ink] = (*GLOW, 255)
    # a brighter core where ink pixels run in a line
    core = ink & np.roll(ink, 1, 1) & np.roll(ink, -1, 1)
    out[core] = (*GLOW_L, 255)
    return out


# ------------------------------------------------------------------------------------------------- parts
class Parts:
    """A parts sheet and its spec, boxes laid out top to bottom as they come."""

    def __init__(self, units=64):
        self.units = units
        self.s = Sheet(units)
        self.parts = []
        self.u, self.v, self.row = 0, 0, 0
        self.shared = {}

    def alloc(self, w, h, d):
        bw, bh = math.ceil(2 * (w + d)), math.ceil(h + d)
        if self.u + bw > self.units:
            self.u, self.v = 0, self.v + self.row
            self.row = 0
        uv = (self.u, self.v)
        self.u += bw
        self.row = max(self.row, bh)
        if self.v + bh > self.units:
            raise SystemExit('parts sheet full')
        return uv

    def add(self, name, parent, pivot, boxes, rot=(0, 0, 0)):
        """boxes: [(from, size, paint, inflate)]"""
        out = []
        for frm, size, paint, *inf in boxes:
            if isinstance(paint, tuple):                  # a shared texture (every link uses one of three)
                if paint not in self.shared:
                    self.shared[paint] = self.alloc(*size)
                    self.s.box(*self.shared[paint], *size, link_paint(paint[1]))
                uv = self.shared[paint]
            else:
                uv = self.alloc(*size)
                self.s.box(uv[0], uv[1], *size, paint)
            b = {'uv': list(uv), 'from': list(frm), 'size': list(size)}
            if inf and inf[0]:
                b['inflate'] = inf[0]
            out.append(b)
        self.parts.append({'name': name, 'parent': parent, 'pivot': list(pivot), 'rot': list(rot), 'boxes': out})


def plane(fn):
    """A thin plate: fn on its broad faces, its edges plain."""
    def p(f, x, y, W, H):
        if f in ('front', 'back'):
            return fn(f, x if f == 'front' else W - 1 - x, y, W, H)
        if f in ('left', 'right'):
            return None
        return None
    return p


def leo_paint(seed, hem_feathers=False, hem=4):
    def p(f, x, y, W, H):
        if hem_feathers and f in ('front', 'back', 'left', 'right') and y >= H - hem * 2:
            c = feathers(x, H - 1 - y, W, hem * 2, seed + 50, up=True)
            return c
        if f in ('top', 'bottom'):
            return LEO_D
        return leopard(x + (31 if f == 'back' else 0), y, seed)
    return p


def collar_paint(seed):
    def p(f, x, y, W, H):
        if f in ('top', 'bottom', 'left', 'right'):
            return None
        return feathers(x, y, W, H, seed, up=True)
    return p


def glasses_paint(f, x, y, W, H):
    """The sunglasses' front plate: two squared purple lenses in a thin gold rim, a bridge between them."""
    if f != 'front':
        return GOLD_D if f in ('top', 'bottom') else None
    lens = (1 <= x <= 6 or 9 <= x <= 14) and 1 <= y <= H - 2
    rim = (0 <= x <= 7 or 8 <= x <= 15) and not lens
    if lens:
        t = y / (H - 1)
        c = mix(LENS, LENS_L, t)
        if (x in (2, 10) and y == 1) or (x in (3, 11) and y == 2):
            c = LENS_G
        return c
    if 7 <= x <= 8:
        return GOLD if y == 1 else None
    return GOLD_L if y == 0 else GOLD if rim else None


def temple_paint(f, x, y, W, H):
    return GOLD_D if f in ('left', 'right', 'top') else None


def spike_paint(seed):
    """A hair spike: pink, its tip end (the box's back) narrowing to a point on its sides."""
    def p(f, x, y, W, H):
        if f == 'front':
            return pink_strands(x, y, seed)
        if f == 'back':
            cx = abs(x - (W - 1) / 2) / (W / 2)
            return PINK_DD if cx < 0.5 else None
        if f in ('left', 'right'):
            along = x if f == 'right' else W - 1 - x     # 0 at the root
            reach = (1 - along / W) * H * 0.5 + 0.5
            if abs(y - (H - 1) / 2) > reach:
                return None
            return PINK_DD if along > W * 0.75 else (PINK_L if y == 0 else pink_strands(x, y, seed + 1))
        return pink_strands(x, y, seed + 2) if f == 'top' else PINK_D
    return p


def book_paint(f, x, y, W, H):
    """The Book of Vengeance: purple marble cover, gold corners, a round gold emblem; the pages' edge on the open side."""
    if f in ('front', 'back'):
        corner = (x < 2 or x >= W - 2) and (y < 2 or y >= H - 2)
        if corner:
            return GOLD_L if (x + y) % 3 else GOLD_D
        cx, cy = (W - 1) / 2, (H - 1) / 2
        d = math.hypot(x - cx, y - cy)
        if f == 'front' and d < 2.6:
            return GOLD_LL if d < 0.8 else (GOLD if d < 1.8 else GOLD_D)
        v = math.sin(x * 0.33 + y * 0.14 + 2.6 * math.sin(y * 0.29 + x * 0.11) + 1.8 * noise(x // 3, y // 3, 77))     # marble veins
        c = BOOK_V if v > 0.92 else (BOOK_L if v > 0.55 else (BOOK_D if v < -0.7 else BOOK))
        if x in (0, W - 1) or y in (0, H - 1):
            c = BOOK_D
        return c
    if f == 'left':                                   # the pages
        return PAGE if y % 2 else PAGE_D
    if f == 'right':
        return BOOK_D
    return PAGE_D if f == 'top' else BOOK_D


def buckle_paint(f, x, y, W, H):
    if f != 'front':
        return GOLD_D
    if x in (0, W - 1) or y in (0, H - 1):
        return GOLD_L
    cx = (W - 1) / 2
    return INK if abs(x - cx) < 1 and 1 <= y <= H - 3 else GOLD


def mantle_paint(seed):
    def p(f, x, y, W, H):
        if f == 'bottom':
            return None
        if f == 'top':
            return LEO_D
        if y >= H - 3:
            return feathers(x, H - 1 - y, W, 3, seed + 7)
        return leopard(x + {'front': 0, 'left': 11, 'back': 21, 'right': 31}[f], y, seed)
    return p


# ------------------------------------------------------------------------------------------------- 3D chains
LINK = (2.6, 2.0, 0.6)                                     # a flat link: length, width, thickness (units)
EDGE = (2.4, 1.0, 0.6)                                     # a link seen side-on: a solid bar, sunk into the wrap
LINK_TONES = ((GOLD_LL, GOLD_L, GOLD, GOLD_D), (GOLD_L, GOLD, GOLD_D, GOLD_DD), (GOLD_L, GOLD, GOLD, GOLD_D))


def link_paint(tone):
    """A chunky oval link: on its broad faces a gold ring round a see-through hole, lit along its top edge; its rims solid.
    tone 3+: a side-on link, a solid bar lit along the top."""
    hi, lit, mid, dark = LINK_TONES[tone % 3]
    edge = tone >= 3

    def p(f, x, y, W, H):
        if edge and f in ('front', 'back'):
            return hi if (y == 0 and x in (1, 2)) else lit if y == 0 else dark if y == H - 1 else mid
        if f in ('front', 'back'):
            if 1 <= x <= W - 2 and 1 <= y <= H - 2:
                return None                                # the hole
            if (x in (0, W - 1)) and (y in (0, H - 1)):
                return dark                                # rounded-off corners
            return hi if (y == 0 and x == 1) else lit if y == 0 else dark if y == H - 1 else mid
        if f == 'top':
            return lit
        if f == 'bottom':
            return dark
        return mid
    return p


def superellipse(th, a, b, n=3.2):
    """A rounded square round a limb (a, b half-widths)."""
    c, s_ = math.cos(th), math.sin(th)
    return a * math.copysign(abs(c) ** (2 / n), c), b * math.copysign(abs(s_) ** (2 / n), s_)


def euler_zyx(R):
    """A rotation matrix (columns: the link's own x, y, z in model space) as ModelPart angles (x, y, z; applied Z*Y*X)."""
    by = -math.asin(max(-1.0, min(1.0, R[2][0])))
    bx = math.atan2(R[2][1], R[2][2])
    bz = math.atan2(R[1][0], R[0][0])
    return bx, by, bz


def _norm(v):
    L = math.sqrt(sum(c * c for c in v)) or 1.0
    return [c / L for c in v]


def _cross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


def place_link(P, name, parent, at, t, out, edge, tone):
    """A link centred at {at}, running along {t}, its broad face looking along {out} (or side-on to it, {edge})."""
    t = _norm(t)
    out = _norm([out[i] - t[i] * sum(out[k] * t[k] for k in range(3)) for i in range(3)])
    side = _cross(out, t)                                  # t x side = out
    y, z = (out, [-c for c in side]) if edge else (side, out)
    R = [[t[0], y[0], z[0]], [t[1], y[1], z[1]], [t[2], y[2], z[2]]]
    size = EDGE if edge else LINK
    L, W, T = size
    if edge:                                               # side-on: lie flat round the limb like the rest, a bar seen face-on
        y, z = side, out
        R = [[t[0], y[0], z[0]], [t[1], y[1], z[1]], [t[2], y[2], z[2]]]
    P.add(name, parent, tuple(round(c, 3) for c in at), [((-L / 2, -W / 2, -T / 2), size, ('link', tone + (3 if edge else 0)))],
          rot=tuple(round(r, 4) for r in euler_zyx(R)))


def wind(P, name, parent, cx, cz, y0, y1, a, b, seed, pitch=1.5, heap=0.3):
    """Chain wound round a limb from y0 down to y1 (model y, down), centred on (cx, cz): a tight spiral of links taking turns
    flat and side-on, some heaped outward (a lump of chain, as the Middle wear it)."""
    P.add(name, parent, (0, 0, 0), [])
    per = 0.0
    for k in range(64):
        x0, z0 = superellipse(k / 64 * math.tau, a, b)
        x1, z1 = superellipse((k + 1) / 64 * math.tau, a, b)
        per += math.hypot(x1 - x0, z1 - z0)
    n = max(6, round(per / ((LINK[0] + EDGE[0]) / 2 * 0.78)))   # links a turn (they overlap at the joints)
    total = int((y1 - y0) / pitch * n)
    for i in range(total + 1):
        th = math.tau * i / n + seed
        y = y0 + pitch * i / n
        x, z = superellipse(th, a, b)
        xa, za = superellipse(th + 0.01, a, b)
        out = [x, 0, z]
        edge = i % 2 == 1
        bump = heap * noise(i // 3, 3, seed * 7) ** 2      # runs of links ride up over the others (a lump of chain)
        bump += (noise(i, 11, seed) - 0.5) * 0.12 + (0.22 if not edge else 0.05)   # flat links over the bars, no flicker
        L = math.hypot(x, z) or 1
        at = [cx + x * (1 + bump / L), y + (noise(i, 5, seed) - 0.5) * 0.2, cz + z * (1 + bump / L)]
        t = [xa - x, pitch / math.tau * 0.01, za - z]      # along the spiral (it drops a pitch a turn)
        tone = int(noise(i, 7, seed) * 3) % 3
        place_link(P, f'{name}_{i}', name, at, t, out, edge, tone)


def dangle(P, name, parent, frm, to, sag, out, seed):
    """A loose loop of chain hanging between two points (a catenary of links)."""
    P.add(name, parent, (0, 0, 0), [])
    span = math.dist(frm, to)
    n = max(3, round((span + sag * 1.6) / (LINK[0] * 0.8)))
    pts = []
    for k in range(n + 1):
        u = k / n
        pts.append([frm[i] + (to[i] - frm[i]) * u for i in range(3)])
        pts[-1][1] += sag * 4 * u * (1 - u)
    for k in range(n):
        a, b = pts[k], pts[k + 1]
        mid = [(a[i] + b[i]) / 2 for i in range(3)]
        place_link(P, f'{name}_{k}', name, mid, [b[i] - a[i] for i in range(3)], out, k % 2 == 1, (k + seed) % 3)


def add_chains(P, which, seed=0):
    """Chain on the arms, legs and neck. which: a set of 'fore_r','fore_l','upper_r','upper_l','shin_r','shin_l','neck'.
    Forearms: elbow to wrist (the fist clear), a loose loop off the wrist; upper arms: shoulder to elbow; shins: knee to
    ankle (above the shoes); the neck: two loops round it and a drape across the chest."""
    for side, arm, cx in (('r', 'right_arm', -1.0), ('l', 'left_arm', 1.0)):
        if 'fore_' + side in which:
            nm = 'chain_fore_' + side
            wind(P, nm, arm, cx, 0, 4.0, 8.6, 2.45, 2.45, seed + (1 if side == 'r' else 2))
            ox = cx + (-2.7 if side == 'r' else 2.7)
            dangle(P, nm + '_loop', nm, (ox, 7.6, -1.6), (ox, 7.4, 1.6), 2.2, [(-1 if side == 'r' else 1), 0, 0], seed + 3)
        if 'upper_' + side in which:
            wind(P, 'chain_upper_' + side, arm, cx, 0, -1.2, 3.4, 2.45, 2.45, seed + (4 if side == 'r' else 5), heap=0.3)
    for side, leg in (('r', 'right_leg'), ('l', 'left_leg')):
        if 'shin_' + side in which:
            wind(P, 'chain_shin_' + side, leg, 0, 0, 4.4, 8.4, 2.45, 2.45, seed + (6 if side == 'r' else 7))
    if 'neck' in which:
        P.add('chain_neck', 'body', (0, 0, 0), [])
        for ring, (a, b, y) in enumerate(((3.6, 2.6, -0.1), (4.3, 2.9, 0.9))):
            n = 12 + ring * 2
            for i in range(n):
                th = math.tau * i / n
                x, z = superellipse(th, a, b, 2.4)
                xa, za = superellipse(th + 0.01, a, b, 2.4)
                place_link(P, f'chain_neck_{ring}_{i}', 'chain_neck', (x, y + 0.6 * max(0, -math.sin(th)) * ring, z), [xa - x, 0, za - z],
                           [x, 0, z], i % 2 == 1, (i + ring) % 3)
        dangle(P, 'chain_drape', 'body', (-3.3, 0.8, -2.75), (3.3, 0.8, -2.75), 3.6, [0, 0, -1], seed + 9)


def add_coat(P, seed=60, gear=False):
    """The fur coat worn as a cape off the shoulders, its side flaps, the fur over the shoulders and the feather collar."""
    z = 2.3 if not gear else 2.75
    P.add('cape_1', 'body', (0, 0.2, z), [((-7.5, 0, 0), (15, 12, 0.8), leo_paint(seed))], rot=(0.06, 0, 0))
    P.add('cape_2', 'cape_1', (0, 12, 0), [((-8, 0, 0), (16, 11, 0.8), leo_paint(seed + 1, True, 3))], rot=(0.05, 0, 0))
    for side, sx in (('r', -1), ('l', 1)):
        ry = -0.35 * sx
        P.add(f'flap_{side}1', 'cape_1', (7.5 * sx, 0, 0.4), [((-0.4, 0, -3.8), (0.8, 12, 3.8), leo_paint(seed + 3))], rot=(0, -ry, 0))
        P.add(f'flap_{side}2', 'cape_2', (8.0 * sx, 0, 0.4), [((-0.4, 0, -3.8), (0.8, 11, 3.8), leo_paint(seed + 4, True, 3))], rot=(0, -ry, 0))
    infl = 0.35 if gear else 0.0
    P.add('mantle_r', 'right_arm', (0, 0, 0), [((-3.7, -2.6, -2.6), (5.2, 4.6, 5.2), mantle_paint(seed + 5), infl)])
    P.add('mantle_l', 'left_arm', (0, 0, 0), [((-1.5, -2.6, -2.6), (5.2, 4.6, 5.2), mantle_paint(seed + 6), infl)])
    zc = 2.6 if not gear else 3.0
    P.add('collar_back', 'body', (0, 0.5, zc + 0.4), [((-8, -11, -0.3), (16, 12, 0.6), collar_paint(seed + 7))], rot=(-0.45, 0, 0))
    for side, sx in (('r', -1), ('l', 1)):
        P.add(f'collar_b{side}', 'body', (5.5 * sx, 0.5, zc - 0.2), [((-4, -8, -0.3), (8, 9, 0.6), collar_paint(seed + 12 + (sx > 0)))],
              rot=(-0.15, -0.55 * sx, 0.3 * sx))
        P.add(f'collar_{side}', 'body', (4.8 * sx, 0.3, 0.2), [((-0.3, -7, -2.8), (0.6, 8, 5.6), plane_side(seed + 8 + (sx > 0)))],
              rot=(0, 0, 0.5 * sx))
        P.add(f'collar_f{side}', 'body', (4.4 * sx, 0.4, -1.2), [((-2.0, -4.0, -0.3), (4.0, 5.0, 0.6), collar_paint(seed + 10 + (sx > 0)))],
              rot=(0.25, 1.15 * sx, 0.3 * sx))


def plane_side(seed):
    """A side plate of the collar: feathers on its broad (left/right) faces."""
    def p(f, x, y, W, H):
        if f in ('left', 'right'):
            return feathers(x, y, W, H, seed, up=True)
        return None
    return p


def add_glasses(P, up=False):
    if not up:
        P.add('glasses', 'head', (0, 0, 0), [((-4.0, -5.6, -4.55), (8, 2.2, 0.3), glasses_paint),
                                            ((-4.3, -5.3, -4.4), (0.3, 0.4, 4.2), temple_paint),
                                            ((4.0, -5.3, -4.4), (0.3, 0.4, 4.2), temple_paint)])
    else:
        P.add('glasses_up', 'head', (0, -8.2, -1.5), [((-4.0, -1.1, -0.15), (8, 2.2, 0.3), glasses_paint)], rot=(-1.25, 0, 0))


def add_book(P):
    P.add('book', 'body', (2.6, 11.0, -2.4), [((-2.3, 0, -1.2), (4.6, 5.6, 1.2), book_paint),
                                              ((-0.4, -1.4, -0.7), (0.8, 1.5, 0.8), lambda f, x, y, W, H: GOLD_D if y % 2 else GOLD_L)],
          rot=(0.12, 0.3, -0.14))


def add_ricardo_hair(P):
    P.add('hair_top', 'head', (0, 0, 0), [((-3.6, -8.9, -4.2), (7.2, 1.2, 8.2), lambda f, x, y, W, H: pink_strands(x, y, 21) if f != 'bottom' else None)])
    P.add('spike_c', 'head', (0, -8.4, 2.2), [((-1.3, -0.8, 0), (2.6, 1.6, 5.5), spike_paint(22))], rot=(0.55, 0, 0))
    for side, sx in (('r', -1), ('l', 1)):
        P.add(f'spike_{side}', 'head', (2.3 * sx, -8.2, 1.6), [((-1.0, -0.7, 0), (2.0, 1.4, 5.0), spike_paint(23 + (sx > 0)))], rot=(0.38, 0.42 * sx, 0))
        P.add(f'spike_{side}{side}', 'head', (3.3 * sx, -6.8, 2.6), [((-0.8, -0.6, 0), (1.6, 1.2, 3.8), spike_paint(25 + (sx > 0)))], rot=(0.18, 0.85 * sx, 0))


def ricardo_parts():
    P = Parts(128)
    add_ricardo_hair(P)
    add_glasses(P)
    add_coat(P)
    add_chains(P, {'fore_r', 'fore_l', 'shin_r', 'shin_l', 'neck'})
    P.add('buckle', 'body', (0, 0, 0), [((-1.6, 8.8, -2.45), (3.2, 2.4, 0.3), buckle_paint)])
    add_book(P)
    return P.s, P.parts


# ===================================================================================================== Siblings
A_FACE = [
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHhHH",
    "HHHHHHHHHHHhSHHH",
    "HHSSSSSSSSSSSSHH",
    "HSSSSSSSSSSSSSSH",
    "HSSSSSSSSSSSSSSH",
    "HSBBBSSSSSSBBBSH",
    "SSdEEdSSSSdEEdSS",
    "SSSddSSSSSSddTSS",
    "SSSSSSSNNSSSSTSS",
    "SSSSSSSSSSSSSSSS",
    "sSSSSSSSSSSSSSSs",
    "sSSSSSMMMMSSSSSs",
    "sSSSSSSSSSSSSSSs",
    "ssSSSSSSSSSSSSss",
    "ssssSSSSSSSSssss",
]
B_FACE = [
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "hSSSSSSSSSSSSSSh",
    "SSSSSSSSSSSSSSSS",
    "SSSSSSSSSSSSSSSS",
    "SSSSSSSSSSSSTSSS",
    "SBBBBSSSSSBBBBTS",
    "SdEEdSSSSSSdEETS",
    "SSddSSSSSSSSddTT",
    "SSSSSSSNNSSSSTTS",
    "SSSSSSSSSSSSTTSS",
    "sSSSSSSSSSSSSTSs",
    "sSSSSMMMMMMSSTSs",
    "sSSSSSSSSSSSSSSs",
    "ssSSSSSSSSSSSSss",
    "ssssSSSSSSSSssss",
]


def m_pal():
    return {'H': BLACKH, 'h': BLACKH_L, 'S': M_SKIN, 's': M_SKIN_D, 'd': M_SKIN_DD, 'E': hexc(0x241410), 'B': BLACKH_D,
            'N': M_SKIN_D, 'M': hexc(0x4A2418), 'T': INK}


def black_hair(x, y, seed):
    t = noise(x // 2, y // 2, seed)
    return BLACKH_D if t < 0.3 else (BLACKH_L if t > 0.85 else BLACKH)


def sib_head(variant):
    face = A_FACE if variant == 'a' else B_FACE

    def head(f, x, y, W, H):
        if f == 'front':
            ch = face[y][x]
            return black_hair(x, y, 3) if ch == 'H' else m_pal()[ch]
        if f == 'bottom':
            return M_SKIN_D
        edge = x if f == 'left' else W - 1 - x
        if variant == 'a':
            if f == 'top':
                return black_hair(x, y, 1)
            if f == 'back':
                return black_hair(x, y, 2) if y < 10 else M_SKIN_D
            if edge < 3 and 7 <= y <= 11:
                if f == 'left' and edge == 1 and y == 11:
                    return GOLD_L                           # the earring
                return M_SKIN_D if edge == 0 else M_SKIN
            return black_hair(x, y, 4) if y < 7 else M_SKIN
        # b: a buzz cut, the scalp showing through, a shaved line down his left side
        if f == 'top':
            return mix(BLACKH_L, M_SKIN_D, 0.35) if noise(x, y, 5) > 0.5 else BLACKH_L
        if f == 'left' and y == 3 and 3 <= edge <= 10:
            return M_SKIN
        if edge < 3 and 7 <= y <= 11:
            return M_SKIN_D if edge == 0 else M_SKIN
        if f == 'left' and 5 <= edge <= 9 and 7 <= y <= 14 and (x + y) % 3 == 0:
            return INK                                      # the tattoo carries round his left cheek
        return mix(BLACKH_L, M_SKIN_D, 0.4) if y < 5 else M_SKIN
    return head


def sib_hat(f, x, y, W, H):
    return None


def sib_body(variant):
    def body(f, x, y, W, H):
        if f == 'top':
            return PALM_D if variant == 'a' else M_SKIN_D
        if f == 'bottom':
            return WHITE_D
        if y >= 20:
            return trousers(x, y, W, 5, rips=True)
        if 18 <= y <= 19:                               # a black belt, a silver buckle
            c = SHOE_K if y == 19 else SHOE_KL
            if f == 'front' and 7 <= x <= 8:
                c = hexc(0xC4C6CC)
            return c
        skin = M_SKIN if (x + y) % 8 else M_SKIN_L
        if variant == 'a':
            # the shirt hangs open down the middle: chest and its tattoo, a gold chain round the neck
            if f == 'front':
                gap = 3 + (y // 6)
                if abs(x - 7.5) < gap - (1 if y > 14 else 0) and y < 18:
                    if y in (2, 3) and abs(x - 7.5) < 3.5:
                        return GOLD_L if y == 2 else GOLD_D
                    if chest_ink(x, y + 1) and y > 4:
                        return INK
                    return skin
                if abs(x - 7.5) < gap + 1 and y < 10:
                    return LEAF_D                       # the lapel's turned edge
            return palm(x + (40 if f == 'back' else 0) + (20 if f in ('left', 'right') else 0), y, 7)
        # b: a tank top, scooped at the neck; a heavy gold chain
        if f == 'front':
            if y < 5 and abs(x - 7.5) < 5 - y * 0.6:
                if y in (2, 3) and abs(x - 7.5) < 4:
                    return GOLD_L if y == 2 else GOLD_D
                return skin
            if y < 2 and (x < 3 or x > 12):
                return skin                             # the shoulders' bare skin beside the straps
        if f in ('left', 'right') and y < 6:
            return skin
        return palm(x + (40 if f == 'back' else 0), y, 9)
    return body


def sib_arm(variant, left):
    def arm(f, x, y, W, H):
        if f == 'top':
            return PALM if (variant == 'a') else M_SKIN_D
        if f == 'bottom':
            return M_SKIN_DD
        skin = M_SKIN if (x + y) % 7 else M_SKIN_L
        if y >= H - 3:
            if y == H - 2 and f == 'front' and x % 3 == 0:
                return GOLD_L
            return M_SKIN_D if y == H - 1 else skin
        if variant == 'a':
            if y < 7:
                return palm(x + left * 30 + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 8 + left)
            if y == 7:
                return LEAF_D if not left else PALM_D           # the sleeve's turned-up cuff
            return skin
        # b: the right arm sleeved in ink from shoulder to wrist
        if not left and tattoo_band(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 21):
            return INK
        return skin
    return arm


def sib_leg(variant, left):
    def leg(f, x, y, W, H):
        if f == 'top':
            return WHITE
        if f == 'bottom':
            return SHOE_K
        if y >= H - 4:
            if variant == 'a':
                return SHOE_K if y == H - 1 else (LEO_L if y == H - 4 else LEO_D)
            return SHOE_K if (x + y) % 5 else SHOE_KL
        return trousers(x, y, W, 7 + left, rips=True)
    return leg


def sibling_skin(variant):
    s = Sheet()
    s.box(0, 0, 8, 8, 8, sib_head(variant))
    s.box(16, 16, 8, 12, 4, sib_body(variant))
    s.box(40, 16, 4, 12, 4, sib_arm(variant, 0))
    s.box(32, 48, 4, 12, 4, sib_arm(variant, 1))
    s.box(0, 16, 4, 12, 4, sib_leg(variant, 0))
    s.box(16, 48, 4, 12, 4, sib_leg(variant, 1))
    return s


def sibling_parts(variant):
    P = Parts()
    if variant == 'a':
        add_chains(P, {'fore_l'}, seed=40)
    else:
        add_chains(P, {'fore_l', 'upper_l'}, seed=44)
    return P.s, P.parts


# ===================================================================================================== player gear
def gear_parts():
    """The Identity's own pieces over the player's skin (no clothes boxes: they keep their own)."""
    P = Parts(128)
    add_coat(P, gear=True)
    add_glasses(P)
    add_glasses(P, up=True)
    add_book(P)
    return P.s, P.parts


def chain_parts():
    """The stages anyone wraps, all on one sheet: the renderer shows the ones they've earned."""
    P = Parts(128)
    add_chains(P, {'fore_r', 'fore_l', 'upper_r', 'upper_l', 'shin_r', 'shin_l', 'neck'}, seed=80)
    return P.s, P.parts


# ------------------------------------------------------------------------------------------------- tattoos
# The tree's nodes (middle/Tattoos.java NODES, in order): the arms (Fists), the torso (Body), the neck and face (Vengeance).
TATTOOS = ['forearm', 'upper_arm', 'shoulder', 'ribs', 'chest', 'back', 'neck', 'cheek', 'brow']


def tattoo_sheet(node):
    s = Sheet()
    ink = lambda c: (c, 238)                                # noqa: E731

    def arms(f, x, y, W, H, left):
        if node == 'forearm' and 12 <= y < H - 3 and f != 'top' and f != 'bottom':
            if tattoo_band(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 31 + left):
                return ink(INK)
        if node == 'upper_arm' and 3 <= y < 12 and f not in ('top', 'bottom'):
            if tattoo_band(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 41 + left):
                return ink(INK)
        if node == 'shoulder':
            if f == 'top' and (x + y) % 3 != 1:
                return ink(INK)
            if f not in ('top', 'bottom') and y < 3 and (x + y) % 4 != 0:
                return ink(INK)
        return None

    def body(f, x, y, W, H):
        if f in ('top', 'bottom') or y >= 18:
            return None
        if node == 'chest' and f == 'front' and chest_ink(x, y):
            return ink(INK)
        if node == 'ribs' and f in ('left', 'right') and 4 <= y <= 16 and y % 3 != 0 and (x + y // 3) % 4 != 0:
            return ink(INK)
        if node == 'back' and f == 'back' and tattoo_band(x, y, 51) and 1 <= y <= 17:
            return ink(INK)
        if node == 'neck' and f in ('front', 'back') and y < 2 and (x % 3 != 1):
            return ink(INK)
        return None

    def head(f, x, y, W, H):
        if node == 'neck':
            if f in ('left', 'right', 'back') and y >= 13 and (x + y) % 3 != 0:
                return ink(INK)
            if f == 'front' and y == 15 and 3 <= x <= 12 and x % 2 == 0:
                return ink(INK)
        if node == 'cheek' and f == 'front' and R_FACE[y][x] == 'T' and y >= 8:
            return ink(INK)
        if node == 'brow':
            if f == 'front' and R_FACE[y][x] == 'T' and y < 8:
                return ink(INK)
            if f == 'front' and y == 4 and x in (6, 7, 8, 9):
                return ink(INK)
            if f in ('left', 'right'):
                edge = x if f == 'left' else W - 1 - x
                if 3 <= edge <= 4 and 5 <= y <= 9:
                    return ink(INK)
        return None

    s.box(0, 0, 8, 8, 8, head)
    s.box(16, 16, 8, 12, 4, body)
    s.box(40, 16, 4, 12, 4, lambda f, x, y, W, H: arms(f, x, y, W, H, 0))
    s.box(32, 48, 4, 12, 4, lambda f, x, y, W, H: arms(f, x, y, W, H, 1))
    return s


def glow_of(px):
    out = np.zeros_like(px)
    on = px[:, :, 3] > 0
    out[on] = (*GLOW, 255)
    core = on & np.roll(on, 1, 1) & np.roll(on, -1, 1)
    out[core] = (*GLOW_L, 255)
    return out


# ===================================================================================================== items
class Icon:
    N = 32

    def __init__(self):
        self.px = np.zeros((self.N, self.N, 4), np.uint8)

    def put(self, x, y, c, a=255):
        if 0 <= x < self.N and 0 <= y < self.N:
            self.px[y, x] = (*c[:3], a)

    def outline(self, c=(20, 10, 22)):
        a = np.pad(self.px[:, :, 3] > 0, 1)
        out = np.zeros_like(a)
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            out |= np.roll(np.roll(a, dy, 0), dx, 1)
        out = (out & ~a)[1:-1, 1:-1]
        self.px[out] = (*c, 255)

    def save(self, name):
        path = os.path.join(A, 'textures', 'item', name + '.png')
        Image.fromarray(self.px, 'RGBA').save(path)
        return path


def ring(ic, cx, cy, rx, ry, w, ang=0.0, shade=True):
    """A thick oval link."""
    ca, sa = math.cos(ang), math.sin(ang)
    for y in range(32):
        for x in range(32):
            u = (x - cx) * ca + (y - cy) * sa
            v = -(x - cx) * sa + (y - cy) * ca
            d = math.hypot(u / rx, v / ry)
            inner = math.hypot(u / max(0.5, rx - w), v / max(0.5, ry - w))
            if d <= 1.0 and inner >= 1.0:
                lit = (-u * 0.5 - v * 0.8) / max(rx, ry)
                c = GOLD_LL if lit > 0.55 else GOLD_L if lit > 0.15 else GOLD if lit > -0.35 else GOLD_D
                if d > 0.9 and shade:
                    c = GOLD_D if lit < 0 else c
                ic.put(x, y, c)


def item_chain_link():
    ic = Icon()
    ring(ic, 12, 19, 8.5, 5.5, 3.0, -0.75)
    ring(ic, 20, 12, 8.5, 5.5, 3.0, -0.75)
    ic.outline((60, 34, 8))
    return ic.save('gold_chain_link')


def item_ink():
    ic = Icon()
    glass, glass_d = hexc(0xC8D2E0), hexc(0x8A96A8)
    for y in range(8, 29):
        hw = 3 if y < 12 else 6
        for x in range(16 - hw, 16 + hw):
            edge = x in (16 - hw, 16 + hw - 1) or y == 28
            if y < 12:
                c = glass_d if edge else glass
            else:
                c = glass_d if edge else (mix(INK, GLOW, 0.25 + 0.5 * max(0, (y - 22) / 6)) if y > 14 else glass)
                if x == 16 - hw + 1 and 14 < y < 26:
                    c = mix(c, (255, 255, 255), 0.45)
            ic.put(x, y, c)
    for y in range(4, 9):
        for x in range(13, 19):
            ic.put(x, y, hexc(0x7A5030) if (x + y) % 3 else hexc(0x5A3820))       # the cork
    for x, y in ((14, 18), (17, 20), (15, 23), (19, 24)):
        ic.put(x, y, GLOW_L)
    ic.outline()
    return ic.save('enhancement_ink')


def item_coupon():
    ic = Icon()
    paper, paper_d, paper_l = hexc(0xF07AB4), hexc(0xC24C88), hexc(0xFFB0D6)
    for y in range(8, 25):
        for x in range(3, 29):
            # notched ends, a perforation line, a gold border
            if (x in (3, 28)) and (y % 4 == 0):
                continue
            c = paper if (x + y) % 9 else paper_l
            if y in (8, 24) or x in (3, 28):
                c = GOLD_D
            elif y in (9, 23) or x in (4, 27):
                c = GOLD_L
            if x == 21 and y % 2 == 0 and 9 < y < 23:
                c = paper_d
            ic.put(x, y, c)
    # scissors on the left part, a few gold lines on the stub
    for t in range(9):
        ic.put(7 + t, 11 + t // 1, WHITE_L if t < 7 else WHITE_D)
        ic.put(7 + t, 21 - t // 1, WHITE_L if t < 7 else WHITE_D)
    for cx, cy in ((7, 11), (7, 21)):
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                if abs(dx) + abs(dy) == 1:
                    ic.put(cx + dx, cy + dy, INK)
    for y in (13, 16, 19):
        for x in range(23, 27):
            ic.put(x, y, GOLD_D)
    ic.outline((70, 14, 40))
    return ic.save('hair_coupon')


def item_book():
    ic = Icon()
    for y in range(4, 29):
        for x in range(6, 26):
            if x >= 23:
                c = PAGE if y % 2 else PAGE_D
                if y in (4, 28):
                    c = BOOK_D
            else:
                c = book_paint('front', x - 6, y - 4, 17, 25)
            ic.put(x, y, c)
    for i, (x, y) in enumerate(((5, 26), (4, 28), (5, 30), (6, 31))):
        ic.put(x, y, GOLD_L if i % 2 == 0 else GOLD_D)
    ic.outline()
    return ic.save('book_of_vengeance')


def item_thread():
    """The Middle's Thread: a ball of purple yarn wound with a gold strand on a dark spindle (as the Wild Hunt's is drawn)."""
    ic = Icon()
    for t in range(26):
        x, y = 5 + t, 27 - t
        ic.put(x, y, hexc(0x3A2410) if t % 3 else hexc(0x5A3A1C))
        ic.put(x + 1, y, hexc(0x2A180A))
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15, y - 15)
            if d < 7.5:
                band = math.sin((x * 0.8 - y * 0.5) * 1.3)
                c = LEO_L if band > 0.6 else (LEO_D if band < -0.5 else LEO)
                if abs(math.sin((x * 0.4 + y * 0.9) * 0.9)) < 0.18:
                    c = GOLD_L
                if d > 6.6:
                    c = LEO_DD
                ic.put(x, y, c)
    for t in range(10):
        ic.put(19 + t // 2, 21 + t, LEO_L if t % 2 else GOLD)
    ic.outline()
    return ic.save('middle_thread')


def item_card():
    ic = Icon()
    for y in range(2, 30):
        for x in range(7, 25):
            if (x in (7, 24)) and (y in (2, 29)):
                continue
            edge = x in (7, 24) or y in (2, 29)
            inner = x in (8, 23) or y in (3, 28)
            c = GOLD if edge else GOLD_D if inner else sh(leopard(x * 2, y * 2, 90), -30 - (y - 2))
            ic.put(x, y, c)
    # a fist wrapped in chain, the Book's emblem behind it
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 16, y - 12)
            if 3.2 < d < 4.6:
                ic.put(x, y, GOLD_L if y < 12 else GOLD_D)
    for y in range(14, 25):
        for x in range(12, 21):
            c = R_SKIN if y < 17 else (chain_wrap(x, y, 3) or R_SKIN_D)
            ic.put(x, y, c)
    for x in range(12, 21, 2):
        ic.put(x, 14, R_SKIN_D)
    rng = np.random.default_rng(1071)
    for a0 in (0.4, 1.7, 3.0, 4.4):
        x, y, a = 20.0, 9.0, a0
        for _ in range(8):
            a += (rng.random() - 0.5) * 0.6
            x, y = x + math.cos(a) * 1.4, y + math.sin(a) * 1.4
            if 9 <= x <= 22 and 4 <= y <= 27:
                ic.put(int(x), int(y), hexc(0xF4E2FF))
    ic.outline((20, 14, 6))
    return ic.save('middle_card')


def item_knuckles():
    """Big Brother's Knuckles: a fist wound in thick gold chain (the Identity's bound 'weapon', his own two hands)."""
    ic = Icon()
    for y in range(6, 28):
        for x in range(8, 25):
            if y < 12:
                if (x - 8) % 4 == 3 or (y == 6 and (x - 8) % 4 in (0, 2)):
                    c = R_SKIN_D
                else:
                    c = R_SKIN if y > 7 else R_SKIN_L
                if y == 9 and (x - 8) % 4 == 1:
                    c = GOLD_L                                  # rings
            else:
                c = chain_wrap(x, y, 1) or INK
            ic.put(x, y, c)
    ic.outline()
    return ic.save('middle_knuckles')


def item_models():
    d = os.path.join(A, 'models', 'item')
    for n in ('gold_chain_link', 'enhancement_ink', 'hair_coupon', 'book_of_vengeance', 'middle_thread', 'middle_card'):
        json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, open(os.path.join(d, n + '.json'), 'w'), indent=2)
    json.dump({'parent': 'minecraft:item/handheld', 'textures': {'layer0': 'projectminecraft:item/middle_knuckles'}},
              open(os.path.join(d, 'middle_knuckles.json'), 'w'), indent=2)


# ===================================================================================================== writing it all
def write_spec(name, ps, parts, extra=None):
    ppath = ps.save(os.path.join(TEX, name + '_parts.png'))
    spec = {'texture': f'projectminecraft:textures/entity/middle/{name}_parts.png', 'parts': parts}
    if ps.n != 64 * K:
        spec['sheet'] = ps.n // K
    if extra:
        spec.update(extra)
    json.dump(spec, open(os.path.join(A, 'models', 'entity', name + '_parts.json'), 'w'), indent=1)
    return ppath


def preview(name, skin_path, parts_path, spec_path, out):
    import preview_humanoid as ph
    skin = np.asarray(Image.open(skin_path).convert('RGBA'))
    ptex = np.asarray(Image.open(parts_path).convert('RGBA'))
    spec = json.load(open(spec_path))
    mats, quads = {}, []
    for pn, (piv, boxes) in ph.PLAYER.items():
        m = ph.M(np.array(piv, float), (0, 0, 0))
        mats[pn] = m
        for uv, frm, size, inf in boxes:
            for cs, c in ph.box_texels(uv, frm, size, inf, skin):
                quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
    for p in spec['parts']:
        m = mats[p['parent']] @ ph.M(np.array(p['pivot'], float), p['rot'])
        mats[p['name']] = m
        for b in p['boxes']:
            for cs, c in ph.box_texels(b['uv'], b['from'], b['size'], b.get('inflate', 0.0), ptex):
                quads.append(([(m @ np.array([*q, 1]))[:3] for q in cs], c))
    views = [(0, 6), (35, 8), (90, 4), (180, 6), (215, 8)]
    sheet = Image.new('RGB', (420 * len(views), 546))
    for i, (y, p) in enumerate(views):
        sheet.paste(ph.render(quads, y, p), (420 * i, 0))
    sheet.save(out)
    print('preview', out)


def middle_tag():
    """The Middle's tag (32px, our own): a purple spray-painted open book, a chain link through its spine, three tally strokes
    under it and paint running down. Soft overspray round every stroke; the wall shows through."""
    N = 32
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    paint = np.zeros((N, N))

    def seg(x0, y0, x1, y1, w):
        dx, dy = x1 - x0, y1 - y0
        t = np.clip(((xx - x0) * dx + (yy - y0) * dy) / (dx * dx + dy * dy), 0, 1)
        d = np.hypot(xx - (x0 + t * dx), yy - (y0 + t * dy))
        np.maximum(paint, np.clip(1.0 - (d - w) / 0.55, 0, 1), out=paint)

    # the open book: two pages, a spine
    seg(16, 8, 5, 5, 0.6); seg(5, 5, 5, 17, 0.6); seg(5, 17, 16, 19.5, 0.6)
    seg(16, 8, 27, 5, 0.6); seg(27, 5, 27, 17, 0.6); seg(27, 17, 16, 19.5, 0.6)
    seg(16, 8, 16, 19.5, 0.55)
    for k in range(3):                                         # writing on the left page
        seg(7.5, 9 + k * 2.6, 13.5, 10.2 + k * 2.6, 0.2)
    # a chain link hooked through the spine
    ring = np.abs(np.hypot((xx - 21) / 1.5, yy - 12.5) - 2.6)          # on the right page, hooked over the spine
    np.maximum(paint, np.clip(1.0 - (ring - 0.35) / 0.5, 0, 1), out=paint)
    # three tally strokes, slashed through
    for k in range(3):
        seg(10 + k * 4, 22.5, 11 + k * 4, 29, 0.5)
    seg(8, 28, 23, 23, 0.45)
    # paint running down from the heavy spots
    rng = np.random.default_rng(1212)
    for x0 in (5, 16, 27, 11, 19):
        y0 = 17 if x0 in (5, 27) else 19.5 if x0 == 16 else 29
        L = rng.integers(2, 6)
        seg(x0, y0, x0, min(N - 1, y0 + L), 0.15)
    halo = np.clip(paint, 0, 1)
    over = np.where(paint > 0.5, paint, np.where((rng.random((N, N)) < 0.18) & (paint > 0.05), 0.3, paint * 0.5))   # overspray specks
    out = np.zeros((N, N, 4), np.uint8)
    core, mid = np.array([*GLOW_L]), np.array([*GLOW])
    deep = np.array([0x6A, 0x2A, 0x86])
    for y in range(N):
        for x in range(N):
            v = over[y, x]
            if v < 0.08:
                continue
            c = core if v > 0.95 and noise(x, y, 5) > 0.6 else mid if v > 0.5 else deep
            out[y, x] = (*c, 255 if v > 0.5 else 150)
    Image.fromarray(out, 'RGBA').save(os.path.join(A, 'textures', 'block', 'middle_tag.png'))
    os.makedirs(os.path.join(A, 'models', 'block'), exist_ok=True)
    json.dump({'parent': 'minecraft:block/block', 'ambientocclusion': False, 'render_type': 'minecraft:cutout',
               'textures': {'tag': 'projectminecraft:block/middle_tag', 'particle': 'projectminecraft:block/middle_tag'},
               'elements': [{'from': [0, 0, 15.9], 'to': [16, 16, 15.9], 'shade': False,
                             'faces': {'north': {'uv': [0, 0, 16, 16], 'texture': '#tag'},
                                       'south': {'uv': [16, 0, 0, 16], 'texture': '#tag'}}}]},
              open(os.path.join(A, 'models', 'block', 'middle_tag.json'), 'w'), indent=2)
    json.dump({'variants': {f'facing={f}': ({'model': 'projectminecraft:block/middle_tag', 'y': r} if r else {'model': 'projectminecraft:block/middle_tag'})
                            for f, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}},
              open(os.path.join(A, 'blockstates', 'middle_tag.json'), 'w'), indent=2)


def main():
    os.makedirs(TEX, exist_ok=True)
    out = {}
    for name, skin_fn, parts_fn in (('ricardo', ricardo_skin, ricardo_parts),
                                    ('sibling_a', lambda: sibling_skin('a'), lambda: sibling_parts('a')),
                                    ('sibling_b', lambda: sibling_skin('b'), lambda: sibling_parts('b'))):
        skin = skin_fn().save(os.path.join(TEX, name + '.png'))
        ps, parts = parts_fn()
        ppath = write_spec(name, ps, parts)
        bb, _ = gh.write_bbmodel(name, skin, ppath, parts)
        if ps.n != 64 * K:                                  # (its parts sheet is bigger than the skin's)
            m = json.load(open(bb))
            m['textures'][1].update({'width': ps.n, 'height': ps.n, 'uv_width': ps.n // K, 'uv_height': ps.n // K})
            json.dump(m, open(bb, 'w'), separators=(',', ':'))
        out[name] = (skin, ppath)
        print('wrote', name, len(parts), 'parts')
    Image.fromarray(ricardo_glow(), 'RGBA').save(os.path.join(TEX, 'ricardo_glow.png'))
    for v in 'ab':
        Image.fromarray(ink_glow(sibling_skin(v).px), 'RGBA').save(os.path.join(TEX, f'sibling_{v}_glow.png'))
    middle_tag()
    gps, gparts = gear_parts()
    out['middle_gear'] = (os.path.join(HERE, 'blockbench', 'preview_player.png'), write_spec('middle_gear', gps, gparts))
    cps, cparts = chain_parts()
    out['middle_chains'] = (os.path.join(HERE, 'blockbench', 'preview_player.png'), write_spec('middle_chains', cps, cparts))
    for node in TATTOOS:
        t = tattoo_sheet(node)
        t.save(os.path.join(TEX, f'tattoo_{node}.png'))
        Image.fromarray(glow_of(t.px), 'RGBA').save(os.path.join(TEX, f'tattoo_{node}_glow.png'))
    for fn in (item_chain_link, item_ink, item_coupon, item_book, item_thread, item_card, item_knuckles):
        fn()
    item_models()
    print('wrote gear, chains,', len(TATTOOS), 'tattoos, 7 items')
    if '--preview' in sys.argv:
        dst = os.path.join(HERE, '..', 'run-tour', 'gifs')
        os.makedirs(dst, exist_ok=True)
        for name, (skin, ppath) in out.items():
            preview(name, skin, ppath, os.path.join(A, 'models', 'entity', name + '_parts.json'), os.path.join(dst, f'mid_{name}.png'))


if __name__ == '__main__':
    main()
