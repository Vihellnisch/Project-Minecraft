package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.FellBulletRifle;
import com.slop.projectminecraft.abno.FellItems;
import com.slop.projectminecraft.abno.GiftSlots;
import com.slop.projectminecraft.network.ArsenalActionPayload;
import com.slop.projectminecraft.network.FellGearFxPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Der Fluchschütze's E.G.O on the client:
 * <ul>
 * <li>the rifle's HUD under the crosshair: five rounds, seven Torn Memory flames, the reload, and a warning when it's one
 * of your own you have in your sights with the Fell Bullet ready;</li>
 * <li>the gift slots beside the inventory (GiftSlots), and the gifts worn drawn on you;</li>
 * <li>the coat's skirts and the scarf's tail swinging as you move;</li>
 * <li>red fire rising behind you while you hold the rifle in his suit, higher with every Torn Memory (as it flares behind
 * Yi Sang in his E.G.O);</li>
 * <li>the Fell Bullet's chained flame heart over what it strikes.</li>
 * </ul>
 */
public final class FellGearClient {
    private FellGearClient() {}

    /** What each player wears in their gift slots (item ids, "" for empty; from the server). */
    public static final Map<Integer, List<String>> GIFTS = new HashMap<>();
    record Heart(int target, int[] age) {}
    static final List<Heart> HEARTS = new ArrayList<>();
    static final ResourceLocation HEART = ProjectMinecraft.id("textures/entity/fluchschutze/fell_heart.png");

    /** When our Summon Targets is ready again (client game time), and whether the ability key was down last tick. */
    static long summonReady;
    static boolean keyWasDown;

    public static void fx(FellGearFxPayload p) {
        if (p.kind() == FellGearFxPayload.HEART) HEARTS.add(new Heart(p.entity(), new int[]{0}));
        else if (p.kind() == FellGearFxPayload.SUMMON && Minecraft.getInstance().level != null)
            summonReady = Minecraft.getInstance().level.getGameTime() + p.extra();
    }

    static boolean wears(int entity, Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        return GIFTS.getOrDefault(entity, List.of()).contains(id);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            GIFTS.clear();
            com.slop.projectminecraft.abno.GiftSlots.SYNCED.clear();
            HEARTS.clear();
            return;
        }
        if (mc.isPaused()) return;
        // the ability key (the same one as the other weapons' skills): Summon Targets, in resonance
        boolean down = com.slop.projectminecraft.client.arsenal.GloveClient.WHEEL_KEY.isDown();
        if (down && !keyWasDown && mc.player != null && mc.screen == null && com.slop.projectminecraft.abno.FellGear.resonating(mc.player))
            PacketDistributor.sendToServer(ArsenalActionPayload.of(ArsenalActionPayload.FELL_SUMMON));
        // ... and Ecstasy's dash, in its resonance
        if (down && !keyWasDown && mc.player != null && mc.screen == null && com.slop.projectminecraft.abno.dreaming.DreamingGear.resonating(mc.player))
            PacketDistributor.sendToServer(ArsenalActionPayload.of(ArsenalActionPayload.ECSTASY_DASH));
        // ... and Penitence's Confession, in its resonance
        if (down && !keyWasDown && mc.player != null && mc.screen == null && com.slop.projectminecraft.abno.onesin.OneSinGear.resonating(mc.player))
            PacketDistributor.sendToServer(ArsenalActionPayload.of(ArsenalActionPayload.ONESIN_CONFESS));
        // ... and Fourth Match Flame's Strike the Match, in its resonance, the cannon in hand
        if (down && !keyWasDown && mc.player != null && mc.screen == null && com.slop.projectminecraft.abno.scorched.ScorchedGear.wearsAll(mc.player)
                && mc.player.getMainHandItem().getItem() instanceof com.slop.projectminecraft.abno.scorched.FourthMatchCannon)
            PacketDistributor.sendToServer(ArsenalActionPayload.of(ArsenalActionPayload.SCORCHED_STRIKE));
        // ... and Smile's Horrid Screech, in its resonance (the server checks the stage)
        if (down && !keyWasDown && mc.player != null && mc.screen == null && com.slop.projectminecraft.abno.mountain.SmileResonance.resonating(mc.player))
            PacketDistributor.sendToServer(ArsenalActionPayload.of(ArsenalActionPayload.SMILE_SCREECH));
        // ... and Blind Obsession's Ishmael's E.G.O, in its resonance
        if (down && !keyWasDown && mc.player != null && mc.screen == null && com.slop.projectminecraft.abno.siltcurrent.BlindResonance.resonating(mc.player))
            PacketDistributor.sendToServer(ArsenalActionPayload.of(ArsenalActionPayload.BLIND_OBSESSION));
        keyWasDown = down;
        for (Heart h : HEARTS) h.age()[0]++;
        HEARTS.removeIf(h -> h.age()[0] > 34);
    }

    static boolean holding(Player p) {
        return p.getMainHandItem().getItem() instanceof FellBulletRifle;
    }

    /**
     * Aimed down the rifle's sights, a left-click fires (sneaking: the Fell Bullet). Read at the start of the tick: while an
     * item is in use, Minecraft throws attack clicks away before anything else sees them.
     */
    @SubscribeEvent
    public static void onTickPre(ClientTickEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !FellBulletRifle.aiming(mc.player)) return;
        boolean clicked = false;
        while (mc.options.keyAttack.consumeClick()) clicked = true;
        if (clicked) PacketDistributor.sendToServer(new com.slop.projectminecraft.network.FellFirePayload(mc.player.isShiftKeyDown()));
    }

    /** Aimed down the rifle's sights, a left-click fires (sneaking: the Fell Bullet) instead of swinging. */
    @SubscribeEvent
    public static void onClick(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (!e.isAttack() || mc.player == null || !FellBulletRifle.aiming(mc.player)) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        PacketDistributor.sendToServer(new com.slop.projectminecraft.network.FellFirePayload(mc.player.isShiftKeyDown()));
    }

    // ------------------------------------------------------------------ the HUD

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !holding(mc.player)) return;
        ItemStack held = mc.player.getMainHandItem();
        GuiGraphics g = e.getGuiGraphics();
        // just above the hotbar and the hearts, out of the way of the view: [flames]  [rounds] [summon], the bolt bar under
        int cx = g.guiWidth() / 2, y = g.guiHeight() - 64;
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        // the rounds: five cartridges, the spent ones dark
        int ammo = FellBulletRifle.ammo(held);
        boolean reloading = FellBulletRifle.reloading(held) && mc.player.getCooldowns().isOnCooldown(held.getItem());
        for (int i = 0; i < FellBulletRifle.MAG; i++) {
            int x = cx - 22 + i * 9;
            boolean live = !reloading && i < ammo;
            g.fill(x, y, x + 6, y + 9, 0xC0000000);
            g.fill(x + 1, y + 1, x + 5, y + 3, live ? 0xFFE04030 : 0xFF3A1E1A);
            g.fill(x + 1, y + 3, x + 5, y + 8, live ? 0xFFD2A050 : 0xFF3E3424);
        }
        // the bolt or the reload: a thin bar under the rounds (amber while reloading)
        float cd = mc.player.getCooldowns().getCooldownPercent(held.getItem(), partial);
        if (cd > 0) {
            int bx = cx - 22, by = y + 11, bw = 42;
            g.fill(bx, by, bx + bw, by + 2, 0xC0000000);
            g.fill(bx, by, bx + (int) (bw * (1 - cd)), by + 2, reloading ? 0xFFE0A040 : 0xFF9A8A70);
        }
        // Torn Memory: seven small flames over the crosshair; in resonance at 7 they pulse white-hot (Target Readjustment)
        int mem = FellBulletRifle.memory(held);
        boolean reso = com.slop.projectminecraft.abno.FellGear.resonating(mc.player);
        boolean ready = reso && mem >= FellBulletRifle.MAX_MEMORY;
        float pulse = 0.5f + 0.5f * Mth.sin((mc.player.tickCount + partial) * 0.35f);
        int my = y + 1;
        for (int i = 0; i < FellBulletRifle.MAX_MEMORY; i++) {
            int x = cx - 80 + i * 7;
            boolean lit = i < mem;
            int flick = lit ? (int) (1.5f + 1.5f * Mth.sin((mc.player.tickCount + partial) * 0.4f + i)) : 0;
            int body = !lit ? 0x80301010 : ready ? mix(0xFFFF3020, 0xFFFFE0D0, pulse) : mem == FellBulletRifle.MAX_MEMORY ? 0xFFFF3020 : 0xFFD02828;
            g.fill(x + 1, my + 2 - flick, x + 4, my + 3, lit ? 0xFFFFB050 : 0x60301010);
            g.fill(x, my + 3, x + 5, my + 7, body);
            g.fill(x + 1, my + 7, x + 4, my + 8, lit ? 0xFF801010 : 0x80201010);
        }
        // resonance: a thin red line under the flames, and Summon Targets as a small square right of the rounds (it fills as
        // it comes back; bright when ready)
        if (reso && mc.level != null) {
            g.fill(cx - 80, my + 9, cx - 31, my + 10, 0x90C02020);
            long left = summonReady - mc.level.getGameTime();
            float back = left <= 0 ? 1 : 1 - left / (float) com.slop.projectminecraft.abno.FellGear.SUMMON_COOLDOWN;
            int sx = cx + 26, sy = y;
            g.fill(sx, sy, sx + 8, sy + 9, 0xC0000000);
            int top = sy + 8 - (int) (7 * back);
            g.fill(sx + 1, top, sx + 7, sy + 8, left <= 0 ? 0xFFE04838 : 0xFF6A2A24);
        }
        // one of your own under the crosshair (your choice to fire): four small red ticks round it
        if (mem > 0 && mc.level != null) {
            LivingEntity t = FellBulletRifle.underCrosshair(mc.level, mc.player);
            if (t != null && FellBulletRifle.ally(mc.player, t)) {
                int ccy = g.guiHeight() / 2, c = 0xE0FF3030;
                g.fill(cx - 7, ccy - 7, cx - 4, ccy - 6, c);
                g.fill(cx - 7, ccy - 7, cx - 6, ccy - 4, c);
                g.fill(cx + 4, ccy - 7, cx + 7, ccy - 6, c);
                g.fill(cx + 6, ccy - 7, cx + 7, ccy - 4, c);
                g.fill(cx - 7, ccy + 6, cx - 4, ccy + 7, c);
                g.fill(cx - 7, ccy + 4, cx - 6, ccy + 7, c);
                g.fill(cx + 4, ccy + 6, cx + 7, ccy + 7, c);
                g.fill(cx + 6, ccy + 4, cx + 7, ccy + 7, c);
            }
        }
    }

    static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), gg = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), bl = (int) Mth.lerp(t, a & 255, b & 255);
        return 0xFF000000 | r << 16 | gg << 8 | bl;
    }

    // ------------------------------------------------------------------ the gift slots, beside the inventory

    static int[] slot(InventoryScreen s, int i) {
        return new int[]{s.getGuiLeft() + 180, s.getGuiTop() + 20 + i * 20};
    }

    static int over(InventoryScreen s, double mx, double my) {
        for (int i = 0; i < GiftSlots.max(); i++) {
            int[] p = slot(s, i);
            if (mx >= p[0] - 1 && mx < p[0] + 17 && my >= p[1] - 1 && my < p[1] + 17) return i;
        }
        return -1;
    }

    @SubscribeEvent
    public static void onInventoryRender(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen s) || s.getRecipeBookComponent().isVisible() || GiftSlots.max() <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int n = GiftSlots.max();
        int px = s.getGuiLeft() + 174, py = s.getGuiTop() + 4;
        // a small panel stuck to the inventory's right edge, in its colours
        g.fill(px, py, px + 28, py + 18 + n * 20, 0xFF555555);
        g.fill(px, py + 1, px + 27, py + 17 + n * 20, 0xFFC6C6C6);
        g.fill(px, py + 1, px + 1, py + 17 + n * 20, 0xFFFFFFFF);
        g.drawString(mc.font, "Gift", px + 3, py + 5, 0xFF404040, false);
        List<String> worn = GIFTS.getOrDefault(mc.player.getId(), List.of());
        int hover = over(s, e.getMouseX(), e.getMouseY());
        for (int i = 0; i < n; i++) {
            int[] p = slot(s, i);
            int x = p[0], y = p[1];
            g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
            g.fill(x, y, x + 17, y + 17, 0xFFFFFFFF);
            g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
            String id = i < worn.size() ? worn.get(i) : "";
            if (!id.isEmpty()) g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))), x, y);
            else {
                // a ribbon, drawn faintly while empty
                g.fill(x + 4, y + 5, x + 12, y + 7, 0xFF6E6E6E);
                g.fill(x + 7, y + 7, x + 9, y + 12, 0xFF6E6E6E);
                g.fill(x + 5, y + 11, x + 7, y + 13, 0xFF6E6E6E);
                g.fill(x + 9, y + 11, x + 11, y + 13, 0xFF6E6E6E);
            }
            if (hover == i) {
                g.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
                if (s.getMenu().getCarried().isEmpty())
                    g.renderTooltip(mc.font, Component.literal(!id.isEmpty() ? "Click to take it off" : "Gift slot: an abnormality's gift (one per part of the body)"), e.getMouseX(), e.getMouseY());
            }
        }
    }

    @SubscribeEvent
    public static void onInventoryClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (!(e.getScreen() instanceof InventoryScreen s) || s.getRecipeBookComponent().isVisible() || e.getButton() != 0) return;
        int i = over(s, e.getMouseX(), e.getMouseY());
        if (i < 0) return;
        PacketDistributor.sendToServer(new ArsenalActionPayload(ArsenalActionPayload.GIFT_SLOT, 0, 0, 0, new int[]{i}, new float[0]));
        e.setCanceled(true);
    }

    // ------------------------------------------------------------------ on the player

    /** The coat's skirts and the scarf's tail take their swing from how you move. */
    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre e) {
        AbstractClientPlayer p = (AbstractClientPlayer) e.getEntity();
        if (!p.getItemBySlot(EquipmentSlot.CHEST).is(FellItems.COAT.get()) && !p.getItemBySlot(EquipmentSlot.HEAD).is(FellItems.HELMET.get())) return;
        float pt = e.getPartialTick();
        double dx = Mth.lerp(pt, p.xCloakO, p.xCloak) - Mth.lerp(pt, p.xo, p.getX());
        double dz = Mth.lerp(pt, p.zCloakO, p.zCloak) - Mth.lerp(pt, p.zo, p.getZ());
        float yaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        double back = dx * Mth.sin(yaw) - dz * Mth.cos(yaw);
        FellGearModels.Coat.swing = Mth.clamp((float) back * 1.6f, 0, 1.0f) + 0.06f;
        FellGearModels.Coat.flutter = (p.tickCount + pt) * 0.25f;
    }

    /** Red fire rising behind your shoulders while you hold his rifle in his suit: higher with every Torn Memory. */
    public static final class FireLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        record Tongue(float x, float y, float z, float tilt, float radius, float height, float lean, float heat, float phase) {}

        static final Tongue[] TONGUES = {
                new Tongue(-3.2f, 1.0f, 3.2f, -0.35f, 2.4f, 9, 4.5f, 0.75f, 0.0f), new Tongue(3.0f, 1.2f, 3.2f, 0.4f, 2.2f, 8, 4.0f, 0.7f, 1.7f),
                new Tongue(-0.6f, 0.6f, 3.6f, -0.08f, 2.8f, 11, 6.0f, 0.85f, 3.1f), new Tongue(1.4f, 2.5f, 3.4f, 0.18f, 2.0f, 7, 3.5f, 0.65f, 4.4f),
                new Tongue(-2.0f, 3.0f, 3.4f, -0.2f, 1.8f, 6, 3.0f, 0.6f, 5.5f)};

        public FireLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !holding(p)) return;
            boolean suit = p.getItemBySlot(EquipmentSlot.CHEST).is(FellItems.COAT.get()) || p.getItemBySlot(EquipmentSlot.HEAD).is(FellItems.HELMET.get());
            int mem = FellBulletRifle.memory(p.getMainHandItem());
            if (!suit || mem <= 0) return;
            float k = 0.35f + 0.65f * mem / (float) FellBulletRifle.MAX_MEMORY, t = age / 20f;
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            Vector3f[][] ring = new Vector3f[FluchschutzeRenderer.FlameLayer.RINGS + 1][FluchschutzeRenderer.FlameLayer.SIDES + 1];
            for (Vector3f[] r : ring) for (int j = 0; j < r.length; j++) r[j] = new Vector3f();
            int shown = Math.min(TONGUES.length, 2 + mem / 2);
            for (int pass = 0; pass < 2; pass++) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(pass == 0 ? FluchschutzeRenderer.TORCH : FluchschutzeRenderer.TORCH_TIP));
                for (int i = 0; i < shown; i++) {
                    Tongue tg = TONGUES[i];
                    pose.pushPose();
                    pose.translate(tg.x / 16f, tg.y / 16f, tg.z / 16f);
                    pose.mulPose(Axis.ZP.rotation(-tg.tilt));
                    float h = tg.height * k * (1 + 0.1f * Mth.sin(t * 3.7f + tg.phase));
                    FluchschutzeRenderer.FlameLayer.shell(ring, tg.radius * (0.7f + 0.3f * k), h, tg.lean * (1 + limbAmount), 0, t, tg.phase, 1.2f, 0);
                    FluchschutzeRenderer.FlameLayer.emit(vc, pass, pose.last(), ring, h, t * 1.1f + tg.phase * 0.37f, tg.heat, tg.phase,
                            FluchschutzeRenderer.FlameLayer.frame(age, tg.phase));
                    pose.popPose();
                }
            }
            pose.popPose();
        }
    }

    /** His scarf, worn as the suit's head piece: wound over the mouth and round the neck, its tail down the back. */
    public static final class ScarfLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        final ModelPart scarf;
        static final ResourceLocation TEX = ProjectMinecraft.id("textures/models/armor/fell_bullet_layer_1.png");

        public ScarfLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, ModelPart root) {
            super(parent);
            scarf = root.getChild("head");
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !p.getItemBySlot(EquipmentSlot.HEAD).is(FellItems.HELMET.get())) return;
            ModelPart head = getParentModel().head;
            scarf.copyFrom(head);
            FellGearModels.scarfTail(scarf, head.xRot);
            scarf.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY);
        }
    }

    /** The gifts worn that show: the pendant on its chain, the bandolier across the chest. */
    public static final class TrinketLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        final ModelPart pendant, bandolier;

        public TrinketLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, ModelPart root) {
            super(parent);
            pendant = root.getChild("pendant");
            bandolier = root.getChild("bandolier");
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            boolean pen = wears(p.getId(), FellItems.PENDANT.get()), band = wears(p.getId(), FellItems.BANDOLIER.get());
            if ((!pen && !band) || p.isInvisible()) return;
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            if (!p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) pose.scale(1.1f, 1.0f, 1.18f);
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(FellGearModels.TRINKETS_TEX));
            if (pen) {
                pendant.getChild("locket").xRot = -0.1f - Mth.sin(limb * 0.66f) * 0.15f * limbAmount;
                pendant.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
            }
            if (band) bandolier.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the rifle as an item

    /** The rifle as an item (in hand drawn by RifleAnim; in frames, on the ground and in 3D views here). */
    public static final class RifleItem extends BlockEntityWithoutLevelRenderer {
        private ModelPart rifle;

        public RifleItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (rifle == null) rifle = Minecraft.getInstance().getEntityModels().bakeLayer(FellGearModels.RIFLE);
            if (stack == RifleAnim.SKIP && (ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND)) return;
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(FellGearModels.ITEM_SCALE, FellGearModels.ITEM_SCALE, FellGearModels.ITEM_SCALE);
            FellGearModels.bolt(rifle, 0);
            rifle.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(FellGearModels.RIFLE_TEX)), light, overlay);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the heart, in the world

    /** Drawn after the translucent pass (ClientFx): the chained heart over what the Fell Bullet strikes. */
    public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || HEARTS.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Matrix4f m = new Matrix4f();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(HEART));
        Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
        for (Heart h : HEARTS) {
            Entity t = mc.level.getEntity(h.target());
            if (t == null) continue;
            float k = (h.age()[0] + partial) / 34f;
            float in = Mth.clamp(k / 0.15f, 0, 1), out = 1 - Mth.clamp((k - 0.6f) / 0.4f, 0, 1);
            float size = (0.9f + 0.5f * in + 0.25f * k) * Math.max(1, t.getBbHeight() * 0.7f);
            Vec3 c = t.getPosition(partial).add(0, t.getBbHeight() * 0.6 + 0.25 * k, 0).subtract(cam);
            quad(vc, m, c, left, up, size, (int) (255 * in * out));
        }
        buffers.endBatch();
    }

    static void quad(VertexConsumer vc, Matrix4f m, Vec3 c, Vector3f left, Vector3f up, float s, int a) {
        float lx = left.x() * s, ly = left.y() * s, lz = left.z() * s, ux = up.x() * s, uy = up.y() * s, uz = up.z() * s;
        float x = (float) c.x, y = (float) c.y, z = (float) c.z;
        v(vc, m, x + lx - ux, y + ly - uy, z + lz - uz, 0, 1, a);
        v(vc, m, x - lx - ux, y - ly - uy, z - lz - uz, 1, 1, a);
        v(vc, m, x - lx + ux, y - ly + uy, z - lz + uz, 1, 0, a);
        v(vc, m, x + lx + ux, y + ly + uy, z + lz + uz, 0, 0, a);
    }

    static void v(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float vv, int a) {
        vc.addVertex(m, x, y, z).setColor(255, 255, 255, a).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
