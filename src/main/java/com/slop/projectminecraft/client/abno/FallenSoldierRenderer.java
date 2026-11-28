package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.warzone.WarzoneBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** A fallen Old G Corp. soldier on the Smoke War Front: his head toward the block's facing, his legs in the block behind. */
public class FallenSoldierRenderer implements BlockEntityRenderer<WarzoneBlocks.FallenSoldierEntity> {
    final GCorpSoldierModel model;

    public FallenSoldierRenderer(BlockEntityRendererProvider.Context ctx) {
        model = new GCorpSoldierModel(ctx.bakeLayer(GCorpSoldierModel.LAYER));
    }

    @Override
    public void render(WarzoneBlocks.FallenSoldierEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState s = be.getBlockState();
        if (!s.hasProperty(WarzoneBlocks.FallenSoldier.SOLDIER)) return;
        draw(model, pose, buffers, light, overlay, s.getValue(HorizontalDirectionalBlock.FACING),
                s.getValue(WarzoneBlocks.FallenSoldier.SOLDIER), s.getValue(WarzoneBlocks.FallenSoldier.POSE));
    }

    static void draw(GCorpSoldierModel model, PoseStack pose, MultiBufferSource buffers, int light, int overlay, Direction face, int soldier, int corpse) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - face.toYRot()));
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501, 0);
        model.renderCorpse(pose, buffers, light, overlay, soldier, corpse);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(WarzoneBlocks.FallenSoldierEntity be) {
        return new AABB(be.getBlockPos()).inflate(2);
    }

    /** The item: a soldier lying in the slot, his whole length shrunk to fit. */
    public static final class Item extends BlockEntityWithoutLevelRenderer {
        private GCorpSoldierModel model;

        public Item() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (model == null) model = new GCorpSoldierModel(Minecraft.getInstance().getEntityModels().bakeLayer(GCorpSoldierModel.LAYER));
            pose.pushPose();
            pose.translate(0.5, 0.1, 0.5);
            pose.scale(0.55f, 0.55f, 0.55f);
            pose.translate(-0.5, 0, -1.0);
            draw(model, pose, buffers, light, overlay, Direction.NORTH, 3, 1);
            pose.popPose();
        }
    }
}
