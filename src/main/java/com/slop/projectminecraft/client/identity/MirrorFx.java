package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The Mirror terminal's motion and effects: a real-time clock (smooth at any frame rate, paused game or not), easing, the
 * Oswald font, gold frames, particles (dust, sparks, glass shards), shake, flash, the shockwave ring and Thread ribbons.
 * Drawn with {@link IdentitySelectScreen}'s triangle helpers.
 */
final class MirrorFx {
    private MirrorFx() {
    }

    static final ResourceLocation OSWALD = ProjectMinecraft.id("oswald"), OSWALD_BIG = ProjectMinecraft.id("oswald_big");
    static final ResourceLocation VIGNETTE = tex("vignette"), GRAIN = tex("grain"), GLOW = tex("glow"), EMBLEM = tex("emblem"), EMBLEM_MIDDLE = tex("emblem_middle"), EMBLEM_THUMB = tex("emblem_thumb"), EMBLEM_RING = tex("emblem_ring"), EMBLEM_PINKY = tex("emblem_pinky"), EMBLEM_INDEX = tex("emblem_index"),
            LOCK = tex("lock"), CARD_FRONT = tex("card_front"), CARD_FRONT_MIDDLE = tex("card_front_middle"), CARD_FRONT_THUMB = tex("card_front_thumb"), CARD_FRONT_RING = tex("card_front_ring"), CARD_FRONT_PINKY = tex("card_front_pinky"), CARD_FRONT_INDEX = tex("card_front_index"), CARD_BACK = tex("card_back"), CHAIN = tex("chain"),
            FIELD_ROPE = tex("field_rope"), FIELD_RUNE = tex("field_rune"), FIELD_CORE = tex("field_core"), LOCK_BODY = tex("lock_body"),
            LOCK_SHACKLE = tex("lock_shackle"), ICON_BACK = tex("icon_back"), ICON_INFO = tex("icon_info"), ICON_EYEPATCH = tex("icon_eyepatch"),
            ICON_SWAP = tex("icon_swap"), ICON_EXPAND = tex("icon_expand"), ICON_HEART = tex("icon_heart"), ICON_SHIELD = tex("icon_shield"),
            ICON_SWORD = tex("icon_sword"), ICON_COFFIN = tex("icon_coffin"), ICON_CHEVRON = tex("icon_chevron"), ICON_PLUS = tex("icon_plus"),
            COIN = tex("coin"), BADGE_FRAME = tex("badge_frame"), BADGE_FILL = tex("badge_fill");
    static final int GOLD = 0xFFF2C14E, GOLD_HI = 0xFFFFECB0, GOLD_DK = 0xFF8A5A1C, INK = 0xFFEDE1C8, DIM = 0xFF9A8E78,
            FAINT = 0xFF5E5448, RED = 0xFFB22226, RED_HI = 0xFFE64C40, PANEL = 0xE8201812, PANEL_DK = 0xF0140F0C, HATCH = 0xFFB4561E,
            OK = 0xFF8FD08A, NO = 0xFFD07A6A, EMBER = 0xFFFF8A2A;

    static ResourceLocation tex(String n) {
        return ProjectMinecraft.id("textures/gui/mirror/" + n + ".png");
    }

    // ------------------------------------------------------------------ time and easing

    static float now() {
        return (System.nanoTime() & 0xFFFFFFFFFFFFL) / 1e9f;
    }

    static float clamp01(float t) {
        return t < 0 ? 0 : t > 1 ? 1 : t;
    }

    /** 0 to 1 as {@code t} goes from {@code a} to {@code a + d}. */
    static float span(float t, float a, float d) {
        return clamp01((t - a) / d);
    }

    static float outCubic(float t) {
        t = clamp01(t);
        float u = 1 - t;
        return 1 - u * u * u;
    }

    static float outExpo(float t) {
        t = clamp01(t);
        return t >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * t);
    }

    static float inOutCubic(float t) {
        t = clamp01(t);
        return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
    }

    static float outBack(float t) {
        t = clamp01(t);
        float c1 = 1.70158f, c3 = c1 + 1, u = t - 1;
        return 1 + c3 * u * u * u + c1 * u * u;
    }

    static float inQuad(float t) {
        t = clamp01(t);
        return t * t;
    }

    static int alpha(int c, float a) {
        return IdentitySelectScreen.alpha(c, a);
    }

    static int lerp(int a, int b, float t) {
        return IdentitySelectScreen.lerp(a, b, clamp01(t));
    }

    static void sound(SoundEvent s, float pitch, float vol) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, vol));
    }

    // ------------------------------------------------------------------ text

    static Component os(String s) {
        return Component.literal(s).withStyle(st -> st.withFont(OSWALD));
    }

    static Component osBig(String s) {
        return Component.literal(s).withStyle(st -> st.withFont(OSWALD_BIG));
    }

    static Component os(Component c) {
        return c.copy().withStyle(st -> st.withFont(OSWALD));
    }

    /** Text drawn {@code scale}x at (x, y) (its left, or centre if {@code centred}), with a soft dark shadow; skipped when invisible. */
    static void text(GuiGraphics g, Font f, Component c, float x, float y, float scale, int color, boolean centred, boolean shadow) {
        if ((color >>> 24) < 6) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        float w = centred ? -f.width(c) / 2f : 0;
        if (shadow) g.drawString(f, c, (int) w + 1, 1, alpha(0xFF000000, (color >>> 24) / 255f * 0.7f), false);
        g.drawString(f, c, (int) w, 0, color, false);
        g.pose().popPose();
    }

    /** Big Oswald (the 36px provider) drawn {@code scale}x with its letters' middle on {@code midY} (measured: they sit 8*scale above y). */
    static void bigText(GuiGraphics g, Font f, Component c, float x, float midY, float scale, int color, boolean centred, boolean shadow) {
        text(g, f, c, x, midY + 8 * scale, scale, color, centred, shadow);
    }

    /** Small Oswald with its letters' middle on {@code midY}. */
    static void midText(GuiGraphics g, Font f, Component c, float x, float midY, float scale, int color, boolean centred, boolean shadow) {
        text(g, f, c, x, midY - 4 * scale, scale, color, centred, shadow);
    }

    /** The scale (at most {@code max}) that fits {@code c} into {@code w}. */
    static float fit(Font f, Component c, float w, float max) {
        return Math.min(max, w / Math.max(1, f.width(c)));
    }

    // ------------------------------------------------------------------ shapes

    static float[][] rect(float x, float y, float w, float h) {
        return new float[][]{{x, y}, {x + w, y}, {x + w, y + h}, {x, y + h}};
    }

    static void quad(BufferBuilder b, Matrix4f m, float x0, float y0, float x1, float y1, int tl, int tr, int br, int bl) {
        b.addVertex(m, x0, y0, 0).setColor(tl);
        b.addVertex(m, x1, y0, 0).setColor(tr);
        b.addVertex(m, x1, y1, 0).setColor(br);
        b.addVertex(m, x0, y0, 0).setColor(tl);
        b.addVertex(m, x1, y1, 0).setColor(br);
        b.addVertex(m, x0, y1, 0).setColor(bl);
    }

    /** A filled parallelogram slanted by {@code skew} (its top shifted right). */
    static float[][] slant(float x, float y, float w, float h, float skew) {
        return new float[][]{{x + skew, y}, {x + w + skew, y}, {x + w, y + h}, {x, y + h}};
    }

    static void poly(GuiGraphics g, float[][] p, int top, int bottom) {
        g.flush();
        BufferBuilder b = IdentitySelectScreen.begin();
        IdentitySelectScreen.poly(b, g.pose().last().pose(), p, 0, top, bottom);
        IdentitySelectScreen.end(b);
    }

    /** A closed outline round polygon p, {@code w} wide; only the first {@code drawn} (0-1) of its length when drawing in. */
    static void outline(GuiGraphics g, float[][] p, float w, int col, float drawn) {
        g.flush();
        BufferBuilder b = IdentitySelectScreen.begin();
        Matrix4f m = g.pose().last().pose();
        float total = 0;
        for (int i = 0; i < p.length; i++) total += dist(p[i], p[(i + 1) % p.length]);
        float left = total * clamp01(drawn);
        for (int i = 0; i < p.length && left > 0; i++) {
            float[] a = p[i], c = p[(i + 1) % p.length];
            float l = dist(a, c);
            float k = Math.min(1, left / l);
            IdentitySelectScreen.line(b, m, a, new float[]{a[0] + (c[0] - a[0]) * k, a[1] + (c[1] - a[1]) * k}, w, 0, col);
            left -= l;
        }
        IdentitySelectScreen.end(b);
    }

    static float dist(float[] a, float[] c) {
        return Mth.sqrt((c[0] - a[0]) * (c[0] - a[0]) + (c[1] - a[1]) * (c[1] - a[1]));
    }

    /**
     * Limbus's gold frame: a dark panel, a gold line round it and a fainter one inset, corners notched; a shimmer runs along
     * the outer line ({@code time}), and it draws in from the top-left as {@code drawn} goes to 1.
     */
    static void frame(GuiGraphics g, float x, float y, float w, float h, float drawn, float time, int fill, float a) {
        float n = Math.min(6, Math.min(w, h) / 4);
        float[][] p = {{x + n, y}, {x + w, y}, {x + w, y + h - n}, {x + w - n, y + h}, {x, y + h}, {x, y + n}};
        if (fill != 0) poly(g, p, alpha(fill, (fill >>> 24) / 255f * a), alpha(lerp(fill, 0xFF0A0806, 0.4f), (fill >>> 24) / 255f * a));
        outline(g, p, 1f, alpha(GOLD_DK, a), drawn);
        outline(g, p, 0.5f, alpha(GOLD, 0.85f * a), drawn);
        float[][] q = {{x + n + 2, y + 2.5f}, {x + w - 2.5f, y + 2.5f}, {x + w - 2.5f, y + h - n - 1}, {x + w - n - 1, y + h - 2.5f}, {x + 2.5f, y + h - 2.5f}, {x + 2.5f, y + n + 2}};
        outline(g, q, 0.5f, alpha(GOLD, 0.25f * a), drawn);
        // the shimmer: a bright stretch travelling round
        if (drawn >= 1) {
            float per = 0;
            for (int i = 0; i < p.length; i++) per += dist(p[i], p[(i + 1) % p.length]);
            float head = (time * 90) % (per + 400) - 60;
            if (head > -60 && head < per + 60) shimmer(g, p, head, 50, alpha(GOLD_HI, 0.9f * a));
        }
        // the corner hatching, orange, top-left like Limbus's panels
        hatch(g, x + 1, y + 1, Math.min(34, w * 0.3f), Math.min(8, h * 0.3f), alpha(HATCH, 0.55f * a * clamp01(drawn * 2 - 1)));
    }

    static void shimmer(GuiGraphics g, float[][] p, float head, float len, int col) {
        g.flush();
        BufferBuilder b = IdentitySelectScreen.begin();
        Matrix4f m = g.pose().last().pose();
        float s = 0;
        for (int i = 0; i < p.length; i++) {
            float[] a = p[i], c = p[(i + 1) % p.length];
            float l = dist(a, c);
            float from = Math.max(s, head - len), to = Math.min(s + l, head);
            if (to > from) {
                float k0 = (from - s) / l, k1 = (to - s) / l;
                float[] u = {a[0] + (c[0] - a[0]) * k0, a[1] + (c[1] - a[1]) * k0}, v = {a[0] + (c[0] - a[0]) * k1, a[1] + (c[1] - a[1]) * k1};
                IdentitySelectScreen.line(b, m, u, v, 1.2f, 0, col);
            }
            s += l;
        }
        IdentitySelectScreen.end(b);
    }

    /** Diagonal stripes in a box. */
    static void hatch(GuiGraphics g, float x, float y, float w, float h, int col) {
        if ((col >>> 24) < 2) return;
        g.flush();
        BufferBuilder b = IdentitySelectScreen.begin();
        Matrix4f m = g.pose().last().pose();
        // (clipped by hand: a scissor wouldn't follow the panels as they slide)
        for (float k = -h; k < w; k += 3.5f) {
            float s0 = Math.max(0, -k), s1 = Math.min(h, w - k);
            if (s1 > s0) IdentitySelectScreen.line(b, m, new float[]{x + k + s0, y + h - s0}, new float[]{x + k + s1, y + h - s1}, 1.1f, 0, col);
        }
        IdentitySelectScreen.end(b);
    }

    /** A texture tinted {@code col} (its alpha too), optionally added on (glows). */
    static void blit(GuiGraphics g, ResourceLocation tex, float x, float y, float w, float h, int col, boolean additive) {
        if ((col >>> 24) < 2) return;
        g.flush();
        RenderSystem.enableBlend();
        if (additive) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor((col >> 16 & 255) / 255f, (col >> 8 & 255) / 255f, (col & 255) / 255f, (col >>> 24) / 255f);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(w / 256f, h / 256f, 1);
        g.blit(tex, 0, 0, 0, 0, 256, 256, 256, 256);
        g.pose().popPose();
        g.flush();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
    }

    /** A soft additive light. */
    static void glow(GuiGraphics g, float cx, float cy, float r, int col) {
        blit(g, GLOW, cx - r, cy - r, r * 2, r * 2, col, true);
    }

    /** A flat ring from r0 to r1 round (cx, cy). */
    static void ring(GuiGraphics g, float cx, float cy, float r0, float r1, int col) {
        if ((col >>> 24) < 2) return;
        g.flush();
        BufferBuilder b = IdentitySelectScreen.begin();
        Matrix4f m = g.pose().last().pose();
        int n = 64;
        int in = alpha(col, (col >>> 24) / 255f * 0.2f);
        for (int i = 0; i < n; i++) {
            float a0 = i / (float) n * Mth.TWO_PI, a1 = (i + 1) / (float) n * Mth.TWO_PI;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            b.addVertex(m, cx + c0 * r0, cy + s0 * r0, 0).setColor(in);
            b.addVertex(m, cx + c0 * r1, cy + s0 * r1, 0).setColor(col);
            b.addVertex(m, cx + c1 * r1, cy + s1 * r1, 0).setColor(col);
            b.addVertex(m, cx + c0 * r0, cy + s0 * r0, 0).setColor(in);
            b.addVertex(m, cx + c1 * r1, cy + s1 * r1, 0).setColor(col);
            b.addVertex(m, cx + c1 * r0, cy + s1 * r0, 0).setColor(in);
        }
        IdentitySelectScreen.end(b);
    }

    /** Light rays turning round (cx, cy). */
    static void rays(GuiGraphics g, float cx, float cy, float r, int n, float turn, int col) {
        if ((col >>> 24) < 2) return;
        g.flush();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        BufferBuilder b = IdentitySelectScreen.begin();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        Matrix4f m = g.pose().last().pose();
        int out = col & 0xFFFFFF;
        for (int i = 0; i < n; i++) {
            float a = turn + i / (float) n * Mth.TWO_PI, w = 0.07f + 0.05f * Mth.sin(i * 2.7f);
            float rr = r * (0.7f + 0.3f * Mth.sin(i * 1.9f));
            b.addVertex(m, cx, cy, 0).setColor(col);
            b.addVertex(m, cx + Mth.cos(a - w) * rr, cy + Mth.sin(a - w) * rr, 0).setColor(out);
            b.addVertex(m, cx + Mth.cos(a + w) * rr, cy + Mth.sin(a + w) * rr, 0).setColor(out);
        }
        IdentitySelectScreen.end(b);
        RenderSystem.defaultBlendFunc();
    }

    /** A tapering ribbon through points {@code p} (head first): {@code head} colour at the front fading to {@code tail}. */
    static void ribbon(GuiGraphics g, List<float[]> p, float width, int head, int tail, boolean additive) {
        if (p.size() < 2) return;
        g.flush();
        BufferBuilder b = IdentitySelectScreen.begin();
        if (additive) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        Matrix4f m = g.pose().last().pose();
        int n = p.size();
        float[] lx = null, ly = null;
        int lc = 0;
        for (int i = 0; i < n; i++) {
            float[] a = p.get(Math.max(0, i - 1)), c = p.get(Math.min(n - 1, i + 1));
            float dx = c[0] - a[0], dy = c[1] - a[1], l = Mth.sqrt(dx * dx + dy * dy);
            if (l < 1e-4f) l = 1;
            float t = i / (float) (n - 1);
            float w = width * (1 - t) * (0.35f + 0.65f * Mth.sin(Mth.PI * Math.min(1, t * 3 + 0.2f)));
            float nx = -dy / l * w / 2, ny = dx / l * w / 2;
            float[] x = {p.get(i)[0] + nx, p.get(i)[0] - nx}, y = {p.get(i)[1] + ny, p.get(i)[1] - ny};
            int col = lerp(head, tail, t);
            if (lx != null) {
                b.addVertex(m, lx[0], ly[0], 0).setColor(lc);
                b.addVertex(m, x[0], y[0], 0).setColor(col);
                b.addVertex(m, x[1], y[1], 0).setColor(col);
                b.addVertex(m, lx[0], ly[0], 0).setColor(lc);
                b.addVertex(m, x[1], y[1], 0).setColor(col);
                b.addVertex(m, lx[1], ly[1], 0).setColor(lc);
            }
            lx = x;
            ly = y;
            lc = col;
        }
        IdentitySelectScreen.end(b);
        RenderSystem.defaultBlendFunc();
    }

    // ------------------------------------------------------------------ turned sprites and chains

    static BufferBuilder beginTex(ResourceLocation tex, boolean additive) {
        RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.enableBlend();
        if (additive) RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        return com.mojang.blaze3d.vertex.Tesselator.getInstance().begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
                com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    static void endTex(BufferBuilder b) {
        com.mojang.blaze3d.vertex.MeshData m = b.build();
        if (m != null) com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(m);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
    }

    /** A quad round (cx, cy), half-sizes hw x hh, turned by {@code ang}, with its own UVs. */
    static void texQuad(BufferBuilder b, Matrix4f m, float cx, float cy, float hw, float hh, float ang, float u0, float v0, float u1, float v1, int col) {
        float c = Mth.cos(ang), s = Mth.sin(ang);
        float[][] k = {{-hw, -hh, u0, v0}, {-hw, hh, u0, v1}, {hw, hh, u1, v1}, {hw, -hh, u1, v0}};
        for (float[] q : k) b.addVertex(m, cx + q[0] * c - q[1] * s, cy + q[0] * s + q[1] * c, 0).setUv(q[2], q[3]).setColor(col);
    }

    /** A texture turned by {@code ang} round its centre (u0-u1 of it across). */
    static void sprite(GuiGraphics g, ResourceLocation tex, float cx, float cy, float w, float h, float ang, float u0, float u1, int col, boolean additive) {
        if ((col >>> 24) < 2) return;
        g.flush();
        BufferBuilder b = beginTex(tex, additive);
        texQuad(b, g.pose().last().pose(), cx, cy, w / 2, h / 2, ang, u0, 0, u1, 1, col);
        endTex(b);
    }

    static void sprite(GuiGraphics g, ResourceLocation tex, float cx, float cy, float size, float ang, int col, boolean additive) {
        sprite(g, tex, cx, cy, size, size, ang, 0, 1, col, additive);
    }

    /**
     * An iron chain from a to b, links {@code link} apart and {@code wid} thick, drawn only from {@code from} to {@code to} (0-1)
     * of its length; {@code heat} lays an ember glow over it and {@code rattle} shakes its links.
     */
    static void chain(GuiGraphics g, float ax, float ay, float bx, float by, float from, float to, float link, float wid, float a, float heat, float rattle, float time) {
        if (a <= 0.01f || to <= from) return;
        float dx = bx - ax, dy = by - ay, len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 1) return;
        float ux = dx / len, uy = dy / len, ang = (float) Math.atan2(dy, dx);
        int n = Math.max(1, (int) (len / link));
        int k0 = (int) Math.floor(from * n), k1 = (int) Math.ceil(to * n);
        g.flush();
        Matrix4f m = g.pose().last().pose();
        for (int pass = 0; pass < (heat > 0.02f ? 3 : 2); pass++) {
            BufferBuilder b = beginTex(CHAIN, pass == 2);
            for (int k = k0; k < k1; k++) {
                boolean face = (k & 1) == 0;
                if (pass < 2 && face != (pass == 0)) continue;
                float d = (k + 0.5f) * link, j = rattle * Mth.sin(time * 40 + k * 1.7f);
                float x = ax + ux * d - uy * j, y = ay + uy * d + ux * j;
                int col = pass == 2 ? alpha(EMBER, heat * a) : alpha(lerp(0xFFFFFFFF, 0xFFFFB070, heat * 0.6f), a);
                texQuad(b, m, x, y, link * 0.68f, wid / 2, ang, face ? 0 : 0.5f, 0, face ? 0.5f : 1, 1, col);
            }
            endTex(b);
        }
    }

    // ------------------------------------------------------------------ cracks

    /** Jagged crack lines out of (cx, cy): {@code n} of them, up to {@code len} long, in steps of {@code step}, kept inside the box. */
    static List<float[][]> cracks(long seed, float cx, float cy, int n, float len, float step, float bx0, float by0, float bx1, float by1) {
        Random r = new Random(seed);
        List<float[][]> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double a = i / (double) n * Math.PI * 2 + r.nextDouble() * 0.5;
            List<float[]> pts = new ArrayList<>();
            float px = cx, py = cy;
            pts.add(new float[]{px, py});
            float l = len * (0.45f + r.nextFloat() * 0.55f);
            for (float s = 0; s < l; s += step) {
                a += (r.nextDouble() - 0.5) * 0.7;
                float nx = px + (float) Math.cos(a) * step, ny = py + (float) Math.sin(a) * step;
                if (nx < bx0 || nx > bx1 || ny < by0 || ny > by1) break;
                pts.add(new float[]{nx, ny});
                px = nx;
                py = ny;
                // a branch now and then
                if (r.nextFloat() < 0.12f && pts.size() > 2) {
                    List<float[]> br = new ArrayList<>();
                    br.add(new float[]{px, py});
                    double b = a + (r.nextBoolean() ? 0.9 : -0.9);
                    float qx = px, qy = py;
                    for (int k = 0; k < 4; k++) {
                        b += (r.nextDouble() - 0.5) * 0.6;
                        qx += (float) Math.cos(b) * step * 0.8f;
                        qy += (float) Math.sin(b) * step * 0.8f;
                        if (qx < bx0 || qx > bx1 || qy < by0 || qy > by1) break;
                        br.add(new float[]{qx, qy});
                    }
                    if (br.size() > 1) out.add(br.toArray(new float[0][]));
                }
            }
            if (pts.size() > 1) out.add(pts.toArray(new float[0][]));
        }
        return out;
    }

    /** The lines, each drawn to {@code progress} (0-1) of its points, thinning toward its end. */
    static void lines(GuiGraphics g, List<float[][]> ls, float progress, float w, int col) {
        if ((col >>> 24) < 2 || progress <= 0) return;
        g.flush();
        BufferBuilder b = IdentitySelectScreen.begin();
        Matrix4f m = g.pose().last().pose();
        for (float[][] l : ls) {
            float upto = (l.length - 1) * clamp01(progress);
            for (int i = 0; i < l.length - 1 && i < upto; i++) {
                float k = Math.min(1, upto - i);
                float[] a = l[i], c = l[i + 1];
                float[] e = {a[0] + (c[0] - a[0]) * k, a[1] + (c[1] - a[1]) * k};
                IdentitySelectScreen.line(b, m, a, e, w * (1 - 0.6f * i / l.length), 0, col);
            }
        }
        IdentitySelectScreen.end(b);
    }

    // ------------------------------------------------------------------ particles

    static final int DUST = 0, SPARK = 1, SHARD = 2, MOTE = 3, LINK = 4;

    static final class P {
        int kind, col;
        float x, y, vx, vy, age, life, size, rot, vr, grav;
        float[][] shape;
    }

    final static class Particles {
        final List<P> list = new ArrayList<>();
        final Random r = new Random();

        P add(int kind, float x, float y, float vx, float vy, float life, float size, int col) {
            P p = new P();
            p.kind = kind;
            p.x = x;
            p.y = y;
            p.vx = vx;
            p.vy = vy;
            p.life = life;
            p.size = size;
            p.col = col;
            p.rot = r.nextFloat() * Mth.TWO_PI;
            p.vr = (r.nextFloat() - 0.5f) * 8;
            if (kind == SPARK) p.grav = 160;
            if (kind == LINK) p.grav = 300;
            if (kind == SHARD) {
                p.grav = 260;
                int k = 3 + r.nextInt(2);
                p.shape = new float[k][];
                for (int i = 0; i < k; i++) {
                    float a = i / (float) k * Mth.TWO_PI + r.nextFloat() * 0.8f, rr = size * (0.5f + r.nextFloat() * 0.7f);
                    p.shape[i] = new float[]{Mth.cos(a) * rr, Mth.sin(a) * rr};
                }
            }
            list.add(p);
            return p;
        }

        /** Chain links flung out of (x, y). */
        void links(float x, float y, int n, float speed, float size) {
            for (int i = 0; i < n; i++) {
                float a = r.nextFloat() * Mth.TWO_PI, s = speed * (0.4f + r.nextFloat());
                add(LINK, x, y, Mth.cos(a) * s, Mth.sin(a) * s - speed * 0.5f, 1.0f + r.nextFloat() * 0.6f, size * (0.7f + r.nextFloat() * 0.5f), 0xFFFFFFFF);
            }
        }

        /** A burst of sparks and glass round (x, y). */
        void burst(float x, float y, int sparks, int shards, float speed) {
            for (int i = 0; i < sparks; i++) {
                float a = r.nextFloat() * Mth.TWO_PI, s = speed * (0.3f + r.nextFloat());
                add(SPARK, x, y, Mth.cos(a) * s, Mth.sin(a) * s - speed * 0.3f, 0.6f + r.nextFloat() * 0.8f, 1 + r.nextFloat() * 1.5f,
                        r.nextFloat() < 0.75f ? GOLD : RED_HI);
            }
            for (int i = 0; i < shards; i++) {
                float a = r.nextFloat() * Mth.TWO_PI, s = speed * (0.4f + r.nextFloat() * 0.9f);
                add(SHARD, x + Mth.cos(a) * 6, y + Mth.sin(a) * 6, Mth.cos(a) * s, Mth.sin(a) * s - speed * 0.4f, 0.9f + r.nextFloat() * 0.7f,
                        3 + r.nextFloat() * 6, 0xFFD8EEF8);
            }
        }

        void tick(float dt) {
            for (int i = list.size() - 1; i >= 0; i--) {
                P p = list.get(i);
                p.age += dt;
                if (p.age >= p.life) {
                    list.remove(i);
                    continue;
                }
                p.vy += p.grav * dt;
                if (p.kind == SPARK || p.kind == SHARD || p.kind == LINK) {
                    p.vx *= (float) Math.pow(0.35, dt);
                }
                p.x += p.vx * dt;
                p.y += p.vy * dt;
                p.rot += p.vr * dt;
            }
        }

        /** The dust ({@code front} false, behind everything) or the sparks and glass ({@code front}, over everything). */
        void render(GuiGraphics g, float time, boolean front) {
            for (P p : list) {
                if ((p.kind == DUST) == front) continue;
                float t = p.age / p.life;
                float a = p.kind == DUST || p.kind == MOTE ? Mth.sin(Mth.PI * t) : 1 - t * t;
                switch (p.kind) {
                    case DUST -> glow(g, p.x, p.y, p.size * (0.8f + 0.2f * Mth.sin(time * 3 + p.rot * 5)), alpha(p.col, 0.45f * a));
                    case MOTE -> glow(g, p.x, p.y, p.size, alpha(p.col, 0.8f * a));
                    case LINK -> {
                        boolean face = (Float.floatToIntBits(p.vr) & 1) == 0;
                        sprite(g, CHAIN, p.x, p.y, p.size * 1.35f, p.size * 0.5f, p.rot, face ? 0 : 0.5f, face ? 0.5f : 1, alpha(0xFFFFFFFF, a), false);
                        sprite(g, CHAIN, p.x, p.y, p.size * 1.35f, p.size * 0.5f, p.rot, face ? 0 : 0.5f, face ? 0.5f : 1, alpha(EMBER, a * (1 - t)), true);
                    }
                    case SPARK -> {
                        List<float[]> s = List.of(new float[]{p.x, p.y}, new float[]{p.x - p.vx * 0.03f, p.y - p.vy * 0.03f});
                        ribbon(g, s, p.size * 1.6f, alpha(GOLD_HI, a), alpha(p.col, 0), true);
                        glow(g, p.x, p.y, p.size * 3, alpha(p.col, 0.5f * a));
                    }
                    case SHARD -> {
                        float c = Mth.cos(p.rot), s = Mth.sin(p.rot), flip = Mth.cos(p.rot * 1.7f);
                        float[][] q = new float[p.shape.length][];
                        for (int i = 0; i < q.length; i++) {
                            float sx = p.shape[i][0] * flip, sy = p.shape[i][1];
                            q[i] = new float[]{p.x + sx * c - sy * s, p.y + sx * s + sy * c};
                        }
                        int body = lerp(0xFF6C8C9C, 0xFFE8F6FF, Math.abs(flip));
                        poly(g, q, alpha(body, 0.85f * a), alpha(lerp(body, 0xFF20303A, 0.5f), 0.85f * a));
                        outline(g, q, 0.6f, alpha(0xFFFFFFFF, 0.9f * a), 1);
                    }
                }
            }
        }
    }
}
