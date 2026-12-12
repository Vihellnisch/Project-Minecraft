package com.slop.projectminecraft.boss;

import com.slop.projectminecraft.ProjectMinecraft;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Boss Fight: everyone on a boss's bar (Roland, Vergilius, the Erlking, Ricardo, a breaching abnormality, a Thread run...) has it
 * while the bar's up, and no monsters spawn on their own within 64 blocks of them, so the fight's never crowded out by zombies.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID)
public final class BossFight {
    private BossFight() {}

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final DeferredHolder<MobEffect, MobEffect> EFFECT = EFFECTS.register("boss_fight",
            () -> new MobEffect(MobEffectCategory.NEUTRAL, 0xC8324A) {});

    static final double CALM = 64;
    /** Every boss bar made (weakly held: a finished fight's bar just goes). */
    static final Set<ServerBossEvent> BARS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    /** Wraps a boss bar where it's made: whoever's on it is in a boss fight. */
    public static ServerBossEvent track(ServerBossEvent bar) {
        BARS.add(bar);
        return bar;
    }

    public static boolean in(Player p) {
        return p.hasEffect(EFFECT);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) return;
        for (ServerBossEvent bar : new ArrayList<>(BARS)) {
            if (!bar.isVisible()) continue;
            for (ServerPlayer p : bar.getPlayers())
                if (p.isAlive()) p.addEffect(new MobEffectInstance(EFFECT, 40, 0, true, false, true));
        }
    }

    /** No monster spawns on its own near anyone in a boss fight. */
    @SubscribeEvent
    public static void onSpawn(FinalizeSpawnEvent e) {
        MobSpawnType type = e.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.PATROL && type != MobSpawnType.REINFORCEMENT) return;
        if (e.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        ServerLevel level = e.getLevel().getLevel();
        if (level.getNearestPlayer(e.getX(), e.getY(), e.getZ(), CALM, p -> p instanceof Player q && in(q)) != null) e.setSpawnCancelled(true);
    }
}
