"""
The Extraction machine's sheet (textures/entity/extractor.png, painted at 2x: 512 px for a 256 layer), the lit EXTRACTION
sign's three block textures (32 px each, 2x), and the blockstates and models for the machine's blocks and the sign.
Regions are in layer units and must match ExtractorRenderer:

  side strips (box-UV side row: left d | front w | right d | back w, height h)
    PLINTH (0,0) 48x3x48     LIP (0,3) 48x2x48     BODY (0,5) 46x11x46    CAPLIP (0,16) 46x2x46
    CAP (0,18) 44x8x44       COLLAR (0,26) 40x3x40 PUMP (0,29) 10x22x10   PUMPBASE (40,29) 12x3x12
    HATCHF (40,32) 18x9x1
  faces
    CAPTOP (0,52) 44x44      COLLARTOP (44,52) 40x40   PAD (84,52) 30x30   LABEL (114,52) 30x6
    GLASS (114,58) 14x31     DIAL (144,52) 8x8         HATCHD (152,52) 14x7  HOLE (166,52) 14x7
    PUMPTOP (180,52) 10x10
  materials (stretched over whole faces)
    BRASS (200,0) 16  COPPER (216,0) 16  DARK (232,0) 16  WHITE (248,0) 8  RED (248,8) 8
    RUBBER (200,16) 4x64  PILLAR (204,16) 3x40  SIGHT (232,16) 4x10  AMBER (240,16) 8x8

Run: python tools/gen_extraction.py
"""
import json
import os
import random

from PIL import Image

PX = 2
W = H = 256
ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
img = Image.new('RGBA', (W * PX, H * PX), (0, 0, 0, 0))
px = img.load()
R = random.Random(4170)


def put(x, y, c):
    if 0 <= x < W * PX and 0 <= y < H * PX:
        px[x, y] = c


def h2(x, y, s=1):
    v = (x * 73856093 ^ y * 19349663 ^ s * 83492791) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return (v & 0xFFFF) / 65535.0


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + ((c[3],) if len(c) > 3 else (255,))


def region(u, v, w, h, paint):
    """paint(x, y, w, h) in image pixels inside the region; returns a colour or None."""
    for y in range(v * PX, (v + h) * PX):
        for x in range(u * PX, (u + w) * PX):
            c = paint(x - u * PX, y - v * PX, w * PX, h * PX)
            if c:
                put(x, y, c)


def strip(u, v, w, h, d, paint):
    """A box's side row: paint(face, x, y, fw, fh) with face 0 left, 1 front, 2 right, 3 back."""
    faces = [(0, d), (d, w), (d + w, d), (2 * d + w, w)]
    for f, (o, fw) in enumerate(faces):
        region(u + o, v, fw, h, lambda x, y, ww, hh, f=f: paint(f, x, y, ww, hh))


# ------------------------------------------------------------------ palette
BEIGE = (222, 204, 164, 255)
BEIGE_D = (176, 152, 110, 255)
BEIGE_L = (240, 228, 196, 255)
TRIM = (122, 86, 52, 255)
TRIM_D = (78, 52, 30, 255)
TRIM_L = (158, 116, 72, 255)
ORANGE = (234, 152, 40, 255)
BLACK = (34, 30, 26, 255)
COPPER = (186, 110, 62, 255)
COPPER_L = (228, 156, 100, 255)
COPPER_D = (120, 64, 34, 255)
BRASS = (198, 162, 82, 255)
BRASS_L = (236, 210, 132, 255)
BRASS_D = (128, 98, 42, 255)
STEEL = (54, 56, 62, 255)
STEEL_L = (92, 96, 104, 255)
STEEL_D = (26, 27, 31, 255)
MINT = (127, 232, 200, 255)


def grain(c, x, y, amt=0.05):
    return shade(c, 1 + (h2(x, y) - 0.5) * amt * 2)


def panel(x, y, w, h, base=BEIGE, cols=1, rivets=True):
    """A painted metal panel: bevelled seams every w/cols, rivets in the corners, a little grime low down."""
    pw = w / cols
    lx = int(x % pw)
    c = grain(base, x, y)
    # grime toward the bottom
    c = mix(c, shade(base, 0.82), (y / h) ** 3 * 0.6 * (0.6 + 0.4 * h2(x // 3, y // 5, 3)))
    if lx == 0 or y == 0:
        c = shade(base, 1.12)
    if lx == int(pw) - 1 or y == h - 1:
        c = shade(base, 0.7)
    if rivets and h >= 10:
        for rx in (3, int(pw) - 4):
            for ry in (3, h - 4):
                if abs(lx - rx) <= 1 and abs(y - ry) <= 1:
                    c = BEIGE_D if (lx - rx, y - ry) != (-1, -1) else BEIGE_L
    return c


def hazard(x, y, w, h):
    s = ((x + y) // 6) % 2
    c = ORANGE if s == 0 else BLACK
    c = grain(c, x, y, 0.08)
    if h2(x // 2, y // 2, 9) > 0.93:
        c = mix(c, (90, 80, 70, 255), 0.6)     # chipped
    if y == 0:
        c = shade(c, 1.15)
    if y == h - 1:
        c = shade(c, 0.6)
    return c


def trim(x, y, w, h):
    c = grain(TRIM, x, y, 0.06)
    if y == 0:
        c = TRIM_L
    if y == h - 1:
        c = TRIM_D
    if h >= 4 and y == h // 2 and x % 16 in (7, 8):
        c = TRIM_L
    return c


# ------------------------------------------------------------------ the base, the cap
strip(0, 0, 48, 3, 48, lambda f, x, y, w, h: hazard(x, y, w, h))
strip(0, 3, 48, 2, 48, lambda f, x, y, w, h: trim(x, y, w, h))
strip(0, 16, 46, 2, 46, lambda f, x, y, w, h: trim(x, y, w, h))


def body(f, x, y, w, h):
    c = panel(x, y, w, h, cols=3)
    # louvred vents on the sides and the back
    if f != 1 and (w // 3) <= x < (2 * w // 3) and 5 <= y < h - 5:
        c = STEEL_D if (y - 5) % 3 == 0 else (STEEL if (y - 5) % 3 == 1 else STEEL_L)
        if x in (w // 3, 2 * w // 3 - 1):
            c = BEIGE_D
    # a warning plate low on each side of the front
    if f == 1 and (6 <= x < 22 or w - 22 <= x < w - 6) and h - 8 <= y < h - 4:
        c = hazard(x, y, w, h)
    return c


strip(0, 5, 46, 11, 46, body)


def cap(f, x, y, w, h):
    c = panel(x, y, w, h, cols=2)
    # a grille band along the middle
    if 4 <= y < h - 4 and 8 <= (x % (w // 2)) < (w // 2) - 8:
        c = STEEL_D if x % 3 == 0 else STEEL
    return c


strip(0, 18, 44, 8, 44, cap)


def captop(x, y, w, h):
    c = panel(x, y, w, h, cols=2)
    cx, cy = w / 2, h / 2
    d = max(abs(x - cx), abs(y - cy))
    if d > w / 2 - 4:
        c = hazard(x, y, w, h)
    if (x - cx) ** 2 + (y - cy) ** 2 < 18 ** 2:
        c = STEEL if (int(((x - cx) ** 2 + (y - cy) ** 2) ** 0.5) % 4) else STEEL_D
    return c


region(0, 52, 44, 44, captop)


def copper(x, y, w, h, bolts=True):
    c = grain(COPPER, x, y, 0.07)
    if y == 0:
        c = COPPER_L
    if y == h - 1:
        c = COPPER_D
    if bolts and h >= 5 and x % 14 == 6 and h // 2 - 1 <= y <= h // 2:
        c = BRASS_L
    # verdigris here and there
    if h2(x // 3, y // 3, 4) > 0.9:
        c = mix(c, (90, 168, 140, 255), 0.45)
    return c


strip(0, 26, 40, 3, 40, lambda f, x, y, w, h: copper(x, y, w, h))


def collartop(x, y, w, h):
    c = copper(x, y, w, h, bolts=False)
    cx, cy = w / 2, h / 2
    r = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
    if abs(r - (w / 2 - 5)) < 1.2:
        c = BRASS_L
    a = (x - cx, y - cy)
    if int(r) == int(w / 2 - 9) and (x + y) % 6 < 2:
        c = COPPER_D
    return c


region(44, 52, 40, 40, collartop)


def pad(x, y, w, h):
    cx, cy = w / 2 - 0.5, h / 2 - 0.5
    r = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
    R0 = w / 2
    if r > R0:
        return grain(STEEL_D, x, y)
    c = grain((30, 33, 38, 255), x, y, 0.08)
    for rr, col in ((R0 - 2, (150, 245, 220, 255)), (R0 * 0.72, (110, 220, 196, 255)), (R0 * 0.42, (150, 245, 220, 255))):
        if abs(r - rr) < 1.1:
            c = col
    # spokes between the inner rings
    import math
    ang = math.atan2(y - cy, x - cx)
    if R0 * 0.44 < r < R0 * 0.7 and (abs(math.sin(ang * 4)) < 0.08):
        c = (90, 190, 170, 255)
    if r < 3:
        c = (220, 255, 245, 255)
    return c


region(84, 52, 30, 30, pad)

# ------------------------------------------------------------------ the 4x7 letters (EXTRACTION) for the label and the sign
FONT = {
    'E': ["####", "#...", "#...", "###.", "#...", "#...", "####"],
    'X': ["#..#", "#..#", ".##.", ".##.", ".##.", "#..#", "#..#"],
    'T': ["####", ".##.", ".##.", ".##.", ".##.", ".##.", ".##."],
    'R': ["###.", "#..#", "#..#", "###.", "#.#.", "#..#", "#..#"],
    'A': [".##.", "#..#", "#..#", "####", "#..#", "#..#", "#..#"],
    'C': [".###", "#...", "#...", "#...", "#...", "#...", ".###"],
    'I': ["####", ".##.", ".##.", ".##.", ".##.", ".##.", "####"],
    'O': [".##.", "#..#", "#..#", "#..#", "#..#", "#..#", ".##."],
    'N': ["#..#", "##.#", "##.#", "#.##", "#.##", "#..#", "#..#"],
}


def text_mask(word, scale, gap):
    cols = []
    for i, ch in enumerate(word):
        g = FONT[ch]
        for cx in range(4):
            for _ in range(scale):
                cols.append([g[r][cx] == '#' for r in range(7)])
        if i < len(word) - 1:
            for _ in range(gap):
                cols.append([False] * 7)
    return cols  # cols[x][row]


def lit(word, w, h, scale, gap, oy):
    cols = text_mask(word, scale, gap)
    ox = (w - len(cols)) // 2
    on = set()
    for x, col in enumerate(cols):
        for r in range(7):
            if col[r]:
                for sy in range(scale):
                    on.add((ox + x, oy + r * scale + sy))
    return on


LABEL_ON = lit("EXTRACTION", 30 * PX, 6 * PX, 1, 1, 2)


def label(x, y, w, h):
    c = grain((22, 18, 14, 255), x, y, 0.1)
    if y == 0 or y == h - 1 or x == 0 or x == w - 1:
        return BRASS_D
    if (x, y) in LABEL_ON:
        return (255, 204, 96, 255)
    if any((x + dx, y + dy) in LABEL_ON for dx in (-1, 0, 1) for dy in (-1, 0, 1)):
        return (96, 58, 22, 255)
    return c


region(114, 52, 30, 6, label)


def glass(x, y, w, h):
    c = (178, 238, 222, 64)
    # streaks of reflected light
    s = (x + y * 0.45) % 26
    if s < 2.0:
        c = (230, 255, 248, 130)
    elif 4 <= s < 5:
        c = (210, 250, 240, 96)
    if y < 2 or y >= h - 2:
        c = (60, 84, 80, 200)
    return c


region(114, 58, 14, 31, glass)


def dial(x, y, w, h):
    import math
    cx, cy = w / 2 - 0.5, h / 2 - 0.5
    r = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
    R0 = w / 2
    if r > R0:
        return None
    if r > R0 - 1.5:
        return BRASS_L if y < cy else BRASS_D
    c = (238, 232, 208, 255)
    ang = math.degrees(math.atan2(y - cy, x - cx))  # 0 = right, 90 = down
    # the scale runs over the top half and round the sides (from -210 to 30 degrees)
    a = (ang + 360) % 360
    on_scale = a >= 150 or a <= 30
    if on_scale and R0 - 4 < r < R0 - 1.5:
        tick = round(a / 15) * 15
        if abs(a - tick) < 3.2:
            c = (40, 36, 30, 255)
        if (a >= 330 or a <= 30) and R0 - 3.5 < r:
            c = (60, 200, 170, 255)   # the "full" band
    if r < 1.6:
        c = (40, 36, 30, 255)
    return c


region(144, 52, 8, 8, dial)


def hatchdoor(x, y, w, h):
    c = grain(STEEL_L, x, y, 0.06)
    if y < 3 or y >= h - 3:
        c = hazard(x, y, w, h)
    if w // 2 - 4 <= x < w // 2 + 4 and h // 2 - 1 <= y <= h // 2:
        c = BRASS_L
    if x == 0 or x == w - 1:
        c = STEEL_D
    return c


region(152, 52, 14, 7, hatchdoor)
region(166, 52, 14, 7, lambda x, y, w, h: mix((10, 10, 12, 255), (40, 34, 30, 255), y / h))
region(180, 52, 10, 10, lambda x, y, w, h: panel(x, y, w, h, rivets=False))


def pump(f, x, y, w, h):
    c = panel(x, y, w, h, rivets=True)
    # a hazard band near the top, a stencilled "PE" on the side
    if 6 <= y < 9:
        c = hazard(x, y, w, h)
    if f in (0, 2) and h - 20 <= y < h - 8 and 4 <= x < w - 4 and (x // 2 + y // 2) % 5 == 0:
        c = BEIGE_D
    return c


strip(0, 29, 10, 22, 10, pump)
strip(40, 29, 12, 3, 12, lambda f, x, y, w, h: hazard(x, y, w, h))


def hatchframe(f, x, y, w, h):
    return trim(x, y, w, h)


strip(40, 32, 18, 9, 1, hatchframe)

# ------------------------------------------------------------------ materials
region(200, 0, 16, 16, lambda x, y, w, h: mix(BRASS_L, BRASS_D, y / h * 0.8 + (h2(x, y) - 0.5) * 0.15) if x % 10 else BRASS_D)
region(216, 0, 16, 16, lambda x, y, w, h: copper(x, y, w, h, bolts=False))
region(232, 0, 16, 16, lambda x, y, w, h: grain(STEEL, x, y, 0.1) if (x + y) % 9 else STEEL_L)
region(248, 0, 8, 8, lambda x, y, w, h: (255, 255, 255, 255))
region(248, 8, 8, 8, lambda x, y, w, h: mix((230, 60, 50, 255), (130, 20, 20, 255), (x + y) / (w + h)))
region(200, 16, 4, 64, lambda x, y, w, h: shade((44, 40, 38, 255), 0.75 if y % 6 < 2 else (1.15 if x in (2, 3) else 1.0)))


def pillar(x, y, w, h):
    c = trim(x, y, w, h) if 8 < y < h - 8 else hazard(x, y, w, h)
    if x == 0:
        c = shade(c, 1.15)
    if x == w - 1:
        c = shade(c, 0.7)
    return c


region(204, 16, 3, 40, pillar)
region(232, 16, 4, 10, lambda x, y, w, h: BRASS_D if x in (0, w - 1) or y in (0, h - 1) else (30, 40, 40, 255))
region(240, 16, 8, 8, lambda x, y, w, h: mix((255, 210, 90, 255), (200, 110, 20, 255), ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5 / 10))

out = os.path.join(ROOT, 'textures', 'entity', 'extractor.png')
os.makedirs(os.path.dirname(out), exist_ok=True)
img.save(out)
print('wrote', os.path.normpath(out))

# ------------------------------------------------------------------ the lit sign, three blocks (32 px each)
SIGN_W = 96
ON = lit("EXTRACTION", SIGN_W, 32, 2, 1, 9)
for part in range(3):
    s = Image.new('RGBA', (32, 32))
    sp = s.load()
    for y in range(32):
        for x in range(32):
            gx = part * 32 + x
            c = grain((26, 20, 14, 255), gx, y, 0.12)
            if y < 3 or y >= 29:
                c = BRASS if 0 < y < 31 else BRASS_D
                if y in (2, 29):
                    c = BRASS_D
            elif (gx, y) in ON:
                c = (255, 206, 100, 255) if (gx + y) % 7 else (255, 232, 160, 255)
            elif any((gx + dx, y + dy) in ON for dx in (-1, 0, 1) for dy in (-1, 0, 1)):
                c = (110, 64, 24, 255)
            if (part == 0 and x == 0) or (part == 2 and x == 31):
                c = BRASS_D
            sp[x, y] = c
    p = os.path.join(ROOT, 'textures', 'block', f'lc_extraction_sign_{part}.png')
    s.save(p)
print('wrote the sign')


# ------------------------------------------------------------------ blockstates and models
def dump(path, obj):
    path = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf8') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


ROT = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
dump('models/block/extractor.json', {"textures": {"particle": "projectminecraft:block/lc_wall"}})
dump('blockstates/extractor.json', {"variants": {"": {"model": "projectminecraft:block/extractor"}}})
dump('blockstates/extractor_part.json', {"variants": {"": {"model": "projectminecraft:block/extractor"}}})
variants = {}
for part in range(3):
    dump(f'models/block/lc_extraction_sign_{part}.json', {"parent": "minecraft:block/orientable", "textures": {
        "front": f"projectminecraft:block/lc_extraction_sign_{part}", "side": "projectminecraft:block/lc_wall_trim",
        "top": "projectminecraft:block/lc_wall_trim"}})
    for f, y in ROT.items():
        v = {"model": f"projectminecraft:block/lc_extraction_sign_{part}"}
        if y:
            v["y"] = y
        variants[f"facing={f},part={part}"] = v
dump('blockstates/lc_extraction_sign.json', {"variants": variants})
dump('models/item/lc_extraction_sign.json', {"parent": "projectminecraft:block/lc_extraction_sign_1"})
print('wrote the models')
