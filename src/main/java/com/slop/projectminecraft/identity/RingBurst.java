package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.apocalypse.ApocalypseServer;
import com.slop.projectminecraft.apocalypse.Stasis;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.ring.RingEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Burst Forth the Pulsing Crimson under Your Skin as a cutscene (Rodion's S6, Déchaînement's second form), built like the Thumb's
 * Flurry (ThumbFlurry): one script both sides play from the same start (where you stood, where they stood), in script ticks, with
 * two slowed stretches. As the clip goes:
 * <ol>
 * <li>the wolf mask on, red threads drawn out of its mouth and wound round the bear arm, which runs red;</li>
 * <li>in low, the paw drawn back huge, the punch;</li>
 * <li>four dashes back and forth through them, gold cuts on each;</li>
 * <li>slid back crouched and coiled, the tail fanned; a frozen close-up of the mask with the name of it;</li>
 * <li>one long last dash through them in slow motion, whose coin lands on everyone near; a skid, a backflip away, stood.</li>
 * </ol>
 * The one it's started on is held where they stood (Stasis) and takes every coin; anyone else along a dash is cut once by it.
 */
public final class RingBurst {
    // ---- the beats (script ticks)
    public static final int MASK_ON = 14, STEP = 40, PUNCH = 52, X1 = 58, X2 = 68, X3 = 78, X4 = 88, TURN = 96, COIL = 100, CUTIN = 112,
            FINAL = 116, FIN_HIT = 118, ALL = 121, FLIP0 = 134, END = 164;
    public static final int[] CROSS = {X1, X2, X3, X4};
    /** Slowed stretches: {from, to, rate} (the cut-in near frozen, the last dash in slow motion). */
    static final float[][] SLOW = {{CUTIN, CUTIN + 2, 0.1f}, {FINAL + 1, FINAL + 4, 0.3f}};
    public static final int REAL_TOTAL = realOf(END);

    /** A coin: when, its base, the dash it cuts the rest along (-1: only them), and its paint. */
    public record Hit(int time, float base, int pass, int rouge, int bleu, int bleed, int sink, boolean touche) {}

    public static final Hit[] HITS = {
            new Hit(PUNCH, 6, -1, 1, 0, 1, 0, false),         // the punch
            new Hit(60, 3.5f, 0, 1, 0, 0, 0, false),          // the four dashes through (it's held for all of them: light paint)
            new Hit(70, 3.5f, 1, 0, 1, 0, 0, false),
            new Hit(80, 3.5f, 2, 0, 0, 0, 0, false),
            new Hit(90, 3.5f, 3, 0, 0, 0, 0, false),
            new Hit(FIN_HIT, 7, 4, 0, 0, 0, 0, true),         // the last dash
    };
    static final int[][] PASSES = {{X1, X1 + 4}, {X2, X2 + 4}, {X3, X3 + 4}, {X4, X4 + 4}, {FINAL, FINAL + 4}};

    public static double scriptTime(double real) {
        double cur = 0, r = real;
        for (float[] w : SLOW) {
            double before = w[0] - cur;
            if (r <= before) return cur + r;
            r -= before;
            cur = w[0];
            double span = (w[1] - w[0]) / w[2];
            if (r <= span) return cur + r * w[2];
            r -= span;
            cur = w[1];
        }
        return cur + r;
    }

    public static int realOf(double script) {
        double real = script;
        for (float[] w : SLOW) if (script > w[0]) real += (Math.min(script, w[1]) - w[0]) * (1 / w[2] - 1);
        return (int) Math.ceil(real);
    }

    public static boolean slow(double t) {
        for (float[] w : SLOW) if (t >= w[0] && t < w[1]) return true;
        return false;
    }

    // ---- the paths

    public final Vec3 p0, v0, f, r;
    public final double d;

    public RingBurst(Vec3 p0, Vec3 v0) {
        this.p0 = p0;
        this.v0 = v0;
        Vec3 to = v0.subtract(p0).multiply(1, 0, 1);
        this.f = to.lengthSqr() < 1e-3 ? new Vec3(0, 0, 1) : to.normalize();
        this.r = new Vec3(-f.z, 0, f.x);
        this.d = Mth.clamp(to.length(), 2, 12);
    }

    /** {time, forward, side, up, linear?}: where you are along the line from where you stood to them (d forward). */
    double[][] keys() {
        return new double[][]{
                {0, 0, 0, 0, 0}, {STEP, 0, 0, 0, 0}, {STEP + 4, d - 1.6, 0, 0, 0}, {X1, d - 1.6, 0, 0, 0},
                {X1 + 4, d + 3.2, 0, 0, 1}, {X1 + 8, d + 3.6, 0, 0, 0}, {X2, d + 3.6, 0, 0, 0},
                {X2 + 4, d - 3.2, 0, 0, 1}, {X2 + 8, d - 3.6, 0, 0, 0}, {X3, d - 3.6, 0, 0, 0},
                {X3 + 4, d + 3.2, 0, 0, 1}, {X3 + 8, d + 3.6, 0, 0, 0}, {X4, d + 3.6, 0, 0, 0},
                {X4 + 4, d - 3.4, 0, 0, 1}, {TURN, d - 3.8, 0, 0, 0}, {COIL, d - 4.6, 0, 0, 0}, {FINAL, d - 4.6, 0, 0, 0},
                {FINAL + 4, d + 5.0, 0, 0, 1}, {128, d + 6.4, 0, 0, 0}, {FLIP0, d + 6.4, 0, 0, 0},
                {FLIP0 + 6, d + 7.5, 0, 1.7, 0}, {FLIP0 + 12, d + 8.6, 0, 0, 0}, {END, d + 8.6, 0, 0, 0}};
    }

    @Nullable double[][] keys;

    Vec3 at(double fwd, double side, double up) {
        double g = p0.y + (v0.y - p0.y) * Mth.clamp(fwd / d, 0, 1);
        Vec3 h = p0.add(f.scale(fwd)).add(r.scale(side));
        return new Vec3(h.x, g + up, h.z);
    }

    /** Your feet at script time t. */
    public Vec3 player(double t) {
        if (keys == null) keys = keys();
        for (int i = 0; i < keys.length - 1; i++) {
            double[] a = keys[i], b = keys[i + 1];
            if (t >= b[0]) continue;
            double k = Mth.clamp((t - a[0]) / (b[0] - a[0]), 0, 1);
            if (b[4] == 0) k = k * k * (3 - 2 * k);
            return at(Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2]), Mth.lerp(k, a[3], b[3]));
        }
        double[] e = keys[keys.length - 1];
        return at(e[1], e[2], e[3]);
    }

    /** Which way you face (flat): turned round after each dash past them, and facing them through the backflip. */
    public Vec3 facing(double t) {
        boolean back = (t >= X2 - 3 && t < X3 - 3) || (t >= X4 - 3 && t < TURN) || t >= FLIP0 - 4;
        return back ? f.scale(-1) : f;
    }

    public static float yaw(Vec3 dir) {
        return (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
    }

    // ================================================================== the server's half

    @Nullable ServerLevel level;
    @Nullable LivingEntity target;
    double last = -1, now;
    @SuppressWarnings("unchecked")
    final Set<UUID>[] passHit = new Set[PASSES.length];

    RingBurst(ServerLevel level, ServerPlayer p, LivingEntity target, Vec3 v0) {
        this(p.position(), v0);
        this.level = level;
        this.target = target;
        for (int i = 0; i < passHit.length; i++) passHit[i] = new HashSet<>();
    }

    /** Starts it on them: held where they stand, you untouchable for its length, everyone near told. */
    static RingBurst begin(ServerPlayer p, LivingEntity target) {
        ServerLevel sl = p.serverLevel();
        double gy = target.getY();
        if (!target.onGround()) {
            BlockPos.MutableBlockPos m = BlockPos.containing(target.position()).mutable();
            for (int i = 0; i < 8 && sl.getBlockState(m.below()).getCollisionShape(sl, m.below()).isEmpty(); i++) m.move(0, -1, 0);
            gy = Math.max(m.getY(), target.getY() - 8);
        }
        Vec3 v0 = new Vec3(target.getX(), gy, target.getZ());
        RingBurst b = new RingBurst(sl, p, target, v0);
        Stasis.holdOne(sl, target, REAL_TOTAL + 4);
        ApocalypseServer.protect(p, REAL_TOTAL + 40);
        Network.sendNear(sl, p.position(), 96, FxPayload.at(FxPayload.RING_BURST, p.position()).to(v0).data(p.getId()));
        sound(sl, p.position(), ModSounds.RING_HOWL.get(), 1.4f, 1f);
        return b;
    }

    boolean cross(double t) {
        return t > last && t <= now;
    }

    boolean in(double a, double b) {
        return now >= a && now < b;
    }

    /** One real tick, {@code real} ticks in. */
    void tick(ServerPlayer p, RingKit.State s, int real) {
        ServerLevel sl = level;
        if (sl == null) return;
        now = scriptTime(real);
        Vec3 at = player(now), mid = at.add(0, 1, 0), head = at.add(0, 1.6, 0);
        if (cross(MASK_ON)) {
            sound(sl, head, ModSounds.RING_MASK.get(), 1.4f, 1f);
            sl.sendParticles(RingKit.WHITE, head.x, head.y, head.z, 6, 0.3, 0.3, 0.3, 0);
            sl.sendParticles(RingKit.RED, head.x, head.y, head.z, 8, 0.4, 0.4, 0.4, 0);
        }
        // the threads: out of the mask's mouth, then wound round the arm
        if (in(MASK_ON + 2, 28) && real % 2 == 0) {
            Vec3 mouth = head.add(facing(now).scale(0.35 + (now - MASK_ON) * 0.03)).add(0, -0.15, 0);
            sl.sendParticles(RingKit.THREAD, mouth.x, mouth.y, mouth.z, 3, 0.06, 0.06, 0.06, 0);
        }
        if (in(26, STEP) && real % 2 == 0) RingKit.threads(sl, p);
        if (cross(26)) sound(sl, mid, ModSounds.RING_THREADS.get(), 1f, 1f);
        if (cross(STEP)) sound(sl, mid, ModSounds.RING_DASH.get(), 1f, 1.1f);
        if (cross(PUNCH - 6)) sound(sl, mid, ModSounds.RING_SWELL.get(), 0.8f, 1.1f);
        for (int x : CROSS)
            if (cross(x)) sound(sl, mid, ModSounds.RING_DASH.get(), 1.2f, 1.0f + (x - X1) * 0.01f);
        if (cross(FINAL)) sound(sl, mid, ModSounds.RING_DASH.get(), 1.3f, 0.8f);
        // the paint streaking off each dash
        boolean dashing = in(FINAL, FINAL + 4);
        for (int x : CROSS) dashing |= in(x, x + 4);
        if (dashing) sl.sendParticles(RingKit.RED, mid.x, mid.y - 0.3, mid.z, 6, 0.3, 0.25, 0.3, 0);
        if (in(COIL, FINAL) && real % 3 == 0) sl.sendParticles(RingKit.RED, at.x, at.y + 0.1, at.z, 3, 0.4, 0.05, 0.4, 0);
        for (Hit h : HITS) if (cross(h.time())) hit(p, s, sl, h);
        if (cross(ALL)) {
            // the last coin: it lands on all of them
            for (LivingEntity e : MiddleKit.victims(p, at, 10, -2)) {
                s.hit.remove(e.getUUID());
                if (RingKit.strike(p, e, 8, 0.1f, 0.6f, 0, 0, 0, 0, true, s)) {
                    Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0);
                    sl.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                    sl.sendParticles(RingKit.GOLD, c.x, c.y, c.z, 16, 0.2, 0.8, 0.2, 0);
                }
                if (e == target) e.setDeltaMovement(Vec3.ZERO);
            }
            sound(sl, at, ModSounds.RING_SLAM.get(), 1.1f, 1.05f);
            RingKit.shake(sl, p, 24, 0.5);
        }
        if (cross(FLIP0)) sound(sl, mid, ModSounds.RING_GROWL.get(), 1f, 1.1f);
        last = now;
    }

    void hit(ServerPlayer p, RingKit.State s, ServerLevel sl, Hit h) {
        Vec3 at = player(h.time()), mid = at.add(0, 1.1, 0);
        sound(sl, mid, h.base() >= 4 ? ModSounds.RING_SPLAT.get() : ModSounds.RING_CLAW.get(), 1.4f,
                (slow(h.time()) ? 0.7f : 1f) * (0.92f + sl.random.nextFloat() * 0.16f));
        if (target != null && target.isAlive()) {
            s.hit.remove(target.getUUID());
            if (RingKit.strike(p, target, h.base(), 0.1f, 0.6f, h.rouge(), h.bleu(), h.bleed(), h.sink(), h.touche(), s)) {
                Vec3 c = target.position().add(0, target.getBbHeight() * 0.55, 0);
                sl.sendParticles(RingKit.RED, c.x, c.y, c.z, 18, 0.3, 0.5, 0.3, 0);
                sl.sendParticles(RingKit.GOLD, c.x, c.y, c.z, 10, 0.3, 0.5, 0.3, 0);
            }
            target.setDeltaMovement(Vec3.ZERO);
        }
        if (h.time() == PUNCH) RingKit.shake(sl, p, 20, 0.45);
        if (h.pass() < 0) return;
        for (LivingEntity e : along(p, h.pass())) {
            if (e == target || !passHit[h.pass()].add(e.getUUID())) continue;
            s.hit.remove(e.getUUID());
            RingKit.strike(p, e, h.base(), 0.1f, 0.6f, h.rouge(), h.bleu(), h.bleed(), h.sink(), false, s);
        }
    }

    /** Everyone within 1.5 blocks of a dash's path. */
    List<LivingEntity> along(ServerPlayer p, int pass) {
        int[] w = PASSES[pass];
        Vec3 a = player(w[0]), b = player(w[1]), m = a.add(b).scale(0.5);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : MiddleKit.victims(p, m, a.distanceTo(b) / 2 + 1.5, -2)) {
            Vec3 ab = b.subtract(a).multiply(1, 0, 1), ae = e.position().subtract(a).multiply(1, 0, 1);
            double k = ab.lengthSqr() < 1e-4 ? 0 : Mth.clamp(ae.dot(ab) / ab.lengthSqr(), 0, 1);
            if (ae.subtract(ab.scale(k)).length() <= 1.5 + e.getBbWidth() / 2) out.add(e);
        }
        return out;
    }

    static void sound(ServerLevel sl, Vec3 at, SoundEvent s, float vol, float pitch) {
        sl.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    /** Over (or cut short): them let go; you set down safe where the script ends if there's room, else where you started. */
    void end(ServerPlayer p, boolean land) {
        if (target != null && target.isAlive()) Stasis.release(target);
        ApocalypseServer.unprotect(p);
        ApocalypseServer.protect(p, 40);                                   // (a short grace to land in, not the rest of the cutscene)
        if (!land || level == null || p.level() != level) return;
        Vec3 to = player(END);
        if (!clear(p, to)) to = p0;
        p.teleportTo(to.x, to.y, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.hurtMarked = true;
    }

    boolean clear(ServerPlayer p, Vec3 at) {
        if (level == null) return false;
        net.minecraft.world.phys.AABB box = p.getDimensions(p.getPose()).makeBoundingBox(at);
        if (!level.noCollision(p, box) || level.containsAnyLiquid(box.inflate(0, 0.5, 0))) return false;
        BlockPos below = BlockPos.containing(at.x, at.y - 0.5, at.z);
        for (int i = 0; i < 3; i++, below = below.below())
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return true;
        return false;
    }
}
