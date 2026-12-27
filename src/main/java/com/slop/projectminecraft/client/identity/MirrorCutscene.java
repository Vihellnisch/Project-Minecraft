package com.slop.projectminecraft.client.identity;

import net.minecraft.resources.ResourceLocation;

import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.slop.projectminecraft.client.identity.MirrorFx.*;

/**
 * The Mirror terminal's two moments, played over the screen once the server confirms them (a click or Esc skips to the end):
 * <ul>
 * <li>Uptie, after Limbus's tier-up: seven-sided fields kindle behind you, chains bind you under a padlock, strain ember-hot
 * and burst; the tier's gold bars slam down and an UPTIE banner stamps across; then it all settles back and the new bar lights.</li>
 * <li>Extract: cracks race across the mirror, it shatters, and the Identity Card rises, turns over, and EXTRACTED stamps on.</li>
 * </ul>
 */
final class MirrorCutscene {
    static final int UPTIE = 0, EXTRACT = 1;
    final int kind, tier;
    final float dur;
    float start = now();
    final List<float[]> chains = new ArrayList<>();   // the uptie's chains (see uptie())
    List<float[][]> cracks;
    final boolean[] fired = new boolean[16];
    /** The card the extract turns over: the world's own. */
    ResourceLocation front = CARD_FRONT;

    private MirrorCutscene(int kind, int tier, float dur) {
        this.kind = kind;
        this.tier = tier;
        this.dur = dur;
    }

    static MirrorCutscene uptie(MirrorScreen s, int tier) {
        MirrorCutscene c = new MirrorCutscene(UPTIE, tier, 4.0f);
        Random r = new Random();
        int n = 4 + tier;
        for (int i = 0; i < n; i++) {
            // each: its angle through you, how far off centre it crosses (along you, across you), when it shoots in
            float a = (i + 0.5f) / n * Mth.PI + (r.nextFloat() - 0.5f) * 0.25f;
            c.chains.add(new float[]{a, (r.nextFloat() - 0.5f) * 0.5f, (r.nextFloat() - 0.5f) * 0.3f, 0.35f + i * 0.08f + r.nextFloat() * 0.04f, r.nextBoolean() ? 1 : -1});
        }
        return c;
    }

    static MirrorCutscene extract(MirrorScreen s) {
        MirrorCutscene c = new MirrorCutscene(EXTRACT, 1, 3.1f);
        if (s.w() == com.slop.projectminecraft.identity.Identity.MIDDLE) c.front = CARD_FRONT_MIDDLE;
        if (s.w() == com.slop.projectminecraft.identity.Identity.THUMB) c.front = CARD_FRONT_THUMB;
        if (s.w() == com.slop.projectminecraft.identity.Identity.RING) c.front = CARD_FRONT_RING;
        if (s.w() == com.slop.projectminecraft.identity.Identity.PINKY) c.front = CARD_FRONT_PINKY;
        if (s.w() == com.slop.projectminecraft.identity.Identity.INDEX) c.front = CARD_FRONT_INDEX;
        float x0 = s.mcx - s.mw / 2f, x1 = s.mcx + s.mw / 2f;
        c.cracks = cracks(new Random().nextLong(), s.mcx, s.mtop + s.mh * 0.42f, 14, s.mh, 5, x0 + 2, s.mtop + 2, x1 - 2, s.mtop + s.mh - 2);
        return c;
    }

    float time() {
        return now() - start;
    }

    boolean done() {
        return time() >= dur;
    }

    void skip() {
        if (time() < dur - 0.45f) {
            start = now() - (dur - 0.45f);
            for (int i = 0; i < fired.length; i++) fired[i] = true;
        }
    }

    /** Once, when the time passes {@code at}. */
    boolean once(int id, float t, float at) {
        if (fired[id] || t < at) return false;
        fired[id] = true;
        return true;
    }

    void play(SoundEvent s, float pitch, float vol) {
        sound(s, pitch, vol);
    }

    void render(MirrorScreen s, GuiGraphics g, int mouseX, int mouseY) {
        if (kind == UPTIE) uptie(s, g, mouseX, mouseY);
        else extract(s, g, mouseX, mouseY);
    }

    // ------------------------------------------------------------------ uptie

    static final float BREAK = 1.8f, SLAM = 1.86f;

    /**
     * Like Limbus's tier-up: seven-sided fields kindle behind you, iron chains shoot in and bind you, a padlock clamps on; the
     * fields spin up and the chains glow ember-hot and strain; the lock bursts, the chains snap back and fly apart in links, the
     * tier's gold bars slam down, and the UPTIE banner stamps across.
     */
    void uptie(MirrorScreen s, GuiGraphics g, int mouseX, int mouseY) {
        float t = time(), W = s.width, H = s.height, now = now();
        Font font = Minecraft.getInstance().font;
        float out = 1 - span(t, dur - 0.45f, 0.45f);
        float dark = 0.9f * outCubic(span(t, 0, 0.3f)) * out;
        g.fill(0, 0, s.width, s.height, alpha(0xFF050304, dark));
        // you, drawn to the middle (and back to the mirror as it ends)
        float to = inOutCubic(span(t, 0.05f, 0.45f)) * (1 - inOutCubic(span(t, dur - 0.5f, 0.45f)));
        float figScale = s.youScale() * (1 + 0.25f * to);
        float figH = figScale * 1.85f;
        float cx = Mth.lerp(to, s.mcx, W * 0.5f), footY = Mth.lerp(to, s.youFoot(), H * 0.5f + figH * 0.5f);
        float bodyY = footY - figH * 0.52f;
        float heat = span(t, 1.05f, 0.7f) * (1 - span(t, BREAK, 0.5f));
        float flare = span(t, BREAK, 0.08f) * (1 - span(t, BREAK + 0.1f, 1.2f));

        // the seven-sided fields behind you
        float fa = outCubic(span(t, 0.12f, 0.4f)) * out;
        float fs = Mth.lerp(outCubic(span(t, 0.12f, 0.5f)), 1.35f, 1f) * (1 + 0.12f * flare);
        float spin = t * 0.3f + heat * heat * 2.5f * (t - 1.05f) + (t > BREAK ? 1.2f * outCubic(span(t, BREAK, 1f)) : 0);
        float R = Math.min(H * 0.48f, figH * 0.62f);
        glow(g, cx, bodyY, R * 1.6f, alpha(0xFFB04A1A, (0.35f + 0.4f * heat + 0.5f * flare) * fa));
        sprite(g, FIELD_ROPE, cx, bodyY, R * 2.3f * fs, spin, alpha(EMBER, (0.55f + 0.35f * heat + 0.4f * flare) * fa), true);
        sprite(g, FIELD_RUNE, cx, bodyY, R * 1.8f * fs, -spin * 1.6f, alpha(GOLD, (0.45f + 0.3f * heat + 0.4f * flare) * fa), true);
        sprite(g, FIELD_CORE, cx, bodyY, R * 1.05f * fs, spin * 0.6f, alpha(GOLD_HI, (0.5f + 0.4f * flare) * fa), true);
        rays(g, cx, bodyY, Math.max(W, H) * 0.7f, 21, t * 0.25f, alpha(GOLD, 0.2f * flare * out));
        if (Minecraft.getInstance().player != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 100);
            s.drawYou(g, Minecraft.getInstance().player, cx, footY, figScale, mouseX, mouseY, now);
            g.pose().popPose();
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 350);

        // the chains: shoot in, bind, strain, snap back
        float far = Math.max(W, H) * 0.8f, link = Math.max(6, figH * 0.055f), wid = link * 0.62f;
        float snap = inQuad(span(t, BREAK, 0.32f)) * 0.5f, chainA = (1 - span(t, BREAK + 0.15f, 0.3f)) * out;
        for (int i = 0; i < chains.size(); i++) {
            float[] c = chains.get(i);
            float ux = Mth.cos(c[0]) * c[4], uy = Mth.sin(c[0]) * c[4];
            float px = cx + c[2] * figH * 0.3f - uy * c[1] * figH * 0.3f, py = bodyY - figH * 0.05f + ux * c[1] * figH * 0.3f;
            float ax = px - ux * far, ay = py - uy * far, bx = px + ux * far, by = py + uy * far;
            float grow = outCubic(span(t, c[3], 0.24f));
            if (grow <= 0) continue;
            if (once(4 + i, t, c[3] + 0.22f)) {
                play(ModSounds.MIRROR_CHAIN_BIND.get(), 0.9f + i * 0.05f, 0.55f);
                s.shake = Math.max(s.shake, 2.2f);
                s.fx.burst(px, py, 8, 0, 90);
            }
            float rattle = (t < c[3] + 0.4f ? 1.6f * (1 - span(t, c[3] + 0.2f, 0.25f)) * span(t, c[3] + 0.18f, 0.02f) : 0) + heat * 0.9f;
            if (t < BREAK) chain(g, ax, ay, bx, by, 0, grow, link, wid, chainA, heat, rattle, now);
            else {
                chain(g, ax, ay, bx, by, 0, 0.5f - snap, link, wid, chainA, heat, 0, now);
                chain(g, ax, ay, bx, by, 0.5f + snap, 1, link, wid, chainA, heat, 0, now);
            }
            if (heat > 0.5f && s.fx.r.nextFloat() < heat * 0.15f) {
                float k = (s.fx.r.nextFloat() - 0.5f) * 0.6f;
                s.fx.add(SPARK, px + ux * far * k, py + uy * far * k, (s.fx.r.nextFloat() - 0.5f) * 60, -30 - s.fx.r.nextFloat() * 50, 0.4f, 1.2f, EMBER);
            }
        }
        if (heat > 0) s.shake = Math.max(s.shake, 1.6f * heat);
        if (once(1, t, 1.05f)) play(ModSounds.MIRROR_CHAIN_STRAIN.get(), 1.0f, 0.8f);

        // the padlock: clamps on, then bursts (the shackle flies up, the body drops)
        float lx = cx, ly = bodyY - figH * 0.05f, L = Math.max(24, figH * 0.3f);
        float lockIn = span(t, 1.0f, 0.18f);
        if (lockIn > 0) {
            if (once(2, t, 1.18f)) {
                play(ModSounds.MIRROR_LOCK.get(), 1.0f, 0.9f);
                s.shake = Math.max(s.shake, 3.5f);
                s.fx.burst(lx, ly, 16, 0, 120);
            }
            float sc = t < 1.18f ? Mth.lerp(inQuad(lockIn), 1.9f, 1f) : 1 + 0.08f * Mth.sin((t - 1.18f) * 30) * (float) Math.exp(-(t - 1.18f) * 9);
            float la = span(t, 1.0f, 0.06f) * (1 - span(t, BREAK, 0.6f)) * out;
            float bt = Math.max(0, t - BREAK);
            float bodyDy = t > BREAK ? L * 5 * bt * bt : 0, bodyRot = t > BREAK ? -bt * 1.6f : 0;
            float shDy = t > BREAK ? -L * 3.2f * bt + L * 7 * bt * bt : 0, shRot = t > BREAK ? bt * 5 : 0, shDx = t > BREAK ? L * 1.2f * bt : 0;
            float shake = heat * 1.5f * Mth.sin(now * 55);
            glow(g, lx, ly, L * 1.4f, alpha(EMBER, (0.3f + 0.6f * heat) * la));
            float bodyTop = ly - L * sc / 2 + L * sc * 40 / 128f;
            sprite(g, LOCK_SHACKLE, lx + shDx + shake, bodyTop - L * sc * 0.36f + shDy, L * sc * 0.82f, L * sc * 0.82f, shRot, 0, 1, alpha(0xFFFFFFFF, la), false);
            sprite(g, LOCK_BODY, lx + shake, ly + bodyDy, L * sc, L * sc, bodyRot, 0, 1, alpha(0xFFFFFFFF, la), false);
            sprite(g, LOCK_BODY, lx + shake, ly + bodyDy, L * sc, L * sc, bodyRot, 0, 1, alpha(EMBER, heat * 0.5f * la), true);
        }
        if (once(3, t, BREAK)) {
            play(ModSounds.MIRROR_CHAIN_BREAK.get(), 1.0f, 1.0f);
            s.flash = 0.45f;
            s.shake = 8;
            for (float[] c : chains) {
                float ux = Mth.cos(c[0]) * c[4], uy = Mth.sin(c[0]) * c[4];
                float px = cx + c[2] * figH * 0.3f - uy * c[1] * figH * 0.3f, py = bodyY - figH * 0.05f + ux * c[1] * figH * 0.3f;
                s.fx.links(px, py, 5, 240, link);
            }
            s.fx.links(lx, ly, 10, 280, link * 1.2f);
            s.fx.burst(lx, ly, 60, 0, 280);
        }
        // the shockwave
        if (t > BREAK) {
            float k = span(t, BREAK, 0.8f), r = outExpo(k) * Math.max(W, H) * 0.65f;
            ring(g, lx, ly, r * 0.86f, r, alpha(GOLD_HI, 0.7f * (1 - k)));
            float k2 = span(t, BREAK + 0.1f, 0.8f), r2 = outExpo(k2) * Math.max(W, H) * 0.45f;
            ring(g, lx, ly, r2 * 0.9f, r2, alpha(EMBER, 0.5f * (1 - k2)));
        }

        // the tier's bars slam down
        float nx = W * 0.5f, numeralH = H * 0.3f, ny = H * 0.2f + numeralH * 0.5f;
        if (t > SLAM - 0.18f) {
            float k = span(t, SLAM - 0.18f, 0.18f);
            float sc = Mth.lerp(inQuad(k), 3.2f, 1f);
            if (t > SLAM) sc = 1 + 0.12f * Mth.sin((t - SLAM) * 22) * (float) Math.exp(-(t - SLAM) * 7);
            float a = span(t, SLAM - 0.18f, 0.08f) * out;
            glow(g, nx, ny, numeralH * 0.9f * sc, alpha(GOLD, 0.35f * a));
            bars(g, tier, nx, ny, numeralH * 0.8f * sc, a, 1 - span(t, SLAM, 0.35f), now);
        }
        if (once(0, t, SLAM)) {
            s.shake = Math.max(s.shake, 6);
            s.flash = Math.max(s.flash, 0.4f);
            s.fx.burst(nx, ny, 40, 0, 220);
            play(ModSounds.MIRROR_UPTIE_SLAM.get(), 1.0f, 1.0f);
        }
        // the UPTIE banner, and the tier's skill typed out under it
        float bannerAt = SLAM + 0.3f;
        if (t > bannerAt) {
            if (once(12, t, bannerAt)) {
                play(ModSounds.MIRROR_UPTIE_BANNER.get(), 1.0f, 0.9f);
                s.shake = Math.max(s.shake, 2.5f);
            }
            banner(g, font, W, H * 0.72f, t - bannerAt, Component.translatable("gui.projectminecraft.mirror.uptie_banner").getString(), out);
            String line = MirrorScreen.ROMAN[tier - 1] + "  \u00b7  " + s.tw("tier" + tier + "_name").getString();
            int shown = Math.round(line.length() * span(t, bannerAt + 0.25f, 0.55f));
            if (shown > 0) midText(g, font, os(line.substring(0, shown)), W * 0.5f, H * 0.72f + 13, 1.1f, alpha(INK, out), true, true);
        }
        g.pose().popPose();
    }

    /** The tier as Limbus draws it: {@code n} slanted gold bars round (cx, cy), {@code h} tall, white-hot by {@code hot}, a glint passing. */
    static void bars(GuiGraphics g, int n, float cx, float cy, float h, float a, float hot, float time) {
        float bw = h * 0.24f, gap = h * 0.11f, skew = h * 0.14f;
        float total = n * bw + (n - 1) * gap + skew;
        for (int i = 0; i < n; i++) {
            float x = cx - total / 2 + i * (bw + gap);
            float[][] s = slant(x, cy - h / 2, bw, h, skew);
            float[][] sh = slant(x + h * 0.03f, cy - h / 2 + h * 0.04f, bw, h, skew);
            poly(g, sh, alpha(0xFF000000, 0.6f * a), alpha(0xFF000000, 0.6f * a));
            poly(g, s, alpha(lerp(GOLD_HI, 0xFFFFFFFF, hot), a), alpha(lerp(0xFFC07A22, 0xFFFFF0D0, hot), a));
            // a lit left edge and a darker right one
            poly(g, new float[][]{s[0], {s[0][0] + bw * 0.22f, s[0][1]}, {s[3][0] + bw * 0.22f, s[3][1]}, s[3]}, alpha(0xFFFFFFFF, 0.45f * a), alpha(0xFFFFFFFF, 0.15f * a));
            poly(g, new float[][]{{s[1][0] - bw * 0.2f, s[1][1]}, s[1], s[2], {s[2][0] - bw * 0.2f, s[2][1]}}, alpha(0xFF7A4A12, 0.35f * a), alpha(0xFF5A3008, 0.5f * a));
            outline(g, s, Math.max(1, h * 0.02f), alpha(0xFF3A2008, a), 1);
            outline(g, s, Math.max(0.6f, h * 0.008f), alpha(GOLD_HI, a), 1);
            // the glint running down it
            float k = ((time * 0.9f + i * 0.13f) % 1.6f);
            if (k < 1) {
                float y = cy - h / 2 + h * k;
                float l = skew * (1 - k);
                poly(g, new float[][]{{x + l, y - h * 0.05f}, {x + l + bw, y - h * 0.05f}, {x + l + bw - h * 0.014f, y}, {x + l - h * 0.014f, y}},
                        alpha(0xFFFFFFFF, 0.5f * a), alpha(0xFFFFFFFF, 0.1f * a));
            }
        }
    }

    /** A slanted black band with gold edges, spreading out from the middle, and big text stamped onto it. */
    static void banner(GuiGraphics g, Font font, float W, float y, float k, String text, float out) {
        float open = outExpo(span(k, 0, 0.22f));
        float half = W * 0.5f * open, h = 46;
        float cx = W * 0.5f;
        float[][] band = {{cx - half + 10, y - h / 2}, {cx + half + 10, y - h / 2}, {cx + half - 10, y + h / 2}, {cx - half - 10, y + h / 2}};
        poly(g, band, alpha(0xF0120C0A, out), alpha(0xF0080606, out));
        g.fill((int) (cx - half), (int) (y - h / 2) - 1, (int) (cx + half), (int) (y - h / 2), alpha(GOLD, out));
        g.fill((int) (cx - half), (int) (y + h / 2), (int) (cx + half), (int) (y + h / 2) + 1, alpha(GOLD, out));
        hatch(g, cx - half + 14, y - h / 2 + 3, Math.min(60, half), 5, alpha(HATCH, 0.5f * out));
        hatch(g, cx + half - Math.min(60, half) - 14, y + h / 2 - 8, Math.min(60, half), 5, alpha(HATCH, 0.5f * out));
        float st = span(k, 0.06f, 0.14f);
        if (st > 0) {
            float sc = Mth.lerp(outCubic(st), 1.6f, 1f) * 0.62f;
            Component c = osBig(text);
            glow(g, cx, y - 8, 60, alpha(GOLD, 0.3f * st * out));
            bigText(g, font, c, cx + 1.5f, y - 8 + 1.5f, sc, alpha(0xFF000000, st * out), true, false);
            bigText(g, font, c, cx, y - 8, sc, alpha(GOLD_HI, st * out), true, false);
        }
    }

    // ------------------------------------------------------------------ extract

    void extract(MirrorScreen s, GuiGraphics g, int mouseX, int mouseY) {
        float t = time(), W = s.width, H = s.height;
        Font font = Minecraft.getInstance().font;
        float out = 1 - span(t, dur - 0.45f, 0.45f);
        // cracks race across the glass
        float x0 = s.mcx - s.mw / 2f, x1 = s.mcx + s.mw / 2f;
        if (t < 0.75f) {
            lines(g, cracks, outCubic(span(t, 0.05f, 0.6f)), 1.2f, alpha(0xFFF0FAFF, 0.95f));
            for (int i = 0; i < 3; i++) if (once(i, t, 0.08f + i * 0.2f)) play(ModSounds.MIRROR_CRACK.get(), 1.1f + i * 0.15f, 0.7f);
        }
        // ... and it bursts
        if (once(4, t, 0.75f)) {
            s.shake = 5;
            s.flash = 0.5f;
            for (int i = 0; i < 46; i++) {
                float px = x0 + s.fx.r.nextFloat() * s.mw, py = s.mtop + s.fx.r.nextFloat() * s.mh;
                float a = (float) Math.atan2(py - (s.mtop + s.mh * 0.42f), px - s.mcx), sp = 80 + s.fx.r.nextFloat() * 220;
                s.fx.add(SHARD, px, py, Mth.cos(a) * sp, Mth.sin(a) * sp - 80, 0.9f + s.fx.r.nextFloat() * 0.7f, 3 + s.fx.r.nextFloat() * 7, 0xFFD8EEF8);
            }
            s.fx.burst(s.mcx, s.mtop + s.mh * 0.42f, 40, 0, 200);
            play(ModSounds.MIRROR_EXTRACT_SHATTER.get(), 1.0f, 1.0f);
        }
        float dark = 0.82f * outCubic(span(t, 0.75f, 0.3f)) * out;
        g.fill(0, 0, s.width, s.height, alpha(0xFF050304, dark));
        // the card rises, turns over
        float ch = H * 0.5f, cwid = ch * 2 / 3f;
        float rise = outBack(span(t, 0.95f, 0.55f));
        float ccx = W * 0.5f, ccy = Mth.lerp(rise, H + ch, H * 0.44f) + Mth.sin(now() * 2) * 2 * span(t, 1.6f, 0.3f);
        if (once(5, t, 0.95f)) play(ModSounds.MIRROR_CARD.get(), 0.9f, 0.8f);
        if (once(6, t, 1.5f)) play(ModSounds.MIRROR_CARD.get(), 1.3f, 0.9f);
        float flip = inOutCubic(span(t, 1.5f, 0.4f));
        float sx = Math.abs(Mth.cos(Mth.PI * flip));
        boolean front = flip > 0.5f;
        if (t > 0.95f) {
            rays(g, ccx, ccy, Math.max(W, H) * 0.6f, 20, t * 0.3f, alpha(GOLD, 0.2f * span(t, 1.7f, 0.3f) * out));
            glow(g, ccx, ccy, ch * 0.9f, alpha(front ? 0xFF6A8AE0 : GOLD, 0.35f * out));
            float w = cwid * Math.max(0.02f, sx);
            blit(g, front ? this.front : CARD_BACK, ccx - w / 2, ccy - ch / 2, w, ch, alpha(0xFFFFFFFF, out), false);
            // a shine across it as it lands face up
            float sh = span(t, 1.95f, 0.35f);
            if (sh > 0 && sh < 1) {
                float lx = ccx - cwid / 2 + cwid * 1.4f * sh - cwid * 0.2f;
                poly(g, new float[][]{{lx, ccy - ch / 2}, {lx + 10, ccy - ch / 2}, {lx - 14, ccy + ch / 2}, {lx - 24, ccy + ch / 2}},
                        alpha(0xFFFFFFFF, 0.45f * out), alpha(0xFFFFFFFF, 0.1f * out));
            }
        }
        if (t > 2.0f) {
            if (once(7, t, 2.0f)) {
                play(ModSounds.MIRROR_UPTIE_BANNER.get(), 1.1f, 0.8f);
                s.shake = 3;
                s.fx.burst(ccx, ccy + ch * 0.35f, 30, 0, 160);
            }
            banner(g, font, W, ccy + ch * 0.36f, t - 2.0f, Component.translatable("gui.projectminecraft.mirror.extracted_banner").getString(), out);
        }
    }
}
