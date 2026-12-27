package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.identity.Identity;
import java.util.Random;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Wild Hunt's mirror (the Erlking fallen, his coffin cracking like a mirror): the world darkens, a tall mirror shows you
 * in the Wild Hunt's gear, turning, as cracks spread across it; then it shatters into shards and the light comes back.
 */
public final class MirrorVision {
    private MirrorVision() {}

    static final int LENGTH = 130, SHATTER = 104;
    static int t = -1, world;

    public static void start() {
        start(0);
    }

    public static void start(int id) {
        world = id;
        t = 0;
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.0f));
    }

    static void tick() {
        if (t < 0) return;
        t++;
        Minecraft mc = Minecraft.getInstance();
        if (t == 30 || t == 60 || t == 84) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_HIT, 0.6f + t / 200f, 0.9f));
        if (t == SHATTER) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(com.slop.projectminecraft.registry.ModSounds.ID_SHATTER.get(), 1.0f, 1.0f));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_BREAK, 0.6f, 1.0f));
        }
        if (t >= LENGTH) t = -1;
    }

    public static void render(GuiGraphics g, DeltaTracker dt) {
        if (t < 0) return;
        Minecraft mc = Minecraft.getInstance();
        float now = t + dt.getGameTimeDeltaPartialTick(true);
        int w = g.guiWidth(), h = g.guiHeight();
        float in = Mth.clamp(now / 14f, 0, 1), out = Mth.clamp((LENGTH - now) / 16f, 0, 1);
        int dark = (int) (200 * Math.min(in, out));
        g.fill(0, 0, w, h, dark << 24);
        int mw = Math.min(110, w / 3), mh = Math.min(190, (int) (h * 0.72f)), mx = w / 2 - mw / 2, my = h / 2 - mh / 2;
        if (now < SHATTER) {
            // the frame and the glass, you in the Wild Hunt's gear turning in it
            int a = (int) (255 * in);
            boolean middle = world == 1, thumb = world == Identity.THUMB, ring = world == Identity.RING, pinky = world == Identity.PINKY, index = world == Identity.INDEX;
            g.fill(mx - 4, my - 4, mx + mw + 4, my + mh + 4, a << 24 | (index ? 0x141826 : pinky ? 0x1A0608 : ring ? 0x1A2440 : thumb ? 0x3A0A12 : middle ? 0x2A1236 : 0x3A2A1C));
            g.fill(mx - 2, my - 2, mx + mw + 2, my + mh + 2, a << 24 | (index ? 0xD8B860 : pinky ? 0xA8141C : ring ? 0xE4E2DC : thumb ? 0xD8A040 : middle ? 0xC89A3A : 0x8C6A3A));
            g.fill(mx, my, mx + mw, my + mh, a << 24 | (index ? 0x0A1424 : pinky ? 0x0C0608 : ring ? 0x100E14 : thumb ? 0x200608 : middle ? 0x180A20 : 0x0E161C));
            if (mc.player != null && in > 0.5f) {
                int was = IdentityClient.preview;
                IdentityClient.preview = index ? Identity.INDEX : pinky ? Identity.PINKY : ring ? Identity.RING : thumb ? Identity.THUMB : middle ? IdentityClient.SELF : Identity.WILD_HUNT;
                com.slop.projectminecraft.client.middle.MiddleClient.preview = middle;
                Quaternionf turn = new Quaternionf().rotateZ((float) Math.PI).rotateY((float) Math.toRadians(150 + now * 1.6f));
                g.enableScissor(mx, my, mx + mw, my + mh);
                InventoryScreen.renderEntityInInventory(g, mx + mw / 2f, my + mh - 10, mh * 0.36f, new Vector3f(0, 0, 0), turn, null, mc.player);
                g.disableScissor();
                IdentityClient.preview = was;
                com.slop.projectminecraft.client.middle.MiddleClient.preview = false;
            }
            // cracks spreading from where the blow landed
            cracks(g, mx, my, mw, mh, Mth.clamp((now - 20) / (SHATTER - 24f), 0, 1));
            if (mc.player != null) g.drawCenteredString(mc.font, index ? net.minecraft.network.chat.Component.translatable("gui.projectminecraft.vision.index", mc.player.getName())
                    : pinky ? net.minecraft.network.chat.Component.translatable("gui.projectminecraft.vision.pinky", mc.player.getName())
                    : ring ? net.minecraft.network.chat.Component.translatable("gui.projectminecraft.vision.ring", mc.player.getName())
                    : thumb ? net.minecraft.network.chat.Component.translatable("gui.projectminecraft.vision.thumb", mc.player.getName())
                    : world == 1 ? net.minecraft.network.chat.Component.translatable("gui.projectminecraft.vision.middle", mc.player.getName())
                    : Identity.name(Identity.WILD_HUNT, mc.player), w / 2, my + mh + 10, (int) (255 * in) << 24 | 0xE8DCC0);
        } else {
            // shattered: shards flying out, a white flash fading
            float k = (now - SHATTER) / (LENGTH - SHATTER);
            int flash = (int) (230 * Math.max(0, 1 - k * 3));
            g.fill(0, 0, w, h, flash << 24 | 0xFFFFFF);
            Random r = new Random(1071);
            for (int i = 0; i < 46; i++) {
                float sx = mx + r.nextFloat() * mw, sy = my + r.nextFloat() * mh;
                float vx = (sx - w / 2f) * (0.04f + r.nextFloat() * 0.05f), vy = (sy - h / 2f) * (0.04f + r.nextFloat() * 0.05f) - 1.2f;
                float x = sx + vx * (now - SHATTER) * 2, y = sy + vy * (now - SHATTER) * 2 + 0.25f * (now - SHATTER) * (now - SHATTER);
                int s = 2 + r.nextInt(6), alpha = (int) (220 * (1 - k));
                g.fill((int) x, (int) y, (int) x + s, (int) y + s / 2 + 1, alpha << 24 | (r.nextBoolean() ? 0xC8E6F0 : 0x8C6A3A));
            }
        }
    }

    static void cracks(GuiGraphics g, int x, int y, int w, int h, float grow) {
        int cx = x + w * 3 / 5, cy = y + h / 3;
        Random r = new Random(4071);
        for (int i = 0; i < 14; i++) {
            double a = i / 14.0 * Math.PI * 2 + r.nextDouble() * 0.3;
            float px = cx, py = cy;
            int len = (int) ((30 + r.nextInt(90)) * grow);
            for (int s = 0; s < len; s += 3) {
                a += (r.nextDouble() - 0.5) * 0.45;
                float nx = px + (float) Math.cos(a) * 3, ny = py + (float) Math.sin(a) * 3;
                if (nx < x || nx > x + w - 1 || ny < y || ny > y + h - 1) break;
                g.fill((int) nx, (int) ny, (int) nx + 1, (int) ny + 1, 0xE0F0FAFF);
                px = nx;
                py = ny;
            }
        }
    }
}
