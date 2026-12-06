package com.slop.projectminecraft.client.ruins;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.AbnoProfile;
import com.slop.projectminecraft.network.PcActionPayload;
import com.slop.projectminecraft.network.PcStatePayload;
import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ruins.Facility;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import static com.slop.projectminecraft.client.abno.WorkConsoleScreen.hazard;
import static com.slop.projectminecraft.client.abno.WorkConsoleScreen.plate;

/**
 * LC-OS, the facility PC's screen: a beige monitor showing L Corp's own interface (the work console's look: warm black,
 * bronze frames with cut corners, orange and cream, hazard stripes). It boots, then shows a desktop of folders: the
 * abnormalities' files (an encyclopedia card, then tabs that unlock with observation, as in LobCorp), the work manual,
 * E.G.O, the upgrades panel (bought with the world's PE), logs, the facility's status and the cell cameras. All the text is
 * lang (os.projectminecraft.*). The server sends a fresh state every two seconds while it's open.
 */
public class PcScreen extends Screen {
    static final int W = 420, H = 256, BEZEL = 10, BAR = 14;
    static final int CASE = 0xFFD9CDA6, CASE_D = 0xFF9C8F6A, CASE_L = 0xFFF0E6C4, GLASS = 0xFF0B0805;
    // the work console's palette
    static final int BRONZE = 0xFFA07040, BRONZE_D = 0xFF5A3A1E, PANEL = 0xFF120C07, TITLE = 0xFFF0E090, ORANGE = 0xFFF09040,
            CREAM = 0xFFE8E2C4, DIM = 0xFF8C7C62, FAINT = 0xFF2A1C10, RED = 0xFFE0483A, RED_T = 0xFFFF8070, TEAL = 0xFF7FE8C8,
            WHITE = 0xFFFFF8E8, SEL = 0xFF4A2C12, GREEN = 0xFF7CE07C;
    static final String[] FOLDERS = {"abnos", "manual", "ego", "upgrades", "logs", "facility", "cams"};
    static final int CAMS = 6;
    static final String[] MANUAL = {"works", "results", "qliphoth", "observation", "breaches", "extraction", "requests", "tap"};
    static final String[] LOGS = {"live", "memo", "incident", "notice", "note"};
    static final int BOOT_TICKS = 34;
    static final int CARD = 50, TABS = 14;

    private PcStatePayload s;
    private int ticks, folder = -1, file, tab, scroll, fileTicks, sinceSync, layY, docH, facH;
    private List<Line> doc = List.of();

    /** One laid-out line: its text, colour and indent, its place (y, height), and what's drawn with it. */
    static final class Line {
        FormattedCharSequence text = FormattedCharSequence.EMPTY;
        int color, x, y, h, bar, rw;
        boolean dot, rule;
        AbnoProfile.Work work;
        float rate;
        boolean seen;
    }

    public PcScreen(PcStatePayload s) {
        super(Component.literal("LC-OS"));
        this.s = s;
    }

    public boolean shows(PcStatePayload p) {
        return p.pos().equals(s.pos());
    }

    public void update(PcStatePayload p) {
        s = p;
        if (folder >= 0 && folder != CAMS) rebuild(false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ layout

    int sx() {
        return (width - W) / 2 + BEZEL;
    }

    int sy() {
        return (height - H) / 2 + BEZEL;
    }

    int sw() {
        return W - BEZEL * 2;
    }

    int sh() {
        return H - BEZEL * 2 - 6;
    }

    /** The open window: x, y, w, h (inside the screen, above the taskbar). */
    int[] win() {
        return new int[]{sx() + 6, sy() + 5, sw() - 12, sh() - BAR - 10};
    }

    boolean hasList() {
        return folder == 0 || folder == 1 || folder == 2 || folder == 4;
    }

    int[] list() {
        int[] w = win();
        return new int[]{w[0] + 3, w[1] + 18, 112, w[3] - 21};
    }

    int[] pane() {
        int[] w = win();
        int x = hasList() ? w[0] + 119 : w[0] + 4;
        return new int[]{x, w[1] + 18, w[0] + w[2] - 4 - x, w[3] - 21};
    }

    /** The card (and tabs) over an abnormality's file: its height. */
    int head() {
        if (folder == 0 && known(abno(file))) return CARD + 2 + TABS + 2;
        return folder == 0 || folder == 2 ? CARD + 4 : 0;
    }

    /** The scrolling part of the pane, under the card. */
    int[] body() {
        int[] p = pane();
        int h = head();
        return new int[]{p[0], p[1] + h, p[2], p[3] - h};
    }

    int[] closeBtn() {
        int[] w = win();
        return new int[]{w[0] + w[2] - 14, w[1] + 2, 11, 10};
    }

    int[] icon(int i) {
        return new int[]{sx() + 18 + (i % 4) * 96, sy() + 20 + (i / 4) * 62, 76, 48};
    }

    int[] recallBtn() {
        return new int[]{sx() + sw() - 132, sy() + sh() - BAR + 2, 48, BAR - 4};
    }

    static boolean in(int[] r, double mx, double my) {
        return mx >= r[0] && my >= r[1] && mx < r[0] + r[2] && my < r[1] + r[3];
    }

    // ------------------------------------------------------------------ the documents

    int files() {
        return switch (folder) {
            case 0, 2 -> Facility.ABNOS.length;
            case 1 -> MANUAL.length;
            case 4 -> LOGS.length;
            default -> 0;
        };
    }

    PcStatePayload.Abno abno(int i) {
        String id = Facility.ABNOS[Mth.clamp(i, 0, Facility.ABNOS.length - 1)];
        for (PcStatePayload.Abno a : s.abnos()) if (a.id().equals(id)) return a;
        return new PcStatePayload.Abno(id, 0, 0, false, (byte) 0, 0, 0, null, null);
    }

    /** Met out in the world, with no unit: the Siltcurrent at its reef, Der Fluchschütze at his war front, the toad in its cave. */
    static boolean field(String id) {
        return id.equals("siltcurrent") || id.equals("fluchschutze") || id.equals("blubbering_toad");
    }

    static boolean tool(String id) {
        return id.equals("old_faith") || id.equals("backward_clock");
    }

    /** Whether the facility knows this one at all (worked with, beaten, a tool used). */
    static boolean known(PcStatePayload.Abno a) {
        return a.works() > 0 || a.beaten();
    }

    /** How far its file is open: observation for those in units, everything once beaten (the Siltcurrent) or used (tools). */
    static int clearance(PcStatePayload.Abno a) {
        if (tool(a.id()) || field(a.id())) return known(a) ? 4 : 0;
        return a.beaten() ? Math.max(a.obs(), 3) : a.obs();
    }

    static String t(String key, Object... args) {
        return I18n.get("os.projectminecraft." + key, args);
    }

    String fileName(int i) {
        return switch (folder) {
            case 0, 2 -> known(abno(i)) ? shortName(Facility.ABNOS[i]) : "???";
            case 1 -> t("manual." + MANUAL[i] + ".title");
            case 4 -> t("log." + LOGS[i] + ".title");
            default -> "";
        };
    }

    /** A name short enough for the file list (the full one is in the file). */
    static String shortName(String id) {
        String k = "os.projectminecraft.abno." + id + ".short";
        return I18n.exists(k) ? I18n.get(k) : t("abno." + id + ".name");
    }

    /** The risk class's colour, as LobCorp has them. */
    static int riskColor(String risk) {
        return switch (risk) {
            case "ZAYIN" -> 0xFF5CC85A;
            case "TETH" -> 0xFF3A8EE8;
            case "HE" -> 0xFFF2DC3A;
            case "WAW" -> 0xFF9A6AE8;
            case "ALEPH" -> 0xFFD8323A;
            default -> 0xFF6A5A48;
        };
    }

    /** What stands in for its portrait: its display figure or egg, or a tool's portable copy. */
    static ItemStack portrait(String id) {
        String item = switch (id) {
            case "onesin" -> "one_sin_display";
            case "scorched" -> "scorched_girl_display";
            case "freischutz" -> "freischutz_egg_display";
            case "dreaming" -> "dreaming_current_display";
            case "mountain" -> "mountain_display";
            case "siltcurrent" -> "siltcurrent_display";
            case "fluchschutze" -> "fluchschutze_egg_display";
            case "blubbering_toad" -> "blubbering_toad_egg_display";
            case "old_faith" -> "old_faith_and_promise_portable";
            case "backward_clock" -> "backward_clock_portable";
            default -> "";
        };
        return item.isEmpty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(ProjectMinecraft.id(item)));
    }

    /** The sections this abnormality's file has (indices into SECTIONS). */
    List<Integer> sections() {
        List<Integer> out = new ArrayList<>();
        String id = abno(file).id();
        for (int k = 0; k < SECTIONS.length; k++) if (I18n.exists("os.projectminecraft.abno." + id + "." + SECTIONS[k])) out.add(k);
        return out;
    }

    /** The tabs under the card: x, y, w, h and the section for each section in {@link #sections}. */
    List<int[]> tabRects() {
        List<int[]> out = new ArrayList<>();
        int[] p = pane();
        int x = p[0] + 2, y = p[1] + CARD + 3;
        for (int k : sections()) {
            int w = font.width(t("tab." + SECTIONS[k])) + 12;
            out.add(new int[]{x, y, w, TABS - 1, k});
            x += w + 2;
        }
        return out;
    }

    void open(int f) {
        if (f == CAMS) {
            enterCams();
            return;
        }
        folder = f;
        file = 0;
        tab = 0;
        scroll = 0;
        play(ModSounds.PC_OPEN.get(), 1.0f);
        rebuild(true);
    }

    /** Lays the open file out as lines; {@code fresh} restarts the typing. */
    void rebuild(boolean fresh) {
        if (fresh) {
            fileTicks = 0;
            scroll = 0;
        }
        List<Line> out = new ArrayList<>();
        layY = 0;
        int w = body()[2] - 12;
        switch (folder) {
            case 0 -> abnoFile(out, w);
            case 1 -> text(out, t("manual." + MANUAL[file] + ".body"), w);
            case 2 -> egoFile(out, w);
            case 4 -> logFile(out, w);
            default -> {
            }
        }
        doc = out;
        docH = layY;
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    Line add(List<Line> out, FormattedCharSequence text, int color, int x, int h) {
        Line l = new Line();
        l.text = text;
        l.color = color;
        l.x = x;
        l.y = layY;
        l.h = h;
        layY += h;
        out.add(l);
        return l;
    }

    List<FormattedCharSequence> wrap(String s, int w) {
        return font.split(Component.literal(s), Math.max(20, w));
    }

    /**
     * Text with one mark per paragraph: "#" a heading (with a rule under it), "!" a warning and ">" a note (both set off
     * by a bar at the left), "-" a bullet (a hanging indent: wrapped lines stay under the text, not the dot). Paragraphs
     * are spaced apart so nothing runs into the line before it.
     */
    void text(List<Line> out, String body, int w) {
        for (String para : body.split("\n")) {
            String p = para.strip();
            if (p.isEmpty()) {
                layY += 5;
                continue;
            }
            char m = p.charAt(0);
            String rest = p.substring(1).strip();
            switch (m) {
                case '#' -> {
                    if (layY > 0) layY += 5;
                    Line last = null;
                    for (FormattedCharSequence l : wrap(rest, w)) last = add(out, l, TITLE, 0, 10);
                    if (last != null) {
                        last.rule = true;
                        last.rw = w;
                    }
                    layY += 4;
                }
                case '!', '>' -> {
                    for (FormattedCharSequence l : wrap(rest, w - 8)) add(out, l, m == '!' ? RED_T : DIM, 8, 10).bar = m == '!' ? RED : BRONZE_D;
                    layY += 4;
                }
                case '-' -> {
                    boolean first = true;
                    for (FormattedCharSequence l : wrap(rest, w - 9)) {
                        add(out, l, CREAM, 9, 10).dot = first;
                        first = false;
                    }
                    layY += 2;
                }
                default -> {
                    for (FormattedCharSequence l : wrap(p, w)) add(out, l, CREAM, 0, 10);
                    layY += 4;
                }
            }
        }
    }

    static final String[] SECTIONS = {"what", "work", "materials", "qliphoth", "suppression", "notes"};
    /** The observation level each section opens at. */
    static final int[] GATES = {0, 1, 1, 2, 3, 4};

    void abnoFile(List<Line> out, int w) {
        PcStatePayload.Abno a = abno(file);
        String id = a.id();
        if (!known(a)) {
            text(out, "!" + t("unknown"), w);
            text(out, ">" + t(tool(id) ? "unknown.tool" : field(id) ? "unknown." + id : "unknown.unit"), w);
            return;
        }
        List<Integer> secs = sections();
        if (secs.isEmpty()) return;
        if (!secs.contains(tab)) tab = secs.get(0);
        int k = tab;
        text(out, "#" + t("section." + SECTIONS[k]), w);
        if (clearance(a) < GATES[k]) {
            text(out, "!" + t("redacted", GATES[k]), w);
            return;
        }
        text(out, t("abno." + id + "." + SECTIONS[k]), w);
        // the work tab ends with each work's success rate, shown once its observation level is reached
        AbnoProfile prof = tool(id) || field(id) ? null : AbnoProfile.get(id);
        if (SECTIONS[k].equals("work") && prof != null) {
            text(out, "#" + t("card.rates"), w);
            int xp = minecraft == null || minecraft.player == null ? 0 : minecraft.player.experienceLevel;
            for (AbnoProfile.Work wk : prof.works) {
                Line l = add(out, FormattedCharSequence.EMPTY, CREAM, 0, 13);
                l.work = wk;
                l.seen = a.obs() >= wk.reveal();
                l.rate = prof.rateFor(wk.action(), a.obs(), xp);
                l.rw = w;
            }
        }
    }

    static String rateWord(float r) {
        String k = r <= 0 ? "none" : r >= 0.7f ? "very_high" : r >= 0.55f ? "high" : r >= 0.4f ? "common" : r >= 0.25f ? "low" : "very_low";
        return t("rate." + k);
    }

    void egoFile(List<Line> out, int w) {
        PcStatePayload.Abno a = abno(file);
        if (!known(a)) {
            text(out, "!" + t("unknown"), w);
            return;
        }
        int need = tool(a.id()) || field(a.id()) ? 0 : 2;
        if (clearance(a) < need) {
            text(out, "!" + t("redacted", need), w);
            return;
        }
        text(out, t("ego." + a.id()), w);
    }

    void logFile(List<Line> out, int w) {
        if (LOGS[file].equals("live")) {
            text(out, "#" + t("log.live.title"), w);
            if (s.log().isEmpty()) text(out, ">" + t("log.live.empty"), w);
            for (int i = s.log().size() - 1; i >= 0; i--) text(out, "- " + s.log().get(i), w);
            return;
        }
        text(out, t("log." + LOGS[file] + ".body"), w);
    }

    static final int ROW = 36;

    /** For the scrolling panes: the text's lines, the upgrades' rows, the facility page. */
    int contentHeight() {
        if (folder == 3) return Facility.UPGRADES.size() * ROW + 4;
        if (folder == 5) return facH;
        return docH + 8;
    }

    int maxScroll() {
        return Math.max(0, contentHeight() - body()[3] + 4);
    }

    // ------------------------------------------------------------------ input

    void play(SoundEvent e, float pitch) {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, 0.6f));
    }

    void send(byte action, int arg) {
        PacketDistributor.sendToServer(new PcActionPayload(s.pos(), action, arg));
    }

    int[] buyBtn(int i) {
        int[] p = pane();
        return new int[]{p[0] + p[2] - 58, p[1] + 2 + i * ROW - scroll + 19, 48, 12};
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || ticks < BOOT_TICKS) return super.mouseClicked(mx, my, button);
        if (owned("emergency_recall") && in(recallBtn(), mx, my)) {
            play(ModSounds.PC_KEY.get(), 1.0f);
            send(Facility.RECALL, 0);
            return true;
        }
        if (folder == CAMS) {
            for (int k = 0; k < 3; k++)
                if (in(camBtn(k), mx, my)) {
                    play(ModSounds.PC_KEY.get(), 1.0f);
                    if (k == 0) switchCam(-1);
                    else if (k == 1) switchCam(1);
                    else exitCams();
                    return true;
                }
            return true;
        }
        if (folder < 0) {
            for (int i = 0; i < FOLDERS.length; i++)
                if (in(icon(i), mx, my)) {
                    open(i);
                    return true;
                }
            return super.mouseClicked(mx, my, button);
        }
        if (in(closeBtn(), mx, my)) {
            folder = -1;
            play(ModSounds.PC_KEY.get(), 0.8f);
            return true;
        }
        if (hasList()) {
            int[] l = list();
            for (int i = 0; i < files(); i++) {
                int[] r = {l[0], l[1] + 3 + i * 12, l[2], 11};
                if (in(r, mx, my)) {
                    file = i;
                    tab = 0;
                    play(ModSounds.PC_KEY.get(), 1.1f);
                    rebuild(true);
                    return true;
                }
            }
        }
        if (folder == 0 && known(abno(file)))
            for (int[] r : tabRects())
                if (in(r, mx, my)) {
                    if (tab != r[4]) {
                        tab = r[4];
                        play(ModSounds.PC_KEY.get(), clearance(abno(file)) < GATES[tab] ? 0.7f : 1.2f);
                        rebuild(true);
                    }
                    return true;
                }
        if (folder == 3) {
            int[] p = pane();
            for (int i = 0; i < Facility.UPGRADES.size(); i++) {
                int[] b = buyBtn(i);
                if (b[1] >= p[1] && b[1] + b[3] <= p[1] + p[3] && in(b, mx, my)) {
                    int cost = s.costs().get(i);
                    if (cost >= 0 && s.pe() >= cost) {
                        play(ModSounds.PC_KEY.get(), 1.0f);
                        send(Facility.BUY, i);
                    } else play(ModSounds.PC_DENY.get(), 1.0f);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    boolean owned(String id) {
        for (int i = 0; i < Facility.UPGRADES.size(); i++)
            if (Facility.UPGRADES.get(i).id().equals(id)) return i < s.levels().size() && s.levels().get(i) > 0;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (folder == CAMS) switchCam(dy > 0 ? -1 : 1);
        else if (folder >= 0) scroll = Mth.clamp(scroll - (int) Math.signum(dy) * 20, 0, maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (folder == CAMS) {
            if (key == GLFW.GLFW_KEY_ESCAPE) exitCams();
            else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_A) switchCam(-1);
            else if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_D) switchCam(1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && folder >= 0) {
            folder = -1;
            play(ModSounds.PC_KEY.get(), 0.8f);
            return true;
        }
        if (folder >= 0 && (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP)) {
            scroll = Mth.clamp(scroll + (key == GLFW.GLFW_KEY_DOWN ? 10 : -10), 0, maxScroll());
            return true;
        }
        // left and right step through an abnormality's tabs
        if (folder == 0 && known(abno(file)) && (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT)) {
            List<Integer> secs = sections();
            if (!secs.isEmpty()) {
                int i = Math.floorMod(secs.indexOf(tab) + (key == GLFW.GLFW_KEY_RIGHT ? 1 : -1), secs.size());
                tab = secs.get(i);
                play(ModSounds.PC_KEY.get(), 1.2f);
                rebuild(true);
            }
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void tick() {
        ticks++;
        fileTicks++;
        if (ticks == BOOT_TICKS) play(ModSounds.PC_OPEN.get(), 0.7f);
        if (folder == CAMS) aimCam();
        if (++sinceSync >= 40) {
            sinceSync = 0;
            send(Facility.REFRESH, 0);
        }
        if (minecraft != null && minecraft.player != null && minecraft.player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(s.pos())) > 64) onClose();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        if (folder == CAMS) return;   // the world shows through: it's the camera's view
        super.renderBackground(g, mx, my, partial);
        int x = (width - W) / 2, y = (height - H) / 2;
        // the beige case: a bevel, the screen's recess, a badge and two knobs under it
        g.fill(x, y, x + W, y + H, CASE_D);
        g.fill(x + 1, y + 1, x + W - 1, y + H - 1, CASE);
        g.fill(x + 1, y + 1, x + W - 1, y + 2, CASE_L);
        g.fill(x + 1, y + 1, x + 2, y + H - 1, CASE_L);
        g.fill(sx() - 3, sy() - 3, sx() + sw() + 3, sy() + sh() + 3, 0xFF6E6449);
        g.fill(sx() - 2, sy() - 2, sx() + sw() + 2, sy() + sh() + 2, 0xFF1A1A14);
        g.fill(sx(), sy(), sx() + sw(), sy() + sh(), GLASS);
        int by = y + H - 9;
        g.drawString(font, "L CORP", x + 12, by - 1, 0xFF6E6449, false);
        g.fill(x + W - 40, by, x + W - 34, by + 5, 0xFF6E6449);
        g.fill(x + W - 28, by, x + W - 22, by + 5, 0xFF6E6449);
        g.fill(x + W - 16, by + 1, x + W - 13, by + 4, ticks % 40 < 34 ? 0xFFFFA040 : 0xFF6A3A14);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        if (folder == CAMS) {
            camOverlay(g, mx, my);
            return;
        }
        g.enableScissor(sx(), sy(), sx() + sw(), sy() + sh());
        if (ticks < BOOT_TICKS) boot(g);
        else {
            desktop(g, mx, my);
            if (folder >= 0) window(g, mx, my);
            taskbar(g, mx, my);
        }
        crt(g);
        g.disableScissor();
    }

    void boot(GuiGraphics g) {
        int n = Math.min(10, ticks / 3 + 1);
        hazard(g, sx(), sy(), sw(), 3);
        for (int i = 0; i < n; i++) {
            String key = "os.projectminecraft.boot." + i;
            if (!I18n.exists(key)) break;
            String line = I18n.get(key);
            int col = i == 0 ? TITLE : line.contains("DEGRADED") || line.contains("NO RESPONSE") ? RED_T : line.contains("OK") ? CREAM : DIM;
            g.drawString(font, line, sx() + 10, sy() + 12 + i * 11, col, false);
        }
        if (ticks % 10 < 5) g.fill(sx() + 10, sy() + 14 + n * 11, sx() + 16, sy() + 22 + n * 11, ORANGE);
    }

    void desktop(GuiGraphics g, int mx, int my) {
        // a faint dot grid, the L Corp mark and a hazard stripe along the top
        for (int yy = sy() + 8; yy < sy() + sh() - BAR; yy += 12)
            for (int xx = sx() + 8; xx < sx() + sw(); xx += 12) g.fill(xx, yy, xx + 1, yy + 1, 0xFF22160C);
        hazard(g, sx(), sy(), sw(), 3);
        String mark = "LOBOTOMY CORPORATION", sub = "BRANCH TERMINAL  -  LC-OS v3.1.7";
        g.drawString(font, mark, sx() + sw() - font.width(mark) - 10, sy() + sh() - BAR - 24, 0xFF4A3018, false);
        g.drawString(font, sub, sx() + sw() - font.width(sub) - 10, sy() + sh() - BAR - 13, 0xFF33220F, false);
        for (int i = 0; i < FOLDERS.length; i++) {
            int[] r = icon(i);
            boolean hover = folder < 0 && in(r, mx, my);
            folderIcon(g, r[0] + r[2] / 2 - 18, r[1], i, hover);
            String name = t("folder." + FOLDERS[i]);
            g.drawString(font, name, r[0] + r[2] / 2 - font.width(name) / 2, r[1] + 34, hover ? WHITE : CREAM, false);
        }
    }

    /** A folder's badge: a bronze plate with a cut corner and a glyph for what's in it. */
    void folderIcon(GuiGraphics g, int x, int y, int i, boolean hover) {
        plate(g, x, y, 36, 28, 6, hover ? ORANGE : BRONZE, hover ? 0xFF2A180A : PANEL);
        g.fill(x + 7, y + 3, x + 33, y + 5, hover ? ORANGE : BRONZE_D);
        String glyph = switch (i) {
            case 0 -> "!";
            case 1 -> "?";
            case 2 -> "E";
            case 3 -> "+";
            case 4 -> "≡";
            case 5 -> "▣";
            default -> "◉";
        };
        g.pose().pushPose();
        g.pose().translate(x + 18, y + 9, 0);
        g.pose().scale(1.5f, 1.5f, 1);
        g.drawString(font, glyph, -font.width(glyph) / 2, 0, hover ? WHITE : ORANGE, false);
        g.pose().popPose();
    }

    void window(GuiGraphics g, int mx, int my) {
        int[] w = win();
        plate(g, w[0] - 1, w[1] - 1, w[2] + 2, w[3] + 2, 7, BRONZE, 0xF6080503);
        // the title bar: the path, a hazard stripe under it, the close box
        g.fill(w[0] + 7, w[1] + 1, w[0] + w[2] - 1, w[1] + 13, 0xFF1C1008);
        hazard(g, w[0] + 7, w[1] + 13, w[2] - 8, 2);
        g.drawString(font, "LC-OS \\ " + t("folder." + FOLDERS[folder]).toUpperCase(), w[0] + 11, w[1] + 3, TITLE, false);
        int[] c = closeBtn();
        boolean hc = in(c, mx, my);
        g.fill(c[0], c[1], c[0] + c[2], c[1] + c[3], hc ? RED : BRONZE_D);
        g.drawString(font, "x", c[0] + 3, c[1] + 1, WHITE, false);
        if (hasList()) fileList(g, mx, my);
        if (folder == 0 || folder == 2) card(g, mx, my);
        int[] b = body();
        g.enableScissor(b[0], b[1], b[0] + b[2], b[1] + b[3]);
        if (folder == 3) upgrades(g, mx, my);
        else if (folder == 5) facility(g);
        else document(g, b);
        g.disableScissor();
        // the scroll bar
        if (maxScroll() > 0) {
            int bx = b[0] + b[2] - 3, kh = Math.max(10, b[3] * b[3] / Math.max(1, contentHeight())), ky = b[1] + (b[3] - kh) * scroll / maxScroll();
            g.fill(bx, b[1], bx + 2, b[1] + b[3], FAINT);
            g.fill(bx, ky, bx + 2, ky + kh, ORANGE);
        }
    }

    /** The file list: the open file picked out in bronze; a name too long for it scrolls while it's picked or pointed at. */
    void fileList(GuiGraphics g, int mx, int my) {
        int[] l = list();
        plate(g, l[0], l[1], l[2], l[3], 4, BRONZE_D, 0xFF070402);
        g.enableScissor(l[0] + 1, l[1] + 1, l[0] + l[2] - 1, l[1] + l[3] - 1);
        for (int i = 0; i < files(); i++) {
            int ry = l[1] + 3 + i * 12;
            boolean sel = i == file, hover = in(new int[]{l[0], ry, l[2], 11}, mx, my);
            if (sel) {
                g.fill(l[0] + 2, ry, l[0] + l[2] - 2, ry + 11, SEL);
                g.fill(l[0] + 2, ry, l[0] + 4, ry + 11, ORANGE);
            } else if (hover) g.fill(l[0] + 2, ry, l[0] + l[2] - 2, ry + 11, 0x40F09040);
            String n = fileName(i);
            boolean unknown = n.equals("???");
            int room = l[2] - 10, over = font.width(n) - room, off = 0;
            if (over > 0 && (sel || hover)) off = Mth.clamp(ticks % (over + 50) - 20, 0, over);
            else if (over > 0) n = font.plainSubstrByWidth(n, room - 6) + "…";
            g.drawString(font, n, l[0] + 6 - off, ry + 2, sel ? WHITE : unknown ? DIM : CREAM, false);
        }
        g.disableScissor();
    }

    /** The open text, typed out a few lines a tick. */
    void document(GuiGraphics g, int[] b) {
        int shown = Math.min(doc.size(), fileTicks * 4 + 2);
        int bx = b[0] + 4, top = b[1] + 4 - scroll;
        for (int i = 0; i < shown; i++) {
            Line l = doc.get(i);
            int ly = top + l.y;
            if (ly < b[1] - l.h || ly > b[1] + b[3]) continue;
            if (l.bar != 0) g.fill(bx + 1, ly - 1, bx + 3, ly + l.h - 1, l.bar);
            if (l.dot) g.fill(bx + 2, ly + 3, bx + 5, ly + 6, ORANGE);
            if (l.work != null) rateRow(g, bx, ly, l);
            else g.drawString(font, l.text, bx + l.x, ly, l.color, false);
            if (l.rule) g.fill(bx, ly + 10, bx + l.rw, ly + 11, BRONZE_D);
        }
        if (shown < doc.size() || fileTicks % 12 < 6) {
            int ly = top + (shown < doc.size() ? doc.get(shown).y : docH);
            g.fill(bx, ly, bx + 5, ly + 8, ORANGE);
        }
    }

    /** One work's success rate, as on the console: its colour, name, a bar and the rate (or ?? until it's observed). */
    void rateRow(GuiGraphics g, int x, int y, Line l) {
        int col = l.work.color() | 0xFF000000;
        g.fill(x, y + 1, x + 7, y + 8, col);
        g.drawString(font, l.work.name(), x + 11, y, CREAM, false);
        String r = !l.seen ? "??" : rateWord(l.rate) + (l.rate > 0 ? " " + Math.round(l.rate * 100) + "%" : "");
        int rx = x + l.rw - font.width(r);
        int bx = x + 80, bw = Math.max(10, rx - 6 - bx);
        g.fill(bx, y + 2, bx + bw, y + 7, FAINT);
        if (l.seen && l.rate > 0) g.fill(bx, y + 2, bx + (int) (bw * Math.min(1f, l.rate)), y + 7, col);
        g.drawString(font, r, rx, y, l.seen ? (l.rate <= 0 ? RED_T : TITLE) : DIM, false);
    }

    /**
     * The encyclopedia card over an abnormality's file: its portrait, name, code, a risk badge in its class colour, its
     * damage, the Qliphoth counter as boxes and observation as segments; the tabs of its file under it.
     */
    void card(GuiGraphics g, int mx, int my) {
        int[] p = pane();
        PcStatePayload.Abno a = abno(file);
        String id = a.id();
        boolean k = known(a);
        int x = p[0] + 2, y = p[1] + 1, w = p[2] - 4;
        plate(g, x, y, w, CARD, 5, BRONZE_D, PANEL);
        // the portrait, on white as on the console
        int px = x + 5, py = y + 4;
        g.fill(px - 1, py - 1, px + 43, py + 43, k ? BRONZE : BRONZE_D);
        g.fill(px, py, px + 42, py + 42, k ? 0xFFEDE8DA : 0xFF1A120A);
        g.pose().pushPose();
        if (k) {
            g.pose().translate(px + 5, py + 5, 0);
            g.pose().scale(2, 2, 1);
            g.renderItem(portrait(id), 0, 0);
        } else {
            g.pose().translate(px + 21, py + 14, 0);
            g.pose().scale(2, 2, 1);
            g.drawString(font, "?", -font.width("?") / 2, 0, ORANGE, false);
        }
        g.pose().popPose();
        int tx = x + 54, right = x + w - 6;
        String risk = k ? t("abno." + id + ".risk") : "?";
        String name = k ? t("abno." + id + ".name") : "???";
        g.drawString(font, font.plainSubstrByWidth(name, right - tx), tx, y + 4, k ? TITLE : DIM, false);
        // code and the risk badge
        g.drawString(font, k ? t("abno." + id + ".code") : "--------", tx, y + 15, DIM, false);
        int bw = font.width(risk) + 10;
        g.fill(right - bw, y + 14, right, y + 24, riskColor(risk));
        g.drawString(font, risk, right - bw + 5, y + 15, 0xFF100804, false);
        if (!k) {
            g.drawString(font, t("unknown"), tx, y + 27, RED_T, false);
        } else {
            AbnoProfile prof = tool(id) || field(id) ? null : AbnoProfile.get(id);
            if (prof != null) {
                // damage on the left, the Qliphoth counter on the right
                String lab = t("card.damage") + " ";
                g.drawString(font, lab, tx, y + 27, DIM, false);
                g.drawString(font, prof.attack, tx + font.width(lab), y + 27, prof.attackColor, false);
                g.drawString(font, " " + prof.attackRange, tx + font.width(lab) + font.width(prof.attack), y + 27, CREAM, false);
                int max = a.maxQliphoth() > 0 ? a.maxQliphoth() : prof.maxQliphoth;
                int qx = right - Math.max(1, max) * 9 + 2;
                String ql = t("card.qliphoth");
                g.drawString(font, ql, qx - font.width(ql) - 4, y + 27, DIM, false);
                if (max <= 0) g.drawString(font, "-", qx, y + 27, DIM, false);
                boolean breached = a.status() == Facility.BREACHED;
                for (int i = 0; i < max; i++) {
                    int bx = qx + i * 9;
                    boolean on = i < a.qliphoth();
                    g.fill(bx, y + 27, bx + 7, y + 34, breached ? (ticks % 20 < 10 ? RED : BRONZE_D) : on ? ORANGE : BRONZE_D);
                    if (!on && !breached) g.fill(bx + 1, y + 28, bx + 6, y + 33, PANEL);
                }
                // observation: four segments and when the next comes
                String ol = t("observation") + " ";
                g.drawString(font, ol, tx, y + 38, DIM, false);
                int ox = tx + font.width(ol);
                for (int i = 0; i < 4; i++) g.fill(ox + i * 11, y + 40, ox + i * 11 + 9, y + 45, i < a.obs() ? TEAL : FAINT);
                int next = a.obs() >= 4 ? -1 : com.slop.projectminecraft.abno.Enkephalin.OBSERVATION_WORKS[a.obs() + 1];
                String nx = next < 0 ? t("observation.max") : t("works", a.works()) + ", " + t("observation.next", next);
                g.drawString(font, font.plainSubstrByWidth(nx, right - ox - 48), ox + 48, y + 38, CREAM, false);
            } else {
                String st = tool(id) ? t("status.tool") : t("status." + id + (a.beaten() ? "_beaten" : ""));
                g.drawString(font, st, tx, y + 27, CREAM, false);
                if (a.beaten()) g.drawString(font, t("beaten"), tx, y + 38, DIM, false);
            }
        }
        if (folder != 0 || !k) return;
        // the tabs: the open one joins the page; a locked one is red
        int clr = clearance(a);
        int ty = p[1] + CARD + 3;
        for (int[] r : tabRects()) {
            boolean open = r[4] == tab, locked = clr < GATES[r[4]], hover = in(r, mx, my);
            int edge = open ? ORANGE : locked ? 0xFF6A2018 : BRONZE_D;
            g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], edge);
            g.fill(r[0] + 1, r[1] + 1, r[0] + r[2] - 1, r[1] + r[3] - (open ? 0 : 1), open ? SEL : hover ? 0xFF24160A : 0xFF0E0804);
            String lab = t("tab." + SECTIONS[r[4]]);
            g.drawString(font, lab, r[0] + 6, r[1] + 3, open ? WHITE : locked ? 0xFFA04A3A : CREAM, false);
            if (locked) g.fill(r[0] + r[2] - 4, r[1] + 3, r[0] + r[2] - 2, r[1] + 6, 0xFFA04A3A);
        }
        g.fill(p[0] + 2, ty + TABS - 1, p[0] + p[2] - 2, ty + TABS, ORANGE);
    }

    void upgrades(GuiGraphics g, int mx, int my) {
        int[] p = pane();
        for (int i = 0; i < Facility.UPGRADES.size(); i++) {
            Facility.Upgrade u = Facility.UPGRADES.get(i);
            int lvl = i < s.levels().size() ? s.levels().get(i) : 0, cost = i < s.costs().size() ? s.costs().get(i) : -1;
            int y = p[1] + 2 + i * ROW - scroll;
            if (y > p[1] + p[3] || y + ROW < p[1]) continue;
            plate(g, p[0] + 2, y, p[2] - 8, ROW - 2, 5, lvl >= u.max() ? ORANGE : lvl > 0 ? BRONZE : BRONZE_D, PANEL);
            String name = t("upgrade." + u.id());
            g.drawString(font, name, p[0] + 10, y + 4, lvl > 0 ? TITLE : CREAM, false);
            // pips: one per level
            int px = p[0] + 14 + font.width(name);
            for (int k = 0; k < u.max(); k++) {
                g.fill(px + k * 8, y + 5, px + k * 8 + 6, y + 11, BRONZE_D);
                g.fill(px + k * 8 + 1, y + 6, px + k * 8 + 5, y + 10, k < lvl ? ORANGE : PANEL);
            }
            // what it does, wrapped to two lines
            List<FormattedCharSequence> desc = wrap(t("upgrade." + u.id() + ".desc"), p[2] - 82);
            for (int k = 0; k < Math.min(2, desc.size()); k++) g.drawString(font, desc.get(k), p[0] + 10, y + 15 + k * 9, DIM, false);
            int[] b = buyBtn(i);
            boolean max = cost < 0, can = !max && s.pe() >= cost, hover = in(b, mx, my);
            String label = max ? t("upgrade.max") : cost + " PE";
            g.drawString(font, label, b[0] + b[2] / 2 - font.width(label) / 2, y + (max ? 12 : 5), max ? ORANGE : can ? TEAL : RED_T, false);
            if (!max) {
                g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], can ? (hover ? ORANGE : BRONZE) : 0xFF3A140E);
                String bl = t(can ? "upgrade.buy" : "upgrade.nope");
                g.drawString(font, bl, b[0] + b[2] / 2 - font.width(bl) / 2, b[1] + 2, can ? 0xFF100804 : RED_T, false);
            }
        }
    }

    void heading(GuiGraphics g, String s, int x, int y, int w) {
        g.drawString(font, s, x, y, TITLE, false);
        g.fill(x, y + 10, x + w, y + 11, BRONZE_D);
    }

    void facility(GuiGraphics g) {
        int[] p = pane();
        int x = p[0] + 6, y0 = p[1] + 4, y = y0 - scroll, w = p[2] - 18;
        heading(g, t("facility.pe"), x, y, w);
        y += 15;
        // the reserve as segments, like the quota bar
        int seg = 30, segW = (w - (seg - 1) * 2) / seg, lit = (int) Math.round(seg * Math.min(1.0, s.pe() / (double) Math.max(1, s.capacity())));
        for (int i = 0; i < seg; i++) g.fill(x + i * (segW + 2), y, x + i * (segW + 2) + segW, y + 8, i < lit ? TEAL : FAINT);
        y += 11;
        g.drawString(font, s.pe() + " / " + s.capacity() + " PE", x, y, TEAL, false);
        y += 17;
        heading(g, t("facility.units"), x, y, w);
        y += 15;
        for (int i = 0; i < Facility.ABNOS.length; i++) {
            PcStatePayload.Abno a = abno(i);
            boolean k = known(a);
            String risk = k ? t("abno." + a.id() + ".risk") : "?";
            g.fill(x, y, x + 34, y + 9, riskColor(risk));
            g.drawString(font, risk, x + 17 - font.width(risk) / 2, y + 1, 0xFF100804, false);
            String name = k ? shortName(a.id()) : "???";
            g.drawString(font, font.plainSubstrByWidth(name, 110), x + 40, y + 1, k ? CREAM : DIM, false);
            String st;
            int col;
            if (tool(a.id())) {
                st = t("status.tool");
                col = DIM;
            } else if (field(a.id())) {
                st = t("status." + a.id() + (a.beaten() ? "_beaten" : ""));
                col = DIM;
            } else {
                st = switch (a.status()) {
                    case Facility.CONTAINED -> a.maxQliphoth() > 0 ? t("status.contained", a.qliphoth(), a.maxQliphoth()) : t("status.contained_safe");
                    case Facility.BREACHED -> t("status.breached");
                    case Facility.REFORMING -> t("status.reforming");
                    case Facility.WORKING -> a.maxQliphoth() > 0 ? t("status.working", a.qliphoth(), a.maxQliphoth()) : t("status.working_safe");
                    default -> t("status.no_signal");
                };
                col = a.status() == Facility.BREACHED ? (ticks % 20 < 10 ? RED : ORANGE) : a.status() == Facility.NO_SIGNAL ? DIM : GREEN;
            }
            g.drawString(font, st, x + 156, y + 1, col, false);
            y += 12;
        }
        y += 8;
        heading(g, t("facility.upgrades"), x, y, w);
        y += 15;
        boolean any = false;
        for (int i = 0; i < Facility.UPGRADES.size(); i++) {
            int l = i < s.levels().size() ? s.levels().get(i) : 0;
            if (l <= 0) continue;
            any = true;
            g.fill(x + 2, y + 3, x + 5, y + 6, ORANGE);
            g.drawString(font, t("upgrade." + Facility.UPGRADES.get(i).id()) + " " + Facility.roman(l), x + 9, y, CREAM, false);
            y += 11;
        }
        if (!any) {
            g.drawString(font, "-", x + 9, y, DIM, false);
            y += 11;
        }
        y += 8;
        g.drawString(font, t("facility.network", s.pcs()), x, y, DIM, false);
        y += 11;
        g.drawString(font, t("facility.tap", s.tapCost()), x, y, DIM, false);
        y += 14;
        facH = y + scroll - y0;
    }

    void taskbar(GuiGraphics g, int mx, int my) {
        int y = sy() + sh() - BAR, x = sx();
        g.fill(x, y, x + sw(), y + BAR, 0xFF160C06);
        g.fill(x, y, x + sw(), y + 1, BRONZE);
        g.fill(x + 2, y + 2, x + 40, y + BAR - 2, ORANGE);
        g.drawString(font, "LC-OS", x + 6, y + 3, 0xFF100804, false);
        // the PE gauge, in segments
        int gx = x + 48, seg = 18;
        g.drawString(font, "PE", gx, y + 3, TEAL, false);
        int lit = (int) Math.round(seg * Math.min(1.0, s.pe() / (double) Math.max(1, s.capacity())));
        for (int i = 0; i < seg; i++) g.fill(gx + 14 + i * 5, y + 4, gx + 14 + i * 5 + 4, y + 10, i < lit ? TEAL : FAINT);
        g.drawString(font, String.valueOf(s.pe()), gx + 18 + seg * 5, y + 3, TEAL, false);
        if (owned("emergency_recall")) {
            int[] r = recallBtn();
            boolean ready = s.recall() <= 0, hover = in(r, mx, my);
            g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], ready ? (hover ? ORANGE : BRONZE) : 0xFF3A140E);
            String l = ready ? t("recall") : s.recall() + "s";
            g.drawString(font, l, r[0] + r[2] / 2 - font.width(l) / 2, r[1] + 1, ready ? 0xFF100804 : RED_T, false);
        }
        // the facility's clock (the world's time of day)
        String clock = "--:--";
        if (minecraft != null && minecraft.level != null) {
            long tod = minecraft.level.getDayTime() % 24000L;
            clock = String.format("DAY %d  %02d:%02d", minecraft.level.getDayTime() / 24000L + 1, (tod / 1000 + 6) % 24, tod % 1000 * 60 / 1000);
        }
        g.drawString(font, clock, x + sw() - font.width(clock) - 6, y + 3, CREAM, false);
    }

    /** The glass: faint scanlines, a slow warm band rolling down, a little flicker, darker corners. */
    void crt(GuiGraphics g) {
        int x = sx(), y = sy(), w = sw(), h = sh();
        for (int yy = y; yy < y + h; yy += 2) g.fill(x, yy, x + w, yy + 1, 0x16000000);
        int band = (int) ((ticks * 2L) % (h + 40)) - 20;
        g.fill(x, y + band, x + w, y + band + 14, 0x08F0A060);
        if (minecraft != null && minecraft.level != null && minecraft.level.random.nextInt(50) == 0) g.fill(x, y, x + w, y + h, 0x08F0A060);
        g.fill(x, y, x + w, y + 3, 0x30000000);
        g.fill(x, y + h - 3, x + w, y + h, 0x30000000);
        g.fill(x, y, x + 3, y + h, 0x30000000);
        g.fill(x + w - 3, y, x + w, y + h, 0x30000000);
    }

    // ------------------------------------------------------------------ the cameras

    private net.minecraft.world.entity.Marker camera;
    private int cam, camTicks;

    /** The cells with a camera on line (their consoles loaded), in the files' order. */
    public List<PcStatePayload.Abno> cams() {
        List<PcStatePayload.Abno> out = new ArrayList<>();
        for (PcStatePayload.Abno a : s.abnos()) if (a.cam() != null) out.add(a);
        return out;
    }

    void enterCams() {
        if (minecraft == null || minecraft.level == null) return;
        folder = CAMS;
        cam = 0;
        camTicks = 0;
        camera = new net.minecraft.world.entity.Marker(net.minecraft.world.entity.EntityType.MARKER, minecraft.level);
        // the feed shows the cell, not you: no hands, hotbar or crosshair while it's up
        if (savedHideGui == null) savedHideGui = minecraft.options.hideGui;
        minecraft.options.hideGui = true;
        aimCam();
        aimCam();
        play(ModSounds.PC_OPEN.get(), 0.6f);
    }

    public void exitCams() {
        folder = -1;
        restoreCamera();
        play(ModSounds.PC_KEY.get(), 0.8f);
    }

    private Boolean savedHideGui;

    void restoreCamera() {
        if (minecraft != null && minecraft.player != null && minecraft.getCameraEntity() != minecraft.player) minecraft.setCameraEntity(minecraft.player);
        if (minecraft != null && savedHideGui != null) minecraft.options.hideGui = savedHideGui;
        savedHideGui = null;
        camera = null;
    }

    void switchCam(int d) {
        int n = cams().size();
        if (n == 0) return;
        cam = Math.floorMod(cam + d, n);
        camTicks = 0;
        aimCam();
        aimCam();
    }

    /** Whether this camera's cell is in the chunks this client has (a PC taken far from its ruin sees nothing). */
    boolean online(PcStatePayload.Abno a) {
        return minecraft != null && minecraft.level != null && minecraft.level.isLoaded(net.minecraft.core.BlockPos.containing(a.cam()))
                && minecraft.level.isLoaded(net.minecraft.core.BlockPos.containing(a.look()));
    }

    /** Points the camera at its cell, sweeping slowly side to side; puts the view on it (or back on you if there's no signal). */
    void aimCam() {
        if (camera == null || minecraft == null) return;
        camTicks++;
        List<PcStatePayload.Abno> list = cams();
        if (list.isEmpty()) {
            if (minecraft.getCameraEntity() != minecraft.player) minecraft.setCameraEntity(minecraft.player);
            return;
        }
        cam = Mth.clamp(cam, 0, list.size() - 1);
        PcStatePayload.Abno a = list.get(cam);
        if (!online(a)) {
            if (minecraft.getCameraEntity() != minecraft.player) minecraft.setCameraEntity(minecraft.player);
            return;
        }
        net.minecraft.world.phys.Vec3 d = a.look().subtract(a.cam());
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG) + 14f * Mth.sin(camTicks * 0.025f);
        float pitch = (float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        camera.yRotO = camera.getYRot();
        camera.xRotO = camera.getXRot();
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        camera.setYHeadRot(yaw);
        camera.setPos(a.cam());
        camera.xo = camera.xOld = a.cam().x;
        camera.yo = camera.yOld = a.cam().y;
        camera.zo = camera.zOld = a.cam().z;
        if (camTicks <= 2) {
            camera.yRotO = yaw;
            camera.xRotO = pitch;
        }
        if (minecraft.getCameraEntity() != camera) minecraft.setCameraEntity(camera);
    }

    int[] camBtn(int k) {
        int w = 54, y = height - 24, x = width / 2 - (w * 3 + 12) / 2 + k * (w + 6);
        return new int[]{x, y, w, 14};
    }

    /** A security feed: scanlines, grain, darker corners, the camera's label, REC, the time, and the buttons. */
    void camOverlay(GuiGraphics g, int mx, int my) {
        List<PcStatePayload.Abno> list = cams();
        PcStatePayload.Abno a = list.isEmpty() ? null : list.get(Mth.clamp(cam, 0, list.size() - 1));
        boolean on = a != null && online(a);
        if (!on) {
            // no picture: static
            g.fill(0, 0, width, height, 0xFF0A0F0C);
            var r = minecraft.level.random;
            for (int i = 0; i < 900; i++) {
                int x = r.nextInt(width), y = r.nextInt(height), c = 40 + r.nextInt(120);
                g.fill(x, y, x + 2, y + 1, 0xFF000000 | c << 16 | c << 8 | c);
            }
            String msg = t(a == null ? "cam.none" : "cam.no_signal");
            g.drawString(font, msg, width / 2 - font.width(msg) / 2, height / 2 - 4, RED, true);
        }
        for (int y = 0; y < height; y += 2) g.fill(0, y, width, y + 1, 0x26000000);
        g.fill(0, 0, width, 18, 0x60000000);
        g.fill(0, height - 32, width, height, 0x60000000);
        for (int k = 0; k < 6; k++) {
            int e = 0x16000000 * (6 - k) / 6 & 0xFF000000;
            g.fill(0, 0, width, 4 + k * 4, e);
        }
        // the corner brackets of the frame
        int c = 0xC0F09040, m = 10, l = 18, top = 36;
        g.fill(m, top, m + l, top + 1, c);
        g.fill(m, top, m + 1, top + l, c);
        g.fill(width - m - l, top, width - m, top + 1, c);
        g.fill(width - m - 1, top, width - m, top + l, c);
        g.fill(m, height - 36, m + l, height - 35, c);
        g.fill(m, height - 36 - l, m + 1, height - 35, c);
        g.fill(width - m - l, height - 36, width - m, height - 35, c);
        g.fill(width - m - 1, height - 36 - l, width - m, height - 35, c);
        if (a != null) {
            String title = t("cam.title", String.format("%02d", cam + 1)) + "  " + (known(a) ? t("abno." + a.id() + ".name") : "???");
            g.drawString(font, title, 8, 5, WHITE, true);
            String st = tool(a.id()) ? t("status.tool") : switch (a.status()) {
                case Facility.BREACHED -> t("status.breached");
                case Facility.REFORMING -> t("status.reforming");
                case Facility.WORKING -> t("status.working_safe");
                default -> t("status.contained_safe");
            };
            g.drawString(font, st, 8, 22, a.status() == Facility.BREACHED ? RED : CREAM, true);
        }
        if (camTicks % 30 < 18) {
            g.fill(width - 52, 6, width - 46, 12, 0xFFFF3030);
            g.drawString(font, "REC", width - 42, 5, 0xFFFF6060, true);
        }
        String time = "--:--";
        if (minecraft.level != null) {
            long tod = minecraft.level.getDayTime() % 24000L;
            time = String.format("DAY %d  %02d:%02d:%02d", minecraft.level.getDayTime() / 24000L + 1, (tod / 1000 + 6) % 24, tod % 1000 * 60 / 1000, tod % 1000 * 3600 / 1000 % 60);
        }
        g.drawString(font, time, width - font.width(time) - 8, 22, CREAM, true);
        String[] labels = {t("cam.prev"), t("cam.next"), t("cam.exit")};
        for (int k = 0; k < 3; k++) {
            int[] b = camBtn(k);
            boolean hover = in(b, mx, my);
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], hover ? 0xE0F09040 : 0xC05A3A1E);
            g.drawString(font, labels[k], b[0] + b[2] / 2 - font.width(labels[k]) / 2, b[1] + 3, WHITE, false);
        }
        String n = list.isEmpty() ? "" : (cam + 1) + " / " + list.size();
        g.drawString(font, n, width / 2 - font.width(n) / 2, height - 38, ORANGE, true);
    }

    @Override
    public void removed() {
        restoreCamera();
        super.removed();
    }

    /** Tours: the camera folder, on camera {@code k}. */
    public void tourCam(int k) {
        ticks = Math.max(ticks, BOOT_TICKS);
        if (folder != CAMS) enterCams();
        cam = k;
        camTicks = 0;
        aimCam();
        aimCam();
    }

    /** Tours: open a folder (and file) as if clicked. */
    public void tourOpen(int f, int fileIndex) {
        ticks = Math.max(ticks, BOOT_TICKS);
        if (f < 0) {
            folder = -1;
            return;
        }
        folder = f;
        file = fileIndex;
        rebuild(true);
        fileTicks = 100;
    }

    /** Tours: an abnormality file's tab (an index into SECTIONS). */
    public void tourTab(int k) {
        tab = k;
        rebuild(true);
        fileTicks = 100;
    }

    public void tourScroll(int px) {
        scroll = Mth.clamp(px, 0, maxScroll());
    }
}
