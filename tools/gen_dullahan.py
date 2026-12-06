"""Dullahan, Wild Hunt Heathcliff's mount, after his Limbus riding sprites (_ref/wildhunt/ride_big.jpg, reference only, all made
here): a hulking headless horse of black shaggy fur and smoke. A thick neck ending in a raw red stump, a ragged fringe hanging
from the belly, smoke tendrils streaming back off the mane and the tail, long legs with shaggy feathering over the hooves.

  models/entity/dullahan.bin       groups: body (pivot at its middle), tail, leg_fl/leg_fr/leg_hl/leg_hr (pivot at the shoulder or
                                   hip) each with a shin child (pivot at the knee or hock)
  textures/entity/dullahan.png     its palette
Model px, y up from the hooves, its front (the stump) toward -z; the rider sits at SEAT. About 1.5x a horse.
Run from the project folder: python tools/gen_dullahan.py   then python tools/dullahan_anims.py and tools/preview_dullahan.py
"""
import io
import math
import os
import struct
import sys

import numpy as np
from PIL import Image

sys.argv = [sys.argv[0], '--no-preview']
import gen_wildhunt_gear as W

G = W.G
HERE = os.path.dirname(os.path.abspath(__file__))
A = W.A
T = 64
V = 0.5
SEAT = (0.0, 38.5, 1.0)

FUR = [(0x08, 0x08, 0x0A), (0x12, 0x11, 0x13), (0x1E, 0x1A, 0x1A), (0x2C, 0x24, 0x22), (0x3E, 0x32, 0x2C), (0x52, 0x44, 0x3A)]
RED = [(0x3A, 0x04, 0x08), (0x70, 0x0C, 0x10), (0xA8, 0x18, 0x18), (0xD8, 0x3A, 0x2C)]
HOOF = [(0x0C, 0x0C, 0x0E), (0x1C, 0x1C, 0x20)]

AX, (X, Y, Z) = W.grid(-13, 13, 0, 54, -38, 34, V)
RNG = np.random.default_rng(1072)


def noise3(scale, seed):
    """Cheap smooth noise: a few random sine waves."""
    r = np.random.default_rng(seed)
    out = np.zeros(X.shape)
    for _ in range(6):
        k = r.normal(0, 1, 3)
        k = k / np.linalg.norm(k) / scale * r.uniform(0.7, 1.4)
        out += np.sin(X * k[0] + Y * k[1] + Z * k[2] + r.uniform(0, 6.3))
    return out / 6


SHAG = noise3(2.2, 5)
STRAND = np.sin(X * 2.3 + Z * 1.7 + np.sin(Y * 0.4) * 2) * 0.5 + np.sin(X * 5.1 - Z * 3.3) * 0.25


def fur_colour(extra=0.0):
    light = np.clip(0.5 - X * 0.02 + (Y - 27) * 0.012 - Z * 0.004 + STRAND * 0.22 + SHAG * 0.25 + extra, 0, 0.999)
    return W.pick(FUR, light)


def wisp(start, direction, length, r0, seed, droop=0.0):
    """A smoke tendril: a wandering tube from start along direction, tapering to nothing."""
    r = np.random.default_rng(seed)
    pts = [np.array(start, float)]
    d = np.array(direction, float)
    d /= np.linalg.norm(d)
    step = length / 7
    for i in range(7):
        d = d + r.normal(0, 0.25, 3) + np.array([0, -droop, 0])
        d /= np.linalg.norm(d)
        pts.append(pts[-1] + d * step)
    radii = [r0 * (1 - i / 7.5) for i in range(8)]
    m, _ = W.tube(X, Y, Z, [tuple(p) for p in pts], radii)
    return m


def body_parts():
    occ = np.zeros(X.shape, bool)
    # the barrel: a long shaggy ellipsoid, deeper at the chest
    cz = Z / 17.5
    ry = 8.2 + 1.2 * np.clip(-cz, 0, 1)
    e = (X / 7.6) ** 2 + ((Y - 28) / ry) ** 2 + cz ** 2
    occ |= e < 1 + SHAG * 0.18
    # the rump, rounded and higher
    occ |= (X / 7.4) ** 2 + ((Y - 29) / 8.0) ** 2 + ((Z - 13) / 7.5) ** 2 < 1 + SHAG * 0.15
    # the neck: thick, rising forward from the chest, cut off at the stump
    neck_a, neck_b = np.array([0, 31.5, -12.5]), np.array([0, 43.5, -28.0])
    nm, nt = W.tube(X, Y, Z, [tuple(neck_a), tuple(neck_b)], [6.4, 4.6])
    nd = (neck_b - neck_a) / np.linalg.norm(neck_b - neck_a)
    along = (X - neck_a[0]) * nd[0] + (Y - neck_a[1]) * nd[1] + (Z - neck_a[2]) * nd[2]
    L = np.linalg.norm(neck_b - neck_a)
    neck = nm & (along < L + SHAG * 0.6)
    occ |= neck
    stump = neck & (along > L - 1.2 + SHAG * 0.6)
    # the belly's ragged fringe: strands hanging down
    fringe = np.zeros(X.shape, bool)
    for i in range(38):
        fx, fz = RNG.uniform(-6.5, 6.5), RNG.uniform(-14, 14)
        top = 28 - 7.6 * math.sqrt(max(0, 1 - (fx / 7.6) ** 2 - (fz / 17.5) ** 2))
        ln = RNG.uniform(3, 7)
        m, _ = W.tube(X, Y, Z, [(fx, top + 1.5, fz), (fx + RNG.uniform(-0.8, 0.8), top - ln, fz + RNG.uniform(0, 1.6))], [1.1, 0.2])
        fringe |= m
    occ |= fringe
    # smoke tendrils off the mane (along the neck's top) and the back, streaming up and back
    wisps = np.zeros(X.shape, bool)
    for i in range(16):
        s = i / 15
        p = neck_a + (neck_b - neck_a) * (0.82 - s * 0.8) + np.array([RNG.uniform(-2, 2), 4.0, 0])
        wisps |= wisp(p, (RNG.uniform(-0.4, 0.4), 0.9, 1.0), RNG.uniform(6, 11), 1.5, 100 + i)
    for i in range(10):
        p = (RNG.uniform(-4, 4), 35.5, RNG.uniform(-8, 12))
        wisps |= wisp(p, (RNG.uniform(-0.6, 0.6), 0.7, 1.0), RNG.uniform(4, 8), 1.2, 200 + i)
    occ |= wisps
    col = fur_colour()
    col[wisps] = W.pick(FUR, np.clip(0.3 + STRAND * 0.2 + (Y - 34) * 0.02, 0, 0.999))[wisps]
    col[fringe] = fur_colour(-0.1)[fringe]
    # the stump: raw red flesh in the middle, darker at the rim, a ragged ring of fur round it
    rel = np.stack([X - neck_b[0], Y - neck_b[1], Z - neck_b[2]], -1)
    rr = np.linalg.norm(rel - (rel @ nd)[..., None] * nd, axis=-1)          # distance from the neck's axis
    flesh = W.pick(RED, np.clip(0.98 - rr / 5.0 + SHAG * 0.15, 0, 0.999))
    raw = stump & (rr < 3.7 + SHAG * 0.8)
    col[raw] = flesh[raw]
    return occ, col, (stump & (rr < 2.4))


def tail():
    m = np.zeros(X.shape, bool)
    base = (0, 32.5, 18.5)
    m |= W.tube(X, Y, Z, [base, (0, 30, 24), (0.5, 24, 28), (0, 17, 30)], [2.6, 2.4, 2.0, 1.2])[0]
    for i in range(9):
        m |= wisp((RNG.uniform(-1, 1), RNG.uniform(19, 30), RNG.uniform(23, 29)), (RNG.uniform(-0.5, 0.5), -0.5, 1.0), RNG.uniform(5, 9), 1.3, 300 + i)
    col = W.pick(FUR, np.clip(0.3 + STRAND * 0.25 + SHAG * 0.2, 0, 0.999))
    return m, col


LEGS = {  # name: (shoulder/hip, knee/hock, hoof)
    'leg_fl': ((-4.6, 25, -11.5), (-4.6, 12.5, -12.5), (-4.6, 1.5, -12.0)),
    'leg_fr': ((4.6, 25, -11.5), (4.6, 12.5, -12.5), (4.6, 1.5, -12.0)),
    'leg_hl': ((-4.6, 26, 12.5), (-4.6, 13.5, 15.5), (-4.6, 1.5, 13.0)),
    'leg_hr': ((4.6, 26, 12.5), (4.6, 13.5, 15.5), (4.6, 1.5, 13.0)),
}


def leg(top, knee, hoof, seed):
    up, _ = W.tube(X, Y, Z, [top, knee], [3.6, 2.2])
    up |= (((X - top[0]) / 3.6) ** 2 + ((Y - top[1]) / 4.5) ** 2 + ((Z - top[2]) / 4.0) ** 2) < 1 + SHAG * 0.2
    lo, _ = W.tube(X, Y, Z, [knee, (hoof[0], hoof[1] + 1, hoof[2])], [2.0, 1.5])
    # shaggy feathering over the hoof: a ragged flare of fur strands
    r = np.random.default_rng(seed)
    for i in range(9):
        a = i / 9 * math.pi * 2
        sx, sz = hoof[0] + math.cos(a) * 1.3, hoof[2] + math.sin(a) * 1.3
        lo |= W.tube(X, Y, Z, [(sx, hoof[1] + 5.5, sz), (sx + math.cos(a) * r.uniform(0.8, 1.8), hoof[1] - 0.6, sz + math.sin(a) * r.uniform(0.8, 1.8))], [1.0, 0.35])[0]
    hf = ((X - hoof[0]) ** 2 + (Z - hoof[2]) ** 2 < 1.9 ** 2) & (Y < hoof[1] + 0.2) & (Y > hoof[1] - 1.5)
    lo |= hf
    lo &= Y > 0
    cu, cl = fur_colour(), fur_colour(-0.05)
    cl[hf] = HOOF[0]
    return (up, cu), (lo, cl)


def write(path, groups):
    blob = io.BytesIO()
    blob.write(struct.pack('>iii', 0x44524D43, 1, len(groups)))
    for (name, parent, pivot), quads in groups:
        nb = name.encode()
        blob.write(struct.pack('>H', len(nb)) + nb)
        blob.write(struct.pack('>i6f', parent, *pivot, 0, 0, 0))
        blob.write(struct.pack('>i', len(quads)))
        for corners, key in quads:
            u, v = ((key % T) + 0.5) / T, ((key // T) + 0.5) / T
            flat = []
            for c in corners:
                flat += [float(c[0]), float(c[1]), float(c[2]), u, v]
            blob.write(struct.pack('>20f', *flat))
    open(path, 'wb').write(blob.getvalue())


def main():
    G.palette.clear()
    occ, col, _ = body_parts()
    groups = [(('body', -1, (0.0, 28.0, 0.0)), W.mesh_at(AX, V, occ, col))]
    tm, tc = tail()
    groups.append((('tail', 0, (0.0, 32.5, 18.5)), W.mesh_at(AX, V, tm & ~occ, tc)))
    for i, (name, (top, knee, hoof)) in enumerate(LEGS.items()):
        (um, uc), (lm, lc) = leg(top, knee, hoof, 400 + i)
        gi = len(groups)
        groups.append(((name, 0, tuple(float(v) for v in top)), W.mesh_at(AX, V, um, uc)))
        groups.append(((name.replace('leg', 'shin'), gi, tuple(float(v) for v in knee)), W.mesh_at(AX, V, lm & ~um, lc)))
    write(os.path.join(A, 'models', 'entity', 'dullahan.bin'), groups)
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), tuple(c) + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'dullahan.png'))
    print('groups', [(g[0][0], len(g[1])) for g in groups], 'palette', len(G.palette))


if __name__ == '__main__':
    main()
