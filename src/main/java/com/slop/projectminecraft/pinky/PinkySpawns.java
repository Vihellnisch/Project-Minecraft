package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * At night in the Overworld, a pack of Mao hares (two or three) comes to shadow a player the Pinky has noticed: often until they've
 * found him, now and then after.
 */
public final class PinkySpawns {
    private PinkySpawns() {}

    static final int EVERY = 1200;
    static final float CHANCE = 1 / 4f, CHANCE_AFTER = 1 / 20f;
    /** (Till they've found him, a pack comes every night for sure: by this time of night if none has yet.) */
    static final long SURE_BY = 17500;
    static int packs;

    static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % EVERY != 0) return;
        if (!level.isNight() || level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !PinkyData.noticed(p)) continue;
            long night = level.getDayTime() / 24000L;
            boolean sure = !PinkyData.found(p) && PinkyData.data(p).getLong("packNight") != night + 1 && level.getDayTime() % 24000L >= SURE_BY;
            if (!sure && level.random.nextFloat() >= (PinkyData.found(p) ? CHANCE_AFTER : CHANCE)) continue;
            if (!level.getEntitiesOfClass(MaoHare.class, p.getBoundingBox().inflate(96)).isEmpty()) continue;
            if (pack(level, p, 2 + (level.random.nextFloat() < 0.35f ? 1 : 0), 24, false) > 0) PinkyData.edit(p, t -> t.putLong("packNight", night + 1));
        }
    }

    /** {@code n} hares {@code dist} blocks or so off {@code p}, on the surface, shadowing them (or set on them at once). */
    public static int pack(ServerLevel level, ServerPlayer p, int n, double dist, boolean ambush) {
        int id = ++packs ^ level.random.nextInt(1 << 20), made = 0;
        double a0 = level.random.nextDouble() * Math.PI * 2;
        MaoHare first = null;
        for (int i = 0; i < n; i++) {
            double a = a0 + (i - (n - 1) / 2.0) * 0.5, r = dist + level.random.nextDouble() * 6;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * r), z = (int) Math.floor(p.getZ() + Math.sin(a) * r);
            if (!level.isLoaded(new BlockPos(x, 0, z))) continue;
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (!level.getFluidState(at).isEmpty() || !level.getFluidState(at.below()).isEmpty()) continue;
            MaoHare h = Pinky.MAO_HARE.get().create(level);
            if (h == null) continue;
            h.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            h.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            h.setVariant(i % MaoHare.VARIANTS);
            h.mark = p.getUUID();
            h.pack = id;
            level.addFreshEntity(h);
            if (first == null) first = h;
            made++;
        }
        if (made > 0) {
            ProjectMinecraft.LOGGER.info("Pinky: {} Mao hare(s) shadow {}", made, p.getName().getString());
            if (ambush) first.ambush(p);
            else p.displayClientMessage(Component.translatable("msg.projectminecraft.pinky.watched").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), true);
        }
        return made;
    }
}
