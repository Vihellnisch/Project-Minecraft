package com.slop.projectminecraft.client.thumb;

import static com.slop.projectminecraft.client.middle.RicardoAnim.ZERO;
import static com.slop.projectminecraft.client.middle.RicardoAnim.o;

import com.slop.projectminecraft.client.middle.RicardoAnim.Anim;
import com.slop.projectminecraft.thumb.LeiHeng;

/**
 * Lei Heng's moves as keyframes, on Ricardo's machinery (client/middle/RicardoAnim: same channels and conventions, plus wr, the
 * dadao's turn in his fist). Copied from his own skill animations (limbus-archive.com, 1145_Thumb_LeiHengAppearance S1-S7):
 * <ul>
 * <li>ready: the dadao low at his right side, its tip angled down to the ground (how he stands between moves and after a reload);</li>
 * <li>Double Slash (S1): the blade flourished up over him, a diagonal cut down as he dashes in, a horizontal Blast sweep, a low lunge;</li>
 * <li>Triple Slash (S2): a wide sweep, a spinning cut, a crouch and a dash past them with the Blast;</li>
 * <li>Blasting Shatterslash (S2/S7): crouched low, the blade stood upright beside him, then a dash through and a slide, blade trailing;</li>
 * <li>Tanglecleaver (S3's finish): raised high over his shoulder in both hands, one huge cleave down, crouched over it;</li>
 * <li>the counter stance (S4): his left hand beckoning, the blade held up and out at his right;</li>
 * <li>the reload (S6): the blade up, broken open tip-down, the spent rounds out, a strip fed in, snapped shut, back to ready;</li>
 * <li>the Flurry (S5): dash after dash, cutting each way, the blade stood upright between, a spin in the air and a slam.</li>
 * </ul>
 * Ids are {@link #BASE} + his pose ({@link LeiHeng#NONE}...), clear of Ricardo's and the Middle kit's.
 */
public final class LeiHengAnim {
    private LeiHengAnim() {}

    public static final int BASE = 40, READY = BASE + 30;
    /** The ID's own: Tanglecleaver's three coins (in his keys), the Flurry's cutscene (in ThumbFlurry's script ticks). */
    public static final int TANGLE3 = BASE + 20, FLURRY_CINE = BASE + 21;

    public static int id(int pose) {
        return BASE + pose;
    }

    /**
     * The blade pointing {@code p} above level ahead (radians; past pi/2 it leans back over him, below 0 it points down). wr
     * holds just that; the renderer turns the dadao in his fist against however his arm ends up pitched (lean included).
     */
    static Object[] b(double p) {
        return o("wr", p);
    }

    static final Object[] READY_POSE = o(ZERO, "rax", -0.4, "ray", 0.1, "raz", 0.2, "lax", 0.1, "laz", -0.15, "rlx", 0.15, "llx", -0.2, "lean", 0.08,
            b(-0.6));

    // ---- the shapes his skills are built from (limbus-archive: Thumb_LeiHeng_S2/S3/S5, Meursault_LeiHeng_S2/S3; the SD atlases)

    /** Crouched to launch (skill3_7-9, skill5_1-11): the front knee hard bent, the back leg stretched out behind, leaning in, both hands at
     *  the hilt before his face and the blade stood straight up. */
    static final Object[] CROUCH = o("pitch", 0, "yaw", 0, "rz", 0, "ry", -0.05, "lean", 0.45, "twist", -0.15, "rlx", -1.45, "rk", 1.55, "rlz", 0.08,
            "llx", 1.2, "lk", 0.15, "llz", -0.12, "rax", -1.95, "ray", -0.25, "raz", 0.1, "lax", -1.85, "lay", 0.6, "laz", 0, "hx", -0.2, "hz", 0.12,
            b(1.57));
    /** Flying at them off the Blast (skill3_10, skill5_17-18): nearly flat, legs trailing, arms swept back, the blade back along him. */
    static final Object[] FLY = o("pitch", 68, "yaw", 0, "rz", 0, "ry", 0.1, "lean", 0.1, "twist", 0, "rlx", 0.35, "rk", 0.1, "rlz", 0, "llx", 0.6,
            "lk", 0.2, "llz", 0, "rax", 0.55, "ray", 0.1, "raz", 0.25, "lax", 0.7, "lay", 0, "laz", -0.3, "hx", -0.9, "hz", 0, b(-1.35));
    /** Arrived (skill3_13-15): a deep lunge, the blade thrust straight out ahead at shoulder height, the left arm flung back. */
    static final Object[] THRUST = o("pitch", 0, "yaw", 0, "ry", 0, "lean", 0.3, "twist", -0.3, "rlx", -1.05, "rk", 1.0, "rlz", 0, "llx", 0.85,
            "lk", 0.1, "llz", 0, "rax", -1.85, "ray", 0.25, "raz", 0, "lax", 0.75, "lay", 0, "laz", -0.35, "hx", -0.2, "hz", 0, b(0.0));
    /** Landed low (skill3_11-12): a crouched lunge, the blade swept low out behind him at his right. */
    static final Object[] LOW = o("pitch", 0, "yaw", 0, "ry", -0.05, "lean", 0.55, "twist", 0.3, "rlx", -1.2, "rk", 1.3, "rlz", 0, "llx", 1.0,
            "lk", 0.2, "llz", 0, "rax", 0.4, "ray", 0.3, "raz", 0.45, "lax", -0.9, "lay", 0.3, "laz", -0.1, "hx", -0.35, "hz", 0, b(-2.6));
    /** Aiming it (skill3_5): the blade lifted level over his shoulder at them, the left hand steadying it, before the round fires. */
    static final Object[] AIM = o("pitch", 0, "yaw", 0, "ry", 0, "lean", 0.05, "twist", 0.35, "rlx", -0.25, "rk", 0.2, "rlz", 0, "llx", 0.3,
            "lk", 0, "llz", 0, "rax", -1.75, "ray", -0.35, "raz", 0, "lax", -1.45, "lay", 0.75, "laz", 0, "hx", 0, "hz", 0, b(0.08));

    /** Up off the ground over them (Meursault_LeiHeng_S3 8.5 s, S5 11.2 s): knees tucked, the blade raised back over his head in both hands. */
    static final Object[] LEAP_AIR = o("pitch", -8, "yaw", 0, "rz", 0, "ry", 0, "lean", -0.15, "twist", 0, "rlx", -1.3, "rk", 1.7, "rlz", 0.05,
            "llx", -0.5, "lk", 1.5, "llz", -0.05, "rax", -2.95, "ray", 0.15, "raz", 0.1, "lax", -2.8, "lay", -0.35, "laz", 0, "hx", -0.35, "hz", 0,
            b(2.7));
    /** Slammed down (S3 9.3 s, S5 12.4 s): bent deep over it, the blade driven down ahead into the ground. */
    static final Object[] SLAM = o("pitch", 0, "yaw", 0, "rz", 0.2, "ry", -0.15, "lean", 0.7, "twist", -0.15, "rlx", -1.35, "rk", 1.5, "rlz", 0.08,
            "llx", 1.0, "lk", 0.5, "llz", -0.1, "rax", -0.55, "ray", 0.05, "raz", 0.05, "lax", -0.7, "lay", 0.55, "laz", 0, "hx", 0.05, "hz", 0,
            b(-1.0));
    /** Spinning round them (S5 6.7-7.1 s): arms out, the blade level at full reach. */
    static final Object[] SPIN = o("pitch", 0, "rz", 0, "ry", 0.05, "lean", 0.1, "twist", 0.3, "rlx", -0.4, "rk", 0.5, "rlz", 0.15, "llx", 0.35,
            "lk", 0.3, "llz", -0.15, "rax", -1.55, "ray", 1.1, "raz", 0.2, "lax", -1.2, "lay", -0.9, "laz", -0.3, "hx", -0.1, "hz", 0, b(0.05));
    /** A cut wound up / swept through, one way ({@code s} 1) or the other (-1). */
    static Object[] wind(double s) {
        return o("rax", -1.4, "ray", 1.0 * s, "raz", 0, "twist", 0.6 * s, "lean", 0.15, "lax", 0.3, "laz", -0.2, "hx", -0.2, b(0.25));
    }

    static Object[] sweep(double s) {
        return o("pitch", 0, "rax", -1.5, "ray", -0.9 * s, "twist", -0.6 * s, "lean", 0.35, "rz", 0.35, "rlx", -0.8, "rk", 0.8, "llx", 0.7, "lk", 0.1,
                "lax", 0.6, "laz", -0.3, "hx", 0, b(0.0));
    }

    static boolean done;

    public static void init() {
        if (done) return;
        done = true;
        new Anim().k(0, READY_POSE).put(READY);

        // sizing them up (S7's opening): the cigar from his lips, the blade presented up across his chest, then levelled at them
        new Anim().k(0, READY_POSE)
                .k(6, "lax", -2.2, "lay", 0.4, "laz", -0.1)
                .k(12, "lax", -0.8, "lay", -0.3, "laz", -0.45)
                .k(17, "rax", -1.6, "ray", -0.5, "raz", 0, b(1.0), "hx", -0.05)
                .k(28, "rax", -1.55, "ray", 0.05, b(0.05), "lean", 0.08)
                .k(36, "lax", -2.2, "lay", 0.4, "laz", -0.1)
                .k(44, "lax", 0.1, "lay", 0, "laz", -0.15)
                .k(52, READY_POSE)
                .put(id(LeiHeng.SIZE));

        // Double Slash (S1): the blade lifted upright and a round fired off, wound back over his shoulder, the cut down (12); then aimed
        // level at them, the Blast fires and carries him through on the horizontal sweep (21), landing low past them
        new Anim().k(0, READY_POSE)
                .k(3, "rax", -2.55, "ray", 0.05, "raz", 0.15, "lax", -0.2, "laz", -0.2, "hx", -0.1, b(1.57))
                .k(6, "rax", -2.6)
                .k(9.5f, "rax", -2.9, "ray", 0.35, "raz", 0.35, "twist", 0.45, "lean", -0.1, b(2.4), "rlx", 0.2, "llx", -0.35)
                .k(12, "rax", -0.7, "ray", -0.45, "raz", 0.05, "twist", -0.45, "lean", 0.4, "rz", 0.35, "ry", -0.12, b(-0.5))
                .k(14.5f, "rax", -0.5, "ray", -0.7, "twist", -0.55, "lean", 0.35, b(-0.6))
                .k(17, AIM)
                .k(18, AIM, "lean", 0.25, "ry", -0.05, "rlx", -0.6, "rk", 0.6, "llx", 0.6)
                .k(19.5f, "pitch", 32, "lean", 0.3, "rax", -1.6, "ray", -0.9, "twist", -0.5, "rlx", 0.45, "rk", 0.2, "llx", 0.6, "lk", 0.3, "hx", -0.4,
                        b(0.1))
                .k(21, "pitch", 0, "rax", -1.55, "ray", 0.9, "twist", 0.5, "lean", 0.3, "rz", 0.45, "rlx", -0.5, "rk", 0.4, "llx", 0.6, "lk", 0,
                        "hx", 0, b(-0.05))
                .k(24, LOW, "rz", 0.5)
                .k(30, LOW, "lean", 0.45, "rz", 0.5)
                .k(34, READY_POSE)
                .put(id(LeiHeng.DOUBLE));

        // Triple Slash (S2): dropped into the crouch, the blade upright; the Blast launches him into the first sweep (7); the backhand
        // (15); aimed, crouched again, and the Blast carries him through them on the third (26), sliding out low
        new Anim().k(0, READY_POSE)
                .k(2.5f, CROUCH)
                .k(3.5f, CROUCH, "lean", 0.6, "ry", -0.1)
                .k(5, FLY, "pitch", 50)
                .k(6, "pitch", 25, "rax", -1.4, "ray", 1.0, "raz", 0, "twist", 0.6, "lean", 0.15, "rlx", -0.3, "rk", 0.3, "llx", 0.5, "lk", 0.1,
                        "lax", 0.3, "laz", -0.2, "hx", -0.3, "ry", 0, b(0.25))
                .k(7, "pitch", 0, "rax", -1.5, "ray", -0.9, "twist", -0.6, "lean", 0.3, "rz", 0.3, "rlx", -0.8, "rk", 0.8, "llx", 0.7,
                        "lax", 0.6, "laz", -0.3, "hx", 0, b(0.0))
                .k(10, "rz", 0.2)
                .k(12, "rax", -1.55, "ray", -1.0, "raz", 0.4, "twist", -0.7, "lean", 0.2, "rlx", -0.3, "rk", 0.3, "llx", 0.4, "lk", 0, b(0.1))
                .k(15, "rax", -1.5, "ray", 0.95, "raz", 0.1, "twist", 0.55, "lean", 0.35, "rz", 0.35, b(-0.05))
                .k(18, AIM)
                .k(20.5f, CROUCH)
                .k(22.5f, CROUCH, "lean", 0.6, "ry", -0.1)
                .k(23.5f, FLY, "pitch", 50)
                .k(25, "pitch", 20, "rax", -1.4, "ray", 1.0, "raz", 0, "twist", 0.6, "lean", 0.2, "rlx", -0.2, "rk", 0.2, "llx", 0.5, "lk", 0.1,
                        "lax", 0.4, "hx", -0.3, "ry", 0, b(0.2))
                .k(26, "pitch", 0, "rax", -1.5, "ray", -0.8, "twist", -0.5, "rz", 0.6, "ry", -0.08, "rlx", 0.8, "rk", 0, "llx", -0.8, "lk", 0,
                        "lax", 0.7, "laz", -0.3, "hx", 0, b(0.1))
                .k(29, LOW, "rz", 0.6)
                .k(34, LOW, "lean", 0.45, "rz", 0.6)
                .k(40, READY_POSE)
                .put(id(LeiHeng.TRIPLE));

        // Blasting Shatterslash (S2's finish, skill5): crouched, the blade stood upright (a second's warning), coiled; the Blast flies him
        // flat through them (22-32) with the blade across his back; landing crouched, the blade low ahead (skill5_19-20)
        new Anim().k(0, READY_POSE)
                .k(5, CROUCH)
                .k(18, CROUCH, "hx", -0.3)
                .k(21, CROUCH, "lean", 0.6, "ry", -0.1)
                .k(23, FLY, b(-1.1))
                .k(30, FLY, "pitch", 62, b(-1.1))
                .k(33, "pitch", 0, "lean", 0.6, "twist", 0.1, "rlx", -1.2, "rk", 1.3, "llx", 0.9, "lk", 0.2, "rax", -0.6, "ray", 0.1, "raz", 0.1,
                        "lax", 0.4, "laz", -0.4, "hx", -0.3, "ry", -0.05, b(-0.55))
                .k(38, "lean", 0.5)
                .k(44, READY_POSE)
                .put(id(LeiHeng.SHATTER));

        // Tanglecleaver (S3): the blade lifted upright and a round fired, then down into the crouch with it stood up before his face while
        // the gold ring charges (the hinge cocked at 20); the Blast (24) flies him flat at them, he lands in the lunge with it swept low
        // behind (30) and cleaves it round through everything (32), up over his shoulder, and stays crouched over it
        new Anim().k(0, READY_POSE)
                .k(4, "rax", -2.5, "ray", -0.1, "raz", 0.1, "lax", -0.3, "hx", -0.1, b(1.57))
                .k(7, "rax", -2.6)
                .k(11, CROUCH)
                .k(20, CROUCH, "lean", 0.5, "hx", -0.25)
                .k(23, CROUCH, "lean", 0.62, "ry", -0.12)
                .k(25, FLY)
                .k(29, FLY, "pitch", 58)
                .k(30.5f, LOW)
                .k(32, THRUST, "ray", 0.9, "twist", 0.4, "rz", 0.4)
                .k(35, "rax", -2.6, "ray", -0.8, "raz", -0.2, "twist", -0.5, "lean", 0.2, "lax", 0.3, b(2.4))
                .k(39, LOW, "rax", -0.5, "ray", 0.1, "raz", 0.1, "lax", 0.4, "laz", -0.4, "lean", 0.6, b(-0.5))
                .k(46, LOW, "rax", -0.5, "ray", 0.1, "raz", 0.1, "lax", 0.4, "laz", -0.4, "lean", 0.55, b(-0.5))
                .put(id(LeiHeng.TANGLE));

        // the ID's Tanglecleaver, three coins (Meursault_LeiHeng_S3): the blade lifted and fired, the crouch while the ring builds,
        // the Blast through them cutting (27), landed low; turned, aimed over the shoulder, the Blast back through them (42); crouched,
        // gone up off the ground with the blade back over his head (52-57) and slammed down (61), staying bent over it
        new Anim().k(0, READY_POSE)
                .k(3, "rax", -2.5, "ray", -0.1, "raz", 0.1, "lax", -0.3, "hx", -0.1, b(1.57))
                .k(7, "rax", -2.6)
                .k(10, CROUCH)
                .k(20, CROUCH, "lean", 0.5, "hx", -0.25)
                .k(23, CROUCH, "lean", 0.62, "ry", -0.12)
                .k(24.5f, FLY)
                .k(26, wind(1), "pitch", 25)
                .k(27.5f, sweep(1))
                .k(30, LOW, "rz", 0.4)
                .k(32, LOW, "rz", 0.3)
                .k(34, AIM)
                .k(38, AIM, "lean", 0.25, "ry", -0.05, "rlx", -0.6, "rk", 0.6, "llx", 0.6)
                .k(40, FLY, "pitch", 50)
                .k(41, wind(-1), "pitch", 20)
                .k(42.5f, sweep(-1))
                .k(45, LOW, "rz", 0.4)
                .k(47.5f, CROUCH)
                .k(51, CROUCH, "lean", 0.62, "ry", -0.12)
                .k(53, LEAP_AIR)
                .k(57, LEAP_AIR, "rax", -3.1, "lean", -0.25, b(2.9))
                .k(59, "pitch", 25, "rax", -1.7, "lax", -1.6, "lean", 0.3, "rlx", -0.6, "rk", 0.8, "llx", 0.2, "lk", 0.6, "hx", -0.1, b(0.8))
                .k(61, SLAM)
                .k(68, SLAM, "lean", 0.6)
                .k(74, SLAM, "lean", 0.55)
                .put(TANGLE3);

        // the ID's Flurry cutscene (Meursault_LeiHeng_S5), keyed to identity/ThumbFlurry's beats: lifted and fired, the long crouch,
        // through them; frozen low for the cut-in; turned, the big sweep; back through; aimed; through again; three spins round
        // them; the thrust; the finisher; slid back; crouched again; (gone in the smoke) up over them; the slam
        Anim fc = new Anim().k(0, READY_POSE)
                .k(3, "rax", -2.5, "ray", -0.1, "raz", 0.1, "lax", -0.3, "hx", -0.1, b(1.57))
                .k(6, "rax", -2.6)
                .k(10, CROUCH)
                .k(30, CROUCH, "lean", 0.5, "hx", -0.25)
                .k(33, CROUCH, "lean", 0.62, "ry", -0.12)
                .k(34.5f, FLY)
                .k(36, wind(1), "pitch", 25)
                .k(37.5f, sweep(1))
                .k(40, LOW, "rz", 0.45)
                .k(41, LOW, "rz", 0.45)
                .k(43, wind(1), "rax", -1.6, "ray", 1.3, "twist", 0.8, "lean", 0.05, b(0.4))
                .k(45, sweep(1), "ray", -1.2, "twist", -0.85, "rz", 0.5, "lean", 0.45)
                .k(47, CROUCH)
                .k(47.8f, FLY, "pitch", 55)
                .k(49, wind(-1), "pitch", 25)
                .k(50.5f, sweep(-1))
                .k(53, LOW, "rz", 0.4)
                .k(55, AIM)
                .k(60, AIM, "lean", 0.25, "ry", -0.05, "rlx", -0.6, "rk", 0.6, "llx", 0.6)
                .k(62.5f, FLY, "pitch", 50)
                .k(64, wind(1), "pitch", 20)
                .k(65.5f, sweep(1))
                .k(68, SPIN, "yaw", 0)
                .k(72, SPIN, "yaw", -360)
                .k(76, SPIN, "yaw", -720)
                .k(80, SPIN, "yaw", -1080)
                .k(81.5f, "yaw", -1080, "rax", -0.9, "ray", 0.3, "raz", 0, "lax", 0.4, "lay", 0, "laz", -0.3, "twist", 0.3, "lean", 0.05, "rlx", 0.2,
                        "rk", 0.2, "llx", -0.3, "lk", 0, b(0.0))
                .k(83, THRUST, "yaw", -1080, "rz", 0.3)
                .k(85, THRUST, "yaw", -1080)
                .k(87, wind(1), "yaw", -1080, "rax", -1.6, "ray", 1.2, "twist", 0.7)
                .k(89, sweep(1), "yaw", -1080, "ray", -1.2, "twist", -0.8, "rz", 0.55, "lean", 0.45)
                .k(92, LOW, "yaw", -1080, "rz", 0.5)
                .k(94, "yaw", -1080, "pitch", 0, "ry", -0.08, "lean", 0.45, "rlx", -0.55, "rk", 0.3, "llx", 0.75, "lk", 0, "rax", -0.25, "ray", 0.2,
                        "raz", 0.5, "lax", -0.3, "laz", -0.3, "twist", 0, "rz", 0, b(-0.4))
                .k(100, "yaw", -1080, "lean", 0.4)
                .k(104, "yaw", -1080, "rax", -2.5, "ray", -0.1, "raz", 0.1, "lax", -0.3, "hx", -0.1, b(1.57))
                .k(108, CROUCH, "yaw", -1080)
                .k(117, CROUCH, "yaw", -1080, "lean", 0.5, "hx", -0.25)
                .k(118.5f, CROUCH, "yaw", -1080, "lean", 0.68, "ry", -0.18)
                .k(121, CROUCH, "yaw", -1080, "lean", 0.62, "ry", -0.12)
                .k(123, LEAP_AIR, "yaw", -1080)
                .k(128, LEAP_AIR, "yaw", -1080)
                .k(136, LEAP_AIR, "yaw", -1080, "rax", -3.1, "lean", -0.25, b(2.9))
                .k(139, LEAP_AIR, "yaw", -1080, "rax", -3.15, "lean", -0.3, b(3.0))
                .k(141, "pitch", 30, "rax", -1.7, "lax", -1.6, "lean", 0.3, "rlx", -0.6, "rk", 0.8, "llx", 0.2, "lk", 0.6, "hx", -0.1, b(0.8))
                .k(143, SLAM, "yaw", -1080)
                .k(150, SLAM, "yaw", -1080, "rz", 0.45)
                .k(162, SLAM, "yaw", -1080, "lean", 0.6)
                .k(170, READY_POSE, "yaw", -1080);
        fc.put(FLURRY_CINE);

        // Overheated: slumped over it, the tip on the ground, breathing hard
        new Anim().k(0, ZERO, "lean", 0.3, "ry", -0.1, "rax", -0.45, "ray", 0.1, "lax", 0.25, "laz", -0.2, "hx", 0.35, "rlx", 0.25, "llx", -0.3,
                        b(-0.5))
                .k(40, "hx", 0.3)
                .put(id(LeiHeng.OVERHEAT));

        // the counter stance (S4): his left hand beckoning, the blade up and out at his right
        new Anim().k(0, READY_POSE)
                .k(5, "lax", -1.7, "lay", 0.5, "laz", -0.2, "rax", -0.5, "raz", 0.35, "ray", 0.2, "hx", -0.1, "twist", 0.15, b(1.2))
                .k(40, "hx", -0.12)
                .put(id(LeiHeng.COUNTER));
        new Anim().k(0, ZERO, "lax", -1.7, "lay", 0.5, "laz", -0.2, "rax", -0.5, "raz", 0.35, "ray", 0.2, "twist", 0.15, b(1.2))
                .k(2, "rax", -2.2, "ray", 0.5, "twist", 0.4, "lax", -0.4, "lay", 0, "laz", -0.1, b(2.0))
                .k(4, "rax", -0.8, "ray", -0.6, "twist", -0.5, "lean", 0.35, "rz", 0.3, b(-0.4))
                .k(9, "rz", 0.25)
                .k(14, READY_POSE)
                .put(id(LeiHeng.COUNTER_CUT));

        // the reload (S6, load_1..13): the blade swung up over his head, brought down and out at his right where it breaks open on its
        // hinge and hangs tip-down (the renderer opens it 5-20); held tip-down at his side while his left hand feeds the strip in
        // and goes to the cigar; swung up (snapped shut at 22) and down behind him to ready
        new Anim().k(0, READY_POSE)
                .k(3, "rax", -2.9, "ray", 0.2, "raz", 0.15, "lax", -0.2, "laz", -0.15, "hx", -0.1, b(2.3))
                .k(6, "rax", -0.75, "ray", 0.25, "raz", 0.45, "lax", -0.5, "lay", 0.3, "hx", 0.15, b(-1.2))
                .k(9, "rax", -0.45, "ray", 0.1, "raz", 0.2, "lax", -0.95, "lay", 0.75, "laz", 0, "hx", 0.3, b(-1.5))
                .k(11, "lax", -1.15)
                .k(13, "lax", -0.9)
                .k(15, "lax", -1.15)
                .k(17, "lax", -2.3, "lay", 0.35, "laz", -0.05, "hx", 0.05)
                .k(20, "lax", -2.25)
                .k(22, "rax", -1.75, "ray", 0.3, "raz", 0.2, "lax", -0.4, "lay", 0, "laz", -0.15, "hx", -0.05, b(0.9))
                .k(25, "rax", -0.25, "ray", -0.1, "raz", 0.35, "lax", 0.1, b(-0.9))
                .k(30, READY_POSE)
                .put(id(LeiHeng.RELOAD));

        // the approach (his 'move' sprite: how he closes in at the start of S1-S3): a short coil, then gliding in low and straight
        // along the ground, tilted hard forward, the blade levelled ahead at his hip like a lance, the left arm back, legs trailing;
        // straight into the thrust lunge as he arrives
        new Anim().k(0, READY_POSE)
                .k(2, "pitch", 0, "ry", -0.05, "lean", 0.5, "twist", -0.1, "rlx", -0.9, "rk", 0.9, "llx", 0.6, "lk", 0.2, "rax", -0.7, "ray", 0.1,
                        "lax", 0.4, "laz", -0.3, "hx", -0.2, b(-0.1))
                .k(3.5f, "pitch", 50, "ry", -0.12, "lean", 0.1, "twist", 0, "rlx", -0.25, "rk", 0.9, "llx", 0.75, "lk", 0.15, "rax", -1.35, "ray", -0.1,
                        "raz", 0.05, "lax", 0.95, "laz", -0.35, "hx", -0.7, b(1.1))
                .k(8, "pitch", 48, "ry", -0.12)
                .k(9.5f, THRUST, "rz", 0.3)
                .k(12, THRUST, "lean", 0.25, "rz", 0.3)
                .k(14, READY_POSE)
                .put(id(LeiHeng.LEAP));

        // the slide back (S1/S7 after the cut): low and leaning in, the front foot out, the coat thrown forward, the blade trailing low
        new Anim().k(0, READY_POSE)
                .k(2, "ry", -0.08, "lean", 0.45, "rlx", -0.55, "llx", 0.75, "rax", -0.25, "ray", 0.2, "raz", 0.5, "lax", -0.3, "laz", -0.3, b(-0.4))
                .k(9, "lean", 0.4)
                .k(12, READY_POSE)
                .put(id(LeiHeng.BACK));

        // the whistle: two fingers to his mouth
        new Anim().k(0, READY_POSE)
                .k(3, "lax", -2.6, "lay", 0.45, "laz", -0.1, "hx", -0.2)
                .k(16, "lax", -2.55)
                .k(22, READY_POSE)
                .put(id(LeiHeng.WHISTLE));

        // the Flurry (S5): six dashes, each one off the crouch with the blade stood up, the Blast and flying flat through them cutting
        // (alternate ways), landing low; then crouch, up and round in the air, the slam (66)
        Anim f = new Anim().k(0, READY_POSE);
        for (int d = 0; d < 6; d++) {
            float t = d * 10, s = d % 2 == 0 ? 1 : -1;
            f.k(t + 1, CROUCH)
                    .k(t + 2.5f, CROUCH, "lean", 0.6, "ry", -0.1)
                    .k(t + 3.5f, FLY)
                    .k(t + 4.5f, "pitch", 40, "rax", -1.4, "ray", 0.9 * s, "raz", 0, "twist", 0.5 * s, "lax", 0.4, b(0.1))
                    .k(t + 6.5f, "pitch", 15, "ray", -0.9 * s, "twist", -0.5 * s, "lean", 0.4, b(-0.1))
                    .k(t + 8.5f, LOW);
        }
        f.k(58, "pitch", 0, "ry", -0.1, "lean", 0.35, "rax", -0.9, "lax", -0.6, b(1.5), "yaw", 0)
                .k(60, "ry", 0.1, "lean", -0.05, "rax", -3.0, "lax", -2.8, "lay", -0.3, b(2.2), "rlx", -0.4, "llx", -0.6)
                .k(64, "yaw", -360)
                .k(66, "lean", 0.65, "ry", -0.12, "rz", 0.3, "rax", -0.35, "lax", -0.45, "twist", -0.2, "rlx", 0.85, "llx", -0.85, b(-0.15))
                .k(76, "ry", -0.1)
                .k(86, "ry", -0.1)
                .put(id(LeiHeng.FLURRY));

        // down on one knee, the blade planted; a light for the last cigar; looking up at them
        new Anim().k(0, READY_POSE)
                .k(3, ZERO, "lean", -0.2, "hx", -0.3, "rax", 0.2, "lax", 0.2, b(-0.6))
                .k(10, "ry", 0, "rlx", -1.4, "rk", 1.45, "llx", 0.12, "lk", 1.5, "lean", 0.3, "rax", -0.6, "ray", -0.1, "lax", 0.15, "laz", -0.15, "hx", 0.5,
                        b(-1.45))
                .k(26, "lax", -2.2, "lay", 0.4, "laz", -0.1, "hx", 0.3)
                .k(40, "lax", -2.25)
                .k(50, "lax", 0.15, "lay", 0, "laz", -0.15, "hx", -0.15, "lean", 0.22)
                .k(80, "hx", -0.2)
                .put(id(LeiHeng.KNEEL));

        // spared: up off his knee, head thrown back laughing, a hand on his belly; the blade swung low again
        new Anim().k(0, ZERO, "rlx", -1.4, "rk", 1.45, "llx", 0.12, "lk", 1.5, "lean", 0.22, "rax", -0.6, "ray", -0.1, "lax", 0.15, "laz", -0.15, "hx", -0.15,
                        b(-1.45))
                .k(10, "ry", 0, "rlx", 0, "rk", 0, "llx", 0, "lk", 0, "lean", 0, "rax", -0.3, b(-0.7))
                .k(16, "hx", -0.5, "lean", -0.15, "lax", -0.6, "lay", -0.5, "laz", 0)
                .k(32, "hx", -0.4, "lean", -0.1)
                .k(40, READY_POSE)
                .put(id(LeiHeng.SPARED));
    }
}
