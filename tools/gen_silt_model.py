"""The Dream-Devouring Siltcurrent, voxel-sculpted after its Limbus sprites (_ref/siltcurrent/real_*.jpg: its own atlas, NOT the
orange-maned corroded Ishmael; reference only, all made here): a big blind abyssal fish, glossy black with a teal sheen, a blunt
whale's snout; one huge mouth along two-thirds of its length (the jaw its own group, hinged at the corner): a teal gum band with
dark zigzag teeth meeting like a zipper; a second, smaller mouth under it; teal X scars; big teal fins with dark slits (a dorsal
sail, pectorals, a ragged forked tail) and a razor saw of big teal blades all along its underside; six fluorescent tubes stuck in its back and sides
(cyan glass, black caps with pins; two dark, cracked cyan).

Model px, its head toward -z, its belly at y 0. Two meshes share the groups and animations: siltcurrent.bin (everything unlit)
and siltcurrent_glow.bin (the tube glass, the gum bands, the fins' teal, the scars: drawn emissive).
Groups (a spine it can curl): body (the root, its middle), head (the front, with the upper mouth), jaw (on head, hinged at the
corner), tail, flukes (on tail), fin_l, fin_r, tubes (on body).
Run: python tools/gen_silt_model.py   (preview: run-tour/gifs/silt_preview.png)
"""
import io
import math
import os
import struct
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.argv = [sys.argv[0], '--no-preview']
import gen_onesin_model as G

HERE = os.path.dirname(os.path.abspath(__file__))
A = G.A
V = 1.0
GX0, GY0, GZ0 = -32.0, -14.0, -60.0
xs = np.arange(GX0, 32.0, V) + V / 2
ys = np.arange(GY0, 76.0, V) + V / 2
zs = np.arange(GZ0, 90.0, V) + V / 2
X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
rng = np.random.default_rng(2106)

SKIN = [(0x06, 0x10, 0x12), (0x0A, 0x18, 0x1A), (0x0E, 0x20, 0x22), (0x14, 0x2C, 0x2E)]
GLOSS, GLOSS2 = (0x1E, 0x5C, 0x60), (0x3C, 0xC8, 0xC4)
TEAL, TEAL_L, TEAL_D = (0x2C, 0xEC, 0xD8), (0x8C, 0xFF, 0xF0), (0x16, 0x8A, 0x82)
GUM = (0x36, 0xF4, 0xE2)
TOOTH = (0x07, 0x12, 0x14)
MOUTH = (0x03, 0x0A, 0x0C)
GLASS, GLASS_L = (0x3C, 0xFF, 0xEE), (0xB0, 0xFF, 0xF8)
CAP, CAP_L = (0x14, 0x16, 0x18), (0x3A, 0x3E, 0x42)
DEAD = (0x0C, 0x0E, 0x10)

BODY, HEAD, JAW, TAIL, FLUKES, FIN_L, FIN_R, TUBES = range(1, 9)
NAMES = {BODY: 'body', HEAD: 'head', JAW: 'jaw', TAIL: 'tail', FLUKES: 'flukes', FIN_L: 'fin_l', FIN_R: 'fin_r', TUBES: 'tubes'}
NECK, HIP, ROOT = 2.0, 26.0, 46.0          # where head / body / tail / flukes meet (z)
PIVOTS = {BODY: (0, 15, 14), HEAD: (0, 15, NECK), JAW: (0, 9, 6), TAIL: (0, 15, HIP), FLUKES: (0, 17, ROOT),
          FIN_L: (12, 8, 2), FIN_R: (-12, 8, 2), TUBES: (0, 26, 0)}

grp = np.zeros(X.shape, np.int8)
col = np.zeros(X.shape + (3,), np.uint8)
glow = np.zeros(X.shape, bool)


def ell(c, r, p=2.0):
    return (np.abs(X - c[0]) / r[0]) ** p + (np.abs(Y - c[1]) / r[1]) ** p + (np.abs(Z - c[2]) / r[2]) ** p


def seg_dist(a, b):
    a, b = np.array(a, float), np.array(b, float)
    ab = b - a
    t = np.clip(((X - a[0]) * ab[0] + (Y - a[1]) * ab[1] + (Z - a[2]) * ab[2]) / max(1e-9, ab @ ab), 0, 1)
    d = np.sqrt((X - a[0] - ab[0] * t) ** 2 + (Y - a[1] - ab[1] * t) ** 2 + (Z - a[2] - ab[2] * t) ** 2)
    return d, t


def capsule(a, b, ra, rb):
    d, t = seg_dist(a, b)
    return d < ra + (rb - ra) * t, t


def noise(seed, k=5, f=(0.08, 0.3)):
    r = np.random.default_rng(seed)
    n = np.zeros(X.shape)
    for _ in range(k):
        d = r.normal(size=3)
        d /= np.linalg.norm(d)
        n += np.sin((X * d[0] + Y * d[1] + Z * d[2]) * r.uniform(*f) + r.uniform(0, 6.3)) / k
    return n


def paint(mask, g, c, lit=False):
    grp[mask] = g
    col[mask] = c
    glow[mask] = lit


def shell_of(occ):
    return occ & ~(np.roll(occ, -1, 1) & np.roll(occ, 1, 1) & np.roll(occ, 1, 0) & np.roll(occ, -1, 0) & np.roll(occ, 1, 2) & np.roll(occ, -1, 2))


# ---------------------------------------------------------------- the body: a blunt snout, a deep chest, tapering to the tail
lump = noise(1) * 0.05
head = ell((0, 15, -18), (14.5, 15.5, 28), 2.3) < 1 + lump                 # blunt, a little squared
chest = ell((0, 15, 12), (13, 14, 20)) < 1 + lump
t1, _ = capsule((0, 15, 22), (0, 16, 36), 11, 7)
t2, _ = capsule((0, 16, 36), (0, 18, ROOT + 1), 7, 3.2)
fish = head | chest | t1 | t2
shade = np.clip(((noise(2, 4, (0.08, 0.2)) + 1) * 2).astype(int), 0, 3)
skin = np.array(SKIN)[shade]
paint(fish & (Z < NECK), HEAD, (0, 0, 0))
paint(fish & (Z >= NECK) & (Z < HIP), BODY, (0, 0, 0))
paint(fish & (Z >= HIP), TAIL, (0, 0, 0))
col[fish] = skin[fish]
occ = grp > 0
surf = shell_of(occ)
# the sheen: teal streaks where it faces up and forward (the snout's highlight, a long one down its back)
sheen = surf & (Y > 21) & (noise(3, 3, (0.12, 0.3)) > 0.3) & (np.abs(X) < 8)
col[sheen] = GLOSS
spec = surf & (((Z + 36) ** 2 / 30 + (Y - 24) ** 2 / 4 + (np.abs(X) - 7) ** 2 / 6) < 1)        # the bright spot on the snout
col[spec] = GLOSS2
col[surf & (Y > 25) & (np.abs(X) < 1.6) & (Z > -6) & (Z < 30) & (noise(5, 2, (0.2, 0.3)) > 0)] = GLOSS2

# ---------------------------------------------------------------- the mouth: along two-thirds of it, a teal gum band, dark zigzag teeth
def jaw_line(z):
    return 13.0 - (z + 46) / 52.0 * 4.0          # from the snout (z -46, y 13) back along its side to the corner (z 6, y 9)


line = jaw_line(Z)
front = (grp > 0) & (Z < 6)
paint(front & (Y < line) & (grp == HEAD) | front & (Y < line) & (grp == BODY), JAW, (0, 0, 0))
col[front & (Y < line)] = skin[front & (Y < line)]
grp[front & (np.abs(Y - line) < 0.5)] = 0
occ = grp > 0
surf = shell_of(occ)
dy = Y - line
inner = (grp > 0) & (Z < 6) & (np.abs(dy) < 4.6)
col[inner] = MOUTH                                         # the cut faces: its dark inside when it opens
band = inner & surf & (np.abs(dy) < 5.2)
# the zigzag: triangles from each lip, interlocking; gum (lit teal) round them
phase = (Z + 46) / 5.0
tri = np.abs(((phase % 1.0) - 0.5) * 2)                    # 0 at a tooth's middle, 1 between
upper_tooth = (dy > 0) & (dy < 4.6 * (1 - tri))
lower_tooth = (dy < 0) & (-dy < 4.6 * tri)
tooth = band & (upper_tooth | lower_tooth)
gum = band & ~tooth & (np.abs(dy) < 4.6)
col[gum] = GUM
glow[gum] = True
col[tooth] = TOOTH
# the second mouth, smaller, under the first: a lit slit with little teeth
line2 = line - 8.0
slit = surf & (grp == JAW) & (np.abs(Y - line2) < 0.8) & (Z > -38) & (Z < -6)
col[slit] = GUM
glow[slit] = True
col[slit & (np.abs(((Z + 38) / 2.0 % 1.0) - 0.5) < 0.18)] = TOOTH
glow[slit & (np.abs(((Z + 38) / 2.0 % 1.0) - 0.5) < 0.18)] = False

# the X scars, teal, on its flanks and brow
for (cx, cy, cz) in ((13, 20, -26), (-13, 21, -22), (11, 22, 16), (-11, 18, 20), (0, 30, -18)):
    for a, b in (((-2.6, 2.6), (2.6, -2.6)), ((-2.6, -2.6), (2.6, 2.6))):
        if cx == 0:
            sa, sb = (cx + a[0], cy, cz + a[1]), (cx + b[0], cy, cz + b[1])
        else:
            sa, sb = (cx, cy + a[1], cz + a[0]), (cx, cy + b[1], cz + b[0])
        sc, _ = capsule(sa, sb, 0.8, 0.8)
        m = sc & surf & (grp != JAW)
        col[m] = GLOSS2
        glow[m] = True

# ---------------------------------------------------------------- the fins: teal (lit), dark slits through them
def fin(mask, g, slits, shade_root=None, holes_seed=None):
    m = mask & ~(grp > 0) | mask & (grp == g)
    if holes_seed is not None:
        m &= ~(noise(holes_seed, 3, (0.4, 0.7)) > 0.74)
    paint(m, g, TEAL, lit=True)
    sl = m & slits
    col[sl] = SKIN[2]
    glow[sl] = False
    if shade_root is not None:
        r = m & shade_root
        col[r] = SKIN[3]
        glow[r] = False
    col[m & ~sl & (noise(g * 7, 2, (0.3, 0.5)) > 0.55)] = TEAL_L


# the dorsal sail: tall, swept back, its trailing edge ragged, slits along it
zd = Z - (-8)
top = 15 + np.sqrt(np.maximum(0, 1 - ((Z - 12) / 20) ** 2)) * 13.5
hd = Y - top
sail = (np.abs(X) < 1.0) & (zd > 0) & (zd < 30) & (hd > -2) & (hd < 15 * np.sin(np.clip(zd / 30, 0, 1) * math.pi) ** 0.7 + 1 - np.maximum(0, zd - 22) * 0.9)
sail &= ~((zd > 18) & (np.sin(hd * 0.9) > 0.6))
fin(sail, BODY, (np.abs(((zd - hd * 0.6) / 4.5 % 1.0) - 0.5) < 0.1) & (hd > 1), shade_root=hd < 0.5)
# pectorals: swept back and down off its sides
for sx, g in ((1, FIN_L), (-1, FIN_R)):
    lx = (X - sx * 12) * sx
    lz = Z - 2
    ly = Y - 8
    pec = (lx > -1) & (lx < 1 + lz * 0.45) & (lz > 0) & (lz < 16) & (np.abs(ly + lz * 0.35) < 1.0 + (16 - lz) * 0.12) & (lx < 9)
    fin(pec, g, (np.abs(((lz - lx * 0.4) / 3.5 % 1.0) - 0.5) < 0.12), holes_seed=50 + sx)
# the tail: forked, ragged, slits fanning
zz = Z - ROOT
yy = Y - 17
upper = (yy > zz * 0.2 - 1.5) & (yy < zz * 1.15 + 1.5 - np.maximum(0, zz - 15) * 0.8)
lower = (-yy > zz * 0.2 - 1.5) & (-yy < zz * 0.95 + 1.5 - np.maximum(0, zz - 14) * 0.7)
notch = zz > 22 - 5 * np.abs(np.sin(yy * 0.5)) - np.abs(yy) * 0.1
fl = (np.abs(X) < 1.0) & (zz > 0) & (zz < 24) & (upper | lower) & ~notch
fin(fl, FLUKES, (np.abs(np.arctan2(yy, zz + 2) * 4 % 1.0 - 0.5) < 0.1) & (zz > 4), shade_root=zz < 3, holes_seed=71)
# the razor saw under its mouth (its hurt sprite shows it plain): a crest of big teal blades all along its underside, from the snout
# to the tail, a darker teal core, each blade raked back
occ_c = (grp > 0) & (np.abs(X) < 1.5)
low = np.full(len(zs), np.nan)
for zi in range(len(zs)):
    col_occ = occ_c[:, :, zi].any(axis=0)
    if col_occ.any():
        low[zi] = ys[np.argmax(col_occ)]
H, PERIOD = 5.5, 4.0
zl = Z - (-46)
saw_ph = (zl / PERIOD) % 1.0                                                          # 0 at a blade's leading edge
blade_h = H * (1 - saw_ph) * (0.55 + 0.45 * np.clip((Z + 46) / 14, 0, 1)) * np.clip((44 - Z) / 10, 0.3, 1)
lowz = np.nan_to_num(low[np.clip(((Z - GZ0) / V).astype(int), 0, len(zs) - 1)], nan=-99)
saw = (np.abs(X) < 1.3) & (Z > -46) & (Z < 42) & (lowz > -50) & (Y <= lowz + 1.0) & (Y > lowz - blade_h) & (grp == 0)
gz = np.where(Z < 6, JAW, np.where(Z < HIP, BODY, TAIL))
for g in (JAW, BODY, TAIL):
    m = saw & (gz == g)
    paint(m, g, TEAL, lit=True)
core = saw & (Y > lowz - blade_h * 0.45) & (np.abs(X) < 0.6)
col[core] = TEAL_D
glow[core] = False

# ---------------------------------------------------------------- the tubes: six stuck in its back and sides
TUBE_SPECS = [  # base (x, y, z), direction (dx, dy, dz), length, dark?
    ((-5.0, 26.0, -10.0), (-0.35, 1.0, -0.1), 30, False), ((-1.0, 28.0, -4.0), (-0.1, 1.0, 0.15), 36, False),
    ((3.0, 28.0, 0.0), (0.25, 1.0, 0.35), 34, False), ((6.0, 26.0, -6.0), (0.55, 1.0, -0.2), 28, True),
    ((10.0, 20.0, 6.0), (1.0, 0.35, 0.25), 30, False), ((-9.0, 22.0, 4.0), (-1.0, 0.6, 0.2), 26, True),
]
for k, (base, dv, ln, dark) in enumerate(TUBE_SPECS):
    d = np.array(dv, float)
    d /= np.linalg.norm(d)
    a = np.array(base, float) - d * 4
    b = a + d * (ln + 4)
    m, t = capsule(a, b, 1.7, 1.7)
    tl = t * (ln + 4)
    paint(m, TUBES, GLASS, lit=True)
    if dark:
        col[m] = DEAD
        glow[m] = False
        cr = m & (np.abs(np.sin(tl * 0.8 + np.arctan2(X - a[0], Z - a[2]) * 3)) < 0.2)
        col[cr] = GLASS
        glow[cr] = True
    else:
        col[m & (np.abs(np.sin(tl * 0.45 + k)) < 0.07)] = GLASS_L
    cap = m & (tl > ln + 4 - 4.5)
    col[cap] = CAP
    glow[cap] = False
    col[cap & (np.abs(tl - (ln - 0.5)) < 0.8)] = CAP_L
    side = np.array([-d[2], 0, d[0]])
    side = side / (np.linalg.norm(side) + 1e-9) if np.linalg.norm(side) > 1e-6 else np.array([1.0, 0, 0])
    for px in (-0.7, 0.7):
        pm, _ = capsule(b + side * px, b + side * px + d * 1.6, 0.35, 0.35)
        paint(pm, TUBES, CAP_L)

# ---------------------------------------------------------------- its egg: what it curls into when it's beaten
def egg():
    """The suppressed core (after its Core art): a glossy black egg it has curled itself into, its teal fins swirled round it in
    bands, a jagged mouth of zigzag teeth across its face glowing teal inside, one tube still stuck in its top, a teal puddle under
    it. Its own grid (0.5 px), model px, its base at y 0, its face toward -z. (occupancy, colours, glow, origin)."""
    v = 0.5
    ex = np.arange(-16, 16, v) + v / 2
    ey = np.arange(-1, 40, v) + v / 2
    EX, EY, EZ = np.meshgrid(ex, ey, ex, indexing='ij')
    o = np.zeros(EX.shape, bool)
    c = np.zeros(EX.shape + (3,), np.uint8)
    lit = np.zeros(EX.shape, bool)
    e = (EX / 9.5) ** 2 + ((EY - 13) / 12.5) ** 2 + (EZ / 9.5) ** 2
    body = e < 1
    o |= body
    sh = np.clip(((np.sin(EX * 0.4 + EY * 0.2) * np.sin(EZ * 0.35 - EY * 0.15) + 1) * 2).astype(int), 0, 3)
    c[body] = np.array(SKIN)[sh][body]
    surf = body & ~(np.roll(body, 1, 0) & np.roll(body, -1, 0) & np.roll(body, 1, 1) & np.roll(body, -1, 1) & np.roll(body, 1, 2) & np.roll(body, -1, 2))
    # the sheen
    c[surf & (((EX + 4) / 3) ** 2 + ((EY - 20) / 5) ** 2 < 1) & (EZ < 0)] = GLOSS2
    c[surf & (EY > 17) & (np.sin(EX * 0.6 + EZ * 0.3) > 0.6)] = GLOSS
    # the mouth across its face: a jagged crack, teal inside, dark zigzag teeth
    ang = np.arctan2(EX, -EZ)
    crack_y = 12 + ang * 2.5
    face = surf & (np.abs(ang) < 1.1) & (np.abs(EY - crack_y) < 3.2)
    tri = np.abs((((ang + 1.1) / 0.22) % 1.0) - 0.5) * 2
    dy = EY - crack_y
    teeth = face & (((dy > 0) & (dy < 3.0 * (1 - tri))) | ((dy < 0) & (-dy < 3.0 * tri)))
    c[face] = GUM
    lit[face] = True
    c[teeth] = TOOTH
    lit[teeth] = False
    # the fins swirled round it: three bands spiralling up, teal (lit) with dark slits, their ends flaring off
    for k in range(2):
        ph = k * math.pi + 0.6
        a2 = np.arctan2(EZ, EX)
        target = ((EY - 2) / 26.0) * 2.4 * math.pi + ph
        dang = np.angle(np.exp(1j * (a2 - target)))
        rr = np.sqrt(EX ** 2 + EZ ** 2)
        shell_r = 9.5 * np.sqrt(np.maximum(0.02, 1 - ((EY - 13) / 12.5) ** 2))
        band = (np.abs(dang) < 0.24 + np.maximum(0, EY - 20) * 0.02) & (rr > shell_r - 0.3) & (rr < shell_r + 1.4 + np.maximum(0, EY - 22) * 0.3) & (EY > 1) & (EY < 30)
        band &= ~face
        o |= band
        c[band] = TEAL
        lit[band] = True
        slit = band & (np.abs(((EY + ang * 3) / 2.2 % 1.0) - 0.5) < 0.22)
        c[slit] = SKIN[2]
        lit[slit] = False
    # the flaring fin ends at its top and side
    for (a0, b0) in (((4, 24, 3), (12, 32, 6)), ((-5, 23, 2), (-13, 30, -4)), ((7, 6, -5), (14, 3, -9))):
        a0, b0 = np.array(a0, float), np.array(b0, float)
        ab = b0 - a0
        t = np.clip(((EX - a0[0]) * ab[0] + (EY - a0[1]) * ab[1] + (EZ - a0[2]) * ab[2]) / (ab @ ab), 0, 1)
        dd = np.sqrt((EX - a0[0] - ab[0] * t) ** 2 + (EY - a0[1] - ab[1] * t) ** 2 + (EZ - a0[2] - ab[2] * t) ** 2)
        fl = (dd < 2.0 * (1 - t) + 0.4) & ~body
        o |= fl
        c[fl] = TEAL
        lit[fl] = True
    # the tube in its top
    tb = (np.sqrt((EX - 1.5) ** 2 + (EZ - 1.0) ** 2) < 1.3) & (EY > 20) & (EY < 36)
    o |= tb
    c[tb] = GLASS
    lit[tb] = True
    cap = tb & (EY > 32.5)
    c[cap] = CAP
    lit[cap] = False
    # the puddle round its base
    pd = (EY < 0.5) & (np.sqrt(EX ** 2 + EZ ** 2) < 10.5 + np.sin(np.arctan2(EZ, EX) * 5) * 1.5) & ~body
    o |= pd
    c[pd] = TEAL_L
    lit[pd] = True
    return o, c, lit, (ex[0] - v / 2, ey[0] - v / 2, ex[0] - v / 2), v


def egg_meshes():
    o, c, lit, origin, v = egg()
    out = []
    for m in (o & ~lit, o & lit):
        mt = np.where(m, 1, G.EMPTY).astype(np.int8)
        saved = (G.V, G.X0, G.Y0, G.Z0)
        G.V, G.X0, G.Y0, G.Z0 = v, origin[0], origin[1], origin[2]
        out.append(G.mesh(mt, c))
        G.V, G.X0, G.Y0, G.Z0 = saved
    return out


# ---------------------------------------------------------------- write
def mesh_mask(mask):
    mt = np.where(mask, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, GX0, GY0, GZ0
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


def write(path, groups):
    blob = io.BytesIO()
    blob.write(struct.pack('>iii', 0x44524D43, 1, len(groups)))
    for (name, parent, pivot), quads in groups:
        nb = name.encode()
        blob.write(struct.pack('>H', len(nb)) + nb)
        blob.write(struct.pack('>i6f', parent, *pivot, 0, 0, 0))
        blob.write(struct.pack('>i', len(quads)))
        for corners, key in quads:
            u, v = ((key % 64) + 0.5) / 64, ((key // 64) + 0.5) / 64
            flat = []
            for c in corners:
                flat += [float(c[0]), float(c[1]), float(c[2]), u, v]
            blob.write(struct.pack('>20f', *flat))
    open(path, 'wb').write(blob.getvalue())


ORDER = [BODY, HEAD, JAW, TAIL, FLUKES, FIN_L, FIN_R, TUBES]
PARENT = {BODY: -1, HEAD: 0, JAW: 1, TAIL: 0, FLUKES: 3, FIN_L: 0, FIN_R: 0, TUBES: 0}


def main():
    G.palette.clear()
    main_g, glow_g = [], []
    for g in ORDER:
        m = grp == g
        main_g.append(((NAMES[g], PARENT[g], PIVOTS[g]), mesh_mask(m & ~glow)))
        glow_g.append(((NAMES[g], PARENT[g], PIVOTS[g]), mesh_mask(m & glow)))
    write(os.path.join(A, 'models', 'entity', 'siltcurrent.bin'), main_g)
    write(os.path.join(A, 'models', 'entity', 'siltcurrent_glow.bin'), glow_g)
    eq, eg = egg_meshes()
    write(os.path.join(A, 'models', 'entity', 'siltcurrent_egg.bin'), [(('egg', -1, (0, 12, 0)), eq)])
    write(os.path.join(A, 'models', 'entity', 'siltcurrent_egg_glow.bin'), [(('egg', -1, (0, 12, 0)), eg)])
    print('egg quads', len(eq), 'glow', len(eg))
    print('quads', sum(len(q) for _, q in main_g), 'glow', sum(len(q) for _, q in glow_g), 'palette', len(G.palette))
    assert len(G.palette) <= 64 * 64
    tex = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % 64, i // 64), c + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'siltcurrent.png'))
    allq = [([c - np.array([0, 20, 6]) for c in cs], k) for _, qs in main_g + glow_g for cs, k in qs]
    eggq = [([cc - np.array([0, 16, 0]) for cc in cs], k) for cs, k in eq + eg]
    views = [(G.render(eggq, 200, 10, scale=7.0), 'egg'), (G.render(eggq, 120, 20, scale=7.0), 'egg back'), (G.render(allq, 270, 6, scale=2.8), 'side'), (G.render(allq, 215, 16, scale=2.8), 'front three-quarter'),
             (G.render(allq, 120, 25, scale=2.8), 'back three-quarter'), (G.render(allq, 180, 4, scale=2.8), 'front')]
    sheet = Image.new('RGB', (360 * len(views), 440), (40, 44, 50))
    d = ImageDraw.Draw(sheet)
    for i, (im, lab) in enumerate(views):
        sheet.paste(im, (360 * i, 20))
        d.text((360 * i + 6, 4), lab, fill=(230, 230, 230))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'silt_preview.png'))


if __name__ == '__main__':
    main()
