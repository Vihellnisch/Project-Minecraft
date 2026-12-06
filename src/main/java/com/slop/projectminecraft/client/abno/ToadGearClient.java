package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.toad.ToadItems;
import com.slop.projectminecraft.abno.toad.WailingFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import static com.slop.projectminecraft.client.abno.ToadDeathFx.cube;
import static com.slop.projectminecraft.client.abno.ToadDeathFx.quadTri;
import static com.slop.projectminecraft.client.abno.ToadDeathFx.ring;
import static com.slop.projectminecraft.client.abno.ToadDeathFx.rnd;
import static com.slop.projectminecraft.client.abno.ToadDeathFx.v;

/**
 * Cavernous Wailing on the client: the maul (its resin always lit), the suit and crown, the suit's resin and eyes glowing, the
 * Melted Eyeball worn under the right eye, and the two bursts (WailingFx; see FxRenderer).
 */
public final class ToadGearClient {
    private ToadGearClient() {
    }

    public static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/cavernous_wailing.png");
    static final ResourceLocation GLOW_1 = ProjectMinecraft.id("textures/models/armor/cavernous_wailing_layer_1_glow.png"),
            GLOW_2 = ProjectMinecraft.id("textures/models/armor/cavernous_wailing_layer_2_glow.png");

    static void draw(String id, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        DreamingMesh mesh = DreamingMesh.named(id, "none");
        if (mesh == null) return;
        mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay, null, 0);
        DreamingMesh g = DreamingMesh.named(id + "_glow", "none");
        if (g != null) g.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), LightTexture.FULL_BRIGHT, overlay, null, 0);
    }

    public static final class WeaponItem extends BlockEntityWithoutLevelRenderer {
        public WeaponItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            draw("cavernous_wailing", pose, buffers, light, overlay);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the suit

    static HumanoidModel<LivingEntity> suit, suitSlim, trousers;

    static void bake() {
        if (suit != null) return;
        var models = Minecraft.getInstance().getEntityModels();
        suit = new ToadSuitModel(models.bakeLayer(ToadSuitModel.LAYER));
        suitSlim = new ToadSuitModel(models.bakeLayer(ToadSuitModel.SLIM));
        trousers = new HumanoidModel<>(models.bakeLayer(ScorchedGearClient.TROUSERS));
    }

    static boolean slim(LivingEntity e) {
        return e instanceof AbstractClientPlayer pl && pl.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
    }

    static void show(HumanoidModel<?> m, EquipmentSlot slot) {
        m.setAllVisible(false);
        if (slot == EquipmentSlot.LEGS) m.body.visible = m.rightLeg.visible = m.leftLeg.visible = true;
        else if (slot == EquipmentSlot.HEAD) m.head.visible = true;
        else if (slot == EquipmentSlot.FEET) m.rightLeg.visible = m.leftLeg.visible = true;
        else m.body.visible = m.rightArm.visible = m.leftArm.visible = true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static HumanoidModel<?> armorModel(LivingEntity entity, EquipmentSlot slot, HumanoidModel<?> original) {
        bake();
        var m = slot == EquipmentSlot.LEGS ? trousers : slim(entity) ? suitSlim : suit;
        ((HumanoidModel) original).copyPropertiesTo(m);
        show(m, slot);
        return m;
    }

    static boolean piece(ItemStack s) {
        return s.is(ToadItems.CROWN.get()) || s.is(ToadItems.SUIT.get()) || s.is(ToadItems.LEGGINGS.get()) || s.is(ToadItems.BOOTS.get());
    }

    /** The suit's resin and the eyes in its rock glow (always: the resin does), a slow sob of a pulse. */
    public static final class GlowLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        public GlowLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible()) return;
            boolean any = false;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                any |= piece(p.getItemBySlot(slot));
            if (!any) return;
            bake();
            float pulse = 0.8f + 0.2f * Mth.sin((p.tickCount + partial) * 0.1f);
            int col = net.minecraft.util.FastColor.ARGB32.colorFromFloat(1f, pulse, pulse, pulse);
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                if (!piece(p.getItemBySlot(slot))) continue;
                HumanoidModel m = slot == EquipmentSlot.LEGS ? trousers : slim(p) ? suitSlim : suit;
                getParentModel().copyPropertiesTo(m);
                show(m, slot);
                m.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(slot == EquipmentSlot.LEGS ? GLOW_2 : GLOW_1)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, col);
            }
        }
    }

    // ------------------------------------------------------------------ the gift

    /** The gift worn: a little melted eye stuck under your right eye, running down the cheek. */
    public static final class GiftLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        public GiftLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !FellGearClient.wears(p.getId(), ToadItems.MELTED_EYEBALL.get())) return;
            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            // head space: y down from the neck, the face at z -4; the right eye at x -2..-1, y -4..-3
            pose.translate(-2.4f / 16f, -2.5f / 16f, -4.15f / 16f);
            pose.scale(1 / 16f, -1 / 16f, 1 / 16f);   // the mesh is y up
            draw("cavernous_wailing_gift", pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the bursts

    /**
     * The two bursts, as limbus-archive.com shows them (SkillViewEGO_2060611 Hong Lu's, _2100611 Sinclair's). Both: a lump of resin
     * swallows its target and rounds into a glossy dark-blue bubble (white highlight streaks), a black eye with a thin yellow slit
     * opening in it. Hong Lu's: the bubble waits on what you hit until your second blow bursts it, shards of resin, a blue blast
     * and rings of light. Sinclair's: the bubble sinks into a glowing ring at the feet, then blasts outward in a starburst of dark spines round a
     * blue glow.
     */
    public static final class FxRenderer extends EntityRenderer<WailingFx> {
        public FxRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public ResourceLocation getTextureLocation(WailingFx e) {
            return TEX;
        }

        @Override
        public boolean shouldRender(WailingFx e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
            return true;
        }

        @Override
        public void render(WailingFx e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = e.tickCount + partial;
            Entity on = e.on();
            float h = on == null ? 1.8f : on.getBbHeight();
            Quaternionf cam = entityRenderDispatcher.cameraOrientation();
            if (e.kind() == WailingFx.BLOB) hongLu(pose, buffers, cam, t, e.burstAt(), h, e.size());
            else sinclair(pose, buffers, cam, t, h);
        }

        /** Hong Lu's: the bubble on what you hit, waiting; your second blow bursts it: shards of resin, a blue blast and rings. */
        static void hongLu(PoseStack pose, MultiBufferSource buffers, Quaternionf cam, float t, int burst, float h, float size) {
            float cy = h * 0.5f, r = Math.max(0.8f, size * 0.75f + 0.25f);
            if (burst < 0) {
                bubble(pose, buffers, cam, t, cy, r, Float.MAX_VALUE);
                return;
            }
            float s = t - burst;
            if (s < 1.5f) bubble(pose, buffers, cam, Math.max(t, 9), cy, r * (1 + s * 0.15f), Float.MAX_VALUE);   // struck: it bulges
            splash(pose, buffers, s, cy, r * 1.6f, 1.0f);
            blast(pose, buffers, cam, s, cy, r * 2.2f, false);
        }

        /** Sinclair's: the bubble round you, sinking into a ring at your feet, then the starburst of dark spines. */
        static void sinclair(PoseStack pose, MultiBufferSource buffers, Quaternionf cam, float t, float h) {
            float b = WailingFx.BURST_AT, sink = 14;
            float cy = h * 0.5f, r = 1.45f;
            if (t < sink) bubble(pose, buffers, cam, t, cy, r, sink + 4);
            else if (t < b) {
                // it collapses into a glowing ring round your feet
                float f = (t - sink) / (b - sink);
                float rr = r * (1 - f * 0.8f);
                VertexConsumer dq = buffers.getBuffer(RenderType.debugQuads());
                sphere(pose.last().pose(), dq, 0, Mth.lerp(f, cy, 0.25f), 0, rr, 0.08f, 0.14f, 0.5f, 0.6f * (1 - f * 0.5f));
                ring(pose.last().pose(), dq, 0, 0.08f, 0, 0.5f + 0.4f * f, 0.12f, 0.45f, 0.75f, 1f, 0.9f * f);
            }
            if (t >= b) blast(pose, buffers, cam, t - b, 0.9f, WailingFx.SLAM_R * 0.75f, true);
        }

        /**
         * The bubble: a wobbling lump of resin rounding into a glossy dark-blue ball round (0, cy, 0), white streaks of light on it,
         * and in it, toward you, a black eye opening, a thin yellow slit across it. Gone at {@code end}.
         */
        static void bubble(PoseStack pose, MultiBufferSource buffers, Quaternionf cam, float t, float cy, float r, float end) {
            float g = Mth.clamp(t / 4f, 0, 1);
            g = 1 - (1 - g) * (1 - g);
            float wob = (1 - Mth.clamp((t - 2) / 4f, 0, 1)) * 0.18f;   // lumpy while it swallows, then round
            float rad = r * (0.3f + 0.7f * g) * (1 + 0.03f * Mth.sin(t * 2.3f)) * (1 + Math.max(0, t - (end - 2)) * 0.06f);
            VertexConsumer dq = buffers.getBuffer(RenderType.debugQuads());
            Matrix4f m = pose.last().pose();
            sphere(m, dq, 0, cy, 0, rad * (1 + wob), rad * (1 - wob * 0.6f), 0.08f, 0.13f, 0.5f, 0.62f);
            pose.pushPose();
            ToadDeathFx.face(pose, cam, cy, rad + 0.04f);
            Matrix4f em = pose.last().pose();
            // the glossy streaks: an arc of light along its top-left rim, a long one down its right, a few spots
            arc(em, dq, rad * 0.8f, rad * 0.09f, 95, 175, 0.95f, 0.97f, 1f, 0.95f * g);
            arc(em, dq, rad * 0.84f, rad * 0.06f, 300, 350, 0.95f, 0.97f, 1f, 0.85f * g);
            disc(em, dq, 0.001f, rad * 0.07f, 1, 1, 1, g, 1, 1, 1, g, rad * 0.55f, rad * 0.55f);
            disc(em, dq, 0.001f, rad * 0.05f, 1, 1, 1, g, 1, 1, 1, g, -rad * 0.62f, -rad * 0.5f);
            // the eye: a black oval low in it, its yellow slit opening
            float open = Mth.clamp((t - 4) / 4f, 0, 1);
            if (open > 0) {
                pose.pushPose();
                pose.translate(0, -rad * 0.22f, 0.003f);
                pose.mulPose(Axis.ZP.rotationDegrees(-6));
                pose.scale(1, 0.5f, 1);
                Matrix4f oe = pose.last().pose();
                disc(oe, dq, 0, rad * 0.5f, 0.01f, 0.01f, 0.03f, 1f, 0.02f, 0.02f, 0.06f, 1f, 0, 0);
                pose.scale(1, 0.14f * open, 1);
                disc(pose.last().pose(), dq, 0.002f, rad * 0.4f, 1f, 0.92f, 0.2f, 1f, 0.95f, 0.8f, 0.1f, 1f, 0, 0);
                pose.popPose();
            }
            pose.popPose();
        }

        /** The blast: a blue glow and a glowing ring; Sinclair's also a starburst of dark spines all round it. */
        static void blast(PoseStack pose, MultiBufferSource buffers, Quaternionf cam, float s, float cy, float reach, boolean spines) {
            float life = WailingFx.LIFE - WailingFx.BURST_AT;
            float grow = Mth.clamp(s / 4f, 0, 1), fade = 1 - Mth.clamp((s - life * 0.5f) / (life * 0.5f), 0, 1);
            grow = 1 - (1 - grow) * (1 - grow);
            VertexConsumer dq = buffers.getBuffer(RenderType.debugQuads());
            Matrix4f m = pose.last().pose();
            for (int k = 0; k < 2; k++) {
                float u = s - k * 3;
                if (u < 0) continue;
                float rr = (0.6f + reach * 0.6f * Mth.clamp(u / 8f, 0, 1));
                ring(m, dq, 0, cy * 0.6f + k * 0.004f, 0, rr, 0.14f, 0.55f, 0.82f, 1f, 0.9f * fade * (1 - k * 0.3f));
            }
            pose.pushPose();
            ToadDeathFx.face(pose, cam, cy, 1.2f);
            Matrix4f b = pose.last().pose();
            if (spines) {
                for (int i = 0; i < 28; i++) {
                    float a = i / 28f * Mth.TWO_PI + rnd(i, 41) * 0.2f, l = (reach * 0.55f + reach * 0.45f * rnd(i, 42)) * grow, w = 0.32f + 0.2f * rnd(i, 43);
                    float c = Mth.cos(a), sn = Mth.sin(a);
                    if (sn < 0) l *= 0.6f;   // shorter into the ground
                    quadTri(b, dq, -sn * w, c * w, sn * w, -c * w, c * l, sn * l, 0.04f, 0.06f, 0.2f, 0.95f * fade);
                    quadTri(b, dq, -sn * w * 0.4f, c * w * 0.4f, sn * w * 0.4f, -c * w * 0.4f, c * l * 0.7f, sn * l * 0.7f, 0.12f, 0.22f, 0.6f, 0.9f * fade);
                }
            }
            disc(b, dq, 0.01f, (spines ? 1.6f : 1.3f) * reach * 0.35f * (0.4f + 0.6f * grow), 0.55f, 0.75f, 1f, 0.85f * fade, 0.15f, 0.3f, 1f, 0, 0, 0);
            disc(b, dq, 0.012f, reach * 0.14f * (0.4f + 0.6f * grow), 0.85f, 0.93f, 1f, 0.9f * fade, 0.4f, 0.6f, 1f, 0.4f * fade, 0, 0);
            pose.popPose();
            splash(pose, buffers, s, cy, reach * 0.8f, spines ? 1.3f : 1.1f);
        }

        /** An arc of light along a circle (degrees, counter-clockwise from the right), tapering at its ends. */
        static void arc(Matrix4f m, VertexConsumer vc, float rad, float w, float from, float to, float r, float g, float b, float a) {
            int n = 12;
            for (int i = 0; i < n; i++) {
                float p = (from + (to - from) * i / n) * Mth.DEG_TO_RAD, q = (from + (to - from) * (i + 1) / n) * Mth.DEG_TO_RAD;
                float wp = w * Mth.sin(Mth.PI * i / n), wq = w * Mth.sin(Mth.PI * (i + 1) / n);
                float cp = Mth.cos(p), sp = Mth.sin(p), cq = Mth.cos(q), sq = Mth.sin(q);
                for (int side = 0; side < 2; side++) {
                    float[][] c = {{cp * (rad - wp), sp * (rad - wp)}, {cq * (rad - wq), sq * (rad - wq)}, {cq * (rad + wq), sq * (rad + wq)}, {cp * (rad + wp), sp * (rad + wp)}};
                    for (int k = 0; k < 4; k++) {
                        float[] pt = c[side == 0 ? k : 3 - k];
                        v(m, vc, pt[0], pt[1], 0.002f, r, g, b, a);
                    }
                }
            }
        }

        /** A disc facing you at (x, y): its centre one colour, its rim another. */
        static void disc(Matrix4f m, VertexConsumer vc, float z, float rad, float r0, float g0, float b0, float a0, float r1, float g1, float b1, float a1, float x, float y) {
            int n = 20;
            for (int i = 0; i < n; i++) {
                float p = i / (float) n * Mth.TWO_PI, q = (i + 1) / (float) n * Mth.TWO_PI;
                for (int side = 0; side < 2; side++) {
                    float pa = side == 0 ? p : q, pb = side == 0 ? q : p;
                    v(m, vc, x, y, z, r0, g0, b0, a0);
                    v(m, vc, x + Mth.cos(pa) * rad, y + Mth.sin(pa) * rad, z, r1, g1, b1, a1);
                    v(m, vc, x + Mth.cos(pb) * rad, y + Mth.sin(pb) * rad, z, r1, g1, b1, a1);
                    v(m, vc, x, y, z, r0, g0, b0, a0);
                }
            }
        }

        /** Resin bursting: glowing blobs flying out and falling, spikes of light, fading. */
        static void splash(PoseStack pose, MultiBufferSource buffers, float s, float mid, float reach, float big) {
            if (s > 14) return;
            Matrix4f m = pose.last().pose();
            VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
            float f = Mth.clamp(s / 10f, 0, 1), out = 1 - (1 - f) * (1 - f) * (1 - f), fade = 1 - Mth.clamp((s - 5f) / 9f, 0, 1);
            for (int i = 0; i < 30; i++) {
                float dx = rnd(i, 1) * 2 - 1, dy = rnd(i, 2) * 0.9f - 0.1f, dz = rnd(i, 3) * 2 - 1;
                float len = Mth.sqrt(dx * dx + dy * dy + dz * dz) + 1e-4f, dist = (0.3f + reach * rnd(i, 4)) * out;
                float y = mid + dy / len * dist - 1.6f * Math.max(0, f - 0.3f) * Math.max(0, f - 0.3f) * 4;
                float sz = (0.08f + 0.16f * rnd(i, 5)) * big * Mth.clamp(s / 1.5f, 0, 1) * (0.5f + 0.5f * fade);
                cube(m, vc, dx / len * dist, Math.max(0.06f, y), dz / len * dist, sz * 1.6f, 0.12f, 0.24f, 0.85f, 0.35f * fade);
                cube(m, vc, dx / len * dist, Math.max(0.06f, y), dz / len * dist, sz, 0.3f, 0.55f, 1f, 0.9f * fade);
            }
        }

        /** A soft sphere (latitude bands), both faces. */
        static void sphere(Matrix4f m, VertexConsumer vc, float cx, float cy, float cz, float r, float red, float g, float b, float a) {
            sphere(m, vc, cx, cy, cz, r, r, red, g, b, a);
        }

        static void sphere(Matrix4f m, VertexConsumer vc, float cx, float cy, float cz, float r, float ry, float red, float g, float b, float a) {
            int la = 10, lo = 20;
            for (int i = 0; i < la; i++) {
                float p0 = -Mth.HALF_PI + i / (float) la * Mth.PI, p1 = -Mth.HALF_PI + (i + 1) / (float) la * Mth.PI;
                for (int j = 0; j < lo; j++) {
                    float q0 = j / (float) lo * Mth.TWO_PI, q1 = (j + 1) / (float) lo * Mth.TWO_PI;
                    float[][] c = {pt(p0, q0), pt(p0, q1), pt(p1, q1), pt(p1, q0)};
                    for (int side = 0; side < 2; side++)
                        for (int k = 0; k < 4; k++) {
                            float[] q = c[side == 0 ? k : 3 - k];
                            v(m, vc, cx + q[0] * r, cy + q[1] * ry, cz + q[2] * r, red, g, b, a);
                        }
                }
            }
        }

        static float[] pt(float p, float q) {
            return new float[]{Mth.cos(p) * Mth.cos(q), Mth.sin(p), Mth.cos(p) * Mth.sin(q)};
        }
    }
}
