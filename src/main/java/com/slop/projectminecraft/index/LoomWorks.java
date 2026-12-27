package com.slop.projectminecraft.index;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** All of the vault that moves: the loom's threads, its wheels, the pendulum (client/index/LoomRenderer draws the lot from here). */
public class LoomWorks extends Entity {
    static final EntityDataAccessor<String> DEEDS = SynchedEntityData.defineId(LoomWorks.class, EntityDataSerializers.STRING);
    static final EntityDataAccessor<Boolean> BLUE = SynchedEntityData.defineId(LoomWorks.class, EntityDataSerializers.BOOLEAN);
    /** (Client:) how far it's gone over to blue, 0 to 1, now and a tick ago. */
    public float blue, blueWas;

    public LoomWorks(EntityType<? extends LoomWorks> type, Level level) {
        super(type, level);
        noCulling = true;
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(DEEDS, "");
        b.define(BLUE, false);
    }

    /** What's on the threads: a line each. */
    public String[] deeds() {
        String s = entityData.get(DEEDS);
        return s.isEmpty() ? new String[0] : s.split("\n");
    }

    void deeds(String lines) {
        entityData.set(DEEDS, lines);
    }

    /** Yan's come apart: the gold goes out of it. */
    void blue(boolean on) {
        entityData.set(BLUE, on);
    }

    public boolean isBlue() {
        return entityData.get(BLUE);
    }

    @Override
    public void tick() {
        super.tick();
        blueWas = blue;
        blue = Math.max(0, Math.min(1, blue + (isBlue() ? 0.03f : -0.02f)));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 128 * 128;
    }

    /** (It's put there afresh each time the vault wakes.) */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {}
}
