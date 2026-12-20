"""The Ring's effect icons (18x18): Rouge and Bleu paint splats, Touche Hardie's claw marks, Palette Vibrante's palette."""
import math, os
from PIL import Image

OUT = 'src/main/resources/assets/projectminecraft/textures/mob_effect'
OUTLINE = (24, 14, 18, 255)


def splat(base, light, dark, seed):
    im = Image.new('RGBA', (18, 18))
    px = im.load()
    import random
    r = random.Random(seed)
    blobs = [(9, 8, 5.2)] + [(9 + math.cos(a) * 5.5, 8 + math.sin(a) * 5.0, 1.6 + r.random() * 1.2) for a in (0.3, 1.5, 2.6, 3.7, 4.9, 5.8)]
    drips = [(6, 13, 16), (11, 13, 17), (13, 12, 14)]
    def inside(x, y):
        if any((x - bx) ** 2 + (y - by) ** 2 <= br * br for bx, by, br in blobs): return True
        return any(x == dx and y0 <= y <= y1 for dx, y0, y1 in drips)
    for y in range(18):
        for x in range(18):
            if inside(x, y):
                d = math.hypot(x - 7.5, y - 6.5)
                px[x, y] = light if d < 2.2 else base if d < 5 else dark
    for y in range(18):
        for x in range(18):
            if px[x, y][3] == 0 and any(0 <= x + dx < 18 and 0 <= y + dy < 18 and px[x + dx, y + dy][3] and px[x + dx, y + dy] != OUTLINE
                                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = OUTLINE
    return im


def claws():
    im = Image.new('RGBA', (18, 18))
    px = im.load()
    for i, off in enumerate((-4, 0, 4)):
        for t in range(13):
            x = 3 + off + t * 0.85 + 2
            y = 2 + t * 1.05
            w = 1 if t < 2 or t > 10 else 2
            for k in range(w):
                xi, yi = int(x) + k, int(y)
                if 0 <= xi < 18 and 0 <= yi < 18:
                    px[xi, yi] = (255, 236, 170, 255) if k == 0 else (214, 160, 52, 255)
    for y in range(18):
        for x in range(18):
            if px[x, y][3] == 0 and any(0 <= x + dx < 18 and 0 <= y + dy < 18 and px[x + dx, y + dy][3] and px[x + dx, y + dy] != OUTLINE
                                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = OUTLINE
    return im


def palette():
    im = Image.new('RGBA', (18, 18))
    px = im.load()
    for y in range(18):
        for x in range(18):
            if ((x - 9) / 7.6) ** 2 + ((y - 9) / 6.4) ** 2 <= 1 and not ((x - 12.5) ** 2 + (y - 12) ** 2 <= 2.6):
                px[x, y] = (236, 222, 196, 255) if y < 10 else (206, 188, 160, 255)
    for (cx, cy, c) in ((5, 7, (200, 30, 40)), (9, 5, (230, 186, 70)), (13, 7, (44, 78, 206)), (6, 11, (226, 96, 192))):
        for y in range(18):
            for x in range(18):
                if (x - cx) ** 2 + (y - cy) ** 2 <= 2.3:
                    px[x, y] = c + (255,)
        px[cx - 1, cy - 1] = tuple(min(255, v + 70) for v in c) + (255,)
    for y in range(18):
        for x in range(18):
            if px[x, y][3] == 0 and any(0 <= x + dx < 18 and 0 <= y + dy < 18 and px[x + dx, y + dy][3] and px[x + dx, y + dy] != OUTLINE
                                        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = OUTLINE
    return im


splat((192, 32, 42, 255), (240, 96, 96, 255), (120, 14, 22, 255), 3).save(os.path.join(OUT, 'rouge.png'))
splat((42, 74, 200, 255), (112, 150, 250, 255), (22, 36, 120, 255), 5).save(os.path.join(OUT, 'bleu.png'))
claws().save(os.path.join(OUT, 'touche_hardie.png'))
palette().save(os.path.join(OUT, 'palette_vibrante.png'))
print('ok')
