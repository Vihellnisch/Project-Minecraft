"""The Old G Corp. soldiers (the Smoke War's veterans): one mesh, nine skins, and the poses they lie in dead.

After the user's Antigravity turnarounds (old_g_corp_minecraft_models.md): three faces worn through three tiers of the
insect augment.
  faces  A bald and scarred, slit eyes          B black bob parted down the middle          C short brown hair, chitin jaw
  tier 1 civilian jackets, torn knees, sneakers; the right forearm a spiky insect limb with a fin and two pincers
  tier 2 the slate G Corp. uniform, white-laced boots; the right forearm a huge mantis scythe to the floor
  tier 3 tier 2 plus two giant serrated sickle limbs out of the back, arching over the head
  Fiery/Puzzled/Scruffy, Crooked/Vulgar/Razor-sharp, Hardened/Embittered/Downcast (A, B, C in each tier).
Every one keeps a small chitin spur on the left forearm. The Head Managers are for the fight, not here.

    python tools/gen_gcorp.py [--preview DIR]

Writes textures/entity/gcorp/<name>.png (256x256, 2 px per unit; LayerDefinition 128x128) and
client/abno/GCorpSoldierMesh.java (GENERATED: the mesh, which parts each soldier shows, and the corpse poses).
Model space is Minecraft's: y down, the floor at 24, -z his front, -x his right.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..")
TEX_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "projectminecraft", "textures", "entity", "gcorp")
JAVA = os.path.join(ROOT, "src", "main", "java", "com", "slop", "projectminecraft", "client", "abno", "GCorpSoldierMesh.java")
SHEET, PX = 256, 2

NAMES = ["fiery", "puzzled", "scruffy", "crooked", "vulgar", "razor_sharp", "hardened", "embittered", "downcast", "head_manager"]
PARTS = []


def part(name, parent, pivot, rot=(0, 0, 0), boxes=()):
    PARTS.append({"name": name, "parent": parent, "pivot": tuple(pivot), "rot": tuple(rot), "boxes": list(boxes)})


def b(x, y, z, w, h, d, mat, **kw):
    return dict(o=(x, y, z), s=(w, h, d), mat=mat, **kw)


def chain(prefix, parent, pts, widths, depth, mat, edge=1, t0=0.0, t1=1.0, teeth=0):
    """A curved blade or limb in its parent's x-y plane: one box per stretch between points, its spine on the curve.
    {@code edge}: which side the cutting edge faces (+1 = +x of the stretch, -1 = -x), painted pale and serrated."""
    n = len(pts) - 1
    for i in range(n):
        (x0, y0), (x1, y1) = pts[i], pts[i + 1]
        dx, dy = x1 - x0, y1 - y0
        L = math.hypot(dx, dy)
        th = math.atan2(-dx, dy)
        w = widths[i]
        part(f"{prefix}{i}", parent, (x0, y0, 0), rot=(0, 0, th), boxes=[
            b(-w / 2, -0.25, -depth / 2, w, L + 0.5, depth, mat, edge=edge, t=(t0 + (t1 - t0) * i / n, t0 + (t1 - t0) * (i + 1) / n))])
        if teeth and 0 < i < n - 1:  # a barb off the edge, raking back toward the root
            tm = t0 + (t1 - t0) * (i + 0.5) / n
            part(f"{prefix}{i}t", f"{prefix}{i}", (edge * w * 0.4, L * 0.55, 0), rot=(0, 0, edge * 0.85), boxes=[
                b(-teeth * 0.3, -teeth, -depth * 0.4, teeth * 0.6, teeth + 0.3, depth * 0.8, "chitin_b", edge=edge, t=(tm, tm))])


# ------------------------------------------------------------------------------------------------------------ the body
# A man's build, player size: head 8, torso 12, arms and legs 4 thick. The arms bend at the elbow (6 + 6).
part("head", None, (0, 0, 0), boxes=[b(-4, -8, -4, 8, 8, 8, "head")])
part("hair_bob", "head", (0, 0, 0), boxes=[
    b(-4.45, -8.45, -4.45, 8.9, 8.9, 8.9, "bob"),
    b(-4.6, -5.5, 2.6, 9.2, 9.0, 2.0, "bob_back"),          # the bob hangs past the jaw, to the shoulders
    b(-4.6, -5.5, -4.6, 1.5, 8.0, 7.2, "bob_side"),
    b(3.1, -5.5, -4.6, 1.5, 8.0, 7.2, "bob_side"),
])
part("hair_short", "head", (0, 0, 0), boxes=[b(-4.3, -8.3, -4.3, 8.6, 8.6, 8.6, "short")])
part("body", None, (0, 0, 0), boxes=[b(-4, 0, -2, 8, 12, 4, "torso")])
part("scarf", "body", (0, 0, 0), boxes=[
    b(-4.15, -0.2, -2.35, 8.3, 1.6, 4.7, "scarf_ring"),
    b(-2.6, 1.0, -2.55, 2.4, 7.5, 0.5, "scarf_tail"),
])
part("jacket", "body", (0, 0, 0), boxes=[                       # the open jacket's fronts over the shirt
    b(-4.2, -0.1, -2.5, 3.0, 12.6, 0.5, "lapel_r"),
    b(1.2, -0.1, -2.5, 3.0, 12.6, 0.5, "lapel_l"),
])
part("collar", "body", (0, 0, 0), boxes=[                       # the uniform's open collar
    b(-3.6, -0.6, -2.35, 2.8, 1.6, 0.5, "collar_r"),
    b(0.8, -0.6, -2.35, 2.8, 1.6, 0.5, "collar_l"),
])

part("right_arm", None, (-5, 2, 0), boxes=[b(-3, -2, -2, 4, 6, 4, "upper_r")])
part("right_forearm", "right_arm", (-1, 4, 0), boxes=[])
part("left_arm", None, (5, 2, 0), boxes=[b(-1, -2, -2, 4, 6, 4, "upper_l")])
part("left_forearm", "left_arm", (1, 4, 0), boxes=[b(-2, 0, -2, 4, 6, 4, "fore_l")])
part("right_leg", None, (-1.9, 12, 0), boxes=[b(-2, 0, -2, 4, 12, 4, "leg_r")])
part("left_leg", None, (1.9, 12, 0), boxes=[b(-2, 0, -2, 4, 12, 4, "leg_l")])
for side in ("right", "left"):                                  # the tall laced boots, a touch wider than the leg
    part(f"{side}_boot", f"{side}_leg", (0, 0, 0), boxes=[b(-2.15, 7.0, -2.15, 4.3, 5.0, 4.3, "boot")])

# the left forearm's spur (all of them), curving up off its outer side
part("spur", "left_forearm", (2.0, 2.5, 0), boxes=[])
chain("spur", "spur", [(0, 0), (1.1, -1.0), (1.7, -2.6), (1.6, -4.0)], [1.1, 0.8, 0.35], 0.9, "chitin_b", edge=-1)

# tier 1: the right forearm a spiky insect limb, a curved fin along its outside, two hooked pincers
part("claw", "right_forearm", (0, 0, 0), boxes=[
    b(-1.6, -0.5, -1.6, 3.2, 7.5, 3.2, "shaft"),
    b(-1.9, -0.8, -1.9, 3.8, 1.6, 3.8, "elbow"),
    b(-0.5, 2.0, 1.4, 1.0, 1.0, 1.4, "spike"),
    b(-0.5, 4.5, 1.4, 1.0, 1.0, 1.2, "spike"),
    b(1.4, 3.0, -0.5, 1.2, 1.0, 1.0, "spike"),
])
part("fin", "claw", (-1.4, -2.5, 0), boxes=[])
chain("fin", "fin", [(0, 0), (-1.6, 2.4), (-2.5, 5.6), (-2.4, 8.8), (-1.4, 11.6)], [0.6, 1.6, 1.9, 1.5, 0.5], 0.6, "blade", edge=-1, teeth=1.1)
part("pincer_a", "claw", (-0.7, 6.8, 0), boxes=[])
chain("pinA", "pincer_a", [(0, 0), (-1.1, 2.4), (-1.0, 4.4), (0.2, 5.6)], [1.2, 0.9, 0.45], 1.0, "chitin_b", edge=1, t0=0.4)
part("pincer_b", "claw", (0.7, 6.8, 0), boxes=[])
chain("pinB", "pincer_b", [(0, 0), (1.0, 2.2), (0.8, 4.0), (-0.4, 5.0)], [1.2, 0.9, 0.45], 1.0, "chitin_b", edge=-1, t0=0.4)

# tiers 2 and 3: a mantis scythe from the forearm, its crescent from above the shoulder down to the floor
part("scythe", "right_forearm", (0, 0, 0), boxes=[
    b(-1.6, -0.5, -1.6, 3.2, 6.5, 3.2, "shaft"),
    b(-1.9, -0.8, -1.9, 3.8, 1.6, 3.8, "elbow"),
    b(-2.6, 4.5, -1.2, 2.2, 3.0, 2.4, "socket"),
])
part("blade", "scythe", (-2.2, 6.0, 0), boxes=[])
chain("bladeU", "blade", [(0, 0), (-2.4, -4.0), (-3.2, -8.5), (-2.4, -12.5), (-0.6, -15.0)], [3.6, 2.8, 1.8, 0.7], 0.8, "blade", edge=1, t0=0.5, t1=0.0)
chain("bladeD", "blade", [(0, 0), (-2.6, 4.0), (-3.6, 8.5), (-3.0, 12.5), (-1.0, 16.0), (1.4, 17.8)], [4.0, 3.6, 3.0, 2.0, 0.7], 0.8, "blade", edge=-1, t0=0.5, t1=1.0)

# tier 3: two giant serrated sickles out of the back, up past the head and down the sides, the tips hooking in
SICKLE = [(0, 0), (-1.4, -4.6), (-3.4, -9.4), (-6.6, -13.6), (-10.6, -16.0), (-14.6, -15.4), (-17.0, -12.2),
          (-17.6, -7.8), (-16.6, -3.6), (-14.6, -0.8)]
SICKLE_W = [2.8, 2.6, 2.6, 2.8, 3.0, 3.2, 3.0, 2.2, 1.0]
for side, sx in (("r", 1), ("l", -1)):
    part(f"sickle_{side}", "body", (-2.6 * sx, 1.2, 2.4), rot=(-0.38, 0.22 * sx, 0), boxes=[
        b(-1.5, -1.0, -1.2, 3.0, 2.4, 2.0, "elbow")])
    chain(f"sk{side}", f"sickle_{side}", [(x * sx, y) for x, y in SICKLE], SICKLE_W, 1.2, "blade", edge=-sx, t0=0.0, t1=1.0, teeth=1.8)

# the Old G Corp. Head Manager (soldier 9): his whole head a ridged stag-beetle carapace, a mouth of human teeth under it,
# two towering jagged mandibles curving in at the tips; human hands; the uniform's overcoat thrown over his shoulders
part("beetle", "head", (0, 0, 0), boxes=[
    b(-4.5, -8.9, -4.5, 9.0, 5.6, 9.0, "carapace"),
    b(-3.6, -10.0, -3.4, 7.2, 1.2, 7.4, "carapace_top"),
])
for side, sx in (("r", -1), ("l", 1)):
    part(f"mandible_{side}", "beetle", (2.7 * sx, -9.4, -0.6), rot=(-0.12, 0, 0), boxes=[
        b(-1.4, -1.2, -1.4, 2.8, 2.0, 2.8, "elbow")])
    chain(f"md{side}", f"mandible_{side}", [(x * sx, y) for x, y in
          [(0, 0), (1.6, -3.4), (3.4, -6.8), (4.3, -10.4), (3.7, -13.7), (1.9, -15.8)]],
          [2.6, 2.4, 2.0, 1.5, 0.8], 1.4, "blade", edge=-sx, t0=0.0, t1=0.45, teeth=1.3)
part("overcoat", "body", (0, 0, 0), boxes=[
    b(-8.8, -0.7, 2.2, 17.6, 19.2, 0.6, "coat_back"),          # thrown over the shoulders, the sleeves left empty
    b(-8.8, -1.0, -2.75, 4.9, 0.9, 5.55, "coat_shoulder"),
    b(3.9, -1.0, -2.75, 4.9, 0.9, 5.55, "coat_shoulder"),
    b(-8.8, -0.7, -2.75, 0.6, 19.2, 4.95, "coat_side"),
    b(8.2, -0.7, -2.75, 0.6, 19.2, 4.95, "coat_side"),
    b(-8.8, -0.7, -2.8, 3.2, 19.2, 0.5, "coat_front"),
    b(5.6, -0.7, -2.8, 3.2, 19.2, 0.5, "coat_front"),
])
part("right_fore_h", "right_forearm", (0, 0, 0), boxes=[b(-2, 0, -2, 4, 6, 4, "fore_r")])

# which parts each soldier shows (by name; the rest of the toggled parts are hidden)
TOGGLED = ["hair_bob", "hair_short", "scarf", "jacket", "collar", "right_boot", "left_boot", "claw", "scythe", "sickle_r", "sickle_l",
           "spur", "beetle", "overcoat", "right_fore_h"]
HEAD_MANAGER = 9


def FACE(v):
    return 3 if v == HEAD_MANAGER else v % 3


def TIER(v):
    return 1 if v == HEAD_MANAGER else v // 3


def shows(v):
    if v == HEAD_MANAGER:
        return {"collar", "right_boot", "left_boot", "beetle", "overcoat", "right_fore_h"}
    face, tier = v % 3, v // 3
    s = {"spur"} | ({"hair_bob"} if face == 1 else {"hair_short"} if face == 2 else set())
    if tier == 0:
        s |= {"scarf", "jacket", "claw"}
    else:
        s |= {"collar", "right_boot", "left_boot", "scythe"}
    if tier == 2:
        s |= {"sickle_r", "sickle_l"}
    return s


# ------------------------------------------------------------------------------------- the corpse poses (dead on the field)
# root: where the neck lies and how the body is turned (model space, the floor at 24); parts: rotations (and nudges to
# the pivot) on top of standing. Face down the body's x-y plane is the ground, so limbs swing flat with zRot.
D = math.pi / 180
CORPSES = [
    {   # face down, the scythe arm flung out ahead past the head, the other arm bent under, a leg drawn up
        "root": ((0, 22, 0), (90 * D, 0, 0)),
        "head": ((0, 0, 2), (0, 80 * D, 0)),
        "right_arm": ((0, 0, 0), (0, 0, 22 * D)), "right_forearm": ((0, 0, 0), (0, 0, -12 * D)),
        "left_arm": ((0, 0, 0), (0, 0, -35 * D)), "left_forearm": ((0, 0, 0), (0, 0, 70 * D)),
        "right_leg": ((0, 0, 0), (0, 0, 12 * D)), "left_leg": ((0, 0, 0), (0, 0, -6 * D)),
        "sickle_r": ((0, 0, 0), (-75 * D, 0.5, -0.3)), "sickle_l": ((0, 0, 0), (-60 * D, -0.4, 0.5)),
    },
    {   # on his back, arms thrown wide, head lolled to one side
        "root": ((0, 22, 0), (-90 * D, 180 * D, 0)),
        "head": ((0, 0, -2), (0, -55 * D, 0)),
        "right_arm": ((0, 0, 0), (0, 0, 70 * D)), "right_forearm": ((0, 0, 0), (0, 0, 20 * D)),
        "left_arm": ((0, 0, 0), (0, 0, -80 * D)), "left_forearm": ((0, 0, 0), (0, 0, -30 * D)),
        "right_leg": ((0, 0, 0), (0, 0, 10 * D)), "left_leg": ((0, 0, 0), (0, 0, -14 * D)),
        "sickle_r": ((0, 0, -2.0), (40 * D, 0.2, 0.9)), "sickle_l": ((0, 0, -2.0), (40 * D, -0.2, -0.9)),
    },
    {   # face down, crawling: both arms reaching ahead
        "root": ((0, 22, 0), (90 * D, 0, 0)),
        "head": ((0, 0, 2), (0, -75 * D, 0)),
        "right_arm": ((0, 0, 0), (0, 0, 140 * D)), "right_forearm": ((0, 0, 0), (0, 0, 35 * D)),
        "left_arm": ((0, 0, 0), (0, 0, -150 * D)), "left_forearm": ((0, 0, 0), (0, 0, -40 * D)),
        "right_leg": ((0, 0, 0), (0, 0, 4 * D)), "left_leg": ((0, 0, 0), (0, 0, -16 * D)),
        "sickle_r": ((0, 0, 0), (-90 * D, 0.2, -0.6)), "sickle_l": ((0, 0, 0), (-80 * D, -0.6, 0.4)),
    },
]
# the Head Manager standing at ease: both hands resting on his belt, elbows out under the overcoat
HM_IDLE = {
    "root": ((0, 0, 0), (0, 0, 0)),
    "right_arm": ((0, 0, 0), (-0.15, 0, 0.42)), "right_forearm": ((0, 0, 0), (-0.55, 0.2, -1.45)),
    "left_arm": ((0, 0, 0), (-0.15, 0, -0.42)), "left_forearm": ((0, 0, 0), (-0.55, -0.2, 1.45)),
}
POSED = ["head", "right_arm", "right_forearm", "left_arm", "left_forearm", "right_leg", "left_leg", "sickle_r", "sickle_l"]


# ---------------------------------------------------------------------------------------------------------- painting
def hexc(s):
    s = s.lstrip("#")
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


C = {k: hexc(v) for k, v in dict(
    ink="141214",
    sk0="5a5148", sk1="756b5f", sk2="8f8476", sk3="a69b8b", sk4="b9ae9e",
    eye="120c0c", eyeR="2a1e1c",
    bl0="2e0604", bl1="4e0a08", bl2="74120c", bl3="962014",
    ch0="1a0c06", ch1="2b150a", ch2="3e1f0f", ch3="542b16", ch4="6c3a1f", ch5="8a5030",
    # tier 1
    fj0="161715", fj1="1f201d", fj2="292a26", fj3="343530", fj4="404139",
    ol0="3a3c22", ol1="484b2a", ol2="575a34",
    rs0="4a100c", rs1="641812", rs2="7e2218", rs3="962c1e",
    pb0="241c15", pb1="2e251c", pb2="3a3024", pb3="473b2d",
    wh0="a8a39a", wh1="c4bfb5", wh2="dcd8d0", wh3="ecebe6",
    dn0="364856", dn1="425666", dn2="506676", dn3="5e7686", dn4="6e8696",
    os0="a39c8c", os1="bab3a2", os2="cfc9b9",
    ts0="5e4c36", ts1="745f44", ts2="8a7352",
    pd0="1e1c1a", pd1="282522", pd2="33302b",
    jw0="9a958c", jw1="b5b0a6", jw2="cbc6bc", jw3="dcd8cf",
    bk0="0f0f11", bk1="18181b", bk2="222226",
    jn0="56626c", jn1="66737e", jn2="768390", jn3="8794a0",
    # tiers 2 and 3: the slate uniform
    u0="2c3a46", u1="384855", u2="455664", u3="526474", u4="607384", u5="708494",
    us0="15181b", us1="1e2226",
    be0="2c1c10", be1="3c2818", be2="4e3622",
    sv0="8a8e92", sv1="b8bcc0",
    bo0="141418", bo1="1c1c21", bo2="25252b", bo3="303037",
    br0="26282c", br1="303338", br2="3c4046",
    bd0="b4ada0", bd1="cdc7bb", bd2="e0dbd0",
    hb0="0c0c0e", hb1="141417", hb2="1d1d21", hb3="2a2a30",
    hc0="23170e", hc1="312014", hc2="402c1c", hc3="523a26",
).items()}


def mix(a, c, t):
    return a * (1 - t) + c * t


def faces_of(box, u, v):
    w, h, d = (round(s * PX) for s in box["s"])
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def noise(h, w, rng, cell=2):
    g = rng.random(((h + cell - 1) // cell + 1, (w + cell - 1) // cell + 1))
    return g.repeat(cell, 0).repeat(cell, 1)[:h, :w]


def pal(f, cols):
    idx = np.clip((f * len(cols)).astype(int), 0, len(cols) - 1)
    return np.stack(cols)[idx].astype(np.float32)


def shade(arr, k, top=0.07, bottom=0.16):
    h = arr.shape[0]
    if h > 1 and k not in ("top", "bottom"):
        arr = arr * np.linspace(1 + top, 1 - bottom, h)[:, None, None]
    if k == "top":
        arr = arr * 1.07
    if k == "bottom":
        arr = arr * 0.62
    return arr


def ink(arr, k=0.45):
    if arr.shape[0] > 2 and arr.shape[1] > 2:
        arr[0, :] = mix(arr[0, :], C["ink"], k * 0.8)
        arr[-1, :] = mix(arr[-1, :], C["ink"], k)
        arr[:, 0] = mix(arr[:, 0], C["ink"], k * 0.8)
        arr[:, -1] = mix(arr[:, -1], C["ink"], k * 0.8)
    return arr


def cloth(h, w, rng, cols, folds="v", soft=0.55):
    """Cloth: soft folds (vertical, or diagonal) in a few tones, worn flecks."""
    yy, xx = np.mgrid[0:h, 0:w]
    ph = rng.uniform(0, 6)
    if folds == "v":
        t = np.sin(xx / 2.6 + ph + np.sin(yy / 5 + ph) * 0.8)
    else:
        t = np.sin((xx + yy * 0.7) / 3.0 + ph)
    f = 0.5 + 0.28 * t + (noise(h, w, rng) - 0.5) * soft
    out = pal(np.clip(f, 0, 0.999), cols)
    fl = rng.random((h, w))
    out[fl > 0.975] = mix(out[fl > 0.975], cols[-1], 0.6)
    return out


def blood(arr, rng, amount=0.08, drip=True, cols=None):
    """Spatters of blood (blobs, flecks and downward drips)."""
    h, w = arr.shape[:2]
    cols = cols or [C["bl1"], C["bl2"], C["bl3"]]
    n = max(1, int(h * w * amount / 14))
    for _ in range(n):
        cy, cx = rng.integers(0, h), rng.integers(0, w)
        r = rng.uniform(0.8, 2.4)
        yy, xx = np.mgrid[0:h, 0:w]
        m = (yy - cy) ** 2 + (xx - cx) ** 2 * rng.uniform(0.7, 1.4) < r * r
        arr[m] = mix(arr[m], cols[rng.integers(0, len(cols))], 0.85)
        if drip and rng.random() < 0.6:
            L = int(rng.integers(2, 6))
            arr[cy:min(h, cy + L), cx] = mix(arr[cy:min(h, cy + L), cx], C["bl1"], 0.85)
        for _ in range(3):
            fy, fx = cy + rng.integers(-3, 4), cx + rng.integers(-3, 4)
            if 0 <= fy < h and 0 <= fx < w:
                arr[fy, fx] = mix(arr[fy, fx], C["bl2"], 0.8)
    return arr


def skin(h, w, rng):
    f = 0.55 + (noise(h, w, rng) - 0.5) * 0.35
    return pal(f, [C["sk1"], C["sk2"], C["sk2"], C["sk3"]])


def chitin(h, w, rng, k, t=(0, 1), seg=4):
    """The augment's chitin: dark red-brown, ridged across in segments with pale seams and a glossy streak."""
    out = np.tile(C["ch2"], (h, w, 1)).astype(np.float32)
    yy, xx = np.mgrid[0:h, 0:w]
    band = (yy % seg)
    out[band == 0] = C["ch4"]
    out[band == 1] = C["ch3"]
    out[band == seg - 1] = C["ch1"]
    if w > 2 and k in ("front", "back", "left", "right"):
        out[:, w // 3] = mix(out[:, w // 3], C["ch5"], 0.5)
    n = noise(h, w, rng, 1)
    out[n > 0.9] = mix(out[n > 0.9], C["ch0"], 0.6)
    return out


def blade(h, w, rng, k, box):
    """A blade or sickle stretch: dark spine, ridges running along, a pale serrated edge on one side, darkening to blood
    toward the tip (t is how far along the whole blade this stretch lies, 0 at the root)."""
    t0, t1 = box.get("t", (0, 1))
    edge = box.get("edge", 1)
    out = np.zeros((h, w, 3), np.float32)
    alpha = np.full((h, w), 255.0)
    tt = np.linspace(t0, t1, h)[:, None] * np.ones((1, w))
    if k in ("front", "back"):
        across = np.linspace(0, 1, w)[None, :] * np.ones((h, 1))
        if (edge > 0) == (k == "front"):
            across = across[:, ::-1]  # the box's back face is drawn mirrored
        # across: 0 = spine, 1 = edge
        f = 0.25 + 0.45 * across + (noise(h, w, rng, 1) - 0.5) * 0.25
        out = pal(np.clip(f, 0, 0.999), [C["ch1"], C["ch2"], C["ch3"], C["ch4"]])
        ridge = (np.abs(across - 0.35) < 0.12)
        out[ridge] = mix(out[ridge], C["ch5"], 0.35)
        rim = across > 0.86
        out[rim] = mix(out[rim], C["ch5"], 0.6)
        # serrations: teeth notched out of the edge every few pixels
        if w >= 3:
            for y in range(h):
                if (y + int(t0 * 37)) % 4 == 0:
                    col = np.argmax(across[y]) if across[y, -1] < across[y, 0] else w - 1
                    alpha[y, col] = 0
        # blood toward the tip
        bt = np.clip((np.maximum(tt, 0) - 0.55) / 0.45, 0, 1) * (0.5 + 0.5 * noise(h, w, rng, 1))
        out = mix(out, C["bl2"], bt[..., None] * 0.8)
    else:
        out = pal(np.clip(0.4 + (noise(h, w, rng, 1) - 0.5) * 0.4, 0, 0.999), [C["ch1"], C["ch2"], C["ch3"]])
        if k in ("left", "right") and ((k == "left") == (edge > 0)):
            out = mix(out, C["ch5"], 0.45)
    out = shade(out, k, 0.05, 0.1)
    return out, alpha


# ---------------------------------------------------------------------------------------------------- the faces (16x16)
def face(v, rng):
    """The front of the head at 2x: a 16x16 face in the turnarounds' look (grey-tan, hollow eyes)."""
    fc = FACE(v)
    a = skin(16, 16, rng)
    # cheekbone and jaw shading, the brow's shadow
    a[:, :2] *= 0.88
    a[:, 14:] *= 0.88
    a[13:, :] *= 0.9
    a[5:6, 2:14] = mix(a[5:6, 2:14], C["sk0"], 0.35)
    if fc == 0:  # A: bald, hollow black slits, a scar down through his left brow, blood from the mouth
        for x0 in (3, 9):
            a[6, x0:x0 + 4] = mix(a[6, x0:x0 + 4], C["sk0"], 0.6)
            a[7, x0:x0 + 4] = C["eye"]
            a[8, x0 + 1:x0 + 4] = C["eyeR"]
        a[1:11, 11] = mix(a[1:11, 11], C["sk0"], 0.8)
        a[2:10, 12] = mix(a[2:10, 12], C["sk4"], 0.35)
        a[10:12, 7:9] = mix(a[10:12, 7:9], C["sk0"], 0.35)  # the nose's shadow
        a[12, 5:11] = C["eye"]
        a[13, 6:10] = mix(a[13, 6:10], C["sk0"], 0.5)
        a[12:16, 9] = C["bl2"]
        a[13:15, 10] = C["bl1"]
        a[15, 8:11] = C["bl1"]
    elif fc == 1:  # B: deep-set dark eyes ringed grey, a thin sad mouth
        for x0 in (4, 9):
            a[6, x0:x0 + 3] = mix(a[6, x0:x0 + 3], C["sk0"], 0.5)
            a[7, x0:x0 + 3] = C["eye"]
            a[8, x0:x0 + 3] = mix(a[8, x0:x0 + 3], C["sk0"], 0.7)
            a[7, x0 + 1] = C["eyeR"]
        a[10:12, 7:9] = mix(a[10:12, 7:9], C["sk0"], 0.3)
        a[12, 6:10] = mix(a[12, 6:10], C["eye"], 0.75)
        a[9:12, 3] = C["bl2"]  # a smear down one cheek
        a[11:13, 4] = C["bl1"]
    else:  # C: tired dark eyes, stubble, jagged chitin scars across the jaw
        for x0 in (3, 9):
            a[6, x0:x0 + 4] = mix(a[6, x0:x0 + 4], C["hc0"], 0.6)
            a[7, x0:x0 + 4] = C["eye"]
            a[8, x0:x0 + 4] = mix(a[8, x0:x0 + 4], C["sk0"], 0.6)
        a[10:12, 7:9] = mix(a[10:12, 7:9], C["sk0"], 0.35)
        st = noise(16, 16, rng, 1) > 0.45
        jaw = np.zeros((16, 16), bool)
        jaw[11:16, 1:15] = True
        a[jaw & st] = mix(a[jaw & st], C["hc1"], 0.55)
        a[12, 5:11] = C["eye"]
        for x in range(1, 15):  # the chitin scars: brown plates with a jagged top edge
            top = 13 + int(1.5 * math.sin(x * 2.1)) - (1 if x in (2, 3, 12, 13) else 0)
            if x < 5 or x > 10:
                a[top:16, x] = C["ch2"]
                a[top, x] = C["ch4"]
    return a


def carapace(h, w, rng, k, ridge=3):
    """The Head Manager's stag-beetle shell: dark glossy brown in overlapping ridged bands, a pale sheen on each ridge."""
    out = np.tile(C["ch2"], (h, w, 1)).astype(np.float32)
    for y in range(h):
        band = y % ridge
        out[y] = C["ch4"] if band == 0 else C["ch3"] if band == 1 else C["ch1"]
    n = noise(h, w, rng, 1)
    out = mix(out, C["ch0"], (n > 0.82)[..., None] * 0.5)
    if k in ("front", "back") and w > 6:
        xx = np.arange(w)
        sheen = np.abs(xx - w * 0.35) < 1.2
        out[:, sheen] = mix(out[:, sheen], C["ch5"], 0.35)
        out[:, w // 2] = mix(out[:, w // 2], C["ch0"], 0.5)  # the seam down the middle of the shell
    return out


def beetle_face(rng):
    """The front of his head under the shell (16x16): the bottom of the carapace, then the open mouth of human teeth."""
    a = carapace(16, 16, rng, "front")
    a[9:16, 2:14] = C["bl0"]
    a[9, 2:14] = C["ch0"]
    for x in range(3, 13):
        a[10:12, x] = C["wh3"] if x % 2 else C["wh1"]   # the upper teeth
        a[14, x] = C["wh2"] if x % 2 else C["wh0"]      # the lower
    a[12:14, 3:13] = C["bl1"]
    a[15, 2:14] = C["ch1"]
    return a


# ---------------------------------------------------------------------------------------------------- the outfits
def outfit(v):
    """The colours one soldier wears: (jacket, shirt, scarf, pants, shoes)."""
    fc, tier = FACE(v), TIER(v)
    if tier == 0:
        return [
            dict(jacket=[C["fj0"], C["fj1"], C["fj2"], C["fj3"]], shirt=[C["ol0"], C["ol1"], C["ol2"]],
                 scarf=[C["rs0"], C["rs1"], C["rs2"], C["rs3"]], pants=[C["pb0"], C["pb1"], C["pb2"], C["pb3"]]),
            dict(jacket=[C["dn0"], C["dn1"], C["dn2"], C["dn3"], C["dn4"]], shirt=[C["os0"], C["os1"], C["os2"]],
                 scarf=[C["ts0"], C["ts1"], C["ts2"]], pants=[C["pd0"], C["pd1"], C["pd2"]]),
            dict(jacket=[C["jw0"], C["jw1"], C["jw2"], C["jw3"]], shirt=[C["bk0"], C["bk1"], C["bk2"]],
                 scarf=[C["rs0"], C["rs1"], C["rs2"], C["rs3"]], pants=[C["jn0"], C["jn1"], C["jn2"], C["jn3"]]),
        ][fc]
    u = [C["u1"], C["u2"], C["u3"], C["u4"]]
    return dict(jacket=u, shirt=u, pants=[C["u0"], C["u1"], C["u2"], C["u3"]])


def torso(v, k, h, w, rng):
    o, tier = outfit(v), TIER(v)
    if k in ("top", "bottom"):
        return cloth(h, w, rng, o["jacket"] if k == "top" else o["pants"])
    if tier == 0:
        a = cloth(h, w, rng, o["jacket"])
        if k == "front":  # the open jacket shows the shirt down the middle (torn, bloodied)
            a[:, 5:11] = cloth(h, 6, rng, o["shirt"])
            a[:, 5] = mix(a[:, 5], C["ink"], 0.4)
            a[:, 10] = mix(a[:, 10], C["ink"], 0.4)
            for y in range(13, 19):  # a tear in the shirt
                x = 6 + (y * 3) % 4
                a[y, x:x + 2] = C["sk1"]
            a[:, 5:11] = blood(a[:, 5:11], rng, 0.12)
        a[20:22] = mix(a[20:22], C["ink"], 0.25)  # the jacket's hem
        a = blood(a, rng, 0.03)
    else:
        a = cloth(h, w, rng, o["shirt"])
        if k == "front":
            a[0:5, 6:10] = C["us1"]  # the open collar over the dark undershirt
            a[0:3, 7:9] = C["us0"]
            a[5:18, 7] = mix(a[5:18, 7], C["u0"], 0.6)  # the button placket
            for y in (7, 11, 15):
                a[y, 8] = C["u5"]
            for x0 in (2, 10):  # chest pockets with flaps
                a[6:11, x0:x0 + 4] = mix(a[6:11, x0:x0 + 4], C["u1"], 0.35)
                a[6:8, x0:x0 + 4] = C["u2"]
                a[8, x0:x0 + 4] = mix(a[8, x0:x0 + 4], C["u0"], 0.6)
                a[10, x0:x0 + 4] = mix(a[10, x0:x0 + 4], C["u0"], 0.4)
            a[5, 11:14] = C["wh3"]  # the white insignia bar
            a[5, 14] = C["bl2"]
        if k == "back":
            a[3:5, 2:14] = mix(a[3:5, 2:14], C["u0"], 0.35)  # the yoke seam
        a[18:21] = cloth(3, w, rng, [C["be0"], C["be1"], C["be2"]], soft=0.3)  # the belt
        a[18] = mix(a[18], C["ink"], 0.35)
        if k == "front":
            a[18:21, 6:10] = C["sv0"]
            a[19, 7:9] = C["be0"]
            a[18, 6:10] = C["sv1"]
        a[21:] = cloth(h - 21, w, rng, o["pants"])
        a = blood(a, rng, 0.06 if tier == 1 else 0.12)
        if tier == 2 and k == "back":  # where the sickles break out of the shoulder blades
            for x0 in (2, 11):
                a[1:6, x0:x0 + 3] = mix(a[1:6, x0:x0 + 3], C["ch2"], 0.85)
                a[6:9, x0:x0 + 3] = mix(a[6:9, x0:x0 + 3], C["bl1"], 0.7)
    return a


def sleeve(v, k, h, w, rng, which):
    """An arm's cloth. which: upper_r, upper_l or fore_l (the left forearm ends in his hand)."""
    o, tier, fc = outfit(v), TIER(v), FACE(v)
    a = cloth(h, w, rng, o["jacket"])
    if which == "upper_r" and k != "top":  # torn off at the elbow where the insect limb takes over
        for x in range(w):
            r = int(2 + 2 * abs(math.sin(x * 1.7)))
            a[h - r:, x] = mix(a[h - r:, x], C["ch1"], 0.85)
            a[h - r - 1, x] = mix(a[h - r - 1, x], C["bl1"], 0.8)
    if which == "upper_l" and fc == 3 and k == "left":  # the Head Manager's white sleeve patch
        a[2:7, 2:7] = C["wh2"]
        a[2, 2:7] = C["wh3"]
    if which == "upper_l" and tier == 0 and fc == 0 and k == "left":  # the grey shield patch on his left sleeve
        a[3:9, 2:6] = C["wh0"]
        a[3:9, 2] = C["fj1"]
        a[8, 3:5] = C["fj1"]
    if which == "fore_l":
        if k == "top":
            pass
        elif k != "bottom":
            a[8:] = skin(h - 8, w, rng)  # the hand
            a[8] = mix(a[8], C["sk0"], 0.5)
            if k == "front":
                a[10:12, 1:7:2] = mix(a[10:12, 1:7:2], C["sk0"], 0.5)  # knuckles
            a[8:] = blood(a[8:], rng, 0.15, drip=False)
        else:
            a = skin(h, w, rng)
        if tier >= 1:
            wrap = (tier == 2 or fc == 1)
            if k not in ("top", "bottom"):
                if wrap:  # white bloodied bandages
                    band = cloth(8, w, rng, [C["bd0"], C["bd1"], C["bd2"]], folds="d", soft=0.3)
                    for y in range(0, 8, 2):
                        band[y] = mix(band[y], C["bd0"], 0.5)
                    a[0:8] = blood(band, rng, 0.2)
                else:  # a dark grey bracer
                    a[1:8] = cloth(7, w, rng, [C["br0"], C["br1"], C["br2"]], soft=0.3)
                    a[1] = C["br2"]
                    a[7] = C["br0"]
    if which != "fore_l" and tier >= 1 and k not in ("top", "bottom"):
        a[0:2] = mix(a[0:2], C["u0"], 0.3)  # the shoulder seam
    a = blood(a, rng, 0.04)
    return a


def leg(v, k, h, w, rng, right):
    o, tier, fc = outfit(v), TIER(v), FACE(v)
    a = cloth(h, w, rng, o["pants"])
    if k == "top":
        return a
    if tier == 0:
        if k != "bottom":
            # the torn knee
            if (right and fc != 1) or (not right and fc == 1):
                a[9:13, 1:7] = skin(4, 6, rng)
                a[9, 1:7] = mix(a[9, 1:7], C["ink"], 0.5)
                a[9:13, 1:7] = blood(a[9:13, 1:7], rng, 0.4, drip=False)
            if fc == 1 and right:  # a leg of his trousers torn away below the knee, black underneath
                a[13:20] = cloth(7, w, rng, [C["bk0"], C["bk1"], C["bk2"]])
            # white sneakers, bloodied
            a[20:] = cloth(4, w, rng, [C["wh1"], C["wh2"], C["wh3"]], soft=0.2)
            a[20] = mix(a[20], C["ink"], 0.4)
            a[23] = C["wh0"]
            a[20:] = blood(a[20:], rng, 0.3, drip=False)
        else:
            a = np.tile(C["wh0"], (h, w, 1)).astype(np.float32)
    else:
        if k in ("left", "right"):  # the cargo pocket
            a[8:13, 1:7] = mix(a[8:13, 1:7], C["u1"], 0.4)
            a[8, 1:7] = mix(a[8, 1:7], C["u0"], 0.6)
        a = blood(a, rng, 0.05 if tier == 1 else 0.1)
    return a


def boot(k, h, w, rng):
    a = cloth(h, w, rng, [C["bo0"], C["bo1"], C["bo2"], C["bo3"]], soft=0.3)
    if k == "front":  # white criss-cross laces up the tongue: stacked X's
        cx = w // 2
        a[1:h - 2, cx - 2:cx + 2] = C["bo0"]
        for y0 in range(1, h - 4, 3):
            for i in range(3):
                a[y0 + i, cx - 2 + i] = C["wh3"] if i != 1 else C["wh2"]
                a[y0 + i, cx + 1 - i] = C["wh3"] if i != 1 else C["wh2"]
    if k not in ("top", "bottom"):
        a[0] = C["bo3"]
        a[-2:] = C["bo0"]
    return a


def hair(v, k, h, w, rng, mat):
    """Hair overlay (cut out): B's black bob parted in the middle, C's short choppy brown hair."""
    if mat.startswith("bob"):
        cols = [C["hb0"], C["hb1"], C["hb2"], C["hb3"]]
        yy, xx = np.mgrid[0:h, 0:w]
        f = 0.45 + 0.3 * np.sin(xx * 1.3 + rng.uniform(0, 6)) * 0.6 + (noise(h, w, rng, 1) - 0.5) * 0.3
        a = pal(np.clip(f, 0, 0.999), cols)
        al = np.full((h, w), 255.0)
        if mat == "bob" and k == "front":
            # the face shows: open below the fringe, the parting a V down the middle
            al[:, 3:w - 3] = 0
            for x in range(3, w - 3):
                d = abs(x - (w - 1) / 2)
                al[0:max(0, int(5 - d * 0.9) + (1 if d > 3 else 0)), x] = 255 if d > 0.8 else 0
                al[0:int(2 + d * 0.5), x] = 255 if d > 0.8 else al[0, x]
        if mat == "bob" and k == "bottom":
            al[:] = 0
        if mat == "bob_side" and k in ("front",):
            pass
        if mat in ("bob_back", "bob_side") and k not in ("top", "bottom"):
            for x in range(w):  # the ends ragged
                al[h - int(rng.integers(0, 4)):, x] = 0
        return a, al
    cols = [C["hc0"], C["hc1"], C["hc2"], C["hc3"]]
    yy, xx = np.mgrid[0:h, 0:w]
    f = 0.45 + 0.25 * np.sin(xx * 1.7 + yy * 0.6) + (noise(h, w, rng, 1) - 0.5) * 0.4
    a = pal(np.clip(f, 0, 0.999), cols)
    al = np.full((h, w), 255.0)
    if k == "front":
        for x in range(w):
            al[2 + int(rng.integers(0, 3)) + (1 if x % 5 == 0 else 0):, x] = 0
    elif k in ("left", "right"):
        for x in range(w):
            depth = 9 if x > w * 0.45 else 6  # down to the ear at the front, longer behind
            al[depth + int(rng.integers(0, 2)):, x] = 0
    elif k == "back":
        for x in range(w):
            al[11 + int(rng.integers(0, 3)):, x] = 0
    elif k == "bottom":
        al[:] = 0
    return a, al


def scarf(v, k, h, w, rng, mat):
    a = cloth(h, w, rng, outfit(v).get("scarf", [C["rs0"], C["rs1"], C["rs2"]]), folds="d")
    if mat == "scarf_tail":
        a[-2:] = mix(a[-2:], C["ink"], 0.3)
        for x in range(w):  # the frayed end
            a[h - 1 - (x % 2), x] = mix(a[h - 1, x], C["ink"], 0.6)
    return blood(a, rng, 0.06, drip=False)


def head(v, k, h, w, rng):
    fc = FACE(v)
    if fc == 3:
        return beetle_face(rng) if k == "front" else carapace(h, w, rng, k)
    if k == "front":
        return face(v, rng)
    if fc == 1 and k in ("top", "back", "left", "right"):
        return hair(v, k, h, w, rng, "bob_back")[0]
    if fc == 2 and k in ("top", "back"):
        return hair(v, k, h, w, rng, "short_base")[0]
    a = skin(h, w, rng)
    if k in ("left", "right"):
        a[6:10, 6:9] = mix(a[6:10, 6:9], C["sk0"], 0.45)  # the ear
        a[7:9, 7] = C["sk0"]
        if fc == 2:
            a[0:6] = hair(v, k, 6, w, rng, "short_base")[0]
    if fc == 0 and k == "top":
        a[2:12, 10] = mix(a[2:12, 10], C["sk0"], 0.6)  # the scar runs over the scalp
    return a


def paint_box(v, img, box, u, vv):
    mat = box["mat"]
    F = faces_of(box, u, vv)
    rng = np.random.default_rng(u * 1000 + vv * 7 + v * 131 + 5)
    for k, (x, y, w, h) in F.items():
        if w <= 0 or h <= 0:
            continue
        al = None
        if mat == "head":
            a = head(v, k, h, w, rng)
        elif mat in ("bob", "bob_back", "bob_side", "short"):
            a, al = hair(v, k, h, w, rng, mat)
        elif mat == "torso":
            a = torso(v, k, h, w, rng)
        elif mat in ("upper_r", "upper_l", "fore_l", "fore_r"):
            a = sleeve(v, k, h, w, rng, "fore_l" if mat == "fore_r" else mat)
        elif mat in ("carapace", "carapace_top"):
            a = carapace(h, w, rng, k)
            if mat == "carapace":
                al = np.full((h, w), 255.0)
                if k == "bottom":
                    al[:] = 0
                if k == "front":  # his tiny dark eye slits low on the shell
                    a[h - 4, 3:6] = C["eye"]
                    a[h - 4, w - 6:w - 3] = C["eye"]
                    a[h - 3, 3:6] = mix(a[h - 3, 3:6], C["eye"], 0.5)
                    a[h - 3, w - 6:w - 3] = mix(a[h - 3, w - 6:w - 3], C["eye"], 0.5)
        elif mat.startswith("coat_"):
            a = cloth(h, w, rng, [C["u2"], C["u3"], C["u4"], C["u5"]], soft=0.4)
            if mat in ("coat_back", "coat_side", "coat_front") and k not in ("top", "bottom"):
                a[int(h * 0.6):] = blood(a[int(h * 0.6):], rng, 0.12)
                al = np.full((h, w), 255.0)
                for x in range(w):  # the hem worn ragged
                    al[h - int(rng.integers(0, 3)):, x] = 0
            a = blood(a, rng, 0.04)
        elif mat in ("leg_r", "leg_l"):
            a = leg(v, k, h, w, rng, mat == "leg_r")
        elif mat == "boot":
            a = boot(k, h, w, rng)
        elif mat in ("scarf_ring", "scarf_tail"):
            a = scarf(v, k, h, w, rng, mat)
        elif mat in ("lapel_r", "lapel_l"):
            a = cloth(h, w, rng, outfit(v)["jacket"])
            a = blood(a, rng, 0.04)
            if k == "front":
                edge = w - 1 if mat == "lapel_r" else 0
                a[:, edge] = mix(a[:, edge], C["ink"], 0.45)
        elif mat in ("collar_r", "collar_l"):
            a = cloth(h, w, rng, [C["u2"], C["u3"], C["u4"]], soft=0.2)
            a[-1] = mix(a[-1], C["u0"], 0.5)
        elif mat in ("shaft", "elbow", "socket"):
            a = chitin(h, w, rng, k, seg=3 if mat == "shaft" else 2)
            if mat == "shaft" and k != "top":
                a = blood(a, rng, 0.05, drip=False)
        elif mat == "spike":
            a = chitin(h, w, rng, k, seg=2) * 1.1
        elif mat in ("blade", "chitin_b"):
            a, al = blade(h, w, rng, k, box)
        else:
            raise SystemExit("no painter for " + mat)
        a = shade(a, k)
        if mat not in ("bob", "short", "head") or k != "front":
            a = ink(a, 0.35 if mat in ("blade", "chitin_b", "spike") else 0.45)
        img[y:y + h, x:x + w, :3] = np.clip(a[:h, :w], 0, 255)
        img[y:y + h, x:x + w, 3] = 255 if al is None else al[:h, :w]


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
           "/** GENERATED by tools/gen_gcorp.py (edit the spec there). The Old G Corp. soldiers: mesh (sheet 128x128 at 2x), the",
           " * parts each of the nine shows, and the poses they lie in dead. */",
           "public final class GCorpSoldierMesh {",
           "    private GCorpSoldierMesh() {\n    }\n",
           "    /** The nine, in order: faces A, B, C in tier 1, then tier 2, then tier 3. */",
           "    public static final String[] NAMES = {" + ", ".join(f'"{n}"' for n in NAMES) + "};",
           "    /** The parts some soldiers show and some don't. */",
           "    static final String[] TOGGLED = {" + ", ".join(f'"{n}"' for n in TOGGLED) + "};",
           "    /** Per soldier, per TOGGLED part: shown. */",
           "    static final boolean[][] SHOWS = {"]
    for v in range(len(NAMES)):
        s = shows(v)
        out.append("            {" + ", ".join("true" if t in s else "false" for t in TOGGLED) + "},")
    out.append("    };")
    out.append("    /** The parts the corpse poses move. */")
    out.append("    static final String[] POSED = {" + ", ".join(f'"{n}"' for n in POSED) + "};")
    out.append("    /** Per corpse pose: the root {x, y, z, rx, ry, rz}, then per POSED part {dx, dy, dz, rx, ry, rz}. */")
    out.append("    static final float[][][] CORPSE = {")
    for c in CORPSES:
        rows = []
        (tx, ty, tz), (rx, ry, rz) = c["root"]
        rows.append("{" + ", ".join(fmt(f) for f in (tx, ty, tz, rx, ry, rz)) + "}")
        for n in POSED:
            (dx, dy, dz), (rx, ry, rz) = c.get(n, ((0, 0, 0), find(n)["rot"]))
            rows.append("{" + ", ".join(fmt(f) for f in (dx, dy, dz, rx, ry, rz)) + "}")
        out.append("            {" + ", ".join(rows) + "},")
    out.append("    };")
    out.append("    /** The Head Manager's stance, per POSED part {dx, dy, dz, rx, ry, rz}. */")
    rows = []
    for n in POSED:
        (dx, dy, dz), (rx, ry, rz) = HM_IDLE.get(n, ((0, 0, 0), find(n)["rot"]))
        rows.append("{" + ", ".join(fmt(f) for f in (dx, dy, dz, rx, ry, rz)) + "}")
    out.append("    static final float[][] HM_IDLE = {" + ", ".join(rows) + "};\n")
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


def find(name):
    return next(p for p in PARTS if p["name"] == name)


# ------------------------------------------------------------------------------------------------------------- preview
def rotm(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def world_transforms(pose=None):
    by = {p["name"]: p for p in PARTS}
    cache = {}

    def get(n):
        if n in cache:
            return cache[n]
        p = by[n]
        piv, rot = np.array(p["pivot"], float), p["rot"]
        if pose and n in pose and n != "root":
            d, rot = pose[n]
            piv = piv + np.array(d, float)
        R, T = rotm(*rot), piv
        if p["parent"]:
            PR, PT = get(p["parent"])
            R, T = PR @ R, PR @ T + PT
        elif pose:
            (tx, ty, tz), rr = pose["root"]
            RR = rotm(*rr)
            R, T = RR @ R, RR @ T + np.array([tx, ty, tz], float)
        cache[n] = (R, T)
        return cache[n]

    return {p["name"]: get(p["name"]) for p in PARTS}


def hidden_for(v):
    s = shows(v)
    hide = {t for t in TOGGLED if t not in s}
    out = set()
    for p in PARTS:
        q = p
        while q:
            if q["name"] in hide:
                out.add(p["name"])
                break
            q = find(q["parent"]) if q["parent"] else None
    return out


def render_views(img, v, views, W, H, scale, center, pose=None, floor=False):
    T = world_transforms(pose)
    hid = hidden_for(v)
    corner = {"front": [(0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)], "back": [(1, 0, 1), (0, 0, 1), (0, 1, 1), (1, 1, 1)],
              "right": [(0, 0, 1), (0, 0, 0), (0, 1, 0), (0, 1, 1)], "left": [(1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)],
              "top": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)], "bottom": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)]}
    quads = []
    for p in PARTS:
        if p["name"] in hid:
            continue
        R, Tt = T[p["name"]]
        for bx in p["boxes"]:
            o, s = np.array(bx["o"]), np.array(bx["s"])
            F = faces_of(bx, *bx["uv"])
            for k, cs in corner.items():
                x, y, w, h = F[k]
                if w > 0 and h > 0:
                    pts = (np.array([o + s * np.array(c) for c in cs]) @ R.T + Tt) * np.array([-1, -1, 1])
                    quads.append((pts, (x, y, w, h), None))
    if floor:
        f = np.array([[-8, -24, -8], [8, -24, -8], [8, -24, 24], [-8, -24, 24]], float) * np.array([1, 1, 1])
        quads.append((f, None, (92, 60, 48)))
    ta = np.array(img).astype(np.float32)
    outs = []
    for yaw, pitch in views:
        yr, pr = math.radians(yaw), math.radians(pitch)
        fwd = np.array([math.sin(yr) * math.cos(pr), math.sin(pr), -math.cos(yr) * math.cos(pr)])
        right = np.cross([0, 1, 0], fwd)
        right /= np.linalg.norm(right)
        up = np.cross(fwd, right)
        zb = np.full((H, W), -1e9)
        out = np.zeros((H, W, 3), np.float32)
        out[:] = (50, 54, 60)
        light = np.array([0.35, 0.8, -0.45])
        light /= np.linalg.norm(light)
        for pts, uvr, flat in quads:
            rel = pts - center
            sx, sy, sz = rel @ right * scale + W / 2, -(rel @ up) * scale + H / 2, rel @ fwd
            n = np.cross(pts[3] - pts[0], pts[1] - pts[0])
            if np.linalg.norm(n) < 1e-9:
                continue
            n /= np.linalg.norm(n)
            sh = 0.6 + 0.4 * abs(float(n @ light))
            if uvr:
                tx, ty, tw, th = uvr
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
                zs = zb[y0:y1 + 1, x0:x1 + 1]
                if uvr:
                    u = w0 * uvq[a][0] + w1 * uvq[c2][0] + w2 * uvq[c3][0]
                    v_ = w0 * uvq[a][1] + w1 * uvq[c2][1] + w2 * uvq[c3][1]
                    ui, vi = np.clip(u.astype(int), tx, tx + tw - 1), np.clip(v_.astype(int), ty, ty + th - 1)
                    texel = ta[vi, ui]
                    vis = m & (texel[..., 3] > 127) & (z > zs)
                    col = texel[..., :3] * sh
                else:
                    vis = m & (z > zs)
                    col = np.ones(z.shape + (3,)) * np.array(flat, float)
                if vis.any():
                    zs[vis] = z[vis]
                    out[y0:y1 + 1, x0:x1 + 1][vis] = np.clip(col[vis], 0, 255)
        outs.append(Image.fromarray(out.astype(np.uint8)))
    return outs


def preview(outdir, imgs):
    os.makedirs(outdir, exist_ok=True)
    W, H = 220, 420
    views = ((0, 0), (90, 0), (180, 0), (-35, 12))
    sheet = Image.new("RGB", (W * 4, H * 10), (50, 54, 60))
    for v in range(10):
        for i, im in enumerate(render_views(imgs[v], v, views, W, H, 7.5, np.array([0, -10, 0.0]), pose=HM_IDLE if v == 9 else None)):
            sheet.paste(im, (i * W, v * H))
    sheet.save(os.path.join(outdir, "gcorp_standing.png"))
    W, H = 360, 300
    sheet = Image.new("RGB", (W * 3, H * 9), (50, 54, 60))
    for v in range(9):
        for c in range(3):
            im = render_views(imgs[v], v, ((-30, 55),), W, H, 6.0, np.array([0, -20, 8.0]), pose=CORPSES[c], floor=True)[0]
            sheet.paste(im, (c * W, v * H))
    sheet.save(os.path.join(outdir, "gcorp_corpses.png"))


def main():
    used = pack()
    os.makedirs(TEX_DIR, exist_ok=True)
    imgs = []
    for v, name in enumerate(NAMES):
        img = np.zeros((SHEET, SHEET, 4), np.float32)
        for p in PARTS:
            for bx in p["boxes"]:
                paint_box(v, img, bx, *bx["uv"])
        im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGBA")
        im.save(os.path.join(TEX_DIR, name + ".png"))
        imgs.append(im)
    write_java()
    print(f"{len(PARTS)} parts, {sum(len(p['boxes']) for p in PARTS)} boxes, sheet to y={used}")
    if "--preview" in sys.argv:
        preview(sys.argv[sys.argv.index("--preview") + 1], imgs)


if __name__ == "__main__":
    main()
