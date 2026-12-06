"""Cavernous Wailing (the Blubbering Toad's E.G.O, Hong Lu's and Sinclair's: _ref/toad/ego, reference only, all made here):
  cavernous_wailing.bin / _glow.bin   the mace, as Hong Lu and Sinclair carry it in battle: a huge maul, a long thin haft of
                     near-black knobbly rock, at its head a great boulder of the toad's rock half swallowed by glossy blue resin,
                     the resin running down the haft. Item units, held as One Sin's mace is. The glow copy: the resin (always lit).
  cavernous_wailing_gift.bin / _glow.bin   the gift (Melted Eyeball) as worn: a small melting eye stuck under the right eye like
                     a tear, a drip running off it. Head px, y up, its middle at the origin.
  textures/entity/cavernous_wailing.png  their palette.
The suit (ToadSuitModel, 128x64 laid out, painted at 2x): over a black undersuit a blue sash wound round the chest and tied at the
waist, one long tail of it hanging down the right hip, dripping; a breastplate of the toad's rock plates over the chest and
shoulders, rock tassets round the hips, rock vambraces, all studded with little blue eyes; on the right shoulder a rock pauldron
of eyes, on the left a blob of resin running down the arm; clawed black gauntlets webbed blue. The crown: a ring of the toad's
hex rock plates studded with eyes. Rock boots splaying at the toes; leggings (layer 2): black with rock plates on the thighs and
knees. Each layer has a glow copy (only the eyes and the resin), drawn at full brightness always.
Also 32x32 icons, item JSON, the Extraction recipes, lang.
Run from the project folder: python tools/gen_toad_gear.py   Preview: run-tour/gifs/toad_gear_preview.png"""
import json
import math
import os
import random
import sys

import numpy as np
from PIL import Image

sys.argv = [sys.argv[0], '--no-preview']
import gen_scorched_gear as SG
from gen_dreaming_gear import box_faces, paint_face, mix, save, wjson, outline, icon, OUT
import gen_dreaming_gear as DG

G = SG.G
HERE = os.path.dirname(os.path.abspath(__file__))
A, D = DG.A, DG.D
T = 64
rnd = random.Random(8503)

# the toad's palette (gen_toad_model / gen_toad_items)
ROCK = [(0x2E, 0x2D, 0x33), (0x3E, 0x3C, 0x43), (0x50, 0x4E, 0x55), (0x62, 0x60, 0x68)]
RIM = (0x84, 0x82, 0x8A)
CREASE = (0x14, 0x13, 0x17)
PIT = (0x10, 0x0F, 0x12)
SPARK = (0x9A, 0x98, 0xA4)
RESIN, RESIN_D, RESIN_DD, RESIN_L = (0x23, 0x40, 0xC0), (0x1A, 0x2E, 0x8F), (0x12, 0x1E, 0x66), (0x3C, 0x62, 0xE0)
CYAN, WHITE, PUPIL, GLINT = (0x8F, 0xD8, 0xF0), (0xF2, 0xF6, 0xFF), (0x05, 0x06, 0x0C), (0xF2, 0xE8, 0xA6)
SASH, SASH_L, SASH_D, SASH_DD = (0x2B, 0x47, 0xB8), (0x45, 0x68, 0xD8), (0x1C, 0x2D, 0x80), (0x12, 0x1B, 0x50)
UNDER, UNDER_L, UNDER_D = (0x18, 0x19, 0x1F), (0x26, 0x27, 0x2F), (0x0D, 0x0D, 0x11)
GLOWING = {RESIN, RESIN_D, RESIN_L, CYAN, WHITE, GLINT}


def mesh_at(occ, col, origin, v):
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = v, origin[0], origin[1], origin[2]
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


def grid(xr, yr, zr, v):
    xs, ys, zs = (np.arange(a, b, v) + v / 2 for a, b in (xr, yr, zr))
    X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
    return X, Y, Z, (xs[0] - v / 2, ys[0] - v / 2, zs[0] - v / 2)


def surface(o):
    inner = o.copy()
    for ax in range(3):
        for s in (1, -1):
            inner &= np.roll(o, s, ax)
    return o & ~inner


def rock_colour(X, Y, Z, o, seed):
    """The toad's rock over a solid: stone plates (Voronoi), lighter rims, dark creases, a few pits and sparkles, lit from above."""
    col = np.zeros(X.shape + (3,), np.uint8)
    r = np.random.default_rng(seed)
    lo, hi = np.array([X.min(), Y.min(), Z.min()]), np.array([X.max(), Y.max(), Z.max()])
    n = max(8, int(np.prod((hi - lo) / 3.2) / 40))
    seeds = r.uniform(lo, hi, (n, 3))
    pts = np.stack([X[o], Y[o], Z[o]], -1)
    d = np.linalg.norm(pts[:, None, :] - seeds[None], axis=-1)
    srt = np.sort(d, axis=-1)
    edge = srt[:, 1] - srt[:, 0]
    cell = np.argmin(d, axis=-1)
    shade = np.array([ROCK[1], ROCK[2], ROCK[3], ROCK[2]], np.uint8)[cell % 4]
    c = shade.copy()
    c[edge < 0.55] = RIM
    c[edge < 0.22] = CREASE
    h = r.random(len(cell))
    c[(edge > 1.0) & (h < 0.04)] = PIT
    c[(edge > 1.0) & (h > 0.985)] = SPARK
    col[o] = c
    return col


# ---------------------------------------------------------------- the mace
# As Hong Lu and Sinclair both carry it in battle (their SD sprites, the normal E.G.O; the card art's eye-globe staff is not it): a
# huge maul. A long, thin haft of near-black knobbly rock, a knob at its foot; at its head a great lumpy boulder of the toad's
# rock, half swallowed by a glossy blob of its blue resin (dark blotches in it, white glints), the resin running down the haft.
MV = 0.5
GRIP_Y = -24.0         # where the hand holds the haft (mace px): near its foot, a little of it behind the hand (as the M.O.B.'s)
MACE_SCALE = 1.0
HEAD_LUMPS = [(0.0, 28.0, 0.0, 7.6), (3.0, 31.5, 1.0, 5.6), (-3.6, 30.5, -1.0, 5.2), (1.0, 24.0, -2.0, 5.2), (-2.4, 25.5, 3.0, 5.4),
              (-1.0, 33.0, -2.5, 4.4), (2.5, 27.0, 3.5, 4.6)]
RESIN_C, RESIN_R = np.array([1.6, 32.0, 1.2]), 8.4


def mace_meshes():
    X, Y, Z, org = grid((-12, 12), (-32, 40), (-12, 12), MV)
    o = np.zeros(X.shape, bool)
    # the haft: thin, bent a little, knobbed, a knob of rock at its foot
    cx, cz = 0.7 * np.sin(Y * 0.08), 0.4 * np.sin(Y * 0.11 + 1)
    rad = 0.95 + 0.22 * np.sin(Y * 1.3) + 0.15 * np.sin(Y * 3.1 + 2)
    for ky in (-24.0, -15.0, -3.5, 6.0, 14.0):
        rad = rad + 0.55 * np.exp(-((Y - ky) / 0.9) ** 2)
    sq = (np.abs(X - cx) ** 3 + np.abs(Z - cz) ** 3) ** (1 / 3)
    haft = (sq < rad) & (Y > -29) & (Y < 26)
    knob = ((X - 0.3) ** 2 + (Y + 29.5) ** 2 * 1.3 + Z ** 2 < 2.1 ** 2 * (1 + 0.15 * np.sin(X * 3 + Z * 2)))
    o |= haft | knob
    # the head: a great lumpy boulder
    boulder = np.zeros(X.shape, bool)
    for (hx, hy, hz, hr) in HEAD_LUMPS:
        rough = 1 + 0.07 * np.sin(X * 2.1 + Y * 1.3) * np.sin(Z * 1.7 - Y)
        boulder |= ((X - hx) ** 2 + (Y - hy) ** 2 + (Z - hz) ** 2) < (hr * rough) ** 2
    # the resin swallowing its haft side and one flank, bulging past the rock
    dx, dy, dz = X - RESIN_C[0], Y - RESIN_C[1], Z - RESIN_C[2]
    rr = np.sqrt(dx * dx + dy * dy * 1.1 + dz * dz)
    wob = 0.45 * np.sin(np.arctan2(dz, dx) * 4 + dy * 0.6) + 0.9 * np.sin(dx * 0.7 + dz * 0.4) * np.sin(dz * 0.6 - dy * 0.5) - 0.6 * (dy < -2)
    blob = rr < RESIN_R + wob
    # it runs down over the rock in veins, and down the haft in strands winding round it, drops at their ends
    bs = surface(boulder) & ~blob
    ang = np.arctan2(Z - 0.5, X - 0.5)
    veins = bs & (np.abs(np.sin(ang * 2 + Y * 0.22 + 0.9 * np.sin(Y * 0.8 + ang * 3))) < 0.2) & (Y > 20.5) & (Y < 30)
    coat = np.zeros(X.shape, bool)
    for ph, y0 in ((0.0, 13.0), (2.4, 16.0)):
        a = ph + Y * 0.45
        px, pz = cx + np.cos(a) * (rad + 0.15), cz + np.sin(a) * (rad + 0.15)
        coat |= ((X - px) ** 2 + (Z - pz) ** 2 < 0.5 ** 2) & (Y > y0) & (Y < 24)
    drips = np.zeros(X.shape, bool)
    for (ang0, y0, ln) in ((20, 14.0, 4.0), (160, 17.0, 6.5), (300, 21.0, 3.0)):
        ar = math.radians(ang0)
        px, pz = math.cos(ar) * 1.15, math.sin(ar) * 1.15
        st = ((X - cx - px) ** 2 + (Z - cz - pz) ** 2 < 0.42 ** 2) & (Y < y0) & (Y > y0 - ln)
        dr = (X - cx - px) ** 2 + (Y - (y0 - ln)) ** 2 + (Z - cz - pz) ** 2 < 0.75 ** 2
        drips |= st | dr
    coat |= veins
    resin = blob | coat | drips
    o |= boulder | resin
    col = rock_colour(X, Y, Z, o, 11)
    # the haft near-black, flecked grey
    h = haft | knob
    dark = {ROCK[3]: ROCK[1], ROCK[2]: ROCK[1], ROCK[1]: ROCK[0], RIM: ROCK[2]}
    for src, dst in dark.items():
        m = h & np.all(col == np.array(src, np.uint8), axis=-1)
        col[m] = dst
    fleck = h & (np.sin(X * 7.1 + Y * 3.3) * np.sin(Z * 5.3 - Y * 2.1) > 0.82)
    col[fleck] = SPARK
    # the resin: glossy, lit from above, dark blotches, white glints
    ny = np.clip((Y - RESIN_C[1]) / (RESIN_R + 1), -1, 1)
    nx = np.clip(dx / (RESIN_R + 1), -1, 1)
    lam = ny * 0.8 - nx * 0.25
    rc = np.where(lam > 0.35, 0, np.where(lam < -0.35, 2, 1))
    pal = np.array([RESIN_L, RESIN, RESIN_D], np.uint8)
    col[resin] = pal[rc][resin]
    blot = resin & (np.sin(X * 0.9 + Z * 0.7) * np.sin(Y * 0.8 - X * 0.4) > 0.55) & (lam < 0.35)
    col[blot] = RESIN_DD
    surf = surface(o)
    for gx, gy, gz, gr in ((-1.5, 35.0, -6.0, 0.9), (6.5, 33.0, -2.5, 0.7), (2.0, 39.0, 2.0, 0.6)):
        col[resin & surf & ((X - gx) ** 2 + (Y - gy) ** 2 + (Z - gz) ** 2 < gr ** 2 * 4)] = WHITE
    col[(drips | coat) & (Y < 22)] = RESIN
    col[(drips & ~haft) & (np.abs(Y - np.round(Y)) < 0.3) & (Y < 12)] = CYAN
    glow = resin & o
    q = mesh_at(o, col, org, MV)
    gq = mesh_at(glow, col, org, MV)
    off = np.array([8.0, 8.0 - GRIP_Y * MACE_SCALE, 8.0])
    return SG.transform(q, MACE_SCALE, off), SG.transform(gq, MACE_SCALE, off)


# ---------------------------------------------------------------- the gift: a melted eye under the right eye
def gift_meshes():
    V = 0.25
    X, Y, Z, org = grid((-2, 2), (-5, 2), (-1.5, 1.5), V)
    rr = np.sqrt(X ** 2 + (Y * 1.1) ** 2 + (Z * 1.6) ** 2)
    blob = rr < 1.55
    drip = (np.abs(X - 0.35) < 0.28) & (np.abs(Z + 0.3) < 0.28) & (Y < -1.0) & (Y > -4.2)
    drop = (X - 0.35) ** 2 + (Y + 4.3) ** 2 + (Z + 0.3) ** 2 < 0.42 ** 2
    o = blob | drip | drop
    col = np.zeros(X.shape + (3,), np.uint8)
    col[o] = RESIN
    col[blob & (Y > 0.6)] = RESIN_L
    col[blob & (Y < -0.9)] = RESIN_D
    front = blob & (Z < -0.55)
    ring = front & (np.sqrt(X ** 2 + Y ** 2) < 1.05)
    col[ring] = CYAN
    col[front & (np.sqrt(X ** 2 + Y ** 2) < 0.8)] = RESIN_DD
    col[front & (np.abs(X) < 0.22) & (np.abs(Y) < 0.65)] = PUPIL
    col[front & (np.abs(X + 0.45) < 0.15) & (np.abs(Y - 0.45) < 0.15)] = GLINT
    col[drop] = CYAN
    return mesh_at(o, col, org, V), mesh_at(o, col, org, V)


def meshes():
    G.palette.clear()
    mace, mace_glow = mace_meshes()
    gift, gift_glow = gift_meshes()
    for name, q in (('cavernous_wailing', mace), ('cavernous_wailing_glow', mace_glow), ('cavernous_wailing_gift', gift),
                    ('cavernous_wailing_gift_glow', gift_glow)):
        SG.write(os.path.join(A, 'models', 'entity', name + '.bin'), q)
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), c + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'cavernous_wailing.png'))
    print('mace quads', len(mace), 'glow', len(mace_glow), 'gift', len(gift), 'palette', len(G.palette))
    sheet = Image.new('RGB', (1440, 420), (60, 60, 70))
    for k, (qs, yaw, pitch, sc, ctr) in enumerate(((mace, 180, 5, 5.0, (8, 26, 8)), (mace, 125, 15, 5.0, (8, 26, 8)),
                                                   (mace, 60, 10, 11.0, (8, 46, 8)),
                                                   (gift, 180, 0, 60.0, (0, -0.5, 0)))):
        ctr = np.array(ctr, float)
        sheet.paste(G.render([([c - ctr for c in cs], key) for cs, key in qs], yaw, pitch, scale=sc), (360 * k, 0))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'toad_gear_preview.png'))


# ---------------------------------------------------------------- the suit (ToadSuitModel, 128x64 laid out, painted at 2x)
def voronoi_sheet(w, h, spacing, seed):
    r = np.random.default_rng(seed)
    pts = []
    for gy in range(-1, h // spacing + 2):
        for gx in range(-1, w // spacing + 2):
            pts.append(((gx + 0.5 + r.uniform(-0.35, 0.35)) * spacing, (gy + 0.5 + r.uniform(-0.35, 0.35)) * spacing))
    pts = np.array(pts)
    yy, xx = np.mgrid[0:h, 0:w]
    best = np.full((h, w), 1e9)
    second = np.full((h, w), 1e9)
    cell = np.zeros((h, w), int)
    for i, (px, py) in enumerate(pts):
        d = np.sqrt((xx - px) ** 2 + (yy - py) ** 2)
        upd = d < best
        second = np.where(upd, best, np.minimum(second, d))
        cell = np.where(upd, i, cell)
        best = np.where(upd, d, best)
    eye = r.random(len(pts)) < 0.22
    return cell, second - best, pts, eye, r.random(len(pts))


VC, VE, VP, VEYE, VH = voronoi_sheet(256, 128, 7, 85)


def rock_px(gx, gy, eyes=True):
    """A pixel of the toad's rock plates at sheet pixel (gx, gy): plates with rims and creases, pits, some with a little eye."""
    gx, gy = int(gx) % 256, int(gy) % 128
    c, e = VC[gy, gx], VE[gy, gx]
    if e < 0.9:
        return CREASE
    px, py = VP[c]
    dx, dy = gx - px, gy - py
    if eyes and VEYE[c]:
        d = math.hypot(dx, dy)
        if d < 2.6:
            if d < 1.0:
                return PUPIL if abs(dx) < 0.6 else RESIN_DD
            if dx < -0.3 and dy < -0.3 and d < 1.8:
                return WHITE
            return RESIN if d < 1.9 else CYAN
    if e < 1.9:
        # the rim: lit along its upper left
        return RIM if (dx < 0 or dy < 0) else ROCK[1]
    base = ROCK[1 + int(VH[c] * 3) % 3]
    h = (gx * 73 + gy * 151) % 97
    if h < 3:
        return PIT
    if h > 95:
        return SPARK
    if dy > 2.5:
        return mix(base, ROCK[0], 0.5)
    return base


def sash_px(fx, fy, W, H, along):
    """The blue sash: folds running along it, lit on its upper edge."""
    t = (along * 0.9) % 1.0
    c = SASH_L if t < 0.18 else SASH_D if t > 0.75 else SASH
    if (fx * 3 + fy * 5) % 11 == 0:
        c = mix(c, SASH_DD, 0.4)
    return c


def under_px(fx, fy, W, H):
    return DG.cloth(UNDER, UNDER_L, UNDER_D, fx, fy, W, H)


def torso_under(name, fx, fy, W, H, f):
    """The undersuit: black, the sash wound diagonally round the chest twice and tied at the waist (the knot front left)."""
    if name in ('top', 'bottom'):
        return under_px(fx, fy, W, H)
    u = fx + {'front': 0, 'left': 16, 'back': 24, 'right': -8}[name]          # round the body, in 2x px
    for k, off in ((0, 0), (1, 14)):
        d = fy - ((u * 0.55 + off) % 40 - 6)
        if abs(d) < 3.2:
            if abs(d) > 2.6:
                return SASH_DD
            return sash_px(fx, fy, W, H, (u + fy) / 6)
    if 17 <= fy <= 20:
        if fy in (17, 20):
            return SASH_DD
        return sash_px(fx, fy, W, H, fx / 5)
    if name == 'front' and 4 <= fx <= 8 and 15 <= fy <= 23:
        return SASH_L if fy < 18 else SASH                                        # the knot
    return under_px(fx, fy, W, H)


def torso_plates(name, fx, fy, W, H, f):
    """The breastplate over the chest and shoulders: rock plates down to a ragged edge, resin running from the left shoulder."""
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if name == 'top':
        return rock_px(gx, gy)
    if name == 'bottom':
        return None
    edge = 11 + 2.2 * math.sin(gx * 0.7) + 1.5 * math.sin(gx * 1.9 + 1)
    # resin from the left shoulder, down the front and back (left of the player: high x)
    if name in ('front', 'back'):
        lx = fx if name == 'front' else W - 1 - fx
        for x0, ln in ((12, 9), (14, 13)):
            if abs(lx - x0) <= 0 and fy < ln:
                return CYAN if fy == ln - 1 else RESIN
    if name == 'left' and fy < 7 + (fx % 3) * 2:
        return RESIN if (fx + fy) % 5 else RESIN_L
    if fy > edge:
        return None
    if fy > edge - 1:
        return OUT
    return rock_px(gx, gy)


def tasset(name, fx, fy, W, H, f):
    """A rock tasset round the hips, its foot ragged."""
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if name in ('top', 'bottom'):
        return rock_px(gx, gy, False)
    edge = H - 1.5 - 1.5 * abs(math.sin(gx * 0.8))
    if fy > edge:
        return None
    if fy > edge - 1 or fx == 0 or fx == W - 1:
        return OUT
    return rock_px(gx, gy)


def arm_under(name, fx, fy, W, H):
    """Black sleeves, a band of the sash at the forearm, clawed black gauntlets webbed blue."""
    if name == 'top':
        return under_px(fx, fy, W, H)
    if name == 'bottom':
        return RESIN_DD
    if fy >= H - 5:
        if name in ('front', 'back') and fy >= H - 3 and fx % 3 == 1:
            return RESIN                                                          # the webbing between the claws
        return (0x0E, 0x0E, 0x12) if (fx + fy) % 5 else (0x24, 0x24, 0x2C)
    if H - 10 <= fy <= H - 8:
        return sash_px(fx, fy, W, H, (fx + fy) / 4)
    return under_px(fx, fy, W, H)


def vambrace(name, fx, fy, W, H, f):
    """Rock over the forearm (the lower half of the sleeve), its upper edge ragged."""
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if name == 'top':
        return None
    if name == 'bottom':
        return rock_px(gx, gy, False)
    edge = H * 0.5 + 1.5 * math.sin(gx * 1.1)
    if fy < edge:
        return None
    if fy < edge + 1:
        return OUT
    return rock_px(gx, gy)


def pauldron_rock(name, fx, fy, W, H, f):
    gx, gy = f[0] * 2 + fx + 31, f[1] * 2 + fy + 17
    if fx == 0 or fy == 0 or fx == W - 1 or fy == H - 1:
        return OUT
    return rock_px(gx, gy)


def pauldron_resin(name, fx, fy, W, H, f):
    """A blob of resin on the left shoulder, glossy, running over its edges."""
    if name == 'top':
        d = math.hypot(fx - W * 0.35, fy - H * 0.35)
        if d < 1.6:
            return WHITE
        return RESIN_L if d < 4 else RESIN
    if fy == H - 1 and fx % 3 == 0:
        return CYAN
    return RESIN if fy < H * 0.5 else RESIN_D


def sash_tail(name, fx, fy, W, H, f):
    """The sash's long tail down the right hip, ragged and dripping at its foot, dark crescents on it (as in its art)."""
    if name in ('top', 'bottom'):
        return SASH_D
    edge = H - 2 - 3 * abs(math.sin(fx * 1.3 + 0.5))
    if fy > edge + 2:
        return None
    if fy > edge:
        return RESIN if fx % 2 else None
    if (fy % 7 == 3) and 1 <= fx <= W - 2 and name in ('front', 'back'):
        return SASH_DD
    if fx == 0 or fx == W - 1:
        return SASH_D
    return sash_px(fx, fy, W, H, fy / 9)


def crown_band(name, fx, fy, W, H, f):
    """The crown: hex rock plates studded with eyes; its top open over the head but for a rim; its foot ragged."""
    gx, gy = f[0] * 2 + fx + 7, f[1] * 2 + fy + 3
    if name == 'top':
        if 2 < fx < W - 3 and 2 < fy < H - 3:
            return None
        return rock_px(gx, gy)
    if name == 'bottom':
        return None
    edge = H - 1 - 1.5 * abs(math.sin(gx * 0.55))
    if fy > edge:
        return None
    return rock_px(gx, gy)


def crown_spike(name, fx, fy, W, H, f):
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if fx == 0 or fx == W - 1 or fy == 0:
        return OUT
    if name == 'front' and abs(fx - W / 2 + 0.5) < 1.2 and abs(fy - H / 2) < 1.2:
        return CYAN if abs(fx - W / 2 + 0.5) > 0.6 else PUPIL
    return rock_px(gx, gy, False)


def boot(name, fx, fy, W, H, f):
    """Rock boots: dark plates speckled with light (as in its art), a cuff at the top."""
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if name == 'bottom':
        return PIT
    if name == 'top':
        return None
    if fy <= 1:
        return RIM if fy == 0 else ROCK[2]
    c = rock_px(gx + 40, gy, False)
    return mix(c, ROCK[0], 0.35) if c not in (RIM, CREASE) else c


def boot_toe(name, fx, fy, W, H, f):
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if name == 'bottom':
        return PIT
    if name == 'top':
        return rock_px(gx, gy, False)
    return OUT if fy == H - 1 else ROCK[1]


def leg_px(name, fx, fy, W, H, f):
    """The leggings: black, rock plates over the thigh and knee."""
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if name == 'bottom':
        return UNDER_D
    if name in ('front', 'right', 'left') and 2 <= fy <= 14:
        edge = 14 - 1.5 * abs(math.sin(gx * 0.9))
        if fy < edge:
            return OUT if fy == 2 or fy >= edge - 1 else rock_px(gx + 13, gy + 9)
    return under_px(fx, fy, W, H)


def glow_copy(im):
    """Only the eyes and the resin (drawn at full brightness)."""
    g = Image.new('RGBA', im.size, (0, 0, 0, 0))
    src, dst = im.load(), g.load()
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            r, gg, b, a = src[x, y]
            if a and (r, gg, b) in GLOWING:
                dst[x, y] = (r, gg, b, 255)
    return g


def armour():
    S = SG.Sheet2(256, 128)
    for n, f in box_faces(0, 0, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: torso_under(n, fx, fy, W, H, f))
    for n, f in box_faces(24, 0, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: torso_plates(n, fx, fy, W, H, f))
    for (u, v) in ((48, 0), (64, 0)):
        for n, f in box_faces(u, v, 4, 10, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: vambrace(n, fx, fy, W, H, f))
    for (u, v) in ((80, 0), (96, 0)):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n: arm_under(n, fx, fy, W, H))
    for (u, v, w, h, d) in ((0, 16, 8, 6, 1), (0, 24, 8, 6, 1), (18, 16, 1, 6, 4), (28, 16, 1, 6, 4)):
        for n, f in box_faces(u, v, w, h, d).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: tasset(n, fx, fy, W, H, f))
    for (u, v) in ((38, 16), (54, 16)):
        for n, f in box_faces(u, v, 4, 6, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: boot(n, fx, fy, W, H, f))
    for n, f in box_faces(70, 16, 5, 3, 5).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: pauldron_rock(n, fx, fy, W, H, f))
    for n, f in box_faces(90, 16, 5, 2, 5).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: pauldron_resin(n, fx, fy, W, H, f))
    for n, f in box_faces(110, 16, 3, 10, 1).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: sash_tail(n, fx, fy, W, H, f))
    for n, f in box_faces(0, 32, 8, 3, 8).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: crown_band(n, fx, fy, W, H, f))
    for n, f in box_faces(32, 32, 3, 3, 2).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: crown_spike(n, fx, fy, W, H, f))
    for n, f in box_faces(42, 32, 4, 1, 6).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: boot_toe(n, fx, fy, W, H, f))
    save(S.im, 'textures', 'models', 'armor', 'cavernous_wailing_layer_1.png')
    save(glow_copy(S.im), 'textures', 'models', 'armor', 'cavernous_wailing_layer_1_glow.png')
    S2 = DG.Sheet()
    for (u, v) in ((0, 16), (16, 48)):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S2, f, lambda fx, fy, W, H, n=n, f=f: leg_px(n, fx, fy, W, H, f))
    save(S2.im, 'textures', 'models', 'armor', 'cavernous_wailing_layer_2.png')
    save(glow_copy(S2.im), 'textures', 'models', 'armor', 'cavernous_wailing_layer_2_glow.png')
    big = S.im.resize((1024, 512), Image.NEAREST)
    big.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'toad_suit_sheet.png'))


# ---------------------------------------------------------------- icons (32x32)
def setp(px, x, y, c):
    if 0 <= x < 32 and 0 <= y < 32:
        px[int(x), int(y)] = tuple(c) + (255,)


def mace_icon():
    im = icon()
    px = im.load()
    # the haft, thin, from the bottom left (a knob at its foot)
    for i in range(0, 23):
        x, y = 3 + i * 0.8, 28 - i * 0.8
        setp(px, x, y, ROCK[1] if i % 5 else SPARK)
        setp(px, x + 1, y, ROCK[0])
    for (x, y) in ((2, 28), (3, 29), (2, 29), (3, 28)):
        setp(px, x, y, ROCK[1])
    # the boulder, the resin over its lower flank
    for y in range(32):
        for x in range(32):
            d1 = math.hypot(x - 22, y - 8.5) - 6.8 - 0.8 * math.sin(math.atan2(y - 8.5, x - 22) * 5)
            d2 = math.hypot(x - 21, y - 13.5) - 5.2 - 0.6 * math.sin(math.atan2(y - 13.5, x - 21) * 4 + 1)
            if d2 < 0:
                lam = -(y - 13.5) * 0.6 - (x - 21) * 0.3
                c = RESIN_L if lam > 1.8 else RESIN_D if lam < -1.8 else RESIN
                if (x * 7 + y * 3) % 13 == 0 and lam < 1:
                    c = RESIN_DD
                setp(px, x, y, c)
            elif d1 < 0:
                setp(px, x, y, rock_px(x * 3, y * 3, False))
    setp(px, 18, 12, WHITE)
    setp(px, 19, 12, WHITE)
    setp(px, 24, 15, WHITE)
    for k in range(4):
        setp(px, 16, 18 + k, RESIN)
    setp(px, 16, 22, CYAN)
    return outline(im)


def crown_icon():
    im = icon()
    px = im.load()
    for y in range(32):
        for x in range(32):
            if 12 <= y <= 22 and 3 <= x <= 28:
                top = 12 + 3 * abs(math.sin(x * 0.5))
                if y >= top and y <= 22 - (1 if x % 4 == 0 else 0):
                    setp(px, x, y, rock_px(x * 3, y * 3))
    for ex in (8, 16, 24):
        setp(px, ex, 17, CYAN)
        setp(px, ex + 1, 17, RESIN)
        setp(px, ex, 18, PUPIL)
    return outline(im)


def suit_icon():
    im = icon()
    px = im.load()
    for y in range(4, 30):
        for x in range(4, 28):
            sh = 4 <= y <= 10 and (x < 9 or x > 22)
            body = 8 <= x <= 23
            if not (sh or body):
                continue
            c = rock_px(x * 3, y * 3) if y < 15 or sh else UNDER
            d = y - (x * 0.55 + 6)
            if y >= 15 and abs(d) < 2:
                c = SASH_L if d < 0 else SASH
            if 21 <= y <= 22:
                c = SASH
            if y >= 23:
                c = rock_px(x * 3 + 5, y * 3)
            setp(px, x, y, c)
    for y in range(4, 11):
        setp(px, 24, y, RESIN)
        setp(px, 25, y, RESIN_L if y < 7 else RESIN)
    return outline(im)


def leggings_icon():
    im = icon()
    px = im.load()
    for y in range(3, 30):
        for x in range(7, 25):
            if y > 9 and 14 <= x <= 17:
                continue
            c = UNDER if y < 6 or y > 18 else rock_px(x * 3, y * 3)
            setp(px, x, y, c)
    return outline(im)


def boots_icon():
    im = icon()
    px = im.load()
    for x0 in (4, 17):
        for y in range(10, 27):
            for x in range(x0, x0 + 8):
                setp(px, x, y, rock_px(x * 3 + 40, y * 3))
        for x in range(x0 - 2, x0 + 11):
            setp(px, x, 27, ROCK[1])
            setp(px, x, 28, PIT)
        for x in range(x0, x0 + 8):
            setp(px, x, 10, RIM)
    return outline(im)


def models():
    for n in ('cavernous_wailing_crown', 'cavernous_wailing_suit', 'cavernous_wailing_leggings', 'cavernous_wailing_boots'):
        wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, 'models', 'item', n + '.json')
    wjson({'loader': 'neoforge:separate_transforms', 'base': {'parent': 'projectminecraft:item/cavernous_wailing_3d'},
           'perspectives': {'gui': {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/cavernous_wailing'}}}},
          'models', 'item', 'cavernous_wailing.json')
    pen = json.load(open(os.path.join(A, 'models', 'item', 'penitence_3d.json'), encoding='utf8'))
    disp = json.loads(json.dumps(pen['display']))
    # huge (a maul taller than you, as in its art): in first person smaller, its head in view
    for k, z in (('firstperson_righthand', 5), ('firstperson_lefthand', -5)):
        disp[k] = {'rotation': [0, -90 if z < 0 else 90, z], 'translation': [1.13, -0.7, 1.13], 'scale': [0.24, 0.24, 0.24]}
    # in hand as the M.O.B.'s weapon is held (smile_weapon_3d): pointing out ahead, a little of the haft's foot behind the hand
    disp['thirdperson_righthand'] = {'rotation': [0, 90, -10], 'translation': [0, 4.0, 0.94], 'scale': [0.52, 0.52, 0.52]}
    disp['thirdperson_lefthand'] = {'rotation': [0, -90, 10], 'translation': [0, 4.0, 0.94], 'scale': [0.52, 0.52, 0.52]}
    disp['ground']['scale'] = [0.3, 0.3, 0.3]
    disp['fixed']['scale'] = [0.34, 0.34, 0.34]
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:item/cavernous_wailing'}, 'display': disp},
          'models', 'item', 'cavernous_wailing_3d.json')


def recipes():
    E = ('extraction',)
    common = {'abno': 'blubbering_toad', 'beaten': True, 'color': '3C62E0'}
    gr, cw, vs = 'projectminecraft:gloom_resin', 'projectminecraft:crystal_wart', 'projectminecraft:venomous_skin'
    for order, (res, pe, ins) in enumerate((
            ('cavernous_wailing', 260, [(gr, 6), (cw, 3), (vs, 2)]),
            ('cavernous_wailing_suit', 200, [(vs, 3), (gr, 3)]),
            ('cavernous_wailing_leggings', 160, [(vs, 3), (gr, 1)]),
            ('cavernous_wailing_crown', 120, [(vs, 2), (cw, 1)]),
            ('cavernous_wailing_boots', 110, [(vs, 2)]))):
        wjson({**common, 'order': order, 'result': 'projectminecraft:' + res, 'pe': pe,
               'inputs': [{'item': i, 'count': n} for i, n in ins]}, *E, res + '.json', base=D)


def lang():
    p = os.path.join(A, 'lang', 'en_us.json')
    L = json.load(open(p, encoding='utf8'))
    L.update({
        'item.projectminecraft.cavernous_wailing': 'Cavernous Wailing',
        'item.projectminecraft.cavernous_wailing_crown': 'Cavernous Wailing (Crown)',
        'item.projectminecraft.cavernous_wailing_suit': 'Cavernous Wailing (Suit)',
        'item.projectminecraft.cavernous_wailing_leggings': 'Cavernous Wailing (Leggings)',
        'item.projectminecraft.cavernous_wailing_boots': 'Cavernous Wailing (Boots)',
        'effect.projectminecraft.tremor': 'Tremor',
        'effect.projectminecraft.blubberbubble': 'Blubberbubble',
    })
    with open(p, 'w', encoding='utf8') as f:
        json.dump(L, f, indent=2, ensure_ascii=False)
        f.write('\n')


if __name__ == '__main__':
    meshes()
    armour()
    for n, fn in (('cavernous_wailing', mace_icon), ('cavernous_wailing_crown', crown_icon), ('cavernous_wailing_suit', suit_icon),
                  ('cavernous_wailing_leggings', leggings_icon), ('cavernous_wailing_boots', boots_icon)):
        save(fn(), 'textures', 'item', n + '.png')
    models()
    recipes()
    lang()
    print('cavernous wailing gear written')
