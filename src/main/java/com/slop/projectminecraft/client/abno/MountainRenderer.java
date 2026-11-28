package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.mountain.Mountain;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws the Mountain (tools/gen_mountain_model.py: model px, the first ball's mouth toward -z, feet at 0) at its level's mesh. */
public class MountainRenderer extends EntityRenderer<Mountain> {
    public static final ResourceLocation TEXTURE = ProjectMinecraft.id("textures/entity/mountain.png");
    /** How much bigger than its model px it's drawn (it towers over a person, as in LobCorp). */
    public static final float SCALE = 1.35f;

    public MountainRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 1.6f;
    }

    @Override
    public ResourceLocation getTextureLocation(Mountain e) {
        return TEXTURE;
    }

    @Override
    public void render(Mountain e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        int lv = Mth.clamp(e.balls(), 0, 3);
        DreamingMesh mesh = DreamingMesh.named("mountain_" + lv, "mountain");
        if (mesh != null) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot)));
            pose.scale(SCALE / 16f, SCALE / 16f, SCALE / 16f);
            int anim = Mth.clamp(e.anim(), 0, Mountain.ANIMS.length - 1);
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, LivingEntityRenderer.getOverlayCoords(e, 0), Mountain.ANIMS[anim], e.animTime(partialTick));
            pose.popPose();
        }
        super.render(e, yaw, partialTick, pose, buffers, light);
    }
}
