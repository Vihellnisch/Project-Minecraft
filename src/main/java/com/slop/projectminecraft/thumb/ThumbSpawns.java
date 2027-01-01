package com.slop.projectminecraft.thumb;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.middle.MiddleSibling;
import com.slop.projectminecraft.middle.MiddleSpawns;
import com.slop.projectminecraft.middle.Ricardo;
import com.slop.projectminecraft.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Where the Thumb turns up. One or two Soldati now and then, at night or round villages (more often the more
 * Infractions you have; from 3 by day as well), none on Peaceful or in a boss fight. Lei Heng himself at 5 ({@link #arrive}).
 * And now and then in a village, the Middle and the Thumb come to blows ({@link #brawl}): they fight each other, not you, and
 * what they kill of each other drops nothing (nor does any Middle or Thumb mob no player had a hand in killing).
 */
public final class ThumbSpawns {
    private ThumbSpawns() {}

    static final Map<UUID, UUID> HUNTING = new HashMap<>();
    static final Map<UUID, Long> NEXT = new HashMap<>();
    /** (No new squad for a player, or whoever's with them, till then.) */
    static final Map<UUID, Long> SQUAD_NEXT = new HashMap<>();
    static final int BETWEEN = 6000;

    static boolean night(Level level) {
        long t = level.getServer().overworld().getDayTime() % 24000L;
        return t >= 13000 && t < 23000;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % 200 != 100 || level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (!level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || com.slop.projectminecraft.boss.BossFight.in(p)) continue;
            int inf = Respect.infractions(p);
            boolean night = night(level), village = level.isVillage(p.blockPosition());
            if (village && level.random.nextDouble() < Config.BRAWL_CHANCE.get() && Config.THUMB_SPAWNS.get() && Config.SIBLING_SPAWNS.get()) {
                if (brawl(p) > 0) continue;
            }
            if (!Config.THUMB_SPAWNS.get() || !night && !village && inf < Respect.ON_SIGHT) continue;
            if (level.getGameTime() < SQUAD_NEXT.getOrDefault(p.getUUID(), 0L)) continue;
            double chance = Config.THUMB_CHANCE.get() * (1 + inf * 0.25) * (night && village ? 1.5 : 1);
            if (level.random.nextDouble() >= chance) continue;
            if (near(p, 64) != null || Ricardo.near(p, 64) != null) continue;
            // (one squad at a time: the last one has to be dealt with, or have wandered off, first)
            if (!level.getEntitiesOfClass(ThumbSoldato.class, p.getBoundingBox().inflate(64), s -> !s.support).isEmpty()) continue;
            Vec3 at = hiddenSpot(level, p, 20, 32);
            if (at == null) continue;
            int n = 1 + level.random.nextInt(2);
            squad(level, at, n, null, p);
            // (one squad for the lot of them: friends together don't get one each)
            for (ServerPlayer o : level.players()) if (o.distanceToSqr(p) < 96 * 96) SQUAD_NEXT.put(o.getUUID(), level.getGameTime() + BETWEEN);
            ProjectMinecraft.LOGGER.debug("Thumb: {} Soldati near {} (infractions {})", n, p.getName().getString(), inf);
        }
    }

    /** Puts a squad of {@code n} Soldati round {@code at}: after {@code target} at once, or else walking over to look at {@code visit}. */
    public static List<ThumbSoldato> squad(ServerLevel level, Vec3 at, int n, @Nullable Entity target, @Nullable ServerPlayer visit) {
        List<ThumbSoldato> made = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 1 + level.random.nextDouble() * 2;
            Vec3 c = MiddleSpawns.ground(level, at.add(Math.cos(a) * r, 0, Math.sin(a) * r));
            ThumbSoldato s = ModEntities.THUMB_SOLDATO.get().create(level);
            if (s == null) continue;
            s.moveTo(c.x, c.y, c.z, level.random.nextFloat() * 360, 0);
            s.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(c)), MobSpawnType.EVENT, null);
            if (target instanceof net.minecraft.world.entity.LivingEntity le) s.setTarget(le);
            else if (visit != null) s.visit(visit);
            level.addFreshEntity(s);
            made.add(s);
        }
        return made;
    }

    @Nullable
    public static LeiHeng near(Entity e, double r) {
        List<LeiHeng> l = e.level().getEntitiesOfClass(LeiHeng.class, e.getBoundingBox().inflate(r), LeiHeng::isAlive);
        return l.isEmpty() ? null : l.get(0);
    }

    /**
     * Lei Heng comes for the player: on foot, 30 to 40 blocks off and out of sight, two Soldati with him. False if he's already
     * after them, came less than a day ago and they got away, or there's nowhere to put him.
     */
    public static boolean arrive(ServerPlayer p) {
        return arrive(p, false);
    }

    public static boolean arrive(ServerPlayer p, boolean called) {
        ServerLevel level = p.serverLevel();
        if (level.dimension() != Level.OVERWORLD || level.getDifficulty() == Difficulty.PEACEFUL) return false;
        UUID was = HUNTING.get(p.getUUID());
        if (was != null) {
            Entity e = level.getEntity(was);
            if (e != null && e.isAlive()) return false;
            HUNTING.remove(p.getUUID());
        }
        if (near(p, 64) != null) return false;             // (he's here already: never a second one on top of him)
        if (!called && level.getGameTime() < NEXT.getOrDefault(p.getUUID(), 0L)) return false;
        Vec3 at = hiddenSpot(level, p, 30, 40);
        if (at == null) at = hiddenSpot(level, p, 18, 30);
        if (at == null) return false;
        LeiHeng l = ModEntities.LEI_HENG.get().create(level);
        if (l == null) return false;
        l.moveTo(at.x, at.y, at.z, (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(p.getZ() - at.z, p.getX() - at.x)) - 90), 0);
        l.hunting = p.getUUID();
        l.setTarget(p);
        level.addFreshEntity(l);
        squad(level, at, 2, p, null);
        HUNTING.put(p.getUUID(), l.getUUID());
        NEXT.put(p.getUUID(), level.getGameTime() + 24000L);
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.thumb.arrive").withStyle(ChatFormatting.DARK_RED));
        ProjectMinecraft.LOGGER.info("Thumb: Lei Heng comes for {} (infractions {})", p.getName().getString(), Respect.infractions(p));
        return true;
    }

    /** Forgets that Lei Heng came (commands, tours). */
    /** (ServerReset: a closed world's hunts and cooldowns don't carry into the next.) */
    public static void clearStatics() {
        HUNTING.clear();
        NEXT.clear();
        SQUAD_NEXT.clear();
    }

    public static void reset(ServerPlayer p) {
        HUNTING.remove(p.getUUID());
        NEXT.remove(p.getUUID());
    }

    /**
     * The Middle and the Thumb come to blows near the player: two Little Brothers and two Soldati, 12 to 18 blocks off where they
     * can see it, on either side of a spot and going for each other. Returns how many turned up (0: no room, or either side's
     * already about).
     */
    public static int brawl(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (!level.getEntitiesOfClass(ThumbSoldato.class, p.getBoundingBox().inflate(48)).isEmpty()
                || !level.getEntitiesOfClass(MiddleSibling.class, p.getBoundingBox().inflate(48)).isEmpty()) return 0;
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-4) look = Vec3.directionFromRotation(0, p.getYRot());
        look = look.normalize();
        for (int tries = 0; tries < 12; tries++) {
            double turn = (level.random.nextDouble() - 0.5) * 1.6, dist = 12 + level.random.nextDouble() * 6;
            Vec3 dir = look.yRot((float) turn), mid = MiddleSpawns.ground(level, p.position().add(dir.scale(dist)));
            Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(4.5);
            Vec3 a = MiddleSpawns.ground(level, mid.add(side)), b = MiddleSpawns.ground(level, mid.subtract(side));
            if (!standable(level, a) || !standable(level, b) || Math.abs(a.y - p.getY()) > 6 || Math.abs(b.y - p.getY()) > 6) continue;
            List<ThumbSoldato> thumb = squad(level, a, 2, null, null);
            int middle = MiddleSpawns.group(level, b, 2, null);
            List<MiddleSibling> sibs = level.getEntitiesOfClass(MiddleSibling.class, new AABB(b, b).inflate(5));
            for (ThumbSoldato s : thumb) {
                s.brawl = true;
                if (!sibs.isEmpty()) s.setTarget(sibs.get(level.random.nextInt(sibs.size())));
            }
            for (MiddleSibling m : sibs) {
                m.brawl = true;
                if (!thumb.isEmpty()) m.setTarget(thumb.get(level.random.nextInt(thumb.size())));
            }
            com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "thumb/brawl");
            p.displayClientMessage(Component.translatable("msg.projectminecraft.thumb.brawl").withStyle(ChatFormatting.GOLD), true);
            ProjectMinecraft.LOGGER.info("Thumb: the Middle and the Thumb come to blows near {} ({} vs {})", p.getName().getString(), middle, thumb.size());
            return thumb.size() + middle;
        }
        return 0;
    }

    static boolean standable(ServerLevel level, Vec3 v) {
        BlockPos below = BlockPos.containing(v.x, v.y - 1, v.z);
        return level.getFluidState(below).isEmpty() && level.getBlockState(below).isSolidRender(level, below)
                && level.noCollision(new AABB(v.x - 0.4, v.y, v.z - 0.4, v.x + 0.4, v.y + 2.2, v.z + 0.4));
    }

    /** Dry, solid ground {@code min} to {@code max} blocks off, out of the player's sight (the Middle's own rule). */
    @Nullable
    static Vec3 hiddenSpot(ServerLevel level, ServerPlayer p, double min, double max) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (int tries = 0; tries < 24; tries++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = min + level.random.nextDouble() * (max - min);
            int x = Mth.floor(p.getX() + Math.cos(a) * r), z = Mth.floor(p.getZ() + Math.sin(a) * r);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            Vec3 v = new Vec3(x + 0.5, y, z + 0.5);
            if (Math.abs(y - p.getY()) > 12 || !standable(level, v)) continue;
            Vec3 to = v.add(0, 1.6, 0).subtract(eye);
            boolean behind = to.normalize().dot(look) < 0.2;
            boolean blocked = level.clip(new net.minecraft.world.level.ClipContext(eye, v.add(0, 1.6, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
            if (behind || blocked) return v;
        }
        return null;
    }

    /** Middle and Thumb mobs only drop anything if a player had a hand in it (no farming their fights with each other). */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        Entity e = event.getEntity();
        if (!(e instanceof ThumbSoldato || e instanceof LeiHeng || e instanceof MiddleSibling || e instanceof Ricardo)) return;
        if (!event.isRecentlyHit()) {
            event.setCanceled(true);
            ProjectMinecraft.LOGGER.debug("Thumb: no drops from {} (no player had a hand in it)", e.getName().getString());
        }
    }
}
