"""Shared builders for the Wu and Si Adepts, on top of gen_you_adept.py's (read its header first).

  strip()      a flat band through any list of 3D points: scarves, tails, ribbons, a serpent round the waist
  cone()       a hat of wedge slats painted by one function of (r, angle), so arcs run on from slat to slat
  on_cone()    points and normals lying on that cone, for bands tied round the hat
  Plate        a shape drawn as polygons (blades, spear heads), cut out of thin plates
"""
import math
import numpy as np
from PIL import Image, ImageDraw
import gen_you_adept as ya
from gen_you_adept import INK, Rx, Ry, Rz, add, facing, euler, rad, tw   # noqa: F401
from gen_heathcliff import noise, hexc, mix                              # noqa: F401


def smooth(pts, k=2):
    """Catmull-Rom through the points, k steps between each two."""
    p = [np.array(q, float) for q in pts]
    p = [2 * p[0] - p[1]] + p + [2 * p[-1] - p[-2]]
    out = []
    for i in range(1, len(p) - 2):
        a, b, c, d = p[i - 1:i + 3]
        for j in range(k):
            t = j / k
            out.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return out + [p[-2]]


def strip(name, parent, pts, n, w, paint, lap=.5, thick=.24, sway=None, core=None):
    """Plates hung end to end through pts (the parent's frame), broad face looking along n (a vector or f(i, midpoint)).
    paint(t0, t1, w, i) makes each plate's painter; core = (width, depth, painter) adds a solid heart."""
    pts = [np.array(p, float) for p in pts]
    lens = [float(np.linalg.norm(b - a)) for a, b in zip(pts, pts[1:])]
    total, t, up, prev, at = sum(lens), 0.0, parent, np.eye(3), pts[0]
    for i, L in enumerate(lens):
        nv = n(i, (pts[i] + pts[i + 1]) / 2) if callable(n) else n
        R = facing(pts[i + 1] - pts[i], nv)
        lp = lap if i < len(lens) - 1 else 0
        H = math.ceil((L + lp) * 2) / 2
        th = thick + .016 * (i % 3)
        boxes = [((-w / 2, 0, -th / 2), (w, H, th), paint(t / total, (t + H) / total, w, i))]
        if core:
            boxes.append(((-core[0] / 2, 0, -core[1] / 2), (core[0], math.ceil(L * 2) / 2, core[1]), core[2]))
        nm = f'{name}_{i + 1}'
        add(nm, up, at, boxes, prev.T @ R)
        if sway:
            ya.SWAY[nm] = ((sway * (.4 + .3 * i), 0, sway * .5 * (i > 0)), i * .55 + len(name))
        up, prev, at, t = nm, R, (0, L, 0), t + L


def band_paint(half, col, ink=.5, nick=0.0, seed=0):
    """A strip's painter maker: half(t) is its half width in units, col(t, s, h, x, y) its colour inside the ink."""
    def make(t0, t1, w, i):
        def p(f, x, y, W, H):
            if f not in ('front', 'back'):
                return None
            s = ((x + .5) / W - .5) * w * (1 if f == 'front' else -1)
            t = t0 + (y + .5) / H * (t1 - t0)
            h = half(min(t, 1))
            if nick:
                h -= min(nick, h * .3) * (noise(int(t * 60), 1 if s < 0 else 2, seed) > .66)
            if abs(s) > h or t > 1.02:
                return None
            if abs(s) > h - ink:
                return INK
            return col(t, s, h, x, y)
        return p
    return make


def cone(prefix, parent, r0, r1, sl, n, off, fn, y=0.0, thick=.25, rag=0.0, seed=0, edge=None):
    """n wedge slats round the y axis from r0 to r1, falling sl radians; fn(r, th, face) paints; th 0 = front, + = his right."""
    for i in range(n):
        a = (i + off) / n * 2 * math.pi
        re = edge(a) if edge else r1
        w = math.ceil(2 * (re * math.tan(math.pi / n) + .2) * 2) / 2

        def p(f, x, yy, W, H, a=a, i=i, re=re, w=w):
            if f not in ('top', 'bottom'):
                return None
            s = ((x + .5) / W - .5) * w
            r = r0 + (yy + .5) / H * (re - r0)
            if abs(s) > r * math.tan(math.pi / n) + .15:
                return None
            if r > re - rag * noise(x // 2, i, seed) * (.5 + .5 * noise(x, i, seed + 1)):
                return None
            return fn(r, a - math.atan2(s, r), f)
        add(f'{prefix}_{i}', parent, (0, y, 0), [((-w / 2, 0, -re), (w, thick, re - r0), p)], Ry(a) @ Rx(sl))


def on_cone(r, th, sl, y=0.0, lift=.2):
    n = np.array((-math.sin(th) * math.sin(sl), -math.cos(sl), -math.cos(th) * math.sin(sl)))
    return np.array((-r * math.cos(sl) * math.sin(th), y + r * math.sin(sl), -r * math.cos(sl) * math.cos(th))) + n * lift, n


class Plate:
    """A drawing at the sheet's own texels. Given in units: u along the blade from its root, v across (+ = the edge side)."""

    def __init__(self, length, width, v0):
        self.L, self.W, self.v0 = length, width, v0
        self.im = Image.new('RGBA', (int(length * 2), int(width * 2)), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.im)

    def q(self, pts):
        return [(u * 2 - .5, (v - self.v0) * 2 - .5) for u, v in pts]

    def poly(self, pts, c):
        self.d.polygon(self.q(pts), fill=c + (255,), outline=c + (255,))
        return self

    def line(self, pts, c, w=1):
        self.d.line(self.q(pts), fill=c + (255,), width=w)
        return self

    def dot(self, u, v, c):
        x, y = self.q([(u, v)])[0]
        self.im.putpixel((max(0, min(self.im.width - 1, round(x))), max(0, min(self.im.height - 1, round(y)))), c + (255,))
        return self

    def tone(self, fn):
        """Recolours what is drawn: fn(u, v, colour) -> colour."""
        px = self.im.load()
        for x in range(self.im.width):
            for y in range(self.im.height):
                if px[x, y][3]:
                    px[x, y] = tuple(fn((x + .5) / 2, (y + .5) / 2 + self.v0, px[x, y][:3])) + (255,)
        return self

    def paint(self, only=None):
        """For a plate thin in x whose length runs from +z (root) to -z (tip)."""
        px, w, h = self.im.load(), self.im.width, self.im.height

        def p(f, x, y, W, H):
            if f not in ('left', 'right'):
                return None
            c = px[max(0, min(w - 1, W - 1 - int(ya.across(f, x, W) * W))), min(y, h - 1)]
            return c[:3] if c[3] and (only is None or only) else None
        return p

    def boxes(self, root, xs=(-.3, 0, .3), t=.2):
        """The drawing on parallel plates, so it has body from the side."""
        return [((x - t / 2, self.v0, root - self.L), (t, self.W, self.L), self.paint()) for x in xs]


def local(pts, base, deg, scale):
    """Picture pixels to units along (u) and across (v) an axis running deg below the picture's x axis from base."""
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return [(((x - base[0]) * c + (y - base[1]) * s) / scale, (-(x - base[0]) * s + (y - base[1]) * c) / scale) for x, y in pts]


def begin(units):
    ya.P = tw.parts(units)
    ya.SWAY.clear()
    return ya.P


def frame(d, x):
    """An arm's world turn: its length along d, its own x as near x as can be."""
    d = np.array(d, float) / np.linalg.norm(d)
    x = np.array(x, float) - d * (np.array(x, float) @ d)
    x /= np.linalg.norm(x)
    return np.stack([x, d, np.cross(x, d)], 1)


def along(d, y):
    """A weapon's world turn: its tip (-z) along d, its edge side (+y) as near y as can be."""
    d = np.array(d, float) / np.linalg.norm(d)
    y = np.array(y, float) - d * (np.array(y, float) @ d)
    y /= np.linalg.norm(y)
    return np.stack([np.cross(y, -d), y, -d], 1)
