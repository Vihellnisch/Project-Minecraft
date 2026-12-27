package com.slop.projectminecraft.client.index;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.client.identity.IndexKitClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Yan's greatsword in a hand: his own model, its lock and chains gone and its edge burning while it's open. */
public final class GreatswordItem extends BlockEntityWithoutLevelRenderer {
    private PartsModel model;

    public GreatswordItem() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static IClientItemExtensions extension() {
        return new IClientItemExtensions() {
            private GreatswordItem r;

            @Override
            public boolean applyForgeHandTransform(PoseStack pose, net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
                return IndexKitClient.firstPerson(pose, player, arm, partial, equip);
            }

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (r == null) r = new GreatswordItem();
                return r;
            }
        };
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        if (model == null) model = new PartsModel("greatsword", mc.getEntityModels().bakeLayer(FigureRenderer.layer("greatsword")));
        if (ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) return;     // (the gear layer has it)
        boolean open = mc.player != null && IndexKitClient.open(mc.player);
        int off = mc.player == null ? 0 : IndexKitClient.off(mc.player);
        model.all().forEach((n, m) -> {
            if (n.startsWith("gs_")) m.visible = IndexKitClient.holds(n, off, open);
        });
        var sword = model.part("greatsword");
        sword.setPos(0, 0, 0);
        sword.setRotation(0, 0, 0);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.scale(-1, -1, 1);
        sword.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(YanFx.SWORD)), light, overlay, -1);
        if (open) sword.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(YanFx.SWORD_LIT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
    }
}
