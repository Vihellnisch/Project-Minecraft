package com.slop.projectminecraft.client.middle;

import com.slop.projectminecraft.middle.Ricardo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Ricardo's moves as keyframes (after his Limbus sprites, _ref/ricardo sheet_r_s1..3, and limbus-archive): each channel eased
 * through its keys on a time-aware Catmull-Rom curve, every new move blended in from wherever he was. Besides the limbs: his
 * torso bends forward and twists round his hips (shoulders and head carried with it), and his whole body turns, flips, lunges and
 * drops (the renderer), feet kept on the ground however wide his stance.
 * <p>
 * Conventions: arms xRot -1.57 straight ahead, -3.1 straight up; right arm/leg zRot + is out to his side (left -); lean + forward;
 * twist + right shoulder back (wound up for a right); yaw/pitch in degrees (pitch + a forward flip); ry up, rz forward, in blocks.
 */
public final class RicardoAnim {
    private RicardoAnim() {}

    /** The player's own moves (the Middle Big Brother Identity), beside Ricardo's poses: a right jab, a left jab. */
    public static final int P_JAB1 = 20, P_JAB2 = 21, P_KICK = 22, P_BACK = 23, P_EXTERM = 24, P_COUPONS = 25;
    public static final int RAX = 0, RAY = 1, RAZ = 2, LAX = 3, LAY = 4, LAZ = 5, RLX = 6, RLZ = 7, LLX = 8, LLZ = 9, HX = 10, HZ = 11, LEAN = 12,
            TWIST = 13, YAW = 14, PITCH = 15, RY = 16, RZ = 17, WR = 18, RK = 19, LK = 20, N = 21;
    static final String[] NAMES = {"rax", "ray", "raz", "lax", "lay", "laz", "rlx", "rlz", "llx", "llz", "hx", "hz", "lean", "twist", "yaw", "pitch", "ry", "rz", "wr", "rk", "lk"};
    /** Ticks to blend a new move in from the last pose. */
    public static final float BLEND = 3.5f;
    /** His leg, hip to sole (blocks, at his size): how far a spread stance lowers him. */
    static final float LEG = 0.75f * Ricardo.SCALE;

    /** (wr: a held weapon's turn in the fist, about x, for anyone who carries one: Lei Heng's dadao. Nothing else reads it.) */
    record Key(float t, float[] v) {}

    static final Map<Integer, Key[]> ANIMS = new HashMap<>();

    static int idx(String n) {
        for (int i = 0; i < N; i++) if (NAMES[i].equals(n)) return i;
        throw new IllegalArgumentException(n);
    }

    /** Keys carry over: each one starts from the one before and changes what it names (nested arrays are spliced in). */
    public static final class Anim {
        final List<Key> keys = new ArrayList<>();
        float[] cur = new float[N];

        public Anim k(float t, Object... kv) {
            cur = cur.clone();
            set(kv);
            keys.add(new Key(t, cur));
            return this;
        }

        void set(Object[] kv) {
            for (int i = 0; i < kv.length; i++) {
                if (kv[i] instanceof Object[] sub) {
                    set(sub);
                    continue;
                }
                cur[idx((String) kv[i])] = ((Number) kv[++i]).floatValue();
            }
        }

        public void put(int anim) {
            ANIMS.put(anim, keys.toArray(new Key[0]));
        }
    }

    public static Object[] o(Object... kv) {
        return kv;
    }

    /** Everything back to standing straight. */
    public static final Object[] ZERO = o("rax", 0, "ray", 0, "raz", 0, "lax", 0, "lay", 0, "laz", 0, "rlx", 0, "rlz", 0, "llx", 0, "llz", 0, "hx", 0, "hz", 0,
            "lean", 0, "twist", 0, "yaw", 0, "pitch", 0, "ry", 0, "rz", 0, "wr", 0);
    /** His boxer's guard (skill sheets' first frames): fists up by his jaw, left foot forward, leaning in. */
    static final Object[] GUARD = o(ZERO, "rax", -1.05, "ray", -0.45, "raz", 0.05, "lax", -1.15, "lay", 0.4, "laz", -0.05, "rlx", 0.32, "llx", -0.38,
            "rlz", 0.06, "llz", -0.06, "lean", 0.18, "hx", 0.12);

    static {
        // Punching (sheet s1): low wide stance; a right, a left, each turning his shoulders into it; dropping into a crouch and
        // rushing in with a body blow, chest tattoos blazing; back up to his guard
        new Anim().k(0, GUARD)
                .k(3, "twist", 0.4, "rax", -0.75, "ray", 0.0, "lean", 0.22)
                .k(5, "twist", -0.5, "rax", -1.62, "ray", 0.08, "lean", 0.32, "rz", 0.12)
                .k(7.5f, "twist", -0.08, "rax", -1.05, "ray", -0.45, "lean", 0.24, "rz", 0.08)
                .k(9, "twist", -0.4, "lax", -0.75, "lay", 0.0)
                .k(11, "twist", 0.5, "lax", -1.62, "lay", -0.08, "lean", 0.32, "rz", 0.18)
                .k(13, "twist", 0.6, "lax", -1.2, "lay", 0.4, "rax", -0.3, "ray", 0.1, "lean", 0.55, "ry", -0.12, "rlx", 0.55, "llx", -0.6, "hx", -0.35, "rz", 0.1)
                .k(16, "lean", 0.62, "rz", 0.3)
                .k(18, "twist", -0.62, "rax", -1.38, "ray", 0.12, "lean", 0.5, "rz", 0.35)
                .k(20, "twist", -0.72, "rax", -1.48)
                .k(24, GUARD)
                .put(Ricardo.JAB);
        // Kicking (sheet s3): knee up, a snapping front kick, a pivot into a spinning roundhouse (fire ring at 10); he lands
        // with his back to you, coat hanging, and stays like that
        Object[] relaxed = o("rax", 0.05, "ray", 0, "raz", 0.25, "lax", 0.05, "lay", 0, "laz", -0.25, "rlx", 0.12, "llx", -0.12, "rlz", 0.04, "llz", -0.04,
                "lean", 0.04, "twist", 0, "hx", 0.12);
        new Anim().k(0, GUARD)
                .k(2.5f, "rlx", -1.35, "llx", 0.05, "lean", -0.08, "rax", -0.9, "lax", -0.95)
                .k(4.5f, "rlx", -1.8, "lean", -0.28, "rax", -0.35, "raz", 0.45, "ray", 0, "lax", -1.25)
                .k(6.5f, "rlx", -0.55, "lean", 0.02, "yaw", 70, "twist", 0.45)
                .k(8.5f, "yaw", 230, "rlx", -0.3, "rlz", 0.5, "lean", -0.1, "raz", 1.0, "laz", -1.0, "rax", -0.3, "lax", -0.3, "lay", 0, "twist", 0.2)
                .k(10, "yaw", 450, "rlx", -0.25, "rlz", 1.5, "lean", -0.35, "twist", -0.2)
                .k(13, relaxed, "yaw", 540, "rlz", 0.35, "rlx", -0.1)
                .k(17, relaxed, "yaw", 540)
                .put(Ricardo.KICK);
        // the counter out of Payback: the same roundhouse, quicker (lands at 5)
        new Anim().k(0, GUARD, "rax", -1.7, "ray", -0.6, "lax", -1.7, "lay", 0.6, "lean", 0.25)
                .k(2, "yaw", 170, "rlx", -0.5, "twist", 0.4, "raz", 0.8, "laz", -0.8, "rax", -0.4, "lax", -0.4, "ray", 0, "lay", 0)
                .k(5, "yaw", 450, "rlx", -0.25, "rlz", 1.5, "lean", -0.3, "twist", -0.2)
                .k(8, "yaw", 560, "rlz", 0.3, "rlx", -0.1, "lean", 0.05)
                .k(12, GUARD, "yaw", 720)
                .put(Ricardo.COUNTER);
        // Watch Your Back! (Big Brother's S2): the coat thrown open; a right and a left; a spinning slash-kick (18); crouch, spring,
        // a front flip over them, landing low behind them, up into his guard
        new Anim().k(0, GUARD)
                .k(2.5f, ZERO, "raz", 1.45, "laz", -1.45, "rax", -0.5, "lax", -0.5, "lean", -0.22, "hx", -0.25, "rlz", 0.15, "llz", -0.15)
                .k(5.5f, GUARD, "lean", 0.25, "rlx", 0.4, "llx", -0.45)
                .k(8, "twist", -0.5, "rax", -1.65, "ray", 0.08, "lean", 0.35, "rz", 0.1)
                .k(10, "twist", 0.35, "rax", -1.05, "ray", -0.45, "lax", -0.8, "lay", 0.0)
                .k(12, "twist", 0.5, "lax", -1.65, "lay", -0.08, "rz", 0.15)
                .k(14.5f, "yaw", -50, "twist", 0.5, "rlx", -0.6, "lax", -0.5, "laz", -0.6, "rax", -0.5, "raz", 0.6)
                .k(18, "yaw", -270, "twist", -0.1, "rlx", -0.55, "rlz", 1.35, "lean", -0.25, "raz", 1.1, "laz", -1.1, "rax", -0.25, "lax", -0.25, "lay", 0, "ray", 0, "rz", 0)
                .k(21, "yaw", -360, "rlz", 0.05, "rlx", 0.45, "llx", -0.5, "lean", 0.5, "ry", -0.15, "rax", 0.65, "lax", 0.65, "raz", 0.2, "laz", -0.2, "twist", 0)
                .k(23, "rax", -2.8, "lax", -2.8, "lean", 0.15, "ry", 0.05, "rlx", 0.1, "llx", -0.1)
                .k(27, "pitch", 180, "rlx", -1.6, "llx", -1.5, "rax", -1.3, "lax", -1.3, "lean", 0.3)
                .k(31, "pitch", 335, "rlx", -0.5, "llx", -0.15, "rax", -0.6, "lax", -0.6, "lean", 0.2)
                .k(32.5f, "pitch", 360, "lean", 0.65, "ry", -0.18, "rlx", 0.6, "llx", -0.7, "raz", 0.8, "laz", -0.8, "rax", -0.3, "lax", -0.3, "hx", -0.4)
                .k(36, "lean", 0.35, "ry", -0.08)
                .k(42, GUARD, "pitch", 360, "yaw", -360)
                .put(Ricardo.FLARE);
        // the grab (Ricardo S5/S7): reaching in, hauled up over his head with his back arched, then slammed down in front
        new Anim().k(0, GUARD, "rax", -1.3, "ray", -0.2, "lax", -1.3, "lay", 0.2, "lean", 0.3)
                .k(5, "rax", -1.62, "lax", -1.62, "lean", 0.45, "rz", 0.2)
                .k(7, "rax", -2.0, "lax", -2.0, "lean", 0.12, "rz", 0)
                .k(10, "rax", -3.0, "lax", -3.0, "ray", 0, "lay", 0, "raz", -0.22, "laz", 0.22, "lean", -0.3, "hx", -0.4, "rlx", 0.15, "llx", -0.2)
                .k(20, "lean", -0.48, "hx", -0.55, "rlx", 0.3, "llx", -0.35)
                .k(22, "lean", -0.1, "rax", -2.6, "lax", -2.6)
                .k(24, "rax", -0.5, "lax", -0.5, "raz", 0.1, "laz", -0.1, "lean", 0.85, "ry", -0.18, "rlx", 0.6, "llx", -0.65, "hx", -0.6)
                .k(28, "lean", 0.8)
                .k(35, GUARD)
                .put(Ricardo.GRAB);
        // the launcher (S4 / sheet s1's end): down low and wound up, then the uppercut out of a hop, head back
        new Anim().k(0, GUARD)
                .k(3.5f, "lean", 0.5, "ry", -0.12, "twist", 0.6, "rax", 0.6, "ray", 0.1, "rlx", 0.5, "llx", -0.55, "hx", -0.3)
                .k(6, "twist", -0.15, "rax", -1.8, "lean", 0.12, "ry", 0)
                .k(7, "twist", -0.5, "rax", -2.9, "raz", 0.15, "lean", -0.3, "ry", 0.25, "hx", -0.4, "rlx", -0.2, "llx", 0.15)
                .k(10, "rax", -3.1, "ry", 0.32, "lean", -0.35)
                .k(14, "ry", 0, "lean", 0.12, "rax", -1.3, "raz", 0.05)
                .k(19, GUARD)
                .put(Ricardo.UPPER);
        // Payback: a tight low guard, chin tucked, breathing
        new Anim().k(0, GUARD)
                .k(3, GUARD, "lean", 0.26, "ry", -0.06, "rax", -1.75, "ray", -0.65, "lax", -1.75, "lay", 0.65, "rlx", 0.42, "llx", -0.42, "hx", 0.25)
                .k(18, "ry", -0.09)
                .k(33, "ry", -0.06)
                .k(48, "ry", -0.09)
                .put(Ricardo.GUARD);
        // Test of the Big Brother: arms crossed, chest out, chin up: go on, then
        new Anim().k(0, GUARD)
                .k(5, ZERO, "rax", -1.05, "ray", -0.85, "lax", -1.05, "lay", 0.85, "lean", -0.15, "hx", -0.25, "rlz", 0.14, "llz", -0.14)
                .k(35, "lean", -0.1, "ry", 0.015)
                .k(65, "lean", -0.16, "ry", 0)
                .k(95, "lean", -0.1, "ry", 0.015)
                .k(120, "lean", -0.15, "ry", 0)
                .put(Ricardo.TEST);
        // broken: thrown back, then slumped and swaying
        new Anim().k(0, ZERO, "lean", -0.1)
                .k(3, "lean", -0.38, "hx", -0.5, "rax", 0.4, "raz", 0.6, "lax", 0.4, "laz", -0.6, "rz", -0.25)
                .k(10, "lean", 0.38, "hx", 0.5, "hz", 0.3, "rax", 0.1, "raz", 0.2, "lax", 0.1, "laz", -0.2, "ry", -0.06, "rz", 0, "rlx", 0.15, "llx", -0.2)
                .k(28, "hz", -0.25, "lean", 0.32)
                .k(46, "hz", 0.25, "lean", 0.4)
                .k(64, "hz", -0.2, "lean", 0.3)
                .k(76, GUARD)
                .put(Ricardo.STUN);
        // Assemble: two fingers to his mouth, the other arm waving them in
        new Anim().k(0, GUARD)
                .k(3, ZERO, "rax", -2.3, "ray", -0.55, "lax", -2.9, "laz", -0.25, "hx", -0.25, "lean", -0.1)
                .k(7, "lax", -2.6, "laz", -0.55)
                .k(11, "lax", -3.0, "laz", -0.1)
                .k(15, "lax", -2.6, "laz", -0.55)
                .k(19, "lax", -2.95, "laz", -0.15, "rax", -1.0, "ray", 0)
                .k(26, GUARD)
                .put(Ricardo.WHISTLE);
        // MY HAIR COUPONS!!! (Big Brother's S3-1): turns his back, fists clenched low; the power rising through him (chest out);
        // turns back round and hops up, fist raised high; the punch into the ground (40), crouched in the crater; up again
        new Anim().k(0, GUARD)
                .k(4, ZERO, "yaw", 180, "lean", 0.1, "rax", 0.15, "raz", 0.45, "lax", 0.15, "laz", -0.45, "hx", 0.3, "rlz", 0.2, "llz", -0.2)
                .k(20, "lean", -0.15, "raz", 0.75, "laz", -0.75, "hx", -0.2)
                .k(31, "lean", -0.18, "raz", 0.8, "laz", -0.8, "hx", -0.25, "yaw", 190)
                .k(35, "yaw", 360, "ry", 0.45, "rax", -3.1, "raz", 0.1, "lax", -1.0, "laz", -0.4, "lean", -0.3, "rlx", -0.5, "llx", 0.3, "rlz", 0, "llz", 0, "hx", 0)
                .k(38.5f, "ry", 0.55, "rax", -3.25, "lean", -0.42)
                .k(40, "ry", -0.25, "lean", 0.92, "rax", -0.75, "raz", 0.0, "lax", 0.35, "laz", -0.95, "rlx", -0.85, "llx", 0.7, "hx", -0.7)
                .k(43, "ry", -0.2, "lean", 0.86)
                .k(62, "lean", 0.8, "ry", -0.19)
                .k(71, GUARD, "yaw", 360)
                .put(Ricardo.CHARGE);
        // COMPLETE AND TOTAL EXTERMINATION!!!: crouched deep in the vortex, arms out; coiled; launched (20), fist up, legs together
        new Anim().k(0, GUARD)
                .k(4, ZERO, "lean", 0.6, "ry", -0.15, "raz", 1.2, "laz", -1.2, "rax", -0.5, "lax", -0.5, "rlx", 0.65, "llx", -0.7, "hx", -0.4)
                .k(16, "ry", -0.2, "raz", 1.4, "laz", -1.4)
                .k(19, "ry", -0.25, "lean", 0.75, "rax", 0.5, "lax", 0.5, "raz", 0.3, "laz", -0.3)
                .k(20.5f, "ry", 0, "lean", -0.2, "rax", -3.1, "raz", 0.1, "lax", -0.2, "laz", -0.3, "rlx", 0.12, "llx", 0.12, "hx", -0.5)
                .put(Ricardo.VORTEX);
        // the comet: fist raised to drive down, other arm out, knees up, looking down at where he'll land
        new Anim().k(0, ZERO, "rax", -2.9, "raz", -0.2, "lax", -0.6, "laz", -0.7, "rlx", -0.6, "llx", 0.25, "hx", 0.6, "lean", 0.1)
                .k(6, "rax", -3.15, "rlx", -0.7)
                .put(Ricardo.COMET);
        // landed: fist in the ground, crouched in the crater
        new Anim().k(0, ZERO, "ry", -0.28, "lean", 0.95, "rax", -0.6, "ray", 0.1, "lax", 0.3, "laz", -1.1, "rlx", -1.0, "llx", 0.75, "hx", -0.75)
                .k(3, "ry", -0.24, "lean", 0.86)
                .k(20, "lean", 0.82, "ry", -0.22)
                .put(Ricardo.SLAM);
        // up out of the crater, and pointing at you (the arm follows your face: RicardoModel)
        new Anim().k(0, ZERO, "ry", -0.22, "lean", 0.82, "rax", -0.6, "ray", 0.1, "lax", 0.3, "laz", -1.1, "rlx", -1.0, "llx", 0.75, "hx", -0.75)
                .k(8, ZERO, "lean", -0.1, "rax", -0.3, "lax", -0.2, "laz", -0.45)
                .k(12, "rax", -1.55, "lean", 0.05)
                .k(14, "rax", -1.6, "lean", 0.12, "rz", 0.06)
                .k(20, "lean", 0.06, "rz", 0)
                .put(Ricardo.THREAT);
        // yielding: staggered, down on one knee, head bowed; head up again, defiant; back on his feet by the time he walks off
        new Anim().k(0, ZERO)
                .k(3, "lean", -0.22, "hx", -0.3, "rax", 0.2, "lax", 0.2)
                .k(10, "rlx", -1.4, "rk", 1.45, "llx", 0.12, "lk", 1.5, "lean", 0.3, "rax", -0.95, "ray", -0.2, "lax", 0.15, "laz", -0.15, "hx", 0.5)
                .k(38, "hx", 0.45)
                .k(46, "hx", -0.15, "lean", 0.22)
                .k(80, "hx", -0.2)
                .k(86, "rlx", -0.7, "rk", 0.7, "llx", 0.1, "lk", 0.45, "lean", 0.15, "rax", -0.2, "ray", 0)
                .k(91, ZERO)
                .put(Ricardo.KNEEL);
        // the player's jabs (Kicking's first two beats): a quick right, a quick left, each landing at 3
        new Anim().k(0, GUARD)
                .k(1.5f, "twist", 0.35, "rax", -0.8, "ray", 0.0)
                .k(3, "twist", -0.5, "rax", -1.62, "ray", 0.08, "lean", 0.38, "rz", 0.22, "rlx", 0.45, "llx", -0.5)
                .k(7, GUARD)
                .put(P_JAB1);
        // Kicking's second beat: a fast straight kick like a spear thrust, right leg driven out level, leaning back off it (lands at 3)
        new Anim().k(0, GUARD)
                .k(1.5f, "rlx", -1.1, "llx", 0.1, "lean", 0.05, "rz", 0.12)
                .k(3, "rlx", -1.62, "llx", 0.15, "lean", -0.28, "rz", 0.25, "hx", 0.2)
                .k(4.5f, "rlx", -1.5, "lean", -0.22)
                .k(7, GUARD)
                .put(P_JAB2);
        // Kicking's last beat: the other leg swung round into them (left roundhouse, his left side to them at 5), then square again;
        // no spin, so it chains straight back into the jab
        new Anim().k(0, GUARD)
                .k(2, "yaw", 25, "twist", -0.35, "llx", -0.6, "llz", -0.4, "rlx", 0.15, "lean", 0.1, "rax", -0.6, "raz", 0.4, "lax", -0.5, "laz", -0.3, "ray", 0, "lay", 0, "rz", 0.12)
                .k(5, "yaw", -80, "twist", 0.25, "llx", -0.35, "llz", -1.5, "lean", -0.3, "rax", -1.2, "raz", 0.2, "lax", -0.2, "laz", -0.7, "rz", 0.18)
                .k(7.5f, "yaw", -60, "llz", -0.4, "llx", -0.1, "lean", 0.05)
                .k(11, GUARD)
                .put(P_KICK);
        // Watch Your Back! (Big Brother's S2): rushing in; a right, a left; both hands on them and hauled up over his shoulder (13);
        // the spinning purple-arc kick (17); down low, then a flying kick, leg driven straight out, right through them (20-26), facing
        // them all the way (no sideways snap), landing low past them
        // with his back to them
        new Anim().k(0, GUARD)
                .k(2, "lean", 0.55, "rz", 0.25, "rlx", -0.6, "llx", 0.5, "rax", 0.4, "lax", 0.4, "ray", 0, "lay", 0)
                .k(4, GUARD, "lean", 0.3, "twist", 0.4, "rax", -0.8, "ray", 0, "rz", 0.15)
                .k(5, "twist", -0.5, "rax", -1.62, "ray", 0.08, "lean", 0.38, "rz", 0.2, "rlx", 0.45, "llx", -0.5)
                .k(7, "twist", -0.4, "rax", -1.05, "ray", -0.45, "lax", -0.8, "lay", 0)
                .k(8, "twist", 0.5, "lax", -1.62, "lay", -0.08, "rz", 0.25)
                .k(10.5f, "twist", 0, "rax", -1.6, "ray", 0, "lax", -1.6, "lay", 0, "lean", 0.45, "rz", 0.15)
                .k(13, "rax", -2.9, "lax", -2.9, "raz", -0.2, "laz", 0.2, "lean", -0.25, "hx", -0.4, "twist", -0.3, "rlx", 0.25, "llx", -0.3, "rz", 0)
                .k(15, "yaw", 150, "rlx", -0.5, "llx", 0, "raz", 0.9, "laz", -0.9, "rax", -0.3, "lax", -0.3, "lean", 0, "hx", 0, "twist", 0.3)
                .k(17, "yaw", 450, "rlz", 1.45, "rlx", -0.3, "lean", -0.3, "twist", -0.2)
                .k(19, "yaw", 720, "rlz", 0.1, "rlx", 0.4, "llx", -0.45, "lean", 0.45, "ry", -0.15, "rax", 0.6, "lax", 0.6, "raz", 0.2, "laz", -0.2, "twist", 0)
                .k(20.5f, "ry", 0.55, "lean", -0.45, "rlz", 0.12, "rlx", -1.55, "llx", -0.9, "rax", -0.5, "raz", 0.5, "lax", -1.0, "laz", -0.4)
                .k(25, "ry", 0.5)
                .k(27, "ry", -0.1, "lean", 0.6, "rlz", 0, "rlx", -0.8, "llx", 0.9, "raz", 0.6, "laz", -0.6, "rax", 0.3, "lax", 0.3, "hx", -0.4)
                .k(31, "ry", -0.05, "lean", 0.5)
                .k(36, GUARD, "yaw", 720)
                .put(P_BACK);
        // MY HAIR COUPONS!!! (Big Brother's S3-1), facing them: down in a wide stance, right fist drawn back by his hip charging (the
        // orb is the server's); the fist up overhead (23) and slammed into the ground (25); crouched in the crater; up again
        Object[] cocked = o(ZERO, "rlx", -0.45, "llx", 0.5, "rlz", 0.15, "llz", -0.15, "ry", -0.1, "lean", 0.3, "twist", 0.5, "rax", 0.55, "raz", 0.3,
                "lax", -1.1, "laz", -0.3, "hx", -0.2);
        Object[] slammed = o("rax", -0.75, "raz", 0.0, "ray", 0, "lean", 0.92, "ry", -0.25, "twist", -0.3, "lax", 0.35, "laz", -0.95, "rlx", -0.85, "llx", 0.7,
                "rlz", 0, "llz", 0, "hx", -0.7);
        new Anim().k(0, GUARD)
                .k(4, cocked)
                .k(12, "lean", 0.38, "ry", -0.15, "rax", 0.75, "twist", 0.6)
                .k(20, "rax", 0.8, "twist", 0.65, "ry", -0.17)
                .k(23, "rax", -2.9, "raz", 0.1, "twist", 0.2, "lean", -0.15, "ry", 0.15, "hx", -0.3, "lax", -0.6)
                .k(25, slammed)
                .k(28, "ry", -0.2, "lean", 0.86)
                .k(38, "lean", 0.8, "ry", -0.19)
                .k(44, GUARD)
                .put(P_COUPONS);
        // COMPLETE AND TOTAL EXTERMINATION!! (S3-2): crouched deeper, the fist charging the same way; coiled; the leap (20), fist up
        new Anim().k(0, GUARD)
                .k(4, cocked, "lean", 0.45, "ry", -0.2, "rlx", -0.6, "llx", 0.65, "rax", 0.7)
                .k(16, "ry", -0.25, "rax", 0.85, "twist", 0.65)
                .k(19, "ry", -0.32, "lean", 0.62, "rax", 0.6, "lax", 0.4, "laz", -0.2)
                .k(20.5f, ZERO, "lean", -0.2, "rax", -3.1, "raz", 0.1, "lax", -0.2, "laz", -0.3, "rlx", 0.12, "llx", 0.12, "hx", -0.5)
                .put(P_EXTERM);
    }

    /** Channel values for a move {@code k} ticks in (held past its last key), or null for none (his own walking). */
    public static float[] eval(int anim, float k) {
        Key[] ks = ANIMS.get(anim);
        if (ks == null) return null;
        if (k <= ks[0].t) return ks[0].v.clone();
        int last = ks.length - 1;
        if (k >= ks[last].t) return ks[last].v.clone();
        int i = 0;
        while (ks[i + 1].t <= k) i++;
        Key p0 = ks[Math.max(0, i - 1)], p1 = ks[i], p2 = ks[i + 1], p3 = ks[Math.min(last, i + 2)];
        float dt = p2.t - p1.t, s = (k - p1.t) / dt, s2 = s * s, s3 = s2 * s;
        float h00 = 2 * s3 - 3 * s2 + 1, h10 = s3 - 2 * s2 + s, h01 = -2 * s3 + 3 * s2, h11 = s3 - s2;
        float[] out = new float[N];
        for (int c = 0; c < N; c++) {
            float m1 = p2.t - p0.t > 0 ? (p2.v[c] - p0.v[c]) / (p2.t - p0.t) * dt : 0;
            float m2 = p3.t - p1.t > 0 ? (p3.v[c] - p1.v[c]) / (p3.t - p1.t) * dt : 0;
            // flat at a key where the motion turns back (no overshoot past a punch's reach)
            if ((p1.v[c] - p0.v[c]) * (p2.v[c] - p1.v[c]) <= 0) m1 = 0;
            if ((p2.v[c] - p1.v[c]) * (p3.v[c] - p2.v[c]) <= 0) m2 = 0;
            out[c] = h00 * p1.v[c] + h10 * m1 + h01 * p2.v[c] + h11 * m2;
        }
        return out;
    }

    public static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /**
     * His pose now: the move's keys (or {@code own}, his own walking pose, for none), blended in from the pose he was in when the
     * move began. {@code own} null: only the whole-body channels matter (the renderer, before the model's own animation runs).
     */
    public static float[] pose(Ricardo r, float age, float[] own) {
        float k = age - r.animAt;
        return poseAt(r.anim(), k, k, r.blendFrom, own);
    }

    /** {@code anim} at {@code kAnim} into its keys, blended in from {@code from} over the first BLEND ticks ({@code kReal}) of it. */
    public static float[] poseAt(int anim, float kAnim, float kReal, @org.jetbrains.annotations.Nullable float[] from, @org.jetbrains.annotations.Nullable float[] own) {
        float k = kReal;
        float[] cur = eval(anim, kAnim);
        if (cur == null) cur = own != null ? own.clone() : new float[N];
        if (from != null && k < BLEND) {
            float w = smooth(k / BLEND);
            for (int c = 0; c < N; c++) {
                float f = from[c];
                if (c == YAW || c == PITCH) f = cur[c] + Mth.wrapDegrees(f - cur[c]);        // the short way round
                cur[c] = Mth.lerp(w, f, cur[c]);
            }
        }
        return cur;
    }

    /** How far down his spread legs put him (the leg standing straightest is the one on the ground). */
    static float drop(float[] v) {
        return drop(v, LEG);
    }

    public static float drop(float[] v, float leg) {
        return leg * (1 - Math.max(reach(v[RLX], v[RLZ], v[RK]), reach(v[LLX], v[LLZ], v[LK])));
    }

    /** How far down a leg reaches (of its length): straight, its tilt; bent (rk/lk), the thigh's half and the shin's. */
    static float reach(float x, float z, float knee) {
        float r = (float) Math.sqrt(x * x + z * z);
        if (knee == 0) return Mth.cos(r);
        return 0.5f * Mth.cos(r) + 0.5f * Mth.cos(x + knee) * Mth.cos(z);
    }

    /** Bends a leg at the knee, if it has one (models built with legs as thigh + shin: the shin is its "knee" child). */
    static void knee(net.minecraft.client.model.geom.ModelPart leg, float k) {
        if (leg.hasChild("knee")) leg.getChild("knee").xRot = k;
    }

    /**
     * For a model without knees (the player's): each bent leg straightened to point where its foot was (the thigh turned half the
     * knee's bend), so a crouch reads as a crouch rather than the splits.
     */
    public static float[] foldKnees(PlayerModel<?> m, float[] v) {
        if (!m.rightLeg.hasChild("knee") && v[RK] != 0) {
            v[RLX] += v[RK] * 0.5f;
            v[RK] = 0;
        }
        if (!m.leftLeg.hasChild("knee") && v[LK] != 0) {
            v[LLX] += v[LK] * 0.5f;
            v[LK] = 0;
        }
        return v;
    }

    /** His own walking pose, read off the model, in channels. */
    public static float[] own(PlayerModel<?> m) {
        float[] v = new float[N];
        v[RAX] = m.rightArm.xRot;
        v[RAY] = m.rightArm.yRot - m.body.yRot;
        v[RAZ] = m.rightArm.zRot;
        v[LAX] = m.leftArm.xRot;
        v[LAY] = m.leftArm.yRot - m.body.yRot;
        v[LAZ] = m.leftArm.zRot;
        v[RLX] = m.rightLeg.xRot;
        v[RLZ] = m.rightLeg.zRot;
        v[LLX] = m.leftLeg.xRot;
        v[LLZ] = m.leftLeg.zRot;
        v[TWIST] = m.body.yRot;
        return v;
    }

    /** Puts the pose on the model: limbs, then the torso bent and twisted round his hips with his shoulders and head carried along. */
    public static void apply(PlayerModel<?> m, float[] v) {
        m.rightArm.xRot = v[RAX];
        m.rightArm.yRot = v[RAY];
        m.rightArm.zRot = v[RAZ];
        m.leftArm.xRot = v[LAX];
        m.leftArm.yRot = v[LAY];
        m.leftArm.zRot = v[LAZ];
        m.rightLeg.xRot = v[RLX];
        m.rightLeg.yRot = 0;
        m.rightLeg.zRot = v[RLZ];
        m.leftLeg.xRot = v[LLX];
        m.leftLeg.yRot = 0;
        m.leftLeg.zRot = v[LLZ];
        m.head.xRot += v[HX];
        m.head.zRot = v[HZ];
        float a = v[LEAN], b = v[TWIST], sa = Mth.sin(a), ca = Mth.cos(a), sb = Mth.sin(b), cb = Mth.cos(b);
        // the neck, where the hips (12 px below it in the torso) stay put
        float px = -12 * sa * sb, py = 12 - 12 * ca, pz = -12 * sa * cb;
        m.body.setPos(px, py, pz);
        m.body.xRot = a;
        m.body.yRot = b;
        m.body.zRot = 0;
        m.head.setPos(px, py, pz);
        shoulder(m.rightArm, -5, px, py, pz, sa, ca, sb, cb, a, b);
        shoulder(m.leftArm, 5, px, py, pz, sa, ca, sb, cb, a, b);
        m.rightLeg.setPos(-1.9f, 12, 0);
        m.leftLeg.setPos(1.9f, 12, 0);
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
        knee(m.rightLeg, v[RK]);
        knee(m.rightPants, v[RK]);
        knee(m.leftLeg, v[LK]);
        knee(m.leftPants, v[LK]);
    }

    static void shoulder(ModelPart arm, float sx, float px, float py, float pz, float sa, float ca, float sb, float cb, float a, float b) {
        arm.setPos(px + sx * cb + 2 * sa * sb, py + 2 * ca, pz - sx * sb + 2 * sa * cb);
        arm.xRot += a;
        arm.yRot += b;
    }
}
