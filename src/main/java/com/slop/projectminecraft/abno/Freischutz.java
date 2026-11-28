package com.slop.projectminecraft.abno;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Der Freischütz (F-01-69, HE), contained: a shadow in a blue cloak with burning blue eyes and a long rifle. He never
 * leaves his unit. Stands still, watches whoever is near, holds a bullet glowing in his left hand; aims when he fires.
 */
public class Freischutz extends PathfinderMob {
    public static final byte POSE_IDLE = 0, POSE_AIM = 1, POSE_STAGGER = 2;
    /** The work console that keeps him (its fight hears his hits). */
    public net.minecraft.core.BlockPos console;
    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(Freischutz.class, EntityDataSerializers.BYTE);

    public Freischutz(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 700)
                .add(Attributes.MOVEMENT_SPEED, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_POSE, POSE_IDLE);
    }

    public byte bodyPose() {
        return entityData.get(DATA_POSE);
    }

    public void setBodyPose(byte p) {
        entityData.set(DATA_POSE, p);
    }

    /** Dark fog: hangs where it's put, thins and fades (vanilla dust). */
    static final net.minecraft.core.particles.DustParticleOptions FOG =
            new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.06f, 0.06f, 0.09f), 1.3f);

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            // he's a shadow: fog seeps off him, mostly from his feet, a little from his hair
            var r = getRandom();
            if (r.nextInt(2) == 0) {
                double a = r.nextDouble() * Math.PI * 2, d = 0.25 + r.nextDouble() * 0.45;
                level().addParticle(FOG, getX() + Math.cos(a) * d, getY() + r.nextDouble() * 0.4, getZ() + Math.sin(a) * d, 0, 0.025, 0);
            }
            if (r.nextInt(3) == 0) {
                // off the curls of fog round his feet
                double a = r.nextDouble() * Math.PI * 2;
                level().addParticle(FOG, getX() + Math.cos(a) * 0.45, getY() + 0.1 + r.nextDouble() * 0.5, getZ() + Math.sin(a) * 0.45, 0, 0.02, 0);
            }
            if (r.nextInt(4) == 0) {
                double a = r.nextDouble() * Math.PI * 2;
                level().addParticle(FOG, getX() + Math.cos(a) * 0.3, getY() + 2.75 + r.nextDouble() * 0.3, getZ() + Math.sin(a) * 0.3, 0, 0.015, 0);
            }
            return;
        }
        // he watches whoever is nearest
        Player p = level().getNearestPlayer(this, 16);
        if (p != null) getLookControl().setLookAt(p, 20, 20);
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("BodyPose", bodyPose());
        if (console != null) tag.putLong("Console", console.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setBodyPose(tag.getByte("BodyPose"));
        if (tag.contains("Console")) console = net.minecraft.core.BlockPos.of(tag.getLong("Console"));
    }
}
