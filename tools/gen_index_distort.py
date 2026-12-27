"""The Index Messenger distorted: whoever wears it, not Yan. Their own head (split at the mouth, the jaw locked shut), their own body
(stretched, the chest torn open) and sleeves are drawn from their skin by client/identity/OwnSkin.java; this is what goes with it.

  index_id_distorted   teeth, what's inside the head and the chest, the lock, the gold collar, the mantle, the belt, the robe
  yan_hand_*_torn.png  the claws' gloves where they've split, in greys: laid over the claw in the wearer's own colour

python -E tools/gen_index_models.py --only=index_id_distorted      what the mod loads (moves: Yan's own, yan_distorted_anim.json)

HEAD, GAP, seam(), wound() and STUMP are OwnSkin's too: change them in both.
"""
import math
import os
import numpy as np
from PIL import Image
import gen_yan_distorted as gd
from adept_kit import INK, Rx, Rz, add, begin, hexc, noise, smooth, strip
from gen_you_adept import flat
from gen_yan_distorted import GLOW, L0, L1, L2, L3, L4, drip, hoop
from index_kit import A0, A1, A2, A3, A4, B2, W0, W3, cloak, coin, collar, gold, links, padlock, tube, white_cloth

S, TOP, GAP = 1.2, -10.4, 1.1                      # a pixel of the head, its crown over the skull's pivot, how far the jaw's dropped
STUMP = (7.1, .9, .22)                             # a sleeve: how far out, how far down, how far it's lifted
IVORY = hexc(0xE9DFC4), hexc(0xB9AF98)


def seam(x, z):
    """The row of the head it's torn along: x pixels off the middle, z pixels back from the face."""
    return 6.8 - .9 * (min(abs(x), 4) / 4) ** 1.5 - .1 * z


def wound(y):
    """Half how wide the chest is open, y down from the shoulders."""
    k = (y - 6.6) / (5.2 if y < 6.6 else 7.4)
    return 3.7 * math.sqrt(1 - k * k) if y < 6.6 and abs(k) < 1 else 3.7 * (1 - k ** 1.6) if 0 <= k < 1 else 0


def light(seed):
    def p(f, x, y, W, H):
        n = noise(x, y // 2, seed)
        return L4 if n > .72 else L3 if n > .4 else L2 if n > .12 else L1
    return p


def tooth(name, parent, x, y, z, turn, h, i):
    c = lambda f, xx, y, W, H: INK if f in ('left', 'right') else IVORY[1] if xx == W - 1 and i % 2 else IVORY[0] if (y + i) % 4 else IVORY[1]
    add(name, parent, (x, y, z), [((-.42, 0, -.2), (.84, h, .4), c)], (0, turn, 0))


def head():
    row = lambda r: TOP + S * r
    ink = lambda f, x, y, W, H: INK if noise(x, y // 3, 3) > .2 else B2
    add('skull', 'torso', (0, -2.6, -.4), [((-4.45, row(.2), -4.2), (8.9, 7.0, 8.7), flat(INK)), ((-1.9, -4.0, -1.4), (3.8, 7.0, 3.2), ink)])
    # the light in it, behind where the brow's broken (his left)
    add('light', 'skull', (0, 0, 0), [((.6, row(.2), -4.68), (4.0, 7.0, .4), light(4)), ((4.28, row(.2), -4.6), (.4, 6.2, 5.0), light(5))])
    hinge = (0, row(5.5) + .6, .8)
    add('jaw', 'skull', hinge, [((-4.45, 1.9, -5.0), (8.9, 1.5, 5.2), flat(INK))])
    at = [(x, 0) for x in np.arange(-3.6, 3.7, .8)] + [(s * 3.75, z) for s in (-1, 1) for z in (.7, 1.5, 2.3, 3.1)]
    for i, (x, z) in enumerate(at):
        y, side = row(seam(x, z)), 0 if z == 0 else math.copysign(math.pi / 2, x)
        px, pz = (x * S, -4.62) if z == 0 else (math.copysign(4.62, x), -4.8 + z * S)
        k = .15 * (i % 3 == 0)
        tooth(f'tooth_u{i}', 'skull', px, y - .45, pz, side, 1.0 + k, i)
        tooth(f'tooth_l{i}', 'jaw', px, y + GAP - .62 - hinge[1], pz - hinge[2], side, 1.1 + k, i + 1)
    # the lock over the mouth, and its chain round to the hinge
    shape = lambda v: .94 if v < .1 else .94 - (v - .1) * .45
    ly = row(6.0) - hinge[1]
    add('face', 'jaw', (0, ly, -5.9), [((-1.9, 0, -.7), (3.8, 3.5, 1.4), padlock(shape, 2)), ((-1.3, .5, .3), (2.6, 2.4, .9), flat(A1))])
    for s in (-1, 1):
        t = 'rl'[s > 0]
        links(f'face_chain_{t}', 'jaw', smooth([(s * 1.6, ly + .6, -6.2), (s * 3.6, ly + 1.0, -6.0), (s * 5.2, ly + .7, -4.6), (s * 5.45, ly - .1, -2.0), (s * 5.3, ly - .9, .6)], 2),
              n=lambda p: (p[0], 0, p[2] * .8), size=.72)
    for i, (x, L) in enumerate(((-4.0, 1.6), (-2.9, 2.6), (-.9, 1.9), (1.2, 3.0), (2.8, 1.7), (4.1, 2.7))):        # ink from between the teeth
        drip(f'spit_{i}', 'jaw', (x, 2.9, -5.75), L, .5 if i % 2 else 1.0, n=(0, 0, -1), sway=.5)


def torso():
    add('torso', 'body', (0, -24.5, 0), [])
    head()
    cloak('neck', 'torso', [(-3.0, 2.2, 2.1, 0, 0), (-1.2, 2.7, 2.5, 0, 0), (.5, 4.6, 3.2, 0, 0)], 10, white_cloth(31), sway=None, hem=0, seed=3, lift=.05)
    collar('torso', y=-.5, rx=5.9, rz=4.9, tilt=.16, h=1.4, n=14)
    # the chest: what's in there, hung from a gold bar
    cavity = lambda f, x, y, W, H: INK if f != 'front' or noise(x, y // 6, 7) > .25 else hexc(0x071226)
    add('cavity', 'torso', (0, 1.0, 0), [((-4.3, .1, -1.5), (8.6, 7.0, 3.6), cavity), ((-3.4, 7.1, -1.45), (6.8, 6.4, 3.4), cavity)])
    for i in range(13):
        x = -3.3 + i * .55
        a, b = 2.0 + .5 * noise(i, 4, 8), 13.6 - abs(x) * 1.7 + 1.2 * noise(i, 1, 8)
        cs = (L4, L3, L2, L1) if i % 3 == 0 else (L3, L2, L1, L0) if i % 3 == 1 else (L2, L1, L1, L0)
        strip(f'fibre_{i}', 'torso', [(x, a, -1.75 - .2 * (i % 3)), (x * .88, (a + b) / 2, -2.1 - .15 * (i % 2)), (x * .66, b, -1.8)], (0, 0, -1), .5,
              lambda t0, t1, w, k, cs=cs, i=i: (lambda f, xx, y, W, H: cs[min(3, int((t0 + y / H * (t1 - t0)) * 2.4 + noise(xx, y // 3, i) * 1.4))]), lap=.2, thick=.3)
    add('bar', 'torso', (0, 2.6, -2.35), [((-3.0, -.35, -.3), (6.0, .7, .6), lambda f, x, y, W, H: A1 if f == 'bottom' else A3 if x % 7 < 2 else A2 if x % 7 < 5 else A0)])
    for i in range(11):                                                # laced up again, badly: thread through their own chest
        y = 2.6 + i * 1.0
        k0, k1, sag = (noise(i, 1, 6) - .5) * 1.8, (noise(i, 2, 6) - .5) * 1.8, .3 + .7 * noise(i, 3, 6)
        w0, w1 = min(4.4, wound(y + k0) + .8), min(4.4, wound(y + k1) + .8)
        pts = smooth([(-w0, y + k0, -3.0), (-w0 * .35, y + k0 * .4 + sag, -3.25 - .1 * (i % 3)), (w1 * .35, y + k1 * .4 + sag, -3.25 - .1 * (i % 3)), (w1, y + k1, -3.0)], 1)
        strip(f'wind_{i}', 'torso', pts, (0, 0, -1), .5, lambda t0, t1, ww, k, i=i: flat(W0 if (i + k) % 4 else hexc(0xCDEBFA)), lap=.3, thick=.25)
    # the Messenger's mantle, over their shoulders and down their back
    cloak('shell', 'torso', [(-.5, 5.0, 4.0, .2, .50), (.4, 9.6, 4.6, .4, .92), (3.2, 11.0, 5.2, .7, 1.12), (8.0, 9.9, 5.2, .8, 1.22), (13.0, 7.2, 4.8, .6, 1.10), (16.6, 6.0, 4.3, .3, .95), (18.4, 5.8, 4.2, .2, .85)],
          18, white_cloth(21), sway=None, hem=0, seed=21, lift=.12, edge=W3)
    # their sleeves end in ink, and in gold
    for s in (-1, 1):
        t = 'rl'[s > 0]
        add(f'stump_{t}', 'torso', (s * STUMP[0], STUMP[1], 0), [((-1.5, .5, -1.5), (3.0, 9.0, 3.0), flat(INK))], (0, 0, -s * STUMP[2]))
        for i in range(8):
            a = i / 8 * 2 * math.pi
            q = lambda k: np.array((2.55 * math.cos(k), 9.4, 2.55 * math.sin(k)))
            tube(f'cuff_{t}{i}', f'stump_{t}', q(a), q(a + math.pi / 4) * (1.04, 1, 1.04), 1.5 + .02 * (i % 2), .7, gold(i * 3), n=(0, 1, 0))
        links(f'arm_chain_{t}', f'stump_{t}', [(0, 9.6, 0), (0, 12.0, 0), (s * .4, 14.0, 0)], n=(0, 0, -1), size=1.0)
        for i in range(6):
            a = i / 6 * 2 * math.pi + .3
            drip(f'bleed_{t}{i}', f'stump_{t}', (1.5 * math.cos(a), 9.2, 1.5 * math.sin(a)), 2.0 + 3.6 * noise(i, s + 3, 5), .5 if i % 2 else 1.0, n=(math.cos(a), 0, math.sin(a)), sway=.7)
    hoop('belt', 'torso', 15.6, 8.0, 6.4, 2.4, .9, 16, -.22, lambda i: gold(i * 3), gap=.42)
    coin('buckle', 'torso', (0, 17.6, -4.6), (0, 0, -1), 1.75, 4)


def parts():
    P = begin(256)
    torso()
    gd.robe()
    return P.s, P.parts


FIGURES = {'index_id_distorted': parts}


def torn(tex):
    """The claws' sheets again with the gloves split; what's under them, alone, in greys."""
    gd.TORN = True
    try:
        for n in ('yan_hand_r', 'yan_hand_l'):
            px = np.asarray(gd.FIGURES[n]()[0].px).copy()
            out = np.zeros_like(px)
            for c, v in gd.UNDER.items():
                out[(px[..., :3] == c).all(-1) & (px[..., 3] > 0)] = (v, v, v, 255)
            Image.fromarray(out, 'RGBA').save(os.path.join(tex, n + '_torn.png'))
            print(n + '_torn', int((out[..., 3] > 0).sum()), 'texels')
    finally:
        gd.TORN = False
