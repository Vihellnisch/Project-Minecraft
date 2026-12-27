package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.arsenal.GloveClient;
import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.client.pinky.JiaQiuAnim;
import com.slop.projectminecraft.client.pinky.LordAnim;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.PinkyKit;
import com.slop.projectminecraft.network.PinkyKitPayload;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Lord of Hongyuan's kit on the client. Each player wearing it plays his keyframes (LordAnim) for the move they're in, at the
 * kit's speed, blended in and out; between moves the wrapped guandao's slanted at their side, and running they go low with it
 * trailing level behind. On their body his suit, coat and guan pin; the guandao in the right fist, turned as the pose says. The
 * swing is never a plain hit; right-click (sneak too) and B are the moves. The HUD: Poise, Bolus Contamination, Tarnished Blood, the
 * moves and their cooldowns.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class PinkyKitClient {
    private PinkyKitClient() {}

    static final class Kit {
        final int id;
        byte skill, tier = 1, poise, count, contamination, next;
        boolean hot;
        int start;
        float run, runAge;
        @Nullable float[] blendFrom, shown;

        Kit(int id) {
            this.id = id;
        }
    }

    /** Mao's yellow, Wu's steel, You's red, Si's purple. */
    static final int[] ADEPT_COLOR = {0xFFF0D838, 0xFFD4DCE4, 0xFFFF6A48, 0xFFC070FF};
    static final Map<Integer, Kit> KIT = new HashMap<>();
    static long clientTicks, readyCleaver, readyCommand, readyGuard, readyBlood, lastSwing = -99;
    static boolean bWasDown;
    static final ArrayDeque<Boolean> PUSHED = new ArrayDeque<>();
    static final float SCALE = 0.9375f, MID = 0.95f;
    @Nullable static Object lastLevel, lastPlayer;
    static final java.util.Set<PlayerModel<?>> DIRTY = MiddleKitClient.DIRTY;

    static void checkWorld(Minecraft mc) {
        if (mc.level == lastLevel && mc.player == lastPlayer) return;
        lastLevel = mc.level;
        lastPlayer = mc.player;
        KIT.clear();
        PUSHED.clear();
    }

    public static void receive(PinkyKitPayload p) {
        Minecraft mc = Minecraft.getInstance();
        checkWorld(mc);
        LordAnim.init();
        Kit k = KIT.computeIfAbsent(p.entity(), Kit::new);
        Entity who = mc.level == null ? null : mc.level.getEntity(p.entity());
        if (p.skill() != k.skill) {
            if (k.skill == PinkyKit.S_SCENE) CarveClient.ended(p.entity());
            k.start = who == null ? 0 : who.tickCount;
            k.blendFrom = k.shown == null ? null : k.shown.clone();
        }
        k.skill = p.skill();
        k.tier = p.tier();
        if (mc.player != null && p.entity() == mc.player.getId()) {
            k.poise = p.poise();
            k.count = p.poiseCount();
            k.contamination = p.contamination();
            k.hot = p.hot();
            k.next = p.next();
            readyCleaver = clientTicks + p.cdCleaver();
            readyCommand = clientTicks + p.cdCommand();
            readyGuard = clientTicks + p.cdGuard();
            readyBlood = clientTicks + p.cdBlood();
        }
    }

    /** Their Bolus Contamination (only ever told of your own). */
    public static int contamination(Entity e) {
        Kit k = KIT.get(e.getId());
        return k == null ? 0 : k.contamination;
    }

    public static boolean wearing(Entity e) {
        return IdentityClient.shown(e) == Identity.PINKY;
    }

    static boolean posed(Kit k, float age) {
        return k.skill != PinkyKit.S_NONE || k.blendFrom != null && age >= k.start && age - k.start < RicardoAnim.BLEND;
    }

    static float key(Kit k, float age) {
        if (k.skill == PinkyKit.S_SCENE) {
            // (the cutscene's script, slowed where it slows)
            float t = CarveClient.key(k.id, age - Mth.floor(age));
            return t >= 0 ? t : (float) com.slop.projectminecraft.identity.CarveScene.script(CarveClient.kind(k.id)).time(age - k.start);
        }
        return (age - k.start) * PinkyKit.SPEED[k.skill];
    }

    /** The move's keyframes (the cutscene's: by whose it is). */
    static int anim(Kit k) {
        return LordAnim.BASE + k.skill + (k.skill == PinkyKit.S_SCENE ? CarveClient.kind(k.id) : 0);
    }

    static float[] pose(Kit k, float age, @Nullable float[] own) {
        return RicardoAnim.poseAt(k.skill == PinkyKit.S_NONE ? -1 : anim(k), k.skill == PinkyKit.S_NONE ? 0 : key(k, age), age - k.start,
                k.blendFrom, own);
    }

    /**
     * Between moves: their own walk, the guandao slanted at the side, blade ahead and low (a slow breath in it); at a run it goes back
     * level behind them ({@code run} 0..1).
     */
    static float[] ready(PlayerModel<?> m, float age, float run) {
        float[] own = RicardoAnim.own(m), r = RicardoAnim.eval(LordAnim.READY_ID, 0), q = RicardoAnim.eval(LordAnim.RUN_ID, 0);
        if (r == null || q == null) return own;
        float breath = Mth.sin(age * 0.07f) * 0.03f;
        for (int c : new int[]{RicardoAnim.RAX, RicardoAnim.RAY, RicardoAnim.RAZ, RicardoAnim.WR}) own[c] = Mth.lerp(run, r[c], q[c]);
        own[RicardoAnim.RAX] += breath + own[RicardoAnim.LLX] * 0.08f * (1 - run);
        own[RicardoAnim.LAX] = Mth.lerp(0.5f * (1 - run), own[RicardoAnim.LAX], r[RicardoAnim.LAX]) - breath;
        return own;
    }

    /** How far into the run's hold: eased over a few ticks. */
    static float run(Kit k, AbstractClientPlayer p, float age) {
        float dt = Mth.clamp(age - k.runAge, 0, 2), to = p.isSprinting() && !p.isSwimming() && !p.isPassenger() ? 1 : 0;
        k.runAge = age;
        return k.run += (to - k.run) * (1 - (float) Math.exp(-dt * 0.35f));
    }

    /** (HumanoidModelMixin, after vanilla's own animation.) */
    public static void pose(HumanoidModel<?> model, LivingEntity e, float age) {
        if (!(model instanceof PlayerModel<?> m) || !(e instanceof AbstractClientPlayer p) || !wearing(p)) return;
        // his suit's drawn just over their skin: their own outer layer (set again each frame by the renderer) under it
        m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = false;
        if (MiddleKitClient.firstPerson || IdentityClient.preview >= 0) return;
        Kit k = KIT.computeIfAbsent(p.getId(), Kit::new);
        LordAnim.init();
        float run = run(k, p, age);
        if (!posed(k, age)) {
            if (!Identity.bound(p.getMainHandItem())) {
                k.shown = null;
                return;
            }
            // only the arms: crouching, riding, swimming keep their own body and legs
            float[] v = ready(m, age, run);
            m.rightArm.xRot = v[RicardoAnim.RAX];
            m.rightArm.yRot = v[RicardoAnim.RAY] + m.body.yRot;
            m.rightArm.zRot = v[RicardoAnim.RAZ];
            m.leftArm.xRot = v[RicardoAnim.LAX];
            m.rightSleeve.copyFrom(m.rightArm);
            m.leftSleeve.copyFrom(m.leftArm);
            v[RicardoAnim.LEAN] = 0;
            k.shown = v;
            return;
        }
        float[] v = RicardoAnim.foldKnees(m, pose(k, age, ready(m, age, run)));
        k.shown = v;
        RicardoAnim.apply(m, v);
        DIRTY.add(m);
    }

    /** How hard the coat flies out, by the move's own script. */
    static float flare(Entity e, float age) {
        Kit k = KIT.get(e.getId());
        return k == null || k.skill == PinkyKit.S_NONE ? 0 : LordAnim.flare(anim(k), key(k, age));
    }

    // ------------------------------------------------------------------ the whole body (third person)

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onPlayerPre(RenderPlayerEvent.Pre e) {
        boolean push = false;
        if (e.getEntity() instanceof AbstractClientPlayer p && wearing(p) && IdentityClient.preview < 0) {
            Kit k = KIT.get(p.getId());
            float age = p.tickCount + e.getPartialTick();
            if (k != null && posed(k, age)) {
                float[] v = pose(k, age, null);
                float yaw = Mth.rotLerp(e.getPartialTick(), p.yBodyRotO, p.yBodyRot);
                PoseStack pose = e.getPoseStack();
                pose.pushPose();
                push = true;
                pose.mulPose(Axis.YP.rotationDegrees(180 - yaw + v[RicardoAnim.YAW]));
                // down to where the lowest foot meets the floor
                pose.translate(0, v[RicardoAnim.RY] - JiaQiuAnim.ground(v) * SCALE, -v[RicardoAnim.RZ]);
                if (v[RicardoAnim.PITCH] != 0) {
                    pose.translate(0, MID, 0);
                    pose.mulPose(Axis.XP.rotationDegrees(-v[RicardoAnim.PITCH]));
                    pose.translate(0, -MID, 0);
                }
                pose.mulPose(Axis.YP.rotationDegrees(-(180 - yaw)));
            }
        }
        PUSHED.push(push);
    }

    @SubscribeEvent
    public static void onPlayerPost(RenderPlayerEvent.Post e) {
        if (!PUSHED.isEmpty() && PUSHED.pop()) e.getPoseStack().popPose();
    }

    public static final ModelLayerLocation SUIT_WIDE = new ModelLayerLocation(ProjectMinecraft.id("pinky_id_suit"), "wide"),
            SUIT_SLIM = new ModelLayerLocation(ProjectMinecraft.id("pinky_id_suit"), "slim"),
            PARTS = new ModelLayerLocation(ProjectMinecraft.id("pinky_suit"), "parts"), GUANDAO = new ModelLayerLocation(ProjectMinecraft.id("pinky_guandao"), "parts");
    static final ResourceLocation GUANDAO_TEX = ProjectMinecraft.id("textures/entity/pinky/pinky_guandao_parts.png");

    /**
     * The Lord of Hongyuan over a player in his Identity: his suit just over their skin, the coat and all that hangs on it, the guan pin
     * and eye patch, the wrapped guandao in their right hand. (The suit was modelled mirrored already, as an Identity is.)
     */
    public static final class GearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/pinky/pinky_suit_parts.png"),
                SUIT = ProjectMinecraft.id("textures/entity/pinky/pinky_id_suit.png"), SUIT_THIN = ProjectMinecraft.id("textures/entity/pinky/pinky_id_suit_slim.png");
        final PartsModel parts, guandao;
        final PlayerModel<AbstractClientPlayer> suit;
        final boolean slim;

        public GearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, PartsModel parts, PartsModel guandao,
                         PlayerModel<AbstractClientPlayer> suit, boolean slim) {
            super(parent);
            this.parts = parts;
            this.guandao = guandao;
            this.suit = suit;
            this.slim = slim;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial,
                           float age, float headYaw, float headPitch) {
            if (!wearing(p) || p.isInvisible()) return;
            Kit k = KIT.get(p.getId());
            float[] v = k == null || IdentityClient.preview >= 0 ? null : k.shown;
            float flare = IdentityClient.preview >= 0 ? 0 : flare(p, age), lean = Math.max(0, getParentModel().body.xRot);
            // the coat: hung from his back, trailing behind, out with the moves and the walk; nearer plumb as they lean in
            if (parts.has("cape_1")) {
                ModelPart c = parts.part("cape_1");
                c.resetPose();
                float trail = Math.max(1.1f * flare, 0.4f * Math.min(1f, limbAmount));
                c.xRot = Mth.clamp(c.xRot + trail - 0.6f * lean + 0.02f * Mth.sin(age * 0.07f), -0.1f, 1.05f - lean);
            }
            // the tail of his hair: down his back whichever way the head turns, streaming out with the moves
            if (parts.has("tail_1")) {
                float out = 0.8f * Math.max(1.1f * flare, 0.4f * Math.min(1f, limbAmount));
                ModelPart t = parts.part("tail_1");
                t.resetPose();
                t.xRot += lean + out - getParentModel().head.xRot + 0.03f * Mth.sin(age * 0.08f);
                t.zRot += 0.04f * Mth.sin(age * 0.06f);
                for (int i = 2; i <= 3; i++) {
                    ModelPart c = parts.part("tail_" + i);
                    c.resetPose();
                    c.xRot += 0.35f * out + 0.05f * Mth.sin(age * 0.08f - i * 0.9f);
                    c.zRot += 0.05f * Mth.sin(age * 0.06f - i * 1.1f);
                }
            }
            for (int s = -1; s <= 1; s += 2) {
                String n = s < 0 ? "flap_r1" : "flap_l1";
                if (!parts.has(n)) continue;
                parts.part(n).resetPose();
                parts.part(n).yRot -= s * 0.5f * flare;
            }
            PlayerModel<AbstractClientPlayer> m = getParentModel();
            suit.young = false;
            m.copyPropertiesTo(suit);
            suit.setAllVisible(false);
            suit.body.visible = suit.rightArm.visible = suit.leftArm.visible = suit.rightLeg.visible = suit.leftLeg.visible = true;
            int overlay = LivingEntityRenderer.getOverlayCoords(p, 0);
            suit.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(slim ? SUIT_THIN : SUIT)), light, overlay, -1);
            parts.render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay, -1);
            // the guandao: in the fist while it's their bound weapon in hand (and in the Mirror's reflections)
            if (IdentityClient.preview < 0 && !Identity.bound(p.getMainHandItem())) return;
            ModelPart g = guandao.part("guandao");
            g.resetPose();
            if (v != null) g.xRot = JiaQiuAnim.staff(v);
            guandao.render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GUANDAO_TEX)), light, overlay, -1);
        }
    }

    // ------------------------------------------------------------------ first person: the guandao itself, in 3D

    /** A cut's swing at key {@code at} of the move: -1 wound up, through 0, to +1 followed through, and back. */
    static float cut(float key, float at) {
        float u = (key - (at - 5)) / 10f;
        if (u <= 0 || u >= 1.7f) return 0;
        if (u >= 1) return 1 - (u - 1) / 0.7f;
        return Mth.lerp(RicardoAnim.smooth(u), -Math.min(1, u * 5), 1);
    }

    static float win(float k, float a, float b, float e) {
        return Mth.clamp((k - a) / e, 0, 1) * Mth.clamp((b - k) / e, 0, 1);
    }

    /** The guandao in your hand as you see it, on the kit's own beats (vanilla's swing never plays: the kit cancels it). */
    public static boolean firstPerson(PoseStack pose, net.minecraft.client.player.LocalPlayer p, HumanoidArm arm, float partial, float equip) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * 0.56f, -0.52f - equip * 0.6f, -0.72f);
        Kit k = KIT.get(p.getId());
        if (k == null || k.skill == PinkyKit.S_NONE) return true;
        float kk = key(k, p.tickCount + partial), sweep = 0, up = 0, slam = 0, thrust = 0, plant = 0;
        switch (k.skill) {
            case PinkyKit.S_PATH -> {
                plant = win(kk, 0, 8, 2) * 0.6f;
                thrust = win(kk, 7, 13, 2);
                sweep = cut(kk, 19) - cut(kk, 28);
            }
            case PinkyKit.S_CLEAVE -> {
                sweep = cut(kk, 10) - cut(kk, 19);
                up = win(kk, 25, 36, 3);
                slam = win(kk, 35.5f, 50, 1.5f);
            }
            case PinkyKit.S_COMMAND -> {
                sweep = cut(kk, 7);
                up = win(kk, 18, 30, 3) * 0.7f;
                plant = win(kk, 28, 90, 3);
            }
            case PinkyKit.S_CARVE -> {
                sweep = cut(kk, 5) - cut(kk, 15);
                up = win(kk, 25, 38, 3);
                slam = win(kk, 37.5f, 54, 1.5f);
            }
            case PinkyKit.S_LONESOME -> {
                sweep = cut(kk, 10) - cut(kk, 17) + cut(kk, 26);
                up = win(kk, 31, 44, 3);
                slam = win(kk, 43.5f, 58, 1.5f);
            }
            case PinkyKit.S_GUARD -> plant = Math.min(1, kk / 4f);
            case PinkyKit.S_KEEN -> {
                up = win(kk, -4, 5, 1.5f) + win(kk, 13, 24, 3) * 0.8f;
                slam = win(kk, 4.5f, 13, 1.5f);
                plant = win(kk, 22, 46, 4);
            }
            default -> {}
        }
        sweep = Mth.clamp(sweep, -1, 1);
        // stood up before you (the shaft upright, a little in from the side); raised over the shoulder; brought down ahead
        pose.translate(-side * (0.22f * plant + 0.3f * sweep + 0.2f * slam), 0.12f * up + 0.1f * plant - 0.12f * slam, -0.45f * thrust + 0.1f * up - 0.25f * slam);
        pose.mulPose(Axis.YP.rotationDegrees(side * (sweep * 62 + 12 * slam)));
        pose.mulPose(Axis.ZP.rotationDegrees(side * sweep * 22));
        pose.mulPose(Axis.XP.rotationDegrees(78 * plant + 95 * up - 34 * slam));
        return true;
    }

    /** The wrapped guandao as an item: the gear's own, in 3D (in hand in first person; the gear draws it in third). */
    public static final class GuandaoItem extends net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer {
        @Nullable private ModelPart guandao;

        public GuandaoItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(net.minecraft.world.item.ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) return;     // (the gear layer has it)
            if (guandao == null) guandao = Minecraft.getInstance().getEntityModels().bakeLayer(GUANDAO).getChild("guandao");
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            // model space has y down: turned upright, the edge underneath; tipped up ahead, in toward the middle
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            pose.mulPose(Axis.XP.rotationDegrees(-20));
            pose.mulPose(Axis.YP.rotationDegrees(ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -12 : 12));
            pose.scale(0.72f, 0.72f, 0.72f);
            guandao.resetPose();
            guandao.xRot = guandao.yRot = guandao.zRot = guandao.x = guandao.y = guandao.z = 0;
            guandao.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GUANDAO_TEX)), light, overlay);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the controls

    static boolean holding(Minecraft mc) {
        return mc.player != null && wearing(mc.player) && Identity.bound(mc.player.getMainHandItem());
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (!holding(mc)) return;
        if (e.isUseItem()) {
            if (e.getHand() != InteractionHand.MAIN_HAND || KitClient.interactive(mc)) return;
            e.setCanceled(true);
            e.setSwingHand(false);
            IdentityClient.send(Identity.A_USE, mc.options.keyShift.isDown() ? 1 : 0, 0);
            return;
        }
        if (!e.isAttack()) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (clientTicks - lastSwing < 3) return;
        lastSwing = clientTicks;
        IdentityClient.send(Identity.A_SKILL, 0, 0);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            KIT.clear();
            clientTicks = 0;
            readyCleaver = readyCommand = readyGuard = readyBlood = 0;
            lastSwing = -99;
            bWasDown = false;
            PUSHED.clear();
            lastLevel = lastPlayer = null;
            return;
        }
        checkWorld(mc);
        if (mc.isPaused()) return;
        clientTicks++;
        boolean down = GloveClient.WHEEL_KEY.isDown();
        if (down && !bWasDown && mc.screen == null && wearing(mc.player)) IdentityClient.send(Identity.A_MOUNT, 0, 0);
        bWasDown = down;
    }

    // ------------------------------------------------------------------ the HUD

    /** Beside the hotbar: Poise (potency, count), Bolus Contamination and Tarnished Blood on the left; the moves on the right. */
    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !wearing(mc.player) || com.slop.projectminecraft.client.CinematicCamera.locksInput()) return;
        Kit k = KIT.get(mc.player.getId());
        int poise = k == null ? 0 : k.poise, count = k == null ? 0 : k.count, tier = k == null ? 1 : k.tier, bolus = k == null ? 0 : k.contamination;
        int w = g.guiWidth(), h = g.guiHeight(), px = w / 2 - 91 - 8 - 74, py = h - 24;
        if (!mc.player.getOffhandItem().isEmpty() && mc.options.mainHand().get() == HumanoidArm.RIGHT) px -= 29;
        g.fill(px, py, px + 74, py + 22, 0xC0140A0C);
        g.fill(px, py, px + 1, py + 22, 0xFFB01820);
        // Poise: a bar of its potency, its count at the end
        small(g, mc, Component.translatable("gui.projectminecraft.kit.poise"), px + 4, py + 3, 0xFF8FDCE8);
        g.fill(px + 27, py + 3, px + 62, py + 7, 0xFF1C2A2E);
        g.fill(px + 27, py + 3, px + 27 + 35 * poise / com.slop.projectminecraft.pinky.PinkyEffects.MAX_POISE, py + 7, 0xFF6FC7D8);
        small(g, mc, Component.literal(poise == 0 ? "-" : String.valueOf(count)), px + 65, py + 3, 0xFFE6F6F8);
        // Bolus Contamination (tier III): pips
        small(g, mc, Component.translatable("gui.projectminecraft.kit.bolus"), px + 4, py + 9, tier >= 3 ? 0xFFE8B048 : 0xFF6A6058);
        for (int i = 0; i < PinkyKit.MAX_CONTAMINATION; i++)
            g.fill(px + 27 + i * 7, py + 9, px + 32 + i * 7, py + 13, i < bolus ? bolus >= PinkyKit.ENHANCED_AT ? 0xFFF03038 : 0xFFE8B048 : 0xFF2C2018);
        long blood = readyBlood - clientTicks;
        boolean hot = k != null && k.hot;
        small(g, mc, Component.translatable("gui.projectminecraft.kit.blood"), px + 4, py + 15, hot ? 0xFFFF4040 : blood > 0 ? 0xFF7A5050 : 0xFFD84048);
        small(g, mc, hot ? Component.translatable("gui.projectminecraft.kit.blood_hot") : blood > 0 ? Component.literal((blood + 19) / 20 + "s")
                : Component.translatable("gui.projectminecraft.kit.blood_ready"), px + 44, py + 15, blood > 0 && !hot ? 0xFFE06060 : 0xFFF0D8D8);
        // (the Answer: whose turn it is, in their Branch's colour)
        int next = k == null ? 0 : Mth.clamp(k.next, 0, 3);
        String[][] moves = {{"LMB", "Path"}, {"RMB", "Cleaver"}, {"Sh+R", com.slop.projectminecraft.pinky.Adept.name(next).getString()}, {GloveClient.WHEEL_KEY.getTranslatedKeyMessage().getString(), "Keenclaw"}};
        long[] ready = {0, readyCleaver, readyCommand, readyGuard};
        int sx = w / 2 + 96, sy = h - 22;
        for (int i = 0; i < moves.length; i++) {
            int bx = sx + i * 30;
            boolean red = i == 2 && bolus >= PinkyKit.ENHANCED_AT;
            g.fill(bx, sy, bx + 28, sy + 20, red ? 0xC0601014 : 0xC0140A0C);
            if (i == 2) g.fill(bx, sy + 19, bx + 28, sy + 20, ADEPT_COLOR[next]);
            long left = ready[i] - clientTicks;
            if (left > 0) g.fill(bx, sy, bx + 28, sy + 20, 0x90000000);
            g.drawCenteredString(mc.font, moves[i][0], bx + 14, sy + 2, 0xFFF0E0D8);
            g.pose().pushPose();
            g.pose().translate(bx + 14, sy + 12, 0);
            float fit = Math.min(0.6f, 27f / mc.font.width(moves[i][1]));
            g.pose().scale(fit, fit, 1);
            g.drawCenteredString(mc.font, left > 0 ? String.valueOf((left + 19) / 20) : moves[i][1], 0, 0, left > 0 ? 0xFFE06060 : i == 2 ? ADEPT_COLOR[next] : 0xFFE8B8A0);
            g.pose().popPose();
        }
    }

    static void small(GuiGraphics g, Minecraft mc, Component s, int x, int y, int colour) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.55f, 0.55f, 1);
        g.drawString(mc.font, s, 0, 0, colour, false);
        g.pose().popPose();
    }
}
