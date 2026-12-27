"""The Lord of Hongyuan Identity's moves as keyframes: one source for the game and the previews (as gen_qiu_anim.py, on RicardoAnim).

Writes src/main/java/com/slop/projectminecraft/client/pinky/LordAnim.java; with --preview, a sheet of the poses and a GIF of each
move into run-tour/gifs/lord_*. Poses follow his clips (_ref/jiaqiu/RESEARCH.md "The Lord's motions", lord_clips/).

The guandao is in the right fist, blade forward (-z), edge down; channel "wr" is its pitch in the body's frame: 0 level ahead,
+ blade down (pi/2 straight down, pi level behind), - blade up (-pi/2 upright, -pi level behind, over the top).
The key times are PinkyKit's beats: keep in step.

    python -E tools/gen_lord_anim.py [--preview] [--only=poses|path|cleave|...]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import gen_qiu_anim as q  # noqa: E402

JAVA = os.path.join(q.ROOT, 'src', 'main', 'java', 'com', 'slop', 'projectminecraft', 'client', 'pinky', 'LordAnim.java')
PI, NAMES, jnum = math.pi, q.NAMES, q.jnum
q.P = P = {}
q.A_ = A_ = {}
q.FLARE = FLARE = {}
pose = q.pose

T = dict(PATH=40, CLEAVE=56, COMMAND=60, CARVE=62, LONESOME=66, GUARD=10, KEEN=48, SCENE=112, SCENE_WU=96, SCENE_YOU=94, SCENE_SI=88)
IDS = dict(PATH=1, CLEAVE=2, COMMAND=3, CARVE=4, LONESOME=5, GUARD=6, KEEN=7, SCENE=8, SCENE_WU=9, SCENE_YOU=10, SCENE_SI=11)

pose('READY', 'Between moves: the guandao slanted at his side, blade ahead and down, the butt up behind him; the left hand before him.',
     rax=0.12, raz=0.16, wr=0.3, lax=-0.62, lay=0.55, laz=0.02, hx=0.02)
pose('RUN', 'Running: bent low, the guandao trailing level behind.',
     lean=0.38, rax=0.75, raz=0.22, wr=PI - 0.12, lax=0.35, laz=-0.2, hx=-0.3)
pose('UPRIGHT', 'The shaft stood up before him in both hands.',
     rax=-1.38, ray=-0.2, wr=-PI / 2, lax=-1.3, lay=0.35, rlx=-0.15, llx=0.15, rlz=0.08, llz=-0.08)
pose('SHOVE', 'A low lunge, the butt driven into them two-handed, the blade behind.',
     twist=-0.35, rax=-1.45, ray=0.3, raz=0.05, wr=-PI, lax=-1.35, lay=0.5, rlx=-0.95, llx=0.85, lean=0.35, hx=-0.2)
pose('PALM', 'The left palm out at them, the blade stood straight up behind him.',
     twist=0.5, rax=-1.95, raz=0.45, ray=0.35, wr=-PI / 2 - 0.15, lax=-1.55, lay=-0.45, rlx=-0.45, llx=0.45, rlz=0.14, llz=-0.14, lean=0.06)
pose('WINDUP', 'Wound up for a flat cut: the guandao drawn out level to his right and back.',
     twist=0.75, rax=-1.2, ray=1.25, wr=0.12, lax=-0.9, lay=-0.4, rlx=-0.5, llx=0.45, rlz=0.12, llz=-0.12, lean=0.18)
pose('SWEEP', 'Swept through flat, all the way round to his left and low behind.',
     twist=-0.75, rax=-1.15, ray=-0.95, wr=0.22, lax=0.45, laz=-0.65, rlx=-0.75, llx=0.65, rlz=0.14, llz=-0.14, lean=0.34, hx=-0.12)
pose('BACK', 'And the cut back: left to right, the arm thrown wide.',
     twist=0.7, rax=-1.25, ray=0.95, wr=0.15, lax=0.35, laz=-0.75, rlx=0.6, llx=-0.7, rlz=0.14, llz=-0.14, lean=0.28, hx=-0.1)
pose('COIL', 'Crouched under his coat, the guandao behind him (over the top).',
     lean=0.52, rlx=-0.8, llx=0.65, rk=0.5, lk=0.6, rax=0.62, raz=0.3, wr=-PI - 0.2, lax=-0.6, laz=-0.2, hx=-0.3)
pose('TRAIL', 'Half turned away, the blade trailing low behind.',
     twist=0.6, rax=0.35, ray=0.35, raz=0.35, wr=PI - 0.06, lax=-0.45, laz=-0.15, rlx=-0.25, llx=0.3, lean=0.1)
pose('BECKON', 'The same, the left hand raised.',
     twist=0.6, rax=0.35, ray=0.35, raz=0.35, wr=PI - 0.06, lax=-2.35, laz=-0.1, lay=-0.3, rlx=-0.15, llx=0.2, hx=-0.08)
pose('OVER', 'The guandao level over his head, turning.',
     rax=-2.95, raz=0.1, wr=0.0, lax=-0.5, laz=-0.6, rlx=-0.25, llx=0.3, lean=-0.05, hx=-0.1)
pose('TUCK', 'In the air, the blade back over his shoulder in both hands, knees up.',
     rax=-2.75, raz=0.05, wr=-PI + 0.45, lax=-2.65, lay=0.3, rlx=-1.2, rk=1.2, llx=-0.4, lk=1.3, lean=0.08, hx=-0.1)
pose('SLAM', 'Slammed down: bent over it, the blade in the ground ahead.',
     rax=-0.95, raz=0.05, wr=0.36, lax=-0.95, laz=-0.05, lay=0.35, rlx=-0.95, llx=0.9, rlz=0.12, llz=-0.12, lean=0.6, hx=-0.35)
pose('KNEEL', 'Down on one knee, the blade out before him, the coat settling.',
     rax=-0.72, raz=0.12, wr=0.12, lax=0.4, laz=-0.55, rlx=-1.15, llx=1.05, rlz=0.1, llz=-0.05, lean=0.4, hx=-0.25)
pose('RISE', 'Cut up out of the crouch, the blade thrown high.',
     rax=-2.45, raz=0.25, wr=-1.15, lax=0.25, laz=-0.7, rlx=-0.35, llx=0.35, lean=-0.12, hx=-0.15)
pose('PLANT', 'Stood upright, the guandao planted beside him, the left hand at his chest (the command).',
     rax=-1.42, raz=0.35, ray=0.3, wr=-PI / 2, lax=-1.05, lay=0.85, rlx=-0.03, llx=0.03, hx=-0.04)
pose('GUARD', 'Heishou Keenclaw, waiting: feet wide, the shaft upright before him, the left hand flat behind it.',
     rax=-1.42, ray=-0.35, wr=-PI / 2 + 0.12, lax=-1.4, lay=0.5, rlx=-0.35, llx=0.35, rlz=0.12, llz=-0.12, lean=0.1, twist=0.2)
pose('DRAW', 'Drawn back for a thrust: the guandao level at his hip, blade ahead, the left hand along it.',
     twist=0.55, rax=-0.35, ray=0.1, raz=0.25, wr=0.04, lax=-1.15, lay=0.35, rlx=-0.35, llx=0.5, rlz=0.12, llz=-0.12, lean=0.16)
pose('THRUST', 'Thrust home: a long low lunge, the guandao level out ahead.',
     twist=-0.5, rax=-1.5, ray=0.4, raz=0.05, wr=0.02, lax=-0.4, laz=-0.6, rlx=-1.0, llx=0.95, rlz=0.12, llz=-0.12, lean=0.38, hx=-0.25)
pose('AIM', 'The guandao levelled at them in both hands, still.',
     twist=0.3, rax=-1.25, ray=0.05, raz=0.05, wr=0.0, lax=-1.5, lay=0.5, rlx=-0.65, llx=0.6, rlz=0.12, llz=-0.12, lean=0.14, hx=-0.05)

Y = 360
A_['PATH'] = [(0, 'READY', {}), (3, 'UPRIGHT', {}), (5, 'UPRIGHT', {}), (9, 'SHOVE', {'yaw': Y}), (11, 'SHOVE', {'yaw': Y}), (15, 'PALM', {'yaw': Y}),
              (17, 'WINDUP', {'yaw': Y}), (19, 'SWEEP', {'yaw': Y, 'ray': -0.2, 'twist': -0.2}), (21, 'SWEEP', {'yaw': Y}),
              (25, 'WINDUP', {'yaw': 2 * Y - 60, 'lean': 0.45}), (28, 'SWEEP', {'yaw': 2 * Y}), (31, 'SWEEP', {'yaw': 2 * Y}), (40, 'READY', {'yaw': 2 * Y})]
A_['CLEAVE'] = [(0, 'TRAIL', {}), (4, 'PALM', {}), (7, 'WINDUP', {}), (9, 'SWEEP', {'ray': -0.2, 'twist': -0.2}), (11, 'SWEEP', {}),
                (16, 'WINDUP', {'yaw': Y - 60}), (19, 'SWEEP', {'yaw': Y}), (24, 'COIL', {'yaw': Y}), (29, 'TUCK', {'yaw': Y}),
                (34, 'TUCK', {'yaw': Y, 'rax': -2.95, 'lax': -2.85}), (36, 'SLAM', {'yaw': Y}), (39, 'SLAM', {'yaw': Y, 'lean': 0.68}),
                (47, 'KNEEL', {'yaw': Y}), (56, 'READY', {'yaw': Y})]
A_['COMMAND'] = [(0, 'TRAIL', {}), (3, 'PALM', {}), (5, 'WINDUP', {}), (7, 'SWEEP', {'ray': -0.2, 'twist': -0.2}), (9, 'SWEEP', {}), (13, 'OVER', {'yaw': Y}),
                 (17, 'KNEEL', {'yaw': Y, 'wr': 0.2}), (22, 'OVER', {'yaw': Y}), (27, 'OVER', {'yaw': 2 * Y}), (31, 'PLANT', {'yaw': 2 * Y}),
                 (60, 'PLANT', {'yaw': 2 * Y})]
A_['CARVE'] = [(0, 'PALM', {}), (3, 'WINDUP', {}), (5, 'SWEEP', {'ray': -0.2, 'twist': -0.2}), (8, 'SWEEP', {}), (12, 'BACK', {'ray': -0.9, 'twist': -0.6}),
               (15, 'BACK', {'ray': 0.3, 'twist': 0.2}), (18, 'BACK', {}), (25, 'COIL', {}), (30, 'TUCK', {}), (36, 'TUCK', {'rax': -2.95, 'lax': -2.85}),
               (38, 'SLAM', {}), (42, 'SLAM', {'lean': 0.68}), (52, 'KNEEL', {}), (62, 'READY', {})]
A_['LONESOME'] = [(0, 'TRAIL', {}), (3, 'BECKON', {}), (5, 'PALM', {}), (8, 'WINDUP', {}), (10, 'SWEEP', {'ray': -0.2, 'twist': -0.2}), (13, 'SWEEP', {}),
                  (17, 'BACK', {'ray': 0.3, 'twist': 0.2}), (19, 'BACK', {}), (24, 'WINDUP', {'yaw': Y}), (26, 'SWEEP', {'yaw': Y}), (30, 'COIL', {'yaw': Y}),
                  (35, 'TUCK', {'yaw': Y}), (42, 'TUCK', {'yaw': Y, 'rax': -2.95, 'lax': -2.85}), (44, 'SLAM', {'yaw': Y}),
                  (48, 'SLAM', {'yaw': Y, 'lean': 0.68}), (57, 'KNEEL', {'yaw': Y}), (66, 'READY', {'yaw': Y})]
A_['GUARD'] = [(0, 'GUARD', {}), (10, 'GUARD', {})]
A_['KEEN'] = [(0, 'TUCK', {'rlx': -0.4, 'rk': 0, 'llx': 0.4, 'lk': 0}), (3, 'TUCK', {'rlx': -0.4, 'rk': 0, 'llx': 0.4, 'lk': 0, 'rax': -2.95}),
              (5, 'SLAM', {}), (9, 'SLAM', {'lean': 0.68}), (13, 'WINDUP', {'yaw': 180, 'lean': 0.4}), (16, 'RISE', {'yaw': Y}), (20, 'RISE', {'yaw': Y}),
              (26, 'PLANT', {'yaw': Y}), (40, 'PLANT', {'yaw': Y}), (48, 'READY', {'yaw': Y})]
# the Carve in petals, as a cutscene: identity/CarveScene's script ticks (12 the cut-in; cuts at 16, 29, 43 with the Adept, 52, 56, 60; up at 70, down at 88)
A_['SCENE'] = [(0, 'PLANT', {}), (5, 'PALM', {}), (12, 'PALM', {}), (13.5, 'WINDUP', {}), (15.5, 'SWEEP', {'ray': -0.2, 'twist': -0.2}), (17, 'SWEEP', {}), (21, 'SWEEP', {}),
               (25, 'TRAIL', {'ray': -0.6}), (28.5, 'BACK', {'ray': 0.3, 'twist': 0.2}), (30, 'BACK', {}), (33.5, 'BACK', {}), (38, 'WINDUP', {}), (41, 'WINDUP', {'lean': 0.4}),
               (43, 'SWEEP', {'ray': -0.2, 'twist': -0.2, 'lean': 0.4}), (45, 'SWEEP', {}), (47, 'SWEEP', {}), (50, 'WINDUP', {}), (52, 'SWEEP', {'ray': -0.2, 'twist': -0.2}),
               (53.5, 'SWEEP', {}), (56, 'BACK', {'ray': 0.3, 'twist': 0.2}), (57.5, 'BACK', {}), (60, 'SWEEP', {'yaw': Y, 'ray': -0.2, 'twist': -0.2}), (62, 'SWEEP', {'yaw': Y}),
               (66, 'COIL', {'yaw': Y}), (69.5, 'COIL', {'yaw': Y, 'lean': 0.6}), (74, 'TUCK', {'yaw': Y}), (84, 'TUCK', {'yaw': Y, 'rax': -2.95, 'lax': -2.85}), (88, 'SLAM', {'yaw': Y}),
               (93, 'SLAM', {'yaw': Y, 'lean': 0.68}), (99, 'KNEEL', {'yaw': Y}), (106, 'KNEEL', {'yaw': Y}), (112, 'READY', {'yaw': Y})]
# with Wu (cuts at 17, 29, 38, 42, 46, 50; drawn off by 59; the charge from 67, down at 72)
A_['SCENE_WU'] = [(0, 'PLANT', {}), (5, 'PALM', {}), (12, 'PALM', {}), (14, 'WINDUP', {'lean': 0.35}), (16.5, 'SWEEP', {'ray': -0.2, 'twist': -0.2, 'lean': 0.4}), (18, 'SWEEP', {}), (21, 'SWEEP', {}),
                  (25, 'TRAIL', {'lean': 0.3}), (28.5, 'BACK', {'ray': 0.3, 'twist': 0.2, 'lean': 0.38}), (30, 'BACK', {}), (33, 'BACK', {}), (35.5, 'WINDUP', {}), (38, 'SWEEP', {'ray': -0.2, 'twist': -0.2}),
                  (39.5, 'SWEEP', {}), (42, 'BACK', {'ray': 0.3, 'twist': 0.2}), (43.5, 'BACK', {}), (46, 'SWEEP', {'yaw': Y, 'ray': -0.2, 'twist': -0.2}), (47.5, 'SWEEP', {'yaw': Y}),
                  (50, 'BACK', {'yaw': Y, 'ray': 0.3, 'twist': 0.2}), (52, 'BACK', {'yaw': Y}), (56, 'TRAIL', {'yaw': Y}), (60, 'COIL', {'yaw': Y}), (66, 'COIL', {'yaw': Y, 'lean': 0.62}),
                  (69.5, 'TUCK', {'yaw': Y, 'rlx': -0.9, 'rk': 0.4, 'llx': 0.7, 'lk': 0.3, 'lean': 0.2}), (72, 'SLAM', {'yaw': Y}), (78, 'SLAM', {'yaw': Y, 'lean': 0.68}), (83, 'KNEEL', {'yaw': Y}),
                  (90, 'KNEEL', {'yaw': Y}), (96, 'READY', {'yaw': Y})]
# with You (one whirl: 20, 24, 28, 32; circles from the far side: 42, 52; past each other at 68)
A_['SCENE_YOU'] = [(0, 'PLANT', {}), (5, 'PALM', {}), (12, 'PALM', {}), (14, 'WINDUP', {'lean': 0.4}), (17.5, 'WINDUP', {'lean': 0.4}), (20, 'SWEEP', {'yaw': Y, 'ray': -0.2, 'twist': -0.2}),
                   (24, 'SWEEP', {'yaw': 2 * Y, 'ray': -0.2, 'twist': -0.2}), (28, 'SWEEP', {'yaw': 3 * Y, 'ray': -0.2, 'twist': -0.2, 'lean': 0.2}), (32, 'SWEEP', {'yaw': 4 * Y, 'ray': -0.2, 'twist': -0.2}),
                   (34, 'SWEEP', {'yaw': 4 * Y}), (38, 'WINDUP', {'yaw': 4 * Y}), (42, 'SWEEP', {'yaw': 5 * Y, 'ray': -0.2, 'twist': -0.2}), (44, 'SWEEP', {'yaw': 5 * Y}),
                   (48, 'WINDUP', {'yaw': 5 * Y}), (52, 'SWEEP', {'yaw': 6 * Y, 'ray': -0.2, 'twist': -0.2}), (54, 'SWEEP', {'yaw': 6 * Y}), (59, 'TRAIL', {'yaw': 6 * Y, 'lean': 0.3}),
                   (63, 'WINDUP', {'yaw': 6 * Y, 'lean': 0.5}), (66, 'WINDUP', {'yaw': 6 * Y, 'lean': 0.55}), (68, 'SWEEP', {'yaw': 6 * Y, 'ray': -0.2, 'twist': -0.2, 'lean': 0.45}),
                   (71, 'SWEEP', {'yaw': 6 * Y}), (77, 'KNEEL', {'yaw': 6 * Y}), (85, 'KNEEL', {'yaw': 6 * Y}), (94, 'READY', {'yaw': 6 * Y})]
# with Si (from where he stands: 17 thrust, 25 round, 30 thrust, 35 and 39 cuts, 43 thrust; levelled at them 49 to 62; 66 the thrust)
A_['SCENE_SI'] = [(0, 'PLANT', {}), (5, 'PALM', {}), (12, 'PALM', {}), (14.5, 'DRAW', {}), (17, 'THRUST', {}), (19, 'THRUST', {}), (22, 'WINDUP', {}), (25, 'SWEEP', {'yaw': Y, 'ray': -0.2, 'twist': -0.2}),
                  (26, 'SWEEP', {'yaw': Y}), (28, 'DRAW', {'yaw': Y}), (30, 'THRUST', {'yaw': Y}), (31, 'THRUST', {'yaw': Y}), (33, 'WINDUP', {'yaw': Y}), (35, 'SWEEP', {'yaw': Y, 'ray': -0.2, 'twist': -0.2}),
                  (36.5, 'SWEEP', {'yaw': Y}), (39, 'BACK', {'yaw': Y, 'ray': 0.3, 'twist': 0.2}), (40, 'BACK', {'yaw': Y}), (41.5, 'DRAW', {'yaw': Y}), (43, 'THRUST', {'yaw': Y}), (45, 'THRUST', {'yaw': Y}),
                  (49, 'AIM', {'yaw': Y}), (61, 'AIM', {'yaw': Y, 'lean': 0.2}), (63.5, 'DRAW', {'yaw': Y, 'twist': 0.75}), (66, 'THRUST', {'yaw': Y, 'lean': 0.48}), (73, 'THRUST', {'yaw': Y, 'lean': 0.44}),
                  (78, 'KNEEL', {'yaw': Y}), (83, 'KNEEL', {'yaw': Y}), (88, 'READY', {'yaw': Y})]

FLARE.update({
    'SCENE_WU': [(0, 0.1), (12, 0.35), (17, 1), (23, 0.5), (29, 1), (34, 0.5), (42, 0.9), (50, 1), (56, 0.8), (64, 1), (72, 1), (84, 0.4), (96, 0)],
    'SCENE_YOU': [(0, 0.1), (12, 0.35), (18, 1), (34, 1), (38, 0.5), (42, 1), (47, 0.5), (52, 1), (58, 0.5), (68, 1), (76, 0.9), (86, 0.3), (94, 0)],
    'SCENE_SI': [(0, 0.1), (12, 0.35), (17, 0.8), (21, 0.3), (25, 1), (30, 0.7), (35, 1), (43, 0.9), (50, 0.25), (61, 0.35), (66, 1), (74, 0.8), (88, 0)],
    'SCENE': [(0, 0.1), (12, 0.35), (16, 1), (22, 0.4), (29, 1), (36, 0.4), (43, 1), (50, 0.6), (56, 1), (64, 0.7), (72, 0.9), (84, 1), (92, 1), (104, 0.4), (112, 0)],
    'PATH': [(0, 0), (4, 0.2), (9, 0.9), (14, 0.3), (20, 0.9), (28, 1), (40, 0)],
    'CLEAVE': [(0, 0.2), (9, 0.9), (14, 0.7), (19, 1), (24, 0.6), (36, 1), (46, 0.5), (56, 0)],
    'COMMAND': [(0, 0.2), (7, 0.9), (13, 1), (18, 0.5), (27, 0.9), (33, 0.25), (60, 0.1)],
    'CARVE': [(0, 0.2), (5, 1), (15, 1), (25, 0.6), (38, 1), (50, 0.5), (62, 0)],
    'LONESOME': [(0, 0.1), (10, 1), (17, 0.9), (26, 1), (44, 1), (56, 0.5), (66, 0)],
    'KEEN': [(0, 0.5), (5, 1), (16, 1), (26, 0.4), (40, 0.1), (48, 0)],
})


def write_java():
    L = ['package com.slop.projectminecraft.client.pinky;', '', 'import static com.slop.projectminecraft.client.middle.RicardoAnim.ZERO;',
         'import static com.slop.projectminecraft.client.middle.RicardoAnim.o;', '', 'import com.slop.projectminecraft.client.middle.RicardoAnim;',
         'import com.slop.projectminecraft.client.middle.RicardoAnim.Anim;', 'import net.minecraft.util.Mth;', '', '/**',
         " * The Lord of Hongyuan Identity's moves as keyframes, on Ricardo's machinery (client/middle/RicardoAnim). GENERATED by",
         " * tools/gen_lord_anim.py from his clips (_ref/jiaqiu/RESEARCH.md \"The Lord's motions\"): edit the script, not this file. The",
         ' * guandao is in the right fist; "wr" is its pitch in the body\'s frame (0 level ahead, + blade down, - blade up).', ' */',
         'public final class LordAnim {', '    private LordAnim() {}', '',
         '    public static final int BASE = 240, READY_ID = BASE + 30, RUN_ID = BASE + 31;',
         '    public static final int ' + ', '.join(f'{n} = BASE + {i}' for n, i in IDS.items()) + ';', '    static boolean done;', '']
    for n, (doc, kv) in P.items():
        L.append(f'    /** {doc} */')
        L.append(f'    static final Object[] P_{n} = o(ZERO, ' + ', '.join(f'"{k}", {jnum(v)}' for k, v in kv.items()) + ');')
    L += ['', '    public static void init() {', '        if (done) return;', '        done = true;', '        new Anim().k(0, P_READY).put(READY_ID);',
          '        new Anim().k(0, P_RUN).put(RUN_ID);']
    for name, keys in A_.items():
        parts = []
        for t, pn, ov in keys:
            a = [jnum(t) + ('' if t == int(t) else 'f')] + ([f'P_{pn}'] if pn else []) + [f'"{k}", {jnum(v)}' for k, v in ov.items()]
            parts.append('\n                .k(' + ', '.join(a) + ')')
        L.append(f'        new Anim(){"".join(parts)}.put({name});')
    L += ['    }', '', "    /** The coat's flare (0..1) for each move, as (key, flare) pairs. */", '    static final float[][] FLARE = new float[16][];', '', '    static {']
    for name, ks in FLARE.items():
        L.append(f'        FLARE[{name} - BASE] = new float[]{{{", ".join(jnum(x) + "f" for p in ks for x in p)}}};')
    L += ['    }', '', '    /** How far his coat flares out at key {@code k} of {@code anim} (0..1). */', '    public static float flare(int anim, float k) {',
          '        float[] ks = anim < BASE || anim >= BASE + 16 ? null : FLARE[anim - BASE];', '        if (ks == null) return 0;', '        if (k <= ks[0]) return ks[1];',
          '        for (int i = 2; i < ks.length; i += 2)', '            if (k <= ks[i]) return Mth.lerp((k - ks[i - 2]) / (ks[i] - ks[i - 2]), ks[i - 1], ks[i + 1]);',
          '        return ks[ks.length - 1];', '    }', '}']
    open(JAVA, 'w', encoding='utf-8', newline='\n').write('\n'.join(L) + '\n')
    return JAVA


# ----------------------------------------------------------------------------------------------- previews
_SKIN = None


def _load():
    """The Identity's suit over a plain body, and its two parts sheets (the coat and all; the guandao)."""
    global _SKIN
    if _SKIN is None:
        t = lambda n: np.asarray(Image.open(os.path.join(q.A, 'textures', 'entity', 'pinky', n)).convert('RGBA'))
        s = lambda n: json.load(open(os.path.join(q.A, 'models', 'entity', n + '_parts.json')))
        base = os.path.join(q.OUT, '_pinky_suit_base.png')
        skin = np.asarray(Image.open(base).convert('RGBA')) if os.path.exists(base) else t('jia_qiu.png')
        _SKIN = skin, [(s('pinky_suit'), t('pinky_suit_parts.png')), (s('pinky_guandao'), t('pinky_guandao_parts.png'))]
    return _SKIN


def posed_quads(v, flare=0.0, coarse=False):
    import preview_humanoid as ph
    I = NAMES.index
    skin, sets = _load()
    rlx, llx = v[I('rlx')] + v[I('rk')] * 0.5, v[I('llx')] + v[I('lk')] * 0.5
    a, b = v[I('lean')], v[I('twist')]
    sa, ca, sb, cb = math.sin(a), math.cos(a), math.sin(b), math.cos(b)
    px, py, pz = -12 * sa * sb, 12 - 12 * ca, -12 * sa * cb
    piv = {'head': (px, py, pz), 'body': (px, py, pz), 'right_arm': (px - 5 * cb + 2 * sa * sb, py + 2 * ca, pz + 5 * sb + 2 * sa * cb),
           'left_arm': (px + 5 * cb + 2 * sa * sb, py + 2 * ca, pz - 5 * sb + 2 * sa * cb), 'right_leg': (-1.9, 12, 0), 'left_leg': (1.9, 12, 0)}
    rot = {'head': (v[I('hx')], 0, v[I('hz')]), 'body': (a, b, 0), 'right_arm': (v[I('rax')] + a, v[I('ray')] + b, v[I('raz')]),
           'left_arm': (v[I('lax')] + a, v[I('lay')] + b, v[I('laz')]), 'right_leg': (rlx, 0, v[I('rlz')]), 'left_leg': (llx, 0, v[I('llz')])}
    g = q.ground(v) * 16 - v[I('ry')] * 16
    W = ph.M(np.array((0, g, 0), float), (0, -math.radians(v[I('yaw')]), 0))
    mats, quads = {}, []
    for pn, (_, boxes) in ph.PLAYER.items():
        m = W @ ph.M(np.array(piv[pn], float), rot[pn])
        mats[pn] = m
        for uv, frm, size, inf in boxes:
            for cs, c in ph.box_texels(uv, frm, size, inf, skin):
                quads.append(([(m @ np.array([*p, 1]))[:3] for p in cs], c))
    low = -99
    for spec, tex in sets:
        for p in spec['parts']:
            r = list(p['rot'])
            if p['name'] == 'guandao':
                r[0] = v[I('wr')] - (v[I('rax')] + a)
            if p['name'] == 'cape_1':
                r[0] = min(max(r[0] + 1.1 * flare - 0.6 * max(0, a), -0.1), 1.05 - a)
            m = mats[p['parent']] @ ph.M(np.array(p['pivot'], float), r)
            mats[p['name']] = m
            for bx in p['boxes']:
                for cs, c in ph.box_texels(bx['uv'], bx['from'], bx['size'], bx.get('inflate', 0.0), tex):
                    pts = [(m @ np.array([*e, 1]))[:3] for e in cs]
                    if p['name'].startswith('g') and spec is sets[1][0]:
                        low = max(low, max(e[1] for e in pts))
                    quads.append((pts, c))
    posed_quads.low = low - 24            # (how far the guandao goes under the floor, in px)
    return quads


def shot(v, flare, name, size=300, scale=4.6):
    import preview_humanoid as ph
    qs = posed_quads(v, flare)
    f = Image.new('RGB', (size * 2, int(size * 0.92)))
    for i, (yaw, pitch) in enumerate(((35, 8), (90, 4))):
        f.paste(ph.render(qs, yaw, pitch, size=size, scale=scale, center=(0, 8, -2)).crop((0, int(size * 0.2), size, int(size * 1.12))), (i * size, 0))
    ImageDraw.Draw(f).text((6, 4), f'{name}  under floor {posed_quads.low:.1f}', fill=(255, 230, 80))
    return f


def _pose(n):
    v = [0.0] * len(NAMES)
    for k, val in P[n][1].items():
        v[NAMES.index(k)] = float(val)
    return shot(v, 0.6 if n in ('COIL', 'SWEEP', 'SLAM') else 0.1, n)


def _frame(a):
    name, k = a
    return shot(q.ev(q.build(name), k), q.flare_at(name, k), f'{name} {k}')


def preview(only=None):
    from multiprocessing import Pool
    os.makedirs(q.OUT, exist_ok=True)
    with Pool(6) as pool:
        if only in (None, 'poses'):
            tiles = pool.map(_pose, list(P))
            W, H = tiles[0].size
            sheet = Image.new('RGB', (W * 3, H * ((len(tiles) + 2) // 3)), (40, 40, 48))
            for i, t in enumerate(tiles):
                sheet.paste(t, ((i % 3) * W, (i // 3) * H))
            sheet.save(os.path.join(q.OUT, 'lord_poses.png'))
            print(os.path.join(q.OUT, 'lord_poses.png'))
        for name in A_:
            if only not in (None, name.lower()) or name == 'GUARD':
                continue
            fr = [f.convert('P', palette=Image.ADAPTIVE) for f in pool.map(_frame, [(name, k) for k in range(0, T[name] + 1, 2)])]
            out = os.path.join(q.OUT, f'lord_{name.lower()}.gif')
            fr[0].save(out, save_all=True, append_images=fr[1:], duration=80, loop=0)
            print(out)


if __name__ == '__main__':
    print(write_java())
    if '--preview' in sys.argv:
        preview(next((a.split('=', 1)[1] for a in sys.argv if a.startswith('--only=')), None))
