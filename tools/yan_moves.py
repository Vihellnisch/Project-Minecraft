"""Yan's fight and what comes before and after it, as clips for gen_index_anim.py (posed after _ref/yan/poses_*.png, by eye).

The claws: the ticks their blows land at are index/YanHand.Act's. Lengths here are the model's; in the game a claw is drawn
YanHand.SIZE times that.
"""
import math
import numpy as np
from adept_pose import R
from gen_you_adept import Rx, Ry, Rz


def hand(b, sx, raw, turned, loop):
    def claw(curl=0.0, a=None, spread=0.0, thumb=0.0, k=5.0, root=np.eye(3), y=0.0, z=0.0, x=0.0, each=None):
        """curl: degrees each finger joint closes by (less than nothing: opens); each: that, finger by finger (the index first)."""
        d = {}
        for i in range(4):
            c = curl if each is None else each[i]
            w = 0 if a is None else k * math.sin(a + i * .8)
            d[f'f{i}'] = (c * .8 + w, 0, sx * spread * (i - 1.5))
            d[f'f{i}b'] = (c * 1.15 + w * .8, 0, 0)
            d[f'f{i}c'] = (c * 1.0 + w * .6, 0, 0)
        w = 0 if a is None else k * .6 * math.sin(a + 3.4)
        # (shut, the thumb goes across under the fingers, not out ahead of them)
        d['thumb'], d['thumbb'], d['thumbc'] = (w, 0, -sx * thumb * 2.05), (thumb * .9 + w, 0, 0), (thumb * .9, 0, 0)
        return raw(turned(b, d), root=root, pos=(sx * x, y, z))
    X, Y, Z = (lambda d: Rx(R(d))), (lambda d: Ry(R(sx * d))), (lambda d: Rz(R(sx * d)))
    idle = loop(12, 70, lambda a: claw(0, a, root=X(3 * math.sin(a)) @ Z(2.5 * math.cos(a)), y=1.4 * math.sin(a + .7)))
    still = idle[0][1]
    shut = dict(curl=62, thumb=34)
    up = Z(-8) @ X(-86)
    # Giant Fist: drawn back shut, then driven through (13: it's going; 15: it's there)
    fist = [(0, still), (5, claw(34, thumb=16, root=X(-16), z=6, y=-2)), (10, claw(**shut, root=X(-10) @ Z(12), z=13, y=-3)), (13, claw(**shut, root=X(-4) @ Z(8), z=15, y=-3)),
            (15, claw(**shut, root=X(4), z=-9, y=1)), (22, claw(**shut, root=X(3) @ Z(-4), z=-8, y=1)), (36, still)]
    # Compress: up over them, wide open, and down flat (21)
    flat = dict(curl=-6, spread=9, thumb=-6)
    over = claw(-16, spread=9, thumb=-10, root=X(-12), y=-28, z=4)
    compress = [(0, still), (8, claw(-14, spread=7, thumb=-8, root=X(-34), y=-20, z=5)), (14, over), (18, claw(-18, spread=10, thumb=-10, root=X(-16), y=-31, z=5)), (21, claw(**flat, root=X(3), y=7.5, z=0)),
                (24, claw(6, spread=8, thumb=4, root=X(2), y=8, z=0)), (33, claw(12, spread=7, thumb=6, root=X(3), y=7.5)), (46, still)]
    # Flurry of Fists: a punch (9), the back of it across (19), and both of those again as one from above (31)
    side = Z(74)
    flurry = [(0, still), (5, claw(**shut, root=X(-10) @ Z(8), z=10, y=-2)), (7, claw(**shut, root=X(-6), z=11, y=-2)), (9, claw(**shut, root=X(4), z=-10, y=1)), (12, claw(**shut, root=X(3), z=-8, y=1)),
              (16, claw(-8, spread=6, thumb=-4, root=Y(-58) @ side, x=9, z=3, y=-4)), (18, claw(6, spread=5, root=Y(-20) @ side, x=4, z=-6, y=-2)), (19, claw(10, spread=4, root=Y(18) @ side, x=-4, z=-7, y=0)),
              (21, claw(14, spread=4, root=Y(56) @ side, x=-9, z=-2, y=0)), (27, claw(**shut, root=X(-52), y=-22, z=8)), (29, claw(**shut, root=X(-58), y=-24, z=9)), (31, claw(**shut, root=X(22), y=5, z=-6)),
              (37, claw(**shut, root=X(20), y=6, z=-6)), (50, still)]
    # Baleful Brand: one finger writes it on the air (8 to 24), and puts it to them (28)
    point = dict(each=(-8, 58, 62, 62), thumb=30)
    pen = [(-7, -6), (6, -9), (-6, 2), (7, 4), (0, -11), (1, 7), (-8, 6), (5, -4)]
    brand = [(0, still), (6, claw(**point, root=X(-38), y=-6, z=4))] + \
            [(8 + 2 * i, claw(**point, root=X(-30 + py * 1.6) @ Y(px * 1.9), x=px * .8, y=-7 + py * .6, z=1 - 2 * (i % 2))) for i, (px, py) in enumerate(pen)] + \
            [(25, claw(**point, root=X(-44), y=-9, z=8)), (28, claw(**point, root=X(8), y=0, z=-9)), (33, claw(**point, root=X(7), y=0, z=-8)), (44, still)]
    # Lock: upright, every finger wide (14), then shut on nothing (18): it's their arm that shuts
    wide = lambda y=-5.0, **k: claw(-20, spread=13, thumb=-14, root=up, y=y, **k)
    lock = [(0, still), (8, claw(-10, spread=8, thumb=-8, root=Z(-4) @ X(-60), y=-3)), (13, wide()), (16, wide(-6.5)), (18, claw(**shut, root=up @ Z(18), y=-3)), (28, claw(**shut, root=up @ Z(26), y=-2)), (40, still)]
    limp = lambda a, y=9.5: claw(26 + 3 * max(0, math.sin(a * 3)) ** 6, None, spread=3, thumb=8, root=X(9) @ Z(16), y=y)
    rise = [(0, limp(0)), (7, claw(58, thumb=30, root=X(12) @ Z(10), y=8)), (10, claw(62, thumb=34, root=X(8) @ Z(4), y=7)), (16, claw(-18, spread=11, thumb=-12, root=X(-50), y=-9)), (21, claw(-16, spread=10, thumb=-12, root=X(-44), y=-9)), (32, still)]
    fall = [(0, still), (4, claw(-20, spread=8, thumb=-10, root=X(-26) @ Z(-14), y=-4, z=4)), (12, claw(10, spread=5, root=X(-6) @ Z(20), y=6)), (15, claw(20, spread=3, thumb=8, root=X(12) @ Z(18), y=10)), (18, limp(0))]
    hurt = [(0, still), (2, claw(18, thumb=10, root=X(-14) @ Z(-12), z=5, y=-1)), (12, still)]
    # for the one who's taken after him: come in open round somebody, shut on them (24) and held; and up out of the floor
    seize = [(0, still), (8, claw(-16, spread=8, thumb=-12, root=X(-8), z=5, y=-2)), (20, claw(-20, spread=10, thumb=-16, root=X(-10), z=6, y=-3)), (24, claw(44, spread=2, thumb=26, root=X(4), z=-3, y=0)),
             (27, claw(38, spread=2, thumb=22, root=X(3), z=-2, y=0)), (33, claw(38, spread=2, thumb=22, root=X(3), z=-2, y=0)), (40, still)]
    return {'seize': seize, 'idle': idle, 'walk': [(t / 70, p) for t, p in idle], 'run': [(t / 70, p) for t, p in idle], 'fist': fist, 'compress': compress, 'flurry': flurry, 'brand': brand, 'lock': lock,
            'limp': loop(12, 90, limp), 'fall': fall, 'rise': rise, 'hurt': hurt, 'shield': loop(12, 60, lambda a: claw(-12, a, spread=2, k=1.5, root=up, y=.5 * math.sin(a)))}


def distorted(b, raw, turned, loop, wave):
    def hang(a, lean=0.0, gape=0.0, y=-3.0, turn=0.0, tilt=0.0, up=None, k=1.0, z=0.0):
        """lean: of the chest; up: of the skull, against it; turn, tilt: of the skull."""
        return raw(turned(b, {'torso': (lean + 1.2 * k * math.sin(a), 0, 1.0 * k * math.cos(a)), 'skull': ((-lean * .6 if up is None else up) + 3 * k * math.sin(a - .8), turn, tilt + 2 * k * math.cos(a - .5)),
                              'jaw': (gape + k * (2.5 + 2.5 * math.sin(a * 2)), 0, 0), 'halo': (0, 0, 1.5 * math.sin(a + 1)), 'belt': (1.6 * math.sin(a + .6), 0, 1.6 * math.cos(a)),
                              'robe_root': (-1.5 * math.sin(a - .6) + lean * .5, 0, 0)}), pos=(0, y + 1.3 * k * math.sin(a), z))
    walk = wave(8, lambda a: hang(a, 9))
    still = hang(0)
    shield = loop(12, 60, lambda a: hang(a, 16, y=1.0))
    order = [(0, still), (4, hang(1, -9, 4, -4, turn=-8)), (8, hang(1, 15, 30, -2, up=-4, turn=6)), (10, hang(1, 13, 8, -2, up=-3, turn=6)), (13, hang(1, 15, 26, -2, up=-4, turn=4)), (26, still)]
    repair = [(0, still), (8, hang(0, 24, 6, 0, up=8)), (18, hang(2, 27, 14, 0, up=10)), (28, hang(3, 24, 8, 0, up=8)), (40, still)]
    # Distorted Blade: he arches back and calls for it (to 22); it's coming (26)
    blade = [(0, still), (8, hang(0, -16, 24, -6, up=-20)), (14, hang(0, -21, 46, -8, up=-26, tilt=5)), (17, hang(0, -21, 40, -8, up=-26, tilt=-5)), (20, hang(0, -22, 48, -8, up=-27, tilt=5)),
             (23, hang(0, -20, 44, -8, up=-25, tilt=-4)), (26, hang(0, 25, 4, -1, up=4)), (32, hang(0, 22, 6, -1, up=2)), (44, still)]
    split = [(0, shield[0][1]), (8, hang(0, 32, 4, 3, up=12)), (11, hang(0, 34, 8, 3.5, up=12, tilt=5)), (14, hang(0, -24, 50, -11, up=-24)), (20, hang(0, -22, 46, -11, up=-22, tilt=6)), (26, hang(0, -18, 40, -9, up=-20, tilt=-5)), (40, still)]
    born = [(0, hang(0, 44, 0, 14, up=26, k=0)), (14, hang(0, 38, 4, 9, up=20, tilt=6, k=0)), (26, hang(0, -20, 48, -8, up=-26)), (32, hang(0, -22, 40, -9, up=-26, tilt=7)), (38, hang(0, -20, 48, -8, up=-25, tilt=-7)), (56, still)]
    bent = lambda a: hang(a, 30, 12, 4.5, up=14, k=.7)
    down = [(0, still), (5, hang(0, -14, 40, -5, up=-20, tilt=8)), (14, hang(0, 22, 10, 2, up=10, tilt=-6)), (22, hang(0, 34, 16, 6, up=18)), (40, hang(1, 37, 6, 7, up=22, tilt=4)), (48, hang(1, 30, 30, 6, up=-6, tilt=-4)), (54, hang(1, 34, 40, 6, up=-10)), (60, hang(1, 34, 40, 6, up=-10))]
    return {'idle': loop(12, 90, hang), 'walk': walk, 'run': walk, 'shield': shield, 'order': order, 'repair': repair, 'blade': blade, 'split': split, 'born': born, 'bent': loop(12, 70, bent), 'down': down}


def human(P, idle):
    """He has it in his right hand, its point on the ground behind him, to the end."""
    F, T, E = (-7.4, 10.4, 2.0), (-.42, .30, .86), (.35, .9, 0)
    face = (1.4, -2.2, -5.6)
    rf, lf = (-2.4, 0, 1.6, 16), (2.4, 0, -1.4, -10)
    Q = lambda lean, look, v, twist=0, z=0.0, **k: P(F, T, E, lean, twist, z, v, **{**dict(rf=rf, lf=lf, y=.5, look=look), **k})
    low = Q(9, (0, 26), (6.0, 11.0, -.4))
    hid = Q(7, (4, 20), face, -6)
    back = [Q(-9 - (i % 2) * 2, (-6, -24 - 4 * (i % 2)), (1.4, -3.2, -4.8), -4) for i in range(2)]
    give_up = [(0, idle), (12, low), (30, low), (40, hid), (62, hid), (72, back[0]), (75, back[1]), (78, back[0]), (81, back[1]), (84, back[0]), (87, back[1]), (92, back[0]), (110, back[0])]
    curl = Q(48, (0, 30), (1.0, 1.4, -6.0), 4, 1.0, y=2.4, rf=(-2.6, 0, 2.6, 16), lf=(2.6, 0, -2.4, -10))
    arch = Q(-24, (0, -34), (8.2, 3.0, 2.4), 0, -1.0, y=-2.5, rf=(-2.2, 2.6, 2.0, 10, 30), lf=(2.2, 3.0, .6, -8, 34))
    distort = [(0, back[0]), (6, curl), (10, Q(50, (5, 32), (1.0, 1.4, -6.0), 6, 1.0, y=2.6, rf=(-2.6, 0, 2.6, 16), lf=(2.6, 0, -2.4, -10))), (13, curl), (16, Q(50, (-5, 32), (1.0, 1.4, -6.0), 2, 1.0, y=2.6, rf=(-2.6, 0, 2.6, 16), lf=(2.6, 0, -2.4, -10))),
               (20, curl), (25, arch), (40, arch)]
    kneel = P((-4.4, 9.4, -7.4), (.06, .99, .02), (0, 0, -1), 22, 0, 1.0, (-1.8, 9.8, -7.8), rf=(-2.6, 0, 5.4, 10, 50), lf=(2.6, 0, -3.4, -6), y=6.0, look=(0, 20))
    look = P((-4.4, 9.4, -7.4), (.06, .99, .02), (0, 0, -1), 15, 0, 1.0, (-1.8, 9.8, -7.8), rf=(-2.6, 0, 5.4, 10, 50), lf=(2.6, 0, -3.4, -6), y=6.0, look=(0, -14))
    return dict(give_up=give_up, distort=distort, kneel=[(0, kneel), (30, kneel), (42, look), (400, look)])


def worn(P, idle):
    """The Identity's five moves, a tick to a tick (identity/IndexKit.LANDS has when they land). After his Hit, Slash, Penetrate, Guard and
    Evade, S3 and S4. Letters come off the blade on their own (client/index/ProxyFx)."""
    lo_r, lo_l = (-3.2, 0, 5.2, 26), (2.7, 0, -4.4, -6)
    # M1, one: from behind him low, round under and up past his shoulder; the blade ends high at his back (6)
    cut1 = [(0, P((-7.6, 9.6, 3.6), (-.34, .34, .88), (0, -.9, .4), 12, 30, .4, (5.4, 8.6, -3.6), y=1.6)), (3, P((-7.2, 10.2, 1.6), (-.44, .33, .83), (0, .9, -.4), 18, 34, .2, (5.0, 9.0, -4.6), y=2.4)),
            (4.5, P((-5.4, 10.6, -5.4), (-.58, .31, -.75), (-.3, -.9, -.2), 16, 14, -.8, (5.8, 9.6, -2.0), rf=lo_r, lf=lo_l, y=2.6)),
            (5.5, P((-2.0, 7.6, -8.8), (.12, -.10, -.99), (0, -1, .1), 8, -4, -1.6, (6.4, 9.8, .4), rf=lo_r, lf=lo_l, y=2.0)),
            (6.5, P((-.6, 1.4, -8.4), (.20, -.80, -.56), (0, -.5, .8), 0, -12, -1.8, (6.8, 9.6, 2.0), rf=lo_r, lf=lo_l, y=1.4)),
            (8, P((-2.6, -5.4, -4.2), (-.10, -.86, .50), (0, .5, .86), -8, -4, -1.6, (6.8, 9.0, 2.4), rf=lo_r, lf=lo_l, y=1.4)),
            (10, P((-5.6, -5.0, .2), (-.34, -.42, .84), (0, .9, .4), -6, 16, -1.4, (6.6, 9.4, 1.0), rf=lo_r, lf=lo_l, y=1.6)),
            (16, P((-5.8, -4.6, .6), (-.36, -.38, .85), (0, .9, .4), -5, 18, -1.3, (6.6, 9.6, .8), rf=lo_r, lf=lo_l, y=1.6))]
    # two: from there over his head, both hands, into the ground (7)
    h = lambda s=2.2: ('shaft', s)
    cut2 = [(0, cut1[-1][1]), (3, P((-2.6, -8.4, 1.0), (.05, -.62, .78), (0, .78, .62), -14, 6, .2, h(), y=.4)), (4.5, P((-2.2, -8.2, -2.4), (.03, -.98, .15), (0, .15, .98), -8, 2, -.4, h(), y=.2)),
            (5.8, P((-1.8, -2.6, -8.6), (0, -.55, -.83), (0, -.83, .55), 10, -2, -1.6, h(), rf=lo_r, lf=lo_l, y=1.4)),
            (7, P((-1.4, 9.4, -8.6), (0, .27, -.96), (0, .96, .27), 30, -4, -2.4, h(), rf=lo_r, lf=(2.8, 0, -5.4, -6), y=3.4, look=(0, 0))),
            (13, P((-1.4, 9.6, -8.4), (0, .27, -.96), (0, .96, .27), 30, -4, -2.4, h(), rf=lo_r, lf=(2.8, 0, -5.4, -6), y=3.5, look=(0, 0))),
            (18, P((-3.6, 9.8, -5.0), (-.2, .30, -.93), (0, .95, .3), 16, 6, -1.4, (5.8, 9.4, -1.6), rf=lo_r, lf=lo_l, y=2.0))]
    # three: drawn back level past his hip, and through them (8)
    draw = P((-7.6, 4.4, 5.0), (.16, .02, -.99), (0, 1, 0), 4, 42, 1.4, (4.0, 5.0, -7.6), y=2.0)
    thr = lambda z: P((-2.6, 3.0, -10.2), (.02, 0, -1), (0, 1, 0), 20, -28, z, (7.8, 6.2, 5.4), rf=(-3.0, 0, 7.4, 26, 18), lf=(2.6, 0, -6.4, -4), y=3.0, look=(0, 2))
    cut3 = [(0, cut2[-1][1]), (4, draw), (6.5, P((-7.8, 4.2, 5.6), (.17, .02, -.99), (0, 1, 0), 3, 45, 1.6, (4.0, 4.8, -7.6), y=2.2)), (8, thr(-3.2)), (15, thr(-2.8)), (22, idle)]
    # The Will of the City: the blade down across him (to 5), low and in with it behind (to 9), and round, wide (11)
    # (his Guard: the hilt by his cheek, both hands, the blade slanting down before him)
    held = lambda k=0.0: P((-4.8, -1.4 + k, -5.0), (.62, .66, -.44), (.4, .2, -.9), -4, 12, .8, h(2.4), rf=(-4.2, 0, 2.6, 30), lf=(3.6, 0, -2.4, -16), y=1.6, look=(-6, 2))
    low = P((-7.4, 9.2, 4.0), (-.30, .16, .94), (-.9, 0, -.3), 34, 34, -1.6, (5.2, 8.8, -5.0), rf=(-2.6, 1.6, 7.0, 16, 34), lf=(2.6, .6, -4.4, -6), y=2.0, look=(0, -8))
    will = [(0, idle), (2, held()), (5, held(.3)), (7, low), (9.5, P((-8.6, 6.2, 1.2), (-.86, .10, .50), (-.5, 0, -.86), 18, 40, -1.6, (5.4, 8.4, -5.0), rf=lo_r, lf=(2.7, 0, -5.2, -6), y=2.6)),
            (10.3, P((-7.0, 5.4, -6.4), (-.72, .02, -.69), (.69, 0, -.72), 14, 14, -2.0, (6.0, 8.8, -2.0), rf=lo_r, lf=(2.7, 0, -5.4, -6), y=2.8)),
            (11, P((-.6, 5.2, -9.6), (.22, -.02, -.97), (.97, 0, .22), 12, -14, -2.2, (6.6, 9.0, 2.0), rf=lo_r, lf=(2.7, 0, -5.4, -6), y=2.8)),
            (12, P((4.6, 5.0, -6.0), (.94, -.06, -.33), (.33, 0, .94), 10, -36, -2.2, (7.2, 8.6, 3.8), rf=lo_r, lf=(2.7, 0, -5.4, -6), y=2.8)),
            (13.5, P((5.4, 4.6, -2.8), (.80, -.10, .59), (-.59, 0, .8), 9, -44, -2.0, (7.4, 8.2, 4.4), rf=lo_r, lf=(2.7, 0, -5.4, -6), y=2.7)),
            (19, P((5.4, 4.8, -2.6), (.78, -.08, .62), (-.6, 0, .8), 8, -44, -1.8, (7.4, 8.4, 4.4), rf=lo_r, lf=(2.7, 0, -5.4, -6), y=2.6)), (26, idle)]
    # Baleful Brand: the point writes it on the air (3 to 15), is drawn back, and puts it to them (20)
    pen = [(-7, -5), (6, -8), (-5, 3), (7, 4), (0, -10), (1, 8), (-8, 0)]
    write = lambda px, py, k: P((-4.4 + px * .22, 3.2 + py * .16, -8.2 - k), (.10 + px * .038, -.12 + py * .040, -1), (0, 1, 0), 2, 8 - px * .5, -.6, (5.8, 8.8, -3.2), rf=(-2.8, 0, 2.8, 20), lf=(2.6, 0, -2.8, -8), y=.8, look=(0, -3))
    brand = [(0, idle)] + [(3 + 2 * i, write(px, py, .5 * (i % 2))) for i, (px, py) in enumerate(pen)] + \
            [(18, P((-7.4, 3.8, 3.4), (.14, -.06, -.99), (0, 1, 0), 0, 38, .8, (4.2, 5.2, -7.4), y=1.4)), (20, thr(-2.6)), (25, thr(-2.3)), (32, idle)]
    # the Distorted Blade: his own stood up before him (3 to 8), then as high as it goes (to 24), and down with the great one (28)
    stood = P((-1.4, 7.4, -7.0), (0, -1, -.04), (1, 0, 0), 0, 0, 0, h(2.4), rf=(-2.2, 0, .4, 12), lf=(2.2, 0, -.2, -12), y=.3, look=(0, -4))
    up = lambda k=0.0: P((-1.2, -9.4 + k, -2.6), (0, -1, 0), (1, 0, 0), -8, 0, 0, h(2.4), rf=(-2.8, 0, 1.2, 14), lf=(2.8, 0, -1.0, -14), y=.3, look=(0, -26))
    fell = P((-1.2, 9.4, -8.2), (0, .30, -.95), (0, .95, .3), 32, 0, -2.0, h(2.4), rf=lo_r, lf=(2.8, 0, -5.0, -6), y=3.6, look=(0, 0))
    blade = [(0, idle), (3, stood), (8, stood), (12, up()), (18, up(.5)), (24, up(-.2)), (26.2, P((-1.2, -5.6, -7.4), (0, -.72, -.69), (0, -.69, .72), 6, 0, -1.0, h(2.4), y=1.4)), (28, fell), (36, fell), (44, idle)]
    # Blind Faith: the blade stood up between him and them, his head bowed behind it; and what comes back for it (4 and 11)
    faith = P((-1.6, 1.8, -7.0), (-.74, .50, -.45), (.45, .86, .2), 5, -14, .4, (2.6, 1.6, -7.2), rf=(-3.2, 0, 2.6, 24), lf=(3.0, 0, -2.4, -16), y=1.4, look=(-10, 6))
    guard = [(0, idle), (3, faith), (30, faith)]
    answer = [(0, faith), (2, P((-7.4, -4.4, -.8), (-.40, -.78, .48), (.2, -.6, -.8), -4, 32, .2, (5.2, 7.2, -5.0), y=1.0)), (3.2, P((-5.6, .6, -7.2), (-.30, -.24, -.92), (.3, .9, -.3), 8, 8, -1.2, (5.8, 8.6, -2.4), rf=lo_r, lf=lo_l, y=1.8)),
              (4, P((-.8, 7.0, -9.0), (.40, .30, -.87), (.6, .7, .4), 16, -20, -1.8, (6.6, 9.0, 1.8), rf=lo_r, lf=lo_l, y=2.4)), (5.5, P((3.8, 8.6, -5.0), (.86, .24, .45), (.2, .9, .3), 14, -40, -1.9, (7.2, 8.4, 3.8), rf=lo_r, lf=lo_l, y=2.4)),
              (8, P((4.0, 8.4, -4.8), (.84, .24, .48), (-.3, -.9, 0), 13, -41, -1.8, (7.2, 8.4, 3.8), rf=lo_r, lf=lo_l, y=2.4)), (10, P((1.4, 6.4, -8.6), (.56, .06, -.83), (-.8, -.3, -.5), 12, -20, -2.4, (6.8, 8.6, 2.4), rf=lo_r, lf=(2.7, 0, -5.4, -6), y=2.4)),
              (11, P((-5.2, 2.8, -8.0), (-.52, -.18, -.83), (-.8, -.3, .5), 8, 10, -2.6, (6.4, 8.8, .8), rf=lo_r, lf=(2.7, 0, -5.4, -6), y=2.2)), (12.5, P((-9.0, -.6, .2), (-.84, -.32, .44), (.4, -.2, .9), 4, 40, -2.4, (5.6, 8.0, -3.6), rf=lo_r, lf=(2.7, 0, -5.4, -6), y=2.0)),
              (17, P((-9.0, -.2, .6), (-.82, -.28, .50), (.4, -.2, .9), 4, 41, -2.2, (5.6, 8.2, -3.4), rf=lo_r, lf=(2.7, 0, -5.4, -6), y=2.0)), (24, idle)]
    # and at nine of Grace: bent over it, then thrown open (as Yan was, quicker); after it, on one knee against the sword, and up
    his = human(P, idle)
    distort = [(0, idle)] + [(t * .85, k) for t, k in his['distort'][1:]]
    knee = his['kneel'][0][1]
    return dict(cut1=cut1, cut2=cut2, cut3=cut3, will=will, brand=brand, blade=blade, guard=guard, answer=answer, distort=distort, back=[(0, knee), (22, knee), (34, idle)])


def moirai(P, idle):
    """She talks with both hands."""
    E = (0, 0, -1)
    H = lambda r, l, look, lean=2, twist=0: P(r, (0, -1, 0), E, lean, twist, 0, l, rf=(-1.9, 0, .4, 8), lf=(1.9, 0, -.2, -8), y=.3, look=look)
    rest = H((-4.0, 6.6, -5.6), (4.0, 6.6, -5.6), (0, 4))
    wide = H((-8.6, 3.2, -4.6), (8.6, 3.2, -4.6), (0, -6), -3)
    one = H((-5.0, -1.4, -6.2), (4.4, 7.4, -5.0), (8, -4), 3, 8)
    other = H((-4.4, 7.4, -5.0), (6.6, .2, -6.2), (-10, 0), 3, -10)
    clap = H((-1.2, 3.4, -7.2), (1.2, 3.4, -7.2), (0, 6), 5)
    return dict(talk=[(0, rest), (6, one), (12, H((-5.4, -2.6, -6.0), (4.4, 7.4, -5.0), (8, -6), 3, 8)), (18, one), (26, rest), (33, wide), (46, wide), (54, other), (64, other), (70, clap), (72, H((-2.4, 3.0, -7.0), (2.4, 3.0, -7.0), (0, 5), 5)), (74, clap), (84, rest)])
