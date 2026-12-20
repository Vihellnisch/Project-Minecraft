package com.slop.projectminecraft.client.ring;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.ring.Ring;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The Ring's client wiring: model layers, renderers, The Ring's coils on the hand and its icon, the brush's tint, the suit. */
public final class RingClient {
    private RingClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(RingClient::onLayers);
        modBus.addListener(RingClient::onRenderers);
        modBus.addListener(RingClient::onAddLayers);
        modBus.addListener((RegisterColorHandlersEvent.Item e) ->
                e.register((stack, tint) -> tint == 0 ? BrushClient.tint(stack) : -1, Ring.BLOOD_BRUSH.get()));
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            ItemProperties.register(Ring.THE_RING.get(), ProjectMinecraft.id("coils"), (stack, level, entity, seed) -> Ring.coils(stack) / 3f);
            ItemProperties.register(Ring.CANVAS_ITEM.get(), ProjectMinecraft.id("signed"), (stack, level, entity, seed) -> {
                var d = com.slop.projectminecraft.ring.CanvasData.of(stack);
                return d != null && d.signed ? 1f : 0f;
            });
            com.slop.projectminecraft.ring.CanvasBlock.openScreen = pos -> net.minecraft.client.Minecraft.getInstance().setScreen(new CanvasScreen(pos));
        }));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterGuiLayersEvent e) -> e.registerAbove(
                net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR, ProjectMinecraft.id("blood_brush"), BrushClient::render));
        NeoForge.EVENT_BUS.addListener(BrushClient::onScroll);
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                    net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                return RingRenderers.armorModel(entity, slot, original);
            }
        }, Ring.JACKET.get(), Ring.TROUSERS.get(), Ring.SHOES.get()));
        NeoForge.EVENT_BUS.addListener(RingRenderers::onRenderPlayer);
    }

    static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(RingRenderers.RUFO_PARTS, () -> PartsModel.create("rufo"));
        for (int i = 0; i < 4; i++) {
            String n = RingRenderers.STUDENTS[i];
            e.registerLayerDefinition(RingRenderers.STUDENT_PARTS[i], () -> PartsModel.create(n));
        }
        e.registerLayerDefinition(RingRenderers.DOOR, () -> PartsModel.create("corridor_door"));
        e.registerLayerDefinition(RingRenderers.RING_HAND, () -> PartsModel.create("ring_hand"));
        e.registerLayerDefinition(RingRenderers.SUIT, () -> PartsModel.create("ring_suit"));
        e.registerLayerDefinition(RingRenderers.BASE, RingRenderers::base);
    }

    static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Ring.RUFO.get(), RingRenderers.RufoRenderer::new);
        e.registerEntityRenderer(Ring.STUDENT.get(), RingRenderers.StudentRenderer::new);
        e.registerEntityRenderer(Ring.CORRIDOR_DOOR.get(), RingRenderers.DoorRenderer::new);
        e.registerBlockEntityRenderer(Ring.CANVAS_BE.get(), CanvasRenderer::new);
    }

    static void onAddLayers(EntityRenderersEvent.AddLayers e) {
        for (PlayerSkin.Model skin : e.getSkins()) {
            if (e.getSkin(skin) instanceof PlayerRenderer pr)
                pr.addLayer(new RingRenderers.RingLayer(pr, new PartsModel("ring_hand", e.getEntityModels().bakeLayer(RingRenderers.RING_HAND)),
                        skin == PlayerSkin.Model.SLIM));
        }
    }
}
