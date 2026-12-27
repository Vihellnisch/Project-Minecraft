package com.slop.projectminecraft.network;

import com.slop.projectminecraft.client.ClientNet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {
    private Network() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        // ClientNet is only touched inside the lambdas, which never run on a dedicated server
        r.playToClient(FxPayload.TYPE, FxPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.fx(p)));
        r.playToClient(ArsenalFxPayload.TYPE, ArsenalFxPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.arsenal(p)));
        r.playToClient(EnkephalinPayload.TYPE, EnkephalinPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.enkephalin(p)));
        r.playToClient(ClawStagePayload.TYPE, ClawStagePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.clawStage(p)));
        r.playToClient(PipePayload.TYPE, PipePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.pipe(p)));
        r.playToClient(WarzonePayload.TYPE, WarzonePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.warzone(p)));
        r.playToClient(SiltPayload.TYPE, SiltPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.silt(p)));
        r.playToClient(ToadPayload.TYPE, ToadPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.toad(p)));
        r.playToClient(SiltTubesPayload.TYPE, SiltTubesPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.siltTubes(p)));
        r.playToClient(AbnoBannerPayload.TYPE, AbnoBannerPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.banner(p)));
        r.playToClient(DarkFlamePayload.TYPE, DarkFlamePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.darkFlame(p)));
        r.playToClient(RifleBackPayload.TYPE, RifleBackPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.rifleBack(p)));
        r.playToClient(GhostPayload.TYPE, GhostPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.ghost(p)));
        r.playToClient(TerminalStatePayload.TYPE, TerminalStatePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.terminalState(p)));
        r.playToServer(TerminalBuyPayload.TYPE, TerminalBuyPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) com.slop.projectminecraft.abno.Extraction.buy(sp, p.pos(), p.index());
        }));
        r.playToClient(PcStatePayload.TYPE, PcStatePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.pcState(p)));
        r.playToServer(PcActionPayload.TYPE, PcActionPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) com.slop.projectminecraft.ruins.Facility.action(sp, p.pos(), p.action(), p.arg());
        }));
        r.playToServer(FellFirePayload.TYPE, FellFirePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) com.slop.projectminecraft.abno.FellBulletRifle.fire(sp, p.fell());
        }));
        r.playToClient(GiftsPayload.TYPE, GiftsPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.gifts(p)));
        r.playToClient(FellGearFxPayload.TYPE, FellGearFxPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.fellGearFx(p)));
        r.playToClient(ExtractorStatePayload.TYPE, ExtractorStatePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.extractorState(p)));
        r.playToServer(ExtractorActionPayload.TYPE, ExtractorActionPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && sp.level().isLoaded(p.pos())
                    && sp.level().getBlockEntity(p.pos()) instanceof com.slop.projectminecraft.abno.ExtractorBlockEntity be) {
                if (p.action() == ExtractorActionPayload.LOAD) {
                    net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(p.recipe());
                    if (id != null) be.load(sp, id);
                } else be.cancel(sp);
            }
        }));
        r.playToClient(RequestScopePayload.TYPE, RequestScopePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.requestScope(p)));
        r.playToServer(RequestFirePayload.TYPE, RequestFirePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            // the server's own idea of where the asker stands; only the direction they looked comes from the client
            if (ctx.player() instanceof ServerPlayer sp && sp.level().isLoaded(p.console())
                    && sp.level().getBlockEntity(p.console()) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be)
                be.requestFire(sp, p.fire(), sp.getEyePosition(), p.look());
        }));
        r.playToClient(MagicShotPayload.TYPE, MagicShotPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.magicShot(p)));
        r.playToClient(FellShotPayload.TYPE, FellShotPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.fellShot(p)));
        r.playToClient(FellRainPayload.TYPE, FellRainPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.fellRain(p)));
        r.playToClient(ConsoleStatePayload.TYPE, ConsoleStatePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientNet.consoleState(p)));
        r.playToServer(ConsoleActionPayload.TYPE, ConsoleActionPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && sp.level().isLoaded(p.pos())
                    && sp.level().getBlockEntity(p.pos()) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be) be.action(sp, p.action());
        }));
        r.playToClient(IdentityPayload.TYPE, IdentityPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.IdentityClient.receive(p)));
        r.playToServer(MiddleActionPayload.TYPE, MiddleActionPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) com.slop.projectminecraft.middle.Middle.action(sp, p);
        }));
        r.playToClient(MiddleGrudgePayload.TYPE, MiddleGrudgePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.middle.GrudgeHud.receive(p)));
        r.playToClient(MiddleLookPayload.TYPE, MiddleLookPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.middle.MiddleClient.receive(p)));
        r.playToClient(RingKitPayload.TYPE, RingKitPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.RingKitClient.receive(p)));
        r.playToClient(CarvePayload.TYPE, CarvePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.CarveClient.start(p)));
        r.playToClient(PinkyKitPayload.TYPE, PinkyKitPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.PinkyKitClient.receive(p)));
        r.playToClient(IndexSlipPayload.TYPE, IndexSlipPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.SlipHud.receive(p)));
        r.playToClient(DistortPayload.TYPE, DistortPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.DistortClient.receive(p)));
        r.playToClient(IndexKitPayload.TYPE, IndexKitPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.IndexKitClient.receive(p)));
        r.playToClient(ThumbKitPayload.TYPE, ThumbKitPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.ThumbKitClient.receive(p)));
        r.playToClient(MiddleKitPayload.TYPE, MiddleKitPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.MiddleKitClient.receive(p)));
        r.playToClient(KitPayload.TYPE, KitPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.KitClient.receive(p)));
        r.playToClient(MirrorPayload.TYPE, MirrorPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.slop.projectminecraft.client.identity.IdentityClient.mirror(p)));
        r.playToServer(IdentityActionPayload.TYPE, IdentityActionPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) com.slop.projectminecraft.identity.Identity.action(sp, p.action(), p.a(), p.b());
        }));
        r.playToServer(ArsenalActionPayload.TYPE, ArsenalActionPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) com.slop.projectminecraft.arsenal.ArsenalServer.onAction(sp, p);
        }));
    }

    public static void sendTracking(Entity entity, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendNear(ServerLevel level, Vec3 pos, double radius, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, pos.x, pos.y, pos.z, radius, payload);
    }

    public static void sendTo(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
