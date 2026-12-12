package com.slop.projectminecraft.tour;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.LimbusBus;
import com.slop.projectminecraft.client.wildhunt.GhostLayer;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.wildhunt.ErlkingHeathcliff;
import com.slop.projectminecraft.wildhunt.HeathcliffNpc;
import com.slop.projectminecraft.wildhunt.WildHunt;
import com.slop.projectminecraft.wildhunt.WildHuntEvent;
import com.mojang.blaze3d.platform.NativeImage;
import com.slop.projectminecraft.client.CinematicCamera;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * ./gradlew runTourClient -DtourIdentity=true [-DtourOnly=wh_looks,wh_event,wh_fail]: the 1.4 Identity update.
 * wh_looks: Heathcliff on a sheet (idle with the bat on his shoulder, ready, mid-swing, close up) and a ghost of the hunt.
 * wh_event: met Limbus, a forced thunderstorm, the broken bus scene from afar and close, the greeting, the three waves
 * (cleared by the tour), cleared. wh_fight: films Heathcliff (run-tour/wh_fight.mp4, half-speed game, every half tick to
 * ffmpeg): two idle walks back to his spot, the greeting, then the first wave fought by him alone. wh_boss_looks: Wild Hunt
 * Heathcliff on a sheet (idle, ready, a slash, Requiem up and down, Lament open, the summon). wh_boss: films the hunt's master
 * (run-tour/wh_boss.mp4): the horn, he rides in, the fight against a player who can't die, Heathcliff batting him; then he's
 * struck down and the win (thanks, the bus drives off). wh_fail: a new scene, Heathcliff falls, the hunt rides off. Logs "TOUR identity ...".
 * Delete run-tour/saves/es_test first.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class IdentityTour {
    static final boolean ENABLED = Boolean.getBoolean("projectminecraft.tour") && Boolean.getBoolean("projectminecraft.tour.identity");
    private static final String WORLD = "es_test";

    private record Stop(String name, int length) {}

    private static final List<Stop> STOPS = new ArrayList<>();

    static {
        STOPS.add(new Stop("wh_looks", 130));
        STOPS.add(new Stop("wh_swing", 70));
        STOPS.add(new Stop("wh_ghost", 150));
        STOPS.add(new Stop("wh_event", 760));
        STOPS.add(new Stop("wh_fail", 320));
        STOPS.add(new Stop("wh_fight", 1200));
        STOPS.add(new Stop("wh_boss_looks", 300));
        STOPS.add(new Stop("wh_ghosts_looks", 130));
        STOPS.add(new Stop("wh_lineup", 110));
        STOPS.add(new Stop("wh_anims", animsLength()));
        STOPS.add(new Stop("wh_live", 1480));
        STOPS.add(new Stop("id_flow", 480));
        STOPS.add(new Stop("id_kit", 550));
        STOPS.add(new Stop("id_runs", 460));
        STOPS.add(new Stop("id_ride", 150));
        STOPS.add(new Stop("id_fixes", 330));
        STOPS.add(new Stop("id_fixes2", 330));
        STOPS.add(new Stop("id_fp", 140));
        STOPS.add(new Stop("id_ui", 150));
        STOPS.add(new Stop("mirror_ui", 400));
        STOPS.add(new Stop("wh_boss", 2300));
        String only = System.getProperty("projectminecraft.tour.only", "");
        if (!only.isEmpty()) STOPS.removeIf(st -> Arrays.stream(only.split(",")).noneMatch(st.name::equals));
    }

    private static boolean opened;
    private static int ticks = -1, quitting = -1;
    private static HeathcliffNpc heath;
    private static Zombie ghost;
    private static int heathId = -1, bossId = -1;
    private static final List<net.minecraft.world.entity.Entity> LINEUP = new ArrayList<>();
    // ---- wh_anims: every Erlking animation stepped tick by tick on the four-sided sheet, a screenshot a frame
    private static final class AnimList { static final Object[][] A = {
            {"idle", ErlkingHeathcliff.P_IDLE, 20, false}, {"walk", ErlkingHeathcliff.P_IDLE, 20, false}, {"ready", ErlkingHeathcliff.P_READY, 8, false},
            {"fused_blade", ErlkingHeathcliff.P_SLASH, ErlkingHeathcliff.SLASH + 2, false}, {"smackdown", ErlkingHeathcliff.P_OVERHEAD, ErlkingHeathcliff.OVERHEAD + 2, false},
            {"resolving_grudges", ErlkingHeathcliff.P_COFFIN, ErlkingHeathcliff.COFFIN + 2, false}, {"glass_shard", ErlkingHeathcliff.P_THRUST, ErlkingHeathcliff.THRUST + 2, false},
            {"withstand_evade", ErlkingHeathcliff.P_GUARD, ErlkingHeathcliff.EVADE + 2, false}, {"nightmarish_vengeance", ErlkingHeathcliff.P_VENGEANCE, ErlkingHeathcliff.VENGEANCE, false},
            {"summon", ErlkingHeathcliff.P_SUMMON, ErlkingHeathcliff.SUMMON, false}, {"roar", ErlkingHeathcliff.P_ROAR, ErlkingHeathcliff.ROAR, false}, {"stagger", ErlkingHeathcliff.P_STAGGER, ErlkingHeathcliff.STAGGER, false},
            {"mounted_idle", ErlkingHeathcliff.P_IDLE, 20, true}, {"hollow_coffin_mace", ErlkingHeathcliff.P_MACE, ErlkingHeathcliff.MACE + 2, true},
            {"sorrow_and_lament", ErlkingHeathcliff.P_ULT, ErlkingHeathcliff.ULT, true}, {"every_heathcliff_must_die", ErlkingHeathcliff.P_EXEC, ErlkingHeathcliff.EXEC, true}};
        static final int[] ANGLES = {45, 135, 225, 315}; }

    private static final int ANIM_START = 40, ANIM_LEAD = 6;
    private static Vec3 stageFoot, stageRide;
    private static int erlFoot = -1, erlRide = -1, animCamAngle;
    private static boolean animCamWide, animCamRide, animCamHigh;
    private static String animShot;

    static int animsLength() {
        int n = 0;
        for (Object[] a : AnimList.A) n += ANIM_LEAD + (int) a[2];
        return ANIM_START + AnimList.ANGLES.length * n + 20;
    }

    /** Looks at the stage in use from the shot's angle (0 = in front of him; he faces +z). */
    private static final CinematicCamera.Director ANIM_CAM = new CinematicCamera.Director() {
        @Override
        public int duration() {
            return 1000000;
        }

        @Override
        public void frame(float ignored, CinematicCamera.Shot s) {
            Vec3 o = animCamRide ? stageRide : stageFoot;
            s.letterbox = 0;
            if (o == null) return;
            // Vengeance's leap goes high: further back and higher
            double a = Math.toRadians(animCamAngle), r = animCamHigh ? 12.5 : animCamWide ? 10.0 : 7.0;
            Vec3 at = o.add(0, animCamHigh ? 2.0 : animCamRide ? 1.9 : 1.25, animCamWide ? 1.4 : 0);
            s.lookAt(at.add(Math.sin(a) * r, animCamRide ? 1.6 : 1.1, Math.cos(a) * r), at);
            s.fov = 60;
        }
    };
    private static Vec3 lineAt;
    private static double camYaw0;
    private static Vec3 camFocus;

    static void log(String s) {
        ProjectMinecraft.LOGGER.info("TOUR identity " + s);
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED) return;
        if (event.getScreen() instanceof DeathScreen) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) mc.player.respawn();
            mc.setScreen(null);
            return;
        }
        if (opened || !(event.getScreen() instanceof TitleScreen)) return;
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0D);
        mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
        Config.IMPACT_FRAMES.set(false);
        mc.options.pauseOnLostFocus = false;
        if (!mc.getWindow().isFullscreen()) mc.getWindow().toggleFullScreen();
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261129L, false, false),
                ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), event.getScreen());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (ENABLED && quitting >= 0) {
            finish(mc);
            return;
        }
        if (!ENABLED || mc.player == null || mc.level == null || server == null) return;
        ticks++;
        if (tt >= 0) tt++;
        if (ticks == 1) onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
            level.setDayTime(13000);
        });
        int since = ticks - 40;
        if (since < 0) return;
        int at = 0;
        for (Stop s : STOPS) {
            if (since < at + s.length) {
                run(mc, server, s, since - at, STOPS.indexOf(s));
                return;
            }
            at += s.length;
        }
        log("done");
        finish(mc);
    }

    private static void run(Minecraft mc, MinecraftServer server, Stop s, int w, int index) {
        String shot = "tour_id_" + String.format("%02d", index) + "_" + s.name;
        switch (s.name) {
            case "wh_looks" -> {
                if (w == 2) mc.setScreen(new MobSheet(l -> ModEntities.HEATHCLIFF.get().create(l)));
                if (w == 22) grab(mc, shot + "_idle");
                if (w == 24) mc.setScreen(new MobSheet(l -> {
                    HeathcliffNpc h = ModEntities.HEATHCLIFF.get().create(l);
                    h.setBodyPose(HeathcliffNpc.POSE_READY);
                    return h;
                }));
                if (w == 44) grab(mc, shot + "_ready");
                if (w == 46) mc.setScreen(new MobSheet(l -> {
                    HeathcliffNpc h = ModEntities.HEATHCLIFF.get().create(l);
                    h.setBodyPose(HeathcliffNpc.POSE_SWING);
                    h.setSwingTicks(5);
                    return h;
                }));
                if (w == 66) grab(mc, shot + "_swing");
                if (w == 68) mc.setScreen(new MobSheet(l -> ModEntities.HEATHCLIFF.get().create(l)).zoom(2.6f).focus(1.55f));
                if (w == 88) grab(mc, shot + "_face");
                if (w == 90) mc.setScreen(new MobSheet(l -> {
                    Zombie z = EntityType.ZOMBIE.create(l);
                    GhostLayer.GHOSTS.add(z.getId());
                    return z;
                }));
                if (w == 110) grab(mc, shot + "_ghost_zombie");
                if (w == 112) mc.setScreen(null);
            }
            case "wh_swing" -> {
                for (int k = 0; k < 3; k++) {
                    int at = 2 + k * 22, tick = new int[]{3, 5, 7}[k];
                    if (w == at) mc.setScreen(new MobSheet(l -> {
                        HeathcliffNpc h = ModEntities.HEATHCLIFF.get().create(l);
                        h.setBodyPose(HeathcliffNpc.POSE_SWING);
                        h.setSwingTicks(tick);
                        return h;
                    }));
                    if (w == at + 18) grab(mc, shot + "_t" + tick);
                }
                if (w == 68) mc.setScreen(null);
            }
            case "wh_ghost" -> {
                // a ghost of the hunt in armour with a sword, close, from below, the side and above (no own colours from any angle)
                if (w == 2) onServer(server, p -> {
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    ServerLevel level = p.serverLevel();
                    Zombie z = EntityType.ZOMBIE.create(level);
                    z.moveTo(p.getX() + 3, p.getY(), p.getZ(), 90, 0);
                    z.setYHeadRot(90);
                    z.yBodyRot = 90;
                    z.setNoAi(true);
                    z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
                    z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_CHESTPLATE));
                    z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
                    level.addFreshEntity(z);
                    WildHunt.makeGhost(z, -1);
                    ghost = z;
                    look(p, z.position().add(-2.2, 0.25, 1.2), z.position().add(0, 1.4, 0));
                });
                if (w == 40) grab(mc, shot + "_below");
                if (w == 42) onServer(server, p -> look(p, ghost.position().add(0.3, 1.5, 2.6), ghost.position().add(0, 1.2, 0)));
                if (w == 70) grab(mc, shot + "_side");
                if (w == 72) onServer(server, p -> look(p, ghost.position().add(-1.6, 3.6, -1.4), ghost.position().add(0, 1.0, 0)));
                if (w == 100) grab(mc, shot + "_above");
                if (w == 102) onServer(server, p -> look(p, ghost.position().add(-2.4, 1.5, -0.4), ghost.position().add(0, 1.2, 0)));
                if (w == 130) grab(mc, shot + "_front");
                if (w == 140) onServer(server, p -> ghost.discard());
            }
            case "wh_event" -> {
                if (w == 2) onServer(server, p -> {
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    WildHunt.setMetLimbus(p);
                    WildHunt.setRescueDone(p, false);
                    p.serverLevel().setWeatherParameters(0, 24000, true, true);
                    boolean ok = WildHuntEvent.start(p);
                    heath = WildHuntEvent.heathcliffOf(p);
                    log("event: met " + WildHunt.metLimbus(p) + " | thundering " + p.serverLevel().isThundering() + " | scene " + ok
                            + (heath == null ? "" : " | heathcliff at " + heath.blockPosition() + " (" + (int) heath.distanceTo(p) + " blocks) hp " + heath.getHealth()));
                });
                if (w == 8) onServer(server, p -> {
                    if (heath == null) return;
                    // from afar: the smoke column over the wreck
                    Vec3 d = heath.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                    look(p, heath.position().subtract(d.scale(46)).add(0, 14, 0), heath.position().add(0, 6, 0));
                });
                if (w == 70) grab(mc, shot + "_from_afar");
                if (w == 72) onServer(server, p -> {
                    if (heath == null) return;
                    LimbusBus bus = WildHuntEvent.busOf(p);
                    Vec3 c = heath.position();
                    Vec3 away = bus == null ? new Vec3(1, 0, 0) : c.subtract(bus.position()).multiply(1, 0, 1).normalize();
                    look(p, c.add(away.scale(13)).add(0, 3.2, 0), c.add(0, 1.0, 0));
                    log("event: phase " + WildHuntEvent.phaseOf(p) + " (0 placed) at " + (int) p.distanceTo(heath));
                });
                if (w == 100) grab(mc, shot + "_scene");
                if (w == 102) onServer(server, p -> {
                    Vec3 c = heath.position();
                    Vec3 away = c.subtract(WildHuntEvent.busOf(p).position()).multiply(1, 0, 1).normalize();
                    look(p, c.add(away.scale(4.5)).add(0, 1.65, 0), c.add(0, 1.55, 0));
                });
                if (w == 130) grab(mc, shot + "_greet");
                if (w == 132) onServer(server, p -> log("event: phase " + WildHuntEvent.phaseOf(p) + " (1 greeting)"));
                if (w == 200) onServer(server, p -> {
                    log("event: phase " + WildHuntEvent.phaseOf(p) + " (2 waves) wave " + WildHuntEvent.waveOf(p) + " hunters " + WildHuntEvent.huntersOf(p).size());
                    Vec3 c = heath.position();
                    look(p, c.add(9, 6, 9), c.add(0, 0.8, 0));
                });
                if (w == 240) grab(mc, shot + "_wave0");
                if (w == 250) onServer(server, p -> log("event: wave0 heathcliff hp " + (int) heath.getHealth() + " hunters " + WildHuntEvent.huntersOf(p).stream()
                        .map(m -> m.getType().toShortString() + "@" + (int) m.distanceTo(heath) + (m.getTarget() == heath ? "->H" : "")).toList()));
                for (int k = 0; k < 3; k++) {
                    int kill = 260 + k * 150, look = kill + 110;
                    if (w == kill) onServer(server, p -> {
                        List<Mob> hs = WildHuntEvent.huntersOf(p);
                        for (Mob m : hs) m.hurt(p.damageSources().magic(), 10000);
                        log("event: cleared " + hs.size() + " hunters, wave " + WildHuntEvent.waveOf(p));
                    });
                    if (k < 2 && w == look) {
                        int kk = k;
                        onServer(server, p -> log("event: wave " + WildHuntEvent.waveOf(p) + " hunters " + WildHuntEvent.huntersOf(p).stream().map(m -> m.getType().toShortString()).toList()));
                        if (w == look) grab(mc, shot + "_wave" + (kk + 1));
                    }
                }
                if (w == 720) onServer(server, p -> log("event: phase " + WildHuntEvent.phaseOf(p) + " (3 cleared) heathcliff alive " + heath.isAlive()));
            }
            case "wh_fail" -> {
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    boolean ok = WildHuntEvent.start(p);
                    heath = WildHuntEvent.heathcliffOf(p);
                    Vec3 c = heath.position();
                    Vec3 away = c.subtract(WildHuntEvent.busOf(p).position()).multiply(1, 0, 1).normalize();
                    look(p, c.add(away.scale(6)).add(0, 2, 0), c.add(0, 1, 0));
                    log("fail: new scene " + ok);
                });
                if (w == 140) onServer(server, p -> log("fail: phase " + WildHuntEvent.phaseOf(p) + " wave " + WildHuntEvent.waveOf(p)));
                if (w == 150) onServer(server, p -> {
                    heath.hurt(p.damageSources().magic(), 10000);
                    log("fail: heathcliff struck down, alive " + heath.isAlive());
                });
                if (w == 160) onServer(server, p -> log("fail: phase " + WildHuntEvent.phaseOf(p) + " (4 failed) hunters " + WildHuntEvent.huntersOf(p).size()));
                if (w == 170) grab(mc, shot + "_failed");
                if (w == 300) onServer(server, p -> log("fail: scene " + (WildHuntEvent.phaseOf(p) < 0 ? "gone" : "still here " + WildHuntEvent.phaseOf(p))));
            }
            case "wh_fight" -> {
                // he walks back to his spot twice (bat on his shoulder), greets, then fights the first wave alone
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    p.setInvisible(true);
                    WildHunt.setMetLimbus(p);
                    WildHunt.setRescueDone(p, false);
                    p.serverLevel().setWeatherParameters(0, 24000, true, true);
                    WildHuntEvent.start(p);
                    heath = WildHuntEvent.heathcliffOf(p);
                    Vec3 c = heath.position();
                    Vec3 away = c.subtract(WildHuntEvent.busOf(p).position()).multiply(1, 0, 1).normalize();
                    camYaw0 = Math.atan2(away.z, away.x) + 0.5;
                    look(p, c.add(away.scale(18)).add(0, 6, 0), c);
                    heathId = heath.getId();
                    log("fight: scene, heathcliff " + heathId);
                });
                if (w == 20) onServer(server, p -> {
                    // stepped off: he walks back to his spot by the bus
                    Vec3 side = heath.position().subtract(WildHuntEvent.busOf(p).position()).multiply(1, 0, 1).normalize();
                    heath.teleportTo(heath.getX() - side.z * 7, heath.getY(), heath.getZ() + side.x * 7);
                    server.tickRateManager().setTickRate(10);
                });
                if (w == 30) {
                    camFocus = null;
                    tt = 0;
                    startRecording(mc, "wh_fight");
                    log("fight: mark walk1 tick " + tt);
                }
                if (tt >= 0) CinematicCamera.play(FIGHT_CAM);
                if (w == 160) onServer(server, p -> {
                    Vec3 side = heath.position().subtract(WildHuntEvent.busOf(p).position()).multiply(1, 0, 1).normalize();
                    heath.teleportTo(heath.getX() + side.z * 7 + side.x * 2, heath.getY(), heath.getZ() - side.x * 7 + side.z * 2);
                    log("fight: mark walk2 tick " + tt);
                });
                if (w == 300) onServer(server, p -> {
                    Vec3 c = heath.position();
                    Vec3 away = c.subtract(WildHuntEvent.busOf(p).position()).multiply(1, 0, 1).normalize();
                    look(p, c.add(away.scale(6)).add(0, 5, 0), c.add(0, 1.5, 0));
                    log("fight: mark greet tick " + tt);
                });
                // once he's spoken, out of the hunt's reach (the camera is the director's, not the player's eyes)
                if (w == 330) onServer(server, p -> {
                    log("fight: phase " + WildHuntEvent.phaseOf(p));
                    look(p, heath.position().add(0, 24, 0), heath.position());
                });
                if (w == 400) onServer(server, p -> log("fight: mark wave tick " + tt + " hunters " + WildHuntEvent.huntersOf(p).size()));
                if (w % 100 == 50 && w > 400) onServer(server, p -> log("fight: tick " + tt + " heathcliff hp " + (int) heath.getHealth()
                        + " hunters " + WildHuntEvent.huntersOf(p).size()));
                if (w == 1150) {
                    stopRecording();
                    tt = -1;
                    CinematicCamera.stop();
                    onServer(server, p -> {
                        server.tickRateManager().setTickRate(20);
                        log("fight: done, hunters left " + WildHuntEvent.huntersOf(p).size());
                    });
                }
            }
            case "wh_boss_looks" -> {
                // Erlking Heathcliff on a sheet, pose by pose (pose, tick)
                int[][] shots = {{ErlkingHeathcliff.P_IDLE, 0}, {ErlkingHeathcliff.P_READY, 0}, {ErlkingHeathcliff.P_OVERHEAD, 7},
                        {ErlkingHeathcliff.P_COFFIN, 6}, {ErlkingHeathcliff.P_THRUST, 9}, {ErlkingHeathcliff.P_GUARD, 10},
                        {ErlkingHeathcliff.P_VENGEANCE, 14}, {ErlkingHeathcliff.P_VENGEANCE, 35}, {ErlkingHeathcliff.P_VENGEANCE, 55},
                        {ErlkingHeathcliff.P_ULT, 87}, {ErlkingHeathcliff.P_MACE, 12}, {ErlkingHeathcliff.P_EXEC, 60}};
                String[] names = {"idle", "ready", "smackdown", "grudges", "thrust", "guard", "planted", "swing", "shut", "hanging_cut", "mace", "exec"};
                for (int k = 0; k < shots.length; k++) {
                    int at = 2 + k * 24;
                    byte pose = (byte) shots[k][0];
                    int tick = shots[k][1];
                    boolean wide = pose == ErlkingHeathcliff.P_VENGEANCE || pose == ErlkingHeathcliff.P_MACE || pose == ErlkingHeathcliff.P_COFFIN || pose == ErlkingHeathcliff.P_ULT;
                    if (w == at) mc.setScreen(new MobSheet(l -> {
                        var h = ModEntities.ERLKING_HEATHCLIFF.get().create(l);
                        h.pose(pose, tick);
                        // the coffin out in the world: shut over someone in front of him, or hanging on its chain
                        if (pose == ErlkingHeathcliff.P_VENGEANCE && tick >= ErlkingHeathcliff.V_SLAM)
                            h.coffinStill(ErlkingHeathcliff.COFFIN_SHUT, h.position().add(0, 0, 3.2));
                        if (pose == ErlkingHeathcliff.P_ULT) h.coffinStill(ErlkingHeathcliff.COFFIN_HANGING, h.position().add(0, 0.6, 2.6));
                        return h;
                    }).zoom(wide ? 0.6f : 0.85f));
                    if (w == at + 20) grab(mc, shot + "_" + names[k]);
                }
                if (w == 2 + 12 * 24) mc.setScreen(null);
            }
            case "wh_ghosts_looks" -> {
                // the Wild Hunt's ghosts in their own colours (in the fight they're drawn in the hunt's grey)
                String[] names = {"henchman", "josephine", "linton", "hindley", "lamenter"};
                for (int k = 0; k < 5; k++) {
                    int at = 2 + k * 24;
                    byte v = (byte) k;
                    if (w == at) mc.setScreen(new MobSheet(l -> {
                        var g = (v == com.slop.projectminecraft.wildhunt.WildHuntGhost.LAMENTER ? ModEntities.REAVED_LAMENTER : ModEntities.WILD_HUNT_GHOST).get().create(l);
                        g.setup(v, (byte) 0);
                        return g;
                    }).zoom(v == com.slop.projectminecraft.wildhunt.WildHuntGhost.LAMENTER ? 0.45f : 0.85f));
                    if (w == at + 20) grab(mc, shot + "_" + names[k]);
                }
                if (w == 124) mc.setScreen(null);
            }
            case "wh_lineup" -> {
                // everyone side by side at their in-game size (base Heathcliff for a person's height), from the front, 3/4, side
                if (w == 2) {
                    mc.options.hideGui = true;
                    onServer(server, p -> {
                        WildHuntEvent.stop(p);
                        ServerLevel l = p.serverLevel();
                        l.setDayTime(6000);
                        l.setWeatherParameters(24000, 0, false, false);
                        p.setGameMode(GameType.CREATIVE);
                        p.getAbilities().flying = true;
                        p.onUpdateAbilities();
                        lineAt = p.position().add(0, 0, 10);
                        LINEUP.forEach(net.minecraft.world.entity.Entity::discard);
                        LINEUP.clear();
                        double[] xs = {-9.0, -6.8, -4.6, -2.4, -0.2, 2.0, 5.6, 10.4};
                        for (int i = 0; i < xs.length; i++) {
                            double x = lineAt.x + xs[i], z = lineAt.z;
                            double y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
                            Mob m;
                            if (i == 0) m = ModEntities.HEATHCLIFF.get().create(l);
                            else if (i <= 4) {
                                var g = ModEntities.WILD_HUNT_GHOST.get().create(l);
                                g.setup((byte) (i - 1), (byte) 0);
                                m = g;
                            } else if (i == 5 || i == 7) m = ModEntities.ERLKING_HEATHCLIFF.get().create(l);
                            else {
                                var g = ModEntities.REAVED_LAMENTER.get().create(l);
                                g.setup(com.slop.projectminecraft.wildhunt.WildHuntGhost.LAMENTER, (byte) 0);
                                m = g;
                            }
                            if (m == null) continue;
                            m.moveTo(x, y, z, 180, 0);
                            m.setNoAi(true);
                            m.yBodyRot = 180;
                            m.yHeadRot = 180;
                            l.addFreshEntity(m);
                            LINEUP.add(m);
                            if (i == 7) {
                                // Erlking mounted, for Dullahan's size
                                var d = ModEntities.DULLAHAN.get().create(l);
                                d.moveTo(x, y, z, 180, 0);
                                d.setNoAi(true);
                                d.yBodyRot = 180;
                                l.addFreshEntity(d);
                                m.startRiding(d, true);
                                LINEUP.add(d);
                            }
                            log("lineup: " + m.getType().toShortString() + " hitbox " + m.getBbWidth() + " x " + m.getBbHeight());
                        }
                        look(p, lineAt.add(0, 1.4, -8.5), lineAt.add(0, 1.3, 0));
                    });
                }
                // base Heathcliff leaves when no scene owns him: put him back before each shot
                if (w == 18 || w == 48 || w == 78) onServer(server, p -> {
                    if (LINEUP.isEmpty() || LINEUP.get(0).isAlive()) return;
                    ServerLevel l = p.serverLevel();
                    var h = ModEntities.HEATHCLIFF.get().create(l);
                    Vec3 at = LINEUP.get(0).position();
                    h.moveTo(at.x, at.y, at.z, 180, 0);
                    h.setNoAi(true);
                    h.yBodyRot = 180;
                    h.yHeadRot = 180;
                    l.addFreshEntity(h);
                    LINEUP.set(0, h);
                });
                if (w == 26) grab(mc, shot + "_front");
                if (w == 30) onServer(server, p -> look(p, lineAt.add(-9, 2.6, -7), lineAt.add(0, 1.1, 0)));
                if (w == 56) grab(mc, shot + "_three_quarter");
                // human Hindley beside his wolf form, close (he stands at x -0.2, the wolf at +5)
                if (w == 60) onServer(server, p -> look(p, lineAt.add(2.7, 1.6, -6.4), lineAt.add(2.7, 1.5, 0)));
                if (w == 86) grab(mc, shot + "_hindley_vs_wolf");
                if (w == 100) {
                    mc.options.hideGui = false;
                    onServer(server, p -> {
                        LINEUP.forEach(e -> {
                            if (e.getVehicle() != null) e.stopRiding();
                            e.discard();
                        });
                        LINEUP.clear();
                    });
                }
            }
            case "wh_anims" -> {
                // on two white stages in the sky (on foot; on Dullahan): every animation from four angles, a frame a tick
                if (w == 2) {
                    mc.options.hideGui = true;
                    onServer(server, p -> {
                        WildHuntEvent.stop(p);
                        ServerLevel l = p.serverLevel();
                        l.setDayTime(6000);
                        l.setWeatherParameters(24000, 0, false, false);
                        p.setGameMode(GameType.SPECTATOR);
                        BlockPos base = p.blockPosition().offset(0, 50, 0);
                        for (int st = 0; st < 2; st++) {
                            BlockPos c = base.offset(st * 30, 0, 0);
                            for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++)
                                l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.WHITE_CONCRETE.defaultBlockState(), 3);
                            Vec3 at = new Vec3(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
                            var h = ModEntities.ERLKING_HEATHCLIFF.get().create(l);
                            h.moveTo(at.x, at.y, at.z, 0, 0);
                            h.setNoAi(true);
                            h.setInvulnerable(true);
                            h.yBodyRot = h.yHeadRot = 0;
                            l.addFreshEntity(h);
                            if (st == 1) {
                                var d = ModEntities.DULLAHAN.get().create(l);
                                d.moveTo(at.x, at.y, at.z, 0, 0);
                                d.setNoAi(true);
                                d.setInvulnerable(true);
                                d.yBodyRot = d.yHeadRot = 0;
                                l.addFreshEntity(d);
                                h.startRiding(d, true);
                                stageRide = at;
                                erlRide = h.getId();
                            } else {
                                stageFoot = at;
                                erlFoot = h.getId();
                            }
                        }
                        p.teleportTo(l, base.getX() + 15.5, base.getY() + 4, base.getZ() - 12, 0, 20);
                    });
                }
                if (w == ANIM_START - 5) CinematicCamera.play(ANIM_CAM);
                int at = ANIM_START;
                for (int ang : AnimList.ANGLES) for (Object[] a : AnimList.A) {
                    int n = (int) a[2], len = ANIM_LEAD + n;
                    if (w >= at && w < at + len) {
                        animScene(mc, w - at, ang, a);
                        return;
                    }
                    at += len;
                }
                if (w == at + 2) {
                    CinematicCamera.stop();
                    mc.options.hideGui = false;
                    log("anims: filmed " + AnimList.A.length + " animations from " + AnimList.ANGLES.length + " angles");
                }
            }
            case "id_ui" -> {
                // the inventory's side panel (the PDA slot, two gifts) beside two effects; the shattered-glass ID select
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    ServerLevel l = p.serverLevel();
                    l.setDayTime(6000);
                    p.setGameMode(GameType.SURVIVAL);
                    p.removeAllEffects();
                    p.getInventory().clearContent();
                    BlockPos c = new BlockPos(p.getBlockX(), 200, p.getBlockZ());
                    clearAbove(l, c, 16);
                    for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++)
                        l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    p.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putBoolean("pda", true);
                    t.putBoolean("pdaSlot", true);
                    t.putInt("extracted", 1);
                    t.putInt("synced", 1);
                    t.putInt("tier0", 3);
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                    com.slop.projectminecraft.identity.Identity.sync(p);
                    p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                    com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.DARKFLAME_PIPE.get()));
                    com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.PENDANT.get()));
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 6000, 1));
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 6000, 0));
                    log("ui: PDA only in its slot, carriesPda " + com.slop.projectminecraft.identity.Identity.carriesPda(p));
                });
                if (w == 30) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                if (w == 40) grab(mc, "ui_inventory");
                if (w == 50) mc.setScreen(new com.slop.projectminecraft.client.identity.IdentitySelectScreen());
                if (w == 51 || w == 53 || w == 56 || w == 75) grab(mc, "ui_select_" + w);
                if (w == 80 && mc.screen instanceof com.slop.projectminecraft.client.identity.IdentitySelectScreen sel) {
                    float[] at = sel.tourPoint(1);
                    double sc = mc.getWindow().getGuiScale();
                    org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), at[0] * sc, at[1] * sc);
                }
                if (w == 92) grab(mc, "ui_select_hover");
                if (w == 96 && mc.screen instanceof com.slop.projectminecraft.client.identity.IdentitySelectScreen sel) sel.tourChoose(0);
                if (w == 97 || w == 99 || w == 102) grab(mc, "ui_select_pick_" + w);
                if (w == 120) onServer(server, p -> log("ui: after the pick, wearing " + com.slop.projectminecraft.identity.Identity.active(p)));
                // with Extra Armor Slots loaded: a normal and an extra helmet, through an ID and back: still one of each
                if (w == 30) onServer(server, p -> {
                    extraHelmet(p, net.minecraft.world.item.ItemStack.EMPTY);   // (else Extra Armor sends the next line to its slot)
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
                    extraHelmet(p, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET));
                    log("ui: helmets before " + helmets(p));
                });
                if (w == 124) onServer(server, p -> log("ui: helmets as the ID " + helmets(p)));
                if (w == 126) onServer(server, p -> {
                    var d = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
                    d.remove("switched");
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, d);
                    com.slop.projectminecraft.identity.Identity.transform(p, -1);
                    log("ui: helmets back as yourself " + helmets(p));
                });
                if (w == 130) mc.setScreen(null);
            }
            case "mirror_ui" -> {
                // Faust's Mirror terminal, Limbus-style: opening, hover, the extract and two upties (their cutscenes), the tabs, a dark world, other GUI scales
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    ServerLevel l = p.serverLevel();
                    l.setDayTime(18000);
                    p.setGameMode(GameType.SURVIVAL);
                    p.removeAllEffects();
                    p.getInventory().clearContent();
                    BlockPos c = new BlockPos(p.getBlockX(), 200, p.getBlockZ());
                    clearAbove(l, c, 16);
                    for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++)
                        l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    p.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putBoolean("pda", true);
                    t.putBoolean("vision", true);
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                    com.slop.projectminecraft.identity.Identity.sync(p);
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get(), 16));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_HELMET));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD));
                    com.slop.projectminecraft.abno.Enkephalin.get(l).add(server, 400);
                    log("mirror: setup, threads 16, tier " + com.slop.projectminecraft.identity.WildHuntKit.tier(p));
                });
                // (the terminal command lets its buttons work away from the bus)
                if (w == 10) onServer(server, p -> server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "projectminecraft identity terminal"));
                if (w >= 11 && w <= 26) grab(mc, "mirror_open_" + w);
                if (w == 40) grab(mc, "mirror_new");
                if (w == 44) mirrorPoint(mc, "extract", false);
                if (w == 50) grab(mc, "mirror_hover");
                if (w == 52) onServer(server, p -> com.slop.projectminecraft.identity.Identity.extract(p, 0));
                if (w >= 53 && w <= 117 && w % 2 == 1) grab(mc, "mirror_extract_" + w);
                if (w == 120) onServer(server, p -> log("mirror: extracted " + com.slop.projectminecraft.identity.Identity.extracted(p) + " threads " + p.getInventory().countItem(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get())));
                if (w == 125) onServer(server, p -> {
                    var d = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
                    d.putInt("synced", 1);
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, d);
                    com.slop.projectminecraft.identity.Identity.sync(p);
                    com.slop.projectminecraft.identity.Identity.openTerminal(p);
                });
                if (w == 134) grab(mc, "mirror_extracted");
                if (w == 138) mirrorPoint(mc, "uptie", false);
                if (w == 140) onServer(server, com.slop.projectminecraft.identity.WildHuntKit::uptie);
                if (w >= 141 && w <= 215 && w % 2 == 1) grab(mc, "mirror_uptie_" + w);
                if (w == 222) mirrorPoint(mc, "tab1", true);
                if (w == 224 || w == 228 || w == 236) grab(mc, "mirror_tab_" + w);
                if (w == 230) mirrorPoint(mc, "skill2", true);
                if (w == 238) mirrorPoint(mc, "tab2", true);
                if (w == 240) onServer(server, p -> {
                    com.slop.projectminecraft.identity.WildHuntKit.uptie(p);
                    log("mirror: tier " + com.slop.projectminecraft.identity.WildHuntKit.tier(p) + " threads " + p.getInventory().countItem(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get()));
                });
                if (w >= 262 && w <= 300 && w % 3 == 0) grab(mc, "mirror_uptie3_" + w);
                if (w == 320) grab(mc, "mirror_tier3");
                if (w == 322) mirrorPoint(mc, "world2", true);
                if (w == 330) grab(mc, "mirror_unknown");
                if (w >= 332 && w <= 334) mirrorPoint(mc, "world0", true);
                if (w == 336) {
                    mirrorScale = mc.options.guiScale().get();
                    mc.options.guiScale().set(3);
                    mc.resizeDisplay();
                }
                if (w == 344) grab(mc, "mirror_scale3");
                if (w == 346) {
                    mc.options.guiScale().set(4);
                    mc.resizeDisplay();
                }
                if (w == 354) grab(mc, "mirror_scale4");
                if (w == 356) {
                    mc.options.guiScale().set(mirrorScale);
                    mc.resizeDisplay();
                }
                if (w == 358 || w == 366) mirrorPoint(mc, "icon1", true);
                if (w == 364) grab(mc, "mirror_info");
                if (w == 368 || w == 382) mirrorPoint(mc, "icon4", true);
                if (w == 378) grab(mc, "mirror_expand");
                if (w == 392) mc.setScreen(null);
            }
            case "id_fp" -> {
                // the first-person swing, every tick of it; the 5 Coffin rule; the ID's armour
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    ServerLevel l = p.serverLevel();
                    l.setDayTime(6000);
                    l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
                    p.setGameMode(GameType.SURVIVAL);
                    p.removeAllEffects();
                    p.getInventory().clearContent();
                    BlockPos c = new BlockPos(p.getBlockX(), 200, p.getBlockZ());
                    clearAbove(l, c, 16);
                    for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++)
                        l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    p.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putBoolean("pda", true);
                    t.putInt("extracted", 1);
                    t.putInt("synced", 1);
                    t.putInt("tier0", 3);
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                    log("fp: armour before " + p.getArmorValue());
                    com.slop.projectminecraft.identity.Identity.transform(p, 0);
                    p.removeEffect(net.minecraft.world.effect.MobEffects.CONFUSION);
                    log("fp: armour as the ID " + p.getArmorValue() + " toughness " + p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS));
                    // the rule: 5 -> 6 raises nothing, 6 -> 7 raises one and drops to 5
                    for (int start : new int[]{5, 6}) {
                        com.slop.projectminecraft.identity.WildHuntKit.tourSetup(p, 3, start);
                        var z = net.minecraft.world.entity.EntityType.HUSK.create(l);
                        z.moveTo(p.getX() + 2, p.getY(), p.getZ() + 2, 0, 0);
                        l.addFreshEntity(z);
                        z.hurt(p.damageSources().playerAttack(p), 1000);
                        int allies = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(10), m -> m.getTags().contains("projectminecraft_erlking_ally")).size();
                        log("fp: kill at " + start + " Coffin -> now " + com.slop.projectminecraft.identity.WildHuntKit.coffin(p) + ", risen " + allies);
                    }
                    for (var m : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(10))) m.discard();
                });
                if (w == 60) onServer(server, p -> {
                    com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                    com.slop.projectminecraft.identity.WildHuntKit.swing(p);
                });
                if (w >= 61 && w <= 74) grab(mc, String.format("fp_swing_%02d", w - 60));
                if (w == 120) onServer(server, p -> {
                    var d = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
                    d.remove("switched");
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, d);
                    com.slop.projectminecraft.identity.Identity.transform(p, -1);
                    log("fp: armour back to yourself " + p.getArmorValue());
                });
            }
            case "id_fixes2" -> {
                // round two: the risen never hurt you (a slime's touch, a creeper's burst, no ghostly cloud after), Lament from
                // the saddle, three ghostly Dullahans in a triangle, and first person again
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    ServerLevel l = p.serverLevel();
                    l.setDayTime(6000);
                    l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
                    p.setGameMode(GameType.SURVIVAL);
                    p.removeAllEffects();
                    p.setHealth(p.getMaxHealth());
                    p.getInventory().clearContent();
                    BlockPos c = new BlockPos(p.getBlockX(), 200, p.getBlockZ());
                    clearAbove(l, c, 16);
                    for (int dx = -14; dx <= 14; dx++) for (int dz = -14; dz <= 14; dz++)
                        l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    p.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putBoolean("pda", true);
                    t.putInt("extracted", 1);
                    t.putInt("synced", 1);
                    t.putInt("tier0", 3);
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                    com.slop.projectminecraft.identity.Identity.transform(p, 0);
                    p.removeEffect(net.minecraft.world.effect.MobEffects.CONFUSION);
                });
                if (w == 70) onServer(server, p -> {
                    ServerLevel l = p.serverLevel();
                    p.setHealth(p.getMaxHealth() - 2);
                    // a slime and a creeper killed at 5 Coffin each: both rise for you
                    for (var type : new net.minecraft.world.entity.EntityType<?>[]{net.minecraft.world.entity.EntityType.SLIME, net.minecraft.world.entity.EntityType.CREEPER}) {
                        com.slop.projectminecraft.identity.WildHuntKit.tourSetup(p, 3, 6);
                        var m = (net.minecraft.world.entity.Mob) type.create(l);
                        if (m instanceof net.minecraft.world.entity.monster.Slime sl) sl.setSize(2, true);
                        m.moveTo(p.getX() + 1.0, p.getY(), p.getZ() + 1.0, 0, 0);
                        l.addFreshEntity(m);
                        m.hurt(p.damageSources().playerAttack(p), 1000);
                    }
                    var allies = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(10), m -> m.getTags().contains("projectminecraft_erlking_ally"));
                    log("fix2: risen " + allies.size() + " " + allies.stream().map(m -> m.getType().toShortString()).toList() + " player hp " + (int) p.getHealth());
                    for (var m : allies) {
                        m.teleportTo(p.getX() + 0.3, p.getY(), p.getZ() + 0.3);
                        if (m instanceof net.minecraft.world.entity.monster.Creeper cr) cr.ignite();
                    }
                });
                if (w == 130) onServer(server, p -> {
                    int clouds = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class, p.getBoundingBox().inflate(10)).size();
                    log("fix2: after the slime touched and the creeper burst: player hp " + (int) p.getHealth() + " (was 18) ghost on you "
                            + com.slop.projectminecraft.wildhunt.WildHunt.isGhost(p) + " clouds " + clouds);
                    for (var m : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(10), m -> m.getTags().contains("projectminecraft_erlking_ally"))) m.discard();
                });
                if (w == 140) onServer(server, com.slop.projectminecraft.identity.WildHuntKit::mount);
                if (w == 170) onServer(server, p -> {
                    var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                    Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
                    z.moveTo(p.getX() + f.x * 4, p.getVehicle() == null ? p.getY() : p.getVehicle().getY(), p.getZ() + f.z * 4, 180, 0);
                    z.setNoAi(true);
                    z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                    z.setHealth(200);
                    p.serverLevel().addFreshEntity(z);
                    com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                    com.slop.projectminecraft.identity.Identity.action(p, com.slop.projectminecraft.identity.Identity.A_USE, 1, 0);
                    log("fix2: sneak + right-click in the saddle: " + com.slop.projectminecraft.identity.WildHuntKit.debugSkill(p));
                });
                if (w == 246) onServer(server, p -> {
                    com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                    com.slop.projectminecraft.identity.Identity.action(p, com.slop.projectminecraft.identity.Identity.A_USE, 0, 0);
                });
                if (w == 250) {
                    idCam = 160;
                    CinematicCamera.play(ID_CAM);
                    mc.options.hideGui = true;
                }
                if (w == 284) onServer(server, p -> log("fix2: mounted Procession's ghosts: "
                        + p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.wildhunt.Dullahan.class, p.getBoundingBox().inflate(30), d -> d.getFirstPassenger() == null).size()));
                if (w == 286 || w == 292) grab(mc, "fix2_ghost_dullahans_" + w);
                if (w == 300) {
                    CinematicCamera.stop();
                    mc.options.hideGui = false;
                    onServer(server, p -> {
                        com.slop.projectminecraft.identity.WildHuntKit.mount(p);
                        com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                        com.slop.projectminecraft.identity.WildHuntKit.swing(p);
                    });
                }
                if (w == 302 || w == 304 || w == 306 || w == 309) grab(mc, "fix2_fp_behead_" + w);
            }
            case "id_fixes" -> {
                // the play-test's bugs, checked: the inventory put away and back, a lethal blow knocking you out of the ID, the dead
                // rising at 5 Coffin, sneaking on Dullahan, the saddle's blows landing, and first person
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    ServerLevel l = p.serverLevel();
                    l.setDayTime(6000);
                    l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
                    p.setGameMode(GameType.SURVIVAL);
                    p.removeAllEffects();
                    p.setHealth(p.getMaxHealth());
                    p.getInventory().clearContent();
                    BlockPos c = new BlockPos(p.getBlockX(), 200, p.getBlockZ());
                    clearAbove(l, c, 16);
                    for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++)
                        l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    p.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putBoolean("pda", true);
                    t.putInt("extracted", 1);
                    t.putInt("synced", 1);
                    t.putInt("tier0", 3);
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE, 7));
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
                    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
                    log("fix: before " + invSummary(p));
                    com.slop.projectminecraft.identity.Identity.transform(p, 0);
                    log("fix: as the ID " + invSummary(p) + " active " + com.slop.projectminecraft.identity.Identity.active(p));
                });
                if (w == 316) onServer(server, p -> {
                    var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                    z.moveTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
                    p.serverLevel().addFreshEntity(z);
                    p.invulnerableTime = 0;
                    p.hurt(p.damageSources().mobAttack(z), 1000);
                    log("fix: after the lethal blow: alive " + p.isAlive() + " hp " + (int) p.getHealth() + " active " + com.slop.projectminecraft.identity.Identity.active(p)
                            + " weak " + p.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) + " speed " + p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED)
                            + " regen " + p.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION) + " | " + invSummary(p));
                    z.discard();
                });
                if (w == 20) onServer(server, p -> {
                    p.teleportTo(p.serverLevel(), p.getX() - 2, p.getY(), p.getZ(), 0, 0);
                    p.removeAllEffects();
                    var d = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
                    d.remove("switched");
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, d);
                    com.slop.projectminecraft.identity.Identity.transform(p, 0);
                    com.slop.projectminecraft.identity.WildHuntKit.tourSetup(p, 3, 5);
                    var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                    z.moveTo(p.getX(), p.getY(), p.getZ() + 3, 180, 0);
                    p.serverLevel().addFreshEntity(z);
                    z.hurt(p.damageSources().playerAttack(p), 1000);
                    int allies = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(10), m -> m.getTags().contains("projectminecraft_erlking_ally")).size();
                    log("fix: kill at 5 Coffin: coffin now " + com.slop.projectminecraft.identity.WildHuntKit.coffin(p) + " risen allies " + allies);
                    com.slop.projectminecraft.identity.WildHuntKit.tourSetup(p, 3, 3);
                    var z2 = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                    z2.moveTo(p.getX() + 1, p.getY(), p.getZ() + 3, 180, 0);
                    p.serverLevel().addFreshEntity(z2);
                    z2.hurt(p.damageSources().playerAttack(p), 1000);
                    allies = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(10), m -> m.getTags().contains("projectminecraft_erlking_ally")).size();
                    log("fix: kill at 3 Coffin: coffin now " + com.slop.projectminecraft.identity.WildHuntKit.coffin(p) + " risen allies " + allies + " (should still be 1)");
                });
                if (w == 30) onServer(server, com.slop.projectminecraft.identity.WildHuntKit::mount);
                if (w == 60) onServer(server, p -> p.setShiftKeyDown(true));
                if (w == 70) onServer(server, p -> {
                    log("fix: sneaking on Dullahan: still riding " + (p.getVehicle() != null));
                    p.setShiftKeyDown(false);
                    if (p.getVehicle() == null) return;
                    var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                    Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
                    z.moveTo(p.getX() + f.x * 3.5, p.getVehicle().getY(), p.getZ() + f.z * 3.5, 180, 0);
                    z.setNoAi(true);
                    p.serverLevel().addFreshEntity(z);
                    kitHusk = z;
                    com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                    com.slop.projectminecraft.identity.WildHuntKit.swing(p);
                });
                if (w == 90) onServer(server, p -> {
                    log("fix: the saddle dash: husk hp " + (kitHusk == null ? -1 : (int) kitHusk.getHealth()) + " of 20");
                    com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                    com.slop.projectminecraft.identity.WildHuntKit.useSword(p, false);
                });
                if (w == 150) onServer(server, p -> {
                    log("fix: mounted Procession: husk " + (kitHusk == null ? "-" : kitHusk.isAlive() ? "hp " + (int) kitHusk.getHealth() : "dead"));
                    com.slop.projectminecraft.identity.WildHuntKit.mount(p);
                    log("fix: B gets down: riding " + (p.getVehicle() != null));
                });
                if (w == 170) onServer(server, p -> {
                    com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                    com.slop.projectminecraft.identity.WildHuntKit.swing(p);
                });
                if (w == 172 || w == 175 || w == 178) grab(mc, "fp_behead_" + w);
                if (w == 190) onServer(server, p -> {
                    var z = net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
                    Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
                    z.moveTo(p.getX() + f.x * 4, p.getY(), p.getZ() + f.z * 4, 180, 0);
                    z.setNoAi(true);
                    z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                    z.setHealth(200);
                    p.serverLevel().addFreshEntity(z);
                    com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                    com.slop.projectminecraft.identity.WildHuntKit.useSword(p, true);
                });
                if (w == 194 || w == 202 || w == 212 || w == 220 || w == 236 || w == 244 || w == 248) grab(mc, "fp_requiem_" + w);
                if (w == 270) onServer(server, p -> {
                    com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                    com.slop.projectminecraft.identity.WildHuntKit.useSword(p, false);
                });
                if (w == 284 || w == 296 || w == 308) grab(mc, "fp_procession_" + w);
            }
            case "id_ride" -> {
                // the seat on Dullahan, and the secret: a horse named Dullahan wears its look
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    ServerLevel l = p.serverLevel();
                    l.setDayTime(6000);
                    p.setGameMode(GameType.SURVIVAL);
                    p.removeAllEffects();
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                    p.getInventory().clearContent();
                    BlockPos c = new BlockPos(p.getBlockX(), 200, p.getBlockZ());
                    clearAbove(l, c, 16);
                    for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++)
                        l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    p.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putBoolean("pda", true);
                    t.putInt("extracted", 1);
                    t.putInt("synced", 1);
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                    com.slop.projectminecraft.identity.Identity.transform(p, 0);
                    p.removeEffect(net.minecraft.world.effect.MobEffects.CONFUSION);
                });
                if (w == 10) {
                    mc.options.hideGui = true;
                    idCam = 90;
                    CinematicCamera.play(ID_CAM);
                }
                if (w == 14) onServer(server, com.slop.projectminecraft.identity.WildHuntKit::mount);
                if (w == 50) grab(mc, "ride_dullahan_side");
                if (w == 54) idCam = 30;
                if (w == 62) grab(mc, "ride_dullahan_front");
                if (w == 66) onServer(server, p -> {
                    com.slop.projectminecraft.identity.WildHuntKit.mount(p);    // down
                    com.slop.projectminecraft.identity.Identity.transform(p, -1);
                });
                if (w == 80) onServer(server, p -> {
                    var h = net.minecraft.world.entity.EntityType.HORSE.create(p.serverLevel());
                    if (h == null) return;
                    h.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
                    h.setTamed(true);
                    h.setCustomName(net.minecraft.network.chat.Component.literal("Dullahan"));
                    h.equipSaddle(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SADDLE), null);
                    p.serverLevel().addFreshEntity(h);
                    p.startRiding(h, true);
                });
                if (w == 96) idCam = 90;
                if (w == 104) grab(mc, "ride_horse_dullahan_side");
                if (w == 108) idCam = 30;
                if (w == 116) grab(mc, "ride_horse_dullahan_front");
                if (w == 120) onServer(server, p -> {
                    var h = p.getVehicle();
                    p.stopRiding();
                    if (h != null) h.discard();
                    var n = net.minecraft.world.entity.EntityType.HORSE.create(p.serverLevel());
                    if (n != null) {
                        n.moveTo(p.getX() + 3, p.getY(), p.getZ() + 3, 0, 0);
                        p.serverLevel().addFreshEntity(n);
                    }
                });
                if (w == 130) grab(mc, "ride_plain_horse_still_horse");
                if (w == 140) CinematicCamera.stop();
            }
            case "id_runs" -> {
                // the terminal's last two: uptie (I to II to III, Threads each) and a Thread run (PE for three waves, Thread back)
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    ServerLevel l = p.serverLevel();
                    l.setDayTime(18000);
                    l.setWeatherParameters(24000, 0, false, false);
                    l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
                    p.setGameMode(GameType.SURVIVAL);
                    p.removeAllEffects();
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 20 * 600, 0, false, false));
                    p.getInventory().clearContent();
                    BlockPos c = new BlockPos(p.getBlockX(), 200, p.getBlockZ());   // (a fixed height: stacking up each run went past the world's top)
                    clearAbove(l, c, 32);
                    for (int dx = -20; dx <= 20; dx++) for (int dz = -20; dz <= 20; dz++)
                        l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    p.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putBoolean("pda", true);
                    t.putBoolean("vision", true);
                    t.putInt("extracted", 1);
                    t.putInt("synced", 1);
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get(), 8));
                    com.slop.projectminecraft.abno.Enkephalin.get(l).add(server, 400);
                    com.slop.projectminecraft.identity.Identity.transform(p, 0);
                    p.removeEffect(net.minecraft.world.effect.MobEffects.CONFUSION);
                    log("runs: setup tier " + com.slop.projectminecraft.identity.WildHuntKit.tier(p) + " pe " + com.slop.projectminecraft.abno.Enkephalin.get(l).amount());
                });
                if (w == 8) {
                    mc.options.hideGui = false;
                    idCam = 180;
                    CinematicCamera.play(ID_CAM);
                }
                if (w == 12) onServer(server, p -> log("runs: bus called " + com.slop.projectminecraft.identity.BusCalls.call(p)));
                if (w > 12 && w < 114 && w % 8 == 0) onServer(server, p -> log("runs: bus " + com.slop.projectminecraft.identity.BusCalls.debug(p) + " player at " + p.blockPosition()));
                if (w == 114) onServer(server, p -> {
                    log("runs: at bus " + com.slop.projectminecraft.identity.BusCalls.atBus(p) + " " + com.slop.projectminecraft.identity.BusCalls.debug(p));
                    com.slop.projectminecraft.identity.Identity.openTerminal(p);
                });
                if (w == 164) grab(mc, "runs_terminal_tier1");
                if (w == 130) onServer(server, com.slop.projectminecraft.identity.WildHuntKit::uptie);
                if (w == 140) grab(mc, "runs_terminal_tier2");
                if (w == 146) onServer(server, com.slop.projectminecraft.identity.WildHuntKit::uptie);
                if (w == 156) {
                    grab(mc, "runs_terminal_tier3");
                    onServer(server, p -> log("runs: tier " + com.slop.projectminecraft.identity.WildHuntKit.tier(p) + " threads left " + p.getInventory().countItem(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get())));
                }
                if (w == 124) onServer(server, p -> {
                    com.slop.projectminecraft.identity.ThreadRuns.start(p, 0);
                    log("runs: started " + com.slop.projectminecraft.identity.ThreadRuns.running(p) + " pe " + com.slop.projectminecraft.abno.Enkephalin.get(p.serverLevel()).amount());
                });
                if (w == 170) idCam = 30;
                // each wave: let it come, then cut it down (the player's blows)
                if (w > 180 && w < 440 && w % 20 == 0) onServer(server, p -> {
                    var mobs = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(24), m -> m.getTags().contains("projectminecraft_thread_run"));
                    if (w % 40 == 0) log("runs: wave mobs " + mobs.size() + " running " + com.slop.projectminecraft.identity.ThreadRuns.running(p));
                    if (!mobs.isEmpty() && w % 60 == 0) for (var m : mobs) m.hurt(p.damageSources().playerAttack(p), 1000);
                });
                if (w == 210 || w == 300) grab(mc, "runs_wave_" + w);
                if (w == 440) {
                    onServer(server, p -> log("runs: done; threads " + p.getInventory().countItem(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get())));
                    grab(mc, "runs_end");
                    CinematicCamera.stop();
                }
            }
            case "id_kit" -> {
                // the Wild Hunt kit, filmed: Beheading, Requiem, the Erlking called (a kill rises to fight for you), Lament, Mourn,
                // and Despair, then Memorial Procession: Dullahan, a ride, and down again; the HUD once
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    ServerLevel l = p.serverLevel();
                    l.setDayTime(6000);
                    l.setWeatherParameters(24000, 0, false, false);
                    l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
                    p.setGameMode(GameType.SURVIVAL);
                    p.setInvisible(false);
                    p.removeAllEffects();
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                    p.getInventory().clearContent();
                    BlockPos c = new BlockPos(p.getBlockX(), 200, p.getBlockZ());   // (a fixed height: stacking up each run went past the world's top)
                    clearAbove(l, c, 32);
                    for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 30; dz++)
                        l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    p.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
                    var t = new net.minecraft.nbt.CompoundTag();
                    t.putBoolean("pda", true);
                    t.putBoolean("vision", true);
                    t.putInt("extracted", 1);
                    t.putInt("synced", 1);
                    t.putInt("tier0", 3);   // (Requiem is tier III)
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                    p.getInventory().selected = 0;
                    com.slop.projectminecraft.identity.Identity.transform(p, 0);
                    com.slop.projectminecraft.identity.WildHuntKit.tourSetup(p, 3, 4);
                    log("kit: setup active " + com.slop.projectminecraft.identity.Identity.active(p) + " pda " + com.slop.projectminecraft.identity.Identity.carriesPda(p)
                            + " synced " + com.slop.projectminecraft.identity.Identity.synced(p) + " main " + p.getMainHandItem());
                    p.removeEffect(net.minecraft.world.effect.MobEffects.CONFUSION);
                    kitDummies(l, new Vec3(c.getX() + 0.5, c.getY(), c.getZ() + 3.2));
                });
                if (w == 10) onServer(server, p -> server.tickRateManager().setTickRate(10));
                if (w == 14) log("kit: client sees " + com.slop.projectminecraft.client.identity.IdentityClient.shown(mc.player) + " holding " + mc.player.getMainHandItem());
                if (w == 16) {
                    mc.options.hideGui = true;
                    mc.options.gamma().set(1.0);
                    idCam = 55;
                    CinematicCamera.play(ID_CAM);
                    tt = 0;
                    startRecording(mc, "id_kit");
                }
                // the new controls: swing = Beheading (or the saddle's dash), right-click = Memorial Procession, sneak + right-click =
                // Requiem (Lament in the saddle), B = Dullahan
                String[][] plan = {{"30", "swing"}, {"46", "swing"}, {"62", "proc"}, {"118", "req"}, {"200", "big"}, {"276", "mount"},
                        {"340", "swing"}, {"362", "proc"}, {"420", "req"}, {"500", "mount"}};
                for (String[] m : plan)
                    if (w == Integer.parseInt(m[0])) onServer(server, p -> {
                        var K = com.slop.projectminecraft.identity.WildHuntKit.class;
                        com.slop.projectminecraft.identity.WildHuntKit.tourReady(p);
                        ServerLevel l = p.serverLevel();
                        switch (m[1]) {
                            case "swing" -> com.slop.projectminecraft.identity.WildHuntKit.swing(p);
                            case "proc" -> com.slop.projectminecraft.identity.WildHuntKit.useSword(p, false);
                            case "req" -> {
                                // a fresh zombie just in front (the strong dummies can't be caught to death)
                                var z = net.minecraft.world.entity.EntityType.HUSK.create(l);    // (husks: no burning in the daylight)
                                Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
                                if (z != null) {
                                    z.moveTo(p.getX() + f.x * 4, p.getY(), p.getZ() + f.z * 4, p.getYRot() + 180, 0);
                                    z.setNoAi(true);
                                    l.addFreshEntity(z);
                                }
                                com.slop.projectminecraft.identity.WildHuntKit.useSword(p, true);
                            }
                            case "big" -> {
                                // one too big for the coffin
                                for (var z : l.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, p.getBoundingBox().inflate(12))) z.discard();
                                var r = net.minecraft.world.entity.EntityType.RAVAGER.create(l);
                                Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
                                if (r != null) {
                                    r.moveTo(p.getX() + f.x * 4.5, p.getY(), p.getZ() + f.z * 4.5, p.getYRot() + 180, 0);
                                    r.setNoAi(true);
                                    r.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
                                    r.setHealth(400);
                                    l.addFreshEntity(r);
                                }
                                com.slop.projectminecraft.identity.WildHuntKit.useSword(p, true);
                            }
                            case "mount" -> com.slop.projectminecraft.identity.WildHuntKit.mount(p);
                            default -> {}
                        }
                        log("kit: tick " + tt + " " + m[1] + " coffin " + com.slop.projectminecraft.identity.WildHuntKit.coffin(p) + " riding " + (p.getVehicle() != null));
                    });
                if (w == 196) idCam = 115;     // round to the side for the thunder
                if (w == 262) idCam = 55;
                if (w == 268) onServer(server, p -> {
                    for (var r : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Ravager.class, p.getBoundingBox().inflate(12))) r.discard();
                });
                if (w == 100) mc.options.hideGui = false;
                if (w == 104) grab(mc, "kit_hud");
                if (w == 106) mc.options.hideGui = true;
                if (w == 300) {
                    idCam = 90;
                    mc.options.keyUp.setDown(true);
                }
                if (w == 330) {
                    mc.options.keyUp.setDown(false);
                    idCam = 55;
                }
                if (w == 530) {
                    stopRecording();
                    tt = -1;
                    CinematicCamera.stop();
                    mc.options.hideGui = false;
                    onServer(server, p -> server.tickRateManager().setTickRate(20));
                }
            }
            case "id_flow" -> {
                // step 5 end to end: the bus card, the bus, Faust's terminal (PDA, extraction), the card synced, the wheel,
                // transforming (all four sides, walking, a swing), the eyepatch editor, the mirror vision, back to yourself
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    ServerLevel l = p.serverLevel();
                    l.setDayTime(6000);
                    l.setWeatherParameters(24000, 0, false, false);
                    p.setGameMode(GameType.SURVIVAL);
                    p.setInvisible(false);
                    p.removeAllEffects();
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                    p.getInventory().clearContent();
                    p.setData(com.slop.projectminecraft.identity.Identity.DATA, new net.minecraft.nbt.CompoundTag());
                    com.slop.projectminecraft.identity.Identity.sync(p);
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.BUS_CARD.get()));
                    // a flat, open spot in the sky (nothing in the bus's way)
                    BlockPos c = new BlockPos(p.getBlockX(), 200, p.getBlockZ());   // (a fixed height: stacking up each run went past the world's top)
                    clearAbove(l, c, 32);
                    for (int dx = -30; dx <= 30; dx++) for (int dz = -26; dz <= 8; dz++)
                        l.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    p.teleportTo(l, c.getX() + 0.5, c.getY(), c.getZ() - 3.5, 0, 0);
                    idAt = new Vec3(c.getX() + 0.5, c.getY(), c.getZ() - 3.5);
                });
                if (w == 8) {
                    mc.options.hideGui = true;
                    idCam = 180;
                    CinematicCamera.play(ID_CAM);
                }
                if (w == 12) onServer(server, p -> {
                    p.setYRot(0);
                    log("id: bus called " + com.slop.projectminecraft.identity.BusCalls.call(p));
                });
                if (w == 34 || w == 52 || w == 70) grab(mc, "id_bus_" + w);
                if (w == 80) onServer(server, com.slop.projectminecraft.identity.Identity::openTerminal);
                if (w == 92) grab(mc, "id_terminal_first");
                if (w == 100) onServer(server, p -> {
                    com.slop.projectminecraft.identity.Identity.markVision(p);
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get(), 2));
                    com.slop.projectminecraft.identity.Identity.openTerminal(p);
                });
                if (w == 112) grab(mc, "id_terminal_ready");
                if (w == 120) onServer(server, p -> com.slop.projectminecraft.identity.Identity.extract(p, 0));
                if (w == 132) grab(mc, "id_terminal_extracted");
                if (w == 140) {
                    mc.setScreen(null);
                    onServer(server, p -> {
                        var inv = p.getInventory();
                        for (int i = 0; i < inv.getContainerSize(); i++)
                            if (inv.getItem(i).is(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_CARD.get()))
                                log("id: card synced " + com.slop.projectminecraft.identity.Identity.syncCard(p, inv.getItem(i), 0));
                        // back from the bus a way, so the camera can go round them (the bus waits behind)
                        p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ() - 12, 0, 0);
                    });
                }
                if (w == 150) mc.setScreen(new com.slop.projectminecraft.client.identity.IdentitySelectScreen());
                if (w == 160) grab(mc, "id_wheel");
                if (w == 168) {
                    mc.setScreen(null);
                    onServer(server, p -> com.slop.projectminecraft.identity.Identity.transform(p, 0));
                }
                int[] turns = {45, 135, 225, 315};
                for (int i = 0; i < 4; i++) {
                    if (w == 178 + i * 10) idCam = turns[i];
                    if (w == 186 + i * 10) grab(mc, "id_worn_a" + turns[i]);
                }
                // walking (the shoulder hold), seen from the side
                if (w == 220) {
                    idCam = 90;
                    com.slop.projectminecraft.client.identity.IdentityGearLayer.tourMoving = true;
                }
                if (w == 266) com.slop.projectminecraft.client.identity.IdentityGearLayer.tourMoving = false;
                if (w >= 222 && w < 266) onServer(server, p -> {
                    p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ() + 0.16, 0, 0);
                    p.setSprinting(false);
                });
                if (w == 244 || w == 252 || w == 260) grab(mc, "id_walk_" + w);
                if (w == 270) {
                    idCam = 45;
                    onServer(server, p -> p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true));
                }
                if (w == 273) grab(mc, "id_swing");
                if (w == 280) mc.setScreen(new com.slop.projectminecraft.client.identity.EyepatchScreen(null));
                if (w == 290) grab(mc, "id_eyepatch_editor");
                if (w == 294) onServer(server, p -> com.slop.projectminecraft.identity.Identity.setPatch(p, 1, 7));
                if (w == 298) mc.setScreen(null);
                if (w == 300) idCam = -1;    // close on the face
                if (w == 312) grab(mc, "id_patch_moved");
                if (w == 320) {
                    idCam = 0;
                    com.slop.projectminecraft.client.identity.MirrorVision.start();
                }
                if (w == 340 || w == 372 || w == 400 || w == 426 || w == 432) grab(mc, "id_vision_" + w);
                if (w == 444) onServer(server, p -> com.slop.projectminecraft.identity.Identity.transform(p, -1));
                if (w == 458) grab(mc, "id_yourself");
                if (w == 470) {
                    CinematicCamera.stop();
                    mc.options.hideGui = false;
                }
            }
            case "wh_live" -> {
                // the real fight (server AI, synced to the client as in play), each reworked move forced in turn, filmed as video
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    p.setGameMode(GameType.SURVIVAL);
                    p.getAbilities().flying = false;
                    p.onUpdateAbilities();
                    p.setInvisible(true);
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 20 * 600, 4, false, false));
                    WildHunt.setMetLimbus(p);
                    WildHunt.setRescueDone(p, false);
                    p.serverLevel().setWeatherParameters(0, 24000, true, true);
                    WildHuntEvent.start(p);
                    heath = WildHuntEvent.heathcliffOf(p);
                    Vec3 c = heath.position();
                    Vec3 away = c.subtract(WildHuntEvent.busOf(p).position()).multiply(1, 0, 1).normalize();
                    p.teleportTo(p.serverLevel(), c.x + away.x * 4, c.y, c.z + away.z * 4, 0, 0);
                    camYaw0 = Math.atan2(away.z, away.x) + 0.5;
                    WildHuntEvent.skipToHunt(p);
                    p.serverLevel().setDayTime(5000);
                });
                if (w == 10) onServer(server, p -> server.tickRateManager().setTickRate(10));
                if (w == 120) {
                    mc.options.gamma().set(1.0);
                    camFocus = null;
                    tt = 0;
                    startRecording(mc, "wh_live");
                }
                if (tt >= 0) CinematicCamera.play(BOSS_CAM);
                String[][] plan = {{"150", "vengeance"}, {"280", "grudges"}, {"340", "glass"}, {"390", "withstand"}, {"430", "stagger"},
                        {"520", "mount"}, {"600", "mace"}, {"720", "ult"}, {"910", "exec"}, {"1160", "exec"}};
                for (String[] m : plan)
                    if (w == Integer.parseInt(m[0])) onServer(server, p -> {
                        var b = WildHuntEvent.bossOf(p);
                        if (b == null) {
                            log("live: no boss for " + m[1]);
                            return;
                        }
                        bossId = b.getId();
                        b.setInvulnerable(true);
                        b.setHealth(b.getMaxHealth());
                        // stood a little way in front of him (the leap and the thrust need room), Heathcliff kept alive
                        if (!m[1].equals("exec") && !m[1].equals("mount") && !m[1].equals("stagger")) {
                            Vec3 f = net.minecraft.world.phys.Vec3.directionFromRotation(0, b.getYRot());
                            Vec3 at = WildHuntEvent.ground(p.serverLevel(), b.position().add(f.scale(m[1].equals("grudges") || m[1].equals("withstand") ? 2.5 : 5.5)));
                            p.teleportTo(p.serverLevel(), at.x, at.y, at.z, p.getYRot(), 0);
                        }
                        if (heath != null && heath.isAlive()) heath.setHealth(heath.getMaxHealth());
                        b.tourForce(m[1]);
                        log("live: tick " + tt + " forced " + m[1] + " act " + b.debugAct() + " mounted " + b.mounted());
                    });
                // the first execution: the player smashes the coffin open (blows on Heathcliff go to it); the second runs its course
                if (w > 910 && w < 1160 && w % 6 == 0) onServer(server, p -> {
                    if (heath == null || !heath.trapped()) return;
                    heath.hurt(p.damageSources().playerAttack(p), 9);
                    if (tt % 12 == 0) log("live: tick " + tt + " hit the coffin");
                });
                if (w % 20 == 0 && w > 120) onServer(server, p -> {
                    var b = WildHuntEvent.bossOf(p);
                    if (b == null) return;
                    log("live: tick " + tt + " act " + b.debugAct() + " pose " + b.bodyPose() + " mounted " + b.mounted() + " sword " + b.swordMode()
                            + " coffin " + b.coffinMode() + " | heathcliff " + (heath == null ? "-" : (int) heath.getHealth() + (heath.trapped() ? " TRAPPED" : "") + (heath.downed() ? " DOWN" : "")));
                });
                if (w == 1460) {
                    stopRecording();
                    tt = -1;
                    CinematicCamera.stop();
                    onServer(server, p -> server.tickRateManager().setTickRate(20));
                }
            }
            case "wh_boss" -> {
                // the waves skipped: the horn, he rides in; the player (who can't die) stands near Heathcliff
                if (w == 2) onServer(server, p -> {
                    WildHuntEvent.stop(p);
                    p.setGameMode(GameType.SURVIVAL);
                    p.getAbilities().flying = false;
                    p.onUpdateAbilities();
                    p.setInvisible(true);
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 20 * 600, 4, false, false));
                    WildHunt.setMetLimbus(p);
                    WildHunt.setRescueDone(p, false);
                    p.serverLevel().setWeatherParameters(0, 24000, true, true);
                    WildHuntEvent.start(p);
                    heath = WildHuntEvent.heathcliffOf(p);
                    Vec3 c = heath.position();
                    Vec3 away = c.subtract(WildHuntEvent.busOf(p).position()).multiply(1, 0, 1).normalize();
                    p.teleportTo(p.serverLevel(), c.x + away.x * 4, c.y, c.z + away.z * 4, 0, 0);
                    camYaw0 = Math.atan2(away.z, away.x) + 0.5;
                    WildHuntEvent.skipToHunt(p);
                    // daylight under the storm (the hunt only needs the thunder), so the film shows him
                    p.serverLevel().setDayTime(5000);
                    log("boss: scene, phase " + WildHuntEvent.phaseOf(p));
                });
                if (w == 10) onServer(server, p -> server.tickRateManager().setTickRate(10));
                if (w == 14) {
                    mc.options.gamma().set(1.0);
                    camFocus = null;
                    tt = 0;
                    startRecording(mc, "wh_boss");
                }
                if (tt >= 0) CinematicCamera.play(BOSS_CAM);
                if (w == 60) onServer(server, p -> log("boss: mark horn tick " + tt + " phase " + WildHuntEvent.phaseOf(p)));
                if (w % 40 == 0 && w > 60) onServer(server, p -> {
                    var b = WildHuntEvent.bossOf(p);
                    if (b == null) return;
                    bossId = b.getId();
                    log("boss: tick " + tt + " hp " + (int) b.getHealth() + " act " + b.debugAct() + " mounted " + b.mounted()
                            + " pose " + b.bodyPose() + " | player hp " + (int) p.getHealth() + " sinking " + (p.getEffect(com.slop.projectminecraft.abno.siltcurrent.SiltEffects.SINKING) == null ? 0 : p.getEffect(com.slop.projectminecraft.abno.siltcurrent.SiltEffects.SINKING).getAmplifier() + 1)
                            + " | heathcliff " + (int) heath.getHealth() + " hurt by " + (heath.getLastDamageSource() == null ? "-"
                            : heath.getLastDamageSource().getMsgId() + "/" + (heath.getLastDamageSource().getEntity() == null ? "-" : heath.getLastDamageSource().getEntity().getType().toShortString())));
                });
                // brought to 74% (Continuing Revenge: Dullahan), then 34% (the last patterns); struck down near the end
                if (w == 520) onServer(server, p -> {
                    var b = WildHuntEvent.bossOf(p);
                    if (b != null) b.setHealth(b.getMaxHealth() * 0.74f);
                    log("boss: mark 75 tick " + tt);
                });
                if (w == 1100) onServer(server, p -> {
                    var b = WildHuntEvent.bossOf(p);
                    if (b != null) b.setHealth(b.getMaxHealth() * 0.34f);
                    log("boss: mark 35 tick " + tt);
                });
                // the execution: the player steps between him and Heathcliff
                if (w > 1100) onServer(server, p -> {
                    var b = WildHuntEvent.bossOf(p);
                    if (b == null || !b.debugAct().startsWith("EXEC") || heath == null) return;
                    Vec3 m = heath.position().lerp(b.position(), 0.45);
                    if (p.position().distanceTo(m) > 1.0) {
                        p.teleportTo(p.serverLevel(), m.x, heath.getY(), m.z, p.getYRot(), 0);
                        if (tt % 20 == 0) log("boss: mark exec tick " + tt + ", stepping in");
                    }
                });
                if (w == 1900) onServer(server, p -> {
                    var b = WildHuntEvent.bossOf(p);
                    if (b != null) b.hurt(p.damageSources().playerAttack(p), 100000);
                    log("boss: mark fall tick " + tt);
                });
                if (w == 1910) onServer(server, p -> log("boss: phase " + WildHuntEvent.phaseOf(p) + " (7 won) rescue " + WildHunt.rescueDone(p)));
                if (w == 2250) {
                    stopRecording();
                    tt = -1;
                    CinematicCamera.stop();
                    onServer(server, p -> {
                        server.tickRateManager().setTickRate(20);
                        log("boss: done, phase " + WildHuntEvent.phaseOf(p));
                    });
                }
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ filming (as ClawTrailer)

    private static final int FPS_PER_TICK = 2;
    private static int tt = -1;

    /** Orbits Heathcliff slowly, a little above his eyes, following him smoothly. */
    private static final CinematicCamera.Director FIGHT_CAM = new CinematicCamera.Director() {
        @Override
        public int duration() {
            return 1000000;
        }

        @Override
        public void frame(float ignored, CinematicCamera.Shot s) {
            Minecraft mc = Minecraft.getInstance();
            float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
            Entity h = mc.level == null ? null : mc.level.getEntity(heathId);
            s.letterbox = 0;
            if (h == null) return;
            Vec3 at = h.getPosition(partial);
            camFocus = camFocus == null ? at : CinematicCamera.lerp(camFocus, at, 0.06);
            // swaying on the open side, away from the bus (a full orbit ran the camera through it)
            double a = camYaw0 - 0.5 + 0.7 * Math.sin((tt + partial) * 0.006);
            Vec3 from = camFocus.add(Math.cos(a) * 5.2, 1.9, Math.sin(a) * 5.2);
            s.lookAt(from, camFocus.add(0, 1.0, 0));
            s.fov = 60;
        }
    };

    /** Follows the hunt's master (or Heathcliff before he comes), a little wider, swaying on one side. */
    private static final CinematicCamera.Director BOSS_CAM = new CinematicCamera.Director() {
        @Override
        public int duration() {
            return 1000000;
        }

        @Override
        public void frame(float ignored, CinematicCamera.Shot s) {
            Minecraft mc = Minecraft.getInstance();
            float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
            Entity h = mc.level == null ? null : mc.level.getEntity(bossId);
            if (h == null || !h.isAlive() && h.isRemoved()) h = mc.level == null || heath == null ? null : mc.level.getEntity(heath.getId());
            s.letterbox = 0;
            if (h == null) return;
            Vec3 at = h.getPosition(partial);
            camFocus = camFocus == null ? at : CinematicCamera.lerp(camFocus, at, 0.05);
            double a = camYaw0 - 0.5 + 0.8 * Math.sin((tt + partial) * 0.005);
            Vec3 from = camFocus.add(Math.cos(a) * 6.8, 2.9, Math.sin(a) * 6.8);
            s.lookAt(from, camFocus.add(0, 1.5, 0));
            s.fov = 62;
        }
    };

    // ---- id_flow's camera: round the player at an angle (0 = in front; they face +z), or close on the face (-1)
    private static Vec3 idAt;
    private static int idCam;
    private static final CinematicCamera.Director ID_CAM = new CinematicCamera.Director() {
        @Override
        public int duration() {
            return 1000000;
        }

        @Override
        public void frame(float ignored, CinematicCamera.Shot s) {
            Minecraft mc = Minecraft.getInstance();
            s.letterbox = 0;
            if (mc.player == null) return;
            Vec3 o = mc.player.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(false));
            if (idCam == -1) {
                s.lookAt(o.add(0, 1.62, 1.1), o.add(0, 1.62, 0));
                s.fov = 50;
                return;
            }
            double a = Math.toRadians(idCam);
            Vec3 at = o.add(0, 1.05, 0);
            s.lookAt(at.add(Math.sin(a) * 3.6, 0.45, Math.cos(a) * 3.6), at);
            s.fov = 60;
        }
    };

    private static Process ffmpeg;
    private static final BlockingQueue<byte[]> FRAMES = new ArrayBlockingQueue<>(8);
    private static final byte[] STOP_FRAME = new byte[0];
    private static Thread writer;
    private static int frames, lastStep = -1, width, height;
    private static volatile boolean recording;

    private static void startRecording(Minecraft mc, String name) {
        String exe = System.getenv().getOrDefault("PM_FFMPEG",
                "C:/Users/ahmet/AppData/Local/Programs/Python/Python311/Lib/site-packages/imageio_ffmpeg/binaries/ffmpeg-win-x86_64-v7.1.exe");
        width = mc.getMainRenderTarget().width & ~1;
        height = mc.getMainRenderTarget().height & ~1;
        File out = new File(mc.gameDirectory, name + ".mp4");
        try {
            ffmpeg = new ProcessBuilder(exe, "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", width + "x" + height,
                    "-r", String.valueOf(20 * FPS_PER_TICK), "-i", "-", "-c:v", "libx264", "-preset", "veryfast", "-crf", "14", "-pix_fmt", "yuv420p",
                    out.getAbsolutePath()).redirectErrorStream(true).redirectOutput(new File(mc.gameDirectory, name + "_ffmpeg.log")).start();
        } catch (IOException e) {
            ProjectMinecraft.LOGGER.error("TOUR identity ffmpeg failed to start", e);
            return;
        }
        OutputStream os = ffmpeg.getOutputStream();
        writer = new Thread(() -> {
            try (os) {
                while (true) {
                    byte[] f = FRAMES.take();
                    if (f == STOP_FRAME) break;
                    os.write(f);
                }
            } catch (Exception e) {
                ProjectMinecraft.LOGGER.error("TOUR identity writer stopped", e);
            }
        }, "identity-tour-writer");
        writer.start();
        frames = 0;
        lastStep = -1;
        recording = true;
        log("recording " + width + "x" + height + " to " + out);
    }

    private static void stopRecording() {
        if (!recording) return;
        recording = false;
        try {
            FRAMES.put(STOP_FRAME);
            writer.join();
            ffmpeg.waitFor();
        } catch (InterruptedException ignored) {
        }
        log("recorded " + frames + " frames");
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        if (ENABLED && animShot != null) {
            grab(Minecraft.getInstance(), animShot);
            animShot = null;
        }
        if (!ENABLED || !recording || tt < 0) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        int step = (int) ((tt + partial) * FPS_PER_TICK);
        if (step <= lastStep) return;
        int repeat = lastStep < 0 ? 1 : Math.min(step - lastStep, 4);
        lastStep = step;
        Minecraft mc = Minecraft.getInstance();
        try (NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            byte[] bytes = new byte[width * height * 4];
            ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            int[] px = img.getPixelsRGBA();
            int iw = img.getWidth();
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) buf.putInt(px[y * iw + x] | 0xFF000000);
            for (int i = 0; i < repeat; i++) {
                FRAMES.put(bytes);
                frames++;
            }
        } catch (InterruptedException ignored) {
        }
    }

    /**
     * One tick of a filmed animation on the client's copy of him (the server's, NoAI, never changes his pose). His body
     * clock catches the tick's value at the next entity tick, so the body is set a frame ahead of the coffin and the shot.
     */
    private static void animScene(Minecraft mc, int j, int ang, Object[] a) {
        String name = (String) a[0];
        byte pose = (byte) a[1];
        int n = (int) a[2];
        boolean ride = (boolean) a[3];
        animCamAngle = ang;
        animCamRide = ride;
        animCamHigh = pose == ErlkingHeathcliff.P_VENGEANCE;
        animCamWide = ride || pose == ErlkingHeathcliff.P_VENGEANCE || pose == ErlkingHeathcliff.P_COFFIN;
        if (mc.level == null || !(mc.level.getEntity(ride ? erlRide : erlFoot) instanceof ErlkingHeathcliff h)) return;
        int body = Mth.clamp(j - (ANIM_LEAD - 2), 0, n - 1), shown = Mth.clamp(j - (ANIM_LEAD - 1), 0, n - 1);
        h.pose(pose, body);
        if (name.equals("walk")) h.walkAnimation.update(0.55f, 1.0f);
        sceneFor(h, pose, shown, ride ? stageRide : stageFoot);
        if (j >= ANIM_LEAD - 1 && j - (ANIM_LEAD - 1) < n)
            animShot = String.format("anim_%s_a%d_%03d", name, ang, j - (ANIM_LEAD - 1));
    }

    /**
     * What the server would do at tick k of a move, on the client's still copy of him: where he is (Vengeance's leap and hop,
     * Withstand's backstep), where the coffin is out in the world, where the sword stands or lies. He faces +z from {@code o}.
     */
    private static void sceneFor(ErlkingHeathcliff h, byte pose, int k, Vec3 o) {
        byte mode = ErlkingHeathcliff.COFFIN_CARRIED, sword = ErlkingHeathcliff.SWORD_HELD;
        Vec3 c = o, s = o, at = o;
        if (pose == ErlkingHeathcliff.P_VENGEANCE) {
            Vec3 land = o.add(0, 0, 3.0), strike = o.add(0, 0, 4.5);
            at = ErlkingHeathcliff.vengeancePos(k, o, land);
            if (k >= 13 && k < ErlkingHeathcliff.V_GRAB) {
                sword = ErlkingHeathcliff.SWORD_PLANTED;
                s = o.add(0, 0, 1.1);
            }
            if (k >= ErlkingHeathcliff.V_SLAM && k < ErlkingHeathcliff.V_YANK) {
                mode = ErlkingHeathcliff.COFFIN_SHUT;
                c = strike;
            } else if (k >= ErlkingHeathcliff.V_YANK && k < ErlkingHeathcliff.V_FREE) {
                mode = ErlkingHeathcliff.COFFIN_SHUT;
                c = strike.add(0, (k - ErlkingHeathcliff.V_YANK) * 0.15, 0);
            }
        }
        if (pose == ErlkingHeathcliff.P_GUARD) {
            double u = Mth.clamp((k - 1) / 9.0, 0, 1);
            at = o.add(0, Math.sin(u * Math.PI) * 0.3, -1.8 * u * u * (3 - 2 * u));
        }
        if (pose == ErlkingHeathcliff.P_STAGGER && k < ErlkingHeathcliff.S_GRAB) {
            sword = ErlkingHeathcliff.SWORD_DROPPED;
            s = o.add(0, 0, 1.3);
        }
        if (pose == ErlkingHeathcliff.P_ULT) {
            Vec3 far = o.add(0, 0, 4.5), neck = ErlkingHeathcliff.neckSpot(o, 0);
            if (k >= ErlkingHeathcliff.U_FLING && k < ErlkingHeathcliff.U_SHUT) {
                double u = (k - ErlkingHeathcliff.U_FLING) / (double) (ErlkingHeathcliff.U_SHUT - ErlkingHeathcliff.U_FLING);
                mode = ErlkingHeathcliff.COFFIN_FLYING;
                c = o.add(0, 2.4, 0).lerp(far, u).add(0, Math.sin(u * Math.PI) * 4.5, 0);
            } else if (k >= ErlkingHeathcliff.U_SHUT && k < ErlkingHeathcliff.U_YANK) {
                mode = ErlkingHeathcliff.COFFIN_SHUT;
                c = far;
            } else if (k >= ErlkingHeathcliff.U_YANK && k < ErlkingHeathcliff.U_HANG) {
                double u = (k - ErlkingHeathcliff.U_YANK) / (double) (ErlkingHeathcliff.U_HANG - ErlkingHeathcliff.U_YANK);
                u = u * u * (3 - 2 * u);
                mode = ErlkingHeathcliff.COFFIN_SHUT;
                c = far.lerp(neck, u).add(0, Math.sin(u * Math.PI) * 1.2, 0);
            } else if (k >= ErlkingHeathcliff.U_HANG && k < ErlkingHeathcliff.U_LAST) {
                mode = ErlkingHeathcliff.COFFIN_HANGING;
                c = neck;
            } else if (k >= ErlkingHeathcliff.U_LAST && k < ErlkingHeathcliff.U_FREE) {
                mode = ErlkingHeathcliff.COFFIN_BENT;
                c = neck;
            }
        }
        if (pose == ErlkingHeathcliff.P_EXEC) {
            Vec3 heath = o.add(0, 0, 3.0);
            if (k >= ErlkingHeathcliff.EXEC_SHUT && k < ErlkingHeathcliff.EXEC_HIT) {
                mode = ErlkingHeathcliff.COFFIN_SHUT;
                c = heath;
            } else if (k >= ErlkingHeathcliff.EXEC_HIT && k < ErlkingHeathcliff.EXEC_HIT + 8) {
                mode = ErlkingHeathcliff.COFFIN_BENT;
                c = heath;
            }
        }
        if (h.getVehicle() == null) h.setPos(at.x, at.y, at.z);
        h.coffinStill(mode, c);
        h.swordStill(sword, s);
    }

    private static net.minecraft.world.entity.LivingEntity kitHusk;

    private static String invSummary(ServerPlayer p) {
        StringBuilder b = new StringBuilder("[");
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (!inv.getItem(i).isEmpty()) b.append(inv.getItem(i).getCount()).append(" ").append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(inv.getItem(i).getItem()).getPath()).append(", ");
        return b.append("]").toString();
    }

    /** Open sky over a test platform: whatever earlier runs left up there goes (the bus card needs the sky). */
    private static void clearAbove(ServerLevel l, BlockPos c, int r) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = c.getY(); y < l.getMaxBuildHeight(); y++)
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    m.set(c.getX() + dx, y, c.getZ() + dz);
                    if (!l.getBlockState(m).isAir()) l.setBlock(m, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
    }

    /** Zombies standing still in a row before the player (lots of health, so they last the demo). */
    private static void kitDummies(ServerLevel l, Vec3 at) {
        for (int i = -1; i <= 1; i++) {
            var z = net.minecraft.world.entity.EntityType.HUSK.create(l);    // (husks: no burning in the daylight)
            if (z == null) continue;
            z.moveTo(at.x + i * 1.4, at.y, at.z + Math.abs(i) * 0.6, 180, 0);
            z.setNoAi(true);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(300);
            z.setHealth(300);
            z.setPersistenceRequired();
            l.addFreshEntity(z);
        }
    }

    private static void look(ServerPlayer p, Vec3 from, Vec3 at) {
        Vec3 d = at.subtract(from);
        float yaw = (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
        p.teleportTo(p.serverLevel(), from.x, from.y - p.getEyeHeight(), from.z, yaw, pitch);
    }

    /** (Extra Armor Slots, if loaded: its first set's helmet slot, by reflection.) */
    private static Object extraInv(ServerPlayer p) {
        try {
            Class<?> c = Class.forName("com.extraarmor.ExtraArmor");
            return c.getMethod("inventory", net.minecraft.world.entity.player.Player.class).invoke(null, p);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static int extraHeadSlot() throws ReflectiveOperationException {
        Class<?> c = Class.forName("com.extraarmor.ExtraArmor");
        return (int) c.getMethod("index", int.class, net.minecraft.world.entity.EquipmentSlot.class).invoke(null, 0, net.minecraft.world.entity.EquipmentSlot.HEAD);
    }

    private static void extraHelmet(ServerPlayer p, net.minecraft.world.item.ItemStack s) {
        Object inv = extraInv(p);
        if (inv == null) return;
        try {
            inv.getClass().getMethod("setStackInSlot", int.class, net.minecraft.world.item.ItemStack.class).invoke(inv, extraHeadSlot(), s);
        } catch (ReflectiveOperationException e) {
            log("ui: extra armor set failed " + e);
        }
    }

    /** Every helmet they have: worn normal, worn extra, and loose (read through the inventory's save, never redirected). */
    private static String helmets(ServerPlayer p) {
        String extra = "no extra armor mod";
        Object inv = extraInv(p);
        if (inv != null) try {
            extra = ((net.minecraft.world.item.ItemStack) inv.getClass().getMethod("getStackInSlot", int.class).invoke(inv, extraHeadSlot())).getItem().toString();
        } catch (ReflectiveOperationException e) {
            extra = "? " + e;
        }
        StringBuilder all = new StringBuilder();
        for (net.minecraft.nbt.Tag t : p.getInventory().save(new net.minecraft.nbt.ListTag())) {
            int slot = ((net.minecraft.nbt.CompoundTag) t).getByte("Slot") & 255;
            var st = net.minecraft.world.item.ItemStack.parse(p.registryAccess(), t).orElse(net.minecraft.world.item.ItemStack.EMPTY);
            if (st.getItem() instanceof net.minecraft.world.item.ArmorItem) all.append(st.getItem()).append("@").append(slot).append(" ");
        }
        return "extra head: " + extra + " | armor items in inventory/worn: " + all;
    }

    private static int mirrorScale;

    /** (mirror_ui) Point the mouse at part of the Mirror terminal, and click it if asked. */
    private static void mirrorPoint(Minecraft mc, String what, boolean click) {
        if (!(mc.screen instanceof com.slop.projectminecraft.client.identity.MirrorScreen ms)) {
            log("mirror: no terminal open for " + what);
            return;
        }
        float[] at = ms.tourPoint(what);
        double sc = mc.getWindow().getGuiScale();
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), at[0] * sc, at[1] * sc);
        if (click) ms.mouseClicked(at[0], at[1], 0);
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), message -> {});
    }

    private static void finish(Minecraft mc) {
        if (quitting < 0) quitting = 0;
        quitting++;
        if (quitting == 40 && mc.level != null) {
            mc.level.disconnect();
            mc.disconnect();
        }
        if (quitting > 40 && mc.level == null && mc.getSingleplayerServer() == null) mc.stop();
    }

    private static void onServer(MinecraftServer server, Consumer<ServerPlayer> action) {
        server.execute(() -> {
            if (!server.getPlayerList().getPlayers().isEmpty()) action.accept(server.getPlayerList().getPlayers().get(0));
        });
    }

    private IdentityTour() {}
}
