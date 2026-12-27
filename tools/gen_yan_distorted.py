"""Yan distorted, and his Hands (references in _ref/yan, never shipped; all drawn here).

  yan_distorted   just under four blocks: a cracked skull cap over a padlock, a grin under it, a ring round the neck, a chest wound in
                  white threads round blue ones, a broken gold hoop at the waist, a robe going black from the hem, no arms
  yan_hand_r, _l  each a claw two blocks long, palm down, fingers along -z, built round the part `hand` (its middle at y 12)

python -E tools/gen_index_models.py --only=yan_distorted      what the mod loads
python -E tools/gen_yan_distorted.py                          tools/blockbench/<name>.bbmodel + .png for all three

Rig: all under `body` (the skin is see-through). Yan: torso > skull > face, jaw; tail_0..; robe_i_j. A hand: hand > f0..f3 (index
first) > f0b > f0c, thumb > thumb_b > thumb_c; the chains to his shoulders are drawn by the renderer from `shackle`.
"""
import math
import numpy as np
import gen_you_adept as ya
from adept_kit import INK, Rx, Ry, Rz, add, begin, facing, hexc, noise, smooth, strip, tw
from gen_you_adept import across, flat, Sheet
from index_kit import (A0, A1, A2, A3, A4, B0, B1, B2, B3, B4, W0, W1, W2, W3, W4, cloak, coin, gold, links, lock, padlock, slotted, tube, white_cloth)

UNITS = 256
L0, L1, L2, L3, L4 = hexc(0x062A6E), hexc(0x0C52C8), hexc(0x1E8CF0), hexc(0x43D2F4), hexc(0xC4FBFF)      # the threads inside
GLOW = (L1, L2, L3, L4)
# (set by gen_index_distort.torn: where the glove's split, in these; each is a grey there)
TORN = False
K0, K1, K2, K3 = hexc(0xFE01FD), hexc(0xFE02FD), hexc(0xFE03FD), hexc(0xFE04FD)
UNDER = {K0: 255, K1: 226, K2: 182, K3: 118}
S0, S1, S2, S3 = hexc(0x2B2827), hexc(0x3D3937), hexc(0x55504D), hexc(0x7B7673)                            # scuffed black leather


def skin():
    return Sheet(64)


def bone(seed):
    def c(th, t, inside, x=0, y=0):
        v = tw.vnoise(th * 2.6 + 30, t * 3.4 + 4, seed, 1.0)
        g = tw.vnoise(th * 7 + 30, t * 7 + 4, seed + 1, 1.0) + .35 * t
        if abs(v - .5) < .022:
            return W4
        return hexc(0x7D7C84) if g > 1.02 else W2 if g > .82 else W1 if g > .58 else W0
    return c


def ink_strand(seed):
    def make(t0, t1, w, i):
        def p(f, x, y, W, H):
            t = t0 + (y + .5) / H * (t1 - t0)
            return None if t > .8 and noise(x, y, seed) > 1.4 - t else INK if noise(x, y // 3, seed) > .12 else B2
        return p
    return make


def drip(name, parent, at, L, w=.5, d=(0, 1, 0), n=(0, 0, -1), sway=.6):
    d = np.array(d, float)
    pts = [np.array(at, float) + d * L * t for t in (0, .5, 1)]
    strip(name, parent, pts, n, w, ink_strand(int(L * 7)), lap=.3, thick=.3, sway=sway)


def head():
    add('skull', 'torso', (0, -2.6, -.4), [((-1.7, -8.6, -1.4), (3.4, 7.0, 3.0), lambda f, x, y, W, H: INK if noise(x, y // 3, 3) > .2 else B2)])
    cloak('cap', 'skull', [(-12.3, .5, .5, 0, 0), (-12.0, 2.5, 2.4, 0, 0), (-10.9, 3.7, 3.6, 0, 0), (-9.2, 4.25, 4.1, 0, 0), (-7.7, 4.15, 4.0, 0, 0)], 14, bone(5), sway=None, hem=.10, seed=5, lift=.05)
    for i in range(22):                                                # ink running off its rim
        a = i / 22 * 2 * math.pi + .1
        if abs(math.sin(a)) < .42 and math.cos(a) > 0 and i % 2:
            continue
        L = .9 + 3.6 * noise(i, 2, 5) ** 1.5 * (.45 + .55 * abs(math.sin(a)))
        drip(f'run_{i}', 'skull', (-4.1 * math.sin(a), -8.3, -3.95 * math.cos(a)), L, .5 if i % 3 else 1.0, n=(-math.sin(a), 0, -math.cos(a)), sway=.5)
    # the lock where a face was, hung on two short chains
    shape = lambda v: 1.0 if v < .15 else 1.0 - (v - .15) * .42
    add('face', 'skull', (0, -7.9, -3.4), [((-2.5, 0, -.8), (5.0, 3.5, 1.6), padlock(shape, 2)), ((-1.8, .4, .5), (3.6, 2.6, 1.0), flat(A1))])
    for s in (-1, 1):
        links(f'face_chain_{"rl"[s > 0]}', 'skull', [(s * 3.2, -8.9, -3.3), (s * 1.9, -8.2, -4.2), (s * .5, -7.7, -4.2)], size=.6)
    # the jaw: a bowl of bone, teeth bared all along it
    add('jaw', 'skull', (0, -2.2, .4), [((-2.6, -.2, -2.4), (5.2, 1.0, 4.6), flat(INK)), ((-3.1, -2.7, -3.15), (6.2, 2.4, 3.6), flat(INK))])
    cloak('chin', 'jaw', [(-1.0, 3.9, 3.7, 0, 0), (.5, 3.7, 3.6, 0, 0), (1.9, 2.5, 2.7, -.2, 0), (2.7, .8, 1.0, -.3, 0)], 12, bone(9), sway=None, hem=0, seed=9, lift=.05, edge=W3)
    for i in range(9):
        a = (i - 4) * .27
        for up in (0, 1):
            add(f'tooth_{up}{i}', 'jaw', (-3.5 * math.sin(a), -1.45 - (.95 + .5 * abs(i - 4) / 4) * up, -3.5 * math.cos(a)), [((-.42, -.2, -.25), (.84, 1.0, .5), lambda f, x, y, W, H, up=up: INK if x == W - 1 and W > 1 and f == 'front' or y == (0 if up else H - 1) and f == 'front' and i % 3 == 0 else hexc(0xE9DFC4) if x == 0 else hexc(0xB9AF98))], (0, a, 0))
    # the tail of cloth, chained to the back of the skull, soaked at its end
    links('tail_chain', 'skull', [(-2.4, -11.6, 1.2), (-3.8, -12.9, 1.8), (-5.2, -12.6, 2.2)], size=.8)
    for k, (dz, w1, L, n) in enumerate(((0, 8.0, 32.0, (-.35, 0, -1)), (1.0, 7.0, 30.0, (.9, 0, -.6)))):
        half = lambda t, w1=w1: w1 / 2 * (.16 + .84 * min(1, t * 1.15) ** .8) * (1 if t < .96 else .9)

        def col(t, s, h, x, y, k=k):
            v = tw.vnoise(s / h * 3.2 + 20, t * 2 + k * 9, 14, 1.0)
            q = (t - .58) / .4 + .7 * (tw.vnoise(s * 1.1 + 30, t * 14, 15, 1.0) - .5)
            if q > .25:
                return B0 if noise(x, y // 5, 4) > .25 else B2 if q > .4 else W4
            return W4 if abs(v - .5) < .02 else W3 if v > .74 else W2 if v > .58 else W1 if v > .36 else W0
        pts = smooth([(-5.4, -12.8, 2.4 + dz), (-6.4, -8.0, 3.2 + dz), (-7.4, 2.0, 4.8 + dz), (-8.4, L - 21, 6.0 + dz), (-9.0, L - 11, 6.6 + dz)], 2)
        strip(f'tail_{k}', 'skull', pts, n, 8.0, ya_band(half, col, 40 + k), lap=.5, sway=.6)


def ya_band(half, col, seed):
    from adept_kit import band_paint
    return band_paint(half, col, ink=.5, nick=.12, seed=seed)


def hoop(name, parent, y, rx, rz, h, th, n, tilt, paint, gap=0.0, rz_c=0.0):
    add(name, parent, (0, y, rz_c), [], (tilt, 0, 0))
    q = lambda t: np.array((-rx * math.sin(t), 0, -rz * math.cos(t)))
    for i in range(n):
        a = gap + (2 * math.pi - 2 * gap) * (i + .5) / n
        e = (math.pi - gap) / n
        w = math.ceil(np.linalg.norm(q(a - e) - q(a + e)) * 2 + .3) / 2
        add(f'{name}_{i}', name, q(a), [((-w / 2, -h / 2, -th / 2), (w, h, th + .02 * (i % 2)), paint(i))], facing((0, 1, 0), (-math.sin(a) / rx, 0, -math.cos(a) / rz)))


def torso():
    add('torso', 'body', (0, -24.5, 0), [])
    head()
    hoop('halo', 'torso', -1.6, 6.6, 6.2, 1.1, .8, 18, -.10, lambda i: slotted(i))
    cloak('neck', 'torso', [(-3.6, 1.7, 1.6, 0, 0), (-1.2, 2.2, 2.0, 0, 0), (.6, 4.2, 3.2, 0, 0)], 10, white_cloth(31), sway=None, hem=0, seed=3, lift=.05)
    # the wound shell, open over the breast
    white = white_cloth(21)
    prof = [(-.2, 3.0, 2.4, 0, .02), (.6, 7.4, 3.6, 0, .30), (3.0, 8.6, 4.4, 0, .72), (6.5, 7.9, 4.6, 0, .86), (10.5, 5.6, 4.0, 0, .80), (13.5, 4.0, 3.2, 0, .55), (16.5, 4.9, 3.6, 0, .30), (18.0, 4.7, 3.6, 0, .22)]
    cloak('shell', 'torso', prof, 16, white, sway=None, hem=0, seed=21, lift=.12, edge=W3)

    def cavity(f, x, y, W, H):
        if f != 'front':
            return INK
        return INK if noise(x, y // 6, 7) > .25 else hexc(0x071226)
    add('cavity', 'torso', (0, 1.4, 0), [((-6.4, .2, -1.6), (12.8, 6.5, 3.6), cavity), ((-4.6, 6.6, -1.5), (9.2, 4.2, 3.4), cavity), ((-3.2, 10.6, -1.4), (6.4, 5.8, 3.2), cavity)])
    for i in range(15):                                               # the blue threads, hanging from a gold bar
        x = -4.9 + i * .7
        L = 9.4 - abs(x) * .75 + 1.6 * noise(i, 1, 8)
        cs = (L4, L3, L2, L1) if i % 3 == 0 else (L3, L2, L1, L0) if i % 3 == 1 else (L2, L1, L1, L0)
        strip(f'fibre_{i}', 'torso', [(x, 2.4, -2.2 - .35 * (i % 3)), (x * .86, 2.4 + L * .5, -2.5 - .3 * (i % 2)), (x * .62, 2.4 + L, -2.2)], (0, 0, -1), .5,
              lambda t0, t1, w, k, cs=cs, i=i: (lambda f, xx, y, W, H: cs[min(3, int((t0 + y / H * (t1 - t0)) * 2.4 + noise(xx, y // 3, i) * 1.4))]), lap=.2, thick=.3)
    for i, (y, w) in enumerate(((3.9, 10.6), (14.2, 5.6))):
        add(f'bar_{i}', 'torso', (0, y, -2.7), [((-w / 2, -.4, -.35), (w, .9, .7), lambda f, x, y, W, H: A1 if f == 'bottom' else A3 if x % 7 < 2 else A2 if x % 7 < 5 else A0)])
    # white thread wound across the opening, sagging, some turns crossing
    for i in range(17):
        y = 1.0 + i * .95
        g = np.interp(y, [p[0] for p in prof], [p[4] for p in prof])
        rx, rz = (np.interp(y, [p[0] for p in prof], [p[k] for p in prof]) for k in (1, 2))
        e = lambda s, yy: np.array((rx * math.sin(g + .12) * s, yy, -rz * math.cos(g + .12) - .25))
        k0, k1 = (noise(i, 1, 6) - .5) * 2.0, (noise(i, 2, 6) - .5) * 2.0
        sag = .7 + .9 * noise(i, 3, 6)
        pts = smooth([e(-1, y + k0 - sag * .4), np.array((-rx * .28, y + k0 * .4 + sag * .5, -rz - .35 - .12 * (i % 3))), np.array((rx * .28, y + k1 * .4 + sag * .5, -rz - .35 - .12 * (i % 3))), e(1, y + k1 - sag * .4)], 1)
        w = 1.0 if i % 4 == 0 else .5
        strip(f'wind_{i}', 'torso', pts, (0, 0, -1), w, lambda t0, t1, ww, k, i=i: flat(W0 if (i + k) % 4 else hexc(0xCDEBFA)), lap=.3, thick=.25)
    # gold plates where the arms should start
    for s in (-1, 1):
        t = 'rl'[s > 0]

        def plate(f, x, y, W, H):
            if f in ('front', 'back'):
                u, v = abs((x + .5) / W * 2 - 1), abs((y + .5) / H * 2 - 1)
                if u + v > 1.62:
                    return None
                return A4 if u + v > 1.25 else A0 if max(u, v) > .74 else A3 if (x + y) % 6 < 3 else A1
            return A3 if f == 'top' or (x if f in ('left', 'right') else y) == 0 else A2 if W < 3 or x % 3 == 1 else A1
        add(f'shoulder_{t}', 'torso', (s * 8.1, 3.4, .2), [((-2.6, -3.2, -.7), (5.2, 6.4, 1.4), plate), ((-1.6, -2.2, -1.3), (3.2, 4.4, .8), plate)], facing((s * -.12, 1, 0), (s, .12, 0)))
        links(f'arm_chain_{t}', 'torso', [(s * 8.6, 5.6, .4), (s * 9.3, 9.0, .6), (s * 9.9, 12.6, .4)], n=(0, 0, -1), size=1.0)
    # the hoop at the waist, broken in front, its seal in the break
    hoop('belt', 'torso', 15.6, 8.0, 6.4, 2.4, .9, 16, -.22, lambda i: gold(i * 3), gap=.42)
    coin('buckle', 'torso', (0, 17.6, -4.6), (0, 0, -1), 1.75, 4)


def robe():
    add('robe_root', 'body', (0, -7.6, 0), [])
    prof = [(0, 4.6, 3.5, 0, .02), (3.0, 5.8, 4.4, 0, .06), (12.0, 8.6, 6.4, .3, .13), (21.0, 11.4, 8.6, .6, .19), (29.5, 13.8, 10.4, 1.0, .23)]
    put = cloak('robe', 'robe_root', prof, 22, white_cloth(41, .56), hem=.22, seed=41, sway=.5, lift=.16)
    inner = lambda th, t, inside, x=0, y=0: INK if noise(int(th * 40), int(t * 9), 6) > .2 else B2 if t < .7 else B3
    cloak('under', 'robe_root', [(1.0, 3.6, 2.8, 0, 0), (12.0, 7.2, 5.2, .2, 0), (27.0, 11.6, 8.4, .7, 0)], 12, inner, hem=.18, seed=44, sway=.4, lift=.1)
    for i, (x, y) in enumerate(((-.9, 14.0), (.8, 16.6), (-1.3, 18.4), (1.6, 20.0), (-.6, 21.6), (1.0, 23.6), (-1.9, 23.0))):
        z = -np.interp(y, [1, 12, 27], [2.8, 5.0, 7.7]) - .45
        coin(f'seal_{i}', 'robe_root', (x, y, z), (0, -.18, -1), .75, i)
    strip('cord', 'robe_root', smooth([(.4, 2.0, -4.6), (2.0, 6.4, -6.0), (4.6, 8.4, -6.0), (5.6, 5.2, -4.4)], 2), (.2, 0, -1), .5, lambda t0, t1, w, i: flat(INK), lap=.2, thick=.35)
    for i, (x0, x1, y0, y1) in enumerate(((-1.4, 1.4, 6.0, 12.0), (1.3, -1.6, 6.6, 12.6), (-1.0, .9, 4.0, 5.2))):
        strip(f'lace_{i}', 'robe_root', [(x0, y0, -np.interp(y0, [0, 12], [3.6, 6.4]) - .5), (x1, y1, -np.interp(y1, [0, 12], [3.6, 6.4]) - .5)], (0, 0, -1), .5, lambda t0, t1, w, k: flat(W1), lap=.2, thick=.2)
    for i in range(30):                                               # ink still falling from it
        u = (i + .5) / 30
        at, n = put(u, 3.55 + .4 * noise(i, 1, 9))
        drip(f'fall_{i}', 'robe_root', at - n * .4, 3.2 + 4.2 * noise(i, 2, 9), 1.0 if i % 3 == 0 else .5, n=n * np.array((1, 0, 1)), sway=.9)


# ================================================================================================ the hands
def leather(seed, white=False):
    def p(f, x, y, W, H):
        v = tw.vnoise(x * .8 + {'front': 0, 'left': 17, 'back': 31, 'right': 47, 'top': 60, 'bottom': 70}[f], y * .5 + 9, seed, 1.7)
        if f in ('front', 'back', 'left', 'right') and x in (0, W - 1):
            return INK
        if TORN and v > .60:
            return K3 if v < .635 else K1 if v < .74 else K0
        return S3 if v > .80 else S2 if v > .64 else S1 if v > .46 else S0 if v > .2 else B0
    return p


def digit(name, parent, at, rot, lens, w, d, seed, curl):
    """A finger: three lengths, a gold spike on each joint, the last a hooked claw. Bends toward the palm (+z) about x."""
    up, piv, R = parent, at, rot
    lt = leather(seed)

    def seg(f, x, y, W, H):
        if f in ('left', 'right'):                                   # a worn pale rim along the under side
            a = across(f, x, W)
            if a > .74:
                return INK if a > .9 else (K2 if TORN else W3) if noise(int(y / 2), 1, seed) > .25 else S3
        return INK if y in (0, H - 1) else lt(f, x, y, W, H)
    kite = lambda f, x, y, W, H: A4 if y == 0 or f == 'top' else A1 if f in ('bottom', 'back') or y == H - 1 else A3
    for j, L in enumerate(lens):
        n = name + ('', 'b', 'c')[j]
        ww = w * (1, .92, .78)[j]
        dd = d * (1, .92, .8)[j]
        if j < 2:
            add(n, up, piv, [((-ww / 2, -.3, -dd / 2), (ww, L + .5, dd), seg), ((-ww / 2 + .3, L * .2, -dd / 2 - .3), (ww - .6, L * .55, dd * .8), seg)], R)
        else:
            add(n, up, piv, [((-ww / 2, -.3, -dd / 2), (ww, L * .42, dd), seg)], R)
            a, q = np.array((0, L * .30, 0)), 0.0
            for k, (l2, f) in enumerate(((L * .42, .80), (L * .42, .55), (L * .46, .28))):
                q += .24
                dv = np.array((0, math.cos(q), math.sin(q)))
                tube(f'{n}_nail{k}', n, a, a + dv * l2, ww * f, dd * f, lambda f_, x, y, W, H, k=k: INK if f_ in ('left', 'right') and across(f_, x, W) > .8 or k == 2 else S3 if f_ == 'front' and x == W // 2 else S1)
                a = a + dv * (l2 - .25)
        if j:
            add(f'{n}_spike', n, (0, 0, -dd / 2), [((-.55, -.9, -.8), (1.1, 1.9, 1.2), kite), ((-.3, -.7, -1.6), (.6, 1.0, 1.0), kite), ((-ww / 2 - .08, -.35, -.12), (ww + .16, .7, 1.0), lambda f, x, y, W, H: A3 if f == 'front' else A1)], (0, 0, 0))
        up, piv, R = n, (0, L, 0), Rx(curl[min(j, 1)])


def hand(sx):
    """sx = -1 his right hand, 1 his left; its thumb lies on the inner side."""
    P = begin(UNITS)
    LEN = 14.0
    # its own frame: y runs from the wrist to the knuckles, -z is the back of the hand
    turn = np.stack([(1, 0, 0), (0, 0, -1), (0, 1, 0)], 1).astype(float)
    add('hand', 'body', (0, 12, 0), [])
    add('palm', 'hand', (0, 0, 7.0), [((-3.4, .6, -1.8), (6.8, 6.0, 4.0), flat(INK)), ((-5.6, 5.4, -2.2), (11.2, 8.4, 4.6), flat(INK))], turn)

    def hide(th, t, inside, x=0, y=0):
        a = (th + math.pi) % (2 * math.pi) - math.pi                    # 0 on the back of the hand
        if inside:
            return INK
        e = 1.02 - .30 * t                                              # the steel plate's edges
        if t < .05 or t > .975:
            return A3 if (x + y) % 5 else A1
        if abs(a) < e and .16 < t < .93:
            if abs(a) > e - .07 or t < .19 or t > .90:
                return INK
            v = tw.vnoise(a * 5 + 20, t * 5 + 3, 11, 1.0) + .30 * (tw.vnoise(a * 14 + 20, t * 12, 12, 1.0) - .5)
            if TORN:
                return K0 if v > .58 else K1 if v > .42 else K2 if v > .27 else K3
            return W0 if v > .62 else W1 if v > .5 else W3 if v > .38 else S2 if v > .27 else S0
        if abs(abs(a) - e - .09) < .05 and t > .16:
            return A3 if noise(int(t * 30), 1, 5) > .3 else A1          # a gilt welt beside it
        if abs(abs(a) - 2.1) < .05:
            return W3 if noise(int(t * 26), 2, 5) > .35 else S2
        v = tw.vnoise(a * 4 + 40, t * 6 + 3, 13, 1.0)
        return S3 if v > .8 else S2 if v > .62 else S1 if v > .42 else S0 if v > .18 else INK
    cloak('back', 'palm', [(-.4, 3.0, 2.5, 0, 0), (1.2, 4.3, 3.2, 0, 0), (5.0, 5.9, 3.8, .1, 0), (10.0, 7.2, 3.9, .1, 0), (LEN, 7.4, 3.3, .1, 0)], 18, hide, sway=None, hem=0, seed=13, lift=.10)
    # knuckles: a gold cuff to each finger
    for i in range(4):
        x = -sx * (5.3 - i * 3.5)                                       # f0 (the index) next to the thumb
        tilt = Rz(.055 * sx * (1.5 - i) * -1 * -1)
        z = (.3, -.35, -.3, .4)[i]
        L = ((7.4, 6.2, 6.6), (8.2, 6.8, 7.0), (7.8, 6.4, 6.8), (6.6, 5.4, 5.8))[i]
        add(f'cuff_{i}', 'palm', (x, LEN - .9, z), [((-1.95, -.9, -2.2), (3.9, 2.2, 4.4), lambda f, xx, y, W, H, i=i: (A4 if y == 0 else A0) if y in (0, H - 1) and f not in ('top', 'bottom') else gold(i * 3)(f, xx, 1, W, 9)),
                                                         ((-2.05, -.3, -2.3), (4.1, .9, 4.6), gold(i + 5))], tilt)
        digit(f'f{i}', 'palm', (x, LEN + .6, z), tilt @ Rx((-.30, -.36, -.34, -.24)[i]), L, 3.1, 3.3, 60 + i * 7, (.50, .62))
        for k, (seg, y, l) in enumerate(((f'f{i}', 3.0, 3.6 + 3 * noise(i, 1, 2)), (f'f{i}b', 2.4, 2.8 + 4 * noise(i, 2, 2)), (f'f{i}c', 1.4, 2.0 + 3 * noise(i, 3, 2)))):
            if (i + k) % 3 != 2:
                drip(f'drip_{i}{k}', seg, (.8 * (-1) ** k, y, 1.3), l, 1.0 if k == 0 else .5, d=(0, 0, 1), n=(1, 0, 0))
    # the thumb, slung under the palm from its inner side
    T = facing((-sx * .62, .30, .78), (-sx * -.55, -.6, -.4))
    digit('thumb', 'palm', (-sx * 5.2, 4.2, 1.6), T, (5.6, 5.4, 6.4), 3.0, 3.2, 95, (-.62, .30))
    # the lock on its back, the shackle at the wrist, chains round and along it
    shape = lambda v: .62 + .38 * min(1, (v + 1) * 1.5) if v < .1 else 1 - (v - .1) * .62
    add('lock', 'palm', (0, 1.2, -4.1), [((-3.1, -1.4, -.8), (6.2, 7.0, 1.6), padlock(shape, 7))], (.10, 0, 0))
    add('shackle', 'palm', (0, -2.2, -1.2), [])
    for i in range(12):
        a, b = i / 12 * 2 * math.pi, (i + 1) / 12 * 2 * math.pi
        q = lambda t: np.array((3.0 * math.cos(t), 3.0 * math.sin(t), 0))
        tube(f'shackle_{i}', 'shackle', q(a), q(b) + (q(b) - q(a)) * .16, 1.2 + .02 * (i % 2), 1.1, lambda f, x, y, W, H, i=i: (A4, A3, A2, A1, A3, A2)[(i + y // 2) % 6] if f != 'back' else A1)
    for s in (-1, 1):
        t = 'rl'[s > 0]
        links(f'side_{t}', 'palm', smooth([(s * 2.4, 2.4, -4.6), (s * 4.9, 3.4, -3.2), (s * 6.2, 4.6, .2), (s * 4.6, 5.4, 3.7)], 2), n=lambda p: (p[0], 0, p[2]), size=1.15)
        links(f'long_{t}', 'palm', [(s * 1.6, 5.4, -4.6), (s * 2.6, 9.4, -4.6), (s * 3.6, 13.0, -4.1)], n=(0, 0, -1), size=1.0)
        links(f'wrist_{t}', 'palm', [(s * 1.6, .6, -4.4), (s * 2.9, -1.6, -3.0), (s * 2.0, -3.4, -1.6)], n=(0, 0, -1), size=.9)
    for i, (x, y) in enumerate(((-4.5, 8.0), (4.8, 6.6), (-2.0, 11.0), (2.6, 9.4))):
        drip(f'palm_drip_{i}', 'palm', (x, y, 3.0), 4.0 + 4.0 * noise(i, 5, 2), 1.0 if i % 2 else .5, d=(0, 0, 1), n=(1, 0, 0))
    return P.s, P.parts


def parts():
    P = begin(UNITS)
    torso(); robe()
    return P.s, P.parts


FIGURES = {'yan_distorted': parts, 'yan_hand_r': lambda: hand(-1), 'yan_hand_l': lambda: hand(1)}


def main():
    for n, fn in FIGURES.items():
        ps, ls = fn()
        for k in ('right_arm',):
            ya.SWAY.pop(k, None)
        print(n, 'cubes, groups:', ya.write_bb(skin().px, ps.px, ls, {}, n), 'sheet used:', ya.P.v + ya.P.row, '/', UNITS)


if __name__ == '__main__':
    main()
