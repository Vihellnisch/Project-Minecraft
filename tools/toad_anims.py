"""The Blubbering Toad's animations (Blockbench-style keyframes, sampled to assets/projectminecraft/animations/blubbering_toad.json
for DreamingMesh, as tools/silt_anims.py). Groups (tools/gen_toad_model.py): body (root); jaw on it (tear, tongue_1..6 a chain on
the jaw); eye_l / eye_r on the body, free (the renderer draws the resin cords from each socket to its eye, however far it flies);
ooze_l / ooze_r; leg_fl, leg_fr, leg_bl, leg_br.
Sense: +x tips a part's top backward (a forward-pointing part's tip up: the jaw opens with NEGATIVE x, the tongue curls up with +x),
+y turns it left, +z rolls it. Positions are model px.
Eyes are keyed in their own frame by eyes(): (out, up, fwd) = away from the body's side, up, toward the nose; the right eye mirrors.
As in Limbus (8503_CryToad skill2 frames): the eye is pulled back on its cords, whips over in an arc and smashes the ground
1.5-2 body lengths ahead (fwd ~48 px, GROUND = resting on the floor), bounces, is dragged back and reeled in.
Sampling also keeps it out of the floor (tools/toad_pose.py poses the real mesh every frame): where anything of the body, jaw or
legs dips under y 0 the body is lifted, and an eye out on its cords is held where it was keyed (and never sinks under the floor).
The same keys go into tools/blockbench/blubbering_toad.bbmodel (bb_toad.py); edits made there come back with bb_toad.py --pull.

  sleep          4.0 loop  asleep crying: eyes pulled into their sockets, slow heaving sobs
  idle           3.0 loop  awake and crying: sobbing heaves, the eyes drifting and rolling on their cords, the drool swaying
  wake           1.8       the eyes pop out and dangle, it heaves up and looks round, the eyes reel back
  crying_slap    1.4       Crying Slap: rears, mouth open, the tongue whips out and slaps down
  gloomy_slap    1.2       Gloomy Slap: a sideways swipe of the tongue
  tongue_grab    2.6       the tongue shoots out, curls round someone, hauls them in, it gulps, then spits them out
  melty_eyeball  1.9       Melty Eyeball: the left eye pulled back on its cords, whipped over and smashed down far ahead
  gushing_gloom  1.9       Gushing Gloom: the right eye flies out ahead on its cords, aims and gushes, shuddering
  eyeball_weight 2.8       Eyeball Weight: both eyes rise high, trembling (the clash window), then whip over and smash down together
  weight_fail    1.5       Eyeball Weight cancelled: the raised eyes knocked back, flung limp, it reels; reeled back in
  croohoo        1.6       Croohoo: it pulls its eyes in, rears and cries, mouth wide (guard)
  eye_break_l    1.3       its left eye bursts: a flinch to that side, a shudder, the other eye jerks out in shock
  eye_break_r    1.3       the same for the right
  wail           1.0 loop  "Who will stop its cry from coming forth?": reared up, mouth wide, quaking
  stagger        2.0 loop  flattened, mouth slack, tongue lolling, the eyes lolling on the floor on their cords
  hop            1.0       a heavy hop (moving round its cave), the eyes jiggling on their cords
  death          2.6       beaten: it sags, the eyes slump out onto the floor, a last sob (the renderer shrinks it into its egg)
Run: python tools/toad_anims.py"""
import json
import math
import os

import numpy as np

from onesin_anims import sample, C, L

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'animations', 'blubbering_toad.json')

TONGUE = ['tongue_%d' % k for k in range(1, 7)]
EYE_C = {'l': (-12.32, 23.02, -12.16), 'r': (11.88, 22.88, -11.97)}   # gen_toad_model.PIVOTS
EYE_R = 5.6
GROUND = round(EYE_R + 0.3 - 23.0, 2)        # eyes() 'up' that rests an eye on the floor (body at rest)
SOCKET_IN = -3.0                              # pulled into its socket


def eyes(keys_l=None, keys_r=None, mirror=False):
    """Eye flights. keys: (t, (out, up, fwd)[, interp]); the right eye gets keys_l mirrored when mirror is set."""
    if mirror:
        keys_r = keys_l
    r = {}
    for side, keys, sx in (('l', keys_l, -1), ('r', keys_r, 1)):
        if keys:
            r['eye_%s.position' % side] = [(k[0], [sx * k[1][0], k[1][1], -k[1][2]], k[2] if len(k) > 2 else C) for k in keys]
    return r


def eyerot(keys_l=None, keys_r=None, mirror=False):
    """Eye spins, written for the left eye (its pupil looks out to its left): the right's y and z are negated."""
    if mirror:
        keys_r = keys_l
    r = {}
    for side, keys, m in (('l', keys_l, 1), ('r', keys_r, -1)):
        if keys:
            r['eye_%s.rotation' % side] = [(k[0], [k[1][0], m * k[1][1], m * k[1][2]], k[2] if len(k) > 2 else C) for k in keys]
    return r


def cyc(length, fn, step=0.05):
    n = int(round(length / step))
    return [(round(k * step, 3), fn((k * step / length) % 1.0), L) for k in range(n + 1)]


def jaw(keys):
    return {'jaw.rotation': [(t, [v, 0, 0], C) for t, v in keys]}


def tongue(keys):
    """The whole chain: (t, curl per link (x deg), sway per link (y deg), how far out tongue_1 slides (px), interp)."""
    ch = {'tongue_1.position': [(t, [0, 0, -o], ip) for t, cx, cy, o, ip in keys]}
    for i, n in enumerate(TONGUE):
        w = 0.6 + 0.4 * i / 5                    # the tip curls most
        ch[n + '.rotation'] = [(t, [cx * w, cy * w, 0], ip) for t, cx, cy, o, ip in keys]
    return ch


def heave(length, amp=0.6, rx=1.4):
    """Breathing: up and down, tipping a little."""
    pos = cyc(length, lambda p: [0, amp * math.sin(2 * math.pi * p), 0])
    rot = cyc(length, lambda p: [rx * math.sin(2 * math.pi * p), 0, 0.6 * math.sin(2 * math.pi * p * 0.5)])
    return {'body.position': pos, 'body.rotation': rot}


def eye_roll(length, side, amp, phase):
    return {'eye_%s.rotation' % side: cyc(length, lambda p: [amp * 0.6 * math.sin(2 * math.pi * (p + phase) * 2), amp * math.sin(2 * math.pi * (p + phase)),
                                                          amp * 0.3 * math.sin(2 * math.pi * (p + phase) * 3)])}


def drool(length, amp=6):
    return {'tear.rotation': cyc(length, lambda p: [amp * 0.4 * math.sin(2 * math.pi * p * 2), 0, amp * math.sin(2 * math.pi * p)])}


def drool_keys(keys):
    """A swing of the drool: (t, swing deg)."""
    return {'tear.rotation': [(t, [v * 0.4, 0, v], C) for t, v in keys]}


def jaw_sobs(times, depth=1.0):
    ks = [(0, 0)]
    for at in times:
        ks += [(at, 0), (at + 0.08, -6 * depth), (at + 0.18, -1.5), (at + 0.28, -5 * depth), (at + 0.42, 0)]
    return ks


def tremble(t0, t1, step, base, amp, interp=L):
    """Alternating keys from t0 to t1: base + amp, base - amp, ... (each a 3-vector)."""
    n = int(round((t1 - t0) / step))
    return [(round(t0 + k * step, 3), tuple(base[i] + amp[i] * (1 if k % 2 else -1) for i in range(3)), interp) for k in range(n + 1)]


def merge(*ds):
    r = {}
    for d in ds:
        for k, v in d.items():
            assert k not in r, 'channel twice: ' + k
            r[k] = v
    return r


Z = (0, 0, 0)

# the one-eye slam (left frame): pop, pulled up and back, whipped over, smash far ahead, bounce, drag back, reel in
SLAM = [(0, Z), (0.14, (3, 1.5, 0)), (0.38, (9, 12, -12)), (0.52, (10.5, 14.5, -14.5)), (0.66, (8, 25, 4)), (0.76, (3, 11, 33), L),
        (0.82, (-2, GROUND, 48), L), (0.88, (-2, GROUND + 3.0, 46.5)), (0.96, (-2, GROUND, 48)), (1.06, (-2, GROUND + 0.6, 47.8)),
        (1.22, (-2, GROUND, 47.6)), (1.42, (0, GROUND + 0.8, 30)), (1.6, (4, 1.5, 8)), (1.74, (-0.8, 0, -0.6)), (1.9, Z)]
SLAM_ROT = [(0, Z), (0.38, (-45, 12, 0)), (0.52, (-55, 14, 0)), (0.66, (-15, 5, 0)), (0.82, (72, 0, 14)), (0.88, (58, 0, 10)),
            (0.96, (70, 0, 14)), (1.22, (66, 0, 12)), (1.42, (40, 0, 6)), (1.6, (8, 0, 0)), (1.9, Z)]

# both eyes (left frame; mirrored): rise high and tremble, whip over, smash together at the middle far ahead
W_TOP = (4.5, 28, -17)
WEIGHT = ([(0, Z), (0.25, (4, 2.5, 0)), (0.7, (8, 19, -9)), (1.05, (5.5, 27, -15))] + tremble(1.1, 1.5, 0.05, (5, 27.5, -15.5), (0.9, 1.3, 1.1))
          + [(1.6, W_TOP), (1.72, (-1, 26, 14), L), (1.82, (-7, GROUND, 49), L), (1.9, (-7, GROUND + 3.2, 47.5)), (1.99, (-7, GROUND, 49)),
             (2.08, (-7, GROUND + 0.5, 48.7)), (2.25, (-7, GROUND, 48.5)), (2.44, (-2, GROUND + 0.8, 28)), (2.6, (3, 2, 6)), (2.71, (-0.6, 0, -0.4)),
             (2.8, Z)])
WEIGHT_ROT = [(0, Z), (0.7, (-45, 10, 0)), (1.1, (-65, 10, 0)), (1.6, (-80, 10, 0)), (1.82, (78, 0, 10)), (1.9, (62, 0, 8)), (1.99, (75, 0, 10)),
              (2.25, (70, 0, 10)), (2.44, (40, 0, 4)), (2.6, (10, 0, 0)), (2.8, Z)]

KEYS = {
    'sleep': (4.0, True, merge(
        heave(4.0, 0.9, 1.8),
        eyes([(0, (SOCKET_IN, 0, 0)), (2.0, (SOCKET_IN - 0.4, -0.2, 0)), (4.0, (SOCKET_IN, 0, 0))], mirror=True),
        jaw(jaw_sobs([1.1, 3.0], 0.6) + [(4.0, 0)]),
        drool(4.0, 4),
    )),
    'idle': (3.0, True, merge(
        heave(3.0, 0.6, 1.4),
        eye_roll(3.0, 'l', 9, 0.0), eye_roll(3.0, 'r', 9, 0.37),
        eyes([(0, (0.6, 0, 0)), (0.8, (1.8, 0.6, 0.4)), (1.6, (0.2, -0.3, -0.2)), (2.3, (1.2, 0.3, 0.2)), (3.0, (0.6, 0, 0))],
             [(0, (1.0, 0.2, 0)), (1.1, (0.1, -0.4, 0.2)), (2.0, (2.0, 0.7, 0.3)), (3.0, (1.0, 0.2, 0))]),
        jaw(jaw_sobs([0.9, 2.2]) + [(3.0, 0)]),
        drool(3.0, 6),
    )),
    'wake': (1.8, False, merge(
        {'body.position': [(0, Z, C), (0.45, (0, -0.8, 0.5), C), (0.8, (0, 2.6, -0.5), C), (1.0, (0, 1.6, 0), C), (1.15, (0, 2.0, 0), C), (1.8, Z, C)],
         'body.rotation': [(0, Z, C), (0.45, (3, 0, 0), C), (0.8, (-9, 4, 0), C), (1.05, (-5, 14, 2), C), (1.35, (-4, -12, -2), C), (1.6, (-1, 2, 0), C),
                           (1.8, Z, C)]},
        eyes([(0, (SOCKET_IN, 0, 0)), (0.5, (SOCKET_IN, 0, 0)), (0.62, (5, 2.5, 1.5)), (0.74, (8.5, 3.5, 2.5)), (0.88, (6, 0.5, 1.5)), (1.0, (7, 1.8, 2)),
              (1.3, (6.5, 1.2, 1.5)), (1.5, (1.0, 0, 0.2)), (1.62, (-0.7, 0, -0.3)), (1.8, (0.4, 0, 0))],
             [(0, (SOCKET_IN, 0, 0)), (0.55, (SOCKET_IN, 0, 0)), (0.67, (5.5, 2, 1)), (0.8, (8, 3.8, 2)), (0.94, (5.5, 0.8, 1.2)), (1.06, (6.8, 1.5, 1.8)),
              (1.32, (6.2, 1, 1.4)), (1.52, (1.2, 0, 0.2)), (1.65, (-0.6, 0, -0.3)), (1.8, (0.6, 0.1, 0))]),
        eyerot([(0, Z), (0.75, (-20, 10, 0)), (1.05, (5, 35, 0)), (1.35, (0, -30, 0)), (1.6, (0, 4, 0)), (1.8, Z)],
               [(0, Z), (0.8, (-18, 8, 0)), (1.1, (0, -28, 0)), (1.38, (4, 34, 0)), (1.62, (0, -3, 0)), (1.8, Z)]),
        jaw([(0, 0), (0.8, 0), (0.95, -16), (1.1, -6), (1.25, -12), (1.5, -2), (1.8, 0)]),
        drool_keys([(0, 0), (0.8, -12), (1.05, 14), (1.35, -10), (1.6, 4), (1.8, 0)]),
    )),
    'crying_slap': (1.4, False, merge(
        {'body.position': [(0, Z, C), (0.36, (0, 1.6, 2.4), C), (0.58, (0, 0.2, -3.2), C), (0.7, (0, 0.6, -2.6), C), (1.0, (0, 0.2, -0.6), C), (1.4, Z, C)],
         'body.rotation': [(0, Z, C), (0.36, (-12, 0, 0), C), (0.58, (5, 0, 0), C), (0.7, (2, 0, 0), C), (0.84, (4, 0, 0), C), (1.4, Z, C)]},
        jaw([(0, 0), (0.3, -32), (0.9, -30), (1.15, -4), (1.4, 0)]),
        tongue([(0, 0, 0, 0, C), (0.34, 34, 0, 2, C), (0.5, 10, 0, 10, C), (0.62, -26, 0, 11, C), (0.74, -12, 0, 10, C), (0.86, -20, 0, 9, C),
                (1.15, 0, 0, 0, C), (1.4, 0, 0, 0, C)]),
        eyes([(0, Z), (0.36, (-0.5, 1.2, -1.5)), (0.62, (1.5, -2.0, 1.5)), (0.8, (0.8, 1.2, -0.8)), (1.0, (1.0, -0.4, 0.4)), (1.4, Z)], mirror=True),
        drool_keys([(0, 0), (0.36, 14), (0.62, -18), (0.85, 10), (1.1, -4), (1.4, 0)]),
    )),
    'gloomy_slap': (1.2, False, merge(
        {'body.rotation': [(0, Z, C), (0.32, (-5, 20, 2), C), (0.6, (3, -24, -3), C), (0.74, (2, -20, -2), C), (0.9, (1, -23, -2), C), (1.2, Z, C)],
         'body.position': [(0, Z, C), (0.32, (1.0, 0.8, 0.5), C), (0.6, (-1.2, 0.2, -0.8), C), (1.2, Z, C)]},
        jaw([(0, 0), (0.28, -28), (0.85, -26), (1.08, -3), (1.2, 0)]),
        tongue([(0, 0, 0, 0, C), (0.3, 12, 24, 4, C), (0.48, 0, -6, 10, C), (0.64, -8, -32, 10, C), (0.78, -2, -22, 9, C), (0.95, 0, -6, 4, C), (1.2, 0, 0, 0, C)]),
        eyes([(0, Z), (0.32, (-1.2, 0.8, 1.5)), (0.6, (2.5, -0.5, -2.0)), (0.78, (1.2, 0.6, -0.8)), (1.2, Z)],
             [(0, Z), (0.32, (2.2, 0.6, -1.8)), (0.6, (-1.0, -0.4, 2.0)), (0.78, (0.5, 0.5, 0.8)), (1.2, Z)]),
        drool_keys([(0, 0), (0.32, -14), (0.6, 18), (0.8, -8), (1.2, 0)]),
    )),
    'tongue_grab': (2.6, False, merge(
        {'body.position': [(0, Z, C), (0.35, (0, 1.0, 1.8), C), (0.58, (0, 0.2, -2.4), C), (1.3, (0, 0.8, 1.0), C), (1.7, (0, 0, 0), C),
                           (2.05, (0, 1.4, 1.8), C), (2.25, (0, 0.2, -3.2), C), (2.6, Z, C)],
         'body.rotation': [(0, Z, C), (0.35, (-7, 0, 0), C), (0.58, (4, 0, 0), C), (1.3, (-3, 0, 0), C), (1.55, (2, 0, 0), C), (1.8, (-2, 0, 0), C),
                           (2.05, (-13, 0, 0), C), (2.25, (7, 0, 0), C), (2.6, Z, C)]},
        jaw([(0, 0), (0.3, -32), (1.15, -32), (1.3, 0), (1.45, -6), (1.6, 0), (1.75, -6), (1.9, 0), (2.1, 0), (2.2, -40), (2.45, -10), (2.6, 0)]),
        tongue([(0, 0, 0, 0, C), (0.3, 8, 0, 4, C), (0.55, -4, 0, 11, C), (0.75, 40, 0, 11, C), (1.15, 45, 0, 2, C), (1.3, 0, 0, 0, C), (2.6, 0, 0, 0, C)]),
        eyes([(0, Z), (0.35, (-0.5, 1, -1)), (0.6, (1, -1.2, 1)), (1.3, Z), (1.5, (SOCKET_IN * 0.5, 0, 0)), (1.9, (SOCKET_IN * 0.5, 0, 0)),
              (2.2, (2.5, 1.5, 1.0)), (2.32, (1.0, -1.5, 1.5)), (2.6, Z)], mirror=True),
        drool_keys([(0, 0), (0.6, -12), (0.9, 6), (1.3, 0), (1.6, 8), (1.9, -8), (2.25, 16), (2.45, -6), (2.6, 0)]),
    )),
    'melty_eyeball': (1.9, False, merge(
        {'body.rotation': [(0, Z, C), (0.5, (-6, -8, -6), C), (0.7, (-3, -2, -3), C), (0.84, (4, 7, 5), C), (0.96, (1, 4, 2), C), (1.1, (2, 5, 3), C),
                           (1.6, (0, 1, 0), C), (1.9, Z, C)],
         'body.position': [(0, Z, C), (0.5, (0.8, 1.6, 1.6), C), (0.84, (-1.4, 0, -1.4), C), (0.96, (-0.8, 0.8, -0.8), C), (1.9, Z, C)]},
        eyes(SLAM, [(0, Z), (0.5, (1.5, 1.0, -0.5)), (0.84, (1.8, -1.6, 1.4)), (0.98, (1.2, 0.8, 0.4)), (1.4, (1.0, 0.2, 0.2)), (1.9, Z)]),
        eyerot(SLAM_ROT, [(0, Z), (0.5, (-10, 25, 0)), (0.84, (10, -30, 0)), (1.4, (0, -20, 0)), (1.9, Z)]),
        jaw([(0, 0), (0.5, -9), (0.82, -2), (0.86, -16), (1.0, -5), (1.12, -10), (1.4, -2), (1.9, 0)]),
        drool_keys([(0, 0), (0.5, 10), (0.84, -20), (1.0, 12), (1.2, -6), (1.5, 2), (1.9, 0)]),
    )),
    'gushing_gloom': (1.9, False, merge(
        {'body.rotation': [(0, Z, C), (0.4, (-5, 10, 4), C), (0.55, (-3, 12, 3), C)] + [(round(0.62 + k * 0.07, 2), (-3 + 0.8 * (-1) ** k, 12, 3), L) for k in range(12)]
                          + [(1.6, (-1, 3, 1), C), (1.9, Z, C)],
         'body.position': [(0, Z, C), (0.4, (-0.6, 1.2, 0.6), C), (1.45, (-0.6, 1.2, 0.6), C), (1.9, Z, C)]},
        eyes([(0, Z), (1.9, Z)],
             [(0, Z), (0.18, (2, 1, 0)), (0.36, (5, 7, 8)), (0.5, (5, 8, 25)), (0.6, (5, 7, 21))]
             + [(round(0.66 + k * 0.07, 2), (5 + 0.4 * (-1) ** k, 7.5 + 0.9 * (-1) ** (k + 1), 22 + 0.8 * (-1) ** k), L) for k in range(11)]
             + [(1.45, (4, 6, 18)), (1.62, (2, 2, 6)), (1.76, (-0.6, 0, -0.5)), (1.9, Z)]),
        eyerot(None, [(0, Z), (0.36, (-10, -30, 0)), (0.5, (14, -62, 8)), (0.6, (10, -58, 8))]
               + [(round(0.66 + k * 0.07, 2), (10 + 3 * (-1) ** k, -58, 8), L) for k in range(11)] + [(1.45, (6, -40, 4)), (1.7, (0, -5, 0)), (1.9, Z)]),
        jaw([(0, 0), (0.45, -12), (1.35, -12), (1.6, -2), (1.9, 0)]),
        drool_keys([(0, 0), (0.45, -10), (0.7, 6), (1.0, -6), (1.3, 6), (1.6, -3), (1.9, 0)]),
    )),
    'eyeball_weight': (2.8, False, merge(
        {'body.position': [(0, Z, C), (0.7, (0, 2.2, 1.5), C), (1.05, (0, 2.8, 1.8), C)] + [(round(1.1 + k * 0.05, 2), (0.3 * (-1) ** k, 2.8, 1.8), L) for k in range(9)]
                          + [(1.6, (0, 3.0, 2.2), C), (1.84, (0, 0.4, -2.6), C), (1.96, (0, 1.2, -1.8), C), (2.1, (0, 0.6, -1.6), C), (2.6, (0, 0.2, 0), C), (2.8, Z, C)],
         'body.rotation': [(0, Z, C), (0.7, (-10, 0, 0), C), (1.05, (-13, 0, 0), C)] + [(round(1.1 + k * 0.05, 2), (-13, 0, 1.2 * (-1) ** k), L) for k in range(9)]
                          + [(1.6, (-15, 0, 0), C), (1.84, (6, 0, 0), C), (1.96, (2, 0, 0), C), (2.1, (4, 0, 0), C), (2.6, (1, 0, 0), C), (2.8, Z, C)],
         'leg_fl.rotation': [(0, Z, C), (1.6, (-8, 0, 0), C), (1.84, (10, 0, -6), C), (2.3, (2, 0, 0), C), (2.8, Z, C)],
         'leg_fr.rotation': [(0, Z, C), (1.6, (-8, 0, 0), C), (1.84, (10, 0, 6), C), (2.3, (2, 0, 0), C), (2.8, Z, C)]},
        eyes(WEIGHT, mirror=True),
        eyerot(WEIGHT_ROT, mirror=True),
        jaw([(0, 0), (1.0, -10), (1.6, -18), (1.84, -30), (2.0, -12), (2.14, -20), (2.5, -3), (2.8, 0)]),
        drool_keys([(0, 0), (1.6, 14), (1.84, -22), (2.0, 14), (2.2, -8), (2.5, 3), (2.8, 0)]),
    )),
    'weight_fail': (1.5, False, merge(
        {'body.position': [(0, (0, 3.0, 2.2), C), (0.2, (0, 1.6, 5.0), C), (0.6, (0, 0.2, 2.6), C), (0.85, (0, 0.6, 1.4), C), (1.5, Z, C)],
         'body.rotation': [(0, (-15, 0, 0), C), (0.2, (-20, 6, 5), C), (0.6, (2, -5, -4), C), (0.85, (-2, 2, 1), C), (1.5, Z, C)]},
        eyes([(0, W_TOP), (0.18, (9, 20, -24)), (0.4, (11, 8, -22)), (0.62, (10, 3, -16)), (0.78, (10.5, 4.5, -15)), (1.1, (3, 1, -2)), (1.28, (-0.8, 0, 0.4)),
              (1.5, Z)], mirror=True),
        eyerot([(0, (-80, 10, 0)), (0.18, (-140, 30, 20)), (0.4, (-200, 40, 30)), (0.62, (-230, 30, 20)), (1.1, (-345, 5, 0)), (1.28, (-362, 0, 0)), (1.5, (-360, 0, 0))],
               mirror=True),
        jaw([(0, -18), (0.2, -32), (0.6, -8), (0.85, -14), (1.2, -2), (1.5, 0)]),
        drool_keys([(0, 14), (0.2, 22), (0.6, -14), (0.9, 8), (1.2, -3), (1.5, 0)]),
    )),
    'croohoo': (1.6, False, merge(
        {'body.position': [(0, Z, C), (0.4, (0, 2.6, 1.6), C)] + [(round(0.45 + k * 0.06, 2), (0.35 * (-1) ** k, 2.6, 1.6), L) for k in range(14)]
                          + [(1.4, (0, 0.6, 0.2), C), (1.6, Z, C)],
         'body.rotation': [(0, Z, C), (0.4, (-15, 0, 0), C), (1.25, (-15, 0, 0), C), (1.42, (1, 0, 0), C), (1.6, Z, C)]},
        eyes([(0, Z), (0.3, (SOCKET_IN - 0.3, 0, 0)), (1.3, (SOCKET_IN - 0.3, 0, 0)), (1.46, (0.8, 0.2, 0.2)), (1.6, Z)], mirror=True),
        jaw([(0, 0), (0.35, -40), (1.25, -42), (1.45, -2), (1.6, 0)]),
        drool(1.6, 14),
    )),
    'eye_break_l': (1.3, False, merge(
        {'body.position': [(0, Z, C), (0.12, (1.8, 0.6, 0.6), C), (0.6, (0.6, 0.4, 0), C), (1.3, Z, C)],
         'body.rotation': [(0, Z, C), (0.12, (-5, -12, -10), C)] + [(round(0.22 + k * 0.07, 2), (-2, -7, -6 + 2.4 * (-1) ** k), L) for k in range(9)]
                          + [(1.3, Z, C)]},
        jaw([(0, 0), (0.12, -36), (0.8, -20), (1.05, -8), (1.3, 0)]),
        eyes(None, [(0, Z), (0.14, (5, 3.5, 1.5)), (0.3, (3.5, 1.5, 1)), (0.5, (4.2, 2.2, 1.2)), (0.9, (2, 1, 0.5)), (1.1, (-0.5, 0, 0)), (1.3, Z)]),
        eyerot(None, [(0, Z), (0.14, (-20, 30, 0)), (0.5, (-10, 22, 0)), (1.3, Z)]),
        drool_keys([(0, 0), (0.12, 24), (0.4, -14), (0.7, 8), (1.0, -3), (1.3, 0)]),
    )),
    'eye_break_r': (1.3, False, merge(
        {'body.position': [(0, Z, C), (0.12, (-1.8, 0.6, 0.6), C), (0.6, (-0.6, 0.4, 0), C), (1.3, Z, C)],
         'body.rotation': [(0, Z, C), (0.12, (-5, 12, 10), C)] + [(round(0.22 + k * 0.07, 2), (-2, 7, 6 + 2.4 * (-1) ** k), L) for k in range(9)]
                          + [(1.3, Z, C)]},
        jaw([(0, 0), (0.12, -36), (0.8, -20), (1.05, -8), (1.3, 0)]),
        eyes([(0, Z), (0.14, (5, 3.5, 1.5)), (0.3, (3.5, 1.5, 1)), (0.5, (4.2, 2.2, 1.2)), (0.9, (2, 1, 0.5)), (1.1, (-0.5, 0, 0)), (1.3, Z)]),
        eyerot([(0, Z), (0.14, (-20, 30, 0)), (0.5, (-10, 22, 0)), (1.3, Z)]),
        drool_keys([(0, 0), (0.12, -24), (0.4, 14), (0.7, -8), (1.0, 3), (1.3, 0)]),
    )),
    'wail': (1.0, True, merge(
        {'body.position': [(round(k * 0.05, 2), (0.35 * math.sin(k * 2 * math.pi / 20 * 7), 3.0 + 0.3 * math.sin(k * 2 * math.pi / 20 * 4), 2.0), L) for k in range(21)],
         'body.rotation': [(round(k * 0.05, 2), (-20 + 1.2 * math.sin(k * 2 * math.pi / 20 * 5), 1.5 * math.sin(k * 2 * math.pi / 20 * 3), 1.0 * math.sin(k * 2 * math.pi / 20 * 8)), L)
                           for k in range(21)],
         'leg_fl.rotation': [(0, (-18, 0, 0), C), (1.0, (-18, 0, 0), C)], 'leg_fr.rotation': [(0, (-18, 0, 0), C), (1.0, (-18, 0, 0), C)]},
        jaw([(0, -44), (0.5, -40), (1.0, -44)]),
        eyes([(0, (-1.0, 0, 0)), (0.5, (-1.4, 0, 0)), (1.0, (-1.0, 0, 0))], mirror=True),
        drool(1.0, 18),
    )),
    'stagger': (2.0, True, merge(
        {'body.position': cyc(2.0, lambda p: [0, -2.2 + 0.3 * math.sin(2 * math.pi * p), 0]),
         'body.rotation': cyc(2.0, lambda p: [6, 0, 7 + 1.5 * math.sin(2 * math.pi * p)]),
         'leg_fl.rotation': cyc(2.0, lambda p: [10, 0, -25]), 'leg_fr.rotation': cyc(2.0, lambda p: [10, 0, 25])},
        jaw([(0, -18), (1.0, -21), (2.0, -18)]),
        tongue([(0, -30, 4, 5, C), (1.0, -34, -4, 5.5, C), (2.0, -30, 4, 5, C)]),
        eyes([(0, (9, GROUND + 2.6, 5)), (1.0, (9.6, GROUND + 2.9, 5.6)), (2.0, (9, GROUND + 2.6, 5))],
             [(0, (8.4, GROUND + 2.8, 6.2)), (1.0, (7.8, GROUND + 2.5, 5.6)), (2.0, (8.4, GROUND + 2.8, 6.2))]),
        eyerot([(0, (40, 10, 30)), (1.0, (44, -8, 34)), (2.0, (40, 10, 30))], [(0, (36, -6, 28)), (1.0, (40, 10, 32)), (2.0, (36, -6, 28))]),
    )),
    'hop': (1.0, False, merge(
        {'body.position': [(0, Z, C), (0.2, (0, -1.5, 0), C), (0.5, (0, 9, -4), C), (0.78, (0, 0, -8), C), (0.88, (0, -1.2, -8), C), (1.0, (0, 0, -8), C)],
         'body.rotation': [(0, Z, C), (0.2, (4, 0, 0), C), (0.45, (-10, 0, 0), C), (0.78, (6, 0, 0), C), (0.9, (-1, 0, 0), C), (1.0, Z, C)],
         'leg_bl.rotation': [(0, Z, C), (0.2, (10, 0, 0), C), (0.45, (-55, 0, 0), C), (0.78, (-10, 0, 0), C), (1.0, Z, C)],
         'leg_br.rotation': [(0, Z, C), (0.2, (10, 0, 0), C), (0.45, (-55, 0, 0), C), (0.78, (-10, 0, 0), C), (1.0, Z, C)],
         'leg_fl.rotation': [(0, Z, C), (0.45, (30, 0, 0), C), (0.78, (-12, 0, 0), C), (1.0, Z, C)],
         'leg_fr.rotation': [(0, Z, C), (0.45, (30, 0, 0), C), (0.78, (-12, 0, 0), C), (1.0, Z, C)]},
        eyes([(0, Z), (0.2, (0.5, 1.0, 0)), (0.5, (1.5, -2.5, 1.0)), (0.8, (2.0, 2.5, -1.0)), (0.9, (1.2, -1.5, 0.5)), (1.0, Z)], mirror=True),
        drool_keys([(0, 0), (0.5, -16), (0.8, 18), (0.92, -6), (1.0, 0)]),
    )),
    'death': (2.6, False, merge(
        {'body.position': [(0, Z, C), (0.4, (0, 1.8, 0), C), (0.9, (0, 0.6, 0), C), (1.6, (0, -2.5, 0), C), (2.6, (0, -3.0, 0), C)],
         'body.rotation': [(0, Z, C), (0.4, (-16, 0, 0), C), (0.9, (-6, 0, 3), C), (1.6, (8, 0, 10), C), (2.6, (9, 0, 11), C)],
         'leg_fl.rotation': [(0, Z, C), (1.6, (20, 0, -40), C), (2.6, (20, 0, -40), C)],
         'leg_fr.rotation': [(0, Z, C), (1.6, (20, 0, 40), C), (2.6, (20, 0, 40), C)]},
        jaw([(0, 0), (0.4, -40), (0.9, -20), (1.0, -28), (1.6, -12), (2.6, -14)]),
        eyes([(0, Z), (0.4, (-1, 0.5, 0)), (1.0, (3, 0, 1)), (1.5, (8, GROUND + 6, 4)), (1.75, (10, GROUND + 1.5, 6)), (1.9, (10.4, GROUND + 3.0, 6.3)),
              (2.1, (10.6, GROUND + 1.6, 6.5)), (2.6, (10.6, GROUND + 1.6, 6.5))],
             [(0, Z), (0.45, (-1, 0.5, 0)), (1.1, (3, 0, 1)), (1.6, (7, GROUND + 6, 5)), (1.85, (9.2, GROUND + 1.8, 7)), (2.0, (9.5, GROUND + 3.2, 7.2)),
              (2.2, (9.6, GROUND + 1.9, 7.4)), (2.6, (9.6, GROUND + 1.9, 7.4))]),
        eyerot([(0, Z), (1.0, (20, 0, 10)), (1.8, (60, 10, 40)), (2.6, (64, 10, 44))], [(0, Z), (1.1, (18, 0, 8)), (1.9, (56, -8, 36)), (2.6, (60, -8, 40))]),
        tongue([(0, 0, 0, 0, C), (1.2, 0, 0, 0, C), (1.8, -30, 6, 5, C), (2.6, -36, 8, 6, C)]),
        drool(2.6, 10),
    )),
}

# ---------------------------------------------------------------- sampling, kept out of the floor
GROUNDED = {'body', 'jaw', 'leg_fl', 'leg_fr', 'leg_bl', 'leg_br'}      # what lifts the body when it dips under the floor
CLEAR = 0.05


def frames(length, chans):
    n = int(round(length * 30))
    out = []
    for i in range(n + 1):
        fr = {}
        for key, ks in chans.items():
            bone, ch = key.split('.')
            fr.setdefault(bone, {})['rot' if ch == 'rotation' else 'pos'] = sample(sorted(ks, key=lambda k: k[0]), i / 30)
        out.append(fr)
    return out


def unclip(groups, fr, report):
    """Lifts the body out of the floor; an eye far out on its cords stays where it was keyed, and none sinks under the floor."""
    import toad_pose as P
    W = P.world(groups, fr)
    lo = P.min_y(groups, W, GROUNDED)
    lift = max(0.0, CLEAR - lo)
    names = [g[0] for g in groups]
    body = fr.setdefault('body', {})
    bp = list(body.get('pos', (0, 0, 0)))
    bp[1] += lift
    body['pos'] = bp
    W = P.world(groups, fr)
    Rb = W[names.index('body')][:3, :3]
    for side in 'lr':
        e = fr.setdefault('eye_' + side, {})
        p = np.array(e.get('pos', (0, 0, 0)), float)
        w = min(1.0, max(0.0, (np.linalg.norm(p) - 4.0) / 10.0))   # in its socket it rides the body; far out it holds its place
        p = p + Rb.T @ np.array([0, -lift * w, 0])
        e['pos'] = list(p)
        W = P.world(groups, fr)
        cy = (W[names.index('eye_' + side)] @ np.array(list(EYE_C[side]) + [1]))[1]
        if cy - EYE_R * 0.92 < 0:
            e['pos'] = list(p + Rb.T @ np.array([0, EYE_R * 0.92 - cy, 0]))
    # the drool hangs: whatever the body and jaw tip, it keeps hanging down (its keys only swing it), shortened by lifting its swing
    t = fr.setdefault('tear', {})
    tr = list(t.get('rot', (0, 0, 0)))
    tr[0] -= fr.get('body', {}).get('rot', (0, 0, 0))[0] + fr.get('jaw', {}).get('rot', (0, 0, 0))[0]
    t['rot'] = tr
    W = P.world(groups, fr)
    dl = P.min_y(groups, W, {'tear'})
    if dl < CLEAR:                                   # and never through the floor: drawn up into the jaw (a shorter drip)
        Rj = W[names.index('jaw')][:3, :3]
        t['pos'] = list(Rj.T @ np.array([0, CLEAR - dl, 0]))
    else:
        t['pos'] = [0, 0, 0]
    # the tongue lies on the floor rather than through it: curl it up just enough (the tip most)
    tl = P.min_y(groups, P.world(groups, fr), set(TONGUE))
    if tl < 0:
        base = {n: list(fr.get(n, {}).get('rot', (0, 0, 0))) for n in TONGUE}
        lo_d, hi_d = 0.0, 60.0
        for _ in range(14):
            mid = (lo_d + hi_d) / 2
            for i, n in enumerate(TONGUE):
                fr.setdefault(n, {})['rot'] = [base[n][0] + mid * (0.6 + 0.4 * i / 5), base[n][1], base[n][2]]
            if P.min_y(groups, P.world(groups, fr), set(TONGUE)) < CLEAR:
                lo_d = mid
            else:
                hi_d = mid
        for i, n in enumerate(TONGUE):
            fr[n]['rot'] = [base[n][0] + hi_d * (0.6 + 0.4 * i / 5), base[n][1], base[n][2]]
        report['curl'] = max(report.get('curl', 0), hi_d)
    W = P.world(groups, fr)
    report['lift'] = max(report.get('lift', 0), lift)
    report['tongue'] = min(report.get('tongue', 99), P.min_y(groups, W, set(TONGUE)))
    report['tear'] = min(report.get('tear', 99), P.min_y(groups, W, {'tear'}))


def main():
    import toad_pose as P
    groups = P.load()
    data = {}
    for name, (length, loop, chans) in KEYS.items():
        rep = {}
        frs = frames(length, chans)
        for fr in frs:
            unclip(groups, fr, rep)
        bones = {}
        for i, fr in enumerate(frs):
            for bone, chs in fr.items():
                for ch, v in chs.items():
                    bones.setdefault(bone, {}).setdefault(ch, []).append([round(i / 30, 4)] + [round(float(x), 3) for x in v])
        data[name] = {'length': length, 'loop': loop, 'bones': bones}
        print(f'{name:15s} lifted up to {rep["lift"]:.2f} px, tongue lowest {rep["tongue"]:.2f} (curled up {rep.get("curl", 0):.1f} deg), drool lowest {rep["tear"]:.2f}')
    json.dump(data, open(OUT, 'w'), separators=(',', ':'))
    print('wrote', OUT)


if __name__ == '__main__':
    main()
