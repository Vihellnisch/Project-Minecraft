package com.slop.projectminecraft.client.index;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.client.render.FxRenderTypes;
import com.slop.projectminecraft.index.LoomBuild;
import com.slop.projectminecraft.index.LoomWorks;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The great loom and all that turns with it: a tree of threads up to its beam, fifty-seven wheels round its foot, each feeding it one; the
 * gold pendulum writing before it; what you've done, on tags hung from it; the numbers on the pipes. When Yan comes apart the gold goes
 * out of it, and bands of writing go round the hall.
 */
public class LoomRenderer extends EntityRenderer<LoomWorks> {
    private static final int WHEELS = 19, STRANDS = 44, UP = 12;
    private static final float[] RINGS = {6.0f, 8.6f, 11.2f};
    private static final ResourceLocation WHEEL = FigureRenderer.tex("loom_wheel_parts"), STAND = FigureRenderer.tex("loom_stand_parts"), PEND = FigureRenderer.tex("loom_pendulum_parts"),
            PRESS = FigureRenderer.tex("loom_press_parts");
    private final ModelPart wheel, stand, pend, press, link;
    private final Font font;

    public LoomRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        wheel = YanFx.bake("loom_wheel", "wheel");
        stand = YanFx.bake("loom_stand", "stand");
        pend = YanFx.bake("loom_pendulum", "pend");
        press = YanFx.bake("loom_press", "table");
        link = YanFx.bake("yan_link", "link");
        font = ctx.getFont();
    }

    private static float n(int i, int salt) {
        float f = Mth.sin(i * 12.9898f + salt * 78.233f) * 43758.547f;
        return f - Mth.floor(f);
    }

    /** Strand {@code i} of the trunk, {@code u} of the way up: twisted close, then out along its branch to the beam. */
    private static Vec3 strand(int i, float u, float age) {
        float a = i * Mth.TWO_PI / STRANDS + u * 2.6f, foot = 0.5f + 0.9f * n(i, 1), w = 0.5f + 0.5f * Mth.sin(u * 7 + n(i, 2) * 6);
        float open = u < 0.45f ? 0 : (u - 0.45f) / 0.55f;
        open *= open;
        double toX = (n(i, 3) * 2 - 1) * 7.2, toZ = (n(i, 4) * 2 - 1) * (i % 3 == 0 ? 6.5 : 1.2), sway = Mth.sin(age * 0.03f + i) * 0.06 * u;
        double r = foot * (1.25 - 0.75 * Math.min(1, u * 2.2)) * (0.75 + 0.25 * w);
        return new Vec3(Math.cos(a) * r * (1 - open) + toX * open + sway, 0.9 + u * 15.4 + (i % 3 == 0 ? -1.6 * open : 0), Math.sin(a) * r * (1 - open) + toZ * open);
    }

    @Override
    public void render(LoomWorks e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = e.tickCount + partial, blue = Mth.lerp(partial, e.blueWas, e.blue);
        int warm = LightTexture.pack(13, 0);
        Vec3 at = e.getPosition(partial).subtract(entityRenderDispatcher.camera.getPosition());
        Matrix4f m = new Matrix4f();
        float r = Mth.lerp(blue, 1, 0.2f), g = Mth.lerp(blue, 0.74f, 0.55f), b = Mth.lerp(blue, 0.26f, 1), fast = 1 + blue * 2.5f;
        // the wheels
        for (int k = 0; k < 3; k++) for (int i = 0; i < WHEELS; i++) {
            float a = (i + k * 0.37f) / WHEELS * Mth.TWO_PI, spin = 2.2f + n(i, k + 9) * 3;
            pose.pushPose();
            pose.translate(Mth.cos(a) * RINGS[k], 0, Mth.sin(a) * RINGS[k]);
            pose.mulPose(Axis.YP.rotation(-a + Mth.HALF_PI));
            pose.scale(-1.15f, -1.15f, 1.15f);
            stand.resetPose();
            stand.setPos(0, 0, 0);
            stand.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(STAND)), warm, OverlayTexture.NO_OVERLAY, -1);
            pose.translate(0, -13.2f / 16, 0);
            wheel.resetPose();
            wheel.setPos(0, 0, 0);
            wheel.zRot = age * spin * 0.02f * fast + i;
            wheel.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(WHEEL)), warm, OverlayTexture.NO_OVERLAY, -1);
            pose.popPose();
        }
        for (int s = -1; s <= 1; s += 2) {
            pose.pushPose();
            pose.translate(s * 15.5, 0, 9.5);
            pose.mulPose(Axis.YP.rotationDegrees(s * -35));
            pose.scale(-1.4f, -1.4f, 1.4f);
            press.resetPose();
            press.setPos(0, 0, 0);
            press.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PRESS)), warm, OverlayTexture.NO_OVERLAY, -1);
            pose.popPose();
        }
        // the pendulum, from the beam
        float swing = Mth.sin(age * 0.045f * fast) * 0.42f, big = 2.6f, rope = 6.5f;
        Vec3 top = new Vec3(0, 16.6, 3.0), down = new Vec3(Mth.sin(swing), -Mth.cos(swing), 0), hang = top.add(down.scale(rope));
        Vec3 last = top;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(FigureRenderer.LINK));
        for (int i = 1; i <= 22; i++) {
            Vec3 next = top.add(down.scale(rope * i / 22));
            FigureRenderer.lay(link, last, next, i % 2 * 90, 1.7f, pose, vc, LightTexture.FULL_BRIGHT);
            last = next;
        }
        pose.pushPose();
        pose.translate(hang.x, hang.y, hang.z);
        pose.mulPose(Axis.ZP.rotation(swing));
        pose.mulPose(Axis.YP.rotation(age * 0.02f));
        pose.scale(-big, -big, big);
        pend.resetPose();
        pend.setPos(0, 1.9f, 0);
        pend.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PEND)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
        words(e, age, blue, pose, buffers);
        // the threads (in the camera's own terms: what they're drawn with turns to face it)
        VertexConsumer glow = buffers.getBuffer(FxRenderTypes.GLOW);
        for (int i = 0; i < STRANDS; i++) {
            Vec3 was = strand(i, 0, age).add(at);
            for (int j = 1; j <= UP; j++) {
                float u = j / (float) UP;
                Vec3 now = strand(i, u, age).add(at);
                float run = (float) Math.pow(0.5 + 0.5 * Mth.sin(u * 9 + age * 0.16f * fast + i * 1.7f), 4), al = 0.28f + 0.5f * run, wide = i % 4 == 0 ? 0.13f : 0.07f;
                FxRenderTypes.ribbon(glow, m, was, now, wide * 3.2f, r, g, b, al * 0.28f, al * 0.28f);
                FxRenderTypes.ribbon(glow, m, was, now, wide, Mth.lerp(0.4f, r, 1), Mth.lerp(0.4f, g, 1), Mth.lerp(0.4f, b, 1), al, al);
                was = now;
            }
        }
        for (int k = 0; k < 3; k++) for (int i = 0; i < WHEELS; i++) {
            float a = (i + k * 0.37f) / WHEELS * Mth.TWO_PI;
            Vec3 from = new Vec3(Math.cos(a) * RINGS[k], 1.75, Math.sin(a) * RINGS[k]).add(at), to = new Vec3(Math.cos(a) * 0.9, 3.2 + k * 1.7 + n(i, k), Math.sin(a) * 0.9).add(at);
            float al = 0.22f + 0.3f * (float) Math.pow(0.5 + 0.5 * Mth.sin(age * 0.2f * fast + i * 2.4f + k), 3);
            FxRenderTypes.ribbon(glow, m, from, to, 0.05f, r, g, b, al, al * 1.4f);
        }
        FxRenderTypes.annulus(glow, m, at.add(0, 0.95, 0), new Vec3(0, 1, 0), 0, 4.2f, 40, r, g, b, 0.55f, 0);
        if (blue > 0.01f) bands(at, age, blue, m, buffers);
    }

    /** Writing, round and round the floor he's fought on. */
    private static void bands(Vec3 at, float age, float blue, Matrix4f m, MultiBufferSource buffers) {
        VertexConsumer vc = buffers.getBuffer(FxRenderTypes.texturedGlow(YanFx.SCRIPT));
        Vec3 c = at.add(0, 0, LoomBuild.FIELD_Z - LoomBuild.LOOM_Z);
        float[][] of = {{23.5f, 1.2f, 3.2f, 0.0009f, 0.8f}, {24.2f, 6.5f, 2.2f, -0.0014f, 0.55f}, {22.6f, 10.5f, 4.2f, 0.0006f, 0.6f}, {24.5f, 16.5f, 2.6f, -0.001f, 0.45f}};
        float[] rgb = {0.16f, 0.55f, 0.95f};
        for (int k = 0; k < of.length; k++) {
            float[] o = of[k];
            for (int i = 0; i < 48; i++) {
                double a0 = i * Mth.TWO_PI / 48, a1 = (i + 1) * Mth.TWO_PI / 48;
                double y0 = o[1] + Math.sin(a0 * 2 + k) * 1.1, y1 = o[1] + Math.sin(a1 * 2 + k) * 1.1;
                Vec3 p = c.add(Math.cos(a0) * o[0], y0, Math.sin(a0) * o[0]), q = c.add(Math.cos(a1) * o[0], y1, Math.sin(a1) * o[0]);
                float u0 = i / 48f * 5 + age * o[3], u1 = (i + 1) / 48f * 5 + age * o[3], v = k * 0.25f, al = blue * o[4] * (0.7f + 0.3f * Mth.sin(i * 0.7f + age * 0.05f));
                YanFx.tex(vc, m, p, u0, v + 0.25f, rgb, al);
                YanFx.tex(vc, m, q, u1, v + 0.25f, rgb, al);
                YanFx.tex(vc, m, q.add(0, o[2], 0), u1, v, rgb, al);
                YanFx.tex(vc, m, p.add(0, o[2], 0), u0, v, rgb, al);
            }
        }
    }

    private void words(LoomWorks e, float age, float blue, PoseStack pose, MultiBufferSource buffers) {
        // what they've done
        String[] deeds = e.deeds();
        for (int i = 0; i < deeds.length; i++) {
            String[] d = deeds[i].split(":");
            int row = i % 2, n = deeds.length;
            double x = (i - (n - 1) / 2.0) * 2.05, y = 2.5 + row * 1.35 + Mth.sin(age * 0.04f + i * 2) * 0.06, z = 13.4 - Math.abs(x) * 0.18;
            Component what = Component.translatable("msg.projectminecraft.index.deed" + d[0]), many = Component.literal(d.length > 1 ? String.format(java.util.Locale.ROOT, "%,d", Long.parseLong(d[1])) : "");
            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(Axis.YP.rotationDegrees((float) x * -2 + Mth.sin(age * 0.03f + i) * 5));
            pose.pushPose();
            pose.scale(0.05f, -0.05f, 0.05f);
            font.drawInBatch(many, -font.width(many) / 2f, -9, blue > 0.5f ? 0xFF9FE4FF : 0xFFFFE3A0, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
            pose.scale(0.02f, -0.02f, 0.02f);
            font.drawInBatch(what, -font.width(what) / 2f, 2, blue > 0.5f ? 0xFF7FA8E8 : 0xFFC9B27C, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
            Vec3 c = e.position().subtract(entityRenderDispatcher.camera.getPosition());
            float r = Mth.lerp(blue, 1, 0.2f), g = Mth.lerp(blue, 0.74f, 0.55f), b = Mth.lerp(blue, 0.26f, 1);
            FxRenderTypes.ribbon(buffers.getBuffer(FxRenderTypes.GLOW), new Matrix4f(), c.add(x, y + 0.55, z), c.add(x * 0.6, 16.5, 0.4), 0.035f, r, g, b, 0.75f, 0.25f);
        }
        // the pipes' numbers
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < LoomBuild.PIPES; i++) {
            String no = "NO." + (s < 0 ? 200 + i * 7 + 1 : 300 + i * 11 + 4);
            double z = LoomBuild.PIPE_Z + i * LoomBuild.PIPE_STEP + 0.5 - LoomBuild.LOOM_Z;
            for (int h = 0; h < 2; h++) {
                pose.pushPose();
                pose.translate(s * 24.45, 4.4 + h * 8, z);
                pose.mulPose(Axis.YP.rotationDegrees(s * -90));
                pose.scale(0.045f, -0.045f, 0.045f);
                font.drawInBatch(no, -font.width(no) / 2f, 0, 0xFFF6DFA0, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
        }
    }

    @Override
    public boolean shouldRender(LoomWorks e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(LoomWorks e) {
        return WHEEL;
    }
}
