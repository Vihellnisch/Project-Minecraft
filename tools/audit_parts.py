"""Checks a parts model (a *_parts.json spec, its texture, posed the way the renderer holds it) for the kinds of bug that are
easy to miss on a turntable:

  floating   parts that touch nothing: no other box of the model and no part of the body they're worn on
  hollow     box faces that show see-through texels in game (Minecraft maps a face's exact fractional UV rectangle, so a
             thin box's face can sample texture that was never painted)
  clip       a weapon running into the head (the face, the hat)
  zero       boxes with a side under a pixel thick (listed only; thin raised trim is meant to be)

python -E tools/audit_parts.py lei_heng soldato_a soldato_b thumb_gear [--seal]
  --seal fills every texel a face samples but that was left unpainted, from the face's own nearest painted texel, and saves
  the texture (what tools/gen_thumb_wear.seal does at generation).
"""
import json
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import preview_humanoid as ph  # noqa: E402

A = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
K = ph.K


def face_rects(uv, size):
    """Minecraft's UV rectangles (in texels, floats) for a box's six faces, as Cube lays them out."""
    u, v = uv
    w, h, d = size
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}


def sampled(rect):
    """The texels a face samples, each with how much of the face it covers (0 to 1)."""
    x, y, w, h = (t * K for t in rect)
    out = []
    if w <= 0 or h <= 0:
        return out
    for py in range(int(np.floor(y + 1e-6)), int(np.ceil(y + h - 1e-6))):
        cy = min(py + 1, y + h) - max(py, y)
        for px in range(int(np.floor(x + 1e-6)), int(np.ceil(x + w - 1e-6))):
            cx = min(px + 1, x + w) - max(px, x)
            out.append((px, py, (cx * cy) / (w * h)))
    return out


def holes(spec, tex):
    """Faces with see-through texels: (part, box index, face, share of the face that's see-through)."""
    found = []
    for p in spec['parts']:
        for i, b in enumerate(p['boxes']):
            for f, r in face_rects(b['uv'], b['size']).items():
                bad = sum(c for px, py, c in sampled(r) if py >= tex.shape[0] or px >= tex.shape[1] or tex[py, px, 3] < 128)
                if bad > 0.02:
                    found.append((p['name'], i, f, bad))
    return found


def seal(spec, tex):
    """Fills each face's unpainted sampled texels from the nearest painted texel of the same face (or of the box)."""
    n = 0
    for p in spec['parts']:
        for b in p['boxes']:
            rects = face_rects(b['uv'], b['size'])
            box_px = [(px, py) for r in rects.values() for px, py, _ in sampled(r)
                      if py < tex.shape[0] and px < tex.shape[1] and tex[py, px, 3] >= 128]
            for f, r in rects.items():
                cells = [(px, py) for px, py, _ in sampled(r) if py < tex.shape[0] and px < tex.shape[1]]
                good = [(px, py) for px, py in cells if tex[py, px, 3] >= 128] or box_px
                if not good:
                    continue
                g = np.array(good)
                for px, py in cells:
                    if tex[py, px, 3] >= 128:
                        continue
                    j = int(np.argmin((g[:, 0] - px) ** 2 + (g[:, 1] - py) ** 2))
                    tex[py, px] = tex[g[j, 1], g[j, 0]]
                    n += 1
    return n


# ------------------------------------------------------------------------------------------------- floating parts

def obb(m, frm, size, inf=0.0):
    """A box as (centre, axes (3x3, columns), half sizes) in model space."""
    lo = np.array(frm, float) - inf
    hs = np.array(size, float) / 2 + inf
    c = (m @ np.array([*(lo + hs), 1]))[:3]
    return c, m[:3, :3], hs


def overlap(a, b, gap=0.12):
    """Whether two oriented boxes touch or overlap (within gap), by separating axes."""
    ca, ra, ha = a
    cb, rb, hb = b
    t = cb - ca
    axes = [ra[:, i] for i in range(3)] + [rb[:, i] for i in range(3)]
    axes += [np.cross(ra[:, i], rb[:, j]) for i in range(3) for j in range(3)]
    for ax in axes:
        n = np.linalg.norm(ax)
        if n < 1e-6:
            continue
        ax = ax / n
        pa = sum(ha[i] * abs(ra[:, i] @ ax) for i in range(3))
        pb = sum(hb[i] * abs(rb[:, i] @ ax) for i in range(3))
        if abs(t @ ax) > pa + pb + gap:
            return False
    return True


def boxes_of(spec, pose, hide=()):
    """Every box (posed): the body's own, then the parts'. Returns [(owner, label, obb)]."""
    mats, out = {}, []
    for pn, (piv, bx) in ph.PLAYER.items():
        m = ph.M(np.array(piv, float), pose.get(pn, (0, 0, 0)))
        mats[pn] = m
        for uv, frm, size, inf in bx:
            out.append(('BODY', pn, obb(m, frm, size, inf)))
    for p in spec['parts']:
        m = mats[p['parent']] @ ph.M(np.array(p['pivot'], float), p['rot'])
        mats[p['name']] = m
        if p['name'] in hide or p['parent'] in hide:
            continue
        for i, b in enumerate(p['boxes']):
            out.append((p['name'], f"{p['name']}#{i}", obb(m, b['from'], b['size'], b.get('inflate', 0.0))))
    return out, mats


def floating(spec, pose, hide=()):
    """Boxes not connected (touching, chain by chain) to the body: [(label, of its group)]."""
    bx, _ = boxes_of(spec, pose, hide)
    n = len(bx)
    adj = [[] for _ in range(n)]
    for i in range(n):
        for j in range(i + 1, n):
            if bx[i][0] == 'BODY' and bx[j][0] == 'BODY':
                continue
            if overlap(bx[i][2], bx[j][2]):
                adj[i].append(j)
                adj[j].append(i)
    seen = set(i for i in range(n) if bx[i][0] == 'BODY')
    todo = list(seen)
    while todo:
        k = todo.pop()
        for j in adj[k]:
            if j not in seen:
                seen.add(j)
                todo.append(j)
    return [bx[i][1] for i in range(n) if i not in seen]


WEAPONS = ('rifle', 'dadao')


def clips(spec, pose, hide=()):
    """Weapon boxes running into the head (the face, the hat brim): [(weapon box, head box)]."""
    bx, _ = boxes_of(spec, pose, hide)
    heads = [b for b in bx if b[1] == 'head' or b[0] in ('hat', 'hat_brim', 'hair_back', 'hair_r', 'hair_l')]
    return [(w[1], h[1]) for w in bx if w[0].startswith(WEAPONS) for h in heads if overlap(w[2], h[2], gap=0.0)]


def zero(spec):
    return [(p['name'], i, b['size']) for p in spec['parts'] for i, b in enumerate(p['boxes']) if min(b['size']) * K < 0.99]


def main():
    import gen_thumb_wear as tw
    names = [a for a in sys.argv[1:] if not a.startswith('--')]
    for name in names:
        spec_path = os.path.join(A, 'models', 'entity', name + '_parts.json')
        spec = json.load(open(spec_path))
        tex_path = os.path.join(A, 'textures', 'entity', 'thumb', name + '_parts.png')
        if 'texture' in spec:                                     # (the spec says where its sheet is: armor keeps it elsewhere)
            tex_path = os.path.join(A, spec['texture'].split(':', 1)[1])
        tex = np.array(Image.open(tex_path).convert('RGBA'))
        pose = {}
        if tw.POSES.get(name) == 'port':
            pose = {arm: (a, b, 0) for arm, (a, b) in (('right_arm', tw.SOLDATO_ARMS['right']), ('left_arm', tw.SOLDATO_ARMS['left']))}
        h = holes(spec, tex)
        fl = floating(spec, pose, tw.HIDE)
        z = zero(spec)
        cl = clips(spec, pose, tw.HIDE)
        print(f'== {name}: {len(h)} hollow faces, {len(fl)} floating boxes, {len(cl)} weapon clips, {len(z)} sub-pixel boxes')
        for w, hd in cl:
            print(f'   clip     {w} into {hd}')
        for part, i, f, bad in sorted(h, key=lambda t: -t[3])[:40]:
            print(f'   hollow   {part}#{i} {f}: {bad * 100:.0f}% see-through')
        for lab in fl:
            print(f'   floating {lab}')
        for part, i, size in z:
            print(f'   zero     {part}#{i} size {size}')
        if '--seal' in sys.argv:
            print(f'   sealed {seal(spec, tex)} texels')
            Image.fromarray(tex, 'RGBA').save(tex_path)


if __name__ == '__main__':
    main()
