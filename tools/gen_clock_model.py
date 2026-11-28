"""Backward Clock (D-09-104), after its LobCorp art (_ref/backwardclock, reference only, all made here): a mahogany clockwork box
with brass trim and handles; above, four Nixie tubes in front of a black slatted panel; below, brass plates with a linkage, a big
brass gear and a small one; a butterfly wind-up key on its right side.

  clock_body.bin        the box (its front toward -z), block px, standing on the floor (y 0)
  clock_tubes_lit.bin   the tubes' glass lit orange (drawn over the dark ones at full brightness when it's ready)
  clock_gear_big.bin / clock_gear_small.bin / clock_key.bin   the moving parts, each round its own axis at the origin
  textures/entity/backward_clock.png   their palette
Run from the project folder: python tools/gen_clock_model.py   Preview: run-tour/gifs/clock_preview.png
"""
import math
import os
import sys

import numpy as np
from PIL import Image

sys.argv = [sys.argv[0], '--no-preview']
import gen_scorched_gear as SG

G = SG.G
HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
T = 64
V = 0.25

WOOD = [(0x3E, 0x12, 0x0C), (0x5C, 0x1E, 0x14), (0x7A, 0x2C, 0x1C), (0x96, 0x3C, 0x24)]
BRASS = [(0x6E, 0x4E, 0x1C), (0x9C, 0x76, 0x30), (0xC8, 0xA0, 0x4C), (0xEC, 0xCE, 0x7A)]
BLACK, STRIPE = (0x16, 0x10, 0x0C), (0x52, 0x28, 0x12)
GLASS, GLASS_L, GLASS_D = (0xB4, 0xB4, 0xB8), (0xEA, 0xEA, 0xEE), (0x74, 0x74, 0x7A)
LIT, LIT_L = (0xFF, 0xA8, 0x38), (0xFF, 0xDC, 0x90)
TUBE_X = (-4.8, -1.6, 1.6, 4.8)


def grid(x0, x1, y0, y1, z0, z1):
    xs, ys, zs = (np.arange(a, b, V) + V / 2 for a, b in ((x0, x1), (y0, y1), (z0, z1)))
    X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
    return xs, ys, zs, X, Y, Z


def mesh(occ, col, xs, ys, zs):
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, xs[0] - V / 2, ys[0] - V / 2, zs[0] - V / 2
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    # mirrored left to right (seen from its front, -z: the plate on the left, the gears and the key on the right)
    return [([np.array([-c[0], c[1], c[2]]) for c in reversed(cs)], k) for cs, k in q]


def wood(X, Y, Z):
    """Mahogany: a grain running along x, darker at the edges."""
    g = np.sin(Y * 3.1 + np.sin(X * 0.7) * 1.5) * 0.5 + np.sin(X * 0.4 + Z) * 0.2
    idx = np.clip(((g + 1) / 2 * 3.2).astype(int), 0, 3)
    c = np.zeros(X.shape + (3,), np.uint8)
    for i, w in enumerate(WOOD):
        c[idx == i] = w
    return c


def body():
    xs, ys, zs, X, Y, Z = grid(-8, 8, 0, 14, -5, 5)
    occ = np.zeros(X.shape, bool)
    col = np.zeros(X.shape + (3,), np.uint8)

    def put(m, c):
        nonlocal occ
        occ |= m
        if isinstance(c, np.ndarray) and c.shape == col.shape:
            col[m] = c[m]
        else:
            col[m] = c

    W = wood(X, Y, Z)
    glass_mask = np.zeros(X.shape, bool)
    # the cabinet below, the frame above, the top rail
    put((np.abs(X) < 7) & (Y < 7) & (np.abs(Z) < 4), W)
    put((np.abs(X) > 6.3) & (np.abs(X) < 7.2) & (Y >= 7) & (Y < 12) & (np.abs(Z) < 3.6), W)
    put((np.abs(X) < 7.2) & (Y >= 12) & (Y < 12.8) & (np.abs(Z) < 3.6), W)
    # brass trim bands: along the cabinet's top edge and its foot, the frame's edge
    put((np.abs(X) < 7.25) & (Y >= 6.7) & (Y < 7.3) & (np.abs(Z) < 4.25), BRASS[2])
    put((np.abs(X) < 7.25) & (Y < 0.5) & (np.abs(Z) < 4.25), BRASS[1])
    put((np.abs(X) < 7.25) & (Y >= 12.6) & (Y < 13.0) & (np.abs(Z) < 3.8) & ((np.abs(Z) > 3.1) | (np.abs(X) > 6.6)), BRASS[2])
    put((np.abs(X) < 6.6) & (Y >= 12.6) & (Y < 12.9) & (np.abs(Z) <= 3.1), W)
    # the slatted black panel behind the tubes
    panel = (np.abs(X) < 6.4) & (Y >= 7) & (Y < 12) & (Z > 1.6) & (Z < 2.6)
    put(panel, BLACK)
    col[panel & (np.floor(Y / 0.75) % 2 == 0)] = STRIPE
    # the tubes: rounded glass with a nipple on top, a dark base each
    for tx in TUBE_X:
        e = ((X - tx) / 1.15) ** 2 + ((Z + 0.2) / 0.85) ** 2
        tube = (e < 1) & (Y >= 7.6) & (Y < 11.2)
        tube |= (((X - tx) / 0.4) ** 2 + ((Z + 0.2) / 0.4) ** 2 < 1) & (Y >= 11.2) & (Y < 11.9)
        tube &= ~(((X - tx) ** 2 / 1.15 ** 2 > 0.55) & (Y > 10.6))                      # shoulders rounded off
        glass_mask[:] |= tube
        base = (np.abs(X - tx) < 1.3) & (Y >= 7.3) & (Y < 7.6) & (np.abs(Z + 0.2) < 1.0)
        put(base, BRASS[1])
    # the handles on top: brass loops at the corners
    for hx in (-5.4, 0.0, 5.4):
        loop = (np.abs(np.hypot(X - hx, Y - 13.0) - 0.9) < 0.22) & (Y > 13.0) & (np.abs(Z - 0.6) < 0.3)
        put(loop, BRASS[2])
    # the front below: brass plates, a linkage, the gears' housings
    plate = (X > -6.5) & (X < 0.6) & (Y > 1.0) & (Y < 6.2) & (Z > -4.3) & (Z < -4.0)
    put(plate, BRASS[1])
    col[plate & ((np.abs(X + 6.5) < 0.3) | (np.abs(X - 0.6) < 0.3) | (np.abs(Y - 1.0) < 0.3) | (np.abs(Y - 6.2) < 0.3))] = BRASS[3]
    for (ax, ay, bx, by) in ((-5.6, 2.2, -2.6, 5.0), (-5.6, 5.0, -2.6, 2.2), (-2.6, 3.6, 0.0, 3.6)):
        u = np.clip(((X - ax) * (bx - ax) + (Y - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2), 0, 1)
        rod = (np.hypot(X - (ax + u * (bx - ax)), Y - (ay + u * (by - ay))) < 0.28) & (Z > -4.55) & (Z <= -4.3)
        put(rod, BLACK)
    for (px, py) in ((-5.6, 2.2), (-5.6, 5.0), (-2.6, 3.6)):
        pin = ((X - px) ** 2 + (Y - py) ** 2 < 0.45 ** 2) & (Z > -4.7) & (Z <= -4.3)
        put(pin, BRASS[3])
    housing = (np.hypot(X - 3.4, Y - 3.6) < 3.0) & (Z > -4.25) & (Z < -4.0)
    put(housing, BRASS[0])
    # the key's boss on the right side
    put((X >= 7) & (X < 7.8) & (np.hypot(Y - 5.0, Z) < 1.0), BRASS[2])
    return mesh(occ & ~glass_mask, col, xs, ys, zs)


def tubes(lit):
    """The four tubes' glass: grey and dark (resting, used), or lit orange (ready)."""
    xs, ys, zs, X, Y, Z = grid(-8, 8, 7, 12, -2, 1)
    occ = np.zeros(X.shape, bool)
    col = np.zeros(X.shape + (3,), np.uint8)
    for tx in TUBE_X:
        e = ((X - tx) / 1.15) ** 2 + ((Z + 0.2) / 0.85) ** 2
        tube = (e < 1) & (Y >= 7.6) & (Y < 11.2)
        tube |= (((X - tx) / 0.4) ** 2 + ((Z + 0.2) / 0.4) ** 2 < 1) & (Y >= 11.2) & (Y < 11.9)
        tube &= ~(((X - tx) ** 2 / 1.15 ** 2 > 0.55) & (Y > 10.6))
        occ |= tube
        col[tube] = LIT if lit else GLASS
        col[tube & ((X - tx) > 0.55)] = LIT_L if lit else GLASS_L
        if not lit:
            col[tube & ((X - tx) < -0.75)] = GLASS_D
    return mesh(occ, col, xs, ys, zs)


def tubes_lit():
    xs, ys, zs, X, Y, Z = grid(-8, 8, 7, 12, -2, 1)
    occ = np.zeros(X.shape, bool)
    col = np.zeros(X.shape + (3,), np.uint8)
    for tx in TUBE_X:
        e = ((X - tx) / 1.2) ** 2 + ((Z + 0.2) / 0.9) ** 2
        tube = (e < 1) & (Y >= 7.6) & (Y < 11.2) & ~(((X - tx) ** 2 / 1.2 ** 2 > 0.55) & (Y > 10.6))
        occ |= tube
        col[tube] = LIT
        col[tube & ((X - tx) > 0.55)] = LIT_L
    return mesh(occ, col, xs, ys, zs)


def gear(r, teeth, depth=0.5):
    """A brass gear round the origin in the x-y plane (facing -z), teeth on its rim, spokes and holes."""
    xs, ys, zs, X, Y, Z = grid(-r - 0.6, r + 0.6, -r - 0.6, r + 0.6, -depth / 2, depth / 2)
    a = np.arctan2(Y, X)
    d = np.hypot(X, Y)
    tooth = (np.cos(a * teeth) > 0.2) & (d < r + 0.5)
    occ = (d < r) | tooth
    holes = np.zeros(X.shape, bool)
    for k in range(4):
        ha = k * math.pi / 2 + math.pi / 4
        holes |= np.hypot(X - math.cos(ha) * r * 0.55, Y - math.sin(ha) * r * 0.55) < r * 0.22
    occ &= ~holes
    occ &= ~(d < 0.25)
    col = np.zeros(X.shape + (3,), np.uint8)
    col[:] = BRASS[2]
    col[d > r - 0.35] = BRASS[1]
    col[d < r * 0.25] = BRASS[3]
    col[(np.abs(d - r * 0.55) < 0.12)] = BRASS[0]
    return mesh(occ, col, xs, ys, zs)


def key():
    """The butterfly wind-up key, round its axis (x) at the origin: a shaft out along +x, then a flat bow facing the front, a
    bowtie of two lobes above and below the shaft (as it turns, it turns face-on and edge-on)."""
    xs, ys, zs, X, Y, Z = grid(0, 4.4, -3.0, 3.0, -1.2, 1.2)
    shaft = (np.hypot(Y, Z) < 0.45) & (X < 2.4)
    collar = (np.hypot(Y, Z) < 0.75) & (X >= 1.8) & (X < 2.4)
    ay = np.abs(Y)
    half = 0.45 + np.clip(ay - 0.6, 0, 9) * 0.35                       # wider toward the ends: a bowtie
    bow = (np.abs(Z) < 0.28) & (ay < 2.7) & (np.abs(X - 3.2) < half)
    hole = (np.abs(Z) < 0.3) & (np.abs(ay - 1.8) < 0.45) & (np.abs(X - 3.2) < 0.3)
    occ = shaft | collar | (bow & ~hole)
    col = np.zeros(X.shape + (3,), np.uint8)
    col[:] = BRASS[2]
    col[shaft] = BRASS[1]
    col[bow & ((ay > 2.4) | (np.abs(X - 3.2) > half - 0.3))] = BRASS[3]
    return mesh(occ, col, xs, ys, zs)


def main():
    G.palette.clear()
    parts = {'clock_body': body(), 'clock_tubes': tubes(False), 'clock_tubes_lit': tubes(True), 'clock_gear_big': gear(2.6, 12), 'clock_gear_small': gear(1.2, 8), 'clock_key': key()}
    for name, q in parts.items():
        SG.write(os.path.join(A, 'models', 'entity', name + '.bin'), q)
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), tuple(c) + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'backward_clock.png'))
    print({k: len(v) for k, v in parts.items()}, 'palette', len(G.palette))
    # preview: assembled (gears at their places, the key on the right)
    def moved(qs, off):
        return [([c + np.array(off) for c in cs], k) for cs, k in qs]
    full = parts['clock_body'] + moved(parts['clock_gear_big'], (-3.4, 3.6, -4.6)) + moved(parts['clock_gear_small'], (-6.0, 1.3, -4.6)) + moved(parts['clock_key'], (-7.6, 5.0, 0))
    lit = full + parts['clock_tubes_lit']
    full = full + parts['clock_tubes']
    sheet = Image.new('RGB', (1440, 420), (60, 60, 70))
    ctr = np.array([0, 6.5, 0])
    for k, (qs, yaw, pitch) in enumerate(((full, 180, 5), (full, 220, 20), (lit, 180, 5), (full, 270, 5))):
        sheet.paste(G.render([([c - ctr for c in cs], key_) for cs, key_ in qs], yaw, pitch, scale=18.0), (360 * k, 0))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'clock_preview.png'))


if __name__ == '__main__':
    main()
