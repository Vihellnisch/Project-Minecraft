package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.apocalypse.ApocalypseServer;
import com.slop.projectminecraft.apocalypse.Stasis;
import com.slop.projectminecraft.network.CarvePayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.pinky.Adept;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * I Carve the Path of a Lord in petals (tier III, Bolus Contamination at 2 and up) as a cutscene, built like the Flurry (ThumbFlurry): one
 * script both sides play from the same start, in script ticks, with slowed stretches. Each Adept has their own, after the Identity's own
 * clips with each of them ({@link Script}): a cut-in on you and the name of it, then
 * <ul>
 * <li>Mao: through them by turns from either side, both at once, round them in a storm of petals, a leap together and down through them;</li>
 * <li>Wu: ridden down side by side, there and back; swept from both sides; both draw off, and charge in from either end at once;</li>
 * <li>You: in together as one whirl about them; you part, they burn them from one side as you cut from the other; then past each other, through them;</li>
 * <li>Si: neither goes near: thrust and chain by turns from either side, till they're caught in the chain and hung up; then both at once.</li>
 * </ul>
 * They're held where they stood. It hits as hard in all as the Carve played live; where there isn't the room for it (or on another player),
 * that's what you get.
 */
public final class CarveScene {
    /** The cut-in: the same in each. */
    public static final int CUTIN = 12, CUTIN_END = 13;

    /** A blow: when, its base, whether it's the Adept's. */
    public record Hit(int time, float base, boolean adept) {}

    /** A cut in the air (for show): when, whose, how it's rolled, how far round it goes, how wide. */
    public record Cut(double time, boolean adept, int roll, int sweep, double radius) {}

    /**
     * One Adept's script: the slowed stretches {from, to, rate}; the blows (33 in all); the cuts; the passes {from, to, 1 if they look the
     * way they're going all along it}; the white flash, the last blow, landed, turning back to them (0: they never went past), the end.
     */
    public record Script(float[][] slow, Hit[] hits, Cut[] cuts, int[][] lordPass, int[][] adeptPass, int flash, int slam, int land, int turn, int end, int real) {
        Script(float[][] slow, Hit[] hits, Cut[] cuts, int[][] lordPass, int[][] adeptPass, int flash, int slam, int land, int turn, int end) {
            this(slow, hits, cuts, lordPass, adeptPass, flash, slam, land, turn, end, ThumbFlurry.realOf(end, slow));
        }

        public double time(double real) {
            return ThumbFlurry.scriptTime(real, slow);
        }

        public boolean slowed(double t) {
            for (float[] w : slow) if (t >= w[0] && t < w[1]) return true;
            return false;
        }
    }

    private static Hit you(int t) {
        return new Hit(t, 3, false);
    }

    private static Hit they(int t) {
        return new Hit(t, 2.5f, true);
    }

    private static Cut c(double t, int roll, int sweep, double radius) {
        return new Cut(t, false, roll, sweep, radius);
    }

    private static Cut a(double t, int roll, int sweep, double radius) {
        return new Cut(t, true, roll, sweep, radius);
    }

    /** By Adept.kind(). */
    private static final Script[] SCRIPTS = {
            // Mao
            new Script(new float[][]{{CUTIN, CUTIN_END, 0.08f}, {42, 44.5f, 0.25f}, {81, 91, 0.35f}},
                    new Hit[]{you(16), they(22), you(29), they(34), you(43), you(52), you(56), you(60), new Hit(88, 10, false)},
                    new Cut[]{c(16, 14, 240, 3.2), a(22, 14, 240, 3.2), c(29, -22, 240, 3.2), a(34, 14, 240, 3.2), c(43, 8, 260, 4.2), a(43, -8, 260, 4.2),
                            c(52, 24, 300, 3), a(54, -20, 300, 2.8), c(56, -30, 300, 3), a(58, 34, 300, 2.8), c(60, 24, 300, 3), a(62, -20, 300, 2.8),
                            c(88, 86, 250, 4.8), a(88, 80, 250, 4.6)},
                    new int[][]{{13, 18, 0}, {26, 31, 0}, {40, 46, 0}, {84, 88, 0}}, new int[][]{{19, 24, 0}, {31, 36, 0}, {40, 46, 0}, {84, 88, 0}}, 82, 88, 95, 101, 112),
            // Wu
            new Script(new float[][]{{CUTIN, CUTIN_END, 0.08f}, {16.5f, 19, 0.35f}, {66, 74, 0.32f}},
                    new Hit[]{you(17), they(18), you(29), they(30), you(38), you(42), you(46), you(50), new Hit(72, 10, false)},
                    new Cut[]{c(17, -10, 240, 3.4), a(18, 6, 330, 4.6), c(29, 12, 240, 3.4), a(30, -6, 330, 4.6), c(38, 8, 300, 3.6), c(42, -12, 260, 3.6),
                            a(44, 5, 350, 4.8), c(46, 10, 300, 3.6), a(48, -5, 350, 4.8), c(50, -14, 300, 3.8), c(72, 84, 250, 4.8), a(72, 88, 260, 5.2)},
                    new int[][]{{14, 20, 0}, {26, 32, 0}}, new int[][]{{0, 9, 1}, {14, 20, 0}, {26, 32, 0}, {32, 40, 1}}, 65, 72, 79, 0, 96),
            // You
            new Script(new float[][]{{CUTIN, CUTIN_END, 0.08f}, {66, 71, 0.2f}},
                    new Hit[]{you(20), you(24), you(28), you(32), they(40), you(42), they(50), you(52), new Hit(68, 10, false)},
                    new Cut[]{c(20, 12, 330, 3), a(22, -24, 300, 3), c(24, -16, 330, 3), a(26, 30, 300, 3), c(28, 20, 330, 3.2), a(30, -34, 300, 3.2), c(32, -12, 330, 3.4),
                            a(34, 16, 330, 3.4), a(40, 40, 220, 2.8), c(42, 6, 340, 3), a(45, -44, 220, 2.8), a(47.5, 70, 200, 2.6), a(50, -12, 260, 3), c(52, -8, 340, 3.2),
                            c(68, 4, 260, 4.6), a(68, -28, 260, 4.6)},
                    new int[][]{{14, 18, 0}, {66, 70, 0}}, new int[][]{{14, 18, 0}, {66, 70, 0}}, 64, 68, 71, 80, 94),
            // Si
            new Script(new float[][]{{CUTIN, CUTIN_END, 0.08f}, {63, 69, 0.3f}},
                    new Hit[]{you(17), they(21), you(25), you(30), you(35), you(39), you(43), they(46), new Hit(66, 10, false)},
                    new Cut[]{c(17, 80, 180, 2.6), a(21, 60, 220, 3), c(25, 6, 320, 3.2), a(28, -50, 220, 3), c(30, -80, 180, 2.6), a(33, 30, 240, 3), c(35, 10, 280, 3.2),
                            a(37, -70, 220, 3), c(39, -14, 280, 3.2), a(41, 45, 240, 3.2), c(43, 84, 180, 2.8), a(46, 0, 350, 2.2), c(66, 88, 220, 4), a(66, 70, 270, 5)},
                    new int[0][], new int[0][], 62, 66, 73, 0, 88)};

    public static Script script(int kind) {
        return SCRIPTS[Mth.clamp(kind, 0, SCRIPTS.length - 1)];
    }

    /** Si's: when they're caught in the chain, hung up in it, and brought down. */
    public static final int CAUGHT = 46, HUNG = 50, DOWN = 64;

    // ---- the paths

    /** How a key's come to from the one before: straight (eased, or even), or round them (eased, or even). */
    private static final int EASE = 0, EVEN = 1, ROUND = 2, ROUND_EVEN = 3;

    /** Where about them: the angle (degrees from the line you came along, toward its right), how far out, how high. */
    private record Key(double t, double angle, double out, double up, int way) {}

    public final Vec3 p0, v0, a0, f, r;
    public final int kind;
    public final float size, wide, high;
    public final Script script;
    final Level world;
    final Key[] lord, adept;

    public CarveScene(Level world, Vec3 p0, Vec3 v0, Vec3 a0, int kind, float size, float wide, float high) {
        this.world = world;
        this.p0 = p0;
        this.v0 = v0;
        this.a0 = a0;
        this.kind = kind;
        this.size = size;
        this.wide = wide;
        this.high = high;
        script = script(kind);
        Vec3 to = v0.subtract(p0).multiply(1, 0, 1);
        f = to.lengthSqr() < 1e-3 ? new Vec3(0, 0, 1) : to.normalize();
        r = new Vec3(-f.z, 0, f.x);
        double d = Mth.clamp(to.length(), 1, 12), far = 4.2 * size + wide, mid = 2.6 * size + wide, off = 5.4 * size + wide, back = Math.max(d, far);
        Vec3 from = a0.subtract(v0).multiply(1, 0, 1);
        double a = Math.toDegrees(Math.atan2(from.dot(r), from.dot(f))), o = from.length();
        int end = script.end;
        // (the Adept's first spot, the short way round from where they stood)
        double a1 = a + Mth.wrapDegrees((kind == Adept.WU ? 197 : kind == Adept.YOU ? 212 : kind == Adept.SI ? 0 : 60) - a);
        switch (kind) {
            case Adept.WU -> {
                double close = 2.1 * size + wide;
                lord = new Key[]{new Key(0, 180, d, 0, EASE), new Key(9, 171, back, 0, EASE), new Key(14, 171, back, 0, EASE), new Key(20, 9, far, 0, EVEN), new Key(26, 9, far, 0, EASE),
                        new Key(32, 171, far, 0, EVEN), new Key(35, 180, far, 0, EASE), new Key(38, 180, mid, 0, EASE), new Key(52, 180, mid, 0, EASE), new Key(59, 180, off, 0, EASE),
                        new Key(67, 180, off, 0, EASE), new Key(72, 180, close, 0, EVEN), new Key(end, 180, close, 0, EASE)};
                adept = new Key[]{new Key(0, a, o, 0, EASE), new Key(9, a1, far, 0, ROUND), new Key(14, a1, far, 0, EASE), new Key(20, -17, far, 0, EVEN), new Key(26, -17, far, 0, EASE),
                        new Key(32, 197, far, 0, EVEN), new Key(40, 360, far, 0, ROUND_EVEN), new Key(43, 360, mid, 0, EASE), new Key(52, 360, mid, 0, EASE), new Key(59, 360, off, 0, EASE),
                        new Key(67, 360, off, 0, EASE), new Key(69.5, 360, 3.7 * size + wide, 0.9, EVEN), new Key(72, 360, close + 0.2, 0, EVEN), new Key(end, 360, close + 0.2, 0, EASE)};
            }
            case Adept.YOU -> {
                double near = 2.2 * size + wide, theirs = near + 0.4;
                lord = new Key[]{new Key(0, 180, d, 0, EASE), new Key(9, 180, back, 0, EASE), new Key(14, 180, back, 0, EASE), new Key(18, 180, near, 0, EVEN), new Key(34, 720, near, 0, ROUND_EVEN),
                        new Key(38, 720, 3.2 * size + wide, 0, EASE), new Key(54, 720, 3.2 * size + wide, 0, EASE), new Key(60, 720, off, 0, EASE), new Key(66, 720, off, 0, EASE),
                        new Key(70, 180, off, 0, EVEN), new Key(end, 180, off, 0, EASE)};
                adept = new Key[]{new Key(0, a, o, 0, EASE), new Key(9, a1, far, 0, ROUND), new Key(14, a1, far, 0, EASE), new Key(18, a1, theirs, 0.5, EVEN), new Key(34, a1 + 328, theirs, 0.5, ROUND_EVEN),
                        new Key(37, a1 + 328, far, 0, EASE), new Key(40, a1 + 340, near, 0, EASE), new Key(42.5, a1 + 340, far, 0.3, EASE), new Key(45, a1 + 312, near, 0, EASE),
                        new Key(47.5, a1 + 320, mid, 0.3, EASE), new Key(50, a1 + 328, near, 0, EASE), new Key(53, a1 + 328, far, 0, EASE), new Key(60, a1 + 328, off, 0, EASE),
                        new Key(66, a1 + 328, off, 0, EASE), new Key(70, 0, off, 0, EVEN), new Key(end, 0, off, 0, EASE)};
            }
            case Adept.SI -> {
                double out = 3.7 * size + wide, in = 2.9 * size + wide;
                lord = new Key[]{new Key(0, 180, d, 0, EASE), new Key(9, 180, out, 0, EASE), new Key(14, 180, out, 0, EASE), new Key(17, 180, in, 0, EASE), new Key(21, 180, out, 0, EASE),
                        new Key(25, 180, in, 0, EASE), new Key(27.5, 180, out, 0, EASE), new Key(30, 180, in, 0, EASE), new Key(32.5, 180, out, 0, EASE), new Key(35, 180, in, 0, EASE),
                        new Key(41, 180, out, 0, EASE), new Key(43, 180, in, 0, EASE), new Key(48, 180, out, 0, EASE), new Key(63, 180, out, 0, EASE), new Key(66, 180, 2.4 * size + wide, 0, EVEN),
                        new Key(end, 180, 2.4 * size + wide, 0, EASE)};
                adept = new Key[]{new Key(0, a, o, 0, EASE), new Key(10, a1, far, 0, ROUND), new Key(end, a1, far, 0, EASE)};
            }
            default -> {
                lord = new Key[]{new Key(0, 180, d, 0, EASE), new Key(9, 180, back, 0, EASE), new Key(13, 180, back, 0, EASE), new Key(18, 0, far, 0, EVEN),
                        new Key(26, 0, far, 0, EASE), new Key(31, 202, far, 0, EVEN), new Key(40, 202, far, 0, EASE), new Key(46, 60, 3.6 * size + wide, 0, EVEN),
                        new Key(49, 45, mid, 0, EASE), new Key(64, 405, mid, 0, ROUND_EVEN), new Key(68, 405, far, 0, EASE), new Key(70, 405, far, 0, EASE),
                        new Key(80, 435, 1.4, high, EASE), new Key(84, 432, 1.4, high + 0.15, EASE), new Key(88, 571, 2.1 * size + wide, 0, EVEN),
                        new Key(95, 571, 3.1 * size + wide, 0, EASE), new Key(end, 571, 3.1 * size + wide, 0, EASE)};
                double up = 0.85 * high;
                adept = new Key[]{new Key(0, a, o, 0, EASE), new Key(10, a1, far, 0, ROUND), new Key(19, a1, far, 0, EASE), new Key(24, 240, far, 0, EVEN),
                        new Key(31, 240, far, 0, EASE), new Key(36, 80, far, 0, EVEN), new Key(40, 80, far, 0, EASE), new Key(46, 285, 3.6 * size + wide, 0, EVEN),
                        new Key(49, 225, mid, 0, ROUND), new Key(64, 585, mid, 0, ROUND_EVEN), new Key(69, 585, far, 0, EASE), new Key(71, 585, far, 0, EASE),
                        new Key(80, 615, 1.4, up, EASE), new Key(84, 612, 1.4, up + 0.15, EASE), new Key(88, 391, 2.1 * size + wide, 0, EVEN),
                        new Key(95, 391, 3.1 * size + wide, 0, EASE), new Key(end, 391, 3.1 * size + wide, 0, EASE)};
            }
        }
    }

    public Vec3 about(double angle, double out, double up) {
        double g = Math.toRadians(angle);
        return v0.add(f.scale(Math.cos(g) * out)).add(r.scale(Math.sin(g) * out)).add(0, up, 0);
    }

    /** Along the keys, not yet set on the ground: y is how high over it. */
    private Vec3 along(Key[] ks, double t) {
        for (int i = 1; i < ks.length; i++) {
            Key a = ks[i - 1], b = ks[i];
            if (t >= b.t) continue;
            double k = Mth.clamp((t - a.t) / (b.t - a.t), 0, 1);
            if (b.way == EASE || b.way == ROUND) k = k * k * (3 - 2 * k);
            if (b.way >= ROUND) return about(Mth.lerp(k, a.angle, b.angle), Mth.lerp(k, a.out, b.out), Mth.lerp(k, a.up, b.up));
            return about(a.angle, a.out, a.up).lerp(about(b.angle, b.out, b.up), k);
        }
        Key e = ks[ks.length - 1];
        return about(e.angle, e.out, e.up);
    }

    private final it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap floors = new it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap();
    /** How high the floor's under each of them, every quarter tick (made when it's first asked for). */
    @Nullable private double[] lordFloor, adeptFloor;

    /** The floor of that column, if there's one from two over theirs to four under. */
    private double floor(int x, int z) {
        long key = BlockPos.asLong(x, 0, z);
        if (floors.containsKey(key)) return floors.get(key);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int y0 = Mth.floor(v0.y + 0.01);
        double at = Double.NaN;
        for (int dy = 1; dy >= -5 && Double.isNaN(at); dy--) {
            var shape = world.getBlockState(m.set(x, y0 + dy, z)).getCollisionShape(world, m);
            if (!shape.isEmpty()) at = m.getY() + shape.max(Direction.Axis.Y);
        }
        floors.put(key, at);
        return at;
    }

    /** What someone stood there stands on: the highest of what's under them. */
    private double foot(double x, double z) {
        double at = Double.NaN;
        for (int i = Mth.floor(x - 0.29); i <= Mth.floor(x + 0.29); i++)
            for (int k = Mth.floor(z - 0.29); k <= Mth.floor(z + 0.29); k++) {
                double y = floor(i, k);
                if (!Double.isNaN(y)) at = Double.isNaN(at) ? y : Math.max(at, y);
            }
        return at;
    }

    /** The floor along the keys: up and down its steps over a tick or two, never in one (and over a gap, if it's short). */
    private double[] steps(Key[] ks) {
        int n = script.end * 4 + 1, w = 12;
        double[] raw = new double[n], out = new double[n];
        for (int i = 0; i < n; i++) {
            Vec3 at = along(ks, i / 4.0);
            raw[i] = foot(at.x, at.z);
        }
        for (int i = 0; i < n; i++) {
            out[i] = Double.NaN;
            for (int j = Math.max(0, i - w); j <= Math.min(n - 1, i + w); j++) {
                double y = raw[j] - 0.15 * Math.abs(i - j);
                if (!Double.isNaN(y) && !(out[i] >= y)) out[i] = y;
            }
        }
        return out;
    }

    /** The floor under them at script time t (NaN: there's none). */
    private double under(boolean them, double t) {
        if (lordFloor == null) lordFloor = steps(lord);
        if (adeptFloor == null) adeptFloor = steps(adept);
        double[] y = them ? adeptFloor : lordFloor;
        double i = Mth.clamp(t * 4, 0, y.length - 1);
        int a = (int) i;
        return Mth.lerp(i - a, y[a], y[Math.min(a + 1, y.length - 1)]);
    }

    private Vec3 feet(boolean them, double t) {
        Vec3 at = along(them ? adept : lord, t);
        double up = at.y - v0.y, g = under(them, t);
        if (Double.isNaN(g)) g = v0.y;
        return new Vec3(at.x, Math.max(g, Mth.lerp(Math.min(1, up / 4), g, v0.y) + up), at.z);
    }

    /** Your feet at script time t. */
    public Vec3 lord(double t) {
        return feet(false, t);
    }

    public Vec3 adept(double t) {
        return feet(true, t);
    }

    /** Along a pass the way they go; then round to them again, soon after it (after the last one, where they end past them, only at the turn). */
    private Vec3 facing(Key[] ks, int[][] passes, double t) {
        Vec3 to = v0.subtract(along(ks, t)).multiply(1, 0, 1);
        to = to.lengthSqr() < 1e-3 ? f : to.normalize();
        for (int i = passes.length - 1; i >= 0; i--) {
            int[] p = passes[i];
            if (t < p[0]) continue;
            boolean last = script.turn > 0 && i == passes.length - 1, round = p[2] == 1;
            double at = Mth.clamp(t, p[0] + 0.3, p[1] - 0.3);
            Vec3 d = (round ? along(ks, at + 0.3).subtract(along(ks, at - 0.3)) : along(ks, p[1]).subtract(along(ks, p[0]))).multiply(1, 0, 1);
            double from = last ? script.turn : p[1] + 1, till = last ? script.end - 2 : p[1] + 5;
            if (t >= till || d.lengthSqr() < 1e-3) return to;
            if (t <= from) return d.normalize();
            double k = (t - from) / (till - from);
            return Vec3.directionFromRotation(0, Mth.rotLerp((float) (k * k * (3 - 2 * k)), ThumbFlurry.yaw(d), ThumbFlurry.yaw(to)));
        }
        return to;
    }

    /** Which way you face (flat): along each pass, else at them. */
    public Vec3 lordFacing(double t) {
        return facing(lord, script.lordPass, t);
    }

    public Vec3 adeptFacing(double t) {
        return facing(adept, script.adeptPass, t);
    }

    /** How high Si's chain has them hung, at script time t. */
    static double hung(double t) {
        double k = t < CAUGHT ? 0 : t < DOWN ? Mth.clamp((t - CAUGHT) / (HUNG - CAUGHT), 0, 1) : Mth.clamp(1 - (t - DOWN) / 2, 0, 1);
        return k * k * (3 - 2 * k);
    }

    // ================================================================== the server's half

    @Nullable LivingEntity target;
    @Nullable Adept other;
    double last = -1, lift;
    /** Where the target stood. */
    @Nullable Vec3 stood;

    /** Starts it on {@code target}, if there's the room (null: there isn't, or it's a player). */
    @Nullable
    static CarveScene begin(ServerPlayer p, Adept z, LivingEntity target) {
        if (target instanceof Player || p.isPassenger() || p.distanceToSqr(target) > 12 * 12 || z.distanceToSqr(target) > 16 * 16) return null;
        // (the bodies a grown Mountain drags behind it: they'd be in the way of everything)
        if (target instanceof com.slop.projectminecraft.abno.mountain.Mountain m && m.balls() > 1) return null;
        ServerLevel sl = p.serverLevel();
        // their feet on the ground (a flier's held where it is, but the script's ground is under it)
        double gy = target.getY();
        if (!target.onGround()) {
            BlockPos.MutableBlockPos m = BlockPos.containing(target.position()).mutable();
            for (int i = 0; i < 6 && sl.getBlockState(m.below()).getCollisionShape(sl, m.below()).isEmpty(); i++) m.move(0, -1, 0);
            gy = Math.max(m.getY(), target.getY() - 6);
        }
        Vec3 v0 = new Vec3(target.getX(), gy, target.getZ()), over = v0.add(0, 1, 0);
        double roof = sl.clip(new ClipContext(over, over.add(0, 9, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getLocation().y - v0.y;
        float high = (float) Math.min(6, roof - 2.6), wide = Math.max(0, (target.getBbWidth() - 1) / 2);
        if (high < 2 || wide > 2.5f) return null;
        CarveScene c = room(p, p.position(), v0, z.position(), z.kind(), wide, high);
        if (c == null) return null;
        c.target = target;
        c.other = z;
        c.stood = target.position();
        if (c.kind == Adept.SI && wide < 1) c.lift = Mth.clamp(roof - (target.getY() - gy) - target.getBbHeight() - 0.2, 0, 0.9);
        Stasis.holdOne(sl, target, c.script.real + 4);
        ApocalypseServer.protect(p, c.script.real + 20);
        z.scene();
        Network.sendNear(sl, p.position(), 96, new CarvePayload(p.getId(), z.getId(), target.getId(), (byte) z.kind(), c.p0, v0, c.a0, c.size, wide, high));
        return c;
    }

    /** The biggest it fits in there, or null (public for the test tours). */
    @Nullable
    public static CarveScene room(ServerPlayer p, Vec3 p0, Vec3 v0, Vec3 a0, int kind, float wide, float high) {
        for (float size : new float[]{1, 0.78f, 0.6f}) {
            CarveScene c = new CarveScene(p.serverLevel(), p0, v0, a0, kind, size, wide, high);
            if (c.fits(p)) return c;
        }
        return null;
    }

    /** Room for both of them the whole way: a floor under them, nothing in it, no wall between them and the middle (a ledge is no wall). */
    boolean fits(ServerPlayer p) {
        for (int t = 9; t <= script.end; t++)
            for (int who = 0; who < 2; who++) {
                Vec3 at = feet(who == 1, t);
                if (Double.isNaN(under(who == 1, t))) return false;
                var box = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at).deflate(0.05);
                if (!world.noCollision(p, box) || ThumbFlurry.lava(world, box)) return false;
                if (!sees(p, at, 1.3) && !sees(p, at, 2.4)) return false;
            }
        return true;
    }

    private boolean sees(ServerPlayer p, Vec3 at, double up) {
        return world.clip(new ClipContext(v0.add(0, up, 0), at.add(0, up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    /** One real tick, {@code real} ticks in; {@code more}: what every cut's worth by the state you're both in (PinkyKit.path). */
    void tick(ServerPlayer p, PinkyKit.State s, int real, float more) {
        if (!(world instanceof ServerLevel sl)) return;
        double now = script.time(real);
        if (other != null && other.isAlive()) other.sceneAt(adept(now), ThumbFlurry.yaw(adeptFacing(now)));
        if (lift > 0 && stood != null && target != null && target.isAlive() && now >= CAUGHT && last < DOWN + 2) {
            target.setPos(stood.add(0, lift * hung(now), 0));
            target.resetFallDistance();
        }
        Vec3 at = lord(now);
        if (cross(1, now)) sound(sl, at, ModSounds.PINKY_LEAP.get(), 0.9f, 0.9f);
        if (cross(CUTIN, now)) sound(sl, at, ModSounds.PINKY_CUTIN.get(), 1.2f, 1f);
        for (int[] go : script.adeptPass) if (cross(go[0], now)) sound(sl, adept(now), Adept.stride(kind), 1f, 1f);
        // each cut lands, on them, lower while it's slowed (in a flurry yours is the short one and theirs is under it, or it's all one roar);
        // the last pair are the slam
        for (int i = 0; i < script.cuts.length; i++) {
            Cut c = script.cuts[i];
            if (c.time >= script.slam || !cross(c.time, now)) continue;
            double next = script.slam;
            for (Cut o : script.cuts) if (o.time > c.time) next = Math.min(next, o.time);
            boolean flurry = next - c.time < 3;
            sound(sl, v0, c.adept ? Adept.landing(kind) : flurry ? ModSounds.PINKY_CUT_QUICK.get() : ModSounds.PINKY_CUT.get(), c.adept ? flurry ? 0.7f : 1.3f : 1.6f,
                    (script.slowed(c.time) ? 0.8f : 1) * (0.96f + 0.08f * sl.random.nextFloat()));
        }
        if (kind == Adept.MAO && cross(70, now)) sound(sl, at, ModSounds.PINKY_LEAP.get(), 1f, 1f);
        if (kind == Adept.WU && cross(60, now)) sound(sl, adept(now), ModSounds.PINKY_NEIGH.get(), 1f, 1f);
        if (kind == Adept.WU && cross(67, now)) sound(sl, adept(now), ModSounds.PINKY_HOOVES.get(), 1.2f, 0.85f);
        if (kind == Adept.YOU && cross(57, now)) sound(sl, adept(now), ModSounds.PINKY_FIRE_WAVE.get(), 1f, 0.9f);
        if (kind == Adept.SI && cross(CAUGHT, now)) sound(sl, v0, ModSounds.PINKY_BIND.get(), 1.3f, 1f);
        // (these two draw breath first: begun early, so they break on the beat)
        if (soon(real, 9, script.flash)) sound(sl, at, ModSounds.PINKY_FLASH.get(), 1.2f, 1f);
        if (soon(real, 2, script.slam)) sound(sl, v0, ModSounds.PINKY_CARVE.get(), 2.2f, 1f);
        for (Hit h : script.hits) if (cross(h.time, now)) hit(p, s, sl, h, more);
        last = now;
    }

    /** Whether {@code t} is {@code ahead} real ticks off. */
    private boolean soon(int real, int ahead, double t) {
        return script.time(real + ahead) >= t && script.time(real + ahead - 1) < t;
    }

    boolean cross(double t, double now) {
        return t > last && t <= now;
    }

    void hit(ServerPlayer p, PinkyKit.State s, ServerLevel sl, Hit h, float more) {
        boolean slam = h.time == script.slam;
        Vec3 mid = v0.add(0, 1, 0);
        if (h.adept) {
            if (target != null && target.isAlive() && other != null && other.isAlive()) other.land(target, h.base * more, 1, 1);
            return;
        }
        // you: them, and whoever else is in reach of it
        s.hit.clear();
        List<LivingEntity> on = new ArrayList<>(MiddleKit.victims(p, v0, (slam ? 4.4 : 3.6) + wide, -2));
        if (target != null && target.isAlive() && !on.contains(target)) on.add(target);
        for (LivingEntity e : on) PinkyKit.strike(p, e, h.base * more, slam ? 2 : 1, slam ? 3 : 1, e == target ? 0 : slam ? 0.5 : 0.05, 0, s);
        if (target != null) target.setDeltaMovement(Vec3.ZERO);
    }

    static void sound(ServerLevel sl, Vec3 at, SoundEvent e, float vol, float pitch) {
        sl.playSound(null, at.x, at.y + 1, at.z, e, SoundSource.PLAYERS, vol, pitch);
    }

    /** Over (or cut short): they're let go, the Adept's their own again; you're set down where it left you, or where you began. */
    void end(ServerPlayer p, boolean land) {
        if (target != null && target.isAlive()) {
            if (lift > 0 && stood != null && last > CAUGHT && last < DOWN + 3) target.setPos(stood);
            Stasis.release(target);
        }
        if (!land) ApocalypseServer.unprotect(p);
        if (other != null && other.isAlive()) {
            if (land) other.sceneAt(adept(script.end), ThumbFlurry.yaw(adeptFacing(script.end)));
            other.sceneOver();
        }
        if (!land || p.level() != world) return;
        Vec3 to = lord(script.end);
        var box = p.getDimensions(p.getPose()).makeBoundingBox(to).deflate(0.01);
        if (!world.noCollision(p, box) || ThumbFlurry.lava(world, box)) to = p0;
        p.teleportTo(to.x, to.y, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.hurtMarked = true;
    }
}
