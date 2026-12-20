package com.slop.projectminecraft.ring;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Now and then, at night in the Overworld, a pair of Fauvist Students wanders near a player, looking for canvases (a bear and a
 * bird). They keep to themselves unless provoked, and go with the morning.
 */
public final class RingSpawns {
    private RingSpawns() {}

    /** How often each player is considered (ticks), and the chance then. */
    static final int EVERY = 1200;
    static final float CHANCE = 1 / 14f;

    static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % EVERY != 0) return;
        if (!level.isNight() || !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || level.random.nextFloat() >= CHANCE) continue;
            if (!level.getEntitiesOfClass(FauvistStudent.class, p.getBoundingBox().inflate(96)).isEmpty()) continue;
            pair(level, p);
        }
    }

    /** A pair 24 to 36 blocks off, on the surface. */
    public static boolean pair(ServerLevel level, ServerPlayer p) {
        double a = level.random.nextDouble() * Math.PI * 2, r = 24 + level.random.nextDouble() * 12;
        int x = (int) Math.floor(p.getX() + Math.cos(a) * r), z = (int) Math.floor(p.getZ() + Math.sin(a) * r);
        if (!level.isLoaded(new BlockPos(x, 0, z))) return false;
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        if (!level.getFluidState(at.below()).isEmpty() || !level.getFluidState(at).isEmpty()) return false;
        int bear = level.random.nextInt(2), bird = 2 + level.random.nextInt(2);
        for (int i = 0; i < 2; i++) {
            FauvistStudent s = Ring.STUDENT.get().create(level);
            if (s == null) return false;
            s.moveTo(at.getX() + 0.5 + i, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            s.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            s.setVariant(i == 0 ? bear : bird);
            s.roaming = true;
            level.addFreshEntity(s);
        }
        return true;
    }
}
