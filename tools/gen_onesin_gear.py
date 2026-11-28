"""Penitence (One Sin's E.G.O) art and data, after LobCorp's suit atlas (_ref/onesin/lobcorp/ego, reference only, all painted
here). The suit uses Ecstasy's raised-plate armour model (DreamingGearClient) with its own textures, part for part:
  the chest plate (maroon, riveted), the hem plate (maroon), the collar (white, the red badge), the tie (grey on the white
  shirt), the coat's black bands; the right arm's maroon shoulder cap and white glove cuff; the left arm's maroon strap and
  buckle over the wrist; the knee pads (maroon), their straps, the black shoes.
Also: 32x32 icons (Spoken Sin, Thorn of the Crown, the mace, the crown, the coat, the trousers), the display pedestal, item
and block JSON, lang, the Extraction recipes. Run: python tools/gen_onesin_gear.py"""
import json
import math
import os

from PIL import Image

import gen_dreaming_gear as DG
from gen_dreaming_gear import Sheet, box_faces, paint_face, plate, mix, jit, save, wjson, outline, icon, OUT

HERE = os.path.dirname(os.path.abspath(__file__))
A, D = DG.A, DG.D

GREY, GREY_L, GREY_D = (0xB2, 0xB0, 0xB4), (0xD0, 0xCE, 0xD2), (0x82, 0x80, 0x88)
DARKGREY = (0x5A, 0x58, 0x60)
BAND = (0x1A, 0x1A, 0x20)
MAROON, MAROON_L, MAROON_D = (0x74, 0x22, 0x26), (0x9A, 0x3A, 0x3C), (0x46, 0x12, 0x16)
NAVY, NAVY_L, NAVY_D = (0x24, 0x2A, 0x44), (0x36, 0x40, 0x62), (0x14, 0x18, 0x2A)
WHITE, RED = (0xF2, 0xF0, 0xEE), (0xD8, 0x20, 0x24)
SHOE, SHOE_L = (0x16, 0x16, 0x1A), (0x34, 0x34, 0x3C)


def cloth(base, light, dark, fx, fy, W, H):
    return DG.cloth(base, light, dark, fx, fy, W, H)


def torso(name, fx, fy, W, H):
    hem0 = H - 7
    if name in ('top', 'bottom'):
        return cloth(GREY, GREY_L, GREY_D, fx, fy + 4, W, H + 8)
    if fy >= hem0:
        return jit(mix(MAROON, MAROON_D, (fy - hem0) / 7), 4)
    if fy in (8, 9, 15, 16) and name != 'front':
        return BAND if fy in (9, 16) else mix(BAND, GREY_D, 0.5)
    c = cloth(GREY, GREY_L, GREY_D, fx, fy, W, hem0)
    if fy < 3 and name in ('left', 'right', 'back'):
        return jit(mix(DARKGREY, GREY_D, 0.4), 3)        # the dark shoulders
    if name == 'front':
        dx = abs(fx - (W / 2 - 0.5))
        if fy <= 7 and dx <= 3.5 - fy * 0.35:
            return mix(GREY_D, DARKGREY, 0.5) if dx < 0.6 and fy > 1 else WHITE   # the shirt, a grey tie line
        if fy < 3:
            return jit(mix(DARKGREY, GREY_D, 0.4), 3)
        if fy in (8, 9, 15, 16):
            return BAND if fy in (9, 16) else mix(BAND, GREY_D, 0.5)
    return c


def sleeve(name, side, fx, fy, W, H):
    if name == 'top':
        return cloth(MAROON, MAROON_L, MAROON_D, fx, 0, W, H) if side == 'r' else cloth(NAVY, NAVY_L, NAVY_D, fx, 0, W, H)
    if name == 'bottom':
        return WHITE
    if fy >= H - 6:                                       # the white glove
        if fy == H - 6:
            return mix(WHITE, OUT, 0.5)
        return jit(mix(WHITE, (0xD8, 0xD6, 0xD4), (fy - (H - 6)) / 6), 3)
    c = cloth(NAVY, NAVY_L, NAVY_D, fx, fy, W, H)
    if side == 'r' and fy < 5:
        return cloth(MAROON, MAROON_L, MAROON_D, fx, fy, W, 5)   # the shoulder cap, painted under its plate
    if side == 'l' and fy in (3, 4, 6, 7):
        return MAROON if fy in (3, 6) else MAROON_D      # two maroon stripes round the upper arm
    return c


def leg(name, side, fx, fy, W, H):
    if name == 'top':
        return cloth(NAVY, NAVY_L, NAVY_D, fx, 0, W, H)
    if name == 'bottom':
        return SHOE
    if fy >= H - 5:
        if fy == H - 5:
            return OUT
        return SHOE_L if fy == H - 4 and name == 'front' else jit(SHOE, 3)
    c = cloth(NAVY, NAVY_L, NAVY_D, fx, fy, W, H)
    if 8 <= fy <= 15 and name == 'front':
        return MAROON_D if fy in (8, 15) else MAROON
    return c


def plates_coat(S):
    def chest(n, fx, fy, W, H, c):
        if n == 'front' and fy in (5, 6):
            return mix(MAROON_D, OUT, 0.3)
        if n == 'front' and fy == 2 and fx in (2, W - 3):
            return OUT                                    # rivets
        return None
    plate(S, 0, 0, 6, 6, 1, MAROON, MAROON_L, MAROON_D, chest)

    def hem(n, fx, fy, W, H, c):
        if n in ('front', 'back', 'left', 'right'):
            if fy == 2:
                return mix(GREY, MAROON_L, 0.5)           # the grey line between
            if fy == 4 and fx % 5 == 2:
                return OUT
        return None
    plate(S, 16, 0, 9, 3, 5, MAROON, MAROON_L, MAROON_D, hem)

    def collar(n, fx, fy, W, H, c):
        return RED if n in ('front', 'top') and abs(fx - W / 2 + 0.5) < 1.5 else None   # the red badge at the neck
    plate(S, 44, 0, 6, 1, 1, WHITE, (255, 255, 255), (0xB8, 0xB8, 0xC0), collar, edge=(0x80, 0x80, 0x88))
    plate(S, 58, 0, 1, 4, 1, GREY, GREY_L, GREY_D, edge=DARKGREY)
    plate(S, 0, 32, 8, 1, 4, BAND, (0x3A, 0x3A, 0x44), (0x0C, 0x0C, 0x10))
    plate(S, 0, 16, 4, 3, 4, MAROON, MAROON_L, MAROON_D)                       # the shoulder cap

    def buckle(n, fx, fy, W, H, c):
        return MAROON_L if n == 'front' and 1 < fx < 5 and 1 < fy < H - 2 else None
    plate(S, 0, 24, 4, 2, 4, NAVY_D, NAVY, (0x0A, 0x0C, 0x16), buckle)       # the left wrist strap, a maroon buckle
    plate(S, 0, 48, 4, 1, 4, WHITE, (255, 255, 255), (0xC8, 0xC6, 0xC4), edge=(0x90, 0x8E, 0x8C))   # the right glove's cuff


def plates_trousers(S):
    for u, v in ((0, 0), (16, 0)):
        def knee(n, fx, fy, W, H, col):
            if n == 'front' and fy == H // 2 and 1 < fx < W - 2:
                return MAROON_D                            # a seam across the pad
            return None
        plate(S, u, v, 4, 4, 2, MAROON, MAROON_L, MAROON_D, knee)
    plate(S, 32, 0, 4, 1, 4, NAVY_D, NAVY, (0x0A, 0x0C, 0x16))
    plate(S, 0, 32, 4, 2, 5, SHOE, SHOE_L, (0x08, 0x08, 0x0C), edge=(0x04, 0x04, 0x08))


def armour():
    S = Sheet()
    for n, f in box_faces(16, 16, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: torso(n, fx, fy, W, H))
    for (u, v), side in (((40, 16), 'r'), ((32, 48), 'l')):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, side=side: sleeve(n, side, fx, fy, W, H))
    plates_coat(S)
    save(S.im, 'textures', 'models', 'armor', 'penitence_layer_1.png')
    S = Sheet()
    for (u, v), side in (((0, 16), 'r'), ((16, 48), 'l')):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, side=side: leg(n, side, fx, fy, W, H))
    plates_trousers(S)
    save(S.im, 'textures', 'models', 'armor', 'penitence_layer_2.png')


# ---------------------------------------------------------------- icons

def spoken_sin_icon():
    im = icon()
    px = im.load()
    for y in range(6, 27):
        for x in range(5, 27):
            # a folded slip of paper, a fold line across, a red wax seal
            if x - 5 + (26 - y) * 0.15 < 0 or x > 26 - (y - 6) * 0.05:
                continue
            c = (0xEE, 0xE6, 0xD2) if (x + y) % 7 else (0xD8, 0xCE, 0xB6)
            if y == 15:
                c = (0xB8, 0xAC, 0x92)
            if 8 < x < 22 and y in (9, 11, 19, 21, 23) and (x * 3 + y) % 5:
                c = (0x8A, 0x80, 0x70)                    # writing
            px[x, y] = c + (255,)
    for y in range(13, 19):
        for x in range(13, 19):
            if (x - 15.5) ** 2 + (y - 15.5) ** 2 < 8:
                px[x, y] = (RED if (x + y) % 3 else (0xF0, 0x60, 0x60)) + (255,)
    return outline(im)


def thorn_icon():
    im = icon()
    px = im.load()
    pts = [(6 + i * 0.75, 25 - i * 0.62 + 2 * math.sin(i * 0.5)) for i in range(26)]
    for k, (x, y) in enumerate(pts):
        for dx in (0, 1):
            px[int(x) + dx, int(y)] = (MAROON_L if dx == 0 else MAROON_D) + (255,)
        if k % 5 == 2:                                    # the thorns
            for t in range(1, 4):
                px[int(x) - t // 2, int(y) - t] = (0xC0, 0x3A, 0x36, 255)
        if k % 5 == 4:
            for t in range(1, 4):
                px[int(x) + t, int(y) + t // 2] = (0xC0, 0x3A, 0x36, 255)
    return outline(im)


def mace_icon():
    im = icon()
    px = im.load()
    # the haft from bottom-left up to the head at top-right
    for i in range(18):
        x, y = 4 + i * 0.85, 28 - i * 0.85
        for d in (0, 1):
            col = (0x1C, 0x1C, 0x22) if i > 5 else (MAROON_L if i % 2 else MAROON)
            px[int(x) + d, int(y)] = col + (255,)
    px[3, 28] = NAVY + (255,); px[4, 29] = NAVY + (255,); px[3, 29] = NAVY + (255,)
    cx, cy = 22, 9
    # the cross, turned with the haft
    for t in range(-8, 9):
        for w in range(-1, 2):
            for (x, y) in ((cx + t * 0.7 + w * 0.7, cy - t * 0.7 + w * 0.7), (cx + t * 0.7 - w * 0.7, cy + t * 0.7 + w * 0.7)):
                fl = abs(t) > 5
                px[int(x), int(y)] = ((0x8C, 0x98, 0xB4) if fl or w != 0 else NAVY) + (255,)
    # the skull at the crossing, the crown round it
    for y in range(cy - 4, cy + 5):
        for x in range(cx - 4, cx + 5):
            d = ((x - cx) / 4.2) ** 2 + ((y - cy) / 4.4) ** 2
            if d < 1:
                c = (0xF2, 0xEC, 0xE0)
                if y == cy and abs(x - cx) in (1, 2):
                    c = (0x10, 0x0C, 0x0C)                # eyes
                if y == cy + 3 and abs(x - cx) < 2:
                    c = (0xD2, 0xC2, 0x84)                # teeth
                if y == cy - 2:
                    c = (0xA8, 0x22, 0x22)                # the crown
                px[x, y] = c + (255,)
    return outline(im)


def crown_icon():
    im = icon()
    px = im.load()
    for i in range(240):
        a = i / 240 * 2 * math.pi
        for strand in (0, math.pi):
            x = 16 + 11 * math.cos(a)
            y = 17 + 5 * math.sin(a) + 1.4 * math.sin(3 * a + strand)
            c = (0xC0, 0x3A, 0x36) if math.sin(a) < 0 else (0x8E, 0x22, 0x22)
            px[int(x), int(y)] = c + (255,)
    for i in range(14):
        a = i / 14 * 2 * math.pi
        x, y = 16 + 12.5 * math.cos(a), 17 + 6 * math.sin(a)
        for t in range(3):
            xx, yy = int(x + math.cos(a) * t), int(y + math.sin(a) * t * 0.6 - (1 if i % 2 else 0) * t)
            if 0 <= xx < 32 and 0 <= yy < 32:
                px[xx, yy] = (0x62, 0x14, 0x16, 255)
    return outline(im)


def coat_icon():
    im = icon()
    px = im.load()
    for y in range(4, 29):
        for x in range(32):
            dx = abs(x - 15.5)
            body = dx < 7 + (y - 4) * 0.12
            arm = 7 <= dx < 13 and y < 18 - (dx - 7) * 0.2 and y > 5 + (dx - 7) * 0.7
            if not (body or arm):
                continue
            if arm:
                c = MAROON if (x < 16 and y < 9) else NAVY
                if x > 16 and y in (10, 12):
                    c = MAROON
            else:
                c = DG.cloth(GREY, GREY_L, GREY_D, x, y - 4, 32, 25)
                if y >= 24:
                    c = OUT if y == 24 else MAROON
                elif y < 8 and dx < 3 - (y - 4) * 0.5:
                    c = WHITE if not (y == 4 and dx < 1.5) else RED
                elif 8 <= y < 23 and dx < 4.5:
                    c = OUT if dx > 3.8 else (MAROON_L if y < 11 else MAROON)
                elif y in (11, 18):
                    c = BAND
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
            c = DG.cloth(NAVY, NAVY_L, NAVY_D, x, y - 4, 32, 26)
            if legs and 15 <= y <= 20:
                c = MAROON_D if y in (15, 20) else MAROON
            if y >= 26:
                c = SHOE
            px[x, y] = jit(c, 3) + (255,)
    return outline(im)


def pedestal():
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    for y in range(32):
        for x in range(32):
            c = mix((0x22, 0x20, 0x26), (0x3A, 0x36, 0x40), ((x * 7 + y * 3) % 11) / 11)
            if x in (0, 31) or y in (0, 31):
                c = (0xC8, 0xA8, 0x58)                     # a thin gold rim
            px[x, y] = jit(c, 4) + (255,)
    save(im, 'textures', 'block', 'one_sin_display.png')
    T = 'projectminecraft:block/one_sin_display'
    wjson({'parent': 'minecraft:block/block', 'textures': {'particle': T, 'all': T}, 'elements': [
        {'from': [4, 0, 4], 'to': [12, 2, 12], 'faces': {f: {'texture': '#all', 'uv': uv} for f, uv in
                                                          (('down', [4, 4, 12, 12]), ('up', [4, 4, 12, 12]), ('north', [4, 14, 12, 16]),
                                                           ('south', [4, 14, 12, 16]), ('west', [4, 14, 12, 16]), ('east', [4, 14, 12, 16]))}},
        {'from': [7, 2, 7], 'to': [9, 4, 9], 'faces': {f: {'texture': '#all', 'uv': [0, 0, 2, 2]} for f in ('north', 'south', 'west', 'east', 'up')}}]},
          'models', 'block', 'one_sin_display.json')
    wjson({'variants': {f'facing={d}': {'model': 'projectminecraft:block/one_sin_display', **({'y': r} if r else {})}
                        for d, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}}, 'blockstates', 'one_sin_display.json')


def tf(rot, tr, sc):
    return {'rotation': rot, 'translation': tr, 'scale': [sc] * 3}


def models():
    for n in ('spoken_sin', 'crown_thorn', 'penitence_gift', 'penitence_coat', 'penitence_trousers'):
        wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, 'models', 'item', n + '.json')
    wjson({'loader': 'neoforge:separate_transforms', 'base': {'parent': 'projectminecraft:item/penitence_3d'},
           'perspectives': {'gui': {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/penitence'}}}},
          'models', 'item', 'penitence.json')
    # the mace (mesh centred in the item box, the haft along +y, the head at the top, its face toward -z)
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:item/penitence'}, 'display': {
        # held like a vanilla mace: vanilla's handheld transforms are for a sprite whose shaft runs corner to corner (45 degrees
        # off upright); this mesh stands upright, so its z turn is vanilla's 55 less 45, and its grip sits further from the centre
        # pointing forward from the fist, gripped a little up the haft so the pommel shows behind the hand, turned round on its
        # own axis so the skull faces outward (vanilla's [0, -90, 10] spun 180 about the haft is [0, 90, -10])
        'thirdperson_righthand': tf([0, 90, -10], [0, 4.0, 0.94], 0.85), 'thirdperson_lefthand': tf([0, -90, 10], [0, 4.0, 0.94], 0.85),
        'firstperson_righthand': tf([0, -90, -20], [1.13, 4.5, 1.13], 0.6), 'firstperson_lefthand': tf([0, 90, 20], [1.13, 4.5, 1.13], 0.6),
        'ground': tf([0, 0, 0], [0, 2, 0], 0.4), 'fixed': tf([0, 180, 0], [0, 0, 0], 0.5), 'head': tf([0, 180, 0], [0, 6, 0], 0.8),
        'gui': tf([20, 120, 0], [0, 0, 0], 0.4)}}, 'models', 'item', 'penitence_3d.json')
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:block/one_sin_display'}, 'display': {
        'gui': tf([25, 200, 0], [0, -2, 0], 0.6), 'ground': tf([0, 0, 0], [0, 3, 0], 0.4), 'fixed': tf([0, 0, 0], [0, 0, 0], 0.6),
        'thirdperson_righthand': tf([75, 45, 0], [0, 2.5, 0], 0.375), 'firstperson_righthand': tf([0, 45, 0], [0, 0, 0], 0.4),
        'firstperson_lefthand': tf([0, 225, 0], [0, 0, 0], 0.4)}}, 'models', 'item', 'one_sin_display.json')


def recipes():
    E = ('extraction',)
    common = {'abno': 'onesin', 'beaten': False, 'color': 'F0C850'}
    wjson({**common, 'order': 0, 'result': 'projectminecraft:penitence', 'observation': 3, 'pe': 150,
           'inputs': [{'item': 'projectminecraft:spoken_sin', 'count': 4}, {'item': 'projectminecraft:crown_thorn', 'count': 2}]}, *E, 'penitence.json', base=D)
    wjson({**common, 'order': 1, 'result': 'projectminecraft:penitence_coat', 'observation': 2, 'pe': 100,
           'inputs': [{'item': 'projectminecraft:spoken_sin', 'count': 5}, {'item': 'projectminecraft:crown_thorn', 'count': 1}]}, *E, 'penitence_coat.json', base=D)
    wjson({**common, 'order': 2, 'result': 'projectminecraft:penitence_trousers', 'observation': 2, 'pe': 80,
           'inputs': [{'item': 'projectminecraft:spoken_sin', 'count': 4}]}, *E, 'penitence_trousers.json', base=D)
    wjson({**common, 'order': 3, 'result': 'projectminecraft:one_sin_display', 'observation': 1, 'pe': 30,
           'inputs': [{'item': 'projectminecraft:crown_thorn', 'count': 1}]}, *E, 'one_sin_display.json', base=D)


def lang():
    p = os.path.join(A, 'lang', 'en_us.json')
    L = json.load(open(p, encoding='utf8'))
    L.update({
        'item.projectminecraft.spoken_sin': 'Spoken Sin',
        'item.projectminecraft.crown_thorn': 'Thorn of the Crown',
        'item.projectminecraft.penitence': 'Penitence',
        'item.projectminecraft.penitence_coat': 'Penitence (Suit)',
        'item.projectminecraft.penitence_trousers': 'Penitence (Trousers)',
        'item.projectminecraft.penitence_gift': 'Penitence (Gift)',
        'block.projectminecraft.one_sin_display': 'One Sin and Hundreds of Good Deeds (Display)',
        'entity.projectminecraft.one_sin': 'One Sin and Hundreds of Good Deeds',
        'effect.projectminecraft.penitence': 'Penitence',
        'effect.projectminecraft.sinner': 'Sinner',
    })
    with open(p, 'w', encoding='utf8') as f:
        json.dump(L, f, indent=2, ensure_ascii=False)
        f.write('\n')


def effect_icon():
    im = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    px = im.load()
    for y in range(18):
        for x in range(18):
            if abs(x - 8.5) < 1.6 and 2 <= y <= 16 or abs(y - 6.5) < 1.6 and 3 <= x <= 14:
                px[x, y] = (0xF0, 0xC8, 0x50, 255) if (x + y) % 4 else (0xFF, 0xF0, 0xA0, 255)
    save(DG.outline_n(im), 'textures', 'mob_effect', 'penitence.png')
    im = Image.new('RGBA', (18, 18), (0, 0, 0, 0))     # Sinner: a red thorn ring
    px = im.load()
    for i in range(160):
        a = i / 160 * 2 * math.pi
        x, y = 8.5 + 6 * math.cos(a), 9 + 3.5 * math.sin(a) + 1.0 * math.sin(3 * a)
        px[int(x), int(y)] = (0xC0, 0x24, 0x24, 255)
    for i in range(8):
        a = i / 8 * 2 * math.pi
        px[int(8.5 + 7.5 * math.cos(a)), int(9 + 4.6 * math.sin(a))] = (0x7A, 0x10, 0x12, 255)
    save(DG.outline_n(im), 'textures', 'mob_effect', 'sinner.png')


if __name__ == '__main__':
    armour()
    for n, fn in (('spoken_sin', spoken_sin_icon), ('crown_thorn', thorn_icon), ('penitence', mace_icon), ('penitence_gift', crown_icon),
                  ('penitence_coat', coat_icon), ('penitence_trousers', trousers_icon)):
        save(fn(), 'textures', 'item', n + '.png')
    pedestal()
    models()
    recipes()
    lang()
    effect_icon()
    print('penitence gear written')
