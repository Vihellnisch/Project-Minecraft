package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.abno.toad.ToadEffects;
import com.slop.projectminecraft.apocalypse.ApocalypseServer;
import com.slop.projectminecraft.apocalypse.Stasis;
import com.slop.projectminecraft.middle.Ricardo;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.thumb.ThumbEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Savage Tigerslayer's Perfected Flurry of Blades as a cutscene (Meursault_LeiHeng_S5), built like Furioso: one script both sides
 * play from the same start (where you stood, where they stood), in script ticks, with two slowed stretches. The four parts of it:
 * <ol>
 * <li>the charge: the blade lifted and a round fired, down into the crouch with it stood up while the gold ring builds, the Blast;</li>
 * <li>the passes: through them; a frozen cut-in on you, the name of it; turned, the big sweep; back through them; aimed over the
 * shoulder, through again; once round them in three spinning arcs; the thrust into them; the finisher through them;</li>
 * <li>the second charge: slid back, crouched, the ring bursting, the Blast;</li>
 * <li>the finale: gone in smoke, high over them, a white flash, the slam down in slow motion, landed past them.</li>
 * </ol>
 * The main one's held where they stood (Stasis) and takes every cut; anyone else within reach of a pass is cut once by it, and
 * the slam takes everyone round it. The Savage rounds go at the game's three coins: the first pass (Tremor), the finisher (Burn),
 * the slam (a Tremor Burst three times).
 */
public final class ThumbFlurry {
    // ---- the beats (script ticks)
    public static final int FIRE = 5, CROUCH = 9, GO1 = 34, PAST1 = 40, CUTIN = 40, SWING = 41, BACK0 = 47, BACK1 = 53, GO2 = 62, PAST2 = 68,
            SPIN0 = 68, SPIN1 = 80, IMPACT = 83, FIN0 = 85, FIN1 = 92, SLIDE1 = 100, BURST = 118, GO3 = 122, APPEAR = 128, FLASH = 138,
            SLAM0 = 139, SLAM = 143, LAND = 150, END = 170;
    /** Slowed stretches: {from, to, rate} (the cut-in near frozen, the slam in slow motion). */
    static final float[][] SLOW = {{CUTIN, CUTIN + 1, 0.1f}, {FLASH - 1, SLAM + 4, 0.35f}};
    public static final int REAL_TOTAL = realOf(END);

    /** A cut: when, its base, which Savage coin it is (0: none), which pass it cuts the rest along (-1: only them). */
    public record Hit(int time, float base, int coin, int pass) {}

    public static final Hit[] HITS = {
            new Hit(37, 6, 1, 0),               // through them
            new Hit(45, 6, 0, -1),              // turned, the big sweep reaching back to them
            new Hit(50, 6, 0, 1),               // back through
            new Hit(65, 6, 0, 2),               // through again off the aim
            new Hit(71, 4, 0, 3), new Hit(75, 4, 0, -1), new Hit(79, 4, 0, -1),  // the spin round them
            new Hit(IMPACT, 7, 0, -1),          // the thrust
            new Hit(89, 9, 2, 4),               // the finisher, through them
            new Hit(SLAM, 16, 3, 5),            // the slam
    };
    /** The passes' stretches (the rest are cut along the path between). */
    static final int[][] PASSES = {{GO1, PAST1}, {BACK0, BACK1}, {GO2, PAST2}, {SPIN0, SPIN1}, {FIN0, FIN1}, {SLAM, SLAM}};

    /** Script time at {@code real} ticks in. */
    public static double scriptTime(double real) {
        return scriptTime(real, SLOW);
    }

    static double scriptTime(double real, float[][] slow) {
        double cur = 0, r = real;
        for (float[] w : slow) {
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

    static int realOf(double script) {
        return realOf(script, SLOW);
    }

    static int realOf(double script, float[][] slow) {
        double real = script;
        for (float[] w : slow) if (script > w[0]) real += (Math.min(script, w[1]) - w[0]) * (1 / w[2] - 1);
        return (int) Math.ceil(real);
    }

    public static boolean slow(double t) {
        for (float[] w : SLOW) if (t >= w[0] && t < w[1]) return true;
        return false;
    }

    // ---- the paths

    public final Vec3 p0, v0, f, r;
    public final double d;

    public ThumbFlurry(Vec3 p0, Vec3 v0) {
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
                {0, 0, 0, 0, 0}, {GO1, 0, 0, 0, 0}, {PAST1, d + 3, 0, 0, 1}, {BACK0, d + 3, 0, 0, 0}, {BACK1, d - 3.5, 0, 0, 1},
                {GO2, d - 3.5, 0, 0, 0}, {PAST2, d + 1.7, 0, 0, 1}, {SPIN1, d + 1.7, 0, 0, 0}, {IMPACT, d + 1.0, 0, 0, 0},
                {FIN0, d + 1.0, 0, 0, 0}, {FIN1, d - 2.8, 0, 0, 1}, {SLIDE1, d - 5.5, 0, 0, 0}, {GO3, d - 5.5, 0, 0, 0},
                {APPEAR, d - 1.8, 0, 7, 1}, {FLASH, d - 0.6, 0, 7.6, 0}, {SLAM0, d - 0.5, 0, 7.6, 0}, {SLAM, d + 0.4, 0, 0, 1},
                {LAND, d + 1.8, 0, 0, 0}, {END, d + 1.8, 0, 0, 0}};
    }

    double[][] keys;

    Vec3 at(double fwd, double side, double up) {
        double g = p0.y + (v0.y - p0.y) * Mth.clamp(fwd / d, 0, 1);
        Vec3 h = p0.add(f.scale(fwd)).add(r.scale(side));
        return new Vec3(h.x, g + up, h.z);
    }

    /** Your feet at script time t. */
    public Vec3 player(double t) {
        if (t >= SPIN0 && t < SPIN1) {
            // once round them, from the far side
            double a = (t - SPIN0) / (SPIN1 - SPIN0) * Math.PI * 2;
            return at(d + Math.cos(a) * 1.7, Math.sin(a) * 1.7, 0);
        }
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

    /** Which way you face (flat). */
    public Vec3 facing(double t) {
        if (t >= SPIN0 && t < SPIN1) {
            Vec3 to = v0.subtract(player(t)).multiply(1, 0, 1);
            return to.lengthSqr() < 1e-3 ? f : to.normalize();
        }
        boolean back = (t >= SWING && t < BACK1) || (t >= SPIN1 && t < FIN1);
        return back ? f.scale(-1) : f;
    }

    public static float yaw(Vec3 dir) {
        return (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
    }

    /** Gone (in the smoke, between the second Blast and showing up over them). */
    public static boolean vanished(double t) {
        return t >= GO3 + 1 && t < APPEAR;
    }

    // ================================================================== the server's half

    @Nullable ServerLevel level;
    @Nullable LivingEntity target;
    double last = -1, now;
    @SuppressWarnings("unchecked")
    final Set<UUID>[] passHit = new Set[PASSES.length];

    ThumbFlurry(ServerLevel level, ServerPlayer p, LivingEntity target, Vec3 v0) {
        this(p.position(), v0);
        this.level = level;
        this.target = target;
        for (int i = 0; i < passHit.length; i++) passHit[i] = new HashSet<>();
    }

    /** Starts it on them: held where they stand, you untouchable for its length, everyone near told. */
    static ThumbFlurry begin(ServerPlayer p, LivingEntity target) {
        ServerLevel sl = p.serverLevel();
        // their feet on the ground (a flier's held where it is, but the script's ground is under it)
        double gy = target.getY();
        if (!target.onGround()) {
            BlockPos.MutableBlockPos m = BlockPos.containing(target.position()).mutable();
            for (int i = 0; i < 8 && sl.getBlockState(m.below()).getCollisionShape(sl, m.below()).isEmpty(); i++) m.move(0, -1, 0);
            gy = Math.max(m.getY(), target.getY() - 8);
        }
        Vec3 v0 = new Vec3(target.getX(), gy, target.getZ());
        ThumbFlurry fl = new ThumbFlurry(sl, p, target, v0);
        Stasis.holdOne(sl, target, REAL_TOTAL + 4);
        ApocalypseServer.protect(p, REAL_TOTAL + 40);
        Network.sendNear(sl, p.position(), 96, FxPayload.at(FxPayload.THUMB_FLURRY, p.position()).to(v0).data(p.getId()));
        sound(sl, p.position(), ModSounds.THUMB_MANG.get(), 1.4f, 0.9f);
        return fl;
    }

    boolean cross(double t) {
        return t > last && t <= now;
    }

    boolean in(double a, double b) {
        return now >= a && now < b;
    }

    /** One real tick, {@code real} ticks in. */
    void tick(ServerPlayer p, int real) {
        ServerLevel sl = level;
        if (sl == null) return;
        now = scriptTime(real);
        Vec3 at = player(now), mid = at.add(0, 1, 0);
        // the charge (both): the round fired, the gold ring building round you, cracks of red at your feet
        if (cross(FIRE)) {
            sound(sl, mid, ModSounds.THUMB_HINGE_CLOSE.get(), 1.3f, 1f);
            ThumbKit.blast(sl, at.add(0, 2.3, 0).add(f.scale(0.3)), 0.6f);
        }
        boolean charge1 = in(CROUCH, GO1), charge2 = in(SLIDE1, GO3);
        if ((charge1 || charge2) && real % 2 == 0) {
            double k = charge1 ? (now - CROUCH) / (GO1 - CROUCH) : (now - SLIDE1) / (GO3 - SLIDE1);
            Ricardo.ring(sl, ThumbKit.GOLD, at.add(0, 0.15, 0), 1.2 + 1.8 * k, 18 + (int) (20 * k), now * 0.08);
            spikes(sl, at, 2);
        }
        if (cross(BURST)) {
            Ricardo.ring(sl, ThumbKit.GOLD, at.add(0, 0.2, 0), 4.2, 60, 0);
            Ricardo.ring(sl, ThumbKit.EMBER, at.add(0, 0.4, 0), 3.0, 40, 0.3);
            sound(sl, mid, ModSounds.THUMB_MANG.get(), 1.5f, 1.1f);
        }
        // each Blast
        for (int go : new int[]{GO1, BACK0, GO2, GO3})
            if (cross(go)) {
                ThumbKit.blast(sl, mid.subtract(facing(go).scale(0.6)), go == GO3 ? 1.4f : 1.0f);
                sl.sendParticles(ParticleTypes.FLAME, mid.x, mid.y, mid.z, 16, 0.4, 0.3, 0.4, 0.12);
            }
        // fire streaming behind the dashes
        if (in(GO1, PAST1) || in(BACK0, BACK1) || in(GO2, PAST2) || in(FIN0, FIN1) || in(SPIN0, SPIN1))
            sl.sendParticles(ParticleTypes.FLAME, mid.x, mid.y, mid.z, 6, 0.3, 0.3, 0.3, 0.02);
        // the aim: red spikes jutting up round you
        if (in(BACK1, GO2) && real % 2 == 0) spikes(sl, at, 3);
        if (in(FIN1, SLIDE1)) sl.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.1, at.z, 2, 0.2, 0.05, 0.2, 0.01);
        // gone in smoke, and back high over them
        if (cross(GO3 + 1)) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, mid.x, mid.y, mid.z, 30, 0.5, 0.8, 0.5, 0.04);
            sl.sendParticles(ParticleTypes.SQUID_INK, mid.x, mid.y, mid.z, 14, 0.4, 0.6, 0.4, 0.03);
            sound(sl, mid, ModSounds.THUMB_HISS.get(), 1.2f, 1.2f);
        }
        if (cross(APPEAR)) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, mid.x, mid.y, mid.z, 24, 0.4, 0.5, 0.4, 0.04);
            sound(sl, mid, ModSounds.THUMB_HINGE_CLOSE.get(), 1.4f, 0.8f);
        }
        if (in(APPEAR, SLAM0)) sl.sendParticles(ParticleTypes.FLAME, mid.x, mid.y + 0.6, mid.z, 3, 0.3, 0.4, 0.3, 0.02);
        if (in(SLAM0, SLAM)) sl.sendParticles(ThumbKit.EMBER, mid.x, mid.y, mid.z, 12, 0.4, 1.2, 0.4, 0);
        for (Hit h : HITS) if (cross(h.time())) hit(p, sl, h);
        last = now;
    }

    void hit(ServerPlayer p, ServerLevel sl, Hit h) {
        int[] spent = h.coin() > 0 ? ThumbKit.spend(p, 1) : new int[3];
        boolean round = spent[0] > 0;
        Vec3 at = player(h.time()), mid = at.add(0, 1.1, 0), fc = facing(h.time());
        if (round) ThumbKit.blast(sl, mid, h.coin() == 3 ? 2.2f : 1.0f);
        sound(sl, mid, h.coin() == 3 ? ModSounds.THUMB_CLEAVE.get() : ModSounds.THUMB_CUT.get(), 1.5f,
                (slow(h.time()) ? 0.7f : 1f) * (0.92f + sl.random.nextFloat() * 0.16f));
        if (target != null && target.isAlive()) {
            if (ThumbKit.strike(p, target, h.base(), spent, 0, 0)) {
                ThumbKit.cutFx(sl, target, h.coin() > 0);
                coin(p, target, h.coin(), round);
            }
            target.setDeltaMovement(Vec3.ZERO);
        }
        if (h.coin() == 3) {
            ThumbKit.shake(sl, p, 28, 0.8);
            Ricardo.ring(sl, ParticleTypes.FLAME, at.add(0, 0.2, 0), 4.8, 48, 0);
            for (int i = 0; i < 16; i++) {
                Vec3 a = Vec3.directionFromRotation(0, i * 22.5f);
                for (double rr = 1.0; rr <= 4.8; rr += 1.2) {
                    Vec3 c = at.add(a.scale(rr));
                    sl.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.3, c.z, 1, 0.1, 0.1, 0.1, 0.01);
                }
            }
        }
        if (h.pass() < 0) return;
        // whoever else is along the pass
        for (LivingEntity e : along(p, h.pass())) {
            if (e == target || !passHit[h.pass()].add(e.getUUID())) continue;
            if (ThumbKit.strike(p, e, h.coin() == 3 ? 7 : 3, spent, 0.6, 0.25)) {
                ThumbKit.cutFx(sl, e, false);
                // (the slam's three Bursts are for them alone: the rest take one)
                if (h.coin() == 3) slamOne(p, e, round);
                else coin(p, e, h.coin(), round);
            }
        }
    }

    /** What a coin's round does (and the slam's Bursts, once without one). */
    static void coin(ServerPlayer p, LivingEntity e, int coin, boolean round) {
        if (coin == 1 && round) ToadEffects.addTremor(e, 3);
        if (coin == 2 && round) ThumbEffects.burn(e, 3, 3);
        if (coin == 3) {
            ThumbEffects.burn(e, round ? 3 : 1, round ? 4 : 2);
            if (round) ToadEffects.addTremor(e, 3);
            for (int b = 0; b < (round ? 3 : 1); b++) if (ToadEffects.tremorBurst(e, p) <= 0) break;
        }
    }

    /** A bystander under the slam: burnt, one Tremor Burst. */
    static void slamOne(ServerPlayer p, LivingEntity e, boolean round) {
        ThumbEffects.burn(e, round ? 2 : 1, 2);
        ToadEffects.tremorBurst(e, p);
    }

    /** Everyone within reach of a pass's path (1.5 blocks of it), the spin's ring round them, or the slam's 4.8. */
    java.util.List<LivingEntity> along(ServerPlayer p, int pass) {
        int[] w = PASSES[pass];
        if (pass == 5) return MiddleKit.victims(p, player(SLAM), 4.8, -2);
        if (pass == 3) return MiddleKit.victims(p, v0, 3.4, -2);
        Vec3 a = player(w[0]), b = player(w[1]), m = a.add(b).scale(0.5);
        java.util.List<LivingEntity> out = new java.util.ArrayList<>();
        for (LivingEntity e : MiddleKit.victims(p, m, a.distanceTo(b) / 2 + 1.5, -2)) {
            Vec3 ab = b.subtract(a).multiply(1, 0, 1), ae = e.position().subtract(a).multiply(1, 0, 1);
            double k = ab.lengthSqr() < 1e-4 ? 0 : Mth.clamp(ae.dot(ab) / ab.lengthSqr(), 0, 1);
            if (ae.subtract(ab.scale(k)).length() <= 1.5 + e.getBbWidth() / 2) out.add(e);
        }
        return out;
    }

    static void spikes(ServerLevel sl, Vec3 at, int n) {
        for (int i = 0; i < n; i++) {
            double a = sl.random.nextDouble() * Math.PI * 2, rr = 0.6 + sl.random.nextDouble() * 1.4;
            sl.sendParticles(ThumbKit.EMBER, at.x + Math.cos(a) * rr, at.y + 0.1, at.z + Math.sin(a) * rr, 4, 0.02, 0.5, 0.02, 0);
        }
    }

    static void sound(ServerLevel sl, Vec3 at, SoundEvent s, float vol, float pitch) {
        sl.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    /** Over (or cut short): them let go; you set down safe, past them if there's room, else where you started. */
    void end(ServerPlayer p, boolean land) {
        if (target != null && target.isAlive()) Stasis.release(target);
        if (!land) ApocalypseServer.unprotect(p);
        if (!land || level == null || p.level() != level) return;
        Vec3 to = player(END);
        if (!clear(p, to)) to = p0;
        p.teleportTo(to.x, to.y, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.hurtMarked = true;
    }

    /** Whether there's lava where they'd stand. */
    static boolean lava(net.minecraft.world.level.Level level, net.minecraft.world.phys.AABB box) {
        return level.getBlockStates(box).anyMatch(b -> b.getFluidState().is(net.minecraft.tags.FluidTags.LAVA));
    }

    /** Room to stand at {@code at}, with ground under it. */
    boolean clear(ServerPlayer p, Vec3 at) {
        if (level == null) return false;
        var box = p.getDimensions(p.getPose()).makeBoundingBox(at);
        if (!level.noCollision(p, box) || lava(level, box)) return false;
        BlockPos below = BlockPos.containing(at.x, at.y - 0.5, at.z);
        for (int i = 0; i < 3; i++, below = below.below()) {
            if (level.getFluidState(below).is(net.minecraft.tags.FluidTags.LAVA)) return false;
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return true;
        }
        return false;
    }
}
