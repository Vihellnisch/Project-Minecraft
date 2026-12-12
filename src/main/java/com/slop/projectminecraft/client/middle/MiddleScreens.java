package com.slop.projectminecraft.client.middle;

import com.slop.projectminecraft.middle.Middle;
import com.slop.projectminecraft.middle.VengeanceBook;
import com.slop.projectminecraft.network.MiddleActionPayload;
import com.slop.projectminecraft.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** The Middle's screens: your tattoo chart (Enhancement Ink), the Book of Vengeance. */
public final class MiddleScreens {
    private MiddleScreens() {}

    static final int INK = 0xFF1C1020, PANEL = 0xF0140C1C, EDGE = 0xFF6A2A86, GOLD = 0xFFE0AE3E, GOLD_HI = 0xFFF6D26E, PINK = 0xFFFF5AB8,
            PURPLE = 0xFFB040FF, DIM = 0xFF7A6A86;

    public static void tattoos() {
        Minecraft.getInstance().setScreen(new TattooScreen());
    }

    public static void book(InteractionHand hand) {
        Minecraft.getInstance().setScreen(new BookScreen(hand));
    }

    static void send(int action, int arg, String text) {
        PacketDistributor.sendToServer(new MiddleActionPayload(action, arg, text));
    }

    /** A purple-black panel with a gold edge. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF000000);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, EDGE);
        g.fill(x, y, x + w, y + h, PANEL);
        g.fill(x, y, x + w, y + 1, GOLD);
        g.fill(x, y + h - 1, x + w, y + h, GOLD);
    }

    static int ownTattoos() {
        Minecraft mc = Minecraft.getInstance();
        int[] l = mc.player == null ? null : MiddleClient.LOOKS.get(mc.player.getId());
        return l == null ? 0 : l[1];
    }

    // ------------------------------------------------------------------ the tattoo chart

    /**
     * Your body, turning to follow the mouse (your tattoos on it), and the tree beside it: Fists, Body, Vengeance, three rows
     * each. Inked nodes glow; the next in a column shows gold if you've the ink; the rest wait. Click to ink one.
     */
    static class TattooScreen extends Screen {
        static final int W = 320, H = 200, NODE = 24;
        static final String[] COLUMNS = {"fists", "body", "vengeance"};

        TattooScreen() {
            super(Component.translatable("gui.projectminecraft.tattoos"));
        }

        int x0() {
            return width / 2 - W / 2;
        }

        int y0() {
            return height / 2 - H / 2;
        }

        int nodeX(int i) {
            return x0() + 130 + (i / 3) * 62 + 19;
        }

        int nodeY(int i) {
            return y0() + 50 + (i % 3) * 46;
        }

        int hovered(double mx, double my) {
            for (int i = 0; i < Middle.TATTOOS.length; i++)
                if (mx >= nodeX(i) && mx < nodeX(i) + NODE && my >= nodeY(i) && my < nodeY(i) + NODE) return i;
            return -1;
        }

        static int ink() {
            Minecraft mc = Minecraft.getInstance();
            return mc.player == null ? 0 : mc.player.isCreative() ? 99 : mc.player.getInventory().countItem(ModItems.ENHANCEMENT_INK.get());
        }

        @Override
        public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
            g.fillGradient(0, 0, width, height, 0xD0100818, 0xE0050208);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float partial) {
            super.render(g, mx, my, partial);
            Minecraft mc = Minecraft.getInstance();
            int x0 = x0(), y0 = y0(), have = ownTattoos(), ink = ink();
            float age = (mc.player == null ? 0 : mc.player.tickCount) + partial;
            panel(g, x0, y0, W, H);
            g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), x0 + 10, y0 + 8, PINK, true);
            Component inkLine = Component.translatable("gui.projectminecraft.tattoos.ink", ink);
            g.renderFakeItem(new ItemStack(ModItems.ENHANCEMENT_INK.get()), x0 + W - 28 - font.width(inkLine), y0 + 4);
            g.drawString(font, inkLine, x0 + W - 10 - font.width(inkLine), y0 + 8, GOLD_HI, true);
            // you
            g.fill(x0 + 8, y0 + 24, x0 + 120, y0 + H - 8, 0x80000000);
            if (mc.player != null) InventoryScreen.renderEntityInInventoryFollowsMouse(g, x0 + 8, y0 + 24, x0 + 120, y0 + H - 8, 46, 0.0625f, mx, my, mc.player);
            // the tree
            for (int c = 0; c < 3; c++) {
                Component head = Component.translatable("gui.projectminecraft.tattoos." + COLUMNS[c]);
                g.drawCenteredString(font, head, nodeX(c * 3) + NODE / 2, y0 + 32, GOLD);
            }
            for (int i = 0; i < Middle.TATTOOS.length; i++) {
                boolean inked = (have & (1 << i)) != 0, open = Middle.open(have, i), afford = ink >= Middle.inkCost(i);
                int x = nodeX(i), y = nodeY(i);
                if (i % 3 > 0) g.fill(x + NODE / 2 - 1, y - 22, x + NODE / 2 + 1, y, (have & (1 << (i - 1))) != 0 ? PURPLE : 0xFF3A2A46);
                int border = inked ? PURPLE : open && afford ? GOLD : open ? 0xFF8A6A3A : 0xFF3A2A46;
                if (inked) {
                    int a = (int) (90 + 60 * Mth.sin(age * 0.15f + i));
                    g.fill(x - 3, y - 3, x + NODE + 3, y + NODE + 3, (a << 24) | 0xB040FF);
                }
                g.fill(x - 1, y - 1, x + NODE + 1, y + NODE + 1, border);
                g.fill(x, y, x + NODE, y + NODE, inked ? 0xFF3A1250 : INK);
                String mark = switch (i % 3) {
                    case 0 -> "I";
                    case 1 -> "II";
                    default -> "III";
                };
                g.drawCenteredString(font, mark, x + NODE / 2, y + 8, inked ? 0xFFFFE0FF : open ? GOLD_HI : DIM);
                g.pose().pushPose();
                g.pose().translate(x + NODE / 2f, y + NODE + 3, 0);
                g.pose().scale(0.75f, 0.75f, 1);
                Component name = Component.translatable("tattoo.projectminecraft." + Middle.TATTOOS[i]);
                g.drawCenteredString(font, name, 0, 0, inked ? 0xFFE8A8FF : open ? 0xFFD8C8E0 : DIM);
                g.pose().popPose();
            }
            int h = hovered(mx, my);
            if (h >= 0) {
                boolean inked = (have & (1 << h)) != 0, open = Middle.open(have, h);
                List<FormattedCharSequence> lines = new ArrayList<>();
                lines.add(Component.translatable("tattoo.projectminecraft." + Middle.TATTOOS[h]).withStyle(ChatFormatting.LIGHT_PURPLE).getVisualOrderText());
                lines.addAll(font.split(Component.translatable("tattoo.projectminecraft." + Middle.TATTOOS[h] + ".desc").withStyle(ChatFormatting.GRAY), 180));
                Component state = inked ? Component.translatable("gui.projectminecraft.tattoos.inked").withStyle(ChatFormatting.DARK_PURPLE)
                        : !open ? Component.translatable("gui.projectminecraft.tattoos.locked").withStyle(ChatFormatting.DARK_GRAY)
                        : Component.translatable("gui.projectminecraft.tattoos.cost", Middle.inkCost(h)).withStyle(ink >= Middle.inkCost(h) ? ChatFormatting.GOLD : ChatFormatting.RED);
                lines.add(state.getVisualOrderText());
                g.renderTooltip(font, lines, mx, my);
            }
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            int h = hovered(mx, my), have = ownTattoos();
            if (h >= 0 && button == 0 && (have & (1 << h)) == 0 && Middle.open(have, h) && ink() >= Middle.inkCost(h)) {
                send(MiddleActionPayload.TATTOO, h, "");
                return true;
            }
            return super.mouseClicked(mx, my, button);
        }
    }

    // ------------------------------------------------------------------ the Book of Vengeance

    /** The names in the Book you're holding, how many times over (pips), a cross to erase each; a line to write one in. */
    static class BookScreen extends Screen {
        static final int W = 260, H = 250, ROW = 10;
        final InteractionHand hand;
        EditBox field;

        BookScreen(InteractionHand hand) {
            super(Component.translatable("item.projectminecraft.book_of_vengeance"));
            this.hand = hand;
        }

        int x0() {
            return width / 2 - W / 2;
        }

        int y0() {
            return height / 2 - H / 2;
        }

        ItemStack book() {
            Minecraft mc = Minecraft.getInstance();
            return mc.player == null ? ItemStack.EMPTY : mc.player.getItemInHand(hand);
        }

        @Override
        protected void init() {
            int x0 = x0(), y = y0() + H - 26;
            field = addRenderableWidget(new EditBox(font, x0 + 10, y, W - 80, 16, Component.translatable("gui.projectminecraft.book.write")));
            field.setMaxLength(32);
            field.setHint(Component.translatable("gui.projectminecraft.book.hint").withStyle(ChatFormatting.DARK_GRAY));
            addRenderableWidget(Button.builder(Component.translatable("gui.projectminecraft.book.write"), b -> write()).bounds(x0 + W - 66, y - 1, 56, 18).build());
        }

        void write() {
            String t = field.getValue().trim();
            if (t.isEmpty()) return;
            send(MiddleActionPayload.WRITE, 0, t);
            field.setValue("");
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            if ((key == 257 || key == 335) && field.isFocused()) {
                write();
                return true;
            }
            return super.keyPressed(key, scan, mods);
        }

        @Override
        public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
            g.fillGradient(0, 0, width, height, 0xD0100818, 0xE0050208);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        int erasing(double mx, double my) {
            int x = x0() + W - 20, y = y0() + 30;
            List<VengeanceBook.Entry> list = VengeanceBook.entries(book());
            for (int i = 0; i < list.size(); i++) if (mx >= x && mx < x + 9 && my >= y + i * ROW && my < y + i * ROW + 9) return i;
            return -1;
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float partial) {
            int x0 = x0(), y0 = y0();
            panel(g, x0, y0, W, H);
            super.render(g, mx, my, partial);
            g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), x0 + 10, y0 + 8, PINK, true);
            List<VengeanceBook.Entry> list = VengeanceBook.entries(book());
            Component count = Component.translatable("gui.projectminecraft.book.count", list.size(), VengeanceBook.MAX_NAMES);
            g.drawString(font, count, x0 + W - 10 - font.width(count), y0 + 8, DIM, false);
            g.fill(x0 + 8, y0 + 22, x0 + W - 8, y0 + 23, EDGE);
            if (list.isEmpty()) g.drawCenteredString(font, Component.translatable("gui.projectminecraft.book.empty"), x0 + W / 2, y0 + 100, DIM);
            int hover = erasing(mx, my);
            for (int i = 0; i < list.size(); i++) {
                VengeanceBook.Entry e = list.get(i);
                int y = y0 + 30 + i * ROW;
                String name = font.plainSubstrByWidth(e.name(), 120);
                g.drawString(font, name, x0 + 12, y, e.key().startsWith("p:") ? 0xFFFFE0F0 : e.key().startsWith("n:") ? 0xFFE8C8A0 : 0xFFD8D0E0, false);
                for (int k = 0; k < VengeanceBook.MAX_STACKS; k++) {
                    int px = x0 + 140 + k * 8;
                    g.fill(px, y + 1, px + 6, y + 7, k < e.stacks() ? (e.stacks() >= 8 ? PINK : PURPLE) : 0xFF2A1A36);
                }
                g.drawString(font, "x", x0 + W - 18, y, hover == i ? 0xFFFF6060 : 0xFF8A5A6A, false);
            }
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            int i = erasing(mx, my);
            if (i >= 0 && button == 0) {
                send(MiddleActionPayload.ERASE, i, "");
                return true;
            }
            return super.mouseClicked(mx, my, button);
        }
    }
}
