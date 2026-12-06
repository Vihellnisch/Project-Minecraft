package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import static com.slop.projectminecraft.client.identity.MirrorFx.*;

/**
 * Limbus's gold button: a dark body in a double gold frame with notched corners (or, {@code primary}, a bright gold one with
 * dark letters, like Uptie). Hovered it lifts and a light sweeps across it; pressed it sinks; inactive it greys to brown.
 * An item icon and a cost can sit on its right. The screen sets {@link #dx}/{@link #fade} each frame for its slide-in.
 */
class MirrorButton extends AbstractButton {
    /** GOLD: the dark gold-framed button. YELLOW: Limbus's bright yellow pill (Level Up, Uptie), black text and a glyph.
     *  ICON: the square dark button down the art's left edge, a white icon in it. */
    static final int GOLD = 0, YELLOW = 1, ICON = 2;
    final Runnable action;
    int style = GOLD;
    ResourceLocation glyph;
    Component tip;
    boolean primary, pulse;
    ItemStack icon = ItemStack.EMPTY;
    String cost = "";
    float dx, fade = 1;
    float hov, press = -9, last = -1;
    boolean wasHovered;

    MirrorButton(int x, int y, int w, int h, Component label, Runnable action) {
        super(x, y, w, h, label);
        this.action = action;
    }

    @Override
    public void onPress() {
        press = now();
        action.run();
    }

    @Override
    public void playDownSound(SoundManager sm) {
        sound(ModSounds.MIRROR_CLICK.get(), primary ? 0.9f : 1.0f, 0.8f);
    }

    MirrorButton style(int style, ResourceLocation glyph, Component tip) {
        this.style = style;
        this.glyph = glyph;
        this.tip = tip;
        return this;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
        // (lifted over the terminal's panels and the reflection, which sit at z 300)
        g.pose().pushPose();
        g.pose().translate(0, 0, 310);
        draw(g, mx, my);
        g.pose().popPose();
    }

    void draw(GuiGraphics g, int mx, int my) {
        if (fade <= 0.01f) return;
        float t = now();
        float dt = last < 0 ? 0 : Math.min(0.1f, t - last);
        last = t;
        boolean h = isHovered() && active;
        if (h && !wasHovered) sound(ModSounds.MIRROR_HOVER.get(), 1.0f + (getX() % 7) * 0.02f, 0.35f);
        wasHovered = h;
        hov += ((h ? 1 : 0) - hov) * Math.min(1, dt * 14);
        float pressed = 1 - span(t - press, 0, 0.18f);
        float lift = active ? hov * 1.0f - pressed * 1.5f : 0;
        float x = getX() + dx, y = getY() - lift, w = width, hh = height;
        float a = fade;
        Font font = Minecraft.getInstance().font;
        if (style == ICON) {
            renderIcon(g, x, getY() + pressed * 1, w, hh, a, t);
            return;
        }
        if (style == YELLOW) {
            renderYellow(g, font, x, y, w, hh, a, t);
            return;
        }

        float n = Math.min(5, hh / 3);
        float[][] body = {{x + n, y}, {x + w, y}, {x + w, y + hh - n}, {x + w - n, y + hh}, {x, y + hh}, {x, y + n}};
        // a drop shadow
        if (active) poly(g, new float[][]{{x + n + 1, y + 2}, {x + w + 1, y + 2}, {x + w + 1, y + hh - n + 2}, {x + w - n + 1, y + hh + 2}, {x + 1, y + hh + 2}, {x + 1, y + n + 2}},
                alpha(0xFF000000, 0.5f * a), alpha(0xFF000000, 0.5f * a));
        float glowPulse = pulse && active ? 0.5f + 0.5f * (float) Math.sin(t * 4) : 0;
        int top, bot, line, ink;
        if (!active) {
            top = 0xFF2A241E;
            bot = 0xFF1C1814;
            line = 0xFF54483A;
            ink = 0xFF6E6252;
        } else if (primary) {
            top = lerp(0xFFF2C14E, 0xFFFFE08A, hov * 0.6f + glowPulse * 0.25f);
            bot = lerp(0xFFC8862A, 0xFFE8A83E, hov * 0.6f);
            line = 0xFFFFF0C0;
            ink = 0xFF1E140A;
        } else {
            top = lerp(0xFF2C2118, 0xFF3C2C1C, hov);
            bot = lerp(0xFF16110D, 0xFF221810, hov);
            line = lerp(GOLD_DK, GOLD, 0.55f + hov * 0.45f);
            ink = lerp(0xFFE8C77E, 0xFFFFF4D8, hov);
        }
        if (active && (hov > 0.01f || glowPulse > 0)) glow(g, x + w / 2, y + hh / 2, w * 0.6f, alpha(GOLD, 0.18f * Math.max(hov, glowPulse) * a));
        poly(g, body, alpha(top, a), alpha(bot, a));
        outline(g, body, 1.0f, alpha(primary && active ? 0xFF7A4A12 : 0xFF000000, 0.8f * a), 1);
        outline(g, body, 0.6f, alpha(line, a), 1);
        if (!primary || !active) {
            float[][] in = {{x + n + 1.5f, y + 2}, {x + w - 2, y + 2}, {x + w - 2, y + hh - n - 0.5f}, {x + w - n - 0.5f, y + hh - 2}, {x + 2, y + hh - 2}, {x + 2, y + n + 1.5f}};
            outline(g, in, 0.5f, alpha(line, 0.35f * a), 1);
        }
        // corner notches, gold
        poly(g, new float[][]{{x, y}, {x + n - 0.6f, y}, {x, y + n - 0.6f}}, alpha(line, 0.9f * a), alpha(line, 0.9f * a));
        poly(g, new float[][]{{x + w, y + hh}, {x + w - n + 0.6f, y + hh}, {x + w, y + hh - n + 0.6f}}, alpha(line, 0.9f * a), alpha(line, 0.9f * a));
        // the sweep: a slanted band of light crossing it while hovered
        if (active && hov > 0.05f) {
            float k = (t * 1.3f) % 1.6f;
            float sx = x - 12 + (w + 24) * (k / 1.2f);
            if (k < 1.2f) {
                float l = Math.max(x, sx - 6), r = Math.min(x + w, sx + 6);
                if (r > l) poly(g, new float[][]{{l + 3, y + 1}, {r + 3, y + 1}, {r - 3, y + hh - 1}, {l - 3, y + hh - 1}},
                        alpha(0xFFFFFFFF, 0.16f * hov * a), alpha(0xFFFFFFFF, 0.04f * hov * a));
            }
        }
        // the label (and on the right, an icon with its cost)
        Component label = os(getMessage());
        float right = 0;
        if (!icon.isEmpty() || !cost.isEmpty()) {
            Component c = os(cost);
            float cw = font.width(c);
            float cx = x + w - 5 - cw;
            text(g, font, c, cx, y + hh / 2f - 4, 1, alpha(ink, a), false, !primary);
            if (!icon.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(cx - 11, y + hh / 2f - 5, 0);
                g.pose().scale(0.625f, 0.625f, 1);
                g.renderItem(icon, 0, 0);
                g.pose().popPose();
                right = cw + 15;
            } else right = cw + 5;
            // a divider
            poly(g, new float[][]{{x + w - right - 6, y + 3}, {x + w - right - 5, y + 3}, {x + w - right - 7, y + hh - 3}, {x + w - right - 8, y + hh - 3}},
                    alpha(line, 0.5f * a), alpha(line, 0.5f * a));
        }
        float avail = w - right - (right > 0 ? 12 : 8);
        float sc = Math.min(1, avail / Math.max(1, font.width(label)));
        float lx = x + (right > 0 ? (w - right - 8) / 2f : w / 2f);
        text(g, font, label, lx, y + hh / 2f - 4 * sc, sc, alpha(ink, a), true, !primary || !active);
    }

    /** Limbus's square: black, a grey edge (gold when hovered), the white icon. */
    void renderIcon(GuiGraphics g, float x, float y, float w, float hh, float a, float t) {
        poly(g, rect(x + 1, y + 2, w, hh), alpha(0xFF000000, 0.6f * a), alpha(0xFF000000, 0.6f * a));
        poly(g, rect(x, y, w, hh), alpha(lerp(0xFF1A1816, 0xFF2A2218, hov), a), alpha(lerp(0xFF0C0B0A, 0xFF16110C, hov), a));
        outline(g, rect(x, y, w, hh), 1.0f, alpha(lerp(0xFF4A4642, GOLD, hov), a), 1);
        outline(g, rect(x + 2, y + 2, w - 4, hh - 4), 0.5f, alpha(lerp(0xFF2A2826, GOLD_DK, hov), a), 1);
        if (hov > 0.02f) glow(g, x + w / 2, y + hh / 2, w, alpha(GOLD, 0.2f * hov * a));
        float s = Math.min(w, hh) * 0.62f;
        if (glyph != null) blit(g, glyph, x + (w - s) / 2, y + (hh - s) / 2, s, s, alpha(lerp(0xFFB8B2AA, 0xFFFFF4D8, hov), a * (active ? 1 : 0.4f)), false);
    }

    /** Limbus's yellow pill: bright gold-yellow, a dark rim, a light top edge, black Oswald letters and a glyph after them. */
    void renderYellow(GuiGraphics g, Font font, float x, float y, float w, float hh, float a, float t) {
        float glowPulse = pulse && active ? 0.5f + 0.5f * (float) Math.sin(t * 4) : 0;
        float n = 2.5f;
        float[][] body = {{x + n, y}, {x + w - n, y}, {x + w, y + n}, {x + w, y + hh - n}, {x + w - n, y + hh}, {x + n, y + hh}, {x, y + hh - n}, {x, y + n}};
        int top, bot, ink;
        if (active) {
            top = lerp(0xFFFFE04A, 0xFFFFF09A, hov * 0.7f + glowPulse * 0.2f);
            bot = lerp(0xFFF0A818, 0xFFFFC23A, hov * 0.6f);
            ink = 0xFF140E04;
            glow(g, x + w / 2, y + hh / 2, w * 0.7f, alpha(0xFFFFC830, (0.18f + 0.2f * Math.max(hov, glowPulse)) * a));
        } else {
            top = 0xFF4A3E22;
            bot = 0xFF2E2614;
            ink = 0xFF8A7A52;
        }
        poly(g, body, alpha(top, a), alpha(bot, a));
        outline(g, body, 1.0f, alpha(active ? 0xFF6A4006 : 0xFF1A140A, a), 1);
        if (active) g.fill((int) (x + n + 1), (int) y + 1, (int) (x + w - n - 1), (int) y + 2, alpha(0xFFFFFAD8, 0.7f * a));
        // the sweep while hovered
        if (active && hov > 0.05f) {
            float k = (t * 1.3f) % 1.6f;
            float sx = x - 12 + (w + 24) * (k / 1.2f);
            float l = Math.max(x + 1, sx - 5), r = Math.min(x + w - 1, sx + 5);
            if (k < 1.2f && r > l) poly(g, new float[][]{{l + 3, y + 1}, {r + 3, y + 1}, {r - 3, y + hh - 1}, {l - 3, y + hh - 1}},
                    alpha(0xFFFFFFFF, 0.3f * hov * a), alpha(0xFFFFFFFF, 0.1f * hov * a));
        }
        Component label = os(getMessage());
        float gs = glyph != null ? hh * 0.62f : 0;
        float avail = w - 8 - (gs > 0 ? gs + 2 : 0);
        float sc = Math.min(1.15f, avail / Math.max(1, font.width(label)));
        float tw = font.width(label) * sc + (gs > 0 ? gs + 2 : 0);
        float lx = x + (w - tw) / 2;
        text(g, font, label, lx, y + hh / 2f - 4 * sc, sc, alpha(ink, a), false, false);
        if (gs > 0) blit(g, glyph, lx + font.width(label) * sc + 2, y + (hh - gs) / 2, gs, gs, alpha(ink, a), false);
        // a cost tag riding the top-right corner
        if (!cost.isEmpty()) {
            Component c = os(cost);
            float cw = font.width(c) * 0.75f + (icon.isEmpty() ? 6 : 14), tx = x + w - cw + 3, ty = y - 6;
            poly(g, slant(tx, ty, cw, 9, 2), alpha(0xF0140E08, a), alpha(0xF0140E08, a));
            outline(g, slant(tx, ty, cw, 9, 2), 0.5f, alpha(GOLD, a), 1);
            if (!icon.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(tx + 2, ty + 0.5f, 0);
                g.pose().scale(0.5f, 0.5f, 1);
                g.renderItem(icon, 0, 0);
                g.pose().popPose();
            }
            text(g, font, c, tx + (icon.isEmpty() ? 3 : 11), ty + 1.5f, 0.75f, alpha(GOLD_HI, a), false, false);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
