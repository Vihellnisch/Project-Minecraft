"""Poses the Blubbering Toad's mesh (models/entity/blubbering_toad.bin + _glow.bin) the way DreamingMesh does, for
tools/toad_anims.py: per sampled frame, how low each group reaches (model px; the floor is y 0).
Bone local = T(pos) . T(pivot) . Rz . Ry . Rx . T(-pivot), parent first (DreamingMesh.bone)."""
import math
import os
import struct

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
MODELS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'models', 'entity')


def read_bin(path):
    """[(name, parent, pivot, rest, vertices Nx3)] of a DRMC file."""
    b = open(path, 'rb').read()
    magic, ver, n = struct.unpack_from('>iii', b, 0)
    assert magic == 0x44524D43, path
    o = 12
    out = []
    for _ in range(n):
        ln, = struct.unpack_from('>H', b, o)
        o += 2
        name = b[o:o + ln].decode()
        o += ln
        parent, px, py, pz, rx, ry, rz = struct.unpack_from('>i6f', b, o)
        o += 28
        nq, = struct.unpack_from('>i', b, o)
        o += 4
        q = np.frombuffer(b, '>f4', nq * 20, o).reshape(-1, 4, 5)[:, :, :3].reshape(-1, 3).astype(np.float64) if nq else np.zeros((0, 3))
        o += nq * 80
        if len(q):
            q = np.unique(np.round(q, 3), axis=0)
        out.append((name, parent, np.array([px, py, pz]), np.array([rx, ry, rz]), q))
    return out


def load():
    """Groups of the main and glow meshes merged by name (same skeleton)."""
    a = read_bin(os.path.join(MODELS, 'blubbering_toad.bin'))
    g = {n: v for n, _, _, _, v in read_bin(os.path.join(MODELS, 'blubbering_toad_glow.bin'))}
    return [(n, p, pv, r, np.concatenate([v, g.get(n, np.zeros((0, 3)))])) for n, p, pv, r, v in a]


def rot(deg):
    x, y, z = (math.radians(d) for d in deg)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def world(groups, frame):
    """frame: {bone: {'pos': [x,y,z], 'rot': [x,y,z]}} -> [(4x4 world, 3x3 rotation)] per group."""
    out = []
    for name, parent, pv, rest, _ in groups:
        ch = frame.get(name, {})
        p = ch.get('pos', (0, 0, 0))
        r = ch.get('rot', (0, 0, 0))
        R = rot([rest[0] + r[0], rest[1] + r[1], rest[2] + r[2]])
        m = np.eye(4)
        m[:3, :3] = R
        m[:3, 3] = np.array(p) + pv - R @ pv
        out.append(out[parent] @ m if parent >= 0 else m)
    return out


def min_y(groups, W, names):
    lo = 1e9
    for (name, _, _, _, v), m in zip(groups, W):
        if name in names and len(v):
            lo = min(lo, float((v @ m[1, :3] + m[1, 3]).min()))
    return lo
