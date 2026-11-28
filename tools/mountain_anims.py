"""Mountain of Smiling Bodies' animations as Blockbench-style keyframes (timed from its LobCorp clips: Level0_Default, LevelN_Walk,
Level1_Attack, Level2_Attack, Level3_Attack_01-03, LevelN_Change, Dead), sampled to assets/projectminecraft/animations/mountain.json
for DreamingMesh (same format and sampling as tools/onesin_anims.py). One set for every level: a channel for a ball or leg a level
doesn't have is simply unused.
Groups: body/body2/body3 (each ball, pivot at its centre), legN_l / legN_r (pivot at the hip; riding on ball N at level 1+).
Sense: +x tips a part's top backward (a leg's foot forward), +z rolls it to its left (a left leg's foot up and in).

  idle      3 s loop   contained: tipped back, its shut mouth to the ceiling, squatting, breathing
  restless  2 s loop   contained at counter 1: the same, twitching and shuddering
  walk      0.9 s loop scuttling: the legs stepping in turn, the balls bobbing one after another
  bite      0.8 s      level 1: drawn back, then a lunge, mouth first
  roar      2.6 s      level 2: the second ball climbs onto the first and screams, shaking (Level2_Attack)
  slam      1.2 s      level 3: the front rears up, then crashes face-first ahead (Level3_Attack_01)
  sweep     1.35 s     level 3: the tail ball curls up over its back and smashes down behind (Level3_Attack_03, the wide slam)
  vomit     2.2 s      level 3: a tower of all three, the top ball bent over the front, heaving acid (Level3_Attack_02)
  grow      1.4 s      a new ball bulging out behind and settling
  shrink    1.0 s      the last ball wrenched off
  down      2.0 s      suppressed: the legs give, it sinks and lies still
Run: python tools/mountain_anims.py"""
import json
import os

from onesin_anims import sample, C, L

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'animations', 'mountain.json')
BALLS = ('body', 'body2', 'body3')


def jitter(length, step, amp, seed, base=(0, 0, 0), grow=False):
    r = __import__('random').Random(seed)
    keys = []
    n = int(round(length / step))
    for i in range(n + 1):
        t = i * step
        a = amp * (t / length if grow else 1)
        keys.append((round(t, 3), [base[0] + r.uniform(-a, a), base[1] + r.uniform(-a, a) * 0.5, base[2] + r.uniform(-a, a)], L))
    keys[-1] = (keys[-1][0], list(keys[0][1]) if not grow else keys[-1][1], L)
    return keys


def legs_all(fn):
    """Channels for every leg: fn(ball index, side +1 right / -1 left) -> {channel: keys}."""
    out = {}
    for i in range(3):
        for side, s in (('l', -1), ('r', 1)):
            for ch, ks in fn(i, s).items():
                out[f'leg{i + 1}_{side}.{ch}'] = ks
    return out


def folded(i, s, breathe=0.0):
    # tucked up against the ball's flank, the body sunk onto the floor
    return {'rotation': [(0, [-14, 0, s * -28], C), (3.0, [-14, 0, s * -28], C)], 'position': [(0, [0, -4, 0], C), (3.0, [0, -4, 0], C)]}


def cyc(length, fn, step=0.05):
    """A looping channel sampled from fn(phase 0..1) -> [x, y, z]."""
    import math
    n = int(round(length / step))
    return [(round(k * step, 3), fn((k * step / length) % 1.0), L) for k in range(n + 1)]


def walk_leg(i, s):
    import math
    off = (0.5 if s > 0 else 0.0) + i * 0.2
    return {'rotation': cyc(0.9, lambda p: [30 * math.sin(2 * math.pi * (p + off)), 0, s * (-5 + 5 * math.cos(2 * math.pi * (p + off)))])}


def ball_walk(k):
    import math
    return {'position': cyc(0.9, lambda p: [0, 0.45 * (1 - math.cos(4 * math.pi * (p - k * 0.12))), 0]),
            'rotation': cyc(0.9, lambda p: [-3, 0, (4 - k) * math.sin(2 * math.pi * (p - k * 0.12))])}


def lid(length, shut):
    """A ball's mouth clamping shut over these (start, end) spans (LobCorp's "close mouth" overlay): its lid group is lifted to
    y 1000 while shut (DreamingMesh draws a lid only then) and snaps back between."""
    keys = [(0.0, [0, 0, 0], L)]
    for s0, s1 in shut:
        keys += [(max(0.0, s0 - 0.001), [0, 0, 0], L), (s0, [0, 1000, 0], L), (max(s0, s1 - 0.001), [0, 1000, 0], L)]
        if s1 < length:
            keys.append((s1, [0, 0, 0], L))
    if shut and shut[0][0] == 0:
        keys = keys[1:]
    keys.append((length, keys[-1][1] if shut and shut[-1][1] >= length else [0, 0, 0], L))
    return keys


KEYS = {
    'idle': (3.0, True, {
        # tipped right back, its shut mouth to the ceiling, squatting on its legs, breathing
        'body.position': [(0, [0, -4, 2], C), (1.5, [0, -3.3, 2], C), (3.0, [0, -4, 2], C)],
        'body.rotation': [(0, [76, 0, 2], C), (1.5, [72, 0, -2], C), (3.0, [76, 0, 2], C)],
        **legs_all(lambda i, s: folded(i, s)),
    }),
    'restless': (2.0, True, {
        'body.position': [(0, [0, -4, 2], C), (2.0, [0, -4, 2], C)],
        'body.rotation': jitter(2.0, 0.1, 3.5, 3, base=(74, 0, 0)),
        **legs_all(lambda i, s: {'rotation': jitter(2.0, 0.1, 6, 10 + i * 2 + (s > 0), base=(-14, 0, s * -26)),
                                 'position': [(0, [0, -4, 0], C), (2.0, [0, -4, 0], C)]}),
    }),
    'walk': (0.9, True, {
        'lid.position': lid(0.9, [(0.24, 0.45), (0.69, 0.9)]),
        'lid2.position': lid(0.9, [(0.42, 0.66)]),
        'lid3.position': lid(0.9, [(0.19, 0.37), (0.6, 0.71)]),

        **{f'{bn}.{ch}': ks for k, bn in enumerate(BALLS) for ch, ks in ball_walk(k).items()},
        **legs_all(walk_leg),
    }),
    'bite': (0.8, False, {
        'lid.position': lid(0.8, [(0.36, 0.75)]),

        'body.rotation': [(0, [0, 0, 0], C), (0.25, [12, 0, 0], C), (0.36, [-20, 0, 0], L), (0.5, [-16, 0, 0], C), (0.8, [0, 0, 0], C)],
        'body.position': [(0, [0, 0, 0], C), (0.25, [0, 0.5, 2.5], C), (0.36, [0, -1.5, -7], L), (0.5, [0, -1.2, -6], C), (0.8, [0, 0, 0], C)],
        **legs_all(lambda i, s: {'rotation': [(0, [0, 0, 0], C), (0.25, [-12, 0, s * 6], C), (0.36, [18, 0, s * -4], L), (0.8, [0, 0, 0], C)]}),
    }),
    'roar': (2.6, False, {
        # Level2_Attack: the second ball clambers up onto the first's back and screams at the sky, shaking; the first sags under it
        'lid.position': lid(2.6, [(0.35, 2.3)]),

        'body.position': [(0, [0, 0, 0], C), (0.4, [0, -2.5, -1], C), (2.1, [0, -2.5, -1], C), (2.6, [0, 0, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.4, [-12, 0, 0], C), (2.1, [-12, 0, 0], C), (2.6, [0, 0, 0], C)],
        'body2.position': [(0, [0, 0, 0], C), (0.22, [-1.5, 14, -6], C), (0.5, [-3.5, 25, -15], C)]
        + [(round(0.6 + k * 0.1, 3), [-3.5 + (0.6 if k % 2 else -0.6), 25 + (0.8 if k % 2 else 0), -15], L) for k in range(15)]
        + [(2.1, [-3.5, 25, -15], C), (2.35, [-1.5, 12, -6], C), (2.6, [0, 0, 0], C)],
        'body2.rotation': [(0, [0, 0, 0], C), (0.22, [-25, 25, 10], C), (0.5, [-8, 60, 50], C)]
        + [(round(0.6 + k * 0.1, 3), [-8 + (4 if k % 2 else -4), 60, 50 + (5 if k % 2 else -5)], L) for k in range(15)]
        + [(2.1, [-8, 60, 50], C), (2.6, [0, 0, 0], C)],
        **legs_all(lambda i, s: {'rotation': [(0, [0, 0, 0], C), (0.4, [8, 0, s * -10], C), (2.1, [8, 0, s * -10], C), (2.6, [0, 0, 0], C)]} if i == 0 else
                   {'rotation': [(0, [0, 0, 0], C), (0.3, [-30, 0, s * 40], C)] + [(round(0.5 + k * 0.15, 3), [-20 + (12 if k % 2 else -12), 0, s * (45 + (10 if k % 2 else -5))], C) for k in range(11)] + [(2.6, [0, 0, 0], C)]}),
    }),
    'slam': (1.2, False, {
        # Level3_Attack_01: the front two rear up, mouths wide, the tail sagging; then crash face-first into the floor ahead
        'lid.position': lid(1.2, [(0.6, 0.85)]),
        'lid2.position': lid(1.2, [(0.62, 0.85)]),

        'body.position': [(0, [0, 0, 0], C), (0.35, [0, 10, -3], C), (0.52, [0, 13, -5], C), (0.62, [0, -4, -10], L), (0.75, [0, -2, -9], C), (0.9, [0, -2.5, -9], C), (1.2, [0, 0, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.35, [24, 0, 0], C), (0.52, [30, 0, 0], C), (0.62, [-34, 0, 0], L), (0.75, [-27, 0, 0], C), (0.9, [-29, 0, 0], C), (1.2, [0, 0, 0], C)],
        'body2.position': [(0, [0, 0, 0], C), (0.35, [-1, 6, -2], C), (0.52, [-1, 8, -3], C), (0.64, [0, -2, -6], L), (0.9, [0, -1.5, -5], C), (1.2, [0, 0, 0], C)],
        'body2.rotation': [(0, [0, 0, 0], C), (0.35, [12, 0, 0], C), (0.52, [16, 0, 0], C), (0.64, [-16, 0, 0], L), (0.9, [-12, 0, 0], C), (1.2, [0, 0, 0], C)],
        'body3.position': [(0, [0, 0, 0], C), (0.35, [0, -3, 2], C), (0.52, [0, -3.5, 2], C), (0.66, [0, 6, -1], L), (0.8, [0, 2, 0], C), (1.2, [0, 0, 0], C)],
        'body3.rotation': [(0, [0, 0, 0], C), (0.35, [-16, 0, 0], C), (0.52, [-18, 0, 0], C), (0.66, [12, 0, 0], L), (0.8, [4, 0, 0], C), (1.2, [0, 0, 0], C)],
        **legs_all(lambda i, s: {'rotation': [(0, [0, 0, 0], C), (0.35, [40, 0, s * -14], C), (0.52, [48, 0, s * -18], C), (0.62, [-10, 0, s * 22], L), (0.9, [-6, 0, s * 18], C), (1.2, [0, 0, 0], C)]} if i == 0 else
                   {'rotation': [(0, [0, 0, 0], C), (0.4, [15, 0, s * -8], C), (0.64, [-8, 0, s * 14], L), (1.2, [0, 0, 0], C)]}),
    }),
    'sweep': (1.35, False, {
        # Level3_Attack_03 (the wide slam): the tail ball curls up and over its back like a scorpion's sting, screaming, then
        # whips down and smashes the floor behind it
        'lid3.position': lid(1.35, [(0.82, 1.05)]),

        'body.position': [(0, [0, 0, 0], C), (0.4, [0, -2, -2], C), (0.8, [0, -2, -2], C), (0.84, [0, -0.5, -2], L), (0.95, [0, -2, -2], C), (1.35, [0, 0, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.4, [-8, 0, 0], C), (0.8, [-8, 0, 0], C), (0.84, [-2, 0, 2], L), (0.95, [-8, 0, 0], C), (1.35, [0, 0, 0], C)],
        'body2.position': [(0, [0, 0, 0], C), (0.4, [-2, 14, -8], C), (0.6, [-2, 18, -11], C), (0.72, [0, 12, -4], L), (0.82, [0, 2, 4], L), (0.95, [0, 1, 3], C), (1.1, [0, 1, 3], C), (1.35, [0, 0, 0], C)],
        'body2.rotation': [(0, [0, 0, 0], C), (0.4, [-25, 0, 0], C), (0.6, [-35, 0, 0], C), (0.72, [-10, 0, 0], L), (0.82, [15, 0, 0], L), (1.1, [12, 0, 0], C), (1.35, [0, 0, 0], C)],
        'body3.position': [(0, [0, 0, 0], C), (0.4, [1, 38, -22], C), (0.6, [1, 50, -32], C), (0.72, [0, 30, 5], L), (0.82, [0, -6, 18], L), (0.92, [0, -3, 16], C), (1.1, [0, -4, 17], C), (1.35, [0, 0, 0], C)],
        'body3.rotation': [(0, [0, 0, 0], C), (0.4, [-60, 0, 0], C), (0.6, [-95, 0, 0], C), (0.72, [-30, 0, 0], L), (0.82, [30, 0, 0], L), (0.92, [24, 0, 4], C), (1.1, [26, 0, 0], C), (1.35, [0, 0, 0], C)],
        **legs_all(lambda i, s: {'rotation': [(0, [0, 0, 0], C), (0.4, [-10, 0, s * -16], C), (0.8, [-10, 0, s * -16], C), (0.84, [-4, 0, s * 4], L), (1.35, [0, 0, 0], C)]} if i == 0 else
                   {'rotation': [(0, [0, 0, 0], C), (0.4, [-20, 0, s * (30 + 10 * i)], C), (0.6, [10, 0, s * (50 + 10 * i)], C), (0.82, [30, 0, s * 10], L), (1.1, [20, 0, s * 20], C), (1.35, [0, 0, 0], C)]}),
    }),
    'vomit': (2.2, False, {
        # Level3_Attack_02: the chain climbs onto itself into a tower, the tail ball on top bending over the front, its mouth
        # aimed down ahead, heaving out the acid; then it unstacks
        'lid.position': lid(2.2, [(0.2, 2.0)]),
        'lid2.position': lid(2.2, [(0.2, 2.0)]),

        'body.position': [(0, [0, 0, 0], C), (0.4, [0, -2, 0], C), (1.8, [0, -2, 0], C), (2.2, [0, 0, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.4, [10, 0, 0], C), (1.8, [10, 0, 0], C), (2.2, [0, 0, 0], C)],
        'body2.position': [(0, [0, 0, 0], C), (0.3, [-2, 18, -10], C), (0.5, [-3.5, 27, -21], C), (0.65, [-3.5, 26, -22], C), (1.6, [-3.5, 26, -22], C), (1.85, [-2, 15, -8], C), (2.2, [0, 0, 0], C)],
        'body2.rotation': [(0, [0, 0, 0], C), (0.3, [-30, 0, 0], C), (0.5, [-15, 0, 0], C), (1.6, [-12, 0, 0], C), (1.85, [-25, 0, 0], C), (2.2, [0, 0, 0], C)],
        'body3.position': [(0, [0, 0, 0], C), (0.3, [0, 30, -22], C), (0.5, [2, 55, -45], C), (0.65, [2.5, 52, -62], C)]
        + [(round(0.7 + k * 0.075, 3), [2.5, 52 + (1.2 if k % 2 else 0), -62 + (1 if k % 2 else 0)], L) for k in range(12)]
        + [(1.6, [2.5, 52, -62], C), (1.85, [0, 35, -20], C), (2.2, [0, 0, 0], C)],
        'body3.rotation': [(0, [0, 0, 0], C), (0.3, [-40, 0, 0], C), (0.5, [-50, -30, 25], C), (0.65, [0, -60, 50], C)]
        + [(round(0.7 + k * 0.075, 3), [(4 if k % 2 else -4), -60, 50 + (5 if k % 2 else -3)], L) for k in range(12)]
        + [(1.6, [0, -60, 50], C), (1.85, [-40, -20, 10], C), (2.2, [0, 0, 0], C)],
        **legs_all(lambda i, s: {'rotation': [(0, [0, 0, 0], C), (0.4, [0, 0, s * -14], C), (1.8, [0, 0, s * -14], C), (2.2, [0, 0, 0], C)]} if i == 0 else
                   {'rotation': [(0, [0, 0, 0], C), (0.4, [-30, 0, s * 40], C)] + [(round(0.6 + k * 0.12, 3), [-25 + (10 if k % 2 else -10), 0, s * (45 + (8 if k % 2 else -4))], C) for k in range(9)] + [(2.2, [0, 0, 0], C)]}),
    }),
    'grow': (1.4, False, {
        'body.rotation': jitter(1.4, 0.07, 4, 21, grow=False),
        'body2.position': [(0, [0, -2, -16], C), (0.7, [0, 1, 2], C), (1.0, [0, 0, -1], C), (1.4, [0, 0, 0], C)],
        'body3.position': [(0, [0, -2, -16], C), (0.7, [0, 1, 2], C), (1.0, [0, 0, -1], C), (1.4, [0, 0, 0], C)],
        'body2.rotation': [(0, [20, 0, 0], C), (0.7, [-8, 0, 0], C), (1.4, [0, 0, 0], C)],
        'body3.rotation': [(0, [20, 0, 0], C), (0.7, [-8, 0, 0], C), (1.4, [0, 0, 0], C)],
    }),
    'shrink': (1.0, False, {
        'body.rotation': [(0, [0, 0, 0], C), (0.15, [-10, 0, 6], L), (0.3, [8, 0, -6], L), (0.5, [-4, 0, 3], C), (1.0, [0, 0, 0], C)],
        'body.position': [(0, [0, 0, 0], C), (0.15, [0, -1.5, -2], L), (0.5, [0, 0, 0], C), (1.0, [0, 0, 0], C)],
    }),
    'down': (2.0, False, {
        'lid.position': lid(2.0, [(0.9, 2.0)]),
        'lid2.position': lid(2.0, [(1.0, 2.0)]),
        'lid3.position': lid(2.0, [(1.1, 2.0)]),

        'body.position': [(0, [0, 0, 0], C), (0.5, [0, -4, 0], C), (1.2, [0, -9.5, 0], C), (2.0, [0, -9.5, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.6, [-10, 0, 6], C), (1.2, [14, 0, -4], C), (2.0, [14, 0, -4], C)],
        **{f'{b}.position': [(0, [0, 0, 0], C), (0.6, [0, -4, 0], C), (1.3, [0, -9.5, 0], C), (2.0, [0, -9.5, 0], C)] for b in ('body2', 'body3')},
        **legs_all(lambda i, s: {'rotation': [(0, [0, 0, 0], C), (0.6, [0, 0, s * 30], C), (1.2, [0, 0, s * 70], C), (2.0, [0, 0, s * 70], C)],
                                 'position': [(0, [0, 0, 0], C), (1.2, [0, 3.5, 0], C), (2.0, [0, 3.5, 0], C)]}),
    }),
}


def main():
    data = {}
    for name, (length, loop, chans) in KEYS.items():
        bones = {}
        for key, ks in chans.items():
            bone, ch = key.split('.')
            ks = sorted(ks, key=lambda k: k[0])
            n = int(round(length * 30))
            pts = [[round(i / 30, 4)] + [round(v, 3) for v in sample(ks, i / 30)] for i in range(n + 1)]
            bones.setdefault(bone, {})['rot' if ch == 'rotation' else 'pos'] = pts
        data[name] = {'length': length, 'loop': loop, 'bones': bones}
    json.dump(data, open(OUT, 'w'), separators=(',', ':'))
    print('wrote', OUT, list(data))


if __name__ == '__main__':
    main()
