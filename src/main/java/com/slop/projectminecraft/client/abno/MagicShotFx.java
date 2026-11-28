package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.client.arsenal.EgoClient;
import com.slop.projectminecraft.client.juice.Shockwaves;
import com.slop.projectminecraft.client.render.FxRenderTypes;
import com.slop.projectminecraft.client.render.RingFx;
import com.slop.projectminecraft.network.MagicShotPayload;
import com.slop.projectminecraft.registry.ModParticles;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Der Freischütz's shot, as Lobotomy Corporation shows it: a magic circle opens at the start of its line, then smaller ones one
 * after another along it; the bullet bursts through them and flies the line, a streak of blue-white light leaving a trail of
 * dark flame, and a last circle flares where it leaves. The server sends the line; damage is the server's.
 */
public final class MagicShotFx {
    private MagicShotFx() {}

    static final class Shot {
        final Vec3 a, b, dir;
        final double len;
        final int warm, fly, circles;
        final float scale;
        int age;
        double trailDone;

        Shot(MagicShotPayload p) {
            a = p.a();
            b = p.b();
            Vec3 d = b.subtract(a);
            len = d.length();
            dir = d.normalize();
            warm = p.warm();
            fly = Math.max(1, p.fly());
            circles = p.circles();
            scale = p.scale();
        }

        /** Where circle i sits: the first (the portal) at the start, the rest 1.8 apart ahead of it. */
        Vec3 circle(int i) {
            return a.add(dir.scale(i * 1.8 * scale));
        }

        int circleBorn(int i) {
            return Math.max(0, warm - 18) + i * 4;
        }

        float head(float partial) {
            return Mth.clamp((age + partial - warm) / fly, 0, 1);
        }
    }

    /** Nothing of a shot is drawn this close to the camera (a line through your head filled the view). */
    static final double BUBBLE = 1.4;

    private static final List<Shot> SHOTS = new ArrayList<>();

    /** A ribbon from a to b (camera-relative), with the stretch that passes through the camera bubble left out. */
    static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, float width, float r, float g, float bl, float alphaA, float alphaB) {
        Vec3 d = b.subtract(a);
        double ll = d.lengthSqr();
        if (ll < 1e-8) return;
        double t = Mth.clamp(-a.dot(d) / ll, 0, 1);
        if (a.add(d.scale(t)).lengthSqr() >= BUBBLE * BUBBLE) {
            com.slop.projectminecraft.client.render.FxRenderTypes.ribbon(vc, m, a, b, width, r, g, bl, alphaA, alphaB);
            return;
        }
        double gap = BUBBLE / Math.sqrt(ll);
        double t0 = t - gap, t1 = t + gap;
        if (t0 > 0) com.slop.projectminecraft.client.render.FxRenderTypes.ribbon(vc, m, a, a.add(d.scale(t0)), width, r, g, bl, alphaA, Mth.lerp((float) t0, alphaA, alphaB));
        if (t1 < 1) com.slop.projectminecraft.client.render.FxRenderTypes.ribbon(vc, m, a.add(d.scale(t1)), b, width, r, g, bl, Mth.lerp((float) t1, alphaA, alphaB), alphaB);
    }
    private static final RandomSource R = RandomSource.create();

    public static void add(MagicShotPayload p) {
        SHOTS.add(new Shot(p));
    }

    public static void clear() {
        SHOTS.clear();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            SHOTS.clear();
            return;
        }
        for (Shot s : SHOTS) {
            s.age++;
            for (int i = 0; i < s.circles; i++)
                if (s.age == s.circleBorn(i) + 1) {
                    Vec3 c = s.circle(i);
                    if (s.scale >= 0.8f) mc.getSoundManager().play(new SimpleSoundInstance(ModSounds.MAGIC_CIRCLE.get(), SoundSource.HOSTILE, 1.4f, 0.75f + i * 0.12f, R, c.x, c.y, c.z));
                }
            if (s.age == s.warm) {
                RingFx.flash(s.a, 2.6f * s.scale, 7, 0.4f, 0.6f, 1.0f, 1.0f);
                if (s.scale >= 0.8f) Shockwaves.add(s.a, 8, 500, 1.6f);
            }
            if (s.age == s.warm + s.fly) RingFx.flash(s.b, 2.2f, 8, 0.3f, 0.5f, 1.0f, 0.9f);
            // the dark flame left along the bullet's way
            if (s.age >= s.warm) {
                double to = s.head(0) * s.len;
                Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
                for (double d = s.trailDone; d < to; d += 0.22) {
                    Vec3 p = s.a.add(s.dir.scale(d));
                    // a line through your head would fill the whole view with flame (the "grey screen")
                    if (p.distanceToSqr(eye) < BUBBLE * BUBBLE) continue;
                    for (int k = 0; k < 2; k++)
                        level.addParticle(ModParticles.DARK_FLAME.get(), p.x + R.nextGaussian() * 0.12, p.y + R.nextGaussian() * 0.12, p.z + R.nextGaussian() * 0.12,
                                R.nextGaussian() * 0.012, 0.012 + R.nextDouble() * 0.025, R.nextGaussian() * 0.012);
                }
                s.trailDone = Math.max(s.trailDone, to);
            }
        }
        SHOTS.removeIf(s -> s.age > s.warm + s.fly + 30);
    }

    public static void render(RenderLevelStageEvent event) {
        if (SHOTS.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(FxRenderTypes.GLOW);
        Matrix4f m = new Matrix4f();
        for (Shot s : SHOTS) {
            float t = s.age + partial;
            float after = Mth.clamp((t - s.warm - s.fly) / 20f, 0, 1);
            float fade = 1 - after;
            // the circles: each swells in, spins (alternate ways), and flares bigger as the bullet passes
            for (int i = 0; i < s.circles; i++) {
                float k = Mth.clamp((t - s.circleBorn(i)) / 5f, 0, 1);
                if (k <= 0) continue;
                float at = (float) (i * 1.8 / s.len);
                float passed = s.head(partial) > at ? Mth.clamp((float) ((s.head(partial) - at) * s.len / 3), 0, 1) : 0;
                float r = (i == 0 ? 1.9f : 1.5f - i * 0.12f) * k * (1 + 0.35f * passed) * s.scale;
                EgoClient.magicCircle(vc, m, s.circle(i).subtract(cam), s.dir, r, t * 0.09f * (i % 2 == 0 ? 1 : -1), fade * (1 - 0.4f * passed));
            }
            // the exit circle where it leaves
            if (t > s.warm + s.fly - 3)
                EgoClient.magicCircle(vc, m, s.b.subtract(cam), s.dir, 1.6f * s.scale * Mth.clamp((t - s.warm - s.fly + 3) / 4f, 0, 1), -t * 0.1f, fade);
            // the bullet: a bright head and its streak behind it
            if (t >= s.warm && t <= s.warm + s.fly + 1) {
                Vec3 head = s.a.add(s.dir.scale(s.head(partial) * s.len)).subtract(cam);
                Vec3 tail = head.subtract(s.dir.scale(Math.min(4.0, s.head(partial) * s.len)));
                ribbon(vc, m, tail, head, 0.55f * s.scale, 0.2f, 0.35f, 0.9f, 0.0f, 0.9f);
                ribbon(vc, m, tail, head, 0.18f * s.scale, 0.85f, 0.95f, 1.0f, 0.0f, 1.0f);
                if (head.lengthSqr() > BUBBLE * BUBBLE) FxRenderTypes.annulus(vc, m, head, head.lengthSqr() < 1e-4 ? s.dir : head, 0, 0.35f * s.scale, 16, 0.9f, 0.95f, 1.0f, 1.0f, 0.0f);
            }
            // a lingering line of light along its way, fading
            if (t > s.warm + s.fly) {
                float a = 0.5f * fade * fade;
                ribbon(vc, m, s.a.subtract(cam), s.b.subtract(cam), 0.12f, 0.35f, 0.55f, 1.0f, a, a);
            }
        }
        buffers.endBatch(FxRenderTypes.GLOW);
    }
}
