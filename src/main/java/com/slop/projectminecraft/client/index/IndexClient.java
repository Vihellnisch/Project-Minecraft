package com.slop.projectminecraft.client.index;

import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.index.Index;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.index.Blindfold;
import com.slop.projectminecraft.index.IndexData;
import com.slop.projectminecraft.index.IndexNet;
import com.slop.projectminecraft.client.identity.IndexKitClient;
import com.slop.projectminecraft.index.Slip;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** The Index's client wiring: model layers, renderers, what a member wears. */
public final class IndexClient {
    private IndexClient() {}

    static final String[] WORN = {"yan_link", "gloria_hook", "blindfold", "index_cloak_1", "index_cloak_2", "index_cloak_3", "greatsword", "loom_wheel", "loom_stand", "loom_pendulum", "loom_press"};

    public static void register(IEventBus modBus) {
        modBus.addListener(IndexClient::onLayers);
        modBus.addListener(IndexClient::onRenderers);
        modBus.addListener(IndexClient::onAddLayers);
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(Index.SLIP.get(), ProjectMinecraft.id("state"), (stack, level, entity, seed) -> Slip.state(stack) / 3f)));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerBelowAll(ProjectMinecraft.id("index_blindfold"), IndexClient::blindfold));
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(Index.LOCKED_GREATSWORD.get(), ProjectMinecraft.id("open"),
                (stack, level, entity, seed) -> Minecraft.getInstance().player != null && IndexKitClient.open(Minecraft.getInstance().player) ? 1 : 0)));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(ProjectMinecraft.id("index_order"), OrderHud::render));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR, ProjectMinecraft.id("index_kit"), IndexKitClient::render));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerBelow(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CHAT, ProjectMinecraft.id("index_tab"), PrescriptTabHud::render));
        modBus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> e.registerItem(GreatswordItem.extension(), Index.LOCKED_GREATSWORD.get()));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post e) -> {
            OrderHud.tick();
            PrescriptTabHud.tick();
        });
        IndexNet.showTrack = PrescriptTabHud::show;
        IndexNet.showOrder = OrderHud::show;
        IndexNet.openOffer = o -> Minecraft.getInstance().setScreen(new ChoiceScreen(o));
        IndexNet.openSlip = s -> Minecraft.getInstance().setScreen(new SlipScreen(s));
        BlindfoldLayer.cloak = p -> IndexData.standing(p) & 3;
        Blindfold.standing = () -> Minecraft.getInstance().player == null ? 0 : IndexData.standing(Minecraft.getInstance().player);
    }

    static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        for (String n : FigureRenderer.NAMES) e.registerLayerDefinition(FigureRenderer.layer(n), () -> PartsModel.create(n));
        for (String n : WORN) e.registerLayerDefinition(FigureRenderer.layer(n), () -> PartsModel.create(n));
    }

    static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Index.PROSELYTE.get(), c -> new FigureRenderer(c, 0.5f));
        e.registerEntityRenderer(Index.ESTHER.get(), c -> new FigureRenderer(c, 0.5f));
        e.registerEntityRenderer(Index.HUBERT.get(), c -> new FigureRenderer(c, 0.5f));
        e.registerEntityRenderer(Index.GLORIA.get(), c -> new FigureRenderer(c, 1.0f));
        e.registerEntityRenderer(Index.MOIRAI.get(), c -> new FigureRenderer(c, 0.5f));
        e.registerEntityRenderer(Index.NAILED_SLIP.get(), NailedSlipRenderer::new);
        e.registerEntityRenderer(Index.YAN.get(), c -> new FigureRenderer(c, 0.5f));
        e.registerEntityRenderer(Index.YAN_DISTORTED.get(), c -> new FigureRenderer(c, 0.9f));
        e.registerEntityRenderer(Index.YAN_HAND.get(), c -> new FigureRenderer(c, 1.6f));
        e.registerEntityRenderer(Index.LOOM_WORKS.get(), LoomRenderer::new);
    }

    /** Through the cloth: its edge above and below what they see, and a little of the light gone at the sides. */
    static void blindfold(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson() || mc.player.isSpectator() || !Blindfold.worn(mc.player)) return;
        int w = g.guiWidth(), h = g.guiHeight(), top = h / 7, side = w / 40;
        g.fillGradient(0, 0, w, top, 0xA0101014, 0x00101014);
        g.fillGradient(0, h - top, w, h, 0x00101014, 0xA0101014);
        for (int i = 0; i < side; i++) {
            int a = 0x50 * (side - i) / side << 24 | 0x101014;
            g.fill(i, 0, i + 1, h, a);
            g.fill(w - i - 1, 0, w - i, h, a);
        }
    }

    static void onAddLayers(EntityRenderersEvent.AddLayers e) {
        for (PlayerSkin.Model skin : e.getSkins())
            if (e.getSkin(skin) instanceof PlayerRenderer pr) {
                pr.addLayer(new BlindfoldLayer(pr, e.getEntityModels()));
                pr.addLayer(new IndexKitClient.GearLayer(pr, e.getEntityModels()));
            }
    }
}
