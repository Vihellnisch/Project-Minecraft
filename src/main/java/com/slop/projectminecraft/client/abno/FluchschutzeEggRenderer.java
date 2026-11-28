package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.warzone.WarzoneBlocks;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * Der Fluchschütze's egg, as Limbus draws it (its "egg" sprite): a burnt-out core of ember wrapped in shreds of his torn
 * black cloak, a sheaf of crimson flames bursting up and out of it (his own head's fire, the same flames), the blue
 * four-pointed star set low on its front, a scorched pouch in the mud at its foot and pale smoke lumped round it. The star
 * faces the block's facing.
 */
public class FluchschutzeEggRenderer implements BlockEntityRenderer<WarzoneBlocks.FellEggEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("fluchschutze_egg"), "main");
    static final ResourceLocation SKIN = ProjectMinecraft.id("textures/entity/fluchschutze/fluchschutze_egg.png");
    static final int CORE_U = 0, CORE_V = 0, CLOAK_U = 0, CLOAK_V = 40, GEM_U = 96, GEM_V = 0, MOUNT_U = 96, MOUNT_V = 8,
            POUCH_U = 96, POUCH_V = 16, SMOKE_U = 96, SMOKE_V = 28;

    /** One flame of the sheaf: where it roots (px, model space, -z the front), radius, height, how far it leans back, its tilt to the side, brightness, timing. */
    record Flame(float x, float y, float z, float radius, float height, float lean, float tilt, float heat, float phase) {
    }

    static final Flame[] FLAMES = {
            new Flame(0.0f, 15.0f, 0.6f, 7.4f, 18.0f, 2.5f, 0.05f, 0.95f, 0.0f),   // the crown
            new Flame(0.5f, 15.0f, 3.2f, 6.4f, 16.0f, 4.0f, -0.1f, 0.8f, 2.7f),    // behind it
            new Flame(-4.2f, 16.0f, 0.4f, 5.8f, 15.0f, 2.0f, -0.55f, 0.92f, 1.3f), // leaning out left
            new Flame(4.2f, 16.0f, 0.6f, 5.6f, 14.0f, 2.0f, 0.5f, 0.9f, 4.1f),     // and right
            new Flame(-6.0f, 19.5f, -0.6f, 4.4f, 10.5f, 1.2f, -1.0f, 0.85f, 3.3f), // low left, sprawling
            new Flame(5.8f, 20.0f, 1.0f, 4.2f, 9.5f, 1.2f, 0.95f, 0.85f, 5.5f),    // low right
            new Flame(-3.2f, 16.5f, 3.4f, 4.8f, 13.0f, 3.5f, -0.7f, 0.78f, 3.9f),  // back left
            new Flame(3.4f, 16.5f, 3.4f, 4.8f, 12.0f, 3.5f, 0.7f, 0.78f, 1.7f),    // back right
            new Flame(-1.6f, 18.0f, -3.0f, 4.0f, 10.0f, 0.8f, -0.25f, 1.0f, 0.8f), // in front, over the star
            new Flame(0.6f, 16.0f, -0.8f, 4.4f, 14.0f, 1.5f, 0.1f, 1.0f, 2.0f)};   // the hot heart

    /**
     * One hard-edged shard of flame (the sprite's look): a flat blade of the sheet's BLADES row standing out of the core,
     * facing outward; where it roots (px), which way round it stands, how far it leans out, its twist, size, which of
     * the six it shows, brightness, timing.
     */
    record Blade(float x, float y, float z, float yaw, float tilt, float twist, float height, float width, int variant, float heat, float phase) {
    }

    static final Blade[] BLADES = buildBlades();

    static Blade[] buildBlades() {
        java.util.Random r = new java.util.Random(8630);
        java.util.List<Blade> out = new java.util.ArrayList<>();
        int n = 20;
        for (int i = 0; i < n; i++) {
            float yaw = i / (float) n * Mth.TWO_PI + (r.nextFloat() - 0.5f) * 0.3f;
            boolean low = i % 3 == 0;
            // keep the low ones off the star (the front is yaw 0: -z)
            float front = Math.abs(Mth.wrapDegrees(yaw * Mth.RAD_TO_DEG));
            if (low && front < 40) low = false;
            float rad = low ? 5.0f : 2.5f + r.nextFloat() * 2.5f;
            float y = low ? 20.0f : 13.0f + r.nextFloat() * 4.0f;
            float tilt = low ? 0.95f + r.nextFloat() * 0.35f : 0.25f + r.nextFloat() * 0.55f;
            float h = low ? 9 + r.nextFloat() * 3 : 13 + r.nextFloat() * 6;
            float w = low ? 10 + r.nextFloat() * 3 : 11 + r.nextFloat() * 4;
            out.add(new Blade(-Mth.sin(yaw) * rad, y, -Mth.cos(yaw) * rad, yaw, tilt, (r.nextFloat() - 0.5f) * 1.2f, h, w,
                    r.nextInt(6), 0.85f + r.nextFloat() * 0.15f, r.nextFloat() * 6.28f));
        }
        // and a few tall ones up the middle
        for (int i = 0; i < 4; i++)
            out.add(new Blade((r.nextFloat() - 0.5f) * 3, 12.5f, (r.nextFloat() - 0.5f) * 3, r.nextFloat() * Mth.TWO_PI, 0.08f + r.nextFloat() * 0.2f,
                    0, 19 + r.nextFloat() * 4, 12 + r.nextFloat() * 2, r.nextInt(6), 1.0f, r.nextFloat() * 6.28f));
        return out.toArray(new Blade[0]);
    }

    final ModelPart root, gem;

    public FluchschutzeEggRenderer(ModelPart root) {
        this.root = root;
        gem = root.getChild("gem");
    }

    public FluchschutzeEggRenderer(BlockEntityRendererProvider.Context ctx) {
        this(ctx.bakeLayer(LAYER));
    }

    /** Two of the star's points, up and down, each narrowing in steps to a sharp tip (as on Der Freischütz's egg). */
    static CubeListBuilder points() {
        CubeListBuilder c = CubeListBuilder.create();
        float[][] steps = {{1.6f, 1.3f, 0.5f}, {1.05f, 1.2f, 0.42f}, {0.6f, 1.1f, 0.32f}, {0.25f, 0.8f, 0.2f}};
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
        // the core of burnt ember the flames rise from
        root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(CORE_U, CORE_V).addBox(-5.0f, 17.0f, -4.5f, 10, 7, 9)
                .texOffs(CORE_U, CORE_V).addBox(-4.2f, 12.5f, -3.8f, 8, 5, 7)
                .texOffs(CORE_U, CORE_V).addBox(-3.0f, 9.5f, -2.8f, 6, 3, 5), PartPose.ZERO);
        // his cloak, torn: a drape down its back and round its right side, a shred caught on its left foot, and a ragged
        // flag of it torn upward off its right shoulder (the black shard over the fire)
        root.addOrReplaceChild("drape", CubeListBuilder.create().texOffs(CLOAK_U, CLOAK_V).addBox(-6.5f, 0, 0, 13, 15, 1), PartPose.offsetAndRotation(0, 9.5f, 4.4f, 0.12f, 0.25f, 0));
        root.addOrReplaceChild("wrap", CubeListBuilder.create().texOffs(CLOAK_U, CLOAK_V).addBox(0, 0, -4.5f, 1, 12, 9), PartPose.offsetAndRotation(5.2f, 12.0f, 0.5f, 0, -0.35f, -0.12f));
        root.addOrReplaceChild("shred", CubeListBuilder.create().texOffs(CLOAK_U, CLOAK_V).addBox(-1, 0, -3.5f, 1, 7, 7), PartPose.offsetAndRotation(-5.6f, 17.0f, -0.5f, 0, 0.4f, 0.2f));
        root.addOrReplaceChild("flag", CubeListBuilder.create().texOffs(CLOAK_U, CLOAK_V).addBox(-3, -11, 0, 6, 12, 1), PartPose.offsetAndRotation(4.0f, 12.0f, 2.0f, -0.2f, -0.3f, 0.55f));
        root.addOrReplaceChild("hem", CubeListBuilder.create().texOffs(CLOAK_U, CLOAK_V).addBox(-7, 0, -6, 14, 1, 12), PartPose.offsetAndRotation(0.5f, 23.2f, 0.5f, 0, 0.3f, 0));
        // the star, low on its front, on a dark mount
        PartDefinition g = root.addOrReplaceChild("gem", points().texOffs(MOUNT_U, MOUNT_V).addBox(-2.2f, -2.2f, 0.3f, 4.4f, 4.4f, 1.0f),
                PartPose.offsetAndRotation(-0.6f, 18.5f, -5.2f, 0, 0, 0.08f));
        g.addOrReplaceChild("across", points(), PartPose.rotation(0, 0, Mth.HALF_PI));
        g.addOrReplaceChild("diamond", CubeListBuilder.create().texOffs(GEM_U, GEM_V).addBox(-1.6f, -1.6f, -0.6f, 3.2f, 3.2f, 1.2f),
                PartPose.rotation(0, 0, Mth.PI / 4));
        // a scorched pouch in the mud at its right foot, and smoke lumped at its left
        root.addOrReplaceChild("pouch", CubeListBuilder.create().texOffs(POUCH_U, POUCH_V).addBox(-2, -1.4f, -1.2f, 4, 1.4f, 2.4f), PartPose.offsetAndRotation(5.5f, 24.0f, -5.0f, 0, 0.5f, 0));
        root.addOrReplaceChild("smoke", CubeListBuilder.create().texOffs(SMOKE_U, SMOKE_V).addBox(-1.5f, -2, -1.5f, 3, 2, 3)
                .texOffs(SMOKE_U, SMOKE_V).addBox(-3.5f, -1.2f, -0.5f, 2, 1.2f, 2)
                .texOffs(SMOKE_U, SMOKE_V).addBox(0.2f, -3.2f, 0.2f, 2, 2, 2), PartPose.offset(-6.5f, 24.0f, -3.0f));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void render(WarzoneBlocks.FellEggEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float t = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partial;
        BlockState s = be.getBlockState();
        Direction face = s.hasProperty(com.slop.projectminecraft.ruins.LCorpBlocks.Facing.FACING) ? s.getValue(com.slop.projectminecraft.ruins.LCorpBlocks.Facing.FACING) : Direction.NORTH;
        draw(pose, buffers, light, overlay, face, t);
    }

    void draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay, Direction face, float t) {
        float pulse = 1 + Mth.sin(t * 0.12f) * 0.06f;
        gem.xScale = gem.yScale = pulse;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - face.toYRot()));
        // about a block and a half tall with its flames
        pose.scale(-0.95f, -0.95f, 0.95f);
        pose.translate(0, -1.501, 0);
        root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)), light, overlay);
        // the star glows
        int a = (int) (255 * (0.75f + 0.25f * Mth.sin(t * 0.12f)));
        gem.render(pose, buffers.getBuffer(RenderType.eyes(SKIN)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, net.minecraft.util.FastColor.ARGB32.color(255, a, a, a));
        flames(pose, buffers, t);
        blades(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)), t);
        pose.popPose();
    }

    /** The shards: each a bent strip of three rows, swaying at its tip, its blade shape cut out of the sheet. */
    static void blades(PoseStack pose, VertexConsumer vc, float ticks) {
        float t = ticks / 20f;
        for (Blade b : BLADES) {
            pose.pushPose();
            pose.translate(b.x / 16f, b.y / 16f, b.z / 16f);
            pose.mulPose(Axis.YP.rotation(b.yaw + b.twist));  // local -z now points out from the core
            pose.mulPose(Axis.XP.rotation(b.tilt));
            PoseStack.Pose last = pose.last();
            float u0 = b.variant * 21 / 128f, u1 = (b.variant * 21 + 20) / 128f, vBot = 126 / 128f, vTop = 80 / 128f;
            int c = (int) (255 * b.heat);
            int col = net.minecraft.util.FastColor.ARGB32.color(255, c, c, c);
            float sway = Mth.sin(t * 2.6f + b.phase) * 1.4f, curl = 1.5f + Mth.sin(t * 1.9f + b.phase * 1.3f) * 0.8f;
            float hh = b.height * (1 + 0.06f * Mth.sin(t * 3.3f + b.phase));
            float[][] row = new float[3][3];
            for (int k = 0; k < 3; k++) {
                float f = k / 2f;
                row[k][0] = sway * f * f;          // x offset
                row[k][1] = -f * hh;               // up
                row[k][2] = -curl * f * f;         // curling outward
            }
            for (int k = 0; k < 2; k++) {
                float va = Mth.lerp(k / 2f, vBot, vTop), vb = Mth.lerp((k + 1) / 2f, vBot, vTop);
                float[] a = row[k], bb = row[k + 1];
                vtx(vc, last, a[0] - b.width / 2, a[1], a[2], u0, va, col);
                vtx(vc, last, a[0] + b.width / 2, a[1], a[2], u1, va, col);
                vtx(vc, last, bb[0] + b.width / 2, bb[1], bb[2], u1, vb, col);
                vtx(vc, last, bb[0] - b.width / 2, bb[1], bb[2], u0, vb, col);
            }
            pose.popPose();
        }
    }

    static void vtx(VertexConsumer vc, PoseStack.Pose last, float x, float y, float z, float u, float v, int col) {
        vc.addVertex(last, x / 16f, y / 16f, z / 16f).setColor(col).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(last, 0, 0, -1);
    }

    /** The sheaf of fire: each flame his head's teardrop of fire, rooted in the core and leaning out. */
    static void flames(PoseStack pose, MultiBufferSource buffers, float ticks) {
        float t = ticks / 20f;
        Vector3f[][] ring = new Vector3f[FluchschutzeRenderer.FlameLayer.RINGS + 1][FluchschutzeRenderer.FlameLayer.SIDES + 1];
        for (Vector3f[] r : ring) for (int j = 0; j < r.length; j++) r[j] = new Vector3f();
        for (int pass = 0; pass < 2; pass++) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(pass == 0 ? FluchschutzeRenderer.TORCH : FluchschutzeRenderer.TORCH_TIP));
            for (Flame fl : FLAMES) {
                pose.pushPose();
                pose.translate(fl.x / 16f, fl.y / 16f, fl.z / 16f);
                pose.mulPose(Axis.ZP.rotation(-fl.tilt));
                float h = fl.height * (1 + 0.07f * Mth.sin(t * 3.1f + fl.phase));
                FluchschutzeRenderer.FlameLayer.shell(ring, fl.radius, h, fl.lean, 0, t, fl.phase, 1.0f, 1);
                FluchschutzeRenderer.FlameLayer.emit(vc, pass, pose.last(), ring, h, t * 0.9f + fl.phase * 0.37f, fl.heat, fl.phase,
                        FluchschutzeRenderer.FlameLayer.frame(ticks, fl.phase));
                pose.popPose();
            }
        }
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(WarzoneBlocks.FellEggEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(1.5);
    }

    /** The egg as an item: the same model, facing you. */
    public static final class Item extends BlockEntityWithoutLevelRenderer {
        private FluchschutzeEggRenderer egg;

        public Item() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (egg == null) egg = new FluchschutzeEggRenderer(Minecraft.getInstance().getEntityModels().bakeLayer(LAYER));
            float t = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            egg.draw(pose, buffers, light, overlay, Direction.NORTH, t);
        }
    }
}
