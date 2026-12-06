package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.identity.Identity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Where the Wild Hunt's eyepatch sits on your face (skins differ): your own face, big, the patch drawn over it; click your
 * eye and the patch moves there (centred on the click). Done keeps it; Reset goes back to over the left eye. Like
 * Vergilius's eye editor.
 */
public class EyepatchScreen extends Screen {
    static final int CELL = 9, GRID = CELL * 16;
    private final Screen back;
    int px, py;

    public EyepatchScreen(Screen back) {
        super(Component.translatable("gui.projectminecraft.eyepatch"));
        this.back = back;
        int[] p = IdentityClient.ownPatch();
        px = p[0];
        py = p[1];
    }

    int gx() {
        return width / 2 - GRID / 2;
    }

    int gy() {
        return height / 2 - GRID / 2 - 14;
    }

    @Override
    protected void init() {
        int y = gy() + GRID + 10, cx = width / 2;
        addRenderableWidget(new MirrorButton(cx - 66, y, 62, 18, Component.translatable("gui.projectminecraft.eyepatch.reset"), () -> {
            px = Identity.PATCH_X;
            py = Identity.PATCH_Y;
        }));
        MirrorButton done = addRenderableWidget(new MirrorButton(cx + 4, y, 62, 18, Component.translatable("gui.done"), this::onClose));
        done.primary = true;
    }

    /** The Mirror terminal's backdrop and a gold frame round the face. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fillGradient(0, 0, width, height, 0xFF15100D, 0xFF0A0807);
        MirrorFx.blit(g, MirrorFx.VIGNETTE, 0, 0, width, height, 0xD8000000, false);
        MirrorFx.frame(g, gx() - 14, gy() - 34, GRID + 28, GRID + 72, 1, MirrorFx.now(), MirrorFx.PANEL, 1);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        Minecraft mc = Minecraft.getInstance();
        int x0 = gx(), y0 = gy();
        MirrorFx.text(g, font, MirrorFx.os(title.getString().toUpperCase()), width / 2f, y0 - 26, 1, MirrorFx.GOLD_HI, true, true);
        g.drawCenteredString(font, Component.translatable("gui.projectminecraft.eyepatch.hint"), width / 2, y0 - 13, MirrorFx.DIM);
        g.fill(x0 - 2, y0 - 2, x0 + GRID + 2, y0 + GRID + 2, 0xFF2A1E14);
        g.fill(x0 - 1, y0 - 1, x0 + GRID + 1, y0 + GRID + 1, MirrorFx.GOLD_DK);
        if (mc.player != null) {
            ResourceLocation skin = mc.player.getSkin().texture();
            g.blit(skin, x0, y0, GRID, GRID, 8, 8, 8, 8, 64, 64);
            g.blit(skin, x0, y0, GRID, GRID, 40, 8, 8, 8, 64, 64);
        }
        // the patch where it'd go (hover) and where it is, on the 16 x 16 face (x 0 is your right: the left of the picture)
        int[] h = topLeft(mouseX, mouseY);
        if (h != null) patch(g, x0, y0, h[0], h[1], 0x60101012);
        patch(g, x0, y0, px, py, 0xF0101012);
        for (int k = 0; k <= 16; k += 2) {
            g.fill(x0 + k * CELL, y0, x0 + k * CELL + 1, y0 + GRID, 0x30000000);
            g.fill(x0, y0 + k * CELL, x0 + GRID, y0 + k * CELL + 1, 0x30000000);
        }
    }

    static void patch(GuiGraphics g, int x0, int y0, int px, int py, int color) {
        for (int y = 0; y < Identity.PATCH_H; y++)
            for (int x = 0; x < Identity.PATCH_W; x++) {
                boolean corner = (x == 0 || x == Identity.PATCH_W - 1) && (y == 0 || y == Identity.PATCH_H - 1);
                if (corner) continue;
                int cx = x0 + (px + x) * CELL, cy = y0 + (py + y) * CELL;
                g.fill(cx, cy, cx + CELL, cy + CELL, color);
            }
    }

    /** The patch's top-left for a click at (mx, my): centred on it, kept on the face. */
    int[] topLeft(double mx, double my) {
        int c = (int) Math.floor((mx - gx()) / CELL), r = (int) Math.floor((my - gy()) / CELL);
        if (c < 0 || r < 0 || c > 15 || r > 15) return null;
        return new int[]{Math.max(0, Math.min(16 - Identity.PATCH_W, c - Identity.PATCH_W / 2)), Math.max(0, Math.min(16 - Identity.PATCH_H, r - Identity.PATCH_H / 2))};
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int[] t = topLeft(mx, my);
        if (t != null && button == 0) {
            px = t[0];
            py = t[1];
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void onClose() {
        IdentityClient.send(Identity.A_PATCH, px, py);
        Minecraft.getInstance().setScreen(back);
    }
}
