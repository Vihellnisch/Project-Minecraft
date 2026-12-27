package com.slop.projectminecraft.abno.mountain;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.ConsoleEvent;
import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.abno.WorkConsoleBlockEntity;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import com.slop.projectminecraft.ruins.LCorpRuinsPiece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The Mountain of Smiling Bodies' breach (LobCorp's DangoCreature escape). It grows a ball in its pit and bursts out through
 * the observation window at one ball, fast. Then it roams the ruin hunting the dead: it heads for remains near it and eats
 * them, and what it kills it eats on the spot. Every 3 it eats, it grows a ball (healed, more health, slower), up to three.
 * Hurt under the level below's health, it loses its last ball (and its count). Its attacks follow its size:
 * <ul>
 * <li>one ball: a bite in front (Red);</li>
 * <li>two: a roar at everyone it can see within 14 blocks (Black);</li>
 * <li>three: the front slam or the tail slam behind it (Black), and 30% of the time the acid vomit, a narrow line ahead
 * (Black, slowing and poisoning). The tail slam and the vomit's tower rear 8 blocks high: under a low ceiling it slams.</li>
 * </ul>
 * Brought to its last at one ball it collapses (suppressed: PE, and it reforms in its pit). At dawn it crawls home.
 * One Sin's Confess makes it penitent (it takes half again as much) and tears off a ball.
 */
public class MountainBreach implements ConsoleEvent {
    enum Phase {ESCAPE, ROAM, DOWN, HOME, DONE}

    /** Animation lengths and the tick each attack lands (20 ticks a second, from tools/mountain_anims.py). */
    static final int BITE_LEN = 16, BITE_HIT = 7, ROAR_LEN = 52, ROAR_HIT = 10, SLAM_LEN = 24, SLAM_HIT = 12, SWEEP_LEN = 27, SWEEP_HIT = 16,
            VOMIT_LEN = 44, VOMIT_FROM = 14, VOMIT_TO = 32, GROW_LEN = 28, SHRINK_LEN = 20, DOWN_LEN = 40;
    /** Remains it smells from this far; things it goes for from this far. */
    static final double SMELL = 24, HUNT = 20;
    static final double[] SPEED = {0.3, 0.3, 0.25, 0.2};
    static final java.util.Set<MountainBreach> ACTIVE = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** Tours: log as it goes; an attack to make next (an anim id), and a dawn to reach now. */
    public static boolean LOG;
    public static int forceAttack = -1;

    final WorkConsoleBlockEntity console;
    final ServerLevel level;
    final int[] turn;
    final BlockPos corner;
    final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Mountain of Smiling Bodies"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6));
    Mountain m;
    Phase phase = Phase.ESCAPE;
    int t, phaseT, stuck, eaten, roamAt;
    /** The animation playing (an attack, eating, growing; -1 walking) and its tick. */
    int act = -1, actT;
    /** Which way it faces while it acts (held, so nothing turns it mid-attack). */
    float actYaw;
    LivingEntity actTarget;
    Remains meal;
    Vec3 roamGoal, lastPos = Vec3.ZERO;
    long dawn;
    boolean penitent, over;
    /** What became of it (tours): "suppressed", "dawn", "stopped". */
    public String outcome = "";
    public final List<String> attacks = new ArrayList<>();

    public MountainBreach(WorkConsoleBlockEntity console, ServerLevel level) {
        this.console = console;
        this.level = level;
        this.turn = LCorpRuinsPiece.ruinTurn(console.ruinA(), console.ruinB());
        this.corner = console.ruinA();
    }

    /** Breaches loose in the ruin with this corner (its consoles' ruinA), in this level. */
    public static List<MountainBreach> active(ServerLevel level, BlockPos ruinA) {
        List<MountainBreach> out = new ArrayList<>();
        if (ruinA == null) return out;
        for (MountainBreach b : ACTIVE) if (!b.over && b.level == level && ruinA.equals(b.console.ruinA())) out.add(b);
        return out;
    }

    /** A local floor spot (x, z) in the world, at standing height. */
    BlockPos world(int lx, int lz) {
        return new BlockPos(corner.getX() + turn[0] * (lx - 1) + turn[1] * lz, corner.getY(), corner.getZ() + turn[2] * (lx - 1) + turn[3] * lz);
    }

    void log(String s, Object... a) {
        if (LOG) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("TOUR mountain breach: " + s, a);
    }

    // ------------------------------------------------------------------ start, window

    /** Starts it: it grows its first ball in the pit. False if it isn't in a ruin. */
    public boolean start() {
        if (turn == null) return false;
        List<Mountain> there = level.getEntitiesOfClass(Mountain.class, console.cell());
        m = there.isEmpty() ? ModEntities.MOUNTAIN.get().create(level) : there.get(0);
        if (m == null) return false;
        if (there.isEmpty()) {
            Vec3 h = Vec3.atBottomCenterOf(console.home());
            m.moveTo(h.x, h.y, h.z, 0, 0);
            level.addFreshEntity(m);
        }
        m.breach = this;
        setLevel(1, true);
        m.setAnim(Mountain.GROW);
        long day = level.getDayTime();
        dawn = (day / 24000 + 1) * 24000;
        ACTIVE.add(this);
        for (ServerPlayer sp : MountainProfile.inRuin(level, console))
            sp.displayClientMessage(Component.literal("Qliphoth meltdown: the Mountain of Smiling Bodies has breached. It is hungry.").withStyle(ChatFormatting.RED), true);
        level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_GROW.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
        log("started at {} (dawn at {})", m.blockPosition(), dawn);
        scatterRemains();
        return true;
    }

    /**
     * The facility it breaks into is never clean: 3 to 5 heaps of remains lie about the ruin's open floor (halls and rooms,
     * apart from each other) for it to hunt from the start, so it can grow without anyone dying first.
     */
    void scatterRemains() {
        int want = 3 + level.random.nextInt(3), placed = 0;
        List<BlockPos> got = new ArrayList<>();
        for (int tries = 0; tries < 200 && placed < want; tries++) {
            BlockPos p = world(2 + level.random.nextInt(LCorpRuinsPiece.UNIT_FRONT - 3), 1 + level.random.nextInt(34));
            if (!level.isLoaded(p) || !level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                    || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) continue;
            if (got.stream().anyMatch(o -> o.distSqr(p) < 36)) continue;
            Remains r = ModEntities.REMAINS.get().create(level);
            if (r == null) return;
            r.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            level.addFreshEntity(r);
            got.add(p);
            placed++;
        }
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Mountain breach: {} heaps of remains about the ruin at {}", placed, got);
    }

    /**
     * The observation window over its pit (local x UNIT_FRONT, y 1-4, z MOUNTAIN_Z - 2 .. + 3): smashed while it's out, the frame's
     * bars left across the hole (so it doesn't wander back in); whole again when it's home.
     */
    void window(boolean whole) {
        int c = LCorpRuinsPiece.MOUNTAIN_Z;
        for (int z = c - 2; z <= c + 3; z++) for (int y = 0; y < 4; y++) {
            BlockPos b = world(LCorpRuinsPiece.UNIT_FRONT, z).above(y);
            if (!level.isLoaded(b)) continue;
            var s = level.getBlockState(b);
            if (whole && (s.isAir() || s.is(Blocks.IRON_BARS))) level.setBlock(b, LCorpBlocks.OBSERVATION_WINDOW.get().defaultBlockState(), 3);
            else if (!whole && s.is(LCorpBlocks.OBSERVATION_WINDOW.get())) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.1);
                level.setBlock(b, Blocks.IRON_BARS.defaultBlockState(), 3);
            }
        }
        if (!whole) level.playSound(null, world(LCorpRuinsPiece.UNIT_FRONT, c), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 3.0f, 0.6f);
    }

    /** Its size: the mesh and box, health (full when growing), speed. */
    void setLevel(int lv, boolean heal) {
        m.setBalls(lv);
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(maxHp(lv));
        if (heal) m.setHealth(m.getMaxHealth());
        else m.setHealth(Math.min(m.getHealth(), m.getMaxHealth()));
        var sp = m.getAttribute(Attributes.MOVEMENT_SPEED);
        if (sp != null) sp.setBaseValue(SPEED[lv]);
        bar.setName(Component.literal("Mountain of Smiling Bodies  " + "●".repeat(lv)));
    }

    /** Its health at each size: the config's, twice that, four times (Minecraft holds a creature to 1024 at most). */
    static float maxHp(int lv) {
        return (float) Math.min(1024, Config.MOUNTAIN_HEALTH.get() * (lv <= 1 ? 1 : lv == 2 ? 2 : 4));
    }

    // ------------------------------------------------------------------ the tick

    @Override
    public boolean tick() {
        if (over) return false;
        if (m == null || !m.isAlive()) {
            // killed outright by something that gets past its guard (an execution, /kill): still a suppression, still pays
            boolean killed = m != null && (m.isDeadOrDying() || m.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.KILLED) && phase != Phase.HOME;
            if (killed) suppressAt(m.position());
            end(killed ? "suppressed" : "stopped");
            return false;
        }
        if (com.slop.projectminecraft.apocalypse.Stasis.held(m)) {     // held still: so's the breach
            m.still();
            bar.setProgress(Mth.clamp(m.getHealth() / m.getMaxHealth(), 0, 1));
            return true;
        }
        t++;
        phaseT++;
        bar.setProgress(Mth.clamp(m.getHealth() / m.getMaxHealth(), 0, 1));
        if (t % 20 == 0) {
            for (ServerPlayer sp : MountainProfile.inRuin(level, console)) bar.addPlayer(sp);
            for (ServerPlayer sp : new ArrayList<>(bar.getPlayers())) if (sp.level() != level || sp.distanceTo(m) > 96) bar.removePlayer(sp);
        }
        if (phase == Phase.ESCAPE && level.getDayTime() >= dawn) {
            end("dawn");
            return false;
        }
        if (phase != Phase.DOWN && phase != Phase.HOME && level.getDayTime() >= dawn) {
            phase = Phase.HOME;
            phaseT = 0;
            act = -1;
            for (ServerPlayer sp : MountainProfile.inRuin(level, console))
                sp.displayClientMessage(Component.literal("Dawn. The Mountain of Smiling Bodies crawls back to its pit.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
            log("dawn: going home");
        }
        switch (phase) {
            case ESCAPE -> escape();
            case ROAM -> roam();
            case DOWN -> down();
            case HOME -> home();
            default -> {
            }
        }
        return !over;
    }

    /** It grows its first ball in the pit, then leaps out through the window into the corridor. */
    void escape() {
        if (phaseT % 6 == 0) level.sendParticles(new DustParticleOptions(new Vector3f(0.55f, 0.05f, 0.08f), 1.6f), m.getX(), m.getY() + 1.5, m.getZ(), 10, 1.2, 1.0, 1.2, 0);
        if (phaseT < GROW_LEN + 6) return;
        window(false);
        Vec3 out = Vec3.atBottomCenterOf(world(LCorpRuinsPiece.HALL_X, LCorpRuinsPiece.MOUNTAIN_Z));
        // down the corridor, toward the rest of the ruin
        m.moveTo(out.x, out.y, out.z, yawTo(out, Vec3.atBottomCenterOf(world(LCorpRuinsPiece.HALL_X, LCorpRuinsPiece.MOUNTAIN_Z - 10))), 0);
        m.setYBodyRot(m.getYRot());
        level.sendParticles(ParticleTypes.EXPLOSION, out.x, out.y + 1.5, out.z, 3, 1, 1, 1, 0);
        level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_SLAM.get(), SoundSource.HOSTILE, 2.5f, 1.1f);
        level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_ROAR.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
        m.setAnim(Mountain.WALK);
        phase = Phase.ROAM;
        phaseT = 0;
        lastPos = m.position();
        log("out of its pit at {}", m.blockPosition());
    }

    static float yawTo(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    void roam() {
        if (act >= 0) {
            acting();
            return;
        }
        // something to eat right by its mouth
        Remains near = nearestRemains(SMELL);
        if (near != null && mouthDist(near.position()) < 2.0) {
            startAct(Mountain.BITE, null);
            meal = near;
            return;
        }
        LivingEntity target = target();
        if (forceAttack >= 0 && target != null) {
            startAct(forceAttack, target);
            forceAttack = -1;
            return;
        }
        if (target != null && t % 5 == 0 && canAttack(target)) {
            int lv = m.balls();
            // the tower (vomit) and the tail slam rear up 8 blocks: under a low ceiling (the corridors) it slams instead
            boolean room = headroom() >= TALL;
            int a = lv <= 1 ? Mountain.BITE : lv == 2 ? Mountain.ROAR : room && level.random.nextFloat() < 0.3f && inLine(target, 24, 0.35) ? Mountain.VOMIT
                    : room && forward(target) < 0 ? Mountain.SWEEP : Mountain.SLAM;
            if (lv < 3 || a == Mountain.VOMIT || m.distanceTo(target) <= 7) {
                startAct(a, target);
                return;
            }
        }
        // where it's headed: the nearest remains, else what it hunts, else somewhere in the ruin
        Vec3 g;
        if (near != null) g = near.position();
        else if (target != null) g = target.position();
        else {
            if (roamGoal == null || m.position().distanceToSqr(roamGoal) < 4 || t >= roamAt) {
                int[] r = ROAM[level.random.nextInt(ROAM.length)];
                roamGoal = Vec3.atBottomCenterOf(world(r[0], r[1]));
                roamAt = t + 300;
            }
            g = roamGoal;
        }
        if (m.anim() != Mountain.WALK) m.setAnim(Mountain.WALK);
        if (t % 10 == 0) {
            if (!m.getNavigation().moveTo(g.x, g.y, g.z, 1.0)) m.getMoveControl().setWantedPosition(g.x, g.y, g.z, 1.0);
            if (m.position().distanceToSqr(lastPos) < 0.04) stuck++;
            else stuck = 0;
            lastPos = m.position();
            if (stuck >= 6) {
                m.getMoveControl().setWantedPosition(g.x, g.y, g.z, 1.0);
                if (stuck == 6) log("stuck at {} heading for {}", m.blockPosition(), BlockPos.containing(g));
                if (stuck >= 20) roamGoal = null;
            }
        }
        if (t % 9 == 0 && m.getDeltaMovement().horizontalDistanceSqr() > 1e-4)
            level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_STEP.get(), SoundSource.HOSTILE, 1.2f, 0.9f + level.random.nextFloat() * 0.2f);
        if (t % 140 == 70) level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_MURMUR.get(), SoundSource.HOSTILE, 1.6f, 0.9f);
    }

    /** Blocks of headroom the tower and the tail slam need. */
    static final int TALL = 7;

    /** Clear blocks above it (up to {@link #TALL}). */
    int headroom() {
        BlockPos b = m.blockPosition();
        for (int y = 0; y < TALL; y++) if (!level.getBlockState(b.above(y)).getCollisionShape(level, b.above(y)).isEmpty()) return y;
        return TALL;
    }

    /** Spots it roams between when it smells nothing (local x, z): the corridor, the main room's corners, by the tank. */
    static final int[][] ROAM = {{LCorpRuinsPiece.HALL_X, 50}, {LCorpRuinsPiece.HALL_X, 38}, {LCorpRuinsPiece.HALL_X, 24}, {LCorpRuinsPiece.HALL_X, 8}, {31, 25},
            {16, 25}, {16, 10}, {31, 10}, {24, 23}};

    /** Remains in its ruin within reach (nearest). */
    Remains nearestRemains(double r) {
        AABB ruin = MountainProfile.ruinBox(console);
        Remains best = null;
        double bd = r * r;
        for (Remains e : level.getEntitiesOfClass(Remains.class, m.getBoundingBox().inflate(r))) {
            if (!ruin.contains(e.position())) continue;
            double d = e.distanceToSqr(m);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    /** What it goes for: the nearest player it can see within reach, else the nearest other creature (not another abnormality). */
    LivingEntity target() {
        AABB ruin = MountainProfile.ruinBox(console);
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(HUNT))) {
            if (!prey(e) || !ruin.contains(e.position())) continue;
            double d = e.distanceToSqr(m) * (e instanceof ServerPlayer ? 0.5 : 1);
            if (d < bd && m.hasLineOfSight(e)) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    boolean prey(LivingEntity e) {
        if (e == m || !e.isAlive() || e instanceof net.minecraft.world.entity.decoration.ArmorStand) return false;
        if (e instanceof ServerPlayer p) return !p.isSpectator() && !p.isCreative();
        return !e.getClass().getName().contains(".abno.");
    }

    // ------------------------------------------------------------------ where things are, relative to it

    Vec3 fwd() {
        float a = (float) Math.toRadians(m.getYRot());
        return new Vec3(-Mth.sin(a), 0, Mth.cos(a));
    }

    /** How far ahead (+) or behind (-) of its centre something is. */
    double forward(LivingEntity e) {
        return e.position().subtract(m.position()).dot(fwd());
    }

    double side(Vec3 p) {
        Vec3 f = fwd(), d = p.subtract(m.position());
        return Math.abs(d.x * f.z - d.z * f.x);
    }

    /** From its mouth (the front of its front ball) to a spot. */
    double mouthDist(Vec3 p) {
        Vec3 mouth = m.position().add(fwd().scale(1.6));
        return Math.hypot(p.x - mouth.x, p.z - mouth.z);
    }

    /** Within this far ahead, inside a narrow cone (cos of its half-angle as 1 - k). */
    boolean inLine(LivingEntity e, double range, double k) {
        Vec3 d = e.position().subtract(m.position());
        double len = Math.hypot(d.x, d.z);
        if (len > range || len < 0.5) return len <= 0.5;
        Vec3 f = fwd();
        return (d.x * f.x + d.z * f.z) / len > 1 - k;
    }

    /** Close enough to attack (each size its own reach). */
    boolean canAttack(LivingEntity e) {
        double d = e.position().distanceTo(m.position()) - m.getBbWidth() / 2 - e.getBbWidth() / 2;
        return switch (m.balls()) {
            case 1 -> d <= 2.5 && Math.abs(Mth.wrapDegrees(yawTo(m.position(), e.position()) - m.getYRot())) < 60;
            case 2 -> d <= 12 && m.hasLineOfSight(e);
            default -> d <= 7 || inLine(e, 22, 0.08) && m.hasLineOfSight(e);
        };
    }

    // ------------------------------------------------------------------ acting: attacks, eating, growing, shrinking

    void startAct(int anim, LivingEntity target) {
        act = anim;
        actT = 0;
        actTarget = target;
        m.getNavigation().stop();
        // it turns to face what it attacks; not for the tail slam, which is for what's already behind it
        if (target != null && anim != Mountain.SWEEP) face(target.position());
        actYaw = m.getYRot();
        m.setAnim(anim);
        String name = Mountain.ANIMS[anim];
        if (anim != Mountain.GROW && anim != Mountain.SHRINK && !(anim == Mountain.BITE && target == null)) attacks.add(name);
        switch (anim) {
            case Mountain.ROAR -> level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_ROAR.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
            case Mountain.VOMIT -> level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_VOMIT.get(), SoundSource.HOSTILE, 2.5f, 1.0f);
            case Mountain.SLAM, Mountain.SWEEP -> level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_MURMUR.get(), SoundSource.HOSTILE, 2.0f, 0.8f);
            default -> {
            }
        }
        log("{} at {} (level {}, hp {})", target == null ? name + " (eat)" : name, target == null ? "-" : target.getType().getDescriptionId(), m.balls(), (int) m.getHealth());
    }

    void face(Vec3 p) {
        float y = yawTo(m.position(), p);
        m.setYRot(y);
        m.setYBodyRot(y);
        m.setYHeadRot(y);
    }

    void acting() {
        actT++;
        m.setDeltaMovement(0, m.getDeltaMovement().y, 0);
        if (act != Mountain.GROW && act != Mountain.SHRINK) {
            m.setYRot(actYaw);
            m.setYBodyRot(actYaw);
            m.setYHeadRot(actYaw);
        }
        switch (act) {
            case Mountain.BITE -> {
                if (actT == BITE_HIT) {
                    if (meal != null) eat();
                    else hitWhere(Mountain.BITE, Config.MOUNTAIN_BITE.get().floatValue(), false, e -> mouthDist(e.position()) < 2.6 + e.getBbWidth() / 2 && forward(e) > -0.5);
                    level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_BITE.get(), SoundSource.HOSTILE, 1.8f, 1.0f);
                }
                if (actT >= BITE_LEN + 4) actDone();
            }
            case Mountain.ROAR -> {
                if (actT >= ROAR_HIT && actT <= ROAR_HIT + 30 && actT % 5 == 0) roarRing((actT - ROAR_HIT) / 30.0);
                if (actT == ROAR_HIT)
                    hitWhere(Mountain.ROAR, Config.MOUNTAIN_ROAR.get().floatValue(), true, e -> e.distanceTo(m) <= 14 && m.hasLineOfSight(e));
                if (actT >= ROAR_LEN + 10) actDone();
            }
            case Mountain.SLAM -> {
                if (actT == SLAM_HIT) {
                    Vec3 p = m.position().add(fwd().scale(4));
                    quake(p);
                    hitWhere(Mountain.SLAM, Config.MOUNTAIN_SLAM.get().floatValue(), true, e -> forward(e) >= -2 && forward(e) <= 10 && side(e.position()) <= 3.5);
                }
                if (actT >= SLAM_LEN + 12) actDone();
            }
            case Mountain.SWEEP -> {
                if (actT == SWEEP_HIT) {
                    Vec3 p = m.position().add(fwd().scale(-6));
                    quake(p);
                    hitWhere(Mountain.SWEEP, Config.MOUNTAIN_SLAM.get().floatValue(), true, e -> forward(e) >= -10 && forward(e) <= 2 && side(e.position()) <= 4);
                }
                if (actT >= SWEEP_LEN + 12) actDone();
            }
            case Mountain.VOMIT -> {
                if (actT >= VOMIT_FROM && actT <= VOMIT_TO) {
                    acid();
                    if ((actT - VOMIT_FROM) % 3 == 0)
                        hitWhere(Mountain.VOMIT, Config.MOUNTAIN_VOMIT.get().floatValue() / 7f, true, e -> inLine(e, 24, 0.06) || e.distanceTo(m) < 3.5 && forward(e) > 0);
                }
                if (actT >= VOMIT_LEN + 12) actDone();
            }
            case Mountain.GROW -> {
                if (actT % 4 == 0) blood(m.position().add(fwd().scale(-3)).add(0, 2, 0), 20);
                if (actT >= GROW_LEN + 4) actDone();
            }
            case Mountain.SHRINK -> {
                if (actT >= SHRINK_LEN + 4) actDone();
            }
            default -> actDone();
        }
    }

    void actDone() {
        act = -1;
        actTarget = null;
        meal = null;
        m.setAnim(Mountain.WALK);
    }

    /** Hits everything around it that {@code where} picks (its prey): Black withers, Red tears; what it kills, it eats. */
    void hitWhere(int anim, float dmg, boolean black, java.util.function.Predicate<LivingEntity> where) {
        int n = 0, kills = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(26, 4, 26))) {
            if (!prey(e) || !where.test(e)) continue;
            DamageSource src = black ? new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.WITHER), m)
                    : level.damageSources().mobAttack(m);
            e.invulnerableTime = 0;
            if (e.hurt(src, dmg)) n++;
            if (anim == Mountain.VOMIT) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                e.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
            }
            if (anim == Mountain.ROAR) e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
            if (e.isDeadOrDying() && anim != Mountain.ROAR && anim != Mountain.VOMIT) {
                kills++;
                blood(e.position().add(0, 0.6, 0), 40);
            }
        }
        if (n > 0 || LOG) log("{} hit {} things for {} each, ate {}", Mountain.ANIMS[anim], n, dmg, kills);
        if (n == 0 && LOG)
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(14)))
                if (prey(e)) log("  missed {}: {} ahead, {} aside", e.getType().getDescriptionId(), String.format("%.1f", forward(e)), String.format("%.1f", side(e.position())));
        for (int k = 0; k < kills; k++) ate("its kill");
    }

    /** Eats the remains in front of it. */
    void eat() {
        if (meal == null || !meal.isAlive()) return;
        blood(meal.position().add(0, 0.3, 0), 50);
        level.playSound(null, meal.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_EAT.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
        meal.discard();
        ate("remains");
    }

    /** One more eaten: every third makes it grow (up to three balls). */
    void ate(String what) {
        eaten++;
        log("ate {} ({} toward the next ball)", what, eaten % 3 == 0 ? 3 : eaten % 3);
        if (eaten % 3 == 0 && m.balls() < 3) grow();
    }

    void grow() {
        if (over || phase != Phase.ROAM) return;
        int lv = m.balls() + 1;
        setLevel(lv, true);
        act = Mountain.GROW;
        actT = 0;
        m.setAnim(Mountain.GROW);
        level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_GROW.get(), SoundSource.HOSTILE, 3.0f, 0.9f);
        for (ServerPlayer sp : MountainProfile.inRuin(level, console))
            sp.displayClientMessage(Component.literal("The Mountain of Smiling Bodies grows. " + (lv == 2 ? "A second" : "A third") + " body joins it.").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
        log("grew to level {} (hp {})", lv, (int) m.getHealth());
    }

    /** It loses its last ball: the count starts over. */
    void shrink(String why) {
        int lv = m.balls() - 1;
        setLevel(lv, false);
        eaten = 0;
        act = Mountain.SHRINK;
        actT = 0;
        m.setAnim(Mountain.SHRINK);
        blood(m.position().add(fwd().scale(-3)).add(0, 1.5, 0), 80);
        level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_SHRINK.get(), SoundSource.HOSTILE, 3.0f, 0.9f);
        for (ServerPlayer sp : MountainProfile.inRuin(level, console))
            sp.displayClientMessage(Component.literal("A body tears loose from the Mountain of Smiling Bodies.").withStyle(ChatFormatting.GOLD), true);
        log("shrank to level {} ({}), hp {}", lv, why, (int) m.getHealth());
    }

    /** Hurt: under the level below's health, it loses a ball. */
    void hurt(DamageSource src) {
        int lv = m.balls();
        if (lv >= 2 && m.getHealth() < maxHp(lv - 1)) shrink("hurt");
    }

    /** Hurt to its last: at one ball it collapses. */
    void atLast() {
        if (phase == Phase.DOWN || over || m.getHealth() > 1.5f) return;
        if (m.balls() >= 2) {
            shrink("hurt");
            return;
        }
        phase = Phase.DOWN;
        phaseT = 0;
        act = -1;
        m.getNavigation().stop();
        m.setAnim(Mountain.DOWN);
        level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_ROAR.get(), SoundSource.HOSTILE, 3.0f, 0.7f);
        log("down");
    }

    boolean invulnerable() {
        return phase == Phase.DOWN || phase == Phase.ESCAPE || phase == Phase.HOME;
    }

    float damageFactor() {
        return penitent ? 1.5f : 1f;
    }

    // ------------------------------------------------------------------ effects

    void blood(Vec3 p, int n) {
        level.sendParticles(new DustParticleOptions(new Vector3f(0.6f, 0.04f, 0.07f), 1.8f), p.x, p.y, p.z, n, 0.6, 0.5, 0.6, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), p.x, p.y, p.z, n / 3, 0.5, 0.4, 0.5, 0.1);
    }

    void quake(Vec3 p) {
        level.sendParticles(ParticleTypes.EXPLOSION, p.x, p.y + 0.5, p.z, 2, 1.2, 0.2, 1.2, 0);
        var below = level.getBlockState(BlockPos.containing(p).below());
        if (!below.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), p.x, p.y + 0.2, p.z, 80, 2.0, 0.2, 2.0, 0.2);
        level.playSound(null, BlockPos.containing(p), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_SLAM.get(), SoundSource.HOSTILE, 2.5f, 1.0f);
        for (ServerPlayer sp : level.players())
            if (sp.distanceToSqr(p) < 20 * 20)
                shake(sp, (float) (1.0 - Math.sqrt(sp.distanceToSqr(p)) / 20.0) * 0.8f);
    }

    public static void shake(ServerPlayer sp, float amount) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, com.slop.projectminecraft.network.FxPayload.at(com.slop.projectminecraft.network.FxPayload.SHAKE, sp.position())
                .to(new Vec3(amount, 0, 0)));
    }

    /** The roar's wave: a ring of dark, bloody breath rolling out from it. */
    void roarRing(double f) {
        double r = 2 + f * 12;
        var dark = new DustParticleOptions(new Vector3f(0.22f, 0.02f, 0.04f), 3.0f);
        var red = new DustParticleOptions(new Vector3f(0.6f, 0.05f, 0.08f), 2.0f);
        for (int k = 0; k < 48; k++) {
            double a = k * Math.PI * 2 / 48;
            double x = m.getX() + Math.cos(a) * r, z = m.getZ() + Math.sin(a) * r;
            level.sendParticles(k % 3 == 0 ? red : dark, x, m.getY() + 1.0 + level.random.nextDouble() * 1.5, z, 2, 0.15, 0.3, 0.15, 0);
        }
        if (f == 0) level.sendParticles(ParticleTypes.LARGE_SMOKE, m.getX(), m.getY() + 2.5, m.getZ(), 30, 1.0, 0.6, 1.0, 0.08);
        if (f == 0)
            for (ServerPlayer sp : level.players()) if (sp.distanceToSqr(m) < 16 * 16) shake(sp, 0.6f);
    }

    void acid() {
        Vec3 f = fwd(), o = m.position().add(f.scale(1.4)).add(0, 3.6, 0);
        var green = new DustParticleOptions(new Vector3f(0.55f, 0.78f, 0.12f), 2.0f);
        for (int k = 0; k < 10; k++) {
            double d = level.random.nextDouble() * 22;
            Vec3 p = o.add(f.scale(d)).add(0, -Math.min(3.4, d * 0.25), 0);
            level.sendParticles(green, p.x, p.y, p.z, 2, 0.3, 0.2, 0.3, 0);
        }
        level.sendParticles(ParticleTypes.SNEEZE, o.x, o.y, o.z, 8, 0.2, 0.2, 0.2, 0.15);
    }

    // ------------------------------------------------------------------ the end

    void down() {
        m.setDeltaMovement(0, m.getDeltaMovement().y, 0);
        if (phaseT % 5 == 0) blood(m.position().add(0, 1, 0), 15);
        if (phaseT < DOWN_LEN + 20) return;
        suppress();
    }

    /** Suppressed: it collapses into a heap, the suppression pays PE, and it reforms in its pit. */
    void suppress() {
        suppressAt(m.position());
        end("suppressed");
    }

    /** Its collapse at {@code c}: blood, the sound, its drops, the PE. */
    void suppressAt(Vec3 c) {
        blood(c.add(0, 1, 0), 120);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1, c.z, 40, 1, 0.8, 1, 0.02);
        level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_COLLAPSE.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
        // dropped clear of its body (inside the collapsing heap they were out of sight), tossed toward whoever is nearest, and said
        ServerPlayer near = null;
        for (ServerPlayer sp : MountainProfile.inRuin(level, console)) if (near == null || sp.distanceToSqr(c) < near.distanceToSqr(c)) near = sp;
        Vec3 dir = near == null ? Vec3.ZERO : near.position().subtract(c).multiply(1, 0, 1);
        dir = dir.lengthSqr() < 1e-4 ? Vec3.ZERO : dir.normalize();
        Vec3 out = near == null ? c : c.add(dir.scale(Math.min(m.getBbWidth() / 2 + 1.0, Math.sqrt(near.distanceToSqr(c)))));
        var drops = MountainProfile.suppressDrops(level, out, dir);
        StringBuilder said = new StringBuilder();
        for (var st : drops) said.append(said.length() == 0 ? "" : ", ").append(st.getCount()).append("x ").append(st.getHoverName().getString());
        for (ServerPlayer sp : MountainProfile.inRuin(level, console))
            sp.sendSystemMessage(Component.literal("The Mountain of Smiling Bodies leaves behind: " + said).withStyle(ChatFormatting.GOLD));
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Mountain suppressed at {}: dropped {} at {}", BlockPos.containing(c).toShortString(), said, BlockPos.containing(out).toShortString());
        int pe = Config.MOUNTAIN_SUPPRESS_PE.get();
        Enkephalin.get(level).add(level.getServer(), pe);
        Enkephalin.get(level).markBeaten(console.abno());
        for (ServerPlayer sp : MountainProfile.inRuin(level, console))
            sp.displayClientMessage(Component.literal("The Mountain of Smiling Bodies collapses into a heap of bodies. It reforms in its pit.  +" + pe + " PE").withStyle(ChatFormatting.GREEN), true);
        log("suppressed: +{} PE", pe);
    }

    /** Dawn: it heads for its window and drops back into its pit. */
    void home() {
        if (act >= 0 && actT < 60) {
            acting();
            return;
        }
        Vec3 g = Vec3.atBottomCenterOf(world(LCorpRuinsPiece.HALL_X, LCorpRuinsPiece.MOUNTAIN_Z));
        if (m.anim() != Mountain.WALK) m.setAnim(Mountain.WALK);
        if (phaseT % 10 == 0 && !m.getNavigation().moveTo(g.x, g.y, g.z, 1.0)) m.getMoveControl().setWantedPosition(g.x, g.y, g.z, 1.0);
        if (m.position().distanceToSqr(g) < 4 || phaseT > 20 * 40) {
            log("home at dawn after {} s", phaseT / 20);
            end("dawn");
        }
    }

    /** One Sin heard a confession: it is penitent (takes half again as much) and a body tears off it. */
    public void confessed() {
        if (over) return;
        penitent = true;
        Vec3 c = m.position();
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 2, c.z, 60, 1.0, 1.2, 1.0, 0.05);
        for (ServerPlayer sp : MountainProfile.inRuin(level, console))
            sp.displayClientMessage(Component.literal("The smiles falter. The Mountain of Smiling Bodies is laid bare by the confession.").withStyle(ChatFormatting.GOLD), true);
        if (m.balls() >= 2 && phase == Phase.ROAM) shrink("confession");
        log("confessed: penitent, level {}", m.balls());
    }

    /** Tours: one more eaten, as if it ate remains. */
    public void tourAte() {
        ate("tour");
    }

    public Mountain mountain() {
        return m;
    }

    public int eaten() {
        return eaten;
    }

    public String phaseName() {
        return phase.name();
    }

    /** It's over: the bar gone, the window whole, it back in its pit curled up, the counter full. */
    void end(String how) {
        if (over) return;
        // always logged: how a breach ended is what tells a missing drop apart from a breach that never got suppressed
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Mountain breach ended: {} (mountain {}, phase {}, {} s)", how,
                m == null ? "none" : m.isAlive() ? "alive" : "gone: " + m.getRemovalReason(), phase, t / 20);
        over = true;
        outcome = how;
        phase = Phase.DONE;
        bar.removeAllPlayers();
        window(true);
        if (m != null && m.isAlive()) home(m, console);
        console.resetQliphoth();
    }

    static void home(Mountain m, WorkConsoleBlockEntity console) {
        float yaw = MountainProfile.facing(console).toYRot();
        Vec3 h = Vec3.atBottomCenterOf(console.home());
        m.breach = null;
        m.getNavigation().stop();
        m.setBalls(0);
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(300);
        m.moveTo(h.x, h.y, h.z, yaw, 0);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        m.setDeltaMovement(Vec3.ZERO);
        m.setHealth(m.getMaxHealth());
        m.removeAllEffects();
        m.setAnim(Mountain.IDLE);
    }

    @Override
    public void stop() {
        if (over) return;
        end("stopped");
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
        if (m != null) tag.putUUID("Mountain", m.getUUID());
        return tag;
    }

    /** A breach saved when the world closed: it's back in its pit, the window whole (the breach doesn't pick up again). */
    static void tidy(WorkConsoleBlockEntity console, ServerLevel level, CompoundTag tag) {
        if (tag.hasUUID("Mountain") && level.getEntity(tag.getUUID("Mountain")) instanceof Mountain m) home(m, console);
        MountainBreach b = new MountainBreach(console, level);
        if (b.turn != null) b.window(true);
        console.resetQliphoth();
    }
}
