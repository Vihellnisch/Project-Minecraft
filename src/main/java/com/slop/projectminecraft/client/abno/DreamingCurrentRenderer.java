package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.dreaming.DreamingCurrent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws {@link DreamingMesh} posed by the entity's current animation (model px, front -z, turned to face his body yaw). */
public class DreamingCurrentRenderer extends EntityRenderer<DreamingCurrent> {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(ProjectMinecraft.MODID, "textures/entity/dreaming_current.png");
    /**
     * His size: as big as a big great white (6 m): 2.6 makes him about 6 blocks long swimming and 4.9 blocks tall sitting (2.7
     * players). For reference, LobCorp draws him 1.3 employees tall sitting (shark_default 484 px x 0.7 vs an agent's 523 px x
     * 0.5), which would be 1.23 here. The mesh itself is 1.9 blocks tall.
     */
    public static final float SCALE = 2.6f;

    public DreamingCurrentRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 1.9f;
    }

    @Override
    public ResourceLocation getTextureLocation(DreamingCurrent e) {
        return TEXTURE;
    }

    @Override
    public void render(DreamingCurrent e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        DreamingMesh mesh = DreamingMesh.get();
        if (mesh != null) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot)));
            pose.scale(SCALE / 16f, SCALE / 16f, SCALE / 16f);
            int anim = Mth.clamp(e.anim(), 0, DreamingCurrent.ANIMS.length - 1);
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light,
                    LivingEntityRenderer.getOverlayCoords(e, 0), DreamingCurrent.ANIMS[anim], e.animTime(partialTick));
            pose.popPose();
        }
        super.render(e, yaw, partialTick, pose, buffers, light);
    }
}
