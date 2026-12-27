package com.slop.projectminecraft.abno.siltcurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * The Dream-Devouring Siltcurrent (T-02-21-06, WAW): a blind abyssal fish that swims through the ground of its island out at sea.
 * {@link #ANIMS} are the names in assets/projectminecraft/animations/siltcurrent.json (tools/silt_anims.py). Its fight:
 * {@link SiltFight}. It rests at {@link #home()} (its arena's floor), and moves itself (no gravity, through the ground).
 */
public class Siltcurrent extends PathfinderMob {
    public static final String[] ANIMS = {"idle", "swim", "submerged", "surface", "dive", "headbutt", "pound", "press", "sweep", "charge", "crash",
            "stagger", "wriggle", "sink", "death"};
    public static final int IDLE = 0, SWIM = 1, SUBMERGED = 2, SURFACE = 3, DIVE = 4, HEADBUTT = 5, POUND = 6, PRESS = 7, SWEEP = 8, CHARGE = 9,
            CRASH = 10, STAGGER = 11, WRIGGLE = 12, SINK = 13, DEATH = 14;
    /** Its id for the world's records (beaten once, the extraction recipes). */
    public static final String ABNO = "siltcurrent";
    /** The tick of its death its egg is left behind (the renderer closes it into the egg at 2.25 s). */
    public static final int EGG_AT = 50;
    private static final EntityDataAccessor<Byte> DATA_ANIM = SynchedEntityData.defineId(Siltcurrent.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_TUBES_BROKEN = SynchedEntityData.defineId(Siltcurrent.class, EntityDataSerializers.BOOLEAN);
    public int animStart;
    public final SiltFight fight = new SiltFight(this);
    private BlockPos home;

    public Siltcurrent(EntityType<? extends Siltcurrent> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 800).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64).add(Attributes.FLYING_SPEED, 0.4);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_ANIM, (byte) IDLE);
        b.define(DATA_TUBES_BROKEN, false);
    }

    public int anim() {
        return entityData.get(DATA_ANIM);
    }

    public void setAnim(int a) {
        entityData.set(DATA_ANIM, (byte) a);
        animStart = tickCount;
    }

    public boolean tubesBroken() {
        return entityData.get(DATA_TUBES_BROKEN);
    }

    void setTubesBroken(boolean b) {
        entityData.set(DATA_TUBES_BROKEN, b);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ANIM.equals(key)) animStart = tickCount;
    }

    /** Each tick it's held still (Stasis): its animation stands too, here and for whoever sees it. */
    public void still() {
        animStart++;
        level().broadcastEntityEvent(this, STILL);
    }

    private static final byte STILL = 77;

    @Override
    public void handleEntityEvent(byte id) {
        if (id == STILL) animStart++;
        else super.handleEntityEvent(id);
    }

    public float animTime(float partialTick) {
        return (tickCount - animStart + partialTick) / 20f;
    }

    /** Where it rests: its arena's floor (where it was first put, if nothing set it). */
    public BlockPos home() {
        if (home == null) home = blockPosition();
        return home;
    }

    public void setHome(BlockPos p) {
        home = p.immutable();
    }

    /** A fresh one asleep under its arena (the reef's centre {@code reef}; its arena floor is 4 above). */
    public static Siltcurrent sleeping(ServerLevel level, BlockPos reef) {
        Siltcurrent s = com.slop.projectminecraft.registry.ModEntities.SILTCURRENT.get().create(level);
        if (s == null) return null;
        BlockPos stand = reef.above(4);
        s.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        s.setHome(stand);
        var hp = s.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(com.slop.projectminecraft.Config.SILT_HEALTH.get());
        s.setHealth(s.getMaxHealth());
        level.addFreshEntity(s);
        s.setAnim(SUBMERGED);
        return s;
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if (!level().isClientSide && isAlive() && level() instanceof ServerLevel sl) fight.tick(sl);
    }

    @Override
    protected void customServerAiStep() {
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (level().isClientSide || src.getEntity() == null || src.getEntity() == this || !isAlive()) return false;
        if (invulnerableTime > 10) return false;
        float body = fight.onHurt((ServerLevel) level(), amount, src.getEntity());
        if (body <= 0) {
            invulnerableTime = 20;
            return false;
        }
        return super.hurt(src, body);
    }

    @Override
    public void die(DamageSource src) {
        if (level() instanceof ServerLevel sl) {
            fight.onDeath(sl);
            setAnim(DEATH);
        }
        super.die(src);
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= EGG_AT && level() instanceof ServerLevel sl && !isRemoved()) {
            fight.toEgg(sl);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) fight.clearBars();
        super.remove(reason);
    }

    @Override
    public void onRemovedFromLevel() {
        if (!level().isClientSide) fight.clearBars();
        super.onRemovedFromLevel();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Home", NbtUtils.writeBlockPos(home()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, "Home").ifPresent(this::setHome);
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource src) {
        return com.slop.projectminecraft.registry.ModSounds.SILT_HURT.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return null;   // its fight plays its last call
    }

    @Override
    protected float getSoundVolume() {
        return 3f;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }
}
