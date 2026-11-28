package com.slop.projectminecraft.client.abno;

import com.slop.projectminecraft.network.RequestFirePayload;
import com.slop.projectminecraft.network.RequestScopePayload;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Request: he lends you his eye. The view narrows to a blue-tinted scope with a magic circle for a reticle; look at what
 * you want shot and left-click to name it (right-click, or the pause menu, calls the deal off). 30 seconds to choose.
 */
public final class SnipeView {
    private SnipeView() {}

    private static boolean active;
    private static BlockPos console;
    private static int cost, ticks, age;

    public static boolean active() {
        return active;
    }

    public static void start(RequestScopePayload p) {
        Minecraft mc = Minecraft.getInstance();
        active = true;
        console = p.console();
        cost = p.cost();
        ticks = 600;
        age = 0;
        mc.setScreen(null);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.MAGIC_CIRCLE.get(), 0.7f, 0.8f));
    }

    public static void end(boolean fire) {
        if (!active) return;
        active = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 look = mc.player.getViewVector(1.0f);
        PacketDistributor.sendToServer(new RequestFirePayload(console, fire, mc.player.getEyePosition(), look));
    }

    public static void tick() {
        if (!active) return;
        age++;
        if (--ticks <= 0) end(false);
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered e) {
        if (!active) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (e.isAttack()) end(true);
        else if (e.isUseItem()) end(false);
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov e) {
        if (active) e.setFOV(e.getFOV() * (0.3 + 0.7 * Math.max(0, 1 - age / 6.0)));
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent e) {
        if (active) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening e) {
        if (active && e.getNewScreen() instanceof PauseScreen) end(false);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        active = false;
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), cx = w / 2, cy = h / 2;
        float r = Math.min(w, h) * 0.42f;
        float spin = (age + e.getPartialTick().getGameTimeDeltaPartialTick(false)) * 0.04f;
        // the tint, and the dark beyond the lens
        g.fill(0, 0, w, h, 0x281C3C90);
        for (int y = 0; y < h; y++) {
            float dy = y + 0.5f - cy;
            int half = Math.abs(dy) >= r ? 0 : (int) Math.sqrt(r * r - dy * dy);
            g.fill(0, y, Math.max(0, cx - half), y + 1, 0xF0020208);
            g.fill(cx + half, y, w, y + 1, 0xF0020208);
        }
        // the reticle: a magic circle (two rings, runes ticking round between them), a broken cross, a dot
        ring(g, cx, cy, r - 2, 0xC08CB8FF);
        ring(g, cx, cy, r * 0.62f, 0x908CB8FF);
        for (int i = 0; i < 24; i++) {
            double a = spin + i * Math.PI / 12;
            int x0 = cx + (int) (Math.cos(a) * r * 0.68), y0 = cy + (int) (Math.sin(a) * r * 0.68);
            g.fill(x0, y0, x0 + 2, y0 + (i % 3 == 0 ? 4 : 2), 0xB0A8CCFF);
        }
        for (int k = 0; k < 6; k++) {
            double a = -spin * 0.6 + k * Math.PI / 3;
            int x0 = cx + (int) (Math.cos(a) * r * 0.62), y0 = cy + (int) (Math.sin(a) * r * 0.62);
            int x1 = cx + (int) (Math.cos(a + Math.PI * 2 / 3) * r * 0.62), y1 = cy + (int) (Math.sin(a + Math.PI * 2 / 3) * r * 0.62);
            line(g, x0, y0, x1, y1, 0x506E9CFF);
        }
        int gap = 6, arm = (int) (r * 0.55f);
        g.fill(cx - arm, cy, cx - gap, cy + 1, 0xE0D8ECFF);
        g.fill(cx + gap, cy, cx + arm, cy + 1, 0xE0D8ECFF);
        g.fill(cx, cy - arm, cx + 1, cy - gap, 0xE0D8ECFF);
        g.fill(cx, cy + gap, cx + 1, cy + arm, 0xE0D8ECFF);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
        // the words
        g.drawCenteredString(mc.font, "REQUEST  -  " + cost + " PE", cx, (int) (cy - r) + 10, 0xFFC9A6E8);
        g.drawCenteredString(mc.font, "Left-click: name the target     Right-click: call it off", cx, (int) (cy + r) - 18, 0xFFB8C8E8);
        g.drawCenteredString(mc.font, (ticks + 19) / 20 + "s", cx, (int) (cy + r) - 30, 0xFF7A8AA8);
    }

    static void ring(GuiGraphics g, int cx, int cy, float r, int color) {
        int n = Math.max(48, (int) (r * 6));
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= n; i++) {
            int x = x0 + Mth.floor((x1 - x0) * (float) i / Math.max(1, n)), y = y0 + Mth.floor((y1 - y0) * (float) i / Math.max(1, n));
            g.fill(x, y, x + 1, y + 1, color);
        }
    }
}
