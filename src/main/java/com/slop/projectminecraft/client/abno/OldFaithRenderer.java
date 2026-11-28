package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.tools.OldFaith;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * Old Faith and Promise hanging from its ceiling (an item given it but not yet staked turns slowly in its bubble), swaying a little on its ropes: blue and gold marble at rest (its eyes and the
 * orb's sparkles glowing); turning, the offered item shows inside the orb in a little bubble while it shakes harder and harder;
 * then gold and shining (faith rewarded) or pitch black (betrayed) a moment, and back to rest.
 */
public class OldFaithRenderer implements BlockEntityRenderer<OldFaith.OrbEntity> {
    public static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/oldfaith.png");

    public OldFaithRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(OldFaith.OrbEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float now = (be.getLevel() == null ? 0 : be.getLevel().getGameTime()) + partial;
        float t = now - be.stateAt;
        byte st = be.state;
        String id = st == OldFaith.SUCCESS ? "oldfaith_gold" : st == OldFaith.FAILURE ? "oldfaith_black" : "oldfaith";
        DreamingMesh mesh = DreamingMesh.named(id, "none"), glow = DreamingMesh.named("oldfaith_glow", "none");
        if (mesh == null) return;
        // its ropes run up to whatever it hangs from (the first solid block above, up to 12 blocks): it swings from there
        int up = ropeLength(be);
        pose.pushPose();
        pose.translate(0.5, 1.0 + up, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180f - be.getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).toYRot()));
        float sway = Mth.sin(now * 0.05f) * 2.5f / (1 + up * 0.25f), shake = 0;
        if (st == OldFaith.WORKING) shake = Mth.sin(now * 2.2f) * (3 + 9 * Math.min(1, t / OldFaith.WORK_TICKS));
        if (st == OldFaith.FAILURE) sway = 0;
        pose.mulPose(Axis.ZP.rotationDegrees(sway + shake));
        pose.translate(0, -1.0 - up, 0);
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        DreamingMesh rope = DreamingMesh.named(st == OldFaith.FAILURE ? "oldfaith_rope" : "oldfaith_rope", "none");
        if (rope != null)
            for (int k = 1; k <= up; k++) {
                pose.pushPose();
                pose.translate(0, 16 * k, 0);
                rope.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY, null, 0);
                pose.popPose();
            }
        int lit = st == OldFaith.SUCCESS ? LightTexture.FULL_BRIGHT : light;
        mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), lit, OverlayTexture.NO_OVERLAY, null, 0);
        if (glow != null && st != OldFaith.FAILURE && st != OldFaith.SUCCESS)
            glow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, 0);
        // the offered item, turning inside the orb
        if (!be.held.isEmpty() && st != OldFaith.FAILURE) {
            pose.pushPose();
            pose.translate(0, 6.6, -4.9);   // in a bubble at the front of the orb
            pose.scale(7f, 7f, 7f);
            pose.mulPose(Axis.YP.rotationDegrees(now * 6));
            Minecraft.getInstance().getItemRenderer().renderStatic(be.held, ItemDisplayContext.FIXED, st == OldFaith.SUCCESS ? LightTexture.FULL_BRIGHT : light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), 0);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Air above it to the first solid block (its ropes' extra length, in blocks), up to 12. */
    static int ropeLength(OldFaith.OrbEntity be) {
        var level = be.getLevel();
        if (level == null) return 0;
        var p = be.getBlockPos().mutable();
        int n = 0;
        while (n < 12) {
            p.move(0, 1, 0);
            var st = level.getBlockState(p);
            if (!st.isAir() && st.isCollisionShapeFullBlock(level, p)) break;
            if (!st.isAir() && !st.canBeReplaced()) break;
            n++;
        }
        return n >= 12 ? 0 : n;
    }

    /** As an item: the orb and its lizards at rest. */
    public static final class Item extends net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer {
        public Item() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(net.minecraft.world.item.ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            DreamingMesh mesh = DreamingMesh.named("oldfaith", "none"), glow = DreamingMesh.named("oldfaith_glow", "none");
            if (mesh == null) return;
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, overlay, null, 0);
            if (glow != null) glow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), LightTexture.FULL_BRIGHT, overlay, null, 0);
            pose.popPose();
        }
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(OldFaith.OrbEntity be) {
        return new net.minecraft.world.phys.AABB(be.getBlockPos()).inflate(0.5, 1.0, 0.5).expandTowards(0, 12, 0);
    }
}
