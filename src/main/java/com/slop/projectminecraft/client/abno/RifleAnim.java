package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.abno.MagicBulletRifle;
import com.slop.projectminecraft.abno.RifleSling;
import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * How Magic Bullet is carried and used, on the player.
 * <ul>
 * <li>In hand, third person: held across the chest in both hands (muzzle up past the off shoulder, butt by the main hip).
 * Aiming (right-click held), it comes up to the cheek along the line of sight. Swinging (left-click), it is pulled back and
 * the butt driven forward, then returns. The rifle is drawn here in the body's space (RifleLayer) and both arms are posed to
 * hold it (the arm pose, an enum extension: META-INF/enumextensions.json), which also replaces the vanilla swing.</li>
 * <li>On the hotbar but not in hand: slung across the back, muzzle up over the off shoulder (synced: RifleBackPayload).</li>
 * <li>First person: held low to the side; raised to the centre to aim; a butt-stroke on the swing.</li>
 * </ul>
 */
public final class RifleAnim {
    private RifleAnim() {}

    /** Size of the rifle on the body (the GearModels rifle is built at 2x). */
    static final float SCALE = 0.34f;
    /** Players with the rifle on their back (from the server). */
    public static final Set<Integer> BACKS = new HashSet<>();

    public static final EnumProxy<HumanoidModel.ArmPose> POSE = new EnumProxy<>(HumanoidModel.ArmPose.class, true, new IArmPoseTransformer() {
        @Override
        public void applyTransform(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
            transform(model, entity, arm);
        }
    });

    /** Where the rifle is this frame, in the model's space (units of a pixel): the grip, the barrel's direction, the side its sights face. */
    record Hold(Vector3f grip, Vector3f dir, Vector3f up) {}

    static final Map<Integer, Hold> LAST = new HashMap<>();

    /** Magic Bullet, or Fell Bullet (his rifle: held and aimed the same way). */
    static boolean rifle(ItemStack s) {
        return s.is(ModItems.MAGIC_BULLET.get()) || fell(s);
    }

    static boolean fell(ItemStack s) {
        return s.getItem() instanceof com.slop.projectminecraft.abno.FellBulletRifle;
    }

    /**
     * The Fell Bullet's bolt and kick from its cooldown: after a shot the bolt is drawn back and driven home; reloading,
     * it's held back the whole time. {0 kick, 1 bolt, 2 reload dip}. (Only the local player's cooldowns are known.)
     */
    static float[] fellCycle(LivingEntity e, ItemStack s, float partial) {
        if (!(e instanceof net.minecraft.world.entity.player.Player p) || p != Minecraft.getInstance().player) return new float[3];
        float cd = p.getCooldowns().getCooldownPercent(s.getItem(), partial);
        if (cd <= 0) return new float[3];
        if (com.slop.projectminecraft.abno.FellBulletRifle.reloading(s)) {
            float dip = Mth.sin(Mth.PI * (1 - cd));
            return new float[]{0, Mth.clamp(dip * 1.6f, 0, 1), dip};
        }
        float t = 1 - cd; // 0 just fired .. 1 ready
        float kick = Math.max(0, 1 - t / 0.25f);
        float bolt = t < 0.25f ? 0 : Mth.sin(Mth.PI * Mth.clamp((t - 0.25f) / 0.65f, 0, 1));
        return new float[]{kick, bolt, 0};
    }

    private static ModelPart fellModel;

    // ------------------------------------------------------------------ the pose

    static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    static Vector3f lerp(Vector3f a, Vector3f b, float t) {
        return new Vector3f(a).lerp(b, t);
    }

    static Hold mix(Hold a, Hold b, float t) {
        return new Hold(lerp(a.grip, b.grip, t), lerp(a.dir, b.dir, t).normalize(), lerp(a.up, b.up, t).normalize());
    }

    static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** The head's turn applied to a vector (pitch, then yaw), as the head part does. */
    static Vector3f byHead(HumanoidModel<?> m, Vector3f v) {
        return new Quaternionf().rotationZYX(0, m.head.yRot, m.head.xRot).transform(new Vector3f(v));
    }

    /** {@code side} is 1 for a right-handed hold, -1 mirrored. */
    static Hold compute(HumanoidModel<?> m, float aim, float swing, float side) {
        Hold hold = new Hold(v(-1.6f * side, 5.6f, -4.8f), v(0.75f * side, -1, -0.25f).normalize(), v(0, -0.15f, -1));
        Hold aimed = new Hold(byHead(m, v(-2.6f * side, -1.0f, -7.0f)), byHead(m, v(0.05f * side, 0, -1)).normalize(), byHead(m, v(0, -1, 0)));
        Hold base = aim > 0 ? mix(hold, aimed, ease(aim)) : hold;
        if (swing <= 0) return base;
        // the butt-stroke: pulled back near upright, then the butt driven forward, then home
        Hold back = new Hold(v(-3.2f * side, 7.4f, -1.0f), v(0.2f * side, -1, 0.35f).normalize(), v(0, 0, -1));
        Hold strike = new Hold(v(-1.4f * side, 3.6f, -7.2f), v(-0.25f * side, -0.3f, 0.9f).normalize(), v(0, -1, 0.2f));
        if (swing < 0.25f) return mix(base, back, ease(swing / 0.25f));
        if (swing < 0.5f) return mix(back, strike, ease((swing - 0.25f) / 0.25f));
        return mix(strike, base, ease((swing - 0.5f) / 0.5f));
    }

    /** Points an arm (its hand) at a spot. */
    static void reach(ModelPart arm, Vector3f at) {
        Vector3f d = new Vector3f(at.x - arm.x, at.y - arm.y, at.z - arm.z).normalize();
        arm.xRot = (float) Math.asin(Mth.clamp(d.z, -1, 1));
        arm.yRot = 0;
        arm.zRot = (float) Mth.atan2(-d.x, d.y);
    }

    /** The arm pose: both arms on the rifle; the vanilla swing is taken over (its progress drives the butt-stroke instead). */
    static void transform(HumanoidModel<?> model, LivingEntity e, HumanoidArm arm) {
        float swing = model.attackTime;
        model.attackTime = 0;
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float aim = e.isUsingItem() && rifle(e.getUseItem()) ? MagicBulletRifle.aim(e, partial) : 0;
        Hold h = compute(model, aim, swing, side);
        LAST.put(e.getId(), h);
        ModelPart main = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, off = arm == HumanoidArm.RIGHT ? model.leftArm : model.rightArm;
        reach(main, h.grip);
        reach(off, new Vector3f(h.dir).mul(6.5f).add(h.grip));
    }

    public static HumanoidModel.ArmPose armPose(LivingEntity e, net.minecraft.world.InteractionHand hand) {
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND ? POSE.getValue() : null;
    }

    /** Turns the pose so the rifle's +y runs along {@code dir} and its sights (-z) face {@code up}. */
    static void orient(PoseStack pose, Vector3f dir, Vector3f up) {
        Vector3f y = new Vector3f(dir).normalize();
        Vector3f z = new Vector3f(up).sub(new Vector3f(y).mul(up.dot(y))).normalize().negate();
        Vector3f x = new Vector3f(y).cross(z).normalize();
        pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(x, y, z)));
    }

    // ------------------------------------------------------------------ drawing it on the body and the back

    public static final class Layer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        private ModelPart model;

        public Layer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible()) return;
            if (model == null) model = Minecraft.getInstance().getEntityModels().bakeLayer(AbnoGearClient.RIFLE_LAYER);
            int overlay = LivingEntityRenderer.getOverlayCoords(p, 0);
            pose.pushPose();
            ItemStack held = p.getMainHandItem();
            if (fell(held) && LAST.containsKey(p.getId())) {
                // his rifle: its own model and sheet, the bolt worked after each shot
                if (fellModel == null) fellModel = Minecraft.getInstance().getEntityModels().bakeLayer(FellGearModels.RIFLE);
                Hold h = LAST.get(p.getId());
                float[] cyc = fellCycle(p, held, partial);
                pose.translate(h.grip.x / 16, h.grip.y / 16, h.grip.z / 16);
                orient(pose, h.dir, h.up);
                pose.translate(0, -cyc[0] * 0.08f, 0);
                pose.mulPose(Axis.XP.rotationDegrees(-cyc[0] * 8));
                pose.scale(FellGearModels.BODY_SCALE, FellGearModels.BODY_SCALE, FellGearModels.BODY_SCALE);
                FellGearModels.bolt(fellModel, cyc[1]);
                fellModel.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(FellGearModels.RIFLE_TEX)), light, overlay);
                FellGearModels.bolt(fellModel, 0);
                pose.popPose();
                return;
            } else if (rifle(held) && LAST.containsKey(p.getId())) {
                Hold h = LAST.get(p.getId());
                pose.translate(h.grip.x / 16, h.grip.y / 16, h.grip.z / 16);
                orient(pose, h.dir, h.up);
            } else if (p == Minecraft.getInstance().player ? RifleSling.slung(p) : BACKS.contains(p.getId())) {
                // across the back: the butt by the main hip, the muzzle up over the off shoulder, the sights outward
                getParentModel().body.translateAndRotate(pose);
                float side = p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
                pose.translate(-2.6f * side / 16, 10.6f / 16, 3.5f / 16);
                orient(pose, v(0.48f * side, -0.88f, 0), v(0, 0, 1));
            } else {
                pose.popPose();
                return;
            }
            pose.scale(SCALE, SCALE, SCALE);
            model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GearModels.RIFLE)), light, overlay);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ first person

    /**
     * Replaces the vanilla first-person placing: held low at the side; aimed, brought up to the eye (aim down the sights:
     * the barrel runs straight into the middle of the screen, the sights just under the crosshair, the stock at the cheek);
     * a butt-stroke on the swing.
     */
    public static boolean firstPerson(PoseStack pose, LocalPlayer p, HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float aim = p.isUsingItem() && rifle(p.getUseItem()) ? ease(MagicBulletRifle.aim(p, partial)) : 0;
        if (fell(stack)) {
            // the kick of the shot (back toward you, muzzle up), the rifle tipped to work the bolt, lowered to reload
            float[] cyc = fellCycle(p, stack, partial);
            pose.translate(0, 0.015f * cyc[0] - 0.1f * cyc[2], 0.07f * cyc[0]);
            pose.mulPose(Axis.XP.rotationDegrees(5 * cyc[0] - 14 * cyc[2]));
            pose.mulPose(Axis.ZP.rotationDegrees(side * (8 * cyc[1] + 20 * cyc[2])));
        }
        Matrix4f hip = new Matrix4f().translation(side * 0.56f, -0.52f + equip * -0.6f, -0.72f);
        Matrix4f hand = aim <= 0 ? hip : new Matrix4f(hip).lerp(sights(p, arm, stack, equip), aim);
        pose.last().pose().mul(hand);
        pose.last().normal().mul(new Matrix3f(hand).invert().transpose());
        if (swing > 0 && aim <= 0) {
            // pulled back and turned, the butt driven forward, then home
            float wind = Mth.sin(Mth.clamp(swing / 0.3f, 0, 1) * Mth.HALF_PI);
            float hit = Mth.sin(Mth.clamp((swing - 0.15f) / 0.55f, 0, 1) * Mth.PI);
            float home = 1 - ease((swing - 0.6f) / 0.4f);
            float t = Math.min(wind, home);
            pose.translate(side * SW_X * t, SW_Y * t, -0.28f * hit);
            pose.mulPose(Axis.YP.rotationDegrees(side * SW_YAW * t));
            pose.mulPose(Axis.XP.rotationDegrees(SW_PITCH * t));
            pose.mulPose(Axis.ZP.rotationDegrees(side * SW_ROLL * t));
        }
        return true;
    }

    /** How high each rifle's sights stand over its barrel line (model pixels, at 2x): Magic Bullet's and his. */
    static final float MAGIC_SIGHT = 3.2f, FELL_SIGHT = 4.0f;
    /** Aimed: how far in front of the eye the grip sits, how big the rifle is drawn, how far under the crosshair the sights are. */
    static float ADS_Z = -0.9f, ADS_K = 0.6f, ADS_DROP = 0.045f;

    /**
     * The hand transform that aims the rifle down the sights: the item's own first-person display transform undone, then the
     * rifle laid along the line of sight (barrel straight into the screen, centred, the sights {@link #ADS_DROP} under the
     * crosshair). Worked out from the item's real transform, so it holds for both rifles and both hands.
     */
    static Matrix4f sights(LocalPlayer p, HumanoidArm arm, ItemStack stack, float equip) {
        boolean left = arm == HumanoidArm.LEFT;
        net.minecraft.world.item.ItemDisplayContext ctx = left ? net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                : net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        PoseStack tmp = new PoseStack();
        Minecraft.getInstance().getItemRenderer().getModel(stack, p.level(), p, 0).applyTransform(ctx, tmp, left);
        Matrix4f display = new Matrix4f(tmp.last().pose());
        // the item draws the rifle with its barrel along +z, sights up, at half size (the models are built at 2x)
        float sight = (fell(stack) ? FELL_SIGHT : MAGIC_SIGHT) * 0.5f / 16f * ADS_K;
        return new Matrix4f().translation(0, -sight - ADS_DROP + equip * -0.6f, ADS_Z)
                .rotateY(Mth.PI).scale(ADS_K).mul(display.invert());
    }
    /** The first-person butt-stroke at its height: pulled up and in, tipped over so the barrel goes back past the shoulder and the butt drives down and forward. */
    static final float SW_X = -0.45f, SW_Y = 0.95f, SW_YAW = 10, SW_PITCH = 120, SW_ROLL = -20;

    /**
     * The main-hand rifle of the player being drawn: the Layer above draws it (two-handed, across the chest), so the vanilla
     * held-item draw skips it. A rifle anywhere else (the offhand, a zombie's hand, an armour stand) is drawn the vanilla way.
     */
    public static ItemStack SKIP;

    @SubscribeEvent
    public static void onPlayerPre(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e) {
        ItemStack m = e.getEntity().getMainHandItem();
        SKIP = rifle(m) ? m : null;
    }

    @SubscribeEvent
    public static void onPlayerPost(net.neoforged.neoforge.client.event.RenderPlayerEvent.Post e) {
        SKIP = null;
    }

    /** Out of the world: forget everyone. */
    @SubscribeEvent
    public static void onTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            LAST.clear();
            BACKS.clear();
            return;
        }
        // a chime when the bullet is charged
        if (mc.player != null && mc.player.isUsingItem() && mc.player.getUseItem().is(ModItems.MAGIC_BULLET.get()) && mc.player.getTicksUsingItem() == MagicBulletRifle.chargeTicks())
            mc.player.playSound(com.slop.projectminecraft.registry.ModSounds.MAGIC_CIRCLE.get(), 0.5f, 1.7f);
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent e) {
        if (e.getPlayer().isUsingItem() && rifle(e.getPlayer().getUseItem())) {
            float aim = ease(MagicBulletRifle.aim(e.getPlayer(), Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)));
            e.setNewFovModifier(e.getNewFovModifier() * (1 - 0.3f * aim));
        }
    }
}
