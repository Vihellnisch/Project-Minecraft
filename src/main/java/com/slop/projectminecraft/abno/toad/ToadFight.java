package com.slop.projectminecraft.abno.toad;

import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.abno.siltcurrent.SiltEffects;
import com.slop.projectminecraft.network.AbnoBannerPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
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
import org.joml.Vector3f;

/**
 * The Blubbering Toad's fight, after its Limbus kit, in real time:
 * <ul>
 * <li>It sleeps crying in the middle of its cave until someone comes within 16 blocks (or hits it). Sneak up empty-handed and stay
 * crouched beside it for 10 s instead (<b>sit and wait</b>): it wakes, weeps, and offers you a Melted Eyeball, once.</li>
 * <li>Its body shrugs off blows while its eyes are up (half while both are, three quarters with one). Each eye is a hitbox of its own
 * with its own health: break one (<b>Blue Resin</b>: everyone Sinks 2) and it reels 4 s; the eye is gone for the fight.</li>
 * <li>With both eyes it cycles <b>Crying Slap</b> (its tongue lashes out up to 10 blocks), <b>Melty Eyeball</b> (the left eye smashes
 * down ahead, harder for every Sinking stack), <b>Gushing Gloom</b> (the right eye gushes resin at whoever is sinking deepest),
 * <b>Gloomy Slap</b> (a sweep that only drags you down) or a <b>tongue grab</b> (pulled in, gulped, spat out drenched), and
 * <b>Eyeball Weight</b>: both eyes rise trembling, then slam a wide circle and double everyone's Sinking, unless it's hit hard enough
 * in the wind-up (a clash): then it fails and is Fragile 8 s.</li>
 * <li>Hurt a lot quickly and it cries <b>Croohoo</b>: guarded 3 s, everyone near nauseous. One eye left: mostly Gloomy Slaps. None:
 * <b>"Who will stop its cry from coming forth?"</b> It rears and wails: 40 damage in 5 s staggers it (double damage 10 s), else
 * everyone Sinks 5 (a burst) and the dark closes in. Again every 45 s.</li>
 * <li>Everyone gone 30 s: it heals, its eyes grow back, it sleeps. Beaten: it shrinks into its egg.</li>
 * </ul>
 */
public final class ToadFight {
    static final int SLEEP = 0, WAKING = 1, IDLE = 2, MOVE = 3, BREAK = 4, WAIL = 5, STAGGERED = 6, OFFER = 7;
    static final String[] STATES = {"sleep", "waking", "idle", "move", "break", "wail", "staggered", "offer"};
    static final int CRYING = 0, GLOOMY = 1, GRAB = 2, MELTY = 3, GUSH = 4, WEIGHT = 5, CROOHOO = 6, HOP = 7, FAIL = 8;
    static final String[] MOVES = {"Crying Slap", "Gloomy Slap", "tongue grab", "Melty Eyeball", "Gushing Gloom", "Eyeball Weight", "Croohoo", "hop", "Eyeball Weight (failed)"};
    static final int[] MOVE_ANIM = {BlubberingToad.CRYING_SLAP, BlubberingToad.GLOOMY_SLAP, BlubberingToad.TONGUE_GRAB, BlubberingToad.MELTY_EYEBALL,
            BlubberingToad.GUSHING_GLOOM, BlubberingToad.EYEBALL_WEIGHT, BlubberingToad.CROOHOO, BlubberingToad.HOP, BlubberingToad.WEIGHT_FAIL};
    /** Each move's length in ticks (its animation's). */
    static final int[] MOVE_TICKS = {28, 24, 52, 38, 38, 56, 32, 20, 30};
    static final double WAKE_R = 16, LEASH = 36, KEEP = 14, REACH_MAX = 10;
    public static final float EYE_HP = 90, CLASH = 25, CRY_CHECK = 40;
    static final int BREAK_TICKS = 80, WAIL_TICKS = 100, CRY_STAGGER = 200, WAIL_EVERY = 900, FRAGILE = 160, GUARD = 60, SIT_TICKS = 200;
    static final DustParticleOptions RESIN = new DustParticleOptions(new Vector3f(0.14f, 0.25f, 0.85f), 1.6f);
    static final DustParticleOptions RESIN_L = new DustParticleOptions(new Vector3f(0.55f, 0.85f, 0.95f), 1.0f);
    /** Tours and tests: anything wearing this tag counts as someone fighting it. */
    public static final String TARGET_TAG = "projectminecraft.toad_target";
    /** Players who've had its eyeball (persistent data). */
    static final String GIFTED = "projectminecraft.toad_gifted";

    /** Given its eyeball already (kept through death: under the persisted tag; the old root flag still counts). */
    static boolean gifted(Player p) {
        return p.getPersistentData().getBoolean(GIFTED) || p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(GIFTED);
    }

    final BlubberingToad t;
    int state = SLEEP, move = -1, cycle, step;
    long until, lastFighter, fragileUntil, guardUntil, guardReady, nextWail;
    float yaw, clashDmg, cryDmg;
    final float[] eyeHp = {0, EYE_HP, EYE_HP};
    final List<double[]> recent = new ArrayList<>();   // {time, damage}: for Croohoo
    LivingEntity target, grabbed;
    Vec3 aimAt = Vec3.ZERO;
    boolean clashed;
    final Map<UUID, Integer> sitting = new HashMap<>();
    final List<BlockPos> puddles = new ArrayList<>();
    final Set<String> seen = new HashSet<>();
    final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Blubbering Toad"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS));
    final ServerBossEvent eyeBar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Eyes"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10));

    ToadFight(BlubberingToad t) {
        this.t = t;
    }

    // ------------------------------------------------------------------ who's here

    static boolean isFighter(LivingEntity e) {
        if (!e.isAlive()) return false;
        if (e instanceof Player p) return !p.isSpectator() && !p.isCreative();
        return e.getTags().contains(TARGET_TAG);
    }

    Vec3 home() {
        return Vec3.atBottomCenterOf(t.home());
    }

    List<LivingEntity> fighters(ServerLevel level, double r) {
        Vec3 h = home();
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(h, h).inflate(r, 24, r),
                e -> e != t && isFighter(e) && e.position().subtract(h).horizontalDistance() < r && e.getY() > h.y - 8);
    }

    /** Everything its blows can land on (fighters, and anything else alive that wandered in). */
    List<LivingEntity> victims(ServerLevel level, Vec3 c, double r) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r, 3.5, r), x -> x != t && x.isAlive()
                && !(x instanceof Player p && (p.isSpectator() || p.isCreative())) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand)
                && x.position().subtract(c).horizontalDistance() < r + x.getBbWidth() * 0.5);
    }

    void hint(ServerLevel level, String msg) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(home(), home()).inflate(LEASH + 8)))
            p.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.BLUE), true);
    }

    void hintOnce(ServerLevel level, String key, String msg) {
        if (seen.add(key)) hint(level, msg);
    }

    void banner(ServerLevel level, String title, String sub) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(home(), home()).inflate(64)))
            PacketDistributor.sendToPlayer(p, new AbnoBannerPayload(title, sub, 0xFF3550D8));
    }

    void sound(ServerLevel level, Vec3 at, SoundEvent e, float vol, float pitch) {
        level.playSound(null, at.x, at.y, at.z, e, SoundSource.HOSTILE, vol, pitch);
    }

    static void log(String msg, Object... args) {
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[toad] " + msg, args);
    }

    Vec3 fwd() {
        float y = yaw * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(y), 0, Mth.cos(y));
    }

    float yawTo(Vec3 to) {
        Vec3 d = to.subtract(t.position());
        return (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
    }

    void turnTo(Vec3 to, float speed) {
        if (to.subtract(t.position()).horizontalDistanceSqr() < 0.01) return;
        yaw = Mth.approachDegrees(yaw, yawTo(to), speed);
    }

    void applyYaw() {
        t.setYRot(yaw);
        t.setYBodyRot(yaw);
        t.setYHeadRot(yaw);
    }

    int eyesUp() {
        return (t.eyeBroken(BlubberingToad.EYE_L) ? 0 : 1) + (t.eyeBroken(BlubberingToad.EYE_R) ? 0 : 1);
    }

    void setState(int st, long now, int ticks) {
        if (st != state) log("{} (hp {}, eyes {}/{})", STATES[st], (int) t.getHealth(), (int) eyeHp[1], (int) eyeHp[2]);
        state = st;
        until = now + ticks;
    }

    // ------------------------------------------------------------------ the loop

    /** Ticks it's been held still (Stasis): its fight stands still with it. */
    private long held;

    long now(ServerLevel level) {
        return level.getGameTime() - held;
    }

    void tick(ServerLevel level) {
        if (com.slop.projectminecraft.apocalypse.Stasis.held(t)) {
            held++;
            t.still();
            if (t.tickCount % 10 == 0) bars(level);
            return;
        }
        long now = now(level);
        if (state == SLEEP && t.anim() != BlubberingToad.SLEEP && (t.tickCount == 1 || t.tickCount % 20 == 0)) t.setAnim(BlubberingToad.SLEEP);
        if (t.tickCount % 10 == 0) bars(level);
        List<LivingEntity> here = fighters(level, LEASH);
        if (!here.isEmpty()) lastFighter = now;
        if (state == SLEEP) {
            yaw = t.getYRot();
            if (t.tickCount % 10 == 0) {
                if (t.getHealth() < t.getMaxHealth() && now - lastFighter > 200) t.heal(20);
                sleepCheck(level, now);
            }
            return;
        }
        if (state == OFFER) {
            applyYaw();
            if (now == until - 14) offer(level);
            if (now >= until) sleep(level);
            return;
        }
        if (now - lastFighter > 600) {
            reset(level);
            return;
        }
        if (target == null || target.isRemoved() || target.level() != level || !isFighter(target) || target.position().subtract(home()).horizontalDistance() > LEASH)
            target = pick(level);
        recent.removeIf(r -> r[0] < now - 100);
        switch (state) {
            case WAKING -> {
                if (target != null && t.animTicks() > 18) turnTo(target.position(), 4);
                if (now >= until) idle(level, now, 10);
            }
            case IDLE -> {
                if (target != null) turnTo(target.position(), 7);
                if (now >= until && (target == null || Math.abs(Mth.wrapDegrees(yawTo(target.position()) - yaw)) < 25)) next(level, now);
                else if (now >= until + 30) next(level, now);
            }
            case MOVE -> move(level, now);
            case BREAK -> {
                if (now == until - BREAK_TICKS + 26) t.setAnim(BlubberingToad.STAGGER);
                if (now >= until) {
                    if (eyesUp() == 0 && now >= nextWail) wail(level, now);
                    else idle(level, now, 10);
                }
            }
            case WAIL -> {
                if ((until - now) % 20 == 0) {
                    sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_WAIL_PULSE.get(), 2.5f, 1f);
                    hint(level, "Who will stop its cry from coming forth? " + (int) cryDmg + "/" + (int) CRY_CHECK + " (" + (until - now) / 20 + " s)");
                }
                if (t.tickCount % 3 == 0) cryFx(level);
                if (cryDmg >= CRY_CHECK) {
                    log("cry stopped: staggered");
                    setState(STAGGERED, now, CRY_STAGGER);
                    t.setAnim(BlubberingToad.STAGGER);
                    banner(level, "Its cry is stopped", "staggered: it takes double damage");
                    sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_CRY_STOPPED.get(), 4f, 1f);
                } else if (now >= until) cryFails(level, now);
            }
            case STAGGERED -> {
                if (now >= until) idle(level, now, 12);
            }
            default -> {
            }
        }
        applyYaw();
    }

    LivingEntity pick(ServerLevel level) {
        List<LivingEntity> f = fighters(level, LEASH);
        if (f.isEmpty()) return null;
        // the nearest mostly, now and then someone else
        f.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(t)));
        return level.random.nextInt(4) == 0 ? f.get(level.random.nextInt(f.size())) : f.get(0);
    }

    // ------------------------------------------------------------------ asleep

    void sleepCheck(ServerLevel level, long now) {
        Vec3 c = t.position();
        for (LivingEntity e : fighters(level, WAKE_R)) {
            double d = e.position().distanceTo(c);
            boolean quiet = e instanceof ServerPlayer p && p.isShiftKeyDown() && p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty();
            if (!quiet) {
                sitting.clear();
                begin(level, now, e);
                return;
            }
            if (d < 7) {
                ServerPlayer p = (ServerPlayer) e;
                int s = sitting.merge(p.getUUID(), 10, Integer::sum);
                if (s == 20) p.displayClientMessage(Component.literal("You sit beside it and wait. It sobs on...").withStyle(ChatFormatting.BLUE), true);
                if (s >= SIT_TICKS) {
                    sitting.clear();
                    if (gifted(p)) {
                        p.displayClientMessage(Component.literal("It cries on in its sleep. It has nothing more to give you.").withStyle(ChatFormatting.BLUE), true);
                        continue;
                    }
                    target = p;
                    yaw = yawTo(p.position());
                    setState(OFFER, now, 60);
                    t.setAnim(BlubberingToad.WAKE);
                    log("sit and wait: {} waited", p.getName().getString());
                    return;
                }
            }
        }
        sitting.keySet().removeIf(id -> fighters(level, 7).stream().noneMatch(e -> e.getUUID().equals(id)));
    }

    /** It wakes beside the one who waited, weeps, and pushes a melted eyeball out to them on its tongue. */
    void offer(ServerLevel level) {
        if (!(target instanceof ServerPlayer p) || !p.isAlive() || p.level() != level || p.distanceTo(t) > 12) return;
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.putBoolean(GIFTED, true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        Vec3 at = p.position().add(0, 0.5, 0);
        ItemEntity it = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(ToadItems.MELTED_EYEBALL.get()));
        it.setPickUpDelay(10);
        level.addFreshEntity(it);
        level.sendParticles(RESIN, at.x, at.y, at.z, 30, 0.4, 0.4, 0.4, 0.02);
        sound(level, at, com.slop.projectminecraft.registry.ModSounds.TOAD_OFFER.get(), 2f, 1f);
        p.displayClientMessage(Component.literal("It looks at you a long while, and weeps. It gives you a melted eyeball.").withStyle(ChatFormatting.BLUE), true);
        log("offered its eyeball to {}", p.getName().getString());
    }

    void sleep(ServerLevel level) {
        state = SLEEP;
        target = null;
        t.setAnim(BlubberingToad.SLEEP);
    }

    void begin(ServerLevel level, long now, LivingEntity by) {
        lastFighter = now;
        target = by;
        cycle = step = 0;
        setState(WAKING, now, 36);
        t.setAnim(BlubberingToad.WAKE);
        nextWail = 0;
        banner(level, "Blubbering Toad", "T-01-23-04");
        sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_WAKE.get(), 3f, 1f);
        hintOnce(level, "eyes", "Its eyes shield it: break them (aim at the eyes) and its body takes full damage");
    }

    void reset(ServerLevel level) {
        log("everyone gone: it heals and sleeps");
        release(level, false);
        state = SLEEP;
        target = null;
        move = -1;
        eyeHp[1] = eyeHp[2] = EYE_HP;
        t.setBroken(0);
        t.setReach(0);
        t.setHealth(t.getMaxHealth());
        t.setAnim(BlubberingToad.SLEEP);
        for (BlockPos p : puddles) if (level.getBlockState(p).is(com.slop.projectminecraft.toad.ToadBlocks.PUDDLE.get())) level.removeBlock(p, false);
        puddles.clear();
        seen.clear();
        clearBars();
    }

    void idle(ServerLevel level, long now, int ticks) {
        setState(IDLE, now, ticks + level.random.nextInt(8));
        t.setAnim(BlubberingToad.IDLE);
        t.setReach(0);
        move = -1;
    }

    // ------------------------------------------------------------------ choosing a move

    /** Its Limbus cycles: both eyes, five moves; one eye, mostly Gloomy Slaps; none, Gloomy Slaps then Crying Slaps (and the wail). */
    void next(ServerLevel level, long now) {
        if (eyesUp() == 0 && now >= nextWail) {
            wail(level, now);
            return;
        }
        if (target == null) {
            idle(level, now, 20);
            return;
        }
        float took = 0;
        for (double[] r : recent) took += r[1];
        if (took >= 60 && now >= guardReady) {
            start(level, now, CROOHOO);
            return;
        }
        double d = target.position().subtract(t.position()).horizontalDistance();
        Vec3 off = target.position().subtract(home()).multiply(1, 0, 1);
        if (d > 12 && t.position().subtract(home()).horizontalDistance() < KEEP && off.length() > 0) {
            start(level, now, HOP);
            return;
        }
        int[] seq;
        int up = eyesUp();
        if (up == 2) seq = new int[]{CRYING, MELTY, GUSH, cycle % 2 == 1 ? GRAB : GLOOMY, WEIGHT};
        else if (up == 1) seq = new int[]{GLOOMY, GLOOMY, CRYING, t.eyeBroken(BlubberingToad.EYE_L) ? GUSH : MELTY, GLOOMY};
        else seq = new int[]{GLOOMY, GLOOMY, CRYING, CRYING, CRYING};
        int m = seq[step % seq.length];
        step++;
        if (step % seq.length == 0) cycle++;
        start(level, now, m);
    }

    void start(ServerLevel level, long now, int m) {
        move = m;
        clashDmg = 0;
        clashed = false;
        setState(MOVE, now, MOVE_TICKS[m]);
        t.setAnim(MOVE_ANIM[m]);
        if (m == GUSH) target = deepest(level);
        if (target != null) yaw = yawTo(target.position());
        applyYaw();
        log("move: {}", MOVES[m]);
        switch (m) {
            case CRYING, GRAB -> {
                double d = target == null ? 6 : target.position().subtract(t.position()).horizontalDistance();
                t.setReach((float) Mth.clamp(d, 4, REACH_MAX));
                sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_TONGUE.get(), 3f, 1f);
            }
            case WEIGHT -> {
                hint(level, "Eyeball Weight: its eyes rise... hit it hard (" + (int) CLASH + "+) before they fall!");
                sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_WEIGHT_RISE.get(), 3f, 1f);
            }
            case CROOHOO -> {
                guardReady = now + 400;
                guardUntil = now + GUARD;
                sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_CROOHOO.get(), 4f, 1f);
                hint(level, "Croohoo! It cries and guards itself");
            }
            case GUSH -> target = deepest(level);
            default -> {
            }
        }
    }

    /** Gushing Gloom picks whoever is sinking deepest. */
    LivingEntity deepest(ServerLevel level) {
        LivingEntity best = target;
        int most = -1;
        for (LivingEntity e : fighters(level, LEASH)) {
            int s = sinking(e);
            if (s > most) {
                most = s;
                best = e;
            }
        }
        return best;
    }

    static int sinking(LivingEntity e) {
        MobEffectInstance m = e.getEffect(SiltEffects.SINKING);
        return m == null ? 0 : m.getAmplifier() + 1;
    }

    // ------------------------------------------------------------------ the moves

    void move(ServerLevel level, long now) {
        int k = t.animTicks();
        switch (move) {
            case CRYING -> {
                if (k == 12) {
                    Vec3 c = tipGround();
                    splash(level, c, 40, 1.2f);
                    sound(level, c, com.slop.projectminecraft.registry.ModSounds.TOAD_SLAP.get(), 3f, 1f);
                    for (LivingEntity e : victims(level, c, 2.4)) {
                        hit(level, e, 8);
                        knock(e, fwd(), 1.0, 0.45);
                        SiltEffects.sink(e, 2, t);
                    }
                }
            }
            case GLOOMY -> {
                if (k == 13) {
                    Vec3 c = t.position();
                    Vec3 side = new Vec3(fwd().z, 0, -fwd().x);
                    sound(level, c, com.slop.projectminecraft.registry.ModSounds.TOAD_GLOOMY.get(), 3f, 1f);
                    level.sendParticles(RESIN, c.x + fwd().x * 4, c.y + 0.6, c.z + fwd().z * 4, 60, 3, 0.3, 3, 0.05);
                    for (LivingEntity e : victims(level, c, 7.5)) {
                        Vec3 to = e.position().subtract(c).multiply(1, 0, 1);
                        if (to.lengthSqr() > 4 && to.normalize().dot(fwd()) < -0.15) continue;   // only in front of it
                        knock(e, side, 0.7, 0.3);
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                        SiltEffects.sink(e, 3, t);
                    }
                    hintOnce(level, "gloomy", "Gloomy Slap: no hurt, but it drags you down (Sinking)");
                }
            }
            case GRAB -> grab(level, k);
            case MELTY -> {
                if (k == 17) {
                    Vec3 c = ground(t.point(ToadPaths.EYE_L));
                    splash(level, c, 70, 1.8f);
                    sound(level, c, com.slop.projectminecraft.registry.ModSounds.TOAD_EYE_SMASH.get(), 4f, 1f);
                    for (LivingEntity e : victims(level, c, 2.8)) {
                        int s = sinking(e);
                        hit(level, e, 10 * (1 + 0.15f * s));
                        knock(e, e.position().subtract(c), 0.9, 0.5);
                        SiltEffects.sink(e, 1, t);
                    }
                    hintOnce(level, "melty", "Melty Eyeball: hits harder the deeper you're sinking");
                }
            }
            case GUSH -> {
                if (target != null && k >= 12 && k <= 29) {
                    Vec3 eye = t.point(ToadPaths.EYE_R), to = target.position().add(0, target.getBbHeight() * 0.5, 0);
                    Vec3 d = to.subtract(eye);
                    if (k % 2 == 0)
                        for (int i = 0; i < 10; i++) {
                            double f = level.random.nextDouble();
                            Vec3 p = eye.add(d.scale(f));
                            level.sendParticles(i % 3 == 0 ? RESIN_L : RESIN, p.x, p.y, p.z, 1, 0.12, 0.12, 0.12, 0);
                        }
                    if (k % 6 == 2) sound(level, eye, com.slop.projectminecraft.registry.ModSounds.TOAD_GUSH.get(), 2.5f, 1f);
                    if ((k == 14 || k == 20 || k == 26) && d.length() < 18) {
                        hit(level, target, 2);
                        SiltEffects.sink(target, 1, t);
                    }
                    if (k == 20) puddlesAround(level, target.blockPosition(), 3);
                }
            }
            case WEIGHT -> {
                if (k >= 14 && k <= 33 && !clashed && clashDmg >= CLASH) {
                    clash(level, now);
                    return;
                }
                if (k == 14) hintOnce(level, "clash", "Strike it now: enough damage in the wind-up and Eyeball Weight fails");
                if (k == 37) {
                    Vec3 c = ground(t.point(ToadPaths.EYE_L).add(t.point(ToadPaths.EYE_R)).scale(0.5));
                    splash(level, c, 160, 4f);
                    sound(level, c, com.slop.projectminecraft.registry.ModSounds.TOAD_WEIGHT_SLAM.get(), 5f, 1f);
                    for (LivingEntity e : victims(level, c, 5.5)) {
                        hit(level, e, 12);
                        knock(e, e.position().subtract(c), 1.1, 0.55);
                        int s = sinking(e);
                        SiltEffects.sink(e, Math.max(1, s), t);   // doubled
                    }
                    hint(level, "Eyeball Weight: everyone's Sinking doubled");
                }
            }
            case CROOHOO -> {
                if (k == 9) {
                    Vec3 c = t.position();
                    level.sendParticles(ParticleTypes.SONIC_BOOM, c.x + fwd().x * 3, c.y + 2.5, c.z + fwd().z * 3, 1, 0, 0, 0, 0);
                    for (LivingEntity e : victims(level, c, 8)) e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0));
                }
                if (k % 4 == 0) level.sendParticles(ParticleTypes.FALLING_WATER, t.getX(), t.getY() + 3.5, t.getZ(), 6, 1.2, 0.3, 1.2, 0);
            }
            case HOP -> {
                if (k == 4) {
                    Vec3 f = fwd();
                    t.setDeltaMovement(f.x * 0.55, 0.55, f.z * 0.55);
                    t.hurtMarked = true;
                }
                if (k == 18) {
                    splash(level, t.position(), 30, 2f);
                    sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_HOP.get(), 3f, 1f);
                }
            }
            default -> {
            }
        }
        if (now >= until) {
            release(level, true);
            idle(level, now, move == CRYING || move == GLOOMY ? 10 : 16);
        }
    }

    /** Where the tongue's tip comes down this lash: straight ahead, as far as it reaches. */
    Vec3 tipGround() {
        return t.position().add(fwd().scale(t.reach()));
    }

    Vec3 ground(Vec3 p) {
        return new Vec3(p.x, t.getY(), p.z);
    }

    /** The tongue grab: caught at the tip, hauled into its mouth, held while it gulps, spat out drenched. */
    void grab(ServerLevel level, int k) {
        if (k == 11 && grabbed == null) {
            Vec3 c = tipGround();
            for (LivingEntity e : victims(level, c, 2.4)) {
                if (e.getBbWidth() > 2.5) continue;
                grabbed = e;
                log("grabbed {}", e.getName().getString());
                sound(level, c, com.slop.projectminecraft.registry.ModSounds.TOAD_GRAB.get(), 3f, 1f);
                if (e instanceof ServerPlayer p) p.displayClientMessage(Component.literal("Its tongue wraps round you!").withStyle(ChatFormatting.BLUE), true);
                break;
            }
        }
        if (grabbed == null) return;
        if (!grabbed.isAlive() || grabbed.isRemoved() || grabbed.level() != level || grabbed instanceof Player gp && (gp.isCreative() || gp.isSpectator())) {
            grabbed = null;
            return;
        }
        if (grabbed.isPassenger()) grabbed.stopRiding();
        Vec3 mouth = t.point(ToadPaths.MOUTH).subtract(0, grabbed.getBbHeight() * 0.4, 0);
        Vec3 at;
        if (k <= 26) {
            float f = Mth.clamp((k - 11) / 15f, 0, 1);
            f = f * f;
            at = tipGround().add(mouth.subtract(tipGround()).scale(f));
        } else at = mouth;
        if (k < 45) hold(grabbed, at);
        if (k == 30) sound(level, mouth, com.slop.projectminecraft.registry.ModSounds.TOAD_GULP.get(), 2.5f, 1f);
        if (k > 26 && k < 45 && k % 10 == 0) hit(level, grabbed, 1.5f);
        if (k == 45) {
            Vec3 f = fwd();
            grabbed.setDeltaMovement(f.x * 1.5, 0.65, f.z * 1.5);
            grabbed.hurtMarked = true;
            grabbed.fallDistance = 0;
            SiltEffects.sink(grabbed, 3, t);
            grabbed.addEffect(new MobEffectInstance(MobEffects.SATURATION, 10, 1));
            level.sendParticles(RESIN, mouth.x, mouth.y, mouth.z, 60, 0.6, 0.6, 0.6, 0.15);
            sound(level, mouth, com.slop.projectminecraft.registry.ModSounds.TOAD_SPIT.get(), 3f, 1f);
            if (grabbed instanceof ServerPlayer p) p.displayClientMessage(Component.literal("Spat out, drenched in resin (fed, but sinking)").withStyle(ChatFormatting.BLUE), true);
            grabbed = null;
        }
    }

    void hold(LivingEntity e, Vec3 at) {
        e.fallDistance = 0;
        e.setDeltaMovement(Vec3.ZERO);
        if (e instanceof ServerPlayer p) p.connection.teleport(at.x, at.y, at.z, p.getYRot(), p.getXRot());
        else e.teleportTo(at.x, at.y, at.z);
    }

    /** Whoever it held is let go (the move ended or was cut short), dropped where they are. */
    void release(ServerLevel level, boolean ended) {
        if (grabbed != null) {
            grabbed.fallDistance = 0;
            grabbed = null;
        }
        t.setReach(0);
    }

    void clash(ServerLevel level, long now) {
        clashed = true;
        log("clash: Eyeball Weight fails ({} damage in the wind-up)", (int) clashDmg);
        move = FAIL;
        setState(MOVE, now, MOVE_TICKS[FAIL]);
        t.setAnim(BlubberingToad.WEIGHT_FAIL);
        fragileUntil = now + FRAGILE;
        banner(level, "Clash!", "Eyeball Weight fails: it's Fragile");
        sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_CLASH.get(), 3f, 1f);
    }

    void puddlesAround(ServerLevel level, BlockPos at, int n) {
        var puddle = com.slop.projectminecraft.toad.ToadBlocks.PUDDLE.get().defaultBlockState();
        for (int i = 0; i < n * 3 && n > 0; i++) {
            BlockPos p = at.offset(level.random.nextInt(5) - 2, 0, level.random.nextInt(5) - 2);
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos q = p.above(dy);
                if (level.getBlockState(q).canBeReplaced() && level.getBlockState(q).getFluidState().isEmpty() && puddle.canSurvive(level, q)) {
                    level.setBlock(q, puddle, net.minecraft.world.level.block.Block.UPDATE_ALL);
                    puddles.add(q.immutable());
                    n--;
                    break;
                }
            }
        }
    }

    void hit(ServerLevel level, LivingEntity e, float dmg) {
        e.invulnerableTime = 0;
        e.hurt(level.damageSources().mobAttack(t), dmg * com.slop.projectminecraft.Config.TOAD_DAMAGE.get().floatValue());
    }

    static void knock(LivingEntity e, Vec3 dir, double h, double v) {
        Vec3 k = dir.multiply(1, 0, 1);
        if (k.lengthSqr() < 1e-4) k = new Vec3(1, 0, 0);
        k = k.normalize().scale(h * (1 - e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) * 0.6));
        e.push(k.x, v, k.z);
        e.hurtMarked = true;
    }

    void splash(ServerLevel level, Vec3 c, int n, float r) {
        level.sendParticles(RESIN, c.x, c.y + 0.3, c.z, n, r, 0.3, r, 0.05);
        level.sendParticles(RESIN_L, c.x, c.y + 0.5, c.z, n / 3, r, 0.4, r, 0.1);
        level.sendParticles(ParticleTypes.SPLASH, c.x, c.y + 0.4, c.z, n / 2, r, 0.2, r, 0.2);
    }

    void cryFx(ServerLevel level) {
        Vec3 m = t.point(ToadPaths.MOUTH);
        level.sendParticles(ParticleTypes.FALLING_WATER, m.x, m.y + 1, m.z, 4, 1.5, 0.5, 1.5, 0);
        level.sendParticles(RESIN_L, m.x, m.y, m.z, 3, 1.5, 0.8, 1.5, 0.02);
    }

    // ------------------------------------------------------------------ its eyes, its cry

    /** Blue Resin: an eye bursts. Everyone in the cave sinks, it reels 4 s, and the eye is gone for the fight. */
    void breakEye(ServerLevel level, int side, long now) {
        log("{} eye broken: Blue Resin", side == BlubberingToad.EYE_L ? "left" : "right");
        Vec3 c = t.point(side == BlubberingToad.EYE_L ? ToadPaths.EYE_L : ToadPaths.EYE_R);
        release(level, false);
        t.setBroken(t.broken() | side);
        move = -1;
        setState(BREAK, now, BREAK_TICKS);
        t.setAnim(side == BlubberingToad.EYE_L ? BlubberingToad.EYE_BREAK_L : BlubberingToad.EYE_BREAK_R);
        level.sendParticles(RESIN, c.x, c.y, c.z, 120, 0.8, 0.8, 0.8, 0.25);
        level.sendParticles(RESIN_L, c.x, c.y, c.z, 50, 0.6, 0.6, 0.6, 0.2);
        sound(level, c, com.slop.projectminecraft.registry.ModSounds.TOAD_EYE_BREAK.get(), 4f, 1f);
        for (LivingEntity e : fighters(level, LEASH)) SiltEffects.sink(e, 2, t);
        banner(level, "Blue Resin", (eyesUp() == 0 ? "its last eye bursts" : "an eye bursts") + ": everyone sinks");
        if (eyesUp() == 0) nextWail = now + BREAK_TICKS;
    }

    /** "Who will stop its cry from coming forth?" */
    void wail(ServerLevel level, long now) {
        cryDmg = 0;
        move = -1;
        setState(WAIL, now, WAIL_TICKS);
        t.setAnim(BlubberingToad.WAIL);
        nextWail = now + WAIL_TICKS + WAIL_EVERY;
        banner(level, "Who will stop its cry from coming forth?", "deal " + (int) CRY_CHECK + " damage in 5 seconds");
        sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_WAIL.get(), 4f, 1f);
    }

    /** Tours and tests: the cry check now (once its eyes are gone). */
    public void forceWail(ServerLevel level) {
        if (eyesUp() == 0 && state != SLEEP) wail(level, now(level));
    }

    void cryFails(ServerLevel level, long now) {
        log("cry check failed ({} damage)", (int) cryDmg);
        banner(level, "Its cry fills the cave", "everyone sinks");
        sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_CRY_FILLS.get(), 4f, 1f);
        for (LivingEntity e : fighters(level, LEASH)) {
            SiltEffects.sink(e, SiltEffects.BURST, t);
            e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 160, 0));
        }
        idle(level, now, 20);
    }

    // ------------------------------------------------------------------ hits on it

    /** A blow on it ({@code eye}: which eye took it, 0 the body); returns what its body takes. */
    float onHurt(ServerLevel level, float amount, Entity by, int eye) {
        long now = now(level);
        if (state == SLEEP || state == OFFER) {
            if (by instanceof LivingEntity le && isFighter(le)) {
                sitting.clear();
                begin(level, now, le);
            }
            return 0;
        }
        lastFighter = now;
        if (by instanceof LivingEntity le && isFighter(le) && level.random.nextInt(3) == 0) target = le;
        boolean windup = move == WEIGHT && t.animTicks() >= 14 && t.animTicks() <= 32;
        if (eye != 0) {
            if (t.eyeBroken(eye)) return 0;
            eyeHp[eye] -= amount;
            if (windup) clashDmg += amount * 2;
            sound(level, t.point(eye == BlubberingToad.EYE_L ? ToadPaths.EYE_L : ToadPaths.EYE_R), com.slop.projectminecraft.registry.ModSounds.TOAD_EYE_HURT.get(), 1.5f, 1f);
            if (eyeHp[eye] <= 0) breakEye(level, eye, now);
            return 0;
        }
        float k = switch (eyesUp()) {
            case 2 -> 0.5f;
            case 1 -> 0.75f;
            default -> 1f;
        };
        if (state == STAGGERED) k *= 2;
        if (now < fragileUntil) k *= 1.3f;
        if (now < guardUntil) k *= 0.6f;
        float body = amount * k;
        if (windup) clashDmg += amount;
        if (state == WAIL) cryDmg += amount;
        recent.add(new double[]{now, body});
        if (eyesUp() > 0) hintOnce(level, "shield", "Its eyes shield its body: aim at them");
        return body;
    }

    // ------------------------------------------------------------------ the bars, the end

    void bars(ServerLevel level) {
        boolean on = state != SLEEP && state != OFFER && t.isAlive();
        Set<ServerPlayer> want = new HashSet<>();
        if (on) want.addAll(level.getEntitiesOfClass(ServerPlayer.class, new AABB(home(), home()).inflate(LEASH + 8)));
        for (ServerBossEvent b : new ServerBossEvent[]{bar, eyeBar}) {
            for (ServerPlayer p : new ArrayList<>(b.getPlayers())) if (!want.contains(p)) b.removePlayer(p);
            for (ServerPlayer p : want) if (!b.getPlayers().contains(p)) b.addPlayer(p);
        }
        bar.setProgress(Mth.clamp(t.getHealth() / t.getMaxHealth(), 0, 1));
        long now = now(level);
        String tag = state == STAGGERED ? " (staggered)" : now < fragileUntil ? " (fragile)" : now < guardUntil ? " (guarded)" : "";
        bar.setName(Component.literal("Blubbering Toad" + tag));
        float l = t.eyeBroken(BlubberingToad.EYE_L) ? 0 : Math.max(0, eyeHp[1]), r = t.eyeBroken(BlubberingToad.EYE_R) ? 0 : Math.max(0, eyeHp[2]);
        eyeBar.setProgress(Mth.clamp((l + r) / (2 * EYE_HP), 0, 1));
        eyeBar.setName(Component.literal("Eyes   left " + (l > 0 ? (int) Math.ceil(l) : "burst") + "   right " + (r > 0 ? (int) Math.ceil(r) : "burst")));
        eyeBar.setVisible(eyesUp() > 0);
    }

    void clearBars() {
        bar.removeAllPlayers();
        eyeBar.removeAllPlayers();
    }

    void onDeath(ServerLevel level) {
        release(level, false);
        clearBars();
        banner(level, "Blubbering Toad", "shrinks into its egg, still crying");
        sound(level, t.position(), com.slop.projectminecraft.registry.ModSounds.TOAD_DEATH.get(), 4f, 1f);
    }

    /**
     * Its death after its death animation (the renderer draws the burst, ToadDeathFx): resin spraying out with the splash; ink
     * swallowing it; a ring as the light in the ink swells; the ripples round its egg.
     */
    void deathTick(ServerLevel level, int d) {
        Vec3 mid = t.position().add(0, 2.2, 0);
        if (d == BlubberingToad.FX_AT) {
            level.sendParticles(RESIN_L, mid.x, mid.y, mid.z, 70, 2.0, 1.2, 2.0, 0.1);
            level.sendParticles(ParticleTypes.SPLASH, mid.x, mid.y - 1, mid.z, 80, 2.0, 0.8, 2.0, 0.3);
            sound(level, mid, com.slop.projectminecraft.registry.ModSounds.TOAD_MELT.get(), 3f, 1f);
        }
        if (d > BlubberingToad.FX_AT && d < BlubberingToad.INK_AT && d % 2 == 0)
            level.sendParticles(ParticleTypes.FALLING_WATER, mid.x, mid.y, mid.z, 12, 2.5, 1.0, 2.5, 0);
        if (d == BlubberingToad.INK_AT) {
            level.sendParticles(ParticleTypes.SQUID_INK, mid.x, mid.y, mid.z, 90, 2.2, 1.4, 2.2, 0.12);
            sound(level, mid, com.slop.projectminecraft.registry.ModSounds.TOAD_SHRINK.get(), 3f, 1f);
        }
        if (d == BlubberingToad.INK_AT + 12) {
            Vec3 c = Vec3.atBottomCenterOf(t.eggPos()).add(0, 0.6, 0);
            level.sendParticles(RESIN_L, c.x, c.y, c.z, 30, 1.2, 0.4, 1.2, 0.03);
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 10, 0.5, 0.3, 0.5, 0.04);
        }
    }

    /** Its death done: the egg where it shrank, its drops, the world's record of it beaten. */
    void toEgg(ServerLevel level) {
        log("beaten: egg");
        BlockPos at = t.eggPos();
        var egg = com.slop.projectminecraft.toad.ToadBlocks.EGG.get().defaultBlockState();
        if (egg.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING))
            egg = egg.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.fromYRot(t.yBodyRot));
        level.setBlock(at, egg, net.minecraft.world.level.block.Block.UPDATE_ALL);
        Vec3 c = Vec3.atBottomCenterOf(at).add(0, 1, 0);
        com.slop.projectminecraft.toad.ToadServer.died(level, t.home(), at);
        Enkephalin e = Enkephalin.get(level);
        boolean first = !e.beaten(BlubberingToad.ABNO);
        e.markBeaten(BlubberingToad.ABNO);
        drops(level, c, first);
    }

    /** Its resin and warts and hide; its melted eyeball always the first time, then now and then. */
    static void drops(ServerLevel level, Vec3 at, boolean first) {
        var r = level.random;
        drop(level, at, new ItemStack(ToadItems.GLOOM_RESIN.get(), 4 + r.nextInt(4)));
        drop(level, at, new ItemStack(ToadItems.CRYSTAL_WART.get(), 2 + r.nextInt(3)));
        drop(level, at, new ItemStack(ToadItems.VENOMOUS_SKIN.get(), 2 + r.nextInt(2)));
        if (first || r.nextFloat() < 0.35f) drop(level, at, new ItemStack(ToadItems.MELTED_EYEBALL.get()));
    }

    static void drop(ServerLevel level, Vec3 at, ItemStack st) {
        ItemEntity it = new ItemEntity(level, at.x, at.y, at.z, st);
        it.setDeltaMovement(level.random.nextGaussian() * 0.15, 0.4 + level.random.nextDouble() * 0.2, level.random.nextGaussian() * 0.15);
        it.setDefaultPickUpDelay();
        level.addFreshEntity(it);
    }
}
