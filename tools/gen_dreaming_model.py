"""The Dreaming Current's 3D model, built from his LobCorp Spine skeleton (reference only; nothing of the game ships).

The default (sitting) pose was rendered part by part into _ref/dreaming/model/slot_*.png by the scratchpad spine tools. Each part's
side silhouette is traced on a 0.5 px grid and given volume with a round cross-section (an inflate: width from the distance to the
silhouette edge), so the side view matches the game and the front view is a rounded body. Legs are built twice (left/right), the
tongues and syringe follow the Spine bone chains. The texture is painted here procedurally from his palette (no game pixels).

Writes tools/blockbench/dreaming_current.bbmodel (+ .png). Run: python tools/gen_dreaming_model.py
"""
import base64, io, json, math, os, random, uuid
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
REF = os.path.join(HERE, '..', '_ref', 'dreaming', 'model')
OUT = os.path.join(HERE, 'blockbench')
CELL = 8            # spine px per grid cell (0.5 model px)
SP = 16.0           # spine px per model px
GROUND, CZ = 626, 420
GX0, GY0, NX, NY = 176, 136, 60, 62
T = 4               # texels per model px (4x vanilla density)
SPT = SP / T        # spine px per texel
AW, AH = 120, 124   # side atlas (u 0..120) and its clean copy (u 128..248)
A2U = 128
TEX = 256
rng = random.Random(71)


def U():
    return str(uuid.uuid4())


def alpha(name):
    return np.asarray(Image.open(os.path.join(REF, 'slot_' + name + '.png')).convert('RGBA'))[:, :, 3] > 127


def edt(mask, step=2):
    """Distance (spine px) from each pixel inside the mask to the nearest outside pixel, brute force on a coarse grid."""
    m = mask[::step, ::step]
    inside = np.argwhere(m)
    pad = np.pad(m, 1)
    edge = np.argwhere(~pad[1:-1, 1:-1] & (pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]))
    out = np.zeros(m.shape, np.float32)
    E = edge.astype(np.float32)
    for k in range(0, len(inside), 4000):
        P = inside[k:k + 4000].astype(np.float32)
        d2 = ((P[:, None, :] - E[None, :, :]) ** 2).sum(-1).min(1)
        out[inside[k:k + 4000, 0], inside[k:k + 4000, 1]] = np.sqrt(d2) * step
    full = np.repeat(np.repeat(out, step, 0), step, 1)[:mask.shape[0], :mask.shape[1]]
    return full


def grid(m):
    sub = m[GY0:GY0 + NY * CELL, GX0:GX0 + NX * CELL].astype(float)
    return sub.reshape(NY, CELL, NX, CELL).mean(axis=(1, 3)) > 0.5


def cx(i):
    return GX0 + (i + 0.5) * CELL


def cy(j):
    return GY0 + (j + 0.5) * CELL


def mz(sx):
    return -(sx - CZ) / SP


def my(sy):
    return (GROUND - sy) / SP


def q(w, s=0.25):
    return round(w / s) * s


# ---------------------------------------------------------------- masks and widths
body = alpha('body')
H, W = body.shape
YY, XX = np.mgrid[0:H, 0:W]
teeth = alpha('teeth_up_1') | alpha('teeth_up_2') | alpha('teeth_down_1') | alpha('teeth_down_2')
inner = alpha('mouth_up_back') | alpha('mouth_low_back')
eye = alpha('eye') | alpha('pupil')
legm = body & (XX > 452) & (YY > 500)
filled = (body | teeth | inner) & ~legm
d_fill = edt(filled)
d_leg = edt(body & (XX > 420) & (YY > 495))
d_body = edt(body)

R_BODY, K_BODY = 96.0, 1.0
R_LEG = 27.0
LX = R_LEG / SP + 0.2


def wbody(d):
    d = min(d, R_BODY)
    return math.sqrt(max(d, 0) * (2 * R_BODY - d)) * K_BODY / SP


def wleg(d):
    d = min(d, R_LEG)
    return math.sqrt(max(d, 0) * (2 * R_LEG - d)) / SP


G_body, G_teeth, G_inner, G_eye, G_leg = grid(body), grid(teeth), grid(inner), grid(eye), grid(legm)
G_teeth &= ~G_body
G_inner &= ~G_body & ~G_teeth
body_cells = np.argwhere(G_body & ~G_leg)


def nearest_body(j, i):
    d = ((body_cells - [j, i]) ** 2).sum(1)
    return tuple(body_cells[d.argmin()])


def region(sx, sy):
    if 362 <= sy <= 420 and sx > 338:
        return 'mid_jaw'
    return 'head' if sy < 415 else 'torso'


def leg_bone(sx, side):
    return ('foot_' if sx > 566 else 'shin_' if sx > 522 else 'leg_') + side


# ---------------------------------------------------------------- palette (sampled from his colours, painted fresh)
def hexc(s):
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], np.float32)


SKIN = hexc('a4b0e6')
SKIN_LIGHT = hexc('c4ccf2')
SKIN_DARK = hexc('5d68b0')
NAVY = hexc('2a2f6a')
INK = hexc('1a1c38')
BLOOD = hexc('b3122e')
BLOOD_DARK = hexc('5e0716')
GUM = hexc('7a0c1e')
MOUTH = hexc('9e1028')
MOUTH_DEEP = hexc('3e040c')
TOOTH = hexc('f2ead0')
TOOTH_SHADE = hexc('c2b392')

# low-frequency mottling (the bluish bruise-like patches on his skin)
noise_small = np.array([[rng.random() for _ in range(14)] for _ in range(14)], np.float32)
noise = np.asarray(Image.fromarray((noise_small * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC).filter(ImageFilter.GaussianBlur(12)), np.float32) / 255
HOLES = [(262, 478), (271, 530), (306, 474), (322, 516), (316, 572), (366, 540), (290, 600)]


def mix(a, b, t):
    return a + (b - a) * np.clip(t, 0, 1)


def skin(sx, sy, detail):
    d = d_body[sy, sx]
    k = min(d / 45.0, 1.0)
    c = mix(SKIN_DARK, SKIN, 0.45 + 0.55 * k)
    # belly and legs lighter, upper back darker
    c = mix(c, SKIN_LIGHT, 0.35 * max(0.0, (sy - 430) / 200.0) * (1 if sx > 300 else 0.5))
    c = mix(c, NAVY, 0.35 * max(0.0, noise[sy, sx] - 0.58) * 3)
    return c


def paint(clean=False):
    img = np.zeros((TEX, TEX, 4), np.float32)
    for v in range(AH):
        for u in range(AW):
            sx = int(GX0 + (u + 0.5) * SPT)
            sy = int(GY0 + (v + 0.5) * SPT)
            if not (0 <= sx < W and 0 <= sy < H):
                continue
            if teeth[sy, sx] and not body[sy, sx]:
                c = TOOTH if (u % 2 == 0) else TOOTH_SHADE
                c2 = c
            elif inner[sy, sx] and not body[sy, sx]:
                t = (sx - 327) / 80.0
                c = mix(MOUTH_DEEP, MOUTH, t)
                c2 = mix(MOUTH_DEEP, c, 0.35)   # seen from the front: a dark throat
            elif body[sy, sx]:
                c = skin(sx, sy, True)
                c2 = skin(sx, sy, False)
                # gums along the mouth rims
                near_mouth = (teeth[max(sy - 4, 0):sy + 5, max(sx - 4, 0):sx + 5].any() or inner[max(sy - 4, 0):sy + 5, max(sx - 4, 0):sx + 5].any())
                if near_mouth and sx > 322:
                    c = GUM
            else:
                continue
            img[v, u, :3], img[v, u, 3] = c, 255
            img[v, A2U + u, :3], img[v, A2U + u, 3] = c2, 255
    im = Image.fromarray(img.astype(np.uint8), 'RGBA')
    dr = ImageDraw.Draw(im)

    def details(ox):
        """Stains and the eye, drawn the same on the side painting and on its copy (the copy has no gums)."""
        rng = random.Random(7)

        def P(sx, sy):
            return ((sx - GX0) / SPT + ox, (sy - GY0) / SPT)

        def circle(sx, sy, r, col):
            x, y = P(sx, sy)
            rr = r / SPT
            dr.ellipse([x - rr, y - rr, x + rr, y + rr], fill=tuple(int(a) for a in col) + (255,))

        def line(pts, col, wpx):
            dr.line([P(*p) for p in pts], fill=tuple(int(a) for a in col) + (255,), width=max(1, int(round(wpx / SPT))))

        if not clean:
            # blood splatter round the syringe (radial streaks and a blot)
            for _ in range(30):
                a = rng.uniform(0, 2 * math.pi)
                L = rng.uniform(22, 78)
                line([(263, 356), (263 + math.cos(a) * L, 356 + math.sin(a) * L * 1.2)], BLOOD if rng.random() < 0.6 else BLOOD_DARK, rng.uniform(7, 12))
            for _ in range(14):
                a = rng.uniform(0, 2 * math.pi)
                L = rng.uniform(30, 90)
                circle(263 + math.cos(a) * L, 356 + math.sin(a) * L, rng.uniform(5, 9), BLOOD)
            circle(263, 356, 20, BLOOD_DARK)
            circle(263, 356, 12, BLOOD)
            # needle holes with drips
            for hx, hy in HOLES:
                for k in range(2):
                    dx = rng.uniform(-5, 5)
                    line([(hx + dx, hy), (hx + dx * 1.3, hy + rng.uniform(24, 52))], BLOOD, rng.uniform(6, 8))
                circle(hx, hy, 10, BLOOD_DARK)
                circle(hx, hy, 7, BLOOD)
                circle(hx, hy, 4, INK)
        # the eye: a big bloodshot eyeball, black pupil, hanging lashes, red tear at the corner
        ex, ey, erx, ery = 381, 270, 33, 47
        x0, y0 = P(ex - erx - 3, ey - ery - 3)
        x1, y1 = P(ex + erx + 3, ey + ery + 3)
        dr.ellipse([x0, y0, x1, y1], fill=tuple(int(a) for a in mix(SKIN_DARK, NAVY, 0.4)) + (255,))   # eyelid rim
        x0, y0 = P(ex - erx, ey - ery)
        x1, y1 = P(ex + erx, ey + ery)
        dr.ellipse([x0, y0, x1, y1], fill=(246, 236, 240, 255))
        # bloodshot only at the rim (pink corners, a few short veins), so the dark pupil carries the look
        x0, y0 = P(ex - erx, ey - ery)
        x1, y1 = P(ex + erx, ey + ery)
        for _ in range(7):
            a = rng.uniform(0, 2 * math.pi)
            px, py = ex + math.cos(a) * erx * 0.97, ey + math.sin(a) * ery * 0.97
            line([(px, py), (px + (ex - px) * 0.22, py + (ey - py) * 0.22)], (196, 48, 70), 2)
        for lx in (-20, -12, -4, 4, 12, 20):
            line([(ex + lx * 0.8, ey + ery - 8), (ex + lx * 1.2 - 3, ey + ery + rng.uniform(14, 26))], INK, 3)
        circle(377, 272, 29, (34, 32, 40))
        circle(377, 272, 24, (8, 8, 12))
        circle(367, 258, 6, (250, 250, 250))
        circle(388, 288, 3, (200, 200, 210))

    details(0)
    details(A2U)
    return im


# ---------------------------------------------------------------- texture swatches (tongues, syringe)
SW = {}
_sw_next = [0, 132]


def swatch(name, col, shade=True):
    """A 4x4 texel swatch (lighter top row, darker bottom row) for small parts."""
    if name in SW:
        return SW[name]
    u, v = _sw_next
    SW[name] = (u, v, np.array(col, np.float32), shade)
    _sw_next[0] += 4
    if _sw_next[0] >= TEX - 4:
        _sw_next[0] = 0
        _sw_next[1] += 4
    return SW[name]


def paint_swatches(im):
    a = np.asarray(im).copy()
    for name, (u, v, col, shade) in SW.items():
        for yy in range(4):
            k = (1.12 - yy * 0.08) if shade else 1.0
            a[v + yy, u:u + 4, :3] = np.clip(col * k, 0, 255)
            a[v + yy, u:u + 4, 3] = 255
    return Image.fromarray(a, 'RGBA')


def sw_uv(name):
    u, v, _, _ = SW[name]
    return [u + 0.5, v + 0.5, u + 3.5, v + 3.5]


# ---------------------------------------------------------------- elements and groups
elements, groups = [], {}


def group(name, parent, pivot, rot=(0, 0, 0)):
    g = {'name': name, 'origin': list(pivot), 'rotation': list(rot), 'uuid': U(), 'export': True, 'isOpen': False,
         'visibility': True, 'autouv': 0, 'children': []}
    groups[name] = g
    if parent:
        groups[parent]['children'].append(g)
    return g


def cube(gname, frm, to, faces, name='cube'):
    e = {'name': name, 'box_uv': False, 'rescale': False, 'locked': False, 'render_order': 'default', 'allow_mirror_modeling': True,
         'from': [round(a, 4) for a in frm], 'to': [round(a, 4) for a in to], 'autouv': 0, 'color': 0,
         'origin': [0, 0, 0], 'faces': faces, 'type': 'cube', 'uuid': U()}
    elements.append(e)
    groups[gname]['children'].append(e['uuid'])


def side_uv(sx0, sx1, sy0, sy1, flip):
    u0, u1 = (sx0 - GX0) / SPT, (sx1 - GX0) / SPT
    v0, v1 = (sy0 - GY0) / SPT, (sy1 - GY0) / SPT
    return [u1, v0, u0, v1] if flip else [u0, v0, u1, v1]


def column_faces(sx0, sx1, sy0, sy1, detailed=True):
    """Every face of a column samples the painting at its own place in the side view, so stains and the eye carry over the
    steps between columns (a projection along x); only the mouth's insides use the plain copy (a dark throat from the front)."""
    uc = A2U + ((sx0 + sx1) / 2 - GX0) / SPT
    v0, v1 = (sy0 - GY0) / SPT, (sy1 - GY0) / SPT
    # tops and bottoms sample one texel in from the rim, so outlines don't streak across them
    vt0, vb1 = min(v0 + 1.0, (v0 + v1) / 2), max(v1 - 1.0, (v0 + v1) / 2)
    return {
        'east': {'uv': side_uv(sx0, sx1, sy0, sy1, False), 'texture': 0},
        'west': {'uv': side_uv(sx0, sx1, sy0, sy1, True), 'texture': 0},
        'north': {'uv': [uc - 0.4, v0, uc + 0.4, v1], 'texture': 0},
        'south': {'uv': [uc - 0.4, v0, uc + 0.4, v1], 'texture': 0},
        'up': {'uv': [uc - 0.4, vt0 - 0.4, uc + 0.4, vt0], 'texture': 0},
        'down': {'uv': [uc - 0.4, vb1, uc + 0.4, vb1 + 0.4], 'texture': 0},
    }


def solid_faces(name):
    uv = sw_uv(name)
    return {f: {'uv': uv, 'texture': 0} for f in ('north', 'south', 'east', 'west', 'up', 'down')}


def M(sx, sy):
    return (mz(sx), my(sy))


# skeleton
group('dreaming_current', None, (0, 0, 0))
hz, hy = M(398, 569)
group('hips', 'dreaming_current', (0, hy, hz))
tz, ty = M(380, 540)
group('torso', 'hips', (0, ty, tz))
z, y = M(300, 415)
group('head', 'torso', (0, y, z))
z, y = M(340, 395)
group('mid_jaw', 'head', (0, y, z))
for side, sgn in (('l', 1), ('r', -1)):
    z, y = M(415, 530)
    group('leg_' + side, 'hips', (sgn * LX, y, z))
    z, y = M(522, 565)
    group('shin_' + side, 'leg_' + side, (sgn * LX, y, z))
    z, y = M(566, 560)
    group('foot_' + side, 'shin_' + side, (sgn * LX, y, z))

# the eyeball: a dome on each side, standing on the widest part of the head under it
EX, EY, ERX, ERY = 381, 270, 33, 47


def eye_dome(sx, sy):
    r2 = ((sx - EX) / (ERX + 3)) ** 2 + ((sy - EY) / (ERY + 3)) ** 2
    return None if r2 > 1 else 1.1 * math.sqrt(1 - r2)


EYE_BASE = max(wbody(d_fill[int(cy(j)), int(cx(i))]) for j in range(NY) for i in range(NX)
               if G_body[j, i] and eye_dome(cx(i), cy(j)) is not None)

swatch('sclera', hexc('ece2e8'))
# the Ecstasy weapon's canister (tools/gen_ecstasy_weapon.py takes these from dreaming_swatches.json)
for _n, _c in (('can_body', '3a3e44'), ('can_dark', '24272c'), ('can_ring', 'c8ccd2'), ('can_lip', '5a5f66'), ('can_screw', '9aa0a8')):
    swatch(_n, hexc(_c))

# body, teeth and mouth columns: runs of equal width merged down each column
for i in range(NX):
    runs = []
    for j in range(NY):
        sx, sy = cx(i), cy(j)
        ix, iy = int(sx), int(sy)
        key = None
        if G_leg[j, i]:
            w = q(wleg(d_leg[iy, ix]))
            if w >= 0.25:
                key = ('leg', leg_bone(sx, 'l'), w)
        elif G_body[j, i] and eye_dome(sx, sy) is not None:
            # a dome on the head's own curve, so it never stands out past the head as a flat plate
            w = q(wbody(d_fill[iy, ix]) + 0.55 * eye_dome(sx, sy))
            key = ('eye', 'head', w)
        elif G_body[j, i]:
            w = q(wbody(d_fill[iy, ix]))
            if w >= 0.25:
                key = ('body', region(sx, sy), w)
        elif G_teeth[j, i] or G_inner[j, i]:
            nj, ni = nearest_body(j, i)
            w = q(wbody(d_fill[iy, ix]))
            if w >= 0.9:
                key = ('teeth' if G_teeth[j, i] else 'inner', region(cx(ni), cy(nj)), w)
        if runs and key is not None and runs[-1][0] == key and runs[-1][2] == j:
            runs[-1][2] = j + 1
        elif key is not None:
            runs.append([key, j, j + 1])
    for (kind, bone, w), j0, j1 in runs:
        sx0, sx1 = GX0 + i * CELL, GX0 + (i + 1) * CELL
        sy0, sy1 = GY0 + j0 * CELL, GY0 + j1 * CELL
        z0, z1 = sorted((mz(sx0), mz(sx1)))
        y0, y1 = sorted((my(sy0), my(sy1)))
        f = column_faces(sx0, sx1, sy0, sy1, kind in ('body', 'leg'))
        if kind == 'body':
            cube(bone, (-w, y0, z0), (w, y1, z1), f, 'skin')
        elif kind == 'eye':
            # the eyeball's sides are plain white; the iris is only on its outer faces
            for side in ('north', 'south', 'up', 'down'):
                f[side] = {'uv': sw_uv('sclera'), 'texture': 0}
            cube(bone, (-w, y0, z0), (w, y1, z1), f, 'eye')
        elif kind == 'leg':
            for side, sgn in (('l', 1), ('r', -1)):
                b = bone[:-1] + side
                cube(b, (sgn * LX - w, y0, z0), (sgn * LX + w, y1, z1), f, 'leg')
        elif kind == 'teeth':
            cube(bone, (w - 0.6, y0, z0), (w, y1, z1), f, 'teeth')
            cube(bone, (-w, y0, z0), (-w + 0.6, y1, z1), f, 'teeth')
        else:
            cube(bone, (-(w - 0.6), y0, z0), (w - 0.6, y1, z1), f, 'mouth')

# joint fillers: each child part reaches a little into its parent, inset 0.12 px on every side so it hides inside at rest
# (no coplanar faces to flicker) and fills the crack when the joint bends (neck, middle jaw root, hips)
d_hip = edt(body & (XX > 380) & (YY > 495))
INSET = 0.12
for i in range(NX):
    for j in range(NY):
        if not G_body[j, i] or G_leg[j, i]:
            continue
        sx, sy = cx(i), cy(j)
        ix, iy = int(sx), int(sy)
        sx0, sx1 = GX0 + i * CELL, GX0 + (i + 1) * CELL
        sy0, sy1 = GY0 + j * CELL, GY0 + (j + 1) * CELL
        z0, z1 = sorted((mz(sx0), mz(sx1)))
        y0, y1 = sorted((my(sy0), my(sy1)))
        f = column_faces(sx0, sx1, sy0, sy1)
        z0, z1, y0, y1 = z0 + INSET, z1 - INSET, y0 + INSET, y1 - INSET
        w = q(wbody(d_fill[iy, ix])) - INSET
        if region(sx, sy) == 'torso' and 415 <= sy < 439 and w > 0.3:
            cube('head', (-w, y0, z0), (w, y1, z1), f, 'neck_fill')
        if region(sx, sy) == 'head' and 362 <= sy <= 420 and 314 <= sx <= 338 and w > 0.3:
            cube('mid_jaw', (-w, y0, z0), (w, y1, z1), f, 'jaw_fill')
        if 404 <= sx <= 452 and sy > 505:
            wl = max(q(wleg(d_hip[iy, ix])), 1.0) - INSET
            for side, sgn in (('l', 1), ('r', -1)):
                if sgn * LX + wl < w:
                    cube('leg_' + side, (sgn * LX - wl, y0, z0), (sgn * LX + wl, y1, z1), f, 'hip_fill')


def chain(name, parent, pts, colors, t0, t1, xoff=0.0, sub=2):
    """A tube along image points: one nested group per segment, laid straight along -z at rest and bent by the joints."""
    P = [M(*p) for p in pts]
    lens, angs = [], []
    for (z0, y0), (z1, y1) in zip(P, P[1:]):
        dz, dy = z1 - z0, y1 - y0
        lens.append(math.hypot(dz, dy))
        angs.append(math.degrees(math.atan2(dy, -dz)))
    total = sum(lens)
    z, y = P[0]
    prev, par, acc = 0.0, parent, 0.0
    n = len(lens)
    for k in range(n):
        gname = f'{name}{k}'
        group(gname, par, (xoff, y, z - acc), (angs[k] - prev, 0, 0))
        for s in range(sub):
            a0 = acc + lens[k] * s / sub
            a1 = acc + lens[k] * (s + 1) / sub
            f = (a0 + a1) / 2 / total
            t = t0 + (t1 - t0) * f
            col = colors[min(int(f * len(colors)), len(colors) - 1)]
            sname = f'{name}_{k}_{s}'
            swatch(sname, hexc(col))
            ext = t * 0.5 if s == sub - 1 else 0.0   # reaches into the next segment, covering the outside of the bend
            cube(gname, (xoff - t / 2, y - t * 0.42, z - a1 - ext), (xoff + t / 2, y + t * 0.42, z - a0), solid_faces(sname), name)
        prev, par, acc = angs[k], gname, acc + lens[k]


# tongues: the upper one magenta to cyan, the lower one green, yellow, orange, red
chain('tongue_up', 'head', [(340, 388), (400, 374), (461, 365), (493, 373), (512, 416), (514, 459), (509, 487), (497, 504)],
      ['c41ab4', 'b01ccc', '8a20e6', '5a22f0', '2030ff', '1c3cf0', '18a0c8', '22c8bc', '30d8c0'], 3.0, 1.1)
chain('tongue_low', 'torso', [(354, 483), (396, 475), (424, 473), (442, 485), (448, 508), (440, 545), (425, 555)],
      ['1e3a1a', '2a5a20', 'c8b018', 'f0d020', 'f09a18', 'e85a10', 'd02a10', 'a01410'], 2.8, 0.9, xoff=0.0)

# the syringe in the back of his head
ez, ey2 = M(262, 352)
bz, by = M(196, 318)
ang = math.degrees(math.atan2(by - ey2, -(bz - ez)))
group('syringe', 'head', (0, ey2, ez), (ang, 0, 0))
parts = [(-0.8, 0.8, 0.22, 'needle', 'a0a6b0'), (0.8, 1.1, 0.7, 'hub', '6a6e78'), (1.1, 2.0, 1.4, 'glass0', 'f2a6d6'),
         (2.0, 2.9, 1.4, 'glass1', 'c2b2f4'), (2.9, 3.6, 1.4, 'glass2', 'a6e6f2'), (3.6, 3.8, 2.2, 'flange', '3a3a46'),
         (3.8, 4.5, 0.5, 'rod', '55555f'), (4.5, 4.8, 1.6, 'cap', '26262e')]
for a0, a1, t, nm, col in parts:
    swatch('syr_' + nm, hexc(col))
    cube('syringe', (-t / 2, ey2 - t / 2, ez - a1), (t / 2, ey2 + t / 2, ez - a0), solid_faces('syr_' + nm), nm)

# ---------------------------------------------------------------- write
img = paint_swatches(paint())
# the Ecstasy weapon's texture: the same painting with no blood or needle holes (LobCorp's weapon is clean)
os.makedirs(os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'textures', 'entity'), exist_ok=True)
paint_swatches(paint(clean=True)).save(os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'textures', 'entity', 'ecstasy_weapon.png'))
os.makedirs(OUT, exist_ok=True)
img.save(os.path.join(OUT, 'dreaming_current.png'))
buf = io.BytesIO()
img.save(buf, 'PNG')
model = {
    'meta': {'format_version': '4.5', 'model_format': 'bedrock', 'box_uv': False},
    'name': 'dreaming_current', 'model_identifier': 'dreaming_current', 'visible_box': [2, 2.2, 1],
    'variable_placeholders': '', 'variable_placeholder_buttons': [], 'timeline_setups': [], 'unhandled_root_fields': {},
    'resolution': {'width': TEX, 'height': TEX},
    'elements': elements,
    'outliner': [groups['dreaming_current']],
    'textures': [{'path': '', 'name': 'dreaming_current.png', 'folder': 'block', 'namespace': '', 'id': '0', 'width': TEX, 'height': TEX,
                  'uv_width': TEX, 'uv_height': TEX, 'particle': False, 'use_as_default': False, 'layers_enabled': False,
                  'sync_to_project': '', 'render_mode': 'default', 'render_sides': 'auto', 'frame_time': 1, 'frame_order_type': 'loop',
                  'frame_order': '', 'frame_interpolate': False, 'visible': True, 'internal': True, 'saved': True, 'uuid': U(),
                  'source': 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()}],
}
import dreaming_anims
ANIMS = dreaming_anims.build()
model['animations'] = dreaming_anims.to_blockbench(ANIMS, {n: g['uuid'] for n, g in groups.items()}, U)

# ---- the mod's copy: a baked mesh (groups with pivots and per-face UV quads) + the animations, read by DreamingMesh
import struct
ASSETS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
CORNERS = {  # TL, TR, BR, BL seen from outside, as picks of from (0) / to (1); same table as preview_dreaming.py
    'north': [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)], 'south': [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)],
    'east': [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)], 'west': [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)],
    'up': [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)], 'down': [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)]}
by_id = {e['uuid']: e for e in elements}
flat = []


def flatten(g, parent):
    idx = len(flat)
    flat.append((g, parent))
    for ch in g['children']:
        if isinstance(ch, dict):
            flatten(ch, idx)


flatten(groups['dreaming_current'], -1)
blob = io.BytesIO()
blob.write(struct.pack('>iii', 0x44524D43, 1, len(flat)))
for g, parent in flat:
    quads = []
    for ch in g['children']:
        if isinstance(ch, dict):
            continue
        e = by_id[ch]
        f, t = e['from'], e['to']
        for fn, fd in e['faces'].items():
            u1, v1, u2, v2 = fd['uv']
            uvs = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
            q = []
            for (sx, sy, sz), (u, v) in zip(CORNERS[fn], uvs):
                q += [t[0] if sx else f[0], t[1] if sy else f[1], t[2] if sz else f[2], u / TEX, v / TEX]
            quads.append(q)
    name = g['name'].encode()
    blob.write(struct.pack('>H', len(name)) + name)
    blob.write(struct.pack('>i6f', parent, *g['origin'], *g['rotation']))
    blob.write(struct.pack('>i', len(quads)))
    for q in quads:
        blob.write(struct.pack('>20f', *q))
for sub in ('models/entity', 'animations', 'textures/entity'):
    os.makedirs(os.path.join(ASSETS, sub), exist_ok=True)
open(os.path.join(ASSETS, 'models', 'entity', 'dreaming_current.bin'), 'wb').write(blob.getvalue())
img.save(os.path.join(ASSETS, 'textures', 'entity', 'dreaming_current.png'))
anim_json = {n: {'length': a.length, 'loop': a.loop,
                 'bones': {b: {ch: [[t] + list(v) for t, v in ks] for ch, ks in chans.items()} for b, chans in a.bones.items()}}
             for n, a in ANIMS.items()}
json.dump(anim_json, open(os.path.join(ASSETS, 'animations', 'dreaming_current.json'), 'w'), separators=(',', ':'))
print('mod mesh', len(blob.getvalue()) // 1024, 'KiB')
json.dump(model, open(os.path.join(OUT, 'dreaming_current.bbmodel'), 'w'))
json.dump({k: sw_uv(k) for k in SW}, open(os.path.join(OUT, 'dreaming_swatches.json'), 'w'))

# the same as Bedrock geometry (Blockbench imports it by MCP); Blockbench flips x on import: pivot x and the x/y rotations negate
by_uuid = {e['uuid']: e for e in elements}
bones = []


def walk(g, parent):
    rx, ry, rz = g['rotation']
    bone = {'name': g['name'], 'pivot': [-g['origin'][0], g['origin'][1], g['origin'][2]], 'cubes': []}
    if parent:
        bone['parent'] = parent
    if any(g['rotation']):
        bone['rotation'] = [-rx, -ry, rz]
    for ch in g['children']:
        if isinstance(ch, dict):
            continue
        e = by_uuid[ch]
        f, t = e['from'], e['to']
        uv = {}
        for fn, fd in e['faces'].items():
            u1, v1, u2, v2 = fd['uv']
            uv[fn] = {'uv': [u1, v1], 'uv_size': [u2 - u1, v2 - v1]}
        bone['cubes'].append({'origin': [-t[0], f[1], f[2]], 'size': [t[0] - f[0], t[1] - f[1], t[2] - f[2]], 'uv': uv})
    bones.append(bone)
    for ch in g['children']:
        if isinstance(ch, dict):
            walk(ch, g['name'])


walk(groups['dreaming_current'], None)
geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
    'description': {'identifier': 'geometry.dreaming_current', 'texture_width': TEX, 'texture_height': TEX,
                    'visible_bounds_width': 3, 'visible_bounds_height': 3, 'visible_bounds_offset': [0, 1, 0]},
    'bones': bones}]}
json.dump(geo, open(os.path.join(OUT, 'dreaming_current.geo.json'), 'w'))
print('cubes', len(elements), 'groups', len(groups))
