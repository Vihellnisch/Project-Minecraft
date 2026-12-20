package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.arsenal.GloveClient;
import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.client.ring.RingRenderers;
import com.slop.projectminecraft.client.ring.RufoAnim;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.RingBurst;
import com.slop.projectminecraft.identity.RingKit;
import com.slop.projectminecraft.network.RingKitPayload;
import com.slop.projectminecraft.ring.Rufo;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Ring Fauvist Docent's kit on the client. Each player wearing it plays Rufo's own keyframes (RufoAnim) for the move they're
 * in, at the kit's speed, blended in and out; between moves the bear arm hangs heavy and forward as she holds it. On their body:
 * her bear arm (left), bird leg (right) and tail, the wolf mask on for Burst Forth; the arm runs red and swells as the threads
 * bite. In first person you see the bear arm itself. The swing is never a plain hit; right-click (sneak too) and B are the moves.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class RingKitClient {
    private RingKitClient() {}

    static final class Kit {
        byte skill, tier = 1;
        int start, id;
        @Nullable float[] blendFrom, shown;
    }

    static final Map<Integer, Kit> KIT = new HashMap<>();
    static long clientTicks, readyPrimary, readyBrutal, readyBurst, readyGuard, lastSwing = -99;
    static boolean bWasDown;
    static final ArrayDeque<Boolean> PUSHED = new ArrayDeque<>();
    /** (The player renderer's own scale: her keys are in model blocks at 1.) */
    static final float SCALE = 0.9375f, MID = 0.95f;
    @Nullable static Object lastLevel, lastPlayer;
    static final java.util.Set<PlayerModel<?>> DIRTY = MiddleKitClient.DIRTY;
    /** (Tours: the gear and mask shown on the player whatever they wear.) */
    public static boolean tourGear, tourMask;

    /** A move's keys: {anim, first key, speed}. */
    @Nullable
    static float[] anim(byte skill) {
        return switch (skill) {
            case RingKit.S_OVERPAINT -> new float[]{RufoAnim.id(Rufo.OVERPAINT), RingKit.OV_FROM, RingKit.SP_OV};
            case RingKit.S_PRIMARY -> new float[]{RufoAnim.id(Rufo.PRIMARY), RingKit.PR_FROM, RingKit.SP_PR};
            case RingKit.S_BRUTAL -> new float[]{RufoAnim.BRUTAL, 0, RingKit.SP_BRUTAL};
            case RingKit.S_BURST -> new float[]{RufoAnim.BURST_CINE, 0, 1};
            case RingKit.S_GUARD -> new float[]{RufoAnim.GUARD, 0, 1};
            case RingKit.S_TRIM -> new float[]{RufoAnim.TRIM, 0, RingKit.SP_TRIM};
            case RingKit.S_CRITIQUE -> new float[]{RufoAnim.id(Rufo.CRITIQUE), RingKit.CR_FROM, RingKit.SP_CR};
            default -> null;
        };
    }

    static void checkWorld(Minecraft mc) {
        if (mc.level == lastLevel && mc.player == lastPlayer) return;
        lastLevel = mc.level;
        lastPlayer = mc.player;
        KIT.clear();
        PUSHED.clear();
    }

    public static void receive(RingKitPayload p) {
        Minecraft mc = Minecraft.getInstance();
        checkWorld(mc);
        RufoAnim.init();
        Kit k = KIT.computeIfAbsent(p.entity(), e -> new Kit());
        Entity who = mc.level == null ? null : mc.level.getEntity(p.entity());
        k.id = p.entity();
        if (p.skill() != k.skill) {
            if (k.skill == RingKit.S_BURST) RingBurstClient.ended(p.entity());
            k.start = who == null ? 0 : who.tickCount;
            k.blendFrom = k.shown == null ? null : k.shown.clone();
        }
        k.skill = p.skill();
        k.tier = p.tier();
        if (mc.player != null && p.entity() == mc.player.getId()) {
            readyPrimary = clientTicks + p.cdPrimary();
            readyBrutal = clientTicks + p.cdBrutal();
            readyBurst = clientTicks + p.cdBurst();
            readyGuard = clientTicks + p.cdGuard();
        }
    }

    public static boolean wearing(Entity e) {
        return IdentityClient.shown(e) == Identity.RING;
    }

    static boolean posed(Kit k, float age) {
        return k.skill != RingKit.S_NONE || (k.blendFrom != null && age >= k.start && age - k.start < RicardoAnim.BLEND);
    }

    /** Where in Rufo's keys the move is at {@code age} (-1: none). */
    static float key(Kit k, float age) {
        float[] a = anim(k.skill);
        if (k.skill == RingKit.S_BURST) {
            // keyed to the cutscene's script, slowed where it slows
            float c = RingBurstClient.key(k.id, age - (float) Math.floor(age));
            if (c >= 0) return c;
        }
        return a == null ? -1 : a[1] + (age - k.start) * a[2];
    }

    /**
     * The move's pose on the player (their side). An Identity's a mirror: her left (the bear arm) is the player's right, so her
     * keys are played mirrored, and what's blended from is mirrored into her side and back.
     */
    static float[] pose(Kit k, float age, @Nullable float[] own) {
        float[] a = anim(k.skill);
        float real = age - k.start;
        float[] from = mirror(k.blendFrom), base = mirror(own);
        if (a == null) return mirror(RicardoAnim.poseAt(-1, 0, real, from, base));
        return mirror(RicardoAnim.poseAt((int) a[0], key(k, age), real, from, base));
    }

    /** A pose seen in a mirror: left and right swapped, every turn and tilt the other way. */
    @Nullable
    static float[] mirror(@Nullable float[] v) {
        if (v == null) return null;
        float[] o = v.clone();
        o[RicardoAnim.RAX] = v[RicardoAnim.LAX];
        o[RicardoAnim.LAX] = v[RicardoAnim.RAX];
        o[RicardoAnim.RAY] = -v[RicardoAnim.LAY];
        o[RicardoAnim.LAY] = -v[RicardoAnim.RAY];
        o[RicardoAnim.RAZ] = -v[RicardoAnim.LAZ];
        o[RicardoAnim.LAZ] = -v[RicardoAnim.RAZ];
        o[RicardoAnim.RLX] = v[RicardoAnim.LLX];
        o[RicardoAnim.LLX] = v[RicardoAnim.RLX];
        o[RicardoAnim.RLZ] = -v[RicardoAnim.LLZ];
        o[RicardoAnim.LLZ] = -v[RicardoAnim.RLZ];
        o[RicardoAnim.RK] = v[RicardoAnim.LK];
        o[RicardoAnim.LK] = v[RicardoAnim.RK];
        o[RicardoAnim.HZ] = -v[RicardoAnim.HZ];
        o[RicardoAnim.TWIST] = -v[RicardoAnim.TWIST];
        o[RicardoAnim.YAW] = -v[RicardoAnim.YAW];
        return o;
    }

    /** A model part copied as its mirror image (across the body's middle). */
    static void mirrorPart(ModelPart to, ModelPart from) {
        to.x = -from.x;
        to.y = from.y;
        to.z = from.z;
        to.xRot = from.xRot;
        to.yRot = -from.yRot;
        to.zRot = -from.zRot;
        to.xScale = from.xScale;
        to.yScale = from.yScale;
        to.zScale = from.zScale;
    }

    /** {@code to} posed as {@code from}'s mirror image: drawn under a scale of -1 across x, it lands on {@code from}'s body. */
    static void mirrorModel(PlayerModel<?> to, HumanoidModel<?> from) {
        to.young = false;     // (a model's young until told otherwise: drawn a baby's size)
        mirrorPart(to.head, from.head);
        mirrorPart(to.body, from.body);
        mirrorPart(to.rightArm, from.leftArm);
        mirrorPart(to.leftArm, from.rightArm);
        mirrorPart(to.rightLeg, from.leftLeg);
        mirrorPart(to.leftLeg, from.rightLeg);
    }

    /** Between moves: their own walk, the bear arm hanging heavy and a little forward as she holds it (a slow breath in it). */
    static float[] ready(PlayerModel<?> m, float age) {
        float[] own = RicardoAnim.own(m), r = RicardoAnim.eval(RufoAnim.READY_ID, 0);
        if (r == null) return own;
        float breath = Mth.sin(age * 0.07f) * 0.03f;
        // (her left arm's stance, on their right)
        own[RicardoAnim.RAX] = r[RicardoAnim.LAX] - breath + own[RicardoAnim.LLX] * 0.15f;
        own[RicardoAnim.RAY] = -r[RicardoAnim.LAY];
        own[RicardoAnim.RAZ] = -r[RicardoAnim.LAZ];
        return own;
    }

    /** (HumanoidModelMixin, after vanilla's own animation.) */
    public static void pose(HumanoidModel<?> model, LivingEntity e, float age) {
        if (!(model instanceof PlayerModel<?> m)) return;
        // the renderer's model is everyone's: the giant paw put back for whoever's drawn next
        if (m.rightArm.xScale != 1) {
            m.rightArm.xScale = m.rightArm.yScale = m.rightArm.zScale = 1;
            m.rightSleeve.xScale = m.rightSleeve.yScale = m.rightSleeve.zScale = 1;
        }
        if (!(e instanceof AbstractClientPlayer p) || !wearing(p)) return;
        // her suit's drawn just over their skin: their own outer layer (set again each frame by the renderer) under it
        m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = false;
        if (MiddleKitClient.firstPerson || IdentityClient.preview >= 0) return;
        Kit k = KIT.computeIfAbsent(p.getId(), i -> new Kit());
        RufoAnim.init();
        float g = 1 + 0.6f * giant(p, age);
        m.rightArm.xScale = m.rightArm.yScale = m.rightArm.zScale = g;
        m.rightSleeve.xScale = m.rightSleeve.yScale = m.rightSleeve.zScale = g;
        if (!posed(k, age)) {
            if (!Identity.bound(p.getMainHandItem())) {
                k.shown = null;
                return;
            }
            // only the arm: crouching, riding, swimming keep their own body and legs
            float[] v = ready(m, age);
            m.rightArm.xRot = v[RicardoAnim.RAX];
            m.rightArm.yRot = v[RicardoAnim.RAY] + m.body.yRot;
            m.rightArm.zRot = v[RicardoAnim.RAZ];
            m.rightSleeve.copyFrom(m.rightArm);
            v[RicardoAnim.LEAN] = 0;
            k.shown = v;
            return;
        }
        float[] v = RicardoAnim.foldKnees(m, pose(k, age, ready(m, age)));
        k.shown = v;
        RicardoAnim.apply(m, v);
        DIRTY.add(m);
    }

    // ------------------------------------------------------------------ what the moves do to the body

    /** How red the bear arm runs (the threads drawn tight), 0 to 1. */
    public static float red(Entity e, float age) {
        Kit k = KIT.get(e.getId());
        if (k == null) return 0;
        float kk = key(k, age);
        if (k.skill == RingKit.S_BRUTAL) return RicardoAnim.smooth((kk - RingKit.BR_SWELL) / 14f) * (1 - RicardoAnim.smooth((kk - 66) / 8f));
        if (k.skill == RingKit.S_BURST) return RicardoAnim.smooth((kk - 24) / 10f) * (1 - RicardoAnim.smooth((kk - 128) / 8f));
        return 0;
    }

    /** How giant the paw has grown (Déchaînement Brutal's lunge, punch and dash), 0 to 1. */
    static float giant(Entity e, float age) {
        Kit k = KIT.get(e.getId());
        if (k == null) return 0;
        float kk = key(k, age);
        if (k.skill == RingKit.S_BURST) return RicardoAnim.smooth((kk - 43) / 4f) * (1 - RicardoAnim.smooth((kk - 56) / 5f));
        if (k.skill != RingKit.S_BRUTAL) return 0;
        return RicardoAnim.smooth((kk - RingKit.BR_GIANT) / 4f) * (1 - RicardoAnim.smooth((kk - 34) / 5f));
    }

    /** The wolf mask: on for Burst Forth (from its first beats). */
    public static boolean masked(Entity e, float age) {
        if (tourMask) return true;
        Kit k = KIT.get(e.getId());
        return k != null && k.skill == RingKit.S_BURST && key(k, age) >= RingBurst.MASK_ON;
    }

    /** How far the tail's fanned up over the back (the coils before a dash), 0 to 1. */
    static float fan(Entity e, float age) {
        Kit k = KIT.get(e.getId());
        if (k == null) return 0;
        float kk = key(k, age);
        return switch (k.skill) {
            case RingKit.S_CRITIQUE -> win(kk, 4, 14);
            case RingKit.S_OVERPAINT -> win(kk, 22, 36);
            case RingKit.S_BURST -> win(kk, RingBurst.COIL - 3, RingBurst.FINAL);
            case RingKit.S_BRUTAL -> win(kk, 30, 50);
            default -> 0;
        };
    }

    static float win(float k, float a, float b) {
        return RicardoAnim.smooth((k - a) / 3f) * (1 - RicardoAnim.smooth((k - b) / 3f));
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
                // down to where the lowest foot or hand meets the floor (her own measure), never through it
                pose.translate(0, v[RicardoAnim.RY] - RufoAnim.ground(v) * SCALE, -v[RicardoAnim.RZ]);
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

    /** Rooted in the stance: no zoom from the slow. */
    @SubscribeEvent
    public static void onFov(net.neoforged.neoforge.client.event.ComputeFovModifierEvent e) {
        Kit k = KIT.get(e.getPlayer().getId());
        if (k != null && wearing(e.getPlayer()) && (k.skill == RingKit.S_BURST || k.skill == RingKit.S_CRITIQUE)) e.setNewFovModifier(1.1f);
    }

    public static final net.minecraft.client.model.geom.ModelLayerLocation SUIT_WIDE =
            new net.minecraft.client.model.geom.ModelLayerLocation(ProjectMinecraft.id("rufo_id_suit"), "wide"),
            SUIT_SLIM = new net.minecraft.client.model.geom.ModelLayerLocation(ProjectMinecraft.id("rufo_id_suit"), "slim");

    /** Her suit's mesh: the player's own shape, a hair over their skin. */
    public static net.minecraft.client.model.geom.builders.LayerDefinition suitLayer(boolean slim) {
        return net.minecraft.client.model.geom.builders.LayerDefinition.create(
                PlayerModel.createMesh(new net.minecraft.client.model.geom.builders.CubeDeformation(0.04f), slim), 64, 64);
    }

    /**
     * Rufo herself over a player in her Identity, all of her but her head: her white suit (the jacket, a sleeve, the skirt and its
     * hem, the lapels, the tooth chain, a shoe), the bear arm, the bird leg and the tail, and the wolf mask when it's on. Mirrored,
     * as an Identity is: drawn on a copy of their model posed as its mirror image, under a scale of -1 across x, so her left
     * (the bear arm) lands on their right.
     */
    public static final class GearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/ring/rufo_parts.png"),
                SUIT = ProjectMinecraft.id("textures/entity/ring/rufo_id_suit.png"), SUIT_THIN = ProjectMinecraft.id("textures/entity/ring/rufo_id_suit_slim.png");
        static final String[] TAIL = {"tail_1", "tail_2", "tail_3"};
        final PartsModel parts;
        final PlayerModel<AbstractClientPlayer> suit;
        final boolean slim;

        public GearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, PartsModel parts,
                         PlayerModel<AbstractClientPlayer> suit, boolean slim) {
            super(parent);
            this.parts = parts;
            this.suit = suit;
            this.slim = slim;
        }

        /** Hers that a player in the ID wears: everything off her head but her hair (the mask when it's on). */
        static boolean worn(String n, String on, boolean masked) {
            if (n.startsWith("mask_")) return masked;
            return !on.equals("head");
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial,
                           float age, float headYaw, float headPitch) {
            if (!(tourGear || wearing(p)) || p.isInvisible()) return;
            boolean masked = masked(p, age);
            for (int i = 0; i < TAIL.length; i++) {
                if (!parts.has(TAIL[i])) continue;
                ModelPart c = parts.part(TAIL[i]);
                c.resetPose();
                c.xRot += Math.min(1f, limbAmount) * 0.5f * (i == 0 ? 1f : 0.35f) + 0.05f * Mth.sin(age * 0.08f - i * 0.7f);
                c.zRot += 0.06f * Mth.sin(age * 0.06f - i * 0.9f);
            }
            float fan = fan(p, age);
            if (fan > 0 && parts.has(TAIL[0])) {
                parts.part(TAIL[0]).xRot -= 1.1f * fan;
                for (int i = 1; i < TAIL.length; i++) if (parts.has(TAIL[i])) parts.part(TAIL[i]).xRot -= 0.25f * fan;
            }
            mirrorModel(suit, getParentModel());
            suit.setAllVisible(false);
            suit.body.visible = suit.rightArm.visible = suit.leftArm.visible = suit.rightLeg.visible = suit.leftLeg.visible = true;
            int overlay = LivingEntityRenderer.getOverlayCoords(p, 0);
            float red = red(p, age);
            int gb = (int) (255 - 175 * red), tint = red <= 0 ? -1 : 0xFF000000 | 0xFF0000 | gb << 8 | gb;
            int glow = red <= 0 ? light : Math.max(light, LightTexture.pack((int) (15 * red), 15));
            pose.pushPose();
            pose.scale(-1, 1, 1);
            suit.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(slim ? SUIT_THIN : SUIT)), light, overlay, -1);
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
            parts.render(suit, pose, vc, light, overlay, -1, (n, on) -> worn(n, on, masked) && !on.equals("left_arm"));
            parts.render(suit, pose, vc, glow, overlay, tint, (n, on) -> on.equals("left_arm"));
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ first person: the bear arm

    @Nullable static PartsModel fpParts;
    @Nullable static PlayerModel<AbstractClientPlayer> fpSuit;

    static boolean holding(Minecraft mc) {
        return mc.player != null && wearing(mc.player) && Identity.bound(mc.player.getMainHandItem());
    }

    /** A blow's curve: out over {@code len} ticks from {@code at} and back. */
    static float bump(float t, float at, float len) {
        float u = (t - at) / len;
        return u <= 0 || u >= 1 ? 0 : Mth.sin(u * Mth.PI);
    }

    /**
     * Only the bear arm (on the right: an Identity's mirrored), in place of both hands: held up, heavy; it rakes across for the dashes and cuts (swept in to
     * the middle), thrusts for the punches and the volley, rises and comes down for Primary Colors and the counter, swells giant
     * and red as the threads bite, and is held up high in the stance.
     */
    @SubscribeEvent
    public static void onHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!holding(mc) || mc.player.isInvisible()) return;
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        Kit k = KIT.get(mc.player.getId());
        float age = mc.player.tickCount + e.getPartialTick();
        float t = k == null ? 99 : age - k.start;
        byte s = k == null ? 0 : k.skill;
        float sweep = 0, thrust = 0, lift = 0, guard = 0.15f + Mth.sin(age * 0.07f) * 0.01f;
        switch (s) {
            case RingKit.S_OVERPAINT -> {
                sweep = bump(t, (15 - RingKit.OV_FROM) / RingKit.SP_OV - 1, 6) + bump(t, (36 - RingKit.OV_FROM) / RingKit.SP_OV - 1, 6);
                thrust = sweep * 0.4f;
            }
            case RingKit.S_PRIMARY -> {
                float rise = (21 - RingKit.PR_FROM) / RingKit.SP_PR, down = (34 - RingKit.PR_FROM) / RingKit.SP_PR;
                lift = bump(t, rise - 2, 10) - bump(t, down - 1, 8) * 0.8f;
                sweep = bump(t, rise - 2, 6) * 0.6f;
            }
            case RingKit.S_BRUTAL -> {
                float kk = t * RingKit.SP_BRUTAL;
                thrust = -win(kk, RingKit.BR_GIANT, RingKit.BR_PUNCH - 1) * 0.5f + bump(kk, RingKit.BR_PUNCH - 2, 8)
                        + win(kk, RingKit.BR_DASH - 1, RingKit.BR_DASH + 6);
                sweep = bump(kk, RingKit.BR_SPIN - 3, 7) + bump(kk, RingKit.BR_LAST - 2, 7);
            }
            case RingKit.S_BURST -> {
                float kk = key(k, age);
                for (int st : RingBurst.CROSS) thrust += bump(kk, st - 1, 10);
                thrust += bump(kk, RingBurst.PUNCH - 2, 8) + bump(kk, RingBurst.FINAL - 1, 10);
                lift = win(kk, 4, 26) * 0.4f;
            }
            case RingKit.S_GUARD -> guard = 0.45f;
            case RingKit.S_TRIM -> {
                float kk = t * RingKit.SP_TRIM;
                lift = bump(kk, 3, 6) - bump(kk, RingKit.TR_HIT1 - 1, 5) * 0.8f;
                sweep = bump(kk, RingKit.TR_HIT2 - 3, 6);
            }
            case RingKit.S_CRITIQUE -> {
                float kk = RingKit.CR_FROM + t * RingKit.SP_CR;
                thrust = bump(kk, 11, 8);
                guard = 0.15f - win(kk, 20, 70) * 0.25f;
            }
            default -> {}
        }
        float g = 1 + 0.35f * giant(mc.player, age);
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        arm(mc, pose, e.getMultiBufferSource(), e.getPackedLight(), e.getEquipProgress(), Mth.clamp(sweep, 0, 1), thrust, lift, guard, g, age);
        pose.popPose();
    }

    /** Vanilla's bare left arm in first person (ItemInHandRenderer.renderPlayerArm), raised and turned in, with Rufo's arm on it. */
    static void arm(Minecraft mc, PoseStack pose, MultiBufferSource buffers, int light, float equip, float sweep, float thrust, float lift,
                    float guard, float giant, float age) {
        float f = 1;
        // (further off than vanilla's hand: the bear arm's half again as long, so its paw sits where a hand would)
        pose.translate(f * (0.6f - guard * 0.3f - sweep * 0.1f), -0.7f + guard + lift * 0.3f - equip * 0.6f, -1.05f - thrust * 0.3f);
        // the swipe turns about the shoulder (where the arm below comes from), so the paw rakes across the view and the arm's root
        // stays put: worked out by running the arm's own transforms below on the shoulder point
        if (sweep > 0) {
            org.joml.Matrix4f in = new org.joml.Matrix4f().rotateY(Mth.DEG_TO_RAD * f * 45).rotateX(Mth.DEG_TO_RAD * (lift * 35 - thrust * 10))
                    .translate(f * -1, 3.6f, 3.5f).rotateZ(Mth.DEG_TO_RAD * f * 120).rotateX(Mth.DEG_TO_RAD * 200).rotateY(Mth.DEG_TO_RAD * f * -135)
                    .translate(f * 5.6f, 0, 0);
            org.joml.Vector3f sh = in.transformPosition(new org.joml.Vector3f(f * -6 / 16f, 0, 0));
            pose.translate(sh.x, sh.y, sh.z);
            pose.mulPose(Axis.YP.rotationDegrees(f * 70 * sweep));
            pose.mulPose(Axis.XP.rotationDegrees(-15 * sweep));
            pose.translate(-sh.x, -sh.y, -sh.z);
        }
        pose.mulPose(Axis.YP.rotationDegrees(f * 45));
        pose.mulPose(Axis.XP.rotationDegrees(lift * 35 - thrust * 10));
        pose.translate(f * -1, 3.6, 3.5);
        pose.mulPose(Axis.ZP.rotationDegrees(f * 120));
        pose.mulPose(Axis.XP.rotationDegrees(200));
        pose.mulPose(Axis.YP.rotationDegrees(f * -135));
        pose.translate(f * 5.6, 0, 0);
        if (giant != 1) pose.scale(giant, giant, giant);
        PlayerRenderer r = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(mc.player);
        MiddleKitClient.firstPerson = true;
        try {
            r.renderRightHand(pose, buffers, light, mc.player);
            if (fpParts == null) fpParts = new PartsModel("rufo", mc.getEntityModels().bakeLayer(RingRenderers.RUFO_PARTS));
            if (fpSuit == null) fpSuit = new PlayerModel<>(mc.getEntityModels().bakeLayer(SUIT_WIDE), false);
            mirrorModel(fpSuit, r.getModel());
            pose.scale(-1, 1, 1);
            float red = red(mc.player, age);
            int gb = (int) (255 - 175 * red), tint = red <= 0 ? -1 : 0xFF000000 | 0xFF0000 | gb << 8 | gb;
            int lit = red <= 0 ? light : Math.max(light, LightTexture.pack((int) (15 * red), 15));
            fpParts.render(fpSuit, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GearLayer.TEX)), lit, OverlayTexture.NO_OVERLAY, tint,
                    (n, on) -> on.equals("left_arm"));
        } finally {
            MiddleKitClient.firstPerson = false;
        }
    }

    // ------------------------------------------------------------------ the controls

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
            readyPrimary = readyBrutal = readyBurst = readyGuard = 0;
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

    /** The moves and their cooldowns, right of the hotbar. */
    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !wearing(mc.player) || com.slop.projectminecraft.client.CinematicCamera.locksInput()) return;
        Kit k = KIT.get(mc.player.getId());
        int tier = k == null ? 1 : k.tier;
        int w = g.guiWidth(), h = g.guiHeight();
        String[][] moves = {{"LMB", "Paint"}, {"RMB", "Colors"}, {"Sh+R", "Brutal"},
                {GloveClient.WHEEL_KEY.getTranslatedKeyMessage().getString(), "Trim"}};
        long[] ready = {0, readyPrimary, readyBrutal, readyGuard};
        boolean burstUp = tier >= 3 && readyBurst <= clientTicks;
        int sx = w / 2 + 96, sy = h - 22;
        for (int i = 0; i < moves.length; i++) {
            int bx = sx + i * 30;
            boolean red = burstUp && i == 2;
            g.fill(bx, sy, bx + 28, sy + 20, red ? 0xC0501016 : 0xC0141016);
            long left = ready[i] - clientTicks;
            if (left > 0) g.fill(bx, sy, bx + 28, sy + 20, 0x90000000);
            g.drawCenteredString(mc.font, moves[i][0], bx + 14, sy + 2, 0xFFF0ECE4);
            String low = left > 0 ? String.valueOf((left + 19) / 20) : moves[i][1];
            g.pose().pushPose();
            g.pose().translate(bx + 14, sy + 12, 0);
            g.pose().scale(0.7f, 0.7f, 1);
            g.drawCenteredString(mc.font, low, 0, 0, left > 0 ? 0xFFE06060 : red ? 0xFFFF5060 : 0xFFE8C070);
            g.pose().popPose();
        }
    }
}
