package com.slop.projectminecraft.index;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.BossFight;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Index's Proxies: Esther, Hubert and Gloria. One walks at the head of a {@link Procession} and lets you be; one sent about you
 * ({@link HuntDirector}) doesn't. Each fights by a table of moves ({@link #moves}: clips from tools/index_moves.py, blows at set
 * ticks). At half their health they <b>unlock</b>: the blade burns blue, every move goes on for another blow, and there's a last one
 * each that they didn't have before.
 * <ul>
 * <li>Esther: two quick cuts; a lunge; a guard that answers what strikes it; unlocked, the flower: a rising cut, a leap through
 * them, a cross, and petals.</li>
 * <li>Hubert: a gauntlet's punch and a low sweep of the blade that was folded behind it; a wide sweep; a charge; a slam; unlocked,
 * punch, sweep, and twice round with all his weight.</li>
 * <li>Gloria: six chains brought down; six chains all round her; six chains thrown, and whoever they catch is dragged in under the
 * cloak and ground; unlocked, the chains thrown three ways.</li>
 * </ul>
 */
public class Proxy extends IndexMob {
    static final EntityDataAccessor<Boolean> UNLOCKED = SynchedEntityData.defineId(Proxy.class, EntityDataSerializers.BOOLEAN);
    public static final String[] WHO = {"esther", "hubert", "gloria"};
    /** How much bigger than her model Gloria is: half as tall again as a Proselyte, as in the game. (She still goes under three blocks.) */
    public static final float GLORIA_SIZE = 1.25f;
    /** The other two are a little taller than a Proselyte (drawn so only: they still go through a door). */
    public static final float ESTHER_SIZE = 1.1f, HUBERT_SIZE = 1.15f;

    /** What a blow covers: before them; a line out from them; all round them; round a spot {@code at} ahead; whoever's in their way as they go; whom they hold. */
    enum Shape { CONE, LINE, ROUND, SPOT, PATH, HELD }

    /** At tick {@code t}, {@code mult} of their strength on whatever's in {@code shape}: {@code reach} blocks, {@code wide} degrees (CONE) or blocks (LINE), {@code turn} degrees to their left. */
    record Blow(int t, float mult, Shape shape, double reach, double wide, double turn) {}

    /** {@code len} ticks of {@code clip}, {@code longer} once unlocked (blows past len are for then); picked between {@code from} and {@code to} blocks; {@code locked}: they have it from the start. */
    record Move(int state, String clip, int len, int longer, double from, double to, int cd, boolean locked, Blow... blows) {
        int first() {
            return blows.length == 0 ? 0 : blows[0].t;
        }
    }

    static Blow cone(int t, double mult, double reach, double deg) {
        return new Blow(t, (float) mult, Shape.CONE, reach, deg, 0);
    }

    static Blow line(int t, double mult, double reach, double wide, double turn) {
        return new Blow(t, (float) mult, Shape.LINE, reach, wide, turn);
    }

    static Blow of(int t, double mult, Shape s, double reach, double at) {
        return new Blow(t, (float) mult, s, reach, at, 0);
    }

    // (their states; 1 to 9 each has their own)
    public static final int CUT = 1, THRUST = 2, GUARD = 3, RIPOSTE = 4, FLOWER = 5, KNUCKLES = 1, SWEEP = 2, RAM = 3, SLAM = 4, FINISH = 5, WHIP = 1, WHIRL = 2, CHAINS = 3, GRIND = 4, FAN = 5,
            UNLOCK = 10, DOWN = 11;
    static final int UNLOCK_T = 32, DOWN_T = 40;

    private static final Move[] ESTHER = {
            new Move(CUT, "cut", 21, 38, 0, 3.6, 10, true, cone(8, 0.75, 3.4, 150), cone(15, 0.75, 3.4, 170), line(24, 1.0, 4.8, 0.9, 0)),
            new Move(THRUST, "thrust", 28, 28, 3, 8, 50, true, of(12, 1.2, Shape.PATH, 1.4, 0), line(15, 0.6, 5, 1.6, 0)),
            new Move(GUARD, "guard", 32, 32, 0, 0, 90, true),
            new Move(RIPOSTE, "riposte", 20, 20, 0, 0, 0, true, line(5, 1.3, 4.6, 1.0, 0)),
            new Move(FLOWER, "flower", 58, 58, 0, 7, 170, false, cone(12, 0.7, 3.5, 130), of(21, 0.9, Shape.PATH, 1.5, 0), cone(35, 0.7, 3.5, 180), cone(39, 0.8, 3.5, 200), of(42, 0.9, Shape.ROUND, 4.2, 0))};
    private static final Move[] HUBERT = {
            new Move(KNUCKLES, "knuckles", 26, 46, 0, 3.4, 16, true, line(10, 0.7, 3.2, 0.9, 0), cone(19, 0.75, 3.6, 170), cone(31, 1.0, 3.9, 200)),
            new Move(SWEEP, "sweep", 21, 40, 0, 4, 40, true, cone(13, 1.0, 4.0, 210), cone(23, 0.9, 4.0, 210)),
            new Move(RAM, "ram", 32, 32, 4, 11, 90, true, of(13, 1.1, Shape.PATH, 1.6, 0)),
            new Move(SLAM, "slam", 40, 40, 0, 5, 80, true, of(15, 1.4, Shape.SPOT, 2.7, 2.4), line(23, 0.9, 9, 1.5, 0)),
            new Move(FINISH, "finish", 56, 56, 0, 5, 180, false, line(8, 0.6, 3.2, 0.9, 0), cone(16, 0.7, 3.6, 170), of(32, 1.0, Shape.ROUND, 4.6, 0), of(35, 1.2, Shape.ROUND, 4.6, 0))};
    private static final Move[] GLORIA = {
            new Move(WHIP, "whip", 20, 42, 0, 5.2, 14, true, cone(13, 1.2, 5.2, 90), cone(25, 1.0, 5.2, 210)),
            new Move(WHIRL, "whirl", 20, 42, 0, 5, 60, true, of(15, 1.0, Shape.ROUND, 5.4, 0), of(24, 1.0, Shape.ROUND, 5.4, 0)),
            new Move(CHAINS, "chains", 34, 34, 4, 10.5, 110, true, line(13, 0.6, 11, 1.3, 0)),
            new Move(GRIND, "grind", 44, 44, 0, 0, 0, true, of(9, 0.45, Shape.HELD, 0, 0), of(14, 0.45, Shape.HELD, 0, 0), of(19, 0.45, Shape.HELD, 0, 0), of(24, 0.45, Shape.HELD, 0, 0), of(29, 0.7, Shape.HELD, 0, 0)),
            new Move(FAN, "fan", 42, 42, 3, 10.5, 150, false, line(12, 0.8, 10, 1.8, 26), line(18, 0.8, 10, 1.8, -26), line(24, 1.0, 10, 1.8, 0))};

    /** (Whose a move isn't till they've unlocked: the blows past the move's locked length, and those of these.) */
    private static boolean extra(Move m, Blow b) {
        return b.t > m.len || m.state == THRUST && m.clip.equals("thrust") && b.t == 15 || m.clip.equals("slam") && b.t == 23 || m.clip.equals("grind") && b.t == 29;
    }

    final String who;
    /** Whom they were sent about; the walk they're at the head of. */
    @Nullable UUID prey;
    @Nullable Procession walk;
    /** (The tour: they only do as they're told.) */
    public boolean told;
    final Map<UUID, Float> dealt = new HashMap<>();

    private final Map<Integer, Integer> ready = new HashMap<>();
    private final Set<Integer> struck = new HashSet<>();
    private int k, wait = 20, dashLeft, alone, leaving = -1, strafe = 1, down;
    private float faceYaw, wrung;
    private Vec3 dash = Vec3.ZERO;
    @Nullable private LivingEntity held;
    private boolean spoke;
    private final ServerBossEvent bar = BossFight.track(new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_6));

    public Proxy(EntityType<? extends Proxy> type, Level level, String who) {
        super(type, level);
        this.who = who;
        xpReward = 50;
        bar.setVisible(false);
        bar.setName(type.getDescription());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(UNLOCKED, false);
    }

    @Override
    public String figure() {
        return who;
    }

    public boolean unlocked() {
        return entityData.get(UNLOCKED);
    }

    Move[] moves() {
        return switch (who) {
            case "esther" -> ESTHER;
            case "hubert" -> HUBERT;
            default -> GLORIA;
        };
    }

    @Nullable
    Move move(int state) {
        for (Move m : moves()) if (m.state == state) return m;
        return null;
    }

    @Override
    public String clip(int state) {
        if (state == UNLOCK) return "unlock";
        if (state == DOWN) return "down";
        Move m = move(state);
        return m == null ? null : m.clip;
    }

    boolean is(String n) {
        return who.equals(n);
    }

    // ------------------------------------------------------------------ whom they're at

    /** Sent about {@code p}. */
    void hunt(ServerPlayer p) {
        prey = p.getUUID();
        setTarget(p);
        setPersistenceRequired();
        faceAt(p);
    }

    boolean foe(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof IndexMob) return false;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (e == getTarget() || e.getUUID().equals(prey) || dealt.containsKey(e.getUUID())) return true;
        if (e instanceof OwnableEntity o && o.getOwnerUUID() != null && (o.getOwnerUUID().equals(prey) || dealt.containsKey(o.getOwnerUUID()))) return true;
        return e instanceof Mob m && m.getTarget() instanceof IndexMob;
    }

    boolean fair(@Nullable LivingEntity e) {
        return e != null && e.isAlive() && e.level() == level() && foe(e) && distanceToSqr(e) < 48 * 48;
    }

    @Nullable
    private LivingEntity pick(ServerLevel sl) {
        if (fair(getTarget())) return getTarget();
        if (prey != null && sl.getEntity(prey) instanceof LivingEntity e && fair(e)) return e;
        if (fair(getLastHurtByMob())) return getLastHurtByMob();
        for (UUID u : dealt.keySet()) if (sl.getEntity(u) instanceof LivingEntity e && fair(e)) return e;
        return null;
    }

    boolean fighting() {
        return bar.isVisible();
    }

    void say(String line, int of) {
        Component c = Component.translatable("msg.projectminecraft.index.says", getDisplayName().copy().withStyle(ChatFormatting.AQUA),
                Component.translatable("msg.projectminecraft.index." + who + "." + line + (of > 1 ? "." + random.nextInt(of) : ""), getTarget() == null ? Component.literal("...") : getTarget().getName()));
        for (ServerPlayer p : ((ServerLevel) level()).getPlayers(p -> p.distanceToSqr(this) < 40 * 40)) p.sendSystemMessage(c);
    }

    // ------------------------------------------------------------------ their turn

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel sl = (ServerLevel) level();
        k++;
        if (leaving >= 0) {
            getNavigation().stop();
            if (--leaving < 0) vanish();
            return;
        }
        ready.replaceAll((s, n) -> n - 1);
        LivingEntity t = pick(sl);
        setTarget(t);
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
        if (state() != IDLE) {
            going(sl, t);
            return;
        }
        if (t == null) {
            if (fighting() && ++alone > 60) {
                if (prey != null) {
                    say("done", 2);
                    leave();
                } else calm();
            }
            if (!fighting() && walk != null) walk.tick(sl, this);
            else if (!fighting() && prey == null && walk == null && !told && !hasCustomName() && ++alone > 2400) vanish();
            return;
        }
        alone = 0;
        if (!fighting()) {
            bar.setVisible(true);
            if (!spoke) say("fight", 2);
            spoke = true;
        }
        if (told) {
            getNavigation().stop();
            faceAt(t);
            return;
        }
        if (!unlocked() && getHealth() <= getMaxHealth() * 0.5f) {
            unlock();
            return;
        }
        choose(sl, t);
    }

    private void calm() {
        bar.setVisible(false);
        dealt.clear();
        alone = 0;
    }

    public void unlock() {
        begin(UNLOCK);
        say("unlock", 1);
    }

    private void choose(ServerLevel sl, LivingEntity t) {
        double d = Math.max(0, distanceTo(t) - t.getBbWidth() / 2);
        getLookControl().setLookAt(t, 40, 40);
        boolean mine = turn(sl, t);
        if (wait > 0) wait--;
        if (wait <= 0 && mine && hasLineOfSight(t) && Math.abs(t.getY() - getY()) < 3.5) {
            Move best = null;
            double w = 0;
            for (Move m : moves()) {
                if (m.to == 0 || d < m.from || d > m.to || ready.getOrDefault(m.state, 0) > 0 || !m.locked && !unlocked()) continue;
                double mw = m.locked ? 1 : 3;                                                // (what they've only just got, they like to use)
                w += mw;
                if (random.nextDouble() * w < mw) best = m;
            }
            if (best != null) {
                begin(best.state);
                faceAt(t);
                return;
            }
        }
        double near = mine ? is("gloria") ? 3.5 : 2.2 : 6.5;
        if (d > near + 0.6) {
            if (tickCount % 4 == 0) getNavigation().moveTo(t, d > 9 ? 1.35 : mine ? 1.15 : 0.8);
        } else {
            // round them, till it's time
            getNavigation().stop();
            if (random.nextInt(40) == 0) strafe = -strafe;
            getMoveControl().strafe(d < near - 0.8 ? -0.4f : 0, strafe * 0.45f);
            setYRot(getYHeadRot());
        }
    }

    /** With several of them at the same one, two strike at a time; the rest wait their turn. */
    private boolean turn(ServerLevel sl, LivingEntity t) {
        int busy = 0;
        for (Proxy o : sl.getEntitiesOfClass(Proxy.class, getBoundingBox().inflate(24), o -> o != this && o.isAlive() && o.getTarget() == t)) if (o.state() != IDLE) busy++;
        return busy < 2;
    }

    /** Into a move (the tour calls it too). */
    public void begin(int state) {
        setState(state);
        k = 0;
        dashLeft = 0;
        struck.clear();
        getNavigation().stop();
        Move m = move(state);
        if (m != null) ready.put(state, m.cd + m.longer);
    }

    private void end() {
        setState(IDLE);
        held = null;
        wait = (unlocked() ? 5 : 12) + random.nextInt(unlocked() ? 9 : 14);
    }

    private void going(ServerLevel sl, @Nullable LivingEntity t) {
        int st = state();
        if (st == UNLOCK) {
            if (t != null) faceAt(t);
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (k == 7) {
                entityData.set(UNLOCKED, true);
                fx(sl, FX_BURST, position().add(0, is("gloria") ? 1.2 * GLORIA_SIZE : 1.2, 0), 4);
                sound(ModSounds.INDEX_RELEASE.get(), 1.5f, 1f);
                shake(sl, 14, 0.35);
                for (LivingEntity e : near(sl, 4)) {
                    Vec3 away = flat(e.position().subtract(position()));
                    e.setDeltaMovement(away.x * 0.9, 0.3, away.z * 0.9);
                    e.hurtMarked = true;
                }
            }
            if (k >= UNLOCK_T) end();
            return;
        }
        Move m = move(st);
        if (m == null) {
            end();
            return;
        }
        if (t != null && (k < m.first() - 3 || again(m))) faceAt(t);
        else hold();
        steps(sl, m, t);
        for (int i = 0; i < m.blows.length; i++) {
            Blow b = m.blows[i];
            if (extra(m, b) && !unlocked()) continue;
            if (k == b.t) {
                swing(sl, m, i);
                if (b.shape != Shape.PATH) land(sl, m, b, i);
            }
            if (b.shape == Shape.PATH && k >= b.t && k <= b.t + 7 && dashLeft > 0) land(sl, m, b, i);
        }
        if (dashLeft > 0) {
            dashLeft--;
            setDeltaMovement(dash.x, getDeltaMovement().y, dash.z);
        } else setDeltaMovement(0, getDeltaMovement().y, 0);
        hurtMarked = true;
        if (state() == st && k >= (unlocked() ? m.longer : m.len)) end();
    }

    /** Whether they're turning to face them again, midway through a move of several. */
    private boolean again(Move m) {
        for (int i = 1; i < m.blows.length; i++) {
            int gap = m.blows[i].t - m.blows[i - 1].t;
            if (m.blows[i].shape != Shape.HELD && gap >= 7 && k > m.blows[i - 1].t + 3 && k < m.blows[i].t - 2) return true;
        }
        return false;
    }

    /** Where their feet take them. */
    private void steps(ServerLevel sl, Move m, @Nullable LivingEntity t) {
        switch (m.clip) {
            case "cut" -> {
                if (k == 6 || k == 13) dash(t, -1.9, 2, 1.6);
                if (k == 23) dash(t, -2.4, 2, 3);
            }
            case "thrust" -> {
                if (k == 11) dash(t, 1.6, 5, 9);
            }
            case "riposte" -> {
                if (k == 4) dash(t, -2.0, 2, 3);
            }
            case "guard" -> {
                if (t != null) faceAt(t);
            }
            case "flower" -> {
                if (k == 10) dash(t, -1.9, 2, 3.5);
                if (k == 20) dash(t, 3.2, 5, 9);
                if (k == 33) dash(t, -1.8, 2, 5);
                if (k == 42) {
                    fx(sl, FX_BURST, position().add(0, 1.1, 0), 4.2);
                    sound(ModSounds.INDEX_LETTERS.get(), 1.3f, 1f);
                    shake(sl, 12, 0.3);
                }
            }
            case "knuckles", "finish" -> {
                if (k == (m.state == FINISH ? 7 : 9)) dash(t, -1.7, 2, 2.4);
                if (k == (m.state == FINISH ? 14 : 17) || k == 29 && m.state == KNUCKLES) dash(t, -2.0, 3, 1.8);
                if (m.state == FINISH && k == 28) dash(t, -2.4, 6, 5);
            }
            case "sweep" -> {
                if (k == 11 || k == 21) dash(t, -2.4, 3, 2.4);
            }
            case "ram" -> {
                if (k == 12) {
                    dash(t, 3, 9, 13);
                    sound(ModSounds.INDEX_DASH.get(), 1.3f, 0.85f);
                }
                if (dashLeft > 0) {
                    Vec3 tip = position().add(look().scale(2));
                    sl.sendParticles(ParticleTypes.CRIT, tip.x, getY() + 0.15, tip.z, 5, 0.15, 0.05, 0.15, 0.25);
                    sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 2, 0.2, 0.05, 0.2, 0.01);
                }
            }
            case "slam" -> {
                if (k == 13) dash(t, -2.4, 3, 3.5);
            }
            case "whip" -> {
                if (k == 11) dash(t, -3.2, 3, 2);
                if (k == 23) dash(t, -3.5, 3, 3);
            }
            case "chains" -> {
                if (held != null && k > 13) drag(held, 2.75);
            }
            case "grind" -> {
                if (!holding()) {
                    end();
                    return;
                }
                if (held == null) return;
                drag(held, 2.4);
                if (k == 32) {
                    Vec3 d = look();
                    held.setDeltaMovement(d.x * 1.1, 0.42, d.z * 1.1);
                    held.hurtMarked = true;
                    sound(ModSounds.INDEX_CHAIN.get(), 1.2f, 0.95f);
                    held = null;
                }
            }
            default -> {}
        }
    }

    private boolean holding() {
        return k >= 32 || held != null && held.isAlive() && held.level() == level() && distanceTo(held) < 14;
    }

    /** Whoever the chains have, brought to {@code near} blocks before her and kept there. */
    private void drag(LivingEntity e, double near) {
        Vec3 to = position().add(look().scale(near + e.getBbWidth() / 2)).subtract(e.position());
        Vec3 v = to.length() > 1.1 ? to.normalize().scale(1.1) : to.scale(0.6);
        e.setDeltaMovement(v.x, Mth.clamp(to.y * 0.5, -0.4, 0.4), v.z);
        e.hurtMarked = true;
        e.resetFallDistance();
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 6, 5, false, false));
    }

    // ------------------------------------------------------------------ blows

    /** What a blow looks and sounds like, whether or not it lands (the blade's own trail is the client's: client/index/ProxyFx). */
    private void swing(ServerLevel sl, Move m, int i) {
        Blow b = m.blows[i];
        SoundEvent s = (is("esther") ? ModSounds.INDEX_ESTHER_SWING : is("hubert") ? ModSounds.INDEX_HUBERT_SWING : ModSounds.INDEX_GLORIA_SWING).get();
        if (b.shape != Shape.HELD) sound(s, 1f, 0.95f + random.nextFloat() * 0.1f);
        if (m.clip.equals("slam")) {
            Vec3 at = position().add(look().scale(2.4));
            if (i == 0) {
                fx(sl, unlocked() ? FX_SLAM_BLUE : FX_SLAM, at.add(0, 0.05, 0), 2.7);
                BlockPos under = BlockPos.containing(at.x, getY() - 0.2, at.z);
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(under)), at.x, getY() + 0.1, at.z, 50, 1.0, 0.15, 1.0, 0.25);
                sound(ModSounds.INDEX_PALM.get(), 1.2f, 1.1f);
                shake(sl, 14, 0.45);
            } else {
                for (int j = 1; j <= 4; j++) fx(sl, FX_BURST, position().add(look().scale(1 + j * 1.9)).add(0, 0.3, 0), 1.5);
                sound(ModSounds.INDEX_LETTERS.get(), 1.1f, 0.9f);
            }
        }
        if (m.clip.equals("finish") && i >= 2) {
            fx(sl, FX_RING, position().add(0, 0.75, 0), b.reach);
            shake(sl, 14, 0.3);
        }
        if (is("gloria") && b.shape == Shape.LINE) sound(ModSounds.INDEX_CHAIN.get(), 1.1f, 1f);
        if (is("gloria") && m.clip.equals("whip") && i == 0) {
            Vec3 at = position().add(look().scale(2.7 * GLORIA_SIZE));
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(BlockPos.containing(at.x, getY() - 0.2, at.z))), at.x, getY() + 0.1, at.z, 30, 0.7, 0.1, 0.7, 0.2);
            sound(ModSounds.INDEX_SLAM.get(), 0.8f, 1.1f);
            shake(sl, 10, 0.25);
        }
    }

    /** How far off {@code e}'s nearest side is, on the flat. */
    private double gap(LivingEntity e, Vec3 from) {
        return Math.max(0, e.position().subtract(from).multiply(1, 0, 1).length() - e.getBbWidth() / 2);
    }

    private boolean covers(Blow b, LivingEntity e) {
        if (Math.abs(e.getY(0.5) - getY(0.5)) > 2.6) return false;
        Vec3 d = e.position().subtract(position()).multiply(1, 0, 1), f = look().yRot((float) Math.toRadians(b.turn));
        double half = e.getBbWidth() / 2;
        return switch (b.shape) {
            case HELD -> e == held;
            case ROUND, PATH -> gap(e, position()) <= b.reach;
            case SPOT -> gap(e, position().add(look().scale(b.wide))) <= b.reach;
            case CONE -> gap(e, position()) <= b.reach && (d.length() < 0.9 || Math.toDegrees(Math.acos(Mth.clamp(d.normalize().dot(f), -1, 1))) <= b.wide / 2 + 8);
            case LINE -> {
                double along = d.dot(f), off = d.subtract(f.scale(along)).length();
                yield along > -half - 0.2 && along <= b.reach + half && off <= b.wide / 2 + half;
            }
        };
    }

    private List<LivingEntity> near(ServerLevel sl, double r) {
        return sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r), e -> foe(e) && e.distanceToSqr(this) < (r + 2) * (r + 2));
    }

    private void land(ServerLevel sl, Move m, Blow b, int i) {
        Predicate<LivingEntity> fresh = e -> b.shape != Shape.PATH || struck.add(e.getId() * 16 + i);
        boolean any = false;
        for (LivingEntity e : near(sl, b.shape == Shape.HELD ? 6 : b.reach + 3)) {
            if (!covers(b, e) || b.shape != Shape.HELD && !hasLineOfSight(e) || !fresh.test(e)) continue;
            float amount = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * b.mult * (unlocked() ? 1.1f : 1);
            e.invulnerableTime = 0;
            if (!e.hurt(damageSources().mobAttack(this), amount)) continue;
            any = true;
            Vec3 at = e.position().add(0, e.getBbHeight() * 0.55, 0);
            fx(sl, b.shape == Shape.HELD ? FX_GRIND : unlocked() ? FX_HIT_BLUE : FX_HIT, at, 1);
            if (m.clip.equals("slam") || m.clip.equals("finish") && i >= 2) {
                Vec3 away = flat(e.position().subtract(position()));
                e.setDeltaMovement(away.x * 0.55, b == m.blows[m.blows.length - 1] || m.clip.equals("slam") ? 0.4 : 0.12, away.z * 0.55);
                e.hurtMarked = true;
            }
            if (is("hubert") && m.state == RAM) {
                Vec3 on = look();
                e.setDeltaMovement(on.x * 1.1, 0.35, on.z * 1.1);
                e.hurtMarked = true;
            }
            if (m.clip.equals("chains") && held == null) held = e;
            if (m.clip.equals("fan")) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2), this);
        }
        if (any) {
            SoundEvent s = (is("esther") ? ModSounds.INDEX_ESTHER_HIT : is("hubert") ? ModSounds.INDEX_HUBERT_HIT : ModSounds.INDEX_GLORIA_HIT).get();
            sound(s, 0.7f + 0.5f * b.mult, 0.95f + random.nextFloat() * 0.1f);
        }
        if (m.clip.equals("chains") && held != null) {
            // caught: in they go
            LivingEntity h = held;
            wrung = 0;
            say("caught", 1);
            begin(GRIND);
            held = h;
        }
    }

    // ------------------------------------------------------------------ being struck

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (src.getEntity() instanceof IndexMob || state() == UNLOCK || leaving >= 0) return false;
        if (!(src.getEntity() instanceof LivingEntity by)) return super.hurt(src, src.is(DamageTypeTags.IS_FALL) ? 0 : amount);
        boolean close = src.getDirectEntity() == by && distanceTo(by) < 6;
        if (is("esther") && close && !told && state() == IDLE && fighting() && ready.getOrDefault(GUARD, 0) <= 0 && random.nextInt(3) == 0) {
            faceAt(by);
            begin(GUARD);
            k = 3;
        }
        if (is("esther") && state() == GUARD && k >= 2 && k <= 27 && look().dot(flat(by.position().subtract(position()))) > 0.1) {
            Vec3 at = position().add(look().scale(0.6)).add(0, 1.2, 0);
            ((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.15, 0.3, 0.15, 0.5);
            sound(ModSounds.INDEX_PARRY.get(), 1.1f, 1.1f);
            if (close) {
                faceAt(by);
                begin(RIPOSTE);
            }
            return false;
        }
        if (by instanceof ServerPlayer p && !p.isCreative()) dealt.merge(p.getUUID(), amount, Float::sum);
        if (walk != null) walk.struck(by);
        boolean ok = super.hurt(src, amount);
        if (ok && is("gloria") && state() == GRIND && k < 32 && (wrung += amount) >= 14) {
            // enough of that: she lets go
            held = null;
            end();
            sound(ModSounds.INDEX_CHAIN_SNAP.get(), 1.3f, 0.95f);
        }
        return ok;
    }

    @Override
    public boolean canAttack(LivingEntity t) {
        return !(t instanceof IndexMob) && super.canAttack(t);
    }

    @Override
    public void knockback(double strength, double x, double z) {
        if (state() == IDLE) super.knockback(strength * 0.4, x, z);
    }

    /** Beaten: down on a knee, then gone in ink. */
    @Override
    public void die(DamageSource src) {
        super.die(src);
        if (level().isClientSide) return;
        setState(DOWN);
        bar.setVisible(false);
        say("beaten", 2);
        HuntDirector.beaten(this);
    }

    @Override
    protected void tickDeath() {
        if (level().isClientSide) return;
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (++down < DOWN_T) return;
        ink();
        remove(RemovalReason.KILLED);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource src, boolean byPlayer) {
        super.dropCustomDeathLoot(level, src, byPlayer);
        if (!byPlayer) return;
        spawnAtLocation(new ItemStack(Items.GOLD_INGOT, 2 + random.nextInt(4)));
        spawnAtLocation(new ItemStack(Items.PAPER, 1 + random.nextInt(3)));
        if (random.nextInt(3) == 0) spawnAtLocation(new ItemStack(Index.BLINDFOLD.get()));
    }

    // ------------------------------------------------------------------ coming and going

    /** They've done what they came for, or been called off. */
    void leave() {
        if (leaving >= 0) return;
        setState(IDLE);
        held = null;
        bar.setVisible(false);
        leaving = 40;
    }

    /** Somebody they were at has died. */
    void fell(ServerPlayer p) {
        if (gone()) return;
        dealt.remove(p.getUUID());
        if (getLastHurtByMob() == p) setLastHurtByMob(null);
        if (getTarget() == p) setTarget(null);
        if (!p.getUUID().equals(prey)) return;
        say("done", 2);
        leave();
    }

    boolean gone() {
        return isRemoved() || leaving >= 0 || !isAlive();
    }

    void ink() {
        ((ServerLevel) level()).sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + getBbHeight() / 2, getZ(), 40, 0.4, 0.8, 0.4, 0.03);
        playSound(ModSounds.INDEX_INK.get(), 1.2f, 0.9f);
    }

    void vanish() {
        ink();
        discard();
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        bar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bar.removePlayer(p);
    }

    @Override
    public void remove(RemovalReason why) {
        bar.removeAllPlayers();
        super.remove(why);
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    /** (A hunt comes again; a walk ends with the night.) */
    @Override
    public boolean shouldBeSaved() {
        return prey == null && walk == null && super.shouldBeSaved();
    }

    // ------------------------------------------------------------------ small things

    /** FxPayload.INDEX_FX: a burst of petals, a blue ring, a slam (locked, unlocked), a hit (locked, unlocked), a turn of the grinder. */
    public static final int FX_BURST = 0, FX_RING = 1, FX_SLAM = 2, FX_SLAM_BLUE = 3, FX_HIT = 4, FX_HIT_BLUE = 5, FX_GRIND = 6;

    void fx(ServerLevel sl, int what, Vec3 at, double size) {
        Network.sendNear(sl, at, 64, FxPayload.at(FxPayload.INDEX_FX, at).to(look()).data(what | (int) (size * 10) << 4));
    }

    private void shake(ServerLevel sl, double r, double trauma) {
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(this) < r * r)) Network.sendTo(p, FxPayload.at(FxPayload.SHAKE, position()).to(new Vec3(trauma, 0, 0)));
    }

    private void sound(SoundEvent s, float vol, float pitch) {
        level().playSound(null, getX(), getY() + 1, getZ(), s, SoundSource.HOSTILE, vol, pitch);
    }

    static Vec3 flat(Vec3 v) {
        Vec3 d = v.multiply(1, 0, 1);
        return d.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : d.normalize();
    }

    Vec3 look() {
        return Vec3.directionFromRotation(0, state() == IDLE ? getYRot() : faceYaw);
    }

    private void hold() {
        setYRot(faceYaw);
        yBodyRot = faceYaw;
        setYHeadRot(faceYaw);
        setXRot(0);
    }

    void faceAt(LivingEntity t) {
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return;
        faceYaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        hold();
    }

    /** At {@code t} and {@code past} blocks beyond (or that far short), over {@code ticks} ticks, {@code most} blocks of it. */
    private void dash(@Nullable LivingEntity t, double past, int ticks, double most) {
        Vec3 d = t == null ? look().scale(3) : t.position().subtract(position()).multiply(1, 0, 1);
        double far = Math.min(most, d.length() + past + (t == null ? 0 : t.getBbWidth() / 2 * Math.signum(past)));
        if (far < 0.15) return;
        dash = look().scale(far / ticks);                                                     // (the way they're facing: step aside and they go by)
        dashLeft = ticks;
    }

    static void log(String s) {
        ProjectMinecraft.LOGGER.info("Index: " + s);
    }

    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(12);                                  // (her chains)
    }
}
