"""Identity items (1.4), painted here at 32 x 32 (two pixels a unit, the art bar):

  bus_card              Limbus Company's bus card: a dark crimson card, gilt edge, the LCB clock-face crest, the bus in gold
  lcb_pda               the LCB-PDA: a black handheld with a brass clockwork rim, a teal screen with a grid and an ID slot
  wild_hunt_card        an Identity Card: a tall card with a cracked-mirror face, the Wild Hunt's coffin and greatsword on it
  wild_hunt_greatsword  the GUI icon of the Wild Hunt's greatsword (the 3D mesh is drawn everywhere else)

Also writes their item model JSON. Run from the project folder: python tools/gen_identity_items.py
"""
import json
import math
import os

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
N = 32
RNG = np.random.default_rng(1072)


def hexc(h, a=255):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)


def shade(c, d):
    return tuple(int(max(0, min(255, v + d))) for v in c[:3]) + (c[3],)


class Icon:
    def __init__(self):
        self.px = np.zeros((N, N, 4), np.uint8)

    def put(self, x, y, c):
        if 0 <= x < N and 0 <= y < N:
            self.px[y, x] = c

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, c)

    def line(self, x0, y0, x1, y1, c, w=1):
        n = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
        for i in range(n + 1):
            t = i / n
            x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t
            for dx in range(w):
                for dy in range(w):
                    self.put(int(round(x)) + dx, int(round(y)) + dy, c)

    def outline(self, c):
        """A one-pixel dark outline round everything painted (as vanilla icons have)."""
        a = np.pad(self.px[:, :, 3] > 0, 1)
        out = np.zeros_like(a)
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            out |= np.roll(np.roll(a, dy, 0), dx, 1)
        out = (out & ~a)[1:-1, 1:-1]
        self.px[out] = c

    def save(self, name):
        path = os.path.join(A, 'textures', 'item', name + '.png')
        Image.fromarray(self.px, 'RGBA').save(path)
        return path


def grain(x, y, s=0):
    return int(((math.sin(x * 12.9898 + y * 78.233 + s) * 43758.5453) % 1) * 14 - 7)


def bus_card():
    ic = Icon()
    base, dark, gold, gold_d = hexc(0x6A1418), hexc(0x3A0A0E), hexc(0xD8A848), hexc(0x8A6420)
    # the card, landscape, rounded corners, a gilt edge
    for y in range(7, 26):
        for x in range(2, 30):
            if (x in (2, 29)) and (y in (7, 25)):
                continue
            edge = x in (2, 29) or y in (7, 25)
            inner = x in (3, 28) or y in (8, 24)
            c = gold if edge else gold_d if inner else shade(base, grain(x, y) - (y - 7))
            ic.put(x, y, c)
    # the crest: a clock face on the left, its hands at the LCB hour
    cx, cy = 9, 16
    for y in range(cy - 5, cy + 6):
        for x in range(cx - 5, cx + 6):
            d = math.hypot(x - cx, y - cy)
            if d <= 5.2:
                ic.put(x, y, gold if d > 4.2 else shade(dark, grain(x, y, 2)))
    for k in range(12):
        a = k / 12 * math.pi * 2
        ic.put(int(round(cx + math.sin(a) * 3.4)), int(round(cy - math.cos(a) * 3.4)), gold_d)
    ic.line(cx, cy, cx, cy - 3, gold)
    ic.line(cx, cy, cx + 2, cy + 1, gold)
    # the bus in gold on the right: a long body, windows, two wheels
    ic.rect(16, 13, 27, 18, gold)
    ic.rect(17, 12, 26, 12, gold_d)
    for x in range(17, 26, 3):
        ic.rect(x, 14, x + 1, 15, dark)
    for wx in (19, 25):
        ic.rect(wx - 1, 19, wx + 1, 20, dark)
        ic.put(wx, 19, gold_d)
    # "LCB" stamped small under it
    for i, x in enumerate((18, 21, 24)):
        ic.line(x, 22, x + 1, 22, gold_d)
    ic.outline(hexc(0x1A0606))
    return ic.save('bus_card')


def lcb_pda():
    ic = Icon()
    body, body_l, brass, brass_d, screen, screen_d, glow = hexc(0x1C1C22), hexc(0x34343E), hexc(0xC89640), hexc(0x7A5A22), hexc(0x2A9C94), hexc(0x14524E), hexc(0x9AF0E4)
    for y in range(3, 30):
        for x in range(7, 25):
            if (x in (7, 24)) and (y in (3, 29)):
                continue
            rim = x in (7, 24) or y in (3, 29)
            c = brass if rim and (x + y) % 4 else brass_d if rim else shade(body_l if x < 10 else body, grain(x, y, 4))
            ic.put(x, y, c)
    # the screen: a grid, an Identity's silhouette, a lit line scrolling
    for y in range(6, 20):
        for x in range(10, 22):
            c = screen if (x - 10) % 4 and (y - 6) % 4 else screen_d
            ic.put(x, y, shade(c, grain(x, y, 5) // 2))
    for y, (a, b) in enumerate([(15, 16), (14, 17), (14, 17), (15, 16), (13, 18), (12, 19), (12, 19), (13, 18), (13, 18)]):
        ic.rect(a, 9 + y, b, 9 + y, glow)
    ic.rect(10, 8, 21, 8, glow)
    # the card slot and two clockwork buttons
    ic.rect(11, 22, 20, 23, hexc(0x0A0A0C))
    ic.rect(11, 22, 20, 22, brass_d)
    for bx in (12, 19):
        ic.rect(bx - 1, 25, bx + 1, 27, brass)
        ic.put(bx, 26, brass_d)
    ic.put(16, 26, glow)
    ic.outline(hexc(0x08080A))
    return ic.save('lcb_pda')


def wild_hunt_card():
    ic = Icon()
    frame, frame_d, glass, glass_d, crack = hexc(0xC8A050), hexc(0x6E5226), hexc(0x34405A), hexc(0x1C2232), hexc(0xE4F2FF)
    coffin, coffin_l, blade, blade_l, thorn = hexc(0x4A2C1E), hexc(0x7A4A30), hexc(0xC07CC8), hexc(0xEAC8F0), hexc(0x9A1A22)
    for y in range(2, 30):
        for x in range(7, 25):
            if (x in (7, 24)) and (y in (2, 29)):
                continue
            edge = x in (7, 24) or y in (2, 29)
            inner = x in (8, 23) or y in (3, 28)
            c = frame if edge else frame_d if inner else shade(glass if (x + y) % 7 else glass_d, grain(x, y, 6) - (y - 2) // 3)
            ic.put(x, y, c)
    # the coffin standing, the greatsword across it
    for y in range(8, 25):
        hw = 2 + min(2, (y - 8) // 2) if y < 14 else 4 - (y - 14) // 5
        ic.rect(16 - hw, y, 15 + hw, y, coffin_l if y % 3 == 0 else coffin)
    ic.rect(15, 7, 16, 7, hexc(0x101012))
    ic.line(10, 24, 22, 8, blade, 2)
    ic.line(11, 24, 22, 9, blade_l)
    for t in (0.3, 0.5, 0.7):
        x, y = 10 + 12 * t, 24 - 16 * t
        ic.put(int(x) + 1, int(y) + 1, thorn)
        ic.put(int(x) - 1, int(y) - 1, thorn)
    ic.rect(9, 25, 11, 26, hexc(0x2A1A10))
    # the mirror's cracks over it all
    for a0 in (0.2, 1.4, 2.6, 3.9, 5.1):
        x, y, a = 19.0, 11.0, a0
        for s in range(9):
            a += (RNG.random() - 0.5) * 0.6
            x, y = x + math.cos(a) * 1.4, y + math.sin(a) * 1.4
            if 9 <= x <= 22 and 4 <= y <= 27:
                ic.put(int(x), int(y), crack)
    ic.outline(hexc(0x140E06))
    return ic.save('wild_hunt_card')


def greatsword_icon():
    ic = Icon()
    glass, glass_l, glass_d, thorn, thorn_d, grip, guard = hexc(0xB070C0), hexc(0xE8C4F0), hexc(0x6A3A80), hexc(0xA0202A), hexc(0x5A0E14), hexc(0x1A1418), hexc(0x3A2A30)
    # a broad jagged blade from the bottom-left up to the top-right
    for i in range(0, 23):
        cx, cy = 8 + i, 23 - i
        half = 2 if i < 20 else 1
        for o in range(-half, half + 1):
            x, y = cx + o, cy + o
            c = glass_l if o == -half else glass_d if o == half else shade(glass, grain(x, y, 7))
            if (i * 7 + o * 3) % 9 == 0:
                c = glass_l
            ic.put(x, y, c)
    # thorny branches wound round it
    for i in range(2, 22, 3):
        ic.put(8 + i - 2, 23 - i - 1, thorn)
        ic.put(8 + i + 2, 23 - i + 1, thorn_d)
        ic.put(8 + i + 3, 23 - i + 2, thorn)
    # the guard (thorns) and the black wrapped grip
    ic.line(4, 23, 10, 29, guard, 2)
    ic.put(3, 22, thorn)
    ic.put(11, 30, thorn)
    for k in range(5):
        ic.put(6 - k, 26 + k, grip)
        ic.put(5 - k, 26 + k, grip if k % 2 else shade(grip, 30))
    ic.put(1, 31, hexc(0x5A4A50))
    ic.outline(hexc(0x140A18))
    return ic.save('wild_hunt_greatsword')


def models():
    d = os.path.join(A, 'models', 'item')
    for name in ('bus_card', 'lcb_pda', 'wild_hunt_card'):
        with open(os.path.join(d, name + '.json'), 'w') as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "projectminecraft:item/" + name}}, f, indent=2)
    # the greatsword: its mesh drawn by IdentityRender.Greatsword in hand (first person) and on the ground, the icon in GUIs
    with open(os.path.join(d, 'wild_hunt_greatsword.json'), 'w') as f:
        json.dump({"loader": "neoforge:separate_transforms", "base": {"parent": "projectminecraft:item/wild_hunt_greatsword_3d"},
                   "perspectives": {"gui": {"parent": "minecraft:item/generated", "textures": {"layer0": "projectminecraft:item/wild_hunt_greatsword"}}}}, f, indent=2)
    with open(os.path.join(d, 'wild_hunt_greatsword_3d.json'), 'w') as f:
        json.dump({"parent": "minecraft:builtin/entity", "textures": {"particle": "projectminecraft:item/wild_hunt_greatsword"},
                   "display": {
                       "firstperson_righthand": {"rotation": [-20, -80, 0], "translation": [1.0, -2.0, -3.0], "scale": [0.55, 0.55, 0.55]},
                       "firstperson_lefthand": {"rotation": [-20, 100, 0], "translation": [1.0, -2.0, -3.0], "scale": [0.55, 0.55, 0.55]},
                       "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]},
                       "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]},
                       "ground": {"rotation": [0, 0, 45], "translation": [0, 2, 0], "scale": [0.35, 0.35, 0.35]},
                       "fixed": {"rotation": [0, 0, 45], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]}}}, f, indent=2)


def main():
    paths = [bus_card(), lcb_pda(), wild_hunt_card(), greatsword_icon()]
    models()
    # a preview sheet, 8x up
    sheet = Image.new('RGBA', (len(paths) * N * 8 + (len(paths) - 1) * 8, N * 8), (60, 60, 70, 255))
    for i, p in enumerate(paths):
        im = Image.open(p).resize((N * 8, N * 8), Image.NEAREST)
        sheet.alpha_composite(im, (i * (N * 8 + 8), 0))
    out = os.path.join(HERE, '..', 'run-tour', 'gifs', 'identity_items_preview.png')
    sheet.save(out)
    print('wrote', len(paths), 'icons; preview', out)


if __name__ == '__main__':
    main()
