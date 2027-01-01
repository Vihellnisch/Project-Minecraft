package com.slop.projectminecraft.client.pinky;

import com.mojang.blaze3d.systems.RenderSystem;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.pinky.PinkyNet;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The new teacher's questions, put as an event of the Mirror Dungeon is: what's said on a hanging screen to the left, him in the
 * picture at the top of it; what they may answer to the right. Three rounds, three answers each (wisdom, courage, humanity, in their
 * own words). He weighs the feeling behind each and answers it; there are no wrong ones. Then he says who he is, and they challenge
 * him for the Tiantui seat or leave. Back again, he skips to the end. Art: tools/gen_event_screen.py.
 */
public class QuestionScreen extends Screen {
    static final int ROUNDS = 3, CHOICES = 3;
    static final String K = "screen.projectminecraft.pinky.";
    /** What it's laid out on, and where on that the screen in the frame is; where its picture ends; the words' own place. */
    static final int CW = 1920, CH = 860, SX = 86, SY = 167, SW = 880, SH = 568, PIC = 318, TX = 148, TY = 490, TW = 742, TH = 220;
    static final int CREAM = 0xFFE8C9A0, YOURS = 0xFFA8865E, GREY = 0xFFA8A69C;
    static final ResourceLocation SCENE = tex("scene"), VEIL = tex("veil"), FRAME = tex("frame"), CHAIN = tex("chain"), CHOICE = tex("choice"), CHOICE_ON = tex("choice_on"), STRIP = tex("strip"), SKIP = tex("skip");
    static final ResourceLocation OSWALD = ProjectMinecraft.id("oswald"), BIG = ProjectMinecraft.id("oswald_big");

    final int entity, visits;
    int round;
    final StringBuilder answers = new StringBuilder();
    boolean sent;

    /** Something said: by him, or ({@code yours}) by them. {@code question}: the round it opens (-1: none). */
    record Said(Component text, boolean yours, int question) {}

    final List<Said> log = new ArrayList<>();
    final Deque<Said> next = new ArrayDeque<>();
    /** How much of the last one's out, in letters; the pause after it; how long the answers have been up (-1: they aren't). */
    int shown, rest, ready = -1, age;
    float scroll, scrollWas, back;

    static ResourceLocation tex(String n) {
        return ProjectMinecraft.id("textures/gui/event/" + n + ".png");
    }

    static Component font(Component c, ResourceLocation f) {
        return c.copy().withStyle(s -> s.withFont(f));
    }

    public QuestionScreen(int entity, int visits) {
        super(Component.translatable(K + "title"));
        this.entity = entity;
        this.visits = visits;
        if (visits > 0) round = ROUNDS;
        next.add(new Said(Component.translatable(visits > 0 ? K + "again" : K + "q0"), false, round));
    }

    // ------------------------------------------------------------------ where things go

    float scale() {
        return Math.min(width / (float) CW, height / (float) CH);
    }

    float left() {
        return (width - CW * scale()) / 2;
    }

    float top() {
        return (height - CH * scale()) / 2;
    }

    @Override
    protected void init() {
        if (ready < 0) {
            addRenderableWidget(new Skip());
            return;
        }
        if (round < ROUNDS) for (int a = 0; a < CHOICES; a++) {
            int k = a;
            addRenderableWidget(new Option(a, Component.translatable(K + "q" + round + ".a" + a), () -> pick(k)));
        }
        else {
            addRenderableWidget(new Option(0, Component.translatable(K + "challenge"), () -> send(PinkyNet.Answer.CHALLENGED)));
            addRenderableWidget(new Option(1, Component.translatable(K + "leave"), () -> send(PinkyNet.Answer.LEFT)));
        }
    }

    /** They give answer {@code k}; he answers that, and goes on. */
    void pick(int k) {
        answers.append(k);
        log.add(new Said(Component.translatable(K + "q" + round + ".a" + k), true, -1));
        next.add(new Said(Component.translatable(K + "q" + round + ".a" + k + ".r"), false, -1));
        next.add(new Said(Component.translatable(round + 1 < ROUNDS ? K + "q" + (round + 1) : K + "final"), false, round + 1));
        shown = Integer.MAX_VALUE;
        rest = 12;
        ready = -1;
        back = 0;
        rebuildWidgets();
    }

    private void say() {
        Said s = next.poll();
        log.add(s);
        shown = rest = 0;
        if (s.question >= 0) round = s.question;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PINKY_PAGE.get(), 1, 0.35f));
    }

    private boolean done() {
        return log.isEmpty() || log.get(log.size() - 1).yours || shown >= log.get(log.size() - 1).text.getString().length();
    }

    /** All of it at once. */
    void skip() {
        while (!next.isEmpty()) say();
        shown = Integer.MAX_VALUE;
        back = 0;
    }

    @Override
    public void tick() {
        age++;
        if (age > 8) {
            if (!done()) shown += 2;
            else if (!next.isEmpty()) {
                if (log.isEmpty() || ++rest > 16) say();
            } else if (ready < 0) {
                ready = 0;
                rebuildWidgets();
            }
        }
        if (ready >= 0) ready++;
        scrollWas = scroll;
        float most = Math.max(0, lines().size() * 11 - TH / 4f), to = Mth.clamp(most - back, 0, most);
        back = Mth.clamp(back, 0, most);
        scroll += (to - scroll) * 0.35f;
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

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int n = key - org.lwjgl.glfw.GLFW.GLFW_KEY_1;
        if (ready > 4 && n >= 0 && n < children().size() && children().get(n) instanceof Option o) {
            o.onPress();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        back += (float) dy * 11;
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ drawing it

    record Line(FormattedCharSequence text, int color) {}

    /** Everything said so far, as lines (a quarter of the layout's size: the font's own), with a gap after each. */
    private List<Line> lines() {
        List<Line> l = new ArrayList<>();
        for (int i = 0; i < log.size(); i++) {
            Said s = log.get(i);
            List<FormattedCharSequence> f = font.split(font(s.text, OSWALD), TW / 4 - (s.yours ? 8 : 0));
            int letters = i < log.size() - 1 || s.yours ? Integer.MAX_VALUE : shown;
            for (FormattedCharSequence q : f) {
                if (letters <= 0) break;
                int most = letters;
                l.add(new Line(out -> {
                    int[] n = {0};
                    return q.accept((at, style, c) -> n[0]++ >= most || out.accept(at, style, c));
                }, s.yours ? YOURS : CREAM));
                int[] all = {0};
                q.accept((at, style, c) -> ++all[0] > 0);
                letters = most == Integer.MAX_VALUE ? most : most - all[0] - 1;
            }
            if (i < log.size() - 1) l.add(new Line(FormattedCharSequence.EMPTY, CREAM));
        }
        return l;
    }

    private void text(GuiGraphics g, Component c, float x, float y, float size, int color, boolean shadow) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size, size, 1);
        g.drawString(font, c, 0, 0, color, shadow);
        g.pose().popPose();
    }

    private static void art(GuiGraphics g, ResourceLocation t, int x, int y, int w, int h, float a) {
        g.flush();                                                                            // (writing turns the blending off again)
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, a);
        g.blit(t, x, y, w, h, 0, 0, w, h, w, h);
        g.setColor(1, 1, 1, 1);
    }

    /** A scissor in the layout's own measure. */
    private void clip(GuiGraphics g, float x0, float y0, float x1, float y1, float dy) {
        float s = scale();
        g.enableScissor(Mth.floor(left() + x0 * s), Mth.floor(top() + (y0 + dy) * s), Mth.ceil(left() + x1 * s), Mth.ceil(top() + (y1 + dy) * s));
    }

    private static void corners(GuiGraphics g, int x0, int y0, int x1, int y1, int l, int w, int c) {
        for (int i = 0; i < 4; i++) {
            int x = i % 2 == 0 ? x0 : x1, y = i < 2 ? y0 : y1, sx = i % 2 == 0 ? 1 : -1, sy = i < 2 ? 1 : -1;
            g.fill(Math.min(x, x + sx * l), Math.min(y, y + sy * w), Math.max(x, x + sx * l), Math.max(y, y + sy * w), c);
            g.fill(Math.min(x, x + sx * w), Math.min(y + sy * w, y + sy * l), Math.max(x, x + sx * w), Math.max(y + sy * w, y + sy * l), c);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        float t = age + partial, in = Mth.clamp(t / 9, 0, 1), s = scale();
        g.fill(0, 0, width, height, (int) (0xFF * Mth.clamp(t / 5, 0, 1)) << 24);
        // (it comes down on its chain, and settles)
        float dy = t >= 16 ? 0 : -700 * (1 - in) * (1 - in) + (t > 7 ? Mth.sin((t - 7) * 0.9f) * 12 * (16 - t) / 9 : 0);
        g.pose().pushPose();
        g.pose().translate(left(), top(), 0);
        g.pose().scale(s, s, 1);
        g.pose().translate(0, dy, 0);
        art(g, SCENE, SX, SY, SW, SH, 1);
        g.pose().popPose();
        figure(g, mouseX, mouseY, dy);
        g.pose().pushPose();
        g.pose().translate(left(), top(), 300);                                               // (over him)
        g.pose().scale(s, s, 1);
        g.pose().pushPose();
        g.pose().translate(0, dy, 0);
        art(g, VEIL, SX, SY, SW, SH, 1);
        float roll = t * 5 % (SH + 160) - 80;
        g.fillGradient(SX, SY + (int) Mth.clamp(roll - 50, 0, SH), SX + SW, SY + (int) Mth.clamp(roll, 0, SH), 0x00C8D0B8, 0x0CC8D0B8);
        int x1 = SX + SW - 18, y1 = SY + SH - 14;
        corners(g, SX + 18, SY + 6, x1, y1, 50, 4, 0x90A09E96);
        corners(g, 470, 388, 590, 508, 19, 3, 0x38A09E96);
        long ms = (long) (t * 50);
        text(g, font(Component.literal(String.format(Locale.ROOT, "%02d:%02d:%02d:%02d", ms / 3600000, ms / 60000 % 60, ms / 1000 % 60, ms / 10 % 100)), OSWALD), 132, 186, 2.6f, GREY, false);
        Component rec = font(Component.translatable(K + "rec"), OSWALD);
        text(g, rec, x1 - 26 - font.width(rec) * 2.6f, 186, 2.6f, GREY, false);
        if (age / 12 % 2 == 0) g.fill((int) (x1 - 42 - font.width(rec) * 2.6f), 196, (int) (x1 - 32 - font.width(rec) * 2.6f), 206, 0xFFB03428);
        Component name = font(Component.translatable(K + (round >= ROUNDS && !log.isEmpty() ? "name" : "title")), OSWALD);
        g.fillGradient(TX - 18, 434, TX - 14, 472, CREAM, CREAM);
        text(g, name, TX, 438, 3.4f, CREAM, true);
        words(g, partial, dy);
        art(g, FRAME, 58, 50, 936, 712, 1);
        for (int y = 26; y > -top() / s - 60 - dy; y -= 56) art(g, CHAIN, 510, y, 32, 56, 1);
        g.pose().popPose();
        float c = Mth.clamp((t - 5) / 8, 0, 1);
        if (c > 0.02f) {
            g.pose().pushPose();
            g.pose().translate((1 - c) * 60, 0, 0);
            art(g, STRIP, 1010, 146, 280, 76, c);
            int a = Math.max(5, (int) (255 * c)) << 24;
            text(g, font(Component.translatable(K + "choices"), BIG), 1058, 185, 1.42f, a | 0xF6DDB8, true);
            if (round < ROUNDS) {
                Component n = font(Component.translatable(K + "round", round + 1, ROUNDS), OSWALD);
                text(g, n, 1748 - font.width(n) * 2.8f, 196, 2.8f, a | 0x8C7860, false);
            }
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    /** What's been said, the newest at the foot; what's gone up under the picture can be scrolled back to. */
    private void words(GuiGraphics g, float partial, float dy) {
        g.flush();
        clip(g, SX, TY + 1, SX + SW, TY + TH, dy);
        float y = TY - Mth.lerp(partial, scrollWas, scroll) * 4;
        for (Line l : lines()) {
            if (y > TY - 50 && y < TY + TH) {
                g.pose().pushPose();
                g.pose().translate(TX + (l.color == YOURS ? 32 : 0), y, 0);
                g.pose().scale(4, 4, 1);
                g.drawString(font, l.text, 0, 0, l.color, false);
                g.pose().popPose();
                if (l.color == YOURS && l.text != FormattedCharSequence.EMPTY) g.fill(TX + 8, (int) y + 2, TX + 12, (int) y + 42, 0x80A8865E);
            }
            y += 44;
        }
        g.flush();
        g.disableScissor();
    }

    /** Him, before the gate, with the light behind him; he looks where they point. */
    private void figure(GuiGraphics g, int mouseX, int mouseY, float dy) {
        if (!(minecraft.level != null && minecraft.level.getEntity(entity) instanceof LivingEntity e)) return;
        float s = scale(), x = left() + 526 * s, foot = top() + (552 + dy) * s;
        float to = Mth.clamp((mouseX - x) / (width / 2f), -1, 1), up = Mth.clamp((mouseY - foot + 300 * s) / (height / 2f), -1, 1);
        float body = e.yBodyRot, bodyO = e.yBodyRotO, yaw = e.getYRot(), pitch = e.getXRot(), head = e.yHeadRot, headO = e.yHeadRotO, yawO = e.yRotO, pitchO = e.xRotO;
        e.yBodyRot = e.yBodyRotO = 180 + 14 - to * 10;
        e.yHeadRot = e.yHeadRotO = 180 + 6 - to * 34;
        e.setYRot(e.yHeadRot);
        e.setXRot(up * 14);
        e.yRotO = e.yHeadRot;
        e.xRotO = e.getXRot();
        clip(g, SX, SY, SX + SW, SY + SH, dy);
        g.flush();
        RenderSystem.setShaderColor(0.74f, 0.74f, 0.68f, 1);
        InventoryScreen.renderEntityInInventory(g, x, foot, 160 * s, new Vector3f(0, 0, 0), new Quaternionf().rotateZ(Mth.PI), null, e);
        g.flush();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.disableScissor();
        e.yBodyRot = body;
        e.yBodyRotO = bodyO;
        e.setYRot(yaw);
        e.setXRot(pitch);
        e.yHeadRot = head;
        e.yHeadRotO = headO;
        e.yRotO = yawO;
        e.xRotO = pitchO;
    }

    /** A box on the right: one thing they can say or do. */
    final class Option extends AbstractButton {
        final int n;
        final Runnable then;
        boolean was;

        Option(int n, Component text, Runnable then) {
            super(Math.round(left() + 1032 * scale()), Math.round(top() + (242 + 138 * n) * scale()), Math.round(720 * scale()), Math.round(122 * scale()), text);
            this.n = n;
            this.then = then;
        }

        @Override
        public void onPress() {
            if (ready > 4) then.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            float a = Mth.clamp((ready + partial - n * 2) / 6, 0, 1);
            if (a < 0.02f) return;
            boolean on = isHoveredOrFocused();
            if (on && !was) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.MIRROR_HOVER.get(), 1, 0.5f));
            was = on;
            g.pose().pushPose();
            g.pose().translate(left(), top(), 300);
            g.pose().scale(scale(), scale(), 1);
            g.pose().translate(1032 + (1 - a) * (1 - a) * 90, 242 + 138 * n, 0);
            art(g, on ? CHOICE_ON : CHOICE, 0, 0, 720, 122, a);
            List<FormattedCharSequence> l = font.split(font(getMessage(), OSWALD), 148);
            float y = 61 - l.size() * 22 + 3;
            int color = Math.max(5, (int) (255 * a)) << 24 | (on ? 0xFFF0D8 : CREAM & 0xFFFFFF);
            for (FormattedCharSequence q : l) {
                g.pose().pushPose();
                g.pose().translate(70, y, 0);
                g.pose().scale(4, 4, 1);
                g.drawString(font, q, 0, 0, color, false);
                g.pose().popPose();
                y += 44;
            }
            g.pose().popPose();
        }

        @Override
        public void playDownSound(SoundManager m) {
            m.play(SimpleSoundInstance.forUI(ModSounds.MIRROR_CLICK.get(), 1, 0.8f));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput o) {
            defaultButtonNarrationText(o);
        }
    }

    /** All he's going to say, at once. */
    final class Skip extends AbstractButton {
        Skip() {
            super(Math.round(left() + 850 * scale()), Math.round(top() + 430 * scale()), Math.round(96 * scale()), Math.round(42 * scale()), Component.translatable(K + "skip"));
        }

        @Override
        public void onPress() {
            skip();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            if (age < 14) return;
            g.pose().pushPose();
            g.pose().translate(left(), top(), 300);
            g.pose().scale(scale(), scale(), 1);
            art(g, SKIP, 850, 430, 96, 42, isHoveredOrFocused() ? 1 : 0.86f);
            text(g, font(getMessage(), OSWALD), 858, 438, 2.6f, 0xFF17110C, false);
            g.pose().popPose();
        }

        @Override
        public void playDownSound(SoundManager m) {
            m.play(SimpleSoundInstance.forUI(ModSounds.MIRROR_CLICK.get(), 1, 0.6f));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput o) {
            defaultButtonNarrationText(o);
        }
    }
}
