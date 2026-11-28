package com.slop.projectminecraft.abno.onesin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * One Sin and Hundreds of Good Deeds (O-03-03, ZAYIN): a skull in a crown of thorns on a cross, floating about two metres up.
 * It never breaches and nothing harms it. {@link #ANIMS} are the names in assets/projectminecraft/animations/one_sin.json
 * (tools/onesin_anims.py); the server picks one and the client plays it from the tick it changed.
 */
public class OneSin extends PathfinderMob {
    public static final String[] ANIMS = {"idle", "listening", "benediction", "indifferent"};
    public static final int IDLE = 0, LISTENING = 1, BENEDICTION = 2, INDIFFERENT = 3;
    private static final EntityDataAccessor<Byte> DATA_ANIM = SynchedEntityData.defineId(OneSin.class, EntityDataSerializers.BYTE);
    /** Client: the tick the current animation started. */
    public int animStart;

    public OneSin(EntityType<? extends OneSin> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_ANIM, (byte) IDLE);
    }

    public int anim() {
        return entityData.get(DATA_ANIM);
    }

    public void setAnim(int a) {
        entityData.set(DATA_ANIM, (byte) a);
        animStart = tickCount;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ANIM.equals(key)) animStart = tickCount;
    }

    public float animTime(float partialTick) {
        return (tickCount - animStart + partialTick) / 20f;
    }

    /** A ZAYIN that never breaches: nothing touches it (only /kill and the void). */
    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public void tick() {
        setNoGravity(true);
        setDeltaMovement(0, 0, 0);
        super.tick();
        if (!level().isClientSide) {
            int a = anim(), age = tickCount - animStart;
            if (a == BENEDICTION && age > 115 || a == INDIFFERENT && age > 90) setAnim(IDLE);
        }
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return com.slop.projectminecraft.registry.ModSounds.ONESIN_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    protected float getSoundVolume() {
        return 0.8f;
    }
}
