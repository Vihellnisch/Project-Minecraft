package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.network.IdentityActionPayload;
import com.slop.projectminecraft.network.IdentityPayload;
import com.slop.projectminecraft.network.MirrorPayload;
import com.slop.projectminecraft.registry.ModItems;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The client's side of Identities: what the server told us (our own PDA and IDs; who every player we see is wearing and where
 * their eyepatch is), the ID wheel key, the Mirror terminal and vision when the server opens them, and each eyepatch
 * position's head texture (the gear's head repainted with the patch and its strap where that player put it).
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class IdentityClient {
    // ------------------------------------------------------------------ your kept slots (while you're an ID)

    static boolean kept(ItemStack s) {
        return s.is(com.slop.projectminecraft.registry.ModItems.KEPT_SLOT.get());
    }

    /** No tooltip on one: it's an empty slot as far as you're concerned. */
    @SubscribeEvent
    public static void onKeptTooltip(net.neoforged.neoforge.client.event.RenderTooltipEvent.Pre event) {
        if (kept(event.getItemStack())) event.setCanceled(true);
    }

    /** No name over the hotbar when you scroll onto one. */
    @SubscribeEvent
    public static void onKeptName(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) {
        var pl = Minecraft.getInstance().player;
        if (pl != null && event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.SELECTED_ITEM_NAME) && kept(pl.getMainHandItem()))
            event.setCanceled(true);
    }

    /** A number key, F or Q over one (or a number key whose hotbar slot is one) does nothing: the server would only undo it. */
    @SubscribeEvent
    public static void onKeptKey(net.neoforged.neoforge.client.event.ScreenEvent.KeyPressed.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s) || mc.player == null) return;
        var h = s.getSlotUnderMouse();
        boolean on = h != null && kept(h.getItem());
        int k = event.getKeyCode(), sc = event.getScanCode();
        boolean block = on && (mc.options.keySwapOffhand.matches(k, sc) || mc.options.keyDrop.matches(k, sc));
        for (int i = 0; i < 9 && !block; i++)
            if (mc.options.keyHotbarSlots[i].matches(k, sc)) block = on || h != null && kept(mc.player.getInventory().getItem(i));
        if (block) event.setCanceled(true);
    }

    /** Shift-clicking one does nothing either. */
    @SubscribeEvent
    public static void onKeptClick(net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s && s.getSlotUnderMouse() != null
                && kept(s.getSlotUnderMouse().getItem()) && net.minecraft.client.gui.screens.Screen.hasShiftDown())
            event.setCanceled(true);
    }

    private IdentityClient() {}

    public static final KeyMapping WHEEL_KEY = new KeyMapping("key.projectminecraft.identity_wheel", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, "key.categories.projectminecraft");

    // our own state
    public static boolean pda, vision, pdaSlotted;
    public static int extracted, synced;
    static long readyAt;
    /** Every player we've been told about: {active ID, patch x, patch y}. */
    static final Map<Integer, int[]> LOOKS = new HashMap<>();
    /** GUI previews (the Mirror's reflections, the vision) draw the Wild Hunt's gear on whoever they show. */
    public static int preview = -1;
    /** (preview: drawn as plain themselves, whatever they wear.) */
    public static final int SELF = -2;

    public static void receive(IdentityPayload p) {
        LOOKS.put(p.entity(), new int[]{p.active(), p.patchX(), p.patchY()});
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && p.entity() == mc.player.getId()) {
            pda = p.pda();
            vision = p.vision();
            pdaSlotted = p.slotted();
            extracted = p.extracted();
            synced = p.synced();
            readyAt = (mc.level == null ? 0 : mc.level.getGameTime()) + p.cooldown();
            if (mc.screen instanceof MirrorScreen ms) ms.refresh();
        }
    }

    /** Which ID this entity is drawn as (-1: themselves). */
    public static int shown(Entity e) {
        if (preview >= 0) return preview;
        if (preview == SELF) return -1;
        int[] l = LOOKS.get(e.getId());
        return l == null ? -1 : l[0];
    }

    public static int[] patch(Entity e) {
        int[] l = LOOKS.get(e.getId());
        return l == null ? new int[]{Identity.PATCH_X, Identity.PATCH_Y} : new int[]{l[1], l[2]};
    }

    /** Ours (for the editor's starting point). */
    public static int[] ownPatch() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? new int[]{Identity.PATCH_X, Identity.PATCH_Y} : patch(mc.player);
    }

    public static int cooldownLeft() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : (int) Math.max(0, readyAt - mc.level.getGameTime());
    }

    public static void mirror(MirrorPayload p) {
        if (p.kind() == MirrorPayload.VISION) {
            MirrorVision.start(Integer.numberOfTrailingZeros(Math.max(1, p.visions())));
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (p.kind() == MirrorPayload.CLOSE) {
            if (mc.screen instanceof MirrorScreen) mc.setScreen(null);
            return;
        }
        MirrorScreen.State st = new MirrorScreen.State(p.first(), p.visions(), p.extracted(), p.synced(), p.threads(), p.cards(), p.tier(), p.uptieCost(), p.pe(), p.runCost());
        if (mc.screen instanceof MirrorScreen ms) ms.update(st);
        else mc.setScreen(new MirrorScreen(st));
    }

    public static void send(byte action, int a, int b) {
        PacketDistributor.sendToServer(new IdentityActionPayload(action, a, b));
    }

    /** The PDA used: the wheel, or (sneaking) the eyepatch editor. */
    public static void usePda(boolean sneak) {
        Minecraft mc = Minecraft.getInstance();
        if (sneak) mc.setScreen(new EyepatchScreen(null));
        else openWheel();
    }

    static void openWheel() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!pdaSlotted && !mc.player.getInventory().contains(new ItemStack(ModItems.LCB_PDA.get()))) {
            mc.player.displayClientMessage(Component.translatable("message.projectminecraft.identity.need_pda").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (synced == 0) {
            mc.player.displayClientMessage(Component.translatable("message.projectminecraft.identity.no_ids").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        mc.setScreen(new IdentitySelectScreen());
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            LOOKS.clear();
            // nothing of the last world carried into the next
            pda = vision = pdaSlotted = false;
            extracted = synced = 0;
            readyAt = 0;
            preview = -1;
            MirrorVision.t = -1;
            return;
        }
        while (WHEEL_KEY.consumeClick()) if (mc.screen == null) openWheel();
        if (!mc.isPaused()) MirrorVision.tick();
    }

    // ------------------------------------------------------------------ the eyepatch, painted where it sits

    public static final ResourceLocation GEAR = ProjectMinecraft.id("textures/entity/heathcliff/wild_hunt_gear.png");
    static final Map<Long, ResourceLocation> GEAR_BY_PATCH = new HashMap<>();
    static NativeImage base;

    /** The gear's texture with the eyepatch at (x, y) on the face (the default spot is the file as it is). */
    public static ResourceLocation gearTexture(int x, int y) {
        if (x == Identity.PATCH_X && y == Identity.PATCH_Y) return GEAR;
        long key = (long) x << 32 | (y & 0xFFFFFFFFL);
        ResourceLocation rl = GEAR_BY_PATCH.get(key);
        if (rl != null) return rl;
        try {
            if (base == null) {
                try (InputStream in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(GEAR).open()) {
                    base = NativeImage.read(in);
                }
            }
            NativeImage img = new NativeImage(base.getWidth(), base.getHeight(), true);
            img.copyFrom(base);
            Eyepatch.paint(img, x, y);
            rl = ProjectMinecraft.id("identity_gear_" + x + "_" + y);
            Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(img));
        } catch (Exception ex) {
            ProjectMinecraft.LOGGER.warn("Couldn't paint the eyepatch at {}, {}", x, y, ex);
            rl = GEAR;
        }
        GEAR_BY_PATCH.put(key, rl);
        return rl;
    }
}
