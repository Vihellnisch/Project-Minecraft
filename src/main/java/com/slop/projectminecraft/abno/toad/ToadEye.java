package com.slop.projectminecraft.abno.toad;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * One of the toad's eyes, as a hitbox of its own (as the Ender Dragon's parts): it follows the eye wherever its animation throws it
 * (ToadPaths), so you can aim at it, whether it's in its socket, raised high, or lying on the floor after a slam. Blows on it go to
 * its eye's health (ToadFight), not the body's. A broken eye's hitbox is gone.
 */
public class ToadEye extends PartEntity<BlubberingToad> {
    public final int side;
    private final EntityDimensions size = EntityDimensions.scalable(2.0f, 2.0f);

    public ToadEye(BlubberingToad toad, int side) {
        super(toad);
        this.side = side;
        refreshDimensions();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean isPickable() {
        return getParent().isAlive() && !getParent().eyeBroken(side);
    }

    @Override
    public ItemStack getPickResult() {
        return getParent().getPickResult();
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (isInvulnerableTo(src) || !isPickable()) return false;
        return getParent().hurtEye(side, src, amount);
    }

    @Override
    public boolean is(Entity e) {
        return this == e || getParent() == e;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
