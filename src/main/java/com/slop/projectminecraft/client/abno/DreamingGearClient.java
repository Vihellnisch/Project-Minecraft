package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.dreaming.DreamingBlocks;
import com.slop.projectminecraft.abno.dreaming.DreamingItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import org.joml.Matrix4f;

/**
 * Ecstasy on the client, drawn from LobCorp's art: the weapon (his head as a hand cannon, {@link DreamingMesh#weapon()}), the
 * suit's armour models (a player-shaped mesh with its own left limbs, so the needle-marked sleeve and the plaster, the orange
 * and the magenta knee pads, can differ side to side), the gift (an iridescent bubble blown at the mouth, swelling and
 * shrinking a little) and his display figure (him in miniature on a pedestal, playing his idle animation).
 */
public final class DreamingGearClient {
    private DreamingGearClient() {
    }

    public static final ResourceLocation WEAPON_TEX = ProjectMinecraft.id("textures/entity/ecstasy_weapon.png");
    public static final ResourceLocation BUBBLE_TEX = ProjectMinecraft.id("textures/entity/ecstasy_bubble.png");
    public static final ModelLayerLocation SUIT = new ModelLayerLocation(ProjectMinecraft.id("ecstasy_suit"), "main");
    public static final ModelLayerLocation SUIT_SLIM = new ModelLayerLocation(ProjectMinecraft.id("ecstasy_suit_slim"), "main");
    public static final ModelLayerLocation TROUSERS = new ModelLayerLocation(ProjectMinecraft.id("ecstasy_trousers"), "main");

    // ------------------------------------------------------------------ the suit

    /**
     * The coat: the player-shaped shell plus raised plates, as LobCorp draws them over the suit (texture regions are the skin's
     * unused parts; tools/gen_dreaming_gear.py paints them): the blue vest, the flared purple hem, the collar and tie, two dark
     * bands round the coat, the cyan pauldron and a cuff on the gun arm, and the yellow wristband on the other.
     */
    public static LayerDefinition createSuit(boolean slim) {
        var mesh = PlayerModel.createMesh(new CubeDeformation(0.32f), slim);
        var root = mesh.getRoot();
        var body = root.getChild("body");
        body.addOrReplaceChild("vest", cubes(0, 0, -3, 3.5f, -3, 6, 6, 1, 0.02f), net.minecraft.client.model.geom.PartPose.ZERO);
        body.addOrReplaceChild("hem", cubes(16, 0, -4.5f, 9.5f, -2.5f, 9, 3, 5, 0.35f), net.minecraft.client.model.geom.PartPose.ZERO);
        body.addOrReplaceChild("collar", cubes(44, 0, -3, -0.5f, -2.9f, 6, 1, 1, 0.05f), net.minecraft.client.model.geom.PartPose.ZERO);
        body.addOrReplaceChild("tie", cubes(58, 0, -0.5f, 0, -3.4f, 1, 4, 1, 0f), net.minecraft.client.model.geom.PartPose.ZERO);
        body.addOrReplaceChild("band_a", cubes(0, 32, -4, 4, -2, 8, 1, 4, 0.42f), net.minecraft.client.model.geom.PartPose.ZERO);
        body.addOrReplaceChild("band_b", cubes(0, 32, -4, 7.5f, -2, 8, 1, 4, 0.42f), net.minecraft.client.model.geom.PartPose.ZERO);
        int aw = slim ? 3 : 4;
        float rx = slim ? -2 : -3;
        var right = root.getChild("right_arm");
        right.addOrReplaceChild("pauldron", cubes(0, 16, rx, -2, -2, aw, 3, 4, 0.6f), net.minecraft.client.model.geom.PartPose.ZERO);
        right.addOrReplaceChild("cuff", cubes(0, 48, rx, 8.5f, -2, aw, 1, 4, 0.52f), net.minecraft.client.model.geom.PartPose.ZERO);
        // the yellow wristband on the other arm, just above the mitten
        root.getChild("left_arm").addOrReplaceChild("wristband", cubes(0, 24, -1, 7.5f, -2, aw, 2, 4, 0.48f), net.minecraft.client.model.geom.PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** The trousers: the legs' shell plus the knee pads (orange right, magenta left) on straps, and chunky black shoes. */
    public static LayerDefinition createTrousers() {
        var mesh = PlayerModel.createMesh(new CubeDeformation(0.24f), false);
        var root = mesh.getRoot();
        int[][] pads = {{0, 0}, {16, 0}};
        String[] legs = {"right_leg", "left_leg"};
        for (int i = 0; i < 2; i++) {
            var leg = root.getChild(legs[i]);
            leg.addOrReplaceChild("knee", cubes(pads[i][0], pads[i][1], -2, 4, -2.8f, 4, 4, 2, 0.35f), net.minecraft.client.model.geom.PartPose.ZERO);
            leg.addOrReplaceChild("strap", cubes(32, 0, -2, 5.5f, -2, 4, 1, 4, 0.3f), net.minecraft.client.model.geom.PartPose.ZERO);
            leg.addOrReplaceChild("shoe", cubes(0, 32, -2, 10, -3, 4, 2, 5, 0.3f), net.minecraft.client.model.geom.PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    static net.minecraft.client.model.geom.builders.CubeListBuilder cubes(int u, int v, float x, float y, float z, int w, int h, int d, float grow) {
        return net.minecraft.client.model.geom.builders.CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(grow));
    }

    static HumanoidModel<LivingEntity> suit, suitSlim, trousers;

    /** The suit piece's model, posed and shown like the vanilla armour model it replaces. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static HumanoidModel<?> armorModel(LivingEntity entity, EquipmentSlot slot, HumanoidModel<?> original) {
        var models = Minecraft.getInstance().getEntityModels();
        if (suit == null) {
            suit = new HumanoidModel<>(models.bakeLayer(SUIT));
            suitSlim = new HumanoidModel<>(models.bakeLayer(SUIT_SLIM));
            trousers = new HumanoidModel<>(models.bakeLayer(TROUSERS));
        }
        boolean thin = entity instanceof AbstractClientPlayer pl && pl.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        HumanoidModel<LivingEntity> m = slot == EquipmentSlot.LEGS ? trousers : thin ? suitSlim : suit;
        ((HumanoidModel) original).copyPropertiesTo(m);
        m.setAllVisible(false);
        if (slot == EquipmentSlot.LEGS) {
            m.body.visible = m.rightLeg.visible = m.leftLeg.visible = true;
        } else {
            m.body.visible = m.rightArm.visible = m.leftArm.visible = true;
        }
        return m;
    }

    // ------------------------------------------------------------------ the weapon

    /** Ecstasy is worn on one hand like a gauntlet: that arm aims where you look, like a pistol; the other stays down. */
    public static final net.neoforged.fml.common.asm.enumextension.EnumProxy<HumanoidModel.ArmPose> POSE = new net.neoforged.fml.common.asm.enumextension.EnumProxy<>(
            HumanoidModel.ArmPose.class, false, (net.neoforged.neoforge.client.IArmPoseTransformer) (model, entity, arm) -> {
                poseHolder = entity;
                ModelPart a = arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
                a.xRot = model.head.xRot - (float) (Math.PI / 2);
                a.yRot = model.head.yRot + (arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? -0.08f : 0.08f);
                a.zRot = 0;
            });

    /** Ecstasy in hand, in frames, on the ground and in the inventory: the mesh in its 16-unit box. */
    /** Who the arm pose was last set up for (the entity whose hand items render next). */
    static LivingEntity poseHolder;
    /** The socket's centre in the mesh (tools/blockbench/ecstasy_socket.json). */
    static final float SOCKET_X = 8f, SOCKET_Y = 10.43f, SOCKET_Z = 16.12f;

    /**
     * How hard the gun is kicking now (0..1), from the local player's last shot: two bubbles, 0 and 4 ticks after it; each snaps up in under a tick and eases off. (Only your own shots are known, so others' gauntlets stay still.)
     */
    static float kick(ItemStack stack) {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        float t = p.level().getGameTime() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true) - com.slop.projectminecraft.abno.dreaming.EcstasyWeapon.lastShotClient;
        if (t > 20) return 0;
        return Math.max(bump(t), bump(t - 4));
    }

    static float bump(float x) {
        if (x < 0) return 0;
        return x < 0.8f ? x / 0.8f : (float) Math.exp(-(x - 0.8f) * 0.9f);
    }

    public static final class WeaponItem extends BlockEntityWithoutLevelRenderer {
        public WeaponItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            DreamingMesh mesh = DreamingMesh.weapon();
            if (mesh == null) return;
            pose.pushPose();
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            float k = ctx.firstPerson() || (ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                    && poseHolder == Minecraft.getInstance().player ? kick(stack) : 0;
            if (k > 0) {
                // the shot: his head jolts back toward the hand and the snout tips up, about the socket, then settles
                pose.translate(SOCKET_X, SOCKET_Y, SOCKET_Z + 1.4f * k);
                pose.mulPose(Axis.XP.rotationDegrees(11f * k));
                pose.translate(-SOCKET_X, -SOCKET_Y, -SOCKET_Z);
            }
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(WEAPON_TEX)), light, overlay, null, 0);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the display figure

    static void drawFigure(PoseStack pose, MultiBufferSource buffers, int light, float yRot, float time) {
        DreamingMesh mesh = DreamingMesh.get();
        if (mesh == null) return;
        pose.pushPose();
        pose.translate(0.5, 2 / 16f, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - yRot));
        float k = 0.34f / 16f;
        pose.scale(k, k, k);
        mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(DreamingCurrentRenderer.TEXTURE)), light, OverlayTexture.NO_OVERLAY, "idle", time);
        pose.popPose();
    }

    public static final class DisplayRenderer implements BlockEntityRenderer<DreamingBlocks.DisplayEntity> {
        public DisplayRenderer(BlockEntityRendererProvider.Context ctx) {
        }

        @Override
        public void render(DreamingBlocks.DisplayEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            float yRot = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot();
            float time = ((be.getLevel() != null ? be.getLevel().getGameTime() : 0) + partial + (be.getBlockPos().asLong() & 63)) / 20f;
            drawFigure(pose, buffers, light, yRot, time);
        }
    }

    /** The display as an item: the pedestal block and him on it. */
    public static final class DisplayItem extends BlockEntityWithoutLevelRenderer {
        public DisplayItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            Minecraft mc = Minecraft.getInstance();
            mc.getBlockRenderer().renderSingleBlock(DreamingBlocks.DISPLAY.get().defaultBlockState(), pose, buffers, light, overlay,
                    net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
            float time = (mc.level != null ? mc.level.getGameTime() : 0) / 20f;
            drawFigure(pose, buffers, light, 180f, time);
        }
    }

    // ------------------------------------------------------------------ the gift

    /** The gift worn: a rainbow bubble blown at the mouth, breathing in and out a little. */
    public static final class BubbleLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        public BubbleLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !FellGearClient.wears(p.getId(), DreamingItems.GIFT.get())) return;
            ModelPart head = getParentModel().head;
            pose.pushPose();
            head.translateAndRotate(pose);
            float r = (2.3f + 0.25f * Mth.sin(age * 0.08f)) / 16f;
            // blown from the mouth, a little to one side, its knot at the lips (turned so the knot faces the face)
            pose.translate(-0.8f / 16f, -1.9f / 16f, -4.1f / 16f - r * 0.92f);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            sphere(pose, buffers.getBuffer(RenderType.entityTranslucent(BUBBLE_TEX)), r, light, age);
            pose.popPose();
        }
    }

    /** A UV sphere (its texture turning slowly, the sheen drifting). */
    static void sphere(PoseStack pose, VertexConsumer vc, float r, int light, float age) {
        int lat = 10, lon = 16;
        PoseStack.Pose last = pose.last();
        Matrix4f m = last.pose();
        float spin = 0;
        for (int i = 0; i < lat; i++) {
            float t0 = (float) Math.PI * i / lat, t1 = (float) Math.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                float p0 = (float) (2 * Math.PI) * j / lon, p1 = (float) (2 * Math.PI) * (j + 1) / lon;
                // both windings: the near film and, through it, the far one
                float[][] c = {{t0, p0}, {t1, p0}, {t1, p1}, {t0, p1}, {t0, p1}, {t1, p1}, {t1, p0}, {t0, p0}};
                for (float[] q : c) {
                    float x = Mth.sin(q[0]) * Mth.cos(q[1]), y = Mth.cos(q[0]), z = Mth.sin(q[0]) * Mth.sin(q[1]);
                    vc.addVertex(m, x * r, y * r, z * r).setColor(255, 255, 255, 170).setUv(q[1] / (float) (2 * Math.PI) + spin, q[0] / (float) Math.PI)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, x, y, z);
                }
            }
        }
    }
}
