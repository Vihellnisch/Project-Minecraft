"""
The records room's desk: the facility PC (a beige L Corp workstation: tower, keyboard, a big CRT on a stand) and the
Enkephalin tap (a metal cabinet with a drip tray, a glass tube of PE, a brass spout and a red valve), and Bottled
Enkephalin's icon. Painted at 2x (2 px per model unit); each block's faces are packed into one 128 px sheet and the
models' uvs point into it. The PC's screen and the tap's PE glow (neoforge_data light).

Writes textures/block/facility_pc.png, enkephalin_tap.png, textures/item/bottled_enkephalin.png, the two block models,
blockstates and item models.

Run: python tools/gen_facility_pc.py
"""
import json
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
PX = 2
SHEET = 128


def h2(x, y, s=1):
    v = (x * 73856093 ^ y * 19349663 ^ s * 83492791) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return (v & 0xFFFF) / 65535.0


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + ((c[3],) if len(c) > 3 else (255,))


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


def rgba(c):
    return c if len(c) == 4 else c + (255,)


# ------------------------------------------------------------------ painters (each returns a w x h image)

BEIGE = (214, 203, 166, 255)
BEIGE_L = (238, 230, 200, 255)
BEIGE_D = (166, 154, 118, 255)
SEAM = (118, 108, 80, 255)


def panel(w, h, base=BEIGE, s=1, bevel=True, grain=0.05):
    im = Image.new('RGBA', (w, h))
    p = im.load()
    for y in range(h):
        for x in range(w):
            n = 1 + (h2(x, y, s) - 0.5) * grain + (h2(x // 3, y // 3, s + 7) - 0.5) * grain * 0.6
            p[x, y] = shade(base, n)
    if bevel and w > 2 and h > 2:
        for x in range(w):
            p[x, 0] = shade(base, 1.12)
            p[x, h - 1] = shade(base, 0.72)
        for y in range(h):
            p[0, y] = shade(base, 1.08)
            p[w - 1, y] = shade(base, 0.78)
    return im


def rect(im, x0, y0, x1, y1, c):
    d = ImageDraw.Draw(im)
    d.rectangle([x0, y0, x1, y1], fill=rgba(c))


def inset(im, x0, y0, x1, y1, fill, light=BEIGE_L, dark=SEAM):
    rect(im, x0, y0, x1, y1, fill)
    d = ImageDraw.Draw(im)
    d.line([x0, y0, x1, y0], fill=dark)
    d.line([x0, y0, x0, y1], fill=dark)
    d.line([x0, y1 + 1, x1 + 1, y1 + 1], fill=light)
    d.line([x1 + 1, y0, x1 + 1, y1 + 1], fill=light)


def vents(im, x0, y0, x1, y1, step=2, c=SEAM):
    d = ImageDraw.Draw(im)
    for y in range(y0, y1 + 1, step):
        d.line([x0, y, x1, y], fill=c)


def monitor_front(w, h):
    im = panel(w, h, BEIGE, 3)
    # the recess the glass sits in (2 units = 4 px of bezel), rounded corners
    inset(im, 3, 3, w - 5, h - 9, (40, 44, 36))
    for (cx, cy) in [(3, 3), (w - 4, 3), (3, h - 8), (w - 4, h - 8)]:
        im.putpixel((cx, cy), BEIGE_D)
    # the chin: badge, brand stripe, power button and its LED
    rect(im, 4, h - 6, 11, h - 3, (150, 40, 34))
    rect(im, 5, h - 5, 10, h - 4, (210, 190, 120))
    d = ImageDraw.Draw(im)
    d.line([14, h - 4, 26, h - 4], fill=BEIGE_D)
    inset(im, w - 9, h - 6, w - 6, h - 3, BEIGE_D)
    im.putpixel((w - 12, h - 5), (60, 255, 110, 255))
    im.putpixel((w - 12, h - 4), (40, 170, 80, 255))
    return im


def screen(w, h):
    im = Image.new('RGBA', (w, h))
    p = im.load()
    r = random.Random(77)
    for y in range(h):
        for x in range(w):
            dx, dy = (x - w / 2) / (w / 2), (y - h / 2) / (h / 2)
            v = 1 - 0.45 * (dx * dx + dy * dy)
            base = (10, 34, 18)
            p[x, y] = shade(base + (255,), v * (0.85 if y % 2 else 1.0))
    # a header bar, then lines of phosphor text and a gauge
    for x in range(2, w - 2):
        p[x, 2] = (80, 220, 120, 255)
        p[x, 3] = (40, 120, 64, 255)
    y = 6
    while y < h - 6:
        n = r.randint(6, w - 8)
        x = 3
        while x < 3 + n:
            word = r.randint(2, 6)
            for k in range(word):
                if x + k < w - 3 and h2(x + k, y, 9) > 0.18:
                    p[x + k, y] = (124, 255, 154, 255) if r.random() > 0.15 else (255, 200, 87, 255)
            x += word + 1
        y += 3
    for x in range(3, w - 3):
        p[x, h - 4] = (40, 90, 60, 255)
        if x < w * 0.62:
            p[x, h - 4] = (127, 232, 200, 255)
    p[w - 6, h - 9] = (124, 255, 154, 255)
    p[w - 6, h - 8] = (124, 255, 154, 255)
    return im


def monitor_side(w, h):
    im = panel(w, h, BEIGE, 5)
    vents(im, w - 8, 6, w - 3, h - 8, 2, BEIGE_D)
    return im


def monitor_top(w, h):
    im = panel(w, h, BEIGE, 6)
    for x in range(8, w - 8, 3):
        ImageDraw.Draw(im).line([x, h - 8, x, h - 3], fill=BEIGE_D)
    return im


def tube(w, h):
    im = panel(w, h, shade(BEIGE, 0.92), 8)
    vents(im, 4, 4, w - 5, h // 2, 2, BEIGE_D)
    rect(im, w // 2 - 5, h - 9, w // 2 + 5, h - 4, (232, 226, 214))
    ImageDraw.Draw(im).line([w // 2 - 4, h - 7, w // 2 + 3, h - 7], fill=(120, 120, 120))
    return im


def tower_front(w, h):
    im = panel(w, h, BEIGE, 11)
    # two drive bays and a floppy slot, LEDs and the power button, a grille
    inset(im, 2, 2, w // 2 + 3, 5, (196, 186, 150))
    ImageDraw.Draw(im).line([4, 4, w // 2, 4], fill=SEAM)
    inset(im, 2, 8, w // 2 + 3, 11, (196, 186, 150))
    rect(im, 5, 9, 12, 9, (30, 30, 26))
    rect(im, w // 2 - 2, 10, w // 2, 10, (180, 70, 50))
    inset(im, w - 9, 2, w - 4, 7, BEIGE_D)
    im.putpixel((w - 7, 9), (60, 255, 110, 255))
    im.putpixel((w - 5, 9), (255, 190, 60, 255))
    vents(im, w - 11, 12, w - 3, h - 3, 2, BEIGE_D)
    rect(im, 2, h - 4, 9, h - 3, (150, 40, 34))
    return im


def screws(im):
    for (x, y) in [(2, 2), (im.width - 3, 2), (2, im.height - 3), (im.width - 3, im.height - 3)]:
        im.putpixel((x, y), (140, 132, 104, 255))
    return im


def tower_side(w, h):
    return screws(panel(w, h, shade(BEIGE, 0.96), 12))


def keyboard_top(w, h):
    im = panel(w, h, (150, 142, 112, 255), 13, bevel=False)
    p = im.load()
    for y in range(1, h - 1, 2):
        for x in range(1, w - 1, 2):
            c = (226, 220, 196, 255) if (x + y) % 7 else (196, 186, 150, 255)
            if y == h - 3 and 6 <= x <= w - 8:
                c = (226, 220, 196, 255)
            p[x, y] = c
    for x in range(w - 6, w - 1, 2):
        p[x, 1] = (200, 120, 90, 255)
    return im


def plain(c, s=20, grain=0.06):
    return lambda w, h: panel(w, h, c, s, grain=grain)


# ---- the tap

STEEL = (124, 134, 136, 255)
STEEL_D = (84, 92, 94, 255)
BRASS = (196, 156, 72, 255)


def cab_front(w, h):
    im = panel(w, h, STEEL, 31)
    # a hazard band along the top, the PE label, the hatch below
    for y in range(1, 5):
        for x in range(1, w - 1):
            im.putpixel((x, y), (232, 184, 40, 255) if ((x + y) // 3) % 2 else (40, 36, 30, 255))
    inset(im, w // 2 - 7, 6, w // 2 + 6, 10, (24, 60, 52), light=shade(STEEL, 1.2), dark=STEEL_D)
    d = ImageDraw.Draw(im)
    for x in range(w // 2 - 5, w // 2 + 5):
        if x % 3 != 1:
            d.point((x, 8), fill=(127, 232, 200))
    inset(im, 3, 12, w - 5, h - 4, shade(STEEL, 0.92), light=shade(STEEL, 1.2), dark=STEEL_D)
    rect(im, w - 8, (12 + h - 4) // 2 - 1, w - 7, (12 + h - 4) // 2 + 1, BRASS)
    vents(im, 6, 15, w - 12, h - 7, 2, STEEL_D)
    return im


def cab_side(w, h):
    im = panel(w, h, STEEL, 32)
    for y in range(1, 5):
        for x in range(1, w - 1):
            im.putpixel((x, y), (232, 184, 40, 255) if ((x + y) // 3) % 2 else (40, 36, 30, 255))
    return screws(im)


def grate(w, h):
    im = panel(w, h, STEEL_D, 33, bevel=True)
    for y in range(2, h - 2, 2):
        for x in range(2, w - 2):
            im.putpixel((x, y), (40, 44, 44, 255))
    im.putpixel((w // 2, h // 2), (127, 232, 200, 255))
    return im


def column(w, h):
    im = panel(w, h, STEEL, 34)
    d = ImageDraw.Draw(im)
    for y in (4, h - 6):
        d.line([0, y, w, y], fill=STEEL_D)
    return im


def glass(w, h):
    im = Image.new('RGBA', (w, h), (190, 240, 235, 70))
    for y in range(h):
        im.putpixel((1, y), (240, 255, 255, 150))
        if w > 4:
            im.putpixel((2, y), (220, 255, 250, 100))
        im.putpixel((w - 1, y), (120, 170, 170, 110))
    for x in range(w):
        im.putpixel((x, 0), (150, 200, 200, 160))
        im.putpixel((x, h - 1), (150, 200, 200, 160))
    return im


def fluid(w, h):
    im = Image.new('RGBA', (w, h))
    for y in range(h):
        for x in range(w):
            t = y / max(1, h - 1)
            c = mix((150, 255, 225, 255), (40, 170, 150, 255), t)
            if h2(x, y, 41) > 0.93:
                c = (230, 255, 248, 255)
            im.putpixel((x, y), c)
    return im


def valve(w, h):
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.ellipse([0, 0, w - 1, h - 1], outline=(170, 34, 30, 255), width=2)
    d.line([w // 2, 1, w // 2, h - 2], fill=(200, 50, 42, 255))
    d.line([1, h // 2, w - 2, h // 2], fill=(200, 50, 42, 255))
    rect(im, w // 2 - 1, h // 2 - 1, w // 2, h // 2, BRASS)
    return im


# ------------------------------------------------------------------ the sheet and the model

class Sheet:
    def __init__(self):
        self.im = Image.new('RGBA', (SHEET, SHEET), (0, 0, 0, 0))
        self.x = self.y = self.row = 0
        self.cache = {}

    def put(self, key, w, h, paint):
        if (key, w, h) in self.cache:
            return self.cache[(key, w, h)]
        if self.x + w > SHEET:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        assert self.y + h <= SHEET, 'sheet full'
        self.im.paste(paint(w, h), (self.x, self.y))
        uv = [self.x * 16 / SHEET, self.y * 16 / SHEET, (self.x + w) * 16 / SHEET, (self.y + h) * 16 / SHEET]
        self.x += w
        self.row = max(self.row, h)
        self.cache[(key, w, h)] = uv
        return uv


def px(units):
    return max(1, int(round(units * PX)))


def element(sheet, frm, to, faces, light=False):
    sx, sy, sz = (to[i] - frm[i] for i in range(3))
    dims = {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy), 'up': (sx, sz), 'down': (sx, sz)}
    out = {}
    for face, spec in faces.items():
        key, paint = spec
        w, h = dims[face]
        out[face] = {'texture': '#t', 'uv': [round(v, 4) for v in sheet.put(key, px(w), px(h), paint)]}
    e = {'from': frm, 'to': to, 'faces': out}
    if light:
        e['neoforge_data'] = {'block_light': 15, 'sky_light': 15}
    return e


SIDES = ('north', 'south', 'east', 'west', 'up', 'down')


def all_faces(key, paint, skip=()):
    return {f: (key, paint) for f in SIDES if f not in skip}


def write_block(name, sheet, elements, render, display):
    sheet.im.save(os.path.join(ROOT, 'textures', 'block', name + '.png'))
    model = {'render_type': render, 'textures': {'t': 'projectminecraft:block/' + name, 'particle': 'projectminecraft:block/' + name},
             'display': display, 'elements': elements}
    json.dump(model, open(os.path.join(ROOT, 'models', 'block', name + '.json'), 'w'), indent=1)
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    json.dump({'variants': {'facing=' + f: ({'model': 'projectminecraft:block/' + name, 'y': r} if r else {'model': 'projectminecraft:block/' + name})
                            for f, r in rot.items()}}, open(os.path.join(ROOT, 'blockstates', name + '.json'), 'w'), indent=2)
    json.dump({'parent': 'projectminecraft:block/' + name}, open(os.path.join(ROOT, 'models', 'item', name + '.json'), 'w'), indent=2)


DISPLAY = {
    'gui': {'rotation': [30, 225, 0], 'translation': [0, -1.5, 0], 'scale': [0.42, 0.42, 0.42]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.2, 0.2, 0.2]},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, -1, 0], 'scale': [0.4, 0.4, 0.4]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 1.5, 1], 'scale': [0.25, 0.25, 0.25]},
    'firstperson_righthand': {'rotation': [0, 135, 0], 'translation': [0, 0, 0], 'scale': [0.3, 0.3, 0.3]},
    'firstperson_lefthand': {'rotation': [0, 135, 0], 'translation': [0, 0, 0], 'scale': [0.3, 0.3, 0.3]},
}


def pc():
    s = Sheet()
    els = []
    case_side = ('case', tower_side)
    # the monitor: its casing, the glass in front (lit), the tube bulging out behind, the stand
    els.append(element(s, [-4, 10, 5], [20, 28, 15], {
        'north': ('mfront', monitor_front), 'south': ('mside', monitor_side), 'east': ('mside', monitor_side), 'west': ('mside', monitor_side),
        'up': ('mtop', monitor_top), 'down': ('mtop', monitor_top)}))
    els.append(element(s, [-2, 13, 4.9], [18, 27, 5], {'north': ('screen', screen)}, light=True))
    els.append(element(s, [-1, 12, 15], [17, 26, 21], all_faces('tube', tube, skip=('north',))))
    els.append(element(s, [5, 9, 7], [11, 10, 13], all_faces('stand', plain(BEIGE_D, 21))))
    # the keyboard, on a little lip in front of the stand
    els.append(element(s, [2, 9, 1], [14, 10, 5], {'up': ('kb', keyboard_top), 'north': ('kbs', plain(shade(BEIGE, 0.85), 22)),
                                                   'east': ('kbs', plain(shade(BEIGE, 0.85), 22)), 'west': ('kbs', plain(shade(BEIGE, 0.85), 22)),
                                                   'south': ('kbs', plain(shade(BEIGE, 0.85), 22))}))
    # the tower desk underneath
    els.append(element(s, [0, 0, 0], [16, 9, 16], {'north': ('tfront', tower_front), 'south': case_side, 'east': case_side, 'west': case_side,
                                                   'up': ('ttop', plain(shade(BEIGE, 0.97), 23)), 'down': ('tbottom', plain(BEIGE_D, 24))}))
    write_block('facility_pc', s, els, 'minecraft:cutout', DISPLAY)


def tap():
    s = Sheet()
    els = []
    els.append(element(s, [1, 0, 2], [15, 12, 16], {'north': ('cf', cab_front), 'south': ('cs', cab_side), 'east': ('cs', cab_side), 'west': ('cs', cab_side),
                                                    'up': ('ctop', plain(STEEL, 35)), 'down': ('ctop', plain(STEEL, 35))}))
    els.append(element(s, [3.5, 12, 0.5], [12.5, 13, 7], {'up': ('grate', grate), 'north': ('tray', plain(STEEL_D, 36)), 'east': ('tray', plain(STEEL_D, 36)),
                                                          'west': ('tray', plain(STEEL_D, 36)), 'down': ('tray', plain(STEEL_D, 36))}))
    els.append(element(s, [4, 12, 10], [12, 28, 15], all_faces('col', column, skip=('down',))))
    els.append(element(s, [6.5, 13.5, 6.5], [9.5, 25, 9.5], all_faces('fluid', fluid, skip=('down',)), light=True))
    els.append(element(s, [6, 13, 6], [10, 26, 10], all_faces('glass', glass, skip=('down',))))
    els.append(element(s, [7, 22, 3], [9, 24, 10], all_faces('brass', plain(BRASS, 37, 0.1))))
    els.append(element(s, [7.3, 19.5, 2.3], [8.7, 22, 3.7], all_faces('brass', plain(BRASS, 37, 0.1))))
    els.append(element(s, [7.6, 24, 5.6], [8.4, 25, 6.4], all_faces('brass', plain(BRASS, 37, 0.1))))
    els.append(element(s, [5, 25, 3], [11, 25.2, 9], {'up': ('valve', valve), 'down': ('valve', valve)}))
    write_block('enkephalin_tap', s, els, 'minecraft:translucent', DISPLAY)


def bottle():
    """The can from the reference: a cream can with grey rims, a red bottle-shaped band, a green window of PE with bubbles."""
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    p = im.load()
    INK = (34, 20, 18, 255)
    CREAM, CREAM_D = (252, 250, 166, 255), (226, 214, 132, 255)
    RED, RED_D, RED_L = (250, 56, 58, 255), (196, 34, 40, 255), (255, 112, 104, 255)
    RIM, RIM_D = (176, 168, 158, 255), (120, 112, 104, 255)
    GREEN, GREEN_D, GREEN_L = (34, 250, 172, 255), (18, 196, 136, 255), (118, 255, 204, 255)
    WIN = (70, 20, 16, 255)
    x0, x1, y0, y1 = 9, 22, 1, 30          # the can's outline box
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            # rounded corners
            if (x in (x0, x1)) and (y in (y0, y1)):
                continue
            edge = x in (x0, x1) or y in (y0, y1) or ((x in (x0 + 1, x1 - 1)) and (y in (y0, y1)))
            if edge:
                p[x, y] = INK
                continue
            if y <= y0 + 1 or y >= y1 - 1:                       # the rims
                p[x, y] = RIM if y == y0 + 1 else RIM_D
                if x == x1 - 1:
                    p[x, y] = RIM_D
                continue
            # the red band: a neck at each end, flaring out to the can's full width in the middle
            d = min(y - (y0 + 2), (y1 - 2) - y)                   # rows from the nearer rim
            half = 2.5 if d <= 3 else 2.5 + (d - 3) * 1.5 if d <= 6 else 7
            cx = (x0 + x1) / 2
            red = abs(x + 0.5 - (cx + 0.5)) <= half
            if red:
                c = RED
                if x == x1 - 1 or (abs(x + 0.5 - (cx + 0.5)) > half - 1 and x > cx):
                    c = RED_D
                if x == x0 + 1 or (abs(x + 0.5 - (cx + 0.5)) > half - 1 and x < cx):
                    c = RED_L if d > 4 else RED
                p[x, y] = c
            else:
                p[x, y] = CREAM_D if x > cx else CREAM
            # the neck's outline where it meets the cream
            if not red and abs(x + 0.5 - (cx + 0.5)) <= half + 1:
                p[x, y] = mix(p[x, y], INK, 0.55)
    # the window: dark frame, green PE, a darker right side, bubble rings
    wx0, wx1, wy0, wy1 = 12, 19, 9, 23
    for y in range(wy0, wy1 + 1):
        for x in range(wx0, wx1 + 1):
            if (x in (wx0, wx1)) and (y in (wy0, wy1)):
                continue
            if x in (wx0, wx1) or y in (wy0, wy1):
                p[x, y] = WIN
            else:
                p[x, y] = GREEN_D if x == wx1 - 1 else GREEN
    for (bx, by) in [(15, 10), (13, 16)]:
        for (dx, dy) in [(1, 0), (2, 0), (0, 1), (3, 1), (0, 2), (3, 2), (1, 3), (2, 3)]:
            if wx0 < bx + dx < wx1 and wy0 < by + dy < wy1:
                p[bx + dx, by + dy] = GREEN_L
    for (bx, by) in [(17, 20), (17, 21), (13, 12)]:
        p[bx, by] = GREEN_L
    im.save(os.path.join(ROOT, 'textures', 'item', 'bottled_enkephalin.png'))
    # the effect's icon: the vial on an 36 px sheet (18 px at 2x)
    icon = Image.new('RGBA', (36, 36), (0, 0, 0, 0))
    icon.paste(im, (2, 2))
    os.makedirs(os.path.join(ROOT, 'textures', 'mob_effect'), exist_ok=True)
    icon.save(os.path.join(ROOT, 'textures', 'mob_effect', 'enkephalin_high.png'))
    json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/bottled_enkephalin'}},
              open(os.path.join(ROOT, 'models', 'item', 'bottled_enkephalin.json'), 'w'), indent=2)


pc()
tap()
bottle()
print('ok')
