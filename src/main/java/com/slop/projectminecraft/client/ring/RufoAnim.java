package com.slop.projectminecraft.client.ring;

import static com.slop.projectminecraft.client.middle.RicardoAnim.ZERO;
import static com.slop.projectminecraft.client.middle.RicardoAnim.o;

import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.client.middle.RicardoAnim.Anim;
import com.slop.projectminecraft.identity.RingBurst;
import com.slop.projectminecraft.identity.RingKit;
import com.slop.projectminecraft.ring.Rufo;
import net.minecraft.util.Mth;

/**
 * Rufo's moves as keyframes, on Ricardo's machinery (client/middle/RicardoAnim). Timed to her server beats (Rufo's *_T and PR_/BU_
 * constants) and copied from her own clips, frame by frame (_ref/rufo/RESEARCH.md "Motion notes": limbus-archive 1422 S1-S4,
 * Rodion 10915 S6; the 1422 SD sheet). Her bear arm is her LEFT (la*), her hand the right; the bird leg is the right.
 * <ul>
 * <li>the dash: low and nearly flat, the bear arm trailing, the front knee up (her move sprite);</li>
 * <li>Expression of Primary Colors: up beside them, a rising claw from low behind to high ahead that throws them back, then the paw
 * raised high and brought down into the floor, crouched (the cut runs along the ground to them);</li>
 * <li>Vehement Overpainting: a flat flying cut through them, a crouch past them, back through, skips home;</li>
 * <li>Déchaînement Primal: the right hand pulling threads across her chest, a deep lunge with the giant paw out, a punch, an
 * uppercut, a curled forward flip up after them, the slam (one leg kicked up behind);</li>
 * <li>Critique: coiled low, through them flat, then standing calm, her hand at her chin;</li>
 * <li>the mask: a hand to her face, bowed; then pulling threads out of the mask's mouth;</li>
 * <li>Burst Forth: threads, a coil, four flat dashes with crouched turns, a long last one, a backflip away.</li>
 * </ul>
 * Ids are {@link #BASE} + her pose, clear of the others'.
 */
public final class RufoAnim {
    private RufoAnim() {}

    public static final int BASE = 160, READY_ID = BASE + 30;
    /** The Docent Identity's own moves (a player in it; RingKitClient): Déchaînement Brutal, Trimming the Medium, its stance. */
    public static final int BRUTAL = BASE + 31, TRIM = BASE + 32, GUARD = BASE + 33;
    /** Burst Forth as the Identity's cutscene, keyed in its script ticks (identity/RingBurst). */
    public static final int BURST_CINE = BASE + 34;
    static boolean done;

    public static int id(int pose) {
        return BASE + pose;
    }

    /** Between moves: the bear arm hanging forward and loose, a little lean. */
    static final Object[] READY = o(ZERO, "lax", -0.15, "laz", -0.18, "rax", 0.05, "raz", 0.12, "rlx", 0.12, "llx", -0.12, "lean", 0.1, "hx", 0.05,
            "rk", 0, "lk", 0);
    /** The dash in: low, nearly flat, the paw trailing behind, the front knee up. */
    static final Object[] DASH = o("pitch", 0, "lean", 1.1, "ry", 0, "rz", 0, "rlx", -1.15, "rk", 0, "llx", 1.0, "lk", 0, "rlz", 0, "llz", 0,
            "lax", 0.9, "lay", 0.1, "laz", -0.35, "rax", 0.8, "ray", 0, "raz", 0.25, "hx", 0.15, "hz", 0, "twist", -0.15);
    /** Up beside them, the arm low and loose (skill1_1). */
    static final Object[] UPRIGHT = o(ZERO, "lax", 0.15, "laz", -0.3, "rax", -0.25, "raz", 0.35, "rlx", -0.2, "llx", 0.2, "lean", 0.05, "hx", 0.05,
            "rk", 0, "lk", 0);
    /** The claw wound low behind her. */
    static final Object[] WIND = o("lax", 0.95, "lay", 0.2, "laz", -0.4, "twist", -0.55, "lean", 0.35, "rlx", -0.55, "rk", 0.7, "llx", 0.45, "ry", 0,
            "rax", -0.6, "raz", 0.4, "hx", 0.05);
    /** ...and swung up through to high ahead of her. */
    static final Object[] SWING = o("lax", -2.85, "lay", -0.35, "laz", -0.15, "twist", 0.5, "lean", -0.12, "rlx", -0.15, "rk", 0.1, "llx", 0.3,
            "ry", 0, "rax", 0.5, "raz", 0.3, "hx", -0.08);
    /** On all fours, head low, both hands down at the floor (skill1_2). */
    /** Up again, the paw raised high over her for the downward slash (skill1_1 -> skill1_2). */
    static final Object[] RAISED = o(ZERO, "lax", -2.85, "lay", 0.1, "laz", -0.1, "twist", 0.3, "lean", -0.08, "rax", 0.35, "raz", 0.3, "rlx", -0.3,
            "llx", 0.3, "hx", -0.05);
    /** ...and brought down into the floor in front of her: crouched low, the paw on the ground ahead, the tail up (skill1_2). */
    static final Object[] CHOP = o("pitch", 0, "lean", 0.95, "ry", 0, "rz", 0, "rlx", -1.1, "rk", 0, "llx", 1.0, "lk", 0, "lax", -1.6, "lay", 0,
            "laz", -0.05, "rax", 0.6, "ray", 0, "raz", 0.35, "hx", 0.15, "twist", -0.2);
    /** Feet planted wide before the cut (skill2_1). */
    static final Object[] STANCE = o(ZERO, "rlx", -0.35, "llx", 0.35, "rlz", 0.12, "llz", -0.12, "lax", 0.4, "laz", -0.25, "rax", -0.35, "raz", 0.35,
            "lean", 0.15, "hx", 0.05, "rk", 0, "lk", 0);
    /** Flying flat through them, the paw out ahead along the cut. */
    static final Object[] FLAT = o("pitch", 55, "lean", 0.15, "ry", 0, "rz", 0, "lax", -1.5, "lay", -0.2, "laz", -0.1, "rax", 0.7, "ray", 0, "raz", 0.3,
            "rlx", 0.3, "rk", 0.2, "llx", 0.55, "lk", 0.3, "hx", -0.6, "twist", 0.3);
    /** Landed crouched and coiled, the paw down by her (skill2_5/6; the tail fanned up over her: the renderer). */
    static final Object[] COIL = o("pitch", 0, "lean", 0.85, "ry", 0, "rz", 0, "rlx", -1.1, "rk", 0, "llx", 1.0, "lk", 0, "lax", -0.95, "lay", 0,
            "laz", -0.25, "rax", -0.7, "ray", 0, "raz", 0.2, "hx", 0.1, "twist", 0);
    /** The threads: her right hand across her chest at the bear arm (skill3_2-10)... */
    static final Object[] THREADS_A = o(ZERO, "rax", -1.35, "ray", 0.75, "raz", -0.1, "lax", 0.05, "laz", -0.3, "hx", 0.18, "lean", 0.05, "rlx", -0.1,
            "llx", 0.1, "rk", 0, "lk", 0);
    /** ...and pulled out to her right, drawing them tight. */
    static final Object[] THREADS_B = o("rax", -1.05, "ray", -0.45, "raz", 0.55, "hx", 0.1, "twist", -0.1);
    /** The deep lunge with the giant paw thrust out ahead (skill3_11-12). */
    static final Object[] LUNGE = o(ZERO, "lean", 0.55, "rlx", -0.8, "llx", 1.0, "lax", -1.65, "lay", -0.1, "laz", 0.08,
            "rax", 0.55, "ray", -0.2, "raz", 0.35, "twist", 0.5, "hx", 0);
    /** Curled tight in the air (skill3_19/20). */
    static final Object[] TUCK = o("lean", 0.6, "ry", 0, "rz", 0, "rlx", -1.6, "rk", 2.2, "llx", -1.4, "lk", 2.2, "lax", -2.4, "lay", 0, "laz", -0.2,
            "rax", -1.0, "ray", 0, "raz", 0.3, "hx", 0.2, "twist", 0);
    /** The slam: bent over the paw driven down, one leg kicked up behind (skill3_21/22). */
    static final Object[] SLAM = o("lean", 1.2, "ry", 0, "lax", -1.35, "lay", 0, "laz", 0.05, "rlx", 1.7, "rk", 0, "llx", -0.9, "lk", 0, "rax", 0.4,
            "raz", 0.5, "hx", 0.25, "twist", 0.2);
    /** Calm, behind them, her hand at her chin (skill4_1-3). */
    static final Object[] CALM = o(ZERO, "rax", -2.05, "ray", 0.55, "raz", -0.05, "lax", 0.05, "laz", -0.15, "hx", 0.2, "hz", 0.06, "rlx", 0.05,
            "llx", -0.05, "rk", 0, "lk", 0);
    /** A hand to her face, bowed (skill5_1-4)... */
    static final Object[] MASK_HAND = o(ZERO, "rax", -2.45, "ray", 0.35, "lean", 0.25, "hx", 0.4, "lax", 0.1, "laz", -0.25, "rk", 0, "lk", 0);
    /** ...threads pulled out of the mask's mouth (skill5_5-10). */
    static final Object[] MASK_PULL = o(ZERO, "rax", -1.65, "ray", -0.15, "raz", 0.15, "twist", 0.25, "hx", 0.05, "lax", 0.1, "laz", -0.3, "rk", 0, "lk", 0);
    /** Hurt to the end: bent, a hand at her chest. */
    static final Object[] STAGGER = o(ZERO, "lean", 0.45, "rax", -1.55, "ray", 0.65, "raz", -0.1, "lax", 0.35, "laz", -0.35, "rlx", -0.5,
            "llx", 0.4, "hx", 0.35);

    public static void init() {
        if (done) return;
        done = true;
        new Anim().k(0, READY).put(READY_ID);

        new Anim().k(0, READY).k(2, DASH).k(10, DASH, "lax", 0.4).k(Rufo.DASH_T, READY).put(id(Rufo.DASH));

        new Anim().k(0, DASH).k(3, DASH, "lax", -0.2).k(4, WIND).k(6, SWING).k(12, SWING, "lax", -2.55, "twist", 0.35).k(Rufo.ENTRANCE_T, READY)
                .put(id(Rufo.ENTRANCE));

        // ---- Expression of Primary Colors (S1, 3.2 s)
        new Anim().k(0, READY).k(2, DASH).k(9, DASH, "lax", -0.6).k(13, UPRIGHT).k(18, WIND).k(21, SWING).k(26, SWING, "lax", -2.6, "twist", 0.35)
                .k(30, RAISED).k(32, RAISED, "lax", -3.05).k(34, CHOP).k(37, CHOP, "lean", 0.85, "hx", 0.1).k(56, CHOP, "lean", 0.8)
                .k(Rufo.PRIMARY_T, READY).put(id(Rufo.PRIMARY));

        // ---- Vehement Overpainting (S2, 3.8 s)
        new Anim().k(0, READY).k(2, DASH).k(8, DASH).k(10, STANCE).k(14, STANCE, "lean", 0.5, "rlx", -0.7, "llx", 0.7, "lax", 0.9).k(16, FLAT)
                .k(21, FLAT, "lax", 0.5, "twist", -0.2).k(24, COIL).k(34, COIL).k(37, FLAT).k(42, FLAT, "lax", 0.5, "twist", -0.2).k(46, COIL)
                .k(50, STANCE, "ry", 0.15).k(54, STANCE, "ry", 0).k(58, STANCE, "ry", 0.15).k(62, STANCE, "ry", 0).k(Rufo.OVERPAINT_T, READY)
                .put(id(Rufo.OVERPAINT));

        // ---- Déchaînement Primal (S3, 7.9 s)
        new Anim().k(0, READY).k(2, DASH).k(8, DASH).k(11, UPRIGHT).k(14, THREADS_A).k(20, THREADS_B).k(26, THREADS_A).k(31, THREADS_B)
                .k(34, THREADS_A).k(Rufo.PR_GIANT + 2, LUNGE).k(46, LUNGE, "lax", -1.2, "twist", 0.2).k(Rufo.PR_PUNCH, LUNGE, "lax", -1.65, "twist", 0.65,
                        "lean", 0.45, "rz", 0.3).k(54, "rz", 0.3).k(60, "rz", 0).k(66, UPRIGHT).k(73, WIND).k(77, SWING).k(82, "lax", -2.6, "twist", 0.35)
                .k(84, UPRIGHT, "lean", 0.4, "rlx", -0.9, "llx", -0.9, "hx", 0.1).k(88, TUCK, "pitch", 0)
                .k(102, TUCK, "pitch", 360).k(Rufo.PR_SLAM - 4, TUCK, "pitch", 360, "lax", -3.0, "lean", 0.2, "rk", 0.6, "lk", 0.6, "rlx", -0.4, "llx", 0.3)
                .k(Rufo.PR_SLAM, SLAM, "pitch", 360).k(150, SLAM, "pitch", 360).k(Rufo.PRIMAL_T, READY, "pitch", 360).put(id(Rufo.PRIMAL));

        // ---- Critique (S4, 4.4 s)
        new Anim().k(0, READY).k(6, COIL).k(11, COIL).k(12, FLAT).k(17, FLAT, "lax", 0.4).k(22, CALM).k(60, CALM, "hz", 0.12).k(74, READY)
                .put(id(Rufo.CRITIQUE));

        // ---- the mask
        new Anim().k(0, READY).k(8, MASK_HAND).k(18, MASK_HAND, "lean", 0.35, "hx", 0.5).k(22, MASK_HAND, "hx", -0.1, "lean", 0).k(28, MASK_PULL)
                .k(40, MASK_PULL, "rax", -1.35, "ray", -0.55, "raz", 0.45).k(48, MASK_PULL, "hx", -0.3).k(Rufo.MASK_T - 6, READY).put(id(Rufo.MASK));

        // ---- Burst Forth (Rodion S6)
        Anim b = new Anim().k(0, READY).k(6, MASK_PULL).k(16, MASK_PULL, "rax", -1.3, "ray", -0.6, "raz", 0.5).k(24, MASK_PULL).k(Rufo.BU_THREADS, COIL)
                .k(38, COIL);
        for (int s : new int[]{40, 58, 76, 94}) b.k(s, FLAT).k(s + 7, FLAT, "lax", 0.5).k(s + 9, COIL).k(s + 16, COIL);
        b.k(Rufo.BU_FINAL - 1, COIL).k(Rufo.BU_FINAL, FLAT).k(Rufo.BU_FINAL + 8, FLAT, "lax", 0.5).k(124, COIL).k(128, TUCK, "pitch", 0)
                .k(140, TUCK, "pitch", -360).k(146, COIL, "pitch", -360).k(160, READY, "pitch", -360).k(Rufo.BURST_T, READY, "pitch", -360)
                .put(id(Rufo.BURST));

        // ---- the Identity's (Rodion's S3): threads bitten into the arm, the paw swollen and drawn back, the punch through them,
        //      crouched past them, a spin, a long dash through with the paw thrust ahead, a skid to a stop
        new Anim().k(0, READY).k(3, UPRIGHT).k(6, THREADS_A).k(10, THREADS_B).k(14, THREADS_A).k(18, THREADS_B).k(RingKit.BR_GIANT + 2, LUNGE)
                .k(25, LUNGE, "lax", -1.2, "twist", 0.2).k(RingKit.BR_PUNCH, LUNGE, "lax", -1.65, "twist", 0.65, "lean", 0.45).k(33, COIL).k(37, COIL)
                .k(39, WIND).k(RingKit.BR_SPIN, SWING, "yaw", 180).k(44, SWING, "yaw", 360).k(47, COIL, "yaw", 360).k(RingKit.BR_DASH - 1, COIL, "yaw", 360)
                .k(RingKit.BR_DASH, DASH, "lax", -1.65, "laz", 0.05, "yaw", 360).k(58, DASH, "lax", -1.6, "yaw", 360).k(RingKit.BR_LAST, CHOP, "yaw", 360)
                .k(70, CHOP, "lean", 0.8, "yaw", 360).k(RingKit.BRUTAL_K, READY, "yaw", 360).put(BRUTAL);
        // (Rodion's S5, the counter): leapt in tucked, the claw raised and brought down, a spinning cut, landed crouched past them
        new Anim().k(0, STANCE).k(RingKit.TR_LEAP, TUCK, "pitch", 0).k(6, RAISED, "lean", 0.15).k(RingKit.TR_HIT1, CHOP).k(12, WIND)
                .k(14, SWING, "yaw", 180).k(RingKit.TR_HIT2, SWING, "yaw", 360, "lax", -2.6).k(20, COIL, "yaw", 360).k(28, COIL, "yaw", 360)
                .k(RingKit.TRIM_K, READY, "yaw", 360).put(TRIM);
        // Burst Forth, the Identity's cutscene (Rodion's S6, keyed to RingBurst's script): the mask on, threads out of its mouth and
        // wound round the arm, in low, the paw drawn back and punched, four flat dashes through them, slid back coiled, the long last
        // dash, a skid with the paw on the floor, a backflip away
        Anim c = new Anim().k(0, READY).k(5, MASK_HAND).k(11, MASK_HAND, "lean", 0.35, "hx", 0.5).k(RingBurst.MASK_ON, MASK_HAND, "hx", -0.1, "lean", 0)
                .k(18, MASK_PULL).k(24, MASK_PULL, "rax", -1.35, "ray", -0.55, "raz", 0.45).k(28, THREADS_A).k(32, THREADS_B).k(35, THREADS_A)
                .k(38, THREADS_B).k(RingBurst.STEP, DASH).k(43, DASH).k(45, LUNGE).k(50, LUNGE, "lax", -1.2, "twist", 0.2)
                .k(RingBurst.PUNCH, LUNGE, "lax", -1.65, "twist", 0.65, "lean", 0.45).k(56, COIL);
        for (int x : RingBurst.CROSS) c.k(x - 1, COIL).k(x, FLAT).k(x + 3, FLAT, "lax", 0.5).k(x + 5, COIL);
        c.k(RingBurst.CUTIN, COIL).k(RingBurst.FINAL - 1, COIL).k(RingBurst.FINAL, FLAT).k(RingBurst.FINAL + 4, FLAT, "lax", 0.5).k(122, CHOP)
                .k(130, CHOP, "lean", 0.8).k(132, COIL).k(RingBurst.FLIP0, TUCK, "pitch", 0).k(144, TUCK, "pitch", -360).k(147, COIL, "pitch", -360)
                .k(158, READY, "pitch", -360).k(RingBurst.END, READY, "pitch", -360).put(BURST_CINE);
        // the counter stance
        new Anim().k(0, READY).k(3, STANCE).k(60, STANCE, "lean", 0.15).put(GUARD);

        // ---- her end: staggering, a claw through the door, down on her knees, face down in the paint
        new Anim().k(0, READY).k(6, STAGGER).k(20, STAGGER, "hz", 0.15).k(26, WIND, "lean", 0.5).k(32, SWING, "lean", 0.2).k(38, STAGGER)
                .k(46, STAGGER, "rlx", -0.95, "llx", 0.8, "rax", -0.3, "lax", -0.5, "hx", 0.45, "lean", 0.6)
                .k(58, "pitch", 80, "ry", -0.95, "lean", 0.1, "rlx", 0, "llx", 0, "lax", -2.8, "rax", -2.6, "hx", 0)
                .k(Rufo.DEATH_T, "pitch", 80).put(id(Rufo.DEATH));
    }

    /** The pose for her now (her move, else {@code own}), blended in from where she was. */
    static float[] pose(Rufo r, float age, float[] own) {
        float k = age - r.animAt;
        int a = r.anim();
        return RicardoAnim.poseAt(a == Rufo.NONE ? -1 : id(a), k, k, r.blendFrom, own);
    }

    /**
     * How far (blocks, unscaled) her hips must come down so her lowest foot, or hand when she's down on them, just meets the floor.
     * Her legs have no knees: a bent knee is drawn as the leg turned half of it (foldKnees), so that is what's measured. Arms hang
     * from the shoulders, 10 px above the hips times the lean's cosine, and add the lean.
     */
    public static float ground(float[] v) {
        float a = v[RicardoAnim.LEAN];
        float fr = v[RicardoAnim.RLX] + v[RicardoAnim.RK] * 0.5f, fl = v[RicardoAnim.LLX] + v[RicardoAnim.LK] * 0.5f;
        float feet = 12 * Math.max(Mth.cos(fr) * Mth.cos(v[RicardoAnim.RLZ]), Mth.cos(fl) * Mth.cos(v[RicardoAnim.LLZ]));
        float hands = 10 * Math.max(Mth.cos(v[RicardoAnim.RAX] + a) * Mth.cos(v[RicardoAnim.RAZ]), Mth.cos(v[RicardoAnim.LAX] + a) * Mth.cos(v[RicardoAnim.LAZ]))
                - 10 * Mth.cos(a);
        return (12 - Math.max(feet, hands)) / 16f;
    }

    /** How red the bear arm runs (the threads drawn tight), 0 to 1. */
    static float red(Rufo r, float age) {
        float k = age - r.animAt;
        if (r.anim() == Rufo.PRIMAL) return RicardoAnim.smooth((k - Rufo.PR_SWELL) / 22f) * (1 - RicardoAnim.smooth((k - 62) / 10f));
        if (r.anim() == Rufo.BURST) return RicardoAnim.smooth(k / 26f) * (1 - RicardoAnim.smooth((k - 126) / 10f));
        return 0;
    }

    /** How giant the paw has grown (Déchaînement's lunge and punch), 0 to 1. */
    static float giant(Rufo r, float age) {
        if (r.anim() != Rufo.PRIMAL) return 0;
        float k = age - r.animAt;
        return RicardoAnim.smooth((k - Rufo.PR_GIANT) / 4f) * (1 - RicardoAnim.smooth((k - 56) / 6f));
    }

    /** How far the tail's fanned up over her back (the coils before a dash), 0 to 1. */
    static float fan(Rufo r, float age) {
        float k = age - r.animAt;
        return switch (r.anim()) {
            case Rufo.CRITIQUE -> win(k, 4, 14);
            case Rufo.OVERPAINT -> win(k, 22, 36);
            case Rufo.BURST -> Math.max(win(k, 28, 40), win(k, 102, 115));
            default -> 0;
        };
    }

    static float win(float k, float a, float b) {
        return RicardoAnim.smooth((k - a) / 3f) * (1 - RicardoAnim.smooth((k - b) / 3f));
    }
}
