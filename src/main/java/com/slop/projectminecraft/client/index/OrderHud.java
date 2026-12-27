package com.slop.projectminecraft.client.index;

import com.mojang.blaze3d.systems.RenderSystem;
import com.slop.projectminecraft.client.CinematicCamera;
import com.slop.projectminecraft.index.IndexNet;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Yan's orders in the middle of a fight: a strip of paper under the boss's bar, the line on it, the time running out along its edge. */
final class OrderHud {
    private OrderHud() {}

    private static IndexNet.Order now;
    private static int age, over;

    static void show(IndexNet.Order o) {
        if (o.state() == IndexNet.Order.NEW) {
            now = o;
            age = over = 0;
        } else if (o.state() == IndexNet.Order.GONE) now = null;
        else if (now != null && now.kind() == o.kind()) {
            now = new IndexNet.Order(o.kind(), now.ticks(), o.state());
            over = 1;
        }
    }

    static void tick() {
        if (now == null || Minecraft.getInstance().isPaused()) return;
        age++;
        if (over > 0) over++;
        if (over > 34 || age > now.ticks() + 60 || Minecraft.getInstance().level == null) now = null;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (now == null || mc.options.hideGui || CinematicCamera.active()) return;
        float partial = delta.getGameTimeDeltaPartialTick(false), a = age + partial, in = Mth.clamp(a / 5, 0, 1), out = over > 0 ? Mth.clamp((34 - over - partial) / 10, 0, 1) : 1;
        Component text = Component.translatable("msg.projectminecraft.index.order" + now.kind());
        int state = now.state(), w = Math.max(150, mc.font.width(text) * 3 / 2 + 44), h = 28, alpha = (int) (255 * Math.min(in, out));
        if (alpha < 8) return;
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() / 2f, 40 + (1 - in) * -14 + (state == IndexNet.Order.FAILED && over < 10 ? Mth.sin(over * 3) * 2 : 0), 0);
        RenderSystem.enableBlend();
        int paper = (state == IndexNet.Order.FAILED ? 0x141826 : 0xEFECE4) | alpha << 24, ink = (state == IndexNet.Order.FAILED ? 0x8FC8F0 : 0x1C1D26) | alpha << 24, edge = (state == IndexNet.Order.FAILED ? 0x2A4C86 : 0xB9A05A) | alpha << 24;
        g.fill(-w / 2 - 1, -1, w / 2 + 1, h + 1, 0x101014 | alpha / 2 << 24);
        g.fill(-w / 2, 0, w / 2, h, paper);
        g.fill(-w / 2, 0, w / 2, 1, edge);
        g.fill(-w / 2, 0, -w / 2 + 2, h, edge);
        g.fill(w / 2 - 2, 0, w / 2, h, edge);
        float left = Mth.clamp(1 - a / Math.max(1, now.ticks()), 0, 1);
        g.fill(-w / 2, h - 3, w / 2, h, 0x30304A | alpha / 3 << 24);
        if (state == IndexNet.Order.NEW) g.fill(-w / 2, h - 3, (int) (-w / 2f + w * left), h, (left < 0.3f ? 0xD84A3A : 0x2E9BE0) | alpha << 24);
        g.pose().pushPose();
        g.pose().scale(1.5f, 1.5f, 1);
        g.drawString(mc.font, text, -mc.font.width(text) / 2, 5, ink, false);
        g.pose().popPose();
        if (state == IndexNet.Order.OBEYED) {
            float k = Mth.clamp((over + partial) / 4, 0, 1);
            g.flush();
            RenderSystem.enableBlend();
            g.pose().pushPose();
            g.pose().translate(w / 2f - 16, h / 2f, 0);
            g.pose().scale(2.2f - 1.2f * k, 2.2f - 1.2f * k, 1);
            g.setColor(1, 1, 1, alpha / 255f);
            g.blit(SlipScreen.STAMP, -18, -18, 36, 36, 0, 0, 192, 192, 192, 192);
            g.setColor(1, 1, 1, 1);
            g.pose().popPose();
        }
        g.pose().popPose();
    }
}
