"""The Index: what the mod loads for every figure of gen_yan.py, gen_yan_distorted.py and gen_index_followers.py: the skin, the parts
sheet, the spec, and a _glow sheet (only the texels that shine: the threads in the chest, Gloria's lens) for a full-bright pass.

python -E tools/gen_index_models.py [--only=name,name] [--stance]      --stance prints each figure's standing turns for the renderer
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np  # noqa: E402
from PIL import Image  # noqa: E402
import gen_index_distort as gi  # noqa: E402
import gen_index_followers as fo  # noqa: E402
import gen_yan as gy  # noqa: E402
import gen_yan_distorted as gd  # noqa: E402
import gen_you_adept as ya  # noqa: E402
import index_kit as ik  # noqa: E402
from adept_kit import Plate, add, begin  # noqa: E402
from gen_you_adept import Rx  # noqa: E402

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
TEX, MOD = os.path.join(A, 'textures', 'entity', 'index'), os.path.join(A, 'models', 'entity')
SHINES = np.array([*gd.GLOW, ik.T1, ik.T2, ik.T3, fo.RED], np.uint8)

FIGURES = {'yan': (lambda: gy.skin(False), lambda: gy.parts(False), lambda: gy.pose(False)), 'yan_battle': (lambda: gy.skin(True), lambda: gy.parts(True), lambda: gy.pose(True)),
           'index_id': (None, gy.worn, lambda: gy.pose(True))}
FIGURES.update({n: (None, f, lambda: {}) for n, f in (*gd.FIGURES.items(), *gi.FIGURES.items())})
FIGURES.update({n: (None if n == 'gloria' else (lambda n=n: fo.skin(n)), lambda n=n: fo.parts(n), lambda n=n: fo.pose(n)) for n in fo.FIGURES})
FIGURES.update({n: (None, lambda n=n: fo.parts(n), lambda: {}) for n in fo.WEAR})


def link():
    """One link of the chain between Yan's shoulders and the claws, its length down y (client/index/IndexRenderers lays them)."""
    p = begin(32)
    g = lambda f, x, y, W, H: ik.A0 if f in ('bottom', 'back') else ik.A4 if (x + y) % 5 == 1 else ik.A2 if (x + y) % 2 else ik.A3
    add('link', 'body', (0, 0, 0), [((-1.3, -1.9, -.45), (.9, 3.8, .9), g), ((.4, -1.9, -.45), (.9, 3.8, .9), g), ((-.4, -1.9, -.45), (.8, .9, .9), g), ((-.4, 1.0, -.45), (.8, .9, .9), g)])
    return p.s, p.parts


def hook():
    """What each of Gloria's chains ends in: a barbed, bent blade on a ring, its point down y (as the links lie)."""
    p = begin(64)
    ring = lambda f, x, y, W, H: ik.A4 if (x + y) % 4 == 0 else ik.A2
    b = Plate(13, 9, -4)
    out = [(0, -1.2), (3, -1.9), (7, -1.2), (10.2, .8), (12.6, 3.8), (9.0, 3.0), (7.4, 4.4), (6.6, 2.2), (3.4, 1.4), (0, 1.2)]
    b.poly(out, fo.W2).tone(lambda u, v, c: fo.W0 if v < 0 and int(u) % 3 else fo.W3 if v > 1.4 else fo.W1)
    b.line(out + out[:1], ik.INK, 1)
    add('hook', 'body', (0, 0, 0), [((-1.0, -1.4, -.6), (2.0, 1.0, 1.2), ring), ((-1.3, -.6, -.9), (2.6, 1.6, 1.8), ring)])
    add('hook_blade', 'hook', (0, .6, 0), [((x - .1, -4, -13), (.2, 9, 13), b.paint()) for x in (-.25, .25)], Rx(math.pi / 2))
    return p.s, p.parts


FIGURES['yan_link'] = (None, link, lambda: {})
FIGURES['gloria_hook'] = (None, hook, lambda: {})
BLUE = [np.array(c, float) for c in ((8, 16, 60), (24, 70, 235), (110, 180, 255), (235, 250, 255))]


def burning(name, px, ls):
    """<name>_lit: the blade alone, burning blue (a Proxy who's unlocked)."""
    out = np.zeros_like(px)
    for q in ls:
        for b in q['boxes']:
            if q['name'] not in ('sword', 'scythe', 'hook_blade', 'greatsword') or b['size'][0] + 2 * b.get('inflate', 0) > .21:
                continue
            (u, v), (w, h, d) = b['uv'], (math.ceil(c) for c in b['size'])
            at = np.s_[int(v * 2):int((v + d + h) * 2), int(u * 2):int((u + 2 * (w + d)) * 2)]
            src = px[at].astype(float)
            lum = np.clip(src[..., :3] @ (.35, .45, .2) / 255 * 1.05, 0, 1) * 3
            i = np.minimum(lum.astype(int), 2)
            t = (lum - i)[..., None]
            ramp = np.stack(BLUE)
            out[at] = np.concatenate([ramp[i] * (1 - t) + ramp[i + 1] * t, src[..., 3:]], -1).astype(np.uint8)
    Image.fromarray(out, 'RGBA').save(os.path.join(TEX, name + '_lit.png'))


def icon():
    """The blindfold in the hand: a black band with gold edges, knotted, its two ends hanging."""
    im = Image.new('RGBA', (32, 32))
    px = im.load()

    def band(pts, h):
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            for x in range(x0, x1 + (x1 == pts[-1][0])):
                y = round(y0 + (y1 - y0) * (x - x0) / max(1, x1 - x0))
                for j in range(h):
                    c = ik.INK if j in (0, h - 1) else ik.A3 if j == 1 else ik.A1 if j == h - 2 else ik.B4 if (x * 3 + j) % 11 == 0 else ik.B1 if (x + j * 2) % 5 else ik.B2
                    px[x, y + j] = (*c, 255)
    band([(2, 12), (8, 9), (17, 8), (24, 10)], 9)
    for x0, dx, L in ((22, .45, 16), (25, .12, 13)):
        for j in range(L):
            for i in range(5):
                x = round(x0 + dx * j) + i
                if x < 32 and 12 + j < 32:
                    px[x, 12 + j] = (*(ik.INK if i in (0, 4) or j == L - 1 else ik.A3 if i == 1 or j == L - 2 else ik.B2 if (i + j) % 4 else ik.B4), 255)
    for x in range(21, 28):
        for y in range(9, 17):
            e = x in (21, 27) or y in (9, 16)
            px[x, y] = (*(ik.INK if e else ik.A3 if y in (10, 15) else ik.B2 if (x + y) % 3 else ik.B4), 255)
    im.save(os.path.join(A, 'textures', 'item', 'index_blindfold.png'))


def outlined(im, name, c=ik.INK):
    px, out = im.load(), im.copy()
    o = out.load()
    for x in range(32):
        for y in range(32):
            if not px[x, y][3] and any(0 <= x + a < 32 and 0 <= y + b < 32 and px[x + a, y + b][3] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                o[x, y] = (*c, 255)
    out.save(os.path.join(A, 'textures', 'item', name + '.png'))
    json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/' + name}}, open(os.path.join(A, 'models', 'item', name + '.json'), 'w'), indent=1)


def thread_icon():
    """An Index Thread: a hank of white silk, inked where it's lain, one strand of it shining, tied in gold."""
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15, (y - 14.5) * 1.12)
            if d < 9:
                k = math.sin((x * .75 - y * .55) * 1.35)
                c = ik.W0 if k > .3 else ik.W2 if k > -.5 else ik.W3
                if y > 17 + 3 * math.sin(x * .9):
                    c = ik.B2 if k > .3 else ik.B1 if k > -.5 else ik.INK
                if abs(math.sin((x * .45 + y * .8) * .85)) < .2:
                    c = ik.T3 if k > 0 else ik.T2
                px[x, y] = (*(ik.W4 if d > 8.1 and y < 16 else c), 255)
    for y in range(4, 26):
        for x in range(13, 18):
            if math.hypot(x - 15, (y - 14.5) * 1.12) < 9.6:
                px[x, y] = (*(ik.A1, ik.A3, ik.A4, ik.A2)[(x + y * 2) % 4], 255)
    for t in range(9):
        px[20 + t // 2, 22 + t if 22 + t < 32 else 31] = (*(ik.T3 if t % 2 else ik.T2), 255)
    outlined(im, 'index_thread')


def card_icon():
    """The Index Messenger's card: white, edged in gold, ink come up it from the foot, the chained sword stood in the middle."""
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    for y in range(2, 30):
        for x in range(7, 25):
            if x in (7, 24) and y in (2, 29):
                continue
            edge, inner = x in (7, 24) or y in (2, 29), x in (8, 23) or y in (3, 28)
            ink = y > 21 + 3.4 * math.sin(x * 1.7) + 1.5 * math.sin(x * 3.1)
            px[x, y] = (*(ik.A3 if edge and (x + y) % 5 else ik.A4 if edge else ik.A1 if inner else (ik.B2 if (x * 7 + y * 5) % 9 == 0 else ik.B0) if ink else ik.W1 if (x * 5 + y) % 7 == 0 else ik.W0), 255)
    for y in range(5, 22):                                          # the blade, point up
        w = 0 if y == 5 else 1 if y == 6 else 2
        for x in range(15 - w, 17 + w):
            px[x, y] = (*(ik.INK if x in (15 - w, 16 + w) or y < 7 else ik.A3 if (x + y) % 3 == 0 else ik.W3 if x == 15 else ik.W4), 255)
    for x in range(11, 21):                                         # the guard, its lock, the grip
        px[x, 21] = (*(ik.A4 if x % 3 else ik.A2), 255)
        px[x, 22] = (*ik.A1, 255)
    for x, y in ((14, 18), (15, 18), (16, 18), (17, 18), (14, 19), (17, 19), (14, 20), (15, 20), (16, 20), (17, 20)):
        px[x, y] = (*(ik.A4 if y == 18 else ik.A2), 255)
    for y in range(23, 27):
        px[15, y], px[16, y] = (*ik.B4, 255), (*ik.B2, 255)
    outlined(im, 'index_card', ik.A0)


def main():
    only = next((a[7:].split(',') for a in sys.argv if a.startswith('--only=')), None)
    os.makedirs(TEX, exist_ok=True)
    icon()
    thread_icon()
    card_icon()
    if not only or 'index_id_distorted' in only:
        gi.torn(TEX)
    for name, (skin, parts, pose) in FIGURES.items():
        if only and name not in only:
            continue
        if skin:
            skin().save(os.path.join(TEX, name + '.png'))
        ps, ls = parts()
        px = np.asarray(ps.px).copy()
        used = (ya.P.v + ya.P.row) * 2
        assert used <= px.shape[0], name
        Image.fromarray(px, 'RGBA').save(os.path.join(TEX, name + '_parts.png'))
        lit = (px[..., None, :3] == SHINES).all(-1).any(-1) & (px[..., 3] > 0)
        glow = os.path.join(TEX, name + '_glow.png')
        if lit.any():
            g = np.zeros_like(px)
            g[lit] = px[lit]
            Image.fromarray(g, 'RGBA').save(glow)
        if name in ('esther', 'hubert', 'gloria_hook', 'index_id'):
            burning(name, px, ls)
        spec = {'texture': f'projectminecraft:textures/entity/index/{name}_parts.png', 'parts': ls, 'sheet': px.shape[0] // 2}
        json.dump(spec, open(os.path.join(MOD, name + '_parts.json'), 'w'), indent=1)
        print(name, len(ls), 'parts,', 'sheet', px.shape[:2], 'rows used', used, 'glow' if lit.any() else '')
        if '--stance' in sys.argv:
            for n, m in pose().items():
                print(f'   {n}:', ', '.join(f'{v:.3f}f' for v in ya.euler(m)))


if __name__ == '__main__':
    main()
