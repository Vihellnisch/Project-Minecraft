package com.slop.projectminecraft.thumb;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.Fragile;
import com.slop.projectminecraft.abno.toad.ToadEffects;
import com.slop.projectminecraft.middle.Ricardo;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Lei Heng, Capo IIII of the Thumb: tall and broad (drawn {@link #SCALE} times a man), the dadao in his hand, a cigar always
 * going (tools/gen_thumb.py lei_heng).
 * <p>
 * He walks in when he's called (5 Infractions, or a Tigermark Round), sizes you up and talks down to you. The first time you
 * draw blood he says what he thinks of that. His dadao holds {@link #ROUNDS} Tigermark Rounds: each Blast spends some (Burn,
 * Tremor); empty, or the first time he's below 90%, he breaks it open and feeds a strip in (1.5 s, open to you). His moves:
 * Double and Triple Slash - Blast (Tremor, the last cut bursting it); Blasting Shatterslash (crouched, the blade upright, then a
 * propellant dash through you, fire behind); Tanglecleaver (crouched, a gold ring flaring round him, one huge cleave, and then
 * he's Overheated: smoke off the pipes, 2 s open); the Reloading Tiantui Star's Blade (a counter stance: hit him in it and you're
 * cut, then he reloads). Whoever's hurt him most is his Chosen Prey: his big moves go for them.
 * <p>
 * Below 80% every third move is a Tanglecleaver; at 60% he whistles up two Soldati, who stand 6 s and then hand him 8 Savage
 * rounds (kill them first: no rounds); below 40%, with Savage rounds loaded, the Tanglecleaver becomes the
 * Savage Tigerslayer's Perfected Flurry of Blades (six dashing cuts, a burning finisher).
 * <p>
 * At 10% he goes down on one knee and lights a last cigar: hit him and it's finished (the most loot, the Capo's badge); walk
 * away (16 blocks off, or sneak and use on him) and you've spared him: less loot, but he owes you one ({@link Respect#debt}). He
 * gets up and goes after 30 s either way. The Infractions are wiped.
 */
public class LeiHeng extends Monster {
    public static final float SCALE = 1.2f;
    /** The cigar's lit end, from his neck (model units: his left, up, ahead). */
    static final Vec3 CIGAR_TIP = new Vec3(2.0, 0.6, 6.95);
    static final EntityDataAccessor<Byte> ANIM = SynchedEntityData.defineId(LeiHeng.class, EntityDataSerializers.BYTE);
    /** His poses (client LeiHengAnim; timed from {@link #animAt}). */
    public static final int NONE = 0, SIZE = 1, DOUBLE = 2, TRIPLE = 3, SHATTER = 4, TANGLE = 5, OVERHEAT = 6, COUNTER = 7, COUNTER_CUT = 8,
            RELOAD = 9, WHISTLE = 10, FLURRY = 11, KNEEL = 12, SPARED = 13, LEAP = 14, BACK = 15;
    /** His subtitles' speaker (line 9 is never used: it's the name card's, Roland.BANNER) (client BossClient.SPEAKERS); his lines are projectminecraft.boss.lei_heng.line.N. */
    public static final int SPEAKER = 5, LINE_INTRO = 0, LINE_BISCUIT = 1, LINE_RELOAD = 2, LINE_TANGLE = 3, LINE_SUPPORT = 4, LINE_SUPPORT_FAIL = 5,
            LINE_FLURRY = 6, LINE_KNEEL = 7, LINE_FINISH = 8, LINE_SPARE = 16, LINE_GLOAT = 10, LINE_LEAVE = 11, LINE_PREY = 12, LINE_OVERHEAT = 13,
            LINE_COUNTER = 14, LINE_SAVAGE = 15, LINE_HELP = 17, LINE_PAID = 18, LINE_SAVE = 19;
    /** The moves' lengths (ticks). */
    public static final int SIZE_T = 56, DOUBLE_T = 34, TRIPLE_T = 40, SHATTER_T = 44, SH_GO = 22, SH_STOP = 32, TANGLE_T = 46, TG_GO = 24, TG_FLY = 6, TG_HIT = 32, OVERHEAT_T = 40,
            COUNTER_T = 40, COUNTER_CUT_T = 14, RELOAD_T = 30, WHISTLE_T = 22, FLURRY_T = 86, FL_DASH = 10, FL_GO = 3, FL_SLAM = 66, CHOICE_T = 600, SPARED_T = 70, LEAP_T = 14,
            BACK_T = 12;
    public static final int ROUNDS = 12, SAVAGE = 8;
    static final double TANGLE_R = 6.5, SPARE_R = 16;
    static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0f, 0.78f, 0.25f), 1.6f),
            EMBER = new DustParticleOptions(new Vector3f(1.0f, 0.35f, 0.1f), 1.3f);

    enum Act { STROLL, NONE, SIZE, DOUBLE, TRIPLE, SHATTER, TANGLE, OVERHEAT, COUNTER, COUNTER_CUT, RELOAD, SUPPORT, FLURRY, YIELD, SPARED, LEAVE, LEAP, BACK,
        HELP, RESCUE }

    /** The player he's come for (not saved past a restart: he's simply here then). */
    @Nullable public UUID hunting;
    /** (Client: when his pose last changed, in his ticks; the pose he was in then, to blend from; the pose last drawn.) */
    public int animAt;
    @Nullable public float[] blendFrom, shown;
    /** (Client: the dadao's turn in his grip, so its edge leads the cut; when that was last worked out.) */
    public float bladeRoll, rollAge;

    Act act = Act.STROLL;
    int actTick, wait, idle, recent, recentAt, sinceBig, shatterCd = 60, counterCd = 160, leapCd;
    int rounds = ROUNDS, savage;
    boolean reloaded90, supportCalled, saidBiscuit, saidPrey, saidSavage, finishing;
    @Nullable LivingEntity lockOn;
    Vec3 dashDir = Vec3.ZERO;
    final Set<UUID> struck = new HashSet<>();
    final Map<UUID, Float> dealt = new HashMap<>();
    @Nullable UUID prey, winner;
    final List<UUID> supporters = new ArrayList<>();
    int counterAt = -1;
    @Nullable LivingEntity counterOn;
    /** (Tours: he only does what he's told.) */
    public boolean tourHold;
    /** Here only to pay his debt (LeiHengDebt): untouchable, no bar, gone when it's done; and whose debt it is. */
    boolean helper;
    @Nullable UUID helping;

    private final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(
            Component.translatable("projectminecraft.boss.lei_heng.bar"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10));

    public LeiHeng(EntityType<? extends LeiHeng> type, Level level) {
        super(type, level);
        xpReward = 80;
        setPersistenceRequired();
        bar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ARMOR, 10)
                .add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.85).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ANIM, (byte) NONE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ANIM.equals(key)) {
            animAt = tickCount;
            blendFrom = shown == null ? null : shown.clone();
        }
    }

    public int anim() {
        return entityData.get(ANIM);
    }

    void setAnim(int a) {
        entityData.set(ANIM, (byte) a);
        animAt = tickCount;
    }

    /** (Tours and logs.) */
    public String act() {
        return act.name().toLowerCase(java.util.Locale.ROOT);
    }

    public boolean helper() {
        return helper;
    }

    public int rounds() {
        return rounds;
    }

    public int savage() {
        return savage;
    }

    @Nullable
    public UUID prey() {
        return prey;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // the cigar: a thin wisp of smoke rising off its tip (where the tip is as his head turns: tools/gen_thumb_wear add_cigar)
        if (level().isClientSide && tickCount % 7 == 0 && !isInvisible()) {
            Vec3 tip = CIGAR_TIP.scale(SCALE / 16f).xRot(-getXRot() * Mth.DEG_TO_RAD).yRot(-yHeadRot * Mth.DEG_TO_RAD);
            double nx = getX() + tip.x, ny = getY() + 1.5 * SCALE + tip.y, nz = getZ() + tip.z;
            level().addParticle(ParticleTypes.WHITE_SMOKE, nx, ny, nz, (random.nextDouble() - 0.5) * 0.004, 0.012 + random.nextDouble() * 0.008,
                    (random.nextDouble() - 0.5) * 0.004);
        }
    }

    // ------------------------------------------------------------------ talking, sounds

    void say(ServerLevel sl, int line) {
        Network.sendNear(sl, position(), 96, FxPayload.at(FxPayload.BOSS_SAY, getEyePosition()).to(new Vec3(SPEAKER, 0, 0)).data(line));
    }

    /** His line in their chat too (the ones that matter). */
    static void tell(ServerPlayer p, int line) {
        p.sendSystemMessage(Component.translatable("entity.projectminecraft.lei_heng").append(": \"")
                .append(Component.translatable("projectminecraft.boss.lei_heng.line." + line)).append("\"").withStyle(ChatFormatting.GOLD));
    }

    void sound(ServerLevel sl, SoundEvent s, float vol, float pitch) {
        sl.playSound(null, getX(), getY() + 1, getZ(), s, SoundSource.HOSTILE, vol, pitch);
    }

    /** The rounds, the Savage rounds and who's his prey, for the HUD of everyone near (data: rounds, savage, prey bit, on bit). */
    void hud(ServerLevel sl) {
        int base = rounds | savage << 5 | 1 << 11;
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(this) < 48 * 48))
            Network.sendTo(p, FxPayload.at(FxPayload.THUMB_ROUNDS, position()).data(base | (p.getUUID().equals(prey) ? 1 << 10 : 0)));
    }

    void hudOff(ServerLevel sl) {
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(this) < 64 * 64)) Network.sendTo(p, FxPayload.at(FxPayload.THUMB_ROUNDS, position()).data(0));
    }

    // ------------------------------------------------------------------ the fight

    @Nullable
    ServerPlayer huntee() {
        return hunting != null && level() instanceof ServerLevel sl && sl.getEntity(hunting) instanceof ServerPlayer p ? p : null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel sl = (ServerLevel) level();
        // (anyone gone through a portal is out of his reach)
        if (lockOn != null && lockOn.level() != sl) lockOn = null;
        if (counterOn != null && counterOn.level() != sl) counterOn = null;
        if (helper) {
            helpTick(sl);
            return;
        }
        bar.setProgress(getHealth() / getMaxHealth());
        shatterCd--;
        leapCd--;
        counterCd--;
        if (tickCount - recentAt > 60) recent = 0;
        if (act == Act.YIELD) {
            yieldTick(sl);
            return;
        }
        if (act == Act.SPARED || act == Act.LEAVE) {
            leaveTick(sl);
            return;
        }
        if (bar.isVisible() && tickCount % 20 == 0) hud(sl);
        if (tickCount % 40 == 0) choosePrey(sl);
        LivingEntity t = pick(sl);
        if (act == Act.LEAVE) return;              // (he's just won and is going: no move to run this tick)
        setTarget(t);
        if (act == Act.STROLL) {
            stroll(sl, t);
            return;
        }
        if (act != Act.NONE) {
            actTick++;
            run(sl, t);
            return;
        }
        if (t == null) {
            getNavigation().stop();
            if (!tourHold && ++idle > 600) leave(sl);
            return;
        }
        idle = 0;
        if (tourHold) {
            getNavigation().stop();
            getLookControl().setLookAt(t);
            return;
        }
        choose(sl, t);
    }

    /** Coming in: an unhurried walk up to them, the cigar going; near enough, he stops to size them up. */
    void stroll(ServerLevel sl, @Nullable LivingEntity t) {
        if (t == null) {
            if (!tourHold && ++idle > 600) leave(sl);
            return;
        }
        getLookControl().setLookAt(t);
        if (distanceTo(t) > 9) {
            if (tickCount % 10 == 0) getNavigation().moveTo(t, 0.8);
            return;
        }
        begin(Act.SIZE, SIZE);
    }

    /** Who he's fighting: whoever he's at, else the one he came for, else whoever last hit him. */
    @Nullable
    LivingEntity pick(ServerLevel sl) {
        ServerPlayer h = huntee();
        if (h != null && h.isDeadOrDying() && act != Act.LEAVE) {
            say(sl, LINE_GLOAT);
            tell(h, LINE_GLOAT);
            ServerPlayer next = null;
            for (UUID u : dealt.keySet())
                if (sl.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p && p != h && fair(p) && (next == null || dealt.get(u) > dealt.get(next.getUUID()))) next = p;
            if (next == null) {
                leave(sl, false);
                return null;
            }
            hunting = next.getUUID();                 // (someone else is still at him)
            setTarget(next);
            return next;
        }
        LivingEntity t = getTarget();
        if (fair(t)) return t;
        if (fair(h)) return h;
        LivingEntity last = getLastHurtByMob();
        return fair(last) ? last : null;
    }

    boolean fair(@Nullable LivingEntity e) {
        return e != null && e.isAlive() && e.level() == level() && !thumb(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())) && distanceToSqr(e) < 48 * 48;
    }

    static boolean thumb(Entity e) {
        return e instanceof LeiHeng || e instanceof ThumbSoldato;
    }

    /** Chosen Prey: whoever's dealt him the most (and is still about). */
    void choosePrey(ServerLevel sl) {
        UUID best = null;
        float most = 0;
        for (var en : dealt.entrySet())
            if (en.getValue() > most && sl.getEntity(en.getKey()) instanceof LivingEntity e && fair(e)) {
                most = en.getValue();
                best = en.getKey();
            }
        if (best == null || best.equals(prey)) return;
        prey = best;
        if (!saidPrey && act == Act.NONE) {
            saidPrey = true;
            say(sl, LINE_PREY);
        }
        hud(sl);
    }

    /** His big moves' target: his Chosen Prey if in reach, else whoever he's at. */
    @Nullable
    LivingEntity bigTarget(ServerLevel sl, @Nullable LivingEntity t) {
        if (prey != null && sl.getEntity(prey) instanceof LivingEntity e && fair(e) && distanceTo(e) < 24) return e;
        return t;
    }

    float hp() {
        return getHealth() / getMaxHealth();
    }

    void choose(ServerLevel sl, LivingEntity t) {
        getLookControl().setLookAt(t);
        if (wait > 0) {
            wait--;
            approach(t, 3.0);
            return;
        }
        double d = distanceTo(t);
        LivingEntity big = bigTarget(sl, t);
        double bd = big == null ? 99 : distanceTo(big);
        if (rounds <= 0) begin(Act.RELOAD, RELOAD);
        else if (!reloaded90 && hp() < 0.9f) {
            reloaded90 = true;
            begin(Act.RELOAD, RELOAD);
        } else if (hp() < 0.6f && !supportCalled) begin(Act.SUPPORT, WHISTLE);
        else if (hp() < 0.8f && sinceBig >= 2 && bd < 10) {
            lockOn = big;
            if (hp() < 0.4f && savage > 0) begin(Act.FLURRY, FLURRY);
            else begin(Act.TANGLE, TANGLE);
        } else if (recent >= 4 && counterCd <= 0) begin(Act.COUNTER, COUNTER);
        else if (shatterCd <= 0 && bd > 4.5 && bd < 15) {
            lockOn = big;
            begin(Act.SHATTER, SHATTER);
        } else if (d < 3.8) begin(random.nextFloat() < 0.4f ? Act.TRIPLE : Act.DOUBLE, 0);
        else if (d > 4.5 && d < 13 && leapCd <= 0 && onGround()) {
            lockOn = t;
            begin(Act.LEAP, LEAP);
        } else approach(t, 3.0);
    }

    void begin(Act a, int pose) {
        act = a;
        actTick = 0;
        counterAt = -1;
        counterOn = null;
        struck.clear();
        if (a == Act.DOUBLE) pose = DOUBLE;
        if (a == Act.TRIPLE) pose = TRIPLE;
        setAnim(pose);
        getNavigation().stop();
        switch (a) {
            case DOUBLE, TRIPLE -> sinceBig++;
            case SHATTER -> {
                sinceBig++;
                shatterCd = 200;
            }
            case TANGLE, FLURRY -> sinceBig = 0;
            case COUNTER -> counterCd = 300;
            case LEAP -> leapCd = 50;
            case SUPPORT -> supportCalled = true;
            default -> {}
        }
    }

    void end() {
        act = Act.NONE;
        setAnim(NONE);
        setNoGravity(false);
        lockOn = null;
        wait = 8 + random.nextInt(14);
    }

    /** (Tours: start one of his moves now, at {@code t}.) */
    public void force(String move, @Nullable LivingEntity t) {
        tourHold = true;
        if (t != null) {
            setTarget(t);
            lockOn = t;
        }
        switch (move) {
            case "size" -> begin(Act.SIZE, SIZE);
            case "double" -> begin(Act.DOUBLE, DOUBLE);
            case "triple" -> begin(Act.TRIPLE, TRIPLE);
            case "shatter" -> begin(Act.SHATTER, SHATTER);
            case "tangle" -> begin(Act.TANGLE, TANGLE);
            case "counter" -> begin(Act.COUNTER, COUNTER);
            case "reload" -> begin(Act.RELOAD, RELOAD);
            case "support" -> begin(Act.SUPPORT, WHISTLE);
            case "leap" -> begin(Act.LEAP, LEAP);
            case "back" -> begin(Act.BACK, BACK);
            case "flurry" -> {
                savage = SAVAGE;
                begin(Act.FLURRY, FLURRY);
            }
            default -> {}
        }
    }

    void run(ServerLevel sl, @Nullable LivingEntity t) {
        switch (act) {
            case SIZE -> sizeUp(sl, t);
            case DOUBLE -> slashes(sl, t, new int[]{12, 21}, DOUBLE_T);
            case TRIPLE -> slashes(sl, t, new int[]{7, 15, 26}, TRIPLE_T);
            case SHATTER -> shatter(sl);
            case TANGLE -> tangle(sl);
            case OVERHEAT -> overheat(sl);
            case COUNTER -> counter(sl);
            case COUNTER_CUT -> counterCut(sl);
            case RELOAD -> reload(sl);
            case SUPPORT -> support(sl, t);
            case FLURRY -> flurry(sl);
            case LEAP -> leap(sl);
            case BACK -> back(sl);
            default -> end();
        }
    }

    void approach(LivingEntity t, double near) {
        if (distanceTo(t) > near) {
            if (tickCount % 5 == 0) getNavigation().moveTo(t, 1.1);
        } else getNavigation().stop();
    }

    float yawTo(Vec3 v) {
        return (float) Math.toDegrees(Math.atan2(v.z - getZ(), v.x - getX())) - 90f;
    }

    void face(@Nullable LivingEntity t) {
        if (t == null) return;
        float yaw = yawTo(t.position());
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
        getLookControl().setLookAt(t);
    }

    void lunge(@Nullable LivingEntity t, double k) {
        if (t == null) return;
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-3) return;
        double dist = d.length();
        d = d.normalize().scale(Math.min(k, Math.max(0, dist - 2.2) * 0.35));
        setDeltaMovement(d.x, 0.08, d.z);
        hasImpulse = true;
    }

    Vec3 ahead(double by) {
        return position().add(Vec3.directionFromRotation(0, getYRot()).scale(by));
    }

    float dmg(float base) {
        return base * 0.75f * Config.LEI_HENG_DAMAGE.get().floatValue();      // (x0.75 after the playtest, like Ricardo)
    }

    boolean strike(LivingEntity e, float base, double push, double lift) {
        e.invulnerableTime = 0;
        if (!e.hurt(damageSources().mobAttack(this), dmg(base))) return false;
        Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() > 1e-4) d = d.normalize();
        e.push(d.x * push, lift, d.z * push);
        e.hurtMarked = true;
        return true;
    }

    /** Who's in reach: within {@code r} of {@code c}, in front of him by {@code cone} (dot; below -1, all round). Never the Thumb, never villagers. */
    List<LivingEntity> victims(Vec3 c, double r, double cone) {
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r + 3), e -> {
            if (e == this || !e.isAlive() || thumb(e) || e instanceof net.minecraft.world.entity.npc.AbstractVillager
                    || e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
            Vec3 d = e.position().subtract(c).multiply(1, 0, 1);
            if (d.length() > r + e.getBbWidth() / 2 || Math.abs(e.getY() - c.y) > 3.5) return false;
            return cone < -1 || d.lengthSqr() < 0.04 || d.normalize().dot(f) >= cone;
        });
    }

    /** Spends {@code n} Tigermark Rounds (as many as he has); how many went. */
    int spend(ServerLevel sl, int n) {
        int k = Math.min(n, rounds);
        rounds -= k;
        if (k > 0) hud(sl);
        return k;
    }

    /** A Blast going off at the blade: the propellant's bang and flash. */
    void blast(ServerLevel sl, Vec3 at, float size) {
        sl.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, (int) (10 * size), 0.3 * size, 0.3 * size, 0.3 * size, 0.08);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, (int) (5 * size), 0.25 * size, 0.25 * size, 0.25 * size, 0.03);
        sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.THUMB_BLAST.get(), SoundSource.HOSTILE, 1.4f, 0.95f + sl.random.nextFloat() * 0.1f);
    }

    void cutFx(ServerLevel sl, LivingEntity e, boolean big) {
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0);
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        sl.sendParticles(big ? ParticleTypes.CRIT : ParticleTypes.DAMAGE_INDICATOR, c.x, c.y, c.z, big ? 12 : 4, 0.25, 0.25, 0.25, 0.2);
    }

    void shake(ServerLevel sl, double r, double trauma) {
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(this) < r * r))
            Network.sendTo(p, FxPayload.at(FxPayload.SHAKE, position()).to(new Vec3(trauma, 0, 0)));
    }

    // ------------------------------------------------------------------ his moves

    /** Sizing them up: stops, takes the cigar from his lips, the blade onto his shoulder, a word. Then the bar's up. */
    void sizeUp(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        face(t);
        if (k == 6) sound(sl, ModSounds.THUMB_LIGHTER.get(), 0.8f, 1f);
        if (k == 14) {
            say(sl, LINE_INTRO);
            if (t instanceof ServerPlayer p) tell(p, LINE_INTRO);
            bar.setVisible(true);
            Network.sendNear(sl, position(), 64, FxPayload.at(FxPayload.BOSS_SAY, getEyePosition()).to(new Vec3(SPEAKER, 0, 0)).data(com.slop.projectminecraft.boss.Roland.BANNER));
            hud(sl);
        }
        if (k >= SIZE_T) end();
    }

    /** Double / Triple Slash - Blast: lunging cuts that put Tremor on; the last one's a Blast that spends a round and bursts it. */
    void slashes(ServerLevel sl, @Nullable LivingEntity t, int[] hits, int len) {
        int k = actTick;
        for (int i = 0; i < hits.length; i++) {
            int h = hits[i];
            boolean last = i == hits.length - 1;
            if (k == h - 5) face(t);
            boolean launch = last || (i == 0 && hits.length == 3);
            if (launch && k < h - 3 && k >= h - 6) {
                face(t);
                cracks(sl);
            }
            if (k == h - 3) {
                if (last) blastHit = spend(sl, 1) > 0;
                if (launch) vent(sl, toward(t), last && blastHit ? 1f : 0.5f);
                lunge(t, launch ? (last && blastHit ? 1.05 : 0.9) : 0.55);
                sound(sl, ModSounds.THUMB_CUT.get(), 1.1f, last ? 0.9f : 1f + 0.06f * i);
            }
            if (k == h) {
                boolean blasting = last && blastHit;
                if (blasting) blast(sl, ahead(1.6).add(0, 1.2, 0), 0.8f);
                for (LivingEntity e : victims(position(), 3.8, 0.15)) {
                    if (!strike(e, blasting ? 9 : 6, blasting ? 0.9 : 0.3, blasting ? 0.3 : 0.05)) continue;
                    ToadEffects.addTremor(e, 2);
                    if (blasting) {
                        ThumbEffects.burn(e, 2, 3);
                        ToadEffects.tremorBurst(e, this);
                    }
                    cutFx(sl, e, blasting);
                }
            }
        }
        if (k >= len) {
            if (!tourHold && random.nextFloat() < 0.6f) begin(Act.BACK, BACK);
            else end();
        }
    }

    /** The leap in (his 'move' pose): crouch, then a low flying dash that lands him just short of them. */
    void leap(ServerLevel sl) {
        int k = actTick;
        if (k <= 2) face(lockOn);
        if (k == 2) {
            Vec3 d = lockOn == null ? Vec3.directionFromRotation(0, getYRot()) : lockOn.position().subtract(position()).multiply(1, 0, 1);
            dashDir = d.lengthSqr() < 1e-3 ? Vec3.directionFromRotation(0, getYRot()) : d.normalize();
            dashSpeed = Mth.clamp((d.length() - 2.4) / 7.0, 0.35, 1.5);
            sound(sl, ModSounds.THUMB_CUT.get(), 0.9f, 0.85f);
            sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 8, 0.4, 0.05, 0.4, 0.04);
        }
        // (a glide along the ground, not a hop: straight at them, stopping just short)
        if (k >= 2 && k < 9) {
            if (lockOn != null && distanceTo(lockOn) < 2.4) dashSpeed = 0;
            setDeltaMovement(dashDir.x * dashSpeed, Math.min(0, getDeltaMovement().y), dashDir.z * dashSpeed);
            hasImpulse = true;
            Vec3 b = position().subtract(dashDir.scale(0.8));
            sl.sendParticles(ParticleTypes.CLOUD, b.x, b.y + 0.05, b.z, 1, 0.15, 0, 0.15, 0.01);
            sl.sendParticles(ParticleTypes.SMOKE, b.x, b.y + 0.7, b.z, 2, 0.2, 0.2, 0.2, 0.01);
        }
        if (k == 9) setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
        if (k >= LEAP_T) end();
    }

    /** The slide back after his slashes: low, the coat thrown forward, skidding back to his spot. */
    void back(ServerLevel sl) {
        int k = actTick;
        if (k == 1) {
            Vec3 away = Vec3.directionFromRotation(0, getYRot()).scale(-0.75);
            setDeltaMovement(away.x, 0.12, away.z);
            hasImpulse = true;
        }
        if (k > 1 && k < 9 && onGround()) {
            sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.05, getZ(), 1, 0.2, 0, 0.2, 0.01);
            setDeltaMovement(getDeltaMovement().multiply(0.82, 1, 0.82));
        }
        if (k >= BACK_T) end();
    }

    /** Blasting Shatterslash: crouched, the blade stood upright (a second's warning), then a propellant dash right through them. */
    void shatter(ServerLevel sl) {
        int k = actTick;
        if (k < SH_GO) {
            face(lockOn);
            if (k % 3 == 0) {
                Vec3 h = ahead(0.4).add(0, 2.4 * SCALE, 0);
                sl.sendParticles(EMBER, h.x, h.y, h.z, 3, 0.15, 0.4, 0.15, 0);
            }
            if (k == 4) sound(sl, ModSounds.THUMB_HINGE_OPEN.get(), 1.2f, 1f);
            if (k == 14) sound(sl, ModSounds.THUMB_HISS.get(), 0.8f, 1f);
        }
        if (k == SH_GO) {
            Vec3 d = lockOn == null ? Vec3.directionFromRotation(0, getYRot()) : lockOn.position().subtract(position()).multiply(1, 0, 1);
            dashDir = d.lengthSqr() < 1e-3 ? Vec3.directionFromRotation(0, getYRot()) : d.normalize();
            boolean blasting = spend(sl, 2) > 0;
            if (blasting) blast(sl, position().add(0, 1.2, 0).subtract(dashDir.scale(0.8)), 1.3f);
            sound(sl, ModSounds.THUMB_CUT.get(), 1.4f, 0.85f);
        }
        if (k >= SH_GO && k < SH_STOP) {
            setDeltaMovement(dashDir.x * 1.25, getDeltaMovement().y, dashDir.z * 1.25);
            hasImpulse = true;
            Vec3 b = position().subtract(dashDir.scale(0.6));
            sl.sendParticles(ParticleTypes.FLAME, b.x, b.y + 0.4, b.z, 6, 0.3, 0.3, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.SMOKE, b.x, b.y + 1.0, b.z, 3, 0.3, 0.4, 0.3, 0.02);
            for (LivingEntity e : victims(position(), 2.2, -2)) {
                if (!struck.add(e.getUUID())) continue;
                if (strike(e, 13, 1.1, 0.35)) {
                    ThumbEffects.burn(e, 3, 4);
                    ToadEffects.addTremor(e, 2);
                    cutFx(sl, e, true);
                }
            }
        }
        if (k == SH_STOP) setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
        if (k >= SHATTER_T) end();
    }

    /** Tanglecleaver: crouched, the blade raised high, a gold ring flaring round him; one huge cleave across it all; then Overheated. */
    void tangle(ServerLevel sl) {
        int k = actTick;
        if (k == 1) {
            say(sl, LINE_TANGLE);
            sound(sl, ModSounds.THUMB_MANG.get(), 1.4f, 1f);
        }
        if (k < TG_GO) {
            face(lockOn);
            Vec3 d = toward(lockOn);
            double dist = lockOn == null ? 5 : Math.sqrt(lockOn.distanceToSqr(getX(), lockOn.getY(), getZ()));
            tangleLand = position().add(d.scale(Mth.clamp(dist - 1.5, 1.5, 7)));
            if (k % 2 == 0) Ricardo.ring(sl, GOLD, tangleLand.add(0, 0.15, 0), TANGLE_R * Math.min(1, 0.4 + k / 16.0), 36 + k, k * 0.05);
            if (k == 4) {                                   // (a round fired off the upright blade)
                Vec3 h = position().add(0, 3.4 * SCALE, 0).add(d.scale(0.6));
                sl.sendParticles(EMBER, h.x, h.y, h.z, 16, 0.1, 0.5, 0.1, 0.05);
                sound(sl, ModSounds.THUMB_BLAST.get(), 0.6f, 1.3f);
            }
            if (k >= 11) cracks(sl);
            if (k == 20) sound(sl, ModSounds.THUMB_HINGE_CLOSE.get(), 1.4f, 1f);
        }
        if (k == TG_GO) {
            dashDir = toward(lockOn);
            double dist = tangleLand == null ? 5 : Math.sqrt(tangleLand.distanceToSqr(getX(), tangleLand.y, getZ()));
            dashSpeed = dist / TG_FLY;
            vent(sl, dashDir, 1.4f);
            shake(sl, 16, 0.4);
        }
        if (k >= TG_GO && k < TG_GO + TG_FLY) {
            setDeltaMovement(dashDir.x * dashSpeed, 0.02, dashDir.z * dashSpeed);
            hasImpulse = true;
            Vec3 b = position().subtract(dashDir.scale(0.6));
            sl.sendParticles(ParticleTypes.FLAME, b.x, b.y + 0.6, b.z, 6, 0.3, 0.3, 0.3, 0.02);
        }
        if (k == TG_GO + TG_FLY) setDeltaMovement(getDeltaMovement().multiply(0.1, 1, 0.1));
        if (k == TG_HIT) {
            int spent = spend(sl, 3);
            float pow = 0.55f + 0.15f * spent;
            blast(sl, ahead(3).add(0, 1, 0), 2f);
            sound(sl, ModSounds.THUMB_CLEAVE.get(), 1.6f, 1f);
            shake(sl, 24, 0.7);
            for (int i = -6; i <= 6; i++) {
                Vec3 a = Vec3.directionFromRotation(0, getYRot() + i * 16f);
                for (double r = 1.5; r <= TANGLE_R; r += 1.2) {
                    Vec3 c = position().add(a.scale(r));
                    sl.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.3, c.z, 1, 0.1, 0.1, 0.1, 0.01);
                }
            }
            for (LivingEntity e : victims(position(), TANGLE_R, -0.25)) {
                if (!strike(e, 22 * pow, 1.4, 0.45)) continue;
                ThumbEffects.burn(e, 3, 5);
                ToadEffects.addTremor(e, 3);
                cutFx(sl, e, true);
            }
        }
        if (k >= TANGLE_T) {
            begin(Act.OVERHEAT, OVERHEAT);
            say(sl, LINE_OVERHEAT);
        }
    }

    /** Overheated: smoke off the pipes, the blade down; 2 s where he's open (takes half again). */
    void overheat(ServerLevel sl) {
        int k = actTick;
        if (k % 3 == 0) {
            Vec3 b = ahead(1.2).add(0, 0.6, 0);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, b.x, b.y, b.z, 3, 0.5, 0.2, 0.5, 0.03);
            sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.8, getZ(), 2, 0.3, 0.3, 0.3, 0.02);
        }
        if (k % 10 == 0) sound(sl, ModSounds.THUMB_HISS.get(), 0.7f, 0.9f + random.nextFloat() * 0.2f);
        if (k >= OVERHEAT_T) end();
    }

    /** The Reloading Tiantui Star's Blade: a counter stance. Hit him in it and he cuts you down, then reloads. */
    void counter(ServerLevel sl) {
        int k = actTick;
        if (k == 1) say(sl, LINE_COUNTER);
        if (getTarget() != null) face(getTarget());
        if (counterAt >= 0 && k >= counterAt) {
            lockOn = counterOn;
            begin(Act.COUNTER_CUT, COUNTER_CUT);
            return;
        }
        if (k >= COUNTER_T) {
            if (rounds < ROUNDS) begin(Act.RELOAD, RELOAD);
            else end();
        }
    }

    void counterCut(ServerLevel sl) {
        int k = actTick;
        if (k == 1) face(lockOn);
        if (k == 2) sound(sl, ModSounds.THUMB_CUT.get(), 1.4f, 0.9f);
        if (k == 4) {
            boolean blasting = spend(sl, 1) > 0;
            if (blasting) blast(sl, ahead(2).add(0, 1.2, 0), 1.2f);
            for (LivingEntity e : victims(position(), 4.5, 0.0))
                if (strike(e, 12, 1.3, 0.4)) {
                    ThumbEffects.burn(e, 3, 4);
                    cutFx(sl, e, true);
                }
        }
        if (k >= COUNTER_CUT_T) begin(Act.RELOAD, RELOAD);
    }

    /** Breaks the dadao open on its hinge and feeds a strip of Tigermark Rounds in (1.5 s; he takes a quarter more meanwhile). */
    void reload(ServerLevel sl) {
        int k = actTick;
        if (k == 1) {
            say(sl, LINE_RELOAD);
            sound(sl, ModSounds.THUMB_HINGE_OPEN.get(), 1.2f, 1f);
        }
        if (k == 10 || k == 14 || k == 18) sound(sl, ModSounds.THUMB_CYLINDER.get(), 1.2f, 0.8f + k * 0.01f);
        if (k == 22) {
            rounds = ROUNDS;
            sound(sl, ModSounds.THUMB_HINGE_CLOSE.get(), 1.3f, 1f);
            hud(sl);
        }
        if (k >= RELOAD_T) end();
    }

    /** Savage Tigermark Support: a whistle, and two Soldati turn up who stand by him 6 s and then hand him 8 Savage rounds. */
    void support(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 2) {
            say(sl, LINE_SUPPORT);
            sound(sl, ModSounds.THUMB_WHISTLE.get(), 2f, 1f);
        }
        if (k == 8) {
            supporters.clear();
            supportAt = tickCount;
            Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-3.5);
            for (int side = -1; side <= 1; side += 2) {
                Vec3 at = position().add(back).add(new Vec3(-back.z, 0, back.x).normalize().scale(2.2 * side));
                List<ThumbSoldato> s = ThumbSpawns.squad(sl, at, 1, null, null);
                for (ThumbSoldato so : s) {
                    so.setNoAi(true);
                    so.support = true;
                    so.setYRot(getYRot());
                    so.setYHeadRot(getYRot());
                    so.yBodyRot = getYRot();
                    supporters.add(so.getUUID());
                    sl.sendParticles(ParticleTypes.CLOUD, so.getX(), so.getY() + 1, so.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
                }
            }
        }
        if (k >= WHISTLE_T) end();
    }

    /** The Soldati standing by with the Savage rounds: 6 s, then they hand them over and join in. Both killed first: none. */
    void supportTick(ServerLevel sl) {
        if (supporters.isEmpty()) return;
        List<ThumbSoldato> alive = new ArrayList<>();
        for (UUID u : supporters) if (sl.getEntity(u) instanceof ThumbSoldato s && s.isAlive()) alive.add(s);
        int since = tickCount - supportAt;
        if (alive.isEmpty()) {
            supporters.clear();
            say(sl, LINE_SUPPORT_FAIL);

            sound(sl, SoundEvents.ANVIL_LAND, 0.8f, 0.6f);
            return;
        }
        for (ThumbSoldato s : alive)
            if (since % 8 == 0) sl.sendParticles(GOLD, s.getX(), s.getY() + 1.2, s.getZ(), 4, 0.3, 0.4, 0.3, 0);
        if (since >= 120) {
            supporters.clear();
            savage = SAVAGE;
            for (ThumbSoldato s : alive) {
                s.setNoAi(false);
                if (getTarget() != null) s.setTarget(getTarget());
            }
            sound(sl, ModSounds.THUMB_PARRY.get(), 1.4f, 0.9f);
            sl.sendParticles(EMBER, getX(), getY() + 1.4, getZ(), 30, 0.5, 0.7, 0.5, 0);
            if (!saidSavage) {
                saidSavage = true;
                say(sl, LINE_SAVAGE);
            }
            hud(sl);
        }
    }

    int supportAt;
    /** Where Tanglecleaver will land him (the ring's drawn there while he charges). */
    @Nullable Vec3 tangleLand;
    double dashSpeed;
    /** Whether the slash's last cut is a Blast (decided at the launch, a round spent). */
    boolean blastHit;

    /** The propellant venting out behind him as he launches: fire and the bang (a round, or just the charge). */
    void vent(ServerLevel sl, Vec3 dir, float size) {
        Vec3 b = position().add(0, 1.0, 0).subtract(dir.scale(0.9));
        sl.sendParticles(ParticleTypes.FLAME, b.x, b.y, b.z, (int) (14 * size), 0.25, 0.3, 0.25, 0.09);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, b.x, b.y, b.z, (int) (6 * size), 0.25, 0.25, 0.25, 0.04);
        sl.playSound(null, b.x, b.y, b.z, ModSounds.THUMB_BLAST.get(), SoundSource.HOSTILE, 0.8f + 0.5f * size, 0.95f + sl.random.nextFloat() * 0.1f);
    }

    Vec3 toward(@Nullable LivingEntity t) {
        Vec3 d = t == null ? Vec3.directionFromRotation(0, getYRot()) : t.position().subtract(position()).multiply(1, 0, 1);
        return d.lengthSqr() < 1e-3 ? Vec3.directionFromRotation(0, getYRot()) : d.normalize();
    }

    /** The crouch's red cracks round his feet. */
    void cracks(ServerLevel sl) {
        sl.sendParticles(EMBER, getX(), getY() + 0.05, getZ(), 3, 0.7, 0, 0.7, 0);
    }

    /** Savage Tigerslayer's Perfected Flurry of Blades: six dashing cuts through them with the Savage rounds, then a burning slam. */
    void flurry(ServerLevel sl) {
        int k = actTick;
        if (k == 1) say(sl, LINE_FLURRY);
        int dash = k / FL_DASH, in = k % FL_DASH;
        if (k < FL_DASH * 6) {
            if (in < FL_GO) {
                face(lockOn);
                cracks(sl);
            }
            if (in == FL_GO) {
                dashDir = toward(lockOn).yRot((dash % 2 == 0 ? 1 : -1) * 0.35f);
                struck.clear();
                boolean round = savage > 0;
                if (round) {
                    savage--;
                    hud(sl);
                }
                vent(sl, dashDir, round ? 0.9f : 0.5f);
                sound(sl, ModSounds.THUMB_CUT.get(), 1.3f, 0.95f + dash * 0.04f);
            }
            if (in >= FL_GO && in <= FL_GO + 4) {
                setDeltaMovement(dashDir.x * 1.1, getDeltaMovement().y, dashDir.z * 1.1);
                hasImpulse = true;
                sl.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.6, getZ(), 4, 0.3, 0.3, 0.3, 0.02);
                for (LivingEntity e : victims(position(), 2.4, -2)) {
                    if (!struck.add(e.getUUID())) continue;
                    if (strike(e, 6, 0.4, 0.15)) {
                        ThumbEffects.burn(e, 1, 2);
                        cutFx(sl, e, false);
                    }
                }
            }
            if (in == FL_GO + 5) setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
        }
        if (k == FL_SLAM - 8) {                      // (a short hop: up a block and a bit, driven down onto the slam)
            face(lockOn);
            setDeltaMovement(0, 0.5, 0);
            hasImpulse = true;
        }
        if (k == FL_SLAM - 3) {
            setDeltaMovement(0, -1.2, 0);
            hasImpulse = true;
        }
        if (k == FL_SLAM) {
            int spent = Math.min(2, savage);
            savage -= spent;
            blast(sl, position().add(0, 0.3, 0), 2.2f);
            shake(sl, 24, 0.8);
            Ricardo.ring(sl, ParticleTypes.FLAME, position().add(0, 0.2, 0), 4.5, 40, 0);
            for (LivingEntity e : victims(position(), 4.8, -2))
                if (strike(e, 16, 1.5, 0.6)) {
                    ThumbEffects.burn(e, 4, 6);
                    cutFx(sl, e, true);
                }
            hud(sl);
        }
        if (k >= FLURRY_T) {
            savage = 0;
            begin(Act.OVERHEAT, OVERHEAT);
        }
    }

    // ------------------------------------------------------------------ taking hits

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || finishing) return super.hurt(src, amount);
        if (helper) return false;
        Entity by = src.getEntity();
        if (act == Act.YIELD) {
            // the choice: a blow from a player finishes him
            if (by instanceof ServerPlayer p && !p.isSpectator() && actTick > 20) finish((ServerLevel) level(), p);
            return false;
        }
        if (act == Act.SPARED || act == Act.LEAVE || isInvulnerable()) return false;
        if (by != null && thumb(by)) return false;
        switch (act) {
            case OVERHEAT -> amount *= 1.5f;
            case RELOAD -> amount *= 1.25f;
            case COUNTER -> {
                amount *= 0.3f;
            }
            default -> {}
        }
        boolean ok = super.hurt(src, amount);
        if (ok && act == Act.COUNTER && counterAt < 0 && by instanceof LivingEntity le && distanceTo(le) < 5) {
            counterAt = actTick + 2;
            counterOn = le;
        }
        if (ok && level() instanceof ServerLevel sl) {
            recent++;
            recentAt = tickCount;
            if (by instanceof LivingEntity le && !thumb(le)) dealt.merge(le.getUUID(), amount, Float::sum);
            if (!bar.isVisible()) {
                bar.setVisible(true);
                hud(sl);
            }
            if (act == Act.STROLL) begin(Act.NONE, NONE);
            if (by instanceof Player && !saidBiscuit && act != Act.YIELD) {
                saidBiscuit = true;
                say(sl, LINE_BISCUIT);
                if (by instanceof ServerPlayer sp) tell(sp, LINE_BISCUIT);
            }
        }
        return ok;
    }

    /** At a tenth of his health he goes down (never dies to a fight unless you finish him: /kill still works). */
    @Override
    protected void actuallyHurt(DamageSource src, float amount) {
        super.actuallyHurt(src, amount);
        float floor = getMaxHealth() * 0.1f;
        if (!level().isClientSide && !finishing && getHealth() <= floor && act != Act.YIELD && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            setHealth(floor);
            startYield((ServerLevel) level(), src.getEntity());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel sl && !supporters.isEmpty()) supportTick(sl);
    }

    // ------------------------------------------------------------------ the debt (LeiHengDebt)

    /** Comes down beside them for one Tanglecleaver at the boss they're fighting. */
    void help(ServerLevel sl, ServerPlayer p, LivingEntity boss) {
        helper = true;
        helping = p.getUUID();
        setInvulnerable(true);
        act = Act.HELP;
        actTick = 0;
        lockOn = boss;
        face(boss);
        setAnim(LEAP);
        setDeltaMovement(0, -0.6, 0);
        sound(sl, ModSounds.THUMB_CUT.get(), 1.2f, 0.85f);
    }

    /** Takes a killing blow off them: in from behind, dashing past them at whatever dealt it. */
    void rescue(ServerLevel sl, ServerPlayer p, LivingEntity from) {
        helper = true;
        helping = p.getUUID();
        setInvulnerable(true);
        act = Act.RESCUE;
        actTick = 0;
        counterAt = -1;
        lockOn = from;
        face(from);
        setAnim(LEAP);
    }

    /** His cut for the one he owes: the Ender Dragon only takes a player's hits (or a blast's), and full only on its head. */
    void cleave(LivingEntity t, @Nullable ServerPlayer p, float amount) {
        if (t instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon)
            dragon.hurt(dragon.head, p != null ? damageSources().playerAttack(p) : damageSources().explosion(this, this), amount);
        else t.hurt(damageSources().mobAttack(this), amount);
    }

    void helpTick(ServerLevel sl) {
        int k = ++actTick;
        ServerPlayer p = helping != null && sl.getEntity(helping) instanceof ServerPlayer sp ? sp : null;
        LivingEntity t = lockOn != null && lockOn.isAlive() ? lockOn : null;
        getNavigation().stop();
        if (t != null) face(t);
        if (act == Act.HELP) {
            if (k > 1 && k < 14 && onGround() && anim() == LEAP) {
                sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 14, 0.6, 0.05, 0.6, 0.05);
                sound(sl, SoundEvents.ANVIL_LAND, 0.6f, 0.6f);
                setAnim(NONE);
            }
            if (k == 6) {
                say(sl, LINE_HELP);
                if (p != null) tell(p, LINE_HELP);
            }
            int at = 14, hit = at + TG_HIT;
            if (k == at) {
                setAnim(TANGLE);
                sound(sl, ModSounds.THUMB_MANG.get(), 1.4f, 1f);
            }
            if (k > at && k < hit && k % 2 == 0) Ricardo.ring(sl, GOLD, position().add(0, 0.15, 0), 3.5 * Math.min(1, 0.4 + (k - at) / 20.0), 30 + k, k * 0.05);
            if (k == hit && t != null) {
                blast(sl, ahead(2.5).add(0, 1, 0), 2f);
                shake(sl, 24, 0.6);
                // the cut runs out along the ground to whatever it's aimed at, however far
                Vec3 from = position().add(0, 0.4, 0), to = t.position().add(0, t.getBbHeight() * 0.4, 0);
                for (double f = 0; f <= 1; f += 0.04) {
                    Vec3 c = from.lerp(to, f);
                    sl.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 2, 0.15, 0.15, 0.15, 0.01);
                    sl.sendParticles(GOLD, c.x, c.y, c.z, 1, 0.1, 0.1, 0.1, 0);
                }
                t.invulnerableTime = 0;
                float hp = t.getHealth();
                cleave(t, p, LeiHengDebt.CLEAVE);
                ThumbEffects.burn(t, 3, 5);
                cutFx(sl, t, true);
                blast(sl, to, 1.6f);
                ProjectMinecraft.LOGGER.info("Thumb: Lei Heng's Tanglecleaver takes {} off {}", String.format("%.1f", hp - t.getHealth()), t.getName().getString());
            }
            if (k == at + TANGLE_T) {
                setAnim(NONE);
                say(sl, LINE_PAID);
                if (p != null) tell(p, LINE_PAID);
            }
            if (k >= at + TANGLE_T + 24 || t == null && k > hit) poof(sl);
            return;
        }
        if (act == Act.RESCUE) {
            Vec3 d = t == null ? Vec3.directionFromRotation(0, getYRot()) : t.position().subtract(position()).multiply(1, 0, 1);
            d = d.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, getYRot()) : d.normalize();
            int cut = counterAt;
            if (k == 3) {
                // the leap in: low and fast, at them
                double dist = t == null ? 3 : distanceTo(t);
                double v = Mth.clamp((dist - 2.4) / 5.5, 0.45, 1.9);
                setDeltaMovement(d.x * v, 0.28, d.z * v);
                hasImpulse = true;
                sound(sl, ModSounds.THUMB_CUT.get(), 1.2f, 0.85f);
            }
            if (k > 3 && k < 16 && cut < 0) {
                Vec3 b = position().subtract(d.scale(0.8));
                sl.sendParticles(ParticleTypes.SMOKE, b.x, b.y + 0.9, b.z, 2, 0.2, 0.3, 0.2, 0.01);
                if (t == null || distanceTo(t) < 3.2 || k == 15) {
                    counterAt = cut = k;
                    setDeltaMovement(getDeltaMovement().multiply(0.25, 1, 0.25));
                    setAnim(COUNTER_CUT);
                }
            }
            if (cut >= 0 && k == cut + 4) {
                if (t != null) {
                    // (out of reach, a ranged one: the cut flies the rest of the way)
                    if (distanceTo(t) > 3.6) {
                        Vec3 from = position().add(0, 1.1, 0), to = t.position().add(0, t.getBbHeight() * 0.5, 0);
                        for (double f = 0; f <= 1; f += 0.05) {
                            Vec3 c = from.lerp(to, f);
                            sl.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 1, 0.1, 0.1, 0.1, 0.01);
                            sl.sendParticles(GOLD, c.x, c.y, c.z, 1, 0.08, 0.08, 0.08, 0);
                        }
                    }
                    t.invulnerableTime = 0;
                    cleave(t, p, LeiHengDebt.SAVE_CUT);
                    t.setDeltaMovement(d.x * 1.6, 0.5, d.z * 1.6);
                    t.hurtMarked = true;
                    ThumbEffects.burn(t, 4, 4);
                    cutFx(sl, t, true);
                }
                blast(sl, ahead(1.8).add(0, 1.2, 0), 1.2f);
                sound(sl, ModSounds.THUMB_CUT.get(), 1.4f, 0.9f);
            }
            if (cut >= 0 && k == cut + 6) {
                say(sl, LINE_SAVE);
                if (p != null) tell(p, LINE_SAVE);
            }
            // then the slide back, and off in his smoke
            if (cut >= 0 && k == cut + 16) {
                setAnim(BACK);
                setDeltaMovement(-d.x * 0.75, 0.12, -d.z * 0.75);
                hasImpulse = true;
            }
            if (cut >= 0 && k >= cut + 30 || k > 60) poof(sl);
            return;
        }
        poof(sl);
    }

    // ------------------------------------------------------------------ the end: finish him, or walk away

    /** (Commands: he goes down before them, and is finished or spared.) False with none near to beat. */
    static boolean win(ServerPlayer p, boolean finished) {
        LeiHeng l = ThumbSpawns.near(p, 64);
        if (l == null || l.helper || l.finishing || l.act == Act.SPARED || l.act == Act.LEAVE) return false;
        l.dealt.merge(p.getUUID(), l.getHealth(), Float::sum);
        l.setHealth(l.getMaxHealth() * 0.1f);
        if (l.act != Act.YIELD) l.startYield(p.serverLevel(), p);
        if (finished) l.finish(p.serverLevel(), p);
        else l.spare(p.serverLevel(), p);
        return true;
    }

    void startYield(ServerLevel sl, @Nullable Entity by) {
        act = Act.YIELD;
        actTick = 0;
        setAnim(KNEEL);
        setNoGravity(false);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        setTarget(null);
        removeAllEffects();
        ServerPlayer w = by instanceof ServerPlayer sp ? sp : null;
        if (w == null && prey != null && sl.getEntity(prey) instanceof ServerPlayer p) w = p;
        if (w == null) w = huntee();
        if (w == null) w = dealt.entrySet().stream().sorted(Map.Entry.<UUID, Float>comparingByValue().reversed())
                .map(en -> sl.getEntity(en.getKey())).filter(en -> en instanceof ServerPlayer sp && sp.isAlive() && !sp.isSpectator())
                .map(en -> (ServerPlayer) en).findFirst().orElse(null);
        if (w == null && sl.getNearestPlayer(this, 32) instanceof ServerPlayer sp && !sp.isCreative()) w = sp;
        winner = w == null ? null : w.getUUID();
        say(sl, LINE_KNEEL);
        if (w != null) tell(w, LINE_KNEEL);
        sound(sl, ModSounds.THUMB_PARRY.get(), 1.2f, 0.9f);
        for (ThumbSoldato s : sl.getEntitiesOfClass(ThumbSoldato.class, getBoundingBox().inflate(40))) {
            s.setTarget(null);
            s.setLastHurtByMob(null);
            s.setNoAi(false);
        }
        supporters.clear();
        ProjectMinecraft.LOGGER.info("Thumb: Lei Heng goes down before {}", w == null ? "nobody" : w.getName().getString());
    }

    @Nullable
    ServerPlayer winner(ServerLevel sl) {
        return winner != null && sl.getEntity(winner) instanceof ServerPlayer p ? p : null;
    }

    void yieldTick(ServerLevel sl) {
        int k = ++actTick;
        ServerPlayer w = winner(sl);
        getNavigation().stop();
        if (w != null) getLookControl().setLookAt(w);
        if (k == 30) sound(sl, ModSounds.THUMB_LIGHTER.get(), 1f, 1f);
        if (w != null && k % 40 == 10) w.displayClientMessage(Component.translatable("msg.projectminecraft.thumb.choice").withStyle(ChatFormatting.GOLD), true);
        // walking away: well off, or gone (or the time's up)
        if (k > 20 && (w == null || !w.isAlive() || w.distanceToSqr(this) > SPARE_R * SPARE_R || k >= CHOICE_T)) spare(sl, w);
    }

    /** Sneaking and using on him: walking away, said to his face. */
    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (act == Act.YIELD && p.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND && actTick > 20) {
            if (p instanceof ServerPlayer sp && level() instanceof ServerLevel sl) {
                winner = sp.getUUID();
                spare(sl, sp);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(p, hand);
    }

    /** Finished: the clean cut, his last words, the most loot. */
    void finish(ServerLevel sl, ServerPlayer p) {
        winner = p.getUUID();
        loot(sl, p, true);
        say(sl, LINE_FINISH);
        tell(p, LINE_FINISH);
        blast(sl, position().add(0, 1, 0), 1.2f);
        hudOff(sl);
        finishing = true;
        invulnerableTime = 0;
        super.hurt(damageSources().playerAttack(p), getHealth() + 1000);
        ProjectMinecraft.LOGGER.info("Thumb: {} finished Lei Heng", p.getName().getString());
        com.slop.projectminecraft.pinky.PinkyData.notice(p);           // (the Tiantui seat stands empty: the Pinky takes note)
    }

    /** Spared: he laughs, insulted and impressed; less loot, and he owes them one. Then up and off. */
    void spare(ServerLevel sl, @Nullable ServerPlayer w) {
        if (w != null) {
            loot(sl, w, false);
            Respect.setDebt(w, true);
            tell(w, LINE_SPARE);
        }
        say(sl, LINE_SPARE);
        act = Act.SPARED;
        actTick = 0;
        setAnim(SPARED);
        setInvulnerable(true);
        hudOff(sl);
        bar.setVisible(false);
        ProjectMinecraft.LOGGER.info("Thumb: {} spared Lei Heng", w == null ? "nobody" : w.getName().getString());
    }

    /**
     * What he leaves: finished, Thumb Thread (3 the first win, 1 after), the Capo IIII badge, a piece or two of the suit and
     * Tigermark Rounds; spared, Thread (2, then 1), a round, and the badge only from the second time on. The Infractions are wiped.
     */
    void loot(ServerLevel sl, ServerPlayer w, boolean finished) {
        CompoundTag t = Respect.data(w);
        int wins = t.getInt("wins"), spares = t.getInt("spares");
        if (finished) {
            give(sl, w, ModItems.THUMB_THREAD.get(), wins + spares == 0 ? 3 : 1);
            give(sl, w, ModItems.THUMB_BADGE_CAPO.get(), 1);
            var suit = new ArrayList<>(ThumbGear.suitPieces());
            java.util.Collections.shuffle(suit, new java.util.Random(random.nextLong()));
            for (int i = 0, n = 1 + random.nextInt(2); i < n; i++) give(sl, w, suit.get(i).get(), 1);
            give(sl, w, ModItems.TIGERMARK_ROUND.get(), 2 + random.nextInt(2));
        } else {
            give(sl, w, ModItems.THUMB_THREAD.get(), wins + spares == 0 ? 2 : 1);
            if (spares > 0) give(sl, w, ModItems.THUMB_BADGE_CAPO.get(), 1);
            give(sl, w, ModItems.TIGERMARK_ROUND.get(), 1);
        }
        boolean carded = t.getBoolean("carded");
        Respect.edit(w, e -> {
            e.putInt(finished ? "wins" : "spares", (finished ? wins : spares) + 1);
            e.putBoolean("beaten", true);
            e.putBoolean("carded", true);
        });
        Respect.set(w, 0);
        if (!carded && !w.getInventory().contains(new ItemStack(ModItems.BUS_CARD.get()))) give(sl, w, ModItems.BUS_CARD.get(), 1);
        com.slop.projectminecraft.identity.Identity.firstVision(w, com.slop.projectminecraft.identity.Identity.THUMB);
        ThumbSpawns.reset(w);
        for (ServerPlayer h : com.slop.projectminecraft.identity.Identity.helpers(sl, dealt, w, this)) {
            if (!Respect.data(h).getBoolean("carded")) {
                Respect.edit(h, e -> e.putBoolean("carded", true));
                if (!h.getInventory().contains(new ItemStack(ModItems.BUS_CARD.get()))) give(sl, h, ModItems.BUS_CARD.get(), 1);
            }
            com.slop.projectminecraft.identity.Identity.firstVision(h, com.slop.projectminecraft.identity.Identity.THUMB);
        }
    }

    /** Dropped at his feet, tossed their way (or at theirs, if they walked off): theirs alone to pick up. */
    void give(ServerLevel sl, ServerPlayer w, Item item, int n) {
        if (w.distanceToSqr(this) > 12 * 12) {
            ItemEntity e = new ItemEntity(sl, w.getX(), w.getY() + 0.5, w.getZ(), new ItemStack(item, n));
            e.setTarget(w.getUUID());
            e.setNoPickUpDelay();
            sl.addFreshEntity(e);
            return;
        }
        ItemEntity e = new ItemEntity(sl, getX(), getY() + 0.8, getZ(), new ItemStack(item, n));
        Vec3 d = w.position().subtract(position()).multiply(1, 0, 1);
        double dist = Math.min(8, d.length());
        d = dist < 1e-3 ? Vec3.ZERO : d.normalize().scale(dist / 15);
        e.setDeltaMovement(d.x + (random.nextDouble() - 0.5) * 0.04, 0.3, d.z + (random.nextDouble() - 0.5) * 0.04);
        e.setTarget(w.getUUID());
        e.setPickUpDelay(15);
        sl.addFreshEntity(e);
    }

    /** Nobody worth his rounds (or he got them): off he goes. */
    void leave(ServerLevel sl) {
        leave(sl, true);
    }

    void leave(ServerLevel sl, boolean talk) {
        if (act == Act.LEAVE) return;
        act = Act.LEAVE;
        actTick = 0;
        setAnim(NONE);
        setInvulnerable(true);
        setNoGravity(false);
        hudOff(sl);
        bar.setVisible(false);
        if (talk && (huntee() == null || !huntee().isAlive())) say(sl, LINE_LEAVE);
        walkOff(getTarget() != null ? getTarget() : huntee());
        setTarget(null);
    }

    void walkOff(@Nullable LivingEntity from) {
        Vec3 away = from == null ? ahead(-20) : position().add(position().subtract(from.position()).multiply(1, 0, 1).normalize().scale(24));
        getNavigation().moveTo(away.x, away.y, away.z, 0.9);
    }

    void leaveTick(ServerLevel sl) {
        int k = ++actTick;
        if (act == Act.SPARED) {
            if (k == 40) {
                setAnim(NONE);
                walkOff(winner(sl));
            }
            if (k >= SPARED_T + 80) poof(sl);
            return;
        }
        if (k >= 100) poof(sl);
    }

    void poof(ServerLevel sl) {
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 30, 0.4, 0.9, 0.4, 0.02);
        sl.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        for (ThumbSoldato s : sl.getEntitiesOfClass(ThumbSoldato.class, getBoundingBox().inflate(48), s -> !helper && s.getTarget() == null)) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, s.getX(), s.getY() + 1, s.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
            s.discard();
        }
        discard();
    }

    // ------------------------------------------------------------------ the bar, leaving the world, saving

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
        if (level() instanceof ServerLevel sl) {
            hudOff(sl);
            for (UUID u : supporters) if (sl.getEntity(u) instanceof ThumbSoldato s) s.setNoAi(false);
        }
        super.remove(why);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (hunting != null) t.putUUID("Hunting", hunting);
        t.putInt("Rounds", rounds);
        t.putBoolean("Reloaded90", reloaded90);
        t.putBoolean("Support", supportCalled);
        t.putBoolean("Helper", helper);
        if (act == Act.SPARED || act == Act.LEAVE) t.putBoolean("Leaving", true);
        if (act == Act.YIELD) t.putBoolean("Yield", true);
        if (winner != null) t.putUUID("Winner", winner);
        com.slop.projectminecraft.identity.Identity.saveDealt(t, dealt);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        hunting = t.hasUUID("Hunting") ? t.getUUID("Hunting") : null;
        rounds = t.contains("Rounds") ? t.getInt("Rounds") : ROUNDS;
        reloaded90 = t.getBoolean("Reloaded90");
        supportCalled = t.getBoolean("Support");
        helper = t.getBoolean("Helper");      // (a helper saved mid-help just goes)
        // a move cut short by a save: he's simply here, mid-fight
        act = Act.NONE;
        setInvulnerable(false);
        setNoGravity(false);
        winner = t.hasUUID("Winner") ? t.getUUID("Winner") : null;
        com.slop.projectminecraft.identity.Identity.loadDealt(t, dealt);
        if (t.getBoolean("Leaving")) {
            // (spared or on his way: he goes, he doesn't get up again)
            act = Act.LEAVE;
            actTick = 99;
            setInvulnerable(true);
            return;
        }
        if (t.getBoolean("Yield")) {
            act = Act.YIELD;
            actTick = 21;
            setAnim(KNEEL);
        }
        if (getHealth() < getMaxHealth()) bar.setVisible(true);
    }
}
