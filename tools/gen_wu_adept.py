"""The Wu Adept: the horse, built after the user's picture (2026-12-25) the way gen_you_adept.py was (read its header).

python -E tools/gen_adept_models.py --only=wu_adept     the mod's skin, parts sheet and spec
python -E tools/gen_wu_adept.py                         tools/blockbench/wu_adept.bbmodel + .png, standing as in the picture

The rig: limbs are parts (the skin's are see-through), forearms bend, and the guandao is in his LEFT hand:
left_arm > left_forearm > l_hand > guandao, held behind his back with the blade out low at his left.
"""
import math
import numpy as np
import gen_you_adept as ya
from adept_kit import (INK, Rx, Ry, Rz, add, band_paint, begin, along, cone, facing, frame, hexc, local, noise, Plate, smooth, strip, tw)
from gen_you_adept import flat, leaf_paint, ring, Sheet

UNITS = 352
B0, B1, B2, B3 = hexc(0x0D0D0F), hexc(0x161618), hexc(0x212124), hexc(0x303034)
G1, G2, G3, WHT = hexc(0x46464B), hexc(0x66666C), hexc(0x97979D), hexc(0xE9E9EC)
HR, HR_D, HR_L = hexc(0x141C1D), hexc(0x0C1112), hexc(0x243032)


# ------------------------------------------------------------------------------------------------ painters
def plate(seed, notch=False, rivets=((.25, .3), (.75, .3)), streak=.30, edge=G2):
    """A lacquered plate: ink, a worn grey rim, dark streaked face, rivets, its foot cut on a slant or notched."""
    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return INK
        u, t = (x + .5) / W, (y + .5) / H
        end = 1 - (.22 * abs(u - .5) * 2 if not notch else .30 * max(0, 1 - abs(u - .45) * 6))
        if t > end:
            return None
        if x in (0, W - 1) or y == 0 or t > end - 1.0 / H:
            return INK
        for ru, rt in rivets:
            if x == int(ru * W) and y == int(rt * H):
                return G3
        if x in (1, W - 2) or t > end - 2.0 / H:
            return edge if noise(x + y, x - y, seed) > .25 else G1
        return B3 if noise(x, y // 4, seed) < streak else B1 if noise(x, 0, seed) > .4 else B0
    return p


def cloth(seed, lit=.16, hem=.22, base=B0, tongues=2, rim=None):
    """Heavy black cloth: long straight folds, a few of them catching light, the hem cut in uneven points."""
    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return None
        u, t = (x + .5) / W, (y + .5) / H
        k = u * tongues
        end = 1 - hem * abs((k % 1) * 2 - 1) * (.5 + .8 * noise(int(k), 1, seed)) - .06 * noise(x, 2, seed)
        if t > end:
            return None
        if x in (0, W - 1) or t > end - 1.2 / H:
            return INK
        if rim and x in (1, W - 2):
            return rim
        v = noise(x, 0, seed)
        if v < lit and .15 + .3 * noise(x, 5, seed) < t < .95:
            return G2 if v < lit * .3 and .4 < t < .75 else G1 if v < lit * .6 else B3
        return INK if v > .86 else B1 if v > .5 else base
    return p


def mane(seed, w0, tip=.55, base=(INK, B1, B2, B3), nick=.5):
    """A swept lock of horsehair: ink with grey strands running along it, drawn to a point."""
    def half(t):
        return w0 / 2 * (.72 + .28 * math.sin(min(1, t / .3) * math.pi / 2)) * max(0 if t > .99 else .80 / w0, 1 if t < 1 - tip else 1 - ((t - 1 + tip) / tip) ** 1.6)

    def col(t, s, h, x, y):
        k = s / max(h, .1) + .35 * math.sin(t * 7 + seed)
        if abs(k - .15) < .30 - .25 * t:
            return base[3] if noise(x, int(t * 14), seed) > .55 else base[2]
        if abs(k + .55) < .16:
            return base[1]
        return base[0]
    return band_paint(half, col, ink=.35, nick=nick, seed=seed)


# ------------------------------------------------------------------------------------------------ the skin (head, body)
FACE = [                       # 16 x 16, x 0 = his right (the viewer's left)
    '################',
    '################',
    '################',
    '################',
    'hh##h###########',
    'hh#hkk##########',
    'hhsskkkk##k#####',
    'hhsssskkkkggggkh',
    'hhkkkkkkkhk###gh',
    'hHWWkIWshk#gggkh',
    'hhsdkkdssk#gg#kh',
    'hhkssssskkk##kkh',
    'h#wkwwkwwkwwkwk#',
    '##gkogkogkogkgk#',
    '##bkbbkbbkbbkbk#',
    '##bkbbkbbkbbkbk#',
]
FP = {'#': INK, 'k': B0, 'h': HR, 'H': HR_L, 's': hexc(0xE6D8CC), 'd': hexc(0xB7A79C), 'W': hexc(0xF2F2F0), 'I': hexc(0x4A4E52),
      'g': G1, 'w': G3, 'o': WHT, 'b': B2}


def skin():
    s = Sheet(64)

    def head(f, x, y, W, H):
        if f == 'front':
            return FP[FACE[y][x]]
        n = noise(x, y // 5, 31)
        return INK if f == 'bottom' or n < .25 else HR_L if n > .88 else HR if n > .5 else HR_D
    s.box(0, 0, 8, 8, 8, head)
    s.box(16, 16, 8, 12, 4, lambda f, x, y, W, H: INK if noise(x, y // 4, 40) > .35 else B0)
    return s


# ------------------------------------------------------------------------------------------------ parts
def hat():
    add('hat', 'head', (0, -9.3, .3), [((-2.4, -3.5, -2.4), (4.8, 1.4, 4.8), flat(INK)), ((-4.3, -.6, -4.3), (8.6, 1.0, 8.6), flat(INK))], Rz(.13) @ Rx(.10))
    SL = .25

    def lacquer(r, th, f):
        """Great overlapping sheets sweeping round the cone, polished white where the front of each turns to the light."""
        if f == 'bottom':
            return INK if int(th * 12) % 2 else B0
        q = r + .8 * math.sin(th * 2 + 1.1) + .35 * math.sin(th * 5)
        edges = (3.4, 6.4, 9.4, 12.6, 99)
        k = next(i for i, e in enumerate(edges) if q < e)
        lo, hi = ((0,) + edges)[k], edges[k]
        if hi - q < .42:
            return INK
        if k == 0:
            return B2 if noise(int(th * 9), int(r), 3) > .75 else INK
        seam = (th * (4, 6, 8, 9, 11)[k] / (2 * math.pi) + (q - lo) * .11 + k * .37) % 1                      # slanted joints between sheets
        if seam < .05 + .10 / max(r, 1):
            return INK
        lit = max(0.0, math.cos(th - .25)) ** 2
        g = (q - lo) / (min(hi, 14.5) - lo)
        n = tw.vnoise(th * 5 + 40, r * .35 + 9, 7 + k, 1.3)
        if k < 4 and .56 < g < .86 and lit > .25 + .5 * n:
            return WHT if lit > .55 and n < .55 else G3
        if k < 4 and g > .62:
            return G2 if lit > .45 else G1 if n > .4 else B3
        return B3 if n > .62 else B2 if n > .40 else B1 if n > .2 else INK
    cone('hat_brim', 'hat', 3.0, 13.6, SL, 20, 0, lacquer, y=-1.9, rag=.8, seed=5, edge=lambda a: 13.4 + .8 * math.sin(a * 3 + 1))
    cone('hat_top', 'hat', .6, 6.2, .36, 12, .5, lambda r, th, f: lacquer(r + 1.4, th + .5, f), y=-3.0, rag=.5, seed=9)
    # split slats and splinters past the rim
    for i in range(34):
        c = i // 3
        a = c / 11.4 * 2 * math.pi + (i % 3) * .13 + .12 * noise(c, 1, 3)
        side = abs(math.sin(a))
        L = 2.0 + 1.0 * noise(i, 2, 3) + (3.0 * side ** 4 if i % 3 != 2 else .4)
        w = 1.5 if i % 3 == 0 else 1.0
        add(f'splinter_{i}', 'hat', (-12.0 * math.sin(a), 1.45, -12.0 * math.cos(a)),
            [((-w / 2, 0, -L), (w, .25, L), lambda f, x, y, W, H, i=i: INK if f != 'top' or x == 0 or y > H * .7 else G2 if (y < H * .5 and i % 4 == 0) else B2)],
            Ry(a + .55 * (1 if i % 2 else -.4) * noise(c, 3, 3)) @ Rx(SL + .02 + .16 * noise(i, 4, 3)))
    # the slatted fringe over his brow, some slats catching light
    for i in range(16):
        a = (i + .5) / 16 * 2 * math.pi
        L = 2.6 + 1.2 * noise(i, 5, 2) if math.cos(a) < .8 else 1.0 + .5 * (i % 2)
        add(f'fringe_{i}', 'hat', (-6.4 * math.sin(a), -.6, -6.4 * math.cos(a)),
            [((-1.1, 0, -.12), (2.2, L + .8, .24), lambda f, x, y, W, H, i=i: None if f not in ('front', 'back') or (x == W - 1 and y > H * .6) else INK if x in (0, W - 1) or y == H - 1
              else (WHT if x == 1 else G2) if i % 2 == 0 and y > 1 else B2)], Ry(a) @ Rx(.12))
    # torn peaks standing on the sheets' edges
    for i, (r, a, h) in enumerate(((9.5, 1.25, 1.7), (11.6, 1.75, 1.3), (7.0, .95, 1.4), (9.8, -1.3, 1.9), (11.8, -1.7, 1.4), (7.4, -1.0, 1.5), (9.0, 2.6, 1.8), (10.5, -2.6, 1.6), (8.2, 3.3, 1.6))):
        tri = lambda f, x, y, W, H: None if f not in ('front', 'back') or abs(x - W * .4) > (y + 1) * .5 * W / H + .3 else (B3 if x > W * .4 and y > H * .5 else INK)
        add(f'peak_{i}', 'hat', (-r * math.sin(a), -1.9 + r * .247 + .3, -r * math.cos(a)), [((-1.75, -h - .3, -.12), (3.5, h + .5, .24), tri)], Ry(a + math.pi / 2 * (1 if i % 2 else .8)))
    # the horse's ear on the crown, twigs beside it
    ear = Plate(6.0, 3.5, -1.75)
    ear.poly([(0, -1.4), (2.6, -1.7), (6.0, 1.5), (3.6, 1.2), (0, 1.2)], INK).poly([(.6, -.7), (2.6, -.9), (4.3, .6), (2.8, .6), (.6, .5)], B2).poly([(.8, 0), (3.6, .3), (2.8, .7), (.8, .6)], G1)
    add('ear', 'hat', (-1.3, -4.2, -.8), ear.boxes(.3, (-.35, 0, .35)), along((.22, -1, -.05), (1, 0, 0)))
    for i in range(9):
        a, L = i * 2.4, 1.0 + 1.7 * noise(i, 1, 8) ** 2
        add(f'twig_{i}', 'hat', (1.2 + 1.3 * math.sin(a), -4.4 + .5 * (i % 2), .2 + 1.3 * math.cos(a)), [((-.2, -L, -.2), (.4, L, .4), flat(INK))],
            (.9 * math.cos(a), 0, .9 * math.sin(a) + .2))
    # the crown's torn cap and the strips hanging off the rim
    add('crown', 'hat', (.5, -4.0, .2), [((-1.6, -.9, -1.6), (3.2, 1.2, 3.2), lambda f, x, y, W, H: B1 if noise(x, y, 2) > .8 else INK)], (0, .5, .10))

    def tag(f, x, y, W, H):
        if y > H - 1 - 2.2 * noise(x, 0, 4):
            return None
        return B3 if x == W - 2 and .3 < y / H < .7 else B1 if x == W - 3 else INK
    add('tag_l', 'hat', (10.6, .8, -2.2), [((-1.25, 0, -.25), (2.5, 8.5, .5), tag)], Rx(-.13) @ Rz(-.13))
    ya.SWAY['tag_l'] = ((2, 0, 2.5), .4)
    add('tag_r', 'hat', (-10.2, .6, -2.0), [((-.75, 0, -.25), (1.5, 2.4, .5), lambda f, x, y, W, H: B3 if x == 1 else INK),
                                             ((-.5, 2.2, -.15), (1.2, 2.2, .3), lambda f, x, y, W, H: None if f in ('front', 'back') and x < y * W / H - .5 else INK)], Rx(-.13) @ Rz(-.05))


def hair():
    def lock(seed, end=.0):
        def p(f, x, y, W, H):
            if f in ('top', 'bottom'):
                return HR_D
            if y >= H - 1 - int(6 * noise(x, 3, seed)):
                return None
            return INK if (x + seed) % 4 == 0 else HR_L if noise(x, y // 6, seed) > .84 else HR if noise(x, y // 5, seed) > .4 else HR_D
        return p
    add('hair', 'head', (0, 0, 0), [((-4.5, -8.0, 1.0), (9.0, 9.0, 3.5), lock(1)), ((-4.55, -8.0, -4.4), (1.4, 9.5, 5.6), lock(2)), ((3.4, -8.0, -4.3), (1.15, 8.5, 5.5), lock(3))])
    for i, (x, w, L, rz) in enumerate(((-4.4, 1.5, 9.0, .03), (-3.1, 1.0, 3.0, .04), (-.9, 1.0, 2.6, -.10), (-.1, 1.0, 4.4, .30), (1.4, 1.5, 3.0, .10), (3.4, 1.0, 6.4, -.05))):
        add(f'bang_{i}', 'head', (x + w / 2, -7.6, -4.4), [((-w / 2, 0, -.3), (w, L, .5), lock(5 + i))], (-.03, 0, rz))
    # the long hair: a fall down his back, locks blown out at his right
    hc = (HR_D, HR, HR, HR_L)
    fall = [(-3.2, 1.6, .10), (-1.1, 2.2, .02), (1.1, 1.8, -.04), (3.1, .9, -.12)]
    for i, (x, dy, lean) in enumerate(fall):
        pts = smooth([(x, -2, 4.4), (x * 1.1, 3, 5.2), (x * 1.2 - lean * 9, 8, 5.8), (x * 1.3 - lean * 20, 12.5 + dy, 6.4)], 1)
        strip(f'mane_{i}', 'head', pts, (0, 0, 1), 3.5, mane(20 + i, 3.5, .5, hc), sway=.8)
    for i, (pts, w) in enumerate((([(-4.3, -4, -2.6), (-5.6, 1, -3.0), (-7.4, 5.5, -2.8), (-8.6, 9.0, -2.2), (-8.0, 12.6, -1.8)], 2.5),
                                  ([(-4.6, -4, -.6), (-6.2, 1, -.6), (-7.0, 6, -1.0), (-6.6, 11.0, -1.4)], 3.0),
                                  ([(-4.4, -4, 1.6), (-6.4, 1, 2.2), (-8.4, 5, 2.6), (-9.8, 9, 2.4), (-10.0, 12.0, 2.0)], 2.5),
                                  ([(4.4, -4, .8), (5.4, 0, 1.8), (6.0, 4, 2.6), (5.6, 8.0, 3.2)], 2.5))):
        strip(f'lock_{i}', 'head', smooth(pts, 1), (-.45 if i < 3 else .45, 0, -.9), w, mane(30 + i, w, .55, hc), sway=.9)


def clothes():
    # the plated scarf: two wound turns of overlapping scales, the pointed collar standing at his right
    def scales(seed, step, bright):
        def p(f, x, y, W, H):
            if f in ('top', 'bottom'):
                return B1 if (x + y) % 5 else INK
            if y in (0, H - 1):
                return INK
            a = x + {'front': 0, 'left': 5, 'back': 2, 'right': 3}[f] + seed
            k = a + abs(y - H * .45) * .8
            if int(k) % step == 0:
                return INK
            n = tw.vnoise(a, y * 1.1, seed, 3.8) + (.22 if f == 'front' and .40 < x / W < .75 else -.16) * bright
            return G3 if n > .74 else G2 if n > .55 else G1 if n > .36 else B3
        return p
    add('scarf_a', 'body', (.3, .2, -.1), [((-4.6, -1.1, -4.9), (9.2, 2.2, 9.4), scales(3, 7, .8))], (.05, 0, -.18))
    add('scarf_b', 'body', (0, 2.0, -.1), [((-5.1, -1.5, -5.3), (10.2, 3.0, 10.0), scales(8, 8, 1.0))], (.10, 0, -.20))
    add('scarf_c', 'body', (-2.9, 2.9, -4.5), [((-4.6, -1.4, -.7), (6.4, 2.8, 1.2), scales(14, 7, -.6))], (.05, 0, .82))
    for i, (x, y, rz, L) in enumerate(((-4.5, -1.4, -.55, 4.0), (-5.3, .8, -.8, 4.5))):
        add(f'collar_{i}', 'body', (x, y, -3.6 - .5 * i), [((-1.25, -L, -.3), (2.5, L, .6), lambda f, x, y, W, H: None if f in ('front', 'back') and x > W * .5 + y * .8 else
            INK if x in (0, W - 1) or y == 0 or f not in ('front', 'back') or x > W * .5 + y * .8 - 1 else B3 if x > 1 else G1)], (-.1, .2, rz))
    # coat, then the little riveted breast plates and the pointed tail of the last one
    add('coat', 'body', (0, 0, 0), [((-4.6, .2, -2.6), (9.2, 8.2, 5.4), cloth(41, .14, 0.0))])
    add('breast_1', 'body', (0, 2.2, -2.9), [((-2.0, 0, -.25), (4.0, 2.4, .5), plate(3, True))], (-.10, 0, 0))
    add('breast_2', 'body', (0, 4.0, -3.1), [((-2.3, 0, -.25), (4.6, 2.6, .5), plate(4, True, ((.2, .35), (.55, .3), (.85, .35))))], (-.13, 0, 0))

    def pointed(f, x, y, W, H):
        if f not in ('front', 'back'):
            return None if f == 'bottom' else INK
        end = H - 2.6 * abs((x + .5) / W * 2 - 1) - .2
        if y > end:
            return None
        return INK if x in (0, W - 1) or y == 0 or y > end - 1 else G2 if y > end - 2.2 else (B0, B3, B1, B0, G1, B1, B0, B3, B1, B0)[x % 10]
    add('breast_3', 'body', (0, 5.8, -3.45), [((-2.5, 0, -.25), (5.0, 4.0, .5), pointed)], (-.18, 0, 0))
    # the skirt: a ragged ink underskirt, long pleated panels over it, an apron, straight strips showing under the hem
    ring('under', 'body', 7.4, 4.2, 2.7, 14, .5, 5.0, 12.0, .26, lambda i, a: cloth(60 + i, .0, .16, INK, 4), vary=.10)

    def panel(i, a):
        return cloth(80 + i * 3, .34 if math.cos(a) > -.2 else .16, .26, B0, 1 + i % 2, B2 if i % 2 else None)
    ring('panel', 'body', 6.6, 4.7, 3.0, 12, .5, 5.5, 13.0, .37, panel, skip=lambda a: math.cos(a) > .9, vary=.16)
    ring('over', 'body', 6.2, 5.1, 3.3, 9, .5, 5.0, 11.0, .50, lambda i, a: cloth(120 + i, .30, .30, B1, 1), skip=lambda a: math.cos(a) > .5, vary=.22)
    add('apron', 'body', (0, 8.6, -3.7), [((-3.0, 0, -.12), (6.0, 9.6, .24), lambda f, x, y, W, H: None if f not in ('front', 'back') or y > H - 1 - 3.5 * abs((x % 6) / 5 * 2 - 1) else
                                           INK if x in (0, W - 1) or x % 6 == 0 else G1 if x % 6 == 3 and y > H * .3 + (x % 5) else B1)], (-.24, 0, 0))
    for i, (x, L, w, yaw) in enumerate(((-3.9, 11.4, 2.0, .28), (3.0, 12.2, 2.5, -.16))):
        add(f'under_strip_{i}', 'body', (x * .8, 8.4, -3.5), [((-w / 2, 0, -.12), (w, L, .24), lambda f, x, y, W, H: None if f not in ('front', 'back') else INK if x in (0, W - 1) or y > H - 2 else
                                                        G2 if y > H - 4 else G1 if x == 1 else B3 if x == W - 2 else B1)], Ry(yaw) @ Rx(-.30))

    for i, (sx, yaw, tl, w, L) in enumerate(((-1, .62, .36, 5.0, 12.4), (1, .62, .34, 5.5, 13.2), (1, .20, .29, 4.5, 11.2), (-1, .22, .29, 4.0, 10.8))):
        add(f'flank_{i}', 'body', (sx * (4.4 if yaw > .5 else 3.6), 6.8, -2.7 if yaw > .5 else -3.4), [((-w / 2, 0, -.12), (w, L, .24), cloth(151 + i * 7, .42, .26, B0, 1 + (i == 1), B3))],
            Ry(-sx * yaw) @ Rx(-tl))

    # the two long lapels of slanted plates, collar to knee
    def lapel(sx, off):
        def p(f, x, y, W, H):
            if f not in ('front', 'back'):
                return INK
            u = x if sx > 0 else W - 1 - x
            k = y + off - u * .8 + 40
            if x in (0, W - 1) or int(k) % 7 == 0:
                return INK
            j, wear = int(k) // 7, (y + off) / 38
            if u == 1 or (u == 2 and noise(j, 1, sx) > .5):
                return G2 if wear < .75 else G1
            return (G2 if noise(j, u, 3) > .80 and wear < .4 else G1 if noise(j, u // 2, 5) > .3 else B3) if wear < .42 + .2 * noise(j, 2, sx) else B3 if u < 4 else B2
        return p

    def lapel_end(sx, off):
        q = lapel(sx, off)

        def p(f, x, y, W, H):
            u = x if sx > 0 else W - 1 - x
            end = H - 1 - (u if sx < 0 else W - 1 - u) * .8
            return None if y > end else INK if y > end - 1 else q(f, x, y, W, H)
        return p
    for sx, s in ((-1, 'r'), (1, 'l')):
        add(f'lapel_{s}1', 'body', (sx * 2.3, 1.6, -3.35), [((-1.4, 0, -.2), (2.8, 5.8, .4), lapel(sx, 0))], facing((sx * .16, 1, -.10), (sx * .12, 0, -1)))
        add(f'lapel_{s}2', f'lapel_{s}1', (0, 5.5, 0), [((-1.5, 0, -.2), (3.0, 11.0, .4), lapel_end(sx, 11))], (-.26, 0, -sx * .07))

    # the horse in thin pale lines on the coat's right skirt
    art = ['.......g', '......gg', '.....g.g', '...gg..g', '..g...g.', '..g.g.g.', '.g....g.', '.g...g..', 'g....g..', 'g...g...', 'g...g...', '.ggg....']
    add('sign', 'flank_0', (-.2, 5.2, -.25), [((-2.0, 0, -.12), (4.0, 6.0, .24), lambda f, x, y, W, H: G2 if f == 'front' and art[y][x] == 'g' else None)], (0, 0, 0))


def tail():
    # the horse's tail: out behind his right hip, down, up, and over into hooks
    main = smooth([(-.5, 9.5, 4.0), (-4, 13.0, 8.0), (-9.0, 15.6, 10.0), (-14.0, 15.4, 10.6), (-17.2, 12.0, 10.6), (-17.6, 7.6, 10.2), (-19.6, 5.2, 9.8), (-23.0, 5.6, 9.4), (-24.6, 9.0, 9.0)], 2)
    strip('tail_a', 'body', main, (0, -.10, -1), 6.5, mane(1, 6.5, .60), lap=1.0, sway=.7)
    back = [p + np.array((1.0, -.9, .7)) for p in main[:-3]]
    strip('tail_b', 'body', back, (0, .1, -1), 5.5, mane(2, 5.5, .6), lap=1.0, sway=.7)
    side = [p + np.array((.6, .9, .3)) for p in main[:-4]]
    strip('tail_c', 'body', side, (.15, -1, -.1), 4.5, mane(3, 4.5, .6), lap=1.0, sway=.7)
    hooks = [([(-1, 10, 4.4), (-5.5, 10.2, 7.4), (-9.0, 8.6, 8.4), (-11.4, 6.6, 8.6), (-13.8, 8.0, 8.4), (-13.0, 10.6, 8.0)], 4.0),
             ([(-13, 15.4, 10.2), (-16.4, 17.6, 9.8), (-19.6, 17.6, 9.4), (-21.4, 19.4, 9.0), (-20.4, 21.6, 8.8)], 3.0),
             ([(-5, 13.6, 8.0), (-8.0, 17.4, 8.2), (-11.6, 20.0, 8.0), (-14.4, 19.6, 7.6), (-15.6, 18.0, 7.4)], 4.0),
             ([(-2, 12.5, 6.0), (-4.4, 17.0, 7.0), (-5.0, 20.6, 7.2), (-3.4, 22.8, 7.2)], 3.5),
             ([(-17.4, 8.4, 10.2), (-16.4, 4.8, 9.8), (-18.4, 2.6, 9.4), (-20.6, 3.2, 9.2)], 2.5),
             ([(-14.6, 14.6, 10.0), (-12.2, 11.8, 9.6), (-11.4, 9.6, 9.2)], 2.0)]
    for i, (pts, w) in enumerate(hooks):
        strip(f'hook_{i}', 'body', smooth(pts, 2), (0, -.08, -1), w, mane(10 + i, w, .7), lap=.7, sway=.9)


def limbs():
    metal = lambda f, x, y, W, H: INK if f in ('left', 'right') and x in (0, W - 1) else B1 if noise(x, y // 3, 3) > .35 else B2 if noise(x, y, 4) > .6 else INK
    claw = lambda f, x, y, W, H: INK if y >= H - 1 else G2 if x == 0 else B2
    for side, sx in (('right', -1), ('left', 1)):
        arm, leg, s = side + '_arm', side + '_leg', side[0]
        cx = sx * 1.0
        add(f'{s}_upper', arm, (0, 0, 0), [((cx - 1.6, -1.8, -1.6), (3.2, 6.6, 3.2), metal)])
        fore = f'{side}_forearm'
        add(fore, arm, (cx, 4.4, 0), [((-1.4, -.5, -1.4), (2.8, 5.0, 2.8), metal)])

        # plates climbing the outside of the arm, each standing off it like a row of fins
        def fin(seed, out0=None):
            def p(f, x, y, W, H):                                     # y 0 = its rooted lower end, H = the free, torn top
                if f not in ('front', 'back'):
                    return None
                end = H - 1 - (abs(x - (W - 1) / 2) * .5 if out0 is None else x if out0 else W - 1 - x) * .55
                if y > end:
                    return None
                if x in (0, W - 1) or y == 0 or y > end - 1:
                    return INK
                if (x, y) == (W // 2, 3):
                    return G3
                return G2 if y > end - 2 else G1 if x == (1 if out0 else W - 2) else B2 if noise(x, 1, seed) > .7 else B0
            return p
        for j, (up, y, L, w, o) in enumerate(((arm, .4, 3.2, 3.5, .30), (arm, 2.4, 3.6, 4.0, .36), (arm, 4.6, 4.4, 4.0, .42), (fore, 2.0, 4.2, 4.0, .42), (fore, 4.0, 3.8, 3.5, .36))):
            bx = (cx if up == arm else 0) + sx * 1.65
            add(f'{s}_fin_{j}', up, (bx, y, 0), [((-1.6, 0, -.15), (3.2, L, .3), fin(j + sx))], facing((sx * o, -.92, 0), (sx, o, 0)))
            for z in (-1, 1):
                add(f'{s}_wing_{j}{"ab"[z > 0]}', up, (bx - sx * 1.0, y + .2, z * 1.85), [((-1.5, 0, -.12), (3.0, L - .2, .24), fin(j + 7, sx * z < 0))],
                    facing((sx * o, -.95, z * .10), (sx * .22, .12, z)))
        # the plated gauntlet, long steel nails
        add(f'{s}_hand', fore, (0, 4.4, 0), [((-1.15, 0, -1.5), (2.3, 2.0, 3.0), metal), ((-1.35, -.3, -1.7), (2.7, 1.0, 3.4), lambda f, x, y, W, H: G2 if y == 1 else INK)])
        if side == 'right':
            for i in range(4):
                z = -1.2 + i * .8
                add(f'r_finger_{i}', 'r_hand', (0, 1.9, z), [((-.35, 0, -.35), (.7, 1.3, .7), metal)], (.06 * (i - 1.5), 0, -.20))
                add(f'r_claw_{i}', f'r_finger_{i}', (0, 1.2, 0), [((-.3, 0, -.25), (.6, 1.0, .5), claw), ((-.15, .9, -.15), (.3, .9, .3), flat(G1))], (0, 0, -.40))
            add('r_thumb', 'r_hand', (.5, .7, -1.6), [((-.35, 0, -.35), (.7, 1.4, .7), metal), ((-.2, 1.2, -.2), (.4, 1.0, .4), flat(G1))], (-.45, 0, -.25))
        else:
            for i in range(4):
                add(f'l_finger_{i}', 'l_hand', (-1.15, .55, -1.35 + i * .82), [((-.45, 0, -.34), (.8, 1.7, .68), metal), ((.1, 1.45, -.25), (1.5, .55, .5), lambda f, x, y, W, H: G3 if y == 0 else G1)])
            add('l_thumb', 'l_hand', (1.0, .8, -1.7), [((-.35, 0, -1.4), (.7, .6, 1.8), lambda f, x, y, W, H: G2 if f == 'top' else B2)], (.15, .35, 0))
        # horse legs: lean shank, three strapped plates down the pastern, a hoof with a pale worn line
        add(f'{s}_thigh', leg, (0, 0, 0), [((-1.6, 0, -1.6), (3.2, 6.2, 3.2), flat(INK))])
        shin = f'{side}_shin'
        add(shin, leg, (0, 5.6, 0), [((-.95, 0, -.95), (1.9, 4.2, 1.9), lambda f, x, y, W, H: G1 if x == W - 1 and f == 'front' else B1 if x % 3 == 1 else INK)])

        def hoof(f, x, y, W, H):
            if f == 'bottom':
                return INK
            if f == 'top':
                return B0
            return (G3 if f != 'back' else G1) if y == H - 2 and 0 < x < W - 1 else INK
        foot = f'{side}_hoof'
        add(foot, shin, (0, 3.6, 0), [((-1.1, 0, -1.3), (2.2, 1.5, 2.6), metal), ((-1.35, 1.1, -2.2), (2.7, .9, 3.8), lambda f, x, y, W, H: B2 if f == 'front' and y == 0 else INK),
                                      ((-1.6, 1.75, -2.9), (3.2, 1.05, 4.7), hoof)])
        for j, (up, y, z, w) in enumerate(((shin, 1.5, -1.1, 2.4), (shin, 2.8, -1.3, 2.6), (foot, .5, -1.8, 2.8))):
            add(f'{s}_strap_{j}', up, (0, y, z), [((-w / 2, 0, -.2), (w, 1.7, .4), plate(j + 11, False, ((.3, .45), (.7, .45))))], (-.28, 0, 0))


def guandao():
    """82 units, butt to tip: a shaft like twisted thorn, a plume at the collar, the great riveted blade."""
    BUTT, ROOT, SC = 31.0, 19.0, 29.45
    # crop pixels of the picture's own weapon -> units along and across its axis, the root at the collar
    L = lambda *pts: local(pts, (575, 440), 12.7, SC)
    edge = L((575, 408), (655, 455), (675, 455), (690, 413), (735, 478), (760, 485), (765, 468), (840, 522), (890, 513), (935, 520), (1005, 515), (1048, 540), (1120, 555), (1208, 550), (1212, 562),
             (1296, 562), (1306, 550), (1530, 503), (1440, 590), (1290, 678), (1290, 655), (1160, 722), (1118, 700), (1065, 724), (960, 665), (850, 612), (755, 615), (680, 535), (600, 567), (606, 525), (540, 480))
    lo, hi = min(v for _, v in edge) - .3, max(v for _, v in edge) + .3
    n = max(u for u, _ in edge)
    LEN, V0, WID = math.ceil(n * 2) / 2 + .5, math.floor(lo * 2) / 2, math.ceil((hi - math.floor(lo * 2) / 2) * 2) / 2

    def draw(detail):
        b = Plate(LEN, WID, V0).poly(edge, INK)
        if not detail:
            return b
        b.poly(L((760, 600), (850, 592), (925, 625), (1065, 708), (1118, 690), (1160, 706), (1290, 645), (1290, 625), (1160, 672), (1060, 668), (930, 598), (850, 570)), G1)        # the ground bevel
        b.poly(L((1316, 655), (1316, 628), (1420, 565), (1500, 516), (1440, 575)), G2)
        for q in (((900, 535), (980, 525), (1030, 545), (940, 565)), ((1150, 575), (1200, 562), (1180, 620)), ((860, 555), (920, 560), (915, 600)), ((1045, 575), (1110, 565), (1070, 615)),
                  ((1215, 575), (1285, 572), (1225, 620)), ((790, 520), (835, 545), (800, 552))):
            b.poly(L(*q), B3)
        for q in (((640, 512), (690, 505), (740, 545), (785, 588)), ((690, 435), (662, 485)), ((735, 545), (770, 515), (780, 555), (848, 556)), ((850, 545), (925, 618), (960, 572), (1035, 562)),
                  ((925, 612), (1065, 690), (1115, 684)), ((985, 588), (1050, 634), (1120, 566)), ((1145, 636), (1200, 562)), ((1145, 640), (1186, 662), (1300, 566)), ((1160, 704), (1290, 640)),
                  ((760, 602), (850, 590)), ((1316, 650), (1450, 548), (1360, 562))):
            b.line(L(*q), hexc(0xA9A9AF))
        b.line(L((1300, 556), (1291, 672)), INK)
        for q in ((685, 483), (618, 476), (790, 508), (795, 536), (1047, 616), (1268, 592), (1328, 594)):
            b.dot(*L(q)[0], WHT)
        return b
    body, face = draw(False), draw(True)
    z0 = -ROOT
    lay = [((x - .1, V0, z0 - LEN), (.2, WID, LEN), im.paint()) for x, im in ((-.55, face), (0, body), (.55, face))]

    def thorn(seed):
        """One length of the shaft, wrung: a facet crossing it, its corners breaking the outline."""
        def p(f, x, y, W, H):
            if f not in ('left', 'right'):
                return None
            t = ((x if f == 'left' else W - 1 - x) + .5) / W
            v = (y + .5) / H * 2 - 1
            h = .42 + .58 * (1 - abs(t * 2 - 1)) ** .8
            if (v < 0 and -v > h * (1 if t < .55 else .7)) or (v > 0 and v > h * (.75 if t < .45 else 1)):
                return None
            d = v - (t * 1.6 - .8)
            return G1 if abs(d) < .22 and .2 < t < .8 else B3 if 0 < d < .55 and .15 < t < .8 else INK
        return p
    core = lambda f, x, y, W, H: B1 if noise(x, y, 6) > .7 else INK
    add('guandao', 'l_hand', (0, 1.3, 0), [((-.5, -.5, -ROOT), (1.0, 1.0, ROOT + BUTT - 5.5), core)] + lay
        + [((-.75, -1.0, z0 - 7.5), (1.5, 2.2, 8.0), lambda f, x, y, W, H: INK if (x + y) % 7 else B2), ((-.42, -.4, z0 - 24), (.84, 3.0, 17.0), flat(INK))])
    k, z = 0, -ROOT + .6
    while z < BUTT - 6:
        if not -2.0 < z + 2.2 < 2.0:
            for r in (0, 1):
                w = 3.0 + (.5 if k % 2 else 0) + (.5 if z < -10 else 0)
                add(f'thorn_{k}{"ab"[r]}', 'guandao', (0, 0, z), [((-.12, -w / 2, 0), (.24, w, 4.5), thorn(k))], (0, 0, r * math.pi / 2 + .35 * (k % 3 - 1)))
        k, z = k + 1, z + 3.9
    tip = Plate(6.5, 3.0, -1.5).poly([(0, -.7), (1.6, -1.4), (6.2, 0), (1.6, 1.4), (0, .7)], INK).poly([(1.4, -.5), (4.6, 0), (1.4, .5)], G1).line([(.6, 0), (5.0, 0)], G3)
    add('butt', 'guandao', (0, 0, BUTT - 5.5), tip.boxes(0, (-.25, .25)), (0, math.pi, 0))
    add('butt_x', 'butt', (0, 0, 0), tip.boxes(0, (0,)), (0, 0, math.pi / 2))
    spur = Plate(5.0, 4.0, -2.0).poly([(0, -1.4), (2.0, -.8), (4.8, 1.8), (1.6, 1.2), (0, 1.2)], INK).poly([(.6, -.6), (2.0, 0), (2.6, .7), (.8, .6)], B3)
    add('spur', 'guandao', (0, .6, -ROOT + .4), spur.boxes(0, (-.3, .3)), (.9, math.pi, 0))
    # the plume: horsehair blown back over the shaft
    P = lambda *pts: [(0, v, z0 - u) for u, v in L(*pts)]
    for i, (pts, w, x) in enumerate(((P((570, 425), (560, 350), (520, 270), (440, 215), (330, 185), (210, 150), (100, 45)), 4.5, 0), (P((568, 400), (548, 310), (470, 240), (350, 190), (250, 150), (155, 35)), 4.0, .45),
                                     (P((560, 420), (520, 330), (430, 255), (300, 215), (180, 205), (90, 155)), 4.0, -.45), (P((555, 420), (500, 340), (420, 290), (320, 292), (240, 262)), 3.0, .2),
                                     (P((572, 400), (572, 310), (535, 215), (465, 158)), 3.0, -.2))):
        strip(f'plume_{i}', 'guandao', smooth([(x, y, z) for _, y, z in pts], 1), (-1, 0, .02), w, mane(40 + i, w, .55, (INK, B2, B3, G1)), lap=.8, sway=1.0)


def horse():
    """For the Vanguard Charge: the horse behind his own two legs (his become its forelegs). Hidden otherwise."""
    add('horse', 'body', (0, 12.0, 1.0), [((-3.4, -2.6, -1.5), (6.8, 7.0, 21.0), lambda f, x, y, W, H: INK if noise(x, y // 3, 5) > .3 else B0)])
    # its caparison: long black pleats down both sides and over the rump
    for sx in (-1, 1):
        for i in range(10):
            z = -1.6 + i * 2.35
            for j, (dy, L, t, w) in enumerate(((-2.9, 11.6, .24, 3.5), (-2.6, 10.0, .36, 3.0))):
                add(f'drape_{"rl"[sx > 0]}{i}{"ab"[j]}', 'horse', (sx * (3.1 + .3 * j), dy, z + j * 1.1), [((-w / 2, 0, -.12), (w, L + 1.8 * noise(i, j, 7) + (1.2 if i > 6 else 0), .24), cloth(200 + i * 3 + j, .26, .28, B0 if j else INK, 2, B3 if i % 3 == 0 else None))],
                    Ry(-sx * math.pi / 2) @ Rx(-t) @ Ry(.12))
    for i, x in enumerate((-2.6, -.9, .9, 2.6)):
        add(f'rump_{i}', 'horse', (x, -2.8, 19.4), [((-1.5, 0, -.12), (3.0, 11.5 + noise(i, 1, 2), .24), cloth(260 + i, .2, .3, B0, 2))], Ry(math.pi + x * .12) @ Rx(-.40))
    add('back_cloth', 'horse', (0, -3.0, 0), [((-3.3, -.2, -1.0), (6.6, .5, 20.6), lambda f, x, y, W, H: INK if x in (0, W - 1) or noise(x, y // 6, 3) > .75 else B3 if noise(x, y // 5, 4) > .8 else B1)])

    def saddle(seed):
        def p(f, x, y, W, H):
            if f not in ('front', 'back'):
                return None
            u = abs((x + .5) / W * 2 - 1)
            end = 1 - .34 * u ** 1.5
            t = (y + .5) / H
            if t > end:
                return None
            if x in (0, W - 1) or y == 0 or t > end - 1.0 / H:
                return INK
            return G3 if x in (1, W - 2) or t > end - 2.1 / H or y == 1 else B3 if noise(x, y // 2, seed) > .7 else B0
        return p
    for sx in (-1, 1):
        for r in range(3):
            for c in range(3):
                add(f'saddle_{"rl"[sx > 0]}{r}{c}', 'horse', (sx * (3.75 + .5 * r), -3.0 + r * 2.0, 7.2 + c * 3.3 + (r % 2) * 1.2), [((-1.75, 0, -.15), (3.5, 3.6, .3), saddle(r * 3 + c))], Ry(-sx * math.pi / 2) @ Rx(-.32))
    metal = lambda f, x, y, W, H: INK if x in (0, W - 1) else B1 if noise(x, y // 3, 3) > .4 else B0
    for s, sx in (('r', -1), ('l', 1)):
        add(f'h_thigh_{s}', 'horse', (sx * 2.2, 1.4, 17.2), [((-1.5, -.5, -2.0), (3.0, 6.4, 4.0), metal)])
        add(f'h_shank_{s}', f'h_thigh_{s}', (0, 5.4, .4), [((-.9, -.4, -.95), (1.8, 3.9, 1.9), metal), ((-1.2, .8, -1.3), (2.4, 1.5, .5), plate(5 + sx))])
        add(f'h_hoof_{s}', f'h_shank_{s}', (0, 3.2, 0), [((-1.1, -.2, -1.2), (2.2, 1.2, 2.4), metal), ((-1.55, .9, -2.2), (3.1, 1.1, 4.2), lambda f, x, y, W, H: INK if f in ('bottom', 'top') else G3 if y == H - 2 and 0 < x < W - 1 else INK)])
    for k, (off, w, sd) in enumerate((((0, 0, 0), 6.0, 71), ((1.6, .8, -.6), 5.0, 72), ((-1.5, 1.2, -.4), 4.5, 73))):
        pts = [np.array(p, float) + off for p in ((0, -1.6, 18.6), (0, -4.6, 21.6), (.6, -6.6, 25.4), (1.0, -5.6, 29.4), (1.0, -1.6, 32.4), (.4, 3.4, 33.4), (.8, 7.6, 35.4))]
        strip(f'htail_{"abc"[k]}', 'horse', smooth(pts, 2)[:13 - k * 2], (1, 0, .02), w, mane(sd, w, .6), lap=1.0, sway=.8)


# ------------------------------------------------------------------------------------------------ pose, writing
def pose():
    """The picture's stance: the guandao slung low behind him in his left hand, the right hand open, feet wide."""
    up = frame((5.0, 7.8, .9), (1, 0, 0))
    F = frame((4.4, 8.0, -.6), (1, 0, 0))
    tip = np.array((.955, .155, -.24))
    B = along(tip, (0, 1, 0))
    H = frame(F[:, 1], np.cross(F[:, 1], -tip))                         # the fist turned so its grip lies along the shaft
    rt = frame((-3.8, 8.2, -.4), (1, 0, 0))
    rl, rs, ll = Rz(.23) @ Ry(.75) @ Rx(-.22), Rx(.34), Rz(-.24) @ Ry(-.10)
    return {'left_arm': up, 'left_forearm': up.T @ F, 'l_hand': F.T @ H, 'guandao': H.T @ B,
            'right_arm': rt, 'right_forearm': Rx(-.12) @ Rz(.10),
            'right_leg': rl, 'right_shin': rs, 'right_hoof': (rl @ rs).T @ Ry(.70),                 # both hooves flat on the ground
            'left_leg': ll, 'left_hoof': ll.T @ Ry(-.12), 'head': Ry(.14) @ Rx(.05)}


def parts(extras=True):
    P = begin(UNITS)
    hat(); hair(); clothes(); tail(); limbs(); guandao()
    if extras:
        horse()
    return P.s, P.parts


def main():
    ps, ls = parts(False)
    print('cubes, groups:', ya.write_bb(skin().px, ps.px, ls, pose(), 'wu_adept'), 'sheet used:', ya.P.v + ya.P.row, '/', UNITS)
    print('the stance, for the renderer (xRot, yRot, zRot):')
    for n, m in pose().items():
        print(f'  {n:14}', ', '.join(f'{v:.3f}f' for v in ya.euler(m)))


if __name__ == '__main__':
    main()
