package com.slop.projectminecraft.client.abno;

import com.slop.projectminecraft.abno.ExtractorBlockEntity;
import com.slop.projectminecraft.network.ExtractorActionPayload;
import com.slop.projectminecraft.network.ExtractorStatePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.slop.projectminecraft.client.abno.WorkConsoleScreen.*;

/**
 * The Extraction machine's input hatch, in the work console's panel style: what's in the machine now (and how much of its
 * PE is pumped), and every E.G.O it can make with its materials (yours counted), its PE and whether it's unlocked. Load
 * puts that recipe's materials in; Cancel takes them back out (and the pumped PE goes back to the tanks).
 */
public class ExtractorScreen extends Screen {
    static final int W = 320, H = 246, ROWS = 4, ROW_H = 38;
    private ExtractorStatePayload s;
    private int scroll;

    public ExtractorScreen(ExtractorStatePayload s) {
        super(Component.literal("Extraction"));
        this.s = s;
    }

    public boolean shows(ExtractorStatePayload p) {
        return p.pos().equals(s.pos());
    }

    public void update(ExtractorStatePayload p) {
        s = p;
        scroll = Math.max(0, Math.min(scroll, s.rows().size() - ROWS));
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

    int[] row(int i) {
        return new int[]{left() + 6, top() + 66 + i * (ROW_H + 4), W - 12, ROW_H};
    }

    int[] btn(int i) {
        int[] r = row(i);
        return new int[]{r[0] + r[2] - 54, r[1] + 11, 48, 16};
    }

    int[] cancelBtn() {
        return new int[]{left() + W - 62, top() + 38, 54, 16};
    }

    boolean idle() {
        return s.state() == ExtractorBlockEntity.IDLE;
    }

    void click() {
        if (minecraft != null)
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            if (s.state() == ExtractorBlockEntity.LOADED && in(cancelBtn(), mx, my)) {
                click();
                PacketDistributor.sendToServer(new ExtractorActionPayload(s.pos(), ExtractorActionPayload.CANCEL, ""));
                return true;
            }
            for (int i = 0; i < ROWS && i + scroll < s.rows().size(); i++) {
                ExtractorStatePayload.Row r = s.rows().get(i + scroll);
                if (in(btn(i), mx, my) && idle() && r.lock().isEmpty()) {
                    click();
                    PacketDistributor.sendToServer(new ExtractorActionPayload(s.pos(), ExtractorActionPayload.LOAD, r.id().toString()));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Math.max(0, Math.min(scroll - (int) Math.signum(dy), s.rows().size() - ROWS));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x = left(), y = top();
        plate(g, x - 2, y - 2, W + 4, H + 4, 8, BRONZE, BRONZE_D);
        plate(g, x, y, W, H, 6, 0xFF2A1A0C, INK);
        g.fill(x + 6, y + 2, x + W - 2, y + 15, 0xFF120A04);
        hazard(g, x + 2, y + 15, W - 4, 4);
        plate(g, x + 6, y + 24, W - 12, 36, 5, BRONZE, 0xFF0A0604);
        for (int i = 0; i < ROWS && i + scroll < s.rows().size(); i++) {
            int[] r = row(i);
            plate(g, r[0], r[1], r[2], r[3], 5, BRONZE, 0xFF0A0604);
        }
    }

    String loadedName() {
        for (ExtractorStatePayload.Row r : s.rows()) if (r.id().toString().equals(s.loaded())) return r.result().getHoverName().getString();
        return "?";
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        int x = left(), y = top();
        g.drawString(font, "EXTRACTION", x + 10, y + 4, TITLE, true);
        String pe = "Tanks  " + s.pe() + " PE";
        g.drawString(font, pe, x + W - 8 - font.width(pe), y + 4, 0xFF7FE8C8, false);
        // the machine now
        String status, hint;
        int color;
        switch (s.state()) {
            case ExtractorBlockEntity.LOADED -> {
                status = "Loaded: " + loadedName();
                hint = "Hold the pump's lever to draw the PE in.";
                color = ORANGE;
            }
            case ExtractorBlockEntity.RUNNING -> {
                status = "Extracting: " + loadedName();
                hint = "The E.G.O is forming in the chamber.";
                color = 0xFF7FE8C8;
            }
            case ExtractorBlockEntity.DONE -> {
                status = "Ready: " + loadedName();
                hint = "Open the chamber and take it out.";
                color = GREEN;
            }
            default -> {
                status = "Empty";
                hint = "Choose an E.G.O and load its materials.";
                color = CREAM;
            }
        }
        g.drawString(font, status, x + 12, y + 29, color, false);
        g.drawString(font, hint, x + 12, y + 41, DIMTXT, false);
        if (s.state() == ExtractorBlockEntity.LOADED) {
            // the PE gauge
            int bx = x + 12, by = y + 52, bw = W - 90;
            g.fill(bx, by, bx + bw, by + 4, 0xFF10302A);
            g.fill(bx, by, bx + (int) (bw * (s.need() <= 0 ? 1 : Math.min(1, s.pumped() / (float) s.need()))), by + 4, 0xFF7FE8C8);
            String n = s.pumped() + " / " + s.need() + " PE";
            g.drawString(font, n, bx + bw - font.width(n), y + 41, 0xFF7FE8C8, false);
            int[] b = cancelBtn();
            boolean hover = in(b, mx, my);
            plate(g, b[0], b[1], b[2], b[3], 4, BRONZE, hover ? 0xFF2A1A08 : 0xFF0A0604);
            g.drawCenteredString(font, "Cancel", b[0] + b[2] / 2, b[1] + 4, RED);
        }
        // what it can make
        if (s.rows().isEmpty()) g.drawString(font, "No extraction recipes loaded.", x + 12, row(0)[1] + 6, RED, false);
        for (int i = 0; i < ROWS && i + scroll < s.rows().size(); i++) {
            ExtractorStatePayload.Row e = s.rows().get(i + scroll);
            int[] r = row(i);
            boolean open = e.lock().isEmpty();
            g.pose().pushPose();
            g.pose().translate(r[0] + 5, r[1] + 3, 0);
            g.pose().scale(2, 2, 1);
            g.renderItem(e.result(), 0, 0);
            g.pose().popPose();
            int tx = r[0] + 42;
            g.drawString(font, e.result().getHoverName(), tx, r[1] + 4, open ? 0xFFFFFFFF : 0xFF6A5A48, false);
            // the materials (yours counted) and the PE
            int ix = tx;
            for (int k = 0; k < e.inputs().size(); k++) {
                ItemStack in = e.inputs().get(k);
                g.renderItem(in, ix, r[1] + 16);
                String c = e.have().get(k) + "/" + in.getCount();
                g.drawString(font, c, ix + 17, r[1] + 21, e.have().get(k) >= in.getCount() ? CREAM : RED, false);
                if (mx >= ix && mx < ix + 16 && my >= r[1] + 16 && my < r[1] + 32) g.renderTooltip(font, in, mx, my);
                ix += 22 + font.width(c);
            }
            g.drawString(font, e.pe() + " PE", ix + 2, r[1] + 21, s.pe() >= e.pe() ? 0xFF7FE8C8 : 0xFF3A8A78, false);
            if (!open) g.drawString(font, e.lock(), tx + font.width(e.result().getHoverName()) + 8, r[1] + 4, RED, false);
            int[] b = btn(i);
            boolean can = idle() && open, hover = in(b, mx, my);
            plate(g, b[0], b[1], b[2], b[3], 4, can ? BRONZE : 0xFF3A2A18, hover && can ? 0xFF2A1A08 : 0xFF0A0604);
            g.drawCenteredString(font, "Load", b[0] + b[2] / 2, b[1] + 4, can ? TITLE : 0xFF4A4038);
            if (mx >= r[0] && mx < r[0] + 38 && my >= r[1] && my < r[1] + r[3]) g.renderTooltip(font, e.result(), mx, my);
        }
        if (s.rows().size() > ROWS) {
            String more = (scroll + 1) + "-" + Math.min(s.rows().size(), scroll + ROWS) + " of " + s.rows().size() + "  (scroll)";
            g.drawString(font, more, x + W - 8 - font.width(more), y + H - 11, DIMTXT, false);
        }
    }
}
