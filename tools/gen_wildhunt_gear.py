"""Wild Hunt Heathcliff's gear, after his Limbus sprites (_ref/wildhunt, reference only, all made here):

  wh_sword.bin        the greatsword: a pink-violet glass blade of misty shards, red thorny branches wound round it, a black
                      wrapped hilt with a thorn guard. Item px: the grip's middle at the origin, the blade up +y, flat in x-y.
  wh_coffin.bin       the iron maiden's shell: dark wood and iron bands, rivets, a carved woman's face at its head, the inside
                      lined with red spikes (seen when the doors open). y 0 at its foot, its front toward -z.
  wh_coffin_l.bin /   its two front doors, hinged at the left and right edges (pivots in the renderer: x -/+DOOR_HINGE,
  wh_coffin_r.bin     z FRONT), spikes on their insides.
  wh_chain.bin        one chain link (2 px long), for the chains the renderer strings between him and the coffin.
  heathcliff_bat.bin  base Heathcliff's black baseball bat, "REVENGE" scratched into it in white. Item px: the grip's middle
                      at the origin, the barrel up +y.
  textures/entity/wildhunt_gear.png   their palette.
Run from the project folder: python tools/gen_wildhunt_gear.py   Preview: run-tour/gifs/wh_gear_preview.png
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.argv = [sys.argv[0], '--no-preview']
import gen_scorched_gear as SG

G = SG.G
HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
T = 64
RNG = np.random.default_rng(1071)


def grid(x0, x1, y0, y1, z0, z1, v):
    xs = np.arange(x0, x1, v) + v / 2
    ys = np.arange(y0, y1, v) + v / 2
    zs = np.arange(z0, z1, v) + v / 2
    return (xs, ys, zs), np.meshgrid(xs, ys, zs, indexing='ij')


def mesh_at(axes, v, occ, col):
    xs, ys, zs = axes
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = v, xs[0] - v / 2, ys[0] - v / 2, zs[0] - v / 2
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


def tube(X, Y, Z, pts, radii):
    """Cells within a varying radius of a polyline: (mask, t along it 0..1)."""
    best = np.full(X.shape, 1e9)
    tt = np.zeros(X.shape)
    for i in range(len(pts) - 1):
        a, b = np.array(pts[i], float), np.array(pts[i + 1], float)
        ab = b - a
        L2 = float(ab @ ab) or 1e-9
        rel = np.stack([X - a[0], Y - a[1], Z - a[2]], -1)
        u = np.clip((rel @ ab) / L2, 0, 1)
        d = np.linalg.norm(rel - u[..., None] * ab, axis=-1)
        r = radii[i] + (radii[i + 1] - radii[i]) * u
        k = d / r
        m = k < best
        best[m] = k[m]
        tt[m] = ((i + u) / (len(pts) - 1))[m]
    return best < 1, tt


def lit(X, Y, Z, a=0.06, b=0.05):
    """A soft light from the upper front left, for picking a shade."""
    return np.clip(0.55 + Y * 0.0 - X * a - Z * b, 0, 1)


def pick(pal, v):
    idx = np.clip((v * len(pal)).astype(int), 0, len(pal) - 1)
    out = np.zeros(v.shape + (3,), np.uint8)
    for i, c in enumerate(pal):
        out[idx == i] = c
    return out


# ------------------------------------------------------------------------------------------------------------ the sword
GLASS = [(0x3A, 0x22, 0x4A), (0x6A, 0x3E, 0x78), (0x9C, 0x62, 0xA6), (0xC8, 0x92, 0xC8), (0xEC, 0xC8, 0xEE)]
THORN = [(0x3C, 0x06, 0x0A), (0x6E, 0x10, 0x14), (0xA0, 0x1C, 0x1C), (0xD0, 0x34, 0x28)]
WRAP = [(0x0C, 0x0C, 0x10), (0x18, 0x18, 0x1E), (0x2A, 0x2A, 0x32)]
HILT_LEN, BLADE_LEN, BLADE_W = 8.0, 30.0, 6.0


def sword(GLASS=GLASS, THORN=THORN):
    v = 0.25
    axes, (X, Y, Z) = grid(-6.5, 6.5, -6.5, HILT_LEN / 2 + BLADE_LEN + 4, -3.5, 3.5, v)
    occ = np.zeros(X.shape, bool)
    col = np.zeros(X.shape + (3,), np.uint8)
    y0 = 2.6                                                     # where the blade starts (just above the guard)
    yb = Y - y0                                                  # along the blade
    t = np.clip(yb / BLADE_LEN, 0, 1)
    # the blade: broad and flat, a little wider toward the tip, a jagged squared end; the edges chipped in uneven steps
    rows = np.floor(yb / 0.75)
    chip = (np.sin(rows * 12.9898) * 43758.5453) % 1                 # a fixed random chip per row
    half = BLADE_W / 2 * (0.9 + 0.2 * t) * np.where(t > 0.92, np.clip((1 - t) / 0.08, 0.35, 1), 1) - chip * 0.7
    thick = 0.85 - np.abs(X) / BLADE_W * 0.6
    blade = (yb > 0) & (yb < BLADE_LEN) & (np.abs(X) < half) & (np.abs(Z) < thick)
    # big misty shards: a lattice of facets, each its own shade, dark seams; pale highlights near the ridge
    a1 = (X * 0.8 + yb * 0.45) / 2.4
    a2 = (-X * 0.8 + yb * 0.45) / 2.4
    facet = (np.floor(a1) * 7 + np.floor(a2) * 13) % 6
    seam = (np.abs(a1 % 1 - 0.5) > 0.45) | (np.abs(a2 % 1 - 0.5) > 0.45)
    shade = np.clip(0.18 + facet * 0.11 + (0.5 - np.abs(X) / BLADE_W) * 0.3, 0, 0.999)
    gc = pick(GLASS, shade)
    gc[seam] = GLASS[0]
    mist = (RNG.random(X.shape) < 0.04) & ~seam
    gc[mist] = GLASS[4]
    occ |= blade
    col[blade] = gc[blade]
    # the thorny branches: seven tangled vines wandering up and across the blade, front and back, thick at the root, thinning;
    # thorns jut every which way
    vr = np.random.default_rng(77)
    for k in range(7):
        pts = []
        x, z = vr.uniform(-1.5, 1.5), (1 if k % 2 == 0 else -1) * 0.9
        y = y0 - 0.8 + vr.uniform(0, 3)
        top = y0 + BLADE_LEN * vr.uniform(0.75, 1.02)
        while y < top:
            pts.append((x, y, z))
            y += vr.uniform(0.8, 1.6)
            x = float(np.clip(x + vr.normal(0, 1.3), -BLADE_W / 2 - 0.3, BLADE_W / 2 + 0.3))
            if abs(x) > BLADE_W / 2 - 0.4 and vr.random() < 0.6:
                z = -z                                                 # wraps round the edge to the other face
            z = float(np.sign(z) * vr.uniform(0.75, 1.1))
        if len(pts) < 3:
            continue
        n = len(pts)
        radii = [0.7 - 0.45 * (i / (n - 1)) for i in range(n)]
        m, tt = tube(X, Y, Z, pts, radii)
        occ |= m
        col[m] = pick(THORN, np.clip(0.3 + 0.45 * lit(X, Y, Z) - tt * 0.2 + RNG.random(X.shape) * 0.1, 0, 0.999))[m]
        for i in range(1, n - 1):
            for _ in range(2):
                px, py, pz = pts[i]
                dvec = vr.normal(0, 1, 3)
                dvec[1] = abs(dvec[1]) * 0.6
                dvec[2] = abs(dvec[2]) * np.sign(pz) + 0.3 * np.sign(pz)
                dvec /= np.linalg.norm(dvec)
                ln = vr.uniform(0.9, 2.0) * (1 - 0.4 * i / n)
                tip = (px + dvec[0] * ln, py + dvec[1] * ln, pz + dvec[2] * ln)
                sm, _ = tube(X, Y, Z, [(px, py, pz), tip], [0.3, 0.05])
                occ |= sm
                col[sm] = THORN[2 if vr.random() < 0.55 else 3]
    # the guard: a knot of thorns round the blade's root
    for k in range(9):
        ang = k / 9 * math.pi * 2
        tip = (math.cos(ang) * 3.6, 1.6 + math.sin(ang * 2) * 0.8, math.sin(ang) * 1.4)
        sm, _ = tube(X, Y, Z, [(0, 2.0, 0), tip], [0.55, 0.1])
        occ |= sm
        col[sm] = THORN[1 + k % 3]
    # the hilt: a black wrapped grip, cross-hatched, a heavy pommel with a thorn
    grip = (Y > -HILT_LEN / 2) & (Y < 2.2) & (X ** 2 + Z ** 2 < 0.85 ** 2)
    wrapc = pick(WRAP, np.clip(0.4 + 0.3 * (((Y * 2.2 + np.arctan2(Z, X) * 0.6) % 1) > 0.5) - X * 0.1, 0, 0.999))
    occ |= grip
    col[grip] = wrapc[grip]
    pom = (X ** 2 + (Y + HILT_LEN / 2) ** 2 * 1.6 + Z ** 2 < 1.3 ** 2)
    occ |= pom
    col[pom] = WRAP[2]
    sm, _ = tube(X, Y, Z, [(0, -HILT_LEN / 2 - 0.6, 0), (0.4, -HILT_LEN / 2 - 2.2, 0)], [0.45, 0.08])
    occ |= sm
    col[sm] = THORN[2]
    return mesh_at(axes, v, occ, col)


# ------------------------------------------------------------------------------------------------------------ the coffin
WOOD = [(0x1C, 0x14, 0x10), (0x2C, 0x20, 0x18), (0x3E, 0x2E, 0x22), (0x52, 0x3E, 0x2E)]
IRON = [(0x16, 0x17, 0x1A), (0x26, 0x28, 0x2C), (0x3A, 0x3C, 0x42), (0x58, 0x5A, 0x62)]
SPIKE = [(0x4A, 0x08, 0x0C), (0x86, 0x12, 0x16), (0xC0, 0x24, 0x22)]
INSIDE = [(0x10, 0x08, 0x08), (0x1E, 0x10, 0x10)]
FACE = [(0x2A, 0x2C, 0x30), (0x44, 0x46, 0x4C), (0x66, 0x68, 0x70)]
CH = 30.0          # its height (px)
FRONT = -3.2       # where the doors close (z)
DOOR_HINGE = 7.0   # the doors' hinge lines (x)


def outline_half(y):
    """The coffin's half width at height y, an iron maiden's silhouette: a narrow foot widening to square shoulders, a short
    neck, then a domed head."""
    f = y / CH
    body = 4.4 + (7.0 - 4.4) * np.clip(f / 0.66, 0, 1)
    neck = 7.0 - (7.0 - 4.4) * np.clip((f - 0.66) / 0.06, 0, 1)
    hy = (f - 0.72) / 0.28                                            # 0..1 over the head
    head = 4.4 * np.sqrt(np.clip(1 - np.clip(hy - 0.35, 0, 1) ** 2 / 0.65 ** 2, 0, 1))
    return np.where(f < 0.66, body, np.where(f < 0.72, neck, head))


def coffin():
    v = 0.25
    axes, (X, Y, Z) = grid(-8, 8, 0, CH, -6, 5, v)
    hw = outline_half(Y)
    inside_shape = (np.abs(X) < hw) & (Y > 0) & (Y < CH)
    shell_back, shell_front = 4.6, FRONT                          # z extents (back plate at +z)
    wall = 0.8
    # the shell: back plate and side walls; open at the front (the doors close it)
    solid = inside_shape & (Z < shell_back) & (Z > shell_front)
    hollow = (np.abs(X) < hw - wall) & (Y > wall) & (Y < CH - wall) & (Z < shell_back - wall) & (Z > shell_front - 1)
    shell = solid & ~hollow
    occ = shell.copy()
    col = np.zeros(X.shape + (3,), np.uint8)
    plank = ((X + 20) / 2.4).astype(int) % 2
    grain = np.sin(Y * 1.7 + plank * 3) * 0.08 + RNG.random(X.shape) * 0.1
    col[:] = pick(WOOD, np.clip(0.35 + grain + plank * 0.1 - Z * 0.02, 0, 0.999))
    # iron bands round it at five heights, rivets on them
    bands = np.zeros(X.shape, bool)
    for by in (2.0, 8.5, 15.0, 19.4, 21.2):
        bands |= np.abs(Y - by) < 0.7
    rivet = bands & (np.abs(((X + 20) / 2.2) % 1 - 0.5) < 0.18) & (np.abs(Y % 1) < 0.5)
    col[bands & shell] = pick(IRON, np.clip(0.45 + RNG.random(X.shape) * 0.15, 0, 0.999))[bands & shell]
    col[rivet & shell] = IRON[3]
    # the inside: dark, lined with spikes pointing forward
    inner = hollow & ~occ
    sp = np.zeros(X.shape, bool)
    for gx in np.arange(-5.5, 5.6, 2.2):
        for gy in np.arange(3.0, CH - 3, 2.6):
            if abs(gx) > float(outline_half(np.array(gy))) - 1.4:
                continue
            m, tt = tube(X, Y, Z, [(gx, gy, shell_back - wall), (gx, gy + 0.3, shell_back - wall - 2.6)], [0.5, 0.05])
            sp |= m
    sp &= hollow
    occ |= sp
    col[sp] = pick(SPIKE, np.clip(0.3 + (Z - shell_back) * -0.12, 0, 0.999))[sp]
    back_in = hollow & (Z > shell_back - wall - 0.25)
    col[shell & (np.roll(hollow, -1, 2) | np.roll(hollow, 1, 2) | np.roll(hollow, 1, 0) | np.roll(hollow, -1, 0))] = INSIDE[1]
    body = mesh_at(axes, v, occ, col)

    # the doors: the front, split down the middle, 1 px thick slabs over the opening, spikes on their insides, the face at the top
    doors = []
    door_vox = []
    for side in (-1, 1):
        dshape = inside_shape & (X * side >= 0) & (Z <= FRONT + 0.25) & (Z > FRONT - 1.25)
        docc = dshape.copy()
        dcol = np.zeros(X.shape + (3,), np.uint8)
        dcol[:] = pick(WOOD, np.clip(0.4 + np.sin(Y * 1.3 + X) * 0.06 + RNG.random(X.shape) * 0.1, 0, 0.999))
        dcol[dshape & bands] = pick(IRON, np.clip(0.5 + RNG.random(X.shape) * 0.15, 0, 0.999))[dshape & bands]
        dcol[dshape & rivet] = IRON[3]
        edge = dshape & (np.abs(X) < 0.3)
        dcol[edge] = IRON[2]
        # the carved face at the head: a calm woman's face in relief, eyes closed, hair parted and framing it
        fy = CH * 0.85
        u, w = X / 2.5, (Y - fy) / 3.2                                  # face space, -1..1
        fd = u ** 2 + w ** 2
        # relief height (px above the door): a dome, sockets sunk in, a nose ridge, lips, a chin
        hgt = 0.95 * np.sqrt(np.clip(1 - fd, 0, 1))
        sock = np.exp(-(((np.abs(X) - 1.0) / 0.75) ** 2 + ((Y - fy - 0.35) / 0.55) ** 2))
        nose = np.exp(-((X / 0.35) ** 2)) * np.clip(1 - np.abs(Y - fy + 0.5) / 1.0, 0, 1)
        lips = np.exp(-((X / 0.8) ** 2 + ((Y - fy + 1.75) / 0.35) ** 2))
        hgt = hgt - sock * 0.35 + nose * 0.45 + lips * 0.18
        face = (fd < 1) & (X * side >= 0) & (Z < FRONT - 1.25) & (Z > FRONT - 1.25 - hgt - 0.12)
        docc |= face
        gy, gx = np.gradient(hgt, axis=(1, 0)) if hgt.ndim == 3 else (0, 0)
        light = np.clip(0.55 + (gy * 1.4 - gx * 1.0) * 2.5 + hgt * 0.25, 0, 0.999)
        fc = pick(FACE, light)
        # closed lids: thin arcs curving down, lashes at their outer ends; brows as thin arcs above
        ex = (np.abs(X) - 1.0) / 0.62
        lid = (np.abs(ex) < 1) & (np.abs(Y - (fy + 0.15 - 0.22 * (1 - ex ** 2))) < 0.14)
        brow = (np.abs(ex) < 1.05) & (np.abs(Y - (fy + 0.95 + 0.18 * (1 - ex ** 2))) < 0.12)
        mouth = (np.abs(X) < 0.62) & (np.abs(Y - (fy - 1.75 + 0.08 * (X / 0.62) ** 2)) < 0.1)
        fc[face & (lid | brow | mouth)] = FACE[0]
        dcol[face] = fc[face]
        # the hair: parted in the middle, falling either side of the face in grooved strands
        hd = (X / 3.3) ** 2 + ((Y - fy - 0.4) / 4.0) ** 2
        hair = (fd >= 0.92) & (hd < 1) & (Y > fy - 3.0) & (X * side >= 0) & (Z < FRONT - 1.25) & (Z > FRONT - 1.25 - 0.55 * np.sqrt(np.clip(1 - hd, 0, 1)) - 0.12)
        docc |= hair
        strand = (np.sin(np.arctan2(Y - fy, X) * 18) > 0.4)
        hc = np.zeros(X.shape + (3,), np.uint8)
        hc[:] = IRON[2]
        hc[strand] = IRON[1]
        dcol[hair] = hc[hair]
        # spikes on the door's inside, pointing back into the coffin
        dsp = np.zeros(X.shape, bool)
        for gx in np.arange(1.2, 6.0, 2.2):
            for gy in np.arange(3.0, CH - 3, 2.6):
                if gx > float(outline_half(np.array(gy))) - 1.4:
                    continue
                m, _ = tube(X, Y, Z, [(gx * side, gy, FRONT + 0.25), (gx * side, gy + 0.3, FRONT + 2.4)], [0.48, 0.05])
                dsp |= m
        dsp &= ~dshape & (Z > FRONT + 0.2)
        docc |= dsp
        dcol[dsp] = pick(SPIKE, np.clip(0.75 - (Z - FRONT) * 0.15, 0, 0.999))[dsp]
        doors.append(mesh_at(axes, v, docc, dcol))
        door_vox.append((docc, dcol))
    # shut and bent (Requiem's last blow): the shell and both doors as one, caved in at the middle
    allocc, allcol = occ.copy(), col.copy()
    for docc, dcol in door_vox:
        allocc |= docc
        allcol[docc] = dcol[docc]
    global WH_BENT
    WH_BENT = bent(axes, v, allocc, allcol, H if 'H' in globals() else 30.0)
    return body, doors[0], doors[1]


# ------------------------------------------------------------------------------------------------------- Erlking's gear
# The boss (Erlking Heathcliff, _ref/erlking): the thorn greatsword in blood red with bone-white shards, and his own coffin.
BLOOD = [(0x2E, 0x04, 0x08), (0x5C, 0x0C, 0x10), (0x8E, 0x18, 0x1A), (0xD2, 0x9C, 0x88), (0xF2, 0xE2, 0xD0)]
BLACKTHORN = [(0x12, 0x04, 0x06), (0x28, 0x08, 0x0A), (0x46, 0x0E, 0x10), (0x6C, 0x16, 0x16)]
ROSEWOOD = [(0x24, 0x10, 0x0C), (0x3A, 0x1C, 0x14), (0x52, 0x2A, 0x1E), (0x6C, 0x3A, 0x2A)]
BRONZE = [(0x4A, 0x30, 0x18), (0x7A, 0x52, 0x28), (0xA8, 0x7A, 0x3C), (0xD0, 0xA4, 0x5C)]
GLOW = [(0xFF, 0xC8, 0x30), (0xFF, 0xE6, 0x7A)]
BLACK = [(0x0C, 0x0C, 0x0E), (0x1A, 0x1A, 0x1E), (0x2A, 0x2A, 0x30)]
EH = 32.0            # Erlking's coffin height (px)
E_FRONT, E_BACK = -3.4, 3.4


def e_half(y):
    """A classic six-sided casket: narrow at the foot, widest at the shoulders, narrowing to the head."""
    f = y / EH
    return np.where(f < 0.72, 3.4 + (6.4 - 3.4) * f / 0.72, 6.4 - (6.4 - 3.9) * (f - 0.72) / 0.28)


def erlking_coffin():
    """His coffin: dark rosewood with a bronze rim, a lid of raised diamond panels, two chains crossed over it, a glowing yellow
    slit down the lid's right side (its own mesh, drawn full bright), and the black bracket and box on its head he carries it
    by. y 0 at its foot, the lid toward -z."""
    v = 0.25
    axes, (X, Y, Z) = grid(-8, 8, 0, EH + 5, -5, 5, v)
    hw = e_half(np.clip(Y, 0, EH))
    shape = (np.abs(X) < hw) & (Y > 0) & (Y < EH)
    box = shape & (Z > E_FRONT + 0.6) & (Z < E_BACK)
    # the lid: a slab a little proud of the box, its edge bevelled in
    lid = shape & (np.abs(X) < hw - 0.3) & (Z <= E_FRONT + 0.6) & (Z > E_FRONT - 0.2)
    occ = box | lid
    col = np.zeros(X.shape + (3,), np.uint8)
    grain = np.sin(Y * 1.9 + X * 0.4) * 0.07 + RNG.random(X.shape) * 0.1
    col[:] = pick(ROSEWOOD, np.clip(0.38 + grain - Z * 0.02, 0, 0.999))
    # the bronze rim: round the lid's edge, round the box at front and back, and its corners
    edge = (np.abs(np.abs(X) - (hw - 0.3)) < 0.55) | (Y < 0.7) | (Y > EH - 0.7)
    rim = occ & (edge & ((Z < E_FRONT + 1.0) | (Z > E_BACK - 0.8)))
    col[rim] = pick(BRONZE, np.clip(0.45 + RNG.random(X.shape) * 0.25 - X * 0.02, 0, 0.999))[rim]
    # raised diamond panels on the lid (a lattice), each a shade, with bronze studs where they meet
    a1, a2 = (X + Y * 0.55) / 3.1, (-X + Y * 0.55) / 3.1
    seam = (np.abs(a1 % 1 - 0.5) > 0.42) | (np.abs(a2 % 1 - 0.5) > 0.42)
    panel = lid & ~seam & (np.abs(X) < hw - 1.2) & (Y > 1.6) & (Y < EH - 1.6)
    raised = panel.copy()
    raised_layer = shape & ~seam & (np.abs(X) < hw - 1.2) & (Y > 1.6) & (Y < EH - 1.6) & (Z <= E_FRONT - 0.2) & (Z > E_FRONT - 0.7)
    occ |= raised_layer
    shade = pick(ROSEWOOD, np.clip(0.55 + ((np.floor(a1) + np.floor(a2)) % 3) * 0.12 + RNG.random(X.shape) * 0.06, 0, 0.999))
    col[raised_layer | raised] = shade[raised_layer | raised]
    stud = lid & (np.abs(a1 % 1 - 0.5) > 0.42) & (np.abs(a2 % 1 - 0.5) > 0.42)
    col[stud] = BRONZE[3]
    # the chains: two crossing over the lid, corner to corner, links alternating light and dark
    y0, y1 = 4.0, 27.0
    h0, h1 = float(e_half(np.array(y0))) + 0.2, float(e_half(np.array(y1))) + 0.2
    for sgn in (-1, 1):
        x0, x1 = -sgn * h0, sgn * h1
        m, tt = tube(X, Y, Z, [(x0, y0, E_FRONT - 0.9), (x1, y1, E_FRONT - 0.9)], [0.62, 0.62])
        # wrapped round its sides too, hugging them back to the bottom
        m2, _ = tube(X, Y, Z, [(x0, y0, E_FRONT - 0.9), (x0, y0, E_BACK + 0.5)], [0.55, 0.55])
        m3, _ = tube(X, Y, Z, [(x1, y1, E_FRONT - 0.9), (x1, y1, E_BACK + 0.5)], [0.55, 0.55])
        cm = m | m2 | m3
        occ |= cm
        link = ((np.floor(tt * 24) % 2) == 0)
        cc = pick(IRON, np.clip(0.55 + 0.2 * link - X * 0.02, 0, 0.999))
        col[cm] = cc[cm]
    # the bracket on its head: a black square loop and a small box, how he carries it (and hangs it from its chain)
    br = ((np.abs(X) < 2.4) & (np.abs(X) > 1.4) & (Y >= EH - 0.5) & (Y < EH + 3.2) & (np.abs(Z) < 0.8)) |          ((np.abs(X) < 2.4) & (Y >= EH + 2.4) & (Y < EH + 3.2) & (np.abs(Z) < 0.8))
    bx = (X > 2.6) & (X < 4.6) & (Y >= EH - 0.3) & (Y < EH + 2.0) & (np.abs(Z) < 1.2)
    occ |= br | bx
    col[br | bx] = pick(BLACK, np.clip(0.4 + Y * 0.0 - X * 0.03 + RNG.random(X.shape) * 0.1, 0, 0.999))[br | bx]
    body_mesh = mesh_at(axes, v, occ, col)
    # the slit: a narrow glowing bar down the lid's right side (as seen from the front)
    slit = (X > -2.9) & (X < -2.0) & (Y > 11.0) & (Y < 23.0) & (Z <= E_FRONT - 0.2) & (Z > E_FRONT - 0.9)
    gcol = np.zeros(X.shape + (3,), np.uint8)
    gcol[:] = GLOW[0]
    gcol[np.abs(X + 2.45) < 0.2] = GLOW[1]
    glow_mesh = mesh_at(axes, v, slit, gcol)
    # bent: caved in at the middle by Sorrow and Lament's last blow (the middle pushed back), a split across the lid
    crack = col[br | bx][0]
    bcol = col.copy()
    split = (np.abs(Y - EH * 0.47) < 0.6 + np.abs(np.sin(X * 1.7)) * 0.5) & (Z < E_FRONT + 1.2)
    bcol[split] = crack
    return body_mesh, glow_mesh, bent(axes, v, occ, bcol), bent(axes, v, slit, gcol)


def bent(axes, v, occ, col, height=None):
    """The coffin caved in: each row shifted back (+z) by a tent-shaped amount, most at the middle."""
    xs, ys, zs = axes
    hh = EH if height is None else height
    off = np.clip(3.4 * (1 - np.abs(ys - hh * 0.47) / (hh * 0.5)), 0, None)
    sh = np.round(off / v).astype(int)
    nz, pad = len(zs), int(sh.max())
    o2 = np.zeros((len(xs), len(ys), nz + pad), bool)
    c2 = np.zeros(o2.shape + (3,), np.uint8)
    for j in range(len(ys)):
        o2[:, j, sh[j]:sh[j] + nz] = occ[:, j, :]
        c2[:, j, sh[j]:sh[j] + nz] = col[:, j, :]
    return mesh_at((xs, ys, zs[0] + v * np.arange(nz + pad)), v, o2, c2)


# ------------------------------------------------------------------------------------------- the Wild Hunt's ghosts
# Their weapons (_ref/wildhunt_ghosts): item px, the grip's middle at the origin, pointing up +y.
CLUBW = [(0x2A, 0x1C, 0x14), (0x44, 0x2E, 0x20), (0x60, 0x44, 0x30)]
RAG = [(0x5A, 0x50, 0x3C), (0x7A, 0x6E, 0x54)]
STEEL = [(0x50, 0x54, 0x5C), (0x7A, 0x7E, 0x86), (0xA8, 0xAC, 0xB4), (0xD6, 0xDA, 0xE0)]
PALE = [(0xB8, 0xB4, 0xAC), (0xD8, 0xD4, 0xCC), (0xF2, 0xF0, 0xEA)]
CANE = [(0x0E, 0x0E, 0x10), (0x1E, 0x1E, 0x22), (0x34, 0x34, 0x3A)]
BRASS = [(0x7A, 0x5E, 0x2A), (0xB0, 0x8C, 0x44)]


def ghost_club():
    """A Dead Rabbits henchman's club: a thick wooden bat wrapped in rags, studded with long nails."""
    v = 0.125
    axes, (X, Y, Z) = grid(-3, 3, -4, 20, -3, 3, v)
    r = np.where(Y < 3, 0.65, 0.65 + (Y - 3) / 15 * 0.85)
    occ = (X ** 2 + Z ** 2 < r ** 2) & (Y > -3.6) & (Y < 18.5)
    col = pick(CLUBW, np.clip(0.4 + np.cos(np.arctan2(Z, X) - 2.2) * 0.3, 0, 0.999))
    rag = (Y > 8) & (Y < 14) & (((Y * 1.6 + np.arctan2(Z, X) * 0.5) % 1) > 0.55)
    col[occ & rag] = RAG[1]
    for i in range(16):
        y = 7 + (i % 8) * 1.4
        a = i * 2.3
        d = np.array([math.cos(a), 0.15, math.sin(a)])
        base = np.array([d[0] * 1.0, y, d[2] * 1.0])
        m, _ = tube(X, Y, Z, [tuple(base), tuple(base + d * 2.2)], [0.18, 0.06])
        occ |= m
        col[m] = STEEL[2]
    return mesh_at(axes, v, occ, col)


def ghost_blade():
    """Josephine's: a long pale blade, broad and squared like a cleaver, with a black wrapped grip."""
    v = 0.125
    axes, (X, Y, Z) = grid(-2.5, 2.5, -3.5, 19, -0.6, 0.6, v)
    blade = (Y > 1.2) & (Y < 18) & (X > -0.6) & (X < 2.0 - np.clip((Y - 15) * 0.5, 0, 2)) & (np.abs(Z) < 0.32)
    grip = (Y > -3.2) & (Y <= 1.2) & (np.abs(X - 0.3) < 0.5) & (np.abs(Z) < 0.45)
    occ = blade | grip
    col = pick(PALE, np.clip(0.45 + X * 0.18, 0, 0.999))
    col[grip] = CANE[1]
    col[blade & (X > 1.6 - np.clip((Y - 15) * 0.5, 0, 2))] = PALE[2]
    return mesh_at(axes, v, occ, col)


def ghost_cloth():
    """Josephine's: a long white cloth gripped at one end, hanging and twisting in loose folds."""
    v = 0.125
    axes, (X, Y, Z) = grid(-3, 3, -1.5, 18, -2.5, 2.5, v)
    k = np.clip(Y / 16.0, 0, 1)
    cx = np.sin(Y * 0.45) * 1.2 * k
    cz = np.cos(Y * 0.38) * 0.9 * k
    w = 0.6 + 1.6 * np.sqrt(k)
    flat = np.abs((X - cx) * np.cos(Y * 0.3) + (Z - cz) * np.sin(Y * 0.3)) < w
    thin = np.abs(-(X - cx) * np.sin(Y * 0.3) + (Z - cz) * np.cos(Y * 0.3)) < 0.2
    edge = Y < 16.5 - (np.sin(X * 3.0) * 0.6 + 0.6)
    occ = flat & thin & (Y > -1.2) & edge
    col = pick(PALE, np.clip(0.55 + np.sin(Y * 0.9 + X) * 0.3, 0, 0.999))
    return mesh_at(axes, v, occ, col)


def ghost_rapier():
    """Linton's rapier: a long thin blade and a swept steel hilt."""
    v = 0.125
    axes, (X, Y, Z) = grid(-2.5, 2.5, -3.5, 24, -2, 2, v)
    blade = (Y > 1.6) & (Y < 23) & (np.abs(X) < 0.28 - (Y - 1.6) / 22 * 0.12) & (np.abs(Z) < 0.16)
    grip = (Y > -2.8) & (Y <= 1.0) & (X ** 2 + Z ** 2 < 0.38 ** 2)
    occ = blade | grip
    col = pick(STEEL, np.clip(0.55 + X * 0.6, 0, 0.999))
    col[grip] = CANE[1]
    # the swept hilt: a ring guard and a knuckle bow
    for a0 in np.linspace(0, math.pi * 2, 18, endpoint=False):
        p0 = (math.cos(a0) * 1.4, 1.3, math.sin(a0) * 1.4)
        p1 = (math.cos(a0 + 0.35) * 1.4, 1.3, math.sin(a0 + 0.35) * 1.4)
        m, _ = tube(X, Y, Z, [p0, p1], [0.14, 0.14])
        occ |= m
        col[m] = STEEL[3]
    m, _ = tube(X, Y, Z, [(0, 1.3, 1.4), (0, 0.2, 1.6), (0, -2.6, 0.6)], [0.13, 0.13, 0.13])
    occ |= m
    col[m] = STEEL[2]
    return mesh_at(axes, v, occ, col)


def ghost_cane():
    """Hindley's cane: a black walking stick, a brass ferrule and a bent handle."""
    v = 0.125
    axes, (X, Y, Z) = grid(-3, 3, -3, 20, -1, 1, v)
    shaft = (X ** 2 + Z ** 2 < 0.36 ** 2) & (Y > -2.8) & (Y < 17.5)
    occ = shaft.copy()
    col = pick(CANE, np.clip(0.4 + np.cos(np.arctan2(Z, X) - 2.2) * 0.3, 0, 0.999))
    col[shaft & (Y < -2.0)] = BRASS[1]
    m, _ = tube(X, Y, Z, [(0, 17.3, 0), (0.5, 18.4, 0), (1.6, 18.6, 0), (2.3, 17.8, 0)], [0.42, 0.42, 0.42, 0.42])
    occ |= m
    col[m] = CANE[2]
    return mesh_at(axes, v, occ, col)


def bat():
    from PIL import ImageFont
    v = 0.125
    axes, (X, Y, Z) = grid(-2, 2, -4.5, 22, -2, 2, v)
    # the profile: a knob, a thin handle, swelling into the barrel, a rounded end
    r = np.where(Y < -3.6, 1.15, np.where(Y < 5, 0.62 + (Y + 3.6) * 0.012,
                 np.where(Y < 12, 0.72 + (Y - 5) / 7 * 0.68, 1.4 * np.sqrt(np.clip(1 - np.clip(Y - 20.6, 0, 9) ** 2 / 1.4 ** 2, 0, 1)))))
    occ = (X ** 2 + Z ** 2 < r ** 2) & (Y > -4.4) & (Y < 22)
    ang = np.arctan2(Z, X)
    shine = np.cos(ang - 2.4)
    col = W_pick([(0x0C, 0x0C, 0x0E), (0x16, 0x16, 0x1A), (0x24, 0x24, 0x2A), (0x3C, 0x3C, 0x44)], np.clip(0.35 + shine * 0.35, 0, 0.999))
    # grip tape on the handle
    tape = (Y > -3.6) & (Y < 3.0) & ((((Y * 2.4 + ang * 0.7) % 1) > 0.8))
    col[occ & tape] = (0x2A, 0x2A, 0x30)
    # "REVENGE" scratched along the barrel's side (facing -x), white, a little ragged
    img = Image.new('L', (64, 9), 0)
    ImageDraw.Draw(img).text((1, -1), 'REVENGE', fill=255, font=ImageFont.load_default())
    bm = np.array(img) > 100
    u = ((Y - 8.5) / 11.5 * 52).astype(int)
    w = ((ang - np.pi) * 0 + (Z / 1.3 * 4 + 4.5)).astype(int)
    side = X < -0.3
    ok = side & (u >= 0) & (u < 64) & (w >= 0) & (w < 9)
    lettered = np.zeros(X.shape, bool)
    lettered[ok] = bm[np.clip(w[ok], 0, 8), np.clip(u[ok], 0, 63)]
    scratch = lettered & (RNG.random(X.shape) < 0.85)
    col[occ & scratch] = (0xD8, 0xD8, 0xDC)
    return mesh_at(axes, v, occ, col)


def W_pick(pal, v):
    return pick(pal, v)


def chain_link():
    v = 0.125
    axes, (X, Y, Z) = grid(-0.8, 0.8, -1.3, 1.3, -0.5, 0.5, v)
    ring = (np.abs(np.sqrt((X / 0.62) ** 2 + (Y / 1.05) ** 2) - 1) < 0.28) & (np.abs(Z) < 0.2)
    col = np.zeros(X.shape + (3,), np.uint8)
    col[:] = pick(IRON, np.clip(0.55 - X * 0.2 + Y * 0.1, 0, 0.999))
    return mesh_at(axes, v, ring, col)


def main():
    G.palette.clear()
    sw = sword()
    body, dl, dr = coffin()
    link = chain_link()
    bt = bat()
    out = os.path.join(A, 'models', 'entity')
    # Erlking's after the Wild Hunt's, so theirs (and their palette cells) stay as they were
    esw = sword(BLOOD, BLACKTHORN)
    ecof, eglow, ebent, ebglow = erlking_coffin()
    for name, q in (('wh_sword', sw), ('wh_coffin', body), ('wh_coffin_l', dl), ('wh_coffin_r', dr), ('wh_chain', link), ('heathcliff_bat', bt),
                    ('erlking_sword', esw), ('erlking_coffin', ecof), ('erlking_coffin_glow', eglow), ('erlking_coffin_bent', ebent), ('wh_coffin_bent', WH_BENT), ('erlking_coffin_bent_glow', ebglow),
                    ('ghost_club', ghost_club()), ('ghost_blade', ghost_blade()), ('ghost_cloth', ghost_cloth()), ('ghost_rapier', ghost_rapier()), ('ghost_cane', ghost_cane())):
        SG.write(os.path.join(out, name + '.bin'), q)
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), tuple(c) + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'wildhunt_gear.png'))
    print('quads sword', len(sw), 'coffin', len(body), len(dl), len(dr), 'palette', len(G.palette))
    # preview: sword front/side/3q, coffin closed front/3q, coffin open
    def opened(q, side):
        a = math.radians(100) * side
        piv = np.array([DOOR_HINGE * side, 0, FRONT])
        Ry = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
        return [([Ry @ (c - piv) + piv for c in cs], k) for cs, k in q]
    W = 360
    sheet = Image.new('RGB', (W * 10, 460), (60, 60, 70))
    d = ImageDraw.Draw(sheet)
    shots = [(sw, 180, 0, 'sword front', np.array([0, 16, 0]), 9.0), (sw, 270, 0, 'sword side', np.array([0, 16, 0]), 9.0),
             (sw, 215, 15, 'sword 3/4', np.array([0, 16, 0]), 9.0),
             (body + dl + dr, 180, 0, 'coffin front', np.array([0, 15, 0]), 10.0),
             (body + dl + dr, 215, 12, 'coffin 3/4', np.array([0, 15, 0]), 10.0),
             (body + opened(dl, -1) + opened(dr, 1), 180, 8, 'coffin open', np.array([0, 15, 0]), 9.0),
             (body + opened(dl, -1) + opened(dr, 1), 220, 15, 'open 3/4', np.array([0, 15, 0]), 9.0),
             (esw, 180, 0, 'erlking sword', np.array([0, 16, 0]), 9.0), (ecof + eglow, 180, 0, 'erlking coffin', np.array([0, 17, 0]), 9.5),
             (ecof + eglow, 215, 12, 'erlking coffin 3/4', np.array([0, 17, 0]), 9.5)]
    for i, (q, yaw, pitch, label, ctr, sc) in enumerate(shots):
        sheet.paste(G.render([([c - ctr for c in cs], k) for cs, k in q], yaw, pitch, W=W, H=440, scale=sc), (W * i, 20))
        d.text((W * i + 6, 4), label, fill=(230, 230, 230))
    p = os.path.join(HERE, '..', 'run-tour', 'gifs', 'wh_gear_preview.png')
    sheet.save(p)
    print('preview', p)


if __name__ == '__main__':
    main()
