"""Smile (the Mountain of Smiling Bodies' E.G.O) art and data, after LobCorp's sprites (_ref/mountain/lobcorp/ego, reference only,
all made here):
  smile_weapon.bin / smile_weapon_open.bin   the hammer: a long dark iron haft (bands, a knob at the end) and on top a black
                           ball of fused bodies, the Mountain's own (strands, sorrowful white faces, thorns), its mouth toward -z,
                           clamped shut on bloody teeth / gaping (item units, the grip at the item box's centre, the head up)
  smile_gift.bin           the gift: a white melted face, worn over the right eye (head px, y up, its middle at the origin)
  textures/entity/smile.png  their palette (one texel per colour)
The suit (SmileSuitModel, two layers like Fourth Match Flame's): an L Corp black suit with the white shirt and red tie on the
body, black gloves; over it a heavy black coat to the knees, closed but for a V at the throat where the tie shows, all fibrous
black strands studded with familiar white faces; black trousers, black shoes. Also 32x32 icons, the display pedestal, item and
block JSON, the Extraction recipes, lang. Preview: run-tour/gifs/smile_preview.png. Run: python tools/gen_mountain_gear.py"""
import json
import math
import os
import random
import sys

import numpy as np
from PIL import Image

sys.argv = [sys.argv[0], '--no-preview']
import gen_scorched_gear as SG     # its sheet, box and writer helpers (its own art isn't touched)
import gen_mountain_model as M     # the Mountain's ball, its palette colours
from gen_dreaming_gear import box_faces, paint_face, mix, jit, save, wjson, outline, icon, OUT
import gen_dreaming_gear as DG

G = SG.G
HERE = os.path.dirname(os.path.abspath(__file__))
A, D = DG.A, DG.D
T = 64
rnd = random.Random(75)

IRON, IRON_L, IRON_D = (0x3A, 0x3C, 0x42), (0x5E, 0x60, 0x68), (0x22, 0x22, 0x28)
FACE, FACE_D, HOLE = M.MASK, M.MASK_D, M.HOLE
BLACK, BLACK_L, BLACK_D = SG.BLACK, SG.BLACK_L, SG.BLACK_D
RED = SG.RED


# ---------------------------------------------------------------- the hammer
def head_grid(open_mouth):
    """The Mountain's own ball (mouth toward -z; gaping with its teeth, or clamped shut on them), at half its resolution: 1 px voxels."""
    occ, col = M.ball(300, open_mouth)
    if open_mouth:
        to, tc = M.LAST_TEETH[0]
        occ = occ | to
        col = np.where(to[..., None], tc, col)
    return M.down2(occ, col)


def mesh_at(occ, col, origin, v):
    mt = np.where(occ, 1, G.EMPTY).astype(np.int8)
    saved = (G.V, G.X0, G.Y0, G.Z0)
    G.V, G.X0, G.Y0, G.Z0 = v, origin[0], origin[1], origin[2]
    q = G.mesh(mt, col)
    G.V, G.X0, G.Y0, G.Z0 = saved
    return q


# the head's size (item units across) and where it sits on the haft; the grip (where the hand holds) goes to the box's centre
HEAD_R, HEAD_Y, GRIP_Y = 6.4, 12.5, -5.5


def haft():
    """The haft: a dark iron pole up into the head, banded, a knob at its foot (item units, along y)."""
    q = []
    q += SG.box((-0.55, -11.0, -0.55), (0.55, HEAD_Y - 2.0, 0.55), IRON)
    for y in (-9.0, 0.5, 4.5):                               # bands round it
        q += SG.box((-0.7, y, -0.7), (0.7, y + 0.6, 0.7), IRON_L)
    q += SG.box((-0.75, HEAD_Y - 4.6, -0.75), (0.75, HEAD_Y - 3.4, 0.75), IRON_D)    # the collar under the head
    q += SG.box((-0.9, -12.4, -0.9), (0.9, -10.8, 0.9), IRON_D)                       # the knob
    q += SG.box((-0.6, -12.7, -0.6), (0.6, -12.3, 0.6), IRON_L)
    # the grip: wrapped in black strips
    for k in range(6):
        y = GRIP_Y - 2.6 + k * 0.9
        q += SG.box((-0.62, y, -0.62), (0.62, y + 0.5, 0.62), (0x16, 0x14, 0x16))
    return q


def weapon(open_mouth):
    occ, col = head_grid(open_mouth)
    s = HEAD_R * 2 / 37.0                                       # the ball is about 37 px across
    quads = mesh_at(occ, col, (M.BX0, M.BY0, M.BZ0), 1.0)
    quads = [([c * s + np.array([0, HEAD_Y, 0]) for c in cs], k) for cs, k in quads]
    quads += haft()
    # centred in the item box, as One Sin's mace is (so it's held the same way: its display transforms are copied from it)
    pts = np.array([c for q, _ in quads for c in q])
    lo, hi = pts.min(0), pts.max(0)
    return SG.transform(quads, 1.0, 8 - (lo + hi) / 2)


# ---------------------------------------------------------------- the gift: a melted face over one eye
def gift():
    v = 0.25
    xs = np.arange(-2.6, 2.6, v) + v / 2
    ys = np.arange(-3.2, 2.8, v) + v / 2
    zs = np.arange(-1.0, 1.0, v) + v / 2
    X, Y, Z = np.meshgrid(xs, ys, zs, indexing='ij')
    e = (X / 2.3) ** 2 + ((Y + 0.1) / 2.6) ** 2
    curve = (X ** 2) * 0.09 + (Y ** 2) * 0.05                   # it curves round the face
    shell = (e < 1) & (Z > -0.5 + curve - 0.25) & (Z < -0.5 + curve + 0.45)
    # drips running off its bottom edge
    for dx, ln in ((-1.2, 1.1), (0.4, 0.7), (1.5, 1.4)):
        shell |= (np.abs(X - dx) < 0.3) & (Y < -2.0) & (Y > -2.3 - ln) & (np.abs(Z - (-0.4 + dx * dx * 0.09)) < 0.3)
    col = np.zeros(X.shape + (3,), np.uint8)
    col[:] = FACE
    col[e > 0.72] = FACE_D
    holes = ((X + 0.85) ** 2 / 0.36 + (Y - 0.45) ** 2 / 0.5 < 1) | ((X - 0.9) ** 2 / 0.28 + (Y - 0.35) ** 2 / 0.34 < 1) \
        | ((np.abs(X) < 0.5) & (np.abs(Y + 1.2 + X * X * 0.25) < 0.22))
    col[holes] = HOLE
    col[(Y > 1.05) & (Y < 1.3) & (np.abs(X + 0.85) < 0.6)] = FACE_D        # a drooping brow
    return mesh_at(shell, col, (xs[0] - v / 2, ys[0] - v / 2, zs[0] - v / 2), v)


def meshes():
    G.palette.clear()
    shut, opened = weapon(False), weapon(True)
    SG.write(os.path.join(A, 'models', 'entity', 'smile_weapon.bin'), shut)
    SG.write(os.path.join(A, 'models', 'entity', 'smile_weapon_open.bin'), opened)
    g = gift()
    SG.write(os.path.join(A, 'models', 'entity', 'smile_gift.bin'), g)
    tex = Image.new('RGBA', (T, T), (0, 0, 0, 0))
    for c, i in G.palette.items():
        tex.putpixel((i % T, i // T), c + (255,))
    tex.save(os.path.join(A, 'textures', 'entity', 'smile.png'))
    print('weapon quads', len(shut), len(opened), 'gift', len(g), 'palette', len(G.palette))
    sheet = Image.new('RGB', (1440, 420), (60, 60, 70))
    for k, (qs, yaw, pitch) in enumerate(((shut, 180, 5), (opened, 180, 5), (shut, 120, 15), (g, 180, 0))):
        sc = 40.0 if qs is g else 9.0
        ctr = np.array([8, 8, 8]) if qs is not g else np.array([0, 0, 0])
        sheet.paste(G.render([([c - ctr for c in cs], key) for cs, key in qs], yaw, pitch, scale=sc), (360 * k, 0))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'smile_preview.png'))


# ---------------------------------------------------------------- the suit (SmileSuitModel, 128x64 laid out, painted at 2x)
STR = SG.streak_map(11, 3200)


def strands(fx, fy, gx, gy, shade=0.0):
    """The coat's black: fibrous strands of fused flesh running down it, a few dark-red fibres."""
    v = STR[(gy + fy) % 128, (gx + fx) % 256]
    w = STR[(gy + fy * 2 + 40) % 128, (gx + fx + 77) % 256]
    c = M.FLESH[1] if v < 0.3 else M.FLESH[2] if v < 0.7 else M.FLESH[3]
    if w > 0.85:
        c = M.RED_FLESH
    if (fx + fy * 3 + gx) % 11 == 0:
        c = M.FLESH[0]
    return jit(mix(c, (0x08, 0x06, 0x08), shade), 3)


class Faces:
    """White faces painted on a face of the coat: (x, y, size, seed) in that face's 2x pixels."""

    def __init__(self, spots):
        self.spots = spots

    def at(self, fx, fy):
        for cx, cy, s, sd in self.spots:
            dx, dy = (fx - cx) / s, (fy - cy) / s
            e = (dx / 2.6) ** 2 + (dy / 3.1) ** 2
            if e >= 1:
                continue
            r = random.Random(sd)
            if (abs(dx + 1.1) < 0.55 and abs(dy + 0.6) < 0.7) or (abs(dx - 1.1) < 0.55 and abs(dy + 0.5 - r.uniform(-0.2, 0.2)) < 0.7):
                return HOLE                                       # the eye holes
            if abs(dx) < 0.8 and abs(dy - 1.5 - dx * dx * 0.3) < 0.35:
                return HOLE                                       # a sad mouth
            if r.random() < 0.6 and abs(dx + 1.1) < 0.25 and 0.2 < dy < 1.6:
                return FACE_D                                     # a drip from the eye
            return jit(FACE if e < 0.62 else FACE_D, 2)
        return None


# where the faces sit, per coat face (2x px of that face): front, back, sides, the skirt panels, the sleeves
FRONT = Faces([(4, 9, 1.0, 1), (11, 14, 1.15, 2), (4, 19, 0.9, 3)])
BACK = Faces([(5, 6, 1.1, 4), (11, 12, 1.0, 5), (5, 18, 1.15, 6)])
SIDE = Faces([(4, 10, 0.95, 7)])
SKIRT_F = Faces([(6, 6, 1.0, 8)])
SKIRT_B = Faces([(10, 7, 1.05, 9), (4, 11, 0.85, 10)])
SLEEVE = Faces([(4, 7, 0.85, 11)])


def coat(n, fx, fy, W, H, f, faces=None, vneck=False, shade_low=True):
    if n == 'bottom':
        return jit(M.FLESH[0], 2)
    if vneck and n == 'front' and fy <= 7 and abs(fx - (W / 2 - 0.5)) <= 3.2 - fy * 0.45:
        return None                                               # open at the throat: the shirt and tie show
    if faces is not None:
        c = faces.at(fx, fy)
        if c is not None:
            return c
    shade = (fy / max(1, H - 1)) * 0.35 if shade_low else 0.0
    if fx == 0 or fx == W - 1:
        shade += 0.2
    return strands(fx, fy, f[0] * 2, f[1] * 2, shade)


def leg_px(name, fx, fy, W, H):
    if name == 'bottom':
        return BLACK_D
    if fy >= H - 6:
        if fy == H - 6:
            return OUT
        return BLACK_L if fy == H - 5 and name == 'front' else jit(BLACK_D, 2)   # the shoes
    return DG.cloth((0x22, 0x22, 0x28), (0x32, 0x32, 0x3A), (0x16, 0x16, 0x1C), fx, fy, W, H)


# the faces that wake on the coat as its wearer grows (resonance stages 1-3): added to those above, stage by stage
MORE = {
    1: {'front': [(12, 5, 0.85, 21)], 'back': [(12, 20, 0.9, 22)], 'side': [(4, 19, 0.85, 23)], 'skirt_f': [(12, 9, 0.85, 24)], 'sleeve': [(4, 15, 0.8, 25)]},
    2: {'front': [(8, 23, 0.95, 31), (13, 21, 0.75, 32)], 'back': [(2, 12, 0.85, 33), (13, 4, 0.8, 34)], 'side': [(4, 3, 0.8, 35)],
        'skirt_f': [(2, 11, 0.8, 36)], 'skirt_b': [(14, 13, 0.8, 37)], 'sleeve': [(4, 2, 0.75, 38)]},
    3: {'front': [(2, 14, 0.8, 41), (9, 2, 0.7, 42), (14, 9, 0.8, 43)], 'back': [(8, 15, 1.0, 44), (2, 22, 0.8, 45), (14, 16, 0.75, 46)],
        'side': [(4, 14, 0.85, 47), (4, 22, 0.7, 48)], 'skirt_f': [(8, 13, 0.8, 49)], 'skirt_b': [(2, 4, 0.8, 50)], 'sleeve': [(4, 11, 0.8, 51)]},
}


def faces_for(stage):
    base = {'front': FRONT.spots, 'back': BACK.spots, 'side': SIDE.spots, 'skirt_f': SKIRT_F.spots, 'skirt_b': SKIRT_B.spots, 'sleeve': SLEEVE.spots}
    out = {k: list(v) for k, v in base.items()}
    for st in range(1, stage + 1):
        for k, v in MORE[st].items():
            out[k] += v
    return {k: Faces(v) for k, v in out.items()}


def armour(stage=0):
    F = faces_for(stage)
    S = SG.Sheet2(256, 128)
    # under it: the black suit, the white shirt and red tie; the sleeves and black gloves
    for n, f in box_faces(0, 0, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n: SG.torso(n, fx, fy, W, H))
    for (u, v) in ((96, 0), (96, 16)):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n: SG.arm(n, fx, fy, W, H))
    # the coat's body
    per = {'front': F['front'], 'back': F['back'], 'left': F['side'], 'right': F['side']}
    for n, f in box_faces(24, 0, 8, 12, 4).items():
        paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: coat(n, fx, fy, W, H, f, per.get(n), vneck=True, shade_low=False))
    # its skirt to the knees: front, back, the sides
    for (u, v, w, h, d, fc) in ((0, 32, 8, 8, 1, F['skirt_f']), (0, 16, 8, 8, 1, F['skirt_b']), (24, 16, 1, 8, 4, None), (40, 16, 1, 8, 4, None)):
        for n, f in box_faces(u, v, w, h, d).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f, fc=fc: coat(n, fx, fy, W, H, f, fc if n in ('front', 'back') else None))
    # the sleeves, to the wrist
    for (u, v) in ((64, 0), (64, 16)):
        for n, f in box_faces(u, v, 4, 10, 4).items():
            if n == 'bottom':
                paint_face(S, f, lambda fx, fy, W, H: jit((0x10, 0x0E, 0x10), 2))
                continue
            paint_face(S, f, lambda fx, fy, W, H, n=n, f=f: coat(n, fx, fy, W, H, f, F['sleeve'] if n in ('right', 'left') else None))
    save(S.im, 'textures', 'models', 'armor', 'smile_layer_1.png' if stage == 0 else f'smile_layer_1_stage{stage}.png')
    if stage:
        return
    S = DG.Sheet()
    for (u, v) in ((0, 16), (16, 48)):
        for n, f in box_faces(u, v, 4, 12, 4).items():
            paint_face(S, f, lambda fx, fy, W, H, n=n: leg_px(n, fx, fy, W, H))
    DG.plate(S, 0, 32, 4, 2, 5, BLACK_D, BLACK_L, (0x04, 0x04, 0x06), edge=(0x02, 0x02, 0x04))
    save(S.im, 'textures', 'models', 'armor', 'smile_layer_2.png')


# ---------------------------------------------------------------- icons (32x32)
def setp(px, x, y, c):
    if 0 <= x < 32 and 0 <= y < 32:
        px[int(x), int(y)] = c + (255,)


def face_icon(cx, cy, rx, ry, px, sad=True, tears=False):
    for y in range(32):
        for x in range(32):
            e = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
            if e < 1:
                setp(px, x, y, FACE if e < 0.6 else FACE_D)
    for ex in (-rx * 0.4, rx * 0.4):
        for y in range(int(cy - ry * 0.35), int(cy - ry * 0.05) + 1):
            for x in range(int(cx + ex - 1), int(cx + ex + 1)):
                setp(px, x, y, HOLE)
    for x in range(int(cx - rx * 0.3), int(cx + rx * 0.3) + 1):
        dy = ((x - cx) / (rx * 0.3)) ** 2 * (1.2 if sad else -1.2)
        setp(px, x, int(cy + ry * 0.45 - (dy if not sad else -dy) * 0.5 + (1.0 if sad else 0)), HOLE)
    if tears:
        for ex in (-rx * 0.4, rx * 0.4):
            for k in range(int(ry * 0.9)):
                setp(px, cx + ex, cy + 1 + k, (0x9A, 0x10, 0x18) if k > 1 else FACE_D)


def melted_face_icon():
    im = icon()
    px = im.load()
    face_icon(16, 14, 9, 10.5, px)
    for x, ln in ((10, 5), (15, 3), (21, 6)):                          # it runs
        for k in range(ln):
            setp(px, x, 24 + k, FACE_D if k < ln - 1 else FACE)
    return outline(im)


def sorrowful_icon():
    im = icon()
    px = im.load()
    face_icon(16, 15, 10.5, 11.5, px, sad=False, tears=True)          # smiling, crying blood
    return outline(im)


def weapon_icon():
    im = icon()
    px = im.load()
    for i in range(20):                                                # the haft, corner to corner
        x, y = 6 + i, 27 - i
        setp(px, x, y, IRON_L)
        setp(px, x + 1, y, IRON)
        setp(px, x, y + 1, IRON_D)
    setp(px, 5, 28, IRON_D)
    setp(px, 6, 28, IRON_D)
    for y in range(32):                                                # the head: a black ball, spiked, three faces
        for x in range(32):
            if (x - 21) ** 2 + (y - 10) ** 2 < 66:
                setp(px, x, y, M.FLESH[(x * 3 + y * 5) % 4])
    for sx, sy in ((14, 3), (21, 1), (28, 4), (30, 11), (13, 13)):
        setp(px, sx, sy, M.THORN)
    for cx, cy in ((18, 7), (24, 8), (21, 13)):
        for dy in range(-2, 2):
            for dx in range(-1, 2):
                setp(px, cx + dx, cy + dy, FACE)
        setp(px, cx - 1, cy - 1, HOLE)
        setp(px, cx + 1, cy - 1, HOLE)
    for x in range(16, 21):                                            # the mouth, bloody teeth
        setp(px, x, 15, (0x9A, 0x10, 0x18))
        setp(px, x, 16, M.TOOTH if x % 2 else (0xA4, 0x0E, 0x16))
    return outline(im)


def coat_icon():
    im = icon()
    px = im.load()
    for y in range(4, 29):
        for x in range(4, 28):
            body = 8 <= x <= 23 and (y > 6 or abs(x - 15.5) > 2)
            arm = (4 <= x < 8 or 23 < x <= 27) and y < 21
            if not (body or arm):
                continue
            setp(px, x, y, M.FLESH[(x + y * 2) % 3 + 1])
    for x in range(14, 18):                                            # the red tie at the throat
        for y in range(4, 9):
            if abs(x - 15.5) <= (9 - y) * 0.4:
                setp(px, x, y, RED if abs(x - 15.5) < 0.8 else SG.WHITE)
    for cx, cy in ((12, 13), (19, 17), (12, 22), (21, 24)):
        for dy in range(-2, 2):
            for dx in range(-1, 2):
                setp(px, cx + dx, cy + dy, FACE)
        setp(px, cx - 1, cy - 1, HOLE)
        setp(px, cx + 1, cy - 1, HOLE)
    return outline(im)


def trousers_icon():
    im = icon()
    px = im.load()
    for y in range(5, 28):
        for x in range(8, 24):
            if y > 11 and 15 <= x <= 16:
                continue
            setp(px, x, y, BLACK_D if y >= 25 else BLACK if (x + y) % 5 else BLACK_L)
    return outline(im)


def gift_icon():
    im = icon()
    px = im.load()
    face_icon(16, 14, 10, 11, px)
    for x, ln in ((9, 4), (22, 6)):
        for k in range(ln):
            setp(px, x, 24 + k, FACE_D)
    return outline(im)


def pedestal():
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    r = random.Random(13)
    for y in range(32):
        for x in range(32):
            c = mix(M.FLESH[0], M.FLESH[2], r.random())
            if r.random() < 0.08:
                c = M.BLOOD                                             # old blood
            if x in (0, 31) or y in (0, 31):
                c = (0x4A, 0x10, 0x14)
            px[x, y] = c + (255,)
    save(im, 'textures', 'block', 'mountain_display.png')
    T_ = 'projectminecraft:block/mountain_display'
    wjson({'parent': 'minecraft:block/block', 'textures': {'particle': T_, 'all': T_}, 'elements': [
        {'from': [3, 0, 3], 'to': [13, 2, 13], 'faces': {f: {'texture': '#all', 'uv': uv} for f, uv in
                                                          (('down', [3, 3, 13, 13]), ('up', [3, 3, 13, 13]), ('north', [3, 14, 13, 16]),
                                                           ('south', [3, 14, 13, 16]), ('west', [3, 14, 13, 16]), ('east', [3, 14, 13, 16]))}}]},
          'models', 'block', 'mountain_display.json')
    wjson({'variants': {f'facing={d}': {'model': 'projectminecraft:block/mountain_display', **({'y': r_} if r_ else {})}
                        for d, r_ in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}}, 'blockstates', 'mountain_display.json')


tf = SG.tf


def models():
    for n in ('melted_face', 'sorrowful_smile', 'smile_gift', 'smile_coat', 'smile_trousers'):
        wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, 'models', 'item', n + '.json')
    wjson({'loader': 'neoforge:separate_transforms', 'base': {'parent': 'projectminecraft:item/smile_weapon_3d'},
           'perspectives': {'gui': {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/smile_weapon'}}}},
          'models', 'item', 'smile_weapon.json')
    # the hammer (centred in the box, the head up, its mouth toward -z): held as One Sin's mace is, its transforms copied from it
    pen = json.load(open(os.path.join(A, 'models', 'item', 'penitence_3d.json'), encoding='utf8'))
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:item/smile_weapon'}, 'display': pen['display']}, 'models', 'item', 'smile_weapon_3d.json')
    wjson({'parent': 'minecraft:builtin/entity', 'textures': {'particle': 'projectminecraft:block/mountain_display'}, 'display': {
        'gui': tf([25, 200, 0], [0, -1, 0], 0.7), 'ground': tf([0, 0, 0], [0, 3, 0], 0.4), 'fixed': tf([0, 0, 0], [0, 0, 0], 0.6),
        'thirdperson_righthand': tf([75, 45, 0], [0, 2.5, 0], 0.375), 'firstperson_righthand': tf([0, 45, 0], [0, 0, 0], 0.4),
        'firstperson_lefthand': tf([0, 225, 0], [0, 0, 0], 0.4)}}, 'models', 'item', 'mountain_display.json')


def recipes():
    E = ('extraction',)
    common = {'abno': 'mountain', 'beaten': False, 'color': 'B02030'}
    wjson({**common, 'order': 0, 'result': 'projectminecraft:smile_weapon', 'observation': 4, 'pe': 300,
           'inputs': [{'item': 'projectminecraft:melted_face', 'count': 8}, {'item': 'projectminecraft:sorrowful_smile', 'count': 2}]}, *E, 'smile_weapon.json', base=D)
    wjson({**common, 'order': 1, 'result': 'projectminecraft:smile_coat', 'observation': 4, 'pe': 200,
           'inputs': [{'item': 'projectminecraft:melted_face', 'count': 6}, {'item': 'projectminecraft:sorrowful_smile', 'count': 1}]}, *E, 'smile_coat.json', base=D)
    wjson({**common, 'order': 2, 'result': 'projectminecraft:smile_trousers', 'observation': 4, 'pe': 120,
           'inputs': [{'item': 'projectminecraft:melted_face', 'count': 5}]}, *E, 'smile_trousers.json', base=D)
    wjson({**common, 'order': 3, 'result': 'projectminecraft:mountain_display', 'observation': 1, 'pe': 40,
           'inputs': [{'item': 'projectminecraft:melted_face', 'count': 2}]}, *E, 'mountain_display.json', base=D)


def lang():
    p = os.path.join(A, 'lang', 'en_us.json')
    L = json.load(open(p, encoding='utf8'))
    L.update({
        'item.projectminecraft.melted_face': 'Melted Face',
        'item.projectminecraft.sorrowful_smile': 'Sorrowful Smile',
        'item.projectminecraft.smile_weapon': 'Smile',
        'item.projectminecraft.smile_coat': 'Smile (Suit)',
        'item.projectminecraft.smile_trousers': 'Smile (Trousers)',
        'item.projectminecraft.smile_gift': 'Smile (Gift)',
        'block.projectminecraft.mountain_display': 'Mountain of Smiling Bodies (Display)',
        'entity.projectminecraft.mountain': 'Mountain of Smiling Bodies',
        'entity.projectminecraft.remains': 'Remains',
    })
    with open(p, 'w', encoding='utf8') as f:
        json.dump(L, f, indent=2, ensure_ascii=False)
        f.write('\n')


if __name__ == '__main__':
    meshes()
    for st in range(4):
        armour(st)
    for n, fn in (('melted_face', melted_face_icon), ('sorrowful_smile', sorrowful_icon), ('smile_weapon', weapon_icon),
                  ('smile_gift', gift_icon), ('smile_coat', coat_icon), ('smile_trousers', trousers_icon)):
        save(fn(), 'textures', 'item', n + '.png')
    pedestal()
    models()
    recipes()
    lang()
    print('smile gear written')
