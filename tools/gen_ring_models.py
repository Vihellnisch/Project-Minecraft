"""The Ring's figures (Ring update), painted here after _ref/rufo (game sprites and standing art: reference only, all painted here):

  rufo        the Fauvist Docent: tall, dark skin, long straight dark-blue hair with long sidelocks and three white feathers on her
              left, white paint under the eyes; the Ring's white suit (jacket, shirt, an ankle-long skirt slit on her right);
              her LEFT arm a huge bear arm (blue fur, two pale horns out of the shoulder, black bands brushed with gold, a brown
              forearm, five gold claws, hanging to her knees); her RIGHT leg a bird's (green-grey feathers at the hip, a scaled
              brown foot, gold talons); a white shoe on the left; a black-and-white feather tail; a tooth chain at her left hip.
              mask_* parts: the stitched white wolf mask of her second phase (two pairs of horns, the muzzle strapped shut in
              gold, a fur ruff), hidden until she puts it on.
  fauvist_*   the Fauvist Students (bear a/b, bird a/b): see their section.

Skins are PlayerModel (wide arms) skins declared 64x64 and painted at 128; parts on their own sheet as JSON
(models/entity/<name>_parts.json), as gen_thumb_models.py does. Run: python tools/gen_ring_models.py [--preview]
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

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..')
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projectminecraft')
TEX = os.path.join(A, 'textures', 'entity', 'ring')
K = gh.K
Sheet, hexc, mix, noise = gh.Sheet, gh.hexc, gh.mix, gh.noise
vnoise = tw.vnoise

# ------------------------------------------------------------------------------------------------- palettes
SKIN, SKIN_D, SKIN_DD, SKIN_L = hexc(0x6A4434), hexc(0x52321F), hexc(0x3A2216), hexc(0x845A46)
HAIR, HAIR_D, HAIR_L, HAIR_LL = hexc(0x1F2F5E), hexc(0x121B3C), hexc(0x30487E), hexc(0x4A68A6)
EYE, EYE_D, PAINT = hexc(0x86D0EE), hexc(0x14203A), hexc(0xF2F2EE)
WH, WH_L, WH_D, WH_DD = hexc(0xE6E4E0), hexc(0xF7F6F3), hexc(0xC6C4C2), hexc(0x9C9A9C)
SHIRT, SHIRT_D = hexc(0xF2F0EC), hexc(0xD4D2CE)
FUR, FUR_D, FUR_DD, FUR_L = hexc(0x26365E), hexc(0x182444), hexc(0x0E1428), hexc(0x3E5688)
BRN, BRN_D, BRN_DD, BRN_L, BRN_T = hexc(0x5C3A1E), hexc(0x3C2410), hexc(0x24140A), hexc(0x7C5430), hexc(0xC89A4C)
BAND, BAND_L = hexc(0x15151A), hexc(0x26262E)
GOLD, GOLD_L, GOLD_LL, GOLD_D, GOLD_DD = gm.GOLD, gm.GOLD_L, gm.GOLD_LL, gm.GOLD_D, gm.GOLD_DD
HORN, HORN_D, HORN_L = hexc(0xD8DCE2), hexc(0xA4ACB8), hexc(0xF2F4F6)
SCALE, SCALE_D, SCALE_L = hexc(0x5E4228), hexc(0x3A2816), hexc(0x7E5A38)
FEA, FEA_D, FEA_L = hexc(0x4C6C64), hexc(0x2E4440), hexc(0xA4BAB2)
TAIL_B, TAIL_BL, TAIL_W, TAIL_WD, TAIL_E = hexc(0x16161C), hexc(0x2C2C36), hexc(0xF0F0F2), hexc(0xC8CCD4), hexc(0xA8C4E2)
MASK, MASK_D, MASK_DD, MASK_L = hexc(0xE8ECF0), hexc(0xC2CAD6), hexc(0x8A96A8), hexc(0xFAFBFC)
BLKH, SILVER, SILVER_D = hexc(0x1A1A1E), hexc(0xC8CCD4), hexc(0x8C909A)


def fur_px(x, y, seed, base, dark, light, darker=None):
    """Fur: short strands running down, a soft clump light on top."""
    v = vnoise(x, y * 0.55, seed, 1.6)
    s = noise(x, y // 2, seed + 7)
    if v < 0.28:
        return darker or dark
    if v < 0.45 or s < 0.12:
        return dark
    if v > 0.78 and s > 0.4:
        return light
    return base


def hair_px(x, y, seed):
    """Straight hair: strands running down, a sheen line here and there."""
    t = noise(x, y // 5, seed)
    if t < 0.22:
        return HAIR_D
    if t > 0.9:
        return HAIR_LL
    if t > 0.72:
        return HAIR_L
    return HAIR


def white_cloth(x, y, seed):
    """Off-white cloth with soft folds down it (no speckle)."""
    t = 0.5 + 0.3 * math.sin(x * 0.5 + seed * 1.3) + 0.15 * math.sin(y * 0.21 + x * 0.17 + seed)
    return WH_D if t < 0.3 else (WH_L if t > 0.82 else WH)


def solid(c, d=None):
    return lambda f, x, y, W, H: (d if (d is not None and f in ('bottom', 'back')) else c)


# ===================================================================================================== Rufo's skin
# front face 16x16; x 0 is her right. H hair, S skin, s shade, B brows, L lids, W white, P pupil, I iris, F face paint, M mouth
R_FACE = [
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHhHHHHhHHHH",
    "HHHHHShHHHHShHHH",
    "HHHHSSShHHSSSHHH",
    "HHHSSSSSSSSSSSHH",
    "HHBBBBSSSSBBBBHH",
    "HHLLLLSSSSLLLLHH",
    "HSWPIISSSSIIPWSH",
    "HSFFFSSSSSSFFFSH",
    "HsSFSSSSSSSSFSsH",
    "HsSSSSSMMSSSSSsH",
    "HssSSSSSSSSSSssH",
    "sssSSSSSSSSSSsss",
]
R_PAL = {'S': SKIN, 's': SKIN_D, 'B': HAIR_D, 'L': SKIN_DD, 'W': hexc(0xE6E8EE), 'P': EYE_D, 'I': EYE, 'F': PAINT,
         'M': hexc(0x3A1E1C)}


def streak(f, x, y):
    """The white streaks through the hair on her left side, as in the standing art: three, sweeping back from the parting."""
    if f == 'front':
        return y < 6 and any(0 <= x - (8 + 4 * k) - y // 3 < 2 for k in range(2))
    if f == 'top':
        return any(0 <= x - (8 + 4 * k) < 2 for k in range(2))
    if f == 'left':
        return any(0 <= y - (2 + 4 * k) - x // 5 < 2 for k in range(2)) and y < 12
    return False


def r_head(f, x, y, W, H):
    if f == 'front':
        ch = R_FACE[y][x]
        if ch == 'H':
            return hair_px(x, y, 3)
        if ch == 'h':
            return HAIR_D
        return R_PAL[ch]
    if f == 'top':
        return hair_px(x, y, 1)
    if f == 'bottom':
        return SKIN_D
    return hair_px(x, y, 4 + (f == 'left') + 2 * (f == 'back'))


def r_hat(f, x, y, W, H):
    """The outer head: the hair's volume round the sides and back, framing the face; spiky over the brow."""
    if f in ('front', 'top', 'left') and streak(f, x, y) and (f != 'front' or y < 6):
        return WH_L if y % 4 else WH
    if f == 'front':
        if y < 3 or (y < 6 and noise(x, y, 41) < 0.5):
            return hair_px(x, y, 13)
        if (x <= 1 or x >= 14) and y < 15:
            return hair_px(x, y, 14)
        return None
    if f == 'top':
        return hair_px(x, y, 11)
    if f == 'bottom':
        return None
    return hair_px(x, y, 16 + (f == 'left'))


def r_body(f, x, y, W, H):
    """The white jacket (16 x 24 px): the shirt's V between the lapels, its shadow, folds; the hem flaring at the hips."""
    if f == 'top':
        return WH_D
    if f == 'bottom':
        return WH_DD
    c = white_cloth(x + (20 if f == 'back' else 0), y, 6)
    if f == 'front':
        mid = abs(x - 7.5)
        v = 2.9 - y * 0.16
        if y < 15 and mid < v:
            if y < 3 and mid < 1.5 - y * 0.4:
                return SKIN
            return SHIRT_D if (x + y) % 5 == 0 else SHIRT
        if y < 15 and mid < v + 1.0:
            return WH_DD                                          # the lapels' shadow
        if x in (7,) and y >= 15:
            return WH_D
        if y in (15, 19) and x in (6, 9):
            return SILVER                                         # buttons
        if x in (0, 15):
            return mix(c, WH_DD, 0.5)
        return c
    if f == 'back' and x in (7, 8):
        return mix(c, WH_DD, 0.5)
    if f in ('left', 'right') and (x == 0 or x == W - 1):
        return mix(c, WH_DD, 0.35)
    return c


def r_arm_right(f, x, y, W, H):
    if f == 'top':
        return WH_D
    if f == 'bottom':
        return SKIN_D
    if y >= H - 4:                                                # her bare hand
        return SKIN_L if (f == 'front' and y == H - 4) else (SKIN_D if y == H - 1 else SKIN)
    if y == H - 5:
        return WH_DD                                              # the cuff
    return white_cloth(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 9)


def r_arm_left(f, x, y, W, H):
    """Under the bear arm: fur all the way (only ever seen in a gap)."""
    return fur_px(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24, 'top': 40, 'bottom': 50}[f], y, 21, FUR, FUR_D, FUR_L)


def r_leg_right(f, x, y, W, H):
    """The bird leg: green-grey feathers down the thigh, the scaled brown shank below (the foot is parts)."""
    if f == 'top':
        return FEA_D
    if f == 'bottom':
        return SCALE_D
    if y < H * 0.55:
        k = (x + (y // 3)) % 3
        return FEA_L if (k == 0 and y % 3 == 0) else (FEA_D if k == 2 else FEA)
    return SCALE_L if ((x + y) % 4 == 0) else (SCALE_D if (x * 3 + y) % 5 == 0 else SCALE)


def r_leg_left(f, x, y, W, H):
    """The left leg: a dark stocking under the skirt (the white shoe is parts)."""
    if f == 'top':
        return WH_D
    if f == 'bottom':
        return WH
    return WH_D if (x + y) % 4 == 0 else WH


def rufo_skin():
    s = Sheet()
    s.box(0, 0, 8, 8, 8, r_head)
    s.box(32, 0, 8, 8, 8, r_hat)
    s.box(16, 16, 8, 12, 4, r_body)
    s.box(40, 16, 4, 12, 4, r_arm_right)
    s.box(32, 48, 4, 12, 4, r_arm_left)
    s.box(0, 16, 4, 12, 4, r_leg_right)
    s.box(16, 48, 4, 12, 4, r_leg_left)
    return s


def rufo_id_suit(slim):
    """Rufo's own clothes for a player in her Identity (the skin layout, drawn just over theirs, mirrored by the layer): her
    jacket (the neck's V left open), the white sleeve to the cuff (their own hand bare below it), the fur under the bear arm,
    the bird leg and the stocking. No head: theirs stays theirs."""
    s = Sheet()
    aw = 3 if slim else 4

    def body(f, x, y, W, H):
        c = r_body(f, x, y, W, H)
        return None if c == SKIN else c

    def sleeve(f, x, y, W, H):
        if f == 'bottom' or y >= H - 4:
            return None
        return r_arm_right(f, x, y, W, H)

    s.box(16, 16, 8, 12, 4, body)
    s.box(40, 16, aw, 12, 4, sleeve)
    s.box(32, 48, aw, 12, 4, r_arm_left)
    s.box(0, 16, 4, 12, 4, r_leg_right)
    s.box(16, 48, 4, 12, 4, r_leg_left)
    return s


# ===================================================================================================== Rufo's parts
def hp(seed):
    return lambda f, x, y, W, H: HAIR_D if f in ('bottom', 'top') else hair_px(x, y, seed)


def feather_plate(base, dark, light, tip=None, seed=0):
    """A feather seen flat: the shaft down the middle, barbs angled off it, the tip darker (or tip colour)."""
    def p(f, x, y, W, H):
        if f in ('left', 'right', 'top', 'bottom'):
            return dark
        mid = (W - 1) / 2
        if abs(x - mid) < 0.6:
            return light
        if tip is not None and y >= H - max(2, H // 4):
            return tip
        k = (y + int(abs(x - mid))) % 3
        return dark if k == 0 else (light if (k == 1 and noise(x, y, seed) > 0.7) else base)
    return p


def add_hair(P):
    P.add('hair_back', 'head', (0, 0, 0), [((-4.4, -8.4, 1.9), (8.8, 17.5, 2.6), hp(31))])
    for name, sx in (('r', -1), ('l', 1)):
        P.add(f'hair_{name}', 'head', (0, 0, 0), [((4.2 if sx > 0 else -4.8, -7.0, -3.4), (0.6, 9.0, 5.4), hp(33 + sx))])
        # the long sidelocks in front of the shoulders, down to the chest
        P.add(f'lock_{name}', 'head', (sx * 3.2, -2.0, -3.25), [((-0.8, 0, -0.8), (1.6, 10.5, 1.4), hp(36 + sx))], rot=(0.04, 0, -sx * 0.05))
    for i, (x, z, rz, rx) in enumerate(((-2.6, -2.0, -0.5, 0.2), (0.2, -1.0, 0.15, 0.35), (2.6, 0.6, 0.55, 0.3), (-0.8, 2.0, -0.2, -0.4))):
        P.add(f'spike_{i}', 'head', (x, -8.2, z), [((-0.8, -2.0, -0.6), (1.6, 2.2, 1.2), hp(40 + i))], rot=(rx, 0, rz))
    pass


def band_paint(seed):
    """A black cloth band brushed with gold: loose strokes and loops round it."""
    def p(f, x, y, W, H):
        if f in ('top', 'bottom'):
            return BAND
        if y == 0 or y == H - 1:
            return GOLD_D
        xx = x + {'front': 0, 'left': 20, 'back': 40, 'right': 60}.get(f, 0)
        wv = math.sin(xx * 0.9 + seed) * (H - 3) / 2 + (H - 1) / 2
        if abs(y - wv) < 0.6:
            return GOLD_L
        if (xx + seed) % 7 == 0 and 1 < y < H - 2:
            return GOLD
        return BAND_L if noise(xx, y, seed) > 0.85 else BAND
    return p


def claw_paint(f, x, y, W, H):
    if f == 'top':
        return GOLD_D
    if f == 'bottom':
        return GOLD_LL
    return GOLD_L if x == 0 else (GOLD_D if x == W - 1 else GOLD)


def horn_paint(dark=False):
    def p(f, x, y, W, H):
        if dark:
            return BLKH if (y + x) % 4 else hexc(0x34343C)
        if f in ('bottom',):
            return HORN_D
        return HORN_L if y % 3 == 0 else (HORN_D if x == W - 1 else HORN)
    return p


def add_bear_arm(P):
    """The bear arm on her left arm (local: x -1..3, y -2..10, z -2..2): a blue fur shoulder with two pale horns out of its
    back, a gold-brushed black band, the brown forearm swelling past the hand, a second band, the paw, five gold claws."""
    fb = lambda seed: (lambda f, x, y, W, H: fur_px(x + (40 if f == 'back' else 0), y, seed, FUR, FUR_D, FUR_L, FUR_DD))
    fbr = lambda seed, tip=False: (lambda f, x, y, W, H: (BRN_T if (tip and f != 'top' and (f == 'bottom' or y >= H - 2) and noise(x, y, seed) > 0.35)
                                                          else fur_px(x + (40 if f == 'back' else 0), y, seed, BRN, BRN_D, BRN_L, BRN_DD)))
    P.add('bear_up', 'left_arm', (0, 0, 0), [((-1.9, -2.6, -3.2), (6.4, 6.0, 6.4), fb(70)),
                                             ((-1.2, -3.6, -2.6), (5.0, 1.2, 5.2), fb(74))])
    P.add('bear_tuft', 'left_arm', (1.0, 1.0, 2.6), [((-2.2, 0, -0.6), (4.4, 4.5, 1.6), fb(71))], rot=(0.45, 0, 0))
    for i, (x, z, l, rz) in enumerate(((0.4, 1.6, 9.5, 0.18), (2.6, 0.8, 7.5, 0.38))):
        P.add(f'horn_{i}', 'left_arm', (x, -2.8, z), [((-0.8, -l * 0.5, -0.8), (1.6, l * 0.5, 1.6), horn_paint())], rot=(-0.35, 0, rz))
        P.add(f'horn_{i}b', f'horn_{i}', (0, -l * 0.5, 0), [((-0.55, -l * 0.3, -0.55), (1.1, l * 0.3, 1.1), horn_paint())], rot=(-0.45, 0, 0.12))
        P.add(f'horn_{i}c', f'horn_{i}b', (0, -l * 0.3, 0), [((-0.3, -l * 0.22, -0.3), (0.6, l * 0.22, 0.6), horn_paint())], rot=(-0.55, 0, 0.12))
    P.add('bear_band1', 'left_arm', (0, 0, 0), [((-2.1, 2.8, -3.3), (6.4, 2.4, 6.6), band_paint(3))])
    P.add('bear_fore', 'left_arm', (0, 0, 0), [((-2.2, 5.0, -3.4), (6.6, 6.4, 6.8), fbr(72))])
    P.add('bear_band2', 'left_arm', (0, 0, 0), [((-2.5, 5.4, -3.7), (7.2, 2.6, 7.4), band_paint(9))])
    P.add('bear_paw', 'left_arm', (0, 0, 0), [((-1.95, 11.2, -3.15), (6.1, 2.8, 6.3), fbr(73, True))])
    # five claws as the standing art has them: four down the paw's outer edge, front to back (its knuckles), each hooking in
    # under the paw toward her body (-x), the front one turned a little forward; one more on the inner front corner, a short
    # dewclaw curling back. Each rooted 0.6 inside the paw, three segments that overlap at the bends (a segment starting right
    # at the joint leaves a wedge open there).
    for i, (x, z, ry) in enumerate(((3.2, -2.35, 0.25), (3.35, -0.75, 0.08), (3.35, 0.85, -0.08), (3.1, 2.3, -0.25))):
        P.add(f'claw_{i}', 'left_arm', (x, 13.4, z), [((-0.6, 0, -0.6), (1.2, 2.6, 1.2), claw_paint)], rot=(0, ry, 0.3))
        P.add(f'claw_{i}b', f'claw_{i}', (0, 2.3, 0), [((-0.45, 0, -0.45), (0.9, 2.6, 0.9), claw_paint)], rot=(0, 0, 0.5))
        P.add(f'claw_{i}c', f'claw_{i}b', (0, 2.35, 0), [((-0.3, 0, -0.3), (0.6, 2.0, 0.6), claw_paint)], rot=(0, 0, 0.55))
    P.add('claw_4', 'left_arm', (-1.2, 13.4, -2.2), [((-0.55, 0, -0.55), (1.1, 2.2, 1.1), claw_paint)], rot=(0.25, 0, 0.2))
    P.add('claw_4b', 'claw_4', (0, 1.95, 0), [((-0.4, 0, -0.4), (0.8, 2.0, 0.8), claw_paint)], rot=(0.4, 0, 0.3))
    P.add('claw_4c', 'claw_4b', (0, 1.8, 0), [((-0.28, 0, -0.28), (0.56, 1.5, 0.56), claw_paint)], rot=(0.45, 0, 0.3))


def add_bird_leg(P):
    """Her right leg below the skirt: the scaled foot, three toes forward and one back, gold talons; feathers out of the slit."""
    sc = lambda f, x, y, W, H: SCALE_L if (x + y) % 3 == 0 else (SCALE_D if f in ('bottom', 'back') else SCALE)
    P.add('bird_ankle', 'right_leg', (0, 0, 0), [((-1.5, 9.0, -1.5), (3.0, 2.6, 3.0), sc)])
    for i, ry in enumerate((-0.45, 0.0, 0.45)):
        P.add(f'toe_{i}', 'right_leg', (0, 11.0, -0.8), [((-0.65, 0, -4.4), (1.3, 1.0, 4.4), sc)], rot=(0, ry, 0))
        P.add(f'talon_{i}', f'toe_{i}', (0, 0.1, -4.1), [((-0.45, 0, -2.0), (0.9, 0.8, 2.3), claw_paint)], rot=(0.35, 0, 0))
    P.add('toe_back', 'right_leg', (0, 11.0, 0.9), [((-0.5, 0, 0), (1.0, 1.0, 2.4), sc)], rot=(-0.1, 0, 0))
    P.add('talon_back', 'toe_back', (0, 0.1, 2.1), [((-0.4, 0, -0.3), (0.8, 0.8, 1.7), claw_paint)], rot=(-0.35, 0, 0))
    for i, (y, z, rz, l) in enumerate(((0.6, -1.6, 0.22, 6.5), (1.0, -0.2, 0.3, 7.0), (1.4, 1.2, 0.26, 6.0), (2.2, -0.9, 0.36, 5.0))):
        P.add(f'hip_feather_{i}', 'right_leg', (-3.05, y, z), [((-0.2, 0, -0.9), (0.4, l, 1.8),
                                                               lambda f, x, yy, W, H, s=80 + i: feather_plate(FEA, FEA_D, FEA_L, tip=FEA_D, seed=s)(
                                                                   'front' if f in ('left', 'right') else 'left', x, yy, W, H))],
              rot=(0, 0, -rz))


def skirt_paint(seed, slit):
    """The skirt half: off-white folds, darker toward the hem's inside; a slit edge."""
    def p(f, x, y, W, H):
        if f == 'top':
            return WH_D
        if f == 'bottom':
            return WH_DD
        c = white_cloth(x + {'front': 0, 'left': 12, 'back': 24, 'right': 36}[f], y, seed)
        if y == H - 1:
            return WH_D
        if slit and f == 'right' and x == 0:
            return WH_DD
        return c
    return p


def add_skirt(P):
    """An ankle-long A-line skirt, one half on each leg (so the legs never cut through it walking), a band at the waist."""
    for leg, sx in (('right_leg', -1), ('left_leg', 1)):
        dz = 2.75 if sx < 0 else 2.6                              # (the halves overlap in the middle: one front a hair ahead)
        P.add(f'skirt_{leg[0]}', leg, (0, -0.6, 0), [((-2.85, 0, -dz), (5.7, 11.2, 2 * dz), skirt_paint(50 + sx, sx < 0), 0.0)],
              rot=(0, 0, -sx * 0.05))
    # the slit on her right: the skirt's front is cut away below the knee, the bird leg shows
    P.add('skirt_hip', 'body', (0, 0, 0), [((-4.65, 10.0, -2.85), (9.3, 3.4, 5.7), skirt_paint(55, False))])
    P.add('jacket_hem', 'body', (0, 0, 0), [((-4.85, 8.8, -3.1), (9.7, 2.4, 6.2), lambda f, x, y, W, H: r_body(f, x, min(H, 23 - (H - y)), 16, 24))])


def add_shoe(P):
    def shoe(f, x, y, W, H):
        if f == 'bottom':
            return WH_D
        if y == H - 1:
            return GOLD_D
        return WH_L if y == 0 else WH
    P.add('shoe_l', 'left_leg', (0, 0, 0), [((-2.0, 10.7, -2.7), (4.0, 1.3, 4.6), shoe, 0.3)])


def add_tail(P):
    """The feather tail: from her lower back, sweeping back and down to her left, a white centre and black edges, three
    segments widening to the tip (tail_1 .. tail_3 sway as a chain)."""
    def tp(seed):
        def p(f, x, y, W, H):
            if f in ('top', 'bottom'):
                return TAIL_B if f == 'top' else TAIL_WD
            if f in ('left', 'right'):
                return TAIL_BL if (x + y) % 3 == 0 else TAIL_B
            d = abs(x - (W - 1) / 2) / ((W - 1) / 2 + 1e-6)
            k = (y + int(d * 6)) % 3
            if d < 0.42:
                return TAIL_W if k else TAIL_WD
            if d < 0.62:
                return TAIL_E if k == 0 else TAIL_WD
            return TAIL_BL if (k == 0 and noise(x, y, seed) > 0.5) else TAIL_B
        return p
    P.add('tail_1', 'body', (0.8, 10.0, 2.4), [((-2.8, 0, -1.5), (5.6, 5.5, 3.0), tp(90))], rot=(0.95, 0.12, -0.18))
    P.add('tail_2', 'tail_1', (0, 5.2, 0), [((-3.8, 0, -1.6), (7.6, 6.0, 3.2), tp(91))], rot=(-0.3, 0, -0.06))
    P.add('tail_3', 'tail_2', (0, 5.7, 0), [((-4.4, 0, -1.4), (8.8, 6.0, 2.8), tp(92))], rot=(-0.35, 0, -0.06))
    for i, sx in enumerate((-1, 0, 1)):                           # the tip's loose feathers
        P.add(f'tail_tip{i}', 'tail_3', (sx * 3.0, 5.6, 0), [((-1.3, 0, -0.9), (2.6, 3.6, 1.8), tp(93 + i))], rot=(0.15, 0, -sx * 0.3))


def add_chain(P):
    """The tooth chain at her left hip: a silver chain slung across, fangs and thin white blades hanging off it."""
    link = lambda f, x, y, W, H: SILVER if (x + y) % 2 else SILVER_D
    fang = lambda f, x, y, W, H: MASK_L if y < H - 1 else MASK_D
    P.add('chain', 'body', (2.2, 11.0, -2.65), [((-2.2, 0, -0.2), (4.6, 0.5, 0.4), link)], rot=(0, 0, 0.18))
    for i, (x, l) in enumerate(((-1.2, 2.4), (0.2, 3.6), (1.4, 2.8), (2.4, 1.6))):
        P.add(f'fang_{i}', 'chain', (x, 0.4, 0), [((-0.25, 0, -0.15), (0.5, l, 0.3), fang)], rot=(0, 0, -0.18))


def add_lapels(P):
    tw.add_lapels(P, WH, WH_L, WH_DD, toggle=SILVER)


def mask_fur(seed):
    return lambda f, x, y, W, H: fur_px(x + (30 if f == 'back' else 0), y, seed, MASK, MASK_D, MASK_L, MASK_DD)


def mask_face(f, x, y, W, H):
    """The wolf's face over hers: white fur, dark slanted eye slits stitched round, a seam down the middle."""
    if f == 'front':
        if y in (int(H * 0.45), int(H * 0.45) + 1) and (2 <= x <= 6 or W - 7 <= x <= W - 3):
            return hexc(0x14141A)
        if abs(x - (W - 1) / 2) < 0.6 and y > H * 0.2:
            return MASK_DD if y % 2 else MASK_D                   # the seam
        if y == int(H * 0.45) - 1 and (3 <= x <= 5 or W - 6 <= x <= W - 4) and x % 2:
            return MASK_DD                                        # stitches over the eyes
    return fur_px(x + (30 if f == 'back' else 0), y, 120, MASK, MASK_D, MASK_L, MASK_DD)


def add_mask(P):
    """Her second phase: the wolf mask over the head (mask_* parts, hidden until she wears it)."""
    P.add('mask_head', 'head', (0, 0, 0), [((-4.6, -8.8, -4.7), (9.2, 9.2, 9.4), mask_face)])
    snout = lambda f, x, y, W, H: (BLKH if (f == 'front' and y < 2 and abs(x - (W - 1) / 2) < 1.6) else
                                   fur_px(x, y, 121, MASK, MASK_D, MASK_L, MASK_DD))
    P.add('mask_snout', 'mask_head', (0, -2.6, -4.6), [((-2.3, -2.2, -4.2), (4.6, 3.8, 4.3), snout)], rot=(0.12, 0, 0))
    strap = lambda f, x, y, W, H: GOLD_L if y == 0 else (GOLD_D if y == H - 1 else (BAND if x % 4 == 2 else GOLD))
    P.add('mask_strap', 'mask_snout', (0, 0, 0), [((-2.55, -1.1, -3.4), (5.1, 1.7, 3.0), strap)])
    for i, sx in enumerate((-1, 1)):
        P.add(f'mask_ear_{i}', 'mask_head', (sx * 3.0, -8.6, -1.0), [((-1.0, -2.6, -0.6), (2.0, 2.6, 1.2), mask_fur(122))], rot=(0.1, 0, sx * 0.25))
        P.add(f'mask_horn_{i}', 'mask_head', (sx * 4.4, -6.0, 0.4), [((-0.8, -0.8, 0), (1.6, 1.6, 3.4), horn_paint())],
              rot=(0.15, sx * 1.35, 0))
        P.add(f'mask_horn_{i}b', f'mask_horn_{i}', (0, 0, 3.2), [((-0.6, -0.6, 0), (1.2, 1.2, 3.0), horn_paint())], rot=(0.55, 0, 0))
        P.add(f'mask_horn_{i}c', f'mask_horn_{i}b', (0, 0, 2.8), [((-0.35, -0.35, 0), (0.7, 0.7, 2.2), horn_paint())], rot=(0.6, 0, 0))
        P.add(f'mask_bhorn_{i}', 'mask_head', (sx * 2.2, -8.6, 1.6), [((-0.5, -3.0, -0.5), (1.0, 3.0, 1.0), horn_paint(True))],
              rot=(-0.5, 0, sx * 0.35))
    P.add('mask_ruff', 'body', (0, 0, 0), [((-5.6, -1.6, -3.4), (11.2, 3.6, 6.8), mask_fur(124))])
    P.add('mask_ruff_back', 'body', (0, 1.6, 3.0), [((-4.6, 0, -0.4), (9.2, 5.0, 1.2), mask_fur(125))], rot=(0.25, 0, 0))


MASK_HIDES = ('spike_', 'hair_r', 'hair_l')   # (what the mask covers: the renderer hides these while it's on)


def rufo_parts():
    P = tw.parts(128)
    add_hair(P)
    add_lapels(P)
    add_chain(P)
    add_skirt(P)
    add_shoe(P)
    add_bird_leg(P)
    add_bear_arm(P)
    add_tail(P)
    add_mask(P)
    return P.s, P.parts


# ===================================================================================================== the Fauvist Students
# Two builds in two colourways, after the 9104x sprites. Shared: the Ring's white suit (closed jacket, one button, pocket
# flaps), a black turtleneck, white trousers with a black patch on the right thigh, white shoes; a stitched patchwork mask
# with button eyes, its seams closed with gold staples.
#   bear  a dog/bear mask (a grinning snout, one ear up, one floppy), a silver chain on the shirt, the RIGHT arm one huge clawed
#         fur arm with a stapled seam, the left in a white sleeve and black glove, a thin cat tail.
#   bird  a goat-owl mask (round button eyes, a small beak, goat horns, a long ear, a white feather beard), the sleeves rolled
#         up, both forearms in feather sleeves with a stapled cuff and a great wing hanging off each.
SHIRT_B, SHIRT_BD, SHIRT_BL = hexc(0x1A1A1E), hexc(0x101014), hexc(0x2E2E36)
STUDENTS = {
    'fauvist_bear_a': dict(kind='bear',
                           ma=(hexc(0x8A4A26), hexc(0x5E2E16), hexc(0xB06A3A)), mb=(hexc(0x4A2E1E), hexc(0x2E1A10), hexc(0x6A4630)),
                           muzzle=(hexc(0xE8DCCC), hexc(0xBCAE9C)), nose=hexc(0x1A1214), ring=hexc(0xE8B020),
                           fur=(hexc(0x2A1A14), hexc(0x140C0A), hexc(0x7A4220), hexc(0x0A0606)), tip=(hexc(0xE89A2A), hexc(0xF6C05A)),
                           tail=(hexc(0x8C8C92), hexc(0x6A6A72), hexc(0xDADADE))),
    'fauvist_bear_b': dict(kind='bear',
                           ma=(hexc(0x24242A), hexc(0x141418), hexc(0x3C3C46)), mb=(hexc(0xD6D6DA), hexc(0xA6A6AE), hexc(0xF2F2F4)),
                           muzzle=(hexc(0x34343C), hexc(0x24242A)), nose=hexc(0x0C0C0E), ring=hexc(0xF0F0F2),
                           fur=(hexc(0x1A1A1E), hexc(0x0C0C0E), hexc(0x3E3E48), hexc(0x060608)), tip=(hexc(0xD8C49A), hexc(0xF0E4C4)),
                           tail=(hexc(0x5A5A62), hexc(0x3A3A42), hexc(0x8A8A92))),
    'fauvist_bird_a': dict(kind='bird',
                           ma=(hexc(0x3A2A22), hexc(0x22180F), hexc(0x5A4030)), mb=(hexc(0x3A2A22), hexc(0x22180F), hexc(0x5A4030)),
                           patch=(hexc(0x8A5A2A), hexc(0x664018), hexc(0xB07A40)), ring=hexc(0xE8C020), ring2=hexc(0xF0F0F2),
                           beard=(hexc(0xF2F2F2), hexc(0xC4C4C8)), horn=(hexc(0xE8E4DC), hexc(0xB8B0A4), hexc(0xFAF8F4)),
                           wing=(hexc(0x4A2A18), hexc(0x2A160C), hexc(0x7A4A2A), hexc(0xC8A27A)),
                           sleeve=(hexc(0x3A2418), hexc(0x20140C), hexc(0x5A3A26))),
    'fauvist_bird_b': dict(kind='bird',
                           ma=(hexc(0x9A4A2A), hexc(0x6A2E18), hexc(0xC06A40)), mb=(hexc(0x26242A), hexc(0x141418), hexc(0x3E3C46)),
                           patch=None, ring=hexc(0xE8C020), ring2=hexc(0xD8D8DC),
                           beard=(hexc(0xD6D6DA), hexc(0x9A9AA2)), horn=(hexc(0xE8E4DC), hexc(0xB8B0A4), hexc(0xFAF8F4)),
                           wing=(hexc(0xC8B48E), hexc(0x8C7A5A), hexc(0xE6D8B8), hexc(0x6A5A44)),
                           sleeve=(hexc(0x2A2622), hexc(0x161412), hexc(0x46403A))),
}


def staple(x, y, every=3):
    """A gold staple across a seam every few pixels."""
    return y % every == 1


def mask_side(cw, f, x, W):
    """Which patch a mask texel is on: 'a' their right half, 'b' their left (x 0 is their right on front and top)."""
    if f == 'right':
        return 'a'
    if f == 'left':
        return 'b'
    if f == 'back':
        return 'b' if x < W / 2 else 'a'
    return 'a' if x < W / 2 else 'b'


def mfur(cw, f, x, y, W, seed):
    pal = cw['ma'] if mask_side(cw, f, x, W) == 'a' else cw['mb']
    return fur_px(x + {'front': 0, 'left': 20, 'back': 40, 'right': 60, 'top': 80, 'bottom': 100}[f], y, seed, pal[0], pal[1], pal[2])


def button_eye(x, y, cx, cy, r, ring):
    """A round button eye: a coloured ring, a black centre, one white glint; None outside it."""
    d = math.hypot(x - cx, y - cy)
    if d > r + 0.3:
        return None
    if d > r - 0.9:
        return ring
    if (round(x - cx), round(y - cy)) == (-1, -1) or (r < 2 and (x, y) == (int(cx), int(cy) - 1)):
        return hexc(0xF4F4F4)
    return hexc(0x0A0A0C)


def s_head(cw):
    bird = cw['kind'] == 'bird'

    def p(f, x, y, W, H):
        if f == 'bottom':
            return SHIRT_B
        if f == 'front':
            if bird:
                e = button_eye(x, y, 3.5, 7.0, 2.6, cw['ring2']) or button_eye(x, y, 11.5, 7.0, 2.6, cw['ring'])
                if e:
                    return e
                if 7 <= x <= 8 and 8 <= y <= 11:
                    return hexc(0x141012)                         # the beak's root
                pt = cw.get('patch')
                if pt and x >= 9 and y < 11 and not (x == 9 or y == 10):
                    return fur_px(x, y, 140, pt[0], pt[1], pt[2])
                if pt and ((x == 9 and y < 11) or (y == 10 and x >= 9)):
                    return GOLD if (x + y) % 3 == 0 else pt[1]    # the patch's stapled border
            else:
                e = button_eye(x, y, 11.5, 6.5, 2.1, cw['ring'])
                if e:
                    return e
                if y == 7 and 2 <= x <= 5:
                    return hexc(0x0A0A0C) if x != 3 else hexc(0xE8E8E8)    # the dog's own narrow eye
                if y >= 9 and 3 <= x <= 12:
                    m = cw['muzzle']
                    return m[1] if (y == 9 or x in (3, 12)) else m[0]
            if x in (7, 8) and y > 1 and not (bird and cw.get('patch')):
                return GOLD if (staple(x, y) and x == 7) or (staple(x, y) and x == 8) else (cw['ma'][1] if x == 7 else cw['mb'][1])
        if f == 'top' and x in (7, 8):
            return GOLD if staple(x, y) else hexc(0x141012)
        return mfur(cw, f, x, y, W, 141)
    return p


def s_hat(cw):
    """The mask's fur shell round the sides, top and back (the face is the head's)."""
    def p(f, x, y, W, H):
        if f in ('front', 'bottom'):
            if f == 'front' and y < 2:
                return mfur(cw, f, x, y, W, 143)
            return None
        if f == 'top' and x in (7, 8):
            return GOLD if staple(x, y) else hexc(0x141012)
        return mfur(cw, f, x, y, W, 142)
    return p


def s_body(cw):
    """The closed white jacket over the black turtleneck (16 x 24): the V, one button, pocket flaps; a chain on the bears."""
    bear = cw['kind'] == 'bear'

    def p(f, x, y, W, H):
        if f == 'top':
            return WH_D
        if f == 'bottom':
            return WH_DD
        c = white_cloth(x + (20 if f == 'back' else 0), y, 12)
        if f == 'front':
            mid = abs(x - 7.5)
            v = 3.6 - y * 0.2
            if y < 15 and mid < v:
                if bear and abs(y - (1.5 + mid * 0.75)) < 0.6 and mid < 3.2:
                    return SILVER if (x + y) % 2 else SILVER_D    # the chain necklace
                return SHIRT_BL if (x + y) % 6 == 0 else SHIRT_B
            if y < 15 and mid < v + 0.9:
                return WH_DD
            if y == 16 and x in (7, 8):
                return GOLD
            if y == 17 and (2 <= x <= 5 or 10 <= x <= 13):
                return WH_DD                                      # pocket flaps
            if y == 6 and 10 <= x <= 12:
                return WH_D                                       # breast pocket
            if x in (0, 15):
                return mix(c, WH_DD, 0.5)
            return c
        if f == 'back' and x in (7, 8):
            return mix(c, WH_DD, 0.5)
        if f in ('left', 'right') and (x == 0 or x == W - 1):
            return mix(c, WH_DD, 0.35)
        return c
    return p


def s_arm(cw, rolled):
    """A white sleeve; the bear's left ends in a black glove, the bird's are rolled to the elbow (the feather sleeve is parts)."""
    def p(f, x, y, W, H):
        if f == 'top':
            return WH_D
        if f == 'bottom':
            return SHIRT_B
        if rolled and y >= 11:
            return SHIRT_BD
        if rolled and y in (9, 10):
            return WH_L if y == 9 else WH_DD                      # the rolled cuff
        if not rolled and y >= H - 4:
            return SHIRT_BL if (f == 'front' and y == H - 4) else SHIRT_B
        if not rolled and y == H - 5:
            return WH_DD
        return white_cloth(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 13)
    return p


def s_leg(cw, patch):
    """White trousers with a front crease; the right leg's black patch on the thigh; white shoes."""
    def p(f, x, y, W, H):
        if f == 'top':
            return WH_D
        if f == 'bottom':
            return WH_DD
        if y >= H - 2:
            return WH_DD if y == H - 1 else WH_L
        if patch and f in ('front', 'left') and 3 <= y <= 13 and (x >= 4 if f == 'front' else x <= 3):
            return SHIRT_BL if (y == 3 or (x + y) % 7 == 0) else SHIRT_B
        if patch and f in ('front', 'left') and y == 14 and (x >= 4 if f == 'front' else x <= 3):
            return GOLD if x % 2 else SHIRT_B                     # stapled on
        if f == 'front' and x in (3, 4):
            return WH_D
        return white_cloth(x + {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f], y, 14)
    return p


def student_skin(cw):
    s = Sheet()
    bird = cw['kind'] == 'bird'
    s.box(0, 0, 8, 8, 8, s_head(cw))
    s.box(32, 0, 8, 8, 8, s_hat(cw))
    s.box(16, 16, 8, 12, 4, s_body(cw))
    s.box(40, 16, 4, 12, 4, s_arm(cw, bird) if bird else (lambda f, x, y, W, H: fur_px(x + 8 * len(f), y, 150, *cw['fur'][:3])))
    s.box(32, 48, 4, 12, 4, s_arm(cw, bird))
    s.box(0, 16, 4, 12, 4, s_leg(cw, True))
    s.box(16, 48, 4, 12, 4, s_leg(cw, False))
    return s


def big_fur(cw, seed, seam=False, tip=False):
    """The bear arm's fur: dark with warm mottling, a stapled seam down the front, the paw's fringe in the claw colour."""
    b, d, l, dd = cw['fur']

    def p(f, x, y, W, H):
        if seam and f == 'front' and abs(x - (W - 1) * 0.35) < 0.6:
            return GOLD if staple(x, y) else dd
        if tip and f in ('front', 'left', 'right', 'back') and y >= H - 2 and noise(x, y, seed) > 0.5:
            return d
        xx = x + {'front': 0, 'left': 20, 'back': 40, 'right': 60, 'top': 80, 'bottom': 100}[f]
        v = vnoise(xx, y * 0.7, seed, 2.4)
        if v > 0.7:
            return cw['tip'][0] if (v > 0.86 and noise(xx, y, seed) > 0.5) else l
        return fur_px(xx, y, seed, b, d, l if v > 0.55 else b, dd)
    return p


def student_claw(cw, part):
    """The claws run dark into the tip colour: part 0 the root (fur), 1 the blade (dark to warm), 2 the tip."""
    def p(f, x, y, W, H):
        if f == 'top':
            return cw['fur'][3]
        t = (y + 0.5) / H
        if part == 1:
            c = cw['fur'][3] if t < 0.45 else (cw['fur'][2] if t < 0.75 else cw['tip'][0])
        else:
            c = cw['tip'][0] if t < 0.5 else cw['tip'][1]
        return mix(c, hexc(0xFFFFFF), 0.18) if (x == 0 and f != 'bottom') else c
    return p


def claw_root(cw):
    return lambda f, x, y, W, H: cw['fur'][3] if (x + y) % 3 else cw['fur'][1]


def add_student_lapels(P):
    for side, sx in (('r', -1), ('l', 1)):
        P.add(f'lapel_{side}', 'body', (sx * 3.1, 1.2, -2.0), [((-0.95, 0, -0.34), (1.9, 7.6, 0.34), tw.lapel_paint(WH, WH_L, WH_DD, sx))],
              rot=(0, 0, sx * 0.3))
    P.add('jacket_hem', 'body', (0, 0, 0), [((-4.3, 9.2, -2.3), (8.6, 2.8, 4.6), lambda f, x, y, W, H: s_body(STUDENTS['fauvist_bear_a'])(f, x, min(23, 18 + y), 16, 24) if f != 'top' else WH_D)])
    shoe = lambda f, x, y, W, H: WH_DD if f == 'bottom' else (WH_D if y == H - 1 else (WH_L if y == 0 else WH))
    for leg in ('right_leg', 'left_leg'):
        P.add(f'shoe_{leg[0]}', leg, (0, 0, 0), [((-2.0, 10.6, -2.9), (4.0, 1.4, 4.9), shoe, 0.25)])


def add_bear_mask(P, cw):
    """The snout forward out of the muzzle, grinning along its sides; one ear up, one floppy; two small cheek horns."""
    m0, m1 = cw['muzzle']

    def snout(f, x, y, W, H):
        if f == 'front':
            if y < 3 and abs(x - (W - 1) / 2) < 2.2:
                return cw['nose']
            if y >= H - 3:
                return hexc(0xF0EEE6) if (y == H - 3 and x % 2) else (hexc(0x5A1418) if y == H - 2 else m1)
        if f in ('left', 'right'):
            if y == H - 3:
                return hexc(0xF0EEE6) if x % 2 else hexc(0x5A1418)   # the grin's teeth
            if y == H - 2:
                return hexc(0x5A1418)
        if f == 'top':
            return cw['nose'] if y >= H - 3 and abs(x - (W - 1) / 2) < 2.2 else m0
        return m1 if f == 'bottom' else (m0 if noise(x, y, 160) > 0.2 else m1)
    P.add('m_snout', 'head', (0, -2.2, -4.0), [((-2.4, -2.0, -4.6), (4.8, 3.6, 4.8), snout)], rot=(0.1, 0, 0))
    ear = lambda side, seed: (lambda f, x, y, W, H: fur_px(x + 9 * len(f), y, seed, *cw['ma' if side < 0 else 'mb']))
    P.add('m_ear_r', 'head', (-3.0, -8.0, 0.2), [((-1.3, -3.6, -0.6), (2.6, 3.8, 1.2), ear(-1, 161))], rot=(0.1, 0, -0.3))
    P.add('m_ear_l', 'head', (4.2, -7.0, -0.4), [((0, -0.4, -1.8), (1.2, 6.4, 3.6), ear(1, 162))], rot=(0.15, 0, -0.25))
    horn = lambda f, x, y, W, H: HORN_L if y % 3 == 0 else (HORN_D if f in ('bottom', 'back') else HORN)
    for i, sx in enumerate((-1, 1)):
        P.add(f'm_horn_{i}', 'head', (sx * 4.0, -2.0, -2.6), [((-0.45, -1.8, -0.45), (0.9, 2.0, 0.9), horn)], rot=(-0.5, 0, sx * 0.5))


def add_bird_mask(P, cw):
    """The beak, the long ear on their right, goat horns curling up and out, a white feather beard spilling onto the chest."""
    P.add('m_beak', 'head', (0, -3.8, -4.0), [((-0.8, 0, -1.4), (1.6, 2.2, 1.6), lambda f, x, y, W, H: hexc(0x141012) if y < H - 1 else hexc(0x2A2226))],
          rot=(0.3, 0, 0))
    ear = lambda f, x, y, W, H: (cw['ma'][2] if (f == 'front' and 1 <= x <= W - 2 and 1 <= y) else cw['ma'][1])
    P.add('m_ear_r', 'head', (-4.0, -6.8, 0.0), [((-1.0, -5.4, -0.5), (2.0, 5.6, 1.0), ear)], rot=(0.1, 0, -0.75))
    hp_ = cw['horn']
    horn = lambda f, x, y, W, H: hp_[2] if y % 3 == 0 else (hp_[1] if f in ('bottom', 'back') or x == W - 1 else hp_[0])
    for i, (x, rz) in enumerate(((-1.8, -0.25), (2.0, 0.3))):
        P.add(f'm_horn_{i}', 'head', (x, -8.0, 0.4), [((-0.75, -2.6, -0.75), (1.5, 2.8, 1.5), horn)], rot=(-0.2, 0, rz))
        P.add(f'm_horn_{i}b', f'm_horn_{i}', (0, -2.4, 0), [((-0.5, -2.4, -0.5), (1.0, 2.6, 1.0), horn)], rot=(-0.3, 0, rz * 1.6))
    P.add('m_horn_2', 'head', (4.0, -6.0, 0.6), [((-0.7, -2.4, -0.7), (1.4, 2.6, 1.4), horn)], rot=(0, 0, 1.0))
    P.add('m_horn_2b', 'm_horn_2', (0, -2.2, 0), [((-0.45, -2.2, -0.45), (0.9, 2.4, 0.9), horn)], rot=(0, 0, -0.6))
    b0, b1 = cw['beard']
    bp = feather_plate(b0, b1, hexc(0xFFFFFF), seed=170)
    for i, (x, rz, l) in enumerate(((-3.2, 1.15, 4.0), (-2.2, 0.7, 4.6), (-0.8, 0.25, 4.4), (0.8, -0.25, 4.4), (2.2, -0.7, 4.6), (3.2, -1.15, 4.0))):
        P.add(f'm_beard_{i}', 'head', (x, -2.2, -4.35), [((-1.0, 0, -0.3), (2.0, l, 0.6), bp)], rot=(-0.3, 0, rz))


def add_bear_arm_s(P, cw):
    """The huge fur arm on their right (right arm local x -3..1): shoulder mass, stapled seam, forearm swelling to a paw past the
    knee, four long claws hooking back with coloured tips; fur tufts off the shoulder and elbow."""
    P.add('arm_up', 'right_arm', (0, 0, 0), [((-4.2, -2.8, -3.1), (6.4, 6.2, 6.2), big_fur(cw, 151)),
                                             ((-3.9, 3.2, -2.9), (5.8, 4.6, 5.8), big_fur(cw, 152, seam=True))])
    P.add('arm_fore', 'right_arm', (0, 0, 0), [((-4.5, 7.6, -3.3), (6.8, 6.8, 6.6), big_fur(cw, 153, seam=True))])
    P.add('arm_paw', 'right_arm', (0, 0, 0), [((-4.2, 14.2, -3.0), (6.2, 2.8, 6.0), big_fur(cw, 154, tip=True))])
    P.add('arm_tuft_0', 'right_arm', (-4.3, -1.6, -0.4), [((-0.6, 0, -1.6), (1.2, 2.6, 3.2), big_fur(cw, 155))], rot=(0, 0, 0.5))
    for i, x in enumerate((-3.5, -1.85, -0.2, 1.4)):            # four long claws, hooking back, wide as the paw
        P.add(f'claw_{i}', 'right_arm', (x, 16.4, -2.1), [((-0.75, -0.8, -0.75), (1.5, 2.6, 1.5), claw_root(cw))], rot=(0.2, 0, 0))
        P.add(f'claw_{i}b', f'claw_{i}', (0, 1.5, 0), [((-0.65, 0, -0.65), (1.3, 3.6, 1.3), student_claw(cw, 1))], rot=(0.3, 0, 0))
        P.add(f'claw_{i}c', f'claw_{i}b', (0, 3.2, 0), [((-0.5, 0, -0.5), (1.0, 3.0, 1.0), student_claw(cw, 2))], rot=(0.4, 0, 0))


def add_cat_tail(P, cw):
    t0, t1, t2 = cw['tail']
    tp = lambda tip=False: (lambda f, x, y, W, H: t2 if (tip and y >= H - 3) else (t1 if f in ('bottom', 'back') or (x + y) % 4 == 0 else t0))
    P.add('tail_1', 'body', (1.4, 10.8, 1.8), [((-0.7, 0, -0.7), (1.4, 5.0, 1.4), tp())], rot=(0.7, 0, -0.25))
    P.add('tail_2', 'tail_1', (0, 4.6, 0), [((-0.65, 0, -0.65), (1.3, 5.0, 1.3), tp())], rot=(-0.4, 0, -0.1))
    P.add('tail_3', 'tail_2', (0, 4.6, 0), [((-0.6, 0, -0.6), (1.2, 4.5, 1.2), tp())], rot=(-0.6, 0, 0.1))
    P.add('tail_4', 'tail_3', (0, 4.1, 0), [((-0.7, 0, -0.7), (1.4, 3.6, 1.4), tp(True))], rot=(-1.1, 0, 0.2))


def add_wings(P, cw):
    """Both forearms in feather sleeves with a stapled cuff; a great wing off each: two rows of long feathers fanning from the
    forearm's outside, down past the knee and up past the head, the wing swept back a little."""
    s0, s1, s2 = cw['sleeve']
    w0, w1, w2, wt = cw['wing']
    cuff = lambda f, x, y, W, H: GOLD if (x % 2 == 0 and f != 'top' and f != 'bottom') else BAND
    for arm, sx in (('right_arm', -1), ('left_arm', 1)):
        ax = -1.0 if sx < 0 else 1.0                              # the arm's centre x (right arm -3..1, left -1..3)
        sp = lambda f, x, y, W, H, s=171 + sx: fur_px(x + 9 * len(f), y, s, s0, s1, s2)
        n = arm[0]
        P.add(f'sleeve_{n}', arm, (0, 0, 0), [((ax - 2.7, 4.6, -2.7), (5.4, 7.8, 5.4), sp)])
        P.add(f'cuff_{n}', arm, (0, 0, 0), [((ax - 2.85, 5.0, -2.85), (5.7, 0.9, 5.7), cuff)])
        P.add(f'wing_{n}', arm, (ax + sx * 2.0, 9.0, 0.8), [((-0.1, -0.1, -0.1), (0.2, 0.2, 0.2), lambda f, x, y, W, H: s1)],
              rot=(0, -sx * 0.4, 0))
        # rising feathers (pointing up, leaning out, stepping outward, tips curling out), the tallest nearest the arm
        for i, (dx, lean, l) in enumerate(((0.0, 0.10, 15.0), (1.5, 0.20, 15.5), (3.0, 0.30, 14.5), (4.3, 0.42, 12.5), (5.4, 0.56, 10.0))):
            fp = feather_plate(w0, w1, w2, seed=180 + i)
            P.add(f'wu_{n}{i}', f'wing_{n}', (sx * dx, 1.0, 0.25 * (i % 2)), [((-1.5, -l, -0.35), (3.0, l + 0.6, 0.7), fp)], rot=(0, 0, sx * lean))
            P.add(f'wut_{n}{i}', f'wu_{n}{i}', (0, -l, 0), [((-1.1, -2.6, -0.3), (2.2, 3.0, 0.6), feather_plate(w0, w1, w2, seed=185 + i))], rot=(0, 0, sx * 0.4))
        # hanging feathers with pale tips, fanning a little out
        for i, (dx, lean, l) in enumerate(((0.0, 0.05, 10.0), (1.5, 0.15, 11.0), (3.0, 0.27, 11.5), (4.4, 0.4, 10.5), (5.6, 0.55, 8.5))):
            fp = feather_plate(w0, w1, w2, tip=wt, seed=190 + i)
            P.add(f'wd_{n}{i}', f'wing_{n}', (sx * dx, -0.6, -0.3 + 0.25 * (i % 2)), [((-1.5, 0, -0.35), (3.0, l, 0.7), fp)], rot=(0, 0, -sx * lean))
        # coverts over the roots, in the sleeve's colour
        P.add(f'wc_{n}', f'wing_{n}', (sx * 2.6, 0, -0.75), [((-3.6, -3.0, -0.4), (7.2, 5.0, 0.8), lambda f, x, y, W, H, s=196 + sx: fur_px(x, y, s, s0, s1, s2))])


def student_parts(cw):
    P = tw.parts(128)
    add_student_lapels(P)
    if cw['kind'] == 'bear':
        add_bear_mask(P, cw)
        add_bear_arm_s(P, cw)
        add_cat_tail(P, cw)
    else:
        add_bird_mask(P, cw)
        add_wings(P, cw)
    return P.s, P.parts


# ===================================================================================================== writing and previews
def write_spec(name, ps, parts):
    ppath = ps.save(os.path.join(TEX, name + '_parts.png'))
    spec = {'texture': f'projectminecraft:textures/entity/ring/{name}_parts.png', 'parts': parts}
    if ps.n != 64 * K:
        spec['sheet'] = ps.n // K
    json.dump(spec, open(os.path.join(A, 'models', 'entity', name + '_parts.json'), 'w'), indent=1)
    return ppath


def preview(skin_path, parts_path, spec_path, out, hide=(), pose=None, views=None):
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
    views = views or [(0, 6), (35, 8), (90, 4), (180, 6), (215, 8)]
    sheet = Image.new('RGB', (420 * len(views), 546))
    for i, (y, pt) in enumerate(views):
        sheet.paste(ph.render(quads, y, pt, scale=11.0, center=(0, 10, 0)), (420 * i, 0))
    sheet.save(out)
    close = Image.new('RGB', (600 * 3, 780))
    for i, (y, pt, c, sc) in enumerate(((0, 4, (0, -3, 0), 34.0), (30, 8, (3, 6, 0), 24.0), (250, 6, (2, 10, 3), 20.0))):
        close.paste(ph.render(quads, y, pt, size=600, scale=sc, center=c), (600 * i, 0))
    close.save(out.replace('.png', '_close.png'))
    return out


def main(preview_on=False, only=None):
    os.makedirs(TEX, exist_ok=True)
    dst = os.path.join(ROOT, 'run-tour', 'gifs')
    for name, cw in STUDENTS.items():
        skin = student_skin(cw).save(os.path.join(TEX, name + '.png'))
        ps, parts = student_parts(cw)
        ppath = write_spec(name, ps, parts)
        print('wrote', name, len(parts), 'parts')
        if preview_on and (only is None or only in name):
            os.makedirs(dst, exist_ok=True)
            print(preview(skin, ppath, os.path.join(A, 'models', 'entity', name + '_parts.json'), os.path.join(dst, 'ring_' + name + '.png')))
    if only in (None, 'rufo', 'suit'):
        rufo_id_suit(False).save(os.path.join(TEX, 'rufo_id_suit.png'))
        rufo_id_suit(True).save(os.path.join(TEX, 'rufo_id_suit_slim.png'))
        print('wrote rufo_id_suit (wide, slim)')
    if only and only != 'rufo':
        return
    skin = rufo_skin().save(os.path.join(TEX, 'rufo.png'))
    ps, parts = rufo_parts()
    ppath = write_spec('rufo', ps, parts)
    print('wrote rufo', len(parts), 'parts')
    if preview_on:
        os.makedirs(dst, exist_ok=True)
        spec = os.path.join(A, 'models', 'entity', 'rufo_parts.json')
        print(preview(skin, ppath, spec, os.path.join(dst, 'ring_rufo.png'), hide=('mask_',)))
        print(preview(skin, ppath, spec, os.path.join(dst, 'ring_rufo_mask.png'), hide=MASK_HIDES, views=[(0, 6), (35, 8), (90, 4)]))
        import preview_humanoid as ph
        print(preview(skin, ppath, spec, os.path.join(dst, 'ring_rufo_walk.png'), hide=('mask_',), pose=ph.POSES['walk'],
                      views=[(20, 6), (90, 4), (320, 8)]))


if __name__ == '__main__':
    main('--preview' in sys.argv, next((a[7:] for a in sys.argv if a.startswith('--only=')), None))
