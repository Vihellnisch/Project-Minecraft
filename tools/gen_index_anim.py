"""How the Index stands and walks: clips as keys for client/pinky/AdeptAnim, solved by adept_pose.py the Proxies' attacks said in index_moves.py.

  python -E tools/gen_index_anim.py                                    writes models/entity/<name>_anim.json for every figure
  python -E tools/gen_index_anim.py --sheet yan walk out.png [yaw] [span]     a contact sheet of one clip's keys

Clips (ticks): idle (loops if it has more than one key), walk and run (one stride, 0 to 1), and everyone's moves: the Proxies' in
index_moves.py, Yan's, his claws' and Moirai's in yan_moves.py.
"""
import json
import math
import os
import sys
from types import SimpleNamespace
import numpy as np
import gen_adept_anim as ad
import gen_index_followers as fo
import gen_yan as gy
import gen_yan_distorted as gd
import gen_you_adept as ya
import index_moves as mv
import yan_moves as yn
from adept_pose import R, Rig, key, quat, solve
from gen_adept_anim import A, step, wave
from gen_you_adept import Rx, Ry, Rz

PARTS = {'yan': lambda: gy.parts(False), 'yan_battle': lambda: gy.parts(True), 'index_id': gy.worn, **gd.FIGURES, **{n: (lambda n=n: fo.parts(n)) for n in fo.FIGURES}}
POSE = {'yan': lambda: gy.pose(False), 'yan_battle': lambda: gy.pose(True), 'index_id': lambda: gy.pose(True), **{n: (lambda n=n: fo.pose(n)) for n in fo.FIGURES}}
WEAPON = {'yan': 'greatsword', 'yan_battle': 'greatsword', 'index_id': 'greatsword', 'hubert': 'scythe', 'moirai': None}
UPR = {'yan': (.35, .9, 0), 'yan_battle': (.35, .9, 0), 'index_id': (.35, .9, 0), 'hubert': (-.5, .7, -.4)}
# the weapon as they walk: fist, tip, edge
CARRY = {'yan': ((-7.4, 10.4, 2.0), (-.42, .30, .86)), 'yan_battle': ((-7.4, 10.4, 2.0), (-.42, .30, .86)), 'index_id': ((-7.4, 10.4, 2.0), (-.42, .30, .86)), 'esther': ((-7.6, 10.2, -1.4), (-.42, .22, -.88)),
         'hubert': ((-6.4, 8.4, -4.2), (-.45, -.62, -.64)), 'moirai': ((-6.6, 10.8, -.6), (0, 1, 0))}


def raw(rot, **k):
    return dict(root=k.get('root', np.eye(3)), pos=np.array(k.get('pos', (0, 0, 0)), float), piv={}, rot=rot, move={}, show={})


def human(n):
    g = Rig(n, None, 'right', WEAPON.get(n, 'sword'), 4.1, 1.1, None, 1.0, (6.0, 4.6), 'foot', 1.4)
    at, tip = CARRY.get(n, ((-7.4, 9.8, -2.0), (-.42, .36, -.83)))
    edge = UPR.get(n, (0, .6, .7))
    heavy = n.startswith('yan') or n == 'index_id'

    def go(stride, lift, lean, tw, bob):
        def one(a):
            c = math.cos(a)
            w = (at[0], at[1] + .3 * math.sin(2 * a), at[2] - (.8 if WEAPON.get(n, 1) else -2.6) * c * stride / 4)
            return solve(g, pos=(0, .5 + bob * (1 - 2 * abs(math.sin(a))), 0), lean=lean, twist=-tw * c + (-8 if heavy else 0), look=(0, lean * .4), w=(w, tip, edge),
                         v=(5.9, 10.4, -.8 + 2.6 * c * stride / 4), rf=step(a, stride, lift, sx=-1, toe=8), lf=step(a + math.pi, stride, lift, toe=8))
        return one
    clips = {'idle': [(0, raw(POSE[n]()))], 'walk': wave(8, go(4.0, 1.6, 4, 4, .3)), 'run': wave(8, go(6.6, 3.0, 20, 7, .5))}
    if n.startswith('proselyte'):
        # one stroke, down across from over the right shoulder (it lands at tick 7: index/Proselyte.LANDS)
        def cut(fist, tip, edge, lean, twist, z, v, rf, lf):
            return solve(g, pos=(0, .5, z), lean=lean, twist=twist, look=(0, lean * .4), w=(fist, tip, edge), v=v, rf=rf, lf=lf)
        rf, lf = (-3.0, 0, 3.4, 22), (2.6, 0, -3.2, -6)
        clips['strike'] = [(0, raw(POSE[n]())), (4, cut((-7.0, -2.6, .6), (.15, -.72, .68), (0, -.68, -.73), -6, 26, .4, (4.6, 8.4, -4.6), rf, lf)),
                           (5.6, cut((-5.2, .2, -7.4), (.1, -.55, -.83), (0, .83, -.55), 8, 4, -.9, (5.4, 9.4, -2.6), rf, (2.6, 0, -4.4, -6))),
                           (7, cut((-.6, 8.0, -8.6), (.42, .42, -.80), (.2, .8, .5), 15, -24, -1.5, (6.4, 10.2, 1.4), rf, (2.6, 0, -5.0, -6))),
                           (9.5, cut((1.4, 10.4, -7.0), (.66, .48, -.58), (.3, .7, .6), 16, -30, -1.5, (6.6, 10.4, 1.8), rf, (2.6, 0, -5.0, -6))), (14, raw(POSE[n]()))]
        clips['bow'] = mv.bow(mv.fighter(g, None), raw(POSE[n]()), (-7.0, 10.6, -.6), (-.42, .36, -.83), edge)
    if n in ('esther', 'hubert'):
        clips.update({'esther': mv.esther, 'hubert': mv.hubert}[n](g, raw(POSE[n]())))
    if n == 'yan':
        clips.update(yn.human(mv.fighter(g, None), raw(POSE[n]())))
    if n == 'index_id':
        clips.update(yn.worn(mv.fighter(g, None), raw(POSE[n]())))
    if n == 'moirai':
        clips.update(yn.moirai(mv.fighter(g, None), raw(POSE[n]())))
    return clips


def base(n):
    """Each part's turn as built."""
    _, ls = PARTS[n]()
    return {q['name']: Rz(q['rot'][2]) @ Ry(q['rot'][1]) @ Rx(q['rot'][0]) for q in ls}


def turned(b, d):
    return {n: b[n] @ Rz(R(z)) @ Ry(R(y)) @ Rx(R(x)) for n, (x, y, z) in d.items()}


def loop(n, T, fn):
    return [(T * i / n, fn(2 * math.pi * i / n)) for i in range(n + 1)]


def gloria():
    b = base('gloria')

    def arms(a, amp, spread=0.0):
        d = {}
        for s, sx in (('r', -1), ('l', 1)):
            for i in range(3):
                p = a + i * 1.9 + (sx > 0) * 1.1
                d[f'arm_{s}{i}'] = (amp * math.sin(p), amp * .8 * math.cos(p) + sx * spread, 0)
                d[f'arm_{s}{i}_b'] = (amp * 1.3 * math.sin(p + 1), 0, 0)
                d[f'arm_{s}{i}_h'] = (amp * 1.6 * math.sin(p + 2), 0, 0)
        return d
    idle = lambda a: raw(turned(b, {**arms(a, 5), 'neck': (3 * math.sin(a), 9 * math.sin(a + 1), 0), 'eye': (0, 7 * math.sin(a), 0)}), pos=(0, .25 * math.sin(a), 0))
    walk = lambda a: raw(turned(b, {**arms(a, 11), 'neck': (-4 + 2 * math.sin(2 * a), 0, 0)}), root=Rx(R(4)) @ Rz(R(2.2 * math.cos(a))), pos=(0, -.4 * abs(math.sin(a)), 0))
    return {**mv.gloria(b, raw, turned, idle), 'idle': loop(12, 90, idle), 'walk': wave(8, walk), 'run': wave(8, lambda a: raw(turned(b, {**arms(a, 18, 8), 'neck': (-10, 0, 0)}), root=Rx(R(12)) @ Rz(R(3 * math.cos(a))), pos=(0, -.8 * abs(math.sin(a)), 0)))}


def distorted():
    return yn.distorted(base('yan_distorted'), raw, turned, loop, wave)


def hand(n):
    return yn.hand(base(n), 1 if n.endswith('_r') else -1, raw, turned, loop)


# ------------------------------------------------------------------------------------------------ what a blade sweeps
HOME = {'right_arm': (-5, 2, 0), 'left_arm': (5, 2, 0), 'right_leg': (-1.9, 12, 0), 'left_leg': (1.9, 12, 0)}
STEP = .25


def blade(n):
    """The part, and on it the inner and outer end of what cuts."""
    if n == 'hubert':
        p = fo.local([(1290, 200), (1415, 110)], (1085, 395), -50, 17.0)
        return 'scythe', [(0, q[1], -3.4 - q[0]) for q in p]
    if n == 'index_id':
        return 'greatsword', [(0, 0, -12.0), (0, 0, -35.2)]
    return 'sword', [(0, 0, -13.0), (0, 0, -32.2)] if n == 'esther' else [(0, 0, -10.0), (0, 0, -25.4)]


def slerp(A, B, f):
    a, b = np.array(quat(A)), np.array(quat(B))
    d = float(a @ b)
    if d < 0:
        b, d = -b, -d
    th = math.acos(min(1, d))
    q = a * (1 - f) + b * f if th < 1e-4 else (a * math.sin((1 - f) * th) + b * math.sin(f * th)) / math.sin(th)
    x, y, z, w = q / np.linalg.norm(q)
    return np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - w * z), 2 * (x * z + w * y)], [2 * (x * y + w * z), 1 - 2 * (x * x + z * z), 2 * (y * z - w * x)],
                     [2 * (x * z - w * y), 2 * (y * z + w * x), 1 - 2 * (x * x + y * y)]])


def mixed(keys, t):
    """The pose at t, as AdeptAnim.at has it."""
    i = next((j for j in range(1, len(keys)) if t < keys[j][0]), None)
    if t <= keys[0][0] or i is None:
        return keys[0][1] if t <= keys[0][0] else keys[-1][1]
    (ta, a), (tb, b) = keys[i - 1], keys[i]
    f = (t - ta) / (tb - ta)
    mx = lambda k, dv: {n: np.array(a[k].get(n, dv(n)), float) * (1 - f) + np.array(b[k].get(n, dv(n)), float) * f for n in {*a[k], *b[k]}}
    return dict(root=slerp(a['root'], b['root'], f), pos=a['pos'] * (1 - f) + b['pos'] * f, piv=mx('piv', lambda n: HOME.get(n, (0, 0, 0))), move=mx('move', lambda n: (0, 0, 0)),
                rot={n: slerp(a['rot'][n], b['rot'][n], f) if n in a['rot'] and n in b['rot'] else a['rot'].get(n, b['rot'].get(n)) for n in {*a['rot'], *b['rot']}})


def trail(n, ps, keys):
    """Every STEP ticks: the inner and outer end of the blade (of each of Gloria's six chains), in the figure's space with its own turn and place in it."""
    by = {q['name']: q for q in ps}

    def put(p, part, v):
        v = np.array(v, float)
        while part in by:
            q = by[part]
            r = p['rot'].get(part)
            if r is None:
                r = Rz(q['rot'][2]) @ Ry(q['rot'][1]) @ Rx(q['rot'][0])
            v = r @ v + np.array(q['pivot'], float) + (0 if part.startswith('arm_') else p['move'].get(part, 0))
            part = q['parent']
        v = p['rot'].get(part, np.eye(3)) @ v + np.array(p['piv'].get(part, HOME.get(part, (0, 0, 0))), float)
        return v
    out = []
    for i in range(int(keys[-1][0] / STEP) + 1):
        p = mixed(keys, i * STEP)
        if n == 'gloria':
            pts = []
            for a in (f'{s}{j}' for s in 'rl' for j in range(3)):
                h = put(p, f'arm_{a}_h', (0, 1.5, 0))
                c, m = p['move'].get(f'chain_{a}', np.zeros(3)), p['move'].get(f'bend_{a}', np.zeros(3))
                pts += [h + 2 * .7 * .3 * m + .49 * c, h + c]
        else:
            part, at = blade(n)
            pts = [put(p, part, v) for v in at]
        W = np.array((0, 12.0, 0))
        out.append([round(float(c), 1) for v in pts for c in p['root'] @ (v - W) + W + p['pos']])
    return out


CLIPS = {**{n: (lambda n=n: human(n)) for n in ('yan', 'yan_battle', 'index_id', *(f for f in fo.FIGURES if f != 'gloria'))}, 'gloria': gloria, 'yan_distorted': distorted,
         'yan_hand_r': lambda: hand('yan_hand_r'), 'yan_hand_l': lambda: hand('yan_hand_l')}


def spec_of(n):
    clips = CLIPS[n]()
    _, ps = PARTS[n]()
    sway = {q: [round(float(x), 2) for x in amp] + [round(float(ph), 3)] for q, (amp, ph) in ya.SWAY.items()}
    return {'hidden': [], 'sway': sway, 'clips': {c: [{'t': round(float(t), 4), **key(p)} for t, p in ks] for c, ks in clips.items()},
            'trail': {c: trail(n, ps, ks) for c, ks in clips.items() if c not in ('walk', 'run', 'bow', 'down', 'distort', 'back')} if n in ('esther', 'hubert', 'gloria', 'index_id') or n.startswith('proselyte') else {}}


if __name__ == '__main__':
    if '--sheet' in sys.argv:
        a = sys.argv[sys.argv.index('--sheet') + 1:]
        skins = {'yan': lambda: gy.skin(False), 'yan_battle': lambda: gy.skin(True), 'index_id': lambda: gy.skin(True), **{f: (lambda f=f: fo.skin(f)) for f in fo.FIGURES if f != 'gloria'}}
        ad.RIGS[a[0]] = SimpleNamespace(mod=SimpleNamespace(parts=PARTS[a[0]], skin=skins.get(a[0], gd.skin)))
        ad.HIDDEN[a[0]], ad.CLIPS[a[0]] = [], CLIPS[a[0]]
        ad.sheet(a[0], a[1], a[2], *(float(v) for v in a[3:5]), only=[float(v) for v in a[5].split(',')] if len(a) > 5 else None)
    else:
        only = next((x[7:].split(',') for x in sys.argv if x.startswith('--only=')), CLIPS)
        for n in only:
            f = os.path.join(A, n + '_anim.json')
            json.dump(spec_of(n), open(f, 'w'), separators=(',', ':'))
            print(n, os.path.getsize(f) // 1024, 'KB')
