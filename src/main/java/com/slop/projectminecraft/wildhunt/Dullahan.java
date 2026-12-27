package com.slop.projectminecraft.wildhunt;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Dullahan, the Wild Hunt's headless steed (tools/gen_dullahan.py): summoned by Wild Hunt Heathcliff's Memorial Procession,
 * ridden by him, gone in smoke when he gets down. It drives itself: it keeps near his target, and on his word charges in a
 * straight line through where they stood, trampling everything in its way. Can't be hurt on its own (blows go to its rider).
 */
public class Dullahan extends PathfinderMob implements net.minecraft.world.entity.PlayerRideableJumping {
    /** What it's doing, for its animation (the client picks walk/gallop by speed otherwise). */
    public static final byte A_NONE = 0, A_CHARGE = 1, A_REAR = 2, A_SUMMON = 3;
    private static final EntityDataAccessor<Byte> DATA_ANIM = SynchedEntityData.defineId(Dullahan.class, EntityDataSerializers.BYTE);
    /** Seat height (block units above its hooves) where the rider's hips go: SEAT y 38.5 px. */
    public static final double SEAT_Y = 38.5 / 16.0, SEAT_Z = 1.0 / 16.0;

    int charge = -1, rear = -1, life;
    /** Wild Hunt of Desolation: a riderless ghost of a horse running one lane and gone (its master's, for whom it tramples). */
    @Nullable ErlkingHeathcliff owner;
    /** Memorial Procession's ghost (a Wild Hunt Identity's): whose blows its trampling is. */
    @Nullable net.minecraft.server.level.ServerPlayer kitOwner;
    boolean stampede;
    float stampedeDamage;
    @Nullable Vec3 chargeDir;
    final java.util.Set<Integer> trampled = new java.util.HashSet<>();
    /** (Client) when the current one-shot animation began (tickCount), and which. */
    public int clientAnimStart;
    private byte clientAnim = -1;

    /** Called up by a Wild Hunt Identity's Memorial Procession: theirs to ride (it goes when they get down). */
    boolean forPlayer;

    public void forPlayer(net.minecraft.world.entity.player.Player p) {
        forPlayer = true;
        rear();
    }

    /** Gone back to the mist now (its rider got down). */
    public void vanishNow() {
        if (level() instanceof ServerLevel level) vanish(level);
        else discard();
    }

    // ---- ridden by a player: theirs to steer
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof net.minecraft.world.entity.player.Player p ? p : super.getControllingPassenger();
    }

    @Override
    protected void tickRidden(net.minecraft.world.entity.player.Player p, Vec3 input) {
        super.tickRidden(p, input);
        if (jumpPending > 0 && onGround()) {
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x, 0.55 + 0.45 * jumpPending, v.z);
            hasImpulse = true;
        }
        jumpPending = 0;
        setRot(p.getYRot(), 0);
        yRotO = yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(net.minecraft.world.entity.player.Player p, Vec3 input) {
        float side = p.xxa * 0.5f, fwd = p.zza;
        if (fwd <= 0) fwd *= 0.3f;
        return new Vec3(side, 0, fwd);
    }

    /** The rider's jump, charged like a horse's (0..1 when let go). */
    float jumpPending;

    @Override
    public void onPlayerJump(int power) {
        jumpPending = power >= 90 ? 1.0f : 0.4f + 0.4f * power / 90f;
    }

    @Override
    public boolean canJump() {
        // asked on the rider's client too (it charges the jump bar and moves the horse), where forPlayer is never set
        return getControllingPassenger() instanceof net.minecraft.world.entity.player.Player;
    }

    @Override
    public void handleStartJump(int power) {}

    @Override
    public void handleStopJump() {}

        @Override
    protected float getRiddenSpeed(net.minecraft.world.entity.player.Player p) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * (p.isSprinting() ? 1.25f : 1f);
    }

    public Dullahan(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.5).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_ANIM, A_NONE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    public byte anim() {
        return entityData.get(DATA_ANIM);
    }

    void setAnim(byte a) {
        entityData.set(DATA_ANIM, a);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        // its big body in a wall or a crowd isn't the rider's
        if (src.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || src.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)) return false;
        // blows on the horse go to its rider
        if (getFirstPassenger() instanceof ErlkingHeathcliff h && src.getEntity() != h) return h.hurt(src, amount);
        if (getFirstPassenger() instanceof net.minecraft.world.entity.player.Player p && src.getEntity() != p) return p.hurt(src, amount);
        return false;
    }

    /** Never saved: a player's is called up again, the Erlking's comes with him. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
        // the rider's feet, so their hips (12 px up) land on the seat (a player rides that much lower by their own
        // vehicle attachment: added back, or they'd sit sunk in its back)
        double lift = passenger instanceof net.minecraft.world.entity.player.Player ? passenger.getVehicleAttachmentPoint(this).y : 0;
        return new Vec3(0, SEAT_Y - 0.75 + lift, SEAT_Z);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Charges in a straight line through {@code at}, on past it by {@code overshoot} blocks. */
    void charge(Vec3 at, double overshoot) {
        Vec3 d = at.subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) d = Vec3.directionFromRotation(0, getYRot());
        chargeDir = d.normalize();
        charge = (int) Math.min(60, (d.length() + overshoot) / CHARGE_SPEED);
        trampled.clear();
        setAnim(A_CHARGE);
        getNavigation().stop();
        level().playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.WH_WHINNY.get(), SoundSource.HOSTILE, 1.4f, 1.0f);
    }

    /** Rears up (its rider getting down, or arriving). */
    void rear() {
        rear = 24;
        charge = -1;
        setAnim(A_REAR);
        getNavigation().stop();
        level().playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.WH_WHINNY.get(), SoundSource.HOSTILE, 1.2f, 1.0f);
    }

    /** Sets it running down a lane for Wild Hunt of Desolation. */
    void stampede(ErlkingHeathcliff owner, Vec3 dir, double dist, float damage) {
        this.owner = owner;
        stampede = true;
        stampedeDamage = damage;
        chargeDir = dir.normalize();
        charge = (int) (dist / CHARGE_SPEED);
        trampled.clear();
        setAnim(A_CHARGE);
    }

    /** A Wild Hunt Identity's Memorial Procession: a ghost of it stampedes {@code dist} blocks along {@code dir}, trampling. */
    public void kitStampede(net.minecraft.server.level.ServerPlayer p, Vec3 dir, double dist, float damage) {
        kitOwner = p;
        stampede = true;
        stampedeDamage = damage;
        chargeDir = dir.normalize();
        charge = (int) (dist / CHARGE_SPEED);
        trampled.clear();
        setAnim(A_CHARGE);
    }

    boolean charging() {
        return charge >= 0;
    }

    static final double CHARGE_SPEED = 0.9;

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            byte a = anim();
            if (a != clientAnim) {
                clientAnim = a;
                clientAnimStart = tickCount;
            }
            if (tickCount % 3 == 0)
                level().addParticle(ParticleTypes.LARGE_SMOKE, getX() + (random.nextDouble() - 0.5) * 0.6, getY() + SEAT_Y + 0.2, getZ() + (random.nextDouble() - 0.5) * 0.6, 0, 0.04, 0);
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (getFirstPassenger() instanceof ErlkingHeathcliff held && com.slop.projectminecraft.apocalypse.Stasis.held(held) || com.slop.projectminecraft.apocalypse.Stasis.held(this)) {     // held still, or its rider: so's the charge
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        life++;
        if (stampede) {
            if (owner == null && kitOwner == null || owner != null && !owner.isAlive() || kitOwner != null && !kitOwner.isAlive() || charge < 0 || horizontalCollision && life > 3) {
                vanish(level);
                return;
            }
            charge--;
            Vec3 d = chargeDir;
            setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            yBodyRot = getYRot();
            setDeltaMovement(d.x * CHARGE_SPEED, getDeltaMovement().y, d.z * CHARGE_SPEED);
            if (kitOwner != null) {
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.9, 0.3, 0.9), e -> com.slop.projectminecraft.identity.WildHuntKit.foeOf(kitOwner, e))) {
                    if (!trampled.add(e.getId())) continue;
                    com.slop.projectminecraft.identity.WildHuntKit.strike(kitOwner, e, stampedeDamage, 1, d.scale(1.2).add(0, 0.5, 0));
                }
            } else for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.7, 0.2, 0.7), owner::foe)) {
                if (!trampled.add(e.getId())) continue;
                owner.strike(e, stampedeDamage, 2, 0, d.scale(1.2).add(0, 0.5, 0));
            }
            if (tickCount % 6 == 0) level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.WH_GALLOP.get(), SoundSource.HOSTILE, 0.8f, 1.0f);
            return;
        }
        if (forPlayer) {
            // a Wild Hunt Identity's horse: it does as they steer, and goes when they get down
            if (rear >= 0 && --rear < 0) setAnim(A_NONE);
            if (!(getFirstPassenger() instanceof net.minecraft.world.entity.player.Player) && life > 10) vanish(level);
            return;
        }
        if (!(getFirstPassenger() instanceof ErlkingHeathcliff rider)) {
            // its rider got down (or fell): it goes back to the mist
            if (life > 10) vanish(level);
            return;
        }
        if (rear >= 0) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (--rear < 0) setAnim(A_NONE);
            return;
        }
        if (charge >= 0) {
            Vec3 d = chargeDir;
            setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            yBodyRot = getYRot();
            yHeadRot = getYRot();
            setDeltaMovement(d.x * CHARGE_SPEED, getDeltaMovement().y, d.z * CHARGE_SPEED);
            AABB box = getBoundingBox().inflate(0.9, 0.2, 0.9).expandTowards(d.scale(1.2));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, rider::foe)) {
                if (!trampled.add(e.getId())) continue;
                rider.trample(e, d);
            }
            if (tickCount % 2 == 0) level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 2, 0.5, 0.05, 0.5, 0.02);
            if (tickCount % 6 == 0) level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.WH_GALLOP.get(), SoundSource.HOSTILE, 1.0f, 1.0f);
            if (--charge < 0 || horizontalCollision) {
                charge = -1;
                setAnim(A_NONE);
                setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
            }
            return;
        }
        // trotting near his target, waiting for his word
        LivingEntity t = rider.getTarget();
        if (t != null && tickCount % 8 == 0 && rider.act == ErlkingHeathcliff.Act.MOUNTED) {
            double dist = distanceTo(t);
            if (dist > 9) getNavigation().moveTo(t, 1.25);
            else if (dist < 5) {
                Vec3 away = position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(6);
                getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 1.1);
            }
        }
        if (t != null) getLookControl().setLookAt(t, 20, 20);
    }

    void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.4, getZ(), 30, 0.8, 1.0, 1.6, 0.03);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.4, getZ(), 24, 0.8, 1.0, 1.6, 0.02);
        discard();
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }
}
