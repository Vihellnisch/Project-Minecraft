"""The Index's paper: slips in the hand (32x32), the slip held up (360x440, drawn at half size), its seal (a monkshood flower in a ring; the
forger's has a petal missing) and the stamp. All drawn here.   python -E tools/gen_index_paper.py [--sheet out.png]"""
import math
import os
import random
import sys
from PIL import Image, ImageDraw, ImageFilter
import numpy as np

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'textures')
INK, BLUE = (24, 26, 36), (52, 120, 190)


def noise(w, h, cell, seed):
    r = np.random.default_rng(seed)
    g = Image.fromarray((r.random((h // cell + 2, w // cell + 2)) * 255).astype('uint8')).resize((w + 2 * cell, h + 2 * cell), Image.BICUBIC)
    return np.asarray(g.crop((cell // 2, cell // 2, cell // 2 + w, cell // 2 + h)), float) / 255


def paper(base, seed, run=False, dark=False):
    w, h = 360, 440
    n = noise(w, h, 60, seed) * .5 + noise(w, h, 9, seed + 1) * .3 + noise(w, h, 2, seed + 2) * .2
    a = np.array(base, float)[None, None] * (.90 + .14 * n[..., None])
    y, x = np.mgrid[0:h, 0:w]
    edge = np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y)).astype(float)
    a *= np.clip(.80 + edge / 70, 0, 1)[..., None]
    for fy in (h // 3, 2 * h // 3):                                                           # the folds
        d = y - fy
        a *= (1 - .13 * np.exp(-(d / 2.0) ** 2) + .05 * np.exp(-((d - 4) / 3.0) ** 2))[..., None]
    al = np.full((h, w), 255.0)
    j = noise(w, h, 5, seed + 5)
    al[edge < 1 + 3 * j] = 0
    if run:                                                                                    # ink risen from the hem and run down from the top
        drip = np.zeros((h, w))
        r = random.Random(seed)
        for _ in range(26):
            cx, ln, wd = r.randrange(w), r.randrange(50, 330), r.uniform(3, 11)
            t = np.clip(1 - y / ln, 0, 1)
            drip = np.maximum(drip, (np.abs(x - cx - 3 * np.sin(y / 17 + cx)) < wd * (t ** .5)) * 1.0)
        rise = (y > h - 60 - 50 * noise(w, h, 40, seed + 7)) * 1.0
        k = np.asarray(Image.fromarray((np.maximum(drip, rise) * 255).astype('uint8')).filter(ImageFilter.GaussianBlur(1.2)), float) / 255 * .72
        a = a * (1 - k[..., None]) + np.array(INK, float) * k[..., None]
    out = Image.fromarray(np.dstack([np.clip(a, 0, 255), al]).astype('uint8'), 'RGBA')
    d = ImageDraw.Draw(out)
    c = (150, 185, 215, 150) if dark else (60, 62, 74, 120)
    d.line([(34, 44), (w - 34, 44)], fill=c, width=2)
    d.line([(34, h - 74), (w - 100, h - 74)], fill=c, width=1)
    for i in range(22):                                                                        # the cutter's teeth along the top
        d.rectangle([20 + i * 15, 8, 24 + i * 15, 10], fill=(*c[:3], 70))
    return out


def seal(size, col, petals=5, flaw=False, ring=True, seed=3, rough=.18):
    """A monkshood: the hood above, two wings, two slips below; in a ring of thread."""
    k = 6
    s = size * k
    im = Image.new('L', (s, s))
    d = ImageDraw.Draw(im)
    c = s / 2
    if ring:
        d.ellipse([s * .04, s * .04, s * .96, s * .96], outline=255, width=int(s * .045))
        d.ellipse([s * .12, s * .12, s * .88, s * .88], outline=255, width=int(s * .018))
        for i in range(24):
            t = math.tau * i / 24
            d.line([(c + math.cos(t) * s * .38, c + math.sin(t) * s * .38), (c + math.cos(t + .1) * s * .46, c + math.sin(t + .1) * s * .46)], fill=255, width=int(s * .012))

    def petal(ang, ln, wd, off=.03):
        pts = []
        for i in range(21):
            t = i / 20
            pts.append((off + ln * t, wd * math.sin(math.pi * t ** .8)))
        pts += [(x, -y) for x, y in reversed(pts)]
        ca, sa = math.cos(ang), math.sin(ang)
        return [(c + (x * ca - y * sa) * s, c + (x * sa + y * ca) * s) for x, y in pts]
    ps = [(-math.pi / 2, .30, .13), (math.radians(165), .25, .085), (math.radians(15), .25, .085), (math.radians(118), .24, .055), (math.radians(62), .24, .055)]
    for i, (ang, ln, wd) in enumerate(ps):
        if flaw and i == 4:
            continue
        d.polygon(petal(ang, ln, wd), fill=255)
        d.line([petal(ang, ln, wd)[0], (c + math.cos(ang) * s * ln * .8, c + math.sin(ang) * s * ln * .8)], fill=0, width=int(s * .012))
    d.ellipse([c - s * .035, c - s * .035, c + s * .035, c + s * .035], fill=0)
    a = np.asarray(im.resize((size, size), Image.LANCZOS), float)
    n = noise(size, size, max(2, size // 24), seed)
    a *= np.clip(1 - np.clip((n - (1 - rough * 1.6)) * 6, 0, 1), .15, 1)
    out = np.zeros((size, size, 4), 'uint8')
    out[..., :3], out[..., 3] = col, np.clip(a, 0, 255)
    return Image.fromarray(out, 'RGBA')


def icon(kind):
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    r = random.Random(11)
    base, line, edge = ((40, 42, 56), (150, 185, 215), (18, 19, 28)) if kind == 'notice' else ((236, 231, 216), (72, 74, 88), (150, 142, 124))
    for y in range(3, 30):
        lean = (y - 16) // 9
        for x in range(8 - lean, 25 - lean):
            u = x - (8 - lean)
            c = [v + r.randint(-5, 4) - (14 if y in (11, 20) else 0) + (7 if y in (12, 21) else 0) - (10 if u > 14 else 0) for v in base]
            if u in (0, 16) or y in (3, 29):
                c = list(edge)
            px[x, y] = (*[max(0, min(255, int(v))) for v in c], 255)
        if y in (6, 8, 10, 13, 15, 17) and y < 19:
            for u in range(3, r.randint(10, 14)):
                if r.random() > .16:
                    px[u + 8 - lean, y] = (*line, 255)
    if kind != 'stamped':
        for x, y in ((18, 23), (17, 24), (19, 24), (18, 24), (16, 25), (20, 25), (18, 25), (17, 26), (19, 26)):
            px[x, y] = ((150, 185, 215) if kind == 'notice' else BLUE) + (255,)
    if kind == 'stamped':
        s = seal(15, BLUE, rough=0)
        im.alpha_composite(s, (10, 14))
    if kind == 'run':
        for x0, ln in ((10, 17), (11, 22), (14, 11), (15, 14), (18, 24), (19, 20), (22, 9)):
            for y in range(4, 4 + ln):
                if px[x0, y][3]:
                    px[x0, y] = (*(INK if y < 2 + ln else (60, 64, 84)), 255)
        for y in range(25, 30):
            for x in range(4, 28):
                if px[x, y][3] and r.random() < (y - 23) / 6:
                    px[x, y] = (*INK, 255)
    return im


def kit_paper(run):
    """The Messenger's own slip (240x100, drawn at half size): a strip torn off a roll, a rule down its left where the ink will run."""
    w, h, seed = 240, 100, 21
    n = noise(w, h, 50, seed) * .5 + noise(w, h, 9, seed + 1) * .3 + noise(w, h, 2, seed + 2) * .2
    a = np.array((238, 233, 219), float)[None, None] * (.90 + .14 * n[..., None])
    y, x = np.mgrid[0:h, 0:w]
    edge = np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y)).astype(float)
    a *= np.clip(.78 + edge / 40, 0, 1)[..., None]
    d = x - 158
    a *= (1 - .12 * np.exp(-(d / 1.8) ** 2) + .05 * np.exp(-((d - 4) / 3.0) ** 2))[..., None]
    al = np.full((h, w), 255.0)
    al[edge < 1 + 2 * noise(w, h, 5, seed + 5)] = 0
    al[(w - 1 - x) < 3 + 9 * noise(w, h, 6, seed + 8)[:, :1]] = 0                              # the torn end
    if run:
        blot = noise(w, h, 34, seed + 3) * .7 + noise(w, h, 7, seed + 4) * .3
        k = np.clip((blot + .34 * (1 - x / w) + .18 - .42) * 9, 0, 1) * .9
        a = a * (1 - k[..., None]) + np.array((16, 20, 34), float) * k[..., None]
    out = Image.fromarray(np.dstack([np.clip(a, 0, 255), al]).astype('uint8'), 'RGBA')
    if not run:
        t = ImageDraw.Draw(out)
        t.line([(16, 10), (16, h - 11)], fill=(60, 62, 74, 255), width=1)
        for q in range(9):
            t.line([(12, 10 + q * 10), (16, 10 + q * 10)], fill=(120, 116, 110, 255), width=1)
        f = seal(44, BLUE, rough=.1)
        fa = np.asarray(f).copy()
        fa[..., 3] = (fa[..., 3] * .20).astype('uint8')
        out.alpha_composite(Image.fromarray(fa, 'RGBA'), (182, 46))
    return out


def grace_seals():
    """Nine of these in a row: not yet, had, and all nine had (3 x 32x32, drawn at 8)."""
    im = Image.new('RGBA', (96, 32))
    for i, (c, bg) in enumerate((((74, 72, 82), (28, 27, 34)), ((96, 178, 245), (18, 40, 78)), ((226, 246, 255), (34, 98, 176)))):
        k = Image.new('RGBA', (128, 128))
        d = ImageDraw.Draw(k)
        d.ellipse([4, 4, 123, 123], fill=(*bg, 255), outline=(*c, 255), width=11)
        for ang, ln, wd in ((-90, 46, 15), (172, 38, 11), (8, 38, 11), (122, 38, 9), (58, 38, 9)):
            t = math.radians(ang)
            q = [(64 + math.cos(t) * ln * u - math.sin(t) * v, 66 + math.sin(t) * ln * u + math.cos(t) * v) for u, v in ((.05, 0), (.55, wd), (1, 0), (.55, -wd))]
            d.polygon(q, fill=(*c, 255))
        im.alpha_composite(k.resize((32, 32), Image.LANCZOS), (i * 32, 0))
    return im


def mark():
    """Over the head of whoever a slip marks: the seal in light, dark behind it so it's seen on anything."""
    s = seal(128, (150, 218, 255), rough=.05)
    al = s.split()[3]
    dark = Image.new('RGBA', (128, 128), (8, 22, 52, 0))
    dark.putalpha(al.filter(ImageFilter.MaxFilter(7)).filter(ImageFilter.GaussianBlur(2.2)).point(lambda v: int(v * .92)))
    dark.alpha_composite(s)
    return dark


def main():
    g, i = os.path.join(A, 'gui', 'index'), os.path.join(A, 'item')
    os.makedirs(g, exist_ok=True)
    out = {'slip': paper((238, 233, 219), 4), 'slip_run': paper((214, 210, 200), 4, run=True), 'slip_notice': paper((34, 36, 50), 9, dark=True), 'seal': seal(64, BLUE), 'seal_forged': seal(64, BLUE, flaw=True, seed=8),
           'stamp': seal(192, (30, 84, 160), rough=.32).rotate(-14, Image.BICUBIC)}
    st = np.asarray(out['stamp']).copy()
    st[..., 3] = (st[..., 3] * .62).astype('uint8')
    out['stamp'] = Image.fromarray(st, 'RGBA')
    out.update(kit_slip=kit_paper(False), kit_slip_run=kit_paper(True), kit_grace=grace_seals())
    mark().save(os.path.join(A, 'entity', 'index', 'fx_mark.png'))
    for n, im in out.items():
        im.save(os.path.join(g, n + '.png'))
    for k in ('', 'stamped', 'run', 'notice'):
        icon(k).save(os.path.join(i, 'index_slip' + (k and '_' + k) + '.png'))
    if '--sheet' in sys.argv:
        s = Image.new('RGB', (1500, 640), (86, 92, 104))
        x = 10
        for n in ('slip', 'slip_run', 'slip_notice'):
            s.paste(out[n], (x, 10), out[n])
            x += 370
        s.paste(out['stamp'], (90, 200), out['stamp'])
        for q, n in enumerate(('seal', 'seal_forged')):
            b = out[n].resize((192, 192), Image.NEAREST)
            s.paste(b, (1140, 10 + q * 200), b)
        for q, k in enumerate(('', 'stamped', 'run', 'notice')):
            b = icon(k).resize((160, 160), Image.NEAREST)
            s.paste(b, (10 + q * 170, 465), b)
        s.save(sys.argv[sys.argv.index('--sheet') + 1])


if __name__ == '__main__':
    main()
