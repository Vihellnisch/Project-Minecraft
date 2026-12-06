"""Both Heathcliffs, after their Limbus sprites and art (_ref/wildhunt, reference only, all painted here):

  heathcliff          the LCB Sinner: white shirt, sleeves rolled up over scarred forearms, red tie, black suspender harness,
                      ID badge, dark grey-green trousers, black shoes; messy short brown hair, a scowl.
  wild_hunt           the Wild Hunt: long tangled brown hair, stubble, a scar over the nose, a black eyepatch over his left eye;
                      a long dark leather greatcoat buckled across the chest, a shaggy grey fur scarf, a long tattered pale scarf
                      tail, a chain over the shoulder, black gloves, boots.

Each is a PlayerModel (wide arms) skin, declared 64x64 and painted at 128x128 (two pixels a unit, the art bar), plus extra
parts on their own 128x128 sheet (hair, fur scarf, scarf tail, coat skirt, eyepatch, tie), written as a JSON spec that the
game builds its model parts from (models/entity/<name>_parts.json: Java model space, y down, each part on a PlayerModel part).
Also writes tools/blockbench/<name>.bbmodel to look at (and the wild_hunt riding Dullahan: wild_hunt_riding.bbmodel).
Run from the project folder: python tools/gen_heathcliff.py
"""
import base64
import io
import json
import math
import os
import uuid

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
TEX = os.path.join(A, 'textures', 'entity', 'heathcliff')
K = 2                       # pixels per unit
RNG = np.random.default_rng(1070)


def hexc(h):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255)


def sh(c, d):
    return tuple(int(max(0, min(255, v + d))) for v in c)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Sheet:
    def __init__(self, units=64):
        self.n = units * K
        self.px = np.zeros((self.n, self.n, 4), np.uint8)

    def put(self, x, y, c, a=255):
        if 0 <= x < self.n and 0 <= y < self.n:
            self.px[y, x] = (*c, a)

    def clear(self, x, y):
        if 0 <= x < self.n and 0 <= y < self.n:
            self.px[y, x] = 0

    def box(self, u, v, w, h, d, paint):
        """A box laid out the usual way at (u, v) units, w x h x d units, painted at K px a unit. paint(face, x, y, W, H) ->
        colour, (colour, alpha) or None to leave transparent. Faces: 'top','bottom','right','front','left','back' (the
        entity's right is the 'right' face; on 'front', x 0 is the entity's right side)."""
        u, v, w, h, d = (int(round(t * K)) for t in (u, v, w, h, d))
        faces = {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
                 'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}
        for f, (x0, y0, W, H) in faces.items():
            for y in range(H):
                for x in range(W):
                    c = paint(f, x, y, W, H)
                    if c is None:
                        continue
                    if len(c) == 2 and isinstance(c[0], tuple):
                        self.put(x0 + x, y0 + y, c[0], c[1])
                    else:
                        self.put(x0 + x, y0 + y, c)

    def save(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        Image.fromarray(self.px, 'RGBA').save(path)
        return path


def noise(x, y, seed=0):
    return ((math.sin(x * 12.9898 + y * 78.233 + seed * 37.719) * 43758.5453) % 1.0)


# ------------------------------------------------------------------------------------------------- palettes
SKIN = hexc(0xCF9F82)
SKIN_D, SKIN_DD, SKIN_L = hexc(0xB7896E), hexc(0x9A6F59), hexc(0xDDB094)
HAIR, HAIR_D, HAIR_DD, HAIR_L = hexc(0x5A3B28), hexc(0x3E281B), hexc(0x261811), hexc(0x7E573C)
SCAR = hexc(0xE0A8A0)
EYE_W, IRIS, IRIS_D = hexc(0xEEE8E2), hexc(0x4E3A2C), hexc(0x1C130D)
BLACK, BLACK_L = hexc(0x141416), hexc(0x2A2A2E)

COAT, COAT_D, COAT_DD, COAT_L, COAT_LL = hexc(0x3E2C21), hexc(0x2C1F17), hexc(0x1C140F), hexc(0x55402F), hexc(0x6C533E)
STRAP, STRAP_L = hexc(0x1E1612), hexc(0x352820)
METAL, METAL_D, METAL_L = hexc(0x8A8C92), hexc(0x4E5056), hexc(0xC4C6CC)
FUR, FUR_D, FUR_DD, FUR_L = hexc(0x77736E), hexc(0x56524E), hexc(0x3A3734), hexc(0x9C9893)
CLOTH, CLOTH_D, CLOTH_L = hexc(0x3A2E28), hexc(0x261E1A), hexc(0x52443B)
GLOVE, GLOVE_L = hexc(0x16141A), hexc(0x2C2A32)
TROUSER, TROUSER_D = hexc(0x2C2725), hexc(0x1E1A19)
BOOT, BOOT_L = hexc(0x1A1512), hexc(0x30261F)

SHIRT, SHIRT_D, SHIRT_DD, SHIRT_L = hexc(0xE6E3DC), hexc(0xC6C2B8), hexc(0x9E9A90), hexc(0xF6F4EE)
TIE, TIE_D, TIE_L = hexc(0x8C1C1E), hexc(0x5E1012), hexc(0xB03234)
SLACKS, SLACKS_D, SLACKS_L = hexc(0x37403B), hexc(0x262D29), hexc(0x4A544E)
SHOE = hexc(0x141214)


def leather(x, y, seed, base=COAT, dark=COAT_D, light=COAT_L):
    """Worn leather: broad soft folds (a few pixels wide), a rare scuff, a gentle grain."""
    fold = math.sin(x * 0.9 + math.sin(y * 0.21 + seed) * 1.4 + seed)
    c = base if abs(fold) < 0.55 else (light if fold > 0 else dark)
    n = noise(x, y, seed)
    if n > 0.985:
        c = sh(c, 14)
    elif n < 0.012:
        c = sh(c, -12)
    return sh(c, int((noise(x // 3, y // 4, seed + 3) - 0.5) * 6))


def hair_strands(x, y, seed, base=HAIR, dark=HAIR_D, light=HAIR_L):
    """Hair in soft clusters two pixels wide and three tall (a hint of falling locks), three tones, a darker pixel where
    clusters meet: the clean community-skin look (the user's reference skins)."""
    off = int(noise(x // 2, 0, seed) * 3)
    t = noise(x // 2, (y + off) // 3, seed)
    c = dark if t < 0.3 else (light if t > 0.85 else base)
    if x % 2 == 1 and (y + off) % 3 == 2 and noise(x, y, seed + 1) > 0.55:
        c = mix(c, HAIR_DD, 0.5)
    return c


def fur(x, y, seed):
    """Shaggy fur in clumps: each 3x3 tuft lit from the top left and shadowed at its bottom right, tufts offset row to row."""
    cx = (x + (y // 3) % 2 * 1) // 3
    cy = y // 3
    lx, ly = (x + (y // 3) % 2 * 1) % 3, y % 3
    tone = noise(cx, cy, seed)
    base = FUR if tone < 0.45 else (FUR_L if tone > 0.8 else FUR_D)
    if lx + ly == 0:
        return sh(base, 22)
    if lx + ly >= 3:
        return mix(base, FUR_DD, 0.55)
    return base




# ------------------------------------------------------------------------------------------------- hand-drawn faces
# 16 x 16, row by row; x 0 is HIS right (the viewer's left). Letters:
#  H hair  h hair dark  D hair darkest  L hair light       S skin  s skin shadow  d deep shadow  l skin light
#  B brow  E lash line  W eye white  w eye white shaded  I iris  P pupil  G glint
#  K eyepatch  k patch sheen  T patch strap   N nose shadow  n nostril   M lip line  m lower lip  C scar  X stubble
FACE_PAL = {}
WH_FACE = [  # (the minimal style of good community skins: no nose, tiny mouth, two-tone eyes, hair over the top half)
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHhSHHHHSSHHHHH",
    "HHTTSSSSSSSSShHH",
    "HHSSTTSSSSSSSSHH",
    "HHSSSSTTSSSSSSHH",
    "HHBBBBSSTTKKKKHH",
    "HHWWPPSSSKKKKKkH",
    "HHWWIISSSKKKKkkH",
    "HHsSSSSSSSKKKKHH",
    "HHsSSSSMMSSSSsHH",
    "HHsXSSSSSSSSXsHH",
    "HHssXXSSSSXXssHH",
]
# Erlking Heathcliff (the boss, _ref/erlking): the Wild Hunt's face without the eyepatch: both eyes
ER_FACE = WH_FACE[:6] + [
    "HHSSSSSSSSSSShHH",
    "HHSSSSSSSSSSSSHH",
    "HHSSSSSSSSSSSSHH",
    "HHBBBBSSSSBBBBHH",
    "HHWWPPSSSSPPWWHH",
    "HHWWIISSSSIIWWHH",
    "HHsSSSSSSSSSSsHH",
] + WH_FACE[13:]
HB_FACE = [
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHhHHHHhHHHHH",
    "HHhSSHHSSHHSShHH",
    "HhSSSSSSSSSSSShH",
    "sSSSSSSSSSSSSSSs",
    "sBBBSSSSSSSSBBBs",
    "sSSBBBSSSSBBBSSs",
    "sSWWPPSSSSPPWWSs",
    "sSWWIISSSSIIWWSs",
    "sSSSSSSSSSSSSSSs",
    "sSSSSSSMMSSSSSSs",
    "sSSSSSSSSSSSSSSs",
    "ssSSSSSSSSSSSSss",
]


def face_pal():
    return {'H': HAIR, 'h': HAIR_D, 'D': HAIR_DD, 'L': HAIR_L, 'S': SKIN, 's': SKIN_D, 'd': SKIN_DD, 'l': SKIN_L,
            'B': HAIR_DD, 'E': hexc(0x22160F), 'W': hexc(0xE6E0DA), 'w': hexc(0xC9BFB6), 'I': hexc(0x5A4232), 'P': hexc(0x2E2018),
            'G': hexc(0xFFFFFF), 'K': hexc(0x101012), 'k': hexc(0x8E9096), 'T': hexc(0x181618), 'N': SKIN_D, 'n': hexc(0x9A6C58),
            'M': hexc(0x9A6A56), 'm': hexc(0xD2A08C), 'C': hexc(0xE8C0A8), 'X': hexc(0xB48468)}


def face_px(grid, x, y):
    ch = grid[y][x]
    c = face_pal()[ch]
    if ch in 'Hh':
        c = hair_block(x, y, 5)
        return c if ch == 'H' else mix(c, HAIR_DD, 0.4)
    return c


def hair_block(x, y, seed):
    """Hair in soft 2x2 clusters, three tones, a darker pixel where clusters meet (the community-skin look)."""
    t = noise(x // 2, y // 2, seed)
    c = HAIR_D if t < 0.3 else (HAIR_L if t > 0.85 else HAIR)
    if x % 2 == 1 and y % 2 == 1 and noise(x, y, seed + 1) > 0.6:
        c = mix(c, HAIR_DD, 0.5)
    return c


# ===================================================================================================== Wild Hunt skin
def wh_head(f, x, y, W, H):
    if f == 'top':
        return hair_strands(x, y, 1)
    if f == 'bottom':
        return SKIN_D
    if f == 'back':
        return hair_strands(x, y, 2)
    if f in ('right', 'left'):
        # long hair down the sides; an ear glimpsed low at the front edge
        edge = x if f == 'left' else W - 1 - x          # 0 at the front edge
        if edge < 3 and 7 <= y <= 11:
            return SKIN_D if edge == 0 else SKIN
        return hair_strands(x, y, 3 if f == 'left' else 4)
    return face_px(WH_FACE, x, y)


def wh_hat(f, x, y, W, H):
    """The outer head layer: hair volume, ragged; the bangs falling unevenly over the forehead."""
    if f == 'bottom':
        return None
    if f == 'front':
        # short bangs in two-pixel clumps (the forehead and the strap stay visible); long locks framing the face
        reach = 4 + (2 if noise(x // 2, 0, 11) > 0.55 else 0)
        if x <= 1 or x >= 14:
            reach = 16
        if y < reach:
            return hair_block(x, y, 12)
        return None
    if f in ('right', 'left'):
        edge = x if f == 'left' else W - 1 - x
        if edge < 2 and 7 <= y <= 10:
            return None
        return hair_strands(x, y, 15)
    if f == 'back':
        return hair_strands(x, y, 15)
    return hair_strands(x, y, 17)


VEST, VEST_D, VEST_L = hexc(0x2E2622), hexc(0x221B18), hexc(0x40352F)


def wh_body(f, x, y, W, H):
    """Under the open coat: a dark fitted vest with three buckled straps across the chest, the belt with its silver buckle,
    dark trousers below. (Mostly seen down the middle, between the coat's panels.)"""
    if f in ('top', 'bottom'):
        return VEST_D
    if y >= 20:
        k = min(x, W - 1 - x)
        return TROUSER_D if k == 0 else TROUSER
    c = VEST if (x + y // 3) % 6 else VEST_D
    if f == 'front':
        if x in (7, 8):
            c = VEST_D                                     # the vest's centre seam
        for sy in (5, 9, 13):                              # straps, buckled off-centre
            if sy <= y <= sy + 1:
                c = STRAP if y == sy + 1 else STRAP_L
                if 9 <= x <= 10:
                    c = METAL_L if (x == 9 and y == sy) else (METAL_D if y == sy + 1 else METAL)
        if 17 <= y <= 19:                                  # the belt, a square silver buckle
            c = BLACK if y != 17 else STRAP_L
            if 7 <= x <= 9:
                c = METAL_L if y == 17 or x == 7 else (METAL if x == 9 else BLACK)
    elif 17 <= y <= 19:
        c = BLACK
    return c


def chain_px(x, y, x0, y0, x1, y1, width=1.6):
    """A chain of oval links along a line: (colour or None)."""
    dx, dy = x1 - x0, y1 - y0
    L = math.hypot(dx, dy)
    t = ((x - x0) * dx + (y - y0) * dy) / (L * L)
    if t < 0 or t > 1:
        return None
    d = abs((x - x0) * dy - (y - y0) * dx) / L
    if d > width:
        return None
    link = int(t * L / 2.2)
    edge = d > width - 0.7
    if link % 2 == 0:
        return METAL_D if edge else (METAL_L if (int(t * L * 2) % 3 == 0) else METAL)
    return METAL_D if d < 0.6 else METAL


def wh_jacket(f, x, y, W, H):
    """The greatcoat, hanging open from collar to hem (the outer body layer): on the front only its two panels at the sides,
    4 px each, their front edges a dark seam with a lighter lapel line; whole on the sides and back. Chains hang down both
    lapels. The panels are as wide as the skirt's flaps below, so the opening runs straight from the collar to the hem."""
    if f in ('top', 'bottom'):
        return None
    c = leather(x, y, 20)
    if f == 'front':
        edge = x if x < 8 else W - 1 - x                  # 0 at the coat's outer side
        if edge > 3:
            return None                                    # the open front: the vest shows
        if edge == 3:
            c = COAT_DD                                    # the coat's front edge
        elif edge == 2 and y < 9:
            c = COAT_LL                                    # the lapel's turned-back line
        # chains hanging down each lapel, a loop at the bottom
        ch = chain_px(x, y, 1.5 if x < 8 else 14.5, 0, 1.5 if x < 8 else 14.5, 15, 1.5)
        if ch:
            return ch
        return c
    if f == 'back':
        if x in (7, 8) and y > 15:
            c = COAT_DD                                    # the back vent
        if 17 <= y <= 18:
            c = STRAP                                      # the coat's back belt
        return c
    return c


def wh_arm(f, x, y, W, H, left):
    if f == 'top':
        return COAT_D
    if f == 'bottom':
        return GLOVE
    # coat sleeve, a turned-back cuff, black gloves
    if y >= H - 6:
        c = GLOVE if (x + y) % 5 else GLOVE_L
        if y == H - 6:
            c = BLACK
        return c
    if H - 9 <= y < H - 6:
        return COAT_L if y == H - 9 else (COAT if y == H - 8 else COAT_D)
    c = leather(x, y, 30 + left)
    if y < 2:
        c = COAT_D                                         # the shoulder seam
    return c


def wh_sleeve(f, x, y, W, H, left):
    """Outer arm layer: a strap round the upper arm, the cuff's edge standing out."""
    if f in ('top', 'bottom'):
        return None
    if 6 <= y <= 7:
        return STRAP if y == 7 else STRAP_L
    if y == H - 9:
        return COAT_LL
    return None


def wh_leg(f, x, y, W, H, left):
    if f == 'top':
        return TROUSER
    if f == 'bottom':
        return BOOT
    if y >= 12:
        c = BOOT if (x + int(noise(x, y, 40) * 3)) % 4 else BOOT_L
        if y in (14, 19):
            c = STRAP_L
        if y == H - 1:
            c = BLACK
        return c
    k = min(x, W - 1 - x)
    c = TROUSER_D if k == 0 else TROUSER
    if not left and 5 <= y <= 6:
        c = STRAP if y == 6 else STRAP_L                   # the strap round his right thigh
        if f == 'front' and 3 <= x <= 4:
            c = METAL_D
    return c


def wild_hunt_skin():
    s = Sheet()
    s.box(0, 0, 8, 8, 8, wh_head)
    s.box(32, 0, 8, 8, 8, wh_hat)
    s.box(16, 16, 8, 12, 4, wh_body)
    s.box(16, 32, 8, 12, 4, wh_jacket)
    s.box(40, 16, 4, 12, 4, lambda f, x, y, W, H: wh_arm(f, x, y, W, H, 0))
    s.box(40, 32, 4, 12, 4, lambda f, x, y, W, H: wh_sleeve(f, x, y, W, H, 0))
    s.box(32, 48, 4, 12, 4, lambda f, x, y, W, H: wh_arm(f, x, y, W, H, 1))
    s.box(48, 48, 4, 12, 4, lambda f, x, y, W, H: wh_sleeve(f, x, y, W, H, 1))
    s.box(0, 16, 4, 12, 4, lambda f, x, y, W, H: wh_leg(f, x, y, W, H, 0))
    s.box(16, 48, 4, 12, 4, lambda f, x, y, W, H: wh_leg(f, x, y, W, H, 1))
    return s


# ===================================================================================================== Wild Hunt parts
def ragged(y, H, x, seed, depth=3):
    """True where a ragged bottom edge has eaten into a strip."""
    return y >= H - 1 - int(noise(x, 0, seed) * depth)


def wild_hunt_parts():
    """(sheet, parts). Parts in Java model space relative to their PlayerModel parent's pivot (y down, front -z)."""
    s = Sheet()
    parts = []

    def part(name, parent, pivot, boxes, rot=(0, 0, 0)):
        parts.append({'name': name, 'parent': parent, 'pivot': list(pivot), 'rot': list(rot), 'boxes': boxes})

    # (his hair is shoulder length in the game: the head's hair layer ends just above the scarf, so no long-hair parts)
    # --- the eyepatch, raised a hair off the face
    s.box(44, 0, 2.5, 2, 0.5, lambda f, x, y, W, H: BLACK_L if (x + y) % 4 == 0 else BLACK)
    part('eyepatch', 'head', (0, 0, 0), [{'uv': [44, 0], 'from': [0.6, -3.4, -4.45], 'size': [2.5, 2, 0.5]}])
    # --- the grey scarf: one clean, solid wrap round his neck (no cut-out holes or loose tufts: those read as chipped),
    # soft fold bands where it winds round, and the knot's fold hanging at the front
    def wrap(f, x, y, W, H):
        if f in ('top', 'bottom'):
            return FUR_D if f == 'bottom' else FUR
        band = (y + (x // 5)) % 4                          # the turns of the wrap, slightly offset across
        c = FUR_L if band == 0 else (FUR_D if band == 3 else FUR)
        return c
    s.box(0, 12, 11, 4.5, 7.5, wrap)
    part('fur_scarf', 'body', (0, 0, 0), [{'uv': [0, 12], 'from': [-5.5, -2.2, -3.75], 'size': [11, 4.5, 7.5]}])
    s.box(40, 12, 5, 4, 2, wrap)
    part('fur_puff', 'body', (0, 0, 0), [{'uv': [40, 12], 'from': [-3.0, 1.8, -4.2], 'size': [5, 4, 2]}], rot=(-0.08, 0, 0.06))
    # --- the scarf tail: a long tattered pale strip off his right shoulder, streaming behind; three links that sway
    # the scarf's loose end, streaming from his right shoulder: the same grey scarf as the wrap (same colours and fold
    # bands, a touch darker as it's in its shadow), wide and thick; three links that sway; only its very end is torn
    def tail(f, x, y, W, H, last):
        if last and f in ('front', 'back') and y >= H - 2 - int(noise(x // 2, 2, 71) * 3):
            return None
        # folds run along its length, as streaming cloth's do: darker at the edges, a lit ridge and a shadowed crease
        if f in ('left', 'right', 'top', 'bottom'):
            return FUR_DD
        k = min(x, W - 1 - x)
        c = FUR_DD if k == 0 else FUR_D
        if x == W // 2 - 1:
            c = FUR
        elif x == W // 2 + 1:
            c = mix(FUR_D, FUR_DD, 0.5)
        return c
    for k in range(3):
        s.box(k * 10, 40, 3.5, 6, 0.8, lambda f, x, y, W, H, k=k: tail(f, x, y, W, H, k == 2))
    part('scarf_1', 'body', (-2.2, -1.0, 3.4), [{'uv': [0, 40], 'from': [-1.75, 0, 0], 'size': [3.5, 6, 0.8]}], rot=(0.75, 0, 0.05))
    part('scarf_2', 'scarf_1', (0, 6, 0), [{'uv': [10, 40], 'from': [-1.75, 0, 0], 'size': [3.5, 6, 0.8]}], rot=(0.25, 0, 0))
    part('scarf_3', 'scarf_2', (0, 6, 0), [{'uv': [20, 40], 'from': [-1.75, 0, 0], 'size': [3.5, 6, 0.8]}], rot=(0.2, 0, 0))
    # --- the coat's skirt: carries the coat (the body's outer layer, 0.25 out) on down each leg at the same thickness, to
    # below the knee, the hem frayed, open at the front, split at the back
    def skirt(f, x, y, W, H, seed, right):
        if f in ('top', 'bottom'):
            return None
        inner = 'left' if right else 'right'
        if f == inner:
            return None                                   # nothing between the legs
        if f == 'front':
            # the coat hangs open: only the outer flap covers the front of each leg, its edge a darker seam
            edge = x if right else W - 1 - x               # 0 at the outer side
            if edge > 3 + int(y * 0.15):
                return None
            if edge == 3 + int(y * 0.15):
                return COAT_DD
        # a clean hem: a darker worn edge, a little uneven, no holes cut out of it
        if y >= H - 1 - (1 if noise(x // 2, 1, seed) > 0.5 else 0):
            return COAT_DD
        if f == 'back' and x == (W - 1 if right else 0):
            return COAT_DD
        c = leather(x, y, seed)
        if f == 'front':
            if right and x == 1 and y % 6 == 2:
                c = COAT_LL                                # small rivets down the right flap (as in his art)
            if not right and x == W - 3 and y % 2 == 0 and y > 4:
                c = COAT_L                                 # a stitched seam down the left flap
        return c
    for i, side in enumerate(('r', 'l')):
        u = 0 + i * 20
        s.box(u, 24, 4, 9.5, 4, lambda f, x, y, W, H, i=i: skirt(f, x, y, W, H, 80 + i, i == 0))
        part(f'skirt_{side}', 'right_leg' if side == 'r' else 'left_leg', (0, 0, 0),
             [{'uv': [u, 24], 'from': [-2, 0, -2], 'size': [4, 9.5, 4], 'inflate': 0.25}])
    return s, parts


# ===================================================================================================== base Heathcliff
def hb_head(f, x, y, W, H):
    if f in ('top', 'back'):
        return hair_strands(x, y, 101, HAIR, HAIR_D, HAIR_L)
    if f == 'bottom':
        return SKIN_D
    if f in ('right', 'left'):
        # hair over the side and down to the nape; the ear and a strip of skin in front of it, low at the front
        edge = x if f == 'left' else W - 1 - x            # 0 at the front edge
        if edge < 5 and y >= 7:
            if 1 <= edge <= 3 and 8 <= y <= 11:
                return SKIN_D if edge in (1, 3) else SKIN   # the ear
            return SKIN if edge < 1 or y > 11 else SKIN_D
        if y > 12 and edge >= 5:
            return SKIN_D                                   # the nape below the hair
        return hair_strands(x, y, 103)
    return face_px(HB_FACE, x, y)


def hb_hat(f, x, y, W, H):
    """Messy short hair: tufts sticking out over the forehead and round the crown."""
    if f == 'bottom':
        return None
    if f == 'front':
        reach = 3 + (2 if noise(x // 2, 1, 110) > 0.5 else 0)
        return hair_block(x, y, 111) if y < reach else None
    if f in ('right', 'left'):
        return hair_strands(x, y, 112) if y < 6 + int(noise(x, 2, 113) * 3) else None
    if f == 'back':
        return hair_strands(x, y, 114) if y < 12 + int(noise(x, 3, 115) * 3) else None
    return hair_strands(x, y, 116)


def shirt(x, y, seed):
    fold = math.sin(x * 0.75 + math.sin(y * 0.2) * 1.2)
    return SHIRT if abs(fold) < 0.6 else (SHIRT_L if fold > 0 else SHIRT_D)


def hb_body(f, x, y, W, H):
    if f in ('top', 'bottom'):
        return SHIRT_D
    c = shirt(x, y, 120)
    if f == 'front':
        # the collar points, the tie, the buttons; the harness straps over the shoulders; the badge on his left chest; the belt
        if y <= 1 and (x <= 6 or x >= 9):
            c = SHIRT_L if y == 0 else SHIRT_D
        if 7 <= x <= 8 and y <= 17:
            c = TIE_L if x == 7 else TIE
            if y <= 1:
                c = TIE_D
            if y == 17:
                c = TIE_D
        if x in (3, 12) and y <= 18:
            c = BLACK if y % 6 else METAL
        if 6 <= y <= 7 and 2 <= x <= 13 and not (7 <= x <= 8):
            c = BLACK
        if 10 <= x <= 12 and 9 <= y <= 12:
            c = (SHIRT_L if y > 9 else hexc(0x6F7A88)) if not (x == 11 and y == 11) else hexc(0x2A3240)
        if 18 <= y <= 19:
            c = BLACK if not (6 <= x <= 9) else (METAL if y == 18 else METAL_D)
        if y >= 20:
            c = SLACKS if (x * 3) % 7 else SLACKS_D
    if f == 'back':
        if x in (3, 12) or (x + y) in (14, 15):
            c = BLACK
        if 18 <= y <= 19:
            c = BLACK
        if y >= 20:
            c = SLACKS
    if f in ('right', 'left'):
        if 18 <= y <= 19:
            c = BLACK
        if y >= 20:
            c = SLACKS
    return c


def hb_arm(f, x, y, W, H, left):
    if f == 'top':
        return SHIRT_D
    if f == 'bottom':
        return SKIN_D
    # the sleeve rolled up above the elbow, a thick rolled cuff, scarred forearms, hands
    if y < 8:
        return shirt(x, y, 130 + left)
    if 8 <= y <= 10:
        return SHIRT_L if y == 8 else (SHIRT if y == 9 else SHIRT_DD)
    c = SKIN if (x + left) % 5 else SKIN_D
    if y >= H - 5:
        c = SKIN if y < H - 1 else SKIN_D
    scars = ((2, 13, 5, 16), (1, 18, 4, 17)) if left else ((4, 12, 1, 15), (3, 17, 6, 19), (0, 20, 2, 19))
    for (x0, y0, x1, y1) in scars:
        if f in ('front', 'back') and min(y0, y1) <= y <= max(y0, y1) and abs((x - x0) * (y1 - y0) - (y - y0) * (x1 - x0)) < 2.0                 and min(x0, x1) <= x <= max(x0, x1):
            c = SCAR
    return c


def hb_leg(f, x, y, W, H, left):
    if f == 'top':
        return SLACKS
    if f == 'bottom':
        return SHOE
    if y >= H - 3:
        return SHOE if y < H - 1 or x % 3 else BLACK
    # straight vertical shading (anything slanted reads as a lean from afar): darker at the leg's edges, a pressed crease
    # down the middle of the front, mirrored left to right
    k = min(x, W - 1 - x)
    c = SLACKS_D if k == 0 else SLACKS
    if f == 'front' and x in (W // 2 - 1, W // 2) and (x == W // 2 - 1) != bool(left):
        c = SLACKS_L
    return c


def heathcliff_skin():
    s = Sheet()
    s.box(0, 0, 8, 8, 8, hb_head)
    s.box(32, 0, 8, 8, 8, hb_hat)
    s.box(16, 16, 8, 12, 4, hb_body)
    s.box(40, 16, 4, 12, 4, lambda f, x, y, W, H: hb_arm(f, x, y, W, H, 0))
    s.box(32, 48, 4, 12, 4, lambda f, x, y, W, H: hb_arm(f, x, y, W, H, 1))
    s.box(0, 16, 4, 12, 4, lambda f, x, y, W, H: hb_leg(f, x, y, W, H, 0))
    s.box(16, 48, 4, 12, 4, lambda f, x, y, W, H: hb_leg(f, x, y, W, H, 1))
    return s


def heathcliff_parts():
    s = Sheet()
    parts = []
    # the tie hanging a hair off his shirt, its knot at the collar
    s.box(0, 0, 1.6, 7, 0.4, lambda f, x, y, W, H: TIE_D if y < 2 else (TIE_L if x == 0 else TIE))
    parts.append({'name': 'tie', 'parent': 'body', 'pivot': [0, 0, 0], 'rot': [0, 0, 0],
                  'boxes': [{'uv': [0, 0], 'from': [-0.8, 0.3, -2.45], 'size': [1.6, 7, 0.4]}]})
    # messy hair spikes sticking out of the crown
    for i, (x, z, rx, rz) in enumerate(((-2.4, -3.0, -1.0, -0.6), (1.2, -3.2, -1.1, 0.5), (-0.4, -1.2, -0.7, -0.2), (2.8, 0.2, -0.3, 1.0), (-3.1, 0.0, -0.2, -1.0))):
        u = 8 + i * 6
        s.box(u, 0, 1.4, 1.8, 1.4, lambda f, x_, y, W, H, i=i: None if f == 'bottom' else hair_strands(x_, y, 140 + i))
        parts.append({'name': f'spike_{i}', 'parent': 'head', 'pivot': [x, -8.0, z], 'rot': [rx, 0, rz],
                      'boxes': [{'uv': [u, 0], 'from': [-0.7, -1.6, -0.7], 'size': [1.4, 1.8, 1.4]}]})
    return s, parts


# ===================================================================================================== spec and Blockbench
PLAYER = {  # name: (pivot, [(uv, from, size, inflate, layer)])
    'head': ((0, 0, 0), [((0, 0), (-4, -8, -4), (8, 8, 8), 0.0), ((32, 0), (-4, -8, -4), (8, 8, 8), 0.5)]),
    'body': ((0, 0, 0), [((16, 16), (-4, 0, -2), (8, 12, 4), 0.0), ((16, 32), (-4, 0, -2), (8, 12, 4), 0.25)]),
    'right_arm': ((-5, 2, 0), [((40, 16), (-3, -2, -2), (4, 12, 4), 0.0), ((40, 32), (-3, -2, -2), (4, 12, 4), 0.25)]),
    'left_arm': ((5, 2, 0), [((32, 48), (-1, -2, -2), (4, 12, 4), 0.0), ((48, 48), (-1, -2, -2), (4, 12, 4), 0.25)]),
    'right_leg': ((-1.9, 12, 0), [((0, 16), (-2, 0, -2), (4, 12, 4), 0.0), ((0, 32), (-2, 0, -2), (4, 12, 4), 0.25)]),
    'left_leg': ((1.9, 12, 0), [((16, 48), (-2, 0, -2), (4, 12, 4), 0.0), ((0, 48), (-2, 0, -2), (4, 12, 4), 0.25)]),
}


def uid():
    return str(uuid.uuid4())


def png_b64(path):
    return 'data:image/png;base64,' + base64.b64encode(open(path, 'rb').read()).decode()


def bb_cube(name, frm, size, inflate, uv, tex, pivot_abs, rot=(0, 0, 0)):
    """Java absolute (y down, model's front -z, +x his left) -> Blockbench (y up from the feet at 24, x mirrored)."""
    x0, y0, z0 = frm
    w, h, d = size
    bfrom = [-(x0 + w), 24 - (y0 + h), z0]
    bto = [-x0, 24 - y0, z0 + d]
    u, v = uv
    faces = {
        'north': [u + d, v + d, u + d + w, v + d + h], 'east': [u, v + d, u + d, v + d + h],
        'south': [u + d + w + d, v + d, u + 2 * d + 2 * w, v + d + h], 'west': [u + d + w, v + d, u + 2 * d + w, v + d + h],
        'up': [u + d + w, v + d, u + d, v], 'down': [u + d + 2 * w, v, u + d + w, v + d]}
    return {'name': name, 'box_uv': True, 'rescale': False, 'locked': False, 'render_order': 'default', 'allow_mirror_modeling': True,
            'from': bfrom, 'to': bto, 'autouv': 0, 'color': 0, 'inflate': inflate, 'origin': [-pivot_abs[0], 24 - pivot_abs[1], pivot_abs[2]],
            'rotation': [-math.degrees(rot[0]), math.degrees(rot[1]), -math.degrees(rot[2])], 'uv_offset': [u, v],
            'faces': {k: {'uv': r, 'texture': tex} for k, r in faces.items()}, 'type': 'cube', 'uuid': uid()}


def write_bbmodel(name, skin_path, parts_path, parts, extra_groups=None, extra_textures=None, extra_elements=None, anims=None):
    elements, outliner = [], []
    groups = {}
    for pname, (piv, boxes) in PLAYER.items():
        g = {'name': pname, 'origin': [-piv[0], 24 - piv[1], piv[2]], 'rotation': [0, 0, 0], 'uuid': uid(), 'export': True,
             'isOpen': False, 'visibility': True, 'children': []}
        for i, (uv, frm, size, inf) in enumerate(boxes):
            frm_abs = tuple(piv[k] + frm[k] for k in range(3))
            c = bb_cube(f'{pname}_{"base" if i == 0 else "layer"}', frm_abs, size, inf, uv, 0, piv)
            elements.append(c)
            g['children'].append(c['uuid'])
        groups[pname] = (g, piv, (0, 0, 0))
        outliner.append(g)
    for p in parts:
        pg, ppiv, _ = groups[p['parent']]
        piv_abs = tuple(ppiv[k] + p['pivot'][k] for k in range(3))
        g = {'name': p['name'], 'origin': [-piv_abs[0], 24 - piv_abs[1], piv_abs[2]],
             'rotation': [-math.degrees(p['rot'][0]), math.degrees(p['rot'][1]), -math.degrees(p['rot'][2])],
             'uuid': uid(), 'export': True, 'isOpen': False, 'visibility': True, 'children': []}
        for b in p['boxes']:
            frm_abs = tuple(piv_abs[k] + b['from'][k] for k in range(3))
            c = bb_cube(p['name'], frm_abs, b['size'], b.get('inflate', 0.0), b['uv'], 1, piv_abs)
            elements.append(c)
            g['children'].append(c['uuid'])
        pg['children'].append(g)
        groups[p['name']] = (g, piv_abs, p['rot'])
    textures = []
    for i, (path, nm) in enumerate(((skin_path, name + '.png'), (parts_path, name + '_parts.png'))):
        textures.append({'path': os.path.abspath(path), 'name': nm, 'folder': '', 'namespace': '', 'id': str(i), 'group': '',
                         'width': 128, 'height': 128, 'uv_width': 64, 'uv_height': 64, 'particle': False, 'use_as_default': False,
                         'layers_enabled': False, 'sync_to_project': '', 'render_mode': 'default', 'render_sides': 'auto',
                         'pbr_channel': 'color', 'frame_time': 1, 'frame_order_type': 'loop', 'frame_order': '', 'frame_interpolate': False,
                         'visible': True, 'internal': True, 'saved': True, 'uuid': uid(), 'source': png_b64(path)})
    if extra_textures:
        textures += extra_textures
    if extra_elements:
        elements += extra_elements
    if extra_groups:
        outliner += extra_groups
    model = {'meta': {'format_version': '4.10', 'model_format': 'free', 'box_uv': True}, 'name': name, 'model_identifier': name,
             'visible_box': [1, 2, 0], 'variable_placeholders': '', 'variable_placeholder_buttons': [], 'timeline_setups': [],
             'unhandled_root_fields': {}, 'resolution': {'width': 64, 'height': 64}, 'elements': elements, 'outliner': outliner,
             'textures': textures, 'animations': anims or []}
    out = os.path.join(HERE, 'blockbench', name + '.bbmodel')
    json.dump(model, open(out, 'w'), separators=(',', ':'))
    return out, groups


# ===================================================================================================== the player's gear
# Worn as the Wild Hunt Identity over the player's own skin, like armour: the same PlayerModel layout, drawn on a model
# inflated past the player's own layers (GEAR_INNER for the 'base' boxes, GEAR_OUTER for the 'layer' boxes). The clothes are
# the Wild Hunt's (vest, open greatcoat, sleeves, gloves, trousers, boots); on the head only the eyepatch and its strap, so
# the player keeps their own face and hair. Parts: his, with the skirt and the eyepatch moved out past the inflation.
GEAR_INNER, GEAR_OUTER = 0.3, 0.55


# Where the patch sits (front face px, 16 x 16, x 0 at the wearer's right): the default covers the left eye. In game the
# player moves it (the eyepatch editor) and the strap is routed the same way from wherever it is.
PATCH = (9, 7, 14, 11)          # x0, y0, x1, y1 inclusive (most skins have their eyes on face rows 8-9 here)


def strap_rows(patch=PATCH):
    """The strap as one loop round the head: up from the patch's top inner corner across the forehead to the right edge,
    round the right side and the back, and along the left side into the patch's outer edge. Returns
    (front line (x0, y0, x1, y1), right-side rows (front, back), left-side rows (front, back), back row)."""
    x0, y0, x1, y1 = patch
    high = max(2, y0 - 4)                                # where it leaves the front on the right
    low = (y0 + y1) // 2                                 # where it leaves the patch on the left
    back = (high + low) / 2
    return (x0, y0, 0, high), (high, back), (low, back), back


def gear_head(f, x, y, W, H, patch=PATCH):
    """The head's outer gear box: just the eyepatch and its strap, one connected loop round the head."""
    STRAP_C = hexc(0x181618)
    (fx0, fy0, fx1, fy1), (rf, rb), (lf, lb), brow = strap_rows(patch)
    px0, py0, px1, py1 = patch
    if f == 'front':
        if px0 <= x <= px1 and py0 <= y <= py1:
            corner = (x in (px0, px1)) and (y in (py0, py1))
            if corner:
                return None                              # rounded corners
            if x == px1 - 1 and y == py0 + 1:
                return hexc(0x3A3A40)                    # a sheen
            if x == px1 and y in (py0 + 1, py0 + 2):
                return hexc(0x8E9096)                    # the lit rim, as in the reference skin
            return hexc(0x101012)
        # the strap: from the patch's top inner corner up across the forehead to the right edge ...
        dx, dy = fx1 - fx0, fy1 - fy0
        L2 = dx * dx + dy * dy
        t = ((x - fx0) * dx + (y - fy0) * dy) / L2
        if 0 <= t <= 1:
            d = abs((x - fx0) * dy - (y - fy0) * dx) / L2 ** 0.5
            if d < 0.9:
                return STRAP_C
        # ... and from the patch's outer edge to the left edge
        if x > px1 and abs(y - (py0 + py1) / 2) < 1.0:
            return STRAP_C
        return None
    if f in ('left', 'right'):
        edge = x if f == 'left' else W - 1 - x           # 0 at the front edge
        r0, r1 = (lf, lb) if f == 'left' else (rf, rb)
        row = r0 + (r1 - r0) * edge / (W - 1)
        return STRAP_C if abs(y - row) < 1.0 else None
    if f == 'back':
        return STRAP_C if abs(y - brow) < 1.0 else None
    return None


def wild_hunt_gear():
    s = wild_hunt_skin()
    n = s.n
    # clear the head (face, hair, hat) and paint the eyepatch on the hat box
    s.px[0:16 * K, 0:32 * K] = 0
    s.px[0:16 * K, 32 * K:64 * K] = 0
    s.box(32, 0, 8, 8, 8, gear_head)
    ps, parts = wild_hunt_parts()
    parts = [p for p in parts if p['name'] != 'eyepatch']         # the patch painted on the head's outer box is enough
    for p in parts:
        if p['name'].startswith('skirt_'):
            p['boxes'][0]['inflate'] = GEAR_INNER + 0.3
        if p['name'] in ('fur_scarf', 'fur_puff'):
            p['boxes'][0]['from'][1] += 0.7                         # sits lower, clear of the player's mouth
    return s, ps, parts


def preview_player():
    """A plain stand-in player for previews (a Steve-like outfit, painted here): not shipped."""
    s = Sheet()
    tee, jeans, hair, skin = hexc(0x3A8CA8), hexc(0x3B4B8A), hexc(0x4A3220), hexc(0xC89A7C)
    def head(f, x, y, W, H):
        if f == 'front':
            if y < 4:
                return hair
            if y in (8, 9) and x in (2, 3, 12, 13):
                return hexc(0xFFFFFF)
            if y in (8, 9) and x in (4, 5, 10, 11):
                return hexc(0x50348C)
            if y == 13 and 6 <= x <= 9:
                return hexc(0x6A4030)
            return skin
        return hair if (f in ('top', 'back') or y < 6) else skin
    s.box(0, 0, 8, 8, 8, head)
    s.box(16, 16, 8, 12, 4, lambda f, x, y, W, H: tee)
    s.box(40, 16, 4, 12, 4, lambda f, x, y, W, H: tee if y < 8 else skin)
    s.box(32, 48, 4, 12, 4, lambda f, x, y, W, H: tee if y < 8 else skin)
    s.box(0, 16, 4, 12, 4, lambda f, x, y, W, H: jeans if y < 21 else hexc(0x444444))
    s.box(16, 48, 4, 12, 4, lambda f, x, y, W, H: jeans if y < 21 else hexc(0x444444))
    return s


# ===================================================================================================== Erlking (the boss)
def er_head(f, x, y, W, H):
    return face_px(ER_FACE, x, y) if f == 'front' else wh_head(f, x, y, W, H)


def er_jacket(f, x, y, W, H):
    """The Wild Hunt's coat with a chain slung across his chest, right shoulder to left hip."""
    c = wh_jacket(f, x, y, W, H)
    if f == 'front':
        ch = chain_px(x, y, 1.0, 1.0, W - 2.0, H * 0.7, 1.5)
        if ch is not None:
            return ch
    return c


def erlking_skin():
    s = wild_hunt_skin()
    s.box(0, 0, 8, 8, 8, er_head)
    s.box(16, 32, 8, 12, 4, er_jacket)
    return s


def erlking_parts():
    s, parts = wild_hunt_parts()
    return s, [p for p in parts if p['name'] != 'eyepatch']


def main():
    out = {}
    for name, skin_fn, parts_fn in (('wild_hunt', wild_hunt_skin, wild_hunt_parts), ('heathcliff', heathcliff_skin, heathcliff_parts),
                                    ('erlking', erlking_skin, erlking_parts)):
        skin = skin_fn().save(os.path.join(TEX, name + '.png'))
        ps, parts = parts_fn()
        ppath = ps.save(os.path.join(TEX, name + '_parts.png'))
        spec = {'texture': f'projectminecraft:textures/entity/heathcliff/{name}_parts.png', 'parts': parts}
        json.dump(spec, open(os.path.join(A, 'models', 'entity', name + '_parts.json'), 'w'), indent=1)
        bb, _ = write_bbmodel(name, skin, ppath, parts)
        out[name] = (skin, ppath, parts)
        print('wrote', name, len(parts), 'parts ->', bb)
    gs, gps, gparts = wild_hunt_gear()
    gs.save(os.path.join(TEX, 'wild_hunt_gear.png'))
    gps.save(os.path.join(TEX, 'wild_hunt_gear_parts.png'))
    json.dump({'texture': 'projectminecraft:textures/entity/heathcliff/wild_hunt_gear_parts.png', 'inner': GEAR_INNER,
               'outer': GEAR_OUTER, 'sword_scale': 1.05, 'coffin_scale': 1.1, 'parts': gparts}, open(os.path.join(A, 'models', 'entity', 'wild_hunt_gear_parts.json'), 'w'), indent=1)
    preview_player().save(os.path.join(HERE, 'blockbench', 'preview_player.png'))
    print('wrote the Wild Hunt gear', len(gparts), 'parts')
    return out


if __name__ == '__main__':
    main()
