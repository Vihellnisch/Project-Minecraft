"""Dullahan's animations, sampled to assets/projectminecraft/animations/dullahan.json for DreamingMesh (the same format and
sampling as tools/onesin_anims.py). Groups (tools/gen_dullahan.py): body, tail, leg_fl/fr/hl/hr (shoulder/hip) and their shins.
Sense: +x tips a part's top backward: for a leg, its hoof forward; for the body, its front (the stump) up.
Knees bend the natural way: every shin folds its hoof back and up (-x): the front knee and the hind hock (user, 2026-11-29).

  idle     3 s loop    standing, breathing, a hoof shifting, the tail swaying, the stump twitching
  walk     1.1 s loop  the four-beat walk (LH, LF, RH, RF)
  gallop   0.6 s loop  the transverse gallop: LH, RH, LF, RF a beat apart, then a suspension, legs gathered
  charge   0.46 s loop a faster, longer gallop, leaning in
  rear     1.6 s       rears up on its hind legs, the front hooves pawing, then crashes down
  summon   1.4 s       rises up out of the ground (the renderer hides what is below)
Run: python tools/dullahan_anims.py"""
import json
import math
import os

from onesin_anims import sample, C, L

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'animations', 'dullahan.json')
LEGS = ('fl', 'fr', 'hl', 'hr')


def cyc(length, fn, step=0.025):
    n = int(round(length / step))
    return [(round(k * step, 4), fn((k * step / length) % 1.0 if k < n else 0.0), L) for k in range(n + 1)]


def still(length, v=(0, 0, 0)):
    return [(0, list(v), C), (length, list(v), C)]


def smooth(u):
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def limb(q, duty, fwd, back, lift, front):
    """One leg at stride phase q (0 = its hoof touches down): (thigh, shin) degrees.
    Stance (q < duty): the hoof planted, the leg sweeping from forward (+fwd) to back (-back), the hock giving a little under
    the weight. Swing: the hoof lifts, the knee or hock folds (hoof back and up, peaking early in the swing), the leg swings
    forward again and straightens just before it lands."""
    if q < duty:
        u = q / duty
        thigh = fwd + (-back - fwd) * u
        shin = 0.0 if front else -10 * math.sin(math.pi * u)
    else:
        u = (q - duty) / (1 - duty)
        thigh = -back + (fwd + back) * smooth(u * 1.15)
        fold = math.sin(math.pi * min(1.0, u / 0.85)) ** 0.8
        shin = -lift * fold
    return thigh, shin


def gait(length, touch, duty, fwd, back, lift, body_pitch, bob, lean=0.0, peak=0.86, step=0.02):
    """A looping gait. touch: each leg's touchdown (stride phase 0..1); fwd/back/lift: (front, hind) pairs.
    Body: pitches nose-up while the hinds push and nose-down as the fronts land; rises most in the suspension (at peak)."""
    ch = {}
    for leg in LEGS:
        front = leg[0] == 'f'
        k = 0 if front else 1
        th = cyc(length, lambda p, leg=leg, k=k, front=front: [limb((p - touch[leg]) % 1.0, duty, fwd[k], back[k], lift[k], front)[0], 0, 0], step)
        sh = cyc(length, lambda p, leg=leg, k=k, front=front: [limb((p - touch[leg]) % 1.0, duty, fwd[k], back[k], lift[k], front)[1], 0, 0], step)
        ch[f'leg_{leg}.rotation'] = th
        ch[f'shin_{leg}.rotation'] = sh
    ch['body.rotation'] = cyc(length, lambda p: [lean + body_pitch * math.sin(2 * math.pi * (p - 0.05)), 0,
                                                1.5 * math.sin(2 * math.pi * p)], step)
    ch['body.position'] = cyc(length, lambda p: [0, bob * (0.5 + 0.5 * math.cos(2 * math.pi * (p - peak))) - bob * 0.3, 0], step)
    ch['tail.rotation'] = cyc(length, lambda p: [-25 - 12 * math.sin(2 * math.pi * (p - 0.3)), 6 * math.sin(4 * math.pi * p), 0], step)
    return ch


def idle():
    n = 3.0
    ch = {
        'body.position': cyc(n, lambda p: [0, 0.35 * math.sin(2 * math.pi * p), 0]),
        'body.rotation': cyc(n, lambda p: [0.8 * math.sin(2 * math.pi * p), 0, 0.5 * math.sin(2 * math.pi * p + 1)]),
        'tail.rotation': cyc(n, lambda p: [-8 + 4 * math.sin(2 * math.pi * p), 10 * math.sin(2 * math.pi * p * 2), 0]),
        # the front right hoof lifts and stamps once
        'leg_fr.rotation': [(0, [0, 0, 0], C), (1.2, [0, 0, 0], C), (1.5, [16, 0, 0], C), (1.75, [4, 0, 0], C), (1.9, [0, 0, 0], C), (n, [0, 0, 0], C)],
        'shin_fr.rotation': [(0, [0, 0, 0], C), (1.2, [0, 0, 0], C), (1.5, [-38, 0, 0], C), (1.75, [-6, 0, 0], C), (1.9, [0, 0, 0], C), (n, [0, 0, 0], C)],
    }
    return n, True, ch


def walk():
    """The four-beat walk: left hind, left front, right hind, right front, evenly spaced; three hooves down most of the time."""
    n = 1.1
    return n, True, gait(n, {'hl': 0.0, 'fl': 0.25, 'hr': 0.5, 'fr': 0.75}, 0.62, (18, 14), (14, 16), (48, 38), 1.0, 0.5, peak=0.25)


def gallop():
    """The transverse gallop (right lead): left hind, right hind, left front, right front land in turn, a beat apart, then all
    four are off the ground (gathered under the belly) until the left hind lands again."""
    n = 0.6
    return n, True, gait(n, {'hl': 0.0, 'hr': 0.12, 'fl': 0.30, 'fr': 0.42}, 0.32, (38, 28), (30, 34), (88, 72), 6.0, 2.2)


def charge():
    """The same gallop, faster and stretched out, leaning in."""
    n = 0.46
    return n, True, gait(n, {'hl': 0.0, 'hr': 0.11, 'fl': 0.29, 'fr': 0.40}, 0.28, (44, 32), (34, 38), (95, 80), 7.0, 2.6, lean=-7)


def rear():
    n = 1.6
    up = 52
    ch = {
        # the front lifts round the hips: pitch up, the body pushed back and up so the hind hooves stay put
        'body.rotation': [(0, [0, 0, 0], C), (0.35, [up, 0, 0], C), (0.95, [up + 4, 0, 0], C), (1.3, [-6, 0, 0], C), (1.45, [2, 0, 0], C), (n, [0, 0, 0], C)],
        'body.position': [(0, [0, 0, 0], C), (0.35, [0, 7.5, 9.5], C), (0.95, [0, 8.0, 10], C), (1.3, [0, -1.0, 0], C), (1.45, [0, 0.3, 0], C), (n, [0, 0, 0], C)],
        'tail.rotation': [(0, [0, 0, 0], C), (0.35, [-50, 0, 0], C), (0.95, [-55, 10, 0], C), (1.3, [10, 0, 0], C), (n, [0, 0, 0], C)],
    }
    for leg in ('hl', 'hr'):
        ch[f'leg_{leg}.rotation'] = [(0, [0, 0, 0], C), (0.35, [-up + 8, 0, 0], C), (0.95, [-up + 6, 0, 0], C), (1.3, [8, 0, 0], C), (n, [0, 0, 0], C)]
        ch[f'shin_{leg}.rotation'] = [(0, [0, 0, 0], C), (0.35, [-10, 0, 0], C), (0.95, [-12, 0, 0], C), (1.3, [0, 0, 0], C), (n, [0, 0, 0], C)]
    for leg, off in (('fl', 0.0), ('fr', 0.12)):
        ks, ss = [(0, [0, 0, 0], C)], [(0, [0, 0, 0], C)]
        for k, t in enumerate((0.35, 0.55, 0.75, 0.95)):
            t2 = t + off
            ks.append((t2, [40 if k % 2 == 0 else 10, 0, 0], C))
            ss.append((t2, [-75 if k % 2 == 0 else -25, 0, 0], C))
        ks += [(1.3, [-10, 0, 0], C), (n, [0, 0, 0], C)]
        ss += [(1.3, [-10, 0, 0], C), (n, [0, 0, 0], C)]
        ch[f'leg_{leg}.rotation'] = ks
        ch[f'shin_{leg}.rotation'] = ss
    return n, False, ch


def summon():
    n = 1.4
    ch = {
        'body.position': [(0, [0, -46, 0], C), (0.9, [0, 1.5, 0], C), (1.1, [0, 0, 0], C), (n, [0, 0, 0], C)],
        'body.rotation': [(0, [30, 0, 0], C), (0.9, [10, 0, 0], C), (1.15, [-4, 0, 0], C), (n, [0, 0, 0], C)],
    }
    for leg in LEGS:
        f = leg[0] == 'f'
        ch[f'leg_{leg}.rotation'] = [(0, [25 if f else -25, 0, 0], C), (0.9, [10 if f else -5, 0, 0], C), (1.15, [0, 0, 0], C), (n, [0, 0, 0], C)]
        ch[f'shin_{leg}.rotation'] = [(0, [-50 if f else -40, 0, 0], C), (0.9, [-20 if f else -10, 0, 0], C), (1.15, [0, 0, 0], C), (n, [0, 0, 0], C)]
    return n, False, ch


ANIMS = {'idle': idle, 'walk': walk, 'gallop': gallop, 'charge': charge, 'rear': rear, 'summon': summon}


def main():
    data = {}
    for name, fn in ANIMS.items():
        length, loop, chans = fn()
        bones = {}
        for key, ks in chans.items():
            bone, ch = key.split('.')
            n = int(round(length * 30))
            pts = [[round(i / 30, 4)] + [round(v, 3) for v in sample(ks, i / 30)] for i in range(n + 1)]
            bones.setdefault(bone, {})['rot' if ch == 'rotation' else 'pos'] = pts
        data[name] = {'length': length, 'loop': loop, 'bones': bones}
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    json.dump(data, open(OUT, 'w'), separators=(',', ':'))
    print('wrote', OUT, list(data))


if __name__ == '__main__':
    main()
