package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.abno.siltcurrent.Flotsam;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Flotsam: a heap of the wreck's timbers thrown up out of the silt, a split hull plank, a beam across it, a barrel, a
 * fluorescent tube caught in it; each heap turned its own way.
 */
public class FlotsamRenderer extends EntityRenderer<Flotsam> {
    public FlotsamRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 1.0f;
    }

    @Override
    public ResourceLocation getTextureLocation(Flotsam e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public void render(Flotsam e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var br = Minecraft.getInstance().getBlockRenderer();
        int seed = e.getId() * 31;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot() + (seed % 90)));
        // the hull plank, tipped up on the silt
        block(br, pose, buffers, light, Blocks.DARK_OAK_PLANKS.defaultBlockState(), -0.9, 0, -0.5, 1.8, 0.5, 1.0, 0, 0, 12);
        // a beam across it
        block(br, pose, buffers, light, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
                -1.0, 0.45, -0.2, 2.0, 0.4, 0.4, 0, 25, -8);
        // a barrel leaning on it
        block(br, pose, buffers, light, Blocks.BARREL.defaultBlockState(), 0.1, 0.3, -0.1, 0.7, 0.8, 0.7, 20, -15, 0);
        // a tube caught in the heap
        block(br, pose, buffers, light, com.slop.projectminecraft.siltcurrent.SiltBlocks.TUBE_BROKEN.get().defaultBlockState(),
                -0.7, 0.4, 0.0, 0.8, 0.8, 0.8, 0, 40, 30);
        pose.popPose();
        super.render(e, yaw, partial, pose, buffers, light);
    }

    static void block(net.minecraft.client.renderer.block.BlockRenderDispatcher br, PoseStack pose, MultiBufferSource buffers, int light, BlockState s,
                      double x, double y, double z, double sx, double sy, double sz, float rx, float ry, float rz) {
        pose.pushPose();
        pose.translate(x + sx / 2, y + sy / 2, z + sz / 2);
        pose.mulPose(Axis.YP.rotationDegrees(ry));
        pose.mulPose(Axis.XP.rotationDegrees(rx));
        pose.mulPose(Axis.ZP.rotationDegrees(rz));
        pose.scale((float) sx, (float) sy, (float) sz);
        pose.translate(-0.5, -0.5, -0.5);
        br.renderSingleBlock(s, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
