package com.slop.projectminecraft.client.wildhunt;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The Wild Hunt's look on any living thing that wears it (the server says who: {@link #GHOSTS}), after how Limbus draws allies
 * under Wild Hunt (a grayscale filter) and its status icon (a dark silhouette rimmed in violet, wreathed in black smoke): the
 * body redrawn in grey with violet in its shadows, a faint violet rim glowing round it, black smoke curling off it and a
 * violet spark now and then. Added to every living renderer, players' too.
 */
public class GhostLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    public static final IntSet GHOSTS = new IntOpenHashSet();
    static final java.util.Map<Integer, Integer> LAST_PUFF = new java.util.HashMap<>();

    public static void forget(int id) {
        LAST_PUFF.remove(id);
    }

    public GhostLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T e, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
        if (!GHOSTS.contains(e.getId())) return;
        float breathe = 0.5f + 0.5f * Mth.sin(age * 0.1f + e.getId());
        var model = getParentModel();
        var tex = getTextureLocation(e);
        int ov = net.minecraft.client.renderer.entity.LivingEntityRenderer.getOverlayCoords(e, 0);
        pose.pushPose();
        // (the body itself is already drawn grey: GhostRender) the violet rim round it, glowing, breathing
        pose.scale(1.06f, 1.04f, 1.06f);
        pose.translate(0, -0.04f, 0);
        model.renderToBuffer(pose, buffers.getBuffer(GhostRenderTypes.GREY.apply(tex)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                FastColor.ARGB32.color((int) (45 + 40 * breathe), 200, 130, 255));
        pose.popPose();
        // black smoke curling off it, and now and then a violet spark (the icon's dark wisps)
        Minecraft mc = Minecraft.getInstance();
        // once a game tick per ghost, not once a frame (so the smoke doesn't thicken with the frame rate)
        if (mc.level != null && !mc.isPaused() && !java.util.Objects.equals(LAST_PUFF.put(e.getId(), e.tickCount), e.tickCount)) {
            var r = e.getRandom();
            if (r.nextInt(3) == 0)
                mc.level.addParticle(ParticleTypes.LARGE_SMOKE, e.getRandomX(0.6), e.getRandomY(), e.getRandomZ(0.6), (r.nextFloat() - 0.5f) * 0.02, 0.03, (r.nextFloat() - 0.5f) * 0.02);
            if (r.nextInt(8) == 0) mc.level.addParticle(ParticleTypes.WITCH, e.getRandomX(0.5), e.getRandomY(), e.getRandomZ(0.5), 0, 0.05, 0);
        }
    }
}
