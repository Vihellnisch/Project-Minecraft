package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.slop.projectminecraft.identity.Identity;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * Picking an Identity (the LCB-PDA), drawn like Limbus' extraction banners: a pane of glass broken into slanted shards, red
 * light in every crack, each shard holding one of you: as yourself, or in a synced ID's gear. Shards no ID fills yet stay
 * dark (black and blood red, for the ones to come). They fly in when it opens; the one under the mouse leans out and the
 * rest dim; a click flashes it white, bursts it and changes you. The ID key or Esc closes it.
 * <p>
 * Each portrait is cut to its shard with the depth buffer: everything outside the shard is first written as "near" (colour
 * off), so the player model drawn after it only shows inside.
 */
public class IdentitySelectScreen extends Screen {
    /** The pane's shards, corners in 0..1 of the pane (each convex): the big one in the middle first. */
    static final float[][][] SHARDS = {
            {{0.34f, 0}, {0.66f, 0}, {0.62f, 1}, {0.30f, 1}},
            {{0.15f, 0}, {0.34f, 0}, {0.32f, 0.5f}, {0.11f, 0.579f}},
            {{0.66f, 0}, {1, 0}, {1, 0.40f}, {0.645f, 0.55f}},
            {{0.11f, 0.579f}, {0.32f, 0.5f}, {0.30f, 1}, {0, 1}, {0, 0.62f}},
            {{0.645f, 0.55f}, {0.86f, 0.459f}, {0.88f, 1}, {0.62f, 1}},
            {{0, 0}, {0.15f, 0}, {0.11f, 0.579f}, {0, 0.62f}},
            {{0.86f, 0.459f}, {1, 0.40f}, {1, 1}, {0.88f, 1}}};
    /** Each shard's portrait tilt (degrees), like the banner art leaning with its glass. */
    static final float[] TILT = {0, -7, 6, 5, -5, -9, 8};
    static final int EMPTY = -100, LOCKED = -101, YOURSELF = -1;
    static final int RED = 0xFFE0262B, HOT = 0xFFFF6A5A;

    /** What each shard holds: an ID, YOURSELF, LOCKED (an ID not synced yet) or EMPTY. */
    final int[] holds = new int[SHARDS.length];
    final float[] hover = new float[SHARDS.length];
    final float[] flyDir = new float[SHARDS.length * 3];
    float time, lastTime = -1;
    int hovered = -1, chosen = -1;
    float chosenAt;
    final List<float[]> burst = new ArrayList<>();
    float panX, panY, panW, panH;

    public IdentitySelectScreen() {
        super(Component.translatable("gui.projectminecraft.id_wheel"));
        // yourself in the big shard in the middle, your IDs round you
        List<Integer> l = new ArrayList<>();
        l.add(YOURSELF);
        for (int i = 0; i < Identity.COUNT; i++) if ((IdentityClient.synced & (1 << i)) != 0) l.add(i);
        for (int i = 0; i < Identity.COUNT; i++) if ((IdentityClient.synced & (1 << i)) == 0) l.add(LOCKED);
        for (int k = 0; k < holds.length; k++) holds[k] = k < l.size() ? l.get(k) : EMPTY;
        Random r = new Random(7);
        for (int k = 0; k < SHARDS.length; k++) {
            float a = r.nextFloat() * Mth.TWO_PI;
            flyDir[k * 3] = Mth.cos(a);
            flyDir[k * 3 + 1] = Mth.sin(a);
            flyDir[k * 3 + 2] = (r.nextFloat() - 0.5f) * 30;
        }
    }

    @Override
    protected void init() {
        panW = Math.min(width - 40, 440);
        panH = Math.min(height - 80, panW * 0.5f);
        panX = width / 2f - panW / 2;
        panY = height / 2f - panH / 2 - 6;
        if (lastTime < 0) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(com.slop.projectminecraft.registry.ModSounds.ID_OPEN.get(), 1.0f, 0.7f));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fillGradient(0, 0, width, height, 0xD8000000, 0xE8180406);
    }

    // ------------------------------------------------------------------ geometry

    /** Shard k's corners on screen now: flown in, leant out when hovered, scattered when another is picked. */
    float[][] corners(int k) {
        float[][] n = SHARDS[k];
        float[][] p = new float[n.length][2];
        float cx = 0, cy = 0;
        for (int i = 0; i < n.length; i++) {
            // the pane leans a little, like the banner's
            p[i][0] = panX + n[i][0] * panW - (n[i][1] - 0.5f) * panW * 0.06f;
            p[i][1] = panY + n[i][1] * panH;
            cx += p[i][0] / n.length;
            cy += p[i][1] / n.length;
        }
        float in = ease(Mth.clamp((time - k * 1.3f) / 8f, 0, 1));
        float out = chosen >= 0 && k != chosen ? ease(Mth.clamp((time - chosenAt) / 6f, 0, 1)) : 0;
        float away = (1 - in) + out * 1.4f;
        float ox = flyDir[k * 3] * away * 70, oy = flyDir[k * 3 + 1] * away * 50, rot = flyDir[k * 3 + 2] * away * Mth.DEG_TO_RAD;
        float sc = (0.55f + 0.45f * in) * (1 + 0.045f * hover[k]) * (k == chosen ? 1 + 0.06f * ease(Mth.clamp((time - chosenAt) / 4f, 0, 1)) : 1);
        float cs = Mth.cos(rot), sn = Mth.sin(rot);
        for (float[] q : p) {
            float dx = (q[0] - cx) * sc, dy = (q[1] - cy) * sc;
            q[0] = cx + ox + dx * cs - dy * sn;
            q[1] = cy + oy + dx * sn + dy * cs;
        }
        return p;
    }

    static float ease(float t) {
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    static float[] centre(float[][] p) {
        float x = 0, y = 0;
        for (float[] q : p) {
            x += q[0] / p.length;
            y += q[1] / p.length;
        }
        return new float[]{x, y};
    }

    static boolean inside(float[][] p, double x, double y) {
        boolean pos = false, neg = false;
        for (int i = 0; i < p.length; i++) {
            float[] a = p[i], b = p[(i + 1) % p.length];
            double c = (b[0] - a[0]) * (y - a[1]) - (b[1] - a[1]) * (x - a[0]);
            if (c > 0) pos = true;
            if (c < 0) neg = true;
        }
        return !(pos && neg);
    }

    /** The part of convex p on the side of the line through (px, py) where (nx, ny) points (Sutherland–Hodgman, one edge). */
    static float[][] clip(float[][] p, float px, float py, float nx, float ny) {
        List<float[]> out = new ArrayList<>();
        for (int i = 0; i < p.length; i++) {
            float[] a = p[i], b = p[(i + 1) % p.length];
            float da = (a[0] - px) * nx + (a[1] - py) * ny, db = (b[0] - px) * nx + (b[1] - py) * ny;
            if (da >= 0) out.add(a);
            if ((da >= 0) != (db >= 0)) {
                float t = da / (da - db);
                out.add(new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t});
            }
        }
        return out.toArray(new float[0][]);
    }

    int pick(double mx, double my) {
        if (hovered >= 0 && inside(corners(hovered), mx, my)) return hovered;
        for (int k = 0; k < SHARDS.length; k++) if (inside(corners(k), mx, my)) return k;
        return -1;
    }

    boolean pickable(int k) {
        return k >= 0 && holds[k] != EMPTY && holds[k] != LOCKED;
    }

    // ------------------------------------------------------------------ drawing

    static BufferBuilder begin() {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // (the shards wind either way round: draw both faces)
        RenderSystem.disableCull();
        return Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
    }

    static void end(BufferBuilder b) {
        MeshData m = b.build();
        if (m != null) BufferUploader.drawWithShader(m);
        RenderSystem.enableCull();
    }

    /** A convex polygon, its colour fading from top to bottom. */
    static void poly(BufferBuilder b, Matrix4f m, float[][] p, float z, int top, int bottom) {
        float y0 = Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        for (float[] q : p) {
            y0 = Math.min(y0, q[1]);
            y1 = Math.max(y1, q[1]);
        }
        for (int i = 1; i + 1 < p.length; i++)
            for (float[] q : new float[][]{p[0], p[i], p[i + 1]})
                b.addVertex(m, q[0], q[1], z).setColor(lerp(top, bottom, y1 > y0 ? (q[1] - y0) / (y1 - y0) : 0));
    }

    /** A straight band from a to b, w wide. */
    static void line(BufferBuilder b, Matrix4f m, float[] a, float[] c, float w, float z, int col) {
        float dx = c[0] - a[0], dy = c[1] - a[1], l = Mth.sqrt(dx * dx + dy * dy);
        if (l < 1e-3f) return;
        float nx = -dy / l * w / 2, ny = dx / l * w / 2;
        float[][] q = {{a[0] + nx, a[1] + ny}, {c[0] + nx, c[1] + ny}, {c[0] - nx, c[1] - ny}, {a[0] - nx, a[1] - ny}};
        poly(b, m, q, z, col, col);
    }

    static int lerp(int a, int b, float t) {
        int r = 0;
        for (int s = 0; s < 32; s += 8) r |= Math.round(Mth.lerp(t, a >>> s & 255, b >>> s & 255)) << s;
        return r;
    }

    static int alpha(int c, float a) {
        return Math.round(Mth.clamp(a, 0, 1) * (c >>> 24)) << 24 | c & 0xFFFFFF;
    }

    /** Depth only, over everything outside convex p: a far-reaching slab past each edge. */
    static void maskOutside(Matrix4f m, float[][] p, float z) {
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        BufferBuilder b = begin();
        float[] c = centre(p);
        for (int i = 0; i < p.length; i++) {
            float[] a = p[i], e = p[(i + 1) % p.length];
            float dx = e[0] - a[0], dy = e[1] - a[1], l = Mth.sqrt(dx * dx + dy * dy);
            dx /= l;
            dy /= l;
            float nx = -dy, ny = dx;
            if ((c[0] - a[0]) * nx + (c[1] - a[1]) * ny > 0) {
                nx = -nx;
                ny = -ny;
            }
            float big = 4000;
            float[][] q = {{a[0] - dx * big, a[1] - dy * big}, {e[0] + dx * big, e[1] + dy * big},
                    {e[0] + dx * big + nx * big, e[1] + dy * big + ny * big}, {a[0] - dx * big + nx * big, a[1] - dy * big + ny * big}};
            poly(b, m, q, z, 0xFFFFFFFF, 0xFFFFFFFF);
        }
        end(b);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.colorMask(true, true, true, true);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        time = (mc.level == null ? 0 : mc.level.getGameTime() - opened) + partial;
        float dt = lastTime < 0 ? 0 : Mth.clamp(time - lastTime, 0, 2);
        lastTime = time;
        if (chosen < 0) hovered = pick(mouseX, mouseY);
        for (int k = 0; k < SHARDS.length; k++) {
            float want = k == hovered && pickable(k) ? 1 : 0;
            hover[k] += (want - hover[k]) * Math.min(1, dt * 0.55f);
        }
        if (chosen >= 0 && time - chosenAt > 8) {
            onClose();
            return;
        }
        g.flush();
        Matrix4f m = g.pose().last().pose();
        int now = IdentityClient.shown(mc.player);
        // the hovered shard last, so it leans out over its neighbours
        int[] order = new int[SHARDS.length];
        for (int k = 0, j = 0; k < SHARDS.length; k++) if (k != hovered) order[j++] = k;
        if (hovered >= 0) order[SHARDS.length - 1] = hovered;
        for (int k : order) {
            if (time < k * 1.3f) continue;
            float[][] p = corners(k);
            float[] c = centre(p);
            float h0 = p[0][1], h1 = p[0][1];
            for (float[] q : p) {
                h0 = Math.min(h0, q[1]);
                h1 = Math.max(h1, q[1]);
            }
            float sh = h1 - h0;
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            maskOutside(m, p, 900);
            int id = holds[k];
            BufferBuilder b = begin();
            if (id == EMPTY) poly(b, m, p, 0, 0xF0100406, 0xF04A0A0E);
            else if (id == LOCKED) poly(b, m, p, 0, 0xF0060606, 0xF0201012);
            else poly(b, m, p, 0, 0xF0283C44, 0xF00E1418);
            end(b);
            if (id == YOURSELF || id >= 0) {
                int was = IdentityClient.preview;
                IdentityClient.preview = id >= 0 ? id : IdentityClient.SELF;
                float sway = Mth.sin((time + k * 9) * 0.05f) * 12;
                Quaternionf turn = new Quaternionf().rotateZ((float) Math.PI + TILT[k] * Mth.DEG_TO_RAD)
                        .rotateY((float) Math.toRadians((id >= 0 ? -28 : 22) + sway));
                float scale = sh * (k == 0 ? 0.64f : 0.95f);
                // facing set by us, not by where they look in the world (put back after)
                var pl = mc.player;
                float body = pl.yBodyRot, yr = pl.getYRot(), xr = pl.getXRot(), head = pl.yHeadRot, headO = pl.yHeadRotO;
                pl.yBodyRot = 180;
                pl.setYRot(180);
                pl.setXRot(0);
                pl.yHeadRot = pl.yHeadRotO = 180;
                InventoryScreen.renderEntityInInventory(g, c[0], h0 + sh * 0.1f + 1.75f * scale, scale, new Vector3f(0, 0, 0), turn, null, pl);
                pl.yBodyRot = body;
                pl.setYRot(yr);
                pl.setXRot(xr);
                pl.yHeadRot = head;
                pl.yHeadRotO = headO;
                IdentityClient.preview = was;
            }
            RenderSystem.disableDepthTest();
            b = begin();
            // a faint diagonal sheen across the glass
            float sx = c[0] - sh * 0.35f + Mth.sin(time * 0.03f + k) * sh * 0.2f;
            float[][] band = clip(clip(p, sx, h0, 0.8f, -0.6f), sx + sh * 0.12f, h0, -0.8f, 0.6f);
            if (band.length >= 3) poly(b, m, band, 0, 0x22FFFFFF, 0x08FFFFFF);
            if (id == EMPTY || id == LOCKED) {
                // hairline cracks spreading in the dark glass
                for (int i = 0; i < p.length; i++) {
                    float[] a = p[i], e = new float[]{Mth.lerp(0.45f, a[0], c[0]), Mth.lerp(0.45f, a[1], c[1])};
                    line(b, m, a, e, 1, 0, 0x30FF4040);
                }
            }
            // the rest dim while one is hovered; the picked one flashes white
            float dim = 0;
            for (int j = 0; j < SHARDS.length; j++) if (j != k) dim = Math.max(dim, hover[j]);
            if (dim > 0) poly(b, m, p, 0, alpha(0xFF000000, dim * 0.45f), alpha(0xFF000000, dim * 0.45f));
            if (k == chosen) {
                float f = 1 - Mth.clamp((time - chosenAt) / 6f, 0, 1);
                poly(b, m, p, 0, alpha(0xFFFFFFFF, f), alpha(0xFFFFE0E0, f * 0.8f));
            }
            end(b);
            RenderSystem.enableDepthTest();
            // (its words over the glass: past the mask)
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            if (id == LOCKED) g.drawCenteredString(font, Component.translatable("gui.projectminecraft.id_wheel.locked"), (int) c[0], (int) c[1] - 4, 0xFF803030);
            if (id == now && id != EMPTY && id != LOCKED && chosen < 0) {
                String t = Component.translatable("gui.projectminecraft.id_wheel.worn").getString();
                g.drawString(font, t, (int) c[0] - font.width(t) / 2, (int) h0 + 6, HOT, true);
            }
            g.flush();
        }
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        // red light in every crack: a soft glow, a hot core
        RenderSystem.disableDepthTest();
        BufferBuilder b = begin();
        for (int pass = 0; pass < 2; pass++)
            for (int k : order) {
                if (time < k * 1.3f) continue;
                float[][] p = corners(k);
                boolean hot = k == hovered && pickable(k);
                for (int i = 0; i < p.length; i++) {
                    float[] a = p[i], e = p[(i + 1) % p.length];
                    if (pass == 0) line(b, m, a, e, hot ? 7 : 5, 0, alpha(RED, hot ? 0.35f : 0.22f));
                    else {
                        line(b, m, a, e, hot ? 2.2f : 1.5f, 0, hot ? HOT : RED);
                        if (hot) line(b, m, a, e, 0.8f, 0, 0xFFFFE0D8);
                    }
                }
            }
        // the burst when a shard is picked
        for (float[] s : burst) {
            float age = time - s[6];
            if (age < 0 || age > 10) continue;
            float x = s[0] + s[2] * age, y = s[1] + s[3] * age + 0.25f * age * age, r = s[4], a = s[5] + age * 0.3f;
            float[][] tri = new float[3][];
            for (int i = 0; i < 3; i++) {
                float an = a + i * 2.1f;
                tri[i] = new float[]{x + Mth.cos(an) * r, y + Mth.sin(an) * r};
            }
            poly(b, m, tri, 0, alpha(0xFFFFFFFF, 1 - age / 10), alpha(0xFFFF8080, 1 - age / 10));
        }
        end(b);
        // the opening flash
        if (time < 5) g.fill(0, 0, width, height, alpha(0xFFFFFFFF, (1 - time / 5) * 0.55f));
        RenderSystem.enableDepthTest();
        // the name plate: a slanted dark strip, red at its edge
        int py = (int) (panY + panH + 12), pw = 220, px = width / 2 - pw / 2;
        b = begin();
        poly(b, m, new float[][]{{px + 8, py}, {px + pw + 8, py}, {px + pw - 8, py + 18}, {px - 8, py + 18}}, 0, 0xE0141010, 0xE0080606);
        poly(b, m, new float[][]{{px + 8, py}, {px + 14, py}, {px - 2, py + 18}, {px - 8, py + 18}}, 0, RED, RED);
        end(b);
        int left = IdentityClient.cooldownLeft();
        String name;
        int sel = chosen >= 0 ? chosen : hovered;
        if (sel >= 0 && pickable(sel)) name = (holds[sel] < 0 ? Component.translatable("identity.projectminecraft.yourself") : Identity.name(holds[sel], mc.player)).getString();
        else if (sel >= 0) name = Component.translatable("gui.projectminecraft.id_wheel.locked").getString();
        else name = Component.translatable("gui.projectminecraft.id_wheel.pick").getString();
        g.drawCenteredString(font, name, width / 2, py + 5, 0xFFFFFFFF);
        if (left > 0) {
            String cd = Component.translatable("gui.projectminecraft.id_wheel.cooldown", (left + 19) / 20).getString();
            g.drawCenteredString(font, cd, width / 2, py + 22, 0xFFB08080);
        }
        g.drawString(font, title, (int) panX, (int) panY - 12, 0xFFFFFFFF, true);
        g.fill((int) panX, (int) panY - 3, (int) panX + font.width(title), (int) panY - 2, RED);
    }

    long opened;

    @Override
    public void added() {
        super.added();
        Minecraft mc = Minecraft.getInstance();
        opened = mc.level == null ? 0 : mc.level.getGameTime();
    }

    /** (Tours: where shard k sits now, and picking it.) */
    public float[] tourPoint(int k) {
        return centre(corners(k));
    }

    public void tourChoose(int k) {
        choose(k);
    }

    void choose(int k) {
        Minecraft mc = Minecraft.getInstance();
        if (!pickable(k) || mc.player == null) return;
        int id = holds[k];
        if (id == IdentityClient.shown(mc.player) || IdentityClient.cooldownLeft() > 0) {
            if (IdentityClient.cooldownLeft() > 0) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f, 0.5f));
            else onClose();
            return;
        }
        chosen = k;
        chosenAt = time;
        float[] c = centre(corners(k));
        Random r = new Random();
        for (int i = 0; i < 18; i++) {
            float a = r.nextFloat() * Mth.TWO_PI, v = 2 + r.nextFloat() * 5;
            burst.add(new float[]{c[0], c[1], Mth.cos(a) * v, Mth.sin(a) * v - 2, 3 + r.nextFloat() * 6, r.nextFloat() * 6, time});
        }
        mc.getSoundManager().play(SimpleSoundInstance.forUI(com.slop.projectminecraft.registry.ModSounds.ID_SHATTER.get(), 1.0f, 0.8f));
        IdentityClient.send(Identity.A_TRANSFORM, id, 0);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && chosen < 0) {
            int k = pick(x, y);
            if (k >= 0) choose(k);
            else onClose();
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (IdentityClient.WHEEL_KEY.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
