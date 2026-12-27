package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.network.AbnoBannerPayload;
import com.slop.projectminecraft.network.FellRainPayload;
import com.slop.projectminecraft.network.FellShotPayload;
import com.slop.projectminecraft.registry.ModDamageTypes;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Der Fluchschütze's fight (his Limbus Company kit, in real time).
 * <ul>
 * <li>Step into the ring round his mound and he turns: his name card, his bar. He keeps to his mound and fires.</li>
 * <li>Every shot shows a red aim line first; it follows you, then locks a moment before he fires (step off it). Blocks stop
 * his rounds (the sandbags are cover), except the heavy shots. Hits do full damage close in and less from far off.</li>
 * <li>Phase 1, his five shots picked by the field: Front Line Fire (a spread at the closest; Bleed), Rear Line Fire (a long
 * shot at the farthest), Punch Through (through its target into a bystander), Reload, Fire (quick; a crit fires again),
 * See Through Defenses (slow, heavy, through walls: hit him hard enough while he aims and he's paralysed, the clash).
 * Every shot builds his Poise (crit chance); a crit spends it.</li>
 * <li>Phase 2 (at 75%): Summon Targets. Old G Corp. soldiers climb out of the mud on his side, and he raises a shield with
 * five Targeting Settings. He marks (Stigmatized) one of his own soldiers when his next shot can kill it (his rounds are
 * Fatal to them: Target Readjustment Fire always kills one, Designated Target Fire hits it two and a half times as hard),
 * picking the one farthest from you, and the weakest of those; else the weakest of you and your pets. Designated Target
 * Fire always lands, through anything, and splashes; Target Readjustment Fire takes most of a fighter's life. He loses a
 * setting when you win a clash and when someone else kills his mark. His soldiers are his bullets: one killed by his hand
 * bursts, its rounds tearing into everyone near it (cover stops them), and over anyone too far off for that a circle opens
 * and rains rounds down; killing his mark also gives him Designated Execution (faster, harder) for a while. No settings
 * left: he's staggered, his shield breaks, he takes half again as much, then he marks again with fresh settings.</li>
 * <li>Paralysed or staggered, bring up his pendant (use him empty-handed): it may open (a loved one near makes it likelier),
 * and he fights half-hearted for the rest of the fight; or he hides it in his fist and his next shot crits.</li>
 * <li>Everyone gone a while: he heals and waits again. Beaten: he burns down, and stands again some days later.</li>
 * </ul>
 */
public final class FellFight {
    static final int IDLE = 0, INTRO = 1, READY = 2, AIM = 3, RECOVER = 4, PARALYZED = 5, STAGGERED = 6, SUMMON = 7, MARKING = 8;
    public static final int FRONT = 0, REAR = 1, PUNCH = 2, RELOAD = 3, SEE = 4, DESIGNATED = 5, READJUST = 6;
    static final String[] SHOTS = {"Front Line Fire", "Rear Line Fire", "Punch Through", "Reload, Fire", "See Through Defenses",
            "Designated Target Fire", "Target Readjustment Fire"};
    /** How long each shot is aimed (ticks); the line locks 8 ticks before it fires. */
    static final int[] AIM_TICKS = {28, 34, 30, 18, 50, 44, 64};
    static final int LOCK = 10, SETTINGS = 5;
    static final double RING = 24, LEASH = 48;
    /** Tours and tests: anything wearing this tag counts as someone fighting him. */
    public static final String TARGET_TAG = "projectminecraft.fell_target";

    final Fluchschutze f;
    int state = IDLE, shot = -1, poise, sinceHeavy, p2count, settings = SETTINGS;
    long until, fireAt, lockAt, lastFighter, executionUntil = -1, boltAt = -1;
    LivingEntity target, mark;
    Vec3 lock = Vec3.ZERO;
    float clash, shield;
    /** Tours: the next phase-1 shot, chosen (-1: his own pick). */
    int forced = -1;
    boolean chained, forceCrit, phase2, halfHearted, pendantOpened;
    /** The designated fire he'll aim at his current mark (chosen when he marks: an ally is marked only if it can kill it). */
    int markShot = DESIGNATED;
    /** Phase 2: his next shot is an ordinary one (after each designated fire). */
    boolean filler;
    long lastSummon;
    /** Circles raining rounds over the ones too far from a burst ally. */
    final List<Rain> rains = new ArrayList<>();
    static int rainIds;
    final Set<UUID> triedPendant = new HashSet<>();
    /** Hints already shown this fight. */
    final Set<String> seen = new HashSet<>();
    /** Who he marked last (he moves the mark on after each designated fire). */
    UUID lastMark;
    /** When each shot was last used (he leans toward the ones he hasn't fired lately). */
    final long[] lastUsed = new long[7];
    /** Fights with their bars up (so a player who dies or leaves loses the bars even if he's out of loaded range). */
    static final Set<FellFight> LIVE = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    final List<UUID> soldiers = new ArrayList<>();
    final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Der Fluchschütze"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
    final ServerBossEvent shieldBar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Shield"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS));
    final ServerBossEvent settingsBar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Targeting Settings"), BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.NOTCHED_10));

    FellFight(Fluchschutze f) {
        this.f = f;
        shieldBar.setVisible(false);
        settingsBar.setVisible(false);
    }

    // ------------------------------------------------------------------ who's here

    static boolean isFighter(LivingEntity e) {
        if (!e.isAlive()) return false;
        if (e instanceof Player p) return !p.isSpectator() && !p.isCreative();
        return e.getTags().contains(TARGET_TAG);
    }

    static boolean isPet(LivingEntity e) {
        return e.isAlive() && e instanceof OwnableEntity o && o.getOwnerUUID() != null;
    }

    AABB area(double r) {
        return new AABB(f.home()).inflate(r, 24, r);
    }

    List<LivingEntity> fighters(ServerLevel level, double r) {
        return level.getEntitiesOfClass(LivingEntity.class, area(r), e -> e != f && isFighter(e));
    }

    /** What he'll shoot at in phase 1: the fighters and their pets. */
    List<LivingEntity> shootable(ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, area(LEASH), e -> e != f && (isFighter(e) || isPet(e)));
    }

    /** What he may mark: the fighters, their pets and his own soldiers. */
    List<LivingEntity> markable(ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, area(LEASH), e -> e != f && (isFighter(e) || isPet(e) || (e instanceof GCorpSoldier s && s.isAlive())));
    }

    void tell(ServerLevel level, String msg, ChatFormatting color) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, area(64)))
            p.sendSystemMessage(Component.literal(msg).withStyle(color));
    }

    /** A line over the hotbar for everyone in the fight (replaces the last one: nothing piles up). */
    void hint(ServerLevel level, String msg) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, area(LEASH)))
            p.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.RED), true);
    }

    /** {@link #hint}, the first time only this fight. Returns whether it showed. */
    boolean hintOnce(ServerLevel level, String key, String msg) {
        if (!seen.add(key)) return false;
        hint(level, msg);
        return true;
    }

    void say(ServerLevel level, String line) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, area(64)))
            p.sendSystemMessage(Component.literal("Der Fluchschütze: ").withStyle(ChatFormatting.DARK_RED)
                    .append(Component.literal(line).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
    }

    void banner(ServerLevel level, String title, String sub, int color) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, area(64)))
            PacketDistributor.sendToPlayer(p, new AbnoBannerPayload(title, sub, color));
    }

    void sound(ServerLevel level, Vec3 at, SoundEvent s, float vol, float pitch) {
        level.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, vol, pitch);
    }

    // ------------------------------------------------------------------ the loop

    /** Ticks it's been held still (Stasis): its fight stands still with it. */
    private long held;

    long now(ServerLevel level) {
        return level.getGameTime() - held;
    }

    void tick(ServerLevel level) {
        if (com.slop.projectminecraft.apocalypse.Stasis.held(f)) {
            held++;
            if (f.tickCount % 10 == 0) bars(level);
            return;
        }
        long t = now(level);
        if (f.tickCount % 10 == 0) bars(level);
        boolean anyone = !fighters(level, LEASH).isEmpty();
        if (anyone) lastFighter = t;
        if (state == IDLE) {
            walkHome(0.7);
            if (f.tickCount % 10 == 0) {
                if (f.getHealth() < f.getMaxHealth() && t - lastFighter > 200) f.heal(4);
                if (!fighters(level, RING).isEmpty()) begin(level, t);
            }
            return;
        }
        if (t - lastFighter > 600) {
            reset(level);
            return;
        }
        soldiersTick(level);
        rainTick(level, t);
        if (mark != null && (!mark.isAlive() || mark.isRemoved() || mark.distanceToSqr(Vec3.atCenterOf(f.home())) > LEASH * LEASH)) {
            mark = null;
            f.setMark(null);
        }
        if (state != AIM) walkHome(phase2 ? 0.45 : 0.7);
        else f.getNavigation().stop();
        switch (state) {
            case INTRO -> {
                lookAtNearest(level);
                if (t >= until) state = READY;
            }
            case READY -> {
                lookAtNearest(level);
                if (!phase2 && f.getHealth() <= f.getMaxHealth() * 0.75f) {
                    phaseTwo(level, t);
                    return;
                }
                if (t >= until) next(level, t);
            }
            case AIM -> aimTick(level, t);
            case RECOVER, PARALYZED -> {
                if (state == RECOVER) lookAtNearest(level);
                if (t == boltAt) sound(level, f.position(), ModSounds.FELL_BOLT.get(), 1.2f, 1f);
                if (t >= until) {
                    if (state == PARALYZED) f.setBodyPose(Fluchschutze.POSE_IDLE);
                    state = READY;
                    until = t + (phase2 ? 16 : 15 + level.random.nextInt(15));
                }
            }
            case STAGGERED -> {
                if (t >= until) {
                    f.setBodyPose(Fluchschutze.POSE_IDLE);
                    settings = SETTINGS;
                    shield = Config.FELL_SHIELD.get().floatValue();
                    triedPendant.clear();
                    if (aliveSoldiers(level) < 2) {
                        summon(level, false);
                        sound(level, f.position(), ModSounds.FELL_SUMMON.get(), 3f, 1f);
                    }
                    state = READY;
                    until = t + 40;
                }
            }
            case SUMMON -> {
                if (t == until - 40) summon(level, true);
                if (t >= until) {
                    state = READY;
                    until = t + 10;
                }
            }
            case MARKING -> {
                if (mark != null) f.getLookControl().setLookAt(mark, 30, 30);
                if (t >= until) {
                    if (mark == null) {
                        state = READY;
                        until = t + 5;
                    } else startAim(level, t, markShot, mark);
                }
            }
            default -> {
            }
        }
    }

    void begin(ServerLevel level, long t) {
        state = INTRO;
        until = t + 60;
        lastFighter = t;
        banner(level, "Der Fluchschütze", "Fell Bullet", 0xFFB0202A);
        sound(level, f.position(), ModSounds.FELL_MARK.get(), 3f, 0.7f);
        say(level, "\"...Another one walks out into the smoke.\"");
    }

    void reset(ServerLevel level) {
        state = IDLE;
        f.clearAim();
        f.setBodyPose(Fluchschutze.POSE_IDLE);
        mark = null;
        f.setMark(null);
        phase2 = halfHearted = pendantOpened = forceCrit = chained = filler = false;
        for (Rain r : rains) r.send(level, 3);
        rains.clear();
        shield = 0;
        settings = SETTINGS;
        poise = p2count = sinceHeavy = 0;
        executionUntil = -1;
        triedPendant.clear();
        seen.clear();
        lastMark = null;
        crumbleSoldiers(level);
        f.setHealth(f.getMaxHealth());
        clearBars();
    }

    void walkHome(double speed) {
        Vec3 h = Vec3.atBottomCenterOf(f.home());
        if (f.position().distanceToSqr(h) > 9) {
            if (f.getNavigation().isDone()) f.getNavigation().moveTo(h.x, h.y, h.z, speed);
        } else f.getNavigation().stop();
    }

    void lookAtNearest(ServerLevel level) {
        LivingEntity n = nearest(level, shootable(level));
        if (n != null) f.getLookControl().setLookAt(n, 30, 30);
    }

    LivingEntity nearest(ServerLevel level, List<LivingEntity> l) {
        return l.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(f))).orElse(null);
    }

    // ------------------------------------------------------------------ picking a shot

    void next(ServerLevel level, long t) {
        if (phase2 && filler) filler = false;  // one ordinary shot between the designated fires (below)
        else if (phase2) {
            if (mark == null) {
                designate(level, t);
                return;
            }
            state = MARKING;
            until = t + 6;
            return;
        }
        List<LivingEntity> all = shootable(level);
        if (all.isEmpty()) return;
        all.sort(Comparator.comparingDouble(e -> e.distanceToSqr(f)));
        LivingEntity close = all.get(0), far = all.get(all.size() - 1);
        double dClose = close.distanceTo(f), dFar = far.distanceTo(f);
        List<int[]> pool = new ArrayList<>();  // {shot, weight}
        if (dClose <= 10) pool.add(new int[]{FRONT, 4});
        if (dFar >= 11) pool.add(new int[]{REAR, 3});
        // Punch Through: at someone with a bystander beside them, or someone hiding behind cover (it goes through)
        LivingEntity pair = null;
        for (LivingEntity e : all) if (bystander(level, e) != null || !f.hasLineOfSight(e)) pair = e;
        if (pair != null) pool.add(new int[]{PUNCH, pair != null && !f.hasLineOfSight(pair) ? 6 : 3});
        pool.add(new int[]{RELOAD, 2});
        // the ones he hasn't fired in a while come up more
        for (int[] a : pool) if (t - lastUsed[a[0]] > 600) a[1] += 3;
        int pick;
        if (forced >= 0) {
            pick = forced;
            forced = -1;
        } else if (sinceHeavy >= 4) pick = SEE;
        else {
            pool.add(new int[]{SEE, 1});
            int sum = pool.stream().mapToInt(a -> a[1]).sum(), r = level.random.nextInt(sum);
            pick = RELOAD;
            for (int[] a : pool) {
                if (r < a[1]) {
                    pick = a[0];
                    break;
                }
                r -= a[1];
            }
        }
        sinceHeavy = pick == SEE ? 0 : sinceHeavy + 1;
        LivingEntity at = switch (pick) {
            case FRONT -> close;
            case REAR -> far;
            case PUNCH -> pair;
            default -> all.get(level.random.nextInt(all.size()));
        };
        startAim(level, t, pick, at);
    }

    boolean execution(ServerLevel level) {
        return now(level) < executionUntil;
    }

    /** His rounds against his own soldiers (Limbus: Fatal). */
    static final float FATAL = 2.5f;

    float mult(ServerLevel level) {
        return Config.FELL_DAMAGE.get().floatValue() * (halfHearted ? 0.6f : 1) * (execution(level) ? 1.5f : 1);
    }

    /** Can {@code which} (no crit) kill {@code e}, one of his soldiers? */
    boolean kills(ServerLevel level, int which, LivingEntity e) {
        if (which == READJUST) return true;
        return e.getHealth() <= 14 * mult(level) * FATAL;
    }

    void startAim(ServerLevel level, long t, int which, LivingEntity at) {
        shot = which;
        target = at;
        clash = 0;
        int aim = which == RELOAD && chained ? 10 : AIM_TICKS[which];
        if (execution(level)) aim = (int) (aim * 0.6f);
        if (halfHearted) aim = (int) (aim * 1.3f);
        fireAt = t + aim;
        lockAt = fireAt - (which >= DESIGNATED ? 0 : LOCK);  // the designated fires never lock: they land wherever you go
        lock = at.getBoundingBox().getCenter();
        state = AIM;
        f.setBodyPose(Fluchschutze.POSE_AIM);
        f.setAim(at, lock, kindOf(which), false);
        lastUsed[which] = t;
        if (which == SEE || which >= DESIGNATED) {
            sound(level, f.position(), ModSounds.FELL_AIM.get(), 2.5f, which == READJUST ? 0.6f : 0.8f);
            hintOnce(level, SHOTS[which], SHOTS[which] + ": " + (which == SEE ? "goes through walls. Hit him hard while he aims to break it"
                    : which == READJUST ? "takes most of the mark's life. Hit him hard to break it" : "always finds the mark. Hit him hard to break it"));
        } else sound(level, f.position(), ModSounds.FELL_AIM.get(), 1.4f, 1.2f);
        if (which == PUNCH) hintOnce(level, "punch", "Punch Through: goes through cover, and on into whoever's beside you");
    }

    /** What the clients draw: 1 spread, 2 Designated Target Fire, 3 Target Readjustment Fire (the circle corridor), 4 See Through Defenses (the muzzle circles), 0 the rest. */
    static int kindOf(int shot) {
        return shot == FRONT ? 1 : shot == READJUST ? 3 : shot == SEE ? 4 : shot == DESIGNATED ? 2 : 0;
    }

    void aimTick(ServerLevel level, long t) {
        boolean locked = t >= lockAt;
        if (!locked && target != null && target.isAlive()) lock = target.getBoundingBox().getCenter();
        if (shot >= DESIGNATED && target != null && target.isAlive()) lock = target.getBoundingBox().getCenter();
        f.getLookControl().setLookAt(lock.x, lock.y, lock.z, 40, 40);
        faceLock();
        f.setAim(locked && shot < DESIGNATED ? null : target, lock, kindOf(shot), locked);
        if (t == lockAt && shot < DESIGNATED) sound(level, f.position(), ModSounds.FELL_AIM.get(), 1.2f, 1.8f);
        if (t >= fireAt) fire(level, t);
    }

    /** Square on to his aim, body and all (the rifle follows the body). */
    void faceLock() {
        double dx = lock.x - f.getX(), dz = lock.z - f.getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        float cur = f.getYRot();
        float to = cur + Mth.clamp(Mth.wrapDegrees(yaw - cur), -25, 25);
        f.setYRot(to);
        f.yBodyRot = to;
        f.yHeadRot = to;
    }

    // ------------------------------------------------------------------ firing

    float falloff(double d) {
        return (float) Mth.clamp(1 - (d - 8) / 40, 0.5, 1);
    }

    DamageSource src(ServerLevel level, boolean pierce) {
        return ModDamageTypes.source(level, pierce ? ModDamageTypes.FELL_BULLET_TRUE : ModDamageTypes.FELL_BULLET, f, f);
    }

    /** Where a round fired from {@code from} along {@code dir} stops, and what it hits first (null: nothing living). */
    Object[] ray(ServerLevel level, Vec3 from, Vec3 dir, double range, boolean throughWalls, Entity skip) {
        Vec3 end = from.add(dir.scale(range));
        if (!throughWalls) {
            BlockHitResult b = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, f));
            if (b.getType() != HitResult.Type.MISS) end = b.getLocation();
        }
        EntityHitResult e = ProjectileUtil.getEntityHitResult(level, f, from, end, new AABB(from, end).inflate(1),
                x -> x instanceof LivingEntity l && l.isAlive() && x != skip && !(x instanceof Player p && p.isSpectator()), 0.3f);
        if (e != null) return new Object[]{e.getLocation(), e.getEntity()};
        return new Object[]{end, null};
    }

    void hit(ServerLevel level, LivingEntity e, float dmg, boolean pierce) {
        e.invulnerableTime = 0;
        e.hurt(src(level, pierce), dmg);
    }

    void tracer(ServerLevel level, Vec3 a, Vec3 b, int kind) {
        FellShotPayload p = new FellShotPayload(a, b, (byte) kind);
        PacketDistributor.sendToPlayersNear(level, null, a.x, a.y, a.z, 128, p);
    }

    void fire(ServerLevel level, long t) {
        boolean crit = forceCrit || level.random.nextFloat() < Math.min(0.6f, poise * 0.05f);
        forceCrit = false;
        poise = crit ? Math.max(0, poise - 4) : poise + 1;
        float mult = Config.FELL_DAMAGE.get().floatValue() * (halfHearted ? 0.6f : 1) * (execution(level) ? 1.5f : 1);
        float critMult = crit ? (shot == REAR ? 1.6f : 1.5f) : 1;
        Vec3 from = f.muzzle(lock, 1);
        Vec3 dir = lock.subtract(from).normalize();
        f.fireAnim();
        sound(level, from, shot == FRONT ? ModSounds.FELL_SPREAD.get() : ModSounds.FELL_SHOT.get(), shot >= SEE ? 4f : 3f, shot >= SEE ? 0.8f : 1f);
        level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 6, 0.05, 0.05, 0.05, 0.02);
        if (crit) {
            level.sendParticles(ParticleTypes.CRIT, lock.x, lock.y, lock.z, 14, 0.3, 0.3, 0.3, 0.2);
        }
        switch (shot) {
            case FRONT -> {
                java.util.Set<LivingEntity> bled = new java.util.HashSet<>();
                for (int i = 0; i < 7; i++) {
                    Vec3 d = spreadDir(level, dir, 0.2);
                    Object[] r = ray(level, from, d, 18, false, null);
                    Vec3 end = (Vec3) r[0];
                    tracer(level, from, end, 1);
                    if (r[1] instanceof LivingEntity e) {
                        hit(level, e, 4 * mult * critMult * falloff(from.distanceTo(end)), false);
                        bled.add(e);
                    }
                }
                for (LivingEntity e : bled) Bleed.add(e, 2, Bleed.MAX, 300); // once per spread, not per pellet
            }
            case REAR, RELOAD, SEE -> {
                Object[] r = ray(level, from, dir, 64, shot == SEE, null);
                Vec3 end = (Vec3) r[0];
                tracer(level, from, end, shot == SEE ? 4 : 0);
                float base = shot == REAR ? 11 : shot == RELOAD ? 7 : 18;
                if (r[1] instanceof LivingEntity e) hit(level, e, base * mult * critMult * (shot == SEE ? 1 : falloff(from.distanceTo(end))), shot == SEE);
            }
            case PUNCH -> {
                Object[] r = ray(level, from, dir, 64, true, null);
                Vec3 end = (Vec3) r[0];
                tracer(level, from, end, 0);
                if (r[1] instanceof LivingEntity e) {
                    hit(level, e, 9 * mult * critMult * falloff(from.distanceTo(end)), false);
                    LivingEntity by = bystander(level, e);
                    if (by != null) {
                        Vec3 b2 = by.getBoundingBox().getCenter();
                        tracer(level, end, b2, 0);
                        hit(level, by, 7 * mult * critMult, false);
                    }
                }
            }
            case DESIGNATED -> {
                if (target != null && target.isAlive()) {
                    Vec3 c = target.getBoundingBox().getCenter();
                    tracer(level, from, c, 2);
                    LivingEntity m = target;
                    List<LivingEntity> splash = level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(4), e -> e != m && e != f && e.isAlive()
                            && !(e instanceof Player p && p.isSpectator()));
                    splash.sort(Comparator.comparingDouble(e -> e.distanceToSqr(m)));
                    hit(level, m, 14 * mult * critMult * (m instanceof GCorpSoldier ? FATAL : 1), true);
                    for (int i = 0; i < Math.min(2, splash.size()); i++) {
                        tracer(level, c, splash.get(i).getBoundingBox().getCenter(), 1);
                        hit(level, splash.get(i), 6 * mult, false);
                    }
                    level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                }
            }
            case READJUST -> {
                if (target != null && target.isAlive()) {
                    Vec3 c = target.getBoundingBox().getCenter();
                    tracer(level, from, c, 3);
                    // unbroken, it kills one of his own outright; a fighter loses most of a life
                    float dmg = target instanceof GCorpSoldier ? target.getHealth() + 100
                            : target.getMaxHealth() * Config.FELL_READJUST.get().floatValue() * (halfHearted ? 0.6f : 1);
                    hit(level, target, dmg, true);
                    // no white blast: the clients burst his circles round the mark (FellFx)
                    level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, c.x, c.y, c.z, 8, 0.4, 0.4, 0.4, 0.2);
                }
            }
            default -> {
            }
        }
        f.clearAim();
        f.setBodyPose(Fluchschutze.POSE_IDLE);
        if (shot >= DESIGNATED) {
            filler = true;
            // the mark lasts one designated fire: he picks again next time (else the first mark sticks all phase)
            mark = null;
            f.setMark(null);
        }
        if (shot == RELOAD && crit && !chained) {
            // Reload, Fire: a crit and he fires again
            chained = true;
            LivingEntity again = target != null && target.isAlive() ? target : nearest(level, shootable(level));
            if (again != null) {
                startAim(level, t, RELOAD, again);
                return;
            }
        }
        chained = false;
        state = RECOVER;
        until = t + 16; // the bolt
        boltAt = t + 5;
    }

    Vec3 spreadDir(ServerLevel level, Vec3 dir, double cone) {
        Vec3 up = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 r = dir.cross(up).normalize(), u = r.cross(dir).normalize();
        double a = level.random.nextDouble() * Math.PI * 2, m = Math.sqrt(level.random.nextDouble()) * cone;
        return dir.add(r.scale(Math.cos(a) * m)).add(u.scale(Math.sin(a) * m)).normalize();
    }

    /** Someone near {@code e} a round could go on into (not him), or null. */
    LivingEntity bystander(ServerLevel level, LivingEntity e) {
        List<LivingEntity> l = level.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(8), x -> x != e && x != f && x.isAlive()
                && !(x instanceof Player p && p.isSpectator()) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand));
        return l.isEmpty() ? null : l.get(level.random.nextInt(l.size()));
    }

    // ------------------------------------------------------------------ being hit: the clash, the shield, the stagger

    float onHurt(DamageSource source, float amount) {
        if (!(f.level() instanceof ServerLevel level)) return amount;
        if (state == IDLE && source.getEntity() instanceof LivingEntity l && isFighter(l)) begin(level, now(level));
        if (state == AIM && (shot == SEE || shot >= DESIGNATED) && source.getEntity() != null) {
            clash += amount;
            if (clash >= Config.FELL_CLASH.get().floatValue()) clashWon(level);
        }
        if (state == STAGGERED) amount *= 1.5f;
        if (phase2 && shield > 0) {
            float s = Math.min(shield, amount);
            shield -= s;
            amount -= s;
            if (shield <= 0) {
                sound(level, f.position(), net.minecraft.sounds.SoundEvents.SHIELD_BREAK, 2f, 0.7f);
                hint(level, "His shield breaks");
            }
        }
        return amount;
    }

    void clashWon(ServerLevel level) {
        long t = now(level);
        f.clearAim();
        sound(level, f.position(), ModSounds.FELL_STAGGER.get(), 3f, 1f);
        level.sendParticles(ParticleTypes.CRIT, f.getX(), f.getY() + 2, f.getZ(), 30, 0.5, 0.5, 0.5, 0.4);
        if (shot == SEE) {
            hint(level, "Clash won: he's paralysed");
            hintOnce(level, "pendant", "Clash won: he's paralysed. Use him empty-handed to bring up his pendant");
            state = PARALYZED;
            until = t + 80;
            poise = 0;
            triedPendant.clear();
            f.setBodyPose(Fluchschutze.POSE_STAGGER);
            return;
        }
        // a broken designated fire: he picks a new mark next time
        mark = null;
        f.setMark(null);
        loseSetting(level, "You broke his aim.");
        if (state != STAGGERED) {
            state = PARALYZED;
            until = t + 30;
            f.setBodyPose(Fluchschutze.POSE_STAGGER);
        }
    }

    void loseSetting(ServerLevel level, String why) {
        settings = Math.max(0, settings - 1);
        hint(level, why + "  Targeting Settings " + settings + "/" + SETTINGS);
        if (settings == 0) stagger(level);
    }

    void stagger(ServerLevel level) {
        long t = now(level);
        state = STAGGERED;
        until = t + 160;
        shield = 0;
        f.clearAim();
        mark = null;
        f.setMark(null);
        triedPendant.clear();
        f.setBodyPose(Fluchschutze.POSE_STAGGER);
        sound(level, f.position(), ModSounds.FELL_STAGGER.get(), 4f, 0.7f);
        banner(level, "Staggered", "His shield is gone: strike now", 0xFFE0C060);
    }

    // ------------------------------------------------------------------ phase 2: the soldiers and the mark

    void phaseTwo(ServerLevel level, long t) {
        phase2 = true;
        shield = Config.FELL_SHIELD.get().floatValue();
        settings = SETTINGS;
        state = SUMMON;
        until = t + 60;
        banner(level, "Summon Targets", "Old G Corp. soldiers rise from the trenches", 0xFFB0202A);
        sound(level, f.position(), ModSounds.FELL_SUMMON.get(), 4f, 1f);
    }

    int aliveSoldiers(ServerLevel level) {
        soldiers.removeIf(id -> !(level.getEntity(id) instanceof GCorpSoldier s) || !s.isAlive());
        return soldiers.size();
    }

    /** Soldiers climb out of the mud round the mound: the Head Manager and two veterans, or (reinforcing) one veteran. */
    void summon(ServerLevel level, boolean manager) {
        lastSummon = now(level);
        int n = manager ? 3 : 1;
        for (int i = 0; i < n; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 6 + level.random.nextDouble() * 7;
            int x = Mth.floor(f.home().getX() + 0.5 + Math.cos(a) * r), z = Mth.floor(f.home().getZ() + 0.5 + Math.sin(a) * r);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            GCorpSoldier s = com.slop.projectminecraft.registry.ModEntities.GCORP_SOLDIER.get().create(level);
            if (s == null) continue;
            int variant = manager && i == 0 ? GCorpSoldier.HEAD_MANAGER : 6 + level.random.nextInt(3);
            s.setup(variant, f);
            s.moveTo(x + 0.5, y, z + 0.5, (float) (a * Mth.RAD_TO_DEG) + 90, 0);
            level.addFreshEntity(s);
            soldiers.add(s.getUUID());
        }
    }

    static final int SQUAD = 3, REINFORCE = 240;

    /** Phase 2: while fewer than {@link #SQUAD} of his soldiers stand, another climbs out every {@link #REINFORCE} ticks. */
    void soldiersTick(ServerLevel level) {
        if (f.tickCount % 20 != 0) return;
        long t = now(level);
        if (aliveSoldiers(level) < SQUAD && phase2 && state != SUMMON && state != STAGGERED && t - lastSummon >= REINFORCE) {
            summon(level, false);
            sound(level, f.position(), ModSounds.FELL_SUMMON.get(), 2.5f, 1.1f);
        }
    }

    void crumbleSoldiers(ServerLevel level) {
        for (UUID id : soldiers)
            if (level.getEntity(id) instanceof GCorpSoldier s) s.crumble();
        soldiers.clear();
    }

    /**
     * He marks one of his own soldiers if his next designated fire can kill it: of those, the farthest from you (a run for you
     * to reach it first), the weakest breaking ties. None he can kill: the weakest of you and your pets (by share of life
     * left; the last mark less likely). No soldiers left at all: one more climbs out (not more often than every 20 s).
     */
    void designate(ServerLevel level, long t) {
        markShot = p2count++ % 3 == 2 ? READJUST : DESIGNATED;
        List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, area(LEASH), e -> e != f && (isFighter(e) || isPet(e)));
        List<LivingEntity> fighters = fighters(level, LEASH);
        LivingEntity m = null;
        double best = -1e9;
        for (UUID id : soldiers)
            if (level.getEntity(id) instanceof GCorpSoldier s && s.isAlive() && kills(level, markShot, s)) {
                double away = fighters.stream().mapToDouble(x -> x.distanceTo(s)).min().orElse(0);
                double score = away - s.getHealth() * 0.05;
                if (score > best) {
                    best = score;
                    m = s;
                }
            }
        if (m == null && !foes.isEmpty()) {
            java.util.Map<LivingEntity, Float> score = new java.util.HashMap<>();
            for (LivingEntity e : foes)
                score.put(e, e.getHealth() / e.getMaxHealth() + level.random.nextFloat() * 0.3f + (e.getUUID().equals(lastMark) ? 0.3f : 0));
            m = java.util.Collections.min(foes, Comparator.comparingDouble(score::get));
        }
        if (m == null) return;
        lastMark = m.getUUID();
        mark = m;
        f.setMark(m);
        state = MARKING;
        until = t + 28;
        Vec3 c = m.getBoundingBox().getCenter();
        sound(level, c, ModSounds.FELL_MARK.get(), 3f, 1f);
        if (m instanceof GCorpSoldier) hintOnce(level, "mark", "He marked his own soldier: kill it before he does, or its death bursts into rounds");
        else if (m instanceof ServerPlayer sp) sp.displayClientMessage(Component.literal("You are Stigmatized").withStyle(ChatFormatting.RED), true);
    }

    /** Something died: if it was his mark, who killed it decides what it costs him. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        for (Fluchschutze f : level.getEntitiesOfClass(Fluchschutze.class, e.getEntity().getBoundingBox().inflate(LEASH + 16))) {
            FellFight fight = f.fight;
            boolean byHim = e.getSource().getEntity() == f;
            if (byHim && e.getEntity() instanceof GCorpSoldier s && fight.soldiers.contains(s.getUUID())) fight.allyKilled(level, s);
            if (fight.mark != e.getEntity()) continue;
            fight.mark = null;
            f.setMark(null);
            if (byHim) {
                fight.executionUntil = fight.now(level) + 200;
                fight.hint(level, "Designated Execution: he spent his own soldier, and grows faster and harder");
            } else fight.loseSetting(level, "Someone else took his target.");
        }
    }

    // ------------------------------------------------------------------ his soldiers are his bullets

    static final double BURST = 5;

    /**
     * One of his soldiers died by his hand: it bursts, its rounds tearing into everyone within {@link #BURST} blocks that it can
     * see (cover stops them; Bleed), and over every fighter farther off a circle opens and rains rounds on them.
     */
    void allyKilled(ServerLevel level, GCorpSoldier s) {
        long t = now(level);
        Vec3 c = s.getBoundingBox().getCenter();
        float m = mult(level);
        tracer(level, c, c.add(0, 0.01, 0), 5);
        sound(level, c, ModSounds.FELL_SPREAD.get(), 4f, 0.6f);
        sound(level, c, ModSounds.FELL_SHOT.get(), 4f, 0.5f);
        for (int i = 0; i < 12; i++) {
            Vec3 d = new Vec3(level.random.nextGaussian(), level.random.nextDouble() * 0.6, level.random.nextGaussian()).normalize();
            BlockHitResult b = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new ClipContext(c, c.add(d.scale(BURST + 1)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, f));
            tracer(level, c, b.getLocation(), 1);
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(BURST), x -> x != f && x != s && x.isAlive()
                && !(x instanceof GCorpSoldier g && !g.comrade()) && !(x instanceof Player p && p.isSpectator()) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            Vec3 to = e.getBoundingBox().getCenter();
            if (to.distanceTo(c) > BURST) continue;
            if (com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new ClipContext(c, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, f)).getType() != HitResult.Type.MISS) continue;
            tracer(level, c, to, 0);
            hit(level, e, 8 * m, false);
            Bleed.add(e, 3, Bleed.MAX, 300);
        }
        for (LivingEntity e : fighters(level, LEASH))
            if (e.distanceTo(s) > BURST && rains.stream().noneMatch(r -> r.who == e)) rains.add(new Rain(e, t));
        hintOnce(level, "burst", "His soldier burst: stay clear of the marked one, and step out from under the circle");
    }

    /** A circle over someone too far from a burst: it follows them a second, stops, then rains rounds for a second and a half. */
    final class Rain {
        static final int FOLLOW = 20, WARN = 14, POUR = 30;
        static final double R = 2.5, HIGH = 4.5;
        final LivingEntity who;
        final long start;
        final int id = ++rainIds;
        Vec3 pos;
        double ground;

        Rain(LivingEntity who, long start) {
            this.who = who;
            this.start = start;
            pos = who.position().add(0, who.getBbHeight() + HIGH, 0);
            ground = who.getY();
        }

        void send(ServerLevel level, int phase) {
            PacketDistributor.sendToPlayersNear(level, null, pos.x, pos.y, pos.z, 128, new FellRainPayload(id, pos, (float) ground, (byte) phase));
        }
    }

    void rainTick(ServerLevel level, long t) {
        if (rains.isEmpty()) return;
        float m = mult(level);
        for (var it = rains.iterator(); it.hasNext(); ) {
            Rain r = it.next();
            long age = t - r.start;
            if (age < Rain.FOLLOW) {
                if (!r.who.isAlive()) {
                    r.send(level, 3);
                    it.remove();
                    continue;
                }
                r.pos = r.who.position().add(0, r.who.getBbHeight() + Rain.HIGH, 0);
                r.ground = r.who.getY();
                r.send(level, 0);
                continue;
            }
            if (age == Rain.FOLLOW) {
                BlockHitResult b = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new ClipContext(r.pos, r.pos.add(0, -16, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, f));
                if (b.getType() != HitResult.Type.MISS) r.ground = b.getLocation().y;
                r.send(level, 1);
                sound(level, r.pos, ModSounds.FELL_AIM.get(), 2f, 1.6f);
            }
            long pour = age - Rain.FOLLOW - Rain.WARN;
            if (pour == 0) r.send(level, 2);
            if (pour >= 0 && pour < Rain.POUR) {
                if (pour % 2 == 0) {
                    double a = level.random.nextDouble() * Math.PI * 2, d = Math.sqrt(level.random.nextDouble()) * Rain.R;
                    Vec3 top = r.pos.add(Math.cos(a) * d, 0, Math.sin(a) * d);
                    BlockHitResult b = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new ClipContext(top, top.add(0, -16, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, f));
                    tracer(level, top, b.getLocation(), 0);
                }
                if (pour % 4 == 0) {
                    sound(level, r.pos, ModSounds.FELL_SHOT.get(), 1.2f, 1.4f);
                    AABB box = new AABB(r.pos.x - Rain.R, r.ground - 1, r.pos.z - Rain.R, r.pos.x + Rain.R, r.pos.y, r.pos.z + Rain.R);
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> x != f && x.isAlive() && !(x instanceof GCorpSoldier g && !g.comrade())
                            && !(x instanceof Player p && p.isSpectator()) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand)))
                        if (Math.hypot(e.getX() - r.pos.x, e.getZ() - r.pos.z) <= Rain.R) hit(level, e, 1.5f * m, false);
                }
            }
            if (pour >= Rain.POUR) {
                r.send(level, 3);
                it.remove();
            }
        }
    }

    // ------------------------------------------------------------------ the pendant

    boolean pendant(ServerPlayer p) {
        if (!(f.level() instanceof ServerLevel level) || (state != PARALYZED && state != STAGGERED)) return false;
        if (pendantOpened) {
            p.displayClientMessage(Component.literal("The pendant is already open.").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        if (!triedPendant.add(p.getUUID())) {
            p.displayClientMessage(Component.literal("He keeps his fist closed round it.").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        boolean loved = !level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(10), e -> e != p && e.isAlive()
                && ((e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())) || (e instanceof Player other && !other.isSpectator()))).isEmpty();
        float chance = 0.35f + (loved ? 0.25f : 0);
        if (level.random.nextFloat() < chance) {
            pendantOpened = halfHearted = true;
            sound(level, f.position(), ModSounds.FELL_SCREAM.get(), 4f, 1f);
            banner(level, "The Pendant Opens", "He screams. His heart's gone out of it.", 0xFFE8D8B0);
        } else {
            forceCrit = true;
            sound(level, f.position(), ModSounds.FELL_MARK.get(), 2f, 1.4f);
            hint(level, "He hides the pendant in his fist, and grins");
        }
        return true;
    }

    public boolean pendantOpened() {
        return pendantOpened;
    }

    // tours
    public int state() {
        return state;
    }

    public int shot() {
        return shot;
    }

    public int settings() {
        return settings;
    }

    public boolean phase2() {
        return phase2;
    }

    public Entity tourRainTarget() {
        return rains.isEmpty() ? null : rains.get(0).who;
    }

    public void tourShot(int which) {
        forced = which;
    }

    public boolean tourPendant(ServerPlayer p) {
        return pendant(p);
    }

    public static final int TOUR_AIM = AIM, TOUR_PARALYZED = PARALYZED, TOUR_STAGGERED = STAGGERED;

    // ------------------------------------------------------------------ the bars, the end, saving

    void bars(ServerLevel level) {
        boolean on = state != IDLE;
        if (on) LIVE.add(this);
        Set<ServerPlayer> want = new HashSet<>(on ? level.getEntitiesOfClass(ServerPlayer.class, area(LEASH)) : List.of());
        for (ServerBossEvent b : new ServerBossEvent[]{bar, shieldBar, settingsBar}) {
            for (ServerPlayer p : new ArrayList<>(b.getPlayers())) if (!want.contains(p)) b.removePlayer(p);
            for (ServerPlayer p : want) if (!b.getPlayers().contains(p)) b.addPlayer(p);
        }
        bar.setProgress(Mth.clamp(f.getHealth() / f.getMaxHealth(), 0, 1));
        bar.setName(Component.literal(halfHearted ? "Der Fluchschütze (half-hearted)" : "Der Fluchschütze"));
        float maxShield = Config.FELL_SHIELD.get().floatValue();
        shieldBar.setVisible(on && phase2 && shield > 0);
        shieldBar.setProgress(maxShield <= 0 ? 0 : Mth.clamp(shield / maxShield, 0, 1));
        settingsBar.setVisible(on && phase2);
        settingsBar.setProgress(settings / (float) SETTINGS);
        settingsBar.setName(Component.literal("Targeting Settings  " + settings + "/" + SETTINGS + (execution(level) ? "   Designated Execution" : "")));
    }

    void clearBars() {
        for (ServerBossEvent b : new ServerBossEvent[]{bar, shieldBar, settingsBar}) b.removeAllPlayers();
        LIVE.remove(this);
    }

    static void dropPlayer(UUID id) {
        for (FellFight fi : new ArrayList<>(LIVE))
            for (ServerBossEvent b : new ServerBossEvent[]{fi.bar, fi.shieldBar, fi.settingsBar})
                for (ServerPlayer p : new ArrayList<>(b.getPlayers())) if (p.getUUID().equals(id)) b.removePlayer(p);
    }

    @SubscribeEvent
    public static void onRespawn(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent e) {
        dropPlayer(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) {
        dropPlayer(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) {
        dropPlayer(e.getEntity().getUUID());
    }

    void onDeath() {
        if (!(f.level() instanceof ServerLevel level)) return;
        clearBars();
        crumbleSoldiers(level);
        for (Rain r : rains) r.send(level, 3);
        rains.clear();
        f.setMark(null);
        f.clearAim();
        Vec3 c = f.position();
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1.2, c.z, 20, 0.4, 0.8, 0.4, 0.02);
        banner(level, "Der Fluchschütze", "burns down into his egg", 0xFFB0202A);
        say(level, pendantOpened ? "\"...Tell her... I came home.\"" : "\"...The smoke... never clears.\"");
        sound(level, c, ModSounds.FELL_STAGGER.get(), 4f, 0.5f);
    }

    /**
     * The end of his death: his egg forms where he fell (or, if something's in the way, on his mound), its star turned to
     * the nearest player; the clients see the red flash that hides the change; he stands again from it some days later.
     */
    void toEgg(ServerLevel level) {
        BlockPos at = f.blockPosition();
        for (int i = 0; i < 3 && !level.getBlockState(at).canBeReplaced(); i++) at = at.above();
        if (!level.getBlockState(at).canBeReplaced()) at = f.home();
        net.minecraft.world.entity.player.Player p = level.getNearestPlayer(f, 48);
        net.minecraft.core.Direction face = p == null ? net.minecraft.core.Direction.fromYRot(f.getYRot())
                : net.minecraft.core.Direction.getNearest(p.getX() - (at.getX() + 0.5), 0, p.getZ() - (at.getZ() + 0.5));
        level.setBlock(at, com.slop.projectminecraft.warzone.WarzoneBlocks.FELL_EGG.get().defaultBlockState()
                .setValue(com.slop.projectminecraft.ruins.LCorpBlocks.Facing.FACING, face), net.minecraft.world.level.block.Block.UPDATE_ALL);
        Vec3 c = Vec3.atBottomCenterOf(at).add(0, 0.8, 0);
        tracer(level, c, c, 7);
        sound(level, c, ModSounds.FELL_SHOT.get(), 4f, 0.45f);
        level.playSound(null, at, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.HOSTILE, 2f, 0.6f);
        com.slop.projectminecraft.warzone.WarzoneServer.fellDied(level, f.home(), at);
        // his drops burst out of the flash; beaten once, his E.G.O can be extracted
        Enkephalin e = Enkephalin.get(level);
        boolean first = !e.beaten(ABNO);
        e.markBeaten(ABNO);
        FellGear.drops(level, c, pendantOpened, first);
    }

    /** His id for the world's records (beaten once, the extraction recipes). */
    public static final String ABNO = "fluchschutze";

    void save(CompoundTag tag) {
        tag.putBoolean("Phase2", phase2);
        tag.putFloat("Shield", shield);
        tag.putInt("Settings", settings);
        tag.putBoolean("HalfHearted", halfHearted);
        tag.putBoolean("PendantOpened", pendantOpened);
    }

    void load(CompoundTag tag) {
        phase2 = tag.getBoolean("Phase2");
        shield = tag.getFloat("Shield");
        settings = tag.contains("Settings") ? tag.getInt("Settings") : SETTINGS;
        halfHearted = tag.getBoolean("HalfHearted");
        pendantOpened = tag.getBoolean("PendantOpened");
    }
}
