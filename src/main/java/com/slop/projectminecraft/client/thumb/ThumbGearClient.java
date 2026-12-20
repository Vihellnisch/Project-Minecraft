package com.slop.projectminecraft.client.thumb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.thumb.ThumbGear;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * The Thumb's gear on the client.
 * <ul>
 * <li><b>The Soldato's Rifle in hand</b>, as the Soldati carry it: off duty at port arms (across the body, both hands on it);
 * fighting (3 s after a swing or a hit), in the main fist at the hip, the fist on the stock,
 * the rifle level and the bayonet forward whatever the arm does; a stab drives the arm straight out (the arm pose, an enum
 * extension: META-INF/enumextensions.json, replaces the vanilla swing). The off hand stays free. In first person it's held low
 * at the side and thrust forward. In the GUI, the icon.</li>
 * <li><b>The Thumb suit</b>: one model of parts read from models/entity/thumb_suit_parts.json (tools/gen_thumb_wear.py
 * suit_parts), each slot showing its own parts, the coat swinging as you walk. A player's outer skin layers are hidden under the
 * pieces worn, so the suit sits on the body as it does on a Soldato.</li>
 * </ul>
 */
public final class ThumbGearClient {
    private ThumbGearClient() {}

    public static final ModelLayerLocation RIFLE_ITEM = new ModelLayerLocation(ProjectMinecraft.id("soldato_rifle_item"), "parts"),
            SUIT = new ModelLayerLocation(ProjectMinecraft.id("thumb_suit"), "parts"),
            SUIT_BASE = new ModelLayerLocation(ProjectMinecraft.id("thumb_suit"), "main");
    static final ResourceLocation RIFLE_TEX = ProjectMinecraft.id("textures/entity/thumb/soldato_rifle_item_parts.png");
    /** Where the fist holds the rifle (model units behind its wrist: on the stock, as tools/gen_thumb_wear.STOCK_GRIP). */
    static final float STOCK_GRIP = 2.4f;

    // ------------------------------------------------------------------ the rifle in hand

    /** The main arm's pitch as posed this frame (the rifle is turned back by it so it stays level). */
    public static float armPitch;
    /** Whether the one being drawn now holds it at port arms (else at the hip). */
    public static boolean port;
    /** When each entity last fought (swung or was hurt), by id: at the hip for 3 s after, else back to port arms. */
    static final java.util.Map<Integer, Integer> FOUGHT = new java.util.HashMap<>();
    static final int COMBAT_TICKS = 60;

    /**
     * Port arms, the Soldati's (tools/gen_thumb_wear.py: SOLDATO_ARMS, port_arms; the rifle part in soldato_a_parts.json): the right
     * arm up across the body to the fore-end, the left on the stock. The rifle's place in the right arm's own frame, worked out once.
     */
    static final float[] PORT_RIGHT = {-1.6f, 0}, PORT_LEFT = {-0.9f, 0.8f};
    static final org.joml.Matrix4f PORT_IN_ARM = new org.joml.Matrix4f().translate(-5, 2, 0).rotateZYX(0, PORT_RIGHT[1], PORT_RIGHT[0]).invert()
            .translate(-0.807f, 5.824f, -6.093f).rotateZYX(0.6647f, 1.2349f, 0f);

    public static final EnumProxy<HumanoidModel.ArmPose> POSE = new EnumProxy<>(HumanoidModel.ArmPose.class, false, new IArmPoseTransformer() {
        @Override
        public void applyTransform(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
            transform(model, entity, arm);
        }
    });

    /**
     * Off duty, port arms (as a Soldato: both hands on it across the body). Fighting (a swing or a hit in the last 3 s, or a mob
     * after something): at the hip, a little forward; a stab drives the arm out straight and turns the shoulder into it.
     */
    static void transform(HumanoidModel<?> model, LivingEntity e, HumanoidArm arm) {
        float swing = model.attackTime;
        model.attackTime = 0;
        if (swing > 0 || e.hurtTime > 0 || e instanceof net.minecraft.world.entity.Mob m && m.isAggressive()) FOUGHT.put(e.getId(), e.tickCount);
        Integer last = FOUGHT.get(e.getId());
        boolean fighting = last != null && e.tickCount - last < COMBAT_TICKS && e.tickCount >= last;
        port = !fighting && arm == HumanoidArm.RIGHT && e.getOffhandItem().isEmpty() && !e.isSwimming() && !e.isFallFlying();
        if (port) {
            float breath = Mth.sin(e.tickCount * 0.08f) * 0.02f;
            model.rightArm.xRot = PORT_RIGHT[0] + breath;
            model.rightArm.yRot = PORT_RIGHT[1];
            model.rightArm.zRot = 0;
            model.leftArm.xRot = PORT_LEFT[0] + breath;
            model.leftArm.yRot = PORT_LEFT[1];
            model.leftArm.zRot = 0;
            armPitch = model.rightArm.xRot;
            return;
        }
        float thrust = swing <= 0 ? 0 : Mth.sin(Mth.sqrt(swing) * Mth.PI);
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        ModelPart main = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float walk = main.xRot * 0.15f;                                  // (what the walk gave it, a little of)
        main.xRot = -0.45f - thrust * 1.0f + walk;
        main.yRot = side * (-0.06f - thrust * 0.12f);
        main.zRot = 0;
        model.body.yRot += side * thrust * 0.25f;
        armPitch = main.xRot;
    }

    public static HumanoidModel.ArmPose armPose(LivingEntity e, net.minecraft.world.InteractionHand hand) {
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND ? POSE.getValue() : null;
    }

    /** First person: low at the side; a stab thrusts it forward. */
    public static boolean firstPerson(PoseStack pose, LocalPlayer p, HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float thrust = swing <= 0 ? 0 : Mth.sin(Mth.sqrt(swing) * Mth.PI);
        pose.translate(side * 0.5f, -0.55f + equip * -0.6f, -0.62f - thrust * 0.5f);
        return true;
    }

    public static final class RifleItem extends BlockEntityWithoutLevelRenderer {
        private ModelPart rifle;

        public RifleItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (rifle == null) rifle = Minecraft.getInstance().getEntityModels().bakeLayer(RIFLE_ITEM).getChild("rifle");
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            if (ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
                // back into the arm's own frame (ItemInHandLayer turned it -90 about x, 180 about y), from 10 px down the arm and 2
                // in front to the fist's middle (8.4 down); then turned back by the arm's pitch, so the rifle runs level ahead
                pose.mulPose(Axis.YP.rotationDegrees(180));
                pose.mulPose(Axis.XP.rotationDegrees(90));
                if (port && ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
                    // port arms: from the arm's pivot, the rifle where a Soldato's sits (the left hand on its stock)
                    pose.translate(1 / 16.0, -10 / 16.0, 2 / 16.0);
                    pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
                    pose.mulPose(PORT_IN_ARM);
                    pose.scale(16, 16, 16);
                    rifle.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(RIFLE_TEX)), light, overlay);
                    pose.popPose();
                    return;
                }
                pose.translate(0, -1.6 / 16, 2 / 16.0);
                pose.mulPose(Axis.XP.rotation(-armPitch));
            } else {
                // first person (and anything else): muzzle ahead, sights up
                pose.mulPose(Axis.ZP.rotationDegrees(180));
                pose.mulPose(Axis.YP.rotationDegrees(ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -4 : 4));
                pose.translate(0, -0.05, 0);
            }
            pose.translate(0, 0, -STOCK_GRIP / 16);                         // (model parts draw in sixteenths already)
            rifle.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(RIFLE_TEX)), light, overlay);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the suit

    /** An empty humanoid for the suit's model to pose (its parts are drawn on it). */
    public static LayerDefinition base() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (String n : new String[]{"head", "hat", "body"}) root.addOrReplaceChild(n, CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    static SuitModel suit;

    public static final class SuitModel extends HumanoidModel<LivingEntity> {
        final PartsModel parts;
        EquipmentSlot slot = EquipmentSlot.CHEST;
        boolean slim;
        float age;

        SuitModel(ModelPart root, PartsModel parts) {
            super(root);
            this.parts = parts;
        }

        /** Which slot a part belongs to, by its name (tools/gen_thumb_wear.suit_parts). */
        boolean shows(String name, String parent) {
            EquipmentSlot of = parent.equals("head") ? EquipmentSlot.HEAD : name.startsWith("shoe") ? EquipmentSlot.FEET
                    : name.startsWith("trouser") ? EquipmentSlot.LEGS : EquipmentSlot.CHEST;
            if (of != slot) return false;
            if (name.startsWith("sleeve_")) return name.endsWith("_slim") == slim;
            return true;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
            if (slot == EquipmentSlot.CHEST) {
                float stride = Math.min(1f, Math.max(Math.abs(rightLeg.xRot), Math.abs(leftLeg.xRot)) / 1.1f);
                ThumbRenderers.sway(parts, stride, age);
                for (String n : new String[]{"mantle_r", "mantle_l"})       // (on slim arms: the shoulders a touch in)
                    if (parts.has(n)) {
                        ModelPart m = parts.part(n);
                        m.resetPose();
                        if (slim) m.x += n.endsWith("_r") ? 0.5f : -0.5f;
                    }
            }
            parts.render(this, pose, vc, light, overlay, color, this::shows);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static HumanoidModel<?> armorModel(LivingEntity entity, EquipmentSlot slot, HumanoidModel<?> original) {
        if (suit == null) {
            var models = Minecraft.getInstance().getEntityModels();
            suit = new SuitModel(models.bakeLayer(SUIT_BASE), new PartsModel("thumb_suit", models.bakeLayer(SUIT)));
        }
        ((HumanoidModel) original).copyPropertiesTo(suit);
        suit.slot = slot;
        suit.slim = entity instanceof AbstractClientPlayer pl && pl.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        suit.age = entity.tickCount + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        return suit;
    }

    /** A player's outer skin layers hidden under the suit's pieces (the suit sits where they'd be). */
    public static void onRenderPlayer(RenderPlayerEvent.Pre e) {
        PlayerModel<AbstractClientPlayer> m = e.getRenderer().getModel();
        var p = e.getEntity();
        if (p.getItemBySlot(EquipmentSlot.CHEST).is(ThumbGear.COAT.get())) m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = false;
        if (p.getItemBySlot(EquipmentSlot.LEGS).is(ThumbGear.TROUSERS.get())) m.leftPants.visible = m.rightPants.visible = false;
    }
}
