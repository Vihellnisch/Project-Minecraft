"""The Thumb (1.5 part 2): art painted here from scratch (Limbus is reference only, never copied).

  python tools/gen_thumb.py icons    -> textures/mob_effect/burn.png (+ run-tour/gifs/thumb_icons_preview.png)
  python tools/gen_thumb.py models [--preview]   -> the figures, the gear and the items (tools/gen_thumb_models.py)

Everything is drawn 4x and brought down, at 2x the vanilla size.
"""
import math, os, sys
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(__file__), '..')
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projectminecraft')
SS = 4
EMBER_CORE, EMBER, EMBER_DEEP, EMBER_DARK = (255, 240, 196), (255, 150, 40), (222, 70, 18), (120, 22, 10)


def canvas(n):
    return Image.new('RGBA', (n * SS, n * SS), (0, 0, 0, 0))


def glow(shape, color, radius, strength=1.0):
    a = shape.getchannel('A').filter(ImageFilter.GaussianBlur(radius * SS))
    a = a.point(lambda v: min(255, int(v * 1.8 * strength)))
    g = Image.new('RGBA', shape.size, color + (0,))
    g.putalpha(a)
    return g


def flame_poly(cx, base, w, h, lean=0.0, steps=40):
    """A teardrop flame: round belly at the bottom, a licking tip at the top (canvas units already scaled)."""
    pts = []
    for i in range(steps + 1):
        t = i / steps                       # 0 bottom-centre round to the tip and back
        ang = math.pi * 2 * t
        # belly circle for the lower half, narrowing to the tip in the upper half
        y = -math.cos(ang)                  # -1 bottom .. 1 top
        r = math.sin(ang)
        k = (1 - max(0.0, y)) ** 2.4 if y > 0 else 1.0
        px = cx + r * w * k + lean * max(0.0, y) ** 2 * w
        py = base - (y + 1) / 2 * h
        pts.append((px, py))
    return pts


def icon_burn(n=36):
    big = canvas(n)
    S = n * SS
    shape = canvas(n)
    d = ImageDraw.Draw(shape)
    cx, base = S * 0.5, S * 0.9
    d.polygon(flame_poly(cx, base, S * 0.26, S * 0.86, lean=0.45), fill=EMBER_DEEP + (255,))
    d.polygon(flame_poly(cx - S * 0.22, base - S * 0.03, S * 0.12, S * 0.52, lean=-0.9), fill=EMBER_DEEP + (255,))
    d.polygon(flame_poly(cx + S * 0.23, base - S * 0.04, S * 0.10, S * 0.44, lean=1.0), fill=EMBER_DEEP + (255,))
    big.alpha_composite(glow(shape, (255, 110, 20), 1.6, 0.9))
    # dark rim, then the layers
    rim = shape.filter(ImageFilter.MaxFilter(2 * SS + 1))
    rim_col = Image.new('RGBA', big.size, EMBER_DARK + (0,))
    rim_col.putalpha(rim.getchannel('A'))
    big.alpha_composite(rim_col)
    big.alpha_composite(shape)
    mid = canvas(n)
    dm = ImageDraw.Draw(mid)
    dm.polygon(flame_poly(cx + S * 0.02, base - S * 0.04, S * 0.20, S * 0.62, lean=0.3), fill=EMBER + (255,))
    big.alpha_composite(mid)
    core = canvas(n)
    dc = ImageDraw.Draw(core)
    dc.polygon(flame_poly(cx + S * 0.03, base - S * 0.07, S * 0.10, S * 0.36, lean=0.2), fill=EMBER_CORE + (255,))
    big.alpha_composite(core.filter(ImageFilter.GaussianBlur(0.6 * SS)))
    return big.resize((n, n), Image.LANCZOS)


ICONS = {'burn': icon_burn}


def icons():
    out = os.path.join(A, 'textures', 'mob_effect')
    os.makedirs(out, exist_ok=True)
    ims = []
    for name, fn in ICONS.items():
        im = fn()
        im.save(os.path.join(out, name + '.png'))
        ims.append(im)
    cell = 144
    sheet = Image.new('RGBA', (cell * len(ims) * 2, cell), (34, 34, 42, 255))
    ImageDraw.Draw(sheet).rectangle([cell * len(ims), 0, sheet.width, cell], fill=(200, 196, 186, 255))
    for i, im in enumerate(ims):
        for half in (0, 1):
            sheet.alpha_composite(im.resize((cell, cell), Image.NEAREST), (half * cell * len(ims) + i * cell, 0))
    gifs = os.path.join(ROOT, 'run-tour', 'gifs')
    os.makedirs(gifs, exist_ok=True)
    sheet.save(os.path.join(gifs, 'thumb_icons_preview.png'))
    print('icons:', ', '.join(ICONS))


if __name__ == '__main__':
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    what = sys.argv[1:] or ['icons']
    if 'icons' in what:
        icons()
    if 'models' in what:
        import gen_thumb_models
        gen_thumb_models.main('--preview' in what)
