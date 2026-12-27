package com.slop.projectminecraft.client.pinky;

import com.slop.projectminecraft.pinky.PinkyNet;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The new teacher's questions: three rounds, three answers each (wisdom, courage, humanity, in their own words). He weighs the
 * feeling behind each and answers it; there are no wrong ones. Then he says who he is, and they challenge him for the Tiantui seat
 * or leave. Back again, he skips to the end.
 */
public class QuestionScreen extends Screen {
    static final int ROUNDS = 3, CHOICES = 3, PANEL = 0xE0100C0E, EDGE = 0xFF8A1A14, TEXT = 0xFFE8E0D8, NAME = 0xFFD8A040;
    static final String K = "screen.projectminecraft.pinky.";

    final int entity, visits;
    int round, picked = -1;
    final StringBuilder answers = new StringBuilder();
    boolean sent;

    public QuestionScreen(int entity, int visits) {
        super(Component.translatable(K + "title"));
        this.entity = entity;
        this.visits = visits;
        if (visits > 0) round = ROUNDS;
    }

    int panelW() {
        return Math.min(380, width - 40);
    }

    int textTop() {
        return height / 2 - 84;
    }

    @Override
    protected void init() {
        int w = panelW(), x = (width - w) / 2 + 10, bw = w - 20, y = height / 2 + 4;
        if (picked >= 0) {
            addRenderableWidget(Button.builder(Component.translatable(K + "continue"), b -> {
                picked = -1;
                round++;
                rebuildWidgets();
            }).bounds(x, y + 48, bw, 20).build());
        } else if (round < ROUNDS) {
            for (int a = 0; a < CHOICES; a++) {
                int k = a;
                addRenderableWidget(Button.builder(Component.translatable(K + "q" + round + ".a" + a), b -> {
                    picked = k;
                    answers.append(k);
                    rebuildWidgets();
                }).bounds(x, y + a * 24, bw, 20).build());
            }
        } else {
            addRenderableWidget(Button.builder(Component.translatable(K + "challenge").withStyle(ChatFormatting.RED), b -> send(PinkyNet.Answer.CHALLENGED))
                    .bounds(x, y + 24, bw, 20).build());
            addRenderableWidget(Button.builder(Component.translatable(K + "leave"), b -> send(PinkyNet.Answer.LEFT)).bounds(x, y + 48, bw, 20).build());
        }
    }

    void send(int choice) {
        if (!sent) PacketDistributor.sendToServer(new PinkyNet.Answer(entity, answers.toString(), choice));
        sent = true;
        onClose();
    }

    @Override
    public void onClose() {
        if (!sent) {
            sent = true;
            PacketDistributor.sendToServer(new PinkyNet.Answer(entity, answers.toString(), PinkyNet.Answer.WALKED));
        }
        super.onClose();
    }

    /** What he's saying now. */
    Component line() {
        if (picked >= 0) return Component.translatable(K + "q" + (round) + ".a" + picked + ".r");
        if (round < ROUNDS) return Component.translatable(K + "q" + round);
        return visits > 0 ? Component.translatable(K + "again") : Component.translatable(K + "final");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // (the panel goes in with the background, under the buttons; the words over it)
        super.render(g, mouseX, mouseY, partial);
        int w = panelW(), x0 = (width - w) / 2, y0 = textTop() - 18;
        boolean named = round >= ROUNDS;
        g.drawString(font, Component.translatable(K + (named ? "name" : "title")), x0 + 10, y0 + 6, NAME);
        if (round < ROUNDS)
            g.drawString(font, Component.translatable(K + "round", round + 1, ROUNDS), x0 + w - 10 - font.width(Component.translatable(K + "round", round + 1, ROUNDS)),
                    y0 + 6, 0xFF8C8478);
        List<FormattedCharSequence> lines = font.split(line(), w - 20);
        int y = textTop() + 2;
        for (FormattedCharSequence l : lines) {
            g.drawString(font, l, x0 + 10, y, TEXT);
            y += 11;
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(g);
        int w = panelW(), x0 = (width - w) / 2, y0 = textTop() - 18, y1 = height / 2 + 78;
        g.fill(x0, y0, x0 + w, y1, PANEL);
        g.renderOutline(x0, y0, w, y1 - y0, EDGE);
    }
}
