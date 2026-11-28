package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.onesin.OneSinBlocks;
import com.slop.projectminecraft.abno.onesin.OneSinItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/**
 * Penitence on the client (tools/gen_penitence.py, gen_onesin_gear.py): the mace (his own cross and skull on a black haft), the
 * crown of thorns worn on the head (the gift), his display figure. The suit is Ecstasy's raised-plate model
 * ({@link DreamingGearClient#armorModel}) with Penitence's textures.
 */
public final class OneSinGearClient {
    private OneSinGearClient() {
    }

    public static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/penitence.png");

    /** The mace in hand, in frames, on the ground: the mesh in its item box. */
    public static final class MaceItem extends BlockEntityWithoutLevelRenderer {
        public MaceItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            DreamingMesh mesh = DreamingMesh.named("penitence");
            if (mesh == null) return;
            pose.pushPose();
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay, null, 0);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the gift

    /** The Crown of Thorns, worn: ringed round the head just above the brow. */
    public static final class CrownLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        public CrownLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !FellGearClient.wears(p.getId(), OneSinItems.CROWN.get())) return;
            DreamingMesh mesh = DreamingMesh.named("crown");
            if (mesh == null) return;
            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            // head space: y down, the head's top at -8 px; the crown sits round it 2 px under the top (model space is y up)
            pose.translate(0, -6.6f / 16f, 0);
            pose.scale(-1 / 16f, -1 / 16f, 1 / 16f);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the display figure

    static void drawFigure(PoseStack pose, MultiBufferSource buffers, int light, float yRot, float time) {
        DreamingMesh mesh = DreamingMesh.named("one_sin");
        if (mesh == null) return;
        pose.pushPose();
        pose.translate(0.5, 9.5 / 16f, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - yRot));
        float k = 0.2f / 16f;
        pose.scale(k, k, k);
        mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(OneSinRenderer.TEXTURE)), light, OverlayTexture.NO_OVERLAY, "idle", time);
        pose.popPose();
    }

    public static final class DisplayRenderer implements BlockEntityRenderer<OneSinBlocks.DisplayEntity> {
        public DisplayRenderer(BlockEntityRendererProvider.Context ctx) {
        }

        @Override
        public void render(OneSinBlocks.DisplayEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            float yRot = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot();
            float time = ((be.getLevel() != null ? be.getLevel().getGameTime() : 0) + partial + (be.getBlockPos().asLong() & 63)) / 20f;
            drawFigure(pose, buffers, light, yRot, time);
        }
    }

    public static final class DisplayItem extends BlockEntityWithoutLevelRenderer {
        public DisplayItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            Minecraft mc = Minecraft.getInstance();
            mc.getBlockRenderer().renderSingleBlock(OneSinBlocks.DISPLAY.get().defaultBlockState(), pose, buffers, light, overlay,
                    net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
            drawFigure(pose, buffers, light, 180f, (mc.level != null ? mc.level.getGameTime() : 0) / 20f);
        }
    }
}
