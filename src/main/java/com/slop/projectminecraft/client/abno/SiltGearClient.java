package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.siltcurrent.Anchor;
import com.slop.projectminecraft.abno.siltcurrent.AnchorHook;
import com.slop.projectminecraft.abno.siltcurrent.SiltItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;

/**
 * Blind Obsession on the client: the anchor (its teal at full brightness while lit), the uniform and cap, the tubes on the back
 * (always glowing: they're lamps), the uniform's teal trim lit at full Charge, the thrown anchor on its chain, the display egg.
 */
public final class SiltGearClient {
    private SiltGearClient() {
    }

    public static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/blind_obsession.png");
    static final ResourceLocation GLOW_1 = ProjectMinecraft.id("textures/models/armor/blind_obsession_layer_1_glow.png"),
            GLOW_2 = ProjectMinecraft.id("textures/models/armor/blind_obsession_layer_2_glow.png");

    static boolean lit(ItemStack s) {
        var mc = Minecraft.getInstance();
        return mc.level != null && Anchor.glowing(s, mc.level);
    }

    /** The anchor, its teal drawn again at full brightness when lit (a slow pulse). */
    static void drawAnchor(PoseStack pose, MultiBufferSource buffers, int light, int overlay, boolean glow) {
        DreamingMesh mesh = DreamingMesh.named("blind_obsession", "none");
        if (mesh == null) return;
        mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay, null, 0);
        DreamingMesh g = DreamingMesh.named("blind_obsession_glow", "none");
        if (glow && g != null) g.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), LightTexture.FULL_BRIGHT, overlay, null, 0);
    }

    public static final class WeaponItem extends BlockEntityWithoutLevelRenderer {
        public WeaponItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            // out on its chain: not in the hand as well
            var mc = Minecraft.getInstance();
            boolean inHand = ctx.firstPerson() || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            if (inHand && mc.level != null && Anchor.thrown(stack, mc.level)) return;
            pose.pushPose();
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            drawAnchor(pose, buffers, light, overlay, lit(stack));
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the uniform

    static HumanoidModel<LivingEntity> suit, suitSlim, trousers;

    static void bake() {
        if (suit != null) return;
        var models = Minecraft.getInstance().getEntityModels();
        suit = new SiltSuitModel(models.bakeLayer(SiltSuitModel.LAYER));
        suitSlim = new SiltSuitModel(models.bakeLayer(SiltSuitModel.SLIM));
        trousers = new HumanoidModel<>(models.bakeLayer(ScorchedGearClient.TROUSERS));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static HumanoidModel<?> armorModel(LivingEntity entity, EquipmentSlot slot, HumanoidModel<?> original) {
        bake();
        boolean thin = entity instanceof AbstractClientPlayer pl && pl.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        var m = slot == EquipmentSlot.LEGS ? trousers : thin ? suitSlim : suit;
        ((HumanoidModel) original).copyPropertiesTo(m);
        m.setAllVisible(false);
        if (slot == EquipmentSlot.LEGS) m.body.visible = m.rightLeg.visible = m.leftLeg.visible = true;
        else if (slot == EquipmentSlot.HEAD) m.head.visible = true;
        else m.body.visible = m.rightArm.visible = m.leftArm.visible = true;
        return m;
    }

    /** At full Charge the uniform's teal (trim, cracks, the cap's band, the seams) lights up: its glow copy drawn over it, unlit by the dark. */
    public static final class GlowLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        public GlowLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !Anchor.glowing(p)) return;
            bake();
            boolean thin = p.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
            float pulse = 0.75f + 0.25f * Mth.sin((p.tickCount + partial) * 0.15f);
            int col = net.minecraft.util.FastColor.ARGB32.colorFromFloat(1f, pulse, pulse, pulse);
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS}) {
                ItemStack s = p.getItemBySlot(slot);
                if (!(s.is(SiltItems.CAP.get()) || s.is(SiltItems.COAT.get()) || s.is(SiltItems.TROUSERS.get()))) continue;
                HumanoidModel m = slot == EquipmentSlot.LEGS ? trousers : thin ? suitSlim : suit;
                getParentModel().copyPropertiesTo(m);
                m.setAllVisible(false);
                if (slot == EquipmentSlot.LEGS) m.body.visible = m.rightLeg.visible = m.leftLeg.visible = true;
                else if (slot == EquipmentSlot.HEAD) m.head.visible = true;
                else m.body.visible = m.rightArm.visible = m.leftArm.visible = true;
                m.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(slot == EquipmentSlot.LEGS ? GLOW_2 : GLOW_1)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, col);
            }
        }
    }

    // ------------------------------------------------------------------ the gift

    /** The tubes on the back: a fan of six, glowing (they're lamps), the dark ones cracked with light. */
    public static final class TubesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        public TubesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !FellGearClient.wears(p.getId(), SiltItems.GIFT.get())) return;
            DreamingMesh mesh = DreamingMesh.named("blind_obsession_gift", "none"), glow = DreamingMesh.named("blind_obsession_gift_glow", "none");
            if (mesh == null) return;
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            // body space: y down from the neck, the back at z +2 (the coat over it reaches z +2.6)
            pose.translate(0, 4.5f / 16f, 2.7f / 16f);
            pose.mulPose(Axis.XP.rotationDegrees(-8));
            pose.scale(1 / 16f, -1 / 16f, 1 / 16f);   // the mesh is y up
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY, null, 0);
            if (glow != null) glow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the tubes on its targets (the resonance)

    /** Tubes on entities (by id): when they began to grow, and when they broke (-1: whole). */
    record Tubes(long grew, long broke) {}

    static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<Tubes> TUBES = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
    /** How long broken stubs stay before they're gone (ticks). */
    static final int STUB_TICKS = 120, COUNT = 8;

    public static void tubes(int entity, byte state) {
        var mc = Minecraft.getInstance();
        long now = mc.level == null ? 0 : mc.level.getGameTime();
        if (state == com.slop.projectminecraft.network.SiltTubesPayload.GONE) TUBES.remove(entity);
        else if (state == com.slop.projectminecraft.network.SiltTubesPayload.GROWING) TUBES.put(entity, new Tubes(now, -1));
        else {
            Tubes t = TUBES.get(entity);
            TUBES.put(entity, new Tubes(t == null ? now - 40 : t.grew(), now));
        }
    }

    /**
     * The tubes grow out of them like an infection: eight, one after another, from all round the body, each
     * pushing out of the body and lengthening; broken, they're shattered stubs a while, then gone.
     */
    @net.neoforged.bus.api.SubscribeEvent
    public static void onRenderLiving(net.neoforged.neoforge.client.event.RenderLivingEvent.Post<?, ?> e) {
        if (TUBES.isEmpty()) return;
        LivingEntity v = e.getEntity();
        Tubes t = TUBES.get(v.getId());
        if (t == null) return;
        float now = v.level().getGameTime() + e.getPartialTick();
        boolean broken = t.broke() >= 0;
        if (broken && now - t.broke() > STUB_TICKS) {
            TUBES.remove(v.getId());
            return;
        }
        String id = broken ? "blind_obsession_tube_broken" : "blind_obsession_tube";
        DreamingMesh mesh = DreamingMesh.named(id, "none"), glow = DreamingMesh.named(id + "_glow", "none");
        if (mesh == null) return;
        PoseStack pose = e.getPoseStack();
        var vc = e.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(TEX));
        float by = Mth.rotLerp(e.getPartialTick(), v.yBodyRotO, v.yBodyRot);
        float w = v.getBbWidth(), h = v.getBbHeight();
        float k = Mth.clamp(w * 1.6f, 0.85f, 2.6f) / 16f;
        java.util.Random r = new java.util.Random(v.getId() * 7919L);
        for (int i = 0; i < COUNT; i++) {
            // where it bursts out: anywhere round the body from the hips up, spread evenly (an infection, all over), out and up
            float ang = i * (360f / COUNT) + (r.nextFloat() - 0.5f) * 30f, hf = 0.35f + r.nextFloat() * 0.6f, tilt = 20 + r.nextFloat() * 40,
                    len = 0.9f + r.nextFloat() * 0.6f;
            float g = broken ? 1 : Mth.clamp((now - t.grew() - i * 3.5f) / 12f, 0, 1);
            if (g <= 0) continue;
            g = 1 - (1 - g) * (1 - g);
            float a = ang * Mth.DEG_TO_RAD;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180f - by));
            pose.translate(Mth.sin(a) * w * 0.42f, h * hf, Mth.cos(a) * w * 0.42f);
            pose.mulPose(Axis.YP.rotationDegrees(ang));
            pose.mulPose(Axis.XP.rotationDegrees(90 - tilt));
            pose.scale(k * (0.5f + 0.5f * g), k * len * g, k * (0.5f + 0.5f * g));
            pose.translate(0, -0.6f, 0);   // pushing out of the body
            mesh.render(pose, vc, e.getPackedLight(), OverlayTexture.NO_OVERLAY, null, 0);
            if (glow != null) glow.render(pose, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onLoggedOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
        TUBES.clear();
    }

    // ------------------------------------------------------------------ the thrown anchor

    /** The anchor in flight, flukes first, on a chain back to the thrower's hand. */
    public static final class HookRenderer extends EntityRenderer<AnchorHook> {
        public HookRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
        }

        @Override
        public ResourceLocation getTextureLocation(AnchorHook e) {
            return TEX;
        }

        @Override
        public void render(AnchorHook e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            Vec3 at = e.getPosition(partial);
            var owner = e.getOwner();
            Vec3 hand = at;
            if (owner instanceof LivingEntity o) {
                float by = Mth.lerp(partial, o.yBodyRotO, o.yBodyRot) * Mth.DEG_TO_RAD;
                hand = o.getPosition(partial).add(0, o.getBbHeight() * 0.62, 0).add(-Mth.cos(by) * 0.38, 0, -Mth.sin(by) * 0.38);
            }
            Vec3 d = hand.subtract(at);
            // the anchor: flukes leading (its +y, away from the thrower), the crown at the hook
            pose.pushPose();
            if (d.lengthSqr() > 1e-4) {
                Vec3 n = d.normalize();
                double h = Math.sqrt(n.x * n.x + n.z * n.z);
                pose.mulPose(Axis.YP.rotation((float) Math.atan2(n.x, n.z)));
                pose.mulPose(Axis.XP.rotation((float) Math.atan2(-h, -n.y)));
            }
            float k = 0.7f / 16f;
            pose.scale(k, k, k);
            pose.translate(-8, -34, -8);   // the crown (anchor scale 1.35, gripped 6 under the stock)
            drawAnchor(pose, buffers, light, OverlayTexture.NO_OVERLAY, owner instanceof LivingEntity o && Anchor.glowing(o));
            pose.popPose();
            // the chain: links of it all the way back, each turned along it
            double len = d.length();
            if (len > 0.3) {
                Vec3 n = d.normalize();
                float ry = (float) Math.atan2(n.x, n.z), rx = (float) Math.acos(Mth.clamp(n.y, -1, 1));
                var br = Minecraft.getInstance().getBlockRenderer();
                int links = (int) (len / 0.4);
                for (int i = 1; i <= links; i++) {
                    Vec3 q = d.scale(i / (double) links * (len - 0.2) / len);
                    pose.pushPose();
                    pose.translate(q.x, q.y, q.z);
                    pose.mulPose(Axis.YP.rotation(ry));
                    pose.mulPose(Axis.XP.rotation(rx));
                    pose.mulPose(Axis.YP.rotationDegrees(i % 2 == 0 ? 0 : 90));
                    pose.scale(0.7f, 0.42f, 0.7f);
                    pose.translate(-0.5, -0.5, -0.5);
                    br.renderSingleBlock(Blocks.CHAIN.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }
            }
            super.render(e, yaw, partial, pose, buffers, light);
        }

        @Override
        public boolean shouldRender(AnchorHook e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
            return true;
        }
    }

    // ------------------------------------------------------------------ the display figure

    /** Its display: its egg in miniature, a block tall (as Der Fluchschuetze's and Der Freischuetz's display eggs are). */
    static void drawFigure(PoseStack pose, MultiBufferSource buffers, int light, float yRot, float time) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - yRot));
        float k = 0.031f;
        pose.scale(k, k, k);
        SiltcurrentRenderer.drawEgg(pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    public static final class DisplayRenderer implements BlockEntityRenderer<SiltItems.DisplayEntity> {
        public DisplayRenderer(BlockEntityRendererProvider.Context ctx) {
        }

        @Override
        public void render(SiltItems.DisplayEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            float yRot = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot();
            float time = ((be.getLevel() != null ? be.getLevel().getGameTime() : 0) + partial + (be.getBlockPos().asLong() & 63)) / 20f;
            drawFigure(pose, buffers, light, yRot, time);
        }
    }

    public static final class DisplayItem extends BlockEntityWithoutLevelRenderer {
        public DisplayItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            Minecraft mc = Minecraft.getInstance();
            mc.getBlockRenderer().renderSingleBlock(SiltItems.DISPLAY.get().defaultBlockState(), pose, buffers, light, overlay,
                    net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
            drawFigure(pose, buffers, light, 180f, (mc.level != null ? mc.level.getGameTime() : 0) / 20f);
        }
    }
}
