package com.slop.projectminecraft.client.abno;

import com.slop.projectminecraft.abno.dreaming.DreamingBlocks;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * Drugged, seen from inside (Library of Ruina's CameraFilterCustom_shark): the screen washes through the colours of the
 * Rainbow Sea, with soft bands drifting across it like light through water. Fades in and out with the effect.
 */
public final class DreamingClient {
    private DreamingClient() {
    }

    private static float strength;

    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MobEffectInstance e = mc.player.getEffect(DreamingBlocks.DRUGGED);
        float want = e == null ? 0 : Math.min(1, e.getDuration() / 20f);
        MobEffectInstance ocean = mc.player.getEffect(DreamingBlocks.OCEAN);
        if (ocean != null) want = Math.max(want, 0.5f * Math.min(1, ocean.getDuration() / 15f));   // Seeing the Ocean: the same, softer
        strength += (want - strength) * 0.08f;
        if (strength < 0.01f) return;
        float time = (mc.level != null ? mc.level.getGameTime() : 0) + dt.getGameTimeDeltaPartialTick(true);
        int w = g.guiWidth(), h = g.guiHeight();
        // the wash: one colour over all, cycling slowly round the rainbow
        int base = Mth.hsvToRgb((time / 160f) % 1f, 0.6f, 1f);
        g.fill(0, 0, w, h, argb(0.2f * strength, base));
        // the bands: soft stripes of the next colours, drifting and bending like light through water
        int bands = 7;
        for (int i = 0; i < bands; i++) {
            float phase = time / 70f + i * 0.9f;
            int y = (int) (((i + 0.5f) / bands) * h + Mth.sin(phase) * h * 0.06f);
            int bh = (int) (h * (0.05f + 0.02f * Mth.sin(phase * 1.3f)));
            int c = Mth.hsvToRgb(((time / 160f) + i / (float) bands) % 1f, 0.7f, 1f);
            g.fill(0, y - bh, w, y + bh, argb(0.11f * strength, c));
        }
        // the edges darken a little, as if under water
        int edge = (int) (Math.min(w, h) * 0.08f);
        g.fill(0, 0, w, edge, argb(0.10f * strength, 0x1A1050));
        g.fill(0, h - edge, w, h, argb(0.10f * strength, 0x1A1050));
    }

    static int argb(float a, int rgb) {
        return ((int) (Mth.clamp(a, 0, 1) * 255) << 24) | (rgb & 0xFFFFFF);
    }
}
