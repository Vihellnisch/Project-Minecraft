package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.tools.BackwardClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/**
 * The Backward Clock: its mahogany box; its four Nixie tubes lit orange and showing the time of day (24 h) while it's ready,
 * grey and dark once it's been used that day; wound, its key turns backward and its gears spin back a couple of seconds.
 */
public class ClockRenderer implements BlockEntityRenderer<BackwardClock.ClockEntity> {
    public static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/backward_clock.png");
    static final float[] TUBE_X = {4.8f, 1.6f, -1.6f, -4.8f};   // left to right as seen from the front (the mesh is mirrored)

    public ClockRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    static void part(String id, PoseStack pose, MultiBufferSource buffers, int light) {
        DreamingMesh m = DreamingMesh.named(id, "none");
        if (m != null) m.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY, null, 0);
    }

    /** The clock, block px, its front toward -z; {@code spin}: how far its wound parts have turned (degrees). */
    static void draw(PoseStack pose, MultiBufferSource buffers, int light, boolean lit, float spin, String digits) {
        part("clock_body", pose, buffers, light);
        part(lit ? "clock_tubes_lit" : "clock_tubes", pose, buffers, lit ? LightTexture.FULL_BRIGHT : light);
        pose.pushPose();
        pose.translate(-3.4, 3.6, -4.6);
        pose.mulPose(Axis.ZP.rotationDegrees(spin));
        part("clock_gear_big", pose, buffers, light);
        pose.popPose();
        pose.pushPose();
        pose.translate(-6.0, 1.3, -4.6);
        pose.mulPose(Axis.ZP.rotationDegrees(-spin * 2.2f));
        part("clock_gear_small", pose, buffers, light);
        pose.popPose();
        pose.pushPose();
        pose.translate(-7.6, 5.0, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-spin * 1.5f));
        part("clock_key", pose, buffers, light);
        pose.popPose();
        // the digits, glowing in the tubes
        if (lit && digits != null) {
            Font font = Minecraft.getInstance().font;
            for (int i = 0; i < 4; i++) {
                pose.pushPose();
                pose.translate(TUBE_X[i], 10.4, -1.2);
                pose.mulPose(Axis.YP.rotationDegrees(180));
                pose.scale(0.38f, -0.38f, 0.38f);
                String d = String.valueOf(digits.charAt(i));
                font.drawInBatch(d, -font.width(d) / 2f, 0, 0xFFFFE6B0, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
        }
    }

    @Override
    public void render(BackwardClock.ClockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var level = be.getLevel();
        float now = (level == null ? 0 : level.getGameTime()) + partial;
        float t = now - be.woundAt;
        float spin = t >= 0 && t < BackwardClock.WIND_TICKS ? -(float) Math.pow(t / BackwardClock.WIND_TICKS, 0.6) * 720f : 0;
        String digits = null;
        if (level != null) {
            long dt = level.getDayTime() % 24000;
            int h = (int) ((dt / 1000 + 6) % 24), m = (int) ((dt % 1000) * 60 / 1000);
            digits = String.format("%02d%02d", h, m);
        }
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - be.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot()));
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        draw(pose, buffers, light, be.ready(), spin, digits);
        pose.popPose();
    }

    /** As an item: the clock, ready, its tubes lit (no digits). */
    public static final class Item extends net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer {
        public Item() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(net.minecraft.world.item.ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(180f));
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            draw(pose, buffers, light, true, 0, null);
            pose.popPose();
        }
    }
}
