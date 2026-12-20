package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.arsenal.GloveClient;
import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.client.thumb.LeiHengAnim;
import com.slop.projectminecraft.client.thumb.ThumbHud;
import com.slop.projectminecraft.client.thumb.ThumbRenderers;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.ThumbKit;
import com.slop.projectminecraft.network.ThumbKitPayload;
import com.slop.projectminecraft.thumb.LeiHeng;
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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Thumb East Capo IIII's kit on the client. The swing is never a plain hit: the next Double / Triple Slash is asked for;
 * right-click (sneak too) through the blade; B is "I'm Burning Up.". Each player wearing it plays Lei Heng's own keyframes
 * (LeiHengAnim) for the move they're in, at the kit's speed, blended in and out; between moves the blade's held low at their
 * side, tip down, as he holds it. The dadao turns in the fist to lead with its edge (ThumbRenderers.LeiHengRenderer.blade),
 * breaks open on its hinge to reload, and the fedora's gone once it's burnt. And the HUD: the cylinder's rounds, the Savage
 * ones, the moves and their cooldowns.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class ThumbKitClient {
    private ThumbKitClient() {}

    static final class Kit {
        final int id;
        byte skill, flags;
        int rounds = ThumbKit.ROUNDS, savage, tier = 1;
        int start;
        @Nullable float[] blendFrom, shown;
        float roll, rollAge;

        Kit(int id) {
            this.id = id;
        }
    }

    static final Map<Integer, Kit> KIT = new HashMap<>();
    static long clientTicks, readyTriple, readyTangle, readyFlurry, readyGuard, lastSwing = -99;
    static boolean bWasDown;
    static final ArrayDeque<Boolean> PUSHED = new ArrayDeque<>();
    static final float LEG = 0.7f, MID = 0.95f;
    @Nullable static Object lastLevel, lastPlayer;
    /** (Shared with the Middle's: one cleanup, in MiddleKitClient.pose, which runs first, so neither wipes the other's pose.) */
    static final java.util.Set<PlayerModel<?>> DIRTY = MiddleKitClient.DIRTY;

    /** A move's keys: {anim, first key tick, speed}. */
    @Nullable
    static float[] anim(byte skill) {
        return switch (skill) {
            case ThumbKit.S_DOUBLE -> new float[]{LeiHengAnim.id(LeiHeng.DOUBLE), 0, ThumbKit.SP_DOUBLE};
            case ThumbKit.S_TRIPLE -> new float[]{LeiHengAnim.id(LeiHeng.TRIPLE), 0, ThumbKit.SP_TRIPLE};
            case ThumbKit.S_LEAP -> new float[]{LeiHengAnim.id(LeiHeng.LEAP), 0, ThumbKit.SP_LEAP};
            case ThumbKit.S_TANGLE -> new float[]{LeiHengAnim.TANGLE3, 0, ThumbKit.SP_TANGLE};
            case ThumbKit.S_FLURRY -> new float[]{LeiHengAnim.FLURRY_CINE, 0, 1};
            case ThumbKit.S_GUARD -> new float[]{LeiHengAnim.id(LeiHeng.COUNTER), 0, ThumbKit.SP_GUARD};
            case ThumbKit.S_COUNTER -> new float[]{LeiHengAnim.id(LeiHeng.COUNTER_CUT), 0, ThumbKit.SP_COUNTER};
            case ThumbKit.S_RELOAD -> new float[]{LeiHengAnim.id(LeiHeng.RELOAD), 0, ThumbKit.SP_RELOAD};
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

    public static void receive(ThumbKitPayload p) {
        Minecraft mc = Minecraft.getInstance();
        checkWorld(mc);
        LeiHengAnim.init();
        Kit k = KIT.computeIfAbsent(p.entity(), e -> new Kit(e));
        Entity who = mc.level == null ? null : mc.level.getEntity(p.entity());
        if (p.skill() != k.skill) {
            if (k.skill == ThumbKit.S_FLURRY) ThumbFlurryClient.ended(p.entity());
            k.start = who == null ? 0 : who.tickCount;
            k.blendFrom = k.shown == null ? null : k.shown.clone();
        }
        k.skill = p.skill();
        k.rounds = p.rounds();
        k.savage = p.savage();
        k.tier = p.tier();
        k.flags = p.flags();
        if (mc.player != null && p.entity() == mc.player.getId()) {
            readyTriple = clientTicks + p.cdTriple();
            readyTangle = clientTicks + p.cdTangle();
            readyFlurry = clientTicks + p.cdFlurry();
            readyGuard = clientTicks + p.cdGuard();
        }
    }

    public static boolean wearing(Entity e) {
        return IdentityClient.shown(e) == Identity.THUMB;
    }

    /** The fedora's burnt off (never in the Mirror's reflections). */
    public static boolean hatless(Entity e) {
        if (IdentityClient.preview >= 0) return false;
        Kit k = KIT.get(e.getId());
        return k != null && (k.flags & ThumbKit.F_HATLESS) != 0;
    }

    public static int rounds(Entity e) {
        Kit k = KIT.get(e.getId());
        return k == null ? ThumbKit.ROUNDS : k.rounds;
    }

    public static int savage(Entity e) {
        Kit k = KIT.get(e.getId());
        return k == null ? 0 : k.savage;
    }

    static boolean posed(Kit k, float age) {
        return k.skill != ThumbKit.S_NONE || (k.blendFrom != null && age >= k.start && age - k.start < RicardoAnim.BLEND);
    }

    static float[] pose(Kit k, float age, @Nullable float[] own) {
        float[] a = anim(k.skill);
        float real = age - k.start;
        if (a == null) return RicardoAnim.poseAt(-1, 0, real, k.blendFrom, own);
        if (k.skill == ThumbKit.S_FLURRY) {
            // keyed to the cutscene's script, slowed where it slows
            float key = ThumbFlurryClient.key(k.id, age - (float) Math.floor(age));
            if (key >= 0) return RicardoAnim.poseAt((int) a[0], key, real, k.blendFrom, own);
        }
        return RicardoAnim.poseAt((int) a[0], a[1] + real * a[2], real, k.blendFrom, own);
    }

    /** Between moves: their own walk, the right arm holding the blade low at their side, tip down (a slow breath in it). */
    static float[] ready(PlayerModel<?> m, float age) {
        float[] own = RicardoAnim.own(m), r = RicardoAnim.eval(LeiHengAnim.READY, 0);
        if (r == null) return own;
        float breath = Mth.sin(age * 0.08f) * 0.03f;
        own[RicardoAnim.RAX] = r[RicardoAnim.RAX] + breath + own[RicardoAnim.LLX] * 0.15f;
        own[RicardoAnim.RAY] = r[RicardoAnim.RAY];
        own[RicardoAnim.RAZ] = r[RicardoAnim.RAZ];
        own[RicardoAnim.WR] = r[RicardoAnim.WR] - breath;
        return own;
    }

    /** (HumanoidModelMixin, after vanilla's own animation.) */
    public static void pose(HumanoidModel<?> model, LivingEntity e, float age) {
        if (!(model instanceof PlayerModel<?> m)) return;
        if (MiddleKitClient.firstPerson || !(e instanceof AbstractClientPlayer p) || IdentityClient.preview >= 0 || !wearing(p)) return;
        Kit k = KIT.computeIfAbsent(p.getId(), i -> new Kit(i));
        LeiHengAnim.init();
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

    /** Their pose as last drawn (null: not holding the blade). */
    @Nullable
    public static float[] shown(Entity e) {
        Kit k = KIT.get(e.getId());
        return k == null ? null : k.shown;
    }

    /** The dadao turned in their fist: pitched as the pose says, rolled so the edge leads the cut. */
    public static void blade(ModelPart d, Entity e, float[] v, float age) {
        Kit k = KIT.get(e.getId());
        if (k == null) return;
        float[] before = posed(k, age - 1) ? pose(k, age - 1, v) : v;
        k.roll = ThumbRenderers.LeiHengRenderer.blade(d, v, before, k.roll, Mth.clamp(age - k.rollAge, 0, 2));
        k.rollAge = age;
    }

    /** Where the dadao was last drawn, in the world (the Flurry's fire reads it): its back, its tip, the six tube mouths and which way each fires. */
    public static final class Blade {
        public Vec3 base = Vec3.ZERO, tip = Vec3.ZERO;
        public final Vec3[] mouth = new Vec3[6], jet = new Vec3[6];
        public int tick = -99;
    }

    static final Map<Integer, Blade> BLADES = new HashMap<>();
    /** Each tube's chain of parts down the blade from the dadao. */
    static final String[][] TUBES = {{"dadao_blade", "dadao_tube1"}, {"dadao_blade", "dadao_blade2", "dadao_tube2"},
            {"dadao_blade", "dadao_blade2", "dadao_tube3"}, {"dadao_blade", "dadao_blade2", "dadao_blade3", "dadao_tube4"},
            {"dadao_blade", "dadao_blade2", "dadao_blade3", "dadao_blade4", "dadao_tube5"},
            {"dadao_blade", "dadao_blade2", "dadao_blade3", "dadao_blade4", "dadao_tube6"}};

    @Nullable
    public static Blade blade(int entity) {
        return BLADES.get(entity);
    }

    /** (The gear layer, as it draws the dadao in a Flurry: where it is in the world, through the very pose it's drawn with.) */
    public static void recordBlade(PoseStack pose, PlayerModel<?> m, com.slop.projectminecraft.client.wildhunt.PartsModel gear, Entity e, float partial) {
        if (!ThumbFlurryClient.active(e.getId()) || !gear.has("dadao_tip")) return;
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Blade b = BLADES.computeIfAbsent(e.getId(), i -> new Blade());
        pose.pushPose();
        m.rightArm.translateAndRotate(pose);
        gear.part("dadao").translateAndRotate(pose);
        for (int i = 0; i < TUBES.length; i++) {
            pose.pushPose();
            for (String n : TUBES[i]) gear.part(n).translateAndRotate(pose);
            b.mouth[i] = world(pose, 0, -1.3f, 0, cam);
            b.jet[i] = world(pose, 0, -2.3f, 0, cam).subtract(b.mouth[i]).normalize();
            pose.popPose();
        }
        pose.pushPose();
        gear.part("dadao_blade").translateAndRotate(pose);
        b.base = world(pose, 0, 1.2f, 0, cam);
        for (String n : new String[]{"dadao_blade2", "dadao_blade3", "dadao_blade4", "dadao_tip"}) gear.part(n).translateAndRotate(pose);
        b.tip = world(pose, 0, 1.5f, -3.2f, cam);
        pose.popPose();
        pose.popPose();
        b.tick = e.tickCount;
        ThumbFlurryClient.bladeDrawn(e.getId(), b, partial);
    }

    static Vec3 world(PoseStack pose, float x, float y, float z, Vec3 cam) {
        org.joml.Vector4f v = new org.joml.Vector4f(x / 16f, y / 16f, z / 16f, 1).mul(pose.last().pose());
        return new Vec3(v.x + cam.x, v.y + cam.y, v.z + cam.z);
    }

    /** How far the blade's broken open: in the reload, out by 8 of his keys, fed, shut by 22. */
    public static float open(Entity e, float age) {
        Kit k = KIT.get(e.getId());
        if (k == null || k.skill != ThumbKit.S_RELOAD) return 0;
        float kk = (age - k.start) * ThumbKit.SP_RELOAD;
        return RicardoAnim.smooth((kk - 5) / 3f) * (1 - RicardoAnim.smooth((kk - 20) / 2f));
    }

    /** How hard the coat flies out (dashes, spins, leaps). */
    public static float flare(Entity e, float age) {
        Kit k = KIT.get(e.getId());
        if (k == null || !posed(k, age)) return 0;
        float[] a = pose(k, age, null), b = pose(k, age - 1, null);
        float spin = Math.abs(a[RicardoAnim.YAW] - b[RicardoAnim.YAW]) + Math.abs(a[RicardoAnim.PITCH] - b[RicardoAnim.PITCH]);
        return Math.min(1.0f, spin / 45f + Math.max(0, a[RicardoAnim.RY]) * 1.2f + Math.max(0, a[RicardoAnim.RZ] - b[RicardoAnim.RZ]) * 3f
                + Math.max(0, a[RicardoAnim.LEAN]) * 0.5f);
    }

    /** Rooted for Tanglecleaver: no Slowness zoom (nor while Overheated). */
    @SubscribeEvent
    public static void onFov(net.neoforged.neoforge.client.event.ComputeFovModifierEvent e) {
        Kit k = KIT.get(e.getPlayer().getId());
        if (k == null || !wearing(e.getPlayer())) return;
        float t = e.getPlayer().tickCount - k.start;
        float tk = t * ThumbKit.SP_TANGLE;
        if (k.skill == ThumbKit.S_TANGLE && tk >= ThumbKit.TG_LEAP && tk < ThumbKit.TG_HIT3)
            e.setNewFovModifier(1.25f);                                                         // (up over them)
        else if (k.skill == ThumbKit.S_TANGLE && tk >= ThumbKit.TG_HIT3 && tk < ThumbKit.TG_HIT3 + 4)
            e.setNewFovModifier(0.88f);                                                         // (the slam's punch in)
        else if (k.skill != ThumbKit.S_NONE && flying(k, t)) e.setNewFovModifier(1.18f);       // (the kick of the launch)
        else if (k.skill == ThumbKit.S_TANGLE || (k.flags & ThumbKit.F_HOT) != 0) e.setNewFovModifier(1.0f);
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
                pose.translate(0, v[RicardoAnim.RY] - RicardoAnim.drop(v, LEG), -v[RicardoAnim.RZ]);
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

    // ------------------------------------------------------------------ first person: the dadao itself, in 3D

    /** The cut's swing at a beat (Lei Heng's key {@code key}, at the move's speed): -1 wound up, through 0, to +1 followed through. */
    static float cut(float t, int key, float speed) {
        float b = key / speed, u = (t - (b - 3)) / 6f;
        if (u <= 0 || u >= 1.6f) return 0;
        if (u >= 1) return 1 - (u - 1) / 0.6f;                 // (back to rest)
        return Mth.lerp(RicardoAnim.smooth(u), -1, 1);
    }

    /**
     * The blade in your hand as you see it: the gear's own dadao, at your right side tipped up and forward, cutting on each
     * move's beats (wound up, swept across), raised overhead for Tanglecleaver, held up and out in the guard, turned down and broken
     * open to reload. Vanilla's own swing never plays (the kit cancels it).
     */
    public static boolean firstPerson(PoseStack pose, net.minecraft.client.player.LocalPlayer p, net.minecraft.world.entity.HumanoidArm arm, float partial, float equip) {
        int side = arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * 0.56f, -0.52f - equip * 0.6f, -0.72f);
        Kit k = KIT.get(p.getId());
        if (k == null || k.skill == ThumbKit.S_NONE) return true;
        float t = p.tickCount + partial - k.start;
        float sweep = 0, lift = 0, drop = 0, thrust = 0;
        // the crouch (the blade stood up before your eyes) and the flight off the Blast (pulled back and down), on the moves' keys
        float[] cf = launch(k.skill, t);
        float upright = cf[0], fly = cf[1];
        switch (k.skill) {
            case ThumbKit.S_DOUBLE -> {
                for (int h : ThumbKit.DOUBLE_HITS) sweep += cut(t, h, ThumbKit.SP_DOUBLE);
            }
            case ThumbKit.S_TRIPLE -> {
                for (int h : ThumbKit.TRIPLE_HITS) sweep += cut(t, h, ThumbKit.SP_TRIPLE);
            }
            case ThumbKit.S_LEAP -> thrust = Mth.sin(Math.min(1, t / 8f) * Mth.PI) * 0.6f;
            case ThumbKit.S_COUNTER -> sweep = cut(t, ThumbKit.CT_HIT, ThumbKit.SP_COUNTER);
            case ThumbKit.S_GUARD -> lift = Math.min(1, t / 4f) * 0.6f;
            case ThumbKit.S_TANGLE -> {
                // three coins: cut through, cut back the other way (aimed up over the shoulder first), raised high and slammed down
                float kk = t * ThumbKit.SP_TANGLE;
                sweep = 1.2f * (cut(t, ThumbKit.TG_HIT, ThumbKit.SP_TANGLE) - cut(t, ThumbKit.TG_HIT2, ThumbKit.SP_TANGLE));
                lift = win(kk, ThumbKit.TG_TURN + 1, ThumbKit.TG_GO2, 1.5f) * 0.5f + win(kk, ThumbKit.TG_LEAP - 1, ThumbKit.TG_SLAM, 1);
                if (kk >= ThumbKit.TG_SLAM) drop = Mth.clamp((kk - ThumbKit.TG_SLAM) / 2f, 0, 1) * Mth.clamp((ThumbKit.TANGLE_K - kk) / 8f, 0, 1);
            }
            case ThumbKit.S_RELOAD -> drop = -open(p, p.tickCount + partial);
            default -> {}
        }
        sweep = Mth.clamp(sweep, -1, 1);
        // stood up before your face: in to the middle and up, tip to the sky; flying: down and back, the tip trailing
        pose.translate(-side * 0.3f * upright, 0.1f * upright - 0.22f * fly, 0.15f * fly);
        pose.mulPose(Axis.XP.rotationDegrees(70 * upright - 75 * fly));
        pose.mulPose(Axis.ZP.rotationDegrees(-side * 12 * upright));
        pose.translate(-side * sweep * 0.35f, 0.12f * lift - 0.1f * Math.abs(sweep) - 0.15f * Math.max(0, drop), -thrust * 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(side * sweep * 55));
        pose.mulPose(Axis.ZP.rotationDegrees(side * sweep * 35 + side * lift * 25));
        pose.mulPose(Axis.XP.rotationDegrees(lift * 70 - drop * 60));
        return true;
    }

    /** 1 inside [a, b] of the move's keys, easing in and out over {@code e}. */
    static float win(float kk, float a, float b, float e) {
        return Mth.clamp((kk - a) / e, 0, 1) * Mth.clamp((b - kk) / e, 0, 1);
    }

    /**
     * The crouch-launch's two parts at {@code t} ticks into a move (as LeiHengAnim keys them): {upright, fly}. Double: the blade
     * lifted and fired, then the flight through on the last cut; Triple: crouched before the first and the last; Tanglecleaver: the
     * long crouch, the flight at them; the Flurry: every dash.
     */
    static float[] launch(int skill, float t) {
        return switch (skill) {
            case ThumbKit.S_DOUBLE -> {
                float kk = t * ThumbKit.SP_DOUBLE;
                yield new float[]{win(kk, 1.5f, 7, 1.5f) * 0.7f, win(kk, 18, 20.5f, 1)};
            }
            case ThumbKit.S_TRIPLE -> {
                float kk = t * ThumbKit.SP_TRIPLE;
                yield new float[]{win(kk, 0.5f, 3.8f, 1) + win(kk, 19.5f, 23, 1), win(kk, 3.8f, 5.8f, 0.8f) + win(kk, 23, 25, 0.8f)};
            }
            case ThumbKit.S_TANGLE -> {
                float kk = t * ThumbKit.SP_TANGLE;
                yield new float[]{win(kk, 2, ThumbKit.TG_GO, 2) + win(kk, ThumbKit.TG_TURN2 + 1, ThumbKit.TG_LEAP, 1),
                        win(kk, ThumbKit.TG_GO, ThumbKit.TG_HIT + 2, 1) + win(kk, ThumbKit.TG_GO2, ThumbKit.TG_HIT2 + 2, 0.8f)};
            }
            default -> new float[2];
        };
    }

    /** Flying off a Blast: is any launch's flight on right now (the FOV kick). */
    static boolean flying(Kit k, float t) {
        return launch(k.skill, t)[1] > 0.5f;
    }

    /** The Tiantui Star's Blade as an item: the gear's dadao in 3D (in hand in first person; the gear draws it in third). */
    public static final class BladeItem extends net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer {
        @Nullable private ModelPart dadao;

        public BladeItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.ItemDisplayContext ctx, PoseStack pose,
                                 net.minecraft.client.renderer.MultiBufferSource buffers, int light, int overlay) {
            if (ctx == net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                return;                                                           // (the gear layer has it in the fist)
            if (dadao == null) dadao = Minecraft.getInstance().getEntityModels().bakeLayer(ThumbRenderers.GEAR).getChild("dadao");
            Minecraft mc = Minecraft.getInstance();
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            // model space has y down: flipped upright, the edge underneath; tipped up ahead, a touch in toward the middle
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            boolean left = ctx == net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
            pose.mulPose(Axis.XP.rotationDegrees(-22));
            pose.mulPose(Axis.YP.rotationDegrees(left ? -8 : 8));
            pose.scale(0.95f, 0.95f, 0.95f);
            dadao.resetPose();
            dadao.xRot = dadao.yRot = dadao.zRot = 0;
            dadao.x = dadao.y = dadao.z = 0;
            // the blade broken open on its hinge while reloading
            ModelPart b = dadao.getChild("dadao_blade");
            b.resetPose();
            if (mc.player != null && wearing(mc.player)) b.xRot += open(mc.player, mc.player.tickCount + mc.getTimer().getGameTimeDeltaPartialTick(true)) * 0.7f;
            dadao.render(pose, buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(ThumbRenderers.GEAR_TEX)), light, overlay);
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
            readyTriple = readyTangle = readyFlurry = readyGuard = 0;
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

    /** The cylinder over the hotbar (its rounds, then the Savage ones); the moves beside it. */
    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !wearing(mc.player) || com.slop.projectminecraft.client.CinematicCamera.locksInput()) return;
        Kit k = KIT.get(mc.player.getId());
        int rounds = k == null ? ThumbKit.ROUNDS : k.rounds, savage = k == null ? 0 : k.savage, tier = k == null ? 1 : k.tier;
        boolean hot = k != null && (k.flags & ThumbKit.F_HOT) != 0, reloading = k != null && k.skill == ThumbKit.S_RELOAD;
        int w = g.guiWidth(), h = g.guiHeight();
        int x0 = w / 2 - 91, y = h - 49 - (mc.player.isCreative() ? 0 : 10);
        float age = mc.player.tickCount + dt.getGameTimeDeltaPartialTick(true);
        // the cylinder left of the hotbar (a row up while his own fight's counter is there)
        int cw = 18 + 12 * 4 + (savage > 0 ? 3 + savage * 4 : 0);
        int cx = w / 2 - 91 - 8 - cw, cy = h - 20 - (ThumbHud.shown() ? 22 : 0);
        if (!mc.player.getOffhandItem().isEmpty() && mc.options.mainHand().get() == net.minecraft.world.entity.HumanoidArm.RIGHT) cx -= 29;
        ThumbHud.cylinder(g, cx, cy, rounds, savage, age, reloading);
        if (reloading) g.drawString(mc.font, net.minecraft.network.chat.Component.translatable("gui.projectminecraft.kit.reloading"), cx, cy - 10, 0xFFFFB040, true);
        boolean flurry = tier >= 3 && savage > 0;
        String[][] moves = {{"LMB", "Double"}, {"RMB", "Triple"}, {"Sh+R", tier < 3 ? "Uptie III" : hot ? "Hot" : flurry ? "FLURRY" : "Tangle"},
                {GloveClient.WHEEL_KEY.getTranslatedKeyMessage().getString(), "Guard"}};
        long[] ready = {0, readyTriple, flurry ? readyFlurry : readyTangle, readyGuard};
        int sx = w / 2 + 96, sy = h - 22;
        for (int i = 0; i < moves.length; i++) {
            int bx = sx + i * 30;
            boolean red = flurry && i == 2;
            g.fill(bx, sy, bx + 28, sy + 20, red ? 0xC0501810 : 0xC0181010);
            long left = ready[i] - clientTicks;
            if (left > 0 || hot && i == 2) g.fill(bx, sy, bx + 28, sy + 20, 0x90000000);
            g.drawCenteredString(mc.font, moves[i][0], bx + 14, sy + 2, 0xFFF0E0C8);
            String low = left > 0 ? String.valueOf((left + 19) / 20) : moves[i][1];
            g.pose().pushPose();
            g.pose().translate(bx + 14, sy + 12, 0);
            g.pose().scale(0.7f, 0.7f, 1);
            g.drawCenteredString(mc.font, low, 0, 0, left > 0 ? 0xFFE06060 : red ? 0xFFFF7050 : 0xFFE8C070);
            g.pose().popPose();
        }
    }
}
