package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.identity.PinkyKit;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A hare of the Heishou Pack's Mao Branch (two looks: Featherstriker, Umbrastriker). Sent after whoever emptied the Tiantui seat,
 * they come in twos and threes at night and <b>shadow</b> their mark first: crouched in the grass 14 to 20 blocks off, always
 * watching. Then, after a while, or when the mark comes too close, or when one is struck, the whole pack <b>ambushes</b>.
 * <ul>
 * <li><b>Dash cut:</b> a crouch, then a streak through the mark (Rupture), and a burst of speed after.</li>
 * <li><b>Counter stance:</b> the blade held across; a melee blow into it is turned and answered (Rupture).</li>
 * <li><b>Leaping cross-cut:</b> a leap that comes down crossing its blade on everything below (Rupture).</li>
 * </ul>
 * Low on health a hare flees, and vanishes in smoke if it gets away. The last of a pack to fall leaves the <b>Mao Orders</b>, which
 * name the village where the new teacher lives ({@link Residence}). They go with the morning.
 */
public class MaoHare extends Monster {
    static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(MaoHare.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(MaoHare.class, EntityDataSerializers.BYTE);
    public static final int VARIANTS = 2;
    /** What it's doing, for its pose. */
    public static final int IDLE = 0, SHADOW = 1, WINDUP = 2, DASH = 3, COUNTER = 4, LEAP = 5, FLEE = 6;
    /** Shadowing this long without being found, they strike anyway. */
    public static final int AMBUSH_AFTER = 20 * 25;
    static final float FLEE_AT = 0.3f;

    /** Whom they were sent after; which pack they run with (the hares of one pack share it). */
    @Nullable public UUID mark;
    public int pack;
    boolean ambushed, dropped, leapNext;
    int stateTicks, shadowTicks, fleeTicks, attackCd, dashCd = 30, leapCd = 70, counterCd = 50, airTicks;
    @Nullable LivingEntity dashHit;
    /** Called in by Jia Qiu for a move ({@link #serve}): whose, how long they stay (ticks; -1: for good), and whether blows touch them. */
    @Nullable public UUID master;
    public int life = -1;
    public boolean unkillable;

    public MaoHare(EntityType<? extends MaoHare> type, Level level) {
        super(type, level);
        xpReward = 10;
        if (!level.isClientSide) setVariant(random.nextInt(VARIANTS));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ARMOR, 3)
                .add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(VARIANT, (byte) 0);
        b.define(STATE, (byte) IDLE);
    }

    public int variant() {
        return entityData.get(VARIANT);
    }

    public void setVariant(int v) {
        entityData.set(VARIANT, (byte) Math.floorMod(v, VARIANTS));
    }

    public int state() {
        return entityData.get(STATE);
    }

    void setState(int s, int ticks) {
        entityData.set(STATE, (byte) s);
        stateTicks = ticks;
        setPose(s == SHADOW ? Pose.CROUCHING : Pose.STANDING);
    }

    /** (Tours: held in a pose, on a sheet.) */
    public void tourPose(int s) {
        entityData.set(STATE, (byte) s);
    }

    /** (Tours and commands: every move ready now.) */
    public void ready() {
        attackCd = dashCd = leapCd = counterCd = 0;
    }

    /** (Tours: a move now, at the current target.) */
    public void force(int move) {
        ready();
        LivingEntity t = getTarget();
        if (t == null) return;
        if (move == DASH) windup(false);
        else if (move == LEAP) windup(true);
        else if (move == COUNTER) setState(COUNTER, 40);
        else if (move == FLEE) flee();
    }

    @Nullable
    public Player markPlayer() {
        return mark == null ? null : level().getPlayerByUUID(mark);
    }

    public boolean ambushed() {
        return ambushed;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new HareGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers(MaoHare.class));
    }

    /**
     * A hare out of the shadows at Jia Qiu's word: at {@code target} at once, for {@code life} ticks, then gone in smoke (no orders on
     * them). {@code unkillable}: blows glance off (Answer Me).
     */
    public static MaoHare serve(ServerLevel sl, Vec3 at, LivingEntity master, LivingEntity target, int life, boolean unkillable) {
        MaoHare h = Pinky.MAO_HARE.get().create(sl);
        if (h == null) return null;
        h.moveTo(at.x, at.y, at.z, master.getYRot(), 0);
        h.master = master.getUUID();
        h.life = life;
        h.unkillable = unkillable;
        h.ambushed = true;
        h.dropped = true;
        h.pack = -1;
        h.setTarget(target);
        h.ready();
        sl.addFreshEntity(h);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1, at.z, 10, 0.3, 0.6, 0.3, 0.02);
        return h;
    }

    /** The player whose Heishou it is (the Lord of Hongyuan: identity/PinkyKit), if it's one's. */
    @Nullable
    ServerPlayer lord() {
        return master != null && level() instanceof ServerLevel sl && sl.getEntity(master) instanceof ServerPlayer p ? p : null;
    }

    /** Its blows: its own, or (at a player's word) theirs. */
    DamageSource blow() {
        ServerPlayer p = lord();
        return p != null ? PinkyKit.by(p, this) : damageSources().mobAttack(this);
    }

    /** (A player's own hares never turn on a player, whoever strikes them.) */
    @Override
    public void setTarget(@Nullable LivingEntity t) {
        if (t instanceof Player && lord() != null) return;
        super.setTarget(t);
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity t) {
        return lord() != null ? t.hurt(blow(), 3) : super.doHurtTarget(t);
    }

    // ------------------------------------------------------------------ the pack

    List<MaoHare> packmates() {
        return level().getEntitiesOfClass(MaoHare.class, getBoundingBox().inflate(80), h -> h != this && h.pack == pack && h.isAlive());
    }

    /** The pack springs its ambush on the mark (or whoever struck them). */
    void ambush(@Nullable LivingEntity on) {
        LivingEntity t = on != null ? on : markPlayer();
        if (t == null) return;
        boolean first = !ambushed;
        for (MaoHare h : packmates()) {
            if (!h.ambushed) {
                h.ambushed = true;
                h.setTarget(t);
                h.setState(IDLE, 0);
            }
        }
        ambushed = true;
        setTarget(t);
        setState(IDLE, 0);
        if (first && t instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("msg.projectminecraft.pinky.ambush").withStyle(ChatFormatting.YELLOW), true);
            level().playSound(null, blockPosition(), ModSounds.PINKY_HARE_GROWL.get(), SoundSource.HOSTILE, 1.2f, 1f);
        }
        ProjectMinecraft.LOGGER.debug("Mao hares (pack {}) ambush {}", pack, t.getName().getString());
    }

    // ------------------------------------------------------------------ its moves

    void windup(boolean leap) {
        leapNext = leap;
        getNavigation().stop();
        setState(WINDUP, leap ? 8 : 6);
    }

    void startDash(LivingEntity t) {
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1).normalize();
        setDeltaMovement(d.x * 1.6, 0.12, d.z * 1.6);
        hasImpulse = true;
        dashHit = null;
        setState(DASH, 10);
        playSound(ModSounds.PINKY_HARE_DASH.get(), 1f, 1f);
    }

    void startLeap(LivingEntity t) {
        Vec3 off = t.position().subtract(position());
        Vec3 d = off.multiply(1, 0, 1).normalize();
        double reach = Math.min(1.0, off.horizontalDistance() / 9.0);
        setDeltaMovement(d.x * (0.55 + 0.5 * reach), 0.72, d.z * (0.55 + 0.5 * reach));
        hasImpulse = true;
        airTicks = 0;
        setState(LEAP, 40);
        playSound(ModSounds.PINKY_HARE_LEAP.get(), 1.1f, 1f);
    }

    /** The leap comes down: the blade crossed over everything it lands on. */
    void land() {
        if (!(level() instanceof ServerLevel sl)) return;
        boolean hit = false;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(2.6, 1.2, 2.6), e -> e != this && e.isAlive() && foe(e))) {
            if (!e.hurt(blow(), 7)) continue;
            PinkyEffects.rupture(e, 2, 2);
            hit = true;
        }
        if (hit) sl.playSound(null, getX(), getY(), getZ(), ModSounds.PINKY_CUT_MAO.get(), SoundSource.HOSTILE, 0.9f, 1f);
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, getX(), getY() + 0.6, getZ(), 3, 1.0, 0.1, 1.0, 0);
        sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 12, 1.2, 0.05, 1.2, 0.02);
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.PINKY_HARE_LAND.get(), SoundSource.HOSTILE, 1.1f, 1f);
        leapCd = 110 + random.nextInt(40);
        setState(IDLE, 0);
    }

    boolean foe(LivingEntity e) {
        if (e instanceof MaoHare) return false;
        if (e instanceof Player && lord() != null) return false;
        if (e instanceof Player p) return !p.isCreative() && !p.isSpectator();
        return e == getTarget();
    }

    void flee() {
        getNavigation().stop();
        fleeTicks = 0;
        setState(FLEE, 0);
        addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1, false, false));
        playSound(ModSounds.PINKY_HARE_HURT.get(), 1f, 1f);
    }

    /** Got away: gone in smoke. */
    public void vanish() {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 18, 0.3, 0.6, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.8, getZ(), 10, 0.3, 0.5, 0.3, 0.02);
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.PINKY_SMOKE.get(), SoundSource.HOSTILE, 0.8f, 1.2f);
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (lord() != null ? src.getEntity() != null && (src.getEntity().getUUID().equals(master) || src.getEntity() instanceof MaoHare h && master.equals(h.master))
                : PinkyEffects.pinky(src.getEntity())) return false;
        if (unkillable) {
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.2, getZ(), 6, 0.3, 0.3, 0.3, 0.2);
            level().playSound(null, blockPosition(), ModSounds.PINKY_CLANG.get(), SoundSource.HOSTILE, 0.6f, 1f);
            return false;
        }
        // the counter stance: a melee blow into the blade is turned aside and answered
        if (state() == COUNTER && src.getEntity() instanceof LivingEntity a && src.getDirectEntity() == a && a.distanceTo(this) < 4.5) {
            a.hurt(blow(), 7);
            PinkyEffects.rupture(a, 1, 3);
            swing(InteractionHand.MAIN_HAND);
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.2, getZ(), 12, 0.3, 0.3, 0.3, 0.3);
            level().playSound(null, blockPosition(), ModSounds.PINKY_PARRY.get(), SoundSource.HOSTILE, 1f, 1f);
            level().playSound(null, blockPosition(), ModSounds.PINKY_CUT_MAO.get(), SoundSource.HOSTILE, 0.8f, 1.05f);
            counterCd = 100 + random.nextInt(40);
            setState(IDLE, 0);
            return false;
        }
        boolean hit = super.hurt(src, amount);
        if (hit && !ambushed && src.getEntity() instanceof LivingEntity by) ambush(by);
        return hit;
    }

    /** (Called to serve: gone with a save, as the rest of the move is.) */
    @Override
    public boolean shouldBeSaved() {
        return master == null && super.shouldBeSaved();
    }

    @Override
    public void die(DamageSource src) {
        super.die(src);
        if (src.getEntity() instanceof ServerPlayer p && !p.getUUID().equals(master)) com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "pinky/hare");
        if (level() instanceof ServerLevel sl && master == null) {
            orders(sl);
            Pinky.slipFrom(sl, this, src);
        }
    }

    /** The last of the pack to fall leaves the orders they carried. */
    void orders(ServerLevel sl) {
        if (dropped) return;
        for (MaoHare h : packmates()) if (h.state() != FLEE) return;
        for (MaoHare h : packmates()) h.dropped = true;
        dropped = true;
        var village = Residence.ensure(sl, blockPosition());
        ItemEntity it = new ItemEntity(sl, getX(), getY() + 0.5, getZ(), Pinky.orders(village));
        it.setDefaultPickUpDelay();
        sl.addFreshEntity(it);
        ProjectMinecraft.LOGGER.info("Pinky: a Mao pack is beaten; its orders name the village at {}", village.toShortString());
    }

    // ------------------------------------------------------------------ life

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && life > 0 && --life == 0) {
            vanish();
            return;
        }
        if (!level().isClientSide && master != null && tickCount % 10 == 0
                && !(((ServerLevel) level()).getEntity(master) instanceof LivingEntity m && m.isAlive())) {
            vanish();
            return;
        }
        if (!level().isClientSide && tickCount % 5 == 0 && lord() instanceof ServerPlayer p) {
            if (!PinkyKit.wearing(p)) {
                vanish();
                return;
            }
            if (getTarget() == null || !getTarget().isAlive()) super.setTarget(PinkyKit.orders(p, this));
        }
        if (level().isClientSide || tickCount % 20 != 0) return;
        Player m = markPlayer();
        // the night's over, or the mark's gone: they leave
        boolean lost = mark != null && (m == null || m.level() != level() || m.distanceTo(this) > 120);
        if (mark != null && getTarget() == null && (lost || level().isDay() && !level().isRaining())) vanish();
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return mark == null && master == null && super.removeWhenFarAway(dist);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putByte("Variant", (byte) variant());
        t.putInt("Pack", pack);
        t.putBoolean("Ambushed", ambushed);
        if (mark != null) t.putUUID("Mark", mark);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        setVariant(t.getByte("Variant"));
        pack = t.getInt("Pack");
        ambushed = t.getBoolean("Ambushed");
        mark = t.hasUUID("Mark") ? t.getUUID("Mark") : null;
    }

    /** Everything a hare does: shadow, ambush, its moves, the plain cuts between them, flight. */
    class HareGoal extends Goal {
        HareGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return isAlive() && (getTarget() != null || state() == FLEE || mark != null && !ambushed);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            if (state() != FLEE) setState(IDLE, 0);
        }

        @Override
        public void tick() {
            attackCd--;
            dashCd--;
            leapCd--;
            counterCd--;
            LivingEntity t = getTarget();
            if (state() == FLEE) {
                runAway(t);
                return;
            }
            if (t != null && master == null && getHealth() < getMaxHealth() * FLEE_AT) {
                flee();
                return;
            }
            if (t == null) {
                shadow();
                return;
            }
            if (!t.isAlive()) {
                setTarget(null);
                return;
            }
            getLookControl().setLookAt(t, 40, 40);
            double dist = distanceTo(t);
            switch (state()) {
                case WINDUP -> {
                    if (--stateTicks <= 0) {
                        if (leapNext) startLeap(t);
                        else startDash(t);
                    }
                    return;
                }
                case DASH -> {
                    if (dashHit == null && getBoundingBox().inflate(0.7).intersects(t.getBoundingBox())) {
                        dashHit = t;
                        swing(InteractionHand.MAIN_HAND);
                        if (t.hurt(blow(), lord() != null ? 4 : 6)) {
                            PinkyEffects.rupture(t, 1, 2);
                            level().playSound(null, blockPosition(), ModSounds.PINKY_CUT_MAO.get(), SoundSource.HOSTILE, 0.65f, 1.05f + random.nextFloat() * 0.1f);
                            if (master != null && lord() == null) PinkyEffects.rite(t, PinkyEffects.IMPEDE, 1);
                        }
                        addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1, false, false));
                    }
                    if (--stateTicks <= 0) {
                        dashCd = 60 + random.nextInt(40);
                        setState(IDLE, 0);
                    }
                    return;
                }
                case LEAP -> {
                    airTicks++;
                    if (airTicks > 3 && onGround() || --stateTicks <= 0) land();
                    return;
                }
                case COUNTER -> {
                    getNavigation().stop();
                    if (--stateTicks <= 0) {
                        counterCd = 60 + random.nextInt(40);
                        setState(IDLE, 0);
                    }
                    return;
                }
                default -> {}
            }
            if (state() == SHADOW) setState(IDLE, 0);
            // choose: hold the counter when they press in, leap at the middle distance, dash from a little off, else plain cuts
            if (counterCd <= 0 && dist < 3.5 && random.nextFloat() < 0.03f) {
                getNavigation().stop();
                setState(COUNTER, 30);
            } else if (leapCd <= 0 && onGround() && dist > 4.5 && dist < 11) {
                windup(true);
            } else if (dashCd <= 0 && dist > 3.2 && dist < 10) {
                windup(false);
            } else {
                getNavigation().moveTo(t, 1.25);
                if (dist < 2.3 && attackCd <= 0) {
                    swing(InteractionHand.MAIN_HAND);
                    doHurtTarget(t);
                    attackCd = 18;
                }
            }
        }

        /** In the grass, at a distance, watching: closer than that and they slip back; found out, or long enough, and they strike. */
        void shadow() {
            Player m = markPlayer();
            if (m == null || m.isSpectator()) return;
            if (state() != SHADOW) setState(SHADOW, 0);
            getLookControl().setLookAt(m, 30, 30);
            shadowTicks++;
            double dist = distanceTo(m);
            if (shadowTicks > AMBUSH_AFTER || dist < 7 && !m.isCreative()) {
                ambush(m);
                return;
            }
            if (tickCount % 20 != 0) return;
            if (dist < 14 || dist > 20) {
                // a point 17 out from the mark, on this hare's side of them, drifting round a little
                Vec3 away = position().subtract(m.position()).multiply(1, 0, 1);
                if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
                double a = Math.atan2(away.z, away.x) + (random.nextDouble() - 0.5) * 0.5;
                Vec3 to = m.position().add(Math.cos(a) * 17, 0, Math.sin(a) * 17);
                getNavigation().moveTo(to.x, to.y, to.z, dist < 14 ? 1.1 : 0.9);
            }
        }

        void runAway(@Nullable LivingEntity from) {
            fleeTicks++;
            if (from == null || fleeTicks > 120 || distanceTo(from) > 28) {
                vanish();
                return;
            }
            if (fleeTicks % 10 == 1 || getNavigation().isDone()) {
                Vec3 to = DefaultRandomPos.getPosAway(MaoHare.this, 16, 7, from.position());
                if (to != null) getNavigation().moveTo(to.x, to.y, to.z, 1.5);
            }
        }
    }
}
