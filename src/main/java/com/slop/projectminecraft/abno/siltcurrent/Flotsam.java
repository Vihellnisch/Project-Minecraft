package com.slop.projectminecraft.abno.siltcurrent;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Flotsam: a heap of wreckage the Siltcurrent's Sweep throws up out of the silt. Solid (you can stand behind it), and only a
 * heavy blow breaks it ({@link #BREAK} damage or more in one hit). Lure its Blind Obsession charge into one and it crashes. Left
 * standing after a charge that missed, it rolls into someone.
 */
public class Flotsam extends Entity {
    public static final float BREAK = 12;
    static final int MAX_AGE = 20 * 90;
    Entity rollAt;
    int rollTicks;

    public Flotsam(EntityType<? extends Flotsam> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
    }

    /** It rolls at {@code who} for a few seconds, and what it hits takes a blow. */
    public void rollAt(Entity who) {
        rollAt = who;
        rollTicks = 50;
        level().playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.SILT_FLOTSAM.get(), SoundSource.HOSTILE, 1.2f, 0.7f);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement().add(0, -0.08, 0);
        if (rollTicks > 0 && rollAt != null && rollAt.isAlive()) {
            rollTicks--;
            Vec3 to = rollAt.position().subtract(position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 0.01) {
                Vec3 d = to.normalize().scale(0.45);
                v = new Vec3(d.x, v.y, d.z);
            }
            setYRot(getYRot() + 14);
            if (!level().isClientSide && getBoundingBox().inflate(0.4).intersects(rollAt.getBoundingBox())) {
                rollAt.hurt(damageSources().source(net.minecraft.world.damagesource.DamageTypes.FALLING_BLOCK, this), 6);
                rollAt.push(v.x * 2, 0.4, v.z * 2);
                if (rollAt instanceof LivingEntity le) SiltEffects.sink(le, 1);
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1.2f, 0.7f);
                rollTicks = 0;
                rollAt = null;
            }
        } else v = new Vec3(v.x * 0.6, v.y, v.z * 0.6);
        setDeltaMovement(v);
        move(MoverType.SELF, getDeltaMovement());
        if (onGround()) setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
        if (!level().isClientSide && tickCount > MAX_AGE) shatter(false);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || isRemoved() || isInvulnerableTo(src)) return false;
        if (amount >= BREAK || src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            shatter(true);
            return true;
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.6f, 1.3f);
        if (src.getEntity() instanceof ServerPlayer p)
            p.displayClientMessage(Component.literal("Flotsam: only a heavy blow breaks it (" + (int) BREAK + "+ damage in one hit)")
                    .withStyle(ChatFormatting.GRAY), true);
        return false;
    }

    /** Broken apart (or swept away), in a burst of splinters. */
    public void shatter(boolean loud) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DARK_OAK_PLANKS.defaultBlockState()), getX(), getY() + 0.7, getZ(), 40, 0.6, 0.5, 0.6, 0.2);
            if (loud) sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.SILT_FLOTSAM.get(), SoundSource.HOSTILE, 2f, 0.9f);
        }
        discard();
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
