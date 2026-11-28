"""Ecstasy (The Dreaming Current's E.G.O) art and data, after LobCorp's suit atlas, weapon sprite and gift (reference only, all
painted here): the suit's armour textures (128x128, 2x skin layout; layer_1 the coat and sleeves, layer_2 the trousers), the
gift bubble's texture, the display pedestal, 32x32 icons, item/block JSON, lang and the Extraction recipes.
Run: python tools/gen_dreaming_gear.py"""
import colorsys, json, math, os, random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'projectminecraft')
D = os.path.join(RES, 'data', 'projectminecraft')
rnd = random.Random(71)

OUT = (0x14, 0x12, 0x1c)
COAT, COAT_L, COAT_D = (0x7c, 0x8c, 0xb0), (0x9c, 0xac, 0xcc), (0x56, 0x62, 0x84)
BAND = (0x22, 0x24, 0x34)
VEST, VEST_L, VEST_D = (0x1e, 0x5c, 0xe6), (0x4a, 0x86, 0xff), (0x12, 0x36, 0x9a)
HEM, HEM_L, HEM_D = (0xa8, 0x1e, 0xe0), (0xc8, 0x5a, 0xf4), (0x6a, 0x10, 0x96)
WHITE, RED, RED_D = (0xf2, 0xf2, 0xf6), (0xe2, 0x14, 0x1e), (0x8a, 0x08, 0x10)
CYAN, CYAN_L = (0x22, 0xc8, 0xe0), (0x8a, 0xf0, 0xff)
ORANGE, ORANGE_D = (0xf2, 0x78, 0x1c), (0xa8, 0x48, 0x08)
MAGENTA, MAGENTA_D = (0xe2, 0x1c, 0xd2), (0x92, 0x0c, 0x88)
SHOE, SHOE_L = (0x18, 0x18, 0x20), (0x3a, 0x3a, 0x48)
PLASTER, PLASTER_D = (0xf0, 0xc8, 0x3a), (0xb0, 0x88, 0x18)
BLOOD = (0xa0, 0x0c, 0x14)
BRUISE = (0x7a, 0x58, 0x9a)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def jit(c, amt=6):
    d = rnd.randint(-amt, amt)
    return tuple(max(0, min(255, v + d)) for v in c)


def save(im, *parts):
    p = os.path.join(A, *parts)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    im.save(p)


def wjson(obj, *parts, base=A):
    p = os.path.join(base, *parts)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write('\n')


# ---------------------------------------------------------------- the armour (2x skin layout)

class Sheet:
    def __init__(self):
        self.im = Image.new('RGBA', (128, 128), (0, 0, 0, 0))
        self.px = self.im.load()

    def put(self, x, y, c, a=255):
        if 0 <= x < 128 and 0 <= y < 128:
            self.px[x, y] = tuple(c) + (a,)


def box_faces(u, v, w, h, d):
    """Skin-layout faces of a w*h*d box at texOffs (u, v), in 1x units: name -> (x0, y0, width, height)."""
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
            'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}


def paint_face(S, face, fn):
    """fn(fx, fy, W, H) -> colour or None, in 2x pixels of that face (0,0 top-left)."""
    x0, y0, w, h = face
    W, H = w * 2, h * 2
    for fy in range(H):
        for fx in range(W):
            c = fn(fx, fy, W, H)
            if c is not None:
                S.put(x0 * 2 + fx, y0 * 2 + fy, c)


def cloth(base, light, dark, fx, fy, W, H):
    """Fabric: lit from above, darker at the edges, a faint weave."""
    t = fy / max(1, H - 1)
    c = mix(light, base, min(1, t * 2.2)) if t < 0.45 else mix(base, dark, (t - 0.45) * 0.9)
    if fx == 0 or fx == W - 1:
        c = mix(c, dark, 0.45)
    if (fx + fy) % 4 == 0:
        c = mix(c, dark, 0.12)
    return jit(c, 4)


def coat_torso(name, fx, fy, W, H):
    # bands: two dark stripes round the coat (LobCorp's black bars), purple hem at the bottom with rivets
    hem0 = H - 7
    if name in ('top', 'bottom'):
        return cloth(COAT, COAT_L, COAT_D, fx, fy + 4, W, H + 8)
    if fy >= hem0:
        k = fy - hem0
        if k == 0:
            return OUT
        if k == 1:
            return HEM_L
        if k == H - 1 - hem0:
            return OUT
        c = mix(HEM, HEM_D, k / 6)
        if k == 3 and fx % 6 == 3:
            return OUT                                   # rivets
        if k == 4 and fx % 6 == 3:
            return HEM_L
        return jit(c, 4)
    if fy in (8, 9, 15, 16) and name != 'front':
        return BAND if fy in (9, 16) else mix(BAND, COAT_D, 0.5)
    c = cloth(COAT, COAT_L, COAT_D, fx, fy, W, hem0)
    if name == 'front':
        cx = W / 2 - 0.5
        dx = abs(fx - cx)
        # the white collar, opening into a V
        if fy <= 4 and dx <= 5 - fy * 0.4:
            return WHITE if dx > 0.6 or fy == 0 else mix(WHITE, (0xc8, 0xc8, 0xd2), 0.5)
        # the red tie
        tie = 1.5 + (fy - 2) * 0.15 if fy < 9 else max(0, 2.5 - (fy - 9) * 0.6)
        if 2 <= fy <= 12 and dx <= tie:
            return RED_D if dx > tie - 0.8 or fy == 4 else RED
        # the blue vest, a rounded plate under the tie with two seams
        vw = 6.5 - max(0, fy - 14) * 0.35
        if 5 <= fy < hem0 and dx <= vw:
            if dx > vw - 1:
                return OUT
            if fy in (11, 17):
                return VEST_D
            if fy == 5 or (dx > vw - 2):
                return VEST_L if fy < 11 else VEST
            return jit(mix(VEST_L, VEST, min(1, (fy - 5) / 10)), 4)
        if fy in (8, 9, 15, 16):
            return BAND if fy in (9, 16) else mix(BAND, COAT_D, 0.5)
    return c


def sleeve(name, side, fx, fy, W, H):
    """side: 'r' (the gun arm: cyan shoulder patch, needle marks, blood) or 'l' (plain; its yellow wristband is a plate)."""
    if name == 'top':
        return cyan_patch(fx, fy, W, H) if side == 'r' else cloth(COAT, COAT_L, COAT_D, fx, 0, W, H)
    if name == 'bottom':
        return mix(COAT_D, OUT, 0.3)
    c = cloth(COAT, COAT_L, COAT_D, fx, fy, W, H)
    if fy >= H - 6:                                    # the mitten hand
        c = jit(mix(COAT_D, (0x6a, 0x78, 0xa0), 0.5), 3)
        if fy == H - 6:
            return OUT
        if fy == H - 1:
            return mix(c, OUT, 0.5)
        return c
    if fy in (6, 7) and name != 'top':
        return BAND if fy == 7 else mix(BAND, COAT_D, 0.5)
    # the gun arm (right): the cyan shoulder patch, and needle marks with blood down the forearm (as in LobCorp's art);
    # the other arm's yellow wristband is a raised plate (coat_plates)
    outer = 'right' if side == 'r' else 'left'
    if side == 'r':
        if fy < 6 and name in ('front', outer, 'back'):
            p = cyan_patch(fx, fy, W, H)
            if p:
                return p
        if name in ('front', outer):
            holes = {(2, 11), (5, 13), (3, 15), (6, 10), (1, 14), (4, 17)}
            for hx, hy in holes:
                hx = hx % W
                if (fx, fy) == (hx, hy):
                    return BLOOD
                if (fx, fy) == (hx, hy + 1) and (hx + hy) % 2:
                    return mix(BLOOD, c, 0.4)          # a drip
                if abs(fx - hx) + abs(fy - hy) == 1:
                    return mix(c, BRUISE, 0.55)
    return c


def cyan_patch(fx, fy, W, H):
    if fy > 5:
        return None
    if fy == 5 or fx == 0 or fx == W - 1:
        return mix(CYAN, OUT, 0.5)
    return CYAN_L if fy == 0 or (fx + fy) % 5 == 0 else CYAN


def leg(name, side, fx, fy, W, H):
    if name == 'top':
        return cloth(COAT, COAT_L, COAT_D, fx, 0, W, H)
    if name == 'bottom':
        return SHOE
    if fy >= H - 5:                                     # black shoes
        if fy == H - 5:
            return OUT
        return SHOE_L if fy == H - 4 and name == 'front' else jit(SHOE, 3)
    c = cloth(COAT, COAT_L, COAT_D, fx, fy, W, H)
    pad, pad_d = (ORANGE, ORANGE_D) if side == 'r' else (MAGENTA, MAGENTA_D)
    # the knee pad: a rounded square on the front and partway round the sides
    if 8 <= fy <= 15 and name in ('front', 'left', 'right'):
        inset = 0 if name == 'front' else (3 if name == ('right' if side == 'r' else 'left') else 9)
        if name == 'front' or fx < W - inset:
            if fy in (8, 15) or (name == 'front' and fx in (0, W - 1)):
                return pad_d
            return mix(pad, WHITE, 0.25) if fy == 9 else pad
    if fy == 4 and name != 'top':
        return mix(BAND, COAT_D, 0.4)
    return c


def plate(S, u, v, w, h, d, base, light, dark, deco=None, edge=None):
    """A raised plate (a box at texOffs u, v): lit top, shaded sides and underside, a bright bevel along the top edge and a
    dark outline round every face (LobCorp's inked edges). deco(name, fx, fy, W, H, c) may repaint a pixel."""
    edge = edge or mix(dark, OUT, 0.55)
    shade = {'top': 0.0, 'front': 0.25, 'back': 0.45, 'right': 0.55, 'left': 0.55, 'bottom': 1.0}
    for n, f in box_faces(u, v, w, h, d).items():
        def fn(fx, fy, W, H, n=n):
            t = fy / max(1, H - 1)
            k = shade[n]
            c = mix(light, base, min(1, t * 1.6)) if n != 'top' else light
            c = mix(c, dark, k * 0.8 + (t * 0.35 if n not in ('top', 'bottom') else 0))
            if n not in ('top', 'bottom') and fy == 1:
                c = mix(c, (255, 255, 255), 0.35)            # the bevel catching the light
            if deco:
                c2 = deco(n, fx, fy, W, H, c)
                if c2 is not None:
                    c = c2
            if fx == 0 or fy == 0 or fx == W - 1 or fy == H - 1:
                c = edge
            return jit(c, 3)
        paint_face(S, f, fn)


def coat_plates(S):
    def vest(n, fx, fy, W, H, c):
        if n == 'front' and fy in (5, 6):
            return mix(VEST_D, OUT, 0.3)                  # the seam across the vest
        if n == 'front' and fx in (2, W - 3) and fy > 1:
            return mix(c, VEST_D, 0.5)                    # side seams
        return None
    plate(S, 0, 0, 6, 6, 1, VEST, VEST_L, VEST_D, vest)

    def hem(n, fx, fy, W, H, c):
        if n in ('front', 'back', 'left', 'right'):
            if fy == 2:
                return HEM_L                               # the trim line
            if fy == 4 and fx % 5 == 2:
                return OUT                                 # rivets
            if fy == 3 and fx % 5 == 2:
                return mix(HEM_L, (255, 255, 255), 0.4)
        return None
    plate(S, 16, 0, 9, 3, 5, HEM, HEM_L, HEM_D, hem)
    plate(S, 44, 0, 6, 1, 1, WHITE, (255, 255, 255), (0xb8, 0xb8, 0xc8), edge=(0x8a, 0x8a, 0x9a))

    def tie(n, fx, fy, W, H, c):
        return mix(RED, (255, 120, 120), 0.4) if n == 'front' and fx == W // 2 and 1 < fy < H - 2 else None
    plate(S, 58, 0, 1, 4, 1, RED, (0xff, 0x50, 0x50), RED_D, tie, edge=RED_D)
    plate(S, 0, 32, 8, 1, 4, BAND, (0x46, 0x4a, 0x60), (0x10, 0x10, 0x18))

    def pauldron(n, fx, fy, W, H, c):
        if n == 'top' and 1 < fx < W - 2 and 1 < fy < H - 2:
            return mix(CYAN_L, (255, 255, 255), 0.25) if fx + fy < 7 else None   # a soft shine on the shoulder
        return None
    plate(S, 0, 16, 4, 3, 4, CYAN, CYAN_L, mix(CYAN, OUT, 0.45), pauldron)

    def plaster(n, fx, fy, W, H, c):
        if n in ('front', 'right', 'left', 'back') and fx % 3 == 1 and fy in (2, H - 3):
            return PLASTER_D                               # the little holes in the tape
        return None
    plate(S, 0, 24, 4, 2, 4, PLASTER, mix(PLASTER, WHITE, 0.45), PLASTER_D, plaster)
    plate(S, 0, 48, 4, 1, 4, COAT_D, COAT, mix(COAT_D, OUT, 0.4))


def trouser_plates(S):
    for (u, v), (c, d) in (((0, 0), (ORANGE, ORANGE_D)), ((16, 0), (MAGENTA, MAGENTA_D))):
        def knee(n, fx, fy, W, H, col, c=c, d=d):
            if n == 'front' and 2 < fx < W - 3 and 2 < fy < H - 3:
                return mix(c, (255, 255, 255), 0.18)       # the padded middle, puffed up
            return None
        plate(S, u, v, 4, 4, 2, c, mix(c, WHITE, 0.4), d, knee)
    plate(S, 32, 0, 4, 1, 4, BAND, (0x46, 0x4a, 0x60), (0x10, 0x10, 0x18))

    def shoe(n, fx, fy, W, H, c):
        if n == 'front' and fy == 2:
            return SHOE_L                                  # the toe cap's shine
        if n in ('left', 'right') and fy == H - 2:
            return (0x50, 0x50, 0x5e)                      # the sole
        return None
    plate(S, 0, 32, 4, 2, 5, SHOE, SHOE_L, (0x08, 0x08, 0x0c), shoe, edge=(0x04, 0x04, 0x08))


def armour():
    # layer 1: coat (body 16,16) and sleeves (right 40,16; left 32,48), 4 wide; the slim model reads the same sheet
    S = Sheet()
    for n, f in box_faces(16, 16, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: coat_torso(n, fx, fy, W, H))
    for (u, v), side in (((40, 16), 'r'), ((32, 48), 'l')):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, side=side: sleeve(n, side, fx, fy, W, H))
    coat_plates(S)
    save(S.im, 'textures', 'models', 'armor', 'ecstasy_layer_1.png')
    # layer 2: trousers (right leg 0,16; left leg 16,48); the waist (body) left clear, the coat's hem covers it
    S = Sheet()
    for (u, v), side in (((0, 16), 'r'), ((16, 48), 'l')):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, side=side: leg(n, side, fx, fy, W, H))
    trouser_plates(S)
    save(S.im, 'textures', 'models', 'armor', 'ecstasy_layer_2.png')


# ---------------------------------------------------------------- the gift bubble

def iris(t):
    """Pastel iridescence: pink, peach, mint, sky, lilac."""
    h = (t % 1.0)
    r, g, b = colorsys.hsv_to_rgb(h, 0.38, 1.0)
    return int(r * 255), int(g * 255), int(b * 255)


def bubble_tex():
    W, H = 64, 32
    im = Image.new('RGBA', (W, H))
    px = im.load()
    for y in range(H):
        for x in range(W):
            u, v = x / W, y / H
            # swirled bands, like a soap film
            t = v * 1.6 + 0.18 * math.sin(u * 2 * math.pi * 2 + v * 5) + 0.08 * math.sin(u * 2 * math.pi * 5)
            c = iris(t)
            a = 120 + int(60 * abs(math.sin(t * 7)))
            # a bright window highlight on the side away from the face (u ~ 0.75), a small one near it
            for hu, hv, r in ((0.72, 0.3, 0.07), (0.80, 0.42, 0.03), (0.62, 0.62, 0.025)):
                du, dv = (u - hu) * 2, v - hv
                if du * du + dv * dv < r * r:
                    c, a = (255, 255, 255), 250
            # the knot where it meets the lips (u 0.25, v 0.5): small and dark
            px[x, y] = c + (a,)
    save(im, 'textures', 'entity', 'ecstasy_bubble.png')


# ---------------------------------------------------------------- icons (32x32)

def icon():
    return Image.new('RGBA', (32, 32), (0, 0, 0, 0))


def outline(im):
    px = im.load()
    pts = [(x, y) for y in range(32) for x in range(32) if px[x, y][3] == 0 and any(
        0 <= x + dx < 32 and 0 <= y + dy < 32 and px[x + dx, y + dy][3] > 0 and px[x + dx, y + dy][:3] != OUT
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    for x, y in pts:
        px[x, y] = OUT + (255,)
    return im


def sphere_icon(cx, cy, r, inner=None):
    im = icon()
    px = im.load()
    for y in range(32):
        for x in range(32):
            dx, dy = (x + 0.5 - cx) / r, (y + 0.5 - cy) / r
            d = dx * dx + dy * dy
            if d > 1:
                continue
            rim = d ** 2
            c = iris(0.1 + dy * 0.45 + dx * 0.25 + 0.2 * math.sin(dx * 3))
            c = mix((235, 240, 255), c, 0.35 + 0.65 * rim)
            if inner:
                ic = inner(dx, dy)
                if ic:
                    c = mix(ic, c, 0.25 + 0.5 * rim)
            if (dx + 0.42) ** 2 + (dy + 0.45) ** 2 < 0.05 or (dx + 0.1) ** 2 + (dy + 0.62) ** 2 < 0.012:
                c = (255, 255, 255)
            px[x, y] = c + (255 if rim > 0.55 else 215,)
    return im


def dream_bubble_icon():
    def ocean(dx, dy):
        wave = 0.15 + 0.08 * math.sin(dx * 9)
        if dy > wave:
            return mix((0x40, 0xa8, 0xe8), (0x10, 0x30, 0x90), min(1, (dy - wave) * 1.6))
        if dy > wave - 0.07:
            return (0xe8, 0xf8, 0xff)                    # foam
        return None
    return outline(sphere_icon(16, 16, 12.5, ocean))


def gift_icon():
    im = sphere_icon(17, 14, 11.5)
    px = im.load()
    for x, y in ((8, 24), (7, 25), (8, 25), (6, 26), (7, 26), (9, 25), (5, 27), (6, 27)):
        px[x, y] = (0x3a, 0x2a, 0x4a, 255)               # the knot and its tail
    return outline(im)


def wrapper_icon():
    im = icon()
    px = im.load()
    rb = [(0xe8, 0x3a, 0x5a), (0xf2, 0x9a, 0x2a), (0xf2, 0xe2, 0x2a), (0x5a, 0xd0, 0x4a), (0x3a, 0x8a, 0xe8), (0x9a, 0x4a, 0xe0)]
    for y in range(32):
        for x in range(32):
            dx, dy = x - 15.5, y - 15.5
            # a flattened sweet wrapper: the middle and two crinkled bow-tie ends
            mid = abs(dx) < 6 and abs(dy) < 6 - abs(dx) * 0.1
            end = 6 <= abs(dx) < 14 and abs(dy) < 2 + (abs(dx) - 6) * 0.75 + (1 if (x + y) % 3 == 0 else 0)
            if not (mid or end):
                continue
            c = rb[int((x - y + 64) / 3.5) % len(rb)]
            if end and (x % 3 == 0):
                c = mix(c, WHITE, 0.35)                   # crinkles catching the light
            if mid and (dx + dy) < -6:
                c = mix(c, WHITE, 0.4)
            if abs(dx) in (5.5, 6.5) and end:
                c = mix(c, OUT, 0.5)                      # the twist
            px[x, y] = jit(c, 8) + (255,)
    return outline(im)


def needle_icon():
    im = icon()
    px = im.load()
    pts = []
    # a syringe needle: the hub at the bottom left, the shaft going up-right then bent over
    for i in range(16):
        pts.append((8 + i * 0.7, 24 - i * 0.7))
    bx, by = pts[-1]
    for i in range(1, 9):
        a = i / 8 * 1.9
        pts.append((bx + math.sin(a) * 4, by - math.cos(a) * 1 - i * 0.55 + (i / 8) ** 2 * 4))
    for k, (x, y) in enumerate(pts):
        c = (0xd8, 0xe0, 0xea) if k % 3 else (0xf8, 0xfc, 0xff)
        px[int(x), int(y)] = c + (255,)
        px[int(x) + 1, int(y)] = (0x8a, 0x94, 0xa4, 255)
    for y in range(22, 29):
        for x in range(3, 11):
            if abs((x - 6.5) + (y - 25.5)) < 2.5 and abs((x - 6.5) - (y - 25.5)) < 4.5:
                px[x, y] = (jit(CYAN, 6) if (x + y) % 2 else CYAN_L) + (255,)   # the hub
    px[int(pts[-1][0]), int(pts[-1][1]) + 1] = BLOOD + (255,)
    return outline(im)


def coat_icon():
    im = icon()
    px = im.load()
    for y in range(4, 29):
        for x in range(32):
            dx = abs(x - 15.5)
            body = dx < 7 + (y - 4) * 0.12
            sleeve = 7 <= dx < 13 and y < 18 - (dx - 7) * 0.2 and y > 5 + (dx - 7) * 0.7
            if not (body or sleeve):
                continue
            c = cloth(COAT, COAT_L, COAT_D, x, y - 4, 32, 25)
            if sleeve:
                if x < 16 and y < 10:
                    c = CYAN
                if x > 16 and 12 < y < 15 and (x + y) % 4 == 0:
                    c = BLOOD
            else:
                if y >= 24:
                    c = OUT if y == 24 else (HEM_L if y == 25 else (OUT if x % 5 == 2 and y == 26 else HEM))
                elif y < 8 and dx < 4 - (y - 4) * 0.6:
                    c = WHITE
                elif 5 <= y < 14 and dx < 1.2:
                    c = RED
                elif 8 <= y < 24 and dx < 5:
                    c = OUT if dx > 4.2 else (VEST_L if y < 12 else VEST)
            px[x, y] = jit(c, 3) + (255,)
    return outline(im)


def trousers_icon():
    im = icon()
    px = im.load()
    for y in range(4, 30):
        for x in range(32):
            dx = abs(x - 15.5)
            waist = y < 9 and dx < 8
            legs = y >= 9 and 1.2 < dx < 8 - (y - 9) * 0.05
            if not (waist or legs):
                continue
            c = cloth(COAT, COAT_L, COAT_D, x, y - 4, 32, 26)
            if y == 6:
                c = mix(BAND, COAT_D, 0.4)
            if legs and 15 <= y <= 20:
                c = (ORANGE if x < 16 else MAGENTA) if y not in (15, 20) else (ORANGE_D if x < 16 else MAGENTA_D)
            if y >= 26:
                c = SHOE
            px[x, y] = jit(c, 3) + (255,)
    return outline(im)


# ---------------------------------------------------------------- the display pedestal

def pedestal():
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    for y in range(32):
        for x in range(32):
            # sea glass: deep blue with lighter ripples, a pale rim
            w = math.sin(x * 0.55 + math.sin(y * 0.4) * 2) * 0.5 + 0.5
            c = mix((0x1c, 0x3a, 0x7a), (0x4a, 0x9a, 0xd8), w * 0.6)
            if x in (0, 31) or y in (0, 31):
                c = (0xc8, 0xe8, 0xff)
            px[x, y] = jit(c, 5) + (255,)
    save(im, 'textures', 'block', 'dreaming_current_display.png')
    T = 'projectminecraft:block/dreaming_current_display'
    wjson({'parent': 'minecraft:block/block', 'textures': {'particle': T, 'all': T}, 'elements': [
        {'from': [2, 0, 2], 'to': [14, 2, 14], 'faces': {f: {'texture': '#all', 'uv': uv, **({'cullface': 'down'} if f == 'down' else {})}
                                                         for f, uv in (('down', [2, 2, 14, 14]), ('up', [2, 2, 14, 14]), ('north', [2, 14, 14, 16]),
                                                                       ('south', [2, 14, 14, 16]), ('west', [2, 14, 14, 16]), ('east', [2, 14, 14, 16]))}}]},
          'models', 'block', 'dreaming_current_display.json')
    wjson({'variants': {f'facing={d}': {'model': 'projectminecraft:block/dreaming_current_display', **({'y': r} if r else {})}
                        for d, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}},
          'blockstates', 'dreaming_current_display.json')


def tf(rot, tr, sc):
    return {'rotation': rot, 'translation': tr, 'scale': [sc] * 3}


GAUNTLET = 0.85     # item scale in third person
DEPTH = 3.0         # px of the hand inside the socket


def socket():
    """The third-person hold that seats the socket on the forearm. ItemInHandLayer puts the item origin at the hand end of the
    arm (arm space: x -1 is the arm's centre line, y 10 the end, z -2 its front) with item (a, b, c) -> arm (-a, -c, -b); the item
    transform makes a mesh point m land at t + s * (m - 8). So the canister's axis goes on the arm's centre line and its back
    face DEPTH px up the arm from the end."""
    k = json.load(open(os.path.join(HERE, 'blockbench', 'ecstasy_socket.json')))
    s = GAUNTLET
    ax, ay = k['axis']
    t = [-s * (ax - 8), -2 - s * (ay - 8), DEPTH - s * (k['rear'] - 8)]
    return tf([0, 0, 0], [round(v, 3) for v in t], s)


def models():
    for n in ('candy_wrapper', 'dream_bubble', 'bent_needle', 'ecstasy_gift', 'ecstasy_coat', 'ecstasy_trousers'):
        wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, 'models', 'item', n + '.json')
    # the weapon: his head as a cannon, muzzle along -z in the mesh; a 2D icon in the inventory
    wjson({'loader': 'neoforge:separate_transforms',
           'base': {'parent': 'projectminecraft:item/ecstasy_3d'},
           'perspectives': {'gui': {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/ecstasy'}}}},
          'models', 'item', 'ecstasy.json')
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:item/ecstasy'}, 'display': {
        # worn like a gauntlet (DreamingGearClient.POSE aims that arm), as in LobCorp's art: the hand inside the canister at the
        # back of his head, his head sticking straight out past the fist, snout first
        'thirdperson_righthand': socket(), 'thirdperson_lefthand': socket(),
        'firstperson_righthand': tf([0, 5, 0], [-1, 1, -1], 0.6), 'firstperson_lefthand': tf([0, -5, 0], [1, 1, -1], 0.6),
        'ground': tf([0, 0, 0], [0, 2, 0], 0.5), 'fixed': tf([0, 90, 0], [0, 0, 0], 0.8), 'head': tf([0, 180, 0], [0, 6, 0], 1.0),
        'gui': tf([20, 120, 0], [0, 0, 0], 0.6)}}, 'models', 'item', 'ecstasy_3d.json')
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:block/dreaming_current_display'}, 'display': {
        'gui': tf([25, 200, 0], [0, -2, 0], 0.6), 'ground': tf([0, 0, 0], [0, 3, 0], 0.4), 'fixed': tf([0, 0, 0], [0, 0, 0], 0.6),
        'thirdperson_righthand': tf([75, 45, 0], [0, 2.5, 0], 0.375), 'firstperson_righthand': tf([0, 45, 0], [0, 0, 0], 0.4),
        'firstperson_lefthand': tf([0, 225, 0], [0, 0, 0], 0.4)}}, 'models', 'item', 'dreaming_current_display.json')


def weapon_icon():
    """The inventory icon, from the mesh preview gen_ecstasy_weapon.py renders (side view, muzzle up-right)."""
    src = os.path.join(HERE, '..', 'run-tour', 'gifs', 'ecstasy_weapon_icon_src.png')
    if not os.path.exists(src):
        print('no', src, '(run gen_ecstasy_weapon.py first); icon skipped')
        return
    im = Image.open(src).convert('RGBA')
    bb = im.getbbox()
    im = im.crop(bb)
    s = 30 / max(im.size)
    im = im.resize((max(1, round(im.size[0] * s)), max(1, round(im.size[1] * s))), Image.LANCZOS)
    out = icon()
    out.paste(im, ((32 - im.size[0]) // 2, (32 - im.size[1]) // 2), im)
    px = out.load()
    for y in range(32):
        for x in range(32):
            r, g, b, a = px[x, y]
            px[x, y] = (r, g, b, 255 if a > 110 else 0)
    save(outline(out), 'textures', 'item', 'ecstasy.png')


def recipes():
    E = ('extraction',)
    common = {'abno': 'dreaming', 'beaten': False, 'color': 'B070F0'}
    wjson({**common, 'order': 0, 'result': 'projectminecraft:ecstasy', 'observation': 4, 'pe': 350,
           'inputs': [{'item': 'projectminecraft:bent_needle', 'count': 4}, {'item': 'projectminecraft:dream_bubble', 'count': 2},
                      {'item': 'projectminecraft:candy_wrapper', 'count': 3}]}, *E, 'ecstasy.json', base=D)
    wjson({**common, 'order': 1, 'result': 'projectminecraft:ecstasy_coat', 'observation': 3, 'pe': 250,
           'inputs': [{'item': 'projectminecraft:candy_wrapper', 'count': 6}, {'item': 'projectminecraft:dream_bubble', 'count': 1}]}, *E, 'ecstasy_coat.json', base=D)
    wjson({**common, 'order': 2, 'result': 'projectminecraft:ecstasy_trousers', 'observation': 3, 'pe': 200,
           'inputs': [{'item': 'projectminecraft:candy_wrapper', 'count': 5}, {'item': 'projectminecraft:bent_needle', 'count': 1}]}, *E, 'ecstasy_trousers.json', base=D)
    wjson({**common, 'order': 3, 'result': 'projectminecraft:dreaming_current_display', 'observation': 1, 'pe': 40,
           'inputs': [{'item': 'projectminecraft:dream_bubble', 'count': 1}]}, *E, 'dreaming_current_display.json', base=D)


def lang():
    p = os.path.join(A, 'lang', 'en_us.json')
    with open(p, encoding='utf8') as f:
        L = json.load(f)
    L.update({
        'item.projectminecraft.candy_wrapper': 'Candy Wrapper',
        'item.projectminecraft.dream_bubble': 'Dream Bubble',
        'item.projectminecraft.bent_needle': 'Bent Needle',
        'item.projectminecraft.ecstasy': 'Ecstasy',
        'item.projectminecraft.ecstasy_coat': 'Ecstasy (Suit)',
        'item.projectminecraft.ecstasy_trousers': 'Ecstasy (Trousers)',
        'item.projectminecraft.ecstasy_gift': 'Ecstasy (Gift)',
        'block.projectminecraft.dreaming_current_display': 'The Dreaming Current (Display)',
        'effect.projectminecraft.candy': 'Candy',
        'effect.projectminecraft.seeing_the_ocean': 'Seeing the Ocean',
        'block.projectminecraft.rainbow_sea': 'Rainbow Sea',
    })
    with open(p, 'w', encoding='utf8') as f:
        json.dump(L, f, indent=2, ensure_ascii=False)
        f.write('\n')


def effects_and_sea():
    """The Candy and Seeing the Ocean effect icons (18x18), and Rainbow Sea (his breach pool's look, reused)."""
    im = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    px = im.load()
    for y in range(18):
        for x in range(18):
            dx, dy = x - 8.5, y - 8.5
            mid = dx * dx / 20 + dy * dy / 12 < 1
            end = 5 <= abs(dx) < 9 and abs(dy) < 1 + (abs(dx) - 5) * 0.8
            if mid:
                px[x, y] = (mix((0xff, 0x9a, 0xd8), (0xc0, 0x30, 0x90), (dx + dy + 8) / 16) if (x + y) % 5 else (255, 255, 255)) + (255,)
            elif end:
                px[x, y] = (0xf2, 0x70, 0xc8, 255)
    save(im, 'textures', 'mob_effect', 'candy.png')
    im = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    px = im.load()
    for y in range(18):
        for x in range(18):
            dx, dy = (x - 8.5) / 8, (y - 8.5) / 8
            if dx * dx + dy * dy > 1:
                continue
            wave = 0.1 + 0.15 * math.sin(dx * 6)
            c = mix((0x50, 0xb8, 0xf0), (0x10, 0x30, 0x90), max(0, dy - wave) * 1.5) if dy > wave else iris(0.15 + dy * 0.4 + dx * 0.2)
            px[x, y] = c + (255,)
    save(outline_n(im), 'textures', 'mob_effect', 'seeing_the_ocean.png')
    wjson({'variants': {'': {'model': 'projectminecraft:block/dream_pool'}}}, 'blockstates', 'rainbow_sea.json')


def outline_n(im):
    w, h = im.size
    px = im.load()
    pts = [(x, y) for y in range(h) for x in range(w) if px[x, y][3] == 0 and any(
        0 <= x + dx < w and 0 <= y + dy < h and px[x + dx, y + dy][3] > 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    for x, y in pts:
        px[x, y] = OUT + (255,)
    return im


if __name__ == '__main__':
    effects_and_sea()
    armour()
    bubble_tex()
    for n, fn in (('candy_wrapper', wrapper_icon), ('dream_bubble', dream_bubble_icon), ('bent_needle', needle_icon),
                  ('ecstasy_gift', gift_icon), ('ecstasy_coat', coat_icon), ('ecstasy_trousers', trousers_icon)):
        save(fn(), 'textures', 'item', n + '.png')
    weapon_icon()
    pedestal()
    models()
    recipes()
    lang()
    print('gear written')
