package com.slop.projectminecraft.client.index;

import com.mojang.blaze3d.systems.RenderSystem;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.index.IndexNet;
import com.slop.projectminecraft.index.Slip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A slip, held up: the words, how long they have, and the seal it was sent under. Nothing on it says how it's going; there's a stamp
 * across it once it's done. (Look closely at the seal: on a forged one, a petal's missing.)
 */
public class SlipScreen extends Screen {
    static final int W = 180, H = 220, INK = 0xFF23242C, FAINT = 0xFF6A6A72;
    static final ResourceLocation PAPER = gui("slip"), PAPER_RUN = gui("slip_run"), PAPER_NOTICE = gui("slip_notice"), SEAL = gui("seal"), FORGED = gui("seal_forged"), STAMP = gui("stamp");

    final IndexNet.OpenSlip slip;
    boolean sure;

    static ResourceLocation gui(String n) {
        return ProjectMinecraft.id("textures/gui/index/" + n + ".png");
    }

    public SlipScreen(IndexNet.OpenSlip slip) {
        super(Component.translatable("item.projectminecraft.index_slip"));
        this.slip = slip;
    }

    @Override
    protected void init() {
        int y = Math.min(height - 24, (height + H) / 2 + 2);
        if (slip.state() == Slip.OPEN) addRenderableWidget(Button.builder(Component.translatable("screen.projectminecraft.index.tear" + (sure ? "_sure" : "")), b -> {
            if (sure) {
                PacketDistributor.sendToServer(new IndexNet.Tear(slip.id()));
                onClose();
            } else {
                sure = true;                                                                  // (it's asked twice: it costs them)
                rebuildWidgets();
            }
        }).bounds(width / 2 - 92, y, 90, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.projectminecraft.index.fold"), b -> onClose())
                .bounds(slip.state() == Slip.OPEN ? width / 2 + 2 : width / 2 - 45, y, 90, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(g);
        int x = (width - W) / 2, y = Math.max(2, (height - H) / 2 - 10);
        boolean black = slip.state() == Slip.NOTICE;
        int ink = black ? 0xFFE8E6E0 : INK, faint = black ? 0xFF9AB4C8 : FAINT;
        RenderSystem.enableBlend();
        g.blit(black ? PAPER_NOTICE : slip.state() == Slip.RUN ? PAPER_RUN : PAPER, x, y, W, H, 0, 0, W * 2, H * 2, W * 2, H * 2);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (String part : slip.text().split("\n")) lines.addAll(font.split(Component.literal(part), W - 36));
        int ly = y + 30, step = lines.size() > 13 ? 10 : 11;
        for (FormattedCharSequence l : lines) {
            g.drawString(font, l, x + 18, ly, ink, false);
            ly += step;
        }
        if (!slip.limit().isEmpty()) g.drawString(font, Component.translatable("screen.projectminecraft.index.limit", slip.limit()), x + 18, y + H - 32, faint, false);
        g.flush();                                                                            // (writing turns the blending off again)
        RenderSystem.enableBlend();
        g.blit(slip.forged() ? FORGED : SEAL, x + W - 46, y + H - 46, 32, 32, 0, 0, 64, 64, 64, 64);
        if (slip.state() == Slip.STAMPED) g.blit(STAMP, x + W / 2 - 48, y + H / 2 - 20, 96, 96, 0, 0, 192, 192, 192, 192);
    }
}
