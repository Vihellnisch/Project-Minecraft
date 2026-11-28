package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.onesin.OneSin;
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
 * Draws One Sin (tools/gen_onesin_model.py: model px, face toward -z, skull centre at the origin) floating {@link #FLOAT} blocks
 * up, turned to face his body yaw, with a soft golden glow behind him that swells during the benediction.
 */
public class OneSinRenderer extends EntityRenderer<OneSin> {
    public static final ResourceLocation TEXTURE = ProjectMinecraft.id("textures/entity/one_sin.png");
    public static final ResourceLocation GLOW = ProjectMinecraft.id("textures/entity/one_sin_glow.png");
    /** The skull's centre above his feet: "it floats about 2 metres above the ground" (the cross's foot ends ~1.1 blocks up). */
    public static final float FLOAT = 2.3f;

    public OneSinRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.9f;
        shadowStrength = 0.5f;
    }

    @Override
    public ResourceLocation getTextureLocation(OneSin e) {
        return TEXTURE;
    }

    @Override
    public void render(OneSin e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        DreamingMesh mesh = DreamingMesh.named("one_sin");
        if (mesh != null) {
            pose.pushPose();
            pose.translate(0, FLOAT, 0);
            pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot)));
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            int anim = Mth.clamp(e.anim(), 0, OneSin.ANIMS.length - 1);
            float t = e.animTime(partialTick);
            // the glow: faint always, swelling with the benediction's light
            float glow = 0.35f + 0.08f * Mth.sin((e.tickCount + partialTick) * 0.06f);
            if (anim == OneSin.BENEDICTION) glow += 1.4f * Mth.clamp((t - 1.2f) / 0.8f, 0, 1) * Mth.clamp((4.6f - t) / 1.2f, 0, 1);
            glowCard(pose, buffers.getBuffer(RenderType.eyes(GLOW)), 30f * (0.9f + 0.25f * Math.min(glow, 1.5f)), Math.min(glow, 1f));
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), Math.max(light, LightTexture.pack(9, 9)),
                    LivingEntityRenderer.getOverlayCoords(e, 0), OneSin.ANIMS[anim], t);
            pose.popPose();
        }
        super.render(e, yaw, partialTick, pose, buffers, light);
    }

    /** A square of the glow texture behind the cross (additive, full bright). */
    static void glowCard(PoseStack pose, VertexConsumer vc, float r, float a) {
        Matrix4f m = pose.last().pose();
        int c = (int) (255 * Mth.clamp(a, 0, 1));
        float z = 7f, y = 2f;
        float[][] q = {{-r, y + r, 0, 0}, {r, y + r, 1, 0}, {r, y - r, 1, 1}, {-r, y - r, 0, 1}};
        for (float[] v : q)
            vc.addVertex(m, v[0], v[1], z).setColor(c, c, c, 255).setUv(v[2], v[3]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 0, -1);
        for (int i = 3; i >= 0; i--) {
            float[] v = q[i];
            vc.addVertex(m, v[0], v[1], z).setColor(c, c, c, 255).setUv(v[2], v[3]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 0, 1);
        }
    }
}
