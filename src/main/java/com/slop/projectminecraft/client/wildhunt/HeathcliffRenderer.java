package com.slop.projectminecraft.client.wildhunt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.abno.DreamingMesh;
import com.slop.projectminecraft.wildhunt.HeathcliffNpc;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Heathcliff, the LCB Sinner (tools/gen_heathcliff.py): his skin at twice the usual resolution, his extra parts (the tie, the
 * messy hair), arms with elbows, and the REVENGE bat (tools/gen_wildhunt_gear.py). Poses: idle with the bat on his right
 * shoulder, ready (bat up and forward), the swing, and down.
 */
public class HeathcliffRenderer extends HumanoidMobRenderer<HeathcliffNpc, PlayerModel<HeathcliffNpc>> {
    static final ResourceLocation SKIN = ProjectMinecraft.id("textures/entity/heathcliff/heathcliff.png"),
            PARTS = ProjectMinecraft.id("textures/entity/heathcliff/heathcliff_parts.png"),
            GEAR = ProjectMinecraft.id("textures/entity/wildhunt_gear.png");
    public static final ModelLayerLocation PARTS_LAYER = new ModelLayerLocation(ProjectMinecraft.id("heathcliff"), "parts");

    public HeathcliffRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        addLayer(new Extras(this, new PartsModel("heathcliff", ctx.bakeLayer(PARTS_LAYER))));
    }

    @Override
    public ResourceLocation getTextureLocation(HeathcliffNpc h) {
        return SKIN;
    }

    /**
     * His bat poses, solved by tools/solve_heathcliff_poses.py (one-handed, elbows kept in a natural range, the left arm
     * counter-swinging): body yaw, right arm x y z and elbow, left arm x y z and elbow, the bat's direction (model space: y
     * down, front -z).
     */
    public static final float[][] POSES = {
            {0.000f, -0.550f, 0.050f, 0.120f, -1.550f, 0.000f, 0.000f, -0.050f, -0.150f, -0.157f, -0.383f, 0.910f},  // idle: resting on his right shoulder, as the Wild Hunt does
            {-0.250f, -0.090f, 0.312f, 0.206f, -1.651f, -0.450f, 0.250f, -0.120f, -0.700f, 0.040f, -0.777f, 0.628f},  // ready: up over his right shoulder, clear of his head
    };
    static final int IDLE = 0, READY = 1;
    /**
     * The swing (tools/solve_heathcliff_poses.dense_swing): time 0..1, then as POSES. Its keys (wind-up with the fist by his
     * ear, the sweep level at his right side, the hit, the follow-through, back round his right side) eased and solved
     * densely, each sample from the one before, so blending linearly between neighbours never flips the arm across his face.
     */
    public static final float[][] SWING = {
            {0.000f, -0.250f, -0.090f, 0.312f, 0.206f, -1.651f, -0.450f, 0.250f, -0.120f, -0.700f, 0.040f, -0.777f, 0.628f},
            {0.025f, -0.256f, -0.138f, 0.341f, 0.217f, -1.638f, -0.460f, 0.256f, -0.122f, -0.706f, 0.042f, -0.775f, 0.631f},
            {0.050f, -0.271f, -0.247f, 0.423f, 0.230f, -1.635f, -0.486f, 0.271f, -0.126f, -0.721f, 0.049f, -0.767f, 0.639f},
            {0.075f, -0.293f, -0.420f, 0.542f, 0.218f, -1.629f, -0.526f, 0.293f, -0.133f, -0.743f, 0.060f, -0.756f, 0.652f},
            {0.100f, -0.320f, -0.632f, 0.671f, 0.207f, -1.623f, -0.573f, 0.320f, -0.141f, -0.770f, 0.072f, -0.742f, 0.666f},
            {0.125f, -0.350f, -0.881f, 0.796f, 0.165f, -1.616f, -0.625f, 0.350f, -0.150f, -0.800f, 0.085f, -0.727f, 0.682f},
            {0.150f, -0.380f, -1.171f, 0.876f, 0.066f, -1.608f, -0.677f, 0.380f, -0.159f, -0.830f, 0.099f, -0.711f, 0.697f},
            {0.175f, -0.407f, -1.475f, 0.861f, -0.070f, -1.601f, -0.724f, 0.407f, -0.167f, -0.857f, 0.111f, -0.695f, 0.710f},
            {0.200f, -0.429f, -1.720f, 0.776f, -0.159f, -1.595f, -0.764f, 0.429f, -0.174f, -0.879f, 0.121f, -0.683f, 0.721f},
            {0.225f, -0.444f, -1.892f, 0.599f, -0.214f, -1.590f, -0.790f, 0.444f, -0.178f, -0.894f, 0.128f, -0.674f, 0.728f},
            {0.250f, -0.450f, -1.962f, 0.448f, -0.235f, -1.588f, -0.800f, 0.450f, -0.180f, -0.900f, 0.130f, -0.670f, 0.730f},
            {0.275f, -0.431f, -1.861f, 0.550f, -0.350f, -1.580f, -0.771f, 0.435f, -0.182f, -0.881f, 0.033f, -0.649f, 0.760f},
            {0.300f, -0.384f, -1.458f, 1.028f, -0.350f, -1.559f, -0.701f, 0.401f, -0.187f, -0.834f, -0.268f, -0.538f, 0.799f},
            {0.325f, -0.327f, -0.958f, 1.100f, -0.350f, -1.550f, -0.616f, 0.358f, -0.192f, -0.777f, -0.657f, -0.272f, 0.703f},
            {0.350f, -0.277f, -0.192f, 1.100f, 0.049f, -1.511f, -0.541f, 0.320f, -0.197f, -0.727f, -0.855f, -0.024f, 0.519f},
            {0.375f, -0.251f, 0.107f, 0.980f, 0.134f, -1.501f, -0.501f, 0.301f, -0.200f, -0.701f, -0.902f, 0.077f, 0.424f},
            {0.400f, -0.217f, 0.113f, 0.804f, 0.187f, -1.441f, -0.448f, 0.278f, -0.196f, -0.678f, -0.933f, 0.089f, 0.348f},
            {0.425f, -0.108f, -0.097f, 0.431f, 0.132f, -1.232f, -0.279f, 0.205f, -0.184f, -0.605f, -0.992f, 0.123f, -0.023f},
            {0.450f, 0.031f, -0.422f, 0.014f, 0.036f, -0.914f, -0.063f, 0.113f, -0.169f, -0.513f, -0.739f, 0.138f, -0.659f},
            {0.475f, 0.150f, -0.754f, -0.316f, -0.070f, -0.542f, 0.122f, 0.034f, -0.156f, -0.434f, -0.370f, 0.112f, -0.922f},
            {0.500f, 0.200f, -0.938f, -0.488f, -0.050f, -0.317f, 0.200f, 0.000f, -0.150f, -0.400f, -0.251f, 0.100f, -0.963f},
            {0.525f, 0.221f, -0.958f, -0.547f, 0.001f, -0.311f, 0.218f, -0.005f, -0.153f, -0.397f, -0.199f, 0.107f, -0.974f},
            {0.550f, 0.275f, -0.927f, -0.631f, -0.020f, -0.381f, 0.266f, -0.019f, -0.159f, -0.391f, -0.043f, 0.123f, -0.991f},
            {0.575f, 0.350f, -0.888f, -0.748f, -0.048f, -0.468f, 0.332f, -0.038f, -0.169f, -0.381f, 0.219f, 0.144f, -0.965f},
            {0.600f, 0.433f, -0.854f, -0.885f, -0.061f, -0.557f, 0.404f, -0.058f, -0.179f, -0.371f, 0.518f, 0.156f, -0.841f},
            {0.625f, 0.511f, -0.840f, -1.024f, -0.039f, -0.632f, 0.472f, -0.078f, -0.189f, -0.361f, 0.735f, 0.153f, -0.660f},
            {0.650f, 0.570f, -0.795f, -1.100f, -0.116f, -0.685f, 0.524f, -0.093f, -0.196f, -0.354f, 0.844f, 0.145f, -0.517f},
            {0.675f, 0.599f, -0.731f, -1.100f, -0.255f, -0.710f, 0.549f, -0.100f, -0.200f, -0.350f, 0.881f, 0.140f, -0.453f},
            {0.700f, 0.573f, -0.730f, -1.068f, -0.153f, -0.781f, 0.517f, -0.089f, -0.198f, -0.360f, 0.889f, 0.120f, -0.442f},
            {0.725f, 0.479f, -0.651f, -0.865f, -0.015f, -0.982f, 0.403f, -0.048f, -0.191f, -0.393f, 0.919f, 0.017f, -0.395f},
            {0.750f, 0.342f, -0.497f, -0.530f, 0.056f, -1.229f, 0.236f, 0.011f, -0.182f, -0.442f, 0.920f, -0.347f, -0.183f},
            {0.775f, 0.189f, -0.330f, -0.155f, 0.123f, -1.464f, 0.050f, 0.076f, -0.171f, -0.497f, 0.119f, -0.879f, 0.462f},
            {0.800f, 0.046f, -0.188f, 0.206f, 0.148f, -1.660f, -0.123f, 0.137f, -0.160f, -0.548f, -0.400f, -0.709f, 0.581f},
            {0.825f, -0.059f, -0.086f, 0.469f, 0.170f, -1.796f, -0.250f, 0.182f, -0.153f, -0.585f, -0.522f, -0.623f, 0.582f},
            {0.850f, -0.100f, -0.053f, 0.575f, 0.168f, -1.847f, -0.300f, 0.200f, -0.150f, -0.600f, -0.550f, -0.600f, 0.580f},
            {0.875f, -0.111f, -0.041f, 0.550f, 0.192f, -1.833f, -0.311f, 0.204f, -0.148f, -0.607f, -0.513f, -0.622f, 0.592f},
            {0.900f, -0.139f, -0.049f, 0.507f, 0.191f, -1.796f, -0.339f, 0.213f, -0.142f, -0.626f, -0.413f, -0.671f, 0.616f},
            {0.925f, -0.175f, -0.063f, 0.449f, 0.189f, -1.746f, -0.375f, 0.225f, -0.135f, -0.650f, -0.268f, -0.724f, 0.635f},
            {0.950f, -0.211f, -0.079f, 0.387f, 0.190f, -1.696f, -0.411f, 0.237f, -0.128f, -0.674f, -0.118f, -0.760f, 0.639f},
            {0.975f, -0.239f, -0.102f, 0.351f, 0.165f, -1.656f, -0.439f, 0.246f, -0.122f, -0.693f, -0.004f, -0.774f, 0.633f},
            {1.000f, -0.250f, -0.090f, 0.312f, 0.206f, -1.651f, -0.450f, 0.250f, -0.120f, -0.700f, 0.040f, -0.777f, 0.628f}
    };

    /** The pose of each arm this frame (shoulder = the ModelPart's rotation, plus the elbow) and where the bat points. */
    static final class Model extends PlayerModel<HeathcliffNpc> {
        float rightElbow, leftElbow;
        final org.joml.Vector3f batDir = new org.joml.Vector3f(0, 1, 0);

        Model(ModelPart root) {
            super(root, false);
        }

        /** Applies a blend of two poses (k from a to b): the body's twist carries the shoulders round with it, as vanilla's swing. */
        void apply(float[] a, float[] b, float k) {
            apply(a, 0, b, 0, k);
        }

        /** As above, reading each pose from {@code ao}/{@code bo} on (the swing's rows start with their time). */
        void apply(float[] a, int ao, float[] b, int bo, float k) {
            float[] p = new float[12];
            for (int i = 0; i < 12; i++) p[i] = Mth.lerp(k, a[ao + i], b[bo + i]);
            float by = p[0];
            body.yRot = by;
            rightArm.x = -Mth.cos(by) * 5;
            rightArm.z = Mth.sin(by) * 5;
            leftArm.x = Mth.cos(by) * 5;
            leftArm.z = -Mth.sin(by) * 5;
            rightArm.xRot = p[1];
            rightArm.yRot = p[2] + by;
            rightArm.zRot = p[3];
            rightElbow = p[4];
            leftArm.xRot = p[5];
            leftArm.yRot = p[6] + by;
            leftArm.zRot = p[7];
            leftElbow = p[8];
            batDir.set(p[9], p[10], p[11]).normalize();
        }

        @Override
        public void setupAnim(HeathcliffNpc h, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(h, limb, limbAmount, age, headYaw, headPitch);
            switch (h.bodyPose()) {
                case HeathcliffNpc.POSE_READY -> apply(POSES[READY], POSES[READY], 0);
                case HeathcliffNpc.POSE_SWING -> {
                    // between ticks too (age's fraction is the partial tick), so the swing is smooth at any frame rate
                    float t = Mth.clamp((h.drawnSwingTicks() + (age - Mth.floor(age))) / (float) 10, 0, 1);
                    for (int i = 0; i < SWING.length - 1; i++) {
                        if (t <= SWING[i + 1][0]) {
                            float k = (t - SWING[i][0]) / (SWING[i + 1][0] - SWING[i][0]);
                            apply(SWING[i], 1, SWING[i + 1], 1, k);
                            break;
                        }
                    }
                }
                case HeathcliffNpc.POSE_DOWN -> {
                    apply(POSES[IDLE], POSES[IDLE], 0);
                    rightArm.xRot = 0.2f;
                    rightArm.yRot = 0;
                    rightArm.zRot = 0;
                    rightElbow = -0.1f;
                    leftArm.xRot = 0.1f;
                    leftElbow = -0.1f;
                    head.xRot = 0.6f;
                    batDir.set(0, 1, -0.3f).normalize();
                }
                default -> {
                    // the free left arm keeps vanilla's walking swing
                    float walk = leftArm.xRot;
                    apply(POSES[IDLE], POSES[IDLE], 0);
                    leftArm.xRot = walk;
                }
            }
            // the arms are drawn bent by the layer (the straight ones hidden)
            rightArm.visible = rightSleeve.visible = false;
            leftArm.visible = leftSleeve.visible = false;
            leftSleeve.copyFrom(leftArm);
            rightSleeve.copyFrom(rightArm);
            leftPants.copyFrom(leftLeg);
            rightPants.copyFrom(rightLeg);
            jacket.copyFrom(body);
            hat.copyFrom(head);
        }
    }

    /** Down: he falls over onto his side (as a death does), and rises again when Dante's clock turns him back. */
    @Override
    public void render(HeathcliffNpc h, float yaw, float partial, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        if (h.trapped()) return;    // shut in the Erlking's coffin
        super.render(h, yaw, partial, pose, buffers, light);
    }

    @Override
    protected void setupRotations(HeathcliffNpc h, PoseStack pose, float bob, float yaw, float partial, float scale) {
        super.setupRotations(h, pose, bob, yaw, partial, scale);
        float f = Mth.lerp(partial, h.fallenO, h.fallen);
        if (f > 0) {
            f = f * f * (3 - 2 * f);
            pose.mulPose(Axis.ZP.rotationDegrees(f * 90f));
        }
    }

    static final class Extras extends RenderLayer<HeathcliffNpc, PlayerModel<HeathcliffNpc>> {
        final PartsModel parts;

        Extras(RenderLayerParent<HeathcliffNpc, PlayerModel<HeathcliffNpc>> parent, PartsModel parts) {
            super(parent);
            this.parts = parts;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, HeathcliffNpc h, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            if (h.isInvisible()) return;
            Model m = (Model) getParentModel();
            int ov = LivingEntityRenderer.getOverlayCoords(h, 0);
            // the arms, bent at the elbow: skin, then the sleeve layer
            VertexConsumer skin = buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN));
            BentArms.render(pose, skin, m.rightArm, false, m.rightElbow, 0, 40, 16, 0, 0.5f, light, ov, -1, 64, 64);
            BentArms.render(pose, skin, m.rightArm, false, m.rightElbow, 0, 40, 32, 0.25f, 0.5f, light, ov, -1, 64, 64);
            BentArms.render(pose, skin, m.leftArm, true, m.leftElbow, 0, 32, 48, 0, 0.5f, light, ov, -1, 64, 64);
            BentArms.render(pose, skin, m.leftArm, true, m.leftElbow, 0, 48, 48, 0.25f, 0.5f, light, ov, -1, 64, 64);
            parts.render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS)), light, ov, -1);
            // the bat in his right hand
            DreamingMesh bat = DreamingMesh.named("heathcliff_bat", "none");
            if (bat == null) return;
            pose.pushPose();
            m.rightArm.translateAndRotate(pose);
            BentArms.forearm(pose, false, m.rightElbow, 0);
            BentArms.toHand(pose, false);
            // the mesh is y-up pixels: turned over into model space, then held out of the fist (its handle in the grip)
            // the mesh's barrel (+y) along batDir in model space: the shoulder's and the forearm's turn taken off it
            org.joml.Quaternionf arm = new org.joml.Quaternionf().rotationZYX(m.rightArm.zRot, m.rightArm.yRot, m.rightArm.xRot).rotateX(m.rightElbow);
            org.joml.Vector3f local = arm.conjugate(new org.joml.Quaternionf()).transform(new org.joml.Vector3f(m.batDir));
            pose.mulPose(new org.joml.Quaternionf().rotationTo(0, 1, 0, local.x, local.y, local.z));
            pose.translate(0, -1.0 / 16, 0);
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            bat.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GEAR)), light, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }
    }
}
