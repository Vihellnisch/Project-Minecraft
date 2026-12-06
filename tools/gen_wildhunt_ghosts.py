"""The Wild Hunt's ghosts that Erlking Heathcliff summons, after their story art and battle sprites in the user's Limbus install
(_ref/wildhunt_ghosts/story_sheet.jpg and the 9013x/90116 SD atlases, reference only, all made here) and the wiki's notes:

  henchman   a Sharp Dead Rabbits henchman: a red sack stitched over the head (button eyes, a cross-stitched mouth), a brown
             double-breasted trench coat to the knees with a belt, black gloves, dark trousers. (ghost_club, a nail-studded club)
  josephine  Josephine of the Wild Hunt: an old housekeeper with a huge mane of wild wavy black hair shot through with white,
             to a little above the small of her back, untidy; a pale, grim face, red eyes, a gold monocle over her right eye; a
             brown butler's suit (one button, lapels, a gold cameo on the left lapel), a white collar and a ribbon bow; a white
             towel draped over her arm in front of her, butler-fashion. (ghost_cloth: she strikes with white cloths)
  linton     Linton of the Wild Hunt: tall and pale, short wavy blond hair, heavy-lidded; a long black overcoat to the shins
             over a black waistcoat (gold buttons, a gold watch chain), a high white collar and a black tie; black gloves.
             (ghost_rapier)
  hindley    Hindley of the Wild Hunt: a sturdy man, a light brown bowl cut and stubble; a rust-brown pinstriped coat to the
             knees, threadbare and stained, over a grey-blue waistcoat and white shirt with a loose black tie; a gold watch
             chain; black gloves; dirty grey trousers. (ghost_cane)
  (the Reaved Lamenter is its own mesh: tools/gen_lamenter.py)

Skins 64x64 painted at 128 (gen_heathcliff.K = 2); parts (Josephine's hair and cloth, the coats' tails) in gen_heathcliff's
JSON spec. In game they wear the hunt's ghostly grey, so shape and contrast carry them.
Run from the project folder: python tools/gen_wildhunt_ghosts.py
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_heathcliff as H
from gen_heathcliff import Sheet, hexc, sh, mix, noise, K

OUT = os.path.join(H.A, 'textures', 'entity', 'wildhunt_ghosts')
MODELS = os.path.join(H.A, 'models', 'entity')
RED_EYE, RED_EYE_D = hexc(0xC0242A), hexc(0x6A0E12)
GOLD, GOLD_D, GOLD_L = hexc(0xB08A3C), hexc(0x7A5E24), hexc(0xE0C070)
WHITE, WHITE_D, WHITE_DD = hexc(0xE8E4DC), hexc(0xC2BCB0), hexc(0x969084)
BLACKC, BLACKC_D, BLACKC_L = hexc(0x1A1A1E), hexc(0x0E0E10), hexc(0x2C2C32)
SHOE, SHOE_L = hexc(0x101012), hexc(0x34343A)


def cloth(x, y, seed, base, dark, light):
    return H.leather(x, y, seed, base, dark, light)


def humanoid(head, hat, body, jacket, arm, sleeve, leg, pants=None):
    s = Sheet()
    s.box(0, 0, 8, 8, 8, head)
    s.box(32, 0, 8, 8, 8, hat)
    s.box(16, 16, 8, 12, 4, body)
    s.box(16, 32, 8, 12, 4, jacket)
    s.box(40, 16, 4, 12, 4, lambda f, x, y, W, H_: arm(f, x, y, W, H_, 0))
    s.box(40, 32, 4, 12, 4, lambda f, x, y, W, H_: sleeve(f, x, y, W, H_, 0))
    s.box(32, 48, 4, 12, 4, lambda f, x, y, W, H_: arm(f, x, y, W, H_, 1))
    s.box(48, 48, 4, 12, 4, lambda f, x, y, W, H_: sleeve(f, x, y, W, H_, 1))
    s.box(0, 16, 4, 12, 4, lambda f, x, y, W, H_: leg(f, x, y, W, H_, 0))
    s.box(16, 48, 4, 12, 4, lambda f, x, y, W, H_: leg(f, x, y, W, H_, 1))
    if pants:
        s.box(0, 32, 4, 12, 4, lambda f, x, y, W, H_: pants(f, x, y, W, H_, 0))
        s.box(0, 48, 4, 12, 4, lambda f, x, y, W, H_: pants(f, x, y, W, H_, 1))
    return s


def none(*a):
    return None


def tails(s, parts, length, base, dark, light, seed, stripes=None, uv0=0):
    """Coat tails carried on down each leg, open at the front middle, ragged at the hem."""
    for i, side in enumerate(('r', 'l')):
        u = uv0 + (0 if i == 0 else 20)

        def paint(f, x, y, W, H_, i=i):
            if f in ('top', 'bottom'):
                return None
            if f == 'front' and ((i == 0 and x >= W - 2) or (i == 1 and x < 2)):
                return None
            if y >= H_ - 1 - int(noise(x, 0, seed + i) * 2):
                return None
            c = cloth(x, y, seed + i, base, dark, light)
            if stripes and x % 3 == 0:
                c = mix(c, stripes, 0.5)
            return sh(c, -12) if y < 2 else c
        s.box(u, 40, 4, length, 4, paint)
        parts.append({'name': f'tails_{side}', 'parent': 'right_leg' if side == 'r' else 'left_leg', 'pivot': [0, 0, 0], 'rot': [0, 0, 0],
                      'boxes': [{'uv': [u, 40], 'from': [-2, 0, -2], 'size': [4, length, 4], 'inflate': 0.35}]})


def shoes(f, x, y, H_, base=SHOE, light=SHOE_L):
    if f == 'bottom':
        return base
    return light if (f == 'front' and y == H_ - 3) else base


# ======================================================================================================= henchman
SACK, SACK_D = hexc(0x8E2A1E), hexc(0x5E1810)
TRENCH, TRENCH_D, TRENCH_L = hexc(0x4A3626), hexc(0x30221A), hexc(0x624A36)
STITCH = hexc(0xD8C8A8)


def sack(f, x, y, W, H_):
    c = SACK if noise(x // 2, y // 2, 31) > 0.3 else SACK_D
    c = sh(c, 8 if (x + y) % 2 else -4)
    if f == 'front':
        for ex in (4, 11):
            d = (x - ex) ** 2 + (y - 7) ** 2
            if d <= 2:
                return hexc(0x1A1410) if d > 0 else hexc(0x6C6050)       # button eyes
        if x == 8 and y % 2 == 0 and 1 <= y <= 14:
            return STITCH
        if 10 <= y <= 12 and 4 <= x <= 11 and (x + y) % 3 == 0:
            return STITCH
    if f in ('right', 'left', 'back') and y % 5 == 0 and x % 2 == 0:
        return STITCH
    if f == 'bottom':
        return SACK_D
    return c


def henchman():
    def body(f, x, y, W, H_):
        if f in ('top', 'bottom'):
            return TRENCH_D
        c = cloth(x, y, 41, TRENCH, TRENCH_D, TRENCH_L)
        if f == 'front':
            if x in (4, 11) and y % 4 == 1 and y < 14:
                return hexc(0x1A1410)
            if 15 <= y <= 16:
                return GOLD if 7 <= x <= 8 else hexc(0x1E1612)          # belt and buckle
            if x in (7, 8) and y < 3:
                return WHITE_D
        return c

    def collar(f, x, y, W, H_):
        if f in ('top', 'bottom') or y > 3:
            return None
        if f == 'front' and 5 <= x <= 10:
            return None
        return sh(TRENCH, -8)

    def arm(f, x, y, W, H_, side):
        if y >= H_ - 5:
            return H.GLOVE if (x + y) % 5 else H.GLOVE_L
        return cloth(x, y, 43 + side, TRENCH, TRENCH_D, TRENCH_L)

    def leg(f, x, y, W, H_, side):
        if y >= H_ - 4:
            return shoes(f, x, y, H_)
        return sh(H.TROUSER, int((noise(x, y // 3, 50 + side) - 0.5) * 10)) if f != 'top' else H.TROUSER_D

    s = humanoid(sack, none, body, collar, arm, none, leg)
    ps, parts = Sheet(), []
    tails(ps, parts, 6.5, TRENCH, TRENCH_D, TRENCH_L, 46)
    return s, ps, parts


# ======================================================================================================= josephine
JSKIN, JSKIN_D, JSKIN_DD = hexc(0xE4DED8), hexc(0xC4BCB4), hexc(0x9C928A)
JHAIR, JHAIR_D, JHAIR_L, JSTREAK = hexc(0x1A181C), hexc(0x0C0B0D), hexc(0x302C32), hexc(0xDCD8D2)
JSUIT, JSUIT_D, JSUIT_L = hexc(0x5A3826), hexc(0x3C2418), hexc(0x744C34)


def jhair(x, y, seed=61):
    """Wild wavy hair: dark clusters with thin white strands winding down through it."""
    c = H.hair_strands(x, y, seed, JHAIR, JHAIR_D, JHAIR_L)
    for k in range(4):
        col = (k * 8 + 3 + int(noise(k, 0, seed) * 6))
        # thin strands curling gently down (broken here and there), half-tone at their edges
        dx = abs(x - (col + math.sin(y * 0.18 + k * 2.0) * 1.6 + math.sin(y * 0.07 + k) * 2.0))
        if dx < 0.6 and noise(x // 2, y // 5, seed + k) > 0.25:
            return JSTREAK if noise(x, y, seed + 9) > 0.35 else mix(JSTREAK, JHAIR, 0.45)
    return c


JFACE = [  # her everyday face (the story art's normal one): pale, a gold monocle on her right eye, red eyes, a grim set mouth
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHSHHHHHHHHH",
    "HHHHHSSSHHHHHHHH",
    "HHHSSSSSSSHHHHHH",
    "HHHSSSSSSSSSSHHH",
    "HHSSSSSSSSSSSSHH",
    "HHGGGGSSSSBBBSHH",
    "HHGWRGSSSSSWRSHH",
    "HHGGGGSSSSSddSHH",
    "HHSdGSSSSSSSSSHH",
    "HHsSSSSSSSSSSsHH",
    "HHsSSSTTTTSSSsHH",
    "HHssSSSMMSSSssHH",
    "HHHssSSSSSSssHHH",
    "HHHHsssSSsssHHHH",
]


def josephine():
    pal = {'S': JSKIN, 's': JSKIN_D, 'd': JSKIN_DD, 'R': RED_EYE, 'G': GOLD, 'L': GOLD_L, 'W': hexc(0xF2EEEA), 'B': JHAIR_D,
           'T': hexc(0xE8E2DC), 'M': hexc(0x5A3A36)}

    def head(f, x, y, W, H_):
        if f == 'front':
            ch = JFACE[y][x]
            return jhair(x, y) if ch == 'H' else pal[ch]
        if f == 'bottom':
            return JSKIN_D
        return jhair(x + (0 if f != 'back' else 20), y)

    def hat(f, x, y, W, H_):
        if f == 'bottom':
            return None
        if f == 'front':
            # parted off to one side, falling round her face in untidy locks
            if x <= 1 or x >= 14:
                return jhair(x, y)
            if x == 2 and y < 12 or x == 13 and y < 9:
                return jhair(x, y)
            return jhair(x, y) if y < 2 + (1 if x > 6 and noise(x, 0, 64) > 0.5 else 0) else None
        return jhair(x + 30, y)

    def body(f, x, y, W, H_):
        if f in ('top', 'bottom'):
            return JSUIT_D
        c = cloth(x, y, 62, JSUIT, JSUIT_D, JSUIT_L)
        if f == 'front':
            v = abs(x - 7.5)
            if y < 9 and v < 3.5 - y * 0.35:
                if y in (2, 3) and v < 1.8:
                    return GOLD_L if (x + y) % 2 else GOLD                 # the ribbon bow
                if y in (4, 5) and v < 0.6:
                    return GOLD_D                                          # its tails
                return WHITE if v < 2.6 - y * 0.3 else WHITE_D             # shirt and collar
            if y < 11 and abs(v - (3.6 - y * 0.32)) < 0.6:
                return JSUIT_D                                             # lapel edges
            if 12 <= x <= 13 and 5 <= y <= 6:
                return GOLD_L if (x, y) == (12, 5) else GOLD               # the cameo
            if x in (7, 8) and y == 14:
                return hexc(0x2A1A10)                                      # the button
        return c

    def jacket(f, x, y, W, H_):
        if f in ('top', 'bottom') or y < 12:
            return None
        if f == 'front' and 6 <= x <= 9:
            return None
        return cloth(x, y, 63, JSUIT, JSUIT_D, JSUIT_L)                    # the jacket's hem over the hips

    def arm(f, x, y, W, H_, side):
        if y >= H_ - 4:
            return JSKIN if f != 'bottom' else JSKIN_D
        if y >= H_ - 5:
            return WHITE
        return cloth(x, y, 64 + side, JSUIT, JSUIT_D, JSUIT_L)

    def leg(f, x, y, W, H_, side):
        if y >= H_ - 3:
            return shoes(f, x, y, H_)
        c = cloth(x, y, 66 + side, JSUIT, JSUIT_D, JSUIT_L)
        return sh(c, -10) if (f == 'front' and x == (W - 1 if side == 0 else 0)) else c

    s = humanoid(head, hat, body, jacket, arm, none, leg)
    ps, parts = Sheet(), []
    # the mane: a great mass down her back to the knees, and down either side of her face, wavy and ragged
    def mane(f, x, y, W, H_, seed):
        if f == 'top':
            return jhair(x, y, seed)
        if y >= H_ - 1 - int(noise(x, 0, seed) * 5) or (f in ('right', 'left') and y > H_ - 6 - int(noise(x, 1, seed) * 6)):
            return None
        return jhair(x, y, seed)
    ps.box(0, 0, 13, 17, 4, lambda f, x, y, W, H_: mane(f, x, y, W, H_, 70))
    ps.box(36, 0, 3, 13, 7, lambda f, x, y, W, H_: mane(f, x, y, W, H_, 71))
    ps.box(36, 28, 3, 13, 7, lambda f, x, y, W, H_: mane(f, x, y, W, H_, 72))
    parts += [{'name': 'mane', 'parent': 'head', 'pivot': [0, 0, 0], 'rot': [0.1, 0, 0], 'boxes': [{'uv': [0, 0], 'from': [-6.5, -8.8, 3.3], 'size': [13, 17, 4]}]},
              {'name': 'mane_r', 'parent': 'head', 'pivot': [0, 0, 0], 'rot': [0, 0, 0.16], 'boxes': [{'uv': [36, 0], 'from': [-6.8, -8.6, -3.2], 'size': [3, 13, 7]}]},
              {'name': 'mane_l', 'parent': 'head', 'pivot': [0, 0, 0], 'rot': [0, 0, -0.16], 'boxes': [{'uv': [36, 28], 'from': [3.8, -8.6, -3.2], 'size': [3, 13, 7]}]}]
    # the white cloth over her left forearm, hanging down past the hand
    def towel(f, x, y, W, H_):
        if f in ('top', 'bottom'):
            return WHITE_D
        if y >= H_ - 1 - int(noise(x, 0, 74) * 2):
            return None
        fold = math.sin(x * 1.3 + y * 0.2)
        return WHITE if fold > 0.3 else (WHITE_D if fold > -0.5 else WHITE_DD)
    ps.box(0, 30, 4.6, 9, 1, towel)
    parts.append({'name': 'towel', 'parent': 'body', 'pivot': [0, 0, 0], 'rot': [0, 0, 0], 'boxes': [{'uv': [0, 30], 'from': [0.6, 9.0, -3.1], 'size': [4.6, 9, 1]}]})
    return s, ps, parts


# ======================================================================================================= linton
LSKIN, LSKIN_D = hexc(0xE6DCD4), hexc(0xC6B8AE)
LHAIR, LHAIR_D, LHAIR_L = hexc(0xD8BC66), hexc(0xA68A3A), hexc(0xF2DE96)

LFACE = [
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHSSHHHHHSSSHHH",
    "HHSSSSSSSSSSSSHH",
    "HHSSSSSSSSSSSSHH",
    "HHSBBBSSSSBBBSHH",
    "HHSWRRSSSSRRWSHH",
    "HHSsEESSSSEEsSHH",
    "HHSSSSSSSSSSSSHH",
    "HHsSSSSSSSSSSsHH",
    "HHsSSSSMMSSSSsHH",
    "HHssSSSSSSSSssHH",
    "HHHssSSSSSSssHHH",
]


def face_from(rows, pal, hair):
    def f(x, y):
        ch = rows[y][x]
        return hair(x, y) if ch == 'H' else pal[ch]
    return f


def linton():
    hair = lambda x, y, s=71: H.hair_strands(x, y, s, LHAIR, LHAIR_D, LHAIR_L)
    face = face_from(LFACE, {'S': LSKIN, 's': LSKIN_D, 'B': LHAIR_D, 'W': hexc(0xEDE6E0), 'R': RED_EYE, 'E': RED_EYE_D,
                             'M': hexc(0xA07068)}, hair)

    def head(f, x, y, W, H_):
        if f == 'front':
            return face(x, y)
        return LSKIN_D if f == 'bottom' else hair(x + 17, y)

    def hat(f, x, y, W, H_):
        if f == 'bottom':
            return None
        if f == 'front':
            return hair(x, y) if y < 4 + (1 if noise(x // 2, 0, 73) > 0.6 else 0) or x <= 1 or x >= 14 and y < 9 else None
        if f in ('right', 'left'):
            return hair(x, y) if y < 10 else None
        return hair(x + 40, y) if y < 12 else None

    def body(f, x, y, W, H_):
        if f in ('top', 'bottom'):
            return BLACKC_D
        if f == 'front':
            if y < 3:
                return WHITE if abs(x - 7.5) < 3 else BLACKC              # the high collar
            if x in (7, 8) and y < 8:
                return BLACKC_D if y > 3 else WHITE_D                     # the tie
            if abs(x - 7.5) < 2.5 and y < 5:
                return WHITE_D
            if x in (6, 9) and 6 <= y <= 15 and y % 3 == 0:
                return GOLD                                               # waistcoat buttons
            if 9 <= x <= 12 and y == 11 - (x - 9) // 2:
                return GOLD_L                                             # the watch chain
        return cloth(x, y, 74, BLACKC, BLACKC_D, BLACKC_L)

    def coat(f, x, y, W, H_):
        if f in ('top', 'bottom'):
            return None
        if f == 'front' and 4 <= x <= 11:
            return None                                                   # open over the waistcoat
        c = cloth(x, y, 75, BLACKC, BLACKC_D, BLACKC_L)
        return BLACKC_L if f == 'front' and x in (3, 12) and y < 8 else c

    def arm(f, x, y, W, H_, side):
        if y >= H_ - 4:
            return BLACKC_D if (x + y) % 4 else BLACKC_L                  # gloves
        if y == H_ - 5:
            return WHITE
        return cloth(x, y, 76 + side, BLACKC, BLACKC_D, BLACKC_L)

    def sleeve(f, x, y, W, H_, side):
        if f in ('top', 'bottom') or y >= H_ - 6:
            return None
        return cloth(x, y, 78 + side, BLACKC, BLACKC_D, BLACKC_L)

    def leg(f, x, y, W, H_, side):
        if y >= H_ - 3:
            return shoes(f, x, y, H_)
        return sh(BLACKC, int((noise(x, y // 3, 80 + side) - 0.5) * 8))

    s = humanoid(head, hat, body, coat, arm, sleeve, leg)
    ps, parts = Sheet(), []
    tails(ps, parts, 10.5, BLACKC, BLACKC_D, BLACKC_L, 82)
    return s, ps, parts


# ======================================================================================================= hindley
DSKIN, DSKIN_D = hexc(0xD8B8A0), hexc(0xB89880)
DHAIR, DHAIR_D, DHAIR_L = hexc(0xA08058), hexc(0x765C3A), hexc(0xC2A276)
RUST, RUST_D, RUST_L, PIN = hexc(0x7A3A22), hexc(0x542616), hexc(0x965032), hexc(0xB06A48)
VEST, VEST_D = hexc(0x5C6878), hexc(0x404A58)

DFACE = [
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHSSSSSSSSSSSSHH",
    "HHSBBBSSSSBBBSHH",
    "HHSWRRSSSSRRWSHH",
    "HHSsEESSSSEEsSHH",
    "HHSSSSSSSSSSSSHH",
    "HHsSSSSSSSSSSsHH",
    "HHsXSSSMMSSSXsHH",
    "HHsXXSSSSSSXXsHH",
    "HHHsXXXXXXXXsHHH",
    "HHHHsXXXXXXsHHHH",
]


def hindley():
    hair = lambda x, y, s=81: H.hair_strands(x, y, s, DHAIR, DHAIR_D, DHAIR_L)
    face = face_from(DFACE, {'S': DSKIN, 's': DSKIN_D, 'B': DHAIR_D, 'W': hexc(0xEDE6E0), 'R': RED_EYE, 'E': RED_EYE_D,
                             'M': hexc(0x8A5848), 'X': hexc(0xA88A70)}, hair)

    def head(f, x, y, W, H_):
        if f == 'front':
            return face(x, y)
        return DSKIN_D if f == 'bottom' else hair(x + 19, y)

    def hat(f, x, y, W, H_):
        if f == 'bottom':
            return None
        if f == 'front':
            return hair(x, y) if y < 6 or (x <= 1 or x >= 14) and y < 9 else None      # the bowl cut to the brows
        return hair(x + 50, y) if y < 10 else None

    def coat_px(x, y, seed):
        c = cloth(x, y, seed, RUST, RUST_D, RUST_L)
        if x % 3 == 0:
            c = mix(c, PIN, 0.55)                                         # pinstripes
        if noise(x // 2, y // 2, seed + 4) > 0.9:
            c = sh(c, -22)                                                # stains
        return c

    def body(f, x, y, W, H_):
        if f in ('top', 'bottom'):
            return VEST_D
        if f == 'front':
            if y < 3 and abs(x - 7.5) < 3:
                return WHITE_D
            if x in (6, 9) and 2 <= y <= 7:
                return BLACKC                                             # the loose tie's ribbons
            if abs(x - 7.5) < 1.5 and y < 4:
                return WHITE
            if x in (7, 8) and y % 3 == 2 and 4 <= y <= 14:
                return hexc(0x2A3038)                                     # waistcoat buttons
            return VEST if noise(x, y // 2, 85) > 0.15 else VEST_D
        return coat_px(x, y, 86)

    def coat(f, x, y, W, H_):
        if f in ('top', 'bottom'):
            return None
        if f == 'front' and 4 <= x <= 11:
            return None
        if f == 'front' and x == 12 and 9 <= y <= 12:
            return GOLD                                                   # the watch chain at his pocket
        return coat_px(x, y, 87)

    def arm(f, x, y, W, H_, side):
        if y >= H_ - 4:
            return (BLACKC if (x + y) % 4 else BLACKC_L) if side == 0 else DSKIN    # a black glove on the cane hand
        if y == H_ - 5:
            return WHITE_D
        return coat_px(x, y, 88 + side)

    def sleeve(f, x, y, W, H_, side):
        if f in ('top', 'bottom') or y >= H_ - 6:
            return None
        return coat_px(x, y, 90 + side)

    def leg(f, x, y, W, H_, side):
        if y >= H_ - 3:
            return shoes(f, x, y, H_, hexc(0x3A2416), hexc(0x5A3A24))
        c = sh(hexc(0x3E4048), int((noise(x, y // 3, 92 + side) - 0.5) * 10))
        return sh(c, -18) if noise(x // 2, y // 2, 94 + side) > 0.88 else c   # dirt

    s = humanoid(head, hat, body, coat, arm, sleeve, leg)
    ps, parts = Sheet(), []
    tails(ps, parts, 8.5, RUST, RUST_D, RUST_L, 96, stripes=PIN)
    return s, ps, parts


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (('henchman', henchman), ('josephine', josephine), ('linton', linton), ('hindley', hindley)):
        s, ps, parts = fn()
        s.save(os.path.join(OUT, name + '.png'))
        ps.save(os.path.join(OUT, name + '_parts.png'))
        json.dump({'texture': f'projectminecraft:textures/entity/wildhunt_ghosts/{name}_parts.png', 'parts': parts},
                  open(os.path.join(MODELS, 'ghost_' + name + '_parts.json'), 'w'), indent=1)
        print('wrote', name, len(parts), 'parts')


if __name__ == '__main__':
    main()
