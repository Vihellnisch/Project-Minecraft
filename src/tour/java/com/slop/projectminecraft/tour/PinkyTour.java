package com.slop.projectminecraft.tour;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.pinky.JiaQiuScholar;
import com.slop.projectminecraft.pinky.MaoHare;
import com.slop.projectminecraft.pinky.JinGang;
import com.slop.projectminecraft.pinky.Adept;
import com.slop.projectminecraft.pinky.Zilu;
import com.slop.projectminecraft.pinky.JiaQiu;
import com.slop.projectminecraft.pinky.Pinky;
import com.slop.projectminecraft.pinky.PinkyData;
import com.slop.projectminecraft.pinky.PinkyEffects;
import com.slop.projectminecraft.pinky.PinkySpawns;
import com.slop.projectminecraft.pinky.Residence;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.thumb.LeiHeng;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * ./gradlew runTourClient -DtourPinky=true [-DtourOnly=pinky_looks]: the Pinky update.
 * pinky_looks: the two Mao hares (walking, and in each of their poses), the new teacher (walking, his face), Jia Qiu revealed.
 * noticed: Lei Heng spared (not noticed), then finished (noticed, the line).
 * hares: a pack shadowing, then the ambush; the dash cut, the leap, the counter stance (struck into); Rupture; one flees and
 * vanishes; the last falls and leaves the orders; the orders read.
 * residence: the village (villagers, beds); the teacher appears; gossip; his questions, answered through; the challenge, the
 * disguise dropping, the villagers running.
 * qiu_moves: Jia Qiu's every move at an iron golem, seen from the side (frames for the GIFs; damage, Rupture and Deathrites logged).
 * qiu_fight: a Question slip calls him; the Sliver ends, Zilu fights at his side and steps back at 60%, the second phase, the
 * yield at half, what he leaves; a second slip, and with nobody to answer he goes.
 * staff_bolus: the staff held (first and third person); a full swing sweeping three zombies, Question down the line, the plant
 * (Bind); the bolus eaten (the case back), Zhi / Yong / Ren from their real hooks, the tiers' attributes, hardening and the heavier
 * blow after it, the case's tooltip.
 * pinky_id: the Lord of Hongyuan worn: each move at an iron golem from the side (the Carve at 0 and at 3 Contamination, Lonesome Stand
 * with the Adept's combo spoiled, the counter), Tarnished Blood, first person, the stance and the run, the HUD, his Mirror page.
 * pinky_adepts: the four Adepts by turns (Mao, Wu, You, Si, Mao): each one's third skill, the Carve with them, their cut on the way out
 * as the next comes; one on their own; the HUD; the answer spoiled; the foe dead before it lands.
 * Screenshots tour_pinky_*. Logs "TOUR pinky ...". Delete run-tour/saves/pinky_test first.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class PinkyTour {
    static final boolean ENABLED = Boolean.getBoolean("projectminecraft.tour") && Boolean.getBoolean("projectminecraft.tour.pinky");

    private record Stop(String name, int length) {}

    /** The Carve's cutscene in the harder spots: one case's ticks; the bosses, each with an Adept's kind. */
    static final int HARD_LEN = 255;
    static final Object[][] HARD_BOSSES = {{"ravager", Adept.WU}, {"lei", Adept.SI}, {"warden", Adept.YOU}, {"toad", Adept.MAO}, {"slime", Adept.MAO}, {"silt", Adept.WU}, {"fell", Adept.SI}};

    private static final List<Stop> STOPS = new ArrayList<>();

    static {
        STOPS.add(new Stop("pinky_looks", 320));
        STOPS.add(new Stop("noticed", 200));
        STOPS.add(new Stop("hares", 760));
        STOPS.add(new Stop("residence", 620));
        STOPS.add(new Stop("qiu_moves", 1276)); // (MOVES_LEN 1236 + 40)
        STOPS.add(new Stop("pinky_id", 1010));
        STOPS.add(new Stop("pinky_call", 420));
        STOPS.add(new Stop("pinky_miss", 150));
        STOPS.add(new Stop("pinky_mirror", 1090));
        STOPS.add(new Stop("pinky_adepts", 1010));
        STOPS.add(new Stop("pinky_carve", 1580));
        STOPS.add(new Stop("pinky_carve_hills", 100 + 4 * HARD_LEN));
        STOPS.add(new Stop("pinky_carve_boss", 100 + HARD_BOSSES.length * HARD_LEN));
        STOPS.add(new Stop("qiu_fight", 1400));
        STOPS.add(new Stop("staff_bolus", 520));
        STOPS.add(new Stop("night_watch", 1320));
        STOPS.add(new Stop("staff_hold", 150));
        String only = System.getProperty("projectminecraft.tour.only", "");
        if (!only.isEmpty()) STOPS.removeIf(st -> Arrays.stream(only.split(",")).noneMatch(st.name::equals));
    }

    /** (Its own per first stop: two of these can run side by side.) */
    private static final String WORLD = "pinky_test_" + (STOPS.isEmpty() ? "none" : STOPS.get(0).name);
    private static String stopAt = "";
    private static int stopTick;

    private static boolean opened;
    private static int ticks = -1, quitting = -1;
    private static Vec3 origin = Vec3.ZERO;

    /** Every sound of ours that really starts: where in the tour, which file, how loud, what pitch, how far from the ears. */
    private static void soundLogger() {
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener((net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent e) -> heard(e.getSound()));
        bus.addListener((net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent e) -> heard(e.getSound()));
    }

    private static void heard(net.minecraft.client.resources.sounds.SoundInstance i) {
        if (!i.getLocation().getNamespace().equals(ProjectMinecraft.MODID)) return;
        Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double far = i.isRelative() ? 0 : ear.distanceTo(new Vec3(i.getX(), i.getY(), i.getZ()));
        log(String.format(java.util.Locale.ROOT, "heard %s %d %s vol %.2f pitch %.2f far %.1f", stopAt, stopTick, i.getSound().getLocation().getPath(), i.getVolume(), i.getPitch(), far));
    }

    static void log(String s) {
        ProjectMinecraft.LOGGER.info("TOUR pinky " + s);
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
        mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(1.0D);     // (his fight has music)
        soundLogger();
        mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
        Config.IMPACT_FRAMES.set(false);
        mc.options.pauseOnLostFocus = false;
        if (!mc.getWindow().isFullscreen()) mc.getWindow().toggleFullScreen();
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261221L, false, false),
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
        log("done");
        finish(mc);
    }

    private static void run(Minecraft mc, MinecraftServer server, Stop s, int w, int index) {
        String shot = "tour_pinky_" + String.format("%02d", index) + "_" + s.name;
        if (s.name.equals("pinky_looks")) looks(mc, server, w, shot);
        if (s.name.equals("noticed")) noticed(mc, server, w, shot);
        if (s.name.equals("hares")) hares(mc, server, w, shot);
        if (s.name.equals("residence")) residence(mc, server, w, shot);
        if (s.name.equals("qiu_moves")) qiuMoves(mc, server, w, shot);
        if (s.name.equals("pinky_id")) lordId(mc, server, w, shot);
        if (s.name.equals("pinky_call")) lordCall(mc, server, w, shot);
        if (s.name.equals("pinky_miss")) miss(mc, server, w, shot);
        if (s.name.equals("pinky_mirror")) mirror(mc, server, w, shot);
        if (s.name.equals("pinky_adepts")) adepts(mc, server, w, shot);
        if (s.name.equals("pinky_carve")) carve(mc, server, w, shot);
        if (s.name.equals("pinky_carve_hills")) carveHard(mc, server, w, true);
        if (s.name.equals("pinky_carve_boss")) carveHard(mc, server, w, false);
        if (s.name.equals("qiu_fight")) qiuFight(mc, server, w, shot);
        if (s.name.equals("staff_bolus")) staffBolus(mc, server, w, shot);
        if (s.name.equals("night_watch")) nightWatch(mc, server, w, shot);
        if (s.name.equals("staff_hold")) staffHold(mc, server, w, shot);
    }

    private static void sheet(Minecraft mc, int w, int at, String shot, MobSheet sheet) {
        if (w == at) mc.setScreen(sheet);
        if (w == at + 20) grab(mc, shot);
    }

    static MaoHare hare(net.minecraft.world.level.Level l, int v, int pose) {
        MaoHare h = Pinky.MAO_HARE.get().create(l);
        h.setVariant(v);
        h.tourPose(pose);
        return h;
    }

    // ------------------------------------------------------------------ looks

    private static void looks(Minecraft mc, MinecraftServer server, int w, String shot) {
        sheet(mc, w, 2, shot + "_hare_a", new MobSheet(l -> hare(l, 0, MaoHare.IDLE)));
        sheet(mc, w, 24, shot + "_hare_b", new MobSheet(l -> hare(l, 1, MaoHare.IDLE)));
        sheet(mc, w, 46, shot + "_hare_a_walk", new MobSheet(l -> hare(l, 0, MaoHare.IDLE), true));
        sheet(mc, w, 68, shot + "_hare_shadow", new MobSheet(l -> hare(l, 1, MaoHare.SHADOW)));
        sheet(mc, w, 90, shot + "_hare_windup", new MobSheet(l -> hare(l, 0, MaoHare.WINDUP)));
        sheet(mc, w, 112, shot + "_hare_dash", new MobSheet(l -> hare(l, 1, MaoHare.DASH)));
        sheet(mc, w, 134, shot + "_hare_counter", new MobSheet(l -> hare(l, 0, MaoHare.COUNTER)));
        sheet(mc, w, 156, shot + "_hare_leap", new MobSheet(l -> hare(l, 1, MaoHare.LEAP)));
        sheet(mc, w, 178, shot + "_scholar", new MobSheet(l -> Pinky.SCHOLAR.get().create(l)));
        sheet(mc, w, 200, shot + "_scholar_walk", new MobSheet(l -> Pinky.SCHOLAR.get().create(l), true));
        sheet(mc, w, 222, shot + "_scholar_face", new MobSheet(l -> Pinky.SCHOLAR.get().create(l)).zoom(2.6f).focus(1.75f));
        sheet(mc, w, 244, shot + "_revealed", new MobSheet(l -> {
            JiaQiuScholar s = Pinky.SCHOLAR.get().create(l);
            s.tourReveal();
            return s;
        }));
        sheet(mc, w, 266, shot + "_revealed_face", new MobSheet(l -> {
            JiaQiuScholar s = Pinky.SCHOLAR.get().create(l);
            s.tourReveal();
            return s;
        }).zoom(2.4f).focus(1.9f));
        if (w == 300) mc.setScreen(null);
    }

    // ------------------------------------------------------------------ noticed

    static LeiHeng lei;

    private static void noticed(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0 || w == 90) onServer(server, p -> {
            mc.options.hideGui = false;
            p.setGameMode(GameType.CREATIVE);
            p.getInventory().clearContent();
            if (w == 0) {
                origin = p.position();
                PinkyData.reset(p);
                p.server.setDifficulty(Difficulty.NORMAL, true);    // (Lei Heng is a monster: Peaceful sends him off)
            }
            p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(40)).forEach(ItemEntity::discard);
            if (lei != null) lei.discard();
            lei = ModEntities.LEI_HENG.get().create(p.level());
            lei.tourHold = true;
            lei.teleportTo(origin.x, origin.y, origin.z + 5);
            lei.setYRot(180);
            lei.yBodyRot = lei.yHeadRot = 180;
            p.level().addFreshEntity(lei);
            look(p, origin.add(3.6, 1.5, 1.8), origin.add(0, 1.0, 5));
        });
        if (w == 10 || w == 100) onServer(server, p -> {
            lei.invulnerableTime = 0;
            lei.hurt(p.damageSources().playerAttack(p), lei.getMaxHealth());
            log("noticed: Lei Heng brought down -> " + lei.act());
        });
        // spared to his face: the Pinky doesn't care
        if (w == 50) onServer(server, p -> {
            p.setShiftKeyDown(true);
            var r = lei.interact(p, InteractionHand.MAIN_HAND);
            p.setShiftKeyDown(false);
            log("noticed: spared him (" + r + ") -> noticed " + PinkyData.noticed(p) + " (want false)");
        });
        // finished: the Tiantui seat stands empty
        if (w == 140) onServer(server, p -> {
            lei.invulnerableTime = 0;
            lei.hurt(p.damageSources().playerAttack(p), 5);
            log("noticed: finished him -> noticed " + PinkyData.noticed(p) + " (want true)");
        });
        if (w == 160) grab(mc, shot + "_chat");
        if (w == 190) onServer(server, p -> {
            p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(40)).forEach(ItemEntity::discard);
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            log("noticed done");
        });
    }

    // ------------------------------------------------------------------ the hares

    static List<MaoHare> hares(ServerPlayer p) {
        List<MaoHare> l = p.serverLevel().getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(60), MaoHare::isAlive);
        l.sort(Comparator.comparingDouble(p::distanceTo));
        return l;
    }

    static String hareLog(ServerPlayer p) {
        StringBuilder b = new StringBuilder();
        for (MaoHare h : hares(p))
            b.append(String.format(" [st %d hp %.0f d %.1f amb %s]", h.state(), h.getHealth(), h.distanceTo(p), h.ambushed()));
        return b.toString();
    }

    static net.minecraft.world.entity.animal.IronGolem bag;

    /** Every hare's target set to the golem (the camera watches from outside the fight). */
    static void onBag(ServerPlayer p) {
        for (MaoHare h : hares(p)) h.setTarget(bag);
    }

    static Vec3 watch(ServerPlayer p) {
        return bag == null ? p.position() : bag.position().add(3.6, 1.6, -3.4);
    }

    private static void hares(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            var level = p.serverLevel();
            if (lei != null) lei.discard();
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
            if (origin == Vec3.ZERO) origin = p.position();
            origin = origin.add(120, 0, 0);
            BlockPos o = BlockPos.containing(origin);
            for (int x = -30; x <= 30; x++)
                for (int z = -30; z <= 30; z++) {
                    level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                    if (Math.floorMod(x * 7 + z * 13, 5) == 0 && (Math.abs(x) > 3 || Math.abs(z) > 3))
                        level.setBlockAndUpdate(o.offset(x, 0, z), Blocks.SHORT_GRASS.defaultBlockState());
                }
            level.setDayTime(18000);
            p.setGameMode(GameType.SURVIVAL);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.server.setDifficulty(Difficulty.NORMAL, true);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 3, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 60, 3, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 60, 0, false, false));
            PinkyData.setNoticed(p, true);
            Residence.set(p.server, null);
            p.teleportTo(origin.x, origin.y, origin.z);
            int n = PinkySpawns.pack(level, p, 3, 18, false);
            log("hares: a pack of " + n + " shadowing (want 3):" + hareLog(p));
        });
        // shadowing: they keep off, crouched, watching
        if (w > 4 && w < 120 && w % 6 == 0) onServer(server, p -> {
            var l = hares(p);
            if (!l.isEmpty()) look(p, p.getEyePosition(), l.get(0).position().add(0, 0.8, 0));
        });
        if (w == 30 || w == 60 || w == 100) grab(mc, shot + String.format("_shadow_%03d", w));
        if (w == 40 || w == 110) onServer(server, p -> log("hares: w" + w + " shadowing:" + hareLog(p)));
        // too close: the ambush
        if (w == 120) onServer(server, p -> {
            var l = hares(p);
            if (l.isEmpty()) return;
            Vec3 h = l.get(0).position(), d = p.position().subtract(h).multiply(1, 0, 1).normalize();
            p.teleportTo(h.x + d.x * 5, p.getY(), h.z + d.z * 5);
        });
        if (w > 120 && w < 150 && w % 3 == 0) onServer(server, p -> {
            var l = hares(p);
            if (!l.isEmpty()) look(p, p.getEyePosition(), l.get(0).position().add(0, 1.0, 0));
        });
        if (w == 126 || w == 132 || w == 140) grab(mc, shot + String.format("_ambush_%03d", w));
        if (w == 140) onServer(server, p -> log("hares: after closing in:" + hareLog(p)));
        // from here the camera stands off: a golem takes their blades, the player watches
        if (w == 150) onServer(server, p -> {
            var level = p.serverLevel();
            p.setGameMode(GameType.CREATIVE);
            p.removeEffect(PinkyEffects.RUPTURE);
            bag = EntityType.IRON_GOLEM.create(level);
            bag.moveTo(origin.x, origin.y, origin.z + 3, 0, 0);
            bag.setNoAi(true);
            bag.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            bag.setHealth(1000);
            level.addFreshEntity(bag);
            for (MaoHare h : hares(p)) h.teleportTo(bag.getX() + (level.random.nextDouble() - 0.5) * 8, bag.getY(), bag.getZ() + 3 + level.random.nextDouble() * 3);
            onBag(p);
        });
        if (w > 150 && w < 640 && w % 2 == 0) onServer(server, p -> {
            onBag(p);
            if (bag != null) look(p, watch(p), bag.position().add(0, 0.9, 0));
        });
        if (w > 154 && w < 640 && w % 3 == 0) grab(mc, shot + String.format("_f%03d", w));
        // each move once, at the golem
        if (w == 190) onServer(server, p -> force(p, MaoHare.DASH, "dash", 6));
        if (w == 240) onServer(server, p -> log("hares: after the dash, golem Rupture " + PinkyEffects.potency(bag) + " x" + PinkyEffects.count(bag)
                + ", speed on a hare " + hares(p).stream().anyMatch(h -> h.hasEffect(MobEffects.MOVEMENT_SPEED))));
        if (w == 260) onServer(server, p -> force(p, MaoHare.LEAP, "leap", 7));
        if (w == 320) onServer(server, p -> log("hares: after the leap, golem Rupture " + PinkyEffects.potency(bag) + " x" + PinkyEffects.count(bag)));
        if (w == 340) onServer(server, p -> force(p, MaoHare.COUNTER, "counter", 2));
        if (w == 350) onServer(server, p -> {
            MaoHare h = hares(p).stream().filter(x -> x.state() == MaoHare.COUNTER).findFirst().orElse(null);
            if (h == null) {
                log("hares: no hare in the counter stance");
                return;
            }
            float hp = h.getHealth(), golem = bag.getHealth();
            h.invulnerableTime = 0;
            h.hurt(bag.damageSources().mobAttack(bag), 10);
            log(String.format("hares: the golem struck into the counter: hare hp %.1f -> %.1f (want unchanged), golem hp %.1f -> %.1f, golem Rupture %d x%d",
                    hp, h.getHealth(), golem, bag.getHealth(), PinkyEffects.potency(bag), PinkyEffects.count(bag)));
        });
        // Rupture: a hit tears it open
        if (w == 390) onServer(server, p -> {
            bag.removeEffect(PinkyEffects.RUPTURE);
            PinkyEffects.rupture(bag, 3, 2);
            float before = bag.getHealth();
            int c = PinkyEffects.count(bag);
            bag.invulnerableTime = 0;
            bag.hurt(p.damageSources().generic(), 2);
            log(String.format("hares: golem Rupture 3 x%d, a 2 damage hit took %.1f (want 3.5), count now %d", c, before - bag.getHealth(), PinkyEffects.count(bag)));
        });
        // one hurt low: it flees, and gets away
        if (w == 420) onServer(server, p -> {
            var l = hares(p);
            if (l.isEmpty()) return;
            MaoHare h = l.get(l.size() - 1);
            h.tourPose(MaoHare.IDLE);
            h.invulnerableTime = 0;
            h.hurt(p.damageSources().magic(), h.getHealth() - 5);
        });
        if (w == 424) onServer(server, p -> log("hares: one cut down low ->" + hareLog(p) + " (FLEE " + MaoHare.FLEE + ")"));
        if (w == 470 || w == 540) onServer(server, p -> log("hares: w" + w + ":" + hareLog(p)));
        // the rest killed: the last leaves the orders
        if (w == 560 || w == 590) onServer(server, p -> {
            var l = hares(p).stream().filter(h -> h.state() != MaoHare.FLEE).toList();
            if (l.isEmpty()) return;
            MaoHare h = l.get(0);
            h.tourPose(MaoHare.IDLE);
            h.invulnerableTime = 0;
            h.hurt(p.damageSources().magic(), 1000);
            log("hares: killed one; " + hares(p).size() + " left");
        });
        if (w == 640) onServer(server, p -> {
            var items = p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(60), i -> i.getItem().is(Pinky.MAO_ORDERS.get()));
            log("hares: orders on the ground " + items.size() + " + held " + p.getInventory().countItem(Pinky.MAO_ORDERS.get()) + " (want 1), hares left "
                    + hares(p).size());
            p.getInventory().clearContent();
            for (ItemEntity i : items) {
                p.setItemInHand(InteractionHand.MAIN_HAND, i.getItem().copy());
                i.discard();
            }
            if (bag != null) bag.discard();
            p.setGameMode(GameType.SURVIVAL);
            look(p, p.getEyePosition(), p.getEyePosition().add(0, -0.2, 1));
        });
        if (w == 650) onServer(server, p -> {
            var r = p.getMainHandItem().use(p.serverLevel(), p, InteractionHand.MAIN_HAND);
            log("hares: read the orders -> " + r.getResult() + ", residence " + Residence.village(p.server) + ", orders read " + PinkyData.orders(p));
        });
        if (w == 653) grab(mc, shot + "_orders_hotbar");
        if (w == 700) onServer(server, p -> {
            p.removeAllEffects();
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            p.serverLevel().setDayTime(6000);
            log("hares done");
        });
    }

    static void force(ServerPlayer p, int move, String name, double dist) {
        var l = hares(p).stream().filter(h -> h.state() != MaoHare.FLEE).toList();
        if (l.isEmpty()) {
            log("hares: nobody to " + name);
            return;
        }
        MaoHare h = l.get(0);
        // stood off the golem at the distance the move wants, facing it
        h.teleportTo(bag.getX() - dist, bag.getY(), bag.getZ());
        h.setTarget(bag);
        h.force(move);
        log("hares: forced " + name + " (state " + h.state() + ", d " + String.format("%.1f", h.distanceTo(bag)) + ")");
    }

    // ------------------------------------------------------------------ the residence

    static JiaQiuScholar scholar;

    private static void residence(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            var level = p.serverLevel();
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
            if (origin == Vec3.ZERO) origin = p.position();
            origin = origin.add(0, 0, 140);
            BlockPos o = BlockPos.containing(origin);
            for (int x = -24; x <= 24; x++)
                for (int z = -24; z <= 24; z++) level.setBlockAndUpdate(o.offset(x, -1, z), (x + z) % 7 == 0 ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
            // a hamlet: three beds under the open sky, a bell, three villagers
            for (int i = 0; i < 3; i++) {
                BlockPos foot = o.offset(-8 + i * 8, 0, 10);
                level.setBlockAndUpdate(foot, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
                level.setBlockAndUpdate(foot.north(), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
                Villager v = EntityType.VILLAGER.create(level);
                v.moveTo(o.getX() - 4 + i * 4 + 0.5, o.getY(), o.getZ() + 4.5, 180, 0);
                v.finalizeSpawn(level, level.getCurrentDifficultyAt(o), MobSpawnType.EVENT, null);
                level.addFreshEntity(v);
            }
            level.setBlockAndUpdate(o.offset(0, 0, 2), Blocks.BELL.defaultBlockState());
            Residence.set(p.server, o);
            PinkyData.reset(p);
            p.setGameMode(GameType.CREATIVE);
            // first as someone the Pinky never noticed: he's only a teacher
            p.teleportTo(o.getX() + 0.5, o.getY(), o.getZ() - 60.5);
            log("residence: set at " + o.toShortString() + "; player 60 off, not noticed");
        });
        if (w == 30) onServer(server, p -> {
            BlockPos o = BlockPos.containing(origin);
            p.teleportTo(o.getX() + 0.5, o.getY(), o.getZ() - 30.5);
            log("residence: 30 off, not noticed: scholar " + (Residence.scholar(p.serverLevel(), o) != null) + " (want false)");
            PinkyData.setNoticed(p, true);
        });
        if (w == 60) onServer(server, p -> {
            BlockPos o = BlockPos.containing(origin);
            scholar = Residence.scholar(p.serverLevel(), o);
            log("residence: 30 off, noticed: scholar " + (scholar != null ? scholar.blockPosition().toShortString() : "none") + " (want one)");
            if (scholar != null) look(p, new Vec3(o.getX() + 0.5, o.getY() + 1.62, o.getZ() - 7.5), scholar.position().add(0, 1.4, 0));
        });
        if (w > 60 && w < 300 && w % 5 == 0 && scholar != null) onServer(server, p -> {
            if (scholar.isAlive()) look(p, p.getEyePosition(), scholar.position().add(0, 1.4, 0));
        });
        if (w == 80) grab(mc, shot + "_teacher");
        if (w == 200) grab(mc, shot + "_gossip");
        // he's asked: the screen, answered through
        if (w == 210) onServer(server, p -> {
            p.teleportTo(scholar.getX() + 0.5, scholar.getY(), scholar.getZ() - 2.5);
            look(p, p.getEyePosition(), scholar.position().add(0, 1.5, 0));
            var r = scholar.interact(p, InteractionHand.MAIN_HAND);
            log("residence: spoke to him -> " + r);
        });
        int[] picks = {2, 0, 1};
        for (int round = 0; round < 3; round++) {
            int at = 230 + round * 40, k = picks[round], rr = round;
            if (w == at) click(mc, 0, "round " + rr + " skip");
            if (w == at + 10) grab(mc, shot + "_question_" + round);
            if (w == at + 12) click(mc, k, "round " + rr + " answer " + k);
            if (w == at + 30) grab(mc, shot + "_reply_" + round);
        }
        if (w == 350) click(mc, 0, "skip to the end");
        if (w == 360) grab(mc, shot + "_final");
        if (w == 368) click(mc, 0, "challenge");
        if (w == 372) onServer(server, p -> log("residence: challenged -> revealed " + scholar.revealed() + ", answers '" + PinkyData.answers(p) + "', visits "
                + PinkyData.visits(p) + ", found " + PinkyData.found(p) + "; scholar gone " + scholar.isRemoved() + ", Jia Qiu "
                + p.serverLevel().getEntitiesOfClass(JiaQiu.class, p.getBoundingBox().inflate(40)).stream().map(q -> q.act() + " fighting " + q.isFighting()).toList()
                + ", Zilu " + p.serverLevel().getEntitiesOfClass(Zilu.class, p.getBoundingBox().inflate(40)).size()));
        if (w == 376) onServer(server, p -> look(p, scholar.position().add(-3.5, 1.4, -4.0), scholar.position().add(0, 1.2, 0)));
        if (w >= 376 && w < 420 && w % 3 == 0) grab(mc, shot + String.format("_reveal_f%03d", w - 376));
        if (w == 430) onServer(server, p -> {
            BlockPos o = BlockPos.containing(origin);
            look(p, new Vec3(o.getX() + 0.5, o.getY() + 6, o.getZ() - 8), new Vec3(o.getX() + 0.5, o.getY(), o.getZ() + 8));
        });
        if (w == 440 || w == 480 || w == 540) grab(mc, shot + String.format("_villagers_%03d", w));
        if (w == 440 || w == 540) onServer(server, p -> {
            var vs = p.serverLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(60));
            StringBuilder b = new StringBuilder();
            for (Villager v : vs)
                b.append(String.format(" [%s hid %s]", v.blockPosition().toShortString(), v.getBrain().getActiveNonCoreActivity().map(Object::toString).orElse("-")));
            log("residence: w" + w + " villagers" + b);
        });
        if (w == 600) log("residence done");
    }

    // ------------------------------------------------------------------ Jia Qiu: the moves

    /** (move, ticks it gets, how far off the golem he starts) */
    static final Object[][] MOVES = {{"entrance", 40, 5.0}, {"question", 70, 6.0}, {"answer", 80, 3.5}, {"thunder", 76, 7.0}, {"impropriety", 66, 2.8},
            {"mao", 76, 5.0}, {"ask_again", 90, 5.0}, {"ripple", 86, 7.0}, {"heed", 90, 5.0}, {"deluge", 86, 3.5}, {"answer_me", 116, 4.0},
            {"form", 140, 7.0}, {"roaring", 90, 4.0}, {"step", 34, 14.0}, {"answer_me", 116, 4.0}};
    static final int MOVES_LEN = java.util.Arrays.stream(MOVES).mapToInt(m -> (int) m[1]).sum() + 20;
    static JiaQiu qiu;

    static void clearServants(ServerPlayer p) {
        p.serverLevel().getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(60)).forEach(MaoHare::discard);
        p.serverLevel().getEntitiesOfClass(Zilu.class, p.getBoundingBox().inflate(60)).forEach(Zilu::discard);
    }

    static String golemLog() {
        return String.format("golem hp %.1f, Rupture %dx%d, Halt %d Impede %d Wane %d, Bind %s", bag.getHealth(), PinkyEffects.potency(bag), PinkyEffects.count(bag),
                PinkyEffects.rite(bag, PinkyEffects.HALT), PinkyEffects.rite(bag, PinkyEffects.IMPEDE), PinkyEffects.rite(bag, PinkyEffects.WANE),
                bag.hasEffect(PinkyEffects.BIND));
    }

    private static void qiuMoves(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            var level = p.serverLevel();
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
            if (origin == Vec3.ZERO) origin = p.position();
            origin = origin.add(-140, 0, 0);
            BlockPos o = BlockPos.containing(origin);
            for (int x = -24; x <= 24; x++)
                for (int z = -16; z <= 16; z++) {
                    level.setBlockAndUpdate(o.offset(x, -1, z), (x * 3 + z) % 5 == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y < 6; y++) level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            level.setDayTime(6000);
            mc.options.hideGui = true;
            p.server.setDifficulty(Difficulty.NORMAL, true);
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            bag = EntityType.IRON_GOLEM.create(level);
            bag.moveTo(origin.x + 4, origin.y, origin.z, 90, 0);
            bag.setNoAi(true);
            bag.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            bag.setHealth(1000);
            level.addFreshEntity(bag);
            qiu = Pinky.JIA_QIU.get().create(level);
            qiu.moveTo(origin.x - 1, origin.y, origin.z, -90, 0);
            level.addFreshEntity(qiu);
            log("qiu_moves: arena at " + o.toShortString());
        });
        int at = 20;
        for (Object[] m : MOVES) {
            String name = (String) m[0];
            int len = (int) m[1], start = at;
            double dist = (double) m[2];
            if (w == start) onServer(server, p -> {
                mc.options.hideGui = !name.equals("answer_me");
                clearServants(p);
                bag.teleportTo(origin.x + 4, origin.y, origin.z);
                bag.setHealth(1000);
                bag.removeAllEffects();
                if (name.equals("deluge")) {
                    PinkyEffects.rupture(bag, 3, 3);
                    PinkyEffects.rite(bag, PinkyEffects.HALT, 2);
                    PinkyEffects.rite(bag, PinkyEffects.IMPEDE, 2);
                    PinkyEffects.rite(bag, PinkyEffects.WANE, 2);
                    qiu.setHealth(qiu.getMaxHealth() * 0.7f);
                }
                qiu.teleportTo(bag.getX() - dist, bag.getY(), bag.getZ());
                qiu.setYRot(-90);
                qiu.setYBodyRot(-90);
                qiu.setYHeadRot(-90);
                qiu.force(name, bag);
                log("qiu_moves: " + name + " -> act " + qiu.act() + ", d " + String.format("%.1f", qiu.distanceTo(bag)) + (name.equals("deluge") ? ", before: " + golemLog() + ", his hp " + qiu.getHealth() : ""));
            });
            // the camera off to the side, framing him and the golem
            if (w >= start && w < start + len) onServer(server, p -> {
                double mid = (qiu.getX() + bag.getX()) / 2;
                double back = name.equals("form") || name.equals("step") || name.equals("ripple") || name.equals("roaring") ? 9 : 6.5;
                look(p, new Vec3(mid, origin.y + 1.9, origin.z - back), new Vec3(mid, origin.y + 1.1, origin.z));
            });
            String tag = name + (start > 1000 ? "2" : "");
            if (w >= start + 2 && w < start + len && (w - start) % 3 == 0) grab(mc, shot + "_" + tag + String.format("_f%03d", w - start));
            if (w == start + len - 4) onServer(server, p -> log("qiu_moves: " + name + " done: " + golemLog() + ", his act " + qiu.act() + ", his hp "
                    + qiu.getHealth() + ", hares " + p.serverLevel().getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(60)).size() + ", Zilu "
                    + p.serverLevel().getEntitiesOfClass(Zilu.class, p.getBoundingBox().inflate(60)).stream().map(z -> "state " + z.state()).toList()));
            at += len;
        }
        if (w == MOVES_LEN + 20) onServer(server, p -> {
            clearServants(p);
            if (qiu != null) qiu.discard();
            if (bag != null) bag.discard();
            mc.options.hideGui = false;
            log("qiu_moves done");
        });
    }

    // ------------------------------------------------------------------ Jia Qiu: the fight

    static JiaQiu near(ServerPlayer p) {
        var l = p.serverLevel().getEntitiesOfClass(JiaQiu.class, p.getBoundingBox().inflate(64));
        return l.isEmpty() ? null : l.get(0);
    }

    static void hit(ServerPlayer p, float amount, String why) {
        JiaQiu q = near(p);
        if (q == null) {
            log("qiu_fight: nobody to hit (" + why + ")");
            return;
        }
        float before = q.getHealth();
        q.invulnerableTime = 0;
        boolean ok = q.hurt(p.damageSources().playerAttack(p), amount);
        log(String.format("qiu_fight: %s: hit %.0f -> %s, hp %.1f -> %.1f (%.0f%%), sliver %s, phase two %s, act %s", why, amount, ok, before, q.getHealth(),
                100 * q.getHealth() / q.getMaxHealth(), q.sliver(), q.phaseTwo(), q.act()));
    }

    private static void qiuFight(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            var level = p.serverLevel();
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
            if (origin == Vec3.ZERO) origin = p.position();
            origin = origin.add(0, 0, -140);
            BlockPos o = BlockPos.containing(origin);
            for (int x = -28; x <= 28; x++)
                for (int z = -28; z <= 28; z++) {
                    level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y < 6; y++) level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            level.setDayTime(14000);
            p.server.setDifficulty(Difficulty.NORMAL, true);
            PinkyData.reset(p);
            p.setGameMode(GameType.SURVIVAL);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 120, 3, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 120, 4, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 120, 0, false, false));
            p.teleportTo(origin.x, origin.y, origin.z);
            p.getInventory().add(new ItemStack(Pinky.UNANSWERED_QUESTION.get(), 1));
            log("qiu_fight: arena at " + o.toShortString() + "; slips held " + p.getInventory().countItem(Pinky.UNANSWERED_QUESTION.get()));
        });
        // the slip torn: he comes out of the smoke a dozen blocks off, Zilu at his left
        if (w == 20) onServer(server, p -> {
            look(p, p.getEyePosition(), p.getEyePosition().add(0, 0, 10));
            var r = p.getMainHandItem().use(p.serverLevel(), p, InteractionHand.MAIN_HAND);
            JiaQiu q = near(p);
            log("qiu_fight: slip used -> " + r.getResult() + ", slips left " + p.getInventory().countItem(Pinky.UNANSWERED_QUESTION.get()) + ", Jia Qiu "
                    + (q == null ? "none" : String.format("%.1f off, act %s, fighting %s, hunt %s", q.distanceTo(p), q.act(), q.isFighting(), q.hunt)) + ", Zilu "
                    + p.serverLevel().getEntitiesOfClass(Zilu.class, p.getBoundingBox().inflate(40)).size());
        });
        // the player keeps facing him (the camera behind them)
        if (w > 20 && w < 1100 && w % 2 == 0) onServer(server, p -> {
            JiaQiu q = near(p);
            if (q != null) look(p, p.getEyePosition(), q.position().add(0, 1.4, 0));
            p.setHealth(p.getMaxHealth());
        });
        if (w > 24 && w < 1100 && w % 4 == 0) grab(mc, shot + String.format("_f%04d", w));
        if (w > 20 && w < 1100 && w % 40 == 0) onServer(server, p -> {
            JiaQiu q = near(p);
            if (q != null) log(String.format("qiu_fight: w%d act %s hp %.0f, Zilu %s, hares %d, on player: Rupture %dx%d rites %d bind %s", w, q.act(), q.getHealth(),
                    p.serverLevel().getEntitiesOfClass(Zilu.class, p.getBoundingBox().inflate(40)).stream().map(z -> "state " + z.state()).toList(),
                    p.serverLevel().getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(40)).size(), PinkyEffects.potency(p), PinkyEffects.count(p),
                    PinkyEffects.rites(p), p.hasEffect(PinkyEffects.BIND)));
        });
        if (w == 140) onServer(server, p -> hit(p, 100, "the first answer"));
        if (w == 220) onServer(server, p -> hit(p, 30, "the Sliver ends"));
        if (w == 360) onServer(server, p -> hit(p, 100, "pressing"));
        if (w == 440) onServer(server, p -> hit(p, 40, "past 60%"));
        if (w == 470) onServer(server, p -> log("qiu_fight: after 60%: phase two " + (near(p) != null && near(p).phaseTwo()) + ", Zilu "
                + p.serverLevel().getEntitiesOfClass(Zilu.class, p.getBoundingBox().inflate(40)).stream().map(z -> "state " + z.state()).toList()));
        if (w == 700) onServer(server, p -> {
            PinkyEffects.rite(p, PinkyEffects.HALT, 2);
            PinkyEffects.rite(p, PinkyEffects.WANE, 2);
            log("qiu_fight: Deathrites on the player " + PinkyEffects.rites(p));
        });
        if (w == 900) onServer(server, p -> hit(p, 200, "one huge blow (held, must not skip anything)"));
        if (w == 905) onServer(server, p -> {
            JiaQiu q = near(p);
            log("qiu_fight: after: " + (q == null ? "gone" : String.format("act %s, hp %.1f (%.0f%%), invulnerable %s", q.act(), q.getHealth(), 100 * q.getHealth() / q.getMaxHealth(),
                    q.isInvulnerable())));
            hit(p, 50, "struck while yielding");
        });
        if (w == 950) onServer(server, p -> {
            var items = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(20));
            log("qiu_fight: on the ground " + items.stream().map(i -> i.getItem().getCount() + "x " + i.getItem().getHoverName().getString()).toList());
            for (var i : items) i.teleportTo(p.getX(), p.getY(), p.getZ());
        });
        if (w == 1020) onServer(server, p -> log("qiu_fight: after the yield: Jia Qiu " + (near(p) == null ? "gone" : near(p).act()) + ", beaten "
                + PinkyData.beaten(p) + ", held: staff " + p.getInventory().countItem(Pinky.TIANGANG_STAFF.get()) + ", bolus "
                + p.getInventory().countItem(Pinky.JIN_GANG_BOLUS.get()) + ", slips " + p.getInventory().countItem(Pinky.UNANSWERED_QUESTION.get())
                + ", Zilu " + p.serverLevel().getEntitiesOfClass(Zilu.class, p.getBoundingBox().inflate(60)).size()));
        // the rematch: called again, but nobody stands to answer him (creative), so he goes
        if (w == 1100) onServer(server, p -> {
            int slot = p.getInventory().findSlotMatchingItem(new ItemStack(Pinky.UNANSWERED_QUESTION.get()));
            if (slot < 0) {
                p.getInventory().add(new ItemStack(Pinky.UNANSWERED_QUESTION.get()));
                slot = p.getInventory().findSlotMatchingItem(new ItemStack(Pinky.UNANSWERED_QUESTION.get()));
            }
            if (slot < 9) p.getInventory().selected = slot;
            else p.getInventory().pickSlot(slot);
            p.getCooldowns().removeCooldown(Pinky.UNANSWERED_QUESTION.get());
            var r = p.getMainHandItem().use(p.serverLevel(), p, InteractionHand.MAIN_HAND);
            p.setGameMode(GameType.CREATIVE);
            log("qiu_fight: the rematch slip -> " + r.getResult() + ", Jia Qiu " + (near(p) == null ? "none" : near(p).act() + " hunt " + near(p).hunt));
        });
        if (w == 1380) onServer(server, p -> {
            log("qiu_fight: with nobody to answer: Jia Qiu " + (near(p) == null ? "gone (want gone)" : "still here, act " + near(p).act()));
            p.removeAllEffects();
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            log("qiu_fight done");
        });
    }

    // ------------------------------------------------------------------ the staff and the bolus

    static final List<net.minecraft.world.entity.monster.Zombie> dummies = new ArrayList<>();

    static String dummyLog() {
        StringBuilder b = new StringBuilder();
        for (var z : dummies)
            b.append(String.format(" [hp %.1f R %dx%d bind %s]", z.getHealth(), PinkyEffects.potency(z), PinkyEffects.count(z), z.hasEffect(PinkyEffects.BIND)));
        return b.toString();
    }

    static String virtues(ServerPlayer p) {
        return "eaten " + JinGang.eaten(p) + " tier " + JinGang.tier(p) + " zhi " + JinGang.virtue(p, "zhi") + " yong " + JinGang.virtue(p, "yong") + " ren "
                + JinGang.virtue(p, "ren");
    }

    private static void staffBolus(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            mc.options.hideGui = false;
            var level = p.serverLevel();
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
            if (origin == Vec3.ZERO) origin = p.position();
            origin = origin.add(140, 0, 140);
            BlockPos o = BlockPos.containing(origin);
            for (int x = -20; x <= 20; x++)
                for (int z = -20; z <= 20; z++) {
                    level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y < 5; y++) level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            level.setDayTime(6000);
            p.server.setDifficulty(Difficulty.NORMAL, true);
            PinkyData.reset(p);
            p.setGameMode(GameType.SURVIVAL);
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 60, 4, false, false));
            p.getInventory().setItem(0, new ItemStack(Pinky.TIANGANG_STAFF.get()));
            p.getInventory().selected = 0;
            p.teleportTo(level, origin.x, origin.y, origin.z, 0, 0);
            dummies.clear();
            log("staff_bolus: staff held");
        });
        if (w == 44) onServer(server, p -> {
            var level = p.serverLevel();
            // three in an arc ahead (+z), at the staff's reach (husks: the sun doesn't set them alight)
            double[][] at = {{0, 3.6}, {-2.0, 3.0}, {2.0, 3.0}};
            for (double[] a : at) {
                var z = EntityType.HUSK.create(level);
                z.moveTo(origin.x + a[0], origin.y, origin.z + a[1], 180, 0);
                z.setNoAi(true);
                z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
                z.setHealth(100);
                level.addFreshEntity(z);
                dummies.add(z);
            }
            log("staff_bolus: staff held, reach " + String.format("%.1f", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE))
                    + ", damage " + p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
        });
        if (w == 10) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 18) grab(mc, shot + "_held_first");
        if (w == 22) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (w == 30) grab(mc, shot + "_held_front");
        if (w == 32) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 34) onServer(server, p -> p.teleportTo(p.serverLevel(), origin.x, origin.y, origin.z, 0, 15));
        if (w == 40) grab(mc, shot + "_held_back");
        // a full swing at the middle one: Rupture on it, the arc sweeps the two beside it
        if (w == 70) onServer(server, p -> {
            log("staff_bolus: swing charge " + String.format("%.2f", p.getAttackStrengthScale(0.5f)));
            p.attack(dummies.get(0));
            p.swing(InteractionHand.MAIN_HAND, true);
            log("staff_bolus: after the full swing:" + dummyLog() + " (want all three hit, Rupture on each)");
        });
        // Question: they stand in a line ahead now
        if (w == 100) onServer(server, p -> {
            for (int i = 0; i < 3; i++) {
                var z = dummies.get(i);
                z.removeAllEffects();
                z.setHealth(100);
                z.teleportTo(origin.x, origin.y, origin.z + 2 + i * 2);
            }
            p.teleportTo(p.serverLevel(), origin.x, origin.y, origin.z, 0, 5);
        });
        if (w == 106) onServer(server, p -> {
            var r = p.getMainHandItem().use(p.serverLevel(), p, InteractionHand.MAIN_HAND);
            log("staff_bolus: Question -> " + r.getResult() + ":" + dummyLog() + " (want all three, Rupture 2x2), cooldown " + p.getCooldowns().isOnCooldown(Pinky.TIANGANG_STAFF.get()));
        });
        // planted: round them
        if (w == 140) onServer(server, p -> {
            double[][] ring = {{3, 0}, {-3, 1}, {0, -3}};
            for (int i = 0; i < 3; i++) {
                var z = dummies.get(i);
                z.removeAllEffects();
                z.teleportTo(origin.x + ring[i][0], origin.y, origin.z + ring[i][1]);
            }
            p.getCooldowns().removeCooldown(Pinky.TIANGANG_STAFF.get());
        });
        if (w == 146) onServer(server, p -> {
            p.setShiftKeyDown(true);
            var r = p.getMainHandItem().use(p.serverLevel(), p, InteractionHand.MAIN_HAND);
            p.setShiftKeyDown(false);
            log("staff_bolus: planted -> " + r.getResult() + ":" + dummyLog() + " (want Bind on all three)");
        });
        if (w >= 64 && w < 180 && w % 2 == 0) grab(mc, shot + String.format("_staff_f%03d", w));
        // the bolus
        if (w == 200) onServer(server, p -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            dummies.forEach(net.minecraft.world.entity.Entity::discard);
            dummies.clear();
            PinkyData.spoke(p, "201", true);
            p.getInventory().setItem(1, new ItemStack(Pinky.JIN_GANG_BOLUS.get()));
            p.getInventory().selected = 1;
            ItemStack out = p.getMainHandItem().finishUsingItem(p.serverLevel(), p);
            p.setItemInHand(InteractionHand.MAIN_HAND, out);
            log("staff_bolus: eaten -> hand " + out.getHoverName().getString() + "; " + virtues(p) + " (answers 201: +3 each)");
            var again = new ItemStack(Pinky.JIN_GANG_BOLUS.get()).use(p.serverLevel(), p, InteractionHand.OFF_HAND);
            log("staff_bolus: a second one -> " + again.getResult() + " (want FAIL)");
        });
        if (w == 206) grab(mc, shot + "_eaten");
        if (w == 220) onServer(server, p -> {
            var level = p.serverLevel();
            p.giveExperienceLevels(10);
            p.giveExperienceLevels(-5);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.brewing.PlayerBrewedPotionEvent(p, new ItemStack(net.minecraft.world.item.Items.POTION)));
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEnchantItemEvent(p, new ItemStack(net.minecraft.world.item.Items.BOOK), List.of()));
            p.getInventory().setItem(2, new ItemStack(net.minecraft.world.item.Items.MAP));
            p.getInventory().selected = 2;
            p.gameMode.useItem(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND);
            log("staff_bolus: Zhi (5 levels at the anvil, a potion, an enchanting, a map): " + virtues(p) + " (want zhi 3+5+1+1+2 = 12)");
            // Yong: an elite, a great one
            var rav = EntityType.RAVAGER.create(level);
            rav.moveTo(origin.x + 6, origin.y, origin.z + 6);
            rav.setNoAi(true);
            level.addFreshEntity(rav);
            rav.hurt(level.damageSources().playerAttack(p), 1000);
            var big = EntityType.ZOMBIE.create(level);
            big.moveTo(origin.x - 6, origin.y, origin.z + 6);
            big.setNoAi(true);
            big.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
            big.setHealth(200);
            level.addFreshEntity(big);
            big.hurt(level.damageSources().playerAttack(p), 1000);
            log("staff_bolus: Yong (an elite, a great one): " + virtues(p) + " (want yong 3+2+20 = 25)");
        });
        if (w == 240) onServer(server, p -> {
            var level = p.serverLevel();
            // Ren: a golem mended, a cure begun and finished, a raid won, two cows bred
            var g = EntityType.IRON_GOLEM.create(level);
            g.moveTo(origin.x + 3, origin.y, origin.z + 4);
            g.setNoAi(true);
            level.addFreshEntity(g);
            g.setHealth(50);
            p.getInventory().setItem(3, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 4));
            p.getInventory().selected = 3;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, g));
            p.interactOn(g, InteractionHand.MAIN_HAND);
            var zv = EntityType.ZOMBIE_VILLAGER.create(level);
            zv.moveTo(origin.x - 3, origin.y, origin.z + 4);
            zv.setNoAi(true);
            level.addFreshEntity(zv);
            zv.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600));
            p.getInventory().setItem(4, new ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE));
            p.getInventory().selected = 4;
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(p, InteractionHand.MAIN_HAND, zv));
            Villager cured = EntityType.VILLAGER.create(level);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingConversionEvent.Post(zv, cured));
            p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 600));
            for (int i = 0; i < 2; i++) {
                var cow = EntityType.COW.create(level);
                cow.moveTo(origin.x + 6 + i * 0.6, origin.y, origin.z - 4);
                level.addFreshEntity(cow);
                cow.setInLove(p);
            }
            log("staff_bolus: Ren (golem mended, cure, raid won): golem hp " + g.getHealth() + "; " + virtues(p) + " (want ren 3+1+8+15 = 27, +1 when the cows breed)");
        });
        if (w == 330) onServer(server, p -> {
            log("staff_bolus: after the cows: " + virtues(p) + ", calves " + p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, p.getBoundingBox().inflate(20), c -> c.isBaby()).size());
            Villager v = EntityType.VILLAGER.create(p.serverLevel());
            v.moveTo(origin.x, origin.y, origin.z - 6);
            p.serverLevel().addFreshEntity(v);
            v.hurt(p.serverLevel().damageSources().playerAttack(p), 1000);
            log("staff_bolus: a villager killed: " + virtues(p) + " (want ren unchanged)");
            JinGang.set(p, "zhi", 12);
            JinGang.set(p, "yong", 12);
            JinGang.set(p, "ren", 12);
            log("staff_bolus: all three at 12: " + virtues(p) + " (want tier 2)");
        });
        if (w == 345) onServer(server, p -> {
            log(String.format("staff_bolus: tier 2 attributes: armor %.1f, damage %.1f, speed %.4f, max health %.1f", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR),
                    p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED),
                    p.getMaxHealth()));
            for (String v : JinGang.VIRTUES) JinGang.set(p, v, 100);
            JinGang.apply(p);
            log(String.format("staff_bolus: tier %d attributes: armor %.1f, damage %.1f, speed %.4f, max health %.1f", JinGang.tier(p),
                    p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR), p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE),
                    p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED), p.getMaxHealth()));
        });
        // hardened by a blow, then a heavier one back
        if (w == 370) onServer(server, p -> {
            var level = p.serverLevel();
            var z = EntityType.HUSK.create(level);
            z.moveTo(origin.x, origin.y, origin.z + 2, 180, 0);
            z.setNoAi(true);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
            z.setHealth(100);
            level.addFreshEntity(z);
            dummies.add(z);
            p.getInventory().selected = 0;
            p.hurt(level.damageSources().mobAttack(z), 4);
            var res = p.getEffect(MobEffects.DAMAGE_RESISTANCE);
            log("staff_bolus: struck -> Resistance " + (res == null ? "none" : "amp " + res.getAmplifier() + " for " + res.getDuration()));
        });
        if (w == 400) onServer(server, p -> {
            var z = dummies.get(0);
            float before = z.getHealth();
            p.attack(z);
            float hard = before - z.getHealth();
            z.setHealth(100);
            z.invulnerableTime = 0;
            p.resetAttackStrengthTicker();
            log(String.format("staff_bolus: the blow after hardening took %.1f", hard));
        });
        if (w == 440) onServer(server, p -> {
            var z = dummies.get(0);
            z.removeAllEffects();
            float before = z.getHealth();
            p.attack(z);
            log(String.format("staff_bolus: a plain blow took %.1f (want %d less than the hardened one, Rupture aside)", before - z.getHealth(), 1 + JinGang.tier(p)));
        });
        if (w == 460) {
            var lp = mc.player;
            if (lp != null)
                for (ItemStack st : lp.getInventory().items)
                    if (st.is(Pinky.JIN_GANG_CASE.get()))
                        log("staff_bolus: the case's tooltip: " + st.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), lp,
                                net.minecraft.world.item.TooltipFlag.NORMAL).stream().map(c -> c.getString()).toList());
        }
        if (w == 500) onServer(server, p -> {
            dummies.forEach(net.minecraft.world.entity.Entity::discard);
            p.removeAllEffects();
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            log("staff_bolus done");
        });
    }

    /** Noticed and unfound, past the sure hour: a pack has to come at the next minute's roll (and the reminder on a second notice). */
    private static void nightWatch(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            var level = p.serverLevel();
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(120)).forEach(net.minecraft.world.entity.Entity::discard);
            PinkyData.reset(p);
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 80, 4, false, false));
            level.setDayTime(17600);
            p.server.setDifficulty(Difficulty.NORMAL, true);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true, server);
            PinkyData.notice(p);
            PinkyData.notice(p);
            log("night_watch: noticed " + PinkyData.noticed(p) + ", found " + PinkyData.found(p) + ", time " + level.getDayTime() % 24000 + ", game time mod 1200 = "
                    + level.getGameTime() % 1200);
        });
        if (w > 0 && w % 100 == 0) onServer(server, p -> {
            int n = p.serverLevel().getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(96)).size();
            if (n > 0 && !logged) {
                logged = true;
                log("night_watch: " + n + " hares came at w " + w + " (want by ~1200)");
            }
        });
        if (w == 1300) onServer(server, p -> {
            if (!logged) log("night_watch: NO hares came");
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            logged = false;
            p.serverLevel().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            p.serverLevel().getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(120)).forEach(net.minecraft.world.entity.Entity::discard);
            log("night_watch done");
        });
    }

    static boolean logged;

    /** A camera of its own (a client-side stand nobody sees), so the player is seen from any side. */
    static net.minecraft.world.entity.decoration.ArmorStand eye;

    static void eye(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        if (eye == null || eye.level() != mc.level) eye = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, x, y, z);
        eye.moveTo(x, y, z, yaw, pitch);
        eye.setOldPosAndRot();
        eye.yHeadRot = eye.yHeadRotO = yaw;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (mc.getCameraEntity() != eye) mc.setCameraEntity(eye);
    }

    /** The staff in the player's hand beside Jia Qiu's in his: from the side, quarter front (the sprite's view), F5, a swing, walking. */
    private static void staffHold(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            var level = p.serverLevel();
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
            if (origin == Vec3.ZERO) origin = p.position();
            origin = origin.add(0, 0, 140);
            BlockPos o = BlockPos.containing(origin);
            for (int x = -16; x <= 16; x++)
                for (int z = -16; z <= 16; z++) {
                    level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                    for (int y = 0; y < 5; y++) level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
                }
            level.setDayTime(6000);
            p.setGameMode(GameType.SURVIVAL);
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(Pinky.TIANGANG_STAFF.get()));
            p.getInventory().selected = 0;
            p.teleportTo(level, origin.x, origin.y, origin.z, 0, 0);
            p.server.setDifficulty(Difficulty.NORMAL, true);
            qiu = Pinky.JIA_QIU.get().create(level);
            qiu.moveTo(origin.x, origin.y, origin.z + 4, 0, 0);
            qiu.setYHeadRot(0);
            qiu.setYBodyRot(0);
            qiu.setNoAi(true);
            level.addFreshEntity(qiu);
        });
        var lp = mc.player;
        if (lp == null) return;
        double x = lp.getX(), y = lp.getY(), z = lp.getZ();
        mc.options.hideGui = w > 24;
        if (w == 10) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 20) grab(mc, shot + "_first");
        if (w >= 25 && w < 32) eye(mc, x - 5, y, z + 2, -90, 8);
        if (w == 31) grab(mc, shot + "_side");
        if (w >= 32 && w < 38) eye(mc, x - 2.2, y, z + 2.4, -137, 12);
        if (w == 37) grab(mc, shot + "_quarter");
        if (w >= 38 && w < 44) eye(mc, x - 2.4, y, z + 6.6, -137, 12);
        if (w == 43) grab(mc, shot + "_quarter_qiu");
        if (w == 44) {
            mc.setCameraEntity(lp);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        if (w == 50) grab(mc, shot + "_back");
        if (w == 50) onServer(server, p -> qiu.discard());
        if (w == 51) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (w == 57) grab(mc, shot + "_front");
        if (w >= 60 && w < 130) eye(mc, x - 3.2, y, z, -90, 8);
        if (w == 66) lp.swing(InteractionHand.MAIN_HAND);
        if (w >= 80 && w < 120) lp.walkAnimation.update(1f, 0.4f);        // (they can't walk while the camera isn't theirs: the legs and arms only)
        if (w >= 64 && w < 120 && w % 2 == 0) grab(mc, shot + String.format("_move_f%03d", w));
        if (w == 130) {
            mc.setCameraEntity(lp);
            mc.options.hideGui = false;
            onServer(server, p -> p.server.setDifficulty(Difficulty.PEACEFUL, true));
        }
    }

    // ------------------------------------------------------------------ the Lord of Hongyuan

    static net.minecraft.world.entity.animal.IronGolem lordBag;
    /** {name, at, frames for, how far the golem is}. */
    static final Object[][] LORD_MOVES = {{"path", 20, 30, 3.0}, {"cleave", 60, 44, 3.4}, {"carve", 120, 96, 4.0}, {"lonesome", 230, 100, 4.0},
            {"keenclaw", 345, 46, 3.0}, {"carve3", 405, 104, 4.0}};

    static net.minecraft.world.entity.LivingEntity hardFoe;
    static double hardY, hardA, hardStepY, hardStepA;

    /** Hills of {@code amp}, about a patch's middle. */
    static int hill(int x, int z, int seed, double amp) {
        return (int) Math.round(amp * (Math.sin(x / 4.0 + seed) + Math.cos(z / 5.0 + seed * 2)));
    }

    static void hillPatch(net.minecraft.server.level.ServerLevel level, BlockPos o, int seed, double amp) {
        for (int x = -22; x <= 22; x++)
            for (int z = -18; z <= 26; z++) {
                int h = hill(x, z, seed, amp);
                for (int y = -8; y <= h; y++) level.setBlock(o.offset(x, y, z), (y == h ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
                if (level.random.nextInt(6) == 0) level.setBlock(o.offset(x, h + 1, z), Blocks.SHORT_GRASS.defaultBlockState(), 2);
            }
    }

    /**
     * The Carve's cutscene in harder spots: on hills with each Adept (and how often there'd be room for it, by how steep they are); on
     * bosses as they are, awake (Lei Heng, the Toad, a Ravager, a Warden) and too wide for it (a slime). (The Mountain, the Dreaming Current: LCorpTour's carve_breach.)
     */
    private static void carveHard(Minecraft mc, MinecraftServer server, int w, boolean hills) {
        final String shot = "tour_pinky_00_pinky_carve";
        final double[] amps = {1.6, 1.6, 1.6, 1.6, 1.0, 2.2, 3.0};
        if (w == 0) onServer(server, p -> {
            var level = p.serverLevel();
            if (origin == Vec3.ZERO) origin = p.position();
            origin = new Vec3(Math.floor(origin.x) + 0.5, origin.y, Math.floor(origin.z) + (hills ? 900.5 : 1300.5));
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.server.setDifficulty(Difficulty.NORMAL, true);
            p.getInventory().add(new ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "projectminecraft pinky lord 3");
            level.setDayTime(3500);
            for (int i = 0; i < (hills ? amps.length : HARD_BOSSES.length); i++) {
                BlockPos o = BlockPos.containing(origin).offset(i * 80, 8, 0);
                if (hills) hillPatch(level, o, i, amps[i]);
                else for (int x = -22; x <= 22; x++) for (int z = -18; z <= 26; z++) level.setBlock(o.offset(x, -1, z), Blocks.SMOOTH_SANDSTONE.defaultBlockState(), 2);
                if (!hills) continue;
                var rs = net.minecraft.util.RandomSource.create(7);
                int[] got = new int[4];
                for (int k = 0; k < 4; k++)
                    for (int n = 0; n < 60; n++) {
                        int vx = rs.nextInt(17) - 8, vz = rs.nextInt(17) - 4;
                        double a = rs.nextDouble() * Math.PI * 2, b = a + 1 + rs.nextDouble() * 4;
                        int px = vx + (int) Math.round(Math.cos(a) * 3), pz = vz + (int) Math.round(Math.sin(a) * 3), ax = vx + (int) Math.round(Math.cos(b) * 3), az = vz + (int) Math.round(Math.sin(b) * 3);
                        Vec3 v = Vec3.atBottomCenterOf(o.offset(vx, hill(vx, vz, i, amps[i]) + 1, vz)), you = Vec3.atBottomCenterOf(o.offset(px, hill(px, pz, i, amps[i]) + 1, pz)),
                                ad = Vec3.atBottomCenterOf(o.offset(ax, hill(ax, az, i, amps[i]) + 1, az));
                        if (com.slop.projectminecraft.identity.CarveScene.room(p, you, v, ad, k, 0, 6) != null) got[k]++;
                    }
                log(String.format("carve_hard: hills of %.1f: room %d %d %d %d of 60 (mao wu you si)", amps[i], got[0], got[1], got[2], got[3]));
            }
        });
        if (mc.player == null) return;
        if (w == 5) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 2) onServer(server, p -> p.teleportTo(p.serverLevel(), origin.x, origin.y + 13, origin.z, 0, 0));
        int cases = hills ? 4 : HARD_BOSSES.length, i = (w - 100) / HARD_LEN, t = (w - 100) % HARD_LEN;
        if (w < 100 || i >= cases) return;
        // (-DdreamOnly=name,...: just those)
        String some = System.getProperty("projectminecraft.tour.dreamOnly", "");
        if (!some.isEmpty() && Arrays.stream(some.split(",")).noneMatch((hills ? "hill" + Adept.NAMES[i] : (String) HARD_BOSSES[i][0])::equals)) {
            ticks += HARD_LEN - 1 - t;
            return;
        }
        final int kind = hills ? i : (int) HARD_BOSSES[i][1];
        final String name = hills ? "hill" + Adept.NAMES[i] : (String) HARD_BOSSES[i][0];
        if (t == 0) onServer(server, p -> {
            var level = p.serverLevel();
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(120)).forEach(net.minecraft.world.entity.Entity::discard);
            BlockPos o = BlockPos.containing(origin).offset(i * 80, 8, 0);
            int hy = hills ? hill(0, 0, i, amps[i]) + 1 : 0, hf = hills ? hill(0, 5, i, amps[i]) + 1 : 0;
            Vec3 at = Vec3.atBottomCenterOf(o.offset(0, hy, 0)), foe = Vec3.atBottomCenterOf(o.offset(0, hf, name.equals("toad") || name.equals("slime") ? 6 : name.equals("silt") ? 9 : 5));
            p.teleportTo(level, at.x, at.y, at.z, 0, 0);
            p.setDeltaMovement(Vec3.ZERO);
            p.setHealth(p.getMaxHealth());
            p.removeAllEffects();
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 400, 4, false, false));
            net.minecraft.world.entity.Mob m = switch (name) {
                case "ravager" -> EntityType.RAVAGER.create(level);
                case "lei" -> com.slop.projectminecraft.registry.ModEntities.LEI_HENG.get().create(level);
                case "warden" -> EntityType.WARDEN.create(level);
                case "toad" -> com.slop.projectminecraft.registry.ModEntities.BLUBBERING_TOAD.get().create(level);
                case "slime" -> EntityType.SLIME.create(level);
                case "silt" -> com.slop.projectminecraft.registry.ModEntities.SILTCURRENT.get().create(level);
                case "fell" -> com.slop.projectminecraft.registry.ModEntities.FLUCHSCHUTZE.get().create(level);
                default -> EntityType.IRON_GOLEM.create(level);
            };
            m.moveTo(foe.x, foe.y, foe.z, 180, 0);
            m.setYHeadRot(180);
            m.setYBodyRot(180);
            if (m instanceof com.slop.projectminecraft.abno.toad.BlubberingToad td) td.setHome(BlockPos.containing(foe));
            if (m instanceof com.slop.projectminecraft.abno.siltcurrent.Siltcurrent si) si.setHome(BlockPos.containing(foe));
            if (m instanceof com.slop.projectminecraft.abno.Fluchschutze fl) fl.setHome(BlockPos.containing(foe));
            // (or it digs itself back in)
            if (m instanceof net.minecraft.world.entity.monster.warden.Warden wd) wd.getBrain().setMemoryWithExpiry(net.minecraft.world.entity.ai.memory.MemoryModuleType.DIG_COOLDOWN, net.minecraft.util.Unit.INSTANCE, 1200);
            if (m instanceof net.minecraft.world.entity.monster.Slime sl) sl.setSize(14, true);
            if (hills || name.equals("slime")) m.setNoAi(true);
            var hp = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (hp.getBaseValue() < 400) hp.setBaseValue(400);
            m.setHealth(m.getMaxHealth());
            m.setPersistenceRequired();
            level.addFreshEntity(m);
            hardFoe = m;
            com.slop.projectminecraft.identity.PinkyKit.tourReady(p);
        });
        if (t == 24) onServer(server, p -> {
            com.slop.projectminecraft.identity.PinkyKit.tourReady(p);
            com.slop.projectminecraft.identity.PinkyKit.tourTier(p, 3);
            com.slop.projectminecraft.identity.PinkyKit.tourContamination(p, 2);
            com.slop.projectminecraft.identity.PinkyKit.tourNext(p, kind);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, hardFoe.getEyePosition());
            com.slop.projectminecraft.identity.PinkyKit.use(p, true);
        });
        if (t == 27) onServer(server, p -> {
            if (!com.slop.projectminecraft.identity.PinkyKit.debug(p).startsWith("skill 0")) return;
            log("carve_hard: " + name + " refused: hand " + p.getMainHandItem() + " foe found " + p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(12)).size() + " foe alive " + hardFoe.isAlive());
        });
        // (their blows can't spoil the answer: it's the scene that's tested)
        if (t > 24 && t < 100) onServer(server, p -> p.serverLevel().getEntitiesOfClass(Adept.class, p.getBoundingBox().inflate(40)).forEach(a -> a.setInvulnerable(true)));
        boolean on = com.slop.projectminecraft.client.CinematicCamera.active();
        var ad = mc.level.getEntitiesOfClass(Adept.class, mc.player.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
        if (!on) hardY = Double.NaN;
        else {
            double y = mc.player.getY(), a = ad == null ? 0 : ad.getY();
            if (!Double.isNaN(hardY)) {
                if (Math.abs(y - hardY) > 1 || Math.abs(a - hardA) > 1) log(String.format("carve_hard: %s step +%d: you %.2f to %.2f, adept %.2f to %.2f", name, t, hardY - origin.y - 8, y - origin.y - 8, hardA - origin.y - 8, a - origin.y - 8));
                hardStepY = Math.max(hardStepY, Math.abs(y - hardY));
                hardStepA = Math.max(hardStepA, Math.abs(a - hardA));
            }
            hardY = y;
            hardA = a;
            if (t % 2 == 0) grab(mc, shot + "_" + name + String.format("_f%03d", t));
        }
        if (t == 0) hardStepY = hardStepA = 0;
        if (t > 24 && t % 10 == 0) onServer(server, p -> log("carve_hard: " + name + " +" + t + ": " + com.slop.projectminecraft.identity.PinkyKit.debug(p) + String.format(" | you %.1f %.1f %.1f hp %.0f | foe %.2f %.2f %.2f hp %.0f of %.0f", p.getX() - origin.x - i * 80, p.getY() - origin.y - 8,
                p.getZ() - origin.z, p.getHealth(), hardFoe.getX() - origin.x - i * 80, hardFoe.getY() - origin.y - 8, hardFoe.getZ() - origin.z, hardFoe.getHealth(), hardFoe.getMaxHealth())));
        if (t == HARD_LEN - 6) {
            grab(mc, shot + "_" + name + "_after");
            onServer(server, p -> log(String.format("carve_hard: %s END: steps up/down a tick: you %.2f adept %.2f; clear of blocks %b; on the ground %b; foe ai %b gravity %b alive %b", name, hardStepY, hardStepA, p.serverLevel().noCollision(p), p.onGround(),
                    hardFoe instanceof net.minecraft.world.entity.Mob m && !m.isNoAi(), !hardFoe.isNoGravity(), hardFoe.isAlive())));
        }
    }

    static void lordPlace(ServerPlayer p, double dist) {
        var level = p.serverLevel();
        level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
        p.teleportTo(level, origin.x, origin.y, origin.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.setHealth(p.getMaxHealth());
        lordBag = EntityType.IRON_GOLEM.create(level);
        lordBag.moveTo(origin.x, origin.y, origin.z + dist, 180, 0);
        lordBag.setYHeadRot(180);
        lordBag.setYBodyRot(180);
        lordBag.setNoAi(true);
        lordBag.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
        lordBag.setHealth(400);
        level.addFreshEntity(lordBag);
        com.slop.projectminecraft.identity.PinkyKit.tourReady(p);
    }

    private static void lordId(Minecraft mc, MinecraftServer server, int w, String shot) {
        final int id = com.slop.projectminecraft.identity.Identity.PINKY;
        if (w == 0) onServer(server, p -> {
            var level = p.serverLevel();
            if (origin == Vec3.ZERO) origin = p.position();
            origin = new Vec3(Math.floor(origin.x) + 0.5, origin.y, Math.floor(origin.z) + 200.5);
            BlockPos o = BlockPos.containing(origin);
            for (int x = -14; x <= 14; x++)
                for (int z = -12; z <= 18; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.POLISHED_ANDESITE.defaultBlockState());
            level.setDayTime(6000);
            p.setGameMode(GameType.SURVIVAL);
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.server.setDifficulty(Difficulty.NORMAL, true);
            p.getInventory().add(new ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
            p.getInventory().add(new ItemStack(Pinky.JIN_GANG_CASE.get()));
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
            var t = new net.minecraft.nbt.CompoundTag();
            t.putBoolean("pda", true);
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
            com.slop.projectminecraft.identity.Identity.markVision(p, id);
            boolean synced = com.slop.projectminecraft.identity.Identity.syncCard(p, new ItemStack(Pinky.PINKY_CARD.get()), id);
            p.teleportTo(level, origin.x, origin.y, origin.z, 0, 0);
            com.slop.projectminecraft.identity.Identity.transform(p, id);
            com.slop.projectminecraft.identity.PinkyKit.tourTier(p, 3);
            log("pinky_id: card synced " + synced + ", worn " + com.slop.projectminecraft.identity.Identity.active(p) + ", in hand " + p.getMainHandItem().getItem()
                    + ", case kept " + (p.getInventory().countItem(Pinky.JIN_GANG_CASE.get()) > 0) + ", diamonds put away " + (p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 0)
                    + ", name " + com.slop.projectminecraft.identity.Identity.name(id, p).getString());
        });
        var lp = mc.player;
        if (lp == null) return;
        double x = lp.getX(), y = lp.getY(), z = lp.getZ();
        if (w == 5) mc.options.hideGui = true;
        if (w == 5) {
            mc.setCameraEntity(lp);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            com.slop.projectminecraft.client.CinematicCamera.play(new com.slop.projectminecraft.client.CinematicCamera.Director() {
                public int duration() {
                    return 100000;
                }

                public void frame(float t, com.slop.projectminecraft.client.CinematicCamera.Shot s) {
                    s.lookAt(origin.add(-6.5, 1.9, 2.6), origin.add(0, 1.2, 2.6));
                    s.letterbox = 0;
                }
            });
        }
        for (Object[] m : LORD_MOVES) {
            String name = (String) m[0];
            int at = (Integer) m[1], len = (Integer) m[2];
            double dist = (Double) m[3];
            if (w == at - 6) onServer(server, p -> {
                lordPlace(p, dist);
                com.slop.projectminecraft.identity.PinkyKit.tourContamination(p, name.equals("carve3") ? 3 : 0);
            });
            if (w == at) onServer(server, p -> {
                switch (name) {
                    case "path" -> com.slop.projectminecraft.identity.PinkyKit.swing(p);
                    case "cleave" -> com.slop.projectminecraft.identity.PinkyKit.use(p, false);
                    case "keenclaw" -> com.slop.projectminecraft.identity.PinkyKit.guard(p);
                    default -> com.slop.projectminecraft.identity.PinkyKit.use(p, true);
                }
                log("pinky_id: " + name + " -> skill " + com.slop.projectminecraft.identity.PinkyKit.skill(p));
            });
            if (name.equals("lonesome") && w == at + 30) onServer(server, com.slop.projectminecraft.identity.PinkyKit::tourBreak);
            if (name.equals("keenclaw") && w == at + 8) onServer(server, p -> {
                float before = p.getHealth();
                p.hurt(p.damageSources().mobAttack(lordBag), 6);
                log("pinky_id: struck in the stance -> skill " + com.slop.projectminecraft.identity.PinkyKit.skill(p) + " (want 7), took " + (before - p.getHealth()));
            });
            if (w > at && w < at + len && w % 12 == 0) onServer(server, p -> log("pinky_id: " + name + " +" + (w - at) + ": " + com.slop.projectminecraft.identity.PinkyKit.debug(p)));
            if (w >= at && w < at + len && (w - at) % 2 == 0) grab(mc, shot + "_" + name + String.format("_f%03d", w - at));
            if (w == at + len) onServer(server, p -> log(String.format("pinky_id: %s: golem took %.1f of %.0f; Heishou about: adept %d, hares %d", name, lordBag.getMaxHealth() - lordBag.getHealth(),
                    lordBag.getMaxHealth(), p.serverLevel().getEntitiesOfClass(Adept.class, p.getBoundingBox().inflate(40)).size(),
                    p.serverLevel().getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(40)).size())));
        }
        // Tarnished Blood: a killing blow, refused
        if (w == 520) onServer(server, p -> {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(lordBag), 500);
            log("pinky_id: a killing blow -> hp " + p.getHealth() + ", still worn " + com.slop.projectminecraft.identity.Identity.active(p) + " (want 1, " + id + ")");
        });
        if (w == 524) grab(mc, shot + "_tarnished");
        // first person
        if (w == 540) {
            com.slop.projectminecraft.client.CinematicCamera.stop();
            mc.setCameraEntity(lp);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            onServer(server, p -> lordPlace(p, 4));
        }
        if (w == 552) grab(mc, shot + "_fp_held");
        if (w == 555) onServer(server, com.slop.projectminecraft.identity.PinkyKit::swing);
        if (w == 595) onServer(server, p -> com.slop.projectminecraft.identity.PinkyKit.use(p, false));
        if (w == 645) onServer(server, p -> com.slop.projectminecraft.identity.PinkyKit.use(p, true));
        if (w >= 555 && w < 740 && (w - 555) % 2 == 0) grab(mc, shot + String.format("_fp_f%03d", w - 555));
        // the stance: front, side, back; then at a run
        if (w == 745) {
            mc.options.hideGui = true;
            onServer(server, p -> {
                lordPlace(p, 4);
                lordBag.discard();
            });
        }
        if (w >= 750 && w < 756) eye(mc, x - 2.6, y, z + 2.8, -137, 10);
        if (w == 755) grab(mc, shot + "_stance_quarter");
        if (w >= 756 && w < 762) eye(mc, x - 4.2, y, z, -90, 6);
        if (w == 761) grab(mc, shot + "_stance_side");
        if (w >= 762 && w < 768) eye(mc, x - 2.4, y, z - 3.2, -37, 10);
        if (w == 767) grab(mc, shot + "_stance_back");
        if (w >= 770 && w < 800) {
            eye(mc, x - 4.2, y, z, -90, 6);
            lp.setSprinting(true);
            lp.walkAnimation.update(1f, 0.4f);
        }
        if (w >= 782 && w < 800 && w % 2 == 0) grab(mc, shot + String.format("_run_f%03d", w));
        if (w == 800) {
            lp.setSprinting(false);
            mc.setCameraEntity(lp);
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        if (w == 812) grab(mc, shot + "_front");
        if (w == 814) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.hideGui = false;
        }
        if (w == 824) grab(mc, shot + "_hud");
        // his page in the Mirror
        if (w == 830) onServer(server, com.slop.projectminecraft.identity.Identity::openTerminal);
        if (w == 850 && mc.screen instanceof com.slop.projectminecraft.client.identity.MirrorScreen ms)
            for (int i = 0; i < id; i++) {
                float[] pt = ms.tourPoint("world");
                ms.mouseClicked(pt[0], pt[1], 0);
            }
        if (w == 880) grab(mc, shot + "_mirror_summary");
        for (int t = 1; t <= 2; t++) {
            if (w == 860 + t * 25 && mc.screen instanceof com.slop.projectminecraft.client.identity.MirrorScreen ms) {
                float[] pt = ms.tourPoint("tab" + t);
                ms.mouseClicked(pt[0], pt[1], 0);
            }
            if (w == 880 + t * 25) grab(mc, shot + "_mirror_tab" + t);
        }
        // the Mirror's vision of it, as Jia Qiu's yield shows it the first time
        if (w == 940) {
            mc.setScreen(null);
            onServer(server, p -> {
                var t = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
                t.remove("visions");
                p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                com.slop.projectminecraft.identity.Identity.firstVision(p, id);
            });
        }
        if (w == 965) grab(mc, shot + "_vision");
        // (his skills were readied again for the first-person part: this one's refused, the next isn't)
        if (w == 945) onServer(server, p -> {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().generic(), 500);
            log("pinky_id: a killing blow -> hp " + p.getHealth() + ", worn " + com.slop.projectminecraft.identity.Identity.active(p) + " (want 1, 4)");
        });
        // killed again, too soon: the Identity's knocked out of you
        if (w == 1000) onServer(server, p -> {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().generic(), 500);
            log("pinky_id: killed again -> hp " + p.getHealth() + ", worn " + com.slop.projectminecraft.identity.Identity.active(p) + " (want 8, -1), diamonds back "
                    + (p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 3) + ", case " + p.getInventory().countItem(Pinky.JIN_GANG_CASE.get()));
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, new net.minecraft.nbt.CompoundTag());
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            log("pinky_id done");
        });
    }

    /** Every page of the Mirror for each of the IDs, fully uptied; then the upties page as it is at tier I. */
    private static void mirror(Minecraft mc, MinecraftServer server, int w, String shot) {
        final var ids = com.slop.projectminecraft.identity.Identity.IDS;
        if (w == 0) onServer(server, p -> {
            p.getInventory().clearContent();
            p.getInventory().add(new ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
            var t = new net.minecraft.nbt.CompoundTag();
            t.putBoolean("pda", true);
            t.putBoolean("vision", true);
            t.putInt("visions", 31);
            t.putInt("extracted", 31);
            t.putInt("synced", 31);
            for (int i = 0; i < ids.length; i++) t.putInt("tier" + i, 3);
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
            com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.PINKY);
        });
        if (w == 20) onServer(server, com.slop.projectminecraft.identity.Identity::openTerminal);
        if (w == 610) {
            mc.setScreen(null);
            onServer(server, p -> {
                var t = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
                for (int i = 0; i < ids.length; i++) t.putInt("tier" + i, 1);
                p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                com.slop.projectminecraft.identity.Identity.openTerminal(p);
            });
        }
        // a smaller GUI: the skill page has room for the passive there
        if (w == 775) {
            mc.setScreen(null);
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            onServer(server, p -> {
                var t = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
                for (int i = 0; i < ids.length; i++) t.putInt("tier" + i, 3);
                p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                com.slop.projectminecraft.identity.Identity.openTerminal(p);
            });
        }
        if (w == 1080) {
            mc.setScreen(null);
            mc.options.guiScale().set(0);
            mc.resizeDisplay();
            onServer(server, p -> p.setData(com.slop.projectminecraft.identity.Identity.DATA, new net.minecraft.nbt.CompoundTag()));
        }
        if (!(mc.screen instanceof com.slop.projectminecraft.client.identity.MirrorScreen ms)) return;
        java.util.function.Consumer<String> click = what -> {
            float[] pt = ms.tourPoint(what);
            ms.mouseClicked(pt[0], pt[1], 0);
        };
        String[] pages = {"tab0", "tab1", "skill1", "skill2", "skill3", "skill4", "tab2", "icon1"};
        for (int i = 0; i < ids.length; i++)
            for (int k = 0; k < pages.length; k++) {
                int at = 40 + i * 112 + k * 14;
                if (w == at) click.accept(pages[k]);
                if (w == at + 12) grab(mc, shot + "_" + ids[i] + "_" + k + "_" + pages[k]);
                if (w == at + 13 && k == pages.length - 1) {
                    click.accept("icon1");
                    click.accept("world");
                }
            }
        for (int i = 0; i < ids.length; i++) {
            if (w == 630 + i * 28) click.accept("tab2");
            if (w == 650 + i * 28) grab(mc, shot + "_tier1_" + i);
            if (w == 652 + i * 28) click.accept("world");
            if (w == 800 + i * 55) click.accept("tab1");
            if (w == 814 + i * 55) grab(mc, shot + "_small_skill_" + i);
            if (w == 815 + i * 55) click.accept("tab2");
            if (w == 829 + i * 55) click.accept("icon1");
            if (w == 845 + i * 55) {
                grab(mc, shot + "_small_info_" + i);
                click.accept("icon1");
            }
            if (w == 847 + i * 55) click.accept("world");
        }
    }

    /** Nobody there: the swing and the cleave only cut air (the log must hold no cut_* and no butt). */
    private static void miss(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "projectminecraft pinky lord 2");
        });
        if (w >= 10 && w % 10 == 0) onServer(server, p -> p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(40)).forEach(net.minecraft.world.entity.Entity::discard));
        if (w == 31) onServer(server, com.slop.projectminecraft.identity.PinkyKit::swing);
        if (w == 81) onServer(server, p -> com.slop.projectminecraft.identity.PinkyKit.use(p, false));
        if (w == 35 || w == 85) onServer(server, p -> log("pinky_miss: skill " + com.slop.projectminecraft.identity.PinkyKit.skill(p)));
        if (w == 145) onServer(server, p -> p.setData(com.slop.projectminecraft.identity.Identity.DATA, new net.minecraft.nbt.CompoundTag()));
    }

    /** The four Adepts by turns, one golem, from up and to the side. */
    private static void adepts(Minecraft mc, MinecraftServer server, int w, String shot) {
        final int id = com.slop.projectminecraft.identity.Identity.PINKY, every = 130;
        if (w == 0) onServer(server, p -> {
            var level = p.serverLevel();
            if (origin == Vec3.ZERO) origin = p.position();
            origin = new Vec3(Math.floor(origin.x) + 0.5, origin.y, Math.floor(origin.z) + 400.5);
            BlockPos o = BlockPos.containing(origin);
            for (int x = -18; x <= 18; x++)
                for (int z = -14; z <= 22; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.server.setDifficulty(Difficulty.NORMAL, true);
            p.getInventory().add(new ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "projectminecraft pinky lord 2");
            lordPlace(p, 4);
            com.slop.projectminecraft.identity.PinkyKit.tourNext(p, 0);
        });
        var lp = mc.player;
        if (lp == null) return;
        if (w == 5) {
            mc.options.hideGui = true;
            mc.setCameraEntity(lp);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            com.slop.projectminecraft.client.CinematicCamera.play(new com.slop.projectminecraft.client.CinematicCamera.Director() {
                public int duration() {
                    return 100000;
                }

                public void frame(float t, com.slop.projectminecraft.client.CinematicCamera.Shot s) {
                    s.lookAt(origin.add(-7.5, 3.4, -0.5), origin.add(0.4, 1.1, 4.2));
                    s.letterbox = 0;
                }
            });
        }
        for (int i = 0; i < 5; i++) {
            int at = 20 + i * every, k = i % 4;
            String name = Adept.NAMES[k] + (i > 3 ? "2" : "");
            if (w == at) onServer(server, p -> {
                // (the chunk may have come back with another of it)
                p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, p.getBoundingBox().inflate(40)).forEach(g -> lordBag = g);
                lordBag.setHealth(400);
                p.setHealth(p.getMaxHealth());
                com.slop.projectminecraft.identity.PinkyKit.tourReady(p);
                com.slop.projectminecraft.identity.PinkyKit.use(p, true);
            });
            if (w > at && w < at + 120 && (w - at) % 5 == 0) onServer(server, p -> log("pinky_adepts: " + name + " +" + (w - at) + ": " + com.slop.projectminecraft.identity.PinkyKit.debug(p) + " | about "
                    + p.serverLevel().getEntitiesOfClass(Adept.class, p.getBoundingBox().inflate(40)).stream().map(a -> Adept.NAMES[a.kind()] + " s" + a.state() + String.format(" %.1f off", a.distanceTo(lordBag))).toList()));
            if (w >= at + 16 && w < at + 116) grab(mc, shot + "_" + name + String.format("_f%03d", w - at));
        }
        if (w >= 672 && w < 760 && w % 2 == 0) grab(mc, shot + String.format("_alone_f%03d", w - 672));
        if (w == 760) onServer(server, p -> log("pinky_adepts: on their own, golem at " + lordBag.getHealth() + " of 400"));
        if (w == 762) {
            com.slop.projectminecraft.client.CinematicCamera.stop();
            mc.setCameraEntity(lp);
            mc.options.hideGui = false;
            onServer(server, com.slop.projectminecraft.identity.PinkyKit::tourReady);
        }
        for (int t = 0; t < 4; t++) {
            final int k = t;
            if (w == 764 + t * 5) onServer(server, p -> com.slop.projectminecraft.identity.PinkyKit.tourNext(p, k));
            if (w == 768 + t * 5) grab(mc, shot + "_hud_" + Adept.NAMES[t]);
        }
        if (w == 790) onServer(server, p -> {
            lordPlace(p, 4);
            com.slop.projectminecraft.identity.PinkyKit.use(p, true);
        });
        if (w == 790 + 30) onServer(server, p -> p.serverLevel().getEntitiesOfClass(Adept.class, p.getBoundingBox().inflate(40)).forEach(a -> {
            for (int i = 0; i < 2; i++) {
                a.invulnerableTime = 0;
                a.hurt(p.damageSources().mobAttack(lordBag), 4);
            }
        }));
        if (w == 790 + 36) onServer(server, p -> log("pinky_adepts: struck twice -> skill " + com.slop.projectminecraft.identity.PinkyKit.skill(p) + " (want 5)"));
        if (w == 900) onServer(server, p -> {
            lordPlace(p, 4);
            com.slop.projectminecraft.identity.PinkyKit.use(p, true);
        });
        if (w == 924) onServer(server, p -> lordBag.kill());
        if (w == 934) onServer(server, p -> about(p, "the foe dead as they answer (want skill 0)"));
        if (w == 1000) onServer(server, p -> {
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, new net.minecraft.nbt.CompoundTag());
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            log("pinky_adepts done");
        });
    }

    /** The Carve in petals: its cutscene with each Adept as the player sees it; then where there's no room, at too little Contamination, and with the foe dead halfway. */
    private static void carve(Minecraft mc, MinecraftServer server, int w, String shot) {
        final int every = 250;
        if (w == 0) onServer(server, p -> {
            var level = p.serverLevel();
            if (origin == Vec3.ZERO) origin = p.position();
            origin = new Vec3(Math.floor(origin.x) + 0.5, origin.y, Math.floor(origin.z) + 600.5);
            BlockPos o = BlockPos.containing(origin);
            for (int x = -18; x <= 18; x++)
                for (int z = -14; z <= 22; z++) level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.server.setDifficulty(Difficulty.NORMAL, true);
            p.getInventory().add(new ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "projectminecraft pinky lord 3");
            level.setDayTime(3500);
        });
        if (mc.player == null) return;
        if (w == 5) mc.options.setCameraType(CameraType.FIRST_PERSON);
        for (int i = 0; i < 7; i++) {
            int at = 120 + (i < 4 ? i * every : 4 * every + (i - 4) * 150);
            final int n = i;
            String name = i < 4 ? Adept.NAMES[i] : new String[]{"cramped", "less", "dead"}[i - 4];
            // (there before the first of them, or what's put there isn't yet to be found)
            if (n == 0 && w == 2) onServer(server, p -> p.teleportTo(p.serverLevel(), origin.x, origin.y, origin.z, 0, 0));
            if (w == at) onServer(server, p -> {
                lordPlace(p, 4);
                BlockPos o = BlockPos.containing(origin);
                for (int x = -3; x <= 3; x++)
                    for (int y = 0; y < 4; y++)
                        for (int s = -1; s <= 1; s += 2)
                            for (int z = -4; z <= 14; z++) p.serverLevel().setBlockAndUpdate(o.offset(s * 2, y, z), (n == 4 ? Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState());
                com.slop.projectminecraft.identity.PinkyKit.tourTier(p, 3);
                com.slop.projectminecraft.identity.PinkyKit.tourContamination(p, n == 5 ? 0 : 2);
                com.slop.projectminecraft.identity.PinkyKit.tourNext(p, n < 4 ? n : 0);
                com.slop.projectminecraft.identity.PinkyKit.use(p, true);
            });
            if (n == 6 && w == at + 110) onServer(server, p -> lordBag.kill());
            int end = at + (n < 4 ? every : 150);
            if (w > at && w < end && (w - at) % 10 == 0) onServer(server, p -> log("pinky_carve: " + name + " +" + (w - at) + ": " + com.slop.projectminecraft.identity.PinkyKit.debug(p) + String.format(" | you %.1f %.1f %.1f", p.getX() - origin.x, p.getY() - origin.y, p.getZ() - origin.z) + " | "
                    + p.serverLevel().getEntitiesOfClass(Adept.class, p.getBoundingBox().inflate(40)).stream().map(a -> Adept.NAMES[a.kind()] + " s" + a.state() + String.format(" %.1f %.1f %.1f g%b", a.getX() - origin.x, a.getY() - origin.y, a.getZ() - origin.z, !a.isNoGravity())).toList()));
            if (n < 4 && w > at && w < end && w % 2 == 0 && com.slop.projectminecraft.client.CinematicCamera.active()) grab(mc, shot + "_" + name + String.format("_f%03d", w - at));
            if (n < 4 && w == end - 4) grab(mc, shot + "_" + name + "_after");
        }
        if (w == 1490) onServer(server, p -> {
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, new net.minecraft.nbt.CompoundTag());
            p.server.setDifficulty(Difficulty.PEACEFUL, true);
            log("pinky_carve done");
        });
    }

    static void about(ServerPlayer p, String what) {
        var ad = p.serverLevel().getEntitiesOfClass(Adept.class, p.getBoundingBox().inflate(40));
        var ha = p.serverLevel().getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(40));
        log("pinky_call: " + what + ": adepts " + ad.stream().map(net.minecraft.world.entity.Entity::getId).toList() + ", hares " + ha.stream().map(net.minecraft.world.entity.Entity::getId).toList()
                + " | " + com.slop.projectminecraft.identity.PinkyKit.debug(p));
    }

    /** Every move at nobody (no Poise), then at a golem (Poise); the command at tier I and II, given twice (the first ones gone); Jin Gang's Ren kept. */
    private static void lordCall(Minecraft mc, MinecraftServer server, int w, String shot) {
        final int id = com.slop.projectminecraft.identity.Identity.PINKY;
        if (w == 0) onServer(server, p -> {
            var level = p.serverLevel();
            if (origin == Vec3.ZERO) origin = p.position();
            origin = new Vec3(Math.floor(origin.x) + 0.5, origin.y, Math.floor(origin.z) + 300.5);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.server.setDifficulty(Difficulty.NORMAL, true);
            p.getInventory().add(new ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "projectminecraft pinky lord 1");
            lordPlace(p, 4);
            lordBag.discard();
            com.slop.projectminecraft.pinky.JinGang.setEaten(p, true);
            JinGang.set(p, "ren", 20);
            log("pinky_call: worn " + com.slop.projectminecraft.identity.Identity.active(p) + " (want " + id + ")");
        });
        if (w == 20) onServer(server, com.slop.projectminecraft.identity.PinkyKit::swing);
        if (w == 60) onServer(server, p -> com.slop.projectminecraft.identity.PinkyKit.use(p, false));
        if (w == 110) onServer(server, p -> about(p, "swing and Cleaver at nobody (want poise 0/0)"));
        if (w == 112) onServer(server, p -> lordPlace(p, 3));
        if (w == 116) onServer(server, com.slop.projectminecraft.identity.PinkyKit::swing);
        if (w == 150) onServer(server, p -> about(p, "swing at a golem (want poise 2/2)"));
        if (w == 152) onServer(server, p -> com.slop.projectminecraft.identity.PinkyKit.use(p, true));
        if (w == 270) onServer(server, p -> {
            about(p, "tier I, after the Carve (want one adept, no hares)");
            com.slop.projectminecraft.identity.PinkyKit.tourTier(p, 2);
            com.slop.projectminecraft.identity.PinkyKit.tourReady(p);
            com.slop.projectminecraft.identity.PinkyKit.use(p, true);
        });
        if (w == 272) onServer(server, p -> about(p, "called again (want none left, a last cut on the golem)"));
        if (w == 400) onServer(server, p -> {
            about(p, "tier II, after (want a new adept, no hares)");
            Villager v = EntityType.VILLAGER.create(p.level());
            v.moveTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
            p.level().addFreshEntity(v);
            v.hurt(p.damageSources().playerAttack(p), 500);
            log("pinky_call: villager alive " + v.isAlive() + ", ren " + JinGang.virtue(p, "ren") + " (want false, 20)");
        });
        if (w == 402) grab(mc, shot + "_hud");
        if (w == 415) onServer(server, p -> p.server.setDifficulty(Difficulty.PEACEFUL, true));
    }

    static void click(Minecraft mc, int index, String what) {
        var s = mc.screen;
        if (s == null) {
            log("residence: no screen for " + what);
            return;
        }
        var bs = s.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.AbstractButton).map(c -> (net.minecraft.client.gui.components.AbstractButton) c).toList();
        if (index >= bs.size()) {
            log("residence: only " + bs.size() + " buttons for " + what);
            return;
        }
        log("residence: " + what + " -> '" + bs.get(index).getMessage().getString() + "'");
        bs.get(index).onPress();
    }

    // ------------------------------------------------------------------ helpers

    private static void look(ServerPlayer p, Vec3 from, Vec3 at) {
        Vec3 d = at.subtract(from);
        float yaw = (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
        p.teleportTo(p.serverLevel(), from.x, from.y - p.getEyeHeight(), from.z, yaw, pitch);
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
