package com.slop.projectminecraft.client;

import com.slop.projectminecraft.network.ArsenalFxPayload;
import com.slop.projectminecraft.network.FxPayload;

/** Client-side packet handlers (only class-loaded on the client, from inside the payload handler lambdas). */
public final class ClientNet {
    private ClientNet() {}

    public static void fx(FxPayload p) {
        if (p.fx() == FxPayload.BOSS_SAY) com.slop.projectminecraft.client.boss.BossClient.say(p.data(), p.pos(), (int) p.pos2().x, (int) p.pos2().y);
        if (p.fx() == FxPayload.SHAKE) com.slop.projectminecraft.client.CameraShake.add((float) p.pos2().x);
        if (p.fx() == FxPayload.MIDDLE_CRASH) com.slop.projectminecraft.client.middle.MiddleClient.crash(p.pos());
        if (p.fx() == FxPayload.MIDDLE_FLASH) com.slop.projectminecraft.client.middle.MiddleClient.flash(p.pos());
        if (p.fx() == FxPayload.MIDDLE_SHATTER) com.slop.projectminecraft.client.middle.MiddleClient.shatter(p.pos());
        if (p.fx() == FxPayload.MIDDLE_KICK) com.slop.projectminecraft.client.middle.MiddleClient.kick(p.pos(), new net.minecraft.world.phys.Vec3(p.x2(), p.y2(), p.z2()));
        if (p.fx() == FxPayload.MIDDLE_ARC) com.slop.projectminecraft.client.render.ArcFx.addSlash(p.pos(), new net.minecraft.world.phys.Vec3(p.x2(), p.y2(), p.z2()), 0.35f);
        if (p.fx() == FxPayload.MIDDLE_MARKS) com.slop.projectminecraft.client.middle.GrudgeHud.marks = p.data();
        if (p.fx() == FxPayload.THUMB_ROUNDS) com.slop.projectminecraft.client.thumb.ThumbHud.set(p.data());
        if (p.fx() == FxPayload.RING_BURST) com.slop.projectminecraft.client.identity.RingBurstClient.start(p.data(), p.pos(), p.pos2());
        if (p.fx() == FxPayload.THUMB_FLURRY) com.slop.projectminecraft.client.identity.ThumbFlurryClient.start(p.data(), p.pos(), p.pos2());
        if (p.fx() == FxPayload.LORD_FX) com.slop.projectminecraft.client.pinky.LordFx.add(p.pos(), p.pos2(), p.data());
        if (p.fx() == FxPayload.INDEX_FX && (p.data() & 15) < com.slop.projectminecraft.index.Blades.FX_BLADE) com.slop.projectminecraft.client.index.ProxyFx.add(p.pos(), p.pos2(), p.data());
        else if (p.fx() == FxPayload.INDEX_FX) com.slop.projectminecraft.client.index.YanFx.add(p.pos(), p.pos2(), p.data());
        if (p.fx() == FxPayload.YAN_SCENE) com.slop.projectminecraft.client.index.YanScenes.play(p.data(), p.pos(), p.pos2());
        if (p.fx() == FxPayload.DASH) com.slop.projectminecraft.client.abno.DashClient.start(p.pos2(), p.data());
    }

    public static void clawStage(com.slop.projectminecraft.network.ClawStagePayload p) {
        com.slop.projectminecraft.client.boss.ClawWarpClient.stage(p);
    }

    /** The world's Enkephalin, as last heard (for the console and terminal screens). */
    public static int pe, peCapacity = 2000;

    public static void enkephalin(com.slop.projectminecraft.network.EnkephalinPayload p) {
        pe = p.pe();
        peCapacity = p.capacity();
    }

    public static void pipe(com.slop.projectminecraft.network.PipePayload p) {
        if (p.worn()) com.slop.projectminecraft.client.abno.AbnoGearClient.PIPES.add(p.entity());
        else com.slop.projectminecraft.client.abno.AbnoGearClient.PIPES.remove(p.entity());
    }

    public static void siltTubes(com.slop.projectminecraft.network.SiltTubesPayload p) {
        com.slop.projectminecraft.client.abno.SiltGearClient.tubes(p.entity(), p.state());
    }

    public static void silt(com.slop.projectminecraft.network.SiltPayload p) {
        SiltAtmosphere.set(p.inside(), p.centre(), p.flood());
    }

    public static void toad(com.slop.projectminecraft.network.ToadPayload p) {
        ToadAtmosphere.set(p.inside(), p.centre());
    }

    public static void warzone(com.slop.projectminecraft.network.WarzonePayload p) {
        WarzoneClient.set(p.inside(), p.glowYaw());
    }

    public static void banner(com.slop.projectminecraft.network.AbnoBannerPayload p) {
        com.slop.projectminecraft.client.boss.BossClient.bossBanner(net.minecraft.network.chat.Component.literal(p.title()), net.minecraft.network.chat.Component.literal(p.sub()), p.color());
    }

    public static void darkFlame(com.slop.projectminecraft.network.DarkFlamePayload p) {
        if (p.level() > 0) com.slop.projectminecraft.client.abno.DarkFlameClient.BURNING.put(p.entity(), p.level());
        else com.slop.projectminecraft.client.abno.DarkFlameClient.BURNING.remove(p.entity());
    }

    public static void ghost(com.slop.projectminecraft.network.GhostPayload p) {
        if (p.on()) com.slop.projectminecraft.client.wildhunt.GhostLayer.GHOSTS.add(p.entity());
        else com.slop.projectminecraft.client.wildhunt.GhostLayer.GHOSTS.remove(p.entity());
        if (!p.on()) com.slop.projectminecraft.client.wildhunt.GhostLayer.forget(p.entity());
    }

    public static void rifleBack(com.slop.projectminecraft.network.RifleBackPayload p) {
        if (p.slung()) com.slop.projectminecraft.client.abno.RifleAnim.BACKS.add(p.entity());
        else com.slop.projectminecraft.client.abno.RifleAnim.BACKS.remove(p.entity());
    }

    public static void terminalState(com.slop.projectminecraft.network.TerminalStatePayload p) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        pe = p.pe();
        if (mc.screen instanceof com.slop.projectminecraft.client.abno.ExtractionScreen s && s.shows(p)) s.update(p);
        else if (p.open()) mc.setScreen(new com.slop.projectminecraft.client.abno.ExtractionScreen(p));
    }

    public static void pcState(com.slop.projectminecraft.network.PcStatePayload p) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        pe = p.pe();
        peCapacity = p.capacity();
        if (mc.screen instanceof com.slop.projectminecraft.client.ruins.PcScreen s && s.shows(p)) s.update(p);
        else if (p.open()) mc.setScreen(new com.slop.projectminecraft.client.ruins.PcScreen(p));
    }

    public static void gifts(com.slop.projectminecraft.network.GiftsPayload p) {
        com.slop.projectminecraft.client.abno.FellGearClient.GIFTS.put(p.entity(), p.gifts());
        com.slop.projectminecraft.abno.GiftSlots.SYNCED.put(p.entity(), java.util.List.copyOf(p.gifts()));
    }

    public static void fellGearFx(com.slop.projectminecraft.network.FellGearFxPayload p) {
        com.slop.projectminecraft.client.abno.FellGearClient.fx(p);
    }

    public static void extractorState(com.slop.projectminecraft.network.ExtractorStatePayload p) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        pe = p.pe();
        if (mc.screen instanceof com.slop.projectminecraft.client.abno.ExtractorScreen s && s.shows(p)) s.update(p);
        else if (p.open()) mc.setScreen(new com.slop.projectminecraft.client.abno.ExtractorScreen(p));
    }

    public static void requestScope(com.slop.projectminecraft.network.RequestScopePayload p) {
        com.slop.projectminecraft.client.abno.SnipeView.start(p);
    }

    public static void fellRain(com.slop.projectminecraft.network.FellRainPayload p) {
        com.slop.projectminecraft.client.abno.FellFx.rain(p);
    }

    public static void fellShot(com.slop.projectminecraft.network.FellShotPayload p) {
        com.slop.projectminecraft.client.abno.FellFx.shot(p);
    }

    public static void magicShot(com.slop.projectminecraft.network.MagicShotPayload p) {
        com.slop.projectminecraft.client.abno.MagicShotFx.add(p);
    }

    public static void consoleState(com.slop.projectminecraft.network.ConsoleStatePayload p) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.screen instanceof com.slop.projectminecraft.client.abno.WorkConsoleScreen s && s.shows(p)) s.update(p);
        else if (p.open()) mc.setScreen(new com.slop.projectminecraft.client.abno.WorkConsoleScreen(p));
    }

    public static void arsenal(ArsenalFxPayload p) {
        com.slop.projectminecraft.client.arsenal.ArsenalClient.handle(p);
    }
}
