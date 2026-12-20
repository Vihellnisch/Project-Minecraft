package com.slop.projectminecraft.client.ring;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.ring.CorridorDoor;
import com.slop.projectminecraft.ring.FauvistStudent;
import net.minecraft.client.renderer.LightTexture;
import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.ring.Ring;
import com.slop.projectminecraft.ring.Rufo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The Ring on the client (tools/gen_ring_models.py, tools/gen_ring_items.py): Rufo (the mask on in her second phase), the four
 * Fauvist Students, the Corridor door, The Ring on a player's left hand (as many coils as its rank) and the Ring Suit.
 */
public final class RingRenderers {
    private RingRenderers() {}

    static final String[] STUDENTS = {"fauvist_bear_a", "fauvist_bear_b", "fauvist_bird_a", "fauvist_bird_b"};
    public static final ModelLayerLocation RUFO_PARTS = layer("rufo"), DOOR = layer("corridor_door"), RING_HAND = layer("ring_hand"),
            SUIT = layer("ring_suit"), BASE = new ModelLayerLocation(ProjectMinecraft.id("ring_base"), "main");
    public static final ModelLayerLocation[] STUDENT_PARTS = {layer(STUDENTS[0]), layer(STUDENTS[1]), layer(STUDENTS[2]), layer(STUDENTS[3])};
    /** (Tours: coils shown on the player's hand, 0 for none; Rufo's mask forced on.) */
    public static int tourCoils;
    public static boolean tourMask;

    static ModelLayerLocation layer(String n) {
        return new ModelLayerLocation(ProjectMinecraft.id(n), "parts");
    }

    static ResourceLocation tex(String n) {
        return ProjectMinecraft.id("textures/entity/ring/" + n + ".png");
    }

    /** An empty humanoid for parts that aren't on a mob (the door, the suit): its parts at the player's pivots. */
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

    /** A chain of parts swaying off their rest pose: the walk swings them back, a slow breath of air through them. */
    static void sway(PartsModel m, String[] chain, float limbAmount, float age, float amount) {
        for (int i = 0; i < chain.length; i++) {
            if (!m.has(chain[i])) continue;
            ModelPart c = m.part(chain[i]);
            c.resetPose();
            c.xRot += Math.min(1f, limbAmount) * amount * (i == 0 ? 1f : 0.35f) + 0.05f * Mth.sin(age * 0.08f - i * 0.7f);
            c.zRot += 0.06f * Mth.sin(age * 0.06f - i * 0.9f);
        }
    }

    // ------------------------------------------------------------------ Rufo

    /** Her body, posed by RufoAnim (her moves), the bear arm swelling giant in Déchaînement. */
    static class RufoModel extends PlayerModel<Rufo> {
        RufoModel(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(Rufo r, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            crouching = false;
            super.setupAnim(r, limb, limbAmount, age, headYaw, headPitch);
            float[] own = RicardoAnim.own(this), ready = RicardoAnim.eval(RufoAnim.READY_ID, 0);
            if (r.isAggressive() || limbAmount < 0.1f) {
                // her stance: the arms set (the walk still in the legs), a slow breath
                float breath = Mth.sin(age * 0.07f) * 0.03f;
                for (int c : new int[]{RicardoAnim.RAX, RicardoAnim.RAY, RicardoAnim.RAZ, RicardoAnim.LAX, RicardoAnim.LAY, RicardoAnim.LAZ, RicardoAnim.LEAN})
                    own[c] = Mth.lerp(0.75f, own[c], ready[c]);
                own[RicardoAnim.RAX] += breath;
                own[RicardoAnim.LAX] -= breath;
            }
            r.shown = RicardoAnim.foldKnees(this, RufoAnim.pose(r, age, own));
            RicardoAnim.apply(this, r.shown);
            float g = 1 + 0.6f * RufoAnim.giant(r, age);
            leftArm.xScale = leftArm.yScale = leftArm.zScale = g;
            leftSleeve.xScale = leftSleeve.yScale = leftSleeve.zScale = g;
        }
    }

    public static class RufoRenderer extends HumanoidMobRenderer<Rufo, PlayerModel<Rufo>> {
        static final ResourceLocation SKIN = tex("rufo"), PARTS = tex("rufo_parts");
        /** What the mask covers (gen_ring_models.MASK_HIDES): hidden while she wears it. */
        static final String[] UNDER_MASK = {"spike_0", "spike_1", "spike_2", "spike_3", "hair_r", "hair_l"};
        static final String[] TAIL = {"tail_1", "tail_2", "tail_3"};

        public RufoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new RufoModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.7f);
            RufoAnim.init();
            PartsModel parts = new PartsModel("rufo", ctx.bakeLayer(RUFO_PARTS));
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, Rufo r, float limb, float limbAmount, float partial, float age,
                                   float headYaw, float headPitch) {
                    if (r.isInvisible()) return;
                    boolean masked = r.masked() || tourMask;
                    for (String n : new String[]{"mask_head", "mask_ruff", "mask_ruff_back"}) if (parts.has(n)) parts.part(n).visible = masked;
                    for (String n : UNDER_MASK) if (parts.has(n)) parts.part(n).visible = !masked;
                    sway(parts, TAIL, limbAmount, age, 0.5f);
                    // the tail fanned up over her back as she coils to dash
                    float fan = RufoAnim.fan(r, age);
                    if (fan > 0 && parts.has(TAIL[0])) {
                        parts.part(TAIL[0]).xRot -= 1.1f * fan;
                        for (int i = 1; i < TAIL.length; i++) if (parts.has(TAIL[i])) parts.part(TAIL[i]).xRot -= 0.25f * fan;
                    }
                    VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS));
                    int overlay = LivingEntityRenderer.getOverlayCoords(r, 0);
                    float red = RufoAnim.red(r, age);
                    if (red <= 0) {
                        parts.render(getParentModel(), pose, vc, light, overlay, -1);
                        return;
                    }
                    // the bear arm running red as the threads bite
                    int gb = (int) (255 - 175 * red), tint = 0xFF000000 | 0xFF0000 | gb << 8 | gb;
                    int glow = Math.max(light, LightTexture.pack((int) (15 * red), 15));
                    parts.render(getParentModel(), pose, vc, light, overlay, -1, (n, on) -> !on.equals("left_arm"));
                    parts.render(getParentModel(), pose, vc, glow, overlay, tint, (n, on) -> on.equals("left_arm"));
                }
            });
        }

        @Override
        protected void setupRotations(Rufo r, PoseStack pose, float bob, float yBodyRot, float partial, float scale) {
            float[] v = RufoAnim.pose(r, r.tickCount + partial, r.shown);
            super.setupRotations(r, pose, bob, yBodyRot - v[RicardoAnim.YAW], partial, scale);
            boolean posed = r.anim() != Rufo.NONE || r.tickCount + partial - r.animAt < RicardoAnim.BLEND;
            // down to where her lowest foot or hand meets the floor (at her own scale), never through it
            pose.translate(0, v[RicardoAnim.RY] - (posed ? RufoAnim.ground(v) * Rufo.SCALE : 0), -v[RicardoAnim.RZ]);
            if (v[RicardoAnim.PITCH] != 0) {
                pose.translate(0, 1.0f, 0);
                pose.mulPose(Axis.XP.rotationDegrees(-v[RicardoAnim.PITCH]));
                pose.translate(0, -1.0f, 0);
            }
        }

        @Override
        public ResourceLocation getTextureLocation(Rufo r) {
            return SKIN;
        }

        @Override
        protected void scale(Rufo r, PoseStack pose, float partial) {
            pose.scale(Rufo.SCALE, Rufo.SCALE, Rufo.SCALE);
        }
    }

    // ------------------------------------------------------------------ the Students

    /** A Student's body, posed by StudentAnim (their moves, the critique), and the bear's arm swelling in its big move. */
    static class StudentModel extends PlayerModel<FauvistStudent> {
        StudentModel(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(FauvistStudent s, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            crouching = false;
            super.setupAnim(s, limb, limbAmount, age, headYaw, headPitch);
            float[] own = RicardoAnim.own(this), r = RicardoAnim.eval(s.bird() ? StudentAnim.READY_BIRD : StudentAnim.READY_BEAR, 0);
            if (s.getTarget() != null || s.isAggressive() || limbAmount < 0.1f) {
                // their stance: the arms set (the walk still in the legs), a slow breath
                float breath = Mth.sin(age * 0.08f) * 0.03f;
                for (int c : new int[]{RicardoAnim.RAX, RicardoAnim.RAY, RicardoAnim.RAZ, RicardoAnim.LAX, RicardoAnim.LAY, RicardoAnim.LAZ, RicardoAnim.LEAN})
                    own[c] = Mth.lerp(0.7f, own[c], r[c]);
                own[RicardoAnim.RAX] += breath;
                own[RicardoAnim.LAX] -= breath;
            }
            s.shown = RicardoAnim.foldKnees(this, StudentAnim.pose(s, age, own));
            RicardoAnim.apply(this, s.shown);
            float sw = swell(s, age);
            rightArm.xScale = rightArm.yScale = rightArm.zScale = s.bird() ? 1 : 1 + 0.25f * sw;
        }
    }

    /** How far into its red the big move is (the bear's arm swelling, the bird's wings coming down), 0 to 1. */
    static float swell(FauvistStudent s, float age) {
        float k = age - s.animAt;
        if (s.anim() == FauvistStudent.BEAR_S3)
            return RicardoAnim.smooth((k - FauvistStudent.SWELL) / 18f) * (1 - RicardoAnim.smooth((k - FauvistStudent.LUNGE - 8) / 8f));
        if (s.anim() == FauvistStudent.BIRD_S3)
            return RicardoAnim.smooth((k - FauvistStudent.RED + 12) / 6f) * (1 - RicardoAnim.smooth((k - FauvistStudent.RED - 10) / 5f));
        return 0;
    }

    public static class StudentRenderer extends HumanoidMobRenderer<FauvistStudent, PlayerModel<FauvistStudent>> {
        static final ResourceLocation[] SKINS = new ResourceLocation[4], PARTS = new ResourceLocation[4];
        static final String[] TAIL = {"tail_1", "tail_2", "tail_3", "tail_4"};

        static {
            for (int i = 0; i < 4; i++) {
                SKINS[i] = tex(STUDENTS[i]);
                PARTS[i] = tex(STUDENTS[i] + "_parts");
            }
        }

        public StudentRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new StudentModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
            StudentAnim.init();
            PartsModel[] parts = new PartsModel[4];
            for (int i = 0; i < 4; i++) parts[i] = new PartsModel(STUDENTS[i], ctx.bakeLayer(STUDENT_PARTS[i]));
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, FauvistStudent s, float limb, float limbAmount, float partial,
                                   float age, float headYaw, float headPitch) {
                    if (s.isInvisible()) return;
                    int v = s.variant();
                    PartsModel m = parts[v];
                    if (s.bird()) {
                        // the wings breathe: a slow lift off the arm
                        for (String n : new String[]{"wing_r", "wing_l"})
                            if (m.has(n)) {
                                ModelPart w = m.part(n);
                                w.resetPose();
                                w.zRot += (n.endsWith("r") ? 1 : -1) * 0.04f * (1 + Mth.sin(age * 0.07f));
                            }
                    } else {
                        sway(m, TAIL, limbAmount, age, 0.4f);
                    }
                    VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS[v]));
                    int overlay = LivingEntityRenderer.getOverlayCoords(s, 0);
                    float red = swell(s, age);
                    if (red <= 0) {
                        m.render(getParentModel(), pose, vc, light, overlay, -1);
                        return;
                    }
                    // the red: the bear's fur arm, the bird's wings (both arms)
                    int gb = (int) (255 - 175 * red), tint = 0xFF000000 | 0xFF0000 | gb << 8 | gb;
                    int glow = Math.max(light, LightTexture.pack((int) (15 * red), 15));
                    m.render(getParentModel(), pose, vc, light, overlay, -1, (n, on) -> !(s.bird() ? on.endsWith("arm") : on.equals("right_arm")));
                    m.render(getParentModel(), pose, vc, glow, overlay, tint, (n, on) -> s.bird() ? on.endsWith("arm") : on.equals("right_arm"));
                }
            });
        }

        @Override
        protected void setupRotations(FauvistStudent s, PoseStack pose, float bob, float yBodyRot, float partial, float scale) {
            float[] v = StudentAnim.pose(s, s.tickCount + partial, s.shown);
            super.setupRotations(s, pose, bob, yBodyRot - v[RicardoAnim.YAW], partial, scale);
            boolean posed = s.anim() != FauvistStudent.NONE || s.tickCount + partial - s.animAt < RicardoAnim.BLEND;
            pose.translate(0, v[RicardoAnim.RY] - (posed ? RicardoAnim.drop(v, 0.75f) : 0), -v[RicardoAnim.RZ]);
            if (v[RicardoAnim.PITCH] != 0) {
                pose.translate(0, 1.0f, 0);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-v[RicardoAnim.PITCH]));
                pose.translate(0, -1.0f, 0);
            }
        }

        @Override
        public ResourceLocation getTextureLocation(FauvistStudent s) {
            return SKINS[s.variant()];
        }
    }

    // ------------------------------------------------------------------ the Corridor door

    public static class DoorRenderer extends EntityRenderer<CorridorDoor> {
        static final ResourceLocation TEX = tex("corridor_door_parts");
        final HumanoidModel<LivingEntity> base;
        final PartsModel parts;

        public DoorRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            base = new HumanoidModel<>(ctx.bakeLayer(BASE));
            parts = new PartsModel("corridor_door", ctx.bakeLayer(DOOR));
        }

        @Override
        public void render(CorridorDoor d, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            pose.scale(-1, -1, 1);                                   // (model space: y down, as a mob's)
            float open = Mth.lerp(partial, d.swingO, d.swing);
            ModelPart leaf = parts.part("door_leaf");
            leaf.resetPose();
            leaf.yRot = open * 1.75f;                                  // (swinging out toward whoever opens it)
            parts.part("door_void").visible = open > 0.02f;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
            parts.render(base, pose, vc, light, OverlayTexture.NO_OVERLAY, -1);
            pose.popPose();
            super.render(d, yaw, partial, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(CorridorDoor d) {
            return TEX;
        }
    }

    // ------------------------------------------------------------------ The Ring on the hand

    /** The Ring a player carries (worn as a Curios ring, or anywhere in the inventory): its coils on the left hand. */
    public static int coils(Player p) {
        if (tourCoils > 0) return tourCoils;
        int best = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(Ring.THE_RING.get())) best = Math.max(best, Ring.coils(s));
        if (p.getOffhandItem().is(Ring.THE_RING.get())) best = Math.max(best, Ring.coils(p.getOffhandItem()));
        if (com.slop.projectminecraft.arsenal.Gloves.CURIOS)
            for (ItemStack s : com.slop.projectminecraft.compat.CuriosCompat.find(p, Ring.THE_RING.get())) best = Math.max(best, Ring.coils(s));
        return best;
    }

    public static final class RingLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        final PartsModel ring;
        final boolean slim;

        public RingLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, PartsModel ring, boolean slim) {
            super(parent);
            this.ring = ring;
            this.slim = slim;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial,
                           float age, float headYaw, float headPitch) {
            int n = coils(p);
            if (n <= 0 || p.isInvisible()) return;
            for (int k = 1; k <= 3; k++) {
                ModelPart c = ring.part("coil_" + k);
                c.resetPose();
                c.visible = k <= n;
                c.xScale = slim ? 0.773f : 1f;                       // (slim arms: a pixel narrower, the band in with it)
            }
            ring.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex("ring_hand_parts"))), light, OverlayTexture.NO_OVERLAY, -1);
        }
    }

    // ------------------------------------------------------------------ the Ring Suit

    static SuitModel suit;

    public static final class SuitModel extends HumanoidModel<LivingEntity> {
        final PartsModel parts;
        EquipmentSlot slot = EquipmentSlot.CHEST;
        boolean slim;

        SuitModel(ModelPart root, PartsModel parts) {
            super(root);
            this.parts = parts;
        }

        boolean shows(String name, String parent) {
            EquipmentSlot of = name.startsWith("shoe") ? EquipmentSlot.FEET : name.startsWith("trouser") ? EquipmentSlot.LEGS : EquipmentSlot.CHEST;
            if (of != slot) return false;
            if (name.startsWith("sleeve_")) return name.endsWith("_slim") == slim;
            return true;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
            parts.render(this, pose, vc, light, overlay, color, this::shows);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static HumanoidModel<?> armorModel(LivingEntity entity, EquipmentSlot slot, HumanoidModel<?> original) {
        if (suit == null) {
            var models = Minecraft.getInstance().getEntityModels();
            suit = new SuitModel(models.bakeLayer(BASE), new PartsModel("ring_suit", models.bakeLayer(SUIT)));
        }
        ((HumanoidModel) original).copyPropertiesTo(suit);
        suit.slot = slot;
        suit.slim = entity instanceof AbstractClientPlayer pl && pl.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        return suit;
    }

    /** A player's outer skin layers hidden under the suit's pieces. */
    public static void onRenderPlayer(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e) {
        PlayerModel<AbstractClientPlayer> m = e.getRenderer().getModel();
        var p = e.getEntity();
        if (p.getItemBySlot(EquipmentSlot.CHEST).is(Ring.JACKET.get())) m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = false;
        if (p.getItemBySlot(EquipmentSlot.LEGS).is(Ring.TROUSERS.get())) m.leftPants.visible = m.rightPants.visible = false;
    }
}
