"""Renders the Dreaming Current's animations to GIFs from tools/blockbench/dreaming_current.bbmodel (+ dreaming_anims), with
the same bone math the mod uses: a small z-buffered rasteriser over the cubes and their per-face UVs.

Run: python tools/preview_dreaming.py [anim ...]   -> run-tour/gifs/dreaming_<anim>.gif and a contact sheet
"""
import json, math, os, sys, base64, io
import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import dreaming_anims as DA

OUT = os.path.join(HERE, '..', 'run-tour', 'gifs')
W = H = 300
FPS = 15


def rot(deg):
    x, y, z = (math.radians(a) for a in deg)
    Rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    Ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    Rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def M4(R=None, t=(0, 0, 0)):
    m = np.eye(4)
    if R is not None:
        m[:3, :3] = R
    m[:3, 3] = t
    return m


FACES = {  # corners TL, TR, BR, BL seen from outside, as (x, y, z) picks of (from=0 / to=1)
    'north': [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)],
    'south': [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)],
    'east': [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)],
    'west': [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)],
    'up': [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)],
    'down': [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)],
}
SHADE = {'up': 1.0, 'down': 0.55, 'north': 0.82, 'south': 0.82, 'east': 0.7, 'west': 0.7}


def load():
    m = json.load(open(os.path.join(HERE, 'blockbench', 'dreaming_current.bbmodel')))
    src = m['textures'][0]['source'].split(',', 1)[1]
    tex = np.asarray(Image.open(io.BytesIO(base64.b64decode(src))).convert('RGBA'), np.float32)
    els = {e['uuid']: e for e in m['elements']}
    groups = []  # (name, origin, rest_rot, parent_index, [elements])

    def walk(g, parent):
        idx = len(groups)
        groups.append((g['name'], np.array(g['origin'], float), g['rotation'], parent, [els[c] for c in g['children'] if isinstance(c, str)]))
        for c in g['children']:
            if isinstance(c, dict):
                walk(c, idx)

    for g in m['outliner']:
        walk(g, -1)
    return groups, tex


def pose(groups, anim, t):
    world = []
    for name, o, r, parent, _ in groups:
        ar = DA.sample(anim, name, 'rot', t) if anim else (0, 0, 0)
        ap = DA.sample(anim, name, 'pos', t) if anim else (0, 0, 0)
        R = rot([r[0] + ar[0], r[1] + ar[1], r[2] + ar[2]])
        local = M4(None, ap) @ M4(None, o) @ M4(R) @ M4(None, -o)
        world.append((world[parent] if parent >= 0 else np.eye(4)) @ local)
    return world


def render(groups, tex, world, yaw=120, pitch=12, scale=6.2, center=(0, 15, 0)):
    cam = rot([pitch, 0, 0]) @ rot([0, yaw, 0])
    img = np.zeros((H, W, 3), np.float32) + 255
    zb = np.full((H, W), 1e9, np.float32)
    TH, TW = tex.shape[:2]
    c = np.array(center, float)
    for (name, o, r, parent, elems), Mw in zip(groups, world):
        for e in elems:
            f, to = np.array(e['from']), np.array(e['to'])
            for fn, fd in e['faces'].items():
                if 'uv' not in fd:
                    continue
                P = np.array([[to[i] if s else f[i] for i, s in enumerate(k)] for k in FACES[fn]])
                Pw = (Mw @ np.c_[P, np.ones(4)].T).T[:, :3]
                Pc = (cam @ (Pw - c).T).T
                n = np.cross(Pc[1] - Pc[0], Pc[3] - Pc[0])
                if n[2] >= 0:      # the corner order winds inward, so a face toward the viewer (+z) has n.z < 0
                    continue
                S = np.c_[W / 2 + Pc[:, 0] * scale, H * 0.6 - Pc[:, 1] * scale]
                u1, v1, u2, v2 = fd['uv']
                UV = np.array([(u1, v1), (u2, v1), (u2, v2), (u1, v2)])
                shade = SHADE[fn]
                for tri in ((0, 1, 2), (0, 2, 3)):
                    Pt, Ut, Zt = S[list(tri)], UV[list(tri)], Pc[list(tri), 2]
                    x0, y0 = np.floor(Pt.min(0)).astype(int)
                    x1, y1 = np.ceil(Pt.max(0)).astype(int)
                    x0, y0, x1, y1 = max(x0, 0), max(y0, 0), min(x1, W - 1), min(y1, H - 1)
                    if x1 < x0 or y1 < y0:
                        continue
                    T = np.array([[Pt[0, 0], Pt[1, 0], Pt[2, 0]], [Pt[0, 1], Pt[1, 1], Pt[2, 1]], [1, 1, 1]])
                    if abs(np.linalg.det(T)) < 1e-9:
                        continue
                    ys, xs = np.mgrid[y0:y1 + 1, x0:x1 + 1]
                    B = np.linalg.inv(T) @ np.stack([xs.ravel() + 0.5, ys.ravel() + 0.5, np.ones(xs.size)])
                    ins = (B >= -1e-3).all(0)
                    if not ins.any():
                        continue
                    B = B[:, ins]
                    X, Y = xs.ravel()[ins], ys.ravel()[ins]
                    z = -(Zt @ B)
                    uv = Ut.T @ B
                    tu = np.clip(uv[0].astype(int), 0, TW - 1)
                    tv = np.clip(uv[1].astype(int), 0, TH - 1)
                    col = tex[tv, tu]
                    ok = (z < zb[Y, X]) & (col[:, 3] > 10)
                    zb[Y[ok], X[ok]] = z[ok]
                    img[Y[ok], X[ok]] = col[ok, :3] * shade
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


def main():
    os.makedirs(OUT, exist_ok=True)
    groups, tex = load()
    anims = DA.build()
    names = sys.argv[1:] or list(anims)
    sheet = []
    for name in names:
        a = anims[name]
        n = max(2, int(round(a.length * FPS)))
        frames = []
        for i in range(n + (0 if a.loop else 1)):
            t = a.length * i / n
            frames.append(render(groups, tex, pose(groups, a, t)))
        if not a.loop:
            frames += [frames[-1]] * 8   # hold the last pose a moment
        frames[0].save(os.path.join(OUT, 'dreaming_%s.gif' % name), save_all=True, append_images=frames[1:],
                       duration=int(1000 / FPS), loop=0)
        sheet.append((name, frames[len(frames) // 3]))
        print(name, len(frames), 'frames')
    S = Image.new('RGB', (W * len(sheet), H + 20), (255, 255, 255))
    d = ImageDraw.Draw(S)
    for k, (nm, fr) in enumerate(sheet):
        S.paste(fr, (k * W, 20))
        d.text((k * W + 8, 4), nm, fill=(0, 0, 0))
    S.save(os.path.join(OUT, 'dreaming_sheet.png'))


if __name__ == '__main__':
    main()
