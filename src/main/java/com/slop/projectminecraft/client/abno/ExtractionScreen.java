package com.slop.projectminecraft.client.abno;

import com.slop.projectminecraft.network.ExtractorStatePayload;
import com.slop.projectminecraft.network.TerminalBuyPayload;
import com.slop.projectminecraft.network.TerminalStatePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.slop.projectminecraft.client.abno.WorkConsoleScreen.*;

/**
 * The Extraction terminal, in the same panel style as the work console: every abnormality's display figure or egg, each with
 * what it needs (observation, or it beaten once) and what it costs (PE and its materials, with how many you have), and
 * Extract. A list that scrolls with the mouse wheel. Their E.G.O gear and weapons are made in the Extraction machine.
 */
public class ExtractionScreen extends Screen {
    static final int W = 320, ROW = 40, SHOWN = 4, TOP = 32, H = TOP + SHOWN * ROW + 30;
    private TerminalStatePayload s;
    private int scroll;

    public ExtractionScreen(TerminalStatePayload s) {
        super(Component.literal("Extraction"));
        this.s = s;
    }

    public boolean shows(TerminalStatePayload p) {
        return p.pos().equals(s.pos());
    }

    public void update(TerminalStatePayload p) {
        s = p;
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    int left() {
        return (width - W) / 2;
    }

    int top() {
        return (height - H) / 2;
    }

    int maxScroll() {
        return Math.max(0, s.rows().size() - SHOWN);
    }

    /** Row {@code i} of those shown (0..SHOWN-1). */
    int[] row(int i) {
        return new int[]{left() + 6, top() + TOP + i * ROW, W - 16, ROW - 4};
    }

    int[] btn(int i) {
        int[] r = row(i);
        return new int[]{r[0] + r[2] - 60, r[1] + 10, 54, 16};
    }

    static boolean affordable(ExtractorStatePayload.Row r, int pe) {
        return r.lock().isEmpty() && pe >= r.pe();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Mth.clamp(scroll - (int) Math.signum(dy), 0, maxScroll());
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0)
            for (int i = 0; i < SHOWN && scroll + i < s.rows().size(); i++)
                if (in(btn(i), mx, my) && affordable(s.rows().get(scroll + i), s.pe())) {
                    if (minecraft != null)
                        minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
                    PacketDistributor.sendToServer(new TerminalBuyPayload(s.pos(), scroll + i));
                    return true;
                }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x = left(), y = top();
        plate(g, x - 2, y - 2, W + 4, H + 4, 8, BRONZE, BRONZE_D);
        plate(g, x, y, W, H, 6, 0xFF2A1A0C, INK);
        g.fill(x + 6, y + 2, x + W - 2, y + 15, 0xFF120A04);
        hazard(g, x + 2, y + 15, W - 4, 4);
        for (int i = 0; i < SHOWN && scroll + i < s.rows().size(); i++) {
            int[] r = row(i);
            plate(g, r[0], r[1], r[2], r[3], 5, BRONZE, 0xFF0A0604);
        }
        // the scroll bar
        if (maxScroll() > 0) {
            int bx = x + W - 8, by = y + TOP, bh = SHOWN * ROW - 4;
            g.fill(bx, by, bx + 3, by + bh, 0xFF120A04);
            int kh = Math.max(12, bh * SHOWN / s.rows().size()), ky = by + (bh - kh) * scroll / maxScroll();
            g.fill(bx, ky, bx + 3, ky + kh, BRONZE);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        int x = left(), y = top();
        g.drawString(font, "EXTRACTION", x + 10, y + 4, TITLE, true);
        g.drawString(font, "DISPLAYS, EGGS & TOOLS", x + W - 8 - font.width("DISPLAYS, EGGS & TOOLS"), y + 4, DIMTXT, false);
        String pe = "Enkephalin  " + s.pe() + " PE";
        g.drawString(font, pe, x + W - 8 - font.width(pe), y + 21, 0xFF7FE8C8, false);
        if (s.rows().isEmpty()) g.drawString(font, "Nothing to extract here yet.", x + 10, y + TOP + 6, DIMTXT, false);
        ItemStack tip = ItemStack.EMPTY;
        for (int i = 0; i < SHOWN && scroll + i < s.rows().size(); i++) {
            ExtractorStatePayload.Row e = s.rows().get(scroll + i);
            int[] r = row(i);
            boolean open = e.lock().isEmpty();
            g.pose().pushPose();
            g.pose().translate(r[0] + 5, r[1] + 2, 0);
            g.pose().scale(2, 2, 1);
            g.renderItem(e.result(), 0, 0);
            g.pose().popPose();
            int tx = r[0] + 42, maxW = r[2] - 42 - 64;
            g.drawString(font, font.plainSubstrByWidth(e.result().getHoverName().getString(), maxW), tx, r[1] + 4, open ? 0xFFFFFFFF : 0xFF6A5A48, false);
            if (!open) g.drawString(font, font.plainSubstrByWidth("Locked: " + e.lock(), maxW), tx, r[1] + 15, RED, false);
            else {
                // what it costs: the PE, then each material (how many you have)
                StringBuilder cost = new StringBuilder(e.pe() + " PE");
                for (int k = 0; k < e.inputs().size(); k++)
                    cost.append("  ·  ").append(e.inputs().get(k).getCount()).append(" ").append(e.inputs().get(k).getHoverName().getString())
                            .append(" (").append(e.have().get(k)).append(")");
                g.drawString(font, font.plainSubstrByWidth(cost.toString(), maxW), tx, r[1] + 15, affordable(e, s.pe()) ? CREAM : DIMTXT, false);
            }
            g.drawString(font, s.pe() >= e.pe() || !open ? "" : "Not enough PE in the tanks", tx, r[1] + 25, RED, false);
            int[] b = btn(i);
            boolean can = affordable(e, s.pe()), hover = in(b, mx, my);
            plate(g, b[0], b[1], b[2], b[3], 4, can ? BRONZE : 0xFF3A2A18, hover && can ? 0xFF2A1A08 : 0xFF0A0604);
            g.drawCenteredString(font, "Extract", b[0] + b[2] / 2, b[1] + 4, can ? TITLE : 0xFF4A4038);
            if (in(r, mx, my) && mx < r[0] + 40) tip = e.result();
        }
        int iy = y + TOP + SHOWN * ROW + 2;
        g.drawString(font, "E.G.O gear and weapons are made in the Extraction machine,", x + 10, iy, CREAM, false);
        g.drawString(font, "through the door under the lit EXTRACTION sign.", x + 10, iy + 12, DIMTXT, false);
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mx, my);
    }
}
