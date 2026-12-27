"""Draws a .bbmodel exactly as saved (group turns, per-face UV, alpha), orthographic with a depth buffer.
python render_bbmodel.py model.bbmodel out.png "yaw,pitch;yaw,pitch;..." [--size 700] [--span 52] [--center x,y,z] [--bg RRGGBB]"""
import base64, io, json, math, sys
import numpy as np
from PIL import Image
a = sys.argv
opt = lambda n, d: a[a.index(n) + 1] if n in a else d
m = json.load(open(a[1]))
tex = np.asarray(Image.open(io.BytesIO(base64.b64decode(m['textures'][0]['source'].split(',')[1]))).convert('RGBA')).astype(np.float32)
TS = np.array([tex.shape[1] / m['resolution']['width'], tex.shape[0] / m['resolution']['height']])
els = {e['uuid']: e for e in m['elements']}
faces = []
def R(r):
    x, y, z = [math.radians(v) for v in r]
    c, s = math.cos, math.sin
    return (np.array([[c(z), -s(z), 0], [s(z), c(z), 0], [0, 0, 1]]) @ np.array([[c(y), 0, s(y)], [0, 1, 0], [-s(y), 0, c(y)]])
            @ np.array([[1, 0, 0], [0, c(x), -s(x)], [0, s(x), c(x)]]))
def quads(e):
    g = e.get('inflate', 0)
    (x0, y0, z0), (x1, y1, z1) = [v - g for v in e['from']], [v + g for v in e['to']]
    X, Y, Z = x1 - x0, y1 - y0, z1 - z0
    return {'north': ((x1, y1, z0), (-X, 0, 0), (0, -Y, 0)), 'east': ((x1, y1, z1), (0, 0, -Z), (0, -Y, 0)), 'south': ((x0, y1, z1), (X, 0, 0), (0, -Y, 0)),
            'west': ((x0, y1, z0), (0, 0, Z), (0, -Y, 0)), 'up': ((x0, y1, z0), (X, 0, 0), (0, 0, Z)), 'down': ((x0, y0, z1), (X, 0, 0), (0, 0, -Z))}
def walk(g, rot, tr):
    o, r = np.array(g['origin'], float), R(g['rotation'])
    rot2, tr2 = rot @ r, rot @ (o - r @ o) + tr
    for c in g['children']:
        if isinstance(c, dict):
            walk(c, rot2, tr2)
        else:
            for f, (p, u, v) in quads(els[c]).items():
                faces.append((rot2 @ np.array(p) + tr2, rot2 @ np.array(u, float), rot2 @ np.array(v, float), els[c]['faces'][f]['uv']))
for g in m['outliner']:
    walk(g, np.eye(3), np.zeros(3))
SS, S, span = 2, int(opt('--size', 700)), float(opt('--span', 56))
C = np.array([float(v) for v in opt('--center', '0,18,2').split(',')])
bg = [int(opt('--bg', '7896AA')[i:i + 2], 16) for i in (0, 2, 4)]
light = np.array([.35, .8, -.5]); light /= np.linalg.norm(light)
views = [[float(t) for t in v.split(',')] for v in a[3].split(';')]
out = Image.new('RGB', (S * len(views), S))
for k, (yaw, pitch) in enumerate(views):
    N, sc = S * SS, S * SS / span
    img, zb = np.ones((N, N, 3), np.float32) * bg, np.full((N, N), -1e9, np.float32)
    cy, sy, cp, sp = math.cos(math.radians(yaw)), math.sin(math.radians(yaw)), math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    right = np.array([-cy, 0, -sy])                       # yaw 0 looks at his face; + turns him toward the viewer's right
    fwd = np.array([sy * cp, sp, -cy * cp])               # toward the viewer
    upv = np.cross(fwd, right) * 1.0
    if upv[1] < 0: upv = -upv
    B = np.stack([right, upv, fwd])
    for p, u, v, uv in faces:
        q, qu, qv = B @ (p - C), B @ u, B @ v
        ax, ay = N / 2 + q[0] * sc, N / 2 - q[1] * sc
        M = np.array([[qu[0] * sc, qv[0] * sc], [-qu[1] * sc, -qv[1] * sc]])
        det = M[0, 0] * M[1, 1] - M[0, 1] * M[1, 0]
        if abs(det) < 1e-3: continue
        xs, ys = [ax, ax + M[0, 0], ax + M[0, 1], ax + M[0].sum()], [ay, ay + M[1, 0], ay + M[1, 1], ay + M[1].sum()]
        i0, i1, j0, j1 = max(0, int(min(xs))), min(N, int(max(xs)) + 2), max(0, int(min(ys))), min(N, int(max(ys)) + 2)
        if i0 >= i1 or j0 >= j1: continue
        gx, gy = np.meshgrid(np.arange(i0, i1) + .5 - ax, np.arange(j0, j1) + .5 - ay)
        s, t = (M[1, 1] * gx - M[0, 1] * gy) / det, (-M[1, 0] * gx + M[0, 0] * gy) / det
        ok = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
        z = q[2] + s * qu[2] + t * qv[2]
        ok &= z > zb[j0:j1, i0:i1]
        if not ok.any(): continue
        tx = np.clip(((uv[0] + s * (uv[2] - uv[0])) * TS[0] - (1e-4 if uv[2] < uv[0] else 0)).astype(int), 0, tex.shape[1] - 1)
        ty = np.clip(((uv[1] + t * (uv[3] - uv[1])) * TS[1] - (1e-4 if uv[3] < uv[1] else 0)).astype(int), 0, tex.shape[0] - 1)
        c = tex[ty, tx]
        ok &= c[..., 3] > 127
        n = np.cross(u, v); n /= np.linalg.norm(n) + 1e-9
        sh = .80 + .20 * abs(float(n @ light))
        img[j0:j1, i0:i1][ok] = c[..., :3][ok] * sh
        zb[j0:j1, i0:i1][ok] = z[ok]
    im = Image.fromarray(img.clip(0, 255).astype(np.uint8)).resize((S, S), Image.LANCZOS)
    out.paste(im, (S * k, 0))
out.save(a[2])
print('faces', len(faces), '->', a[2])
