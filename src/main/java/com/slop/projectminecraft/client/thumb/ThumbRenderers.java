package com.slop.projectminecraft.client.thumb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.thumb.LeiHeng;
import com.slop.projectminecraft.thumb.ThumbSoldato;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Lei Heng, the Soldati and the Capo IIII gear on players (tools/gen_thumb_models.py): skins at twice the usual resolution,
 * their parts over them, the coats swaying as they move.
 */
public final class ThumbRenderers {
    private ThumbRenderers() {}

    /** The player model with knees (Lei Heng, Ricardo). */
    public static final ModelLayerLocation KNEED = layer("kneed_player");
    public static final ModelLayerLocation LEI_HENG_PARTS = layer("lei_heng"), SOLDATO_A_PARTS = layer("soldato_a"),
            SOLDATO_B_PARTS = layer("soldato_b"), GEAR = layer("thumb_gear");
    public static final ResourceLocation GEAR_TEX = tex("thumb_gear_parts");
    /** (Tours: how far the dadao's blade is broken open for the reload, 0 to 1; wear the Capo IIII gear.) */
    public static float tourOpen;
    public static boolean tourGear;

    static ModelLayerLocation layer(String n) {
        return new ModelLayerLocation(ProjectMinecraft.id(n), "parts");
    }

    static ResourceLocation tex(String n) {
        return ProjectMinecraft.id("textures/entity/thumb/" + n + ".png");
    }

    /** The coat's sway: off its resting pose, swung back as they move, a slow breath of wind. */
    static void sway(PartsModel m, float limbAmount, float age) {
        float walk = Math.min(1f, limbAmount) * 0.45f, breeze = 0.035f * Mth.sin(age * 0.09f);
        for (String n : new String[]{"cape_1", "cape_2"}) {
            if (!m.has(n)) continue;
            ModelPart c = m.part(n);
            c.resetPose();
            c.xRot += (n.equals("cape_1") ? walk : walk * 0.4f) + breeze;
        }
    }

    /** The dadao's blade turned down on its hinge, {@code open} 0 (shut) to 1 (broken open to feed a strip of rounds). */
    static void hinge(PartsModel m, float open) {
        if (!m.has("dadao_blade")) return;
        ModelPart b = m.part("dadao_blade");
        b.resetPose();
        b.xRot += open * 0.7f;   // (the long blade: further and it digs into the floor)
    }

    /**
     * Lei Heng's poses (client/thumb/LeiHengAnim, from his skill animations): his move's keys, blended in from where he was;
     * between moves the ready stance over his walking legs.
     */
    /**
     * The player model with knees: each leg a thigh and a shin (its "knee" child, bent by RicardoAnim's rk/lk), cut from the
     * same skin (the shin's sides are the lower half of the leg's; its ends are never seen).
     */
    public static LayerDefinition kneed() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition root = mesh.getRoot();
        CubeDeformation pants = new CubeDeformation(0.25f);
        leg(root, "right_leg", 0, 16, -1.9f, CubeDeformation.NONE);
        leg(root, "left_leg", 16, 48, 1.9f, CubeDeformation.NONE);
        leg(root, "right_pants", 0, 32, -1.9f, pants);
        leg(root, "left_pants", 0, 48, 1.9f, pants);
        return LayerDefinition.create(mesh, 64, 64);
    }

    static void leg(PartDefinition root, String name, int u, int v, float x, CubeDeformation d) {
        root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(-2, 0, -2, 4, 6, 4, d), PartPose.offset(x, 12, 0))
                .addOrReplaceChild("knee", CubeListBuilder.create().texOffs(u, v + 6).addBox(-2, 0, -2, 4, 6, 4, d), PartPose.offset(0, 6, 0));
    }

    static class LeiHengModel extends PlayerModel<LeiHeng> {
        LeiHengModel(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(LeiHeng l, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            crouching = false;
            super.setupAnim(l, limb, limbAmount, age, headYaw, headPitch);
            l.shown = LeiHengRenderer.pose(l, age, ready(this, age));
            RicardoAnim.apply(this, l.shown);
        }

        /** His own walk with the ready stance's arms and blade (a slow breath in them). */
        static float[] ready(PlayerModel<?> m, float age) {
            float[] own = RicardoAnim.own(m), r = RicardoAnim.eval(LeiHengAnim.READY, 0);
            float breath = Mth.sin(age * 0.08f) * 0.03f;
            for (int c : new int[]{RicardoAnim.RAX, RicardoAnim.RAY, RicardoAnim.RAZ, RicardoAnim.LAX, RicardoAnim.LAY, RicardoAnim.LAZ, RicardoAnim.LEAN,
                    RicardoAnim.WR})
                own[c] = r[c];
            own[RicardoAnim.RAX] += breath;
            own[RicardoAnim.LAX] += own[RicardoAnim.LLX] * 0.6f;     // (the free arm swinging with the walk)
            own[RicardoAnim.WR] -= breath;
            own[RicardoAnim.TWIST] = 0;
            return own;
        }
    }

    public static class LeiHengRenderer extends HumanoidMobRenderer<LeiHeng, PlayerModel<LeiHeng>> {
        static final ResourceLocation SKIN = tex("lei_heng"), PARTS = tex("lei_heng_parts");

        public LeiHengRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new LeiHengModel(ctx.bakeLayer(KNEED)), 0.7f);
            LeiHengAnim.init();
            PartsModel parts = new PartsModel("lei_heng", ctx.bakeLayer(LEI_HENG_PARTS));
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, LeiHeng l, float limb, float limbAmount, float partial, float age,
                                   float headYaw, float headPitch) {
                    if (l.isInvisible()) return;
                    float[] v = l.shown;
                    sway(parts, Math.max(limbAmount, flare(l, age)), age);
                    hinge(parts, Math.max(tourOpen, open(l, age)));
                    if (parts.has("dadao")) {
                        ModelPart d = parts.part("dadao");
                        d.resetPose();
                        if (v != null) {
                            l.bladeRoll = blade(d, v, pose(l, age - 1, v), l.bladeRoll, Mth.clamp(age - l.rollAge, 0, 2));
                            l.rollAge = age;
                        }
                    }
                    parts.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS)), light, LivingEntityRenderer.getOverlayCoords(l, 0), -1);
                }
            });
        }

        /**
         * The dadao in his fist: pitched to point where wr says (above level ahead, against however his arm is pitched), and
         * turned in his grip so the edge leads the cut, whichever way the blade is swinging (a sweep across turns it on its side;
         * raising it, the back leads and it stays as it is). Settles back square when the blade's still.
         */
        public static float blade(ModelPart d, float[] v, float[] prev, float roll, float dt) {
            Quaternionf now = frame(v), was = frame(prev);
            Vector3f tip = now.transform(new Vector3f(0, 0, -1)), before = was.transform(new Vector3f(0, 0, -1));
            Vector3f m = now.transformInverse(tip.sub(before, new Vector3f()));      // the tip's swing, in the blade's own frame
            float side = m.x, edge = m.y, speed = (float) Math.sqrt(side * side + edge * edge);
            // the edge is +y (down, held level); turned by r it faces (-sin r, cos r): face it along the swing (never the back)
            float target = speed < 0.06f ? 0 : (float) Math.atan2(-side, Math.abs(edge));
            float k = 1 - (float) Math.exp(-dt * (speed < 0.06f ? 0.35f : 1.6f));
            roll += (target - roll) * k;
            Vector3f e = new Quaternionf().rotationX(pitch(v)).rotateZ(roll).getEulerAnglesZYX(new Vector3f());
            d.xRot = e.x;
            d.yRot = e.y;
            d.zRot = e.z;
            return roll;
        }

        /** The dadao's turn in his fist for the pose: wr against the arm's pitch (its xRot is rax + lean; RicardoAnim.apply). */
        static float pitch(float[] v) {
            return -v[RicardoAnim.WR] - (v[RicardoAnim.RAX] + v[RicardoAnim.LEAN]);
        }

        /** The blade's frame in his model (the spin included): his arm as RicardoAnim.apply sets it, then the dadao's pitch. */
        static Quaternionf frame(float[] v) {
            return new Quaternionf().rotationY(-v[RicardoAnim.YAW] * Mth.DEG_TO_RAD)
                    .rotateZYX(v[RicardoAnim.RAZ], v[RicardoAnim.RAY] + v[RicardoAnim.TWIST], v[RicardoAnim.RAX] + v[RicardoAnim.LEAN])
                    .rotateX(pitch(v));
        }

        /** His pose now (the move's keys, else {@code own}), blended in from the one he was in when the move began. */
        static float[] pose(LeiHeng l, float age, float[] own) {
            float k = age - l.animAt;
            int a = l.anim();
            return RicardoAnim.poseAt(a == LeiHeng.NONE ? -1 : LeiHengAnim.id(a), k, k, l.blendFrom, own);
        }

        /** How far the blade's broken open: in the reload, out by 8, fed, shut by 22. */
        static float open(LeiHeng l, float age) {
            if (l.anim() != LeiHeng.RELOAD) return 0;
            float k = age - l.animAt;
            return RicardoAnim.smooth((k - 5) / 3f) * (1 - RicardoAnim.smooth((k - 20) / 2f));
        }

        /** The coat flying out as he dashes, spins and leaps. */
        static float flare(LeiHeng l, float age) {
            if (l.anim() == LeiHeng.NONE) return 0;
            float[] a = pose(l, age, null), b = pose(l, age - 1, null);
            float spin = Math.abs(a[RicardoAnim.YAW] - b[RicardoAnim.YAW]);
            return Math.min(1.0f, spin / 45f + Math.max(0, a[RicardoAnim.RY]) * 1.2f + Math.max(0, a[RicardoAnim.RZ] - b[RicardoAnim.RZ]) * 3f
                    + a[RicardoAnim.LEAN] * 0.5f);
        }

        @Override
        public ResourceLocation getTextureLocation(LeiHeng l) {
            return SKIN;
        }

        @Override
        protected void scale(LeiHeng l, PoseStack pose, float partial) {
            pose.scale(LeiHeng.SCALE, LeiHeng.SCALE, LeiHeng.SCALE);
        }

        @Override
        protected void setupRotations(LeiHeng l, PoseStack pose, float bob, float yBodyRot, float partial, float scale) {
            float[] v = pose(l, l.tickCount + partial, l.shown);
            super.setupRotations(l, pose, bob, yBodyRot - v[RicardoAnim.YAW], partial, scale);
            boolean posed = l.anim() != LeiHeng.NONE || l.tickCount + partial - l.animAt < RicardoAnim.BLEND;
            pose.translate(0, v[RicardoAnim.RY] - (posed ? RicardoAnim.drop(v, 0.75f * LeiHeng.SCALE) : 0), -v[RicardoAnim.RZ]);
            if (v[RicardoAnim.PITCH] != 0) {
                float mid = 1.0f * LeiHeng.SCALE;
                pose.translate(0, mid, 0);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-v[RicardoAnim.PITCH]));
                pose.translate(0, -mid, 0);
            }
        }
    }

    /**
     * A Soldato's arms. Off duty, port arms: the rifle across his body, right hand up on the fore-end, left on the wrist (the
     * angles tools/gen_thumb_wear.py SOLDATO_ARMS lays the rifle out for). Fighting: the rifle in his right fist at the hip,
     * bayonet ahead, the left hand forward on it, thrust out as he stabs. And his hat tip, salute, the crouch before a lunge,
     * the lunge, and the reload (rifle up, the left hand at the cylinder).
     */
    static class SoldatoModel extends PlayerModel<ThumbSoldato> {
        /** Whether the rifle's in his fist (else slung at port arms), for the parts layer. */
        boolean inHand;
        float handPitch;

        SoldatoModel(ModelPart root) {
            super(root, false);
        }

        static void set(ModelPart arm, float x, float y, float z) {
            arm.xRot = x;
            arm.yRot = y;
            arm.zRot = z;
        }

        /** From however he last stood into this, over a few ticks (hardly any for the lunge, or it'd lose its snap). */
        private void blend(ThumbSoldato s, int st, float age) {
            float[] now = {rightArm.xRot, rightArm.yRot, rightArm.zRot, leftArm.xRot, leftArm.yRot, leftArm.zRot, head.xRot, body.xRot};
            int key = st * 2 + (inHand ? 1 : 0);
            if (s.posed == null) s.poseKey = key;
            else if (s.poseKey != key) {
                s.poseKey = key;
                s.poseFrom = s.posed;
                s.poseAt = age;
            }
            float k = s.poseFrom == null ? 1 : Mth.clamp((age - s.poseAt) / (st == ThumbSoldato.LUNGE || st == ThumbSoldato.DASH ? 2f : 5f), 0, 1);
            if (k < 1) {
                k = k * k * (3 - 2 * k);
                for (int i = 0; i < now.length; i++) now[i] = Mth.lerp(k, s.poseFrom[i], now[i]);
                set(rightArm, now[0], now[1], now[2]);
                set(leftArm, now[3], now[4], now[5]);
                head.xRot = now[6];
                body.xRot = now[7];
            }
            s.posed = now;
        }

        @Override
        public void setupAnim(ThumbSoldato s, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(s, limb, limbAmount, age, headYaw, headPitch);
            float breath = Mth.sin(age * 0.08f) * 0.02f;
            int st = s.state();
            inHand = st == ThumbSoldato.LUNGE || st == ThumbSoldato.DASH || st == ThumbSoldato.RELOAD || st == ThumbSoldato.IDLE && s.isAggressive();
            if (st == ThumbSoldato.TIP) {
                // two fingers to the brim, a nod
                set(rightArm, -2.75f, -0.35f, 0.1f);
                set(leftArm, -0.9f + breath, 0.8f, 0f);
                head.xRot = 0.35f;
            } else if (st == ThumbSoldato.SALUTE) {
                set(rightArm, -2.45f, -0.15f, 0.45f);   // (hand to the brow, at his side)
                set(leftArm, -0.9f + breath, 0.8f, 0f);
                head.xRot = -0.05f;
            } else if (st == ThumbSoldato.LUNGE) {
                // crouched, the rifle drawn back at the hip, the charge hissing
                set(rightArm, 0.35f, 0.1f, 0f);
                set(leftArm, -0.75f, 0.55f, 0f);
                body.xRot = 0.35f;
            } else if (st == ThumbSoldato.DASH) {
                set(rightArm, -1.35f, -0.05f, 0f);
                set(leftArm, -1.25f, 0.45f, 0f);
                body.xRot = 0.25f;
            } else if (st == ThumbSoldato.RELOAD) {
                // the rifle stood up in front of him, the left hand working the cylinder
                set(rightArm, -0.75f, -0.2f, 0f);
                set(leftArm, -1.05f + Mth.sin(age * 0.9f) * 0.12f, 0.55f, 0f);
                head.xRot = 0.45f;
            } else if (inHand) {
                // on guard: low at the hip, bayonet ahead, thrust out with the swing
                float thrust = Mth.sin(attackTime * Mth.PI);
                set(rightArm, -0.45f - thrust * 0.95f + breath, -0.1f, 0f);
                set(leftArm, -1.0f - thrust * 0.45f + breath, 0.8f - thrust * 0.3f, 0f);
                body.yRot = -thrust * 0.25f;
            } else {
                set(rightArm, -1.6f + breath, 0f, 0f);
                set(leftArm, -0.9f + breath, 0.8f, 0f);
            }
            blend(s, st, age);
            // the rifle in his fist: level ahead (or stood up for the reload), whatever his arm is doing
            handPitch = st == ThumbSoldato.RELOAD ? -rightArm.xRot - 1.45f : -rightArm.xRot;
            if (body.xRot != 0f) {
                // (leaning in, the way a crouch does it: the shoulders and head down, the hips back over the legs)
                float k = body.xRot / 0.5f;
                body.y = 3.2f * k;
                head.y = 4.2f * k;
                rightArm.y = leftArm.y = 2f + 3.2f * k;
                rightLeg.z = leftLeg.z = 0.1f + 3.9f * k;
                rightLeg.y = leftLeg.y = 12f + 0.2f * k;
                rightPants.copyFrom(rightLeg);
                leftPants.copyFrom(leftLeg);
            }
            hat.copyFrom(head);
            jacket.copyFrom(body);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
        }
    }

    /** A Soldato: his look by variant, one badge shown by his rank, the rifle at port arms. */
    public static class SoldatoRenderer extends HumanoidMobRenderer<ThumbSoldato, PlayerModel<ThumbSoldato>> {
        static final ResourceLocation[] SKINS = {tex("soldato_a"), tex("soldato_b")}, PARTS = {tex("soldato_a_parts"), tex("soldato_b_parts")};

        public SoldatoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new SoldatoModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
            PartsModel[] parts = {new PartsModel("soldato_a", ctx.bakeLayer(SOLDATO_A_PARTS)), new PartsModel("soldato_b", ctx.bakeLayer(SOLDATO_B_PARTS))};
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, ThumbSoldato s, float limb, float limbAmount, float partial, float age,
                                   float headYaw, float headPitch) {
                    if (s.isInvisible()) return;
                    int v = s.variant();
                    PartsModel m = parts[v];
                    for (int r = 1; r <= ThumbSoldato.MAX_RANK; r++)
                        if (m.has("badge_" + r)) m.part("badge_" + r).visible = r == s.rank();
                    SoldatoModel sm = (SoldatoModel) getParentModel();
                    if (m.has("rifle_hand")) {
                        ModelPart r = m.part("rifle_hand");
                        r.resetPose();
                        r.visible = sm.inHand;
                        r.xRot += sm.handPitch;
                    }
                    if (m.has("rifle")) m.part("rifle").visible = !sm.inHand;
                    sway(m, limbAmount, age);
                    m.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS[v])), light, LivingEntityRenderer.getOverlayCoords(s, 0), -1);
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(ThumbSoldato s) {
            return SKINS[s.variant()];
        }
    }

    /** The Capo IIII gear over a player's own skin: aviators, fedora, the coat as a cape, the cigar, the belt, the dadao. */
    public static final class GearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        final PartsModel gear;
        final boolean slim;

        public GearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, PartsModel gear, boolean slim) {
            super(parent);
            this.gear = gear;
            this.slim = slim;
        }

        static boolean wearing(AbstractClientPlayer p) {
            return tourGear || com.slop.projectminecraft.client.identity.ThumbKitClient.wearing(p);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial,
                           float age, float headYaw, float headPitch) {
            if (!wearing(p) || p.isInvisible()) return;
            sway(gear, Math.max(limbAmount, com.slop.projectminecraft.client.identity.ThumbKitClient.flare(p, age)), age);
            hinge(gear, Math.max(tourOpen, com.slop.projectminecraft.client.identity.ThumbKitClient.open(p, age)));
            boolean id = !tourGear;
            if (gear.has("hat")) gear.part("hat").visible = !id || !com.slop.projectminecraft.client.identity.ThumbKitClient.hatless(p);
            if (gear.has("dadao")) {
                // the dadao in the fist (only while it's the blade they hold), turned as the move swings it
                ModelPart d = gear.part("dadao");
                d.resetPose();
                float[] v = id ? com.slop.projectminecraft.client.identity.ThumbKitClient.shown(p) : null;
                boolean preview = com.slop.projectminecraft.client.identity.IdentityClient.preview >= 0;
                d.visible = !id || preview || com.slop.projectminecraft.identity.Identity.bound(p.getMainHandItem());
                if (v != null && !preview) com.slop.projectminecraft.client.identity.ThumbKitClient.blade(d, p, v, age);
                if (v != null && !preview && d.visible)
                    com.slop.projectminecraft.client.identity.ThumbKitClient.recordBlade(pose, getParentModel(), gear, p, partial);
            }
            for (String n : new String[]{"mantle_r", "mantle_l"})           // (on slim arms: the shoulders a touch in)
                if (gear.has(n)) {
                    ModelPart m = gear.part(n);
                    m.resetPose();
                    if (slim) m.x += n.endsWith("_r") ? 0.5f : -0.5f;
                }
            gear.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GEAR_TEX)), light, LivingEntityRenderer.getOverlayCoords(p, 0), -1);
        }
    }
}
