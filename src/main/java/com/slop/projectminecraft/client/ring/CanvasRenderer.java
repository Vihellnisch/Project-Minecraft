package com.slop.projectminecraft.client.ring;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.ring.CanvasBlockEntity;
import com.slop.projectminecraft.ring.Grading;
import com.slop.projectminecraft.ring.Ring;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * The paint on a canvas, over the linen of the wall canvas's or the easel's model: one small texture per canvas, remade when new
 * paint arrives, dropped once it hasn't been drawn for a while.
 */
public class CanvasRenderer implements BlockEntityRenderer<CanvasBlockEntity> {
    static final class Tex {
        CanvasBlockEntity be;
        int version = -1;
        long used;
        final DynamicTexture tex = new DynamicTexture(Grading.N, Grading.N, true);
        final ResourceLocation id;

        Tex(int n) {
            id = ProjectMinecraft.id("ring_canvas/" + n);
            Minecraft.getInstance().getTextureManager().register(id, tex);
        }
    }

    static final Map<CanvasBlockEntity, Tex> CACHE = new HashMap<>();
    static int made, frames;

    public CanvasRenderer(BlockEntityRendererProvider.Context ctx) {}

    /** The canvas's texture, (re)painted if it's out of date; also what the painting screen's preview could share. */
    static ResourceLocation texture(CanvasBlockEntity be) {
        long now = Util.getMillis();
        if (++frames % 600 == 0) {
            for (Iterator<Tex> it = CACHE.values().iterator(); it.hasNext(); ) {
                Tex t = it.next();
                if (now - t.used > 8000 || t.be.isRemoved()) {
                    Minecraft.getInstance().getTextureManager().release(t.id);
                    it.remove();
                }
            }
        }
        Tex t = CACHE.computeIfAbsent(be, b -> new Tex(made++));
        t.be = be;
        t.used = now;
        if (t.version != be.version) {
            t.version = be.version;
            NativeImage img = t.tex.getPixels();
            int[] px = be.data().px;
            for (int y = 0; y < Grading.N; y++)
                for (int x = 0; x < Grading.N; x++) {
                    int c = px[y * Grading.N + x];
                    // NativeImage takes ABGR
                    img.setPixelRGBA(x, y, c == 0 ? 0 : 0xFF000000 | (c & 255) << 16 | (c & 0xFF00) | (c >> 16 & 255));
                }
            t.tex.upload();
        }
        return t.id;
    }

    @Override
    public void render(CanvasBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (be.data().painted() == 0) return;
        boolean easel = be.getBlockState().is(Ring.EASEL.get());
        Direction f = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        float rot = easel ? f.toYRot() - 180 : f.toYRot();
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-rot));
        pose.translate(-0.5, 0, -0.5);
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutout(texture(be)));
        PoseStack.Pose p = pose.last();
        if (easel) {
            // the easel's board, its face to the north at rest
            float z = 5.86f / 16, xl = 14.5f / 16, xr = 1.5f / 16, y0 = 10.5f / 16, y1 = 23.5f / 16;
            vertex(vc, p, xl, y0, z, 0, 1, light, overlay, 0, 0, -1);
            vertex(vc, p, xr, y0, z, 1, 1, light, overlay, 0, 0, -1);
            vertex(vc, p, xr, y1, z, 1, 0, light, overlay, 0, 0, -1);
            vertex(vc, p, xl, y1, z, 0, 0, light, overlay, 0, 0, -1);
        } else {
            // the wall canvas's linen, facing out of the wall (south at rest)
            float z = 0.93f / 16, xl = 1f / 16, xr = 15f / 16, y0 = 1f / 16, y1 = 15f / 16;
            vertex(vc, p, xl, y0, z, 0, 1, light, overlay, 0, 0, 1);
            vertex(vc, p, xr, y0, z, 1, 1, light, overlay, 0, 0, 1);
            vertex(vc, p, xr, y1, z, 1, 0, light, overlay, 0, 0, 1);
            vertex(vc, p, xl, y1, z, 0, 0, light, overlay, 0, 0, 1);
        }
        pose.popPose();
    }

    static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v, int light, int overlay, float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(p, nx, ny, nz);
    }
}
