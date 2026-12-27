package com.slop.projectminecraft.tour;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.ruins.LCorpRuinsPiece;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * ./gradlew runTourClient -DtourRuins=true: a normal world, the L Corp ruins placed beside spawn (the same way /place
 * does), then a camera walk through every room with screenshots (lit with night vision, plus one dark shot of the main
 * room as it really looks). Logs "TOUR ruins ...". Delete run-tour/saves/es_ruins first.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class LCorpTour {
    static final boolean ENABLED = Boolean.getBoolean("projectminecraft.tour") && Boolean.getBoolean("projectminecraft.tour.ruins");
    private static final String WORLD = "es_ruins";
    /** Shots: from, at (both in the ruin's own coordinates), name. y is from the sub-floor (floor surface = 1). */
    private static final double[][] SHOTS = {
            {14.5, 5.5, 26.5, 26, 3, 9},
            {24.5, 3.6, 25.5, 24.5, 3, 17},
            {22, 3.2, 13, 30, 4.5, 6},
            {38.5, 3.2, 31, 38.5, 2.5, 4},
            {36.6, 3.4, 20.5, 41, 3, 16},
            {42.6, 4.4, 17.5, 53, 3, 17},
            {36.6, 3.4, 9, 48, 2, 7},
            {42.6, 4, 27, 53, 2.5, 27},
            {11.5, 4.5, 21, 6, 3, 17},
            {24.5, 4.5, 29.4, 24.5, 2, 34},
    };
    private static final String[] NAMES = {"hall", "tank", "monitors", "corridor", "sealed_front", "sealed_inside", "broken_1", "broken_3", "lobby", "records"};

    private static boolean opened;
    private static int ticks = -1, quitting = -1;
    private static LCorpRuinsPiece piece;

    static void log(String s) {
        ProjectMinecraft.LOGGER.info("TOUR ruins " + s);
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED || opened || !(event.getScreen() instanceof TitleScreen)) return;
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.0D);
        mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
        Config.IMPACT_FRAMES.set(false);
        mc.options.pauseOnLostFocus = false;
        mc.options.hideGui = true;
        if (!mc.getWindow().isFullscreen()) mc.getWindow().toggleFullScreen();
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261114L, false, false),
                ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(), event.getScreen());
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
            ServerLevel level = p.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
            level.setDayTime(6000);
            place(level, p.blockPosition().offset(40, 0, 40));
            p.setGameMode(GameType.SPECTATOR);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
        if (piece == null || ticks < 40) return;
        int t = ticks - 40, at = 0;
        for (String[] st : STOPS) {
            int len = Integer.parseInt(st[1]);
            if (t < at + len) {
                if (st[0].equals("rooms")) rooms(mc, server, t - at);
                else if (st[0].equals("looks")) looks(mc, server, t - at);
                else if (st[0].equals("framework")) framework(mc, server, t - at);
                else if (st[0].equals("work")) work(mc, server, t - at);
                else if (st[0].equals("request")) request(mc, server, t - at);
                else if (st[0].equals("gear")) gear(mc, server, t - at);
                else if (st[0].equals("coat")) coat(mc, server, t - at);
                else if (st[0].equals("rifle")) rifle(mc, server, t - at);
                else if (st[0].equals("darkflame")) darkflame(mc, server, t - at);
                else if (st[0].equals("fight")) fight(mc, server, t - at);
                else if (st[0].equals("hands")) hands(mc, server, t - at);
                else if (st[0].equals("reform")) reform(mc, server, t - at);
                else if (st[0].equals("fluch_looks")) fluchLooks(mc, t - at);
                else if (st[0].equals("warzone")) warzone(mc, server, t - at);
                else if (st[0].equals("fell_fight")) fellFight(mc, server, t - at);
                else if (st[0].equals("fell_egg")) fellEgg(mc, server, t - at);
                else if (st[0].equals("extraction")) extraction(mc, server, t - at);
                else if (st[0].equals("commands")) commands(server, t - at);
                else if (st[0].equals("fell_gear")) fellGear(mc, server, t - at);
                else if (st[0].equals("fell_resonance")) fellResonance(mc, server, t - at);
                else if (st[0].equals("fell_aim")) fellAim(mc, server, t - at);
                else if (st[0].equals("dreaming_look")) dreamingLook(mc, server, t - at);
                else if (st[0].equals("dreaming_console")) dreamingConsole(mc, server, t - at);
                else if (st[0].equals("dreaming_unit")) dreamingUnit(mc, server, t - at);
                else if (st[0].equals("dreaming_breach")) dreamingBreach(mc, server, t - at);
                else if (st[0].equals("dreaming_gear")) dreamingGear(mc, server, t - at);
                else if (st[0].equals("dreaming_resonance")) dreamingResonance(mc, server, t - at);
                else if (st[0].equals("onesin_look")) oneSinLook(mc, server, t - at);
                else if (st[0].equals("scorched_look")) scorchedLook(mc, server, t - at);
                else if (st[0].equals("mountain_look")) mountainLook(mc, server, t - at);
                else if (st[0].equals("mountain_unit")) mountainUnit(mc, server, t - at);
                else if (st[0].equals("mountain_breach")) mountainBreach(mc, server, t - at);
                else if (st[0].equals("carve_breach")) carveBreach(mc, server, t - at);
                else if (st[0].equals("mountain_gear")) mountainGear(mc, server, t - at);
                else if (st[0].equals("mountain_resonance")) mountainResonance(mc, server, t - at);
                else if (st[0].equals("silt_look")) siltLook(mc, server, t - at);
                else if (st[0].equals("toad_look")) toadLook(mc, server, t - at);
                else if (st[0].equals("toad_cave")) toadCave(mc, server, t - at);
                else if (st[0].equals("toad_fight")) toadFightStop(mc, server, t - at);
                else if (st[0].equals("silt_island")) siltIsland(mc, server, t - at);
                else if (st[0].equals("silt_fight")) siltFightStop(mc, server, t - at);
                else if (st[0].equals("b_key")) bKey(mc, server, t - at);
                else if (st[0].equals("terminal_list")) terminalList(mc, server, t - at);
                else if (st[0].equals("ecstasy_dash")) ecstasyDash(mc, server, t - at);
                else if (st[0].equals("silt_gear")) siltGear(mc, server, t - at);
                else if (st[0].equals("toad_gear")) toadGear(mc, server, t - at);
                else if (st[0].equals("toad_reso")) toadReso(mc, server, t - at);
                else if (st[0].equals("silt_gear_use")) siltGearUse(mc, server, t - at);
                else if (st[0].equals("silt_resonance")) siltResonance(mc, server, t - at);
                else if (st[0].equals("oldfaith")) oldFaith(mc, server, t - at);
                else if (st[0].equals("clock")) clock(mc, server, t - at);
                else if (st[0].equals("tool_rooms")) toolRooms(mc, server, t - at);
                else if (st[0].equals("tool_copies")) toolCopies(mc, server, t - at);
                else if (st[0].equals("onesin_unit")) oneSinUnit(mc, server, t - at);
                else if (st[0].equals("scorched_breach")) scorchedBreach(mc, server, t - at);
                else if (st[0].equals("stasis_hold")) stasisHold(mc, server, t - at);
                else if (st[0].equals("scorched_unit")) scorchedUnit(mc, server, t - at);
                else if (st[0].equals("onesin_gear")) oneSinGear(mc, server, t - at);
                else if (st[0].equals("scorched_strike")) scorchedStrike(mc, server, t - at);
                else if (st[0].equals("scorched_gear")) scorchedGear(mc, server, t - at);
                else if (st[0].equals("strays")) strays(mc, server, t - at);
                else if (st[0].equals("terminal")) terminal(mc, server, t - at);
                else if (st[0].equals("upkeep")) upkeep(mc, server, t - at);
                else if (st[0].equals("mob_fight")) mobFight(mc, server, t - at);
                else if (st[0].equals("gifts")) gifts(mc, server, t - at);
                else if (st[0].equals("pc_audit")) pcAudit(mc, server, t - at);
                return;
            }
            at += len;
        }
        log("done");
        finish(mc);
    }

    static final java.util.List<String[]> STOPS = new java.util.ArrayList<>();

    static {
        STOPS.add(new String[]{"rooms", String.valueOf((SHOTS.length + 2) * 50)});
        STOPS.add(new String[]{"looks", "200"});
        STOPS.add(new String[]{"framework", "220"});
        STOPS.add(new String[]{"work", "300"});
        STOPS.add(new String[]{"request", "200"});
        STOPS.add(new String[]{"gear", "330"});
        STOPS.add(new String[]{"coat", "130"});
        STOPS.add(new String[]{"rifle", "175"});
        STOPS.add(new String[]{"darkflame", "440"});
        STOPS.add(new String[]{"hands", "80"});
        STOPS.add(new String[]{"fight", "1500"});
        STOPS.add(new String[]{"reform", "120"});
        STOPS.add(new String[]{"fluch_looks", "270"});
        STOPS.add(new String[]{"warzone", "355"});
        STOPS.add(new String[]{"fell_fight", "1300"});
        STOPS.add(new String[]{"fell_egg", "90"});
        STOPS.add(new String[]{"extraction", "470"});
        STOPS.add(new String[]{"commands", "20"});
        STOPS.add(new String[]{"fell_gear", "270"});
        STOPS.add(new String[]{"fell_resonance", "250"});
        STOPS.add(new String[]{"fell_aim", "135"});
        STOPS.add(new String[]{"dreaming_look", "1060"});
        STOPS.add(new String[]{"dreaming_console", "300"});
        STOPS.add(new String[]{"dreaming_unit", "260"});
        STOPS.add(new String[]{"dreaming_breach", "830"});
        STOPS.add(new String[]{"dreaming_gear", "260"});
        STOPS.add(new String[]{"dreaming_resonance", "420"});
        STOPS.add(new String[]{"onesin_look", "560"});
        STOPS.add(new String[]{"scorched_look", "560"});
        STOPS.add(new String[]{"mountain_look", "560"});
        STOPS.add(new String[]{"mountain_unit", "500"});
        STOPS.add(new String[]{"mountain_breach", "1160"});
        STOPS.add(new String[]{"carve_breach", "940"});
        STOPS.add(new String[]{"mountain_gear", "270"});
        STOPS.add(new String[]{"mountain_resonance", "390"});
        STOPS.add(new String[]{"silt_look", "560"});
        STOPS.add(new String[]{"toad_look", "960"});
        STOPS.add(new String[]{"toad_cave", "1400"});
        STOPS.add(new String[]{"toad_fight", "2400"});
        STOPS.add(new String[]{"silt_island", "1800"});
        STOPS.add(new String[]{"silt_fight", "2400"});
        STOPS.add(new String[]{"b_key", "200"});
        STOPS.add(new String[]{"terminal_list", "220"});
        STOPS.add(new String[]{"ecstasy_dash", "340"});
        STOPS.add(new String[]{"silt_gear", "330"});
        STOPS.add(new String[]{"toad_gear", "430"});
        STOPS.add(new String[]{"toad_reso", "260"});
        STOPS.add(new String[]{"silt_gear_use", "440"});
        STOPS.add(new String[]{"silt_resonance", "360"});
        STOPS.add(new String[]{"oldfaith", "1700"});
        STOPS.add(new String[]{"clock", "870"});
        STOPS.add(new String[]{"tool_rooms", "420"});
        STOPS.add(new String[]{"tool_copies", "160"});
        STOPS.add(new String[]{"onesin_unit", "760"});
        STOPS.add(new String[]{"scorched_breach", "3000"});
        STOPS.add(new String[]{"stasis_hold", "620"});
        STOPS.add(new String[]{"scorched_unit", "500"});
        STOPS.add(new String[]{"onesin_gear", "340"});
        STOPS.add(new String[]{"scorched_strike", "240"});
        STOPS.add(new String[]{"scorched_gear", "220"});
        STOPS.add(new String[]{"strays", "160"});
        STOPS.add(new String[]{"terminal", "680"});
        STOPS.add(new String[]{"upkeep", "900"});
        STOPS.add(new String[]{"mob_fight", "1400"});
        STOPS.add(new String[]{"gifts", "20"});
        STOPS.add(new String[]{"pc_audit", "2150"});   // 10 + 4 angles x 244 + 40 orbit + spare   // >= dreamingLength() (this block runs before DREAM_FRAMES is set)
        String only = System.getProperty("projectminecraft.tour.only", "");
        if (!only.isEmpty()) STOPS.removeIf(st -> java.util.Arrays.stream(only.split(",")).noneMatch(st[0]::equals));
    }

    private static com.slop.projectminecraft.abno.Freischutz freischutz;

    static BlockPos front, fallen;
    static com.slop.projectminecraft.abno.Fluchschutze fell;
    static int fellSeeAim = -1, fellClashed = -1, fellPendantAt = -1;
    static String fellMarkLog;
    static BlockPos eggStand;

    static BlockPos gearPad;
    static java.util.List<net.minecraft.world.entity.LivingEntity> gearTargets = new java.util.ArrayList<>();

    /**
     * His E.G.O on the player: the suit and the pendant (front, back), the bandolier; the rifle from first person (a shot,
     * the bolt, the HUD), the Fell Bullet's heart, the mark, the IFF warning at 7 with a pet in the sights; the neck slot in
     * the inventory; and his drops and a soldier's dog tag.
     */
    static void fellGear(Minecraft mc, MinecraftServer server, int w) {
        var shell = com.slop.projectminecraft.abno.FellItems.FELL_BULLET.get();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = false;
                level.setDayTime(6000);
                server.setDifficulty(Difficulty.NORMAL, true);
                BlockPos at = p.blockPosition().offset(0, 0, 60);
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
                gearPad = new BlockPos(at.getX(), y + 4, at.getZ());
                for (int dx = -6; dx <= 6; dx++) for (int dz = -4; dz <= 16; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), com.slop.projectminecraft.warzone.WarzoneBlocks.MUD.get().defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.HELMET.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.COAT.get()));
                // empty-handed first (the rifle's hold raises the arms over the face): the scarf and the coat plain to see
                var rifle = new net.minecraft.world.item.ItemStack(shell);
                com.slop.projectminecraft.abno.FellBulletRifle.setMemoryForTour(rifle, 6); // the fire behind him shows
                p.getInventory().setItem(5, rifle);
                // the gifts: the pendant, then the bandolier (refused: one gift from each abnormality), then his pipe
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.PENDANT.get()));
                boolean second = com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.BANDOLIER.get()));
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.DARKFLAME_PIPE.get()));
                log("fell gear gifts: " + com.slop.projectminecraft.abno.GiftSlots.worn(p).stream().map(x -> x.getItem().toString()).toList() + " bandolier as a second Fell gift accepted: " + second);
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 0);
            }
            // turned by teleport (the client owns its own rotation): facing the camera's way, then turned to show a side
            if (w == 1 || w == 41) p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 180, 8);
            if (w == 21) {
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, p.getInventory().getItem(5).copy());
                p.getInventory().setItem(5, net.minecraft.world.item.ItemStack.EMPTY);
            }
            if (w == 22) p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 125, 8);
            if (w == 40) {
                com.slop.projectminecraft.abno.GiftSlots.click(p, 0); // takes the pendant off into the cursor
                p.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.BANDOLIER.get()));
            }
            if (w == 88) com.slop.projectminecraft.abno.FellBulletRifle.setMemoryForTour(p.getMainHandItem(), 0);
            if (w == 150 && !gearTargets.get(3).isAlive()) {
                // a new wolf for the Fell Bullet's burst
                var wolf = net.minecraft.world.entity.EntityType.WOLF.create(level);
                wolf.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 7.5, 180, 0);
                wolf.tame(p);
                wolf.setNoAi(true);
                wolf.setHealth(4);
                level.addFreshEntity(wolf);
                gearTargets.set(3, wolf);
            }
            if (w == 90) {
                // targets down the range: three husks, and a pet of yours among them
                gearTargets.clear();
                for (int i = 0; i < 3; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    h.moveTo(gearPad.getX() + 0.5 + (i - 1) * 2.5, gearPad.getY(), gearPad.getZ() + 10.5, 180, 0);
                    h.setNoAi(true);
                    level.addFreshEntity(h);
                    gearTargets.add(h);
                }
                var wolf = net.minecraft.world.entity.EntityType.WOLF.create(level);
                wolf.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 7.5, 180, 0);
                wolf.tame(p);
                wolf.setNoAi(true);
                wolf.setHealth(4);
                level.addFreshEntity(wolf);
                gearTargets.add(wolf);
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 6);
            }
            var stack = p.getMainHandItem();
            if ((w == 100 || w == 118) && stack.getItem() instanceof com.slop.projectminecraft.abno.FellBulletRifle) {
                // the second shot goes through your wolf into the husk behind it: harder, and the wolf falls (the rain)
                // the first one at the husk's head (the top of its hitbox)
                var aim = w == 100 ? gearTargets.get(0).position().add(0, 1.8, 0) : gearTargets.get(1).position().add(0, 0.55, 0);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, aim);
                p.getCooldowns().removeCooldown(shell);
                stack.getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                com.slop.projectminecraft.abno.FellBulletRifle.fire(p, false);   // left-click while aimed
                p.stopUsingItem();
                log("fell gear shot: ammo " + com.slop.projectminecraft.abno.FellBulletRifle.ammo(stack) + " memory " + com.slop.projectminecraft.abno.FellBulletRifle.memory(stack)
                        + " husks " + gearTargets.stream().map(t -> String.format("%.1f", t.getHealth())).toList());
            }
            if (w == 140) {
                // three more: the magazine runs dry and reloads
                for (int i = 0; i < 3; i++) {
                    p.getCooldowns().removeCooldown(shell);
                    p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, gearTargets.get(2).position().add(0, 1.2, 0));
                    stack.getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                    com.slop.projectminecraft.abno.FellBulletRifle.fire(p, false);   // left-click while aimed
                    p.stopUsingItem();
                }
                log("fell gear 5 fired: ammo " + com.slop.projectminecraft.abno.FellBulletRifle.ammo(stack) + " reloading " + com.slop.projectminecraft.abno.FellBulletRifle.reloading(stack)
                        + " cooldown " + p.getCooldowns().isOnCooldown(shell) + " (bandolier refills once)");
            }
            if (w == 150) {
                // seven Torn Memory, the pet in the sights: the HUD warns
                com.slop.projectminecraft.abno.FellBulletRifle.setMemoryForTour(stack, 7);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, gearTargets.get(3).position().add(0, 0.4, 0));
                var t = com.slop.projectminecraft.abno.FellBulletRifle.underCrosshair(level, p);
                log("fell gear under the crosshair: " + (t == null ? "nothing" : t.getType().toShortString()) + " (yours: " + (t != null && com.slop.projectminecraft.abno.FellBulletRifle.ally(p, t)) + ")");
            }
            if (w == 169) log("fell gear after the rain: " + gearTargets.stream().map(t -> t.getType().toShortString() + "=" + String.format("%.1f", t.getHealth()) + (t.isAlive() ? "" : "(dead)")).toList());
            if (w == 170) {
                // fresh husks round the wolf: the loved one's burst will find them
                for (int i = 0; i < 3; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    h.moveTo(gearPad.getX() + 0.5 + (i - 1) * 3.5, gearPad.getY(), gearPad.getZ() + 10.5 - Math.abs(i - 1) * 2, 180, 0);
                    h.setNoAi(true);
                    level.addFreshEntity(h);
                    gearTargets.set(i, h);
                }
            }
            if (w == 175) {
                // the Fell Bullet, aimed at your own wolf: through a loved one it bursts
                com.slop.projectminecraft.abno.FellBulletRifle.setMemoryForTour(stack, 6);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, gearTargets.get(3).position().add(0, 0.4, 0));
                p.getCooldowns().removeCooldown(shell);
                stack.getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);   // right-click: up on the sights
                com.slop.projectminecraft.abno.FellBulletRifle.fire(p, true);   // sneak + left-click: the Fell Bullet
                p.stopUsingItem();
                log("fell gear Fell Bullet: memory " + com.slop.projectminecraft.abno.FellBulletRifle.memory(stack)
                        + " targets " + gearTargets.stream().map(t -> t.getType().toShortString() + "=" + String.format("%.1f", t.getHealth()) + (t.isAlive() ? "" : "(dead)")).toList());
            }
            if (w == 195) {
                // the Fell Bullet kills an enemy in a crowd: it bursts out of it
                java.util.List<net.minecraft.world.entity.LivingEntity> crowd = new java.util.ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    h.moveTo(gearPad.getX() + 0.5 + (i == 0 ? 0 : (i - 2) * 2.6), gearPad.getY(), gearPad.getZ() + (i == 0 ? 9.5 : 12.5), 180, 0);
                    h.setNoAi(true);
                    level.addFreshEntity(h);
                    crowd.add(h);
                }
                gearTargets.clear();
                gearTargets.addAll(crowd);
                com.slop.projectminecraft.abno.FellBulletRifle.setMemoryForTour(stack, 7);
                p.getCooldowns().removeCooldown(shell);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, crowd.get(0).position().add(0, 1.0, 0));
                stack.getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                com.slop.projectminecraft.abno.FellBulletRifle.fire(p, true);
                p.stopUsingItem();
                log("fell gear kill burst: " + crowd.stream().map(t -> String.format("%.1f", t.getHealth()) + (t.isAlive() ? "" : "(dead)")).toList());
            }
            if (w == 222) p.setGameMode(GameType.SURVIVAL);
            if (w == 240) {
                // his drops, and a soldier killed by you
                Vec3 c = Vec3.atCenterOf(gearPad.offset(4, 1, 4));
                com.slop.projectminecraft.abno.FellGear.drops(level, c, false, true);
                var s = com.slop.projectminecraft.registry.ModEntities.GCORP_SOLDIER.get().create(level);
                s.moveTo(c.x - 6, c.y, c.z, 0, 0);
                level.addFreshEntity(s);
                s.hurt(level.damageSources().playerAttack(p), 1000);
            }
            if (w == 260) {
                var items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(gearPad).inflate(14));
                log("fell gear drops: " + items.stream().map(i -> i.getItem().getCount() + "x" + i.getItem().getItem().toString()).toList());
                items.forEach(net.minecraft.world.entity.Entity::discard);
            }
        });
        if (w >= 2 && w <= 50) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            if (w == 10) log("fell gear camera " + mc.options.getCameraType() + " player at " + mc.player.position() + " yaw " + mc.player.getYRot() + " entity " + mc.getCameraEntity());
        }
        if (w == 20) grab(mc, "tour_fell_gear_front");
        if (w == 36) grab(mc, "tour_fell_gear_side");
        if (w == 50) grab(mc, "tour_fell_gear_bandolier");
        if (w == 52) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 70) grab(mc, "tour_fell_gear_back");
        if (w == 92) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
        if (w == 101) grab(mc, "tour_fell_gear_fire");
        if (w == 106) grab(mc, "tour_fell_gear_bolt");
        if (w == 119) grab(mc, "tour_fell_gear_through_ally");
        if (w == 128) grab(mc, "tour_fell_gear_rain_circle");
        if (w == 142) grab(mc, "tour_fell_gear_rain");
        if (w == 143) grab(mc, "tour_fell_gear_reload");
        if (w == 160) grab(mc, "tour_fell_gear_iff");
        if (w >= 176 && w <= 200 && w % 2 == 0) grab(mc, String.format("tour_fell_gear_heart_%03d", (w - 176) / 2));
        if (w == 197) grab(mc, "tour_fell_gear_kill_burst");
        if (w == 215) grab(mc, "tour_fell_gear_after_burst");
        if (w == 225) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (w == 235) grab(mc, "tour_fell_gear_inventory");
        if (w == 238) mc.setScreen(null);
        if (w == 268) mc.options.hideGui = true;
    }

    /**
     * Ecstasy on the player: the suit and the gift bubble (front, side, back), the weapon held (third person front and side, first
     * person), shots into a husk (hits, damage, Candy), the display figure up close, the inventory icons, the recipes.
     */
    static void dreamingGear(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            double px = gearPad == null ? 0 : gearPad.getX() + 0.5, py = gearPad == null ? 0 : gearPad.getY(), pz = gearPad == null ? 0 : gearPad.getZ() + 0.5;
            if (w == 0) {
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = false;
                level.setDayTime(6000);
                server.setDifficulty(Difficulty.NORMAL, true);
                BlockPos at = p.blockPosition().offset(0, 0, 60);
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
                gearPad = new BlockPos(at.getX(), y + 4, at.getZ());
                for (int dx = -6; dx <= 6; dx++) for (int dz = -4; dz <= 16; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.TROUSERS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                boolean g = com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.GIFT.get()));
                log("dreaming gear gift worn: " + g);
                int k = 1;
                for (var it : com.slop.projectminecraft.abno.dreaming.DreamingItems.GEAR) p.getInventory().setItem(k++, new net.minecraft.world.item.ItemStack(it.get()));
                p.getInventory().setItem(k, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.DISPLAY.get()));
                p.getInventory().selected = 0;
                level.setBlock(gearPad.offset(3, 0, 3), com.slop.projectminecraft.abno.dreaming.DreamingBlocks.DISPLAY.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                var rs = com.slop.projectminecraft.abno.ExtractionRecipes.all().stream().filter(r -> r.abno().equals("dreaming")).toList();
                log("dreaming gear recipes: " + rs.stream().map(r -> r.result().getItem() + "@obs" + r.observation() + "/" + r.pe() + "PE").toList());
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 0);
            }
            if (w == 1) {
                p.teleportTo(level, px, py, pz, 180, 0);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(px, py, pz - 3);
                level.addFreshEntity(cam);
                gearCam = cam;
            }
            // the camera stand at an angle a (degrees round the player, 0 = in front), 2.6 blocks out, looking at the chest
            int[][] angles = {{4, 0}, {22, 90}, {38, -90}, {54, 180}, {74, 30}, {90, 60}, {106, -90}};
            for (int[] an : angles) if (w == an[0] && gearCam != null) {
                double a = Math.toRadians(an[1]), d = 2.6;
                double cx = px - Math.sin(a) * d, cz = pz - Math.cos(a) * d;   // the player faces -z (yaw 180)
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                gearCam.moveTo(cx, py - 0.7, cz, yaw, 0);
                gearCam.setYHeadRot(yaw);
            }
            if (w == 72) {
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.WEAPON.get()));
                p.teleportTo(level, px, py, pz, 180, 0);
            }
            if (w == 126) {
                var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                h.moveTo(px, py, pz + 6, 180, 0);
                h.setNoAi(true);
                level.addFreshEntity(h);
                gearTarget = h;
                p.teleportTo(level, px, py, pz, 0, 6);
                com.slop.projectminecraft.abno.dreaming.EcstasyShots.hits = 0;
            }
            if (w == 140 || w == 160 || w == 180) com.slop.projectminecraft.abno.dreaming.EcstasyShots.fire(p);
            if (w == 200 && gearTarget instanceof net.minecraft.world.entity.LivingEntity h) {
                log("dreaming gear shots: hits " + com.slop.projectminecraft.abno.dreaming.EcstasyShots.hits + " last " + com.slop.projectminecraft.abno.dreaming.EcstasyShots.lastDamage
                        + " husk hp " + h.getHealth() + "/" + h.getMaxHealth() + " candy " + h.getEffect(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.CANDY));
                h.discard();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                p.teleportTo(level, px + 3, py, pz + 0.8, 0, 27);
            }
            if (w == 215) p.teleportTo(level, px + 1.4, py, pz + 1.4, -45, 27);
        });
        if (w == 2) {
            mc.player.getInventory().selected = 0;
            mc.options.fov().set(50);
        }
        if (w == 124) mc.options.fov().set(70);
        if (w >= 6 && w <= 122) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        if (w == 123) mc.setCameraEntity(mc.player);
        if (w == 20) grab(mc, "tour_dream_gear_front");
        if (w == 38) grab(mc, "tour_dream_gear_side");
        if (w == 54) grab(mc, "tour_dream_gear_side2");
        if (w == 70) grab(mc, "tour_dream_gear_back");
        if (w == 88) grab(mc, "tour_dream_gear_weapon_front");
        if (w == 104) grab(mc, "tour_dream_gear_weapon_side");
        if (w == 120) grab(mc, "tour_dream_gear_weapon_side2");
        if (w == 124) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
        if (w == 136) grab(mc, "tour_dream_gear_weapon_fp");
        // the kick (the client's own cooldown drives it; the server fires the bubbles)
        if (w == 112 || w == 140 || w == 160) com.slop.projectminecraft.abno.dreaming.EcstasyWeapon.lastShotClient = mc.level.getGameTime();
        if (w == 113) grab(mc, "tour_dream_gear_kick_side");
        if (w == 139 || w == 141 || w == 142 || w == 145 || w == 147) grab(mc, "tour_dream_gear_kick_" + (w - 140));
        if (w == 146 || w == 163) grab(mc, "tour_dream_gear_shot_" + w);
        if (w == 212) grab(mc, "tour_dream_gear_display");
        if (w == 228) grab(mc, "tour_dream_gear_display2");
        if (w == 232) {
            mc.options.hideGui = false;
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        }
        if (w == 242) grab(mc, "tour_dream_gear_inventory");
        if (w == 246) mc.setScreen(null);
        if (w == 258) mc.options.hideGui = true;
    }

    static net.minecraft.world.entity.Entity gearTarget, gearCam;
    static final java.util.List<net.minecraft.world.entity.LivingEntity> resTargets = new java.util.ArrayList<>();

    /**
     * Ecstasy's passives and resonance: the magazine (6 breaths, then a reload), Grape Day and Rainbow Sea on the bubbles, a
     * blessed bubble (forced on here), Seeing the Ocean from a heavy blow (half damage, then the crash), and the dash.
     */
    static void dreamingResonance(Minecraft mc, MinecraftServer server, int w) {
        var W = com.slop.projectminecraft.abno.dreaming.DreamingItems.WEAPON.get();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().flying = false;
                level.setDayTime(6000);
                server.setDifficulty(Difficulty.NORMAL, true);
                gearPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ());   // up in open sky
                for (int dx = -8; dx <= 8; dx++) for (int dz = -4; dz <= 20; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.TROUSERS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.GIFT.get()));
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(W));
                p.getInventory().selected = 0;
                p.setHealth(p.getMaxHealth());
                p.getFoodData().setFoodLevel(20);
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 4);
                resTargets.forEach(net.minecraft.world.entity.Entity::discard);
                resTargets.clear();
                for (int i = 0; i < 3; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    h.moveTo(gearPad.getX() + 0.5 + (i - 1) * 1.6, gearPad.getY(), gearPad.getZ() + 7.5, 180, 0);
                    h.setNoAi(true);
                    h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                    h.setHealth(200);
                    level.addFreshEntity(h);
                    resTargets.add(h);
                }
                log("resonance: resonating " + com.slop.projectminecraft.abno.dreaming.DreamingGear.resonating(p) + " suit " + com.slop.projectminecraft.abno.dreaming.DreamingGear.suit(p));
            }
            // the magazine: a use every 8 ticks (the gap is 7); after 6 it's empty and reloads (50 ticks)
            if (w >= 30 && w <= 150 && (w - 30) % 8 == 0) {
                p.setYRot(0);
                var stack = p.getMainHandItem();
                var r = stack.getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                log("resonance: use at " + w + " -> " + r.getResult() + " ammo " + com.slop.projectminecraft.abno.dreaming.EcstasyWeapon.ammo(stack)
                        + " cooling " + p.getCooldowns().isOnCooldown(W));
            }
            if (w == 158) {
                int pools = 0;
                for (BlockPos q : BlockPos.betweenClosed(gearPad.offset(-6, -1, 0), gearPad.offset(6, 2, 14)))
                    if (level.getBlockState(q).is(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.RAINBOW_SEA.get())) pools++;
                log("resonance: rainbow sea cells " + pools);
                for (var h : resTargets)
                    log("resonance: husk hp " + h.getHealth() + " candy " + h.getEffect(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.CANDY) + " drugged " + h.getEffect(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.DRUGGED));
            }
            // a blessed volley (the 5% forced to 100%)
            if (w == 162) {
                com.slop.projectminecraft.abno.dreaming.EcstasyShots.BLESS_CHANCE = 1f;
                com.slop.projectminecraft.abno.dreaming.EcstasyShots.fire(p);
            }
            if (w == 176) {
                com.slop.projectminecraft.abno.dreaming.EcstasyShots.BLESS_CHANCE = 0.05f;
                log("resonance: blessed -> husk effects " + resTargets.get(1).getActiveEffects().stream().map(e -> e.getEffect().getRegisteredName()).toList()
                        + " mine " + p.getActiveEffects().stream().map(e -> e.getEffect().getRegisteredName()).toList());
            }
            // Seeing the Ocean: a blow that would leave 4 of 20 health
            if (w == 180) {
                p.removeAllEffects();
                p.setAbsorptionAmount(0);
                p.setHealth(p.getMaxHealth());
                float before = p.getHealth();
                p.invulnerableTime = 0;
                p.hurt(level.damageSources().generic(), 16f);
                log("resonance: ocean hit 16 (health " + before + ", absorption " + p.getAbsorptionAmount() + ") -> took " + (before - p.getHealth()) + " ocean " + p.hasEffect(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.OCEAN));
            }
            if (w == 200) {
                float before = p.getHealth();
                p.invulnerableTime = 0;
                p.hurt(level.damageSources().generic(), 4f);
                log("resonance: during ocean hit 4 -> took " + (before - p.getHealth()));
            }
            if (w == 290) log("resonance: after ocean: ocean " + p.hasEffect(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.OCEAN) + " slowed " + p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN));
            // the dash: at the husks
            if (w == 300) {
                p.setHealth(p.getMaxHealth());
                p.removeAllEffects();
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 3.5, 0, 0);
                // fresh husks in the dash's path (the old ones may have died to the bubbles)
                resTargets.forEach(net.minecraft.world.entity.Entity::discard);
                resTargets.clear();
                for (int i = 0; i < 2; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    h.moveTo(gearPad.getX() + 0.5 + (i == 0 ? -0.4 : 0.4), gearPad.getY(), gearPad.getZ() + 5.5 + i * 1.5, 180, 0);
                    h.setNoAi(true);
                    level.addFreshEntity(h);
                    resTargets.add(h);
                }
            }
            if (w == 310) {
                resPos = p.position();
                com.slop.projectminecraft.abno.dreaming.DreamingGear.dash(p);
            }
            if (w == 312) com.slop.projectminecraft.abno.dreaming.DreamingGear.dash(p);   // on cooldown: refused
            if (w == 325) {
                log("resonance: dash moved " + String.format("%.2f", p.position().distanceTo(resPos)) + " husks hp " + resTargets.stream().map(h -> h.getHealth()).toList()
                        + " puddles " + BlockPos.betweenClosedStream(gearPad.offset(-6, -1, 0), gearPad.offset(6, 2, 18))
                        .filter(q -> level.getBlockState(q).is(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.RAINBOW_SEA.get())).count()
                        + " husks at " + resTargets.stream().map(h -> h.position().toString()).toList());
            }
            if (w == 415) {
                resTargets.forEach(net.minecraft.world.entity.Entity::discard);
                resTargets.clear();
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w == 2) {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.player.getInventory().selected = 0;
        }
        if (w == 1) soundLogger();
        if (w == 34 || w == 79) grab(mc, "tour_dream_res_shot_" + w);
        if (w == 80) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 100) grab(mc, "tour_dream_res_reload");
        if (w == 156) grab(mc, "tour_dream_res_sea");
        if (w == 164 || w == 168) grab(mc, "tour_dream_res_bless_" + w);
        if (w == 186) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 190) grab(mc, "tour_dream_res_ocean");
        if (w == 288) grab(mc, "tour_dream_res_crash");
        if (w == 305) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 312 || w == 314) grab(mc, "tour_dream_res_dash_" + w);
        if (w == 330) grab(mc, "tour_dream_res_puddle");
        if (w == 410) mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    /**
     * Fourth Match Flame on the player: the suit and the match in the mouth (four sides, the gift up close), her display figure,
     * the cannon in first person and on the shoulder, a shot at three husks 12 blocks off (logged), the reload refusing a second;
     * the suit's factors (Red, White, Black, Pale, fire), the gift's two hearts, and her gift roll.
     */
    static void scorchedGear(Minecraft mc, MinecraftServer server, int w) {
        double[][] cams = {{12, 0, 2.6, 0}, {22, 90, 2.6, 0}, {36, -90, 2.6, 0}, {50, 180, 2.6, 0}, {64, 20, 1.1, 0.55}};
        String[] names = {"front", "side", "side2", "back", "gift"};
        var SI = com.slop.projectminecraft.abno.scorched.ScorchedItems.class;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.CREATIVE);
                gearPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 60);
                for (int dx = -8; dx <= 8; dx++) for (int dz = -6; dz <= 16; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.scorched.ScorchedItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.scorched.ScorchedItems.TROUSERS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                boolean g = com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.scorched.ScorchedItems.GIFT.get()));
                int k = 0;
                for (var it : com.slop.projectminecraft.abno.scorched.ScorchedItems.GEAR) if (k < 8) p.getInventory().setItem(k++, new net.minecraft.world.item.ItemStack(it.get()));
                p.getInventory().setItem(8, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.scorched.ScorchedItems.DISPLAY.get()));
                p.getInventory().selected = 7;   // empty-handed for the suit and the gift
                level.setBlock(gearPad.offset(3, 0, 2), com.slop.projectminecraft.abno.scorched.ScorchedItems.DISPLAY.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 180, 0);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() - 2);
                level.addFreshEntity(cam);
                gearCam = cam;
                var rs = com.slop.projectminecraft.abno.ExtractionRecipes.all().stream().filter(r -> r.abno().equals("scorched")).toList();
                log("scorched gear: gift worn " + g + " wearsGift " + com.slop.projectminecraft.abno.scorched.ScorchedItems.wearsGift(p)
                        + " recipes " + rs.stream().map(r -> r.result().getItem() + "@obs" + r.observation() + "/" + r.pe()).toList());
            }
            double px = gearPad.getX() + 0.5, py = gearPad.getY(), pz = gearPad.getZ() + 0.5;
            for (double[] c : cams) if (w == (int) c[0] - 4 && gearCam != null) {
                double a = Math.toRadians(c[1]), d = c[2];
                double cx = px - Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                gearCam.moveTo(cx, py - 0.25 + c[3], cz, yaw, c[3] > 0 ? 10 : 4);
                gearCam.setYHeadRot(yaw);
            }
            if (w == 74 && gearCam != null) gearCam.moveTo(px + 3, py - 0.75, pz + 0.9, 0, 26);   // the display, from in front
            if (w == 40) log("scorched gear: max health with the gift " + p.getMaxHealth());
            // the cannon: three husks 12 blocks ahead, one shot, then the reload refuses a second
            if (w == 94) p.getInventory().selected = 0;
            if (w == 96) {
                p.teleportTo(level, px, py, pz, 0, 0);
                gearHusks.forEach(net.minecraft.world.entity.Entity::discard);
                gearHusks.clear();
                for (int i = 0; i < 3; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    h.moveTo(px + (i - 1) * 1.4, py, pz + 12, 180, 0);
                    h.setNoAi(true);
                    h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(80);
                    h.setHealth(80);
                    level.addFreshEntity(h);
                    gearHusks.add(h);
                }
            }
            if (w == 140 || w == 150) {
                p.setYRot(0);
                p.setXRot(4);
                p.setYHeadRot(0);
                boolean ok = p.getMainHandItem().getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND).getResult().consumesAction();
                log("scorched gear: fired " + ok + " (hit " + com.slop.projectminecraft.abno.scorched.ScorchedGear.lastHit + ") husks " + gearHusks.stream().map(h -> h.getHealth()).toList()
                        + " on fire " + gearHusks.stream().map(h -> h.isOnFire()).toList());
            }
            if (w == 160) log("scorched gear: after the shot husks " + gearHusks.stream().map(h -> h.getHealth()).toList());
            // the suit's factors (per damage kind), then the gift's hearts and its roll
            if (w == 176) {
                p.setGameMode(GameType.SURVIVAL);
                var ds = level.damageSources();
                var husk = gearHusks.isEmpty() ? null : gearHusks.get(0);
                Object[][] kinds = {{"red", husk != null ? ds.mobAttack(husk) : ds.generic()}, {"white", ds.magic()}, {"black", ds.wither()}, {"pale", ds.sonicBoom(p)}, {"fire", ds.onFire()}};
                StringBuilder sb = new StringBuilder("scorched gear: suit factors");
                for (Object[] kd : kinds) {
                    p.setHealth(p.getMaxHealth());
                    p.invulnerableTime = 0;
                    com.slop.projectminecraft.abno.scorched.ScorchedGear.lastK = -1;
                    p.hurt((net.minecraft.world.damagesource.DamageSource) kd[1], 2f);
                    sb.append(" ").append(kd[0]).append(" x").append(com.slop.projectminecraft.abno.scorched.ScorchedGear.lastK);
                }
                log(sb.toString());
                p.setHealth(p.getMaxHealth());
                p.setGameMode(GameType.CREATIVE);
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
            }
            if (w == 200) {
                log("scorched gear: max health without the gift " + p.getMaxHealth());
                com.slop.projectminecraft.abno.scorched.ScorchedProfile.GIFT_CHANCE = 1f;
                int before = p.getInventory().countItem(com.slop.projectminecraft.abno.scorched.ScorchedItems.GIFT.get());
                com.slop.projectminecraft.abno.scorched.ScorchedProfile.INSTANCE.giftRoll(null, level, p, 2, 2);
                int after = p.getInventory().countItem(com.slop.projectminecraft.abno.scorched.ScorchedItems.GIFT.get());
                com.slop.projectminecraft.abno.scorched.ScorchedProfile.GIFT_CHANCE = 0.10f;
                log("scorched gear: gift roll (forced) gifts " + before + " -> " + after);
            }
            if (w == 210) {
                gearHusks.forEach(net.minecraft.world.entity.Entity::discard);
                gearHusks.clear();
                if (gearCam != null) gearCam.discard();
            }
        });
        if (w >= 4 && w <= 92) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        if (w == 2) mc.player.getInventory().selected = 7;
        com.slop.projectminecraft.client.abno.FourthMatchSuitModel.jacket = w > 16;   // step 1, the suit alone, then the jacket on it
        if (w == 15) grab(mc, "tour_scorched_gear_suit_only");
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_scorched_gear_" + names[i]);
        if (w == 86) grab(mc, "tour_scorched_gear_display");
        if (w == 93) {
            mc.setCameraEntity(mc.player);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            mc.player.getInventory().selected = 0;
        }
        if (w == 104) grab(mc, "tour_scorched_gear_fp");
        if (w == 108) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 118) grab(mc, "tour_scorched_gear_shoulder");
        if (w == 122) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (w == 130) grab(mc, "tour_scorched_gear_shoulder_front");
        if (w == 134) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 140 && mc.level != null) com.slop.projectminecraft.abno.scorched.FourthMatchCannon.lastShotClient = mc.level.getGameTime();
        if (w == 141 || w == 143 || w == 147) grab(mc, "tour_scorched_gear_shot_" + w);
        if (w == 214) mc.options.hideGui = false;
    }

    /**
     * Smile on the player: the suit and the melted face over the eye (four sides, the gift up close), the display figure, the hammer
     * in first person and in the hand (a swing: its mouth opens), a plain blow and a slam at husks (logged), a kill and its stack;
     * the suit's factors (Red, White, Black, Pale), the coat eating remains underfoot, the gift's hearts, the gift roll, the drops.
     */
    static void mountainGear(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        double[][] cams = {{16, 0, 2.6, 0}, {22, 90, 2.6, 0}, {36, -90, 2.6, 0}, {50, 180, 2.6, 0}, {64, 20, 1.1, 0.55}};
        String[] names = {"front", "side", "side2", "back", "gift"};
        var MI = com.slop.projectminecraft.abno.mountain.MountainItems.class;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.CREATIVE);
                gearPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 60);
                for (int dx = -8; dx <= 8; dx++) for (int dz = -6; dz <= 16; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.mountain.MountainItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.mountain.MountainItems.TROUSERS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                boolean g = com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.mountain.MountainItems.GIFT.get()));
                int k = 0;
                for (var it : com.slop.projectminecraft.abno.mountain.MountainItems.GEAR) if (k < 7) p.getInventory().setItem(k++, new net.minecraft.world.item.ItemStack(it.get()));
                p.getInventory().setItem(8, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.mountain.MountainItems.DISPLAY.get()));
                p.getInventory().selected = 7;
                level.setBlock(gearPad.offset(3, 0, 2), com.slop.projectminecraft.abno.mountain.MountainItems.DISPLAY.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 180, 0);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() - 2);
                level.addFreshEntity(cam);
                gearCam = cam;
                var rs = com.slop.projectminecraft.abno.ExtractionRecipes.all().stream().filter(r -> r.abno().equals("mountain")).toList();
                log("mountain gear: gift worn " + g + " wearsGift " + com.slop.projectminecraft.abno.mountain.MountainItems.wearsGift(p)
                        + " recipes " + rs.stream().map(r -> r.result().getItem() + "@obs" + r.observation() + "/" + r.pe()).toList());
            }
            double px = gearPad.getX() + 0.5, py = gearPad.getY(), pz = gearPad.getZ() + 0.5;
            for (double[] c : cams) if (w == (int) c[0] - 4 && gearCam != null) {
                double a = Math.toRadians(c[1]), d = c[2];
                double cx = px - Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                gearCam.moveTo(cx, py - 0.25 + c[3], cz, yaw, c[3] > 0 ? 10 : 4);
                gearCam.setYHeadRot(yaw);
            }
            if (w == 74 && gearCam != null) gearCam.moveTo(px + 3, py - 0.75, pz + 0.9, 0, 26);
            if (w == 40) log("mountain gear: max health with the gift " + p.getMaxHealth());
            if (w == 94) p.getInventory().selected = 0;
            if (w == 96) p.teleportTo(level, px, py, pz, 0, 0);
            if (w == 124 || w == 136) p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            // blows at husks: a plain one, a slam, then a kill
            if (w == 150) {
                gearHusks.forEach(net.minecraft.world.entity.Entity::discard);
                gearHusks.clear();
                for (int i = 0; i < 3; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    h.moveTo(px + (i - 1) * 1.6, py, pz + 2.6, 180, 0);
                    h.setNoAi(true);
                    h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(80);
                    h.setHealth(80);
                    level.addFreshEntity(h);
                    gearHusks.add(h);
                }
                p.setGameMode(GameType.SURVIVAL);
            }
            if ((w == 160 || w == 180 || w == 200) && gearHusks.size() == 3) {
                var h = gearHusks.get(1);
                com.slop.projectminecraft.abno.mountain.SmileWeapon.tourSpecial = w == 180 ? 1 : 0;
                if (w == 200) h.setHealth(3);
                p.attack(h);
                com.slop.projectminecraft.abno.mountain.SmileWeapon.tourSpecial = -1;
                log("mountain gear: blow at " + w + " (" + com.slop.projectminecraft.abno.mountain.SmileWeapon.lastHit + ") husks " + gearHusks.stream().map(x -> x.getHealth()).toList()
                        + " slowed " + gearHusks.stream().map(x -> x.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)).toList());
            }
            if (w == 206) log("mountain gear: kills today " + com.slop.projectminecraft.abno.mountain.MountainGear.kills(p) + " max health " + p.getMaxHealth()
                    + " attack " + p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
            // the suit's factors, then the coat eating remains underfoot
            if (w == 210) {
                var ds = level.damageSources();
                var husk = gearHusks.isEmpty() ? null : gearHusks.get(0);
                Object[][] kinds = {{"red", husk != null ? ds.mobAttack(husk) : ds.generic()}, {"white", ds.magic()}, {"black", ds.wither()}, {"pale", ds.sonicBoom(p)}};
                StringBuilder sb = new StringBuilder("mountain gear: suit factors");
                for (Object[] kd : kinds) {
                    p.setHealth(p.getMaxHealth());
                    p.invulnerableTime = 0;
                    com.slop.projectminecraft.abno.mountain.MountainGear.lastK = -1;
                    p.hurt((net.minecraft.world.damagesource.DamageSource) kd[1], 2f);
                    sb.append(" ").append(kd[0]).append(" x").append(com.slop.projectminecraft.abno.mountain.MountainGear.lastK);
                }
                log(sb.toString());
                p.setHealth(10);
                var r = com.slop.projectminecraft.registry.ModEntities.REMAINS.get().create(level);
                r.moveTo(p.getX(), p.getY(), p.getZ(), 0, 0);
                level.addFreshEntity(r);
            }
            if (w == 216 || w == 236) log("mountain gear: remains by the player " + level.getEntitiesOfClass(com.slop.projectminecraft.abno.mountain.Remains.class, p.getBoundingBox().inflate(2)).size()
                    + " at " + p.position() + " coat " + p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem());
            if (w == 236) log("mountain gear: after walking on remains health " + p.getHealth() + "/" + p.getMaxHealth() + " eaten " + com.slop.projectminecraft.abno.mountain.MountainGear.eaten);
            if (w == 238) {
                p.setHealth(p.getMaxHealth());
                p.setGameMode(GameType.CREATIVE);
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
            }
            if (w == 246) {
                log("mountain gear: max health without the gift " + p.getMaxHealth());
                com.slop.projectminecraft.abno.mountain.MountainProfile.GIFT_CHANCE = 1f;
                int before = p.getInventory().countItem(com.slop.projectminecraft.abno.mountain.MountainItems.GIFT.get());
                com.slop.projectminecraft.abno.mountain.MountainProfile.INSTANCE.giftRoll(null, level, p, 2, 3);
                int after = p.getInventory().countItem(com.slop.projectminecraft.abno.mountain.MountainItems.GIFT.get());
                com.slop.projectminecraft.abno.mountain.MountainProfile.GIFT_CHANCE = 0.05f;
                log("mountain gear: gift roll (forced) gifts " + before + " -> " + after);
                com.slop.projectminecraft.abno.mountain.MountainProfile.suppressDrops(level, new Vec3(px, py, pz + 4));
            }
            if (w == 256) log("mountain gear: suppression drops " + level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(px - 4, py - 1, pz, px + 4, py + 4, pz + 8))
                    .stream().map(e -> e.getItem().getCount() + "x " + e.getItem().getItem()).toList());
            if (w == 260) {
                gearHusks.forEach(net.minecraft.world.entity.Entity::discard);
                gearHusks.clear();
                if (gearCam != null) gearCam.discard();
            }
        });
        if (w >= 4 && w <= 92) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        if (w == 2) mc.player.getInventory().selected = 7;
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_mountain_gear_" + names[i]);
        if (w == 86) grab(mc, "tour_mountain_gear_display");
        if (w == 93) {
            mc.setCameraEntity(mc.player);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            mc.player.getInventory().selected = 0;
        }
        if (w == 104) grab(mc, "tour_mountain_gear_fp");
        if (w == 108) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 118) grab(mc, "tour_mountain_gear_hand");
        if (w == 122) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (w >= 124 && w <= 131) grab(mc, "tour_mountain_gear_swing_" + w);
        if (w == 134) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w >= 136 && w <= 141) grab(mc, "tour_mountain_gear_fpswing_" + w);
        if (w == 181 || w == 184) grab(mc, "tour_mountain_gear_slam_" + w);
        if (w == 262) mc.options.hideGui = false;
    }

    static void smileHusks(ServerLevel level, double px, double py, double pz, int n, double dist, float hp) {
        gearHusks.forEach(net.minecraft.world.entity.Entity::discard);
        gearHusks.clear();
        for (int i = 0; i < n; i++) {
            var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
            double a = Math.toRadians((i - (n - 1) / 2.0) * (n > 1 ? 70.0 / (n - 1) : 0));
            h.moveTo(px + Math.sin(a) * dist, py, pz + Math.cos(a) * dist, 180, 0);
            h.setNoAi(true);
            h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(80);
            h.setHealth(hp);
            level.addFreshEntity(h);
            gearHusks.add(h);
        }
    }

    /**
     * Smile's resonance: three remains under the coat (stage 1), three husks devoured (stage 2), the Horrid Screech at a ring of
     * husks, three more remains (stage 3), Putrid Vomit at a fan of husks and its pools, then lethal blows taking a stage each;
     * the coat's faces at every stage, from the front.
     */
    static void mountainResonance(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        var SR = com.slop.projectminecraft.abno.mountain.SmileResonance.class;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                com.slop.projectminecraft.abno.mountain.MountainBreach.LOG = true;
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                gearPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 60);
                for (int dx = -12; dx <= 12; dx++) for (int dz = -8; dz <= 16; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.mountain.MountainItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.mountain.MountainItems.TROUSERS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.mountain.MountainItems.GIFT.get()));
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.mountain.MountainItems.WEAPON.get()));
                p.getInventory().selected = 0;
                p.getPersistentData().remove("SmileCorpses");
                p.getPersistentData().remove("SmileScreechAt");
                p.setGameMode(GameType.SURVIVAL);
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 0);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 3.5, 180, 8);
                level.addFreshEntity(cam);
                gearCam = cam;
                log("smile resonance: resonating " + com.slop.projectminecraft.abno.mountain.SmileResonance.resonating(p) + " stage " + com.slop.projectminecraft.abno.mountain.SmileResonance.stage(p));
            }
            double px = gearPad.getX() + 0.5, py = gearPad.getY(), pz = gearPad.getZ() + 0.5;
            // the camera: in front for the coat's faces, off to the side and up for the screech and the vomit
            if (gearCam != null && (w == 2 || w == 138 || w == 196 || w == 238 || w == 336)) {
                boolean coat = w == 2 || w == 196;
                double cx = coat ? px : px + 7.5, cy = coat ? py - 0.35 : py + 2.2, cz = coat ? pz + 3.2 : pz + 2.5;
                double tx = px, ty = py + 1.1, tz = coat ? pz : pz + 3.0;
                float yaw = (float) Math.toDegrees(Math.atan2(-(tx - cx), tz - cz));
                float pitch = (float) -Math.toDegrees(Math.atan2(ty - (cy + 1.7), Math.hypot(tx - cx, tz - cz)));
                gearCam.moveTo(cx, cy, cz, yaw, pitch);
                gearCam.setYHeadRot(yaw);
            }
            if (w >= 2 && w < 400 && w % 10 == 0) {
                p.teleportTo(level, px, py, pz, 0, 0);
                p.setYHeadRot(0);
            }
            // remains under the coat: stage 1
            if (w == 30 || w == 40 || w == 50) {
                var r = com.slop.projectminecraft.registry.ModEntities.REMAINS.get().create(level);
                r.moveTo(p.getX(), p.getY(), p.getZ(), 0, 0);
                level.addFreshEntity(r);
            }
            if (w == 64) log("smile resonance: after 3 remains stage " + com.slop.projectminecraft.abno.mountain.SmileResonance.stage(p) + " max health " + p.getMaxHealth()
                    + " attack " + p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) + " speed " + String.format("%.3f", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)));
            // three husks, devoured: stage 2
            if (w == 70) smileHusks(level, px, py, pz, 3, 2.4, 18);
            if ((w == 80 || w == 100 || w == 120) && gearHusks.size() == 3) {
                var h = gearHusks.get((w - 80) / 20);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, h.getEyePosition());
                p.attack(h);
                log("smile resonance: blow (" + com.slop.projectminecraft.abno.mountain.SmileResonance.last + ") husk alive " + h.isAlive());
            }
            if (w == 134) log("smile resonance: after 3 devoured stage " + com.slop.projectminecraft.abno.mountain.SmileResonance.stage(p) + " max health " + p.getMaxHealth());
            // the screech at a ring of husks
            if (w == 140) smileHusks(level, px, py, pz, 5, 7, 80);
            if (w == 160) {
                com.slop.projectminecraft.abno.mountain.SmileResonance.screech(p);
                log("smile resonance: " + com.slop.projectminecraft.abno.mountain.SmileResonance.last + " husks " + gearHusks.stream().map(h -> h.getHealth()).toList()
                        + " slowed " + gearHusks.stream().map(h -> h.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)).toList());
                com.slop.projectminecraft.abno.mountain.SmileResonance.screech(p);
            }
            // three more remains: stage 3
            if (w == 200 || w == 210 || w == 220) {
                var r = com.slop.projectminecraft.registry.ModEntities.REMAINS.get().create(level);
                r.moveTo(p.getX(), p.getY(), p.getZ(), 0, 0);
                level.addFreshEntity(r);
            }
            if (w == 236) log("smile resonance: stage " + com.slop.projectminecraft.abno.mountain.SmileResonance.stage(p) + " max health " + p.getMaxHealth()
                    + " attack " + p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
            // the vomit at a fan of husks
            if (w == 240) smileHusks(level, px, py, pz, 4, 5, 80);
            if (w == 260) {
                p.setXRot(15);
                boolean ok = p.getMainHandItem().getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND).getResult().consumesAction();
                log("smile resonance: vomit " + ok + " (" + com.slop.projectminecraft.abno.mountain.SmileResonance.last + ") husks " + gearHusks.stream().map(h -> h.getHealth()).toList());
            }
            if (w == 330) log("smile resonance: after the pools husks " + gearHusks.stream().map(h -> h.getHealth()).toList());
            // lethal blows: each takes a stage
            if (w == 340 || w == 360) {
                p.invulnerableTime = 0;
                p.hurt(level.damageSources().generic(), 1000f);
                log("smile resonance: lethal blow: alive " + p.isAlive() + " (" + com.slop.projectminecraft.abno.mountain.SmileResonance.last + ") stage "
                        + com.slop.projectminecraft.abno.mountain.SmileResonance.stage(p) + " health " + p.getHealth() + "/" + p.getMaxHealth());
            }
            if (w == 380) {
                gearHusks.forEach(net.minecraft.world.entity.Entity::discard);
                gearHusks.clear();
                if (gearCam != null) gearCam.discard();
                p.setGameMode(GameType.CREATIVE);
                com.slop.projectminecraft.abno.mountain.MountainBreach.LOG = false;
            }
        });
        if (w >= 4 && w < 380) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        if (w == 380) mc.setCameraEntity(mc.player);
        if (w == 26 || w == 66 || w == 136 || w == 237) grab(mc, "tour_smile_res_coat_" + w);
        if (w >= 160 && w <= 170 && w % 2 == 0) grab(mc, "tour_smile_res_screech_" + w);
        if (w >= 258 && w <= 290 && w % 2 == 0) grab(mc, "tour_smile_res_vomit_" + w);
        if (w == 342 || w == 362) grab(mc, "tour_smile_res_degrade_" + w);
        if (w == 384) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
    }

    static net.minecraft.world.entity.Entity strikeCam;

    /**
     * Fourth Match Flame's resonance: a cannon shot marks a husk (Mark of the Match), then Strike the Match three times (Yi Sang's
     * thrust, Rodion's crescent, Ryoshu's calligraphy and its blaze) filmed from the side every tick, then again in first person;
     * then Warmth (fire doesn't touch the wearer) and a marked husk bursting when it dies.
     */
    static void scorchedStrike(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        var MS = com.slop.projectminecraft.abno.scorched.MatchStrike.class;
        int[] presses = {40, 52, 66, 140, 152, 166};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            double px, py, pz;
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(12300);
                p.setGameMode(GameType.SURVIVAL);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100000, 4, false, false));
                gearPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 60);
                for (int dx = -10; dx <= 10; dx++) for (int dz = -8; dz <= 16; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);
                    for (int dy = 0; dy < 8; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.scorched.ScorchedItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.scorched.ScorchedItems.TROUSERS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.scorched.ScorchedItems.GIFT.get()));
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.scorched.ScorchedItems.CANNON.get()));
                p.getInventory().selected = 0;
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                // to the side, a little ahead, looking at where the strikes play out
                double camX = gearPad.getX() + 5.0, camZ = gearPad.getZ() + 2.0, tx = gearPad.getX() + 0.5, tz = gearPad.getZ() + 4.0;
                float camYaw = (float) Math.toDegrees(Math.atan2(-(tx - camX), tz - camZ));
                cam.moveTo(camX, gearPad.getY() + 0.1, camZ, camYaw, 8);
                cam.setYHeadRot(camYaw);
                level.addFreshEntity(cam);
                strikeCam = cam;
                log("scorched strike: resonating " + com.slop.projectminecraft.abno.scorched.ScorchedGear.wearsAll(p));
            }
            px = gearPad.getX() + 0.5;
            py = gearPad.getY();
            pz = gearPad.getZ() + 0.5;
            if (w == 4 || w == 124) {
                p.teleportTo(level, px, py, pz, 0, 0);
                p.setYRot(0);
                p.setYHeadRot(0);
                p.setXRot(0);
                gearHusks.forEach(net.minecraft.world.entity.Entity::discard);
                gearHusks.clear();
                for (int i = 0; i < 4; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    h.moveTo(px + (i - 1.5) * 1.6 + 0.35, py, pz + (i % 2 == 0 ? 7.0 : 7.8), 180, 0);
                    h.setNoAi(true);
                    h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                    h.setHealth(200);
                    level.addFreshEntity(h);
                    gearHusks.add(h);
                }
                com.slop.projectminecraft.abno.scorched.MatchStrike.resetCooldown(p.getMainHandItem());
                p.getCooldowns().removeCooldown(com.slop.projectminecraft.abno.scorched.ScorchedItems.CANNON.get());
            }
            if (w == 20) {
                p.setXRot(3);
                log("scorched strike: shooting from " + p.getEyePosition() + " look " + p.getLookAngle() + " husk0 " + gearHusks.get(0).position());
                p.getMainHandItem().getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                log("scorched strike: cannon hit " + com.slop.projectminecraft.abno.scorched.ScorchedGear.lastHit + " marked " + gearHusks.stream().map(h -> h.hasEffect(com.slop.projectminecraft.abno.scorched.ScorchedGear.MATCH_MARK)).toList()
                        + " husks " + gearHusks.stream().map(h -> Math.round(h.getHealth())).toList());
            }
            for (int k = 0; k < presses.length; k++) if (w == presses[k]) {
                p.setYRot(0);
                p.setYHeadRot(0);
                p.setXRot(0);
                com.slop.projectminecraft.abno.scorched.MatchStrike.press(p);
                log("scorched strike: press " + (k % 3 + 1) + " stage " + com.slop.projectminecraft.abno.scorched.MatchStrike.stage(p.getMainHandItem()));
            }
            if (w == 51 || w == 65 || w == 108 || w == 151 || w == 165 || w == 208)
                log("scorched strike: t " + w + " husks " + gearHusks.stream().map(h -> Math.round(h.getHealth())).toList() + " " + com.slop.projectminecraft.abno.scorched.MatchStrike.last
                        + " player at " + String.format("%.1f %.1f", p.getX() - px, p.getZ() - pz) + " stage " + com.slop.projectminecraft.abno.scorched.MatchStrike.stage(p.getMainHandItem()));
            // Warmth, and a marked husk bursting when it dies
            if (w == 214) {
                p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                p.setHealth(p.getMaxHealth());
                p.igniteForSeconds(5);
                p.invulnerableTime = 0;
                boolean hurt = p.hurt(level.damageSources().inFire(), 4);
                log("scorched strike: warmth: fire hurt " + hurt + " hp " + p.getHealth());
            }
            if (w == 218) log("scorched strike: warmth: still on fire " + p.isOnFire());
            if (w == 222 && gearHusks.size() == 4) {
                var a = gearHusks.get(1);
                com.slop.projectminecraft.abno.scorched.ScorchedGear.mark(a);
                var b = gearHusks.get(0);
                float before = b.getHealth();
                a.hurt(level.damageSources().playerAttack(p), 1000);
                log("scorched strike: marked husk killed, its neighbour " + before + " -> " + b.getHealth());
                p.setGameMode(GameType.CREATIVE);
            }
        });
        // camera: the side stand for the first combo, first person for the second
        if (mc.level != null) {
            // (the player only moves while the camera is theirs: the first pass from behind them, the second through their eyes)
            if (mc.player != null && mc.getCameraEntity() != mc.player) mc.setCameraEntity(mc.player);
            mc.options.setCameraType(w >= 6 && w < 120 ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        }
        if (w == 2) mc.options.hideGui = true;
        if (w >= 120 && w < 212) mc.options.hideGui = false;
        if (w >= 18 && w <= 112) grab(mc, String.format("tour_scorched_strike_a_%03d", w));
        if (w >= 138 && w <= 210) grab(mc, String.format("tour_scorched_strike_b_%03d", w));
        if (w == 230 && strikeCam != null) strikeCam = null;
    }

    static Vec3 resPos;
    static final java.util.List<net.minecraft.world.entity.LivingEntity> gearHusks = new java.util.ArrayList<>();

    /**
     * Penitence on the player: the suit, the crown and the mace (four sides, the crown up close, first person), the display
     * figure, the Penitence aura at 15, Serious Skullbuster then a plain one on husks (logged), a plain hit building a stack.
     */
    static void oneSinGear(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        double[][] cams = {{8, 0, 2.6, 0}, {22, 90, 2.6, 0}, {36, -90, 2.6, 0}, {50, 180, 2.6, 0}, {64, 25, 1.4, 0.5}};
        String[] names = {"front", "side", "side2", "back", "crown"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.CREATIVE);
                gearPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 60);
                for (int dx = -8; dx <= 8; dx++) for (int dz = -6; dz <= 12; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.onesin.OneSinItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.onesin.OneSinItems.TROUSERS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                boolean g = com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.onesin.OneSinItems.CROWN.get()));
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.onesin.OneSinItems.MACE.get()));
                int k = 1;
                for (var it : com.slop.projectminecraft.abno.onesin.OneSinItems.GEAR) if (k < 8) p.getInventory().setItem(k++, new net.minecraft.world.item.ItemStack(it.get()));
                p.getInventory().setItem(8, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.onesin.OneSinBlocks.DISPLAY.get()));
                p.getInventory().selected = 0;
                level.setBlock(gearPad.offset(3, 0, 2), com.slop.projectminecraft.abno.onesin.OneSinBlocks.DISPLAY.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 180, 0);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() - 2);
                level.addFreshEntity(cam);
                gearCam = cam;
                var rs = com.slop.projectminecraft.abno.ExtractionRecipes.all().stream().filter(r -> r.abno().equals("onesin")).toList();
                log("onesin gear: crown worn " + g + " wearsCrown " + com.slop.projectminecraft.abno.onesin.OneSinItems.wearsCrown(p)
                        + " recipes " + rs.stream().map(r -> r.result().getItem() + "@obs" + r.observation() + "/" + r.pe()).toList());
            }
            double px = gearPad.getX() + 0.5, py = gearPad.getY(), pz = gearPad.getZ() + 0.5;
            for (double[] c : cams) if (w == (int) c[0] - 4 && gearCam != null) {
                double a = Math.toRadians(c[1]), d = c[2];
                double cx = px - Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                gearCam.moveTo(cx, py - 0.25 + c[3], cz, yaw, c[3] > 0 ? 12 : 4);
                gearCam.setYHeadRot(yaw);
            }
            if (w == 74 && gearCam != null) gearCam.moveTo(px + 3, py - 0.6, pz + 0.1, 0, 22);   // the display, from in front
            // the mechanics: husks ahead, Penitence to 16 (Confession), Serious Skullbuster; then 8 stacks, a plain one
            if (w == 96) {
                p.teleportTo(level, px, py, pz, 0, 10);
                gearHusks.forEach(net.minecraft.world.entity.Entity::discard);
                gearHusks.clear();
                for (int i = 0; i < 3; i++) {
                    var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    h.moveTo(px + (i - 1) * 1.2, py, pz + 2.6, 180, 0);
                    h.setNoAi(true);
                    h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(80);
                    h.setHealth(80);
                    level.addFreshEntity(h);
                    gearHusks.add(h);
                }
                p.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 0));
                com.slop.projectminecraft.abno.onesin.OneSinGear.addPenitence(p, 16);
                log("onesin gear: penitence " + com.slop.projectminecraft.abno.onesin.OneSinGear.penitence(p));
            }
            if (w == 150) {
                p.setYRot(0);
                p.getMainHandItem().getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
            }
            if (w == 175) {
                log("onesin gear: serious skullbuster: " + com.slop.projectminecraft.abno.onesin.OneSinGear.lastSmash + " husks " + gearHusks.stream().map(h -> h.getHealth()).toList()
                        + " stacks now " + com.slop.projectminecraft.abno.onesin.OneSinGear.penitence(p) + " poison " + p.hasEffect(MobEffects.POISON));
                com.slop.projectminecraft.abno.onesin.OneSinGear.addPenitence(p, 8);
                p.getCooldowns().removeCooldown(com.slop.projectminecraft.abno.onesin.OneSinItems.MACE.get());
            }
            if (w == 185) p.getMainHandItem().getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
            if (w == 205) log("onesin gear: skullbuster: " + com.slop.projectminecraft.abno.onesin.OneSinGear.lastSmash + " husks " + gearHusks.stream().map(h -> h.getHealth()).toList());
            if (w == 210 && !gearHusks.isEmpty()) {
                float before = gearHusks.get(1).getHealth();
                p.attack(gearHusks.get(1));
                log("onesin gear: a hit: husk " + before + " -> " + gearHusks.get(1).getHealth() + " stacks " + com.slop.projectminecraft.abno.onesin.OneSinGear.penitence(p));
            }
            // the resonance: Confession, Serious Skullbuster's flash, Sinner's Mark
            var OG = com.slop.projectminecraft.abno.onesin.OneSinGear.class;
            if (w == 222) {
                p.setHealth(20);
                p.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 0));
                p.removeEffect(com.slop.projectminecraft.abno.onesin.OneSinBlocks.PENITENCE);
                log("onesin gear: resonating " + com.slop.projectminecraft.abno.onesin.OneSinGear.resonating(p));
                com.slop.projectminecraft.abno.onesin.OneSinGear.confess(p);
                log("onesin gear: confessed: health " + p.getHealth() + " stacks " + com.slop.projectminecraft.abno.onesin.OneSinGear.penitence(p) + " poison " + p.hasEffect(MobEffects.POISON));
                com.slop.projectminecraft.abno.onesin.OneSinGear.confess(p);   // on cooldown
                for (var h : gearHusks) h.setHealth(80);
                p.getCooldowns().removeCooldown(com.slop.projectminecraft.abno.onesin.OneSinItems.MACE.get());
            }
            if (w == 230) p.getMainHandItem().getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
            if (w == 252) log("onesin gear: resonant serious skullbuster: " + com.slop.projectminecraft.abno.onesin.OneSinGear.lastSmash + " husks " + gearHusks.stream().map(h -> h.getHealth()).toList());
            if (w == 256 && gearHusks.size() == 3) {
                p.setGameMode(GameType.SURVIVAL);
                for (var h : gearHusks) h.setHealth(80);
                p.invulnerableTime = 0;
                p.hurt(level.damageSources().mobAttack(gearHusks.get(0)), 2f);
                log("onesin gear: husk 0 struck you: sinner " + gearHusks.get(0).hasEffect(com.slop.projectminecraft.abno.onesin.OneSinBlocks.SINNER)
                        + ", husk 2 sinner " + gearHusks.get(2).hasEffect(com.slop.projectminecraft.abno.onesin.OneSinBlocks.SINNER));
            }
            if ((w == 280 || w == 304) && gearHusks.size() == 3) {
                var h = gearHusks.get(w == 280 ? 0 : 2);
                float before = h.getHealth();
                p.attack(h);
                log("onesin gear: hit " + (w == 280 ? "the sinner" : "the other") + ": " + before + " -> " + h.getHealth());
            }
            if (w == 312) p.setGameMode(GameType.CREATIVE);
            if (w == 320) {
                gearHusks.forEach(net.minecraft.world.entity.Entity::discard);
                gearHusks.clear();
                if (gearCam != null) gearCam.discard();
            }
        });
        if (w >= 4 && w <= 92) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        if (w == 2) mc.player.getInventory().selected = 0;
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_onesin_gear_" + names[i]);
        if (w == 86) grab(mc, "tour_onesin_gear_display");
        if (w == 93) {
            mc.setCameraEntity(mc.player);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
        if (w == 110) mc.options.hideGui = true;
        if (w == 100) grab(mc, "tour_onesin_gear_fp");
        if (w == 120) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 140) grab(mc, "tour_onesin_gear_aura");
        if (w == 152 || w == 156 || w == 160) grab(mc, "tour_onesin_gear_smash_" + w);
        if (w == 233 || w == 237) grab(mc, "tour_onesin_gear_flash_" + w);
        if (w == 262) grab(mc, "tour_onesin_gear_sinner");
        if (w == 320) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 300) mc.options.hideGui = false;
    }
    /**
     * Scorched Girl's unit (unit 4, past unit 3): the corridor on to it, through the window and from inside, her console, a work
     * that fails every box (she cowers, each failure sets you alight), a forced Good work, the Qliphoth odds (Normal 50%, Bad
     * 70%) rolled 2000 times, the counter at 1 (uneasy: wilder scribbles, a bigger flame), the counter at 0 (for now the flame
     * flares), then the retrofit rebuilding the wing from Der Freischütz's console.
     */
    static void scorchedUnit(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.SCORCHED_Z;
        var SP = com.slop.projectminecraft.abno.scorched.ScorchedProfile.class;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            BlockPos consolePos = piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4);
            var be = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b ? b : null;
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (be == null) {
                if (w % 40 == 0) log("scorched unit: no console at " + consolePos + " (" + level.getBlockState(consolePos) + ")");
                return;
            }
            var her = level.getEntitiesOfClass(com.slop.projectminecraft.abno.scorched.ScorchedGirl.class, be.cell());
            String anim = her.isEmpty() ? "none" : com.slop.projectminecraft.abno.scorched.ScorchedGirl.ANIMS[her.get(0).anim()] + " state " + her.get(0).state();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                p.setGameMode(GameType.SURVIVAL);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100000, 0, false, false));
                pe.add(server, 300 - pe.amount());
                pe.setObservation("scorched", 0);
                look(p, at(40.5, 2.4, 30.5), at(40.5, 2.0, 42.5));
                var prof = be.profile();
                log("scorched unit: console " + prof.id + " qliphoth " + be.qliphoth() + "/" + prof.maxQliphoth + " cell " + be.cell() + " home " + be.home());
                for (int o = 0; o <= 4; o++) {
                    StringBuilder sb = new StringBuilder("scorched unit: rates obs " + o);
                    for (var wk : prof.works) sb.append(" ").append(wk.name()).append(" ").append(Math.round(prof.rate(wk.action(), o) * 100));
                    log(sb.toString());
                }
            }
            if (w == 6) be.profile().keepInUnit(be, level);
            if (w == 12) look(p, at(40.5, 2.4, 30.5), at(40.5, 2.0, 42.5));
            if (w == 24) log("scorched unit: resident " + her.size() + " anim " + anim);
            if (w == 26) look(p, at(37.2, 2.6, c + 0.5), at(52.5, 2.8, c + 0.5));
            if (w == 40) look(p, at(50.0, 2.4, c - 1.0), at(55.5, 1.4, c + 3.5));
            if (w == 54) look(p, at(43.6, 2.4, c - 1.5), at(44.5, 1.4, c - 3.5));
            if (w == 56) be.sendState(p, true);
            if (w == 72) look(p, at(43.6, 2.4, c - 1.5), at(55.5, 1.6, c + 3.5));
            // every box fails: she cowers, each failure burns
            if (w == 76) {
                com.slop.projectminecraft.abno.scorched.ScorchedProfile.tourFail = true;
                be.resetCooldown();
                be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.ATTACHMENT);
                log("scorched unit: attachment started, hp " + p.getHealth());
            }
            if (w == 110) log("scorched unit: mid-work anim " + anim + " on fire " + p.isOnFire() + " hp " + p.getHealth());
            if (w == 232) {
                com.slop.projectminecraft.abno.scorched.ScorchedProfile.tourFail = false;
                log("scorched unit: failed work " + be.successes() + " boxes, qliphoth " + be.qliphoth() + " anim " + anim + " hp " + p.getHealth());
                p.setHealth(p.getMaxHealth());
                p.clearFire();
            }
            // a Good work
            if (w == 236) {
                com.slop.projectminecraft.abno.scorched.ScorchedProfile.tourForce = true;
                be.addQliphoth(5);
                be.resetCooldown();
                be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSIGHT);
            }
            if (w == 392) {
                com.slop.projectminecraft.abno.scorched.ScorchedProfile.tourForce = false;
                log("scorched unit: good work " + be.successes() + " boxes, qliphoth " + be.qliphoth() + " anim " + anim);
                var prof = be.profile();
                int n1 = 0, n0 = 0, n2 = 0;
                for (int k = 0; k < 2000; k++) {
                    if (prof.lowersQliphoth(1, p)) n1++;
                    if (prof.lowersQliphoth(0, p)) n0++;
                    if (prof.lowersQliphoth(2, p)) n2++;
                }
                log("scorched unit: qliphoth odds Normal " + n1 / 20f + "% Bad " + n0 / 20f + "% Good " + n2 / 20f + "%");
                be.addQliphoth(-1);
                be.profile().keepInUnit(be, level);
            }
            if (w == 398) look(p, at(51.0, 2.2, c + 0.5), at(55.5, 1.3, c + 3.5));
            if (w == 420) log("scorched unit: counter 1, anim " + anim);
            if (w == 432) be.profile().meltdown(be, level);
            if (w == 470) {
                var fr = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT] - 4));
                her.forEach(net.minecraft.world.entity.Entity::discard);
                level.setBlock(consolePos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                boolean done = LCorpRuinsPiece.retrofitScorched(level, fr.getBlockPos());
                var again = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b2 ? b2.profile().id : "none";
                log("scorched unit: retrofit done " + done + " console now " + again);
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w == 2) mc.options.hideGui = true;
        if (w == 24) grab(mc, "tour_scorched_unit_corridor");
        if (w == 36) grab(mc, "tour_scorched_unit_window");
        if (w == 50) grab(mc, "tour_scorched_unit_inside");
        if (w == 68) grab(mc, "tour_scorched_unit_console");
        if (w == 70) mc.setScreen(null);
        if (w == 74) mc.options.hideGui = false;
        if (w == 100 || w == 130) grab(mc, "tour_scorched_unit_working_" + w);
        if (w == 392) mc.options.hideGui = true;
        if (w == 420) grab(mc, "tour_scorched_unit_uneasy");
        if (w == 444 || w == 456) grab(mc, "tour_scorched_unit_meltdown_" + w);
        if (w == 490) mc.options.hideGui = false;
    }

    /**
     * The Mountain's unit (unit 5, a pit past unit 4): the corridor on to it, the pit through the window and from the ledge, its
     * console; a work at XP level 0 (every box fails, Bad: the counter drops and it stirs), the success odds by XP level rolled
     * 2000 boxes each, a work started hurt (the counter drops at once), 10 deaths in the corridor (the counter hits 0: for now it
     * roars), then the retrofit rebuilding the wing from Der Freischutz's console.
     */
    static void mountainUnit(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.MOUNTAIN_Z, pit = -LCorpRuinsPiece.PIT;
        var MP = com.slop.projectminecraft.abno.mountain.MountainProfile.class;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            BlockPos consolePos = piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 6);
            var be = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b ? b : null;
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (be == null) {
                if (w % 40 == 0) log("mountain unit: no console at " + consolePos + " (" + level.getBlockState(consolePos) + ")");
                return;
            }
            var it = level.getEntitiesOfClass(com.slop.projectminecraft.abno.mountain.Mountain.class, be.cell());
            String anim = it.isEmpty() ? "none" : com.slop.projectminecraft.abno.mountain.Mountain.ANIMS[it.get(0).anim()] + " balls " + it.get(0).balls();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                pe.add(server, 300 - pe.amount());
                pe.setObservation("mountain", 0);
                look(p, at(40.5, 2.4, 41.5), at(40.5, 2.0, 57.5));
                var prof = be.profile();
                log("mountain unit: console " + prof.id + " qliphoth " + be.qliphoth() + "/" + prof.maxQliphoth + " cell " + be.cell() + " home " + be.home());
                for (int o = 0; o <= 4; o += 2) {
                    StringBuilder sb = new StringBuilder("mountain unit: panel rates obs " + o);
                    for (var wk : prof.works) sb.append(" ").append(wk.name()).append(" ").append(Math.round(prof.rate(wk.action(), o) * 100));
                    log(sb.toString());
                }
            }
            if (w == 6) be.profile().keepInUnit(be, level);
            if (w == 12) look(p, at(40.5, 2.4, 41.5), at(40.5, 2.0, 57.5));
            if (w == 24) log("mountain unit: resident " + it.size() + " anim " + anim + " at " + (it.isEmpty() ? "-" : it.get(0).position()));
            if (w == 26) look(p, at(44.3, 2.62, c + 0.5), at(51.5, pit + 1.0, c + 0.5));
            if (w == 40) look(p, at(47.0, 2.62, c - 5.5), at(54.5, pit + 1.0, c + 1.5));
            if (w == 54) look(p, at(58.0, 7.0, c + 6.0), at(50.5, pit + 1.0, c - 1.0));
            if (w == 68) look(p, at(43.6, 2.4, c - 4.5), at(44.5, 1.4, c - 6.5));
            if (w == 70) be.sendState(p, true);
            if (w == 86) {
                look(p, at(43.6, 2.62, c - 4.5), at(52.5, pit + 1.5, c + 1.0));
                p.setGameMode(GameType.SURVIVAL);
                p.setHealth(p.getMaxHealth());
            }
            // XP level 0: every box fails, the result is Bad, the counter drops and it stirs
            if (w == 88) {
                com.slop.projectminecraft.abno.mountain.MountainProfile.tourXp = 0;
                be.resetCooldown();
                be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSTINCT);
                log("mountain unit: instinct at XP 0 started, hp " + p.getHealth());
            }
            if (w == 246) {
                log("mountain unit: XP 0 work " + be.successes() + " boxes, qliphoth " + be.qliphoth() + " hp " + p.getHealth());
                p.setHealth(p.getMaxHealth());
                be.profile().keepInUnit(be, level);
            }
            if (w == 250) {
                log("mountain unit: counter " + be.qliphoth() + ", anim " + anim);
                look(p, at(44.3, 2.62, c + 0.5), at(51.5, pit + 1.0, c + 0.5));
                // the odds a box goes well by XP level (the panel's rate plus the start bonus, as the console rolls it)
                var prof = be.profile();
                for (int xp : new int[]{0, 14, 15, 24, 25, 34, 35, 60}) {
                    float bonus = com.slop.projectminecraft.abno.mountain.MountainProfile.xpRate(xp) <= 0 ? -1f : com.slop.projectminecraft.abno.mountain.MountainProfile.xpRate(xp) - 0.4f;
                    for (byte act : new byte[]{com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSTINCT, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSIGHT}) {
                        float r = prof.rate(act, 0);
                        int ok = 0;
                        for (int k = 0; k < 2000; k++) if (level.random.nextFloat() < (r <= 0 ? 0 : Math.min(0.95f, r + bonus))) ok++;
                        log("mountain unit: XP " + xp + " " + (act == com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSTINCT ? "Instinct" : "Insight") + " " + ok / 20f + "%");
                    }
                }
                int bad = 0, normal = 0;
                for (int k = 0; k < 200; k++) {
                    if (prof.lowersQliphoth(0, p)) bad++;
                    if (prof.lowersQliphoth(1, p) || prof.lowersQliphoth(2, p)) normal++;
                }
                log("mountain unit: qliphoth odds Bad " + bad / 2f + "% Normal/Good " + normal / 2f + "%");
            }
            // a work started hurt: the counter drops at once (then a forced Good work)
            if (w == 266) look(p, at(43.6, 2.62, c - 4.5), at(52.5, pit + 1.5, c + 1.0));
            if (w == 270) {
                be.addQliphoth(5);
                p.setHealth(10);
                com.slop.projectminecraft.abno.mountain.MountainProfile.tourXp = 40;
                com.slop.projectminecraft.abno.mountain.MountainProfile.tourForce = true;
                be.resetCooldown();
                int before = be.qliphoth();
                be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.REPRESSION);
                log("mountain unit: hurt start, qliphoth " + before + " -> " + be.qliphoth());
            }
            if (w == 428) {
                com.slop.projectminecraft.abno.mountain.MountainProfile.tourForce = false;
                log("mountain unit: forced work " + be.successes() + " boxes, qliphoth " + be.qliphoth());
                p.setHealth(p.getMaxHealth());
            }
            // 10 deaths in the corridor: the counter (at 1) hits 0
            if (w == 432) look(p, at(44.3, 2.62, c + 0.5), at(51.5, pit + 1.0, c + 0.5));
            if (w == 436) {
                for (int k = 0; k < 10; k++) {
                    var ch = net.minecraft.world.entity.EntityType.CHICKEN.create(level);
                    Vec3 v = at(37.5 + k % 3, 1.0, 46.5 + k / 3);
                    ch.moveTo(v.x, v.y, v.z, 0, 0);
                    level.addFreshEntity(ch);
                    ch.kill();
                }
                log("mountain unit: 10 deaths, qliphoth " + be.qliphoth() + " anim " + anim);
            }
            if (w == 470) {
                var fr = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT] - 4));
                it.forEach(net.minecraft.world.entity.Entity::discard);
                level.setBlock(consolePos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                boolean done = LCorpRuinsPiece.retrofitMountain(level, fr.getBlockPos());
                var again = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b2 ? b2.profile().id : "none";
                log("mountain unit: retrofit done " + done + " console now " + again);
                com.slop.projectminecraft.abno.mountain.MountainProfile.tourXp = -1;
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w == 2) mc.options.hideGui = true;
        if (w == 24) grab(mc, "tour_mountain_unit_corridor");
        if (w == 38) grab(mc, "tour_mountain_unit_window");
        if (w == 52) grab(mc, "tour_mountain_unit_landing");
        if (w == 66) grab(mc, "tour_mountain_unit_pit");
        if (w == 72) mc.options.hideGui = false;
        if (w == 82) grab(mc, "tour_mountain_unit_console");
        if (w == 84) mc.setScreen(null);
        if (w == 120 || w == 200) grab(mc, "tour_mountain_unit_working_" + w);
        if (w == 248) mc.options.hideGui = true;
        if (w == 262) grab(mc, "tour_mountain_unit_restless");
        if (w == 268) mc.options.hideGui = false;
        if (w == 280) grab(mc, "tour_mountain_unit_hurt");
        if (w == 430) mc.options.hideGui = true;
        if (w == 440 || w == 452) grab(mc, "tour_mountain_unit_meltdown_" + w);
        if (w == 490) mc.options.hideGui = false;
    }

    static com.slop.projectminecraft.abno.mountain.MountainBreach mb;
    static final java.util.List<net.minecraft.world.entity.Entity> mbProps = new java.util.ArrayList<>();

    /** The Mountain's breach as it happens (null between). */
    static com.slop.projectminecraft.abno.mountain.MountainBreach mbNow(com.slop.projectminecraft.abno.WorkConsoleBlockEntity be) {
        return be.event() instanceof com.slop.projectminecraft.abno.mountain.MountainBreach b ? b : null;
    }

    /** Remains at a local spot in the ruin, from a chicken killed there (so the death listener leaves them). */
    static void mbRemains(ServerLevel level, double lx, double lz) {
        Vec3 p = at(lx, 1.2, lz);
        var ch = net.minecraft.world.entity.EntityType.CHICKEN.create(level);
        ch.moveTo(p.x, p.y, p.z, 0, 0);
        level.addFreshEntity(ch);
        ch.kill();
    }

    /** A still iron golem for it to hit, at a local spot. */
    static void mbGolem(ServerLevel level, double lx, double lz) {
        Vec3 p = at(lx, 1.0, lz);
        var g = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(level);
        g.moveTo(p.x, p.y, p.z, 0, 0);
        g.setNoAi(true);
        level.addFreshEntity(g);
        mbProps.add(g);
    }

    /**
     * The Lord of Hongyuan's Carve (its cutscene) on the ones whose breach moves them, out in the main room: the Mountain grown to
     * one with You, the Dreaming Current with Si: held still, hurt, and at it again after. Grown to three: no cutscene.
     */
    static Vec3 carveSpot, carveYou;

    static void carveBreach(Minecraft mc, MinecraftServer server, int w) {
        boolean first = w < 340 || w >= 680, grown = w >= 680;
        int t = w % 340;
        String name = grown ? "mountain3" : first ? "mountain1" : "dreaming3";
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            int c = first ? LCorpRuinsPiece.MOUNTAIN_Z : LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.DREAMING_UNIT];
            if (!(level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - (first ? 6 : 4))) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be)) return;
            if (t == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(14000);
                p.setGameMode(GameType.CREATIVE);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                look(p, at(37.0, 3.0, c - 3.5), at(44.5, 1.5, c + 0.5));
                if (first) be.profile().keepInUnit(be, level);
                else be.addQliphoth(-5);
            }
            if (t >= 10 && t <= 60 && t % 10 == 0 && be.event() == null) be.profile().meltdown(be, level);
            var mb = be.event() instanceof com.slop.projectminecraft.abno.mountain.MountainBreach b ? b : null;
            var db = be.event() instanceof com.slop.projectminecraft.abno.dreaming.DreamingBreach b ? b : null;
            net.minecraft.world.entity.Mob m = mb != null ? mb.mountain() : db != null ? db.shark() : null;
            if (m == null) {
                if (t % 40 == 20) log("carve_breach: " + name + " +" + t + ": no breach");
                return;
            }
            int kind = first ? com.slop.projectminecraft.pinky.Adept.YOU : com.slop.projectminecraft.pinky.Adept.SI;
            if (t == 80) {
                // where in the halls there'd be room for it on one so wide, by Adept; and the one nearest the main room's middle
                carveSpot = null;
                int[] got = new int[4];
                int of = 0;
                double best = 1e9;
                float wide = Math.max(0, (m.getBbWidth() - 1) / 2);
                for (int x = 1; x < LCorpRuinsPiece.WIDTH - 1; x += 2)
                    for (int z = 1; z < LCorpRuinsPiece.DEPTH - 1; z += 2) {
                        Vec3 v = at(x + 0.5, 1.0, z + 0.5), me = at(x + 0.5 + 1.5 + wide, 1.0, z + 0.5), ad = at(x + 0.5 - 1.5 - wide, 1.0, z + 0.5);
                        if (!level.noCollision(m, m.getDimensions(m.getPose()).makeBoundingBox(v).deflate(0.05))) continue;
                        double roof = level.clip(new net.minecraft.world.level.ClipContext(v.add(0, 1, 0), v.add(0, 10, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, m)).getLocation().y - v.y;
                        if (roof > 9.9) continue;     // (outside)
                        of++;
                        float high = (float) Math.min(6, roof - 2.6);
                        if (high < 2) continue;
                        for (int k = 0; k < 4; k++) {
                            if (com.slop.projectminecraft.identity.CarveScene.room(p, me, v, ad, k, wide, high) == null) continue;
                            got[k]++;
                            double d = Math.abs(x - 22) + Math.abs(z - 25);
                            if (k == kind && d < best) {
                                best = d;
                                carveSpot = v;
                                carveYou = me;
                            }
                        }
                    }
                log(String.format("carve_breach: %s: %.1f wide, %s: room at %d %d %d %d of %d spots (mao wu you si); %s", name, m.getBbWidth(), mb != null ? mb.phaseName() + " " + mb.mountain().balls() : db.phaseName(), got[0], got[1], got[2], got[3], of, carveSpot));
            }
            Vec3 spot = carveSpot != null ? carveSpot : at(20.5, 1.0, 25.0), you = (carveSpot != null ? carveYou : at(26.5, 1.0, 25.0)).add(0, p.getEyeHeight(), 0);
            if (t == 95) {
                if (mb != null) for (int n = 0; n < 9 && mb.mountain().balls() < (grown ? 3 : 1); n++) mb.tourAte();
                p.getInventory().clearContent();
                p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "projectminecraft pinky lord 3");
                look(p, you, spot.add(0, 1, 0));
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.setGameMode(GameType.SURVIVAL);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 4, false, false));
            }
            if (t == 118) {
                m.moveTo(spot.x, spot.y, spot.z, 0, 0);
                m.getNavigation().stop();
                com.slop.projectminecraft.identity.PinkyKit.tourReady(p);
                com.slop.projectminecraft.identity.PinkyKit.tourTier(p, 3);
                com.slop.projectminecraft.identity.PinkyKit.tourContamination(p, 2);
                com.slop.projectminecraft.identity.PinkyKit.tourNext(p, kind);
                // (still while the Adept answers, too: else he dashes off out of their reach)
                com.slop.projectminecraft.apocalypse.Stasis.holdOne(level, m, 75);
                look(p, you, spot.add(0, 1, 0));
            }
            if (t == 120) com.slop.projectminecraft.identity.PinkyKit.use(p, true);
            if (t > 120 && t < 190) level.getEntitiesOfClass(com.slop.projectminecraft.pinky.Adept.class, p.getBoundingBox().inflate(40)).forEach(a -> a.setInvulnerable(true));
            if (t >= 120 && t % 10 == 0) log(String.format("carve_breach: %s +%d: %s | %s held %b at %.2f %.2f %.2f hp %.0f of %.0f | you hp %.0f clear %b", name, t, com.slop.projectminecraft.identity.PinkyKit.debug(p).replace('\n', ' '),
                    mb != null ? mb.phaseName() : db.phaseName(), com.slop.projectminecraft.apocalypse.Stasis.held(m), m.getX() - spot.x, m.getY() - spot.y, m.getZ() - spot.z, m.getHealth(), m.getMaxHealth(), p.getHealth(), level.noCollision(p)));
            if (t == 338 && !grown) {
                be.profile().keepInUnit(be, level);
                m.discard();
            }
        });
        if (com.slop.projectminecraft.client.CinematicCamera.active() && t > 120 && t % 2 == 0) grab(mc, "tour_pinky_00_pinky_carve_" + name + String.format("_f%03d", t));
    }

    /** Where along the corridor (local z) it is. */
    static int mbZ(net.minecraft.world.entity.Entity m) {
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int z = 0; z < LCorpRuinsPiece.BOX_DEPTH; z++) {
            double d = at(40.5, 1, z + 0.5).distanceToSqr(m.position());
            if (d < bd) {
                bd = d;
                best = z;
            }
        }
        return best;
    }

    /** Watches it from down the corridor (toward the main room), dz ahead, up high: the player (creative, flying) is the camera. */
    static void mbCam(ServerPlayer p, net.minecraft.world.entity.Entity m, int dz, double x, double up) {
        int z = mbZ(m);
        look(p, at(x, up, Math.max(1, z - dz) + 0.5), m.position().add(0, 2.0, 0));
    }

    /**
     * The Mountain's breach: (a) it grows in its pit and bursts out through the window; (b) remains ahead of it, eaten, three make
     * it grow to two balls; (c) its roar at a golem; (d) three more, three balls; (e) the front slam, the tail slam and the
     * vomit at golems; (f) hurt: it loses its balls, then collapses (suppressed, PE); (g) again, and dawn sends it home; (h) again,
     * grown to two, and One Sin's Confess tears a ball off it.
     */
    static void mountainBreach(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.MOUNTAIN_Z;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            BlockPos consolePos = piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 6);
            var be = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b ? b : null;
            if (be == null) {
                if (w % 40 == 0) log("mountain breach: no console at " + consolePos);
                return;
            }
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            var b = mbNow(be);
            var m = b != null ? b.mountain() : null;
            if (w == 0) {
                com.slop.projectminecraft.abno.mountain.MountainBreach.LOG = true;
                server.setDifficulty(Difficulty.NORMAL, true);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                level.setDayTime(14000);
                be.profile().keepInUnit(be, level);
                look(p, at(37.0, 3.8, c - 9.5), at(44.5, 1.5, c + 0.5));
            }
            if (w == 10) {
                log("mountain breach: meltdown, pe " + pe.amount());
                be.profile().meltdown(be, level);
            }
            // (b) remains ahead of it in the corridor
            if (w == 64 && m != null) {
                log("mountain breach: out, phase " + b.phaseName() + " level " + m.balls() + " at " + m.blockPosition() + " hp " + m.getHealth());
                mbRemains(level, 40.5, c - 5.5);
                mbRemains(level, 39.6, c - 9.5);
                mbRemains(level, 41.2, c - 13.5);
            }
            if (w >= 64 && w < 250 && m != null && w % 2 == 0) mbCam(p, m, 10, 39.5, 4.2);
            if (w == 250 && m != null) log("mountain breach: after 3 remains level " + m.balls() + " eaten " + b.eaten() + " hp " + m.getHealth() + "/" + m.getMaxHealth());
            // (c) a golem in front: the roar
            if (w == 254 && m != null) mbGolem(level, 40.5, mbZ(m) - 9 + 0.5);
            if (w >= 254 && w < 330 && m != null && w % 2 == 0) mbCam(p, m, 15, 38.6, 4.6);
            // (d) three more: three balls
            if (w == 330 && m != null) {
                mbProps.forEach(net.minecraft.world.entity.Entity::discard);
                mbProps.clear();
                int z = mbZ(m);
                for (int k = 0; k < 3; k++) mbRemains(level, k == 1 ? 39.6 : 41.2, z - 4 - k * 2.5);
            }
            if (w >= 330 && w < 480 && m != null && w % 2 == 0) mbCam(p, m, 11, 39.5, 4.4);
            if (w == 480 && m != null) log("mountain breach: after 6 level " + m.balls() + " eaten " + b.eaten() + " hp " + m.getHealth() + "/" + m.getMaxHealth());
            // (e) its three-ball attacks
            // (e) its three-ball attacks, in the main room (the corridor's too low for the tower and the tail)
            if (w == 484 && m != null) {
                while (m.balls() < 3) b.tourAte();
                Vec3 spot = at(25.5, 1.0, 25.0), west = at(14.5, 1.0, 25.0);
                float yaw = (float) Math.toDegrees(Math.atan2(-(west.x - spot.x), west.z - spot.z));
                m.moveTo(spot.x, spot.y, spot.z, yaw, 0);
                m.setYBodyRot(yaw);
                m.setYHeadRot(yaw);
                m.getNavigation().stop();
            }
            if (w == 486 && m != null) {
                mbGolem(level, 19.5, 25.0);
                com.slop.projectminecraft.abno.mountain.MountainBreach.forceAttack = com.slop.projectminecraft.abno.mountain.Mountain.SLAM;
            }
            if (w == 540 && m != null) {
                mbProps.forEach(net.minecraft.world.entity.Entity::discard);
                mbProps.clear();
                mbGolem(level, 31.5, 25.0);
                com.slop.projectminecraft.abno.mountain.MountainBreach.forceAttack = com.slop.projectminecraft.abno.mountain.Mountain.SWEEP;
            }
            if (w == 598 && m != null) {
                mbProps.forEach(net.minecraft.world.entity.Entity::discard);
                mbProps.clear();
                mbGolem(level, 15.5, 25.0);
                com.slop.projectminecraft.abno.mountain.MountainBreach.forceAttack = com.slop.projectminecraft.abno.mountain.Mountain.VOMIT;
                log("mountain breach: headroom here " + level.getBlockState(m.blockPosition().above(8)).getBlock());
            }
            if (w >= 486 && w < 830 && m != null && w % 2 == 0) look(p, at(14.6, 5.4, 27.2), m.position().add(0, 3.0, 0));
            if (w == 680 && m != null) {
                mbProps.forEach(net.minecraft.world.entity.Entity::discard);
                mbProps.clear();
                log("mountain breach: attacks so far " + b.attacks);
            }
            // (f) hurt: under 600 it loses its third ball, under 300 its second, then at its last it collapses
            if (w == 690 && m != null) {
                m.setHealth(610);
                m.hurt(level.damageSources().playerAttack(p), 20);
                log("mountain breach: hp " + m.getHealth() + "/" + m.getMaxHealth());
                log("mountain breach: hurt to " + m.getHealth() + ", level " + m.balls());
            }
            if (w == 720 && m != null) {
                m.setHealth(310);
                m.hurt(level.damageSources().playerAttack(p), 20);
                log("mountain breach: hurt to " + m.getHealth() + ", level " + m.balls());
            }
            if (w == 750 && m != null) {
                m.setHealth(5);
                m.hurt(level.damageSources().playerAttack(p), 20);
                m.hurt(level.damageSources().playerAttack(p), 20);
                log("mountain breach: hurt to " + m.getHealth() + ", phase " + b.phaseName());
            }
            if (w == 830) log("mountain breach: after suppression event " + (be.event() == null ? "over" : "still on") + " pe " + pe.amount()
                    + " back home " + level.getEntitiesOfClass(com.slop.projectminecraft.abno.mountain.Mountain.class, be.cell()).size()
                    + " window " + level.getBlockState(piece.world(LCorpRuinsPiece.UNIT_FRONT, 2, c)).getBlock());
            // (g) dawn
            if (w == 840) be.profile().meltdown(be, level);
            if (w == 900 && m != null) {
                log("mountain breach: second breach out at " + m.blockPosition() + ", day " + level.getDayTime());
                // (the tour world's clock stands still: jump to dawn)
                level.setDayTime(((level.getDayTime() / 24000) + 1) * 24000 + 5);
            }
            if (w >= 900 && w < 1000 && m != null && w % 2 == 0) mbCam(p, m, 11, 39.5, 4.4);
            if (w == 1000) log("mountain breach: after dawn event " + (be.event() == null ? "over" : "still on"));
            // (h) Confess
            if (w == 1010) {
                level.setDayTime(14000);
                be.profile().meltdown(be, level);
            }
            if (w == 1060 && m != null) {
                for (int k = 0; k < 3; k++) b.tourAte();
                var os = level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.ONE_SIN_UNIT] - 4));
                if (os instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity oc)
                    log("mountain breach: One Sin confessing " + oc.profile().confessing(oc, level) + ", level " + m.balls());
            }
            if (w == 1100 && m != null) {
                b.confessed();
                log("mountain breach: confessed, level " + m.balls());
                float before = m.getHealth();
                m.hurt(level.damageSources().playerAttack(p), 10);
                log("mountain breach: a 10 blow (x1.2 plain, x1.5 penitent) took " + (before - m.getHealth()));
            }
            if (w >= 1060 && w < 1140 && m != null && w % 2 == 0) mbCam(p, m, 11, 39.5, 4.4);
            if (w == 1140 && b != null) {
                b.stop();
                log("mountain breach: stopped, outcome " + b.outcome);
                com.slop.projectminecraft.abno.mountain.MountainBreach.LOG = false;
                level.setDayTime(6000);
            }
        });
        if (w == 2) mc.options.hideGui = true;
        boolean grabbing = w >= 12 && w < 70 || w >= 66 && w < 250 || w >= 900 && w < 1000 || w >= 254 && w < 330 || w >= 470 && w < 680 || w >= 686 && w < 830 || w >= 1095 && w < 1130;
        if (grabbing && w % 3 == 0) grab(mc, String.format("tour_mountain_breach_%04d", w));
        if (w == 1150) mc.options.hideGui = false;
    }

    static net.minecraft.world.entity.Entity toad, toadCam;
    /** Its animations in the look stop: {anim, ticks} (lengths in BlubberingToad.ANIMS order, tools/toad_anims.py). */
    static final int[][] TOAD_SEGS = {{0, 40}, {1, 40}, {2, 38}, {3, 30}, {4, 26}, {5, 54}, {6, 40}, {7, 40}, {8, 58}, {9, 32}, {10, 34}, {11, 28}, {12, 28},
            {13, 30}, {14, 40}, {15, 22}, {16, 60}};
    static final int TOAD_ANIM0 = 300;
    static final int TOAD_END = TOAD_ANIM0 + java.util.Arrays.stream(TOAD_SEGS).mapToInt(sg -> sg[1]).sum() + 4;
    static BlockPos toadPad;

    /** The Blubbering Toad from every side (a villager beside it for size), close on an eye, at night (its glow), then its eyes broken. */
    static void toadLook(Minecraft mc, MinecraftServer server, int w) {
        // camera stops: tick, angle round it (0 = in front), distance, eye height, broken eyes (bits), night
        double[][] cams = {{16, 0, 15, 3.5, 0, 0}, {36, 40, 15, 5, 0, 0}, {56, 90, 16, 3.5, 0, 0}, {76, 145, 15, 6, 0, 0}, {96, 215, 15, 5, 0, 0},
                {116, 300, 15, 4, 0, 0}, {136, 65, 7.5, 3.6, 0, 0}, {156, 0, 7.5, 2.4, 0, 0}, {176, 40, 15, 5, 0, 1}, {206, 40, 15, 5, 1, 0},
                {236, 320, 15, 5, 3, 1}, {266, 40, 9, 4, 3, 0}};
        String[] names = {"front", "three_quarter", "side", "back", "back_left", "left", "eye_close", "mouth_close", "night", "broken_l", "broken_both_night", "broken_close"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) toadPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 60);
            BlockPos c = toadPad;
            if (c == null) return;
            if (w == 0) {
                level.setDayTime(6000);
                p.setGameMode(GameType.SPECTATOR);
                for (int dx = -20; dx <= 20; dx++) for (int dz = -20; dz <= 20; dz++) {
                    level.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 12; dy++) level.setBlock(c.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                var o = com.slop.projectminecraft.registry.ModEntities.BLUBBERING_TOAD.get().create(level);
                o.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 180, 0);
                o.setYBodyRot(180);
                o.setYHeadRot(180);
                o.setNoAi(true);
                level.addFreshEntity(o);
                toad = o;
                var v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                v.moveTo(c.getX() + 5.5, c.getY(), c.getZ() - 4.5, 180, 0);
                v.setNoAi(true);
                level.addFreshEntity(v);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(c.getX() + 0.5, c.getY(), c.getZ() - 10);
                level.addFreshEntity(cam);
                toadCam = cam;
                p.teleportTo(level, c.getX() + 0.5, c.getY() + 4, c.getZ() - 14, 0, 10);
            }
            for (double[] k : cams) if (w == (int) k[0] - 8 && toadCam != null) {
                double a = Math.toRadians(k[1]), d = k[2];
                double px = c.getX() + 0.5, pz = c.getZ() + 0.5;
                double cx = px + Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                double eye = c.getY() + k[3] - 1.78;
                float pitch = (float) Math.toDegrees(Math.atan2((c.getY() + 2.2) - (eye + 1.78), Math.hypot(px - cx, pz - cz))) * -1;
                toadCam.moveTo(cx, eye, cz, yaw, pitch);
                toadCam.setYHeadRot(yaw);
                level.setDayTime(k[5] > 0 ? 18000 : 6000);
                if (toad instanceof com.slop.projectminecraft.abno.toad.BlubberingToad bt) bt.setBroken((int) k[4]);
                if (k[1] == 40 && k[4] > 0)
                    level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(c).inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
            }
            if (w == TOAD_ANIM0 - 6 && toadCam != null) {
                // the animations: from its left, a little above and back, wide enough to see an eye smash down ~9 blocks ahead
                // (a villager stands there as its target, for the reach)
                level.setDayTime(6000);
                level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(c).inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
                var tv = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                tv.moveTo(c.getX() + 0.5 - 1.2, c.getY(), c.getZ() + 0.5 - 10.0, 0, 0);
                tv.setNoAi(true);
                level.addFreshEntity(tv);
                double a = Math.toRadians(-68), d = 19;
                double px = c.getX() + 0.5, pz = c.getZ() + 0.5 - 4;
                double cx = px + Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                double eye = c.getY() + 6.5 - 1.78;
                float pitch = (float) Math.toDegrees(Math.atan2((c.getY() + 2.0) - (eye + 1.78), Math.hypot(px - cx, pz - cz))) * -1;
                toadCam.moveTo(cx, eye, cz, yaw, pitch);
                toadCam.setYHeadRot(yaw);
            }
            if (w == TOAD_END) {
                if (toad != null) toad.discard();
                if (toadCam != null) toadCam.discard();
                level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(c).inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
                level.setDayTime(6000);
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < TOAD_END) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (toadCam != null && mc.level != null) {
                var cam = mc.level.getEntity(toadCam.getId());
                if (cam != null && mc.getCameraEntity() != cam) mc.setCameraEntity(cam);
            }
        }
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 10) grab(mc, "tour_toad_" + names[i]);
        if (mc.level != null && toad != null && mc.level.getEntity(toad.getId()) instanceof com.slop.projectminecraft.abno.toad.BlubberingToad bt) {
            int t0 = TOAD_ANIM0;
            for (int[] sg : TOAD_SEGS) {
                if (w == t0) {
                    bt.setAnim(sg[0]);
                    bt.setBroken(sg[0] == com.slop.projectminecraft.abno.toad.BlubberingToad.EYE_BREAK_L ? 1 : sg[0] == com.slop.projectminecraft.abno.toad.BlubberingToad.EYE_BREAK_R ? 2 : 0);
                }
                if (w >= t0 && w < t0 + sg[1] && (w - t0) % 2 == 0)
                    grab(mc, String.format("tour_toad_%s_%03d", com.slop.projectminecraft.abno.toad.BlubberingToad.ANIMS[sg[0]], (w - t0) / 2));
                t0 += sg[1];
            }
        }
        if (w == TOAD_END + 1) mc.setCameraEntity(mc.player);
        if (w == TOAD_END + 4) mc.options.hideGui = false;
    }

    static net.minecraft.world.entity.Entity silt, siltCam;
    static BlockPos siltPad;
    /** Its animations in the look stop: {anim, ticks}. */
    static final int[][] SILT_SEGS = {{0, 40}, {1, 28}, {3, 24}, {5, 20}, {6, 24}, {10, 44}, {9, 24}, {14, 80}};
    static final int SILT_ANIM0 = 80;

    /**
     * The Siltcurrent from every side, a villager beside it for size, by day and then by night (its glow); then each animation from
     * the side, a frame every 2 ticks: tour_silt_<anim>_NNN.
     */
    static void siltLook(Minecraft mc, MinecraftServer server, int w) {
        // camera stops: tick, angle round it (0 = in front), distance, eye height
        double[][] cams = {{16, 0, 32, 8}, {28, 45, 32, 10}, {40, 90, 34, 9}, {52, 150, 32, 11}, {64, 200, 32, 9}, {74, 60, 16, 4.5}};
        String[] names = {"front", "three_quarter", "side", "back", "back_left", "close"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) siltPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 70);
            BlockPos c = siltPad;
            if (c == null) return;
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.SPECTATOR);
                for (int dx = -30; dx <= 30; dx++) for (int dz = -30; dz <= 30; dz++) {
                    level.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 26; dy++) level.setBlock(c.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                var o = com.slop.projectminecraft.registry.ModEntities.SILTCURRENT.get().create(level);
                o.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 180, 0);
                o.setYBodyRot(180);
                o.setYHeadRot(180);
                o.setNoAi(true);
                level.addFreshEntity(o);
                silt = o;
                var v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                v.moveTo(c.getX() + 9.5, c.getY(), c.getZ() - 6.5, 180, 0);
                v.setNoAi(true);
                level.addFreshEntity(v);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(c.getX() + 0.5, c.getY(), c.getZ() - 10);
                level.addFreshEntity(cam);
                siltCam = cam;
                p.teleportTo(level, c.getX() + 0.5, c.getY() + 4, c.getZ() - 14, 0, 10);
            }
            if (w == SILT_ANIM0 - 8) level.setDayTime(6000);
            for (double[] k : cams) if (w == (int) k[0] - 4 && siltCam != null) {
                double a = Math.toRadians(k[1]), d = k[2];
                double px = c.getX() + 0.5, pz = c.getZ() + 0.5 + 2.0;
                double cx = px + Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                double eye = c.getY() + k[3] - 1.78;
                float pitch = (float) Math.toDegrees(Math.atan2((c.getY() + 7.5) - (eye + 1.78), Math.hypot(px - cx, pz - cz))) * -1;
                siltCam.moveTo(cx, eye, cz, yaw, pitch);
                siltCam.setYHeadRot(yaw);
            }
            if (w == SILT_ANIM0 - 6 && siltCam != null) {
                level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(c).inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
                double a = Math.toRadians(-80), d = 30;
                double px = c.getX() + 0.5, pz = c.getZ() + 2.5;
                double cx = px + Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                double eye = c.getY() + 10.0 - 1.78;
                float pitch = (float) Math.toDegrees(Math.atan2((c.getY() + 8.0) - (eye + 1.78), Math.hypot(px - cx, pz - cz))) * -1;
                siltCam.moveTo(cx, eye, cz, yaw, pitch);
                siltCam.setYHeadRot(yaw);
            }
            int end = SILT_ANIM0;
            for (int[] sg : SILT_SEGS) end += sg[1];
            if (w == end - 14 && siltCam != null) {
                // its egg up close
                double cx = c.getX() + 0.5 + 9, cz = c.getZ() + 0.5 - 9, px = c.getX() + 0.5, pz = c.getZ() + 0.5;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                siltCam.moveTo(cx, c.getY() + 3.5 - 1.78, cz, yaw, 14);
                siltCam.setYHeadRot(yaw);
            }
            if (w == end + 4) {
                if (silt != null) silt.discard();
                if (siltCam != null) siltCam.discard();
                p.setGameMode(GameType.CREATIVE);
            }
        });
        int end = SILT_ANIM0;
        for (int[] sg : SILT_SEGS) end += sg[1];
        if (w >= 4 && w < end + 4) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (siltCam != null && mc.level != null) {
                var cam = mc.level.getEntity(siltCam.getId());
                if (cam != null && mc.getCameraEntity() != cam) mc.setCameraEntity(cam);
            }
        }
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_silt_" + names[i]);
        if (mc.level != null && silt != null && mc.level.getEntity(silt.getId()) instanceof com.slop.projectminecraft.abno.siltcurrent.Siltcurrent s) {
            int t0 = SILT_ANIM0;
            for (int[] sg : SILT_SEGS) {
                if (w == t0) s.setAnim(sg[0]);
                if (w >= t0 && w < t0 + sg[1] && (w - t0) % 2 == 0)
                    grab(mc, String.format("tour_silt_%s_%03d", com.slop.projectminecraft.abno.siltcurrent.Siltcurrent.ANIMS[sg[0]], (w - t0) / 2));
                t0 += sg[1];
            }
            if (w < SILT_ANIM0 && w % 20 == 0 && s.anim() != 0) s.setAnim(0);
        }
        if (w == end - 4) grab(mc, "tour_silt_egg");
        if (w == end + 3) mc.setCameraEntity(mc.player);
        if (w == end + 6) mc.options.hideGui = false;
    }

    static com.slop.projectminecraft.toad.ToadCavePiece toadFPiece;
    static int toadFStep, toadWeights;
    static volatile int toadSit = -1;
    static volatile int toadFServer;

    /**
     * The toad's fight, smoke-tested in a fresh cave: first "sit and wait" (you, crouched and empty-handed beside it asleep: it
     * offers its eyeball); then three tagged golems wake it and it runs its cycle (Eyeball Weight lands once, then a clash is forced
     * in the next wind-up), both eyes broken by forced hits (the reel, the cry check failed once, then passed), and a forced kill
     * into its egg (the grave saved). Lockstep with the server like silt_fight.
     */
    static void toadFightStop(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        if (w == 0) {
            toadFStep = 0;
            toadFServer = -1;
            toadWeights = 0;
            toadSit = -1;
        }
        if (toadFStep > 1900 || toadFServer < toadFStep - 1) return;
        int step = toadFStep++;
        toadFightStep(mc, server, step);
        onServer(server, p -> toadFServer = step);
    }

    static com.slop.projectminecraft.abno.toad.BlubberingToad toadBoss(ServerLevel level) {
        if (toadFPiece == null) return null;
        var l = level.getEntitiesOfClass(com.slop.projectminecraft.abno.toad.BlubberingToad.class, new net.minecraft.world.phys.AABB(toadFPiece.centre()).inflate(40, 30, 40));
        return l.isEmpty() ? null : l.get(0);
    }

    static void toadFightStep(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                p.setGameMode(GameType.SPECTATOR);
                level.setDayTime(6000);
                toadFPiece = null;
                for (int[] o : new int[][]{{900, -700}, {-900, 700}, {1600, 300}, {-400, -1500}}) {
                    if (toadFPiece != null) break;
                    var f1 = level.findClosestBiome3d(h -> h.is(net.minecraft.world.level.biome.Biomes.PLAINS), p.blockPosition().offset(o[0], 0, o[1]), 6400, 32, 64);
                    BlockPos at = f1 == null ? p.blockPosition().offset(o[0], 0, o[1]) : f1.getFirst();
                    for (int k = 0; k < 36 && toadFPiece == null; k++)
                        toadFPiece = com.slop.projectminecraft.toad.ToadServer.place(level, at.offset((k % 6) * 128, 0, (k / 6) * 128).atY(level.getSeaLevel() + 1));
                }
                if (toadFPiece == null) {
                    com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad fight: no cave");
                    return;
                }
                com.slop.projectminecraft.abno.toad.BlubberingToad.sleeping(level, toadFPiece.centre());
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad fight cave at {}", toadFPiece.centre().toShortString());
            }
            var pc = toadFPiece;
            if (pc == null) return;
            Vec3 c = Vec3.atBottomCenterOf(pc.centre());
            var boss = toadBoss(level);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 400, 0, false, false));
            // sit and wait: you beside it, crouched, empty-handed
            // (its entity shows once the cave's chunks are loaded round the camera)
            if (w >= 30 && toadSit < 0 && boss != null) {
                toadSit = w;
                p.setGameMode(GameType.SURVIVAL);
                p.getInventory().clearContent();
                p.getPersistentData().remove("projectminecraft.toad_gifted");
                Vec3 side = boss.position().add(boss.getLookAngle().multiply(1, 0, 1).normalize().scale(5.5));
                p.teleportTo(side.x, c.y, side.z);
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad sit and wait: player at {}", p.blockPosition().toShortString());
            }
            if (toadSit >= 0 && w < toadSit + 300 && boss != null) {
                Vec3 side = boss.position().add(new Vec3(-net.minecraft.util.Mth.sin(boss.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD), 0, net.minecraft.util.Mth.cos(boss.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD)).scale(5.5));
                p.connection.teleport(side.x, c.y, side.z, boss.getYRot() + 180, 15);
            }
            if (toadSit >= 0 && w == toadSit + 300) {
                int eyes = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(20),
                        it -> it.getItem().is(com.slop.projectminecraft.abno.toad.ToadItems.MELTED_EYEBALL.get())).size()
                        + p.getInventory().countItem(com.slop.projectminecraft.abno.toad.ToadItems.MELTED_EYEBALL.get());
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad sit and wait: eyeballs offered {}, gifted flag {}", eyes, p.getPersistentData().getBoolean("projectminecraft.toad_gifted"));
                p.getInventory().clearContent();
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(20)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.SPECTATOR);
            }
            if (toadSit >= 0 && w == Math.max(360, toadSit + 320)) {
                double[][] at = {{-5, -9}, {-10, -3}, {3, -10}};
                for (double[] a : at) {
                    var g = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(level);
                    g.moveTo(c.x + a[0], c.y + 0.5, c.z + a[1], 0, 0);
                    g.setNoAi(true);
                    g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
                    g.setHealth(1000);
                    g.addTag(com.slop.projectminecraft.abno.toad.ToadFight.TARGET_TAG);
                    level.addFreshEntity(g);
                }
            }
            if (w >= 350) {
                // side on to it, the golems ahead of it (its slams and lashes cross the frame)
                Vec3 d = new Vec3(-4, 0, -7.3).normalize(), side = new Vec3(-d.z, 0, d.x);
                look(p, c.add(d.scale(3.5)).add(side.scale(12)).add(0, 4.5, 0), c.add(d.scale(4)).add(0, 1.6, 0));
            } else if (w >= 2 && toadSit < 0) look(p, c.add(-10, 5, -8), c.add(0, 2, 0));
            if (boss != null && w >= 380 && w < 1050) {
                // Eyeball Weight: the first lands; in the next one's wind-up it's hit hard (a clash)
                if (boss.anim() == com.slop.projectminecraft.abno.toad.BlubberingToad.EYEBALL_WEIGHT && boss.animTicks() == 1) {
                    toadWeights++;
                    com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad Eyeball Weight #{}", toadWeights);
                }
                if (toadWeights >= 2 && boss.anim() == com.slop.projectminecraft.abno.toad.BlubberingToad.EYEBALL_WEIGHT && boss.animTicks() == 20)
                    toadHit(level, boss, -1, 30);
            }
            if (boss != null && w >= 1050 && w < 1090 && w % 10 == 0) toadHit(level, boss, 0, 30);   // its left eye
            if (boss != null && w >= 1250 && w < 1290 && w % 10 == 0) toadHit(level, boss, 1, 30);   // its right eye: the cry check comes (and fails)
            if (boss != null && w == 1480) boss.fight.forceWail(level);
            if (boss != null && w >= 1500 && w < 1540 && w % 10 == 0) toadHit(level, boss, -1, 15);  // ... and is stopped
            if (boss != null && w == 1760) {
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad forced kill (hp {})", (int) boss.getHealth());
                boss.setHealth(1);
                boss.hurt(level.damageSources().genericKill(), 1000);
            }
            if (w == 1885) {
                boolean egg = false;
                for (BlockPos b : BlockPos.betweenClosed(pc.centre().offset(-20, -3, -20), pc.centre().offset(20, 8, 20)))
                    if (level.getBlockState(b).is(com.slop.projectminecraft.toad.ToadBlocks.EGG.get())) egg = true;
                int drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(30)).size();
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad egg in the cave: {}, boss gone: {}, drops {}", egg, toadBoss(level) == null, drops);
            }
            if (w == 1900) {
                level.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, new net.minecraft.world.phys.AABB(c, c).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.CREATIVE);
            }
        });
        int sit = toadSit;
        mc.options.keyShift.setDown(sit >= 0 && w > sit + 2 && w < sit + 298);
        if (w == 360) mc.options.gamma().set(1.0);
        if (w >= 4 && w < 1900) {
            mc.options.hideGui = true;
            mc.options.setCameraType(sit >= 0 && w < sit + 300 ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        }
        if (w == 1900) mc.options.gamma().set(0.5);
        if (w == 20) grab(mc, "tour_toad_fight_asleep");
        if (sit >= 0 && (w == sit + 120 || w == sit + 240 || w == sit + 285)) grab(mc, "tour_toad_fight_sit_" + (w - sit));
        if (w >= 370 && w < 1050 && w % 4 == 0) grab(mc, String.format("tour_toad_fight_a%04d", w));
        if (w >= 1050 && w < 1760 && w % 10 == 0) grab(mc, String.format("tour_toad_fight_b%04d", w));
        if (w >= 1810 && w < 1860) grab(mc, String.format("tour_toad_fight_death%04d", w));
        if (w == 1902) mc.options.hideGui = false;
    }

    /** A forced blow on the toad from one of the golems: {@code part} 0 / 1 its left / right eye, -1 its body. */
    static void toadHit(ServerLevel level, com.slop.projectminecraft.abno.toad.BlubberingToad boss, int part, float dmg) {
        var g = level.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, boss.getBoundingBox().inflate(30)).stream().findFirst().orElse(null);
        if (g == null) return;
        boss.invulnerableTime = 0;
        boolean took = part < 0 ? boss.hurt(level.damageSources().mobAttack(g), dmg) : boss.getParts()[part].hurt(level.damageSources().mobAttack(g), dmg);
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad hit {} for {}: {} (hp {}, broken {})", part < 0 ? "body" : part == 0 ? "left eye" : "right eye", (int) dmg, took,
                (int) boss.getHealth(), boss.broken());
    }

    static com.slop.projectminecraft.toad.ToadCavePiece toadCavePiece, toadNatural;
    static int toadCStep;
    static volatile int toadCServer;

    /**
     * The toad's cave: carved under plains, seen from the air (the hole and its resin rim), down the tunnel, from its mouth across
     * the dome (as the battle map), round the dome, the toad asleep in the middle, left behind (the gloom off); then a natural
     * one placed the way world generation would (/place structure) and looked into. Lockstep with the server like silt_island.
     */
    static void toadCave(Minecraft mc, MinecraftServer server, int w) {
        if (w == 0) {
            toadCStep = 0;
            toadCServer = -1;
        }
        if (toadCStep > 1200 || toadCServer < toadCStep - 1) return;
        int step = toadCStep++;
        toadCaveStep(mc, server, step);
        onServer(server, p -> toadCServer = step);
    }

    static void toadCaveStep(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                p.setGameMode(GameType.SPECTATOR);
                level.setDayTime(6000);
                // well away from the other stops' platforms (they'd read as the ground)
                var f1 = level.findClosestBiome3d(h -> h.is(net.minecraft.world.level.biome.Biomes.PLAINS), p.blockPosition().offset(900, 0, -700), 6400, 32, 64);
                BlockPos at = f1 == null ? p.blockPosition().offset(900, 0, -700) : f1.getFirst();
                for (int k = 0; k < 36 && toadCavePiece == null; k++)   // a 6x6 grid: plenty of plains are cut by rivers
                    toadCavePiece = com.slop.projectminecraft.toad.ToadServer.place(level, at.offset((k % 6) * 128, 0, (k / 6) * 128).atY(level.getSeaLevel() + 1));
                if (toadCavePiece == null) {
                    com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad cave: no land would hold it near {}", at.toShortString());
                    return;
                }
                var t = com.slop.projectminecraft.abno.toad.BlubberingToad.sleeping(level, toadCavePiece.centre());
                if (t != null) t.setNoAi(true);
                toad = t;
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad cave at {}, tunnel out at {}", toadCavePiece.centre().toShortString(),
                        toadCavePiece.entrance().toShortString());
            }
            var pc = toadCavePiece;
            if (pc == null) return;
            Vec3 c = Vec3.atBottomCenterOf(pc.centre());
            Vec3 ent = Vec3.atBottomCenterOf(pc.entrance());
            Vec3 mouth = pc.tunnel(0.04f), inT = pc.tunnel(0.12f), out = pc.tunnel(0.8f), down = pc.tunnel(0.55f);
            Vec3 dir = mouth.subtract(c).normalize();
            if (w >= 2 && w < 90) look(p, ent.add(-9, 10, -9), ent.add(0, -2, 0));                     // the hole in the ground
            if (w >= 90 && w < 170) look(p, out.add(0, 2.2, 0), down.add(0, 1.6, 0));                  // down the tunnel
            if (w >= 170 && w < 260) look(p, c.add(dir.scale(com.slop.projectminecraft.toad.ToadCavePiece.RW - 10)).add(0, 4, 0), c.add(0, 1.5, 0)); // just in from the mouth, across the dome
            if (w >= 260 && w < 340) look(p, c.subtract(dir.scale(16)).add(0, 5, 0), mouth.add(0, 2.5, 0)); // back at the lit mouth
            if (w >= 340 && w < 420) look(p, c.add(dir.z * 16, 7, -dir.x * 16), c.subtract(dir.z * 12, -1, -dir.x * 12)); // across, side on
            if (w >= 420 && w < 500) look(p, c.add(dir.x * 7 + dir.z * 5, 3.5, dir.z * 7 - dir.x * 5), c.add(0, 2.5, 0)); // the toad, close
            if (w >= 500 && w < 580) look(p, c.add(0, 18, 0), c.add(0.1, 0, 0.1));                      // from the ceiling down
            if (w >= 580 && w < 660) look(p, ent.add(-24, 18, -24), ent);                              // left behind: off
            if (w == 660) {
                // the tour world is made without structures: one placed the way world generation would (/place structure)
                BlockPos spot = pc.centre();
                int res = 0;
                // some spots won't hold one (a river in reach, too steep a climb): worldgen would skip them too, so try further on
                for (int k = 0; k < 64 && res <= 0; k++) {
                    spot = pc.centre().offset(400 + (k % 8) * 128, 0, (k / 8) * 128);
                    // laid out first on the terrain noise (as worldgen does, no chunks loaded): only a spot that holds one is loaded and placed
                    var st0 = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(com.slop.projectminecraft.ProjectMinecraft.id("toad_cave"));
                    var gen0 = level.getChunkSource().getGenerator();
                    var ss0 = st0.generate(level.registryAccess(), gen0, gen0.getBiomeSource(), level.getChunkSource().randomState(), level.getStructureManager(),
                            level.getSeed(), new net.minecraft.world.level.ChunkPos(spot), 0, level, b -> true);
                    if (!ss0.isValid()) continue;
                    var bb = ss0.getBoundingBox();
                    for (int cx = bb.minX() >> 4; cx <= bb.maxX() >> 4; cx++)
                        for (int cz = bb.minZ() >> 4; cz <= bb.maxZ() >> 4; cz++) level.getChunk(cx, cz);
                    try {
                        res = server.getCommands().getDispatcher().execute("place structure projectminecraft:toad_cave "
                                + spot.getX() + " 64 " + spot.getZ(), server.createCommandSourceStack().withSuppressedOutput());
                    } catch (Exception ex) {
                        com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad place structure at {}: {}", spot.toShortString(), ex.getMessage());
                        res = 0;
                    }
                }
                toadNatural = null;
                if (res > 0) {
                    // /place structure keeps no start in the chunk: lay the same one out again (same seed and chunk, so the same piece)
                    var st = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(com.slop.projectminecraft.ProjectMinecraft.id("toad_cave"));
                    var gen = level.getChunkSource().getGenerator();
                    var ss = st.generate(level.registryAccess(), gen, gen.getBiomeSource(), level.getChunkSource().randomState(), level.getStructureManager(),
                            level.getSeed(), new net.minecraft.world.level.ChunkPos(spot), 0, level, b -> true);
                    if (ss.isValid())
                        for (var piece : ss.getPieces()) if (piece instanceof com.slop.projectminecraft.toad.ToadCavePiece tc) toadNatural = tc;
                }
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] toad natural cave via worldgen near {}: {} {}", spot.toShortString(), res > 0 ? "placed" : "refused",
                        toadNatural == null ? "(piece not found)" : "at " + toadNatural.centre().toShortString());
            }
            if (toadNatural != null) {
                Vec3 nc = Vec3.atBottomCenterOf(toadNatural.centre()), ne = Vec3.atBottomCenterOf(toadNatural.entrance());
                if (w >= 662 && w < 760) look(p, ne.add(-10, 12, -10), ne.add(0, -2, 0));
                if (w >= 760 && w < 860) look(p, toadNatural.tunnel(0.1f).add(0, 2.4, 0), nc.add(0, 2, 0));
            }
            if (w == 862) {
                if (toad != null) toad.discard();
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < 862) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (w == 86) grab(mc, "tour_toadcave_hole");
        if (w == 166) grab(mc, "tour_toadcave_tunnel");
        if (w == 250) grab(mc, "tour_toadcave_dome");
        if (w == 252) mc.options.gamma().set(1.0);
        if (w == 256) grab(mc, "tour_toadcave_dome_bright");
        if (w == 258) mc.options.gamma().set(0.5);
        if (w == 336) grab(mc, "tour_toadcave_mouth");
        if (w == 416) grab(mc, "tour_toadcave_side");
        if (w == 496) grab(mc, "tour_toadcave_toad");
        if (w == 576) grab(mc, "tour_toadcave_above");
        if (w == 656) grab(mc, "tour_toadcave_left");
        if (w == 756) grab(mc, "tour_toadcave_natural_hole");
        if (w == 856) grab(mc, "tour_toadcave_natural_dome");
        if (w == 864) mc.options.hideGui = false;
    }

    static BlockPos siltReef, siltNatural;

    /** Open sea: a spot near {@code from} with ocean on every side for {@code r} blocks (the biomes, no chunks generated). */
    static BlockPos openSea(ServerLevel level, BlockPos from, int r) {
        for (int ring = 0; ring <= 24; ring++)
            for (int i = 0; i < Math.max(1, ring * 8); i++) {
                double a = i / (double) Math.max(1, ring * 8) * Math.PI * 2;
                BlockPos c = from.offset((int) (Math.cos(a) * ring * 48), 0, (int) (Math.sin(a) * ring * 48)).atY(level.getSeaLevel() - 8);
                boolean ok = true;
                for (int d = 0; d <= r && ok; d += r / 3)
                    for (int k = 0; k < 8 && ok; k++) {
                        double b = k * Math.PI / 4;
                        if (!level.getBiome(c.offset((int) (Math.cos(b) * d), 0, (int) (Math.sin(b) * d))).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) ok = false;
                    }
                if (ok) return c.atY(level.getSeaLevel());
            }
        return from;
    }

    /** The reef: raised out of open sea, seen from the air (outside, then inside the abyss), on the ground, at night,
     *  left behind (the atmosphere off again), and a naturally generated one found and flown over. */
    static int siltStep;
    static volatile int siltServerStep;

    /**
     * Steps in lockstep with the server: raising the reef and flying out to far cameras makes the server generate chunks for
     * seconds at a time, so the next step (and its screenshot) waits until the server has done the one before.
     */
    static void siltIsland(Minecraft mc, MinecraftServer server, int w) {
        if (w == 0) {
            siltStep = 0;
            siltServerStep = -1;
        }
        if (siltStep > 900 || siltServerStep < siltStep - 1) return;
        int step = siltStep++;
        siltIslandStep(mc, server, step);
        onServer(server, p -> siltServerStep = step);
    }

    static void siltIslandStep(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                p.setGameMode(GameType.SPECTATOR);
                level.setDayTime(6000);
                var found = level.findClosestBiome3d(h -> h.is(net.minecraft.tags.BiomeTags.IS_DEEP_OCEAN), p.blockPosition(), 6400, 32, 64);
                BlockPos at = openSea(level, found == null ? p.blockPosition() : found.getFirst(), 150);
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] silt open sea at {} ({})", at.toShortString(), level.getBiome(at).getRegisteredName());
                siltReef = com.slop.projectminecraft.siltcurrent.SiltServer.place(level, at);
                BlockPos c = siltReef;
                var o = com.slop.projectminecraft.registry.ModEntities.SILTCURRENT.get().create(level);
                o.moveTo(c.getX() + 0.5, c.getY() + 4, c.getZ() + 0.5, 30, 0);
                o.setYBodyRot(30);
                o.setNoAi(true);
                level.addFreshEntity(o);
                o.setAnim(com.slop.projectminecraft.abno.siltcurrent.Siltcurrent.SUBMERGED);
                silt = o;
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] silt reef raised at {}", c.toShortString());
            }
            BlockPos c = siltReef;
            if (c == null) return;
            Vec3 m = Vec3.atBottomCenterOf(c);
            if (w >= 2 && w < 100) look(p, m.add(-72, 40, -72), m.add(0, 2, 0));         // far out: the abyss is off
            if (w >= 100 && w < 220) look(p, m.add(-40, 40, -34), m.add(0, 3, 0));       // over it: on
            if (w >= 220 && w < 300) look(p, m.add(-20, 5.6, -4), m.add(18, 5, 4));      // across the arena
            if (w >= 300 && w < 400) look(p, m.add(28, 7, 10), m.add(-8, 5, -3));        // from the ring, the shafts swaying
            if (w >= 400 && w < 460) look(p, m.add(4, 6.5, -30), m.add(-2, 5, 8));
            if (w >= 460 && w < 520) look(p, m.add(-38, 2.6, 16), m.add(0, 5, 0));       // from the shore
            if (w == 520) level.setDayTime(18000);
            if (w >= 520 && w < 590) look(p, m.add(-32, 24, -26), m.add(0, 3, 0));       // at night
            if (w == 590) level.setDayTime(6000);
            if (w >= 590 && w < 680) look(p, m.add(-80, 44, -70), m.add(0, 2, 0));       // left behind: off again
            if (w == 680) {
                // the tour world is made without structures, so the natural one is raised the way world generation would
                // (vanilla /place structure: its spot checks, then the piece on the generated terrain)
                BlockPos spot = openSea(level, c.offset(420, 0, 0), 120);
                for (int cx = (spot.getX() - 64) >> 4; cx <= (spot.getX() + 64) >> 4; cx++)
                    for (int cz = (spot.getZ() - 64) >> 4; cz <= (spot.getZ() + 64) >> 4; cz++) level.getChunk(cx, cz);
                int res;
                try {
                    res = server.getCommands().getDispatcher().execute("place structure projectminecraft:siltcurrent_reef "
                            + spot.getX() + " " + spot.getY() + " " + spot.getZ(), server.createCommandSourceStack().withSuppressedOutput());
                } catch (Exception ex) {
                    com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] silt place structure: {}", ex.getMessage());
                    res = 0;
                }
                siltNatural = res > 0 ? spot : null;
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] silt natural reef via worldgen at {}: {}", spot.toShortString(), res > 0 ? "placed" : "refused");
            }
            if (siltNatural != null && w >= 682 && w < 890) {
                Vec3 n = Vec3.atBottomCenterOf(siltNatural.atY(level.getSeaLevel()));
                look(p, n.add(-60, 50, -50), n.add(0, 2, 0));
            }
            if (w == 892) {
                if (silt != null) silt.discard();
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < 892) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (w == 96) grab(mc, "tour_silt_isle_air_far");
        if (w == 216) grab(mc, "tour_silt_isle_air");
        if (w == 296) grab(mc, "tour_silt_isle_arena");
        if (w >= 340 && w < 396 && w % 2 == 0) grab(mc, String.format("tour_silt_isle_sway_%03d", (w - 340) / 2));
        if (w == 456) grab(mc, "tour_silt_isle_ring");
        if (w == 516) grab(mc, "tour_silt_isle_shore");
        if (w == 586) grab(mc, "tour_silt_isle_night");
        if (w == 676) grab(mc, "tour_silt_isle_left");
        if (w == 820 || w == 886) grab(mc, "tour_silt_isle_natural_" + w);
        if (w == 894) mc.options.hideGui = false;
    }

    static int siltFStep;
    static volatile int siltFServer;

    /** The fight, smoke-tested: a reef in open sea, three tagged golems in its arena, its moves logged, its tubes broken by
     *  forced hits, then a forced kill into its egg (and the grave saved). Lockstep with the server like silt_island. */
    static void siltFightStop(Minecraft mc, MinecraftServer server, int w) {
        if (w == 0) {
            siltFStep = 0;
            siltFServer = -1;
        }
        if (siltFStep > 1500 || siltFServer < siltFStep - 1) return;
        int step = siltFStep++;
        siltFightStep(mc, server, step);
        onServer(server, p -> siltFServer = step);
    }

    static com.slop.projectminecraft.abno.siltcurrent.Siltcurrent siltBoss(ServerLevel level) {
        if (siltReef == null) return null;
        var l = level.getEntitiesOfClass(com.slop.projectminecraft.abno.siltcurrent.Siltcurrent.class, new net.minecraft.world.phys.AABB(siltReef).inflate(40, 30, 40));
        return l.isEmpty() ? null : l.get(0);
    }

    static void siltFightStep(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                p.setGameMode(GameType.SPECTATOR);
                level.setDayTime(6000);
                var found = level.findClosestBiome3d(h -> h.is(net.minecraft.tags.BiomeTags.IS_DEEP_OCEAN), p.blockPosition(), 6400, 32, 64);
                BlockPos at = openSea(level, found == null ? p.blockPosition() : found.getFirst(), 150);
                siltReef = com.slop.projectminecraft.siltcurrent.SiltServer.place(level, at);
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] silt fight reef at {}", siltReef.toShortString());
            }
            BlockPos c = siltReef;
            if (c == null) return;
            Vec3 m = Vec3.atBottomCenterOf(c.above(4));
            if (w >= 2) look(p, m.add(-26, 16, -22), m.add(0, 2, 0));
            var boss = siltBoss(level);
            if (w == 160) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] silt asleep on the reef: {}", boss != null);
            if (w == 170) {
                for (int i = 0; i < 3; i++) {
                    var g = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(level);
                    double a = i * Math.PI * 2 / 3;
                    g.moveTo(m.x + Math.cos(a) * 9, m.y, m.z + Math.sin(a) * 9, 0, 0);
                    g.setNoAi(true);
                    g.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
                    g.setHealth(1000);
                    g.addTag(com.slop.projectminecraft.abno.siltcurrent.SiltFight.TARGET_TAG);
                    level.addFreshEntity(g);
                }
            }
            // its tubes broken by hits while it's under (the golems' blows, forced)
            if (boss != null && w >= 700 && w <= 760 && w % 10 == 0) {
                var g = level.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, new net.minecraft.world.phys.AABB(c).inflate(30)).stream().findFirst().orElse(null);
                if (g != null) {
                    boss.invulnerableTime = 0;
                    boolean took = boss.hurt(level.damageSources().mobAttack(g), 30);
                    com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] silt hit for 30: body took it {} (hp {})", took, (int) boss.getHealth());
                }
            }
            if (boss != null && w == 1300) {
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] silt forced kill");
                boss.setHealth(1);
                boss.hurt(level.damageSources().genericKill(), 1000);
            }
            if (w == 1420) {
                boolean egg = false;
                for (BlockPos b : BlockPos.betweenClosed(c.offset(-20, 0, -20), c.offset(20, 12, 20)))
                    if (level.getBlockState(b).is(com.slop.projectminecraft.siltcurrent.SiltBlocks.EGG.get())) egg = true;
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] silt egg on the arena: {}, boss gone: {}", egg, siltBoss(level) == null);
            }
            if (w == 1490) {
                level.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, new net.minecraft.world.phys.AABB(c).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < 1490) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (w == 150) grab(mc, "tour_silt_fight_asleep");
        if (w >= 200 && w < 1300 && w % 50 == 0) grab(mc, String.format("tour_silt_fight_%04d", w));
        if (w == 1340 || w == 1400 || w == 1440) grab(mc, "tour_silt_fight_death_" + w);
        if (w == 1492) mc.options.hideGui = false;
    }

    /** The ability key, end to end: the One Sin set and its crown worn, the mace in hand, B pressed for real (the key
     *  mapping held down a few ticks): the client must see the gift and send Confession, which costs three hearts. */
    static void bKey(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            if (w == 0) {
                p.setGameMode(GameType.SURVIVAL);
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.onesin.OneSinItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.onesin.OneSinItems.TROUSERS.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.onesin.OneSinItems.MACE.get()));
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.onesin.OneSinItems.CROWN.get()));
                p.setHealth(p.getMaxHealth());
            }
            if (w == 60) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] b_key health before: {}", p.getHealth());
            if (w == 120) {
                var pen = p.getEffect(com.slop.projectminecraft.abno.onesin.OneSinBlocks.PENITENCE);
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] b_key after: health {}, Penitence {} ({})", p.getHealth(),
                        pen == null ? "none" : pen.getAmplifier() + 1, pen != null ? "Confession fired" : "nothing happened");
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w == 50 && mc.player != null)
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] b_key client sees resonance: {}", com.slop.projectminecraft.abno.onesin.OneSinGear.resonating(mc.player));
        if (w == 70) com.slop.projectminecraft.client.arsenal.GloveClient.WHEEL_KEY.setDown(true);
        if (w == 72) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[tour] b_key held: isDown {}, screen {}, paused {}",
                com.slop.projectminecraft.client.arsenal.GloveClient.WHEEL_KEY.isDown(), mc.screen, mc.isPaused());
        if (w == 76) com.slop.projectminecraft.client.arsenal.GloveClient.WHEEL_KEY.setDown(false);
    }

    static BlockPos termPos;

    /** The terminal makes every display and egg (and the machine only the gear and weapons): both screens shown, then all six
     *  displays extracted at the terminal and counted. */
    static void terminalList(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (w == 0) {
                p.setGameMode(GameType.SPECTATOR);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                pe.add(server, 3000 - pe.amount());
                for (String a : new String[]{"freischutz", "fluchschutze", "dreaming", "onesin", "scorched", "mountain"}) {
                    if (pe.works(a) < 14) pe.addWorks(a, 14 - pe.works(a));
                    pe.markBeaten(a);
                }
                p.getInventory().clearContent();
                for (String[] it : new String[][]{{"dream_bubble", "1"}, {"melted_face", "2"}, {"crown_thorn", "1"}, {"burnt_match", "2"}, {"crimson_flame_wisp", "1"}, {"magic_bullet_shell", "1"}})
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ProjectMinecraft.id(it[0])), Integer.parseInt(it[1])));
                termPos = null;
                var box = piece.getBoundingBox();
                for (BlockPos b : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
                    if (level.getBlockState(b).is(com.slop.projectminecraft.ruins.LCorpBlocks.EXTRACTION_TERMINAL.get())) {
                        termPos = b.immutable();
                        break;
                    }
                log("terminal at " + termPos + ", terminal recipes " + com.slop.projectminecraft.abno.ExtractionRecipes.terminal().size()
                        + ", machine recipes " + com.slop.projectminecraft.abno.ExtractionRecipes.machine().size());
                for (var r : com.slop.projectminecraft.abno.ExtractionRecipes.terminal()) log("  terminal makes " + r.result().getItem());
            }
            if (termPos == null) return;
            if (w == 10) look(p, Vec3.atCenterOf(termPos).add(0, 1.2, 2.5), Vec3.atCenterOf(termPos));
            if (w == 30) com.slop.projectminecraft.abno.Extraction.send(p, termPos, true);
            if (w == 70) {
                int n = com.slop.projectminecraft.abno.ExtractionRecipes.terminal().size();
                for (int i = 0; i < n; i++) com.slop.projectminecraft.abno.Extraction.buy(p, termPos, i);
                int got = 0;
                for (var st : p.getInventory().items) if (!st.isEmpty() && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().endsWith("_display")) got += st.getCount();
                log("extracted at the terminal: " + got + " displays/eggs of " + n + ", PE left " + pe.amount());
            }
            if (w == 110) {
                p.closeContainer();
                var be = extractor(level);
                if (be != null) be.sendState(p, true);
            }
            if (w == 200) p.setGameMode(GameType.CREATIVE);
        });
        if (w == 60) grab(mc, "tour_terminal_list");
        if (w == 96) grab(mc, "tour_terminal_after");
        if (w == 106) mc.setScreen(null);
        if (w == 150) grab(mc, "tour_machine_list");
        if (w == 190) mc.setScreen(null);
    }

    static BlockPos dashPad;
    static Vec3 dashFrom;

    /** Ecstasy's dash, three times on a flat pad facing east: standing, walking (W held), and across a slab ledge. Each logs
     *  how far it went (5 blocks of push and a glide), that you still face east, and the Rainbow Sea along the lane. */
    static void ecstasyDash(Minecraft mc, MinecraftServer server, int w) {
        int[] at = {40, 150, 260};
        int[] lane = {0, -3, 3};
        String[] what = {"standing", "walking", "over a slab"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                dashPad = new BlockPos(p.blockPosition().getX(), 210, p.blockPosition().getZ());
                for (int dx = -4; dx <= 16; dx++) for (int dz = -5; dz <= 5; dz++) {
                    level.setBlock(dashPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 4; dy++) level.setBlock(dashPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                for (int dx = 2; dx <= 16; dx++) level.setBlock(dashPad.offset(dx, 0, 3), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState(), 3);
                p.setGameMode(GameType.SURVIVAL);
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.TROUSERS.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.WEAPON.get()));
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.GIFT.get()));
            }
            BlockPos c = dashPad;
            if (c == null) return;
            for (int k = 0; k < 3; k++) {
                if (w == at[k] - 20) p.teleportTo(level, c.getX() + 0.5, c.getY(), c.getZ() + 0.5 + lane[k], -90f, 0f);   // facing east (+x)
                if (w == at[k]) {
                    dashFrom = p.position();
                    com.slop.projectminecraft.abno.dreaming.DreamingGear.dash(p);
                }
                if (w == at[k] + 40) {
                    int sea = 0;
                    StringBuilder where = new StringBuilder();
                    for (int dx = -1; dx <= 9; dx++) {
                        BlockPos q = c.offset(dx, 0, lane[k]);
                        boolean here = level.getBlockState(q).is(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.RAINBOW_SEA.get())
                                || level.getBlockState(q.above()).is(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.RAINBOW_SEA.get());
                        if (here) sea++;
                        where.append(here ? "#" : ".");
                    }
                    log(String.format("dash %s: went %.2f blocks east (%.2f sideways), yaw %.0f, sea x-1..9 %s (%d)", what[k],
                            p.getX() - dashFrom.x, p.getZ() - dashFrom.z, p.getYRot(), where, sea));
                }
            }
            if (w == 330) p.setGameMode(GameType.CREATIVE);
        });
        // the walking run: W held from before the dash until after
        if (w == at[1] - 8) net.minecraft.client.KeyMapping.set(mc.options.keyUp.getKey(), true);
        if (w == at[1] + 14) net.minecraft.client.KeyMapping.set(mc.options.keyUp.getKey(), false);
        if (w == at[0] + 3) grab(mc, "tour_ecstasy_dash_mid");
    }

    /** Blind Obsession, to look at: the uniform, cap, anchor and tubes from all round (by day, then lit at full Charge by
     *  night), the display, the anchor in hand, a throw on its chain into a wall, and the icons. */
    static void siltGear(Minecraft mc, MinecraftServer server, int w) {
        // camera stops: tick, angle round you (0 = in front), distance, height above the eyes' level
        double[][] cams = {{16, 0, 2.8, 0}, {28, 60, 2.8, 0}, {40, 180, 2.8, 0}, {52, 160, 1.7, 0.5}, {64, 20, 1.2, 0.75},
                {100, 0, 2.8, 0}, {112, 180, 2.6, 0.2}};
        String[] names = {"front", "side", "back", "tubes", "cap", "night_front", "night_back"};
        var SI = com.slop.projectminecraft.abno.siltcurrent.SiltItems.class;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                level.setDayTime(6000);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                gearPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 60);
                for (int dx = -8; dx <= 8; dx++) for (int dz = -6; dz <= 16; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                for (int dx = -4; dx <= 4; dx++) for (int dy = 0; dy < 5; dy++)
                    level.setBlock(gearPad.offset(dx, dy, 12), net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES.defaultBlockState(), 3);
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.CAP.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.TROUSERS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                boolean g = com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.GIFT.get()));
                int k = 0;
                for (var it : com.slop.projectminecraft.abno.siltcurrent.SiltItems.GEAR) if (k < 7) p.getInventory().setItem(k++, new net.minecraft.world.item.ItemStack(it.get()));
                p.getInventory().setItem(8, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.DISPLAY.get()));
                p.getInventory().selected = 0;
                level.setBlock(gearPad.offset(3, 0, 2), com.slop.projectminecraft.abno.siltcurrent.SiltItems.DISPLAY.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 180, 0);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() - 2);
                level.addFreshEntity(cam);
                gearCam = cam;
                var rs = com.slop.projectminecraft.abno.ExtractionRecipes.all().stream().filter(r -> r.abno().equals("siltcurrent")).toList();
                log("silt gear: gift worn " + g + ", recipes " + rs.stream().map(r -> r.result().getItem() + (r.terminal() ? " (terminal)" : " (machine)") + "/" + r.pe()).toList());
            }
            double px = gearPad.getX() + 0.5, py = gearPad.getY(), pz = gearPad.getZ() + 0.5;
            for (double[] c : cams) if (w == (int) c[0] - 4 && gearCam != null) {
                double a = Math.toRadians(c[1]), d = c[2];
                double cx = px - Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                gearCam.moveTo(cx, py - 0.25 + c[3], cz, yaw, c[3] > 0 ? 12 : 4);
                gearCam.setYHeadRot(yaw);
            }
            if (w == 74 && gearCam != null) gearCam.moveTo(px + 3, py - 0.75, pz + 0.9, 0, 26);
            if (w == 86) {
                // night, and full Charge: lit up
                level.setDayTime(18000);
                var st = p.getMainHandItem();
                var t = new net.minecraft.nbt.CompoundTag();
                t.putLong("GlowUntil", level.getGameTime() + 2000);
                st.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
                log("silt gear: lit " + com.slop.projectminecraft.abno.siltcurrent.Anchor.glowing(p));
            }
            if (w == 128) {
                level.setDayTime(6000);
                p.teleportTo(level, px, py, pz, 0, 0);
            }
            if (w == 170) {
                // a throw into the wall ahead: it bites in and pulls you to it
                p.getInventory().selected = 0;
                p.getMainHandItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);   // a real throw, as right-click does
            }
            if (w == 176) log("silt gear: in flight, the held anchor hidden " + com.slop.projectminecraft.abno.siltcurrent.Anchor.thrown(p.getMainHandItem(), level));
            if (w == 166 && gearCam != null) {
                gearCam.moveTo(px + 6, py + 0.4, pz + 5, 90, 8);
                gearCam.setYHeadRot(90);
            }
            if (w == 230) log("silt gear: after the throw at z " + String.format("%.1f", p.getZ() - pz) + " (the wall is at 11.5), held anchor hidden "
                    + com.slop.projectminecraft.abno.siltcurrent.Anchor.thrown(p.getMainHandItem(), level));
            if (w == 320) {
                p.getAbilities().invulnerable = false;
                p.setGameMode(GameType.CREATIVE);
            }
        });
        boolean camOn = (w >= 4 && w < 128) || (w >= 166 && w < 200);
        if (camOn) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_silt_gear_" + names[i]);
        if (w == 82) grab(mc, "tour_silt_gear_display");
        if (w == 128 || w == 200) {
            mc.setCameraEntity(mc.player);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
        if (w == 136) grab(mc, "tour_silt_gear_fp");
        if (w == 140) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 150) grab(mc, "tour_silt_gear_hand");
        if (w == 154) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w >= 172 && w <= 190 && w % 3 == 1) grab(mc, "tour_silt_gear_throw_" + w);
        if (w == 240) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (w == 256) grab(mc, "tour_silt_gear_icons");
        if (w == 262) mc.setScreen(null);
    }

    /** Cavernous Wailing, to look at and at work: the suit from all round, the crown and boots close, the maul in first and third
     *  person, the icons; then Hong Lu's burst on a husk (the blob), Sinclair's round you (the bubble, its eye, the ring and spines),
     *  blows on the bubble until it pops, and the gift on a heavy blow, all logged. */
    static void toadGear(Minecraft mc, MinecraftServer server, int w) {
        double[][] cams = {{16, 0, 2.8, 0}, {28, 60, 2.8, 0}, {40, 180, 2.8, 0}, {52, 300, 2.8, 0}, {64, 20, 1.2, 0.75}, {76, 30, 1.8, -0.9}};
        String[] names = {"front", "side", "back", "left", "crown", "boots"};
        if (w == 1) soundLogger();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                gearPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 60);
                for (int dx = -8; dx <= 8; dx++) for (int dz = -6; dz <= 12; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.CROWN.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.SUIT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.LEGGINGS.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.BOOTS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                boolean g = com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.MELTED_EYEBALL.get()));
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.MACE.get()));
                int k = 1;
                for (var it : com.slop.projectminecraft.abno.toad.ToadItems.GEAR) if (k < 8 && it.get() != com.slop.projectminecraft.abno.toad.ToadItems.MACE.get())
                    p.getInventory().setItem(k++, new net.minecraft.world.item.ItemStack(it.get()));
                p.getInventory().setItem(8, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.MELTED_EYEBALL.get()));
                p.getInventory().selected = 0;
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 180, 0);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() - 2);
                level.addFreshEntity(cam);
                gearCam = cam;
                var rs = com.slop.projectminecraft.abno.ExtractionRecipes.all().stream().filter(r -> r.abno().equals("blubbering_toad")).toList();
                log("toad gear: gift worn " + g + ", armour " + p.getArmorValue() + ", recipes " + rs.stream().map(r -> r.result().getItem() + "/" + r.pe()).toList());
            }
            double px = gearPad.getX() + 0.5, py = gearPad.getY(), pz = gearPad.getZ() + 0.5;
            for (double[] c : cams) if (w == (int) c[0] - 4 && gearCam != null) {
                double a = Math.toRadians(c[1]), d = c[2];
                double cx = px - Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                gearCam.moveTo(cx, py - 0.25 + c[3], cz, yaw, c[3] > 0 ? 12 : c[3] < 0 ? 18 : 4);
                gearCam.setYHeadRot(yaw);
            }
            if (w == 88) p.teleportTo(level, px, py, pz, 0, 0);
            // the bursts: husks ahead (+z), the camera off to the side
            if (w == 190) {
                siltHusks.forEach(net.minecraft.world.entity.Entity::discard);
                siltHusks.clear();
                p.teleportTo(level, px, py, pz, 0, 0);
                siltHusk(level, px, py, pz + 2.3);
                siltHusk(level, px - 2.2, py, pz + 1.6);
                siltHusk(level, px + 2.4, py, pz - 1.2);
                if (gearCam != null) {
                    gearCam.moveTo(px + 6.5, py + 0.6, pz + 1.0, 90, 10);
                    gearCam.setYHeadRot(90);
                }
                p.resetAttackStrengthTicker();
            }
            var main = siltHusks.isEmpty() ? null : siltHusks.get(0);
            if (w == 214) {
                p.getInventory().selected = 0;
                p.getMainHandItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                log("toad gear: Hong Lu's: primed " + com.slop.projectminecraft.abno.toad.CavernousWailing.primed(p.getMainHandItem(), level));
            }
            if (w == 222 && main != null) {
                float hb = main.getHealth();
                p.attack(main);
                p.resetAttackStrengthTicker();
                log(String.format("toad gear: the blow: %.1f, Tremor %d, primed after %s", hb - main.getHealth(), com.slop.projectminecraft.abno.toad.ToadEffects.tremor(main),
                        com.slop.projectminecraft.abno.toad.CavernousWailing.primed(p.getMainHandItem(), level)));
                toadHb = main.getHealth();
            }
            if (w == 240 && main != null) log("toad gear: the bubble waits on it: " + (com.slop.projectminecraft.abno.toad.WailingFx.bubbleOn(main) != null));
            if (w == 252 && main != null) {
                p.attack(main);
                p.resetAttackStrengthTicker();
                log(String.format("toad gear: the second blow bursts it: %.1f in all, Tremor now %d, effects %s, bubble left %s", toadHb - main.getHealth(),
                        com.slop.projectminecraft.abno.toad.ToadEffects.tremor(main), effects(main), com.slop.projectminecraft.abno.toad.WailingFx.bubbleOn(main) != null));
            }
            if (w == 300) {
                p.getCooldowns().removeCooldown(com.slop.projectminecraft.abno.toad.ToadItems.MACE.get());
                p.setShiftKeyDown(true);
                toadHps = hp(siltHusks);
                p.getMainHandItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                p.setShiftKeyDown(false);
            }
            if (w == 300 + com.slop.projectminecraft.abno.toad.WailingFx.BURST_AT + 2) {
                log("toad gear: Sinclair's burst: husks " + toadHps + " -> " + hp(siltHusks) + ", " + siltHusks.stream().map(LCorpTour::effects).toList());
                log(String.format("toad gear: on me: absorption %.1f, effects %s", p.getAbsorptionAmount(), effects(p)));
            }
            // blows on the bubble until it pops; the gift answers the heavy one
            if (w == 352 && main != null) {
                p.getAbilities().invulnerable = false;
                p.invulnerableTime = 0;
                float hb = p.getHealth(), ab = p.getAbsorptionAmount();
                p.hurt(level.damageSources().mobAttack(main), 3);
                log(String.format("toad gear: a 3 blow on the bubble: health %.1f -> %.1f, absorption %.1f -> %.1f, the husk %s", hb, p.getHealth(), ab, p.getAbsorptionAmount(), effects(main)));
            }
            if (w == 364 && main != null) {
                p.invulnerableTime = 0;
                float hb = p.getHealth(), ab = p.getAbsorptionAmount();
                p.hurt(level.damageSources().mobAttack(main), 10);
                log(String.format("toad gear: a 10 blow: health %.1f -> %.1f, absorption %.1f -> %.1f, me %s, the husk %s", hb, p.getHealth(), ab, p.getAbsorptionAmount(), effects(p), effects(main)));
            }
            if (w == 372 && main != null) log("toad gear: after the pop: me " + effects(p) + ", the husk " + effects(main));
            if (w == 410) {
                siltHusks.forEach(net.minecraft.world.entity.Entity::discard);
                siltHusks.clear();
                p.getAbilities().invulnerable = false;
                p.setGameMode(GameType.CREATIVE);
            }
        });
        boolean camOn = (w >= 4 && w < 88) || (w >= 194 && w < 344);
        if (camOn) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_toad_gear_" + names[i]);
        if (w == 88 || w == 344) {
            mc.setCameraEntity(mc.player);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
        if (w == 100) grab(mc, "tour_toad_gear_fp");
        if (w == 106) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 116) grab(mc, "tour_toad_gear_hand");
        if (w == 120) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (w == 130) grab(mc, "tour_toad_gear_hand_front");
        if (w == 134) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 150) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (w == 166) grab(mc, "tour_toad_gear_icons");
        if (w == 172) mc.setScreen(null);
        if (w >= 216 && w < 272 && w % 2 == 0) grab(mc, String.format("tour_toad_gear_blob%03d", w));
        if (w >= 302 && w < 344 && w % 2 == 0) grab(mc, String.format("tour_toad_gear_bubble%03d", w - 30));
        if (w == 354) grab(mc, "tour_toad_gear_bubbled_fp");
    }

    static final java.util.List<net.minecraft.world.entity.monster.Zombie> resoZ = new java.util.ArrayList<>();
    static double[] resoAt = new double[3];

    /** Cavernous Wailing's resonance: Endless Croohoo on zombies near (not far), then Reverb: bursts, true damage, thrown up, stunned. */
    static void toadReso(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                gearPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 60);
                for (int dx = -16; dx <= 16; dx++) for (int dz = -16; dz <= 16; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.CROWN.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.SUIT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.LEGGINGS.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.BOOTS.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.MELTED_EYEBALL.get()));
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.toad.ToadItems.MACE.get()));
                p.getInventory().selected = 0;
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 0);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(gearPad.getX() + 11.5, gearPad.getY() + 4, gearPad.getZ() + 3.5, 90, 22);
                cam.setYHeadRot(90);
                level.addFreshEntity(cam);
                gearCam = cam;
                log("toad reso: resonating " + com.slop.projectminecraft.abno.toad.CroohooResonance.resonating(p));
            }
            double px = gearPad.getX() + 0.5, py = gearPad.getY(), pz = gearPad.getZ() + 0.5;
            if (w == 10) {
                resoZ.forEach(net.minecraft.world.entity.Entity::discard);
                resoZ.clear();
                double[][] at = {{0, 4}, {-3, 6}, {0, 13}};
                for (double[] a : at) {
                    var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
                    z.moveTo(px + a[0], py, pz + a[1], 180, 0);
                    z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                    z.setHealth(200);
                    z.setPersistenceRequired();
                    z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
                    level.addFreshEntity(z);
                    resoZ.add(z);
                }
                com.slop.projectminecraft.abno.toad.ToadEffects.addTremor(resoZ.get(0), 6);
                resoZ.get(0).addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 400, 0));
            }
            if (w == 40) {
                StringBuilder b = new StringBuilder();
                for (var z : resoZ) b.append(String.format("%.1f blocks %s; ", z.distanceTo(p), effects(z)));
                log("toad reso: Endless Croohoo: " + b);
                // hold them where they are for the burst (the near two, close; the far one, out of reach)
                resoZ.get(0).teleportTo(px, py, pz + 3);
                resoZ.get(1).teleportTo(px - 3, py, pz + 4);
                resoZ.get(2).teleportTo(px, py, pz + 13);
            }
            if (w == 60) {
                com.slop.projectminecraft.abno.toad.CroohooResonance.press(p);
                log("toad reso: Reverb: " + com.slop.projectminecraft.abno.toad.CroohooResonance.last);
                for (int i = 0; i < 3; i++) resoAt[i] = resoZ.get(i).getY();
            }
            if (w == 66) log(String.format("toad reso: thrown up: %.2f, %.2f; the far one %.2f",
                    resoZ.get(0).getY() - resoAt[0], resoZ.get(1).getY() - resoAt[1], resoZ.get(2).getY() - resoAt[2]));
            if (w == 70) {
                for (int i = 0; i < 3; i++) resoAt[i] = resoZ.get(i).position().horizontalDistance();
                p.getAbilities().invulnerable = false;
                p.setHealth(20);
            }
            if (w == 86) {
                StringBuilder b = new StringBuilder();
                for (var z : resoZ) b.append(String.format("stunned %s moved %.2f; ", com.slop.projectminecraft.abno.toad.CroohooResonance.stunned(z),
                        Math.abs(z.position().horizontalDistance() - resoAt[resoZ.indexOf(z)])));
                log("toad reso: stun: " + b + "my health " + p.getHealth());
                com.slop.projectminecraft.abno.toad.CroohooResonance.press(p);
            }
            if (w == 92) {
                for (int i = 0; i < 3; i++) resoAt[i] = resoZ.get(i).position().horizontalDistance();
                log("toad reso: stunned after 1.5 s: " + resoZ.stream().map(com.slop.projectminecraft.abno.toad.CroohooResonance::stunned).toList());
            }
            if (w == 130) {
                StringBuilder b = new StringBuilder();
                for (var z : resoZ) b.append(String.format("moved %.2f; ", Math.abs(z.position().horizontalDistance() - resoAt[resoZ.indexOf(z)])));
                log("toad reso: free again: " + b + "my health " + p.getHealth());
                p.getAbilities().invulnerable = true;
            }
            // close on a zombie (Tremor's spikes; the stun's stars; Hong Lu's burst), then back out wide
            java.util.function.Consumer<net.minecraft.world.entity.LivingEntity> close = z -> {
                if (gearCam != null) {
                    gearCam.moveTo(z.getX() + 2.6, z.getY() + 1.2, z.getZ() + 0.3, 90, 14);
                    gearCam.setYHeadRot(90);
                }
            };
            if (w == 20 || w == 72) close.accept(resoZ.get(0));
            if ((w == 50 || w == 96) && gearCam != null) {
                gearCam.moveTo(px + 11, py + 4, pz + 3.5, 90, 22);
                gearCam.setYHeadRot(90);
            }
            if (w == 146) {
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.slop.projectminecraft.abno.toad.ToadEffects.TREMOR, 400, 4));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.slop.projectminecraft.abno.toad.ToadEffects.GLOOMINESS, 400, 0));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.slop.projectminecraft.abno.toad.ToadEffects.BLUBBERBUBBLE, 400, 1));
            }
            if (w == 168) {
                p.removeEffect(com.slop.projectminecraft.abno.toad.ToadEffects.TREMOR);
                p.removeEffect(com.slop.projectminecraft.abno.toad.ToadEffects.GLOOMINESS);
                var z = resoZ.get(1);
                z.teleportTo(px - 1, py, pz + 3);
                z.setNoAi(true);
                com.slop.projectminecraft.abno.toad.ToadEffects.addTremor(z, 5);
                com.slop.projectminecraft.abno.toad.WailingFx.start(level, com.slop.projectminecraft.abno.toad.WailingFx.BLOB, z, p);
            }
            if (w == 172) close.accept(resoZ.get(1));
            if (w == 186) {
                var fx = com.slop.projectminecraft.abno.toad.WailingFx.bubbleOn(resoZ.get(1));
                if (fx != null) fx.hitAgain(p);
                log("toad reso: Hong Lu's burst for its drops: " + (fx != null));
            }
            if (w == 240) {
                resoZ.forEach(net.minecraft.world.entity.Entity::discard);
                resoZ.clear();
                p.getAbilities().invulnerable = false;
                p.setGameMode(GameType.CREATIVE);
            }
        });
        boolean camOn = (w >= 4 && w < 140) || (w >= 170 && w < 220);
        if (camOn) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        if (w >= 24 && w < 48 && w % 2 == 0) grab(mc, String.format("tour_toad_reso_spikes%03d", w));
        if (w >= 56 && w < 72 && w % 2 == 0) grab(mc, String.format("tour_toad_reso_reverb%03d", w));
        if (w >= 74 && w < 92 && w % 2 == 0) grab(mc, String.format("tour_toad_reso_stun%03d", w));
        if (w >= 184 && w < 210 && w % 2 == 0) grab(mc, String.format("tour_toad_reso_drops%03d", w));
        if ((w == 140 || w == 220) && mc.player != null) {
            mc.setCameraEntity(mc.player);
            mc.options.hideGui = false;
        }
        if (w == 150) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (w == 160) grab(mc, "tour_toad_reso_icons");
        if (w == 164) mc.setScreen(null);
    }

    static float toadHb;
    static String toadHps = "";

    static final java.util.List<net.minecraft.world.entity.monster.Husk> siltHusks = new java.util.ArrayList<>();
    static net.minecraft.world.entity.animal.Cow siltCow;

    static net.minecraft.world.entity.monster.Husk siltHusk(ServerLevel level, double x, double y, double z) {
        var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
        h.moveTo(x, y, z, 180, 0);
        h.setNoAi(true);
        h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        h.setHealth(200);
        level.addFreshEntity(h);
        siltHusks.add(h);
        return h;
    }

    static String hp(java.util.List<? extends net.minecraft.world.entity.LivingEntity> l) {
        return l.stream().map(e -> String.format("%.0f", e.getHealth())).toList().toString();
    }

    /** Blind Obsession at work, logged: swings (the sweep, Charge), full Charge (the glow, harder, Sinking), the throw dragging
     *  a husk in, a heavy blow shattering a tube instead, and in water: breathing, Born of the Deep, Abyssal Pressure. */
    static void siltGearUse(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.SURVIVAL);
                gearPad = new BlockPos(p.blockPosition().getX() + 40, 200, p.blockPosition().getZ() + 60);
                for (int dx = -8; dx <= 8; dx++) for (int dz = -6; dz <= 18; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                for (int dx = 5; dx <= 7; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy < 3; dy++)
                    level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);   // a pool to the side
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.CAP.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.TROUSERS.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.ANCHOR.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.GIFT.get()));
                p.getPersistentData().remove("SiltTubes");
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 0);   // facing +z
                siltHusks.forEach(net.minecraft.world.entity.Entity::discard);
                siltHusks.clear();
                double cx = gearPad.getX() + 0.5, cz = gearPad.getZ() + 0.5;
                siltHusk(level, cx, gearPad.getY(), cz + 2.3);          // the one struck
                siltHusk(level, cx - 1.6, gearPad.getY(), cz + 2.6);    // two beside it, in the arc
                siltHusk(level, cx + 1.6, gearPad.getY(), cz + 2.6);
                siltHusk(level, cx, gearPad.getY(), cz - 3);            // one behind (outside the arc)
            }
            var main = siltHusks.isEmpty() ? null : siltHusks.get(0);
            // four real swings, a full charge apart
            for (int k = 0; k < 4; k++) if (w == 30 + k * 30 && main != null) {
                p.attack(main);
                p.resetAttackStrengthTicker();
                log("silt use: swing " + (k + 1) + ": husks " + hp(siltHusks) + ", Charge " + com.slop.projectminecraft.abno.siltcurrent.Anchor.charge(p.getMainHandItem()));
            }
            if (w == 150) {
                var t = new net.minecraft.nbt.CompoundTag();
                t.putInt("Charge", 9);
                t.putLong("LastHit", level.getGameTime() + 100);
                p.getMainHandItem().set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
            }
            if (w == 180 && main != null) {
                p.attack(main);
                p.resetAttackStrengthTicker();
                log("silt use: the 10th hit: lit " + com.slop.projectminecraft.abno.siltcurrent.Anchor.glowing(p) + ", husks " + hp(siltHusks));
            }
            if (w == 210 && main != null) {
                float before = main.getHealth();
                p.attack(main);
                p.resetAttackStrengthTicker();
                var sink = main.getEffect(com.slop.projectminecraft.abno.siltcurrent.SiltEffects.SINKING);
                log(String.format("silt use: a lit swing: %.1f damage to it, Sinking %s", before - main.getHealth(), sink == null ? "none" : sink.getAmplifier() + 1));
            }
            // the throw: a husk 10 ahead, dragged in
            if (w == 240) {
                siltHusks.forEach(net.minecraft.world.entity.Entity::discard);
                siltHusks.clear();
                var cow = net.minecraft.world.entity.EntityType.COW.create(level);
                cow.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 11.5, 180, 0);
                level.addFreshEntity(cow);
                siltCow = cow;
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 0);
            }
            if (w == 250) level.addFreshEntity(new com.slop.projectminecraft.abno.siltcurrent.AnchorHook(level, p, false));
            if (w == 290 && siltCow != null)
                log(String.format("silt use: the throw: the cow is now %.1f blocks away (was 11), hp %.0f, Sinking %s", siltCow.distanceTo(p), siltCow.getHealth(),
                        siltCow.hasEffect(com.slop.projectminecraft.abno.siltcurrent.SiltEffects.SINKING)));
            if (w == 296) {
                if (siltCow != null) siltCow.discard();
                log("silt use: the lantern (on land): at the head " + level.getBlockState(BlockPos.containing(p.getEyePosition())).getBlock());
                siltHusk(level, p.getX(), p.getY(), p.getZ() + 2);
            }
            // a heavy blow: a tube shatters instead
            if (w == 302 && !siltHusks.isEmpty()) {
                float hb = p.getHealth();
                p.invulnerableTime = 0;
                boolean took = p.hurt(level.damageSources().mobAttack(siltHusks.get(0)), 10);
                log(String.format("silt use: a 10 blow: hurt %s, health %.1f -> %.1f, tubes %d", took, hb, p.getHealth(),
                        com.slop.projectminecraft.abno.siltcurrent.BlindObsession.tubes(p)));
            }
            if (w == 320) p.teleportTo(level, gearPad.getX() + 6.5, gearPad.getY() + 0.2, gearPad.getZ() + 0.5, 0, 0);   // into the pool
            if (w == 360) {
                log("silt use: in water: breathing " + p.hasEffect(MobEffects.WATER_BREATHING) + ", Born of the Deep " + p.hasEffect(MobEffects.CONDUIT_POWER)
                        + ", Abyssal Pressure (strength " + p.hasEffect(MobEffects.DAMAGE_BOOST) + ", speed " + p.hasEffect(MobEffects.MOVEMENT_SPEED) + ")");
            }
            if (w == 420) {
                siltHusks.forEach(net.minecraft.world.entity.Entity::discard);
                siltHusks.clear();
                p.setGameMode(GameType.CREATIVE);
            }
        });
    }

    static final java.util.List<net.minecraft.world.entity.Mob> siltMobs = new java.util.ArrayList<>();

    static String effects(net.minecraft.world.entity.LivingEntity e) {
        return e.getActiveEffects().stream().map(i -> i.getEffect().getRegisteredName().replace("minecraft:", "").replace("projectminecraft:", "") + (i.getAmplifier() > 0 ? (i.getAmplifier() + 1) : "")).toList().toString();
    }

    /** Blind Obsession's resonance, logged: B (the tubes on everything near; the haul back; the swing shattering small things'
     *  tubes), a bulky one's tubes chipped by blows until they break (its debuffs, our buffs, Charge back), Temeritous Voyage. */
    static void siltResonance(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                gearPad = new BlockPos(p.blockPosition().getX() - 40, 200, p.blockPosition().getZ() + 60);
                for (int dx = -8; dx <= 8; dx++) for (int dz = -6; dz <= 12; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.CAP.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.COAT.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.TROUSERS.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.ANCHOR.get()));
                p.setData(com.slop.projectminecraft.abno.GiftSlots.GIFTS, new java.util.ArrayList<>());
                com.slop.projectminecraft.abno.GiftSlots.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.siltcurrent.SiltItems.GIFT.get()));
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 0);
                siltMobs.forEach(net.minecraft.world.entity.Entity::discard);
                siltMobs.clear();
                double cx = gearPad.getX() + 0.5, cz = gearPad.getZ() + 0.5;
                for (int i = 0; i < 2; i++) {
                    var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
                    z.moveTo(cx + (i == 0 ? -2 : 2), gearPad.getY(), cz + 3, 180, 0);
                    z.setNoAi(true);
                    z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
                    level.addFreshEntity(z);
                    siltMobs.add(z);
                }
                var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                h.moveTo(cx, gearPad.getY(), cz + 4, 180, 0);
                h.setNoAi(true);
                h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                h.setHealth(200);
                level.addFreshEntity(h);
                siltMobs.add(h);
                log("silt reso: resonating " + com.slop.projectminecraft.abno.siltcurrent.BlindResonance.resonating(p));
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(cx + 5.5, gearPad.getY() + 0.3, cz + 3.5, 90, 12);   // to the side, looking across at them
                cam.setYHeadRot(90);
                level.addFreshEntity(cam);
                gearCam = cam;
            }
            if (siltMobs.size() < 3) return;
            var husk = siltMobs.get(2);
            if (w == 30) {
                com.slop.projectminecraft.abno.siltcurrent.BlindResonance.press(p);
                log("silt reso: B: tubes on " + siltMobs.stream().map(m -> com.slop.projectminecraft.abno.siltcurrent.BlindResonance.marked(m)).toList());
            }
            if (w == 56) log("silt reso: after the swing: zombies " + siltMobs.subList(0, 2).stream().map(m -> (m.isAlive() ? String.format("%.0f hp", m.getHealth()) : "dead") + " tubes "
                    + com.slop.projectminecraft.abno.siltcurrent.BlindResonance.marked(m)).toList() + "; husk " + String.format("%.0f", husk.getHealth())
                    + " tubes " + com.slop.projectminecraft.abno.siltcurrent.BlindResonance.marked(husk) + " " + effects(husk));
            if (w == 60) p.teleportTo(level, husk.getX(), husk.getY(), husk.getZ() - 7, 0, 0);   // facing it, 7 back
            if (w == 72) log("silt reso: walking at the unbroken one: speed " + effects(p));
            for (int k = 0; k < 5; k++) if (w == 90 + k * 30 && husk.isAlive() && com.slop.projectminecraft.abno.siltcurrent.BlindResonance.marked(husk)) {
                p.teleportTo(level, husk.getX(), husk.getY(), husk.getZ() - 2.2, 0, 0);
                p.attack(husk);
                p.resetAttackStrengthTicker();
                boolean still = com.slop.projectminecraft.abno.siltcurrent.BlindResonance.marked(husk);
                log("silt reso: blow " + (k + 1) + ": husk " + String.format("%.0f", husk.getHealth()) + " tubes " + still
                        + (still ? "" : ": broke; husk " + effects(husk) + "; you " + effects(p) + ", Charge " + com.slop.projectminecraft.abno.siltcurrent.Anchor.charge(p.getMainHandItem())));
            }
            if (w == 260) {
                p.removeAllEffects();
                var t = new net.minecraft.nbt.CompoundTag();
                t.putInt("Charge", 9);
                t.putLong("LastHit", level.getGameTime() + 100);
                p.getMainHandItem().set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(t));
            }
            if (w == 290 && husk.isAlive()) {
                p.attack(husk);
                p.resetAttackStrengthTicker();
                log("silt reso: full Charge: lit " + com.slop.projectminecraft.abno.siltcurrent.Anchor.glowing(p) + ", Temeritous Voyage on you " + effects(p));
            }
            if (w == 340) {
                if (gearCam != null) gearCam.discard();
                siltMobs.forEach(net.minecraft.world.entity.Entity::discard);
                siltMobs.clear();
                p.getAbilities().invulnerable = false;
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 10 && w < 300) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        if (w == 300) mc.setCameraEntity(mc.player);
        if (w >= 30 && w <= 58 && w % 2 == 0) grab(mc, String.format("tour_silt_reso_grow_%03d", w));
        if (w == 64) net.minecraft.client.KeyMapping.set(mc.options.keyUp.getKey(), true);
        if (w == 76) net.minecraft.client.KeyMapping.set(mc.options.keyUp.getKey(), false);
        if (w == 126 || w == 200 || w == 250) grab(mc, "tour_silt_reso_stubs_" + w);
        if (w == 86) grab(mc, "tour_silt_reso_whole");
        if (w == 344) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
    }

    static BlockPos faithAt;

    static net.minecraft.world.item.ItemStack faithSword(ServerLevel level) {
        var st = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
        var sharp = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS);
        st.enchant(sharp, 5);
        return st;
    }

    /** Old Faith and Promise: its look (idle from round it, turning, gold, black), then a run of real gambles on a Sharpness V
     *  diamond sword, each logged (what it tried, the odds, the XP), a fresh sword whenever one is lost. */
    static void oldFaith(Minecraft mc, MinecraftServer server, int w) {
        double[][] cams = {{20, 0, 2.2, 0}, {36, 50, 2.2, 0.3}, {52, 160, 2.2, 0}};
        String[] names = {"front", "three_quarter", "back"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                level.setDayTime(6000);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                faithAt = new BlockPos(p.blockPosition().getX() + 80, 202, p.blockPosition().getZ() + 40);
                for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                    level.setBlock(faithAt.offset(dx, -2, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = -1; dy < 1; dy++) level.setBlock(faithAt.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(faithAt.offset(dx, 1, dz), com.slop.projectminecraft.ruins.LCorpBlocks.CEILING.get().defaultBlockState(), 3);
                }
                level.setBlock(faithAt, com.slop.projectminecraft.abno.tools.OldFaith.BLOCK.get().defaultBlockState(), 3);
                p.teleportTo(level, faithAt.getX() + 0.5, faithAt.getY() - 1, faithAt.getZ() - 2.5, 0, 0);
                p.giveExperienceLevels(500);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(faithAt.getX() + 0.5, faithAt.getY() - 1, faithAt.getZ() - 2);
                level.addFreshEntity(cam);
                gearCam = cam;
            }
            if (faithAt == null) return;
            var be = level.getBlockEntity(faithAt) instanceof com.slop.projectminecraft.abno.tools.OldFaith.OrbEntity o ? o : null;
            double px = faithAt.getX() + 0.5, py = faithAt.getY() - 0.9, pz = faithAt.getZ() + 0.5;
            for (double[] c : cams) if (w == (int) c[0] - 4 && gearCam != null) {
                double a = Math.toRadians(c[1]), d = c[2];
                double cx = px - Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                gearCam.moveTo(cx, py + c[3], cz, yaw, c[3] > 0 ? 8 : -4);
                gearCam.setYHeadRot(yaw);
            }
            if (w == 70 && gearCam != null) {
                gearCam.moveTo(px, py, pz - 2.2, 0, -4);
                gearCam.setYHeadRot(0);
            }
            if (w == 72 && be != null) {
                com.slop.projectminecraft.abno.tools.OldFaith.FORCE = true;
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, faithSword(level));
                be.offerAndStart(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            }
            if (w == 200 && be != null) {
                com.slop.projectminecraft.abno.tools.OldFaith.FORCE = false;
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, faithSword(level));
                be.offerAndStart(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            }
            if (w == 330) {
                com.slop.projectminecraft.abno.tools.OldFaith.FORCE = null;
                p.getInventory().clearContent();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, faithSword(level));
                // the safe lock: in, then back out, nothing spent
                int lv = p.experienceLevel;
                be.offer(p, net.minecraft.world.InteractionHand.MAIN_HAND);
                boolean loaded = be.state == com.slop.projectminecraft.abno.tools.OldFaith.LOADED && p.getMainHandItem().isEmpty();
                be.offer(p, net.minecraft.world.InteractionHand.MAIN_HAND);
                log("oldfaith: safe lock: loaded " + loaded + ", taken back " + (be.state == com.slop.projectminecraft.abno.tools.OldFaith.IDLE
                        && p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND_SWORD) == 1) + ", levels spent " + (lv - p.experienceLevel));
                p.getInventory().clearContent();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, faithSword(level));
            }
            if (w >= 340 && w < 1680 && (w - 340) % 115 == 0 && be != null && be.state == com.slop.projectminecraft.abno.tools.OldFaith.IDLE) {
                if (p.getMainHandItem().isEmpty()) {
                    for (int i = 0; i < p.getInventory().items.size(); i++) if (!p.getInventory().items.get(i).isEmpty()) {
                        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, p.getInventory().items.get(i).copy());
                        p.getInventory().items.set(i, net.minecraft.world.item.ItemStack.EMPTY);
                        break;
                    }
                    if (p.getMainHandItem().isEmpty()) {
                        log("oldfaith: the sword was lost, a fresh one");
                        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, faithSword(level));
                    }
                }
                log("oldfaith: offering " + p.getMainHandItem().getItem() + " " + p.getMainHandItem().getTagEnchantments().entrySet().stream()
                        .map(e -> e.getKey().getRegisteredName().replace("minecraft:", "") + " " + e.getIntValue()).toList()
                        + " faith " + com.slop.projectminecraft.abno.tools.OldFaith.faith(p.getMainHandItem()) + ", levels " + p.experienceLevel);
                be.offerAndStart(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            }
            if (w == 1690) {
                if (gearCam != null) gearCam.discard();
                p.getAbilities().invulnerable = false;
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < 330) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        if (w == 330) {
            mc.setCameraEntity(mc.player);
            mc.options.hideGui = false;
        }
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_oldfaith_" + names[i]);
        if (w >= 80 && w < 136 && w % 3 == 0) grab(mc, String.format("tour_oldfaith_turn_%03d", (w - 80) / 3));
        if (w == 140 || w == 160) grab(mc, "tour_oldfaith_gold_" + w);
        if (w == 268 || w == 285) grab(mc, "tour_oldfaith_black_" + w);
    }

    static BlockPos clockAt;
    static net.minecraft.world.entity.raid.Raid clockRaid;

    /** Every abnormality: a second one standing out in the ruin (left by a breach whose chunk loaded late) is removed, and
     *  one off its spot in its unit is put back on it (Scorched Girl left behind her door). */
    static void strays(Minecraft mc, MinecraftServer server, int w) {
        String[] abnos = {"dreaming", "onesin", "scorched", "mountain", "freischutz"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 40) for (String a : abnos) {
                var c = consoleOf(level, a);
                if (c == null) {
                    log("strays: no console for " + a);
                    continue;
                }
                var in = level.getEntitiesOfClass(c.profile().resident(), c.cell());
                if (in.isEmpty()) {
                    log("strays: " + a + " has nobody in its unit yet");
                    continue;
                }
                var e = in.get(0).getType().create(level);
                var cc = c.cell().getCenter();
                var out = Vec3.atBottomCenterOf(c.getBlockPos()).add(Vec3.atBottomCenterOf(c.getBlockPos()).subtract(cc.x, c.getBlockPos().getY(), cc.z).normalize().scale(2));
                e.moveTo(out.x, c.getBlockPos().getY(), out.z, 0, 0);
                if (e instanceof net.minecraft.world.entity.Mob m) m.setPersistenceRequired();
                level.addFreshEntity(e);
                if (a.equals("scorched")) {
                    var her = in.get(0);
                    her.moveTo(c.cell().minX + 0.6, her.getY(), c.cell().minZ + 0.6, her.getYRot(), 0);
                    log("strays: scorched moved off her spot to " + her.blockPosition().toShortString() + ", home " + c.home().toShortString());
                }
                log("strays: " + a + " stray placed at " + e.blockPosition().toShortString() + "; in ruin now " + count(level, c));
            }
            if (w == 120) for (String a : abnos) {
                var c = consoleOf(level, a);
                if (c == null) continue;
                var in = level.getEntitiesOfClass(c.profile().resident(), c.cell());
                String spot = in.isEmpty() ? "" : String.format(" (%.2f from its spot)", Math.sqrt(in.get(0).position().distanceToSqr(Vec3.atBottomCenterOf(c.home()))));
                log("strays: " + a + " after: " + count(level, c) + spot);
            }
        });
    }

    static String count(ServerLevel level, com.slop.projectminecraft.abno.WorkConsoleBlockEntity c) {
        var all = level.getEntitiesOfClass(c.profile().resident(), c.cell().inflate(48, 8, 48));
        long inCell = all.stream().filter(e -> c.cell().contains(e.position())).count();
        return all.size() + " near, " + inCell + " in the unit";
    }

    static BlockPos pcPos, tapPos, farPc;
    static long workStart = -1;
    static int xpBefore;

    /** The facility PC and the tap: an old ruin's lectern swapped for them, LC-OS (boot, desktop, a file part locked, one open,
     *  the upgrades, facility, logs, manual), buying upgrades, a work's exp and faster boxes, Medical Bay, the tap, drinking up
     *  to the overdose, and Emergency Recall to a second PC. */
    static void terminal(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var e = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (w == 0) {
                pcPos = piece.world(LCorpRuinsPiece.PC_X, 1, LCorpRuinsPiece.PC_Z);
                tapPos = piece.world(LCorpRuinsPiece.PC_X, 1, LCorpRuinsPiece.TAP_Z);
                log("terminal: pc " + level.getBlockState(pcPos).getBlock() + " at " + pcPos.toShortString() + ", tap " + level.getBlockState(tapPos).getBlock());
                // as in a ruin from before: the lectern back, the console not knowing
                level.setBlock(pcPos, net.minecraft.world.level.block.Blocks.LECTERN.defaultBlockState(), 3);
                level.setBlock(tapPos, net.minecraft.world.level.block.Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), 3);
                var c = consoleOf(level, "freischutz");
                if (c != null) c.forgetPcRoom();
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                e.add(server, e.capacity() - e.amount());
                for (var u : com.slop.projectminecraft.ruins.Facility.UPGRADES) e.setUpgrade(server, u.id(), 0);
                e.setObservation("onesin", 4);
                e.setObservation("scorched", 1);
                e.setBeaten("fluchschutze", true);
            }
            if (w == 50) log("terminal: after the retrofit: " + level.getBlockState(pcPos).getBlock() + ", " + level.getBlockState(tapPos).getBlock());
            if (w == 60) {
                var f = level.getBlockState(pcPos).getValue(com.slop.projectminecraft.ruins.LCorpBlocks.Facing.FACING);
                Vec3 front = Vec3.atBottomCenterOf(pcPos).add(f.getStepX() * 2.6, 1.4, f.getStepZ() * 2.6).add(f.getClockWise().getStepX() * 0.8, 0, f.getClockWise().getStepZ() * 0.8);
                look(p, front, Vec3.atCenterOf(pcPos).add(0, 0.3, 0).add(f.getClockWise().getStepX() * 0.6, 0, f.getClockWise().getStepZ() * 0.6));
            }
            if (w == 90) com.slop.projectminecraft.ruins.Facility.open(p, pcPos);
            if (w == 180) {
                int before = e.amount();
                com.slop.projectminecraft.ruins.Facility.action(p, pcPos, com.slop.projectminecraft.ruins.Facility.BUY, 0);
                com.slop.projectminecraft.ruins.Facility.action(p, pcPos, com.slop.projectminecraft.ruins.Facility.BUY, 0);
                com.slop.projectminecraft.ruins.Facility.action(p, pcPos, com.slop.projectminecraft.ruins.Facility.BUY, 3);
                com.slop.projectminecraft.ruins.Facility.action(p, pcPos, com.slop.projectminecraft.ruins.Facility.BUY, 5);
                com.slop.projectminecraft.ruins.Facility.action(p, pcPos, com.slop.projectminecraft.ruins.Facility.BUY, 7);
                com.slop.projectminecraft.ruins.Facility.action(p, pcPos, com.slop.projectminecraft.ruins.Facility.BUY, 8);
                log("terminal: bought: material recovery " + e.upgrade("material_recovery") + " (Facility.yield(0.3) = " + com.slop.projectminecraft.ruins.Facility.yield(level, 0.3f) + "), work speed " + e.upgrade("work_speed") + ", tank " + e.upgrade("enkephalin_tank") + " (capacity " + e.capacity()
                        + "), medical " + e.upgrade("medical_bay") + ", recall " + e.upgrade("emergency_recall") + "; PE " + before + " -> " + e.amount());
            }
            if (w == 240) {
                p.setGameMode(GameType.SURVIVAL);
                var c = consoleOf(level, "onesin");
                p.teleportTo(c.getBlockPos().getX() + 0.5, c.getBlockPos().getY() + 1, c.getBlockPos().getZ() + 0.5);
                c.resetCooldown();
                xpBefore = p.totalExperience;
                workStart = level.getGameTime();
                c.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSIGHT);
            }
            if (w > 240 && workStart >= 0) {
                var c = consoleOf(level, "onesin");
                if (c != null && !c.working()) {
                    log("terminal: work done in " + (level.getGameTime() - workStart) + " ticks (" + c.workBoxes() + " boxes, observation 4 at work speed II), "
                            + c.successes() + " good, exp +" + (p.totalExperience - xpBefore));
                    workStart = -1;
                }
            }
            if (w == 340) {
                p.teleportTo(pcPos.getX() + 0.5 - 2, pcPos.getY(), pcPos.getZ() + 0.5);
                p.removeAllEffects();
                p.setHealth(8);
            }
            if (w == 380) log("terminal: medical bay: health 8 -> " + p.getHealth() + " in 40 ticks by the PC");
            if (w == 390) {
                int before = e.amount();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE, 4));
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(tapPos), net.minecraft.core.Direction.UP, tapPos, false);
                var r = level.getBlockState(tapPos).useItemOn(p.getMainHandItem(), level, p, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                int got = 0;
                for (var st : p.getInventory().items) if (st.is(com.slop.projectminecraft.ruins.Intoxication.BOTTLE.get())) got += st.getCount();
                log("terminal: tap " + r + ": PE " + before + " -> " + e.amount() + ", bottles of Enkephalin " + got + ", glass left " + p.getMainHandItem().getCount());
                p.setHealth(6);
            }
            if (w >= 400 && w < 480 && (w - 400) % 10 == 0 && p.isAlive()) {
                float hp = p.getHealth();
                com.slop.projectminecraft.ruins.Intoxication.drink(p);
                log("terminal: drink " + ((w - 400) / 10 + 1) + ": stacks " + com.slop.projectminecraft.ruins.Intoxication.stacks(p) + ", health " + hp + " -> " + p.getHealth()
                        + ", alive " + p.isAlive());
            }
            if (w == 405 || w == 435 || w == 455 || w == 465) {
                StringBuilder fx = new StringBuilder();
                for (var in : p.getActiveEffects()) fx.append(in.getEffect().unwrapKey().map(k -> k.location().getPath()).orElse("?")).append(" ").append(in.getAmplifier() + 1).append(", ");
                log("terminal: effects at " + w + ": " + fx);
            }
            if (w == 500) {
                farPc = pcPos.offset(0, 0, 0).atY(200).offset(60, 0, 0);
                level.setBlock(farPc.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(farPc, com.slop.projectminecraft.ruins.LCorpBlocks.FACILITY_PC.get().defaultBlockState(), 3);
                level.setBlock(farPc.north().below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                log("terminal: alive " + p.isAlive() + "; second PC at " + farPc.toShortString() + ", network " + e.pcs().size());
            }
            if (w == 520 && p.isAlive()) {
                p.teleportTo(pcPos.getX() + 0.5 - 2, pcPos.getY(), pcPos.getZ() + 0.5);
                com.slop.projectminecraft.ruins.Facility.action(p, pcPos, com.slop.projectminecraft.ruins.Facility.RECALL, 0);
                log("terminal: recall: now at " + p.blockPosition().toShortString() + " (second PC " + farPc.toShortString() + ")");
                com.slop.projectminecraft.ruins.Facility.action(p, farPc, com.slop.projectminecraft.ruins.Facility.RECALL, 0);
                log("terminal: recall again at once: still at " + p.blockPosition().toShortString());
            }
            if (w == 536) {
                p.teleportTo(pcPos.getX() + 0.5 - 2, pcPos.getY(), pcPos.getZ() + 0.5);
                com.slop.projectminecraft.ruins.Facility.open(p, pcPos);
            }
            if (w == 670) p.setGameMode(GameType.SPECTATOR);
        });
        var scr = mc.screen instanceof com.slop.projectminecraft.client.ruins.PcScreen ps ? ps : null;
        if (w == 80) grab(mc, "tour_pc_room");
        if (w == 96) grab(mc, "tour_pc_boot");
        if (w == 130) grab(mc, "tour_pc_desktop");
        if (scr != null) {
            if (w == 140) scr.tourOpen(0, 1);
            if (w == 150) scr.tourScroll(60);
            if (w == 158) scr.tourOpen(0, 0);
            if (w == 166) scr.tourOpen(3, 0);
            if (w == 196) scr.tourOpen(5, 0);
            if (w == 206) scr.tourOpen(4, 0);
            if (w == 216) scr.tourOpen(1, 7);
            if (w == 226) scr.tourOpen(0, 6);
            if (w >= 556 && w < 640 && (w - 556) % 12 == 0) scr.tourCam((w - 556) / 12);
            if (w == 645) {
                scr.exitCams();
                log("terminal: cams: " + scr.cams().size() + " on line; camera back on the player " + (mc.getCameraEntity() == mc.player));
            }
            if (w == 652) mc.setScreen(null);
        }
        if (w == 145) grab(mc, "tour_pc_scorched");
        if (w == 155) grab(mc, "tour_pc_scorched_scrolled");
        if (w == 163) grab(mc, "tour_pc_onesin");
        if (w == 171) grab(mc, "tour_pc_upgrades");
        if (w == 190) grab(mc, "tour_pc_upgrades_bought");
        if (w == 201) grab(mc, "tour_pc_facility");
        if (w == 211) grab(mc, "tour_pc_logs");
        if (w == 221) grab(mc, "tour_pc_manual");
        if (w == 231) grab(mc, "tour_pc_fluch");
        if (w >= 556 && w < 640 && (w - 556) % 12 == 8) grab(mc, "tour_pc_cam_" + (w - 556) / 12);
        if (w == 648) grab(mc, "tour_pc_cam_exit");
        if (w == 236) mc.setScreen(null);
        if (w == 392) grab(mc, "tour_pc_bottle");
        if (w == 485 && mc.player != null && !mc.player.isAlive()) mc.player.respawn();
        if (w == 530) grab(mc, "tour_pc_recalled");
    }

    static Vec3 upkeepAt;
    static float upkeepHp;

    /** Every upgrade that acts on its own, the Suppress button on the consoles that breach, the Mountain's drops, the eased Dreaming Current. */
    static void upkeep(Minecraft mc, MinecraftServer server, int w) {
        final String F = "com.slop.projectminecraft.ruins.Facility";
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var e = com.slop.projectminecraft.abno.Enkephalin.get(level);
            var S = com.slop.projectminecraft.abno.WorkConsoleBlockEntity.SUPPRESS;
            if (w == 0) {
                p.setGameMode(GameType.CREATIVE);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                e.add(server, e.capacity() - e.amount());
                for (var u : com.slop.projectminecraft.ruins.Facility.UPGRADES) e.setUpgrade(server, u.id(), 0);
                for (String a : new String[]{"onesin", "scorched", "dreaming", "mountain"}) e.setObservation(a, 4);
                var c = consoleOf(level, "onesin");
                p.teleportTo(c.getBlockPos().getX() + 0.5, c.getBlockPos().getY() + 1, c.getBlockPos().getZ() + 0.5);
                c.action(p, S);
                c.action(p, S);
                log("upkeep: One Sin has a Suppress button " + c.profile().hasSuppress() + ", breached after two presses " + (c.event() != null));
            }
            // ---- Scorched Girl: Suppress twice, then Suppression Protocol on her
            if (w == 10) {
                var c = consoleOf(level, "scorched");
                p.teleportTo(c.getBlockPos().getX() + 0.5, c.getBlockPos().getY() + 1, c.getBlockPos().getZ() + 0.5);
                c.action(p, S);
                log("upkeep: scorched after one press: breached " + (c.event() != null));
            }
            if (w == 14) {
                var c = consoleOf(level, "scorched");
                c.action(p, S);
                log("upkeep: scorched after two presses: breached " + (c.event() != null) + ", Suppress button " + c.profile().hasSuppress());
            }
            if (w == 30 || w == 50) {
                var c = consoleOf(level, "scorched");
                var girls = level.getEntitiesOfClass(com.slop.projectminecraft.abno.scorched.ScorchedGirl.class, p.getBoundingBox().inflate(80), g -> g.breach != null);
                if (girls.isEmpty()) log("upkeep: no breached Scorched Girl found");
                else {
                    var g = girls.get(0);
                    e.setUpgrade(server, "suppression_protocol", w == 30 ? 0 : 2);
                    g.invulnerableTime = 0;
                    float before = g.getHealth();
                    g.hurt(level.damageSources().playerAttack(p), 4f);
                    log("upkeep: Suppression Protocol " + e.upgrade("suppression_protocol") + ": a 4-point blow took " + (before - g.getHealth()) + " (health " + g.getHealth() + ")");
                }
            }
            if (w == 60) log("upkeep: scorched rewound " + consoleOf(level, "scorched").rewind());
            // ---- the Mountain: Suppress twice, bring it down, count what it drops
            if (w == 70) {
                var c = consoleOf(level, "mountain");
                p.teleportTo(c.getBlockPos().getX() + 0.5, c.getBlockPos().getY() + 1, c.getBlockPos().getZ() + 0.5);
                c.action(p, S);
                c.action(p, S);
                log("upkeep: mountain breached after two presses " + (c.event() != null));
            }
            if (w == 160 || w == 166) {
                var ms = level.getEntitiesOfClass(com.slop.projectminecraft.abno.mountain.Mountain.class, p.getBoundingBox().inflate(96), m -> m.breach != null);
                if (ms.isEmpty()) log("upkeep: no breached Mountain found");
                else {
                    var m = ms.get(0);
                    if (w == 160) m.setHealth(2);
                    m.invulnerableTime = 0;
                    m.hurt(level.damageSources().playerAttack(p), 5f);
                    upkeepAt = m.position();
                    log("upkeep: mountain hit at " + m.blockPosition().toShortString() + ", health " + m.getHealth());
                }
            }
            if (w == 260) {
                var c = consoleOf(level, "mountain");
                int faces = 0, smiles = 0;
                if (upkeepAt != null) for (var it : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(upkeepAt, upkeepAt).inflate(10))) {
                    if (it.getItem().is(com.slop.projectminecraft.abno.mountain.MountainItems.MELTED_FACE.get())) faces += it.getItem().getCount();
                    if (it.getItem().is(com.slop.projectminecraft.abno.mountain.MountainItems.SORROWFUL_SMILE.get())) smiles += it.getItem().getCount();
                }
                log("upkeep: mountain suppressed (breach over " + (c.event() == null) + "): dropped " + faces + " Melted Faces, " + smiles + " Sorrowful Smiles");
            }
            // ---- the Dreaming Current: Suppress twice; where each charge starts, against where you stand
            if (w == 270) {
                var c = consoleOf(level, "dreaming");
                p.teleportTo(c.getBlockPos().getX() + 0.5, c.getBlockPos().getY() + 1, c.getBlockPos().getZ() + 0.5);
                c.action(p, S);
                c.action(p, S);
                log("upkeep: dreaming breached after two presses " + (c.event() != null));
                com.slop.projectminecraft.abno.dreaming.DreamingBreach.LOG = true;
            }
            if (w == 280) {
                p.setGameMode(GameType.SURVIVAL);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100000, 4, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100000, 4, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 100000, 4, false, false));
                BlockPos hall = piece.world(LCorpRuinsPiece.HALL_X, 1, 18);
                p.teleportTo(hall.getX() + 0.5, hall.getY(), hall.getZ() + 0.5);
                upkeepAt = p.position();
            }
            if (w > 280 && w < 600 && w % 5 == 0) {
                double moved = p.position().distanceTo(upkeepAt);
                if (moved > 1.5) log(String.format("upkeep: dreaming shoved me %.1f blocks in 5 ticks (at %d)", moved, w));
                upkeepAt = p.position();
            }
            if (w == 600) {
                var sharks = level.getEntitiesOfClass(com.slop.projectminecraft.abno.dreaming.DreamingCurrent.class, p.getBoundingBox().inflate(96), s -> s.breach != null);
                if (!sharks.isEmpty()) {
                    var s = sharks.get(0);
                    log("upkeep: dreaming armour " + s.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) + " / toughness "
                            + s.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS));
                    s.setHealth(3);
                    s.invulnerableTime = 0;
                    s.hurt(level.damageSources().playerAttack(p), 10f);
                }
                com.slop.projectminecraft.abno.dreaming.DreamingBreach.LOG = false;
            }
            if (w == 680) log("upkeep: dreaming suppressed, breach over " + (consoleOf(level, "dreaming").event() == null));
            // ---- Medical Bay, with natural regeneration off so only it can heal
            BlockPos pc = piece.world(LCorpRuinsPiece.PC_X, 1, LCorpRuinsPiece.PC_Z);
            if (w == 690) {
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION).set(false, server);
                p.removeAllEffects();
                p.teleportTo(pc.getX() + 0.5 - 2, pc.getY(), pc.getZ() + 0.5);
                e.setUpgrade(server, "medical_bay", 0);
                p.setHealth(8);
            }
            if (w == 760) {
                log("upkeep: by the PC without Medical Bay: health 8 -> " + p.getHealth() + " in 70 ticks");
                e.setUpgrade(server, "medical_bay", 1);
                p.setHealth(8);
            }
            if (w == 830) {
                log("upkeep: by the PC with Medical Bay: health 8 -> " + p.getHealth() + " in 70 ticks");
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION).set(true, server);
            }
            // ---- Refinery II: cheaper bottle, more healing, every other drink no stack
            if (w == 840) {
                p.removeAllEffects();
                p.getPersistentData().remove("pmIntox");
                p.getPersistentData().remove("pmIntoxSkip");
                e.setUpgrade(server, "refinery", 0);
                log("upkeep: a bottle costs " + com.slop.projectminecraft.ruins.Facility.tapCost(server) + " PE without Refinery");
                e.setUpgrade(server, "refinery", 2);
                log("upkeep: a bottle costs " + com.slop.projectminecraft.ruins.Facility.tapCost(server) + " PE with Refinery II");
            }
            if (w >= 845 && w < 885 && (w - 845) % 10 == 0) {
                p.setHealth(2);
                com.slop.projectminecraft.ruins.Intoxication.drink(p);
                log("upkeep: Refinery II drink " + ((w - 845) / 10 + 1) + ": health 2 -> " + p.getHealth() + ", stacks " + com.slop.projectminecraft.ruins.Intoxication.stacks(p));
            }
            if (w == 890) {
                p.removeAllEffects();
                p.getPersistentData().remove("pmIntox");
                p.setGameMode(GameType.SPECTATOR);
            }
        });
    }

    static Vec3 mobLast;
    static boolean mobDone;

    /** The Mountain let out with Suppress and fought down the way a player does (sword blows, not set health): remains about the ruin, then its drops. */
    static void mobFight(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var c = consoleOf(level, "mountain");
            if (w == 0) {
                mobDone = false;
                mobLast = null;
                com.slop.projectminecraft.abno.mountain.MountainBreach.LOG = true;
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100000, 4, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 100000, 9, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD));
                p.teleportTo(c.getBlockPos().getX() + 0.5, c.getBlockPos().getY() + 1, c.getBlockPos().getZ() + 0.5);
                int before = level.getEntitiesOfClass(com.slop.projectminecraft.abno.mountain.Remains.class, p.getBoundingBox().inflate(96)).size();
                c.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.SUPPRESS);
                c.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.SUPPRESS);
                int after = level.getEntitiesOfClass(com.slop.projectminecraft.abno.mountain.Remains.class, p.getBoundingBox().inflate(96)).size();
                log("mob: breached " + (c.event() != null) + "; remains in the ruin " + before + " -> " + after);
            }
            if (w >= 80 && !mobDone && w % 6 == 0) {
                var ms = level.getEntitiesOfClass(com.slop.projectminecraft.abno.mountain.Mountain.class, p.getBoundingBox().inflate(120), m -> m.breach != null);
                if (ms.isEmpty()) {
                    if (c.event() == null) {
                        int faces = 0, smiles = 0;
                        if (mobLast != null) for (var it : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(mobLast, mobLast).inflate(12))) {
                            if (it.getItem().is(com.slop.projectminecraft.abno.mountain.MountainItems.MELTED_FACE.get())) faces += it.getItem().getCount();
                            if (it.getItem().is(com.slop.projectminecraft.abno.mountain.MountainItems.SORROWFUL_SMILE.get())) smiles += it.getItem().getCount();
                        }
                        log("mob: breach over at " + w + ": " + faces + " Melted Faces, " + smiles + " Sorrowful Smiles near where it fell");
                        mobDone = true;
                    }
                    return;
                }
                var m = ms.get(0);
                mobLast = m.position();
                Vec3 f = Vec3.directionFromRotation(0, m.getYRot());
                Vec3 at = m.position().add(f.scale(m.getBbWidth() / 2 + 1.2));
                look(p, at.add(0, 0.2, 0), m.position().add(0, m.getBbHeight() * 0.5, 0));
                p.resetAttackStrengthTicker();
                float hp = m.getHealth();
                p.attack(m);
                if (w % 30 == 0) log("mob: hit " + hp + " -> " + m.getHealth() + " (balls " + m.balls() + ")");
            }
            if (w == 1390) {
                com.slop.projectminecraft.abno.mountain.MountainBreach.LOG = false;
                if (!mobDone) log("mob: not over by the end (event " + (c.event() != null) + ")");
                p.removeAllEffects();
                p.setGameMode(GameType.SPECTATOR);
            }
        });
    }

    /** The gift pity: with no luck at all, the 15th eligible Good work brings it; ineligible works don't count; a gift resets it. */
    static void gifts(Minecraft mc, MinecraftServer server, int w) {
        if (w != 5) return;
        onServer(server, p -> {
            StringBuilder b = new StringBuilder();
            for (int i = 1; i <= 16; i++) {
                if (i == 3) b.append(com.slop.projectminecraft.abno.AbnoProfile.giftLuck(p, "mountain", false, 0f) ? "!" : "-");
                b.append(com.slop.projectminecraft.abno.AbnoProfile.giftLuck(p, "mountain", true, 0f) ? "G" : ".");
            }
            log("gifts: 16 eligible works at 0% (one ineligible at 3): " + b + "; at 100%: " + com.slop.projectminecraft.abno.AbnoProfile.giftLuck(p, "onesin", true, 1f));
        });
    }

    /** Every page of LC-OS at full clearance, each file in each folder, scrolled down a page at a time (screenshots to look over). */
    static final int[][] AUDIT = {{0, 9}, {1, 8}, {2, 9}, {4, 5}, {3, 1}, {5, 1}};

    static void pcAudit(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var e = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (w == 0) {
                p.setGameMode(GameType.CREATIVE);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                for (String a : com.slop.projectminecraft.ruins.Facility.ABNOS) {
                    e.setObservation(a, 4);
                    e.setBeaten(a, true);
                }
                e.log(server, "Dev installed Work Speed I.");
                e.log(server, "Mountain of Smiling Bodies breached containment.");
            }
            if (w == 20) {
                BlockPos pc = piece.world(LCorpRuinsPiece.PC_X, 1, LCorpRuinsPiece.PC_Z);
                p.teleportTo(pc.getX() + 0.5 - 2, pc.getY(), pc.getZ() + 0.5);
                com.slop.projectminecraft.ruins.Facility.open(p, pc);
            }
        });
        var scr = mc.screen instanceof com.slop.projectminecraft.client.ruins.PcScreen ps ? ps : null;
        if (w == 66) grab(mc, "audit_desktop");
        int t = w - 70, slot = 0;
        if (t < 0 || scr == null) return;
        // abnormality files: every tab, two pages each; other files: four pages
        for (int[] f : AUDIT)
            for (int i = 0; i < f[1]; i++) {
                int tabs = f[0] == 0 ? 6 : 1;
                for (int tb = 0; tb < tabs; tb++, slot++) {
                    int k = t - slot * 26;
                    if (k == 0) {
                        scr.tourOpen(f[0], i);
                        if (f[0] == 0) scr.tourTab(tb);
                    }
                    int pages = f[0] == 0 ? 2 : 4;
                    for (int pg = 0; pg < pages; pg++) {
                        if (k == 2 + pg * 6) scr.tourScroll(pg * 110);
                        if (k == 5 + pg * 6) grab(mc, f[0] == 0 ? String.format("audit_%d_%d_t%d_%d", f[0], i, tb, pg) : String.format("audit_%d_%d_%d", f[0], i, pg));
                    }
                }
            }
    }

    static com.slop.projectminecraft.abno.WorkConsoleBlockEntity consoleOf(ServerLevel level, String abno) {
        var box = piece.getBoundingBox();
        for (BlockPos b : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
            if (level.getBlockEntity(b) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity c && abno.equals(c.abno())) return c;
        return null;
    }

    /** The Backward Clock: its look, then the Mountain and Scorched Girl breached and a raid begun by it; one wind rewinds all of
     *  it (no PE), costs half the health and 5 levels and blocks natural regeneration; a second wind the same day is refused. */
    static void clock(Minecraft mc, MinecraftServer server, int w) {
        double[][] cams = {{20, 0, 2.0, 0}, {36, 40, 2.0, 0.4}, {52, 100, 2.0, 0.1}};
        String[] names = {"front", "three_quarter", "side"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                clockAt = new BlockPos(p.blockPosition().getX() - 60, 200, p.blockPosition().getZ() + 40);
                for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
                    level.setBlock(clockAt.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 4; dy++) level.setBlock(clockAt.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                level.setBlock(clockAt, com.slop.projectminecraft.abno.tools.BackwardClock.PORTABLE.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                p.teleportTo(level, clockAt.getX() + 0.5, clockAt.getY(), clockAt.getZ() - 2.5, 0, 0);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(clockAt.getX() + 0.5, clockAt.getY(), clockAt.getZ() - 2);
                level.addFreshEntity(cam);
                gearCam = cam;
            }
            if (clockAt == null) return;
            double px = clockAt.getX() + 0.5, py = clockAt.getY() - 1.0, pz = clockAt.getZ() + 0.5;
            for (double[] c : cams) if (w == (int) c[0] - 4 && gearCam != null) {
                double a = Math.toRadians(c[1]), d = c[2];
                double cx = px - Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                gearCam.moveTo(cx, py + c[3], cz, yaw, 14);
                gearCam.setYHeadRot(yaw);
            }
            if ((w == 80 || w == 200 || w == 455) && clockRaid != null) {
                var near = level.getEntitiesOfClass(net.minecraft.world.entity.raid.Raider.class, new net.minecraft.world.phys.AABB(clockAt).inflate(40));
                log("clock: raid state: active " + clockRaid.isActive() + " stopped " + clockRaid.isStopped() + " started " + clockRaid.isStarted() + ", in the map "
                        + (level.getRaids().getNearbyRaid(clockAt, 128 * 128) != null) + ", raiders near " + near.size() + " linked " + near.stream().filter(r -> r.getCurrentRaid() != null).count());
            }
            if (w == 430 && gearCam != null) {
                gearCam.moveTo(px - 6, py + 3, pz - 8, -35, 20);
                gearCam.setYHeadRot(-35);
            }
            if (w == 70) {
                var mo = consoleOf(level, "mountain");
                var sc = consoleOf(level, "scorched");
                if (mo != null) mo.profile().meltdown(mo, level);
                if (sc != null) sc.profile().meltdown(sc, level);
                // a raid: a few beds round it (a village to raid), then the omen
                for (int i = -2; i <= 2; i++) level.setBlock(clockAt.offset(i * 2, 0, 4), net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState(), 3);
                clockRaid = level.getRaids().createOrExtendRaid(p, clockAt);
                if (clockRaid != null)
                    for (int i = 0; i < 3; i++) {
                        var pil = net.minecraft.world.entity.EntityType.PILLAGER.create(level);
                        clockRaid.joinRaid(1, pil, clockAt.offset(-3 + i * 3, 0, 5), false);
                    }
                log("clock: breached mountain " + (mo != null && mo.breached()) + ", scorched " + (sc != null && sc.breached()) + ", raid " + (clockRaid != null));
            }
            if (w == 460) {
                var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
                p.setExperienceLevels(10);
                p.setHealth(p.getMaxHealth());
                p.getFoodData().setFoodLevel(20);
                int raiders = clockRaid == null ? 0 : clockRaid.getTotalRaidersAlive();
                faithPe = pe.amount();
                log("clock: before: breaches " + com.slop.projectminecraft.abno.tools.BackwardClock.breachCount(level) + ", raiders " + raiders + ", pe " + faithPe);
                p.teleportTo(level, px, clockAt.getY(), pz - 2.0, 0, 0);
                if (gearCam != null) {
                    gearCam.moveTo(px - 1.6, py + 0.4, pz - 1.8, -40, 14);
                    gearCam.setYHeadRot(-40);
                }
                p.getAbilities().invulnerable = false;
                com.slop.projectminecraft.abno.tools.BackwardClock.wind(level, clockAt, p);
                p.getAbilities().invulnerable = true;
                log("clock: after: breaches " + com.slop.projectminecraft.abno.tools.BackwardClock.breachCount(level) + ", raid active " + (clockRaid != null && clockRaid.isActive())
                        + ", raiders " + (clockRaid == null ? 0 : clockRaid.getTotalRaidersAlive()) + ", health " + p.getHealth() + "/" + p.getMaxHealth() + ", levels " + p.experienceLevel
                        + ", rewound " + p.hasEffect(com.slop.projectminecraft.abno.tools.BackwardClock.REWOUND));
            }
            if (w == 670) log("clock: 10 s later, fed: health " + p.getHealth() + " (no natural regeneration), pe " + com.slop.projectminecraft.abno.Enkephalin.get(level).amount() + " (was " + faithPe + ")");
            if (w == 690) {
                float h = p.getHealth();
                int lv = p.experienceLevel;
                com.slop.projectminecraft.abno.tools.BackwardClock.wind(level, clockAt, p);
                log("clock: a second wind the same day: health " + h + " -> " + p.getHealth() + ", levels " + lv + " -> " + p.experienceLevel);
            }
            if (w == 850) {
                if (gearCam != null) gearCam.discard();
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < 690) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (gearCam != null && mc.level != null) {
                var c = mc.level.getEntity(gearCam.getId());
                if (c != null && mc.getCameraEntity() != c) mc.setCameraEntity(c);
            }
        }
        if (w == 690) {
            mc.setCameraEntity(mc.player);
            mc.options.hideGui = false;
        }
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_clock_" + names[i]);
        if (w >= 456 && w < 506 && w % 3 == 0) grab(mc, String.format("tour_clock_wind_%03d", (w - 456) / 3));
        if (w == 440) grab(mc, "tour_clock_raid");
        if (w == 520) grab(mc, "tour_clock_dark");
    }

    static int faithPe;

    /** The tools' portable copies at the Extraction terminal: locked by uses (Old Faith 3 of 5, the Clock never wound), then
     *  unlocked (5 and 1), materials given, the screen open, both bought; and a rewarded sword's faith in its tooltip. */
    static void toolCopies(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            var recipes = com.slop.projectminecraft.abno.ExtractionRecipes.terminal();
            int fi = -1, ci = -1;
            for (int i = 0; i < recipes.size(); i++) {
                String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(recipes.get(i).result().getItem()).getPath();
                if (path.equals("old_faith_and_promise_portable")) fi = i;
                if (path.equals("backward_clock_portable")) ci = i;
            }
            java.util.function.Function<String, Integer> has = id -> p.getInventory().countItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ProjectMinecraft.id(id)));
            if (w == 0) {
                p.setGameMode(GameType.SPECTATOR);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                pe.add(server, 3000 - pe.amount());
                termPos = null;
                var box = piece.getBoundingBox();
                for (BlockPos b : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
                    if (level.getBlockState(b).is(com.slop.projectminecraft.ruins.LCorpBlocks.EXTRACTION_TERMINAL.get())) {
                        termPos = b.immutable();
                        break;
                    }
                p.getInventory().clearContent();
                for (String[] it : new String[][]{{"lapis_block", "2"}, {"gold_ingot", "6"}, {"amethyst_shard", "4"}, {"lead", "1"}, {"clock", "1"}, {"copper_ingot", "8"}, {"mangrove_planks", "6"}, {"redstone", "4"}})
                    p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(it[0])), Integer.parseInt(it[1])));
                pe.addWorks("old_faith", 3 - pe.works("old_faith"));
                pe.addWorks("backward_clock", -pe.works("backward_clock"));
                log("tool copies: terminal " + termPos + ", rows " + recipes.size() + ", old faith row " + fi + ", clock row " + ci);
            }
            if (termPos == null) return;
            if (w == 4) {
                com.slop.projectminecraft.abno.Extraction.buy(p, termPos, fi);
                com.slop.projectminecraft.abno.Extraction.buy(p, termPos, ci);
                log("tool copies: locked (old faith used 3, clock 0): got faith " + has.apply("old_faith_and_promise_portable") + ", clock " + has.apply("backward_clock_portable"));
                pe.addWorks("old_faith", 2);
                pe.addWorks("backward_clock", 1);
            }
            if (w == 10) look(p, Vec3.atCenterOf(termPos).add(0, 1.2, 2.5), Vec3.atCenterOf(termPos));
            if (w == 30) com.slop.projectminecraft.abno.Extraction.send(p, termPos, true);
            if (w == 90) {
                com.slop.projectminecraft.abno.Extraction.buy(p, termPos, fi);
                com.slop.projectminecraft.abno.Extraction.buy(p, termPos, ci);
                log("tool copies: unlocked (5 and 1): got faith " + has.apply("old_faith_and_promise_portable") + ", clock " + has.apply("backward_clock_portable") + ", PE left " + pe.amount());
                var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
                com.slop.projectminecraft.abno.tools.OldFaith.setFaith(sword, 2);
                p.getInventory().add(sword);
            }
        });
        if (w == 70) grab(mc, "tour_tool_copies_terminal");
        if (w == 100 && mc.player != null) {
            var sword = mc.player.getInventory().items.stream().filter(i -> i.is(net.minecraft.world.item.Items.DIAMOND_SWORD)).findFirst().orElse(null);
            if (sword != null) log("tool copies: sword tooltip " + sword.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player,
                    net.minecraft.world.item.TooltipFlag.NORMAL).stream().map(c -> c.getString()).toList());
        }
        if (w == 110 && mc.screen != null) mc.setScreen(null);
    }

    /** The tool rooms in a fresh ruin (both doors from the corridor, both rooms inside), then the Clock's secret: a sword with
     *  100 durability left lost to Old Faith, the room's Clock wound the same day (nothing breached), the sword back at 50. */
    static void toolRooms(Minecraft mc, MinecraftServer server, int w) {
        int fz = LCorpRuinsPiece.FAITH_Z, cz = LCorpRuinsPiece.CLOCK_Z, x0 = LCorpRuinsPiece.TOOL_X0, hw = LCorpRuinsPiece.HALL_W;
        int ofx = (x0 + hw) / 2;
        double fx = ofx + 0.5;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                level.setDayTime(6000);
                p.setGameMode(GameType.SPECTATOR);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                StringBuilder sb2 = new StringBuilder();
                for (int y = 0; y <= 6; y++) sb2.append(y).append(":").append(level.getBlockState(piece.world(ofx, y, fz)).getBlock().getDescriptionId().replace("block.", "")).append(" ");
                log("tool rooms: column at the orb " + piece.world(ofx, LCorpRuinsPiece.ORB_Y, fz) + " " + sb2);
                log("tool rooms: orb " + level.getBlockState(piece.world(ofx, LCorpRuinsPiece.ORB_Y, fz)).getBlock()
                        + ", clock " + level.getBlockState(piece.world(x0 + 2, 2, cz)).getBlock());
            }
            if (w == 2) {
                // unit 6's lever, pulled: its door should open through the wall
                var lp = piece.world(hw + 1, 2, fz - 1);
                var ls = level.getBlockState(lp);
                if (ls.getBlock() instanceof net.minecraft.world.level.block.LeverBlock lv) lv.pull(ls, level, lp, null);
                look(p, at(hw + 6.5, 3.2, fz - 6), at(hw + 0.5, 2.0, (fz + cz) / 2.0));                 // the two doors from the corridor
            }
            if (w == 6) {
                var d = level.getBlockState(piece.world(hw, 1, fz - 2));
                log("tool rooms: lever " + level.getBlockState(piece.world(hw + 1, 2, fz - 1)).getBlock() + ", door 6 open "
                        + (d.hasProperty(net.minecraft.world.level.block.DoorBlock.OPEN) && d.getValue(net.minecraft.world.level.block.DoorBlock.OPEN))
                        + ", orb facing " + level.getBlockState(piece.world(ofx, LCorpRuinsPiece.ORB_Y, fz)).getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING));
            }
            if (w == 40) look(p, at(hw + 3.5, 3.0, fz + 1.5), at(fx, 2.6, fz + 0.5));                         // unit 6 through its window
            if (w == 80) look(p, at(hw - 1.5, 2.6, cz - 2.5), at(x0 + 2.5, 2.3, cz + 0.5));                    // inside unit 7
            if (w == 120) {
                // the secret: a worn sword lost to the orb, then the Clock wound the same day
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                p.setExperienceLevels(30);
                p.teleportTo(level, at(fx, 1, fz - 2).x, at(fx, 1, fz - 2).y, at(fx, 1, fz - 2).z, 0, 0);
                var sword = faithSword(level);
                sword.setDamageValue(sword.getMaxDamage() - 100);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
                var be = level.getBlockEntity(piece.world(ofx, LCorpRuinsPiece.ORB_Y, fz)) instanceof com.slop.projectminecraft.abno.tools.OldFaith.OrbEntity o ? o : null;
                com.slop.projectminecraft.abno.tools.OldFaith.FORCE = false;
                if (be != null) be.offerAndStart(p, net.minecraft.world.InteractionHand.MAIN_HAND);
                log("tool rooms: a sword with 100 durability left offered: orb " + (be != null));
            }
            if (w == 250) {
                com.slop.projectminecraft.abno.tools.OldFaith.FORCE = null;
                log("tool rooms: after the turn: swords " + p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND_SWORD)
                        + ", lost today " + com.slop.projectminecraft.abno.tools.OldFaith.lostToday(p));
                p.getAbilities().invulnerable = false;
                com.slop.projectminecraft.abno.tools.BackwardClock.wind(level, piece.world(x0 + 2, 2, cz), p);
                p.getAbilities().invulnerable = true;
                var back = p.getInventory().items.stream().filter(i -> i.is(net.minecraft.world.item.Items.DIAMOND_SWORD)).findFirst().orElse(null);
                log("tool rooms: after the wind: sword back " + (back != null) + (back == null ? "" : ", durability left " + (back.getMaxDamage() - back.getDamageValue())
                        + ", enchantments " + back.getTagEnchantments().size()) + ", health " + p.getHealth() + ", levels " + p.experienceLevel);
            }
            if (w == 400) {
                p.getAbilities().invulnerable = false;
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < 120) mc.options.hideGui = true;
        if (w == 34) grab(mc, "tour_tool_rooms_doors");
        if (w == 74) grab(mc, "tour_tool_rooms_faith");
        if (w == 114) grab(mc, "tour_tool_rooms_clock");
        if (w == 120) mc.options.hideGui = false;
    }

    static com.slop.projectminecraft.abno.scorched.ScorchedBreach sb;
    static int sbStage, sbAt, sbShot;
    static net.minecraft.world.entity.animal.IronGolem sbGolem;
    static net.minecraft.world.entity.Entity sbCam;

    /**
     * Scorched Girl's breach, four times over: (a) she marks the player waiting in the corridor (a match over their head), walks
     * out of unit 4 to them, ignites 6 blocks away and explodes (an iron golem beside them takes the blast); (b) she breaches again
     * and is suppressed with magic before she gets there (PE paid); (c) her mark leaves the ruin: she heads for the main room and
     * explodes there; (d) One Sin's Confess (the player at his console) calms her mid-walk.
     */
    static void scorchedBreach(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        int c = LCorpRuinsPiece.SCORCHED_Z;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            BlockPos consolePos = piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4);
            var be = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b ? b : null;
            if (be == null) {
                if (w % 40 == 0) log("scorched breach: no console at " + consolePos);
                return;
            }
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (w == 0) {
                sbStage = 0;
                sbShot = 0;
                com.slop.projectminecraft.abno.scorched.ScorchedBreach.LOG = true;
                server.setDifficulty(Difficulty.NORMAL, true);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                look(p, at(37.0, 2.62, 21.5), at(40.5, 2.0, 34.5));
                be.profile().keepInUnit(be, level);
            }
            if (w == 8) {
                sbGolem = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(level);
                Vec3 g = at(44.2, 1.0, 21.5);
                sbGolem.moveTo(g.x, g.y, g.z, 0, 0);
                sbGolem.setNoAi(true);
                level.addFreshEntity(sbGolem);
            }
            // (a) the breach and the blast
            if (w == 20) {
                be.profile().meltdown(be, level);
                sb = be.event() instanceof com.slop.projectminecraft.abno.scorched.ScorchedBreach x ? x : null;
                log("scorched breach a: started " + (sb != null) + " marked " + (sb != null && sb.marked() != null ? sb.marked().getName().getString() : "none")
                        + " golem " + hp(sbGolem));
            }
            if (sbStage <= 3 && sb != null && w % 40 == 0 && sb.girl() != null)
                log("scorched breach " + "abcd".charAt(sbStage) + ": t " + w + " phase " + sb.phaseName() + " she is " + String.format("%.1f", sb.girl().distanceTo(p)) + " from the player, hp "
                        + hp(sb.girl()) + " marked " + (sb.marked() != null ? sb.marked().getName().getString() : "none") + " anim " + com.slop.projectminecraft.abno.scorched.ScorchedGirl.ANIMS[sb.girl().anim()]);
            if (sbStage <= 3 && sb != null && !sb.outcome.isEmpty() && sbAt == 0) {
                log("scorched breach " + "abcd".charAt(sbStage) + ": over (" + sb.outcome + ") at t " + w + ", golem " + hp(sbGolem) + ", player hp " + p.getHealth() + ", PE " + pe.amount()
                        + ", qliphoth " + be.qliphoth() + ", she's home " + (sb.girl() != null && be.cell().contains(sb.girl().position())));
                sbAt = w + 50;
            }
            if (sbAt > 0 && w == sbAt) {
                sbAt = 0;
                sbStage++;
                if (sbStage == 1) {
                    // (b) again, suppressed with magic halfway
                    look(p, at(37.0, 2.62, 21.5), at(40.5, 2.0, 34.5));
                    be.profile().meltdown(be, level);
                    sb = be.event() instanceof com.slop.projectminecraft.abno.scorched.ScorchedBreach x ? x : null;
                    log("scorched breach b: started, PE " + pe.amount());
                } else if (sbStage == 2) {
                    // (c) her mark leaves the ruin
                    be.profile().meltdown(be, level);
                    sb = be.event() instanceof com.slop.projectminecraft.abno.scorched.ScorchedBreach x ? x : null;
                    p.setGameMode(GameType.SPECTATOR);   // nobody she can mark: she makes for the main room
                    look(p, at(31.5, 3.6, 26.0), at(25.0, 1.2, 21.5));
                    // a camera stand in the main room, watching her come in from the corridor and go off by the tank
                    if (false) {
                    var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                    cam.setInvisible(true);
                    cam.setNoGravity(true);
                    Vec3 cp = at(30.5, 1.6, 26.0), tgt = at(28.0, 1.0, 20.0);
                    float yaw = (float) Math.toDegrees(Math.atan2(-(tgt.x - cp.x), tgt.z - cp.z));
                    cam.moveTo(cp.x, cp.y, cp.z, yaw, 12);
                    cam.setYHeadRot(yaw);
                    level.addFreshEntity(cam);
                    sbCam = cam;
                    }
                    log("scorched breach c: started, the player is a spectator (unmarkable)");
                } else if (sbStage == 3) {
                    if (sbCam != null) sbCam.discard();
                    // (d) Confess: the player at One Sin's console while she's out
                    look(p, at(43.6, 2.62, LCorpRuinsPiece.UNIT_Z[0] - 1.5), at(44.5, 1.4, LCorpRuinsPiece.UNIT_Z[0] - 3.5));
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying = false;
                    p.onUpdateAbilities();
                    be.profile().meltdown(be, level);
                    sb = be.event() instanceof com.slop.projectminecraft.abno.scorched.ScorchedBreach x ? x : null;
                    pe.setObservation("onesin", 4);
                    log("scorched breach d: started, marked " + (sb != null && sb.marked() != null ? sb.marked().getName().getString() : "none"));
                } else if (sbStage == 4) {
                    log("scorched breach: all done");
                    com.slop.projectminecraft.abno.scorched.ScorchedBreach.LOG = false;
                    if (sbGolem != null) sbGolem.discard();
                }
            }
            if (sbStage == 1 && sb != null && sb.outcome.isEmpty() && sb.girl() != null && sb.girl().distanceTo(p) < 16 && w % 10 == 0) {
                boolean hit = sb.girl().hurt(level.damageSources().magic(), 9);
                log("scorched breach b: magic 9 (x2) on her: " + hit + " hp " + hp(sb.girl()));
            }
            if (sbStage == 3 && sb != null && sb.outcome.isEmpty() && !OS_STARTED[0] && sb.girl() != null && sb.girl().distanceTo(p) < 30) {
                OS_STARTED[0] = true;
                var os = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, LCorpRuinsPiece.UNIT_Z[0] - 4));
                com.slop.projectminecraft.abno.onesin.OneSinProfile.tourForce = true;
                os.resetCooldown();
                log("scorched breach d: One Sin confessing " + os.profile().confessing(os, level));
                os.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.REPRESSION);
            }
            if (sbStage == 4 && OS_STARTED[0]) {
                OS_STARTED[0] = false;
                com.slop.projectminecraft.abno.onesin.OneSinProfile.tourForce = false;
            }
        });
        if (w == 2) mc.options.hideGui = true;
        if (w == 14) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        // (c): watch from the camera stand while the player is away; back to the player after
        if (mc.level != null) {
            var camE = sbStage == 2 && sbCam != null ? mc.level.getEntity(sbCam.getId()) : null;
            if (w >= 14 && sbStage <= 3) mc.options.setCameraType(sbStage == 2 ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
            if (camE != null && mc.getCameraEntity() != camE) mc.setCameraEntity(camE);
            else if (camE == null && sbStage != 2 && mc.player != null && mc.getCameraEntity() != mc.player) mc.setCameraEntity(mc.player);
        }
        // shots: the first breach every 20 ticks, the rest every 40
        if (w >= 30 && sbStage <= 3 && w % (sbStage == 0 ? 20 : 40) == 0) grab(mc, String.format("tour_scorched_breach_%s_%04d", "abcd".charAt(sbStage), w));
        if (sbStage == 4 && sbAt == 0) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
    }
    static final boolean[] OS_STARTED = {false};

    static net.minecraft.world.entity.Entity oneSin, oneSinCam;
    static BlockPos oneSinPad;

    /**
     * One Sin in his chapel (unit 1): through the window and from inside, his console (no Qliphoth: "X"), a Bad work (walking
     * away: he turns away), a perfect work (forced) curing poison and slowness (the benediction), a forced level-3 sin (6 levels
     * gone, the lights out), then a staged Dreaming Current breach: his works read Confess, and one purges the sea. Last, the
     * retrofit rebuilds the chapel on an old ruin.
     */
    static void oneSinUnit(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.ONE_SIN_UNIT];
        var OS = com.slop.projectminecraft.abno.onesin.OneSinProfile.class;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            BlockPos consolePos = piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4);
            var be = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b ? b : null;
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (be == null) {
                if (w % 40 == 0) log("onesin unit: no console at " + consolePos + " (" + level.getBlockState(consolePos) + ")");
                return;
            }
            var him = level.getEntitiesOfClass(com.slop.projectminecraft.abno.onesin.OneSin.class, be.cell());
            String anim = him.isEmpty() ? "none" : com.slop.projectminecraft.abno.onesin.OneSin.ANIMS[him.get(0).anim()];
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                p.setGameMode(GameType.CREATIVE);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                pe.add(server, 300 - pe.amount());
                pe.setObservation("onesin", 4);
                look(p, at(37.2, 2.4, c + 0.5), at(52.5, 3.0, c + 0.5));
                log("onesin unit: console " + be.profile().id + " qliphoth " + be.qliphoth() + "/" + be.profile().maxQliphoth + " cell " + be.cell());
            }
            if (w == 6) be.profile().keepInUnit(be, level);
            if (w == 24) log("onesin unit: resident " + him.size() + " anim " + anim);
            if (w == 26) look(p, at(46.8, 2.6, c + 3.6), at(53.5, 3.3, c - 0.2));
            if (w == 44) look(p, at(46.6, 2.6, c - 1.5), at(44.5, 1.4, c - 3.5));
            if (w == 46) be.sendState(p, true);
            if (w == 64) look(p, at(46.6, 2.6, c - 1.5), at(53.5, 3.3, c + 0.5));
            // a Bad work: start Instinct, then walk away (what's left fails)
            if (w == 70) {
                be.resetCooldown();
                be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSTINCT);
                log("onesin unit: instinct started, anim " + anim);
            }
            if (w == 74) look(p, at(30.5, 2.6, c + 0.5), at(20.5, 1.6, c + 0.5));   // walks away (out of reach)
            if (w == 176) {
                log("onesin unit: walked-away work result " + be.successes() + " boxes, anim " + anim);
                look(p, at(46.6, 2.6, c - 1.5), at(53.5, 3.3, c + 0.5));
            }
            // a perfect work cures what ails you, everyone in the ruin
            if (w == 186) {
                p.addEffect(new MobEffectInstance(MobEffects.POISON, 600, 0));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 1));
                com.slop.projectminecraft.abno.onesin.OneSinProfile.tourForce = true;
                be.resetCooldown();
                be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.ATTACHMENT);
            }
            if (w == 292) log("onesin unit: perfect work " + be.successes() + "/15, effects " + p.getActiveEffects().stream().map(e -> e.getEffect().getRegisteredName()).toList() + " anim " + anim);
            // the level-3 sin (forced)
            if (w == 330) {
                com.slop.projectminecraft.abno.onesin.OneSinProfile.SIN_CHANCE = 1f;
                p.setExperienceLevels(10);
                be.resetCooldown();
                be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSIGHT);
            }
            if (w == 436) {
                com.slop.projectminecraft.abno.onesin.OneSinProfile.SIN_CHANCE = 0.02f;
                com.slop.projectminecraft.abno.onesin.OneSinProfile.tourForce = false;
                log("onesin unit: level-3 sin: levels " + p.experienceLevel + " (from 10), darkness " + p.hasEffect(MobEffects.DARKNESS));
                p.removeEffect(MobEffects.DARKNESS);
            }
            // Confess: the Dreaming Current breaches, his works read Confess, one purges the sea
            if (w == 450) {
                var dc = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.DREAMING_UNIT] - 4));
                dc.profile().meltdown(dc, level);
                log("onesin unit: breach started, active " + com.slop.projectminecraft.abno.dreaming.DreamingBreach.active(level, be.ruinA()).size() + " confessing " + be.profile().confessing(be, level));
                p.setGameMode(GameType.CREATIVE);
            }
            if (w == 530) {
                var bs = com.slop.projectminecraft.abno.dreaming.DreamingBreach.active(level, be.ruinA());
                log("onesin unit: before confession pools " + bs.stream().map(b -> b.poolCount()).toList());
                be.resetCooldown();
                be.sendState(p, true);
            }
            if (w == 550) be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.REPRESSION);
            if (w == 658) {
                var bs = com.slop.projectminecraft.abno.dreaming.DreamingBreach.active(level, be.ruinA());
                log("onesin unit: after confession " + be.successes() + "/15, pools " + bs.stream().map(b -> b.poolCount()).toList() + " penitent "
                        + bs.stream().map(b -> b.penitent()).toList() + " anim " + anim);
                bs.forEach(b -> b.stop());
            }
            if (w == 700) {
                var fr = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT] - 4));
                level.setBlock(consolePos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                boolean done = LCorpRuinsPiece.retrofitOneSin(level, fr.getBlockPos());
                var again = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b2 ? b2.profile().id : "none";
                log("onesin unit: retrofit done " + done + " console now " + again);
            }
        });
        if (w == 2) mc.options.hideGui = true;
        if (w == 30) grab(mc, "tour_onesin_unit_window");
        if (w == 42) grab(mc, "tour_onesin_unit_inside");
        if (w == 58) grab(mc, "tour_onesin_unit_console");
        if (w == 62) mc.setScreen(null);
        if (w == 140) grab(mc, "tour_onesin_unit_working");
        if (w == 180 || w == 186) grab(mc, "tour_onesin_unit_indifferent_" + w);
        if (w >= 280 && w <= 330 && w % 6 == 0) grab(mc, "tour_onesin_unit_bene_" + w);
        if (w == 428 || w == 440) grab(mc, "tour_onesin_unit_sin_" + w);
        if (w == 520) grab(mc, "tour_onesin_unit_breach");
        if (w == 545) grab(mc, "tour_onesin_unit_confess_screen");
        if (w == 548) mc.setScreen(null);
        if (w == 650 || w == 662) grab(mc, "tour_onesin_unit_confessed_" + w);
        if (w == 730) mc.options.hideGui = false;
    }

    /**
     * One Sin from every side (a camera stand circling him, a villager beside him for size), then each animation from three
     * quarters, a frame every 2 ticks (played on the client's copy, so the frames line up): tour_onesin_<anim>_NNN.
     */
    static void oneSinLook(Minecraft mc, MinecraftServer server, int w) {
        // camera stops: tick, angle round him (0 = in front), distance, height of the eye above his feet
        double[][] cams = {{8, 0, 6.5, 2.2}, {22, 45, 6.5, 2.4}, {36, 90, 6.5, 2.2}, {50, 180, 6.5, 2.2}, {64, 270, 6.5, 2.2}, {78, 20, 4.2, 1.6},
                {92, 0, 9.5, 1.7}, {106, 30, 6.0, 2.3}};
        String[] names = {"front", "three_quarter", "side", "back", "side2", "close_up", "with_villager", "anims"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) oneSinPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 40);
            BlockPos c = oneSinPad;
            if (c == null) return;
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.SPECTATOR);
                for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
                    level.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 8; dy++) level.setBlock(c.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                var o = com.slop.projectminecraft.registry.ModEntities.ONE_SIN.get().create(level);
                o.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 180, 0);
                o.setYBodyRot(180);
                o.setYHeadRot(180);
                level.addFreshEntity(o);
                oneSin = o;
                var v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                v.moveTo(c.getX() + 2.6, c.getY(), c.getZ() + 0.5, 180, 0);
                v.setNoAi(true);
                level.addFreshEntity(v);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(c.getX() + 0.5, c.getY(), c.getZ() - 6);
                level.addFreshEntity(cam);
                oneSinCam = cam;
                p.teleportTo(level, c.getX() + 0.5, c.getY() + 3, c.getZ() - 8, 0, 10);
                log("onesin: spawned at " + o.position() + " villager beside for size");
            }
            for (double[] k : cams) if (w == (int) k[0] - 4 && oneSinCam != null) {
                double a = Math.toRadians(k[1]), d = k[2];
                double px = c.getX() + 0.5, pz = c.getZ() + 0.5;
                double cx = px - Math.sin(a) * d * -1, cz = pz - Math.cos(a) * d;   // he faces -z
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                double eye = c.getY() + k[3] - 1.78;
                float pitch = (float) Math.toDegrees(Math.atan2((c.getY() + 2.1) - (eye + 1.78), Math.hypot(px - cx, pz - cz))) * -1;
                oneSinCam.moveTo(cx, eye, cz, yaw, pitch);
                oneSinCam.setYHeadRot(yaw);
            }
            if (w == 555) {
                if (oneSin != null) oneSin.discard();
                if (oneSinCam != null) oneSinCam.discard();
                level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(c).inflate(8)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < 555) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (oneSinCam != null && mc.level != null) {
                var cam = mc.level.getEntity(oneSinCam.getId());
                if (cam != null && mc.getCameraEntity() != cam) mc.setCameraEntity(cam);
            }
        }
        for (int i = 0; i < cams.length - 1; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_onesin_" + names[i]);
        // the animations, on the client's copy: idle 60 ticks, listening 40, benediction 110, indifferent 50 (+ holds)
        int[][] anims = {{120, 0, 60}, {190, 1, 40}, {240, 2, 112}, {362, 3, 56}};
        String[] an = {"idle", "listening", "benediction", "indifferent"};
        if (mc.level != null && oneSin != null) {
            var o = mc.level.getEntity(oneSin.getId());
            if (o instanceof com.slop.projectminecraft.abno.onesin.OneSin os)
                for (int i = 0; i < anims.length; i++) {
                    int start = anims[i][0], len = anims[i][2];
                    if (w == start) os.setAnim(anims[i][1]);
                    if (w >= start && w < start + len && (w - start) % 2 == 0) grab(mc, String.format("tour_onesin_%s_%03d", an[i], (w - start) / 2));
                }
        }
        if (w == 554) mc.setCameraEntity(mc.player);
        if (w == 556) mc.options.hideGui = false;
    }

    static net.minecraft.world.entity.Entity mountain, mountainCam;
    static BlockPos mountainPad;
    /** Its animations in the look stop: {level, anim, ticks}. */
    static final int[][] MOUNTAIN_SEGS = {{0, 0, 40}, {0, 1, 30}, {1, 2, 36}, {1, 3, 16}, {2, 2, 36}, {2, 4, 52}, {3, 2, 36}, {3, 5, 24}, {3, 6, 27},
            {3, 7, 44}, {3, 8, 28}, {3, 9, 20}, {3, 10, 40}};
    static final int MOUNTAIN_ANIM0 = 110;

    /**
     * The Mountain from every side at level 1, at level 3 and curled up (level 0), a villager beside it for size; then each
     * animation at its level from three quarters, a frame every 2 ticks: tour_mountain_<anim>_<level>_NNN.
     */
    static void mountainLook(Minecraft mc, MinecraftServer server, int w) {
        // camera stops: tick, angle round it (0 = in front), distance, eye height, level
        double[][] cams = {{14, 0, 8.0, 2.8, 1}, {28, 45, 8.0, 3.6, 1}, {42, 90, 8.0, 2.8, 1}, {56, 180, 8.0, 2.8, 1}, {70, 35, 13.5, 5.5, 3}, {84, 160, 13.5, 5.5, 3}, {98, 20, 7.0, 2.6, 0}};
        String[] names = {"front", "three_quarter", "side", "back", "level3", "level3_back", "level0"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) mountainPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 50);
            BlockPos c = mountainPad;
            if (c == null) return;
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.SPECTATOR);
                for (int dx = -16; dx <= 16; dx++) for (int dz = -16; dz <= 16; dz++) {
                    level.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 14; dy++) level.setBlock(c.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                var o = com.slop.projectminecraft.registry.ModEntities.MOUNTAIN.get().create(level);
                o.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 180, 0);
                o.setYBodyRot(180);
                o.setYHeadRot(180);
                o.setBalls(1);
                level.addFreshEntity(o);
                mountain = o;
                var v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                v.moveTo(c.getX() - 4.6, c.getY(), c.getZ() - 1.0, 180, 0);
                v.setNoAi(true);
                level.addFreshEntity(v);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(c.getX() + 0.5, c.getY(), c.getZ() - 8);
                level.addFreshEntity(cam);
                mountainCam = cam;
                p.teleportTo(level, c.getX() + 0.5, c.getY() + 4, c.getZ() - 12, 0, 10);
                log("mountain: spawned at " + o.position());
            }
            if (mountain instanceof com.slop.projectminecraft.abno.mountain.Mountain mo) {
                for (double[] k : cams) if (w == (int) k[0] - 6) mo.setBalls((int) k[4]);
                int t0 = MOUNTAIN_ANIM0;
                for (int[] sgm : MOUNTAIN_SEGS) {
                    if (w == t0 - 2) mo.setBalls(sgm[0]);
                    t0 += sgm[2];
                }
            }
            for (double[] k : cams) if (w == (int) k[0] - 4 && mountainCam != null) {
                double a = Math.toRadians(k[1]), d = k[2];
                double px = c.getX() + 0.5, pz = c.getZ() + 0.5 + (k[4] >= 3 ? 1.8 : 0);
                double cx = px - Math.sin(a) * d * -1, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                double eye = c.getY() + k[3] - 1.78;
                float pitch = (float) Math.toDegrees(Math.atan2((c.getY() + 1.5) - (eye + 1.78), Math.hypot(px - cx, pz - cz))) * -1;
                mountainCam.moveTo(cx, eye, cz, yaw, pitch);
                mountainCam.setYHeadRot(yaw);
            }
            if (w == MOUNTAIN_ANIM0 - 6 && mountainCam != null) {
                // the animations: a near-side view (as LobCorp shows it), wide and tall enough for the tower; the villager would block it
                level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(c).inflate(10)).forEach(net.minecraft.world.entity.Entity::discard);
                double a = Math.toRadians(-68), d = 15;
                double px = c.getX() + 0.5, pz = c.getZ() + 2.0;
                double cx = px + Math.sin(a) * d, cz = pz - Math.cos(a) * d;
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                double eye = c.getY() + 5.5 - 1.78;
                float pitch = (float) Math.toDegrees(Math.atan2((c.getY() + 3.2) - (eye + 1.78), Math.hypot(px - cx, pz - cz))) * -1;
                mountainCam.moveTo(cx, eye, cz, yaw, pitch);
                mountainCam.setYHeadRot(yaw);
            }
            if (w == 555) {
                if (mountain != null) mountain.discard();
                if (mountainCam != null) mountainCam.discard();
                level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(c).inflate(10)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < 555) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (mountainCam != null && mc.level != null) {
                var cam = mc.level.getEntity(mountainCam.getId());
                if (cam != null && mc.getCameraEntity() != cam) mc.setCameraEntity(cam);
            }
        }
        for (int i = 0; i < cams.length; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_mountain_" + names[i]);
        if (mc.level != null && mountain != null && mc.level.getEntity(mountain.getId()) instanceof com.slop.projectminecraft.abno.mountain.Mountain mo) {
            int t0 = MOUNTAIN_ANIM0;
            for (int[] sgm : MOUNTAIN_SEGS) {
                if (w == t0) mo.setAnim(sgm[1]);
                if (w >= t0 && w < t0 + sgm[2] && (w - t0) % 2 == 0)
                    grab(mc, String.format("tour_mountain_%s_%d_%03d", com.slop.projectminecraft.abno.mountain.Mountain.ANIMS[sgm[1]], sgm[0], (w - t0) / 2));
                t0 += sgm[2];
            }
            int want = mo.balls() == 0 ? 0 : 2;   // the angle shots: curled up at level 0, walking otherwise
            if (w < MOUNTAIN_ANIM0 && w % 10 == 0 && mo.anim() != want) mo.setAnim(want);
        }
        if (w == 554) mc.setCameraEntity(mc.player);
        if (w == 556) mc.options.hideGui = false;
    }

    static net.minecraft.world.entity.Entity scorched, scorchedCam;
    static BlockPos scorchedPad;

    static void scorchedLook(Minecraft mc, MinecraftServer server, int w) {
        // camera stops: tick, angle round him (0 = in front), distance, height of the eye above his feet
        double[][] cams = {{8, 0, 3.4, 1.1}, {22, 45, 3.4, 1.2}, {36, 90, 3.4, 1.1}, {50, 180, 3.4, 1.1}, {64, 270, 3.4, 1.1}, {78, 20, 2.0, 1.2},
                {92, 0, 5.5, 1.3}, {106, 30, 3.2, 1.1}};
        String[] names = {"front", "three_quarter", "side", "back", "side2", "close_up", "with_villager", "anims"};
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) scorchedPad = new BlockPos(p.blockPosition().getX(), 200, p.blockPosition().getZ() + 40);
            BlockPos c = scorchedPad;
            if (c == null) return;
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                p.setGameMode(GameType.SPECTATOR);
                for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
                    level.setBlock(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    for (int dy = 0; dy < 8; dy++) level.setBlock(c.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                var o = com.slop.projectminecraft.registry.ModEntities.SCORCHED_GIRL.get().create(level);
                o.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 180, 0);
                o.setYBodyRot(180);
                o.setYHeadRot(180);
                level.addFreshEntity(o);
                scorched = o;
                var v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                v.moveTo(c.getX() - 1.7, c.getY(), c.getZ() + 2.7, 180, 0);
                v.setNoAi(true);
                level.addFreshEntity(v);
                var cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.moveTo(c.getX() + 0.5, c.getY(), c.getZ() - 6);
                level.addFreshEntity(cam);
                scorchedCam = cam;
                p.teleportTo(level, c.getX() + 0.5, c.getY() + 3, c.getZ() - 8, 0, 10);
                log("scorched: spawned at " + o.position() + " villager beside for size");
            }
            for (double[] k : cams) if (w == (int) k[0] - 4 && scorchedCam != null) {
                double a = Math.toRadians(k[1]), d = k[2];
                double px = c.getX() + 0.5, pz = c.getZ() + 0.5;
                double cx = px - Math.sin(a) * d * -1, cz = pz - Math.cos(a) * d;   // he faces -z
                float yaw = (float) Math.toDegrees(Math.atan2(-(px - cx), pz - cz));
                double eye = c.getY() + k[3] - 1.78;
                float pitch = (float) Math.toDegrees(Math.atan2((c.getY() + 0.85) - (eye + 1.78), Math.hypot(px - cx, pz - cz))) * -1;
                scorchedCam.moveTo(cx, eye, cz, yaw, pitch);
                scorchedCam.setYHeadRot(yaw);
            }
            if (w == 555) {
                if (scorched != null) scorched.discard();
                if (scorchedCam != null) scorchedCam.discard();
                level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, new net.minecraft.world.phys.AABB(c).inflate(8)).forEach(net.minecraft.world.entity.Entity::discard);
                p.setGameMode(GameType.CREATIVE);
            }
        });
        if (w >= 4 && w < 555) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (scorchedCam != null && mc.level != null) {
                var cam = mc.level.getEntity(scorchedCam.getId());
                if (cam != null && mc.getCameraEntity() != cam) mc.setCameraEntity(cam);
            }
        }
        for (int i = 0; i < cams.length - 1; i++) if (w == (int) cams[i][0] + 6) grab(mc, "tour_scorched_" + names[i]);
        // the animations, on the client's copy: idle 60 ticks, listening 40, benediction 110, indifferent 50 (+ holds)
        int[][] anims = {{120, 0, 40}, {170, 1, 40}, {220, 2, 40}, {270, 3, 104}};
        String[] an = {"idle", "cower", "walk", "ignite"};
        if (mc.level != null && scorched != null) {
            var o = mc.level.getEntity(scorched.getId());
            if (o instanceof com.slop.projectminecraft.abno.scorched.ScorchedGirl os)
                for (int i = 0; i < anims.length; i++) {
                    int start = anims[i][0], len = anims[i][2];
                    if (w == start) {
                        os.setAnim(anims[i][1]);
                        os.setState(i == 3 ? 2 : i == 1 ? 1 : 0);
                    }
                    if (w >= start && w < start + len && (w - start) % 2 == 0) grab(mc, String.format("tour_scorched_%s_%03d", an[i], (w - start) / 2));
                }
        }
        if (mc.level != null && scorched != null && mc.level.getEntity(scorched.getId()) instanceof com.slop.projectminecraft.abno.scorched.ScorchedGirl sg) {
            for (int k = 0; k < 3; k++) if (w == 390 + k * 14) {
                sg.setAnim(0);
                sg.setState(k);
            }
        }
        for (int k = 0; k < 3; k++) if (w == 398 + k * 14) grab(mc, "tour_scorched_state" + (k + 1));
        if (w == 554) mc.setCameraEntity(mc.player);
        if (w == 556) mc.options.hideGui = false;
    }
    static boolean soundLog;

    static void soundLogger() {
        if (soundLog) return;
        soundLog = true;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.sound.PlaySoundEvent e) -> {
            String id = e.getSound() == null ? "" : e.getSound().getLocation().toString();
            if (id.contains("dreaming.") || id.contains("ecstasy.") || id.contains("onesin.") || id.contains("penitence.") || id.contains("scorched.") || id.contains("fourth_match.") || id.contains("mountain.") || id.contains("smile.")
                    || id.contains("siltcurrent.") || id.contains("blind_obsession.") || id.contains("toad.") || id.contains("cavernous_wailing.")) log("sound played: " + id);
        });
    }

    static java.util.List<com.slop.projectminecraft.abno.GCorpSoldier> comrades = new java.util.ArrayList<>();
    static net.minecraft.world.entity.LivingEntity resoHusk, resoGolem;

    static String hp(net.minecraft.world.entity.LivingEntity e) {
        return e == null ? "none" : String.format("%.1f", e.getHealth()) + (e.isAlive() ? "" : "(dead)");
    }

    /**
     * His E.G.O's resonance (scarf, greatcoat, rifle): a fight starting with 3 Torn Memory, Summon Targets (two comrades
     * climb out beside you), a shot through one of them, the Fell Bullet through the other (its burst, Designated Execution,
     * +2 for the kill, the bolt twice as fast), Target Readjustment Fire finishing a weakened golem, and Torn Memory never
     * fading.
     */
    static void fellResonance(Minecraft mc, MinecraftServer server, int w) {
        var rifleItem = com.slop.projectminecraft.abno.FellItems.FELL_BULLET.get();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var R = com.slop.projectminecraft.abno.FellBulletRifle.class;
            if (w == 0) {
                p.setGameMode(GameType.CREATIVE);
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                BlockPos at = p.blockPosition().offset(30, 0, 60);
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
                gearPad = new BlockPos(at.getX(), y + 4, at.getZ());
                for (int dx = -8; dx <= 8; dx++) for (int dz = -6; dz <= 18; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), com.slop.projectminecraft.warzone.WarzoneBlocks.MUD.get().defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.HELMET.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.COAT.get()));
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(rifleItem));
                p.teleportTo(level, gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 0.5, 0, 4);
            }
            var stack = p.getMainHandItem();
            if (w == 6) {
                log("fell reso resonating " + com.slop.projectminecraft.abno.FellGear.resonating(p) + " memory " + com.slop.projectminecraft.abno.FellBulletRifle.memory(stack));
                // a blow taken: the fight begins
                var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                h.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 3.5, 180, 0);
                h.setNoAi(true);
                level.addFreshEntity(h);
                p.setGameMode(GameType.SURVIVAL);
                p.hurt(level.damageSources().mobAttack(h), 1);
                p.setGameMode(GameType.CREATIVE);
                h.discard();
                log("fell reso fight started: memory " + com.slop.projectminecraft.abno.FellBulletRifle.memory(stack));
            }
            if (w == 12) {
                com.slop.projectminecraft.abno.FellGear.summon(p);
                comrades.clear();
                comrades.addAll(level.getEntitiesOfClass(com.slop.projectminecraft.abno.GCorpSoldier.class, p.getBoundingBox().inflate(10), x -> x.comrade()));
                log("fell reso summoned " + comrades.size() + " comrades, yours: " + comrades.stream().map(c -> com.slop.projectminecraft.abno.FellBulletRifle.ally(p, c)).toList());
                com.slop.projectminecraft.abno.FellGear.summon(p); // again at once: on cooldown
            }
            if (w == 58) {
                // a husk behind the first comrade, the shot through it
                var c = comrades.get(0);
                Vec3 fwd = c.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                resoHusk = net.minecraft.world.entity.EntityType.HUSK.create(level);
                Vec3 hp = c.position().add(fwd.scale(4));
                resoHusk.moveTo(hp.x, c.getY(), hp.z, 180, 0);
                ((net.minecraft.world.entity.Mob) resoHusk).setNoAi(true);
                level.addFreshEntity(resoHusk);
                for (var cc : comrades) cc.setNoAi(true);
            }
            if (w == 60) {
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, comrades.get(0).position().add(0, 1.2, 0));
                p.getCooldowns().removeCooldown(rifleItem);
                stack.getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                com.slop.projectminecraft.abno.FellBulletRifle.fire(p, false);
                p.stopUsingItem();
                log("fell reso shot through a comrade: comrade " + hp(comrades.get(0)) + " husk " + hp(resoHusk) + " memory " + com.slop.projectminecraft.abno.FellBulletRifle.memory(stack));
            }
            if (w == 80) {
                // the Fell Bullet at the other comrade: a loved one's burst, Designated Execution, +2 for the kill
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, comrades.get(1).position().add(0, 1.2, 0));
                p.getCooldowns().removeCooldown(rifleItem);
                com.slop.projectminecraft.abno.FellBulletRifle.setMemory(stack, 5);
                stack.getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                com.slop.projectminecraft.abno.FellBulletRifle.fire(p, true);
                p.stopUsingItem();
                log("fell reso Fell Bullet at a comrade: comrade " + hp(comrades.get(1)) + " execution " + p.hasEffect(com.slop.projectminecraft.abno.FellGear.EXECUTION)
                        + " fell buff " + p.hasEffect(com.slop.projectminecraft.abno.FellGear.FELL_BULLET) + " memory after (spent, +2 a kill) " + com.slop.projectminecraft.abno.FellBulletRifle.memory(stack));
            }
            if (w == 84) {
                // the bolt, twice as fast: a shot now, the rifle ready 8 ticks later
                p.getCooldowns().removeCooldown(rifleItem);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, gearPad.getCenter().add(0, 1, 12));
                stack.getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                com.slop.projectminecraft.abno.FellBulletRifle.fire(p, false);
                p.stopUsingItem();
            }
            if (w == 92) log("fell reso bolt under Designated Execution: still on cooldown after 8 ticks? " + p.getCooldowns().isOnCooldown(rifleItem));
            if (w == 100) {
                // Target Readjustment Fire at 7: a golem left under a quarter of its health is finished
                resoGolem = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(level);
                resoGolem.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 9.5, 180, 0);
                ((net.minecraft.world.entity.Mob) resoGolem).setNoAi(true);
                level.addFreshEntity(resoGolem);
                resoGolem.setHealth(78);
            }
            if (w == 104) {
                p.removeEffect(com.slop.projectminecraft.abno.FellGear.EXECUTION);
                p.removeEffect(com.slop.projectminecraft.abno.FellGear.FELL_BULLET);
                com.slop.projectminecraft.abno.FellBulletRifle.setMemory(stack, 7);
                p.getCooldowns().removeCooldown(rifleItem);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, resoGolem.position().add(0, 1.5, 0));
                stack.getItem().use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
                com.slop.projectminecraft.abno.FellBulletRifle.fire(p, true);
                p.stopUsingItem();
                log("fell reso Target Readjustment at a 78/100 golem: " + hp(resoGolem));
                com.slop.projectminecraft.abno.FellBulletRifle.setMemory(stack, 4);
            }
            if (w == 245) log("fell reso memory 140 ticks after the last shot, in resonance: " + com.slop.projectminecraft.abno.FellBulletRifle.memory(stack) + " (was 4)");
        });
        if (w == 2) {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (w == 14) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 40) grab(mc, "tour_fell_reso_summon");
        if (w == 50) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 61) grab(mc, "tour_fell_reso_through");
        if (w == 82) grab(mc, "tour_fell_reso_burst");
        if (w == 105) grab(mc, "tour_fell_reso_readjust");
        if (w == 108) grab(mc, "tour_fell_reso_readjust2");
        if (w == 248) mc.options.hideGui = true;
    }

    static net.minecraft.world.entity.LivingEntity aimHusk;

    /**
     * Aiming the way a player does (the keys pressed, not the server called): right-click held brings the Fell Bullet up to
     * the eye (aim down the sights), a left-click fires; then Magic Bullet aimed the same way.
     */
    static com.slop.projectminecraft.abno.dreaming.DreamingCurrent dreaming;
    static BlockPos dreamStage;
    /** Each animation's frames (one screenshot a tick) and the extra frames a one-shot holds its last pose. */
    static final int[][] DREAM_FRAMES = {{53, 0}, {27, 0}, {20, 0}, {7, 12}, {27, 0}, {27, 0}, {17, 16}};

    /** The four diagonal camera angles each animation is filmed from (degrees round him; 0 = straight in front). */
    static final int[] DREAM_ANGLES = {45, 135, 225, 315};

    /** -DdreamOnly=cast,delay (gradle) films just those animations (default: all). */
    static boolean dreamPicked(int i) {
        String only = System.getProperty("projectminecraft.tour.dreamOnly", "");
        return only.isEmpty() || java.util.Arrays.asList(only.split(",")).contains(com.slop.projectminecraft.abno.dreaming.DreamingCurrent.ANIMS[i]);
    }

    static int dreamAnimBlock() {
        int n = 3;
        for (int i = 0; i < DREAM_FRAMES.length; i++) if (dreamPicked(i)) n += 2 + DREAM_FRAMES[i][0] + DREAM_FRAMES[i][1] + 3;
        return n;
    }

    static void dreamCamera(ServerPlayer p, int deg) {
        dreamCamera(p, deg, 4.8, 0);
    }

    static void dreamCamera(ServerPlayer p, int deg, double r, double dz) {
        double a = Math.toRadians(deg);
        Vec3 c = new Vec3(dreamStage.getX() + 0.5, dreamStage.getY() + 1.1, dreamStage.getZ() + 0.5 + dz);
        look(p, c.add(Math.sin(a) * r, 1.1 * r / 4.8, Math.cos(a) * r), c);
    }

    /**
     * His model in game on a white stage: every animation filmed a tick at a time from four diagonal angles (frames
     * dc_<anim>_a<deg>_<nn>.png), then eight still views all the way round him (dcround_<deg>.png).
     */
    static void dreamingLook(Minecraft mc, MinecraftServer server, int w) {
        int block = dreamAnimBlock(), orbit = 10 + DREAM_ANGLES.length * block;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                level.setDayTime(6000);
                dreamStage = p.blockPosition().offset(0, 60, -40);
                for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++)
                    level.setBlock(dreamStage.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.WHITE_CONCRETE.defaultBlockState(), 3);
                dreaming = com.slop.projectminecraft.registry.ModEntities.DREAMING_CURRENT.get().create(level);
                dreaming.moveTo(dreamStage.getX() + 0.5, dreamStage.getY(), dreamStage.getZ() + 0.5, 0, 0);
                dreaming.setYBodyRot(0);
                dreaming.setYHeadRot(0);
                dreaming.setNoAi(true);
                dreaming.setNoGravity(true);
                dreaming.setInvulnerable(true);
                level.addFreshEntity(dreaming);
                dreamCamera(p, DREAM_ANGLES[0]);   // in place before the first frames
                // a person-sized yardstick for the size shots (a villager, about a player's height), behind him
                var ref = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                ref.moveTo(dreamStage.getX() + 0.5, dreamStage.getY(), dreamStage.getZ() + 0.5 - 5.6, 0, 0);
                ref.setNoAi(true);
                ref.setInvulnerable(true);
                level.addFreshEntity(ref);
                log("dreaming: spawned " + dreaming);
            }
            for (int k = 0; k < DREAM_ANGLES.length; k++) {
                int t = 10 + k * block;
                if (w == t) dreamCamera(p, DREAM_ANGLES[k]);
                t += 3;
                for (int i = 0; i < DREAM_FRAMES.length; i++) {
                    if (!dreamPicked(i)) continue;
                    if (w == t && dreaming != null) dreaming.setAnim(i);
                    t += 2 + DREAM_FRAMES[i][0] + DREAM_FRAMES[i][1] + 3;
                }
            }
            if (w == orbit && dreaming != null) dreaming.setAnim(com.slop.projectminecraft.abno.dreaming.DreamingCurrent.IDLE);
            for (int k = 0; k < 8; k++) if (w == orbit + 2 + 4 * k) dreamCamera(p, 45 * k);
            // size beside a person: side view, sitting then swimming
            if (w == orbit + 36) dreamCamera(p, 90, 13.0, -2.6);
            if (w == orbit + 46 && dreaming != null) dreaming.setAnim(com.slop.projectminecraft.abno.dreaming.DreamingCurrent.SWIM);
        });
        if (w == 1) mc.options.hideGui = true;
        for (int k = 0; k < DREAM_ANGLES.length; k++) {
            int t = 10 + k * block + 3;
            for (int i = 0; i < DREAM_FRAMES.length; i++) {
                if (!dreamPicked(i)) continue;
                int f = w - t - 2;
                if (f >= 0 && f < DREAM_FRAMES[i][0] + DREAM_FRAMES[i][1])
                    grab(mc, String.format("dc_%s_a%d_%02d", com.slop.projectminecraft.abno.dreaming.DreamingCurrent.ANIMS[i], DREAM_ANGLES[k], f));
                t += 2 + DREAM_FRAMES[i][0] + DREAM_FRAMES[i][1] + 3;
            }
        }
        for (int k = 0; k < 8; k++) if (w == orbit + 5 + 4 * k) grab(mc, String.format("dcround_%d", 45 * k));
        if (w == orbit + 40) grab(mc, "dcsize_sitting");
        if (w == orbit + 54) grab(mc, "dcsize_swimming");
        if (w == orbit + 58) {
            mc.options.hideGui = false;
            log("dreaming: filmed " + DREAM_FRAMES.length + " animations from " + DREAM_ANGLES.length + " angles and 8 views round him");
        }
    }

    static com.slop.projectminecraft.abno.WorkConsoleBlockEntity dreamConsole;

    /**
     * A test work console for the Dreaming Current on a white stage (his real unit comes with the next step): his panel at
     * observation 4 (four works with Attachment, Insight's warning), an Attachment work, then an Insight work that always fails.
     */
    static void dreamingConsole(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (w == 0) {
                level.setDayTime(6000);
                p.setGameMode(GameType.SPECTATOR);
                BlockPos st = p.blockPosition().offset(30, 60, 0);
                for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++)
                    level.setBlock(st.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.WHITE_CONCRETE.defaultBlockState(), 3);
                BlockPos console = st.offset(0, 0, 6);
                level.setBlock(console, com.slop.projectminecraft.ruins.LCorpBlocks.WORK_CONSOLE.get().defaultBlockState(), 3);
                dreamConsole = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(console);
                dreamConsole.setup("dreaming", st.offset(-4, 0, -4), st.offset(4, 6, 4), st, console, java.util.List.of(), st.offset(-9, 0, -9), st.offset(9, 6, 9));
                pe.setObservation("dreaming", 4);
                pe.add(server, 300 - pe.amount());
                look(p, Vec3.atCenterOf(console).add(0, 1.4, 3.2), Vec3.atCenterOf(console));
                log("dreaming console: profile " + dreamConsole.profile().id + " qliphoth " + dreamConsole.qliphoth());
            }
            if (w == 30) log("dreaming console: resident " + level.getEntitiesOfClass(com.slop.projectminecraft.abno.dreaming.DreamingCurrent.class, dreamConsole.cell()).size());
            if (w == 34) dreamConsole.sendState(p, true);
            if (w == 60) dreamConsole.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.ATTACHMENT);
            if (w == 160) {
                log("dreaming console: attachment done, qliphoth " + dreamConsole.qliphoth() + " works " + pe.works("dreaming"));
                dreamConsole.resetCooldown();
                dreamConsole.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSIGHT);
            }
            if (w == 265) log("dreaming console: insight done, qliphoth " + dreamConsole.qliphoth() + " works " + pe.works("dreaming"));
        });
        if (w == 56) grab(mc, "tour_dreaming_console_ready");
        if (w == 110) grab(mc, "tour_dreaming_console_attachment");
        if (w == 158) grab(mc, "tour_dreaming_console_attachment_result");
        if (w == 262) grab(mc, "tour_dreaming_console_insight_result");
        if (w == 290) mc.setScreen(null);
    }

    /**
     * His unit in the ruin (unit 3): the window from the corridor, the room inside (mural, bed, book, candy jar), a grape-candy
     * Attachment work that puts his Qliphoth back up, the drift once he's had three candies today (the work ends at 8 boxes),
     * and the old-world retrofit run again over it.
     */
    static void dreamingUnit(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.DREAMING_UNIT];
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            BlockPos consolePos = piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4);
            var be = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b ? b : null;
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (be == null) {
                if (w % 40 == 0) log("dreaming unit: no console at " + consolePos + " (" + level.getBlockState(consolePos) + ")");
                return;
            }
            if (w == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                pe.add(server, 300 - pe.amount());
                pe.setObservation("dreaming", 4);
                look(p, at(37.2, 2.6, c + 0.5), at(51.5, 2.8, c + 0.5));
                log("dreaming unit: console " + be.profile().id + " qliphoth " + be.qliphoth() + " cell " + be.cell());
            }
            if (w == 24) log("dreaming unit: resident " + level.getEntitiesOfClass(com.slop.projectminecraft.abno.dreaming.DreamingCurrent.class, be.cell()).size());
            if (w == 32) look(p, at(46.6, 4.0, c + 3.6), at(56.5, 3.2, c - 1.0));
            if (w == 46) look(p, at(37.2, 2.6, c + 0.5), at(51.5, 2.8, c + 0.5));
            if (w == 50) {
                be.addQliphoth(-1);
                be.resetCooldown();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.dreaming.DreamingItems.GRAPE.get(), 4));
                log("dreaming unit: before grape work qliphoth " + be.qliphoth());
                be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.ATTACHMENT);
                log("dreaming unit: grape taken, candy left " + p.getMainHandItem().getCount() + " fed " + be.data.getInt("Fed"));
            }
            if (w == 150) {
                log("dreaming unit: after grape work qliphoth " + be.qliphoth() + " (back up unless Bad)");
                be.data.putInt("Fed", 3);
                be.resetCooldown();
                be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.ATTACHMENT);
                log("dreaming unit: fed 3 today, candy left " + p.getMainHandItem().getCount() + " work boxes " + be.workBoxes());
            }
            if (w == 215) {
                var fr = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT] - 4));
                fr.forgetDreamingRoom();
                boolean done = LCorpRuinsPiece.retrofitDreaming(level, fr.getBlockPos());
                var again = level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b2 ? b2.profile().id : "none";
                log("dreaming unit: retrofit again " + done + ", console after it " + again);
            }
        });
        if (w == 28) grab(mc, "tour_dreaming_unit_window");
        if (w == 42) grab(mc, "tour_dreaming_unit_inside");
        if (w == 53) grab(mc, "tour_dreaming_unit_grape");
        if (w == 160) grab(mc, "tour_dreaming_unit_drift");
    }

    static java.util.List<net.minecraft.world.entity.Mob> breachDummies = new java.util.ArrayList<>();

    /**
     * His breach in the ruin: the halls flood, he casts with the lane lit, winds up and charges down the corridor (dummies in
     * the lane get hit) and the main room's two lanes; the Drugged screen in a pool; the Delay; then suppressed, back home.
     * Frames: dcb_<tick>.png during the dashes.
     */
    static void dreamingBreach(Minecraft mc, MinecraftServer server, int w) {
        if (w == 1) soundLogger();
        int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.DREAMING_UNIT];
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            BlockPos consolePos = piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4);
            if (!(level.getBlockEntity(consolePos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be)) return;
            var breach = be.event() instanceof com.slop.projectminecraft.abno.dreaming.DreamingBreach b ? b : null;
            if (w == 0) {
                com.slop.projectminecraft.abno.dreaming.DreamingBreach.LOG = true;
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                p.setGameMode(GameType.SPECTATOR);
                server.setDifficulty(Difficulty.NORMAL, true);
                // dummies: two in the corridor lane (hit), one in the main room off every lane (missed)
                for (double[] d : new double[][]{{38.5, 20.5}, {38.5, 24.5}, {22.5, 17.5}}) {
                    var m = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    Vec3 at = at(d[0], 1, d[1]);
                    m.moveTo(at.x, at.y, at.z, 0, 0);
                    m.setNoAi(true);
                    m.setPersistenceRequired();
                    level.addFreshEntity(m);
                    breachDummies.add(m);
                }
                look(p, at(40.5, 3.4, 18.5), at(40.5, 2.4, 8.5));
                be.addQliphoth(-5);
                be.profile().meltdown(be, level);
                log("dreaming breach: started " + (be.event() != null) + " pools " + (be.event() instanceof com.slop.projectminecraft.abno.dreaming.DreamingBreach bb ? bb.pools() : -1));
            }
            if (w == 800) {
                var d = level.getEntitiesOfClass(com.slop.projectminecraft.abno.dreaming.DreamingCurrent.class, be.cell());
                log("dreaming breach: after, event " + (be.event() != null) + " qliphoth " + be.qliphoth() + " home " + d.size()
                        + (d.isEmpty() ? "" : " anim " + d.get(0).anim()) + " pool left at corridor " + level.getBlockState(BlockPos.containing(at(40.5, 1, 20.5))).getBlock()
                        + " PE " + com.slop.projectminecraft.abno.Enkephalin.get(level).amount());
                for (var m : breachDummies) m.discard();
                breachDummies.clear();
                com.slop.projectminecraft.abno.dreaming.DreamingBreach.LOG = false;
            }
            if (breach == null) return;
            if (w == 190) look(p, at(40.5, 4.2, 34.4), at(40.5, 2.0, 14.0));
            if (w == 1 || w == 360) log("dreaming breach: camera " + p.blockPosition().toShortString() + " lanes " + LCorpRuinsPiece.dreamingLanes(be.ruinA(), be.ruinB()).stream().map(l -> BlockPos.containing(l[0]).toShortString() + ">" + BlockPos.containing(l[1]).toShortString()).toList());
            if (w % 100 == 0) log("dreaming breach: at " + w + " the sea is " + breach.pools() + " pools, phase " + breach.phaseName());
            if (w == 300 && breach.anyPool() != null) {
                // stand in a pool of his trail (survival) to feel the Drugged effect
                p.setGameMode(GameType.SURVIVAL);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 3, false, false));
                p.setHealth(p.getMaxHealth());
                Vec3 f = Vec3.atBottomCenterOf(breach.anyPool());
                look(p, f.add(0, 1.62, 0), f.add(4, 1.0, 0.5));
            }
            if (w == 352) {
                log("dreaming breach: drugged " + p.hasEffect(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.DRUGGED) + " speed " + String.format("%.3f", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)));
                p.setGameMode(GameType.SPECTATOR);
                look(p, at(24.5, 8.2, 8.2), at(26.5, 1.0, 24.5));
            }
            // in survival within his sight during the second round's cast (bubbles), and a husk set right by him in a Delay (tongues)
            if (w == 425) {
                var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
                var d = breach.shark();
                h.moveTo(d.getX() + 1.5, d.getY() + 1, d.getZ() + 1.0, 0, 0);
                h.setNoAi(true);
                h.setNoGravity(true);
                level.addFreshEntity(h);
                breachDummies.add(h);
                log("dreaming breach: husk set by him in phase " + breach.phaseName());
            }
            if (w == 442) {
                p.setGameMode(GameType.SURVIVAL);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 3, false, false));
                p.setHealth(p.getMaxHealth());
                look(p, at(40.5, 2.62, 22.5), at(40.5, 2.6, 32.0));
            }
            if (w == 492) {
                log("dreaming breach: player health after the bubbles " + (int) p.getHealth() + ", drugged " + p.hasEffect(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.DRUGGED));
                p.setGameMode(GameType.SPECTATOR);
                look(p, at(24.5, 8.2, 8.2), at(26.5, 1.0, 24.5));
            }
            if (w == 700) {
                var d = breach.shark();
                log("dreaming breach: phase " + breach.phaseName() + ", husks " + breachDummies.stream().map(m -> (int) m.getHealth() + (m.isAlive() ? "" : " dead")).toList());
                log("dreaming breach: health " + (int) d.getHealth() + "/" + (int) d.getMaxHealth());
                int hits = 0;
                while (!breach.suppressed() && hits < 60) {
                    d.invulnerableTime = 0;
                    d.hurt(level.damageSources().playerAttack(p), 1000);
                    hits++;
                }
                log("dreaming breach: 1000-damage hits to suppress him (each capped): " + hits + ", phase " + breach.phaseName());
            }
        });
        if (w == 20) grab(mc, "tour_dreaming_breach_flood");
        if (w == 60) grab(mc, "tour_dreaming_breach_rise");
        if (w == 130) grab(mc, "tour_dreaming_breach_cast");
        if (w == 215) grab(mc, "tour_dreaming_breach_windup");
        // the dashes are a second long and the server runs ahead of these ticks: film whenever this client sees him winding up or charging
        if (mc.level != null && mc.player != null && w % 2 == 0)
            for (var d : mc.level.getEntitiesOfClass(com.slop.projectminecraft.abno.dreaming.DreamingCurrent.class, mc.player.getBoundingBox().inflate(90)))
                if (d.anim() == com.slop.projectminecraft.abno.dreaming.DreamingCurrent.DASH || d.anim() == com.slop.projectminecraft.abno.dreaming.DreamingCurrent.CAST_DASH) {
                    grab(mc, String.format("dcb_%04d", w));
                    break;
                }
        if (w == 348) grab(mc, "tour_dreaming_breach_drugged");
        if (w == 692) grab(mc, "tour_dreaming_breach_delay");
        if (w == 640) grab(mc, "tour_dreaming_breach_sea");
        if (w == 722) grab(mc, "tour_dreaming_breach_suppressed");
        if (w == 770) grab(mc, "tour_dreaming_breach_after");
    }

    static void fellAim(Minecraft mc, MinecraftServer server, int w) {
        var use = mc.options.keyUse.getKey();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                p.setGameMode(GameType.CREATIVE);
                server.setDifficulty(Difficulty.NORMAL, true);
                level.setDayTime(6000);
                BlockPos at = p.blockPosition().offset(-30, 0, 60);
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
                gearPad = new BlockPos(at.getX(), y + 4, at.getZ());
                for (int dx = -6; dx <= 6; dx++) for (int dz = -4; dz <= 16; dz++) {
                    level.setBlock(gearPad.offset(dx, -1, dz), com.slop.projectminecraft.warzone.WarzoneBlocks.MUD.get().defaultBlockState(), 3);
                    for (int dy = 0; dy < 6; dy++) level.setBlock(gearPad.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
                p.getInventory().clearContent();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.FELL_BULLET.get()));
                aimHusk = net.minecraft.world.entity.EntityType.HUSK.create(level);
                aimHusk.moveTo(gearPad.getX() + 0.5, gearPad.getY(), gearPad.getZ() + 10.5, 180, 0);
                ((net.minecraft.world.entity.Mob) aimHusk).setNoAi(true);
                level.addFreshEntity(aimHusk);
                // eye on the husk's head
                look(p, new Vec3(gearPad.getX() + 0.5, gearPad.getY() + 1.62, gearPad.getZ() + 0.5), aimHusk.position().add(0, 1.6, 0));
            }
            if (w == 30) log("fell aim: aiming " + com.slop.projectminecraft.abno.FellBulletRifle.aiming(p) + " husk " + hp(aimHusk));
            if (w == 40) log("fell aim: after the left-click, husk " + hp(aimHusk) + " ammo " + com.slop.projectminecraft.abno.FellBulletRifle.ammo(p.getMainHandItem()));
            if (w == 54) {
                // the HUD in survival (hearts showing), in resonance with Torn Memory
                p.setGameMode(GameType.SURVIVAL);
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.HELMET.get()));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.FellItems.COAT.get()));
                com.slop.projectminecraft.abno.FellBulletRifle.setMemory(p.getMainHandItem(), 5);
            }
            if (w == 70) {
                p.setGameMode(GameType.CREATIVE);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
            }
            if (w == 110) {
                // his display egg, placed in front
                BlockPos egg = gearPad.offset(0, 0, 3);
                level.setBlock(egg, com.slop.projectminecraft.warzone.WarzoneBlocks.FELL_EGG_DISPLAY.get().defaultBlockState()
                        .setValue(com.slop.projectminecraft.ruins.LCorpBlocks.Facing.FACING, net.minecraft.core.Direction.NORTH), 3);
                p.setGameMode(GameType.SPECTATOR);
                look(p, new Vec3(gearPad.getX() + 1.6, gearPad.getY() + 1.4, gearPad.getZ() + 0.9), Vec3.atCenterOf(egg).add(0, 0.1, 0));
                log("fell aim: display egg " + level.getBlockState(egg) + " be " + level.getBlockEntity(egg));
            }
        });
        if (w == 2) {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (w == 8) grab(mc, "tour_fell_aim_hip");
        if (w == 10) net.minecraft.client.KeyMapping.set(use, true);   // right-click held: up on the sights
        if (w == 26) grab(mc, "tour_fell_aim_ads");
        if (w == 32) net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());   // a left-click: fire
        if (w == 34) grab(mc, "tour_fell_aim_fire");
        if (w == 50) net.minecraft.client.KeyMapping.set(use, false);
        if (w == 80) net.minecraft.client.KeyMapping.set(use, true);    // Magic Bullet, aimed
        if (w == 100) grab(mc, "tour_magic_aim_ads");
        if (w == 104) net.minecraft.client.KeyMapping.set(use, false);
        if (w == 106) grab(mc, "tour_magic_aim_hip");
        if (w == 66) grab(mc, "tour_fell_hud_survival");
        if (w == 126) grab(mc, "tour_fell_egg_display");
    }

    /** The operator commands for testing the abnormalities: observation, Enkephalin, suppressed. */
    static void commands(MinecraftServer server, int w) {
        if (w != 2) return;
        onServer(server, p -> {
            var e = com.slop.projectminecraft.abno.Enkephalin.get(server);
            var src = server.createCommandSourceStack().withSuppressedOutput();
            String[] cmds = {"projectminecraft observation freischutz 0", "projectminecraft observation freischutz 3", "projectminecraft enkephalin set 123",
                    "projectminecraft enkephalin add 50", "projectminecraft enkephalin fill", "projectminecraft suppressed freischutz true"};
            for (String c : cmds) {
                server.getCommands().performPrefixedCommand(src, c);
                log("command '" + c + "': observation " + e.observation("freischutz") + " works " + e.works("freischutz") + " PE " + e.amount() + " beaten " + e.beaten("freischutz"));
            }
        });
    }

    /** A point in the Extraction machine's own frame (blocks: x to its right, y up, z out of its front), in the world. */
    static Vec3 mach(double x, double y, double z) {
        BlockPos core = piece.world(LCorpRuinsPiece.EX_CORE_X, 1, LCorpRuinsPiece.EX_CORE_Z);
        var s = Minecraft.getInstance().getSingleplayerServer().overworld().getBlockState(core);
        net.minecraft.core.Direction f = s.hasProperty(com.slop.projectminecraft.abno.Extractor.Core.FACING) ? s.getValue(com.slop.projectminecraft.abno.Extractor.Core.FACING) : net.minecraft.core.Direction.NORTH;
        net.minecraft.core.Direction r = com.slop.projectminecraft.abno.Extractor.right(f);
        return new Vec3(core.getX() + 0.5 + r.getStepX() * x + f.getStepX() * z, core.getY() + y, core.getZ() + 0.5 + r.getStepZ() * x + f.getStepZ() * z);
    }

    static com.slop.projectminecraft.abno.ExtractorBlockEntity extractor(ServerLevel level) {
        return level.getBlockEntity(piece.world(LCorpRuinsPiece.EX_CORE_X, 1, LCorpRuinsPiece.EX_CORE_Z)) instanceof com.slop.projectminecraft.abno.ExtractorBlockEntity be ? be : null;
    }

    static int extractStart = -1;

    /**
     * The Extraction Department: the sign over the door, the machine (3/4, front), the hatch's screen, loading the suit (the
     * shutter rolls up), pumping (the lever, the gauge, the tanks dropping), the run (the light, the circle, the suit growing)
     * and the chamber opening; then Cancel gives back what was loaded; then the room is wiped and the console builds it again,
     * as it would in a world from before it.
     */
    static void extraction(Minecraft mc, MinecraftServer server, int w) {
        var shell = com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SHELL.get();
        var ember = com.slop.projectminecraft.abno.AbnoItems.DARK_FLAME_EMBER.get();
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            var be = extractor(level);
            if (w == 0) {
                p.setGameMode(GameType.SPECTATOR);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                Config.EXTRACTION_SECONDS.set(6);
                pe.add(server, 1500 - pe.amount());
                if (pe.works("freischutz") < 14) pe.addWorks("freischutz", 14 - pe.works("freischutz"));
                p.getInventory().clearContent();
                p.getInventory().add(new net.minecraft.world.item.ItemStack(shell, 7));
                p.getInventory().add(new net.minecraft.world.item.ItemStack(ember, 2));
                log("extraction core " + level.getBlockState(piece.world(LCorpRuinsPiece.EX_CORE_X, 1, LCorpRuinsPiece.EX_CORE_Z)) + " be " + (be != null)
                        + " recipes " + com.slop.projectminecraft.abno.ExtractionRecipes.all().size()
                        + " sign " + level.getBlockState(piece.world(13, 4, 26)));
                look(p, at(18.5, 3.6, 26.5), at(13.5, 3.8, 26.5));
            }
            if (be == null) return;
            if (w == 22) look(p, mach(-2.7, 3.3, 3.7), mach(0.4, 1.9, 0));
            if (w == 42) look(p, mach(0.3, 2.3, 4.3), mach(0, 2.0, 0));
            if (w == 60) be.sendState(p, true);
            if (w == 80) {
                look(p, mach(0.3, 1.5, 3.2), mach(0, 0.6, 1.4));
                be.load(p, ProjectMinecraft.id("magic_bullet_suit"));
                log("extraction loaded: state " + be.state() + " shells left " + p.getInventory().countItem(shell));
            }
            if (w == 100) {
                look(p, mach(3.7, 1.9, 2.4), mach(2.0, 1.0, 0.2));
                extractStart = pe.amount();
            }
            if (w >= 104 && w < 200 && w % 4 == 0 && be.state() == com.slop.projectminecraft.abno.ExtractorBlockEntity.LOADED)
                be.use(p, com.slop.projectminecraft.abno.Extractor.PUMP_DX, 0, 0);
            if (w == 166) log("extraction pumped: state " + be.state() + " PE " + extractStart + " -> " + pe.amount());
            if (w == 168) look(p, mach(-1.2, 2.6, 2.9), mach(0, 2.1, 0));
            if (w == 290) look(p, mach(0.4, 2.4, 3.4), mach(0, 2.1, 0));
            if (w == 300) {
                log("extraction done: state " + be.state() + " result " + be.result());
                be.use(p, 0, 1, -1);
                log("extraction taken: suit in inventory " + p.getInventory().contains(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SUIT.get()))
                        + " state " + be.state());
            }
            if (w == 310) {
                extractStart = pe.amount();
                be.load(p, ProjectMinecraft.id("magic_bullet"));
                for (int i = 0; i < 3; i++) be.use(p, com.slop.projectminecraft.abno.Extractor.PUMP_DX, 0, 0);
                log("extraction rifle loaded and pumped 3: shells " + p.getInventory().countItem(shell) + " embers " + p.getInventory().countItem(ember) + " PE " + pe.amount());
                be.cancel(p);
                log("extraction cancelled: state " + be.state() + " shells " + p.getInventory().countItem(shell) + " embers " + p.getInventory().countItem(ember)
                        + " PE " + pe.amount() + " (was " + extractStart + ")");
            }
            if (w == 340) {
                // as if the ruin came from before the Extraction Department: wipe the room, forget it was built
                for (int x = 1; x <= 12; x++) for (int y = 0; y <= 7; y++) for (int z = 25; z <= 35; z++)
                    level.setBlock(piece.world(x, y, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                for (int y = 1; y <= 4; y++) for (int z = 25; z <= 27; z++) level.setBlock(piece.world(13, y, z), com.slop.projectminecraft.ruins.LCorpBlocks.WALL.get().defaultBlockState(), 2);
                var console = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT] - 4));
                console.forgetExtractionRoom();
                log("extraction wiped: core " + level.getBlockState(piece.world(LCorpRuinsPiece.EX_CORE_X, 1, LCorpRuinsPiece.EX_CORE_Z)));
            }
            if (w == 400) {
                log("extraction rebuilt: core " + level.getBlockState(piece.world(LCorpRuinsPiece.EX_CORE_X, 1, LCorpRuinsPiece.EX_CORE_Z)) + " sign " + level.getBlockState(piece.world(13, 4, 26)));
                look(p, mach(-2.7, 3.3, 3.7), mach(0.4, 1.9, 0));
            }
            if (w == 440) look(p, at(18.5, 3.6, 26.5), at(13.5, 3.8, 26.5));
            if (w == 465) Config.EXTRACTION_SECONDS.set(20);
        });
        if (w == 40) grab(mc, "tour_ext_machine");
        if (w == 58) grab(mc, "tour_ext_front");
        if (w == 76) {
            mc.options.hideGui = false;
            grab(mc, "tour_ext_screen");
        }
        if (w == 78) {
            mc.setScreen(null);
            mc.options.hideGui = true;
        }
        if (w == 93) grab(mc, "tour_ext_hatch");
        if (w >= 104 && w <= 150 && w % 2 == 0) grab(mc, String.format("tour_ext_pump_%03d", (w - 104) / 2));
        if (w >= 172 && w <= 288 && w % 4 == 0) grab(mc, String.format("tour_ext_run_%03d", (w - 172) / 4));
        if (w == 298) grab(mc, "tour_ext_done");
        if (w == 420) grab(mc, "tour_ext_rebuilt");
        if (w == 460) grab(mc, "tour_ext_sign_rebuilt");
    }

    /** His egg on a patch of mud, from the front, the side and behind. */
    static void fellEgg(Minecraft mc, MinecraftServer server, int w) {
        if (w == 2) onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            BlockPos at = p.blockPosition().offset(0, 0, -40);
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
            eggStand = new BlockPos(at.getX(), y + 6, at.getZ());
            for (int dx = -4; dx <= 4; dx++)
                for (int dz = -4; dz <= 4; dz++) {
                    level.setBlock(eggStand.offset(dx, -1, dz), com.slop.projectminecraft.warzone.WarzoneBlocks.MUD.get().defaultBlockState(), 3);
                    for (int dy = 0; dy < 5; dy++) level.setBlock(eggStand.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }
            level.setBlock(eggStand, com.slop.projectminecraft.warzone.WarzoneBlocks.FELL_EGG.get().defaultBlockState()
                    .setValue(com.slop.projectminecraft.ruins.LCorpBlocks.Facing.FACING, net.minecraft.core.Direction.SOUTH), 3);
            level.setDayTime(6000);
        });
        if (eggStand == null) return;
        Vec3 e = Vec3.atBottomCenterOf(eggStand).add(0, 0.7, 0);
        if (w == 10) onServer(server, p -> look(p, e.add(0.6, 0.5, 3.0), e));
        if (w == 25) grab(mc, "tour_fell_egg_front");
        if (w == 35) onServer(server, p -> look(p, e.add(3.0, 0.6, 0.3), e));
        if (w == 50) grab(mc, "tour_fell_egg_side");
        if (w == 60) onServer(server, p -> look(p, e.add(-2.0, 1.2, -2.4), e));
        if (w == 75) grab(mc, "tour_fell_egg_back");
    }

    static int fellRAim = -1, fellRFired = -1;
    static BlockPos fellEggAt;
    static final java.util.Set<String> STILLS = new java.util.HashSet<>();

    /** A target for him: a still iron golem wearing the fight's tag (or a tamed wolf beside one: a bystander pet). */
    static net.minecraft.world.entity.LivingEntity fellTarget(ServerLevel level, BlockPos home, int dx, int dz, boolean wolf, net.minecraft.server.level.ServerPlayer owner) {
        int x = home.getX() + dx, z = home.getZ() + dz;
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        net.minecraft.world.entity.Mob m = wolf ? net.minecraft.world.entity.EntityType.WOLF.create(level) : net.minecraft.world.entity.EntityType.IRON_GOLEM.create(level);
        m.moveTo(x + 0.5, y, z + 0.5, 0, 0);
        m.setNoAi(true);
        m.setPersistenceRequired();
        if (m instanceof net.minecraft.world.entity.animal.Wolf wf) wf.tame(owner);
        else m.addTag(com.slop.projectminecraft.abno.FellFight.TARGET_TAG);
        level.addFreshEntity(m);
        return m;
    }

    /**
     * Der Fluchschütze's fight on two iron golems (and a wolf, a pet for a bystander): phase 1 (his spread, the long shot,
     * Punch Through, See Through Defenses broken by a clash), then phase 2 (the soldiers climbing out, the mark, the
     * designated fires broken until he's staggered), then the pendant. Frames for GIFs and stills.
     */
    static void fellFight(Minecraft mc, MinecraftServer server, int w) {
        if (w == 2) onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            front = com.slop.projectminecraft.warzone.WarzoneServer.place(level, p.blockPosition().offset(0, 0, -90));
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            Vec3 c = Vec3.atBottomCenterOf(front);
            look(p, c.add(-16, 7, -12), c);
        });
        if (front == null) return;
        if (w == 150) onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var l = level.getEntitiesOfClass(com.slop.projectminecraft.abno.Fluchschutze.class, new net.minecraft.world.phys.AABB(front).inflate(20));
            log("fell: bosses near " + l.size());
            if (l.isEmpty()) return;
            fell = l.get(0);
            BlockPos h = fell.home();
            fellTarget(level, h, -7, -2, false, p);
            fellTarget(level, h, 15, 9, false, p);
            fellTarget(level, h, 17, 10, true, p);
            fell.fight().tourShot(com.slop.projectminecraft.abno.FellFight.FRONT);
            Vec3 c = Vec3.atBottomCenterOf(h);
            look(p, c.add(-5.5, 3.4, -9), c.add(-2.5, 1.6, -0.5));
        });
        if (fell == null) return;
        Vec3 c = Vec3.atBottomCenterOf(fell.home());
        // phase 1
        if (w == 225) onServer(server, p -> fell.fight().tourShot(com.slop.projectminecraft.abno.FellFight.REAR));
        if (w == 270) onServer(server, p -> fell.fight().tourShot(com.slop.projectminecraft.abno.FellFight.PUNCH));
        if (w == 310) onServer(server, p -> fell.fight().tourShot(com.slop.projectminecraft.abno.FellFight.SEE));
        if (w >= 312 && w < 430 && fellClashed < 0) onServer(server, p -> {
            var fi = fell.fight();
            if (fi.state() == com.slop.projectminecraft.abno.FellFight.TOUR_AIM && fi.shot() == com.slop.projectminecraft.abno.FellFight.SEE) {
                if (fellSeeAim < 0) fellSeeAim = w;
                else if (w >= fellSeeAim + 22) {
                    fell.hurt(p.serverLevel().damageSources().playerAttack(p), 30);
                    fellClashed = w;
                    log("fell: clash at " + w + " state " + fi.state());
                }
            }
        });
        if (fellSeeAim > 0 && w > fellSeeAim + 12 && w % 2 == 1 && !STILLS.contains("see")) {
            STILLS.add("see");
            grab(mc, "tour_fell_see_aim");
        }
        if (fellClashed > 0 && w > fellClashed + 20 && w % 2 == 1 && !STILLS.contains("para")) {
            STILLS.add("para");
            grab(mc, "tour_fell_paralysed");
        }
        if (w >= 160 && w < 430 && w % 2 == 0) grab(mc, "tour_fell_p1_" + String.format("%03d", (w - 160) / 2));
        // phase 2
        if (w == 432) onServer(server, p -> {
            fell.setHealth(fell.getMaxHealth() * 0.74f);
            look(p, c.add(-10, 7, -12), c.add(-1.5, 1, 0));
        });
        if (w >= 440 && w < 640 && w % 2 == 0) grab(mc, "tour_fell_p2_" + String.format("%03d", (w - 440) / 2));
        if (w >= 432 && w < 990) onServer(server, p -> {
            var mk = fell.mark();
            String id = mk == null ? null : mk.getType().toShortString() + "#" + mk.getId();
            if (id != null && !id.equals(fellMarkLog)) log("fell: marked " + id + " at " + w);
            fellMarkLog = id;
        });
        if (w >= 660 && w < 1250) onServer(server, p -> {
            var fi = fell.fight();
            boolean aim = fi.state() == com.slop.projectminecraft.abno.FellFight.TOUR_AIM;
            boolean readjust = aim && fi.shot() == com.slop.projectminecraft.abno.FellFight.READJUST;
            // the first Target Readjustment Fire goes through unbroken (its circles, and their burst); break the rest
            if (readjust && fellRAim < 0) {
                fellRAim = w;
                var mk = fell.mark();
                Vec3 to = mk != null ? mk.position() : c;
                Vec3 mid = fell.position().add(to).scale(0.5);
                Vec3 d = to.subtract(fell.position());
                Vec3 side = new Vec3(-d.z, 0, d.x).normalize();
                look(p, mid.add(side.scale(Math.max(9, d.length() * 0.8))).add(0, 4, 0), mid.add(0, 1, 0));
                log("fell: readjust aim at " + w + " on " + (mk == null ? "?" : mk.getType().toShortString()));
            }
            if (fellRAim > 0 && fellRFired < 0 && !readjust) {
                fellRFired = w;
                log("fell: readjust fired at " + w);
            }
            if (aim && fi.shot() >= com.slop.projectminecraft.abno.FellFight.DESIGNATED && w % 6 == 0 && !(readjust && fellRFired < 0)) {
                fell.hurt(p.serverLevel().damageSources().playerAttack(p), 30);
                log("fell: p2 clash, settings " + fi.settings() + " state " + fi.state());
            }
            if (fi.state() == com.slop.projectminecraft.abno.FellFight.TOUR_STAGGERED && fellPendantAt < 0) {
                fellPendantAt = w;
                look(p, fell.position().add(-3.5, 2.6, -4.5), fell.position().add(0, 1.6, 0));
            }
        });
        if (fellRAim > 0 && (fellRFired < 0 || w < fellRFired + 80) && w % 2 == 1) grab(mc, "tour_fell_rj_" + String.format("%03d", (w - fellRAim) / 2));
        // the soldier bursts: pull back over the field to see the rain over the far ones
        if (fellRFired > 0 && w == fellRFired + 10) onServer(server, p -> {
            net.minecraft.world.entity.Entity who = fell.fight().tourRainTarget();
            log("fell: rain over " + (who == null ? "nobody" : who.getType().toShortString()));
            if (who != null) look(p, who.position().add(-7, 6, -8), who.position().add(0, 2.5, 0));
        });
        if (fellRFired > 0 && w > fellRFired + 50 && w % 2 == 1 && !STILLS.contains("rain")) {
            STILLS.add("rain");
            grab(mc, "tour_fell_rain");
        }
        if (fellRAim > 0 && w > fellRAim + 50 && fellRFired < 0 && w % 2 == 1 && !STILLS.contains("rj")) {
            STILLS.add("rj");
            grab(mc, "tour_fell_readjust_circles");
        }
        if (fellRFired > 0 && w > fellRFired + 3 && w % 2 == 1 && !STILLS.contains("rjb")) {
            STILLS.add("rjb");
            grab(mc, "tour_fell_readjust_burst");
        }
        if (fellSeeAim > 0 && w > fellSeeAim + 18 && w % 2 == 1 && !STILLS.contains("seec")) {
            STILLS.add("seec");
            grab(mc, "tour_fell_see_circles");
        }
        if (fellPendantAt > 0 && w == fellPendantAt + 13) grab(mc, "tour_fell_staggered");
        if (fellPendantAt > 0 && w == fellPendantAt + 14) onServer(server, p -> log("fell: pendant " + fell.fight().tourPendant(p) + " opened " + fell.fight().pendantOpened()));
        if (fellPendantAt > 0 && w == fellPendantAt + 31) grab(mc, "tour_fell_pendant");
        // his death: he goes down into his egg
        if (w == 1140 || w == 1149) onServer(server, p -> {
            fellEggAt = fell.blockPosition();
            fell.getNavigation().stop();
            look(p, fell.position().add(-3.4, 2.0, -4.4), fell.position().add(0, 1.0, 0));
        });
        if (w == 1150) onServer(server, p -> {
            fell.kill();
            log("fell: killed, dead " + fell.isDeadOrDying());
        });
        if (w >= 1148 && w < 1185) grab(mc, "tour_fell_death_" + String.format("%03d", w - 1148));
        if (w == 1200) onServer(server, p -> {
            var eggs = new java.util.ArrayList<BlockPos>();
            BlockPos.betweenClosedStream(fellEggAt.offset(-4, -3, -4), fellEggAt.offset(4, 4, 4))
                    .filter(b -> p.serverLevel().getBlockState(b).is(com.slop.projectminecraft.warzone.WarzoneBlocks.FELL_EGG.get())).forEach(b -> eggs.add(b.immutable()));
            log("fell: eggs " + eggs);
            if (!eggs.isEmpty()) {
                Vec3 e = Vec3.atBottomCenterOf(eggs.get(0));
                var face = p.serverLevel().getBlockState(eggs.get(0)).getValue(com.slop.projectminecraft.ruins.LCorpBlocks.Facing.FACING);
                Vec3 front = new Vec3(face.getStepX(), 0, face.getStepZ());
                look(p, e.add(front.scale(2.6)).add(front.yRot(1.2f).scale(0.9)).add(0, 1.1, 0), e.add(0, 0.65, 0));
            }
        });
        if (w == 1241) grab(mc, "tour_fell_egg");
        if (w == 1290) onServer(server, p -> p.setGameMode(net.minecraft.world.level.GameType.CREATIVE));
    }


    /**
     * The Smoke War Front laid down near spawn (the first spot flat and dry enough), then the camera inside it: toward the
     * centre where he waits, toward the burning horizon, from up high; and frames for a GIF of the drifting ash and fog.
     */
    static void warzone(Minecraft mc, MinecraftServer server, int w) {
        if (w == 2) onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            // the same way /projectminecraft smokewar does it
            front = com.slop.projectminecraft.warzone.WarzoneServer.place(level, p.blockPosition().offset(0, 0, -90));
            log("warzone placed at " + front + " glow " + com.slop.projectminecraft.warzone.WarzoneServer.glowYaw(front)
                    + " him " + level.getEntitiesOfClass(com.slop.projectminecraft.abno.Fluchschutze.class, new net.minecraft.world.phys.AABB(front).inflate(10)).size());
            if (front == null) {
                log("warzone FAILED: no flat dry spot");
                return;
            }
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            Vec3 c = Vec3.atBottomCenterOf(front);
            look(p, c.add(-22, 4.5, -14), c.add(0, 4, 0));
        });
        if (front == null) return;
        Vec3 c = Vec3.atBottomCenterOf(front);
        float gy = com.slop.projectminecraft.warzone.WarzoneServer.glowYaw(front) * net.minecraft.util.Mth.DEG_TO_RAD;
        Vec3 glowDir = new Vec3(-net.minecraft.util.Mth.sin(gy), 0, net.minecraft.util.Mth.cos(gy));
        // (laying it down stalls the server for a while: start shooting late)
        if (w == 158) onServer(server, p -> look(p, c.add(-22, 4.5, -14), c.add(0, 4, 0)));
        if (w == 170) grab(mc, "tour_warzone_centre");
        if (w == 172) onServer(server, p -> look(p, c.add(glowDir.scale(-12)).add(0, 3, 0), c.add(glowDir.scale(60)).add(0, 6, 0)));
        if (w == 190) grab(mc, "tour_warzone_glow");
        if (w == 192) onServer(server, p -> look(p, c.add(glowDir.scale(-22)).add(0, 7, 0), c.add(0, 2, 0)));
        if (w == 210) grab(mc, "tour_warzone_field");
        if (w == 212) onServer(server, p -> look(p, c.add(-30, 32, -30), c.add(4, 0, 4)));
        if (w == 230) grab(mc, "tour_warzone_above");
        if (w == 232) onServer(server, p -> look(p, c.add(-14, 3.2, -9), c.add(0, 4, 0)));
        if (w >= 245 && w < 317 && w % 3 == 0) grab(mc, "tour_warzone_anim_" + String.format("%02d", (w - 245) / 3));
        // the nine Old G Corp. soldiers laid out dead in a row on a cleared strip (heads west), each in one of the three
        // poses: the whole row, then the tier 1 three and the tier 3 three up close
        if (w == 318) onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            int x0 = front.getX() - 12, z0 = front.getZ() - 12;
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x0, z0);
            for (int dx = -3; dx <= 3; dx++) for (int dz = -2; dz <= 26; dz++) {
                level.setBlock(new BlockPos(x0 + dx, y - 1, z0 + dz), com.slop.projectminecraft.warzone.WarzoneBlocks.MUD.get().defaultBlockState(), 2);
                for (int dy = 0; dy < 4; dy++) level.setBlock(new BlockPos(x0 + dx, y + dy, z0 + dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            for (int i = 0; i < 9; i++)
                level.setBlock(new BlockPos(x0, y, z0 + 3 * i), com.slop.projectminecraft.warzone.WarzoneBlocks.BODY.get().defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.WEST)
                        .setValue(com.slop.projectminecraft.warzone.WarzoneBlocks.FallenSoldier.SOLDIER, i)
                        .setValue(com.slop.projectminecraft.warzone.WarzoneBlocks.FallenSoldier.POSE, i % 3), 2);
            fallen = new BlockPos(x0, y, z0);
            Vec3 b0 = Vec3.atBottomCenterOf(fallen);
            look(p, b0.add(-6, 8, -5), b0.add(1, 0, 12));
        });
        if (w == 330) grab(mc, "tour_warzone_fallen");
        if (w == 332) onServer(server, p -> {
            Vec3 b0 = Vec3.atBottomCenterOf(fallen);
            look(p, b0.add(-4.2, 3.6, 3), b0.add(0.6, 0.2, 3));
        });
        if (w == 340) grab(mc, "tour_warzone_fallen_t1");
        if (w == 342) onServer(server, p -> {
            Vec3 b0 = Vec3.atBottomCenterOf(fallen);
            look(p, b0.add(-4.6, 4.2, 21), b0.add(0.6, 0.4, 21));
        });
        if (w == 348) grab(mc, "tour_warzone_fallen_t3");
        if (w == 352) onServer(server, p -> p.setGameMode(net.minecraft.world.level.GameType.CREATIVE));
    }

    /** Der Fluchschütze on the grey sheet: at ease, aiming, working the bolt, staggered; his burning head close, twice. */
    static void fluchLooks(Minecraft mc, int w) {
        java.util.function.Function<Integer, MobSheet> sheet = mode -> new MobSheet(l -> {
            var f = com.slop.projectminecraft.registry.ModEntities.FLUCHSCHUTZE.get().create(l);
            if (mode == 1) {
                f.setBodyPose(com.slop.projectminecraft.abno.Fluchschutze.POSE_AIM);
                f.aim = f.aimO = 1;
            }
            if (mode == 2) {
                f.setBodyPose(com.slop.projectminecraft.abno.Fluchschutze.POSE_AIM);
                f.aim = f.aimO = 1;
                f.frozenShot = 13;
            }
            if (mode == 3) f.setBodyPose(com.slop.projectminecraft.abno.Fluchschutze.POSE_STAGGER);
            return f;
        });
        if (w == 2) mc.setScreen(sheet.apply(0));
        if (w == 24) grab(mc, "tour_fluch_looks_idle");
        if (w == 26) mc.setScreen(sheet.apply(1));
        if (w == 46) grab(mc, "tour_fluch_looks_aim");
        if (w == 48) mc.setScreen(sheet.apply(2));
        if (w == 68) grab(mc, "tour_fluch_looks_bolt");
        if (w == 70) mc.setScreen(sheet.apply(3));
        if (w == 90) grab(mc, "tour_fluch_looks_stagger");
        if (w == 92) mc.setScreen(sheet.apply(0).zoom(2.4f).focus(2.3f));
        if (w == 112) grab(mc, "tour_fluch_looks_head_a");
        if (w == 117) grab(mc, "tour_fluch_looks_head_b");
        // animation frames for GIFs: the four sides, then the head close up
        if (w == 120) mc.setScreen(sheet.apply(0));
        if (w >= 130 && w < 190 && w % 2 == 0) grab(mc, "tour_fluch_anim_body_" + String.format("%02d", (w - 130) / 2));
        if (w == 190) mc.setScreen(sheet.apply(0).zoom(2.4f).focus(2.3f));
        if (w >= 200 && w < 260 && w % 2 == 0) grab(mc, "tour_fluch_anim_head_" + String.format("%02d", (w - 200) / 2));
        if (w == 262) mc.setScreen(null);
    }

    /** Der Freischütz on the grey sheet (still, aiming), then in his cell through the window and up close, the egg and his gear. */
    static void looks(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT];
        if (w == 2) mc.setScreen(new MobSheet(l -> com.slop.projectminecraft.registry.ModEntities.FREISCHUTZ.get().create(l)));
        if (w == 22) grab(mc, "tour_ruins_looks_sheet_idle");
        if (w == 24) mc.setScreen(new MobSheet(l -> {
            var f = com.slop.projectminecraft.registry.ModEntities.FREISCHUTZ.get().create(l);
            f.setBodyPose(com.slop.projectminecraft.abno.Freischutz.POSE_AIM);
            return f;
        }));
        if (w == 44) grab(mc, "tour_ruins_looks_sheet_aim");
        if (w == 46) {
            mc.setScreen(null);
            onServer(server, p -> {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                ServerLevel level = p.serverLevel();
                // the one the console keeps in the unit makes way for the posed one
                for (var other : level.getEntitiesOfClass(com.slop.projectminecraft.abno.Freischutz.class, new net.minecraft.world.phys.AABB(piece.world(46, 1, c - 4)).inflate(14)))
                    other.discard();
                freischutz = com.slop.projectminecraft.registry.ModEntities.FREISCHUTZ.get().create(level);
                Vec3 spot = at(52.5, 1, c + 0.5), win = at(LCorpRuinsPiece.UNIT_FRONT, 1, c + 0.5);
                float yaw = (float) Math.toDegrees(Math.atan2(-(win.x - spot.x), win.z - spot.z));
                freischutz.moveTo(spot.x, spot.y, spot.z, yaw, 0);
                freischutz.setYHeadRot(yaw);
                freischutz.yBodyRot = yaw;
                level.addFreshEntity(freischutz);
                look(p, at(40.5, 3.1, c + 0.5), at(52.5, 2.6, c + 0.5));
            });
        }
        if (w == 75) grab(mc, "tour_ruins_looks_window");
        if (w == 77) onServer(server, p -> look(p, at(48.6, 3.0, c - 0.6), at(52.5, 2.7, c + 0.5)));
        if (w == 100) grab(mc, "tour_ruins_looks_close");
        if (w == 102) onServer(server, p -> freischutz.setBodyPose(com.slop.projectminecraft.abno.Freischutz.POSE_AIM));
        if (w == 125) grab(mc, "tour_ruins_looks_close_aim");
        if (w == 127) onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            freischutz.discard();
            level.setBlock(piece.world(52, 1, c), com.slop.projectminecraft.ruins.LCorpBlocks.FREISCHUTZ_EGG.get().defaultBlockState(), 3);
            level.setBlock(piece.world(49, 1, c - 2), com.slop.projectminecraft.ruins.LCorpBlocks.FREISCHUTZ_EGG_DISPLAY.get().defaultBlockState(), 3);
            var stand = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
            Vec3 st = at(49.5, 1, c + 2.5);
            stand.moveTo(st.x, st.y, st.z, 0, 0);
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SUIT.get()));
            level.addFreshEntity(stand);
            look(p, at(47.2, 2.8, c + 0.5), at(51, 1.4, c + 0.5));
        });
        if (w == 150) grab(mc, "tour_ruins_looks_egg_suit");
        if (w == 152) onServer(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            int i = 0;
            p.getInventory().setItem(i++, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
            for (var it : com.slop.projectminecraft.abno.AbnoItems.ALL) p.getInventory().setItem(i++, new net.minecraft.world.item.ItemStack(it.get()));
            p.getInventory().setItem(i++, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.ruins.LCorpBlocks.FREISCHUTZ_EGG_DISPLAY.get()));
        });
        if (w == 165) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (w == 185) grab(mc, "tour_ruins_looks_items");
        if (w == 190) mc.setScreen(null);
    }

    /** The console: it keeps him in his unit, the tank fills with the world's PE, and his egg reforms him when its time is up. */
    static void framework(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT];
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var be = level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4)) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity b ? b : null;
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            java.util.function.Supplier<Integer> him = () -> be == null ? -1 : level.getEntitiesOfClass(com.slop.projectminecraft.abno.Freischutz.class, be.cell()).size();
            java.util.function.Supplier<String> fills = () -> {
                StringBuilder sb = new StringBuilder();
                for (int y = 2; y <= 4; y++) sb.append(" y").append(y).append("=").append(level.getBlockState(piece.world(24, y, 17)).getValue(com.slop.projectminecraft.ruins.LCorpBlocks.TankGlass.FILL));
                return sb.toString();
            };
            if (w == 0) {
                log("framework console " + (be == null ? "MISSING" : "abno=" + be.abno() + " home=" + be.home() + " cell=" + be.cell()));
                if (be != null) for (var f : level.getEntitiesOfClass(com.slop.projectminecraft.abno.Freischutz.class, be.cell())) f.discard();
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                look(p, at(40.5, 3.1, c + 0.5), at(52.5, 2.6, c + 0.5));
            }
            if (w == 40) log("framework respawned in unit: " + him.get());
            if (w == 42) {
                pe.add(server, 1000 - pe.amount());
                look(p, at(26.8, 5.2, 21.6), at(24.5, 2.6, 17.5));
            }
            if (w == 70) log("framework PE " + pe.amount() + "/" + com.slop.projectminecraft.abno.Enkephalin.capacity() + " glass" + fills.get());
            if (w == 72) pe.add(server, 100000);
            if (w == 100) log("framework PE " + pe.amount() + " glass" + fills.get());
            if (w == 104) {
                be.toEgg(level, 80);
                look(p, at(49.4, 2.0, c + 0.5), at(51.5, 1.5, c + 0.5));
            }
            if (w == 122) look(p, at(50.0, 2.1, c + 2.4), at(51.5, 1.5, c + 0.5));
            if (w == 142) look(p, at(54.0, 2.4, c - 1.6), at(51.5, 1.6, c + 0.5));
            if (w == 120) log("framework egg: him " + him.get() + " egg " + level.getBlockState(be.home()).getBlock() + " state " + be.state());
            if (w == 200) log("framework reformed: him " + him.get() + " spot " + level.getBlockState(be.home()).getBlock() + " state " + be.state());
        });
        if (w == 68) grab(mc, "tour_ruins_framework_half");
        if (w == 98) grab(mc, "tour_ruins_framework_full");
        if (w == 118) grab(mc, "tour_ruins_framework_egg");
        if (w == 138) grab(mc, "tour_ruins_framework_egg_side");
        if (w == 158) grab(mc, "tour_ruins_framework_egg_back");
        if (w == 210) grab(mc, "tour_ruins_framework_reformed");
    }

    /** The console's screen: ready, an Insight work filling its boxes, the result; then a Qliphoth meltdown shot across the ruin. */
    static void work(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT];
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var be = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4));
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (w == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                pe.add(server, 300 - pe.amount());
                look(p, at(37.5, 2.6, c - 3.5), at(52.5, 2.6, c + 0.5));
            }
            if (w == 4) be.sendState(p, true);
            if (w == 24) be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.INSIGHT);
            if (w == 200) log("work done: PE " + pe.amount() + " works " + pe.works("freischutz") + " qliphoth " + be.qliphoth());
            if (w == 210) {
                look(p, at(22.5, 4.6, 22.5), at(28, 2.6, 13.5));
                // the meltdown's line is random; here it runs across the hall in view
                be.aim(level, at(14.2, 2.6, 13.5), at(56.5, 2.6, 13.5));
            }
            if (w == 252) log("work meltdown shot fired");
        });
        if (w == 22) grab(mc, "tour_ruins_work_ready");
        if (w == 100) grab(mc, "tour_ruins_work_working");
        if (w == 195) grab(mc, "tour_ruins_work_result");
        if (w == 206) mc.setScreen(null);
        if (w == 236) grab(mc, "tour_ruins_work_aim");
        if (w == 253) grab(mc, "tour_ruins_work_shot");
        if (w == 262) grab(mc, "tour_ruins_work_trail");
    }

    private static net.minecraft.world.entity.animal.Pig requested;

    /** A Request: the scope, a pig named and shot through; then a 7th Request, which goes where he pleases and earns the pipe. */
    static void request(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT];
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var be = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4));
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (w == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                pe.add(server, 500 - pe.amount());
                be.resetCooldown();
                look(p, at(37.5, 2.6, c - 3.5), at(52.5, 2.6, c + 0.5));
                requested = net.minecraft.world.entity.EntityType.PIG.create(level);
                Vec3 sp = at(24.5, 1, 11.5);
                requested.moveTo(sp.x, sp.y, sp.z, 0, 0);
                requested.setNoAi(true);
                level.addFreshEntity(requested);
            }
            if (w == 4) be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.REQUEST);
            if (w == 10) look(p, at(30.5, 2.62, 24.5), at(24.5, 1.5, 11.5));
            if (w == 70) log("request: PE " + pe.amount() + " requests " + pe.requests(p.getUUID()) + " pig " + (requested.isAlive() ? "alive " + requested.getHealth() : "shot"));
            if (w == 80) {
                for (int i = 0; i < 5; i++) pe.addRequest(p.getUUID());
                be.resetCooldown();
                look(p, at(37.5, 2.6, c - 3.5), at(52.5, 2.6, c + 0.5));
            }
            if (w == 84) be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.REQUEST);
            if (w == 92) look(p, at(15.5, 7.5, 27.0), at(30, 2, 10));
            if (w == 160) log("request 7th: requests " + pe.requests(p.getUUID()) + " qliphoth " + be.qliphoth() + " pipe "
                    + p.getInventory().contains(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.DARKFLAME_PIPE.get())));
        });
        if (w == 30) grab(mc, "tour_ruins_request_scope");
        if (w == 32) com.slop.projectminecraft.client.abno.SnipeView.end(true);
        if (w == 50) grab(mc, "tour_ruins_request_circles");
        if (w == 56) grab(mc, "tour_ruins_request_shot");
        if (w == 64) grab(mc, "tour_ruins_request_trail");
        if (w == 96) com.slop.projectminecraft.client.abno.SnipeView.end(true);
        if (w == 128) grab(mc, "tour_ruins_request_seventh");
    }

    /** The terminal (locked, then extracting the suit and the rifle), his gear worn (front, back, first person), the rifle firing and its 7th, the mouth slot. */
    static void gear(Minecraft mc, MinecraftServer server, int w) {
        BlockPos terminal = piece.world(24, 1, 21);
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var pe = com.slop.projectminecraft.abno.Enkephalin.get(level);
            if (w == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                p.setGameMode(GameType.CREATIVE);
                p.getInventory().clearContent();
                pe.add(server, 2000);
                look(p, at(24.5, 2.62, 23.5), at(24.5, 1.5, 21.5));
                com.slop.projectminecraft.abno.Extraction.send(p, terminal, true);
            }
            if (w == 24) {
                pe.addWorks("freischutz", 14);
                p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SHELL.get(), 8));
                p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.DARK_FLAME_EMBER.get(), 2));
                com.slop.projectminecraft.abno.Extraction.send(p, terminal, false);
            }
            if (w == 44) {
                // the suit and the rifle come from the Extraction machine now (its own stop): here they're just handed over
                p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SUIT.get()));
                p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
                log("gear bought: PE " + pe.amount() + " suit " + p.getInventory().contains(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SUIT.get()))
                        + " rifle " + p.getInventory().contains(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get())));
            }
            if (w == 70) {
                p.getInventory().clearContent();
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SUIT.get()));
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
                com.slop.projectminecraft.abno.MouthSlot.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.DARKFLAME_PIPE.get()));
                look(p, at(27.5, 2.62, 20.5), at(27.5, 2.4, 10));
            }
            if (w >= 70 && w < 160) p.yBodyRot = p.getYHeadRot();
            if (w == 160) {
                requested = net.minecraft.world.entity.EntityType.PIG.create(level);
                Vec3 sp = at(27.5, 1, 13.5);
                requested.moveTo(sp.x, sp.y, sp.z, 0, 0);
                requested.setNoAi(true);
                level.addFreshEntity(requested);
            }
            if (w == 166 || w == 180) {
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, requested.position().add(0, 0.5, 0));
                p.getCooldowns().removeCooldown(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get());
                com.slop.projectminecraft.abno.MagicBulletRifle.fire(level, p, p.getMainHandItem());
            }
            if (w == 196) log("gear shots: bullets " + com.slop.projectminecraft.abno.MagicBulletRifle.count(p.getMainHandItem()) + " pig " + (requested.isAlive() ? requested.getHealth() : "dead")
                    + " maxHealth " + p.getMaxHealth() + " speed " + p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
            if (w == 285) p.setGameMode(GameType.SURVIVAL);
            if (w == 200) {
                var st = p.getMainHandItem();
                for (int i = 0; i < 4; i++) {
                    p.getCooldowns().removeCooldown(st.getItem());
                    com.slop.projectminecraft.abno.MagicBulletRifle.fire(level, p, st);
                }
                p.getCooldowns().removeCooldown(st.getItem());
                com.slop.projectminecraft.abno.MagicBulletRifle.fire(level, p, st);
                log("gear 7th fired: bullets " + com.slop.projectminecraft.abno.MagicBulletRifle.count(st));
            }
        });
        if (w == 20) grab(mc, "tour_ruins_gear_terminal_locked");
        if (w == 40) grab(mc, "tour_ruins_gear_terminal_open");
        if (w == 60) grab(mc, "tour_ruins_gear_terminal_bought");
        if (w == 64) mc.setScreen(null);
        if (w == 80) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        if (w == 110) grab(mc, "tour_ruins_gear_worn_front");
        if (w == 112) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 130) grab(mc, "tour_ruins_gear_worn_back");
        if (w == 132) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
        if (w == 150) grab(mc, "tour_ruins_gear_rifle_fp");
        if (w == 170) grab(mc, "tour_ruins_gear_shot");
        if (w == 230) grab(mc, "tour_ruins_gear_seventh");
        if (w == 290) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (w == 310) grab(mc, "tour_ruins_gear_inventory");
        if (w == 320) {
            mc.setScreen(null);
            mc.options.hideGui = true;
        }
    }

    /** His coat worn, from four sides standing and mid-stride, then in the ruin from the front. */
    static void coat(Minecraft mc, MinecraftServer server, int w) {
        if (w == 0) onServer(server, p -> {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SUIT.get()));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
            com.slop.projectminecraft.abno.MouthSlot.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.DARKFLAME_PIPE.get()));
            look(p, at(27.5, 2.62, 20.5), at(27.5, 2.4, 10));
        });
        if (w == 10) mc.setScreen(new MobSheet(l -> mc.player));
        if (w == 30) grab(mc, "tour_ruins_coat_sheet");
        if (w == 32) mc.setScreen(new MobSheet(l -> mc.player, true));
        if (w == 52) grab(mc, "tour_ruins_coat_walk");
        if (w == 53) mc.setScreen(new GearSheet());
        if (w == 66) grab(mc, "tour_ruins_coat_close");
        if (w == 68) {
            mc.setScreen(null);
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        if (w == 94) grab(mc, "tour_ruins_coat_front");
        if (w == 98) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
        if (w == 118) grab(mc, "tour_ruins_coat_fp");
    }

    /** The rifle carried: held across the chest, mid butt-stroke, aimed, slung on the back; then first person (held, aimed, the swing). */
    static void rifle(Minecraft mc, MinecraftServer server, int w) {
        if (w == 0) onServer(server, p -> {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SUIT.get()));
            p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
            com.slop.projectminecraft.abno.MouthSlot.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.DARKFLAME_PIPE.get()));
            look(p, at(27.5, 2.62, 20.5), at(27.5, 2.4, 10));
        });
        if (w == 2) mc.player.getInventory().selected = 0;
        if (w == 10) mc.setScreen(new MobSheet(l -> mc.player));
        if (w == 26) grab(mc, "tour_ruins_rifle_hold");
        if (w == 28) mc.setScreen(new MobSheet(l -> mc.player).swing(0.22f));
        if (w == 40) grab(mc, "tour_ruins_rifle_swing_back");
        if (w == 42) mc.setScreen(new MobSheet(l -> mc.player).swing(0.45f));
        if (w == 54) grab(mc, "tour_ruins_rifle_swing_hit");
        // a screen stops the game letting go of the use key, so the aim holds while the sheet is up
        if (w == 56) {
            mc.setScreen(null);
            mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
            mc.setScreen(new MobSheet(l -> mc.player));
        }
        if (w == 72) grab(mc, "tour_ruins_rifle_aim");
        if (w == 74) {
            mc.setScreen(null);
            mc.gameMode.releaseUsingItem(mc.player);
        }
        if (w == 82) onServer(server, p -> {
            p.getInventory().setItem(3, p.getInventory().getItem(0));
            p.getInventory().setItem(0, net.minecraft.world.item.ItemStack.EMPTY);
        });
        if (w == 92) mc.setScreen(new MobSheet(l -> mc.player));
        if (w == 104) grab(mc, "tour_ruins_rifle_back");
        if (w == 106) {
            mc.setScreen(null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            onServer(server, p -> {
                p.getInventory().setItem(0, p.getInventory().getItem(3));
                p.getInventory().setItem(3, net.minecraft.world.item.ItemStack.EMPTY);
            });
        }
        if (w == 114) grab(mc, "tour_ruins_rifle_fp");
        if (w == 116) {
            net.minecraft.client.KeyMapping.set(mc.options.keyUse.getKey(), true);
            mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        if (w == 126) grab(mc, "tour_ruins_rifle_fp_aim");
        if (w == 128) net.minecraft.client.KeyMapping.set(mc.options.keyUse.getKey(), false);
        if (w == 140) onServer(server, p -> {
            requested = net.minecraft.world.entity.EntityType.PIG.create(p.serverLevel());
            Vec3 sp = at(27.5, 1, 18.6);
            requested.moveTo(sp.x, sp.y, sp.z, 0, 0);
            requested.setNoAi(true);
            p.serverLevel().addFreshEntity(requested);
        });
        if (w == 150) onServer(server, p -> p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, requested.position().add(0, 0.6, 0)));
        if (w == 159) net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
        if (w == 163) grab(mc, "tour_ruins_rifle_fp_swing");
        if (w == 170) onServer(server, p -> log("rifle melee: pig health " + requested.getHealth() + " of " + requested.getMaxHealth()));
    }

    static net.minecraft.world.entity.LivingEntity pigA, pigB, blaze, wolf;
    static java.util.List<net.minecraft.world.entity.LivingEntity> zombies = new java.util.ArrayList<>();

    static <T extends net.minecraft.world.entity.Mob> T still(ServerLevel level, net.minecraft.world.entity.EntityType<T> type, Vec3 at) {
        T m = type.create(level);
        m.moveTo(at.x, at.y, at.z, 180, 0);
        m.setNoAi(true);
        m.setPersistenceRequired();
        level.addFreshEntity(m);
        return m;
    }

    static int df(net.minecraft.world.entity.LivingEntity e) {
        return com.slop.projectminecraft.abno.DarkFlame.level(e);
    }

    static void fireAt(ServerPlayer p, int count) {
        var st = p.getMainHandItem();
        com.slop.projectminecraft.abno.MagicBulletRifle.setCountForTour(st, count);
        p.getCooldowns().removeCooldown(st.getItem());
        com.slop.projectminecraft.abno.MagicBulletRifle.fire(p.serverLevel(), p, st);
    }

    /** Dark Flame and the rifle: the butt-stroke stacking to 3, a fireproof blaze burning, the plain shot (1), charged bullets (1, 2),
     *  the seventh finding a pet, and resonance (E.G.O bullet 3 striking three; the E.G.O seventh striking and coming back). */
    static void darkflame(Minecraft mc, MinecraftServer server, int w) {
        var DF = com.slop.projectminecraft.abno.DarkFlame.EFFECT;
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            if (w == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                p.setGameMode(GameType.SURVIVAL);
                p.getInventory().clearContent();
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
                server.setDifficulty(Difficulty.EASY, true); // hostile mobs stay (the blaze, the zombies)
                pigA = still(level, net.minecraft.world.entity.EntityType.PIG, at(27.5, 1, 18.6));
                look(p, at(27.5, 2.62, 20.5), at(27.5, 2.4, 10));
            }
            if (w == 18 || w == 43 || w == 68 || w == 93) {
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, pigA.position().add(0, 0.5, 0));
                p.attack(pigA);
                log("darkflame melee: pig DF " + df(pigA) + " health " + pigA.getHealth());
                pigA.setHealth(pigA.getMaxHealth());
            }
            if (w == 100) {
                blaze = still(level, net.minecraft.world.entity.EntityType.BLAZE, at(25.0, 1, 16.0));
                com.slop.projectminecraft.abno.DarkFlame.set(blaze, 3, 120);
                log("darkflame blaze set: DF " + df(blaze) + " health " + blaze.getHealth() + " fireImmune " + blaze.fireImmune());
                p.setGameMode(GameType.CREATIVE);
                com.slop.projectminecraft.abno.DarkFlame.set(p, 2, 200);
                Vec3 side = at(30.0, 1, 19.5);
                pigA.teleportTo(side.x, side.y, side.z);
                com.slop.projectminecraft.abno.DarkFlame.set(pigA, 3, 200);
            }
            if (w == 146) log("darkflame blaze after 2s: DF " + df(blaze) + " health " + blaze.getHealth());
            if (w == 148) {
                p.setGameMode(GameType.SURVIVAL);
                p.removeEffect(DF);
                p.setHealth(p.getMaxHealth());
                pigB = still(level, net.minecraft.world.entity.EntityType.PIG, at(27.5, 1, 13.5));
            }
            if (w == 150 || w == 170 || w == 200) p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, pigB.position().add(0, 0.5, 0));
            if (w == 165 || w == 196 || w == 226) {
                log("darkflame shot: pigB DF " + df(pigB) + " count " + com.slop.projectminecraft.abno.MagicBulletRifle.count(p.getMainHandItem()));
                pigB.setHealth(pigB.getMaxHealth());
            }
            if (w == 230) {
                var dog = net.minecraft.world.entity.EntityType.WOLF.create(level);
                Vec3 wa = at(29.5, 1, 20.5);
                dog.moveTo(wa.x, wa.y, wa.z, 0, 0);
                dog.tame(p);
                dog.setNoAi(true);
                level.addFreshEntity(dog);
                wolf = dog;
                fireAt(p, 6);
            }
            if (w == 262) log("darkflame seventh: wolf DF " + df(wolf) + " health " + wolf.getHealth() + " count " + com.slop.projectminecraft.abno.MagicBulletRifle.count(p.getMainHandItem()));
            if (w == 270) {
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SUIT.get()));
                com.slop.projectminecraft.abno.MouthSlot.insert(p, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.abno.AbnoItems.DARKFLAME_PIPE.get()));
                p.setHealth(p.getMaxHealth());
                zombies.clear();
                double[][] zs = {{27.5, 13.0}, {25.0, 11.5}, {30.0, 11.5}, {26.0, 9.0}, {29.0, 8.5}, {24.0, 13.5}, {31.0, 14.0}, {27.5, 7.0}};
                for (double[] z : zs) zombies.add(still(level, net.minecraft.world.entity.EntityType.ZOMBIE, at(z[0], 1, z[1])));
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, zombies.get(0).position().add(0, 1.0, 0));
                log("darkflame resonance: " + com.slop.projectminecraft.abno.MagicBulletRifle.resonating(p));
                // the burn's kill goes to whoever lit it
                var burnt = still(level, net.minecraft.world.entity.EntityType.ZOMBIE, at(20.5, 1, 12.5));
                burnt.setHealth(1.5f);
                com.slop.projectminecraft.abno.DarkFlame.set(burnt, 1, 60, p);
                creditTest = burnt;
            }
            if (w == 274) fireAt(p, 2);
            if (w == 300 && creditTest != null) log("darkflame kill credit: dead " + creditTest.isDeadOrDying() + " credit " + (creditTest.getKillCredit() == null ? null : creditTest.getKillCredit().getName().getString())
                    + " lastHurtByPlayer " + (creditTest.getLastHurtByMob() == p) + " source " + (creditTest.getLastDamageSource() == null ? null : creditTest.getLastDamageSource().getEntity()));
            if (w == 300) {
                int n = 0;
                for (var z : zombies) if (df(z) >= 3) n++;
                log("darkflame ego bullet 3: zombies with DF3 " + n);
                for (var z : zombies) {
                    z.removeEffect(DF);
                    z.setHealth(z.getMaxHealth());
                }
            }
            if (w == 304) {
                p.setHealth(p.getMaxHealth());
                fireAt(p, 6);
            }
            if (w == 430) {
                int n = 0;
                int dead = 0;
                for (var z : zombies) {
                    if (df(z) >= 7) n++;
                    if (!z.isAlive()) dead++;
                }
                log("darkflame ego seventh: zombies dead " + dead);
                log("darkflame ego seventh: zombies struck " + n + ", you DF " + df(p) + " health " + p.getHealth() + "/" + p.getMaxHealth());
                server.setDifficulty(Difficulty.PEACEFUL, true);
            }
        });
        if (w == 2) mc.player.getInventory().selected = 0;
        if (w == 104) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        if (w == 126) grab(mc, "tour_ruins_df_third");
        if (w == 128) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
        }
        if (w == 140) grab(mc, "tour_ruins_df_fp");
        // the plain shot: raised and let go before the charge
        if (w == 152) {
            net.minecraft.client.KeyMapping.set(mc.options.keyUse.getKey(), true);
            mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        if (w == 160) net.minecraft.client.KeyMapping.set(mc.options.keyUse.getKey(), false);
        // charged: bullet 1, then bullet 2
        for (int start : new int[]{172, 202}) {
            if (w == start) {
                net.minecraft.client.KeyMapping.set(mc.options.keyUse.getKey(), true);
                mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
            }
            if (w == start + 18) grab(mc, "tour_ruins_df_charged");
            if (w == start + 20) net.minecraft.client.KeyMapping.set(mc.options.keyUse.getKey(), false);
        }
        if (w == 282) grab(mc, "tour_ruins_df_ego3");
        if (w == 340) grab(mc, "tour_ruins_df_ego7_cutin");
        if (w == 372) grab(mc, "tour_ruins_df_ego7_chain");
        if (w == 418) grab(mc, "tour_ruins_df_ego7_back");
    }

    static int lastKey = -1;
    static final java.util.Set<String> GRABBED = new java.util.HashSet<>();
    static volatile String pendingGrab;
    static final java.util.Set<Integer> STRUCK = new java.util.HashSet<>();
    static boolean wasDead, resaved, resumedLogged;
    static boolean logHits;

    @SubscribeEvent
    public static void onPlayerHit(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if (logHits && e.getEntity() instanceof ServerPlayer p)
            log("fight: hit " + e.getSource().getMsgId() + " " + e.getNewDamage() + " (asked " + e.getOriginalDamage() + ") -> health " + p.getHealth()
                    + " fragile " + p.hasEffect(com.slop.projectminecraft.abno.Fragile.EFFECT));
    }
    static net.minecraft.world.entity.LivingEntity creditTest;

    static int lamps(ServerLevel level, net.minecraft.world.level.block.Block b) {
        int n = 0;
        for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(piece.world(0, 0, 0), piece.world(LCorpRuinsPiece.WIDTH - 1, 14, LCorpRuinsPiece.DEPTH - 1)))
            if (level.getBlockState(q).is(b)) n++;
        return n;
    }

    /** The rifle in hands other than the player's main hand: a zombie's, and the player's offhand. */
    static void hands(Minecraft mc, MinecraftServer server, int w) {
        if (w == 0) onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            server.setDifficulty(Difficulty.EASY, true);
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
            var z = still(level, net.minecraft.world.entity.EntityType.ZOMBIE, at(27.5, 1, 14.5));
            z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
            look(p, at(27.5, 2.62, 20.5), at(27.5, 2.4, 10));
        });
        if (w == 10) mc.setScreen(new MobSheet(l -> l.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, mc.player.getBoundingBox().inflate(20)).stream().findFirst().orElse(null)));
        if (w == 28) grab(mc, "tour_ruins_hands_zombie");
        if (w == 30) mc.setScreen(new MobSheet(l -> mc.player));
        if (w == 48) grab(mc, "tour_ruins_hands_offhand");
        if (w == 50) mc.setScreen(null);
        if (w == 60) onServer(server, p -> {
            for (var z : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, p.getBoundingBox().inflate(30))) z.discard();
            p.getInventory().clearContent();
            server.setDifficulty(Difficulty.PEACEFUL, true);
        });
    }

    /** After the win: the lamps back to white, the egg, then three days on, he stands again. */
    static void reform(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT];
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var be = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4));
            if (w == 0) {
                look(p, at(40.5, 2.62, c + 0.5), at(52.5, 2.6, c + 0.5)); // back in the ruin (the Seventh may have sent them to spawn)
                log("reform: state " + be.state() + " (1 egg) block " + level.getBlockState(be.home()).getBlock() + " | lamps blue " + lamps(level, com.slop.projectminecraft.ruins.LCorpBlocks.LAMP_BLUE.get())
                        + " white " + lamps(level, com.slop.projectminecraft.ruins.LCorpBlocks.LAMP.get()) + " red " + lamps(level, com.slop.projectminecraft.ruins.LCorpBlocks.EMERGENCY_LAMP.get())
                        + " | freischutz " + level.getEntitiesOfClass(com.slop.projectminecraft.abno.Freischutz.class, be.cell()).size());
                if (be.state() != 1) be.toEgg(level, com.slop.projectminecraft.Config.REFORM_DAYS.get() * 24000L); // run on its own
                // three days later
                // the way a player would: /time add (it moves only the day clock)
                long before = level.getDayTime();
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time add " + (com.slop.projectminecraft.Config.REFORM_DAYS.get() * 24000L + 20));
                log("reform: /time add: day time " + before + " -> " + level.getDayTime() + ", game time " + level.getGameTime());
            }
            if (w == 40) {
                // the tank at a little Enkephalin: it should show already
                var e = com.slop.projectminecraft.abno.Enkephalin.get(level);
                StringBuilder fills = new StringBuilder();
                for (int pe : new int[]{0, 10, 30, 200}) {
                    e.add(server, pe - e.amount());
                    be.drawnReset();
                    be.drawTankNow(level);
                    int sum = 0;
                    for (int x = 23; x <= 25; x++) for (int y = 2; y <= 4; y++) for (int z = 16; z <= 18; z++) {
                        var gs = level.getBlockState(piece.world(x, y, z));
                        if (gs.hasProperty(com.slop.projectminecraft.ruins.LCorpBlocks.TankGlass.FILL) && gs.getValue(com.slop.projectminecraft.ruins.LCorpBlocks.TankGlass.FILL) > 0) sum = Math.max(sum, (y - 2) * 4 + gs.getValue(com.slop.projectminecraft.ruins.LCorpBlocks.TankGlass.FILL));
                    }
                    fills.append(pe).append(" PE -> ").append(sum).append("/12, ");
                }
                log("reform: tank " + fills);
            }
            if (w == 60) log("reform: game time now " + level.getGameTime() + " | 3 days on: state " + be.state() + " (0 contained) block " + level.getBlockState(be.home()).getBlock()
                    + " | freischutz " + level.getEntitiesOfClass(com.slop.projectminecraft.abno.Freischutz.class, be.cell()).size());
        });
        if (w == 62) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            onServer(server, p -> look(p, at(40.5, 2.62, c + 0.5), at(52.5, 2.6, c + 0.5)));
        }
        if (w == 80) grab(mc, "tour_ruins_reform");
    }

    /** Held still as a cutscene holds its target (Stasis), for five seconds each: Scorched Girl on her way out, then Der Freischütz aiming. */
    static void stasisHold(Minecraft mc, MinecraftServer server, int w) {
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var her = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, LCorpRuinsPiece.SCORCHED_Z - 4));
            int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT];
            var his = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4));
            if (w == 0) {
                server.setDifficulty(Difficulty.NORMAL, true);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                look(p, at(37.0, 2.62, 21.5), at(40.5, 2.0, 34.5));
                her.profile().keepInUnit(her, level);
            }
            if (w == 20) her.profile().meltdown(her, level);
            if (w > 20 && w <= 260 && her.event() instanceof com.slop.projectminecraft.abno.scorched.ScorchedBreach b && b.girl() != null) {
                if (w == 100) com.slop.projectminecraft.apocalypse.Stasis.holdOne(level, b.girl(), 100);
                if (w % 20 == 0) log(String.format("stasis: scorched +%d held %b phase %s at %.2f %.2f anim %s", w, com.slop.projectminecraft.apocalypse.Stasis.held(b.girl()), b.phaseName(), b.girl().getX(), b.girl().getZ(), com.slop.projectminecraft.abno.scorched.ScorchedGirl.ANIMS[b.girl().anim()]));
            }
            if (w == 262) her.profile().keepInUnit(her, level);
            if (w == 270) look(p, at(40.5, 2.62, c + 0.5), at(52.5, 2.6, c + 0.5));
            if (w == 280 || w == 284) his.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.SUPPRESS);
            var f = his.fight();
            if (w > 280 && f != null) {
                p.setHealth(p.getMaxHealth());
                if (w == 380 && f.bossEntity() != null) com.slop.projectminecraft.apocalypse.Stasis.holdOne(level, f.bossEntity(), 100);
                if (w % 10 == 0) log(String.format("stasis: freischutz +%d held %b bullet %d phase %d left %d age %d", w, f.bossEntity() != null && com.slop.projectminecraft.apocalypse.Stasis.held(f.bossEntity()), f.bullet(), f.phase(), f.windowLeft(), f.attackAge()));
            }
        });
    }

    /** The suppression from start to egg: every bullet in turn (a screenshot each), staggered each time he lowers the rifle. */
    static void fight(Minecraft mc, MinecraftServer server, int w) {
        int c = LCorpRuinsPiece.UNIT_Z[LCorpRuinsPiece.SEALED_UNIT];
        onServer(server, p -> {
            ServerLevel level = p.serverLevel();
            var be = (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) level.getBlockEntity(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4));
            if (w == 0) {
                server.setDifficulty(Difficulty.EASY, true);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                p.setGameMode(GameType.SURVIVAL);
                p.getInventory().clearContent();
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get()));
                com.slop.projectminecraft.Config.FIGHT_WINDOW.set(2);
                p.removeAllEffects();
                p.setHealth(p.getMaxHealth());
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                look(p, at(40.5, 2.62, c + 0.5), at(52.5, 2.6, c + 0.5));
                lastKey = -1;
            }
            if (w == 4 || w == 8) be.action(p, com.slop.projectminecraft.abno.WorkConsoleBlockEntity.SUPPRESS);
            if (w == 14) look(p, at(30.5, 2.62, 18.5), at(30.5, 2.4, 6));
            if (w % 20 == 0 && p.isAlive()) p.setHealth(p.getMaxHealth());
            if (!p.isAlive() && !wasDead) log("fight: player died (bullet " + (be.fight() == null ? -1 : be.fight().bullet()) + ")");
            wasDead = !p.isAlive();
            if (w == 40) log("fight: lamps blue " + lamps(level, com.slop.projectminecraft.ruins.LCorpBlocks.LAMP_BLUE.get())
                    + " white " + lamps(level, com.slop.projectminecraft.ruins.LCorpBlocks.LAMP.get()) + " red " + lamps(level, com.slop.projectminecraft.ruins.LCorpBlocks.EMERGENCY_LAMP.get()));
            var f = be.fight();
            // the chunk unloads and loads again mid-fight (the console saved and read back)
            if (f != null && !resaved && f.bullet() == 2 && f.phase() == 1) {
                resaved = true;
                String before = "segments " + f.segments() + " bullet " + f.bullet() + " phase " + f.phase();
                var tag = be.saveWithFullMetadata(level.registryAccess());
                be.setRemoved();
                be.clearRemoved();
                be.loadWithComponents(tag, level.registryAccess());
                log("fight: saved and unloaded (" + before + ") fight now " + be.fight() + " | saved " + tag.getCompound("Fight"));
                return;
            }
            if (resaved && !resumedLogged && f != null) {
                resumedLogged = true;
                log("fight: resumed: segments " + f.segments() + " bullet " + f.bullet() + " phase " + f.phase());
            }
            if (f == null) {
                if (w > 20 && lastKey != 99) {
                    lastKey = 99;
                    var e = com.slop.projectminecraft.abno.Enkephalin.get(level);
                    log("fight over: state " + be.state() + " beaten " + e.beaten("freischutz") + " PE " + e.amount() + " egg " + level.getBlockState(be.home()).getBlock());
                    com.slop.projectminecraft.Config.FIGHT_WINDOW.set(6);
                    server.setDifficulty(Difficulty.PEACEFUL, true);
                }
                return;
            }
            logHits = f.bullet() == 6;
            int key = f.bullet() * 10 + f.phase();
            if (key != lastKey) {
                lastKey = key;
                log("fight: bullet " + f.bullet() + " phase " + f.phase() + " segments " + f.segments() + " health " + p.getHealth() + " DF " + df(p));
            }
            String name = f.phase() == 0 && f.attackAge() >= 22 ? "tour_ruins_fight_b" + f.bullet() + "_s" + f.segments()
                    : f.phase() == 2 && f.windowLeft() <= 40 ? "tour_ruins_fight_stagger_s" + f.segments() : null;
            if (name != null && GRABBED.add(name)) pendingGrab = name;
            // he lowers the rifle: one heavy blow from the doorway staggers him
            if (f.phase() == 1 && f.windowLeft() <= 30 && STRUCK.add(f.bullet() * 10 + f.segments())) {
                var boss = f.bossEntity();
                if (boss != null) {
                    log("fight: he's at " + boss.blockPosition() + " in cell " + be.cell().contains(boss.position()) + ", " + String.format("%.1f", boss.distanceTo(p)) + " from the player");
                    boss.hurt(level.damageSources().playerAttack(p), 61);
                }
            }
        });
        if (w == 2) {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        // a screenshot as each bullet's lines show, and as he staggers (named on the server, taken here)
        String g = pendingGrab;
        if (g != null) {
            pendingGrab = null;
            grab(mc, g);
        }
    }

    static void rooms(Minecraft mc, MinecraftServer server, int t) {
        int shot = t / 50, w = t % 50;
        // the shots, then the dark main room, then the hatch from above
        if (shot < SHOTS.length) {
            double[] s = SHOTS[shot];
            if (w == 0) onServer(server, p -> {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                look(p, at(s[0], s[1], s[2]), at(s[3], s[4], s[5]));
            });
            if (w == 45) grab(mc, "tour_ruins_" + String.format("%02d", shot) + "_" + NAMES[shot]);
        } else if (shot == SHOTS.length) {
            double[] s = SHOTS[0];
            if (w == 0) onServer(server, p -> {
                p.removeEffect(MobEffects.NIGHT_VISION);
                look(p, at(s[0], s[1], s[2]), at(s[3], s[4], s[5]));
            });
            if (w == 45) grab(mc, "tour_ruins_" + SHOTS.length + "_hall_dark");
        } else if (shot == SHOTS.length + 1) {
            if (w == 0) onServer(server, p -> {
                Vec3 hatch = at(6.5, piece.top() + 1, 17.5);
                look(p, hatch.add(9, 7, 9), hatch);
            });
            if (w == 45) grab(mc, "tour_ruins_" + (SHOTS.length + 1) + "_hatch");
        }
    }

    /** Lays the ruin down like /place structure does, keeping the piece so the camera can find its rooms. */
    static void place(ServerLevel level, BlockPos pos) {
        Structure st = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ProjectMinecraft.id("lcorp_ruins"));
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        StructureStart start = st.generate(level.registryAccess(), gen, gen.getBiomeSource(), level.getChunkSource().randomState(),
                level.getStructureManager(), level.getSeed(), new ChunkPos(pos), 0, level, b -> true);
        if (!start.isValid()) {
            log("FAILED to generate");
            return;
        }
        piece = (LCorpRuinsPiece) start.getPieces().get(0);
        BoundingBox bb = start.getBoundingBox();
        ChunkPos min = new ChunkPos(SectionPos.blockToSectionCoord(bb.minX()), SectionPos.blockToSectionCoord(bb.minZ()));
        ChunkPos max = new ChunkPos(SectionPos.blockToSectionCoord(bb.maxX()), SectionPos.blockToSectionCoord(bb.maxZ()));
        ChunkPos.rangeClosed(min, max).forEach(cp -> {
            level.getChunk(cp.x, cp.z);
            start.placeInChunk(level, level.structureManager(), gen, level.getRandom(),
                    new BoundingBox(cp.getMinBlockX(), level.getMinBuildHeight(), cp.getMinBlockZ(), cp.getMaxBlockX(), level.getMaxBuildHeight(), cp.getMaxBlockZ()), cp);
        });
        // registered like a generated ruin (unlike /place), so code that looks the ruin up (the Extraction rebuild) finds it
        ChunkPos origin = start.getChunkPos();
        var originChunk = level.getChunk(origin.x, origin.z);
        originChunk.setStartForStructure(st, start);
        originChunk.setUnsaved(true);
        ChunkPos.rangeClosed(min, max).forEach(cp -> {
            var c = level.getChunk(cp.x, cp.z);
            c.addReferenceForStructure(st, origin.toLong());
            c.setUnsaved(true);
        });
        for (int c : LCorpRuinsPiece.UNIT_Z) log("unit " + c + ": door " + level.getBlockState(piece.world(LCorpRuinsPiece.UNIT_FRONT, 1, c - 3))
                + " / " + level.getBlockState(piece.world(LCorpRuinsPiece.UNIT_FRONT, 2, c - 3)) + " console " + level.getBlockState(piece.world(LCorpRuinsPiece.UNIT_FRONT - 1, 1, c - 4)));
        // the tank shows the world's Enkephalin: give it some so the room shots show it part filled
        com.slop.projectminecraft.abno.Enkephalin.get(level).add(level.getServer(), 700 - com.slop.projectminecraft.abno.Enkephalin.get(level).amount());
        log("placed " + bb + " facing " + piece.getOrientation() + " floor " + piece.world(0, 1, 0).getY() + " top " + piece.top());
    }

    static Vec3 at(double x, double y, double z) {
        BlockPos a = piece.world((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        // the fractions follow the turn: work them out from two neighbouring blocks
        BlockPos bx = piece.world((int) Math.floor(x) + 1, (int) Math.floor(y), (int) Math.floor(z));
        BlockPos bz = piece.world((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z) + 1);
        double fx = x - Math.floor(x), fy = y - Math.floor(y), fz = z - Math.floor(z);
        return new Vec3(a.getX() + 0.5 + (bx.getX() - a.getX()) * (fx - 0.5) + (bz.getX() - a.getX()) * (fz - 0.5), a.getY() + fy,
                a.getZ() + 0.5 + (bx.getZ() - a.getZ()) * (fx - 0.5) + (bz.getZ() - a.getZ()) * (fz - 0.5));
    }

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

    private LCorpTour() {}
}
