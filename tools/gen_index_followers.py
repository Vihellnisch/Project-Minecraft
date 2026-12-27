"""The Index's own (references in _ref/yan, never shipped; all drawn here), on gen_yan.py's rig and index_kit.py's suit and cloak:

  proselyte_a, _b, _c   the lowest rank: a blindfold of crossed black bands, a cape no longer than the elbow, a straight sword in the right
                        hand (r_hand > sword), its scabbard at the left hip; three heads of hair
  esther                Proxy: long black hair over one eye, a slim long sword with a chained guard (r_hand > sword)
  hubert                Proxy: a gold mask over the jaw, scars, a gold knuckled right hand and the curved blade (r_hand > scythe)
  gloria                Proxy: two and a half blocks of hunched cloak, a steel eye on a jointed neck, six thin arms (arm_r0..2, arm_l0..2 > _b > _h)
  moirai                the Weaver: brown bob, a wide white cloak with its hood down
  blindfold, index_cloak_1..3   what a player wears (parts only, on a player's own body)

python -E tools/gen_index_models.py --only=esther      what the mod loads
python -E tools/gen_index_followers.py [name ...]      tools/blockbench/<name>.bbmodel + .png, standing
"""
import math
import sys
import numpy as np
import gen_you_adept as ya
from adept_kit import INK, Rx, Ry, Rz, add, along, begin, facing, frame, hexc, local, noise, Plate, smooth, strip, tw
from gen_you_adept import across, flat
from index_kit import (A0, A1, A2, A3, A4, B0, B1, B2, B3, B4, T2, W0, W1, W2, W3, W4, black, cloak, coin, collar, gold, jacket, limbs, links, lock, skin_of,
                       slotted, tube, white_cloth)

UNITS = 256
BLK = (hexc(0x2B2624), hexc(0x1F1B1A), hexc(0x141110), hexc(0x0A0808))                                    # hair: light, mid, dark, line
BRN = (hexc(0x5A3A26), hexc(0x44291A), hexc(0x2C1A11), hexc(0x170C08))
ASH = (hexc(0x8B8078), hexc(0x6E645E), hexc(0x4F4743), hexc(0x2B2624))
SHINE = hexc(0x6E6764)
RED = hexc(0xE0281E)

P0 = ['hhhhhhhhhhhhhhhh', 'hhhhhhhhhhhhhhhh', 'hhhhhhhhhhhhhhhh', 'hhhhhhhhhhhhhhhh']
FACES = {
    'proselyte': P0 + ['ssssssssssssssss', 'ssssssssssssssss', 'aaBBBBBBBBBBBBaa', 'BBaaBBBBBBBBaaBB', 'BBBBaaBBBBaaBBBB', 'BBBBBBaaaaBBBBBB', 'dBBBBBBBBBBBBBBd', 'sspsssssssssspss',
                       'sssssssddsssssss', 'ssssssssssssssss', 'dsssssmmmmsssssd', 'ddssssssssssssdd'],
    'esther': P0 + ['hhhhhhhhhhhhhhhh', 'gsssssssssssssgg', 'sssssssssssbbbss', 'ssbbbsssssssssss', 'ssssssssskkkkkss', 'sskkkksssswkkwss', 'sswkkwssssskkkss', 'ssssssssssssssss',
                    'ssssssdsssssssss', 'spssssssssssspss', 'dsssssmmmmsssssd', 'ddssssssssssssdd'],
    'hubert': P0 + ['hhhhhhhhhhhhhhhh', 'gssssssssssssssg', 'ssssssssssscssss', 'skkksssssssckkks', 'sskkkkssskkkkssx', 'ssswrkssskrwcsss', 'sssdddsssdddcsxs', 'aaasssdddssssaaa',
                     'AaaaaaaaaaaaaaaA', 'AakaakaaaakaakaA', 'AakaakaaaakaakaA', 'AAaaaaaaaaaaaaAA'],
    'moirai': P0 + ['hhhhhhhhhhhhhhhh', 'gsssssssssssssgg', 'ssssssssssssssss', 'ssbbbsssssbbbsss', 'ssssssssssssssss', 'sskkkssssskkksss', 'sksssksssksssKss', 'ssssssssssssssss',
                    'spppsssdssssppps', 'sssssmssssmsssss', 'dsssssmmmmsssssd', 'ddssssssssssssdd'],
}
SKIN = dict(s=hexc(0xF4E6DD), d=hexc(0xDCC6BC), p=hexc(0xF0CDC4), b=hexc(0x4A3A36), k=hexc(0x2A1E1E), K=hexc(0x2A1E1E), m=hexc(0xB07A76), w=W0, a=A3, A=A1, B=B1, x=hexc(0x8E5A4C), c=hexc(0x9C6052),
            r=RED, g=hexc(0xC9B2A8))


def skin(name):
    base = name.split('_')[0]
    pal = {**SKIN}
    c = {'proselyte_b': BRN, 'proselyte_c': ASH, 'moirai': BRN}.get(name, BLK)
    pal['h'] = c[1]
    if base == 'hubert':
        pal.update(s=hexc(0x8A6552), d=hexc(0x6D4C3D), g=hexc(0x5A3E33), b=hexc(0x2A1B15), k=hexc(0x1C1210))
    if name == 'proselyte_c':
        pal.update(s=hexc(0xC79A7E), d=hexc(0xA67A62), p=hexc(0xC08A74))
    side = lambda f, x, y, W, H: c[2] if noise(x, y // 5, 31) > .5 else c[1]
    if base == 'proselyte':
        hair = side
        side = lambda f, x, y, W, H: hair(f, x, y, W, H) if f in ('top', 'bottom') or not 6 <= y <= 10 else A3 if y in (6, 10) and x % 5 else B1
    return skin_of(FACES[base], pal, side)


# ------------------------------------------------------------------------------------------------ hair
def mane(c, L, seed, front=(), n=13, span=2.5, w=3.0, flare=0.0, shine=True, spiky=0.0):
    """The skull's cap and a round of locks behind it, L long below the crown's edge; front: extra locks as (points, width, seed)."""
    def cap(f, x, y, W, H):
        v = noise(x + {'front': 0, 'left': 5, 'back': 9, 'right': 13}.get(f, 0), y // 4, seed)
        return SHINE if shine and f != 'top' and 2 < y < 5 and v > .55 else c[2] if v > .6 else c[1] if v > .25 else c[0]
    add('hair', 'head', (0, 0, 0), [((-4.08, -8.2, -4.08), (8.16, 2.8, 8.16), cap), ((-3.3, -9.0, -3.2), (6.6, .8, 6.6), cap), ((-4.15, -5.6, -.4), (8.3, 5.4 if L > -2 else 3.0, 4.6), cap)])
    for i, a in enumerate(np.linspace(-span, span, n)):
        s, k = math.sin(a), math.cos(a)
        g = 1 / (abs(s) ** 5 + abs(k) ** 5) ** .2
        q = lambda r, y: (r * s * g, y, r * k * g)
        l = L + 1.0 * (noise(i, 1, seed) - .3)
        pts = [q(.8, -9.6), q(3.4, -9.3), q(4.6, -7.9), q(4.85, -5.0)]
        if spiky:
            r = 5.2 + spiky * (.4 + .9 * noise(i, 2, seed))
            pts = [q(.8, -9.5), q(3.1, -9.5), q(4.6, -8.2 - .5 * (i % 2)), q(r, -5.6 + 1.5 * (i % 3) - 1.5)] if i % 2 else [q(.8, -9.5), q(3.4, -8.9), q(4.7, -6.6), q(4.9, L)]
        elif l > -3:
            pts += [q(4.75, -1.6)] + [q(4.5 + flare * t, -1.6 + (l + 1.6) * t) for t in ((1,) if l < 4 else (.35, .7, 1))]
        else:
            pts += [q(4.7, l)]
        lock(f'back_{i}', 'head', pts, lambda j, m, s=s, k=k: (s, (-3, -1, -.3, 0, 0, 0, 0, 0)[j], k), w, seed + i, c, k=1, root=.55, sway=.5 if l > 4 else None, tip=1.6)
    for i, (pts, w_, n_) in enumerate(front):
        lock(f'fr_{i}', 'head', pts, n_, w_, seed + 40 + i, c, k=2, tip=1.7)


F = (0, -.25, -1)
FRINGE = [([(.4, -9.1, -3.6), (-1.6, -7.9, -4.75), (-3.0, -6.2, -5.0), (-3.6, -4.4, -4.8)], 2.5, F), ([(.2, -9.1, -3.8), (.1, -7.8, -4.8), (-.5, -6.4, -5.0), (-.9, -5.0, -4.9)], 2.0, F),
          ([(.4, -9.1, -3.7), (1.6, -7.9, -4.8), (2.4, -6.4, -5.0), (2.3, -4.9, -4.9)], 2.5, F), ([(.8, -9.1, -3.4), (3.0, -8.0, -4.6), (4.3, -5.8, -4.6), (4.6, -3.6, -4.2)], 2.5, (.4, -.3, -1)),
          ([(-1.2, -9.1, -3.2), (-3.4, -8.0, -4.3), (-4.6, -5.6, -4.3), (-4.75, -3.0, -4.0)], 2.5, (-.5, -.3, -1))]


# ------------------------------------------------------------------------------------------------ clothes
def cape(L=23.2, seed=7, big=0.0, gap=1.0, n=13):
    prof = [(-.1, 4.4, 4.1, 0, .12), (.7, 7.4 + big, 4.5 + big * .5, .1, .30), (2.8, 8.7 + big, 4.7 + big * .5, .3, .55 * gap), (9.0, 8.7 + big, 5.0 + big * .5, .8, .80 * gap),
            (16.0, 9.0 + big, 5.9 + big * .4, 1.7, .92 * gap), (23.2, 10.6 + big, 7.6 + big * .3, 3.0, .98 * gap)]
    ys = [p[0] for p in prof]
    cut = [p for p in prof if p[0] < L - 1.2] + [tuple([L] + [float(np.interp(L, ys, [p[k] for p in prof])) for k in range(1, 5)])]
    return cloak('cape', 'body', cut, n, white_cloth(seed), seed=seed, hem=.02 if L > 12 else .05)


def shoulder_tabs():
    for i in range(2):
        add(f'rank_{i}', 'body', (5.6 + i * .7, .55 + i * .75, -3.65), [((-1.0, -.25, -.2), (2.0, .55, .5), gold(i * 4))], Rz(.42) @ Rx(-.55))
    strip('cord', 'body', smooth([(-3.0, 2.3, -4.9), (-.6, 3.4, -5.2), (2.2, 2.6, -5.0), (4.3, .9, -4.2)], 2), (0, -.3, -1), .5, lambda t0, t1, w, i: flat(INK), lap=.2, thick=.3)


def bands(big=0.0):
    """The blindfold: two black bands crossed over the eyes, a gold line along each hem."""
    def band(f, x, y, W, H):
        if f in ('top', 'bottom'):
            return A2 if f == 'top' else B1
        return A3 if y == 0 else A1 if y == H - 1 and f == 'front' else INK if noise(x // 3, y, 4) > .75 else B1 if (x + y * 2) % 7 else B3
    e = 4.3 + big
    add('blindfold', 'head', (0, -3.6, 0), [])
    for i, (rz, rx, k) in enumerate(((.17, .06, .0), (-.17, .06, .09))):
        add(f'band_{i}', 'blindfold', (0, 0, 0), [((-e - k, -1.3, -e - k), (2 * e + 2 * k, 2.4, 2 * e + 2 * k), band)], (rx, 0, rz))
    add('band_knot', 'blindfold', (.6, .2, e + .2), [((-.9, -.9, -.2), (1.8, 1.8, .9), band)])
    for i, (x, rz, L) in enumerate(((-.2, .20, 5.5), (.9, -.16, 6.6))):
        strip(f'band_end_{i}', 'blindfold', [(x, .4, e + .6), (x - rz * L * .5, L * .5, e + 1.2), (x - rz * L, L, e + 1.1)], (0, 0, 1), 1.5, lambda t0, t1, w, k: lambda f, xx, y, W, H: A3 if xx == 0 else INK if xx == W - 1 else B1, lap=.4, thick=.25, sway=.9)


# ------------------------------------------------------------------------------------------------ arms
def straight(name, LEN, HW, ROOT, fuller, guard, seed=3):
    """A straight sword: bright steel, inked rim, a line down the middle."""
    v0 = -math.ceil(HW + .5)
    b = Plate(LEN, -2 * v0, v0)
    b.poly([(0, -HW), (LEN - 2.4, -HW), (LEN - .3, 0), (LEN - 2.4, HW), (0, HW)], W4)
    b.tone(lambda u, v, c: fuller if abs(v) < .3 and u < LEN - 3.5 else W0 if v < 0 and abs(v) < HW - .4 and noise(int(u), 1, seed) > .25 else W1 if abs(v) < HW - .4 else W3)
    grip = lambda f, x, y, W, H: INK if (x + y) % 4 == 0 else B3 if (x + y) % 4 == 1 else B1
    add(name, 'r_hand', (0, 1.1, 0), [((-.5, -.5, -1.4), (1.0, 1.0, 5.4), grip), ((-.7, -.7, 3.8), (1.4, 1.4, 1.1), gold(1))] + [((x - .1, v0, -ROOT - LEN), (.2, -2 * v0, LEN), b.paint()) for x in (-.2, .2)])
    add(f'{name}_guard', name, (0, 0, -ROOT + .1), guard)


def proselyte_sword():
    straight('sword', 24.0, .95, 1.7, W4, [((-.5, -3.0, -.5), (1.0, 6.0, .9), gold(2)), ((-.65, -.9, -.7), (1.3, 1.8, 1.3), gold(5)), ((-.6, -3.5, -.9), (1.2, 1.0, 1.2), gold(1)), ((-.6, 2.5, -.9), (1.2, 1.0, 1.2), gold(1))])
    sheath = lambda f, x, y, W, H: A3 if y < 2 else A1 if y == 2 else (A4 if y == H - 5 else A2) if y > H - 6 else B3 if x == 0 or y % 9 == 5 else B0
    add('scabbard', 'body', (4.6, 10.2, -2.2), [((-.5, 0, -.8), (1.0, 21.0, 1.6), sheath), ((-.65, 3.0, -.95), (1.3, .8, 1.9), gold(3))], Rx(.92) @ Rz(-.10))
    add('belt', 'body', (0, 9.6, 0), [((-4.4, 0, -2.5), (8.8, 1.2, 5.0), lambda f, x, y, W, H: A3 if f == 'front' and W // 2 - 2 <= x < W // 2 + 2 else B3 if y == 0 else INK)])


def esther_sword():
    straight('sword', 30.0, 1.45, 2.4, A3, [((-.6, -2.4, -1.0), (1.2, 4.8, 1.5), gold(2)), ((-.8, -1.1, -1.7), (1.6, 2.2, 2.4), gold(6))])
    for s in (-1, 1):
        t = 'rl'[s > 0]
        links(f'sword_chain_a_{t}', 'sword', [(s * .8, -2.4, -2.4), (s * .9, 0, -3.6), (s * .8, 2.4, -2.4)], (s, 0, 0), .7)
        links(f'sword_chain_b_{t}', 'sword', [(s * .8, 2.2, -1.8), (s * 1.0, 0, -4.8), (s * .8, -1.6, -6.0)], (s, 0, 0), .7)
    links('sword_chain_c', 'sword', smooth([(.9, 2.4, -2.6), (1.0, 4.4, -1.0), (.8, 5.2, 1.6), (.6, 3.8, 3.2)], 1), (1, 0, 0), .7)


def scythe():
    """The folding blade, read off the guard drawing: gold back and hinge, bright steel, a scalloped dark edge."""
    base, deg, sc = (1085, 395), -50, 17.0
    L = lambda pts: local(pts, base, deg, sc)
    outer = [(1085, 405), (1120, 440), (1200, 420), (1290, 350), (1370, 250), (1415, 150), (1430, 75), (1345, 55), (1290, 120), (1250, 200), (1185, 270), (1140, 370)]
    steel = [(1120, 398), (1190, 372), (1270, 292), (1300, 290), (1310, 240), (1350, 215), (1352, 160), (1385, 140), (1398, 78), (1350, 66), (1300, 130), (1262, 205), (1215, 268), (1150, 372)]
    back = [(1310, 5), (1338, 42), (1330, 110), (1275, 200), (1220, 262), (1222, 335), (1196, 300), (1170, 265), (1225, 210), (1280, 125)]
    us = [L(p) for p in (outer, steel, back)]
    allp = [q for p in us for q in p]
    u1 = math.ceil(max(q[0] for q in allp) + .6)
    v0, v1 = math.floor(min(q[1] for q in allp) - .6), math.ceil(max(q[1] for q in allp) + .6)
    mk = lambda: Plate(u1, v1 - v0, v0)
    b = mk().poly(us[0], hexc(0x2A282B))
    b.tone(lambda u, v, c: S if (S := hexc(0x47454A)) and noise(int(u), int(v), 4) > .7 else c)
    b.line(us[0] + us[0][:1], INK, 1)
    st = mk().poly(us[1], W2).tone(lambda u, v, c: W0 if noise(int(u * .5), int(v * .8), 3) > .45 else W1 if noise(int(u), int(v), 5) > .4 else W3)
    st.line(us[1] + us[1][:1], INK, 1)
    bk = mk().poly(us[2], A3).tone(lambda u, v, c: A4 if noise(int(u * .8), 2, 3) > .6 else A1 if noise(int(u * .8), 3, 3) > .7 else A3)
    bk.line(us[2] + us[2][:1], A0, 1)
    ROOT = 3.4
    bx = [((x - .1, v0, -ROOT - u1), (.2, v1 - v0, u1), im.paint()) for x, im in ((-.6, bk), (-.35, st), (-.12, b), (.12, b), (.35, st), (.6, bk))]
    bar = lambda f, x, y, W, H: (A4, A3, A2, A1, A3)[(x + y) % 5] if f != 'bottom' else A0
    add('scythe', 'r_hand', (0, 1.1, 0), [((-.5, -.5, -ROOT), (1.0, 1.0, ROOT + 5.0), lambda f, x, y, W, H: INK if (x + y) % 3 == 0 else B2)] + bx)
    add('sc_hinge', 'scythe', (0, 0, -2.6), [((-.9, -2.6, -2.2), (1.8, 5.2, 2.6), gold(2)), ((-.7, 1.8, -1.0), (1.4, 3.0, 2.6), bar), ((-.7, -3.8, -3.4), (1.4, 2.4, 2.0), bar)], (.25, 0, 0))
    add('sc_butt', 'scythe', (0, 0, 4.4), [((-.8, -1.6, 0), (1.6, 3.2, 3.0), lambda f, x, y, W, H: INK if (x if f in ('left', 'right') else y) % 3 == 0 else A3), ((-.7, -1.0, 2.6), (1.4, 2.0, 1.6), gold(3))], (.2, 0, 0))
    for s in (-1, 1):
        links(f'sc_chain_{"rl"[s > 0]}', 'scythe', smooth([(s * .9, 2.0, 4.6), (s * 1.2, 3.0, 1.6), (s * 1.1, 1.6, -1.4), (s * 1.0, -2.0, -3.0), (s * .9, -2.8, -6.2)], 1), (s, 0, 0), .8)


def gauntlet():
    """Hubert's gold right hand: plates over the knuckles."""
    add('gaunt', 'r_hand', (0, 0, 0), [((-1.25, -.5, -1.5), (2.5, 1.0, 3.0), gold(2)), ((-1.35, .5, -1.0), (.6, 1.8, 2.0), gold(4))])
    for i in range(4):
        add(f'gaunt_{i}', 'r_hand', (0, .35 + i * .5, 0), [((-1.25, -.2, -1.75), (2.4, .42, 1.0), lambda f, x, y, W, H, i=i: A4 if x % 3 == 0 else A2 if x % 3 == 1 else A1)])


def mask():
    def m(f, x, y, W, H):
        if f in ('top', 'bottom'):
            return A3 if f == 'top' else A0
        if f == 'front':
            c = abs(x + .5 - W / 2)
            if y < 1.6 and c > 1.2 and y < c * .28 - .6:
                return None
            if y in (4, 6) and 2 < c < 6:
                return INK
            return A4 if y <= 1 + c * .2 and y > c * .2 - 1 else INK if c < .6 and y > 3 else A2 if noise(x // 2, y // 2, 3) > .5 else A3 if noise(x, y, 5) > .7 else A1
        b = across(f, x, W)
        return None if b > .55 + y / H * .2 else A4 if y == 0 or b > .48 + y / H * .2 else A2 if noise(x // 2, y // 2, 6) > .4 else A1
    add('mask', 'head', (0, -2.7, 0), [((-4.25, -.2, -4.4), (8.5, 3.3, 6.4), m)])
    add('mask_snout', 'head', (0, -2.0, -4.3), [((-1.6, 0, -.6), (3.2, 2.2, .9), lambda f, x, y, W, H: A4 if y == 0 else INK if f == 'front' and y in (2, 4) and x % 6 not in (2, 3) else A2 if (x + y) % 3 else A1)], (.12, 0, 0))


# ------------------------------------------------------------------------------------------------ Gloria
ST = (hexc(0xC9C9CE), hexc(0x9B9BA2), hexc(0x6B6B73), hexc(0x3D3D44))


def gloria_parts():
    col = white_cloth(17)
    prof = [(-16.4, .4, .4, 4.2, 0), (-16.0, 3.8, 4.2, 4.0, 0), (-14.2, 6.8, 7.4, 3.2, 0), (-9.0, 8.8, 9.6, 2.4, 0), (-1.0, 9.0, 9.4, 2.4, .10), (8.0, 9.2, 9.6, 2.8, .34), (18.0, 10.2, 11.0, 4.0, .40), (24.0, 12.4, 14.0, 6.2, .46)]
    cloak('cape', 'body', prof, 20, col, seed=17, hem=.02, sway=.4)
    add('dark', 'body', (0, 0, 0), [((-4.6, -9.0, -3.4), (9.2, 32.4, 8.0), flat(INK)), ((-6.6, 2.0, -2.0), (13.2, 21.4, 7.0), flat(INK))])
    # the collar her head comes out of
    add('ring', 'body', (0, -6.6, -7.2), [], (.16, 0, 0))
    q = lambda t, r=6.2: np.array((r * math.cos(t), r * math.sin(t), 0))
    for i in range(8):
        a, b = (i + .5) / 8 * 2 * math.pi, (i + 1.5) / 8 * 2 * math.pi
        tube(f'ring_{i}', 'ring', q(a), q(b) + (q(b) - q(a)) * .08, 1.7, 1.5 + .03 * (i % 2), lambda f, x, y, W, H, i=i: A0 if f == 'back' else (A4, A3, A3, A1, A0, A2, A4, A3)[(y // 2 + i * 3) % 8] if x < W - 1 else A1, n=(0, 0, -1))
    add('ring_dark', 'ring', (0, 0, .5), [((-5.4, -5.4, -.3), (10.8, 10.8, .8), flat(INK))])
    coin('brooch', 'body', (-1.2, 1.6, -8.0), (0, -.1, -1), 1.5, 3)
    strip('cord', 'body', smooth([(0, 1.2, -8.2), (3.0, 3.0, -7.8), (6.2, 1.4, -6.4), (7.0, -3.0, -5.6)], 2), (.3, 0, -1), .5, lambda t0, t1, w, i: flat(INK), lap=.2, thick=.3)
    add('tab', 'body', (8.6, -7.0, -1.4), [((-.3, -1.4, -.7), (.6, 2.8, 1.4), gold(2))], (0, 0, -.12))
    # the neck in rings of plate, the eye at its end
    turn = np.stack([(1, 0, 0), (0, 0, -1), (0, 1, 0)], 1).astype(float)

    def steel(seams):
        def c(th, t, inside, x=0, y=0):
            if any(abs(t - s - .03 * math.sin(th * 3)) < .035 for s in seams):
                return INK
            a = (th + .5) % (2 * math.pi)
            v = .5 + .5 * math.cos(a) + .25 * (tw.vnoise(th * 5, t * 4, 3, 1.0) - .5)
            return ST[0] if v > .82 else ST[1] if v > .52 else ST[2] if v > .22 else ST[3]
        return c
    add('neck', 'ring', (0, -.4, 0), [], turn)
    cloak('neck_plate', 'neck', [(-1.0, 3.6, 3.6, 0, 0), (2.6, 3.8, 3.8, 0, 0), (6.2, 3.3, 3.3, 0, 0)], 10, steel((.32, .62)), sway=None, hem=0, seed=1, lift=.04, edge=INK)
    add('eye', 'neck', (0, 6.0, 0), [])
    cloak('shell', 'eye', [(-.6, 3.0, 3.0, 0, 0), (.4, 4.6, 4.6, 0, 0), (1.6, 4.4, 4.4, 0, 0), (2.8, 3.2, 3.2, 0, 0), (3.4, 1.2, 1.2, 0, 0)], 14, steel((.42,)), sway=None, hem=0, seed=2, lift=.04, edge=ST[1])
    add('slit', 'eye', (0, 3.2, 0), [((-1.2, -1.0, -2.7), (2.4, 1.3, 5.4), flat(INK)), ((-.8, -1.2, -3.2), (1.6, 1.3, 6.4), flat(INK))])
    lens = ['rrr', 'rkr', 'rrr']
    add('lens', 'eye', (0, 3.6, 0), [((-.75, -.4, -.75), (1.5, .5, 1.5), lambda f, x, y, W, H: INK if f == 'bottom' and x == 1 and y == 1 else RED)])
    for i, a in enumerate((0, math.pi)):
        d = np.array((math.cos(a), 0, math.sin(a)))
        tube(f'spike_{i}', 'eye', d * 4.0 + (0, .7, 0), d * 5.8 + (0, .7, 0), 3.0, 1.4, lambda f, x, y, W, H: ST[1] if x else ST[0], n=(0, 1, 0))
        tube(f'spike_{i}b', 'eye', d * 5.5 + (0, .7, 0), d * 7.4 + (0, .7, 0), 1.5, .9, flat(ST[2]), n=(0, 1, 0))
    for i in range(4):
        add(f'hose_{i}', 'neck', (0, .8 + i * 1.7, 3.9), [((-1.5 + .1 * i, -.7, -.9), (3.0 - .2 * i, 1.4, 2.0), lambda f, x, y, W, H: hexc(0x3A2A22) if (x + y) % 3 else INK)])
    # six thin arms of brass bone
    bone = lambda f, x, y, W, H: A1 if x == 0 or f == 'back' else A0 if y % 7 == 6 else hexc(0x7A6A3E) if (x + y) % 4 else A3
    for s in (-1, 1):
        for i, (y, up, fw) in enumerate(((.5, (s * .55, .40, -.75), (s * .25, -.55, -.85)), (6.0, (s * .6, .30, -.75), (s * .30, -.20, -.95)), (11.5, (s * .6, .10, -.75), (s * .28, .05, -.95)))):
            n = f'arm_{"rl"[s > 0]}{i}'
            U, V = facing(up, (0, -1, -.3)), facing(fw, (0, -1, .2))
            add(n, 'body', (s * 2.6, y, -5.4), [((-.6, -.2, -.6), (1.2, 5.4, 1.2), bone), ((-.8, 4.5, -.8), (1.6, 1.5, 1.6), gold(i))], U)
            add(n + '_b', n, (0, 5.2, 0), [((-.8, .3, -.7), (1.6, 3.0, 1.4), bone), ((-.6, 3.0, -.5), (1.2, 3.0, 1.0), bone), ((-.4, 5.8, -.4), (.8, 2.4, .8), bone)], U.T @ V)
            Hn = facing((fw[0] * .5, .75, -.55), (0, -.4, -1))
            add(n + '_h', n + '_b', (0, 8.0, 0), [((-.9, -.4, -.5), (1.8, 1.7, 1.0), bone)], V.T @ Hn)
            for k in range(4):
                add(f'{n}_f{k}', n + '_h', (-.75 + k * .5, 1.1, 0), [((-.2, 0, -.25), (.4, 1.6, .5), bone)], (-.35 - .1 * (k % 2), 0, .10 * (1.5 - k)))
                add(f'{n}_f{k}b', f'{n}_f{k}', (0, 1.5, 0), [((-.15, 0, -.2), (.3, 1.5, .4), flat(A0))], (.75, 0, 0))


# ------------------------------------------------------------------------------------------------ each of them
def proselyte(kind):
    if kind == 'a':
        mane(BLK, -3.6, 21, FRINGE)
    elif kind == 'b':
        mane(BRN, .2, 33, FRINGE[:1] + FRINGE[3:] + [([(.3, -9.1, -3.8), (.9, -7.8, -4.8), (.6, -6.2, -5.0)], 2.5, F)])
    else:
        mane(ASH, -5.4, 45, [(p[:3], w, n) for p, w, n in FRINGE], shine=False, spiky=.7)
    bands(); jacket(); limbs()
    cape(9.6, 27, n=11); collar('body')
    proselyte_sword()


def esther():
    side = [([(-.2, -9.1, -3.6), (-2.2, -7.8, -4.7), (-3.4, -4.8, -5.0), (-3.6, -1.4, -5.0), (-3.4, 1.6, -5.2)], 3.0, F), ([(.0, -9.1, -3.8), (-.8, -7.6, -4.85), (-1.6, -5.0, -5.05), (-1.8, -2.6, -4.9)], 2.5, F),
            ([(.2, -9.1, -3.8), (1.3, -7.8, -4.8), (1.7, -6.4, -5.0), (1.3, -5.0, -4.95)], 2.0, F), ([(.5, -9.1, -3.6), (2.8, -8.0, -4.7), (4.1, -6.0, -4.7), (4.4, -4.2, -4.4)], 2.5, (.35, -.3, -1)),
            ([(1.4, -9.1, -2.6), (4.0, -8.0, -3.8), (4.8, -4.6, -3.9), (4.7, .6, -4.3), (4.2, 7.4, -5.6)], 2.0, (.6, 0, -1)), ([(-1.6, -9.1, -2.6), (-4.0, -8.0, -3.8), (-4.8, -4.6, -3.7), (-4.8, .4, -3.7), (-4.4, 5.0, -5.4)], 2.0, (-.6, 0, -1))]
    mane(BLK, 10.5, 61, side, n=13, flare=2.6)
    jacket(); limbs(); cape(23.2, 37); collar('body'); shoulder_tabs()
    esther_sword()


def hubert():
    mane(BLK, -3.4, 73, [([(.0, -9.3, -3.4), (-1.5, -8.6, -4.8), (-2.6, -7.4, -5.0), (-2.7, -6.2, -4.7)], 2.5, F), ([(.2, -9.4, -3.2), (1.0, -9.6, -4.9), (.4, -8.4, -5.6), (-.4, -7.0, -5.3)], 2.0, F),
                         ([(.6, -9.4, -3.2), (2.4, -9.4, -4.6), (3.6, -7.8, -5.0), (3.4, -6.2, -4.8)], 2.5, F), ([(1.0, -9.6, -1.0), (3.6, -10.4, -2.0), (5.6, -9.6, -2.6), (6.6, -8.0, -2.2)], 2.0, (.3, -1, -.3)),
                         ([(-1.0, -9.6, -1.0), (-3.2, -10.6, -1.6), (-5.0, -10.0, -1.6), (-6.2, -8.6, -1.0)], 2.0, (-.3, -1, -.3)),
                         ([(-3.4, -8.6, -3.8), (-4.8, -6.2, -4.7), (-5.0, -3.0, -5.0), (-4.7, -.4, -5.2)], .5, (-.3, 0, -1))], spiky=1.6)
    mask(); jacket(seed=62); limbs(seed=74)
    cape(23.2, 47, big=.4); collar('body', rx=4.9, rz=4.7); shoulder_tabs(); gauntlet()
    scythe()


def moirai():
    mane(BRN, -.4, 81, [([(-.6, -9.1, -3.4), (-2.6, -7.9, -4.6), (-3.8, -5.2, -4.95), (-4.0, -1.6, -4.7)], 2.5, F), ([(-.4, -9.1, -3.8), (-1.2, -7.7, -4.85), (-2.0, -5.9, -5.0), (-2.3, -4.2, -4.9)], 2.0, F),
                        ([(-.2, -9.1, -3.8), (1.4, -7.9, -4.8), (2.6, -6.2, -5.0), (3.0, -4.6, -4.9)], 2.5, F), ([(.6, -9.1, -3.4), (3.2, -8.0, -4.4), (4.5, -5.2, -4.5), (4.6, -1.0, -4.2)], 2.5, (.5, -.2, -1))], shine=False)
    j = black(91)
    add('robe', 'body', (0, 0, 0), [((-4.1, .2, -2.3), (8.2, 12.0, 4.6), j), ((-3.9, 11.8, -2.6), (7.8, 7.6, 5.2), j)])
    limbs(seed=92, cuffs=False, toes=False)
    prof = [(.2, 3.6, 3.3, 0, .30), (1.0, 7.0, 4.4, 0, .10), (3.6, 9.2, 5.4, .2, .10), (11.0, 11.0, 7.4, .5, .20), (20.6, 14.0, 10.2, .9, .30)]
    cloak('cape', 'body', prof, 17, white_cloth(57), seed=57, hem=.09)
    # the hood lying back on her shoulders
    cloak('hood', 'body', [(-.6, 4.4, 4.0, .4, .55), (.4, 6.4, 5.4, .9, .42), (2.6, 6.0, 5.4, 1.4, .36), (3.6, 4.4, 4.4, 1.2, .30)], 13, white_cloth(58), seed=58, hem=0, sway=None, edge=W3)
    add('clasp', 'body', (0, 3.4, -5.7), [((-1.6, -.7, -.3), (3.2, 1.4, .7), lambda f, x, y, W, H: A4 if y == 0 else A0 if f == 'front' and x % 3 == 1 else A3)])


FIGURES = {'proselyte_a': lambda: proselyte('a'), 'proselyte_b': lambda: proselyte('b'), 'proselyte_c': lambda: proselyte('c'), 'esther': esther, 'hubert': hubert, 'gloria': gloria_parts, 'moirai': moirai}


def wear_cloak(k):
    """1: to the elbow; 2: to the knee; 3: to the ground, with rank tabs. Wider than the suit's: a player's arms are thick."""
    cape((9.6, 16.0, 23.2)[k - 1], 97, big=.9, gap=.9, n=14)
    collar('body')
    if k == 3:
        shoulder_tabs()


WEAR = {'blindfold': lambda: bands(.35), 'index_cloak_1': lambda: wear_cloak(1), 'index_cloak_2': lambda: wear_cloak(2), 'index_cloak_3': lambda: wear_cloak(3)}


def parts(name):
    P = begin(128 if name in WEAR else UNITS)
    {**FIGURES, **WEAR}[name]()
    return P.s, P.parts


def pose(name):
    A = lambda d, x=(1, 0, 0): frame(d, x)
    if name in ('gloria',):
        return {}
    r = {'right_leg': Rz(.05) @ Ry(.18), 'left_leg': Rz(-.05) @ Ry(-.18)}
    lu, lf = A((1.2, 6.2, .3)), A((-.6, 5.8, -1.6))
    r.update({'left_arm': lu, 'left_forearm': lu.T @ lf})
    if name in ('moirai',):
        ru, rf = A((-1.0, 6.0, -.4)), A((1.2, 5.4, -2.2))
        return {**r, 'right_arm': ru, 'right_forearm': ru.T @ rf}
    d, side, w = {'esther': ((-.42, .40, -.81), (0, .8, .4), 'sword'), 'hubert': ((-.45, -.62, -.64), (-.5, .7, -.4), 'scythe')}.get(name, ((-.45, .47, -.76), (0, .6, .7), 'sword'))
    ru, rf = A((-1.6, 5.8, -.6)), A((-.5, 4.6, -3.6))
    H = frame(rf[:, 1], (.4, 0, 1))
    return {**r, 'right_arm': ru, 'right_forearm': ru.T @ rf, 'r_hand': rf.T @ H, w: H.T @ along(d, side)}


def main():
    want = [a for a in sys.argv[1:] if not a.startswith('-')] or list(FIGURES)
    from gen_you_adept import Sheet
    for n in want:
        ps, ls = parts(n)
        s = Sheet(64) if n == 'gloria' else skin(n)
        print(n, 'cubes, groups:', ya.write_bb(s.px, ps.px, ls, pose(n), n), 'sheet used:', ya.P.v + ya.P.row, '/', UNITS)


if __name__ == '__main__':
    main()
