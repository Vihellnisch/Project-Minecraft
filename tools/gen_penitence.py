"""Penitence (One Sin's E.G.O) meshes, made from his own sculpt (gen_onesin_model.py) so the weapon's head is him:
  penitence.bin   the mace: his cross, skull and crown (downsampled to 1 px voxels, scaled to a mace head) on a long black haft
                  with red cloth wound at the grip, a steel collar under the head and a navy pommel (as LobCorp's sprite and
                  Ryōshū's "Skullface" in Limbus)
  crown.bin       the gift: his crown of thorns alone, sized to sit on a player's head (head-local px, centre of the head's top)
Both use textures/entity/penitence.png (a palette, one texel per colour). Previews: run-tour/gifs/penitence_preview.png.
Run: python tools/gen_penitence.py"""
import io
import math
import os
import struct
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.argv = [sys.argv[0], '--no-preview']
import gen_onesin_model as G   # builds his voxels (not his files: main() isn't run)

HERE = os.path.dirname(os.path.abspath(__file__))
A = G.A
T = 64


def down2(mt, col):
    """2x2x2 voxels into one: filled when 3+ of the 8 are, taking the commonest material's colour."""
    nx, ny, nz = (s // 2 for s in mt.shape)
    m = mt[:nx * 2, :ny * 2, :nz * 2].reshape(nx, 2, ny, 2, nz, 2).transpose(0, 2, 4, 1, 3, 5).reshape(nx, ny, nz, 8)
    c = col[:nx * 2, :ny * 2, :nz * 2].reshape(nx, 2, ny, 2, nz, 2, 3).transpose(0, 2, 4, 1, 3, 5, 6).reshape(nx, ny, nz, 8, 3)
    filled = (m != G.EMPTY).sum(-1) >= 3
    out_m = np.zeros((nx, ny, nz), np.int8)
    out_c = np.zeros((nx, ny, nz, 3), np.uint8)
    idx = np.argwhere(filled)
    for i, j, k in idx:
        cell = m[i, j, k]
        vals, cnt = np.unique(cell[cell != G.EMPTY], return_counts=True)
        best = vals[np.argmax(cnt)]
        out_m[i, j, k] = best
        out_c[i, j, k] = c[i, j, k][np.where(cell == best)[0][0]]
    return out_m, out_c


def box(lo, hi, colour):
    """A box's six faces (winding as DreamingMesh wants), all one colour; palette key."""
    key = G.pidx(colour)
    lo, hi = np.array(lo, float), np.array(hi, float)
    out = []
    for d in range(3):
        for s in (-1, 1):
            u, w = [a for a in range(3) if a != d]
            dc = hi[d] if s == 1 else lo[d]
            corners = []
            for uu, ww in ((lo[u], lo[w]), (hi[u], lo[w]), (hi[u], hi[w]), (lo[u], hi[w])):
                q = np.zeros(3)
                q[d], q[u], q[w] = dc, uu, ww
                corners.append(q)
            nrm = np.zeros(3); nrm[d] = s
            tl, tr, br, bl = corners
            if np.dot(np.cross(bl - tl, tr - tl), nrm) < 0:
                tl, tr, br, bl = tl, bl, br, tr
            out.append(([tl, tr, br, bl], key))
    return out


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c)


def transform(quads, scale, offset):
    return [([c * scale + np.array(offset) for c in cs], key) for cs, key in quads]


def write(path, quads):
    blob = io.BytesIO()
    blob.write(struct.pack('>iii', 0x44524D43, 1, 1))
    nb = b'main'
    blob.write(struct.pack('>H', len(nb)) + nb)
    blob.write(struct.pack('>i6f', -1, 0, 0, 0, 0, 0, 0))
    blob.write(struct.pack('>i', len(quads)))
    for corners, key in quads:
        u, v = ((key % T) + 0.5) / T, ((key // T) + 0.5) / T
        flat = []
        for c in corners:
            flat += [float(c[0]), float(c[1]), float(c[2]), u, v]
        blob.write(struct.pack('>20f', *flat))
    open(path, 'wb').write(blob.getvalue())


def main():
    # ---- the head: his whole sculpt (the jaw shut), at 1 px voxels
    mt = G.mat.copy()
    jsel = G.jmat != G.EMPTY
    mt[jsel] = G.jmat[jsel]
    # two-faced, as Ryōshū's: whichever side you see, a skull looks back (the front half of skull, jaw and crown mirrored
    # onto the back, about the cross's middle), and the cross much thicker (10 px through, panels recessed on both faces)
    ZC, THICK = 1.4, 6.5
    zs = G.zs
    src = np.array([k if zs[k] <= ZC else int(np.argmin(np.abs(zs - (2 * ZC - zs[k])))) for k in range(len(zs))])
    mt = mt[:, :, src]
    mt[(mt == G.NAVY) | (mt == G.RIM)] = G.EMPTY
    dz = np.abs(G.Z - ZC)

    def wide(x, y):
        """Ryōshū's uptie art: short, very thick arms like steel-framed boxes, flat-ended, flaring only a little."""
        def hw(t, end):
            f = np.clip((t - (end - 5.0)) / 5.0, 0, 1)
            return 5.6 + f * 1.8
        up = np.where(y > 4, y - 4, 4 - y)
        v = (np.abs(x) <= hw(up, np.where(y > 4, 19.5, 21.0))) & (y < 23.5) & (y > -17.0)
        h = (np.abs(y - 4) <= hw(np.abs(x), 20.0)) & (np.abs(x) < 20.0)
        return v | h

    gx2, gy2 = np.meshgrid(G.xs, G.ys, indexing='ij')
    c2 = wide(gx2, gy2)
    inner = c2.copy()
    for _ in range(4):                      # a 2 px steel frame round the dark panels
        inner = inner & np.roll(inner, 1, 0) & np.roll(inner, -1, 0) & np.roll(inner, 1, 1) & np.roll(inner, -1, 1)
    rim2 = c2 & ~inner
    cross = c2[:, :, None] & (dz <= THICK) & ~(inner[:, :, None] & (dz > THICK - 1.0))
    free = mt == G.EMPTY
    mt[cross & free & rim2[:, :, None]] = G.RIM
    mt[cross & free & ~rim2[:, :, None]] = G.NAVY
    col = G.colours(mt, mt != G.EMPTY)
    cm, cc = down2(mt, col)
    G.V = 1.0                     # mesh() reads the voxel size from the module
    head = G.mesh(cm, cc)
    G.V = 0.5
    HS = 14.0 / 44.0              # the cross 44 px wide -> 14 units (a big head, as Ryōshū's)
    head = transform(head, HS, (0, 7.6 + 19 * HS, 0))   # the cross's foot (19 px below his skull) on the collar

    # ---- the haft, the collar, the cloth, the pommel (item units; the haft along +y, the head's face toward -z)
    BLACK, STEEL, NAVY, RED = (0x1C, 0x1C, 0x22), (0x9A, 0xA6, 0xC0), (0x20, 0x28, 0x48), (0xB0, 0x1E, 0x20)
    parts = []
    parts += box((-0.8, -11.5, -0.8), (0.8, 7.8, 0.8), BLACK)
    parts += box((-1.2, 7.0, -1.2), (1.2, 8.2, 1.2), STEEL)                  # the collar under the head
    parts += box((-1.3, -13.7, -1.3), (1.3, -11.5, 1.3), NAVY)                 # the pommel
    parts += box((-1.0, -14.1, -1.0), (1.0, -13.7, 1.0), STEEL)
    for i in range(6):                                                         # the red cloth wound at the grip
        y0 = -10.4 + i * 1.15
        sk = 0.12 * (i % 2)
        parts += box((-1.05 - sk, y0, -1.05 + sk), (1.05 - sk, y0 + 0.95, 1.05 + sk), shade(RED, 1.0 if i % 2 == 0 else 0.8))
    parts += box((0.9, -5.4, -0.3), (1.9, -2.2, 0.3), shade(RED, 0.75))        # a loose tail of cloth
    mace = head + parts
    pts = np.array([c for q, _ in mace for c in q])
    lo, hi = pts.min(0), pts.max(0)
    mace = transform(mace, 1.0, 8 - (lo + hi) / 2)                             # centred in the 16-unit item box
    write(os.path.join(A, 'models', 'entity', 'penitence.bin'), mace)
    print('mace quads', len(mace), 'size', np.round(hi - lo, 2))

    # ---- the crown for the head: a level ring, a rounded square just outside a player's head (8 px across, so it never cuts
    # into it), two strands of thorny vine twisted round each other, thorns out and up. Head px, the ring's centre at 0.
    V = 0.25
    gx = np.arange(-6.5, 6.5, V) + V / 2
    gy = np.arange(-1.5, 3.0, V) + V / 2
    X, Y, Z = np.meshgrid(gx, gy, gx, indexing='ij')
    occ = np.zeros(X.shape, bool)
    lit = np.zeros(X.shape, np.float32)

    def stamp(p, r, sh):
        sel = (X - p[0]) ** 2 + (Y - p[1]) ** 2 + (Z - p[2]) ** 2 < r * r
        occ[sel] = True
        lit[sel] = np.maximum(lit[sel], sh)

    H, RC = 4.75, 1.3                     # the square's half-size (the head's is 4) and its corner radius

    def path(t):
        """A point on the rounded square at t in [0, 1), and the outward direction there."""
        L = 4 * 2 * (H - RC) + 2 * np.pi * RC
        d = (t % 1) * L
        side = 2 * (H - RC)
        for k in range(4):
            ang = k * np.pi / 2
            ox, oz = np.cos(ang), np.sin(ang)          # this side's outward normal
            tx, tz = -oz, ox                            # along it
            if d < side:
                u = d - side / 2
                return np.array([ox * H + tx * u, 0, oz * H + tz * u]), np.array([ox, 0, oz])
            d -= side
            arc = np.pi / 2 * RC
            if d < arc:
                a = ang + d / RC
                cx, cz = ox * (H - RC) + tx * (H - RC), oz * (H - RC) + tz * (H - RC)
                n = np.array([np.cos(a), 0, np.sin(a)])
                return np.array([cx, 0, cz]) + n * RC, n
            d -= arc
        return np.array([H, 0, 0]), np.array([1, 0, 0])

    N = 700
    for strand in (0.0, np.pi):
        for i in range(N):
            t = i / N
            p0, n = path(t)
            tw = 2 * np.pi * 14 * t + strand
            q = p0 + n * 0.32 * np.cos(tw) + np.array([0, 0.5 * np.sin(tw), 0])
            stamp(q, 0.42, 0.5 + 0.5 * np.sin(tw))
    for i in range(24):                                   # the thorns: outward, half of them tipped upward
        t = (i + 0.5) / 24
        p0, n = path(t)
        up = 0.75 if i % 2 else 0.25
        d = n + np.array([0, up, 0])
        d /= np.linalg.norm(d)
        for k in range(8):
            f = k / 7
            stamp(p0 + d * (0.35 + 1.1 * f) + np.array([0, 0.2, 0]), 0.3 * (1 - f) + 0.08, 0.2)
    PAL3 = [(0x3A, 0x0A, 0x0C), (0x62, 0x14, 0x16), (0x8E, 0x22, 0x22), (0xC0, 0x3A, 0x36)]
    cmat = np.where(occ, G.THORN, G.EMPTY).astype(np.int8)
    ccol = np.zeros(X.shape + (3,), np.uint8)
    lvl = np.clip((lit * 2.2 + (Y - gy[0]) / (gy[-1] - gy[0]) * 1.3).astype(int), 0, 3)
    ccol[occ] = np.array(PAL3, np.uint8)[lvl[occ]]
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = V, -6.5, -1.5, -6.5           # mesh() reads the grid from the module
    crown = G.mesh(cmat, ccol)
    G.V, G.X0, G.Y0, G.Z0 = saved
    write(os.path.join(A, 'models', 'entity', 'crown.bin'), crown)
    print('crown quads', len(crown))

    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), c + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'penitence.png'))

    # previews (the module's renderer draws in model px around y 2; shift the mace's centre there)
    def prev(quads, yaw, pitch, sc):
        return G.render([([c - np.array([8, 6, 8]) for c in cs_], k) for cs_, k in quads], yaw, pitch, scale=sc)
    sheet = Image.new('RGB', (360 * 4, 440), (40, 40, 44))
    d = ImageDraw.Draw(sheet)
    for i, (yaw, pitch, label) in enumerate(((180, 0, 'mace front'), (230, 10, 'mace three-quarter'), (270, 0, 'mace side'))):
        sheet.paste(prev(mace, yaw, pitch, 11), (360 * i, 20))
        d.text((360 * i + 6, 4), label, fill=(230, 230, 230))
    sheet.paste(G.render([([c + np.array([0, 2, 0]) for c in cs_], k) for cs_, k in crown], 200, 25, scale=26), (360 * 3, 20))
    d.text((360 * 3 + 6, 4), 'crown (gift)', fill=(230, 230, 230))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'penitence_preview.png'))


if __name__ == '__main__':
    main()
