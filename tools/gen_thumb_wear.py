"""The Thumb's clothes and weapons with depth (1.5 part 2), after _ref/leiheng (standing art, ID art, SD sheets; reference only):

  the dadao       a long handle wrapped in crimson cloth, a gold square ring for a pommel; a gunmetal revolver block between
                  gold rims with an angular gold guard under it and the hinge at its end; a wide curved blade, crimson marbled
                  dark, a gold edge, gold rungs clamped over its spine, a perforated exhaust muffler along its side.
  the rifle       a Soldato's: crimson wood stock with a cream butt plate, a silver revolver cylinder, a wooden fore-end with gold
                  bands, a steel barrel, a leaf bayonet. Carried across the body at port arms (SOLDATO_ARMS: the arm angles the
                  renderer holds them at).
  the suits       raised notched lapels, the shirt's cream collar points and gold lacing toggles, buttons, pocket flaps, the belt
                  with its rounds and buckle, gold cuffs and gloves, shoes with a welt; Lei Heng's four gold bars and badge; the
                  Soldati's sling and badge (one per rank).
  the overcoat    worn over the shoulders: a back panel, front panels flaring out to the hem with raised gold piping and studs,
                  the lower half flower-printed (Lei Heng's), the coat's shoulders over the arms with a gold rim, the collar up.
  the fedora      a pinched two-tier crown, the cream band raised, the brim's front dipped.
Used by gen_thumb_models.py (python tools/gen_thumb.py models [--preview]).
"""
import math

import gen_thumb_models as tm
from gen_thumb_models import (BAND, BAND_D, BLK, BLK_D, BLK_L, BLK_LL, BRASS, BRASS_L, CR, CR_D, CR_DD, CR_L, CR_LL, CIGAR, CIGAR_D,
                              EMBER, ASH, GLOVE, GLOVE_D, GLOVE_L, GOLD, GOLD_D, GOLD_DD, GOLD_L, GOLD_LL, HAT, HAT_D, HAT_L, LINING,
                              LINING_L, PRINT, SHIRT, SHIRT_L, SHOE, SHOE_L, STEEL, STEEL_D, STEEL_DD, STEEL_L, T_SKIN, T_SKIN_D, TIP,
                              TIP_D, WOOD, WOOD_D, WOOD_L, crimson, gm, hexc, mix, noise, paisley)

CREAM, CREAM_D = hexc(0xE8DCC0), hexc(0xB8A888)
GUN, GUN_L, GUN_D = hexc(0x3A3438), hexc(0x5E565A), hexc(0x221E22)
BL, BL_D, BL_DD, BL_R = hexc(0x6A1624), hexc(0x4A0E18), hexc(0x2A060C), hexc(0xA8283A)   # the blade's crimson and its marbling
WRAP, WRAP_D, WRAP_L = hexc(0x7A1A26), hexc(0x4C0E16), hexc(0x9A2A36)


def solid(c, d=None):
    """One colour, darker on the faces turned away (bottom, back) if d is given."""
    return lambda f, x, y, W, H: (d if (d is not None and f in ('bottom', 'back')) else c)


def gold_bar(f, x, y, W, H):
    if f == 'top':
        return GOLD_LL
    if f == 'bottom':
        return GOLD_DD
    return GOLD_L if y == 0 else (GOLD_D if y == H - 1 else GOLD)


def side_front(f, x, W):
    """How far a side face's pixel is from the box's front edge (the 'right' face meets the front at its right edge, the 'left'
    face at its left)."""
    return W - 1 - x if f == 'right' else x


def exact_box(self, u, v, w, h, d, paint):
    """Sheet.box, but each face painted over exactly the texels Minecraft samples for it (its fractional UV rectangle, as
    Cube lays it out), not a rounded guess: rounding each face on its own drifts a pixel or two along a thin box, and the
    texels the game then samples were never painted (see-through faces). A texel two faces share goes to the one covering
    more of it."""
    K = gm.K
    rects = {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
             'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}
    cover = {}
    for f, (fx, fy, fw, fh) in rects.items():
        x0, y0 = fx * K, fy * K
        x1, y1 = x0 + max(fw * K, 0.5), y0 + max(fh * K, 0.5)
        px0, py0 = math.floor(x0 + 1e-6), math.floor(y0 + 1e-6)
        W, H = max(1, math.ceil(x1 - 1e-6) - px0), max(1, math.ceil(y1 - 1e-6) - py0)
        for y in range(H):
            cy = min(py0 + y + 1, y1) - max(py0 + y, y0)
            for x in range(W):
                cx = min(px0 + x + 1, x1) - max(px0 + x, x0)
                c = paint(f, x, y, W, H)
                if c is None:
                    continue
                at = (px0 + x, py0 + y)
                if cover.get(at, -1) >= cx * cy:
                    continue
                cover[at] = cx * cy
                if len(c) == 2 and isinstance(c[0], tuple):
                    self.put(at[0], at[1], c[0], c[1])
                else:
                    self.put(at[0], at[1], c)


def parts(units):
    """A parts sheet that paints faces where the game samples them ({@link exact_box})."""
    import types
    P = gm.Parts(units)
    P.s.box = types.MethodType(exact_box, P.s)
    return P


# ===================================================================================================== the dadao
HANDLE, HANDLE_D, HANDLE_L = hexc(0x5A1820), hexc(0x3A0E14), hexc(0x7A2A32)
BLOCK, BLOCK_L, BLOCK_D = hexc(0x221D20), hexc(0x3E3639), hexc(0x100C0E)
EDGE, EDGE_L, EDGE_D = hexc(0xE4CC94), hexc(0xF6E8C2), hexc(0xB8975A)
TUBE, TUBE_L, TUBE_D = hexc(0xDCC48E), hexc(0xF0E0B0), hexc(0x9E8048)
CAMO = (hexc(0x1E0A0A), hexc(0x3A1212), hexc(0x7A1818), hexc(0xB02424))   # the blade's red-black camo, dark to bright
GLOW = hexc(0xFF5A30)


def vnoise(x, y, seed, cell=2.5):
    """Smooth value noise (bilinear over a coarse grid of hashes), 0 to 1."""
    gx, gy = x / cell, y / cell
    x0, y0 = math.floor(gx), math.floor(gy)
    fx, fy = gx - x0, gy - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    n = lambda i, j: noise(i, j, seed)
    top = n(x0, y0) * (1 - fx) + n(x0 + 1, y0) * fx
    bot = n(x0, y0 + 1) * (1 - fx) + n(x0 + 1, y0 + 1) * fx
    return top * (1 - fy) + bot * fy


def camo(x, y, seed):
    """Red squiggles through near-black, pixel-fine."""
    v = vnoise(x, y, seed, 1.7) * 0.7 + noise(x, y, seed + 5) * 0.3
    w = vnoise(x + 40, y, seed + 3, 3.0)
    if abs(v - 0.55) < 0.06 + 0.05 * w:
        return CAMO[3] if v > 0.55 else CAMO[2]                   # the squiggles: the contour lines of the noise
    return CAMO[1] if v > 0.62 else CAMO[0]


def wrap_paint(f, x, y, W, H):
    """The handle: dark maroon cloth wound round it, each turn lit along one edge."""
    k = (x + y) % 4 if f in ('left', 'right', 'top', 'bottom') else (x - y) % 4
    return HANDLE_L if k == 0 else (HANDLE_D if k == 3 else HANDLE)


def rim_paint(f, x, y, W, H):
    if f in ('front', 'back'):                                    # the chamber mouths round the rim
        cx, cy = (W - 1) / 2, (H - 1) / 2
        for a in range(6):
            hx, hy = cx + math.cos(a * 1.047) * W * 0.27, cy + math.sin(a * 1.047) * H * 0.27
            if math.hypot(x - hx, y - hy) < 0.75:
                return GUN_D
        return GOLD_L if y < H / 2 else GOLD
    return gold_bar(f, x, y, W, H)


def block_paint(emblem):
    """The revolver block: near-black, its drums' ridges running along it; on each side (emblem) a gold keyhole, three gold
    stripes under it and a gold dot."""
    def p(f, x, y, W, H):
        if f == 'top':
            return BLOCK_L if x % 3 == 1 else BLOCK
        if f == 'bottom':
            return BLOCK_D
        if f in ('front', 'back'):
            return BLOCK_D if (x + y) % 5 else BLOCK
        u = side_front(f, x, W)                                   # 0 at the blade end
        if emblem:
            kx, ky = W - 4, H // 2 - 2                            # the keyhole, toward the handle end
            if (abs(u - kx) <= 1 and abs(y - ky) <= 1 and not (u == kx and y == ky)) or (u == kx and ky + 1 < y <= ky + 3):
                return GOLD_L
            if u == kx and y == ky:
                return BLOCK_D
            if y in (H - 4, H - 3, H - 2) and kx - 3 <= u <= kx - 1 and (y - H) % 2 == 0:
                return GOLD
            if u == kx + 2 and y == H - 3:
                return GOLD_L
        if y % 3 == 0:
            return BLOCK_L                                        # the drums' ridges
        return BLOCK if y % 3 == 1 else BLOCK_D
    return p


def core_paint(seed):
    def p(f, x, y, W, H):
        if f in ('left', 'right'):
            return camo(x + seed * 13, y, seed)
        if f == 'top':
            return CAMO[1]
        return CAMO[0]
    return p


def edge_paint(f, x, y, W, H):
    """The cream-gold edge: a dark bevel line where it meets the blade, bright along the cutting edge."""
    if f == 'bottom':
        return EDGE_L
    if f == 'top':
        return EDGE_D
    if f in ('left', 'right'):
        return EDGE_D if y == 0 else (EDGE_L if y == H - 1 else EDGE)
    return EDGE


def tube_paint(f, x, y, W, H):
    """An exhaust tube on the spine: cream metal pricked with dark holes, its open top glowing."""
    if f == 'top':
        return GLOW if (0 < x < W - 1 and 0 < y < H - 1) else TUBE_D
    if f == 'bottom':
        return TUBE_D
    if 1 <= y <= H - 2 and (x + y) % 2 == 0:
        return TUBE_D                                             # the perforations
    return TUBE_L if y == 0 else TUBE


def add_dadao(P, parent='right_arm', hand=(-1, 8.9, -1.55), rest=0.25):
    # (hand: the fist's middle (-1, 8.5, 0) set 1.6 back along the handle, so the fist closes on the handle, clear of the block)
    """The dadao in the right fist (origin at the fist, the blade forward (-z), its edge down (+y)), as long as he is tall: the
    round handle back through the fist to the diamond ring pommel; the black revolver block ahead of it with the open gold
    guard under it; then dadao_blade on its hinge (turn it down to break it open), four more segments curving gently up to the
    clipped point; the cream edge along it all, six glowing exhaust tubes standing across the spine."""
    gb = gold_bar
    P.add('dadao', parent, hand, [
        ((-0.65, -0.5, -0.8), (1.3, 1.0, 6.9), wrap_paint),             # the round handle
        ((-0.5, -0.65, -0.8), (1.0, 1.3, 6.9), wrap_paint),
        ((-0.8, -0.8, -0.2), (1.6, 1.6, 0.3), gb),                      # its gold rings near the block
        ((-0.8, -0.8, 0.5), (1.6, 1.6, 0.3), gb),
        ((-0.85, -0.85, 6.0), (1.7, 1.7, 0.45), gb),                    # its end collar
        ((-0.9, -0.9, -1.25), (1.8, 1.8, 0.45), gb),                    # the collar into the block
        ((-1.2, -2.3, -4.0), (2.4, 4.9, 2.75), block_paint(True)),      # the block: its back, full height
        ((-1.2, -1.7, -5.5), (2.4, 4.3, 1.5), block_paint(False)),      # its front, stepped down on the spine side
        ((-1.5, -1.5, -5.2), (3.0, 3.5, 3.6), block_paint(False)),      # the drums bulging either side
    ], rot=(rest, 0, 0))
    P.add('dadao_ring', 'dadao', (0, 0, 8.25), [((-0.35, -1.3, -1.3), (0.7, 0.6, 2.6), gb), ((-0.35, 0.7, -1.3), (0.7, 0.6, 2.6), gb),
                                                ((-0.35, -1.3, -1.3), (0.7, 2.6, 0.6), gb), ((-0.35, -1.3, 0.7), (0.7, 2.6, 0.6), gb)],
          rot=(0.785, 0, 0))                                            # the square ring, turned to a diamond
    P.add('dadao_guard1', 'dadao', (0, 2.5, -3.6), [((-0.25, -0.25, 0), (0.5, 0.5, 1.7), gb)], rot=(-0.65, 0, 0))   # the open guard
    P.add('dadao_guard2', 'dadao', (0, 3.5, -2.3), [((-0.25, -0.25, 0), (0.5, 0.5, 3.6), gb)])
    P.add('dadao_guard3', 'dadao', (0, 3.5, 1.3), [((-0.25, -0.25, 0), (0.5, 0.5, 3.2), gb)], rot=(1.1, 0, 0))
    # the blade: segments (length, width, curve) with the edge along each; tubes every three units along the spine
    segs = [('dadao_blade', 'dadao', (0, -1.5, -5.5), 4.4, 3.3, 0.0),
            ('dadao_blade2', 'dadao_blade', (0, 0, -4.4), 4.2, 3.5, -0.03),
            ('dadao_blade3', 'dadao_blade2', (0, 0, -4.2), 4.2, 3.7, -0.03),
            ('dadao_blade4', 'dadao_blade3', (0, 0, -4.2), 4.0, 3.9, -0.04)]
    tubes = [1.5 + 3.05 * k for k in range(6)]
    start = 0.0
    for i, (name, par, piv, L, Wd, r) in enumerate(segs):
        ew = 0.95
        P.add(name, par, piv, [((-0.3, 0, -L), (0.6, Wd - ew, L), core_paint(i)),
                               ((-0.36, -0.15, -L), (0.72, 0.3, L), solid(CAMO[1], CAMO[0])),   # the spine, a touch proud
                               ((-0.22, Wd - ew, -L), (0.45, ew, L), edge_paint)], rot=(r, 0, 0))
        for k, t in enumerate(tubes):
            if start <= t < start + L:
                P.add(f'dadao_tube{k + 1}', name, (0, 0, -(t - start)), [((-0.6, -1.3, -0.45), (1.2, 2.0, 0.9), tube_paint),
                                                                          ((-0.45, -1.3, -0.6), (0.9, 2.0, 1.2), tube_paint)],
                      rot=(0.22, 0, 0))                           # leaning toward the point
        start += L
    # the point: the blade narrowing under the edge as it sweeps up to the spine's end
    P.add('dadao_tip', 'dadao_blade4', (0, 0, -4.0), [((-0.3, 0, -2.0), (0.6, 2.95, 2.0), core_paint(5)),
                                                      ((-0.3, 0, -2.8), (0.6, 1.9, 0.8), core_paint(6)),
                                                      ((-0.3, 0, -3.5), (0.6, 0.9, 0.7), core_paint(7)),
                                                      ((-0.36, -0.15, -3.6), (0.72, 0.3, 3.6), solid(CAMO[1], CAMO[0]))], rot=(-0.05, 0, 0))
    P.add('dadao_edge1', 'dadao_tip', (0, 3.9, 0), [((-0.22, -0.95, -2.1), (0.45, 0.95, 2.1), edge_paint)], rot=(-0.29, 0, 0))
    P.add('dadao_edge2', 'dadao_edge1', (0, 0, -2.1), [((-0.22, -0.95, -3.0), (0.45, 0.95, 3.0), edge_paint)], rot=(-0.8, 0, 0))


# ===================================================================================================== the rifle
def stock_paint(f, x, y, W, H):
    if f in ('front', 'back'):
        return WOOD_D
    if f == 'top':
        return WOOD_L
    g = (x * 3 + y * 7) % 13
    return WOOD_L if (y == 0 or g == 0) else (WOOD_D if (y == H - 1 or g == 6) else WOOD)


def barrel_paint(f, x, y, W, H):
    return STEEL_DD if f in ('front', 'back') else (STEEL if f == 'top' else STEEL_D)


def bayonet_paint(f, x, y, W, H):
    if f in ('front', 'back'):
        return STEEL_D
    if f == 'top':
        return STEEL_L
    if f in ('left', 'right') and y == H // 2:
        return STEEL_D                                            # the fuller
    return STEEL_L if y == 0 else STEEL


def cyl_paint(f, x, y, W, H):
    if f in ('front', 'back'):
        cx, cy = (W - 1) / 2, (H - 1) / 2
        for a in range(6):
            hx, hy = cx + math.cos(a * 1.047) * W * 0.27, cy + math.sin(a * 1.047) * H * 0.27
            if math.hypot(x - hx, y - hy) < 0.7:
                return STEEL_DD
        return STEEL
    if f == 'top':
        return STEEL_L
    return STEEL_D if y % 3 == 2 else (STEEL_L if y == 0 else STEEL)


def rifle_boxes(dz=0.0):
    """The rifle along -z from its wrist (z 0, or dz further on): stock and butt plate behind, the cylinder, fore-end, barrel
    and bayonet ahead."""
    gb = gold_bar
    return [(f, sz, pt) if dz == 0 else ((f[0], f[1], f[2] + dz), sz, pt) for f, sz, pt in _rifle()]


def _rifle():
    gb = gold_bar
    return [
        ((-0.5, -0.45, 3.8), (1.0, 2.1, 3.4), stock_paint),             # the butt
        ((-0.55, -0.5, 7.2), (1.1, 2.2, 0.4), solid(CREAM, CREAM_D)),   # its cream plate
        ((-0.45, -0.45, 0.8), (0.9, 1.6, 3.0), stock_paint),            # the stock narrowing
        ((-0.4, -0.45, -0.2), (0.8, 1.1, 1.0), stock_paint),            # the wrist
        ((-0.8, -0.8, -2.4), (1.6, 1.6, 2.2), cyl_paint),               # the cylinder
        ((-0.9, -0.9, -0.4), (1.8, 1.8, 0.25), rim_paint),
        ((-0.9, -0.9, -2.65), (1.8, 1.8, 0.25), rim_paint),
        ((-0.2, 0.9, -1.8), (0.4, 0.9, 0.4), gb),                      # the trigger guard
        ((-0.2, 1.6, -1.8), (0.4, 0.3, 1.6), gb),
        ((-0.4, -0.45, -10.6), (0.8, 1.0, 8.0), stock_paint),           # the fore-end
        ((-0.55, -0.6, -5.6), (1.1, 1.3, 0.45), gb),                   # its gold bands
        ((-0.55, -0.6, -10.2), (1.1, 1.3, 0.45), gb),
        ((-0.25, -0.85, -13.6), (0.5, 0.5, 11.2), barrel_paint),       # the barrel along its top
        ((-0.12, -1.3, -13.2), (0.25, 0.45, 0.4), barrel_paint),       # the foresight
        ((-0.4, -1.0, -14.2), (0.8, 0.8, 0.6), gb),                    # the bayonet's ring
        ((-0.12, -0.95, -19.0), (0.25, 1.0, 4.8), bayonet_paint),       # the leaf blade
        ((-0.12, -0.75, -20.3), (0.25, 0.55, 1.3), bayonet_paint),      # its point
    ]


def _euler(R):
    """ZYX angles (ModelPart order: x first, then y, then z) of rotation matrix R (rows)."""
    b = -math.asin(max(-1.0, min(1.0, R[2][0])))
    a = math.atan2(R[2][1], R[2][2])
    c = math.atan2(R[1][0], R[0][0])
    return a, b, c


def _arm_dir(a, b):
    """Where an arm (hanging along +y) points, turned xRot a then yRot b."""
    return (math.sin(a) * math.sin(b), math.cos(a), math.sin(a) * math.cos(b))


# the Soldati's port arms: right hand up on the fore-end, left on the wrist (radians; mirrored into ThumbRenderers.SoldatoModel)
SOLDATO_ARMS = {'right': (-1.6, 0.0), 'left': (-0.9, 0.8)}
REACH = 8.4                 # the middle of the fist, down the arm from the shoulder (the arm box ends at 10)
STOCK_GRIP = 2.4            # where the left fist holds the stock, behind the wrist (the fist spans 2 either side: clear of the cylinder)


def _hand(side):
    """The middle of a Soldato's fist at port arms, in body space: down the arm's own centre line (an arm box sits 1 off its
    shoulder pivot, outward)."""
    import preview_humanoid as ph
    a, b = SOLDATO_ARMS[side]
    sx = -1 if side == 'right' else 1
    R = ph.rot(a, b, 0)
    off = R @ [sx * 1.0, REACH, 0.0]
    return (sx * 5 + off[0], 2 + off[1], off[2])


def port_arms():
    """(pivot, rot) of the rifle on the body so it runs from the left hand on its wrist to the right hand on its fore-end."""
    hr, hl = _hand('right'), _hand('left')
    v = [hr[i] - hl[i] for i in range(3)]
    n = math.sqrt(sum(c * c for c in v))
    d = [c / n for c in v]                                        # toward the muzzle
    zl = [-c for c in d]                                          # the rifle's +z (back toward the butt)
    face = (0, 0, -1)                                             # its side turned to face forward
    dot = sum(face[i] * zl[i] for i in range(3))
    xl = [face[i] - dot * zl[i] for i in range(3)]
    m = math.sqrt(sum(c * c for c in xl))
    xl = [c / m for c in xl]
    yl = [zl[1] * xl[2] - zl[2] * xl[1], zl[2] * xl[0] - zl[0] * xl[2], zl[0] * xl[1] - zl[1] * xl[0]]
    R = [[xl[0], yl[0], zl[0]], [xl[1], yl[1], zl[1]], [xl[2], yl[2], zl[2]]]
    wrist = [hl[i] + STOCK_GRIP * d[i] for i in range(3)]         # (the left fist on the stock, STOCK_GRIP behind the wrist)
    return wrist, _euler(R), n


def add_rifle(P):
    piv, rot, span = port_arms()
    P.add('rifle', 'body', tuple(round(c, 3) for c in piv), rifle_boxes(), rot=tuple(round(c, 4) for c in rot))
    # the same rifle in the right fist, pointing ahead, for stabbing and firing (shown instead while fighting)
    P.add('rifle_hand', 'right_arm', (-1, 8.4, 0), rifle_boxes(-STOCK_GRIP), rot=(0, 0, 0))   # (the fist on the stock)
    return span


# ===================================================================================================== the overcoat
def back_panel(seed, printed, hem):
    def p(f, x, y, W, H):
        if f == 'front':                                          # the side toward his back: lining
            return LINING if (x + y) % 7 else LINING_L
        if f in ('top', 'bottom', 'left', 'right'):
            return GOLD_D
        if hem and y >= H - 3:
            return crimson(x, y, seed, printed=False)
        return crimson(x, y, seed, printed=printed)
    return p


def flap_panel(seed, printed, sx):
    outer = 'left' if sx > 0 else 'right'

    def p(f, x, y, W, H):
        if f == outer:
            if side_front(f, x, W) == 1 and y % 6 == 3:
                return GOLD_LL
            return crimson(x + (sx > 0) * 9, y, seed, printed=printed)
        if f in ('top', 'bottom'):
            return GOLD_D
        return LINING if (x + y) % 7 else LINING_L
    return p


def front_panel(seed, printed, sx):
    def p(f, x, y, W, H):
        if f == 'front':
            return crimson(x + (sx > 0) * 7, y, seed, printed=printed)
        if f in ('top', 'bottom'):
            return GOLD_D
        if f == 'back':
            return LINING if (x + y) % 7 else LINING_L
        return CR_D
    return p


def mantle_paint(seed):
    def p(f, x, y, W, H):
        if f == 'bottom':
            return LINING
        if f != 'top' and y == H - 1:
            return CR_D
        return crimson(x, y, seed)
    return p


def add_overcoat(P, seed=60, long=True, gear=False, printed=True):
    """The coat over the shoulders: the back panel to the waist then on down (to the ankles, or the knees if short), the front
    panels flaring out to the hem, every edge piped in raised gold, studs down the fronts; the coat's shoulders over the arms
    with a gold rim; the collar standing up behind the neck."""
    z = 2.4 if not gear else 2.9
    w1, w2 = 17.0, 18.2
    L2 = 11.6 if long else 6.0
    pip = 0.25
    gb = gold_bar
    P.add('cape_1', 'body', (0, 0.2, z), [((-w1 / 2, 0, 0), (w1, 12, 0.6), back_panel(seed, False, False)),
                                          ((-w1 / 2, 0, 0.6), (0.6, 12, pip), gb), ((w1 / 2 - 0.6, 0, 0.6), (0.6, 12, pip), gb)],
          rot=(0.06, 0, 0))
    P.add('cape_2', 'cape_1', (0, 12, 0), [((-w2 / 2, 0, 0), (w2, L2, 0.6), back_panel(seed + 1, printed, True)),
                                           ((-w2 / 2, 0, 0.6), (0.6, L2, pip), gb), ((w2 / 2 - 0.6, 0, 0.6), (0.6, L2, pip), gb),
                                           ((-w2 / 2, L2 - 0.6, 0.6), (w2, 0.6, pip), gb)], rot=(0.04, 0, 0))
    for side, sx in (('r', -1), ('l', 1)):
        for k, (par, half, L, D, flare, fw) in enumerate((('cape_1', w1 / 2, 12.0, 5.2, 0.32, 2.3), ('cape_2', w2 / 2, L2, 5.4, 0.48, 3.4))):
            P.add(f'flap_{side}{k + 1}', par, (half * sx, 0, 0.3), [((-0.3, 0, -D), (0.6, L, D), flap_panel(seed + 3 + k, False, sx))],
                  rot=(0, -sx * flare, 0))
            # the front panel at the side piece's front edge, facing forward; the coat's own front edge (piped gold, studded) inward
            xe, ze = sx * (half + D * math.sin(flare)), 0.3 - D * math.cos(flare)
            xi = xe - sx * fw                                     # the inner (front) edge
            x0 = min(xe, xi)
            boxes = [((x0, 0, ze - 0.6), (fw, L, 0.6), front_panel(seed + 5 + k, printed and k == 1, sx)),
                     ((xi - 0.4, 0, ze - 0.75), (0.8, L, 0.9), gb)]
            if k == 1:
                boxes.append(((x0, L - 0.55, ze - 0.75), (fw, 0.55, 0.9), gb))          # the hem
                boxes.append(((xe - sx * 0.9 - 0.8, L * 0.35, ze - 0.85), (1.6, 0.45, 0.25), gb))   # the gold slit tab
            for y in range(2 if k == 0 else 1, int(L) - 1, 3):
                boxes.append(((xi + sx * 0.6 - 0.25, y, ze - 0.85), (0.5, 0.5, 0.25), solid(GOLD_LL, GOLD_D)))   # studs
            P.add(f'front_{side}{k + 1}', par, (0, 0, 0), boxes)
    infl = 0.3 if gear else 0.0
    for side, x0 in (('r', -8.7), ('l', 3.7)):                      # the coat's shoulders, on the body (they stay put as arms move)
        P.add(f'mantle_{side}', 'body', (0, 0, 0), [((x0, -0.6, -2.6), (5.0, 3.6, 5.2), mantle_paint(seed + 5), infl),
                                                    ((x0 - 0.1, 2.8, -2.7), (5.2, 0.45, 5.4), gb, infl)])
    P.add('collar', 'body', (0, 0.3, z + 0.2), [((-5, -3.0, -0.3), (10, 3.2, 0.6), mantle_paint(seed + 7)),
                                                ((-5.1, -3.3, -0.35), (10.2, 0.4, 0.7), gb)], rot=(-0.3, 0, 0))


def fold_paint(seed, xoff=0, hem=True, print_from=None):
    """Crimson cloth hanging in soft vertical folds (dark in each crease, lit on each ridge), the lining inside, a dark band
    above the hem."""
    def p(f, x, y, W, H):
        if f == 'front':
            return LINING if (x + y) % 7 else LINING_L
        if f in ('top', 'bottom'):
            return CR_DD
        u = x + xoff
        fold = math.sin(u * 0.55 + seed * 1.3 + math.sin(y * 0.15) * 0.6) + 0.3 * math.sin(u * 1.7 + seed)
        c = crimson(u, y, seed, printed=print_from is not None and y >= print_from)
        if fold > 0.9:
            c = mix(c, CR_L, 0.3)
        elif fold < -0.85:
            c = mix(c, CR_DD, 0.4)
        if hem and y >= H - 2:
            c = mix(c, CR_DD, 0.35)
        return c
    return p


def add_cape(P, seed=70, L=16.5, printed=False, gear=False):
    """The coat worn over the shoulders and open at the front, one piece from the shoulders down (to the upper thigh for a
    Soldato, L 16.5; to the ankles for Lei Heng and the Capo gear): the back curved round him (a middle panel, the sides turned
    forward), thin side panels just outside his arms flaring a little to the hem, the fronts edged in raised gold with studs,
    the hem piped, on a long coat the flower print below the waist and the gold slit tab; the coat's shoulders slim on top; the
    collar up behind the neck. Everything hangs off cape_1 (it sways as one)."""
    z = 2.75 + (0.4 if gear else 0)
    long = L > 18
    mid = (8.0 if long else 7.0) + (0.8 if gear else 0)    # (the sides clear the arms: on a player, their sleeves' outer layer too)
    sw, sa = 4.6, 0.24                      # the back's side panels: width, turned forward
    dd, fw = (4.4, 1.8) if long else (4.0, 1.5)
    pf = 12 if printed else None            # (the print starts at the waist)
    gb = gold_bar
    P.add('cape_1', 'body', (0, 0.2, z), [((-mid / 2, 0, 0), (mid, L, 0.5), fold_paint(seed, print_from=pf)),
                                          ((-mid / 2, L - 0.55, 0.45), (mid, 0.55, 0.25), gb)], rot=(0.05 if long else 0.07, 0, 0))
    for side, sx in (('r', -1), ('l', 1)):
        x0 = 0 if sx > 0 else -sw
        P.add(f'cape_s{side}', 'cape_1', (sx * mid / 2, 0, 0), [((x0, 0, 0), (sw, L, 0.5), fold_paint(seed, 9 if sx > 0 else -9, print_from=pf)),
                                                               ((x0, L - 0.55, 0.45), (sw, 0.55, 0.25), gb)], rot=(0, sx * sa, 0))
        flap = [((-0.25, 0, -dd), (0.5, L, dd), flap_panel(seed + 3, printed, sx)),
                ((-0.25 + sx * 0.1, L - 0.55, -dd), (0.5, 0.55, dd), gb)]
        P.add(f'flap_{side}1', f'cape_s{side}', (sx * sw, 0, 0.25), flap, rot=(0, sx * (0.12 - sa), sx * (0.04 if long else 0)))
        xi = -sx * fw
        boxes = [((min(0, xi), 0, -0.5), (fw, L, 0.5), front_panel(seed + 5, printed, sx)),
                 ((xi - 0.35, 0, -0.65), (0.7, L, 0.75), gb),
                 ((min(0, xi), L - 0.55, -0.65), (fw, 0.55, 0.75), gb)]
        for y in range(2, int(L) - 1, 3):
            boxes.append(((xi + sx * 0.75 - 0.25, y, -0.72), (0.5, 0.5, 0.25), solid(GOLD_LL, GOLD_D)))
        P.add(f'front_{side}1', f'flap_{side}1', (0, 0, -dd), boxes)
        if long and sx > 0:                                       # the gold slit tab, on his left side panel
            P.add('cape_tab', f'flap_{side}1', (0, 0, 0), [((0.2, L * 0.55, -dd * 0.55), (0.3, 0.5, 1.6), gb)])
    infl = 0.3 if gear else 0.0
    for side, x0 in (('r', -8.5), ('l', 3.9)):                      # the coat's shoulders, slim, on the body
        P.add(f'mantle_{side}', 'body', (0, 0, 0), [((x0, -0.4, -2.4), (4.6, 2.4, 4.9), mantle_paint(seed + 5), infl),
                                                    ((x0 - 0.1, 1.7, -2.5), (4.8, 0.4, 5.1), gb, infl)])
    P.add('collar', 'body', (0, 0.3, z), [((-4.6, -2.6, -0.3), (9.2, 2.8, 0.5), mantle_paint(seed + 7)),
                                         ((-4.7, -2.9, -0.35), (9.4, 0.4, 0.6), gb)], rot=(-0.3, 0, 0))


# ===================================================================================================== the suits
def lapel_paint(base, light, dark, sx=0):
    """A lapel catching the light: its face between base and light, a bright rim along the outer edge (sx: which side he wears it
    on, 0 for both edges), its inner edge in shadow, dark beneath."""
    def p(f, x, y, W, H):
        if f == 'top':
            return light
        if f in ('bottom', 'back'):
            return dark
        if f in ('left', 'right'):
            return mix(base, dark, 0.4)
        outer = W - 1 if sx > 0 else 0
        inner = 0 if sx > 0 else W - 1
        if x == outer or (sx == 0 and x in (0, W - 1)) or y == 0:
            return light
        if sx and x == inner:
            return mix(base, dark, 0.45)
        return mix(base, light, 0.3)
    return p


def add_lapels(P, base, light, dark, toggle=GOLD, bars=False):
    """Notched lapels standing off the jacket (a diagonal strip each, shoulder to button, its collar above the notch), the
    shirt's cream collar points and gold lacing toggles in the V between them."""
    for side, sx in (('r', -1), ('l', 1)):
        P.add(f'lapel_{side}', 'body', (sx * 3.1, 1.2, -2.0), [((-0.95, 0, -0.34), (1.9, 7.4, 0.34), lapel_paint(base, light, dark, sx))],
              rot=(0, 0, sx * 0.36))
        P.add(f'collar_{side}', 'body', (sx * 2.6, -0.1, -2.0), [((-0.8, 0, -0.3), (1.6, 1.3, 0.3), lapel_paint(base, light, dark, sx))],
              rot=(0, 0, sx * 0.5))
    boxes = [((-1.7, -0.2, -2.4), (1.2, 1.3, 0.3), solid(CREAM, CREAM_D)), ((0.5, -0.2, -2.4), (1.2, 1.3, 0.3), solid(CREAM, CREAM_D)),
             ((-0.15, 1.6, -2.3), (0.3, 4.2, 0.3), solid(toggle))]                    # the collar points, the lacing cord
    for y in (2.2, 3.5, 4.8):
        boxes.append(((-0.9, y, -2.5), (1.8, 0.4, 0.45), gold_bar))                    # the frog toggles
    P.add('shirt', 'body', (0, 0, 0), boxes)
    if bars:                                                      # four gold bars on his left: Capo IIII
        P.add('bars', 'body', (0, 0, 0), [((2.1, 2.2 + i * 0.8, -2.7), (1.5, 0.45, 0.3), gold_bar) for i in range(4)])


def badge_paint(n):
    def p(f, x, y, W, H):
        if f != 'front':
            return GOLD_D
        cx, cy = (W - 1) / 2, (H - 1) / 2
        d = math.hypot(x - cx, y - cy)
        if d > W / 2 - 0.2:
            return GOLD_DD
        if d > W / 2 - 1.2:
            return GOLD_D
        if n:                                                     # chevrons pointing his left, one per rank
            for k in range(n):
                xx = cx - (n - 1) * 0.9 + k * 1.8
                if abs((xx - x) - abs(y - cy) * 0.75 + 0.5) < 0.55 and abs(y - cy) < 2.2:
                    return GOLD_DD
        elif abs(y - cy) < 0.5 and abs(x - cx) < W / 2 - 1.5 or abs((x - cx) - abs(y - cy)) < 0.5 and abs(y - cy) < 2:
            return GOLD_DD                                        # the Thumb's arrow
        return GOLD_LL if y < cy - 1 else (GOLD_L if y < cy + 1 else GOLD)
    return p


def add_badge(P, name, at, n, size=3.2):
    """A round gold badge standing off the chest, its corners rounded by a second box across the first."""
    x, y, z = at
    h = size / 2
    P.add(name, 'body', (x, y, z), [((-h, -h + 0.4, -0.35), (size, size - 0.8, 0.35), badge_paint(n)),
                                    ((-h + 0.4, -h, -0.3), (size - 0.8, size, 0.3), badge_paint(n))])


def add_jacket_bits(P, base, light, dark, buttons=GOLD_L):
    boxes = []
    for y in (8.1, 9.7):
        boxes.append(((-0.55, y, -2.25), (0.6, 0.6, 0.25), solid(buttons, GOLD_D)))
    for x0 in (-3.7, 1.4):
        boxes.append(((x0, 8.8, -2.3), (2.3, 0.6, 0.3), lapel_paint(base, light, dark)))   # pocket flaps
    P.add('jacket', 'body', (0, 0, 0), boxes)


def round_paint(f, x, y, W, H):
    if f == 'bottom' or y >= H - 1:
        return TIP if f != 'bottom' else TIP_D
    return BRASS_L if f in ('top', 'left') or x == 0 else BRASS


def add_belt(P, gear=False, rounds=True, buckle=STEEL_L):
    """The belt round the waist, its buckle, the rounds hanging from it (red tips down)."""
    def belt(f, x, y, W, H):
        if f in ('top', 'bottom'):
            return BLK_D
        return BLK_L if y == 0 else BLK
    g = 0.25 if gear else 0.0
    boxes = [((-4.0, 10.6, -2.0), (8.0, 1.0, 4.0), belt, 0.22 + g),
             ((-0.9, 10.55, -2.55 - g), (1.8, 1.1, 0.35), solid(buckle, STEEL_D))]
    if rounds:
        for x in (-3.4, -2.4, -1.4, 1.0, 2.0, 3.0):
            boxes.append(((x, 11.5, -2.55 - g), (0.5, 1.3, 0.5), round_paint))
        for z in (-1.2, 0.0, 1.2):
            for sx in (-1, 1):
                boxes.append(((sx * 4.25 - 0.25 + sx * g, 11.5, z - 0.25), (0.5, 1.3, 0.5), round_paint))
    P.add('belt', 'body', (0, 0, 0), boxes)


def add_cuffs(P, band=GOLD, glove=True):
    for arm, x0 in (('right_arm', -3.0), ('left_arm', -1.0)):
        boxes = [((x0, 7.3, -2.0), (4.0, 0.7, 4.0), gold_bar, 0.28)]
        if glove:
            boxes.append(((x0, 8.0, -2.0), (4.0, 1.0, 4.0), lambda f, x, y, W, H: GLOVE_L if y == 0 else GLOVE, 0.18))
        P.add('cuff_' + arm[0], arm, (0, 0, 0), boxes)


def add_shoes(P, sole=CREAM_D):
    def shoe(f, x, y, W, H):
        if f == 'bottom':
            return SHOE
        if y == H - 1:
            return sole                                           # the welt
        if f == 'top':
            return SHOE_L
        return SHOE_L if y == 0 else SHOE
    for leg in ('right_leg', 'left_leg'):
        P.add('shoe_' + leg[0], leg, (0, 0, 0), [((-2.0, 10.6, -2.75), (4.0, 1.4, 4.75), shoe, 0.3)])


def sling_paint(f, x, y, W, H):
    if f in ('left', 'right', 'top', 'bottom'):
        return CR_D
    return GOLD_D if x in (0, W - 1) else (CR_L if y % 4 == 0 else CR)


def add_sling(P):
    """The crimson sling over his left shoulder and down to his right hip, front and back."""
    P.add('sling', 'body', (4.0, 0.2, 0), [((-0.7, 0, -2.5), (1.4, 14.2, 0.3), sling_paint), ((-0.7, 0, 2.2), (1.4, 14.2, 0.3), sling_paint)],
          rot=(0, 0, 0.56))


# ===================================================================================================== the fedora
def crown_paint(f, x, y, W, H):
    if f == 'top':
        return HAT_D if abs(x - (W - 1) / 2) < 1 else (HAT_L if y < 3 else HAT)    # the pinch along the crown
    if f == 'bottom':
        return HAT_D
    return HAT_L if y == 0 else (HAT_D if y == H - 1 else HAT)


def crown_low(f, x, y, W, H):
    """The crown's lower tier: plain, darker toward the band."""
    if f in ('top', 'bottom'):
        return HAT
    return HAT_D if y == H - 1 else HAT


def band_paint(f, x, y, W, H):
    if f in ('top', 'bottom'):
        return BAND_D
    return BAND if y == 0 else BAND_D


def brim_paint(f, x, y, W, H):
    if f == 'top':
        return HAT_L if min(x, y, W - 1 - x, H - 1 - y) == 0 else HAT
    return HAT_D


def gold_brim(f, x, y, W, H):
    if f in ('left', 'right', 'front', 'back'):
        return GOLD_L
    if f == 'top':
        return GOLD_L if min(x, y, W - 1 - x, H - 1 - y) == 0 else HAT
    return HAT_D


def add_fedora(P, tilt=0.06, lift=0.0, gold_edge=False):
    """A two-tier crown pinched along the top, the band raised round its foot, the brim with its front dipped."""
    edge = gold_brim if gold_edge else brim_paint
    P.add('hat', 'head', (0, -6.6 - lift, 0), [((-4.6, -2.4, -4.6), (9.2, 2.4, 9.2), crown_low),
                                               ((-3.9, -3.7, -3.9), (7.8, 1.4, 7.8), crown_paint),
                                               ((-4.7, -1.1, -4.7), (9.4, 1.0, 9.4), band_paint),
                                               ((-6.2, -0.2, -3.6), (12.4, 0.4, 10.0), edge)], rot=(tilt, 0, 0))
    P.add('hat_brim', 'hat', (0, 0, -3.6), [((-6.2, -0.2, -2.8), (12.4, 0.4, 2.8), edge)], rot=(0.3, 0, 0))


# ===================================================================================================== the figures
def cigar_paint(f, x, y, W, H):
    """The cigar's body: rolled leaf, its gold band a little way from the lips (the back end)."""
    if f in ('front', 'back'):
        return CIGAR_D
    u = side_front(f, x, W) if f in ('left', 'right') else (H - 1 - y if f == 'top' else y)
    n = W if f in ('left', 'right') else H
    if u in (n - 3, n - 2):
        return GOLD_L
    return CIGAR if (x + y) % 3 else CIGAR_D


def cigar_tip(f, x, y, W, H):
    return EMBER if f == 'front' else ASH


def add_cigar(P, at=(0.9, -1.25, -4.15)):
    P.add('cigar', 'head', at, [((-0.35, -0.35, -2.45), (0.7, 0.7, 2.45), cigar_paint),
                                ((-0.38, -0.38, -2.85), (0.76, 0.76, 0.4), cigar_tip)], rot=(0.22, -0.4, 0))


def lei_parts():
    P = parts(128)
    tm.add_lei_hair(P)
    add_cigar(P)
    add_cape(P, 60, L=23.0, printed=True)
    add_lapels(P, CR, CR_L, CR_DD, bars=True)
    add_badge(P, 'badge', (-3.0, 4.6, -2.35), 0)
    add_jacket_bits(P, CR, CR_L, CR_DD)
    add_belt(P)
    add_cuffs(P)
    add_shoes(P)
    add_dadao(P)
    return P.s, P.parts


def soldato_parts(variant):
    P = parts(128)
    add_fedora(P, tilt=0.08 if variant == 'a' else -0.02)
    add_cape(P, 70 + (variant == 'b'))
    add_lapels(P, BLK, BLK_LL, BLK_D)
    add_sling(P)
    for n in (1, 2, 3):
        add_badge(P, f'badge_{n}', (2.3, 3.3, -2.55), n, size=2.8)
    add_jacket_bits(P, BLK, BLK_LL, BLK_D, buttons=BLK_LL)
    add_belt(P, rounds=False, buckle=GOLD_L)
    add_shoes(P)
    add_rifle(P)
    return P.s, P.parts


def aviator_paint(f, x, y, W, H):
    if f in ('top', 'bottom', 'left', 'right'):
        return GOLD_D
    if f == 'back':                                               # the lenses' backs and the frame, seen past the cheek
        x = W - 1 - x
        lx = x if x < 8 else 15 - x
        if 1 <= lx <= 6 and 1 <= y <= H - 1 and not (y == H - 1 and lx in (1, 6)):
            return hexc(0x120C0A)
        return GOLD_D if ((lx in (0, 7) and y < H - 1) or y == 0) else None
    lx = x if x < 8 else 15 - x
    if 1 <= lx <= 6 and 1 <= y <= H - 1 and not (y == H - 1 and lx in (1, 6)):
        return hexc(0x9A8A70) if (lx == 2 and y == 1) else mix(hexc(0x3A2A20), hexc(0x120C0A), y / (H - 1))
    if (lx in (0, 7) and y < H - 1) or y == 0:
        return GOLD_L
    return None


def gear_parts():
    P = parts(128)
    temple = solid(GOLD_D)
    P.add('aviators', 'head', (0, 0, 0), [((-4.0, -5.4, -4.5), (8, 2.4, 0.3), aviator_paint),
                                          ((-4.3, -5.2, -4.4), (0.3, 0.3, 4.2), temple),
                                          ((4.0, -5.2, -4.4), (0.3, 0.3, 4.2), temple)])
    add_fedora(P, tilt=0.05, lift=0.4, gold_edge=True)
    add_cigar(P, at=(0.9, -1.25, -4.3))
    add_cape(P, 80, L=23.0, printed=True, gear=True)
    P.add('bars', 'body', (0, 0, 0), [((2.0, 0.6 + i * 0.8, -2.65), (1.5, 0.45, 0.3), gold_bar, 0.25) for i in range(4)])
    add_belt(P, gear=True)
    add_dadao(P)
    return P.s, P.parts


# ===================================================================================================== the Thumb suit (armor)
def sleeve_paint(f, x, y, W, H):
    """A suit sleeve ending at the wrist: the black weave, a lighter seam over the cuff, the shirt's cream cuff showing."""
    if f == 'top':
        return BLK
    if f == 'bottom':
        return BLK_D
    if y == H - 1:
        return CREAM if (x + (f == 'back')) % 4 else CREAM_D
    if y == H - 2:
        return BLK_LL
    if f in ('left', 'right') and side_front(f, x, W) == W - 1:
        return BLK_D                                              # the seam down the back of the arm
    return BLK if (x + y) % 8 else BLK_L


def trouser_paint(left):
    def p(f, x, y, W, H):
        if f == 'top':
            return BLK
        if f == 'bottom':
            return BLK_D
        if y >= H - 2:
            return BLK_D if y == H - 1 else BLK                   # the hem (under the shoes when they're worn)
        if f == 'front' and x == W // 2 - 1 + left:
            return BLK_D                                          # the crease
        if f in ('left', 'right') and y < H - 2 and side_front(f, x, W) == W // 2:
            return BLK_L                                          # the side seam
        return BLK if (x + y) % 9 else BLK_L
    return p


def rifle_item_parts():
    """The Soldato's rifle on its own (the item in hand: client SoldatoRifleItem), its wrist at the origin, muzzle -z."""
    P = parts(64)
    P.add('rifle', 'body', (0, 0, 0), rifle_boxes())
    return P.s, P.parts


def suit_parts():
    """The Thumb suit a player wears (armor; models/entity/thumb_suit_parts.json, textures/models/armor/thumb_suit_layer_1/2):
    the Soldati's own black suit, one piece per slot, read by its part names (client ThumbSuitModel):
      head      the crimson fedora (hat, hat_brim)
      chest     the jacket (suit_body), its sleeves (sleeve_*; *_slim for slim arms), lapels, shirt, pocket flaps, belt, and the
                short crimson cape coat with its mantles
      legs      trouser_*;   feet: shoe_*
    The suit sits just over the skin (a player's outer layers are hidden under it), so its details sit where they do on a Soldato."""
    import gen_thumb_models as tm
    P = parts(128)
    add_fedora(P, tilt=0.04)
    P.add('suit_body', 'body', (0, 0, 0), [((-4, 0, -2), (8, 12, 4), tm.s_body, 0.03)])
    P.add('sleeve_r', 'right_arm', (0, 0, 0), [((-3, -2, -2), (4, 10, 4), sleeve_paint, 0.03)])
    P.add('sleeve_l', 'left_arm', (0, 0, 0), [((-1, -2, -2), (4, 10, 4), sleeve_paint, 0.03)])
    P.add('sleeve_r_slim', 'right_arm', (0, 0, 0), [((-2, -2, -2), (3, 10, 4), sleeve_paint, 0.03)])
    P.add('sleeve_l_slim', 'left_arm', (0, 0, 0), [((-1, -2, -2), (3, 10, 4), sleeve_paint, 0.03)])
    add_cape(P, 72)
    add_lapels(P, BLK, BLK_LL, BLK_D)
    add_jacket_bits(P, BLK, BLK_LL, BLK_D, buttons=BLK_LL)
    add_belt(P, rounds=False, buckle=GOLD_L)
    P.add('trouser_r', 'right_leg', (0, 0, 0), [((-2, 0, -2), (4, 12, 4), trouser_paint(0), 0.03)])
    P.add('trouser_l', 'left_leg', (0, 0, 0), [((-2, 0, -2), (4, 12, 4), trouser_paint(1), 0.03)])
    add_shoes(P)
    return P.s, P.parts


# ===================================================================================================== previews
POSES = {'soldato_a': 'port', 'soldato_b': 'port'}
HIDE = ('rifle_hand', 'badge_1', 'badge_2', 'sleeve_r_slim', 'sleeve_l_slim')   # (one badge shown, the rifle in hand only fighting;
                                                                                # the suit's slim sleeves only on slim players)


def preview(name, skin_path, parts_path, spec_path, out):
    """gm.preview with the arms posed as the renderer holds them (the Soldati at port arms) and the hidden parts left out."""
    import json
    import numpy as np
    from PIL import Image
    import preview_humanoid as ph
    pose = {}
    if POSES.get(name) == 'port':
        pose = {arm: (a, b, 0) for arm, (a, b) in (('right_arm', SOLDATO_ARMS['right']), ('left_arm', SOLDATO_ARMS['left']))}
    skin = np.asarray(Image.open(skin_path).convert('RGBA'))
    ptex = np.asarray(Image.open(parts_path).convert('RGBA'))
    spec = json.load(open(spec_path))
    mats, quads, weapon_q = {}, [], []
    for pn, (piv, boxes) in ph.PLAYER.items():
        m = ph.M(np.array(piv, float), pose.get(pn, (0, 0, 0)))
        mats[pn] = m
        for uv, frm, size, inf in boxes:
            for cs, c in ph.box_texels(uv, frm, size, inf, skin):
                quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
    for p in spec['parts']:
        m = mats[p['parent']] @ ph.M(np.array(p['pivot'], float), p['rot'])
        mats[p['name']] = m
        if p['name'] in HIDE or p['parent'] in HIDE:
            continue
        for b in p['boxes']:
            for cs, c in ph.box_texels(b['uv'], b['from'], b['size'], b.get('inflate', 0.0), ptex):
                q = ([(m @ np.array([*q, 1]))[:3] for q in cs], c)
                quads.append(q)
                if p['name'].startswith('dadao'):
                    weapon_q.append(q)
    views = [(0, 6), (35, 8), (90, 4), (180, 6), (215, 8)]
    sheet = Image.new('RGB', (420 * len(views), 546))
    for i, (y, pt) in enumerate(views):
        sheet.paste(ph.render(quads, y, pt), (420 * i, 0))
    sheet.save(out)
    # close-ups: the chest from the front, then the weapon from his right
    weapon = (-8, 13, -6) if POSES.get(name) != 'port' else (-2, 2, -9)
    close = Image.new('RGB', (600 * 3, 780))
    for i, (y, pt, c, sc) in enumerate(((10, 6, (0, 4, 0), 34.0), (35, 10, (0, 4, 0), 30.0), (90, 6, weapon, 20.0))):
        close.paste(ph.render(quads, y, pt, size=600, scale=sc, center=c), (600 * i, 0))
    close.save(out.replace('.png', '_close.png'))
    if weapon_q:                                                  # the dadao alone: from its side, then from above and behind
        c = tuple(np.mean([np.mean(q[0], axis=0) for q in weapon_q], axis=0))
        wimg = Image.new('RGB', (1100 * 2, 1430))
        for i, (y, pt) in enumerate(((90, 0), (60, 30))):
            wimg.paste(ph.render(weapon_q, y, pt, size=1100, scale=30.0, center=c), (1100 * i, 0))
        wimg = wimg.crop((0, 380, 2200, 1050))
        wimg.save(out.replace('.png', '_weapon.png'))
