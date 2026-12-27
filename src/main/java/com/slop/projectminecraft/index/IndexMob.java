package com.slop.projectminecraft.index;

import javax.annotation.Nullable;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

/** Anyone of the Index: what they are drawn as, and the move they're in (client index/FigureRenderer plays its clip). */
public abstract class IndexMob extends PathfinderMob {
    /** The state, and above it a count of changes (the same move twice is two moves). */
    static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(IndexMob.class, EntityDataSerializers.INT);
    public static final int IDLE = 0;

    /** (Client:) when the state last changed, in their ticks; and the renderer's own. */
    public int stateAt;
    @Nullable public Object anim;
    /** (One who's only there for a scene isn't saved with the world.) */
    boolean kept = true;

    protected IndexMob(EntityType<? extends IndexMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(MOVE, IDLE);
    }

    /** The model, texture and clips they use (models/entity/&lt;figure&gt;_parts.json). */
    public abstract String figure();

    @Override
    public boolean shouldBeSaved() {
        return kept && super.shouldBeSaved();
    }

    /** The clip a state plays; null while they stand or walk. */
    @Nullable
    public String clip(int state) {
        return null;
    }

    public int state() {
        return entityData.get(MOVE) & 31;
    }

    /** (Client:) a number that changes with every move. */
    public int move() {
        return entityData.get(MOVE);
    }

    public void setState(int s) {
        entityData.set(MOVE, (entityData.get(MOVE) >> 5) + 1 << 5 | s);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MOVE.equals(key)) stateAt = tickCount;
    }
}
