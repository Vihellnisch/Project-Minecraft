"""The Mao Adept: the hare, built after the game's own standing sprite (reference only, all drawn here) the way
gen_you_adept.py was (read its header).

python -E tools/gen_adept_models.py --only=mao_adept    the mod's skin, parts sheet and spec
python -E tools/gen_mao_adept.py                        tools/blockbench/mao_adept.bbmodel + .png, standing as in the sprite

The rig: the wrapped long blade is in her RIGHT hand (right_arm > right_forearm > r_hand > odachi); the Butcherblade in its case
hangs on her back (body > case) and a second one sits in her LEFT fist (left_arm > left_forearm > l_hand > case_held), shown only
while she swings it.
"""
import math
import numpy as np
import gen_you_adept as ya
from adept_kit import (INK, Rx, Ry, Rz, add, band_paint, begin, along, cone, facing, frame, hexc, noise, on_cone, Plate, smooth, strip, tw)
from gen_you_adept import flat, ring, Sheet

UNITS = 320
B0, B1, B2, B3, B4 = hexc(0x110F0E), hexc(0x1D1917), hexc(0x2A2521), hexc(0x3A3431), hexc(0x524A47)
G0, G1, G2, G3 = hexc(0x37343A), hexc(0x4B474D), hexc(0x6E6466), hexc(0x9A8786)              # the mauve-grey wraps
S1, S2, S3 = hexc(0x55565A), hexc(0x77787B), hexc(0xA3A4A6)                                      # the blade's grey binding
Y0, Y1, Y2 = hexc(0x5E5510), hexc(0x918A16), hexc(0xF4E60E)
H0, H1, H2 = hexc(0x8D8A8C), hexc(0xD6D2D0), hexc(0xF1EEEB)
R0, R1, R2, R3 = hexc(0x1C0E0A), hexc(0x43241A), hexc(0x74402A), hexc(0xA8653F)                 # the case: rust and chain
W0, W1, W2, W3 = hexc(0x6A0B08), hexc(0xB51F10), hexc(0xE8481C), hexc(0xFFAA48)
AU, AU_L, AU_D = hexc(0xB06A24), hexc(0xF0B758), hexc(0x5E3414)


# ------------------------------------------------------------------------------------------------ painters
def wound(seed, step=6, slant=.35, c=G1, cd=G0, cl=G3):
    """Wrapped cloth: ink between the turns, a worn pale rim inside each, a dark face."""
    def p(f, x, y, W, H):
        k = y + int(x * slant * (1 if f in ('front', 'left') else -1)) + seed + 60
        j = k % step
        if j == 0:
            return INK
        if j == 1 or j == step - 1 and noise(x // 5, k // step, seed) > .7:
            return cl if noise(x // 4, k // step, seed + 1) > .2 else c
        return cd if tw.vnoise(x * .4 + 9, y * .4, seed + 2, 1.5) > .6 else c
    return p


def cloth(seed, hem=.08, lit=.2, taper=.0, notch=2):
    """Black cloth: a few long folds, a grey-brown edge light, the hem nicked."""
    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return None if f == 'bottom' else INK
        u, t = (x + .5) / W, (y + .5) / H
        if abs(u * 2 - 1) > 1 - taper * (1 - t):
            return None
        end = 1 - hem * (noise(x // notch, 1, seed) > .7) - .5 * hem * noise(x, 2, seed)
        if t > end:
            return None
        if x in (0, W - 1) or t > end - 1.2 / H:
            return INK
        if t > end - 2.4 / H or x == 1:
            return B3
        n = noise(x, 0, seed)
        return INK if n > .84 else B3 if n < lit * .6 else B2 if n < lit * 1.8 else B1
    return p


def stained(seed, w, black=.42):
    """A streamer: black running down in drips into dull, then burning yellow."""
    def half(t):
        return w / 2 * (1 if t < .82 else max(.12, 1 - ((t - .82) / .18) ** 1.2 * .9))

    def col(t, s, h, x, y):
        drip = black + .20 * noise(x, 3, seed) - .06
        if t < drip:
            return B2 if x % 3 == 1 and noise(x, y // 4, seed) > .5 else B1
        if abs(s) > h - 1.0 and t > .36 or t > .80 + .1 * noise(x, 5, seed):
            return Y2
        return Y0 if noise(x, y // 6, seed) > .72 else Y1
    return band_paint(half, col, ink=.42, nick=.25, seed=seed)


# ------------------------------------------------------------------------------------------------ the skin (head, body)
FACE = [                       # 16 x 16, x 0 = her right (the viewer's left)
    '################',
    '################',
    '################',
    '################',
    '################',
    'hH##############',
    'hHhHh###########',
    'hHhHhhh#########',
    'hHhhkkkk##kkk###',
    'hHHhwBBwskkkkk##',
    'hHhhwBbwsss#gg##',
    'hhHhsssssssggG##',
    'hHhhppsssss#Gg#w',
    'hHHhppsssssdgg#w',
    '#hHhssssmms#g##w',
    '##hhssssssss#g##',
]
FP = {'#': INK, 'k': B1, 'h': H1, 'H': H2, 's': hexc(0xF3EAE4), 'd': hexc(0xCDBFB8), 'p': hexc(0xEFC9BF), 'w': H2, 'B': hexc(0x9DBBDF), 'b': hexc(0x6F8FBA),
      'g': G1, 'G': G2, 'm': hexc(0xB58E88)}


def skin():
    s = Sheet(64)

    def head(f, x, y, W, H):
        if f == 'front':
            return FP[FACE[y][x]]
        if f == 'right' and x > W * .55 and y > 4:
            return H1 if noise(x, y // 6, 2) > .3 else H0
        return INK if noise(x, y // 5, 31) < .6 else B0
    s.box(0, 0, 8, 8, 8, head)
    s.box(16, 16, 8, 12, 4, lambda f, x, y, W, H: INK if noise(x, y // 4, 40) > .35 else B0)
    return s


# ------------------------------------------------------------------------------------------------ parts
SL, HY = .30, -1.9


def hat():
    add('hat', 'head', (0, -8.9, .6), [((-3.9, -1.4, -3.9), (7.8, 2.2, 7.8), flat(INK))], Rz(.17) @ Rx(.17))

    def slats(r, th, f):
        if f == 'bottom':
            return INK if noise(int(th * 11), 0, 4) > .3 else B0
        th = (th + math.pi) % (2 * math.pi) - math.pi
        # the grey wrapping, one broad turn round the front of the cone
        q = r - 6.9 - .7 * math.sin(th * 2.1 + .6)
        if abs(q) < 2.5 and abs(th) < 2.2:
            k = (th * 3.1 + q * .10 + 20 + .12 * math.sin(q * 2)) % 1
            if abs(q) > 2.05 or k < .13:
                return INK
            return G3 if abs(q) > 1.45 or k < .24 or k > .93 else G2 if noise(int(th * 14), int(q * 2), 6) > .82 else G1
        # torn sheets of black bark, laid slantwise
        j = (th * 2.4 + r * .13) % 1
        n = tw.vnoise(th * 6 + 40, r * .5 + 9, 7, 1.4)
        if j < .10 or n < .22:
            return INK
        return B4 if j < .2 and n > .5 else B3 if n > .62 else B2 if n > .4 else B1
    cone('hat_brim', 'hat', 3.0, 13.2, SL, 20, 0, slats, y=HY, rag=.9, seed=5, edge=lambda a: 13.0 + 1.0 * math.sin(a * 3 + 1))
    cone('hat_top', 'hat', .5, 5.0, .34, 12, .5, lambda r, th, f: INK if noise(int(th * 7), int(r * 1.5), 3) < .45 else B3 if noise(int(th * 9), 1, 8) > .7 else B1, y=HY - .9, rag=.7, seed=9)
    # splintered slats past the rim, longest to both sides
    bark = lambda i: lambda f, x, y, W, H: INK if f != 'top' or x == 0 or y < 1 else B4 if x == 1 and noise(y // 3, i, 2) > .5 else B2
    for i in range(26):
        a = i / 26 * 2 * math.pi + .10 * noise(i, 1, 3)
        L = 1.8 + 1.4 * noise(i, 2, 3) + 3.4 * abs(math.sin(a)) ** 6
        w = 1.5 if i % 2 == 0 else 1.0
        add(f'splinter_{i}', 'hat', (-11.4 * math.sin(a), HY + 11.6 * math.sin(SL) + .1, -11.4 * math.cos(a)), [((-w / 2, 0, -L), (w, .3, L), bark(i))],
            Ry(a + .5 * (noise(i, 3, 3) - .5)) @ Rx(SL - .12 * noise(i, 4, 3)))
    # loose sticks lying over the crown, forked twigs standing out of it
    for i, (x, y, z, L, yaw, tilt, w) in enumerate(((-2.0, -2.5, -1.6, 4.6, .9, .10, .7), (.6, -2.8, -1.2, 4.4, -1.1, .20, .6), (2.0, -2.4, -1.0, 4.6, -1.4, .24, .7), (4.2, -1.2, -4.6, 3.4, -.7, .10, .6),
                                                  (-5.0, -.9, -4.4, 4.4, 1.0, .12, .7), (0, -2.6, 1.6, 5.0, 2.6, .2, .7), (3.0, -1.6, 3.2, 5.0, -2.4, .2, .7))):
        add(f'stick_{i}', 'hat', (x, y, z), [((-w / 2, -w / 2, -L), (w, w, L), lambda f, x, y, W, H, i=i: B3 if (x + y) % 5 == 1 else INK if x == 0 else B1)], Ry(yaw) @ Rx(tilt))
    for i, (x, z, rz, rx) in enumerate(((.2, .2, -.25, .1), (1.5, .4, .42, -.1), (-1.2, .9, -.7, .2), (3.3, .3, .8, 0), (.6, 1.8, .1, -.6))):
        add(f'twig_{i}', 'hat', (x, -2.5 + abs(x) * .30, z), [((-.3, -1.6, -.3), (.6, 1.8, .6), flat(INK))], (rx, 0, rz))
        for k, t in enumerate((-.55, .5)):
            add(f'twig_{i}{"ab"[k]}', f'twig_{i}', (0, -1.4, 0), [((-.25, -1.6, -.25), (.5, 1.8, .5), flat(INK))], (.2 * t, 0, t))
    # the two streamers, tied over the rim in front
    for nm, th, w, L, n in (('l', -1.02, 3.5, 16.0, 7), ('r', .78, 3.5, 15.5, 7)):
        p0, _ = on_cone(9.4, th, SL, HY, .35)
        p1, nn = on_cone(13.2, th, SL, HY, .5)
        add(f'knot_{nm}', 'hat', p0, [((-w / 2 - .25, 0, -.35), (w + .5, float(np.linalg.norm(p1 - p0)) + .4, .7), lambda f, x, y, W, H: INK if x in (0, W - 1) or y == 0 else B3 if x == W - 2 else B1)], facing(p1 - p0, nn))
        down = np.array((.20, .96, -.16))                                                     # straight down once the hat's lean is taken out
        pts = [p1 + down * (L * i / n) + np.array((.35 * math.sin(i * 1.1 + th), 0, .3 * math.sin(i * .9))) for i in range(n + 1)]
        strip(f'stream_{nm}', 'hat', pts, (0, 0, -1), w, stained(50 + n + len(nm) * int(th > 0), w), lap=.5, sway=1.1)


def hair():
    def lock(seed):
        def p(f, x, y, W, H):
            if f in ('top', 'bottom'):
                return H0
            if y >= H - int(5 * noise(x, 3, seed)):
                return None
            return H0 if (x + seed) % 5 == 0 or noise(x, y // 7, seed) > .9 else H2 if noise(x, y // 9, seed) > .35 else H1
        return p
    # white hair, what shows of it: her right side, long before the ear; black shade under the hat elsewhere
    for i, (x, z, w, L, rz, ry) in enumerate(((-4.4, -4.4, 1.5, 7.6, .10, 0), (-3.4, -4.6, 1.5, 9.8, .04, 0), (-2.2, -4.7, 1.0, 4.4, -.20, 0), (-4.6, -3.2, 1.5, 8.8, .06, 1.45),
                                              (-4.7, -1.8, 1.5, 7.4, .02, 1.5), (4.3, -3.6, 1.0, 8.6, -.03, -1.2))):
        add(f'bang_{i}', 'head', (x + w / 2, -7.0, z), [((-w / 2, 0, -.25), (w, L, .5), lock(5 + i))], Ry(ry) @ Rz(rz))
    shade = lambda f, x, y, W, H: None if f == 'bottom' or y > H - 1 - int(3 * noise(x, 1, 8)) else INK if noise(x, y // 3, 7) > .2 else B1
    add('hood', 'head', (0, 0, 0), [((-4.4, -8.2, .2), (8.8, 9.0, 4.3), shade), ((3.9, -8.2, -4.2), (.8, 7.0, 5.0), shade)])
    add('brow', 'head', (1.6, -7.8, -4.45), [((-3.4, 0, -.3), (7.0, 3.0, .6), lambda f, x, y, W, H: None if y > 1 + x * .42 else INK)], (0, 0, .28))


def clothes():
    # the scarf: two fat turns, and its long end hanging down before her
    def turn(seed):
        def p(f, x, y, W, H):
            if f in ('top', 'bottom') or y in (0, H - 1):
                return INK if (x + y) % 3 else G0
            k = (x + {'front': 0, 'left': 5, 'back': 2, 'right': 3}[f] + seed + int(.4 * y)) % 7
            if k == 0:
                return INK
            return G3 if y in (1, H - 2) or k == 1 else G2 if k == 2 and y < 3 else G1
        return p
    add('scarf_a', 'body', (0, .3, -.1), [((-4.4, -1.2, -4.6), (8.8, 2.2, 9.0), turn(3))], (.05, 0, -.08))
    add('scarf_b', 'body', (0, 1.7, -.1), [((-4.9, -1.1, -4.9), (9.8, 2.2, 9.4), turn(8))], (.08, 0, .06))

    def tail(seed, W0):
        def half(t):
            return W0 / 2

        def col(t, s, h, x, y):
            k = (t * 6.2 * (W0 / 2.6) + s * .28 + 9 + seed) % 1
            return INK if k < .13 else G3 if k < .24 or abs(s) > h - 1.0 else G2 if k > .9 else G1
        return band_paint(half, col, ink=.4, nick=.3, seed=seed)
    strip('scarf_end', 'body', [(.4, 2.2, -4.7), (.5, 6.0, -4.8), (.6, 9.5, -5.3), (.6, 13.0, -6.5)], (0, 0, -1), 3.0, tail(4, 3.0), sway=.9)
    # the jacket, and the wrapping crossed over it
    add('coat', 'body', (0, 0, 0), [((-4.5, .2, -2.6), (9.0, 8.6, 5.3), cloth(41, .0, .14))])
    for i, (y, rz, w) in enumerate(((5.4, -.42, 9.6), (7.2, -.14, 9.2), (5.6, .5, 9.0))):
        add(f'cross_{i}', 'body', (0, y, 0), [((-w / 2, -1.2, -3.0 - .12 * i), (w, 2.4, 6.0 + .24 * i), turn(20 + i * 5))], (0, 0, rz))
    # the case's chain over her shoulder
    add('chain', 'body', (-1.4, 3.8, -3.25), [((-3.0, -.6, -.2), (6.0, 1.2, .4), lambda f, x, y, W, H: R3 if (x + y) % 3 == 0 else R1 if (x - y) % 3 else INK)], (0, 0, .85))
    # the skirt: two tiers of black pleats, flared
    ring('tier_low', 'body', 9.0, 4.5, 2.9, 13, .5, 4.5, 9.0, .40, lambda i, a: cloth(60 + i, .07, .16, .22), vary=.06, thick=.26)
    ring('tier_top', 'body', 8.0, 4.7, 3.1, 12, 0, 4.5, 6.0, .52, lambda i, a: cloth(80 + i, .08, .3, .25), skip=lambda a: math.cos(a) > .92, vary=.08, thick=.26)
    # under the scarf's end: the black apron with the hare on it, grey and yellow tabs, a thin yellow cord with its bow
    art = ['...........g...', '....g......gg..', '....gg..g...g..', '.g..g.g..g..gg.', '.gg.g..g.gg..g.', '..g..g..gg.gg..', '..gg.gggg......', '...gggggg.ggg..', '..gYg.ggggg....',
           '.gg..g.gg..gg..', '..gggggg.gg....', '...g..gg...ggg.', '..g.ggg..gg....', '.g...g.........']

    def apron(f, x, y, W, H):
        if f not in ('front', 'back'):
            return None
        if y > H - 2 and noise(x // 2, 3, 6) > .6 or y > H - 4 and x in (5, 10):
            return None
        if x in (0, W - 1) or y >= H - 1:
            return INK
        if x in (1, W - 2) or y == H - 2:
            return B4
        yy = y - (H - 18)
        c = art[yy][x] if f == 'front' and 0 <= yy < len(art) and x < 15 else '.'
        return G2 if c == 'g' else Y2 if c == 'Y' else B2 if noise(x, y // 4, 6) > .75 else B1
    add('apron', 'body', (0, 8.6, -3.7), [((-4.0, 0, -.15), (8.0, 11.0, .3), apron)], (-.33, 0, 0))

    def tab(seed, c0, c1, c2):
        return lambda f, x, y, W, H: None if f not in ('front', 'back') else INK if x in (0, W - 1) or y == H - 1 else c2 if x in (1, W - 2) or y == H - 2 else c0 if noise(x // 2, y // 2, seed) > .6 else c1
    for i, (x, w, L, z, c) in enumerate(((-2.7, 2.0, 7.6, -4.3, (G0, G1, G3)), (-1.5, 2.0, 6.8, -4.6, (Y0, Y1, Y2)), (.7, 2.5, 8.0, -4.85, (Y0, Y1, Y2)), (2.4, 1.5, 6.2, -4.4, (Y0, Y0, Y1)))):
        add(f'tab_{i}', 'body', (x, 8.4, z), [((-w / 2, 0, -.12), (w, L, .24), tab(i, *c))], (-.33, 0, .03 * (i - 1.5)))
        ya.SWAY[f'tab_{i}'] = ((1.2, 0, .5), i * .5)
    add('cord', 'body', (0, 8.3, 0), [((-4.75, -.3, -3.5), (9.5, .6, 7.0), lambda f, x, y, W, H: Y2 if y == 0 else Y1)])
    for i, (rz, L) in enumerate(((-1.9, 2.4), (1.75, 2.0), (.3, 4.0), (-.25, 5.0))):
        add(f'bow_{i}', 'body', (-1.4, 8.2, -4.55 - .05 * i), [((-.5, 0, -.12), (1.0, L, .24), lambda f, x, y, W, H, i=i: Y2 if i > 1 or x == 0 or y == H - 1 else Y1)], (-.08, 0, rz))


def limbs():
    dark = lambda s: wound(s, 5, .30, B1, B0, B4)
    for side, sx in (('right', -1), ('left', 1)):
        arm, leg, s = side + '_arm', side + '_leg', side[0]
        cx = sx * 1.0
        # a puffed short sleeve, its pleats gathered over the bound arm
        puff = lambda f, x, y, W, H: INK if f == 'bottom' or y == H - 1 or x in (0, W - 1) else B3 if (x == 1 and f in ('front', 'left', 'right')) or f == 'top' and noise(x, y, 1) > .7 else B2 if noise(x, y // 5, 5) > .72 else B1
        add(f'{s}_upper', arm, (0, 0, 0), [((cx - 1.8, -2.1, -1.9), (3.6, 3.6, 3.8), puff), ((cx - 1.25, 3.4, -1.25), (2.5, 1.6, 2.5), dark(4))])
        add(f'{s}_puff', arm, (cx + sx * .2, 1.2, 0), [((-2.3, 0, -2.3), (4.6, 3.0, 4.6), puff)], (0, 0, -sx * .12))
        fore = f'{side}_forearm'
        add(fore, arm, (cx, 4.4, 0), [((-1.25, -.4, -1.25), (2.5, 4.8, 2.5), dark(7 + sx)), ((-1.45, 2.9, -1.45), (2.9, 1.7, 2.9), dark(13 + sx))])
        add(f'{s}_hand', fore, (0, 4.3, 0), [((-1.1, 0, -1.35), (2.2, 2.2, 2.7), dark(20))])
        for i in range(4):
            add(f'{s}_finger_{i}', f'{s}_hand', (-1.2 * sx * -1 if side == 'right' else -1.2, .22 + i * .52, 0), [((-.38, -.22, -1.45), (.76, .48, 2.7), lambda f, x, y, W, H: B4 if y == 0 and x % 4 == 1 else B2 if y == 0 else INK)])
        grey = wound(31 + sx, 6, .3, G1, G0, S2)
        add(f'{s}_thigh', leg, (0, 0, 0), [((-1.5, 0, -1.5), (3.0, 6.0, 3.0), flat(INK))])
        shin = f'{side}_shin'
        add(shin, leg, (0, 5.4, 0), [((-1.45, 0, -1.45), (2.9, 5.2, 2.9), grey)])
        shoe = lambda f, x, y, W, H: INK if f == 'bottom' or y == H - 1 else B3 if y == 0 and f == 'front' or f == 'top' and x % 4 == 1 else B1
        add(f'{side}_foot', shin, (0, 4.9, 0), [((-1.55, 0, -1.6), (3.1, 1.7, 3.3), shoe), ((-1.6, .6, -3.2), (3.2, 1.1, 4.8), shoe)])
        add(f'{s}_bind', f'{side}_foot', (0, .2, 0), [((-1.65, -.9, -1.75), (3.3, 1.2, 3.4), grey)], (.22, 0, sx * .12))


def odachi():
    """The wrapped long blade: a thin bound grip behind the fist, its root bound broad and grey, then black steel gone yellow."""
    BACK, ROOT, BIND, LEN, V0, WID = 9.5, 2.2, 10.0, 45.0, -1.5, 3.5
    b = Plate(LEN, WID + 1, V0 - .5)
    b.poly([(0, -.7), (2.6, -.9), (3.4, -1.7), (BIND, -1.7), (BIND, 1.9), (3.2, 1.7), (2.4, .9), (0, .7)], INK)
    b.poly([(0, -.2), (2.8, -.3), (3.8, -1.2), (BIND - .6, -1.2), (BIND - .6, 1.4), (3.8, 1.2), (2.8, .3), (0, .2)], S1)
    b.poly([(BIND, -1.45), (LEN - .4, -1.45), (LEN - .4, 1.0), (LEN - 1.0, 1.55), (BIND, 1.55)], INK)

    def tone(u, v, c):
        if c == INK and u < BIND:
            return c
        if u < BIND:
            if u > BIND - 2.4:
                return S3 if u > BIND - 1.1 or v < -.6 else INK if abs(u - BIND + 1.9) < .3 else S2
            k = (u * .62 + v * .42 + 5) % 1
            return INK if k < .16 else S3 if k < .3 else S2 if noise(int(u * 2), int(v * 2), 3) > .45 else S1
        if v < -1.0 or v > 1.05 or u > LEN - 1:
            return Y2 if u > LEN - 7.5 else INK if v > 1.05 else B3
        g = (u - BIND) / (LEN - BIND) + .22 * (tw.vnoise(u * .8, v * 1.6 + 9, 5, 1.7) - .5) + .16 * (noise(int(u * 2), int(v * 2), 8) - .5)
        if g < .52:
            return G2 if abs(v + .2) < .3 else B1 if noise(int(u), int(v * 2), 2) > .3 else B0
        return Y0 if g < .64 else hexc(0x7E7818) if g < .78 else Y1
    b.tone(tone)
    edge = Plate(LEN, WID + 1, V0 - .5).poly([(0, -.7), (3.4, -1.7), (BIND, -1.7), (BIND, -1.45), (LEN - .4, -1.45), (LEN - .4, 1.0), (LEN - 1.0, 1.55), (BIND, 1.55), (BIND, 1.9), (3.2, 1.7), (0, .7)], INK)
    edge.tone(lambda u, v, c: Y2 if u > LEN - 9 else INK)
    grip = lambda f, x, y, W, H: S2 if f in ('front', 'back') else INK if ((y if f in ('top', 'bottom') else x) + (x if f in ('top', 'bottom') else y)) % 5 == 0 else S3 if ((y if f in ('top', 'bottom') else x) + y) % 5 == 1 else S1
    add('odachi', 'r_hand', (0, 1.2, 0), [((-.5, -.5, -ROOT), (1.0, 1.0, ROOT + BACK - 1), grip), ((-.75, -.75, BACK - 1.6), (1.5, 1.5, 1.8), lambda f, x, y, W, H: INK if f != 'back' else B2),
                                         ((-.65, -.65, BACK - 5.4), (1.3, 1.3, 1.2), grip), ((-.35, -1.2, -ROOT - BIND + .4), (.7, 2.5, 6.4), lambda f, x, y, W, H: INK if f in ('left', 'right') else S1)]
        + [((x - .1, V0 - .5, -ROOT - LEN), (.2, WID + 1, LEN), im.paint()) for x, im in ((-.42, b), (0, edge), (.42, b))])


def butcher(name, parent, piv, rot):
    """The Butcherblade in its case: a bound black grip, gold collar, forty units of rust and chain with fire behind its windows."""
    GRIP, LEN, WID, TH = 7.0, 39.0, 4.5, 3.0

    def side(f, x, y, W, H):
        broad = f in ('left', 'right')
        if f in ('front', 'back'):
            return INK if x in (0, W - 1) or y in (0, H - 1) else B1 if (x + y) % 4 else AU_D
        a, b, n = (ya.across(f, x, W) * LEN, y, H) if broad else ((y + .5) / H * LEN if f == 'bottom' else (1 - (y + .5) / H) * LEN, x, W)
        s = abs((b + .5) / n * 2 - 1)                                    # 0 on the middle line, 1 at the edges; a: 0 at the far end
        if a < 2.4:
            return INK if s > .8 or a < .6 or abs(a - 2.1) < .3 else AU_D if s > .5 else B0
        if a < 4.2 or a > LEN - 1.6:
            return INK if s > .86 else (AU_D, AU_L, AU, AU_D)[int(a * 2) % 4] if noise(b // 2, int(a * 2), 3) > .2 else AU
        if s > .82:
            return INK if noise(int(a * 2), b, 5) > .35 else R1
        for c, L in ((9.0, 4.2), (20.0, 2.6), (30.5, 3.4)):
            d = abs(a - c) / L + s * .55
            if broad and d < 1:
                if d > .84:
                    return AU if noise(int(a * 2), b, 6) > .5 else INK
                if d > .7:
                    return INK
                v = tw.vnoise(a * 1.7, b * .9, 7, 1.4) + .35 * (1 - d)
                return W3 if v > 1.02 else W2 if v > .72 else W1 if v > .42 else W0
        # chain and rust: strokes crossing both ways
        k, m = int(a * 2) + b, int(a * 2) - b
        n1, n2 = noise(k // 2, m // 9, 11), noise(m // 2, k // 9, 12)
        return R3 if n1 > .93 else R2 if n2 > .90 or n1 > .85 else W1 if n1 < .03 else R1 if n2 > .74 else R0 if n1 > .45 else INK

    def grip(f, x, y, W, H):
        if f in ('front', 'back'):
            return AU_D
        a, b, n = (x, y, H) if f in ('left', 'right') else (y, x, W)
        k = (a + (b if (a // 5) % 2 else n - b) // 2) % 5
        return INK if k == 0 or b in (0, n - 1) and k != 2 else B4 if k == 1 else hexc(0x26221F)
    gold = lambda f, x, y, W, H: (AU_L, AU, AU_D)[(x if f in ('left', 'right') else y) % 3]
    z0 = -2.6
    add(name, parent, piv, [((-.8, -.95, z0), (1.6, 1.9, GRIP + 1.6), grip), ((-1.0, -1.15, z0 + GRIP + 1.2), (2.0, 2.3, 1.2), gold),
                            ((-1.5, -2.25, z0 - 1.0), (3.0, 4.5, 1.0), gold), ((-TH / 2, -WID / 2, z0 - 1.0 - LEN), (TH, WID, LEN), side)], rot)
    # rough plates and chain links standing off it, so the outline is broken
    for i in range(14):
        a, v = 3.5 + i * 2.5, (-1, 1)[i % 2]
        add(f'{name}_scrap_{i}', name, ((i % 3 - 1) * .7, v * (WID / 2 - .1), z0 - 1.0 - a), [((-.6, -.45, -1.2), (1.2, .9, 2.4 + (i % 3) * .5), lambda f, x, y, W, H, i=i: INK if (x + y + i) % 3 == 0 else R2 if (x + i) % 4 == 0 else R1)],
            (.22 * (noise(i, 1, 1) - .5), 0, .5 * (noise(i, 2, 1) - .5)))


CASE_AT = np.array((-11.0, -13.4, 10.6))
CASE_DIR = np.array((22.9, 34.6, -4.6))


# ------------------------------------------------------------------------------------------------ pose, writing
def pose():
    """The sprite's stance: the long blade low across her in the right hand, the left at her hat's brim."""
    up = frame((-1.8, 6.6, -2.6), (1, 0, 0))
    F = frame((1.0, 5.0, -5.4), (1, 0, 0))
    tip = np.array((.955, .265, -.12))
    H = frame(F[:, 1], np.cross(F[:, 1], -tip))
    B = along(tip, (0, 1, 0))
    lu = frame((4.2, 3.4, -4.4), (1, 0, 0))
    lf = frame((-.4, -6.6, -3.0), (1, 0, 0))
    rl, ll = Rz(.17) @ Ry(.30), Rz(-.17) @ Ry(-.45)
    return {'right_arm': up, 'right_forearm': up.T @ F, 'r_hand': F.T @ H, 'odachi': H.T @ B, 'left_arm': lu, 'left_forearm': lu.T @ lf,
            'right_leg': rl, 'right_foot': rl.T @ Ry(.30), 'left_leg': ll, 'left_foot': ll.T @ Ry(-.45), 'head': Ry(-.10) @ Rx(.02) @ Rz(.05)}


def parts(held=True):
    P = begin(UNITS)
    hat(); hair(); clothes(); limbs(); odachi()
    butcher('case', 'body', CASE_AT, along(CASE_DIR, (.6, -.4, 0)))
    if held:
        butcher('case_held', 'l_hand', (0, 1.2, 0), (0, 0, 0))
    return P.s, P.parts


def main():
    ps, ls = parts(held=False)
    print('cubes, groups:', ya.write_bb(skin().px, ps.px, ls, pose(), 'mao_adept'), 'sheet used:', ya.P.v + ya.P.row, '/', UNITS)
    print('the stance, for the renderer (xRot, yRot, zRot):')
    for n, m in pose().items():
        print(f'  {n:14}', ', '.join(f'{v:.3f}f' for v in ya.euler(m)))


if __name__ == '__main__':
    main()
