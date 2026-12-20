"""The Thumb's figures and items (1.5 part 2), painted here after _ref/leiheng (reference only, all painted here):

  lei_heng    Capo IIII of the Thumb: tall and broad, tan, stubble, a cigar; black hair parted in the middle and half tied
              back, one gold strand on his left; the crimson Thumb suit (four gold bars on his left lapel, the gold arrow badge
              on his right chest, a dark shirt open at the neck with gold frog toggles), an ammunition belt, brown gloves; the
              long crimson overcoat over his shoulders as a cape, gold-trimmed and studded, its lower half printed with
              flowers; the dadao in his right hand: a gold-framed red blade on a revolver cylinder with two exhaust pipes, the
              blade on a hinge (dadao_blade turns down to break it open for the reload).
  soldato_a/b a Soldato: crimson fedora with a cream band, black suit and shirt with gold toggles, a short crimson coat over
              the shoulders, a sling across the chest with the round chevron badge (badge_1..3: one part per rank), a bayonet
              rifle with a revolver cylinder. a: a black bob; b: slicked back, a scar by his left eye.
  thumb_gear  the Capo IIII Identity over the player's skin: aviators, the fedora, the coat cape, the cigar, the belt of rounds,
              the dadao.
  items       thumb_badge_1..3, thumb_badge_capo, soldato_rifle, tigermark_round, thumb_thread, thumb_card, tiantui_blade.

Skins are PlayerModel (wide arms) skins declared 64x64 and painted at 128 (two pixels a unit); parts are a JSON spec on their
own sheet (models/entity/<name>_parts.json), as gen_middle.py does. Run: python tools/gen_thumb.py models [--preview]
"""
import json
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_heathcliff as gh  # noqa: E402  (Sheet, box layout, bbmodel writer)
import gen_middle as gm      # noqa: E402  (Parts, preview, Icon)

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..')
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projectminecraft')
TEX = os.path.join(A, 'textures', 'entity', 'thumb')
K = gh.K
Sheet, hexc, sh, mix, noise = gh.Sheet, gh.hexc, gh.sh, gh.mix, gh.noise

# ------------------------------------------------------------------------------------------------- palettes
T_SKIN, T_SKIN_D, T_SKIN_DD, T_SKIN_L = hexc(0xC8967A), hexc(0xAA7A60), hexc(0x7C5442), hexc(0xDAAC90)
P_SKIN, P_SKIN_D, P_SKIN_DD, P_SKIN_L = hexc(0xC2B4AA), hexc(0xA49890), hexc(0x7C716B), hexc(0xD4C8BE)
HAIR, HAIR_D, HAIR_L = hexc(0x1B1719), hexc(0x0E0B0D), hexc(0x3A3540)
STRAND, STRAND_D = hexc(0xE2B04A), hexc(0xA87A22)
CR, CR_D, CR_DD, CR_L, CR_LL = hexc(0x8A1D2E), hexc(0x641220), hexc(0x410A14), hexc(0xAE3245), hexc(0xC9505E)
PRINT, PRINT_D = hexc(0xC24458), hexc(0x761628)
LINING, LINING_L = hexc(0x2A0C12), hexc(0x40141C)
SHIRT, SHIRT_L = hexc(0x2C1B17), hexc(0x463029)
BLK, BLK_D, BLK_L, BLK_LL = hexc(0x1D1A1F), hexc(0x111013), hexc(0x2D2A31), hexc(0x403C45)
GLOVE, GLOVE_L, GLOVE_D = hexc(0x46302A), hexc(0x5E4238), hexc(0x2E1E1A)
SHOE, SHOE_L = hexc(0x231B1D), hexc(0x3C3236)
GOLD, GOLD_L, GOLD_LL, GOLD_D, GOLD_DD = gm.GOLD, gm.GOLD_L, gm.GOLD_LL, gm.GOLD_D, gm.GOLD_DD
BRASS, BRASS_L, TIP, TIP_D = hexc(0xC89A48), hexc(0xE8C474), hexc(0xC42C2C), hexc(0x861A1A)
STEEL, STEEL_L, STEEL_D, STEEL_DD = hexc(0x8E8C94), hexc(0xC8C8D0), hexc(0x55525A), hexc(0x2E2C32)
HAT, HAT_D, HAT_L, BAND, BAND_D = hexc(0x7A1C25), hexc(0x541219), hexc(0x9C3240), hexc(0xE6D8B0), hexc(0xBCAA82)
WOOD, WOOD_D, WOOD_L = hexc(0x6E1E1C), hexc(0x4A1210), hexc(0x8E3430)
EYE_T = hexc(0x4A2A18)
CREAM, CREAM_D = hexc(0xE8DCC0), hexc(0xB8A888)
CIGAR, CIGAR_D, EMBER, ASH = hexc(0x6A3E22), hexc(0x4A2814), hexc(0xFF7A2A), hexc(0x9A9692)


def paisley(x, y, seed, cw=10, ch=12):
    """The flower print: medallions in a staggered grid, each two thin rings round a seed, with a curled tail."""
    row = y // ch
    ox = (cw // 2) if row % 2 else 0
    cx = ((x + ox) // cw) * cw - ox + cw / 2 + (noise(row, (x + ox) // cw, seed) - 0.5) * 2
    cy = row * ch + ch / 2
    d = math.hypot((x - cx) * 1.1, (y - cy) * 0.9)
    tail = abs(math.atan2(y - cy, x - cx) - 0.8) < 0.35 and 3.5 < d < 6
    return abs(d - 2.2) < 0.55 or abs(d - 4.4) < 0.5 or d < 0.8 or tail


def crimson(x, y, seed, printed=False):
    """Satin crimson: soft broad folds running down the cloth (no speckle); the flower print as clean lighter lines."""
    t = 0.55 + 0.22 * math.sin(x * 0.42 + seed * 1.7) + 0.13 * math.sin(y * 0.19 + x * 0.13 + seed)
    c = mix(CR_D, CR, min(1.0, t * 1.5)) if t < 0.66 else mix(CR, CR_L, min(1.0, (t - 0.66) * 2.2))
    if printed and paisley(x, y, seed):
        c = mix(c, PRINT, 0.5 if printed is True else printed)   # (printed: True, or how strongly, 0 to 1)
    return c


def hair_px(x, y, seed):
    t = noise(x // 2, y // 3, seed)
    return HAIR_D if t < 0.3 else (HAIR_L if t > 0.86 else HAIR)


def gold_strand(x, y):
    return STRAND if (x + y) % 3 else STRAND_D


# ===================================================================================================== Lei Heng
# front face, 16x16; x 0 is his right. H hair, h the parting's shadow, G the gold strand (his left)
L_FACE = [  # the Wild Hunt's minimal style: no nose, a small mouth, two-tone eyes, the hair over the top half
    "HHHHHHHHHHGGHHHH",
    "HHHHHHHhhHGGHHHH",
    "HHHHHHhSShGGHHHH",
    "HHHHHhSSSShGHHHH",
    "HHHHhSSSSSShHHHH",
    "HHHhSSSSSSSShHHH",
    "HHhSSSSSSSSSShHH",
    "HHSSSSSSSSSSSSHH",
    "HHBBBSSSSSSBBBHH",
    "HSWWPPSSSSPPWWSH",
    "HSWWIISSSSIIWWSH",
    "HSSSSSSSSSSSSSSH",
    "HsSSSSSSSSSSSSsH",
    "HsSSSSSMMSSSSSsH",
    "HssSSSSSSSSSSssH",
    "sssSSSSSSSSSSsss",
]
L_PAL = {'S': T_SKIN, 's': T_SKIN_D, 'B': HAIR, 'W': hexc(0xECE4DC), 'P': hexc(0x2E1A10), 'I': hexc(0x6E4428), 'M': hexc(0x7A4434)}


def l_head(f, x, y, W, H):
    if f == 'front':
        ch = L_FACE[y][x]
        if ch == 'H':
            return hair_px(x, y, 3)
        if ch == 'h':
            return HAIR_D
        if ch == 'G':
            return gold_strand(x, y)
        return L_PAL[ch]
    if f == 'top':
        return HAIR_D if x in (7, 8) else hair_px(x, y, 1)
    if f == 'bottom':
        return T_SKIN_D
    if f == 'back':
        if 4 <= y <= 6 and 6 <= x <= 9:
            return GOLD_D if y == 5 else HAIR_D                   # the tie of the half-up tail
        return hair_px(x, y, 2)
    return hair_px(x, y, 4 + (f == 'left'))


def l_hat(f, x, y, W, H):
    """The outer head: the hair's volume over the sides and back, framing the face."""
    if f == 'front':
        if y < 2:
            if 6 <= x <= 9:
                return None
            return gold_strand(x, y) if x in (10, 11) else hair_px(x, y, 13)
        if (x <= 1 or x >= 14) and y < 13:
            return hair_px(x, y, 14)
        return None
    if f == 'top':
        return None if x in (7, 8) else hair_px(x, y, 11)
    if f == 'back':
        return hair_px(x, y, 12)
    if f in ('left', 'right'):
        return hair_px(x, y, 16) if (y < 14 and (x < W - 3 or y < 3)) else None
    return None


def jacket_px(f, x, y, W, H, base, dark, light, shirt, shirt_l, skin):
    """A jacket body (16 x 24 px): the shirt's V between the lapels (chest skin at its top if skin), a shadow just outside the
    lapels, satin light down the chest, darker toward the sides; the belt band at the waist."""
    if f == 'top':
        return dark
    if f == 'bottom':
        return mix(dark, BLK_D, 0.5)
    if y >= 21:
        return BLK if y < 23 else base(x, y)
    if f == 'front':
        mid = abs(x - 7.5)
        v = 2.7 - y * 0.18
        if y < 16 and mid < v:
            if skin and y < 4 and mid < 1.4 - y * 0.25:
                return skin
            return shirt_l if x % 3 == 0 else shirt
        if y < 16 and mid < v + 1.1:
            return mix(base(x, y), BLK_D, 0.55)                   # the lapels' shadow
        if y >= 19 and mid < 1.5:
            return shirt                                          # the shirt below the closing
        if x in (7,) and y >= 16:
            return dark
        c = base(x, y)
        if x in (0, 15):
            return mix(c, dark, 0.6)
        if x in (3, 4, 11, 12) and 6 <= y <= 17:
            return mix(c, light, 0.3)
        if y in (17, 18) and (x <= 4 or x >= 11):
            return mix(c, BLK_D, 0.35)                            # under the pocket flaps
        return c
    c = base(x + (20 if f == 'back' else 0), y)
    if f == 'back' and x in (7, 8):
        return mix(c, dark, 0.5)                                  # the back seam
    if f in ('left', 'right') and side_edge(f, x, W) == 0:
        return mix(c, dark, 0.4)
    return c


def side_edge(f, x, W):
    """0 at a side face's back edge."""
    return x if f == 'right' else W - 1 - x


def l_body(f, x, y, W, H):
    return jacket_px(f, x, y, W, H, lambda a, b: crimson(a, b, 6), CR_D, CR_LL, SHIRT, hexc(0x4A3820), T_SKIN)


def l_arm(left):
    def arm(f, x, y, W, H):
        if f == 'top':
            return CR_D
        if f == 'bottom':
            return GLOVE_D
        if y >= H - 4:                                            # brown gloves
            if y == H - 4 and f == 'front':
                return GLOVE_D
            return GLOVE_L if (f == 'front' and y == H - 2 and x % 3 == 1) else GLOVE
        if y in (H - 6, H - 5):
            return GOLD_L if y == H - 6 else GOLD_D              # the cuff's gold band
        ox = {'front': 0, 'left': 8, 'back': 16, 'right': 24}[f] + left * 40
        return crimson(x + ox, y, 9 + left, printed=0.28)      # the sleeves' print, faint
    return arm


def l_leg(left):
    def leg(f, x, y, W, H):
        if f == 'top':
            return CR
        if f == 'bottom':
            return SHOE
        if y >= H - 3:
            return SHOE_L if (y == H - 3 and f == 'front') else SHOE
        if f == 'front' and x == W // 2 - 1 + left:
            return CR_D                                           # the crease
        return crimson(x + left * 13, y, 11 + left)
    return leg


def lei_skin():
    s = Sheet()
    s.box(0, 0, 8, 8, 8, l_head)
    s.box(32, 0, 8, 8, 8, l_hat)
    s.box(16, 16, 8, 12, 4, l_body)
    s.box(40, 16, 4, 12, 4, l_arm(0))
    s.box(32, 48, 4, 12, 4, l_arm(1))
    s.box(0, 16, 4, 12, 4, l_leg(0))
    s.box(16, 48, 4, 12, 4, l_leg(1))
    return s


def add_lei_hair(P):
    def hp(seed):
        return lambda f, x, y, W, H: HAIR_D if f == 'bottom' else hair_px(x, y, seed)

    def side(sx):
        def p(f, x, y, W, H):
            return hair_px(x, y, 33 + sx)
        return p
    P.add('hair_back', 'head', (0, 0, 0), [((-4.3, -8.3, 1.8), (8.6, 10.0, 2.6), hp(31))])
    for name, sx in (('r', -1), ('l', 1)):
        P.add(f'hair_{name}', 'head', (0, 0, 0), [((4.15 if sx > 0 else -4.75, -6.5, -3.6), (0.6, 8.6, 5.2), side(sx))])
    P.add('tail_knot', 'head', (0, -6.0, 4.4), [((-1.0, -1.0, 0), (2.0, 2.0, 1.2),
                                                  lambda f, x, y, W, H: GOLD_D if (f in ('left', 'right') and x == 1) else hair_px(x, y, 35))])


# ===================================================================================================== Soldati
S_FACE_A = [
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHHHHHHHHHHHHHHH",
    "HHhHHHHhHHHHhHHH",
    "HSSSSSSSSSSSSSSH",
    "HSbbbSSSSSSbbbSH",
    "HSSSSSSSSSSSSSSH",
    "HSllllSSSSllllSH",
    "HSSSSSSSSSSSSSSH",
    "SSSSSSSNNSSSSSSS",
    "SSSSSSSSSSSSSSSS",
    "sSSSSSSSSSSSSSSs",
    "sSSSSSMMMMSSSSSs",
    "sSSSSSSSSSSSSSSs",
    "ssSSSSSSSSSSSSss",
    "ssssSSSSSSSSssss",
]
S_FACE_B = [
    "HHHHHHHHHHHHHHHH",
    "HHHHHhHHHHhHHHHH",
    "HSSSSSSSSSSSSSSH",
    "SSSSSSSSSSSSSSSS",
    "SSSSSSSSSSSSSSSS",
    "SSbbbbSSSSbbbbSS",
    "SSSSSSSSSSSSSxSS",
    "SSllllSSSSllllxS",
    "SSSSSSSSSSSSSSxS",
    "SSSSSSSNNSSSSSSS",
    "SSSSSSSSSSSSSSSS",
    "sSSSSSSSSSSSSSSs",
    "sSSSSMMMMMMSSSSs",
    "sSSSSSSSSSSSSSSs",
    "ssSSSSSSSSSSSSss",
    "ssssSSSSSSSSssss",
]
S_PAL = {'S': P_SKIN, 's': P_SKIN_D, 'b': HAIR, 'l': P_SKIN_DD, 'N': P_SKIN_D, 'M': hexc(0x5A403A), 'x': hexc(0xE0B0A8)}


def s_head(variant):
    face = S_FACE_A if variant == 'a' else S_FACE_B

    def head(f, x, y, W, H):
        if f == 'front':
            ch = face[y][x]
            return hair_px(x, y, 3) if ch == 'H' else (HAIR_L if ch == 'h' else S_PAL[ch])
        if f == 'bottom':
            return P_SKIN_D
        if f == 'top':
            return hair_px(x, y, 1)
        if f == 'back':
            return hair_px(x, y, 2) if y < (13 if variant == 'a' else 11) else P_SKIN_D
        edge = x if f == 'left' else W - 1 - x
        if edge < 3 and 6 <= y <= 10:
            return P_SKIN_D if edge == 0 else P_SKIN               # ears
        return hair_px(x, y, 4) if y < (12 if variant == 'a' else 6) else P_SKIN
    return head


def s_body(f, x, y, W, H):
    return jacket_px(f, x, y, W, H, lambda a, b: BLK if (a + b) % 9 else BLK_L, BLK_D, BLK_LL, BLK_D, hexc(0x3A3020), None)


def s_arm(left):
    def arm(f, x, y, W, H):
        if f == 'top':
            return BLK
        if f == 'bottom':
            return P_SKIN_DD
        if y >= H - 3:
            return P_SKIN_D if y == H - 1 else P_SKIN              # bare hands, grey as their faces
        if y == H - 4:
            return BLK_LL
        return BLK if (x + y) % 8 else BLK_L
    return arm


def s_leg(left):
    def leg(f, x, y, W, H):
        if f == 'top':
            return BLK
        if f == 'bottom':
            return SHOE
        if y >= H - 3:
            return GOLD_D if (y == H - 1 and f == 'front') else (SHOE_L if y == H - 3 else SHOE)
        if f == 'front' and x == W // 2 - 1 + left:
            return BLK_D
        return BLK if (x + y) % 9 else BLK_L
    return leg


def soldato_skin(variant):
    s = Sheet()
    s.box(0, 0, 8, 8, 8, s_head(variant))
    s.box(16, 16, 8, 12, 4, s_body)
    s.box(40, 16, 4, 12, 4, s_arm(0))
    s.box(32, 48, 4, 12, 4, s_arm(1))
    s.box(0, 16, 4, 12, 4, s_leg(0))
    s.box(16, 48, 4, 12, 4, s_leg(1))
    return s


# ===================================================================================================== items
Icon = gm.Icon


def line(ic, x0, y0, x1, y1, w, col):
    dx, dy = x1 - x0, y1 - y0
    for y in range(32):
        for x in range(32):
            t = max(0, min(1, ((x - x0) * dx + (y - y0) * dy) / (dx * dx + dy * dy)))
            d = math.hypot(x - (x0 + t * dx), y - (y0 + t * dy))
            if d <= w:
                ic.put(x, y, col(t, d / w) if callable(col) else col)


def item_badge(n):
    ic = Icon()
    if n < 4:
        for y in range(32):
            for x in range(32):
                d = math.hypot(x - 15.5, y - 15.5)
                if d < 11.5:
                    lit = (-(x - 15.5) - (y - 15.5)) / 16
                    c = GOLD_LL if lit > 0.45 else GOLD_L if lit > 0.05 else GOLD if lit > -0.4 else GOLD_D
                    if d > 10.2:
                        c = GOLD_D
                    if 8.2 < d < 9.0:
                        c = GOLD_DD
                    ic.put(x, y, c)
        for k in range(n):                                        # chevrons pointing his left: one per rank
            xx = 15.5 - (n - 1) * 2.4 + k * 4.8
            for y in range(9, 23):
                for x in range(32):
                    v = abs((xx - x) - abs(y - 15.5) * 0.7 + 1.8)
                    if v < 1.1:
                        ic.put(x, y, BLK if v < 0.7 else GOLD_DD)
        ic.outline((50, 30, 8))
        return ic.save(f'thumb_badge_{n}')
    for y in range(5, 28):                                        # the Capo's plate: a crimson tab with four gold bars
        for x in range(9, 23):
            ic.put(x, y, GOLD_D if (x in (9, 22) or y in (5, 27)) else crimson(x, y, 3))
    for k in range(4):
        for x in range(11, 21):
            ic.put(x, 8 + k * 5, GOLD_LL if x < 13 else GOLD_L)
            ic.put(x, 9 + k * 5, GOLD_D)
    ic.outline((40, 8, 12))
    return ic.save('thumb_badge_capo')


def item_rifle():
    """The Soldato's rifle, butt low left: cream butt plate, crimson stock, silver cylinder, the fore-end with gold bands, the
    barrel, the leaf bayonet up to the right."""
    ic = Icon()
    line(ic, 2, 29.5, 3.5, 28, 1.6, CREAM)                                               # the butt plate
    line(ic, 3, 28, 10, 21, 1.9, lambda t, d: WOOD_L if d < 0.35 else (WOOD if d < 0.8 else WOOD_D))
    line(ic, 10, 21, 12, 19, 1.1, WOOD)                                                   # the wrist
    for y in range(15, 22):
        for x in range(10, 17):
            dd = math.hypot(x - 13.2, y - 18.2)
            if dd < 2.4:
                ic.put(x, y, STEEL_L if (y < 18 and dd < 1.8) else (STEEL if dd < 1.8 else STEEL_D))
    line(ic, 15, 16, 22, 9, 1.0, lambda t, d: WOOD_L if d < 0.4 else WOOD)               # the fore-end
    for t in (0.3, 0.85):
        cx, cy = 15 + 7 * t, 16 - 7 * t
        line(ic, cx - 1, cy - 1, cx + 1, cy + 1, 0.6, GOLD_L)                            # its gold bands
    line(ic, 16, 14, 24.5, 5.5, 0.5, STEEL_D)                                            # the barrel
    line(ic, 24.5, 5.5, 25.5, 4.5, 0.8, GOLD)                                             # the bayonet ring
    line(ic, 25.5, 4.5, 30.5, -0.5, 0.75, lambda t, d: STEEL_L if d < 0.4 else STEEL)    # the leaf bayonet
    ic.outline((24, 10, 10))
    return ic.save('soldato_rifle')


def item_round():
    ic = Icon()
    for y in range(32):
        for x in range(32):
            u = (x - y) / 1.414
            v = (x + y - 31) / 1.414                              # along the shell: the tip up-right
            if abs(u) >= 4.6 or not (-13 < v < 14):
                continue
            lit = -u / 4.6
            if v > 8.5:                                           # the red tip, tapering
                if abs(u) > 4.6 * (14 - v) / 5.5:
                    continue
                c = hexc(0xF05A4A) if lit > 0.3 else TIP if lit > -0.4 else TIP_D
            elif v < -10:
                c = GOLD_D if v < -11.5 else (BRASS_L if lit > 0.3 else BRASS)
            else:
                c = BRASS_L if lit > 0.4 else BRASS if lit > -0.3 else GOLD_D
                if abs(math.sin(v * 0.7 + u * 0.35)) > 0.93 and -7 < v < 7:
                    c = BLK                                       # the tiger stripes
            ic.put(x, y, c)
    ic.outline((40, 20, 8))
    return ic.save('tigermark_round')


def item_thread():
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
                c = CR_LL if band > 0.6 else (CR_D if band < -0.5 else CR)
                if abs(math.sin((x * 0.4 + y * 0.9) * 0.9)) < 0.18:
                    c = GOLD_L
                if d > 6.6:
                    c = CR_DD
                ic.put(x, y, c)
    for t in range(10):
        ic.put(19 + t // 2, 21 + t, CR_L if t % 2 else GOLD)
    ic.outline()
    return ic.save('thumb_thread')


def item_card():
    ic = Icon()
    for y in range(2, 30):
        for x in range(7, 25):
            if x in (7, 24) and y in (2, 29):
                continue
            edge = x in (7, 24) or y in (2, 29)
            inner = x in (8, 23) or y in (3, 28)
            ic.put(x, y, GOLD if edge else GOLD_D if inner else sh(crimson(x * 2, y * 2, 90, printed=True), -20 - (y - 2)))
    for y in range(32):                                           # the Thumb's arrow badge
        for x in range(32):
            d = math.hypot(x - 16, y - 12)
            if d < 4.6:
                ic.put(x, y, GOLD_L if d > 3.4 else (BLK if abs((y - 12) - abs(x - 16) * 0.7 + 0.8) < 0.7 else GOLD))
    line(ic, 11, 27, 21, 17, 1.0, lambda t, d: GOLD_L if d < 0.5 else CR)   # a dadao across under it
    for y in range(19, 25):
        for x in range(9, 15):
            if math.hypot(x - 11.5, y - 22) < 1.8:
                ic.put(x, y, STEEL)
    ic.outline((30, 8, 12))
    return ic.save('thumb_card')


def item_blade():
    """The Tiantui Star's Blade, hilt low left: the ring pommel, the wrapped handle, the gunmetal block in its gold rims, then
    the wide curved blade, crimson marbled dark, its spine dark with gold rungs, its edge gold, the point clipped."""
    ic = Icon()
    for y in range(26, 32):
        for x in range(0, 7):
            if abs(max(abs(x - 3), abs(y - 28.5)) - 2.5) < 0.6:
                ic.put(x, y, GOLD_L)                                                      # the square ring pommel
    line(ic, 4, 27, 9, 22, 1.0, lambda t, d: hexc(0x9A2A36) if int(t * 10) % 3 == 0 else hexc(0x6A1420))
    for y in range(17, 25):
        for x in range(8, 16):
            u, v = (x - 11.5 + y - 20.5) * 0.707, (x - 11.5 - (y - 20.5)) * 0.707
            if abs(u) < 2.2 and abs(v) < 1.9:
                ic.put(x, y, GOLD if abs(u) > 1.5 else (hexc(0x5E565A) if v < 0 else hexc(0x3A3438)))
    for y in range(32):
        for x in range(32):
            u = (x - 13) * 0.707 - (y - 18) * 0.707                                      # along the blade
            v = (x - 13) * 0.707 + (y - 18) * 0.707                                      # across it, + toward the edge
            if not 0 <= u <= 17.5:
                continue
            wd = 5.4 + u * 0.14
            lo = -1.6
            if u > 14:                                                                    # the clipped point
                lo = -1.6 + (u - 14) * 1.3
            if lo <= v <= lo + wd - (lo + 1.6):
                if v > wd - 2.6:
                    c = GOLD_L if v > wd - 2.0 else GOLD
                elif v < lo + 0.9:
                    c = GOLD_L if (int(u) % 4 == 1 and u < 14) else hexc(0x2A060C)        # the spine, its rungs
                else:
                    m = math.sin(u * 0.9 + math.sin(v * 1.4 + u * 0.3) * 2.4)
                    c = hexc(0xA8283A) if m > 0.6 else (hexc(0x6A1624) if m > -0.5 else hexc(0x4A0E18))
                ic.put(x, y, c)
    ic.outline((30, 10, 8))
    return ic.save('tiantui_blade')


ITEMS = ('thumb_badge_1', 'thumb_badge_2', 'thumb_badge_3', 'thumb_badge_capo', 'soldato_rifle', 'tigermark_round', 'thumb_thread',
         'thumb_card', 'tiantui_blade', 'thumb_fedora', 'thumb_coat', 'thumb_trousers', 'thumb_shoes')


def item_fedora():
    """The crimson fedora, a little from above: the pinched crown, the cream band, the wide brim curling at the sides."""
    ic = Icon()
    for y in range(32):
        for x in range(32):
            u, v = (x - 15.5) / 14.5, (y - 21.0) / 5.2
            if u * u + v * v < 1:                                   # the brim
                lit = -u * 0.6 - v * 0.8
                c = CR_L if lit > 0.5 else CR if lit > -0.3 else CR_D
                if u * u + v * v > 0.8:
                    c = CR_DD if y > 21 else CR_D
                ic.put(x, y, c)
    for y in range(7, 21):                                          # the crown, narrowing up, a dent down its top
        half = 8.5 - (20 - y) * 0.12
        for x in range(32):
            dx = x - 15.5
            if abs(dx) < half:
                c = CR_L if dx < -half * 0.4 else CR if dx < half * 0.5 else CR_D
                if y in (16, 17, 18):
                    c = CREAM if y < 18 else CREAM_D              # the band
                if y < 9 and abs(dx) < 1.2:
                    c = CR_DD                                     # the pinch
                ic.put(x, y, c)
    ic.outline((30, 6, 10))
    return ic.save('thumb_fedora')


def item_coat():
    """The suit jacket and the cape coat over it: crimson coat open at the front, gold piping and studs down its edges, the
    black jacket and lapels between, a gold-rimmed mantle on each shoulder."""
    ic = Icon()
    for y in range(3, 31):
        for x in range(3, 29):
            dx = abs(x - 15.5)
            flare = 9 + (y - 3) * 0.12                              # the coat flares to the hem
            if dx > flare:
                continue
            if dx < 4.6 - (y > 20) * 0.0 and y < 22:
                if dx < 1.6 and y < 13 - dx * 2:
                    c = CREAM if dx < 0.8 else CREAM_D            # the shirt
                elif dx < 3.4 and y < 16:
                    c = BLK_LL if dx < 2.5 else BLK_D             # the lapels
                else:
                    c = BLK if (x + y) % 5 else BLK_L
                if y == 20:
                    c = BLK_D
                ic.put(x, y, c)
                continue
            edge = abs(dx - 4.6) < 0.8 or abs(dx - flare) < 0.8 or y >= 29
            c = GOLD_L if edge else (CR_L if x < 15 else CR if dx < flare - 2 else CR_D)
            if not edge and abs(dx - 5.9) < 0.6 and y % 4 == 1:
                c = GOLD_LL                                       # studs
            ic.put(x, y, c)
    for sx in (-1, 1):                                              # the mantles
        for y in range(2, 7):
            for x in range(32):
                dx = (x - 15.5) * sx
                if 4.5 < dx < 12.5 - (6 - y) * 0.6:
                    ic.put(x, y, GOLD if y == 6 else (CR_L if y < 4 else CR))
    ic.outline((30, 6, 10))
    return ic.save('thumb_coat')


def item_trousers():
    ic = Icon()
    for y in range(3, 30):
        for x in range(32):
            dx = x - 15.5
            if y < 9:
                ok = abs(dx) < 8.5
            else:
                ok = 1.0 < abs(dx) < 8.5 - (y - 9) * 0.05
            if not ok:
                continue
            c = BLK if (x + y) % 6 else BLK_L
            if y in (3, 4):
                c = BLK_D if y == 4 else BLK_LL                     # the waistband
            if y > 9 and abs(abs(dx) - 4.7) < 0.5:
                c = BLK_D                                           # the creases
            if abs(dx) > 7.4:
                c = BLK_D
            ic.put(x, y, c)
    ic.put(15, 5, GOLD_L)
    ic.put(16, 5, GOLD_L)
    ic.outline((14, 10, 14))
    return ic.save('thumb_trousers')


def item_shoes():
    """A pair of black oxfords from the side, one a step behind the other: the polished upper catching the light along the top,
    the laces, a gold toe cap, the cream sole and heel."""
    ic = Icon()

    def shoe(ox, oy, back):
        for y in range(16):
            for x in range(26):
                # the profile: the heel counter up to the ankle at the back, the vamp sloping down to a rounded toe
                top = 2 if x < 8 else 2 + (x - 8) * 0.42
                toe = x > 21 and (x - 21) ** 2 / 25 + (y - 11.5) ** 2 / 16 > 1 and y < 11.5
                if y < top or y > 14 or toe:
                    continue
                if x < 2 and y < 4:
                    continue
                if y >= 13:
                    c = CREAM_D if y == 14 or x > 7 else CREAM     # the sole, the heel block
                    if 8 <= x <= 10 and y == 14:
                        c = None                                    # the arch
                elif y <= top + 1:
                    c = SHOE_L if not back else SHOE                # light along the top
                elif x > 18 and y > top + 1:
                    c = GOLD_D if y < 12 else SHOE                  # the toe cap's gold
                else:
                    c = SHOE
                if c is None:
                    continue
                if 10 <= x <= 16 and y == int(top + 2) and x % 2 == 0:
                    c = CREAM                                       # the laces
                if x in (8,) and 4 <= y <= 11:
                    c = BLK_D                                       # the quarter's seam
                ic.put(ox + x, oy + y, mix(c, BLK_D, 0.35) if back else c)
    shoe(5, 3, True)
    shoe(1, 14, False)
    ic.outline((12, 8, 10))
    return ic.save('thumb_shoes')


def item_models():
    d = os.path.join(A, 'models', 'item')
    for n in ITEMS:
        if n == 'soldato_rifle':
            continue                                              # (a 3D rifle in hand, the icon in the GUI: written by hand)
        parent = 'handheld' if n in ('soldato_rifle', 'tiantui_blade') else 'generated'
        json.dump({'parent': f'minecraft:item/{parent}', 'textures': {'layer0': f'projectminecraft:item/{n}'}},
                  open(os.path.join(d, n + '.json'), 'w'), indent=2)


# ===================================================================================================== writing it all
def write_spec(name, ps, parts):
    ppath = ps.save(os.path.join(TEX, name + '_parts.png'))
    spec = {'texture': f'projectminecraft:textures/entity/thumb/{name}_parts.png', 'parts': parts}
    if ps.n != 64 * K:
        spec['sheet'] = ps.n // K
    json.dump(spec, open(os.path.join(A, 'models', 'entity', name + '_parts.json'), 'w'), indent=1)
    return ppath


def main(preview=False):
    os.makedirs(TEX, exist_ok=True)
    out = {}
    import gen_thumb_wear as tw
    for name, skin_fn, parts_fn in (('lei_heng', lei_skin, tw.lei_parts),
                                    ('soldato_a', lambda: soldato_skin('a'), lambda: tw.soldato_parts('a')),
                                    ('soldato_b', lambda: soldato_skin('b'), lambda: tw.soldato_parts('b'))):
        skin = skin_fn().save(os.path.join(TEX, name + '.png'))
        ps, parts = parts_fn()
        ppath = write_spec(name, ps, parts)
        bb, _ = gh.write_bbmodel(name, skin, ppath, parts)
        if ps.n != 64 * K:
            m = json.load(open(bb))
            m['textures'][1].update({'width': ps.n, 'height': ps.n, 'uv_width': ps.n // K, 'uv_height': ps.n // K})
            json.dump(m, open(bb, 'w'), separators=(',', ':'))
        out[name] = (skin, ppath)
        print('wrote', name, len(parts), 'parts')
    print('soldato port arms: rifle span', round(tw.port_arms()[2], 2), 'rot', [round(r, 4) for r in tw.port_arms()[1]])
    gps, gparts = tw.gear_parts()
    out['thumb_gear'] = (os.path.join(HERE, 'blockbench', 'preview_player.png'), write_spec('thumb_gear', gps, gparts))
    for fn in (lambda: item_badge(1), lambda: item_badge(2), lambda: item_badge(3), lambda: item_badge(4), item_rifle, item_round,
               item_thread, item_card, item_blade, item_fedora, item_coat, item_trousers, item_shoes):
        fn()
    item_models()
    # the Thumb suit (armor): one sheet for both armor layers (every piece reads its parts off it)
    sps, sparts = tw.suit_parts()
    armor = os.path.join(A, 'textures', 'models', 'armor')
    os.makedirs(armor, exist_ok=True)
    spath = sps.save(os.path.join(armor, 'thumb_suit_layer_1.png'))
    sps.save(os.path.join(armor, 'thumb_suit_layer_2.png'))
    json.dump({'texture': 'projectminecraft:textures/models/armor/thumb_suit_layer_1.png', 'sheet': sps.n // K, 'parts': sparts},
              open(os.path.join(A, 'models', 'entity', 'thumb_suit_parts.json'), 'w'), indent=1)
    out['thumb_suit'] = (os.path.join(HERE, 'blockbench', 'preview_player.png'), spath)
    # the rifle on its own, for the item in hand (the Soldati's rifle exactly)
    rps, rparts = tw.rifle_item_parts()
    write_spec('soldato_rifle_item', rps, rparts)
    print('wrote gear and', len(ITEMS), 'items')
    if preview:
        dst = os.path.join(ROOT, 'run-tour', 'gifs')
        os.makedirs(dst, exist_ok=True)
        for name, (skin, ppath) in out.items():
            tw.preview(name, skin, ppath, os.path.join(A, 'models', 'entity', name + '_parts.json'), os.path.join(dst, f'thumb_{name}.png'))
        sheet = Image.new('RGBA', (len(ITEMS) * 136, 136), (40, 40, 48, 255))
        for i, n in enumerate(ITEMS):
            im = Image.open(os.path.join(A, 'textures', 'item', n + '.png')).convert('RGBA').resize((128, 128), Image.NEAREST)
            sheet.alpha_composite(im, (i * 136 + 4, 4))
        sheet.save(os.path.join(dst, 'thumb_items.png'))


if __name__ == '__main__':
    main('--preview' in sys.argv)
