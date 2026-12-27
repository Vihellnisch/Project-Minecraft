package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.Bleed;
import com.slop.projectminecraft.abno.siltcurrent.SiltEffects;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Rufo, Fauvist Docent of the Ring (tools/gen_ring_models.py: the bear arm on her left, the bird leg on her right, the feather
 * tail; the wolf mask of her second phase). In a wing of the Corridor she receives members in her hall (see {@link Corridor}) and
 * comes through a door at vandals. Her fight, after her own skills (limbus-archive 1422 S1-S4, Rodion 10915 S6; _ref/rufo/RESEARCH.md
 * "Motion notes"):
 * <ul>
 * <li><b>Expression of Primary Colors:</b> a low dash in, upright, one rising claw swipe, then down on all fours raking a red
 * streak along the ground at them (Bleed, Bleu).</li>
 * <li><b>Vehement Overpainting:</b> a dash through them, landing crouched past them, a dash back through, and a skip home (Rouge).</li>
 * <li><b>Déchaînement Primal:</b> red threads pulled tight round the bear arm as it swells red and giant, a punch through them, an
 * uppercut, a leap and a slam that cracks the floor (Rouge, Bleu, Touche Hardie).</li>
 * <li><b>Critique:</b> a dash through them; she's already standing calm behind them when the cuts land, late. Twice as hard on
 * Palette Vibrante, which it spends.</li>
 * </ul>
 * Her Students shield her (Docent: less damage per Student near, and now and then one takes the blow); she drills them
 * (Mentorship). At 70% she puts on the wolf mask and sends them away (Masque de Loup: tougher the fewer kinds of harm are on her);
 * at 35% <b>Burst Forth</b>: threads out of the mask's mouth, dash after dash through them, and a last one that hits everyone.
 * She never simply drops: at the end she breaks a Corridor door and comes apart in paint. Members who fought her crack their
 * rings; the wing's hall stays empty.
 */
public class Rufo extends PathfinderMob {
    public static final float SCALE = 1.15f;
    static final EntityDataAccessor<Boolean> MASKED = SynchedEntityData.defineId(Rufo.class, EntityDataSerializers.BOOLEAN);
    /** Fighting someone (her music plays only then). */
    static final EntityDataAccessor<Boolean> FIGHTING = SynchedEntityData.defineId(Rufo.class, EntityDataSerializers.BOOLEAN);
    static final EntityDataAccessor<Byte> ANIM = SynchedEntityData.defineId(Rufo.class, EntityDataSerializers.BYTE);
    /** Her poses (client RufoAnim; timed from {@link #animAt}). */
    public static final int NONE = 0, DASH = 1, PRIMARY = 2, OVERPAINT = 3, PRIMAL = 4, CRITIQUE = 5, MASK = 6, BURST = 7, DEATH = 8, ENTRANCE = 9;
    /** The moves' lengths (ticks), and the beats the client times its look by. */
    public static final int DASH_T = 14, PRIMARY_T = 64, OVERPAINT_T = 72, PRIMAL_T = 158, CRITIQUE_T = 88, MASK_T = 60, BURST_T = 170, DEATH_T = 80,
            ENTRANCE_T = 24;
    public static final int PR_SWELL = 12, PR_GIANT = 36, PR_PUNCH = 48, PR_LEAP = 86, PR_SLAM = 110, BU_THREADS = 30, BU_FINAL = 114;
    /** Her subtitles' speaker (client BossClient.SPEAKERS); her lines are projectminecraft.boss.rufo.line.N. */
    public static final int SPEAKER = 6, LINE_INTRO = 0, LINE_MASK = 1, LINE_BURST = 2, LINE_CRITIQUE = 3, LINE_DEATH = 4, LINE_GUARD = 5,
            LINE_MENTOR = 6, LINE_PRIMAL = 7, LINE_GLOAT = 8;
    static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.82f, 0.06f, 0.1f), 1.6f),
            THREAD = new DustParticleOptions(new Vector3f(0.9f, 0.08f, 0.12f), 0.6f), BLUE = new DustParticleOptions(new Vector3f(0.18f, 0.32f, 0.86f), 1.5f),
            WHITE = new DustParticleOptions(new Vector3f(1f, 1f, 1f), 1.6f), GOLD = new DustParticleOptions(new Vector3f(1f, 0.82f, 0.36f), 1.4f);

    enum Act { IDLE, DASH, PRIMARY, OVERPAINT, PRIMAL, CRITIQUE, MASK, BURST, DEATH, ENTRANCE }

    /** Receiving in her hall (a wing of the Corridor's): she stays on her dais and talks; strike her and the alarm goes. */
    boolean hall;
    int wing = -1, gen, departing = -1;
    /** Saved during her death scene: she finishes dying on her first tick back. */
    boolean reloadedDying;
    /** The Students she called through her doors (they go when she does, wherever they've got to). */
    final java.util.Set<UUID> called = new java.util.HashSet<>();
    /** (Client: when her pose last changed, in her ticks; the pose she was in then, to blend from; the pose last drawn.) */
    public int animAt;
    @Nullable public float[] blendFrom, shown;
    /** (Tours: she only does what she's told.) */
    public boolean tourHold;
    /** She came out in the world after someone who killed her Students ({@link RufoHunt}): once nobody's left to fight, she leaves. */
    boolean hunt;

    Act act = Act.IDLE;
    int actTick, wait, critCd = 160, primalCd = 200, burstCd, guardCd, mentorCd = 200, combo;
    boolean fighting, saidIntro, saidCritique, burstDone;
    @Nullable LivingEntity lockOn;
    Vec3 dashDir = Vec3.ZERO, home = Vec3.ZERO;
    @Nullable Vec3 dashDest;
    int dashLeft;
    float faceYaw;
    final Set<UUID> struck = new HashSet<>(), marked = new HashSet<>(), skidding = new HashSet<>();
    final Map<UUID, Float> dealt = new HashMap<>();
    @Nullable UUID deathDoor;

    private final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(
            Component.translatable("projectminecraft.boss.rufo.bar"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10));

    public Rufo(EntityType<? extends Rufo> type, Level level) {
        super(type, level);
        xpReward = 90;
        bar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 420).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.ARMOR, 8).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                return !hall && !fighting && getTarget() == null && !tourHold && super.canUse();
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(MASKED, false);
        b.define(FIGHTING, false);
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

    public boolean isFighting() {
        return entityData.get(FIGHTING);
    }

    public int anim() {
        return entityData.get(ANIM);
    }

    void setAnim(int a) {
        entityData.set(ANIM, (byte) a);
        animAt = tickCount;
    }

    /** Whether she wears the wolf mask (Casque de Fauve). */
    public boolean masked() {
        return entityData.get(MASKED);
    }

    public void setMasked(boolean m) {
        entityData.set(MASKED, m);
    }

    /** (Tours and logs.) */
    public String act() {
        return act.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    // ------------------------------------------------------------------ talking, sounds

    void say(ServerLevel sl, int line) {
        Network.sendNear(sl, position(), 96, FxPayload.at(FxPayload.BOSS_SAY, getEyePosition()).to(new Vec3(SPEAKER, 0, 0)).data(line));
    }

    /** Her line in the chat too (the ones that matter). */
    void tell(ServerLevel sl, int line) {
        Component c = Component.translatable("projectminecraft.ring.rufo").withStyle(ChatFormatting.DARK_AQUA).append(" ")
                .append(Component.translatable("projectminecraft.boss.rufo.line." + line).withStyle(ChatFormatting.WHITE));
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(this) < 48 * 48)) p.sendSystemMessage(c);
    }

    void sound(SoundEvent s, float vol, float pitch) {
        level().playSound(null, getX(), getY() + 1, getZ(), s, SoundSource.HOSTILE, vol, pitch);
    }

    void shake(ServerLevel sl, double r, double trauma) {
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(this) < r * r))
            Network.sendTo(p, FxPayload.at(FxPayload.SHAKE, position()).to(new Vec3(trauma, 0, 0)));
    }

    // ------------------------------------------------------------------ the Corridor

    /** Set on her dais in a wing's hall. */
    void hall(int wing, int gen) {
        hall = true;
        this.wing = wing;
        this.gen = gen;
        setPersistenceRequired();
    }

    /** The alarm: she excuses herself through a door behind her (to come out of another, by the vandal). */
    void leaveHall() {
        hall = false;
        departing = 14;
        if (!(level() instanceof ServerLevel sl)) return;
        CorridorDoor d = Ring.CORRIDOR_DOOR.get().create(sl);
        if (d == null) return;
        float yaw = getYRot();
        d.moveTo(getX() + Mth.sin(yaw * Mth.DEG_TO_RAD) * 0.9, getY(), getZ() - Mth.cos(yaw * Mth.DEG_TO_RAD) * 0.9, yaw, 0);
        d.temporary = true;
        d.setOpen(true);
        sl.addFreshEntity(d);
        sl.playSound(null, blockPosition(), ModSounds.RING_DOOR_OPEN.get(), SoundSource.HOSTILE, 1f, 1f);
    }

    /** Out of the alarm's door, at the vandal: the claw swipe comes six ticks on ({@link #swipe}). */
    void entrance(ServerPlayer v) {
        setTarget(v);
        lockOn = v;
        fight();
        Vec3 to = v.position().subtract(position()).multiply(1, 0, 1).normalize();
        face(yawOf(to));
        dashDir = to;
        begin(Act.ENTRANCE, ENTRANCE);
        setDeltaMovement(to.scale(0.9).add(0, 0.15, 0));
        hurtMarked = true;
        sound(ModSounds.RING_DASH.get(), 0.7f, 1.1f);
    }

    /** Her claw across whoever's in reach ahead (the entrance's swipe). */
    void swipe(ServerPlayer v) {
        if (!(level() instanceof ServerLevel sl)) return;
        arc(sl, 4.5, 160, 0.8f, 1, 0, 0, 0, false);
        sound(ModSounds.RING_CLAW.get(), 1.4f, 0.9f);
    }

    // ------------------------------------------------------------------ the fight: whom, where

    /** Into the fight: the bar, her name, her Students (out in the world, where no alarm sends them). */
    public void fight() {
        if (fighting || !(level() instanceof ServerLevel sl)) return;
        fighting = true;
        hall = false;
        departing = -1;
        home = position();
        bar.setVisible(true);
        Network.sendNear(sl, position(), 96, FxPayload.at(FxPayload.BOSS_SAY, getEyePosition()).to(new Vec3(SPEAKER, 0, 0))
                .data(com.slop.projectminecraft.boss.Roland.BANNER));
        if (!saidIntro) {
            saidIntro = true;
            say(sl, LINE_INTRO);
            tell(sl, LINE_INTRO);
        }
        if (wing < 0 && students(sl).size() < 2 && getTarget() instanceof ServerPlayer p) callStudents(sl, p);
        ProjectMinecraft.LOGGER.info("Ring: Rufo fights {}", getTarget() == null ? "nobody" : getTarget().getName().getString());
    }

    List<FauvistStudent> students(ServerLevel sl) {
        return sl.getEntitiesOfClass(FauvistStudent.class, getBoundingBox().inflate(24), s -> s.isAlive() && !s.atelier && !s.retreating());
    }

    /** Two Students through a door beside her (a fight outside the Corridor). */
    void callStudents(ServerLevel sl, ServerPlayer p) {
        CorridorDoor d = Ring.CORRIDOR_DOOR.get().create(sl);
        if (d == null) return;
        Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90).scale(2.2);
        BlockPos at = BlockPos.containing(getX() + side.x, getY() + 0.1, getZ() + side.z);
        if (!sl.getBlockState(at).getCollisionShape(sl, at).isEmpty() || !sl.getBlockState(at.above()).getCollisionShape(sl, at.above()).isEmpty())
            at = blockPosition();
        d.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, getYRot(), 0);
        d.temporary = true;
        d.setOpen(true);
        sl.addFreshEntity(d);
        sl.playSound(null, at, ModSounds.RING_DOOR_OPEN.get(), SoundSource.HOSTILE, 1.2f, 1f);
        for (int i = 0; i < 2; i++) {
            FauvistStudent s = Ring.STUDENT.get().create(sl);
            if (s == null) continue;
            s.moveTo(d.getX(), d.getY(), d.getZ(), d.getYRot(), 0);
            s.finalizeSpawn(sl, sl.getCurrentDifficultyAt(s.blockPosition()), MobSpawnType.EVENT, null);
            s.setVariant(i == 0 ? random.nextInt(2) : 2 + random.nextInt(2));
            s.hunt(p, d.getUUID());
            sl.addFreshEntity(s);
            called.add(s.getUUID());
        }
    }

    /** Whom her blows land on: whoever she's at, anyone fighting her, any non-member near. Never her Students. */
    boolean foe(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof FauvistStudent || e instanceof Rufo || e instanceof AbstractVillager) return false;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (e == getTarget() || dealt.containsKey(e.getUUID())) return true;
        if (e instanceof Mob m && (m.getTarget() == this || m.getTarget() instanceof FauvistStudent)) return true;
        return e instanceof Player p && !Membership.ally(p);
    }

    boolean fair(@Nullable LivingEntity e) {
        return e != null && e.isAlive() && e.level() == level() && foe(e) && distanceToSqr(e) < 48 * 48;
    }

    @Nullable
    LivingEntity pick() {
        LivingEntity t = getTarget();
        if (fair(t)) return t;
        LivingEntity last = getLastHurtByMob();
        if (fair(last)) return last;
        for (var en : dealt.entrySet())
            if (level() instanceof ServerLevel sl && sl.getEntity(en.getKey()) instanceof LivingEntity e && fair(e)) return e;
        return null;
    }

    float hp() {
        return getHealth() / getMaxHealth();
    }

    static float yawOf(Vec3 d) {
        return (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
    }

    void face(float yaw) {
        faceYaw = yaw;
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
    }

    void faceAt(@Nullable LivingEntity t) {
        if (t == null) return;
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return;
        dashDir = d.normalize();
        face(yawOf(dashDir));
    }

    /** A dash to {@code dest} over {@code ticks} (walls stop her). */
    void dashTo(Vec3 dest, int ticks) {
        dashDest = dest;
        dashLeft = Math.max(1, ticks);
        getNavigation().stop();
    }

    /** {@code by} blocks short of / past ({@code by} < 0 / > 0) the target along the dash. */
    Vec3 along(@Nullable LivingEntity t, double by) {
        Vec3 at = t != null ? t.position() : position().add(dashDir.scale(3));
        return new Vec3(at.x + dashDir.x * by, getY(), at.z + dashDir.z * by);
    }

    // ------------------------------------------------------------------ her turn

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        if (entityData.get(FIGHTING) != fighting) entityData.set(FIGHTING, fighting);
        // saved mid-death: what's left of her is the loot; saved on her way out: gone
        if (reloadedDying) {
            finish(sl);
            discard();
            return;
        }
        if (wing >= 0 && tickCount % 40 == 0 && act != Act.DEATH && Corridor.stale(sl, wing, gen)) {
            discard();
            return;
        }
        if (departing >= 0) {
            getNavigation().stop();
            if (departing-- == 0) {
                sl.sendParticles(ParticleTypes.END_ROD, getX(), getY(1.0), getZ(), 20, 0.3, 0.8, 0.3, 0.02);
                for (CorridorDoor d : sl.getEntitiesOfClass(CorridorDoor.class, getBoundingBox().inflate(2), d -> d.temporary)) d.release();
                discard();
            }
            return;
        }
        setAggressive(fighting);
        if (hunt && !fighting && act == Act.IDLE) {        // (won, or they got away: back through a door of her own, her Students too)
            for (FauvistStudent s : students(sl)) s.retreat();
            for (UUID u : called) if (sl.getEntity(u) instanceof FauvistStudent s && s.isAlive()) s.retreat();   // (however far they chased)
            called.clear();
            leaveHall();
            return;
        }
        if (dashLeft > 0 && dashDest != null) {
            Vec3 d = dashDest.subtract(position()).multiply(1, 0, 1).scale(1.0 / dashLeft);
            setDeltaMovement(d.x, getDeltaMovement().y, d.z);
            hurtMarked = true;
            if (--dashLeft == 0) dashDest = null;
        }
        if (act == Act.DEATH) {
            actTick++;
            death(sl);
            return;
        }
        if (hall && !fighting) {
            if (wing >= 0) {
                Vec3 home = Corridor.dais(wing);
                if (distanceToSqr(home) > 2.5 && getNavigation().isDone()) getNavigation().moveTo(home.x, home.y, home.z, 0.6);
            }
            return;
        }
        if (!fighting) return;
        bar.setProgress(getHealth() / getMaxHealth());
        critCd--;
        primalCd--;
        burstCd--;
        guardCd--;
        if (--mentorCd <= 0 && !masked()) mentor(sl);
        LivingEntity t = act == Act.IDLE ? pick() : lockOn != null && lockOn.isAlive() && lockOn.level() == sl ? lockOn : pick();
        setTarget(t);
        if (act != Act.IDLE) {
            actTick++;
            if (act != Act.DASH && act != Act.ENTRANCE || actTick > 2) face(faceYaw);
            run(sl, t);
            return;
        }
        if (t == null) {
            getNavigation().stop();
            // her foe's dead or gone: a word, then back to receiving (in a wing, the alarm's end sends her home)
            if (++wait > 100) calm(sl);
            return;
        }
        if (tourHold) {
            getNavigation().stop();
            getLookControl().setLookAt(t);
            return;
        }
        choose(sl, t);
    }

    /** Nobody left to fight: the bar down, a word if she won. */
    void calm(ServerLevel sl) {
        fighting = false;
        wait = 0;
        bar.setVisible(false);
        say(sl, LINE_GLOAT);
        setTarget(null);
        lockOn = null;
    }

    void choose(ServerLevel sl, LivingEntity t) {
        getLookControl().setLookAt(t);
        double d = distanceTo(t);
        if (wait > 0) {
            wait--;
            if (d > 3) {
                if (tickCount % 5 == 0) getNavigation().moveTo(t, masked() ? 1.35 : 1.15);
            } else getNavigation().stop();
            return;
        }
        lockOn = t;
        if (!masked() && hp() <= 0.7f) {
            begin(Act.MASK, MASK);
            return;
        }
        if (masked() && hp() <= 0.35f && burstCd <= 0) {
            begin(Act.BURST, BURST);
            return;
        }
        if (d > 9) {
            if (onGround()) begin(Act.DASH, DASH);
            else if (tickCount % 5 == 0) getNavigation().moveTo(t, 1.2);
            return;
        }
        if (critCd <= 0 && (RingEffects.stacks(t, RingEffects.PALETTE) > 0 || RingEffects.kinds(t) >= 3)) begin(Act.CRITIQUE, CRITIQUE);
        else if (primalCd <= 0) begin(Act.PRIMAL, PRIMAL);
        else begin(combo++ % 2 == 0 ? Act.PRIMARY : Act.OVERPAINT, 0);
    }

    void begin(Act a, int pose) {
        act = a;
        actTick = 0;
        struck.clear();
        marked.clear();
        if (a == Act.PRIMARY) pose = PRIMARY;
        if (a == Act.OVERPAINT) pose = OVERPAINT;
        setAnim(pose);
        getNavigation().stop();
        faceAt(lockOn);
        home = position();
        switch (a) {
            case CRITIQUE -> critCd = masked() ? 200 : 260;
            case PRIMAL -> primalCd = masked() ? 300 : 400;
            case BURST -> {
                burstCd = 700;
                burstDone = true;
            }
            default -> {}
        }
        if (a == Act.MASK || a == Act.DEATH) setInvulnerable(true);
    }

    void end() {
        act = Act.IDLE;
        setAnim(NONE);
        setNoGravity(false);
        setInvulnerable(false);
        dashLeft = 0;
        dashDest = null;
        wait = masked() ? 6 + random.nextInt(12) : 12 + random.nextInt(16);
    }

    /** (Tours: start one of her moves now, at {@code t}.) */
    public void force(String move, @Nullable LivingEntity t) {
        tourHold = true;
        if (t != null) {
            setTarget(t);
            lockOn = t;
        }
        if (!fighting) {
            // straight into the move: no name card or opening line
            fighting = true;
            hall = false;
            departing = -1;
            home = position();
            saidIntro = true;
            bar.setVisible(true);
        }
        switch (move) {
            case "dash" -> begin(Act.DASH, DASH);
            case "primary" -> begin(Act.PRIMARY, PRIMARY);
            case "overpaint" -> begin(Act.OVERPAINT, OVERPAINT);
            case "primal" -> begin(Act.PRIMAL, PRIMAL);
            case "critique" -> begin(Act.CRITIQUE, CRITIQUE);
            case "mask" -> begin(Act.MASK, MASK);
            case "burst" -> {
                setMasked(true);
                begin(Act.BURST, BURST);
            }
            case "death" -> startDeath((ServerLevel) level(), null);
            default -> {}
        }
    }

    void run(ServerLevel sl, @Nullable LivingEntity t) {
        switch (act) {
            case DASH -> dashIn(t);
            case ENTRANCE -> {
                if (actTick >= ENTRANCE_T) end();
            }
            case PRIMARY -> primary(sl, t);
            case OVERPAINT -> overpaint(sl, t);
            case PRIMAL -> primal(sl, t);
            case CRITIQUE -> critique(sl, t);
            case MASK -> mask(sl);
            case BURST -> burst(sl, t);
            default -> end();
        }
    }

    // ------------------------------------------------------------------ hitting

    float dmg(float mult) {
        return (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * mult * 0.8);
    }

    /**
     * A blow on {@code e}: {@code mult} of her damage; {@code rouge}/{@code bleu} stacks of paint, {@code bleed} Bleed, {@code sink}
     * Sinking, and Touche Hardie.
     */
    boolean strike(LivingEntity e, float mult, int rouge, int bleu, int bleed, int sink, boolean touche) {
        e.invulnerableTime = 0;
        if (!e.hurt(damageSources().mobAttack(this), dmg(mult))) return false;
        struck.add(e.getUUID());
        if (rouge > 0) RingEffects.paint(e, true, rouge, this);
        if (bleu > 0) RingEffects.paint(e, false, bleu, this);
        if (bleed > 0) Bleed.add(e, bleed, 4, 140);
        if (sink > 0) SiltEffects.sink(e, sink, this);
        if (touche) RingEffects.touche(e);
        Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-4 ? dashDir : d.normalize();
        throwBack(e, d, 0.5, 0.2);
        if (level() instanceof ServerLevel sl) splat(sl, e.position().add(0, e.getBbHeight() * 0.55, 0), rouge >= bleu);
        return true;
    }

    /**
     * Where a blow sends them: their velocity SET (not added to vanilla's knockback, which would stack into a launch), {@code h}
     * along {@code d} and {@code v} up. Knockback resistance still counts.
     */
    public static void throwBack(LivingEntity e, Vec3 d, double h, double v) {
        double k = 1 - e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if (k <= 0) return;
        e.setDeltaMovement(d.x * h * k, e.onGround() ? v * k : Math.min(e.getDeltaMovement().y, v * k), d.z * h * k);
        e.hurtMarked = true;
    }

    /** A burst of paint where a blow lands. */
    void splat(ServerLevel sl, Vec3 at, boolean red) {
        sl.sendParticles(red ? RED : BLUE, at.x, at.y, at.z, 14, 0.35, 0.35, 0.35, 0);
        sl.sendParticles(red ? BLUE : RED, at.x, at.y, at.z, 5, 0.3, 0.3, 0.3, 0);
        sl.sendParticles(WHITE, at.x, at.y, at.z, 5, 0.3, 0.3, 0.3, 0);
        sl.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.25);
    }

    /** A claw sweep in an arc ahead ({@code deg} wide). */
    int arc(ServerLevel sl, double reach, double deg, float mult, int rouge, int bleu, int bleed, int sink, boolean touche) {
        int n = 0;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), this::foe)) {
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            double dist = to.length();
            if (dist > reach + e.getBbWidth() / 2 || Math.abs(e.getY() - getY()) > 3) continue;
            if (dist > 0.7 && Math.toDegrees(Math.acos(Mth.clamp(to.normalize().dot(dashDir), -1, 1))) > deg / 2) continue;
            if (strike(e, mult, rouge, bleu, bleed, sink, touche)) n++;
        }
        Vec3 f = dashDir;
        for (int i = -2; i <= 2; i++) {
            double a = Math.toRadians(i * deg / 5);
            Vec3 d = new Vec3(f.x * Math.cos(a) - f.z * Math.sin(a), 0, f.x * Math.sin(a) + f.z * Math.cos(a)).scale(reach * 0.7);
            sl.sendParticles(GOLD, getX() + d.x, getY(0.6), getZ() + d.z, 2, 0.1, 0.25, 0.1, 0);
        }
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + f.x * 1.6, getY(0.6), getZ() + f.z * 1.6, 2, 0.3, 0.1, 0.3, 0);
        return n;
    }

    /** Whatever she runs through (once each per dash). */
    void path(ServerLevel sl, float mult, int rouge, int bleu, int bleed, int sink) {
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.4, 0.6, 1.4), this::foe))
            if (!struck.contains(e.getUUID())) strike(e, mult, rouge, bleu, bleed, sink, false);
        sl.sendParticles(WHITE, getX(), getY(0.5), getZ(), 4, 0.4, 0.3, 0.4, 0);
        sl.sendParticles(GOLD, getX(), getY(0.5), getZ(), 2, 0.3, 0.2, 0.3, 0);
    }

    /** All round her. */
    void blast(ServerLevel sl, double r, float mult, int rouge, int bleu, int bleed, int sink, boolean touche) {
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r), this::foe))
            if (e.distanceToSqr(this) < r * r) strike(e, mult, rouge, bleu, bleed, sink, touche);
    }

    // ------------------------------------------------------------------ her moves

    /** Closing in: the low crouched dash (her move sprite), to a few blocks off them. */
    void dashIn(@Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            faceAt(t);
            double d = t == null ? 4 : Math.min(10, distanceTo(t) - 3);
            dashTo(position().add(dashDir.scale(Math.max(1, d))), 9);
            sound(ModSounds.RING_DASH.get(), 0.8f, 1.1f);
        }
        if (k < 10 && level() instanceof ServerLevel sl) sl.sendParticles(WHITE, getX(), getY(0.4), getZ(), 2, 0.3, 0.2, 0.3, 0);
        if (k >= DASH_T) end();
    }

    /** Expression of Primary Colors: in low, up, one rising claw, then down on all fours raking a streak along the ground. */
    void primary(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            faceAt(t);
            dashTo(along(t, -2.3), 10);
            sound(ModSounds.RING_DASH.get(), 0.8f, 1.05f);
        }
        if (k == 16) faceAt(t);
        if (k == 21) {
            // the rising slash, low behind her to high ahead: it throws them back, skidding
            arc(sl, 3.6, 130, 0.9f, 0, 1, 1, 0, false);
            sound(ModSounds.RING_CLAW.get(), 1.2f, 0.95f);
            // a few blocks back, skidding (as in the clip), not out of the room
            for (UUID u : struck) if (sl.getEntity(u) instanceof LivingEntity e) throwBack(e, dashDir, 0.9, 0.3);
            skidding.addAll(struck);
        }
        if (k == 31) faceAt(t);
        if (k == 34) {
            // the downward slash, overhead into the floor: the cut runs along the ground and reaches them where they landed
            struck.clear();
            // along the floor toward wherever they landed
            Vec3 f = t != null && t.isAlive() ? new Vec3(t.getX() - getX(), 0, t.getZ() - getZ()).normalize() : dashDir;
            if (f.lengthSqr() < 1e-4) f = dashDir;
            for (int i = 1; i <= 10; i++) {
                Vec3 at = position().add(f.scale(i * 0.9));
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(1.0, 1.4, 1.0), this::foe))
                    if (!struck.contains(e.getUUID()) && strike(e, 0.8f, 0, 2, 0, 1, false)) {
                        throwBack(e, f, 0.7, 0.18);
                        sl.sendParticles(WHITE, e.getX(), e.getY(0.5), e.getZ(), 16, 0.2, 0.5, 0.2, 0.05);
                        sl.sendParticles(ParticleTypes.FLASH, e.getX(), e.getY(0.5), e.getZ(), 1, 0, 0, 0, 0);
                    }
            }
            // the claw's arc down in front of her, and where it bit the floor
            for (int i = 0; i <= 8; i++) {
                double a = Math.PI * i / 8;
                Vec3 at = position().add(f.scale(0.9 + 0.8 * Math.sin(a))).add(0, 0.15 + 2.6 * (1 - i / 8.0), 0);
                sl.sendParticles(WHITE, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
            }
            Vec3 bite = position().add(f.scale(1.6));
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), bite.x, getY() + 0.1, bite.z, 10, 0.3, 0.1, 0.3, 0.15);
            skidding.addAll(struck);
            sound(ModSounds.RING_SLAM.get(), 1.2f, 1.1f);
        }
        // the red skid marks where they slide: just the impact, along the floor under them
        if (k > 21 && k <= 48 && !skidding.isEmpty() && k % 2 == 0)
            for (UUID u : skidding)
                if (sl.getEntity(u) instanceof LivingEntity e && e.onGround() && e.getDeltaMovement().horizontalDistanceSqr() > 0.004)
                    sl.sendParticles(RED, e.getX(), e.getY() + 0.06, e.getZ(), 5, 0.2, 0.01, 0.2, 0);
        if (k >= PRIMARY_T) {
            skidding.clear();
            end();
        }
    }

    /** Vehement Overpainting: through them, crouched past them, back through them, and a skip home. */
    void overpaint(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            faceAt(t);
            dashTo(along(t, -3.2), 8);
        }
        if (k == 15) {
            faceAt(t);
            struck.clear();
            dashTo(along(t, 4), 6);
            sound(ModSounds.RING_DASH.get(), 1f, 1f);
        }
        if (k >= 15 && k <= 21) path(sl, 1.0f, 2, 0, 0, 0);
        if (k == 36) {
            // turned round where she landed: back through them
            faceAt(t);
            struck.clear();
            dashTo(along(t, 3.5), 6);
            sound(ModSounds.RING_DASH.get(), 1f, 0.92f);
        }
        if (k >= 36 && k <= 42) path(sl, 0.9f, 1, 0, 0, 0);
        if (k == 41) {
            arc(sl, 3.2, 200, 0.6f, 1, 0, 0, 0, false);
            sound(ModSounds.RING_CLAW.get(), 1.2f, 1.05f);
        }
        if (k == 48) dashTo(new Vec3(home.x, getY(), home.z), 12);
        if (k >= OVERPAINT_T) {
            faceAt(t);
            end();
        }
    }

    /** Déchaînement Primal: threads, the arm swelling red and giant, a punch through, an uppercut, a leap and a slam. */
    void primal(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            faceAt(t);
            dashTo(along(t, -3.0), 8);
        }
        if (k == PR_SWELL) {
            say(sl, LINE_PRIMAL);
            sound(ModSounds.RING_THREADS.get(), 1.2f, 1f);
        }
        if (k > PR_SWELL && k < PR_PUNCH && k % 2 == 0) threads(sl);
        if (k == PR_GIANT - 2) faceAt(t);
        if (k == PR_GIANT) sound(ModSounds.RING_SWELL.get(), 1f, 1f);
        if (k == PR_PUNCH) {
            faceAt(t);
            struck.clear();
            dashTo(along(t, 2.5), 6);
            sound(ModSounds.RING_PUNCH.get(), 1.4f, 1f);
        }
        if (k >= PR_PUNCH && k <= PR_PUNCH + 6) path(sl, 1.6f, 2, 0, 2, 0);
        if (k == PR_PUNCH + 6) {
            sl.sendParticles(ParticleTypes.EXPLOSION, getX() + dashDir.x, getY(1.0), getZ() + dashDir.z, 1, 0, 0, 0, 0);
            shake(sl, 16, 0.35);
        }
        if (k == 72) faceAt(t);
        if (k == 77) {
            arc(sl, 3.4, 120, 1.0f, 0, 2, 0, 0, false);
            sound(ModSounds.RING_CLAW.get(), 1.3f, 0.85f);
            for (UUID u : struck)
                if (sl.getEntity(u) instanceof LivingEntity e) {
                    e.setDeltaMovement(e.getDeltaMovement().x * 0.3, 0.85, e.getDeltaMovement().z * 0.3);
                    e.hurtMarked = true;
                }
        }
        if (k == PR_LEAP) {
            faceAt(t);
            double far = t == null ? 2 : Math.min(5, distanceTo(t));
            setDeltaMovement(dashDir.x * far * 0.12, 0.95, dashDir.z * far * 0.12);
            hurtMarked = true;
            sound(ModSounds.RING_DASH.get(), 1f, 0.8f);
        }
        if (k == PR_SLAM - 6) {
            setDeltaMovement(getDeltaMovement().x * 0.3, -1.4, getDeltaMovement().z * 0.3);
            hurtMarked = true;
        }
        if (k == PR_SLAM) {
            blast(sl, 4.5, 1.6f, 1, 1, 0, 0, true);
            for (int i = 0; i < 24; i++) {
                double a = i * Mth.TWO_PI / 24, r = 1 + random.nextDouble() * 3.5;
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(blockPosition().below())), getX() + Math.cos(a) * r, getY() + 0.1,
                        getZ() + Math.sin(a) * r, 3, 0.1, 0.05, 0.1, 0.2);
            }
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(0.3), getZ(), 1, 0, 0, 0, 0);
            sl.sendParticles(GOLD, getX(), getY(1.2), getZ(), 40, 0.4, 1.4, 0.4, 0);
            sl.sendParticles(ParticleTypes.FLASH, getX(), getY(1.0), getZ(), 1, 0, 0, 0, 0);
            sound(ModSounds.RING_SLAM.get(), 1.2f, 0.95f);
            shake(sl, 24, 0.7);
        }
        if (k >= PRIMAL_T) end();
    }

    /** Red threads drawn round the bear arm (her left), from her right hand. */
    void threads(ServerLevel sl) {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)), fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 hand = position().add(right.scale(-0.35)).add(fwd.scale(0.35)).add(0, 1.35, 0);
        Vec3 arm = position().add(right.scale(-0.55)).add(0, 0.9, 0);
        for (int i = 0; i <= 8; i++) {
            Vec3 p = hand.lerp(arm, i / 8.0).add(0, Math.sin(i * 0.8 + tickCount * 0.5) * 0.06, 0);
            sl.sendParticles(THREAD, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        sl.sendParticles(RED, arm.x, arm.y - 0.3, arm.z, 2, 0.2, 0.35, 0.2, 0);
    }

    /** Critique: through them; standing calm behind them when the cuts land. */
    void critique(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            faceAt(t);
            if (!saidCritique || random.nextInt(3) == 0) {
                saidCritique = true;
                say(sl, LINE_CRITIQUE);
            }
        }
        if (k == 12) {
            faceAt(t);
            dashTo(along(t, 3.2), 5);
            sound(ModSounds.RING_DASH.get(), 1.2f, 1.15f);
        }
        if (k >= 12 && k <= 17) {
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.6, 0.6, 1.6), this::foe)) marked.add(e.getUUID());
            sl.sendParticles(GOLD, getX(), getY(0.6), getZ(), 6, 0.6, 0.1, 0.6, 0);
        }
        if (k == 20) sound(ModSounds.RING_CRITIQUE.get(), 1f, 1f);
        if (k == 40 || k == 48 || k == 56) {
            boolean last = k == 56;
            for (UUID u : marked)
                if (sl.getEntity(u) instanceof LivingEntity e && e.isAlive()) {
                    int pal = RingEffects.stacks(e, RingEffects.PALETTE);
                    float m = 0.7f * (pal > 0 ? 2 : 1);
                    if (strike(e, m, last ? 1 : 0, last ? 1 : 0, 0, 0, false)) {
                        Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
                        throwBack(e, away.lengthSqr() < 1e-4 ? dashDir.reverse() : away.normalize(), last ? 0.45 : 0.2, last ? 0.12 : 0.05);
                    }
                    if (last && pal > 0) e.removeEffect(RingEffects.PALETTE);
                    Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
                    sl.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 2, 0.3, 0.3, 0.3, 0);
                    sl.sendParticles(RED, c.x, e.getY() + 0.05, c.z, 10, 0.9, 0.02, 0.9, 0);
                    if (last) sl.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                }
            sound(ModSounds.RING_SPLAT.get(), 1.2f, 0.8f + (k - 40) * 0.02f);
        }
        if (k == 74) faceAt(t);
        if (k >= CRITIQUE_T) end();
    }

    /** Casque de Fauve: the wolf mask on, threads out of its mouth, and her Students sent away. */
    void mask(ServerLevel sl) {
        int k = actTick;
        getNavigation().stop();
        if (k == 1) {
            say(sl, LINE_MASK);
            tell(sl, LINE_MASK);
            for (FauvistStudent s : students(sl)) s.retreat();
        }
        if (k == 20) {
            setMasked(true);
            sl.sendParticles(WHITE, getX(), getY(1.6), getZ(), 30, 0.3, 0.3, 0.3, 0);
            sl.sendParticles(ParticleTypes.CLOUD, getX(), getY(1.6), getZ(), 10, 0.3, 0.3, 0.3, 0.02);
            sound(ModSounds.RING_GROWL.get(), 1.5f, 1f);
            sound(ModSounds.RING_MASK.get(), 1f, 1f);
        }
        if (k > 24 && k < 50 && k % 2 == 0) {
            Vec3 mouth = getEyePosition().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.3 + (k - 24) * 0.03));
            sl.sendParticles(THREAD, mouth.x, mouth.y - 0.1, mouth.z, 3, 0.05, 0.05, 0.05, 0);
        }
        if (k == 30) {
            sound(ModSounds.RING_GROWL.get(), 1.4f, 0.9f);
            shake(sl, 24, 0.3);
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(0.36);
        }
        if (k >= MASK_T) end();
    }

    /** Burst Forth: threads out of the mask's mouth, four dashes back and forth through them, and a last one at everyone. */
    void burst(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            say(sl, LINE_BURST);
            tell(sl, LINE_BURST);
            sound(ModSounds.RING_HOWL.get(), 1.5f, 1f);
        }
        if (k < BU_THREADS && k % 2 == 0) {
            Vec3 mouth = getEyePosition().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.4 + k * 0.03));
            sl.sendParticles(THREAD, mouth.x, mouth.y - 0.1, mouth.z, 3, 0.06, 0.06, 0.06, 0);
            threads(sl);
        }
        for (int s : new int[]{40, 58, 76, 94}) {
            if (k == s) {
                faceAt(t);
                struck.clear();
                dashTo(along(t, 5), 7);
                sound(ModSounds.RING_DASH.get(), 1.2f, 1.0f + (s - 40) * 0.006f);
            }
            if (k >= s && k <= s + 7) path(sl, 0.8f, 1, 0, 1, 0);
        }
        if (k == BU_FINAL - 4) faceAt(t);
        if (k == BU_FINAL) {
            struck.clear();
            dashTo(along(t, 7), 8);
            sound(ModSounds.RING_DASH.get(), 1.4f, 0.8f);
        }
        if (k >= BU_FINAL && k <= BU_FINAL + 8) path(sl, 0.5f, 1, 0, 0, 0);
        if (k == BU_FINAL + 9) {
            // the last coin: everyone in the hall
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(16), this::foe)) {
                strike(e, 1.4f, 2, 2, 0, 0, false);
                Vec3 c = e.position().add(0, 1, 0);
                sl.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                sl.sendParticles(GOLD, c.x, c.y, c.z, 20, 0.2, 0.8, 0.2, 0);
            }
            sound(ModSounds.RING_SLAM.get(), 1.2f, 1.1f);
            shake(sl, 32, 0.6);
        }
        if (k == 128) {
            Vec3 back = dashDir.scale(-0.7);
            setDeltaMovement(back.x, 0.6, back.z);
            hurtMarked = true;
        }
        if (k >= BURST_T) end();
    }

    /** Mentorship: her Students drilled sharper (Strength, a little health back). */
    void mentor(ServerLevel sl) {
        mentorCd = 240;
        List<FauvistStudent> l = students(sl);
        if (l.isEmpty()) return;
        for (FauvistStudent s : l) {
            s.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 160, 0));
            s.heal(6);
            sl.sendParticles(ParticleTypes.END_ROD, s.getX(), s.getY(1.0), s.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
        }
        if (random.nextInt(2) == 0) say(sl, LINE_MENTOR);
    }

    // ------------------------------------------------------------------ taking hits

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (departing >= 0 || act == Act.DEATH || act == Act.MASK || isInvulnerable()) return false;
        Entity by = src.getEntity();
        if (by instanceof FauvistStudent || by instanceof Rufo) return false;
        ServerLevel sl = (ServerLevel) level();
        if (hall && by instanceof ServerPlayer p && wing >= 0) {
            hall = false;
            setTarget(p);
            Corridor.alarm(sl, wing, p, this);
        }
        if (by instanceof LivingEntity le && !fighting) {
            setTarget(le);
            fight();
        }
        if (!masked()) {
            List<FauvistStudent> l = students(sl);
            // a Student steps in front of the blow
            if (!l.isEmpty() && guardCd <= 0 && by instanceof LivingEntity && random.nextFloat() < 0.3f) {
                FauvistStudent s = l.stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).get();
                if (s.distanceToSqr(this) < 6 * 6) {
                    guardCd = 50;
                    s.teleportTo(getX() + (by.getX() - getX()) * 0.3, s.getY(), getZ() + (by.getZ() - getZ()) * 0.3);
                    s.hurt(src, amount);
                    sl.sendParticles(WHITE, s.getX(), s.getY(1.0), s.getZ(), 12, 0.3, 0.5, 0.3, 0);
                    sound(ModSounds.RING_COUNTER.get(), 1f, 1.1f);
                    if (random.nextInt(3) == 0) say(sl, LINE_GUARD);
                    return false;
                }
            }
            // Docent: a little less for each Student near
            amount *= 1 - 0.1f * Math.min(4, l.size());
        } else {
            // Masque de Loup: 8 Protection, less 2 for each kind of harm on her
            int prot = Math.max(0, 8 - 2 * RingEffects.kinds(this));
            amount *= 1 - 0.05f * prot;
        }
        boolean ok = super.hurt(src, amount);
        if (ok && by instanceof LivingEntity le) dealt.merge(le.getUUID(), amount, Float::sum);
        return ok;
    }

    /** Never simply drops: at the last of her health the death scene starts. */
    @Override
    protected void actuallyHurt(DamageSource src, float amount) {
        super.actuallyHurt(src, amount);
        if (!level().isClientSide && getHealth() <= 1 && act != Act.DEATH && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            setHealth(1);
            startDeath((ServerLevel) level(), src.getEntity());
        }
    }

    // ------------------------------------------------------------------ the end

    /** (Commands: she's beaten, by them.) False with none near to beat. */
    static boolean win(ServerPlayer p) {
        Rufo r = p.serverLevel().getEntitiesOfClass(Rufo.class, p.getBoundingBox().inflate(64), Rufo::isAlive).stream().findFirst().orElse(null);
        if (r == null || r.departing >= 0 || r.act == Act.DEATH) return false;
        r.dealt.merge(p.getUUID(), r.getHealth(), Float::sum);
        r.startDeath(p.serverLevel(), p);
        return true;
    }

    void startDeath(ServerLevel sl, @Nullable Entity by) {
        begin(Act.DEATH, DEATH);
        setHealth(Math.max(1, Math.min(getHealth(), 1)));
        setTarget(null);
        lockOn = null;
        bar.setVisible(false);
        say(sl, LINE_DEATH);
        tell(sl, LINE_DEATH);
        for (FauvistStudent s : students(sl)) s.retreat();
        ProjectMinecraft.LOGGER.info("Ring: Rufo falls{}", by == null ? "" : " to " + by.getName().getString());
    }

    /** She staggers, claws a Corridor door apart (as in the story), and comes apart in paint. */
    void death(ServerLevel sl) {
        int k = actTick;
        getNavigation().stop();
        setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
        face(faceYaw);
        if (k == 14) {
            CorridorDoor d = Ring.CORRIDOR_DOOR.get().create(sl);
            if (d != null) {
                Vec3 f = Vec3.directionFromRotation(0, faceYaw).scale(1.8);
                d.moveTo(getX() + f.x, getY(), getZ() + f.z, faceYaw + 180, 0);
                d.temporary = true;
                sl.addFreshEntity(d);
                deathDoor = d.getUUID();
                sl.playSound(null, d.blockPosition(), ModSounds.RING_DOOR_OPEN.get(), SoundSource.HOSTILE, 1f, 0.9f);
            }
        }
        if (k == 32 && deathDoor != null && sl.getEntity(deathDoor) instanceof CorridorDoor d) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WHITE_CONCRETE.defaultBlockState()), d.getX(), d.getY(1.0), d.getZ(), 60, 0.4, 0.9, 0.4, 0.2);
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()), d.getX(), d.getY(1.0), d.getZ(), 20, 0.4, 0.9, 0.4, 0.2);
            sl.playSound(null, d.blockPosition(), ModSounds.RING_DOOR_BREAK.get(), SoundSource.HOSTILE, 1.4f, 1f);
            d.discard();
        }
        if (k > 44 && k < 64 && k % 3 == 0) sl.sendParticles(RED, getX(), getY(0.3), getZ(), 8, 0.6, 0.2, 0.6, 0);
        if (k == 62) {
            Vec3 c = position().add(0, 0.5, 0);
            sl.sendParticles(RED, c.x, c.y, c.z, 120, 1.4, 0.4, 1.4, 0);
            sl.sendParticles(WHITE, c.x, c.y, c.z, 70, 1.2, 0.4, 1.2, 0);
            sl.sendParticles(BLUE, c.x, c.y, c.z, 20, 1.0, 0.3, 1.0, 0);
            sl.playSound(null, blockPosition(), ModSounds.RING_DEATH.get(), SoundSource.HOSTILE, 1.6f, 1f);
            setInvisible(true);
        }
        if (k >= DEATH_T) {
            finish(sl);
            discard();
        }
    }

    /** What she leaves (3 Ring Threads, her Identity's card), the cracked rings, and an empty hall in her wing. */
    void finish(ServerLevel sl) {
        ServerPlayer best = null;
        float most = 0;
        for (var en : dealt.entrySet())
            if (sl.getServer().getPlayerList().getPlayer(en.getKey()) instanceof ServerPlayer p) {          // (even one who just died to her)
                if (en.getValue() > most) {
                    most = en.getValue();
                    best = p;
                }
                if (Membership.member(p) && !Membership.cracked(p)) crack(p);
            }
        ItemEntity threads = new ItemEntity(sl, getX(), getY() + 0.5, getZ(), new ItemStack(Ring.RING_THREAD.get(), 3));
        if (best != null) threads.setTarget(best.getUUID());
        threads.setDefaultPickUpDelay();
        sl.addFreshEntity(threads);
        // and a few invitations: break a seal and she comes again (RufoHunt)
        ItemEntity invites = new ItemEntity(sl, getX(), getY() + 0.5, getZ(), new ItemStack(Ring.GALLERY_INVITATION.get(), 2 + random.nextInt(2)));
        if (best != null) invites.setTarget(best.getUUID());
        invites.setDefaultPickUpDelay();
        sl.addFreshEntity(invites);
        // her Identity: the card at her feet for whoever did the most, and the Mirror shows them the world it's from (the first
        // time: once it's been extracted, a lost card is Faust's to reprint)
        int ring = com.slop.projectminecraft.identity.Identity.RING;
        List<ServerPlayer> earned = new ArrayList<>(com.slop.projectminecraft.identity.Identity.helpers(sl, dealt, best, this));
        if (best != null) earned.add(0, best);
        for (ServerPlayer p : earned) {
            if ((com.slop.projectminecraft.identity.Identity.extracted(p) & (1 << ring)) == 0 && !p.getInventory().contains(new ItemStack(Ring.RING_CARD.get()))) {
                ItemEntity card = new ItemEntity(sl, getX(), getY() + 0.5, getZ(), new ItemStack(Ring.RING_CARD.get()));
                card.setTarget(p.getUUID());
                card.setDefaultPickUpDelay();
                sl.addFreshEntity(card);
            }
            com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "ring/rufo");
            if (hunt) com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "ring/invited");
            com.slop.projectminecraft.identity.Identity.firstVision(p, ring);
        }
        if (wing >= 0) Corridor.rufoSlain(sl, wing);
        ProjectMinecraft.LOGGER.info("Ring: Rufo is dead; {} dealt the most", best == null ? "nobody" : best.getName().getString());
    }

    /** Betrayal: their ring cracks (rank kept; the Students won't forget). */
    static void crack(ServerPlayer p) {
        Membership.setCracked(p, true);
        Corridor.setRingCracked(p);
        p.sendSystemMessage(Component.translatable("projectminecraft.ring.cracked").withStyle(ChatFormatting.DARK_RED));
        p.level().playSound(null, p.blockPosition(), ModSounds.RING_CRACK.get(), SoundSource.PLAYERS, 1f, 1f);
    }

    // ------------------------------------------------------------------ talking in her hall

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (!hall || fighting || departing >= 0 || getTarget() != null || hand != InteractionHand.MAIN_HAND) return super.mobInteract(p, hand);
        if (p instanceof ServerPlayer sp) {
            getLookControl().setLookAt(p);
            Corridor.talk(this, sp);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void die(DamageSource src) {
        super.die(src);
        if (wing >= 0 && level() instanceof ServerLevel sl) Corridor.dirty(sl, wing);
    }

    // ------------------------------------------------------------------ the bar, saving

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
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Masked", masked());
        tag.putBoolean("Hall", hall);
        tag.putBoolean("Hunt", hunt);
        tag.putBoolean("Fighting", fighting);
        tag.putBoolean("BurstDone", burstDone);
        if (departing >= 0) tag.putBoolean("Departing", true);
        if (act == Act.DEATH) {
            tag.putBoolean("Dying", true);
            ListTag l = new ListTag();
            for (var en : dealt.entrySet()) {
                CompoundTag c = new CompoundTag();
                c.putUUID("U", en.getKey());
                c.putFloat("D", en.getValue());
                l.add(c);
            }
            tag.put("Dealt", l);
        }
        if (wing >= 0) {
            tag.putInt("Wing", wing);
            tag.putInt("Gen", gen);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setMasked(tag.getBoolean("Masked"));
        hall = tag.getBoolean("Hall");
        hunt = tag.getBoolean("Hunt");
        burstDone = tag.getBoolean("BurstDone");
        wing = tag.contains("Wing") ? tag.getInt("Wing") : -1;
        gen = tag.getInt("Gen");
        // a move cut short by a save: she's simply here, mid-fight
        act = Act.IDLE;
        setInvulnerable(false);
        setInvisible(false);
        if (tag.getBoolean("Departing")) departing = 0;
        if (tag.getBoolean("Dying")) {
            reloadedDying = true;
            ListTag l = tag.getList("Dealt", Tag.TAG_COMPOUND);
            for (int i = 0; i < l.size(); i++) dealt.put(l.getCompound(i).getUUID("U"), l.getCompound(i).getFloat("D"));
        }
        if (tag.getBoolean("Fighting")) {
            fighting = true;
            bar.setVisible(true);
        }
    }
}
