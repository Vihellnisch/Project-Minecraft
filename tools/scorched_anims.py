"""Scorched Girl's animations as Blockbench-style keyframes (timed from LobCorp's MatchGirl clips), sampled to
assets/projectminecraft/animations/scorched_girl.json for DreamingMesh (same format and sampling as tools/onesin_anims.py).
Groups: body (pivot at the hips), head (neck), tail_l / tail_r (where they leave the head), leg_l / leg_r (hips).
Sense: +x tips a part's top backward (away from her face; a leg's foot forward), +z rolls it to her left.

  idle    2 s loop   standing still, only a slight sway; the flame does the moving
  cower   2 s loop   during work: backed into the corner, crouched, head down, trembling
  walk    1 s loop   thin legs stepping, sobbing, head hung, ponytails swinging
  ignite  5 s        the moments before the blast: she stops, trembles harder and harder, looks up
Run: python tools/scorched_anims.py"""
import json
import math
import os

from onesin_anims import sample, C, L

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'animations', 'scorched_girl.json')


def jitter(length, step, amp, seed, base=(0, 0, 0), grow=False):
    """Trembling: small quick shakes (growing over the clip if grow)."""
    r = __import__('random').Random(seed)
    keys = []
    n = int(round(length / step))
    for i in range(n + 1):
        t = i * step
        a = amp * (t / length if grow else 1)
        keys.append((round(t, 3), [base[0] + r.uniform(-a, a) * 0.5, base[1] + r.uniform(-a, a) * 0.3, base[2] + r.uniform(-a, a)], L))
    keys[-1] = (keys[-1][0], list(keys[0][1]) if not grow else keys[-1][1], L)
    return keys


KEYS = {
    'idle': (2.0, True, {
        'body.rotation': [(0, [0, 0, 1.2], C), (1.0, [0, 0, -1.2], C), (2.0, [0, 0, 1.2], C)],
        'head.rotation': [(0, [0, 0, -1.5], C), (1.0, [1.5, 0, 1.5], C), (2.0, [0, 0, -1.5], C)],
        'tail_l.rotation': [(0, [0, 0, 3], C), (1.0, [0, 0, -2], C), (2.0, [0, 0, 3], C)],
        'tail_r.rotation': [(0, [0, 0, -3], C), (1.0, [0, 0, 2], C), (2.0, [0, 0, -3], C)],
    }),
    'cower': (2.0, True, {
        'body.position': [(0, [0, -0.9, 1.2], C), (2.0, [0, -0.9, 1.2], C)],
        'body.rotation': jitter(2.0, 0.1, 1.6, 3, base=(9, 0, 0)),
        'head.rotation': [(0, [-16, 0, 4], C), (1.0, [-18, 0, 5], C), (2.0, [-16, 0, 4], C)],
        'leg_l.rotation': [(0, [-14, 0, 0], C), (2.0, [-14, 0, 0], C)],
        'leg_r.rotation': [(0, [-14, 0, 0], C), (2.0, [-14, 0, 0], C)],
        'tail_l.rotation': [(0, [0, 0, 10], C), (2.0, [0, 0, 10], C)],
        'tail_r.rotation': [(0, [0, 0, -10], C), (2.0, [0, 0, -10], C)],
    }),
    'walk': (1.0, True, {
        'leg_l.rotation': [(0, [24, 0, 0], C), (0.5, [-24, 0, 0], C), (1.0, [24, 0, 0], C)],
        'leg_r.rotation': [(0, [-24, 0, 0], C), (0.5, [24, 0, 0], C), (1.0, [-24, 0, 0], C)],
        'body.position': [(0, [0, 0, 0], C), (0.25, [0, 0.35, 0], C), (0.5, [0, 0, 0], C), (0.75, [0, 0.35, 0], C), (1.0, [0, 0, 0], C)],
        'body.rotation': [(0, [-3, 0, 2], C), (0.5, [-3, 0, -2], C), (1.0, [-3, 0, 2], C)],
        'head.rotation': [(0, [-8, 0, -2], C), (0.25, [-10, 0, 0], C), (0.5, [-8, 0, 2], C), (0.75, [-10, 0, 0], C), (1.0, [-8, 0, -2], C)],
        'tail_l.rotation': [(0, [8, 0, 4], C), (0.5, [-8, 0, 0], C), (1.0, [8, 0, 4], C)],
        'tail_r.rotation': [(0, [-8, 0, -4], C), (0.5, [8, 0, 0], C), (1.0, [-8, 0, -4], C)],
    }),
    'ignite': (5.0, False, {
        'body.position': [(0, [0, 0, 0], C), (5.0, [0, 0.6, 0], C)],
        'body.rotation': jitter(5.0, 0.08, 5.0, 7, grow=True),
        'head.rotation': [(0, [-6, 0, 0], C), (3.0, [6, 0, 0], C), (5.0, [12, 0, 0], C)],
        'tail_l.rotation': jitter(5.0, 0.08, 10.0, 8, base=(0, 0, 6), grow=True),
        'tail_r.rotation': jitter(5.0, 0.08, 10.0, 9, base=(0, 0, -6), grow=True),
    }),
}


def main():
    data = {}
    for name, (length, loop, chans) in KEYS.items():
        bones = {}
        for key, ks in chans.items():
            bone, ch = key.split('.')
            n = int(round(length * 30))
            pts = [[round(i / 30, 4)] + [round(v, 3) for v in sample(ks, i / 30)] for i in range(n + 1)]
            bones.setdefault(bone, {})['rot' if ch == 'rotation' else 'pos'] = pts
        data[name] = {'length': length, 'loop': loop, 'bones': bones}
    json.dump(data, open(OUT, 'w'), separators=(',', ':'))
    print('wrote', OUT)


if __name__ == '__main__':
    main()
