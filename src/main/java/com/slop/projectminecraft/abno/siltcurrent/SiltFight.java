package com.slop.projectminecraft.abno.siltcurrent;

import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.network.AbnoBannerPayload;
import com.slop.projectminecraft.siltcurrent.SiltServer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Siltcurrent's fight, after its Limbus kit, in real time:
 * <ul>
 * <li>It sleeps under its arena, only its tubes showing. Step in: it surfaces, and opens with <b>Crashing Siltcurrent</b>: the
 * arena floods. In the flood anyone without a Fluorescence Shard runs out of air, is held slow, and Sinks. It floods again
 * every so often.</li>
 * <li>It swims through the ground (only its tubes above it: blows land on them) and surfaces to strike: <b>Headbutt</b> and
 * <b>Pound</b> (Sinking), <b>Press</b> (what's under it), <b>Sweep</b> (its tail, throwing up Flotsam).</li>
 * <li>Its tubes (its Fluorescence): break them and they shatter, <b>Expanding Oxygen</b>: everyone gets a Fluorescence Shard.
 * They grow back.</li>
 * <li><b>Blind Obsession</b>: it fixes on someone and charges in a straight line. Lure it into Flotsam and it crashes (a stack of
 * Blind Obsession, its tubes cracked); at 3 it's <b>staggered</b> and takes double. Recovering, it <b>Wriggles</b>, smashing
 * every Flotsam. A charge that missed sets the Flotsam left standing rolling into you.</li>
 * <li>Everyone gone a while: it heals and sleeps again. Beaten: it curls up into its egg.</li>
 * </ul>
 */
public final class SiltFight {
    static final int SLEEP = 0, INTRO = 1, CRASH = 2, UNDER = 3, RISE = 4, ATTACK = 5, DIVE = 6, AIM = 7, CHARGING = 8, CRASHED = 9,
            STAGGERED = 10, WRIGGLE = 11;
    static final int HEADBUTT = 0, POUND = 1, PRESS = 2, SWEEP = 3;
    static final String[] MOVES = {"Headbutt", "Pound", "Press", "Sweep"};
    /** Each move's length and the tick its blow lands (its animation's). */
    static final int[] MOVE_TICKS = {20, 24, 24, 24}, MOVE_HIT = {11, 14, 13, 12};
    /** How far its head is ahead of its middle, in blocks (the model's head is ~13 blocks forward at its size). */
    static final double HEAD = 9;
    static final double WAKE = 20, LEASH = 44, KEEP = 17;
    public static final float TUBES = 90;
    static final int FLOOD_TICKS = 300, FLOOD_EVERY = 900, TUBE_REGROW = 900, STAGGER_TICKS = 200;

    final Siltcurrent s;
    int state = SLEEP, move, obsession, surfacings;
    long until, hitAt, lastFighter, floodUntil, nextFlood, tubesBackAt;
    float tubes = TUBES;
    LivingEntity target;
    Vec3 dir = Vec3.ZERO;
    double travelled;
    boolean crashedThisCharge;
    final Set<Entity> hitThisCharge = new HashSet<>();
    final Set<String> seen = new HashSet<>();
    final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Dream-Devouring Siltcurrent"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS));
    final ServerBossEvent tubeBar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Fluorescence"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10));

    SiltFight(Siltcurrent s) {
        this.s = s;
    }

    // ------------------------------------------------------------------ who's here

    /** Tours and tests: anything wearing this tag counts as someone fighting it. */
    public static final String TARGET_TAG = "projectminecraft.silt_target";

    static boolean isFighter(LivingEntity e) {
        if (!e.isAlive()) return false;
        if (e instanceof Player p) return !p.isSpectator() && !p.isCreative();
        return e.getTags().contains(TARGET_TAG);
    }

    Vec3 home() {
        return Vec3.atBottomCenterOf(s.home());
    }

    List<LivingEntity> fighters(ServerLevel level, double r) {
        Vec3 h = home();
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(h, h).inflate(r, 20, r),
                e -> e != s && isFighter(e) && e.position().subtract(h).horizontalDistance() < r);
    }

    List<Flotsam> flotsam(ServerLevel level) {
        Vec3 h = home();
        return level.getEntitiesOfClass(Flotsam.class, new AABB(h, h).inflate(LEASH, 20, LEASH));
    }

    void hint(ServerLevel level, String msg) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(home(), home()).inflate(LEASH + 8)))
            p.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.AQUA), true);
    }

    void hintOnce(ServerLevel level, String key, String msg) {
        if (seen.add(key)) hint(level, msg);
    }

    void banner(ServerLevel level, String title, String sub) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(home(), home()).inflate(64)))
            PacketDistributor.sendToPlayer(p, new AbnoBannerPayload(title, sub, 0xFF3CC8C0));
    }

    void sound(ServerLevel level, Vec3 at, SoundEvent e, float vol, float pitch) {
        level.playSound(null, at.x, at.y, at.z, e, SoundSource.HOSTILE, vol, pitch);
    }

    Vec3 fwd() {
        float y = s.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(y), 0, Mth.cos(y));
    }

    Vec3 head() {
        return s.position().add(fwd().scale(HEAD));
    }

    void face(Vec3 to) {
        Vec3 d = to.subtract(s.position());
        if (d.horizontalDistanceSqr() < 0.01) return;
        float want = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
        float yaw = Mth.approachDegrees(s.getYRot(), want, 6f);
        s.setYRot(yaw);
        s.setYBodyRot(yaw);
        s.setYHeadRot(yaw);
    }

    void faceNow(Vec3 to) {
        Vec3 d = to.subtract(s.position());
        if (d.horizontalDistanceSqr() < 0.01) return;
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
        s.setYRot(yaw);
        s.setYBodyRot(yaw);
        s.setYHeadRot(yaw);
    }

    /** Moves it toward {@code to} (on its arena's floor) by up to {@code speed} blocks, kept inside the arena. */
    void swim(Vec3 to, double speed) {
        Vec3 h = home();
        Vec3 p = s.position();
        Vec3 d = new Vec3(to.x - p.x, 0, to.z - p.z);
        if (d.length() > speed) d = d.normalize().scale(speed);
        Vec3 n = p.add(d);
        Vec3 off = new Vec3(n.x - h.x, 0, n.z - h.z);
        if (off.length() > KEEP) n = new Vec3(h.x, 0, h.z).add(off.normalize().scale(KEEP));
        s.setPos(n.x, h.y, n.z);
    }

    static final String[] STATES = {"sleep", "intro", "crash", "under", "rise", "attack", "dive", "aim", "charging", "crashed", "staggered", "wriggle"};

    static void log(String msg, Object... args) {
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[silt] " + msg, args);
    }

    void setState(int st, long t, int ticks) {
        if (st != state && st != UNDER && st != DIVE && st != RISE) log("{} (hp {}, tubes {}, obsession {})", STATES[st], (int) s.getHealth(), (int) tubes, obsession);
        state = st;
        until = t + ticks;
    }

    boolean under() {
        return state == SLEEP || state == UNDER || state == DIVE || state == INTRO && s.anim() == Siltcurrent.SUBMERGED;
    }

    // ------------------------------------------------------------------ the loop

    /** Ticks it's been held still (Stasis): its fight stands still with it. */
    private long held;

    long now(ServerLevel level) {
        return level.getGameTime() - held;
    }

    void tick(ServerLevel level) {
        if (com.slop.projectminecraft.apocalypse.Stasis.held(s)) {
            held++;
            s.still();
            if (floodUntil > now(level)) SiltServer.flood(s.home().below(4), floodUntil + held);
            if (s.tickCount % 10 == 0) bars(level);
            return;
        }
        long t = now(level);
        if (s.tickCount % 10 == 0) bars(level);
        List<LivingEntity> here = fighters(level, LEASH);
        if (!here.isEmpty()) lastFighter = t;
        if (state == SLEEP) {
            if (s.anim() != Siltcurrent.SUBMERGED) s.setAnim(Siltcurrent.SUBMERGED);
            swim(home(), 0.2);
            if (s.tickCount % 10 == 0) {
                if (s.getHealth() < s.getMaxHealth() && t - lastFighter > 200) s.heal(10);
                if (!fighters(level, WAKE).isEmpty()) begin(level, t);
            }
            return;
        }
        if (t - lastFighter > 600) {
            reset(level);
            return;
        }
        if (tubes <= 0 && t >= tubesBackAt) regrow(level);
        flood(level, t);
        if (target == null || target.isRemoved() || target.level() != level || !isFighter(target) || target.position().subtract(home()).horizontalDistance() > LEASH) target = pick(level);
        switch (state) {
            case INTRO -> {
                if (t >= until) {
                    crash(level, t);
                }
            }
            case CRASH -> {
                if (t == until - 26) {
                    log("flood");
                    floodUntil = t + FLOOD_TICKS;
                    nextFlood = floodUntil + FLOOD_EVERY;
                    SiltServer.flood(s.home().below(4), floodUntil + held);
                    Vec3 c = s.position();
                    sound(level, c, com.slop.projectminecraft.registry.ModSounds.SILT_FLOOD.get(), 6f, 1f);
                    level.sendParticles(ParticleTypes.SPLASH, c.x, c.y + 6, c.z, 400, 14, 2, 14, 0.5);
                    hint(level, "Crashing Siltcurrent: the arena floods! Without a Fluorescence Shard you'll run out of air (break its tubes)");
                }
                if (t >= until) {
                    setState(UNDER, t, 60 + level.random.nextInt(40));
                    s.setAnim(Siltcurrent.SUBMERGED);
                }
            }
            case UNDER -> {
                if (target == null) {
                    swim(home(), 0.25);
                    break;
                }
                Vec3 tp = target.position();
                Vec3 away = s.position().subtract(tp).multiply(1, 0, 1);
                Vec3 goal = away.lengthSqr() < 0.01 ? tp : tp.add(away.normalize().scale(HEAD - 1));
                face(tp);
                swim(goal, 0.35);
                if (s.tickCount % 3 == 0) wake(level);
                if (s.tickCount % 40 == 0) sound(level, s.position(), com.slop.projectminecraft.registry.ModSounds.SILT_SWIM.get(), 2.5f, 0.9f + level.random.nextFloat() * 0.2f);
                if (t >= until || s.position().distanceTo(goal) < 2.5) rise(level, t);
            }
            case RISE -> {
                if (target != null) faceNow(target.position());
                if (t >= until) attack(level, t);
            }
            case ATTACK -> {
                if (t == hitAt) blow(level);
                if (t >= until) {
                    if (move == SWEEP && surfacings % 3 == 2) aim(level, t);
                    else dive(level, t);
                }
            }
            case DIVE -> {
                if (t >= until && nextFlood > 0 && t >= nextFlood && floodUntil < t) {
                    // it rises again with the sea behind it
                    setState(INTRO, t, 24);
                    s.setAnim(Siltcurrent.SURFACE);
                } else if (t >= until) {
                    setState(UNDER, t, 50 + level.random.nextInt(50));
                    s.setAnim(Siltcurrent.SUBMERGED);
                }
            }
            case AIM -> {
                if (target != null && t < until - 8) face(target.position());
                if (t >= until) {
                    dir = fwd();
                    travelled = 0;
                    crashedThisCharge = false;
                    hitThisCharge.clear();
                    setState(CHARGING, t, 60);
                    sound(level, s.position(), com.slop.projectminecraft.registry.ModSounds.SILT_CHARGE.get(), 5f, 1f);
                }
            }
            case CHARGING -> charging(level, t);
            case CRASHED -> {
                if (t >= until) {
                    if (obsession >= 3) stagger(level, t);
                    else dive(level, t);
                }
            }
            case STAGGERED -> {
                if (t >= until) {
                    setState(WRIGGLE, t, 28);
                    s.setAnim(Siltcurrent.WRIGGLE);
                    hitAt = t + 10;
                }
            }
            case WRIGGLE -> {
                if (t == hitAt) wriggle(level);
                if (t >= until) dive(level, t);
            }
            default -> {
            }
        }
    }

    LivingEntity pick(ServerLevel level) {
        List<LivingEntity> f = fighters(level, LEASH);
        if (f.isEmpty()) return null;
        return f.get(level.random.nextInt(f.size()));
    }

    void begin(ServerLevel level, long t) {
        lastFighter = t;
        target = pick(level);
        setState(INTRO, t, 30);
        s.setAnim(Siltcurrent.SURFACE);
        if (target != null) faceNow(target.position());
        banner(level, "Dream-Devouring Siltcurrent", "T-02-21-06");
        sound(level, s.position(), com.slop.projectminecraft.registry.ModSounds.SILT_CALL.get(), 6f, 0.9f);
        sound(level, s.position(), com.slop.projectminecraft.registry.ModSounds.SILT_SURFACE.get(), 4f, 0.9f);
        silt(level, s.position(), 120, 8);
    }

    void crash(ServerLevel level, long t) {
        setState(CRASH, t, 44);
        s.setAnim(Siltcurrent.CRASH);
    }

    void reset(ServerLevel level) {
        state = SLEEP;
        target = null;
        obsession = surfacings = 0;
        floodUntil = 0;
        SiltServer.flood(s.home().below(4), 0);
        regrow(level);
        for (Flotsam f : flotsam(level)) f.shatter(false);
        seen.clear();
        s.setHealth(s.getMaxHealth());
        s.setAnim(Siltcurrent.SUBMERGED);
        clearBars();
    }

    void rise(ServerLevel level, long t) {
        setState(RISE, t, 24);
        s.setAnim(Siltcurrent.SURFACE);
        if (target != null) faceNow(target.position());
        sound(level, s.position(), com.slop.projectminecraft.registry.ModSounds.SILT_SURFACE.get(), 4f, 1f);
        silt(level, s.position(), 80, 6);
        surfacings++;
    }

    void dive(ServerLevel level, long t) {
        setState(DIVE, t, 20);
        s.setAnim(Siltcurrent.DIVE);
        sound(level, s.position(), com.slop.projectminecraft.registry.ModSounds.SILT_DIVE.get(), 3.5f, 1f);
    }

    /** Picks its blow from where its target is: behind it the tail sweeps, under it it presses, ahead it butts or pounds. */
    void attack(ServerLevel level, long t) {
        if (target == null) {
            dive(level, t);
            return;
        }
        Vec3 to = target.position().subtract(s.position()).multiply(1, 0, 1);
        double ahead = to.dot(fwd());
        // every third surfacing it means to charge: it sweeps first, so there's wreckage to lure it into
        if (surfacings % 3 == 2 || flotsam(level).isEmpty() && surfacings % 3 == 1) move = SWEEP;
        else if (ahead < -2) move = SWEEP;
        else if (to.length() < 6) move = PRESS;
        else move = level.random.nextBoolean() ? HEADBUTT : POUND;
        log("attack: {}", MOVES[move]);
        setState(ATTACK, t, MOVE_TICKS[move]);
        hitAt = t + MOVE_HIT[move];
        s.setAnim(new int[]{Siltcurrent.HEADBUTT, Siltcurrent.POUND, Siltcurrent.PRESS, Siltcurrent.SWEEP}[move]);
        // (each blow has its own sound, when it lands)
    }

    void blow(ServerLevel level) {
        Vec3 f = fwd();
        Vec3 c;
        double r;
        float dmg;
        int sink;
        switch (move) {
            case HEADBUTT -> {
                c = head();
                r = 4.5;
                dmg = 10;
                sink = 2;
            }
            case POUND -> {
                c = s.position().add(f.scale(HEAD - 1));
                r = 6.5;
                dmg = 8;
                sink = 1;
            }
            case PRESS -> {
                c = s.position().add(f.scale(1));
                r = 7;
                dmg = 12;
                sink = 0;
            }
            default -> {
                c = s.position().subtract(f.scale(11));
                r = 7.5;
                dmg = 8;
                sink = 0;
            }
        }
        silt(level, c, 60, (float) r * 0.6f);
        sound(level, c, (move == SWEEP ? com.slop.projectminecraft.registry.ModSounds.SILT_SWEEP : move == POUND ? com.slop.projectminecraft.registry.ModSounds.SILT_POUND : move == PRESS ? com.slop.projectminecraft.registry.ModSounds.SILT_PRESS : com.slop.projectminecraft.registry.ModSounds.SILT_HEADBUTT).get(), 4f, 1f);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r, 4, r), x -> x != s && x.isAlive()
                && !(x instanceof Player p && (p.isSpectator() || p.isCreative())) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            if (e.position().subtract(c).horizontalDistance() > r) continue;
            hit(level, e, dmg);
            Vec3 k = e.position().subtract(c).multiply(1, 0, 1);
            if (k.lengthSqr() < 0.01) k = f;
            k = k.normalize().scale(move == PRESS ? 0.4 : 1.1);
            e.push(k.x, move == POUND ? 0.7 : 0.4, k.z);
            e.hurtMarked = true;
            if (sink > 0) SiltEffects.sink(e, sink);
            if (move == PRESS) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
        }
        if (move == SWEEP) {
            // its tail throws wreckage up out of the silt
            int n = 2 + level.random.nextInt(2);
            for (int i = 0; i < n; i++) {
                double a = level.random.nextDouble() * Math.PI * 2, d = 2 + level.random.nextDouble() * 5;
                Vec3 p = c.add(Math.cos(a) * d, 0, Math.sin(a) * d);
                Vec3 off = p.subtract(home()).multiply(1, 0, 1);
                if (off.length() > KEEP + 2) p = home().add(off.normalize().scale(KEEP + 2));
                Flotsam fl = com.slop.projectminecraft.registry.ModEntities.SILT_FLOTSAM.get().create(level);
                if (fl == null) continue;
                fl.moveTo(p.x, home().y + 0.2, p.z, level.random.nextFloat() * 360, 0);
                fl.setDeltaMovement(0, 0.5, 0);
                level.addFreshEntity(fl);
            }
            hintOnce(level, "flotsam", "Flotsam: only a heavy blow (12+) breaks it. Lure its charge into one");
        }
    }

    void hit(ServerLevel level, LivingEntity e, float dmg) {
        e.invulnerableTime = 0;
        e.hurt(level.damageSources().mobAttack(s), dmg * com.slop.projectminecraft.Config.SILT_DAMAGE.get().floatValue());
    }

    // ------------------------------------------------------------------ Blind Obsession

    void aim(ServerLevel level, long t) {
        target = pick(level);
        if (target == null) {
            dive(level, t);
            return;
        }
        setState(AIM, t, 34);
        s.setAnim(Siltcurrent.CHARGE);
        sound(level, s.position(), com.slop.projectminecraft.registry.ModSounds.SILT_CALL.get(), 5f, 1.2f);
        hint(level, "Blind Obsession: it fixes on " + target.getName().getString() + ". Put Flotsam between you!");
    }

    void charging(ServerLevel level, long t) {
        double speed = 1.1;
        Vec3 p = s.position().add(dir.scale(speed));
        Vec3 h = home();
        boolean out = new Vec3(p.x - h.x, 0, p.z - h.z).length() > KEEP + 3;
        if (!out) s.setPos(p.x, h.y, p.z);
        travelled += speed;
        wake(level);
        Vec3 hd = head();
        AABB box = new AABB(hd, hd).inflate(3.5, 3, 3.5);
        for (Flotsam f : level.getEntitiesOfClass(Flotsam.class, box)) {
            f.shatter(true);
            crashed(level, t);
            return;
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box.inflate(1), x -> x != s && x.isAlive()
                && !(x instanceof Player pl && (pl.isSpectator() || pl.isCreative())) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            if (!hitThisCharge.add(e)) continue;
            hit(level, e, 14);
            e.push(dir.x * 2, 0.6, dir.z * 2);
            e.hurtMarked = true;
            SiltEffects.sink(e, 2);
        }
        if (out || travelled > 36 || t >= until) {
            // it missed: the wreckage left standing rolls into someone
            List<LivingEntity> f = fighters(level, LEASH);
            if (!f.isEmpty())
                for (Flotsam fl : flotsam(level)) {
                    LivingEntity near = f.stream().min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(fl))).orElse(null);
                    if (near != null) fl.rollAt(near);
                }
            if (!flotsam(level).isEmpty()) hintOnce(level, "roll", "It missed: the Flotsam left standing rolls into you");
            dive(level, t);
        }
    }

    void crashed(ServerLevel level, long t) {
        obsession++;
        crack(level, 30);
        setState(CRASHED, t, 30);
        s.setAnim(Siltcurrent.STAGGER);
        Vec3 c = head();
        sound(level, c, com.slop.projectminecraft.registry.ModSounds.SILT_CRASH.get(), 5f, 1f);
        hint(level, "It crashed into the Flotsam: Blind Obsession " + obsession + "/3" + (obsession >= 3 ? ". Staggered!" : ""));
    }

    void stagger(ServerLevel level, long t) {
        setState(STAGGERED, t, STAGGER_TICKS);
        s.setAnim(Siltcurrent.STAGGER);
        banner(level, "Staggered", "it takes double damage");
        sound(level, s.position(), com.slop.projectminecraft.registry.ModSounds.SILT_STAGGER.get(), 4f, 1f);
    }

    /** Recovering from its stagger it thrashes: every Flotsam smashed, everything near thrown back. */
    void wriggle(ServerLevel level) {
        obsession = 0;
        for (Flotsam f : flotsam(level)) f.shatter(true);
        Vec3 c = s.position();
        silt(level, c, 200, 10);
        sound(level, c, com.slop.projectminecraft.registry.ModSounds.SILT_WRIGGLE.get(), 4f, 1f);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(11, 5, 11), x -> x != s && x.isAlive()
                && !(x instanceof Player p && (p.isSpectator() || p.isCreative())) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            hit(level, e, 6);
            Vec3 k = e.position().subtract(c).multiply(1, 0, 1);
            if (k.lengthSqr() < 0.01) k = fwd();
            k = k.normalize().scale(1.4);
            e.push(k.x, 0.6, k.z);
            e.hurtMarked = true;
        }
        hint(level, "It wriggles free, smashing all the Flotsam");
    }

    // ------------------------------------------------------------------ its tubes

    /** Its tubes take {@code amount}; broken, they shatter. */
    void crack(ServerLevel level, float amount) {
        if (tubes <= 0) return;
        tubes -= amount;
        if (tubes <= 0) shatter(level);
    }

    /** Expanding Oxygen: the tubes burst, and their light gives everyone a Fluorescence Shard. */
    void shatter(ServerLevel level) {
        log("tubes shattered: Expanding Oxygen");
        tubes = 0;
        tubesBackAt = now(level) + TUBE_REGROW;
        s.setTubesBroken(true);
        Vec3 c = s.position().add(0, 6, 0);
        level.sendParticles(ParticleTypes.GLOW, c.x, c.y, c.z, 200, 4, 3, 4, 0.3);
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 60, 3, 2, 3, 0.2);
        sound(level, c, com.slop.projectminecraft.registry.ModSounds.SILT_TUBES.get(), 5f, 1f);
        for (LivingEntity e : fighters(level, LEASH + 10)) e.addEffect(new MobEffectInstance(SiltEffects.FLUORESCENCE, 20 * 60, 0));
        banner(level, "Expanding Oxygen", "its tubes shatter: everyone gets a Fluorescence Shard");
    }

    void regrow(ServerLevel level) {
        tubes = TUBES;
        s.setTubesBroken(false);
    }

    // ------------------------------------------------------------------ the flood

    void flood(ServerLevel level, long t) {
        if (floodUntil <= t) return;
        boolean second = t % 20 == 0;
        Vec3 h = home();
        if (t % 4 == 0) level.sendParticles(ParticleTypes.FALLING_WATER, h.x, h.y + 10, h.z, 60, 18, 6, 18, 0);
        for (LivingEntity e : fighters(level, 30)) {
            if (e.hasEffect(SiltEffects.FLUORESCENCE)) continue;
            boolean breathes = e.hasEffect(MobEffects.WATER_BREATHING) || e.hasEffect(MobEffects.CONDUIT_POWER);
            if (!breathes) {
                e.setAirSupply(Math.max(-20, e.getAirSupply() - 6));
                if (e.getAirSupply() <= 0 && second) e.hurt(level.damageSources().drown(), 2);
            }
            if (t % 10 == 0) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false));
            if (t % 60 == 0) SiltEffects.sink(e, 1);
        }
        if (floodUntil - t == 1) {
            SiltServer.flood(s.home().below(4), 0);
            hint(level, "The flood drains away");
        }
    }

    // ------------------------------------------------------------------ hits on it

    /**
     * Where a blow lands: while it's under the silt only its tubes show, so they take it; surfaced, its body does (double while
     * staggered), and a quarter of it cracks the tubes too. Returns what its body takes.
     */
    float onHurt(ServerLevel level, float amount, Entity by) {
        long t = now(level);
        if (state == SLEEP) {
            if (by instanceof LivingEntity le && isFighter(le)) begin(level, t);
            return 0;
        }
        lastFighter = t;
        if (under()) {
            crack(level, amount);
            sound(level, s.position().add(0, 5, 0), com.slop.projectminecraft.registry.ModSounds.BLIND_SHATTER.get(), 1.2f, 1.4f);
            hintOnce(level, "tubes", "Only its tubes show above the silt: break them for Expanding Oxygen");
            return 0;
        }
        crack(level, amount * 0.25f);
        return state == STAGGERED || state == CRASHED && obsession >= 3 ? amount * 2 : amount;
    }

    /** A trail of silt kicked up behind it as it swims under. */
    void wake(ServerLevel level) {
        Vec3 p = s.position();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, SiltBlocksRef.silt()), p.x, p.y + 0.2, p.z, 8, 2.5, 0.2, 2.5, 0.1);
    }

    void silt(ServerLevel level, Vec3 c, int n, float r) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, SiltBlocksRef.silt()), c.x, c.y + 0.3, c.z, n, r, 0.4, r, 0.15);
        level.sendParticles(ParticleTypes.SPLASH, c.x, c.y + 0.5, c.z, n / 2, r, 0.3, r, 0.2);
    }

    // ------------------------------------------------------------------ the bars, the end

    void bars(ServerLevel level) {
        boolean on = state != SLEEP && s.isAlive();
        Set<ServerPlayer> want = new HashSet<>();
        if (on) want.addAll(level.getEntitiesOfClass(ServerPlayer.class, new AABB(home(), home()).inflate(LEASH + 8)));
        for (ServerBossEvent b : new ServerBossEvent[]{bar, tubeBar}) {
            for (ServerPlayer p : new ArrayList<>(b.getPlayers())) if (!want.contains(p)) b.removePlayer(p);
            for (ServerPlayer p : want) if (!b.getPlayers().contains(p)) b.addPlayer(p);
        }
        bar.setProgress(Mth.clamp(s.getHealth() / s.getMaxHealth(), 0, 1));
        bar.setName(Component.literal(state == STAGGERED ? "Dream-Devouring Siltcurrent (staggered)" : "Dream-Devouring Siltcurrent"));
        tubeBar.setProgress(Mth.clamp(tubes / TUBES, 0, 1));
        tubeBar.setName(Component.literal((tubes <= 0 ? "Fluorescence (shattered)" : "Fluorescence") + "   Blind Obsession " + obsession + "/3"));
    }

    void clearBars() {
        bar.removeAllPlayers();
        tubeBar.removeAllPlayers();
    }

    void onDeath(ServerLevel level) {
        clearBars();
        SiltServer.flood(s.home().below(4), 0);
        for (Flotsam f : flotsam(level)) f.shatter(false);
        banner(level, "Dream-Devouring Siltcurrent", "curls up into its egg");
        sound(level, s.position(), com.slop.projectminecraft.registry.ModSounds.SILT_DEATH.get(), 6f, 1f);
    }

    /** Its death done: the egg where it curled up, its drops bursting from the silt, the world's record of it beaten. */
    void toEgg(ServerLevel level) {
        log("beaten: egg");
        BlockPos at = BlockPos.containing(s.position());
        for (int i = 0; i < 3 && !level.getBlockState(at).canBeReplaced(); i++) at = at.above();
        level.setBlock(at, com.slop.projectminecraft.siltcurrent.SiltBlocks.EGG.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        Vec3 c = Vec3.atBottomCenterOf(at).add(0, 1, 0);
        sound(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 3f, 0.5f);
        level.sendParticles(ParticleTypes.GLOW, c.x, c.y + 2, c.z, 80, 2, 2, 2, 0.1);
        SiltServer.died(level, s.home().below(4), at);
        Enkephalin e = Enkephalin.get(level);
        boolean first = !e.beaten(Siltcurrent.ABNO);
        e.markBeaten(Siltcurrent.ABNO);
        drops(level, c, first);
    }

    /** Its scales and its shards burst out of the silt; a whole tube now and then (always the first time it's beaten). */
    static void drops(ServerLevel level, Vec3 at, boolean first) {
        var r = level.random;
        drop(level, at, new ItemStack(SiltItems.SCALE.get(), 5 + r.nextInt(4)));
        drop(level, at, new ItemStack(com.slop.projectminecraft.siltcurrent.SiltBlocks.SHARDS.get(), 5 + r.nextInt(5)));
        if (first || r.nextFloat() < 0.35f) drop(level, at, new ItemStack(SiltItems.ABYSSAL_TUBE.get()));
        drop(level, at, new ItemStack(com.slop.projectminecraft.siltcurrent.SiltBlocks.SILT_GLIMMER.get(), 4 + r.nextInt(5)));
    }

    static void drop(ServerLevel level, Vec3 at, ItemStack st) {
        ItemEntity it = new ItemEntity(level, at.x, at.y, at.z, st);
        it.setDeltaMovement(level.random.nextGaussian() * 0.15, 0.4 + level.random.nextDouble() * 0.2, level.random.nextGaussian() * 0.15);
        it.setDefaultPickUpDelay();
        level.addFreshEntity(it);
    }

    /** The island's silt, for particles (kept apart so this class doesn't load the blocks early). */
    static final class SiltBlocksRef {
        static net.minecraft.world.level.block.state.BlockState silt() {
            return com.slop.projectminecraft.siltcurrent.SiltBlocks.SILT.get().defaultBlockState();
        }
    }
}
