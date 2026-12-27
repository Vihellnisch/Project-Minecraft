package com.slop.projectminecraft.client.pinky;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.client.render.FxRenderTypes;
import com.slop.projectminecraft.identity.PinkyKit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * What the Lord of Hongyuan's guandao leaves in the air (PinkyKit.fxAt): broad crescents, bright red with black in them (the
 * Adepts' in their own colours), swept out in the blade's own plane; red pillars where it's planted; orange rings where it hits the floor.
 */
public final class LordFx {
    private LordFx() {}

    private static final int REVEAL = 3, LIFE = 10, SEGS = 28;

    /** By style: a crescent's own colour, its bright edge's, and the red of its light. (Wu's steel, You's fire, Si's purple.) */
    private static final float[][] TINT = {{0.86f, 0.03f, 0.05f, 1, 0.38f, 0.3f, 1}, {0.95f, 0.66f, 0.08f, 1, 0.92f, 0.45f, 1}, {}, {},
            {0.72f, 0.76f, 0.8f, 1, 1, 1, 0.75f}, {0.95f, 0.3f, 0.04f, 1, 0.82f, 0.4f, 1}, {0.5f, 0.1f, 0.85f, 0.88f, 0.6f, 1, 0.55f}};

    private static final class Fx {
        Vec3 at, fwd, side;
        int style, age;
        float sweep, radius;
        boolean back;
    }

    private static final List<Fx> ALL = new ArrayList<>();

    public static void add(Vec3 at, Vec3 dir, int data) {
        Fx f = new Fx();
        f.at = at;
        f.style = data & 15;
        int roll = (data >> 4 & 511) - 180;
        f.sweep = (data >> 13 & 511) * Mth.DEG_TO_RAD;
        f.radius = (data >> 22 & 127) / 10f;
        Vec3 d = dir.multiply(1, 0, 1);
        f.fwd = d.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : d.normalize();
        Vec3 right = new Vec3(-f.fwd.z, 0, f.fwd.x);
        double r = Math.toRadians(roll);
        f.side = right.scale(Math.cos(r)).add(0, Math.sin(r), 0);
        f.back = roll < 0;
        ALL.add(f);
    }

    public static void tick() {
        ALL.removeIf(f -> ++f.age >= LIFE);
    }

    public static void clear() {
        ALL.clear();
    }

    public static void render(RenderLevelStageEvent event) {
        if (ALL.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        Matrix4f m = new Matrix4f();
        VertexConsumer vc = buffers.getBuffer(FxRenderTypes.SHADE);
        for (Fx f : ALL) {
            Vec3 c = f.at.subtract(cam);
            if (f.style != PinkyKit.FX_PILLAR && f.style != PinkyKit.FX_RING) crescent(vc, m, f, c, partial, true);
            else if (f.style == PinkyKit.FX_PILLAR && !inside(f, c)) pillar(vc, m, f, c, partial, 1);
        }
        buffers.endBatch(FxRenderTypes.SHADE);
        vc = buffers.getBuffer(FxRenderTypes.GLOW);
        for (Fx f : ALL) {
            Vec3 c = f.at.subtract(cam);
            if (f.style == PinkyKit.FX_PILLAR) {
                if (!inside(f, c)) pillar(vc, m, f, c, partial, 0.35f);
            }
            else if (f.style == PinkyKit.FX_RING) ring(vc, m, f, c, partial);
            else crescent(vc, m, f, c, partial, false);
        }
        buffers.endBatch(FxRenderTypes.GLOW);
    }

    /** (Your own pillar, from inside it: nothing but red over the whole view.) */
    static boolean inside(Fx f, Vec3 c) {
        return c.x * c.x + c.z * c.z < 1.2;
    }

    static float fade(Fx f, float partial) {
        float t = (f.age + partial - REVEAL) / (LIFE - REVEAL);
        return t <= 0 ? 1 : Math.max(0, 1 - t) * Math.max(0, 1 - t);
    }

    /**
     * A crescent from one end of its sweep to the other, out over the first ticks; thickest in the middle. {@code body}: the colour
     * itself, laid over what's behind (added light would only bleach on a bright sky): deep red, its inner side torn with black; else
     * the light on its edge.
     */
    static void crescent(VertexConsumer vc, Matrix4f m, Fx f, Vec3 c, float partial, boolean body) {
        float open = Mth.clamp((f.age + partial + 0.6f) / REVEAL, 0, 1), fade = fade(f, partial), thick = 0.42f * f.radius;
        float[] tint = TINT[Math.min(f.style, TINT.length - 1)];
        float r = tint[0], g = tint[1], b = tint[2];
        for (int i = 0; i < SEGS; i++) {
            float u0 = i / (float) SEGS, u1 = (i + 1) / (float) SEGS;
            float w0 = thick * (float) Math.pow(Math.sin(u0 * Math.PI), 0.75), w1 = thick * (float) Math.pow(Math.sin(u1 * Math.PI), 0.75);
            Vec3 d0 = dir(f, u0 * open), d1 = dir(f, u1 * open);
            if (body) {
                // the black: tongues reaching in unevenly, each piece its own length
                float t0 = 0.6f + 0.55f * tongue(i), t1 = 0.6f + 0.55f * tongue(i + 1);
                band(vc, m, c, d0, d1, f.radius - w0 * t0, f.radius - w1 * t1, f.radius - w0 * 0.3f, f.radius - w1 * 0.3f, 0.06f, 0.01f, 0.02f, 0, 0.85f * fade);
                band(vc, m, c, d0, d1, f.radius - w0 * 0.62f, f.radius - w1 * 0.62f, f.radius - w0 * 0.2f, f.radius - w1 * 0.2f, r * 0.75f, g * 0.75f, b, 0, 0.95f * fade);
                band(vc, m, c, d0, d1, f.radius - w0 * 0.2f, f.radius - w1 * 0.2f, f.radius, f.radius, r, g, b, 0.95f * fade, fade);
                band(vc, m, c, d0, d1, f.radius, f.radius, f.radius + w0 * 0.12f, f.radius + w1 * 0.12f, r, g, b, 0.7f * fade, 0);
                band(vc, m, c, d0, d1, f.radius - w0 * 0.07f, f.radius - w1 * 0.07f, f.radius, f.radius, tint[3], tint[4], tint[5], 0, 0.9f * fade);
                continue;
            }
            band(vc, m, c, d0, d1, f.radius - w0 * 0.3f, f.radius - w1 * 0.3f, f.radius, f.radius, tint[6], g, b, 0, 0.35f * fade);
            band(vc, m, c, d0, d1, f.radius, f.radius, f.radius + w0 * 0.25f, f.radius + w1 * 0.25f, tint[6], g, b, 0.3f * fade, 0);
        }
    }

    static float tongue(int i) {
        float x = Mth.sin(i * 12.9898f) * 43758.547f;
        return x - Mth.floor(x);
    }

    static Vec3 dir(Fx f, float u) {
        double a = f.sweep * (f.back ? u - 0.5 : 0.5 - u);
        return f.fwd.scale(Math.cos(a)).add(f.side.scale(Math.sin(a)));
    }

    /** One piece of a band about {@code c}: from radii in0/in1 (alpha {@code ai}) out to out0/out1 (alpha {@code ao}). */
    static void band(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 d0, Vec3 d1, float in0, float in1, float out0, float out1, float r, float g, float b, float ai,
                     float ao) {
        v(vc, m, c.add(d0.scale(in0)), r, g, b, ai);
        v(vc, m, c.add(d0.scale(out0)), r, g, b, ao);
        v(vc, m, c.add(d1.scale(out1)), r, g, b, ao);
        v(vc, m, c.add(d1.scale(in1)), r, g, b, ai);
    }

    static void v(VertexConsumer vc, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, Mth.clamp(a, 0, 1));
    }

    static void pillar(VertexConsumer vc, Matrix4f m, Fx f, Vec3 c, float partial, float k) {
        float up = smooth((f.age + partial) / REVEAL), fade = fade(f, partial), h = f.radius * 1.5f * up;
        Vec3 top = c.add(0, h, 0);
        FxRenderTypes.tube(vc, m, c, top, 0.85f, 0.6f, 14, 0.86f, 0.02f, 0.05f, 0.7f * k * fade, 0);
        FxRenderTypes.tube(vc, m, c, top, 0.45f, 0.25f, 10, 1f, 0.14f, 0.1f, 0.85f * k * fade, 0);
    }

    static float smooth(float x) {
        float t = Mth.clamp(x, 0, 1);
        return t * t * (3 - 2 * t);
    }

    static void ring(VertexConsumer vc, Matrix4f m, Fx f, Vec3 c, float partial) {
        float t = (f.age + partial) / LIFE, r = f.radius * (1 - (1 - t) * (1 - t)), w = 0.3f * f.radius * (1 - t), fade = (1 - t);
        for (int i = 0; i < SEGS; i++) {
            double a0 = i * Math.PI * 2 / SEGS, a1 = (i + 1) * Math.PI * 2 / SEGS;
            Vec3 d0 = new Vec3(Math.cos(a0), 0, Math.sin(a0)), d1 = new Vec3(Math.cos(a1), 0, Math.sin(a1));
            band(vc, m, c, d0, d1, Math.max(0, r - w), Math.max(0, r - w), r, r, 1f, 0.42f, 0.1f, 0, 0.9f * fade);
            band(vc, m, c, d0, d1, r, r, r + w * 0.3f, r + w * 0.3f, 1f, 0.3f, 0.08f, 0.6f * fade, 0);
        }
    }
}
