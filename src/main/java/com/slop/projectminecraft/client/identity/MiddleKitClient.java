package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.arsenal.GloveClient;
import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.MiddleKit;
import com.slop.projectminecraft.middle.Ricardo;
import com.slop.projectminecraft.network.MiddleKitPayload;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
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
 * The Middle Big Brother's kit on the client. The swing is never a plain hit: Kicking's next beat is asked for; right-click
 * (sneak too) through the knuckles; B is Payback. Each player wearing it plays Ricardo's own keyframes (RicardoAnim) for the move
 * they're in, at the player's timing, blended in and out: limbs through the model hook (HumanoidModelMixin), the whole body's
 * turns, flips, hops and lunges round the player's render. First person: both fists in a boxer's guard, punching on the beats.
 * And the HUD: Vengeance Tattoo, Book stacks, the moves and their cooldowns.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class MiddleKitClient {
    private MiddleKitClient() {}

    static final class Kit {
        byte skill;
        int tattoo, book, tier = 1;
        /** The player's tickCount when the move began; the pose they were in then; the pose last drawn. */
        int start;
        @Nullable float[] blendFrom, shown;
    }

    static final Map<Integer, Kit> KIT = new HashMap<>();
    static long clientTicks, readyBack, readyCoupons, readyExterm, readyGuard, lastSwing = -99;
    static boolean bWasDown;
    /** (Drawing the first-person arms: no pose put on the model then.) */
    static boolean firstPerson;
    static final ArrayDeque<Boolean> PUSHED = new ArrayDeque<>();
    static final float LEG = 0.7f, MID = 0.95f;

    /** A move's keys: {anim, first key tick, speed}. */
    static float[] anim(byte skill) {
        return switch (skill) {
            case MiddleKit.S_JAB1 -> new float[]{RicardoAnim.P_JAB1, 0, 1};
            case MiddleKit.S_JAB2 -> new float[]{RicardoAnim.P_JAB2, 0, 1};
            case MiddleKit.S_KICK -> new float[]{RicardoAnim.P_KICK, 0, 1};
            case MiddleKit.S_COUNTER -> new float[]{Ricardo.COUNTER, 0, 1};
            case MiddleKit.S_BACK -> new float[]{RicardoAnim.P_BACK, 0, 1};
            case MiddleKit.S_COUPONS -> new float[]{RicardoAnim.P_COUPONS, 0, 1};
            case MiddleKit.S_EXTERM -> new float[]{RicardoAnim.P_EXTERM, 0, 1};
            case MiddleKit.S_DIVE -> new float[]{Ricardo.COMET, 0, 1};
            case MiddleKit.S_LAND -> new float[]{Ricardo.SLAM, 0, 1};
            case MiddleKit.S_GUARD -> new float[]{Ricardo.GUARD, 0, 1};
            case MiddleKit.S_MINI -> new float[]{RicardoAnim.P_COUPONS, 16, 1};
            default -> null;
        };
    }

    /** A new world (respawn, another dimension): everyone's moves and the old tick counts go. */
    static void checkWorld(Minecraft mc) {
        if (mc.level == lastLevel && mc.player == lastPlayer) return;
        lastLevel = mc.level;
        lastPlayer = mc.player;
        KIT.clear();
        PUSHED.clear();
    }

    @Nullable static Object lastLevel, lastPlayer;
    /** Models that carry a move's torso and head offsets (vanilla never resets those): put back before anyone else is drawn. */
    static final java.util.Set<PlayerModel<?>> DIRTY = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public static void receive(MiddleKitPayload p) {
        Minecraft mc = Minecraft.getInstance();
        checkWorld(mc);
        Kit k = KIT.computeIfAbsent(p.entity(), e -> new Kit());
        Entity who = mc.level == null ? null : mc.level.getEntity(p.entity());
        if (p.skill() != k.skill) {
            k.start = who == null ? 0 : who.tickCount;
            k.blendFrom = k.shown == null ? null : k.shown.clone();
        }
        k.skill = p.skill();
        k.tattoo = p.tattoo();
        k.book = p.book();
        k.tier = p.tier();
        if (mc.player != null && p.entity() == mc.player.getId()) {
            readyBack = clientTicks + p.cdBack();
            readyCoupons = clientTicks + p.cdCoupons();
            readyExterm = clientTicks + p.cdExterm();
            readyGuard = clientTicks + p.cdGuard();
        }
    }

    public static int tattoo(int entity) {
        Kit k = KIT.get(entity);
        return k == null ? 0 : k.tattoo;
    }

    static boolean wearing(Entity e) {
        return IdentityClient.shown(e) == Identity.MIDDLE;
    }

    /** Whether they're posed now (in a move, or still blending out of one). */
    static boolean posed(Kit k, Entity e, float age) {
        return k.skill != MiddleKit.S_NONE || (k.blendFrom != null && age >= k.start && age - k.start < RicardoAnim.BLEND);
    }

    /** Their pose now ({@code own}: their own walking pose, for blending out to). */
    static float[] pose(Kit k, float age, @Nullable float[] own) {
        float[] a = anim(k.skill);
        float real = age - k.start;
        if (a == null) return RicardoAnim.poseAt(-1, 0, real, k.blendFrom, own);
        return RicardoAnim.poseAt((int) a[0], a[1] + real * a[2], real, k.blendFrom, own);
    }

    /** (HumanoidModelMixin, after vanilla's own animation.) */
    public static void pose(HumanoidModel<?> model, LivingEntity e, float age) {
        if (!(model instanceof PlayerModel<?> m)) return;
        if (DIRTY.remove(m)) {
            m.body.x = m.body.z = m.head.x = m.head.z = m.head.zRot = 0;
            m.hat.copyFrom(m.head);
            m.jacket.copyFrom(m.body);
        }
        if (firstPerson || !(e instanceof AbstractClientPlayer p) || IdentityClient.preview >= 0) return;
        Kit k = KIT.get(p.getId());
        if (k == null || !wearing(p)) return;
        if (!posed(k, p, age)) {
            k.shown = RicardoAnim.own(m);       // where the next move blends in from
            return;
        }
        float[] v = RicardoAnim.foldKnees(m, pose(k, age, RicardoAnim.own(m)));
        k.shown = v;
        RicardoAnim.apply(m, v);
        DIRTY.add(m);
    }

    /** Rooted for a move (HAIR COUPONS, EXTERMINATION's start): no Slowness zoom. */
    @SubscribeEvent
    public static void onFov(net.neoforged.neoforge.client.event.ComputeFovModifierEvent e) {
        Kit k = KIT.get(e.getPlayer().getId());
        if (k != null && (k.skill == MiddleKit.S_COUPONS || k.skill == MiddleKit.S_EXTERM || k.skill == MiddleKit.S_MINI)) e.setNewFovModifier(1.0f);
    }

    /** How hard the coat flies out (spinning, flipping, hopping). */
    public static float flare(Entity e, float age) {
        Kit k = KIT.get(e.getId());
        if (k == null || !posed(k, e, age)) return 0;
        float[] a = pose(k, age, null), b = pose(k, age - 1, null);
        float spin = Math.abs(a[RicardoAnim.YAW] - b[RicardoAnim.YAW]) + Math.abs(a[RicardoAnim.PITCH] - b[RicardoAnim.PITCH]);
        return Math.min(1.0f, spin / 45f + Math.max(0, a[RicardoAnim.RY]) * 1.2f);
    }

    // ------------------------------------------------------------------ the whole body (third person)

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)    // (after anyone who'd cancel it: a push needs its Post)
    public static void onPlayerPre(RenderPlayerEvent.Pre e) {
        boolean push = false;
        if (e.getEntity() instanceof AbstractClientPlayer p && wearing(p) && IdentityClient.preview < 0) {
            Kit k = KIT.get(p.getId());
            float age = p.tickCount + e.getPartialTick();
            if (k != null && posed(k, p, age)) {
                float[] v = pose(k, age, null);
                float yaw = Mth.rotLerp(e.getPartialTick(), p.yBodyRotO, p.yBodyRot);
                PoseStack pose = e.getPoseStack();
                pose.pushPose();
                push = true;
                // as Ricardo's renderer: turned by the move's yaw, lifted / dropped / carried forward, flipped round the middle;
                // the player's own facing taken back out (the renderer puts it on again)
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

    // ------------------------------------------------------------------ first person: both fists

    static boolean wearingFists(Minecraft mc) {
        return mc.player != null && wearing(mc.player) && Identity.bound(mc.player.getMainHandItem());
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!wearingFists(mc) || mc.player.isInvisible()) return;
        e.setCanceled(true);
        HumanoidArm main = mc.player.getMainArm();
        HumanoidArm side = e.getHand() == InteractionHand.MAIN_HAND ? main : main.getOpposite();
        Kit k = KIT.get(mc.player.getId());
        float t = k == null ? 99 : mc.player.tickCount + e.getPartialTick() - k.start;
        byte s = k == null ? 0 : k.skill;
        boolean right = side == HumanoidArm.RIGHT;
        float swing = 0, guard = 0.18f, drop = 0;
        switch (s) {
            case MiddleKit.S_JAB1 -> swing = right ? punch(t, 0, MiddleKit.JAB_T) : 0;
            case MiddleKit.S_JAB2 -> swing = right ? 0 : punch(t, 0, MiddleKit.JAB_T);
            case MiddleKit.S_KICK, MiddleKit.S_COUNTER -> drop = bump(t, 1, 10) * 0.35f;
            case MiddleKit.S_BACK -> {
                swing = right ? punch(t, 3, 6) : punch(t, 7, 6);
                if (t > 12) drop = bump(t, 12, 20) * 0.5f;
            }
            case MiddleKit.S_COUPONS -> {
                drop = t < 20 ? Math.min(1, t / 6) * 0.25f : 0;
                if (right) swing = punch(t, 21, 8);
            }
            case MiddleKit.S_MINI -> swing = right ? punch(t, 5, 8) : 0;
            case MiddleKit.S_GUARD -> guard = 0.42f;
            case MiddleKit.S_EXTERM, MiddleKit.S_DIVE, MiddleKit.S_LAND -> drop = 0.3f;
            default -> {}
        }
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        arm(mc, pose, e.getMultiBufferSource(), e.getPackedLight(), drop, swing, guard, side);
        pose.popPose();
    }

    /** A punch's swing curve: out and back over {@code len} ticks from {@code at}. */
    static float punch(float t, float at, float len) {
        float u = (t - at) / len;
        return u <= 0 || u >= 1 ? 0 : u;
    }

    static float bump(float t, float at, float end) {
        float u = (t - at) / (end - at);
        return u <= 0 || u >= 1 ? 0 : Mth.sin(u * Mth.PI);
    }

    /** Vanilla's bare arm in first person (ItemInHandRenderer.renderPlayerArm), raised and turned in as a fist. */
    static void arm(Minecraft mc, PoseStack pose, MultiBufferSource buffers, int light, float equip, float swing, float guard, HumanoidArm side) {
        boolean right = side != HumanoidArm.LEFT;
        float f = right ? 1 : -1, s1 = Mth.sqrt(swing);
        float x = -0.3f * Mth.sin(s1 * Mth.PI), y = 0.4f * Mth.sin(s1 * Mth.PI * 2), z = -0.4f * Mth.sin(swing * Mth.PI);
        pose.translate(f * (x + 0.64f - guard * 0.35f), y - 0.6f + guard - equip * 0.6f, z - 0.72f);
        pose.mulPose(Axis.YP.rotationDegrees(f * 45));
        float s2 = Mth.sin(swing * swing * Mth.PI), s3 = Mth.sin(s1 * Mth.PI);
        pose.mulPose(Axis.YP.rotationDegrees(f * s3 * 70));
        pose.mulPose(Axis.ZP.rotationDegrees(f * s2 * -20));
        pose.translate(f * -1, 3.6, 3.5);
        pose.mulPose(Axis.ZP.rotationDegrees(f * 120));
        pose.mulPose(Axis.XP.rotationDegrees(200));
        pose.mulPose(Axis.YP.rotationDegrees(f * -135));
        pose.translate(f * 5.6, 0, 0);
        PlayerRenderer r = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(mc.player);
        firstPerson = true;
        try {
            if (right) r.renderRightHand(pose, buffers, light, mc.player);
            else r.renderLeftHand(pose, buffers, light, mc.player);
        } finally {
            firstPerson = false;
        }
    }

    // ------------------------------------------------------------------ the controls

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (!wearingFists(mc)) return;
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
            readyBack = readyCoupons = readyExterm = readyGuard = 0;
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

    /** Vengeance Tattoo (30 marks, the 15th the shades') and Book stacks over the hotbar; the moves beside it. */
    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !wearing(mc.player)) return;
        Kit k = KIT.get(mc.player.getId());
        int tattoo = k == null ? 0 : k.tattoo, book = k == null ? 0 : k.book, tier = k == null ? 1 : k.tier;
        int w = g.guiWidth(), h = g.guiHeight();
        int x0 = w / 2 - 91, y = h - 49 - (mc.player.isCreative() ? 0 : 10);
        bar(g, mc, Component.translatable("gui.projectminecraft.kit.tattoo"), x0, y - 18, tattoo, MiddleKit.EXTERM_AT, 0xFFC050F0, 0xFFE89CFF);
        bar(g, mc, Component.translatable("gui.projectminecraft.kit.book"), x0, y - 9, book, MiddleKit.WIDE_AT, 0xFFD8A040, 0xFFFFE08A);
        boolean exterm = tier >= 3 && tattoo >= MiddleKit.EXTERM_AT;
        String[][] moves = {{"LMB", "Kick"}, {"RMB", "Back"}, {"Sh+R", tier < 3 ? "Uptie III" : exterm ? "EXTERM" : "Coupons"}, {GloveClient.WHEEL_KEY.getTranslatedKeyMessage().getString(), "Payback"}};
        long[] ready = {0, readyBack, exterm ? readyExterm : readyCoupons, readyGuard};
        int sx = w / 2 + 96, sy = h - 22;
        for (int i = 0; i < moves.length; i++) {
            int bx = sx + i * 30;
            g.fill(bx, sy, bx + 28, sy + 20, exterm && i == 2 ? 0xC0401850 : 0xC0181418);
            long left = ready[i] - clientTicks;
            if (left > 0) g.fill(bx, sy, bx + 28, sy + 20, 0x90000000);
            g.drawCenteredString(mc.font, moves[i][0], bx + 14, sy + 2, 0xFFF0D8F0);
            String low = left > 0 ? String.valueOf((left + 19) / 20) : moves[i][1];
            g.pose().pushPose();
            g.pose().translate(bx + 14, sy + 12, 0);
            g.pose().scale(0.7f, 0.7f, 1);
            g.drawCenteredString(mc.font, low, 0, 0, left > 0 ? 0xFFE06060 : exterm && i == 2 ? 0xFFFF80FF : 0xFFE0A8F0);
            g.pose().popPose();
        }
    }

    /** A label, then 30 thin marks; from {@code mark} on they're brighter. */
    static void bar(GuiGraphics g, Minecraft mc, Component label, int x, int y, int n, int mark, int col, int hi) {
        g.drawString(mc.font, label, x, y, col, true);
        int bx = x + 40;
        g.fill(bx - 1, y, bx + MiddleKit.MAX * 4 + 1, y + 8, 0xC0100810);
        for (int i = 0; i < MiddleKit.MAX; i++) {
            int cx = bx + i * 4;
            if (i < n) g.fill(cx, y + 1, cx + 3, y + 7, i >= mark ? hi : col);
            else if (i == mark) g.fill(cx, y + 1, cx + 1, y + 7, 0x80FFFFFF);
        }
        g.drawString(mc.font, String.valueOf(n), bx + MiddleKit.MAX * 4 + 4, y, n >= mark ? hi : 0xFFB0A0B0, true);
    }
}
