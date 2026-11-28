"""Fourth Match Flame (Scorched Girl's E.G.O) art and data, after LobCorp's sprites (_ref/scorched/lobcorp/ego, reference only,
all made here):
  fourth_match_cannon.bin  the cannon: a ribbed grey barrel at the back, a plated block, a charred section scribbled white, the
                           hexagonal muzzle block with its red ring round the bore; a bent match-wood handle on top and a grip
                           below (item units, the muzzle toward -z, centred in the 16-unit box)
  fourth_match_gift.bin    the gift: a match held in the teeth (head px, out of the mouth toward -z, its head at (0, 0.2, -5.6))
  textures/entity/fourth_match.png   their palette (one texel per colour)
The suit (FourthMatchSuitModel, two layers like the Magic Bullet suit): an L Corp black suit with the white shirt and red tie
on the body, black gloves; over it a thin white jacket (open front, lapels, sleeves to the wrist, short panels below the waist)
burnt with black and grey scribbles, thickest above the hands, round its edges and toward the hem. Black trousers with darker
marks, black shoes. Also 32x32 icons, the display pedestal, item and
block JSON, the Extraction recipes, lang. Previews: run-tour/gifs/fourth_match_preview.png. Run: python tools/gen_scorched_gear.py"""
import io
import json
import math
import os
import random
import struct
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.argv = [sys.argv[0], '--no-preview']
import gen_onesin_model as G   # the voxel mesher and palette (his voxels aren't used)
import gen_dreaming_gear as DG
from gen_dreaming_gear import Sheet, box_faces, paint_face, plate, mix, jit, save, wjson, outline, icon, OUT

HERE = os.path.dirname(os.path.abspath(__file__))
A, D = DG.A, DG.D
T = 64
G.palette.clear()

GREY, GREY_L, GREY_D, GREY_DD = (0xB4, 0xB6, 0xBA), (0xD4, 0xD6, 0xDA), (0x7C, 0x7E, 0x86), (0x3E, 0x40, 0x46)
CHAR, CHAR_L, SCRIB = (0x1A, 0x18, 0x1C), (0x2C, 0x2A, 0x30), (0xE6, 0xE4, 0xE0)
WOOD, WOOD_D, WOOD_L = (0x5A, 0x3A, 0x22), (0x3A, 0x24, 0x14), (0x7A, 0x52, 0x30)
RED, RED_D, RED_L = (0xC0, 0x24, 0x24), (0x7A, 0x12, 0x14), (0xE8, 0x5A, 0x2C)
BLACK, BLACK_L, BLACK_D = (0x1E, 0x1E, 0x24), (0x34, 0x34, 0x3E), (0x0E, 0x0E, 0x12)
WHITE = (0xF2, 0xF0, 0xEE)


def scribble(n, seed, size=128):
    """White looping scribble strokes on black (as her body and the cannon's charred barrel)."""
    r = random.Random(seed)
    im = Image.new('L', (size, size), 0)
    d = ImageDraw.Draw(im)
    for _ in range(n):
        cx, cy, a, s = r.uniform(0, size), r.uniform(0, size), r.uniform(0, 2 * math.pi), r.uniform(5, 20)
        pts = []
        for _k in range(r.randint(6, 18)):
            a += r.uniform(-1.4, 1.4)
            cx += math.cos(a) * s * 0.35
            cy += math.sin(a) * s * 0.35
            pts.append((cx % size, cy % size))
        for p, q in zip(pts, pts[1:]):
            if abs(p[0] - q[0]) < size / 2 and abs(p[1] - q[1]) < size / 2:
                d.line([p, q], fill=r.randint(170, 255), width=1)
    return np.asarray(im, np.float32) / 255


# ---------------------------------------------------------------- the cannon (voxels, 0.25 units), after the sprite
# The sprite (256 px, side view, muzzle to the right) maps to item units at ~7.9 px a unit, the barrel's axis at y 0: from the
# back, a rounded light cap, the dark slate barrel with grooves running along it under an angled light plate, a dark collar,
# the charred section (grey streaks along it) with a light plate over its top and an angled one under it, a second collar,
# then the big muzzle block (an octagon in profile, wider than the barrel), the red ring on each side face like a lens, the
# bore in its front. A near-black wooden handle leans up and back off the first collar; a dark wooden grip leans down and
# forward under the charred section. Everything inked with a dark outline, as LobCorp draws it.
V = 0.25
X0, Y0, Z0 = -4.5, -9.5, -15.0
xs = np.arange(X0, 4.5, V) + V / 2
ys = np.arange(Y0, 9.5, V) + V / 2
zs = np.arange(Z0, 15.5, V) + V / 2
X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
SLATE, SLATE_D = (0x56, 0x58, 0x5E), (0x36, 0x38, 0x3E)
PLATE, PLATE_L, PLATE_D = (0xB8, 0xBA, 0xBE), (0xD6, 0xD8, 0xDC), (0x8C, 0x8E, 0x94)
INK = (0x16, 0x16, 0x1A)
DWOOD, DWOOD_L, BWOOD, BWOOD_D = (0x22, 0x18, 0x12), (0x34, 0x26, 0x1C), (0x4A, 0x32, 0x22), (0x30, 0x20, 0x16)


def tube(a, b, r):
    a, b = np.array(a, float), np.array(b, float)
    d = b - a
    t = np.clip(((X - a[0]) * d[0] + (Y - a[1]) * d[1] + (Z - a[2]) * d[2]) / (d @ d), 0, 1)
    return (X - a[0] - d[0] * t) ** 2 + (Y - a[1] - d[1] * t) ** 2 + (Z - a[2] - d[2] * t) ** 2 < r * r


def zx(px):
    """A sprite x (px) to item z (the back at +14, the muzzle toward -z)."""
    return 14.0 - (px - 26) / 7.9


def cannon():
    col = np.zeros(X.shape + (3,), np.uint8)
    occ = np.zeros(X.shape, bool)
    ink_ok = np.zeros(X.shape, bool)          # parts that get the inked outline

    def put(sel, c, ink=True):
        nonlocal occ
        occ |= sel
        col[sel] = c
        ink_ok[sel] = ink

    ax, ay = np.abs(X), np.abs(Y)
    rr = np.hypot(X, Y * 1.0)
    # the back cap (rounded) and the grooved slate barrel
    cap = (Z <= zx(26)) & (Z > zx(38)) & (ax < 2.6) & (ay < 2.9) & (ax ** 2 / 2.6 ** 2 + ((Z - zx(32)) / 1.2) ** 2 < 1.6)
    put(cap, PLATE_L)
    bar = (Z <= zx(38)) & (Z > zx(100)) & (ax < 2.9) & (ay < 3.0)
    put(bar, SLATE)
    groove = bar & (np.abs(((Y + 3.0) % 1.2) - 0.6) < 0.13)                         # grooves along the barrel
    put(groove, SLATE_D, False)
    # the angled plate over it (both sides and the top): its back edge slants, further back at the bottom
    back_edge = zx(62) + (Y + 3.0) / 6.0 * (zx(80) - zx(62))
    pl = (Z <= back_edge) & (Z > zx(100)) & (ax < 3.3) & (ay < 3.35) & ~bar
    put(pl & ((ax >= 2.9) | (ay >= 3.0)), PLATE)
    put(pl & (Y > 2.0) & (ax >= 2.9) & (Z < zx(91)) & (Z > zx(97)) & (Y < 2.6), RED, False)   # its red tag
    # the first collar
    c1 = (Z <= zx(100)) & (Z > zx(107)) & (ax < 3.2) & (ay < 3.25)
    put(c1, SLATE_D)
    # the charred section: grey, streaked along its length
    ch = (Z <= zx(107)) & (Z > zx(172)) & (ax < 2.8) & (ay < 2.9)
    put(ch, (0x5C, 0x5A, 0x5E), False)
    rnd = np.random.default_rng(5)
    lines = rnd.random((64, 6)) * [1, 1, 1, 1, 1, 1]
    streak = np.zeros(X.shape, np.float32)
    for k in range(70):
        y0, x0, z0, ln, b = rnd.uniform(-3, 3), rnd.uniform(-3, 3), rnd.uniform(zx(172), zx(107)), rnd.uniform(1.5, 5), rnd.uniform(0.5, 1)
        on_side = (np.abs(Y - y0) < 0.13) & (np.abs(Z - z0) < ln / 2)
        on_top = (np.abs(X - x0) < 0.13) & (np.abs(Z - z0) < ln / 2)
        streak = np.maximum(streak, np.where(on_side | on_top, b, 0))
    put(ch & (streak > 0.75), (0xC8, 0xC6, 0xC4), False)
    put(ch & (streak > 0) & (streak <= 0.75), (0x8E, 0x8C, 0x90), False)
    # the plates over the charred section: one along the top (its front corner cut), one angled under it with a red tag
    top = (Z <= zx(138)) & (Z > zx(165)) & (Y > 0.6) & (Y < 3.3) & (ax < 3.15) & ~ch
    put(top, PLATE)
    up_cut = (Z <= zx(138)) & (Z > zx(165)) & (Y > 0.6) & (Y < 3.3) & (ax < 3.15) & ((ax >= 2.8) | (Y >= 2.9))
    put(up_cut & (Z > zx(165) + (Y - 0.6) * 0.5), PLATE)
    lo_back = zx(122) + (-Y - 0.2) * (zx(146) - zx(122)) / 3.0                       # the lower plate's slanted back edge
    low = (Z <= np.minimum(lo_back, zx(122))) & (Z > zx(165)) & (Y < -0.2) & (Y > -3.4) & (ax < 3.15) & ((ax >= 2.8) | (Y <= -2.9))
    put(low, PLATE)
    put(low & (ax >= 2.8) & (Z < zx(154)) & (Z > zx(160)) & (Y < -0.9) & (Y > -2.4), RED_D, False)
    # the second collar
    c2 = (Z <= zx(170)) & (Z > zx(179)) & (ax < 3.2) & (ay < 3.3)
    put(c2, SLATE_D)
    # the muzzle block: an octagon in profile (y, z), its corners notched, wider than the barrel
    zc, zh, yh = (zx(180) + zx(246)) / 2, (zx(180) - zx(246)) / 2, 4.4
    dz, dy = np.abs(Z - zc), np.abs(Y)
    octo = (dz < zh) & (dy < yh) & (dz + dy < zh + yh - 1.6)
    notch = (dy > yh - 1.3) & (np.abs(dz - zh * 0.62) < 0.45)                       # the notches in its top and bottom
    muz = octo & ~notch & (ax < 3.6)
    put(muz, PLATE)
    put(muz & (ax >= 3.35) & (np.abs(Y) < 0.12) & (np.abs(Z - zc) > 2.4), PLATE_D, False)   # panel lines on the sides
    # the red ring on each side face (a lens), the bore in front
    rl = np.hypot(Y, Z - zc)
    side = muz & (ax >= 3.35)
    put(side & (rl < 2.35) & (rl >= 1.95), RED, False)
    put(side & (rl < 1.95) & (rl >= 1.75), INK, False)
    put(side & (rl < 1.75), PLATE_L, False)
    put(muz & (ax >= 3.35) & (rl < 2.6) & (rl >= 2.35), RED_D, False)
    bore = (np.hypot(X, Y) < 1.6) & (Z <= zx(246) + 2.5)
    occ &= ~bore
    put((np.hypot(X, Y) < 1.6) & (Z > zx(246) + 2.5) & (Z <= zx(246) + 2.75), INK, False)
    put(muz & (Z <= zx(246) + 0.25) & (np.hypot(X, Y) >= 1.6) & (np.hypot(X, Y) < 2.1), RED, False)   # a red rim round the bore
    put(muz & (np.abs(X) < 0.3) & (Y > yh - 0.6) & (Z > zc + zh - 2.0) & (Z < zc + zh - 1.2), RED, False)  # a small red mark on top
    # the wood: a thick near-black handle leaning up and back, a dark grip leaning down and forward
    hd = tube((0, 2.6, zx(116)), (0, 7.4, zx(100)), 1.35) | (((X / 1.5) ** 2 + ((Y - 8.0) / 1.5) ** 2 + ((Z - zx(96)) / 1.7) ** 2) < 1)
    put(hd & ~occ, DWOOD)
    gp = tube((0, -2.8, zx(150)), (0, -7.6, zx(176)), 1.3) | tube((0, -7.6, zx(176)), (0, -8.6, zx(171)), 1.25)
    put(gp & ~occ, BWOOD)
    put(gp & (np.floor(Y * 2.5 + Z * 1.5) % 3 == 0) & occ, BWOOD_D, False)
    put(hd & (np.floor(Y * 2 - Z) % 4 == 0) & occ, DWOOD_L, False)
    # the ink: an outline where the profile (y, z) or the plan (x, z) meets the air, on the inked parts
    def nb_empty(a1, a2):
        e = np.zeros(X.shape, bool)
        for ax_ in (a1, a2):
            for s in (-1, 1):
                sh = np.roll(occ, s, ax_)
                edge = [slice(None)] * 3
                edge[ax_] = 0 if s == 1 else -1
                sh[tuple(edge)] = False
                e |= ~sh
        return e
    surface_x = occ & ~(np.roll(occ, 1, 0) & np.roll(occ, -1, 0))
    surface_y = occ & ~(np.roll(occ, 1, 1) & np.roll(occ, -1, 1))
    inked = ink_ok & ((surface_x & nb_empty(1, 2)) | (surface_y & nb_empty(0, 2)))
    col[inked] = INK
    occ[col.sum(-1) == 0] = False
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, X0, Y0, Z0
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


def box(lo, hi, colour):
    """A box's six faces (winding as DreamingMesh wants), all one colour."""
    key = G.pidx(colour)
    lo, hi = np.array(lo, float), np.array(hi, float)
    out = []
    for d in range(3):
        for s in (-1, 1):
            u, w = [a for a in range(3) if a != d]
            dc = hi[d] if s == 1 else lo[d]
            corners = []
            for uu, ww in ((lo[u], lo[w]), (hi[u], lo[w]), (hi[u], hi[w]), (lo[u], hi[w])):
                q = np.zeros(3)
                q[d], q[u], q[w] = dc, uu, ww
                corners.append(q)
            nrm = np.zeros(3)
            nrm[d] = s
            tl, tr, br, bl = corners
            if np.dot(np.cross(bl - tl, tr - tl), nrm) < 0:
                tl, tr, br, bl = tl, bl, br, tr
            out.append(([tl, tr, br, bl], key))
    return out


def transform(quads, scale, offset):
    return [([c * scale + np.array(offset) for c in cs], key) for cs, key in quads]


def write(path, quads):
    blob = io.BytesIO()
    blob.write(struct.pack('>iii', 0x44524D43, 1, 1))
    nb = b'main'
    blob.write(struct.pack('>H', len(nb)) + nb)
    blob.write(struct.pack('>i6f', -1, 0, 0, 0, 0, 0, 0))
    blob.write(struct.pack('>i', len(quads)))
    for corners, key in quads:
        u, v = ((key % T) + 0.5) / T, ((key // T) + 0.5) / T
        flat = []
        for c in corners:
            flat += [float(c[0]), float(c[1]), float(c[2]), u, v]
        blob.write(struct.pack('>20f', *flat))
    open(path, 'wb').write(blob.getvalue())


# ---------------------------------------------------------------- the match drawn out as a blade (Strike the Match)
# After Yi Sang's 4th Match Flame in Limbus: a slim, jagged blade of charcoal, glowing ember cracks and edges, burning at the
# tip; the burnt match's stick as its grip, the charred head as the pommel. Built along -z from the grip, then moved so the grip
# sits where the cannon's grip is in the item box (so the hand holds it the same).
def blade():
    BV = 0.25
    bx0, by0, bz0 = -1.75, -1.75, -24.0
    bxs = np.arange(bx0, 1.75, BV) + BV / 2
    bys = np.arange(by0, 1.75, BV) + BV / 2
    bzs = np.arange(bz0, 8.0, BV) + BV / 2
    BX, BY, BZ = np.meshgrid(bxs, bys, bzs, indexing='ij')
    col = np.zeros(BX.shape + (3,), np.uint8)
    occ = np.zeros(BX.shape, bool)
    rnd = np.random.default_rng(11)
    # the blade: from the guard (z 0) to the point (z -22), jagged along both edges, thin
    L = 22.0
    u = np.clip(-BZ / L, 0, 1)                                     # 0 at the guard, 1 at the point
    jag = np.interp(-BZ, np.linspace(0, L, 40), rnd.uniform(-0.28, 0.28, 40))
    half = (0.95 - 0.55 * u ** 0.8) * (1 - np.clip((u - 0.86) / 0.14, 0, 1) ** 1.2) + jag * (1 - u * 0.4)
    bl = (BZ <= 0) & (BZ > -L) & (np.abs(BX) < np.maximum(half, 0)) & (np.abs(BY) < 0.3 + 0.12 * (1 - u))
    occ |= bl
    col[bl] = (0x1A, 0x18, 0x1C)
    # ember: the edges glow, more toward the point; cracks of fire through the charcoal
    edge = bl & (np.abs(BX) > np.maximum(half, 0) - 0.3)
    col[edge & (u > 0.25)] = (0xF0, 0x6A, 0x22)
    col[edge & (u > 0.6)] = (0xFF, 0xA8, 0x48)
    crack = np.zeros(BX.shape, bool)
    for k in range(14):
        z0 = rnd.uniform(-L + 1, -1.5)
        x0, x1 = rnd.uniform(-0.6, 0.6), rnd.uniform(-0.6, 0.6)
        ln = rnd.uniform(1.0, 3.0)
        t = np.clip((BZ - z0) / -ln, 0, 1)
        on = (BZ <= z0) & (BZ > z0 - ln) & (np.abs(BX - (x0 + (x1 - x0) * t)) < 0.14)
        crack |= on
    col[bl & crack & (np.abs(BY) >= 0.12)] = (0xE0, 0x52, 0x1C)
    col[bl & (u > 0.92)] = (0xFF, 0xD0, 0x7A)                      # the white-hot point
    # a rough charred guard, the stick as the grip (dark wood, charred), the burnt head as the pommel
    guard = (BZ > 0) & (BZ <= 0.75) & (np.abs(BX) < 1.25) & (np.abs(BY) < 0.65)
    occ |= guard
    col[guard] = (0x24, 0x20, 0x22)
    grip = (BZ > 0.75) & (BZ <= 5.5) & (np.abs(BX) < 0.48) & (np.abs(BY) < 0.48)
    occ |= grip
    col[grip] = (0x46, 0x2E, 0x1E)
    col[grip & (np.floor(BZ * 2.5) % 3 == 0)] = (0x2C, 0x1C, 0x12)
    head = ((BX / 0.9) ** 2 + (BY / 0.9) ** 2 + ((BZ - 6.3) / 1.05) ** 2) < 1
    occ |= head
    col[head] = (0x5A, 0x16, 0x14)
    col[head & (BY > 0.35)] = (0x2A, 0x10, 0x10)
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = BV, bx0, by0, bz0
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


def blade_mesh(grip_item):
    """The blade, its grip's middle moved onto the cannon's grip point (item units)."""
    q = transform(blade(), 1.0, np.array(grip_item) - np.array([0, 0, 3.1]))
    write(os.path.join(A, 'models', 'entity', 'fourth_match_blade.bin'), q)
    print('blade quads', len(q), 'grip at', np.round(grip_item, 2))


def mark_icon():
    im = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    px = im.load()
    for i in range(10):
        px[5 + i // 2, 16 - i] = WOOD_L + (255,)
        px[6 + i // 2, 16 - i] = WOOD + (255,)
    for y in range(3, 8):
        for x in range(8, 13):
            if (x - 10) ** 2 + (y - 5) ** 2 <= 5:
                px[x, y] = (RED_L if y < 5 else RED) + (255,)
    for y in range(0, 3):
        px[10, y] = (0xFF, 0xC0, 0x50, 255)
    px[9, 1] = px[11, 1] = (0xFF, 0x80, 0x30, 255)
    save(DG.outline_n(im), 'textures', 'mob_effect', 'match_mark.png')


def meshes():
    can = cannon()
    pts = np.array([c for q, _ in can for c in q])
    lo, hi = pts.min(0), pts.max(0)
    centre = (lo + hi) / 2
    can = transform(can, 1.0, 8 - centre)
    write(os.path.join(A, 'models', 'entity', 'fourth_match_cannon.bin'), can)
    blade_mesh(np.array([0, -5.2, -3.35]) + 8 - centre)
    print('cannon quads', len(can), 'size', np.round(hi - lo, 2), 'grip top in item units', np.round(np.array([0, -2.6, 2.4]) + 8 - centre, 2))
    gift = box((-0.35, -0.35, -4.9), (0.35, 0.35, 0.6), WOOD_L) + box((-0.6, -0.45, -6.2), (0.6, 0.75, -4.9), RED) + box((-0.5, -0.55, -6.0), (0.5, -0.45, -5.0), RED_D)
    write(os.path.join(A, 'models', 'entity', 'fourth_match_gift.bin'), gift)
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), c + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'fourth_match.png'))
    print('palette', len(G.palette))
    sheet = Image.new('RGB', (1080, 360), (60, 60, 70))
    for k, (yaw, pitch) in enumerate(((90, 10), (210, 20), (300, -10))):
        sheet.paste(G.render([([c - np.array([8, 6, 8]) for c in cs_], key) for cs_, key in can], yaw, pitch, scale=9), (360 * k, 0))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'fourth_match_preview.png'))


# ---------------------------------------------------------------- the suit, the full outfit (ScorchedGearClient.createSuit)
# Under: a black suit on the player's shell (the white shirt, the red tie, the lapels' grey edges, two buttons; black gloves).
# Over: the long white coat on the shoulders: a wide drape off each arm hanging past the hand and its back falling to the
# knees, burnt with black and grey scribble marks, thickest above the hands, at the hem and along its edges, fading upward. Layer 1 is the
# 128x64 layout at 2x (256x128); the trousers (layer 2) are plain black with black shoes on the 64x64 layout at 2x.
def streak_map(seed, n, w=256, h=128):
    """White streaks running down, on black: 0..1."""
    r = random.Random(seed)
    m = np.zeros((h, w), np.float32)
    for _ in range(n):
        x, y0, ln, b = r.randrange(w), r.randrange(h), r.randint(4, 22), r.uniform(0.55, 1.0)
        for k in range(ln):
            y = (y0 + k) % h
            m[y, x] = max(m[y, x], b * (1 - abs(k - ln / 2) / (ln / 2 + 0.5) * 0.5))
            if r.random() < 0.12:
                x = (x + r.choice((-1, 1))) % w
    return m


STR = streak_map(3, 2600)
SC = STR[:64, :64]
LINE = (0x5C, 0x5C, 0x66)
GLOVE, GLOVE_L = (0x12, 0x12, 0x16), (0x2A, 0x2A, 0x32)


class Sheet2:
    def __init__(self, w, h):
        self.im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        self.px = self.im.load()
        self.w, self.h = w, h

    def put(self, x, y, c, a=255):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[x, y] = tuple(c) + (a,)


SCR = scribble(650, 21, 256)      # looping scribble marks (0..1), for the coat's burns
SCR2 = scribble(550, 22, 256)


def coat_px(face, fx, fy, W, H, gx, gy, ragged=True, burn=1.0):
    """The coat: white, burnt with black and grey scribble marks that build up low down (above the hands, at the hem) and along
    its edges, thinning and fading as they climb; the hem a little ragged (None = cut out)."""
    t = fy / max(1, H - 1)
    if ragged:
        cut = (math.sin(fx * 1.7 + gx * 0.3) * 0.5 + math.sin(fx * 0.63 + 1.3) * 0.5) * 1.4 + 1.6
        if fy >= H - cut:
            return None
    edge = max(0.0, 1 - min(fx, W - 1 - fx) / 4) if face in ('front', 'back', 'left', 'right') else 0.0
    amount = burn * min(1.0, 0.1 + max(0.0, (t - 0.12) / 0.75) ** 1.1 + edge * (0.3 + 0.6 * t))   # how burnt here
    dark = SCR[(gy + fy) % 256, (gx + fx) % 256]
    grey = SCR2[(gy + fy + 37) % 256, (gx + fx + 91) % 256]
    # only the strongest strokes show where it's barely burnt, all of them where it's badly burnt
    if dark > 1.0 - amount * 0.5 and amount > 0.35:
        return jit(mix((0x3A, 0x38, 0x3C), (0x10, 0x10, 0x14), amount), 3)          # black marks
    if grey > 1.0 - amount * 0.55 and amount > 0.08:
        return jit(mix((0xA8, 0xA6, 0xAA), (0x6A, 0x68, 0x6E), amount), 3)          # grey marks
    base = mix((0xEE, 0xEC, 0xE8), (0xB4, 0xB2, 0xB4), amount * 0.85)               # the white cloth, greyer where burnt
    return jit(mix(base, (0xB0, 0xAE, 0xB2), 0.12 if face in ('left', 'right') else 0.0), 2)


def torso(name, fx, fy, W, H):
    c = DG.cloth(BLACK, BLACK_L, BLACK_D, fx, fy, W, H)
    if name != 'front':
        return c
    mid = W / 2 - 0.5
    dx = abs(fx - mid)
    if fy <= 9 and dx <= 3.4 - fy * 0.32:
        return (RED if fy < 8 else RED_D) if dx < 0.8 and fy >= 1 else WHITE   # the shirt, the red tie
    if fy <= 11 and abs(dx - (4.0 - fy * 0.32)) < 0.6:
        return LINE                                   # the lapels' edges
    if fy > 9 and abs(fx - mid) < 0.6:
        return LINE if fy < H - 1 else c              # the front edge
    if fy in (12, 16) and abs(fx - (mid - 2)) < 0.6:
        return (0x66, 0x66, 0x70)                     # buttons
    if fy == 18 and 2 <= fx <= 5 or fy == 18 and W - 6 <= fx <= W - 3:
        return LINE                                   # the pocket flaps
    return c


def arm(name, fx, fy, W, H):
    if name == 'bottom' or fy >= H - 6:
        return GLOVE_L if name == 'front' and fy == H - 6 else GLOVE      # black gloves
    return DG.cloth(BLACK, BLACK_L, BLACK_D, fx, fy, W, H)


def leg(name, fx, fy, W, H):
    """The trousers: black, with darker scribble marks (burns), most toward the hems; black shoes."""
    if name == 'bottom':
        return BLACK_D
    if fy >= H - 6:
        if fy == H - 6:
            return OUT
        return BLACK_L if fy == H - 5 and name == 'front' else jit(BLACK_D, 2)   # the shoes
    c = DG.cloth((0x2A, 0x2A, 0x30), (0x3A, 0x3A, 0x42), (0x1C, 0x1C, 0x22), fx, fy, W, H)
    t = fy / max(1, H - 7)
    off = {'front': 0, 'back': 40, 'left': 80, 'right': 120, 'top': 160}.get(name, 0)
    v = SCR[(fy + 60) % 256, (fx + off) % 256]
    if v > 0.5 and v * (0.35 + t * 0.65) > 0.3:
        return jit((0x0C, 0x0C, 0x0E), 2)                     # darker marks
    return c


def burn_px(fx, fy, W, H, gx, gy, t0, t1, edge=0.0, ragged=False):
    """The jacket's white cloth, burnt with black and grey scribbles: more the lower down the whole jacket (t0..t1 is where this
    face sits in it, 0 at the collar, 1 at the hem or the cuffs) and the nearer an edge; the hem a little ragged."""
    t = t0 + fy / max(1, H - 1) * (t1 - t0)
    if ragged:
        cut = (math.sin(fx * 1.7 + gx * 0.3) * 0.5 + math.sin(fx * 0.63 + 1.3) * 0.5) * 1.2 + 1.3
        if fy >= H - cut:
            return None
    amount = min(1.0, 0.42 + max(0.0, t / 0.85) ** 1.1 * 0.6 + edge * (0.3 + 0.5 * t))
    dark = SCR[(gy + fy) % 256, (gx + fx) % 256]
    grey = SCR2[(gy + fy + 37) % 256, (gx + fx + 91) % 256]
    if dark > 1.0 - amount * 0.55 and amount > 0.3:
        return jit(mix((0x3A, 0x38, 0x3C), (0x10, 0x10, 0x14), amount), 3)          # black marks
    if grey > 1.0 - amount * 0.65 and amount > 0.08:
        return jit(mix((0x8E, 0x8C, 0x92), (0x56, 0x54, 0x5A), amount), 3)          # grey marks
    return jit(mix((0xDA, 0xD8, 0xD6), (0x92, 0x90, 0x96), amount * 0.9), 3)       # the white cloth, gone grey with soot


def side_edge(fx, W, reach=4):
    return max(0.0, 1 - min(fx, W - 1 - fx) / reach)


def armour():
    S = Sheet2(256, 128)
    # ---- step 1, the suit under it all: a black suit, the white shirt, the red tie; black sleeves, black gloves
    for n, f in box_faces(0, 0, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: torso(n, fx, fy, W, H))
    for (u, v) in ((96, 0), (96, 16)):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n: arm(n, fx, fy, W, H))

    # ---- step 2, the jacket over it
    def jacket(n, fx, fy, W, H, f):
        gx, gy = f[0] * 2, f[1] * 2
        if n == 'bottom':
            return None
        if n == 'top':
            return burn_px(fx, fy, W, H, gx, gy, 0, 0.05)
        if n == 'front':
            half = 2.8 - fy * 0.05                                    # open down the front, a little narrower lower down
            d = abs(fx - (W / 2 - 0.5)) - half
            if d < 0:
                return None
            return burn_px(fx, fy, W, H, gx, gy, 0, 0.62, edge=max(0.0, 1 - d / 3.5))
        return burn_px(fx, fy, W, H, gx, gy, 0, 0.62, edge=side_edge(fx, W, 2) * 0.4)
    for n, f in box_faces(24, 0, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: jacket(n, fx, fy, W, H, f))
    for u in (48, 56):                                                # the lapels, their edges burnt
        for n, f in box_faces(u, 0, 2, 5, 1).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: burn_px(fx, fy, W, H, f[0] * 2, f[1] * 2, 0, 0.25, edge=0.6 if n == 'front' else 0.2))
    # the panels below the waist (the hem ragged, burnt the most)
    for (u, v, w, h, d) in ((0, 16, 8, 6, 1), (24, 16, 1, 6, 4), (40, 16, 1, 6, 4), (0, 32, 2, 6, 1), (8, 32, 2, 6, 1)):
        for n, f in box_faces(u, v, w, h, d).items():
            if n == 'bottom':
                continue
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: burn_px(fx, fy, W, H, f[0] * 2, f[1] * 2, 0.64, 1.0,
                                                                     edge=side_edge(fx, W, 3) * 0.5, ragged=n not in ('top',)))
    # the sleeves, down to the wrist: burnt the most just above the hands, fading up the arm
    for (u, v) in ((64, 0), (64, 16)):
        for n, f in box_faces(u, v, 4, 9, 4).items():
            if n == 'bottom':
                paint_face(S, f, lambda fx, fy, W, H: jit((0x24, 0x24, 0x28), 2))   # inside the cuff
                continue
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: burn_px(fx, fy, W, H, f[0] * 2, f[1] * 2, 0.0 if n != 'top' else 0, 1.0 if n != 'top' else 0.05,
                                                                     edge=0.25 if fy >= H - 3 else 0.0))
    save(S.im, 'textures', 'models', 'armor', 'fourth_match_layer_1.png')
    S = Sheet()
    for (u, v) in ((0, 16), (16, 48)):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n: leg(n, fx, fy, W, H))
    plate(S, 0, 32, 4, 2, 5, BLACK_D, BLACK_L, (0x04, 0x04, 0x06), edge=(0x02, 0x02, 0x04))
    save(S.im, 'textures', 'models', 'armor', 'fourth_match_layer_2.png')


# ---------------------------------------------------------------- icons (32x32)
def setp(px, x, y, c):
    if 0 <= x < 32 and 0 <= y < 32:
        px[int(x), int(y)] = c + (255,)


def match_icon(burnt):
    im = icon()
    px = im.load()
    for i in range(20):
        x, y = 6 + i * 0.9, 26 - i * 0.9
        for d in (0, 1):
            c = (0x2A, 0x26, 0x24) if burnt and i > 11 else (WOOD_L if i % 3 else WOOD)
            setp(px, x + d, y, c)
    cx, cy = 25, 7
    for y in range(cy - 3, cy + 4):
        for x in range(cx - 3, cx + 4):
            if (x - cx) ** 2 + (y - cy) ** 2 <= 9:
                setp(px, x, y, (0x22, 0x20, 0x22) if burnt else (RED_L if y < cy else RED))
    if burnt:
        for k in range(5):
            setp(px, cx - 2 + k, cy - 4 - (k % 2), (0x8A, 0x86, 0x84))   # a curl of ash
    return outline(im)


def ashes_icon():
    im = icon()
    px = im.load()
    r = random.Random(4)
    for y in range(14, 28):
        for x in range(5, 27):
            d = ((x - 16) / 11) ** 2 + ((y - 27) / 11) ** 2
            if d < 1 and r.random() < 0.95:
                v = r.random()
                c = mix((0x5A, 0x58, 0x5A), (0xC8, 0xC4, 0xC0), v)
                if d < 0.25 and r.random() < 0.25:
                    c = RED_L                                   # embers still glowing
                setp(px, x, y, c)
    return outline(im)


def cannon_icon():
    im = icon()
    px = im.load()
    # along the diagonal: back barrel (bottom-left) to the hex muzzle (top-right)
    for t in range(0, 26):
        x, y = 3 + t * 0.95, 27 - t * 0.75
        w = 3 if t < 8 else 3 if t < 18 else 4
        for k in range(-w, w + 1):
            c = GREY if t < 8 else (CHAR if (t + k) % 3 else SCRIB) if t < 13 else GREY_L if t < 17 else GREY
            if abs(k) == w:
                c = GREY_DD
            setp(px, x + k * 0.55, y + k * 0.7, c)
    for k in range(-2, 3):
        setp(px, 27 + k * 0.55, 7 + k * 0.7, RED)
    for i in range(6):
        setp(px, 13 + i * 0.3, 21 + i, WOOD)                    # the grip
        setp(px, 14 + i * 0.3, 21 + i, WOOD_D)
    for i in range(5):
        setp(px, 16 + i, 11 - (i > 2), WOOD)                    # the handle
    return outline(im)


def gift_icon():
    im = icon()
    px = im.load()
    for i in range(14):
        setp(px, 9 + i, 22 - i * 0.5, WOOD_L)
        setp(px, 9 + i, 23 - i * 0.5, WOOD)
    for y in range(12, 18):
        for x in range(21, 27):
            if (x - 23.5) ** 2 + (y - 14.5) ** 2 <= 7:
                setp(px, x, y, RED_L if y < 14 else RED)
    for y in range(4, 12):                                     # the flame
        w = (12 - y) * 0.35 if y < 9 else 1.4
        for x in range(int(23.5 - w), int(23.5 + w) + 1):
            setp(px, x, y, (0xFF, 0xE0, 0x70) if abs(x - 23.5) < w * 0.5 else (0xFF, 0x90, 0x30))
    return outline(im)


def coat_icon():
    im = icon()
    px = im.load()
    for y in range(5, 28):
        for x in range(4, 28):
            body = 9 <= x <= 22
            arm = (x < 9 and x >= 4 and y < 22) or (x > 22 and x <= 27 and y < 22)
            if not (body or arm) or (y < 7 and body and 13 <= x <= 18):
                continue
            c = BLACK if body else mix(BLACK_L, (0xB0, 0xAE, 0xAC), SC[y, x])
            if body and abs(x - 15.5) <= max(0, 3 - (y - 5) * 0.3) and y < 15:
                c = RED if abs(x - 15.5) < 0.8 else WHITE
            if arm and y >= 20:
                c = WHITE
            setp(px, x, y, c)
    return outline(im)


def trousers_icon():
    im = icon()
    px = im.load()
    for y in range(5, 28):
        for x in range(8, 24):
            if y > 11 and 15 <= x <= 16:
                continue
            setp(px, x, y, BLACK_D if y >= 25 else BLACK if (x + y) % 5 else BLACK_L)
    return outline(im)


def pedestal():
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    r = random.Random(9)
    for y in range(32):
        for x in range(32):
            c = mix((0x16, 0x14, 0x18), (0x30, 0x2C, 0x30), r.random())
            if r.random() < 0.06:
                c = (0x8A, 0x86, 0x84)                          # ash
            if x in (0, 31) or y in (0, 31):
                c = (0x6A, 0x2A, 0x1A)                          # a scorched rim
            px[x, y] = c + (255,)
    save(im, 'textures', 'block', 'scorched_girl_display.png')
    T_ = 'projectminecraft:block/scorched_girl_display'
    wjson({'parent': 'minecraft:block/block', 'textures': {'particle': T_, 'all': T_}, 'elements': [
        {'from': [4, 0, 4], 'to': [12, 2, 12], 'faces': {f: {'texture': '#all', 'uv': uv} for f, uv in
                                                          (('down', [4, 4, 12, 12]), ('up', [4, 4, 12, 12]), ('north', [4, 14, 12, 16]),
                                                           ('south', [4, 14, 12, 16]), ('west', [4, 14, 12, 16]), ('east', [4, 14, 12, 16]))}}]},
          'models', 'block', 'scorched_girl_display.json')
    wjson({'variants': {f'facing={d}': {'model': 'projectminecraft:block/scorched_girl_display', **({'y': r_} if r_ else {})}
                        for d, r_ in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}}, 'blockstates', 'scorched_girl_display.json')


def tf(rot, tr, sc):
    return {'rotation': rot, 'translation': tr, 'scale': [sc] * 3}


def models():
    for n in ('burnt_match', 'ashes_of_warmth', 'fourth_match_gift', 'fourth_match_coat', 'fourth_match_trousers'):
        wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, 'models', 'item', n + '.json')
    wjson({'loader': 'neoforge:separate_transforms', 'base': {'parent': 'projectminecraft:item/fourth_match_cannon_3d'},
           'perspectives': {'gui': {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/fourth_match_cannon'}}}},
          'models', 'item', 'fourth_match_cannon.json')
    # the cannon (mesh centred in the item box, the muzzle toward -z): on the shoulder, pointing where you aim
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:item/fourth_match_cannon'}, 'display': {
        'thirdperson_righthand': tf([0, 0, 0], [-1.5, 3.2, -1.0], 0.7), 'thirdperson_lefthand': tf([0, 0, 0], [1.5, 3.2, -1.0], 0.7),
        'firstperson_righthand': tf([0, 4, 0], [-3.5, 1.5, -2.5], 0.5), 'firstperson_lefthand': tf([0, -4, 0], [3.5, 1.5, -2.5], 0.5),
        'ground': tf([0, 0, 0], [0, 2, 0], 0.4), 'fixed': tf([0, 90, 0], [0, 0, 0], 0.5), 'head': tf([0, 180, 0], [0, 6, 0], 0.8),
        'gui': tf([20, 120, 0], [0, 0, 0], 0.4)}}, 'models', 'item', 'fourth_match_cannon_3d.json')
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:block/scorched_girl_display'}, 'display': {
        'gui': tf([25, 200, 0], [0, -1, 0], 0.7), 'ground': tf([0, 0, 0], [0, 3, 0], 0.4), 'fixed': tf([0, 0, 0], [0, 0, 0], 0.6),
        'thirdperson_righthand': tf([75, 45, 0], [0, 2.5, 0], 0.375), 'firstperson_righthand': tf([0, 45, 0], [0, 0, 0], 0.4),
        'firstperson_lefthand': tf([0, 225, 0], [0, 0, 0], 0.4)}}, 'models', 'item', 'scorched_girl_display.json')


def recipes():
    E = ('extraction',)
    common = {'abno': 'scorched', 'beaten': False, 'color': 'E85A2C'}
    wjson({**common, 'order': 0, 'result': 'projectminecraft:fourth_match_cannon', 'observation': 4, 'pe': 200,
           'inputs': [{'item': 'projectminecraft:burnt_match', 'count': 6}, {'item': 'projectminecraft:ashes_of_warmth', 'count': 2}]}, *E, 'fourth_match_cannon.json', base=D)
    wjson({**common, 'order': 1, 'result': 'projectminecraft:fourth_match_coat', 'observation': 3, 'pe': 120,
           'inputs': [{'item': 'projectminecraft:burnt_match', 'count': 6}, {'item': 'projectminecraft:ashes_of_warmth', 'count': 1}]}, *E, 'fourth_match_coat.json', base=D)
    wjson({**common, 'order': 2, 'result': 'projectminecraft:fourth_match_trousers', 'observation': 3, 'pe': 80,
           'inputs': [{'item': 'projectminecraft:burnt_match', 'count': 5}]}, *E, 'fourth_match_trousers.json', base=D)
    wjson({**common, 'order': 3, 'result': 'projectminecraft:scorched_girl_display', 'observation': 1, 'pe': 30,
           'inputs': [{'item': 'projectminecraft:burnt_match', 'count': 2}]}, *E, 'scorched_girl_display.json', base=D)


def lang():
    p = os.path.join(A, 'lang', 'en_us.json')
    L = json.load(open(p, encoding='utf8'))
    L.update({
        'item.projectminecraft.burnt_match': 'Burnt Match',
        'item.projectminecraft.ashes_of_warmth': 'Ashes of Warmth',
        'item.projectminecraft.fourth_match_cannon': 'Fourth Match Flame',
        'item.projectminecraft.fourth_match_coat': 'Fourth Match Flame (Suit)',
        'item.projectminecraft.fourth_match_trousers': 'Fourth Match Flame (Trousers)',
        'item.projectminecraft.fourth_match_gift': 'Fourth Match Flame (Gift)',
        'block.projectminecraft.scorched_girl_display': 'Scorched Girl (Display)',
        'entity.projectminecraft.scorched_girl': 'Scorched Girl',
        'effect.projectminecraft.match_mark': 'Mark of the Match',
    })
    with open(p, 'w', encoding='utf8') as f:
        json.dump(L, f, indent=2, ensure_ascii=False)
        f.write('\n')


if __name__ == '__main__':
    meshes()
    armour()
    for n, fn in (('burnt_match', lambda: match_icon(True)), ('ashes_of_warmth', ashes_icon), ('fourth_match_cannon', cannon_icon),
                  ('fourth_match_gift', gift_icon), ('fourth_match_coat', coat_icon), ('fourth_match_trousers', trousers_icon)):
        save(fn(), 'textures', 'item', n + '.png')
    pedestal()
    mark_icon()
    models()
    recipes()
    lang()
    print('fourth match flame gear written')
