"""Offline look at a PlayerModel skin plus its extra parts (tools/gen_heathcliff.py's spec), texel by texel, Minecraft's box
UV and ModelPart posing (translate to the pivot, then rotate Z, Y, X). Optional poses rotate the player parts.
Run: python tools/preview_humanoid.py <name> [--pose riding]   -> run-tour/gifs/hum_<name>.png (front, 3/4, side, back, 3/4 back)
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
OUT = os.path.join(HERE, '..', 'run-tour', 'gifs')
K = 2
PLAYER = {
    'head': ((0, 0, 0), [((0, 0), (-4, -8, -4), (8, 8, 8), 0.0), ((32, 0), (-4, -8, -4), (8, 8, 8), 0.5)]),
    'body': ((0, 0, 0), [((16, 16), (-4, 0, -2), (8, 12, 4), 0.0), ((16, 32), (-4, 0, -2), (8, 12, 4), 0.25)]),
    'right_arm': ((-5, 2, 0), [((40, 16), (-3, -2, -2), (4, 12, 4), 0.0), ((40, 32), (-3, -2, -2), (4, 12, 4), 0.25)]),
    'left_arm': ((5, 2, 0), [((32, 48), (-1, -2, -2), (4, 12, 4), 0.0), ((48, 48), (-1, -2, -2), (4, 12, 4), 0.25)]),
    'right_leg': ((-1.9, 12, 0), [((0, 16), (-2, 0, -2), (4, 12, 4), 0.0), ((0, 32), (-2, 0, -2), (4, 12, 4), 0.25)]),
    'left_leg': ((1.9, 12, 0), [((16, 48), (-2, 0, -2), (4, 12, 4), 0.0), ((0, 48), (-2, 0, -2), (4, 12, 4), 0.25)]),
}
POSES = {
    'stand': {},
    'riding': {'right_leg': (-0.9, 0.15, 0.62), 'left_leg': (-0.9, -0.15, -0.62), 'right_arm': (-0.7, 0, 0.1), 'left_arm': (-0.5, 0, -0.1)},
    'walk': {'right_leg': (0.5, 0, 0), 'left_leg': (-0.5, 0, 0), 'right_arm': (-0.5, 0, 0), 'left_arm': (0.5, 0, 0)},
}


def rot(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def M(pivot, r):
    m = np.eye(4)
    m[:3, :3] = rot(*r)
    m[:3, 3] = pivot
    return m


def box_texels(uv, frm, size, inflate, tex):
    """Every texel of a box as (4 corners in the part's space, rgba)."""
    u, v = uv
    x0, y0, z0 = frm
    w, h, d = size
    g = inflate
    X0, Y0, Z0, X1, Y1, Z1 = x0 - g, y0 - g, z0 - g, x0 + w + g, y0 + h + g, z0 + d + g
    sx, sy, sz = (X1 - X0) / (w * K), (Y1 - Y0) / (h * K), (Z1 - Z0) / (d * K)
    out = []

    def face(ru, rv, nu, nv, corner):
        for j in range(nv):
            for i in range(nu):
                px, py = int(round((ru) * K)) + i, int(round((rv) * K)) + j
                if py >= tex.shape[0] or px >= tex.shape[1]:
                    continue
                c = tex[py, px]
                if c[3] < 128:
                    continue
                out.append((corner(i, j), c))
    W, H, D = int(w * K), int(h * K), int(d * K)
    face(u + d, v + d, W, H, lambda i, j: [(X0 + i * sx, Y0 + j * sy, Z0), (X0 + (i + 1) * sx, Y0 + j * sy, Z0), (X0 + (i + 1) * sx, Y0 + (j + 1) * sy, Z0), (X0 + i * sx, Y0 + (j + 1) * sy, Z0)])
    face(u + 2 * d + w, v + d, W, H, lambda i, j: [(X1 - i * sx, Y0 + j * sy, Z1), (X1 - (i + 1) * sx, Y0 + j * sy, Z1), (X1 - (i + 1) * sx, Y0 + (j + 1) * sy, Z1), (X1 - i * sx, Y0 + (j + 1) * sy, Z1)])
    face(u, v + d, D, H, lambda i, j: [(X0, Y0 + j * sy, Z1 - i * sz), (X0, Y0 + j * sy, Z1 - (i + 1) * sz), (X0, Y0 + (j + 1) * sy, Z1 - (i + 1) * sz), (X0, Y0 + (j + 1) * sy, Z1 - i * sz)])
    face(u + d + w, v + d, D, H, lambda i, j: [(X1, Y0 + j * sy, Z0 + i * sz), (X1, Y0 + j * sy, Z0 + (i + 1) * sz), (X1, Y0 + (j + 1) * sy, Z0 + (i + 1) * sz), (X1, Y0 + (j + 1) * sy, Z0 + i * sz)])
    face(u + d, v, W, D, lambda i, j: [(X0 + i * sx, Y0, Z1 - j * sz), (X0 + (i + 1) * sx, Y0, Z1 - j * sz), (X0 + (i + 1) * sx, Y0, Z1 - (j + 1) * sz), (X0 + i * sx, Y0, Z1 - (j + 1) * sz)])
    face(u + d + w, v, W, D, lambda i, j: [(X0 + i * sx, Y1, Z0 + j * sz), (X0 + (i + 1) * sx, Y1, Z0 + j * sz), (X0 + (i + 1) * sx, Y1, Z0 + (j + 1) * sz), (X0 + i * sx, Y1, Z0 + (j + 1) * sz)])
    return out


def box_texels_half(uv, frm, size, inflate, tex, lower, split=6):
    """Half of a limb box, split at `split` units down its height (the elbow): the upper half shows the box's top face and
    the first `split` rows of its sides; the lower half the remaining rows and the bottom face. The cut faces are hidden in
    the joint. frm/size describe the half itself (its own height)."""
    u, v = uv
    w, h, d = size
    H_full = 12
    out = []
    full = box_texels(uv, (frm[0], frm[1] - (split if lower else 0), frm[2]), (w, H_full, d), inflate, tex)
    # keep only texels on this half's span of the full box, then move the lower half up to its own origin
    y_lo, y_hi = (frm[1] - split, frm[1]) if not lower else (frm[1] - split + split, frm[1] - split + H_full)
    for cs, c in full:
        ys = [p[1] for p in cs]
        if lower and min(ys) >= frm[1] - inflate - 1e-6 + 0 and True:
            pass
        out.append((cs, c))
    return out


def arm_texels(uv, frm, size, inflate, tex, lower, split=6, overlap=0.0):
    """The texels of an arm box, keeping only one half (upper: y < split, lower: y >= split in the box's own rows), plus a
    cap over the cut (the arm's top face texture), so a bent elbow shows no hole into the limb."""
    full = box_texels(uv, frm, size, inflate, tex)
    y_cut = frm[1] + split
    keep = []
    for cs, c in full:
        ym = sum(p[1] for p in cs) / 4
        # each half runs `overlap` past the cut, so a bend never opens a gap at the joint
        if (not lower and ym < y_cut + overlap) or (lower and ym >= y_cut - overlap):
            keep.append((cs, c))
    # the cap: the top face's texels, moved down to where this half ends
    top = [(cs, c) for cs, c in box_texels(uv, frm, size, inflate, tex) if all(abs(p[1] - (frm[1] - inflate)) < 1e-6 for p in cs)]
    dy = (y_cut + (overlap if not lower else -overlap)) - (frm[1] - inflate)
    keep += [([(p[0], p[1] + dy, p[2]) for p in cs], c) for cs, c in top]
    return keep


def build_gear(pose='stand'):
    """The stand-in player with the Wild Hunt gear worn over it (the gear's model inflated past the player's layers)."""
    skin = np.asarray(Image.open(os.path.join(HERE, 'blockbench', 'preview_player.png')).convert('RGBA'))
    gear = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'heathcliff', 'wild_hunt_gear.png')).convert('RGBA'))
    spec = json.load(open(os.path.join(A, 'models', 'entity', 'wild_hunt_gear_parts.json')))
    ptex = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'heathcliff', 'wild_hunt_gear_parts.png')).convert('RGBA'))
    mats, quads = {}, []
    for pn, (piv, boxes) in PLAYER.items():
        m = M(np.array(piv, float), POSES[pose].get(pn, (0, 0, 0)))
        mats[pn] = m
        bend = POSES[pose].get(pn + '_elbow')
        for i, (uv, frm, size, inf) in enumerate(boxes):
            for tex, infl in ((skin, inf), (gear, spec['inner'] if i == 0 else spec['outer'])):
                if bend is None:
                    for cs, c in box_texels(uv, frm, size, infl, tex):
                        quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
                    continue
                # an elbow: the upper half on the shoulder, the lower half turned about the elbow (box y 4 = 6 down from -2)
                elbow = np.array([frm[0] + size[0] / 2, frm[1] + 6, 0.0])
                ml = m @ M(elbow, bend) @ M(-elbow, (0, 0, 0))
                mats[pn + '_lower'] = ml
                ov = 1.5 if tex is gear else 0.5
                for cs, c in arm_texels(uv, frm, size, infl, tex, False, overlap=ov):
                    quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
                for cs, c in arm_texels(uv, frm, size, infl, tex, True, overlap=ov):
                    quads.append(([(ml @ np.array([*p, 1]))[:3] for p in cs], c))
    for p in spec['parts']:
        m = mats[p['parent']] @ M(np.array(p['pivot'], float), p['rot'])
        mats[p['name']] = m
        for b in p['boxes']:
            for cs, c in box_texels(b['uv'], b['from'], b['size'], b.get('inflate', 0.0), ptex):
                quads.append(([(m @ np.array([*q, 1]))[:3] for q in cs], c))
    return quads


def build(name, pose='stand'):
    if name == 'gear':
        return build_gear(pose)
    skin = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'heathcliff', name + '.png')).convert('RGBA'))
    spec = json.load(open(os.path.join(A, 'models', 'entity', name + '_parts.json')))
    ptex = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'heathcliff', name + '_parts.png')).convert('RGBA'))
    mats, quads = {}, []
    for pn, (piv, boxes) in PLAYER.items():
        m = M(np.array(piv, float), POSES[pose].get(pn, (0, 0, 0)))
        mats[pn] = m
        for uv, frm, size, inf in boxes:
            for cs, c in box_texels(uv, frm, size, inf, skin):
                quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
    for p in spec['parts']:
        m = mats[p['parent']] @ M(np.array(p['pivot'], float), p['rot'])
        mats[p['name']] = m
        for b in p['boxes']:
            for cs, c in box_texels(b['uv'], b['from'], b['size'], b.get('inflate', 0.0), ptex):
                quads.append(([(m @ np.array([*q, 1]))[:3] for q in cs], c))
    return quads


def render(quads, yaw, pitch=8, size=420, scale=12.0, center=(0, 9, 0)):
    img = Image.new('RGB', (size, int(size * 1.3)), (70, 72, 84))
    dr = ImageDraw.Draw(img)
    cy, sy_, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    items = []
    light = np.array([0.35, -0.75, -0.55]); light /= np.linalg.norm(light)
    for cs, c in quads:
        P = np.array(cs) - np.array(center)
        x = P[:, 0] * cy - P[:, 2] * sy_
        z = P[:, 0] * sy_ + P[:, 2] * cy
        y = P[:, 1] * cp + z * sp
        z2 = -P[:, 1] * sp + z * cp
        e1, e2 = P[1] - P[0], P[3] - P[0]
        n = np.cross(e1, e2)
        nl = np.linalg.norm(n)
        if nl < 1e-9:
            continue
        n /= nl
        # facing the camera? (camera looks along +z' after the yaw; front of the model is -z)
        vz = n[0] * sy_ + n[2] * cy
        vz2 = -n[1] * sp + vz * cp
        shade = 0.72 + 0.28 * abs(float(n @ light))
        items.append((z2.mean(), [(size / 2 + x[k] * scale, size * 0.58 + y[k] * scale) for k in range(4)], tuple(int(v * shade) for v in c[:3])))
    for _, poly, col in sorted(items, key=lambda t: -t[0]):
        dr.polygon(poly, fill=col)
    return img


def mount_quads():
    """Dullahan (tools/gen_dullahan.py) under him: its model px (y up from the hooves) moved so its seat is under his hips."""
    import struct
    b = open(os.path.join(A, 'models', 'entity', 'dullahan.bin'), 'rb').read()
    tex = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'dullahan.png')).convert('RGBA'))
    o, n = 12, struct.unpack('>i', b[8:12])[0]
    out = []
    for _ in range(n):
        ln = struct.unpack('>H', b[o:o + 2])[0]; o += 2 + ln
        o += 28
        q = struct.unpack('>i', b[o:o + 4])[0]; o += 4
        arr = np.frombuffer(b[o:o + q * 80], dtype='>f4').reshape(q, 4, 5); o += q * 80
        for quad in arr:
            u, v = int(quad[0, 3] * 64), int(quad[0, 4] * 64)
            out.append(([(c[0], 12.5 - (c[1] - 38.5), c[2] - 1.0) for c in quad[:, :3]], tex[v, u]))
    return out


def main():
    name = sys.argv[1]
    pose = sys.argv[sys.argv.index('--pose') + 1] if '--pose' in sys.argv else 'stand'
    q = build(name, pose)
    if '--mount' in sys.argv:
        q += mount_quads()
    views = [(0, 6), (35, 8), (90, 4), (180, 6), (215, 8)]
    mounted = '--mount' in sys.argv
    sheet = Image.new('RGB', (420 * len(views), 546))
    for i, (y, p) in enumerate(views):
        sheet.paste(render(q, y + (90 if mounted and i == 0 else 0), p, scale=6.0 if mounted else 12.0, center=(0, 22, 0) if mounted else (0, 9, 0)), (420 * i, 0))
    out = os.path.join(OUT, f'hum_{name}{"" if pose == "stand" else "_" + pose}{"_mounted" if "--mount" in sys.argv else ""}.png')
    sheet.save(out)
    print('wrote', out)


if __name__ == '__main__':
    main()
