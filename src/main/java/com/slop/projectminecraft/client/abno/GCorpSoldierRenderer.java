package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.abno.GCorpSoldier;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A summoned Old G Corp. soldier, standing and fighting: the corpse model stood up; he climbs out of the ground at first. */
public class GCorpSoldierRenderer extends MobRenderer<GCorpSoldier, GCorpSoldierRenderer.Model> {
    public GCorpSoldierRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(new GCorpSoldierModel(ctx.bakeLayer(GCorpSoldierModel.LAYER))), 0.45f);
    }

    @Override
    public ResourceLocation getTextureLocation(GCorpSoldier s) {
        return GCorpSoldierModel.skin(s.variant());
    }

    @Override
    protected RenderType getRenderType(GCorpSoldier s, boolean bodyVisible, boolean translucent, boolean glowing) {
        return RenderType.entityCutoutNoCull(getTextureLocation(s));
    }

    @Override
    public void render(GCorpSoldier s, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        if (s.rising()) {
            // climbing out of the mud: up from two blocks under, slowing as he comes clear
            float k = Mth.clamp((s.tickCount + partial) / GCorpSoldier.RISE, 0, 1);
            pose.translate(0, -2.0 * (1 - k) * (1 - k), 0);
        }
        super.render(s, yaw, partial, pose, buffers, light);
        pose.popPose();
    }

    public static final class Model extends EntityModel<GCorpSoldier> {
        final GCorpSoldierModel m;

        Model(GCorpSoldierModel m) {
            this.m = m;
        }

        @Override
        public void setupAnim(GCorpSoldier s, float limb, float amount, float age, float yaw, float pitch) {
            m.standing(s.variant(), limb, amount, attackTime, yaw, pitch, age);
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
            m.renderStanding(pose, vc, light, overlay, color);
        }
    }
}
