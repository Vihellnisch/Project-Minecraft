package com.slop.projectminecraft.abno.dreaming;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.ConsoleEvent;
import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.abno.WorkConsoleBlockEntity;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.ruins.LCorpRuinsPiece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The Dreaming Current's breach (LobCorp's Shark escape), run by his work console when his Qliphoth counter reaches 0:
 * <ol>
 * <li>He can come from anywhere: each charge takes a fresh straight path across the ruin's open floor (its halls and rooms,
 * never the containment units), most often one through a player. Every charge leaves the Rainbow Sea in a trail behind him
 * (the pools that drug whoever stands in them: slowed to 40%, hurt while it feels good), and the sea keeps creeping out over
 * the floor, faster the longer he's loose: left long enough, the whole facility is under it.</li>
 * <li>Cast (3 s, shorter each round): he floats at the start of a lane, a music box rising, the lane he'll take lit up; he
 * spits homing candy bubbles at whoever he can see (White damage, a moment Drugged; walls pop them).</li>
 * <li>Wind-up (1 s), then the Dash: he charges the length of the lane (faster each round), hitting everything within about
 * 1.5 blocks of his path once ({@link Config#DREAM_DASH_DAMAGE}); the pools slow you, so get out of the lane during the cast.
 * What it kills bursts into bubbles. Sometimes he turns and charges straight back; from the second round he sometimes goes
 * straight on into the next lane with no cast.</li>
 * <li>Every fourth charge, the Delay (6 s): he hangs there crying, takes double damage and drops a candy; then on again,
 * faster.</li>
 * </ol>
 * Close to him while he casts or cries, his tongues lash out (damage and a shove): no standing under him. He's tough (600
 * health, armour, at most {@link Config#DREAM_HIT_CAP} from one hit).
 * At 0 health he's suppressed: belly up, he floats a moment, and wakes back in his unit (PE for it). Nobody stopping him, he
 * doesn't stop (unless {@link Config#DREAM_BREACH_SECONDS} sets a limit). When it ends the sea drains and his Qliphoth counter
 * is full again.
 */
public class DreamingBreach implements ConsoleEvent {
    enum Phase {RISE, CAST, WINDUP, DASH, DELAY, SUPPRESSED}

    static final int RISE = 30, WINDUP = 20, QUICK_WINDUP = 10, DELAY = 120, DOWN = 60;
    static final double HIT_RADIUS = 1.5;
    static final float BOLT_DAMAGE = 4, LASH_DAMAGE = 8;

    /** A candy bubble he spits: where, how fast, at whom, how long it has left. */
    static final class Bolt {
        Vec3 pos, vel;
        final UUID target;
        int life = 50;

        Bolt(Vec3 pos, Vec3 vel, UUID target) {
            this.pos = pos;
            this.vel = vel;
            this.target = target;
        }
    }

    final List<Bolt> bolts = new ArrayList<>();
    /** Rounds done (each one faster), whether he's charging this lane back the other way, the wind-up this time. */
    int round;
    boolean back, turned;
    int windup = WINDUP;

    int castTicks() {
        return Math.max(30, 60 - 10 * round);
    }

    /** Blocks a tick down the lane (eased off from 1.6-2.4: he was too quick to get out of the way of, or to hit). */
    double dashSpeed() {
        return Math.min(1.7, 1.1 + 0.15 * round);
    }

    /** How far from every player a charge starts, where the lanes allow it: he comes at you, never out of you. */
    static final double SAFE_START = 8;

    /** The flat distance from {@code p} to the nearest player in the ruin (far if none). */
    double nearestPlayer(Vec3 p) {
        double best = 1e9;
        for (ServerPlayer sp : nearby(96)) {
            if (sp.isSpectator() || sp.isCreative()) continue;
            double dx = sp.getX() - p.x, dz = sp.getZ() - p.z;
            best = Math.min(best, Math.sqrt(dx * dx + dz * dz));
        }
        return best;
    }

    static final int MAX_POOLS = 6000, MIN_PATH = 8, MAX_PATH = 30;
    /** The ruin's open floor he moves over: local x up to the units' front wall, z across its depth. */
    static final int LX0 = 1, LX1 = LCorpRuinsPiece.UNIT_FRONT - 1, LZ0 = 0, LZ1 = 35;

    final WorkConsoleBlockEntity console;
    final ServerLevel level;
    /** How the ruin is turned ({@link LCorpRuinsPiece#ruinTurn}), its corner and floor; the path he's on now. */
    final int[] turn;
    final BlockPos corner;
    Vec3[] path;
    int dashes;
    final List<BlockPos> pools = new ArrayList<>();
    final Set<BlockPos> poolSet = new HashSet<>();
    final Set<UUID> hit = new HashSet<>();
    final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("The Dreaming Current"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10));
    DreamingCurrent shark;
    Phase phase = Phase.RISE;
    int t;
    long startedAt;
    double along;
    final long endAt;
    boolean over;
    Vec3 lastPos = Vec3.ZERO;
    /** Tours: log each phase as it starts. */
    public static boolean LOG;

    public DreamingBreach(WorkConsoleBlockEntity console, ServerLevel level) {
        this.console = console;
        this.level = level;
        this.turn = LCorpRuinsPiece.ruinTurn(console.ruinA(), console.ruinB());
        this.corner = console.ruinA();
        int secs = Config.DREAM_BREACH_SECONDS.get();
        this.endAt = secs > 0 ? level.getGameTime() + secs * 20L : Long.MAX_VALUE;
        this.startedAt = level.getGameTime();
    }

    /** Breaches under way (One Sin's Confess looks for one in its ruin). */
    static final java.util.Set<DreamingBreach> ACTIVE = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** Breaches loose in the ruin with this corner (its consoles' ruinA), in this level. */
    public static List<DreamingBreach> active(ServerLevel level, BlockPos ruinA) {
        List<DreamingBreach> out = new ArrayList<>();
        if (ruinA == null) return out;
        for (DreamingBreach b : ACTIVE) if (!b.over && b.level == level && ruinA.equals(b.console.ruinA())) out.add(b);
        return out;
    }

    /** Until when a confession to One Sin weakens him (Penitence: he takes +50% damage). */
    long penitentUntil;

    public int poolCount() {
        return pools.size();
    }

    public boolean penitent() {
        return level.getGameTime() < penitentUntil;
    }

    /** One Sin heard a confession: the sea dries up at once, and he is penitent for a while. */
    public void confessed() {
        drain();
        penitentUntil = level.getGameTime() + com.slop.projectminecraft.abno.onesin.OneSinProfile.PENITENCE_TICKS;
        if (shark != null) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, shark.getX(), shark.getY() + 2, shark.getZ(), 60, 1.5, 1.5, 1.5, 0.08);
            level.playSound(null, shark.blockPosition(), net.minecraft.sounds.SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 2.0f, 0.8f);
        }
        for (ServerPlayer sp : nearby(64))
            sp.displayClientMessage(Component.literal("The rainbow sea dries up. The Dreaming Current is penitent: he takes more damage for a while.").withStyle(ChatFormatting.GOLD), true);
    }

    /** Starts it: he leaves his unit, the halls flood. False if there's nowhere to go (not in a ruin). */
    public boolean start() {
        if (turn == null) return false;
        List<DreamingCurrent> there = level.getEntitiesOfClass(DreamingCurrent.class, console.cell());
        shark = there.isEmpty() ? ModEntities.DREAMING_CURRENT.get().create(level) : there.get(0);
        if (shark == null) return false;
        if (there.isEmpty()) {
            Vec3 h = Vec3.atBottomCenterOf(console.home());
            shark.moveTo(h.x, h.y, h.z, 0, 0);
            shark.setPersistenceRequired();
            level.addFreshEntity(shark);
        }
        shark.breach = this;
        var maxHp = shark.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (maxHp != null) maxHp.setBaseValue(Config.DREAM_HEALTH.get());
        // armour as it is now, also on a shark saved with the old values
        var armor = shark.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        if (armor != null) armor.setBaseValue(DreamingCurrent.ARMOR);
        var tough = shark.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
        if (tough != null) tough.setBaseValue(DreamingCurrent.TOUGHNESS);
        shark.setHealth(shark.getMaxHealth());
        shark.setAnim(DreamingCurrent.SWIM);
        ACTIVE.add(this);
        for (ServerPlayer sp : nearby(64))
            sp.displayClientMessage(Component.literal("Qliphoth meltdown: The Dreaming Current has breached. Suppress him before the sea covers everything.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        level.playSound(null, shark.blockPosition(), com.slop.projectminecraft.registry.ModSounds.DREAM_BREACH.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
        return true;
    }

    // ------------------------------------------------------------------ the ruin's floor, his paths, the Rainbow Sea

    /** A local floor spot (x, z) in the world, at standing height (the block over the floor). */
    BlockPos world(int lx, int lz) {
        return new BlockPos(corner.getX() + turn[0] * (lx - 1) + turn[1] * lz, corner.getY(), corner.getZ() + turn[2] * (lx - 1) + turn[3] * lz);
    }

    /** A world spot back in local (x, z) (the turns are their own inverses' transposes). */
    int[] local(BlockPos w) {
        int dx = w.getX() - corner.getX(), dz = w.getZ() - corner.getZ();
        return new int[]{turn[0] * dx + turn[2] * dz + 1, turn[1] * dx + turn[3] * dz};
    }

    static boolean inside(int lx, int lz) {
        return lx >= LX0 && lx <= LX1 && lz >= LZ0 && lz <= LZ1;
    }

    /** Open floor: room to stand (and two clear above) on something solid. */
    boolean open(BlockPos p) {
        if (!level.isLoaded(p) || !level.isLoaded(p.above(2))) return false;
        return clear(level.getBlockState(p)) && clear(level.getBlockState(p.above())) && clear(level.getBlockState(p.above(2)))
                && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP);
    }

    static boolean clear(net.minecraft.world.level.block.state.BlockState s) {
        return s.isAir() || s.is(DreamingBlocks.DREAM_POOL.get()) || s.canBeReplaced() && !s.liquid();
    }

    boolean open(int lx, int lz) {
        return inside(lx, lz) && open(world(lx, lz));
    }

    /**
     * A fresh straight path across the open floor, at least {@link #MIN_PATH} long: most often through a player in the ruin
     * (along whichever way is longer), else from anywhere. Null if none was found this time.
     */
    Vec3[] pickPath() {
        List<int[]> targets = new ArrayList<>();
        for (ServerPlayer sp : nearby(96)) {
            if (sp.isSpectator() || sp.isCreative()) continue;
            int[] l = local(sp.blockPosition());
            if (inside(l[0], l[1]) && Math.abs(sp.getY() - corner.getY()) < 4) targets.add(l);
        }
        Vec3[] fallback = null;
        double fallbackGap = 0;
        for (int tries = 0; tries < 60; tries++) {
            int[] p;
            if (!targets.isEmpty() && (tries < 20 || level.random.nextFloat() < 0.5f)) p = targets.get(level.random.nextInt(targets.size()));
            else p = new int[]{LX0 + level.random.nextInt(LX1 - LX0 + 1), LZ0 + level.random.nextInt(LZ1 - LZ0 + 1)};
            if (!open(p[0], p[1])) continue;
            int[] best = null;
            for (int axis = 0; axis < 2; axis++) {
                int dx = axis == 0 ? 1 : 0, dz = axis == 0 ? 0 : 1;
                int a = 0, b = 0;
                while (a < MAX_PATH && open(p[0] - dx * (a + 1), p[1] - dz * (a + 1))) a++;
                while (b < MAX_PATH && open(p[0] + dx * (b + 1), p[1] + dz * (b + 1))) b++;
                if (a + b + 1 >= MIN_PATH && (best == null || a + b > best[4] + best[5])) best = new int[]{p[0], p[1], dx, dz, a, b};
            }
            if (best == null) continue;
            // trim to the longest he charges, keeping the player's spot inside it
            int a = best[4], b = best[5];
            while (a + b + 1 > MAX_PATH) {
                if (a > b) a--;
                else b--;
            }
            Vec3 s = Vec3.atBottomCenterOf(world(best[0] - best[2] * a, best[1] - best[3] * a));
            Vec3 e = Vec3.atBottomCenterOf(world(best[0] + best[2] * b, best[1] + best[3] * b));
            if (targets.isEmpty()) return level.random.nextBoolean() ? new Vec3[]{s, e} : new Vec3[]{e, s};
            // he starts from the end farther from you and charges at you; a lane whose both ends are on top of someone is
            // only kept if nothing better turns up
            double ds = nearestPlayer(s), de = nearestPlayer(e);
            Vec3[] lane = ds >= de ? new Vec3[]{s, e} : new Vec3[]{e, s};
            if (Math.max(ds, de) >= SAFE_START) return lane;
            if (fallback == null || Math.max(ds, de) > fallbackGap) {
                fallback = lane;
                fallbackGap = Math.max(ds, de);
            }
        }
        return fallback;
    }

    void pour(BlockPos p) {
        if (pools.size() >= MAX_POOLS || poolSet.contains(p) || penitent()) return;   // penitent (a confession): the sea stays dry
        if (!level.isLoaded(p)) return;
        net.minecraft.world.level.block.state.BlockState s = level.getBlockState(p);
        if (!(s.isAir() || s.canBeReplaced() && !s.liquid())) return;
        if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) return;
        level.setBlock(p, DreamingBlocks.DREAM_POOL.get().defaultBlockState(), 3);
        pools.add(p);
        poolSet.add(p);
        console.setChanged();                                                    // the pools are in its save: keep it current
    }

    /** The trail he leaves: the path he just charged, three wide. */
    void trail(Vec3[] l) {
        BlockPos a = BlockPos.containing(l[0]), b = BlockPos.containing(l[1]);
        boolean alongX = a.getZ() == b.getZ();
        int n = Math.max(Math.abs(b.getX() - a.getX()), Math.abs(b.getZ() - a.getZ()));
        int sx = Integer.signum(b.getX() - a.getX()), sz = Integer.signum(b.getZ() - a.getZ());
        for (int i = 0; i <= n; i++)
            for (int w = -1; w <= 1; w++) {
                BlockPos p = a.offset(sx * i + (alongX ? 0 : w), 0, sz * i + (alongX ? w : 0));
                int[] lp = local(p);
                if (inside(lp[0], lp[1])) pour(p);
            }
    }

    /** The sea creeps: a few pools spread to the open floor beside them, more the longer he's been loose. */
    void spread() {
        if (pools.isEmpty() || pools.size() >= MAX_POOLS) return;
        long secs = (level.getGameTime() - startedAt) / 20;
        int n = (int) Math.min(40, 2 + secs / 15);
        for (int i = 0; i < n; i++) {
            BlockPos from = pools.get(level.random.nextInt(pools.size()));
            BlockPos to = from.relative(net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(level.random));
            int[] lp = local(to);
            if (inside(lp[0], lp[1]) && open(to)) pour(to);
        }
    }

    void drain() {
        drain(level, pools);
        pools.clear();
        poolSet.clear();
    }

    static void drain(ServerLevel level, List<BlockPos> pools) {
        for (BlockPos p : pools)
            if (level.isLoaded(p) && level.getBlockState(p).is(DreamingBlocks.DREAM_POOL.get())) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
    }

    // ------------------------------------------------------------------ the loop

    Vec3[] laneNow() {
        return back ? new Vec3[]{path[1], path[0]} : path;
    }

    /** On to a new path (kept the old one if none turned up this time). */
    void newPath() {
        Vec3[] p = pickPath();
        if (p != null) path = p;
        back = false;
        turned = false;
    }

    /** Where he floats on a lane: a little low, so his swimming body clears the ceiling. */
    static Vec3 hover(Vec3 p) {
        return p.add(0, -0.6, 0);
    }

    void placeAt(Vec3 p, Vec3 dir) {
        float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
        shark.moveTo(p.x, p.y, p.z, yaw, 0);
        shark.setYBodyRot(yaw);
        shark.setYHeadRot(yaw);
        shark.setDeltaMovement(Vec3.ZERO);
    }

    void go(Phase next) {
        phase = next;
        t = 0;
        if (path == null && (next == Phase.CAST || next == Phase.WINDUP)) newPath();
        if (path == null && (next == Phase.CAST || next == Phase.WINDUP)) {
            // nowhere open to charge (a strange ruin): he waits a moment where he is
            phase = Phase.RISE;
            return;
        }
        if (LOG) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("TOUR dreaming breach: {} dash {} round {} at {} pos {} pools {} start-to-player {}", next, dashes, round, level.getGameTime(),
                shark == null ? "-" : shark.blockPosition().toShortString(), pools.size(), path == null ? "-" : String.format("%.1f", nearestPlayer(laneNow()[0])));
        switch (next) {
            case CAST -> {
                Vec3[] l = laneNow();
                placeAt(hover(l[0]), l[1].subtract(l[0]));
                shark.setAnim(DreamingCurrent.CAST);
                level.playSound(null, BlockPos.containing(l[0]), com.slop.projectminecraft.registry.ModSounds.DREAM_CAST.get(), SoundSource.HOSTILE, 2.5f, 1.0f);
            }
            case WINDUP -> {
                Vec3[] l = laneNow();
                placeAt(hover(l[0]), l[1].subtract(l[0]));
                shark.setAnim(DreamingCurrent.CAST_DASH);
                level.playSound(null, shark.blockPosition(), com.slop.projectminecraft.registry.ModSounds.DREAM_DASH_START.get(), SoundSource.HOSTILE, 2.5f, 1.0f);
            }
            case DASH -> {
                shark.setAnim(DreamingCurrent.DASH);
                along = 0;
                hit.clear();
                level.playSound(null, shark.blockPosition(), com.slop.projectminecraft.registry.ModSounds.DREAM_DASH.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
            }
            case DELAY -> {
                shark.setAnim(DreamingCurrent.DELAY);
                shark.delayed = true;
                // a candy falls from him (sometimes the rainbow one)
                var c = DreamingItems.CANDY.get(level.random.nextFloat() < 0.12f ? 5 : level.random.nextInt(5)).get();
                ItemEntity drop = new ItemEntity(level, shark.getX(), shark.getY() + 1.5, shark.getZ(), new ItemStack(c));
                drop.setDefaultPickUpDelay();
                level.addFreshEntity(drop);
            }
            case SUPPRESSED -> {
                shark.setAnim(DreamingCurrent.DEAD);
                shark.delayed = false;
                level.playSound(null, shark.blockPosition(), com.slop.projectminecraft.registry.ModSounds.DREAM_DEAD.get(), SoundSource.HOSTILE, 2.5f, 1.0f);
            }
            default -> {
            }
        }
    }

    @Override
    public boolean tick() {
        if (over) return false;
        if (shark == null || !shark.isAlive()) {
            end(false);
            return false;
        }
        if (com.slop.projectminecraft.apocalypse.Stasis.held(shark)) {     // held still: so's the breach
            shark.still();
            bar.setProgress(Mth.clamp(shark.getHealth() / shark.getMaxHealth(), 0, 1));
            return true;
        }
        t++;
        bar.setProgress(Mth.clamp(shark.getHealth() / shark.getMaxHealth(), 0, 1));
        if (level.getGameTime() % 20 == 0) {
            for (ServerPlayer sp : nearby(64)) bar.addPlayer(sp);
            for (ServerPlayer sp : new ArrayList<>(bar.getPlayers())) if (sp.distanceTo(shark) > 80 || sp.level() != level) bar.removePlayer(sp);
        }
        shark.setDeltaMovement(Vec3.ZERO);
        if (phase != Phase.SUPPRESSED && level.getGameTime() >= endAt) {
            for (ServerPlayer sp : nearby(64)) sp.displayClientMessage(Component.literal("The Dreaming Current swims back to his unit.").withStyle(ChatFormatting.AQUA), true);
            end(false);
            return false;
        }
        tickBolts();
        if (t % 10 == 0 && phase != Phase.SUPPRESSED) spread();
        if ((phase == Phase.CAST || phase == Phase.WINDUP || phase == Phase.DELAY) && t % 30 == 15) lash();
        switch (phase) {
            case RISE -> {
                if (path == null && shark.getY() < console.home().getY() + 0.9) shark.setPos(shark.getX(), shark.getY() + 0.03, shark.getZ());
                if (t >= RISE) {
                    newPath();
                    go(Phase.CAST);
                }
            }
            case CAST -> {
                castFx();
                if (t % 22 == 11) volley();
                if (t >= castTicks()) {
                    windup = WINDUP;
                    go(Phase.WINDUP);
                }
            }
            case WINDUP -> {
                if (t % 3 == 0) laneLight(true);
                if (t >= windup) go(Phase.DASH);
            }
            case DASH -> dash();
            case DELAY -> {
                if (t % 110 == 1) level.playSound(null, shark.blockPosition(), com.slop.projectminecraft.registry.ModSounds.DREAM_DELAY.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
                if (t % 4 == 0) level.sendParticles(ParticleTypes.FALLING_WATER, shark.getX(), shark.getY() + 3.2, shark.getZ(), 3, 0.6, 0.2, 0.6, 0);
                if (t >= DELAY) {
                    shark.delayed = false;
                    round++;
                    newPath();
                    go(Phase.CAST);
                }
            }
            case SUPPRESSED -> {
                if (t > 20) shark.setPos(shark.getX(), shark.getY() + 0.02, shark.getZ());
                if (t % 5 == 0) level.sendParticles(ParticleTypes.BUBBLE_POP, shark.getX(), shark.getY() + 2, shark.getZ(), 6, 1.0, 0.8, 1.0, 0.02);
                if (t >= DOWN) {
                    end(true);
                    return false;
                }
            }
        }
        return true;
    }

    /** The volley: a candy bubble at each player he can see within 24 blocks (three at most). */
    void volley() {
        Vec3 mouth = shark.position().add(0, 2.4, 0);
        int n = 0;
        for (ServerPlayer sp : nearby(24)) {
            if (n >= 3 || sp.isSpectator() || sp.isCreative()) continue;
            Vec3 at = sp.getEyePosition().add(0, -0.4, 0);
            if (com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new net.minecraft.world.level.ClipContext(mouth, at, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, shark)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
            bolts.add(new Bolt(mouth, at.subtract(mouth).normalize().scale(0.55), sp.getUUID()));
            n++;
        }
        if (n > 0) level.playSound(null, shark.blockPosition(), com.slop.projectminecraft.registry.ModSounds.DREAM_POOL.get(), SoundSource.HOSTILE, 1.2f, 1.4f);
        if (LOG && n > 0) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("TOUR dreaming breach: volley of {}", n);
    }

    /** The bubbles fly, steering a little toward their target; a wall pops them, a hit hurts (White) and drugs a moment. */
    void tickBolts() {
        for (var it = bolts.iterator(); it.hasNext(); ) {
            Bolt b = it.next();
            if (--b.life <= 0) {
                it.remove();
                continue;
            }
            if (level.getEntity(b.target) instanceof ServerPlayer target && target.isAlive()) {
                Vec3 want = target.position().add(0, target.getBbHeight() * 0.55, 0).subtract(b.pos).normalize().scale(0.55);
                b.vel = b.vel.scale(0.9).add(want.scale(0.1));
            }
            Vec3 next = b.pos.add(b.vel);
            BlockPos bp = BlockPos.containing(next);
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) {
                level.sendParticles(ParticleTypes.BUBBLE_POP, next.x, next.y, next.z, 8, 0.2, 0.2, 0.2, 0.05);
                it.remove();
                continue;
            }
            b.pos = next;
            int rgb = Mth.hsvToRgb((float) ((b.life / 25.0 + level.getGameTime() / 30.0) % 1.0), 0.5f, 1f);
            level.sendParticles(new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), 1.6f),
                    b.pos.x, b.pos.y, b.pos.z, 2, 0.08, 0.08, 0.08, 0);
            level.sendParticles(ParticleTypes.BUBBLE_POP, b.pos.x, b.pos.y, b.pos.z, 1, 0.05, 0.05, 0.05, 0);
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(b.pos, b.pos).inflate(0.6),
                    e -> e != shark && e.isAlive() && !(e instanceof net.minecraft.world.entity.player.Player pl && (pl.isSpectator() || pl.isCreative())))) {
                v.hurt(level.damageSources().indirectMagic(shark, shark), BOLT_DAMAGE);
                v.addEffect(new net.minecraft.world.effect.MobEffectInstance(DreamingBlocks.DRUGGED, 40, 0, false, true, true));
                level.sendParticles(ParticleTypes.BUBBLE_POP, b.pos.x, b.pos.y, b.pos.z, 14, 0.3, 0.3, 0.3, 0.08);
                level.playSound(null, BlockPos.containing(b.pos), com.slop.projectminecraft.registry.ModSounds.DREAM_POP.get(), SoundSource.HOSTILE, 1.4f, 1.2f);
                it.remove();
                break;
            }
        }
    }

    /** His tongues lash out at whatever is close to his body (a shove away and a hit). */
    void lash() {
        Vec3 c = shark.position().add(0, 2.0, 0);
        boolean any = false;
        for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(4.5),
                e -> e != shark && e.isAlive() && !(e instanceof net.minecraft.world.entity.player.Player pl && (pl.isSpectator() || pl.isCreative())))) {
            if (v.position().add(0, v.getBbHeight() / 2, 0).distanceTo(c) > 4.5) continue;
            Vec3 away = v.position().subtract(shark.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
            // softer than it was (it threw you across the room); crying in the Delay he barely shoves, so you can hit him
            boolean resting = phase == Phase.DELAY;
            v.hurt(level.damageSources().mobAttack(shark), resting ? LASH_DAMAGE / 2 : LASH_DAMAGE);
            double k = resting ? 0.15 : 0.55;
            v.push(away.x * k, resting ? 0.1 : 0.3, away.z * k);
            v.hurtMarked = true;
            any = true;
        }
        if (any) {
            level.playSound(null, shark.blockPosition(), com.slop.projectminecraft.registry.ModSounds.DREAM_ATTACK.get(), SoundSource.HOSTILE, 1.8f, 1.0f);
            if (LOG) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("TOUR dreaming breach: tongue lash");
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 6, 1.6, 0.6, 1.6, 0);
        }
    }

    /** The cast: bubbles round him, a music box rising, the lane lit end to end. */
    void castFx() {
        if (t % 4 == 0) level.sendParticles(ParticleTypes.BUBBLE_POP, shark.getX(), shark.getY() + 2.2, shark.getZ(), 5, 1.4, 1.2, 1.4, 0.03);
        if (t % 6 == 0) laneLight(false);
    }

    /** Rainbow dust along the lane he'll take (denser and brighter in the wind-up). */
    void laneLight(boolean hot) {
        Vec3[] l = laneNow();
        Vec3 d = l[1].subtract(l[0]);
        double len = d.length();
        Vec3 u = d.normalize();
        for (double s = 0; s <= len; s += hot ? 0.6 : 1.0) {
            int rgb = Mth.hsvToRgb((float) ((s / 12 + level.getGameTime() / 40.0) % 1.0), hot ? 0.8f : 0.5f, 1f);
            Vector3f c = new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
            level.sendParticles(new DustParticleOptions(c, hot ? 1.4f : 1.0f), l[0].x + u.x * s, l[0].y + 0.25, l[0].z + u.z * s, 1, 0.5, 0.05, 0.5, 0);
        }
    }

    /** The charge: down the lane at speed, everything near his path hit once. */
    void dash() {
        Vec3[] l = laneNow();
        Vec3 d = l[1].subtract(l[0]);
        double len = d.length();
        Vec3 u = d.normalize();
        along = Math.min(len, along + dashSpeed());
        Vec3 p = l[0].add(u.scale(along));
        placeAt(hover(p), u);
        level.sendParticles(ParticleTypes.SPLASH, p.x, p.y + 1.5, p.z, 8, 1.0, 0.8, 1.0, 0.1);
        float dmg = Config.DREAM_DASH_DAMAGE.get().floatValue();
        AABB box = new AABB(p, p).inflate(HIT_RADIUS + 1.5, 0, HIT_RADIUS + 1.5).expandTowards(0, 4.5, 0).move(0, -0.2, 0);
        for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != shark && e.isAlive() && !hit.contains(e.getUUID())
                && !(e instanceof net.minecraft.world.entity.player.Player pl && (pl.isSpectator() || pl.isCreative())))) {
            Vec3 c = v.position();
            double side = Math.abs((c.x - p.x) * -u.z + (c.z - p.z) * u.x), back = (c.x - p.x) * u.x + (c.z - p.z) * u.z;
            if (side > HIT_RADIUS + v.getBbWidth() / 2 || back < -2.5 || back > 1.5) continue;
            hit.add(v.getUUID());
            v.hurt(level.damageSources().mobAttack(shark), dmg);
            v.push(u.x * 0.45 + (c.x - p.x) * 0.1, 0.25, u.z * 0.45 + (c.z - p.z) * 0.1);
            level.playSound(null, v.blockPosition(), com.slop.projectminecraft.registry.ModSounds.DREAM_ATTACK.get(), SoundSource.HOSTILE, 1.8f, 0.9f);
            if (!v.isAlive() || v.isDeadOrDying())
                level.sendParticles(ParticleTypes.BUBBLE_POP, v.getX(), v.getY() + v.getBbHeight() / 2, v.getZ(), 40, 0.6, 0.6, 0.6, 0.15);
        }
        if (along >= len) {
            trail(l);
            dashes++;
            if (dashes % 4 == 0) {
                go(Phase.DELAY);
                return;
            }
            if (!turned && level.random.nextFloat() < 0.35f && nearestPlayer(l[1]) >= SAFE_START) {
                // he turns and comes straight back down the same path
                turned = true;
                back = !back;
                windup = QUICK_WINDUP;
                go(Phase.WINDUP);
                return;
            }
            {
                newPath();
                if (round >= 1 && level.random.nextFloat() < 0.4f) {
                    // straight on from somewhere else, no cast
                    windup = QUICK_WINDUP;
                    go(Phase.WINDUP);
                } else go(Phase.CAST);
            }
        }
    }

    /** Suppressed: belly up, a moment floating, then home. */
    public void suppress() {
        if (phase != Phase.SUPPRESSED) go(Phase.SUPPRESSED);
    }

    public boolean suppressed() {
        return phase == Phase.SUPPRESSED;
    }

    public String phaseName() {
        return phase.name();
    }

    public DreamingCurrent shark() {
        return shark;
    }

    public int pools() {
        return pools.size();
    }

    /** A pool of the sea (tours), or null. */
    public BlockPos anyPool() {
        return pools.isEmpty() ? null : pools.get(pools.size() / 2);
    }

    /** It's over: pools drained, the bar gone, him back on his spot in his unit, the counter full. */
    void end(boolean suppressedHim) {
        if (over) return;
        over = true;
        lastPos = shark != null ? shark.position().add(0, 1, 0) : Vec3.atCenterOf(console.home());
        drain();
        bar.removeAllPlayers();
        if (shark != null && shark.isAlive()) home(shark, console);
        console.resetQliphoth();
        if (suppressedHim) {
            // what he leaves where he went belly up: the stuff of his E.G.O
            if (shark != null) {
                net.minecraft.util.RandomSource r = level.random;
                for (ItemStack st : new ItemStack[]{new ItemStack(DreamingItems.WRAPPER.get(), 3 + r.nextInt(3)), new ItemStack(DreamingItems.DREAM_BUBBLE.get(), 1 + r.nextInt(3)),
                        new ItemStack(DreamingItems.NEEDLE.get(), 2 + r.nextInt(3))}) {
                    ItemEntity it = new ItemEntity(level, lastPos.x, lastPos.y + 1, lastPos.z, st);
                    it.setDeltaMovement((r.nextDouble() - 0.5) * 0.3, 0.3, (r.nextDouble() - 0.5) * 0.3);
                    level.addFreshEntity(it);
                }
            }
            int pe = Config.DREAM_SUPPRESS_PE.get();
            Enkephalin.get(level).add(level.getServer(), pe);
            Enkephalin.get(level).markBeaten(console.abno());
            for (ServerPlayer sp : nearby(64))
                sp.displayClientMessage(Component.literal("The Dreaming Current is suppressed. He wakes in his unit.  +" + pe + " PE").withStyle(ChatFormatting.GREEN), true);
        }
    }

    /** Back on his spot, facing the way he sits, contained again. */
    static void home(DreamingCurrent d, WorkConsoleBlockEntity console) {
        float yaw = DreamingProfile.facing(console).toYRot();
        Vec3 h = Vec3.atBottomCenterOf(console.home());
        d.breach = null;
        d.delayed = false;
        d.moveTo(h.x, h.y, h.z, yaw, 0);
        d.setYBodyRot(yaw);
        d.setYHeadRot(yaw);
        d.setDeltaMovement(Vec3.ZERO);
        d.setHealth(d.getMaxHealth());
        d.setAnim(DreamingCurrent.IDLE);
    }

    List<ServerPlayer> nearby(double r) {
        List<ServerPlayer> out = new ArrayList<>();
        Vec3 c = shark != null ? shark.position() : Vec3.atCenterOf(console.home());
        for (ServerPlayer sp : level.players()) if (sp.distanceToSqr(c) < r * r) out.add(sp);
        return out;
    }

    @Override
    public void stop() {
        if (over) return;
        over = true;
        drain();
        bar.removeAllPlayers();
        if (shark != null && shark.isAlive()) home(shark, console);
    }

    @Override
    public void unloaded() {
        over = true;
        bar.removeAllPlayers();
        ACTIVE.remove(this);
    }

    @Override
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag l = new ListTag();
        for (BlockPos p : pools) l.add(LongTag.valueOf(p.asLong()));
        tag.put("Pools", l);
        if (shark != null) tag.putUUID("Shark", shark.getUUID());
        return tag;
    }

    /** A breach saved when the world closed: the pools drain and he's back in his unit (the breach doesn't pick up again). */
    static void tidy(WorkConsoleBlockEntity console, ServerLevel level, CompoundTag tag) {
        List<BlockPos> pools = new ArrayList<>();
        for (Tag t : tag.getList("Pools", Tag.TAG_LONG)) pools.add(BlockPos.of(((LongTag) t).getAsLong()));
        drain(level, pools);
        if (tag.hasUUID("Shark") && level.getEntity(tag.getUUID("Shark")) instanceof DreamingCurrent d) home(d, console);
        console.resetQliphoth();
    }
}
