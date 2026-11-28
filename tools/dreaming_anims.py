"""The Dreaming Current's animations, keyed from his LobCorp Spine timelines (same names, lengths and beats).

Rotations are in degrees, right-handed about the bone's pivot (+X tips the bone's forward/-z end up); positions in model px.
These are Blockbench's own animator values for this rig (checked in Blockbench: hips +60 leans him back), so the .bbmodel
export writes them as they are.

  idle       sitting in his unit (Spine 'animation', 2.67 s): nods, chews, tongues sway, toes wiggle
  swim       breach idle (Spine 'Default', 1.33 s): afloat and level, flutter-kicking, tongues trailing
  cast       the 8 s cast (Spine 'Casting', 1.0 s loop): rises, curls up, legs fold and kick, tongues thrash
  cast_dash  wind-up before the charge (Spine 'Casting-dash', 0.33 s, once): squash back, then lunge
  dash       the charge (Spine 'Dash', 1.33 s loop): streamlined, fast kicks, jaws open, tongues streaming back
  delay      between rounds (Spine 'Delay', 1.33 s loop): drooping and slow, jaw hanging, crying
  dead       (Spine 'Dead', 0.83 s, held): spasms, rolls belly up and floats
"""
import math

UP = ['tongue_up%d' % k for k in range(7)]
LOW = ['tongue_low%d' % k for k in range(6)]


class Anim:
    def __init__(self, length, loop=True):
        self.length, self.loop, self.bones = length, loop, {}

    def key(self, bone, ch, t, v):
        """Keys snap to Blockbench's 30 fps grid; a key on a taken frame replaces it."""
        t = round(round(t * 30) / 30, 6)
        ks = self.bones.setdefault(bone, {}).setdefault(ch, [])
        ks[:] = [k for k in ks if k[0] != t]
        ks.append((t, tuple(round(a, 3) for a in v)))
        ks.sort(key=lambda k: k[0])

    def keys(self, bone, ch, pts):
        for t, v in pts:
            self.key(bone, ch, t, v)

    def wave(self, bone, ch, base, amp, cycles=1.0, phase=0.0, axis=0, n=None, t0=0.0, t1=None):
        """A sine sampled into keys: base + amp*sin(2pi*cycles*u - phase) on one axis (base/amp may be 3-vectors)."""
        t1 = self.length if t1 is None else t1
        n = n or max(4, round((t1 - t0) * 15))   # a key every 2 frames
        for i in range(n + 1):
            u = i / n
            s = math.sin(2 * math.pi * cycles * u - phase)
            b = base if isinstance(base, (list, tuple)) else [0, 0, 0]
            v = list(b)
            if not isinstance(base, (list, tuple)):
                v[axis] = base
            v[axis] += amp * s
            self.key(bone, ch, t0 + (t1 - t0) * u, v)


def tongue_waves(a, names, amp0, amp1, cycles, lag, base=None, n=None):
    for k, b in enumerate(names):
        f = k / max(len(names) - 1, 1)
        a.wave(b, 'rot', (base[k] if base else 0.0), amp0 + (amp1 - amp0) * f, cycles, lag * k, n=n)


def build():
    A = {}

    # ---- idle (sitting): Spine 'animation' 2.67 s
    a = Anim(80 / 30)
    a.keys('head', 'rot', [(0, (0, 0, 0)), (1.3, (-5, 0, 0)), (2.67, (0, 0, 0))])
    a.keys('mid_jaw', 'rot', [(0, (0, 0, 0)), (1.5, (7.5, 0, 0)), (2.67, (0, 0, 0))])
    a.keys('torso', 'rot', [(0, (0, 0, 0)), (1.33, (1.5, 0, 0)), (2.67, (0, 0, 0))])
    a.keys('shin_l', 'rot', [(0, (0, 0, 0)), (1.03, (6, 0, 0)), (2.67, (0, 0, 0))])
    a.keys('shin_r', 'rot', [(0, (0, 0, 0)), (1.2, (4, 0, 0)), (2.67, (0, 0, 0))])
    a.keys('foot_l', 'rot', [(0, (0, 0, 0)), (1.17, (0, 0, 0)), (1.23, (24, 0, 0)), (1.4, (-10, 0, 0)), (1.6, (0, 0, 0)), (2.67, (0, 0, 0))])
    a.keys('foot_r', 'rot', [(0, (0, 0, 0)), (1.35, (0, 0, 0)), (1.45, (18, 0, 0)), (1.65, (-8, 0, 0)), (1.85, (0, 0, 0)), (2.67, (0, 0, 0))])
    a.keys('syringe', 'rot', [(0, (0, 0, 0)), (1.0, (3, 0, 0)), (2.67, (0, 0, 0))])
    tongue_waves(a, UP, 4, 30, 2, 0.45)
    tongue_waves(a, LOW, 6, 34, 2, 0.5)
    A['idle'] = a

    # shared afloat pose: level body, legs trailing behind
    def afloat(a, hips=-60.0, lift=8.0, bob=1.6, cycles=1.0, legs=-90.0, kick=20.0, kcycles=1.0):
        a.wave('dreaming_current', 'pos', [0, lift, 0], bob, cycles, axis=1)
        a.wave('hips', 'rot', hips, 3, cycles, 0.3)
        a.wave('torso', 'rot', 0, 4, cycles, 0.9)
        a.wave('head', 'rot', 0, 5, cycles, 1.5)
        for side, ph in (('l', 0.0), ('r', math.pi)):
            a.wave('leg_' + side, 'rot', legs, kick, kcycles, ph)
            a.wave('shin_' + side, 'rot', 10, kick * 1.2, kcycles, ph + 0.7)
            a.wave('foot_' + side, 'rot', 0, kick, kcycles, ph + 1.4)

    # ---- swim (breach idle): Spine 'Default' 1.33 s
    a = Anim(40 / 30)
    afloat(a)
    a.wave('mid_jaw', 'rot', 4, 8, 1, 0.5)
    a.wave('syringe', 'rot', 0, 4, 1, 1.0)
    tongue_waves(a, UP, 6, 32, 1, 0.5, base=[10, 6, 4, 4, 2, 0, 0])
    tongue_waves(a, LOW, 6, 30, 1, 0.55, base=[10, 6, 4, 2, 0, 0])
    A['swim'] = a

    # ---- cast (8 s in game, 1.0 s loop): Spine 'Casting'
    a = Anim(1.0)
    a.keys('dreaming_current', 'pos', [(0, (0, 10, 0)), (0.57, (0, 16.8, 0)), (1.0, (0, 10, 0))])
    a.keys('hips', 'rot', [(0, (-55, 0, 0)), (0.6, (-63, 0, 0)), (1.0, (-55, 0, 0))])
    a.keys('torso', 'rot', [(0, (-12, 0, 0)), (0.3, (-20, 0, 0)), (0.63, (-14, 0, 0)), (1.0, (-12, 0, 0))])
    a.keys('head', 'rot', [(0, (-8, 0, 0)), (0.5, (-16, 0, 0)), (1.0, (-8, 0, 0))])
    a.keys('mid_jaw', 'rot', [(0, (0, 0, 0)), (0.5, (22, 0, 0)), (1.0, (0, 0, 0))])
    # legs kick behind him: knees only ever bend the natural way (shin folds back toward the thigh = negative X here;
    # positive would hyperextend and flip the shin through the thigh), and the thighs never swing under the belly
    for side, d in (('l', 0.0), ('r', 0.07)):
        a.keys('leg_' + side, 'rot', [(0, (-95, 0, 0)), (0.1 + d, (-120, 0, 0)), (0.37 + d, (-80, 0, 0)), (0.8, (-108, 0, 0)), (1.0, (-95, 0, 0))])
        a.keys('shin_' + side, 'rot', [(0, (-10, 0, 0)), (0.17 + d, (-60, 0, 0)), (0.47 + d, (-5, 0, 0)), (0.83, (-35, 0, 0)), (1.0, (-10, 0, 0))])
        a.keys('foot_' + side, 'rot', [(0, (0, 0, 0)), (0.2 + d, (30, 0, 0)), (0.5 + d, (-10, 0, 0)), (1.0, (0, 0, 0))])
    tongue_waves(a, UP, 10, 45, 2, 0.6)
    tongue_waves(a, LOW, 10, 45, 2, 0.65)
    a.wave('syringe', 'rot', 0, 6, 2, 0)
    A['cast'] = a

    # ---- cast_dash (0.33 s, once): squash back, then lunge
    a = Anim(10 / 30, loop=False)
    a.keys('dreaming_current', 'pos', [(0, (0, 10, 0)), (0.17, (0, 11, 3)), (0.33, (0, 9, -5))])
    a.keys('hips', 'rot', [(0, (-55, 0, 0)), (0.17, (-45, 0, 0)), (0.33, (-75, 0, 0))])
    a.keys('torso', 'rot', [(0, (-12, 0, 0)), (0.17, (-30, 0, 0)), (0.33, (2, 0, 0))])
    a.keys('head', 'rot', [(0, (-8, 0, 0)), (0.17, (-20, 0, 0)), (0.33, (8, 0, 0))])
    a.keys('mid_jaw', 'rot', [(0, (0, 0, 0)), (0.17, (-6, 0, 0)), (0.33, (20, 0, 0))])
    # legs stay behind him: tucked (knees folded the natural way) in the squash, stretched straight back in the lunge
    for side, d in (('l', 0.0), ('r', 1 / 30)):
        a.keys('leg_' + side, 'rot', [(0, (-95, 0, 0)), (0.17 + d, (-78, 0, 0)), (0.33, (-108, 0, 0))])
        a.keys('shin_' + side, 'rot', [(0, (-10, 0, 0)), (0.17 + d, (-50, 0, 0)), (0.33, (-6, 0, 0))])
        a.keys('foot_' + side, 'rot', [(0, (0, 0, 0)), (0.17 + d, (24, 0, 0)), (0.33, (-10, 0, 0))])
    for k, b in enumerate(UP):
        a.keys(b, 'rot', [(0, (0, 0, 0)), (0.17, (-14 - 3 * k, 0, 0)), (0.33, (12 + 2 * k, 0, 0))])
    for k, b in enumerate(LOW):
        a.keys(b, 'rot', [(0, (0, 0, 0)), (0.17, (-14 - 3 * k, 0, 0)), (0.33, (12 + 2 * k, 0, 0))])
    A['cast_dash'] = a

    # ---- dash (1.33 s loop): streamlined, fast kicks, jaws open, tongues streaming back
    a = Anim(40 / 30)
    afloat(a, hips=-78, lift=9, bob=0.8, cycles=2, legs=-100, kick=26, kcycles=4)
    a.wave('mid_jaw', 'rot', 16, 6, 2, 0)
    a.wave('head', 'rot', 6, 4, 2, 1.0)
    tongue_waves(a, UP, 4, 14, 4, 0.7, base=[8, -12, -26, -30, -28, -18, -8])
    tongue_waves(a, LOW, 4, 14, 4, 0.75, base=[6, -14, -28, -30, -20, -8])
    A['dash'] = a

    # ---- delay (1.33 s loop): drooping, slow, jaw hanging, crying
    a = Anim(40 / 30)
    a.wave('dreaming_current', 'pos', [0, 7, 0], 1.2, 1, axis=1)
    a.wave('hips', 'rot', -52, 2, 1, 0.3)
    a.wave('torso', 'rot', -9, 3, 1, 0.8)     # a lighter hunch, so the belly doesn't fold down over the legs
    a.wave('head', 'rot', -12, 3, 1, 1.4)
    a.keys('mid_jaw', 'rot', [(0, (-12, 0, 0)), (0.2, (-20, 0, 0)), (0.77, (-6, 0, 0)), (1.33, (-12, 0, 0))])
    # legs trail behind and hang limp (knees bent the natural way, shins drooping), clear of the hunched belly
    for side, ph in (('l', 0.0), ('r', 1.2)):
        a.wave('leg_' + side, 'rot', -46, 5, 1, ph)       # thighs hang nearly straight down from his underside
        a.wave('shin_' + side, 'rot', -24, 6, 1, ph + 0.6)  # a soft natural knee bend, feet drifting back
        a.wave('foot_' + side, 'rot', -14, 8, 1, ph + 1.2)
    tongue_waves(a, UP, 3, 12, 1, 0.4, base=[-6, -8, -10, -12, -12, -10, -8])
    tongue_waves(a, LOW, 3, 12, 1, 0.45, base=[-6, -8, -10, -10, -8, -6])
    A['delay'] = a

    # ---- dead (0.83 s, held): spasm, roll belly up, float
    a = Anim(25 / 30, loop=False)
    # he rolls about his own middle (~H px above the root, afloat), not about the floor: a key every frame, with the root
    # shifted so that point stays put (a roll by r about z moves a point at height H by (-H sin r, H cos r - H))
    H = 7.0
    for i in range(26):
        tt = i / 30
        roll = 180 * (0.5 - 0.5 * math.cos(math.pi * min(tt / 0.7, 1.0)))     # eases over 0.7 s, held
        lift = 8 + 6 * min(tt / 0.7, 1.0)
        r = math.radians(roll)
        a.key('dreaming_current', 'rot', tt, (0, 0, roll))
        a.key('dreaming_current', 'pos', tt, (H * math.sin(r), lift + H - H * math.cos(r), 0))
    a.keys('hips', 'rot', [(0, (-60, 0, 0)), (0.33, (-40, 0, 0)), (0.67, (-62, 0, 0)), (0.83, (-60, 0, 0))])
    a.keys('torso', 'rot', [(0, (0, 0, 0)), (0.1, (-24, 0, 0)), (0.33, (22, 0, 0)), (0.67, (-6, 0, 0)), (0.83, (0, 0, 0))])
    a.keys('head', 'rot', [(0, (0, 0, 0)), (0.1, (-20, 0, 0)), (0.33, (14, 0, 0)), (0.83, (0, 0, 0))])
    a.keys('mid_jaw', 'rot', [(0, (0, 0, 0)), (0.33, (-25, 0, 0)), (0.83, (-14, 0, 0))])
    # the death spasm: legs kick behind him and go limp, knees only ever folding the natural way
    for side, d in (('l', 0.0), ('r', 1 / 30)):
        a.keys('leg_' + side, 'rot', [(0, (-90, 0, 0)), (0.2 + d, (-72, 0, 0)), (0.43 + d, (-115, 0, 0)), (0.83, (-96, 0, 0))])
        a.keys('shin_' + side, 'rot', [(0, (-10, 0, 0)), (0.2 + d, (-55, 0, 0)), (0.43 + d, (-12, 0, 0)), (0.83, (-30, 0, 0))])
        a.keys('foot_' + side, 'rot', [(0, (0, 0, 0)), (0.2 + d, (26, 0, 0)), (0.83, (10, 0, 0))])
    for k, b in enumerate(UP + LOW):
        a.keys(b, 'rot', [(0, (0, 0, 0)), (0.33, ((-1) ** k * 25, 0, 0)), (0.53, ((-1) ** (k + 1) * 20, 0, 0)), (0.83, (-6, 0, 0))])
    A['dead'] = a
    return A


def sample(a, bone, ch, t):
    """Linear interpolation of a channel at time t (rest = zeros / ones)."""
    ks = a.bones.get(bone, {}).get(ch)
    if not ks:
        return (0.0, 0.0, 0.0)
    if t <= ks[0][0]:
        return ks[0][1]
    for (t0, v0), (t1, v1) in zip(ks, ks[1:]):
        if t0 <= t <= t1:
            f = 0 if t1 == t0 else (t - t0) / (t1 - t0)
            return tuple(x + (y - x) * f for x, y in zip(v0, v1))
    return ks[-1][1]


def to_blockbench(anims, group_uuid, U):
    """Animations in .bbmodel form."""
    out = []
    for name, a in anims.items():
        animators = {}
        for bone, chans in a.bones.items():
            kfs = []
            for ch, ks in chans.items():
                for t, v in ks:
                    x, y, z = v
                    kfs.append({'channel': 'rotation' if ch == 'rot' else 'position', 'data_points': [{'x': x, 'y': y, 'z': z}],
                                'uuid': U(), 'time': t, 'color': -1, 'interpolation': 'linear'})
            animators[group_uuid[bone]] = {'name': bone, 'type': 'bone', 'keyframes': kfs}
        out.append({'uuid': U(), 'name': 'animation.dreaming_current.' + name, 'loop': 'loop' if a.loop else 'hold',
                    'override': False, 'length': a.length, 'snapping': 30, 'selected': False, 'anim_time_update': '',
                    'blend_weight': '', 'start_delay': '', 'loop_delay': '', 'animators': animators})
    return out
