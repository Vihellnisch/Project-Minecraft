"""Mountain of Smiling Bodies (T-01-75): the model, sculpted after its LobCorp Spine poses (_ref/mountain/lobcorp/sheet_poses.jpg,
reference only; my own build, no game pixels). Each ball is a 0.5 px voxel sculpt: a lumpy ball of fused flesh wrapped in dark
fibrous strands, white melted mask faces with black holes for eyes and mouths clustered over its upper front, a huge mouth carved
in, dark red inside, ringed with bloody teeth, black thorns and a rusty beam sticking out of its back (a brass gear on the second
ball); two thin black legs, thigh, shin and toes, splayed out to the sides.

Levels (the breach grows by balls, chained behind the first like dango on a skewer):
  mountain_0   contained: one ball, its mouth shut (the legs are folded by the animations)
  mountain_1   one ball            mountain_2   two (the second behind, its mouth to the right, the gear on top)
  mountain_3   three (the third behind that, its mouth to the left)
Groups: body/body2/body3 (each ball, pivot at its centre), leg1_l/leg1_r, leg2_l/..., leg3_l/... (pivot at the hip). All share
animations/mountain.json (tools/mountain_anims.py). Model px, y up from the ground, the first ball's mouth toward -z.
Writes models/entity/mountain_{0..3}.bin, textures/entity/mountain.png (palette), tools/blockbench/mountain.{geo.json,png}
(level 3) and run-tour/gifs/mountain_preview.png. Run: python tools/gen_mountain_model.py"""
import io
import json
import math
import os
import struct
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.argv = [sys.argv[0], '--no-preview']
import gen_onesin_model as G       # the voxel mesher, palette, boxes and preview renderer

HERE = os.path.dirname(os.path.abspath(__file__))
A = G.A
V = 0.5
R = 18.5                                   # a ball's radius (model px)
BX0, BY0, BZ0 = -24.0, -24.0, -24.0         # a ball's grid, around its centre
bxs = np.arange(BX0, 24.0, V) + V / 2
X, Y, Z = np.meshgrid(bxs, bxs, bxs, indexing='ij')
CY = 27.0                                   # a ball's centre above the ground
# where the balls sit (centre) and which way each mouth faces (yaw, degrees: 0 = -z, 90 = +x)
BALLS = [((0.0, CY, 0.0), 0), ((3.5, CY - 0.5, 30.0), 90), ((-2.5, CY + 0.5, 59.0), -90)]

FLESH = [(0x16, 0x12, 0x13), (0x22, 0x1A, 0x1A), (0x2E, 0x24, 0x22), (0x3E, 0x32, 0x2E), (0x52, 0x44, 0x3E)]
RED_FLESH = (0x48, 0x1C, 0x1C)
MASK, MASK_D, HOLE = (0xEA, 0xE6, 0xE0), (0xB8, 0xB2, 0xAC), (0x0C, 0x0A, 0x0C)
TOOTH, GUM = (0xF2, 0xEC, 0xE2), (0xD0, 0x2A, 0x34)
BLOOD = (0xA4, 0x0E, 0x16)
THROAT = [(0x5E, 0x12, 0x16), (0x48, 0x0C, 0x10), (0x34, 0x07, 0x0A), (0x22, 0x04, 0x07)]
WET = (0x7A, 0x1C, 0x22)
VEIN = (0x14, 0x05, 0x07)
LAST_PLUG = [None]
LAST_TEETH = [None]
THORN, BEAM, BEAM_D, BRASS, BRASS_D = (0x0E, 0x0C, 0x0E), (0x5E, 0x46, 0x34), (0x3E, 0x2C, 0x20), (0xB0, 0x8A, 0x3A), (0x7A, 0x5C, 0x22)
LEG, LEG_L = (0x1A, 0x14, 0x14), (0x30, 0x26, 0x24)


def smooth_noise(seed, x, y, z, k=6):
    r = np.random.default_rng(seed)
    n = np.zeros_like(x)
    for _ in range(k):
        f = r.uniform(0.08, 0.28)
        d = r.normal(size=3)
        d /= np.linalg.norm(d)
        n += np.sin((x * d[0] + y * d[1] + z * d[2]) * f + r.uniform(0, 6.3)) / k
    return n


def rot_y(x, z, deg):
    a = math.radians(deg)
    return x * math.cos(a) - z * math.sin(a), x * math.sin(a) + z * math.cos(a)


def shut_teeth(Xa, Ya, my):
    """The clamped mouth's seam: interlocking teeth, white at the gums fading to blood where their tips meet in the middle, dark
    gaps between them, dark lips above and below. Returns a colour per voxel (None where it's not the seam)."""
    d = np.abs(Ya - my)
    half = 2.0 + 0.5 * np.sin(Xa * 1.3)
    column = np.sin(Xa * 2.3 + (Ya > my) * 1.4) > -0.35       # upper and lower teeth offset, so they interlock
    k = np.clip(d / half, 0, 1)                                  # 0 at the bite line, 1 at the gums
    steps = np.floor(np.clip(k * 1.5, 0, 1) * 4) / 4
    tooth = np.array(BLOOD, float)[None] * (1 - steps.ravel())[:, None] + np.array(TOOTH, float)[None] * steps.ravel()[:, None]
    out = np.round(tooth / 6).reshape(Xa.shape + (3,)) * 6
    out[~column & (d < half)] = (0x2A, 0x0C, 0x10)
    lips = (d >= half) & (d < half + 1.0)
    out[lips] = (0x26, 0x12, 0x14)
    return out, d < half + 1.0


def ball(seed, mouth_open=True, gear=False, masks_low=False):
    """One ball: (occupancy, colours) on the ball grid, its mouth toward -z."""
    rnd = np.random.default_rng(seed)
    dist = np.sqrt(X ** 2 + (Y * 1.06) ** 2 + (Z * 1.04) ** 2)
    lump = smooth_noise(seed, X, Y, Z) * 2.2 + smooth_noise(seed + 1, X * 2.3, Y * 2.3, Z * 2.3, 4) * 0.8
    occ = dist < R + lump
    col = np.zeros(X.shape + (3,), np.uint8)
    # the fibrous strands wrapping it: stripes round a tilted axis, wavering
    strand = np.zeros(X.shape)
    for k in range(3):                                   # three tangles of strands round different axes, wavering
        ax = rnd.normal(size=3); ax /= np.linalg.norm(ax)
        ang = np.arctan2(Z * ax[0] - X * ax[2], X * ax[1] - Y * ax[0])
        strand = np.maximum(strand, np.sin(ang * rnd.uniform(14, 22) + smooth_noise(seed + 2 + k, X, Y, Z) * 9))
    blot = smooth_noise(seed + 9, X * 1.7, Y * 1.7, Z * 1.7, 4)
    shade = np.clip(np.floor(((strand + 1) * 0.5) ** 2.2 * 3.4 + blot * 0.9), 0, 4).astype(int)
    col[:] = np.array(FLESH)[shade]
    redp = (smooth_noise(seed + 3, X, Y, Z, 3) > 0.45) & (shade >= 2)
    col[redp] = RED_FLESH
    # the mouth: gaping wide on the front, a little to its left, carved deep so its insides show: wet red folds darkening down the gullet
    mx, my, mrx, mry = -2.0, -1.0, 11.0, 12.5
    e = ((X - mx) / mrx) ** 2 + ((Y - my) / mry) ** 2
    front = Z < 0
    if mouth_open:
        surf_z = -np.sqrt(np.maximum(0, (R + 0.5) ** 2 - X ** 2 - Y ** 2))      # roughly where the front surface is
        cut = front & (e < 1) & (Z < surf_z + 13.0 * np.sqrt(np.maximum(0, 1 - e)) + 1.0)
        plug = cut & occ                                  # what the mouth shuts with (the lid group): the carved-away flesh
        pcol = col.copy()
        occ &= ~cut
        depth = Z - surf_z
        angle = np.arctan2(Y - my, X - mx)
        fold = np.sin(angle * 7 + depth * 0.6 + smooth_noise(seed + 5, X, Y, Z, 3) * 4)
        band = np.clip((depth / 3.6).astype(int), 0, 3)
        throat = front & (e < 1.0) & occ
        lips = front & (e >= 1.0) & (e < 1.18) & occ
        col[lips] = (0x26, 0x12, 0x14)                    # dark lips round the opening
        tc = np.array(THROAT)[band]
        tc = np.where((fold > 0.6)[..., None] & (band < 3)[..., None], np.array(WET), tc)        # the wet ridges of the folds
        tc = np.where((fold < -0.75)[..., None], np.array(VEIN), tc)                              # dark creases between them
        col[throat] = tc[throat]
        # the teeth (their own group, hidden while the mouth clamps shut): big and crooked, set back inside the lips, growing from the
        # mouth's upper and lower walls toward the middle
        teeth = np.zeros(X.shape, bool)
        tcol = np.zeros(X.shape + (3,), np.uint8)
        for sgn in (1, -1):
            for i in range(8):
                t = -0.78 + i * (1.56 / 7) + rnd.uniform(-0.03, 0.03)
                tx = mx + mrx * t * 0.92
                wall = my + sgn * mry * math.sqrt(max(0, 1 - t * t))              # where the lip's wall is
                tl = 3.6 + rnd.uniform(-0.6, 1.4) * (1 - abs(t) * 0.5)
                tw = 0.95 + rnd.uniform(0, 0.35)
                tip = wall - sgn * (mry * 0.18 + tl)
                yy0, yy1 = (tip, wall + 1.0) if sgn > 0 else (wall - 1.0, tip)
                taper = 1 - 0.55 * np.clip((sgn * (wall - mry * 0.18 * sgn - Y)) / tl, 0, 1)
                z0 = surf_z + 1.6 + rnd.uniform(0, 0.8)
                tooth = (np.abs(X - tx) < tw * taper) & (Y > yy0) & (Y < yy1) & front & (Z > z0) & (Z < z0 + 3.2) & ~occ
                teeth |= tooth
                # blood at the tips, fading to white toward the root (as its art): 0 at the tip, 1 at the wall
                k = np.clip(np.abs(Y - tip) / max(1e-3, abs(wall - tip)), 0, 1)
                steps = np.floor(np.clip(k * 1.6, 0, 1) * 4) / 4
                shade = np.array(BLOOD, float)[None] * (1 - steps[tooth])[:, None] + np.array(TOOTH, float)[None] * steps[tooth][:, None]
                tcol[tooth] = np.round(shade / 6) * 6
        LAST_TEETH[0] = (teeth, tcol)
    else:
        # shut: the lips pressed together, the teeth showing in a jagged seam
        sc, sm = shut_teeth(X, Y, my)
        seam = front & sm & (np.abs(X - mx) < mrx * 0.85) & occ
        col[seam] = sc[seam]
    # the masks: white melted faces raised off its upper front, black holes for eyes and mouth, a drip under each eye
    surf = occ & ~np.roll(occ, 1, 0) | occ & ~np.roll(occ, -1, 0) | occ & ~np.roll(occ, 1, 1) | occ & ~np.roll(occ, -1, 1) | occ & ~np.roll(occ, 1, 2) | occ & ~np.roll(occ, -1, 2)
    masks = []
    for k in range(12):
        while True:
            th = rnd.uniform(-1.3, 1.3) if masks_low else rnd.uniform(-0.9, 1.9)   # around (0 = front), mostly to its right, over and beside the mouth
            ph = rnd.uniform(-1.05, -0.2) if masks_low else rnd.uniform(0.05, 1.0)   # up from the equator (below the mouth when it rests tipped back)
            d = np.array([math.sin(th) * math.cos(ph), math.sin(ph), -math.cos(th) * math.cos(ph)])
            fr = 2.0 + rnd.uniform(0, 2.6) * (1.0 if k < 5 else 0.55)
            ok = all(np.dot(d, m[0]) < math.cos((fr + m[1]) / R * 0.85) for m in masks)
            mouth_dir = np.array([0, -0.14, -1]) / np.linalg.norm([0, -0.14, -1])
            if ok and np.dot(d, mouth_dir) < 0.66:
                break
        masks.append((d, fr))
        c = d * (R + 0.6)
        # a local frame on the surface
        up = np.array([0, 1.0, 0]) - d * d[1]
        up /= np.linalg.norm(up) + 1e-9
        rt = np.cross(up, d)
        px, py, pz = X - c[0], Y - c[1], Z - c[2]
        u = px * rt[0] + py * rt[1] + pz * rt[2]
        v = px * up[0] + py * up[1] + pz * up[2]
        w = px * d[0] + py * d[1] + pz * d[2]
        squash = 1.3 + rnd.uniform(0, 0.35)          # taller than wide, melting down
        disc = (u ** 2 + (v / squash) ** 2 < fr ** 2) & (w > -2.0) & (w < 0.4 + 0.15 * fr)
        occ |= disc
        col[disc] = MASK
        col[disc & (u ** 2 + (v / squash) ** 2 > (fr * 0.82) ** 2)] = MASK_D
        # sorrowful: the eyes hollow, uneven and drooping outward, one sometimes smeared; a small dark open mouth
        ex, ey = fr * 0.36, fr * 0.28
        for s in (-1, 1):
            er = fr * rnd.uniform(0.17, 0.27)
            droop = s * fr * rnd.uniform(0.0, 0.12)
            eye = (((u - s * ex) / er) ** 2 + ((v - ey + droop) / (er * 1.5)) ** 2 < 1) & disc
            col[eye] = HOLE
            if rnd.random() < 0.6:
                drip = (np.abs(u - s * ex) < max(V * 0.6, er * 0.3)) & (v < ey) & (v > ey - fr * rnd.uniform(0.5, 1.0)) & disc
                col[drip] = HOLE
        mw, mh = fr * rnd.uniform(0.12, 0.22), fr * rnd.uniform(0.14, 0.3)
        mo = ((u / mw) ** 2 + ((v + fr * 0.5) / mh) ** 2 < 1) & disc
        col[mo] = HOLE
    # thorns out of its top and back, and a rusty beam through it
    for k in range(9):
        th = rnd.uniform(1.4, 4.9)
        ph = rnd.uniform(0.25, 1.3)
        d = np.array([math.sin(th) * math.cos(ph), math.sin(ph), -math.cos(th) * math.cos(ph)])
        a, b = d * (R - 2), d * (R + rnd.uniform(4, 8))
        t = np.clip(((X - a[0]) * (b - a)[0] + (Y - a[1]) * (b - a)[1] + (Z - a[2]) * (b - a)[2]) / np.dot(b - a, b - a), 0, 1)
        q = np.stack([a[0] + (b - a)[0] * t, a[1] + (b - a)[1] * t, a[2] + (b - a)[2] * t])
        rr = 1.6 * (1 - t) + 0.25
        th_m = (X - q[0]) ** 2 + (Y - q[1]) ** 2 + (Z - q[2]) ** 2 < rr ** 2
        occ |= th_m
        col[th_m] = THORN
    bd = np.array([0.35, 1.0, 0.45]); bd /= np.linalg.norm(bd)
    a, b = -bd * 6 + np.array([3, 0, 4]), bd * (R + 9) + np.array([3, 0, 4])
    t = np.clip(((X - a[0]) * (b - a)[0] + (Y - a[1]) * (b - a)[1] + (Z - a[2]) * (b - a)[2]) / np.dot(b - a, b - a), 0, 1)
    q = np.stack([a[0] + (b - a)[0] * t, a[1] + (b - a)[1] * t, a[2] + (b - a)[2] * t])
    beam = (np.abs(X - q[0]) < 1.4) & (np.abs(Z - q[2]) < 0.9) & (np.abs(Y - q[1]) < 1.4)
    occ |= beam
    col[beam] = BEAM
    col[beam & (np.floor(t * 30) % 4 == 0)] = BEAM_D
    if gear:
        # a brass gear wheel half sunk in its top: a ring with teeth and spokes
        gc = np.array([-3.0, R + 1.5, 2.0])
        gu, gv, gw = X - gc[0], Y - gc[1], Z - gc[2]
        rr = np.sqrt(gu ** 2 + gv ** 2)
        angle = np.arctan2(gv, gu)
        teeth = 6.8 + 1.4 * (np.sin(angle * 12) > 0.2)
        wheel = (np.abs(gw) < 1.0) & (((rr > 5.2) & (rr < teeth)) | ((rr < 1.6)) | ((rr < 5.4) & (np.abs(np.sin(angle * 3)) < 0.2)))
        occ |= wheel
        col[wheel] = BRASS
        col[wheel & (rr > 6.7)] = BRASS_D
    occ[col.sum(-1) == 0] = False
    if mouth_open:
        # the lid: the mouth's hole filled again, the lips pressed together in a jagged seam of teeth (drawn when it clamps shut)
        sc, sm = shut_teeth(X, Y, my)
        pcol[plug & sm] = sc[plug & sm]
        plug &= ~occ
        plug &= Z < -np.sqrt(np.maximum(0, (R + 0.5) ** 2 - X ** 2 - Y ** 2)) + 2.0   # only a thin shell at the surface
        LAST_PLUG[0] = (plug, pcol)
    return occ, col


def leg(side, seed):
    """One leg in the ball's frame (x to the leg's side): hip under the ball's flank, a long thigh out, a shin down, three toes."""
    rnd = np.random.default_rng(seed)
    s = 1 if side == 'r' else -1                   # +x right
    hip = np.array([s * 8.5, -13.0, rnd.uniform(-2, 2)])
    knee = np.array([s * 19.0, -14.5 + rnd.uniform(-1, 1), hip[2] + rnd.uniform(-3, 3)])
    foot = np.array([s * 21.5, -CY + 1.2, knee[2] + rnd.uniform(-2, 2)])
    lx = np.arange(-26, 26, V) + V / 2
    ly = np.arange(-CY - 0.5, -8, V) + V / 2
    LX, LY, LZ = np.meshgrid(lx, ly, lx, indexing='ij')

    def tube(a, b, r0, r1):
        d = b - a
        t = np.clip(((LX - a[0]) * d[0] + (LY - a[1]) * d[1] + (LZ - a[2]) * d[2]) / (d @ d), 0, 1)
        return (LX - a[0] - d[0] * t) ** 2 + (LY - a[1] - d[1] * t) ** 2 + (LZ - a[2] - d[2] * t) ** 2 < (r0 + (r1 - r0) * t) ** 2
    occ = tube(hip, knee, 2.1, 1.5) | tube(knee, foot, 1.5, 1.0) | ((LX - knee[0]) ** 2 + (LY - knee[1]) ** 2 + (LZ - knee[2]) ** 2 < 2.0 ** 2)
    for k, dz in enumerate((-3.4, 0.0, 3.4)):
        toe = foot + np.array([s * (1.5 if k == 1 else 0.6), -0.6, dz - 0.5])
        occ |= tube(foot, toe, 1.0, 0.45)
    col = np.zeros(LX.shape + (3,), np.uint8)
    col[:] = LEG
    col[(np.floor(LY * 1.3 + LX * 0.7) % 5 == 0)] = LEG_L
    return occ, col, (lx[0] - V / 2, ly[0] - V / 2, lx[0] - V / 2), hip


def remains(seed):
    """Bloody remains on the floor (what the dead leave in its ruin, and what it eats): a low heap of flesh round the origin, a
    melted white face on it, a bone poking out, a pool of blood under it. (occupancy, colours, grid origin)."""
    rnd = np.random.default_rng(seed)
    xs = np.arange(-9.0, 9.0, V) + V / 2
    ys = np.arange(0.0, 7.0, V) + V / 2
    RX, RY, RZ = np.meshgrid(xs, ys, xs, indexing='ij')
    r = np.sqrt(RX ** 2 + (RZ * 1.25) ** 2)
    hgt = 4.6 * np.exp(-(r / 5.0) ** 2) + smooth_noise(seed, RX, RY * 0, RZ, 3) * 1.4 + 0.5
    occ = (RY < hgt) & (r < 7.5)
    col = np.zeros(RX.shape + (3,), np.uint8)
    n = smooth_noise(seed + 1, RX * 1.6, RY * 1.6, RZ * 1.6, 3)
    col[:] = np.array(FLESH)[np.clip(((n + 1) * 2.2).astype(int), 0, 4)]
    col[(smooth_noise(seed + 2, RX, RY, RZ, 3) > 0.3)] = RED_FLESH
    col[(smooth_noise(seed + 3, RX * 2, RY * 2, RZ * 2, 3) > 0.55)] = BLOOD
    # the pool: a flat spread of blood round it, half a px thick
    pool = (RY < V) & (np.sqrt(RX ** 2 + RZ ** 2) < 8.6 + smooth_noise(seed + 4, RX, RY * 0, RZ, 3) * 1.5)
    col[pool & ~occ] = np.where((smooth_noise(seed + 5, RX * 2, RY * 0, RZ * 2, 3) > 0.2)[..., None], np.array(VEIN), np.array(BLOOD))[pool & ~occ]
    occ |= pool
    # a melted face on top, toward the front, eye holes and a drooping mouth
    fx, fz, fy = -0.5, -1.6, 4.6
    face = ((RX - fx) / 2.6) ** 2 + ((RZ - fz) / 2.1) ** 2 < 1
    top = face & (RY >= hgt - 1.2) & (RY < hgt + 0.6)
    occ |= top
    col[top] = MASK
    col[top & (((RX - fx) / 2.6) ** 2 + ((RZ - fz) / 2.1) ** 2 > 0.7)] = MASK_D
    for ex in (-1.0, 0.9):
        col[top & ((RX - fx - ex) ** 2 + (RZ - fz + 0.6) ** 2 < 0.36)] = HOLE
    col[top & (np.abs(RX - fx) < 0.9) & (np.abs(RZ - fz - 1.0) < 0.35)] = HOLE
    # a bone poking out to the side
    for t in np.linspace(0, 1, 30):
        bx, by, bz = 2.5 + t * 5.0, 1.2 + t * 1.6, 1.0 + t * 1.8
        b = (RX - bx) ** 2 + (RY - by) ** 2 + (RZ - bz) ** 2 < (0.8 if t > 0.9 else 0.55) ** 2
        occ |= b
        col[b] = TOOTH if t < 0.9 else MASK_D
    return occ, col, (xs[0] - V / 2, ys[0] - V / 2, xs[0] - V / 2)


def mesh_grid(occ, col, origin):
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, origin[0], origin[1], origin[2]
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


def place(quads, centre, yaw):
    """Turns a ball's quads (around its centre) by yaw about y and moves them to centre."""
    out = []
    for cs, key in quads:
        nc = []
        for c in cs:
            x, z = rot_y(c[0], c[2], yaw)
            nc.append(np.array([x + centre[0], c[1] + centre[1], z + centre[2]]))
        out.append((nc, key))
    return out


def write(path, groups):
    blob = io.BytesIO()
    blob.write(struct.pack('>iii', 0x44524D43, 1, len(groups)))
    T = 64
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


def down2(occ, col):
    """Half resolution (1 px voxels) for Blockbench: a cell is filled when 3+ of its 8 are, its colour from one of them."""
    nx, ny, nz = (s_ // 2 for s_ in occ.shape)
    o = occ[:nx * 2, :ny * 2, :nz * 2].reshape(nx, 2, ny, 2, nz, 2)
    filled = o.sum(axis=(1, 3, 5)) >= 3
    c = col[:nx * 2:2, :ny * 2:2, :nz * 2:2]
    c2 = col[1:nx * 2:2, 1:ny * 2:2, 1:nz * 2:2]
    use = np.where((c.sum(-1) > 0)[..., None], c, c2)
    return filled, use


def blockbench(raw):
    """Level 3 for Blockbench at half resolution, the same bones as the game mesh (animations made there carry over)."""
    bones = []
    for i, ((centre, yaw), parts) in enumerate(zip(BALLS, raw)):
        for k, (occ, col, origin) in enumerate(parts):
            name = ('body' if i == 0 else f'body{i + 1}') if k == 0 else f'leg{i + 1}_{"lr"[k - 1]}'
            f, c = down2(occ, col)
            saved = (G.V, G.X0, G.Y0, G.Z0)
            G.V, G.X0, G.Y0, G.Z0 = 1.0, origin[0], origin[1], origin[2]
            boxes = G.boxes(np.where(f, 1, G.EMPTY).astype(np.int8), c)
            G.V, G.X0, G.Y0, G.Z0 = saved
            cubes = []
            for lo, hi, key in boxes:
                pts = [rot_y(x_, z_, yaw if k == 0 else 0) for x_ in (lo[0], hi[0]) for z_ in (lo[2], hi[2])]
                xs_ = [q[0] + centre[0] for q in pts]
                zs_ = [q[1] + centre[2] for q in pts]
                l0, h0 = np.array([min(xs_), lo[1] + centre[1], min(zs_)]), np.array([max(xs_), hi[1] + centre[1], max(zs_)])
                face = {'uv': [key % 64, key // 64], 'uv_size': [1, 1]}
                cubes.append({'origin': [round(-h0[0], 3), round(l0[1], 3), round(l0[2], 3)], 'size': [round(v, 3) for v in (h0 - l0)],
                              'uv': {fn: dict(face) for fn in ('north', 'south', 'east', 'west', 'up', 'down')}})
            if k == 0:
                pv = centre
            else:
                hip = HIPS[i][k - 1]
                pv = (centre[0] + hip[0], centre[1] + hip[1], centre[2] + hip[2])
            bones.append({'name': name, 'pivot': [round(-pv[0], 3), round(pv[1], 3), round(pv[2], 3)], 'cubes': cubes})
    out = os.path.join(HERE, 'blockbench')
    json.dump({'format_version': '1.12.0', 'minecraft:geometry': [{'description': {'identifier': 'geometry.mountain', 'texture_width': 64, 'texture_height': 64,
              'visible_bounds_width': 8, 'visible_bounds_height': 5, 'visible_bounds_offset': [0, 2, 2]}, 'bones': bones}]},
              open(os.path.join(out, 'mountain.geo.json'), 'w'))
    print('blockbench cubes', sum(len(b['cubes']) for b in bones))


HIPS = []


def main():
    G.palette.clear()
    balls_open, legs, raw, lids, teeth = [], [], [], [], []
    for i, (centre, yaw) in enumerate(BALLS):
        occ, col = ball(100 + i * 7, True, gear=(i == 1))
        balls_open.append(mesh_grid(occ, col, (BX0, BY0, BZ0)))
        lids.append(mesh_grid(*LAST_PLUG[0], (BX0, BY0, BZ0)))
        teeth.append(mesh_grid(*LAST_TEETH[0], (BX0, BY0, BZ0)))
        raw.append([(occ, col, (BX0, BY0, BZ0))])
        pair = []
        for side in ('l', 'r'):
            lo, lc, origin, hip = leg(side, 200 + i * 5 + (side == 'r'))
            pair.append((mesh_grid(lo, lc, origin), hip))
            raw[-1].append((lo, lc, origin))
        HIPS.append([h for _, h in pair])
        legs.append(pair)
        print('ball', i + 1, 'quads', len(balls_open[-1]), '+ legs', sum(len(p[0]) for p in pair))
    occ, col = ball(100, False, masks_low=True)
    shut = mesh_grid(occ, col, (BX0, BY0, BZ0))
    levels = {}
    for lv in range(4):
        n = max(1, lv)
        groups = []
        for i in range(n):
            centre, yaw = BALLS[i]
            body = shut if lv == 0 else balls_open[i]
            name = 'body' if i == 0 else f'body{i + 1}'
            bi = len(groups)
            groups.append(((name, -1, centre), place(body, centre, yaw)))
            if lv > 0:
                # its shut mouth, riding on the ball, drawn only when an animation clamps it (DreamingMesh's lid rule)
                groups.append((('lid' if i == 0 else f'lid{i + 1}', len(groups) - 1, centre), place(lids[i], centre, yaw)))
                groups.append((('teeth' if i == 0 else f'teeth{i + 1}', len(groups) - 2, centre), place(teeth[i], centre, yaw)))
            for side, (lq, hip) in zip(('l', 'r'), legs[i]):
                # legs splay to the ball's own sides, which for the side-facing balls are front and back: keep them to the chain's sides
                hx, hz = hip[0], hip[2]
                pv = (centre[0] + hx, centre[1] + hip[1], centre[2] + hz)
                # out of its cell (level 1+) a leg rides on its ball (the tower and tail attacks lift whole balls, legs and all);
                # curled up (level 0) the legs are posed on their own, tucked under the tipped-back ball
                groups.append(((f'leg{i + 1}_{side}', bi if lv > 0 else -1, pv), place(lq, centre, 0)))
        levels[lv] = groups
        write(os.path.join(A, 'models', 'entity', f'mountain_{lv}.bin'), groups)
        print('level', lv, 'quads', sum(len(q) for _, q in groups))
    # the remains: three heaps, the renderer picks one by the entity's id
    for k in range(3):
        ro, rc, rorig = remains(500 + k * 13)
        heap = mesh_grid(ro, rc, rorig)
        write(os.path.join(A, 'models', 'entity', f'mountain_remains_{k}.bin'), [(('heap', -1, (0, 0, 0)), heap)])
        print('remains', k, 'quads', len(heap))
    assert len(G.palette) <= 64 * 64, len(G.palette)
    tex = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % 64, i // 64), c + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'mountain.png'))
    out = os.path.join(HERE, 'blockbench')
    tex.save(os.path.join(out, 'mountain.png'))
    print('palette', len(G.palette))
    blockbench(raw)
    # preview: level 1 front / three-quarter / side, level 3 three-quarter, level 0
    def flat(lv):
        return [([c - np.array([0, 14, 0]) for c in cs], k) for g, qs in levels[lv] if not g[0].startswith('lid') for cs, k in qs]
    views = [(G.render(flat(1), 180, 5, scale=5), 'level 1 front'), (G.render(flat(1), 225, 15, scale=5), 'level 1 three-quarter'),
             (G.render(flat(1), 270, 5, scale=5), 'level 1 side'), (G.render([([np.array([c[0], (c[1] - CY) * math.cos(math.radians(76)) - c[2] * math.sin(math.radians(76)) + CY - 4, (c[1] - CY) * math.sin(math.radians(76)) + c[2] * math.cos(math.radians(76))]) - np.array([0, 14, 0]) for c in cs], k) for _, qs in levels[0][:1] for cs, k in qs], 200, 10, scale=5), 'level 0 resting (tipped back)'),
             (G.render([([c - np.array([0, 14, 0]) for c in cs], k) for g, qs in levels[1] if g[0] in ('body', 'lid') for cs, k in qs], 180, 5, scale=5), 'level 1 mouth shut (lid)')]
    sheet = Image.new('RGB', (360 * len(views), 380), (70, 70, 78))
    d = ImageDraw.Draw(sheet)
    for i, (im, lab) in enumerate(views):
        sheet.paste(im, (360 * i, 20))
        d.text((360 * i + 6, 4), lab, fill=(230, 230, 230))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'mountain_preview.png'))


if __name__ == '__main__':
    main()
