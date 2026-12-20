package com.slop.projectminecraft.client.middle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.middle.MiddleSibling;
import com.slop.projectminecraft.middle.Ricardo;
import net.minecraft.util.Mth;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/** Ricardo and the Little Brothers (tools/gen_middle.py): their skins at twice the usual resolution, their parts over them. */
public final class MiddleRenderers {
    private MiddleRenderers() {}

    public static final ModelLayerLocation RICARDO_PARTS = new ModelLayerLocation(ProjectMinecraft.id("ricardo"), "parts"),
            SIBLING_A_PARTS = new ModelLayerLocation(ProjectMinecraft.id("sibling_a"), "parts"),
            SIBLING_B_PARTS = new ModelLayerLocation(ProjectMinecraft.id("sibling_b"), "parts");

    static ResourceLocation tex(String n) {
        return ProjectMinecraft.id("textures/entity/middle/" + n + ".png");
    }

    /**
     * Big Brother Ricardo: the coat swaying off his shoulders as he moves, his tattoos burning purple when he means it (drawn
     * again full-bright over him, as bright as his glow).
     */
    public static class RicardoRenderer extends HumanoidMobRenderer<Ricardo, PlayerModel<Ricardo>> {
        static final ResourceLocation SKIN = tex("ricardo"), PARTS = tex("ricardo_parts"), GLOW = tex("ricardo_glow");

        public RicardoRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new RicardoModel(ctx.bakeLayer(com.slop.projectminecraft.client.thumb.ThumbRenderers.KNEED)), 0.6f);
            PartsModel parts = new PartsModel("ricardo", ctx.bakeLayer(RICARDO_PARTS));
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, Ricardo r, float limb, float limbAmount, float partial, float age,
                                   float headYaw, float headPitch) {
                    if (r.isInvisible()) return;
                    PlayerModel<Ricardo> m = getParentModel();
                    MiddleClient.sway(parts, Math.max(limbAmount, flare(r, age)), age);
                    parts.render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS)), light, LivingEntityRenderer.getOverlayCoords(r, 0), -1);
                    float g = Math.max(r.glow(), MiddleClient.tourGlow);
                    if (g > 0.01f) {
                        int c = (int) (g * 255);
                        m.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, c, c, c));
                    }
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(Ricardo r) {
            return SKIN;
        }

        @Override
        protected void scale(Ricardo r, PoseStack pose, float partial) {
            pose.scale(Ricardo.SCALE, Ricardo.SCALE, Ricardo.SCALE);
        }

        @Override
        protected void setupRotations(Ricardo r, PoseStack pose, float bob, float yBodyRot, float partial, float scale) {
            float[] v = RicardoAnim.pose(r, r.tickCount + partial, r.shown);
            super.setupRotations(r, pose, bob, yBodyRot - v[RicardoAnim.YAW], partial, scale);
            boolean posed = r.anim() != Ricardo.NONE || r.tickCount + partial - r.animAt < RicardoAnim.BLEND;
            pose.translate(0, v[RicardoAnim.RY] - (posed ? RicardoAnim.drop(v) : 0), -v[RicardoAnim.RZ]);
            if (v[RicardoAnim.PITCH] != 0) {
                float mid = 1.0f * Ricardo.SCALE;
                pose.translate(0, mid, 0);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-v[RicardoAnim.PITCH]));
                pose.translate(0, -mid, 0);
            }
        }

        /** How hard the coat flies out: spinning, flipping, leaping. */
        static float flare(Ricardo r, float age) {
            if (r.anim() == Ricardo.NONE) return 0;
            float[] a = RicardoAnim.pose(r, age, null), b = RicardoAnim.pose(r, age - 1, null);
            float spin = Math.abs(a[RicardoAnim.YAW] - b[RicardoAnim.YAW]) + Math.abs(a[RicardoAnim.PITCH] - b[RicardoAnim.PITCH]);
            return Math.min(1.0f, spin / 45f + Math.max(0, a[RicardoAnim.RY]) * 1.2f + Math.max(0, a[RicardoAnim.RZ] - b[RicardoAnim.RZ]) * 3f);
        }
    }

    /**
     * A Little Brother's poses: fists up by his face on guard (Ready to Write); the Book held out in his left hand, his right
     * writing in it.
     */
    static class SiblingModel extends PlayerModel<MiddleSibling> {
        SiblingModel(net.minecraft.client.model.geom.ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(MiddleSibling s, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(s, limb, limbAmount, age, headYaw, headPitch);
            if (s.state() == MiddleSibling.GUARD) {
                float bob = net.minecraft.util.Mth.sin(age * 0.5f) * 0.05f;
                rightArm.xRot = -1.75f + bob;
                rightArm.yRot = -0.55f;
                rightArm.zRot = 0.1f;
                leftArm.xRot = -1.9f - bob;
                leftArm.yRot = 0.6f;
                leftArm.zRot = -0.1f;
            } else if (s.state() == MiddleSibling.WRITING) {
                leftArm.xRot = -0.95f;
                leftArm.yRot = 0.35f;
                leftArm.zRot = 0f;
                rightArm.xRot = -1.05f + net.minecraft.util.Mth.sin(age * 0.9f) * 0.08f;
                rightArm.yRot = -0.45f + net.minecraft.util.Mth.cos(age * 0.7f) * 0.06f;
                rightArm.zRot = 0f;
                head.xRot = Math.max(head.xRot, 0.25f);
            } else return;
            hat.copyFrom(head);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
        }
    }

    /**
     * Ricardo's entrance poses: diving with his fist down; crouched in the crater, fist in the ground, other arm flung out; up
     * and pointing at you.
     */
    static class RicardoModel extends PlayerModel<Ricardo> {
        RicardoModel(net.minecraft.client.model.geom.ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(Ricardo r, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            crouching = false;
            super.setupAnim(r, limb, limbAmount, age, headYaw, headPitch);
            float[] v = RicardoAnim.pose(r, age, RicardoAnim.own(this));
            if (r.anim() == Ricardo.THREAT) {
                // his pointing arm follows your face once it's up
                float w = RicardoAnim.smooth((age - r.animAt - 10) / 4f);
                v[RicardoAnim.RAX] += w * head.xRot;
                v[RicardoAnim.RAY] += w * (head.yRot - 0.1f);
            }
            if (r.anim() == Ricardo.CHARGE && age - r.animAt < 35) {
                // the power shaking through him
                float j = 0.04f * Mth.sin(age * 2.3f);
                v[RicardoAnim.RAX] += j;
                v[RicardoAnim.LAX] -= j;
                v[RicardoAnim.HZ] += j * 0.5f;
            }
            r.shown = v;
            RicardoAnim.apply(this, v);
        }
    }

    /** A Little Brother: his look by variant; his tattoos burn brighter for every Vengeance Tattoo. */
    public static class SiblingRenderer extends HumanoidMobRenderer<MiddleSibling, PlayerModel<MiddleSibling>> {
        static final ResourceLocation[] SKINS = {tex("sibling_a"), tex("sibling_b")}, PARTS = {tex("sibling_a_parts"), tex("sibling_b_parts")},
                GLOWS = {tex("sibling_a_glow"), tex("sibling_b_glow")};

        public SiblingRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new SiblingModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
            PartsModel[] parts = {new PartsModel("sibling_a", ctx.bakeLayer(SIBLING_A_PARTS)), new PartsModel("sibling_b", ctx.bakeLayer(SIBLING_B_PARTS))};
            addLayer(new Parts(this, parts));
        }

        @Override
        public ResourceLocation getTextureLocation(MiddleSibling s) {
            return SKINS[s.variant()];
        }

        static final class Parts extends RenderLayer<MiddleSibling, PlayerModel<MiddleSibling>> {
            final PartsModel[] parts;

            Parts(RenderLayerParent<MiddleSibling, PlayerModel<MiddleSibling>> parent, PartsModel[] parts) {
                super(parent);
                this.parts = parts;
            }

            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, MiddleSibling s, float limb, float limbAmount, float partial, float age,
                               float headYaw, float headPitch) {
                if (s.isInvisible()) return;
                int v = s.variant();
                parts[v].render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS[v])), light, LivingEntityRenderer.getOverlayCoords(s, 0), -1);
                float g = Math.max(s.vengeance() / (float) MiddleSibling.MAX_VENGEANCE * (0.75f + 0.25f * net.minecraft.util.Mth.sin(age * 0.2f)), MiddleClient.tourGlow);
                if (g > 0.01f) {
                    int c = (int) (Math.min(1f, g) * 255);
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GLOWS[v])), 0xF000F0, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, c, c, c));
                }
            }
        }
    }
}
