package com.slop.projectminecraft.client.thumb;

import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * Lei Heng's dadao, left of your hotbar while you fight him: a Tigermark Round and twelve rounds in a row (gold loaded, dark
 * spent), his Savage rounds after them in red, and a red tiger stripe while you're his Chosen Prey. Hidden out of his fights.
 */
public final class ThumbHud {
    private ThumbHud() {}

    /** FxPayload.THUMB_ROUNDS data: rounds | savage << 5 | prey << 10 | shown << 11; 0 off. */
    public static int data;
    static ItemStack round;

    /** When (and in which world) his fight last told us: gone quiet for 3 s, or another world, and the counter goes. */
    static long at;
    static Object world;

    public static void clear() {
        data = 0;
    }

    public static void set(int d) {
        Minecraft mc = Minecraft.getInstance();
        data = d;
        world = mc.level;
        at = mc.level == null ? 0 : mc.level.getGameTime();
    }

    static void expire() {
        Minecraft mc = Minecraft.getInstance();
        if (data != 0 && (mc.level == null || mc.level != world || mc.level.getGameTime() - at > 60)) data = 0;
    }

    public static void render(GuiGraphics g, DeltaTracker t) {
        Minecraft mc = Minecraft.getInstance();
        expire();
        if ((data & 1 << 11) == 0 || com.slop.projectminecraft.client.CinematicCamera.locksInput() || mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
        if (round == null) round = new ItemStack(ModItems.TIGERMARK_ROUND.get());
        int rounds = data & 31, savage = data >> 5 & 31;
        boolean prey = (data & 1 << 10) != 0;
        float age = mc.player.tickCount + t.getGameTimeDeltaPartialTick(true);
        int w = 18 + 12 * 4 + (savage > 0 ? 3 + savage * 4 : 0) + (prey ? 12 : 0);
        int x = g.guiWidth() / 2 - 91 - 8 - w, y = g.guiHeight() - 20;
        if (!mc.player.getOffhandItem().isEmpty() && mc.options.mainHand().get() == HumanoidArm.RIGHT) x -= 29;
        g.renderFakeItem(round, x, y);
        int px = row(g, x + 18, y, rounds, savage, age);
        if (prey) {
            // the tiger's mark: three red slashes
            int mx = px + 3, my = y + 3;
            int c = 0xFFE03030;
            for (int s = 0; s < 3; s++)
                for (int r = 0; r < 9; r++) g.fill(mx + s * 3 + (8 - r) / 3, my + r, mx + s * 3 + (8 - r) / 3 + 2, my + r + 1, c);
        }
    }

    /** The cylinder: twelve rounds in a row (gold loaded, dark spent), the Savage ones after them in pulsing red. Returns where it ends. */
    public static int row(GuiGraphics g, int px, int y, int rounds, int savage, float age) {
        for (int i = 0; i < 12; i++, px += 4) pip(g, px, y + 3, i < rounds ? (rounds <= 3 ? 0xFFFFB040 : 0xFFE0AE3E) : 0xFF3A2A1A);
        if (savage > 0) {
            px += 3;
            int c = pulse(age);
            for (int i = 0; i < savage; i++, px += 4) pip(g, px, y + 3, c);
        }
        return px;
    }

    /** Whether his fight's counter is up (the Capo ID's own goes a row higher then). */
    public static boolean shown() {
        expire();
        return (data & 1 << 11) != 0;
    }

    /** A Tigermark Round, then the cylinder (the Capo ID's own counter). */
    public static void cylinder(GuiGraphics g, int x, int y, int rounds, int savage, float age, boolean reloading) {
        if (round == null) round = new ItemStack(ModItems.TIGERMARK_ROUND.get());
        g.renderFakeItem(round, x, y);
        if (reloading && ((int) (age / 4)) % 2 == 0) rounds = 0;      // (blinking empty while the strip's fed in)
        row(g, x + 18, y, rounds, savage, age);
    }

    /** One round standing upright: a brass case, its tip. */
    static void pip(GuiGraphics g, int x, int y, int c) {
        g.fill(x - 1, y - 1, x + 3, y + 11, 0xC0140A06);
        g.fill(x, y + 2, x + 2, y + 10, c);
        g.fill(x, y, x + 2, y + 2, c == 0xFF3A2A1A ? c : 0xFFB02818);
    }

    static int pulse(float age) {
        float k = 0.5f + 0.5f * Mth.sin(age * 0.3f);
        int r = (int) Mth.lerp(k, 0xC0, 0xFF), gr = (int) Mth.lerp(k, 0x20, 0x50);
        return 0xFF000000 | r << 16 | gr << 8 | 0x20;
    }
}
