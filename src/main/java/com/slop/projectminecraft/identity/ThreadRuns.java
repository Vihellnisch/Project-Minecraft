package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.wildhunt.WildHunt;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Thread runs (Limbus's Luxcavation, at Faust's Mirror terminal): pay PE and the Mirror throws a little of the Wild Hunt's
 * world at you, right there: three short waves of its ghostly dead. Kill them all and stay alive for Thread. Walk away, or
 * fall, and it's over.
 */
public final class ThreadRuns {
    private ThreadRuns() {}

    static final List<List<EntityType<? extends Mob>>> WAVES = List.of(
            List.of(EntityType.ZOMBIE, EntityType.ZOMBIE, EntityType.ZOMBIE),
            List.of(EntityType.SKELETON, EntityType.SKELETON, EntityType.HUSK, EntityType.HUSK),
            List.of(EntityType.SPIDER, EntityType.SPIDER, EntityType.VINDICATOR));
    /** The World of the Middle's: Little Brothers, two, three, then four. */
    static List<List<EntityType<? extends Mob>>> waves(int id) {
        if (id == Identity.THUMB) {
            EntityType<? extends Mob> s = com.slop.projectminecraft.registry.ModEntities.THUMB_SOLDATO.get();
            return List.of(List.of(s, s), List.of(s, s, s), List.of(s, s, s, s));
        }
        if (id == Identity.RING) {
            EntityType<? extends Mob> s = com.slop.projectminecraft.ring.Ring.STUDENT.get();
            return List.of(List.of(s, s), List.of(s, s, s), List.of(s, s, s));
        }
        if (id == Identity.PINKY) {
            EntityType<? extends Mob> h = com.slop.projectminecraft.pinky.Pinky.MAO_HARE.get();
            return List.of(List.of(h, h), List.of(h, h, h), List.of(h, h, h));
        }
        if (id == Identity.INDEX) {
            EntityType<? extends Mob> s = com.slop.projectminecraft.index.Index.PROSELYTE.get();
            return List.of(List.of(s, s), List.of(s, s, s), List.of(s, s, s, s));
        }
        if (id != Identity.MIDDLE) return WAVES;
        EntityType<? extends Mob> s = com.slop.projectminecraft.registry.ModEntities.MIDDLE_SIBLING.get();
        return List.of(List.of(s, s), List.of(s, s, s), List.of(s, s, s, s));
    }
    static final String TAG = "projectminecraft_thread_run";

    static final class Run {
        final ServerLevel level;
        final Vec3 at;
        final List<Mob> mobs = new ArrayList<>();
        final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.translatable("message.projectminecraft.thread_run.bar"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6));
        int wave = -1, gap = 20;
        final int id;
        final List<List<EntityType<? extends Mob>>> waves;

        Run(ServerLevel level, Vec3 at, int id) {
            this.level = level;
            this.at = at;
            this.id = id;
            this.waves = waves(id);
        }
    }

    static final Map<UUID, Run> RUNS = new HashMap<>();

    public static void clearStatics() {
        RUNS.clear();
    }

    /** A run's dead left from an old session (a restart mid-run) go. */
    @SubscribeEvent
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.loadedFromDisk() && event.getEntity().getTags().contains(TAG)) event.setCanceled(true);
    }

    /** A run's own leave nothing behind (no loot, no XP), and a Little Brother of the Mirror's isn't a grudge. */
    @SubscribeEvent
    public static void onDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (event.getEntity().getTags().contains(TAG)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onXp(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) {
        if (event.getEntity().getTags().contains(TAG)) event.setCanceled(true);
    }

    public static boolean ofRun(net.minecraft.world.entity.Entity e) {
        return e.getTags().contains(TAG);
    }

    public static boolean running(ServerPlayer p) {
        return RUNS.containsKey(p.getUUID());
    }

    /** From the terminal: pay and begin. */
    public static void start(ServerPlayer p, int id) {
        if (id < 0 || id >= Identity.COUNT) return;
        if (running(p) || !p.isAlive() || p.isSpectator() || !BusCalls.atBus(p) || (Identity.extracted(p) & (1 << id)) == 0) return;
        if (p.serverLevel().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.thread_run.peaceful").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Enkephalin pe = Enkephalin.get(p.serverLevel());
        int cost = Config.THREAD_RUN_COST.get();
        if (!pe.spend(p.getServer(), cost)) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.thread_run.no_pe", cost).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        begin(p, id);
    }

    /** (Debug command: a run right here, no PE, no bus, no card needed.) */
    static void force(ServerPlayer p) {
        force(p, Identity.WILD_HUNT);
    }

    public static void force(ServerPlayer p, int id) {
        if (!running(p)) begin(p, id);
    }

    static void begin(ServerPlayer p, int id) {
        Run r = new Run(p.serverLevel(), p.position(), id);
        r.bar.addPlayer(p);
        RUNS.put(p.getUUID(), r);
        p.closeContainer();
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 3f, 0.9f);
        p.displayClientMessage(Component.translatable("message.projectminecraft.faust.say", Component.translatable("message.projectminecraft.faust.run").withStyle(ChatFormatting.GRAY)), false);
        Identity.sendTerminalClosed(p);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        for (Iterator<Map.Entry<UUID, Run>> it = RUNS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Run> e = it.next();
            Run r = e.getValue();
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive() || p.isSpectator() || p.level() != r.level || p.position().distanceTo(r.at) > 40
                    || r.level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {         // (Peaceful would clear the waves for free)
                end(r, p, false);
                it.remove();
                continue;
            }
            r.mobs.removeIf(m -> !m.isAlive() || m.level() != r.level);
            if (!r.mobs.isEmpty()) {
                for (Mob m : r.mobs) if (m.getTarget() == null) m.setTarget(p);
                r.bar.setProgress(r.mobs.size() / (float) r.waves.get(r.wave).size());
                continue;
            }
            if (r.wave == r.waves.size() - 1) {
                end(r, p, true);
                it.remove();
                continue;
            }
            if (--r.gap > 0) continue;
            r.wave++;
            r.gap = 50;
            spawn(r, p);
        }
    }

    static void spawn(Run r, ServerPlayer p) {
        r.bar.setName(Component.translatable("message.projectminecraft.thread_run.wave", r.wave + 1, r.waves.size()));
        r.bar.setProgress(1);
        for (EntityType<? extends Mob> type : r.waves.get(r.wave)) {
            Mob m = type.create(r.level);
            if (m == null) continue;
            double a = r.level.random.nextDouble() * Math.PI * 2, d = 8 + r.level.random.nextDouble() * 4;
            double x = r.at.x + Math.cos(a) * d, z = r.at.z + Math.sin(a) * d;
            int y = r.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
            m.moveTo(x, y, z, r.level.random.nextFloat() * 360, 0);
            m.finalizeSpawn(r.level, r.level.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null);
            // no jockeys: a rider or mount would be outside the run (loot, XP, never cleared)
            m.getPassengers().forEach(net.minecraft.world.entity.Entity::discard);
            if (m.getVehicle() != null) {
                net.minecraft.world.entity.Entity v = m.getVehicle();
                m.stopRiding();
                v.discard();
            }
            m.addTag(TAG);
            m.setPersistenceRequired();
            r.level.addFreshEntity(m);
            if (r.id == Identity.WILD_HUNT) WildHunt.makeGhost(m, -1);
            m.setTarget(p);
            r.mobs.add(m);
            if (r.id == Identity.WILD_HUNT) r.level.sendParticles(ParticleTypes.SOUL, x, y + 1, z, 18, 0.4, 0.8, 0.4, 0.04);
            else r.level.sendParticles(ParticleTypes.WITCH, x, y + 1, z, 24, 0.4, 0.8, 0.4, 0.04);
        }
        if (r.id == Identity.WILD_HUNT)
            r.level.playSound(null, r.at.x, r.at.y, r.at.z, com.slop.projectminecraft.registry.ModSounds.WH_WISP.get(), SoundSource.HOSTILE, 0.8f, 1.0f);
        else r.level.playSound(null, r.at.x, r.at.y, r.at.z, SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.4f, 0.6f);
    }

    static void end(Run r, ServerPlayer p, boolean won) {
        r.bar.removeAllPlayers();
        for (Mob m : r.mobs) {
            r.level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY() + 1, m.getZ(), 10, 0.3, 0.6, 0.3, 0.04);
            m.discard();
        }
        if (p == null) return;
        if (won) {
            ItemStack thread = new ItemStack(Identity.kind(r.id).thread().get(), Config.THREAD_RUN_REWARD.get());
            Component name = thread.getHoverName();
            if (!p.getInventory().add(thread)) p.drop(thread, false);
            r.level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 0.7f);
            p.displayClientMessage(Component.translatable("message.projectminecraft.thread_run.won", Config.THREAD_RUN_REWARD.get(), name).withStyle(ChatFormatting.AQUA), false);
        } else p.displayClientMessage(Component.translatable("message.projectminecraft.thread_run.lost").withStyle(ChatFormatting.GRAY), false);
    }
}
