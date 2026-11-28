package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.abno.mountain.Remains;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Draws remains: one of three heaps (tools/gen_mountain_model.py, model px, on the Mountain's palette), turned by its id. */
public class RemainsRenderer extends EntityRenderer<Remains> {
    public RemainsRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.4f;
    }

    @Override
    public ResourceLocation getTextureLocation(Remains e) {
        return MountainRenderer.TEXTURE;
    }

    @Override
    public void render(Remains e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        DreamingMesh mesh = DreamingMesh.named("mountain_remains_" + Math.floorMod(e.getId(), 3), "none");
        if (mesh != null) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(Math.floorMod(e.getId() * 137, 360)));
            pose.scale(1.2f / 16f, 1.2f / 16f, 1.2f / 16f);
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MountainRenderer.TEXTURE)), light, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }
        super.render(e, yaw, partialTick, pose, buffers, light);
    }
}
