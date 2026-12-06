package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.abno.GiftSlots;
import com.slop.projectminecraft.client.abno.FellGearClient;
import com.slop.projectminecraft.network.ArsenalActionPayload;
import com.slop.projectminecraft.registry.ModItems;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The PDA slot and the gift slots, on a low strip growing out of the inventory's bottom-left corner: the PDA, an etched
 * line, then the gifts in a row (more rows only when the screen is too narrow for them). The right side is where vanilla
 * lists your effects, and the top of the left side is kept free for other mods' columns there (Extra Armor Slots puts its
 * armor columns at the top-left, 86 high, with page buttons under them on narrow screens).
 * <p>
 * Drawn from the inventory's own texture as part of the window's background (so tooltips and the carried item draw over
 * it): its bottom edge runs on into the inventory's, its fill flows in, only its outer corners are rounded. Hidden while
 * the recipe book is open.
 */
public final class InventoryPanel {
    private InventoryPanel() {}

    static final ResourceLocation TEX = ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png");
    static final int B = 4, PAD = 3, S = 18, DIV = 7, INV_H = 166;
    static final int FILL = 0xFFC6C6C6, WHITE = 0xFFFFFFFF, BLACK = 0xFF000000;

    static int gifts() {
        return Math.max(0, GiftSlots.max());
    }

    /** Gifts per row: up to 4, fewer when the space left of the inventory is narrow. */
    static int cols(InventoryScreen s) {
        if (gifts() == 0) return 0;
        int room = (s.getGuiLeft() - 2 - (B + PAD + S + DIV + PAD)) / S;
        return Math.max(1, Math.min(Math.min(gifts(), 4), room));
    }

    static int rows(InventoryScreen s) {
        return gifts() == 0 ? 1 : (gifts() + cols(s) - 1) / cols(s);
    }

    /** The panel's outer box: x, y, width (to the inventory's left edge), height. */
    static int[] box(InventoryScreen s) {
        int w = B + PAD + S + (gifts() > 0 ? DIV + cols(s) * S : 0) + PAD;
        int h = B + PAD + rows(s) * S + PAD + B;
        return new int[]{s.getGuiLeft() - w, s.getGuiTop() + INV_H - h, w, h};
    }

    /** Slot i's item corner (0 = the PDA, 1.. = the gifts). */
    static int[] slot(InventoryScreen s, int i) {
        int[] b = box(s);
        int x0 = b[0] + B + PAD + 1, y0 = b[1] + B + PAD + 1;
        if (i == 0) return new int[]{x0, y0 + (rows(s) - 1) * S / 2};
        int g = i - 1, c = cols(s);
        return new int[]{x0 + S + DIV + (g % c) * S, y0 + (g / c) * S};
    }

    static boolean shown(InventoryScreen s) {
        return !s.getRecipeBookComponent().isVisible();
    }

    static int over(InventoryScreen s, double mx, double my) {
        for (int i = 0; i <= gifts(); i++) {
            int[] p = slot(s, i);
            if (mx >= p[0] - 1 && mx < p[0] + 17 && my >= p[1] - 1 && my < p[1] + 17) return i;
        }
        return -1;
    }

    static boolean inside(InventoryScreen s, double mx, double my) {
        int[] b = box(s);
        return mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
    }

    @SubscribeEvent
    public static void onBackground(ContainerScreenEvent.Render.Background e) {
        if (!(e.getContainerScreen() instanceof InventoryScreen s) || !shown(s)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int[] b = box(s);
        int x = b[0], y = b[1], w = b[2], h = b[3], gl = s.getGuiLeft();
        // the body: rounded corners outside, its bottom edge on over the inventory's corner, its fill into the inventory's
        g.blit(TEX, x, y, 0, 0, B, B);                                                   // top-left corner
        g.blit(TEX, x, y + h - B, 0, INV_H - B, B, B);                                   // bottom-left corner
        g.blit(TEX, x + B, y, w - B, B, 8, 0, 16, B, 256, 256);                          // top edge
        g.blit(TEX, x + B, y + h - B, w, B, 8, INV_H - B, 16, B, 256, 256);              // bottom edge
        g.blit(TEX, x, y + B, B, h - 2 * B, 0, 8, B, 16, 256, 256);                      // left edge
        g.fill(x + B, y + B, gl + 3, y + h - B, FILL);
        // where its top edge meets the inventory's left side (an inner corner)
        for (int dx = 0; dx < B; dx++)
            for (int dy = 0; dy < B; dy++) {
                int c = dx >= 3 || dy >= 3 ? FILL : dx == 0 && dy == 0 ? BLACK : WHITE;
                g.fill(gl + dx, y + dy, gl + dx + 1, y + dy + 1, c);
            }
        // the slots, vanilla's own frame
        for (int i = 0; i <= gifts(); i++) {
            int[] p = slot(s, i);
            g.blit(TEX, p[0] - 1, p[1] - 1, 7, 83, S, S);
        }
        // an etched line between the PDA and the gifts
        if (gifts() > 0) {
            int lx = slot(s, 0)[0] + 16 + DIV / 2;
            g.fill(lx, y + B + 1, lx + 1, y + h - B - 1, 0xFF8B8B8B);
            g.fill(lx + 1, y + B + 1, lx + 2, y + h - B - 1, WHITE);
        }
        // what's in them, or a faint hint of what goes there
        int[] p0 = slot(s, 0);
        if (IdentityClient.pdaSlotted) g.renderItem(new ItemStack(ModItems.LCB_PDA.get()), p0[0], p0[1]);
        else {
            int px = p0[0], py = p0[1];
            g.fill(px + 4, py + 2, px + 12, py + 14, 0xFF7A7A7A);
            g.fill(px + 5, py + 3, px + 11, py + 10, 0xFF8B8B8B);
            g.fill(px + 7, py + 11, px + 9, py + 13, 0xFF8B8B8B);
        }
        List<String> worn = FellGearClient.GIFTS.getOrDefault(mc.player.getId(), List.of());
        for (int i = 0; i < gifts(); i++) {
            int[] p = slot(s, i + 1);
            String id = i < worn.size() ? worn.get(i) : "";
            if (!id.isEmpty()) g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))), p[0], p[1]);
            else {
                int px = p[0], py = p[1], c = 0xFF7A7A7A;
                g.fill(px + 4, py + 5, px + 12, py + 7, c);
                g.fill(px + 7, py + 7, px + 9, py + 12, c);
                g.fill(px + 5, py + 11, px + 7, py + 13, c);
                g.fill(px + 9, py + 11, px + 11, py + 13, c);
            }
        }
        int hover = over(s, e.getMouseX(), e.getMouseY());
        if (hover >= 0) {
            int[] p = slot(s, hover);
            g.fillGradient(net.minecraft.client.renderer.RenderType.guiOverlay(), p[0], p[1], p[0] + 16, p[1] + 16, 0x80FFFFFF, 0x80FFFFFF, 0);
        }
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen s) || !shown(s)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !s.getMenu().getCarried().isEmpty()) return;
        int hover = over(s, e.getMouseX(), e.getMouseY());
        if (hover < 0) return;
        GuiGraphics g = e.getGuiGraphics();
        List<String> worn = FellGearClient.GIFTS.getOrDefault(mc.player.getId(), List.of());
        if (hover == 0) {
            Component tip = Component.translatable(IdentityClient.pdaSlotted ? "gui.projectminecraft.pda_slot.full" : "gui.projectminecraft.pda_slot.empty");
            if (IdentityClient.pdaSlotted) g.renderTooltip(mc.font, List.of(new ItemStack(ModItems.LCB_PDA.get()).getHoverName(), tip), java.util.Optional.empty(), e.getMouseX(), e.getMouseY());
            else g.renderTooltip(mc.font, tip, e.getMouseX(), e.getMouseY());
            return;
        }
        String id = hover - 1 < worn.size() ? worn.get(hover - 1) : "";
        if (id.isEmpty()) g.renderTooltip(mc.font, Component.translatable("gui.projectminecraft.gift_slot.empty"), e.getMouseX(), e.getMouseY());
        else g.renderTooltip(mc.font, List.of(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))).getHoverName(),
                Component.translatable("gui.projectminecraft.gift_slot.full")), java.util.Optional.empty(), e.getMouseX(), e.getMouseY());
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (!(e.getScreen() instanceof InventoryScreen s) || !shown(s) || !inside(s, e.getMouseX(), e.getMouseY())) return;
        // (a click anywhere on the panel is ours: else the inventory would take it for one outside and throw what you carry)
        e.setCanceled(true);
        if (e.getButton() != 0) return;
        int i = over(s, e.getMouseX(), e.getMouseY());
        if (i == 0) PacketDistributor.sendToServer(ArsenalActionPayload.of(ArsenalActionPayload.PDA_SLOT));
        else if (i > 0) PacketDistributor.sendToServer(new ArsenalActionPayload(ArsenalActionPayload.GIFT_SLOT, 0, 0, 0, new int[]{i - 1}, new float[0]));
    }
}
