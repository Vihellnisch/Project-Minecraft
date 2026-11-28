"""
Der Fluchschütze's egg sheet (textures/entity/fluchschutze/fluchschutze_egg.png), painted at 2x (256 px for a 128 box-UV
layer). Regions (in layer units):
  CORE   (0, 0)   64x40  a mass of burnt-out ember: black-crimson, red seams glowing through
  CLOAK  (0, 40)  96x40  his torn black cloak: black cloth, grey-brown folds, the hems ragged (cut out)
  GEM    (96, 0)  16x8   the blue four-pointed star: pale blue-white at the heart, deep blue facets
  MOUNT  (96, 8)  16x8   the star's dark mount
  POUCH  (96, 16) 24x12  a scorched brown leather pouch lying in the mud
  SMOKE  (96, 28) 24x12  pale smoke puffs (the grey-white lumps round his feet)
Run: python tools/gen_fell_egg.py
"""
import os, random
from PIL import Image

PX = 2
W = H = 128
OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'projectminecraft',
                   'textures', 'entity', 'fluchschutze', 'fluchschutze_egg.png')
img = Image.new('RGBA', (W * PX, H * PX), (0, 0, 0, 0))
px = img.load()
R = random.Random(8630)


def put(x, y, c):
    if 0 <= x < W * PX and 0 <= y < H * PX:
        px[x, y] = c


def noise(x, y, s):
    return (hash((x // s, y // s, s)) % 1000) / 1000.0


def region(u, v, w, h, paint):
    for y in range(v * PX, (v + h) * PX):
        for x in range(u * PX, (u + w) * PX):
            c = paint(x - u * PX, y - v * PX, w * PX, h * PX)
            if c: put(x, y, c)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


# CORE: black-crimson ember with seams of red light
def core(x, y, w, h):
    n = 0.5 * noise(x, y, 3) + 0.3 * noise(x + 7, y + 3, 7) + 0.2 * noise(x, y, 13)
    base = mix((18, 6, 8, 255), (58, 10, 14, 255), n)
    seam = abs(((x * 0.37 + y * 0.81 + 9 * noise(x, y, 11)) % 12) - 6)
    if seam < 0.9: base = mix(base, (200, 30, 26, 255), 0.75)
    elif seam < 1.8: base = mix(base, (120, 16, 16, 255), 0.5)
    return base


region(0, 0, 64, 40, core)


# CLOAK: black cloth, folds running down, the lower edge torn into tongues (alpha cut)
def cloak(x, y, w, h):
    fold = (x + int(3 * noise(x, y, 9))) % 14
    shade = 0.15 + 0.12 * (fold / 14.0) + 0.1 * noise(x, y, 4)
    c = mix((10, 10, 12, 255), (52, 46, 44, 255), shade)
    # a scorched edge of dull red-brown near the hem
    hem = h - y
    tear = int(6 + 5 * noise(x, 0, 3) + 4 * noise(x, 0, 7))
    if hem < tear: return None
    if hem < tear + 3: c = mix(c, (70, 30, 20, 255), 0.5)
    # small holes burnt through
    if noise(x, y, 5) > 0.97: return None
    return c


region(0, 40, 96, 40, cloak)


# GEM: the blue star, pale at its heart
def gem(x, y, w, h):
    cx, cy = w / 2, h / 2
    d = abs(x - cx) / cx + abs(y - cy) / cy
    c = mix((210, 235, 255, 255), (30, 70, 170, 255), min(1, d))
    if (x + y) % 6 == 0: c = mix(c, (255, 255, 255, 255), 0.35)
    return c


region(96, 0, 16, 8, gem)
region(96, 8, 16, 8, lambda x, y, w, h: mix((14, 14, 22, 255), (40, 40, 56, 255), noise(x, y, 3)))


def pouch(x, y, w, h):
    c = mix((70, 44, 22, 255), (128, 86, 44, 255), 0.5 * noise(x, y, 3) + 0.5 * noise(x, y, 8))
    if y % 10 == 0 or x % 16 == 0: c = mix(c, (40, 24, 12, 255), 0.6)
    return c


region(96, 16, 24, 12, pouch)


def smoke(x, y, w, h):
    n = 0.6 * noise(x, y, 4) + 0.4 * noise(x, y, 9)
    return mix((96, 90, 88, 255), (150, 144, 138, 255), n)


region(96, 28, 24, 12, smoke)

# BLADES (0, 80): six jagged tongues of flame, 20x46 each (as the sprite draws them: hard-edged shards of bright crimson,
# a darker blood-red heart running up each, a few hot flecks), cut out round their shapes
from PIL import ImageDraw
BLADE_V, BLADE_W, BLADE_H = 80, 20, 46


def blade(i):
    rr = random.Random(100 + i)
    ox, oy = i * (BLADE_W + 1) * PX, BLADE_V * PX
    w, h = BLADE_W * PX, BLADE_H * PX
    cx = w / 2 + rr.uniform(-3, 3)
    tipx = cx + rr.uniform(-10, 10)
    left, right = [], []
    n = 7
    for k in range(n + 1):
        f = k / n
        half = (w / 2 - 2) * (1 - f) ** 0.5
        x0 = cx + (tipx - cx) * f * f
        y = h - 1 - f * (h - 2)
        jag = rr.uniform(0.55, 1.0) if 0 < k < n else 1
        left.append((x0 - half * jag, y))
        right.append((x0 + half * rr.uniform(0.55, 1.0) if 0 < k < n else x0 + half, y))
        # a side spike now and then
        if 1 < k < n - 1 and rr.random() < 0.3:
            side = left if rr.random() < 0.5 else right
            sx = side[-1][0] + (-1 if side is left else 1) * rr.uniform(4, 8)
            side.append((sx, y - rr.uniform(6, 14)))
            side.append((side[-2][0], y - rr.uniform(2, 5)))
    poly = left + [(tipx, 0)] + right[::-1]
    layer = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.polygon(poly, fill=(218, 30, 30, 255))
    # the darker heart
    inner = [(cx + (x - cx) * 0.45 + (tipx - cx) * 0.1, h - (h - y) * 0.82) for (x, y) in poly]
    d.polygon(inner, fill=(146, 14, 20, 255))
    inner2 = [(cx + (x - cx) * 0.2, h - (h - y) * 0.55) for (x, y) in poly]
    d.polygon(inner2, fill=(92, 8, 12, 255))
    # hot flecks near the edges
    lp = layer.load()
    for _ in range(14):
        x, y = rr.randrange(w), rr.randrange(h // 3, h)
        if lp[x, y][3] and lp[x, y][0] > 150:
            for dx in range(2):
                for dy in range(2):
                    if 0 <= x + dx < w and 0 <= y + dy < h and lp[x + dx, y + dy][3]: lp[x + dx, y + dy] = (236, 70, 60, 255)
    img.alpha_composite(layer, (int(ox), int(oy)))


for i in range(6): blade(i)
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print('wrote', os.path.normpath(OUT))
