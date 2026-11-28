"""Blind Obsession (the Siltcurrent's E.G.O, after Ishmael's: _ref/siltcurrent, reference only, all made here):
  blind_obsession.bin / _glow.bin       the anchor: a long black iron shank, a ring at the top and a short stock under it, and at
                         the foot two broad curved flukes, serrated along their inner edges with teal teeth, teal light running
                         along their edges and in cracks up the shank (the glow copy: only the teal, drawn at full brightness at
                         full Charge). Item units, centred in the item box, shank up (held as One Sin's mace is).
  blind_obsession_gift.bin / _glow.bin  the gift: a fan of six fluorescent tubes on a small black harness, worn on the back (two
                         dark and cracked teal, one broken short); body px, y up, the harness's middle at the origin.
  textures/entity/blind_obsession.png  their palette.
The suit (SiltSuitModel, 128x64 laid out, painted at 2x): Ishmael's captain's uniform: under it a black shirt and a teal tie; a long
black double-breasted coat with two rows of teal buttons, teal trim on the lapels and hems, a teal aiguillette across the chest,
a belt, teal-fringed epaulettes, teal cuffs, glowing teal cracks; a black peaked cap with a teal band and emblem; black trousers
with a teal seam, black boots. Each layer has a glow copy (only its teal) drawn at full brightness at full Charge.
Also 32x32 icons, the display pedestal, item and block JSON, the Extraction recipes, lang.
Run from the project folder: python tools/gen_silt_gear.py   Preview: run-tour/gifs/silt_gear_preview.png"""
import json
import math
import os
import random
import sys

import numpy as np
from PIL import Image

sys.argv = [sys.argv[0], '--no-preview']
import gen_scorched_gear as SG
from gen_dreaming_gear import box_faces, paint_face, mix, jit, save, wjson, outline, icon, OUT
import gen_dreaming_gear as DG

G = SG.G
HERE = os.path.dirname(os.path.abspath(__file__))
A, D = DG.A, DG.D
T = 64
rnd = random.Random(2106)

IRON = [(0x14, 0x15, 0x19), (0x1C, 0x1E, 0x23), (0x26, 0x29, 0x2F), (0x34, 0x38, 0x3F)]
MOSS = (0x18, 0x22, 0x20)                      # the greenish-black mottling on its blades
TEAL, TEAL_L, TEAL_D = (0x3C, 0xFF, 0xEE), (0xB4, 0xFF, 0xF8), (0x1B, 0xA8, 0x9C)
CAP_BLACK, CAP_L = (0x10, 0x11, 0x14), (0x2C, 0x2F, 0x35)
GLASS, GLASS_L, GLASS_D = (0x3C, 0xF0, 0xE4), (0xC8, 0xFF, 0xFA), (0x16, 0x50, 0x4C)
GLOWING = {TEAL, TEAL_L, TEAL_D, GLASS, GLASS_L}


def mesh_at(occ, col, origin, v):
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = v, origin[0], origin[1], origin[2]
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


def erode(m):
    e = m.copy()
    for ax in (0, 1):
        for s in (1, -1):
            e &= np.roll(m, s, axis=ax)
    return e


# ---------------------------------------------------------------- the anchor
V = 0.5
XS = np.arange(-15.0, 15.0, V) + V / 2
YS = np.arange(-16.0, 17.0, V) + V / 2
ZS = np.arange(-1.25, 1.25, V) + V / 2


def anchor_2d():
    """The anchor's silhouette (x, y): body mask, the teal parts (edges, teeth, cracks), the edge cells (thin)."""
    X, Y = np.meshgrid(XS, YS, indexing='ij')
    body = np.zeros(X.shape, bool)
    teal = np.zeros(X.shape, bool)
    # the shank, tapering a little toward the top
    half = 1.15 - 0.2 * np.clip((Y + 12) / 24, 0, 1)
    shank = (np.abs(X) < half) & (Y > -13.5) & (Y < 11.6)
    body |= shank
    # the ring
    d = np.sqrt(X ** 2 + (Y - 13.7) ** 2)
    ring = (d > 1.55) & (d < 2.9)
    body |= ring
    teal |= (d > 1.55) & (d < 1.95)                       # its inner rim
    # the stock: a short crossbar, pointed at both ends
    # the stock: one-sided, a barb angled up and out ending in an arrowhead pointing up (as the reference has it), a stub opposite
    ax0, ay0, ax1, ay1 = 0.0, 7.6, -4.6, 10.0
    u = np.clip(((X - ax0) * (ax1 - ax0) + (Y - ay0) * (ay1 - ay0)) / ((ax1 - ax0) ** 2 + (ay1 - ay0) ** 2), 0, 1)
    bar = np.hypot(X - (ax0 + u * (ax1 - ax0)), Y - (ay0 + u * (ay1 - ay0))) < 0.75
    head = (Y > 9.4) & (Y < 12.8) & (np.abs(X - ax1) < (12.8 - Y) * 0.42)
    stub = (np.abs(Y - 7.9) < 0.7) & (X > 0) & (X < 2.0)
    stock = bar | head | stub
    body |= stock
    teal |= head & ~erode(head) & (Y > 9.6)
    # the crown and the flukes: two arms curving out and up from the foot, broadening into blades, pointed
    knot = (X ** 2 + (Y + 13.4) ** 2) < 2.3 ** 2
    body |= knot
    ts = np.linspace(0, 1, 90)
    for s in (-1, 1):
        cx = s * (0.8 + 11.6 * ts)
        cy = -13.4 + 11.0 * ts ** 1.7
        # the direction along it and its inner (upward/inward) normal
        dx, dy = np.gradient(cx), np.gradient(cy)
        ln = np.hypot(dx, dy)
        nx, ny = -dy / ln * s, dx / ln * s                  # points to the inner side (toward the shank and up)
        ny = np.abs(ny)
        nx = -np.abs(nx) * s
        best = np.full(X.shape, 1e9)
        side = np.zeros(X.shape)
        tt = np.zeros(X.shape)
        for k in range(len(ts)):
            dd = (X - cx[k]) ** 2 + (Y - cy[k]) ** 2
            m = dd < best
            best[m] = dd[m]
            side[m] = ((X - cx[k]) * nx[k] + (Y - cy[k]) * ny[k])[m]
            tt[m] = ts[k]
        dist = np.sqrt(best)
        # broad on the outer (lower) curve, its inner edge kept clear of the shank for the teeth
        w_out = 1.7 + 2.2 * np.sin(np.clip(tt, 0, 1) * np.pi * 0.85)
        palm = 0.8 * np.clip((tt - 0.3) / 0.3, 0, 1) * np.clip((1.04 - tt) / 0.2, 0, 1)
        w_in = 1.0 + 0.3 * tt + palm
        arm = np.where(side >= 0, dist < w_in, dist < w_out) & (tt < 0.999)
        # the teeth along the inner edge: a saw, each tooth raked toward the tip
        ph = (tt * 7) % 1.0
        tooth_h = 1.9 * np.abs(2 * ph - 1) ** 1.6 * np.clip((tt - 0.1) / 0.1, 0, 1)
        teeth = (side > 0) & (dist >= w_in) & (dist < w_in + tooth_h) & (tt > 0.12) & (tt < 0.96)
        # the point, beyond the arm's end, up and out
        tip_x, tip_y = s * 13.4, 1.8
        ex, ey = cx[-1], cy[-1]
        u = ((X - ex) * (tip_x - ex) + (Y - ey) * (tip_y - ey)) / ((tip_x - ex) ** 2 + (tip_y - ey) ** 2)
        px, py = ex + u * (tip_x - ex), ey + u * (tip_y - ey)
        tip = (u > 0) & (u < 1) & (np.hypot(X - px, Y - py) < 2.8 * (1 - u) ** 0.8 + 0.25)
        body |= arm | teeth | tip
        teal |= teeth
        # teal light along both edges of the blade (a thin line just inside them)
        edge_in = (side >= 0) & (dist < w_in) & (dist > w_in - 0.55) & (tt > 0.08)
        edge_out = (side < 0) & (dist < w_out) & (dist > w_out - 0.55) & (tt > 0.15)
        teal |= edge_in | edge_out
    # cracks of light up the shank
    r = random.Random(7)
    for _ in range(3):
        y0 = r.uniform(-9, 6)
        x0 = r.choice((-0.5, 0.5))
        for k in range(r.randint(4, 7)):
            yy = y0 + k * 0.5
            xx = x0 + r.choice((-0.5, 0, 0, 0.5))
            xx = max(-0.5, min(0.5, xx))
            teal |= (np.abs(X - xx) < 0.26) & (np.abs(Y - yy) < 0.26) & shank
            x0 = xx
    teal &= body
    edge = body & ~erode(body)
    return body, teal, edge


def anchor_meshes():
    body2, teal2, edge2 = anchor_2d()
    X, Y, Z = np.meshgrid(XS, YS, ZS, indexing='ij')
    b3 = body2[..., None] & np.where(edge2[..., None], np.abs(Z) < 0.5, np.abs(Z) < 1.0)
    col = np.zeros(X.shape + (3,), np.uint8)
    # black iron, lit from the top left, the blades mottled
    shade = np.clip(0.5 + (Y - 0) / 40 - X / 60, 0, 1)
    idx = np.clip((shade * 3.2 + (np.sin(X * 2.1 + Y * 1.3) * 0.4)).astype(int), 0, 3)
    for i, c in enumerate(IRON):
        col[idx == i] = c
    mott = (np.sin(X * 0.9 + np.cos(Y * 0.7) * 2) * np.cos(Y * 0.8 - X * 0.3) > 0.55) & (Y < -4)
    col[mott] = MOSS
    t3 = np.broadcast_to(teal2[..., None], b3.shape) & b3
    col[t3] = TEAL
    col[t3 & (np.abs(Z) > 0.6)] = TEAL_D                   # deeper in, on the faces: darker teal
    q = mesh_at(b3, col, (XS[0] - V / 2, YS[0] - V / 2, ZS[0] - V / 2), V)
    g = mesh_at(t3, col, (XS[0] - V / 2, YS[0] - V / 2, ZS[0] - V / 2), V)
    # held as a hammer is: turned over (flukes up, the head; the ring down by the hand), gripped on the shank just under the
    # stock, that grip at the item box's centre (where the hand holds it)
    flip = lambda qs: [([np.array([-c[0], -c[1], c[2]]) for c in cs], k) for cs, k in qs]
    q, g = flip(q), flip(g)
    off = np.array([8.0, 8.0 + GRIP_Y * ANCHOR_SCALE, 8.0])
    return SG.transform(q, ANCHOR_SCALE, off), SG.transform(g, ANCHOR_SCALE, off)


# where the hand grips the shank (anchor units, before it's turned over): just under the stock
GRIP_Y = 6.0
ANCHOR_SCALE = 1.35


# ---------------------------------------------------------------- the gift: the tubes on the back
def gift_meshes():
    v = 0.25
    xs = np.arange(-11, 11, v) + v / 2
    ys = np.arange(-2.5, 17, v) + v / 2
    zs = np.arange(-1.0, 6.0, v) + v / 2
    X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
    occ = np.zeros(X.shape, bool)
    col = np.zeros(X.shape + (3,), np.uint8)
    glow = np.zeros(X.shape, bool)
    # the harness: a small black plate on the back, a clamp over it
    harness = (np.abs(X) < 2.2) & (np.abs(Y - 0.5) < 1.6) & (Z > -0.5) & (Z < 0.6)
    clamp = (np.abs(X) < 1.4) & (np.abs(Y - 0.5) < 1.0) & (Z >= 0.6) & (Z < 1.4)
    occ |= harness | clamp
    col[harness] = CAP_BLACK
    col[clamp] = CAP_L
    # six tubes: (angle from up in degrees, length, lean back, kind)
    tubes = [(-58, 11, 0.25, 'lit'), (-34, 14, 0.3, 'dark'), (-12, 15.5, 0.35, 'lit'), (10, 14.5, 0.35, 'lit'), (32, 12, 0.3, 'dark'), (56, 7.5, 0.25, 'broken')]
    for ang, ln, lean, kind in tubes:
        a = math.radians(ang)
        d = np.array([math.sin(a), math.cos(a), lean])
        d /= np.linalg.norm(d)
        base = np.array([0.0, 0.8, 1.0])
        rel = np.stack([X - base[0], Y - base[1], Z - base[2]], -1)
        along = rel @ d
        perp = np.linalg.norm(rel - along[..., None] * d, axis=-1)
        tube = (along > 0) & (along < ln) & (perp < 0.62)
        cap = (along >= ln - 1.4) & (along < ln) & (perp < 0.82) if kind != 'broken' else np.zeros(X.shape, bool)
        socket = (along > -0.2) & (along < 1.2) & (perp < 0.8)
        pins = np.zeros(X.shape, bool)
        if kind != 'broken':
            for o in (-0.3, 0.3):
                side = np.cross(d, [0, 0, 1])
                side /= np.linalg.norm(side)
                rel2 = rel - side * o
                al2 = rel2 @ d
                pp = np.linalg.norm(rel2 - al2[..., None] * d, axis=-1)
                pins |= (al2 >= ln) & (al2 < ln + 0.8) & (pp < 0.14)
        glass = tube & ~cap & ~socket
        occ |= tube | cap | socket | pins
        if kind == 'lit':
            stripe = (np.floor(along / 0.9) % 3 == 0)
            col[glass] = GLASS
            col[glass & stripe] = GLASS_L
            glow |= glass
        elif kind == 'dark':
            col[glass] = GLASS_D
            crack = np.abs(np.sin(along * 2.3) * 0.5 - (rel @ np.array([1, 0, 0]) * 0.0)) < 0.18
            col[glass & crack] = TEAL
            glow |= glass & crack
        else:
            jag = along > ln - 1.2 + np.sin(np.arctan2(rel[..., 0], rel[..., 2]) * 3) * 0.5
            occ &= ~(tube & jag & ~socket)
            col[glass] = GLASS
            glow |= glass & ~jag
        col[cap] = CAP_BLACK
        col[socket] = CAP_L
        col[pins] = (0x8A, 0x8E, 0x96)
    glow &= occ
    o = (xs[0] - v / 2, ys[0] - v / 2, zs[0] - v / 2)
    return mesh_at(occ, col, o, v), mesh_at(glow, col, o, v)


def tube_meshes(broken):
    """One tube growing out of something (the resonance's infection): a lit glass rod along +y from the origin, a black cap
    and pins at its end; or, broken, a short jagged stub of dark glass with light in its cracks. Body px."""
    v = 0.25
    xs = np.arange(-1.2, 1.2, v) + v / 2
    ys = np.arange(-0.5, 11.5, v) + v / 2
    zs = np.arange(-1.2, 1.2, v) + v / 2
    X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
    r = np.hypot(X, Z)
    col = np.zeros(X.shape + (3,), np.uint8)
    socket = (Y < 0.9) & (r < 0.8)
    if not broken:
        ln = 9.0
        glass = (Y >= 0.9) & (Y < ln - 1.3) & (r < 0.6)
        cap = (Y >= ln - 1.3) & (Y < ln) & (r < 0.8)
        pins = (Y >= ln) & (Y < ln + 0.8) & ((np.abs(X - 0.3) < 0.15) | (np.abs(X + 0.3) < 0.15)) & (np.abs(Z) < 0.15)
        col[glass] = GLASS
        col[glass & (np.floor(Y / 0.9) % 3 == 0)] = GLASS_L
        col[cap] = CAP_BLACK
        col[pins] = (0x8A, 0x8E, 0x96)
        glow = glass
        occ = socket | glass | cap | pins
    else:
        top = 3.2 + np.sin(np.arctan2(X, Z) * 3) * 0.8
        glass = (Y >= 0.9) & (Y < top) & (r < 0.6)
        col[glass] = GLASS_D
        crack = glass & (np.abs(np.sin(Y * 2.6 + np.arctan2(X, Z))) < 0.3)
        col[crack] = TEAL
        col[glass & (Y > top - 0.5)] = TEAL_L                       # the jagged rim, still lit
        glow = crack | (glass & (Y > top - 0.5))
        occ = socket | glass
    col[socket] = CAP_L
    o = (xs[0] - v / 2, ys[0] - v / 2, zs[0] - v / 2)
    return mesh_at(occ, col, o, v), mesh_at(glow & occ, col, o, v)


def meshes():
    G.palette.clear()
    anchor, anchor_glow = anchor_meshes()
    gift, gift_glow = gift_meshes()
    tube, tube_glow = tube_meshes(False)
    stub, stub_glow = tube_meshes(True)
    for name, q in (('blind_obsession', anchor), ('blind_obsession_glow', anchor_glow), ('blind_obsession_gift', gift), ('blind_obsession_gift_glow', gift_glow),
                    ('blind_obsession_tube', tube), ('blind_obsession_tube_glow', tube_glow), ('blind_obsession_tube_broken', stub),
                    ('blind_obsession_tube_broken_glow', stub_glow)):
        SG.write(os.path.join(A, 'models', 'entity', name + '.bin'), q)
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), c + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'blind_obsession.png'))
    print('anchor quads', len(anchor), 'glow', len(anchor_glow), 'gift', len(gift), 'glow', len(gift_glow), 'palette', len(G.palette))
    sheet = Image.new('RGB', (1440, 420), (60, 60, 70))
    for k, (qs, yaw, pitch, sc, ctr) in enumerate(((anchor, 180, 5, 9.0, (8, 20, 8)), (anchor, 125, 15, 9.0, (8, 20, 8)),
                                                   (gift, 180, 0, 14.0, (0, 6, 2)), (gift, 30, 10, 14.0, (0, 6, 2)))):
        ctr = np.array(ctr, float)
        sheet.paste(G.render([([c - ctr for c in cs], key) for cs, key in qs], yaw, pitch, scale=sc), (360 * k, 0))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'silt_gear_preview.png'))


# ---------------------------------------------------------------- the suit (SiltSuitModel, 128x64 laid out, painted at 2x)
def crack_map(seed, w=256, h=128, n=70):
    """Jagged cracks (True where light shows through)."""
    r = random.Random(seed)
    m = np.zeros((h, w), bool)
    for _ in range(n):
        x, y = r.randrange(w), r.randrange(h)
        for k in range(r.randint(3, 9)):
            m[y % h, x % w] = True
            x += r.choice((-1, 0, 1))
            y += 1
    return m


CR = crack_map(33)
CR2 = crack_map(34, n=40)


def black_cloth(fx, fy, W, H, shade=0.0):
    c = DG.cloth((0x17, 0x18, 0x1C), (0x26, 0x28, 0x2E), (0x0E, 0x0F, 0x12), fx, fy, W, H)
    return mix(c, (0x06, 0x06, 0x08), shade)


def cracks(fx, fy, f, dense=1.0):
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if CR[gy % 128, gx % 256] and dense > 0.5:
        return TEAL if (gx + gy) % 3 else TEAL_D
    if CR2[gy % 128, gx % 256] and dense > 0.9:
        return TEAL_D
    return None


def under_torso(name, fx, fy, W, H):
    """The suit under the jacket: a black waistcoat over a teal shirt and tie, a teal chain across it, a belt with a teal buckle."""
    vest = DG.cloth((0x1C, 0x1E, 0x22), (0x2C, 0x2F, 0x35), (0x10, 0x11, 0x14), fx, fy, W, H)
    if name != 'front':
        if 18 <= fy <= 19:
            return (0x0A, 0x0A, 0x0C)
        return vest
    mid = W / 2 - 0.5
    dx = abs(fx - mid)
    if fy <= 9 and dx <= 4.2 - fy * 0.36:
        if dx < 1.2 and fy >= 1:
            return TEAL_L if fy <= 2 else TEAL                                    # the tie, its knot
        return (0x2A, 0xB8, 0xAA) if fy > 0 else (0x7A, 0xE8, 0xDC)                 # the shirt, its collar
    if dx < 1.2 and 9 <= fy <= 13:
        return TEAL if fy < 13 else TEAL_D                                        # the tie's end
    if 18 <= fy <= 19:
        return TEAL if dx < 1.3 else (0x0A, 0x0A, 0x0C)                           # the belt and buckle
    if fy > 19:
        return (0x12, 0x13, 0x16)
    yy = 15.0 - (fx - mid) ** 2 * 0.09                                            # a chain drooping across the waistcoat
    if abs(fy - yy) < 0.7 and dx < 6.5 and dx > 1.2:
        return TEAL_L if fx % 2 else TEAL
    if fy in (9, 12, 15) and abs(dx - 1.8) < 0.6:
        return (0x6A, 0xF0, 0xE4)                                                 # the waistcoat's buttons
    return vest


def under_arm(name, fx, fy, W, H):
    if name == 'bottom' or fy >= H - 6:
        return (0x22, 0x24, 0x2A) if fy == H - 6 else (0x0E, 0x0F, 0x12)             # black gloves
    return black_cloth(fx, fy, W, H)


def jacket_cloth(fx, fy, W, H, f, shade=0.0):
    c = black_cloth(fx, fy, W, H, shade)
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if CR[gy % 128, gx % 256] and (gx * 7 + gy) % 3 == 0:
        return TEAL_D                                                            # a few fine cracks of light
    return c


def opening(fy, mid):
    """How far either side of the middle the jacket stands open at this height (wider at the top: the lapels)."""
    return 3.0 + max(0.0, 8 - fy) * 0.38


def coat_body(name, fx, fy, W, H, f):
    if name == 'bottom':
        return (0x0E, 0x0F, 0x12)
    if name == 'top':
        return black_cloth(fx, fy, W, H)
    mid = W / 2 - 0.5
    if name == 'front':
        dx = abs(fx - mid)
        o = opening(fy, mid)
        if dx < o:
            return None                                                          # open: the suit shows
        if dx < o + 0.8:
            return TEAL                                                          # the teal edging down both sides
        if fy <= 8 and dx < o + 2.2:
            return (0x22, 0x25, 0x2B) if dx < o + 1.6 else TEAL_D                 # the lapels turned back
        if fy in (10, 14, 18, 22) and abs(dx - (o + 1.6)) < 0.6:
            return TEAL_L                                                        # buttons along the edges
        if fy == 17 and (1 <= fx <= 3 or W - 4 <= fx <= W - 2):
            return TEAL_D                                                        # pocket flaps
    if name == 'back' and fy > 14 and abs(fx - mid) < 0.5:
        return (0x0A, 0x0A, 0x0C)                                                # the vent
    if name == 'front':
        return black_cloth(fx, fy, W, H)
    return jacket_cloth(fx, fy, W, H, f, 0.1 if name in ('left', 'right') else 0.0)


def coat_skirt(name, fx, fy, W, H, f, front=False):
    if name in ('top', 'bottom'):
        return (0x0E, 0x0F, 0x12)
    mid = W / 2 - 0.5
    if front and name == 'front':
        dx = abs(fx - mid)
        if dx < 3.0:
            return None                                                          # still open down the front
        if dx < 3.8:
            return TEAL
    if fy >= H - 2:
        return TEAL if fy == H - 2 else TEAL_D                                   # the teal hem at the knee
    return jacket_cloth(fx, fy, W, H, f, fy / max(1, H) * 0.25)


def coat_sleeve(name, fx, fy, W, H, f):
    if name == 'bottom':
        return (0x0E, 0x0F, 0x12)
    if H - 4 <= fy <= H - 3:
        return TEAL                                                              # teal cuffs
    if fy == H - 5 and name in ('front', 'right', 'left', 'back'):
        return TEAL_D
    return jacket_cloth(fx, fy, W, H, f)


def epaulette(name, fx, fy, W, H):
    """The epaulette's board: black, edged teal, a teal knot in the middle."""
    if name == 'top':
        if fx in (0, W - 1) or fy in (0, H - 1):
            return TEAL
        if abs(fx - (W / 2 - 0.5)) < 1.2 and abs(fy - (H / 2 - 0.5)) < 1.2:
            return TEAL_L
        return (0x1A, 0x1D, 0x22)
    if name == 'bottom':
        return (0x0E, 0x0F, 0x12)
    return TEAL if fx % 3 else TEAL_D


def fringe(name, fx, fy, W, H):
    """Its fringe: thick teal cords hanging, a dark gap between each."""
    if name in ('top', 'bottom'):
        return TEAL_D
    if fx % 3 == 2:
        return None if fy > 1 else TEAL_D
    return TEAL_L if fy == H - 1 else TEAL if (fx + fy) % 4 else TEAL_D


def cap_band(name, fx, fy, W, H):
    if name in ('top', 'bottom'):
        return CAP_BLACK
    if fy in (0, H - 1):
        return (0x0A, 0x0B, 0x0D)
    if name == 'front':
        mid = W / 2 - 0.5
        # the emblem: a teal anchor-and-wreath on the front of the band
        if abs(fx - mid) < 0.7 and 0 < fy < H - 1:
            return TEAL_L
        if abs(fx - mid) < 2.5 and abs(fy - (H / 2 - 0.5)) < 0.6:
            return TEAL
    return TEAL_D if (fx + fy) % 7 else TEAL                                         # the teal band


def cap_top(name, fx, fy, W, H):
    if name == 'top':
        e = ((fx - W / 2 + 0.5) / (W / 2)) ** 2 + ((fy - H / 2 + 0.5) / (H / 2)) ** 2
        return jit(mix(CAP_L, CAP_BLACK, min(1, e * 1.2)), 2)
    if name == 'bottom':
        return (0x08, 0x08, 0x0A)
    if fy == H - 1:
        return TEAL_D                                                                # a thin teal piping under the crown
    return jit(CAP_BLACK, 2)


def cap_brim(name, fx, fy, W, H):
    if name == 'top':
        return jit((0x0C, 0x0D, 0x10) if fy < H - 1 else (0x30, 0x34, 0x3A), 2)      # glossy, its edge catching the light
    return (0x08, 0x08, 0x0A)


def leg_px(name, fx, fy, W, H, f):
    if name == 'bottom':
        return (0x0A, 0x0A, 0x0C)
    if fy >= H - 7:
        if fy == H - 7:
            return OUT
        if name == 'front' and fy == H - 2:
            return TEAL_D                                                            # the boots' toes
        return jit((0x0E, 0x0F, 0x12), 2)
    if name in ('right', 'left') and abs(fx - (W / 2 - 0.5)) < 0.6:
        return TEAL                                                                  # the teal seam down the outside
    gx, gy = f[0] * 2 + fx, f[1] * 2 + fy
    if CR[(gy + 40) % 128, (gx + 90) % 256]:
        return TEAL_D
    return DG.cloth((0x1A, 0x1B, 0x20), (0x28, 0x2A, 0x30), (0x10, 0x11, 0x14), fx, fy, W, H)


def glow_copy(im):
    """Only the teal of a sheet (for the glow layer, drawn at full brightness)."""
    g = Image.new('RGBA', im.size, (0, 0, 0, 0))
    src, dst = im.load(), g.load()
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            r, gg, b, a = src[x, y]
            if a and gg > 140 and b > 130 and r < 120:
                dst[x, y] = (r, gg, b, 255)
    return g


def armour():
    S = SG.Sheet2(256, 128)
    for n, f in box_faces(0, 0, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: under_torso(n, fx, fy, W, H))
    for (u, v) in ((96, 0), (96, 16)):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n: under_arm(n, fx, fy, W, H))
    for n, f in box_faces(24, 0, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: coat_body(n, fx, fy, W, H, f))
    for (u, v, w, h, d, front) in ((0, 32, 8, 8, 1, True), (0, 16, 8, 8, 1, False), (24, 16, 1, 8, 4, False), (40, 16, 1, 8, 4, False)):
        for n, f in box_faces(u, v, w, h, d).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f, front=front: coat_skirt(n, fx, fy, W, H, f, front))
    for (u, v) in ((64, 0), (64, 16)):
        for n, f in box_faces(u, v, 4, 10, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: coat_sleeve(n, fx, fy, W, H, f))
    # the cap (the helmet): its band, its crown, its brim
    for n, f in box_faces(0, 44, 8, 2, 8).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: cap_band(n, fx, fy, W, H))
    for n, f in box_faces(40, 44, 10, 2, 10).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: cap_top(n, fx, fy, W, H))
    # the epaulettes (the same for both shoulders): the board and its fringe
    for n, f in box_faces(108, 32, 5, 1, 5).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: epaulette(n, fx, fy, W, H))
    for n, f in box_faces(108, 38, 1, 3, 5).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: fringe(n, fx, fy, W, H))
    for n, f in box_faces(84, 44, 8, 1, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: cap_brim(n, fx, fy, W, H))
    save(S.im, 'textures', 'models', 'armor', 'blind_obsession_layer_1.png')
    save(glow_copy(S.im), 'textures', 'models', 'armor', 'blind_obsession_layer_1_glow.png')
    S = DG.Sheet()
    for (u, v) in ((0, 16), (16, 48)):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: leg_px(n, fx, fy, W, H, f))
    DG.plate(S, 0, 32, 4, 2, 5, (0x0E, 0x0F, 0x12), (0x22, 0x24, 0x2A), (0x06, 0x06, 0x08), edge=(0x02, 0x02, 0x04))
    save(S.im, 'textures', 'models', 'armor', 'blind_obsession_layer_2.png')
    save(glow_copy(S.im), 'textures', 'models', 'armor', 'blind_obsession_layer_2_glow.png')


# ---------------------------------------------------------------- icons (32x32)
def setp(px, x, y, c):
    if 0 <= x < 32 and 0 <= y < 32:
        px[int(x), int(y)] = tuple(c) + (255,)


def anchor_icon():
    im = icon()
    px = im.load()
    body, teal, _ = anchor_2d()
    # the silhouette, sampled down and turned a little, corner to corner
    for y in range(32):
        for x in range(32):
            # icon space -> anchor space (rotated 35 degrees, about 25 units across)
            u, v = (x - 15.5) * 0.95, (15.5 - y) * 0.95
            ca, sa = math.cos(math.radians(-35)), math.sin(math.radians(-35))
            ax, ay = u * ca - v * sa, u * sa + v * ca + 0.5
            i, j = int((ax - XS[0] + V / 2) / V), int((ay - YS[0] + V / 2) / V)
            if 0 <= i < body.shape[0] and 0 <= j < body.shape[1] and body[i, j]:
                setp(px, x, y, TEAL if teal[i, j] else IRON[2] if (x + y) % 5 else IRON[3])
    return outline(im)


def cap_icon():
    im = icon()
    px = im.load()
    for y in range(32):
        for x in range(32):
            top = ((x - 16) / 13) ** 2 + ((y - 11) / 6) ** 2 < 1
            band = 8 <= x <= 24 and 14 <= y <= 19
            brim = 9 <= x <= 25 and 20 <= y <= 22 and abs(x - 17) < 8 + (y - 20)
            if top:
                setp(px, x, y, CAP_L if y < 9 else CAP_BLACK)
            if band:
                setp(px, x, y, TEAL_D if y in (14, 19) else TEAL if (x + y) % 4 else TEAL_L)
            if brim:
                setp(px, x, y, (0x0C, 0x0D, 0x10) if y < 22 else (0x30, 0x34, 0x3A))
    for y in range(13, 19):
        setp(px, 16, y, TEAL_L)                                                      # the emblem
    for x in range(14, 19):
        setp(px, x, 16, TEAL_L)
    return outline(im)


def coat_icon():
    im = icon()
    px = im.load()
    for y in range(3, 30):
        for x in range(3, 29):
            body = 8 <= x <= 23 and (y > 7 or abs(x - 15.5) > 2.5)
            arm = (3 <= x < 8 or 23 < x <= 28) and 4 <= y < 22
            if not (body or arm):
                continue
            c = (0x17, 0x18, 0x1C) if (x + y * 3) % 7 else (0x26, 0x28, 0x2E)
            if arm and y in (19, 20):
                c = TEAL
            if body and y >= 28:
                c = TEAL
            setp(px, x, y, c)
    for x in range(3, 9):
        setp(px, x, 4, TEAL)                                                         # epaulettes
        setp(px, x + 21, 4, TEAL)
    for y in range(5, 12):
        setp(px, 15 + (1 if y % 2 else 0), y, TEAL)                                  # the tie
    for y in (12, 16, 20, 24):
        setp(px, 13, y, TEAL_L)                                                      # buttons
        setp(px, 19, y, TEAL_L)
    for x in range(8, 16):
        setp(px, x, 9 + (x - 8) // 3, TEAL_D)                                        # the aiguillette
    return outline(im)


def trousers_icon():
    im = icon()
    px = im.load()
    for y in range(4, 29):
        for x in range(8, 24):
            if y > 10 and 15 <= x <= 16:
                continue
            c = (0x0E, 0x0F, 0x12) if y >= 25 else (0x1A, 0x1B, 0x20) if (x + y) % 5 else (0x28, 0x2A, 0x30)
            if x in (8, 23) and y < 25:
                c = TEAL
            setp(px, x, y, c)
    return outline(im)


def gift_icon():
    im = icon()
    px = im.load()
    for k, ang in enumerate((-55, -30, -8, 14, 36, 58)):
        a = math.radians(ang)
        ln = (9, 12, 13, 12, 10, 6)[k]
        for i in range(ln + 1):
            x, y = 16 + math.sin(a) * (i + 3), 26 - math.cos(a) * (i + 3)
            dark = k in (1, 4)
            c = (0x20, 0x20, 0x24) if i >= ln - 1 and k != 5 else (GLASS_D if dark else GLASS if i % 3 else GLASS_L)
            if dark and i % 4 == 2:
                c = TEAL
            setp(px, x, y, c)
            setp(px, x + (1 if abs(ang) < 40 else 0), y + (1 if abs(ang) >= 40 else 0), c)
    for y in range(25, 29):
        for x in range(13, 20):
            setp(px, x, y, CAP_BLACK if y > 25 else CAP_L)
    return outline(im)


def scale_icon():
    im = icon()
    px = im.load()
    for y in range(32):
        for x in range(32):
            e = ((x - 16) / 11) ** 2 + ((y - 15) / 12) ** 2
            if e < 1 and y < 15 + 12 * math.sqrt(max(0, 1 - ((x - 16) / 11) ** 2)) - 2:
                c = (0x10, 0x1C, 0x1E) if e > 0.7 else (0x18, 0x30, 0x32) if (x * 2 + y) % 6 else (0x24, 0x4A, 0x4A)
                if abs(e - 0.82) < 0.06:
                    c = TEAL_D
                setp(px, x, y, c)
    for k in range(6):
        setp(px, 12 + k, 9 + k // 2, TEAL)                                           # a sheen
    return outline(im)


def abyssal_tube_icon():
    im = icon()
    px = im.load()
    for i in range(24):
        x, y = 6 + i, 27 - i
        for o in (-1, 0, 1):
            c = (0x0E, 0x30, 0x2E) if o else (0x1A, 0x60, 0x5A)
            if i % 5 == 2 and o == 0:
                c = TEAL_L
            if (i * 3 + o) % 7 == 0:
                c = TEAL
            setp(px, x + o, y, c)
    for i in range(3):
        for o in (-1, 0, 1, 2):
            setp(px, 27 + i + o, 6 - i, CAP_BLACK)
            setp(px, 4 + i + o, 29 - i, CAP_BLACK)
    return outline(im)


def pedestal():
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    r = random.Random(21)
    for y in range(32):
        for x in range(32):
            c = mix((0x0B, 0x2A, 0x2E), (0x1D, 0x5A, 0x5B), r.random())
            if r.random() < 0.05:
                c = TEAL                                                             # glimmers in the silt
            if x in (0, 31) or y in (0, 31):
                c = (0x07, 0x14, 0x17)
            px[x, y] = c + (255,)
    save(im, 'textures', 'block', 'siltcurrent_display.png')
    T_ = 'projectminecraft:block/siltcurrent_display'
    wjson({'textures': {'particle': T_}}, 'models', 'block', 'siltcurrent_display.json')   # drawn by its block entity: its egg
    wjson({'variants': {f'facing={d}': {'model': 'projectminecraft:block/siltcurrent_display', **({'y': r_} if r_ else {})}
                        for d, r_ in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}}, 'blockstates', 'siltcurrent_display.json')


tf = SG.tf


def models():
    for n in ('siltcurrent_scale', 'abyssal_tube', 'blind_obsession_gift', 'blind_obsession_cap', 'blind_obsession_coat', 'blind_obsession_trousers'):
        wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, 'models', 'item', n + '.json')
    wjson({'loader': 'neoforge:separate_transforms', 'base': {'parent': 'projectminecraft:item/blind_obsession_3d'},
           'perspectives': {'gui': {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/blind_obsession'}}}},
          'models', 'item', 'blind_obsession.json')
    pen = json.load(open(os.path.join(A, 'models', 'item', 'penitence_3d.json'), encoding='utf8'))
    disp = json.loads(json.dumps(pen['display']))
    # it's huge (as in its art): in first person smaller, so its head stays in view; on the ground and in frames smaller too
    for k, z in (('firstperson_righthand', -24), ('firstperson_lefthand', 24)):
        disp[k] = {'rotation': [0, -90 if z < 0 else 90, z], 'translation': [1.13, 2.4, 1.13], 'scale': [0.36, 0.36, 0.36]}
    disp['ground']['scale'] = [0.28, 0.28, 0.28]
    disp['fixed']['scale'] = [0.32, 0.32, 0.32]
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:item/blind_obsession'}, 'display': disp},
          'models', 'item', 'blind_obsession_3d.json')
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:block/siltcurrent_display'}, 'display': {
        'gui': tf([25, 200, 0], [0, -1, 0], 0.7), 'ground': tf([0, 0, 0], [0, 3, 0], 0.4), 'fixed': tf([0, 0, 0], [0, 0, 0], 0.6),
        'thirdperson_righthand': tf([75, 45, 0], [0, 2.5, 0], 0.375), 'firstperson_righthand': tf([0, 45, 0], [0, 0, 0], 0.4),
        'firstperson_lefthand': tf([0, 225, 0], [0, 0, 0], 0.4)}}, 'models', 'item', 'siltcurrent_display.json')


def recipes():
    E = ('extraction',)
    common = {'abno': 'siltcurrent', 'beaten': True, 'color': '3CFFEE'}
    sc, tb, sh = 'projectminecraft:siltcurrent_scale', 'projectminecraft:abyssal_tube', 'projectminecraft:fluorescent_shards'
    for order, (res, pe, ins) in enumerate((
            ('blind_obsession', 350, [(sc, 6), (tb, 1), (sh, 4)]),
            ('blind_obsession_coat', 250, [(sc, 5), (sh, 2)]),
            ('blind_obsession_trousers', 180, [(sc, 4)]),
            ('blind_obsession_cap', 150, [(sc, 3), (sh, 1)]),
            ('blind_obsession_gift', 300, [(tb, 2), (sh, 6)]),
            ('siltcurrent_display', 40, [(sc, 1)]))):
        wjson({**common, 'order': order, 'result': 'projectminecraft:' + res, 'pe': pe,
               'inputs': [{'item': i, 'count': n} for i, n in ins]}, *E, res + '.json', base=D)


def lang():
    p = os.path.join(A, 'lang', 'en_us.json')
    L = json.load(open(p, encoding='utf8'))
    L.update({
        'item.projectminecraft.siltcurrent_scale': 'Siltcurrent Scale',
        'item.projectminecraft.abyssal_tube': 'Abyssal Tube',
        'item.projectminecraft.blind_obsession': 'Blind Obsession',
        'item.projectminecraft.blind_obsession_cap': 'Blind Obsession (Cap)',
        'item.projectminecraft.blind_obsession_coat': 'Blind Obsession (Suit)',
        'item.projectminecraft.blind_obsession_trousers': 'Blind Obsession (Trousers)',
        'item.projectminecraft.blind_obsession_gift': 'Blind Obsession (Gift)',
        'block.projectminecraft.siltcurrent_display': 'Dream-Devouring Siltcurrent (Display Egg)',
    })
    with open(p, 'w', encoding='utf8') as f:
        json.dump(L, f, indent=2, ensure_ascii=False)
        f.write('\n')


if __name__ == '__main__':
    meshes()
    armour()
    for n, fn in (('blind_obsession', anchor_icon), ('blind_obsession_cap', cap_icon), ('blind_obsession_coat', coat_icon),
                  ('blind_obsession_trousers', trousers_icon), ('blind_obsession_gift', gift_icon), ('siltcurrent_scale', scale_icon),
                  ('abyssal_tube', abyssal_tube_icon)):
        save(fn(), 'textures', 'item', n + '.png')
    pedestal()
    models()
    recipes()
    lang()
    print('blind obsession gear written')
