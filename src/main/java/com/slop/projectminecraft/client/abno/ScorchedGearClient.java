package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.scorched.FourthMatchCannon;
import com.slop.projectminecraft.abno.scorched.ScorchedItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/**
 * Fourth Match Flame on the client (tools/gen_scorched_gear.py): the cannon (its mesh in the 16-unit item box, the muzzle toward
 * -z; it kicks back when you fire), the gift (a lit match held in the teeth, its flame flickering) and her display figure (her in
 * miniature on a charred pedestal, idling, the match alight). The suit uses Ecstasy's plate model with its own textures.
 */
public final class ScorchedGearClient {
    private ScorchedGearClient() {
    }

    public static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/fourth_match.png");
    /** Where the gift's match head sits in its mesh (head px), for its flame. */
    static final float GIFT_TIP_Y = 0.2f, GIFT_TIP_Z = -5.6f;

    static float kick() {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        float t = p.level().getGameTime() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true) - FourthMatchCannon.lastShotClient;
        if (t < 0 || t > 20) return 0;
        return t < 1 ? t : (float) Math.exp(-(t - 1) * 0.35f);
    }

    public static final class CannonItem extends BlockEntityWithoutLevelRenderer {
        public CannonItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            // the match drawn out of it (Strike the Match): the burning blade instead
            if (com.slop.projectminecraft.abno.scorched.MatchStrike.active(stack) && ctx != ItemDisplayContext.GUI) {
                pose.pushPose();
                pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
                MatchStrikeClient.renderBlade(stack, pose, buffers, light, overlay, ctx.firstPerson());
                pose.popPose();
                return;
            }
            DreamingMesh mesh = DreamingMesh.named("fourth_match_cannon");
            if (mesh == null) return;
            pose.pushPose();
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            float k = ctx.firstPerson() ? kick() : 0;
            if (k > 0) {
                // the shot: it slams back toward the shoulder and the muzzle lifts
                pose.translate(8, 8, 8 + 2.2f * k);
                pose.mulPose(Axis.XP.rotationDegrees(9f * k));
                pose.translate(-8, -8, -8);
            }
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay, null, 0);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the suit

    public static final net.minecraft.client.model.geom.ModelLayerLocation TROUSERS = new net.minecraft.client.model.geom.ModelLayerLocation(ProjectMinecraft.id("fourth_match_trousers"), "main");

    static net.minecraft.client.model.geom.builders.CubeListBuilder cube(int u, int v, float x, float y, float z, int w, int h, int d, float grow) {
        return net.minecraft.client.model.geom.builders.CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new net.minecraft.client.model.geom.builders.CubeDeformation(grow));
    }

    /** The trousers: plain black on the legs' shell, black shoes. */
    public static net.minecraft.client.model.geom.builders.LayerDefinition createTrousers() {
        var mesh = PlayerModel.createMesh(new net.minecraft.client.model.geom.builders.CubeDeformation(0.24f), false);
        var root = mesh.getRoot();
        for (String leg : new String[]{"right_leg", "left_leg"})
            root.getChild(leg).addOrReplaceChild("shoe", cube(0, 32, -2, 10, -3, 4, 2, 5, 0.3f), net.minecraft.client.model.geom.PartPose.ZERO);
        return net.minecraft.client.model.geom.builders.LayerDefinition.create(mesh, 64, 64);
    }

    static net.minecraft.client.model.HumanoidModel<net.minecraft.world.entity.LivingEntity> suit, suitSlim, trousers;

    /** The suit piece's model (the coat: {@link FourthMatchSuitModel}; the trousers: the legs' shell and shoes), posed like the vanilla one it replaces. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static net.minecraft.client.model.HumanoidModel<?> armorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.entity.EquipmentSlot slot,
                                                                     net.minecraft.client.model.HumanoidModel<?> original) {
        var models = Minecraft.getInstance().getEntityModels();
        if (suit == null) {
            suit = new FourthMatchSuitModel(models.bakeLayer(FourthMatchSuitModel.LAYER));
            suitSlim = new FourthMatchSuitModel(models.bakeLayer(FourthMatchSuitModel.SLIM));
            trousers = new net.minecraft.client.model.HumanoidModel<>(models.bakeLayer(TROUSERS));
        }
        boolean thin = entity instanceof AbstractClientPlayer pl && pl.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        var m = slot == net.minecraft.world.entity.EquipmentSlot.LEGS ? trousers : thin ? suitSlim : suit;
        ((net.minecraft.client.model.HumanoidModel) original).copyPropertiesTo(m);
        m.setAllVisible(false);
        if (slot == net.minecraft.world.entity.EquipmentSlot.LEGS) m.body.visible = m.rightLeg.visible = m.leftLeg.visible = true;
        else m.body.visible = m.rightArm.visible = m.leftArm.visible = true;
        return m;
    }

    // ------------------------------------------------------------------ the gift

    /** The gift worn: a match held in the teeth, sticking out a little down and to one side, its head alight. */
    public static final class MatchLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        public MatchLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !FellGearClient.wears(p.getId(), ScorchedItems.GIFT.get())) return;
            DreamingMesh mesh = DreamingMesh.named("fourth_match_gift");
            if (mesh == null) return;
            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            // head space: y down, the face at z -4; the mouth 2 px above the chin, a little off centre
            pose.translate(1.2f / 16f, -1.6f / 16f, -4.0f / 16f);
            pose.mulPose(Axis.XP.rotationDegrees(-14));
            pose.mulPose(Axis.YP.rotationDegrees(16));
            pose.pushPose();
            pose.scale(1 / 16f, -1 / 16f, 1 / 16f);   // the mesh is y up, head space y down
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
            // its flame, standing up from the head (a card, both sides)
            pose.translate(0, -GIFT_TIP_Y / 16f, GIFT_TIP_Z / 16f);
            pose.mulPose(Axis.XP.rotationDegrees(14));
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            float flick = 1f + 0.18f * Mth.sin(age * 0.9f) + 0.1f * Mth.sin(age * 2.3f);
            ScorchedGirlRenderer.flame(pose, buffers.getBuffer(RenderType.eyes(ScorchedGirlRenderer.FLAME)), 0.06f, 0.16f * flick);
            pose.mulPose(Axis.YP.rotationDegrees(90));
            ScorchedGirlRenderer.flame(pose, buffers.getBuffer(RenderType.eyes(ScorchedGirlRenderer.FLAME)), 0.06f, 0.16f * flick);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the display figure

    static void drawFigure(PoseStack pose, MultiBufferSource buffers, int light, float yRot, float time) {
        DreamingMesh mesh = DreamingMesh.named("scorched_girl_1", "scorched_girl");
        if (mesh == null) return;
        pose.pushPose();
        pose.translate(0.5, 2 / 16f, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - yRot));
        float k = 0.42f / 16f;
        pose.scale(k, k, k);
        mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ScorchedGirlRenderer.TEXTURE)), light, OverlayTexture.NO_OVERLAY, "idle", time);
        pose.translate(ScorchedGirlRenderer.FX, ScorchedGirlRenderer.FY, ScorchedGirlRenderer.FZ);
        pose.mulPose(Axis.YP.rotationDegrees(yRot - 180f));
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        float flick = 1f + 0.15f * Mth.sin(time * 18f) + 0.08f * Mth.sin(time * 46f);
        ScorchedGirlRenderer.flame(pose, buffers.getBuffer(RenderType.eyes(ScorchedGirlRenderer.FLAME)), 2.2f * 0.7f, 2.2f * 1.3f * flick);
        pose.popPose();
    }

    public static final class DisplayRenderer implements BlockEntityRenderer<ScorchedItems.DisplayEntity> {
        public DisplayRenderer(BlockEntityRendererProvider.Context ctx) {
        }

        @Override
        public void render(ScorchedItems.DisplayEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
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
            mc.getBlockRenderer().renderSingleBlock(ScorchedItems.DISPLAY.get().defaultBlockState(), pose, buffers, light, overlay,
                    net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
            drawFigure(pose, buffers, light, 180f, (mc.level != null ? mc.level.getGameTime() : 0) / 20f);
        }
    }
}
