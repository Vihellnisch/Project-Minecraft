package com.slop.projectminecraft.tour;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.index.BlindfoldLayer;
import com.slop.projectminecraft.index.Index;
import com.slop.projectminecraft.index.IndexScenes;
import com.slop.projectminecraft.index.PrescriptTrial;
import com.slop.projectminecraft.index.Proselyte;
import com.slop.projectminecraft.index.Proxy;
import com.slop.projectminecraft.index.ProxyScenes;
import com.slop.projectminecraft.index.Yan;
import com.slop.projectminecraft.index.LoomScenes;
import com.slop.projectminecraft.index.MessengerScenes;
import com.slop.projectminecraft.index.SpawnScenes;
import com.slop.projectminecraft.index.WeaverScenes;
import com.slop.projectminecraft.index.YanDistorted;
import com.slop.projectminecraft.index.YanHand;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * ./gradlew runTourClient -DtourIndex=true [-DtourOnly=index_looks]: the Index.
 * index_looks: everyone standing from four sides, walking and running.
 * index_turn: the same in five rows turning on the spot (frames for GIFs).
 * index_world: distorted Yan with his claws chained to him, then behind them; the Proxies and their Proselytes at night; the blindfold
 * and each length of cloak on a player.
 * index_prescripts_a, _b: every kind of act a Prescript asks, done and left undone, and every ban broken (index/PrescriptTrial).
 * index_prescripts_c: those about another player. index_patch: 1.5.1's own: the tab, Jia Qiu's event screen;
 * index_patch_chase: Soldati who let you go (index/PatchScenes).
 * index_members: joining, the ways a slip comes, both slots, leaving. index_karma: each level of Karma (index/IndexScenes).
 * index_esther, index_hubert, index_gloria: every move of theirs, locked and unlocked (frames for GIFs, run-tour/frames). index_walk:
 * a Proxy and six Proselytes, and what they've orders to do about whoever they pass. index_hunt: Karma 80 and 100 (index/ProxyScenes).
 * index_loom: the way down, the vault, the talk, his distortion. index_yan: every move of his. index_yan_orders: each of his mid-fight
 * Prescripts, kept and not. index_yan_fight: all of it, and what it leaves (index/LoomScenes).
 * index_id_moves: the Index Messenger, standing and going, each move from the side and through your own eyes; index_id_lock: the lock, the
 * shield, the brand, and out of it (index/MessengerScenes).
 * index_id_commands: the commands it's tried with, a blindfold on.
 * index_id_own: the Messenger distorted on three skins, near; index_id_form: the same, both scenes and each move (frames for GIFs); index_id_distort: its rules (index/DistortTour).
 * index_texts: every tooltip, command and advancement (index/TextScenes).
 * index_id_mirror: how it's come by, and Faust's Mirror (index/MirrorTour).
 * index_id_slips: every slip kept, broken or let go, Forge, what Grace and Karma do, the boons; index_id_fight: slips as they come, against
 * husks that fight back (index/SlipScenes).
 * index_two_watch, _carve, _boons, _yan: with other players there; index_id_boss, index_id_places (index/TogetherScenes).
 * Screenshots tour_index_*. Logs "TOUR index ...".
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class IndexTour {
    static final boolean ENABLED = Boolean.getBoolean("projectminecraft.tour") && Boolean.getBoolean("projectminecraft.tour.index");

    private record Stop(String name, int length) {}

    private static final List<Stop> STOPS = new ArrayList<>();

    static {
        STOPS.add(new Stop("index_looks", 460));
        STOPS.add(new Stop("index_turn", 8 * 80 + 10));
        STOPS.add(new Stop("index_world", 420));
        STOPS.add(new Stop("index_prescripts_a", 4000));
        STOPS.add(new Stop("index_prescripts_b", 4000));
        STOPS.add(new Stop("index_prescripts_c", 3000));
        STOPS.add(new Stop("index_patch", com.slop.projectminecraft.index.PatchScenes.LENGTH));
        STOPS.add(new Stop("index_patch_chase", com.slop.projectminecraft.index.PatchScenes.CHASE));
        STOPS.add(new Stop("index_members", IndexScenes.MEMBERS));
        STOPS.add(new Stop("index_karma", IndexScenes.KARMA));
        for (String n : Proxy.WHO) STOPS.add(new Stop("index_" + n, ProxyScenes.length(n)));
        STOPS.add(new Stop("index_walk", ProxyScenes.WALK));
        STOPS.add(new Stop("index_hunt", ProxyScenes.HUNT));
        STOPS.add(new Stop("index_loom", LoomScenes.LOOM));
        STOPS.add(new Stop("index_yan", LoomScenes.moves()));
        STOPS.add(new Stop("index_yan_orders", LoomScenes.ORDERS));
        STOPS.add(new Stop("index_spawns", SpawnScenes.LENGTH));
        STOPS.add(new Stop("index_id", SpawnScenes.ID));
        STOPS.add(new Stop("index_weaver", WeaverScenes.LENGTH));
        STOPS.add(new Stop("index_id_moves", MessengerScenes.MOVES));
        STOPS.add(new Stop("index_id_commands", 200));
        STOPS.add(new Stop("index_id_own", com.slop.projectminecraft.index.DistortTour.OWN));
        STOPS.add(new Stop("index_id_form", com.slop.projectminecraft.index.DistortTour.FORM));
        STOPS.add(new Stop("index_id_distort", com.slop.projectminecraft.index.DistortTour.LENGTH));
        STOPS.add(new Stop("index_id_mirror", com.slop.projectminecraft.index.MirrorTour.LENGTH));
        STOPS.add(new Stop("index_id_lock", MessengerScenes.LOCK));
        STOPS.add(new Stop("index_id_fight", com.slop.projectminecraft.index.SlipScenes.FIGHT));
        STOPS.add(new Stop("index_id_slips", com.slop.projectminecraft.index.SlipScenes.length()));
        STOPS.add(new Stop("index_two_watch", com.slop.projectminecraft.index.TogetherScenes.WATCH));
        STOPS.add(new Stop("index_two_carve", com.slop.projectminecraft.index.TogetherScenes.CARVE));
        STOPS.add(new Stop("index_two_boons", com.slop.projectminecraft.index.TogetherScenes.BOONS));
        STOPS.add(new Stop("index_two_yan", com.slop.projectminecraft.index.TogetherScenes.YAN));
        STOPS.add(new Stop("index_id_boss", com.slop.projectminecraft.index.TogetherScenes.BOSS));
        STOPS.add(new Stop("index_id_places", com.slop.projectminecraft.index.TogetherScenes.PLACES));
        STOPS.add(new Stop("index_id_silt", com.slop.projectminecraft.index.TogetherScenes.SILT));
        STOPS.add(new Stop("index_review", com.slop.projectminecraft.index.ReviewScenes.LEN));
        STOPS.add(new Stop("index_review2", com.slop.projectminecraft.index.ReviewScenes.LEN2));
        STOPS.add(new Stop("index_texts", com.slop.projectminecraft.index.TextScenes.LENGTH));
        STOPS.add(new Stop("index_yan_fight", LoomScenes.FIGHT));
        String only = System.getProperty("projectminecraft.tour.only", "");
        if (!only.isEmpty()) STOPS.removeIf(st -> Arrays.stream(only.split(",")).noneMatch(st.name::equals));
    }

    /** (Its own per first stop: two of these can run side by side.) */
    private static final String WORLD = "index_test_" + (STOPS.isEmpty() ? "none" : STOPS.get(0).name);
    private static String stopAt = "";
    private static int stopTick;

    private static boolean opened;
    private static int ticks = -1, quitting = -1;
    private static Vec3 origin = Vec3.ZERO;

    static void log(String s) {
        ProjectMinecraft.LOGGER.info("TOUR index " + s);
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED) return;
        if (event.getScreen() instanceof DeathScreen) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) mc.player.respawn();                               // (the game shuts the screen itself; shut while dead it opens again, forever)
            return;
        }
        if (opened || !(event.getScreen() instanceof TitleScreen)) return;
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(1.0D);     // (his fight has music)
        mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
        Config.IMPACT_FRAMES.set(false);
        mc.options.pauseOnLostFocus = false;
        if (!mc.getWindow().isFullscreen()) mc.getWindow().toggleFullScreen();
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261221L, false, false),
                ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), event.getScreen());
    }

    /** Every sound of ours that really starts (not only asked for): what, how loud, how far off. */
    @SubscribeEvent
    public static void onHeard(net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent e) {
        heard(e.getSound());
    }

    @SubscribeEvent
    public static void onStreamed(net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent e) {
        heard(e.getSound());
    }

    private static void heard(net.minecraft.client.resources.sounds.SoundInstance i) {
        if (!ENABLED || !i.getLocation().getNamespace().equals(ProjectMinecraft.MODID)) return;
        double far = i.isRelative() ? 0 : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(new Vec3(i.getX(), i.getY(), i.getZ()));
        log(String.format(java.util.Locale.ROOT, "heard %s %d %s vol %.2f pitch %.2f far %.1f", stopAt, stopTick, i.getSound().getLocation().getPath(), i.getVolume(), i.getPitch(), far));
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
        if (ticks == 1) onServer(server, p -> {
            var level = p.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.setDayTime(6000);
        });
        int since = ticks - 40;
        if (since < 0) return;
        int at = 0;
        for (Stop s : STOPS) {
            if (since < at + s.length) {
                stopAt = s.name;
                stopTick = since - at;
                run(mc, server, s, since - at, STOPS.indexOf(s));
                return;
            }
            at += s.length;
        }
        onServer(server, p -> log("advancements: " + com.slop.projectminecraft.index.TextScenes.got(p)));
        log("done");
        finish(mc);
    }

    private static void run(Minecraft mc, MinecraftServer server, Stop s, int w, int index) {
        String shot = "tour_" + s.name;
        if (s.name.equals("index_looks")) looks(mc, w, shot);
        if (s.name.equals("index_turn")) turn(mc, w, shot);
        if (s.name.equals("index_world")) world(mc, server, w, shot);
        if (s.name.equals("index_prescripts_a") && PrescriptTrial.run(mc, server, 0, 28)) skip(s, w);
        if (s.name.equals("index_prescripts_b") && PrescriptTrial.run(mc, server, 28, PrescriptTrial.FRIENDS)) skip(s, w);
        if (s.name.equals("index_prescripts_c") && PrescriptTrial.run(mc, server, PrescriptTrial.FRIENDS, 999)) skip(s, w);
        if (s.name.equals("index_patch_chase")) com.slop.projectminecraft.index.PatchScenes.chase(server, w);
        if (s.name.equals("index_patch")) com.slop.projectminecraft.index.PatchScenes.run(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_members")) IndexScenes.members(mc, server, w, n -> grab(mc, shot + "_" + n));
        for (String n : Proxy.WHO) if (s.name.equals("index_" + n)) ProxyScenes.moves(mc, server, w, n, shot);
        if (s.name.equals("index_walk")) ProxyScenes.walk(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_hunt")) ProxyScenes.hunt(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_loom")) LoomScenes.loom(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_yan")) LoomScenes.moves(mc, server, w);
        if (s.name.equals("index_yan_orders")) LoomScenes.orders(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_spawns")) SpawnScenes.run(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_weaver")) WeaverScenes.weaver(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id")) SpawnScenes.id(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_moves")) MessengerScenes.moves(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_commands")) com.slop.projectminecraft.index.SlipScenes.commands(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_slips")) com.slop.projectminecraft.index.SlipScenes.slips(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_fight")) com.slop.projectminecraft.index.SlipScenes.fight(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_own")) com.slop.projectminecraft.index.DistortTour.own(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_form")) com.slop.projectminecraft.index.DistortTour.form(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_distort")) com.slop.projectminecraft.index.DistortTour.rules(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_mirror")) com.slop.projectminecraft.index.MirrorTour.mirror(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_two_watch")) com.slop.projectminecraft.index.TogetherScenes.watch(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_two_carve")) com.slop.projectminecraft.index.TogetherScenes.carve(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_two_boons")) com.slop.projectminecraft.index.TogetherScenes.boons(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_two_yan")) com.slop.projectminecraft.index.TogetherScenes.yan(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_boss")) com.slop.projectminecraft.index.TogetherScenes.boss(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_places")) com.slop.projectminecraft.index.TogetherScenes.places(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_id_boss") && com.slop.projectminecraft.index.TogetherScenes.bossDone()) skip(s, w);
        if (s.name.equals("index_id_silt")) com.slop.projectminecraft.index.TogetherScenes.silt(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_review")) com.slop.projectminecraft.index.ReviewScenes.review(mc, server, w);
        if (s.name.equals("index_review2")) com.slop.projectminecraft.index.ReviewScenes.rest(mc, server, w);
        if (s.name.equals("index_id_lock")) MessengerScenes.lock(mc, server, w, n -> grab(mc, shot + "_" + n));
        if (s.name.equals("index_texts")) {
            com.slop.projectminecraft.index.TextScenes.run(mc, server, w, n -> grab(mc, shot + "_" + n));
            if (com.slop.projectminecraft.index.TextScenes.over()) skip(s, w);
        }
        if (s.name.equals("index_yan_fight")) {
            LoomScenes.fight(mc, server, w, n -> grab(mc, shot + "_" + n));
            if (LoomScenes.fought()) skip(s, w);
        }
        if (s.name.equals("index_karma")) IndexScenes.karma(mc, server, w, n -> grab(mc, shot + "_" + n));
    }

    /** (Done early: on to the next.) */
    private static void skip(Stop s, int w) {
        ticks += s.length - w - 1;
    }

    // ------------------------------------------------------------------ looks

    static Function<Level, LivingEntity> of(String n) {
        return l -> switch (n) {
            case "yan" -> Index.YAN.get().create(l);
            case "yan_battle" -> {
                Yan y = Index.YAN.get().create(l);
                y.inked = true;
                yield y;
            }
            case "yan_distorted" -> Index.YAN_DISTORTED.get().create(l);
            case "yan_hand_r", "yan_hand_l" -> Index.YAN_HAND.get().create(l).of(null, n.endsWith("l"));
            case "esther" -> Index.ESTHER.get().create(l);
            case "hubert" -> Index.HUBERT.get().create(l);
            case "gloria" -> Index.GLORIA.get().create(l);
            case "moirai" -> Index.MOIRAI.get().create(l);
            case "adept0", "adept1", "adept2", "adept3" -> {
                var a = com.slop.projectminecraft.pinky.Pinky.ADEPT.get().create(l);
                a.tourKind(n.charAt(5) - '0');
                yield a;
            }
            default -> {
                Proselyte p = Index.PROSELYTE.get().create(l);
                p.setLook(n.charAt(n.length() - 1) - 'a');
                yield p;
            }
        };
    }

    static final String[] ALL = {"yan", "yan_battle", "yan_distorted", "yan_hand_r", "proselyte_a", "proselyte_b", "proselyte_c", "esther", "hubert", "gloria", "moirai"};
    static final String[] FACES = {"yan", "yan_battle", "esther", "hubert", "moirai", "proselyte_a"};

    private static void looks(Minecraft mc, int w, String shot) {
        int i = (w - 2) / 22, t = (w - 2) % 22;
        if (w < 2) return;
        if (i < ALL.length) {
            if (t == 0) mc.setScreen(new MobSheet(of(ALL[i])));
            if (t == 20) grab(mc, shot + "_" + ALL[i]);
        } else if (i < ALL.length + FACES.length) {
            String n = FACES[i - ALL.length];
            if (t == 0) mc.setScreen(new MobSheet(of(n)).zoom(2.6f).focus(1.7f));
            if (t == 20) grab(mc, shot + "_face_" + n);
        } else if (w == 440) mc.setScreen(null);
    }

    static final String[][] ROWS = {{"yan", "yan_battle"}, {"yan_distorted", "yan_hand_r"}, {"proselyte_a", "proselyte_b", "proselyte_c", "moirai"}, {"esther", "hubert", "gloria"},
            {"yan_battle", "esther", "hubert", "gloria", "proselyte_a"}, {"adept0", "adept1", "adept2", "adept3"}, {"yan", "yan_battle"}, {"yan", "yan_battle"}};
    static final float[] TALL = {2.7f, 5.3f, 3f, 3.9f, 3.3f, 3f, 3f, 3f};
    static TurnSheet sheet;

    private static void turn(Minecraft mc, int w, String shot) {
        int i = w / 80, t = w % 80;
        if (i >= ROWS.length) {
            if (w == ROWS.length * 80 + 2) mc.setScreen(null);
            return;
        }
        if (t == 0) mc.setScreen(sheet = new TurnSheet(TALL[i], i == 7 ? 0.35f : i >= 4 ? 0.75f : 0, Arrays.stream(ROWS[i]).map(IndexTour::of).toList()));
        // (the last row runs on the spot, seen from the side)
        sheet.turn = i >= 4 ? 60 : Math.max(0, t - 7) / 2 * 10f;
        if (t >= 7 && t < 79 && t % 2 == 0) grab(mc, String.format("%s_%d_%02d", shot, i, (t - 8) / 2));
    }

    // ------------------------------------------------------------------ out in the world

    static YanDistorted yan;
    static YanHand right, left;

    static <T extends Mob> T put(ServerPlayer p, T m, double x, double y, double z, float yaw) {
        m.setNoAi(true);
        m.setPersistenceRequired();
        m.moveTo(origin.x + x, origin.y + y, origin.z + z, yaw, 0);
        m.yBodyRot = m.yBodyRotO = m.yHeadRot = m.yHeadRotO = yaw;
        p.serverLevel().addFreshEntity(m);
        return m;
    }

    static void clear(ServerPlayer p) {
        p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    private static void world(Minecraft mc, MinecraftServer server, int w, String shot) {
        mc.options.hideGui = true;
        if (w == 0) onServer(server, p -> {
            origin = p.position();
            p.server.setDifficulty(Difficulty.NORMAL, true);
            clear(p);
            yan = put(p, Index.YAN_DISTORTED.get().create(p.level()), 0, 0.3, 9, 180);
            right = put(p, Index.YAN_HAND.get().create(p.level()).of(yan, false), 2.9, 0.6, 6.4, 188);
            left = put(p, Index.YAN_HAND.get().create(p.level()).of(yan, true), -2.9, 1.2, 6.2, 172);
            p.teleportTo(p.serverLevel(), origin.x, origin.y, origin.z + 1.5, 0, -8);
        });
        if (w == 40) grab(mc, shot + "_yan_day");
        if (w == 42) onServer(server, p -> p.teleportTo(p.serverLevel(), origin.x - 6.5, origin.y, origin.z + 4, -52, -4));
        if (w == 60) grab(mc, shot + "_yan_side");
        if (w == 62) onServer(server, p -> {
            p.serverLevel().setDayTime(18000);
            right.setState(YanHand.SHIELD);
            left.setState(YanHand.SHIELD);
            yan.setState(YanDistorted.SHIELD);
            right.teleportTo(origin.x + 0.85, origin.y + 1.1, origin.z + 7.3);
            left.teleportTo(origin.x - 0.85, origin.y + 1.1, origin.z + 7.3);
            p.teleportTo(p.serverLevel(), origin.x, origin.y, origin.z + 1.5, 0, -8);
        });
        if (w == 100) grab(mc, shot + "_yan_merged_night");
        if (w == 102) onServer(server, p -> p.serverLevel().setDayTime(6000));
        if (w == 122) grab(mc, shot + "_yan_merged");
        if (w == 124) onServer(server, p -> {
            clear(p);
            put(p, (Mob) of("esther").apply(p.level()), -1.8, 0, 5.2, 168);
            put(p, (Mob) of("hubert").apply(p.level()), 1.9, 0, 5.4, 190);
            put(p, (Mob) of("gloria").apply(p.level()), 0, 0, 6.6, 180);
            for (int i = 0; i < 6; i++) put(p, (Mob) of("proselyte_" + "abc".charAt(i % 3)).apply(p.level()), -4 + i * 1.6, 0, 8.6 + (i % 2) * 0.9, 180);
            p.serverLevel().setDayTime(12400);
            p.teleportTo(p.serverLevel(), origin.x, origin.y, origin.z + 0.6, 0, 2);
        });
        if (w == 160) grab(mc, shot + "_proxies");
        if (w == 162) onServer(server, p -> {
            clear(p);
            p.serverLevel().setDayTime(6000);
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().setItem(9, new ItemStack(Index.BLINDFOLD.get()));
        });
        if (w == 164) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        for (int c = 0; c < 4; c++) {
            int at = 170 + c * 44;
            final int len = c;
            if (w == at) {
                BlindfoldLayer.cloak = q -> len;
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            }
            if (w == at + 18) grab(mc, shot + "_worn_" + c + "_front");
            if (w == at + 19) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.options.keyUp.setDown(true);
            }
            if (w == at + 38) grab(mc, shot + "_worn_" + c + "_back");
            if (w == at + 39) mc.options.keyUp.setDown(false);
        }
        if (w == 352) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 354 && mc.player != null) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (w == 372) grab(mc, shot + "_icon");
        if (w == 380) mc.setScreen(null);
        if (w == 400) onServer(server, p -> log("blindfold on the head: " + p.getItemBySlot(EquipmentSlot.HEAD)));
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
}
