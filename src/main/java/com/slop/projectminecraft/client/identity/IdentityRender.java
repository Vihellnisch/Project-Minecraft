package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.abno.DreamingMesh;
import com.slop.projectminecraft.identity.Identity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * An Identity worn hides the player's own arms (IdentityGearLayer draws them again with elbows); the bound greatsword's item
 * draw (first person and GUI-ish places only: in third person the gear layer holds it).
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class IdentityRender {
    private IdentityRender() {}

    @SubscribeEvent
    public static void onPlayerPre(RenderPlayerEvent.Pre e) {
        if (!(e.getEntity() instanceof AbstractClientPlayer p) || !IdentityGearLayer.wearing(p)) return;
        PlayerModel<AbstractClientPlayer> m = e.getRenderer().getModel();
        m.leftArm.visible = m.rightArm.visible = m.leftSleeve.visible = m.rightSleeve.visible = false;
    }

    @SubscribeEvent
    public static void onPlayerPost(RenderPlayerEvent.Post e) {
        PlayerModel<AbstractClientPlayer> m = e.getRenderer().getModel();
        m.leftArm.visible = m.rightArm.visible = true;
    }

    /** The Wild Hunt Greatsword as an item: its mesh, wherever the gear layer doesn't draw it. */
    public static final class Greatsword extends BlockEntityWithoutLevelRenderer {
        public Greatsword() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) return;
            DreamingMesh mesh = DreamingMesh.named("wh_sword", "none");
            if (mesh == null || !Identity.bound(stack)) return;
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(IdentityGearLayer.MESH_TEX)), light, overlay, null, 0);
            pose.popPose();
        }
    }
}
