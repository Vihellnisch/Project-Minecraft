package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.siltcurrent.SiltBlocks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/** The Siltcurrent's egg on its arena: the same egg it closes into at the end of its death, at the same size. */
public class SiltEggRenderer implements BlockEntityRenderer<SiltBlocks.EggEntity> {
    public SiltEggRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(SiltBlocks.EggEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        var st = be.getBlockState();
        if (st.hasProperty(HorizontalDirectionalBlock.FACING)) pose.mulPose(Axis.YP.rotationDegrees(180f - st.getValue(HorizontalDirectionalBlock.FACING).toYRot()));
        float k = SiltcurrentRenderer.EGG_SCALE / 16f;
        pose.scale(k, k, k);
        SiltcurrentRenderer.drawEgg(pose, buffers, light, overlay);
        pose.popPose();
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(SiltBlocks.EggEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(5, 8, 5);
    }

    @Override
    public boolean shouldRenderOffScreen(SiltBlocks.EggEntity be) {
        return true;
    }
}
