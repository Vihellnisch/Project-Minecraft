package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.siltcurrent.Siltcurrent;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Draws the Siltcurrent (tools/gen_silt_model.py: model px, its head toward -z, its belly at 0): the body lit as anything is, and
 * its glowing parts (the tubes, the gum bands, the fins, the scars) a second time at full brightness, so they shine in the dark.
 */
public class SiltcurrentRenderer extends EntityRenderer<Siltcurrent> {
    public static final ResourceLocation TEXTURE = ProjectMinecraft.id("textures/entity/siltcurrent.png");
    /** Its size: about 25 blocks nose to tail (a whale, dwarfing the Dreaming Current). */
    public static final float SCALE = 3.6f;
    /** Its egg's size (tools/gen_silt_model.py egg(): about 26 px tall plus its tube), and when in its death it closes into it. */
    public static final float EGG_SCALE = 4.2f, CLOSE_FROM = 1.45f, CLOSE_AT = 2.25f;

    public SiltcurrentRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 4.0f;
    }

    @Override
    public ResourceLocation getTextureLocation(Siltcurrent e) {
        return TEXTURE;
    }

    /** Its egg (model px, base at 0): the shell lit as anything is, the fins, mouth, tube and puddle glowing. */
    public static void drawEgg(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        DreamingMesh egg = DreamingMesh.named("siltcurrent_egg", "none"), eggGlow = DreamingMesh.named("siltcurrent_egg_glow", "none");
        if (egg != null) egg.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay, null, 0);
        if (eggGlow != null) eggGlow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), LightTexture.FULL_BRIGHT, overlay, null, 0);
    }

    @Override
    public void render(Siltcurrent e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        DreamingMesh mesh = DreamingMesh.named("siltcurrent"), glow = DreamingMesh.named("siltcurrent_glow", "siltcurrent");
        if (mesh != null) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot)));
            pose.scale(SCALE / 16f, SCALE / 16f, SCALE / 16f);
            int anim = Mth.clamp(e.anim(), 0, Siltcurrent.ANIMS.length - 1);
            String a = Siltcurrent.ANIMS[anim];
            float t = e.animTime(partialTick);
            int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
            if (anim == Siltcurrent.DEATH && t >= CLOSE_AT) {
                // closed: what is left is its egg (popping out a little as it forms)
                pose.popPose();
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot)));
                float pop = Mth.clamp((t - CLOSE_AT) / 0.25f, 0, 1);
                float k = EGG_SCALE * (0.7f + 0.3f * (float) Math.sin(pop * Math.PI * 0.5)) / 16f;
                pose.scale(k, k, k);
                drawEgg(pose, buffers, light, overlay);
                pose.popPose();
                super.render(e, yaw, partialTick, pose, buffers, light);
                return;
            }
            if (anim == Siltcurrent.DEATH && t > CLOSE_FROM) {
                // closing: it shrinks toward its egg's size round its middle
                float f = Mth.clamp((t - CLOSE_FROM) / (CLOSE_AT - CLOSE_FROM), 0, 1);
                f = f * f * (3 - 2 * f);
                float k = 1 - f * (1 - EGG_SCALE / SCALE * 0.9f);
                pose.translate(0, 18, 0);
                pose.scale(k, k, k);
                pose.translate(0, -18, 0);
            }
            // its tubes shattered (Expanding Oxygen): gone until they grow back
            java.util.function.Predicate<String> skip = e.tubesBroken() ? "tubes"::equals : null;
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay, a, t, skip);
            if (glow != null) glow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), LightTexture.FULL_BRIGHT, overlay, a, t, skip);
            pose.popPose();
        }
        super.render(e, yaw, partialTick, pose, buffers, light);
    }
}
