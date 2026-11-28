"""Scorched Girl (F-01-02): the model, sculpted from her LobCorp sprite parts (_ref/scorched/lobcorp/prefab; my own build, no
game pixels). A 0.5 px voxel sculpt in six groups: body (a bell-shaped charred torso, the match through it), head (round,
white scribble eyes and open mouth), the two ponytails, the two thin legs. Black, drawn over with white scribbles (a scribble
image projected on each face by its normal), in three states as her sprites have: calm, uneasy, breaching (the scribbles
wilder and brighter). The match: brown wood, a red head at its front-upper end (the flame is drawn by the renderer there).

Writes models/entity/scorched_girl_{1,2,3}.bin (DreamingMesh's format; same groups, colours per state), the palette texture
textures/entity/scorched_girl.png, tools/blockbench/scorched_girl.{geo.json,png} (state 1) and a preview sheet.
Model px, y up from her feet, her face toward -z. Run: python tools/gen_scorched_model.py"""
import io
import json
import math
import os
import struct
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.argv = [sys.argv[0], '--no-preview']
import gen_onesin_model as G       # the voxel mesher, palette, Blockbench boxes and preview renderer

HERE = os.path.dirname(os.path.abspath(__file__))
A = G.A
V = 0.25
X0, X1, Y0, Y1, Z0, Z1 = -9, 9, -1, 25, -9, 8
xs = np.arange(X0, X1, V) + V / 2
ys = np.arange(Y0, Y1, V) + V / 2
zs = np.arange(Z0, Z1, V) + V / 2
X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
rng = np.random.default_rng(12)
EMPTY, CHAR, WOOD, HEAD = 0, 1, 2, 3
MATCH_A, MATCH_B = np.array([-2.2, 7.6, 2.6]), np.array([6.0, 15.6, -2.4])   # the match: through her chest, its head up beside hers
FLAME_AT = MATCH_B + (MATCH_B - MATCH_A) / np.linalg.norm(MATCH_B - MATCH_A) * 1.7


def ell(c, r):
    return ((X - c[0]) / r[0]) ** 2 + ((Y - c[1]) / r[1]) ** 2 + ((Z - c[2]) / r[2]) ** 2


def tube(a, b, r0, r1):
    """A tapered tube from a to b (radius r0 at a, r1 at b)."""
    a, b = np.array(a, float), np.array(b, float)
    d = b - a
    L2 = d @ d
    t = np.clip(((X - a[0]) * d[0] + (Y - a[1]) * d[1] + (Z - a[2]) * d[2]) / L2, 0, 1)
    px, py, pz = a[0] + d[0] * t, a[1] + d[1] * t, a[2] + d[2] * t
    r = r0 + (r1 - r0) * t
    return (X - px) ** 2 + (Y - py) ** 2 + (Z - pz) ** 2 < r * r


# ------------------------------------------------------------------ the parts
# body: a bell, narrow at the neck, wide at the hem (her dress), a little flattened front to back
bt = np.clip((Y - 6.0) / 7.2, 0, 1)                      # 0 at the hem .. 1 at the neck
br = 3.7 - 1.6 * bt ** 0.8
body = (Y > 6.0) & (Y < 13.4) & ((X / br) ** 2 + ((Z - 0.2) / (br * 0.82)) ** 2 < 1)
head = ell((0, 17.4, -0.2), (4.4, 4.3, 4.1)) < 1
tail_l = tube((-3.7, 18.8, 0.8), (-5.4, 16.2, 1.6), 1.25, 1.0) | tube((-5.4, 16.2, 1.6), (-6.0, 12.6, 1.4), 1.0, 0.45)
tail_r = tube((3.7, 18.8, 0.8), (5.4, 16.2, 1.6), 1.25, 1.0) | tube((5.4, 16.2, 1.6), (6.0, 12.6, 1.4), 1.0, 0.45)
leg_l = tube((-1.25, 6.6, 0.3), (-1.3, 0.6, 0.2), 0.62, 0.5) | (ell((-1.3, 0.45, -0.4), (0.75, 0.45, 1.0)) < 1)
leg_r = tube((1.25, 6.6, 0.3), (1.3, 0.6, 0.2), 0.62, 0.5) | (ell((1.3, 0.45, -0.4), (0.75, 0.45, 1.0)) < 1)
match = tube(MATCH_A, MATCH_B, 0.95, 0.95)
match_head = ell(MATCH_B, (1.7, 1.8, 1.7)) < 1
HEAD_PIVOT, TAIL_L, TAIL_R, HIP_L, HIP_R = (0, 13.2, 0), (-3.7, 18.8, 0.8), (3.7, 18.8, 0.8), (-1.25, 6.4, 0.3), (1.25, 6.4, 0.3)

# the face: white scribble eyes (big ovals) and an open white mouth, on the front of the head
eye = ((((X + 1.7) / 1.25) ** 2 + ((Y - 17.9) / 1.55) ** 2 < 1) | (((X - 1.7) / 1.25) ** 2 + ((Y - 17.9) / 1.55) ** 2 < 1)) & (Z < -1.5)
mouth = (((X / 1.0) ** 2 + ((Y - 15.3) / 0.75) ** 2) < 1) & (Z < -1.5)


def scribble_image(n, seed, size=256):
    """Her drawn look: white looping scribble strokes on black (n strokes; more for the later states)."""
    r = np.random.default_rng(seed)
    im = Image.new('L', (size, size), 0)
    d = ImageDraw.Draw(im)
    for _ in range(n):
        cx, cy = r.uniform(0, size), r.uniform(0, size)
        a, s = r.uniform(0, 2 * math.pi), r.uniform(6, 30)
        pts = []
        for k in range(r.integers(8, 26)):
            a += r.uniform(-1.4, 1.4)
            cx += math.cos(a) * s * 0.35
            cy += math.sin(a) * s * 0.35 + r.uniform(-2, 2)
            pts.append((cx % size, cy % size))
        for p, q in zip(pts, pts[1:]):
            if abs(p[0] - q[0]) < size / 2 and abs(p[1] - q[1]) < size / 2:
                d.line([p, q], fill=int(r.uniform(170, 255)), width=1)
    return np.asarray(im, np.float32) / 255


def paint(mat, state):
    """Colours per voxel for one state: charcoal with projected scribbles, white face marks, the match wood and head."""
    img = scribble_image([220, 300, 400][state], 40 + state)
    occ = mat != EMPTY
    n = G.normals(occ)
    ax = np.argmax(np.abs(n), axis=-1)
    u = np.where(ax == 0, Z, X)
    v = np.where(ax == 1, Z, Y)
    S = img.shape[0]
    sc = 4.0                                            # texture px per model px
    val = img[((v * sc).astype(int)) % S, ((u * sc).astype(int)) % S]
    lit = np.clip(n @ np.array([-0.4, 0.7, -0.6]) / np.linalg.norm([-0.4, 0.7, -0.6]), -1, 1) * 0.5 + 0.5
    base = np.array([0x16, 0x14, 0x18], np.float32) + 18 * lit[..., None]
    white = np.array([0xF0, 0xEE, 0xEA], np.float32) * (0.7 + 0.3 * lit[..., None])
    k = np.clip(val * [0.75, 0.85, 1.0][state], 0, 1)[..., None]
    col = base * (1 - k) + white * k
    col = np.round(col / 12) * 12                       # a few flat shades (fewer colours, bigger quads)
    col[eye & occ] = [0xF4, 0xF2, 0xEE]
    col[mouth & occ] = [0xF4, 0xF2, 0xEE]
    wood = mat == WOOD
    col[wood] = np.where((np.floor(Y[wood] * 2 + X[wood]) % 3 == 0)[:, None], [[0x5A, 0x3A, 0x22]], [[0x7A, 0x52, 0x30]])
    mh = mat == HEAD
    col[mh] = np.where((Y[mh] > MATCH_B[1] + 0.3)[:, None], [[0xE8, 0x5A, 0x2C]], [[0xB8, 0x24, 0x20]])
    return np.clip(col, 0, 255).astype(np.uint8)


GROUPS = [('body', -1, (0, 6.4, 0)), ('head', 0, HEAD_PIVOT), ('tail_l', 1, TAIL_L), ('tail_r', 1, TAIL_R), ('leg_l', -1, HIP_L), ('leg_r', -1, HIP_R)]


def group_masks():
    taken = np.zeros(X.shape, bool)
    masks = {}
    for name, part in (('body', None), ('head', head), ('tail_l', tail_l), ('tail_r', tail_r), ('leg_l', leg_l), ('leg_r', leg_r)):
        if name == 'body':
            m = np.zeros(X.shape, np.int8)
            m[body] = CHAR
            m[match] = WOOD
            m[match_head] = HEAD
        else:
            m = np.zeros(X.shape, np.int8)
            m[part & ~(body | match | match_head)] = CHAR
        m[taken] = EMPTY
        taken |= m != EMPTY
        masks[name] = m
    return masks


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


def main():
    masks = group_masks()
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, X0, Y0, Z0
    G.palette.clear()
    all_states = []
    for state in range(3):
        groups = []
        for name, parent, pivot in GROUPS:
            m = masks[name]
            col = paint(m, state)
            groups.append(((name, parent, pivot), G.mesh(m, col)))
        write(os.path.join(A, 'models', 'entity', f'scorched_girl_{state + 1}.bin'), groups)
        all_states.append(groups)
        print('state', state + 1, 'quads', sum(len(q) for _, q in groups), 'palette', len(G.palette))
    # Blockbench: state 1 as boxes (x flipped on import, as before)
    bones = []
    for (name, parent, pivot) in GROUPS:
        m = masks[name]
        cubes = []
        for lo, hi, key in G.boxes(m, paint(m, 0)):
            face = {'uv': [key % 64, key // 64], 'uv_size': [1, 1]}
            cubes.append({'origin': [-hi[0], lo[1], lo[2]], 'size': [hi[0] - lo[0], hi[1] - lo[1], hi[2] - lo[2]],
                          'uv': {f: dict(face) for f in ('north', 'south', 'east', 'west', 'up', 'down')}})
        bone = {'name': name, 'pivot': [-pivot[0], pivot[1], pivot[2]], 'cubes': cubes}
        if parent >= 0:
            bone['parent'] = GROUPS[parent][0]
        bones.append(bone)
    G.V, G.X0, G.Y0, G.Z0 = saved
    assert len(G.palette) <= 64 * 64
    tex = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % 64, i // 64), c + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'scorched_girl.png'))
    out = os.path.join(HERE, 'blockbench')
    tex.save(os.path.join(out, 'scorched_girl.png'))
    fl = Image.new('RGBA', (32, 64))
    for fy in range(64):
        for fx in range(32):
            u, v = (fx - 15.5) / 15.5, fy / 63.0              # v 0 at the top (the tip), 1 at the base
            w = 0.18 + 0.82 * math.sin(min(1.0, v * 1.15) * math.pi * 0.5) ** 1.2 * (1 - max(0, v - 0.85) / 0.15 * 0.6)
            inside = abs(u) < w
            if not inside:
                fl.putpixel((fx, fy), (0, 0, 0, 255))
                continue
            core = 1 - abs(u) / w
            heat = min(1, core * 1.3) * min(1, v * 1.6)
            r_, g_, b_ = 255, int(120 + 135 * heat), int(30 + 170 * heat ** 2)
            a_ = min(1, core * 1.6) * min(1, v * 2.5)
            fl.putpixel((fx, fy), (int(r_ * a_), int(g_ * a_), int(b_ * a_), 255))
    fl.save(os.path.join(A, 'textures', 'entity', 'scorched_flame.png'))
    # her mark: a match standing over the marked one's head (16x64: wood below, the red head on top; the flame is drawn apart)
    mk = Image.new('RGBA', (16, 64))
    for my in range(64):
        for mx in range(16):
            if my >= 14 and 5 <= mx <= 10:
                edge = mx in (5, 10) or my == 63
                grain = (mx + my // 3) % 4 == 0
                mk.putpixel((mx, my), (0x3A, 0x24, 0x14, 255) if edge else (0x5A, 0x3A, 0x22, 255) if grain else (0x7A, 0x52, 0x30, 255))
            elif ((mx - 7.5) / 5.6) ** 2 + ((my - 9.5) / 7.2) ** 2 < 1:
                top = my < 8
                mk.putpixel((mx, my), (0xE8, 0x5A, 0x2C, 255) if top else (0xB8, 0x24, 0x20, 255))
    mk.save(os.path.join(A, 'textures', 'entity', 'scorched_mark.png'))
    json.dump({'format_version': '1.12.0', 'minecraft:geometry': [{'description': {'identifier': 'geometry.scorched_girl', 'texture_width': 64, 'texture_height': 64,
              'visible_bounds_width': 2, 'visible_bounds_height': 2, 'visible_bounds_offset': [0, 0.7, 0]}, 'bones': bones}]},
              open(os.path.join(out, 'scorched_girl.geo.json'), 'w'))
    print('geo cubes', sum(len(b['cubes']) for b in bones), 'flame at', np.round(FLAME_AT, 2))
    # preview: the three states from the front, then state 1 from three more sides, beside her sprite
    lift = lambda qs: [([c - np.array([0, 9.5, 0]) for c in cs], k) for cs, k in qs]
    flat = lift([q for _, qs in all_states[0] for q in qs])
    views = [G.render(lift([q for _, qs in all_states[s] for q in qs]), 180, 0, scale=14) for s in range(3)]
    views += [G.render(flat, a, p, scale=14) for a, p in ((225, 10), (270, 0), (0, 0))]
    ref = Image.open(os.path.join(HERE, '..', '_ref', 'scorched', 'lobcorp', 'assets', [f for f in os.listdir(os.path.join(HERE, '..', '_ref', 'scorched', 'lobcorp', 'assets'))
                                                                                        if f.startswith('Sprite_matchgirl')][-1])).convert('RGBA')
    sheet = Image.new('RGB', (360 * 7, 440), (60, 60, 66))
    rb = Image.new('RGBA', ref.size, (60, 60, 66, 255)); rb.alpha_composite(ref); rb = rb.convert('RGB'); rb.thumbnail((360, 420))
    sheet.paste(rb, (0, 20))
    d = ImageDraw.Draw(sheet)
    for i, (im, lab) in enumerate(zip(views, ['calm', 'uneasy', 'breaching', 'three-quarter', 'side', 'back'])):
        sheet.paste(im, (360 * (i + 1), 20))
        d.text((360 * (i + 1) + 6, 4), lab, fill=(230, 230, 230))
    d.text((6, 4), 'LobCorp art (reference)', fill=(230, 230, 230))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'scorched_preview.png'))


if __name__ == '__main__':
    main()
