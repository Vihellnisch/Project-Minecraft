"""Renders the Mountain's animations offline from its DRMC meshes (models/entity/mountain_N.bin) and mountain.json, with
DreamingMesh's posing (world = parent * T(pos) * T(pivot) * Rz*Ry*Rx * T(-pivot), the lid/teeth rule): painter-sorted quads.

Run: python tools/preview_mountain.py anim:level [anim:level ...] [--yaw 90] [--frames 12]
  -> run-tour/gifs/mprev_<anim>_<level>.gif and a contact sheet mprev_<anim>_<level>.png (yaw 90 = side view, front to the left)
"""
import json, math, os, struct, sys
import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
OUT = os.path.join(HERE, '..', 'run-tour', 'gifs')


def load_mesh(lv):
    b = open(os.path.join(A, 'models', 'entity', f'mountain_{lv}.bin'), 'rb').read()
    o = 12
    n = struct.unpack('>i', b[8:12])[0]
    groups = []
    for _ in range(n):
        ln = struct.unpack('>H', b[o:o + 2])[0]; o += 2
        name = b[o:o + ln].decode(); o += ln
        parent, *f = struct.unpack('>i6f', b[o:o + 28]); o += 28
        q = struct.unpack('>i', b[o:o + 4])[0]; o += 4
        arr = np.frombuffer(b[o:o + q * 80], dtype='>f4').astype(np.float32).reshape(q, 4, 5); o += q * 80
        groups.append((name, parent, np.array(f[:3]), arr))
    return groups


def sample(ch, t):
    if not ch:
        return None
    if t <= ch[0][0]:
        return ch[0][1:]
    for a, b in zip(ch, ch[1:]):
        if a[0] <= t <= b[0]:
            k = (t - a[0]) / max(b[0] - a[0], 1e-9)
            return [a[i] + (b[i] - a[i]) * k for i in (1, 2, 3)]
    return ch[-1][1:]


def R(rx, ry, rz):
    x, y, z = (math.radians(v) for v in (rx, ry, rz))
    Rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    Ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    Rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def T(v):
    m = np.eye(4); m[:3, 3] = v; return m


def pose(groups, anim, t):
    bones = anim['bones'] if anim else {}
    world, shut, out = [], set(), []
    for g, (name, parent, piv, q) in enumerate(groups):
        m = np.eye(4) if parent < 0 else world[parent].copy()
        bn = bones.get(name, {})
        if name.startswith('teeth') and name[5:] in shut:
            world.append(m); continue
        p = sample(bn.get('pos'), t)
        if name.startswith('lid'):
            if p is None or p[1] < 500:
                world.append(m); continue
            shut.add(name[3:]); p = [p[0], p[1] - 1000, p[2]]
        if p is not None:
            m = m @ T(p)
        r = sample(bn.get('rot'), t) or [0, 0, 0]
        rm = np.eye(4); rm[:3, :3] = R(*r)
        m = m @ T(piv) @ rm @ T(-piv)
        world.append(m)
        out.append((m, q))
    return out


def render(posed, tex, yaw=-90, pitch=8, size=420, scale=2.6, center=(0, 50, 25)):
    img = Image.new('RGB', (size, size), (70, 70, 85))
    dr = ImageDraw.Draw(img)
    cy, sy, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    polys, depth, cols = [], [], []
    light = np.array([0.4, 0.8, -0.45]); light /= np.linalg.norm(light)
    for m, q in posed:
        P = q[:, :, :3].reshape(-1, 3)
        W = (np.c_[P, np.ones(len(P))] @ m.T)[:, :3].reshape(-1, 4, 3) - np.array(center)
        x = W[..., 0] * cy - W[..., 2] * sy
        z = W[..., 0] * sy + W[..., 2] * cy
        y = W[..., 1]
        y2 = y * cp - z * sp
        z2 = y * sp + z * cp
        e1 = W[:, 3] - W[:, 0]; e2 = W[:, 1] - W[:, 0]
        nrm = np.cross(e1, e2); nrm /= (np.linalg.norm(nrm, axis=1, keepdims=True) + 1e-9)
        shade = 0.55 + 0.45 * np.clip(nrm @ light, 0, 1)
        u = np.clip((q[:, 0, 3] * 64).astype(int), 0, 63); v = np.clip((q[:, 0, 4] * 64).astype(int), 0, 63)
        c = tex[v, u, :3] * shade[:, None]
        sx = size / 2 + x * scale; syy = size * 0.72 - y2 * scale
        polys.append(np.stack([sx, syy], -1)); depth.append(z2.mean(1)); cols.append(c)
    if not polys:
        return img
    polys = np.concatenate(polys); depth = np.concatenate(depth); cols = np.concatenate(cols)
    for k in np.argsort(-depth):
        dr.polygon([tuple(p) for p in polys[k]], fill=tuple(int(v) for v in cols[k]))
    return img


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    opts = dict(zip(sys.argv[1::1], sys.argv[2::1]))
    yaw = float(opts.get("--yaw", -90)); nf = int(opts.get('--frames', 12))
    anims = json.load(open(os.path.join(A, 'animations', 'mountain.json')))
    tex = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'mountain.png')).convert('RGBA')).astype(float)
    for a in args:
        if a.replace('.', '').replace('-', '').isdigit():
            continue
        name, lv = a.split(':')
        groups = load_mesh(int(lv)); an = anims[name]
        L = an['length']
        frames = [render(pose(groups, an, L * k / (nf - 1)), tex, yaw=yaw) for k in range(nf)]
        frames[0].save(os.path.join(OUT, f'mprev_{name}_{lv}.gif'), save_all=True, append_images=frames[1:], duration=int(L * 1000 / nf), loop=0)
        cols = 6; rows = (nf + cols - 1) // cols
        sh = Image.new('RGB', (cols * 240, rows * 240))
        for k, f in enumerate(frames):
            sh.paste(f.resize((240, 240)), ((k % cols) * 240, (k // cols) * 240))
        sh.save(os.path.join(OUT, f'mprev_{name}_{lv}.png'))
        print('wrote', name, lv)


if __name__ == '__main__':
    main()
