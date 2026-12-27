package com.slop.projectminecraft.abno.scorched;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * Scorched Girl (F-01-02, TETH): a girl burnt to charcoal, a lit match through her chest. {@link #ANIMS} are the names in
 * assets/projectminecraft/animations/scorched_girl.json (tools/scorched_anims.py); {@link #state()} is how far gone she is (0
 * calm, 1 uneasy, 2 breaching: her scribbles and her flame), synced so the client draws the right one.
 */
public class ScorchedGirl extends PathfinderMob {
    public static final String[] ANIMS = {"idle", "cower", "walk", "ignite"};
    public static final int IDLE = 0, COWER = 1, WALK = 2, IGNITE = 3;
    private static final EntityDataAccessor<Byte> DATA_ANIM = SynchedEntityData.defineId(ScorchedGirl.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(ScorchedGirl.class, EntityDataSerializers.BYTE);
    /** Who she's marked in her breach (entity id, -1 none): the client draws a burning match over their head. */
    private static final EntityDataAccessor<Integer> DATA_MARK = SynchedEntityData.defineId(ScorchedGirl.class, EntityDataSerializers.INT);
    public int animStart;
    /** Her breach, while she's out (null contained: nothing touches her). */
    public ScorchedBreach breach;

    public ScorchedGirl(EntityType<? extends ScorchedGirl> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.18).add(Attributes.FOLLOW_RANGE, 96).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_ANIM, (byte) IDLE);
        b.define(DATA_STATE, (byte) 0);
        b.define(DATA_MARK, -1);
    }

    public int anim() {
        return entityData.get(DATA_ANIM);
    }

    public void setAnim(int a) {
        entityData.set(DATA_ANIM, (byte) a);
        animStart = tickCount;
    }

    public int state() {
        return entityData.get(DATA_STATE);
    }

    public void setState(int s) {
        entityData.set(DATA_STATE, (byte) Math.max(0, Math.min(2, s)));
    }

    public int mark() {
        return entityData.get(DATA_MARK);
    }

    public void setMark(int id) {
        entityData.set(DATA_MARK, id);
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

    /**
     * Contained, nothing touches her. Breached she's frail (LobCorp: R 0.5, W 2, B 1, P 2): magic and armour-piercing hurt her
     * double, plain blows half; brought to her last she crumbles (the breach's suppression).
     */
    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource src, float amount) {
        if (level().isClientSide) return false;
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (breach == null || src.getEntity() == this) return false;
        if (src.is(net.minecraft.world.damagesource.DamageTypes.MAGIC) || src.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)
                || src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)) amount *= 2f;
        else amount *= 0.5f;
        if (getHealth() - amount <= 1f) {
            setHealth(1f);
            breach.suppress();
            return true;
        }
        return super.hurt(src, amount);
    }

    @Override
    public void knockback(double strength, double x, double z) {
        if (breach != null) super.knockback(strength * 0.3, x, z);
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
    public boolean fireImmune() {
        return true;
    }
}
