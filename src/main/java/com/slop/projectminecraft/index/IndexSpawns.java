package com.slop.projectminecraft.index;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.BossFight;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * At night or round villages, as often as the Middle and the Thumb turn up: a Proxy walks by with their Proselytes ({@link Procession}),
 * or a Proselyte stands somewhere near whoever's never worn the blindfold, doing something senseless.
 */
final class IndexSpawns {
    private IndexSpawns() {}

    /** No other of the same kind for a player till then: 5 minutes after the last (as the Thumb's squads). */
    static final int BETWEEN = 6000;
    static final Map<UUID, Long> WALK_NEXT = new HashMap<>(), LONE_NEXT = new HashMap<>();

    static void clearStatics() {
        WALK_NEXT.clear();
        LONE_NEXT.clear();
    }

    static void onLevelTick(LevelTickEvent.Post e) {
        if (e.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && level.getGameTime() % 200 == 50) roll(level);
    }

    /** Whether they're about there, now. */
    static boolean about(ServerLevel level, BlockPos at) {
        return level.isNight() || level.isVillage(at);
    }

    static void roll(ServerLevel level) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        long now = level.getGameTime();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || BossFight.in(p) || !about(level, p.blockPosition())) continue;
            double more = level.isNight() && level.isVillage(p.blockPosition()) ? 1.5 : 1;
            if (!IndexData.data(p).getBoolean("joined") && now >= LONE_NEXT.getOrDefault(p.getUUID(), 0L) && level.random.nextDouble() < Config.PROSELYTE_CHANCE.get() * more
                    && level.getEntitiesOfClass(Proselyte.class, p.getBoundingBox().inflate(64), q -> q.odd >= 0).isEmpty() && lone(level, p, 14 + level.random.nextInt(10)) != null)
                LONE_NEXT.put(p.getUUID(), now + BETWEEN);
            if (now >= WALK_NEXT.getOrDefault(p.getUUID(), 0L) && level.random.nextDouble() < Config.PROCESSION_CHANCE.get() * more
                    && level.getEntitiesOfClass(Proxy.class, p.getBoundingBox().inflate(96)).isEmpty()
                    && Procession.send(level, p, level.random.nextInt(3), 22 + level.random.nextInt(10), 5 + level.random.nextInt(2)) != null)
                WALK_NEXT.put(p.getUUID(), now + BETWEEN);
        }
    }

    /** One of them, {@code far} off, about their own order. */
    static Proselyte lone(ServerLevel level, ServerPlayer p, double far) {
        for (int tries = 0; tries < 12; tries++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            BlockPos col = BlockPos.containing(p.getX() + Math.cos(a) * far, 0, p.getZ() + Math.sin(a) * far);
            if (!level.isLoaded(col)) continue;
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
            if (!level.getFluidState(at).isEmpty() || !level.getFluidState(at.below()).isEmpty()) continue;
            Proselyte q = Index.PROSELYTE.get().create(level);
            if (q == null) return null;
            q.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            q.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            q.lone(level.random.nextInt(Proselyte.ODD));
            level.addFreshEntity(q);
            ProjectMinecraft.LOGGER.info("Index: a lone Proselyte near {} at {}", p.getName().getString(), at.toShortString());
            return q;
        }
        return null;
    }
}
