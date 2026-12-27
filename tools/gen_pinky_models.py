"""The Pinky's figures (Pinky update), painted here after _ref/jiaqiu (game sprites and art: reference only, all painted here):

  jia_qiu          the Tiangang Star: pale, very long black hair tied high under a gold guan with a pin through it, a scar on his
                   right cheek; a black hanfu crossed at the neck in red, a red striped panel down his front left, a woven rope
                   sash; a floor-length black coat with wide sleeves and a red lattice band at every hem; the red snakeskin scarf
                   round the neck, its ends down his chest; black boots laced in red; the staff in his right hand, wound in
                   brown cloth, deep red talisman sheets wound round it, crowding into a clubbed head (after the SD sprites).
  jia_qiu_scholar  his disguise among villagers: the same face (scar and all), the hair down and loose, a plain black robe, a cloth
                   sash with one talisman tucked in it.
  mao_hare_a/b     the Heishou Pack, Mao Branch: a wide square-roofed hat, yellow streamers hanging off it, the face bound in grey
                   wraps but for one yellow eye, a layered tattered dark robe with the hare sigil, grey-wrapped arms and shins.
                   a carries the long glyph zhanmadao (yellow edge), b the red lacquered blade-case.
  zilu             the Mao Branch Adept (Tianjiu Star): the hat, the face bound but for her left eye (dark skin round it), long black
                   hair, a long grey scarf, a long black coat with yellow tabs and two hares worked into its hem; the Butcherblade
                   in its chained, gold-banded, red-windowed case across her back; her own long black blade gone yellow at the tip.
  pinky_suit       the Lord of Hongyuan Identity (a player's clothes, drawn over their skin): the long coat, the red scarf, the robe
                   with its red wave panel, red-bowed boots; the gold guan and the red wrap over one eye.
  pinky_guandao    the Identity's guandao: the staff's brown wrapping up a long shaft, a dark crescent blade marbled crimson.

Skins are PlayerModel skins declared 64x64 and painted at 128; parts on their own sheet as JSON (models/entity/<name>_parts.json),
as gen_ring_models.py does. Run: python tools/gen_pinky_models.py [--preview] [--only=<name>]
"""
import json
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_heathcliff as gh  # noqa: E402
import gen_middle as gm      # noqa: E402
import gen_thumb_wear as tw  # noqa: E402
import gen_ring_models as gr  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..')
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projectminecraft')
TEX = os.path.join(A, 'textures', 'entity', 'pinky')
K = gh.K
Sheet, hexc, mix, noise = gh.Sheet, gh.hexc, gh.mix, gh.noise
vnoise = tw.vnoise

# ------------------------------------------------------------------------------------------------- palettes
SKIN, SKIN_D, SKIN_DD, SKIN_L = hexc(0xE6D4C8), hexc(0xC9B0A4), hexc(0x9E8478), hexc(0xF4E6DC)
SCAR = hexc(0xB07A74)
HAIR, HAIR_D, HAIR_L, HAIR_LL = hexc(0x15131A), hexc(0x08070A), hexc(0x2A2834), hexc(0x484658)
EYE, EYE_D = hexc(0x8C8A94), hexc(0x1A1820)
BLK, BLK_D, BLK_DD, BLK_L, BLK_LL = hexc(0x1A181E), hexc(0x100F13), hexc(0x08070A), hexc(0x2B2831), hexc(0x3C3844)
RED, RED_D, RED_DD, RED_L = hexc(0xB21E2A), hexc(0x781019), hexc(0x420A10), hexc(0xDA3E48)
GOLD, GOLD_L, GOLD_LL, GOLD_D, GOLD_DD = gm.GOLD, gm.GOLD_L, gm.GOLD_LL, gm.GOLD_D, gm.GOLD_DD
JADE, JADE_D = hexc(0x4E9C84), hexc(0x2C6050)
WRAP, WRAP_D, WRAP_L, WRAP_DD = hexc(0x5C3A22), hexc(0x3E2616), hexc(0x82593A), hexc(0x22140A)
TAL, TAL_L, TAL_D, TAL_G, TAL_DD = hexc(0xB4140C), hexc(0xE4A848), hexc(0x860608), hexc(0xCC6C30), hexc(0x4E0406)
ROPE, ROPE_D, ROPE_L = hexc(0x7A5A3A), hexc(0x4E3822), hexc(0xA07C52)
# the Mao Branch
GRY, GRY_D, GRY_DD, GRY_L, GRY_LL = hexc(0x6A6870), hexc(0x48464E), hexc(0x2C2A30), hexc(0x8E8C94), hexc(0xB4B2BA)
YEL, YEL_D, YEL_L = hexc(0xE8D21E), hexc(0xA8960E), hexc(0xFFF070)
HAT, HAT_D, HAT_L = hexc(0x34323A), hexc(0x1E1D22), hexc(0x5E5C66)
CASE, CASE_D, CASE_L, CASE_G = hexc(0x5A1612), hexc(0x320A08), hexc(0x7E241C), hexc(0xFF5030)
STEEL, STEEL_D, STEEL_L = hexc(0x4A4C54), hexc(0x2A2C32), hexc(0x7C808A)
BLADE_C, BLADE_P = hexc(0x8A2A3C), hexc(0xD87A96)
# Zilu: dark skin round her open eye, her black blade going olive-yellow to the tip, the Butcherblade's case and chains
ZSK, ZSK_D, ZSK_DD = hexc(0x4E403E), hexc(0x352A29), hexc(0x170F0F)
ZB, ZB_D, ZB_L = hexc(0x1F1F24), hexc(0x101013), hexc(0x4A4A54)
ZY, ZY_D, ZY_L = hexc(0x9A8C26), hexc(0x4E4418), hexc(0xCCBC40)
BUT, BUT_D, BUT_L = hexc(0x2A1612), hexc(0x150A08), hexc(0x40221A)
WIN, WIN_D, WIN_L = hexc(0xD8281A), hexc(0x821008), hexc(0xFF6A40)
CHN, CHN_D, CHN_L = hexc(0x7A3E22), hexc(0x431F10), hexc(0xA65C34)
CAP, CAP_D, CAP_L = hexc(0xC24E1C), hexc(0x6E2A10), hexc(0xF2803A)
RUST = hexc(0x6E3426)


def solid(c, d=None):
    return lambda f, x, y, W, H: (d if (d is not None and f in ('bottom', 'back')) else c)


def hair_px(x, y, seed):
    """Straight black hair: strands running down, a cool sheen line here and there."""
    t = noise(x, y // 5, seed)
    if t < 0.24:
        return HAIR_D
    if t > 0.92:
        return HAIR_LL
    if t > 0.74:
        return HAIR_L
    return HAIR


def hp(seed):
    return lambda f, x, y, W, H: HAIR_D if f in ('bottom', 'top') else hair_px(x, y, seed)


def black_cloth(x, y, seed, base=BLK, dark=BLK_D, light=BLK_L):
    """Black cloth in soft folds: dark in each crease, a grey sheen on each ridge."""
    t = math.sin(x * 0.55 + seed * 1.3 + math.sin(y * 0.15) * 0.6) + 0.3 * math.sin(x * 1.7 + seed)
    if t > 0.95:
        return light
    if t < -0.85:
        return dark
    return base


def lattice(x, y, base=RED, dark=RED_DD, light=RED_L):
    """The red lattice band of his hems: diamonds over crossing lines."""
    u, v = (x + y) % 6, (x - y) % 6
    if u == 0 or v == 0:
        return dark
    if u == 3 and v == 3:
        return light
    return base


def snake(x, y, seed=0):
    """Red snakeskin: overlapping scales in brick rows, each outlined dark, lit along its top."""
    row = y // 3
    sx = (x + (row % 2) * 2) % 4
    sy = y % 3
    if sx == 0 or sy == 2:
        return RED_DD
    if sy == 0 and sx in (1, 2):
        return RED_L
    return RED if noise(x // 4, row, seed) > 0.25 else RED_D


def talisman(f, x, y, W, H):
    """A talisman strip: orange-red paper, a dark red glyph down the middle, its edges lit."""
    if f in ('top', 'bottom'):
        return TAL_D
    if f in ('left', 'right'):
        return TAL_D if (y % 3) else TAL
    mid = (W - 1) / 2
    if abs(x - mid) < 0.6 and 1 <= y < H - 1:
        return TAL_G
    if y in (2, 5, 8) and abs(x - mid) < W * 0.35:
        return TAL_G
    if x == 0 or x == W - 1:
        return TAL_L
    return TAL if noise(x, y, 7) > 0.2 else TAL_D


def tal_sleeve(seed):
    """A talisman sheet wound round the staff (its length along z): deep red paper, a gold line at each end of the sheet,
    gold and orange brush strokes over it; its rims dark."""
    def p(f, x, y, W, H):
        if f in ('front', 'back'):
            return TAL_DD
        a, c = (tw.side_front(f, x, W), y) if f in ('left', 'right') else (y, x)   # along the staff, across it
        n = (W if f in ('left', 'right') else H)
        if a == 0 or a == n - 1:
            return TAL_G
        h = noise(a * 3 + c, c // 2, seed)
        if (c * 2 + a + seed) % 7 == 0 and h > 0.4:
            return TAL_L
        if h > 0.9:
            return TAL_G
        return TAL if noise(a, c, seed + 5) > 0.3 else TAL_D
    return p


def wrap_paint(seed=0):
    """Brown cloth wound diagonally round a shaft: each turn's edge dark, its middle lit."""
    def p(f, x, y, W, H):
        if f in ('top', 'bottom'):
            return WRAP_D
        xx = x + {'front': 0, 'left': W, 'back': 2 * W, 'right': 3 * W}.get(f, 0)
        k = (y + xx) % 5
        if k == 0:
            return WRAP_DD
        if k == 2:
            return WRAP_L
        return WRAP if noise(xx, y, seed) > 0.25 else WRAP_D
    return p


def gold_paint(f, x, y, W, H):
    if f == 'top':
        return GOLD_LL
    if f == 'bottom':
        return GOLD_DD
    return GOLD_L if y == 0 else (GOLD_D if y == H - 1 else GOLD)


# ===================================================================================================== Jia Qiu's skin
# front face 16x16; x 0 is his right. H hair, h hair shade, S skin, s shade, B brows, L lids, W white, I iris, X scar, N nose, M mouth
Q_FACE = [
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHhhHHHHHHH",
    "HHHHHHShhSHHHHHH",
    "HHHHHSSShSSSHHHH",
    "HHHhSSSSSSSSShHH",
    "HHhSSSSSSSSSSShH",
    "HHSBBBBSSBBBBShH",
    "HHSLLLLSSLLLLSHH",
    "HHSWIDSSSSDIWSHH",
    "HHSssSSSSSSssSHH",
    "HHXSSSSSNSSSSShH",
    "HHSXSSSSsSSSSSHH",
    "HHsSXSSMMMSSSsHH",
    "HHHsSSSSSSSSsHHH",
    "HHHHsssssssHHHHH",
]
Q_PAL = {'S': SKIN, 's': SKIN_D, 'B': HAIR_D, 'L': SKIN_DD, 'W': hexc(0xE8E6EA), 'I': EYE, 'D': EYE_D, 'X': SCAR, 'N': SKIN_D,
         'M': hexc(0x8A5A58), 'h': HAIR_D}


def q_head(f, x, y, W, H):
    if f == 'front':
        ch = Q_FACE[y][x]
        if ch == 'H':
            return hair_px(x, y, 3)
        return Q_PAL[ch]
    if f == 'top':
        return hair_px(x, y, 1)
    if f == 'bottom':
        return SKIN_D
    return hair_px(x, y, 4 + (f == 'left') + 2 * (f == 'back'))


def q_hat(loose):
    """The outer head: the hair's volume round the sides and back, framing the face, a few strands over the brow (pulled back and
    up into the knot, or, loose, falling forward)."""
    def p(f, x, y, W, H):
        if f == 'front':
            if y < 2:
                return hair_px(x, y, 13)
            if loose and y < 5 and (x in (5, 6, 9, 10)):
                return hair_px(x, y, 15)
            if (x <= 1 or x >= 14) and y < 16:
                return hair_px(x, y, 14)
            if (x == 2 or x == 13) and 3 <= y < 12:                # the strands framing his face
                return HAIR_D
            return None
        if f == 'top':
            return hair_px(x, y, 11)
        if f == 'bottom':
            return None
        return hair_px(x, y, 16 + (f == 'left'))
    return p


def hanfu_front(x, y, W, panel=True, wave=False):
    """The hanfu's front: crossed at the neck (his left over his right, edged red), a red striped panel down his front left
    (or the Lord's red wave panel down the middle)."""
    c = black_cloth(x, y, 3)
    # the crossed collar: the left lapel's edge running from his left shoulder down to his right hip
    e = 3 + y * 0.42
    if y < 12 and abs((W - 1 - x) - e) < 1.0:
        return RED if abs((W - 1 - x) - e) < 0.5 else RED_D
    if y < 5 and abs(x - (3 + y * 0.5)) < 0.7:
        return RED_D                                              # the under lapel's edge
    if y < 3 and 5 <= x <= 10:
        return BLK_D                                              # the inner collar
    if wave and 5 <= x <= 10 and y >= 8:
        t = math.sin(y * 0.8 + (x - 5) * 0.4) * 1.5
        if abs((x - 7.5) - t) < 0.8 or x in (5, 10):
            return RED
        return RED_DD if (x + y) % 4 == 0 else BLK_D
    if panel and 9 <= x <= 12 and y >= 9:
        if x in (9, 12):
            return RED_D
        return RED if y % 3 else RED_L
    return c


def q_body(panel=True, wave=False):
    def p(f, x, y, W, H):
        if f == 'top':
            return BLK_D
        if f == 'bottom':
            return BLK_DD
        if f == 'front':
            return hanfu_front(x, y, W, panel, wave)
        if f == 'back':
            return black_cloth(x + 20, y, 4)
        return black_cloth(x + 40, y, 5) if 0 < x < W - 1 else BLK_D
    return p


def q_arm(f, x, y, W, H):
    if f == 'top':
        return BLK_D
    if f == 'bottom':
        return SKIN_D
    if y >= H - 4:                                                # his bare hand
        return SKIN_L if (f == 'front' and y == H - 4) else (SKIN_D if y == H - 1 else SKIN)
    if y in (H - 6, H - 5):
        return RED if y == H - 6 else RED_D                       # the inner sleeve's cuff
    return black_cloth(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 9)


def q_leg(bows=False):
    """Black trousers into black boots, laced up the front in red (the Lord's tied off in red bows)."""
    def p(f, x, y, W, H):
        if f == 'top':
            return BLK_D
        if f == 'bottom':
            return BLK_DD
        boot = y >= H - 10
        if not boot:
            return black_cloth(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 12)
        if y == H - 1:
            return BLK_DD
        if f == 'front':
            yy = y - (H - 10)
            if bows and yy in (1, 2) and 1 <= x <= 6:
                return RED_L if (x in (2, 5) and yy == 1) else RED
            if 1 <= yy <= 7 and abs((x - 3.5) - (2.5 - (yy % 3) * 1.7)) < 0.8 and not bows:
                return RED                                        # the laces crossing up the front
            if yy == 0:
                return RED_D
        return BLK_L if (x + y) % 7 == 0 else BLK
    return p


def jiaqiu_skin(loose=False):
    s = Sheet()
    s.box(0, 0, 8, 8, 8, q_head)
    s.box(32, 0, 8, 8, 8, q_hat(loose))
    s.box(16, 16, 8, 12, 4, q_body(panel=not loose))
    s.box(40, 16, 4, 12, 4, q_arm)
    s.box(32, 48, 4, 12, 4, q_arm)
    s.box(0, 16, 4, 12, 4, q_leg())
    s.box(16, 48, 4, 12, 4, q_leg())
    return s


# ===================================================================================================== his parts
def add_qiu_hair(P, loose=False):
    """The long hair: a sheet down the back of his head; tied high, the tail falls from the knot in three lengths to his thighs
    (tail_1 .. tail_3 sway as a chain); loose, one long fall from the crown to the waist. Long locks before his shoulders."""
    if loose:
        P.add('hair_back', 'head', (0, 0, 0), [((-4.5, -8.5, 2.0), (9.0, 19.0, 2.5), hp(31))])
        P.add('hair_fall', 'hair_back', (0, 10.5, 4.4), [((-4.2, 0, -0.6), (8.4, 9.0, 1.2), hp(32))], rot=(0.12, 0, 0))
    else:
        P.add('hair_back', 'head', (0, 0, 0), [((-4.5, -8.5, 2.0), (9.0, 11.5, 2.4), hp(31))])
        P.add('tail_1', 'head', (0, -8.6, 3.4), [((-2.5, 0, -1.2), (5.0, 9.0, 2.4), hp(40))], rot=(0.16, 0, 0))
        P.add('tail_2', 'tail_1', (0, 8.8, 0), [((-3.0, 0, -1.1), (6.0, 9.5, 2.2), hp(41))], rot=(-0.13, 0, 0))
        P.add('tail_3', 'tail_2', (0, 9.3, 0), [((-2.7, 0, -1.0), (5.4, 6.0, 2.0), hp(42))], rot=(-0.04, 0, 0))
        P.add('hair_bun', 'head', (0, 0, 0), [((-1.7, -10.0, -0.2), (3.4, 2.0, 3.4), hp(43))])
    for name, sx in (('r', -1), ('l', 1)):
        P.add(f'hair_{name}', 'head', (0, 0, 0), [((4.15 if sx > 0 else -4.75, -7.0, -3.5), (0.6, 9.0, 5.6), hp(33 + sx))])
        P.add(f'lock_{name}', 'head', (sx * 3.35, -2.5, -3.35), [((-0.7, 0, -0.6), (1.4, 9.5 if loose else 8.5, 1.2), hp(36 + sx))],
              rot=(0.05, 0, -sx * 0.04))


def add_guan(P, jade=False):
    """The guan over the knot: a gold cap, an engraved plate before it, the long pin through it with knobs at its ends."""
    plate = lambda f, x, y, W, H: (GOLD_DD if (f == 'front' and (x + y) % 3 == 0 and 0 < y < H - 1) else gold_paint(f, x, y, W, H))
    boxes = [((-1.45, -10.9, -0.3), (2.9, 1.6, 2.9), gold_paint), ((-1.7, -11.3, -0.7), (3.4, 1.9, 0.45), plate),
             ((-3.8, -10.2, 1.0), (7.6, 0.5, 0.5), gold_paint),
             ((-4.4, -10.45, 0.75), (1.0, 1.0, 1.0), gold_paint), ((3.4, -10.45, 0.75), (1.0, 1.0, 1.0), gold_paint)]
    if jade:
        boxes.append(((-0.7, -11.0, -0.85), (1.4, 0.9, 0.3), solid(JADE, JADE_D)))
    P.add('guan', 'head', (0, 0, 0), boxes)


def add_scarf(P, pfx=''):
    """The snakeskin scarf: round the neck over the collar, the two ends hanging down his chest, the right longer."""
    sp = lambda seed: (lambda f, x, y, W, H: RED_DD if f in ('top', 'bottom') else snake(x + seed, y, seed))
    P.add(pfx + 'scarf', 'body', (0, 0, 0), [((-3.8, -0.9, -2.95), (7.6, 2.0, 0.6), sp(1)), ((-4.3, -1.0, 2.0), (8.6, 2.1, 0.8), sp(2)),
                                             ((-4.6, -1.0, -2.7), (0.7, 2.1, 5.0), sp(3)), ((3.9, -1.0, -2.7), (0.7, 2.1, 5.0), sp(4))])
    P.add(pfx + 'scarf_r', 'body', (-2.3, 0.6, -2.85), [((-0.85, 0, -0.5), (1.7, 11.0, 0.5), sp(5))], rot=(-0.04, 0, 0.05))
    P.add(pfx + 'scarf_l', 'body', (2.3, 0.6, -2.85), [((-0.85, 0, -0.5), (1.7, 9.5, 0.5), sp(6))], rot=(-0.04, 0, -0.05))


def add_sash(P, rope=True, talisman_tuck=False):
    """The sash at the waist: a woven rope (red and brown strands twisted, a knot at his front left with two tasseled cords
    hanging), or plain black cloth (the scholar's) with one talisman tucked in it."""
    if rope:
        def braid(f, x, y, W, H):
            k = (x + y * 2) % 4
            return ROPE_L if k == 0 else (RED_D if k == 2 else ROPE)
        P.add('sash', 'body', (0, 0, 0), [((-4.35, 10.3, -2.35), (8.7, 1.2, 4.7), braid)])
        for i, dx in enumerate((1.6, 2.4)):
            P.add(f'cord_{i}', 'sash', (dx, 11.3, -2.45), [((-0.3, 0, -0.3), (0.6, 4.5 + i, 0.6), braid),
                                                           ((-0.45, 4.5 + i, -0.45), (0.9, 1.4, 0.9), solid(RED, RED_D))], rot=(-0.05, 0, 0))
    else:
        P.add('sash', 'body', (0, 0, 0), [((-4.35, 10.0, -2.35), (8.7, 1.6, 4.7), lambda f, x, y, W, H: BLK_L if y == 0 else BLK_D)])
    if talisman_tuck:
        P.add('tuck', 'sash', (2.6, 9.4, -2.55), [((-0.65, 0, -0.15), (1.3, 4.2, 0.2), talisman)], rot=(0, 0, -0.15))


def robe_paint(seed, panel_side, wave=False):
    """A robe half below the sash: black folds, the red striped panel's continuation on his left half (or the wave panel), a red hem."""
    def p(f, x, y, W, H):
        if f == 'top':
            return BLK_D
        if f == 'bottom':
            return BLK_DD
        if y >= H - 2:
            return RED if y == H - 2 else RED_D
        if f == 'front' and panel_side and 0 <= x - 2 <= 3 and not wave:
            if x - 2 in (0, 3):
                return RED_D
            return RED if y % 3 else RED_L
        if f == 'front' and wave and ((panel_side and x <= 2) or (not panel_side and x >= W - 3)):
            t = math.sin(y * 0.8 + x * 0.4) * 1.0
            return RED if abs(t) < 0.4 else RED_DD
        return black_cloth(x + {'front': 0, 'left': 12, 'back': 24, 'right': 36}[f], y, seed)
    return p


def add_robe(P, L=8.4, wave=False, pfx=''):
    """The hanfu's skirt to mid-shin, one half on each leg (the legs never cut through it walking), a band over the hips."""
    for leg, sx in (('right_leg', -1), ('left_leg', 1)):
        dz = 2.7 if sx < 0 else 2.55
        P.add(f'{pfx}robe_{leg[0]}', leg, (0, -0.6, 0), [((-2.8, 0, -dz), (5.6, L, 2 * dz), robe_paint(50 + sx, sx > 0, wave))],
              rot=(0, 0, -sx * 0.04))
    P.add(pfx + 'robe_hip', 'body', (0, 0, 0), [((-4.6, 10.6, -2.75), (9.2, 2.6, 5.5),
                                                 lambda f, x, y, W, H: BLK_D if f in ('top', 'bottom') else black_cloth(x, y, 57))])


def coat_paint(seed, xoff=0, band=True, inner=False):
    """The coat cloth: black in long folds, a red lattice band above the hem, the hem piped red; inside, the dark lining."""
    def p(f, x, y, W, H):
        if inner and f == 'front':
            return BLK_DD if (x + y) % 6 else BLK_D
        if f in ('top', 'bottom'):
            return BLK_DD
        if band and H - 7 <= y < H - 2:
            if y in (H - 7, H - 3):
                return RED_D
            return lattice(x + xoff, y)
        if y >= H - 2:
            return RED if y == H - 2 else RED_DD
        return black_cloth(x + xoff, y, seed, BLK, BLK_D, BLK_LL if noise(x, y // 6, seed) > 0.85 else BLK_L)
    return p


def edge_paint(f, x, y, W, H):
    return RED_L if (f == 'front' and y % 6 == 0) else (RED if f in ('front', 'top') else RED_D)


def add_coat(P, L=22.8, gear=False, pfx=''):
    """The floor-length coat worn open: a middle back panel, side panels turned forward, the fronts' panels running down at the
    sides, every front edge piped red, the red lattice band at the hem; slim shoulders on the body; a standing collar. Everything
    hangs off cape_1 so it sways as one."""
    z = 2.8 + (0.4 if gear else 0)
    mid = 8.0 + (0.8 if gear else 0)
    sw, sa = 4.8, 0.26
    dd, fw = 4.6, 1.9
    P.add(pfx + 'cape_1', 'body', (0, 0.2, z), [((-mid / 2, 0, 0), (mid, L, 0.5), coat_paint(80))], rot=(0.05, 0, 0))
    for side, sx in (('r', -1), ('l', 1)):
        x0 = 0 if sx > 0 else -sw
        P.add(f'{pfx}cape_s{side}', pfx + 'cape_1', (sx * mid / 2, 0, 0), [((x0, 0, 0), (sw, L, 0.5), coat_paint(81, 9 if sx > 0 else -9))],
              rot=(0, sx * sa, 0))
        P.add(f'{pfx}flap_{side}1', f'{pfx}cape_s{side}', (sx * sw, 0, 0.25), [((-0.25, 0, -dd), (0.5, L, dd), coat_paint(83, 3 * sx))],
              rot=(0, sx * (0.14 - sa), sx * 0.035))
        xi = -sx * fw
        P.add(f'{pfx}front_{side}1', f'{pfx}flap_{side}1', (0, 0, -dd), [((min(0, xi), 0, -0.5), (fw, L, 0.5), coat_paint(85, 5 * sx)),
                                                                        ((xi - 0.3, 0, -0.62), (0.6, L, 0.7), edge_paint)])
    infl = 0.3 if gear else 0.0
    for side, x0 in (('r', -8.6), ('l', 3.9)):
        P.add(f'{pfx}mantle_{side}', 'body', (0, 0, 0), [((x0, -0.5, -2.5), (4.7, 2.5, 5.0), coat_paint(87, band=False), infl)])
    P.add(pfx + 'collar', 'body', (0, 0.3, z), [((-4.6, -2.8, -0.3), (9.2, 3.0, 0.5), coat_paint(88, band=False)),
                                               ((-4.7, -3.1, -0.35), (9.4, 0.4, 0.6), edge_paint)], rot=(-0.3, 0, 0))


def sleeve_paint(seed):
    """A wide coat sleeve: black folds, the red lattice cuff above a red piped edge."""
    def p(f, x, y, W, H):
        if f == 'top':
            return BLK_D
        if f == 'bottom':
            return BLK_DD
        if H - 6 <= y < H - 1:
            return RED_D if y == H - 6 else lattice(x + {'front': 0, 'left': 10, 'back': 20, 'right': 30}[f], y)
        if y == H - 1:
            return RED
        return black_cloth(x + {'front': 0, 'left': 10, 'back': 20, 'right': 30}[f], y, seed)
    return p


def add_sleeves(P, gear=False, pfx=''):
    """The wide sleeves over his arms, to the wrist, a drape hanging below each forearm behind."""
    infl = 0.25 if gear else 0.0
    for arm, sx in (('right_arm', -1), ('left_arm', 1)):
        x0 = -3.55 if sx < 0 else -1.55
        P.add(f'{pfx}sleeve_{arm[0]}', arm, (0, 0, 0), [((x0, -2.4, -2.55), (5.1, 9.4, 5.1), sleeve_paint(60 + sx), infl)])
        P.add(f'{pfx}drape_{arm[0]}', f'{pfx}sleeve_{arm[0]}', (sx * 1.0 - (1.0 if sx < 0 else -1.0), 7.0, 1.0),
              [((-2.5, 0, -1.4), (5.0, 4.6, 2.8), sleeve_paint(62 + sx))], rot=(0.18, 0, 0))


# the staff's own colours, sampled off the sprite
ST_RED, ST_RED_L, ST_RED_D, ST_RED_DD = hexc(0xB71E11), hexc(0xCE3418), hexc(0x92100B), hexc(0x400D08)
ST_RIM, ST_GOLD = hexc(0xC05A2A), hexc(0xE8A24C)
ST_BR, ST_BR_L, ST_BR_D, ST_BR_DD = hexc(0x5E3C22), hexc(0x8C6038), hexc(0x3A2414), hexc(0x160C06)


def staff_at(f, x, y, W, H):
    """A texel of a box laid along z: (how far from its front end, how far round it), or None on its two ends."""
    if f in ('front', 'back'):
        return None
    if f == 'top':
        return H - 1 - y, x
    if f == 'left':
        return x, H + y
    if f == 'bottom':
        return y, 2 * W + (W - 1 - x)
    return W - 1 - x, 3 * H + (H - 1 - y)


def staff_cloth(seed, slant=1):
    """Brown cloth wound round a shaft laid along z: slanting turns, a black crease between them, one edge of each lit."""
    def p(f, x, y, W, H):
        at = staff_at(f, x, y, W, H)
        if at is None:
            return ST_BR_D if 0 < x < W - 1 and 0 < y < H - 1 else ST_BR_DD
        a, c = at
        turn = a + slant * (c // 2) + seed
        k = turn % 5
        if k == 0:
            return ST_BR_DD
        if k == 1:
            return ST_BR_L if noise(turn // 5, c // 2, seed) > 0.3 else ST_BR
        return ST_BR_D if k == 4 or noise(turn // 5, c // 2, seed + 3) > 0.7 else ST_BR
    return p


def staff_sheet(seed):
    """A talisman sheet wound round the staff: red paper in brushy patches, an orange line down each edge, gold strokes."""
    def p(f, x, y, W, H):
        at = staff_at(f, x, y, W, H)
        if at is None:
            return ST_RED_DD
        a, c = at
        n = H if f in ('top', 'bottom') else W
        if a == 0 or a == n - 1:
            return ST_RIM
        if (c + 2 * a + seed) % 5 == 0 and noise(a, c, seed) > 0.25:
            return ST_GOLD
        h = noise(a, c // 2, seed + 5)
        return ST_RED_D if h > 0.72 else (ST_RED_L if h < 0.25 else ST_RED)
    return p


def staff_tail(f, x, y, W, H):
    """The torn end of the cloth, hanging off the foot: its lower edge in rags."""
    if f == 'bottom':
        return None
    if f in ('left', 'right') and y >= H - (0, 2, 1, 3)[x % 4]:
        return None
    if f in ('front', 'back') and y >= H - 2:
        return None
    return ST_BR_DD if x == 0 else (ST_BR_L if (x + y) % 4 == 1 else ST_BR)


# (z centre, length along the staff, width, tilt in 22.5 degree steps, axis) of each sheet, foot to head, off the sprite (the
# grip at 0): leaning pairs, fat at BOTH ends, slim through the middle
STAFF_SHEETS = [(-19.3, 2.5, 2.5, 1, 0), (-16.8, 2.5, 3.0, -1, 0), (-13.4, 2.0, 2.5, 1, 0), (-11.5, 2.0, 2.5, 0, 0), (-9.4, 2.0, 2.5, -1, 0),
                (-5.4, 2.0, 2.0, 1, 0), (-2.9, 2.0, 2.0, -1, 0),
                (1.9, 1.5, 2.0, 0, 0), (3.5, 2.0, 2.0, 1, 0), (5.4, 2.0, 2.0, -1, 0), (8.8, 2.0, 2.5, -1, 0),
                (12.2, 2.5, 3.0, 1, 0), (14.0, 1.5, 2.5, -1, 0), (15.5, 2.0, 3.0, 0, 0), (17.2, 2.5, 3.5, 1, 0), (19.2, 2.5, 3.0, -1, 0)]
# (z centre, length, width, tilt, axis) of the cloth's lumps between them, and the fatter core under each end
STAFF_LUMPS = [(-21.0, 1.5, 2.0, 0, 0), (-15.2, 1.5, 3.0, 1, 0), (-7.4, 2.0, 2.0, -1, 0), (7.1, 1.5, 2.0, 1, 0), (10.6, 2.0, 2.5, -1, 0)]
STAFF_CORES = [(-20.0, 11.5, 2.0), (11.5, 8.5, 2.5)]


def add_staff(P, parent='right_arm', hand=(-1, 9.6, 0), rest=0.7, front=22.0, back=20.0, pfx='staff'):
    """The staff in his fist, sheet for sheet after the sprite (origin at the fist, a little past the middle; its front end (-z)
    tips down to the ground, the back end up): slim where he grips it, clubbed at both ends, slanting talisman sheets in leaning
    pairs with brown cloth bunched between, a torn tail of cloth hanging off the foot. Every tilt is 22.5 degrees on one axis, so
    the item model (bake_block) can carry it too."""
    step = math.radians(22.5)
    seg = (front + back) / 3
    P.add(pfx, parent, hand, [((-0.75, -0.75, -front + i * seg), (1.5, 1.5, seg), staff_cloth(1 + 2 * i)) for i in range(3)]
          + [((-0.5, -0.5, back), (1.0, 1.0, 1.0), staff_cloth(2)), ((-0.5, -0.5, -front - 1.0), (1.0, 1.0, 1.0), staff_cloth(4))]
          + [((-w / 2, -w / 2, z), (w, w, l), staff_cloth(6 + n, -1)) for n, (z, l, w) in enumerate(STAFF_CORES)], rot=(rest, 0, 0))
    for tag, rows, paint in (('t', STAFF_SHEETS, staff_sheet), ('w', STAFF_LUMPS, staff_cloth)):
        for n, (zc, l, w, tilt, axis) in enumerate(rows):
            r = [0, 0, 0]
            r[axis] = tilt * step
            P.add(f'{pfx}_{tag}{n}', pfx, (0, 0, zc), [((-w / 2, -w / 2, -l / 2), (w, w, l), paint(20 + 3 * n))], rot=tuple(r))
    P.add(f'{pfx}_tail', pfx, (0, 1.0, -front + 1.6), [((-0.25, 0, -0.9), (0.5, 2.8, 1.8), staff_tail)], rot=(-step, 0, 0))


def jiaqiu_parts():
    P = tw.parts(160)
    add_qiu_hair(P)
    add_guan(P)
    add_scarf(P)
    add_sash(P)
    add_robe(P)
    add_coat(P)
    add_sleeves(P)
    add_staff(P)
    return P.s, P.parts


def scholar_parts():
    P = tw.parts(96)
    add_qiu_hair(P, loose=True)
    add_sash(P, rope=False, talisman_tuck=True)
    add_robe(P, L=9.6)
    for arm, sx in (('right_arm', -1), ('left_arm', 1)):         # plain wide sleeves, no coat
        x0 = -3.5 if sx < 0 else -1.5
        P.add(f'sleeve_{arm[0]}', arm, (0, 0, 0), [((x0, -2.3, -2.5), (5.0, 9.0, 5.0),
                                                    lambda f, x, y, W, H: BLK_D if f in ('top', 'bottom') else
                                                    (BLK_L if y == H - 1 else black_cloth(x, y, 70)))])
    return P.s, P.parts


# ===================================================================================================== the Mao Branch
def bandage(x, y, seed=0):
    """Grey cloth wraps wound on a slant, each turn's edge dark."""
    k = (y * 2 + x + seed) % 8
    if k == 0:
        return GRY_DD
    if k == 1:
        return GRY_LL
    if k in (2, 3):
        return GRY_L
    return GRY if k < 7 else GRY_D


def mao_head(eye_side):
    """The bound face: grey wraps over it all but one yellow eye glaring out (eye_side: x of the eye), black hair at the sides."""
    def p(f, x, y, W, H):
        if f == 'front':
            if y < 3:
                return hair_px(x, y, 81)
            if (x <= 0 or x >= 15) and y < 14:
                return hair_px(x, y, 82)
            if y in (7, 8) and eye_side <= x <= eye_side + 2:
                return YEL_L if (x == eye_side + 1 and y == 7) else YEL
            if y in (6, 9) and eye_side <= x <= eye_side + 2:
                return GRY_DD
            return bandage(x, y, 83)
        if f == 'top':
            return hair_px(x, y, 84)
        if f == 'bottom':
            return GRY_D
        if f == 'back':
            return hair_px(x, y, 85)
        return bandage(x, y, 86) if y >= 6 else hair_px(x, y, 87)
    return p


def mao_hat_layer(f, x, y, W, H):
    if f in ('front', 'top', 'bottom'):
        return None
    return hair_px(x, y, 88) if y < 12 or f == 'back' else None


def hare_sigil(x, y, cx, cy):
    """A small hare's head: two long ears and a round face (the branch's sign)."""
    dx, dy = x - cx, y - cy
    if dy >= 0 and dx * dx + (dy - 2) ** 2 <= 4.5:
        return True
    return -5 <= dy < 0 and (dx in (-1, 1) or (dx in (-2, 2) and dy < -2))


def mao_robe(sig=GRY_LL, sash=YEL):
    def p(f, x, y, W, H):
        if f == 'top':
            return GRY_D
        if f == 'bottom':
            return BLK_DD
        if f == 'front':
            if abs(x - (2 + y * 0.5)) < 1.2 and y < 18:
                return bandage(x, y, 91)                          # the strap across the chest
            if hare_sigil(x, y, 11, 8):
                return sig
            if y in (19, 20):
                return sash if y == 19 else YEL_D
        c = black_cloth(x + (20 if f == 'back' else 0), y, 92, BLK_L, BLK, BLK_LL)
        return c
    return p


def mao_arm(f, x, y, W, H):
    if f == 'top':
        return BLK_D
    if f == 'bottom':
        return GRY_D
    if y >= 10:
        return bandage(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 93)
    return black_cloth(x, y, 94, BLK_L, BLK, BLK_LL)


def mao_leg(f, x, y, W, H):
    if f == 'top':
        return BLK_D
    if f == 'bottom':
        return GRY_DD
    if y >= H - 2:
        return GRY_DD
    if y >= 11:
        return bandage(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 95)
    return black_cloth(x, y, 96, BLK, BLK_D, BLK_L)


def mao_skin(eye_side):
    s = Sheet()
    s.box(0, 0, 8, 8, 8, mao_head(eye_side))
    s.box(32, 0, 8, 8, 8, mao_hat_layer)
    s.box(16, 16, 8, 12, 4, mao_robe())
    s.box(40, 16, 4, 12, 4, mao_arm)
    s.box(32, 48, 4, 12, 4, mao_arm)
    s.box(0, 16, 4, 12, 4, mao_leg)
    s.box(16, 48, 4, 12, 4, mao_leg)
    return s


def hat_paint(seed):
    """The hat's roof: dark lacquered slats running out from the crown, each slat's edge lit, the rim darker."""
    def p(f, x, y, W, H):
        if f == 'bottom':
            return HAT_D
        if f != 'top':
            return HAT_D if y else HAT
        if x % 4 == 0:
            return HAT_L
        if x % 4 == 1 and noise(x, y, seed) > 0.6:
            return HAT_L
        return HAT if noise(x // 4, y // 3, seed) > 0.3 else HAT_D
    return p


def add_hat(P, big=False, pfx=''):
    """The wide hat: four slatted roof plates sloping down from a crown knob, yellow streamers hanging from its sides."""
    r = 10.4 if big else 9.6
    y0 = -10.6 if big else -10.4
    sl = 0.40
    P.add(pfx + 'hat_f', 'head', (0, y0, 0), [((-r, 0, -r), (2 * r, 0.6, r), hat_paint(1))], rot=(sl, 0, 0))
    P.add(pfx + 'hat_b', 'head', (0, y0, 0), [((-r, 0, 0), (2 * r, 0.6, r), hat_paint(2))], rot=(-sl, 0, 0))
    P.add(pfx + 'hat_r', 'head', (0, y0 - 0.05, 0), [((-r, 0, -r), (r, 0.6, 2 * r), hat_paint(3))], rot=(0, 0, -sl))
    P.add(pfx + 'hat_l', 'head', (0, y0 - 0.05, 0), [((0, 0, -r), (r, 0.6, 2 * r), hat_paint(4))], rot=(0, 0, sl))
    P.add(pfx + 'hat_top', 'head', (0, 0, 0), [((-1.2, y0 - 1.6, -1.2), (2.4, 1.6, 2.4), solid(HAT_L, HAT_D))])
    P.add(pfx + 'hat_band', 'head', (0, 0, 0), [((-4.3, -9.0, -4.3), (8.6, 1.0, 8.6), solid(HAT_D))])
    streamer = lambda f, x, y, W, H: (YEL_L if (f == 'front' and x == 0) else (YEL_D if (y % 5 == 4 or f != 'front') else YEL))
    for i, (x, z, L) in enumerate(((-6.4, -4.6, 11.0), (6.4, -4.6, 11.0), (-7.4, 2.4, 8.0), (7.4, 2.4, 8.0))):
        P.add(f'{pfx}streamer_{i}', 'head', (x, y0 + abs(x) * math.sin(sl) + 0.3, z), [((-0.5, 0, -0.1), (1.0, L, 0.2), streamer)],
              rot=(0.05, 0, 0))


def tatter_paint(seed):
    """Layered dark robe hanging off the waist: black panels, ragged at the hem (the last rows cut away in teeth)."""
    def p(f, x, y, W, H):
        if f == 'top':
            return BLK_D
        if f == 'bottom':
            return BLK_DD
        xx = x + {'front': 0, 'left': 12, 'back': 24, 'right': 36}[f]
        if y >= H - 3 and (xx % 4) < (y - (H - 3)) + 1 + (noise(xx, 0, seed) > 0.5):
            return None
        return black_cloth(xx, y, seed, BLK_L, BLK, BLK_LL)
    return p


def add_tatters(P, L=9.0):
    for leg, sx in (('right_leg', -1), ('left_leg', 1)):
        dz = 2.7 if sx < 0 else 2.55
        P.add(f'tatter_{leg[0]}', leg, (0, -0.6, 0), [((-2.85, 0, -dz), (5.7, L, 2 * dz), tatter_paint(100 + sx))], rot=(0, 0, -sx * 0.05))
    P.add('tatter_hip', 'body', (0, 0, 0), [((-4.7, 10.2, -2.8), (9.4, 3.0, 5.6), tatter_paint(103))])
    yt = lambda f, x, y, W, H: YEL_D if f != 'front' else (YEL_L if x == 0 else YEL)
    P.add('tabs', 'body', (0, 0, 0), [((-2.2, 10.2, -2.95), (1.6, 6.0, 0.2), yt), ((0.8, 10.2, -2.95), (1.4, 4.6, 0.2), yt)])
    P.add('neckwrap', 'body', (0, 0, 0), [((-3.6, -1.0, -2.6), (7.2, 2.0, 5.2), lambda f, x, y, W, H: bandage(x, y, 104))])


def zhanmadao_edge(f, x, y, W, H):
    return YEL_L if (f in ('right', 'left') and y % 4 == 0) else YEL


def glyph_blade(f, x, y, W, H):
    """The long blade's flat: dark steel with Q Corp glyphs etched in faint yellow down it."""
    if f in ('top', 'bottom'):
        return STEEL_D
    if (y % 9) in (2, 3, 5) and 0 < x < W - 1 and (x + y) % 3 == 0:
        return YEL_D
    return STEEL if noise(x, y // 3, 9) > 0.3 else STEEL_D


def add_zhanmadao(P, parent='right_arm', hand=(-1, 9.6, 0), rest=0.35, pfx='blade'):
    """The zhanmadao: a long wrapped grip through the fist, a small square guard, then a long straight single-edged blade (its
    edge down, glowing yellow) ending in a clipped point."""
    P.add(pfx, parent, hand, [((-0.55, -0.6, -1.5), (1.1, 1.2, 9.0), lambda f, x, y, W, H: bandage(x, y, 110)),
                              ((-1.2, -1.4, -2.2), (2.4, 2.8, 0.7), solid(STEEL_L, STEEL_D)),
                              ((-0.35, -1.1, -18.2), (0.7, 2.0, 16.0), glyph_blade),
                              ((-0.28, 0.9, -18.2), (0.56, 0.6, 16.0), zhanmadao_edge),
                              ((-0.35, -0.6, -20.0), (0.7, 1.3, 1.8), glyph_blade)], rot=(rest, 0, 0))


def case_paint(f, x, y, W, H):
    """The red lacquered blade-case: dark red wood, a glowing red line inlaid down each face and a glyph in it every few units."""
    if f in ('top', 'bottom'):
        return CASE_D
    if x in (0, W - 1):
        return CASE_D
    mid = (W - 1) / 2
    if abs(x - mid) < 0.6 and y % 2 == 0:
        return CASE_G
    if y % 10 in (4, 5) and abs(x - mid) < W * 0.3:
        return CASE_G
    return CASE if noise(x, y, 12) > 0.25 else CASE_L


def add_case(P, parent, piv, rot, L=20.0, pfx='case', hilt=True):
    P.add(pfx, parent, piv, [((-1.3, -0.9, -L), (2.6, 1.8, L), case_paint),
                             ((-1.45, -1.05, -L - 0.4), (2.9, 2.1, 0.6), solid(STEEL_L, STEEL_D))], rot=rot)
    if hilt:
        P.add(pfx + '_hilt', pfx, (0, 0, 0), [((-0.5, -0.55, 0), (1.0, 1.1, 5.0), lambda f, x, y, W, H: bandage(x, y, 120)),
                                              ((-1.0, -1.0, 0), (2.0, 2.0, 0.5), solid(STEEL_L, STEEL_D))])


def mao_parts(variant):
    P = tw.parts(128)
    add_hat(P)
    add_tatters(P)
    if variant == 'a':
        add_zhanmadao(P)
    else:
        add_case(P, 'right_arm', (-1, 9.6, 0), (0.35, 0, 0), L=18.0, hilt=False)
        P.add('case_grip', 'case', (0, 0, 0), [((-0.5, -0.55, 0), (1.0, 1.1, 3.0), lambda f, x, y, W, H: bandage(x, y, 121))])
    return P.s, P.parts


# ===================================================================================================== Zilu
def zilu_robe(f, x, y, W, H):
    if f == 'top':
        return GRY_D
    if f == 'bottom':
        return BLK_DD
    if f == 'front' and 5 <= x <= 10 and y < 14:
        return bandage(x, y, 130)                                 # the scarf's knot over the chest
    if f == 'front' and y in (18, 19):
        return YEL if y == 18 else YEL_D
    return black_cloth(x + (20 if f == 'back' else 0), y, 131, BLK, BLK_D, BLK_L)


def zilu_head(f, x, y, W, H):
    """Zilu's head: grey wraps bound over her face from the right, but left open round her left eye (dark skin, a yellow eye with a
    dark pupil, a dark lid over it); the wraps' top edge runs on a slant just under the eye; her fringe over the brow, long hair
    at the sides (after her art)."""
    if f == 'front':
        if y < 3:
            return hair_px(x, y, 81)
        if x <= 0 or (x >= 15 and y < 14):
            return hair_px(x, y, 82)
        edge = 5.4 + (x - 7) * 0.7                                   # the wraps' upper edge, slanting down toward her left
        inside = ((x - 10.8) / 4.2) ** 2 + ((y - 5.2) / 3.0) ** 2 <= 1.0
        if inside and y < edge:
            if y == 3:
                return ZSK_DD                                         # the fringe's shadow
            if y == 4 and 9 <= x <= 13:
                return ZSK_DD                                         # the lid
            if y == 5:
                if x in (10, 12):
                    return YEL
                if x == 11:
                    return EYE_D
                if x in (9, 13):
                    return ZSK_DD
            if y == 6 and 10 <= x <= 12:
                return YEL_D
            if y >= edge - 1.0:
                return ZSK_D                                          # shade where the wraps bite in
            return ZSK
        if inside and y < edge + 1.0:
            return GRY_LL                                             # the wraps' lit top edge
        return bandage(x, y, 83)
    return mao_head(9)(f, x, y, W, H)


def zilu_skin():
    s = Sheet()
    s.box(0, 0, 8, 8, 8, zilu_head)
    s.box(32, 0, 8, 8, 8, mao_hat_layer)
    s.box(16, 16, 8, 12, 4, zilu_robe)
    s.box(40, 16, 4, 12, 4, mao_arm)
    s.box(32, 48, 4, 12, 4, mao_arm)
    s.box(0, 16, 4, 12, 4, mao_leg)
    s.box(16, 48, 4, 12, 4, mao_leg)
    return s


def zilu_coat_paint(seed, xoff=0, hares=False):
    """Her long black coat: long folds; on the front panels' hems, a black hare with a yellow eye worked in."""
    def p(f, x, y, W, H):
        if f in ('top', 'bottom'):
            return BLK_DD
        if hares and f == 'front' and y > H - 14:
            cx, cy = W // 2, H - 8
            if hare_sigil(x, y, cx, cy):
                return YEL if (x == cx + 1 and y == cy + 1) else GRY_DD
        if y >= H - 1:
            return GRY_D
        return black_cloth(x + xoff, y, seed, BLK, BLK_D, BLK_L)
    return p


def zblade(y_back, y_front, seed):
    """Her blade's flat: black steel, olive-yellow creeping in streaks toward the tip (y_back at the box's grip end, y_front at
    its tip end: how much of it has gone yellow); the spine dark, the edge lit."""
    def p(f, x, y, W, H):
        if f in ('front', 'back'):
            return ZB_D
        if f in ('top', 'bottom'):
            return ZB_D if f == 'top' else (ZY_L if y_front > 0.5 else ZB_L)
        t = 1.0 - tw.side_front(f, x, W) / max(1, W - 1)              # 0 at the tip end, 1 at the grip end
        q = y_front + (y_back - y_front) * t
        n = noise(y, tw.side_front(f, x, W) // 3, seed)
        if n < q:
            return ZY_L if n < q - 0.45 else (ZY if n < q - 0.12 else ZY_D)
        if y == H - 1:
            return ZB_L
        return ZB if noise(x // 2, y, seed + 1) > 0.25 else ZB_D
    return p


def collar_paint(f, x, y, W, H):
    """The grey plates bound round the blade's base, a dark seam between each, embers glowing red through the seams near the grip."""
    if f in ('front', 'back'):
        return GRY_DD
    a = tw.side_front(f, x, W) if f in ('left', 'right') else y
    if a % 4 == 3:
        return CASE_G if (a > 6 and noise(a, y if f in ('left', 'right') else x, 3) > 0.62) else GRY_DD
    return GRY_L if (a % 4 == 0) else (GRY if noise(a, y, 4) > 0.3 else GRY_D)


def add_zilu_blade(P, parent='right_arm', hand=(-1, 9.6, 0), rest=0.18, pfx='blade'):
    """Zilu's own blade (after her SD sword): a long knobbed grip in grey wraps, a pommel; grey plates bound round the blade's
    base with embers in the seams; then a long, broad, straight black blade, its last third gone olive-yellow, ending square."""
    grip = lambda f, x, y, W, H: bandage(x, y, 110)
    knob = lambda f, x, y, W, H: GRY_DD if f in ('front', 'back') else bandage(x + 3, y, 111)
    # Sized from her art: the whole sword runs from above her shoulder to the floor (~1.2x her height), the blade broad.
    P.add(pfx, parent, hand, [((-0.65, -0.65, -1.0), (1.3, 1.3, 10.6), grip),
                              ((-0.9, -0.9, 8.6), (1.8, 1.8, 0.9), solid(STEEL, STEEL_D)),
                              ((-0.55, -0.55, 9.5), (1.1, 1.1, 0.5), solid(GRY_L, STEEL_D)),
                              ((-0.65, -1.75, -7.4), (1.3, 4.1, 6.4), collar_paint),
                              ((-0.35, -1.3, -17.4), (0.7, 3.5, 10.0), zblade(0.0, 0.05, 112)),
                              ((-0.35, -1.3, -23.9), (0.7, 3.5, 6.5), zblade(0.05, 0.55, 113)),
                              ((-0.35, -1.3, -29.3), (0.7, 3.5, 5.4), zblade(0.55, 0.95, 114)),
                              ((-0.35, -0.05, -30.5), (0.7, 2.25, 1.2), zblade(0.95, 1.0, 115))], rot=(rest, 0, 0))
    for i, z in enumerate((0.4, 3.1, 5.7, 7.9)):                      # the knobs in the grip's wrapping
        P.add(f'{pfx}_k{i}', pfx, (0, 0, z), [((-0.8, -0.8, -0.35), (1.6, 1.6, 0.7), knob)], rot=(0, 0, 0.4 * i))


def butcher_paint(trim=True):
    """The Butcherblade's case (length along z, mouth at z 0): dark lacquer, a gold line down each long edge, gold bands at the
    mouth, the waist and the foot."""
    def p(f, x, y, W, H):
        if f in ('front', 'back'):
            return GOLD_D
        if f in ('left', 'right'):
            a, c, n = tw.side_front(f, x, W), y, H
        else:
            a, c, n = y, x, W
        if trim and c in (0, n - 1):
            return GOLD_D
        return BUT_L if noise(a // 2, c, 160) > 0.78 else (BUT if noise(a, c, 161) > 0.3 else BUT_D)
    return p


def window_paint(f, x, y, W, H):
    """A window in the case, glowing red, a gold glyph writhing down it, its frame dark red."""
    if f != 'bottom' and f != 'top':
        return WIN_D
    if x in (0, W - 1) or y in (0, H - 1):
        return WIN_D
    cx = (W - 1) / 2 + math.sin(y * 0.9) * 1.2
    if abs(x - cx) < 0.7 and 1 < y < H - 2:
        return GOLD_LL
    if y in (3, 7) and abs(x - (W - 1) / 2) < 2.2:
        return GOLD_L
    return WIN_L if (abs(x - (W - 1) / 2) < 1.2 and noise(x, y, 162) > 0.5) else WIN


def chain_paint(f, x, y, W, H):
    k = (x + y) % 3
    return CHN_L if k == 0 else (CHN if k == 1 else CHN_D)


def add_butcher(P, parent='body', piv=(2.5, -6.3, 6.0), rot=(1.57, 0, 0.32), L=31.0, pfx='butcher'):
    """The Butcherblade sheathed across her back (after her art): a long coffin-like case in dark lacquer, eight-sided, gold-banded,
    a red window with a gold glyph near each end, rusted chains wound round it; its hilt stands over her left shoulder, grey
    wraps marbled with rust under an orange cap. Origin at the mouth, the case running down local -z.
    Sized from her art and SD idle: cap to foot ~1.15x her height, the cap well above her hat, the foot by her right ankle."""
    P.add(pfx, parent, piv, [((-1.9, -1.1, -L), (3.8, 2.2, L), butcher_paint()),
                             ((-1.3, -1.45, -L + 0.3), (2.6, 2.9, L - 0.6), butcher_paint(False)),
                             ((-2.1, -1.6, -1.0), (4.2, 3.2, 1.0), gold_paint),
                             ((-2.1, -1.6, -L * 0.55 - 0.4), (4.2, 3.2, 0.8), gold_paint),
                             ((-2.1, -1.6, -L), (4.2, 3.2, 1.2), gold_paint),
                             ((-1.35, -0.9, -L - 0.6), (2.7, 1.8, 0.6), solid(BUT_D))], rot=rot)
    for i, (z0, l) in enumerate(((-10.0, 7.0), (-L + 2.0, 6.0))):    # the windows, out on both flats
        for side, y0 in (('o', 1.45), ('i', -1.6)):
            P.add(f'{pfx}_win{i}{side}', pfx, (0, 0, 0), [((-1.05, y0, z0), (2.1, 0.15, l), window_paint)])
    for i, z in enumerate((-11.0, -11.6, -L + 8.5, -L + 9.1)):        # chains round it
        P.add(f'{pfx}_chain{i}', pfx, (0, 0, z), [((-2.15, -1.8, -0.2), (4.3, 3.6, 0.4), chain_paint)], rot=(0.25 * (-1) ** i, 0, 0))
    P.add(f'{pfx}_dangle', pfx, (2.1, 1.1, -11.6), [((-0.2, -0.2, -4.5), (0.4, 0.4, 4.5), chain_paint)], rot=(-0.3, 0.2, 0))
    hilt = lambda f, x, y, W, H: (GRY_DD if f in ('front', 'back') else
                                  (RUST if noise(x + y * 2, y // 3, 163) > 0.62 else bandage(x, y, 164)))
    P.add(f'{pfx}_hilt', pfx, (0, 0, 0), [((-0.7, -0.7, 0.2), (1.4, 1.4, 7.2), hilt),
                                          ((-1.1, -1.1, 0.0), (2.2, 2.2, 0.5), solid(GOLD_D, GOLD_DD)),
                                          ((-1.0, -1.0, 7.3), (2.0, 2.0, 1.0),
                                           lambda f, x, y, W, H: CAP_L if f == 'back' else (CAP_D if f == 'front' else CAP)),
                                          ((-0.6, -0.6, 8.3), (1.2, 1.2, 0.3), solid(CAP_D))])


def zilu_parts():
    P = tw.parts(160)
    add_hat(P, big=True)
    P.add('hair_back', 'head', (0, 0, 0), [((-4.5, -8.4, 2.0), (9.0, 18.0, 2.4), hp(140))])
    for name, sx in (('r', -1), ('l', 1)):
        P.add(f'hair_{name}', 'head', (0, 0, 0), [((4.15 if sx > 0 else -4.75, -7.6, -3.6), (0.6, 13.0, 5.6), hp(141 + sx))])
    # the coat: back panel and front panels to the shins, open; her scarf over it
    L = 20.0
    P.add('cape_1', 'body', (0, 0.2, 2.8), [((-4.4, 0, 0), (8.8, L, 0.5), zilu_coat_paint(150))], rot=(0.05, 0, 0))
    for side, sx in (('r', -1), ('l', 1)):
        P.add(f'cape_s{side}', 'cape_1', (sx * 4.4, 0, 0), [((0 if sx > 0 else -0.5, 0, -5.0), (0.5, L, 5.3), zilu_coat_paint(151, 4 * sx))],
              rot=(0, -sx * 0.12, sx * 0.04))
        P.add(f'front_{side}1', f'cape_s{side}', (0, 0, -5.0), [((min(0, -sx * 2.4), 0, -0.5), (2.4, L, 0.5), zilu_coat_paint(152, 6 * sx, True))])
        P.add(f'sleeve_{side}', 'right_arm' if sx < 0 else 'left_arm', (0, 0, 0),
              [((-3.45 if sx < 0 else -1.45, -2.3, -2.45), (4.9, 9.6, 4.9), lambda f, x, y, W, H: BLK_D if f in ('top', 'bottom') else black_cloth(x, y, 153))])
    def scarf(f, x, y, W, H):
        return GRY_DD if f in ('top', 'bottom') else (GRY_LL if y % 7 == 0 else bandage(x, y, 154))
    P.add('scarf', 'body', (0, 0, 0), [((-4.2, -1.4, -3.0), (8.4, 2.6, 6.0), scarf)])
    P.add('scarf_end', 'body', (-1.6, 1.0, -3.0), [((-1.4, 0, -0.5), (2.8, 15.0, 0.5), scarf)], rot=(-0.06, 0, 0.04))
    P.add('tabs', 'body', (0, 0, 0), [((1.0, 10.0, -2.45), (1.4, 7.0, 0.2), lambda f, x, y, W, H: YEL if f == 'front' else YEL_D),
                                      ((2.6, 10.0, -2.45), (1.2, 5.0, 0.2), lambda f, x, y, W, H: YEL if f == 'front' else YEL_D)])
    add_butcher(P)                                                # the Butcherblade on her back, hilt over her left shoulder
    add_zilu_blade(P)
    return P.s, P.parts


# ===================================================================================================== the Lord of Hongyuan Identity
def pinky_id_suit(slim):
    """His clothes for a player in the Identity (the skin layout, drawn just over theirs): the robe with its red wave panel, the
    black sleeves to the red cuff (their own hand bare below it), the trousers and red-bowed boots. No head: theirs stays theirs."""
    s = Sheet()
    aw = 3 if slim else 4
    body = q_body(panel=False, wave=True)

    def sleeve(f, x, y, W, H):
        if f == 'bottom' or y >= H - 4:
            return None
        return q_arm(f, x, y, W, H)

    s.box(16, 16, 8, 12, 4, body)
    s.box(40, 16, aw, 12, 4, sleeve)
    s.box(32, 48, aw, 12, 4, sleeve)
    s.box(0, 16, 4, 12, 4, q_leg(True))
    s.box(16, 48, 4, 12, 4, q_leg(True))
    return s


def pinky_suit_parts():
    """The Identity's parts, sized over a player (and their armour layer): the coat, the scarf, the robe, wide sleeves; on the head
    the gold guan with its jade, and the red wrap round the brow and over the right eye."""
    P = tw.parts(160)
    P.add('id_knot', 'head', (0, 0, 0), [((-1.7, -9.5, -0.2), (3.4, 1.7, 3.4), hp(201))])
    add_guan(P, jade=True)
    wrap = lambda f, x, y, W, H: RED_DD if f in ('top', 'bottom') else (RED_L if (x + y) % 5 == 0 else (RED_D if (x - y) % 5 == 0 else RED))
    P.add('id_band', 'head', (0, 0, 0), [((-4.5, -7.6, -4.55), (9.0, 1.4, 9.1), wrap)], rot=(0, 0, 0))
    P.add('id_patch', 'head', (0, 0, 0), [((-4.2, -6.8, -4.65), (3.7, 4.2, 0.4), wrap)], rot=(0, 0, 0.14))
    # the long high tail of his hair, near black with blue in its sheen, from the knot to the backs of his knees
    tail = lambda seed: (lambda f, x, y, W, H: hexc(0x0C0B14) if f in ('top', 'bottom') else
                         (lambda t: hexc(0x0C0B14) if t < 0.24 else hexc(0x4A4870) if t > 0.92 else hexc(0x2C2A44) if t > 0.72 else hexc(0x191826))(noise(x, y // 5, seed)))
    P.add('tail_1', 'head', (0, -8.9, 3.2), [((-2.3, 0, -0.9), (4.6, 9.5, 2.2), tail(140))], rot=(0.2, 0, 0))
    P.add('tail_2', 'tail_1', (0, 9.2, 0), [((-2.8, 0, -0.8), (5.6, 10.0, 2.0), tail(141))], rot=(-0.1, 0, 0))
    P.add('tail_3', 'tail_2', (0, 9.7, 0), [((-2.3, 0, -0.7), (4.6, 5.5, 1.7), tail(142)), ((-1.3, 5.5, -0.5), (2.6, 2.6, 1.2), tail(143))], rot=(-0.05, 0, 0))
    add_scarf(P)
    add_robe(P, wave=True)
    add_coat(P, L=22.6, gear=True)
    add_sleeves(P, gear=True)
    return P.s, P.parts


GD_STEEL, GD_STEEL_D, GD_STEEL_L, GD_STEEL_LL = hexc(0x6E6A74), hexc(0x2A272E), hexc(0xA8A4AE), hexc(0xE6E2E8)
GD_BLK, GD_BLK_L = hexc(0x120C10), hexc(0x2A1A20)
GD_CRI, GD_CRI_D, GD_CRI_L = hexc(0x8E2030), hexc(0x4E1018), hexc(0xC8485A)
GD_PINK = hexc(0xE0A0A8)


def gd_blade_paint(z0, seed=5):
    """The blade's flat, black marbled with crimson veins; along the cutting edge a ragged silver band going pink. {@code z0}: how
    far down the blade this piece starts (so the marbling runs on from piece to piece)."""
    def p(f, x, y, W, H):
        if f in ('left', 'right'):
            a = z0 * K + W - tw.side_front(f, x, W)               # along the blade
            e = H - 1 - y                                         # up from the edge
            tongue = 1 if math.sin(a * 0.8) + 0.5 * math.sin(a * 1.9 + 1) > 0.75 else 0      # the temper line, licking up here and there
            if e < 1:
                return GD_STEEL_LL if int(a) % 7 else GD_PINK
            if e < 2 + tongue and H > 3:
                return GD_PINK if (int(a) // 3) % 3 == 0 else GD_STEEL_L
            if y == 0:
                return GD_CRI_D
            m = math.sin(a * 0.42 + math.sin(y * 0.9 + a * 0.22) * 2.0)        # smoke-like veins along it
            return GD_CRI_L if m > 0.985 else GD_CRI if m > 0.86 else GD_CRI_D if m > 0.6 else (GD_BLK_L if m < -0.93 else GD_BLK)
        if f == 'bottom':
            return GD_STEEL_LL
        return GD_CRI_D if f == 'top' else GD_BLK
    return p


def gd_steel(seed, dark=False):
    """Hammered steel, lit along its top, dark in its seams."""
    def p(f, x, y, W, H):
        if f == 'bottom':
            return GD_STEEL_D
        if f == 'top':
            return GD_STEEL if dark else GD_STEEL_L
        t = noise(x, y, seed)
        if y == 0 and not dark:
            return GD_STEEL_LL if t > 0.4 else GD_STEEL_L
        if t < (0.45 if dark else 0.2):
            return GD_STEEL_D
        return GD_STEEL_L if t > 0.85 else GD_STEEL
    return p


def gd_wrap(f, x, y, W, H):
    """The staff's cloth, gold-brown: bands wound slantwise along the shaft, each edge a dark line."""
    if f in ('front', 'back'):
        return WRAP_D
    a, c = (tw.side_front(f, x, W), y) if f in ('left', 'right') else (y, x)
    k = int(a + c * (1 if f in ('left', 'top') else -1)) % 7
    if k == 0:
        return WRAP_DD
    if k == 1:
        return hexc(0xB98243)
    return hexc(0x9A6430) if noise(int(a) // 2, c, 4) > 0.3 else hexc(0x74461F)


def guandao_parts():
    """The guandao in the right fist (origin at the fist, the blade forward (-z), its edge down (+y)), half again as long as he is
    tall, measured off the Lord's sprite (_ref/jiaqiu/wiki_lord_idle.jpg): a steel spear point on a dark collar at the butt; the
    shaft wound in the staff's gold-brown cloth; a segmented steel collar; a silver dragon's head, horns swept back, biting the
    blade; then the blade itself, long and black, marbled crimson, silver along the edge, a hook and a bite out of its spine,
    curving up to a long point."""
    P = tw.parts(128)
    st, sd = gd_steel(3), gd_steel(7, True)
    tooth = solid(GD_STEEL_LL)
    P.add('guandao', 'right_arm', (-1, 9.6, 0), [((-0.55, -0.55, -11.0), (1.1, 1.1, 24.0), gd_wrap)], rot=(0.35, 0, 0))
    # the butt: a dark collar, two rings, the spear point narrowing in three steps
    P.add('gd_butt', 'guandao', (0, 0, 12.8), [((-0.75, -0.75, 0), (1.5, 1.5, 0.6), sd), ((-0.6, -0.6, 0.6), (1.2, 1.2, 0.8), st),
                                              ((-0.85, -0.85, 1.4), (1.7, 1.7, 0.7), sd), ((-0.75, -0.75, 2.1), (1.5, 1.5, 0.8), st),
                                              ((-0.55, -0.55, 2.9), (1.1, 1.1, 1.2), st), ((-0.4, -0.4, 4.1), (0.8, 0.8, 1.1), solid(GD_STEEL_L, GD_STEEL)),
                                              ((-0.25, -0.25, 5.2), (0.5, 0.5, 1.2), solid(GD_STEEL_LL, GD_STEEL_L))])
    # the segmented collar: rings stepping up in girth toward the head
    P.add('gd_collar', 'guandao', (0, 0, -10.8), [((-0.8, -0.8, -0.9), (1.6, 1.6, 0.9), sd), ((-0.65, -0.65, -1.5), (1.3, 1.3, 0.6), sd),
                                                 ((-0.95, -0.95, -2.3), (1.9, 1.9, 0.8), st), ((-0.75, -0.75, -2.8), (1.5, 1.5, 0.5), sd),
                                                 ((-1.05, -1.1, -3.6), (2.1, 2.2, 0.8), st)])
    # the dragon's head: skull and brow, the snout along the spine, the lower jaw under the edge, teeth between them
    eye = lambda f, x, y, W, H: RED_L if f in ('left', 'right') else GD_STEEL_D
    P.add('gd_head', 'gd_collar', (0, 0, -3.4), [((-1.15, -1.5, -2.6), (2.3, 2.9, 2.6), st), ((-1.3, -1.8, -2.4), (2.6, 0.7, 1.5), sd),
                                                ((-1.22, -1.0, -2.1), (2.44, 0.5, 0.6), eye)])
    P.add('gd_snout', 'gd_head', (0, -1.3, -2.4), [((-0.95, -0.35, -2.8), (1.9, 1.3, 2.8), st), ((-0.7, -0.75, -3.0), (1.4, 0.7, 1.0), st),
                                                  ((-0.98, 0.95, -2.6), (0.5, 0.7, 0.5), tooth), ((0.48, 0.95, -2.6), (0.5, 0.7, 0.5), tooth),
                                                  ((-0.98, 0.95, -1.4), (0.5, 0.6, 0.5), tooth), ((0.48, 0.95, -1.4), (0.5, 0.6, 0.5), tooth)],
          rot=(-0.16, 0, 0))
    P.add('gd_jaw', 'gd_head', (0, 1.2, -2.0), [((-0.85, -0.3, -2.6), (1.7, 0.9, 2.6), sd), ((-0.88, -0.85, -2.4), (0.5, 0.6, 0.5), tooth),
                                               ((0.38, -0.85, -2.4), (0.5, 0.6, 0.5), tooth)], rot=(0.3, 0, 0))
    for side, sx in (('r', -1), ('l', 1)):                    # the horns: back and up, curling at the tip; a cheek spine under each
        P.add(f'gd_horn_{side}', 'gd_head', (sx * 0.8, -1.6, -1.2), [((-0.35, -0.35, 0), (0.7, 0.7, 2.6), st)], rot=(0.4, sx * 0.2, 0))
        P.add(f'gd_horn_{side}2', f'gd_horn_{side}', (0, 0, 2.4), [((-0.25, -0.25, 0), (0.5, 0.5, 2.0), solid(GD_STEEL_L, GD_STEEL))], rot=(0.28, 0, 0))
        P.add(f'gd_cheek_{side}', 'gd_head', (sx * 1.0, 0.9, -0.9), [((-0.25, -0.3, 0), (0.5, 0.6, 2.0), sd)], rot=(-0.5, sx * 0.3, 0))
    # the blade: pieces hinged along the cutting edge, so the edge runs on unbroken as it curves up
    segs = [('gd_blade1', 3.6, 3.1, 0.02), ('gd_blade2', 3.0, 3.8, -0.06), ('gd_blade3', 2.4, 2.7, -0.10), ('gd_blade4', 2.6, 3.3, -0.13),
            ('gd_blade5', 2.4, 2.5, -0.15), ('gd_blade6', 2.2, 1.6, -0.16), ('gd_tip', 1.9, 0.8, -0.14)]
    par, piv, z = 'gd_head', (0, 1.75, -2.2), 0.0
    for i, (n, L, Wd, r) in enumerate(segs):
        th = (0.62, 0.56)[i % 2]
        P.add(n, par, piv, [((-th / 2, -Wd, -L - 0.12), (th, Wd, L + 0.24), gd_blade_paint(z))], rot=(r, 0, 0))
        par, piv, z = n, (0, 0, -L), z + L
    P.add('gd_hook', 'gd_blade2', (0, -3.3, -1.0), [((-0.25, -0.6, -2.6), (0.5, 1.1, 2.6), gd_blade_paint(4.5))], rot=(-0.2, 0, 0))     # the hook before the bite
    P.add('gd_spur', 'gd_blade4', (0, -2.8, -1.4), [((-0.25, -0.5, 0), (0.5, 1.2, 2.0), gd_blade_paint(9.0))], rot=(0.35, 0, 0))      # the spur after it
    P.add('gd_fuller', 'gd_blade1', (0, -1.7, -0.2), [((-0.4, -0.35, -5.2), (0.8, 0.5, 5.2), solid(GD_CRI, GD_CRI_D))])
    return P.s, P.parts


# ===================================================================================================== items
class Icon(gm.Icon):
    pass


def item_staff():
    """The Tiangang staff, corner to corner, off the same table as the model (STAFF_SHEETS): clubbed at both ends, the talisman
    sheets in leaning pairs with an orange line down each edge, brown cloth between, the torn tail at the foot."""
    ic = Icon()
    r2 = math.sqrt(2)

    def local(xx, yy, zc, tilt):
        z = ((xx + 0.5) + (31.5 - yy)) / r2 - 22.6 - zc              # along the staff (a pixel is a unit), across it
        c = ((xx + 0.5) - (31.5 - yy)) / r2
        t = math.radians(22.5) * tilt
        return z * math.cos(t) + c * math.sin(t), c * math.cos(t) - z * math.sin(t)

    def bar(zc, l, w, tilt, col):
        for yy in range(32):
            for xx in range(32):
                a, c = local(xx, yy, zc, tilt)
                if abs(a) <= l / 2 and abs(c) <= w / 2:
                    ic.put(xx, yy, col(a, c, xx, yy))

    def cloth(a, c, xx, yy):
        return (ST_BR_D, ST_BR, ST_BR_L, ST_BR)[(xx * 2 + yy + 40) % 4]

    bar(-1, 42, 2.0, 0, cloth)
    for z, l, w in STAFF_CORES:
        bar(z + l / 2, l, w + 0.6, 0, cloth)
    for z, l, w, tilt, _ in STAFF_LUMPS:
        bar(z, l + 0.4, w + 1.0, tilt, cloth)
    for n, (z, l, w, tilt, _) in enumerate(STAFF_SHEETS):
        bar(z, l + 0.5, w + 1.3, tilt, lambda a, c, xx, yy: ST_RIM if abs(a) > l / 2 - 0.35 else (
            ST_GOLD if (xx * 3 + yy * 2 + n) % 7 == 0 else (ST_RED_D if (xx + yy * 3 + n) % 5 == 0 else ST_RED)))
    for xx, yy, col in ((4, 30, ST_BR), (5, 30, ST_BR_L), (6, 30, ST_BR_D), (5, 31, ST_BR), (6, 29, ST_BR)):
        ic.put(xx, yy, col)
    ic.outline((28, 10, 6))
    return ic.save('tiangang_staff')


def item_bolus():
    """The Jin Gang Bolus: a gold-leafed pill on the open half of a black lacquer case lined in red."""
    ic = Icon()
    for y in range(18, 29):
        for x in range(4, 28):
            if abs(x - 16) / 12 + abs(y - 23.5) / 5.5 <= 1.05:
                edge = abs(x - 16) / 12 + abs(y - 23.5) / 5.5 > 0.8
                ic.put(x, y, BLK_L if edge and y < 23 else (BLK if edge else (RED if (x + y) % 5 else RED_L)))
    for y in range(8, 24):
        for x in range(9, 24):
            d = math.hypot(x - 16, (y - 15.5) * 1.05)
            if d <= 7.2:
                lit = (x - 16) * -0.6 + (y - 15.5) * -0.8
                c = GOLD_LL if lit > 4.5 else (GOLD_L if lit > 1.5 else (GOLD if lit > -2.5 else GOLD_D))
                if noise(x, y, 4) > 0.9:
                    c = GOLD_LL
                if abs(d - 4.2) < 0.5 and (x + y) % 3 == 0:
                    c = GOLD_D                                    # the stamped ring of 金剛
                ic.put(x, y, c)
    ic.outline((24, 12, 8))
    return ic.save('jin_gang_bolus')


def item_case():
    """The Jin Gang Case, after: the same black lacquer half-case, its red lining pressed into an empty round hollow where the pill sat,
    the lid stood up behind it."""
    ic = Icon()
    for y in range(6, 19):                                         # the lid, stood up open behind
        for x in range(6, 26):
            if abs(x - 16) / 10 + abs(y - 12.5) / 6.5 <= 1.0:
                edge = abs(x - 16) / 10 + abs(y - 12.5) / 6.5 > 0.8
                ic.put(x, y, BLK_L if edge else (BLK if (x + y) % 6 else BLK_L))
    for x in range(10, 23):
        if (x * 3) % 5 < 3:
            ic.put(x, 12, GOLD_D)                                 # the gilt band across the lid
    for y in range(18, 29):
        for x in range(4, 28):
            if abs(x - 16) / 12 + abs(y - 23.5) / 5.5 <= 1.05:
                edge = abs(x - 16) / 12 + abs(y - 23.5) / 5.5 > 0.8
                ic.put(x, y, BLK_L if edge and y < 23 else (BLK if edge else (RED if (x + y) % 5 else RED_L)))
    for y in range(20, 27):                                        # the hollow, empty
        for x in range(11, 22):
            d = math.hypot(x - 16, (y - 23.2) * 1.6)
            if d <= 4.6:
                ic.put(x, y, BLK if d > 3.6 and y < 23 else (RED_D if y < 23.5 else RED))
    ic.outline((24, 12, 8))
    return ic.save('jin_gang_case')


def staff_3d():
    """His staff to hold: the same parts as his (add_staff), laid along z, the grip at the model's centre."""
    import gen_ring_items as gri
    P = tw.parts(96)
    add_staff(P, parent='body', hand=(0, 0, 0), rest=0.0)
    hand = lambda rot, tr, sc: {'rotation': rot, 'translation': tr, 'scale': [sc] * 3}
    return gri.bake_block('tiangang_staff_3d', P, folder='item', yshift=8.0, display={
        # third person as he holds it (the sprite): in line with the body, about 31 degrees off level, the foot down on the ground
        # ahead, the head sticking out up behind (client/pinky/StaffHold's arm leans 9 forward, hence 50); first person: up from
        # the hand, leaning forward and in
        'thirdperson_righthand': hand([50, 0, 0], [0, -2, 1], 1.0), 'thirdperson_lefthand': hand([50, 0, 0], [0, -2, 1], 1.0),
        'firstperson_righthand': hand([-110, -20, 0], [1, 2, 0], 0.55), 'firstperson_lefthand': hand([-110, 20, 0], [-1, 2, 0], 0.55),
        'ground': hand([0, 0, 0], [0, 2, 0], 0.4), 'fixed': hand([0, 0, 0], [0, 0, 0], 0.4), 'gui': hand([30, 45, 0], [0, 0, 0], 0.4)},
        turn_children=True)


def item_orders():
    """Mao Orders: a folded note of coarse paper, tied with a yellow cloth strip, sealed in red wax stamped with a hare."""
    ic = Icon()
    PAP, PAP_D, PAP_L, INK = hexc(0xC8B48C), hexc(0x8C7652), hexc(0xE6D6B0), hexc(0x3A2E26)
    WAX, WAX_D, WAX_L = hexc(0xA4161A), hexc(0x5E080C), hexc(0xD8443A)
    for y in range(5, 28):
        for x in range(4, 29):
            # a slight skew: the note lies a little crooked
            if not (4 + (y - 5) * 0.12 <= x <= 27 + (y - 5) * 0.12):
                continue
            fold = abs(x - 16 - (y - 5) * 0.12) < 0.7
            edge = y in (5, 27) or x < 5 + (y - 5) * 0.12 or x > 26 + (y - 5) * 0.12
            c = PAP_D if edge or fold else (PAP_L if (x * 3 + y * 5) % 11 == 0 else PAP)
            # brush lines of the orders, either side of the fold
            if not edge and not fold and y % 3 == 0 and 7 < y < 25 and (x * 7 + y) % 5 != 0 and abs(x - 16) > 2:
                c = INK
            ic.put(x, y, c)
    for y in range(13, 19):                                   # the yellow cloth tie across it
        for x in range(3, 30):
            if 4 + (y - 5) * 0.12 - 1 <= x <= 27 + (y - 5) * 0.12 + 1:
                ic.put(x, y, YEL_L if y == 13 else (YEL_D if y == 18 else YEL))
    for y in range(9, 24):                                    # the wax seal
        for x in range(9, 24):
            d = math.hypot(x - 16, y - 16)
            if d <= 6.3 + 0.6 * math.sin(math.atan2(y - 16, x - 16) * 5):
                lit = (x - 16) * -0.5 + (y - 16) * -0.7
                ic.put(x, y, WAX_L if lit > 2.5 else (WAX if lit > -2.5 else WAX_D))
    for (x, y) in ((14, 12), (14, 13), (15, 13), (17, 12), (17, 13), (16, 13), (15, 14), (16, 14), (15, 15), (16, 15), (17, 15),
                   (14, 16), (15, 16), (16, 16), (17, 16), (18, 16), (14, 17), (15, 17), (16, 17), (17, 17), (18, 17), (15, 18), (17, 18)):
        ic.put(x, y, YEL_D)                                   # a hare stamped in it, ears up
    ic.outline((22, 14, 10))
    return ic.save('mao_orders')


def rupture_icon():
    """Rupture's effect icon (18 x 18): a pink-red tear, splintering outward."""
    px = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    P, P_D, P_L = (216, 64, 106, 255), (120, 20, 48, 255), (255, 170, 190, 255)
    for y in range(18):
        for x in range(18):
            a = math.atan2(y - 8.5, x - 8.5)
            d = math.hypot(x - 8.5, y - 8.5)
            spike = 3.0 + 4.6 * max(0.0, math.cos(a * 4 + 0.4)) ** 3
            if d <= spike:
                px.putpixel((x, y), P_L if d < 1.6 else (P if d < spike - 1.1 else P_D))
    path = os.path.join(A, 'textures', 'mob_effect', 'rupture.png')
    px.save(path)
    return path


def item_question():
    """The Unanswered Question: a narrow talisman slip of pale paper, torn at the foot, one brushed red question on it and his
    yellow-ochre seal under it. Break it open and he comes to hear your answer again."""
    ic = Icon()
    PAP, PAP_D, PAP_L = hexc(0xE2D6B6), hexc(0x9A8A66), hexc(0xF4ECD4)
    RED, RED_D = hexc(0xB01A1E), hexc(0x6A0A0E)
    OCH, OCH_D = hexc(0xC89A2A), hexc(0x7A5810)
    for y in range(3, 30):
        for x in range(10, 23):
            # the slip leans a little; its foot is torn ragged
            lx = 10 + (y - 3) * 0.08
            if not (lx <= x <= lx + 11.5):
                continue
            if y > 26 and ((x * 5 + y * 3) % 4 == 0 or y == 29 and x % 2):
                continue
            edge = y == 3 or x < lx + 1 or x > lx + 10.5
            ic.put(x, y, PAP_D if edge else (PAP_L if (x * 7 + y * 3) % 13 == 0 else PAP))
    # the question, brushed: a hook, its tail and the dot
    hook = [(14, 7), (15, 6), (16, 6), (17, 6), (18, 7), (19, 8), (19, 9), (18, 10), (17, 11), (16, 12), (16, 13), (16, 14),
            (17, 7), (18, 8), (17, 12), (15, 7)]
    for (x, y) in hook:
        ic.put(x, y, RED)
    for (x, y) in ((15, 8), (16, 15), (17, 15)):
        ic.put(x, y, RED_D)
    for (x, y) in ((16, 17), (17, 17), (16, 18), (17, 18)):
        ic.put(x, y, RED)
    # his seal under it
    for y in range(21, 26):
        for x in range(14, 20):
            ic.put(x, y, OCH_D if x in (14, 19) or y in (21, 25) else (OCH if (x + y) % 3 else OCH_D))
    ic.outline((30, 22, 14))
    return ic.save('unanswered_question')


def item_thread():
    """A Pinky Thread: a hank of black silk with a crimson strand through it, tied across the waist in the staff's brown cloth, a loose
    red end trailing."""
    ic = Icon()
    for y in range(32):
        for x in range(32):
            d = math.hypot((x - 15) * 1.0, (y - 14.5) * 1.12)
            if d < 9:
                band = math.sin((x * 0.75 - y * 0.55) * 1.35)
                c = BLK_L if band > 0.5 else (hexc(0x0C0A10) if band < -0.55 else BLK)
                if abs(math.sin((x * 0.45 + y * 0.8) * 0.85)) < 0.24:
                    c = RED_L if band > 0 else RED
                if d > 8.1:
                    c = hexc(0x0C0A10)
                ic.put(x, y, c)
    for y in range(4, 26):                                         # the tie
        for x in range(13, 18):
            if math.hypot(x - 15, (y - 14.5) * 1.12) < 9.6:
                ic.put(x, y, (ST_BR_D, ST_BR, ST_BR_L, ST_BR)[(x + y * 2) % 4])
    for t in range(9):                                             # the loose end
        ic.put(20 + t // 2, 22 + t, RED_L if t % 2 else RED)
        ic.put(21 + t // 2, 22 + t, RED)
    ic.outline((60, 20, 24))
    return ic.save('pinky_thread')


def item_card():
    """The Lord of Hongyuan's Identity card: a black lacquered card edged in red and gold, the guandao stood up its middle, a red
    crescent behind it."""
    ic = Icon()
    for y in range(2, 30):
        for x in range(7, 25):
            if x in (7, 24) and y in (2, 29):
                continue
            edge, inner = x in (7, 24) or y in (2, 29), x in (8, 23) or y in (3, 28)
            ic.put(x, y, RED if edge else (GOLD_D if inner else (BLK_L if (x * 7 + y * 13) % 11 == 0 else BLK)))
    for y in range(5, 27):                                         # the crescent
        for x in range(9, 23):
            if 6.2 < math.hypot(x - 14, y - 15) < 8.6 and not math.hypot(x - 12.4, y - 15) < 7.6:
                ic.put(x, y, RED_L if (x + y) % 3 else RED)
    for y in range(14, 27):                                        # the wrapped shaft
        ic.put(15, y, (ST_BR_L, ST_BR, ST_BR_D)[y % 3])
        ic.put(16, y, (ST_BR, ST_BR_D, ST_BR)[y % 3])
    for x, y in ((14, 13), (15, 13), (16, 13), (17, 13), (15, 12), (16, 12), (13, 12), (18, 14)):
        ic.put(x, y, GD_STEEL_L if y == 13 else GD_STEEL)
    for i, (a, b) in enumerate(((14, 17), (14, 17), (14, 17), (15, 18), (15, 18), (16, 18), (17, 18))):      # the blade
        for x in range(a, b + 1):
            ic.put(x, 11 - i, GD_STEEL_LL if x == a else (GD_CRI if (x + i) % 2 else GD_CRI_D))
    ic.outline((20, 6, 8))
    return ic.save('pinky_card')


def item_guandao():
    """The Lord's guandao, corner to corner: the steel spear butt, the wrapped shaft, the dragon's head and the long black blade
    marbled crimson, its silver edge to the lower right."""
    ic = Icon()
    r2 = math.sqrt(2)
    for yy in range(32):
        for xx in range(32):
            z = ((xx + 0.5) + (31.5 - yy)) / r2                    # up the weapon (0..45), and across it (+ toward the edge)
            c = ((xx + 0.5) - (31.5 - yy)) / r2
            if 3 <= z < 6:
                if abs(c) <= (z - 2.4) * 0.35:
                    ic.put(xx, yy, GD_STEEL_L)
            elif 6 <= z < 8:
                if abs(c) <= 1.5:
                    ic.put(xx, yy, GD_STEEL_D if z < 7 else GD_STEEL)
            elif 8 <= z < 23:
                if abs(c) <= 1.05:
                    ic.put(xx, yy, (ST_BR_D, ST_BR, ST_BR_L, ST_BR)[(xx * 2 + yy + 40) % 4])
            elif 23 <= z < 28:                                     # the head, its horns swept back off the spine
                if abs(c) <= 2.4:
                    ic.put(xx, yy, RED_L if 25 < z < 26.4 and abs(c) < 0.8 else (GD_STEEL_L if c > 0.6 else GD_STEEL if c > -1.2 else GD_STEEL_D))
            elif 28 <= z < 43.5:
                u = (z - 28) / 15.5
                mid = -2.6 * u * u                                 # curving up off the shaft's line
                lo, hi = mid - 3.0 * (1 - u) ** 0.8, mid + 3.0 * (1 - u) ** 0.6
                if 0.3 < u < 0.42:
                    lo += 1.4                                      # the bite out of the spine
                if lo <= c <= hi:
                    ic.put(xx, yy, GD_STEEL_LL if c > hi - 1.0 else (GD_CRI_L if (xx * 5 + yy * 3) % 7 == 0 else GD_CRI if (xx + yy * 2) % 3 else GD_BLK))
    for x, y in ((15, 12), (14, 11), (13, 11), (12, 12)):          # a horn
        ic.put(x, y, GD_STEEL_L)
    ic.outline((22, 8, 12))
    return ic.save('lord_guandao')


def poise_icon():
    """Poise: a still blade upright in a pale blue ring."""
    T, T_L, T_D = (111, 199, 216, 255), (226, 250, 255, 255), (44, 104, 124, 255)

    def paint(x, y):
        d = math.hypot(x - 8.5, y - 8.5)
        if x in (8, 9) and 1 <= y <= 13:
            return T_L if x == 8 else T
        if y == 14 and 6 <= x <= 11 or y in (15, 16) and x in (8, 9):
            return T_D
        return T if 5.4 <= d <= 6.6 else None
    return effect_icon('poise', paint)


def effect_icon(name, paint):
    """An 18 x 18 effect icon painted by {@code paint(x, y)} (None: clear), with a dark rim round what's painted."""
    px = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    for y in range(18):
        for x in range(18):
            c = paint(x, y)
            if c:
                px.putpixel((x, y), c)
    rim = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    for y in range(18):
        for x in range(18):
            if px.getpixel((x, y))[3] == 0 and any(0 <= x + dx < 18 and 0 <= y + dy < 18 and px.getpixel((x + dx, y + dy))[3]
                                                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                rim.putpixel((x, y), (24, 10, 12, 255))
    px.alpha_composite(rim)
    path = os.path.join(A, 'textures', 'mob_effect', name + '.png')
    px.save(path)
    return path


def deathrite_icons():
    """Bind (red cords crossed and knotted), and the Deathrites as talisman slips: Halt (an open hand, stopped), Impede (a
    bar across the slip), Wane (a waning moon)."""
    R, R_D, R_L = (196, 34, 40, 255), (110, 14, 20, 255), (240, 120, 110, 255)
    P, P_D = (226, 212, 180, 255), (150, 134, 100, 255)
    G, G_D = (210, 160, 50, 255), (130, 92, 20, 255)

    def bind(x, y):
        a, b = abs((x - 8.5) - (y - 8.5)), abs((x - 8.5) + (y - 8.5))
        if a < 1.3 or b < 1.3:
            return R_L if min(a, b) < 0.5 else R
        if math.hypot(x - 8.5, y - 8.5) < 2.4:
            return R_D
        return None

    def slip(mark):
        def f(x, y):
            if not (4 <= x <= 13 and 1 <= y <= 16):
                return None
            m = mark(x, y)
            if m:
                return m
            return P_D if x in (4, 13) or y in (1, 16) else P
        return f

    def halt(x, y):          # an open palm raised, stopped
        if 6 <= x <= 11 and 8 <= y <= 12:
            return R
        if y >= 4 and y < 8 and x in (6, 8, 10, 11) and not (x == 11 and y < 6):
            return R
        if x == 5 and 9 <= y <= 11:
            return R
        if 7 <= x <= 10 and y == 14:
            return R_D
        return None

    def impede(x, y):        # a bar locked across the slip, pegs at its ends
        if 6 <= y <= 7:
            return G if 3 <= x <= 14 else None
        if 10 <= y <= 11:
            return G_D if 3 <= x <= 14 else None
        if x in (3, 14) and 5 <= y <= 12:
            return R
        return None

    def wane(x, y):          # a waning moon
        d1, d2 = math.hypot(x - 8.5, y - 8.5), math.hypot(x - 10.8, y - 7.6)
        if d1 <= 4.6 and d2 > 3.9:
            return R if d1 < 3.8 else R_D
        return None

    return [effect_icon('bind', bind), effect_icon('halt', slip(halt)), effect_icon('impede', slip(impede)),
            effect_icon('wane', slip(wane))]


ITEMS = ('tiangang_staff', 'jin_gang_bolus', 'jin_gang_case', 'mao_orders', 'unanswered_question', 'pinky_thread', 'pinky_card', 'lord_guandao')
EGGS = ('mao_hare_spawn_egg', 'jia_qiu_scholar_spawn_egg')


def item_models():
    for name in ITEMS:
        path = os.path.join(A, 'models', 'item', name + '.json')
        icon = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{name}'}}
        if name == 'lord_guandao':
            # its own 3D renderer in hand (PinkyKitClient.GuandaoItem), the icon elsewhere
            icon = {'loader': 'neoforge:separate_transforms', 'base': {'parent': 'projectminecraft:item/tiantui_blade_3d'},
                    'perspectives': {'gui': icon, 'ground': icon, 'fixed': icon}}
        if name == 'tiangang_staff':
            # 3D in hand (staff_3d), the icon in the GUI, on the ground and in frames
            icon = {'loader': 'neoforge:separate_transforms', 'base': {'parent': 'projectminecraft:item/tiangang_staff_3d'},
                    'perspectives': {'gui': icon, 'ground': icon, 'fixed': icon}}
        json.dump(icon, open(path, 'w'), indent=1)
    for name in EGGS:
        json.dump({'parent': 'minecraft:item/template_spawn_egg'}, open(os.path.join(A, 'models', 'item', name + '.json'), 'w'), indent=1)


# ===================================================================================================== writing and previews
def quads_of(skin_path, parts_path, spec_path, hide=(), pose=None):
    """The posed figure as texel quads (the same build as gen_ring_models.preview)."""
    import numpy as np
    import preview_humanoid as ph
    pose = pose or {}
    skin = np.asarray(Image.open(skin_path).convert('RGBA'))
    ptex = np.asarray(Image.open(parts_path).convert('RGBA'))
    spec = json.load(open(spec_path))
    mats, quads = {}, []
    for pn, (piv, boxes) in ph.PLAYER.items():
        m = ph.M(np.array(piv, float), pose.get(pn, (0, 0, 0)))
        mats[pn] = m
        for uv, frm, size, inf in boxes:
            for cs, c in ph.box_texels(uv, frm, size, inf, skin):
                quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
    hidden = set()
    for p in spec['parts']:
        m = mats[p['parent']] @ ph.M(np.array(p['pivot'], float), p['rot'])
        mats[p['name']] = m
        if any(p['name'].startswith(h) for h in hide) or p['parent'] in hidden:
            hidden.add(p['name'])
            continue
        for b in p['boxes']:
            for cs, c in ph.box_texels(b['uv'], b['from'], b['size'], b.get('inflate', 0.0), ptex):
                quads.append(([(m @ np.array([*q, 1]))[:3] for q in cs], c))
    return quads


def turntable(quads, out, frames=24, size=360, scale=9.0):
    import preview_humanoid as ph
    ims = [ph.render(quads, i * 360 / frames, 8, size=size, scale=scale, center=(0, 10, 0)).convert('P', palette=Image.ADAPTIVE)
           for i in range(frames)]
    ims[0].save(out, save_all=True, append_images=ims[1:], duration=110, loop=0)
    return out


def write_spec(name, ps, parts):
    os.makedirs(TEX, exist_ok=True)
    ppath = ps.save(os.path.join(TEX, name + '_parts.png'))
    spec = {'texture': f'projectminecraft:textures/entity/pinky/{name}_parts.png', 'parts': parts}
    if ps.n != 64 * K:
        spec['sheet'] = ps.n // K
    json.dump(spec, open(os.path.join(A, 'models', 'entity', name + '_parts.json'), 'w'), indent=1)
    return ppath


FIGURES = {
    'jia_qiu': (lambda: jiaqiu_skin(), jiaqiu_parts),
    'jia_qiu_scholar': (lambda: jiaqiu_skin(loose=True), scholar_parts),
    'mao_hare_a': (lambda: mao_skin(4), lambda: mao_parts('a')),
    'mao_hare_b': (lambda: mao_skin(9), lambda: mao_parts('b')),
    'zilu': (zilu_skin, zilu_parts),
}


def main(preview_on=False, only=None):
    os.makedirs(TEX, exist_ok=True)
    dst = os.path.join(ROOT, 'run-tour', 'gifs')
    os.makedirs(dst, exist_ok=True)
    for name, (skin_fn, parts_fn) in FIGURES.items():
        if only and only != name:
            continue
        skin = skin_fn().save(os.path.join(TEX, name + '.png'))
        ps, parts = parts_fn()
        ppath = write_spec(name, ps, parts)
        print('wrote', name, len(parts), 'parts')
        if preview_on:
            spec = os.path.join(A, 'models', 'entity', name + '_parts.json')
            print(gr.preview(skin, ppath, spec, os.path.join(dst, 'pinky_' + name + '.png')))
            turntable(quads_of(skin, ppath, spec), os.path.join(dst, 'pinky_' + name + '.gif'))
    if only in (None, 'suit'):
        wide = pinky_id_suit(False).save(os.path.join(TEX, 'pinky_id_suit.png'))
        pinky_id_suit(True).save(os.path.join(TEX, 'pinky_id_suit_slim.png'))
        ps, parts = pinky_suit_parts()
        ppath = write_spec('pinky_suit', ps, parts)
        gs, gparts = guandao_parts()
        gpath = write_spec('pinky_guandao', gs, gparts)
        print('wrote pinky suit', len(parts), 'parts, guandao', len(gparts))
        if preview_on:
            # the suit over a plain Steve-ish base: preview needs one skin, so lay the suit skin over a flat base
            base = Image.new('RGBA', (128, 128), (0, 0, 0, 0))
            st = Sheet()
            st.box(0, 0, 8, 8, 8, lambda f, x, y, W, H: SKIN if f == 'front' and 6 <= y else hair_px(x, y, 200))
            st.box(16, 16, 8, 12, 4, solid(BLK))
            st.box(40, 16, 4, 12, 4, solid(SKIN))
            st.box(32, 48, 4, 12, 4, solid(SKIN))
            st.box(0, 16, 4, 12, 4, solid(BLK))
            st.box(16, 48, 4, 12, 4, solid(BLK))
            base = Image.fromarray(st.px, 'RGBA')
            base.alpha_composite(Image.open(wide).convert('RGBA'))
            bpath = os.path.join(dst, '_pinky_suit_base.png')
            base.save(bpath)
            # merge the guandao into the suit's spec for the look (parts on separate sheets: preview one at a time)
            print(gr.preview(bpath, ppath, os.path.join(A, 'models', 'entity', 'pinky_suit_parts.json'), os.path.join(dst, 'pinky_suit.png')))
            print(gr.preview(bpath, gpath, os.path.join(A, 'models', 'entity', 'pinky_guandao_parts.json'), os.path.join(dst, 'pinky_guandao.png')))
            turntable(quads_of(bpath, ppath, os.path.join(A, 'models', 'entity', 'pinky_suit_parts.json')) +
                      quads_of(bpath, gpath, os.path.join(A, 'models', 'entity', 'pinky_guandao_parts.json'))[0:0] , os.path.join(dst, 'pinky_suit.gif'))
    if only in (None, 'items'):
        print(item_staff(), item_bolus(), item_case(), staff_3d(), item_orders(), item_question(), rupture_icon(), deathrite_icons(), item_thread(), item_card(),
              item_guandao(), poise_icon())
        item_models()


if __name__ == '__main__':
    main('--preview' in sys.argv, next((a[7:] for a in sys.argv if a.startswith('--only=')), None))
