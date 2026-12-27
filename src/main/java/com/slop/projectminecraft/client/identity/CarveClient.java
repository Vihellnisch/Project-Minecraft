package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.CameraShake;
import com.slop.projectminecraft.client.CinematicCamera;
import com.slop.projectminecraft.client.juice.ImpactFrame;
import com.slop.projectminecraft.client.pinky.LordFx;
import com.slop.projectminecraft.client.render.ArcFx;
import com.slop.projectminecraft.identity.CarveScene;
import com.slop.projectminecraft.identity.PinkyKit;
import com.slop.projectminecraft.identity.ThumbFlurry;
import com.slop.projectminecraft.network.CarvePayload;
import com.slop.projectminecraft.pinky.Adept;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

import static com.slop.projectminecraft.identity.CarveScene.*;

/**
 * I Carve the Path of a Lord's cutscene on the client (identity/CarveScene has the script): your body and the Adept's driven along it,
 * the camera cutting with it, the crescents, streaks and petals. Anyone else near sees the two of you do it from where they stand.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class CarveClient {
    private CarveClient() {}

    static final class Run {
        final CarvePayload p;
        final CarveScene s;
        final float height;
        int age;
        /** The server's done with it: you're where it set you down (the camera may still be on its way back). */
        boolean over;
        double last = -1;

        Run(CarvePayload p, CarveScene s, float height) {
            this.p = p;
            this.s = s;
            this.height = height;
        }

        double st(float partial) {
            return s.script.time(age + partial);
        }
    }

    /** By the caster's id. */
    static final Map<Integer, Run> RUNS = new HashMap<>();
    @Nullable static Object lastLevel;
    static final ParticleOptions RED = new DustParticleOptions(new Vector3f(0.86f, 0.05f, 0.09f), 1.5f), BLACK = new DustParticleOptions(new Vector3f(0.05f, 0.02f, 0.04f), 1.5f);
    /** The Adepts' streaks: Mao's yellow, Wu's steel, You's fire, Si's purple. */
    static final float[][] STREAK = {{1f, 0.8f, 0.12f}, {0.8f, 0.85f, 0.92f}, {1f, 0.4f, 0.08f}, {0.65f, 0.2f, 1f}};
    static final ParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.6f, 0.16f, 1f), 1.3f), VIOLET = new DustParticleOptions(new Vector3f(0.95f, 0.35f, 1f), 1f);

    public static void start(CarvePayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        check(mc);
        Entity t = mc.level.getEntity(p.target());
        Run r = new Run(p, new CarveScene(mc.level, p.p0(), p.v0(), p.a0(), p.kind(), p.size(), p.wide(), p.high()), t == null ? 1.8f : t.getBbHeight());
        RUNS.put(p.caster(), r);
        if (mc.player != null && mc.player.getId() == p.caster()) CinematicCamera.play(new Cam(r));
    }

    /** The server's done with it: if that's early, the camera's given back now. */
    static void ended(int caster) {
        Run r = RUNS.get(caster);
        if (r == null) return;
        r.over = true;
        if (r.age >= r.s.script.real() - 20) return;
        RUNS.remove(caster);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == caster) CinematicCamera.stop();
    }

    /** Whose the scene they're in is (Adept.kind()). */
    static int kind(int caster) {
        Run r = RUNS.get(caster);
        return r == null ? 0 : r.s.kind;
    }

    /** The script's key for whoever's in it, or -1. */
    static float key(int caster, float partial) {
        Run r = RUNS.get(caster);
        return r == null ? -1 : (float) r.st(partial);
    }

    /** The same for the Adept in it (client/pinky/AdeptAnim), or -1. */
    public static float adeptKey(int adept, float partial) {
        for (Run r : RUNS.values()) if (r.p.adept() == adept) return (float) r.st(partial);
        return -1;
    }

    static void check(Minecraft mc) {
        if (mc.level == lastLevel) return;
        lastLevel = mc.level;
        if (mc.player != null && RUNS.containsKey(mc.player.getId())) CinematicCamera.stop();
        RUNS.clear();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        check(mc);
        if (RUNS.isEmpty()) return;
        for (Run r : RUNS.values()) {
            r.age++;
            double now = r.st(0);
            // the Adept: where the script has them a tick on (what's drawn runs from the last tick's place to this one's)
            if (r.age < r.s.script.real() && mc.level.getEntity(r.p.adept()) instanceof Adept a) {
                double t = r.st(1);
                a.setPos(r.s.adept(t));
                float yaw = ThumbFlurry.yaw(r.s.adeptFacing(t));
                a.setYRot(yaw);
                a.yBodyRot = yaw;
                a.yHeadRot = yaw;
            }
            if (mc.player != null && mc.player.getId() == r.p.caster()) {
                for (Hit h : r.s.script.hits())
                    if (h.time() > r.last && h.time() <= now) {
                        boolean slam = h.time() == r.s.script.slam(), big = slam || r.s.script.slowed(h.time()) || r.s.kind == Adept.SI && h.time() == CAUGHT;
                        CameraShake.add(slam ? 0.9f : big ? 0.45f : 0.22f);
                        if (big) ImpactFrame.trigger(ImpactFrame.RED, slam ? 140 : 70);
                    }
            }
            show(mc.level, r, now);
            r.last = now;
        }
        RUNS.values().removeIf(r -> r.age > r.s.script.real() + 2);
    }

    /** Your body along the script (where it is a tick on, as the Adept's). */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof LocalPlayer p) || p != Minecraft.getInstance().player) return;
        Run r = RUNS.get(p.getId());
        if (r == null || r.over || r.age >= r.s.script.real()) return;
        double t = r.st(2);
        p.setPos(r.s.lord(t));
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        float yaw = ThumbFlurry.yaw(r.s.lordFacing(t));
        p.setYRot(yaw);
        p.setXRot(0);
        p.yBodyRot = yaw;
        p.yHeadRot = yaw;
    }

    // ------------------------------------------------------------------ what it leaves in the air

    static boolean in(double t, double a, double b) {
        return t >= a && t < b;
    }

    static void puff(ClientLevel lv, ParticleOptions o, Vec3 at, Vec3 v) {
        lv.addParticle(o, true, at.x, at.y, at.z, v.x, v.y, v.z);
    }

    static Vec3 rnd(RandomSource rs, double s) {
        return new Vec3(rs.nextGaussian() * s, rs.nextGaussian() * s, rs.nextGaussian() * s);
    }

    static void crescent(Vec3 at, Vec3 dir, int style, int roll, int sweep, double radius) {
        LordFx.add(at, dir, PinkyKit.fxData(style, roll, sweep, radius));
    }

    static boolean passing(int[][] ps, double now) {
        for (int[] p : ps) if (p[2] == 0 && in(now, p[0], p[1] + 1)) return true;
        return false;
    }

    /** What the Adept leaves in the air: smoke, a horse's dust, fire, the snake's purple. */
    static ParticleOptions trail(int kind, RandomSource rs) {
        return kind == Adept.YOU ? ParticleTypes.FLAME : kind == Adept.SI ? rs.nextBoolean() ? PURPLE : VIOLET : ParticleTypes.POOF;
    }

    /** One tick of it at script time {@code now}. */
    static void show(ClientLevel lv, Run r, double now) {
        RandomSource rs = lv.random;
        CarveScene s = r.s;
        Script q = s.script;
        java.util.function.DoublePredicate at = t -> t > r.last && t <= now;
        double was = Math.max(0, r.last), wide = s.wide;
        int theirs = PinkyKit.adeptFx(s.kind), slam = q.slam();
        float[] c = STREAK[s.kind];
        Vec3 L0 = s.lord(was), L = s.lord(now), A0 = s.adept(was), A = s.adept(now), V = s.v0.add(0, Math.min(1.4, r.height * 0.55), 0), G = s.v0.add(0, 0.1, 0);
        boolean charge = s.kind == Adept.WU && in(now, 67, slam + 1), lunge = s.kind == Adept.SI && in(now, 63, slam + 1);
        // the streaks behind each pass
        if ((passing(q.lordPass(), now) || charge || lunge) && L0.distanceToSqr(L) > 0.04) {
            ArcFx.addBeam(L0.add(0, 1, 0), L.add(0, 1, 0), 8, 0.7f, 0.9f, 0.05f, 0.08f, false);
            ArcFx.addBeam(L0.add(0, 1.05, 0), L.add(0, 1.05, 0), 6, 0.22f, 1f, 0.5f, 0.4f, false);
            for (int i = 0; i < 4; i++) puff(lv, i % 2 == 0 ? BLACK : RED, L0.lerp(L, i / 4.0).add(rnd(rs, 0.25)).add(0, 0.8, 0), Vec3.ZERO);
        }
        if ((passing(q.adeptPass(), now) || charge) && A0.distanceToSqr(A) > 0.04) {
            ArcFx.addBeam(A0.add(0, 1, 0), A.add(0, 1, 0), 8, 0.65f, c[0], c[1], c[2], false);
            ArcFx.addBeam(A0.add(0, 1.05, 0), A.add(0, 1.05, 0), 6, 0.2f, 1f, 0.95f, 0.85f, false);
            for (int i = 0; i < 3; i++) puff(lv, trail(s.kind, rs), A0.lerp(A, i / 3.0).add(0, 0.3, 0).add(rnd(rs, 0.15)), Vec3.ZERO);
        }
        // the cuts: a crescent of each one's own colour across them
        for (Cut k : q.cuts())
            if (at.test(k.time())) crescent(k.adept() ? V.add(0, 0.1, 0) : V, k.adept() ? s.adeptFacing(k.time()) : s.lordFacing(k.time()), k.adept() ? theirs : PinkyKit.FX_RED, k.roll(), k.sweep(), k.radius() + wide);
        for (Hit h : q.hits()) {
            if (!at.test(h.time())) continue;
            for (int i = 0; i < 10; i++) puff(lv, ParticleTypes.CRIT, V, rnd(rs, 0.5));
            for (int i = 0; i < 8; i++) puff(lv, h.adept() && s.kind == Adept.SI ? PURPLE : RED, V.add(rnd(rs, 0.4)), Vec3.ZERO);
        }
        // the petals: up behind you in the cut-in (none before you, where the camera is)
        if (in(now, CUTIN, CUTIN_END))
            for (int i = 0; i < 3; i++) puff(lv, i == 0 ? BLACK : RED, L.subtract(s.f.scale(0.7 + rs.nextDouble() * 1.4)).add(s.r.scale(rs.nextGaussian() * 1.4)).add(0, 0.6 + rs.nextDouble() * 1.8, 0), Vec3.ZERO);
        switch (s.kind) {
            case Adept.WU -> wu(lv, r, now, at, L, A);
            case Adept.YOU -> you(lv, r, now, at, L, A);
            case Adept.SI -> si(lv, r, now, at, L, A, V);
            default -> mao(lv, r, now, at, L, A);
        }
        if (at.test(q.flash())) lv.addParticle(ParticleTypes.FLASH, true, L.x, L.y + 1, L.z, 0, 0, 0);
        if (at.test(slam)) {
            Vec3 dl = s.lordFacing(slam);
            crescent(V, dl.yRot(0.5f), PinkyKit.FX_RED, -70, 200, 3.8 + wide);
            crescent(G, dl, PinkyKit.FX_PILLAR, 0, 0, 5.0);
            crescent(G, dl, PinkyKit.FX_RING, 0, 0, 5.2 + wide);
            crescent(G.add(0, 0.05, 0), dl, PinkyKit.FX_RING, 0, 0, 3.4 + wide);
            var floor = lv.getBlockState(BlockPos.containing(s.v0.x, s.v0.y - 0.5, s.v0.z));
            for (int i = 0; i < (s.kind == Adept.WU ? 90 : 40) && !floor.isAir(); i++)
                puff(lv, new BlockParticleOption(ParticleTypes.BLOCK, floor), G.add(rs.nextGaussian() * 1.2, 0.1, rs.nextGaussian() * 1.2), new Vec3(0, 0.3, 0));
            for (int i = 0; i < 90; i++) {
                Vec3 d = new Vec3(rs.nextGaussian(), rs.nextDouble() * 1.1, rs.nextGaussian()).normalize();
                ParticleOptions o = s.kind == Adept.SI && i % 2 == 0 ? i % 4 == 0 ? PURPLE : VIOLET : i % 4 == 0 ? BLACK : RED;
                puff(lv, o, G.add(d.scale(0.8 + rs.nextDouble() * 3.6)), Vec3.ZERO);
                if (s.kind == Adept.YOU && i < 50) puff(lv, ParticleTypes.FLAME, V.add(d.scale(0.4)), d.scale(0.1 + rs.nextDouble() * 0.25));
            }
        }
        // after: the cuts still opening on them, by turns
        for (int i = 0; i < 6; i++)
            if (at.test(q.land() - 1 + i * 1.5))
                crescent(V.add(rnd(rs, 0.25)), new Vec3(rs.nextGaussian(), 0, rs.nextGaussian()), i % 2 == 0 ? PinkyKit.FX_RED : theirs, rs.nextInt(150) - 75, 200, 2.2 + rs.nextDouble() + wide);
        if (now > slam)
            for (int i = 0; i < 6; i++)
                puff(lv, i % 3 == 0 ? BLACK : s.kind == Adept.SI && i % 3 == 1 ? PURPLE : RED, s.v0.add(rs.nextGaussian() * 1.7, 0.2 + rs.nextDouble() * 3, rs.nextGaussian() * 1.7), Vec3.ZERO);
    }

    /** Petals drawn up round {@code c}. */
    static void petals(ClientLevel lv, Run r, Vec3 c, RandomSource rs) {
        for (int i = 0; i < 3; i++) {
            double a = r.age * 0.4 + i * 2.09, o = 1.6 - (r.age * 0.09 + i * 0.33) % 1 * 1.2;
            puff(lv, i == 0 ? BLACK : RED, c.add(Math.cos(a) * o, 0.2 + rs.nextDouble() * 1.4, Math.sin(a) * o), Vec3.ZERO);
        }
    }

    /** A storm of them whirling about the target, {@code n} a tick, grown {@code grow} (0..1). */
    static void storm(ClientLevel lv, Run r, RandomSource rs, int n, double grow, ParticleOptions other) {
        for (int i = 0; i < n; i++) {
            double a = r.age * 0.55 + i * Math.PI * 4 / n, up = rs.nextDouble() * 3.4 * grow, o = (1.5 + r.s.wide + up * 0.45 + rs.nextDouble() * 0.7) * grow;
            puff(lv, i % 4 == 0 ? BLACK : i % 4 == 1 ? other : RED, r.s.v0.add(Math.cos(a) * o, 0.15 + up, Math.sin(a) * o), Vec3.ZERO);
        }
    }

    /** Mao: the storm they whirl in, the leap, falling. */
    static void mao(ClientLevel lv, Run r, double now, java.util.function.DoublePredicate at, Vec3 L, Vec3 A) {
        RandomSource rs = lv.random;
        if (in(now, 64, 70)) petals(lv, r, L, rs);
        if (in(now, 46, 70)) storm(lv, r, rs, 22, Math.min(1, (now - 46) / 6), RED);
        if (in(now, 70, 88))
            for (int i = 0; i < 5; i++) {
                puff(lv, i % 2 == 0 ? BLACK : RED, L.add(rnd(rs, 0.35)).add(0, 0.8, 0), Vec3.ZERO);
                if (i < 3) puff(lv, ParticleTypes.POOF, A.add(rnd(rs, 0.3)).add(0, 0.8, 0), Vec3.ZERO);
            }
        if (at.test(70))
            for (int k = 0; k < 16; k++) {
                Vec3 d = new Vec3(Math.cos(k * Math.PI / 8), 0, Math.sin(k * Math.PI / 8)).scale(0.25);
                puff(lv, ParticleTypes.POOF, L.add(0, 0.1, 0), d);
                puff(lv, ParticleTypes.POOF, A.add(0, 0.1, 0), d);
            }
    }

    /** Wu: dust off the hooves as long as they gallop, the wind of the drawing off, petals torn along by it. */
    static void wu(ClientLevel lv, Run r, double now, java.util.function.DoublePredicate at, Vec3 L, Vec3 A) {
        RandomSource rs = lv.random;
        var floor = lv.getBlockState(BlockPos.containing(A.x, r.s.v0.y - 0.5, A.z));
        if ((in(now, 1, 9) || in(now, 14, 20) || in(now, 26, 40) || in(now, 67, 70)) && !floor.isAir())
            for (int i = 0; i < 5; i++) puff(lv, new BlockParticleOption(ParticleTypes.BLOCK, floor), A.add(rs.nextGaussian() * 0.4, 0.1, rs.nextGaussian() * 0.4), new Vec3(0, 0.2, 0));
        if (in(now, 36, 54)) storm(lv, r, rs, 10, Math.min(1, (now - 36) / 6), RED);
        if (in(now, 55, 67)) {
            petals(lv, r, L, rs);
            for (int i = 0; i < 4; i++) puff(lv, i % 2 == 0 ? BLACK : RED, A.add(rnd(rs, 0.5)).add(r.s.f.scale(0.6)).add(0, 1.2, 0), Vec3.ZERO);
        }
    }

    /** You: a whirl of fire and petals about them, the fire on them as You burns them, a line of it left through them by the last. */
    static void you(ClientLevel lv, Run r, double now, java.util.function.DoublePredicate at, Vec3 L, Vec3 A) {
        RandomSource rs = lv.random;
        Vec3 v0 = r.s.v0;
        if (in(now, 1, 14) || in(now, 57, 66)) for (int i = 0; i < 2; i++) puff(lv, i == 0 ? ParticleTypes.FLAME : RED, A.add(rnd(rs, 0.4)).add(0, 1, 0), Vec3.ZERO);
        if (in(now, 18, 36)) {
            storm(lv, r, rs, 14, Math.min(1, (now - 17) / 5), RED);
            for (int i = 0; i < 14; i++) {
                double a = -r.age * 0.8 + i * Math.PI / 7, o = 2 + r.s.wide + rs.nextDouble() * 0.6;
                puff(lv, ParticleTypes.FLAME, v0.add(Math.cos(a) * o, 0.3 + rs.nextDouble() * 1.9, Math.sin(a) * o), new Vec3(-Math.sin(a), 0.25, Math.cos(a)).scale(-0.12));
            }
        }
        if (in(now, 38, 56))
            for (int i = 0; i < 5; i++) {
                double a = r.age * 0.9 + i * 1.257;
                puff(lv, i % 2 == 0 ? BLACK : RED, L.add(Math.cos(a) * 1.7, 0.7 + rs.nextDouble() * 0.6, Math.sin(a) * 1.7), Vec3.ZERO);
            }
        for (double t : new double[]{40, 45, 47.5, 50})
            if (at.test(t)) for (int i = 0; i < 26; i++) puff(lv, i % 6 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, v0.add(0, 1.1, 0).add(rnd(rs, 0.25)), rnd(rs, 0.09));
        if (now > 68 && now < 82)
            for (int i = 0; i < 8; i++) puff(lv, i % 3 == 0 ? ParticleTypes.SMOKE : ParticleTypes.FLAME, v0.add(r.s.f.scale(rs.nextDouble() * 9 - 4.5)).add(0, 0.15 + rs.nextDouble() * 0.5, 0), new Vec3(0, 0.03, 0));
    }

    /** Si: the lash's own purple down the chain, then the coil of it round them, wound tight, till it's pulled. */
    static void si(ClientLevel lv, Run r, double now, java.util.function.DoublePredicate at, Vec3 L, Vec3 A, Vec3 V) {
        RandomSource rs = lv.random;
        CarveScene s = r.s;
        for (Cut k : s.script.cuts())
            if (k.adept() && at.test(k.time())) {
                ArcFx.addBeam(A.add(0, 1.1, 0), V, 6, 0.4f, 0.7f, 0.2f, 1f, false);
                for (int i = 0; i < 12; i++) puff(lv, i % 2 == 0 ? PURPLE : VIOLET, A.add(0, 1.1, 0).lerp(V, i / 12.0).add(rnd(rs, 0.12)), Vec3.ZERO);
            }
        if (in(now, CAUGHT, DOWN + 1)) {
            Entity t = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(r.p.target());
            Vec3 c = t == null ? s.v0 : t.position();
            double wind = Math.min(1, (now - CAUGHT) / 4), o = (0.75 + s.wide) * (1.6 - 0.6 * wind), tall = Math.min(3, r.height);
            for (int i = 0; i < 20; i++) {
                double u = i / 20.0, a = u * Math.PI * 5 + now * 0.25;
                puff(lv, i % 3 == 0 ? VIOLET : PURPLE, c.add(Math.cos(a) * o, tall * (0.1 + 0.8 * u), Math.sin(a) * o), Vec3.ZERO);
            }
            for (int i = 0; i < 4; i++) puff(lv, i == 0 ? RED : PURPLE, s.v0.add(rs.nextGaussian() * 1.6, 0.08, rs.nextGaussian() * 1.6), Vec3.ZERO);
            if (in(now, HUNG, 53)) petals(lv, r, L, rs);
        }
    }

    // ------------------------------------------------------------------ the cut-in's caption

    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        Run r = mc.player == null ? null : RUNS.get(mc.player.getId());
        if (r == null) return;
        ThumbFlurryClient.caption(g, r.age + dt.getGameTimeDeltaPartialTick(true) - CUTIN, Component.translatable("gui.projectminecraft.mirror.pinky.carve_with", Adept.name(r.s.kind)).getString(),
                Component.translatable("message.projectminecraft.pinky_kit.carve").getString(), 0xD01020, PinkyKitClient.ADEPT_COLOR[r.s.kind] & 0xFFFFFF);
    }

    // ------------------------------------------------------------------ the camera

    static final class Cam implements CinematicCamera.Director {
        final Run r;

        Cam(Run r) {
            this.r = r;
        }

        @Override
        public int duration() {
            return r.s.script.real();
        }

        @Override
        public void frame(float real, CinematicCamera.Shot shot) {
            CarveScene s = r.s;
            Script q = s.script;
            double t = q.time(real), k = s.size;
            float ft = (float) t;
            Vec3 f = s.f, side = s.r, V = s.v0.add(0, 1.1 + 0.25 * Math.max(0, r.height - 2), 0), L = s.lord(t).add(0, 1.2, 0), A = s.adept(t).add(0, 1.2, 0);
            shot.letterbox = 1;
            shot.fov = 70;
            if (t >= CUTIN && t < CUTIN_END) {
                // the cut-in: close on you, near frozen, a red cast
                shot.lookAt(L.add(f.scale(1.9)).subtract(side.scale(1.0)).add(0, 0.2, 0), L.add(0, 0.12, 0));
                shot.fov = 50;
                shot.roll = 8;
                shot.fadeColor = 0x400000;
                shot.fade = 0.22f;
            } else if (t < (s.kind == Adept.WU || s.kind == Adept.YOU ? 6 : CUTIN)) {
                // the three of them in a line, from the side, pushing in
                float in = CinematicCamera.ease(ft, 0, CUTIN);
                shot.lookAt(V.subtract(side.scale((8.2 - 1.6 * in) * k + s.wide)).subtract(f.scale(1.2)).add(0, 0.7 - 0.5 * in, 0), V.subtract(f.scale(0.6)));
                shot.fov = 62;
            } else {
                switch (s.kind) {
                    case Adept.WU -> wu(shot, ft, k, V, L, A);
                    case Adept.YOU -> you(shot, ft, k, V, L, A);
                    case Adept.SI -> si(shot, ft, k, V, L, A);
                    default -> mao(shot, ft, k, V, L, A);
                }
            }
            if (t >= q.flash() && t < q.slam() + 3) {
                shot.fadeColor = 0x300000;
                shot.fade = 0.12f;
            }
            if (t >= q.flash() && t < q.flash() + 2) {
                shot.fadeColor = 0xFFFFFF;
                shot.fade = (float) (1 - (t - q.flash()) / 2) * 0.9f;
            }
            side(shot, V, L, A);
            over(shot, V);
            clear(shot, V, real);
            CinematicCamera.returnToPlayer(shot, real, q.real() - 12, q.real());
        }

        /** From {@code angle} round them (CarveScene.about), {@code far} out, {@code up} over the middle of them. */
        void from(CinematicCamera.Shot shot, Vec3 V, double angle, double far, double up, Vec3 look, float fov) {
            shot.lookAt(r.s.about(angle, far + r.s.wide, V.y - r.s.v0.y + up), look);
            shot.fov = fov;
        }

        /** By turns, crossing, the storm, the leap and the fall, landed. */
        void mao(CinematicCamera.Shot shot, float t, double k, Vec3 V, Vec3 L, Vec3 A) {
            CarveScene s = r.s;
            double w = s.wide;
            Vec3 f = s.f, side = s.r;
            if (t < 19) chase(shot, L, f, side, -1);
            else if (t < 25) beside(shot, V, A, s.adeptFacing(20), 4.6 * k + w, 1);        // (across their way, close by the one it's on)
            else if (t < 31) beside(shot, V, L, s.lordFacing(27), 4.8 * k + w, -1);
            else if (t < 39) chase(shot, A, s.adeptFacing(32), new Vec3(-s.adeptFacing(32).z, 0, s.adeptFacing(32).x), 1);
            else if (t < 47) {
                // crossing: from up over one side, turning
                float in = CinematicCamera.ease(t, 39, 47);
                shot.lookAt(s.about(335 + 22 * in, 5.4 * k + w, 1 + Math.min(3.2, s.high) - 0.6 * in), V);
                shot.fov = 64;
                shot.roll = -10 + 14 * in;
            } else if (t < 65) from(shot, V, 150 - (t - 46) * 7, 6.2 * k, 1, V.add(0, 0.2, 0), 66);         // round them the other way
            else if (t < 82) {
                // crouched, and up: from low down, looking up after them
                float up = CinematicCamera.ease(t, 70, 80);
                from(shot, V, 135, 5.6 * k, -0.7, V.add(0, 0.2, 0).lerp(L.lerp(A, 0.5), up * 0.75), 70 + 8 * up);
            } else if (t < 91) {
                // down through them, slow: across the way they fall
                float in = CinematicCamera.ease(t, 82, 91);
                from(shot, V, -45, (5.6 - 0.8 * in) * k, 0.2, V.lerp(L, 0.45 * (1 - in)).add(0, 0.2, 0), 66);
                shot.roll = 5;
            } else landed(shot, t, V, L);
        }

        /** Side by side: riding with them, there and back past it; round, as Wu gallops round; low before Wu as they draw off; both in. */
        void wu(CinematicCamera.Shot shot, float t, double k, Vec3 V, Vec3 L, Vec3 A) {
            CarveScene s = r.s;
            Vec3 M = L.lerp(A, 0.5);
            if (t < CUTIN) together(shot, t, L, A);
            else if (t < 22) {
                shot.lookAt(V.lerp(M, 0.75).add(s.r.scale(4.4 * k + s.wide)).add(0, 0.1, 0), M.lerp(V, 0.35));
                shot.fov = 74;
            } else if (t < 33) {
                float in = CinematicCamera.ease(t, 22, 33);
                from(shot, V, 184, (6.8 - 0.5 * in) * k, 0.5 - 0.6 * in, V.lerp(M, 0.4), 68);
                shot.roll = -5;
            } else if (t < 52) {
                float in = CinematicCamera.ease(t, 33, 44);
                from(shot, V, 118 - (t - 33) * 1.8, (6.4 - 0.8 * in) * k, 2.6 - 2.1 * in, V, 66);
            } else if (t < 60) {
                float in = CinematicCamera.ease(t, 52, 60);
                shot.lookAt(A.subtract(s.f.scale(3.6 - 0.5 * in)).subtract(s.r.scale(2.2)).add(0, -0.6, 0), A.add(0, 0.5, 0));
                shot.fov = 66;
            } else if (t < 65) from(shot, V, 266, 7.0 * k, -0.4, V.add(0, 0.3, 0), 70);
            else if (t < 77) {
                float in = CinematicCamera.ease(t, 65, 77);
                from(shot, V, 270 + 18 * in, (6.2 - 1.2 * in) * k, -0.2 + 0.3 * in, V.add(0, 0.35, 0), 68);
                shot.roll = 5 * in;
            } else {
                float in = CinematicCamera.ease(t, 77, s.script.end());
                from(shot, V, 288 - 38 * in, (5.0 + 0.6 * in) * k, 0.1 + 0.5 * in, V.add(0, 0.1, 0), 64);
            }
        }

        /** In behind the two of you; round the whirl; from the side as it burns; low as you draw off; past each other. */
        void you(CinematicCamera.Shot shot, float t, double k, Vec3 V, Vec3 L, Vec3 A) {
            CarveScene s = r.s;
            if (t < CUTIN) together(shot, t, L, A);
            else if (t < 18) chase(shot, L.lerp(A, 0.5), s.f, s.r, 1);
            else if (t < 36) from(shot, V, 110 - (t - 18) * 6, (6.8 - 0.06 * (t - 18)) * k, 1.5 - 0.05 * (t - 18), V.add(0, 0.1, 0), 66);
            else if (t < 46.5) from(shot, V, 262 + (t - 36), 5.6 * k, 0.1, V, 66);
            else if (t < 55) {
                from(shot, V, 42, 6.4 * k, 0.8, V, 62);
                shot.roll = -4;
            } else if (t < 64) {
                float in = CinematicCamera.ease(t, 55, 64);
                from(shot, V, 90, (7.4 - 0.7 * in) * k, -0.5, V.add(0, 0.3, 0), 74);
            } else if (t < 72) {
                float in = CinematicCamera.ease(t, 64, 72);
                from(shot, V, 62 - 22 * in, (4.8 + 0.5 * in) * k, 0.7 - 0.4 * in, V, 76);
                shot.roll = -8 + 10 * in;
            } else landed(shot, t, V, L);
        }

        /** From one side the whole way, you to the left and the snake to the right of it, closer as it goes; along the blade at them hung. */
        void si(CinematicCamera.Shot shot, float t, double k, Vec3 V, Vec3 L, Vec3 A) {
            CarveScene s = r.s;
            if (t < 19) from(shot, V, 218, 5.6 * k, 0.2, V.lerp(L, 0.35), 66);
            else if (t < 24) from(shot, V, 322, 5.8 * k, 0.2, V.lerp(A, 0.4), 66);
            else if (t < CAUGHT - 0.5) from(shot, V, 262 + (t - 24) * 0.7, (6.6 - 0.05 * (t - 24)) * k, 0.4, V, 66);
            else if (t < 55) {
                float in = CinematicCamera.ease(t, CAUGHT, 55);
                from(shot, V, 278 - 10 * in, (5.2 - 0.6 * in) * k, -0.5, V.add(0, 0.4, 0), 70);
            } else if (t < 62) {
                float in = CinematicCamera.ease(t, 55, 62);
                shot.lookAt(L.subtract(s.f.scale(1.5 - 0.3 * in)).subtract(s.r.scale(1.0)).add(0, 0.45, 0), V.add(0, 0.6, 0));
                shot.fov = 60 - 6 * in;
            } else if (t < 72) {
                float in = CinematicCamera.ease(t, 62, 72);
                from(shot, V, 262 + 14 * in, (5.8 - 0.8 * in) * k, 0.1, V.add(0, 0.2, 0), 68);
                shot.roll = -5 * in;
            } else {
                float in = CinematicCamera.ease(t, 72, s.script.end());
                from(shot, V, 276 - 30 * in, (5.0 + 1.2 * in) * k, 0.1 + 0.7 * in, V, 66);
            }
        }

        /** The two of you, side by side, from before you. */
        void together(CinematicCamera.Shot shot, float t, Vec3 L, Vec3 A) {
            float in = CinematicCamera.ease(t, 6, CUTIN);
            Vec3 M = L.lerp(r.s.adept(CUTIN).add(0, 1.2, 0), 0.4);
            shot.lookAt(M.add(r.s.f.scale(3.4 - 0.7 * in)).add(r.s.r.scale(3.6)).add(0, 0.5 - 0.4 * in, 0), M);
            shot.fov = 66;
        }

        /** Landed past them: low before you, them and the Adept behind. */
        void landed(CinematicCamera.Shot shot, float t, Vec3 V, Vec3 L) {
            Script q = r.s.script;
            Vec3 fc = r.s.lordFacing(Math.min(t, q.turn()));
            float in = CinematicCamera.ease(t, q.slam() + 3, q.end());
            shot.lookAt(L.add(fc.scale(2.9 + 0.7 * in)).add(new Vec3(-fc.z, 0, fc.x).scale(1.5)).add(0, -0.35, 0), L.lerp(V, 0.4).add(0, -0.1, 0));
            shot.fov = 60;
        }

        /** Low behind whoever's going through them. */
        static void chase(CinematicCamera.Shot shot, Vec3 who, Vec3 dir, Vec3 side, int sgn) {
            shot.lookAt(who.subtract(dir.scale(3.3)).add(side.scale(1.4 * sgn)).add(0, 0.25, 0), who.add(dir.scale(2.5)));
            shot.fov = 84;
        }

        /** Square across a pass, turning with whoever makes it. */
        static void beside(CinematicCamera.Shot shot, Vec3 V, Vec3 who, Vec3 dir, double far, int sgn) {
            shot.lookAt(V.add(new Vec3(-dir.z, 0, dir.x).scale(far * sgn)).add(0, 0.1, 0), V.lerp(who, 0.4));
            shot.fov = 68;
        }

        /** Out of the ground and the grass: over whatever's under it and close about it, easing up to it as it comes near. */
        static void over(CinematicCamera.Shot shot, Vec3 V) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            Vec3 at = shot.pos;
            double least = at.y;
            for (int x = Mth.floor(at.x) - 2; x <= Mth.floor(at.x) + 2; x++)
                for (int z = Mth.floor(at.z) - 2; z <= Mth.floor(at.z) + 2; z++) {
                    double dx = at.x - Mth.clamp(at.x, x, x + 1), dz = at.z - Mth.clamp(at.z, z, z + 1);
                    double top = top(mc.level, x, z, at.y);
                    if (!Double.isNaN(top)) least = Math.max(least, top + 0.4 - 0.9 * Math.max(0, Math.sqrt(dx * dx + dz * dz) - 0.5));
                }
            rise(shot, V, least - at.y);
        }

        /** The top of what's there: what the camera's in, or what's under it (NaN: nothing near, or a wall). */
        static double top(net.minecraft.world.level.Level lv, int x, int z, double from) {
            net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos(x, Mth.floor(from), z);
            boolean in = !lv.getBlockState(m).getShape(lv, m).isEmpty();
            for (int i = 0; i < 4; i++) {
                m.move(0, in ? 1 : -1, 0);
                boolean solid = !lv.getBlockState(m).getShape(lv, m).isEmpty();
                if (solid == in) continue;
                if (in) m.move(0, -1, 0);
                return m.getY() + lv.getBlockState(m).getShape(lv, m).max(net.minecraft.core.Direction.Axis.Y);
            }
            return Double.NaN;
        }

        /** Up by so much, still at what it's looking at. */
        static void rise(CinematicCamera.Shot shot, Vec3 V, double up) {
            if (up < 1e-3) return;
            Vec3 at = shot.pos.add(Vec3.directionFromRotation(shot.pitch, shot.yaw).scale(shot.pos.distanceTo(V)));
            shot.lookAt(shot.pos.add(0, up, 0), at);
        }

        private boolean flip, cut;

        /** From whichever side of them more of it's to be seen, wall or pillar: picked at each cut, kept till the next. */
        void side(CinematicCamera.Shot shot, Vec3 V, Vec3 L, Vec3 A) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return;
            Vec3 plain = shot.pos, over = across(plain, V), at = plain.add(Vec3.directionFromRotation(shot.pitch, shot.yaw).scale(plain.distanceTo(V)));
            cut = was.distanceToSqr(plain) > 1.5;
            was = plain;
            if (cut) flip = hidden(mc, over, V, L, A) < hidden(mc, plain, V, L, A);
            if (!flip) return;
            shot.lookAt(over, across(at, V));
            shot.roll = -shot.roll;
        }

        private Vec3 across(Vec3 at, Vec3 V) {
            return at.subtract(r.s.r.scale(2 * at.subtract(V).dot(r.s.r)));
        }

        private static int hidden(Minecraft mc, Vec3 from, Vec3... those) {
            int n = 0;
            for (Vec3 at : those) if (blocked(mc, at, from) != null) n++;
            return n;
        }

        private double raised;
        private float before;
        private Vec3 was = Vec3.ZERO;

        /** No wall between it and them: up over it (eased, but at a cut), or else in front of it. */
        void clear(CinematicCamera.Shot shot, Vec3 V, float real) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return;
            double want = 0;
            while (want < 3.5 && blocked(mc, V, shot.pos.add(0, want, 0)) != null) want += 0.5;
            if (want >= 3.5) want = 0;
            raised = cut ? want : Mth.lerp(Math.min(1, (real - before) * (want > raised ? 0.8 : 0.2)), raised, want);
            before = real;
            rise(shot, V, raised);
            HitResult hit = blocked(mc, V, shot.pos);
            if (hit != null && want == 0) shot.pos = hit.getLocation().lerp(V, 0.12);
        }

        @Nullable
        private static HitResult blocked(Minecraft mc, Vec3 V, Vec3 at) {
            HitResult hit = mc.level.clip(new ClipContext(V, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            return hit.getType() == HitResult.Type.MISS ? null : hit;
        }
    }
}
