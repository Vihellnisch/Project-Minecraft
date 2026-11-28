package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.abno.Fluchschutze;
import com.slop.projectminecraft.client.render.FxRenderTypes;
import com.slop.projectminecraft.network.FellShotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Der Fluchschütze's fight as the clients see it:
 * <ul>
 * <li>his aim line: a thin red laser from his muzzle that follows its target, flickering, then locks (brighter, steady) a
 * moment before he fires; the heavy shots draw it thicker and the Target Readjustment Fire thickest, pulsing;</li>
 * <li>his magic circles (red, as his Limbus boss draws them): See Through Defenses opens two at his muzzle that the round
 * goes through; Target Readjustment Fire opens a corridor of big circles leading into the mark and cages it in three more,
 * and when it fires they burst and scatter round the mark;</li>
 * <li>his rounds: a hot streak from the muzzle with a flash, smoke where it leaves and sparks where it lands;</li>
 * <li>his mark: a red ring with four notches turning over the Stigmatized one's head, and a faint line down to them.</li>
 * </ul>
 */
public final class FellFx {
    private FellFx() {}

    static final DustParticleOptions SPARK = new DustParticleOptions(new Vector3f(1.0f, 0.55f, 0.25f), 0.6f);
    static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0f, 0.1f, 0.08f), 1.0f);
    static final RandomSource R = RandomSource.create();
    static final Vec3 UP = new Vec3(0, 1, 0);

    record Tracer(Vec3 a, Vec3 b, int kind, int[] age) {
    }

    /** A circle left behind by a shot: it flies from {@code at} along {@code drift}, turning, swelling and fading. */
    record Shard(Vec3 at, Vec3 drift, Vec3 normal, Vec3 tumble, float r, float grow, int life, int[] age) {
    }

    private static final List<Tracer> TRACERS = new ArrayList<>();
    private static final List<Shard> SHARDS = new ArrayList<>();
    /** Client tick each boss started his current aim (the circles open one by one from it). */
    private static final Map<Integer, Integer> AIM_START = new HashMap<>();
    private static int clientTick;

    /** A raining circle: where it hangs, the ground under it, its phase and when that began (client ticks), when last heard of. */
    static final class RainC {
        Vec3 pos;
        double ground;
        int phase, phaseAt, last;
    }

    private static final Map<Integer, RainC> RAINS = new HashMap<>();

    /** One of his death's two moments (kind 6 or 7) at {@code at}. */
    record Death(Vec3 at, int kind, int[] age) {
        int life() {
            return kind == 6 ? 24 : 20;
        }
    }

    private static final List<Death> DEATH = new ArrayList<>();

    public static void rain(com.slop.projectminecraft.network.FellRainPayload p) {
        RainC r = RAINS.computeIfAbsent(p.id(), k -> {
            RainC n = new RainC();
            n.phase = -1;
            return n;
        });
        r.pos = p.pos();
        r.ground = p.ground();
        r.last = clientTick;
        if (r.phase != p.phase()) {
            r.phase = p.phase();
            r.phaseAt = clientTick;
        }
    }

    public static void shot(FellShotPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Vec3 a = p.a(), b = p.b();
        if (p.kind() == 6 || p.kind() == 7) {
            // his death (Limbus' Death_Egg): 6 the glow and the dome as he goes down, 7 the flash as he becomes his egg
            DEATH.add(new Death(a, p.kind(), new int[]{0}));
            if (p.kind() == 7)
                for (int i = 0; i < 30; i++)
                    level.addParticle(RED, a.x, a.y, a.z, R.nextGaussian() * 0.35, R.nextDouble() * 0.25, R.nextGaussian() * 0.35);
            return;
        }
        if (p.kind() == 5) {
            // one of his soldiers, burst by his hand: its circles blow apart every way, and red sprays out
            for (int i = 0; i < 8; i++) {
                Vec3 out = new Vec3(R.nextGaussian(), R.nextDouble() * 0.8 + 0.1, R.nextGaussian()).normalize();
                Vec3 n = new Vec3(R.nextGaussian(), R.nextGaussian(), R.nextGaussian()).normalize();
                SHARDS.add(new Shard(b.add(out.scale(0.4)), out.scale(0.22), n, out, 0.6f + R.nextFloat() * 0.6f, 1.2f, 18, new int[]{0}));
            }
            for (int i = 0; i < 40; i++)
                level.addParticle(RED, b.x, b.y, b.z, R.nextGaussian() * 0.5, R.nextDouble() * 0.4, R.nextGaussian() * 0.5);
            return;
        }
        TRACERS.add(new Tracer(p.a(), p.b(), p.kind(), new int[]{0}));
        if (p.kind() != 1 || R.nextInt(3) == 0)
            for (int i = 0; i < 4; i++) level.addParticle(ParticleTypes.SMOKE, a.x, a.y, a.z, R.nextGaussian() * 0.02, 0.02, R.nextGaussian() * 0.02);
        for (int i = 0; i < (p.kind() >= 2 ? 14 : 5); i++)
            level.addParticle(SPARK, b.x, b.y, b.z, R.nextGaussian() * 0.15, R.nextDouble() * 0.15, R.nextGaussian() * 0.15);
        level.addParticle(ParticleTypes.SMOKE, b.x, b.y, b.z, 0, 0.03, 0);
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1e-4) return;
        Vec3 dir = d.normalize();
        if (p.kind() == 4) {
            // See Through Defenses: the two muzzle circles flare and blow forward off the barrel
            for (int i = 0; i < 2; i++)
                SHARDS.add(new Shard(a.add(dir.scale(0.9 + i * 1.1)), dir.scale(0.12 + i * 0.05), dir, Vec3.ZERO, 0.65f + i * 0.35f, 1.2f, 8, new int[]{0}));
        } else if (p.kind() == 3) {
            // Target Readjustment Fire: the corridor breaks and the circles scatter round the mark, tilting every way
            for (int i = 0; i < 5; i++) {
                Vec3 c = corridor(a, b, i);
                Vec3 out = new Vec3(R.nextGaussian(), R.nextGaussian() * 0.6 + 0.3, R.nextGaussian()).normalize();
                SHARDS.add(new Shard(c, out.scale(0.08).add(dir.scale(0.05)), dir, out, corridorR(i), 0.6f, 20, new int[]{0}));
            }
            for (int i = 0; i < 6; i++) {
                Vec3 out = new Vec3(R.nextGaussian(), R.nextDouble() * 0.9 + 0.1, R.nextGaussian()).normalize();
                Vec3 n = new Vec3(R.nextGaussian(), R.nextGaussian(), R.nextGaussian()).normalize();
                SHARDS.add(new Shard(b.add(out.scale(0.6)), out.scale(0.14), n, out, 0.7f + R.nextFloat() * 0.5f, 0.5f, 22, new int[]{0}));
            }
            for (int i = 0; i < 24; i++)
                level.addParticle(RED, b.x, b.y, b.z, R.nextGaussian() * 0.3, R.nextDouble() * 0.3, R.nextGaussian() * 0.3);
        }
    }

    public static void clear() {
        TRACERS.clear();
        SHARDS.clear();
        AIM_START.clear();
        RAINS.clear();
        DEATH.clear();
    }

    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            TRACERS.clear();
            SHARDS.clear();
            AIM_START.clear();
            RAINS.clear();
            DEATH.clear();
            return;
        }
        clientTick++;
        for (Death d : DEATH) d.age()[0]++;
        DEATH.removeIf(d -> d.age()[0] > d.life());
        RAINS.values().removeIf(r -> (r.phase == 3 && clientTick - r.phaseAt > 10) || clientTick - r.last > 120);
        for (Tracer t : TRACERS) t.age()[0]++;
        TRACERS.removeIf(t -> t.age()[0] > (t.kind() >= 2 ? 14 : 7));
        for (Shard s : SHARDS) s.age()[0]++;
        SHARDS.removeIf(s -> s.age()[0] > s.life());
        // when each boss began aiming (a new aim, or a new kind of shot, restarts the circles)
        if (Minecraft.getInstance().player != null) {
            Map<Integer, Integer> seen = new HashMap<>();
            for (Fluchschutze f : level.getEntitiesOfClass(Fluchschutze.class, Minecraft.getInstance().player.getBoundingBox().inflate(160)))
                if (f.aiming()) {
                    int key = f.getId() * 8 + f.aimKind();
                    seen.put(key, AIM_START.getOrDefault(key, clientTick));
                }
            AIM_START.clear();
            AIM_START.putAll(seen);
        }
    }

    public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        List<Fluchschutze> bosses = level.getEntitiesOfClass(Fluchschutze.class, new AABB(cam, cam).inflate(160));
        if (bosses.isEmpty() && TRACERS.isEmpty() && SHARDS.isEmpty() && RAINS.isEmpty() && DEATH.isEmpty()) return;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(FxRenderTypes.GLOW);
        Matrix4f m = new Matrix4f();
        float time = level.getGameTime() + partial;
        for (Fluchschutze f : bosses) {
            if (f.aiming()) {
                aimLine(vc, m, f, cam, partial, time);
                Integer start = AIM_START.get(f.getId() * 8 + f.aimKind());
                if (start != null) aimCircles(vc, m, f, cam, partial, time, clientTick - start + partial);
            }
            Entity mark = f.mark();
            if (mark != null && mark.isAlive()) markRing(vc, m, mark, cam, partial, time);
        }
        for (Tracer t : TRACERS) {
            float k = (t.age()[0] + partial) / (t.kind() >= 2 ? 14f : 7f);
            float fade = 1 - Mth.clamp(k, 0, 1);
            float w = t.kind() == 3 ? 0.5f : t.kind() >= 2 ? 0.3f : t.kind() == 1 ? 0.06f : 0.12f;
            Vec3 a = t.a().subtract(cam), b = t.b().subtract(cam);
            MagicShotFx.ribbon(vc, m, a, b, w * 2.2f, 0.75f, 0.12f, 0.05f, 0.25f * fade, 0.5f * fade);
            MagicShotFx.ribbon(vc, m, a, b, w, 1.0f, 0.75f, 0.45f, 0.6f * fade, 0.95f * fade);
            if (t.age()[0] < 2)
                FxRenderTypes.annulus(vc, m, a, b.subtract(a), 0, t.kind() >= 2 ? 0.7f : 0.35f, 12, 1.0f, 0.8f, 0.4f, 0.9f, 0.0f);
        }
        for (Shard s : SHARDS) {
            float age = s.age()[0] + partial, k = Mth.clamp(age / s.life(), 0, 1);
            Vec3 c = s.at().add(s.drift().scale(age)).subtract(cam);
            Vec3 n = s.tumble().lengthSqr() < 1e-6 ? s.normal() : s.normal().add(s.tumble().scale(age * 0.08)).normalize();
            float flare = age < 2 ? 1.6f : 1;
            circle(vc, m, c, n, s.r() * (1 + s.grow() * k), time * 0.12f, (1 - k) * (1 - k) * flare);
        }
        for (RainC r : RAINS.values()) rainCircle(vc, m, r, cam, partial, time);
        for (Death d : DEATH) death(vc, m, d, cam, partial, time);
        buffers.endBatch(FxRenderTypes.GLOW);
    }

    static void aimLine(VertexConsumer vc, Matrix4f m, Fluchschutze f, Vec3 cam, float partial, float time) {
        Entity tgt = f.aimTarget();
        int kind = f.aimKind();
        boolean locked = f.aimLocked();
        Vec3 to = tgt != null && !locked ? tgt.getPosition(partial).add(0, tgt.getBbHeight() / 2, 0) : f.aimPoint();
        // the designated fires never lock: they follow the mark wherever it goes
        if ((kind == 2 || kind == 3) && tgt != null) to = tgt.getPosition(partial).add(0, tgt.getBbHeight() / 2, 0);
        Vec3 from = f.muzzle(to, partial);
        float flick = locked ? 1 : 0.55f + 0.45f * (R.nextFloat() > 0.15f ? 1 : 0);
        float pulse = kind == 3 ? 0.75f + 0.25f * Mth.sin(time * 0.8f) : 1;
        float w = (kind == 3 ? 0.16f : kind >= 2 ? 0.11f : 0.06f) * (locked ? 1.5f : 1);
        Vec3 a = from.subtract(cam), b = to.subtract(cam);
        MagicShotFx.ribbon(vc, m, a, b, w * 3, 0.85f, 0.05f, 0.04f, 0.12f * flick * pulse, 0.22f * flick * pulse);
        MagicShotFx.ribbon(vc, m, a, b, w, 1.0f, 0.15f, 0.1f, 0.65f * flick * pulse, 0.9f * flick * pulse);
        // a red dot where it lands
        Vec3 n = a.subtract(b);
        if (b.lengthSqr() > 1.0) FxRenderTypes.annulus(vc, m, b, n.lengthSqr() < 1e-4 ? UP : n, 0, (locked ? 0.28f : 0.18f) * pulse, 12, 1.0f, 0.15f, 0.1f, 0.9f * flick, 0.0f);
    }

    /** The circles he opens while he aims the heavy shots, one after another from the start of the aim. */
    static void aimCircles(VertexConsumer vc, Matrix4f m, Fluchschutze f, Vec3 cam, float partial, float time, float since) {
        int kind = f.aimKind();
        if (kind != 3 && kind != 4) return;
        Entity tgt = f.aimTarget();
        Vec3 to = kind == 3 && tgt != null ? tgt.getPosition(partial).add(0, tgt.getBbHeight() / 2, 0)
                : tgt != null && !f.aimLocked() ? tgt.getPosition(partial).add(0, tgt.getBbHeight() / 2, 0) : f.aimPoint();
        Vec3 from = f.muzzle(to, partial);
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1e-4) return;
        Vec3 dir = d.normalize();
        if (kind == 4) {
            // See Through Defenses: two circles on the barrel's line, the far one bigger, turning opposite ways
            for (int i = 0; i < 2; i++) {
                float k = Mth.clamp((since - 4 - i * 6) / 6f, 0, 1);
                if (k <= 0) continue;
                Vec3 c = from.add(dir.scale(0.9 + i * 1.1)).subtract(cam);
                circle(vc, m, c, dir, (0.65f + i * 0.35f) * ease(k), time * 0.1f * (i == 0 ? 1 : -1), k);
            }
            return;
        }
        // Target Readjustment Fire: a corridor of five big circles leading into the mark...
        for (int i = 0; i < 5; i++) {
            float k = Mth.clamp((since - 6 - i * 7) / 7f, 0, 1);
            if (k <= 0) continue;
            circle(vc, m, corridor(from, to, i).subtract(cam), dir, corridorR(i) * ease(k), time * 0.07f * (i % 2 == 0 ? 1 : -1), k);
        }
        // ...and three more caging it: one tilted over it, two standing at its sides
        Vec3 side = dir.cross(UP).lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : dir.cross(UP).normalize();
        Vec3[] normals = {UP.add(dir.scale(0.6)).normalize(), side.add(dir.scale(0.5)).normalize(), side.scale(-1).add(dir.scale(0.5)).normalize()};
        Vec3[] offsets = {UP.scale(1.1), side.scale(1.0), side.scale(-1.0)};
        float size = tgt == null ? 1 : Math.max(0.8f, tgt.getBbHeight() * 0.55f);
        for (int i = 0; i < 3; i++) {
            float k = Mth.clamp((since - 34 - i * 5) / 6f, 0, 1);
            if (k <= 0) continue;
            circle(vc, m, to.add(offsets[i].scale(size * 0.8)).subtract(cam), normals[i], size * ease(k), -time * 0.09f, k);
        }
    }

    /**
     * A raining circle, face down over its target: it swells open as it follows them, stops and pulses with a red ring on the
     * ground under it (step out), pours (the rounds are tracers), then fades.
     */
    static void rainCircle(VertexConsumer vc, Matrix4f m, RainC r, Vec3 cam, float partial, float time) {
        float age = clientTick - r.phaseAt + partial;
        float open = r.phase == 0 ? ease(Mth.clamp(age / 10f, 0, 1)) : 1;
        float alpha = switch (r.phase) {
            case 0 -> 0.55f * open;
            case 1 -> 0.75f + 0.25f * Mth.sin(time * 1.2f);
            case 2 -> 1f;
            default -> 1 - Mth.clamp(age / 10f, 0, 1);
        };
        float radius = 2.5f * open;
        Vec3 c = r.pos.subtract(cam);
        circle(vc, m, c, UP, radius, time * (r.phase == 2 ? 0.3f : 0.1f), alpha);
        if (r.phase >= 1) {
            Vec3 g = new Vec3(r.pos.x, r.ground + 0.06, r.pos.z).subtract(cam);
            float warn = r.phase == 1 ? 0.5f + 0.5f * Mth.sin(time * 1.2f) : r.phase == 2 ? 0.8f : alpha * 0.6f;
            FxRenderTypes.annulus(vc, m, g, UP, 2.35f, 2.5f, 40, 1.0f, 0.1f, 0.08f, warn, warn);
            FxRenderTypes.annulus(vc, m, g, UP, 0, 2.35f, 40, 0.8f, 0.05f, 0.04f, warn * 0.22f, warn * 0.08f);
        }
    }

    /**
     * His death, after Limbus' Death_Egg effect. Kind 6, as he goes down: a soft red glow that swells and fades (1.2 s), and
     * a red dome rising off the ground round him, turning as it dissolves away from the top (1 s). Kind 7, as he becomes his
     * egg: a thin red line flashing out sideways across him (it grows, holds, then fades in the last third) and a red dot
     * swelling at its middle (fading fast).
     */
    static void death(VertexConsumer vc, Matrix4f m, Death d, Vec3 cam, float partial, float time) {
        float age = d.age()[0] + partial, k = Mth.clamp(age / d.life(), 0, 1);
        Vec3 c = d.at().subtract(cam);
        Vec3 toCam = c.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : c.scale(-1).normalize();
        if (d.kind() == 6) {
            // the glow: alpha 0.39 to nothing, half size to full
            float r = 3.2f * (0.5f + 0.5f * k), a = 0.39f * (1 - k);
            FxRenderTypes.annulus(vc, m, c, toCam, 0, r, 32, 1.0f, 0.05f, 0.03f, a, 0);
            FxRenderTypes.annulus(vc, m, c, toCam, 0, r * 0.45f, 24, 1.0f, 0.25f, 0.15f, a * 0.8f, 0);
            // the dome: rings and ribs of a half-sphere round his feet, turning, gaps eating up from the top
            float dk = Mth.clamp(age / 20f, 0, 1);
            if (dk >= 1) return;
            Vec3 foot = c.subtract(0, 1.2, 0);
            float R = 2.4f + 0.9f * dk, spin = age * 0.87f / 20f, fade = 1 - dk;
            int segs = 28;
            for (int lat = 0; lat < 6; lat++) {
                double th = lat / 6.0 * Math.PI / 2;
                double rr = R * Math.cos(th), y = R * Math.sin(th);
                float dissolve = dk * 1.4f - (float) (1 - lat / 6.0) * 0.5f;  // the top goes first
                for (int s = 0; s < segs; s++) {
                    if (((s * 7 + lat * 13) % 17) / 17f < dissolve) continue;
                    double a0 = spin + s * Math.PI * 2 / segs, a1 = a0 + Math.PI * 2 / segs;
                    Vec3 p0 = foot.add(Math.cos(a0) * rr, y, Math.sin(a0) * rr), p1 = foot.add(Math.cos(a1) * rr, y, Math.sin(a1) * rr);
                    FxRenderTypes.ribbon(vc, m, p0, p1, 0.09f, 0.9f, 0.0f, 0.0f, 0.75f * fade, 0.75f * fade);
                    FxRenderTypes.ribbon(vc, m, p0, p1, 0.28f, 0.57f, 0.0f, 0.0f, 0.25f * fade, 0.25f * fade);
                }
            }
            for (int s = 0; s < 10; s++) {
                if (((s * 5) % 11) / 11f < dk * 1.2f) continue;
                double a0 = spin + s * Math.PI * 2 / 10;
                Vec3 prev = null;
                for (int lat = 0; lat <= 6; lat++) {
                    double th = lat / 6.0 * Math.PI / 2;
                    Vec3 p = foot.add(Math.cos(a0) * R * Math.cos(th), R * Math.sin(th), Math.sin(a0) * R * Math.cos(th));
                    if (prev != null) FxRenderTypes.ribbon(vc, m, prev, p, 0.07f, 0.9f, 0.0f, 0.0f, 0.6f * fade, 0.6f * fade);
                    prev = p;
                }
            }
            return;
        }
        // the flash: a line 13 by 1 (in his scale, five and a half blocks either side), growing from nothing; full until
        // two thirds of its life, then gone
        Vec3 right = toCam.cross(UP).lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : toCam.cross(UP).normalize();
        float lineA = k < 0.66f ? 1 : 1 - (k - 0.66f) / 0.34f;
        float half = 5.5f * k;
        FxRenderTypes.ribbon(vc, m, c.subtract(right.scale(half)), c.add(right.scale(half)), 0.42f, 1.0f, 0.05f, 0.03f, lineA, lineA);
        FxRenderTypes.ribbon(vc, m, c.subtract(right.scale(half * 0.8)), c.add(right.scale(half * 0.8)), 0.14f, 1.0f, 0.75f, 0.7f, lineA, lineA);
        // the dot: from a third of its size to full, fading fast
        float dotA = k < 0.12f ? 1 : Math.max(0, 1 - (k - 0.12f) / 0.88f);
        dotA *= dotA;
        float dr = 1.4f * (0.32f + 0.68f * k);
        FxRenderTypes.annulus(vc, m, c, toCam, 0, dr, 28, 1.0f, 0.05f, 0.03f, dotA, 0);
        FxRenderTypes.annulus(vc, m, c, toCam, 0, dr * 0.35f, 20, 1.0f, 0.6f, 0.5f, dotA, 0);
    }

    /** Where corridor circle i sits: the first well out from the mark, the last just in front of it. */
    static Vec3 corridor(Vec3 from, Vec3 to, int i) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        double back = Math.min(len * 0.85, 1.2 + (4 - i) * 1.1);
        return to.subtract(d.normalize().scale(back));
    }

    static float corridorR(int i) {
        return 0.8f + i * 0.08f;
    }

    static float ease(float k) {
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    /**
     * His circle, drawn in red light: an outer double ring with a band of runes between, a hexagram, an inner ring and a
     * ten-pointed star at its heart, over a faint dark-red disc.
     */
    static void circle(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 normal, float r, float spin, float alpha) {
        if (r <= 0.03f || alpha <= 0.01f) return;
        alpha = Math.min(alpha, 1);
        Vec3 n = normal.normalize();
        Vec3 t1 = Math.abs(n.y) < 0.99 ? n.cross(UP).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 t2 = n.cross(t1).normalize();
        float cr = 1.0f, cg = 0.12f, cb = 0.1f;
        float line = 0.022f * r + 0.012f;
        // the disc and the glow under the rings
        FxRenderTypes.annulus(vc, m, c, n, 0, r * 0.97f, 40, 0.5f, 0.02f, 0.02f, alpha * 0.18f, alpha * 0.06f);
        FxRenderTypes.annulus(vc, m, c, n, r * 0.9f, r * 1.08f, 48, cr, cg, cb, 0, 0);
        FxRenderTypes.annulus(vc, m, c, n, r * 0.94f, r * 1.0f, 48, cr, cg, cb, alpha, alpha);
        FxRenderTypes.annulus(vc, m, c, n, r * 1.0f, r * 1.07f, 48, cr, cg * 0.5f, cb * 0.5f, alpha * 0.4f, 0);
        FxRenderTypes.annulus(vc, m, c, n, r * 0.82f, r * 0.855f, 48, cr, cg, cb, alpha * 0.9f, alpha * 0.9f);
        // runes in the band: short strokes in little clusters, turning against the rings
        for (int i = 0; i < 30; i++) {
            if (i % 6 == 5) continue;
            double a0 = -spin * 1.4 + i * Math.PI * 2 / 30;
            double lean = (i * 7 % 5 - 2) * 0.05;
            Vec3 p0 = at(c, t1, t2, a0, r * 0.865);
            Vec3 p1 = at(c, t1, t2, a0 + lean, r * 0.925);
            FxRenderTypes.ribbon(vc, m, p0, p1, line, cr, cg, cb, alpha, alpha);
            if (i % 3 == 0) FxRenderTypes.ribbon(vc, m, at(c, t1, t2, a0 + 0.04, r * 0.9), at(c, t1, t2, a0 + 0.1, r * 0.9), line * 0.8f, cr, cg, cb, alpha, alpha);
        }
        // the hexagram
        for (int tri = 0; tri < 2; tri++)
            for (int i = 0; i < 3; i++) {
                double a0 = spin + Math.PI / 2 + tri * Math.PI / 3 + i * Math.PI * 2 / 3, a1 = a0 + Math.PI * 2 / 3;
                FxRenderTypes.ribbon(vc, m, at(c, t1, t2, a0, r * 0.81), at(c, t1, t2, a1, r * 0.81), line * 1.3f, cr, cg, cb, alpha, alpha);
            }
        // the inner ring and the star in it
        FxRenderTypes.annulus(vc, m, c, n, r * 0.36f, r * 0.39f, 32, cr, cg, cb, alpha, alpha);
        FxRenderTypes.annulus(vc, m, c, n, r * 0.25f, r * 0.27f, 28, cr, cg, cb, alpha * 0.8f, alpha * 0.8f);
        for (int i = 0; i < 10; i++) {
            double a0 = -spin * 2 + i * Math.PI * 2 / 10;
            FxRenderTypes.ribbon(vc, m, c, at(c, t1, t2, a0, r * 0.25), line * 0.8f, cr, cg, cb, alpha, alpha * 0.7f);
        }
    }

    static Vec3 at(Vec3 c, Vec3 t1, Vec3 t2, double a, double r) {
        return c.add(t1.scale(Math.cos(a) * r)).add(t2.scale(Math.sin(a) * r));
    }

    static void markRing(VertexConsumer vc, Matrix4f m, Entity e, Vec3 cam, float partial, float time) {
        Vec3 top = e.getPosition(partial).add(0, e.getBbHeight() + 0.75, 0).subtract(cam);
        float r = 0.55f + 0.05f * Mth.sin(time * 0.3f);
        FxRenderTypes.annulus(vc, m, top, UP, r - 0.08f, r, 32, 1.0f, 0.1f, 0.08f, 0.9f, 0.9f);
        FxRenderTypes.annulus(vc, m, top, UP, r * 0.35f, r * 0.42f, 20, 1.0f, 0.1f, 0.08f, 0.7f, 0.7f);
        float spin = time * 0.06f;
        for (int i = 0; i < 4; i++) {
            float a = spin + i * Mth.HALF_PI;
            Vec3 d = new Vec3(Mth.cos(a), 0, Mth.sin(a));
            FxRenderTypes.ribbon(vc, m, top.add(d.scale(r * 0.9)), top.add(d.scale(r * 1.45)), 0.08f, 1.0f, 0.12f, 0.08f, 0.9f, 0.4f);
        }
        Vec3 feet = e.getPosition(partial).add(0, e.getBbHeight() + 0.2, 0).subtract(cam);
        FxRenderTypes.ribbon(vc, m, top, feet, 0.04f, 1.0f, 0.1f, 0.08f, 0.5f, 0.0f);
    }
}
