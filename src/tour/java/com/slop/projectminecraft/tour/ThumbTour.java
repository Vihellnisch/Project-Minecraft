package com.slop.projectminecraft.tour;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.thumb.ThumbRenderers;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.thumb.Respect;
import com.slop.projectminecraft.thumb.ThumbSoldato;
import com.slop.projectminecraft.thumb.ThumbSpawns;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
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
 * ./gradlew runTourClient -DtourThumb=true [-DtourOnly=thumb_looks]: the Thumb (1.5 part 2).
 * thumb_looks: Lei Heng on a sheet (his face close, the dadao broken open for the reload, walking), both Soldati at every
 * rank, then the player in the Capo IIII gear (standing, the blade open, walking).
 * soldati: the respect system. Two Soldati at 0 Infractions (port arms), a bow and his hat tip, a rank III badge and a
 * rank I Soldato's salute, 1 Infraction (they watch), an insult (the squad punishes: fighting stance), Propulsion Slice
 * (crouch, then the lunge), the reload, a kill (Regola Infranta, drops), then 3 Infractions with the badge (the rank rule).
 * brawl: the Middle and the Thumb come to blows in front of you; one of each killed by the other side (no drops, no
 * Infractions or grudge for it); then Lei Heng comes for you.
 * leiheng_moves: each of Lei Heng's moves at a bag (a still iron golem), filmed from the side every other tick
 * (_name_fNNN): sizing up, Double and Triple Slash, Blasting Shatterslash, Tanglecleaver (and the Overheat), the counter
 * (hit in it: the cut, then the reload), the reload, the whistle, the Flurry, the leap in, the slide back; then the round
 * counter on the HUD.
 * leiheng_end: the choice at a tenth of his health, three times over, a clean record each first: brought to his knee and
 * finished (_kneel, _choice, _finish: the loot, wins, no debt); brought down again and spared to his face, sneak + use
 * (_spared: less loot, the debt); then a second time spared by walking off (the badge now, the debt still just the one).
 * debt: what he owes. A zombie's killing blow with the debt owed (_save: he takes it, cuts the zombie away; the debt's
 * gone); a Wither with it owed again (_help: after 5 s he lands beside you, one Tanglecleaver at it, gone); then a Wither
 * with him there himself (his own fight: no help, the debt kept).
 * Screenshots tour_thumb_*. Logs "TOUR thumb ..."
 * Delete run-tour/saves/thumb_test first.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class ThumbTour {
    static final boolean ENABLED = Boolean.getBoolean("projectminecraft.tour") && Boolean.getBoolean("projectminecraft.tour.thumb");
    private static final String WORLD = "thumb_test";

    private record Stop(String name, int length) {}

    private static final List<Stop> STOPS = new ArrayList<>();

    static {
        STOPS.add(new Stop("thumb_looks", 300));
        STOPS.add(new Stop("soldati", 545));
        STOPS.add(new Stop("brawl", 260));
        STOPS.add(new Stop("gear", 245));
        STOPS.add(new Stop("leiheng_moves", 720));
        STOPS.add(new Stop("leiheng_end", 360));
        STOPS.add(new Stop("debt", 600));
        STOPS.add(new Stop("thumb_id", 680));
        STOPS.add(new Stop("thumb_cine", 500));
        STOPS.add(new Stop("thumb_flurry_solo", 390));
        STOPS.add(new Stop("id_kept", 130));
        STOPS.add(new Stop("id_full", 120));
        String only = System.getProperty("projectminecraft.tour.only", "");
        if (!only.isEmpty()) STOPS.removeIf(st -> Arrays.stream(only.split(",")).noneMatch(st.name::equals));
    }

    private static boolean opened;
    private static int ticks = -1, quitting = -1;

    static void log(String s) {
        ProjectMinecraft.LOGGER.info("TOUR thumb " + s);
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
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261213L, false, false),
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
        String shot = "tour_thumb_" + String.format("%02d", index) + "_" + s.name;
        if (s.name.equals("thumb_looks")) looks(mc, w, shot);
        if (s.name.equals("soldati")) soldati(mc, server, w, shot);
        if (s.name.equals("brawl")) brawl(mc, server, w, shot);
        if (s.name.equals("gear")) gear(mc, server, w, shot);
        if (s.name.equals("leiheng_moves")) leiMoves(mc, server, w, shot);
        if (s.name.equals("leiheng_end")) leiEnd(mc, server, w, shot);
        if (s.name.equals("debt")) debt(mc, server, w, shot);
        if (s.name.equals("thumb_id")) thumbId(mc, server, w, shot);
        if (s.name.equals("thumb_cine")) thumbCine(mc, server, w, shot, false);
        if (s.name.equals("thumb_flurry_solo")) thumbCine(mc, server, w, shot, true);
        if (s.name.equals("id_kept")) idKept(mc, server, w, shot);
        if (s.name.equals("id_full")) idFull(mc, server, w, shot);
    }

    private static void looks(Minecraft mc, int w, String shot) {
        if (w == 2) mc.setScreen(new MobSheet(l -> ModEntities.LEI_HENG.get().create(l)));
        if (w == 22) grab(mc, shot + "_leiheng");
        if (w == 24) mc.setScreen(new MobSheet(l -> ModEntities.LEI_HENG.get().create(l)).zoom(2.6f).focus(2.0f));
        if (w == 44) grab(mc, shot + "_leiheng_face");
        if (w == 46) {
            ThumbRenderers.tourOpen = 1f;
            mc.setScreen(new MobSheet(l -> ModEntities.LEI_HENG.get().create(l)));
        }
        if (w == 66) grab(mc, shot + "_leiheng_reload");
        if (w == 68) {
            ThumbRenderers.tourOpen = 0f;
            mc.setScreen(new MobSheet(l -> ModEntities.LEI_HENG.get().create(l), true));
        }
        if (w == 88) grab(mc, shot + "_leiheng_walk");
        // both Soldati, every rank (the badge's chevrons)
        for (int v = 0; v < ThumbSoldato.VARIANTS; v++)
            for (int r = 1; r <= ThumbSoldato.MAX_RANK; r++) {
                int kv = v, kr = r, at = 90 + (v * ThumbSoldato.MAX_RANK + r - 1) * 22;
                if (w == at) mc.setScreen(new MobSheet(l -> {
                    ThumbSoldato m = ModEntities.THUMB_SOLDATO.get().create(l);
                    m.setVariant(kv);
                    m.setRank(kr);
                    return m;
                }).zoom(kr > 1 ? 1.8f : 1f).focus(kr > 1 ? 1.3f : 1f));
                if (w == at + 20) grab(mc, shot + "_soldato_" + (char) ('a' + v) + "_rank" + r);
            }
        // the player in the Capo IIII gear
        if (w == 224) {
            ThumbRenderers.tourGear = true;
            mc.setScreen(new MobSheet(l -> mc.player));
        }
        if (w == 244) grab(mc, shot + "_player_gear");
        if (w == 246) {
            ThumbRenderers.tourOpen = 1f;
            mc.setScreen(new MobSheet(l -> mc.player).zoom(1.6f).focus(1.2f));
        }
        if (w == 266) grab(mc, shot + "_player_gear_reload");
        if (w == 268) {
            ThumbRenderers.tourOpen = 0f;
            mc.setScreen(new MobSheet(l -> mc.player, true));
        }
        if (w == 288) grab(mc, shot + "_player_gear_walk");
        if (w == 290) {
            ThumbRenderers.tourGear = false;
            mc.setScreen(null);
            log("looks done");
        }
    }

    private static Vec3 origin = Vec3.ZERO;
    private static final List<ThumbSoldato> sols = new ArrayList<>();
    private static boolean seen;
    private static String grabNext;

    private static void soldati(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 4, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 60, 4, false, false));
            p.getInventory().clearContent();
            Respect.set(p, 0);
            origin = p.position();
            look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(0, 1.2, 6));
            sols.clear();
            sols.addAll(ThumbSpawns.squad(p.serverLevel(), origin.add(0, 0, 6), 2, null, null));
            sols.get(0).setRank(1);
            sols.get(1).setRank(2);
            log("soldati: " + sols.size() + " at 0 infractions");
        });
        if (w == 30) {
            onServer(server, p -> log("soldati: 0 infractions targets " + sols.stream().map(s -> s.getTarget() == null ? "none" : "player").toList()));
            grab(mc, shot + "_polite");
        }
        // a bow: crouched, close, facing him
        if (w == 32) onServer(server, p -> {
            // (both held still for the stills: the other one stood aside)
            ThumbSoldato s = sols.get(0), o = sols.get(1);
            s.setNoAi(true);
            o.setNoAi(true);
            s.moveTo(origin.x, origin.y, origin.z + 5, 180, 0);
            s.setYHeadRot(180);
            s.yBodyRot = 180;
            o.moveTo(origin.x + 4, origin.y, origin.z + 7, 180, 0);
            s.tourReady();
            look(p, origin.add(0, p.getEyeHeight(), 1.5), s.position().add(0, 1.3, 0));
            seen = false;
        });
        if (w >= 34 && w < 70) mc.options.keyShift.setDown(true);
        if (w >= 36 && w <= 66 && w % 2 == 0 && !seen) onServer(server, p -> {
            ThumbSoldato s0 = sols.get(0);
            if (w % 10 == 6) log("soldati: bow check: crouching " + p.isCrouching() + ", distance " + String.format("%.1f", s0.distanceTo(p))
                    + ", facing " + String.format("%.2f", p.getLookAngle().dot(s0.position().subtract(p.position()).normalize())));
            if (s0.state() == ThumbSoldato.TIP) {
                seen = true;
                grabNext = "_bow_tip";
                log("soldati: bow -> hat tip at w=" + w);
            }
            if (w == 66 && !seen) {
                log("soldati: bow -> NO hat tip (forced for the still)");
                sols.get(0).hold(ThumbSoldato.TIP, 30);
                grabNext = "_bow_tip";
            }
        });
        if (w == 70) mc.options.keyShift.setDown(false);
        // outranking him: a rank III badge, and the rank I Soldato salutes
        if (w == 76) onServer(server, p -> {
            p.getInventory().add(Respect.badge(3));
            ThumbSoldato s = sols.get(0);
            s.hold(ThumbSoldato.IDLE, 0);
            s.tourReady();
            log("soldati: player rank " + Respect.rank(p) + " vs Soldato rank " + s.rank());
            seen = false;
        });
        if (w >= 80 && w <= 110 && w % 2 == 0 && !seen) onServer(server, p -> {
            if (sols.get(0).state() == ThumbSoldato.SALUTE) {
                seen = true;
                grabNext = "_salute";
                log("soldati: salute at w=" + w);
            }
            if (w == 110 && !seen) {
                log("soldati: NO salute (forced for the still)");
                sols.get(0).hold(ThumbSoldato.SALUTE, 30);
                grabNext = "_salute";
            }
        });
        // 1 Infraction: they watch
        if (w == 120) onServer(server, p -> {
            sols.forEach(e -> e.setNoAi(false));
            p.getInventory().clearContent();
            Respect.set(p, 1);
            look(p, origin.add(0, p.getEyeHeight(), 0), sols.get(0).position().add(0, 1.2, 0));
        });
        if (w == 170) {
            onServer(server, p -> log("soldati: 1 infraction targets " + sols.stream().map(s -> s.getTarget() == null ? "none" : "player").toList()
                    + ", distances " + sols.stream().map(s -> String.format("%.1f", s.distanceTo(p))).toList()));
            grab(mc, shot + "_watch");
        }
        // an insult: the squad punishes it
        if (w == 172) onServer(server, p -> {
            int before = Respect.infractions(p);
            sols.get(0).hurt(p.damageSources().playerAttack(p), 2);
            log("soldati: struck one: infractions " + before + " -> " + Respect.infractions(p) + ", targets "
                    + sols.stream().map(s -> s.getTarget() == p ? "player" : String.valueOf(s.getTarget())).toList());
        });
        if (w == 186) {
            onServer(server, p -> look(p, p.getEyePosition(), sols.get(0).position().add(0, 1.2, 0)));
            grabNext = "_punish";
        }
        // Propulsion Slice: back off, and he lunges
        if (w == 200) onServer(server, p -> {
            ThumbSoldato s = sols.get(0);
            sols.get(1).setNoAi(true);
            s.tourReady();
            Vec3 away = s.position().add(Vec3.directionFromRotation(0, s.getYRot()).scale(7.5));
            look(p, away.add(0, p.getEyeHeight(), 0), s.position().add(0, 1.0, 0));
            seen = false;
        });
        if (w >= 202 && w <= 270 && !seen) onServer(server, p -> {
            int st = sols.get(0).state();
            if (st == ThumbSoldato.LUNGE && grabNext == null) {
                grabNext = "_lunge";
                log("soldati: Propulsion Slice wind-up at w=" + w);
            } else if (st == ThumbSoldato.DASH) {
                seen = true;
                grabNext = "_dash";
                log("soldati: Propulsion Slice dash at w=" + w);
            }
        });
        if (w == 280) onServer(server, p -> log("soldati: after the lunge: player tremor " + com.slop.projectminecraft.abno.toad.ToadEffects.tremor(p)
                + ", burn " + com.slop.projectminecraft.thumb.ThumbEffects.burn(p) + ", health " + p.getHealth()));
        if (w == 281) onServer(server, p -> p.removeAllEffects());
        if (w == 282) onServer(server, p -> {
            ThumbSoldato s = sols.get(0);
            s.setNoAi(true);
            s.hold(ThumbSoldato.RELOAD, 60);
            look(p, s.position().add(Vec3.directionFromRotation(0, s.getYRot()).scale(3.0)).add(0, 1.5, 0), s.position().add(0, 1.2, 0));
        });
        if (w == 290) grab(mc, shot + "_reload");
        // a kill: Regola Infranta, drops
        if (w == 300) onServer(server, p -> {
            ThumbSoldato dead = sols.get(1), other = sols.get(0);
            Vec3 at = dead.position();
            int before = Respect.infractions(p);
            dead.setNoAi(false);
            dead.hurt(p.damageSources().playerAttack(p), 1000);
            var drops = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(3));
            log("soldati: killed one: infractions " + before + " -> " + Respect.infractions(p) + ", other's Regola " + other.regola() + ", drops "
                    + drops.stream().map(e -> e.getItem().getCount() + "x" + e.getItem().getItem()).toList());
            drops.forEach(e -> e.discard());
        });
        // 3 Infractions with a rank III badge: a rank I Soldato holds back, a rank III one comes on
        if (w == 320) onServer(server, p -> {
            sols.forEach(e -> e.discard());
            sols.clear();
            ThumbSpawns.reset(p);
            Respect.set(p, 3);
            p.getInventory().add(Respect.badge(3));
            p.teleportTo(origin.x, origin.y, origin.z);
            var low = ThumbSpawns.squad(p.serverLevel(), origin.add(-3, 0, 7), 1, null, null);
            var high = ThumbSpawns.squad(p.serverLevel(), origin.add(3, 0, 7), 1, null, null);
            low.get(0).setRank(1);
            high.get(0).setRank(3);
            sols.addAll(low);
            sols.addAll(high);
            look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(0, 1.2, 7));
        });
        if (w == 360) {
            onServer(server, p -> log("soldati: 3 infractions, rank III badge: rank I targets " + (sols.get(0).getTarget() == p) + ", rank III targets "
                    + (sols.get(1).getTarget() == p)));
            grab(mc, shot + "_rank_rule");
        }
        if (w == 370) onServer(server, p -> {
            sols.forEach(e -> e.discard());
            sols.clear();
            p.getInventory().clearContent();
            Respect.set(p, 0);
            p.teleportTo(origin.x, origin.y, origin.z);
        });
        // every pose, head on
        String[] poses = {"idle", "tip", "salute", "guard", "thrust", "lunge", "dash", "reload"};
        for (int i = 0; i < poses.length; i++) {
            int at = 380 + i * 20, k = i;
            if (w == at) mc.setScreen(new MobSheet(l -> {
                ThumbSoldato m = com.slop.projectminecraft.registry.ModEntities.THUMB_SOLDATO.get().create(l);
                m.setVariant(k % 2);
                int[] st = {ThumbSoldato.IDLE, ThumbSoldato.TIP, ThumbSoldato.SALUTE, ThumbSoldato.IDLE, ThumbSoldato.IDLE, ThumbSoldato.LUNGE, ThumbSoldato.DASH, ThumbSoldato.RELOAD};
                m.setState(st[k]);
                m.setAggressive(k == 3 || k == 4);
                return m;
            }).swing(k == 4 ? 0.5f : -1f));
            if (w == at + 18) grab(mc, shot + "_pose_" + poses[i]);
        }
        if (w == 542) mc.setScreen(null);
        if (grabNext != null && w > 30 && w % 2 == 1) {
            grab(mc, shot + grabNext);
            grabNext = null;
        }
    }

    private static void brawl(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 4, false, false));
            Respect.set(p, 0);
            com.slop.projectminecraft.middle.Grudge.set(p, 0);
            origin = p.position();
            look(p, origin.add(0, p.getEyeHeight() + 2, 0), origin.add(0, 1.0, 14));
            int n = ThumbSpawns.brawl(p);
            log("brawl: " + n + " came to blows");
        });
        if (w == 40) grab(mc, shot + "_start");
        if (w == 100) {
            onServer(server, p -> {
                var t = p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, p.getBoundingBox().inflate(40));
                var m = p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.middle.MiddleSibling.class, p.getBoundingBox().inflate(40));
                log("brawl: Soldati targets " + t.stream().map(e -> e.getTarget() == null ? "none" : e.getTarget() == p ? "player" : e.getTarget().getType().toShortString()).toList()
                        + ", Little Brothers targets " + m.stream().map(e -> e.getTarget() == null ? "none" : e.getTarget() == p ? "player" : e.getTarget().getType().toShortString()).toList());
                if (!t.isEmpty()) look(p, origin.add(0, p.getEyeHeight() + 1, 0), t.get(0).position().add(0, 1.0, 0));
            });
            grab(mc, shot + "_fight");
        }
        if (w == 160) onServer(server, p -> {
            var t = p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, p.getBoundingBox().inflate(40));
            var m = p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.middle.MiddleSibling.class, p.getBoundingBox().inflate(40));
            int inf = Respect.infractions(p), g = com.slop.projectminecraft.middle.Grudge.level(p);
            if (!t.isEmpty() && !m.isEmpty()) {
                ThumbSoldato s = t.get(0);
                var sib = m.get(0);
                Vec3 a = s.position(), b = sib.position();
                s.hurt(p.serverLevel().damageSources().mobAttack(sib), 1000);
                sib.hurt(p.serverLevel().damageSources().mobAttack(t.size() > 1 ? t.get(1) : s), 1000);
                var drops = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(a, b).inflate(4));
                log("brawl: a Soldato killed by a Little Brother and a Little Brother by a Soldato: drops " + drops.size()
                        + ", infractions " + inf + " -> " + Respect.infractions(p) + ", grudge " + g + " -> " + com.slop.projectminecraft.middle.Grudge.level(p));
            } else log("brawl: one side already gone by w=160 (" + t.size() + " Soldati, " + m.size() + " Little Brothers)");
        });
        if (w == 200) onServer(server, p -> {
            p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, p.getBoundingBox().inflate(60)).forEach(e -> e.discard());
            p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.middle.MiddleSibling.class, p.getBoundingBox().inflate(60)).forEach(e -> e.discard());
            ThumbSpawns.reset(p);
            boolean came = ThumbSpawns.arrive(p, true);
            var l = ThumbSpawns.near(p, 60);
            log("brawl: Lei Heng called: " + came + (l == null ? "" : ", " + String.format("%.0f", l.distanceTo(p)) + " blocks off, targeting "
                    + (l.getTarget() == p ? "player" : String.valueOf(l.getTarget())) + ", Soldati with him "
                    + p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, l.getBoundingBox().inflate(6)).size()));
            if (l != null) look(p, origin.add(0, p.getEyeHeight() + 1, 0), l.position().add(0, 1.5, 0));
        });
        if (w == 230) grab(mc, shot + "_leiheng_arrives");
        if (w == 250) onServer(server, p -> {
            p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.thumb.LeiHeng.class, p.getBoundingBox().inflate(80)).forEach(e -> e.discard());
            p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, p.getBoundingBox().inflate(80)).forEach(e -> e.discard());
            p.setGameMode(GameType.CREATIVE);
        });
    }

    private static net.minecraft.world.entity.monster.Zombie dummy;

    /** Phase 3: the Thumb suit on the player, the Soldato's Rifle held, stabbing and lunging, the suit's set bonus, the recipes. */
    private static void gear(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.removeAllEffects();
            p.getInventory().clearContent();
            Respect.set(p, 0);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.thumb.ThumbGear.FEDORA.get()));
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.thumb.ThumbGear.COAT.get()));
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.thumb.ThumbGear.TROUSERS.get()));
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.thumb.ThumbGear.SHOES.get()));
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.SOLDATO_RIFLE.get()));
            origin = p.position();
            look(p, origin.add(0, p.getEyeHeight(), 0), origin.add(0, p.getEyeHeight(), 8));
            log("gear: full suit " + com.slop.projectminecraft.thumb.ThumbGear.fullSuit(p) + ", rifle reach "
                    + String.format("%.1f", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE))
                    + ", damage " + p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
        });
        if (w == 6) mc.setScreen(new MobSheet(l -> mc.player));
        if (w == 26) grab(mc, shot + "_suit");
        if (w == 28) mc.setScreen(new MobSheet(l -> mc.player, true));
        if (w == 48) grab(mc, shot + "_suit_walk");
        if (w == 50) mc.setScreen(new MobSheet(l -> mc.player).zoom(1.8f).focus(1.3f));
        if (w == 70) grab(mc, shot + "_suit_close");
        if (w == 72) {
            mc.setScreen(null);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        }
        if (w == 80) grab(mc, shot + "_firstperson");
        if (w == 82) mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (w == 86) grab(mc, shot + "_firstperson_stab");                 // (the swing lags a tick or two)
        if (w == 88) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        if (w >= 92 && w <= 102) mc.player.yBodyRot = mc.player.yBodyRotO = mc.player.getYRot() + 55;   // (the body turned: a three-quarter view)
        if (w == 96) {
            grab(mc, shot + "_hold");
            log("gear: hold: arm pitch " + com.slop.projectminecraft.client.thumb.ThumbGearClient.armPitch + ", main arm " + mc.player.getMainArm()
                    + ", pose " + net.neoforged.neoforge.client.extensions.common.IClientItemExtensions.of(mc.player.getMainHandItem()).getArmPose(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, mc.player.getMainHandItem()));
        }
        if (w == 98) mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (w == 101) grab(mc, shot + "_stab");
        // Propulsion Slice into a zombie, seen from behind
        if (w == 104) {
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            onServer(server, p -> {
                dummy = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.serverLevel());
                dummy.moveTo(origin.x, origin.y, origin.z + 6, 180, 0);
                dummy.setNoAi(true);
                dummy.setPersistenceRequired();
                p.serverLevel().addFreshEntity(dummy);
                look(p, origin.add(0, p.getEyeHeight(), 0), dummy.position().add(0, 1.2, 0));
            });
        }
        if (w == 114) mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
        if (w == 117) grab(mc, shot + "_lunge");
        if (w == 130) onServer(server, p -> log("gear: Propulsion Slice: zombie health " + String.format("%.1f", dummy.getHealth()) + "/" + dummy.getMaxHealth()
                + ", burn " + com.slop.projectminecraft.thumb.ThumbEffects.burn(dummy) + ", rifle on cooldown "
                + p.getCooldowns().isOnCooldown(com.slop.projectminecraft.registry.ModItems.SOLDATO_RIFLE.get())
                + ", moved " + String.format("%.1f", p.position().distanceTo(origin)) + " blocks"));
        if (w == 132) onServer(server, p -> {
            int before = com.slop.projectminecraft.abno.toad.ToadEffects.tremor(dummy);
            float h = dummy.getHealth();
            dummy.invulnerableTime = 0;                                   // (the swing fully charged: it's been a second)
            p.attack(dummy);
            log("gear: Concussive Stab: tremor " + before + " -> " + com.slop.projectminecraft.abno.toad.ToadEffects.tremor(dummy) + ", damage "
                    + String.format("%.1f", h - dummy.getHealth()));
        });
        // the set bonus: the same burn with and without the suit
        if (w == 140) onServer(server, p -> {
            var src = com.slop.projectminecraft.registry.ModDamageTypes.source(p.serverLevel(), com.slop.projectminecraft.registry.ModDamageTypes.BURN, null, null);
            p.setHealth(20);
            p.invulnerableTime = 0;
            p.hurt(src, 6);
            float with = 20 - p.getHealth();
            var coat = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).copy();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY);
            p.setHealth(20);
            p.invulnerableTime = 0;
            p.hurt(src, 6);
            float without = 20 - p.getHealth();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, coat);
            p.setHealth(20);
            log("gear: burn 6: full suit took " + String.format("%.1f", with) + ", without the coat " + String.format("%.1f", without));
            for (String r : new String[]{"thumb_fedora", "thumb_coat", "thumb_trousers", "thumb_shoes"})
                log("gear: recipe " + r + " " + server.getRecipeManager().byKey(com.slop.projectminecraft.ProjectMinecraft.id(r)).isPresent());
        });
        if (w == 150) {
            onServer(server, p -> {
                if (dummy != null) dummy.discard();
            });
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        }
        // three seconds after the last blow: back to port arms
        if (w >= 221 && w <= 227) mc.player.yBodyRot = mc.player.yBodyRotO = mc.player.getYRot() + 55;
        if (w == 225) {
            grab(mc, shot + "_port");
            log("gear: at rest: port arms " + com.slop.projectminecraft.client.thumb.ThumbGearClient.port);
        }
        if (w == 229) {
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            log("gear done");
        }
    }

    /** leiheng_moves: {name, start tick, length (with what follows it: the overheat, the counter's cut and reload)}. */
    static final Object[][] LEI_MOVES = {{"size", 20, 58}, {"double", 86, 36}, {"triple", 130, 42}, {"shatter", 180, 48}, {"tangle", 236, 90},
            {"counter", 334, 84}, {"reload", 426, 32}, {"support", 466, 26}, {"flurry", 500, 130}, {"leap", 640, 22}, {"back", 668, 16}};
    private static net.minecraft.world.entity.animal.IronGolem bag;
    private static com.slop.projectminecraft.thumb.LeiHeng lei;

    private static void leiMoves(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            p.setGameMode(GameType.CREATIVE);
            p.removeAllEffects();
            p.getInventory().clearContent();
            Respect.set(p, 0);
            origin = p.position();
            bag = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(p.level());
            bag.setNoAi(true);
            bag.setPersistenceRequired();
            p.level().addFreshEntity(bag);
            lei = ModEntities.LEI_HENG.get().create(p.level());
            lei.tourHold = true;
            p.level().addFreshEntity(lei);
            placeLei("size");
        });
        if (w == 2) mc.options.hideGui = true;
        if (w == 4) onServer(server, p -> look(p, origin.add(6.8, 1.5, 10.8), origin.add(0, 1.5, 10.8)));
        for (Object[] m : LEI_MOVES) {
            String name = (String) m[0];
            int at = (Integer) m[1], len = (Integer) m[2];
            if (w == at - 2) onServer(server, p -> placeLei(name));
            if (w == at) onServer(server, p -> {
                if (lei != null) lei.force(name, bag);
            });
            if (w >= at && w < at + len && (w - at) % 2 == 0) grab(mc, shot + "_" + name + String.format("_f%03d", w - at));
            if (w == at + len - 1) onServer(server, p -> {
                if (lei == null || bag == null) return;
                log("leiheng_moves: " + name + ": the bag took " + String.format("%.1f", bag.getMaxHealth() - bag.getHealth()) + ", Lei Heng " + lei.act()
                        + String.format(" at %.1f, %.1f", lei.getX() - origin.x, lei.getZ() - origin.z) + ", rounds " + lei.rounds() + ", savage " + lei.savage()
                        + ", bag burn " + com.slop.projectminecraft.thumb.ThumbEffects.burn(bag) + ", tremor " + com.slop.projectminecraft.abno.toad.ToadEffects.tremor(bag));
            });
        }
        // the counter: hit in his stance, he cuts back and reloads
        if (w == 334 + 12) onServer(server, p -> {
            float hp = lei.getHealth();
            lei.invulnerableTime = 0;
            lei.hurt(p.damageSources().mobAttack(bag), 10);
            log("leiheng_moves: counter: hit for 10 in his stance -> took " + String.format("%.1f", hp - lei.getHealth()) + ", now " + lei.act());
        });
        if (w == 466 + 25) onServer(server, p -> {
            int n = p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, lei.getBoundingBox().inflate(12)).size();
            log("leiheng_moves: support: soldati standing by " + n);
            p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, lei.getBoundingBox().inflate(30)).forEach(e -> e.discard());
        });
        // the round counter, as you'd see it fighting him
        if (w == 692) {
            log("leiheng_moves: hud data from the fight " + Integer.toBinaryString(com.slop.projectminecraft.client.thumb.ThumbHud.data));
            com.slop.projectminecraft.client.thumb.ThumbHud.data = 7 | 5 << 5 | 1 << 10 | 1 << 11;
            mc.options.hideGui = false;
        }
        if (w == 696) grab(mc, shot + "_hud");
        if (w == 700) onServer(server, p -> {
            com.slop.projectminecraft.client.thumb.ThumbHud.data = 0;
            if (bag != null) bag.discard();
            if (lei != null) lei.discard();
            log("leiheng_moves done");
        });
    }

    private static com.slop.projectminecraft.thumb.LeiHeng ender;

    /** leiheng_end: finish him; spare him to his face; spare him by walking off (each one logged: his state, the loot, the record). */
    private static void leiEnd(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0 || w == 130 || w == 260) onServer(server, p -> {
            p.setGameMode(GameType.CREATIVE);
            p.removeAllEffects();
            p.getInventory().clearContent();
            if (w == 0) {
                origin = p.position();
                p.setData(Respect.DATA, new net.minecraft.nbt.CompoundTag());
            }
            if (w == 130) p.setData(Respect.DATA, new net.minecraft.nbt.CompoundTag());
            p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(40)).forEach(e -> e.discard());
            if (ender != null) ender.discard();
            ender = ModEntities.LEI_HENG.get().create(p.level());
            ender.tourHold = true;
            ender.teleportTo(origin.x, origin.y, origin.z + 5);
            ender.setYRot(180);
            ender.yBodyRot = ender.yHeadRot = 180;
            p.level().addFreshEntity(ender);
            if (w == 130) look(p, origin.add(5.2, 1.1, 5.2), origin.add(0, 0.7, 5));        // (the second time, side on)
            else look(p, origin.add(4.6, 1.5, 2.2), origin.add(0, 1.1, 5));
        });
        if (w == 40) onServer(server, p -> look(p, origin.add(4.2, 1.0, 5.4), origin.add(0, 0.6, 5)));
        if (w == 44) grab(mc, shot + "_kneel_side");
        if (w == 48) onServer(server, p -> look(p, origin.add(-3.2, 1.0, 7.4), origin.add(0, 0.6, 5)));
        if (w == 52) grab(mc, shot + "_kneel_back");
        if (w == 56) onServer(server, p -> look(p, origin.add(4.6, 1.5, 2.2), origin.add(0, 1.1, 5)));
        if (w >= 142 && w < 170 && w % 4 == 2) grab(mc, shot + String.format("_kneel2_f%03d", w - 142));
        if (w == 2) mc.options.hideGui = false;
        // down to a tenth: he kneels and lights up
        if (w == 10 || w == 140 || w == 270) onServer(server, p -> {
            ender.invulnerableTime = 0;
            ender.hurt(p.damageSources().playerAttack(p), ender.getMaxHealth());
            log("leiheng_end: brought down -> " + ender.act() + String.format(", hp %.1f / %.1f", ender.getHealth(), ender.getMaxHealth()));
        });
        if (w >= 12 && w < 60 && w % 4 == 0) grab(mc, shot + String.format("_kneel_f%03d", w - 12));
        if (w == 30) grab(mc, shot + "_choice");
        // 1: finished
        if (w == 60) onServer(server, p -> {
            ender.invulnerableTime = 0;
            ender.hurt(p.damageSources().playerAttack(p), 5);
            log("leiheng_end: finish: hit him -> alive " + ender.isAlive() + ", dead " + ender.isDeadOrDying());
        });
        if (w >= 60 && w < 96 && w % 3 == 0) grab(mc, shot + String.format("_finish_f%03d", w - 60));
        if (w == 118) onServer(server, p -> record(p, "finish"));
        // 2: spared to his face (sneak + use)
        if (w == 170) onServer(server, p -> {
            p.setShiftKeyDown(true);
            var r = ender.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            p.setShiftKeyDown(false);
            log("leiheng_end: spare: sneak + use -> " + r + ", " + ender.act() + ", invulnerable " + ender.isInvulnerable());
        });
        if (w >= 170 && w < 254 && w % 3 == 0) grab(mc, shot + String.format("_spared_f%03d", w - 170));
        if (w == 250) onServer(server, p -> record(p, "spare 1"));
        // 3: spared again, by walking off
        if (w == 300) onServer(server, p -> look(p, origin.add(0, 1.6, -15), origin.add(0, 1.1, 5)));
        if (w == 306) onServer(server, p -> log("leiheng_end: spare 2: walked off " + String.format("%.1f", p.distanceTo(ender)) + " -> " + ender.act()));
        if (w == 330) onServer(server, p -> {
            record(p, "spare 2");
            var left = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, ender.getBoundingBox().inflate(16));
            log("leiheng_end: spare 2: left at his feet " + left.stream().map(e -> e.getItem().getHoverName().getString() + " x" + e.getItem().getCount()).toList());
        });
        if (w == 350) onServer(server, p -> {
            if (ender != null) ender.discard();
            p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.thumb.LeiHeng.class, p.getBoundingBox().inflate(60)).forEach(e -> e.discard());
            p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(60)).forEach(e -> e.discard());
            log("leiheng_end done");
        });
    }

    /** What the player has after the end, and their record with the Thumb. */
    private static void record(ServerPlayer p, String what) {
        List<String> got = new ArrayList<>();
        for (var st : p.getInventory().items) if (!st.isEmpty()) got.add(st.getHoverName().getString() + " x" + st.getCount());
        var t = p.getData(Respect.DATA);
        log("leiheng_end: " + what + ": picked up " + got + "; wins " + t.getInt("wins") + ", spares " + t.getInt("spares") + ", beaten " + Respect.beaten(p)
                + ", debt " + Respect.debt(p) + ", infractions " + Respect.infractions(p) + "; he's " + (ender.isAlive() ? ender.act() : "dead"));
    }

    private static net.minecraft.world.entity.monster.Zombie zombie;
    private static net.minecraft.world.entity.boss.wither.WitherBoss wither;

    private static net.minecraft.world.entity.decoration.ArmorStand cam;

    /** debt: a totem and an Identity save you first (he doesn't come); the fatal save (a zombie), filmed from the side; the boss
     * help (a Wither); none in his own fight. */
    private static void debt(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.setHealth(p.getMaxHealth());
            p.setData(Respect.DATA, new net.minecraft.nbt.CompoundTag());
            Respect.setDebt(p, true);
            origin = p.position();
            zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.level());
            zombie.setNoAi(true);
            zombie.moveTo(origin.x, origin.y, origin.z + 2.5, 180, 0);
            zombie.setYHeadRot(180);
            zombie.yBodyRot = 180;
            p.level().addFreshEntity(zombie);
            look(p, origin.add(0, 1.62, 0), origin.add(0, 1.3, 2.5));
            // a camera off to the side, to see him come in from behind
            cam = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(p.level());
            cam.setInvisible(true);
            cam.setNoGravity(true);
            Vec3 eye = origin.add(9.5, 1.9, -1.2), at = origin.add(0, 1.0, -1.0), d = at.subtract(eye);
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            cam.moveTo(eye.x, eye.y - cam.getEyeHeight(), eye.z, yaw, pitch);
            cam.setYHeadRot(yaw);
            p.level().addFreshEntity(cam);
            mc.options.hideGui = false;
        });
        if (w == 6 && cam != null && mc.level != null && mc.level.getEntity(cam.getId()) != null) mc.setCameraEntity(mc.level.getEntity(cam.getId()));
        if (w == 64) onServer(server, p -> {
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.setHealth(p.getMaxHealth());
        });
        // a totem saves them first: he doesn't come, the debt's kept
        if (w == 70) onServer(server, p -> {
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
            p.setHealth(3);
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(zombie), 6);
            log("debt: totem first: hit for 6 at 3 hp -> alive " + p.isAlive() + ", totem used " + !p.getOffhandItem().is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)
                    + ", debt " + Respect.debt(p) + ", helpers " + helpers(p));
        });
        // so does an Identity (it's knocked out of them): he doesn't come, the debt's kept
        if (w == 30) onServer(server, p -> {
            p.removeAllEffects();
            p.getInventory().clearContent();
            var t = new net.minecraft.nbt.CompoundTag();
            t.putBoolean("pda", true);
            t.putInt("extracted", 1);
            t.putInt("synced", 1);
            t.putInt("tier0", 3);
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
            p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
            com.slop.projectminecraft.identity.Identity.transform(p, 0);
            int was = com.slop.projectminecraft.identity.Identity.active(p);
            p.setHealth(3);
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(zombie), 6);
            log("debt: identity first: wearing " + was + ", hit for 6 at 3 hp -> alive " + p.isAlive() + ", now wearing " + com.slop.projectminecraft.identity.Identity.active(p)
                    + ", debt " + Respect.debt(p) + ", helpers " + helpers(p));
        });
        // nothing else to save them: he does
        if (w == 82) onServer(server, p -> {
            p.removeAllEffects();
            p.getInventory().clearContent();
            p.setHealth(p.getMaxHealth());
            p.setDeltaMovement(Vec3.ZERO);
            look(p, origin.add(0, 1.62, 0), origin.add(0, 1.3, 2.5));
        });
        if (w == 88) onServer(server, p -> {
            zombie.setNoAi(false);
            p.setHealth(3);
            p.invulnerableTime = 0;
            boolean hit = p.hurt(p.damageSources().mobAttack(zombie), 6);
            log("debt: save: the zombie hits for 6 at 3 hp -> hit " + hit + ", alive " + p.isAlive() + ", hp " + p.getHealth() + ", debt " + Respect.debt(p)
                    + ", helpers " + helpers(p) + (helpers(p) > 0 ? String.format(", he's %.1f behind them", p.serverLevel().getEntitiesOfClass(
                    com.slop.projectminecraft.thumb.LeiHeng.class, p.getBoundingBox().inflate(20)).get(0).position().distanceTo(origin)) : ""));
        });
        if (w >= 88 && w < 126 && w % 2 == 0) grab(mc, shot + String.format("_save_f%03d", w - 88));
        if (w == 124) onServer(server, p -> log("debt: save: zombie hp " + String.format("%.1f", zombie.getHealth()) + ", burn "
                + com.slop.projectminecraft.thumb.ThumbEffects.burn(zombie) + ", knocked " + String.format("%.1f", zombie.position().distanceTo(origin.add(0, 0, 2.5)))
                + ", the player thrown back " + String.format("%.1f", p.position().distanceTo(origin)) + ", alive " + p.isAlive() + ", helpers " + helpers(p)));
        if (w == 127) onServer(server, p -> {
            zombie.discard();
            if (cam != null) cam.discard();
            p.setHealth(p.getMaxHealth());
        });
        if (w == 127) mc.setCameraEntity(mc.player);
        // 2: owed again, a Wither
        if (w == 130) onServer(server, p -> {
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
            Respect.setDebt(p, true);
            wither = net.minecraft.world.entity.EntityType.WITHER.create(p.level());
            wither.setNoAi(true);
            wither.moveTo(origin.x, origin.y, origin.z + 12, 180, 0);
            p.level().addFreshEntity(wither);
            look(p, origin.add(7.5, 2.2, 3.5), origin.add(0, 1.6, 8));
            log("debt: help: a Wither, " + String.format("%.0f", wither.getHealth()) + " hp; debt " + Respect.debt(p));
        });
        if (w >= 200 && w < 340 && w % 3 == 0) grab(mc, shot + String.format("_help_f%03d", w - 200));
        if (w == 230 || w == 260 || w == 290 || w == 335) onServer(server, p -> log("debt: help: at " + w + " the Wither " + String.format("%.1f", wither.getHealth())
                + ", debt " + Respect.debt(p) + ", helpers " + helpers(p)));
        // 3: owed again, but he's here himself: no help
        if (w == 350) onServer(server, p -> {
            wither.setHealth(wither.getMaxHealth());
            Respect.setDebt(p, true);
            var l = ModEntities.LEI_HENG.get().create(p.level());
            l.tourHold = true;
            l.moveTo(origin.x + 3, origin.y, origin.z + 4, 180, 0);
            p.level().addFreshEntity(l);
        });
        if (w == 500) onServer(server, p -> log("debt: his own fight: after 7.5 s by the Wither, debt " + Respect.debt(p) + ", helpers " + helpers(p)
                + ", the Wither " + String.format("%.1f", wither.getHealth())));
        if (w == 510) onServer(server, p -> {
            if (wither != null) wither.discard();
            p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.thumb.LeiHeng.class, p.getBoundingBox().inflate(60)).forEach(e -> e.discard());
            p.setGameMode(GameType.CREATIVE);
        });
        // (Ricardo's kneel, on the same knees now)
        if (w == 515) onServer(server, p -> {
            var r = ModEntities.RICARDO.get().create(p.level());
            r.tourHold = true;
            r.moveTo(origin.x, origin.y, origin.z + 5, 180, 0);
            r.setYHeadRot(180);
            r.yBodyRot = 180;
            p.level().addFreshEntity(r);
            look(p, origin.add(4.2, 1.0, 5.4), origin.add(0, 0.6, 5));
        });
        if (w == 520) onServer(server, p -> {
            var r = p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.middle.Ricardo.class, p.getBoundingBox().inflate(20)).get(0);
            r.invulnerableTime = 0;
            r.hurt(p.damageSources().generic(), r.getMaxHealth() * 2);      // (nobody's win: no vision over the shots)
            log("debt: ricardo brought down, anim " + r.anim());
        });
        if (w == 540) mc.options.hideGui = true;
        if (w == 545) grab(mc, shot + "_ricardo_side");
        if (w == 548) onServer(server, p -> look(p, origin.add(-3.2, 1.0, 7.4), origin.add(0, 0.6, 5)));
        if (w == 552) grab(mc, shot + "_ricardo_back");
        if (w == 555) onServer(server, p -> look(p, origin.add(1.5, 1.4, 1.2), origin.add(0, 0.8, 5)));
        if (w == 559) grab(mc, shot + "_ricardo_front");
        if (w == 590) onServer(server, p -> {
            p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.middle.Ricardo.class, p.getBoundingBox().inflate(30)).forEach(e -> e.discard());
            log("debt done");
        });
    }

    private static int helpers(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(com.slop.projectminecraft.thumb.LeiHeng.class, p.getBoundingBox().inflate(40),
                com.slop.projectminecraft.thumb.LeiHeng::helper).size();
    }

    // ------------------------------------------------------------------ the Capo IIII Identity

    private static Vec3 camPos = Vec3.ZERO, camLook = Vec3.ZERO;
    /** The moves filmed: {name, at, frames}. */
    private static final Object[][] ID_MOVES = {{"combo", 20, 48}, {"leap_triple", 80, 40}, {"tangle", 132, 36}, {"savage_reload", 182, 34},
            {"flurry", 232, 66}, {"guard", 312, 44}, {"guard_empty", 364, 44}};

    private static void thumbId(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 0) onServer(server, p -> {
            idStart(p);
            camAt(origin.add(5.2, -0.4, 2.0), 90);
        });
        if (w == 6) {
            viewFrom(mc, true);
            mc.options.hideGui = true;
        }
        for (Object[] m : ID_MOVES) {
            String name = (String) m[0];
            int at = (Integer) m[1], len = (Integer) m[2];
            if (w >= at && w < at + len && (w - at) % 2 == 0) grab(mc, shot + "_" + name + String.format("_f%03d", w - at));
            if (w == at + len) onServer(server, p -> log("id: " + name + ": the golem took " + String.format("%.1f", bag.getMaxHealth() - bag.getHealth())
                    + " (burn " + com.slop.projectminecraft.thumb.ThumbEffects.burn(bag) + "), you at " + String.format("%.1f, %.1f", p.getX() - origin.x, p.getZ() - origin.z)
                    + " | " + com.slop.projectminecraft.identity.ThumbKit.debug(p)));
        }
        // the swing, twice on the beat: Double Slash, then Triple Slash
        if (w == 17) onServer(server, p -> idPlace(p, 3.4));
        if (w == 20) onServer(server, p -> com.slop.projectminecraft.identity.ThumbKit.swing(p));
        if (w == 32) onServer(server, p -> {
            com.slop.projectminecraft.identity.ThumbKit.swing(p);
            log("id: second swing at Double's Blast -> skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (1, Triple queued)");
        });
        if (w == 44) onServer(server, p -> log("id: combo -> skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (2: Triple Slash)"));
        // right-click from 8 off: the leap in, then Triple Slash
        if (w == 77) onServer(server, p -> idPlace(p, 8));
        if (w == 80) onServer(server, p -> com.slop.projectminecraft.identity.ThumbKit.use(p, false));
        if (w == 92) onServer(server, p -> log("id: leap landed " + String.format("%.1f", bag.distanceTo(p)) + " from the golem -> skill "
                + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (2)"));
        // Tanglecleaver (tier III)
        if (w == 129) onServer(server, p -> idPlace(p, 4));
        if (w == 132) onServer(server, p -> com.slop.projectminecraft.identity.ThumbKit.use(p, true));
        // run dry, first reload of a fight: the Savage one, and the fedora goes up
        if (w == 179) onServer(server, p -> {
            idPlace(p, 3.4);
            com.slop.projectminecraft.identity.ThumbKit.tourSetup(p, 3, 0, 0, false);
        });
        if (w == 182) onServer(server, p -> {
            com.slop.projectminecraft.identity.ThumbKit.swing(p);
            log("id: swing on an empty cylinder -> skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (8: reload)");
        });
        if (w == 216) onServer(server, p -> log("id: after the Savage reload: Tiantui Star " + p.hasEffect(MobEffects.DAMAGE_BOOST) + " | "
                + com.slop.projectminecraft.identity.ThumbKit.debug(p) + " (rounds 12, savage 8, hatless)"));
        // the Flurry with them, the last Savage round, Overheat
        if (w == 229) onServer(server, p -> {
            idPlace(p, 4);
            p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 1, false, false));
        });
        if (w == 232) onServer(server, p -> {
            com.slop.projectminecraft.identity.ThumbKit.use(p, true);
            log("id: sneak + use with Savage rounds -> skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (5: Flurry)");
        });
        if (w == 300) onServer(server, p -> {
            log("id: after the Flurry: slowness " + p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) + " | " + com.slop.projectminecraft.identity.ThumbKit.debug(p) + " (savage 0, hot)");
            com.slop.projectminecraft.identity.ThumbKit.use(p, true);
            log("id: sneak + use overheated -> skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (0)");
        });
        // the guard: a hit for 8 lands at half and is cut back, then the reload; at 0 rounds it lands at under a third
        if (w == 309 || w == 361) onServer(server, p -> {
            idPlace(p, 2.4);
            p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            com.slop.projectminecraft.identity.ThumbKit.tourSetup(p, 3, w == 309 ? 9 : 0, 0, true);
        });
        if (w == 312 || w == 364) onServer(server, p -> com.slop.projectminecraft.identity.ThumbKit.guard(p));
        if (w == 316 || w == 368) onServer(server, p -> {
            p.setHealth(16);
            float hp = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(bag), 8);
            log("id: guard hit for 8 " + (w == 316 ? "(9 rounds)" : "(0 rounds)") + " -> lost " + String.format("%.1f", hp - p.getHealth()) + ", skill "
                    + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (7: the counter)");
        });
        if (w == 352 || w == 404) onServer(server, p -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 1, false, false)));
        // tier I: no Tanglecleaver
        if (w == 412) onServer(server, p -> {
            idPlace(p, 3.4);
            com.slop.projectminecraft.identity.ThumbKit.tourSetup(p, 1, 12, 0, true);
            com.slop.projectminecraft.identity.ThumbKit.use(p, true);
            log("id: sneak + use at tier I -> skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (0: locked)");
        });
        // the HUD and first person
        if (w == 420) onServer(server, p -> {
            idPlace(p, 3.4);
            com.slop.projectminecraft.identity.ThumbKit.tourSetup(p, 3, 7, 3, true);
        });
        if (w == 422) {
            mc.options.hideGui = false;
            viewFrom(mc, false);
        }
        if (w == 430) grab(mc, shot + "_hud");
        if (w == 432) onServer(server, p -> com.slop.projectminecraft.identity.ThumbKit.swing(p));
        if (w >= 433 && w <= 443 && (w - 433) % 2 == 0) grab(mc, shot + "_fp" + String.format("_f%03d", w - 433));
        if (w == 444) onServer(server, p -> idPlace(p, 6));
        if (w == 446) {
            mc.options.hideGui = true;
            camAt(origin.add(0.8, -0.5, 3.6), 168);
            viewFrom(mc, true);
        }
        if (w == 454) grab(mc, shot + "_front_hatless");
        if (w == 456) {
            viewFrom(mc, false);
            mc.options.hideGui = false;
        }
        // the Mirror: the third world's page
        if (w == 458) onServer(server, p -> com.slop.projectminecraft.identity.Identity.openTerminal(p));
        if (w == 474) mirrorClick(mc, "world");
        if (w == 480) mirrorClick(mc, "world");
        if (w == 500) grab(mc, shot + "_mirror_summary");
        if (w == 502) mirrorClick(mc, "tab1");
        if (w == 516) grab(mc, shot + "_mirror_skill");
        if (w == 518) mirrorClick(mc, "skill3");
        if (w == 528) grab(mc, shot + "_mirror_flurry");
        if (w == 530) mirrorClick(mc, "tab2");
        if (w == 544) grab(mc, shot + "_mirror_uptie");
        // a Thread run of the Thumb's: Soldati in waves
        if (w == 548) {
            mc.setScreen(null);
            onServer(server, p -> {
                idPlace(p, 3.4);
                bag.discard();
                bag = null;
                com.slop.projectminecraft.identity.ThreadRuns.force(p, com.slop.projectminecraft.identity.Identity.THUMB);
            });
        }
        if (w == 584) onServer(server, p -> {
            var run = p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, p.getBoundingBox().inflate(20));
            long hunting = run.stream().filter(e -> e.getTarget() == p).count();
            for (ThumbSoldato so : run) {
                so.invulnerableTime = 0;
                so.hurt(p.damageSources().playerAttack(p), 1000);
            }
            log("id: thread run wave 1: " + run.size() + " Soldati, hunting you " + hunting + "; killed -> infractions " + Respect.infractions(p) + " (0)");
        });
        if (w == 588) onServer(server, p -> log("id: items dropped by the run's dead " + p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                p.getBoundingBox().inflate(20)).size()));
        if (w == 590) grab(mc, shot + "_run");
        // the vision his blade shows when he's beaten
        if (w == 600) onServer(server, p -> {
            com.slop.projectminecraft.identity.ThreadRuns.clearStatics();
            p.serverLevel().getEntitiesOfClass(ThumbSoldato.class, p.getBoundingBox().inflate(40)).forEach(e -> e.discard());
            com.slop.projectminecraft.network.Network.sendTo(p, com.slop.projectminecraft.network.MirrorPayload.showVision(com.slop.projectminecraft.identity.Identity.THUMB));
        });
        if (w == 650) grab(mc, shot + "_vision");
    }

    /** Into the Capo IIII ID (tier III, full cylinder), a bag before you. */
    private static void idStart(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        p.removeAllEffects();
        p.getInventory().clearContent();
        p.setData(Respect.DATA, new net.minecraft.nbt.CompoundTag());
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 60, 1, false, false));
        // (stand on the ground: an earlier stop can leave you sunk into it, and every dash then hits the next block)
        int top = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
        p.teleportTo(p.serverLevel(), p.getX(), top, p.getZ(), 0, 0);
        origin = new Vec3(p.getX(), top, p.getZ());
        p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
        p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.THUMB_BADGE_2.get()));
        p.getInventory().add(new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.THUMB_BADGE_CAPO.get()));
        p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 5));
        var t = new net.minecraft.nbt.CompoundTag();
        t.putBoolean("pda", true);
        p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
        var card = new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.THUMB_CARD.get());
        com.slop.projectminecraft.identity.Identity.markVision(p, com.slop.projectminecraft.identity.Identity.THUMB);
        boolean synced = com.slop.projectminecraft.identity.Identity.syncCard(p, card, com.slop.projectminecraft.identity.Identity.THUMB);
        log("id: card synced " + synced + ", synced bits " + com.slop.projectminecraft.identity.Identity.synced(p) + ", rank before " + Respect.rank(p));
        com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.THUMB);
        log("id: worn " + com.slop.projectminecraft.identity.Identity.active(p) + ", in hand " + p.getMainHandItem().getItem() + ", slot 7 " + p.getInventory().getItem(7).getItem()
                + ", rank " + Respect.rank(p) + " (4), bread kept " + (p.getInventory().countItem(net.minecraft.world.item.Items.BREAD) == 5)
                + ", name " + com.slop.projectminecraft.identity.Identity.name(com.slop.projectminecraft.identity.Identity.THUMB, p).getString()
                + " | " + com.slop.projectminecraft.identity.ThumbKit.debug(p));
        com.slop.projectminecraft.identity.ThumbKit.tourSetup(p, 3, 12, 0, true);
        bag = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(p.level());
        bag.setNoAi(true);
        bag.setPersistenceRequired();
        p.level().addFreshEntity(bag);
        idPlace(p, 3.4);
    }

    private static net.minecraft.world.entity.animal.IronGolem bag2;
    private static float hp1, hp2;
    private static int hits1, hits2;

    /**
     * thumb_cine: the ID's reworked moves. Tanglecleaver's three coins from the side (_tangle_fNNN) and in first person
     * (_tangle_fp_fNNN); the Flurry's cutscene as you'd see it (_flurry_fNNN), a second bag in its path; the Flurry cut short
     * by changing back; and with no one in reach.
     */
    /** Every main slot (and offhand, chest), and how many kept-slot fillers are anywhere on them or near. */
    private static String slots(ServerPlayer p) {
        var inv = p.getInventory();
        StringBuilder b = new StringBuilder();
        int ghosts = 0;
        for (int i = 0; i < 36; i++) {
            var st = inv.items.get(i);
            if (st.is(com.slop.projectminecraft.registry.ModItems.KEPT_SLOT.get())) {
                ghosts++;
                b.append(i).append(":kept ");
            } else if (!st.isEmpty()) b.append(i).append(':').append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath()).append('x').append(st.getCount()).append(' ');
        }
        for (var st : inv.offhand) if (!st.isEmpty()) b.append("off:").append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath()).append(' ');
        for (var st : inv.armor) if (!st.isEmpty()) b.append("armor:").append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath()).append(' ');
        for (var st : java.util.List.of(inv.offhand.get(0), inv.armor.get(0), inv.armor.get(1), inv.armor.get(2), inv.armor.get(3), p.containerMenu.getCarried()))
            if (st.is(com.slop.projectminecraft.registry.ModItems.KEPT_SLOT.get())) b.append("STRAY ");
        int dropped = p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(8),
                e -> e.getItem().is(com.slop.projectminecraft.registry.ModItems.KEPT_SLOT.get())).size();
        return b + "| kept " + ghosts + ", on the ground " + dropped + ", carried " + p.containerMenu.getCarried();
    }

    /** Your things keep their slots while you're an ID: fill some, become the Capo, pick things up, try to put things in the kept
     *  slots, change back. Then the I menu, yourself in the middle. */
    private static void idKept(Minecraft mc, MinecraftServer server, int w, String shot) {
        if (w == 5) onServer(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            p.removeAllEffects();
            var inv = p.getInventory();
            inv.clearContent();
            var t = new net.minecraft.nbt.CompoundTag();
            t.putBoolean("pda", true);
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
            inv.items.set(20, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
            for (int id = 0; id < com.slop.projectminecraft.identity.Identity.COUNT; id++) {
                com.slop.projectminecraft.identity.Identity.markVision(p, id);
                var card = new net.minecraft.world.item.ItemStack(id == 0 ? com.slop.projectminecraft.registry.ModItems.WILD_HUNT_CARD.get()
                        : id == 1 ? com.slop.projectminecraft.registry.ModItems.MIDDLE_CARD.get() : com.slop.projectminecraft.registry.ModItems.THUMB_CARD.get());
                com.slop.projectminecraft.identity.Identity.syncCard(p, card, id);
            }
            inv.items.set(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
            inv.items.set(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 5));
            inv.items.set(5, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            inv.items.set(9, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TORCH, 32));
            inv.items.set(30, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.THUMB_BADGE_CAPO.get()));
            inv.offhand.set(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD));
            inv.armor.set(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
            inv.selected = 0;
            log("kept: before " + slots(p));
            com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.THUMB);
            log("kept: as the ID " + slots(p));
        });
        if (w == 15) onServer(server, p -> log("kept: weapon given " + slots(p)));
        // picking things up: one straight in, one off the ground
        if (w == 18) onServer(server, p -> {
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 10));
            var it = new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX(), p.getY() + 0.3, p.getZ(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 3));
            it.setNoPickUpDelay();
            p.level().addFreshEntity(it);
        });
        if (w == 24) onServer(server, p -> log("kept: picked up " + slots(p)));
        // trying to put things in a kept slot: a click with sticks on it, a number-key swap onto it, a shift-click and a Q on one
        if (w == 26) onServer(server, p -> {
            var m = p.inventoryMenu;
            m.setCarried(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK, 4));
            m.clicked(9, 0, net.minecraft.world.inventory.ClickType.PICKUP, p);
            log("kept: sticks clicked onto kept slot 9 -> " + slots(p));
            var c = m.getCarried().copy();
            m.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
            p.getInventory().add(c);
            m.clicked(20, 1, net.minecraft.world.inventory.ClickType.SWAP, p);      // (slot 20 kept, hotbar 1 the dirt)
            m.clicked(41, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, p); // (hotbar 5 kept)
            m.clicked(9, 0, net.minecraft.world.inventory.ClickType.THROW, p);
            log("kept: right after swap/shift/throw " + slots(p));
        });
        if (w == 28) onServer(server, p -> log("kept: a tick later " + slots(p)));
        if (w == 32) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (w == 40) grab(mc, shot + "_inventory");
        if (w == 42) mc.setScreen(null);
        if (w == 44) grab(mc, shot + "_hotbar");
        if (w == 50) onServer(server, p -> {
            var t = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
            t.remove("switched");
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
            com.slop.projectminecraft.identity.Identity.transform(p, -1);
            log("kept: yourself again " + slots(p));
        });
        if (w == 56) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (w == 64) grab(mc, shot + "_inventory_back");
        if (w == 66) mc.setScreen(null);
        if (w == 72) mc.setScreen(new com.slop.projectminecraft.client.identity.IdentitySelectScreen());
        if (w == 100) grab(mc, shot + "_menu");
        if (w == 104) mc.setScreen(null);
    }

    /** A full inventory into an ID and back: the Middle (bread in your hand in slot 8, the Book in the pack) and the Capo (the
     *  PDA in your hand). Nothing should drop, and everything should be back where it was. */
    private static void idFull(Minecraft mc, MinecraftServer server, int w, String shot) {
        int[] ids = {com.slop.projectminecraft.identity.Identity.MIDDLE, com.slop.projectminecraft.identity.Identity.THUMB};
        for (int c = 0; c < 2; c++) {
            int at = 5 + c * 50, id = ids[c], cc = c;
            if (w == at) onServer(server, p -> {
                p.setGameMode(GameType.SURVIVAL);
                var inv = p.getInventory();
                inv.clearContent();
                for (var e : p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(16))) e.discard();
                var t = new net.minecraft.nbt.CompoundTag();
                t.putBoolean("pda", true);
                p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                for (int i = 0; i < 36; i++) inv.items.set(i, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 1 + i));
                if (cc == 0) {
                    inv.items.set(20, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                    inv.items.set(8, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 7));
                    inv.items.set(7, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COOKED_BEEF, 3));
                    inv.items.set(30, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.BOOK_OF_VENGEANCE.get()));
                } else {
                    inv.items.set(8, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
                    inv.items.set(25, new net.minecraft.world.item.ItemStack(com.slop.projectminecraft.registry.ModItems.THUMB_BADGE_CAPO.get()));
                }
                inv.offhand.set(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD));
                inv.selected = 8;
                for (int k = 0; k < com.slop.projectminecraft.identity.Identity.COUNT; k++) {
                    com.slop.projectminecraft.identity.Identity.markVision(p, k);
                    var card = new net.minecraft.world.item.ItemStack(k == 0 ? com.slop.projectminecraft.registry.ModItems.WILD_HUNT_CARD.get()
                            : k == 1 ? com.slop.projectminecraft.registry.ModItems.MIDDLE_CARD.get() : com.slop.projectminecraft.registry.ModItems.THUMB_CARD.get());
                    com.slop.projectminecraft.identity.Identity.syncCard(p, card, k);
                }
                FULL_BEFORE = slots(p);
                log("full " + id + ": before " + FULL_BEFORE);
                com.slop.projectminecraft.identity.Identity.transform(p, id);
            });
            if (w == at + 15) onServer(server, p -> log("full " + id + ": as the ID, in hand " + p.getMainHandItem().getItem() + " | " + slots(p)));
            if (w == at + 18) {
                mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            }
            if (w == at + 26) grab(mc, shot + "_" + id + "_inventory");
            if (w == at + 28) mc.setScreen(null);
            if (w == at + 32) onServer(server, p -> {
                var t = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
                t.remove("switched");
                p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
                com.slop.projectminecraft.identity.Identity.transform(p, -1);
            });
            if (w == at + 36) onServer(server, p -> {
                String now = slots(p);
                log("full " + id + ": back " + now);
                log("full " + id + ": same as before " + now.equals(FULL_BEFORE));
            });
        }
    }

    static String FULL_BEFORE = "";

    private static void thumbCine(Minecraft mc, MinecraftServer server, int w, String shot, boolean solo) {
        int total = com.slop.projectminecraft.identity.ThumbFlurry.REAL_TOTAL;
        if (w == 0) onServer(server, p -> {
            idStart(p);
            camAt(origin.add(5.5, -0.6, 3.5), 90);
        });
        if (w == 6) {
            viewFrom(mc, true);
            mc.options.hideGui = true;
        }
        // Tanglecleaver from the side, three coins
        if (w == 17) onServer(server, p -> idPlace(p, 5));
        if (w == 20) onServer(server, p -> {
            com.slop.projectminecraft.identity.ThumbKit.use(p, true);
            log("cine: sneak + use -> skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (4: Tanglecleaver) | " + com.slop.projectminecraft.identity.ThumbKit.debug(p));
        });
        if (w >= 20 && w < 84 && (w - 20) % 2 == 0) grab(mc, shot + "_tangle" + String.format("_f%03d", w - 20));
        if (w == 42 || w == 53 || w == 67 || w == 84) onServer(server, p -> log("cine: tangle at " + (w - 20) + ": golem took " + String.format("%.1f", bag.getMaxHealth() - bag.getHealth())
                + " burn " + com.slop.projectminecraft.thumb.ThumbEffects.burn(bag) + " tremor " + com.slop.projectminecraft.abno.toad.ToadEffects.tremor(bag)
                + ", you at " + String.format("%.1f, %.1f, %.1f", p.getX() - origin.x, p.getY() - origin.y, p.getZ() - origin.z) + " | " + com.slop.projectminecraft.identity.ThumbKit.debug(p)));
        // ...and in first person
        if (w == 90) onServer(server, p -> idPlace(p, 5));
        if (w == 92) {
            viewFrom(mc, false);
            mc.options.hideGui = false;
        }
        if (w == 95) onServer(server, p -> com.slop.projectminecraft.identity.ThumbKit.use(p, true));
        if (w >= 95 && w < 157 && (w - 95) % 2 == 0) grab(mc, shot + "_tangle_fp" + String.format("_f%03d", w - 95));
        // the Flurry: a second bag in the path, past the first and off to the side
        if (w == 165) onServer(server, p -> {
            idPlace(p, 5);
            com.slop.projectminecraft.identity.ThumbKit.tourSetup(p, 3, 12, 8, true);
            if (bag2 == null || !bag2.isAlive()) {
                bag2 = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(p.level());
                bag2.setNoAi(true);
                bag2.setPersistenceRequired();
                p.level().addFreshEntity(bag2);
            }
            if (solo) bag2.teleportTo(origin.x + 40, origin.y, origin.z + 40);
            else bag2.teleportTo(origin.x + 1.0, origin.y, origin.z + 7.5);
            bag2.setHealth(bag2.getMaxHealth());
            bag2.removeAllEffects();
            hp1 = bag.getHealth();
            hp2 = bag2.getHealth();
            hits1 = hits2 = 0;
        });
        if (w == 170) onServer(server, p -> {
            com.slop.projectminecraft.identity.ThumbKit.use(p, true);
            log("cine: sneak + use with Savage rounds -> skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (5), " + total + " real ticks | "
                    + com.slop.projectminecraft.identity.ThumbKit.debug(p) + ", target held " + com.slop.projectminecraft.apocalypse.Stasis.held(bag));
        });
        if (w > 170 && w <= 175 + total) onServer(server, p -> {
            if (bag.getHealth() != hp1) {
                hits1++;
                log("cine: flurry t" + (w - 170) + " golem -" + String.format("%.1f", hp1 - bag.getHealth()) + (bag.isAlive() ? "" : " (dead)"));
            }
            if (bag2.getHealth() != hp2) {
                hits2++;
                log("cine: flurry t" + (w - 170) + " second golem -" + String.format("%.1f", hp2 - bag2.getHealth()));
            }
            hp1 = bag.getHealth();
            hp2 = bag2.getHealth();
        });
        if (w >= 170 && w < 172 + total && (w - 170) % 2 == 0) grab(mc, shot + "_flurry" + String.format("_f%03d", w - 170));
        if (w == 180 + total) onServer(server, p -> log("cine: flurry done: golem hits " + hits1 + " took " + String.format("%.1f", bag.getMaxHealth() - bag.getHealth())
                + ", second golem hits " + hits2 + " took " + String.format("%.1f", bag2.getMaxHealth() - bag2.getHealth())
                + " | you at " + String.format("%.1f, %.1f, %.1f", p.getX() - origin.x, p.getY() - origin.y, p.getZ() - origin.z) + " on ground " + p.onGround()
                + " health " + p.getHealth() + "/" + p.getMaxHealth() + " | target held " + com.slop.projectminecraft.apocalypse.Stasis.held(bag) + " | "
                + com.slop.projectminecraft.identity.ThumbKit.debug(p)));
        if (w == 181 + total) log("cine: client camera still on " + com.slop.projectminecraft.client.CinematicCamera.active() + " (false)");
        // cut short: changed back halfway
        int ab = 190 + total;
        if (w == ab) onServer(server, p -> {
            bag2.teleportTo(origin.x + 30, origin.y, origin.z);
            idPlace(p, 5);
            com.slop.projectminecraft.identity.ThumbKit.tourSetup(p, 3, 12, 8, true);
        });
        if (w == ab + 3) onServer(server, p -> com.slop.projectminecraft.identity.ThumbKit.use(p, true));
        if (w == ab + 60) onServer(server, p -> {
            var t = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
            t.remove("switched");
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
            com.slop.projectminecraft.identity.Identity.transform(p, -1);
        });
        if (w == ab + 64) {
            log("cine: changed back mid-Flurry: client camera on " + com.slop.projectminecraft.client.CinematicCamera.active() + " (false)");
            onServer(server, p -> log("cine: changed back mid-Flurry: skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (0), target held "
                    + com.slop.projectminecraft.apocalypse.Stasis.held(bag) + " (false), worn " + com.slop.projectminecraft.identity.Identity.active(p)
                    + ", you at " + String.format("%.1f, %.1f, %.1f", p.getX() - origin.x, p.getY() - origin.y, p.getZ() - origin.z)));
        }
        // no one in reach: nothing spent
        if (w == ab + 70) onServer(server, p -> {
            var t = p.getData(com.slop.projectminecraft.identity.Identity.DATA).copy();
            t.remove("switched");
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
            com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.THUMB);
        });
        if (w == ab + 76) onServer(server, p -> {
            idPlace(p, 5);
            bag.teleportTo(origin.x, origin.y, origin.z + 30);
            com.slop.projectminecraft.identity.ThumbKit.tourSetup(p, 3, 12, 8, true);
            com.slop.projectminecraft.identity.ThumbKit.use(p, true);
            log("cine: Flurry with no one in reach -> skill " + com.slop.projectminecraft.identity.ThumbKit.skill(p) + " (0) | "
                    + com.slop.projectminecraft.identity.ThumbKit.debug(p) + " (savage 8)");
        });
    }

    private static void idPlace(ServerPlayer p, double dist) {
        if (bag == null) return;
        if (!bag.isAlive()) {
            // (the Flurry can take the whole 100: a fresh bag for the next stop)
            bag = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(p.level());
            bag.setNoAi(true);
            bag.setPersistenceRequired();
            p.level().addFreshEntity(bag);
        }
        p.teleportTo(p.serverLevel(), origin.x, origin.y, origin.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        bag.teleportTo(origin.x, origin.y, origin.z + dist);
        bag.setHealth(bag.getMaxHealth());
        bag.clearFire();
        bag.removeAllEffects();
        bag.setDeltaMovement(Vec3.ZERO);
        p.setHealth(p.getMaxHealth());
        p.setAbsorptionAmount(0);
        com.slop.projectminecraft.identity.ThumbKit.tourReady(p);
    }

    private static void camAt(Vec3 at, float yaw) {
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

    private static void mirrorClick(Minecraft mc, String what) {
        if (!(mc.screen instanceof com.slop.projectminecraft.client.identity.MirrorScreen ms)) {
            log("id: no terminal open for " + what);
            return;
        }
        float[] at = ms.tourPoint(what);
        ms.mouseClicked(at[0], at[1], 0);
    }

    /** Lei Heng and the bag on their marks (further back for the Shatterslash's dash), both healed. */
    private static void placeLei(String move) {
        if (bag == null || lei == null) return;
        bag.teleportTo(origin.x, origin.y, origin.z + 8);
        bag.setHealth(bag.getMaxHealth());
        bag.clearFire();
        bag.removeAllEffects();
        bag.setDeltaMovement(Vec3.ZERO);
        double z = move.equals("shatter") || move.equals("tangle") ? 14.5 : move.equals("flurry") || move.equals("triple") ? 12.5 : move.equals("leap") ? 16.5 : 11;
        lei.teleportTo(origin.x, origin.y, origin.z + z);
        lei.setYRot(180);
        lei.yBodyRot = lei.yHeadRot = 180;
        lei.setDeltaMovement(Vec3.ZERO);
        lei.setHealth(lei.getMaxHealth());
        lei.removeAllEffects();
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

    private ThumbTour() {}
}
