package com.slop.projectminecraft.client.pinky;

import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.pinky.Adept;
import com.slop.projectminecraft.pinky.Pinky;
import com.slop.projectminecraft.pinky.PinkyNet;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The Pinky's client wiring: model layers, renderers, and the teacher's Question screen. */
public final class PinkyClient {
    private PinkyClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(PinkyClient::onLayers);
        modBus.addListener(PinkyClient::onRenderers);
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() ->
                PinkyNet.openQuestion = a -> Minecraft.getInstance().setScreen(new QuestionScreen(a.entity(), a.visits()))));
    }

    static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        for (int i = 0; i < PinkyRenderers.HARES.length; i++) {
            String n = PinkyRenderers.HARES[i];
            e.registerLayerDefinition(PinkyRenderers.HARE_PARTS[i], () -> PartsModel.create(n));
        }
        e.registerLayerDefinition(PinkyRenderers.SCHOLAR_PARTS, () -> PartsModel.create("jia_qiu_scholar"));
        e.registerLayerDefinition(PinkyRenderers.QIU_PARTS, () -> PartsModel.create("jia_qiu"));
        e.registerLayerDefinition(PinkyRenderers.ZILU_PARTS, () -> PartsModel.create("zilu"));
        for (int i = 0; i < Adept.KINDS; i++) {
            String n = Adept.NAMES[i] + "_adept";
            e.registerLayerDefinition(AdeptRenderer.PARTS[i], () -> PartsModel.create(n));
        }
    }

    static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Pinky.MAO_HARE.get(), PinkyRenderers.HareRenderer::new);
        e.registerEntityRenderer(Pinky.SCHOLAR.get(), PinkyRenderers.ScholarRenderer::new);
        e.registerEntityRenderer(Pinky.JIA_QIU.get(), PinkyRenderers.QiuRenderer::new);
        e.registerEntityRenderer(Pinky.ZILU.get(), PinkyRenderers.ZiluRenderer::new);
        e.registerEntityRenderer(Pinky.ADEPT.get(), AdeptRenderer::new);
    }
}
