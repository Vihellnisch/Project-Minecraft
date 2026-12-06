package com.slop.projectminecraft.boss;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Mephistopheles, the Limbus bus, come to pick Vergilius up: a scripted effect, not a vehicle. It never collides, never
 * breaks a block and is never saved; whoever spawned it drives it (moves it each tick) and discards it.
 */
public class LimbusBus extends Entity {
    /** How far open the side door is, 0..10. */
    private static final EntityDataAccessor<Byte> DATA_DOOR = SynchedEntityData.defineId(LimbusBus.class, EntityDataSerializers.BYTE);
    /** 0..10: how faded out it is as it drives off. */
    private static final EntityDataAccessor<Byte> DATA_FADE = SynchedEntityData.defineId(LimbusBus.class, EntityDataSerializers.BYTE);
    /** Broken down (the Wild Hunt's storm): it sits tilted, nose down, smoking from the engine. */
    private static final EntityDataAccessor<Boolean> DATA_BROKEN = SynchedEntityData.defineId(LimbusBus.class, EntityDataSerializers.BOOLEAN);
    /** Called with the bus card: its door can be clicked (Faust's Mirror terminal). */
    private static final EntityDataAccessor<Boolean> DATA_CALLED = SynchedEntityData.defineId(LimbusBus.class, EntityDataSerializers.BOOLEAN);
    @org.jetbrains.annotations.Nullable java.util.UUID owner;
    /** Client: how far the wheels have turned (radians), from how far it moved. */
    public float wheelSpin, wheelSpinO;

    public LimbusBus(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(DATA_DOOR, (byte) 0).define(DATA_FADE, (byte) 0).define(DATA_BROKEN, false).define(DATA_CALLED, false);
    }

    public float door() {
        return entityData.get(DATA_DOOR) / 10f;
    }

    public void setDoor(float d) {
        entityData.set(DATA_DOOR, (byte) Math.round(Math.max(0, Math.min(1, d)) * 10));
    }

    public boolean broken() {
        return entityData.get(DATA_BROKEN);
    }

    public void setBroken(boolean b) {
        entityData.set(DATA_BROKEN, b);
    }

    /** Called by this player's bus card (BusCalls): clickable, for them. */
    public void setOwner(java.util.UUID id) {
        owner = id;
        entityData.set(DATA_CALLED, true);
    }

    public boolean called() {
        return entityData.get(DATA_CALLED);
    }

    @Override
    public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (!called()) return net.minecraft.world.InteractionResult.PASS;
        if (!level().isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp && hand == net.minecraft.world.InteractionHand.MAIN_HAND)
            com.slop.projectminecraft.identity.BusCalls.interact(this, sp);
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    public float fade() {
        return entityData.get(DATA_FADE) / 10f;
    }

    public void setFade(float f) {
        entityData.set(DATA_FADE, (byte) Math.round(Math.max(0, Math.min(1, f)) * 10));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            wheelSpinO = wheelSpin;
            double moved = Math.sqrt(Math.pow(getX() - xo, 2) + Math.pow(getZ() - zo, 2));
            // wheel radius ~0.55 blocks
            wheelSpin += (float) (moved / 0.55);
            if (broken()) {
                // smoke pouring out of the engine up front, sparks now and then (seen from far off)
                net.minecraft.world.phys.Vec3 f = net.minecraft.world.phys.Vec3.directionFromRotation(0, getYRot()).scale(-3.6);
                if (random.nextInt(2) == 0) level().addAlwaysVisibleParticle(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                        getX() + f.x + random.nextGaussian() * 0.4, getY() + 2.4, getZ() + f.z + random.nextGaussian() * 0.4, 0, 0.07, 0);
                if (random.nextInt(14) == 0) level().addParticle(net.minecraft.core.particles.ParticleTypes.LAVA, getX() + f.x, getY() + 1.6, getZ() + f.z, 0, 0, 0);
            }
        }
    }

    @Override
    public boolean isPickable() {
        return called() && fade() <= 0;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
