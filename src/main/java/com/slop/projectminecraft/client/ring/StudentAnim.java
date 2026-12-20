package com.slop.projectminecraft.client.ring;

import static com.slop.projectminecraft.client.middle.RicardoAnim.ZERO;
import static com.slop.projectminecraft.client.middle.RicardoAnim.o;

import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.client.middle.RicardoAnim.Anim;
import com.slop.projectminecraft.ring.FauvistStudent;

/**
 * The Fauvist Students' moves as keyframes, on Ricardo's machinery (client/middle/RicardoAnim). Copied from their own SD skill
 * sheets (_ref/rufo/game 91043 Bear A, 91045 Bird A):
 * <ul>
 * <li>bear Wildstroke (skill1): the paw raised over the head, a low lunge sweeping it along the ground, a rising swipe;</li>
 * <li>bear Dessin Rapide (skill2): a crouched shoulder dash, the paw thrown back then thrust, an uppercut;</li>
 * <li>bear Paint and Unfurl (skill3): a running dash with the paw dragged low, a slam, the arm raised over the head as it swells
 * (the free hand at the mask), a huge lunge with the paw out ahead, a leap and a slam;</li>
 * <li>bird Artwork Preparation (skill1): wings spread, a slash across with the right, back with the left;</li>
 * <li>bird Brisk Expression (skill2): a wing raised over, crossed guard, a slash each way, both thrown wide;</li>
 * <li>bird Finishing Touch (skill3): a slash each way, a crouched dash through with the wings swept back, the wings raised high,
 * two deep low sweeps, up and down again (red).</li>
 * </ul>
 * And the critique: studying the canvas (a hand at the chin, the head cocked), pointing at the painter for the verdict.
 * Ids are {@link #BASE} + their pose, clear of the others'.
 */
public final class StudentAnim {
    private StudentAnim() {}

    public static final int BASE = 120, READY_BEAR = BASE + 30, READY_BIRD = BASE + 31;
    static boolean done;

    public static int id(int pose) {
        return BASE + pose;
    }

    /** The bear between moves: a little crouched, the big paw hanging forward. */
    static final Object[] BEAR = o(ZERO, "rax", -0.25, "raz", 0.12, "lax", 0.05, "laz", -0.1, "lean", 0.12, "rlx", 0.12, "llx", -0.12, "hx", 0.1);
    /** The bird: wings half open off the shoulders. */
    static final Object[] BIRD = o(ZERO, "rax", -0.15, "raz", 0.45, "lax", -0.15, "laz", -0.45, "lean", 0.05, "rlx", 0.1, "llx", -0.1);

    public static void init() {
        if (done) return;
        done = true;
        new Anim().k(0, BEAR).put(READY_BEAR);
        new Anim().k(0, BIRD).put(READY_BIRD);

        // ---- the critique
        new Anim().k(0, ZERO).k(6, ZERO, "lax", -2.05, "lay", 0.75, "laz", 0.15, "hx", 0.18, "hz", 0.28, "lean", -0.06, "rax", -0.1, "raz", 0.1,
                        "rlx", 0.05, "llx", -0.05)
                .k(40, "hz", 0.12, "hx", 0.25).k(70, "hz", 0.32, "hx", 0.12).k(110, "hz", 0.2).put(StudentAnim.id(FauvistStudent.STUDY));
        new Anim().k(0, ZERO).k(5, ZERO, "rax", -1.65, "ray", 0.05, "raz", 0.05, "lax", 0.1, "laz", -0.15, "lean", 0.06, "hx", -0.08, "twist", -0.2)
                .k(30, "rax", -1.55).k(60, "rax", -1.6).put(StudentAnim.id(FauvistStudent.POINT));

        // ---- the bear
        new Anim().k(0, BEAR)
                .k(6, "rax", -2.95, "ray", 0.1, "raz", 0.2, "lean", -0.15, "twist", 0.35, "lax", 0.4, "laz", -0.3, "rlx", 0.2, "llx", -0.3)
                .k(10, "rax", -0.55, "ray", -0.55, "raz", 0.3, "lean", 0.62, "twist", -0.5, "rlx", 0.8, "llx", -0.95, "lk", 0.6, "ry", -0.25, "rz", 0.3,
                        "lax", 0.6, "hx", -0.25)
                .k(14, "ray", -0.85, "twist", -0.6)
                .k(20, "rax", -2.65, "ray", 0.3, "raz", 0.35, "lean", -0.12, "twist", 0.45, "rlx", -0.3, "llx", 0.25, "lk", 0, "ry", 0.05, "rz", 0.1,
                        "lax", 0.3, "hx", 0)
                .k(30, BEAR).put(StudentAnim.id(FauvistStudent.BEAR_S1));
        new Anim().k(0, BEAR)
                .k(5, "lean", 0.5, "twist", -0.6, "rax", -0.3, "ray", 0.2, "rlx", 0.5, "llx", -0.9, "lk", 1.0, "ry", -0.15)
                .k(8, "rz", 0.5, "lean", 0.45, "twist", -0.7)
                .k(12, "rax", 0.9, "ray", 0.1, "twist", 0.4, "lean", 0.35, "rlx", 0.9, "llx", -1.0, "lk", 0.4, "rz", 0.3)
                .k(14, "rax", -1.5, "ray", 0, "twist", -0.5, "lean", 0.5, "rz", 0.6)
                .k(18, "lean", 0.6, "rax", -0.4, "ry", -0.22, "rz", 0.4)
                .k(21, "rax", -3.0, "raz", 0.1, "lean", -0.25, "twist", 0.3, "rlx", -0.2, "llx", 0.1, "lk", 0, "ry", 0.15, "rz", 0.2)
                .k(34, BEAR).put(StudentAnim.id(FauvistStudent.BEAR_S2));
        new Anim().k(0, BEAR)
                .k(3, "lean", 0.55, "rax", -0.5, "raz", 0.15, "rlx", -0.9, "llx", 0.8, "pitch", 12, "lax", 0.8)
                .k(6, "rlx", 0.8, "llx", -0.9)
                .k(8, "rax", -2.8, "lean", 0.2, "pitch", 0, "rlx", 0.3, "llx", -0.4)
                .k(11, "rax", -0.3, "lean", 0.72, "ry", -0.3, "rlx", 0.6, "llx", -0.7)
                .k(14, BEAR)
                .k(18, "rax", -2.9, "ray", 0.25, "raz", -0.45, "lax", -2.1, "lay", 0.7, "laz", 0.1, "hx", 0.2, "lean", -0.08)
                .k(FauvistStudent.SWELL + 12, "raz", -0.5, "hx", 0.12)
                .k(FauvistStudent.LUNGE - 4, "rax", -3.05, "raz", -0.3, "lean", -0.18, "rlx", 0.2, "llx", -0.3)
                .k(FauvistStudent.LUNGE, "rax", -1.6, "ray", 0, "raz", 0.1, "lax", 0.6, "lay", 0, "laz", -0.2, "lean", 0.5, "twist", -0.4, "rlx", 0.95,
                        "llx", -1.1, "lk", 0.5, "ry", -0.3, "rz", 0.4, "hx", -0.2)
                .k(52, "rz", 0.5)
                .k(56, "lean", 0.6, "ry", -0.4, "rax", 0.6, "twist", 0, "rz", 0.2)
                .k(60, "rax", -3.0, "rlx", -0.8, "llx", -0.4, "lk", 0.8, "lean", -0.1, "ry", 0)
                .k(66, "lean", 0.8, "rax", -0.2, "ry", -0.35, "rlx", -1.0, "llx", 0.8, "lk", 0.2)
                .k(76, BEAR).put(StudentAnim.id(FauvistStudent.BEAR_S3));

        // ---- the bird
        new Anim().k(0, BIRD)
                .k(5, "raz", 1.4, "laz", -1.4, "rax", -0.3, "lax", -0.3, "lean", -0.1)
                .k(10, "rax", -1.5, "ray", -0.9, "raz", 0.2, "twist", -0.5, "lean", 0.35, "rlx", 0.6, "llx", -0.8, "rz", 0.25)
                .k(14, "ray", -1.1)
                .k(18, "lax", -1.5, "lay", 0.9, "laz", -0.2, "twist", 0.5, "rax", -0.3, "ray", 0, "raz", 1.0, "rz", 0.35)
                .k(28, BIRD).put(StudentAnim.id(FauvistStudent.BIRD_S1));
        new Anim().k(0, BIRD)
                .k(5, "rax", -3.0, "raz", 0.3, "lean", -0.1)
                .k(8, "rax", -1.2, "ray", -1.0, "raz", 0.1, "lax", -1.2, "lay", 1.0, "laz", -0.1, "lean", 0.2)
                .k(12, "rax", -0.6, "ray", 0.6, "raz", 0.8, "twist", 0.4, "lean", 0.4, "rlx", 0.5, "llx", -0.6)
                .k(18, "lax", -0.6, "lay", -0.6, "laz", -0.8, "twist", -0.4)
                .k(24, "raz", 1.3, "laz", -1.3, "rax", -0.8, "lax", -0.8, "ray", 0, "lay", 0, "twist", 0)
                .k(30, BIRD).put(StudentAnim.id(FauvistStudent.BIRD_S2));
        new Anim().k(0, BIRD)
                .k(6, "rax", -1.4, "ray", -0.8, "raz", 0.3, "twist", -0.4, "lean", 0.3)
                .k(12, "lax", -1.4, "lay", 0.8, "laz", -0.3, "twist", 0.4, "rax", -0.3, "ray", 0)
                .k(18, "pitch", 35, "lean", 0.3, "rax", 0.8, "lax", 0.8, "raz", 0.4, "laz", -0.4, "lay", 0, "twist", 0, "rlx", 0.5, "llx", -0.6)
                .k(26, "pitch", 0, "lean", 0.5, "ry", -0.2)
                .k(32, "rax", -2.9, "lax", -2.9, "raz", 0.5, "laz", -0.5, "lean", -0.2, "hx", -0.3, "ry", 0, "rlx", 0.1, "llx", -0.1)
                .k(40, "raz", 0.6, "laz", -0.6)
                .k(44, "lean", 0.7, "ry", -0.35, "rax", -0.5, "ray", -1.0, "raz", 0.9, "twist", -0.5, "rlx", 0.9, "llx", -1.0, "lk", 0.4, "hx", 0)
                .k(50, "lax", -0.5, "lay", 1.0, "laz", -0.9, "twist", 0.5, "ray", 0)
                .k(54, "rax", -2.6, "lax", -2.6, "raz", 0.8, "laz", -0.8, "lay", 0, "lean", -0.15, "ry", 0.1, "twist", 0)
                .k(58, "rax", -0.8, "lax", -0.8, "raz", 0.3, "laz", -0.3, "lean", 0.45, "ry", -0.25)
                .k(66, BIRD).put(StudentAnim.id(FauvistStudent.BIRD_S3));
    }

    /** The pose for this Student now (their move, else {@code own}), blended in from where they were. */
    static float[] pose(FauvistStudent s, float age, float[] own) {
        float k = age - s.animAt;
        int a = s.anim();
        return RicardoAnim.poseAt(a == FauvistStudent.NONE ? -1 : id(a), k, k, s.blendFrom, own);
    }
}
