package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.registry.ModSounds;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A Corridor door standing free (tools/gen_ring_items.py door_parts): a white door in a tall gold-edged frame, a dark corridor
 * behind it when open. Its kind:
 * <ul>
 * <li>CRITIQUE: the Students' (temporary: it shuts behind them, or when none are left near it);</li>
 * <li>ENTRANCE: opened with a pass or the Ring; walk through it into your wing of the {@link Corridor} (it shuts once its opener is
 * back out, or if nobody goes through);</li>
 * <li>EXIT: the way back, at the end of a wing's corridor;</li>
 * <li>DECOR: one of the closed doors down a wing's corridor.</li>
 * </ul>
 */
public class CorridorDoor extends Entity {
    static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(CorridorDoor.class, EntityDataSerializers.BOOLEAN);
    public static final int CRITIQUE = 0, ENTRANCE = 1, EXIT = 2, DECOR = 3;
    /** (Client: how far the leaf has swung, 0 shut to 1 open, eased toward OPEN.) */
    public float swing, swingO;
    /** A Student's door (a critique's, an alarm's): it shuts and goes once they've gone back through, or none are left near it. */
    public boolean temporary;
    public int kind = CRITIQUE;
    /** (A wing's doors: which wing, which build of it.) */
    int wing = -1, gen;
    /** (An entrance: who opened it, whether anyone has gone through.) */
    @Nullable UUID owner;
    boolean entered;
    int closing = -1, lonely;

    /** Shut it and let it go. */
    public void release() {
        if (closing < 0) closing = 30;
    }

    public CorridorDoor(EntityType<? extends CorridorDoor> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(OPEN, false);
    }

    public boolean open() {
        return entityData.get(OPEN);
    }

    public void setOpen(boolean o) {
        entityData.set(OPEN, o);
    }

    /** A point {@code dist} out in front of the door. */
    public Vec3 front(double dist) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        return position().add(-Mth.sin(yaw) * dist, 0, Mth.cos(yaw) * dist);
    }

    @Override
    public void tick() {
        super.tick();
        swingO = swing;
        swing += ((open() ? 1f : 0f) - swing) * 0.25f;
        if (!(level() instanceof ServerLevel level)) return;
        if (wing >= 0 && tickCount % 40 == 0 && Corridor.stale(level, wing, gen)) {
            discard();
            return;
        }
        // walking through
        if ((kind == ENTRANCE || kind == EXIT) && open() && closing < 0)
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().deflate(0.15, 0, 0.15))) {
                if (p.isOnPortalCooldown() || p.isPassenger() || !p.isAlive() || p.isSpectator()) continue;
                if (kind == ENTRANCE) {
                    if (owner == null || owner.equals(p.getUUID())) entered = true;
                    Corridor.enter(p, this);
                } else Corridor.leave(p);
            }
        if (kind == ENTRANCE && closing < 0 && tickCount % 20 == 0) {
            ServerPlayer o = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
            if (entered) {
                if (o != null && !Corridor.inCorridor(o.level())) release();
                else if (o == null && (lonely += 20) >= 20 * 300) release();
            } else {
                lonely = level.getNearestPlayer(this, 8) == null ? lonely + 20 : 0;
                if (lonely >= 600) release();
            }
        }
        if (kind == CRITIQUE && temporary && closing < 0 && tickCount % 20 == 0) {
            boolean near = !level.getEntitiesOfClass(FauvistStudent.class, getBoundingBox().inflate(32)).isEmpty();
            lonely = near ? 0 : lonely + 20;
            if (lonely >= 100 || tickCount > 20 * 60 * 10) release();
        }
        if (closing >= 0) {
            if (closing == 22) {
                setOpen(false);
                level.playSound(null, blockPosition(), ModSounds.RING_DOOR_CLOSE.get(), net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1f);
            }
            if (closing-- == 0) discard();
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setOpen(tag.getBoolean("Open"));
        temporary = tag.getBoolean("Temporary");
        kind = tag.getInt("Kind");
        wing = tag.contains("Wing") ? tag.getInt("Wing") : -1;
        gen = tag.getInt("Gen");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        entered = tag.getBoolean("Entered");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Open", open());
        tag.putBoolean("Temporary", temporary);
        tag.putInt("Kind", kind);
        if (wing >= 0) tag.putInt("Wing", wing);
        tag.putInt("Gen", gen);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Entered", entered);
    }
}
