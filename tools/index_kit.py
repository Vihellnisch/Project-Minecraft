"""What the Index wears, shared by gen_yan.py and gen_index_followers.py (built on adept_kit.py, read gen_you_adept.py's header first):
the black suit on slim jointed limbs, the white cloak with its gold collar and brooch, locks of hair, chains, padlock plates.

  cloak()   panels hung round a profile of ellipses; colour is one function of (angle, height), so folds and ink run on across panels
  lock()    a pointed lock of hair through any points
  links()   a chain of real links through any points
"""
import math
import numpy as np
import gen_you_adept as ya
from adept_kit import INK, Rx, Ry, Rz, add, band_paint, facing, hexc, mix, noise, smooth, strip, tw   # noqa: F401
from gen_you_adept import across, flat, Sheet   # noqa: F401

B0, B1, B2, B3, B4 = hexc(0x0E0D10), hexc(0x17161A), hexc(0x222126), hexc(0x34333A), hexc(0x55535C)      # the suit
W0, W1, W2, W3, W4 = hexc(0xF3F2F1), hexc(0xDFDEDF), hexc(0xBFBEC2), hexc(0x92919A), hexc(0x5E5D67)      # the cloak
A0, A1, A2, A3, A4 = hexc(0x2E2412), hexc(0x5C4A22), hexc(0x94793A), hexc(0xCDB468), hexc(0xF6EBB4)      # its gold
T0, T1, T2, T3 = hexc(0x0A3C58), hexc(0x127EA8), hexc(0x2FC4E6), hexc(0xB8F6FF)                          # what glows


# ------------------------------------------------------------------------------------------------ painters
def gold(seed=0):
    """Polished gold: hard bands of light and dark across the face, ink at the rims."""
    def p(f, x, y, W, H):
        if f == 'bottom':
            return A0
        if f == 'top':
            return A4 if (x + y) % 5 else A3
        k = (x * 2 + y + seed + {'front': 0, 'left': 3, 'back': 1, 'right': 6}[f]) % 11
        if H > 2 and y == H - 1:
            return A0
        return A4 if k < 2 else A3 if k < 5 else A1 if k in (7, 8) else A2
    return p


def slotted(seed=0):
    """The collar's band: gold with long dark slots."""
    def p(f, x, y, W, H):
        if f in ('top', 'bottom'):
            return A3 if f == 'top' else A0
        if f in ('front', 'back') and H > 2 and 0 < y < H - 1 and 1 <= x < W - 1:
            return A0 if x > 1 else A1
        return A4 if y == 0 and x % 4 != 3 else A2 if y == H - 1 else A3
    return p


def black(seed, lit=.16):
    """Black wool: a few long creases, an edge light down one side."""
    def p(f, x, y, W, H):
        if f == 'bottom':
            return INK
        if f == 'top':
            return B2
        n = noise(x + {'front': 0, 'left': 7, 'back': 13, 'right': 19}[f], y // 7, seed)
        if x == 0 and W > 3:
            return INK
        return B3 if n < lit * .5 or (x == 1 and n > .6) else B2 if n < lit * 2.2 else B1 if n < .9 else B0
    return p


def white_cloth(seed, inked=0.0):
    """(angle, height 0..1, inside) -> colour: broad soft strokes of grey down white; inked: how far black has climbed from the hem."""
    def c(th, t, inside, x=0, y=0):
        v = tw.vnoise(th * 8 + 90, t * .9 + 3, seed, 1.0)
        w = tw.vnoise(th * 17 + 60, t * 1.6 + 7, seed + 1, 1.0)
        if inked:
            k = (t - (1 - inked)) / inked + .75 * (tw.vnoise(th * 9 + 40, t * 10 + 5, seed + 2, 1.0) - .5) + .35 * (tw.vnoise(th * 23 + 40, t * 5 + 5, seed + 3, 1.0) - .5)
            if k > .30:
                n = tw.vnoise(th * 14 + 70, t * 16 + 9, seed + 4, 1.0)
                if k < .75 and n > .66:
                    return W2 if n > .75 else W4
                return B3 if n > .62 else B2 if n > .5 else B0
            if k > .16:
                return W4 if w > .45 else W3
        if inside:
            return W4 if v > .55 else W3 if v > .3 else hexc(0x74737C)
        if abs(v - .5) < .018:
            return W3
        return W2 if v > .70 or w > .84 else W1 if v > .52 or w > .72 else W0
    return c


# ------------------------------------------------------------------------------------------------ builders
def cloak(name, parent, prof, n, col, lap=.45, sway=.5, hem=.06, seed=0, lift=.13, k=1, edge=INK):
    """n panels round the y axis. prof: levels of (y, rx, rz, cz, gap), gap = half the opening in front, in radians."""
    lv = [np.array(p, float) for p in prof]
    if k > 1:
        lv = smooth(lv, k)

    def at(l, u):
        y, rx, rz, cz, g = l
        a = g + (2 * math.pi - 2 * g) * u
        return np.array((-rx * math.sin(a), y, cz - rz * math.cos(a)))
    for i in range(n):
        u, e = (i + .5) / n, .5 / n
        pts = [at(l, u) for l in lv]
        side = [at(l, u - e) - at(l, u + e) for l in lv]                       # toward his left, as a plate's own x is
        nor = []
        for j in range(len(pts) - 1):
            v = np.cross(pts[j + 1] - pts[j], (side[j] + side[j + 1]) / 2)
            v = v / np.linalg.norm(v)
            out = (pts[j] + pts[j + 1]) / 2 * np.array((1, 0, 1))
            nor.append(v if v @ (out + np.array((0, -2, 0))) > 0 else -v)
        off = lift * (i % 2)
        pts = [p + nor[min(j, len(nor) - 1)] * off for j, p in enumerate(pts)]
        lens = np.array([0] + [np.linalg.norm(b - a) for a, b in zip(pts, pts[1:])]).cumsum()
        ts, hs = lens / lens[-1], [np.linalg.norm(s) / 2 for s in side]
        w = math.ceil((max(hs) + lap) * 4) / 2
        gaps = [l[4] for l in lv]
        first, last = i == 0 and lv[-1][4] > .02, i == n - 1 and lv[-1][4] > .02

        def make(t0, t1, w, _, i=i, u=u, e=e, ts=ts, hs=hs, gaps=gaps, first=first, last=last):
            def p(f, x, y, W, H):
                if f not in ('front', 'back'):
                    return None
                s = ((x + .5) / W - .5) * w * (1 if f == 'front' else -1)
                t = t0 + (y + .5) / H * (t1 - t0)
                h = float(np.interp(t, ts, hs))
                hl, hr = h + (0 if first else lap), h + (0 if last else lap)          # s > 0 is toward the first panel
                if s > hl or -s > hr or t > 1.01:
                    return None
                uu = u - s / h * e
                cut = hem * (.35 * noise(int(uu * 40), 3, seed) + .65 * noise(int(uu * 150), 4, seed))
                if t > 1 - cut:
                    return None
                if (first and s > hl - .55 or last and -s > hr - .55) and np.interp(t, ts, gaps) > .06 or t > 1 - cut - .5 / lens[-1]:
                    return edge
                return col(uu * 2 * math.pi, t, f == 'back', x, y)
            return p
        strip(f'{name}_{i}', parent, pts, lambda j, m, nor=nor: nor[j], w, make, lap=.5, thick=.24, sway=sway)

    def place(u, l):
        """A point on the cloth and the way it faces: u round it (0..1), l its level (fractional)."""
        lerp = lambda q: lv[min(int(q), len(lv) - 2)] * (1 - q + min(int(q), len(lv) - 2)) + lv[min(int(q), len(lv) - 2) + 1] * (q - min(int(q), len(lv) - 2))
        a, d, e = at(lerp(l), u), at(lerp(l + .1), u) - at(lerp(l - .1), u), at(lerp(l), u - .01) - at(lerp(l), u + .01)
        v = np.cross(d, e)
        v /= np.linalg.norm(v)
        v = v if v @ (a * np.array((1, 0, 1))) > 0 else -v
        return a + v * .5, v
    return place


def lock(name, parent, pts, n, w, seed, c=(W0, W1, W2, W3), streak=0.0, tip=1.4, root=.7, sway=None, k=2, line=None, thick=.3):
    """A lock of hair: full in the middle, drawn to a point; streak: the share of it that is black, down its middle."""
    line = line or c[3]

    def half(t):
        return max(0.0, w / 2 * min(1, root + t * 1.6) * (1 if t < .5 else 1 - ((t - .5) / .5) ** tip * .96))

    def col(t, s, h, x, y):
        if streak and abs(s) < h * streak and .06 < t < .9:
            return B1 if noise(x, int(t * 20), seed) > .2 else B3
        v = tw.vnoise(s * 2.6 + 30, t * 2.2 + 5, seed, 1.0)
        return c[2] if v > .72 or s < -h * .62 else c[1] if v > .5 else c[0]
    paint = band_paint(half, lambda t, s, h, x, y: line if abs(s) > h - .5 and h > .9 and (s < 0 or t > .8) else col(t, s, h, x, y), ink=0.0)
    strip(name, parent, smooth(pts, k) if k > 1 else pts, n, w, paint, lap=.45, thick=thick, sway=sway)


def tube(name, parent, a, b, w, d, paint, n=(0, 0, -1)):
    """A solid bar from a to b (parent frame)."""
    a, b = np.array(a, float), np.array(b, float)
    L = float(np.linalg.norm(b - a))
    add(name, parent, a, [((-w / 2, 0, -d / 2), (w, L, d), paint)], facing(b - a, n))


def links(name, parent, pts, n=(0, 0, -1), size=1.0, paint=None):
    """A chain: links laid end to end through pts, every other one turned on edge."""
    pts = [np.array(p, float) for p in pts]
    seg = [float(np.linalg.norm(b - a)) for a, b in zip(pts, pts[1:])]
    at = np.array([0] + seg).cumsum()
    m = max(1, round(at[-1] / (1.35 * size)))
    P = lambda s: np.array([np.interp(s, at, [p[k] for p in pts]) for k in range(3)])

    def ring_(f, x, y, W, H):
        if f in ('front', 'back') and W >= 3 and H >= 4 and 0 < x < W - 1 and 1 < y < H - 2:
            return None
        return A0 if f == 'bottom' or y == H - 1 else A4 if (x + y) % 5 == 1 else A3 if (x + y) % 2 else A2
    for i in range(m):
        a, b = P(at[-1] * i / m), P(at[-1] * (i + 1) / m)
        d = b - a
        L = float(np.linalg.norm(d)) + .35 * size
        nn = np.array(n(a) if callable(n) else n, float)
        R = facing(d, nn)
        if i % 2:
            add(f'{name}_{i}', parent, a, [((-.25 * size, -.1, -.25 * size), (.5 * size, L, .5 * size), paint or (lambda f, x, y, W, H: A1 if f in ('bottom', 'back') else A2 if y % 3 else A3))], R)
        else:
            add(f'{name}_{i}', parent, a, [((-.75 * size, -.1, -.25 * size), (1.5 * size, L, .5 * size), paint or ring_)], R)


def coin(name, parent, at, n, r=1.0, seed=0, up=(0, 1, 0)):
    """A round gold plate with a sign on it: the brooch, the seals on the hem."""
    k = int(r * 4)

    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return A1
        dx, dy = (x + .5) / W * 2 - 1, (y + .5) / H * 2 - 1
        if abs(dx) + abs(dy) > 2 - 2.5 / W:
            return None                                                 # the corners off
        if x in (0, W - 1) or y in (0, H - 1) or W > 4 and abs(dx) + abs(dy) > 2 - 5.5 / W:
            return A4 if dx + dy < -.4 else A3 if dx + dy < .7 else A1
        return A0 if W < 5 or max(abs(dx), abs(dy)) > 2.2 / W else A4 if x + y < W else A2
    add(name, parent, at, [((-r, -r, -.25), (2 * r, 2 * r, .5), p)], facing(up, n))
    return k


def collar(parent, y=.2, rx=4.7, rz=4.5, tilt=.16, h=1.3, brooch=True, n=12, name='collar'):
    """The gold band, dipping in front, its brooch at his right."""
    add(name, parent, (0, y, 0), [], (tilt, 0, 0))
    for i in range(n):
        a = (i + .5) / n * 2 * math.pi
        p = np.array((-rx * math.sin(a), 0, -rz * math.cos(a)))
        q = lambda t: np.array((-rx * math.sin(t), 0, -rz * math.cos(t)))
        w = math.ceil(np.linalg.norm(q(a - math.pi / n) - q(a + math.pi / n)) * 2 + .2) / 2 + .02 * (i % 2)
        nr = np.array((-math.sin(a) / rx, 0, -math.cos(a) / rz))
        add(f'{name}_{i}', name, p, [((-w / 2, -h / 2, -.28), (w, h, .56), slotted(i))], facing((0, 1, 0), nr))
    if brooch:
        coin('brooch', name, (-2.9, 2.1, -5.2), (-.3, -.12, -1), 1.5, 3)


# ------------------------------------------------------------------------------------------------ the suit
def suit_body(glow=False):
    """The skin's body: shirt and tie in a V, or threads of light where the ribs should be."""
    def body(f, x, y, W, H):
        if f != 'front':
            return B1 if noise(x, y // 5, 40) > .3 else B0
        d = abs(x + .5 - W / 2)
        if d < 4.2 - y * .42:
            if glow:
                return T3 if noise(x, y // 2, 4) > .78 else T2 if (x + y // 4) % 3 == 0 else T1 if noise(x, y // 3, 5) > .4 else T0
            return B3 if d < 1 else W1 if d < 3.2 - y * .3 else W3
        return B1
    return body


def jacket(glow=False, seed=60, open_=False):
    """The jacket over the body: lapels, gold buttons, pocket flaps, a watch chain, short tails."""
    j = black(seed)

    def front(f, x, y, W, H):
        if f != 'front':
            return j(f, x, y, W, H)
        u, v = (x + .5) / 2 - W / 4, (y + .5) / 2
        V = 2.35 - v * .40
        if abs(u) < V and v < 5.6:
            return None
        if abs(abs(u) - V) < .3 and v < 5.6:
            return B4                                                  # the lapel's edge
        if abs(abs(u) - V - 1.7 + v * .12) < .26 and v < 4.2:
            return INK
        if V <= abs(u) < V + 1.5 and v < 4.4:
            return B2
        if abs(u + .15) < .26 and v >= 5.4:
            return INK
        if abs(u - .75) < .3 and int(v * 2) in (12, 13, 17, 18):
            return A4 if int(v * 2) in (12, 17) else A2
        if 7.6 < v < 8.6 and 1.6 < abs(u) < 3.9:
            return B4 if v < 8.0 else INK if v > 8.3 else B2
        return j(f, x, y, W, H)
    add('jacket', 'body', (0, 0, 0), [((-4.25, .1, -2.35), (8.5, 10.4, 4.7), front)])
    for s in (-1, 1):                                                   # the tails, cut away in front
        add(f'tail_{"r" if s < 0 else "l"}', 'body', (s * 2.2, 10.0, 0), [((-2.15, 0, -2.45), (4.3, 3.0, 4.9), lambda f, x, y, W, H, s=s: None if f == 'front' and ((x + .5) / W - .5) * -s > .5 - (y / H) * .45 or f in ('top', 'bottom') else INK if y == H - 1 else j(f, x, y, W, H))], (0, 0, -s * .06))
    if not glow:
        strip('watch', 'body', [(.9, 6.6, -2.75), (1.6, 8.0, -3.0), (2.7, 8.5, -3.0), (3.7, 7.7, -2.8)], (0, 0, -1), .5, lambda t0, t1, w, i: gold(i), lap=.2, thick=.3)


def limbs(seed=70, cuffs=True, gloves=B2, thin=0.0, toes=True):
    """Slim jointed arms and legs: sleeve, forearm, cuff, glove with fingers; trouser leg, shin, shoe with a gold toe cap."""
    j = black(seed)
    glove = lambda f, x, y, W, H: INK if f == 'bottom' or y == H - 1 else B3 if noise(x, y, seed) > .8 else gloves
    for side, sx in (('right', -1), ('left', 1)):
        arm, leg, s = side + '_arm', side + '_leg', side[0]
        cx, w = sx * 1.0, 3.2 - thin
        add(f'{s}_upper', arm, (0, 0, 0), [((cx - w / 2 + .3 * (sx < 0), -.3, -w / 2 + .1), (w - .3, 1.5, w - .2), black(seed + 1)), ((cx - w / 2, .9, -w / 2), (w, 3.9, w), j)])
        fore = f'{side}_forearm'

        def sleeve(f, x, y, W, H, sx=sx):
            if f == ('left' if sx > 0 else 'right') and x in (2, 3) and y > H - 7 and y % 2 == 0:
                return A4 if x == 2 else A2
            return j(f, x, y, W, H)
        fw = w - .3
        bx = [((-fw / 2, -.4, -fw / 2), (fw, 4.0, fw), sleeve)]
        if cuffs:
            bx.append(((-fw / 2 + .1, 3.5, -fw / 2 + .1), (fw - .2, .8, fw - .2), lambda f, x, y, W, H: W1 if x % 4 else W2))
        add(fore, arm, (cx, 4.5, 0), bx)
        add(f'{s}_hand', fore, (0, 4.1, 0), [((-1.05, 0, -1.3), (2.1, 2.1, 2.6), glove)])
        fx = -1.15 * sx                                                 # the fingers lie across the palm's inner side
        for i in range(4):
            add(f'{s}_finger_{i}', f'{s}_hand', (fx * -1 * -1, .25 + i * .5, 0), [((-.36, -.22, -1.4), (.72, .46, 2.6), lambda f, x, y, W, H: B4 if y == 0 and x % 5 == 1 else B2 if y == 0 else INK)])
        add(f'{s}_thigh', leg, (0, 0, 0), [((-1.7, -.2, -1.75), (3.4, 6.4, 3.5), j)])
        shin = f'{side}_shin'

        def cr(f, x, y, W, H):
            return B4 if f == 'front' and x == W // 2 and y % 9 != 8 else j(f, x, y, W, H)
        add(shin, leg, (0, 6.0, 0), [((-1.6, 0, -1.65), (3.2, 4.7, 3.3), cr), ((-1.75, 3.2, -1.8), (3.5, 1.7, 3.6), cr)])
        cap = lambda f, x, y, W, H: A0 if f == 'bottom' else (A4 if f == 'top' and y == 0 or y == 0 else A2 if (x + y) % 3 else A3)
        shoe = lambda f, x, y, W, H: INK if f == 'bottom' or y == H - 1 else B3 if f == 'top' and x % 4 == 1 else B1
        add(f'{side}_foot', shin, (0, 4.6, 0), [((-1.45, 0, -1.7), (2.9, 1.4, 3.4), shoe), ((-1.4, .4, -3.0), (2.8, .98, 1.5), shoe), ((-1.45, .3, -3.9), (2.9, 1.1, 1.0), cap if toes else shoe)])


def skin_of(face, pal, side, glow=False):
    """Head and body of the 64 x 64 skin; limbs stay see-through. side(f, x, y) paints the head's other faces."""
    s = Sheet(64)
    s.box(0, 0, 8, 8, 8, lambda f, x, y, W, H: pal[face[y][x]] if f == 'front' else side(f, x, y, W, H))
    s.box(16, 16, 8, 12, 4, suit_body(glow))
    return s


def padlock(pts_box, seed=0):
    """A gold plate with a keyhole whose slot has cross teeth."""
    def p(f, x, y, W, H):
        if f not in ('front', 'back'):
            return A1
        u, v = (x + .5) / W * 2 - 1, (y + .5) / H * 2 - 1
        lim = pts_box(v)
        if abs(u) > lim:
            return None
        if abs(u) > lim - 2.0 / W or abs(v) > 1 - 1.6 / H:
            return A1 if u + v < 0 else A0
        k = abs(x + .5 - W // 2) if W % 2 else abs(x + .5 - W / 2)
        if -.45 < v < .6 and k < .6 or k < 1.6 and abs(v - .3) * H / 2 < .55:
            return INK
        return A4 if u + v < -.35 else A3 if noise((x + y) // 3, (x - y) // 5, seed) > .3 else A2
    return p
