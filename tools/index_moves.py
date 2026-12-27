"""The Proxies' and Proselytes' attacks, as clips for gen_index_anim.py (posed after the drawings in _ref/yan/poses_*.png, by eye).

A clip may go on past what a locked Proxy does of it: its last blows are for when they've unlocked (index/Proxy.MOVES has the ticks).
Gloria's chains: 'chain_<arm>' in a key's moves is where that chain's hook is, from the hand it runs out of (none: wound in), and
'bend_<arm>' what it curves out by on its way there.
"""
import math
import numpy as np
from adept_kit import facing
from adept_pose import R, solve
from gen_you_adept import Rx, Ry, Rz

BACK, FWD = (-3.0, 0, 3.4, 22), (2.6, 0, -3.2, -6)                                            # a stance: right foot back, left ahead
LUNGE_R, LUNGE_L = (-2.8, 0, 6.6, 26, 18), (2.5, 0, -6.0, -4)
AIR_R, AIR_L = (-2.4, 3.0, 7.6, 12, 40), (2.6, 2.2, 1.0, -4, 30)


def fighter(g, idle):
    def P(fist, tip, edge, lean=0, twist=0, z=0.0, v=(6.4, 9.6, .6), rf=BACK, lf=FWD, y=.6, look=None, **k):
        return solve(g, pos=(0, y, z), lean=lean, twist=twist, look=look or (0, lean * .4), w=(fist, tip, edge), v=v, rf=rf, lf=lf, **k)
    return P


def bow(P, idle, w, tip, edge):
    down = P(w, tip, edge, lean=42, v=(3.0, 9.4, -5.6), rf=(-2.2, 0, .4, 8), lf=(2.2, 0, -.2, -8), y=.3, z=1.2, look=(0, 22))
    return [(0, idle), (7, down), (15, down), (22, idle)]


def esther(g, idle):
    P = fighter(g, idle)
    over = P((-6.6, -3.6, 1.6), (.2, -.75, .63), (0, -.64, -.77), -6, 28, .5, (5.0, 6.6, -5.4))
    draw = P((-7.6, 3.6, 4.2), (.10, -.02, -1), (0, 1, 0), 2, 38, 1.2, (4.4, 4.4, -7.6), y=1.4)
    lunge = lambda z=-2.2, **k: P((-2.4, 3.4, -10.2), (0, -.02, -1), (0, 1, 0), **{**dict(lean=16, twist=-26, z=z, v=(7.6, 6.4, 5.4), rf=LUNGE_R, lf=LUNGE_L, y=2.6), **k})
    guard = P((-2.6, -1.6, -6.2), (.22, .96, -.16), (0, .1, -1), -4, 10, .8, (1.6, 6.8, -6.8), y=.8)
    cut = [(0, idle), (5, over), (7, P((-5.0, .2, -7.4), (.05, -.5, -.86), (0, .86, -.5), 8, 4, -1.0, (5.6, 9.0, -2.0))),
           (8, P((-.6, 7.6, -8.6), (.36, .46, -.81), (.2, .82, .5), 16, -24, -1.7, (6.4, 9.0, 2.4), lf=(2.6, 0, -5.0, -6))),
           (9.5, P((4.0, 10.8, -4.4), (.62, .56, .55), (.6, .2, .8), 18, -36, -1.8, (7.0, 7.6, 4.0), lf=(2.6, 0, -5.0, -6), y=1.4)),
           (12, P((4.2, 10.6, -4.0), (.62, .52, .58), (.6, .2, .8), 17, -37, -1.8, (7.0, 7.6, 4.0), lf=(2.6, 0, -5.0, -6), y=1.6)),
           (14, P((-.8, 8.8, -8.4), (.05, .42, -.9), (-.85, -.45, -.25), 14, -14, -2.2, (6.8, 8.0, 3.0), rf=(-3.0, 0, 4.4, 24), lf=(2.6, 0, -5.6, -6), y=1.8)),
           (15, P((-6.2, 3.0, -8.0), (-.5, -.30, -.81), (-.7, -.6, .3), 8, 12, -2.4, (6.6, 8.4, 1.6), rf=(-3.0, 0, 4.4, 24), lf=(2.6, 0, -5.6, -6), y=1.4)),
           (16.5, P((-10.2, -2.6, .6), (-.55, -.62, .56), (-.2, -.7, -.6), 2, 38, -2.2, (5.8, 7.8, -3.4), rf=(-3.0, 0, 4.4, 24), lf=(2.6, 0, -5.6, -6), y=1.4)),
           (19, P((-10.0, -2.2, 1.2), (-.52, -.60, .61), (-.2, -.7, -.6), 2, 38, -2.0, (5.4, 7.0, -4.4), rf=(-3.0, 0, 4.4, 24), lf=(2.6, 0, -5.6, -6), y=1.4)),
           (22, draw), (24, lunge(-3.2)), (28, lunge(-3.0)), (38, idle)]
    thrust = [(0, idle), (6, draw), (10, draw), (12, lunge()), (18, lunge(-2.0, lean=15)), (28, idle)]
    block = [(0, idle), (3, guard), (26, guard), (32, idle)]
    riposte = [(0, guard), (3, draw), (5, lunge()), (11, lunge(-2.0, lean=15)), (20, idle)]
    low = P((-7.6, 10.0, 4.4), (-.28, .42, .86), (0, .85, -.5), 14, 40, .6, (4.6, 8.6, -5.6), y=2.4)
    fly = P((-2.2, 2.6, -10.0), (0, -.02, -1), (0, 1, 0), 34, -26, -4.0, (7.8, 5.2, 6.4), rf=AIR_R, lf=AIR_L, y=-1.2, look=(0, -14))
    high = P((-2.6, -2.2, -8.8), (.05, -.62, -.78), (0, -.78, .62), -4, -14, -1.8, (7.6, 6.0, 5.0), lf=(2.6, 0, -5.2, -6))
    flower = [(0, idle), (6, low), (9, low), (11, P((-5.4, 10.4, -5.6), (-.1, .32, -.94), (0, -.94, -.32), 16, 6, -1.4, (6.0, 8.4, 1.0), y=2.0)),
              (12, P((-3.4, 4.8, -9.6), (0, .02, -1), (0, -1, 0), 8, -10, -1.8, (7.2, 7.0, 4.0), lf=(2.6, 0, -5.2, -6), y=1.4)), (13.5, high), (16, high),
              (19, draw), (21, fly), (26, fly), (29, P((-7.0, 9.0, 1.8), (-.4, .2, .89), (0, 1, 0), 10, 24, 0, (5.4, 8.0, -4.4), y=2.8)),
              (32, over), (34, P((-3.0, 4.0, -9.0), (.1, .0, -.99), (.3, .95, 0), 12, -10, -1.4, (6.2, 8.4, 1.6))),
              (35, P((3.6, 9.6, -5.6), (.72, .42, -.55), (.4, .8, .4), 18, -34, -1.8, (7.0, 7.6, 4.0), lf=(2.6, 0, -5.0, -6), y=1.6)),
              (37.5, P((5.4, 6.0, -5.2), (.93, .10, -.35), (-.2, .3, -.9), 12, -40, -1.8, (7.4, 7.4, 4.0), lf=(2.6, 0, -5.0, -6), y=1.6)),
              (39, P((-3.0, 3.8, -9.6), (.0, -.05, -1), (-1, 0, 0), 10, -4, -2.2, (7.6, 6.0, 3.6), lf=(2.6, 0, -5.6, -6), y=1.6)),
              (40, P((-9.8, .4, -4.0), (-.86, -.34, -.38), (-.4, .1, .9), 4, 30, -2.2, (8.0, 3.0, 4.0), lf=(2.6, 0, -5.6, -6), y=1.4)),
              (46, P((-10.0, .2, -3.6), (-.86, -.36, -.36), (-.4, .1, .9), 4, 31, -2.1, (8.0, 3.0, 4.0), lf=(2.6, 0, -5.6, -6), y=1.4)), (58, idle)]
    rise = P((-4.0, 1.0, -6.4), (.08, -.99, -.1), (0, -.1, -1), -6, 0, 0, (-1.4, 3.6, -6.8), rf=(-2.4, 0, 1.0, 14), lf=(2.4, 0, -1.0, -10), y=.4)
    unlock = [(0, idle), (6, rise), (22, rise), (26, P((-9.6, 9.4, 1.0), (-.5, .38, -.78), (-.7, .6, .3), 4, 26, 0, (7.0, 9.0, .4), y=1.0)), (32, idle)]
    kneel = P((-4.4, 9.4, -7.4), (.06, .99, .02), (0, 0, -1), 20, 0, 1.0, (-1.8, 9.8, -7.8), rf=(-2.6, 0, 5.4, 10, 50), lf=(2.6, 0, -3.4, -6), y=6.0, look=(0, 18))
    return dict(cut=cut, thrust=thrust, guard=block, riposte=riposte, flower=flower, unlock=unlock, down=[(0, idle), (9, kneel), (40, kneel)], bow=bow(P, idle, (-7.0, 10.6, -.6), (-.42, .30, -.86), (0, .8, .4)))


def hubert(g, idle):
    Q = fighter(g, idle)

    def P(*a, fold=0.0, **k):
        """fold: the blade swung back about its hinge to lie along his forearm (1: all the way)."""
        p = Q(*a, **k)
        if fold:
            p['rot']['scythe'] = p['rot']['scythe'] @ Rx(R(168 * fold))
        return p
    E = (0, .9, .3)
    cock = P((-7.8, 5.0, 3.6), (0, 0, -1), E, 2, 40, 1.0, (4.6, 5.0, -7.0), y=1.4, fold=1)
    punch = P((-2.0, 2.4, -10.0), (0, 0, -1), E, 14, -30, -2.4, (6.6, 6.4, 2.6), rf=LUNGE_R, lf=(2.5, 0, -5.2, -4), y=2.0, fold=1)
    lowl = P((4.6, 9.4, -4.6), (.80, .34, -.48), (-.3, .5, -.8), 16, -38, -1.4, (6.8, 6.0, 4.0), y=2.4)
    lowm = P((-3.0, 10.0, -9.0), (-.05, .22, -.97), (-.95, .1, 0), 18, -4, -1.8, (6.4, 6.6, 3.0), y=2.6)
    lowr = P((-9.4, 8.6, -1.4), (-.93, .16, .30), (-.2, .2, .95), 12, 34, -1.6, (5.2, 5.2, -4.6), y=2.4)
    cross = P((5.2, 6.4, -5.0), (.82, .26, -.50), (-.3, -.6, -.7), 8, -42, .2, (6.6, 4.6, -3.0), y=1.6)
    mid = P((-2.8, 3.0, -9.8), (-.12, -.12, -.98), (-.9, -.4, .1), 10, -4, -2.0, (6.4, 8.6, 2.0), lf=(2.6, 0, -5.4, -6), y=1.4)
    upr = P((-10.0, -1.8, .0), (-.70, -.44, .56), (-.3, -.6, .7), 4, 40, -2.0, (5.4, 9.2, -3.2), rf=(-3.0, 0, 4.6, 24), lf=(2.6, 0, -5.4, -6), y=1.4)
    knuckles = [(0, idle), (3, P((-7.4, 8.0, 1.6), (-.1, -.2, -.97), E, 0, 26, .6, (5.4, 6.4, -5.0), y=1.0, fold=.4)), (6, cock), (8, cock), (10, punch), (13, punch),
                (15, P((1.6, 7.0, -7.4), (.55, .1, -.83), E, 14, -30, -1.6, (6.8, 6.0, 3.0), y=2.2, fold=.45)), (17, lowl), (19, lowm), (20.5, lowr), (24, lowr),
                (27, cross), (29, cross), (31, mid), (32.5, upr), (37, upr), (46, idle)]
    sweep = [(0, idle), (6, cross), (11, cross), (13, mid), (14.5, upr), (19, upr),
             (21, P((-9.4, -2.4, -1.0), (-.75, -.52, .40), (.3, .5, -.8), 0, 42, -1.6, (5.2, 8.8, -3.8), lf=(2.6, 0, -5.4, -6), y=1.0)),
             (23, P((-3.0, 4.4, -9.6), (.1, .12, -.99), (.9, .4, .1), 14, -6, -2.6, (6.6, 8.4, 2.4), lf=(2.6, 0, -6.0, -6), y=2.0)), (24.5, P((4.6, 9.4, -4.8), (.86, .36, -.35), (.3, .4, .85), 18, -38, -2.6, (7.0, 6.6, 4.2), lf=(2.6, 0, -6.0, -6), y=2.4)),
             (30, P((4.6, 9.4, -4.6), (.86, .36, -.33), (.3, .4, .85), 17, -38, -2.4, (7.0, 6.6, 4.2), lf=(2.6, 0, -6.0, -6), y=2.4)), (40, idle)]
    wind = P((-8.0, 7.0, 4.2), (-.1, .02, -.99), E, 6, 40, 1.4, (4.8, 4.8, -7.0), y=2.2)
    drive = P((-2.6, 3.8, -9.8), (-.04, -.06, -1), E, 22, -28, -3.0, (6.8, 6.2, 4.6), rf=LUNGE_R, lf=LUNGE_L, y=2.8)
    ram = [(0, idle), (7, wind), (11, wind), (13, drive), (21, drive), (32, idle)]
    up = P((-4.6, -6.6, -1.6), (.06, -.72, .69), (0, -.69, -.72), -12, 10, .8, (3.6, -3.4, -5.2), y=-.4)
    down = P((-3.0, 10.4, -9.2), (.02, .40, -.92), (0, .92, .40), 32, -8, -2.8, (6.8, 7.0, 3.6), rf=LUNGE_R, lf=LUNGE_L, y=3.6, look=(0, -4))
    slam = [(0, idle), (8, up), (13, up), (14.3, P((-3.6, -1.6, -8.8), (.03, -.55, -.83), (0, .83, -.55), 6, 2, -1.6, (5.4, 2.0, -5.0), lf=LUNGE_L, y=1.0)), (15.3, down), (28, down), (40, idle)]

    def spin(q, tw=30, lean=14):
        """The great sweep: the blade held out, all of him turning."""
        return P((-8.8, 5.6, -5.0), (-.72, .10, -.68), (-.6, 0, .8), lean, tw, 0, (7.0, 4.6, 3.6), rf=(-3.6, 0, 2.6, 22), lf=(3.4, 0, -2.8, -8), y=2.8, yaw=q)
    coil = P((4.8, 8.6, -5.0), (.86, .20, -.47), (-.4, .2, -.9), 18, -44, .4, (6.4, 4.8, -4.6), y=3.6)
    finish = [(0, idle), (4, cock), (6, cock), (8, punch), (11, punch), (13, P((1.6, 7.0, -7.4), (.55, .1, -.83), E, 14, -30, -1.6, (6.8, 6.0, 3.0), y=2.2, fold=.45)), (14, lowl), (16, lowm), (17.5, lowr),
              (22, coil), (29, coil)] + [(30.5 + i * .9, spin(-40 + 400 / 6 * i)) for i in range(7)] + [(44, spin(368, 34, 10)), (56, idle)]
    rise = P((-8.6, 1.0, -4.6), (-.35, -.93, -.05), (-.9, .3, 0), -6, 14, 0, (5.6, 9.4, -1.0), y=.6)
    unlock = [(0, idle), (6, rise), (22, rise), (26, lowr), (32, idle)]
    kneel = P((-6.0, 11.2, -6.6), (-.5, .60, -.62), (0, .8, .4), 22, 0, 1.0, (3.6, 11.0, -5.4), rf=(-2.6, 0, 5.4, 10, 50), lf=(2.6, 0, -3.4, -6), y=6.0, look=(0, 14))
    return dict(knuckles=knuckles, sweep=sweep, ram=ram, slam=slam, finish=finish, unlock=unlock, down=[(0, idle), (9, kneel), (40, kneel)])


ARMS = [(f'{t}{i}', s, i, (.5, 6.0, 11.5)[i]) for s, t in ((-1, 'r'), (1, 'l')) for i in range(3)]


def gloria(b, raw, turned, still):
    """still(t): her standing pose at a phase; every key here is that, with arms, neck, root and chains said over it."""
    def unit(v):
        v = np.array(v, float)
        return v / np.linalg.norm(v)

    def P(up=None, fore=None, tips=None, bend=None, lean=0.0, yaw=0.0, roll=0.0, neck=(0, 0), pos=(0, 0, 0), a=0.0):
        """up/fore: each arm's two bones, tips/bend: its chain, as fn(side, row) in her own space; tips None: wound in."""
        d, move = {}, {}
        for n, s, i, y in ARMS:
            u0 = [(.55, .40, -.75), (.6, .30, -.75), (.6, .10, -.75)][i]
            f0 = [(.25, -.55, -.85), (.30, -.20, -.95), (.28, .05, -.95)][i]
            u = unit(up(s, i) if up else (s * u0[0], u0[1], u0[2]))
            f = unit(fore(s, i) if fore else (s * f0[0], f0[1], f0[2]))
            U, V = facing(u, (0, -1, -.3)), facing(f, (0, -1, .2))
            H = facing(unit((f[0] * .6, f[1] + (.1 if tips else .7), f[2] + .1)), (0, -.4, -1))
            d[f'arm_{n}'], d[f'arm_{n}_b'], d[f'arm_{n}_h'] = U, U.T @ V, V.T @ H
            if tips:
                hand = np.array((s * 2.6, y, -5.4)) + u * 5.2 + f * 8.0 + H @ np.array((0, 1.5, 0))
                move[f'chain_{n}'] = np.array(tips(s, i), float) - hand
                if bend:
                    move[f'bend_{n}'] = np.array(bend(s, i), float) - hand
        k = turned(b, {'neck': (neck[1], neck[0], 0)})
        p = raw({**k, **d}, root=Ry(R(yaw)) @ Rx(R(lean)) @ Rz(R(roll)), pos=pos)
        p['move'] = move
        return p
    idle = still(0)
    j = lambda s, i, k: math.sin(s * 2.1 + i * 1.7 + k)                                        # (none of the six quite alike)
    upa, dna = (lambda s, i: (s * .7, -.75, -.45)), (lambda s, i: (s * .25, .55, -.9))
    ahead = lambda s, i: (s * .30, .12 + .05 * i, -1)
    back = P(upa, lambda s, i: (s * .5, -.9, .25), lambda s, i: (s * (10 + 4 * i), -26 - 3 * j(s, i, 1), 16 + 3 * i), lambda s, i: (s * (12 + 3 * i), -20, -6), -9, neck=(0, 12))
    topp = P(upa, lambda s, i: (s * .3, -.9, -.5), lambda s, i: (s * (7 + 3 * i), -34 - 2 * i, -18), lambda s, i: (s * (10 + 3 * i), -26, 4), 2, neck=(0, 4))
    fall = P(ahead, lambda s, i: (s * .2, -.2, -1), lambda s, i: (s * (4 + 3 * i), -2 + 3 * i, -48 - 3 * j(s, i, 0)), lambda s, i: (s * (6 + 2 * i), -22, -30), 13, neck=(0, -8), pos=(0, 0, -2))
    hit = P(dna, dna, lambda s, i: (s * (3 + 4 * i), 22.5, -40 - 5 * j(s, i, 2)), lambda s, i: (s * (6 + 3 * i), -2, -42), 20, neck=(0, -14), pos=(0, 0, -3))
    lie = P(dna, dna, lambda s, i: (s * (4 + 5 * i), 23, -32 - 6 * j(s, i, 2)), lambda s, i: (s * (6 + 3 * i), 20, -24), 15, neck=(0, -10), pos=(0, 0, -2.4))

    def swing(q, r=44, y=8.0, trail=70, rise=0.0, lean=6, yaw=0.0):
        """All six out at the angle q round her (0 ahead, + to her left), each a little behind the last, curving after the hand."""
        def tip(s, i):
            a = R(q - 9 * i - (13 if s > 0 else 0))
            return r * math.sin(a), y + rise * math.sin(a) + 2.2 * (i - 1), -r * math.cos(a)

        def mid(s, i):
            a = R(q * .5)
            k = 1.15 if abs(q) > 90 else .7
            return r * k * math.sin(a), y + rise * .5 * math.sin(a), -r * k * math.cos(a)
        g = R(max(-70, min(70, q)))
        reach = lambda s, i: (math.sin(g) + s * .18, .10, -math.cos(g) - .15)
        return P(reach, reach, tip, mid, lean, yaw, -5 * math.sin(R(q)), neck=(max(-50, min(50, -q * .4)), 0))
    whip = [(0, idle), (6, back), (10, back), (11, topp), (12, fall), (13, hit), (18, lie), (21, swing(120, rise=-10, yaw=-24)), (23, swing(110, rise=-10, yaw=-26)), (24, swing(55, yaw=-10)), (25, swing(0)),
            (26, swing(-55, yaw=12)), (27, swing(-105, rise=6, yaw=26)), (32, swing(-115, y=18, yaw=26)), (42, idle)]
    turn = lambda t0, q0, q1, n, T: [(t0 + T * i / n, swing(q0 + (q1 - q0) * i / n, rise=5, yaw=-(q0 + (q1 - q0) * i / n) * .22)) for i in range(n + 1)]
    whirl = [(0, idle), (6, swing(160, y=14, yaw=-34)), (11, swing(168, y=12, yaw=-36))] + turn(12, 150, -165, 9, 6) + turn(21, -150, 165, 9, 6) + [(33, swing(168, y=18, yaw=-34)), (42, idle)]
    tuck = P(lambda s, i: (s * .8, .25, -.2), lambda s, i: (s * .35, -.25, -.9), None, None, -8, neck=(0, 10), pos=(0, 0, 1.4))
    shot = lambda z, w=5.0, lean=9: P(ahead, ahead, lambda s, i: (s * (w - i), 5 + 3.0 * i, z - 5 * j(s, i, 3)), lambda s, i: (s * (w + 5 - i), 3 + 3.4 * i, z * .5), lean, neck=(0, -6), pos=(0, 0, -2))
    chains = [(0, idle), (6, tuck), (11, tuck), (12, shot(-50, 12)), (13, shot(-104, 7)), (14, shot(-126, 4)), (18, shot(-124, 4, 6)), (22, shot(-44, 6, -4)), (26, tuck), (34, idle)]

    def hold(k, near=-19):
        """Whatever she has hold of, wrapped, and her head right down over it."""
        sh = 2.2 * (k % 2 * 2 - 1) if k else 0
        close = lambda s, i: (s * .55, .28 - .1 * i, -.8)
        return P(close, lambda s, i: (-s * .28, .22 - .16 * i, -.95), lambda s, i: (-s * (3.4 + (k % 2)), 4 + 5 * i, near - 2), lambda s, i: (s * 7.5, 5 + 5 * i, near + 1), 17 + (k % 2) * 5, sh, sh * .8, neck=(sh * 3, -20 - 5 * (k % 2)), pos=(sh * .2, 0, -2.6))
    grind = [(0, shot(-44, 6, -2)), (5, hold(0))] + [(t, hold(k)) for k, t in enumerate(np.arange(7, 31, 1.5).tolist(), 1)] + [(32, hold(0)), (35, P(lambda s, i: (s * 1, 0, -.6), lambda s, i: (s * .8, -.2, -.9), None, None, -10, neck=(0, 14))), (44, idle)]
    fan = [(0, idle), (6, tuck), (10, tuck)]
    for t, q in ((12, 26), (18, -26), (24, 0)):
        def volley(z, q=q):
            c, s_ = math.cos(R(q)), math.sin(R(q))
            rt = lambda x, y, zz: (x * c - zz * s_, y, zz * c + x * s_)
            g = lambda s, i: rt(s * .3, .1, -1)
            return P(g, g, lambda s, i: rt(s * (6 + 6 * i) * abs(z) / 100, 6 + 3 * i, z), lambda s, i: rt(s * (5 + 2 * i), 4 + 3 * i, z * .5), 9, neck=(-q * .8, -4), pos=(0, 0, -1.6), yaw=0)
        fan += [(t - 1, volley(-40)), (t, volley(-104)), (t + 2, volley(-108)), (t + 4, volley(-30))]
    fan += [(31, tuck), (42, idle)]
    rise = P(lambda s, i: (s, -.35 + .3 * i, -.25), lambda s, i: (s * .8, -.8 + .35 * i, -.3), lambda s, i: (s * (26 + 5 * i), -22 + 17 * i, -4), lambda s, i: (s * 24, -4 + 6 * i, -8), -10, neck=(0, 16), pos=(0, -1, 0))
    unlock = [(0, idle), (6, rise), (22, rise), (26, tuck), (32, idle)]
    slump = P(lambda s, i: (s * .5, .85, -.3), lambda s, i: (s * .15, .95, -.3), None, None, 22, neck=(8, -34), pos=(0, 3.0, -1), roll=4)
    return dict(whip=whip, whirl=whirl, chains=chains, grind=grind, fan=fan, unlock=unlock, down=[(0, idle), (10, slump), (40, slump)])
