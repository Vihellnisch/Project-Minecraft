"""The Ring's items and props (Ring update), all painted here (the game's art in _ref/rufo is reference only):

  blood_brush      a long brush-staff after Ring Yi Sang's: a black lacquered shaft ringed in gold, a red cord at the ferrule, a
                   white bristle head; brush_tip is painted pale and tinted in game with the blood you have picked.
                   (models/entity/blood_brush_item_parts.json, rendered in hand; a 32x32 icon for the GUI)
  ring_easel       the easel (block): two front posts, a back leg, a ledge, a linen board the canvas's pixels are drawn on.
  blood_canvas     a canvas hung on a wall (block): a thin pale frame round the linen.
  ring_1..3        The Ring: a silver band with 1, 2 or 3 coils and a red paint drop (icons), and ring_hand_parts.json (coil_1..3
                   on the left hand, the renderer shows as many as the rank).
  ring_suit        the Ring Suit (armor, ring_suit_parts.json + layer textures): the white jacket over a black turtleneck,
                   white trousers, white shoes; icons ring_jacket, ring_trousers, ring_shoes.
  corridor_door    the Corridor door (entity, corridor_door_parts.json): a white door in a tall gold-edged frame, the leaf on its
                   hinge (door_leaf swings), a dark corridor behind it.
  museum_*         the museum: four of the Ring's gory paintings in gold frames (museum_art_0..3, 2x2 blocks), a marble plinth,
                   two sculptures (a bone bouquet, a wired still life of heads).

Block props are built as parts (boxes) and written as block models (bake_block), so one painter serves both. Run:
python tools/gen_ring_items.py [--preview]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_middle as gm             # noqa: E402
import gen_ring_models as rm        # noqa: E402
import gen_thumb_wear as tw         # noqa: E402

HERE, ROOT, A, K = rm.HERE, rm.ROOT, rm.A, rm.K
hexc, mix, noise, vnoise = rm.hexc, rm.mix, rm.noise, rm.vnoise
WH, WH_L, WH_D, WH_DD = rm.WH, rm.WH_L, rm.WH_D, rm.WH_DD
GOLD, GOLD_L, GOLD_LL, GOLD_D, GOLD_DD = rm.GOLD, rm.GOLD_L, rm.GOLD_LL, rm.GOLD_D, rm.GOLD_DD
SILVER, SILVER_D = rm.SILVER, rm.SILVER_D
SILVER_L = hexc(0xEEF0F4)
LAC, LAC_L, LAC_D = hexc(0x1C1618), hexc(0x3A2E30), hexc(0x0C0A0A)
CORD, CORD_D = hexc(0xB0202A), hexc(0x701018)
BRISTLE, BRISTLE_D, BRISTLE_L = hexc(0xE8E2D4), hexc(0xC2B8A4), hexc(0xFAF6EC)
TIP, TIP_D = hexc(0xF4F4F4), hexc(0xD4D4D4)                       # (tinted in game)
LINEN, LINEN_D, LINEN_L = hexc(0xE8E0CC), hexc(0xCFC5AE), hexc(0xF4EEDE)
WOOD, WOOD_D, WOOD_L = hexc(0x6A4A30), hexc(0x4A321E), hexc(0x8A6444)
MARBLE, MARBLE_D, MARBLE_L = hexc(0xE8E6E2), hexc(0xC4C0BA), hexc(0xF8F7F4)
BONE, BONE_D, BONE_L = hexc(0xE6DCC4), hexc(0xB8A888), hexc(0xF6F0E0)
BLOOD, BLOOD_D, BLOOD_L, BLOOD_DD = hexc(0x8E1018), hexc(0x5A0810), hexc(0xC02028), hexc(0x30040A)
WIRE, WIRE_D = hexc(0x8A8C92), hexc(0x55575E)
VOID, VOID_L = hexc(0x0E0A10), hexc(0x24141C)
Icon = gm.Icon


def solid(c, d=None):
    return lambda f, x, y, W, H: (d if (d is not None and f in ('bottom', 'back', 'right')) else c)


# ===================================================================================================== the blood brush
def lacquer(f, x, y, W, H):
    if f in ('top', 'bottom'):
        return LAC_D
    return LAC_L if (x == 0 and f in ('front', 'right')) else (LAC_D if x == W - 1 else LAC)


def gold_ring(f, x, y, W, H):
    return GOLD_L if y == 0 else (GOLD_D if y == H - 1 else GOLD)


def bristles(f, x, y, W, H):
    if f == 'top':
        return BRISTLE_D
    k = (x + (y // 2)) % 3
    return BRISTLE_L if k == 0 else (BRISTLE_D if k == 2 and x % 2 else BRISTLE)


def tip_paint(f, x, y, W, H):
    return TIP_D if (x + y) % 3 == 0 else TIP


def brush_parts():
    """The brush on its own, its grip at the origin, the shaft up (-y): butt cap, shaft (two gold rings), ferrule, a red cord
    with a tassel, the bristle head tapering to the tip (brush_tip: tinted)."""
    P = tw.parts(64)
    P.add('brush_butt', 'body', (0, 0, 0), [((-0.75, 9.0, -0.75), (1.5, 1.4, 1.5), gold_ring)])
    P.add('brush_shaft', 'body', (0, 0, 0), [((-0.55, -24.0, -0.55), (1.1, 33.2, 1.1), lacquer),
                                             ((-0.7, -6.0, -0.7), (1.4, 0.8, 1.4), gold_ring),
                                             ((-0.7, 3.0, -0.7), (1.4, 0.8, 1.4), gold_ring)])
    P.add('brush_ferrule', 'body', (0, 0, 0), [((-0.85, -26.6, -0.85), (1.7, 2.8, 1.7), gold_ring)])
    P.add('brush_cord', 'body', (0.85, -25.0, 0), [((0, 0, -0.2), (0.4, 5.0, 0.4), solid(CORD, CORD_D))], rot=(0, 0, -0.15))
    P.add('brush_tassel', 'brush_cord', (0.2, 5.0, 0), [((-0.6, 0, -0.6), (1.2, 2.6, 1.2), lambda f, x, y, W, H: CORD if (x + y) % 2 else CORD_D)])
    P.add('brush_head', 'body', (0, 0, 0), [((-1.25, -31.4, -1.25), (2.5, 4.9, 2.5), bristles)])
    P.add('brush_tip', 'body', (0, 0, 0), [((-1.0, -33.6, -1.0), (2.0, 2.4, 2.0), tip_paint),
                                           ((-0.55, -35.0, -0.55), (1.1, 1.6, 1.1), tip_paint)])
    return P


def icon_line(ic, x0, y0, x1, y1, w, col):
    dx, dy = x1 - x0, y1 - y0
    for y in range(32):
        for x in range(32):
            t = max(0, min(1, ((x - x0) * dx + (y - y0) * dy) / (dx * dx + dy * dy)))
            d = math.hypot(x - (x0 + t * dx), y - (y0 + t * dy))
            if d <= w:
                ic.put(x, y, col(t, d / w) if callable(col) else col)


def icon_brush():
    ic = Icon()
    icon_line(ic, 3, 29, 21, 11, 0.9, lambda t, d: LAC_L if d < 0.4 else LAC)
    for t in (0.18, 0.62):
        x, y = 3 + 18 * t, 29 - 18 * t
        icon_line(ic, x - 0.6, y + 0.6, x + 0.6, y - 0.6, 1.2, GOLD)
    icon_line(ic, 21, 11, 23, 9, 1.3, lambda t, d: GOLD_L if d < 0.5 else GOLD_D)
    icon_line(ic, 22, 12, 22, 17, 0.6, CORD)
    icon_line(ic, 23, 9, 27, 5, 2.0, lambda t, d: BRISTLE_L if d < 0.4 else BRISTLE)
    icon_line(ic, 27, 5, 29, 3, 1.6, lambda t, d: BLOOD_L if d < 0.5 else BLOOD)
    ic.outline((24, 10, 12))
    return ic.save('blood_brush')


# ===================================================================================================== the canvas and easel
def linen(f, x, y, W, H):
    if f != 'front':
        return LINEN_D if f in ('back', 'bottom') else LINEN
    k = (x + y) % 4
    return LINEN_L if k == 0 else (LINEN_D if (x * 3 + y) % 7 == 0 else LINEN)


def wood(seed):
    def p(f, x, y, W, H):
        t = vnoise(x * 3, y * 0.4, seed, 3.0)
        return WOOD_D if t < 0.3 else (WOOD_L if t > 0.78 else WOOD)
    return p


def easel_parts():
    """In block space: y 0 the floor, up -y; x, z -8..8. The board faces north (-z)."""
    P = tw.parts(64)
    for i, x in enumerate((-6.0, 5.0)):
        P.add(f'post_{i}', 'body', (0, 0, 0), [((x, -28.0, -1.0), (1.0, 28.0, 1.0), wood(300 + i))])
    P.add('back_leg', 'body', (0, -26.0, 0.0), [((-0.5, 0, -0.5), (1.0, 27.5, 1.0), wood(303))], rot=(math.pi / 8, 0, 0))
    P.add('ledge', 'body', (0, 0, 0), [((-7.0, -9.5, -2.6), (14.0, 1.0, 2.6), wood(304))])
    P.add('top_bar', 'body', (0, 0, 0), [((-6.0, -28.5, -1.6), (12.0, 1.2, 1.2), wood(305))])
    P.add('board', 'body', (0, 0, 0), [((-6.5, -24.5, -2.1), (13.0, 15.0, 0.6), linen)])
    return P


def canvas_parts():
    """The canvas on a wall: hung on the block's north face (z -8), the linen facing south (+z: into the room)."""
    P = tw.parts(64)
    frame = lambda f, x, y, W, H: LINEN_D if f in ('back', 'front') else WOOD_L
    P.add('frame', 'body', (0, 0, 0), [((-8.0, -16.0, -8.0), (16.0, 1.0, 1.4), frame), ((-8.0, -1.0, -8.0), (16.0, 1.0, 1.4), frame),
                                       ((-8.0, -15.0, -8.0), (1.0, 14.0, 1.4), frame), ((7.0, -15.0, -8.0), (1.0, 14.0, 1.4), frame)])
    P.add('linen', 'body', (0, 0, 0), [((-7.0, -15.0, -7.9), (14.0, 14.0, 0.8), lambda f, x, y, W, H: linen('front', x, y, W, H))])
    return P


def icon_canvas():
    ic = Icon()
    for y in range(4, 28):
        for x in range(5, 27):
            edge = x in (5, 26) or y in (4, 27)
            ic.put(x, y, WOOD_L if edge else (LINEN_L if (x + y) % 4 == 0 else LINEN))
    ic.outline((40, 30, 20))
    ic.save('blood_canvas')
    ic = Icon()                                                   # a signed canvas: a red stroke and a splash on it
    for y in range(4, 28):
        for x in range(5, 27):
            edge = x in (5, 26) or y in (4, 27)
            c = WOOD_L if edge else LINEN
            if not edge:
                if abs((y - 16) - 5 * math.sin(x * 0.45)) < 1.6:
                    c = BLOOD
                if math.hypot(x - 19, y - 10) < 3.2 - noise(x, y, 3):
                    c = BLOOD_L
                if math.hypot(x - 10, y - 22) < 2.2:
                    c = hexc(0x2A60A0)
            ic.put(x, y, c)
    ic.outline((40, 30, 20))
    ic.save('blood_canvas_signed')
    ic = Icon()                                                   # the easel
    icon_line(ic, 8, 30, 13, 3, 0.8, WOOD)
    icon_line(ic, 24, 30, 19, 3, 0.8, WOOD)
    icon_line(ic, 16, 3, 16, 30, 0.6, WOOD_D)
    for y in range(6, 20):
        for x in range(8, 25):
            ic.put(x, y, WOOD_L if (x in (8, 24) or y in (6, 19)) else LINEN)
    icon_line(ic, 6, 20.5, 26, 20.5, 0.8, WOOD_D)
    ic.outline((40, 30, 20))
    ic.save('ring_easel')


# ===================================================================================================== The Ring
def coil_paint(f, x, y, W, H):
    return SILVER_L if y == 0 else (SILVER_D if y == H - 1 or f in ('bottom', 'back') else SILVER)


def ring_hand_parts():
    """The Ring on the left hand (arm local: x -1..3, y -2..10, z -2..2): coil_1..3, each a band round the hand a little above
    the last, joined by a short diagonal (the coil's turn); coil_1 carries a red paint drop on the back of the hand."""
    P = tw.parts(64)
    for k in range(3):
        y = 8.7 - 0.9 * k
        P.add(f'coil_{k + 1}', 'left_arm', (0, 0, 0), [((-1.2, y, -2.2), (4.4, 0.5, 4.4), coil_paint),
                                                     ((2.95, y - 0.45, -1.0), (0.3, 0.5, 2.0), coil_paint)])
    P.add('coil_drop', 'coil_1', (0, 0, 0), [((0.4, 8.35, -2.55), (1.2, 1.2, 0.5), lambda f, x, y, W, H: BLOOD_L if (x + y) == 0 else BLOOD)])
    return P


def icon_ring(n):
    ic = Icon()
    for k in range(n):                                            # each coil an ellipse, stacked
        cy = 19 - k * 4.0
        for y in range(32):
            for x in range(32):
                u, v = (x - 15.5) / 9.5, (y - cy) / 4.2
                d = math.hypot(u, v)
                if 0.68 <= d <= 1.0:
                    lit = -u * 0.4 - v * 0.9
                    c = SILVER_L if lit > 0.35 else (SILVER if lit > -0.2 else SILVER_D)
                    back = v < 0 and d < 0.86
                    ic.put(x, y, mix(c, SILVER_D, 0.4) if back else c)
    for y in range(32):                                           # the paint drop on the front of the lowest coil
        for x in range(32):
            if math.hypot(x - 15.5, (y - 23.0) * 1.2) < 2.6 or (abs(x - 15.5) < 1.0 and 23 <= y <= 27):
                ic.put(x, y, BLOOD_L if (x < 15 and y < 23) else BLOOD)
    ic.outline((20, 20, 28))
    return ic.save(f'the_ring_{n}')


def icon_pass():
    """The Corridor Pass: a white card edged in gold, a little white door on it, a red thumbprint for a seal."""
    ic = Icon()
    for y in range(6, 27):
        for x in range(4, 28):
            edge = x in (4, 27) or y in (6, 26)
            c = GOLD_D if edge else (GOLD if x in (5, 26) or y in (7, 25) else (WH_L if (x + y) % 9 else WH))
            ic.put(x, y, c)
    for y in range(10, 23):                                       # the door, its gold frame and knob
        for x in range(12, 21):
            fr = x in (12, 20) or y == 10
            ic.put(x, y, GOLD if fr else (WH_D if x > 16 else WH))
    ic.put(18, 17, GOLD_L)
    for y in range(32):                                           # the seal
        for x in range(32):
            d = math.hypot(x - 23.5, y - 22.5)
            if d < 3.2:
                ic.put(x, y, BLOOD_L if (d < 1.4 or (x + y) % 3 == 0) else BLOOD)
    ic.outline((20, 16, 10))
    return ic.save('corridor_pass')


def icon_invite():
    """A Gallery Invitation (it calls Rufo): a white envelope edged in gold, its flap shut with a blood-red wax seal pressed with
    a coiled ring, and a brushstroke of red across the corner."""
    ic = Icon()
    for y in range(8, 25):
        for x in range(3, 29):
            edge = x in (3, 28) or y in (8, 24)
            ic.put(x, y, GOLD_D if edge else (GOLD if x in (4, 27) or y in (9, 23) else (WH_L if (x * 3 + y) % 11 else WH)))
    for x in range(4, 28):                                        # the flap: a V down to the seal
        d = abs(x - 15.5)
        y = int(9 + (12.5 - d) * 0.62)
        if 9 <= y <= 23:
            ic.put(x, y, GOLD_D if d > 1.5 else GOLD)
            if y + 1 <= 23:
                ic.put(x, y + 1, WH_D)
    for y in range(32):                                           # the wax seal, a ring pressed into it
        for x in range(32):
            d = math.hypot(x - 15.5, y - 17.0)
            if d < 4.4:
                ring = 1.6 <= d <= 2.6
                ic.put(x, y, BLOOD_D if ring else (BLOOD_L if (x < 15 and y < 16) else BLOOD))
    for k in range(9):                                            # a brushstroke of red over the corner
        x, y = 20 + k, 22 - k // 2
        ic.put(x, y, BLOOD)
        if k % 3:
            ic.put(x, y + 1, BLOOD_L if k < 5 else BLOOD)
    ic.outline((20, 16, 10))
    return ic.save('gallery_invitation')


def icon_thread():
    """A Ring Thread: a hank of red thread wound round itself, a gold strand through it, a loose end trailing a drop."""
    ic = Icon()
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 14.5, (y - 14.5) * 1.15)
            if d < 8.5:
                band = math.sin((x * 0.7 + y * 0.6) * 1.4)
                c = BLOOD_L if band > 0.55 else (BLOOD_D if band < -0.5 else BLOOD)
                if abs(math.sin((x * 0.5 - y * 0.8) * 0.8)) < 0.16:
                    c = GOLD_L
                if d > 7.6:
                    c = BLOOD_DD
                ic.put(x, y, c)
    for t in range(12):                                           # the loose end
        ic.put(20 + t // 2, 20 + t, BLOOD_L if t % 2 else BLOOD)
    for y in range(32):
        for x in range(32):
            if math.hypot(x - 26.5, (y - 30.0) * 1.2) < 1.6:
                ic.put(x, y, BLOOD_L)
    ic.outline((24, 6, 8))
    return ic.save('ring_thread')


def icon_card():
    """The Ring Fauvist Docent's Identity card: a white printed card edged in gold, a red and blue paint splash across it,
    three gold claw marks over a silver coil."""
    ic = Icon()
    for y in range(2, 30):
        for x in range(7, 25):
            if x in (7, 24) and y in (2, 29):
                continue
            edge = x in (7, 24) or y in (2, 29)
            inner = x in (8, 23) or y in (3, 28)
            grain = ((x * 7 + y * 13) % 5 == 0)
            ic.put(x, y, GOLD if edge else GOLD_D if inner else (WH_D if grain else WH_L if y < 9 else WH))
    for y in range(4, 28):                                        # the splash: red top-left into blue bottom-right
        for x in range(9, 23):
            u = math.sin(x * 0.9 + y * 0.4) + math.cos(y * 0.7 - x * 0.3)
            if abs((x - 9) - (y - 4) * 0.55) < 3.2 + u:
                ic.put(x, y, BLOOD_L if u > 0.9 else BLOOD if y < 17 else rm.FUR_L if u > 0.6 else rm.FUR)
    for y in range(32):                                           # the coil
        for x in range(32):
            d = math.hypot((x - 16) / 5.5, (y - 21) / 2.4)
            if 0.7 <= d <= 1.0:
                ic.put(x, y, SILVER_L if y < 21 else SILVER)
    for k in range(3):                                            # three claw marks raked down over it
        x0 = 12 + k * 3.6
        icon_line(ic, x0, 6, x0 + 2.5, 17, 0.75, lambda t, d: GOLD_L if d < 0.45 else GOLD_D)
    ic.outline((40, 30, 16))
    return ic.save('ring_card')


def icon_claw():
    """Rufo's Claw: the blue-furred bear paw, a black band with its gold brushwork at the wrist, five gold claws."""
    ic = Icon()
    for y in range(32):
        for x in range(32):
            d = math.hypot((x - 13) / 9.5, (y - 17) / 8.5)
            if d < 1:
                tuft = math.sin(x * 1.7 + y * 0.9) > 0.55
                ic.put(x, y, rm.FUR_L if (d < 0.55 and tuft) else rm.FUR if d < 0.85 else rm.FUR_D)
    for y in range(8, 27):                                        # the band
        for x in range(3, 7):
            ic.put(x, y, GOLD_L if (y + x) % 5 == 0 else rm.BAND_L if x == 3 else rm.BAND)
    for k, (cx, cy) in enumerate(((20, 9), (23, 13), (24, 18), (23, 23), (19, 26))):
        ex, ey = cx + 6 - abs(k - 2), cy + (k - 2) * 1.6
        icon_line(ic, cx, cy, ex, ey, 1.05 - k * 0.04, lambda t, d: GOLD_LL if d < 0.35 and t < 0.6 else GOLD if t < 0.75 else GOLD_D)
    for y in range(32):                                           # the pad
        for x in range(32):
            if math.hypot(x - 15.5, (y - 17) * 1.1) < 2.6:
                ic.put(x, y, rm.BRN_D)
    ic.outline((10, 14, 30))
    return ic.save('rufo_claw')


# ===================================================================================================== the Ring Suit
def suit_parts():
    """The Ring Suit (armor), read by part names like the Thumb suit: chest suit_body, sleeve_*(_slim), lapel_*, jacket_hem;
    legs trouser_*; feet shoe_*."""
    cw = rm.STUDENTS['fauvist_bird_a']                            # (no chain on the shirt)
    body = rm.s_body(cw)
    arm = rm.s_arm(cw, False)

    def sleeve(f, x, y, W, H):
        if f == 'bottom':
            return WH_D
        if y >= H - 2:
            return WH_DD if y == H - 1 else WH_L                  # the cuff
        return arm(f, x, y, W, 24)
    P = tw.parts(128)
    P.add('suit_body', 'body', (0, 0, 0), [((-4, 0, -2), (8, 12, 4), body, 0.03)])
    P.add('sleeve_r', 'right_arm', (0, 0, 0), [((-3, -2, -2), (4, 10, 4), sleeve, 0.03)])
    P.add('sleeve_l', 'left_arm', (0, 0, 0), [((-1, -2, -2), (4, 10, 4), sleeve, 0.03)])
    P.add('sleeve_r_slim', 'right_arm', (0, 0, 0), [((-2, -2, -2), (3, 10, 4), sleeve, 0.03)])
    P.add('sleeve_l_slim', 'left_arm', (0, 0, 0), [((-1, -2, -2), (3, 10, 4), sleeve, 0.03)])
    rm.add_student_lapels(P)                                      # lapels, jacket hem, shoes
    leg = rm.s_leg(cw, False)
    trouser = lambda f, x, y, W, H: leg(f, x, y, W, H + 2) if f not in ('top', 'bottom') else leg(f, x, y, W, H)
    P.add('trouser_r', 'right_leg', (0, 0, 0), [((-2, 0, -2), (4, 12, 4), trouser, 0.03)])
    P.add('trouser_l', 'left_leg', (0, 0, 0), [((-2, 0, -2), (4, 12, 4), trouser, 0.03)])
    return P


def icon_suit():
    ic = Icon()                                                   # the jacket
    for y in range(4, 29):
        for x in range(4, 28):
            mid = abs(x - 15.5)
            arm = (x < 9 or x > 22)
            if arm and (y > 24 or (x < 5 or x > 26)):
                continue
            c = WH if (x + y) % 6 else WH_D
            if not arm and mid < 4.5 - (y - 4) * 0.28 and y < 18:
                c = rm.SHIRT_B
            elif not arm and mid < 5.6 - (y - 4) * 0.28 and y < 18:
                c = WH_DD
            if y == 20 and 15 <= x <= 16:
                c = GOLD
            if x in (9, 22) and not arm:
                c = WH_DD
            ic.put(x, y, c)
    ic.outline((60, 60, 68))
    ic.save('ring_jacket')
    ic = Icon()                                                   # the trousers
    for y in range(3, 30):
        for x in range(8, 24):
            if y > 9 and 15 <= x <= 16:
                continue
            ic.put(x, y, WH_D if (x in (11, 20) and y > 9) else (WH_L if y == 3 else WH))
    ic.outline((60, 60, 68))
    ic.save('ring_trousers')
    ic = Icon()                                                   # the shoes
    for ox, oy, back in ((5, 6, True), (2, 15, False)):
        for y in range(9):
            for x in range(20):
                if (y < 3 and x > 8) or (y >= 7 and x < 1):
                    continue
                c = WH_DD if y == 8 else (WH_L if y == 0 or (x == 2 and y < 4) else WH)
                ic.put(ox + x, oy + y, mix(c, WH_DD, 0.35) if back else c)
    ic.outline((60, 60, 68))
    ic.save('ring_shoes')


# ===================================================================================================== the Corridor door
def door_white(seed):
    def p(f, x, y, W, H):
        if f in ('top', 'bottom', 'left', 'right'):
            return WH_D
        t = 0.5 + 0.25 * math.sin(y * 0.15 + seed) + 0.1 * math.sin(x * 0.7)
        return WH_L if t > 0.75 else WH
    return p


def leaf_paint(f, x, y, W, H):
    """The leaf: two tall gold-edged panels over one short one, front and back."""
    if f not in ('front', 'back'):
        return WH_D
    c = door_white(7)(f, x, y, W, H)
    m = 3
    panels = ((m, m, W - m - 1, int(H * 0.62)), (m, int(H * 0.62) + 3, W - m - 1, H - m - 1))
    for x0, y0, x1, y1 in panels:
        if x0 <= x <= x1 and y0 <= y <= y1:
            if x in (x0, x1) or y in (y0, y1):
                return GOLD_D if (x == x1 or y == y1) else GOLD_L
            if x in (x0 + 1, x1 - 1) or y in (y0 + 1, y1 - 1):
                return WH_D
    return c


def door_parts():
    """The door stands on y 0 facing north (-z): the frame 16 wide, 34 tall; door_leaf on its hinge at x -6 (opens to -z);
    door_void, the corridor glimpsed behind it (shown open), sits inside the frame."""
    P = tw.parts(128)
    rim = lambda f, x, y, W, H: GOLD_L if (f == 'front' and (x == 0 or y == 0)) else (GOLD_D if f in ('back', 'bottom', 'right') else GOLD)
    jamb = door_white(3)
    P.add('door_frame', 'body', (0, 0, 0), [((-8.0, -34.0, -1.5), (2.0, 34.0, 3.0), jamb), ((6.0, -34.0, -1.5), (2.0, 34.0, 3.0), jamb),
                                            ((-8.0, -36.0, -1.5), (16.0, 2.0, 3.0), jamb),
                                            ((-8.6, -36.6, -1.8), (17.2, 0.8, 3.6), rim),        # the cornice
                                            ((-8.4, -34.0, -1.9), (0.6, 34.0, 0.6), rim), ((7.8, -34.0, -1.9), (0.6, 34.0, 0.6), rim),
                                            ((-8.4, -34.6, -1.9), (16.8, 0.6, 0.6), rim)])
    P.add('door_step', 'body', (0, 0, 0), [((-8.4, -0.6, -2.2), (16.8, 0.6, 4.4), solid(MARBLE, MARBLE_D))])
    voidp = lambda f, x, y, W, H: (VOID_L if (f == 'front' and abs(x - (W - 1) / 2) < W * 0.18 and y > H * 0.25) else VOID)
    P.add('door_void', 'body', (0, 0, 0), [((-6.0, -34.0, 0.6), (12.0, 34.0, 0.4), voidp)])
    P.add('door_leaf', 'body', (-6.0, 0, -0.4), [((0, -33.8, -0.4), (12.0, 33.6, 0.8), leaf_paint)])
    knob = lambda f, x, y, W, H: GOLD_LL if (f == 'front' and x == 0 and y == 0) else GOLD
    P.add('door_knob', 'door_leaf', (10.4, -16.0, -0.4), [((-0.5, -0.5, -0.8), (1.0, 1.0, 0.8), knob), ((-0.5, -0.5, 0.8), (1.0, 1.0, 0.8), knob)])
    return P


# ===================================================================================================== the museum
def art_paint(n, W=64, H=64):
    """The Ring's paintings (64 x 64 px), all our own: 0 'Rouge Study' (a figure pulled open over a crimson field, drips),
    1 'Still Life with Coils' (red coils and bones on a table), 2 'Portrait in Bleu' (a stitched face in blue strokes, one
    button eye, a red mouth), 3 'Palette Vibrante' (a burst of every mob's blood)."""
    px = np.zeros((H, W, 3), np.uint8)
    rnd = lambda x, y, s: noise(x, y, s)
    for y in range(H):
        for x in range(W):
            if n == 0:
                c = mix(BLOOD_D, BLOOD, vnoise(x, y, 400, 6.0))
                fx, fy = abs(x - 31.5), y - 30
                body = (fx < 6 and -14 < fy < 14) or (fx < 3.5 and -22 < fy <= -14)     # head and torso
                arms = abs(fy + 8 - fx * 0.55) < 2.2 and fx < 20
                legs = fy >= 14 and abs(fx - 4 - (fy - 14) * 0.35) < 2.2 and fy < 30
                if body or arms or legs:
                    c = BONE if rnd(x, y, 401) > 0.15 else BONE_D
                    if fx < 3 and -8 < fy < 10:
                        c = BLOOD_DD if (fy % 3) else BLOOD_L                         # opened: the ribs
                drip = (x * 7) % 11 == 0 and y > 40 + (x % 5) * 2
                if drip:
                    c = BLOOD_DD
            elif n == 1:
                c = mix(hexc(0x2A1A14), hexc(0x4A2E1E), vnoise(x, y, 410, 8.0))
                if y > 44:
                    c = WOOD_D if (y == 45) else mix(WOOD, WOOD_D, (y - 44) / 20)
                for cx, cy, r in ((22, 36, 8), (40, 38, 6.5), (31, 30, 5)):
                    d = math.hypot(x - cx, (y - cy) * 1.2)
                    if d < r:
                        ring_ = int(d * 1.3 + math.atan2(y - cy, x - cx) * 1.2) % 3
                        c = BLOOD_L if ring_ == 0 else (BLOOD if ring_ == 1 else BLOOD_D)
                if abs((y - 42) + (x - 12) * 0.25) < 1.4 and 8 < x < 52:
                    c = BONE_L if x % 9 else BONE_D                                   # a long bone across
                if math.hypot(x - 52, y - 40) < 2.4 or math.hypot(x - 8, y - 45) < 2.0:
                    c = BONE
            elif n == 2:
                stroke = int((x + y * 0.4 + vnoise(x, y, 420, 5.0) * 6) / 4) % 4
                c = (hexc(0x1A3060), hexc(0x2A60A0), hexc(0x4A86C8), hexc(0x122040))[stroke]
                d = math.hypot((x - 31.5) / 18, (y - 30) / 23)
                if d < 1.0:
                    c = (hexc(0x6A9AD0), hexc(0x8AB4E0), hexc(0x4A7AB8), hexc(0xA8C8EC))[(stroke + int(d * 4)) % 4]
                    if abs(x - 31.5) < 0.8 and y < 50:
                        c = GOLD if y % 4 == 0 else hexc(0x1A1A22)                   # the stitched seam
                    if math.hypot(x - 23, y - 25) < 4.2:
                        c = GOLD if math.hypot(x - 23, y - 25) > 3.0 else (hexc(0xF0F0F0) if (x, y) == (22, 24) else hexc(0x0A0A0C))
                    if 37 <= x <= 44 and 24 <= y <= 26:
                        c = hexc(0x0A0A0C)
                    if abs(y - 41 - 2.5 * math.sin((x - 24) * 0.4)) < 1.4 and 22 < x < 41:
                        c = BLOOD_L if x % 2 else BLOOD
            else:
                c = mix(hexc(0xEAE4D8), hexc(0xD8D0C0), vnoise(x, y, 430, 6.0))
                a = math.atan2(y - 32, x - 32)
                d = math.hypot(x - 32, y - 32)
                k = int((a + math.pi) / (2 * math.pi) * 7) % 7
                spike = 10 + 14 * vnoise(a * 8, 0, 431 + k, 1.0)
                if d < spike:
                    c = (BLOOD, hexc(0x4A9A2A), hexc(0x7A2AA8), hexc(0xE07A1A), hexc(0x8AD040), hexc(0x1A1A2A), BLOOD_L)[k]
                if d < 5:
                    c = BLOOD_DD
                if rnd(x, y, 432) > 0.985:
                    c = (BLOOD, hexc(0x4A9A2A), hexc(0x7A2AA8))[int(rnd(x, y, 433) * 3)]
            px[y, x] = c[:3]
    return Image.fromarray(px, 'RGB').convert('RGBA')


def art_frame_parts():
    """A 2x2 painting's gold frame, hung on the block's north face (z -8), facing south; the picture is an extra element."""
    P = tw.parts(64)
    fr = lambda f, x, y, W, H: GOLD_L if (f == 'back' and (x == 0 or y == 0)) else (GOLD_D if f in ('front', 'bottom') else GOLD)
    P.add('frame', 'body', (0, 0, 0), [((-8.0, -32.0, -8.0), (32.0, 1.6, 1.8), fr), ((-8.0, -1.6, -8.0), (32.0, 1.6, 1.8), fr),
                                       ((-8.0, -30.4, -8.0), (1.6, 28.8, 1.8), fr), ((22.4, -30.4, -8.0), (1.6, 28.8, 1.8), fr)])
    return P


def plinth_parts():
    P = tw.parts(128)
    marble = lambda seed: (lambda f, x, y, W, H: MARBLE_D if abs(math.sin((x + y * 0.6) * 0.35 + vnoise(x, y, seed, 3.0) * 4)) < 0.08
                           else (MARBLE_L if (x + y) % 7 == 0 else MARBLE))
    trim = lambda f, x, y, W, H: GOLD_L if y == 0 else GOLD_D if y == H - 1 else GOLD
    P.add('base', 'body', (0, 0, 0), [((-7.0, -2.0, -7.0), (14.0, 2.0, 14.0), marble(440)), ((-7.2, -2.6, -7.2), (14.4, 0.6, 14.4), trim)])
    P.add('column', 'body', (0, 0, 0), [((-5.0, -13.4, -5.0), (10.0, 10.8, 10.0), marble(441))])
    P.add('cap', 'body', (0, 0, 0), [((-7.2, -14.0, -7.2), (14.4, 0.6, 14.4), trim), ((-7.0, -16.0, -7.0), (14.0, 2.0, 14.0), marble(442))])
    return P


def bone(f, x, y, W, H):
    return BONE_L if x == 0 else (BONE_D if (f in ('back', 'bottom') or (x + y) % 5 == 0) else BONE)


def stained(f, x, y, W, H):
    t = vnoise(x, y, 450, 2.0)
    return BLOOD_DD if t < 0.25 else (BLOOD_L if t > 0.8 else BLOOD)


def bones_parts():
    """'Bone Bouquet': a blood-stained block of a vase, bones spraying up out of it, a skull crowning them."""
    P = tw.parts(64)
    P.add('vase', 'body', (0, 0, 0), [((-4.0, -7.0, -4.0), (8.0, 7.0, 8.0), stained), ((-4.6, -8.0, -4.6), (9.2, 1.0, 9.2), stained)])
    spray = ((-2.5, -2.0, 0.0, 0.0, 12.0), (2.2, -1.6, 0.0, 0.0, 10.0), (0.0, 2.4, 0.0, 0.0, 11.0), (-1.0, 0.6, 0.0, 0.0, 14.0),
             (2.6, 2.0, 0.0, 0.0, 8.0))
    for i, (x, z, _, _, l) in enumerate(spray):
        P.add(f'bone_{i}', 'body', (0, 0, 0), [((x - 0.6, -8.0 - l, z - 0.6), (1.2, l, 1.2), bone),
                                               ((x - 1.0, -9.0 - l, z - 1.0), (2.0, 1.2, 2.0), bone)])
    skull = lambda f, x, y, W, H: (rm.SHIRT_B if (f == 'front' and y in (3, 4) and x in (2, 3, W - 3, W - 4)) or
                                   (f == 'front' and y >= H - 2 and x % 2 == 0) else bone(f, x, y, W, H))
    P.add('skull', 'body', (0, 0, 0), [((-2.8, -27.4, -2.8), (5.6, 5.0, 5.6), skull), ((-2.0, -22.4, -3.0), (4.0, 1.6, 3.0), bone)])
    return P


def heads_parts():
    """'Still Life with Heads': three mob heads (painted here: a rotting green one, a pale pig's, a grey-green creeper-ish one)
    stacked on a stand, bound in wire, blood dripping."""
    P = tw.parts(64)

    def head(base, dark, eye, mouth_rows, seed):
        def p(f, x, y, W, H):
            if f == 'front':
                if y in (4, 5) and (2 <= x <= 3 or W - 4 <= x <= W - 3):
                    return eye
                if y in mouth_rows and 4 <= x <= W - 5:
                    return BLOOD_DD
                if y > H - 3 and (x * 5) % 7 == 0:
                    return BLOOD
            return dark if noise(x, y, seed) < 0.3 else base
        return p
    P.add('stand', 'body', (0, 0, 0), [((-1.0, -6.0, -1.0), (2.0, 6.0, 2.0), solid(rm.SHIRT_B)), ((-5.0, -1.0, -5.0), (10.0, 1.0, 10.0), solid(rm.SHIRT_B))])
    P.add('head_0', 'body', (0, 0, 0), [((-4.0, -14.0, -4.0), (8.0, 8.0, 8.0), head(hexc(0x4A7A4A), hexc(0x2E5A30), hexc(0x101010), (6, 7), 460))])
    P.add('head_1', 'body', (0, 0, 0), [((-3.4, -20.8, -3.2), (6.8, 6.8, 6.8), head(hexc(0xE8A6A0), hexc(0xC88A84), hexc(0x101010), (5,), 461))])
    P.add('head_2', 'body', (0, 0, 0), [((-2.6, -26.0, -2.6), (5.2, 5.2, 5.2), head(hexc(0x6AA060), hexc(0x4A7A40), hexc(0x101010), (3, 4), 462))])
    wire = lambda f, x, y, W, H: WIRE if (x + y) % 2 else WIRE_D
    for i, (y, s) in enumerate(((-10.6, 8.6), (-17.6, 7.4), (-23.6, 5.8))):
        P.add(f'wire_{i}', 'body', (0, 0, 0), [((-s / 2, y, -s / 2), (s, 0.5, s), wire)])
    P.add('wire_v', 'body', (0, 0, 0), [((-0.25, -26.4, -4.4), (0.5, 20.4, 0.5), wire)])
    return P


# ===================================================================================================== writing
def wjson(obj, *rel):
    path = os.path.join(A, *rel) if rel[0] != 'data_root' else os.path.join(A, '..', '..', 'data', 'projectminecraft', *rel[1:])
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=1)
    return path


def write_parts(name, P, sub='ring'):
    ppath = P.s.save(os.path.join(A, 'textures', 'entity', sub, name + '_parts.png'))
    spec = {'texture': f'projectminecraft:textures/entity/{sub}/{name}_parts.png', 'parts': P.parts}
    if P.s.n != 64 * K:
        spec['sheet'] = P.s.n // K
    wjson(spec, 'models', 'entity', name + '_parts.json')
    return ppath


FACES = {'north': 'front', 'south': 'back', 'west': 'right', 'east': 'left', 'up': 'top', 'down': 'bottom'}


def bake_block(name, P, extra=(), extra_tex=None, particle=None, folder='block', yshift=0.0, tint=(), display=None, turn_children=False):
    """A parts set (root 'body', y 0 the floor, up -y, x and z -8..8) as a block model: every box an element, its faces' UVs the
    box-layout rectangles (mirrored as the block faces see them). Root parts may turn on one axis by a multiple of 22.5 degrees;
    with turn_children, so may the children of a part that isn't turned itself (they lose their own turn otherwise)."""
    units = P.s.n // K
    P.s.save(os.path.join(A, 'textures', folder, name + '.png'))
    T = f'projectminecraft:{folder}/{name}'
    world = {'body': (np.zeros(3), (0, 0, 0))}
    elements = []
    for p in P.parts:
        par = world[p['parent']]
        piv = par[0] + np.array(p['pivot'], float)
        rot = p['rot'] if p['parent'] == 'body' or turn_children and not any(par[1]) else par[1]
        world[p['name']] = (piv, rot)
        for b in p['boxes']:
            (x, y, z), (w, h, d) = b['from'], b['size']
            g = b.get('inflate', 0.0)
            lo = piv + np.array((x - g, y - g, z - g))
            hi = lo + np.array((w + 2 * g, h + 2 * g, d + 2 * g))
            el = {'from': [round(lo[0] + 8, 3), round(-hi[1] + yshift, 3), round(lo[2] + 8, 3)],
                  'to': [round(hi[0] + 8, 3), round(-lo[1] + yshift, 3), round(hi[2] + 8, 3)], 'faces': {}}
            rects = {'top': (b['uv'][0] + d, b['uv'][1], w, d), 'bottom': (b['uv'][0] + d + w, b['uv'][1], w, d),
                     'right': (b['uv'][0], b['uv'][1] + d, d, h), 'front': (b['uv'][0] + d, b['uv'][1] + d, w, h),
                     'left': (b['uv'][0] + d + w, b['uv'][1] + d, d, h), 'back': (b['uv'][0] + d + w + d, b['uv'][1] + d, w, h)}
            sc = 16.0 / units
            for face, ef in FACES.items():
                u, v, fw, fh = (t * sc for t in rects[ef])
                uv = [u, v + fh, u + fw, v] if face == 'up' else ([u, v, u + fw, v + fh] if face == 'down' else [u + fw, v, u, v + fh])
                el['faces'][face] = {'texture': '#all', 'uv': [round(t, 4) for t in uv]}
                if any(p['name'].startswith(t) for t in tint):
                    el['faces'][face]['tintindex'] = 0
            r = [i for i, a in enumerate(rot) if abs(a) > 1e-6]
            if r:
                ax = r[0]
                ang = -math.degrees(rot[ax])
                ang = max(-45.0, min(45.0, round(ang / 22.5) * 22.5))
                if ang:
                    el['rotation'] = {'origin': [round(piv[0] + 8, 3), round(-piv[1] + yshift, 3), round(piv[2] + 8, 3)], 'axis': 'xyz'[ax], 'angle': ang}
            elements.append(el)
    tex = {'particle': particle or T, 'all': T}
    if extra_tex:
        tex.update(extra_tex)
    elements.extend(extra)
    model = {'parent': 'minecraft:block/block', 'textures': tex, 'elements': elements}
    if display:
        model = {'gui_light': 'front', 'textures': tex, 'elements': elements, 'display': display}
    return wjson(model, 'models', folder, name + '.json')


def tf(rot, tr, sc):
    return {'rotation': rot, 'translation': tr, 'scale': [sc] * 3}


BLOCKS = ('ring_easel', 'blood_canvas', 'museum_plinth', 'museum_bones', 'museum_heads')


def data_files():
    """Blockstates, item models, loot tables. Free-standing props face whoever placed them (their front north at y 0); wall pieces
    face out of the wall (their face south at y 0)."""
    free = (('north', 0), ('east', 90), ('south', 180), ('west', 270))
    wall = (('south', 0), ('west', 90), ('north', 180), ('east', 270))
    for b in BLOCKS:
        rots = wall if b == 'blood_canvas' else free
        wjson({'variants': {f'facing={d}': {'model': f'projectminecraft:block/{b}', **({'y': r} if r else {})} for d, r in rots}},
              'blockstates', b + '.json')
        wjson({'parent': f'projectminecraft:block/{b}'}, 'models', 'item', b + '.json')
    # a signed canvas shows as its own icon
    wjson({'parent': 'projectminecraft:block/blood_canvas', 'overrides': [{'predicate': {'projectminecraft:signed': 1},
           'model': 'projectminecraft:item/blood_canvas_signed'}]}, 'models', 'item', 'blood_canvas.json')
    wjson({'variants': {f'art={n},facing={d}': {'model': f'projectminecraft:block/museum_art_{n}', **({'y': r} if r else {})}
                        for n in range(4) for d, r in wall}}, 'blockstates', 'museum_art.json')
    wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:block/museum_art_pic_1'}}, 'models', 'item', 'museum_art.json')
    for b in BLOCKS + ('museum_art',):
        wjson({'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'projectminecraft:{b}'}],
                                                     'conditions': [{'condition': 'minecraft:survives_explosion'}]}]},
              'data_root', 'loot_table', 'blocks', b + '.json')
    for n in ('ring_jacket', 'ring_trousers', 'ring_shoes', 'the_ring_1', 'the_ring_2', 'the_ring_3', 'blood_brush', 'blood_canvas_signed'):
        wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, 'models', 'item', n + '.json')
    wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/the_ring_1'},
           'overrides': [{'predicate': {'projectminecraft:coils': 0.5}, 'model': 'projectminecraft:item/the_ring_2'},
                         {'predicate': {'projectminecraft:coils': 0.9}, 'model': 'projectminecraft:item/the_ring_3'}]}, 'models', 'item', 'the_ring.json')
    for n in ('rufo_spawn_egg', 'fauvist_student_spawn_egg'):
        wjson({'parent': 'minecraft:item/template_spawn_egg'}, 'models', 'item', n + '.json')
    # the brush: 3D in hand (its tip tinted with the blood picked), the icon in the GUI, on the ground and in frames
    icon = {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/blood_brush'}}
    wjson({'loader': 'neoforge:separate_transforms', 'base': {'parent': 'projectminecraft:item/blood_brush_3d'},
           'perspectives': {'gui': icon, 'ground': icon, 'fixed': icon}}, 'models', 'item', 'blood_brush_held.json')


def main(preview=False):
    for d in ('item', 'block'):
        os.makedirs(os.path.join(A, 'textures', d), exist_ok=True)
    out = {}
    # in-hand / entity parts
    out['blood_brush'] = (write_parts('blood_brush_item', brush_parts()), 'blood_brush_item')
    out['ring_hand'] = (write_parts('ring_hand', ring_hand_parts()), 'ring_hand')
    out['corridor_door'] = (write_parts('corridor_door', door_parts()), 'corridor_door')
    sp = suit_parts()
    armor = os.path.join(A, 'textures', 'models', 'armor')
    spath = sp.s.save(os.path.join(armor, 'ring_suit_layer_1.png'))
    sp.s.save(os.path.join(armor, 'ring_suit_layer_2.png'))
    wjson({'texture': 'projectminecraft:textures/models/armor/ring_suit_layer_1.png', 'sheet': sp.s.n // K, 'parts': sp.parts},
          'models', 'entity', 'ring_suit_parts.json')
    out['ring_suit'] = (spath, 'ring_suit')
    # blocks
    # the brush in hand: the grip (parts origin) at y -3 in the model, so it spans -13.4 .. 32 (a model's limit)
    bake_block('blood_brush_3d', brush_parts(), folder='item', yshift=-3.0, tint=('brush_tip',), display={
        'thirdperson_righthand': tf([0, 0, 0], [0, 9.4, 0.5], 0.85), 'thirdperson_lefthand': tf([0, 0, 0], [0, 9.4, 0.5], 0.85),
        'firstperson_righthand': tf([0, -90, 20], [1.13, 0.5, 1.13], 0.45), 'firstperson_lefthand': tf([0, 90, -20], [1.13, 0.5, 1.13], 0.45),
        'ground': tf([0, 0, 0], [0, 2, 0], 0.4), 'fixed': tf([0, 0, 0], [0, 0, 0], 0.4), 'gui': tf([0, 0, 45], [0, 0, 0], 0.4)})
    bake_block('ring_easel', easel_parts())
    bake_block('blood_canvas', canvas_parts())
    bake_block('museum_plinth', plinth_parts())
    bake_block('museum_bones', bones_parts())
    bake_block('museum_heads', heads_parts())
    for n in range(4):
        art_paint(n).save(os.path.join(A, 'textures', 'block', f'museum_art_pic_{n}.png'))
        pic = {'from': [1.6, 1.6, 1.0], 'to': [30.4, 30.4, 1.0],
               'faces': {'south': {'texture': '#art', 'uv': [0, 0, 16, 16]}, 'north': {'texture': '#art', 'uv': [16, 0, 0, 16]}}}
        bake_block(f'museum_art_{n}', art_frame_parts(), extra=[pic], extra_tex={'art': f'projectminecraft:block/museum_art_pic_{n}'}, particle=f'projectminecraft:block/museum_art_pic_{n}')
    # icons
    icon_brush()
    icon_canvas()
    for n in (1, 2, 3):
        icon_ring(n)
    icon_suit()
    icon_pass()
    icon_thread()
    icon_invite()
    icon_card()
    icon_claw()
    for n in ('corridor_pass', 'ring_thread', 'ring_card', 'gallery_invitation'):
        wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'projectminecraft:item/{n}'}}, 'models', 'item', n + '.json')
    # the claw is the bear arm on the body itself: nothing drawn in the hand (first person draws the arm, RingKitClient)
    none = {'scale': [0, 0, 0]}
    wjson({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/rufo_claw'},
           'display': {k: none for k in ('thirdperson_righthand', 'thirdperson_lefthand', 'firstperson_righthand', 'firstperson_lefthand', 'head')}},
          'models', 'item', 'rufo_claw.json')
    data_files()
    os.replace(os.path.join(A, 'models', 'item', 'blood_brush_held.json'), os.path.join(A, 'models', 'item', 'blood_brush.json'))
    print('wrote ring items')
    if preview:
        previews(out)


ICONS = ('blood_brush', 'blood_canvas', 'blood_canvas_signed', 'ring_easel', 'the_ring_1', 'the_ring_2', 'the_ring_3', 'ring_jacket',
         'ring_trousers', 'ring_shoes', 'corridor_pass', 'ring_thread', 'ring_card', 'rufo_claw', 'gallery_invitation')


def quads_of(P, ptex, mats=None, hide=()):
    import preview_humanoid as ph
    mats = dict(mats or {'body': ph.M(np.zeros(3), (0, 0, 0))})
    quads = []
    for p in P.parts:
        m = mats[p['parent']] @ ph.M(np.array(p['pivot'], float), p['rot'])
        mats[p['name']] = m
        if any(p['name'].startswith(h) for h in hide):
            continue
        for b in p['boxes']:
            for cs, c in ph.box_texels(b['uv'], b['from'], b['size'], b.get('inflate', 0.0), ptex):
                quads.append(([(m @ np.array([*q, 1]))[:3] for q in cs], c))
    return quads


def previews(out):
    import preview_humanoid as ph
    dst = os.path.join(ROOT, 'run-tour', 'gifs')
    os.makedirs(dst, exist_ok=True)
    tex = lambda P: np.asarray(Image.fromarray(P.s.px, 'RGBA'))
    # props in a row: brush, easel, wall canvas, door (open a little), plinth, bones, heads, a painting
    shots = []
    for P, center, scale, hide, extra in (
            (brush_parts(), (0, -13, 0), 9.0, (), None), (easel_parts(), (0, -14, 0), 9.0, (), None),
            (canvas_parts(), (0, -8, -6), 12.0, (), None), (door_parts(), (0, -17, 0), 7.5, (), 'door'),
            (plinth_parts(), (0, -8, 0), 11.0, (), None), (bones_parts(), (0, -13, 0), 9.0, (), None),
            (heads_parts(), (0, -13, 0), 9.0, (), None), (art_frame_parts(), (8, -16, -7), 7.0, (), 'art')):
        t = tex(P)
        if extra == 'door':
            for p in P.parts:
                if p['name'] == 'door_leaf':
                    p['rot'] = [0, 1.1, 0]
        q = quads_of(P, t, hide=hide)
        if extra == 'art':
            art = np.asarray(art_paint(1).convert('RGBA'))
            for yy in range(64):
                for xx in range(64):
                    x0, y0 = -6.4 + xx * 0.45, -30.4 + yy * 0.45
                    q.append(([(x0, y0, -6.5), (x0 + 0.45, y0, -6.5), (x0 + 0.45, y0 + 0.45, -6.5), (x0, y0 + 0.45, -6.5)], art[yy, xx]))
        yaw = 200 if extra in ('art',) or P.parts[0]['name'] == 'frame' else 30
        shots.append(ph.render(q, yaw, 12, size=360, scale=scale, center=center))
    sheet = Image.new('RGB', (360 * 4, int(360 * 1.3) * 2))
    for i, im in enumerate(shots):
        sheet.paste(im, (360 * (i % 4), int(360 * 1.3) * (i // 4)))
    sheet.save(os.path.join(dst, 'ring_props.png'))
    # the paintings
    arts = Image.new('RGB', (4 * 260, 260), (40, 40, 48))
    for n in range(4):
        arts.paste(art_paint(n).resize((256, 256), Image.NEAREST), (n * 260 + 2, 2))
    arts.save(os.path.join(dst, 'ring_art.png'))
    # icons
    icons = Image.new('RGBA', (len(ICONS) * 136, 136), (40, 40, 48, 255))
    for i, n in enumerate(ICONS):
        im = Image.open(os.path.join(A, 'textures', 'item', n + '.png')).convert('RGBA').resize((128, 128), Image.NEAREST)
        icons.alpha_composite(im, (i * 136 + 4, 4))
    icons.save(os.path.join(dst, 'ring_icons.png'))
    # the suit and the Ring on a plain player
    skin = os.path.join(HERE, 'blockbench', 'preview_player.png')
    sP = suit_parts()
    rP = ring_hand_parts()
    pskin = np.asarray(Image.open(skin).convert('RGBA'))
    mats, base = {}, []
    for pn, (piv, boxes) in ph.PLAYER.items():
        m = ph.M(np.array(piv, float), (0, 0, 0))
        mats[pn] = m
        for uv, frm, size, inf in boxes:
            for cs, c in ph.box_texels(uv, frm, size, inf, pskin):
                base.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
    q = base + quads_of(sP, tex(sP), mats, hide=('sleeve_r_slim', 'sleeve_l_slim')) + quads_of(rP, tex(rP), mats)
    img = Image.new('RGB', (420 * 3 + 600, 546))
    for i, (y, pt) in enumerate(((0, 6), (35, 8), (180, 6))):
        img.paste(ph.render(q, y, pt), (420 * i, 0))
    img.paste(ph.render(q, 330, 10, size=600, scale=60.0, center=(6.5, 10.5, 0)).crop((0, 0, 600, 546)), (1260, 0))
    img.save(os.path.join(dst, 'ring_suit.png'))


if __name__ == '__main__':
    main('--preview' in sys.argv)
