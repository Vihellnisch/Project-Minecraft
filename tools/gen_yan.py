"""Yan, Messenger of the Index, and how he fights as a person: two looks of one rig (references in _ref/yan, never shipped; all drawn here).

  yan          as he delivers slips: the cloak clean and white, shirt and tie
  yan_battle   the cloak soaked black from the hem, light in threads where his chest should be
  index_id     that, as a player in his Identity wears it (worn())

python -E tools/gen_index_models.py --only=yan      what the mod loads
python -E tools/gen_yan.py [battle]                 tools/blockbench/<name>.bbmodel + .png, standing

The rig: gen_index's suit (right_forearm, r_hand, right_shin ...), the greatsword in his RIGHT hand (r_hand > greatsword); its
chains are parts of their own to fall away one by one (gs_chain_a, gs_chain_b, gs_chain_c, gs_lock); the cloak is cape_0..n.
"""
import math
import sys
import numpy as np
import gen_you_adept as ya
from adept_kit import INK, Rx, Ry, Rz, add, along, begin, frame, hexc, noise, Plate, smooth, strip, tw
from index_kit import *   # noqa: F401,F403
from index_kit import A0, A1, A2, A3, A4, B0, B1, B2, B3, B4, W0, W1, W2, W3, W4, T0, T1, T2, T3

UNITS = 256
FACE = [                       # 16 x 16, x 0 = his right (the viewer's left)
    'hhhhhhhhhhhhhhhh',
    'hhhhhhhhhhhhhhhh',
    'hhhhhhhhhhhhhhhh',
    'hhhhhhhhhhhhhhhh',
    'hhhhhhhhhhhhhhhh',
    'gssssssssssssssg',
    'gsssssssssssssss',
    'ssssssssssssssss',
    'ssbbbsssssbbbsss',
    'ssssssssssssssss',
    'ssskkksssskkksss',
    'sskddskssksddkss',
    'sssssssssssssssk',
    'spppssssssspppss',
    'dssssssmmssssssd',
    'ddssssssssssssdd',
]
FP = {'h': W2, 'g': W3, 's': hexc(0xF7ECE6), 'd': hexc(0xDDCAC4), 'p': hexc(0xF3D3CB), 'b': W3, 'k': hexc(0x70464A), 'm': hexc(0xB98583)}


def skin(battle=False):
    side = lambda f, x, y, W, H: W2 if noise(x, y // 5, 31) > .4 else W1
    return skin_of(FACE, FP, side, battle)


def hair():
    c = (W0, W1, W2, W3)

    def cap(f, x, y, W, H):
        v = tw.vnoise(x * .9 + 11, y * .22 + 3, {'front': 1, 'left': 2, 'back': 3, 'right': 4, 'top': 5, 'bottom': 6}[f], 1.6)
        return W3 if f == 'bottom' else W2 if v > .72 else W1 if v > .5 else W0
    add('hair', 'head', (0, 0, 0), [((-4.08, -8.2, -4.08), (8.16, 2.8, 8.16), cap), ((-3.3, -9.0, -3.2), (6.6, .8, 6.6), cap), ((-4.15, -5.6, -.4), (8.3, 5.4, 4.6), cap)])
    # locks lying over the skull, side by side from the parting round the back
    for i, a in enumerate(np.linspace(-2.55, 2.55, 13)):
        s, k = math.sin(a), math.cos(a)                                   # a = 0 behind him
        L = 1.2 if abs(a) < 2 else -.6
        g = 1 / (abs(s) ** 5 + abs(k) ** 5) ** .2                # a skull is rounder than its box, not a ball
        q = lambda r, y: (r * s * g, y, r * k * g)
        lock(f'back_{i}', 'head', [q(.8, -9.6), q(3.4, -9.3), q(4.6, -7.9), q(4.85, -5.0), q(4.75, -1.8), q(4.35, L + .8 * (i % 3))], lambda j, m, s=s, k=k: (s, (-3, -1, -.3, 0, 0)[j], k), 3.0, 10 + i, c, k=1, root=.55)
    F = lambda j, m: (0, -.25, -1)
    # the fringe: one long fall over his right eye, sweeps to his left, two of them black at heart
    lock('fr_a', 'head', [(.2, -9.1, -3.6), (-1.9, -7.9, -4.75), (-3.4, -5.2, -5.05), (-3.9, -2.2, -5.0), (-3.7, .9, -4.6)], F, 3.0, 30, c, k=2, tip=1.7)
    lock('fr_b', 'head', [(-2.0, -8.9, -3.4), (-3.9, -7.2, -4.4), (-4.75, -4.4, -4.4), (-4.7, -.4, -4.1)], lambda j, m: (-.6, -.1, -1), 2.5, 31, c, tip=1.7)
    lock('fr_c', 'head', [(-.2, -9.0, -3.9), (-.9, -7.3, -4.85), (-1.3, -5.4, -5.0), (-1.2, -3.5, -4.9)], F, 2.0, 32, c, streak=.62)
    lock('fr_d', 'head', [(.0, -9.1, -3.8), (.9, -7.9, -4.8), (1.6, -6.4, -5.0), (1.5, -4.6, -4.9)], F, 2.5, 33, c)
    lock('fr_e', 'head', [(.3, -9.2, -3.6), (2.0, -8.0, -4.8), (3.5, -6.0, -4.95), (4.6, -3.6, -4.2)], lambda j, m: (.35, -.3, -1), 2.5, 34, c, streak=.42)
    lock('fr_f', 'head', [(.8, -9.2, -2.8), (3.2, -8.4, -4.0), (4.6, -6.0, -3.6), (4.85, -2.6, -3.0)], lambda j, m: (.8, -.3, -.8), 2.5, 35, c)
    lock('fr_g', 'head', [(2.0, -9.1, -1.5), (4.4, -7.8, -2.4), (4.95, -4.6, -2.0), (4.8, -.2, -1.8)], lambda j, m: (1, -.2, -.2), 2.5, 36, c)
    lock('fr_h', 'head', [(-2.0, -9.1, -1.2), (-4.4, -7.8, -2.0), (-4.95, -4.6, -1.8), (-4.8, .4, -1.4)], lambda j, m: (-1, -.2, -.2), 2.5, 37, c)
    # the pins by his ear
    add('pin', 'head', (4.75, -3.0, -3.7), [((-.2, 0, -.3), (.4, 2.4, .6), lambda f, x, y, W, H: hexc(0x4A3324) if y % 2 else hexc(0x86624A))], (.5, 0, 0))
    # the tail: gathered high at his right, bound in gold, falling to the hip
    add('knot', 'head', (-2.9, -9.0, 1.4), [((-1.1, -1.3, -1.1), (2.2, 1.3, 2.2), gold(2))], (-.35, 0, -.5))
    puff = lambda f, x, y, W, H: W3 if f == 'bottom' else W2 if (x + (y // 3)) % 5 == 0 else W0 if (x + y) % 7 else W1
    add('puff', 'knot', (0, -1.1, 0), [((-1.4, -1.7, -1.4), (2.8, 2.0, 2.8), puff), ((-1.0, -2.3, -1.0), (2.0, .8, 2.0), puff)])
    for i, (dx, dz, n, w, L) in enumerate(((0, 0, (-1, 0, .25), 3.0, 15.4), (.5, .9, (-.35, 0, 1), 3.0, 16.6), (.9, .2, (.3, 0, -1), 2.5, 13.8))):
        x0, z0 = -4.4 + dx, 2.0 + dz
        lock(f'pony_{i}', 'head', [(x0 + .8, -11.2, z0 - .2), (x0 - .7, -10.4, z0 + .3), (x0 - 1.2, -6.6, z0 + .6), (x0 - 1.3, -1.2, z0 + 1.1), (x0 - 1.0, 4.4, z0 + 1.7), (x0 - .6, L - 7, z0 + 2.0)], n, w, 50 + i, c, k=1, sway=.8, tip=2.2)
    # the one lock that won't lie down
    lock('ahoge', 'head', [(.6, -8.9, -.6), (.6, -11.2, -1.2), (1.9, -12.6, -1.8), (4.0, -12.3, -2.2), (5.4, -10.6, -2.4)], lambda j, m: (-.35, -.9, -.5) if j > 1 else (-.8, -.2, -.5), 1.5, 60, c, k=2, tip=2.0, sway=.8)


def cape(battle):
    col = white_cloth(7, .62 if battle else 0.0)
    prof = [(-.1, 4.4, 4.1, 0, .12), (.7, 7.4, 4.5, .1, .30), (2.8, 8.7, 4.7, .3, .55), (9.0, 8.7, 5.0, .8, .80), (16.0, 9.0, 5.9, 1.7, .92), (23.2, 10.6, 7.6, 3.0, .98)]
    put = cloak('cape', 'body', prof, 13, col, seed=7, hem=.10 if battle else .02)
    collar('body')
    # rank tabs on his left shoulder, a cord from the brooch
    for i in range(2):
        add(f'rank_{i}', 'body', (5.6 + i * .7, .55 + i * .75, -3.65), [((-1.0, -.25, -.2), (2.0, .55, .5), gold(i * 4))], Rz(.42) @ Rx(-.55))
    strip('cord', 'body', smooth([(-3.0, 2.3, -4.9), (-.6, 3.4, -5.2), (2.2, 2.6, -5.0), (4.3, .9, -4.2)], 2), (0, -.3, -1), .5, lambda t0, t1, w, i: flat(INK), lap=.2, thick=.3)
    if battle:
        for i, (u, l) in enumerate(((.07, 4.1), (.13, 4.6), (.93, 4.2), (.87, 4.65), (.42, 4.3), (.60, 4.6), (.03, 4.7), (.97, 3.7))):
            at, n = put(u, l)
            coin(f'seal_{i}', 'body', at, n, .75, i)
        # threads of light hanging out of the open collar
        for i, (x, x1, L) in enumerate(((-3.4, -3.0, 6.5), (-2.9, -2.0, 4.6), (3.2, 2.7, 5.4), (3.7, 3.6, 7.4), (2.6, 1.6, 3.6))):
            strip(f'thread_{i}', 'body', [(x, 2.6, -4.4), (x1, 2.6 + L * .5, -4.0), (x1 + .4 * (-1) ** i, 2.6 + L, -3.5)], (0, 0, -1), .5, lambda t0, t1, w, k: flat(W0), lap=.2, thick=.2, sway=.7)
        for i, x in enumerate((-1.0, -.2, .7)):
            strip(f'glow_{i}', 'body', [(x, 1.6, -2.7), (x * 1.2, 4.4 + i % 2, -2.75)], (0, 0, -1), .5, lambda t0, t1, w, k: lambda f, x, y, W, H: T3 if y < H * .6 else T2, lap=.2, thick=.2)


def greatsword(battle):
    """A slab of a blade, black along both edges round a steel heart, a chain laid down its middle and a lock on the root."""
    ROOT, LEN, HW, BACK = 2.4, 33.0, 3.0, 5.4          # (as long as he is tall, and the same one however he looks)
    b = Plate(LEN, 7, -3.5)
    b.poly([(0, -HW), (LEN - 4.4, -HW), (LEN - .5, -.6), (LEN - .5, .6), (LEN - 4.4, HW), (0, HW)], INK)
    b.poly([(0, -1.7), (LEN - 6.0, -1.7), (LEN - 3.0, 0), (LEN - 6.0, 1.7), (0, 1.7)], W2)

    def tone(u, v, c):
        ink = battle and tw.vnoise(u * 1.1 + 5, v * 1.7 + 9, 8, 1.6) + .28 * (u / LEN) > .78
        if c == INK or ink:
            if u > LEN - 4.6 and abs(abs(v) - 1.2) < .3 and c != INK:
                return A3
            e = abs(v)
            return B4 if 2.55 > e > 2.25 and noise(int(u), 1 if v > 0 else 2, 4) > .25 and not ink else B2 if e > 1.8 and e < 2.3 else INK if not ink or noise(int(u * 2), int(v * 2), 5) > .2 else B3
        if abs(v) < .3:
            return W4
        a = abs(v)
        n = noise(int(u * .7), int(v * 2), 3)
        return W0 if .5 < a < 1.0 and n > .3 else W3 if a > 1.4 else W2 if n > .5 else W1
    b.tone(tone)
    edge = Plate(LEN, 7, -3.5).poly([(0, -HW), (LEN - 4.4, -HW), (LEN - .5, -.6), (LEN - .5, .6), (LEN - 4.4, HW), (0, HW)], INK).tone(lambda u, v, c: B2 if noise(int(u), int(v), 2) > .8 else INK)
    heart = Plate(LEN, 7, -3.5).poly([(0, -2.2), (LEN - 6.5, -2.2), (LEN - 3.5, 0), (LEN - 6.5, 2.2), (0, 2.2)], INK).tone(lambda u, v, c: b.im.getpixel((min(b.im.width - 1, int(u * 2)), int((v + 3.5) * 2)))[:3])
    grip = lambda f, x, y, W, H: INK if (x + y) % 4 == 0 else B3 if (x + y) % 4 == 1 else B1
    bx = [((-.6, -.6, -ROOT + .8), (1.2, 1.2, ROOT + BACK), grip), ((-.85, -.85, BACK + .6), (1.7, 1.7, 1.2), gold(1)), ((-.75, -.75, -ROOT), (1.5, 1.5, 1.0), gold(4))]
    bx += [((x - .1, -3.5, -ROOT - LEN), (.2, 7, LEN), im.paint()) for x, im in ((-.55, heart), (-.3, b), (0, edge), (.3, b), (.55, heart))]
    add('greatsword', 'r_hand', (0, 1.1, 0), bx)

    # the guard: a broad gold block, flaring toward the blade
    def guard(f, x, y, W, H):
        if f in ('left', 'right'):
            a, v = across(f, x, W), abs((y + .5) / H * 2 - 1)
            if v > 1 - max(0, a - .35) * .75:
                return None
            if v > .93 - max(0, a - .35) * .75 or a < .1:
                return A0
            return A4 if .1 < a < .3 or abs(v - .45) < .10 else A1 if a > .8 or noise(int(v * 9), 1, 3) > .7 else A3 if v < .5 else A2
        return A3 if (x + y) % 3 else A1
    add('gs_guard', 'greatsword', (0, 0, -1.9), [((-1.0, -3.7, -2.6), (2.0, 7.4, 3.2), guard)])
    ring_n = lambda sx: (sx, 0, 0)
    for sx in (-1, 1):
        t = 'rl'[sx > 0]
        # the lock: a gold cross-shaped plate with a keyhole
        plate = padlock(lambda v: .56 + .44 * abs(v) ** 1.4, 5)
        add(f'gs_lock_{t}', 'greatsword', (sx * 1.0, 0, -4.5), [((-2.0, 0, -.25), (4.0, 4.5, .5), plate)], facing((0, 0, -1), (sx, 0, 0)))
        for nm, y0, z0, y1, z1 in (('a', 1.5, -5.0, 3.5, -2.6), ('a2', -1.5, -5.0, -3.5, -2.6), ('b', 1.5, -8.6, 3.2, -10.6), ('b2', -1.5, -8.6, -3.2, -10.6)):
            links(f'gs_chain_{nm}_{t}', 'greatsword', [(sx * .95, y0, z0), (sx * 1.0, y1, z1)], ring_n(sx), .85)
        links(f'gs_chain_c_{t}', 'greatsword', [(sx * .85, 0, -9.0), (sx * .85, 0, -ROOT - LEN + 3.5)], ring_n(sx), .95)


def pose(battle=True):
    """Standing, the sword dragged behind him on his right, its point on the ground (clean or soaked, the same)."""
    F = lambda d, x=(1, 0, 0): frame(d, x)
    ru, rf = F((-1.6, 6.0, -1.0)), F((.3, 5.6, -2.2))
    H = frame(rf[:, 1], (.5, 0, 1))
    blade = along((-.62, .30, .72), (.35, .9, 0))
    lu, lf = F((1.2, 6.2, .4)), F((-.8, 5.8, -1.6))
    r = {'right_arm': ru, 'right_forearm': ru.T @ rf, 'r_hand': rf.T @ H, 'greatsword': H.T @ blade, 'left_arm': lu, 'left_forearm': lu.T @ lf}
    rl, ll = Rz(.05) @ Ry(.18), Rz(-.05) @ Ry(-.18)
    return {**r, 'right_leg': rl, 'left_leg': ll, 'head': Rx(.10) @ Ry(.10)}


def parts(battle=False):
    P = begin(UNITS)
    hair(); jacket(battle); limbs(); cape(battle); greatsword(battle)
    return P.s, P.parts


def worn():
    """The Identity's: all of the battle look but his hair and his skin; the player's own head goes on it (nothing else of theirs shows)."""
    P = begin(UNITS)
    add('under', 'body', (0, 0, 0), [((-4, 0, -2), (8, 12, 4), suit_body(True))])
    jacket(True); limbs(); cape(True); greatsword(True)
    return P.s, P.parts


def main():
    battle = 'battle' in sys.argv
    n = 'yan_battle' if battle else 'yan'
    ps, ls = parts(battle)
    print('cubes, groups:', ya.write_bb(skin(battle).px, ps.px, ls, pose(battle), n), 'sheet used:', ya.P.v + ya.P.row, '/', UNITS)


if __name__ == '__main__':
    main()
