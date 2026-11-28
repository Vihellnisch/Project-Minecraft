package com.slop.projectminecraft.abno.mountain;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Bloody remains on the floor: what anything that dies in a ruin with the Mountain of Smiling Bodies leaves behind, for
 * {@link #LIFE} ticks. Loose, the Mountain hunts them down and eats them (three make it grow); the Smile suit eats them too.
 * Nothing collides with them; the client draws one of three heaps (by entity id).
 */
public class Remains extends Entity {
    /** Five minutes. */
    public static final int LIFE = 20 * 300;
    int age;

    public Remains(EntityType<? extends Remains> type, Level level) {
        super(type, level);
        noPhysics = false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!onGround()) {
            setDeltaMovement(getDeltaMovement().add(0, -0.04, 0).scale(0.9));
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
        } else setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if (!level().isClientSide && ++age >= LIFE) discard();
        if (level().isClientSide && random.nextFloat() < 0.04f)
            level().addParticle(net.minecraft.core.particles.ParticleTypes.FALLING_DRIPSTONE_LAVA, getX() + (random.nextDouble() - 0.5) * 0.6, getY() + 0.3, getZ() + (random.nextDouble() - 0.5) * 0.6, 0, 0, 0);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        age = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", age);
    }
}
