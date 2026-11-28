package com.slop.projectminecraft.tour;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.client.abno.AbnoGearClient;
import com.slop.projectminecraft.client.abno.GearModels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;

/** His rifle (side, top three quarters, underside three quarters) and the pipe (side and front) large on a grey sheet. */
public class GearSheet extends Screen {
    private ModelPart rifle, pipe;

    GearSheet() {
        super(Component.literal("gear"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0xFF6B6B6B);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        Minecraft mc = Minecraft.getInstance();
        if (rifle == null) {
            rifle = mc.getEntityModels().bakeLayer(AbnoGearClient.RIFLE_LAYER);
            pipe = mc.getEntityModels().bakeLayer(AbnoGearClient.PIPE_LAYER);
        }
        MultiBufferSource.BufferSource buffers = g.bufferSource();
        Lighting.setupForEntityInInventory();
        float s = width * 0.2f;
        // the rifle three times, lying left to right (its +y), turned about its length
        float[][] turns = {{0, 0}, {-35, 18}, {35, -18}};
        for (int i = 0; i < turns.length; i++) {
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(width * 0.36f, height * (0.2f + i * 0.3f), 200);
            pose.scale(s, s, s);
            pose.mulPose(Axis.ZP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(90 + turns[i][1]));
            pose.mulPose(Axis.XP.rotationDegrees(180 + turns[i][0]));
            pose.translate(0, -0.5f, 0);
            pose.scale(GearModels.RIFLE_SCALE, GearModels.RIFLE_SCALE, GearModels.RIFLE_SCALE);
            rifle.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GearModels.RIFLE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        // the pipe: side on and three quarters from the front
        float[] pipeTurns = {90, 30};
        for (int i = 0; i < pipeTurns.length; i++) {
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(width * 0.86f, height * (0.3f + i * 0.4f), 200);
            float ps = width * 0.45f;
            pose.scale(ps, ps, ps);
            pose.mulPose(Axis.YP.rotationDegrees(pipeTurns[i]));
            pose.translate(-0.08f, 0.1f, 0.55f);
            pose.scale(GearModels.PIPE_SCALE, GearModels.PIPE_SCALE, GearModels.PIPE_SCALE);
            pipe.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GearModels.PIPE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pipe.render(pose, buffers.getBuffer(RenderType.eyes(GearModels.PIPE_GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        buffers.endBatch();
        Lighting.setupFor3DItems();
    }
}
