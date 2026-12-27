"""The Si Adept: the snake, built after the user's picture (2026-12-25) the way gen_you_adept.py was (read its header).

python -E tools/gen_adept_models.py --only=si_adept     the mod's skin, parts sheet and spec
python -E tools/gen_si_adept.py                         tools/blockbench/si_adept.bbmodel + .png, standing as in the picture

The rig: limbs are parts (the skin's are see-through), forearms bend, and the spear is in his LEFT hand:
left_arm > left_forearm > l_hand > spear, planted upright beside him, its forked purple head high over the hat.
"""
import math
import numpy as np
import gen_you_adept as ya
from adept_kit import (INK, Rx, Ry, Rz, add, band_paint, begin, along, cone, facing, frame, hexc, local, noise, on_cone, Plate, smooth, strip, tw)
from gen_you_adept import flat, ring, wrap_paint, Sheet

UNITS = 384
K0, K1, K2, K3 = hexc(0x0F0C0E), hexc(0x1B1418), hexc(0x2B2226), hexc(0x443A3E)
S0, S1, S2, S3 = hexc(0x4A4248), hexc(0x6A6067), hexc(0x857A81), hexc(0xADA2A7)                         # the grey serpent
P0, P1, P2, P3 = hexc(0x2E1048), hexc(0x5B2E8E), hexc(0x7A35BE), hexc(0x9B32EE)                         # purple cloth
V0, V1, V2, V3 = hexc(0x5A1690), hexc(0x8424CC), hexc(0xA52BEE), hexc(0xCB3CFF)                         # the spear's head
M0, M1, M2 = hexc(0x2C1030), hexc(0x5A2360), hexc(0x8C3A92)                                             # the wine-dark ribbon on the spear
BUC, BUC_L = hexc(0x6E4A28), hexc(0xC89A62)

LINKS = 14


# ------------------------------------------------------------------------------------------------ painters
def straw(seed, w0, lit=.22, tip=.75):
    """One long blade of black straw: ink, a dull brown light down one side, drawn to a needle."""
    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return None
        t, s = (y + .5) / H, (x + .5) / W * 2 - 1
        h = 1 if t < 1 - tip else 1 - ((t - 1 + tip) / tip) ** 1.5
        # each blade splits: two or three needles of uneven length
        if W > 5:
            q = (x + .5) / W * 3
            k, m = int(q), abs(q % 1 * 2 - 1)
            end = .72 + .28 * noise(k, 1, seed)
            if t > end or t > .30 and m > max(.45, 1.1 - ((t - .30) / (end - .30)) ** 1.4):
                return None
            if t > .22 and m > .62 or t > end - .10:
                return INK
        elif abs(s) > max(h, 1.0 / W):
            return None
        if W <= 5 and abs(s) > h - 1.9 / W or x in (0, W - 1) or t > .94:
            return INK
        v = noise(x, 0, seed)
        return K3 if v < lit * .5 and .12 < t < .75 else K2 if v < lit * 1.6 else K1 if v < .7 else K0
    return p


def cloth(seed, c, cd, cl, tongues=3, depth=.40, rim=None):
    """Hanging cloth torn in long sharp tongues, ink between them."""
    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return None
        u, t = (x + .5) / W, (y + .5) / H
        k = u * tongues
        tri = abs((k % 1) * 2 - 1)
        end = 1 - depth * tri * (.7 + .5 * noise(int(k), 1, seed)) - .10 * noise(int(k), 2, seed)
        if t > end:
            return None
        if x in (0, W - 1) or t > end - 1.6 / H or tri > .86:
            return INK
        if rim and x in (1, W - 2):
            return rim
        v = noise(x, 0, seed)
        return cl if v > .66 and t > .15 else cd if v < .30 or t > end - .25 and tri > .4 else c
    return p


def panel(c, cd, rim, square=True):
    """A straight bound strip: ink, a dull hem all round, a dark field."""
    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return INK
        if x in (0, W - 1) or y in (0, H - 1):
            return INK
        if x in (1, W - 2) or y == H - 2:
            return rim if noise(x, y // 3, 4) > .2 else c
        return cd if noise(x, y // 6, 7) > .5 else c
    return p


def serpent(half, seed=0, step=2.5):
    """Belly plates: ink joints at even steps, a pale upper edge, a grey face darkening below."""
    def make(t0, t1, w, i):
        q = band_paint(half, lambda t, s, h, x, y: INK if (y + int(s * .8) + i) % int(step * 2) == 0 else S3 if s < -h * .45 else S2 if s < h * .15 else S1 if s < h * .6 else S0)(t0, t1, w, i)
        return q
    return make


def scarf_half(w, a=.12, b=.72):
    return lambda t: w / 2 * (max(.0 if t > .985 else .8 / w, (.72 + .28 * min(1, t / a)) if t < b else 1 - ((t - b) / (1 - b)) ** 1.3))


def scaly(seed, ln, every=17):
    """Purple cloth, brighter toward one hem, with little clusters of drawn scales."""
    CL = ('..n.n..', '.n.n.n.', 'n..n..n', '.nn.nn.', '..n..n.', '..nnn..')

    def col(t, s, h, x, y):
        cy = (int(t * ln * 2) + seed * 3) % every
        if cy < 6 and 0 <= x - 1 < 7 and CL[cy][x - 1] == 'n' and abs(s) < h - .6:
            return P0 if noise(x, y, 2) > .3 else P1
        return P3 if s < -h * .45 else P2 if s < -h * .12 or noise(x, y // 4, seed) > .8 else P1
    return col


# ------------------------------------------------------------------------------------------------ the skin (head, body)
FACE = [                       # 16 x 16, x 0 = his right (the viewer's left)
    '################',
    '################',
    '################',
    '################',
    '################',
    '####k#######k###',
    '###kk#k###k#####',
    'k##kkkkkkk###k#k',
    'kk#kkkkkkkkk#kkk',
    'k##kkkkkkkk#k#k#',
    '##sWWkIWkk##kk##',
    '##dsssssssk#k###',
    '##mddsssdmmkk###',
    '##bmmmmmmbbkk###',
    '##kkkkkkkkkkk###',
    '##mmmmmmmmbbk###',
]
FP = {'#': INK, 'k': K1, 's': hexc(0xE8C8AC), 'd': hexc(0xB08C74), 'W': hexc(0xF1EEE8), 'I': hexc(0x55505A), 'm': hexc(0x6A5C58), 'b': hexc(0x4A3F3E)}


def skin():
    s = Sheet(64)

    def head(f, x, y, W, H):
        if f == 'front':
            return FP[FACE[y][x]]
        return INK if f == 'bottom' or noise(x, y // 5, 31) < .45 else K1 if noise(x, y // 4, 32) > .3 else K2
    s.box(0, 0, 8, 8, 8, head)
    s.box(16, 16, 8, 12, 4, lambda f, x, y, W, H: INK if noise(x, y // 4, 40) > .35 else K0)
    return s


# ------------------------------------------------------------------------------------------------ parts
SL, HY = .40, -3.0


def tied(name, r, w, paint, th0=0.0, th1=2 * math.pi, n=16, lift=.35, thick=.3):
    """A band lying on the hat's cone: r(th) is its distance from the crown."""
    ths = [th0 + (th1 - th0) * i / n for i in range(n + 1)]
    pts = [on_cone(r(t), t, SL, HY, lift)[0] for t in ths]
    nm = [on_cone(1, (a + b) / 2, SL)[1] for a, b in zip(ths, ths[1:])]
    strip(name, 'hat', pts, lambda i, m: nm[i], w, paint, lap=.4, thick=thick)


def hat():
    add('hat', 'head', (0, -9.2, .3), [((-1.0, -4.3, -1.0), (2.0, 1.4, 2.0), flat(INK)), ((-2.2, -3.2, -2.2), (4.4, 2.4, 4.4), flat(INK)), ((-4.3, -.8, -4.3), (8.6, 1.0, 8.6), flat(INK))], Rz(.10) @ Rx(.10))

    def thatch(r, th, f):
        a = int(th * (9 if r > 6 else 6) * 2)
        n = noise(a, int(r * .35 + noise(a, 1, 5) * 3), 5)
        if f == 'bottom':
            return INK if n < .6 else K0
        return INK if n < .58 else K0 if n < .74 else K1 if n < .88 else K2 if n < .965 else K3
    cone('hat_brim', 'hat', 2.0, 12.6, SL, 18, 0, thatch, y=HY, rag=3.0, seed=5, edge=lambda a: 12.4 + .9 * math.sin(a * 5 + 1) * math.sin(a * 2))
    cone('hat_top', 'hat', .4, 6.0, .44, 10, .5, thatch, y=HY - .9, rag=2.2, seed=9)

    def stick(i):
        def p(f, x, y, W, H):
            if f in ('left', 'right', 'bottom'):
                return INK
            return INK if x == 0 or y > H * .8 or noise(i, 1, 6) > .5 else K1 if noise(i, y // 5, 6) > .3 else K2
        return p
    # loose straws shot out past the rim, leaning every way
    for i in range(46):
        a = (i + .9 * noise(i, 1, 13)) / 46 * 2 * math.pi
        side = abs(math.sin(a)) ** 3
        L = 3.0 + 2.2 * noise(i, 2, 13) + 2.6 * side * noise(i, 6, 13)
        r = 9.8 + 1.6 * noise(i, 3, 13)
        add(f'straw_{i}', 'hat', (-r * math.cos(SL) * math.sin(a), HY + r * math.sin(SL) + .15, -r * math.cos(SL) * math.cos(a)),
            [((-.35, -.2, -L), (.7, .45, L), stick(i))], Ry(a + .7 * (noise(i, 4, 13) - .5)) @ Rx(SL - .12 + .34 * noise(i, 5, 13)))
    for i in range(12):                                                                              # and bristling off the top
        a, r = i * 2.4 + .3, 1.0 + (i % 4) * 2.2
        p, _ = on_cone(r, a, SL, HY - .4, .2)
        add(f'bristle_{i}', 'hat', p, [((-.2, -.2, -2.6), (.4, .4, 2.6), flat(INK))], Ry(a + .4 * (i % 3 - 1)) @ Rx(-.55 - .25 * (i % 2)))
    # the shaggy fringe under the rim, short over his eye
    for i in range(20):
        a = (i + .5) / 20 * 2 * math.pi
        f = math.cos(a + .10)
        L = 1.4 if f > .93 else 2.6 if f > .75 else 4.6 + 1.4 * noise(i, 1, 4)
        r = 5.2 if f > .7 else 6.0
        add(f'fringe_{i}', 'hat', (-r * math.sin(a), -.6, -r * math.cos(a)), [((-1.5, 0, -.12), (3.0, L, .24), straw(300 + i, 3.0, .10, .6))], Ry(a) @ Rx(-.16 if f < .7 else -.02) @ Ry(.3))
    # two turns of the grey serpent, stained purple at his left
    def coil(bright):
        def make(t0, t1, w, i):
            q = band_paint(lambda t: w / 2, lambda t, s, h, x, y: INK if y % 6 == 0 else (P3 if noise(i, x // 2, 3) > .45 else P2) if bright(t) and s > -h * .4 + h * noise(i, 1, 8) else
                           S2 if s < -h * .3 else S1 if s < h * .5 else S0)(t0, t1, w, i)
            return q
        return make
    tied('coil_a', lambda t: 4.7 + .5 * math.cos(t - .6), 2.0, coil(lambda t: False), n=13)
    tied('coil_b', lambda t: 7.7 + .8 * math.cos(t - .5), 2.0, coil(lambda t: .72 < t < .97), n=17)
    # purple cords tied over them on crossing slants
    cord = band_paint(lambda t: 1.0, lambda t, s, h, x, y: P3 if s < 0 else P2, ink=.5)
    tied('cord_a', lambda t: 8.9 - 2.9 * math.sin(t + .15), 2.0, cord, n=20, lift=.75)
    tied('cord_b', lambda t: 7.9 + 2.5 * math.sin(t - .1), 2.0, cord, n=20, lift=1.0)
    # the scrap of purple hanging from the rim at his left
    p, _ = on_cone(11.4, -.95, SL, HY, .1)
    add('scrap', 'hat', p, [((-1.25, -1.0, -.2), (2.5, 3.4, .4), lambda f, x, y, W, H: INK if x in (0, W - 1) or y in (0, H - 1) else P3 if x == 1 or y == 1 else P1 if y > H * .6 else P2)],
        Ry(-.95) @ Rx(.15) @ Rz(-.35))


def hair():
    def lock(seed):
        def p(f, x, y, W, H):
            if f in ('top', 'bottom'):
                return INK
            return None if y >= H - 1 - int(4 * noise(x, 3, seed)) else INK if (x + seed) % 3 == 0 else K1 if noise(x, y // 4, seed) > .5 else K0
        return p
    add('hair', 'head', (0, 0, 0), [((-4.4, -8.0, 1.0), (8.8, 8.0, 3.4), lock(1)), ((-4.5, -8.0, -4.35), (1.2, 6.6, 5.6), lock(2)), ((3.3, -8.0, -4.35), (1.2, 7.4, 5.6), lock(3))])
    for i, (x, w, L, rz) in enumerate(((-4.4, 1.0, 5.4, .08), (-3.4, 1.0, 3.9, .16), (.2, 1.0, 3.6, .30), (1.3, 1.0, 4.4, .20), (2.2, 1.5, 6.2, .05), (3.4, 1.0, 6.8, -.08))):
        add(f'bang_{i}', 'head', (x + w / 2, -7.6, -4.4), [((-w / 2, 0, -.3), (w, L, .5), lock(5 + i))], (-.03, 0, rz))


def scarf():
    def wound(seed):
        
        def p(f, x, y, W, H):
            if f in ('top', 'bottom'):
                return P1 if f == 'top' and (x + y) % 3 else INK
            if y in (0, H - 1):
                return INK
            a = (x + {'front': 0, 'left': 4, 'back': 9, 'right': 6}[f] + seed) % 13
            if y == 1 or (y == 2 and noise(a, 2, seed) > .4):
                return P3
            if y == H - 2:
                return P2 if a % 3 else P3
            return P0 if (a, y) in ((3, 3), (5, 3), (2, 4), (4, 4), (6, 4), (3, 5), (5, 5), (4, 6)) else P1
        return p
    add('scarf_a', 'body', (.4, .3, 0), [((-4.8, -1.2, -4.9), (9.6, 2.5, 9.4), wound(3))], (.04, 0, -.10))
    add('scarf_b', 'body', (-.1, 1.9, -.1), [((-5.2, -1.4, -5.3), (10.4, 2.8, 10.0), wound(8))], (.09, 0, .16))
    # one end over his right shoulder, blown wide and curling back in to a point
    face = lambda i, m: (.10, -.05, -1)
    pts = smooth([(-1.2, 2.4, -5.7), (-4.6, 4.6, -6.0), (-8.0, 5.8, -5.4), (-12.6, 4.2, -4.4), (-16.6, 6.6, -3.6), (-18.6, 10.8, -3.0), (-17.4, 15.4, -2.8), (-14.0, 18.6, -2.8), (-9.8, 20.0, -2.8)], 2)
    wd = lambda t: 4.4 / 2 * (max(0 if t > .985 else .19, (1.0 - .38 * math.exp(-((t - .30) / .07) ** 2)) if t < .60 else 1 - ((t - .60) / .40) ** 1.25))
    strip('stream', 'body', pts, face, 4.5, band_paint(wd, scaly(2, 52)), lap=.9, sway=1.0)
    # the other end: out from behind his left hip, round low, across the front of the hem to a point
    pts = smooth([(4.0, 7.0, 4.0), (9.0, 8.6, 3.4), (13.0, 11.6, 1.0), (14.0, 16.0, -2.4), (11.0, 19.0, -6.4), (6.0, 18.6, -8.8), (1.6, 18.0, -9.6), (-1.0, 20.2, -9.8), (-2.2, 23.4, -9.6)], 2)
    strip('sweep', 'body', pts, lambda i, m: (m[0] * .5, .0, -1 if m[2] < 2 else .4), 3.5, band_paint(scarf_half(3.4, .1, .66), scaly(5, 40)), lap=.9, sway=.8)


def clothes():
    add('coat', 'body', (0, 0, 0), [((-4.4, .4, -2.5), (8.8, 7.6, 5.2), lambda f, x, y, W, H: INK if noise(x, y // 5, 3) > .3 else K1)])
    # purple strap from his right shoulder down across the chest; the grey belt; the slanted purple one with its buckle
    bar = lambda c, cl: (lambda f, x, y, W, H: INK if f not in ('front', 'back') or y in (0, H - 1) else cl if y == 1 else c)
    add('strap', 'body', (-2.2, 1.6, -2.9), [((0, -.75, -.2), (7.0, 1.5, .4), bar(P2, P3))], (0, 0, .90))
    add('strap_line', 'body', (-1.8, 1.4, -2.7), [((0, -.25, -.2), (7.0, .5, .4), flat(P0))], (0, 0, .90))
    add('belt', 'body', (0, 5.0, 0), [((-4.7, -1.1, -2.9), (9.4, 2.2, 6.0), lambda f, x, y, W, H: INK if f in ('top', 'bottom') or y in (0, H - 1) or x % 5 == 4 else S3 if y == 1 else S1 if y == H - 2 else S2)])
    add('belt_p', 'body', (0, 6.9, -3.2), [((-4.0, -.6, -.2), (7.6, 1.2, .4), lambda f, x, y, W, H: INK if x in (0, W - 1) and f in ('front', 'back') else P3 if y == 0 else P1)], (0, 0, -.30))
    add('buckle', 'belt_p', (.3, 0, -.35), [((-1.5, -.9, -.2), (3.0, 1.8, .5), lambda f, x, y, W, H: BUC_L if y in (0, H - 1) and noise(x, y, 2) > .3 else BUC if y in (0, H - 1) or x in (0, W - 1) else INK)])
    # the straw cape: three shaggy tiers off the shoulders, parted in front
    gap = lambda a: math.cos(a) > .93
    ring('cape_c', 'body', 2.4, 5.0, 3.2, 14, .5, 3.5, 11.0, .34, lambda i, a: straw(20 + i, 3.5, .34), skip=gap, vary=.35)
    ring('cape_b', 'body', 1.2, 5.0, 3.3, 14, 0, 3.5, 11.6, .48, lambda i, a: straw(50 + i, 3.5, .42), skip=gap, vary=.35)
    ring('cape_a', 'body', .2, 4.8, 3.4, 13, .5, 3.5, 11.0, .64, lambda i, a: straw(80 + i, 3.5, .46), skip=gap, vary=.35)
    for sx in (-1, 1):                                                                               # the long front falls either side of the chest
        for j, (x, L, yaw, tl) in enumerate(((4.1, 11.0, .20, .12), (5.0, 12.4, .45, .28), (5.6, 12.0, .75, .50))):
            add(f'fall_{"rl"[sx > 0]}{j}', 'body', (sx * x, .6, -3.5 + .5 * j), [((-1.75, 0, -.12), (3.5, L, .24), straw(110 + j + 5 * sx, 3.5, .42, .85))], Ry(-sx * yaw) @ Rx(-tl) @ Rz(-sx * (.02 + .10 * j)) @ Ry(.2 * sx))
    # the robe: ink underskirt, purple lining sweeping out to the floor, long black panels over it
    ring('under', 'body', 7.6, 4.0, 2.6, 12, .5, 5.0, 15.6, .24, lambda i, a: cloth(200 + i, INK, INK, K0, 4, .10), vary=.02)

    def lining(i, a):
        return cloth(220 + i, P2, P1, P3, 3, .55)
    n = 15
    for i in range(n):                                                                               # each lining tongue kicks outward at its foot
        a = (i + .5) / n * 2 * math.pi
        if math.cos(a) > .93:
            continue
        side = abs(math.sin(a))
        nx, nz = math.sin(a) / 4.3, math.cos(a) / 2.9
        th, tl = math.atan2(nx, nz), .34 + .10 * side
        q = cloth(220 + i, P2, P1, P3, 3, .46)
        up = lambda f, x, y, W, H, q=q: q(f, x, y * .55, W, H)
        low = lambda f, x, y, W, H, q=q: q(f, x, H * .55 / 1 * 1.0 + y * .45, W, H)
        add(f'lining_{i}a', 'body', (-4.3 * math.sin(a), 7.4, -2.9 * math.cos(a)), [((-2.25, 0, -.12), (4.5, 9.6, .24), up)], Ry(th) @ Rx(-tl) @ Ry(.3))
        add(f'lining_{i}b', f'lining_{i}a', (0, 9.2, 0), [((-2.25, 0, -.12), (4.5, 8.8 if side > .5 else 7.8, .24), low)], Rx(-.26 - .38 * side))
    for i, (a, L, w) in enumerate(((.62, 13.4, 3.5), (-.62, 13.4, 3.5), (1.25, 13.8, 4.0), (-1.25, 13.8, 4.0), (1.95, 13.4, 4.0), (-1.95, 13.4, 4.0), (2.7, 13.4, 4.5), (-2.7, 13.4, 4.5))):
        nx, nz = math.sin(a) / 4.6, math.cos(a) / 3.2
        add(f'panel_{i}', 'body', (-4.7 * math.sin(a), 7.0, -3.2 * math.cos(a)), [((-w / 2, 0, -.15), (w, L, .3), panel(K0, K1, K3))], Ry(math.atan2(nx, nz)) @ Rx(-.36))
    hem = lambda sd: band_paint(lambda t: 1.25 * (.75 + .25 * min(1, t * 4)) * (max(0 if t > .985 else .3, 1 if t < .45 else 1 - ((t - .45) / .55) ** 1.5)), lambda t, s, h, x, y: P3 if s < -h * .2 else P2 if s < h * .35 else P1, ink=.45, seed=sd)
    for sx in (-1, 1):
        for j, (x0, z0, x1, y1, z1) in enumerate(((3.2, -3.4, 8.6, 23.6, -8.0), (4.0, -2.4, 11.2, 23.8, -6.0), (4.6, -1.0, 13.8, 23.9, -3.4), (4.8, .8, 14.6, 23.9, .4), (4.4, 2.2, 13.0, 23.8, 5.0), (3.2, 3.2, 10.0, 23.7, 8.4))):
            a, b = np.array((sx * x0, 9.0, z0)), np.array((sx * x1, y1 - .85, z1))
            m1, m2 = a + (b - a) * np.array((.22, .42, .25)), a + (b - a) * np.array((.52, .80, .55))
            strip(f'hem_{"rl"[sx > 0]}{j}', 'body', smooth([a, m1, m2, b], 1 + (j < 4)), (sx * .35, -.30, -1 if j < 4 else 1), 2.5, hem(j), lap=.6, sway=.5)
    # the front: the snake sign's black cloth, the doubled purple tab beside it
    art = ['.........g......', '......ggggg.....', '....gg..g.gg....', '.....g...g.g....', '......g...gg....', '......g....g....', '.g...g......g...', '.gg.gg..pp..g...', '..ggg..pVVp.g...',
           '...gg...pp..g...', '....g......g....', '....g.g....g....', '...g..g...g.....', '...g......g.....', '...g...g..g.....', '...g..g.g.g.....', '...g...g..g.....', '...g......g.....', '..g..gg.g..g....', '..g..g.gg..g....']

    def sign(f, x, y, W, H):
        if f != 'front':
            return INK
        if x in (0, W - 1) or y in (0, H - 1):
            return INK
        if x in (1, W - 2) or y >= H - 3:
            return K3 if noise(x, y // 3, 5) > .25 else K2
        c = art[y - 6][x - 1] if 0 <= y - 6 < 20 and 0 <= x - 1 < 16 else '.'
        return {'g': S1 if noise(x, y, 3) > .4 else S0, 'p': P1, 'V': V2}.get(c, K0 if noise(x, y // 5, 8) > .4 else K1)
    add('front', 'body', (1.5, 7.4, -3.7), [((-4.0, 0, -.15), (8.0, 13.6, .3), sign)], Rx(-.30))

    def tab(vein):
        def p(f, x, y, W, H):
            if f not in ('front', 'back') or x in (0, W - 1) or y in (0, H - 1):
                return INK
            if x == 1 or y == H - 2:
                return P3
            m = W // 2
            return V2 if vein and (x == m and 3 < y < H - 3 or abs(x - m) == (y % 5) - 1 and y > 4 and y < H - 4 and y % 5 < 4) else P1
        return p
    add('tab_b', 'body', (-2.5, 7.2, -4.0), [((-1.5, 0, -.12), (3.0, 11.0, .24), tab(False))], (-.31, 0, .04))
    add('tab_a', 'body', (-2.1, 7.2, -4.3), [((-1.5, 0, -.12), (3.0, 8.2, .24), tab(True))], (-.31, 0, .01))
    for n_, ph in (('tab_a', 0), ('tab_b', .7), ('front', 1.2)):
        ya.SWAY[n_] = ((1.6, 0, .5), ph)


def snake():
    # the grey serpent: from the belt across his front, round his left side, behind him, out low at his right to a point
    pts = [(-3.0, 6.4, -4.4), (-1.4, 8.6, -5.6), (2.4, 10.0, -6.6), (6.6, 11.4, -6.4), (10.0, 13.6, -4.4), (11.2, 16.4, -.6), (9.4, 17.6, 4.2), (4.6, 17.8, 7.4), (-1.4, 17.6, 8.6), (-7.0, 17.4, 8.4), (-12.0, 18.4, 7.4), (-16.0, 20.4, 6.4), (-19.6, 23.0, 5.6)]
    pts = smooth(pts, 2)
    half = lambda t: 1.75 * (.86 + .14 * min(1, t * 8) if t < .74 else max(0 if t > .985 else .24, 1 - ((t - .74) / .26) ** 1.4))

    def out(i, m):                                                                                   # it lies on him: its broad side always away from his middle
        return (m[0] / 6, -.15, m[2] / 6 - .02)
    strip('serpent', 'body', pts, out, 3.5, serpent(half), lap=.8, sway=.35, thick=.3)
    # its black coil showing at his right hip
    pts = smooth([(-2.0, 9.0, 5.2), (-7.0, 7.0, 6.2), (-11.0, 8.6, 6.4), (-12.4, 12.0, 6.4), (-9.6, 14.4, 6.6), (-4.0, 13.8, 6.4)], 2)
    strip('shade', 'body', pts, (0, 0, -1), 3.5, band_paint(lambda t: 1.6, lambda t, s, h, x, y: K0 if s < -h * .3 and noise(x, y // 3, 5) > .6 else INK), lap=.9, thick=.4, sway=.3)


def limbs():
    wrap = lambda seed, step=5: wrap_paint(seed, step, K1, K0, K3)
    for side, sx in (('right', -1), ('left', 1)):
        arm, leg, s = side + '_arm', side + '_leg', side[0]
        cx = sx * 1.0
        add(f'{s}_upper', arm, (0, 0, 0), [((cx - 1.5, -1.8, -1.5), (3.0, 6.6, 3.0), wrap(3 + sx))])
        for j, (th, L) in enumerate(((-.8, 5.2), (0, 6.4), (.8, 5.4))):                               # cape straw riding on the shoulder
            t = -sx * math.pi / 2 + th
            add(f'{s}_tuft_{j}', arm, (cx - 1.4 * math.sin(t), -1.2, -1.4 * math.cos(t)), [((-1.5, 0, -.12), (3.0, L, .24), straw(140 + j + sx, 3.0, .34))], Ry(t) @ Rx(-.16) @ Ry(.25))
        fore = f'{side}_forearm'
        add(fore, arm, (cx, 4.4, 0), [((-1.35, -.5, -1.35), (2.7, 5.2, 2.7), wrap(11 + sx, 4)), ((-1.6, 3.0, -1.6), (3.2, 1.5, 3.2), wrap(17 + sx, 3))])
        if side == 'right':
            add('r_hand', fore, (0, 4.5, 0), [((-1.0, 0, -1.5), (2.0, 1.9, 3.0), wrap(23, 4))])
            for i in range(4):
                add(f'r_finger_{i}', 'r_hand', (0, 1.8, -1.15 + i * .77), [((-.35, 0, -.33), (.7, 1.6, .66), wrap(29 + i, 3))], (0, 0, -.25 - .06 * i))
            add('r_thumb', 'r_hand', (.4, .5, -1.6), [((-.35, 0, -.35), (.7, 1.5, .7), wrap(33, 3))], (-.4, 0, -.3))
        else:
            add('l_hand', fore, (0, 4.5, 0), [((-1.2, 0, -1.4), (2.4, 2.4, 2.8), wrap(23, 4))])
            for i in range(4):
                add(f'l_finger_{i}', 'l_hand', (-1.3, .25 + i * .56, 0), [((-.4, -.24, -1.55), (.8, .5, 2.9), lambda f, x, y, W, H: K3 if y == 0 and x % 4 == 1 else K1 if y == 0 else INK)])
        add(f'{s}_shank', leg, (0, 0, 0), [((-1.5, 0, -1.5), (3.0, 5.0, 3.0), flat(INK)), ((-1.35, 4.4, -1.35), (2.7, 5.4, 2.7), wrap(31 + sx, 4))])

        def boot(f, x, y, W, H, q=wrap(41 + sx, 5)):
            return INK if f == 'bottom' or y == H - 1 or (f == 'front' and x in (0, W - 1)) else K3 if y == 0 and f != 'back' else q(f, x, y, W, H)
        foot = f'{side}_foot'
        add(foot, leg, (0, 9.4, 0), [((-1.7, 0, -1.7), (3.4, 2.5, 3.6), boot), ((-1.9, 1.1, -3.3), (3.8, 1.5, 4.4), boot)])


def spear():
    """A wrapped black shaft, a wine-dark binding, and the forked, scaled purple head."""
    BUTT, ROOT, SC, DEG = 19.0, 20.0, 15.4, -71.0
    # the picture's own pixels, the root where the binding ends, the shaft's lean taken out
    L = lambda *pts: local([(440 + x / 2.6, y / 2.6) for x, y in pts], (440 + 335 / 2.6, 965 / 2.6), DEG, SC)
    out = L((300, 962), (305, 860), (340, 792), (347, 845), (408, 782), (450, 705), (447, 510), (455, 205), (508, 368), (560, 318), (620, 262), (638, 170), (618, 2), (690, 75), (716, 180), (770, 138), (915, 160),
            (830, 178), (752, 242), (722, 352), (575, 475), (553, 520), (548, 680), (594, 658), (515, 785), (382, 930), (375, 968))
    ins = L((313, 962), (318, 865), (333, 830), (345, 868), (418, 795), (466, 710), (462, 520), (465, 262), (505, 388), (570, 332), (634, 268), (652, 170), (640, 38), (680, 84), (708, 200), (775, 150), (872, 158),
            (822, 166), (742, 234), (712, 344), (565, 465), (541, 516), (538, 698), (572, 680), (504, 776), (370, 922), (362, 962))
    lo, hi = min(v for _, v in out), max(v for _, v in out)
    n = max(u for u, _ in out)
    LEN, V00 = math.ceil(n * 2) / 2 + .5, math.floor(lo * 2) / 2 - .5
    WID = math.ceil((hi - V00) * 2) / 2 + .5

    def draw(detail):
        b = Plate(LEN, WID, V00).poly(out, INK)
        if not detail:
            return b
        b.poly(ins, V2)
        ink = b.im.copy().load()

        def tone(u, v, c):
            if c == INK:
                return c
            x, y = int(u * 2), int((v - V00) * 2)
            k = (y * 3 + x + (3 if (x // 7) % 2 else 0)) % 9                                       # long scales, laid slantwise
            if k == 0 or (k == 1 and noise(x // 3, y, 3) > .55):
                return V0
            g = u / n
            m = noise(x // 4, y // 2, 9)
            return V3 if g + .5 * m > .95 else V2 if g + .5 * m > .55 else V1
        return b.tone(tone)
    face, back = draw(True), draw(False)
    z0 = -ROOT
    wrapd = lambda f, x, y, W, H: INK if (x + y) % 6 == 0 or f in ('front', 'back') else K3 if (x + y) % 6 == 1 and noise((x + y) // 6, 1, 2) > .4 else K1

    def bound(f, x, y, W, H):
        if f in ('front', 'back'):
            return INK
        a, b = (y, x) if f in ('top', 'bottom') else (x, y)                                    # a runs along the shaft
        k = (a + (b if (a // 6) % 2 else 2 - b) // 2) % 6
        return INK if k == 0 else M2 if k in (1, 5) else M0
    # in two lengths, joined at CUT: when he lashes with it the head flies out on a chain (link_*, hidden in the shaft till then)
    CUT = -8.0
    add('spear', 'l_hand', (0, 1.3, 0), [((-.55, -.55, CUT), (1.1, 1.1, BUTT - CUT), wrapd)])
    for i in range(LINKS):
        add(f'link_{i}', 'spear', (0, 0, CUT + .6), [((-.42, -.42, 0), (.84, .84, 5.0), lambda f, x, y, W, H, i=i: INK if f in ('front', 'back') or (x + y) % 4 == 0 else M2 if (x + y + i) % 4 == 1 else M0)])
    z0 -= CUT
    add('spear_head', 'spear', (0, 0, CUT), [((-.55, -.55, -ROOT + 7.0 - CUT), (1.1, 1.1, ROOT - 7.0 + CUT), wrapd), ((-.8, -.8, z0 - .6), (1.6, 1.6, 8.0), bound)]
        + [((x - .1, V00, z0 - LEN), (.2, WID, LEN), im.paint()) for x, im in ((-.55, face), (-.18, back), (.18, back), (.55, face))])
    # solid cores up the thick of the head, so it has body from the edge
    for i, (a, b, w) in enumerate((((340, 900), (440, 770), 1.6), ((500, 720), (505, 480), 1.8), ((520, 440), (660, 280), 1.8))):
        (u0, v0), (u1, v1) = L(a, b)
        d = np.array((0, v1 - v0, -(u1 - u0)))
        ln = float(np.linalg.norm(d))
        add(f'core_{i}', 'spear_head', (0, v0, z0 - u0), [((-.45, 0, -w / 2), (.9, math.ceil(ln * 2) / 2, w), lambda f, x, y, W, H: V0 if (y + x) % 4 == 0 else V1)], facing(d, (1, 0, 0)))
    # the wine-dark ribbon looped loosely round the shaft
    pts = []
    for i in range(15):
        t = i / 14
        a, r = -1.0 + t * 4.3 * math.pi, 2.4 + 1.5 * math.sin(t * math.pi * 3.2) ** 2
        pts.append((r * math.cos(a), r * math.sin(a), -9.5 + 21.0 * t))
    strip('ribbon', 'spear', pts, lambda i, m: (m[0], m[1], 0), 1.5, band_paint(lambda t: .75 * (1 if .06 < t < .94 else .7), lambda t, s, h, x, y: M2 if s < 0 else M1, ink=.36), lap=.5, sway=.25)


# ------------------------------------------------------------------------------------------------ pose, writing
def pose():
    """The picture's stance: the spear planted at his left, leaning out, the right arm hanging, feet apart."""
    up = frame((5.4, 5.6, .4), (1, 0, 0))
    F = frame((7.4, 1.6, -3.0), (0, 0, 1))
    tip = np.array((.326, -.945, .02))
    H = frame(F[:, 1], np.cross(F[:, 1], -tip))
    B = along(tip, (1, 0, 0))                                               # the fork's broad side to the viewer
    rt = frame((-2.6, 8.6, .4), (1, 0, 0))
    rl, ll = Rz(.12), Rz(-.12)
    return {'left_arm': up, 'left_forearm': up.T @ F, 'l_hand': F.T @ H, 'spear': H.T @ B, 'right_arm': rt, 'right_forearm': Rx(-.10) @ Rz(-.06),
            'right_leg': rl, 'right_foot': rl.T @ Ry(.30), 'left_leg': ll, 'left_foot': ll.T @ Ry(-.30), 'head': Ry(.10) @ Rx(.03)}


def parts():
    P = begin(UNITS)
    hat(); hair(); scarf(); clothes(); snake(); limbs(); spear()
    return P.s, P.parts


def main():
    ps, ls = parts()
    print('cubes, groups:', ya.write_bb(skin().px, ps.px, ls, pose(), 'si_adept'), 'sheet used:', ya.P.v + ya.P.row, '/', UNITS)
    print('the stance, for the renderer (xRot, yRot, zRot):')
    for n, m in pose().items():
        print(f'  {n:14}', ', '.join(f'{v:.3f}f' for v in ya.euler(m)))


if __name__ == '__main__':
    main()
