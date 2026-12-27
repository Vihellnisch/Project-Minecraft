package com.slop.projectminecraft.client.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.mojang.blaze3d.systems.RenderSystem;
import com.slop.projectminecraft.index.IndexNet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** Three slips laid out: they take one (or none, and go). */
public class ChoiceScreen extends Screen {
    static final int W = 122, H = 150, GAP = 12;
    final IndexNet.Offer offer;
    private final float[] up = new float[3];

    public ChoiceScreen(IndexNet.Offer offer) {
        super(Component.translatable("screen.projectminecraft.index.pick" + (offer.forged() ? "_forged" : "")));
        this.offer = offer;
    }

    private int x(int i) {
        int n = offer.texts().size();
        return width / 2 - (n * W + (n - 1) * GAP) / 2 + i * (W + GAP);
    }

    private int over(double mx, double my) {
        int y = (height - H) / 2;
        for (int i = 0; i < offer.texts().size(); i++) if (mx >= x(i) && mx < x(i) + W && my >= y - 8 && my < y + H) return i;
        return -1;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = over(mx, my);
        if (i < 0 || button != 0) return super.mouseClicked(mx, my, button);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.INDEX_PAGE.get(), 1));
        PacketDistributor.sendToServer(new IndexNet.Pick(i));
        onClose();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(g);
        int y = (height - H) / 2, on = over(mouseX, mouseY);
        g.drawCenteredString(font, title, width / 2, y - 26, 0xFFE8E4D8);
        for (int i = 0; i < offer.texts().size(); i++) {
            up[i] += ((i == on ? 1 : 0) - up[i]) * 0.3f;
            g.pose().pushPose();
            g.pose().translate(x(i), y - up[i] * 7, 0);
            RenderSystem.enableBlend();
            g.blit(SlipScreen.PAPER, 0, 0, W, H, 0, 0, SlipScreen.W * 2, SlipScreen.H * 2, SlipScreen.W * 2, SlipScreen.H * 2);
            List<FormattedCharSequence> lines = new ArrayList<>();
            float k = 0.85f;
            for (String part : offer.texts().get(i).split("\n")) lines.addAll(font.split(Component.literal(part), (int) ((W - 26) / k)));
            g.pose().pushPose();
            g.pose().translate(13, 20, 0);
            g.pose().scale(k, k, 1);
            for (int l = 0; l < lines.size(); l++) g.drawString(font, lines.get(l), 0, l * 11, SlipScreen.INK, false);
            g.drawString(font, offer.limits().get(i), 0, (int) ((H - 44) / k), SlipScreen.FAINT, false);
            g.pose().popPose();
            g.flush();
            RenderSystem.enableBlend();
            g.blit(offer.forged() ? SlipScreen.FORGED : SlipScreen.SEAL, W - 34, H - 34, 24, 24, 0, 0, 64, 64, 64, 64);
            g.pose().popPose();
        }
    }
}
