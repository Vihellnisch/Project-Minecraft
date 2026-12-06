package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.toad.ToadBlocks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/** The Blubbering Toad's egg in its cave: the same egg it shrinks into at the end of its death, at the same size. */
public class ToadEggRenderer implements BlockEntityRenderer<ToadBlocks.EggEntity> {
    public ToadEggRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(ToadBlocks.EggEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        var st = be.getBlockState();
        if (st.hasProperty(HorizontalDirectionalBlock.FACING)) pose.mulPose(Axis.YP.rotationDegrees(180f - st.getValue(HorizontalDirectionalBlock.FACING).toYRot()));
        float k = BlubberingToadRenderer.EGG_SCALE / 16f;
        pose.scale(k, k, k);
        BlubberingToadRenderer.drawEgg(pose, buffers, light, overlay);
        pose.popPose();
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(ToadBlocks.EggEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(1, 2, 1);
    }

    /** The display egg as an item: the same egg, facing you. */
    public static final class Item extends net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer {
        public Item() {
            super(net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher(), net.minecraft.client.Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            float k = BlubberingToadRenderer.EGG_SCALE / 16f;
            pose.scale(k, k, k);
            BlubberingToadRenderer.drawEgg(pose, buffers, light, overlay);
            pose.popPose();
        }
    }
}
