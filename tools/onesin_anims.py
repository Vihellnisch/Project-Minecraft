"""One Sin's animations as Blockbench-style keyframes (timed from LobCorp's OneBad_CreatureCTRL clips). The same keys are put
into Blockbench (by MCP) for editing there; tools/bb_pull_onesin.py can read them back out of the .bbmodel into KEYS' format.
Sampled (catmull-rom, or linear) to assets/projectminecraft/animations/one_sin.json for DreamingMesh: [t, x, y, z] per channel.
Groups: body (cross, skull, crown; pivot at the skull's centre) and jaw (pivot at the hinge). rot in degrees, pos in pixels.
Our sense: +x tips the top backward (away from his face), so the jaw opens with -x (its front drops), +y turns him to his left, +z rolls him. Blockbench flips x on import,
so there y and z rotations (and x positions) show negated (bb_keys() does the flip).

  idle         3 s loop    a slow float and sway; two clicks of the teeth
  listening    2 s loop    while you work: leaning in a little, the jaw clicking slowly
  benediction  5.5 s       a Good result (SKULL_specialwork): rises, the jaw opens wide as the light swells, settles
  indifferent  2.5 s       a Bad result: turns away and goes still (holds the last frame)
Run: python tools/onesin_anims.py"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'animations', 'one_sin.json')

C, L = 'catmullrom', 'linear'
# anim -> (length, loop, {bone.channel: [(t, [x, y, z], interpolation)]})
KEYS = {
    'idle': (3.0, True, {
        'body.position': [(0, [0, 0, 0], C), (0.75, [0, 0.7, 0], C), (1.5, [0, 0, 0], C), (2.25, [0, -0.7, 0], C), (3.0, [0, 0, 0], C)],
        'body.rotation': [(0, [1.0, 0, 1.5], C), (0.75, [0, 1.2, 0], C), (1.5, [-1.0, 2.5, -1.5], C), (2.25, [0, 1.2, 0], C), (3.0, [1.0, 0, 1.5], C)],
        'jaw.rotation': [(0, [0, 0, 0], L), (1.0, [0, 0, 0], L), (1.1, [-10, 0, 0], L), (1.22, [0, 0, 0], L), (1.35, [-7, 0, 0], L),
                         (1.47, [0, 0, 0], L), (3.0, [0, 0, 0], L)],
    }),
    'listening': (2.0, True, {
        'body.position': [(0, [0, 0, -0.8], C), (0.5, [0, 0.4, -0.8], C), (1.0, [0, 0, -0.8], C), (1.5, [0, -0.4, -0.8], C), (2.0, [0, 0, -0.8], C)],
        'body.rotation': [(0, [-6, 0, 0.7], C), (1.0, [-5, 0, -0.7], C), (2.0, [-6, 0, 0.7], C)],
        'jaw.rotation': [(0, [0, 0, 0], L), (0.4, [0, 0, 0], L), (0.55, [-6, 0, 0], L), (0.75, [0, 0, 0], L), (1.4, [0, 0, 0], L),
                         (1.55, [-6, 0, 0], L), (1.75, [0, 0, 0], L), (2.0, [0, 0, 0], L)],
    }),
    'benediction': (5.5, False, {
        'body.position': [(0, [0, 0, 0], C), (1.4, [0, 4.5, 0], C), (2.8, [0, 5.0, 0], C), (4.2, [0, 4.5, 0], C), (5.5, [0, 0, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (1.4, [8, 0, 0], C), (4.2, [8, 0, 0], C), (5.5, [0, 0, 0], C)],
        'jaw.rotation': [(0, [0, 0, 0], C), (1.8, [0, 0, 0], C), (2.3, [-24, 0, 0], C), (3.6, [-24, 0, 0], C), (4.2, [0, 0, 0], C), (5.5, [0, 0, 0], C)],
    }),
    'indifferent': (2.5, False, {
        'body.position': [(0, [0, 0, 0], C), (1.6, [0, -0.8, 0], C), (2.5, [0, -0.8, 0], C)],
        'body.rotation': [(0, [0, 0, 0], C), (1.6, [3, 28, -2], C), (2.5, [3, 28, -2], C)],
    }),
}


def sample(keys, t):
    """Blockbench's sampling: catmull-rom through neighbours (endpoints repeated), or linear/step."""
    if t <= keys[0][0]:
        return list(keys[0][1])
    for i in range(len(keys) - 1):
        a, b = keys[i], keys[i + 1]
        if t <= b[0]:
            u = 0 if b[0] == a[0] else (t - a[0]) / (b[0] - a[0])
            if a[2] == 'step':
                return list(a[1])
            if a[2] == C or b[2] == C:
                p0 = keys[i - 1][1] if i > 0 else a[1]
                p3 = keys[i + 2][1] if i + 2 < len(keys) else b[1]
                p1, p2 = a[1], b[1]
                return [0.5 * ((2 * p1[k]) + (-p0[k] + p2[k]) * u + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * u * u
                               + (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * u ** 3) for k in range(3)]
            return [a[1][k] + (b[1][k] - a[1][k]) * u for k in range(3)]
    return list(keys[-1][1])


def bb_keys(channel, keys):
    """The same keys as Blockbench shows them (x mirrored on import)."""
    out = []
    for t, v, interp in keys:
        v = [v[0], -v[1], -v[2]] if channel.endswith('rotation') else [-v[0], v[1], v[2]]
        out.append({'time': t, 'values': [round(x, 3) for x in v], 'interpolation': interp})
    return out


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
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    json.dump(data, open(OUT, 'w'), separators=(',', ':'))
    print('wrote', OUT)


if __name__ == '__main__':
    main()
