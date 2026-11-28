"""Der Fluchschütze (Fell Bullet): his body, cloak and rifle, and the sheets they're painted on, from one spec.

Built by hand after the user's turnaround (FRONT / SIDE / BACK / 3D VIEW / WEAPON PROP) at its own scale (10 picture px per
unit, 42 units tall) and palette; his head is living fire, drawn by FluchschutzeFlames (this only paints its ember core and
the flame strip it scrolls).

    python tools/gen_fluchschutze.py [--preview DIR]

Writes:
  textures/entity/fluchschutze/fluchschutze.png       body sheet, 256x256 (2 px per unit; LayerDefinition 128x128)
  textures/entity/fluchschutze/fluchschutze_flame.png the flame strip, 128x256, tiles vertically (8 columns of 16 px)
  client/abno/FluchschutzeMesh.java                   GENERATED LayerDefinition
Model space is Minecraft's: y down, the floor at 24, -z his front, -x his right.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..")
TEX_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "projectminecraft", "textures", "entity", "fluchschutze")
JAVA = os.path.join(ROOT, "src", "main", "java", "com", "slop", "projectminecraft", "client", "abno", "FluchschutzeMesh.java")
SHEET, PX = 256, 2

PARTS = []


def part(name, parent, pivot, rot=(0, 0, 0), boxes=()):
    PARTS.append({"name": name, "parent": parent, "pivot": tuple(pivot), "rot": tuple(rot), "boxes": list(boxes)})


def b(x, y, z, w, h, d, mat, **kw):
    return dict(o=(x, y, z), s=(w, h, d), mat=mat, **kw)


def find(name):
    return next(p for p in PARTS if p["name"] == name)


# ------------------------------------------------------------------------------------------------------------ the body
# As tall and slim as Der Freischütz (he's its Aberration): the floor at 24, hips at 3, shoulders at -10, the collar to
# -14.5, the ember core's crown at -22; the fire rises past -27. The turnaround's colours and parts on that build, and the
# game art's long coat-like cloak to below the knee.
for side, sx in (("right", -1), ("left", 1)):
    part(side + "_leg", None, (1.95 * sx, 3, 0), boxes=[
        b(-1.85, 0, -1.95, 3.7, 21, 3.9, "leg"),
        b(-1.95, 19.0, -2.95, 3.9, 2, 1.1, "boot"),
    ])

part("body", None, (0, 3, 0), boxes=[
    b(-4.4, -13, -2.4, 8.8, 13, 4.8, "jacket"),
    b(-4.6, -2.25, -2.6, 9.2, 4.75, 5.2, "skirt"),             # the jacket's hem over the hips
    b(-4.6, -5.0, -2.6, 9.2, 1.3, 5.2, "belt"),
    b(-4.15, -5.9, -3.6, 1.6, 2.6, 1.05, "pouch"),
    b(-2.4, -5.9, -3.6, 1.6, 2.6, 1.05, "pouch"),
    b(-0.55, -5.35, -2.9, 1.1, 1.6, 0.4, "buckle"),
    b(0.8, -5.9, -3.6, 1.6, 2.6, 1.05, "pouch"),
    b(2.55, -5.9, -3.6, 1.6, 2.6, 1.05, "pouch"),
    b(-1.85, -8.9, -2.65, 0.45, 3.4, 0.3, "strap"),            # the suspenders up from the pouches
    b(1.4, -8.9, -2.65, 0.45, 3.4, 0.3, "strap"),
])
# the tall collar: part of the coat, not a tube set on it. Its cloth rises off the mantle at the shoulders, wide at the
# bottom, and narrows up to his neck in one slanted line (the game art): a lower tier of the cloak's cloth leaning in off
# the yoke, an upper tier leaning in less and wrapping the fire's base, torn ragged at the rim (it stirs in the renderer).
# Inside, the stump of his neck glows like coals.
part("collar", "body", (0, -13, 0), boxes=[
    b(-2.6, -1.4, -2.6, 5.2, 0.6, 5.2, "ember"),
])
COLLAR_FLAPS = 10
for i in range(COLLAR_FLAPS):
    a = i / COLLAR_FLAPS * 2 * math.pi
    back = max(0.0, -math.cos(a))  # 0 at his front and sides, 1 behind
    up_h = 1.8 + 1.6 * (1 - math.cos(a)) / 2 + 0.25 * ((i * 7) % 3)  # low under his eyes, high behind, uneven
    lean = -0.25 - 0.1 * abs(math.sin(a))                              # in off the shoulders, more at the sides
    lower = lean + 0.24 * back                                        # one slope...
    upper = lean + 0.59 * back                                        # ...carried on up; behind it flares back with the fire
    # rooted down in the mantle, inside the body's depth, so the cloak's cloth runs straight on up into it
    part(f"collar_flap{i}", "collar", (math.sin(a) * 5.0, 1.4, -math.cos(a) * 3.9), rot=(lower, -a, 0), boxes=[
        b(-1.7, -3.6, -0.15, 3.4, 3.8, 0.3, "cloak_collar"),
    ])
    part(f"collar_flap{i}_top", f"collar_flap{i}", (0, -3.5, 0), rot=(upper - lower, 0, 0), boxes=[
        b(-1.6, -up_h, -0.15, 3.2, up_h, 0.3, "rag_collar", rag=0.3, top=True),
    ])
# the head: nothing solid, only fire; FlameLayer draws it and his eyes on its face
part("head", "body", (0, -16.2, 0), boxes=[])
# arms: upper arm and forearm (elbows), the gloves; posed onto the rifle below
for side, sx in (("right", -1), ("left", 1)):
    part(side + "_arm", "body", (4.0 * sx, -11.6, 0), boxes=[
        b(-1.5, 0, -1.5, 3.0, 8.0, 3.0, "sleeve"),
    ])
    part(side + "_forearm", side + "_arm", (0, 7.5, 0), boxes=[
        b(-1.4, 0, -1.4, 2.8, 4.25, 2.8, "sleeve"),
        b(-1.5, 4.25, -1.5, 3.0, 2.75, 3.0, "glove"),
        b(-1.2, 6.75, -1.7, 2.4, 1.0, 1.4, "glove"),               # the fingers curled round
    ])

# the cloak: a yoke round the collar, the mantle sloping off each shoulder over the arm, the front draped over the chest
# with a torn hem (open below), long torn wings at the sides folding round the front, and the back hanging in three pieces
# to below the knee, flaring behind
part("cloak", "body", (0, -13, 0), boxes=[
    b(-4.1, -0.5, -3.55, 8.2, 2.4, 7.3, "cloak_yoke"),
])
for side, sx in (("right", -1), ("left", 1)):
    part(f"mantle_{side}", "cloak", (2.6 * sx, -0.2, 0), rot=(0, 0, 0.55 * sx), boxes=[
        b(-6.0 if sx < 0 else 0, -0.5, -3.75, 6.0, 2.7, 7.6, "cloak_mantle", flip=sx < 0),
    ])
    part(f"drape_{side}", "cloak", (0, 1.0, -3.75), rot=(-0.05, 0, 0), boxes=[
        b(-6.5 if sx < 0 else -0.25, 0, -0.35, 6.75, 7.5 if sx < 0 else 6.5, 0.7, "rag_front", rag=0.45, flip=sx < 0),
    ])
    part(f"wing_{side}", f"mantle_{side}", (5.65 * sx, 1.55, 0.2), rot=(0, 0, -0.66 * sx), boxes=[
        b(-0.35, 0, -3.6, 0.7, 10.0, 7.2, "cloak_side", flip=sx < 0),
    ])
    part(f"wing_{side}_low", f"wing_{side}", (0, 10.0, 0), rot=(0, 0, -0.04 * sx), boxes=[
        b(-0.35, 0, -3.6, 0.7, 9.0, 7.2, "rag_side", rag=0.65, flip=sx < 0),
    ])
    part(f"fold_{side}", f"wing_{side}", (0, 0.5, -3.6), rot=(0, -0.7 * sx, 0), boxes=[
        b(-2.6 if sx > 0 else 0, 0, -0.35, 2.6, 16.0, 0.7, "rag_side", rag=0.45, flip=sx < 0),
    ])
part("cape", "cloak", (0, 1.2, 3.65), rot=(0.09, 0, 0), boxes=[
    b(-6.25, 0, -0.35, 12.5, 9.0, 0.7, "cloak_back"),
])
part("cape_mid", "cape", (0, 8.75, 0), rot=(0.05, 0, 0), boxes=[
    b(-6.5, 0, -0.35, 13.0, 9.0, 0.7, "cloak_back", v0=9.0),
])
part("cape_low", "cape_mid", (0, 8.75, 0), rot=(0.05, 0, 0), boxes=[
    b(-6.75, 0, -0.35, 13.5, 10.0, 0.7, "rag_back", rag=0.55, v0=18),
])

# the rifle, a Lee-Enfield (the WEAPON PROP): along its own -z to the muzzle, up is -y. 28 units, butt to muzzle.
part("rifle", "body", (0, 0, 0), boxes=[
    b(-1.05, -1.2, 6.0, 2.1, 3.6, 4.5, "wood"),           # the butt
    b(-1.1, -1.25, 10.5, 2.2, 3.7, 0.4, "metal"),         # butt plate
    b(-0.8, -0.9, 2.5, 1.6, 2.3, 3.5, "wood"),            # the wrist, rising into the butt
    b(-0.4, 1.0, 3.5, 0.8, 1.3, 1.0, "metal"),            # trigger guard
    b(-0.85, -1.15, -2.5, 1.7, 1.9, 5.0, "metal"),        # receiver
    b(-0.7, 0.75, -2.0, 1.4, 1.6, 2.25, "metal"),         # magazine
    b(-0.45, -1.8, -2.25, 0.9, 0.65, 1.25, "metal"),      # rear sight
    b(-0.85, -0.75, -13.0, 1.7, 1.9, 10.5, "wood"),       # fore-end
    b(-0.65, -1.3, -12.5, 1.3, 0.55, 9.5, "wood_dark"),   # handguard
    b(-0.95, -1.4, -7.75, 1.9, 2.7, 0.5, "metal"),        # bands
    b(-0.95, -1.4, -12.75, 1.9, 2.7, 0.5, "metal"),
    b(-0.75, -1.3, -14.5, 1.5, 2.1, 1.5, "metal"),        # nose cap
    b(-0.35, -1.0, -16.5, 0.7, 0.7, 2.0, "metal"),        # muzzle
    b(-0.55, -1.85, -15.75, 1.1, 0.6, 0.6, "metal"),      # front sight ears
])
part("bolt", "rifle", (-0.85, -0.7, 0.75), boxes=[
    b(-1.6, -0.25, -0.25, 1.6, 0.5, 0.5, "metal"),
    b(-2.3, -0.45, -0.45, 0.9, 0.9, 0.9, "metal"),
])


# ------------------------------------------------------------------------------------------- the idle pose (3D VIEW)
def rotm(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def euler_zyx(R):
    y = math.asin(max(-1.0, min(1.0, -R[2, 0])))
    return (math.atan2(R[2, 1], R[2, 2]), y, math.atan2(R[1, 0], R[0, 0]))


def frame(axis_vec, along, up_hint):
    f = np.array(axis_vec, float)
    f /= np.linalg.norm(f)
    u = np.array(up_hint, float)
    u = u - f * (u @ f)
    u /= np.linalg.norm(u)
    if along == "-z":
        cols = {"x": np.cross(-u, -f), "y": -u, "z": -f}
    else:
        cols = {"x": np.cross(f, -u), "y": f, "z": -u}
    return np.column_stack([cols["x"], cols["y"], cols["z"]])


def body_point(name, local):
    p = find(name)
    return rotm(*p["rot"]) @ np.array(local, float) + np.array(p["pivot"], float)


UPPER, FORE = 7.5, 6.75
POSES = {}


def pose(name, rifle_dir, right_hand, grips, up_hint=(0, -1, -0.5), elbows=(1.0, 0.5, 0.4)):
    """Rifle along rifle_dir with its wrist (z 3) in his right hand; both arms reach their grips (two-bone)."""
    R = frame(rifle_dir, "-z", up_hint)
    rifle_rot = euler_zyx(R)
    rifle_piv = tuple(np.array(right_hand) - R @ np.array([0, 0.6, 3.0]))
    out = {"rifle": (rifle_piv, rifle_rot)}
    saved = find("rifle")["pivot"], find("rifle")["rot"]
    find("rifle")["pivot"], find("rifle")["rot"] = rifle_piv, rifle_rot
    for side, sx, grip in (("right", -1, grips[0]), ("left", 1, grips[1])):
        S = np.array(find(side + "_arm")["pivot"], float)
        T = body_point("rifle", grip)
        d = T - S
        dist = min(float(np.linalg.norm(d)), UPPER + FORE - 0.05)
        dn = d / np.linalg.norm(d)
        pole = np.array([sx * elbows[0], elbows[1], elbows[2]])
        pole = pole - dn * (pole @ dn)
        pole /= np.linalg.norm(pole)
        ang = math.acos(max(-1.0, min(1.0, (UPPER ** 2 + dist ** 2 - FORE ** 2) / (2 * UPPER * dist))))
        E = S + UPPER * (math.cos(ang) * dn + math.sin(ang) * pole)
        Ru = frame(E - S, "+y", (0, 0.2, -1))
        Rf = Ru.T @ frame(S + dn * dist - E, "+y", (0, 0.2, -1))
        out[side + "_arm"] = euler_zyx(Ru)
        out[side + "_forearm"] = euler_zyx(Rf)
        out[side + "_reach"] = float(np.linalg.norm(d))
    find("rifle")["pivot"], find("rifle")["rot"] = saved
    POSES[name] = out


# idle (the 3D VIEW and the Limbus idle): slung across him, butt by his right ribs, muzzle down past his left knee
pose("idle", (0.72, 0.40, -0.57), (-3.0, -4.2, -3.9), ((0, 0.7, 3.0), (0, 0.7, -3.0)))
# aim: shouldered, the butt in his right shoulder, levelled straight ahead along his gaze
pose("aim", (0.0, 0.0, -1.0), (-1.8, -10.4, -3.6), ((0, 0.7, 3.0), (0, 0.7, -3.5)), elbows=(1.0, 0.9, 0.2))
idle = POSES["idle"]
find("rifle")["pivot"], find("rifle")["rot"] = idle["rifle"]
for k in ("right_arm", "right_forearm", "left_arm", "left_forearm"):
    find(k)["rot"] = idle[k]

# ------------------------------------------------------------------------------------------------------------ palette
def hexc(s):
    s = s.lstrip("#")
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


C = {k: hexc(v) for k, v in dict(
    # the turnaround's colours
    em0="1a0305", em1="2b060a", em2="3d0a0f", em3="521016", em4="66161c",
    fl0="2a0407", fl1="420810", fl2="5c0d15", fl3="77131b", fl4="961d24", fl5="b0292c",
    sl0="cfcbc2", sl1="f2f0ea", sl2="ffffff",
    cl0="1c1b15", cl1="25231b", cl2="2f2d22", cl3="3a382b", cl4="474434", cl5="56523f",
    co0="17160f", co1="201f18", co2="2a2920", co3="36342a",
    kh0="25221a", kh1="322e23", kh2="3f3a2c", kh3="4d4735", kh4="5d5640", kh5="6c654b",
    le0="22160d", le1="35231a", le2="4a3020", le3="5e3f29", le4="74513a",
    me0="18181a", me1="242528", me2="323439", me3="45484e", me4="6a6e75",
    bo0="121210", bo1="1b1a18", bo2="252422", bo3="34332f", bo4="45433e",
    gl0="141311", gl1="1c1b18", gl2="27251f",
    wo0="3b2414", wo1="53351f", wo2="6a4529", wo3="7f5633", wo4="94683f",
).items()}

tex = np.zeros((SHEET, SHEET, 4), np.float32)
glow = np.zeros((SHEET, SHEET, 4), np.float32)


def mix(a, c, t):
    return a * (1 - t) + c * t


def faces_of(box, u, v):
    w, h, d = (round(s * PX) for s in box["s"])
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def fill(rect, arr, alpha=None, img=None):
    x, y, w, h = rect
    if w <= 0 or h <= 0:
        return
    img = tex if img is None else img
    img[y:y + h, x:x + w, :3] = np.clip(arr[:h, :w], 0, 255)
    img[y:y + h, x:x + w, 3] = 255 if alpha is None else alpha[:h, :w]


def camo(w, h, rng, base, tones, cell=2, density=0.55, ox=0, oy=0):
    """Blocky woodland camo like the turnaround's: blobs of a few tones on a grid of 2 px cells, smoothed into clumps."""
    gw, gh = (w + cell - 1) // cell + 2, (h + cell - 1) // cell + 2
    field = rng.random((gh, gw))
    for _ in range(2):
        field = (field + np.roll(field, 1, 0) + np.roll(field, -1, 0) + np.roll(field, 1, 1) + np.roll(field, -1, 1)) / 5
    lo, hi = field.min(), field.max()
    field = (field - lo) / max(1e-6, hi - lo)
    pal = [base] + tones
    idx = np.clip((field * len(pal) * density + (1 - density) * len(pal) / 2).astype(int), 0, len(pal) - 1)
    out = np.stack(pal)[idx].repeat(cell, 0).repeat(cell, 1)[1:h + 1, 1:w + 1]
    return out.astype(np.float32)


def shade(arr, k, top=0.08, bottom=0.18):
    """Light from above: side faces a touch lighter at the top, darker at the foot."""
    h = arr.shape[0]
    if h > 1 and k not in ("top", "bottom"):
        g = np.linspace(1 + top, 1 - bottom, h)[:, None, None]
        arr = arr * g
    if k == "top":
        arr = arr * 1.08
    if k == "bottom":
        arr = arr * 0.6
    return arr


def outline(arr, col, k, sides=True):
    """The turnaround's dark ink edge round each face."""
    if arr.shape[0] > 2 and arr.shape[1] > 2 and sides:
        arr[0, :] = mix(arr[0, :], col, 0.55)
        arr[-1, :] = mix(arr[-1, :], col, 0.7)
        arr[:, 0] = mix(arr[:, 0], col, 0.5)
        arr[:, -1] = mix(arr[:, -1], col, 0.5)
    return arr


def rag_profile(n, depth, rng):
    p = np.zeros(n, int)
    x = 0
    while x < n:
        tw = int(rng.integers(3, 10))
        dep = int(rng.uniform(0.3, 1.0) * depth)
        peak = int(rng.integers(0, tw))
        for i in range(tw):
            if x + i < n:
                p[x + i] = int(dep * (abs(i - peak) / max(1, max(peak, tw - 1 - peak))) ** 0.8)
        x += tw
    return np.clip(p, 0, depth)


def cloak_cloth(w, h, rng, kind, k, v0=0.0):
    """The cloak: dark olive with the turnaround's long diagonal streaks of lighter and darker cloth (the front runs down
    to his left, the back has V folds pointing down), worn flecks, an inked edge."""
    base = np.tile(C["cl2"], (h, w, 1)).astype(np.float32)
    yy, xx = np.mgrid[0:h, 0:w]
    yy = yy + v0 * PX
    if kind == "back":
        cx = w / 2
        t = (yy - np.abs(xx - cx) * 0.55) / 7.0
    elif kind == "front":
        t = (yy + xx * 0.6) / 6.0
    else:
        t = (yy + xx * 0.25) / 6.5
    band = np.sin(t * math.pi + rng.uniform(0, 6)) + 0.6 * np.sin(t * 2.3 + rng.uniform(0, 6))
    noise = rng.random(((h + 3) // 4, (w + 3) // 4)).repeat(4, 0).repeat(4, 1)[:h, :w]
    s = band + (noise - 0.5) * 0.9
    base[s > 0.9] = C["cl4"]
    base[(s > 0.35) & (s <= 0.9)] = C["cl3"]
    base[s < -0.9] = C["cl1"]
    base[s < -1.35] = C["cl0"]
    fl = rng.random((h, w))
    base[fl > 0.985] = C["cl5"]
    return base


def flame_field(w, h, rng):
    t = np.linspace(0.8, 0.2, h)[:, None] * np.ones((1, w))
    m = rng.random(((h + 1) // 2, (w + 1) // 2)).repeat(2, 0).repeat(2, 1)[:h, :w]
    t = t + (m - 0.5) * 0.5
    pal = [C["em0"], C["em1"], C["em2"], C["em3"], C["em4"]]
    return np.stack(pal)[np.clip((t * len(pal)).astype(int), 0, len(pal) - 1)].astype(np.float32)


def paint_box(box, u, v):
    mat = box["mat"]
    F = faces_of(box, u, v)
    rng = np.random.default_rng(u * 1000 + v + 7)
    for k, r in F.items():
        x, y, w, h = r
        if w <= 0 or h <= 0:
            continue
        a = None
        if mat == "ember":
            arr = flame_field(w, h, rng)
        elif mat == "slash":
            arr = np.tile(C["sl1"], (h, w, 1))
            if k == "front":
                arr[:, :] = C["sl1"]
                arr[:, w // 2:w // 2 + 1] = C["sl2"]
            else:
                arr[:, :] = C["sl0"]
            fill(r, np.tile(C["sl2"] if k == "front" else C["sl1"], (h, w, 1)), img=glow)
        elif mat in ("leg",):
            arr = camo(w, h, rng, C["kh2"], [C["kh1"], C["kh3"], C["kh0"], C["kh4"]])
            if k not in ("top", "bottom"):
                bt = int(7 * PX)  # the boots up the shin, two lighter bands (puttees)
                arr[h - bt:] = C["bo1"]
                arr[h - bt:h - bt + 1] = C["bo3"]
                for yy in (h - bt + 3, h - bt + 4, h - bt + 8, h - bt + 9):
                    if yy < h - 3:
                        arr[yy] = C["bo3"]
                arr[h - 3:] = C["bo0"]
                arr[h - bt - 1:h - bt] = C["kh0"]
                arr = shade(arr, k, 0.05, 0.1)
                arr = outline(arr, C["bo0"], k)
            elif k == "bottom":
                arr[:] = C["bo0"]
        elif mat == "boot":
            arr = np.tile(C["bo1"], (h, w, 1)).astype(np.float32)
            arr = shade(arr, k)
            arr = outline(arr, C["bo0"], k)
        elif mat in ("jacket", "skirt", "sleeve"):
            arr = camo(w, h, rng, C["kh3"], [C["kh2"], C["kh4"], C["kh1"], C["kh5"]])
            if mat == "jacket" and k == "front":
                cx = w // 2
                arr[:, cx - 1:cx + 1] = mix(arr[:, cx - 1:cx + 1], C["kh0"], 0.7)  # the placket
                for yy in range(6, h - 4, 7):
                    arr[yy:yy + 1, cx - 1:cx + 1] = C["me2"]                          # buttons
            if mat == "skirt" and k == "front":
                cx = w // 2
                arr[:, cx - 1:cx + 1] = C["kh0"]
            if mat == "sleeve" and k not in ("top", "bottom"):
                arr[-1:] = C["kh1"]
            arr = shade(arr, k)
            arr = outline(arr, C["kh0"], k)
        elif mat == "belt":
            arr = np.tile(C["le1"], (h, w, 1)).astype(np.float32)
            arr[:1] = C["le2"]
            arr[-1:] = C["le0"]
        elif mat == "pouch":
            arr = np.tile(C["le2"], (h, w, 1)).astype(np.float32)
            if k == "front":
                fh = max(2, int(h * 0.38))
                arr[:fh] = C["le3"]
                arr[fh] = C["le0"]
                arr[fh - 1, w // 2 - 1:w // 2 + 1] = C["me4"]   # the press stud
                arr[fh + 1:, :1] = C["le1"]
                arr[fh + 1:, -1:] = C["le1"]
                arr[-1:] = C["le0"]
            elif k == "top":
                arr[:] = C["le4"]
            else:
                arr[:] = C["le1"]
            arr = outline(arr, C["le0"], k, sides=k == "front")
        elif mat == "buckle":
            arr = np.tile(C["me3"], (h, w, 1)).astype(np.float32)
            if k == "front" and h > 2 and w > 2:
                arr[0] = C["me4"]
                arr[1:-1, 1:-1] = C["me1"]
        elif mat == "strap":
            arr = np.tile(C["le1"], (h, w, 1)).astype(np.float32)
        elif mat == "cloak_collar":
            if k == "back":
                arr = np.tile(C["co0"], (h, w, 1)).astype(np.float32)
                arr = mix(arr, C["fl1"], np.linspace(0.0, 0.3, h)[:, None, None])
            else:
                arr = cloak_cloth(w, h, rng, "front", k)
                arr = shade(arr, k, 0.06, 0.12)
        elif mat == "rag_collar":
            if k == "back":  # the inner side, toward the fire
                arr = np.tile(C["co0"], (h, w, 1)).astype(np.float32)
                for xx in range(0, w, 3):
                    arr[:, xx] = C["co1"]
                arr = mix(arr, C["fl2"], np.linspace(0.05, 0.55, h)[:, None, None])
            else:
                arr = cloak_cloth(w, h, rng, "side", k)
                for xx in range(1, w, 4):  # vertical folds
                    arr[:, xx] = mix(arr[:, xx], C["cl0"], 0.6)
                    if xx + 1 < w:
                        arr[:, xx + 1] = mix(arr[:, xx + 1], C["cl4"], 0.3)
                arr = shade(arr, k, 0.1, 0.15)
        elif mat == "collar_wall":
            arr = np.tile(C["co1"], (h, w, 1)).astype(np.float32)
            if k not in ("top", "bottom"):
                for yy in range(2, h, 3):
                    arr[yy] = C["co0"]
                arr[:1] = C["co3"]
                # the fire's glow on the walls, strongest low down inside
                glowk = np.linspace(0.0, 0.35, h)[:, None, None]
                arr = mix(arr, C["fl2"], glowk)
            if k == "top":
                arr[:] = C["co3"]
            arr = outline(arr, C["co0"], k)
        elif mat in ("collar", "collar_top"):
            arr = np.tile(C["co1"], (h, w, 1)).astype(np.float32)
            if k not in ("top", "bottom"):
                for yy in range(1, h, 3):
                    arr[yy] = C["co0"]
                if mat == "collar_top":
                    arr[:1] = C["co3"]
                    arr[1:2] = C["co2"]
            if k == "top":
                arr[:] = C["co2"]
                arr[1:-1, 1:-1] = C["co0"] if mat == "collar_top" else C["co2"]
            arr = outline(arr, C["co0"], k)
        elif mat == "glove":
            arr = np.tile(C["gl1"], (h, w, 1)).astype(np.float32)
            if k not in ("top", "bottom") and h > 2:
                arr[:1] = C["gl2"]
                for xx in range(1, w, 3):
                    arr[1:, xx] = C["gl0"]
            arr = shade(arr, k)
        elif mat in ("wood", "wood_dark"):
            base = C["wo2"] if mat == "wood" else C["wo1"]
            arr = np.tile(base, (h, w, 1)).astype(np.float32)
            along_w = k in ("right", "left")
            n = h if along_w else w
            tones = [C["wo1"], C["wo2"], C["wo3"], C["wo2"], C["wo3"]] if mat == "wood" else [C["wo0"], C["wo1"], C["wo1"]]
            for i in range(n):
                tone = tones[rng.integers(0, len(tones))]
                if along_w:
                    arr[i, :] = tone
                else:
                    arr[:, i] = tone
            if k == "top":
                arr = mix(arr, C["wo4"], 0.3)
            arr = outline(arr, C["wo0"], k)
        elif mat == "metal":
            arr = np.tile(C["me1"], (h, w, 1)).astype(np.float32)
            if k == "top":
                arr[:] = C["me2"]
            arr[:1] = mix(arr[:1], C["me3"], 0.7)
            arr = outline(arr, C["me0"], k)
        elif mat.startswith("cloak") or mat.startswith("rag"):
            kind = "back" if mat.endswith("back") else ("front" if mat.endswith("front") or mat in ("cloak_mantle", "cloak_yoke") else "side")
            arr = cloak_cloth(w, h, rng, kind if k in ("front", "back", "top") else "side", k, box.get("v0", 0.0))
            if box.get("flip"):
                arr = arr[:, ::-1]
            arr = shade(arr, k, 0.06, 0.12)
            if k in ("front", "back") and mat in ("cloak_mantle", "cloak_yoke"):
                arr = outline(arr, C["cl0"], k)
        else:
            raise ValueError(mat)
        fill(r, arr, a)
    if mat.startswith("rag"):
        torn(box, F, np.random.default_rng(u * 31 + v))


def torn(box, F, rng):
    W, H, D = (round(s * PX) for s in box["s"])
    big = ("front", "back") if W >= D else ("right", "left")
    n = W if big[0] == "front" else D
    depth = int(round(H * box.get("rag", 0.4)))
    prof = rag_profile(n, depth, rng)
    holes = [(int(rng.integers(1, max(2, n - 2))), int(rng.integers(H // 5, max(H // 5 + 1, H - depth - 1))), int(rng.integers(1, 3)))
             for _ in range(max(1, n * H // 220))]
    if box.get("top"):
        holes = [(hx, H - 1 - hy, hl) for hx, hy, hl in holes]

    top = box.get("top", False)

    def cut(rect, profile, mirror):
        x, y, w, h = rect
        if w <= 0 or h <= 0:
            return
        for c in range(w):
            p = profile[c] if len(profile) == w else profile[0]
            if top:
                if p > 0:
                    tex[y:y + p, x + c, 3] = 0
                yy = y + p
            else:
                if p > 0:
                    tex[y + h - p:y + h, x + c, 3] = 0
                yy = y + h - p - 1
            if 0 <= yy - y < h:
                tex[yy, x + c, :3] *= 0.6
        if len(profile) == w:
            for hx, hy, hl in holes:
                hx2 = (w - 1 - hx) if mirror else hx
                if 0 <= hx2 < w:
                    tex[y + hy:y + hy + hl, x + hx2, 3] = 0

    if big[0] == "front":
        cut(F["front"], prof, False)
        cut(F["back"], prof[::-1], True)
        cut(F["right"], [prof[0]], False)
        cut(F["left"], [prof[-1]], False)
    else:
        cut(F["right"], prof, False)
        cut(F["left"], prof[::-1], True)
        cut(F["front"], [prof[-1]], False)
        cut(F["back"], [prof[0]], False)
    x, y, w, h = F["top" if top else "bottom"]
    tex[y:y + h, x:x + w, 3] = 0


def flame_sheet():
    """The flame strip FluchschutzeFlames scrolls up each tongue: 8 columns of 16 px, tiling top to bottom. Dark crimson
    tongues with hot red edges and darker hearts, ragged holes at the sides (cut out), like the Limbus sprite's fire."""
    W, H = 128, 256
    out = np.zeros((H, W, 4), np.float32)
    rng = np.random.default_rng(863)
    yy = np.arange(H)
    for col in range(8):
        x0 = col * 16
        # a few wavy streaks per column, periodic in y so it tiles
        ph = rng.uniform(0, 2 * math.pi, 4)
        fr = rng.integers(1, 4, 4)
        for x in range(16):
            u = (x + 0.5) / 16  # 0..1 across
            edge = abs(u - 0.5) * 2  # 0 middle, 1 edge
            wob = sum(np.sin(2 * math.pi * fr[i] * yy / H + ph[i] + u * 3) for i in range(4)) / 4
            heat = 1 - edge * 0.9 + wob * 0.35
            # cut-outs: the sides fray into separate licks
            cut = edge + 0.35 * np.sin(2 * math.pi * (fr[0] + 2) * yy / H + ph[1] + x * 0.7) > 0.92
            col_rgb = np.where(heat[:, None] > 1.05, C["fl4"], np.where(heat[:, None] > 0.8, C["fl3"],
                               np.where(heat[:, None] > 0.5, C["fl2"], np.where(heat[:, None] > 0.25, C["fl1"], C["fl0"]))))
            # a bright rim just inside the frayed edge
            rim = (~cut) & (edge + 0.35 * np.sin(2 * math.pi * (fr[0] + 2) * yy / H + ph[1] + x * 0.7) > 0.72)
            col_rgb = np.where(rim[:, None], C["fl3"], col_rgb)
            out[:, x0 + x, :3] = col_rgb
            out[:, x0 + x, 3] = np.where(cut, 0, 255)
            if col == 7:
                # the eyes' trailing wisps: white fire, a bright core fading to grey edges
                hv = np.clip(heat, 0, 1.2)[:, None]
                out[:, x0 + x, :3] = np.where(hv > 0.8, np.array([255, 255, 255.]), np.where(hv > 0.5, np.array([226, 224, 220.]), np.array([150, 146, 142.])))
        # chunky 2 px pixel look
        blk = out[:, x0:x0 + 16]
        out[:, x0:x0 + 16] = blk[::2, ::2].repeat(2, 0).repeat(2, 1)
    return out


# ------------------------------------------------------------------------------------------------------- pack, output
def pack():
    boxes = [(p, bx) for p in PARTS for bx in p["boxes"]]
    order = sorted(boxes, key=lambda pb: -(round(pb[1]["s"][1] * PX) + round(pb[1]["s"][2] * PX)))
    x = y = shelf = 0
    for p, bx in order:
        w, h, d = (round(s * PX) for s in bx["s"])
        nw, nh = 2 * d + 2 * w, d + h
        nw += nw % 2
        nh += nh % 2
        if x + nw > SHEET:
            x, y, shelf = 0, y + shelf, 0
        if y + nh > SHEET:
            raise SystemExit("sheet full")
        bx["uv"] = (x, y)
        x += nw
        shelf = max(shelf, nh)
    return y + shelf


def fmt(f):
    s = ("%.4f" % f).rstrip("0").rstrip(".")
    return (s if s not in ("-0", "") else "0") + "f"


def write_java():
    kids = {}
    for p in PARTS:
        kids.setdefault(p["parent"], []).append(p)
    out = ["package com.slop.projectminecraft.client.abno;\n",
           "import net.minecraft.client.model.geom.PartPose;",
           "import net.minecraft.client.model.geom.builders.CubeListBuilder;",
           "import net.minecraft.client.model.geom.builders.LayerDefinition;",
           "import net.minecraft.client.model.geom.builders.MeshDefinition;",
           "import net.minecraft.client.model.geom.builders.PartDefinition;\n",
           "/** GENERATED by tools/gen_fluchschutze.py (edit the spec there). Der Fluchschütze's body, cloak and rifle; sheet 128x128 at 2x. */",
           "public final class FluchschutzeMesh {",
           "    private FluchschutzeMesh() {\n    }\n"]
    # the poses the renderer blends between: {pivot x, y, z, rot x, y, z} per part
    for name, pz in POSES.items():
        for k in ("rifle", "right_arm", "right_forearm", "left_arm", "left_forearm"):
            if k == "rifle":
                (px_, py_, pz_), r = pz["rifle"]
                vals = [px_, py_, pz_, *r]
            else:
                vals = [0, 0, 0, *pz[k]]
            const = f"{name.upper()}_{k.upper()}"
            out.append(f"    static final float[] {const} = {{{', '.join(fmt(v) for v in vals)}}};")
    out.append("")
    out.append("    public static LayerDefinition create() {")
    out.append("        MeshDefinition mesh = new MeshDefinition();")
    out.append("        PartDefinition root = mesh.getRoot();")

    def emit(p, parent_var):
        var = "p_" + p["name"]
        cubes = "CubeListBuilder.create()"
        for bx in p["boxes"]:
            u, v = bx["uv"]
            o, s = bx["o"], bx["s"]
            cubes += f"\n                .texOffs({u // PX}, {v // PX}).addBox({fmt(o[0])}, {fmt(o[1])}, {fmt(o[2])}, {fmt(s[0])}, {fmt(s[1])}, {fmt(s[2])})"
        pv, r = p["pivot"], p["rot"]
        pose_ = f"PartPose.offsetAndRotation({fmt(pv[0])}, {fmt(pv[1])}, {fmt(pv[2])}, {fmt(r[0])}, {fmt(r[1])}, {fmt(r[2])})"
        decl = f"        PartDefinition {var} = " if p["name"] in kids else "        "
        out.append(f"{decl}{parent_var}.addOrReplaceChild(\"{p['name']}\", {cubes}, {pose_});")
        for c in kids.get(p["name"], []):
            emit(c, var)

    for p in kids[None]:
        emit(p, "root")
    out += ["        return LayerDefinition.create(mesh, 128, 128);", "    }", "}"]
    with open(JAVA, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out) + "\n")


def world_transforms():
    by = {p["name"]: p for p in PARTS}
    cache = {}

    def get(n):
        if n in cache:
            return cache[n]
        p = by[n]
        R, T = rotm(*p["rot"]), np.array(p["pivot"], float)
        if p["parent"]:
            PR, PT = get(p["parent"])
            R, T = PR @ R, PR @ T + PT
        cache[n] = (R, T)
        return cache[n]

    return {p["name"]: get(p["name"]) for p in PARTS}


def preview(outdir, img, gimg):
    T = world_transforms()
    corner = {"front": [(0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)], "back": [(1, 0, 1), (0, 0, 1), (0, 1, 1), (1, 1, 1)],
              "right": [(0, 0, 1), (0, 0, 0), (0, 1, 0), (0, 1, 1)], "left": [(1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)],
              "top": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)], "bottom": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)]}
    quads = []
    for p in PARTS:
        R, Tt = T[p["name"]]
        for bx in p["boxes"]:
            o, s = np.array(bx["o"]), np.array(bx["s"])
            F = faces_of(bx, *bx["uv"])
            for k, cs in corner.items():
                x, y, w, h = F[k]
                if w > 0 and h > 0:
                    pts = (np.array([o + s * np.array(c) for c in cs]) @ R.T + Tt) * np.array([-1, -1, 1])
                    quads.append((pts, (x, y, w, h)))
    ta, ga = np.array(img).astype(np.float32), np.array(gimg).astype(np.float32)

    def render(yaw, pitch, W, H, scale, center):
        yr, pr = math.radians(yaw), math.radians(pitch)
        fwd = np.array([math.sin(yr) * math.cos(pr), math.sin(pr), -math.cos(yr) * math.cos(pr)])
        right = np.cross([0, 1, 0], fwd)
        right /= np.linalg.norm(right)
        up = np.cross(fwd, right)
        zb = np.full((H, W), -1e9)
        out = np.zeros((H, W, 3), np.float32)
        out[:] = (107, 107, 107)
        light = np.array([0.35, 0.8, -0.45])
        light /= np.linalg.norm(light)
        for pts, (tx, ty, tw, th) in quads:
            rel = pts - center
            sx, sy, sz = rel @ right * scale + W / 2, -(rel @ up) * scale + H / 2, rel @ fwd
            n = np.cross(pts[3] - pts[0], pts[1] - pts[0])
            if np.linalg.norm(n) < 1e-9:
                continue
            n /= np.linalg.norm(n)
            sh = 0.6 + 0.4 * max(0.0, float(n @ light))
            uvq = [(tx, ty), (tx + tw, ty), (tx + tw, ty + th), (tx, ty + th)]
            for a, c2, c3 in ((0, 1, 2), (0, 2, 3)):
                xs, ys = np.array([sx[a], sx[c2], sx[c3]]), np.array([sy[a], sy[c2], sy[c3]])
                den = (ys[1] - ys[2]) * (xs[0] - xs[2]) + (xs[2] - xs[1]) * (ys[0] - ys[2])
                if abs(den) < 1e-6:
                    continue
                x0, x1 = max(0, int(xs.min())), min(W - 1, int(math.ceil(xs.max())))
                y0, y1 = max(0, int(ys.min())), min(H - 1, int(math.ceil(ys.max())))
                if x0 > x1 or y0 > y1:
                    continue
                yy, xx = np.mgrid[y0:y1 + 1, x0:x1 + 1] + 0.5
                w0 = ((ys[1] - ys[2]) * (xx - xs[2]) + (xs[2] - xs[1]) * (yy - ys[2])) / den
                w1 = ((ys[2] - ys[0]) * (xx - xs[2]) + (xs[0] - xs[2]) * (yy - ys[2])) / den
                w2 = 1 - w0 - w1
                m = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
                if not m.any():
                    continue
                z = w0 * sz[a] + w1 * sz[c2] + w2 * sz[c3]
                u = w0 * uvq[a][0] + w1 * uvq[c2][0] + w2 * uvq[c3][0]
                v = w0 * uvq[a][1] + w1 * uvq[c2][1] + w2 * uvq[c3][1]
                ui, vi = np.clip(u.astype(int), tx, tx + tw - 1), np.clip(v.astype(int), ty, ty + th - 1)
                texel, gl = ta[vi, ui], ga[vi, ui]
                zs = zb[y0:y1 + 1, x0:x1 + 1]
                vis = m & (texel[..., 3] > 127) & (z > zs)
                if vis.any():
                    col = np.where(gl[..., 3:4] > 0, np.maximum(texel[..., :3], gl[..., :3] * 1.3), texel[..., :3] * sh)
                    zs[vis] = z[vis]
                    out[y0:y1 + 1, x0:x1 + 1][vis] = np.clip(col[vis], 0, 255)
        return Image.fromarray(out.astype(np.uint8))

    os.makedirs(outdir, exist_ok=True)
    c = np.array([0, -3, 0.0])
    sheet = Image.new("RGB", (5 * 300, 640), (107, 107, 107))
    for i, (yaw, pitch) in enumerate(((0, 0), (-35, 12), (90, 0), (180, 0), (215, 15))):
        sheet.paste(render(yaw, pitch, 300, 640, 12.5, c), (i * 300, 0))
    sheet.save(os.path.join(outdir, "gen_sheet.png"))


def torch_sheet():
    """The torch flame's skin, 64x128, tiling both ways: crimson streaks running up. Its alpha varies with the streaks
    (never quite zero); FlameLayer fades the vertex alpha toward each flame's tip, so near the top only the strongest
    streaks pass the cut-out and the tip frays into tongues that run upward as the skin scrolls."""
    W, H = 64, 128
    rng = np.random.default_rng(1613)

    def tiled(cw, ch):
        g = rng.random((H // ch, W // cw))
        yy, xx = np.mgrid[0:H, 0:W]
        fy, fx = yy / ch, xx / cw
        y0, x0 = np.floor(fy).astype(int), np.floor(fx).astype(int)
        ty, tx = fy - y0, fx - x0
        ty, tx = ty * ty * (3 - 2 * ty), tx * tx * (3 - 2 * tx)
        gy, gx = g.shape
        a = g[y0 % gy, x0 % gx]
        b2 = g[y0 % gy, (x0 + 1) % gx]
        c = g[(y0 + 1) % gy, x0 % gx]
        d = g[(y0 + 1) % gy, (x0 + 1) % gx]
        return (a * (1 - tx) + b2 * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty

    f = 0.6 * tiled(8, 32) + 0.3 * tiled(4, 16) + 0.1 * tiled(2, 8)
    f = (f - f.min()) / (f.max() - f.min())
    f = f[::2, ::2].repeat(2, 0).repeat(2, 1)  # chunky 2 px
    out = np.zeros((H, W, 4), np.float32)
    pal = [C["fl0"], C["fl1"], C["fl2"], C["fl3"], C["fl4"]]
    idx = np.clip((f * len(pal)).astype(int), 0, len(pal) - 1)
    out[..., :3] = np.stack(pal)[idx]
    out[..., 3] = (0.18 + 0.82 * f) * 255
    return out


def torch_tip_sheet():
    """The upper half of each torch flame: 4 frames side by side (64 px each), opaque at the bottom row and breaking into
    tongues of fire toward the top; FlameLayer steps through the frames so the tips flicker."""
    W, H, F = 64, 64, 4
    rng = np.random.default_rng(8630)
    out = np.zeros((H, W * F, 4), np.float32)
    pal = [C["fl0"], C["fl1"], C["fl2"], C["fl3"], C["fl4"]]
    for fr in range(F):
        # tongue heights across the frame (tiling across), a sum of bumps
        xs = np.arange(W)
        prof = np.zeros(W)
        for k in range(7):
            c, wd, ht = rng.uniform(0, W), rng.uniform(4, 11), rng.uniform(0.35, 1.0)
            d = np.minimum(np.abs(xs - c), W - np.abs(xs - c))
            prof = np.maximum(prof, ht * np.clip(1 - (d / wd) ** 1.6, 0, 1))
        prof = np.clip(prof * 0.9 + 0.12, 0, 1)
        for y in range(H):
            up = 1 - y / (H - 1)  # 0 at the bottom row, 1 at the top
            for x in range(W):
                inside = up < prof[x]
                if not inside:
                    continue
                heat = 0.35 + 0.65 * (1 - abs(up - prof[x] * 0.6) / max(0.2, prof[x]))
                if prof[x] - up < 0.06:
                    heat = 1.0  # the bright rim along each tongue
                col = pal[int(np.clip(heat * len(pal), 0, len(pal) - 1))]
                out[y, fr * W + x, :3] = col
                out[y, fr * W + x, 3] = 255
        blk = out[:, fr * W:(fr + 1) * W]
        out[:, fr * W:(fr + 1) * W] = blk[::2, ::2].repeat(2, 0).repeat(2, 1)
    return out


def main():
    used = pack()
    for p in PARTS:
        for bx in p["boxes"]:
            paint_box(bx, *bx["uv"])
    img = Image.fromarray(np.clip(tex, 0, 255).astype(np.uint8), "RGBA")
    gimg = Image.fromarray(np.clip(glow, 0, 255).astype(np.uint8), "RGBA")
    os.makedirs(TEX_DIR, exist_ok=True)
    img.save(os.path.join(TEX_DIR, "fluchschutze.png"))

    Image.fromarray(np.clip(flame_sheet(), 0, 255).astype(np.uint8), "RGBA").save(os.path.join(TEX_DIR, "fluchschutze_flame.png"))
    Image.fromarray(np.clip(torch_sheet(), 0, 255).astype(np.uint8), "RGBA").save(os.path.join(TEX_DIR, "fluchschutze_torch.png"))
    Image.fromarray(np.clip(torch_tip_sheet(), 0, 255).astype(np.uint8), "RGBA").save(os.path.join(TEX_DIR, "fluchschutze_torch_tip.png"))
    write_java()
    print(f"{len(PARTS)} parts, {sum(len(p['boxes']) for p in PARTS)} boxes, sheet to y={used}; reach (max {UPPER + FORE})",
          {n: (round(v["right_reach"], 1), round(v["left_reach"], 1)) for n, v in POSES.items()})
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1], img, gimg)


if __name__ == "__main__":
    main()
