"""The Siltcurrent's animations (Blockbench-style keyframes, sampled to assets/projectminecraft/animations/siltcurrent.json for
DreamingMesh, as tools/mountain_anims.py). Groups: body (root), head (jaw on it), tail (flukes on it), fin_l, fin_r, tubes.
Sense: +x tips a part's top backward (the head's nose up, the tail's tip down), +y turns it left, +z rolls it to its left.
The jaw opens with negative x.

  idle       3 s loop   floating where there's no water, curled in a C (head down, tail under), breathing through its mouth
  swim       1.4 s loop swimming: the body undulating, the tail sweeping, the fins rowing
  submerged  2 s loop   under the ground: only its sail and tubes above it, cutting through
  surface    1.2 s      bursting up out of the ground, nose first
  dive       1.0 s      down into the ground
  headbutt   1.0 s      drawn back, then a lunge, head first
  pound      1.2 s      rising, then crashing down on its belly, mouth snapping
  press      1.2 s      rolling onto its side, pressing its tubes down
  sweep      1.2 s      a swing round, its tail lashing across
  charge     1.2 s loop Blind Obsession: mouth gaping wide, tail thrashing, head low
  crash      2.2 s      Crashing Siltcurrent: a leap high, then a dive into the ground (the sea floods in)
  stagger    2.0 s loop rolled on its side, mouth slack, twitching
  wriggle    1.4 s      thrashing, rolling side to side
  sink       2.5 s      it rolls over and sinks into the silt
  death      2.6 s      beaten: curling up, spinning, closing into its egg (the renderer shrinks it into the egg)
Run: python tools/silt_anims.py"""
import json
import math
import os

from onesin_anims import sample, C, L

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'animations', 'siltcurrent.json')


def cyc(length, fn, step=0.05):
    n = int(round(length / step))
    return [(round(k * step, 3), fn((k * step / length) % 1.0), L) for k in range(n + 1)]


def undulate(length, amp_head, amp_body, amp_tail, amp_fluke, lag=0.15, base=None):
    """Side-to-side swimming: each part swings a little later than the one before it."""
    b = base or {}
    s = lambda a, ph, off=(0, 0, 0): cyc(length, lambda p: [off[0], off[1] + a * math.sin(2 * math.pi * (p - ph)), off[2]])
    return {'head.rotation': s(amp_head, 0, b.get('head', (0, 0, 0))), 'body.rotation': s(amp_body, lag, b.get('body', (0, 0, 0))),
            'tail.rotation': s(amp_tail, lag * 2, b.get('tail', (0, 0, 0))), 'flukes.rotation': s(amp_fluke, lag * 3, b.get('flukes', (0, 0, 0)))}


def row(length, amp=14):
    return {'fin_l.rotation': cyc(length, lambda p: [0, 8 * math.sin(2 * math.pi * p), -amp * math.sin(2 * math.pi * p)]),
            'fin_r.rotation': cyc(length, lambda p: [0, -8 * math.sin(2 * math.pi * p), amp * math.sin(2 * math.pi * p)])}


def jaw(keys):
    return {'jaw.rotation': [(t, [v, 0, 0], C) for t, v in keys]}


KEYS = {
    'idle': (3.0, True, {
        'body.position': cyc(3.0, lambda p: [0, 22 + 1.6 * math.sin(2 * math.pi * p), 0]),
        'body.rotation': cyc(3.0, lambda p: [12 + 2 * math.sin(2 * math.pi * p), 0, 0]),
        'head.rotation': cyc(3.0, lambda p: [-28 + 3 * math.sin(2 * math.pi * p), 3 * math.sin(2 * math.pi * p * 2), 0]),
        'tail.rotation': cyc(3.0, lambda p: [38 + 4 * math.sin(2 * math.pi * (p - 0.2)), 6 * math.sin(2 * math.pi * p), 0]),
        'flukes.rotation': cyc(3.0, lambda p: [34 + 6 * math.sin(2 * math.pi * (p - 0.35)), 10 * math.sin(2 * math.pi * (p - 0.2)), 0]),
        **jaw([(0, 0), (1.2, -10), (2.0, -4), (3.0, 0)]),
        **row(3.0, 10),
    }),
    'swim': (1.4, True, {
        **undulate(1.4, 6, 4, 14, 24),
        'body.position': cyc(1.4, lambda p: [0, 4 + 1.0 * math.sin(4 * math.pi * p), 0]),
        **jaw([(0, -3), (0.7, -6), (1.4, -3)]),
        **row(1.4),
    }),
    'submerged': (2.0, True, {
        **undulate(2.0, 5, 3, 10, 16),
        'body.position': cyc(2.0, lambda p: [0, -27 + 0.8 * math.sin(2 * math.pi * p), 0]),
    }),
    'surface': (1.2, False, {
        'body.position': [(0, [0, -30, 4], C), (0.55, [0, 10, -4], C), (0.85, [0, 6, -2], C), (1.2, [0, 4, 0], C)],
        'body.rotation': [(0, [45, 0, 0], C), (0.55, [20, 0, 0], C), (1.2, [0, 0, 0], C)],
        'head.rotation': [(0, [10, 0, 0], C), (0.55, [-8, 0, 0], C), (1.2, [0, 0, 0], C)],
        'tail.rotation': [(0, [-20, 0, 0], C), (0.55, [25, 0, 0], C), (1.2, [0, 0, 0], C)],
        **jaw([(0, 0), (0.45, -30), (0.8, -6), (1.2, -3)]),
    }),
    'dive': (1.0, False, {
        'body.position': [(0, [0, 4, 0], C), (0.4, [0, 10, 2], C), (1.0, [0, -30, -6], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.4, [15, 0, 0], C), (1.0, [-50, 0, 0], C)],
        'tail.rotation': [(0, [0, 0, 0], C), (0.4, [-15, 0, 0], C), (1.0, [-30, 0, 0], C)],
    }),
    'headbutt': (1.0, False, {
        'body.position': [(0, [0, 4, 0], C), (0.4, [0, 6, 10], C), (0.55, [0, 3, -18], L), (0.7, [0, 3, -16], C), (1.0, [0, 4, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.4, [14, 0, 0], C), (0.55, [-12, 0, 0], L), (1.0, [0, 0, 0], C)],
        'head.rotation': [(0, [0, 0, 0], C), (0.4, [10, 0, 0], C), (0.55, [-10, 0, 0], L), (1.0, [0, 0, 0], C)],
        'tail.rotation': [(0, [0, 0, 0], C), (0.4, [-15, 0, 0], C), (0.55, [18, 0, 0], L), (1.0, [0, 0, 0], C)],
    }),
    'pound': (1.2, False, {
        'body.position': [(0, [0, 4, 0], C), (0.5, [0, 22, 2], C), (0.68, [0, -1, -2], L), (0.85, [0, 1, -2], C), (1.2, [0, 4, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.5, [-14, 0, 0], C), (0.68, [6, 0, 0], L), (1.2, [0, 0, 0], C)],
        'tail.rotation': [(0, [0, 0, 0], C), (0.5, [-25, 0, 0], C), (0.68, [20, 0, 0], L), (1.2, [0, 0, 0], C)],
        **jaw([(0, 0), (0.5, -32), (0.66, 0), (1.2, 0)]),
    }),
    'press': (1.2, False, {
        'body.position': [(0, [0, 4, 0], C), (0.45, [0, 10, 0], C), (0.65, [0, 2, 0], L), (0.9, [0, 2, 0], C), (1.2, [0, 4, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.45, [0, 0, -40], C), (0.65, [0, 0, 80], L), (0.9, [0, 0, 74], C), (1.2, [0, 0, 0], C)],
    }),
    'sweep': (1.2, False, {
        'body.rotation': [(0, [0, 0, 0], C), (0.4, [0, -40, 0], C), (0.65, [0, 60, 0], L), (1.2, [0, 0, 0], C)],
        'tail.rotation': [(0, [0, 0, 0], C), (0.45, [0, -30, 0], C), (0.7, [0, 55, 0], L), (1.2, [0, 0, 0], C)],
        'flukes.rotation': [(0, [0, 0, 0], C), (0.5, [0, -35, 0], C), (0.75, [0, 45, 0], L), (1.2, [0, 0, 0], C)],
        'body.position': [(0, [0, 4, 0], C), (1.2, [0, 4, 0], C)],
    }),
    'charge': (1.2, True, {
        **undulate(0.4, 3, 2, 22, 30),
        'body.position': cyc(1.2, lambda p: [0, 3, 0]),
        **jaw([(0, -40), (0.6, -44), (1.2, -40)]),
        **row(0.4, 20),
    }),
    'crash': (2.2, False, {
        'body.position': [(0, [0, 4, 0], C), (0.4, [0, 0, 4], C), (0.95, [0, 48, -6], C), (1.25, [0, 50, -10], C), (1.75, [0, -30, -22], C), (2.2, [0, -30, -22], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.4, [20, 0, 0], C), (0.95, [55, 0, 0], C), (1.25, [10, 0, 0], C), (1.75, [-70, 0, 0], C), (2.2, [-70, 0, 0], C)],
        'tail.rotation': [(0, [0, 0, 0], C), (0.95, [-30, 0, 0], C), (1.25, [10, 0, 0], C), (1.75, [-25, 0, 0], C), (2.2, [-25, 0, 0], C)],
        **jaw([(0, 0), (0.9, -36), (1.3, -10), (2.2, 0)]),
    }),
    'stagger': (2.0, True, {
        'body.position': cyc(2.0, lambda p: [0, -4, 0]),
        'body.rotation': cyc(2.0, lambda p: [0, 0, 84 + 3 * math.sin(2 * math.pi * p * 3)]),
        'tail.rotation': cyc(2.0, lambda p: [0, 8 * math.sin(2 * math.pi * p * 2), 0]),
        **jaw([(0, -24), (1.0, -28), (2.0, -24)]),
    }),
    'wriggle': (1.4, False, {
        'body.rotation': [(round(k * 0.1, 2), [0, (-1) ** k * 12, (-1) ** k * 34], L) for k in range(14)] + [(1.4, [0, 0, 0], C)],
        'tail.rotation': [(round(k * 0.1 + 0.05, 2), [0, (-1) ** k * -35, 0], L) for k in range(13)] + [(1.4, [0, 0, 0], C)],
        'body.position': [(0, [0, 4, 0], C), (1.4, [0, 4, 0], C)],
        **jaw([(0, 0), (0.3, -30), (1.1, -30), (1.4, 0)]),
    }),
    'sink': (2.5, False, {
        'body.position': [(0, [0, 4, 0], C), (0.8, [0, 2, 0], C), (2.5, [0, -34, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.8, [0, 0, 90], C), (2.5, [-30, 0, 120], C)],
        **jaw([(0, 0), (0.6, -30), (2.5, -30)]),
    }),
    'death': (2.6, False, {
        # beaten: it curls up tighter and tighter, spinning, head under and tail over, its fins folding in; the renderer shrinks it
        # into its egg as it closes (SiltcurrentRenderer), and the egg is what's left
        'body.position': [(0, [0, 4, 0], C), (0.6, [0, 14, 0], C), (2.3, [0, 10, 0], C), (2.6, [0, 10, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (0.6, [10, 40, 0], C), (1.4, [20, 200, 10], L), (2.3, [30, 420, 0], C), (2.6, [30, 430, 0], C)],
        'head.rotation': [(0, [0, 0, 0], C), (0.5, [-20, 0, 0], C), (1.6, [-85, 0, 0], C), (2.6, [-95, 0, 0], C)],
        'tail.rotation': [(0, [0, 0, 0], C), (0.5, [30, 0, 0], C), (1.6, [110, 0, 0], C), (2.6, [125, 0, 0], C)],
        'flukes.rotation': [(0, [0, 0, 0], C), (0.6, [30, 0, 0], C), (1.6, [70, 0, 0], C), (2.6, [80, 0, 0], C)],
        'fin_l.rotation': [(0, [0, 0, 0], C), (1.4, [0, -40, 50], C), (2.6, [0, -40, 50], C)],
        'fin_r.rotation': [(0, [0, 0, 0], C), (1.4, [0, 40, -50], C), (2.6, [0, 40, -50], C)],
        **jaw([(0, 0), (0.5, -36), (1.4, -10), (2.0, 0), (2.6, 0)]),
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
