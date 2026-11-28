package com.slop.projectminecraft.abno;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Der Fluchschütze (Fell Bullet), the soldier of the Smoke War: a head of living crimson fire with a cream slash for an eye,
 * a khaki uniform under a torn olive cloak, a Lee-Enfield. He waits on the mound at the heart of his Smoke War Front; step
 * into the ring round it and he fights (FellFight).
 */
public class Fluchschutze extends PathfinderMob {
    public static final byte POSE_IDLE = 0, POSE_AIM = 1, POSE_STAGGER = 2;
    /** Entity event: he fires (recoil, then he works the bolt). */
    public static final byte EVENT_SHOT = 60;
    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(Fluchschutze.class, EntityDataSerializers.BYTE);
    /** What he's aiming at (an entity id, -1 none), where the line points once it's locked, and {kind | 8 when locked}. */
    private static final EntityDataAccessor<Integer> DATA_AIM_TARGET = SynchedEntityData.defineId(Fluchschutze.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> DATA_AIM_POINT = SynchedEntityData.defineId(Fluchschutze.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Byte> DATA_AIM_FLAGS = SynchedEntityData.defineId(Fluchschutze.class, EntityDataSerializers.BYTE);
    /** His Designated Target (Stigmatized: the red circle over it), an entity id or -1. */
    private static final EntityDataAccessor<Integer> DATA_MARK = SynchedEntityData.defineId(Fluchschutze.class, EntityDataSerializers.INT);
    /** Embers off his head: crimson dust that drifts up and fades. */
    static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(0.62f, 0.05f, 0.06f), 0.8f);

    /** Client: the tick he last fired, and how far into the aim he is (0 at ease, 1 levelled). */
    public int shotTick = -1000;
    public float aim, aimO;
    /** Tours: hold the shot animation at this many ticks after the shot (-1: live). */
    public float frozenShot = -1;

    /** The spot he guards (his mound), set when the front places him; else where he first stood. */
    BlockPos home;
    final FellFight fight = new FellFight(this);

    public Fluchschutze(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 600)
                .add(Attributes.MOVEMENT_SPEED, 0.18)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 6)
                .add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_POSE, POSE_IDLE);
        b.define(DATA_AIM_TARGET, -1);
        b.define(DATA_AIM_POINT, new Vector3f());
        b.define(DATA_AIM_FLAGS, (byte) 0);
        b.define(DATA_MARK, -1);
    }

    public byte bodyPose() {
        return entityData.get(DATA_POSE);
    }

    public void setBodyPose(byte p) {
        entityData.set(DATA_POSE, p);
    }

    public FellFight fight() {
        return fight;
    }

    public void setHome(BlockPos p) {
        home = p.immutable();
    }

    public BlockPos home() {
        if (home == null) home = blockPosition();
        return home;
    }

    // ------------------------------------------------------------------ what the clients draw

    /** Client: the entity his aim line follows (null when he's not aiming or it's locked). */
    public Entity aimTarget() {
        int id = entityData.get(DATA_AIM_TARGET);
        return id < 0 ? null : level().getEntity(id);
    }

    public boolean aiming() {
        return entityData.get(DATA_AIM_TARGET) != -1;
    }

    public boolean aimLocked() {
        return (entityData.get(DATA_AIM_FLAGS) & 8) != 0;
    }

    public int aimKind() {
        return entityData.get(DATA_AIM_FLAGS) & 7;
    }

    public Vec3 aimPoint() {
        Vector3f v = entityData.get(DATA_AIM_POINT);
        return new Vec3(v.x, v.y, v.z);
    }

    /** The muzzle of his rifle, levelled at {@code at}. */
    public Vec3 muzzle(Vec3 at, float partial) {
        Vec3 eye = getEyePosition(partial).add(0, -0.25, 0);
        Vec3 d = at.subtract(eye);
        if (d.lengthSqr() < 1e-6) return eye;
        return eye.add(d.normalize().scale(1.05));
    }

    void setAim(Entity target, Vec3 point, int kind, boolean locked) {
        entityData.set(DATA_AIM_TARGET, target == null ? -2 : target.getId());
        entityData.set(DATA_AIM_POINT, new Vector3f((float) point.x, (float) point.y, (float) point.z));
        entityData.set(DATA_AIM_FLAGS, (byte) (kind | (locked ? 8 : 0)));
    }

    void clearAim() {
        entityData.set(DATA_AIM_TARGET, -1);
    }

    public Entity mark() {
        int id = entityData.get(DATA_MARK);
        return id < 0 ? null : level().getEntity(id);
    }

    void setMark(Entity e) {
        entityData.set(DATA_MARK, e == null ? -1 : e.getId());
    }

    /** Server: he fires (the clients play the recoil and the bolt). */
    public void fireAnim() {
        level().broadcastEntityEvent(this, EVENT_SHOT);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_SHOT) shotTick = tickCount;
        else super.handleEntityEvent(id);
    }

    // ------------------------------------------------------------------ the fight

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            aimO = aim;
            aim += ((bodyPose() == POSE_AIM ? 1 : 0) - aim) * 0.25f;
            var r = getRandom();
            if (r.nextInt(2) == 0) {
                // embers lifting off the fire, carried back by it
                double a = r.nextDouble() * Math.PI * 2, d = r.nextDouble() * 0.35;
                level().addParticle(EMBER, getX() + Math.cos(a) * d, getY() + 2.3 + r.nextDouble() * 0.5, getZ() + Math.sin(a) * d, 0, 0.05, 0);
            }
            return;
        }
        if (frozenShot >= 0 || isDeadOrDying()) return;
        fight.tick((ServerLevel) level());
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isInvulnerableTo(source)) return super.hurt(source, amount);
        Entity by = source.getEntity();
        if (by == this || by instanceof GCorpSoldier s && !s.comrade()) return false;
        if (isDeadOrDying() || invulnerableTime > 10) return false;
        float a = fight.onHurt(source, amount);
        return super.hurt(source, a <= 0 ? 0.001f : a);
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && p.getMainHandItem().isEmpty() && p instanceof ServerPlayer sp && fight.pendant(sp))
            return InteractionResult.SUCCESS;
        return super.mobInteract(p, hand);
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide) fight.onDeath();
        super.die(source);
    }

    /** Client: how far into his death he is (ticks, partial included; 0 alive), for the renderer. */
    public float dying;
    /** The tick of his death his egg forms (Limbus: the flash at 0.9 s hides the change). */
    public static final int EGG_AT = 18;

    /**
     * Beaten: he sinks into his stagger while his fire flares, a red glow blooms and a red dome rises off the ground round
     * him and dissolves; at {@link #EGG_AT} a red flash cuts across him and he is his egg (FellFight.toEgg).
     */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (!(level() instanceof ServerLevel sl)) return;
        if (deathTime == 1) fight.tracer(sl, getBoundingBox().getCenter(), position(), 6);
        if (deathTime >= EGG_AT && !isRemoved()) {
            fight.toEgg(sl);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) fight.clearBars();
        super.remove(reason);
    }

    /** Unloaded with the chunk (a player who died and respawned far off): take the bars down too. */
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!level().isClientSide) fight.clearBars();
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("Home", home().asLong());
        fight.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Home")) home = BlockPos.of(tag.getLong("Home"));
        fight.load(tag);
    }
}
