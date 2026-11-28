package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.EggBlockEntity;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.slop.projectminecraft.client.abno.FreischutzRenderer.*;

/**
 * Der Freischütz's egg: a core of shadow with tongues of black flame bursting up and out of it (built like his hair, the
 * tips thinning to smoke, swaying), a small blue cape trimmed gold thrown round it, a pool of mist under it, and the blue
 * four-pointed star on its front, glowing. Drawn from his own sheet; the gem glows through his eye sheet. The gem faces the
 * block's facing.
 */
public class FreischutzEggRenderer implements BlockEntityRenderer<EggBlockEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("freischutz_egg"), "main");

    final ModelPart root;
    final List<ModelPart> tongues = new ArrayList<>();
    final List<Float> tongueRoll = new ArrayList<>();
    final ModelPart gem;

    public FreischutzEggRenderer(ModelPart root) {
        this.root = root;
        for (int i = 0; root.hasChild("tongue" + i); i++) {
            ModelPart t = root.getChild("tongue" + i);
            tongues.add(t);
            tongueRoll.add(t.zRot);
        }
        gem = root.getChild("gem");
    }

    public FreischutzEggRenderer(BlockEntityRendererProvider.Context ctx) {
        this(ctx.bakeLayer(LAYER));
    }

    /** One tongue of flame at angle {@code phi} round the egg (0 = the front), {@code r} out from the middle, leaning outward. */
    static void tongue(PartDefinition root, int n, float phi, float r, float y, float lean, float h, float w, float curl) {
        CubeListBuilder c = CubeListBuilder.create();
        float top = 0;
        for (int i = 0; i < 3; i++) {
            float seg = h * (i == 0 ? 0.42f : i == 1 ? 0.33f : 0.25f), sw = w * (1 - 0.3f * i), off = curl * (i * i) / 4f * 1.5f;
            c.texOffs(HAIR_U + i * 24, HAIR_V + (n % 3) * 14).addBox(off - sw / 2, top - seg, -sw / 2 - i * 0.2f, sw, seg + 0.6f, sw);
            top -= seg;
        }
        root.addOrReplaceChild("tongue" + n, c, PartPose.offsetAndRotation(-r * Mth.sin(phi), y, -r * Mth.cos(phi), lean, phi, curl * 0.05f));
    }

    /** Two of the star's points, up and down: each narrowing in steps to a sharp tip. */
    static CubeListBuilder points() {
        CubeListBuilder c = CubeListBuilder.create();
        float[][] steps = {{1.5f, 1.4f, 0.5f}, {1.0f, 1.3f, 0.42f}, {0.55f, 1.2f, 0.32f}, {0.25f, 0.8f, 0.2f}};
        float at = 1.0f;
        for (float[] st : steps) {
            c.texOffs(GEM_U, GEM_V).addBox(-st[0] / 2, at, -st[2], st[0], st[1], st[2] * 2);
            c.texOffs(GEM_U, GEM_V).addBox(-st[0] / 2, -at - st[1], -st[2], st[0], st[1], st[2] * 2);
            at += st[1];
        }
        return c;
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // the core of shadow and the mist it sits in
        root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(BLACK_U, BLACK_V).addBox(-4.5f, 21, -4.5f, 9, 3, 9)
                .texOffs(BLACK_U, BLACK_V).addBox(-5.5f, 14, -5, 11, 7, 10)
                .texOffs(BLACK_U, BLACK_V).addBox(-5, 9, -4.5f, 10, 5, 9)
                .texOffs(BLACK_U, BLACK_V).addBox(-3.5f, 6, -3.5f, 7, 3, 7)
                .texOffs(MIST_U, MIST_V).addBox(-8, 23.4f, -8, 16, 0.6f, 16), PartPose.ZERO);
        // the flames: a crown rising from the top, a ring leaning out from the middle, a low ring sprawling sideways (none in
        // front of the gem)
        Random rnd = new Random(69);
        int n = 0;
        float[][] crown = {{0.3f, 1.0f, 13}, {2.4f, 1.2f, 12}, {4.4f, 1.2f, 12.5f}, {1.4f, 2.6f, 11}, {3.4f, 2.6f, 10.5f}, {5.4f, 2.6f, 11}};
        for (float[] t : crown) tongue(root, n++, t[0], t[1], 7.5f, 0.15f + t[1] * 0.08f, t[2], 3.6f, rnd.nextFloat() * 2 - 1);
        for (float phi : new float[]{0.75f, 1.5f, 2.3f, 3.14f, 3.95f, 4.75f, 5.5f})
            tongue(root, n++, phi + (rnd.nextFloat() - 0.5f) * 0.2f, 4.2f, 11.5f, 0.55f + rnd.nextFloat() * 0.15f, 9 + rnd.nextFloat() * 1.8f, 3.3f, rnd.nextFloat() * 2 - 1);
        for (float phi : new float[]{0.95f, 1.8f, 2.7f, 3.6f, 4.5f, 5.35f})
            tongue(root, n++, phi + (rnd.nextFloat() - 0.5f) * 0.2f, 5.0f, 18, 0.75f + rnd.nextFloat() * 0.15f, 5.5f + rnd.nextFloat() * 1.5f, 3.0f, rnd.nextFloat() * 2 - 1);
        tongue(root, n++, 0.62f, 5.2f, 21, 0.8f, 4.5f, 2.6f, 0.6f);
        tongue(root, n, -0.62f, 5.2f, 21, 0.8f, 4.5f, 2.6f, -0.6f);
        // the small cape, thrown round its back and over its right side, the front edge and hem gold
        root.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(BLUE_U, BLUE_V).addBox(-6.0f, 12, 5.0f, 12, 8, 1)
                .texOffs(BLUE_U, BLUE_V).addBox(-6.9f, 12, -2.6f, 1, 8, 8.6f)
                .texOffs(BLUE_U, BLUE_V).addBox(-6.9f, 12, -3.6f, 3.4f, 8, 1)
                .texOffs(GOLD_U, GOLD_V).addBox(-3.7f, 11.6f, -3.75f, 0.6f, 8.9f, 0.4f)
                .texOffs(GOLDH_U, GOLDH_V).addBox(-6.1f, 20, 4.95f, 12.2f, 0.5f, 1.1f)
                .texOffs(GOLDH_U, GOLDH_V).addBox(-7.0f, 20, -3.7f, 1.2f, 0.5f, 9.8f)
                .texOffs(GOLDH_U, GOLDH_V).addBox(-7.0f, 20, -3.7f, 3.9f, 0.5f, 1.2f)
                .texOffs(GOLDH_U, GOLDH_V).addBox(-7.0f, 11.6f, -3.7f, 13.1f, 0.4f, 9.8f), PartPose.rotation(0, 0.35f, 0));
        // the gem: a four-pointed star (a diamond and its two long points) on a dark mount, on the front
        PartDefinition g = root.addOrReplaceChild("gem", points().texOffs(BLACK_U, BLACK_V).addBox(-2.0f, -2.0f, 0.3f, 4.0f, 4.0f, 1.0f),
                PartPose.offset(0, 14.5f, -5.6f));
        g.addOrReplaceChild("across", points(), PartPose.rotation(0, 0, Mth.HALF_PI));
        g.addOrReplaceChild("diamond", CubeListBuilder.create().texOffs(GEM_U, GEM_V).addBox(-1.5f, -1.5f, -0.6f, 3.0f, 3.0f, 1.2f),
                PartPose.rotation(0, 0, Mth.PI / 4));
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void render(EggBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float t = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partial;
        BlockState s = be.getBlockState();
        Direction face = s.hasProperty(LCorpBlocks.Facing.FACING) ? s.getValue(LCorpBlocks.Facing.FACING) : Direction.NORTH;
        draw(pose, buffers, light, overlay, face, t);
    }

    void draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay, Direction face, float t) {
        for (int i = 0; i < tongues.size(); i++) tongues.get(i).zRot = tongueRoll.get(i) + Mth.sin(t * 0.09f + i * 1.3f) * 0.06f;
        float pulse = 1 + Mth.sin(t * 0.12f) * 0.06f;
        gem.xScale = gem.yScale = pulse;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - face.toYRot()));
        // drawn at 0.72 size: about a block and a quarter with its flames
        pose.scale(-0.72f, -0.72f, 0.72f);
        pose.translate(0, -1.501, 0);
        root.render(pose, buffers.getBuffer(RenderType.entityTranslucent(SKIN)), light, overlay);
        int a = (int) (255 * (0.8f + 0.2f * Mth.sin(t * 0.12f)));
        root.render(pose, buffers.getBuffer(RenderType.eyes(EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, net.minecraft.util.FastColor.ARGB32.color(255, a, a, a));
        pose.popPose();
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(EggBlockEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(1);
    }

    /** The egg as an item (both eggs): the same model, facing you. */
    public static final class Item extends BlockEntityWithoutLevelRenderer {
        private FreischutzEggRenderer egg;

        public Item() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (egg == null) egg = new FreischutzEggRenderer(Minecraft.getInstance().getEntityModels().bakeLayer(LAYER));
            float t = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            egg.draw(pose, buffers, light, overlay, Direction.NORTH, t);
        }
    }
}
