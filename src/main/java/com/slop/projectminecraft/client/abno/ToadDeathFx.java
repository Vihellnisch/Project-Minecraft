package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.abno.toad.BlubberingToad;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * The Blubbering Toad's death burst, as Limbus plays it (8503_CryToad_Dead_Timeline, seen on limbus-archive.com): a splash of glowing
 * blue resin blobs and spikes bursting out of it, the blobs scattering and fading; then black ink, jagged, swallowing it, a small blue
 * light in the middle swelling into an orb; the ink clearing, the orb glowing out, blue ripples spreading on the floor round its egg
 * and a streak of light across its foot. Ticks from {@link BlubberingToad#FX_AT}; drawn in blocks about the toad's feet.
 */
final class ToadDeathFx {
    private static final float MID = 2.2f;      // the middle of its body, blocks over its feet
    private static final float FORWARD = 3.0f;  // the ink and the orb are drawn this far toward you (so its body's front can't poke through)

    private ToadDeathFx() {
    }

    static void render(BlubberingToad e, float d, float partial, PoseStack pose, MultiBufferSource buffers, Quaternionf cam) {
        float s = d - BlubberingToad.FX_AT;
        if (s < 0) return;
        // fetch each buffer just before drawing to it: asking for another ends the last one
        if (s < 14) splash(pose, buffers.getBuffer(RenderType.lightning()), cam, s);
        float ink = s - (BlubberingToad.INK_AT - BlubberingToad.FX_AT);
        // the orb goes in the ink's own batch, just in front of it
        if (ink >= 0 && ink < 20) ink(pose, buffers.getBuffer(RenderType.debugQuads()), cam, ink);
        if (ink >= 6 && ink < 26) {
            BlockPos ep = e.eggPos();
            double ex = Mth.lerp(partial, e.xo, e.getX()), ey = Mth.lerp(partial, e.yo, e.getY()), ez = Mth.lerp(partial, e.zo, e.getZ());
            ripples(pose, buffers.getBuffer(RenderType.lightning()), cam, ink - 6, (float) (ep.getX() + 0.5 - ex), (float) (ep.getY() - ey) + 0.06f, (float) (ep.getZ() + 0.5 - ez));
        }
    }

    /** Faces you at (0, y, 0) of the toad, {@code toward} blocks nearer you along the line to the camera. */
    static void face(PoseStack pose, Quaternionf cam, float y, float toward) {
        org.joml.Vector3f at = new org.joml.Vector3f(pose.last().pose().transformPosition(0, y, 0, new org.joml.Vector3f()));
        // the pose is in camera-relative world units here (the entity's render offset), so the camera sits at the origin
        float len = at.length();
        pose.translate(0, y, 0);
        if (len > 1e-3f) {
            float k = Math.min(toward, len - 1.5f) / len;
            if (k > 0) pose.translate(-at.x * k, -at.y * k, -at.z * k);
        }
        pose.mulPose(cam);
    }

    static float rnd(int i, int k) {
        int h = i * 73856093 ^ k * 19349663;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
    }

    /** The resin splash: glowing blobs flying out of its body and falling, spikes shooting out, a glare in the middle. */
    private static void splash(PoseStack pose, VertexConsumer vc, Quaternionf cam, float s) {
        Matrix4f m = pose.last().pose();
        float f = Mth.clamp(s / 10f, 0, 1), out = 1 - (1 - f) * (1 - f) * (1 - f);
        float fade = 1 - Mth.clamp((s - 5f) / 9f, 0, 1);
        for (int i = 0; i < 44; i++) {
            float dx = rnd(i, 1) * 2 - 1, dy = rnd(i, 2) * 0.9f - 0.15f, dz = rnd(i, 3) * 2 - 1;
            float len = Mth.sqrt(dx * dx + dy * dy + dz * dz) + 1e-4f;
            float dist = (0.8f + 3.6f * rnd(i, 4)) * out;
            float x = dx / len * dist, y = MID + dy / len * dist - 2.8f * Math.max(0, f - 0.35f) * Math.max(0, f - 0.35f) * 4, z = dz / len * dist;
            float size = (0.28f + 0.55f * rnd(i, 5)) * Mth.clamp(s / 1.5f, 0, 1) * (0.5f + 0.5f * fade);
            cube(m, vc, x, Math.max(0.1f, y), z, size * 1.7f, 0.15f, 0.35f, 1f, 0.45f * fade);
            cube(m, vc, x, Math.max(0.1f, y), z, size, 0.6f, 0.88f, 1f, 0.9f * fade);
        }
        pose.pushPose();
        face(pose, cam, MID, FORWARD);
        Matrix4f b = pose.last().pose();
        float spike = 1 - Mth.clamp(s / 8f, 0, 1);
        for (int i = 0; i < 16; i++) {
            float a = i / 16f * Mth.TWO_PI + rnd(i, 7) * 0.3f, l = (2.2f + 2.6f * rnd(i, 8)) * out, w = 0.32f;
            float c = Mth.cos(a), sn = Mth.sin(a);
            tri(b, vc, -sn * w, c * w, sn * w, -c * w, c * l, sn * l, 0.25f, 0.55f, 1f, 0.8f * spike);
        }
        float glare = 1 - Mth.clamp(s / 5f, 0, 1);
        if (glare > 0) disc(b, vc, 0, 3.2f * (0.6f + 0.4f * out), 0.7f, 0.9f, 1f, 0.8f * glare, 0.15f, 0.35f, 1f, 0);
        pose.popPose();
    }

    /** The black ink: a jagged burst and a dark heart, swelling over it in a moment, clearing slower. */
    private static void ink(PoseStack pose, VertexConsumer vc, Quaternionf cam, float s) {
        if (s >= 16) {
            pose.pushPose();
            face(pose, cam, MID + 0.6f, FORWARD + 0.3f);
            orb(pose.last().pose(), vc, s);
            pose.popPose();
            return;
        }
        float g = Mth.clamp(s / 2.5f, 0, 1), fade = 1 - Mth.clamp((s - 10f) / 6f, 0, 1);
        g = 1 - (1 - g) * (1 - g);
        pose.pushPose();
        face(pose, cam, MID + 0.6f, FORWARD);
        Matrix4f m = pose.last().pose();
        float a = 0.94f * fade, k = 0.01f;
        for (int i = 0; i < 22; i++) {
            float an = i / 22f * Mth.TWO_PI + rnd(i, 11) * 0.25f + s * 0.01f, l = (4.0f + 4.5f * rnd(i, 12)) * g, w = 1.1f * g;
            float c = Mth.cos(an), sn = Mth.sin(an);
            if (sn < 0) l *= 1 + sn * 0.55f;
            quadTri(m, vc, -sn * w, c * w, sn * w, -c * w, c * l, sn * l, k, k, k * 3, a);
        }
        disc(m, vc, 0, 3.0f * g, k, k, k * 3, a, k, k, k * 3, a * 0.85f);
        pose.popPose();
        pose.pushPose();
        face(pose, cam, MID + 0.6f, FORWARD + 0.3f);   // a little nearer: its batch sorts back to front, so it lands over the ink
        orb(pose.last().pose(), vc, s);
        pose.popPose();
    }

    /** The light in the ink: a pinprick swelling into a blue orb, haloed, glowing out as the ink clears. */
    private static void orb(Matrix4f m, VertexConsumer vc, float s) {
        float r = 0.06f + 0.6f * Mth.clamp((s - 1) / 7f, 0, 1), fade = 1 - Mth.clamp((s - 13f) / 7f, 0, 1);
        float[] rr = {5f, 2.8f, 1.7f, 1f}, aa = {0.18f, 0.35f, 0.6f, 1f};
        for (int i = 0; i < rr.length; i++) {
            float t = i / (rr.length - 1f);
            disc(m, vc, 0, r * rr[i] * (1 + 0.4f * (1 - fade)), Mth.lerp(t, 0.2f, 0.85f), Mth.lerp(t, 0.45f, 0.95f), 1f, aa[i] * fade,
                    0.15f, 0.35f, 1f, 0);
        }
    }

    /** Blue rings spreading on the floor round its egg, and a streak of light across its foot. */
    private static void ripples(PoseStack pose, VertexConsumer vc, Quaternionf cam, float s, float x, float y, float z) {
        Matrix4f m = pose.last().pose();
        for (int k = 0; k < 3; k++) {
            float t = s - k * 3.5f;
            if (t < 0 || t > 14) continue;
            float r = 0.5f + t * 0.32f, a = 0.7f * (1 - t / 14f);
            ring(m, vc, x, y + k * 0.004f, z, r, 0.12f + 0.04f * t / 14f, 0.3f, 0.6f, 1f, a);
        }
        float st = 1 - Mth.clamp(Math.abs(s - 4f) / 6f, 0, 1);
        if (st > 0) {
            pose.pushPose();
            pose.translate(x, y + 0.35f, z);
            pose.mulPose(cam);
            Matrix4f b = pose.last().pose();
            float w = 2.6f * (0.5f + 0.5f * st);
            quad(b, vc, -w, -0.05f, w, -0.05f, w, 0.05f, -w, 0.05f, 0.75f, 0.92f, 1f, st, true);
            quad(b, vc, -w * 0.6f, -0.14f, w * 0.6f, -0.14f, w * 0.6f, 0.14f, -w * 0.6f, 0.14f, 0.2f, 0.45f, 1f, st * 0.4f, true);
            pose.popPose();
        }
    }

    // ---------------------------------------------------------------- shapes (both faces, so they show from anywhere)

    static void v(Matrix4f m, VertexConsumer vc, float x, float y, float z, float r, float g, float b, float a) {
        vc.addVertex(m, x, y, z).setColor(r, g, b, a);
    }

    static void quad(Matrix4f m, VertexConsumer vc, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
                             float r, float g, float b, float a, boolean both) {
        v(m, vc, x0, y0, 0, r, g, b, a);
        v(m, vc, x1, y1, 0, r, g, b, a);
        v(m, vc, x2, y2, 0, r, g, b, a);
        v(m, vc, x3, y3, 0, r, g, b, a);
        if (!both) return;
        v(m, vc, x3, y3, 0, r, g, b, a);
        v(m, vc, x2, y2, 0, r, g, b, a);
        v(m, vc, x1, y1, 0, r, g, b, a);
        v(m, vc, x0, y0, 0, r, g, b, a);
    }

    /** A spike: its base (two points) bright, its tip fading out. */
    static void tri(Matrix4f m, VertexConsumer vc, float ax, float ay, float bx, float by, float tx, float ty, float r, float g, float b, float a) {
        for (int side = 0; side < 2; side++) {
            v(m, vc, side == 0 ? ax : bx, side == 0 ? ay : by, 0, r, g, b, a);
            v(m, vc, side == 0 ? bx : ax, side == 0 ? by : ay, 0, r, g, b, a);
            v(m, vc, tx, ty, 0, r, g, b, 0);
            v(m, vc, tx, ty, 0, r, g, b, 0);
        }
    }

    /** A solid spike (the ink's: its tip as dark as its base). */
    static void quadTri(Matrix4f m, VertexConsumer vc, float ax, float ay, float bx, float by, float tx, float ty, float r, float g, float b, float a) {
        v(m, vc, ax, ay, 0, r, g, b, a);
        v(m, vc, bx, by, 0, r, g, b, a);
        v(m, vc, tx, ty, 0, r, g, b, a);
        v(m, vc, tx, ty, 0, r, g, b, a);
    }

    /** A disc facing you: its centre one colour, its rim another (a soft glow when the rim's alpha is 0). */
    static void disc(Matrix4f m, VertexConsumer vc, float z, float rad, float r0, float g0, float b0, float a0, float r1, float g1, float b1, float a1) {
        int n = 20;
        for (int i = 0; i < n; i++) {
            float p = i / (float) n * Mth.TWO_PI, q = (i + 1) / (float) n * Mth.TWO_PI;
            v(m, vc, 0, 0, z, r0, g0, b0, a0);
            v(m, vc, Mth.cos(p) * rad, Mth.sin(p) * rad, z, r1, g1, b1, a1);
            v(m, vc, Mth.cos(q) * rad, Mth.sin(q) * rad, z, r1, g1, b1, a1);
            v(m, vc, 0, 0, z, r0, g0, b0, a0);
            v(m, vc, 0, 0, z, r0, g0, b0, a0);
            v(m, vc, Mth.cos(q) * rad, Mth.sin(q) * rad, z, r1, g1, b1, a1);
            v(m, vc, Mth.cos(p) * rad, Mth.sin(p) * rad, z, r1, g1, b1, a1);
            v(m, vc, 0, 0, z, r0, g0, b0, a0);
        }
    }

    /** A flat ring on the floor, soft on both edges. */
    static void ring(Matrix4f m, VertexConsumer vc, float x, float y, float z, float rad, float w, float r, float g, float b, float a) {
        int n = 40;
        for (int i = 0; i < n; i++) {
            float p = i / (float) n * Mth.TWO_PI, q = (i + 1) / (float) n * Mth.TWO_PI;
            float cp = Mth.cos(p), sp = Mth.sin(p), cq = Mth.cos(q), sq = Mth.sin(q);
            float[][] bands = {{rad - w, 0, rad, a}, {rad, a, rad + w, 0}};
            for (float[] bd : bands) {
                for (int side = 0; side < 2; side++) {
                    float r0 = side == 0 ? bd[0] : bd[2], a0 = side == 0 ? bd[1] : bd[3], r1 = side == 0 ? bd[2] : bd[0], a1 = side == 0 ? bd[3] : bd[1];
                    v(m, vc, x + cp * r0, y, z + sp * r0, r, g, b, a0);
                    v(m, vc, x + cp * r1, y, z + sp * r1, r, g, b, a1);
                    v(m, vc, x + cq * r1, y, z + sq * r1, r, g, b, a1);
                    v(m, vc, x + cq * r0, y, z + sq * r0, r, g, b, a0);
                }
            }
        }
    }

    /** A glowing cube (a resin blob). */
    static void cube(Matrix4f m, VertexConsumer vc, float x, float y, float z, float h, float r, float g, float b, float a) {
        if (a <= 0.003f || h <= 0) return;
        float[][] c = new float[8][];
        for (int i = 0; i < 8; i++) c[i] = new float[]{x + ((i & 1) == 0 ? -h : h), y + ((i & 2) == 0 ? -h : h), z + ((i & 4) == 0 ? -h : h)};
        int[][] f = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        for (int[] q : f)
            for (int side = 0; side < 2; side++)
                for (int k = 0; k < 4; k++) {
                    float[] p = c[q[side == 0 ? k : 3 - k]];
                    v(m, vc, p[0], p[1], p[2], r, g, b, a);
                }
    }
}
