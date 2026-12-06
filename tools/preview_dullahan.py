"""Renders Dullahan's animations offline (DreamingMesh's posing, via preview_mountain's pose/render).
Run: python tools/preview_dullahan.py [anim ...] [--yaw -90] [--frames 16]  -> run-tour/gifs/dull_<anim>.gif / .png
With no anims: a still sheet from four sides (dull_still.png)."""
import json
import os
import struct
import sys

import numpy as np
from PIL import Image

import preview_mountain as PM

A, OUT = PM.A, PM.OUT


def load(name='dullahan'):
    b = open(os.path.join(A, 'models', 'entity', name + '.bin'), 'rb').read()
    o = 12
    n = struct.unpack('>i', b[8:12])[0]
    groups = []
    for _ in range(n):
        ln = struct.unpack('>H', b[o:o + 2])[0]; o += 2
        nm = b[o:o + ln].decode(); o += ln
        parent, *f = struct.unpack('>i6f', b[o:o + 28]); o += 28
        q = struct.unpack('>i', b[o:o + 4])[0]; o += 4
        arr = np.frombuffer(b[o:o + q * 80], dtype='>f4').astype(np.float32).reshape(q, 4, 5); o += q * 80
        groups.append((nm, parent, np.array(f[:3]), arr))
    return groups


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--') and not a.lstrip('-').replace('.', '').isdigit()]
    opts = dict(zip(sys.argv[1::1], sys.argv[2::1]))
    yaw = float(opts.get('--yaw', -90)); nf = int(opts.get('--frames', 16))
    tex = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'dullahan.png')).convert('RGBA')).astype(float)
    groups = load()
    kw = dict(size=460, scale=4.4, center=(0, 30, 0))
    if not args:
        sheet = Image.new('RGB', (460 * 4, 460))
        for i, y in enumerate((-90, 180, -135, 90)):
            sheet.paste(PM.render(PM.pose(groups, None, 0), tex, yaw=y, pitch=10, **kw), (460 * i, 0))
        sheet.save(os.path.join(OUT, 'dull_still.png'))
        print('wrote still')
        return
    anims = json.load(open(os.path.join(A, 'animations', 'dullahan.json')))
    for name in args:
        an = anims[name]
        Ln = an['length']
        frames = [PM.render(PM.pose(groups, an, Ln * k / nf), tex, yaw=yaw, pitch=8, **kw) for k in range(nf)]
        frames[0].save(os.path.join(OUT, f'dull_{name}.gif'), save_all=True, append_images=frames[1:], duration=int(Ln * 1000 / nf), loop=0)
        cols = 8; rows = (nf + cols - 1) // cols
        sh = Image.new('RGB', (cols * 230, rows * 230))
        for k, f in enumerate(frames):
            sh.paste(f.resize((230, 230)), ((k % cols) * 230, (k // cols) * 230))
        sh.save(os.path.join(OUT, f'dull_{name}.png'))
        print('wrote', name)


if __name__ == '__main__':
    main()
