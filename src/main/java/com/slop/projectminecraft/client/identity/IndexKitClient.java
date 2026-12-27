package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.index.FigureRenderer;
import com.slop.projectminecraft.client.index.ProxyFx;
import com.slop.projectminecraft.client.arsenal.GloveClient;
import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.client.pinky.AdeptAnim;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.IndexKit;
import com.slop.projectminecraft.network.IndexKitPayload;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Index Messenger on a player, client side: their own head on Yan's clothes and jointed limbs (index_id, tools/gen_yan.py), moved by
 * the clips of tools/yan_moves.py; the sword as it comes unchained, in both views; the controls and the HUD.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class IndexKitClient {
    private IndexKitClient() {}

    static final class Kit {
        byte skill;
        int tier = 1, kinds, grace, karma;
        long openUntil;
        float start, shield;
        /** What they're doing for the drawing's sake (a move, standing, or as the game has them), and what it's blending from. */
        long mode = -1;
        float since;
        @Nullable AdeptAnim.Pose shown, from;
    }

    static final Map<Integer, Kit> KIT = new HashMap<>();
    static final int STAND = 100, OWN = 101, TURNS = 90;
    static final String FIGURE = "index_id";
    static final float SCALE = 0.9375f, FOOT = 1.501f;
    /** Models that carry a move's leg offsets (vanilla never resets those): put back before anyone else is drawn. */
    static final Set<PlayerModel<?>> DIRTY = Collections.newSetFromMap(new WeakHashMap<>());
    static final ArrayDeque<Boolean> PUSHED = new ArrayDeque<>();
    static long clientTicks, readyWill, readyBrand, readyGuard, lastSwing = -99;
    static boolean bWasDown;
    @Nullable static Object lastLevel, lastPlayer;
    @Nullable private static AdeptAnim clips;
    /** As whoever's being drawn now was posed (the gear layer comes right after). */
    static AdeptAnim.Pose drawn = new AdeptAnim.Pose();

    static AdeptAnim clips() {
        if (clips == null) clips = new AdeptAnim(FIGURE);
        return clips;
    }

    static void checkWorld(Minecraft mc) {
        if (mc.level == lastLevel && mc.player == lastPlayer) return;
        lastLevel = mc.level;
        lastPlayer = mc.player;
        KIT.clear();
        PUSHED.clear();
    }

    public static void receive(IndexKitPayload p) {
        Minecraft mc = Minecraft.getInstance();
        checkWorld(mc);
        Kit k = KIT.computeIfAbsent(p.entity(), e -> new Kit());
        Entity who = mc.level == null ? null : mc.level.getEntity(p.entity());
        if (p.skill() != k.skill) k.start = who == null ? 0 : who.tickCount;
        k.skill = p.skill();
        k.tier = p.tier();
        k.kinds = p.kinds();
        k.grace = p.grace();
        k.openUntil = clientTicks + p.open();
        if (mc.player != null && p.entity() == mc.player.getId()) {
            k.shield = p.shield();
            k.karma = p.karma();
            readyWill = clientTicks + p.cdWill();
            readyBrand = clientTicks + p.cdBrand();
            readyGuard = clientTicks + p.cdGuard();
        }
    }

    public static boolean wearing(Entity e) {
        return IdentityClient.shown(e) == Identity.INDEX;
    }

    /** Whether the lock's open. */
    public static boolean open(Entity e) {
        Kit k = KIT.get(e.getId());
        return k != null && k.openUntil > clientTicks;
    }

    /** How many of the four chains are off. */
    public static int off(Entity e) {
        Kit k = KIT.get(e.getId());
        return k == null ? 0 : Integer.bitCount(k.kinds);
    }

    /** Whether part {@code n} of the lock and its chains is still on, {@code off} of them gone. */
    public static boolean holds(String n, int off, boolean open) {
        if (open) return !n.startsWith("gs_lock") && !n.startsWith("gs_chain");
        return !(off >= 1 && n.startsWith("gs_chain_a_") || off >= 2 && n.startsWith("gs_chain_b2_") || off >= 3 && (n.startsWith("gs_chain_a2_") || n.startsWith("gs_chain_b_")));
    }

    /** For what the blade leaves in the air. */
    @Nullable
    public static ProxyFx.Who sweep(AbstractClientPlayer p) {
        if (!wearing(p)) return null;
        Kit k = KIT.get(p.getId());
        return k == null ? null : new ProxyFx.Who(p, FIGURE, IndexKit.CLIPS[k.skill], k.start, SCALE, k.openUntil > clientTicks, true);
    }

    // ------------------------------------------------------------------ the pose

    /** The parts as the game has them now (what it turns every limb by, elbows and knees straight). */
    static AdeptAnim.Pose own(PlayerModel<?> m) {
        AdeptAnim.Pose o = new AdeptAnim.Pose();
        own(o, "head", m.head);
        own(o, "body", m.body);
        own(o, "right_arm", m.rightArm);
        own(o, "left_arm", m.leftArm);
        own(o, "right_leg", m.rightLeg);
        own(o, "left_leg", m.leftLeg);
        for (String j : new String[]{"right_forearm", "left_forearm", "r_hand", "l_hand", "right_shin", "left_shin", "right_foot", "left_foot"}) o.rot.put(j, new Quaternionf());
        o.rot.put("greatsword", new Quaternionf().rotationX(0.12f));
        return o;
    }

    private static void own(AdeptAnim.Pose o, String n, ModelPart m) {
        o.rot.put(n, new Quaternionf().rotationZYX(m.zRot, m.yRot, m.xRot));
        o.at.put(n, new Vector3f(m.x, m.y, m.z));
    }

    /** On their feet with the sword in hand: they stand and go as he does. */
    static boolean stands(AbstractClientPlayer p) {
        return (p.getPose() == Pose.STANDING) && !p.isPassenger() && !p.isInWater() && !p.onClimbable() && !p.isUsingItem() && Identity.bound(p.getMainHandItem());
    }

    /** Their pose at {@code age} ({@code own}: as the game has them; null: only the whole body's turn and place matter). {@code keep}: this is the one that's drawn. */
    static AdeptAnim.Pose now(Kit k, AbstractClientPlayer p, float age, float partial, @Nullable AdeptAnim.Pose own, boolean keep) {
        AdeptAnim an = clips();
        boolean mirror = IdentityClient.preview >= 0;
        DistortClient.Human form = mirror ? null : DistortClient.human(p, partial);
        int what = mirror ? STAND : form != null ? TURNS : k.skill != IndexKit.S_NONE ? k.skill : stands(p) ? STAND : OWN;
        long mode = what == TURNS ? what + 1000L * form.start() : what < STAND ? what + 1000L * (int) k.start : what;
        if (mode != k.mode) {
            k.from = k.shown;
            k.since = what == TURNS ? age - form.t() : what < STAND ? k.start : age;
            k.mode = mode;
        }
        AdeptAnim.Pose o;
        if (what == OWN) o = own == null ? new AdeptAnim.Pose() : own;
        else if (what == STAND) {
            float len = an.length("idle"), sp = mirror ? 0 : p.walkAnimation.speed(partial), ph = p.walkAnimation.position(partial) * 0.6662f / Mth.TWO_PI * 1.5f;
            o = an.at("idle", len > 0 ? age % len : 0);
            float go = Mth.clamp(sp * 3, 0, 1), run = Mth.clamp((sp - 0.55f) / 0.35f, 0, 1);
            ph -= Mth.floor(ph);
            if (go > 0.02f) o = AdeptAnim.mix(o, run <= 0 ? an.at("walk", ph) : AdeptAnim.mix(an.at("walk", ph), an.at("run", ph), run, false), go, false);
            if (own != null) {
                // their own eyes, and a slow breath
                AdeptAnim.Pose q = AdeptAnim.mix(o, o, 0, false);
                q.rot.put("head", own.rot.get("head"));
                float b = Mth.sin(age * 0.08f) * 0.025f * (1 - go);
                q.rot.computeIfPresent("left_arm", (n, r) -> new Quaternionf().rotationX(-b).mul(r));
                o = q;
            }
        } else if (what == TURNS) o = an.at(form.clip(), form.t());
        else o = an.at(IndexKit.CLIPS[what], age - k.start);
        float in = age - k.since;
        if (k.from != null) {
            if (in < AdeptAnim.BLEND) o = AdeptAnim.mix(k.from, o, Mth.clamp((in + 0.5f) / AdeptAnim.BLEND, 0, 1), true);
            else k.from = null;
        }
        if (keep) k.shown = o;
        return o;
    }

    static void limb(AdeptAnim.Pose o, String n, ModelPart m) {
        m.resetPose();
        Quaternionf q = o.rot.get(n);
        if (q != null) AdeptAnim.turn(m, q);
        Vector3f at = o.at.get(n);
        if (at != null) m.setPos(at.x, at.y, at.z);
    }

    /** (HumanoidModelMixin, after vanilla's own animation.) */
    public static void pose(HumanoidModel<?> model, LivingEntity e, float age) {
        if (!(model instanceof PlayerModel<?> m)) return;
        if (DIRTY.remove(m)) {
            m.rightLeg.x = m.rightPants.x = -1.9f;
            m.leftLeg.x = m.leftPants.x = 1.9f;
            m.body.zRot = m.jacket.zRot = 0;
        }
        if (MiddleKitClient.firstPerson || !(e instanceof AbstractClientPlayer p) || !wearing(p)) return;
        Kit k = IdentityClient.preview >= 0 ? new Kit() : KIT.computeIfAbsent(p.getId(), n -> new Kit());
        AdeptAnim.Pose o = now(k, p, age, age - p.tickCount, own(m), true);
        limb(o, "head", m.head);
        limb(o, "body", m.body);
        limb(o, "right_arm", m.rightArm);
        limb(o, "left_arm", m.leftArm);
        limb(o, "right_leg", m.rightLeg);
        limb(o, "left_leg", m.leftLeg);
        m.hat.copyFrom(m.head);
        // nothing of theirs but the head: his clothes have limbs of their own in them
        m.body.visible = m.rightArm.visible = m.leftArm.visible = m.rightLeg.visible = m.leftLeg.visible = false;
        m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = false;
        drawn = o;
        DIRTY.add(m);
        MiddleKitClient.DIRTY.add(m);
    }

    /** The whole body's turn and place (about the hips, in the model's own space), put in before the renderer turns to face them. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerPre(RenderPlayerEvent.Pre e) {
        boolean push = false;
        if (e.getEntity() instanceof AbstractClientPlayer p && wearing(p) && IdentityClient.preview < 0 && KIT.get(p.getId()) != null) {
            float partial = e.getPartialTick(), age = p.tickCount + partial;
            Kit k = KIT.get(p.getId());
            AdeptAnim.Pose o = now(k, p, age, partial, null, false);
            Matrix4f in = new Matrix4f().rotate(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot))).scale(-SCALE, -SCALE, SCALE).translate(0, -FOOT, 0);
            Matrix4f by = new Matrix4f().translate(o.pos.x / 16, (o.pos.y + 12) / 16, o.pos.z / 16).rotate(o.root).translate(0, -12 / 16f, 0);
            Matrix4f all = new Matrix4f(in).mul(by).mul(new Matrix4f(in).invert());
            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            push = true;
            // (crouching, the game draws them lower: a move has them on their feet)
            if (k.skill != IndexKit.S_NONE && p.isCrouching()) pose.translate(0, 0.125f, 0);
            pose.last().pose().mul(all);
            pose.last().normal().mul(new Matrix3f(all));
        }
        PUSHED.push(push);
    }

    @SubscribeEvent
    public static void onPlayerPost(RenderPlayerEvent.Post e) {
        if (!PUSHED.isEmpty() && PUSHED.pop()) e.getPoseStack().popPose();
    }

    /** All he wears, his limbs in it, and the sword. */
    public static final class GearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        static final ResourceLocation SHEET = FigureRenderer.tex(FIGURE + "_parts"), GLOW = FigureRenderer.tex(FIGURE + "_glow"), LIT = FigureRenderer.tex(FIGURE + "_lit");
        final PartsModel parts;
        final List<ModelPart> train = new ArrayList<>();

        public GearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet models) {
            super(parent);
            parts = new PartsModel(FIGURE, models.bakeLayer(FigureRenderer.layer(FIGURE)));
            parts.all().forEach((n, m) -> {
                if (n.startsWith("cape_") && n.endsWith("_1")) train.add(m);
            });
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            if (!wearing(p) || p.isInvisible()) return;
            boolean mirror = IdentityClient.preview >= 0, open = !mirror && open(p);
            int off = mirror ? 0 : off(p);
            Kit k = mirror ? null : KIT.get(p.getId());
            float go = mirror ? 0 : Math.min(1, limbAmount * 1.6f), moving = k == null || k.skill == IndexKit.S_NONE ? 0 : 1;
            clips().apply(drawn, parts.all(), age, Math.max(go * 1.6f, 2f * moving));
            parts.all().forEach((n, m) -> {
                if (n.startsWith("gs_") && !holds(n, off, open)) m.visible = false;
            });
            parts.part("greatsword").visible = mirror || Identity.bound(p.getMainHandItem());
            float fall = (float) Mth.clamp(-p.getDeltaMovement().y - 0.1, 0, 0.8);
            FigureRenderer.trail(train, p.getPose() == Pose.SWIMMING ? 0 : go * (0.18f + 0.03f * Mth.sin(age * 0.35f)) + 0.5f * fall);
            PlayerModel<AbstractClientPlayer> m = getParentModel();
            int overlay = LivingEntityRenderer.getOverlayCoords(p, 0);
            parts.render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SHEET)), light, overlay, -1);
            if (open) parts.render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(LIT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
            parts.render(m, pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
            // nine of Grace: the threads at the chest are about to come out of it
            if (k != null && (k.grace >= com.slop.projectminecraft.identity.IndexSlips.GRACE || DistortClient.human(p, partial) instanceof DistortClient.Human h && h.clip().equals("distort"))) {
                int b = (int) (150 + 100 * Mth.sin(age * 0.22f));
                parts.render(m, pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | b << 16 | b << 8 | 255);
            }
        }
    }

    // ------------------------------------------------------------------ first person

    /** From -1 (drawn back) through 0 at {@code land} to 1 (gone through), over {@code w} ticks before it; then it stays, and comes back by {@code end}. */
    static float arc(float t, float land, float w, float end) {
        if (t < land - w * 2) return 0;
        if (t < land - w) return -Mth.clamp((t - (land - w * 2)) / (w * 0.7f), 0, 1);
        if (t < land + w * 0.6f) return Mth.lerp(RicardoAnim.smooth((t - land + w) / (w * 1.6f)), -1, 1);
        return 1 - Mth.clamp((t - (end - 5)) / 5, 0, 1);
    }

    static float hold(float t, float a, float b, float e) {
        return PinkyKitClient.win(t, a, b, e);
    }

    /** The sword in your hand as you see it, move by move (vanilla's swing never plays: the kit cancels it). */
    public static boolean firstPerson(PoseStack pose, net.minecraft.client.player.LocalPlayer p, HumanoidArm arm, float partial, float equip) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * 0.56f, -0.52f - equip * 0.6f, -0.72f);
        Kit k = KIT.get(p.getId());
        if (k == null || k.skill == IndexKit.S_NONE) return true;
        float t = p.tickCount + partial - k.start, sweep = 0, tip = 0, thrust = 0, up = 0, across = 0, in = 0;
        switch (k.skill) {
            case IndexKit.S_CUT1 -> {
                float a = arc(t, 6, 2.5f, 15);
                tip = a < 0 ? a * 0.55f : a * 0.9f;
                sweep = -0.25f * a;
            }
            case IndexKit.S_CUT2 -> {
                up = hold(t, 0, 7, 2.5f);
                tip = up * 1.05f - 0.75f * hold(t, 6, 18, 1.2f);
                in = 0.6f * hold(t, 0, 18, 3);
            }
            case IndexKit.S_CUT3 -> thrust = -0.5f * hold(t, 1, 8, 3) + 1.15f * hold(t, 6.8f, 21, 1.4f);
            case IndexKit.S_WILL -> {
                across = hold(t, 0, 8, 2);
                sweep = arc(t, 11, 2, 24);
            }
            case IndexKit.S_BRAND -> {
                float w = hold(t, 2, 17, 2);
                sweep = w * 0.32f * Mth.sin(t * 1.55f);
                tip = w * (0.25f + 0.22f * Mth.cos(t * 1.1f));
                in = 0.6f * hold(t, 1, 30, 3);
                thrust = -0.45f * hold(t, 15, 20, 2) + 1.1f * hold(t, 18.8f, 30, 1.4f);
            }
            case IndexKit.S_BLADE -> {
                up = hold(t, 1, 28, 6);
                tip = up * 0.95f - 0.75f * hold(t, 26.5f, 42, 1.4f);
                in = 0.8f * hold(t, 0, 42, 4);
            }
            case IndexKit.S_GUARD -> {
                // (across them, its point down to the left)
                across = 1.7f * Mth.clamp(t / 3, 0, 1);
                up = 3.2f * Mth.clamp(t / 3, 0, 1);
            }
            case IndexKit.S_ANSWER -> sweep = t < 8 ? arc(t, 4, 1.6f, 14) : 1 - 2 * RicardoAnim.smooth(Mth.clamp((t - 9.4f) / 2.6f, 0, 1)) * (1 - 0.5f * Mth.clamp((t - 16) / 5, 0, 1));
            default -> {}
        }
        pose.translate(-side * (0.36f * in + 0.42f * sweep), 0.10f * up + 0.10f * across, -0.42f * thrust - 0.12f * Math.abs(sweep));
        pose.mulPose(Axis.YP.rotationDegrees(side * sweep * 68));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (sweep * 34 + across * 62)));
        pose.mulPose(Axis.XP.rotationDegrees(78 * tip - 28 * Math.max(0, thrust)));
        return true;
    }

    // ------------------------------------------------------------------ the controls

    static boolean holding(Minecraft mc) {
        return mc.player != null && wearing(mc.player) && (Identity.bound(mc.player.getMainHandItem()) || DistortClient.on(mc.player));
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
            clientTicks = readyWill = readyBrand = readyGuard = 0;
            lastSwing = -99;
            bWasDown = false;
            PUSHED.clear();
            lastLevel = lastPlayer = null;
            return;
        }
        checkWorld(mc);
        if (mc.isPaused()) return;
        clientTicks++;
        // in a move the whole of them goes the way they look
        for (var p : mc.level.players()) {
            Kit k = KIT.get(p.getId());
            if (k != null && k.skill != IndexKit.S_NONE) p.yBodyRot = Mth.rotLerp(0.6f, p.yBodyRot, p.getYRot());
        }
        boolean down = GloveClient.WHEEL_KEY.isDown();
        if (down && !bWasDown && mc.screen == null && wearing(mc.player)) IdentityClient.send(Identity.A_MOUNT, mc.options.keyShift.isDown() ? 1 : 0, 0);
        bWasDown = down;
    }

    // ------------------------------------------------------------------ the HUD

    /** Beside the hotbar: Grace, the lock's four chains (open: how long it is yet) and the shield, Karma over it, on the left; the moves on the right, the slip above them. */
    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !wearing(mc.player) || com.slop.projectminecraft.client.CinematicCamera.locksInput()) return;
        Kit k = KIT.computeIfAbsent(mc.player.getId(), n -> new Kit());
        int w = g.guiWidth(), h = g.guiHeight(), px = w / 2 - 91 - 8 - 74, more = k.karma > 0 ? 8 : 0, py = h - 24 - more;
        if (!mc.player.getOffhandItem().isEmpty() && mc.options.mainHand().get() == HumanoidArm.RIGHT) px -= 29;
        if (DistortClient.on(mc.player)) {
            DistortClient.hud(g, mc, dt.getGameTimeDeltaPartialTick(false));
            return;
        }
        if (k.tier >= 3) {
            // whether nine of Grace is worth anything more yet
            long wait = DistortClient.wait(mc.player);
            boolean full = k.grace >= com.slop.projectminecraft.identity.IndexSlips.GRACE;
            if (wait > 0) PinkyKitClient.small(g, mc, Component.translatable("gui.projectminecraft.kit.distort.wait", (wait + 19) / 20), px + 1, py - 18, 0xFF8A93A6);
            else if (full) PinkyKitClient.small(g, mc, Component.translatable("gui.projectminecraft.kit.distort.ready"), px + 1, py - 18, Mth.sin(clientTicks * 0.3f) > 0 ? 0xFFDDF3FF : 0xFF58B8FF);
        }
        SlipHud.grace(g, px, py - 11, k.grace, clientTicks + dt.getGameTimeDeltaPartialTick(false));
        long left = k.openUntil - clientTicks;
        boolean open = left > 0;
        g.fill(px, py, px + 74, py + 22 + more, 0xC00C0D12);
        g.fill(px, py, px + 1, py + 22 + more, open ? 0xFF58B8FF : 0xFFCDB468);
        PinkyKitClient.small(g, mc, Component.translatable("gui.projectminecraft.kit.lock"), px + 4, py + 4, open ? 0xFF8FD4FF : 0xFFCDB468);
        if (open) {
            g.fill(px + 27, py + 4, px + 70, py + 8, 0xFF101A2C);
            g.fill(px + 27, py + 4, px + 27 + (int) (43 * left / IndexKit.OPEN_T), py + 8, 0xFF3F9CFF);
        } else for (int i = 0; i < IndexKit.NEED; i++) {
            int x = px + 27 + i * 11, c = i < Integer.bitCount(k.kinds) ? 0xFF2B2A30 : 0xFFCDB468;
            // a link each: gone dark once it's off
            g.fill(x, py + 4, x + 9, py + 5, c);
            g.fill(x, py + 7, x + 9, py + 8, c);
            g.fill(x, py + 5, x + 1, py + 7, c);
            g.fill(x + 8, py + 5, x + 9, py + 7, c);
        }
        PinkyKitClient.small(g, mc, Component.translatable("gui.projectminecraft.kit.shield"), px + 4, py + 13, k.shield > 0 ? 0xFFE8E6E2 : 0xFF6A6870);
        g.fill(px + 27, py + 13, px + 70, py + 17, more > 0 ? 0xFF33313B : 0xFF1B1A20);
        g.fill(px + 27, py + 13, px + 27 + (int) (43 * Mth.clamp(k.shield / (mc.player.getMaxHealth() * 0.15f), 0, 1)), py + 17, 0xFFDFDEDF);
        SlipHud.stain(g, px + 27, py + 13, 43, 4, k.karma);
        if (more > 0) {
            PinkyKitClient.small(g, mc, Component.translatable("gui.projectminecraft.kit.karma"), px + 4, py + 21, 0xFF86B8E8);
            PinkyKitClient.small(g, mc, Component.literal(k.karma + " / " + com.slop.projectminecraft.identity.IndexSlips.KARMA), px + 27, py + 21, k.karma >= com.slop.projectminecraft.identity.IndexSlips.KARMA ? 0xFFE06060 : 0xFF86B8E8);
        }
        String[][] moves = {{"LMB", "volition"}, {"RMB", "will"}, {"Sh+R", open ? "blade" : "brand"}, {GloveClient.WHEEL_KEY.getTranslatedKeyMessage().getString(), "faith"}};
        long[] ready = {0, readyWill, open ? 0 : readyBrand, readyGuard};
        int sx = w / 2 + 96, sy = h - 22, asked = SlipHud.asks();
        SlipHud.slip(g, mc, sx, sy - 5, dt.getGameTimeDeltaPartialTick(false));
        for (int i = 0; i < moves.length; i++) {
            int bx = sx + i * 30;
            boolean lit = i == 2 && open;
            g.fill(bx, sy, bx + 28, sy + 20, lit ? 0xC0123A70 : 0xC00C0D12);
            if (lit) g.fill(bx, sy + 19, bx + 28, sy + 20, 0xFF8FD4FF);
            long wait = ready[i] - clientTicks;
            if (wait > 0) g.fill(bx, sy, bx + 28, sy + 20, 0x90000000);
            if (i == asked) {
                // the one the slip asks for
                int c = 0xFF000000 | (Mth.sin((clientTicks % 1000) * 0.35f) > 0 ? 0x8FD4FF : 0x3F8CE0);
                g.fill(bx - 1, sy - 1, bx + 29, sy, c);
                g.fill(bx - 1, sy + 20, bx + 29, sy + 21, c);
                g.fill(bx - 1, sy, bx, sy + 20, c);
                g.fill(bx + 28, sy, bx + 29, sy + 20, c);
            }
            g.drawCenteredString(mc.font, moves[i][0], bx + 14, sy + 2, 0xFFE8E6E2);
            Component name = wait > 0 ? Component.literal(String.valueOf((wait + 19) / 20)) : Component.translatable("gui.projectminecraft.kit.index." + moves[i][1]);
            g.pose().pushPose();
            g.pose().translate(bx + 14, sy + 12, 0);
            float fit = Math.min(0.6f, 27f / mc.font.width(name));
            g.pose().scale(fit, fit, 1);
            g.drawCenteredString(mc.font, name, 0, 0, wait > 0 ? 0xFFE06060 : lit ? 0xFFB8E4FF : 0xFFCDB468);
            g.pose().popPose();
        }
    }
}
