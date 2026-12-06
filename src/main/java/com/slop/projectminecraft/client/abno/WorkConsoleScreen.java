package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.systems.RenderSystem;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.AbnoProfile;
import com.slop.projectminecraft.abno.WorkConsoleBlockEntity;
import com.slop.projectminecraft.client.ClientNet;
import com.slop.projectminecraft.network.ConsoleActionPayload;
import com.slop.projectminecraft.network.ConsoleStatePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * The work console's screen, laid out like a containment unit's panel: a black panel in a bronze frame with cut corners, the
 * name over a hazard stripe, his code and risk class, his portrait on white, the E-Box output and the work results (the
 * faces), its attack type, the Qliphoth counter, observation and Enkephalin; its works as big coloured icons (Instinct red,
 * Insight cream, Attachment blue or Freischutz's Request purple in its place, Repression teal) with their success rates once
 * observation shows them; the 15 boxes filling as you work; Talk and Suppress where the abnormality has them. Everything
 * specific to one abnormality comes from its {@link AbnoProfile}. The icons are this mod's own (tools/GenWorkPanel.java).
 */
public class WorkConsoleScreen extends Screen {
    static final ResourceLocation SHEET = ProjectMinecraft.id("textures/gui/work_panel.png");
    static final int W = 340, H = 214;
    static final int BRONZE = 0xFFA07040, BRONZE_D = 0xFF5A3A1E, INK = 0xF4060403, TITLE = 0xFFF0E090, ORANGE = 0xFFF09040, CREAM = 0xFFE8E2C4,
            HE = 0xFFF2DC3A, GREEN = 0xFF3FC23F, YELLOW = 0xFFE8D23A, RED = 0xFFD8383A, VIOLET = 0xFFC9A6E8, DIMTXT = 0xFF7A6A52, HOVER = 0xFF0F2A26;
    static final int SHEET_H = 160;

    private ConsoleStatePayload s;
    private int cooldown;
    private net.minecraft.world.entity.Entity portrait;

    AbnoProfile profile() {
        return AbnoProfile.get(s.abno());
    }

    public WorkConsoleScreen(ConsoleStatePayload s) {
        super(Component.literal("Work Console"));
        this.s = s;
        this.cooldown = s.cooldown();
    }

    public boolean shows(ConsoleStatePayload p) {
        return p.pos().equals(s.pos());
    }

    public void update(ConsoleStatePayload p) {
        s = p;
        cooldown = p.cooldown();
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

    boolean free() {
        return s.state() == WorkConsoleBlockEntity.CONTAINED && s.work() == 0 && cooldown <= 0;
    }

    /** Whether work i can be chosen now. */
    boolean open(int i) {
        return free();
    }

    // the clickable places: the four work cells, Talk, Suppress
    int[] cell(int i) {
        int x = left() + 222 + (i % 2) * 58, y = top() + 24 + (i / 2) * 76;
        return new int[]{x, y, 56, 74};
    }

    int[] talkBtn() {
        return new int[]{left() + 222, top() + H - 22, 56, 16};
    }

    int[] suppressBtn() {
        return new int[]{left() + 280, top() + H - 22, 56, 16};
    }

    static boolean in(int[] r, double mx, double my) {
        return mx >= r[0] && my >= r[1] && mx < r[0] + r[2] && my < r[1] + r[3];
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            AbnoProfile.Work[] works = profile().works;
            for (int i = 0; i < works.length && i < 4; i++)
                if (in(cell(i), mx, my) && open(i)) {
                    click();
                    send(works[i].action());
                    return true;
                }
            if (profile().hasTalk() && in(talkBtn(), mx, my)) {
                click();
                send(WorkConsoleBlockEntity.TALK);
                return true;
            }
            if (profile().hasSuppress() && in(suppressBtn(), mx, my) && free()) {
                click();
                send(WorkConsoleBlockEntity.SUPPRESS);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    void click() {
        if (minecraft != null)
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    void send(byte action) {
        PacketDistributor.sendToServer(new ConsoleActionPayload(s.pos(), action));
    }

    @Override
    public void tick() {
        if (cooldown > 0) cooldown--;
    }

    // ------------------------------------------------------------------ drawing

    /** A box with its top-left corner cut, a thin bronze edge. */
    public static void plate(GuiGraphics g, int x, int y, int w, int h, int cut, int edge, int fill) {
        for (int i = 0; i < h; i++) {
            int inset = Math.max(0, cut - i);
            g.fill(x + inset, y + i, x + w, y + i + 1, edge);
            if (i > 0 && i < h - 1) g.fill(x + inset + 1, y + i, x + w - 1, y + i + 1, fill);
        }
    }

    public static void hazard(GuiGraphics g, int x, int y, int w, int h) {
        for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) g.fill(x + i, y + j, x + i + 1, y + j + 1, ((i + j) % 10) < 5 ? 0xFFE8902F : 0xFF0A0604);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x = left(), y = top();
        // the frame: bronze, cut corners top-left and bottom-right
        plate(g, x - 2, y - 2, W + 4, H + 4, 8, BRONZE, BRONZE_D);
        plate(g, x, y, W, H, 6, 0xFF2A1A0C, INK);
        // the title bar and its hazard stripe
        g.fill(x + 6, y + 2, x + W - 2, y + 15, 0xFF120A04);
        hazard(g, x + 2, y + 15, W - 4, 4);
        // the left: code and risk, the portrait on white, its frame
        plate(g, x + 4, y + 22, 144, 116, 5, BRONZE, 0xFF0A0604);
        g.fill(x + 9, y + 35, x + 143, y + 134, 0xFFF2F0EA);
        // the middle: E-Box output, the work results
        plate(g, x + 152, y + 22, 66, 44, 6, BRONZE, 0xFF0A0604);
        plate(g, x + 152, y + 68, 66, 70, 6, BRONZE, 0xFF0A0604);
        // the attack type row, the readouts under it
        plate(g, x + 4, y + 141, 214, 16, 3, BRONZE, 0xFF0A0604);
        // the works
        plate(g, x + 220, y + 22, 118, 156, 6, BRONZE, 0xFF030303);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        int x = left(), y = top();
        AbnoProfile prof = profile();
        AbnoProfile.Work[] works = prof.works;
        g.drawString(font, prof.name, x + 10, y + 4, TITLE, true);
        g.drawString(font, prof.subtitle, x + W - 8 - font.width(prof.subtitle), y + 4, DIMTXT, false);
        // code and risk
        g.drawString(font, prof.code, x + 12, y + 25, ORANGE, false);
        g.drawString(font, prof.risk, x + 140 - font.width(prof.risk), y + 25, prof.riskColor, true);
        // the portrait, or the egg
        if (s.state() == WorkConsoleBlockEntity.EGG) {
            g.drawCenteredString(font, "- EGG -", x + 76, y + 70, 0xFF8A6A30);
            g.drawCenteredString(font, "reforms in " + WorkConsoleScreenTime.time(s.reform()), x + 76, y + 86, 0xFF5A4A30);
        } else if (minecraft != null && minecraft.level != null) {
            if (portrait == null || portrait.getType() != prof.portrait().get()) portrait = prof.portrait().get().create(minecraft.level);
            if (portrait instanceof net.minecraft.world.entity.LivingEntity living) {
                g.enableScissor(x + 9, y + 35, x + 143, y + 134);
                InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 9, y + 35, x + 143, y + 160, (int) prof.portraitScale(), 0.0625f, mx, my, living);
                g.disableScissor();
            }
        }
        // E-Box output
        g.drawCenteredString(font, "E-Box", x + 185, y + 26, CREAM);
        g.drawCenteredString(font, "Output", x + 185, y + 35, CREAM);
        g.pose().pushPose();
        g.pose().translate(x + 185, y + 46, 0);
        g.pose().scale(2, 2, 1);
        g.drawCenteredString(font, String.valueOf(WorkConsoleBlockEntity.BOXES), 0, 0, ORANGE);
        g.pose().popPose();
        // the work results: the faces and their box counts
        g.drawCenteredString(font, "Work Result", x + 185, y + 72, CREAM);
        String[] ranges = {"12 - 15", "7 - 11", "0 - 6"};
        int[] colors = {GREEN, YELLOW, RED};
        RenderSystem.enableBlend();
        for (int i = 0; i < 3; i++) {
            int ry = y + 84 + i * 17;
            boolean lit = s.result() == 2 - i && s.work() == 0;
            if (lit) g.fill(x + 156, ry - 2, x + 215, ry + 14, 0xFF1E1408);
            g.blit(SHEET, x + 158, ry, 12, 12, i * 16, 64, 16, 16, 256, SHEET_H);
            g.drawString(font, ranges[i], x + 176, ry + 2, colors[i], false);
        }
        // attack type, Qliphoth
        g.drawString(font, "Attack Type", x + 9, y + 145, CREAM, false);
        g.blit(SHEET, x + 72, y + 143, 11, 11, prof.attackIconU, 64, 16, 16, 256, SHEET_H);
        g.drawString(font, prof.attack, x + 86, y + 145, prof.attackColor, false);
        g.drawString(font, prof.attackRange, x + 130, y + 145, DIMTXT, false);
        g.drawString(font, "Qliphoth", x + 152, y + 162, CREAM, false);
        for (int i = 0; i < prof.maxQliphoth; i++) g.fill(x + 196 + i * 8, y + 162, x + 202 + i * 8, y + 170, i < s.qliphoth() ? ORANGE : 0xFF3A2010);
        if (prof.maxQliphoth == 0) g.drawString(font, "X", x + 198, y + 162, DIMTXT, false);   // no counter: it never breaches
        // readouts
        g.drawString(font, "Observation  Lv " + s.observation(), x + 8, y + 162, CREAM, false);
        g.drawString(font, "(" + s.works() + ")", x + 12 + font.width("Observation  Lv " + s.observation()), y + 162, DIMTXT, false);
        g.drawString(font, "Enkephalin  " + ClientNet.pe + " / " + ClientNet.peCapacity, x + 8, y + 174, 0xFF7FE8C8, false);
        // the works: four icons, the rate under each
        for (int i = 0; i < works.length && i < 4; i++) {
            AbnoProfile.Work wk = works[i];
            int[] c = cell(i);
            boolean on = open(i), hover = in(c, mx, my);
            if (hover && on) g.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], HOVER);
            boolean doing = s.work() == wk.action();
            if (doing) g.renderOutline(c[0], c[1], c[2], c[3], wk.color());
            float k = on || doing ? 1f : 0.32f;
            g.setColor(k, k, k, 1f);
            g.blit(SHEET, c[0] + 6, c[1] + 4, 44, 44, wk.iconU(), wk.iconV(), 64, 64, 256, SHEET_H);
            g.setColor(1, 1, 1, 1);
            int col = on || doing ? (s.confess() ? 0xFFF0C850 : wk.color()) : 0xFF4A4038;
            g.drawCenteredString(font, s.confess() ? "Confess" : wk.name(), c[0] + c[2] / 2, c[1] + 51, col);
            String rate = s.confess() ? "100%" : wk.action() == WorkConsoleBlockEntity.REQUEST ? Math.max(10, ClientNet.pe / 10) + " PE"
                    : s.observation() >= wk.reveal() ? Math.round(prof.rateFor(wk.action(), s.observation(), minecraft.player == null ? 0 : minecraft.player.experienceLevel) * 100) + "%" : "??%";
            g.drawCenteredString(font, rate, c[0] + c[2] / 2, c[1] + 62, on ? CREAM : 0xFF4A4038);
        }
        // the boxes and the status line
        for (int i = 0; i < WorkConsoleBlockEntity.BOXES; i++) {
            int bx = x + 8 + i * 8, by = y + 188;
            boolean done = i < s.boxes(), good = (s.mask() >> i & 1) != 0;
            g.fill(bx, by, bx + 6, by + 6, done ? (good ? GREEN : RED) : 0xFF2A1E12);
        }
        String status;
        int color = CREAM;
        if (s.state() == WorkConsoleBlockEntity.EGG) status = "He lies in his egg.";
        else if (s.work() == -2) {
            status = "Someone else is working.";
            color = YELLOW;
        } else if (s.work() > 0) status = "Working " + s.boxes() + "/" + WorkConsoleBlockEntity.BOXES + " - stay close";
        else if (s.result() >= 0) {
            String[] names = {"Bad", "Normal", "Good"};
            status = names[s.result()] + "  " + s.successes() + "/15  +" + s.lastPe() + " PE" + (cooldown > 0 ? "  (" + (cooldown + 19) / 20 + "s)" : "");
            color = s.result() == 2 ? GREEN : s.result() == 1 ? YELLOW : RED;
        } else if (cooldown > 0) status = "Cooling down  " + (cooldown + 19) / 20 + "s";
        else status = "Ready. Choose a work.";
        g.drawString(font, status, x + 8, y + 199, color, false);
        // Talk and Suppress
        if (prof.hasTalk()) button(g, talkBtn(), "Talk", true, in(talkBtn(), mx, my));
        if (prof.hasSuppress()) {
            button(g, suppressBtn(), "Suppress", free(), in(suppressBtn(), mx, my));
            if (in(suppressBtn(), mx, my)) g.renderComponentTooltip(font, prof.hasTalk() ? List.of(Component.literal("Fight him in his unit."), Component.literal("Press twice."))
                    : List.of(Component.literal("Let it breach on purpose,"), Component.literal("then suppress it for PE and materials."), Component.literal("Press twice.")), mx, my);
        }
        for (int i = 0; i < works.length && i < 4; i++) {
            String[] tip = prof.workTooltip(works[i].action(), s.observation());
            if (tip != null && in(cell(i), mx, my)) {
                List<Component> lines = new java.util.ArrayList<>();
                for (String t : tip) lines.add(Component.literal(t));
                g.renderComponentTooltip(font, lines, mx, my);
            }
        }
    }

    void button(GuiGraphics g, int[] r, String label, boolean on, boolean hover) {
        plate(g, r[0], r[1], r[2], r[3], 4, on ? BRONZE : 0xFF3A2A18, hover && on ? 0xFF2A1A08 : 0xFF0A0604);
        g.drawCenteredString(font, label, r[0] + r[2] / 2, r[1] + 4, on ? TITLE : 0xFF4A4038);
    }
}

/** Time left as days and hours (in-game). */
final class WorkConsoleScreenTime {
    private WorkConsoleScreenTime() {}

    static String time(int ticks) {
        int s = ticks / 20, d = s / 1200, h = (s % 1200) / 50;
        return d > 0 ? d + "d " + h + "h" : s / 60 + "m " + s % 60 + "s";
    }
}
