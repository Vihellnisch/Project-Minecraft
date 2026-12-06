"""The Blubbering Toad's egg (what it shrinks into when it's beaten, and its display egg): a squat egg of the toad's own pitted
charcoal rock, lighter rims round its stone plates, a ridge of blue crystal warts over its top, a closed eye of blue resin on its
front still weeping (a tear trail down to a drip), and a puddle of resin round its base.
Model px (V = 0.5), its base at y 0, its face toward -z. Writes models/entity/blubbering_toad_egg.bin + _glow.bin and
textures/entity/blubbering_toad_egg.png. Run: python tools/gen_toad_egg.py   (preview: run-tour/gifs/toad_egg_preview.png)"""
import io
import math
import os
import struct
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.argv = [sys.argv[0], '--no-preview']
import gen_onesin_model as G

HERE = os.path.dirname(os.path.abspath(__file__))
A = G.A
ROCK = (0x50, 0x4E, 0x55)
ROCK_D = (0x42, 0x40, 0x47)
ROCK_L = (0x5C, 0x5A, 0x62)
RIM = (0x7A, 0x78, 0x80)
CREASE = (0x16, 0x15, 0x19)
PIT_D = (0x12, 0x11, 0x14)
PIT_L = (0x96, 0x94, 0x9C)
RESIN = (0x23, 0x40, 0xC0)
RESIN_D = (0x1A, 0x2E, 0x8F)
RESIN_DD = (0x12, 0x1E, 0x66)
CYAN = (0x8F, 0xD8, 0xF0)
WHITE = (0xF6, 0xF8, 0xFF)

V = 0.5
ex = np.arange(-12, 12, V) + V / 2
ey = np.arange(-1, 26, V) + V / 2
EX, EY, EZ = np.meshgrid(ex, ey, ex, indexing='ij')
ORIGIN = (ex[0] - V / 2, ey[0] - V / 2, ex[0] - V / 2)


def hash3(ix, iy, iz, seed):
    h = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (seed * 2654435761)
    h = (h ^ (h >> 13)) * 1274126177
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def build():
    o = np.zeros(EX.shape, bool)
    c = np.zeros(EX.shape + (3,), np.uint8)
    lit = np.zeros(EX.shape, bool)
    # the egg: squat, a little lumpy, flattened where it sits
    lump = 0.35 * np.sin(EX * 0.9 + EZ * 0.4) * np.sin(EY * 0.7 - EZ * 0.5) + 0.25 * np.sin(EZ * 1.1 - EX * 0.3 + EY * 0.2)
    e = (EX / (8.2 + lump)) ** 2 + ((EY - 9.5) / 10.0) ** 2 + (EZ / (7.8 + lump)) ** 2
    body = (e < 1) & (EY > 0)
    o |= body
    c[body] = ROCK
    surf = body & ~(np.roll(body, 1, 0) & np.roll(body, -1, 0) & np.roll(body, 1, 1) & np.roll(body, -1, 1) & np.roll(body, 1, 2) & np.roll(body, -1, 2))
    # stone plates: Voronoi cells over the surface, rims lighter, creases dark, a few square pits
    rng = np.random.default_rng(80503)
    seeds = rng.uniform([-9, 0, -9], [9, 20, 9], (26, 3))
    pts = np.stack([EX, EY, EZ], -1)
    d = np.linalg.norm(pts[..., None, :] - seeds, axis=-1)
    srt = np.sort(d, axis=-1)
    edge = srt[..., 1] - srt[..., 0]
    cell = np.argmin(d, axis=-1)
    shade = np.array([ROCK, ROCK_D, ROCK_L, ROCK])[cell % 4]
    c[surf] = shade[surf]
    c[surf & (edge < 0.75)] = RIM
    c[surf & (edge < 0.28)] = CREASE
    ix, iy, iz = (np.floor(a).astype(np.int64) for a in (EX, EY, EZ))
    r = hash3(ix, iy, iz, 7)
    c[surf & (edge > 1.6) & (r < 0.05)] = PIT_D
    c[surf & (edge > 1.6) & (r > 0.97)] = PIT_L
    # the crystal warts down its top, smaller ones beside
    for k in range(7):
        z0 = -4.5 + k * 1.6
        top = 9.5 + 10.0 * math.sqrt(max(0.0, 1 - (z0 / 7.8) ** 2))
        for xo, s in ((0.0, 1.0), (-2.6, 0.62), (2.6, 0.62)):
            h = (2.6 - abs(k - 3) * 0.35) * s
            w = 0.95 * s
            wart = (np.abs(EX - xo) < w * (1 - (EY - top + 0.6) / (h + 0.6))) & (np.abs(EZ - z0) < w * (1 - (EY - top + 0.6) / (h + 0.6))) \
                & (EY > top - 1.2) & (EY < top + h)
            o |= wart
            c[wart] = RESIN
            c[wart & (EY > top + h * 0.55)] = CYAN
            c[wart & (EX - xo > w * 0.3)] = RESIN_D
            lit |= wart
    # the closed eye on its front, weeping: a resin lid line, a tear trail down to a drip
    front = surf & (EZ < -2)
    ang = np.arctan2(EX, -EZ)
    lid = front & (np.abs(ang) < 0.62) & (np.abs(EY - (13.2 - 2.6 * np.cos(ang * 2.6))) < 0.75)
    c[lid] = RESIN_D
    lit |= lid
    shine = front & (np.abs(ang + 0.15) < 0.1) & (np.abs(EY - 11.4) < 0.4)
    c[shine] = CYAN
    tear = front & (np.abs(ang - 0.18) < 0.07) & (EY < 11.2) & (EY > 2.0)
    c[tear] = RESIN
    lit |= tear
    drip = (np.sqrt((EX - 1.15) ** 2 + (EZ + 7.9) ** 2) < 0.55) & (EY > 0.2) & (EY < 2.2) & ~body
    o |= drip
    c[drip] = CYAN
    lit |= drip
    # the puddle round its base
    rr = np.sqrt(EX ** 2 + EZ ** 2)
    pd = (EY < 0.5) & (EY > 0) & (rr < 10.0 + np.sin(np.arctan2(EZ, EX) * 5) * 1.2) & ~body
    o |= pd
    c[pd] = RESIN_D
    c[pd & (rr > 8.6 + np.sin(np.arctan2(EZ, EX) * 9) * 0.6)] = RESIN
    c[pd & (hash3(ix, iy, iz, 11) < 0.06)] = CYAN
    lit |= pd
    # a highlight on the lit side (light from up front left)
    n = np.stack([EX / 8.2 ** 2, (EY - 9.5) / 100.0, EZ / 7.8 ** 2], -1)
    n /= np.linalg.norm(n, axis=-1, keepdims=True) + 1e-9
    lam = n @ np.array([-0.45, 0.8, -0.4]) / np.linalg.norm([-0.45, 0.8, -0.4])
    rock = surf & ~lit
    c[rock] = np.clip(c[rock].astype(np.float32) * np.where(lam[rock] > 0.35, 1.1, np.where(lam[rock] < -0.3, 0.82, 1.0))[:, None], 0, 255).astype(np.uint8)
    return o, c, lit


def mesh(mask, col):
    mt = np.where(mask, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, ORIGIN[0], ORIGIN[1], ORIGIN[2]
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


def write(path, groups):
    blob = io.BytesIO()
    blob.write(struct.pack('>iii', 0x44524D43, 1, len(groups)))
    for (name, parent, pivot), quads in groups:
        nb = name.encode()
        blob.write(struct.pack('>H', len(nb)) + nb)
        blob.write(struct.pack('>i6f', parent, *pivot, 0, 0, 0))
        blob.write(struct.pack('>i', len(quads)))
        for corners, key in quads:
            u, v = ((key % 64) + 0.5) / 64, ((key // 64) + 0.5) / 64
            flat = []
            for cc in corners:
                flat += [float(cc[0]), float(cc[1]), float(cc[2]), u, v]
            blob.write(struct.pack('>20f', *flat))
    open(path, 'wb').write(blob.getvalue())


def main():
    G.palette.clear()
    o, c, lit = build()
    q, g = mesh(o & ~lit, c), mesh(o & lit, c)
    write(os.path.join(A, 'models', 'entity', 'blubbering_toad_egg.bin'), [(('egg', -1, (0, 10, 0)), q)])
    write(os.path.join(A, 'models', 'entity', 'blubbering_toad_egg_glow.bin'), [(('egg', -1, (0, 10, 0)), g)])
    tex = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    for col, i in G.palette.items():
        tex.putpixel((i % 64, i // 64), col + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'blubbering_toad_egg.png'))
    print('egg quads', len(q), 'glow', len(g), 'palette', len(G.palette))
    allq = [([cc - np.array([0, 10, 0]) for cc in cs], k) for cs, k in q + g]
    views = [(G.render(allq, 200, 12, scale=12.0), 'front'), (G.render(allq, 250, 30, scale=12.0), 'three-quarter'), (G.render(allq, 30, 20, scale=12.0), 'back')]
    sheet = Image.new('RGB', (360 * len(views), 440), (40, 44, 50))
    dr = ImageDraw.Draw(sheet)
    for i, (im, lab) in enumerate(views):
        sheet.paste(im, (360 * i, 20))
        dr.text((360 * i + 6, 4), lab, fill=(230, 230, 230))
    out = os.path.join(HERE, '..', 'run-tour', 'gifs', 'toad_egg_preview.png')
    sheet.save(out)
    print('preview', out)


if __name__ == '__main__':
    main()
