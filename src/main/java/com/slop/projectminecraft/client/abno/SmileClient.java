package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.mountain.MountainItems;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/**
 * Smile on the client (tools/gen_mountain_gear.py): the hammer (its mesh in the item box, the grip at the centre, the head up;
 * its mouth opens wide through a swing), the suit ({@link SmileSuitModel}, the trousers on Fourth Match Flame's legs), the gift (a
 * white melted face over the right eye) and the display figure (it in miniature, curled up and breathing).
 */
public final class SmileClient {
    private SmileClient() {
    }

    public static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/smile.png");
    /** The swing of whoever is being drawn now (set as each player is rendered), for the hammer's mouth in third person. */
    public static float swing;

    static boolean open(ItemDisplayContext ctx) {
        float s;
        if (ctx.firstPerson()) {
            var p = Minecraft.getInstance().player;
            s = p == null ? 0 : p.getAttackAnim(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        } else s = swing;
        return s > 0.08f && s < 0.85f;
    }

    public static final class WeaponItem extends BlockEntityWithoutLevelRenderer {
        public WeaponItem() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            boolean thirdOrFirst = ctx.firstPerson() || ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            DreamingMesh mesh = DreamingMesh.named(thirdOrFirst && open(ctx) ? "smile_weapon_open" : "smile_weapon", "none");
            if (mesh == null) return;
            pose.pushPose();
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay, null, 0);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the suit

    static net.minecraft.client.model.HumanoidModel<net.minecraft.world.entity.LivingEntity> suit, suitSlim, trousers;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static net.minecraft.client.model.HumanoidModel<?> armorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.entity.EquipmentSlot slot,
                                                                     net.minecraft.client.model.HumanoidModel<?> original) {
        var models = Minecraft.getInstance().getEntityModels();
        if (suit == null) {
            suit = new SmileSuitModel(models.bakeLayer(SmileSuitModel.LAYER));
            suitSlim = new SmileSuitModel(models.bakeLayer(SmileSuitModel.SLIM));
            trousers = new net.minecraft.client.model.HumanoidModel<>(models.bakeLayer(ScorchedGearClient.TROUSERS));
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

    /** The gift worn: a white melted face over the right eye, a little askew. */
    public static final class MaskLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        public MaskLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
            if (p.isInvisible() || !FellGearClient.wears(p.getId(), MountainItems.GIFT.get())) return;
            DreamingMesh mesh = DreamingMesh.named("smile_gift", "none");
            if (mesh == null) return;
            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            // head space: y down, the face at z -4; the right eye 2 px to the right of centre, 4.5 px up
            pose.translate(-1.9f / 16f, -4.4f / 16f, -4.05f / 16f);
            pose.mulPose(Axis.ZP.rotationDegrees(-9));
            pose.scale(1 / 16f, -1 / 16f, 1 / 16f);   // the mesh is y up, head space y down
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ the display figure

    static void drawFigure(PoseStack pose, MultiBufferSource buffers, int light, float yRot, float time) {
        DreamingMesh mesh = DreamingMesh.named("mountain_0", "mountain");
        if (mesh == null) return;
        pose.pushPose();
        pose.translate(0.5, 2 / 16f, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - yRot));
        float k = 0.14f / 16f;
        pose.scale(k, k, k);
        mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(MountainRenderer.TEXTURE)), light, OverlayTexture.NO_OVERLAY, "idle", time);
        pose.popPose();
    }

    public static final class DisplayRenderer implements BlockEntityRenderer<MountainItems.DisplayEntity> {
        public DisplayRenderer(BlockEntityRendererProvider.Context ctx) {
        }

        @Override
        public void render(MountainItems.DisplayEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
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
            mc.getBlockRenderer().renderSingleBlock(MountainItems.DISPLAY.get().defaultBlockState(), pose, buffers, light, overlay,
                    net.neoforged.neoforge.client.model.data.ModelData.EMPTY, null);
            drawFigure(pose, buffers, light, 180f, (mc.level != null ? mc.level.getGameTime() : 0) / 20f);
        }
    }
}
