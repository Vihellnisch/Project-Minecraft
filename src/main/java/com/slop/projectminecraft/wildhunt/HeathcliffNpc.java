package com.slop.projectminecraft.wildhunt;

import java.util.Comparator;
import javax.annotation.Nullable;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Heathcliff, the LCB Sinner (white shirt, red tie, the REVENGE bat), stranded by the broken-down bus in a storm with the Wild
 * Hunt on his heels. He stands his ground by the bus, bat on his shoulder, until the player comes; then he fights the hunt's
 * ghosts beside them. Players can't hurt him (he's on their side); the hunt can, and if he falls the hunt rides off.
 * WildHuntEvent places him and tells him when to fight; on his own he just keeps near his spot by the bus.
 */
public class HeathcliffNpc extends PathfinderMob {
    public static final byte POSE_IDLE = 0, POSE_READY = 1, POSE_SWING = 2, POSE_DOWN = 3;
    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(HeathcliffNpc.class, EntityDataSerializers.BYTE);
    /** Ticks into the current swing (client: drives the swing pose). */
    /** Down (the hunt struck him to death): Dante's clock turns him back, once. */
    private static final EntityDataAccessor<Boolean> DATA_DOWNED = SynchedEntityData.defineId(HeathcliffNpc.class, EntityDataSerializers.BOOLEAN);
    public static final int DOWN_TICKS = 70;
    private static final EntityDataAccessor<Byte> DATA_SWING = SynchedEntityData.defineId(HeathcliffNpc.class, EntityDataSerializers.BYTE);
    /** Shut in the Erlking's coffin (Every Heathcliff Must Die...): hidden, held, and as big as the coffin, so blows on it land. */
    private static final EntityDataAccessor<Boolean> DATA_TRAPPED = SynchedEntityData.defineId(HeathcliffNpc.class, EntityDataSerializers.BOOLEAN);
    @Nullable ErlkingHeathcliff trapper;
    static final int SWING_TICKS = 10, SWING_HIT = 4, SWING_COOLDOWN = 16;
    static final float BAT_DAMAGE = 8;

    @Nullable Vec3 anchor;
    boolean fighting;
    int cooldown;
    /** Ticks with nobody (WildHuntEvent) owning him: an orphan left from an old session goes. */
    int orphan;
    /** Ticks he's been down (-1: up), and whether Dante has turned him back already. */
    int down = -1;
    boolean revived;
    /** (Client) 0..1 how far he's fallen, for the renderer. */
    public float fallen, fallenO;

    public boolean downed() {
        return entityData.get(DATA_DOWNED);
    }
    /**
     * (Client) the swing's own clock: started from the synced tick when a swing begins, then counted here every tick, so a
     * late update can't knock it back a step (that showed as a stutter on the bat). -1 when not swinging.
     */
    private int clientSwing = -1;

    public HeathcliffNpc(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ARMOR, 4)
                .add(Attributes.ATTACK_DAMAGE, BAT_DAMAGE).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_POSE, POSE_IDLE).define(DATA_SWING, (byte) 0).define(DATA_DOWNED, false).define(DATA_TRAPPED, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    public boolean trapped() {
        return entityData.get(DATA_TRAPPED);
    }

    void trap(ErlkingHeathcliff by) {
        trapper = by;
        entityData.set(DATA_TRAPPED, true);
        getNavigation().stop();
        setBodyPose(POSE_IDLE);
        entityData.set(DATA_SWING, (byte) 0);
    }

    void untrap() {
        trapper = null;
        entityData.set(DATA_TRAPPED, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_TRAPPED.equals(key)) refreshDimensions();
    }

    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        return trapped() ? net.minecraft.world.entity.EntityDimensions.scalable(1.3f, 2.2f) : super.getDefaultDimensions(pose);
    }

    public byte bodyPose() {
        return entityData.get(DATA_POSE);
    }

    public void setBodyPose(byte p) {
        entityData.set(DATA_POSE, p);
    }

    public int swingTicks() {
        return entityData.get(DATA_SWING);
    }

    /** Ticks into the swing for drawing it: the client's own count while it runs, else the synced one (tour stills). */
    public int drawnSwingTicks() {
        return clientSwing >= 0 ? clientSwing : swingTicks();
    }

    /** (Tours: freezes a swing at this tick for a still.) */
    public void setSwingTicks(int t) {
        entityData.set(DATA_SWING, (byte) t);
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        // in the coffin: the players' blows land on it (and wear it down); nothing else gets in
        if (trapped()) {
            if (!level().isClientSide && src.getEntity() instanceof Player p && trapper != null) trapper.coffinHit(p, amount);
            return false;
        }
        // he's on the players' side: they (and falls into the bus's wreckage) don't hurt him
        if (src.getEntity() instanceof Player) return false;
        if (src.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) return false;
        if (level().isClientSide) return super.hurt(src, amount);
        if (down >= 0) return false;
        // the hunt's blows land on him a little softer: he's seen worse than this lot
        if (src.getEntity() != null && (src.getEntity() instanceof ErlkingHeathcliff || src.getEntity().getTags().contains(WildHuntEvent.HUNTER_TAG))) amount *= 0.5f;
        // the first death doesn't take: he goes down, and Dante's clock turns him back
        if (!revived && amount >= getHealth() && WildHuntEvent.owns(this)) {
            setHealth(1);
            down = 0;
            entityData.set(DATA_DOWNED, true);
            setBodyPose(POSE_DOWN);
            getNavigation().stop();
            WildHuntEvent.downed(this);
            level().playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.HEATHCLIFF_HURT.get(), SoundSource.NEUTRAL, 1.2f, 1.0f);
            return false;
        }
        return super.hurt(src, amount);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            fallenO = fallen;
            fallen = downed() ? Math.min(1, fallen + 0.12f) : Math.max(0, fallen - 0.08f);
            if (downed() && tickCount % 4 == 0)
                level().addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD, getX() + (random.nextDouble() - 0.5) * 1.6, getY() + 0.3, getZ() + (random.nextDouble() - 0.5) * 1.6, 0, 0.03, 0);
            if (bodyPose() != POSE_SWING) clientSwing = -1;
            else if (clientSwing < 0 || Math.abs(clientSwing + 1 - swingTicks()) > 2) clientSwing = swingTicks();
            else clientSwing = Math.min(clientSwing + 1, SWING_TICKS);
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (!WildHuntEvent.owns(this)) {
            if (++orphan > 40) discard();
            return;
        }
        orphan = 0;
        if (trapped()) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (trapper == null || !trapper.isAlive()) untrap();
            return;
        }
        if (down >= 0) {
            // down: the clock's hands winding back, then he's up again
            down++;
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (down % 20 == 10) level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.CLOCK_WIND.get(), SoundSource.NEUTRAL, 1.4f, 1.0f);
            if (down == DOWN_TICKS) {
                level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.CLOCK_REWIND.get(), SoundSource.NEUTRAL, 1.6f, 1.0f);
                for (int i = 0; i < 40; i++) {
                    double a = i / 40.0 * Math.PI * 2;
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, getX() + Math.cos(a) * 1.4, getY() + 1.0, getZ() + Math.sin(a) * 1.4, 1, 0, 0.05, 0, 0.02);
                }
                setHealth(getMaxHealth() * 0.5f);
                revived = true;
                down = -1;
                entityData.set(DATA_DOWNED, false);
                setBodyPose(fighting ? POSE_READY : POSE_IDLE);
                WildHuntEvent.revived(this);
            }
            return;
        }
        if (cooldown > 0) cooldown--;
        int sw = swingTicks();
        if (bodyPose() == POSE_SWING) {
            sw++;
            entityData.set(DATA_SWING, (byte) sw);
            LivingEntity t = getTarget();
            if (sw == SWING_HIT && t != null && t.isAlive() && distanceTo(t) < 3.2) {
                t.hurt(damageSources().mobAttack(this), BAT_DAMAGE);
                Vec3 push = t.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.7);
                t.push(push.x, 0.3, push.z);
                level.playSound(null, t.getX(), t.getY() + 1, t.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.NEUTRAL, 1.0f, 0.8f);
            }
            if (sw >= SWING_TICKS) {
                setBodyPose(fighting ? POSE_READY : POSE_IDLE);
                entityData.set(DATA_SWING, (byte) 0);
            }
            return;
        }
        if (fighting) {
            LivingEntity t = hunter(level);
            setTarget(t);
            if (t != null) {
                if (bodyPose() == POSE_IDLE) setBodyPose(POSE_READY);
                getLookControl().setLookAt(t, 40, 40);
                double d = distanceTo(t);
                if (d > 2.3) {
                    if (tickCount % 5 == 0) getNavigation().moveTo(t, 1.2);
                } else {
                    getNavigation().stop();
                    if (cooldown <= 0) {
                        setBodyPose(POSE_SWING);
                        entityData.set(DATA_SWING, (byte) 0);
                        cooldown = SWING_COOLDOWN;
                    }
                }
                return;
            }
        }
        // no one to fight: back to his spot by the bus, watching the nearest player
        if (anchor != null && position().distanceToSqr(anchor) > 9 && tickCount % 10 == 0) getNavigation().moveTo(anchor.x, anchor.y, anchor.z, 1.0);
        Player p = level.getNearestPlayer(this, 24);
        if (p != null) getLookControl().setLookAt(p, 20, 20);
    }

    /** The nearest of the hunt's ghosts near his spot. */
    @Nullable
    LivingEntity hunter(ServerLevel level) {
        Vec3 c = anchor != null ? anchor : position();
        return level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(c, c).inflate(22),
                        m -> m.isAlive() && m.getTags().contains(WildHuntEvent.HUNTER_TAG))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }
}
