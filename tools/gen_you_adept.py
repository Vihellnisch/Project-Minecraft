"""The You Adept: the rooster, built after the user's picture (2026-12-25). gen_adept_models.py calls skin() and parts() for the
mod's art (neutral pose); run on its own this writes the Blockbench model too, standing as in the picture.

python -E tools/gen_adept_models.py --only=you_adept    the mod's skin, parts sheet and spec
python -E tools/gen_you_adept.py                        tools/blockbench/you_adept.bbmodel + .png, with a looping idle sway
python -E tools/render_bbmodel.py <bbmodel> out.png "42,3;0,4;90,4"      a look at it from any side

The rig: his limbs are parts (the skin's arms and legs are see-through: his are slimmer than a player's), the forearms bend
(right_forearm, left_forearm), and the sword is in his LEFT hand: left_arm > left_forearm > l_hand > blade. pose() holds the
picture's stance, the sword over his shoulder, as turns to SET on those parts and on the player's limbs.

How the look is made (reusable for the other Adepts):
  add()    a thin plate is a full texel thick on the sheet and drawn thin by a negative inflate: no edge samples a neighbour
  ring()   leaves hung round an ellipse, each rolled about its length, so they lie over each other and never cut through
  chain()  plates end to end, each bent a little: crest feathers, ribbon tails
  ink      every plate's outline is painted near black, the shape cut out by see-through texels

Entity space: y down, feet at 24, front -z, +x = his left. 2 texels a unit.
"""
import base64, json, math, os, sys, uuid
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, 'blockbench')
sys.path.insert(0, HERE)
import gen_thumb_wear as tw            # noqa: E402  (exact-UV parts sheet)
from gen_heathcliff import Sheet, hexc, noise, mix  # noqa: E402

K, UNITS = 2, 256
P = tw.parts(UNITS)

INK, INK2 = hexc(0x0B0809), hexc(0x191315)
RED, RED_M, RED_D, RED_L = hexc(0xC8262B), hexc(0x9E1D21), hexc(0x5C1215), hexc(0xE23A38)
TAN, TAN_M, TAN_D, TAN_L = hexc(0x93704F), hexc(0x7A5A3E), hexc(0x4C382A), hexc(0xBC946A)
STR, STR_D, STR_DD, STR_L = hexc(0x6E523C), hexc(0x4B382C), hexc(0x33271F), hexc(0xB99A80)
FTH, FTH_D, FTH_L = hexc(0x5E361A), hexc(0x43260F), hexc(0x85522E)
ROB, ROB_D, ROB_DD, ROB_L = hexc(0x5C4B3F), hexc(0x3A2F2A), hexc(0x231C1A), hexc(0x83705F)
WRP, WRP_D, WRP_L = hexc(0x584C42), hexc(0x40362F), hexc(0x907C6C)
GRY = hexc(0x4A4047)
BRZ, BRZ_L = hexc(0x3E241B), hexc(0x94482A)


# ------------------------------------------------------------------------------------------------ maths
def Rx(a): c, s = math.cos(a), math.sin(a); return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
def Ry(a): c, s = math.cos(a), math.sin(a); return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
def Rz(a): c, s = math.cos(a), math.sin(a); return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def euler(R):
    """R = Rz Ry Rx, the order ModelPart and Blockbench groups both use."""
    y = -math.asin(max(-1, min(1, R[2, 0])))
    if abs(math.cos(y)) < 1e-6:
        return (math.atan2(-R[1, 2], R[1, 1]), y, 0.0)
    return (math.atan2(R[2, 1], R[2, 2]), y, math.atan2(R[1, 0], R[0, 0]))


def rad(d): return d * math.pi / 180


def facing(d, n):
    """The turn that points a hanging plate's length along d with its front face looking along n."""
    d = np.array(d, float) / np.linalg.norm(d)
    z = -np.array(n, float)
    z -= d * (z @ d)
    z /= np.linalg.norm(z)
    return np.stack([np.cross(d, z), d, z], 1)


def add(name, parent, piv, boxes, rot=(0, 0, 0)):
    if isinstance(rot, np.ndarray):
        rot = euler(rot)
    r = lambda t: [round(float(v), 4) for v in t]
    out = []
    for frm, size, paint in boxes:
        frm, size, inf = list(frm), list(size), 0.0
        k = min(range(3), key=lambda i: size[i])
        if size[k] < .35 and sorted(size)[1] >= 1:
            inf = -(.5 - size[k]) / 2
            for i in range(3):
                n = .5 if i == k else math.ceil(size[i] * 2 - .01) / 2
                frm[i] -= (n - size[i]) / 2 if i == k or i != 1 else (n - size[i] if frm[1] < -.5 else 0)
                size[i] = n
        out.append((tuple(r(frm)), tuple(r(size)), paint, round(inf, 4)))
    P.add(name, parent, r(piv), out, r(rot))


# ------------------------------------------------------------------------------------------------ painters
def flat(c):
    return lambda f, x, y, W, H: c


def across(f, x, W):
    """0..1 from the box's front (-z) to its back on a side face."""
    return (x + .5) / W if f == 'left' else 1 - (x + .5) / W


def blade_shape(t, tip=.45, root=.42):
    """Half width (0..1) along a feather: narrow root, full belly, long drawn point."""
    if t < .32:
        return root + (1 - root) * math.sin(t / .32 * math.pi / 2)
    return max(0.0, 1 - ((t - .32) / .68) ** 1.15)


def plume_paint(t0, t1, w, wmax, seed):
    """One length of a crest feather, growing toward -y: ink outline, red belly darkening to the tip, ink slits."""
    def p(f, x, y, W, H):
        if f not in ('left', 'right'):
            return None
        a = across(f, x, W)
        s = (a - .5) * w                                          # units off the midline (+ = back/under side)
        t = t1 - (y + .5) / H * (t1 - t0)
        h = blade_shape(t) * wmax / 2
        h -= .45 * (noise(int(t * 26), 3, seed) > .72) * (s < 0)     # nicks in the upper edge
        if abs(s) > h:
            return None
        if abs(s) > h - (.62 if s < 0 else .5) or t > .93:
            return INK
        for k, (c, end) in enumerate(((-.30, .50), (.34, .66))):   # slits running up from the root
            if t < end and abs(s - c * h - .25 * math.sin(t * 5 + seed + k)) < .27 * (1 - t / end) + .06:
                return INK
        v = t + (tw.vnoise(t * 22, s * 1.6 + 20, seed, 2.4) - .5) * .5 + (.10 if s < 0 else 0)
        return RED_L if v < .2 else RED if v < .56 else RED_M if v < .78 else RED_D
    return p


def core_paint(t0, t1, seed):
    def p(f, x, y, W, H):
        t = t1 - (y + .5) / H * (t1 - t0)
        return INK if W > 1 and x in (0, W - 1) else RED_M if t < .45 else RED_D
    return p


def ribbon_paint(t0, t1, w, wmax, seed, black):
    """A torn ribbon tail: wide ragged ink edges, a red heart lit along one side."""
    def p(f, x, y, W, H):
        if f not in ('left', 'right'):
            return None
        s = (across(f, x, W) - .5) * w
        t = t1 - (y + .5) / H * (t1 - t0)
        h = wmax / 2 * (1 - .15 * t if t < .62 else .9 * (1 - ((t - .62) / .38) ** 1.7) + .06)
        h -= .4 * (noise(int(t * 34), 1 if s < 0 else 2, seed) > .68)
        if abs(s) > h:
            return None
        if black or t > .86 or abs(s) > h - .55:
            return INK if noise(x, int(t * 40), seed) > .12 else INK2
        if abs(s + .1 + .5 * math.sin(t * 9 + seed)) < .25 and noise(int(t * 12), 5, seed) > .6:
            return INK
        return RED if s < -h * .15 else hexc(0x8A1A1C)
    return p


def leaf_paint(c, cd, cl, seed, point=.45, split=True):
    """A flat hanging feather, tip at the foot, ink outline, its lit margin and split tip."""
    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return None
        s = abs((x + .5) / W * 2 - 1)
        t = (y + .5) / H
        h = 1.0 if t < 1 - point else 1 - ((t - 1 + point) / point) ** 1.35
        lim = max(h, .08 if t < .97 else 0)
        if s > lim + 1e-6:
            return None
        e = 2.0 / W
        if s > lim - e * .95 or t > .93:
            return INK
        if s < e * .6 and t < .35:
            return INK
        if s > lim - e * 1.95:
            return cl if (x + seed) % 3 else c
        return c if t < .3 or s > .45 else cd
    return p


def cloth_paint(c, cd, cl, seed, tongues=2, depth=.34, taper=.2, maroon=False):
    """A robe strip: widening down, ink folds, its hem torn into long points."""
    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return None
        u, t = (x + .5) / W, (y + .5) / H
        s = abs(u * 2 - 1)
        lim = 1 - taper * (1 - t)
        if s > lim:
            return None
        k = u * tongues
        tri = abs((k % 1) * 2 - 1)                                   # 0 at a tongue's middle
        end = 1 - depth * (.18 + .82 * tri) * (.75 + .5 * noise(int(k), 1, seed)) - .10 * noise(int(k), 2, seed)
        if t > end:
            return None
        if t > end - 1.6 / H or s > lim - 1.7 / W:
            return INK
        fold = noise(x, 0, seed)
        if fold < .16 and t > .12:
            return INK if t < .7 else cd
        if maroon and t > .45 and noise(x, y // 5, seed + 4) > .45:
            return hexc(0x4A1418) if noise(x, y // 3, seed) > .4 else hexc(0x2C0D10)
        if t > end - .22 and tri > .35:
            return cl
        return c if fold > .35 else cd
    return p


AT = {'front': 0, 'left': 9, 'back': 18, 'right': 27, 'top': 4, 'bottom': 7}


def wrap_paint(seed, step=5, c=WRP, cd=WRP_D, cl=WRP_L):
    """Bandage turns: ink line, lit edge under it, flat plate."""
    def p(f, x, y, W, H):
        xx = x + AT[f]
        k = (y + int(1.6 * math.sin(xx * .33 + seed))) % step
        if k == 0:
            return INK
        return cl if k == 1 and noise(xx // 2, y // step, seed) > .25 else (cd if noise(xx // 3, y // step, seed + 1) > .5 else c)
    return p


def scarf_paint(seed, horiz=True, step=6):
    """Mottled tan and grey cloth, cut into sections by ink lines, ink along both hems."""
    def p(f, x, y, W, H):
        if f in ('top', 'bottom'):
            return INK if f == 'bottom' else (TAN_D if noise(x // 2, y // 2, seed) > .5 else INK2)
        a, b, L, M = (x, y, W, H) if horiz else (y, x, H, W)
        if b in (0, M - 1):
            return INK
        a += {'front': 0, 'left': 3, 'back': 1, 'right': 5}[f] + seed
        if (a + b // 2) % step == 0:
            return INK
        n = tw.vnoise(a, b * 1.3, seed, 3.2) + (.12 if b == 1 else 0)
        return TAN if n > .66 else TAN_M if n > .40 else GRY if n > .22 else TAN_D
    return p


def slat_paint(r0, r1, n, w, seed, pal, teeth=2.0):
    """One slat of the hat's cone (length along -z): a wedge, ink seams, a pale lit margin, the rim torn in teeth."""
    c, cd, cl = pal
    tan = math.tan(math.pi / n)

    def p(f, x, y, W, H):
        if f not in ('top', 'bottom'):
            return None
        s = ((x + .5) / W - .5) * w
        r = r0 + (y + .5) / H * (r1 - r0)
        h = r * tan + .12
        if abs(s) > h:
            return None
        cut = teeth * noise(x // 2, 1, seed) * (.5 + .5 * noise(x, 2, seed))
        if r > r1 - cut:
            return None
        if f == 'bottom':
            return INK if (x + seed) % 3 == 0 else INK2
        if r > r1 - cut - .5 or abs(s) > h - .42:
            return INK
        if s > h - 1.0 and r > r0 + (r1 - r0) * .25:
            return cl
        if noise(x, 0, seed) > .8 and r > r1 - 3:
            return INK
        return c if r > r1 - 2.8 or tw.vnoise(x, y, seed, 3) > .45 else cd
    return p


# ------------------------------------------------------------------------------------------------ builders
SWAY = {}                       # part -> (axis amplitudes in degrees, phase) for the idle animation


def chain(name, parent, piv, az, roll, elevs, lens, wmax, paint, core=None, sway=0, twist=0.0):
    """Plates end to end, thin in x and wide in z, each bent in its own plane to the given elevation (deg above straight back)."""
    total, t = sum(lens), 0.0
    R = Ry(az) @ Rx(-rad(90 - elevs[0])) @ Ry(roll)
    up, at = parent, piv
    for i, L in enumerate(lens):
        if i:
            R = Rx(rad(elevs[i] - elevs[i - 1]) * math.cos(roll)) @ Ry(twist)
        t0, t1 = t / total, min(1, (t + L) / total)
        lap = .7 if i < len(lens) - 1 else 0
        t1b = t1 + lap / total
        w = wmax * (1.0 if t0 < .7 else .8)
        w = math.ceil(w * 2) / 2
        boxes = [((-.12 - .008 * i, -L - lap, -w / 2), (.24 + .016 * i, L + lap, w), paint(t0, t1b, w, i))]
        if core and i < len(lens) - 1:
            cw, ct = core
            cw *= (1, .85, .5)[min(i, 2)]
            ct *= (1, .8, .5)[min(i, 2)]
            boxes.append(((-ct / 2, -L, -cw / 2), (ct, L, cw), core_paint(t0, t1, i)))
        n = f'{name}_{i + 1}'
        add(n, up, at, boxes, R)
        if sway:
            SWAY[n] = ((sway * (.4 + .5 * i), 0, sway * .5 * (i > 0)), az * 1.3 + i * .55 + piv[0])
        up, at, t = n, (0, -L, 0), t + L


def ring(prefix, parent, y, rx, rz, n, off, w, L, tilt, paint, skip=None, vary=0.0, thick=.24, roll=.34):
    """n leaves hung round an ellipse, each facing out along its normal, tilted away from the body."""
    for i in range(n):
        a = (i + off) / n * 2 * math.pi
        if skip and skip(a):
            continue
        nx, nz = math.sin(a) / rx, math.cos(a) / rz
        th = math.atan2(nx, nz)
        l = L * (1 + vary * (noise(i, 7, n) - .5))
        tl = tilt * (1 + .35 * (noise(i, 9, n) - .5)) + .012 * (i % 2)
        add(f'{prefix}_{i}', parent, (-rx * math.sin(a), y, -rz * math.cos(a)),
            [((-w / 2, 0, -thick / 2), (w, l, thick), paint(i, a))], Ry(th) @ Rx(-tl) @ Ry(roll))


# ================================================================================================ the skin (head, body)
FACE = [                       # 16 x 16, x 0 = his right (the viewer's left)
    '################',
    '################',
    '################',
    '################',
    'hhhhh###########',
    'hhhHhh##########',
    'hhHhh#kkkk######',
    'hhHhkWWIWk####hh',
    'HhhhsdWWdd##BBbh',
    'hHhkssssdBBBBbkh',
    'hhkssBBBBBbbkskh',
    'hkkBBBBbbkksskbk',
    'kBBbbkkSSsskkbBk',
    'kkkkssSSSssskbbk',
    'TTTTTkkkkkkkTTTT',
    'tTTTTTTkTTTTtttt',
]
FP = {'#': INK, 'k': INK2, 'h': hexc(0x2A211D), 'H': hexc(0x41342C), 'W': hexc(0xE4E0DC), 'I': hexc(0x3A3A40), 's': hexc(0xA98876),
      'd': hexc(0x7C6054), 'S': hexc(0xC7A28C), 'B': hexc(0x8A6448), 'b': hexc(0x634736), 'T': TAN_M, 't': TAN_D}


def skin():
    s = Sheet(64)

    def head(f, x, y, W, H):
        if f == 'front':
            return FP[FACE[y][x]]
        if f == 'bottom':
            return INK
        n = noise(x, y // 5, 31)
        if f != 'top' and y >= 13:
            return TAN_D
        return FP['H'] if n > .84 else FP['h'] if n > .32 else INK2

    def body(f, x, y, W, H):
        return INK if noise(x, y // 4, 40) > .35 else INK2
    s.box(0, 0, 8, 8, 8, head)
    s.box(16, 16, 8, 12, 4, body)
    return s                                                          # arms and legs are parts: slimmer than a player's


# ================================================================================================ parts
def hat():
    tilt = Rx(.10) @ Rz(.03)
    add('hat', 'head', (0, -8.9, .4), [((-2.0, -2.9, -2.0), (4.0, 1.4, 4.0), flat(INK2)), ((-4.25, 0, -4.25), (8.5, 1.0, 8.5), flat(INK))], tilt)
    dark = (STR, STR_D, STR_L)
    light = (TAN, TAN_M, TAN_L)
    # under tier: torn brown brim, longer behind; upper tier: the pale bound cloth round the crown
    n = 16
    for i in range(n):
        a = i / n * 2 * math.pi
        back = max(0, -math.cos(a)) ** 2
        r1 = 10.0 + 1.9 * back + .8 * (i % 2) + .7 * max(0, math.cos(a)) ** 3
        w = math.ceil(2 * (r1 * math.tan(math.pi / n) + .2) * 2) / 2
        sl = .40 - .24 * back
        add(f'brim_{i}', 'hat', (0, -1.9, 0), [((-w / 2, 0, -r1), (w, .25, r1 - 2.0), slat_paint(2.0, r1, n, w, 50 + i, dark, 2.6))], Ry(a) @ Rx(sl))
    n = 12
    for i in range(n):
        a = (i + .5) / n * 2 * math.pi
        r1 = 6.4 + .7 * (i % 3 == 0)
        w = math.ceil(2 * (r1 * math.tan(math.pi / n) + .2) * 2) / 2
        add(f'band_{i}', 'hat', (0, -2.75, 0), [((-w / 2, 0, -r1), (w, .3, r1 - 1.0), slat_paint(1.0, r1, n, w, 80 + i, light, .8))], Ry(a) @ Rx(.34))
    # hanging straw teeth under the rim: the pale ragged fringe over his eyes
    for i in range(18):
        a = (i + .5) / 18 * 2 * math.pi
        r = 8.6
        if math.cos(a) > .55:
            continue
        add(f'tooth_{i}', 'hat', (-r * math.sin(a), 1.25 - 1.6 * max(0, -math.cos(a)), -r * math.cos(a)),
            [((-1.0, 0, -.12), (2.0, 1.7 + (i % 3) * .5, .24), leaf_paint(STR, STR_D, STR_L, i, .7))], Ry(a) @ Rx(-.25))
    # the beak: the brim drawn out in front to one long black point
    up, at, R = 'hat', (0, .75, -6.6), Rx(.25)
    for i, (w, h, L) in enumerate(((6.0, .9, 3.0), (4.6, .85, 2.8), (3.2, .85, 2.8), (1.9, .65, 2.8), (.9, .45, 2.6))):
        def pb(f, x, y, W, H, i=i):
            if f in ('left', 'right', 'bottom', 'front', 'back'):
                return INK
            if x in (0, W - 1) or i >= 3 or (x + i) % 4 == 0:
                return INK
            v = noise(x, y // 2, 95 + i)
            return STR_L if v > .86 else STR if v > .5 and i < 2 else STR_D if v > .2 else STR_DD
        add(f'beak_{i + 1}', up, at, [((-w / 2, -h / 2, -L - .3), (w, h, L + .3), pb)], R)
        up, at, R = f'beak_{i + 1}', (0, 0, -L), Rx(-.045)
    # two thin black spikes off the back of the brim
    for i, (x, y, L, e) in enumerate(((-2.5, -.3, 7.5, 6), (2.0, -.7, 8.5, 10), (0, .1, 6.5, -4))):
        add(f'brim_spike_{i}', 'hat', (x, y, 7.6), [((-.5, -.25, 0), (1.0, .5, L * .6), flat(INK)), ((-.25, -.15, L * .6), (.5, .3, L * .4), flat(INK))],
            Ry(-x * .06) @ Rx(rad(e)))


def crest():
    # every feather is rolled a little about its own length, so neighbours lie over each other like shingles and never cut through
    rows = [(0, .42, 0, ((88, 6.5, 3.5), (68, 9.5, 4.5), (50, 12.5, 5.5), (35, 15.5, 6.0), (21, 18.5, 6.0), (8, 21, 6.0), (-3, 20.5, 5.0))),
            (.24, .55, 1.5, ((72, 8.5, 4.5), (50, 11.5, 5.5), (30, 15, 6.0), (13, 18, 6.0), (-2, 18.5, 5.0))),
            (.56, .75, 2.7, ((58, 8, 4.0), (32, 11.5, 5.0), (10, 14.5, 5.0))),
            (.30, 1.25, 1.2, ((84, 7.5, 4.5), (64, 10, 5.0)))]              # broad side to the front: the crest's face
    k = 0
    for az, roll, x, fs in rows:
        for sx in ((1,) if az == 0 else (1, -1)):
            for j, (e, L, w) in enumerate(fs):
                seed = 100 + k
                chain(f'plume_{k}', 'hat', (sx * x, -2.3 + .25 * x, -1.6 + .45 * j), sx * az, -sx * roll,
                      [e + o for o in (17, -2, 1, 40)], [L * v for v in (.30, .28, .26, .24)], w,
                      lambda t0, t1, wd, i, w=w, seed=seed: plume_paint(t0, t1, wd, w, seed), sway=1.1)
                k += 1


def hair():
    c, d, l = FP['h'], INK2, FP['H']

    def lock(seed):
        def p(f, x, y, W, H):
            if f in ('top', 'bottom'):
                return d
            if y >= H - 1 - int(3 * noise(x, 3, seed)):
                return None
            return INK if (x + seed) % 4 == 0 else l if noise(x, y // 4, seed) > .8 else c
        return p
    add('hair', 'head', (0, 0, 0), [((-4.4, -8.0, 1.2), (8.8, 7.0, 3.3), lock(1)), ((-4.45, -8.0, -4.3), (1.2, 6.2, 5.6), lock(2)),
                                    ((3.25, -8.0, -4.3), (1.2, 5.4, 5.6), lock(3))])
    for i, (x, w, L, rz) in enumerate(((-4.0, 1.5, 5.8, .05), (-2.9, 1.0, 4.6, -.06), (-1.7, 1.0, 2.4, -.10), (3.4, 1.0, 5.2, -.06))):
        add(f'bang_{i}', 'head', (x + w / 2, -7.6, -4.35), [((-w / 2, 0, -.3), (w, L, .5), lock(5 + i))], (-.03, 0, rz))


def clothes():
    # the bound scarf: two slabs wound on opposite slants, then a loop draped low across the chest
    add('scarf_a', 'body', (0, -1.0, 0), [((-4.75, -1.5, -4.9), (9.5, 2.9, 9.4), scarf_paint(3))], (.07, 0, .09))
    add('scarf_b', 'body', (0, .8, 0), [((-5.3, -1.5, -5.1), (10.6, 2.9, 9.4), scarf_paint(8))], (.10, 0, -.13))
    U = [(-5.2, .9), (-3.9, 4.2), (-1.0, 6.4), (2.0, 6.0), (4.4, 3.2), (5.3, .2)]
    for i in range(5):
        (x0, y0), (x1, y1) = U[i], U[i + 1]
        L, a = math.hypot(x1 - x0, y1 - y0), math.atan2(y1 - y0, x1 - x0)
        z = -5.5 - .35 * math.sin((i + .5) / 5 * math.pi)
        add(f'drape_{i}', 'body', (x0, y0, z), [((-.6, -1.4, -.5 - .02 * i), (L + 1.2, 2.8, 1.0), scarf_paint(12 + i * 5))], (0, 0, a))
    # the feather mantle: ink underlayer standing off it in spikes, three rows of brown leaves
    add('mantle', 'body', (0, 0, 0), [((-5.2, -.5, -3.0), (10.4, 5.5, 6.0), lambda f, x, y, W, H: INK if (x + y) % 3 else FTH_D)])
    blk = lambda i, a: leaf_paint(INK, INK, INK2, i, .75)
    brn = lambda s: (lambda i, a: leaf_paint(*((FTH, FTH_D, FTH_L) if noise(i, s, 2) > .2 or math.cos(a) > .3 else (FTH_D, INK2, FTH)), i + s, .5))
    ring('quill', 'body', 1.2, 4.7, 2.7, 14, 0, 2.5, 8.6, .27, blk, vary=.3)
    ring('mant_c', 'body', 3.2, 5.0, 3.2, 11, .5, 3.5, 6.0, .30, brn(1), vary=.3)
    ring('mant_b', 'body', 1.2, 5.3, 3.4, 11, 0, 3.5, 5.5, .42, brn(2), vary=.2)
    ring('mant_a', 'body', -.5, 5.3, 3.4, 11, .5, 3.5, 5.0, .55, brn(3), vary=.2)
    # the robe: an ink underskirt in long torn points, over it lit strips, the dark sign panel on his right front
    ring('under', 'body', 7.2, 4.3, 2.7, 14, .5, 5.5, 12.6, .42, lambda i, a: cloth_paint(INK2, INK, INK2, 200 + i, 2, .36), vary=.10)

    def strip(i, a):
        c = math.cos(a)
        right = math.sin(a) > .25
        if c > .15 and not right:
            return cloth_paint(ROB, hexc(0x51423A), ROB_L, 220 + i, 2, .34)
        if c > -.1:
            return cloth_paint(ROB_D, ROB_DD, ROB, 220 + i, 2, .34, maroon=right)
        return cloth_paint(ROB_DD, INK2, ROB_D, 220 + i, 2, .34, maroon=i % 3 == 0)
    ring('robe', 'body', 7.0, 4.6, 3.0, 13, 0, 5.5, 12.0, .47, strip, vary=.12)

    art = ['.....g...g....', '..g..gg..gg...', '..gg.g.g.g.g..', '...g..g.gg.g..', '.g..........g.', '..gg.......g..', '.....rr....g..',
           '.g..rRRr..g.gg', '..g.rRRr...gg.', '.....rr....g..', 'gggg......g.gg', '....g.ggg..gg.', 'gggg.g...g....', '...g......g...',
           '...g......g...', '.gg.g....g....', '.....gggg.....']

    def sign(f, x, y, W, H):
        if f != 'front':
            return INK if f == 'back' and y < H - 4 else None
        if abs((x + .5) / W * 2 - 1) > .66 + .34 * min(1, (y + 1) / 9):
            return None
        gy = y - 3
        ch = art[gy][x - 1] if 0 <= gy < 17 and 0 <= x - 1 < 14 else '.'
        if ch != '.':
            return {'g': hexc(0x8C827E), 'r': hexc(0x7A1A1C), 'R': hexc(0xE04038)}[ch]
        if y >= H - 1 - int(5 * abs(((x + .5) / W * 3 % 1) * 2 - 1)):
            return None
        if x in (0, W - 1):
            return INK
        return hexc(0x3C1417) if y > 15 and noise(x // 2, y // 3, 7) > .5 else ROB_DD if noise(x, y // 5, 8) > .3 else ROB_D
    add('sign', 'body', (-3.2, 7.8, -4.0), [((-4.0, 0, -.15), (8.0, 11.0, .3), sign)], Ry(.62) @ Rx(-.50))
    # red cord: the bow at his left front, one loop, two long ends
    r1 = lambda f, x, y, W, H: RED if f in ('front', 'top') else RED_M
    cord = [((-.35, 0, -.2), (.7, 9.5, .4), r1)], [((-.35, 0, -.2), (.7, 5.5, .4), r1)]
    add('cord', 'body', (2.9, 7.4, -5.2), [((-.7, -.6, -.45), (1.4, 1.3, .7), flat(RED))], (-.50, -.10, 0))
    add('cord_end_a', 'cord', (-.4, .2, 0), cord[0], (0, 0, -.02))
    add('cord_end_b', 'cord', (.4, .2, 0), cord[1], (0, 0, -.16))
    add('cord_loop', 'cord', (.3, 0, 0), [((0, -.9, -.2), (2.8, .6, .4), r1), ((2.3, -.9, -.2), (.6, 2.0, .4), r1), ((0, .55, -.2), (2.6, .6, .4), r1)], (0, 0, -.25))
    for n_, ph in (('cord_end_a', 0), ('cord_end_b', .8)):
        SWAY[n_] = ((2, 0, 2.5), ph)


def tails():
    # torn ribbon coattails: out behind, up, and over into hooked tips; some all ink
    R = [  # x, y, az, roll, elevations, lengths, width, black
        (-2.6, 14.0, -.10, .50, (8, 44, 66, 30, 4, -28), (4.5, 5, 5, 4.2, 4, 3.8), 4.5, False),
        (-3.6, 14.6, -.38, .60, (2, 26, 44, 22, -4, -46), (4.5, 5, 4.6, 4.2, 4, 3.6), 4.0, False),
        (-1.4, 15.6, -.18, .45, (-12, 4, 24, 14, -24, -72), (5, 5, 5, 4.4, 4, 3.6), 4.5, False),
        (2.4, 14.2, .22, -.55, (6, 36, 54, 26, 0, -38), (4.5, 5, 4.6, 4.2, 4, 3.4), 4.0, False),
        (3.4, 15.4, .42, -.55, (-8, 10, 26, 8, -22, -60), (4.6, 5, 4.6, 4.2, 3.8, 3.2), 4.0, False),
        (.6, 14.8, .06, .35, (4, 30, 34, 10, -14, -40), (4.6, 5, 5, 4.6, 4.2, 4), 3.5, True),
        (1.2, 13.4, .10, -.30, (20, 58, 80, 48, 12, -20), (4.2, 4.4, 4.2, 3.8, 3.4, 3), 3.0, True),
        (-.4, 15.4, -.04, .30, (-12, -2, -12, -34, -54), (4.8, 4.6, 4.2, 3.8, 3), 3.5, True)]
    for i, (x, y, az, roll, el, ln, w, black) in enumerate(R):
        chain(f'ribbon_{i}', 'body', (x, y, 4.6), az, roll, el, ln, w,
              lambda t0, t1, wd, j, w=w, i=i, b=black: ribbon_paint(t0, t1, wd, w, 300 + i, b), sway=2.2)
    # the wide bound band trailing off his right hip
    def band(j):
        def p(f, x, y, W, H):
            if f not in ('front', 'back'):
                return INK
            if x in (0, W - 1) or (y + x // 2) % 8 == 0 or (j == 2 and y >= H - 1 - abs(x - W // 2)):
                return None if j == 2 and y >= H - abs(x - W // 2) else INK
            return TAN_L if x == 1 and y % 8 > 3 else hexc(0x7C5E4E) if j else TAN_M if noise(x // 2, y // 4, 66) > .3 else TAN
        return p
    add('band_tail_1', 'body', (-5.2, 6.0, 2.4), [((-1.6, 0, -.2), (3.2, 5.4, .4), band(0))], facing((-.30, .72, .62), (-.9, .05, -.42)))
    add('band_tail_2', 'band_tail_1', (0, 5.0, 0), [((-1.5, 0, -.2), (3.0, 5.4, .4), band(1))], (.10, 0, .04))
    add('band_tail_3', 'band_tail_2', (0, 5.0, 0), [((-1.5, 0, -.2), (3.0, 4.5, .4), band(2))], (.18, 0, .04))
    for i in (1, 2, 3):
        SWAY[f'band_tail_{i}'] = ((1.2 * i, 0, .8), i * .5)


def limbs():
    for side, sx in (('right', -1), ('left', 1)):
        arm, leg, s = side + '_arm', side + '_leg', side[0]
        cx = sx * 1.0
        # upper arm under a cap of feathers, a jointed forearm, plated gauntlet
        add(f'{s}_upper', arm, (0, 0, 0), [((cx - 1.6, -1.8, -1.6), (3.2, 6.6, 3.2), wrap_paint(3 + sx, 6, WRP_D, INK2, WRP))])
        add(f'{s}_cap', arm, (0, 0, 0), [((cx - 2.0, -2.2, -2.2), (4.0, 3.2, 4.4), lambda f, x, y, W, H: INK if (x * 2 + y) % 5 else FTH)])
        for j, (y, L, tl, col) in enumerate(((.6, 5.4, .40, None), (.0, 4.8, .34, 1), (-1.8, 4.6, .52, 1))):
            for i, a in enumerate((-1.05, -.52, 0, .52, 1.05)):
                a += .26 * (j % 2)
                th = -sx * math.pi / 2 + a
                paint = leaf_paint(FTH, FTH_D, FTH_L, i + j * 5, .5) if col else leaf_paint(INK, INK, INK2, i, .75)
                add(f'{s}_leaf_{j}{i}', arm, (cx - 2.1 * math.sin(th), y, -2.1 * math.cos(th)), [((-1.4, 0, -.12), (2.8, L, .24), paint)],
                    Ry(th) @ Rx(-tl))
        fore = f'{side}_forearm'
        add(fore, arm, (cx, 4.4, 0), [((-1.45, -.5, -1.45), (2.9, 4.6, 2.9), wrap_paint(11 + sx, 5)),
                                      ((-1.75, 2.4, -1.75), (3.5, 1.9, 3.5), wrap_paint(17 + sx, 3))])
        plate = wrap_paint(23, 3, WRP, WRP_D, WRP_L)
        if side == 'right':                                          # the open hand, clawed fingers hanging
            add('r_hand', fore, (0, 4.1, 0), [((-1.0, 0, -1.6), (2.0, 1.7, 3.2), plate)])
            for i in range(4):
                z = -1.25 + i * .84
                add(f'r_finger_{i}', 'r_hand', (.1, 1.6, z), [((-.35, 0, -.35), (.7, 1.3, .7), plate)], (0, 0, -.18 - .05 * i))
                add(f'r_claw_{i}', f'r_finger_{i}', (0, 1.2, 0), [((-.3, 0, -.3), (.6, .9, .6), plate), ((-.15, .8, -.15), (.3, .7, .3), flat(INK))], (0, 0, -.35))
            add('r_thumb', 'r_hand', (.6, .5, -1.7), [((-.35, 0, -.35), (.7, 1.5, .7), plate), ((-.15, 1.4, -.15), (.3, .6, .3), flat(INK))], (-.5, 0, -.3))
        else:                                                        # the fist round the hilt
            add('l_hand', fore, (0, 4.1, 0), [((-1.25, 0, -1.3), (2.5, 2.2, 2.6), plate)])
            for i in range(4):
                add(f'l_finger_{i}', 'l_hand', (-1.35, .2 + i * .55, 0), [((-.35, -.24, -1.5), (.7, .5, 2.9), plate)])
        # bird legs: bound shins narrowing to the ankle, three hooked toes in front and a spur behind
        add(f'{s}_shank', leg, (0, 0, 0), [((-1.7, 0, -1.7), (3.4, 5.5, 3.4), flat(INK2)), ((-1.25, 5.0, -1.25), (2.5, 3.6, 2.5), wrap_paint(31 + sx, 5)),
                                           ((-1.15, 8.2, -1.2), (2.3, 2.6, 2.4), wrap_paint(37 + sx, 3)), ((-1.5, 9.9, -1.9), (3.0, 1.6, 3.5), wrap_paint(41, 4))])
        toe = lambda f, x, y, W, H: INK if f == 'bottom' else (WRP_L if (f == 'top' and x in (0, W - 1)) or y == 0 else WRP if noise(x, y, 5) > .4 else WRP_D)
        for i, (x, yaw, L) in enumerate(((-1.0, .55, 2.6), (0, 0, 3.1), (1.0, -.55, 2.6), (0, math.pi, 1.3))):
            piv = (x, 10.5, -1.4) if i < 3 else (0, 10.4, 1.2)
            t = f'{s}_toe_{i}'
            add(t, leg, piv, [((-.6, -.6, -L), (1.2, 1.2, L + .3), toe)], Ry(yaw) @ Rx(-.16))
            add(t + 'k', t, (0, -.1, -L), [((-.5, -.75, -1.0), (1.0, 1.1, 1.3), toe), ((-.18, -1.7, -.2), (.36, 1.1, .4), flat(INK))], (.62, 0, 0))
            if i == 3:
                continue
            add(t + 'c', t + 'k', (0, -.2, -1.0), [((-.32, -.35, -1.2), (.64, .7, 1.3), toe), ((-.15, -.1, -2.0), (.3, .35, .9), flat(INK))], (.42, 0, 0))


def sword():
    grip = lambda f, x, y, W, H: hexc(0x4A4542) if (x + y) % 3 == 0 else hexc(0xB5ADA6) if noise(x, y, 4) > .35 else hexc(0x857C76)

    def brz(f, x, y, W, H):
        edge = x in (0, W - 1) or y in (0, H - 1)
        return INK2 if edge and min(W, H) > 2 else BRZ_L if noise(x, y, 9) > .6 else BRZ

    def pommel(f, x, y, W, H):
        m = max(abs(x - (W - 1) / 2), abs(y - (H - 1) / 2))
        return INK2 if m > min(W, H) / 2 - .6 else BRZ_L if .6 < m else BRZ
    LB = 32.0

    def steel(f, x, y, W, H):
        """The blade's end: deep red, an ink edge, glowing wave lines; cut square on a slant."""
        if f in ('front', 'back'):
            return INK
        if f in ('top', 'bottom'):
            return RED_D if x % 2 else INK
        a = (1 - across(f, x, W)) * W                                 # texels from the hilt end
        if a > W - 1.6 + y * .35 - .8:
            return INK
        if y in (0, H - 1):
            return INK
        k = int(a) % 10
        line = (1, 1, 2, 3, 4, 4, 4, 3, 2, 1)[k]                      # the glowing wave, a dimmer one crossing half a turn behind
        return hexc(0xFF3432) if y == line else hexc(0x9E1318) if y == 5 - line else hexc(0x5C0A0E)

    def rag(seed, d=1.6):
        def p(f, x, y, W, H):
            if f in ('front', 'back'):
                return INK
            if f in ('left', 'right') and (y < d * noise(x // 2, 1, seed) - .3 or y > H - 1 - d * noise(x // 2, 2, seed) + .3):
                return None
            if f in ('top', 'bottom'):
                return None
            return INK2 if (x + y) % 6 == 0 else INK
        return p
    add('blade', 'l_hand', (0, 1.1, 0), [
        ((-.45, -.45, -1.6), (.9, .9, 6.2), grip), ((-.5, -.6, 4.35), (1.0, 1.2, .5), brz), ((-.6, -1.0, 4.8), (1.2, 2.0, 1.5), pommel), ((-.45, -.5, 6.2), (.9, 1.0, .6), brz),
        ((-.55, -3.2, -2.5), (1.1, 6.4, 1.0), brz), ((-.7, -4.0, -2.7), (1.4, 1.0, 1.4), pommel), ((-.7, 3.0, -2.7), (1.4, 1.0, 1.4), pommel),
        ((-.35, -1.5, -LB), (.7, 3.0, 13.0), steel), ((-.40, -1.4, -LB + 12.9), (.8, 2.8, LB - 12.9 - 2.4), flat(INK2)),
        ((-.60, -2.0, -LB + 11.0), (1.2, 4.0, LB - 11.0 - 2.6), rag(3, 2.4)), ((-.85, -1.75, -LB + 15), (1.7, 3.5, 11.0), rag(5, 1.8))])
    for i, (z, y, r) in enumerate(((-17.4, 1.5, .5), (-13, 1.6, .7), (-9, 1.6, .4), (-15, -1.6, 2.6), (-7, -1.6, 2.8))):
        add(f'rag_{i}', 'blade', (0, y, z), [((-.12, 0, -.9), (.24, 1.9, 1.8), lambda f, x, y, W, H: INK if f in ('left', 'right') and abs(x - (W - 1) / 2) <= (H - y) * .5 else None)], (r, 0, 0))


def bloodflame():
    """For the Bloodflame Massacre: the blade bared and glowing, a second one of blood in his right hand, wings. Hidden otherwise."""
    from adept_kit import Plate, band_paint
    LB, WB = 33.0, 3.5
    HOT = [hexc(v) for v in (0xFFF6DC, 0xFFD27A, 0xF59A3A, 0xE8521E, 0xC4221A, 0x8E1216)]
    b = Plate(LB, WB, -WB / 2).poly([(0, -1.1), (LB - 1.4, -1.1), (LB - .3, 1.1), (0, 1.1)], INK).poly([(0, -.75), (LB - 1.7, -.75), (LB - .9, .75), (0, .75)], RED)
    ink = lambda u, v, c: c if c == INK else HOT[0] if abs(v - .45 * math.sin(u * 1.15)) < .24 and u < LB * .8 else HOT[max(0, min(5, int(u / LB * 5.2 + 1.2 * (noise(int(u * 2), int(v * 2) + 9, 5) - .5) + .4)))]
    b.tone(ink)
    hilt = [((-.45, -.45, -1.6), (.9, .9, 6.2), lambda f, x, y, W, H: INK if (x + y) % 3 == 0 else hexc(0xB5ADA6)), ((-.6, -1.0, 4.8), (1.2, 2.0, 1.5), lambda f, x, y, W, H: BRZ_L if (x + y) % 3 else BRZ),
            ((-.6, -3.0, -2.6), (1.2, 6.0, 1.0), lambda f, x, y, W, H: BRZ_L if y % 3 == 1 else BRZ)]
    add('lit', 'l_hand', (0, 1.1, 0), hilt + b.boxes(-2.4, (-.35, 0, .35)))
    BL = [hexc(v) for v in (0xFF7A5C, 0xFF3B30, 0xE0201E, 0xA80F14)]
    LR = 31.0
    f = Plate(LR, 8.0, -4.0)
    f.poly([(-1, -.4), (1.5, -2.2), (3, -.8), (5, -3.4), (6.2, -1.0), (9, -1.4), (13, -.9), (17, -1.7), (21, -.7), (26, -1.2), (LR - .5, .1), (25, 1.0), (22, .6), (18, 1.5), (14, .8), (10, 1.6), (7.4, .9), (6.0, 3.2), (3.8, 1.0), (1.8, 2.6), (-1, .5)], BL[2])
    f.tone(lambda u, v, c: BL[0] if abs(v) < .3 + .3 * noise(int(u), 1, 3) and u < 24 else BL[1] if noise(int(u * 2), int(v * 2) + 20, 7) > .35 else BL[3] if noise(int(u * 2), int(v * 2) + 20, 8) > .7 else BL[2])
    add('blood', 'r_hand', (0, 1.0, 0), f.boxes(-1.0, (-.3, .3)))
    add('blood_x', 'blood', (0, 0, 0), f.boxes(-1.0, (0,)), (0, 0, math.pi / 2))
    for i in range(7):                                            # drops thrown off it
        add(f'drop_{i}', 'blood', ((i % 3 - 1) * 1.1, (-2.6, 2.2, -1.8, 2.8, -2.2, 1.9, -2.5)[i], -3.5 - i * 3.6), [((-.35, -.35, -.6), (.7, .7, 1.2 + .5 * (i % 2)), flat(BL[1 + i % 2]))], (.4 * i, .3, 0))
    # the wings: an arm of small feathers, the long ones fanned from its end
    F0, F1, F2, FI = hexc(0x4A2C17), hexc(0x33200F), hexc(0x7A5230), hexc(0x120C0A)
    for s, sx in (('r', -1), ('l', 1)):
        w = f'wing_{s}'
        add(w, 'body', (sx * 2.6, 2.6, 2.8), [((-.8, -.8, -.6), (1.6, 1.6, 1.4), flat(FI))])
        bone = np.array((sx * 7.5, -5.0, 1.6))
        add(f'{w}_bone', w, (0, 0, 0), [((-1.0, 0, -.6), (2.0, 9.5, 1.2), lambda f, x, y, W, H: FI if x in (0, W - 1) else F1)], facing(bone, (0, 0, -1)))
        for i in range(9):                                        # the long feathers: from straight up and out, round to down and out
            a = -.62 + i * .245
            L = (17.5, 20.5, 22.5, 23.0, 22.0, 20.0, 17.5, 14.5, 12.0)[i]
            at = bone * (1.0 - .085 * max(0, i - 2))
            d = np.array((sx * math.cos(a), math.sin(a), .10 + .02 * i))
            add(f'{w}_long_{i}', w, at + np.array((0, 0, .10 * i)), [((-2.0, 0, -.12), (4.0, L, .24), leaf_paint(FI if i % 3 == 1 else F0, FI if i % 3 == 1 else F1, F2, i, .5))], facing(d, (0, .1, -1)))
        for i in range(8):                                        # coverts lying over their roots, front and back
            a = -.75 + i * .30
            d = np.array((sx * math.cos(a), math.sin(a), .1))
            for j, z in enumerate((-.7, 1.7)):
                add(f'{w}_cov_{i}{"ab"[j]}', w, bone * (.95 - .10 * max(0, i - 1)) + np.array((0, 0, z)), [((-1.5, 0, -.12), (3.0, 8.5 - .3 * i, .24), leaf_paint(FTH, FTH_D, FTH_L, i + j, .5))], facing(d, (0, 0, -1)))


# ================================================================================================ pose, writing
PLAYER = {'head': ((0, 0, 0), [((0, 0), (-4, -8, -4), (8, 8, 8))]), 'body': ((0, 0, 0), [((16, 16), (-4, 0, -2), (8, 12, 4))]),
          'right_arm': ((-5, 2, 0), []), 'left_arm': ((5, 2, 0), []), 'right_leg': ((-1.9, 12, 0), []), 'left_leg': ((1.9, 12, 0), [])}


def point(d):
    """The turn (Rz Rx) that swings a hanging limb (0,1,0) to direction d."""
    d = np.array(d, float) / np.linalg.norm(d)
    return Rz(math.atan2(-d[0], d[1])) @ Rx(math.asin(d[2]))


def pose():
    """The reference stance: the sword over his left shoulder, the right hand open at his side, feet planted wide."""
    up = point((3.6, 4.2, -1.8))
    d = np.array((-.4, -4.2, -4.0)); d /= np.linalg.norm(d)
    x = np.array((1.0, 0, 0)); x -= d * (x @ d); x /= np.linalg.norm(x)   # his forearm's own x stays near level
    F = np.stack([x, d, np.cross(x, d)], 1)
    blade = Ry(math.pi - .30) @ Rx(-.25)
    return {'left_arm': up, 'left_forearm': up.T @ F, 'blade': F.T @ blade,
            'right_arm': Rz(.24) @ Rx(-.10), 'right_forearm': Rx(-.18) @ Rz(-.10),
            'right_leg': Rz(.20) @ Ry(.55) @ Rx(.04), 'left_leg': Rz(-.20) @ Rx(-.10) @ Ry(-.35), 'head': Ry(.10) @ Rx(.03)}


def uid():
    uid.n += 1
    return str(uuid.uuid5(uuid.NAMESPACE_URL, f'{uid.who}/{uid.n}'))


uid.n, uid.who = 0, 'you_adept'


def bb_rot(r):
    return [-math.degrees(r[0]), -math.degrees(r[1]), math.degrees(r[2])]   # a half turn about z: x and y flip


def write_bb(skin_px, parts_px, parts, posed, model_name='you_adept'):
    uid.n, uid.who = 0, model_name
    W, H = parts_px.shape[1] // K, parts_px.shape[0] // K + 64
    atlas = np.zeros((H * K, W * K, 4), np.uint8)
    atlas[:64 * K, :64 * K] = skin_px
    atlas[64 * K:, :] = parts_px
    tex = os.path.join(OUT, model_name + '.png')
    Image.fromarray(atlas, 'RGBA').save(tex)
    elements, groups, outliner = [], {}, []

    def cube(name, a, size, uv, inf=0.0):
        (x, y, z), (w, h, d), (u, v) = a, size, uv
        F = {'north': [u + d, v + d, u + d + w, v + d + h], 'east': [u, v + d, u + d, v + d + h],
             'south': [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h], 'west': [u + d + w, v + d, u + 2 * d + w, v + d + h],
             'up': [u + d + w, v + d, u + d, v], 'down': [u + d + 2 * w, v, u + d + w, v + d]}
        e = {'name': name, 'box_uv': False, 'rescale': False, 'locked': False, 'inflate': inf, 'from': [-(x + w), 24 - (y + h), z], 'to': [-x, 24 - y, z + d],
             'autouv': 0, 'color': 0, 'origin': [-x, 24 - y, z], 'rotation': [0, 0, 0],
             'faces': {k: {'uv': [round(t, 4) for t in r], 'texture': 0} for k, r in F.items()}, 'type': 'cube', 'uuid': uid()}
        elements.append(e)
        return e['uuid']

    def group(name, piv, rot, kids):
        g = {'name': name, 'origin': [-piv[0], 24 - piv[1], piv[2]], 'rotation': [round(v, 4) for v in bb_rot(rot)], 'color': 0, 'uuid': uid(),
             'export': True, 'mirror_uv': False, 'isOpen': False, 'locked': False, 'visibility': True, 'autouv': 0, 'children': kids}
        groups[name] = (g, piv)
        return g
    for n, (piv, boxes) in PLAYER.items():
        outliner.append(group(n, piv, euler(posed[n]) if n in posed else (0, 0, 0),
                              [cube(n, [piv[k] + f[k] for k in range(3)], s, uv) for uv, f, s in boxes]))
    for p in parts:
        pg, pp = groups[p['parent']]
        piv = [pp[k] + p['pivot'][k] for k in range(3)]
        rot = euler(posed[p['name']]) if p['name'] in posed else p['rot']
        pg['children'].append(group(p['name'], piv, rot, [cube(p['name'], [piv[k] + b['from'][k] for k in range(3)], b['size'], (b['uv'][0], b['uv'][1] + 64), b.get('inflate', 0.0))
                                                            for b in p['boxes']]))
    animators = {}
    T = 4.0
    for n, (amp, ph) in {**SWAY, 'head': ((.8, 0, 0), .5), 'right_arm': ((1.0, 0, .6), .2)}.items():
        keys = []
        for s in range(9):
            a = [round(v * math.sin(2 * math.pi * s / 8 - ph), 3) for v in amp]
            keys.append({'channel': 'rotation', 'data_points': [{'x': str(a[0]), 'y': str(a[1]), 'z': str(a[2])}], 'uuid': uid(), 'time': s * T / 8,
                         'color': -1, 'interpolation': 'catmullrom'})
        animators[groups[n][0]['uuid']] = {'name': n, 'type': 'bone', 'keyframes': keys}
    model = {'meta': {'format_version': '4.10', 'model_format': 'free', 'box_uv': False}, 'name': model_name, 'model_identifier': model_name,
             'visible_box': [4, 4, 1], 'resolution': {'width': W, 'height': H}, 'elements': elements, 'outliner': outliner,
             'textures': [{'name': model_name + '.png', 'folder': '', 'namespace': '', 'id': '0', 'width': W * K, 'height': H * K, 'uv_width': W, 'uv_height': H,
                           'particle': False, 'render_mode': 'default', 'render_sides': 'double', 'visible': True, 'internal': True, 'saved': True,
                           'uuid': uid(), 'source': 'data:image/png;base64,' + base64.b64encode(open(tex, 'rb').read()).decode()}],
             'animations': [{'uuid': uid(), 'name': 'idle', 'loop': 'loop', 'override': False, 'length': T, 'snapping': 24, 'selected': False,
                             'animators': animators}]}
    json.dump(model, open(os.path.join(OUT, model_name + '.bbmodel'), 'w'), separators=(',', ':'))
    return len(elements), len(groups)


def parts(extras=True):
    global P
    P = tw.parts(UNITS + 64 * extras)
    SWAY.clear()
    hat(); crest(); hair(); clothes(); tails(); limbs(); sword()
    if extras:
        bloodflame()
    return P.s, P.parts


def main():
    ps, ls = parts(False)
    print('cubes, groups:', write_bb(skin().px, ps.px, ls, pose()), 'sheet used:', P.v + P.row, '/', UNITS)
    print('the stance, for the renderer (xRot, yRot, zRot):')
    for n, m in pose().items():
        print(f'  {n:14}', ', '.join(f'{v:.3f}f' for v in euler(m)))


if __name__ == '__main__':
    main()
