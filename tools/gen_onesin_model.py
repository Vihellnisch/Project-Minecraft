"""One Sin and Hundreds of Good Deeds (O-03-03): the model, sculpted from his LobCorp sprite (_ref/onesin/lobcorp/prefab, my own
build: no game pixels). A 0.5 px voxel sculpt, so the skull can be round: a cranium and face from ellipsoids, deep eye sockets,
a nasal cavity, cheekbones, a yellowed upper tooth row; the jaw its own group (it clicks); a crown of thorns of two twisted
strands with spikes; a dark navy cross with flared, steel-rimmed arms and recessed panels, the skull where the arms meet.
Colours are flat palette shades (lit from the front-top-left, a few cracks), greedy-merged into quads.

Writes assets/projectminecraft/models/entity/one_sin.bin (DreamingMesh's DRMC format: groups body, jaw), the palette texture
textures/entity/one_sin.png, and preview sheets run-tour/gifs/one_sin_preview*.png (beside his sprite).
Model units are pixels (16 = a block), y up, his face toward -z, the skull's centre at the origin.
Run: python tools/gen_onesin_model.py [--no-preview]"""
import io
import json
import math
import os
import struct
import sys

import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
V = 0.5
X0, X1, Y0, Y1, Z0, Z1 = -23, 23, -26, 31, -14, 14
xs = np.arange(X0, X1, V) + V / 2
ys = np.arange(Y0, Y1, V) + V / 2
zs = np.arange(Z0, Z1, V) + V / 2
X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
rng = np.random.default_rng(3)

# materials
EMPTY, BONE, SOCKET, TEETH, NAVY, RIM, THORN = range(7)


def ell(c, r):
    return ((X - c[0]) / r[0]) ** 2 + ((Y - c[1]) / r[1]) ** 2 + ((Z - c[2]) / r[2]) ** 2


def mirror_ell(c, r):
    return np.minimum(ell(c, r), ell((-c[0], c[1], c[2]), r))


# ------------------------------------------------------------------ the skull
cranium = ell((0, 2.5, 1.5), (10.2, 9.6, 11.2)) < 1
face = ell((0, -3.6, -1.8), (7.8, 7.0, 8.4)) < 1
cheeks = mirror_ell((6.4, -4.0, -4.8), (2.0, 1.5, 2.4)) < 1
brow = mirror_ell((3.9, 1.2, -8.2), (3.9, 1.6, 2.2)) < 1          # the brow ridge over each socket
skull = cranium | face | cheeks | brow
skull &= Y > -10.6                                                # the upper jaw ends at the tooth row
skull &= ~((Y < -5.0) & (np.abs(X) > 5.0 + (Y + 10.6) * 0.5) & (Z < 3.0))  # the face tapers in below the cheekbones to the teeth
socket_hole = mirror_ell((4.0, -1.8, -9.6), (2.55, 3.0, 5.0)) < 1
socket_wall = mirror_ell((4.0, -1.8, -9.4), (3.05, 3.5, 5.8)) < 1
ny_top = -3.9
nose_hole = (Y < ny_top) & (Y > -7.6) & (np.abs(X) < 0.35 + (ny_top - Y) * 0.42) & (Z < -5.5)
nose_wall = (Y < ny_top + 0.5) & (Y > -8.0) & (np.abs(X) < 0.85 + (ny_top - Y) * 0.42) & (Z < -4.8)
skull &= ~socket_hole & ~nose_hole
teeth_band = (Y > -10.6) & (Y < -8.6) & (Z < -3.0)

# ------------------------------------------------------------------ the jaw (its own group)
# a human mandible: a slim band under the upper teeth whose sides converge to a pointed chin (a V seen from below), its lower
# edge sloping down from the jaw's back corners to the chin; the back branches (rami) rise into the skull by the cheekbones,
# so it joins up (voxels inside the skull are dropped below, the joint is seamless)
ZB, ZF = 1.5, -7.8
f = np.clip((ZB - Z) / (ZB - ZF), 0, 1)          # 0 at the jaw's corners .. 1 at the chin
half_w = 5.6 - 3.5 * f ** 1.4
y_bot = -12.0 - 2.7 * f ** 1.2
jaw = (Z <= ZB) & (Z >= ZF) & (Y < -10.6) & (Y > y_bot) & (np.abs(X) < half_w) & ((np.abs(X) > half_w - 1.4) | (f > 0.8))
ramus = (np.abs(np.abs(X) - 5.3) < 0.8) & (Z > 0.2 + (Y + 12.4) * 0.12) & (Z < 2.8 + (Y + 12.4) * 0.12) & (Y > -12.4) & (Y < -5.0)
jaw |= ramus
chin = ell((0, -14.4, -7.5), (1.7, 0.9, 1.0)) < 1      # the point of the chin
jaw |= chin
jaw_teeth = (Y > -11.6) & (Y < -10.6) & (f > 0.3) & jaw
JAW_PIVOT = (0.0, -7.0, 0.0)

# ------------------------------------------------------------------ the cross


def cross2d(x, y):
    """The cross's outline in x-y, with flared, slightly concave ends; True inside."""
    def arm_hw(t, end):  # half width along an arm (t = distance from the centre)
        flare = np.clip((t - (end - 7.0)) / 7.0, 0, 1)
        return 3.1 + flare ** 1.3 * 3.4
    vert = (np.abs(x) <= arm_hw(np.where(y > 4, y - 4, 4 - y), np.where(y > 4, 22.0, 23.0))) & (y > -19.0) & (y < 26.5)
    # concave ends: the top and bottom edges dip toward the middle
    top_edge = 26.5 - 1.3 * (1 - np.clip((x / 6.5) ** 2, 0, 1))
    bot_edge = -19.0 + 1.3 * (1 - np.clip((x / 6.5) ** 2, 0, 1))
    vert &= (y < top_edge) & (y > bot_edge)
    horiz = (np.abs(y - 4.0) <= arm_hw(np.abs(x), 22.0)) & (np.abs(x) < 22.0)
    side_edge = 22.0 - 1.3 * (1 - np.clip(((y - 4.0) / 6.5) ** 2, 0, 1))
    horiz &= np.abs(x) < side_edge
    return vert | horiz


gx, gy = np.meshgrid(xs, ys, indexing='ij')
c2 = cross2d(gx, gy)
inner = c2.copy()
for _ in range(3):  # erode 1.5 px: what's left is the recessed panel, the ring is the steel rim
    inner = inner & np.roll(inner, 1, 0) & np.roll(inner, -1, 0) & np.roll(inner, 1, 1) & np.roll(inner, -1, 1)
rim2 = c2 & ~inner
CZ0, CZ1 = -1.8, 4.6
cross = (c2[:, :, None] & (Z > CZ0) & (Z < CZ1)) & ~(inner[:, :, None] & ((Z < CZ0 + 0.6) | (Z > CZ1 - 0.6)))
cross_rim = rim2[:, :, None] & np.ones_like(Z, bool)

# ------------------------------------------------------------------ the crown of thorns
thorn = np.zeros_like(X, bool)


def stamp(p, r):
    i0 = int((p[0] - r - X0) / V); i1 = int((p[0] + r - X0) / V) + 2
    j0 = int((p[1] - r - Y0) / V); j1 = int((p[1] + r - Y0) / V) + 2
    k0 = int((p[2] - r - Z0) / V); k1 = int((p[2] + r - Z0) / V) + 2
    i0, j0, k0 = max(i0, 0), max(j0, 0), max(k0, 0)
    sub = (X[i0:i1, j0:j1, k0:k1] - p[0]) ** 2 + (Y[i0:i1, j0:j1, k0:k1] - p[1]) ** 2 + (Z[i0:i1, j0:j1, k0:k1] - p[2]) ** 2
    thorn[i0:i1, j0:j1, k0:k1] |= sub < r * r


CR = (0.0, 4.4, 1.3)
RX, RZ = 10.7, 11.7
TILT = math.radians(-6)  # a little lower at the front
SIDE = math.radians(-9)  # and higher on one side, as in the sprite
for phase in (0.0, math.pi):
    for i in range(900):
        th = 2 * math.pi * i / 900
        tw = 3 * th + phase
        rad = 1 + 0.07 * math.cos(tw)
        x = CR[0] + RX * rad * math.cos(th)
        z = CR[2] + RZ * rad * math.sin(th)
        y = CR[1] + 1.15 * math.sin(tw) + (z - CR[2]) * math.tan(TILT) * -1 + x * math.tan(SIDE)
        stamp((x, y, z), 0.9)
for i in range(30):
    th = 2 * math.pi * i / 30 + rng.uniform(-0.1, 0.1)
    x = CR[0] + RX * math.cos(th); z = CR[2] + RZ * math.sin(th)
    y = CR[1] + (z - CR[2]) * math.tan(TILT) * -1 + x * math.tan(SIDE) + rng.uniform(-0.6, 0.6)
    out = np.array([math.cos(th) * 1.0, rng.uniform(-0.9, 0.9), math.sin(th) * 1.0])
    out /= np.linalg.norm(out)
    L = rng.uniform(2.2, 3.6)
    for k in range(10):
        f = k / 9
        stamp((x + out[0] * L * f, y + out[1] * L * f, z + out[2] * L * f), 0.62 * (1 - f) + 0.16)

# ------------------------------------------------------------------ assemble
mat = np.zeros(X.shape, np.int8)
mat[cross] = NAVY
mat[cross & cross_rim] = RIM
mat[skull] = BONE
mat[skull & (socket_wall | nose_wall)] = SOCKET
mat[skull & teeth_band] = TEETH
mat[thorn] = THORN
jmat = np.zeros(X.shape, np.int8)
jmat[jaw] = BONE
jmat[jaw_teeth] = TEETH
jmat[mat != EMPTY] = EMPTY   # the jaw never overlaps the body

# shading: normals from a blurred occupancy, a light from the front-top-left


def normals(occ):
    f = occ.astype(np.float32)
    for ax in range(3):
        f = (np.roll(f, 1, ax) + f * 2 + np.roll(f, -1, ax)) / 4
    g = np.stack(np.gradient(f), -1)
    n = -g / (np.linalg.norm(g, axis=-1, keepdims=True) + 1e-6)
    return n


LIGHT = np.array([-0.45, 0.75, -0.5]); LIGHT /= np.linalg.norm(LIGHT)

PAL = {  # light, mid, dark per material
    BONE: [(0xFA, 0xF4, 0xEC), (0xE6, 0xDC, 0xD0), (0xC6, 0xB8, 0xAC), (0x9C, 0x8E, 0x84)],
    SOCKET: [(0x2A, 0x24, 0x22), (0x18, 0x14, 0x14), (0x0C, 0x0A, 0x0A), (0x05, 0x04, 0x04)],
    TEETH: [(0xEC, 0xE0, 0xA8), (0xD2, 0xC2, 0x84), (0xA8, 0x96, 0x5E), (0x6E, 0x60, 0x3A)],
    NAVY: [(0x2C, 0x36, 0x5E), (0x20, 0x28, 0x48), (0x16, 0x1C, 0x34), (0x0D, 0x11, 0x22)],
    RIM: [(0xB4, 0xC0, 0xD8), (0x8C, 0x98, 0xB4), (0x64, 0x70, 0x8E), (0x40, 0x4A, 0x64)],
    THORN: [(0xC0, 0x3A, 0x36), (0x8E, 0x22, 0x22), (0x62, 0x14, 0x16), (0x3A, 0x0A, 0x0C)],
}
CRACK = (0xA0, 0x94, 0x82)
GAP = (0x3A, 0x30, 0x22)


def crack_mask():
    """A few cracks running down the cranium's front and top."""
    m = np.zeros(X.shape, bool)
    for sx, sy in ((-4.5, 10.5),):
        x, y = sx, sy
        for _ in range(26):
            x += rng.uniform(-0.6, 0.6)
            y -= rng.uniform(0.25, 0.5)
            m |= ((X - x) ** 2 + (Y - y) ** 2 < 0.16) & (Z < -2) & (Y > 3.5)
    return m


cracks = crack_mask()


def colours(mt, occ):
    n = normals(occ)
    lit = np.clip((n @ LIGHT), -1, 1)
    level = np.clip(np.round((1 - (lit * 0.5 + 0.5)) * 3.4 + rng.normal(0, 0.08, lit.shape)), 0, 3).astype(int)
    col = np.zeros(mt.shape + (3,), np.uint8)
    for m, pal in PAL.items():
        sel = mt == m
        col[sel] = np.array(pal, np.uint8)[level[sel]]
    col[(mt == BONE) & cracks] = CRACK
    gaps = (mt == TEETH) & (np.mod(X + 0.25, 1.5) < 0.5)
    col[gaps] = GAP
    return col


body_col = colours(mat, mat != EMPTY)
jaw_col = colours(jmat, jmat != EMPTY)

# ------------------------------------------------------------------ meshing (exposed faces, runs merged two ways)
palette = {}


def pidx(c):
    k = tuple(int(v) for v in c)
    if k not in palette:
        palette[k] = len(palette)
    return palette[k]


def mesh(mt, col):
    occ = mt != EMPTY
    keys = np.full(occ.shape, -1, np.int32)
    flat = col[occ]
    uniq, inv = np.unique(flat.reshape(-1, 3), axis=0, return_inverse=True)
    ids = np.array([pidx(c) for c in uniq])
    keys[occ] = ids[inv.ravel()]
    quads = []
    origin = np.array([X0, Y0, Z0], float)
    for d in range(3):
        for s in (-1, 1):
            nb = np.roll(occ, -s, d)
            # the grid edge counts as empty
            edge = [slice(None)] * 3
            edge[d] = -1 if s == 1 else 0
            nb[tuple(edge)] = False
            face = occ & ~nb
            fk = np.where(face, keys, -1)
            u, w = [a for a in range(3) if a != d]
            fk = np.moveaxis(fk, (d, u, w), (0, 1, 2))
            for k in range(fk.shape[0]):
                sl = fk[k]
                if (sl < 0).all():
                    continue
                # runs along w, then merge identical runs across consecutive u rows
                runs = {}
                for i in range(sl.shape[0]):
                    row = sl[i]
                    if (row < 0).all():
                        continue
                    j = 0
                    n = len(row)
                    while j < n:
                        if row[j] < 0:
                            j += 1
                            continue
                        e = j
                        while e + 1 < n and row[e + 1] == row[j]:
                            e += 1
                        runs.setdefault((j, e, int(row[j])), []).append(i)
                        j = e + 1
                for (j, e, key), rows in runs.items():
                    rows.sort()
                    start = prev = rows[0]
                    for r in rows[1:] + [None]:
                        if r is not None and r == prev + 1:
                            prev = r
                            continue
                        quads.append((d, s, k, start, prev, j, e, key))
                        if r is not None:
                            start = prev = r
    out = []
    for d, s, k, i0, i1, j0, j1, key in quads:
        u, w = [a for a in range(3) if a != d]
        plane = Z0 if False else None
        p = np.zeros(3)
        lo = np.array([X0, Y0, Z0], float)
        dcoord = lo[d] + (k + (1 if s == 1 else 0)) * V
        ua, ub = lo[u] + i0 * V, lo[u] + (i1 + 1) * V
        wa, wb = lo[w] + j0 * V, lo[w] + (j1 + 1) * V
        corners = []
        for uu, ww in ((ua, wa), (ub, wa), (ub, wb), (ua, wb)):
            q = np.zeros(3)
            q[d], q[u], q[w] = dcoord, uu, ww
            corners.append(q)
        nrm = np.zeros(3); nrm[d] = s
        tl, tr, br, bl = corners
        if np.dot(np.cross(bl - tl, tr - tl), nrm) < 0:
            tl, tr, br, bl = tl, bl, br, tr
        out.append(([tl, tr, br, bl], key))
    return out


def main():
    body = mesh(mat, body_col)
    jawq = mesh(jmat, jaw_col)
    T = 64
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in palette.items():
        tex.putpixel((i % T, i // T), c + (255,))
    assert len(palette) <= T * T
    os.makedirs(os.path.join(A, 'textures', 'entity'), exist_ok=True)
    tex.save(os.path.join(A, 'textures', 'entity', 'one_sin.png'))

    def uv(key):
        return ((key % T) + 0.5) / T, ((key // T) + 0.5) / T

    blob = io.BytesIO()
    blob.write(struct.pack('>iii', 0x44524D43, 1, 2))
    for name, parent, pivot, quads in (('body', -1, (0, 0, 0), body), ('jaw', 0, JAW_PIVOT, jawq)):
        nb = name.encode()
        blob.write(struct.pack('>H', len(nb)) + nb)
        blob.write(struct.pack('>i6f', parent, *pivot, 0, 0, 0))
        blob.write(struct.pack('>i', len(quads)))
        for corners, key in quads:
            u, v = uv(key)
            flat = []
            for c in corners:
                flat += [float(c[0]), float(c[1]), float(c[2]), u, v]
            blob.write(struct.pack('>20f', *flat))
    glow = Image.new('RGBA', (64, 64))
    for gy in range(64):
        for gx in range(64):
            dx, dy = (gx - 31.5) / 31.5, (gy - 31.5) / 31.5
            r = math.hypot(dx, dy)
            ray = 0.5 + 0.5 * math.cos(math.atan2(dy, dx) * 12)
            a = max(0.0, 1 - r) ** 1.6 * (0.75 + 0.25 * ray)
            glow.putpixel((gx, gy), (int(255 * a), int(214 * a), int(120 * a), 255))
    glow.save(os.path.join(A, 'textures', 'entity', 'one_sin_glow.png'))
    os.makedirs(os.path.join(A, 'models', 'entity'), exist_ok=True)
    open(os.path.join(A, 'models', 'entity', 'one_sin.bin'), 'wb').write(blob.getvalue())
    print('body quads', len(body), 'jaw quads', len(jawq), 'palette', len(palette))
    geo_export()
    if '--no-preview' not in sys.argv:
        preview(body + jawq)


LIFT = 36.8   # in Blockbench he floats as in game: the skull's centre 2.3 blocks above his feet


def boxes(mt, col):
    """Merges the voxels into boxes: grown along x, then y, then z, over voxels of the same colour or hidden inside."""
    occ = mt != EMPTY
    exposed = np.zeros_like(occ)
    for d in range(3):
        for s_ in (-1, 1):
            nb = np.roll(occ, -s_, d)
            e = [slice(None)] * 3
            e[d] = -1 if s_ == 1 else 0
            nb[tuple(e)] = False
            exposed |= occ & ~nb
    keys = np.full(occ.shape, -1, np.int32)
    keys[occ] = -2
    for idx in np.argwhere(exposed):
        keys[tuple(idx)] = pidx(col[tuple(idx)])
    seen = np.zeros(occ.shape, bool)
    out = []
    nx, ny, nz = occ.shape

    def ok(region, k):
        r = keys[region]
        return not seen[region].any() and ((r == k) | (r == -2)).all()

    for i, j, k in np.argwhere(exposed):
        if seen[i, j, k]:
            continue
        key = keys[i, j, k]
        i1 = i
        while i1 + 1 < nx and ok((slice(i1 + 1, i1 + 2), slice(j, j + 1), slice(k, k + 1)), key):
            i1 += 1
        j1 = j
        while j1 + 1 < ny and ok((slice(i, i1 + 1), slice(j1 + 1, j1 + 2), slice(k, k + 1)), key):
            j1 += 1
        k1 = k
        while k1 + 1 < nz and ok((slice(i, i1 + 1), slice(j, j1 + 1), slice(k1 + 1, k1 + 2)), key):
            k1 += 1
        seen[i:i1 + 1, j:j1 + 1, k:k1 + 1] = True
        lo = (X0 + i * V, Y0 + j * V, Z0 + k * V)
        hi = (X0 + (i1 + 1) * V, Y0 + (j1 + 1) * V, Z0 + (k1 + 1) * V)
        out.append((lo, hi, int(key)))
    return out


def geo_export():
    """tools/blockbench/one_sin.geo.json (Bedrock geometry, for Blockbench by MCP) + the palette texture beside it.
    Blockbench flips x on import, so x is negated here (as in gen_dreaming_model.py)."""
    T = 64
    bones = []
    for name, parent, pivot, (mt, col) in (('body', None, (0, 0, 0), (mat, body_col)), ('jaw', 'body', JAW_PIVOT, (jmat, jaw_col))):
        cubes = []
        for lo, hi, key in boxes(mt, col):
            u, v = key % T, key // T
            face = {'uv': [u, v], 'uv_size': [1, 1]}
            cubes.append({'origin': [-hi[0], lo[1] + LIFT, lo[2]], 'size': [hi[0] - lo[0], hi[1] - lo[1], hi[2] - lo[2]],
                          'uv': {fn: dict(face) for fn in ('north', 'south', 'east', 'west', 'up', 'down')}})
        bone = {'name': name, 'pivot': [-pivot[0], pivot[1] + LIFT, pivot[2]], 'cubes': cubes}
        if parent:
            bone['parent'] = parent
        bones.append(bone)
        print('geo', name, len(cubes), 'cubes')
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': 'geometry.one_sin', 'texture_width': T, 'texture_height': T,
                        'visible_bounds_width': 4, 'visible_bounds_height': 5, 'visible_bounds_offset': [0, 2.3, 0]},
        'bones': bones}]}
    out = os.path.join(HERE, 'blockbench')
    os.makedirs(out, exist_ok=True)
    json.dump(geo, open(os.path.join(out, 'one_sin.geo.json'), 'w'))
    Image.open(os.path.join(A, 'textures', 'entity', 'one_sin.png')).save(os.path.join(out, 'one_sin.png'))


def rotm(yaw, pitch):
    a, b = math.radians(yaw), math.radians(pitch)
    Ry = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    Rx = np.array([[1, 0, 0], [0, math.cos(b), -math.sin(b)], [0, math.sin(b), math.cos(b)]])
    return Rx @ Ry


def render(quads, yaw, pitch, W=360, H=420, scale=6.4):
    R = rotm(yaw, pitch)
    img = np.zeros((H, W, 3), np.float32) + 70
    zb = np.full((H, W), 1e9, np.float32)
    pal = {i: np.array(c, np.float32) for c, i in palette.items()}
    for corners, key in quads:
        P = np.array([R @ (c - np.array([0, 2, 0])) for c in corners])
        n = np.cross(P[3] - P[0], P[1] - P[0])
        if n[2] <= 0:          # facing away (the camera looks down -z... toward +z)
            continue
        S = np.c_[W / 2 + P[:, 0] * scale, H / 2 - P[:, 1] * scale]
        shade = 0.82 + 0.18 * (n[1] / (np.linalg.norm(n) + 1e-9))
        col = pal[key] * shade
        for tri in ((0, 1, 2), (0, 2, 3)):
            Pt, Zt = S[list(tri)], P[list(tri), 2]
            x0, y0 = np.floor(Pt.min(0)).astype(int)
            x1, y1 = np.ceil(Pt.max(0)).astype(int)
            x0, y0, x1, y1 = max(x0, 0), max(y0, 0), min(x1, W - 1), min(y1, H - 1)
            if x1 < x0 or y1 < y0:
                continue
            Tm = np.array([[Pt[0, 0], Pt[1, 0], Pt[2, 0]], [Pt[0, 1], Pt[1, 1], Pt[2, 1]], [1, 1, 1]])
            if abs(np.linalg.det(Tm)) < 1e-9:
                continue
            yy, xx = np.mgrid[y0:y1 + 1, x0:x1 + 1]
            B = np.linalg.inv(Tm) @ np.stack([xx.ravel() + 0.5, yy.ravel() + 0.5, np.ones(xx.size)])
            ins = (B >= -1e-3).all(0)
            if not ins.any():
                continue
            B = B[:, ins]
            Xp, Yp = xx.ravel()[ins], yy.ravel()[ins]
            z = -(Zt @ B)
            ok = z < zb[Yp, Xp]
            zb[Yp[ok], Xp[ok]] = z[ok]
            img[Yp[ok], Xp[ok]] = col
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


def preview(quads):
    views = [(180, 0, 'front'), (225, 10, 'three-quarter'), (270, 0, 'side'), (0, 0, 'back'), (180, 35, 'from above')]
    ref = Image.open(os.path.join(HERE, '..', '_ref', 'onesin', 'lobcorp', 'prefab', '04_OneBad_old_머리.png')).convert('RGBA')
    refb = Image.new('RGBA', ref.size, (70, 70, 70, 255)); refb.alpha_composite(ref)
    refb = refb.convert('RGB'); refb.thumbnail((360, 420))
    sheet = Image.new('RGB', (360 * (len(views) + 1), 440), (40, 40, 44))
    d = ImageDraw.Draw(sheet)
    sheet.paste(refb, (0, 20)); d.text((6, 4), 'LobCorp sprite (reference)', fill=(230, 230, 230))
    for i, (yaw, pitch, label) in enumerate(views):
        sheet.paste(render(quads, yaw, pitch), (360 * (i + 1), 20))
        d.text((360 * (i + 1) + 6, 4), label, fill=(230, 230, 230))
    out = os.path.join(HERE, '..', 'run-tour', 'gifs', 'one_sin_preview.png')
    os.makedirs(os.path.dirname(out), exist_ok=True)
    sheet.save(out)
    print('preview', out)


if __name__ == '__main__':
    main()
