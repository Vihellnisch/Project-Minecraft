package com.slop.projectminecraft.client.wildhunt;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.slop.projectminecraft.ProjectMinecraft;
import java.io.IOException;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/**
 * The Wild Hunt's grey: a render type drawing a body in grayscale with a violet cast in its shadows
 * (shaders/core/wild_hunt_ghost.fsh), see-through by the vertex colour's alpha. A subclass of RenderType only to reach its
 * state shards.
 */
public final class GhostRenderTypes extends RenderType {
    private GhostRenderTypes() {
        super("", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
    }

    static ShaderInstance shader;

    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ProjectMinecraft.id("wild_hunt_ghost"), DefaultVertexFormat.NEW_ENTITY),
                    s -> shader = s);
        } catch (IOException e) {
            ProjectMinecraft.LOGGER.error("The Wild Hunt's shader failed to load", e);
        }
    }

    public static final Function<ResourceLocation, RenderType> GREY = Util.memoize(tex -> create("projectminecraft_wild_hunt_grey",
            DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true,
            CompositeState.builder()
                    .setShaderState(new ShaderStateShard(() -> shader))
                    .setTextureState(new TextureStateShard(tex, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setLightmapState(LIGHTMAP)
                    .setOverlayState(OVERLAY)
                    .createCompositeState(true)));
}
