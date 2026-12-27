package com.slop.projectminecraft.client.pinky;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.mojang.math.Axis;
import com.slop.projectminecraft.client.middle.RicardoAnim;
import com.slop.projectminecraft.pinky.JiaQiu;
import com.slop.projectminecraft.pinky.JiaQiuScholar;
import com.slop.projectminecraft.pinky.MaoHare;
import com.slop.projectminecraft.pinky.Zilu;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Pinky on the client (tools/gen_pinky_models.py): the Mao hares (two looks; posed by what they're doing: crouched in the
 * grass, winding up, dashing, the counter stance, the leap), and the new teacher, who becomes Jia Qiu when the disguise drops.
 */
public final class PinkyRenderers {
    private PinkyRenderers() {}

    static final String[] HARES = {"mao_hare_a", "mao_hare_b"};
    public static final ModelLayerLocation[] HARE_PARTS = {layer(HARES[0]), layer(HARES[1])};
    public static final ModelLayerLocation SCHOLAR_PARTS = layer("jia_qiu_scholar"), QIU_PARTS = layer("jia_qiu"), ZILU_PARTS = layer("zilu");
    /** Jia Qiu stands a head over most (the disguise stoops it away). */
    public static final float QIU_SCALE = 1.1f;

    static ModelLayerLocation layer(String n) {
        return new ModelLayerLocation(ProjectMinecraft.id(n), "parts");
    }

    static ResourceLocation tex(String n) {
        return ProjectMinecraft.id("textures/entity/pinky/" + n + ".png");
    }

    /** Hanging cloth (hat streamers, sash tails) swinging back with the walk and stirring in the air. */
    static void sway(PartsModel m, String[] names, float limbAmount, float age, float amount) {
        for (int i = 0; i < names.length; i++) {
            if (!m.has(names[i])) continue;
            ModelPart c = m.part(names[i]);
            c.resetPose();
            c.xRot += Math.min(1f, limbAmount) * amount + 0.05f * Mth.sin(age * 0.08f - i * 0.9f);
            c.zRot += 0.05f * Mth.sin(age * 0.06f - i * 1.1f);
        }
    }

    static void set(ModelPart p, float x, float y, float z) {
        p.xRot = x;
        p.yRot = y;
        p.zRot = z;
    }

    // ------------------------------------------------------------------ the Mao hares

    static class HareModel extends PlayerModel<MaoHare> {
        HareModel(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(MaoHare h, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            int st = h.state();
            crouching = st == MaoHare.SHADOW || st == MaoHare.WINDUP;
            super.setupAnim(h, limb, limbAmount, age, headYaw, headPitch);
            float breath = Mth.sin(age * 0.09f) * 0.03f;
            switch (st) {
                case MaoHare.SHADOW -> {
                    // low in the grass, the blade held back along the leg
                    set(rightArm, 0.25f + breath, 0.1f, 0.15f);
                    set(leftArm, -0.55f + breath, 0.3f, -0.1f);
                }
                case MaoHare.WINDUP -> {
                    // coiled: the blade drawn back past the hip, the free hand out ahead
                    set(rightArm, 0.85f, 0.45f, 0.35f);
                    set(leftArm, -1.2f, -0.3f, 0f);
                    body.yRot = 0.45f;
                }
                case MaoHare.DASH -> {
                    // through and past: the cut swept across, leaning into the run
                    set(rightArm, -1.45f, -0.75f, 0f);
                    set(leftArm, 0.7f, 0f, -0.2f);
                    body.xRot = 0.3f;
                    body.yRot = -0.35f;
                }
                case MaoHare.COUNTER -> {
                    // the blade held across the body, the free hand braced on its back
                    set(rightArm, -1.3f, 0.85f, 0f);
                    set(leftArm, -1.15f, -0.55f, 0f);
                    head.xRot = 0.2f;
                }
                case MaoHare.LEAP -> {
                    // up, the blade raised two-handed over the head to come down crossing
                    set(rightArm, -2.85f, -0.25f, 0.2f);
                    set(leftArm, -2.85f, 0.25f, -0.2f);
                    body.xRot = -0.15f;
                }
                case MaoHare.FLEE -> {}
                default -> {
                    if (h.isAggressive() || h.getTarget() != null) {
                        // on guard, blade low and out ahead; thrust with the swing
                        float cut = Mth.sin(attackTime * Mth.PI);
                        set(rightArm, -0.55f - cut * 1.0f + breath, -0.15f - cut * 0.5f, 0f);
                        set(leftArm, -0.35f + breath, 0.25f, -0.1f);
                        body.yRot = -cut * 0.3f;
                    }
                }
            }
            if (body.xRot != 0f && !crouching) {
                float k = body.xRot / 0.5f;
                body.y = 3.2f * k;
                head.y = 4.2f * k;
                rightArm.y = leftArm.y = 2f + 3.2f * k;
                rightLeg.z = leftLeg.z = 0.1f + 3.9f * k;
                rightLeg.y = leftLeg.y = 12f + 0.2f * k;
            }
            hat.copyFrom(head);
            jacket.copyFrom(body);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            leftPants.copyFrom(leftLeg);
        }
    }

    public static class HareRenderer extends HumanoidMobRenderer<MaoHare, PlayerModel<MaoHare>> {
        static final ResourceLocation[] SKINS = {tex(HARES[0]), tex(HARES[1])}, PARTS = {tex(HARES[0] + "_parts"), tex(HARES[1] + "_parts")};
        static final String[] CLOTH = {"streamer_0", "streamer_1", "streamer_2", "streamer_3", "tatter_hip", "tabs"};

        public HareRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new HareModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
            PartsModel[] parts = {new PartsModel(HARES[0], ctx.bakeLayer(HARE_PARTS[0])), new PartsModel(HARES[1], ctx.bakeLayer(HARE_PARTS[1]))};
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, MaoHare h, float limb, float limbAmount, float partial, float age,
                                   float headYaw, float headPitch) {
                    if (h.isInvisible()) return;
                    int v = h.variant();
                    PartsModel m = parts[v];
                    int st = h.state();
                    sway(m, CLOTH, st == MaoHare.DASH || st == MaoHare.LEAP ? 1f : limbAmount, age, 0.45f);
                    m.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS[v])), light, LivingEntityRenderer.getOverlayCoords(h, 0), -1);
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(MaoHare h) {
            return SKINS[h.variant()];
        }
    }

    // ------------------------------------------------------------------ the teacher, and Jia Qiu

    static class ScholarModel extends PlayerModel<JiaQiuScholar> {
        ScholarModel(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(JiaQiuScholar s, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            crouching = false;
            super.setupAnim(s, limb, limbAmount, age, headYaw, headPitch);
            float breath = Mth.sin(age * 0.06f) * 0.025f;
            if (s.revealed()) {
                // the staff stood beside him in his right hand, the left at his back: he waits for them to begin
                set(rightArm, breath, 0f, 0.05f);
                set(leftArm, 0.45f + breath, 0.3f, 0.35f);
            } else if (limbAmount < 0.15f) {
                // a teacher's habit: hands clasped behind him
                set(rightArm, 0.5f + breath, -0.25f, -0.45f);
                set(leftArm, 0.5f + breath, 0.25f, 0.45f);
            }
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
        }
    }

    public static class ScholarRenderer extends HumanoidMobRenderer<JiaQiuScholar, PlayerModel<JiaQiuScholar>> {
        static final ResourceLocation SKIN = tex("jia_qiu_scholar"), PARTS = tex("jia_qiu_scholar_parts"), QIU_SKIN = tex("jia_qiu"),
                QIU = tex("jia_qiu_parts");
        static final String[] CLOTH = {"tail_1", "tail_2", "tail_3", "cord_0", "cord_1", "scarf_r", "scarf_l"};

        public ScholarRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new ScholarModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
            PartsModel robes = new PartsModel("jia_qiu_scholar", ctx.bakeLayer(SCHOLAR_PARTS)), qiu = new PartsModel("jia_qiu", ctx.bakeLayer(QIU_PARTS));
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, JiaQiuScholar s, float limb, float limbAmount, float partial,
                                   float age, float headYaw, float headPitch) {
                    if (s.isInvisible()) return;
                    boolean on = s.revealed();
                    PartsModel m = on ? qiu : robes;
                    if (on) sway(m, CLOTH, limbAmount, age, 0.3f);
                    m.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(on ? QIU : PARTS)), light,
                            LivingEntityRenderer.getOverlayCoords(s, 0), -1);
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(JiaQiuScholar s) {
            return s.revealed() ? QIU_SKIN : SKIN;
        }

        @Override
        protected void scale(JiaQiuScholar s, PoseStack pose, float partial) {
            if (s.revealed()) pose.scale(QIU_SCALE, QIU_SCALE, QIU_SCALE);
        }
    }

    // ------------------------------------------------------------------ Jia Qiu, the boss

    /** His body, posed by JiaQiuAnim (his moves, after his clips). */
    static class QiuModel extends PlayerModel<JiaQiu> {
        QiuModel(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(JiaQiu q, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            crouching = false;
            super.setupAnim(q, limb, limbAmount, age, headYaw, headPitch);
            float[] own = RicardoAnim.own(this), ready = RicardoAnim.eval(JiaQiuAnim.READY_ID, 0);
            // his stance: the staff slanted down in his right hand (the walk still in the legs), a slow breath
            float breath = Mth.sin(age * 0.06f) * 0.025f;
            for (int c : new int[]{RicardoAnim.RAX, RicardoAnim.RAY, RicardoAnim.RAZ, RicardoAnim.LAX, RicardoAnim.LAY, RicardoAnim.LAZ, RicardoAnim.LEAN,
                    RicardoAnim.WR})
                own[c] = Mth.lerp(limbAmount < 0.1f ? 1f : 0.8f, own[c], ready[c]);
            own[RicardoAnim.RAX] += breath;
            own[RicardoAnim.LAX] -= breath;
            q.shown = RicardoAnim.foldKnees(this, JiaQiuAnim.pose(q, age, own));
            RicardoAnim.apply(this, q.shown);
        }
    }

    public static class QiuRenderer extends HumanoidMobRenderer<JiaQiu, PlayerModel<JiaQiu>> {
        static final ResourceLocation SKIN = tex("jia_qiu"), PARTS = tex("jia_qiu_parts");
        static final String[] CLOTH = {"tail_1", "tail_2", "tail_3", "cord_0", "cord_1", "scarf_r", "scarf_l"};

        public QiuRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new QiuModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.6f);
            JiaQiuAnim.init();
            PartsModel parts = new PartsModel("jia_qiu", ctx.bakeLayer(QIU_PARTS));
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, JiaQiu q, float limb, float limbAmount, float partial, float age,
                                   float headYaw, float headPitch) {
                    if (q.isInvisible()) return;
                    float flare = JiaQiuAnim.flare(q, age);
                    sway(parts, CLOTH, Math.max(limbAmount, flare), age, 0.35f);
                    if (q.shown != null && parts.has("staff")) {
                        ModelPart st = parts.part("staff");
                        st.resetPose();
                        st.xRot = JiaQiuAnim.staff(q.shown);
                    }
                    // the coat: it hangs from his back and trails BEHIND him (+xRot swings its hem back), flaring out with his moves
                    // and with the walk; it hangs nearer plumb as he leans in, never above level behind him
                    for (String n : new String[]{"cape_1", "flap_r1", "flap_l1"}) if (parts.has(n)) parts.part(n).resetPose();
                    float lean = q.shown == null ? 0 : q.shown[RicardoAnim.LEAN];
                    float trail = Math.max(1.1f * flare, 0.3f * Math.min(1f, limbAmount));
                    if (parts.has("cape_1")) {
                        ModelPart c = parts.part("cape_1");
                        c.xRot = Mth.clamp(c.xRot + trail - 0.6f * Math.max(0, lean), -0.1f, 1.05f - lean);
                    }
                    if (flare > 0) {
                        if (parts.has("flap_r1")) parts.part("flap_r1").yRot += 0.5f * flare;
                        if (parts.has("flap_l1")) parts.part("flap_l1").yRot -= 0.5f * flare;
                    }
                    parts.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS)), light, LivingEntityRenderer.getOverlayCoords(q, 0), -1);
                }
            });
        }

        @Override
        protected void setupRotations(JiaQiu q, PoseStack pose, float bob, float yBodyRot, float partial, float scale) {
            float[] v = JiaQiuAnim.pose(q, q.tickCount + partial, q.shown);
            super.setupRotations(q, pose, bob, yBodyRot - v[RicardoAnim.YAW], partial, scale);
            boolean posed = q.anim() != JiaQiu.NONE || q.tickCount + partial - q.animAt < RicardoAnim.BLEND;
            pose.translate(0, v[RicardoAnim.RY] - (posed ? JiaQiuAnim.ground(v) * JiaQiu.SCALE : 0), -v[RicardoAnim.RZ]);
            if (v[RicardoAnim.PITCH] != 0) {
                pose.translate(0, 1.0f, 0);
                pose.mulPose(Axis.XP.rotationDegrees(-v[RicardoAnim.PITCH]));
                pose.translate(0, -1.0f, 0);
            }
        }

        @Override
        public ResourceLocation getTextureLocation(JiaQiu q) {
            return SKIN;
        }

        @Override
        protected void scale(JiaQiu q, PoseStack pose, float partial) {
            pose.scale(JiaQiu.SCALE, JiaQiu.SCALE, JiaQiu.SCALE);
        }
    }

    // ------------------------------------------------------------------ Zilu

    /** Zilu: her blade's dash cut and the three-cut combo, after the Mao Adept's clips. */
    static class ZiluModel extends PlayerModel<Zilu> {
        ZiluModel(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(Zilu z, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            int st = z.state();
            crouching = st == Zilu.WINDUP;
            super.setupAnim(z, limb, limbAmount, age, headYaw, headPitch);
            float breath = Mth.sin(age * 0.08f) * 0.03f, k = age - z.stateAt;
            switch (st) {
                case Zilu.WINDUP -> {
                    // low, the blade drawn back past the hip, the free hand out ahead
                    set(rightArm, 0.9f, 0.5f, 0.35f);
                    set(leftArm, -1.25f, -0.35f, 0f);
                    body.yRot = 0.5f;
                }
                case Zilu.DASH -> {
                    // through and past: the cut swept across, leaning into it
                    set(rightArm, -1.5f, -0.8f, 0f);
                    set(leftArm, 0.75f, 0f, -0.25f);
                    body.xRot = 0.3f;
                    body.yRot = -0.4f;
                }
                case Zilu.COMBO -> {
                    // three cuts: across, back across, and down from over the head
                    if (k < 7) {
                        float s = Mth.clamp((k - 1) / 3f, 0, 1);
                        set(rightArm, -1.4f, Mth.lerp(s, 0.9f, -0.9f), 0f);
                        body.yRot = Mth.lerp(s, 0.4f, -0.4f);
                    } else if (k < 13) {
                        float s = Mth.clamp((k - 7) / 3f, 0, 1);
                        set(rightArm, -1.6f, Mth.lerp(s, -0.9f, 0.8f), 0.2f);
                        body.yRot = Mth.lerp(s, -0.4f, 0.4f);
                    } else {
                        float s = Mth.clamp((k - 13) / 3f, 0, 1);
                        set(rightArm, Mth.lerp(s, -3.0f, -0.9f), 0f, 0.1f);
                        body.xRot = 0.3f * s;
                        body.yRot = 0;
                    }
                    set(leftArm, -0.6f + breath, 0.3f, -0.2f);
                }
                case Zilu.LEAVE -> {
                    set(rightArm, 0.2f, 0f, 0.1f);
                    set(leftArm, 0.2f, 0f, -0.1f);
                    head.xRot = 0.35f;
                }
                default -> {
                    // at his left, on guard: the blade low and ahead
                    float cut = Mth.sin(attackTime * Mth.PI);
                    set(rightArm, -0.5f - cut * 1.0f + breath, -0.15f - cut * 0.5f, 0f);
                    set(leftArm, -0.3f + breath, 0.25f, -0.1f);
                }
            }
            if (body.xRot != 0f && !crouching) {
                float kk = body.xRot / 0.5f;
                body.y = 3.2f * kk;
                head.y = 4.2f * kk;
                rightArm.y = leftArm.y = 2f + 3.2f * kk;
                rightLeg.z = leftLeg.z = 0.1f + 3.9f * kk;
                rightLeg.y = leftLeg.y = 12f + 0.2f * kk;
            }
            hat.copyFrom(head);
            jacket.copyFrom(body);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            leftPants.copyFrom(leftLeg);
        }
    }

    public static class ZiluRenderer extends HumanoidMobRenderer<Zilu, PlayerModel<Zilu>> {
        static final ResourceLocation SKIN = tex("zilu"), PARTS = tex("zilu_parts");
        static final String[] CLOTH = {"streamer_0", "streamer_1", "streamer_2", "streamer_3", "scarf_end", "tabs", "butcher_dangle"};

        public ZiluRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new ZiluModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
            PartsModel parts = new PartsModel("zilu", ctx.bakeLayer(ZILU_PARTS));
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, Zilu z, float limb, float limbAmount, float partial, float age,
                                   float headYaw, float headPitch) {
                    if (z.isInvisible()) return;
                    sway(parts, CLOTH, z.state() == Zilu.DASH ? 1f : limbAmount, age, 0.4f);
                    parts.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS)), light, LivingEntityRenderer.getOverlayCoords(z, 0), -1);
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(Zilu z) {
            return SKIN;
        }
    }
}
