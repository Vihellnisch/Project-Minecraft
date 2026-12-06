"""Blubbering Toad (T-01-23-04), voxel-sculpted after its Limbus sprites (_ref/toad: the part atlas sprites/bluetoad_idle.png and the
assembled idle/broken sprites in wiki/; reference only, all made here): a huge squat boulder of a toad, rough charcoal rock with lighter
rims round its stone plates and little square pits; a ridge of blue crystal warts down its back; a deep socket on each side of its head
holding a bulging blue resin eye (black slit pupil in a cyan rim, a pale yellow glint, a white shine); a sad frown of a mouth lined
with blue resin, blue drool hanging from it; short thin front legs with splayed toes and folded back haunches.

Model px (V = 0.5 px voxels), its nose toward -z, its feet at y 0. Two meshes share the groups and animations: blubbering_toad.bin
(everything unlit) and blubbering_toad_glow.bin (eyes, warts, lip, drool, tongue tip: drawn full bright).
Groups: body (root), jaw (on body, hinged behind the mouth corners), tear (the drool, on jaw), tongue_1..6 (a chain on jaw, lying in
the mouth), eye_l / eye_r (on body, free: they fly out on resin cords the renderer draws from the sockets),
ooze_l / ooze_r (resin pouring from an empty socket: the renderer draws them only once that eye is broken), leg_fl, leg_fr, leg_bl, leg_br.
Also writes tools/blockbench/blubbering_toad.geo.json + .png (1 px cubes, same bones) for Blockbench.
Run: python tools/gen_toad_model.py   (preview: run-tour/gifs/toad_preview.png)
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.argv = [sys.argv[0], '--no-preview']
import gen_onesin_model as G
import gen_silt_model as S

HERE = os.path.dirname(os.path.abspath(__file__))
A = G.A
V = 0.5
GX0, GY0, GZ0 = -24.0, -1.0, -30.0
xs = np.arange(GX0, 24.0, V) + V / 2
ys = np.arange(GY0, 36.0, V) + V / 2
zs = np.arange(GZ0, 32.0, V) + V / 2
X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')

# ---------------------------------------------------------------- palette (from the atlas)
ROCK = (0x50, 0x4E, 0x55)
ROCK_D = (0x42, 0x40, 0x47)
ROCK_L = (0x5C, 0x5A, 0x62)
RIM = (0x7A, 0x78, 0x80)
CREASE = (0x16, 0x15, 0x19)
PIT_D = (0x12, 0x11, 0x14)
PIT_L = (0x96, 0x94, 0x9C)
BELLY = (0x36, 0x35, 0x3A)
RESIN = (0x23, 0x40, 0xC0)
RESIN_D = (0x1A, 0x2E, 0x8F)
RESIN_DD = (0x12, 0x1E, 0x66)
CYAN = (0x8F, 0xD8, 0xF0)
GOO = (0x0B, 0x12, 0x36)
PUPIL = (0x05, 0x06, 0x0C)
GLINT = (0xF2, 0xE8, 0xA6)
WHITE = (0xF6, 0xF8, 0xFF)

NAMES = ['body', 'jaw', 'tear', 'tongue_1', 'tongue_2', 'tongue_3', 'tongue_4', 'tongue_5', 'tongue_6',
         'eye_l', 'eye_r', 'ooze_l', 'ooze_r', 'leg_fl', 'leg_fr', 'leg_bl', 'leg_br']
GI = {n: i + 1 for i, n in enumerate(NAMES)}
PARENT = {'body': None, 'jaw': 'body', 'tear': 'jaw', 'tongue_1': 'jaw', 'tongue_2': 'tongue_1', 'tongue_3': 'tongue_2',
          'tongue_4': 'tongue_3', 'tongue_5': 'tongue_4', 'tongue_6': 'tongue_5', 'eye_l': 'body',
          'eye_r': 'body', 'ooze_l': 'body', 'ooze_r': 'body', 'leg_fl': 'body', 'leg_fr': 'body',
          'leg_bl': 'body', 'leg_br': 'body'}
PIVOTS = {'body': (0, 14, 3)}

grp = np.zeros(X.shape, np.int8)
col = np.zeros(X.shape + (3,), np.uint8)
glow = np.zeros(X.shape, bool)
noshade = np.zeros(X.shape, bool)       # flat colours (eye details): skip the baked light


def ell(c, r, p=2.0):
    return (np.abs(X - c[0]) / r[0]) ** p + (np.abs(Y - c[1]) / r[1]) ** p + (np.abs(Z - c[2]) / r[2]) ** p


def seg(a, b):
    a, b = np.array(a, float), np.array(b, float)
    ab = b - a
    t = np.clip(((X - a[0]) * ab[0] + (Y - a[1]) * ab[1] + (Z - a[2]) * ab[2]) / max(1e-9, ab @ ab), 0, 1)
    d = np.sqrt((X - a[0] - ab[0] * t) ** 2 + (Y - a[1] - ab[1] * t) ** 2 + (Z - a[2] - ab[2] * t) ** 2)
    return d, t


def capsule(a, b, ra, rb):
    d, t = seg(a, b)
    return d < ra + (rb - ra) * t


def noise(seed, k=5, f=(0.08, 0.3)):
    r = np.random.default_rng(seed)
    n = np.zeros(X.shape)
    for _ in range(k):
        d = r.normal(size=3)
        d /= np.linalg.norm(d)
        n += np.sin((X * d[0] + Y * d[1] + Z * d[2]) * r.uniform(*f) + r.uniform(0, 6.3)) / k
    return n


def shell(occ):
    return occ & ~(np.roll(occ, -1, 0) & np.roll(occ, 1, 0) & np.roll(occ, -1, 1) & np.roll(occ, 1, 1) & np.roll(occ, -1, 2) & np.roll(occ, 1, 2))


def paint(mask, g, c, lit=False):
    grp[mask] = GI[g]
    col[mask] = c
    glow[mask] = lit


def hash1(ix, iy, iz, seed):
    h = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (seed * 2654435761)
    h = (h ^ (h >> 13)) * 1274126177
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def unit(v):
    v = np.array(v, float)
    return v / np.linalg.norm(v)


# ---------------------------------------------------------------- the body: a squat boulder, stepped stone plates on its outline
plates = noise(1, 6, (0.12, 0.32))
step = np.round(plates * 1.6) / 1.6                # terraces: flat-faced lumps like the sprite's angular outline
lump = step * 0.055 + noise(7, 4, (0.3, 0.6)) * 0.012
core = ell((0, 16, 3), (16.5, 15.5, 20), 2.25) < 1 + lump
head = ell((0, 15.5, -9), (15, 13.5, 13), 2.25) < 1 + lump
hump = ell((0, 21.5, 6), (12.5, 10.5, 14)) < 1 + lump
haunch = np.zeros(X.shape, bool)
for sx in (1, -1):
    haunch |= ell((sx * 12.5, 9.5, 13), (6.8, 8.2, 10)) < 1 + lump
toad = (core | head | hump | haunch) & (Y > 2.5)
# the highest the rock reaches over each column: the socket rims must not rise above it (they read as horns)
_top = np.where(toad.any(1, keepdims=True), np.argmax(np.cumsum(toad[:, ::-1, :], 1) > 0, 1)[:, None, :], 0)
toad_raw_top = (np.arange(len(ys))[None, :, None] > (len(ys) - 1 - _top))
paint(toad, 'body', ROCK)

# ---------------------------------------------------------------- the mouth: a cavity, the jaw cut under a frowning line
def mouth_y(x):
    return 12.6 - 0.026 * x ** 2               # the frown: high at the middle, down at the corners


my = mouth_y(X)
JAW_Z = -3.0
cavity = (ell((0, 11.6, -11), (10.5, 2.6, 10.5)) < 1) & toad
grp[cavity] = 0
front = (grp == GI['body']) & (Z < JAW_Z) & (Y < my) & (np.abs(X) < 15.5)
grp[front] = GI['jaw']
gap = (grp > 0) & (Z < JAW_Z) & (np.abs(Y - my) < 0.3) & (np.abs(X) < 15.5)
grp[gap] = 0
MOUTH_GAP = gap.copy()
PIVOTS['jaw'] = (0, 10.0, JAW_Z)

# ---------------------------------------------------------------- eye sockets and eyes
EYES = {}
for sx, side in ((-1, 'l'), (1, 'r')):        # the game turns it round: -x is its own left
    d = unit((sx * 1.0, 0.32, -0.42))
    # march out of the body from inside the head to find the socket's mouth
    p = np.array([sx * 6.0, 21.0, -9.5]) + 0.0
    occ = grp > 0
    for _ in range(200):
        q = p + d * 0.25
        i, j, k = ((q - [GX0, GY0, GZ0]) / V).astype(int)
        if not occ[i, j, k]:
            break
        p = q
    S0 = p
    R = 5.6
    C = S0 - d * 0.6                      # the globe sits half out of the socket
    up = unit(np.array([0, 1.0, 0]) - d * d[1])
    sd = np.cross(up, d)                  # sideways on the eye
    if sd[2] > 0:
        sd = -sd                          # make sd point toward its nose (-z)
    EYES[side] = (C, d, up, sd, R, S0)
    rel = np.stack([X - C[0], Y - C[1], Z - C[2]], -1)
    a = rel @ d
    rr = np.sqrt(np.maximum(0, (rel ** 2).sum(-1) - a ** 2))
    # carve the socket: a deep round hole, a raised rim ring round its mouth
    hole = (rr < R + 0.7) & (a > -R - 1.2) & (a < 8)
    grp[hole & (grp == GI['body'])] = 0
    rim = (np.sqrt((rr - (R + 1.3)) ** 2 + (a + 0.9) ** 2) < 1.0) & (grp == 0)
    near = toad.copy()
    for _ in range(3):
        near = near | np.roll(near, 1, 0) | np.roll(near, -1, 0) | np.roll(near, 1, 1) | np.roll(near, -1, 1) | np.roll(near, 1, 2) | np.roll(near, -1, 2)
    near &= ell((0, 16, 3), (16.5, 15.5, 20), 2.25) < 1.6
    paint(rim & ~hole & near & ~toad_raw_top, 'body', RIM)
    # the eye
    ball = (np.sqrt((rel ** 2).sum(-1)) < R)
    paint(ball, 'eye_' + side, RESIN, lit=True)
    u_ = rel @ up
    s_ = rel @ sd
    rho = rr / R
    ang = np.arctan2(u_, s_)
    outer = ball & (rho > 0.72) & (a > 0)
    col[outer] = RESIN_D
    streak = outer & (np.abs(np.sin(ang * 11)) > 0.82)
    col[streak] = RESIN_DD
    col[ball & (a <= 0)] = RESIN_DD
    inner = ball & (rho < 0.5) & (a > 0) & (np.abs(np.sin(ang * 14)) > 0.88)
    col[inner] = RESIN_D
    lens = (np.abs(s_) / (0.30 * R)) ** 1.3 + (np.abs(u_) / (0.62 * R)) ** 1.3
    cyan = ball & (a > 0) & (lens < 1.55)
    col[cyan] = CYAN
    pupil = ball & (a > 0) & (lens < 1.0)
    col[pupil] = PUPIL
    glint = pupil & (np.abs(s_ - 0.06 * R + u_ * 0.18) < 0.33) & (np.abs(u_) < 0.42 * R)
    col[glint] = GLINT
    shine = ball & (a > 0) & ((u_ - 0.42 * R) ** 2 + (s_ - 0.38 * R) ** 2 < (0.2 * R) ** 2)
    col[shine] = WHITE
    noshade[ball] = True
    # no stalk: the eye flies out on a bundle of resin cords the renderer draws (BlubberingToadRenderer.cords), socket to eye
    PIVOTS['eye_' + side] = tuple(np.round(C, 2))

occ = grp > 0
surf = shell(occ)

# the socket lining: dark goo inside, blue resin at its lip (what shows once the eye is gone)
for side, (C, d, up, sd, R, S0) in EYES.items():
    rel = np.stack([X - C[0], Y - C[1], Z - C[2]], -1)
    a = rel @ d
    rr = np.sqrt(np.maximum(0, (rel ** 2).sum(-1) - a ** 2))
    lin = surf & (grp == GI['body']) & (rr < R + 1.5) & (a < 0.6) & (a > -R - 2.5)
    col[lin] = GOO
    lip = surf & (grp == GI['body']) & (rr > R + 0.2) & (rr < R + 1.4) & (a > -1.6) & (a < 0.3)
    col[lip] = RESIN_D

# ---------------------------------------------------------------- the rock: plates, rims, creases, pits, mottling, a darker belly
bodyish = surf & np.isin(grp, [GI['body'], GI['jaw']]) & ~(col == np.array(GOO, np.uint8)).all(-1) & ~(col == np.array(RESIN_D, np.uint8)).all(-1)
bodyish &= ~(col == np.array(RIM, np.uint8)).all(-1)
mott = noise(3, 4, (0.1, 0.28))
col[bodyish & (mott > 0.32)] = ROCK_D
col[bodyish & (mott < -0.45)] = ROCK_L
# plate edges: where the terrace level changes, a light rim on the upper plate and a dark crack under it
lvl = np.round(plates * 1.6)
for ax in range(3):
    for s_ in (-1, 1):
        nb = np.roll(lvl, s_, ax)
        hi_ = bodyish & (lvl > nb) & (np.roll(surf, s_, ax))
        lo_ = bodyish & (lvl < np.roll(lvl, s_, ax)) & (np.roll(surf, s_, ax))
        col[hi_] = RIM
        col[lo_ & ~hi_] = CREASE
# creases from the sprite: a brow arc over each socket, cheek folds down to the mouth corner, the fold behind the head,
# the haunch's outline, a fold over each front leg
CREASES = []
for sx in (1, -1):
    C = EYES['r' if sx > 0 else 'l'][0]
    for t0 in np.linspace(-0.2, 1.0, 9)[:-1]:
        t1 = t0 + 0.15
        a0 = (C[0] + sx * 1.5, C[1] + 8.6 * math.cos(t0 * 2.4 - 1.2) * 0.9, C[2] - 8.6 * math.sin(t0 * 2.4 - 1.2))
        a1 = (C[0] + sx * 1.5, C[1] + 8.6 * math.cos(t1 * 2.4 - 1.2) * 0.9, C[2] - 8.6 * math.sin(t1 * 2.4 - 1.2))
        CREASES.append((a0, a1))
    CREASES += [((sx * 13.5, 13, -14), (sx * 12.5, 8.5, -16)), ((sx * 14.5, 12, -6), (sx * 14.5, 7.5, -10)),
                ((sx * 16.5, 24, 2), (sx * 17.5, 16, 3)), ((sx * 17.5, 16, 3), (sx * 16, 8, 1.5)),
                ((sx * 17, 17, 6), (sx * 19, 11, 9)), ((sx * 19, 11, 9), (sx * 18.5, 5, 13)), ((sx * 18.5, 5, 13), (sx * 16, 3, 21)),
                ((sx * 11, 6, -9), (sx * 14, 5.5, -5)), ((sx * 9, 26, -4), (sx * 13, 23, -1))]
cr = np.zeros(X.shape, bool)
rl = np.zeros(X.shape, bool)
for a0, a1 in CREASES:
    d0, _ = seg(a0, a1)
    cr |= d0 < 0.55
    a0b = (a0[0], a0[1] - 0.8, a0[2])
    a1b = (a1[0], a1[1] - 0.8, a1[2])
    d1, _ = seg(a0b, a1b)
    rl |= d1 < 0.55
cr2 = bodyish & cr & (np.abs(X) > 6)
col[bodyish & rl & ~cr & (np.abs(X) > 6)] = RIM
col[cr2] = CREASE
# square pits on a 1 px lattice, dark and light
ix, iy, iz = np.floor(X).astype(np.int64), np.floor(Y).astype(np.int64), np.floor(Z).astype(np.int64)
hv = hash1(ix, iy, iz, 5)
col[bodyish & (hv < 0.022)] = PIT_D
col[bodyish & (hv > 0.988)] = PIT_L
noshade[bodyish & ((hv < 0.022) | (hv > 0.988))] = True

# ---------------------------------------------------------------- the mouth's lining, lip and drool
inside = surf & (grp > 0) & (cavity | np.roll(cavity, 1, 1) | np.roll(cavity, -1, 1) | np.roll(cavity, 1, 2) | np.roll(cavity, -1, 2)
                             | np.roll(cavity, 1, 0) | np.roll(cavity, -1, 0))
cutface = surf & np.isin(grp, [GI['body'], GI['jaw']]) & (Z < JAW_Z + 0.5) & (np.abs(Y - my) < 1.0) & (np.abs(X) < 15.5)
col[inside] = GOO
# the mouth closed: its slit filled with dark goo (on the body, so the jaw still swings clear of it)
shut = MOUTH_GAP & ~cavity
paint(shut, 'body', GOO)
noshade[shut] = True
lipm = surf & (grp == GI['jaw']) & (my - Y < 1.5) & (my - Y > 0) & ~inside
col[lipm] = RESIN
glow[lipm] = True
lipt = surf & (grp == GI['jaw']) & (my - Y < 0.8) & (my - Y > 0.3) & ~inside & (np.abs(X) < 11)
col[lipt] = CYAN
noshade[lipm] = True
# upper edge: a dark crease line over the mouth
upm = surf & (grp == GI['body']) & (Y - my < 0.9) & (Y - my > 0) & (Z < JAW_Z) & ~inside
col[upm] = CREASE
# the drool off the frown, toad's right of centre as in the sprite
occ = grp > 0
DX = -6.0
dy0 = mouth_y(DX) - 0.6
ii = int((DX - GX0) / V)
jj = int((dy0 - GY0) / V)
fz = zs[np.argmax(occ[ii, jj, :])]
TEAR_TOP = (DX, dy0, fz - 0.3)
strand = capsule(TEAR_TOP, (DX, dy0 - 6.5, fz - 0.6), 0.55, 0.45)
drop = ((X - DX) ** 2 + (Y - (dy0 - 7.3)) ** 2 + (Z - (fz - 0.6)) ** 2) < 1.15 ** 2
paint((strand | drop) & (grp == 0), 'tear', RESIN, lit=True)
col[(strand | drop) & (grp == GI['tear']) & (X > DX + 0.1) & (Y > dy0 - 7.6)] = CYAN
noshade[strand | drop] = True
PIVOTS['tear'] = TEAR_TOP

# ---------------------------------------------------------------- the tongue: six links lying in the mouth, tip forward
TZ = np.linspace(-3.0, -17.0, 7)
for k in range(6):
    z0, z1 = TZ[k], TZ[k + 1]
    w = 4.6 - k * 0.35
    link = (np.abs(X) / w) ** 2 + ((Y - 10.1) / 1.35) ** 2 < 1
    link &= (Z <= z0) & (Z > z1)
    m = link & (grp == 0) & (ell((0, 11.6, -11), (10.5, 2.6, 10.5)) < 1.25)
    name = 'tongue_%d' % (k + 1)
    paint(m, name, RESIN_D)
    col[m & (Y > 10.8)] = RESIN
    col[m & (np.abs(X) < 0.6) & (Y > 10.6)] = RESIN_DD          # its middle groove
    if k == 5:
        tip = m & (Z < z1 + 1.6)
        col[tip] = CYAN
        glow[tip] = True
    PIVOTS[name] = (0, 10.1, float(z0))

# ---------------------------------------------------------------- warts: a crystal ridge down its back, smaller rows beside it
occ = grp > 0


def top_y(x, z):
    i = int((x - GX0) / V)
    k = int((z - GZ0) / V)
    colm = occ[i, :, k]
    return ys[np.nonzero(colm)[0].max()] if colm.any() else None


def wart(x, z, w, h, tilt):
    y0 = top_y(x, z)
    if y0 is None:
        return
    y0 -= 0.6
    dyw = Y - y0
    sh = (np.abs(X - x - dyw * tilt) + np.abs(Z - z + dyw * 0.25)) < w * (1 - dyw / h)
    m = sh & (dyw > -1.5) & (dyw < h)
    m &= ~((grp > 0) & (grp != GI['body']))
    paint(m, 'body', RESIN, lit=True)
    col[m & (dyw > h * 0.45)] = CYAN
    col[m & (dyw < 0.2)] = RESIN_D
    col[m & (dyw > 0) & (X - x - dyw * tilt > w * 0.15) & (dyw < h * 0.45)] = RESIN_D
    noshade[m] = True


for z in (-15, -9.5, -4, 1.5, 7, 12.5, 18, 23):
    wart(0.0, z, 2.3, 2.4, 0.0)
for sx in (1, -1):
    for z in (-6.5, -0.5, 5.5, 11.5, 17):
        wart(sx * 7.0, z + (1.5 if sx < 0 else 0), 1.5, 1.8, sx * 0.35)

# ---------------------------------------------------------------- ooze: resin pouring from an empty socket (drawn once broken)
ooze_m = []
for side, (C, d, up, sd, R, S0) in EYES.items():
    base = C - up * (R * 0.75) + d * 0.6
    m = np.zeros(X.shape, bool)
    for k, (off, ln, rad) in enumerate(((-1.6, 6.5, 1.0), (0.4, 9.0, 1.25), (2.1, 5.0, 0.9))):
        a0 = base + sd * off
        a1 = a0 + np.array([0, -ln, 0]) + d * 0.6
        m |= capsule(a0, a1, rad, rad * 1.1)
        m |= ((X - a1[0]) ** 2 + (Y - a1[1]) ** 2 + (Z - a1[2]) ** 2) < (rad * 1.35) ** 2
    sheet = capsule(base - sd * 2.4, base + sd * 2.6, 1.3, 1.3)
    m = (m | sheet) & (grp == 0)
    paint(m, 'ooze_' + side, RESIN, lit=True)
    ooze_m.append(m)
    PIVOTS['ooze_' + side] = tuple(np.round(base, 2))

# ---------------------------------------------------------------- legs: thin front legs with splayed toes, folded back legs
occ = grp > 0
for sx, nm in ((-1, 'leg_fl'), (1, 'leg_fr')):
    hip = (sx * 8.5, 6.5, -10.0)
    foot = (sx * 10.0, 0.9, -13.0)
    m = capsule(hip, foot, 2.0, 1.45)
    for ang in (-55, -20, 15, 50):
        a = math.radians(ang)
        tip = (foot[0] + sx * math.sin(a) * 3.4, 0.55, foot[2] - math.cos(a) * 3.4)
        m |= capsule(foot, tip, 0.75, 0.6)
        m |= ((X - tip[0]) ** 2 + (Y - 0.6) ** 2 + (Z - tip[2]) ** 2) < 0.95 ** 2
    m &= (Y > 0) & ~occ
    paint(m, nm, ROCK_D)
    PIVOTS[nm] = hip
for sx, nm in ((-1, 'leg_bl'), (1, 'leg_br')):
    hip = (sx * 13.5, 9.0, 14.0)
    knee = (sx * 17.0, 4.0, 9.0)
    foot = (sx * 16.0, 0.9, 6.0)
    m = capsule(hip, knee, 4.2, 3.2) | capsule(knee, foot, 2.4, 1.6)
    for ang in (-60, -25, 10, 45):
        a = math.radians(ang)
        tip = (foot[0] + sx * math.sin(a) * 4.2, 0.55, foot[2] - math.cos(a) * 4.2)
        m |= capsule(foot, tip, 0.85, 0.65)
        m |= ((X - tip[0]) ** 2 + (Y - 0.6) ** 2 + (Z - tip[2]) ** 2) < 1.0 ** 2
    m &= (Y > 0) & ~occ
    paint(m, nm, ROCK_D)
    PIVOTS[nm] = hip
legs = np.isin(grp, [GI[n] for n in ('leg_fl', 'leg_fr', 'leg_bl', 'leg_br')])
occ = grp > 0
surf = shell(occ)
col[legs & surf & (hash1(ix, iy, iz, 9) < 0.03)] = PIT_D
col[legs & (Y < 1.3) & (np.isin(grp, [GI['leg_fl'], GI['leg_fr'], GI['leg_bl'], GI['leg_br']]))] = ROCK

# ---------------------------------------------------------------- baked light: normals from blurred occupancy, four levels
f = occ.astype(np.float32)
for _ in range(3):
    for ax in range(3):
        f = (np.roll(f, 1, ax) + f + np.roll(f, -1, ax)) / 3
gx, gy, gz = np.gradient(f)
nrm = -np.stack([gx, gy, gz], -1)
nrm /= np.linalg.norm(nrm, axis=-1, keepdims=True) + 1e-6
LIGHT = unit((-0.45, 0.8, -0.4))
lam = nrm @ LIGHT
levels = np.array([0.62, 0.8, 1.0, 1.16])
li = np.clip(((lam + 0.55) / 1.5 * 4).astype(int), 0, 3)
belly = surf & (nrm[..., 1] < -0.55) & np.isin(grp, [GI['body'], GI['jaw']]) & (col == np.array(ROCK, np.uint8)).all(-1)
col[belly] = BELLY
sh = surf & ~noshade & ~glow
col[sh] = np.clip(col[sh].astype(np.float32) * levels[li[sh]][:, None], 0, 255).astype(np.uint8)
# the ooze and drool: lit resin, cyan where the light catches it, darker underneath
for m in ooze_m:
    om = m & surf
    col[om & (lam > 0.5)] = CYAN
    col[om & (lam < -0.1)] = RESIN_D
# glow parts get two levels only, so they read as lit resin
gs = surf & glow & ~noshade
col[gs] = np.clip(col[gs].astype(np.float32) * np.where(lam[gs] > 0, 1.08, 0.86)[:, None], 0, 255).astype(np.uint8)


# ---------------------------------------------------------------- write
def mesh_mask(mask):
    mt = np.where(mask, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, GX0, GY0, GZ0
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


def geo_export():
    """1 px cubes per bone for Blockbench (x negated: Blockbench flips x on import)."""
    T = 64
    bones = []
    for n in NAMES:
        m = grp == GI[n]
        nx_, ny_, nz_ = (s_ // 2 for s_ in m.shape)
        o = m[:nx_ * 2, :ny_ * 2, :nz_ * 2].reshape(nx_, 2, ny_, 2, nz_, 2)
        filled = o.sum(axis=(1, 3, 5)) >= 3
        cc = col[:nx_ * 2, :ny_ * 2, :nz_ * 2].reshape(nx_, 2, ny_, 2, nz_, 2, 3)
        mm = o[..., None]
        cnt = np.maximum(1, o.sum(axis=(1, 3, 5)))[..., None]
        avg = (cc * mm).sum(axis=(1, 3, 5)) / cnt
        # snap the average to the nearest palette colour already used
        pal = np.array(sorted(G.palette, key=G.palette.get), np.float32)
        flat = avg.reshape(-1, 3)
        idx = np.argmin(((flat[:, None, :] - pal[None]) ** 2).sum(-1), axis=1) if filled.any() else np.zeros(len(flat), int)
        snapped = pal[idx].reshape(avg.shape).astype(np.uint8)
        saved = (G.V, G.X0, G.Y0, G.Z0)
        G.V, G.X0, G.Y0, G.Z0 = 1.0, GX0, GY0, GZ0
        bx = G.boxes(np.where(filled, 1, G.EMPTY).astype(np.int8), snapped)
        G.V, G.X0, G.Y0, G.Z0 = saved
        cubes = []
        for lo, hi, key in bx:
            face = {'uv': [key % T, key // T], 'uv_size': [1, 1]}
            cubes.append({'origin': [-hi[0], lo[1], lo[2]], 'size': [hi[0] - lo[0], hi[1] - lo[1], hi[2] - lo[2]],
                          'uv': {fn: dict(face) for fn in ('north', 'south', 'east', 'west', 'up', 'down')}})
        pv = PIVOTS[n]
        bone = {'name': n, 'pivot': [-float(pv[0]), float(pv[1]), float(pv[2])], 'cubes': cubes}
        if PARENT[n]:
            bone['parent'] = PARENT[n]
        bones.append(bone)
    out = os.path.join(HERE, 'blockbench')
    json.dump({'format_version': '1.12.0', 'minecraft:geometry': [{'description': {'identifier': 'geometry.blubbering_toad', 'texture_width': T,
               'texture_height': T, 'visible_bounds_width': 5, 'visible_bounds_height': 4, 'visible_bounds_offset': [0, 1, 0]}, 'bones': bones}]},
              open(os.path.join(out, 'blubbering_toad.geo.json'), 'w'))
    Image.open(os.path.join(A, 'textures', 'entity', 'blubbering_toad.png')).save(os.path.join(out, 'blubbering_toad.png'))
    print('blockbench cubes', sum(len(b['cubes']) for b in bones))


CORD_COLOURS = (RESIN_DD, RESIN_D, RESIN, CYAN)      # palette slots 0..3 (BlubberingToadRenderer.CORD_UV draws the cords with them)


def main():
    G.palette.clear()
    for c in CORD_COLOURS:
        G.pidx(c)
    main_g, glow_g = [], []
    for n in NAMES:
        m = grp == GI[n]
        p = -1 if PARENT[n] is None else NAMES.index(PARENT[n])
        main_g.append(((n, p, PIVOTS[n]), mesh_mask(m & ~glow)))
        glow_g.append(((n, p, PIVOTS[n]), mesh_mask(m & glow)))
    S.write(os.path.join(A, 'models', 'entity', 'blubbering_toad.bin'), main_g)
    S.write(os.path.join(A, 'models', 'entity', 'blubbering_toad_glow.bin'), glow_g)
    print('quads', sum(len(q) for _, q in main_g), 'glow', sum(len(q) for _, q in glow_g), 'palette', len(G.palette))
    assert len(G.palette) <= 64 * 64
    tex = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % 64, i // 64), c + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'blubbering_toad.png'))
    if '--no-geo' not in sys.argv[1:] and os.environ.get('TOAD_GEO', '1') == '1':
        geo_export()
    skip = {'ooze_l', 'ooze_r'}
    allq = [([c - np.array([0, 15, 0]) for c in cs], k) for (h, qs) in main_g + glow_g if h[0] not in skip for cs, k in qs]
    broken = [([c - np.array([0, 15, 0]) for c in cs], k) for (h, qs) in main_g + glow_g if h[0] not in ('eye_l',) for cs, k in qs]
    ref = Image.open(os.path.join(HERE, '..', '_ref', 'toad', 'wiki', 'idle.jpg')).convert('RGB')
    ref.thumbnail((360, 420))
    views = [(ref, 'Limbus (reference)'), (G.render(allq, 235, 14, scale=6.0), 'three-quarter'), (G.render(allq, 270, 4, scale=6.0), 'side'),
             (G.render(allq, 180, 6, scale=6.0), 'front'), (G.render(allq, 60, 25, scale=6.0), 'back three-quarter'),
             (G.render(broken, 235, 14, scale=6.0), 'left eye broken')]
    sheet = Image.new('RGB', (360 * len(views), 440), (40, 44, 50))
    dr = ImageDraw.Draw(sheet)
    for i, (im, lab) in enumerate(views):
        sheet.paste(im, (360 * i, 20))
        dr.text((360 * i + 6, 4), lab, fill=(230, 230, 230))
    out = os.path.join(HERE, '..', 'run-tour', 'gifs', 'toad_preview.png')
    sheet.save(out)
    print('preview', out)


if __name__ == '__main__':
    main()
