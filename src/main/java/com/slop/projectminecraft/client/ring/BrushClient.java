package com.slop.projectminecraft.client.ring;

import com.slop.projectminecraft.ring.Blood;
import com.slop.projectminecraft.ring.Ring;
import com.slop.projectminecraft.ring.RingNet;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** The Blood Brush in hand: its bloods beside the hotbar (the picked one raised), sneak-scroll to pick another, the tip's tint. */
public final class BrushClient {
    private BrushClient() {}

    /** A dry brush's bristles. */
    public static final int DRY = 0xD8D0BE;

    public static int tint(ItemStack stack) {
        Blood.Paint p = Blood.current(stack);
        return 0xFF000000 | (p == null ? DRY : p.rgb());
    }

    static void onScroll(InputEvent.MouseScrollingEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !mc.player.isShiftKeyDown() || e.getScrollDeltaY() == 0) return;
        ItemStack brush = mc.player.getMainHandItem();
        if (!brush.is(Ring.BLOOD_BRUSH.get()) || Blood.paints(brush).size() < 2) return;
        PacketDistributor.sendToServer(new RingNet.Select(e.getScrollDeltaY() > 0 ? -1 : 1));
        e.setCanceled(true);
    }

    static void render(GuiGraphics g, DeltaTracker t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        ItemStack brush = mc.player.getMainHandItem();
        if (!brush.is(Ring.BLOOD_BRUSH.get())) return;
        List<Blood.Paint> paints = Blood.paints(brush);
        int x = g.guiWidth() / 2 + 98, y = g.guiHeight() - 20;
        if (paints.isEmpty()) {
            g.drawString(mc.font, net.minecraft.network.chat.Component.translatable("item.projectminecraft.blood_brush.dry"), x, y + 5, 0xB0A090);
            return;
        }
        int sel = Blood.selected(brush);
        for (int i = 0; i < paints.size(); i++) {
            Blood.Paint p = paints.get(i);
            int sx = x + i * 12, sy = y + (i == sel ? -4 : 0);
            g.fill(sx - 1, sy - 1, sx + 11, sy + 17, i == sel ? 0xFFFFFFFF : 0xFF181818);
            g.fill(sx, sy, sx + 10, sy + 16, 0xFF303030);
            int h = Math.max(1, Math.round(16f * p.units() / Blood.CAP));
            g.fill(sx, sy + 16 - h, sx + 10, sy + 16, 0xFF000000 | p.rgb());
            if (p.vivid()) g.fill(sx + 4, sy + 1, sx + 6, sy + 3, 0xFFFFFFFF);
        }
        Blood.Paint cur = paints.get(sel);
        int temper = Blood.temper(cur.rgb());
        String mark = temper > 0 ? "Rouge" : temper < 0 ? "Bleu" : "";
        if (!mark.isEmpty()) g.drawString(mc.font, mark, x, y - 14, temper > 0 ? 0xE04848 : 0x5878E8);
    }
}
