package com.slop.projectminecraft.middle;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModEntities;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Where the Middle turns up. Little Brothers in twos and threes, now and then, at night or round villages, out of sight of the
 * player they've come near (more often, and more of them, the bigger the grudge; from 3 they come by day as well). None on
 * Peaceful. And Ricardo himself, when the grudge says so ({@link #arrive}).
 */
public final class MiddleSpawns {
    private MiddleSpawns() {}

    /** The Ricardo who's come for each player (his UUID), so he only comes once at a time. */
    static final Map<UUID, UUID> HUNTING = new HashMap<>();
    /** When he may come for each player again (game time), if they got away. */
    static final Map<UUID, Long> NEXT = new HashMap<>();

    /** (Another world's clock is another clock.) */
    public static void clearStatics() {
        HUNTING.clear();
        NEXT.clear();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % 200 != 0 || level.getDifficulty() == Difficulty.PEACEFUL || !Config.SIBLING_SPAWNS.get()) return;
        if (!level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator()) continue;
            int g = Grudge.level(p);
            boolean night = Grudge.night(level), village = level.isVillage(p.blockPosition());
            if (!night && !village && g < 3) continue;
            double chance = Config.SIBLING_CHANCE.get() * (1 + g * 0.25) * (night && village ? 1.5 : 1);
            if (level.random.nextDouble() >= chance) continue;
            if (Ricardo.near(p, 64) != null) continue;                       // he's brought his own
            if (com.slop.projectminecraft.boss.BossFight.in(p)) continue;
            if (level.getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(64)).size() >= 2 + g / 2) continue;
            Vec3 at = hiddenSpot(level, p, 20, 32);
            if (at == null) continue;
            int n = 1 + level.random.nextInt(2);                              // one or two at a time
            group(level, at, n, null, p);      // they come round the corner to see who you are
            ProjectMinecraft.LOGGER.debug("Middle: {} Little Brothers near {} (grudge {})", n, p.getName().getString(), g);
        }
    }

    /** Puts {@code n} Little Brothers round {@code at}; after {@code target} at once if given. */
    public static int group(ServerLevel level, Vec3 at, int n, @Nullable ServerPlayer target) {
        return group(level, at, n, target, null);
    }

    /** ...and with {@code visit} given (and nobody to fight), they walk over to have a look at that player. */
    public static int group(ServerLevel level, Vec3 at, int n, @Nullable ServerPlayer target, @Nullable ServerPlayer visit) {
        int made = 0;
        for (int i = 0; i < n; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 1 + level.random.nextDouble() * 2.5;
            Vec3 c = ground(level, at.add(Math.cos(a) * r, 0, Math.sin(a) * r));
            MiddleSibling s = ModEntities.MIDDLE_SIBLING.get().create(level);
            if (s == null) continue;
            s.moveTo(c.x, c.y, c.z, level.random.nextFloat() * 360, 0);
            s.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(c)), MobSpawnType.EVENT, null);
            if (target != null) s.setTarget(target);
            else if (visit != null) s.visit(visit);
            level.addFreshEntity(s);
            made++;
        }
        return made;
    }

    /**
     * Ricardo comes for the player: 30 to 40 blocks off, out of sight, two Little Brothers with him. False if he's already
     * after them, came for them less than a day ago and they got away, or there's nowhere to put him down.
     */
    public static boolean arrive(ServerPlayer p) {
        return arrive(p, false);
    }

    /** {@code called}: by a Hair Coupon (no waiting a day since the last time). */
    public static boolean arrive(ServerPlayer p, boolean called) {
        ServerLevel level = p.serverLevel();
        if (level.dimension() != Level.OVERWORLD || level.getDifficulty() == Difficulty.PEACEFUL) return false;
        UUID was = HUNTING.get(p.getUUID());
        if (was != null) {
            Entity e = level.getEntity(was);
            if (e != null && e.isAlive()) return false;
            HUNTING.remove(p.getUUID());
        }
        if (Ricardo.near(p, 64) != null) return false;     // (he's here already: never a second one on top of him)
        if (!called && level.getGameTime() < NEXT.getOrDefault(p.getUUID(), 0L)) return false;
        Ricardo r = ModEntities.RICARDO.get().create(level);
        if (r == null) return false;
        Vec3 at = landing(level, p);
        if (at != null) r.dropIn(at, p);                    // COMPLETE AND TOTAL EXTERMINATION, in front of you
        else {
            // no open sky near you (underground, indoors): he walks in instead, his brothers with him
            at = hiddenSpot(level, p, 30, 40);
            if (at == null) at = hiddenSpot(level, p, 18, 30);
            if (at == null) return false;
            r.moveTo(at.x, at.y, at.z, (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(p.getZ() - at.z, p.getX() - at.x)) - 90), 0);
            r.hunting = p.getUUID();
            r.setTarget(p);
            group(level, at, 1, p);
        }
        level.addFreshEntity(r);
        HUNTING.put(p.getUUID(), r.getUUID());
        NEXT.put(p.getUUID(), level.getGameTime() + 24000L);
        ProjectMinecraft.LOGGER.info("Middle: Ricardo comes for {} (grudge {}, {})", p.getName().getString(), Grudge.level(p), r.entrance() >= 0 ? "from the sky" : "on foot");
        return true;
    }

    /** Forgets that Ricardo came (commands, tours). */
    public static void reset(ServerPlayer p) {
        HUNTING.remove(p.getUUID());
        NEXT.remove(p.getUUID());
    }

    /**
     * Where he comes down: open sky over dry, solid ground 4 to 9 blocks in front of the player (where they're looking, near
     * enough their height), with room to stand. Null if there's none (then he walks in).
     */
    @Nullable
    static Vec3 landing(ServerLevel level, ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-4) look = Vec3.directionFromRotation(0, p.getYRot());
        look = look.normalize();
        double[] dists = {7, 6, 8, 5, 9, 4};
        double[] turns = {0, 0.35, -0.35, 0.7, -0.7, 1.2, -1.2, Math.PI};
        for (double turn : turns)
            for (double dist : dists) {
                Vec3 dir = look.yRot((float) turn);
                int x = Mth.floor(p.getX() + dir.x * dist), z = Mth.floor(p.getZ() + dir.z * dist);
                if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                BlockPos below = new BlockPos(x, y - 1, z);
                if (Math.abs(y - p.getY()) > 4 || !level.getFluidState(below).isEmpty() || !level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) continue;
                if (!level.canSeeSky(new BlockPos(x, y, z))) continue;
                Vec3 v = new Vec3(x + 0.5, y, z + 0.5);
                if (level.noCollision(new AABB(v.x - 0.5, v.y, v.z - 0.5, v.x + 0.5, v.y + 2.6, v.z + 0.5))) return v;
            }
        return null;
    }

    /** Dry, solid ground {@code min} to {@code max} blocks from the player, behind something or behind them. */
    @Nullable
    static Vec3 hiddenSpot(ServerLevel level, ServerPlayer p, double min, double max) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (int tries = 0; tries < 24; tries++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = min + level.random.nextDouble() * (max - min);
            int x = Mth.floor(p.getX() + Math.cos(a) * r), z = Mth.floor(p.getZ() + Math.sin(a) * r);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos below = new BlockPos(x, y - 1, z);
            if (!level.getFluidState(below).isEmpty() || !level.getBlockState(below).isSolidRender(level, below)) continue;
            if (Math.abs(y - p.getY()) > 12) continue;
            Vec3 v = new Vec3(x + 0.5, y, z + 0.5);
            if (!level.noCollision(new AABB(v.x - 0.4, v.y, v.z - 0.4, v.x + 0.4, v.y + 2.2, v.z + 0.4))) continue;
            Vec3 to = v.add(0, 1.6, 0).subtract(eye);
            boolean behind = to.normalize().dot(look) < 0.2;
            boolean blocked = level.clip(new ClipContext(eye, v.add(0, 1.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS;
            if (behind || blocked) return v;
        }
        return null;
    }

    public static Vec3 ground(ServerLevel level, Vec3 v) {
        int x = Mth.floor(v.x), z = Mth.floor(v.z);
        return new Vec3(v.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), v.z);
    }
}
