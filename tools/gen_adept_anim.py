"""How the four Heishou Adepts move: every clip as keys, after the frames of the Identities' own skills (_ref/heishou/sheets, reference
only). Writes models/entity/<name>_adept_anim.json for client/pinky/AdeptAnim.

  python -E tools/gen_adept_anim.py                          the mod's clips
  python -E tools/gen_adept_anim.py --sheet wu s3 out.png [yaw] [span]     a contact sheet of one clip's keys

Clips (ticks): idle, run (loops), s3 (their third skill, as they answer), cross (their part in the Carve: through the foe), pounce
(the Carve's last blow), strike (three quick blows on their own), scene (their part in the Carve's cutscene), part (the last cut as the next one's called), leave.
The ticks the blows land at are in pinky/Adept.java and must match the keys marked HIT.
"""
import json
import math
import os
import sys
import numpy as np
import gen_mao_adept as mao
import gen_si_adept as si
import gen_wu_adept as wu
import gen_you_adept as ya
from adept_kit import along
from adept_pose import Rig, key, solve
from gen_you_adept import Rx, Ry, Rz

A = os.path.join(ya.HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'models', 'entity')
RIGS = {
    'mao': Rig('mao', mao, 'right', 'odachi', 4.3, 1.2, 'case_held', 1.2, (5.4, 4.9), 'foot', 1.7),
    'wu': Rig('wu', wu, 'left', 'guandao', 4.4, 1.3, None, 1.2, (5.6, 3.6), 'hoof', 2.8),
    'you': Rig('you', ya, 'left', 'blade', 4.1, 1.1, 'blood', 1.0, None, None, 0),
    'si': Rig('si', si, 'left', 'spear', 4.5, 1.3, None, 1.2, None, 'foot', 2.6),
}
HIDDEN = {'mao': ['case_held'], 'wu': ['horse'], 'you': ['lit', 'blood', 'wing_r', 'wing_l'], 'si': []}
UP, DN, FW, BK = (0, -1, 0), (0, 1, 0), (0, 0, -1), (0, 0, 1)


def wave(n, fn):
    """A loop of n even keys (the last the same as the first)."""
    return [(i / n, fn(i / n * 2 * math.pi)) for i in range(n + 1)]


def step(ph, stride=6.0, lift=3.0, x=2.2, sx=1, toe=6):
    """A foot at phase ph of a stride: up and forward, then back along the ground."""
    return (sx * x, max(0.0, math.sin(ph)) * lift, stride * math.cos(ph), -sx * toe, 25 * max(0, math.sin(ph)))


# ================================================================================================ Mao
def mao_clips():
    g = RIGS['mao']
    P = lambda **k: solve(g, **k)
    both = {'case': False, 'case_held': True}
    CASE = lambda at, tip, edge=(0, 1, 0): (at, tip, edge)
    guard = dict(pos=(0, .6, 0), lean=6, twist=-8, look=(0, 4), w=((-5.4, 11.2, -4.2), (.80, .22, -.62), DN), v=(5.6, 9.6, -3.0), rf=(-3.4, 0, 1.6, 22), lf=(3.0, 0, -2.4, -10))
    clips = {'idle': [(0, solve(g, **guard))]}
    clips['run'] = wave(8, lambda a: P(pos=(0, 1.4 - .5 * abs(math.sin(a)), 0), lean=34, twist=-8 * math.cos(a), look=(0, -4), w=((-7.6, 9.2, 3.0), (-.42, .34, .84), DN), v=(5.6, 9.4, -3.0 + 3 * math.cos(a)),
                                              rf=step(a, 7, 3.6, sx=-1), lf=step(a + math.pi, 7, 3.6)))
    clips['s3'] = [
        (0, P(pos=(0, 4.2, 0), lean=44, twist=30, look=(-10, -8), w=((-7.4, 11.0, 2.6), (-.72, .10, .69), DN), v=(6.0, 10.2, 1.0), rf=(-4.4, 0, 5.0, 30), lf=(3.6, 0, -4.4, -6))),
        (2.5, P(pos=(0, 2.0, 0), lean=20, twist=-34, look=(6, 0), w=((-7.6, 9.4, .6), (-.5, .62, .6), DN), v=CASE((6.4, 1.6, 4.0), (.35, -.86, .38)), rf=(-4.0, 0, 4.4, 30), lf=(3.6, 0, -4.0, -6), show=both)),
        (5, P(pos=(0, 1.8, -1), lean=24, twist=26, look=(-8, 4), w=((-7.2, 8.8, 2.0), (-.70, .30, .64), DN), v=CASE((1.6, 9.0, -7.6), (-.30, .34, -.89)), rf=(-4.0, 0, 5.4, 34), lf=(3.4, 0, -5.0, -6), show=both)),          # HIT: the case, down
        (7, P(pos=(0, 2.0, -1), lean=22, twist=40, look=(-20, 2), w=((-7.6, 5.0, 3.0), (-.80, -.30, .52), DN), v=CASE((-.4, 9.6, -7.0), (-.86, .30, -.40)), rf=(-4.0, 0, 5.4, 34), lf=(3.4, 0, -5.0, -6), show=both)),
        (10, P(pos=(0, 1.8, -1), lean=18, twist=-36, look=(10, 2), w=((-.6, 7.6, -7.8), (.80, .12, -.58), DN), v=CASE((6.8, 9.2, 2.4), (.62, .30, .72)), rf=(-3.4, 0, 1.6, 20), lf=(4.0, 0, 1.0, -30), show=both)),               # HIT: the long blade, across
        (12, P(pos=(0, 2.4, -1), lean=16, twist=-56, look=(24, 2), w=((2.0, 7.2, -6.4), (.95, .06, .28), DN), v=CASE((6.2, 5.0, 4.6), (.45, -.30, .84)), rf=(-3.4, 0, -2.0, 10), lf=(4.0, 0, 3.6, -40), show=both)),
        (14, P(pos=(0, 1.6, -1), yaw=20, lean=20, twist=20, look=(-10, 2), w=((-6.6, 6.0, -1.0), (-.6, -.2, .7), DN), v=CASE((3.4, 7.4, -7.6), (-.20, .10, -.97)), rf=(-3.4, 0, -4.0, 10), lf=(4.0, 0, 4.0, -40), show=both)),    # HIT: the case, across
        (16, P(pos=(0, -4, -1), air=True, yaw=140, lean=10, twist=10, look=(-20, 0), w=((-7.8, 5.4, -3.0), (-.95, .10, -.28), DN), v=CASE((7.8, 5.4, -2.0), (.95, .05, -.20)), rf=(-2.6, 3, 2.0), lf=(2.8, 1.0, -1.0), show=both)),
        (18, P(pos=(0, -6, -1), air=True, yaw=260, lean=10, twist=10, look=(-20, 0), w=((-7.8, 5.0, -3.0), (-.95, .05, -.28), DN), v=CASE((7.8, 5.0, -2.0), (.95, .0, -.20)), rf=(-2.6, 4, 2.0), lf=(2.8, 1.0, -1.0), show=both)),  # HIT: both, whirled
        (20, P(pos=(0, -9, -1), air=True, yaw=372, lean=0, twist=0, look=(0, 6), w=((-6.8, 0.6, -1.0), (-.52, -.80, .30), DN), v=CASE((6.8, .6, -1.0), (.52, -.80, .30)), rf=(-2.4, 4.4, 1.0), lf=(2.6, 5.0, -2.0), show=both)),
        (23, P(pos=(0, -8, -1), air=True, yaw=360, lean=-14, look=(0, 10), w=((-5.0, -4.6, 1.0), (-.22, -.66, .72), DN), v=CASE((5.0, -4.6, 1.0), (.22, -.66, .72)), rf=(-2.4, 5.0, 2.0), lf=(2.6, 6.0, -3.0), show=both)),
        (25, P(pos=(0, 3.6, -2), yaw=360, lean=46, look=(0, -4), w=((-3.4, 12.6, -8.4), (.18, .40, -.90), DN), v=CASE((3.6, 12.6, -8.2), (-.16, .42, -.90)), rf=(-4.2, 0, 4.6, 30), lf=(3.8, 0, -4.6, -6), show=both)),            # HIT: both, down
        (28, P(pos=(0, 4.0, -2), yaw=360, lean=48, look=(0, -4), w=((-3.4, 13.0, -8.4), (.18, .44, -.88), DN), v=CASE((3.6, 13.0, -8.2), (-.16, .46, -.88)), rf=(-4.2, 0, 4.6, 30), lf=(3.8, 0, -4.6, -6), show=both)),
        (33, P(pos=(0, .3, 0), yaw=360, lean=0, twist=-24, look=(12, 2), w=((-6.0, 3.0, -2.4), (-.22, -.62, .75), UP), v=CASE((5.6, 2.6, -2.0), (.12, -.74, .66), UP), rf=(-2.8, 0, 1.0, 16), lf=(2.8, 0, -1.0, -12), show=both)),   # both over the shoulders
        (38, P(pos=(0, .3, 0), yaw=360, lean=0, twist=-24, look=(12, 2), w=((-6.0, 3.0, -2.4), (-.22, -.62, .75), UP), v=CASE((5.6, 2.6, -2.0), (.12, -.74, .66), UP), rf=(-2.8, 0, 1.0, 16), lf=(2.8, 0, -1.0, -12), show=both)),
    ]
    clips['cross'] = [
        (0, P(pos=(0, 3.0, 0), lean=46, twist=34, look=(-10, -6), w=((-7.4, 9.0, 3.0), (-.62, .10, .78), DN), v=(6.0, 10.4, -1.0), rf=(-3.0, 0, 6.4, 20), lf=(2.6, 0, -5.0, -6))),
        (2.5, P(pos=(0, 3.0, 0), lean=46, twist=-30, look=(8, -8), w=((-.4, 9.4, -8.2), (.55, .10, -.83), DN), v=(6.6, 8.0, 3.0), rf=(-2.6, 0, -6.4, 6), lf=(2.6, 0, 6.8, -20))),                                                           # HIT
        (5, P(pos=(0, 3.4, 0), lean=40, twist=-56, look=(20, -6), w=((3.0, 9.0, -6.2), (.90, .16, .40), DN), v=(6.4, 7.6, 4.0), rf=(-3.0, 0, -6.0, 10), lf=(3.4, 0, 6.4, -30))),
        (9, P(pos=(0, 2.2, 0), lean=20, twist=-30, look=(10, 0), w=((.6, 10.0, -6.4), (.95, .24, -.10), DN), v=(6.0, 9.0, 0.0), rf=(-3.0, 0, -3.4, 12), lf=(3.4, 0, 3.4, -26)))]
    clips['pounce'] = [
        (0, P(pos=(0, 4.0, 0), lean=34, look=(0, -8), w=((-6.6, 10.0, 2.4), (-.40, .30, .86), DN), v=CASE((6.6, 9.6, 2.4), (.40, .30, .86)), rf=(-3.6, 0, 3.6, 20), lf=(3.0, 0, -3.6, -6), show=both)),
        (4, P(pos=(0, -4, 0), air=True, lean=-16, look=(0, 14), w=((-5.0, -4.6, 1.0), (-.22, -.70, .68), DN), v=CASE((5.0, -4.6, 1.0), (.22, -.70, .68)), rf=(-2.4, 5.0, 2.0), lf=(2.6, 6.0, -3.0), show=both)),
        (8, P(pos=(0, 3.6, -2), lean=46, look=(0, -4), w=((-3.4, 12.6, -8.4), (.18, .40, -.90), DN), v=CASE((3.6, 12.6, -8.2), (-.16, .42, -.90)), rf=(-4.2, 0, 4.6, 30), lf=(3.8, 0, -4.6, -6), show=both)),                            # HIT
        (14, P(pos=(0, 3.8, -2), lean=44, look=(0, -4), w=((-3.4, 12.8, -8.4), (.18, .44, -.88), DN), v=CASE((3.6, 12.8, -8.2), (-.16, .46, -.88)), rf=(-4.2, 0, 4.6, 30), lf=(3.8, 0, -4.6, -6), show=both)),
        (20, clips['idle'][0][1])]
    clips['strike'] = [
        (0, clips['idle'][0][1]),
        (3, P(pos=(0, 1.6, 0), lean=14, twist=44, look=(-20, 2), w=((-7.8, 7.0, 2.6), (-.85, -.05, .52), DN), v=(5.6, 8.0, -4.0), rf=(-3.8, 0, 3.0, 30), lf=(3.2, 0, -3.6, -6))),
        (6, P(pos=(0, 2.0, -1), lean=22, twist=-30, look=(10, 2), w=((-.4, 8.6, -8.0), (.70, .16, -.70), DN), v=(6.8, 8.4, 2.0), rf=(-3.8, 0, 3.6, 30), lf=(3.2, 0, -4.6, -6))),                                                               # HIT
        (9, P(pos=(0, 2.0, -1), lean=18, twist=-52, look=(20, 2), w=((2.8, 7.4, -6.0), (.92, .0, .38), DN), v=(6.8, 7.4, 3.0), rf=(-3.8, 0, 3.6, 30), lf=(3.2, 0, -4.6, -6))),
        (12, P(pos=(0, 1.6, -1), lean=16, twist=20, look=(-10, 2), w=((-5.6, 6.6, -6.4), (-.80, -.14, -.58), DN), v=(6.0, 9.0, 0.0), rf=(-3.8, 0, 2.6, 30), lf=(3.2, 0, -4.0, -6))),                                                           # HIT
        (16, P(pos=(0, -.6, 0), lean=-10, twist=8, look=(-4, 8), w=((-3.4, -4.8, 1.6), (-.10, -.60, .79), DN), v=('shaft', 4.0), rf=(-3.0, 0, 3.6, 24), lf=(3.0, 2.4, -3.4, -6))),
        (19, P(pos=(0, 3.4, -2), lean=40, twist=4, look=(-2, -4), w=((-1.8, 11.4, -8.8), (.05, .36, -.93), DN), v=('shaft', 4.0), rf=(-4.0, 0, 5.0, 30), lf=(3.4, 0, -5.0, -6))),                                                             # HIT
        (24, P(pos=(0, 3.4, -2), lean=38, twist=4, look=(-2, -4), w=((-1.8, 11.8, -8.6), (.05, .40, -.91), DN), v=('shaft', 4.0), rf=(-4.0, 0, 5.0, 30), lf=(3.4, 0, -5.0, -6))),
        (28, clips['idle'][0][1])]
    clips['part'] = [(t, k) for t, k in clips['cross'][:3]] + [(12, P(pos=(0, .6, 0), lean=-4, twist=-20, look=(24, 4), w=((-6.6, 10.6, -1.0), (-.30, .60, .74), DN), v=(4.4, -4.4, -4.0), rf=(-2.8, 0, 1.0, 16), lf=(2.8, 0, -1.0, -12)))]
    clips['leave'] = [(0, clips['part'][-1][1])]
    return clips


# ================================================================================================ Wu
def wu_clips():
    g = RIGS['wu']
    P = lambda **k: solve(g, **k)
    tails = [n for n in ('tail_a_1', 'tail_b_1', 'tail_c_1', *(f'hook_{i}_1' for i in range(6)))]
    HSHOW = {'horse': True, **{n: False for n in tails}}
    guard = dict(pos=(0, .5, 0), lean=4, twist=10, look=(-4, 3), w=((5.8, 10.6, -4.4), (.10, .36, -.92), DN), v=(-6.4, 10.4, -.8), rf=(-3.2, 0, -1.8, 20), lf=(3.2, 0, 1.8, -20))

    def H(hr=(0, 0), hl=(0, 0), hp=0.0, **k):
        """As a horse: his own legs the forelegs; hr/hl swing the hind legs (thigh, shank); hp pitches the barrel (+ rump up)."""
        T = Ry(math.radians(k.get('twist', 0))) @ Rx(math.radians(k.get('lean', 0))) @ Rz(math.radians(k.get('side', 0)))
        W = np.array((0, 12.0, 0))
        k['part'] = {'horse': T.T @ Rx(math.radians(hp)), 'h_thigh_r': (hr[0], 0, 0), 'h_shank_r': (hr[1], 0, 0), 'h_hoof_r': (-hr[0] * .5 - hr[1] * .6, 0, 0),
                     'h_thigh_l': (hl[0], 0, 0), 'h_shank_l': (hl[1], 0, 0), 'h_hoof_l': (-hl[0] * .5 - hl[1] * .6, 0, 0), **k.get('part', {})}
        k['move'] = {'horse': T.T @ np.array((0, 0, 1.0)) - np.array((0, 0, 1.0)), **k.get('move', {})}
        k['show'] = {**HSHOW, **k.get('show', {})}
        return solve(g, **k)
    clips = {'idle': [(0, P(**guard))]}
    clips['run'] = wave(8, lambda a: P(pos=(0, 1.0 - .7 * abs(math.sin(a)), 0), lean=24, twist=-6 * math.cos(a), look=(0, 0), w=((7.6, 9.6, 2.4), (.34, .28, .90), DN), v=(-6.0, 9.4, -2.4 - 3 * math.cos(a)),
                                              rf=step(a, 6.4, 3.4, sx=-1), lf=step(a + math.pi, 6.4, 3.4)))
    # the gallop's four beats: gathered, hind legs driving, stretched out, forelegs landing
    low = ((7.4, 9.8, 2.6), (.36, .20, .91), DN)

    def gal(q, w=low, v=(-6.4, 7.0, -5.4), **k):
        q %= 4
        r = {0: dict(pos=(0, -1.6, 0), rf=(-2.4, 6.5, -1.5, 0, 50), lf=(2.4, 7.5, -4.0, 0, 50), hr=(-46, 40), hl=(-34, 34), hp=6), 1: dict(pos=(0, -2.6, 0), rf=(-2.4, 7.5, -7.0, 0, 30), lf=(2.4, 6.5, -8.6, 0, 20), hr=(14, 12), hl=(-6, 20), hp=-9),
             2: dict(pos=(0, -1.2, 0), rf=(-2.4, 4.4, -9.4, 0, -10), lf=(2.4, 2.8, -7.6, 0, -10), hr=(52, 14), hl=(42, 16), hp=-3), 3: dict(pos=(0, .4, 0), rf=(-2.4, 0, -2.0, 0, 0), lf=(2.4, .2, 3.4, 0, 20), hr=(20, 44), hl=(8, 52), hp=9)}[q]
        return H(**{**dict(lean=26, look=(0, -2), w=w, v=v), **r, **k})
    spin = lambda a, **k: dict(w=((3.4, -6.4, -3.0), (math.sin(a), -.06, -math.cos(a)), DN), v=(-6.2, 8.0, -4.0), lean=6, look=(0, 4), **k)
    clips['s3'] = [
        (0, gal(1, **spin(0))), (1, gal(2, **spin(2.1))), (2, gal(3, **spin(4.2))), (3, gal(0, **spin(6.28))),                                     # out of the smoke at a gallop, the guandao whirled overhead
        (4, gal(1, w=((7.0, 3.0, 3.4), (.60, -.30, .74), DN))),
        (5, gal(2, twist=-20)),
        (6, gal(3, twist=22, w=((5.6, 11.4, -5.6), (.78, .22, -.58), DN))),                                                                      # HIT: through them
        (7.5, gal(0, twist=40, w=((-1.6, 9.4, -7.6), (-.70, -.10, -.70), DN), v=(-6.6, 6.0, 2.0))),
        (9, gal(3, lean=8, twist=20, w=((1.0, 3.0, -8.0), (-.30, -.90, -.30), (0, 0, -1)), v=(-6.0, 9.0, -3.0))),
        (12, H(pos=(0, .4, 0), lean=2, look=(0, 4), w=((5.6, 2.2, -5.4), (.10, -.99, .06), (0, 0, -1)), v=('shaft', 6.0), rf=(-2.6, 0, -2.0), lf=(2.6, 0, .6), hr=(-20, 30), hl=(-14, 24), hp=4)),                     # turned, the blade stood up
        (15, H(pos=(0, -7.0, 2), pitch=-26, lean=-8, look=(0, 14), w=((4.6, -5.0, 1.0), (.14, -.78, .61), DN), v=('shaft', 6.0), air=True, rf=(-2.4, 8.0, -6.4, 0, 60), lf=(2.4, 6.4, -7.6, 0, 60), hr=(34, 6), hl=(24, 10), hp=-6)),   # reared
        (18, H(pos=(0, -11.0, 0), pitch=-10, lean=-14, look=(0, 16), w=((4.4, -6.0, 2.0), (.16, -.60, .78), DN), v=('shaft', 6.0), air=True, rf=(-2.4, 8.0, -7.0, 0, 50), lf=(2.4, 7.0, -8.6, 0, 50), hr=(60, 6), hl=(50, 6), hp=2)),
        (20, H(pos=(0, 1.0, -1), lean=34, look=(0, -6), w=((4.2, 12.0, -7.4), (-.06, .42, -.91), DN), v=('shaft', 6.0), rf=(-2.8, 0, -4.4), lf=(2.8, 0, -2.4), hr=(20, 30), hl=(34, 20), hp=12)),                          # HIT: down with all four hooves
        (23, H(pos=(0, 2.2, -1), lean=36, look=(0, -6), w=((4.2, 12.6, -7.2), (-.06, .46, -.89), DN), v=('shaft', 6.0), rf=(-2.8, 0, -4.4), lf=(2.8, 0, -2.4), hr=(-10, 30), hl=(4, 26), hp=2)),
        (26, H(pos=(0, .4, 0), lean=2, twist=-34, look=(16, 2), w=((7.2, 1.6, 2.6), (.42, -.72, .55), DN), v=(-6.4, 7.4, -5.0), rf=(-2.8, 0, -1.4), lf=(2.8, 0, 1.4), hr=(-26, 40), hl=(-18, 32), hp=4)),
        (28, gal(1, twist=-34, w=((7.4, 5.0, 3.0), (.72, -.10, .69), DN))),
        (29, gal(2, twist=-10, w=((8.0, 9.2, -2.4), (.98, .18, .05), DN))),
        (30, gal(3, twist=20, w=((5.0, 10.6, -6.4), (.52, .20, -.83), DN))),                                                            # HIT: back through
        (31.5, gal(0, twist=46, w=((-2.2, 8.6, -7.2), (-.84, .02, -.54), DN), v=(-6.8, 6.4, 1.0))),
        (34, H(pos=(0, .8, 0), lean=10, twist=30, look=(-10, 2), w=((-1.4, 9.4, -7.0), (-.92, .16, -.34), DN), v=(-6.8, 8.4, 0.0), rf=(-2.6, 0, -4.0), lf=(2.6, 0, .4), hr=(-24, 40), hl=(-10, 30), hp=4)),
        (37, P(pos=(0, 2.0, 0), lean=16, twist=20, look=(-8, 0), w=((3.6, 10.4, -6.4), (-.3, .34, -.89), DN), v=(-6.6, 9.6, -1.0), rf=(-3.4, 0, -3.4, 14), lf=(3.4, 0, 3.0, -20))),
        (42, P(**guard))]
    clips['cross'] = [
        (0, gal(1, twist=-34, w=((7.4, 6.0, 3.0), (.70, -.06, .71), DN))),
        (1.2, gal(2, twist=-10, w=((8.0, 9.2, -2.0), (.98, .18, .05), DN))),
        (2.5, gal(3, twist=20, w=((5.0, 10.6, -6.4), (.52, .20, -.83), DN))),                                                                     # HIT
        (4, gal(0, twist=46, w=((-2.2, 8.6, -7.2), (-.84, .02, -.54), DN), v=(-6.8, 6.4, 1.0))),
        (5.5, gal(2, twist=30, w=((-2.2, 8.6, -7.0), (-.90, .06, -.42), DN), v=(-6.8, 7.4, 0.0))),
        (7, gal(3, twist=20, lean=14, w=((2.6, 9.0, -7.0), (-.60, .16, -.78), DN))),
        (9, H(pos=(0, .6, 0), lean=8, twist=0, look=(0, 2), w=((6.0, 9.0, -4.4), (.20, .20, -.96), DN), v=(-6.6, 8.4, -2.0), rf=(-2.6, 0, -3.0), lf=(2.6, 0, .6), hr=(-20, 36), hl=(-8, 26), hp=4))]
    s = clips['s3']
    clips['pounce'] = [(0, s[9][1]), (3, s[10][1]), (5.5, s[11][1]), (8, s[12][1]), (13, s[13][1]), (19, clips['idle'][0][1])]                                                                 # HIT at 8
    clips['strike'] = [
        (0, clips['idle'][0][1]),
        (3, P(pos=(0, 1.4, 0), lean=8, twist=-46, look=(24, 2), w=((7.8, 7.4, 3.0), (.76, .10, .64), DN), v=(-6.2, 7.0, -4.6), rf=(-3.4, 0, -3.8, 10), lf=(3.6, 0, 3.4, -30))),
        (6, P(pos=(0, 1.8, -1), lean=20, twist=26, look=(-10, 2), w=((3.0, 9.6, -7.4), (-.40, .20, -.89), DN), v=(-6.8, 8.4, 1.0), rf=(-3.4, 0, -4.6, 10), lf=(3.6, 0, 3.8, -30))),                                                      # HIT
        (8, P(pos=(0, 1.8, -1), lean=16, twist=48, look=(-22, 2), w=((-2.4, 8.4, -7.0), (-.96, .10, -.10), DN), v=(-6.8, 7.4, 2.4), rf=(-3.4, 0, -4.6, 10), lf=(3.6, 0, 3.8, -30))),
        (11, P(pos=(0, 1.0, -1), yaw=-170, lean=4, twist=30, look=(-10, 2), w=((3.6, 6.0, -7.2), (.2, .0, -.98), DN), v=(-6.8, 7.4, 0), rf=(-3.0, 0, -1.4, 10), lf=(3.2, 0, 1.6, -30))),
        (13, P(pos=(0, 1.8, -1), yaw=-340, lean=18, twist=10, look=(0, 2), w=((4.6, 9.8, -6.8), (-.10, .24, -.96), DN), v=(-6.8, 7.4, 0), rf=(-3.4, 0, -4.4, 10), lf=(3.6, 0, 3.6, -30))),                                               # HIT: whirled right round
        (17, P(pos=(0, -.6, 0), yaw=-360, lean=-10, twist=-6, look=(2, 8), w=((4.6, -4.6, .8), (.10, -.72, .69), DN), v=('shaft', 6.0), rf=(-3.0, 3.4, -4.0, 4, 20), lf=(3.2, 0, 3.0, -20))),
        (20, P(pos=(0, 3.0, -2), yaw=-360, lean=34, twist=0, look=(0, -4), w=((3.6, 11.6, -7.8), (-.06, .34, -.94), DN), v=('shaft', 6.0), rf=(-3.2, 0, -5.4, 4), lf=(3.4, 0, 4.4, -24))),                                              # HIT
        (25, P(pos=(0, 3.2, -2), yaw=-360, lean=32, twist=0, look=(0, -4), w=((3.6, 12.0, -7.6), (-.06, .38, -.92), DN), v=('shaft', 6.0), rf=(-3.2, 0, -5.4, 4), lf=(3.4, 0, 4.4, -24))),
        (30, P(**{**guard, 'yaw': -360}))]
    clips['part'] = clips['cross'][:5] + [(12, gal(1, lean=20))]
    clips['leave'] = [(0, P(**{**guard, 'lean': -4}))]
    return clips


# ================================================================================================ You
def you_clips():
    g, bare = RIGS['you'], Rig('you', ya, 'left', 'lit', 4.1, 1.1, 'blood', 1.0, None, None, 0)
    DRAWN = {'blade': False, 'lit': True}
    TWO = {**DRAWN, 'blood': True}
    WING = {'wing_r': True, 'wing_l': True}
    P = lambda **k: solve(g, **k)
    D = lambda **k: solve(bare, **{**k, 'show': {**DRAWN, **k.get('show', {})}})
    B = lambda **k: solve(bare, **{**k, 'show': {**TWO, **k.get('show', {})}})
    guard = dict(pos=(0, .4, 0), lean=4, twist=-12, look=(8, 4), w=((6.6, 2.4, -4.6), (-.28, -.24, .93), UP), v=(-6.6, 10.6, -1.4), rf=(-3.4, 0, -1.2, 24), lf=(3.2, 0, 1.4, -20))
    shoulder = guard['w']
    spread = lambda up, back: {'wing_r': (0, back, up), 'wing_l': (0, -back, -up)}
    clips = {'idle': [(0, P(**guard))]}
    clips['run'] = wave(8, lambda a: P(pos=(0, .8 - .8 * abs(math.sin(a)), 0), lean=36, twist=-6 * math.cos(a), look=(0, -4), w=((7.4, 9.0, 3.4), (.26, .10, .96), DN), v=(-6.8, 8.8, 3.4),
                                              rf=step(a, 7.0, 4.0, sx=-1), lf=step(a + math.pi, 7.0, 4.0)))
    ww = lambda up, back, **k: dict(show={**k.pop('show', {}), **WING}, part=spread(up, back), **k)
    clips['s3'] = [
        (0, P(pos=(0, -84, 8), air=True, pitch=20, lean=10, look=(0, -20), w=shoulder, v=(-7.4, 6.0, 2.0), rf=(-2.8, 3, 4), lf=(3.0, 1, 5), **ww(-30, 10))),                    # out of the sky, wings up
        (3, P(pos=(0, -34, 4), air=True, pitch=0, lean=10, look=(0, -14), w=shoulder, v=(-7.6, 5.0, 1.0), rf=(-3.0, 2, -2), lf=(3.2, 1, 0), **ww(16, 6))),
        (6, P(pos=(0, 3.4, 0), lean=26, look=(0, -6), w=shoulder, v=(-6.0, 13.0, -5.6), rf=(-5.4, 0, -5.4, 24), lf=(5.0, 0, 6.0, -24), **ww(30, 50))),                              # lands
        (8, D(pos=(0, 2.0, 0), lean=10, twist=40, look=(-20, 2), w=((-1.6, 6.0, -6.6), (-.86, -.20, -.40), DN), v=(-6.0, 11.0, -3.0), rf=(-4.4, 0, -4.4, 24), lf=(4.6, 0, 4.4, -24))),
        (10, D(pos=(0, 1.8, -1), lean=16, twist=-26, look=(12, 2), w=((7.0, 8.8, -5.4), (.80, .20, -.56), DN), v=(-6.8, 10.0, 1.0), rf=(-4.4, 0, -5.0, 24), lf=(4.6, 0, 4.4, -24))),    # HIT: drawn, burning
        (12, D(pos=(0, .8, 0), lean=0, twist=-30, look=(16, 4), w=((7.6, 9.4, -2.2), (.93, .34, -.10), DN), v=(-7.0, 11.2, 1.6), rf=(-3.4, 0, -2.4, 24), lf=(3.6, 0, 2.4, -24))),
        (14, B(pos=(0, .8, 0), lean=2, twist=10, look=(-4, 4), w=((7.6, 9.4, -2.2), (.93, .34, -.10), DN), v=((-7.2, 10.6, -1.0), (-.72, .62, .30), DN), rf=(-3.4, 0, -2.4, 24), lf=(3.6, 0, 2.4, -24))),       # the blood drawn out into a second blade
        (17, B(pos=(0, 5.0, 0), lean=56, twist=10, look=(-4, -10), w=((6.6, 7.6, 4.4), (.42, -.36, .83), DN), v=((-6.8, 7.0, 4.0), (-.52, -.24, .82), DN), rf=(-6.4, 0, -6.0, 24), lf=(6.0, 0, 7.0, -24), **ww(-26, 6))),   # crouched, wings burst
        (18.5, B(pos=(0, 3.0, 0), lean=62, twist=-30, look=(8, -14), w=((7.6, 8.0, -2.8), (.90, .10, -.42), DN), v=((-7.0, 8.0, 3.6), (-.50, .10, .86), DN), rf=(-4.4, 0, -7.0, 10), lf=(3.6, 0, 8.0, -14), **ww(20, 60))),      # HIT
        (20.5, B(pos=(0, 3.0, 0), lean=52, twist=36, look=(-10, -10), w=((7.6, 8.0, 3.0), (.50, -.30, .81), DN), v=((-3.0, 8.4, -7.6), (-.10, .10, -.99), DN), rf=(-4.0, 0, -3.0, 10), lf=(4.0, 0, 5.0, -14), show={})),
        (22.5, B(pos=(0, 3.0, 0), lean=62, twist=36, look=(-10, -14), w=((7.0, 8.0, 3.8), (.42, .10, .90), DN), v=((.6, 9.0, -7.8), (.80, .10, -.58), DN), rf=(-3.6, 0, 8.0, 10), lf=(4.0, 0, -7.0, -14), **ww(20, 60))),          # HIT
        (24.5, B(pos=(0, -3, 0), air=True, lean=40, twist=10, yaw=30, look=(-10, -6), w=((6.8, 0.6, 1.4), (.50, -.80, .34), DN), v=((-6.8, 4.0, 3.0), (-.60, -.20, .77), DN), rf=(-3.0, 4, 3), lf=(3.0, 1.0, 5), **ww(-30, 10))),
        (26.5, B(pos=(0, 2.4, 0), lean=60, twist=-34, yaw=0, look=(10, -14), w=((3.0, 10.6, -8.0), (-.44, .34, -.83), DN), v=((-7.0, 8.0, 3.6), (-.50, .10, .86), DN), rf=(-4.4, 0, -7.0, 10), lf=(3.6, 0, 8.0, -14), **ww(24, 60))),   # HIT
        (28, B(pos=(0, -4, 0), air=True, yaw=120, lean=24, look=(0, 0), w=((7.8, 5.6, -2.0), (.95, .05, -.30), DN), v=((-7.8, 5.6, -2.0), (-.95, .05, -.30), DN), rf=(-3.0, 3, 2), lf=(3.0, 1.0, 3), **ww(0, 20))),
        (29.3, B(pos=(0, -4, 0), air=True, yaw=240, lean=28, look=(0, 0), w=((7.8, 5.8, -2.2), (.93, .07, -.36), DN), v=((-7.8, 5.8, -2.2), (-.93, .07, -.36), DN), rf=(-3.0, 3, 2), lf=(3.0, 1.0, 3), **ww(4, 26))),
        (30.5, B(pos=(0, -2, 0), air=True, yaw=360, lean=30, look=(0, -4), w=((7.8, 6.6, -2.4), (.90, .10, -.42), DN), v=((-7.8, 6.6, -2.4), (-.90, .10, -.42), DN), rf=(-3.0, 2, 3), lf=(3.0, .6, 4), **ww(10, 40))),                  # HIT: both, whirled
        (33, B(pos=(0, -13, 0), air=True, yaw=360, lean=-12, look=(0, 14), w=((6.8, 6.0, 3.4), (.40, .20, .89), DN), v=((-4.4, -5.2, .4), (-.10, -.80, .59), DN), rf=(-3.0, 5, -3), lf=(3.0, 1.0, 4), **ww(-34, 4))),
        (35, B(pos=(0, 4.0, -2), yaw=360, lean=50, twist=16, look=(-6, -8), w=((7.0, 7.0, 4.0), (.44, -.20, .88), DN), v=((-2.6, 13.0, -8.0), (.10, .50, -.86), DN), rf=(-5.6, 0, -6.4, 14), lf=(5.0, 0, 7.4, -20), **ww(34, 40))),      # HIT: the blood blade, down
        (38, B(pos=(0, 4.4, -2), yaw=360, lean=46, twist=30, look=(-12, -6), w=((7.4, 5.0, 3.4), (.50, -.50, .70), DN), v=((-3.4, 13.0, -7.6), (-.30, .56, -.77), DN), rf=(-5.6, 0, -6.4, 14), lf=(5.0, 0, 7.4, -20), show={})),
        (41, D(pos=(0, 1.6, 0), yaw=360, lean=12, twist=-10, look=(6, 0), w=((7.6, 8.4, -1.4), (.80, .30, -.52), DN), v=(-6.8, 10.8, -1.0), rf=(-4.0, 0, -2.4, 24), lf=(3.8, 0, 3.0, -20))),
        (46, P(**{**guard, 'yaw': 360}))]
    clips['cross'] = [
        (0, B(pos=(0, 4.0, 0), lean=58, twist=30, look=(-10, -12), w=((7.0, 7.6, 4.0), (.42, -.20, .88), DN), v=((-6.8, 7.0, 4.0), (-.52, -.24, .82), DN), rf=(-4.4, 0, -6.0, 10), lf=(4.0, 0, 7.4, -14), **ww(-24, 8))),
        (2.5, B(pos=(0, 3.0, 0), lean=62, twist=-34, look=(10, -14), w=((3.6, 9.6, -8.0), (.30, .12, -.94), DN), v=((-7.0, 8.0, 3.6), (-.50, .10, .86), DN), rf=(-4.4, 0, -7.0, 10), lf=(3.6, 0, 8.0, -14), **ww(20, 60))),                    # HIT
        (5, B(pos=(0, 3.0, 0), lean=54, twist=20, look=(-6, -10), w=((7.6, 8.0, -1.0), (.96, .10, .20), DN), v=((-3.0, 8.6, -7.6), (.30, .10, -.95), DN), rf=(-3.6, 0, 6.4, 10), lf=(4.0, 0, -6.0, -14), **ww(10, 60))),
        (9, B(pos=(0, 2.4, 0), lean=26, twist=10, look=(-4, -4), w=((7.4, 9.4, -2.0), (.86, .30, -.40), DN), v=((-7.2, 9.8, -1.6), (-.78, .44, -.44), DN), rf=(-4.4, 0, -3.4, 20), lf=(4.0, 0, 4.0, -20)))]
    s = dict((t, k) for t, k in clips['s3'])
    un = lambda p: {**p, 'root': p['root']}
    clips['pounce'] = [(0, clips['cross'][0][1]), (4.5, un(s[33])), (8, un(s[35])), (13, un(s[38])), (19, clips['idle'][0][1])]                                                                                                       # HIT at 8
    clips['strike'] = [
        (0, clips['idle'][0][1]),
        (3, P(pos=(0, 1.0, 0), lean=-6, twist=-20, look=(12, 6), w=((5.4, -3.6, 1.0), (.16, -.64, .75), DN), v=(-6.8, 8.4, -4.0), rf=(-3.6, 1.6, -3.6, 20), lf=(3.6, 0, 3.0, -20))),
        (6, P(pos=(0, 2.4, -1), lean=34, twist=16, look=(-6, -4), w=((2.4, 11.0, -8.2), (-.20, .40, -.89), DN), v=(-6.8, 8.8, 2.4), rf=(-4.6, 0, -5.6, 20), lf=(4.2, 0, 5.0, -20))),                                                                   # HIT
        (9, P(pos=(0, .6, -1), lean=-16, twist=20, look=(-6, 6), w=((6.6, 9.8, 1.0), (.70, .40, .60), DN), v=(-7.0, 7.0, -2.0), rf=(-2.6, 9.0, -7.0, 0, -60), lf=(3.0, 0, 1.4, -20))),
        (12, P(pos=(0, 1.0, -1), lean=10, twist=-10, look=(4, 2), w=((7.2, 9.0, 2.4), (.70, .20, .69), DN), v=(-6.8, 7.4, -4.0), rf=(-2.6, 7.6, -9.6, 0, -40), lf=(3.0, 0, 3.0, -20))),                                                                 # HIT: a talon
        (15, P(pos=(0, 1.6, 0), lean=12, twist=-48, look=(24, 2), w=((7.8, 7.0, 3.0), (.70, .05, .71), DN), v=(-6.0, 7.8, -5.0), rf=(-4.4, 0, -4.0, 20), lf=(4.0, 0, 4.0, -20))),
        (18, P(pos=(0, 2.6, -1), lean=26, twist=30, look=(-12, 0), w=((.8, 8.8, -7.8), (-.70, .16, -.70), DN), v=(-7.0, 8.0, 2.8), rf=(-4.8, 0, -5.8, 20), lf=(4.4, 0, 5.4, -20))),                                                                      # HIT
        (23, P(pos=(0, 2.4, -1), lean=20, twist=44, look=(-20, 0), w=((-1.6, 8.0, -7.0), (-.96, .14, -.22), DN), v=(-7.0, 8.0, 2.8), rf=(-4.8, 0, -5.8, 20), lf=(4.4, 0, 5.4, -20))),
        (28, clips['idle'][0][1])]
    clips['part'] = clips['cross'][:3] + [(12, B(pos=(0, -30, 0), air=True, lean=10, look=(0, 0), w=((7.2, 7.0, 2.0), (.60, .30, .74), DN), v=((-7.2, 7.0, 2.0), (-.60, .30, .74), DN), rf=(-3.0, 2, 4), lf=(3.0, 1.0, 5), **ww(-20, 6)))]
    clips['leave'] = [(0, P(**{**guard, 'lean': -4}))]
    return clips


# ================================================================================================ Si
def si_clips():
    g = RIGS['si']
    N = si.LINKS

    def P(out=0.0, sag=(0, 0), wob=0.0, **k):
        """out: how far the spear's head has flown off on its chain; sag: the chain's belly (x, y); wob: a snake's wave in it."""
        if out > 0:
            at = lambda t: np.array((sag[0] * math.sin(math.pi * t) + wob * math.sin(t * 4 * math.pi) * math.sin(math.pi * t), sag[1] * math.sin(math.pi * t), -out * t))
            mv, tn = {'spear_head': (0, 0, -out)}, {}
            for i in range(N):
                t = (i + 1) / N
                d = at(min(1, t)) - at(t - 1 / N)                       # each link lies back along the chain from its own end
                mv[f'link_{i}'] = at(t) - np.array((0, 0, .6))
                tn[f'link_{i}'] = along(d, (0, 1, 0))
            k['move'], k['part'] = {**mv, **k.get('move', {})}, {**tn, **k.get('part', {})}
        return solve(g, **k)
    guard = dict(pos=(0, 0, 0), lean=2, twist=8, look=(-4, 3), w=((8.6, 6.0, -5.0), (.10, -.99, -.06), (1, 0, 0)), v=(-6.4, 10.8, -.6), rf=(-2.8, 0, -.6, 18), lf=(2.8, 0, .6, -18))
    clips = {'idle': [(0, P(**guard))]}
    clips['run'] = wave(8, lambda a: P(pos=(0, 1.0 - .4 * abs(math.sin(a)), 0), lean=36, twist=-4 * math.cos(a), look=(0, -6), side=0, w=((7.6, 8.8, 3.4), (.16, .02, .98), (1, 0, 0)), v=(-6.4, 9.0, -1.0),
                                              rf=step(a, 5.0, 1.8, sx=-1), lf=step(a + math.pi, 5.0, 1.8)))
    spin = lambda a, **k: P(**{**dict(w=((3.4, -6.6, -3.2), (math.sin(a), -.05, -math.cos(a)), (0, 1, 0)), v=(-6.0, 7.0, -4.4), lean=4, look=(0, 4), rf=(-3.2, 0, -1.6, 18), lf=(3.2, 0, 1.6, -18)), **k})
    coil = lambda **k: P(**{**dict(pos=(0, 5.0, 1), lean=30, twist=-36, look=(18, -6), w=((7.8, 5.0, 3.0), (-.10, .06, -.99), (1, 0, 0)), v=(-3.0, 8.0, -7.0), rf=(-6.6, 0, -5.6, 10), lf=(6.0, 0, 6.6, -24)), **k})
    lash = lambda out, x, y, **k: P(**{**dict(out=out, pos=(0, 4.6, -2), lean=40, twist=30, look=(-10, -8), w=((4.6, 8.0, -8.0), (x, y, -1), (1, 0, 0)), v=(-6.8, 7.6, 3.4), rf=(-6.6, 0, -6.4, 10), lf=(6.0, 0, 7.4, -24)), **k})
    clips['s3'] = [
        (0, P(pos=(0, 46, 0), air=True, yaw=-200, lean=0, look=(0, 0), w=((7.6, 5.4, -4.0), (.10, -.99, .06), (1, 0, 0)), v=(-5.4, 9.8, -3.0))),                               # up out of his own shadow, turning
        (5, P(pos=(0, 6, 0), air=True, yaw=-40, lean=6, look=(0, 0), w=((7.6, 3.4, -4.0), (.20, -.97, -.06), (1, 0, 0)), v=(-5.4, 9.8, -3.0))),
        (7, spin(-2.4, pos=(0, 1, 0))), (8, spin(-.6)), (9, spin(1.2)),
        (10, spin(3.0, twist=14, w=((3.4, -5.6, -4.2), (-.2, .10, -.98), (0, 1, 0)))),                                                                                             # HIT: whirled overhead
        (11.2, spin(5.0)), (12.4, coil(out=6)),
        (14, lash(58, .02, .02)),                                                                                                                                                  # HIT: the head flies
        (16, lash(26, .10, -.05, sag=(3, 5), wob=2.0, twist=10)),
        (17, coil(out=5, twist=-30)),
        (18.5, lash(60, -.10, .10)),                                                                                                                                               # HIT
        (20.5, lash(24, -.20, -.10, sag=(-3, 6), wob=2.5, twist=6)),
        (21.5, coil(out=5, twist=-20, w=((7.6, 1.0, 2.0), (-.04, .12, -.99), (1, 0, 0)))),
        (23, lash(62, .08, .06)),                                                                                                                                                  # HIT
        (25, P(out=40, sag=(8, 2), pos=(0, 2.4, 0), lean=14, twist=-40, look=(20, 0), w=((8.0, 5.4, .6), (.96, -.06, .10), (0, 1, 0)), v=(-5.0, 7.8, -6.0), rf=(-5.0, 0, -4.0, 14), lf=(5.0, 0, 4.6, -24))),
        (27, P(out=46, sag=(10, 0), pos=(0, 2.4, 0), lean=16, twist=10, look=(-4, 0), w=((5.0, 7.0, -7.4), (.04, .02, -1), (0, 1, 0)), v=(-6.8, 7.0, -1.0), rf=(-5.0, 0, -4.0, 14), lf=(5.0, 0, 4.6, -24))),        # HIT: the whole length swept round
        (29, P(out=30, sag=(10, -2), pos=(0, 1.6, 0), lean=8, twist=44, look=(-22, 0), w=((-1.0, 5.4, -7.4), (-.97, -.10, -.10), (0, 1, 0)), v=(-7.0, 6.6, 2.0), rf=(-4.4, 0, -3.0, 14), lf=(4.4, 0, 3.6, -24))),
        (31, P(pos=(0, -1, 0), lean=-10, twist=-6, look=(2, 10), w=((4.8, -6.2, 1.0), (.10, -.60, .79), (1, 0, 0)), v=('shaft', 6.0), rf=(-3.4, 0, -2.4, 14), lf=(3.6, 0, 2.6, -24))),
        (33, P(out=30, sag=(0, -7), pos=(0, 4.0, -2), lean=40, twist=6, look=(-2, -8), w=((3.6, 9.6, -8.2), (0, .26, -.97), (1, 0, 0)), v=('shaft', 6.0), rf=(-6.0, 0, -6.0, 10), lf=(5.6, 0, 6.6, -24))),        # HIT: down, over the top
        (36, P(out=10, sag=(0, 2), pos=(0, 3.6, -1), lean=30, twist=6, look=(-2, -6), w=((4.6, 9.4, -7.6), (0, .20, -.98), (1, 0, 0)), v=('shaft', 6.0), rf=(-5.4, 0, -5.0, 10), lf=(5.0, 0, 5.6, -24))),
        (40, P(pos=(0, 1.2, 0), lean=18, twist=8, look=(-6, -2), w=((8.4, 7.0, -4.6), (.04, -1, -.02), (1, 0, 0)), v=(-6.0, 9.6, -3.4), rf=(-3.2, 0, -1.4, 18), lf=(3.2, 0, 1.4, -18))),                              # planted
        (46, P(**guard))]
    clips['cross'] = [
        (0, coil()), (2.5, lash(56, 0, .04)), (4.5, lash(26, .12, -.04, sag=(4, 5), wob=2.0)), (6, coil(out=4)),                                                                                                             # HIT at 2.5
        (10, P(pos=(0, 2.0, 0), lean=14, twist=-10, look=(6, 0), w=((7.6, 6.6, -2.0), (.20, -.30, -.93), (1, 0, 0)), v=(-5.6, 9.0, -4.0), rf=(-4.0, 0, -3.0, 14), lf=(4.0, 0, 3.0, -24)))]
    s = dict((t, k) for t, k in clips['s3'])
    clips['pounce'] = [(0, coil()), (3, spin(0)), (5, s[31]), (8, s[33]), (13, s[36]), (19, clips['idle'][0][1])]                                                                                                               # HIT at 8
    clips['strike'] = [
        (0, clips['idle'][0][1]), (3, coil()),
        (6, lash(16, .0, .06)),                                                                                                                                                    # HIT
        (9, P(pos=(0, 1.6, 0), lean=10, twist=-46, look=(24, 0), w=((8.0, 6.4, 1.4), (.96, .02, .26), (0, 1, 0)), v=(-5.4, 7.8, -5.4), rf=(-4.4, 0, -3.4, 14), lf=(4.4, 0, 3.8, -24))),
        (12, P(out=10, sag=(4, 0), pos=(0, 2.0, -1), lean=18, twist=20, look=(-8, 0), w=((3.6, 8.0, -7.6), (-.34, .10, -.93), (0, 1, 0)), v=(-6.8, 7.6, 1.0), rf=(-4.8, 0, -4.4, 14), lf=(4.6, 0, 4.6, -24))),            # HIT
        (15, s[31]), (18, P(out=8, sag=(0, -3), pos=(0, 3.6, -2), lean=36, twist=6, look=(-2, -6), w=((3.6, 9.8, -8.0), (0, .28, -.96), (1, 0, 0)), v=('shaft', 6.0), rf=(-5.8, 0, -5.6, 10), lf=(5.4, 0, 6.2, -24))),        # HIT
        (23, s[36]), (28, clips['idle'][0][1])]
    # the Carve's cutscene with him (identity/CarveScene): from where he stands, the chain by turns with the guandao; at 46 it's round them, 50 to 62 taut, then torn down
    taut = lambda y, **k: P(**{**dict(out=44, sag=(0, 9), pos=(0, 3.4, 0), lean=-4, twist=18, look=(-6, 6), w=((5.0, y, -7.4), (0, -.10, -1), (1, 0, 0)), v=('shaft', 6.0), rf=(-5.4, 0, -4.6, 12), lf=(5.2, 0, 4.8, -24)), **k})
    r = [k for _, k in clips['run']]
    clips['scene'] = [
        (0, clips['idle'][0][1]), (3, r[2]), (5, r[4]), (7, r[6]), (11, clips['idle'][0][1]), (13, spin(-2.4)), (14.5, spin(-.4)), (16, spin(1.6)), (17.5, spin(3.4)), (19, coil(out=6)),
        (21, lash(56, 0, .04)), (22.5, lash(26, .12, -.04, sag=(4, 5), wob=2.0)), (25, coil(out=5)), (28, lash(56, -.10, .10)), (29.5, lash(24, -.20, -.10, sag=(-3, 6), wob=2.5, twist=6)),
        (31, coil(out=5, twist=-20, w=((7.6, 1.0, 2.0), (-.04, .12, -.99), (1, 0, 0)))), (33, lash(56, .08, .06)), (34.2, lash(26, .10, -.05, sag=(3, 5), wob=2.0, twist=10)), (35.2, coil(out=5)),
        (37, lash(56, .02, .02)), (38.2, lash(24, -.20, -.10, sag=(-3, 6), wob=2.5, twist=6)), (39.2, coil(out=5, twist=-20)), (41, lash(56, -.06, .10)), (42.4, lash(26, .12, -.04, sag=(4, 5), wob=2.0)),
        (43.8, coil(out=4)), (46, lash(50, 0, 0)), (50, taut(7.0)), (56, taut(6.4, lean=-7)), (62, taut(6.0, lean=-10)),
        (63.8, P(out=34, sag=(0, -14), pos=(0, 0, 0), lean=-14, twist=0, look=(0, 12), w=((4.8, -5.8, 0.6), (.04, -.46, -.88), (1, 0, 0)), v=('shaft', 6.0), rf=(-4.4, 0, -3.4, 14), lf=(4.4, 0, 3.6, -24))),
        (66, lash(56, 0, .10, pos=(0, 5.4, -2), lean=46)), (72, lash(50, 0, .14, pos=(0, 5.4, -2), lean=44, sag=(0, 2)))]
    clips['part'] = clips['cross'][:3] + [(7, coil(out=4)), (12, P(pos=(0, 40, 0), air=True, yaw=160, lean=10, look=(0, 0), w=((7.6, 5.4, -4.0), (.10, -.99, .06), (1, 0, 0)), v=(-5.4, 9.8, -3.0)))]
    clips['scene'] += [(76, s[36]), (81, s[40]), (87, clips['idle'][0][1])]
    clips['leave'] = [(0, P(**{**guard, 'lean': -4}))]
    return clips


CLIPS = {'mao': mao_clips, 'wu': wu_clips, 'you': you_clips, 'si': si_clips}


def scene_wu(c):
    """Wu's: a gallop round to your side, ridden through twice beside you, on round to the far side, swept from there, reared, down on them (HITs at 18, 30, 44, 48, 72)."""
    s, idle = [k for _, k in c['s3']], c['idle'][0][1]
    whirl = s[:4]                                       # (the gallop's four beats, the guandao whirled overhead)
    out = [(0, idle)] + [(1.5 + 1.5 * i, whirl[i % 4]) for i in range(6)]
    out += [(11, s[9]), (13, s[9]), (14.3, whirl[1]), (15.3, whirl[2]), (16.2, s[4]), (17, s[5]), (18, s[6]), (19.5, s[7]), (21, s[8]), (24, s[9]), (26, s[15]), (28, s[16]), (30, s[17]), (31.5, s[18])]
    out += [(33 + 1.4 * i, whirl[i % 4]) for i in range(5)]
    out += [(40.6, s[8]), (42.3, s[14]), (44, s[17]), (45.6, s[19]), (46.6, s[14]), (48, s[17]), (50, s[19]), (54, s[14]), (57, s[9]), (61, s[9]), (64, s[10]), (66.5, s[10]), (68, whirl[2]), (69.5, s[11]),
            (72, s[12]), (79, s[13]), (86, s[14]), (91, s[20]), (95, idle)]
    return out


def scene_you(c):
    """You's: on the wing round to your side, in with you as one whirl, the burning by turns from their own side, up, and past you through them (HITs at 22, 26, 30, 34, 40, 45, 47.5, 50, 68)."""
    s, idle, cross = dict(c['s3']), c['idle'][0][1], c['cross']
    out = [(0, idle), (3, s[33]), (6.5, s[24.5]), (10, s[17]), (14, s[17]), (15.5, s[18.5])]
    out += [(18 + 4 * i + d, s[t]) for i in range(4) for d, t in ((0, 28), (1.33, 29.3), (2.66, 30.5))]
    out += [(34, s[28]), (35.3, s[29.3]), (36.6, s[30.5]), (38.4, s[20.5]), (40, s[22.5]), (42.6, s[24.5]), (45, s[26.5]), (46.2, s[20.5]), (47.5, s[22.5]), (48.8, s[24.5]), (50, s[26.5]),
            (53, s[24.5]), (57, s[14]), (60.5, s[33]), (64.5, s[17]), (66, cross[0][1]), (68, cross[1][1]), (70, cross[2][1]), (75, cross[3][1]), (83, s[41]), (93, idle)]
    return out


def scene(clips):
    """Mao's part in the Carve's cutscene, on identity/CarveScene's script (HITs at 22, 34, 43, then 54, 58, 62, and 88): made of the moves
    they have, retimed."""
    idle, run, cross, strike, pounce = clips['idle'][0][1], clips['run'], clips['cross'], clips['strike'], clips['pounce']
    n = len(run) - 1
    out = [(0, idle), (3, run[n // 4][1]), (5, run[n // 2][1]), (7, run[3 * n // 4][1]), (11, idle)]
    for go in (19, 31, 40):
        out += [(go - 1 if go < 40 else 39.5, cross[0][1])] + [(go + t * 1.2 if t <= 2.5 else go + 3 + (t - 2.5) * .7, p) for t, p in cross[1:]]
    hits = (6, 12, 19)
    frm, to = (0, *hits, strike[-2][0]), (49.5, 54, 58, 62, 65)
    out += [(float(np.interp(t, frm, to)), p) for t, p in strike[1:-1]]
    up = [p for t, p in pounce if 0 < t < 8]
    after = [p for t, p in pounce if t > 8]
    out += [(68.5, pounce[0][1]), (76, up[0]), (85, up[-1]), (88, next(p for t, p in pounce if t == 8)), (100, after[0]), (111, idle)]
    return out


def spec_of(name):
    """The clips, every key naming every part any key of theirs turns or moves, and the cloth's sway."""
    clips, rig = CLIPS[name](), RIGS[name]
    if 'scene' not in clips:
        clips['scene'] = {'mao': scene, 'wu': scene_wu, 'you': scene_you}[name]({**clips, 'who': name})
    for c, keys in clips.items():
        assert all(a[0] < b[0] for a, b in zip(keys, keys[1:])), (name, c, [t for t, _ in keys])
    rig.mod.parts()
    sway = {n: [round(float(a), 2) for a in amp] + [round(float(ph), 3)] for n, (amp, ph) in ya.SWAY.items()}
    out = {}
    for c, keys in clips.items():
        ks = [(float(t), key(p)) for t, p in keys]
        moved = {n for _, k in ks for n in k['move']}
        turned = {n for _, k in ks for n in k['rot']}
        for _, k in ks:
            for n in moved:
                k['move'].setdefault(n, [0, 0, 0])
            for n in turned:
                if n not in k['rot'] and n.startswith(('link_', 'h_', 'horse')):
                    k['rot'][n] = [0, 0, 0, 1]
        out[c] = [{'t': t, **k} for t, k in ks]
    return {'hidden': HIDDEN[name], 'sway': sway, 'clips': out}


# ------------------------------------------------------------------------------------------------ looking at it
def still(name, p, path):
    """One pose as a .bbmodel the renderer can draw."""
    mod = RIGS[name].mod
    ps, parts = mod.parts()
    hide = {n for n in HIDDEN[name] if not p['show'].get(n)} | {n for n, on in p['show'].items() if not on}
    keep, gone = [], set()
    for q in parts:
        if q['name'] in hide or q['parent'] in gone:
            gone.add(q['name'])
            continue
        q = dict(q)
        if q['name'] in p['move']:
            q['pivot'] = [float(a + b) for a, b in zip(q['pivot'], p['move'][q['name']])]
        keep.append(q)
    W, base = np.array((0, 12.0, 0)), dict(ya.PLAYER)
    posed = dict(p['rot'])
    for n in base:
        at = p['piv'].get(n, np.array(base[n][0], float))
        ya.PLAYER[n] = (tuple(float(c) for c in p['root'] @ (at - W) + W + p['pos']), base[n][1])
        posed[n] = p['root'] @ posed.get(n, np.eye(3))
    ya.SWAY.clear()
    out = ya.OUT
    ya.OUT = os.path.dirname(path)
    ya.write_bb(mod.skin().px, ps.px, keep, posed, os.path.basename(path)[:-8])
    ya.OUT = out
    ya.PLAYER.clear()
    ya.PLAYER.update(base)


def sheet(name, clip, out, yaw=25, span=110, only=None):
    import subprocess
    import tempfile
    from concurrent.futures import ThreadPoolExecutor
    from PIL import Image, ImageDraw
    keys = [k for k in CLIPS[name]()[clip] if only is None or k[0] in only]
    d = tempfile.mkdtemp()
    S = 330

    def one(i):
        f = os.path.join(d, f'k{i}.bbmodel')
        subprocess.run([sys.executable, '-E', os.path.join(ya.HERE, 'render_bbmodel.py'), f, f + '.png', f'{yaw},6', '--size', str(S), '--span', str(span), '--center', '0,16,0'], check=True, stdout=subprocess.DEVNULL)
        return Image.open(f + '.png').convert('RGB')
    for i, (t, p) in enumerate(keys):
        still(name, p, os.path.join(d, f'k{i}.bbmodel'))
    with ThreadPoolExecutor(6) as ex:
        ims = list(ex.map(one, range(len(keys))))
    n = min(6, len(ims))
    im = Image.new('RGB', (S * n, S * math.ceil(len(ims) / n)))
    for i, a in enumerate(ims):
        ImageDraw.Draw(a).text((6, 4), f'{clip} {keys[i][0]}', fill=(255, 255, 255))
        im.paste(a, (S * (i % n), S * (i // n)))
    im.save(out)
    print(out, len(ims))


if __name__ == '__main__':
    if '--sheet' in sys.argv:
        a = sys.argv[sys.argv.index('--sheet') + 1:]
        sheet(a[0], a[1], a[2], *(float(v) for v in a[3:5]), only=[float(v) for v in a[5].split(',')] if len(a) > 5 else None)
    else:
        for n in CLIPS:
            s = spec_of(n)
            f = os.path.join(A, n + '_adept_anim.json')
            json.dump(s, open(f, 'w'), separators=(',', ':'))
            print(n, {c: len(k) for c, k in s['clips'].items()}, os.path.getsize(f) // 1024, 'KB')
