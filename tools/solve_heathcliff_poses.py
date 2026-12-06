"""Heathcliff's bat poses, after his Limbus sprites (_ref/wildhunt/base_attacks.jpg): for each pose, where each hand must be
(Java model space: y down, front -z, his right -x) and where the bat points; solves each arm's shoulder (x, y, z) and elbow
(about x, bending forward only) so the hand lands there, with the same kinematics as BentArms (shoulder pivot, elbow 6 units
down, hand 12 down). Prints Java for HeathcliffRenderer.
Run: python tools/solve_heathcliff_poses.py"""
import math

import numpy as np

RNG = np.random.default_rng(7)


def Rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def Ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def Rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def hand(params, left, body_yaw):
    x, y, z, el = params
    side = 1 if left else -1
    pivot = Ry(body_yaw) @ np.array([5.0 * side, 2.0, 0.0])
    R = Rz(z) @ Ry(y + body_yaw) @ Rx(x)
    e = np.array([1.0 * side, 4.0, 0.0])
    h = np.array([1.0 * side, 10.0, 0.0])
    return pivot + R @ (e + Rx(el) @ (h - e)), R @ Rx(el)


def solve(target, left, body_yaw=0.0, prefer=(None, 0, 0, None), natural=False, start=None, keep=0.0):
    """keep > 0 with start: stay close to start (the previous sample), so a dense run of solves moves smoothly."""
    target = np.array(target, float)
    best, bc = None, 1e9

    def cost(p):
        # natural limits: the shoulder swings from overhead-back to a little behind, turns and spreads a little; the elbow
        # only bends forward
        if not (-2.8 <= p[3] <= 0.05 and -3.3 <= p[0] <= 1.2 and -1.3 <= p[1] <= 1.3 and -1.6 <= p[2] <= 1.6):
            return 1e6
        if natural and not (-2.0 <= p[3] <= -0.08 and -2.9 <= p[0] <= 0.5 and -1.1 <= p[1] <= 1.1 and -0.35 <= p[2] <= 1.3):
            return 1e6
        d = hand(p, left, body_yaw)[0] - target
        c = float(d @ d)
        c += prefer[4] * ((p[1] - prefer[1]) ** 2 + (p[2] - prefer[2]) ** 2) if len(prefer) > 4 else 0.04 * ((p[1] - prefer[1]) ** 2 + (p[2] - prefer[2]) ** 2)
        if natural:
            c += 0.15 * (p[3] + 0.7) ** 2 + 0.05 * (p[2] - 0.2) ** 2
        if prefer[0] is not None:
            c += 0.02 * (p[0] - prefer[0]) ** 2
        if prefer[3] is not None:
            c += 0.02 * (p[3] - prefer[3]) ** 2
        if start is not None and keep:
            c += keep * float((p - start) @ (p - start))
        return c
    for i in range(40):
        p = np.array([RNG.uniform(-3.2, 1.0), RNG.uniform(-1.2, 1.2), RNG.uniform(-1.5, 1.5), RNG.uniform(-2.6, 0)])
        if i == 0 and start is not None:
            p = np.array(start, float)
        if cost(p) >= 1e6:
            continue
        c = cost(p)
        step = 0.4
        while step > 1e-4:
            improved = False
            for i in range(4):
                for sgn in (1, -1):
                    q = p.copy()
                    q[i] += sgn * step
                    cq = cost(q)
                    if cq < c:
                        p, c, improved = q, cq, True
            if not improved:
                step *= 0.5
        if c < bc:
            best, bc = p, c
    err = float(np.linalg.norm(hand(best, left, body_yaw)[0] - target))
    return best, err


def unit(v):
    v = np.array(v, float)
    return v / np.linalg.norm(v)


# poses: name -> (body yaw, right hand target or None (fixed right arm), right arm fixed (x y z elbow) or None,
#                 left arm (x y z elbow, set by hand: a counterbalance), bat: direction, or ('through', point) from the hand)
POSES = {
    # idle: the bat resting on his right shoulder as the Wild Hunt carries his sword: hand in front at chest height, elbow
    # bent, the bat's flat on the shoulder running up and back (the left arm hangs, swinging as he walks)
    'IDLE': (0.0, None, (-0.55, 0.05, 0.12, -1.55), (0.0, 0.0, -0.05, -0.15), ('through', (-7.8, -1.2, 0.9))),
    # ready: bat up and back over his right shoulder, fist in front of it (one-handed), the left hand forward for balance
    'READY': (-0.25, (-6.8, 4.6, -7.4), None, (-0.45, 0.25, -0.12, -0.7), unit((0.04, -0.78, 0.63))),
    # the swing: wound up back over the shoulder, round level at his right side, the hit in front, the follow-through across
    # to his left, then up and back to the stance; the left arm counter-swinging
    # (the wind-up is set by hand: elbow out to the right at shoulder height, forearm up, hand by his ear, so it's in the same
    # family of arm angles as the ready and the sweep; solving it put the arm straight overhead with a twist, and every blend
    # into or out of that flipped the forearm across his face)
    'WIND': (-0.45, None, (-1.6, 1.4, 0.15, -1.6), (-0.8, 0.45, -0.18, -0.9), unit((0.13, -0.67, 0.73))),
    'SWEEP': (-0.25, (-9.8, 6.4, -4.6), None, (-0.5, 0.3, -0.2, -0.7), unit((-0.9, 0.08, 0.42))),
    'HIT': (0.2, (-3.0, 6.4, -8.4), None, (0.2, 0.0, -0.15, -0.4), unit((-0.25, 0.1, -0.96))),
    'FOLLOW': (0.6, (0.0, 4.8, -5.2), None, (0.55, -0.1, -0.2, -0.35), unit((0.88, 0.14, -0.45))),
    # the recovery goes back round his right side (not up across his face) on its way to the stance
    'RECOVER': (-0.1, (-8.8, 3.4, -5.2), None, (-0.3, 0.2, -0.15, -0.6), unit((-0.55, -0.6, 0.58))),
}


def main():
    out = []
    for name, (by, rt, rfix, left, bat) in POSES.items():
        if rfix is not None:
            r, er = np.array(rfix, float), 0.0
        else:
            r, er = solve(rt, False, by, natural=True)
        if isinstance(bat, tuple) and bat[0] == 'through':
            h, _ = hand(r, False, by)
            bat = unit(np.array(bat[1]) - h)
        l, el = np.array(left, float), 0.0
        out.append((name, by, r, l, bat, er, el))
        print(f'// {name}: right hand off by {er:.2f}, elbow {r[3]:.2f}')
    print('static final float[][] POSES = {  // body yaw, right x y z elbow, left x y z elbow, bat dir x y z')
    for name, by, r, l, bat, er, el in out:
        vals = [by, *r, *l, *bat]
        print('        {' + ', '.join(f'{v:.3f}f' for v in vals) + '},  // ' + name)
    print('};')
    rows = dense_swing(out)
    SWING_ROWS[:] = [(t, row) for t, row, er, jump in rows]
    print('static final float[][] SWING = {  // time, then as POSES')
    for t, row, er, jump in rows:
        print('        {' + ', '.join(f'{v:.3f}f' for v in [t, *row]) + f'}},  // hand off {er:.2f}, biggest step {jump:.2f}')
    print('};')
    preview(out)
    gifs(out)


def preview(out):
    """Each pose rendered (his skin, bent arms, the bat at his right hand along its direction), front, 3/4 and side."""
    import json, os, struct, sys
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import preview_humanoid as P
    from PIL import Image, ImageDraw
    A = P.A
    b = open(os.path.join(A, 'models', 'entity', 'heathcliff_bat.bin'), 'rb').read()
    tex = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'wildhunt_gear.png')).convert('RGBA'))
    o, n = 12, struct.unpack('>i', b[8:12])[0]
    bat = []
    for _ in range(n):
        ln = struct.unpack('>H', b[o:o + 2])[0]; o += 2 + ln + 28
        q = struct.unpack('>i', b[o:o + 4])[0]; o += 4
        arr = np.frombuffer(b[o:o + q * 80], dtype='>f4').reshape(q, 4, 5); o += q * 80
        for quad in arr:
            bat.append((quad[:, :3].astype(float), tex[int(quad[0, 4] * 64), int(quad[0, 3] * 64)]))
    shots = []
    for name, by, r, l, d, er, el in out:
        P.POSES[name] = {'right_arm': (r[0], r[1] + by, r[2]), 'right_arm_elbow': (r[3], 0, 0),
                         'left_arm': (l[0], l[1] + by, l[2]), 'left_arm_elbow': (l[3], 0, 0), 'body': (0, by, 0),
                         '_pivots': by}
        quads = build_posed('heathcliff', name, by)
        # the bat: its +y along d, its grip at the right hand
        h, _ = hand(r, False, by)
        y = d
        x = np.cross(np.array([0, 0, -1.0]), y)
        x = x / (np.linalg.norm(x) + 1e-9) if np.linalg.norm(x) > 1e-6 else np.array([1.0, 0, 0])
        z = np.cross(x, y)
        R = np.stack([x, y, z], 1)
        quads += [([R @ c + h for c in cs], col) for cs, col in bat]
        for yaw in (0, 40, 90):
            shots.append((name, P.render(quads, yaw, 6, size=360, scale=10.5, center=(0, 9, 0)).crop((0, 0, 360, 470))))
    S = Image.new('RGB', (360 * 3 * 2, 470 * ((len(shots) + 5) // 6)), (60, 60, 70))
    dr = ImageDraw.Draw(S)
    for i, (name, im) in enumerate(shots):
        x0, y0 = (i % 6) * 360, (i // 6) * 470
        S.paste(im, (x0, y0))
        if i % 3 == 0:
            dr.text((x0 + 6, y0 + 4), name, fill=(240, 240, 240))
    S.save(os.path.join(P.OUT, 'heathcliff_poses.png'))
    print('preview run-tour/gifs/heathcliff_poses.png')


def build_posed(name, pose, body_yaw):
    """preview_humanoid's build with the arms bent (both) and the arms' pivots swung round with the body's yaw."""
    import os, sys
    import preview_humanoid as P
    from PIL import Image
    skin = np.asarray(Image.open(os.path.join(P.A, 'textures', 'entity', 'heathcliff', name + '.png')).convert('RGBA'))
    ptex = np.asarray(Image.open(os.path.join(P.A, 'textures', 'entity', 'heathcliff', name + '_parts.png')).convert('RGBA'))
    import json
    spec = json.load(open(os.path.join(P.A, 'models', 'entity', name + '_parts.json')))
    mats, quads = {}, []
    for pn, (piv, boxes) in P.PLAYER.items():
        piv = np.array(piv, float)
        rot = P.POSES[pose].get(pn, (0, 0, 0))
        if pn in ('right_arm', 'left_arm'):
            piv = Ry(body_yaw) @ piv
        m = P.M(piv, rot)
        mats[pn] = m
        bend = P.POSES[pose].get(pn + '_elbow')
        for uv, frm, size, inf in boxes:
            if bend is None:
                for cs, c in P.box_texels(uv, frm, size, inf, skin):
                    quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
                continue
            elbow = np.array([frm[0] + size[0] / 2, frm[1] + 6, 0.0])
            ml = m @ P.M(elbow, bend) @ P.M(-elbow, (0, 0, 0))
            for cs, c in P.arm_texels(uv, frm, size, inf, skin, False, overlap=0.5):
                quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
            for cs, c in P.arm_texels(uv, frm, size, inf, skin, True, overlap=0.5):
                quads.append(([(ml @ np.array([*p, 1]))[:3] for p in cs], c))
    for p in spec['parts']:
        m = mats[p['parent']] @ P.M(np.array(p['pivot'], float), p['rot'])
        mats[p['name']] = m
        for bx in p['boxes']:
            for cs, c in P.box_texels(bx['uv'], bx['from'], bx['size'], bx.get('inflate', 0.0), ptex):
                quads.append(([(m @ np.array([*q, 1]))[:3] for q in cs], c))
    return quads



# ------------------------------------------------------------------------------------------------- GIFs
SWING_KEYS = [(0, 'READY'), (0.25, 'WIND'), (0.38, 'SWEEP'), (0.5, 'HIT'), (0.68, 'FOLLOW'), (0.85, 'RECOVER'), (1, 'READY')]


def dense_swing(out, n=40):
    """The swing sampled densely: between keys the hand's target, the body's twist, the left arm and the bat's direction are
    eased (smoothstep), and each sample is solved from the one before it, so the arm takes the short way round and Java can
    blend the angles linearly between close samples (blending the keys' angles directly swept the forearm across his face)."""
    spec = {name: POSES[name] for name in POSES}
    solved = {name: (by, r, l, bat) for name, by, r, l, bat, er, el in out}
    times = [round(k / n, 4) for k in range(n + 1)]  # an even grid: a key squeezed in next to a sample made a snap
    rows, prev = [], solved['READY'][1]
    for t in times:
        for (t0, a), (t1, b) in zip(SWING_KEYS, SWING_KEYS[1:]):
            if t <= t1:
                k = (t - t0) / (t1 - t0)
                k = k * k * (3 - 2 * k)
                break
        by = spec[a][0] + (spec[b][0] - spec[a][0]) * k
        # the hand goes round the shoulder (its direction slerped, its reach lerped), not straight through it
        sa = Ry(spec[a][0]) @ np.array([-5.0, 2.0, 0.0])
        sb = Ry(spec[b][0]) @ np.array([-5.0, 2.0, 0.0])
        va = hand(solved[a][1], False, spec[a][0])[0] - sa
        vb = hand(solved[b][1], False, spec[b][0])[0] - sb
        la, lb = np.linalg.norm(va), np.linalg.norm(vb)
        ua, ub = va / la, vb / lb
        om = math.acos(max(-1.0, min(1.0, float(ua @ ub))))
        u = ua if om < 1e-4 else (math.sin((1 - k) * om) * ua + math.sin(k * om) * ub) / math.sin(om)
        target = Ry(by) @ np.array([-5.0, 2.0, 0.0]) + u * (la + (lb - la) * k)
        left = np.array(solved[a][2]) + (np.array(solved[b][2]) - np.array(solved[a][2])) * k
        bat = unit(np.array(solved[a][3]) * (1 - k) + np.array(solved[b][3]) * k)
        key = "READY" if t in (0, 1) else None  # only the ends are pinned; the chain runs through the other keys
        if key is not None:
            r, er = np.array(solved[key][1]), 0.0
        else:
            r, er = solve(target, False, by, natural=True, start=prev, keep=0.08)
        jump = float(np.abs(r - prev).max())
        prev = r
        rows.append((t, [by, *r, *left, *bat], er, jump))
    return rows


SWING_ROWS = []


def pose_at(table, t):
    """The swing at t (0..1), blended the way HeathcliffRenderer does (linear between the dense samples)."""
    for (t0, a), (t1, b) in zip(SWING_ROWS, SWING_ROWS[1:]):
        if t <= t1:
            k = (t - t0) / (t1 - t0)
            return [x + (y - x) * k for x, y in zip(a, b)]
    return SWING_ROWS[-1][1]


def frame(row, legs=0.0):
    """Quads for one pose row (body yaw, right x y z el, left x y z el, bat dir) with optional walking legs."""
    import os, sys
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import preview_humanoid as P
    by, rx, ry, rz, rel, lx, ly, lz, lel, dx, dy, dz = row
    P.POSES['_gif'] = {'right_arm': (rx, ry + by, rz), 'right_arm_elbow': (rel, 0, 0), 'left_arm': (lx, ly + by, lz),
                       'left_arm_elbow': (lel, 0, 0), 'body': (0, by, 0), 'right_leg': (legs, 0, 0), 'left_leg': (-legs, 0, 0)}
    quads = build_posed('heathcliff', '_gif', by)
    h, _ = hand((rx, ry, rz, rel), False, by)
    y = unit((dx, dy, dz))
    x = np.cross(np.array([0, 0, -1.0]), y)
    x = x / np.linalg.norm(x) if np.linalg.norm(x) > 1e-6 else np.array([1.0, 0, 0])
    R = np.stack([x, y, np.cross(x, y)], 1)
    return quads + [([R @ c + h for c in cs], col) for cs, col in BAT]


BAT = []


def gifs(out):
    import os, struct
    import preview_humanoid as P
    from PIL import Image, ImageDraw
    b = open(os.path.join(P.A, 'models', 'entity', 'heathcliff_bat.bin'), 'rb').read()
    tex = np.asarray(Image.open(os.path.join(P.A, 'textures', 'entity', 'wildhunt_gear.png')).convert('RGBA'))
    o, n = 12, struct.unpack('>i', b[8:12])[0]
    for _ in range(n):
        ln = struct.unpack('>H', b[o:o + 2])[0]; o += 2 + ln + 28
        q = struct.unpack('>i', b[o:o + 4])[0]; o += 4
        arr = np.frombuffer(b[o:o + q * 80], dtype='>f4').reshape(q, 4, 5); o += q * 80
        for quad in arr:
            BAT.append((quad[:, :3].astype(float), tex[int(quad[0, 4] * 64), int(quad[0, 3] * 64)]))
    table = {name: [by, *r, *l, *d] for name, by, r, l, d, er, el in out}
    views = ((0, 'front'), (40, 'three-quarter'), (90, 'side'))

    def panel(quads, label):
        S = Image.new('RGB', (3 * 330, 460), (60, 60, 70))
        dr = ImageDraw.Draw(S)
        for i, (yaw, name) in enumerate(views):
            S.paste(P.render(quads, yaw, 6, size=330, scale=9.6, center=(0, 9, 0)).crop((0, 0, 330, 440)), (330 * i, 20))
            dr.text((330 * i + 8, 4), name, fill=(220, 220, 220))
        dr.text((8, 444), label, fill=(240, 240, 120))
        return S
    # the swing: 0.5 s in game; 30 frames, played at real speed and 4x slower
    frames = [panel(frame(pose_at(table, k / 29)), f'swing  t = {k / 29:.2f}') for k in range(30)]
    hold = [panel(frame(table['READY']), 'ready')] * 6
    seq = hold + frames + hold
    seq[0].save(os.path.join(P.OUT, 'heathcliff_swing.gif'), save_all=True, append_images=seq[1:], duration=17, loop=0)
    seq[0].save(os.path.join(P.OUT, 'heathcliff_swing_slow.gif'), save_all=True, append_images=seq[1:], duration=70, loop=0)
    # walking with the bat across his shoulders
    walk = [panel(frame(table['IDLE'], legs=0.55 * math.sin(2 * math.pi * k / 20)), 'idle / walking') for k in range(20)]
    walk[0].save(os.path.join(P.OUT, 'heathcliff_walk.gif'), save_all=True, append_images=walk[1:], duration=50, loop=0)
    print('gifs: run-tour/gifs/heathcliff_swing.gif, heathcliff_swing_slow.gif, heathcliff_walk.gif')



if __name__ == '__main__':
    main()
