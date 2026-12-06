"""Hindley, The Reaved Lamenter of the Wild Hunt (_ref/wildhunt_ghosts/story/tex_Hindley_Wolf.png and the 8170 sprites,
reference only, all made here): Hindley's Distortion, a hulking bipedal wolf hunched over on long clawed arms. Matted yellow fur
streaked with blood; the shreds of his clothes still on him: a torn white shirt over the chest, rags of his pinstriped
rust-brown coat over the shoulders and back, his grey trousers in tatters on the legs. A wolf's head with bared fangs and
yellow eyes, digitigrade legs, a big bushy tail.
  models/entity/lamenter.bin        groups: body (pivot at the hips), head, arm_r/arm_l (shoulder) with fore_r/fore_l
                                    (elbow), leg_r/leg_l (hip) with shin_r/shin_l (knee), tail
  textures/entity/lamenter_mesh.png its palette
  animations/lamenter.json          idle, walk (on all fours, knuckling along), claw (a raking swipe), pounce
Model px, y up from the feet, front toward -z. About 2.2 blocks tall hunched.
Run from the project folder: python tools/gen_lamenter.py
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.argv = [sys.argv[0], '--no-preview']
import gen_wildhunt_gear as W
import gen_dullahan as D

G = W.G
A = W.A
T = 64
V = 0.5
RNG = np.random.default_rng(8170)
AX, (X, Y, Z) = W.grid(-18, 18, 0, 46, -28, 26, V)

FUR = [(0x5E, 0x3A, 0x18), (0x86, 0x58, 0x26), (0xAE, 0x7C, 0x36), (0xCE, 0x9E, 0x4C), (0xE6, 0xC0, 0x6E)]
BLOOD = [(0x5A, 0x0C, 0x0A), (0x8A, 0x18, 0x12)]
SHIRT = [(0x9E, 0x96, 0x86), (0xC4, 0xBC, 0xAC), (0xE0, 0xDA, 0xCC)]
COAT = [(0x5A, 0x22, 0x12), (0x7E, 0x34, 0x1A), (0xA0, 0x4C, 0x28)]
RAGS = [(0x2A, 0x2C, 0x32), (0x3E, 0x40, 0x48)]
BONE = [(0x2A, 0x20, 0x1A), (0xB8, 0xAC, 0x96), (0xE4, 0xDC, 0xC8)]
EYE = (0xF2, 0xD2, 0x34)
NOSE = (0x14, 0x10, 0x10)

# key points (px)
HIP = np.array([0.0, 17.0, 7.0])
SHOULDER = np.array([0.0, 30.5, -2.5])
NECK = np.array([0.0, 31.0, -11.0])
LEGS = {'r': (np.array([-5.0, 16.5, 7.5]), np.array([-5.8, 9.5, 2.0]), np.array([-5.8, 4.0, 8.0]), np.array([-5.8, 0.8, 3.0])),
        'l': (np.array([5.0, 16.5, 7.5]), np.array([5.8, 9.5, 2.0]), np.array([5.8, 4.0, 8.0]), np.array([5.8, 0.8, 3.0]))}
ARMS = {'r': (np.array([-10.5, 29.5, -3.0]), np.array([-12.0, 17.5, -6.0]), np.array([-11.0, 3.5, -9.0]), np.array([-11.0, 0.8, -12.5])),
        'l': (np.array([10.5, 29.5, -3.0]), np.array([12.0, 17.5, -6.0]), np.array([11.0, 3.5, -9.0]), np.array([11.0, 0.8, -12.5]))}
TAIL = [(0.0, 18.0, 10.0), (0.0, 14.0, 14.5), (0.0, 9.5, 18.5), (0.0, 6.0, 21.0)]


def noise3(scale, seed):
    r = np.random.default_rng(seed)
    g = r.random((int(40 / scale) + 3, int(48 / scale) + 3, int(60 / scale) + 3))
    xi = ((X + 18) / scale).astype(int)
    yi = (Y / scale).astype(int)
    zi = ((Z + 28) / scale).astype(int)
    return g[np.clip(xi, 0, g.shape[0] - 1), np.clip(yi, 0, g.shape[1] - 1), np.clip(zi, 0, g.shape[2] - 1)]


SHAG = noise3(1.5, 3) - 0.5
STREAK = noise3(1.0, 5)


def fur_col(extra=0.0):
    # matted fur: clumps of tone, darker toward the belly and the limbs' undersides; blood running down in streaks
    t = np.clip(0.45 + SHAG * 0.6 + (Y - 18) * 0.012 + extra, 0, 0.999)
    col = W.pick(FUR, t)
    drip = (np.sin(X * 2.1 + np.floor(Z * 0.7) * 1.7) > 0.95) & (STREAK > 0.55) & (Y > 8)
    col[drip] = BLOOD[1]
    col[(STREAK > 0.985)] = BLOOD[0]
    return col


def body():
    occ = np.zeros(X.shape, bool)
    # the torso: hunched from the hips up and forward to great shoulders, a hump over them
    m, tt = W.tube(X, Y, Z, [tuple(HIP), (0.0, 23.5, 3.0), tuple(SHOULDER)], [7.2, 9.4, 10.4])
    occ |= m
    occ |= ((X / 9.4) ** 2 + ((Y - 32.5) / 5.6) ** 2 + ((Z - 1.5) / 7.4) ** 2) < 1 + SHAG * 0.3     # the hump
    # shaggy ruff round the neck
    occ |= ((X / 9.8) ** 2 + ((Y - 30.0) / 6.0) ** 2 + ((Z + 7.0) / 5.0) ** 2) < 1 + SHAG * 0.5
    col = fur_col()
    # the torn shirt over the chest and belly (front, lower), with rents showing fur
    shirt = occ & (Z < 0.0 + (Y - 18) * 0.05) & (Y < 30) & (Y > 15) & (np.abs(X) < 8.0) & (noise3(1.0, 11) > 0.28)
    col[shirt] = W.pick(SHIRT, np.clip(0.45 + SHAG * 0.5, 0, 0.999))[shirt]
    # the coat's rags over the shoulders and down the back: rust brown, pinstriped, ragged at the edges
    coat = occ & ((Y > 28) | (Z > 6)) & (noise3(1.5, 13) > 0.38) & ~shirt
    cc = W.pick(COAT, np.clip(0.4 + SHAG * 0.5, 0, 0.999))
    cc[(np.floor(X * 2) % 3) == 0] = COAT[2]
    col[coat] = cc[coat]
    return occ, col


def head():
    occ = np.zeros(X.shape, bool)
    hc = NECK + np.array([0, 0.5, -3.5])
    occ |= ((X / 5.0) ** 2 + ((Y - hc[1]) / 4.5) ** 2 + ((Z - hc[2]) / 5.0) ** 2) < 1 + SHAG * 0.2
    snout, _ = W.tube(X, Y, Z, [(0, hc[1] - 0.3, hc[2] - 2.5), (0, hc[1] - 1.6, hc[2] - 9.5)], [3.4, 2.2])
    jaw, _ = W.tube(X, Y, Z, [(0, hc[1] - 3.2, hc[2] - 2.0), (0, hc[1] - 4.0, hc[2] - 7.8)], [2.2, 1.3])
    occ |= snout | jaw
    ears = np.zeros(X.shape, bool)
    for s in (-1, 1):
        e, _ = W.tube(X, Y, Z, [(2.6 * s, hc[1] + 2.8, hc[2] + 1.0), (3.6 * s, hc[1] + 6.5, hc[2] + 3.2)], [1.4, 0.3])
        ears |= e
    occ |= ears
    col = fur_col(0.08)
    # fangs bared along both jaws
    teeth = np.zeros(X.shape, bool)
    for i in range(6):
        z0 = hc[2] - 3.0 - i * 1.0
        for s in (-1, 1):
            t1, _ = W.tube(X, Y, Z, [(1.5 * s, hc[1] - 2.0, z0), (1.5 * s, hc[1] - 3.2, z0 - 0.2)], [0.35, 0.1])
            t2, _ = W.tube(X, Y, Z, [(1.1 * s, hc[1] - 3.2, z0 - 0.3), (1.1 * s, hc[1] - 2.2, z0 - 0.4)], [0.3, 0.08])
            teeth |= t1 | t2
    occ |= teeth
    col[teeth] = BONE[2]
    # the mouth's red inside, the nose, the eyes
    mouth = occ & (np.abs(Y - (hc[1] - 2.6)) < 0.5) & (Z < hc[2] - 2.5) & (np.abs(X) < 1.6) & ~teeth
    col[mouth] = BLOOD[0]
    nose = occ & (Z < hc[2] - 8.8) & (Y > hc[1] - 1.4)
    col[nose] = NOSE
    for s in (-1, 1):
        eye = occ & ((X - 2.4 * s) ** 2 + (Y - (hc[1] + 0.9)) ** 2 + (Z - (hc[2] - 2.6)) ** 2 < 0.9)
        col[eye] = EYE
    col[ears] = W.pick(FUR, np.clip(0.25 + SHAG[ears] * 0.4, 0, 0.999)) if False else col[ears]
    return occ, col


def limb(points, radii, seed, rag_from=None, rags=None):
    a, b, c, d = points
    up, _ = W.tube(X, Y, Z, [tuple(a), tuple(b)], radii[0:2])
    lo, _ = W.tube(X, Y, Z, [tuple(b), tuple(c), tuple(d)], radii[1:4])
    col = fur_col()
    if rag_from is not None:
        rag = (up | lo) & (Y > rag_from[0]) & (Y < rag_from[1]) & (noise3(1.0, seed) > 0.3)
        rc = W.pick(rags or RAGS, np.clip(0.4 + SHAG * 0.6, 0, 0.999))
        if rags is COAT:
            rc[(np.floor(Y * 2) % 3) == 0] = COAT[2]          # the coat's pinstripes, running down the sleeve
        col[rag] = rc[rag]
    claws = np.zeros(X.shape, bool)
    for i in range(4):
        off = np.array([(i - 1.5) * 0.9, 0.0, 0.0])
        tip = d + off + (d - c) / max(1e-6, np.linalg.norm(d - c)) * 2.6 + np.array([0, -0.4, 0])
        m, _ = W.tube(X, Y, Z, [tuple(d + off), tuple(tip)], [0.45, 0.1])
        claws |= m
    col[claws] = BONE[1]
    return up, lo & ~up, claws, col


def tail():
    m, tt = W.tube(X, Y, Z, TAIL, [2.4, 3.6, 3.4, 1.4])
    occ = m & (SHAG > -0.35)
    col = fur_col(0.05)
    return occ, col


def anims():
    """The animations: degrees, Z.Y.X about each group's pivot; times in s; sampled at 30 fps."""
    def keys(length, fn, loop=True):
        n = int(round(length * 30))
        out = {}
        for i in range(n + 1):
            t = i / 30
            for bone, chans in fn((t / length) % 1.0 if loop and i < n else min(1.0, t / length), t).items():
                for ch, v in chans.items():
                    out.setdefault(bone, {}).setdefault(ch, []).append([round(t, 4)] + [round(float(x), 3) for x in v])
        return {'length': length, 'loop': loop, 'bones': out}

    def idle(u, t):
        b = math.sin(u * 2 * math.pi)
        return {'body': {'pos': (0, b * 0.4, 0), 'rot': (b * 1.5, 0, 0)}, 'head': {'rot': (-b * 3, math.sin(u * 2 * math.pi * 0.5) * 6, 0)},
                'tail': {'rot': (0, math.sin(u * 2 * math.pi) * 10, 0)}, 'arm_r': {'rot': (b * 2, 0, 0)}, 'arm_l': {'rot': (b * 2, 0, 0)}}

    def walk(u, t):
        s = math.sin(u * 2 * math.pi)
        c = math.cos(u * 2 * math.pi)
        return {'body': {'pos': (0, abs(c) * 0.8, 0), 'rot': (0, s * 4, s * 2)},
                'arm_r': {'rot': (s * 28, 0, 0)}, 'fore_r': {'rot': (max(0, -c) * -20, 0, 0)},
                'arm_l': {'rot': (-s * 28, 0, 0)}, 'fore_l': {'rot': (max(0, c) * -20, 0, 0)},
                'leg_r': {'rot': (-s * 24, 0, 0)}, 'shin_r': {'rot': (max(0, c) * 25, 0, 0)},
                'leg_l': {'rot': (s * 24, 0, 0)}, 'shin_l': {'rot': (max(0, -c) * 25, 0, 0)},
                'head': {'rot': (c * 4, -s * 4, 0)}, 'tail': {'rot': (c * 6, s * 16, 0)}}

    def claw(u, t):
        # rear up a little, the right arm high and raking down across
        up = math.sin(min(1, u / 0.3) * math.pi / 2)
        down = max(0.0, min(1.0, (u - 0.3) / 0.25))
        back = max(0.0, min(1.0, (u - 0.7) / 0.3))
        raise_ = up * (1 - down)
        return {'body': {'rot': (-14 * up * (1 - back), -12 * down * (1 - back), 0), 'pos': (0, 1.5 * up * (1 - back), 0)},
                'arm_r': {'rot': (-120 * raise_ + 30 * down * (1 - back), 0, -20 * raise_ + 25 * down * (1 - back))},
                'fore_r': {'rot': (-40 * raise_, 0, 0)}, 'head': {'rot': (-15 * up * (1 - back), 0, 0)}}

    def pounce(u, t):
        crouch = max(0.0, min(1.0, u / 0.3)) * (1 - max(0.0, min(1.0, (u - 0.3) / 0.1)))
        fly = max(0.0, min(1.0, (u - 0.3) / 0.15)) * (1 - max(0.0, min(1.0, (u - 0.75) / 0.25)))
        return {'body': {'pos': (0, -3.0 * crouch + 1.0 * fly, 0), 'rot': (10 * crouch - 12 * fly, 0, 0)},
                'arm_r': {'rot': (20 * crouch - 75 * fly, 0, -10 * fly)}, 'arm_l': {'rot': (20 * crouch - 75 * fly, 0, 10 * fly)},
                'fore_r': {'rot': (-30 * crouch, 0, 0)}, 'fore_l': {'rot': (-30 * crouch, 0, 0)},
                'leg_r': {'rot': (-30 * crouch + 45 * fly, 0, 0)}, 'leg_l': {'rot': (-30 * crouch + 45 * fly, 0, 0)},
                'shin_r': {'rot': (40 * crouch - 10 * fly, 0, 0)}, 'shin_l': {'rot': (40 * crouch - 10 * fly, 0, 0)},
                'head': {'rot': (-10 * fly, 0, 0)}, 'tail': {'rot': (25 * fly, 0, 0)}}

    return {'idle': keys(2.0, idle), 'walk': keys(0.8, walk), 'claw': keys(0.5, claw, False), 'pounce': keys(0.8, pounce, False)}


def main():
    G.palette.clear()
    bo, bc = body()
    ho, hc = head()
    ho &= ~bo
    to, tc = tail()
    to &= ~bo
    groups = [(('body', -1, tuple(float(v) for v in HIP)), W.mesh_at(AX, V, bo, bc)),
              (('head', 0, tuple(float(v) for v in NECK)), W.mesh_at(AX, V, ho, hc)),
              (('tail', 0, TAIL[0]), W.mesh_at(AX, V, to, tc))]
    taken = bo | ho | to
    for side in ('r', 'l'):
        up, lo, cl, col = limb(ARMS[side], [3.6, 3.3, 2.7, 2.1], 20 + (side == 'l'), rag_from=(18, 31), rags=COAT)
        up &= ~taken
        gi = len(groups)
        groups.append(((f'arm_{side}', 0, tuple(float(v) for v in ARMS[side][0])), W.mesh_at(AX, V, up, col)))
        groups.append(((f'fore_{side}', gi, tuple(float(v) for v in ARMS[side][1])), W.mesh_at(AX, V, (lo | cl) & ~up & ~taken, col)))
    for side in ('r', 'l'):
        up, lo, cl, col = limb(LEGS[side], [3.8, 2.8, 2.0, 1.7], 30 + (side == 'l'), rag_from=(5, 17))
        up &= ~taken
        gi = len(groups)
        groups.append(((f'leg_{side}', 0, tuple(float(v) for v in LEGS[side][0])), W.mesh_at(AX, V, up, col)))
        groups.append(((f'shin_{side}', gi, tuple(float(v) for v in LEGS[side][1])), W.mesh_at(AX, V, (lo | cl) & ~up & ~taken, col)))
    D.write(os.path.join(A, 'models', 'entity', 'lamenter.bin'), groups)
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), tuple(c) + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'lamenter_mesh.png'))
    json.dump(anims(), open(os.path.join(A, 'animations', 'lamenter.json'), 'w'), separators=(',', ':'))
    print('groups', [(g[0][0], len(g[1])) for g in groups], 'palette', len(G.palette))
    # a preview from four sides
    from gen_dullahan import main as _  # noqa: F401  (keeps the import graph honest)
    quads = [q for g in groups for q in g[1]]
    sheet = Image.new('RGB', (4 * 380, 460), (60, 60, 70))
    for i, yaw in enumerate((180, 225, 270, 0)):
        img = G.render([([c - np.array([0, 18, 0]) for c in cs], k) for cs, k in quads], yaw, 8, W=380, H=440, scale=9.0)
        sheet.paste(img, (380 * i, 10))
    sheet.save(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'run-tour', 'gifs', 'lamenter_preview.png'))


if __name__ == '__main__':
    main()
