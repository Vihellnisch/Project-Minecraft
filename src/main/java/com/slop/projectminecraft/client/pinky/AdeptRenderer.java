package com.slop.projectminecraft.client.pinky;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.pinky.Adept;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The four Heishou Adepts (models: tools/gen_adept_models.py; moves: {@link AdeptAnim}). */
public class AdeptRenderer extends MobRenderer<Adept, PlayerModel<Adept>> {
    static final ModelLayerLocation[] PARTS = new ModelLayerLocation[Adept.KINDS];
    static final ResourceLocation[] SKIN = new ResourceLocation[Adept.KINDS], SHEET = new ResourceLocation[Adept.KINDS];

    static {
        for (int i = 0; i < Adept.KINDS; i++) {
            String n = Adept.NAMES[i] + "_adept";
            PARTS[i] = new ModelLayerLocation(ProjectMinecraft.id(n), "parts");
            SKIN[i] = ProjectMinecraft.id("textures/entity/pinky/" + n + ".png");
            SHEET[i] = ProjectMinecraft.id("textures/entity/pinky/" + n + "_parts.png");
        }
    }

    static class Model extends PlayerModel<Adept> {
        final PartsModel[] parts = new PartsModel[Adept.KINDS];
        final AdeptAnim[] anims = new AdeptAnim[Adept.KINDS];
        AdeptAnim.Pose now = new AdeptAnim.Pose();

        Model(EntityRendererProvider.Context ctx) {
            super(ctx.bakeLayer(ModelLayers.PLAYER), false);
            for (int i = 0; i < Adept.KINDS; i++) {
                parts[i] = new PartsModel(Adept.NAMES[i] + "_adept", ctx.bakeLayer(PARTS[i]));
                anims[i] = new AdeptAnim(Adept.NAMES[i] + "_adept");
            }
        }

        void limb(ModelPart m, String n) {
            m.resetPose();
            Quaternionf q = now.rot.get(n);
            if (q != null) AdeptAnim.turn(m, q);
            Vector3f at = now.at.get(n);
            if (at != null) m.setPos(at.x, at.y, at.z);
        }

        @Override
        public void setupAnim(Adept a, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            limb(head, "head");
            limb(body, "body");
            limb(rightArm, "right_arm");
            limb(leftArm, "left_arm");
            limb(rightLeg, "right_leg");
            limb(leftLeg, "left_leg");
            if (a.state() == Adept.IDLE) {
                // breathing, and an eye on whoever it is
                float b = Mth.sin(age * 0.08f) * 0.025f;
                head.yRot += Mth.clamp(headYaw, -45, 45) * Mth.DEG_TO_RAD;
                head.xRot += Mth.clamp(headPitch, -25, 25) * Mth.DEG_TO_RAD + b * 0.6f;
                rightArm.xRot += b;
                leftArm.xRot -= b;
            }
            anims[a.kind()].apply(now, parts[a.kind()].all(), age, a.state() == Adept.IDLE ? Math.min(1, limbAmount) * 1.6f : 2f);
            hat.copyFrom(head);
            jacket.copyFrom(body);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            leftPants.copyFrom(leftLeg);
        }
    }

    public AdeptRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx), 0.5f);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, Adept a, float limb, float limbAmount, float partial, float age,
                               float headYaw, float headPitch) {
                if (a.isInvisible()) return;
                ((Model) getParentModel()).parts[a.kind()].render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SHEET[a.kind()])), light,
                        LivingEntityRenderer.getOverlayCoords(a, 0), -1);
            }
        });
    }

    /** The whole figure's turn and place (about the hips, in the model's own space: LivingEntityRenderer moves up into it after this). */
    @Override
    protected void scale(Adept a, PoseStack pose, float partial) {
        Model m = (Model) model;
        m.now = m.anims[a.kind()].pose(a, partial);
        super.scale(a, pose, partial);
        pose.translate(0, -1.501f, 0);
        pose.translate(m.now.pos.x / 16, (m.now.pos.y + 12) / 16, m.now.pos.z / 16);
        pose.mulPose(m.now.root);
        pose.translate(0, -12 / 16f, 0);
        pose.translate(0, 1.501f, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(Adept a) {
        return SKIN[a.kind()];
    }
}
