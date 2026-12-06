package com.slop.projectminecraft.client.wildhunt;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * Draws the Wild Hunt's dead grey from the start, so no angle shows their own colours: when one is about to be drawn, it's
 * drawn instead through a buffer source that sends every textured render type it asks for (its body, armour, held items, eyes)
 * to the grey one with the same texture ({@link GhostRenderTypes#GREY}). GhostLayer adds the violet rim and the smoke.
 */
public final class GhostRender {
    private GhostRender() {}

    private static boolean drawing;
    private static final Pattern TEXTURE = Pattern.compile("texture\\[Optional\\[([a-z0-9_.\\-]+:[a-z0-9_./\\-]+)\\]");
    private static final Map<RenderType, Optional<ResourceLocation>> TEXTURES = new IdentityHashMap<>();

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onRender(RenderLivingEvent.Pre event) {
        LivingEntity e = event.getEntity();
        if (drawing || !GhostLayer.GHOSTS.contains(e.getId())) return;
        event.setCanceled(true);
        drawing = true;
        try {
            MultiBufferSource grey = new Grey(event.getMultiBufferSource());
            float yaw = Mth.lerp(event.getPartialTick(), e.yRotO, e.getYRot());
            event.getRenderer().render(e, yaw, event.getPartialTick(), event.getPoseStack(), grey, event.getPackedLight());
        } finally {
            drawing = false;
        }
    }

    /** The texture a render type draws with, read off its description (cached); empty for untextured ones. */
    static Optional<ResourceLocation> texture(RenderType rt) {
        return TEXTURES.computeIfAbsent(rt, r -> {
            Matcher m = TEXTURE.matcher(r.toString());
            return m.find() ? Optional.ofNullable(ResourceLocation.tryParse(m.group(1))) : Optional.empty();
        });
    }

    record Grey(MultiBufferSource inner) implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType rt) {
            Optional<ResourceLocation> tex = texture(rt);
            return tex.isPresent() ? inner.getBuffer(GhostRenderTypes.GREY.apply(tex.get())) : inner.getBuffer(rt);
        }
    }
}
