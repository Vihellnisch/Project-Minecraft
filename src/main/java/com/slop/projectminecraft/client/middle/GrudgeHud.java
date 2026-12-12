package com.slop.projectminecraft.client.middle;

import com.slop.projectminecraft.network.MiddleGrudgePayload;
import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The Middle's grudge against you, beside your hotbar: the Book of Vengeance and five pips, lit as far as the grudge goes
 * (purple; pink and pulsing when Ricardo's due tonight; gold once you've settled with him). Hidden at 0.
 */
public final class GrudgeHud {
    private GrudgeHud() {}

    static int level;
    static boolean settled, pending;
    static ItemStack book;

    public static void receive(MiddleGrudgePayload p) {
        level = p.level();
        settled = p.settled();
        pending = p.pending();
    }

    /** Vendetta Marks Ricardo has on you (0 out of his fights). */
    public static int marks;

    public static void clear() {
        marks = 0;
        level = 0;
        settled = pending = false;
    }

    public static void render(GuiGraphics g, DeltaTracker t) {
        Minecraft mc = Minecraft.getInstance();
        if ((level <= 0 && marks <= 0) || mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
        if (book == null) book = new ItemStack(ModItems.BOOK_OF_VENGEANCE.get());
        int x = g.guiWidth() / 2 + 91 + 8, y = g.guiHeight() - 20;
        if (!mc.player.getOffhandItem().isEmpty() && mc.options.mainHand().get() == net.minecraft.world.entity.HumanoidArm.LEFT) x += 29;
        float age = mc.player.tickCount + t.getGameTimeDeltaPartialTick(true);
        g.renderFakeItem(book, x, y);
        int lit = settled ? 0xFFE0AE3E : pending ? pulse(age) : level >= 3 ? 0xFFD03CFF : 0xFF8A3AB8;
        for (int i = 0; i < 5; i++) {
            int px = x + 18 + i * 5, py = y + 6;
            g.fill(px - 1, py - 1, px + 4, py + 5, 0xC0100816);
            g.fill(px, py, px + 3, py + 4, i < level ? lit : 0xFF2A1A36);
        }
        if (marks > 0) {
            // Vendetta Marks: a red diamond and how many
            int mx = x + 46, my = y + 4;
            int c = marks >= 8 ? pulse(age) : 0xFFE0344A;
            for (int r = 0; r < 4; r++) {
                g.fill(mx + 3 - r, my + r, mx + 4 + r, my + r + 1, c);
                g.fill(mx + 3 - r, my + 7 - r, mx + 4 + r, my + 8 - r, c);
            }
            g.drawString(mc.font, "x" + marks, mx + 10, my, 0xFFFF8090, true);
        }
    }

    static int pulse(float age) {
        float k = 0.5f + 0.5f * Mth.sin(age * 0.25f);
        int r = (int) Mth.lerp(k, 0xB0, 0xFF), gr = (int) Mth.lerp(k, 0x30, 0x70), b = (int) Mth.lerp(k, 0xC0, 0xB8);
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }
}
