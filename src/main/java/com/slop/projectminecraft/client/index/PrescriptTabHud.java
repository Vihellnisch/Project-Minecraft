package com.slop.projectminecraft.client.index;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.slop.projectminecraft.client.CinematicCamera;
import com.slop.projectminecraft.index.IndexNet.Track;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * The open Prescript, stuck in from the left edge of the screen: the steps done, struck out; the one they're on and how far along it is;
 * those to come; the time; and as that runs short, what somebody has written in the margin. Folds down to one line ({@link #FOLD}).
 */
public final class PrescriptTabHud {
    private PrescriptTabHud() {}

    public static final KeyMapping FOLD = new KeyMapping("key.projectminecraft.prescript_tab", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.projectminecraft");

    private static final int W = 138, PAD = 7, BLUE = 0x2A4C86, INK = 0x23242C, FAINT = 0x85837E, RED = 0xB03A2A;
    private static Track now;
    private static int in, over, fresh, left;
    private static boolean folded;

    record Line(FormattedCharSequence text, int x, int color, boolean struck) {}

    static void show(Track t) {
        if (t.state() != Track.OPEN) {
            if (now == null) return;
            over = t.state() == Track.GONE ? 24 : 1;
            now = t;
            return;
        }
        boolean was = now != null && over == 0;
        if (was && t.at() == now.at() && (t.hints().size() > now.hints().size() || t.plainly() && !now.plainly())) {
            fresh = 100;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.INDEX_PAGE.get(), 1.15f, 0.5f));
        } else if (was && t.at() > now.at()) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.INDEX_PAGE.get(), 1.4f, 0.35f));
        if (!was) in = 0;
        over = 0;
        now = t;
        left = t.left();
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) now = null;
        while (FOLD.consumeClick()) folded = !folded;
        if (now == null || mc.isPaused()) return;
        in++;
        if (fresh > 0) fresh--;
        if (over > 0 && ++over > 50) now = null;
    }

    /** {@code 12:40}, or hours and minutes of the game's own days when it's long. */
    private static String time(int ticks) {
        int s = ticks / 20;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }

    private static void wrap(List<Line> out, Font font, FormattedText text, int x, int color, int most) {
        List<FormattedCharSequence> l = font.split(text, W - PAD * 2 - x);
        for (int i = 0; i < Math.min(most, l.size()); i++) {
            FormattedCharSequence q = l.get(i);
            out.add(new Line(i == most - 1 && l.size() > most ? FormattedCharSequence.composite(q, FormattedCharSequence.forward("...", net.minecraft.network.chat.Style.EMPTY)) : q, x, color, false));
        }
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (now == null || mc.options.hideGui || CinematicCamera.active() || mc.getDebugOverlay().showDebugScreen() || mc.screen instanceof SlipScreen) return;
        Track t = now;
        Font font = mc.font;
        float partial = delta.getGameTimeDeltaPartialTick(false);
        List<Line> lines = new ArrayList<>();
        boolean small = folded && fresh == 0 && over == 0;
        if (!small) {
            for (int i = 0; i < t.steps().size(); i++) {
                String s = t.steps().get(i);
                if (i < t.at()) {
                    String cut = font.plainSubstrByWidth(s, W - PAD * 2 - 18);
                    lines.add(new Line(Component.literal(cut.length() < s.length() ? cut.strip() + "..." : s).getVisualOrderText(), 9, FAINT, true));
                } else wrap(lines, font, Component.literal(s), 9, i == t.at() ? t.plainly() ? BLUE : INK : FAINT, i == t.at() ? 6 : 2);
            }
            if (t.steps().isEmpty()) wrap(lines, font, Component.translatable("screen.projectminecraft.index.tab.blank").withStyle(ChatFormatting.ITALIC), 0, FAINT, 3);
            if (!t.ban().isEmpty()) wrap(lines, font, Component.literal(t.ban()), 0, RED, 4);
        }
        int written = lines.size();
        if (!small) for (String h : t.hints()) wrap(lines, font, Component.literal(h).withStyle(ChatFormatting.ITALIC), 0, BLUE, 6);
        boolean bar = t.goal() > 0 && over == 0;
        int h = 23 + lines.size() * 10 + (bar ? 15 : 0) + (lines.size() > written ? 5 : 0) + (small ? 0 : 3);
        float a = Mth.clamp((in + partial) / 8, 0, 1), out = over > 36 ? Mth.clamp((over + partial - 36) / 12, 0, 1) : 0;
        float slide = (1 - a) * (1 - a) + out * out;
        g.pose().pushPose();
        // (a size down from the rest of the screen, in whole pixels so the letters stay sharp)
        double gui = mc.getWindow().getGuiScale();
        float s = gui >= 3 ? (float) (Math.floor(gui * 0.76) / gui) : 1;
        g.pose().translate(-slide * (W + 4) * s, Math.round(Math.max(4, Math.min(g.guiHeight() * 0.11f, g.guiHeight() - h * s - 56))), 0);
        g.pose().scale(s, s, 1);
        paper(g, h, over > 0 && t.state() == Track.FAILED);
        int y = 7;
        boolean failed = over > 0 && t.state() == Track.FAILED;
        float gone = 1 - left / (float) Math.max(1, t.limit());
        String clock = time(left);
        String head = Component.translatable("screen.projectminecraft.index.tab").getString() + (t.steps().size() > 1 ? "  " + Math.min(t.at() + 1, t.steps().size()) + "/" + t.steps().size() : "");
        g.drawString(font, head, PAD, y, ink(BLUE, failed), false);
        g.drawString(font, clock, W - PAD - 3 - font.width(clock), y, ink(gone > 0.8f ? RED : FAINT, failed), false);
        y += 10;
        g.fill(PAD, y, W - PAD - 3, y + 1, 0x40000000 | BLUE);
        g.fill(PAD, y, (int) (PAD + (W - PAD * 2 - 3) * (1 - gone)), y + 1, 0xFF000000 | (gone > 0.8f ? RED : BLUE));
        y += 4;
        int step = 0, from = y;
        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            if (i == written) {
                if (bar) y = progress(g, font, t, y, failed);
                y += 2;
                // (written in since: it's brighter while the ink's wet)
                if (fresh > 0) g.fill(PAD - 3, y - 2, W - PAD, y + (lines.size() - i) * 10, (int) (70 * Math.min(1, fresh / 40f)) << 24 | 0x8FC8F0);
                g.fill(PAD - 3, y - 1, PAD - 2, y + (lines.size() - i) * 10 - 2, 0xFF000000 | BLUE);
            }
            g.drawString(font, l.text, PAD + l.x, y, ink(l.color, failed), false);
            if (l.struck) {
                g.fill(PAD + l.x - 1, y + 4, PAD + l.x + font.width(l.text) + 1, y + 5, ink(BLUE, failed));
                tick(g, PAD, y + 1, ink(BLUE, failed));
            }
            y += 10;
        }
        if (bar && lines.size() == written) progress(g, font, t, y, failed);
        // (a dot before each step still to be done, filled for the one they're on)
        if (!small && !t.steps().isEmpty()) {
            int dy = from;
            for (int i = 0; i < t.steps().size(); i++) {
                int n = i < t.at() ? 1 : Math.min(i == t.at() ? 6 : 2, font.split(Component.literal(t.steps().get(i)), W - PAD * 2 - 9).size());
                if (i >= t.at()) {
                    g.fill(PAD, dy + 2, PAD + 5, dy + 7, ink(i == t.at() ? BLUE : FAINT, failed));
                    if (i > t.at()) g.fill(PAD + 1, dy + 3, PAD + 4, dy + 6, failed ? 0xFF1A1E2C : 0xFFE6E2D6);
                }
                dy += n * 10;
            }
        }
        if (over > 0 && t.state() == Track.OBEYED) {
            float k = Mth.clamp((over + partial) / 5, 0, 1);
            g.flush();
            RenderSystem.enableBlend();
            g.pose().pushPose();
            g.pose().translate(W - 30, h / 2f, 0);
            g.pose().scale(2 - k, 2 - k, 1);
            g.setColor(1, 1, 1, k);
            g.blit(SlipScreen.STAMP, -22, -22, 44, 44, 0, 0, 192, 192, 192, 192);
            g.setColor(1, 1, 1, 1);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    private static int ink(int c, boolean failed) {
        return 0xFF000000 | (failed ? 0x3C86C8 : c);
    }

    private static void tick(GuiGraphics g, int x, int y, int c) {
        for (int i = 0; i < 3; i++) g.fill(x + i, y + 2 + i, x + i + 1, y + 4 + i, c);
        for (int i = 0; i < 4; i++) g.fill(x + 3 + i, y + 3 - i, x + 4 + i, y + 5 - i, c);
    }

    /** How much of this step's done: a line that fills, and the number. */
    private static int progress(GuiGraphics g, Font font, Track t, int y, boolean failed) {
        int have = Math.min(t.have(), t.goal()), w = W - PAD * 2 - 3;
        Component n = t.unit() == Track.SECONDS ? Component.translatable("screen.projectminecraft.index.tab.seconds", have, t.goal())
                : t.unit() == Track.BLOCKS ? Component.translatable("screen.projectminecraft.index.tab.blocks", have, t.goal()) : Component.literal(have + " / " + t.goal());
        g.fill(PAD, y + 1, PAD + w, y + 4, 0x30000000 | INK);
        g.fill(PAD, y + 1, PAD + Math.round(w * have / (float) t.goal()), y + 4, ink(BLUE, failed));
        g.drawString(font, n, PAD + w - font.width(n), y + 6, ink(INK, failed), false);
        return y + 15;
    }

    /** The slip's own paper: its right-hand side, its top and as much of it as there's writing for. */
    private static void paper(GuiGraphics g, int h, boolean run) {
        var tex = run ? SlipScreen.PAPER_RUN : SlipScreen.PAPER;
        int u = (SlipScreen.W - W) * 2, top = Math.min(18, h / 2), foot = Math.min(14, h - top);
        RenderSystem.enableBlend();
        g.fill(0, 3, W - 1, h + 1, 0x30000000);
        g.blit(tex, 0, 0, W, top, u, 0, W * 2, top * 2, SlipScreen.W * 2, SlipScreen.H * 2);
        if (run) {                                                                            // (the ink runs all the way down: not in pieces)
            int n = Math.min(h, SlipScreen.H);
            g.blit(tex, 0, 0, W, n, u, 0, W * 2, n * 2, SlipScreen.W * 2, SlipScreen.H * 2);
            g.flush();
            return;
        }
        // (between its folds and its ruled lines, over and over)
        for (int y = top; y < h - foot; ) {
            int n = Math.min(44, h - foot - y);
            g.blit(tex, 0, y, W, n, u, 54, W * 2, n * 2, SlipScreen.W * 2, SlipScreen.H * 2);
            y += n;
        }
        g.blit(tex, 0, h - foot, W, foot, u, (SlipScreen.H - foot) * 2, W * 2, foot * 2, SlipScreen.W * 2, SlipScreen.H * 2);
        g.flush();
    }
}
