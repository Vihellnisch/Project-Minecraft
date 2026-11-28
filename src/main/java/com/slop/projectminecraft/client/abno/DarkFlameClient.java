package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.DarkFlame;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Dark Flame burn, seen: whatever burns is wrapped in fire the way burning things are, in black and blue flames
 * (textures/block/dark_fire_0 and _1, on the block atlas: assets/minecraft/atlases/blocks.json); burning yourself, the flames
 * lick up the bottom of the screen.
 */
public final class DarkFlameClient {
    private DarkFlameClient() {}

    /** Who burns, and how high (from the server). */
    public static final Map<Integer, Integer> BURNING = new HashMap<>();
    static final Material FIRE_0 = new Material(InventoryMenu.BLOCK_ATLAS, ProjectMinecraft.id("block/dark_fire_0")),
            FIRE_1 = new Material(InventoryMenu.BLOCK_ATLAS, ProjectMinecraft.id("block/dark_fire_1"));

    static boolean burning(LivingEntity e) {
        return e == Minecraft.getInstance().player ? DarkFlame.level(e) > 0 : BURNING.containsKey(e.getId());
    }

    @SubscribeEvent
    public static void onRender(RenderLivingEvent.Post<?, ?> e) {
        LivingEntity ent = e.getEntity();
        if (!burning(ent) || ent.isInvisible() || ent.isSpectator()) return;
        Minecraft mc = Minecraft.getInstance();
        if (ent == mc.player && mc.options.getCameraType() == CameraType.FIRST_PERSON && mc.getCameraEntity() == ent) return;
        flame(e.getPoseStack(), e.getMultiBufferSource(), ent, mc.gameRenderer.getMainCamera().getYRot());
    }

    /** Sheets of flame stacked up the body and turned to the camera, as burning things are drawn. */
    static void flame(PoseStack pose, MultiBufferSource buffers, LivingEntity e, float cameraYaw) {
        TextureAtlasSprite s0 = FIRE_0.sprite(), s1 = FIRE_1.sprite();
        pose.pushPose();
        float w = e.getBbWidth() * 1.4f;
        pose.scale(w, w, w);
        float half = 0.5f, left = e.getBbHeight() / w, y = 0, z = 0;
        pose.mulPose(Axis.YP.rotationDegrees(-cameraYaw));
        pose.translate(0, 0, 0.3f - (int) left * 0.02f);
        VertexConsumer vc = buffers.getBuffer(Sheets.cutoutBlockSheet());
        PoseStack.Pose last = pose.last();
        for (int i = 0; left > 0; i++) {
            TextureAtlasSprite s = i % 2 == 0 ? s0 : s1;
            float u0 = s.getU0(), v0 = s.getV0(), u1 = s.getU1(), v1 = s.getV1();
            if (i / 2 % 2 == 0) {
                float t = u1;
                u1 = u0;
                u0 = t;
            }
            vertex(last, vc, half, -y, z, u1, v1);
            vertex(last, vc, -half, -y, z, u0, v1);
            vertex(last, vc, -half, 1.4f - y, z, u0, v0);
            vertex(last, vc, half, 1.4f - y, z, u1, v0);
            left -= 0.45f;
            y -= 0.45f;
            half *= 0.9f;
            z -= 0.03f;
        }
        pose.popPose();
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setUv1(0, 10).setLight(240).setNormal(pose, 0, 1, 0);
    }

    /** Burning yourself, first person: the flames up the bottom corners of the screen. */
    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.getCameraType() != CameraType.FIRST_PERSON || DarkFlame.level(mc.player) <= 0) return;
        GuiGraphics g = e.getGuiGraphics();
        TextureAtlasSprite s = FIRE_1.sprite();
        int w = g.guiWidth(), h = g.guiHeight(), size = (int) (h * 0.62f);
        RenderSystem.enableBlend();
        RenderSystem.disableCull(); // the right one is mirrored
        RenderSystem.setShaderColor(1, 1, 1, 0.9f);
        for (int side = 0; side < 2; side++) {
            g.pose().pushPose();
            int x = side == 0 ? -size / 6 : w - size + size / 6;
            g.pose().translate(x + size / 2f, h - size / 2f + size * 0.12f, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(side == 0 ? 10 : -10));
            if (side == 1) g.pose().scale(-1, 1, 1);
            g.blit(-size / 2, -size / 2, 0, size, size, s);
            g.pose().popPose();
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        if (Minecraft.getInstance().level == null) BURNING.clear();
    }
}
