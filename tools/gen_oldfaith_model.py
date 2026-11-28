"""Old Faith and Promise (T-09-97), after its LobCorp art (_ref/oldfaith, reference only, all made here): a marble orb hanging from
the ceiling on three ropes, two jigsaw-piece lizards of blue and gold marble wrapped round it (one over the top, one upside down
under it, both heads to the right, a rhombus eye each, their tails curling off to the left).

  oldfaith.bin / oldfaith_glow.bin   idle: blue and gold marble; the glow copy is its eyes and the orb's sparkles
  oldfaith_gold.bin                  success: all of it turned gold (drawn at full brightness)
  oldfaith_black.bin                 failure: all of it pitch black
  textures/entity/oldfaith.png       their palette
Block px: the block's own space, x/z -8..8 round its middle, y 0 at its floor; the ropes run up to y 16 (the ceiling above it).
Run from the project folder: python tools/gen_oldfaith_model.py   Preview: run-tour/gifs/oldfaith_preview.png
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
XS = np.arange(-8, 8, V) + V / 2
YS = np.arange(-1, 16, V) + V / 2
ZS = np.arange(-5, 5, V) + V / 2
X, Y, Z = np.meshgrid(XS, YS, ZS, indexing='ij')

BLUE = [(0x1A, 0x3E, 0x86), (0x2B, 0x63, 0xC4), (0x4E, 0x95, 0xE8), (0x9F, 0xD3, 0xFF)]
GOLD = [(0x8A, 0x5A, 0x16), (0xC8, 0x8E, 0x2A), (0xE8, 0xBA, 0x4A), (0xFF, 0xE8, 0x9A)]
EYE, PUPIL = (0xF4, 0xE0, 0x4D), (0x10, 0x10, 0x14)
ROPE, ROPE_L = (0x24, 0x1E, 0x1A), (0x3C, 0x32, 0x2A)
ORB_C = (0, 6.6, 0)
ORB_R = 4.4


def shade(pal, v):
    return pal[int(np.clip(v, 0, 0.999) * len(pal))]


def tube_along(pts, radii):
    """Cells within a varying radius of a polyline; returns (mask, t along it 0..1, index of the nearest point)."""
    best = np.full(X.shape, 1e9)
    tt = np.zeros(X.shape)
    for i in range(len(pts) - 1):
        a, b = np.array(pts[i]), np.array(pts[i + 1])
        ab = b - a
        L2 = float(ab @ ab)
        rel = np.stack([X - a[0], Y - a[1], Z - a[2]], -1)
        u = np.clip((rel @ ab) / L2, 0, 1)
        d = np.linalg.norm(rel - u[..., None] * ab, axis=-1)
        r = radii[i] + (radii[i + 1] - radii[i]) * u
        k = d / r
        m = k < best
        best[m] = k[m]
        tt[m] = ((i + u) / (len(pts) - 1))[m]
    return best < 1, tt, best


def arc(cx, cy, r, a0, a1, n, z=0.0):
    return [(cx + r * math.cos(a), cy + r * math.sin(a), z) for a in np.linspace(a0, a1, n)]


def build():
    occ = np.zeros(X.shape, bool)
    col = np.zeros(X.shape + (3,), np.uint8)
    glow = np.zeros(X.shape, bool)
    kind = np.zeros(X.shape, np.int8)       # 1 orb, 2 lizard, 3 eye, 4 rope

    # ---- the orb: glassy marble, a swirl of deep blue and gold light, sparkles
    d = np.sqrt((X - ORB_C[0]) ** 2 + (Y - ORB_C[1]) ** 2 + (Z - ORB_C[2]) ** 2)
    orb = d < ORB_R
    # dark glass: deep navy at the rim, a soft yellow-white glow swirling inside, light-blue streaks
    rr = d / ORB_R
    sw = np.sin(X * 0.8 + np.sin(Y * 0.6) * 2.0 + Z * 0.3)
    ocol = np.zeros(X.shape + (3,), np.uint8)
    ocol[:] = (0x10, 0x22, 0x50)
    # painted on its skin as seen through the glass: a glow in its heart, light-blue swirls round it, navy at the rim
    pr = np.sqrt((X + 0.5) ** 2 + (Y - 6.2) ** 2)
    ocol[sw > 0.5] = (0x3C, 0x78, 0xC8)
    ocol[(pr < 3.4) & (sw > -0.2)] = (0x8C, 0xC4, 0xF0)
    ocol[pr < 2.6] = (0xE8, 0xD8, 0x9A)
    ocol[(pr < 1.7) | ((pr < 2.6) & (sw > 0.4))] = (0xFF, 0xF4, 0xC8)
    ocol[((np.abs(X) > 3.9) | (np.abs(Y - 6.6) > 3.9)) & (pr > 3.4)] = (0x0C, 0x18, 0x3C)
    ocol[((X - 1.6) ** 2 + (Y - 9.0) ** 2 < 1.1)] = (0xF4, 0xFA, 0xFF)                      # the highlight
    heart = orb & (pr < 3.4) & (Z < 0)                                                        # its glowing heart, at the front
    rng = np.random.default_rng(97)
    spark = orb & (d > ORB_R - 0.6) & (rng.random(X.shape) < 0.02)
    ocol[spark] = (0xFF, 0xFF, 0xF0)
    occ |= orb
    col[orb] = ocol[orb]
    kind[orb] = 1
    glow |= spark | heart

    # ---- the lizards: jigsaw bodies round the orb, in the front plane
    top = arc(ORB_C[0], ORB_C[1], ORB_R + 0.9, math.radians(168), math.radians(28), 18, -0.6)   # over the top, left to right
    bot = arc(ORB_C[0], ORB_C[1], ORB_R + 0.9, math.radians(192), math.radians(328), 18, -0.6)  # under the bottom, left to right
    for body, head_up in ((top, True), (bot, False)):
        radii = [0.85 + 0.3 * math.sin(math.pi * min(1, i / (len(body) - 1) * 1.1)) for i in range(len(body))]
        m, tt, _ = tube_along(body, radii)
        m &= ~orb
        # four puzzle pieces, alternating blue and gold, a dark seam between them, knobs at the seams
        piece = np.clip((tt * 4).astype(int), 0, 3)
        seam = np.abs((tt * 4) - np.round(tt * 4)) < 0.035
        lit = np.clip(0.55 + (Y - ORB_C[1]) * 0.05 - Z * 0.06 + np.sin(X * 2.1 + Y * 1.7) * 0.12, 0, 1)
        c = np.zeros(X.shape + (3,), np.uint8)
        for p in range(4):
            pal = BLUE if p % 2 == 0 else GOLD
            sel = m & (piece == p)
            for k in range(4):
                c[sel & (np.clip((lit * 4).astype(int), 0, 3) == k)] = pal[k]
        c[m & seam] = (0x14, 0x1A, 0x2A)
        knobs = np.zeros(X.shape, bool)
        for s in (0.25, 0.5, 0.75):
            i = int(s * (len(body) - 1))
            px, py, pz = body[i]
            nx, ny = px - ORB_C[0], py - ORB_C[1]
            nl = math.hypot(nx, ny)
            kx, ky = px + nx / nl * 1.15, py + ny / nl * 1.15                     # a knob sticking out on the outer edge
            knobs |= (X - kx) ** 2 + (Y - ky) ** 2 + (Z - pz) ** 2 < 0.42 ** 2
        c[knobs] = (0x14, 0x1A, 0x2A)
        occ |= m | knobs
        col[m | knobs] = c[m | knobs]
        kind[m | knobs] = 2
        # the head at the right end: a wedge with a rhombus eye looking out
        hx, hy, hz = body[-1]
        dx, dy = body[-1][0] - body[-2][0], body[-1][1] - body[-2][1]
        dl = math.hypot(dx, dy)
        dx, dy = dx / dl, dy / dl
        u = (X - hx) * dx + (Y - hy) * dy                                         # along the snout
        w = -(X - hx) * dy + (Y - hy) * dx                                        # across
        head = (u > -0.6) & (u < 2.4) & (np.abs(w) < 1.15 - np.clip(u - 0.6, 0, 9) * 0.35) & (np.abs(Z - hz) < 0.95 - np.clip(u - 0.8, 0, 9) * 0.2)
        head &= ~orb
        hc = np.zeros(X.shape + (3,), np.uint8)
        hc[:] = GOLD[2] if head_up else BLUE[2]
        occ |= head
        col[head] = hc[head]
        kind[head] = 2
        ex, ey = hx + dx * 0.7 - dy * (0.35 if head_up else -0.35), hy + dy * 0.7 + dx * (0.35 if head_up else -0.35)
        eye = head & (np.abs(X - ex) + np.abs(Y - ey) < 0.6) & (Z < hz - 0.3)
        pupil = eye & (np.abs(X - ex) < 0.12)
        col[eye] = EYE
        col[pupil] = PUPIL
        kind[eye] = 3
        glow |= eye & ~pupil
        # the tail curling off the left end
        t0 = body[0]
        sgn = -1 if head_up else 1
        tail = [(t0[0] - 0.55 * k, t0[1] + sgn * (0.5 * k - 0.12 * k * k), t0[2]) for k in range(7)]   # down (top one) or up, curling
        tm, _, _ = tube_along(tail, [0.6, 0.5, 0.42, 0.35, 0.28, 0.22, 0.18])
        tm &= ~orb & ~occ
        occ |= tm
        col[tm] = BLUE[1] if head_up else GOLD[1]
        kind[tm] = 2

    # ---- the ropes: three, up from the top lizard to the ceiling
    ROPES.clear()
    for s in (0.12, 0.5, 0.86):
        i = int(s * (len(top) - 1))
        px, py, pz = top[i]
        ROPES.append((px, pz))
        rope = ((X - px) ** 2 + (Z - pz) ** 2 < 0.22 ** 2) & (Y > py + 0.6) & (Y < 16)
        loop = (np.abs(np.sqrt((X - px) ** 2 + (Y - py - 1.1) ** 2) - 0.45) < 0.16) & (np.abs(Z - pz) < 0.25)
        occ |= rope | loop
        col[rope] = ROPE
        col[loop] = ROPE_L
        kind[rope | loop] = 4
    return occ, col, glow, kind


ROPES = []


def rope_mesh():
    """A block's length (y 0..16) of the three ropes, to stack above the orb up to whatever ceiling it hangs from."""
    xs = XS
    ys = np.arange(0, 16, V) + V / 2
    zs = ZS
    RX, RY, RZ = np.meshgrid(xs, ys, zs, indexing='ij')
    occ = np.zeros(RX.shape, bool)
    for px, pz in ROPES:
        occ |= (RX - px) ** 2 + (RZ - pz) ** 2 < 0.22 ** 2
    col = np.zeros(RX.shape + (3,), np.uint8)
    col[:] = ROPE
    col[occ & (np.floor(RY / 1.0) % 2 == 0)] = ROPE_L                                       # the twist of the rope
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, xs[0] - V / 2, 0.0, zs[0] - V / 2
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return [([np.array([-c[0], c[1], c[2]]) for c in reversed(cs)], k) for cs, k in q]


def mesh_at(occ, col):
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, XS[0] - V / 2, YS[0] - V / 2, ZS[0] - V / 2
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    # mirrored left to right (seen from its front, -z, the heads are to the right, as in its art); the winding turned back
    return [([np.array([-c[0], c[1], c[2]]) for c in reversed(cs)], k) for cs, k in q]


def recolour(col, kind, pal, orb_pal):
    out = col.copy()
    lum = col.astype(float).mean(-1) / 255.0
    for k, p in ((1, orb_pal), (2, pal), (3, pal), (4, pal)):
        sel = kind == k
        idx = np.clip((lum * len(p)).astype(int), 0, len(p) - 1)
        for i, c in enumerate(p):
            out[sel & (idx == i)] = c
    return out


def main():
    G.palette.clear()
    occ, col, glow, kind = build()
    idle = mesh_at(occ, col)
    glw = mesh_at(glow & occ, col)
    gold = mesh_at(occ, recolour(col, kind, GOLD + [(0xFF, 0xF6, 0xD0)], GOLD[1:] + [(0xFF, 0xFF, 0xE8)]))
    blk = [(0x05, 0x05, 0x06), (0x0B, 0x0B, 0x0D), (0x14, 0x14, 0x17), (0x22, 0x22, 0x26)]
    black = mesh_at(occ, recolour(col, kind, blk, blk))
    for name, q in (('oldfaith', idle), ('oldfaith_glow', glw), ('oldfaith_gold', gold), ('oldfaith_black', black), ('oldfaith_rope', rope_mesh())):
        SG.write(os.path.join(A, 'models', 'entity', name + '.bin'), q)
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), tuple(c) + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'oldfaith.png'))
    print('quads idle', len(idle), 'glow', len(glw), 'palette', len(G.palette))
    sheet = Image.new('RGB', (1440, 420), (60, 60, 70))
    ctr = np.array([0, 8, 0])
    for k, (qs, yaw, pitch) in enumerate(((idle, 0, 0), (idle, 40, 15), (gold, 0, 0), (black, 0, 0))):
        sheet.paste(G.render([([c - ctr for c in cs], key) for cs, key in qs], yaw, pitch, scale=20.0), (360 * k, 0))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'oldfaith_preview.png'))


if __name__ == '__main__':
    main()
