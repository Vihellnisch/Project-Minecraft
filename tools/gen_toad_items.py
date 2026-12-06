"""The Blubbering Toad's drops, 32x32 icons in its palette (stone charcoal, resin blues, cyan, pale yellow glint), plus their item
models, its egg block's state and model (drawn by its block entity), and lang:
  gloom_resin     a glossy glob of blue resin, drips hanging off it
  crystal_wart    a cluster of blue crystal shards on a chip of its rock back
  venomous_skin   a curled scrap of its pitted rock hide, wet blue on the inside
  melted_eyeball  one of its eyes, melting: blue resin round a black slit pupil in a cyan rim, a yellow glint, running drips
Run: python tools/gen_toad_items.py   (preview: run-tour/gifs/toad_items_preview.png)"""
import json
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
ROCK = (0x50, 0x4E, 0x55)
ROCK_D = (0x42, 0x40, 0x47)
ROCK_L = (0x6A, 0x68, 0x70)
RIM = (0x8A, 0x88, 0x90)
PIT = (0x16, 0x15, 0x19)
RESIN = (0x23, 0x40, 0xC0)
RESIN_D = (0x1A, 0x2E, 0x8F)
RESIN_DD = (0x12, 0x1E, 0x66)
RESIN_L = (0x3C, 0x62, 0xE0)
CYAN = (0x8F, 0xD8, 0xF0)
WHITE = (0xF6, 0xF8, 0xFF)
PUPIL = (0x05, 0x06, 0x0C)
GLINT = (0xF2, 0xE8, 0xA6)
OUT = (0x07, 0x08, 0x12)


def blank():
    return [[None] * 32 for _ in range(32)]


def finish(g, name):
    """Outlines what's drawn (1 px, dark) and saves it."""
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    for y in range(32):
        for x in range(32):
            if g[y][x] is not None:
                im.putpixel((x, y), g[y][x] + (255,))
            elif any(0 <= x + dx < 32 and 0 <= y + dy < 32 and g[y + dy][x + dx] is not None for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                im.putpixel((x, y), OUT + (255,))
    im.save(os.path.join(A, 'textures', 'item', name + '.png'))
    return im


def shade(base, dark, light, lam):
    return light if lam > 0.45 else dark if lam < -0.25 else base


def gloom_resin():
    g = blank()
    r = random.Random(1)
    for y in range(32):
        for x in range(32):
            # a lumpy glob, sagging
            dx, dy = (x - 15.5) / 10.5, (y - 15) / 9.0
            wob = 0.12 * math.sin(x * 0.7) + 0.1 * math.sin(y * 0.9 + 1)
            if dx * dx + dy * dy * (1.3 if dy < 0 else 0.9) < 1 + wob:
                lam = -dx * 0.6 - dy * 0.8
                g[y][x] = shade(RESIN, RESIN_D, RESIN_L, lam)
                if dy > 0.55:
                    g[y][x] = RESIN_DD
    # drips hanging off it
    for x0, ln in ((9, 7), (17, 10), (23, 5)):
        for k in range(ln):
            y = 22 + k
            if y < 31:
                w = 1 if k < ln - 2 else 2
                for xx in range(x0, x0 + w):
                    g[y][xx] = RESIN_D if k < ln - 2 else RESIN
        g[min(30, 22 + ln)][x0] = CYAN
    # gloss
    for (x, y) in ((10, 9), (11, 9), (10, 10), (12, 8), (13, 8), (19, 11), (20, 12)):
        g[y][x] = WHITE if (x, y) in ((10, 9), (12, 8)) else CYAN
    for _ in range(6):
        x, y = r.randint(8, 23), r.randint(10, 20)
        if g[y][x] in (RESIN, RESIN_D):
            g[y][x] = RESIN_L
    return finish(g, 'gloom_resin')


def crystal_wart():
    g = blank()
    # the rock chip it grew on
    for y in range(32):
        for x in range(32):
            dx, dy = (x - 15.5) / 12.5, (y - 25) / 4.5
            if dx * dx + dy * dy < 1 and y >= 21:
                g[y][x] = ROCK_L if y < 23 else ROCK if y < 27 else ROCK_D
                if (x * 7 + y * 3) % 11 == 0:
                    g[y][x] = PIT
                if y == 21 or (y == 22 and x % 4 == 0):
                    g[y][x] = RIM
    # three shards: (base x, base width, top y, lean)
    for bx, w, top, lean in ((15, 6, 3, 0.15), (8, 4, 10, -0.35), (22, 4, 9, 0.4)):
        for y in range(top, 24):
            f = (y - top) / (24 - top)
            half = max(0.5, w / 2 * min(1, f * 1.8))
            cx = bx + lean * (24 - y)
            for x in range(32):
                d = x + 0.5 - cx
                if abs(d) <= half:
                    c = RESIN_L if d < -half * 0.3 else RESIN if d < half * 0.35 else RESIN_D
                    if f < 0.18:
                        c = CYAN
                    g[y][x] = c
            # a facet line up its middle
            xm = int(cx)
            if 0 <= xm < 32 and y > top + 2:
                g[y][xm] = CYAN if y < top + 6 else RESIN_L
    g[4][15] = WHITE
    g[11][9] = WHITE
    return finish(g, 'crystal_wart')


def venomous_skin():
    g = blank()
    for y in range(32):
        for x in range(32):
            # a curled scrap: a wide rounded diamond, its lower right curling over (wet blue inside)
            u, v = (x - 15.5) / 13, (y - 15.5) / 11
            if abs(u) + abs(v) * 1.15 < 1 and not (u > 0.3 and v < -0.45):
                g[y][x] = ROCK if (x // 5 + y // 4) % 3 else ROCK_D
                if (x % 5 == 0 or y % 4 == 0) and (x + y) % 3:
                    g[y][x] = RIM
                if (x * 13 + y * 7) % 23 == 0:
                    g[y][x] = PIT
    # the curl: its inside showing, wet and blue
    for y in range(32):
        for x in range(32):
            u, v = (x - 21) / 6.5, (y - 21) / 5.0
            if u * u + v * v < 1 and u + v > -0.2:
                g[y][x] = RESIN_D if u + v < 0.6 else RESIN
                if u + v > 1.0:
                    g[y][x] = RESIN_L
    for (x, y) in ((22, 20), (23, 21), (19, 23)):
        g[y][x] = CYAN
    return finish(g, 'venomous_skin')


def melted_eyeball():
    g = blank()
    for y in range(32):
        for x in range(32):
            dx, dy = (x - 15.5) / 11, (y - 13.5) / 11
            r2 = dx * dx + dy * dy
            if r2 < 1:
                lam = -dx * 0.6 - dy * 0.8
                g[y][x] = shade(RESIN, RESIN_D, RESIN_L, lam)
                # the cyan rim round the pupil, the slit pupil
                ex, ey = (x - 16) / 6.0, (y - 13.5) / 6.5
                if ex * ex + ey * ey < 1:
                    g[y][x] = CYAN
                    if abs(x - 16 + 0.5) < 1.6 * math.sqrt(max(0, 1 - ((y - 13.5) / 6.0) ** 2)):
                        g[y][x] = PUPIL
    # melting: the bottom running into drips
    for x0, ln in ((8, 6), (12, 9), (19, 7), (23, 4)):
        for k in range(ln):
            y = 22 + k
            if y < 31:
                g[y][x0] = RESIN_D
                g[y][x0 + 1] = RESIN_D if k < ln - 1 else RESIN
        g[min(30, 22 + ln)][x0] = CYAN
    for y in range(20, 25):
        for x in range(7, 26):
            if g[y][x] is None and (x - 16) ** 2 / 81 + (y - 21) ** 2 / 9 < 1:
                g[y][x] = RESIN_D
    g[9][12] = GLINT
    g[9][13] = GLINT
    g[10][12] = GLINT
    g[7][10] = WHITE
    g[6][11] = WHITE
    return finish(g, 'melted_eyeball')


def wjson(obj, *path):
    p = os.path.join(A, *path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump(obj, open(p, 'w', encoding='utf8'), indent=2)


def main():
    ims = [gloom_resin(), crystal_wart(), venomous_skin(), melted_eyeball()]
    for n in ('gloom_resin', 'crystal_wart', 'venomous_skin', 'melted_eyeball'):
        wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, 'models', 'item', n + '.json')
    # its egg: drawn by its block entity (the model only gives it a particle)
    wjson({'textures': {'particle': 'projectminecraft:block/gloom_rock'}}, 'models', 'block', 'blubbering_toad_egg.json')
    wjson({'variants': {f'facing={d}': {'model': 'projectminecraft:block/blubbering_toad_egg'} for d in ('north', 'east', 'south', 'west')}},
          'blockstates', 'blubbering_toad_egg.json')
    p = os.path.join(A, 'lang', 'en_us.json')
    L = json.load(open(p, encoding='utf8'))
    L.update({
        'item.projectminecraft.gloom_resin': 'Gloom Resin',
        'item.projectminecraft.crystal_wart': 'Crystal Wart',
        'item.projectminecraft.venomous_skin': 'Venomous Skin',
        'item.projectminecraft.melted_eyeball': 'Melted Eyeball',
        'block.projectminecraft.blubbering_toad_egg': 'Blubbering Toad (Egg)',
    })
    with open(p, 'w', encoding='utf8') as f:
        json.dump(L, f, indent=2, ensure_ascii=False)
        f.write('\n')
    sheet = Image.new('RGBA', (4 * 160, 160), (40, 44, 50, 255))
    for i, im in enumerate(ims):
        sheet.paste(im.resize((128, 128), Image.NEAREST), (i * 160 + 16, 16), im.resize((128, 128), Image.NEAREST))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'toad_items_preview.png'))
    print('icons, models, lang written')


if __name__ == '__main__':
    main()
