"""Jia Qiu's boss moves as keyframes: one source for the game and the previews.

Writes src/main/java/com/slop/projectminecraft/client/pinky/JiaQiuAnim.java (keys on RicardoAnim's machinery, ids BASE + pose)
and, with --preview, posed previews of each move into run-tour/gifs/qiu_anim_<move>.gif plus a sheet of the key poses.

Poses follow his clips (limbus-archive 1137 S1-S11, _ref/jiaqiu/RESEARCH.md "Motion notes"). The staff is in his RIGHT fist;
channel "wr" is the staff's own pitch in his body's frame (0.7: resting, foot forward and down; pi/2: upright, head up;
pi: level, head forward), and the renderer turns the staff by wr less the arm's pitch.

    python -E tools/gen_qiu_anim.py [--preview] [--only=question]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
ROOT = os.path.join(HERE, '..')
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'projectminecraft')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'com', 'slop', 'projectminecraft', 'client', 'pinky', 'JiaQiuAnim.java')
OUT = os.path.join(ROOT, 'run-tour', 'gifs')
PI = math.pi

NAMES = ["rax", "ray", "raz", "lax", "lay", "laz", "rlx", "rlz", "llx", "llz", "hx", "hz", "lean", "twist", "yaw", "pitch", "ry", "rz",
         "wr", "rk", "lk"]
ZERO_KEYS = NAMES[:19]          # (RicardoAnim.ZERO leaves the knees alone)

# The moves' lengths and beats (JiaQiu's *_T and beat constants: keep in step)
T = dict(QUESTION=56, ANSWER=64, THUNDER=60, IMPROPRIETY=52, CUT_DOWN=56, ASK_AGAIN=76, RIPPLE=70, HEED=36, DELUGE=72, ANSWER_ME=96,
         FORM=124, ROARING=72, YIELD=100, ENTRANCE=30, STEP=14)
IDS = dict(QUESTION=1, ANSWER=2, THUNDER=3, IMPROPRIETY=4, CUT_DOWN=5, ASK_AGAIN=6, RIPPLE=7, HEED=8, DELUGE=9, ANSWER_ME=10, FORM=11,
           ROARING=12, YIELD=13, ENTRANCE=14, STEP=15)

# ----------------------------------------------------------------------------------------------- poses (full: on ZERO)
P = {}


def pose(name, doc, **kv):
    kv.setdefault('rk', 0)
    kv.setdefault('lk', 0)
    P[name] = (doc, kv)


pose('READY', 'Between moves: the staff slanted down in his right hand, foot ahead, the left hand loose at his side.',
     rax=-0.28, raz=0.12, wr=0.62, lax=0.08, laz=-0.12, rlx=-0.08, llx=0.1, lean=0.04, hx=0.04)
pose('Q_DRAW', 'Question, drawn: turned side-on, the staff level at his hip, head forward, the left hand out guiding it.',
     twist=0.55, rax=0.25, raz=0.15, wr=PI, lax=-1.15, lay=-0.35, laz=0.1, rlx=-0.5, llx=0.45, rlz=0.08, llz=-0.08, lean=0.18, hx=-0.05)
pose('Q_THRUST', 'Question, driven out: the arm straight ahead, the staff level, lunging, the left arm thrown back.',
     twist=-0.3, rax=-1.5, ray=0.15, raz=0.05, wr=PI, lax=0.65, laz=-0.45, rlx=-0.9, llx=0.8, lean=0.32, hx=-0.2)
pose('A_PALM', 'Answer: feet wide, the left palm out ahead, the staff raised upright high in the right.',
     rax=-2.7, raz=0.28, wr=PI / 2, lax=-1.5, laz=0.1, lay=0.2, rlx=-0.35, llx=0.35, rlz=0.22, llz=-0.22, lean=0.08, twist=0.15)
pose('A_SWEEP', 'Answer, the cut: swept down and across, leaning in after it.',
     rax=-0.55, raz=0.75, ray=-0.3, wr=2.7, lax=0.4, laz=-0.6, rlx=-0.7, llx=0.6, rlz=0.15, llz=-0.15, lean=0.38, twist=-0.65, hx=-0.1)
pose('CROUCH', 'Low and coiled, the staff trailing behind (before a dash).',
     lean=0.45, rlx=-0.75, llx=0.6, rk=0.5, lk=0.6, rax=0.55, raz=0.2, wr=0.15, lax=-0.7, laz=-0.2, hx=-0.25)
pose('BLUR', 'The dash: low and flat out, the staff trailing level behind.',
     lean=0.7, rlx=-1.0, llx=0.9, rax=0.85, raz=0.15, wr=0.05, lax=0.6, laz=-0.3, hx=-0.45)
pose('HIGH', 'The staff raised high over his head in both hands, head of it back.',
     rax=-2.95, raz=0.05, wr=0.75, lax=-2.8, laz=0.1, lay=0.3, rlx=-0.4, llx=0.35, lean=-0.12, hx=-0.15)
pose('SLAM', 'Slammed down: bent over it, the head of the staff driven into the ground ahead.',
     rax=-0.95, raz=0.05, wr=PI + 0.55, lax=-0.95, laz=-0.05, lay=0.3, rlx=-0.8, llx=0.7, rlz=0.12, llz=-0.12, lean=0.6, hx=-0.35)
pose('I_RAISE', 'Act Not With Impropriety: crouched, the staff overhead on a diagonal, the left arm out.',
     lean=0.35, rlx=-0.65, llx=0.6, rlz=0.12, llz=-0.12, rax=-2.65, raz=0.45, wr=1.05, lax=-0.4, laz=-0.75, hx=-0.15, twist=0.2)
pose('I_BURST', 'The burst: the staff whipped down the diagonal, crouched lower.',
     lean=0.5, rlx=-0.8, llx=0.7, rlz=0.15, llz=-0.15, rax=-1.2, raz=0.55, wr=2.4, lax=0.1, laz=-0.9, hx=-0.2, twist=-0.25)
pose('SPREAD', 'Cut Them Down: arms spread, the staff held out one-handed behind him, the left pointing them out.',
     rax=-1.25, raz=0.75, ray=0.2, wr=0.05, lax=-1.55, laz=-0.15, lay=-0.1, rlx=-0.3, llx=0.3, rlz=0.1, llz=-0.1, twist=0.3, hx=-0.05)
pose('WHIRL', 'Arms out turning: the staff level out to his right.',
     rax=-1.35, raz=1.0, wr=PI / 2 + 0.3, lax=-1.2, laz=-0.9, rlx=-0.2, llx=0.25, lean=0.12)
pose('FLARE_LOW', 'Crouched low with the coat flared out round him, the staff planted forward low, the left arm out behind.',
     lean=0.65, rlx=-0.95, llx=0.9, rlz=0.2, llz=-0.2, rax=-0.4, raz=0.45, wr=PI + 0.45, lax=0.55, laz=-0.85, hx=-0.4)
pose('OVERSHOULDER', 'The staff raised high back over his shoulder, the left arm pointing ahead (S9, S10).',
     rax=-2.55, raz=0.35, ray=0.2, wr=0.85, lax=-1.6, laz=0.05, rlx=-0.45, llx=0.4, rlz=0.12, llz=-0.12, lean=-0.05, twist=0.35, hx=-0.1)
pose('OPEN', 'Arms opened, talking: the staff held out loose to his right.',
     rax=-0.65, raz=0.8, wr=0.45, lax=-0.6, laz=-0.8, rlx=-0.12, llx=0.12, lean=-0.05, hx=-0.08)
pose('HAND_UP', 'His left hand raised high (calling them), the staff at rest.',
     rax=-0.3, raz=0.12, wr=0.62, lax=-2.85, laz=0.15, rlx=-0.1, llx=0.12, hx=-0.15)
pose('PLANTED', 'The staff stood upright beside him, his arm out holding it; the left hand at his back.',
     rax=-1.56, raz=0.25, wr=PI / 2, lax=0.45, laz=0.35, rlx=-0.05, llx=0.05, hx=0.06)
pose('KNEEL', 'On one knee, the staff stood upright beside him (S11).',
     rax=-2.28, raz=0.3, wr=PI / 2, lax=0.25, laz=-0.35, rlx=-1.05, llx=1.0, rlz=0.1, llz=-0.05, lean=0.15, hx=0.05)
pose('TUCK', 'In the air, the staff over his head in both hands, knees up.',
     rax=-2.9, wr=0.3, lax=-2.8, lay=0.3, rlx=-1.3, rk=1.3, llx=-0.4, lk=1.4, lean=0.1, hx=-0.2)
pose('BOW', 'The yield: the staff planted upright, his head inclined, the left hand at his back.',
     rax=-1.64, raz=0.25, wr=PI / 2, lax=0.55, laz=0.3, rlx=0, llx=0, hx=0.32, lean=0.08)
pose('GLIDE', 'Gliding in: leaning into it, the staff trailing, the coat streaming.',
     lean=0.28, rax=0.45, raz=0.1, wr=0.3, lax=0.5, laz=-0.2, rlx=-0.35, llx=0.3, hx=-0.15)

# ----------------------------------------------------------------------------------------------- timelines
# each key: (tick, pose name or None, {channel overrides}); keys carry over (RicardoAnim.Anim)
A_ = {}
A_['QUESTION'] = [(0, 'READY', {}), (6, 'Q_DRAW', {}), (13, 'Q_DRAW', {'rax': 0.4, 'twist': 0.65}), (16, 'Q_THRUST', {}),
                  (34, 'Q_THRUST', {'lean': 0.26}), (46, 'READY', {'lean': 0.1}), (56, 'READY', {})]
A_['ANSWER'] = [(0, 'READY', {}), (6, 'A_PALM', {}), (12, None, {'wr': PI / 2 + PI}), (18, None, {'wr': PI / 2 + 2 * PI}),
                (24, None, {'wr': PI / 2 + 3 * PI}), (28, None, {'wr': PI / 2 + 4 * PI}), (30, 'A_PALM', {'wr': PI / 2 + 4 * PI - 0.5, 'rax': -2.9}),
                (33, 'A_SWEEP', {'wr': 2.7 + 4 * PI}), (44, 'A_SWEEP', {'wr': 2.75 + 4 * PI, 'lean': 0.3}), (56, 'READY', {'wr': 0.62 + 4 * PI}),
                (64, 'READY', {'wr': 0.62 + 4 * PI})]
A_['THUNDER'] = [(0, 'READY', {}), (5, 'CROUCH', {}), (8, 'BLUR', {}), (13, 'BLUR', {}), (18, 'HIGH', {}), (24, 'HIGH', {'rax': -3.05, 'lax': -2.95}),
                 (26, 'SLAM', {}), (40, 'SLAM', {'lean': 0.5}), (52, 'READY', {}), (60, 'READY', {})]
A_['RIPPLE'] = A_['THUNDER'][:-2] + [(34, 'HIGH', {}), (36, 'SLAM', {}), (44, 'HIGH', {}), (46, 'SLAM', {}), (60, 'READY', {}), (70, 'READY', {})]
A_['IMPROPRIETY'] = [(0, 'READY', {}), (8, 'I_RAISE', {}), (14, 'I_RAISE', {'rax': -2.85, 'wr': 0.85}), (16, 'I_BURST', {}),
                     (30, 'I_BURST', {'lean': 0.42}), (44, 'READY', {}), (52, 'READY', {})]
A_['CUT_DOWN'] = [(0, 'READY', {}), (6, 'SPREAD', {}), (18, 'SPREAD', {'lax': -1.7, 'laz': -0.05}), (22, 'SPREAD', {'lax': -1.6}),
                  (44, 'SPREAD', {}), (56, 'READY', {})]
A_['ASK_AGAIN'] = [(0, 'READY', {}), (3, 'WHIRL', {}), (14, 'WHIRL', {'yaw': 360}), (16, 'Q_DRAW', {'yaw': 360}), (18, 'Q_THRUST', {'yaw': 360}),
                   (26, 'Q_THRUST', {'yaw': 360}), (34, 'CROUCH', {'yaw': 360}), (40, 'FLARE_LOW', {'yaw': 360}),
                   (62, 'FLARE_LOW', {'yaw': 360, 'lean': 0.55}), (76, 'READY', {'yaw': 360})]
A_['HEED'] = [(0, 'READY', {}), (4, 'HAND_UP', {}), (18, 'HAND_UP', {'lax': -2.6}), (28, 'READY', {}), (36, 'READY', {})]
A_['DELUGE'] = [(0, 'READY', {}), (4, 'WHIRL', {}), (10, 'WHIRL', {'yaw': 180}), (44, 'WHIRL', {'yaw': 1080}), (46, 'OVERSHOULDER', {'yaw': 1080}),
                (62, 'OVERSHOULDER', {'yaw': 1080, 'rax': -2.4}), (72, 'READY', {'yaw': 1080})]
A_['ANSWER_ME'] = [(0, 'READY', {}), (6, 'HAND_UP', {}), (16, 'HAND_UP', {}), (19, 'OPEN', {}), (22, 'A_SWEEP', {'wr': 2.7}),
                   (32, 'A_SWEEP', {'wr': 2.7}), (38, 'KNEEL', {}), (86, 'KNEEL', {}), (96, 'READY', {})]
A_['FORM'] = [(0, 'READY', {}), (6, 'OPEN', {}), (14, 'OPEN', {'lax': -0.7, 'rax': -0.75}), (22, 'HIGH', {}), (30, 'OVERSHOULDER', {'rax': -3.0, 'wr': 0.2}),
              (34, 'SLAM', {}), (44, 'SLAM', {'lean': 0.5}), (48, 'WHIRL', {}), (60, 'WHIRL', {'yaw': 360}), (64, 'TUCK', {'yaw': 360}),
              (78, 'TUCK', {'yaw': 360, 'rax': -3.05}), (82, 'SLAM', {'yaw': 360, 'lean': 0.75}), (90, 'FLARE_LOW', {'yaw': 360}),
              (114, 'FLARE_LOW', {'yaw': 360, 'lean': 0.55}), (124, 'READY', {'yaw': 360})]
A_['ROARING'] = [(0, 'READY', {}), (6, 'HAND_UP', {}), (14, 'HAND_UP', {}), (17, 'WHIRL', {'twist': 0.5}), (20, 'A_SWEEP', {'raz': 1.1, 'wr': 2.2}),
                 (30, 'A_SWEEP', {'raz': 1.1, 'wr': 2.2}), (38, 'PLANTED', {}), (64, 'PLANTED', {}), (72, 'READY', {})]
A_['YIELD'] = [(0, 'READY', {}), (10, 'PLANTED', {}), (22, 'BOW', {}), (60, 'BOW', {}), (70, 'PLANTED', {'hx': 0}), (100, 'PLANTED', {'hx': 0})]
A_['ENTRANCE'] = [(0, 'OPEN', {'rax': -1.3, 'raz': 0.9, 'wr': 0.0}), (8, 'WHIRL', {'yaw': -60}), (16, 'READY', {'yaw': 0}), (30, 'READY', {})]
A_['STEP'] = [(0, 'READY', {}), (3, 'GLIDE', {}), (10, 'GLIDE', {}), (14, 'READY', {})]

# the coat flaring out (0..1) through the moves: (tick, flare)
FLARE = {
    'ANSWER': [(0, 0), (10, 0.3), (32, 0.6), (40, 0.4), (60, 0)],
    'THUNDER': [(0, 0), (8, 0.8), (14, 0.9), (26, 1), (40, 0.5), (56, 0)],
    'RIPPLE': [(0, 0), (8, 0.8), (14, 0.9), (26, 1), (46, 1), (66, 0)],
    'IMPROPRIETY': [(0, 0), (8, 0.3), (16, 1), (30, 0.6), (48, 0)],
    'ASK_AGAIN': [(0, 0), (6, 0.8), (18, 0.7), (40, 1), (62, 0.8), (76, 0)],
    'DELUGE': [(0, 0), (10, 0.8), (40, 1), (62, 0.7), (72, 0)],
    'ANSWER_ME': [(0, 0), (20, 0.6), (38, 0.7), (86, 0.4), (96, 0)],
    'FORM': [(0, 0), (34, 1), (48, 0.8), (60, 1), (82, 1), (114, 0.8), (124, 0)],
    'ROARING': [(0, 0), (18, 1), (34, 0.5), (60, 0)],
    'ENTRANCE': [(0, 1), (14, 0.5), (30, 0)],
    'STEP': [(0, 0), (4, 0.7), (10, 0.7), (14, 0)],
    'QUESTION': [(0, 0), (16, 0.5), (34, 0.3), (50, 0)],
}


# ----------------------------------------------------------------------------------------------- evaluation (as RicardoAnim)
def build(name):
    keys, cur = [], [0.0] * len(NAMES)
    for t, pn, ov in A_[name]:
        cur = cur[:]
        if pn:
            for k in ZERO_KEYS:
                cur[NAMES.index(k)] = 0.0
            for k, v in P[pn][1].items():
                cur[NAMES.index(k)] = float(v)
        for k, v in ov.items():
            cur[NAMES.index(k)] = float(v)
        keys.append((t, cur))
    return keys


def ev(keys, k):
    if k <= keys[0][0]:
        return keys[0][1][:]
    last = len(keys) - 1
    if k >= keys[last][0]:
        return keys[last][1][:]
    i = 0
    while keys[i + 1][0] <= k:
        i += 1
    p0, p1, p2, p3 = keys[max(0, i - 1)], keys[i], keys[i + 1], keys[min(last, i + 2)]
    dt = p2[0] - p1[0]
    s = (k - p1[0]) / dt
    s2, s3 = s * s, s * s * s
    h00, h10, h01, h11 = 2 * s3 - 3 * s2 + 1, s3 - 2 * s2 + s, -2 * s3 + 3 * s2, s3 - s2
    out = []
    for c in range(len(NAMES)):
        m1 = (p2[1][c] - p0[1][c]) / (p2[0] - p0[0]) * dt if p2[0] - p0[0] > 0 else 0
        m2 = (p3[1][c] - p1[1][c]) / (p3[0] - p1[0]) * dt if p3[0] - p1[0] > 0 else 0
        if (p1[1][c] - p0[1][c]) * (p2[1][c] - p1[1][c]) <= 0:
            m1 = 0
        if (p2[1][c] - p1[1][c]) * (p3[1][c] - p2[1][c]) <= 0:
            m2 = 0
        out.append(h00 * p1[1][c] + h10 * m1 + h01 * p2[1][c] + h11 * m2)
    return out


def flare_at(name, k):
    ks = FLARE.get(name)
    if not ks:
        return 0.0
    if k <= ks[0][0]:
        return ks[0][1]
    for (t0, f0), (t1, f1) in zip(ks, ks[1:]):
        if k <= t1:
            return f0 + (f1 - f0) * (k - t0) / (t1 - t0)
    return ks[-1][1]


def ground(v):
    """(As JiaQiuAnim.ground: knee-less legs, a bent knee drawn as the leg turned half of it.)"""
    I = NAMES.index
    a = v[I('lean')]
    fr, fl = v[I('rlx')] + v[I('rk')] * 0.5, v[I('llx')] + v[I('lk')] * 0.5
    feet = 12 * max(math.cos(fr) * math.cos(v[I('rlz')]), math.cos(fl) * math.cos(v[I('llz')]))
    return (12 - feet) / 16


# ----------------------------------------------------------------------------------------------- Java
def jnum(x):
    s = f'{x:.4f}'.rstrip('0').rstrip('.')
    return s if s not in ('-0', '') else '0'


def write_java():
    L = []
    L.append('package com.slop.projectminecraft.client.pinky;')
    L.append('')
    L.append('import static com.slop.projectminecraft.client.middle.RicardoAnim.ZERO;')
    L.append('import static com.slop.projectminecraft.client.middle.RicardoAnim.o;')
    L.append('')
    L.append('import com.slop.projectminecraft.client.middle.RicardoAnim;')
    L.append('import com.slop.projectminecraft.client.middle.RicardoAnim.Anim;')
    L.append('import com.slop.projectminecraft.pinky.JiaQiu;')
    L.append('import net.minecraft.util.Mth;')
    L.append('')
    L.append('/**')
    L.append(' * Jia Qiu\'s moves as keyframes, on Ricardo\'s machinery (client/middle/RicardoAnim). GENERATED by tools/gen_qiu_anim.py from his clips')
    L.append(' * (limbus-archive 1137 S1-S11; _ref/jiaqiu/RESEARCH.md "Motion notes"): edit the script, not this file. The staff is in his right')
    L.append(' * fist; "wr" is its pitch in his body\'s frame (0.7 resting, foot ahead and down; pi/2 upright; pi level, head forward).')
    L.append(' * Ids are {@link #BASE} + his pose, clear of the others\'.')
    L.append(' */')
    L.append('public final class JiaQiuAnim {')
    L.append('    private JiaQiuAnim() {}')
    L.append('')
    L.append('    public static final int BASE = 200, READY_ID = BASE + 30;')
    L.append('    static boolean done;')
    L.append('')
    L.append('    public static int id(int pose) {')
    L.append('        return BASE + pose;')
    L.append('    }')
    L.append('')
    for n, (doc, kv) in P.items():
        args = ', '.join(f'"{k}", {jnum(v)}' for k, v in kv.items())
        L.append(f'    /** {doc} */')
        L.append(f'    static final Object[] {n} = o(ZERO, {args});')
    L.append('')
    L.append('    public static void init() {')
    L.append('        if (done) return;')
    L.append('        done = true;')
    L.append('        new Anim().k(0, READY).put(READY_ID);')
    for name, keys in A_.items():
        parts = []
        for t, pn, ov in keys:
            a = [jnum(t)]
            if pn:
                a.append(pn)
            a += [f'"{k}", {jnum(v)}' for k, v in ov.items()]
            parts.append('.k(' + ', '.join(a) + ')')
        L.append(f'        new Anim(){"".join(parts)}.put(id(JiaQiu.{name}));')
    L.append('    }')
    L.append('')
    L.append('    /** The coat\'s flare (0..1) for each move, as (tick, flare) pairs. */')
    L.append('    static final float[][] FLARE = new float[32][];')
    L.append('')
    L.append('    static {')
    for name, ks in FLARE.items():
        L.append(f'        FLARE[JiaQiu.{name}] = new float[]{{{", ".join(jnum(x) + "f" for p in ks for x in p)}}};')
    L.append('    }')
    L.append('')
    L.append('    /** How far his coat flares out now (0..1). */')
    L.append('    public static float flare(JiaQiu q, float age) {')
    L.append('        float[] ks = FLARE[Math.min(31, q.anim())];')
    L.append('        if (ks == null) return 0;')
    L.append('        float k = age - q.animAt;')
    L.append('        if (k <= ks[0]) return ks[1];')
    L.append('        for (int i = 2; i < ks.length; i += 2)')
    L.append('            if (k <= ks[i]) return Mth.lerp((k - ks[i - 2]) / (ks[i] - ks[i - 2]), ks[i - 1], ks[i + 1]);')
    L.append('        return ks[ks.length - 1];')
    L.append('    }')
    L.append('')
    L.append('    /** The pose for him now (his move, else {@code own}), blended in from where he was. */')
    L.append('    public static float[] pose(JiaQiu q, float age, float[] own) {')
    L.append('        float k = age - q.animAt;')
    L.append('        int a = q.anim();')
    L.append('        return RicardoAnim.poseAt(a == JiaQiu.NONE ? -1 : id(a), k, k, q.blendFrom, own);')
    L.append('    }')
    L.append('')
    L.append('    /** How far (blocks, unscaled) his hips must come down so his lowest foot just meets the floor (knee-less legs: a bent knee is drawn')
    L.append('     * as the leg turned half of it). */')
    L.append('    public static float ground(float[] v) {')
    L.append('        float fr = v[RicardoAnim.RLX] + v[RicardoAnim.RK] * 0.5f, fl = v[RicardoAnim.LLX] + v[RicardoAnim.LK] * 0.5f;')
    L.append('        float feet = 12 * Math.max(Mth.cos(fr) * Mth.cos(v[RicardoAnim.RLZ]), Mth.cos(fl) * Mth.cos(v[RicardoAnim.LLZ]));')
    L.append('        return (12 - feet) / 16f;')
    L.append('    }')
    L.append('')
    L.append('    /** The staff\'s turn in his fist for the pose: wr against the arm\'s pitch (its xRot is rax + lean; RicardoAnim.apply). */')
    L.append('    public static float staff(float[] v) {')
    L.append('        return v[RicardoAnim.WR] - (v[RicardoAnim.RAX] + v[RicardoAnim.LEAN]);')
    L.append('    }')
    L.append('}')
    open(JAVA, 'w', encoding='utf-8', newline='\n').write('\n'.join(L) + '\n')
    return JAVA


# ----------------------------------------------------------------------------------------------- previews
def posed_quads(v, flare=0.0):
    import preview_humanoid as ph
    I = NAMES.index
    skin = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'pinky', 'jia_qiu.png')).convert('RGBA'))
    ptex = np.asarray(Image.open(os.path.join(A, 'textures', 'entity', 'pinky', 'jia_qiu_parts.png')).convert('RGBA'))
    spec = json.load(open(os.path.join(A, 'models', 'entity', 'jia_qiu_parts.json')))
    rlx, llx = v[I('rlx')] + v[I('rk')] * 0.5, v[I('llx')] + v[I('lk')] * 0.5
    a, b = v[I('lean')], v[I('twist')]
    sa, ca, sb, cb = math.sin(a), math.cos(a), math.sin(b), math.cos(b)
    px, py, pz = -12 * sa * sb, 12 - 12 * ca, -12 * sa * cb
    piv = {'head': (px, py, pz), 'body': (px, py, pz),
           'right_arm': (px - 5 * cb + 2 * sa * sb, py + 2 * ca, pz + 5 * sb + 2 * sa * cb),
           'left_arm': (px + 5 * cb + 2 * sa * sb, py + 2 * ca, pz - 5 * sb + 2 * sa * cb),
           'right_leg': (-1.9, 12, 0), 'left_leg': (1.9, 12, 0)}
    rot = {'head': (v[I('hx')], 0, v[I('hz')]), 'body': (a, b, 0),
           'right_arm': (v[I('rax')] + a, v[I('ray')] + b, v[I('raz')]), 'left_arm': (v[I('lax')] + a, v[I('lay')] + b, v[I('laz')]),
           'right_leg': (rlx, 0, v[I('rlz')]), 'left_leg': (llx, 0, v[I('llz')])}
    g = ground(v) * 16 - v[I('ry')] * 16
    yaw = math.radians(v[I('yaw')])
    W = ph.M(np.array((0, g, 0), float), (0, -yaw, 0))
    if v[I('pitch')]:
        W = W @ ph.M(np.array((0, 8, 0), float), (math.radians(-v[I('pitch')]), 0, 0)) @ ph.M(np.array((0, -8, 0), float), (0, 0, 0))
    mats, quads = {}, []
    for pn, (_, boxes) in ph.PLAYER.items():
        m = W @ ph.M(np.array(piv[pn], float), rot[pn])
        mats[pn] = m
        for uv, frm, size, inf in boxes:
            for cs, c in ph.box_texels(uv, frm, size, inf, skin):
                quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
    for p in spec['parts']:
        r = list(p['rot'])
        if p['name'] == 'staff':
            r[0] = v[I('wr')] - (v[I('rax')] + a)
        if p['name'] == 'cape_1':
            r[0] = min(max(r[0] + 1.1 * flare - 0.6 * max(0, a), -0.1), 1.05 - a)
        if p['name'] in ('flap_r1', 'flap_l1'):
            r[1] += (0.5 if p['name'] == 'flap_r1' else -0.5) * flare
        m = mats[p['parent']] @ ph.M(np.array(p['pivot'], float), r)
        mats[p['name']] = m
        for bx in p['boxes']:
            for cs, c in ph.box_texels(bx['uv'], bx['from'], bx['size'], bx.get('inflate', 0.0), ptex):
                quads.append(([(m @ np.array([*q, 1]))[:3] for q in cs], c))
    return quads


def preview(only=None):
    import preview_humanoid as ph
    os.makedirs(OUT, exist_ok=True)
    # the poses, side by side: three-quarter and profile
    if only in (None, 'poses'):
        tiles = []
        for n in P:
            v = [0.0] * len(NAMES)
            for k, val in P[n][1].items():
                v[NAMES.index(k)] = float(val)
            q = posed_quads(v, 0.6 if n in ('FLARE_LOW', 'WHIRL') else 0)
            tiles.append((n, ph.render(q, 35, 8, size=300, scale=6.5, center=(0, 10, 0)), ph.render(q, 90, 4, size=300, scale=6.5, center=(0, 10, 0))))
        cols = 4
        W, H = 600, 390
        sheet = Image.new('RGB', (W * cols, H * ((len(tiles) + cols - 1) // cols)), (40, 40, 48))
        from PIL import ImageDraw
        d = ImageDraw.Draw(sheet)
        for i, (n, a, b) in enumerate(tiles):
            x, y = (i % cols) * W, (i // cols) * H
            sheet.paste(a, (x, y))
            sheet.paste(b, (x + 300, y))
            d.text((x + 6, y + 4), n, fill=(255, 230, 80))
        sheet.save(os.path.join(OUT, 'qiu_poses.png'))
        print(os.path.join(OUT, 'qiu_poses.png'))
    for name in A_:
        if only not in (None, name.lower()):
            continue
        keys = build(name)
        frames = []
        for k in range(0, T[name] + 1, 2):
            v = ev(keys, k)
            q = posed_quads(v, flare_at(name, k))
            a = ph.render(q, 35, 8, size=300, scale=6.5, center=(0, 10, 0))
            b = ph.render(q, 90, 4, size=300, scale=6.5, center=(0, 10, 0))
            f = Image.new('RGB', (600, 390))
            f.paste(a, (0, 0))
            f.paste(b, (300, 0))
            from PIL import ImageDraw
            ImageDraw.Draw(f).text((6, 4), f'{name} {k}', fill=(255, 230, 80))
            frames.append(f.convert('P', palette=Image.ADAPTIVE))
        out = os.path.join(OUT, f'qiu_anim_{name.lower()}.gif')
        frames[0].save(out, save_all=True, append_images=frames[1:], duration=100, loop=0)
        print(out)


if __name__ == '__main__':
    print(write_java())
    if '--preview' in sys.argv:
        only = next((a.split('=', 1)[1] for a in sys.argv if a.startswith('--only=')), None)
        preview(only)
