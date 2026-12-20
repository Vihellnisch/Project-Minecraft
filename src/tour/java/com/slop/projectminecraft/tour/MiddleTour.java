package com.slop.projectminecraft.tour;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.middle.MiddleClient;
import com.slop.projectminecraft.middle.Middle;
import com.slop.projectminecraft.middle.Grudge;
import com.slop.projectminecraft.middle.MiddleBlocks;
import com.slop.projectminecraft.middle.MiddleSibling;
import com.slop.projectminecraft.middle.MiddleSpawns;
import com.slop.projectminecraft.middle.Ricardo;
import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import com.slop.projectminecraft.registry.ModEntities;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * ./gradlew runTourClient -DtourMiddle=true [-DtourOnly=middle_looks]: the Middle (1.5).
 * middle_looks: Ricardo on a sheet (calm, tattoos burning, his face close), both Little Brothers, then the player with every
 * chain stage and tattoo, the Identity's gear (shades up, then down and burning).
 * siblings: two Little Brothers at grudge 0 (leave you be), 2 (stare and write you down), 3 (come for you); one on guard, hit
 * through it (he counters); one killed (drops, the grudge, the other's Vengeance Tattoo); one burning at 5 Vengeance.
 * grudge: offences, a day's grace then decay to the floor of 1, 3 (the tag by your bed, the HUD, Ricardo due) then nightfall
 * (he comes), 3 in a day (he comes at once), settled (he doesn't), a hair coupon picked up (+2).
 * ricardo_arrives: his entrance (COMPLETE AND TOTAL EXTERMINATION from the sky, in front of you), filmed in frames _fNN.
 * gear: winding the chain (4 stages, the fifth refused, one unwound), punches with it and the Forearm tattoo, the tattoo chart
 * (inking, a locked one refused), the Book writing names (a hit, a pet killed, a creeper by your bed, one by hand) and its bonus.
 * Screenshots tour_mid_*. Logs "TOUR middle ..."
 * Delete run-tour/saves/mid_test first.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class MiddleTour {
    static final boolean ENABLED = Boolean.getBoolean("projectminecraft.tour") && Boolean.getBoolean("projectminecraft.tour.middle");
    private static final String WORLD = "mid_test";

    private record Stop(String name, int length) {}

    private static final List<Stop> STOPS = new ArrayList<>();

    static {
        STOPS.add(new Stop("middle_looks", 260));
        STOPS.add(new Stop("siblings", 360));
        STOPS.add(new Stop("sibling_visit", 420));
        STOPS.add(new Stop("counter_stress", 520));
        STOPS.add(new Stop("fixes_check", 180));
        STOPS.add(new Stop("grudge", 280));
        STOPS.add(new Stop("ricardo_arrives", 200));
        STOPS.add(new Stop("gear", 240));
        STOPS.add(new Stop("ricardo_moves", 690));
        STOPS.add(new Stop("ricardo_yield", 250));
        STOPS.add(new Stop("middle_id", 520));
        String only = System.getProperty("projectminecraft.tour.only", "");
        if (!only.isEmpty()) STOPS.removeIf(st -> Arrays.stream(only.split(",")).noneMatch(st.name::equals));
    }

    private static boolean opened;
    private static Vec3 origin = Vec3.ZERO;
    private static final List<MiddleSibling> sibs = new ArrayList<>();
    private static volatile boolean writingSeen, grabWriting;
    private static BlockPos tagAt;
    private static int ticks = -1, quitting = -1;

    static void log(String s) {
        ProjectMinecraft.LOGGER.info("TOUR middle " + s);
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
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261212L, false, false),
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
                run(mc, server, s, since - at, STOPS.indexOf(s));
                return;
            }
            at += s.length;
        }
        log("done");
        finish(mc);
    }

    private static void run(Minecraft mc, MinecraftServer server, Stop s, int w, int index) {
        String shot = "tour_mid_" + String.format("%02d", index) + "_" + s.name;
        switch (s.name) {
            case "middle_looks" -> {
                if (w == 2) mc.setScreen(new MobSheet(l -> ModEntities.RICARDO.get().create(l)));
                if (w == 22) grab(mc, shot + "_ricardo");
                if (w == 24) MiddleClient.tourGlow = 1f;
                if (w == 34) grab(mc, shot + "_ricardo_glow");
                if (w == 36) {
                    MiddleClient.tourGlow = 0f;
                    mc.setScreen(new MobSheet(l -> ModEntities.RICARDO.get().create(l)).zoom(2.6f).focus(1.9f));
                }
                if (w == 56) grab(mc, shot + "_ricardo_face");
                if (w == 58) mc.setScreen(new MobSheet(l -> ModEntities.RICARDO.get().create(l), true));
                if (w == 78) grab(mc, shot + "_ricardo_walk");
                for (int v = 0; v < MiddleSibling.VARIANTS; v++) {
                    int k = v, at = 80 + v * 22;
                    if (w == at) mc.setScreen(new MobSheet(l -> {
                        MiddleSibling m = ModEntities.MIDDLE_SIBLING.get().create(l);
                        m.setVariant(k);
                        return m;
                    }));
                    if (w == at + 20) grab(mc, shot + "_sibling_" + (char) ('a' + v));
                }
                // the player: every chain stage and tattoo (alone: the arms only), then the Identity's gear
                if (w == 126) onServer(server, p -> {
                    Middle.setChains(p, Middle.MAX_CHAINS);
                    Middle.setTattoos(p, (1 << Middle.TATTOOS.length) - 1);
                    log("looks: chains " + Middle.chains(p) + " tattoos " + Integer.toBinaryString(Middle.tattoos(p)));
                });
                if (w == 130) mc.setScreen(new MobSheet(l -> mc.player));
                if (w == 150) grab(mc, shot + "_player_chains_tattoos");
                if (w == 152) mc.setScreen(new MobSheet(l -> mc.player).zoom(2.4f).focus(1.55f));
                if (w == 172) grab(mc, shot + "_player_face");
                if (w == 174) {
                    MiddleClient.tourGear = true;
                    mc.setScreen(new MobSheet(l -> mc.player));
                }
                if (w == 194) grab(mc, shot + "_player_id");
                if (w == 196) {
                    MiddleClient.tourGlasses = true;
                    MiddleClient.tourGlow = 1f;
                    mc.setScreen(new MobSheet(l -> mc.player).zoom(2.0f).focus(1.4f));
                }
                if (w == 216) grab(mc, shot + "_player_id_burning");
                if (w == 218) mc.setScreen(new MobSheet(l -> mc.player, true));
                if (w == 238) grab(mc, shot + "_player_id_walk");
                if (w == 240) {
                    MiddleClient.tourGear = MiddleClient.tourGlasses = false;
                    MiddleClient.tourGlow = 0;
                    mc.setScreen(null);
                }
            }
            case "siblings" -> siblings(mc, server, w, shot);
            case "sibling_visit" -> siblingVisit(mc, server, w, shot);
            case "counter_stress" -> counterStress(mc, server, w, shot);
            case "fixes_check" -> fixesCheck(mc, server, w, shot);
            case "grudge" -> grudge(mc, server, w, shot);
            case "ricardo_arrives" -> arrives(mc, server, w, shot);
            case "gear" -> gear(mc, server, w, shot);
            case "ricardo_moves" -> moves(mc, server, w, shot);
            case "ricardo_yield" -> yieldStop(mc, server, w, shot);
            case "middle_id" -> middleId(mc, server, w, shot);
            default -> {}
        }
    }

    /** A naturally spawned group (24 blocks off, out of sight) walks over to have a look at you. */
    private static void siblingVisit(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 3, false, false));
            Grudge.settle(p, false);
            Grudge.set(p, 0);
            p.serverLevel().getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(80)).forEach(e -> e.discard());
            origin = p.position();
            sibs.clear();
            MiddleSpawns.group(p.serverLevel(), MiddleSpawns.ground(p.serverLevel(), origin.add(0, 0, 24)), 3, null, p);
            sibs.addAll(p.serverLevel().getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(40)));
            look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(0, 1.2, 10));
        });
        if (w == 1 || w == 100 || w == 200 || w == 300 || w == 410) onServer(server, p -> log("sibling visit w=" + w + ": distances "
                + sibs.stream().map(e -> e.isAlive() ? String.format("%.1f", e.distanceTo(p)) : "gone").toList()
                + ", targets " + sibs.stream().map(e -> e.getTarget() == null ? "none" : "player").toList()));
        if (w == 300) grab(mc, shot + "_arrived");
    }

    static final java.util.List<net.minecraft.world.entity.monster.Zombie> ZOMBIES = new java.util.ArrayList<>();

    /** Payback under pressure: three zombies on you, guarding whenever it's up, then the other moves must still go. */
    private static void counterStress(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            clearMiddle(p);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.serverLevel().setDayTime(p.serverLevel().getDayTime() / 24000 * 24000 + 6000);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 60, 3, false, false));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 20 * 60, 4, false, false));
            origin = p.position();
            p.getInventory().add(new ItemStack(ModItems.LCB_PDA.get()));
            ItemStack card = new ItemStack(ModItems.MIDDLE_CARD.get());
            com.slop.projectminecraft.identity.Identity.syncCard(p, card, com.slop.projectminecraft.identity.Identity.MIDDLE);
            com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.MIDDLE);
            com.slop.projectminecraft.identity.MiddleKit.tourSetup(p, 3, 30, 0);       // max Tattoo: the counter's the small HAIR COUPONS
            ZOMBIES.clear();
            for (int i = 0; i < 3; i++) {
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.serverLevel());
                double a = i * 2.1;
                z.moveTo(origin.x + Math.cos(a) * 3, origin.y, origin.z + Math.sin(a) * 3, 0, 0);
                z.setTarget(p);
                z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
                z.setHealth(400);
                p.serverLevel().addFreshEntity(z);
                ZOMBIES.add(z);
            }
            log("counter: start | " + com.slop.projectminecraft.identity.MiddleKit.debug(p));
        });
        if (w > 10 && w < 420) onServer(server, p -> {
            if (com.slop.projectminecraft.identity.MiddleKit.skill(p) == 0 && w % 15 == 0) com.slop.projectminecraft.identity.MiddleKit.guard(p);
            if (w % 20 == 0) log("counter w=" + w + ": " + com.slop.projectminecraft.identity.MiddleKit.debug(p) + " hp " + String.format("%.1f", p.getHealth()));
        });
        if (w == 420) onServer(server, p -> {
            ZOMBIES.forEach(z -> z.discard());
            log("counter: zombies gone | " + com.slop.projectminecraft.identity.MiddleKit.debug(p));
        });
        if (w == 440) onServer(server, p -> {
            com.slop.projectminecraft.identity.MiddleKit.use(p, false);
            log("counter: right-click after -> " + com.slop.projectminecraft.identity.MiddleKit.debug(p));
        });
        if (w == 500) onServer(server, p -> {
            com.slop.projectminecraft.identity.MiddleKit.swing(p);
            log("counter: swing after -> " + com.slop.projectminecraft.identity.MiddleKit.debug(p));
        });
    }

    static float hpBefore;

    /** HAIR COUPONS locked below tier III; Boss Fight on Ricardo's bar, natural spawns stopped; EXTERMINATION dodged after it settles. */
    private static void fixesCheck(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            clearMiddle(p);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.serverLevel().setDayTime(p.serverLevel().getDayTime() / 24000 * 24000 + 6000);
            origin = p.position();
            p.getInventory().add(new ItemStack(ModItems.LCB_PDA.get()));
            ItemStack card = new ItemStack(ModItems.MIDDLE_CARD.get());
            com.slop.projectminecraft.identity.Identity.syncCard(p, card, com.slop.projectminecraft.identity.Identity.MIDDLE);
            com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.MIDDLE);
            com.slop.projectminecraft.identity.MiddleKit.tourSetup(p, 1, 30, 0);
            com.slop.projectminecraft.identity.MiddleKit.use(p, true);
            log("fixes: tier I sneak+use -> skill " + com.slop.projectminecraft.identity.MiddleKit.skill(p) + " (0: locked)");
            Grudge.settle(p, true);
            Grudge.offend(p, 3, "tour: killed brothers after settling");
            log("fixes: settled, offended by 3 -> grudge " + Grudge.level(p) + " (0: they let it go)");
            Grudge.settle(p, false);
            MiddleSpawns.reset(p);
            ricardo = com.slop.projectminecraft.registry.ModEntities.RICARDO.get().create(p.level());
            ricardo.moveTo(origin.x, origin.y, origin.z + 6, 180, 0);
            ricardo.hunting = p.getUUID();
            ricardo.tourHold = true;
            p.level().addFreshEntity(ricardo);
            look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(0, 1.6, 6));
        });
        if (w == 20) onServer(server, p -> {
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.serverLevel());
            z.moveTo(origin.x + 20, origin.y, origin.z, 0, 0);
            net.neoforged.neoforge.event.EventHooks.finalizeMobSpawn(z, p.serverLevel(), p.serverLevel().getCurrentDifficultyAt(z.blockPosition()),
                    net.minecraft.world.entity.MobSpawnType.NATURAL, null);
            log("fixes: boss fight " + com.slop.projectminecraft.boss.BossFight.in(p) + ", natural zombie cancelled " + z.isSpawnCancelled());
            p.setHealth(20);
            hpBefore = p.getHealth();
            ricardo.force("exterm", p);
        });
        // it settles at k 58 (w 78); step well out of its 4.5 ring, then it lands at k 84 (w 104)
        if (w == 84) onServer(server, p -> {
            p.teleportTo(origin.x + 8, origin.y, origin.z);
            log("fixes: stepped out, marker at distance " + String.format("%.1f", ricardo.landing().distanceTo(p.position())));
        });
        if (w == 120) onServer(server, p -> log("fixes: after the crash, hp " + hpBefore + " -> " + p.getHealth() + " (dodged: no change)"));
        if (w == 170) onServer(server, p -> {
            ricardo.discard();
            log("fixes: Ricardo gone");
        });
    }

    private static void siblings(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 3, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 60, 4, false, false));
            Grudge.settle(p, false);
            Grudge.set(p, 0);
            origin = p.position();
            look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(0, 1.2, 7));
            sibs.clear();
            MiddleSpawns.group(p.serverLevel(), origin.add(0, 0, 7), 2, null);
            sibs.addAll(p.serverLevel().getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(20)));
            log("siblings: " + sibs.size() + " at grudge 0");
        });
        if (w == 30) {
            onServer(server, p -> log("siblings: grudge 0 targets " + sibs.stream().map(s -> s.getTarget() == null ? "none" : "player").toList()));
            grab(mc, shot + "_neutral");
        }
        if (w == 32) onServer(server, p -> Grudge.set(p, 2));
        if (w >= 60 && w <= 230 && w % 5 == 0 && !writingSeen) onServer(server, p -> {
            for (MiddleSibling s : sibs)
                if (s.state() == MiddleSibling.WRITING) {
                    writingSeen = grabWriting = true;
                    look(p, origin.add(0, p.getEyeHeight(), 0), s.position().add(0, 1.2, 0));
                    log("siblings: grudge 2, writing seen at w=" + w + ", distance " + String.format("%.1f", s.distanceTo(p)) + ", target " + s.getTarget());
                }
            if (w == 230 && !writingSeen) {
                log("siblings: grudge 2, writing NOT seen (forced for the still)");
                sibs.get(0).setState(MiddleSibling.WRITING);
                grabWriting = true;
            }
        });
        if (grabWriting && w > 60) {
            grabWriting = false;
            grab(mc, shot + "_writing");
        }
        if (w == 240) onServer(server, p -> Grudge.set(p, 3));
        if (w == 280) {
            onServer(server, p -> {
                log("siblings: grudge 3 targets " + sibs.stream().map(s -> s.getTarget() == p ? "player" : String.valueOf(s.getTarget())).toList()
                        + ", player hurt " + (p.getHealth() < p.getMaxHealth() || p.hurtTime > 0));
                look(p, p.getEyePosition(), sibs.get(0).position().add(0, 1.2, 0));
            });
            grab(mc, shot + "_attack");
        }
        if (w == 282) onServer(server, p -> {
            MiddleSibling s = sibs.get(0);
            s.guard(200);
            look(p, p.getEyePosition(), s.position().add(0, 1.3, 0));
        });
        if (w == 290) grab(mc, shot + "_guard");
        if (w == 292) onServer(server, p -> {
            MiddleSibling s = sibs.get(0);
            float sh = s.getHealth(), ph = p.getHealth();
            p.setDeltaMovement(Vec3.ZERO);
            s.hurt(p.damageSources().playerAttack(p), 6);
            log("siblings: hit through guard: his health " + sh + " -> " + s.getHealth() + " (half of 6), state " + s.state()
                    + ", player health " + ph + " -> " + p.getHealth() + ", knocked " + String.format("%.2f", p.getDeltaMovement().horizontalDistance()));
        });
        if (w == 300) onServer(server, p -> {
            MiddleSibling dead = sibs.get(1), other = sibs.get(0);
            Vec3 at = dead.position();
            int before = Grudge.level(p);
            dead.hurt(p.damageSources().playerAttack(p), 1000);
            var drops = p.serverLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(3));
            log("siblings: killed one: grudge " + before + " -> " + Grudge.level(p) + " (pending " + Grudge.pending(p) + "), other's Vengeance "
                    + other.vengeance() + ", drops " + drops.stream().map(e -> e.getItem().getCount() + "x" + e.getItem().getItem()).toList());
            drops.forEach(e -> e.discard());
        });
        if (w == 310) onServer(server, p -> {
            MiddleSibling s = sibs.get(0);
            s.setVengeance(MiddleSibling.MAX_VENGEANCE);
            s.setState(MiddleSibling.IDLE);
            s.setTarget(null);
            s.setNoAi(true);
            Vec3 face = s.position().add(Vec3.directionFromRotation(0, s.getYRot()).scale(2.6)).add(0, 1.5, 0);
            look(p, face, s.position().add(0, 1.2, 0));
        });
        if (w == 330) grab(mc, shot + "_vengeance");
        if (w == 340) onServer(server, p -> {
            sibs.forEach(s -> s.discard());
            sibs.clear();
            Grudge.set(p, 0);
            p.teleportTo(origin.x, origin.y, origin.z);
        });
    }

    private static void grudge(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            var level = p.serverLevel();
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 4, false, false));
            origin = p.position();
            BlockPos o = p.blockPosition();
            for (int dz = -3; dz <= 3; dz++) for (int dy = 0; dy < 3; dy++) level.setBlock(o.offset(4, dy, dz), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            p.setRespawnPosition(Level.OVERWORLD, o, 0, true, false);
            Grudge.settle(p, false);
            Grudge.set(p, 0);
            MiddleSpawns.reset(p);
            level.setDayTime(level.getDayTime() / 24000 * 24000 + 6000);
            look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(4, 1.2, 0));
        });
        if (w == 10) onServer(server, p -> {
            Grudge.offend(p, 1, "tour");
            Grudge.offend(p, 1, "tour");
            log("grudge: two offences -> " + Grudge.level(p) + " (pending " + Grudge.pending(p) + ")");
        });
        for (int k = 0; k < 3; k++) {
            int at = 20 + k * 50;
            if (w == at) onServer(server, p -> p.serverLevel().setDayTime(p.serverLevel().getDayTime() + 24000));
            if (w == at + 45) onServer(server, p -> log("grudge: a day later -> " + Grudge.level(p)));
        }
        if (w == 172) onServer(server, p -> {
            Grudge.offend(p, 2, "tour");
            tagAt = null;
            for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-7, -2, -7), p.blockPosition().offset(7, 3, 7)))
                if (p.level().getBlockState(b).is(MiddleBlocks.TAG.get())) tagAt = b.immutable();
            log("grudge: +2 -> " + Grudge.level(p) + ", pending " + Grudge.pending(p) + ", tag at " + tagAt);
            if (tagAt != null) look(p, Vec3.atCenterOf(tagAt).add(-2.2, 0.3, 0), Vec3.atCenterOf(tagAt));
        });
        if (w == 186) grab(mc, shot + "_tag_hud");
        if (w == 188) onServer(server, p -> {
            p.teleportTo(origin.x, origin.y, origin.z);
            p.serverLevel().setDayTime(p.serverLevel().getDayTime() / 24000 * 24000 + 13200);
        });
        if (w == 236) onServer(server, p -> {
            var rs = p.serverLevel().getEntitiesOfClass(Ricardo.class, p.getBoundingBox().inflate(60));
            log("grudge: nightfall -> Ricardo " + (rs.isEmpty() ? "NOT here" : "here, " + String.format("%.0f", rs.get(0).distanceTo(p)) + " blocks off, after "
                    + (p.getUUID().equals(rs.get(0).hunting) ? "the player" : rs.get(0).hunting)) + ", pending " + Grudge.pending(p));
            if (!rs.isEmpty()) look(p, p.getEyePosition(), rs.get(0).position().add(0, 1.6, 0));
        });
        if (w == 240) grab(mc, shot + "_ricardo_comes");
        if (w == 244) onServer(server, p -> {
            clearMiddle(p);
            MiddleSpawns.reset(p);
            Grudge.set(p, 0);
            p.serverLevel().setDayTime(p.serverLevel().getDayTime() / 24000 * 24000 + 24000 + 6000);
        });
        if (w == 250) onServer(server, p -> {
            Grudge.offend(p, 3, "tour");
            log("grudge: 3 in one day -> " + Grudge.level(p) + ", Ricardo " + (p.serverLevel().getEntitiesOfClass(Ricardo.class, p.getBoundingBox().inflate(60)).isEmpty() ? "NOT here" : "here at once"));
            clearMiddle(p);
            MiddleSpawns.reset(p);
            Grudge.settle(p, true);
            Grudge.offend(p, 5, "tour");
            log("grudge: settled, +5 -> " + Grudge.level(p) + ", Ricardo " + (p.serverLevel().getEntitiesOfClass(Ricardo.class, p.getBoundingBox().inflate(60)).isEmpty() ? "stays away" : "CAME"));
            Grudge.settle(p, false);
            Grudge.set(p, 0);
            ItemEntity c = new ItemEntity(p.level(), p.getX(), p.getY() + 0.3, p.getZ(), new ItemStack(ModItems.HAIR_COUPON.get()));
            p.level().addFreshEntity(c);
        });
        if (w == 275) onServer(server, p -> log("grudge: picked up a coupon -> " + Grudge.level(p) + " (has one " + p.getInventory().contains(new ItemStack(ModItems.HAIR_COUPON.get())) + ")"));
    }

    private static Ricardo ricardo;

    private static void arrives(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            clearMiddle(p);
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 4, false, false));
            Grudge.settle(p, false);
            Grudge.set(p, 0);
            MiddleSpawns.reset(p);
            p.serverLevel().setDayTime(p.serverLevel().getDayTime() / 24000 * 24000 + 9000);
            origin = p.position();
            look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(0, p.getEyeHeight() + 0.6, 10));
        });
        if (w == 10) onServer(server, p -> {
            boolean ok = MiddleSpawns.arrive(p);
            var rs = p.serverLevel().getEntitiesOfClass(Ricardo.class, p.getBoundingBox().inflate(80, 80, 80));
            ricardo = rs.isEmpty() ? null : rs.get(0);
            log("arrives: " + ok + ", entrance " + (ricardo == null ? "none" : ricardo.entrance() + ", " + String.format("%.0f blocks up, %.1f ahead",
                    ricardo.getY() - p.getY(), Math.hypot(ricardo.getX() - p.getX(), ricardo.getZ() - p.getZ()))));
        });
        // frames: the ring and his shout, the dive, the crash, the crater, the threat
        int t = w - 11;
        if (t >= 0 && t <= 110 && (t < 28 ? t % 6 == 0 : t % 3 == 0)) grab(mc, shot + String.format("_f%03d", t));
        if (w == 11 + Ricardo.IMPACT + 3) onServer(server, p -> {
            if (ricardo == null) return;
            long shards = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.BlockDisplay.class, ricardo.getBoundingBox().inflate(8)).size();
            log("arrives: impact: anim " + ricardo.anim() + ", on the ground " + String.format("%.2f", ricardo.getY() - origin.y) + ", shards " + shards
                    + ", player pushed to " + String.format("%.1f", Math.hypot(p.getX() - ricardo.getX(), p.getZ() - ricardo.getZ())) + " blocks, health " + p.getHealth());
        });
        if (w == 11 + Ricardo.RISE + 4) onServer(server, p -> {
            if (ricardo == null) return;
            log("arrives: threat: anim " + ricardo.anim() + ", Little Brothers " + p.serverLevel().getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(40)).size());
        });
        if (w == 11 + Ricardo.DONE + 6) onServer(server, p -> {
            if (ricardo == null) return;
            log("arrives: done: entrance " + ricardo.entrance() + ", noAi " + ricardo.isNoAi() + ", target " + (ricardo.getTarget() == p ? "player" : ricardo.getTarget())
                    + ", shards left " + p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.BlockDisplay.class, ricardo.getBoundingBox().inflate(8)).size());
        });
        if (w == 195) onServer(server, MiddleTour::clearMiddle);
    }

    /** ricardo_moves: each move at a punching bag (a still iron golem), filmed from the side. {name, start tick, length}. */
    static final Object[][] MOVES = {{"combo", 20, 30}, {"kick", 60, 32}, {"back", 100, 48}, {"promised", 160, 42}, {"tests", 212, 24}, {"payback", 245, 40},
            {"test", 295, 115}, {"assemble", 420, 32}, {"coupons", 460, 80}, {"exterm", 548, 108}};
    private static net.minecraft.world.entity.animal.IronGolem bag;

    private static void moves(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            clearMiddle(p);
            p.setGameMode(GameType.CREATIVE);
            p.serverLevel().setDayTime(p.serverLevel().getDayTime() / 24000 * 24000 + 6000);
            origin = p.position();
            bag = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(p.level());
            bag.setNoAi(true);
            bag.setPersistenceRequired();
            p.level().addFreshEntity(bag);
            ricardo = com.slop.projectminecraft.registry.ModEntities.RICARDO.get().create(p.level());
            ricardo.tourHold = true;
            p.level().addFreshEntity(ricardo);
            placeMoves(p);
        });
        if (w == 2) mc.options.hideGui = true;
        if (w == 4) onServer(server, p -> look(p, origin.add(5.2, 1.8, 9.9), origin.add(0, 1.25, 9.3)));
        for (Object[] m : MOVES) {
            String name = (String) m[0];
            int at = (Integer) m[1], len = (Integer) m[2];
            if (w == at - 2) onServer(server, MiddleTour::placeMoves);
            if (w == at) onServer(server, p -> {
                if (ricardo != null) ricardo.force(name, bag);
            });
            if (w >= at && w < at + len && (w - at) % 2 == 0) grab(mc, shot + "_" + name + String.format("_f%03d", w - at));
            if (w == at + len - 1) onServer(server, p -> {
                if (ricardo == null || bag == null) return;
                log("moves: " + name + ": the bag took " + String.format("%.1f", bag.getMaxHealth() - bag.getHealth()) + ", Ricardo " + ricardo.act()
                        + String.format(" at %.1f, %.1f", ricardo.getX() - origin.x, ricardo.getZ() - origin.z) + (name.equals("test") ? ", hits harder " + ricardo.empowered() : "")
                        + (name.equals("assemble") ? ", brothers " + p.serverLevel().getEntitiesOfClass(MiddleSibling.class, ricardo.getBoundingBox().inflate(40)).size() : "")
                        + ", health " + String.format("%.0f", ricardo.getHealth()));
            });
        }
        // payback: hit him in his guard; the test: break it
        if (w == 255) onServer(server, p -> {
            float hp = ricardo.getHealth();
            ricardo.hurt(p.damageSources().mobAttack(bag), 12);
            log("moves: payback: hit for 12 in his guard -> took " + String.format("%.1f", hp - ricardo.getHealth()) + " (a third, less armour)");
        });
        if (w == 300) mc.options.hideGui = false;
        if (w == 418) mc.options.hideGui = true;
        if (w == 455) onServer(server, p -> p.serverLevel().getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(60)).forEach(e -> e.discard()));
        if (w == 320) onServer(server, p -> {
            ricardo.invulnerableTime = 0;
            ricardo.hurt(p.damageSources().playerAttack(p), 15);
            log("moves: test: hit for 15 -> " + ricardo.act() + " (triple: past " + String.format("%.0f", ricardo.getMaxHealth() * 0.12f) + " breaks him)");
        });
        if (w == 679) mc.options.hideGui = false;
        if (w == 680) onServer(server, p -> {
            if (bag != null) bag.discard();
            clearMiddle(p);
        });
    }

    /** Ricardo and the bag back on their marks, the bag healed. */
    private static void placeMoves(ServerPlayer p) {
        if (bag == null || ricardo == null) return;
        bag.teleportTo(origin.x, origin.y, origin.z + 8);
        bag.setHealth(bag.getMaxHealth());
        bag.clearFire();
        bag.removeAllEffects();
        ricardo.teleportTo(origin.x, origin.y, origin.z + 10.6);
        ricardo.setHealth(ricardo.getMaxHealth());
        ricardo.setYRot(180);
        ricardo.yBodyRot = 180;
        ricardo.setYHeadRot(180);
        ricardo.setTarget(bag);
    }

    private static void yieldStop(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            clearMiddle(p);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 4, false, false));
            p.serverLevel().setDayTime(p.serverLevel().getDayTime() / 24000 * 24000 + 6000);
            Grudge.settle(p, false);
            Grudge.set(p, 3);
            MiddleSpawns.reset(p);
            origin = p.position();
            ricardo = com.slop.projectminecraft.registry.ModEntities.RICARDO.get().create(p.level());
            ricardo.moveTo(origin.x, origin.y, origin.z + 5, 180, 0);
            ricardo.hunting = p.getUUID();
            ricardo.tourHold = true;
            p.level().addFreshEntity(ricardo);
            ricardo.setHealth(40);
            look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(0, 1.6, 5));
        });
        if (w == 10) onServer(server, p -> {
            MiddleSpawns.group(p.serverLevel(), origin.add(3, 0, 5), 1, null);
            MiddleSibling s = p.serverLevel().getEntitiesOfClass(MiddleSibling.class, ricardo.getBoundingBox().inflate(10)).get(0);
            s.hurt(p.damageSources().playerAttack(p), 4);
            log("yield: hit a brother -> marks " + ricardo.marks(p));
        });
        if (w == 22) onServer(server, p -> {
            MiddleSibling s = p.serverLevel().getEntitiesOfClass(MiddleSibling.class, ricardo.getBoundingBox().inflate(10)).get(0);
            s.hurt(p.damageSources().playerAttack(p), 200);
            float hp = ricardo.getHealth();
            boolean tickled = ricardo.hurt(p.damageSources().playerAttack(p), 2);
            log("yield: killed it -> marks " + ricardo.marks(p) + ", his vengeance " + ricardo.vengeance() + ", the Middle hits you x"
                    + String.format("%.2f", com.slop.projectminecraft.middle.Ricardo.markBonus(p)) + "; a 2-damage hit lands " + tickled + " (Domineer), health "
                    + String.format("%.0f -> %.0f", hp, ricardo.getHealth()));
        });
        if (w == 30) onServer(server, p -> {
            ricardo.invulnerableTime = 0;
            ricardo.hurt(p.damageSources().playerAttack(p), 20);
            log("yield: hit for 20 at 40 health -> " + ricardo.act() + ", health " + String.format("%.0f", ricardo.getHealth()) + ", anim " + ricardo.anim());
        });

        if (w >= 36 && w <= 180 && w % 6 == 0) grab(mc, shot + String.format("_f%03d", w));
        if (w == 140) onServer(server, p -> {
            var inv = p.getInventory();
            log("yield: got Thread " + inv.countItem(ModItems.MIDDLE_THREAD.get()) + ", Book " + inv.countItem(ModItems.BOOK_OF_VENGEANCE.get())
                    + ", links " + inv.countItem(ModItems.GOLD_CHAIN_LINK.get()) + ", ink " + inv.countItem(ModItems.ENHANCEMENT_INK.get())
                    + ", bus card " + inv.countItem(ModItems.BUS_CARD.get()) + "; grudge " + Grudge.level(p) + ", settled " + Grudge.settled(p)
                    + ", marks " + ricardo.marks(p));
        });
        if (w == 205) onServer(server, p -> log("yield: gone: Ricardo " + (ricardo.isRemoved() ? "gone" : "still here " + ricardo.act())
                + ", brothers " + p.serverLevel().getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(60)).size()));
        if (w == 210) onServer(server, p -> {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.HAIR_COUPON.get(), 1));
            p.getMainHandItem().use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
            var rs = p.serverLevel().getEntitiesOfClass(Ricardo.class, p.getBoundingBox().inflate(80));
            log("yield: rematch by coupon -> Ricardo " + (rs.isEmpty() ? "didn't come" : "comes (entrance " + rs.get(0).entrance() + ")")
                    + ", coupons left " + p.getInventory().countItem(ModItems.HAIR_COUPON.get()) + ", still settled " + Grudge.settled(p));
        });
        if (w == 240) onServer(server, MiddleTour::clearMiddle);
    }

    private static net.minecraft.world.entity.monster.Zombie dummy;

    /** A bare-fisted punch at the dummy: the damage it did. */
    private static float punch(ServerPlayer p) {
        dummy.setHealth(dummy.getMaxHealth());
        dummy.invulnerableTime = 0;
        float before = dummy.getHealth();
        dummy.hurt(p.damageSources().playerAttack(p), 1f);       // a fist's 1, before the Middle's bonuses
        return before - dummy.getHealth();
    }

    private static void use(ServerPlayer p, boolean sneak) {
        p.setShiftKeyDown(sneak);
        p.getMainHandItem().use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
    }

    private static void gear(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            clearMiddle(p);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            Middle.setChains(p, 0);
            Middle.setTattoos(p, 0);
            origin = p.position();
            BlockPos o = p.blockPosition();
            p.setRespawnPosition(Level.OVERWORLD, o, 0, true, false);
            dummy = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.level());
            dummy.moveTo(p.getX() + 1.5, p.getY(), p.getZ(), 0, 0);
            dummy.setNoAi(true);
            dummy.setPersistenceRequired();
            p.level().addFreshEntity(dummy);
            log("gear: bare punch, no chain " + String.format("%.2f", punch(p)));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.GOLD_CHAIN_LINK.get(), 28));
            for (int i = 0; i < 5; i++) use(p, false);
            log("gear: wound -> stages " + Middle.chains(p) + " (fifth refused), links left " + p.getMainHandItem().getCount()
                    + ", armor " + p.getArmorValue());
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.GOLD_CHAIN_LINK.get(), 1));
            use(p, true);
            log("gear: unwound -> stages " + Middle.chains(p) + ", links " + p.getInventory().countItem(ModItems.GOLD_CHAIN_LINK.get()) + " (1 + 5 back)");
            p.getInventory().clearContent();
            log("gear: bare punch, 3 stages " + String.format("%.2f", punch(p)) + " (+1.5)");
            p.getInventory().setItem(9, new ItemStack(ModItems.ENHANCEMENT_INK.get(), 6));
        });
        if (w == 10) com.slop.projectminecraft.client.middle.MiddleScreens.tattoos();
        if (w == 30) grab(mc, shot + "_tattoos_none");
        if (w == 32) onServer(server, p -> {
            act(p, com.slop.projectminecraft.network.MiddleActionPayload.TATTOO, Middle.SHOULDER, "");
            int locked = Middle.tattoos(p);
            act(p, com.slop.projectminecraft.network.MiddleActionPayload.TATTOO, Middle.FOREARM, "");
            act(p, com.slop.projectminecraft.network.MiddleActionPayload.TATTOO, Middle.UPPER_ARM, "");
            act(p, com.slop.projectminecraft.network.MiddleActionPayload.TATTOO, Middle.NECK, "");
            log("gear: tattoos: shoulder first (locked) -> " + locked + ", then forearm, upper arm, neck -> " + Integer.toBinaryString(Middle.tattoos(p))
                    + ", ink left " + p.getInventory().countItem(ModItems.ENHANCEMENT_INK.get()) + " (6 - 1 - 2 - 1)");
            log("gear: bare punch, 3 stages + forearm " + String.format("%.2f", punch(p)) + " (+2.5)");
        });
        if (w == 50) grab(mc, shot + "_tattoos_inked");
        if (w == 52) {
            mc.setScreen(null);
            onServer(server, p -> {
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.BOOK_OF_VENGEANCE.get()));
                var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.level());
                z.moveTo(p.getX() - 2, p.getY(), p.getZ(), 0, 0);
                p.level().addFreshEntity(z);
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().mobAttack(z), 1);
                var wolf = net.minecraft.world.entity.EntityType.WOLF.create(p.level());
                wolf.moveTo(p.getX(), p.getY(), p.getZ() - 2, 0, 0);
                wolf.tame(p);
                p.level().addFreshEntity(wolf);
                var sk = net.minecraft.world.entity.EntityType.SKELETON.create(p.level());
                sk.moveTo(p.getX() + 3, p.getY(), p.getZ() + 3, 0, 0);
                p.level().addFreshEntity(sk);
                wolf.hurt(p.damageSources().mobAttack(sk), 1000);
                var cr = net.minecraft.world.entity.EntityType.CREEPER.create(p.level());
                cr.moveTo(p.getX() + 6, p.getY(), p.getZ() + 6, 0, 0);
                p.level().addFreshEntity(cr);
                p.level().explode(cr, cr.getX(), cr.getY(), cr.getZ(), 1.5f, Level.ExplosionInteraction.MOB);
                cr.discard();
                act(p, com.slop.projectminecraft.network.MiddleActionPayload.WRITE, 0, "Pillager");
                act(p, com.slop.projectminecraft.network.MiddleActionPayload.WRITE, 0, "Herobrine");
                act(p, com.slop.projectminecraft.network.MiddleActionPayload.ERASE, 4, "");
                var entries = com.slop.projectminecraft.middle.VengeanceBook.entries(p.getMainHandItem());
                log("gear: book: " + entries.stream().map(e -> e.name() + " x" + e.stacks()).toList());
                log("gear: book bonus on a zombie x" + String.format("%.2f", com.slop.projectminecraft.middle.VengeanceBook.bonus(p, dummy)) + " (1 stack, neck: 1.03)");
                z.discard();
                sk.discard();
                p.getInventory().add(new ItemStack(ModItems.GOLD_CHAIN_LINK.get()));
            });
        }
        if (w == 60) com.slop.projectminecraft.client.middle.MiddleScreens.book(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (w == 80) grab(mc, shot + "_book");
        if (w == 82) {
            mc.setScreen(null);
            onServer(server, p -> {
                Middle.setChains(p, 4);
                Middle.setTattoos(p, (1 << Middle.TATTOOS.length) - 1);
                p.getInventory().clearContent();
                look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(0, p.getEyeHeight(), 4));
            });
        }
        if (w == 90) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        if (w == 110) grab(mc, shot + "_player");
        if (w == 112) {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            onServer(server, p -> {
                if (dummy != null) dummy.discard();
                p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Wolf.class, p.getBoundingBox().inflate(20)).forEach(e -> e.discard());
                Middle.setChains(p, 0);
                Middle.setTattoos(p, 0);
                p.setGameMode(GameType.CREATIVE);
            });
        }
    }

    /** The Middle Big Brother Identity worn: each move filmed from behind on a still golem, the counters, EXTERMINATION, the HUD, the Mirror's page, a Thread run. */
    static final Object[][] ID_MOVES = {{"kicking", 20, 26}, {"back", 50, 38}, {"coupons", 96, 48}, {"guard", 150, 24}, {"mini", 180, 24}, {"exterm", 232, 80}};

    private static float hurtBag() {
        return bag == null ? 0 : bag.getMaxHealth() - bag.getHealth();
    }

    private static void idPlace(ServerPlayer p) {
        if (bag == null) return;
        p.teleportTo(p.serverLevel(), origin.x, origin.y, origin.z, 0, 0);
        bag.teleportTo(origin.x, origin.y, origin.z + 3.4);
        bag.setHealth(bag.getMaxHealth());
        bag.clearFire();
        bag.removeAllEffects();
        bag.setDeltaMovement(Vec3.ZERO);
        p.setHealth(p.getMaxHealth());
        p.setAbsorptionAmount(0);
        com.slop.projectminecraft.identity.MiddleKit.tourReady(p);
    }

    private static volatile Vec3 camPos = Vec3.ZERO, camLook = Vec3.ZERO;

    /** Where the tour's camera stands and looks (the cutscene camera: the player keeps playing, drawn from there). */
    private static void camAt(ServerPlayer p, Vec3 at, float yaw) {
        camPos = at.add(0, 1.8, 0);
        Vec3 f = Vec3.directionFromRotation(0, yaw);
        camLook = camPos.add(f.scale(6)).add(0, -0.45, 0);
    }

    private static void viewFrom(Minecraft mc, boolean stand) {
        mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        if (!stand) {
            com.slop.projectminecraft.client.CinematicCamera.stop();
            return;
        }
        com.slop.projectminecraft.client.CinematicCamera.play(new com.slop.projectminecraft.client.CinematicCamera.Director() {
            public int duration() {
                return 100000;
            }

            public void frame(float t, com.slop.projectminecraft.client.CinematicCamera.Shot shot) {
                shot.lookAt(camPos, camLook);
                shot.letterbox = 0;
            }
        });
    }

    private static void middleId(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            clearMiddle(p);
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.serverLevel().setDayTime(p.serverLevel().getDayTime() / 24000 * 24000 + 6000);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 20 * 60, 1, false, false));
            origin = p.position();
            Middle.setChains(p, 6);
            Middle.setTattoos(p, (1 << Middle.TATTOOS.length) - 1);
            p.getInventory().add(new ItemStack(ModItems.LCB_PDA.get()));
            p.getInventory().add(new ItemStack(ModItems.BOOK_OF_VENGEANCE.get()));
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.BREAD, 5));
            ItemStack card = new ItemStack(ModItems.MIDDLE_CARD.get());
            com.slop.projectminecraft.identity.Identity.syncCard(p, card, com.slop.projectminecraft.identity.Identity.MIDDLE);
            com.slop.projectminecraft.identity.Identity.markVision(p, com.slop.projectminecraft.identity.Identity.MIDDLE);
            log("id: card synced " + card.isEmpty() + ", synced bits " + com.slop.projectminecraft.identity.Identity.synced(p) + ", armor before " + p.getArmorValue()
                    + ", chains counted " + Middle.counted(p) + " (4 alone)");
            com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.MIDDLE);
            log("id: worn " + com.slop.projectminecraft.identity.Identity.active(p) + ", in hand " + p.getMainHandItem().getItem() + ", book kept " + p.getInventory().getItem(7).getItem()
                    + ", bread kept " + (p.getInventory().countItem(net.minecraft.world.item.Items.BREAD) == 5) + ", chains counted " + Middle.counted(p) + ", armor " + p.getArmorValue()
                    + " | " + com.slop.projectminecraft.identity.MiddleKit.debug(p) + " (tattoo 9: one a tattoo)");
            com.slop.projectminecraft.identity.MiddleKit.tourSetup(p, 3, 5, 0);
            bag = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(p.level());
            bag.setNoAi(true);
            bag.setPersistenceRequired();
            p.level().addFreshEntity(bag);
            idPlace(p);
            camAt(p, origin.add(4.6, -0.5, 2.2), 90);
        });
        if (w == 6) {
            viewFrom(mc, true);
            mc.options.hideGui = true;
        }
        for (Object[] m : ID_MOVES) {
            String name = (String) m[0];
            int at = (Integer) m[1], len = (Integer) m[2];
            if (w == at - 3) onServer(server, MiddleTour::idPlace);
            if (w >= at && w < at + len && (w - at) % 2 == 0) grab(mc, shot + "_" + name + String.format("_f%03d", w - at));
            if (w == at + len) onServer(server, p -> log("id: " + name + ": the golem took " + String.format("%.1f", hurtBag()) + ", you at "
                    + String.format("%.1f, %.1f", p.getX() - origin.x, p.getZ() - origin.z) + ", hp " + String.format("%.1f", p.getHealth())
                    + " +" + String.format("%.1f", p.getAbsorptionAmount()) + " | " + com.slop.projectminecraft.identity.MiddleKit.debug(p)));
        }
        // Kicking: three swings, each on the beat
        if (w == 20 || w == 25 || w == 30) onServer(server, p -> {
            com.slop.projectminecraft.identity.MiddleKit.swing(p);
            log("id: kicking swing -> skill " + com.slop.projectminecraft.identity.MiddleKit.skill(p));
        });
        if (w == 50) onServer(server, p -> com.slop.projectminecraft.identity.MiddleKit.use(p, false));
        if (w == 86) onServer(server, p -> log("id: back: golem weak " + bag.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)
                + ", you landed behind it " + (p.getZ() > bag.getZ())));
        if (w == 96) onServer(server, p -> com.slop.projectminecraft.identity.MiddleKit.use(p, true));
        // Payback: guard, then a hit: shield and counter-kick (Tattoo 5), then the small HAIR COUPONS (Tattoo 12)
        if (w == 150) onServer(server, p -> com.slop.projectminecraft.identity.MiddleKit.guard(p));
        if (w == 180) onServer(server, p -> {
            com.slop.projectminecraft.identity.MiddleKit.tourSetup(p, 3, 12, 0);
            com.slop.projectminecraft.identity.MiddleKit.guard(p);
        });
        if (w == 153 || w == 183) onServer(server, p -> {
            bag.teleportTo(origin.x, origin.y, origin.z + 2.0);
            p.setHealth(10);
            float hp = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(bag), 8);
            log("id: guard hit for 8 -> lost " + String.format("%.1f", hp - p.getHealth()) + ", shield " + String.format("%.1f", p.getAbsorptionAmount())
                    + ", now skill " + com.slop.projectminecraft.identity.MiddleKit.skill(p) + (w == 153 ? " (10: counter)" : " (11: small coupons)"));
        });
        if (w == 156 || w == 186) onServer(server, p -> log("id: shield up after the hit " + String.format("%.1f", p.getAbsorptionAmount())));
        // tier II: a hit from the golem marks it and kicks back on its own
        if (w == 212) onServer(server, p -> {
            idPlace(p);
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(bag), 4);
            log("id: hit with nothing going -> skill " + com.slop.projectminecraft.identity.MiddleKit.skill(p) + " (10: the free kick), mark bonus x"
                    + String.format("%.2f", com.slop.projectminecraft.identity.MiddleKit.markBonus(p, bag)) + ", book " + com.slop.projectminecraft.identity.MiddleKit.book(p));
        });
        if (w == 228) onServer(server, p -> {
            com.slop.projectminecraft.identity.MiddleKit.tourSetup(p, 3, 18, 22);
            idPlace(p);
            bag.teleportTo(origin.x + 2, origin.y, origin.z + 7);
        });
        if (w == 232) onServer(server, p -> {
            com.slop.projectminecraft.identity.MiddleKit.use(p, true);
            log("id: sneak + use at 18 Tattoo, tier III -> skill " + com.slop.projectminecraft.identity.MiddleKit.skill(p) + " (6), tattoo " + com.slop.projectminecraft.identity.MiddleKit.tattoo(p) + " (3)");
        });
        // the HUD, first person
        if (w == 320) onServer(server, p -> {
            idPlace(p);
            com.slop.projectminecraft.identity.MiddleKit.tourSetup(p, 3, 17, 12);
        });
        if (w == 322) {
            mc.options.hideGui = false;
            viewFrom(mc, false);
        }
        if (w == 326) onServer(server, p -> com.slop.projectminecraft.identity.MiddleKit.swing(p));
        if (w == 328) grab(mc, shot + "_hud_jab");
        if (w == 340) grab(mc, shot + "_hud");
        if (w == 342) {
            mc.options.hideGui = true;
            onServer(server, p -> camAt(p, origin.add(0, -0.25, 2.1), 180));
        }
        if (w == 345) viewFrom(mc, true);
        if (w == 352) grab(mc, shot + "_front_shades");
        if (w == 354) {
            viewFrom(mc, false);
            mc.options.hideGui = false;
        }
        // the Mirror: the second world's page
        if (w == 356) {
            onServer(server, p -> com.slop.projectminecraft.identity.Identity.openTerminal(p));
        }
        if (w == 372) mirrorClick(mc, "world1");
        if (w == 396) grab(mc, shot + "_mirror_summary");
        if (w == 398) mirrorClick(mc, "tab1");
        if (w == 412) grab(mc, shot + "_mirror_skill");
        if (w == 414) mirrorClick(mc, "skill3");
        if (w == 424) grab(mc, shot + "_mirror_exterm");
        if (w == 426) mirrorClick(mc, "tab2");
        if (w == 440) grab(mc, shot + "_mirror_uptie");
        // a Thread run of the Middle's
        if (w == 444) {
            mc.setScreen(null);
            onServer(server, p -> {
                idPlace(p);
                bag.discard();
                bag = null;
                com.slop.projectminecraft.identity.ThreadRuns.force(p, com.slop.projectminecraft.identity.Identity.MIDDLE);
            });
        }
        if (w == 480) onServer(server, p -> {
            var run = p.serverLevel().getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(20));
            int before = com.slop.projectminecraft.middle.Grudge.level(p);
            long hunting = run.stream().filter(e -> e.getTarget() == p).count();
            for (MiddleSibling s : run) {
                s.invulnerableTime = 0;
                s.hurt(p.damageSources().playerAttack(p), 1000);
            }
            log("id: thread run wave 1: " + run.size() + " Little Brothers, hunting you " + hunting + "; killed -> grudge " + before + " -> "
                    + com.slop.projectminecraft.middle.Grudge.level(p) + ", tattoo " + com.slop.projectminecraft.identity.MiddleKit.tattoo(p));
        });
        if (w == 484) onServer(server, p -> log("id: items dropped by the run's dead " + p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                p.getBoundingBox().inflate(20)).size()));
        if (w == 500) mc.options.hideGui = false;
        if (w == 505) onServer(server, p -> {
            p.teleportTo(p.getX() + 100, p.getY(), p.getZ());
            Middle.setChains(p, 0);
            Middle.setTattoos(p, 0);
        });
    }

    private static void mirrorClick(Minecraft mc, String what) {
        if (!(mc.screen instanceof com.slop.projectminecraft.client.identity.MirrorScreen ms)) {
            log("id: no terminal open for " + what);
            return;
        }
        float[] at = ms.tourPoint(what);
        ms.mouseClicked(at[0], at[1], 0);
    }

    private static void act(ServerPlayer p, int action, int arg, String text) {
        Middle.action(p, new com.slop.projectminecraft.network.MiddleActionPayload(action, arg, text));
    }

    private static void clearMiddle(ServerPlayer p) {
        p.serverLevel().getEntitiesOfClass(Ricardo.class, p.getBoundingBox().inflate(80)).forEach(e -> e.discard());
        p.serverLevel().getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(80)).forEach(e -> e.discard());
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

    private MiddleTour() {}
}
