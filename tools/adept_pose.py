"""The posing half of gen_adept_anim.py: a pose is said in plain terms (hips, chest, where each fist is and where its weapon points,
where the feet stand) and solved here into turns for the model's parts.

Everything is in the figure's own space: units, x + = his left, y down (feet at 24, hips at 12, shoulders at 2), z - = ahead.
  pos    the whole figure moved; feet stay on the ground unless air=True      yaw/pitch/roll  the whole figure turned (degrees;
         + yaw turns to his right, + pitch tips forward, about the hips)
  lean/twist/side   the chest on the hips (+ lean forward, + twist to his right, + side toward his right)
  look   (yaw, pitch) of the head against the hips
  w      (fist, tip, edge): the weapon hand, where the weapon's tip points, where its edge faces;   v  the same for the other hand
  v=('shaft', s)    the other hand on the same weapon, s units down the shaft from the first (+ toward the butt)
  v=(x, y, z)       the other hand empty, there
  rf/lf  each foot (x, height off the ground, z[, toe-out degrees])
  part   {name: (x, y, z) degrees or a matrix}, move {name: (x, y, z)}, show {name: True/False}
"""
import math
import numpy as np
from gen_you_adept import Rx, Ry, Rz
from adept_kit import along, frame

R = math.radians


class Rig:
    def __init__(self, name, mod, hand, weapon, wrist, grip, other=None, other_grip=1.2, shin=None, foot=None, ankle=0.0, tail=()):
        self.name, self.mod, self.hand, self.weapon, self.wrist, self.grip = name, mod, hand, weapon, wrist, grip
        self.other, self.other_grip, self.shin, self.foot, self.ankle, self.tails = other, other_grip, shin, foot, ankle, tail
        self.sx = 1 if hand == 'left' else -1


def ref(d):
    """A steady sideways axis for a limb pointing along d."""
    k = abs(d[0]) / max(1e-6, float(np.linalg.norm(d)))
    return np.array((1.0, 0, 0)) if k < .85 else np.array((1.0 - k, 0, math.copysign(1.0, -d[0]) * .5 + 0.0))


def two(a, b, l1, l2, pole):
    """Two bones from a to b bent toward pole: the directions of each."""
    d = b - a
    n = max(1e-3, float(np.linalg.norm(d)))
    u = d / n
    n = min(n, (l1 + l2) * .999)
    n = max(n, abs(l1 - l2) + .3)
    p = pole - u * float(pole @ u)
    p /= max(1e-6, float(np.linalg.norm(p)))
    c = (l1 * l1 + n * n - l2 * l2) / (2 * l1 * n)
    h = math.sqrt(max(0, 1 - c * c))
    e = u * c * l1 + p * h * l1
    return e / l1, (u * n - e) / l2


def arm(sx, at, T, W, tip, wrist, grip, pole):
    """at: the fist, tip: along its weapon (or None), both in the hips' space; T turns the chest about W."""
    G = T.T @ (at - W) + W
    S = np.array((sx * 5.0, 2.0, 0))
    U = np.eye(3)
    P = T.T @ np.array(pole, float)
    for _ in range(6):
        s = S + U @ np.array((sx * 1.0, 0, 0))
        d1, d2 = two(s, G, 4.4, wrist + grip, P)
        U = frame(d1, ref(d1))
    F = frame(d2, ref(d2))
    if tip is None:
        return U, F, np.eye(3), S
    t = T.T @ np.array(tip, float)
    c = np.cross(F[:, 1], -t)
    H = frame(F[:, 1], c) if np.linalg.norm(c) > .15 else F
    return U, F, H, S


def solve(rig, pos=(0, 0, 0), air=False, yaw=0, pitch=0, roll=0, lean=0, twist=0, side=0, look=(0, 0), w=None, v=None, rf=(-2.6, 0, 0), lf=(2.6, 0, 0), part=None, move=None, show=None,
          pole=None, pole2=None):
    pos = np.array(pos, float)
    W = np.array((0, 12.0, 0))
    root = Ry(R(yaw)) @ Rx(R(pitch)) @ Rz(R(roll))
    T = Ry(R(twist)) @ Rx(R(lean)) @ Rz(R(side))
    out = {'body': T, 'head': T @ T.T @ Ry(R(look[0])) @ Rx(R(look[1]))}
    piv = {'body': W + T @ -W, 'head': W + T @ -W}
    sx, h, o = rig.sx, rig.hand, 'right' if rig.hand == 'left' else 'left'

    def put(sd, sgn, at, weapon, grip, tip, edge, pl):
        s = sd[0]
        U, F, H, S = arm(sgn, np.array(at, float), T, W, tip, rig.wrist, grip, pl or (sgn * .7, .8, .6))
        out[f'{sd}_arm'] = T @ U
        piv[f'{sd}_arm'] = W + T @ (S - W)
        out[f'{sd}_forearm'] = U.T @ F
        out[f'{s}_hand'] = F.T @ H
        if weapon:
            out[weapon] = (T @ H).T @ along(tip, edge)
        fist = W + T @ (S + U @ np.array((sgn, 4.4, 0)) + F @ np.array((0, rig.wrist + grip, 0)) - W)
        return fist
    fist = put(h, sx, w[0], rig.weapon, rig.grip, w[1], w[2], pole)
    if v is None:
        v = (-sx * 6.6, 10.6, -.6)
    if v[0] == 'shaft':
        t = np.array(w[1], float) / np.linalg.norm(w[1])
        put(o, -sx, fist - t * v[1], None, rig.other_grip, w[1], None, pole2)
    elif isinstance(v[0], (tuple, list, np.ndarray)):
        put(o, -sx, v[0], rig.other, rig.other_grip, v[1], v[2], pole2)
    else:
        put(o, -sx, v, None, .8, None, None, pole2)
    # legs: feet kept on the ground however the hips move and turn
    back = root.T
    for s, sgn, f in (('right', -1, rf), ('left', 1, lf)):
        hip = np.array((sgn * 1.9, 12.0, 0))
        toe = R(f[3]) if len(f) > 3 else R(12 * sgn * -1)
        tilt = R(f[4]) if len(f) > 4 else 0
        FR = Ry(toe) @ Rx(tilt)
        sole = np.array((f[0], 24.0 - f[1], f[2]))
        g = sole - FR @ np.array((0, rig.ankle, 0))
        if not air:                                         # said against the ground, not the hips
            g = back @ (g - pos - W) + W
            FR = back @ FR
        if rig.shin:
            d1, d2 = two(hip, g, *rig.shin, np.array((sgn * .25, 0, -1.0)))
            L, K = frame(d1, ref(d1)), frame(d2, ref(d2))
            out[f'{s}_leg'], out[f'{s}_shin'], out[f'{s}_{rig.foot}'] = L, L.T @ K, K.T @ FR
        else:
            d = g - hip
            L = frame(d, ref(d))
            if not rig.foot:
                L = L @ Ry(toe)
            out[f'{s}_leg'] = L
            if rig.foot:
                out[f'{s}_{rig.foot}'] = L.T @ FR
        piv[f'{s}_leg'] = hip
    for n, r in (part or {}).items():
        out[n] = r if isinstance(r, np.ndarray) else Rz(R(r[2])) @ Ry(R(r[1])) @ Rx(R(r[0]))
    return dict(root=root, pos=pos, piv=piv, rot=out, move={k: np.array(m, float) for k, m in (move or {}).items()}, show=dict(show or {}))


def quat(M):
    t = M[0, 0] + M[1, 1] + M[2, 2]
    if t > 0:
        s = math.sqrt(t + 1) * 2
        q = ((M[2, 1] - M[1, 2]) / s, (M[0, 2] - M[2, 0]) / s, (M[1, 0] - M[0, 1]) / s, .25 * s)
    else:
        i = max(range(3), key=lambda k: M[k, k])
        j, k = (i + 1) % 3, (i + 2) % 3
        s = math.sqrt(max(1e-9, 1 + M[i, i] - M[j, j] - M[k, k])) * 2
        a = [0, 0, 0, (M[k, j] - M[j, k]) / s]
        a[i], a[j], a[k] = .25 * s, (M[j, i] + M[i, j]) / s, (M[k, i] + M[i, k]) / s
        q = tuple(a)
    return [round(float(c), 4) for c in q]


def key(p):
    """A solved pose as the game reads it (client/pinky/AdeptAnim)."""
    f3 = lambda a: [round(float(c), 3) for c in a]
    return {'root': quat(p['root']), 'pos': f3(p['pos']), 'at': {n: f3(a) for n, a in p['piv'].items() if n != 'body' or np.abs(a).max() > 1e-3},
            'rot': {n: quat(m) for n, m in p['rot'].items()}, 'move': {n: f3(m) for n, m in p['move'].items()}, 'show': p['show']}
