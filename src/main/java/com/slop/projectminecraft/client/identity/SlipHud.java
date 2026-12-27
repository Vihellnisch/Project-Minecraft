package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.arsenal.GloveClient;
import com.slop.projectminecraft.identity.IndexSlips;
import com.slop.projectminecraft.network.IndexSlipPayload;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * The Index Messenger's slip as it comes to them (identity/IndexSlips): paper over the moves by the hotbar, ink running down its rule for
 * the time there is, stamped when it's kept, inked over when it isn't; the seal over whoever it marks; the nine seals of Grace, and Karma.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class SlipHud {
    private SlipHud() {}

    static final int W = 120, H = 50, OVER = 36;
    static final ResourceLocation PAPER = gui("kit_slip"), RUN = gui("kit_slip_run"), SEALS = gui("kit_grace"), STAMP = gui("stamp"), FORGED = gui("seal_forged"),
            MARK = ProjectMinecraft.id("textures/entity/index/fx_mark.png");
    static final int INK = 0x1C1D26, FAINT = 0x54606E, BLUE = 0x1F5FA8;

    @Nullable private static IndexSlipPayload now;
    private static int age, over, left, stirred;
    /** Whoever's marked, and for how long the seal's been on them. */
    private static int mark = -1, marked;

    private static ResourceLocation gui(String n) {
        return ProjectMinecraft.id("textures/gui/index/" + n + ".png");
    }

    public static void receive(IndexSlipPayload p) {
        if (p.mark() != mark) marked = 0;
        boolean open = p.state() == IndexSlipPayload.NEW || p.state() == IndexSlipPayload.MORE;
        mark = open ? p.mark() : -1;
        left = p.left();
        if (p.state() == IndexSlipPayload.NEW) age = 0;
        if (p.state() == IndexSlipPayload.MORE) stirred = 6;
        over = open ? 0 : 1;
        now = p;
    }

    /** Which of the four moves (as the HUD has them) it asks for now; -1: none. */
    static int asks() {
        if (now == null || over > 0) return -1;
        return switch (now.kind()) {
            case IndexSlips.VOLITION, IndexSlips.FORGED -> 0;
            case IndexSlips.WILL -> 1;
            case IndexSlips.BRAND, IndexSlips.BLADE -> 2;
            case IndexSlips.FAITH -> 3;
            default -> -1;
        };
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            now = null;
            mark = -1;
            return;
        }
        if (mc.isPaused() || now == null) return;
        age++;
        marked++;
        if (left > 0) left--;
        if (stirred > 0) stirred--;
        if (over > 0 && ++over > (now.state() == IndexSlipPayload.GONE ? 8 : OVER) || !IndexKitClient.wearing(mc.player)) {
            now = null;
            mark = -1;
        }
    }

    // ------------------------------------------------------------------ the slip

    /** Its left edge at {@code x}, its foot at {@code y}. */
    static void slip(GuiGraphics g, Minecraft mc, int x, int y, float partial) {
        if (now == null) return;
        int state = now.state(), k = now.kind();
        boolean obeyed = state == IndexSlipPayload.OBEYED, failed = state == IndexSlipPayload.FAILED, gone = state == IndexSlipPayload.GONE;
        float in = Mth.clamp((age + partial) / 6, 0, 1), o = over + partial;
        in = 1 - (1 - in) * (1 - in);
        float al = over == 0 ? 1 : gone ? 1 - Mth.clamp(o / 8, 0, 1) : Mth.clamp((OVER - o) / 9, 0, 1), dark = failed ? Mth.clamp(o / 7, 0, 1) : 0;
        if (al < 0.05f) return;
        int a = (int) (al * 255) << 24;
        g.pose().pushPose();
        g.pose().translate(x + (1 - in) * (W + 20) + (failed && over < 9 ? Mth.sin(o * 3) * 2 : 0), y - H + (gone ? o * 2 : 0) - (stirred > 0 ? 1 : 0), 0);
        paper(g, PAPER, al * (1 - dark * dark));
        if (dark > 0) paper(g, RUN, al * dark);
        // the ink down its rule: what's gone of the time, red once there's little left
        float ran = Mth.clamp(1 - (left - partial) / Math.max(1, now.ticks()), 0, 1);
        if (over == 0) {
            int foot = 5 + Math.round(39 * ran), c = ran > 0.72f ? 0xB03A2C : 0x15203A;
            g.fill(7, 5, 9, foot, c | a);
            g.fill(6, foot - 2, 10, foot, c | a);
            g.fill(7, foot, 9, foot + 1, c | a);
        }
        int ink = (failed && dark > 0.5f ? 0x9CC8EC : INK) | a, faint = (failed && dark > 0.5f ? 0x6C90B4 : FAINT) | a;
        String key = key(k);
        float ty = 6;
        if (key != null) {
            // the key it's on, as a cap
            int kw = (int) (mc.font.width(key) * 0.7f) + 6;
            g.fill(13, 6, 13 + kw, 16, (over == 0 ? BLUE : 0x4A5668) | a);
            text(g, mc, Component.literal(key).getVisualOrderText(), 16, 8.4f, 0.7f, 0xF2F6FA | a);
            Component name = Component.translatable("gui.projectminecraft.slip." + IndexSlips.KINDS[k]);
            text(g, mc, name.getVisualOrderText(), 17 + kw, 8, Math.min(0.85f, (W - 26f - kw) / mc.font.width(name)), ink);
            ty = 20;
        }
        Component says = obeyed && now.boon() > 0 ? Component.translatable("gui.projectminecraft.slip.boon." + IndexSlips.BOONS[now.boon()])
                : Component.translatable("gui.projectminecraft.slip." + IndexSlips.KINDS[k] + ".says");
        float size = key != null ? 0.8f : 0.95f;
        List<FormattedCharSequence> lines = mc.font.split(says, (int) ((obeyed && now.boon() > 0 ? 66 : 100) / size));
        if (key == null) ty = Math.max(6, 23 - lines.size() * 5.2f);
        for (FormattedCharSequence l : lines) {
            text(g, mc, l, 13, ty, size, obeyed && now.boon() > 0 ? BLUE | a : ink);
            ty += 10.5f * size;
        }
        if (over == 0) {
            if (k == IndexSlips.VOLITION) for (int i = 0; i < IndexSlips.BLOWS; i++) g.fill(13 + i * 9, 39, 20 + i * 9, 42, (i < now.count() ? BLUE : 0xB9B4A6) | a);
            if (k == IndexSlips.BOW && now.count() > 0) text(g, mc, Component.translatable("gui.projectminecraft.slip.bow.now").getVisualOrderText(), 13, 38, 0.7f, BLUE | a);
        }
        g.flush();
        RenderSystem.enableBlend();
        if (k == IndexSlips.FORGED) {
            g.setColor(1, 1, 1, al * 0.8f);
            g.blit(FORGED, 92, 23, 22, 22, 0, 0, 64, 64, 64, 64);
        }
        if (obeyed) {
            float t = Mth.clamp(o / 4, 0, 1), s = 2.2f - 1.2f * t;
            g.pose().translate(98, 27, 0);
            g.pose().scale(s, s, 1);
            g.setColor(1, 1, 1, al * t);
            g.blit(STAMP, -20, -20, 40, 40, 0, 0, 192, 192, 192, 192);
        }
        g.setColor(1, 1, 1, 1);
        g.pose().popPose();
    }

    private static void paper(GuiGraphics g, ResourceLocation of, float al) {
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, al);
        g.blit(of, 0, 0, W, H, 0, 0, W * 2, H * 2, W * 2, H * 2);
        g.setColor(1, 1, 1, 1);
    }

    private static void text(GuiGraphics g, Minecraft mc, FormattedCharSequence s, float x, float y, float size, int colour) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size, size, 1);
        g.drawString(mc.font, s, 0, 0, colour, false);
        g.pose().popPose();
    }

    @Nullable
    private static String key(int kind) {
        return switch (kind) {
            case IndexSlips.VOLITION, IndexSlips.FORGED -> "LMB";
            case IndexSlips.WILL -> "RMB";
            case IndexSlips.BRAND, IndexSlips.BLADE -> "Sh+R";
            case IndexSlips.FAITH -> GloveClient.WHEEL_KEY.getTranslatedKeyMessage().getString();
            default -> null;
        };
    }

    // ------------------------------------------------------------------ Grace

    /** The nine seals, their top left at {@code x}, {@code y} (74 across); all of them alight at nine. */
    static void grace(GuiGraphics g, int x, int y, int grace, float age) {
        g.fill(x, y, x + 74, y + 10, 0xC00C0D12);
        g.fill(x, y, x + 1, y + 10, grace >= IndexSlips.GRACE ? 0xFFE2F6FF : 0xFF58B8FF);
        g.flush();
        RenderSystem.enableBlend();
        boolean all = grace >= IndexSlips.GRACE;
        for (int i = 0; i < IndexSlips.GRACE; i++) {
            int u = all ? 64 : i < grace ? 32 : 0;
            if (all) {
                float b = 0.8f + 0.2f * Mth.sin(age * 0.25f - i * 0.7f);
                g.setColor(b, b, 1, 1);
            }
            g.blit(SEALS, x + 2 + i * 8, y + 1, 8, 8, u, 0, 32, 32, 96, 32);
        }
        g.setColor(1, 1, 1, 1);
    }

    /** Karma, a stain come in over the shield's bar from its end ({@code x} to {@code x}+{@code w}): that much of it there'll never be. */
    static void stain(GuiGraphics g, int x, int y, int w, int h, int karma) {
        if (karma <= 0) return;
        int from = x + w - Math.round(w * karma / (float) IndexSlips.KARMA);
        g.fill(from, y - 1, x + w, y + h + 1, 0xFF0A1020);
        for (int i = 0; i < h + 2; i++) {
            int out = (i * 7 + 3) % 4;
            g.fill(Math.max(x, from - out), y - 1 + i, from, y + i, 0xFF0A1020);
        }
    }

    // ------------------------------------------------------------------ the mark

    /** The seal over whoever it's to be done to. (Only they see it.) */
    public static void mark(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mark < 0 || mc.level == null || mc.options.hideGui || com.slop.projectminecraft.client.CinematicCamera.active()) return;
        Entity e = mc.level.getEntity(mark);
        if (e == null || !e.isAlive()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), t = marked + partial, in = Mth.clamp(t / 6, 0, 1);
        Vec3 cam = event.getCamera().getPosition();
        Vec3 at = e.getPosition(partial).add(0, e.getBbHeight() + 0.55 + 0.05 * Mth.sin(t * 0.12f), 0).subtract(cam);
        float size = (float) Mth.clamp(at.length() * 0.045, 0.3, 0.9) * (2.2f - 1.2f * in), roll = (1 - in) * 1.6f + 0.08f * Mth.sin(t * 0.07f);
        Vec3 left = new Vec3(event.getCamera().getLeftVector()), up = new Vec3(event.getCamera().getUpVector());
        Vec3 u = left.scale(-Mth.cos(roll) * size).add(up.scale(Mth.sin(roll) * size)), w = up.scale(Mth.cos(roll) * size).add(left.scale(Mth.sin(roll) * size));
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucentEmissive(MARK);
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f m = new Matrix4f();
        put(vc, m, at.subtract(u).subtract(w), 0, 1, in);
        put(vc, m, at.add(u).subtract(w), 1, 1, in);
        put(vc, m, at.add(u).add(w), 1, 0, in);
        put(vc, m, at.subtract(u).add(w), 0, 0, in);
        buffers.endBatch(type);
    }

    private static void put(VertexConsumer vc, Matrix4f m, Vec3 p, float u, float v, float a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(1, 1, 1, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
