package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.scorched.ScorchedGirl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Draws Scorched Girl (tools/gen_scorched_model.py: model px, face toward -z, feet at 0) in her state's scribbles, and the
 * match's flame: a camera-facing flickering flame at the match head, bigger the further gone she is (and roaring in the
 * ignite).
 */
public class ScorchedGirlRenderer extends EntityRenderer<ScorchedGirl> {
    public static final ResourceLocation TEXTURE = ProjectMinecraft.id("textures/entity/scorched_girl.png");
    public static final ResourceLocation FLAME = ProjectMinecraft.id("textures/entity/scorched_flame.png");
    public static final ResourceLocation MARK = ProjectMinecraft.id("textures/entity/scorched_mark.png");
    /** Where the flame sits (model px; gen_scorched_model.py prints it). */
    static final float FX = 7.12f, FY = 16.69f, FZ = -3.08f;

    public ScorchedGirlRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.4f;
    }

    /** Marking someone she's drawn wherever she is (the match over their head must show), else as usual. */
    @Override
    public boolean shouldRender(ScorchedGirl e, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return e.mark() >= 0 || super.shouldRender(e, frustum, x, y, z);
    }

    @Override
    public ResourceLocation getTextureLocation(ScorchedGirl e) {
        return TEXTURE;
    }

    @Override
    public void render(ScorchedGirl e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        int st = Mth.clamp(e.state(), 0, 2);
        DreamingMesh mesh = DreamingMesh.named("scorched_girl_" + (st + 1), "scorched_girl");
        if (mesh != null) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot)));
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            int anim = Mth.clamp(e.anim(), 0, ScorchedGirl.ANIMS.length - 1);
            float t = e.animTime(partialTick);
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, LivingEntityRenderer.getOverlayCoords(e, 0), ScorchedGirl.ANIMS[anim], t);
            // the flame on the match head
            float size = 2.2f + st * 0.9f + (anim == ScorchedGirl.IGNITE ? Math.min(t, 5f) * 0.9f : 0);
            float flick = 1f + 0.15f * Mth.sin((e.tickCount + partialTick) * 0.9f) + 0.08f * Mth.sin((e.tickCount + partialTick) * 2.3f);
            pose.translate(FX, FY, FZ);
            pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot) - 180f));
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            flame(pose, buffers.getBuffer(RenderType.eyes(FLAME)), size * 0.7f, size * flick * 1.3f);
            pose.popPose();
        }
        if (e.mark() >= 0 && e.level().getEntity(e.mark()) instanceof net.minecraft.world.entity.Entity m) mark(e, m, partialTick, pose, buffers);
        super.render(e, yaw, partialTick, pose, buffers, light);
    }

    /** Her mark: a burning match bobbing over the marked one's head, facing the camera, full bright. */
    static void mark(ScorchedGirl e, net.minecraft.world.entity.Entity m, float pt, PoseStack pose, MultiBufferSource buffers) {
        double dx = Mth.lerp(pt, m.xo, m.getX()) - Mth.lerp(pt, e.xo, e.getX());
        double dy = Mth.lerp(pt, m.yo, m.getY()) - Mth.lerp(pt, e.yo, e.getY());
        double dz = Mth.lerp(pt, m.zo, m.getZ()) - Mth.lerp(pt, e.zo, e.getZ());
        float time = e.tickCount + pt;
        pose.pushPose();
        pose.translate(dx, dy + m.getBbHeight() + 0.45 + 0.08 * Mth.sin(time * 0.15f), dz);
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(8 * Mth.sin(time * 0.09f)));
        Matrix4f mat = pose.last().pose();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(MARK));
        float w = 0.11f, h = 0.44f;
        float[][] q = {{-w, h, 0, 0}, {w, h, 1, 0}, {w, 0, 1, 1}, {-w, 0, 0, 1}};
        for (int side = 0; side < 2; side++)
            for (int i = 0; i < 4; i++) {
                float[] v = q[side == 0 ? i : 3 - i];
                vc.addVertex(mat, v[0], v[1], 0).setColor(255, 255, 255, 255).setUv(v[2], v[3]).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 0, side == 0 ? 1 : -1);
            }
        pose.translate(0, h - 0.02, 0);
        float flick = 1f + 0.18f * Mth.sin(time * 0.9f) + 0.1f * Mth.sin(time * 2.3f);
        flame(pose, buffers.getBuffer(RenderType.eyes(FLAME)), 0.16f, 0.32f * flick);
        pose.popPose();
    }

    /** A flame card, its base at the origin, facing the camera (additive, full bright). */
    static void flame(PoseStack pose, VertexConsumer vc, float w, float h) {
        Matrix4f m = pose.last().pose();
        float[][] q = {{-w, h * 0.85f, 0, 0}, {w, h * 0.85f, 1, 0}, {w, -h * 0.15f, 1, 1}, {-w, -h * 0.15f, 0, 1}};
        for (float[] v : q)
            vc.addVertex(m, v[0], v[1], 0).setColor(255, 255, 255, 255).setUv(v[2], v[3]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 0, 1);
        for (int i = 3; i >= 0; i--) {
            float[] v = q[i];
            vc.addVertex(m, v[0], v[1], 0).setColor(255, 255, 255, 255).setUv(v[2], v[3]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 0, -1);
        }
    }
}
