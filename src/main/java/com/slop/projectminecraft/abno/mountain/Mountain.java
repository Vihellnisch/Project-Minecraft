package com.slop.projectminecraft.abno.mountain;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * Mountain of Smiling Bodies (T-01-75, ALEPH): a ball of fused bodies that grows by eating the dead. {@link #ANIMS} are the names
 * in assets/projectminecraft/animations/mountain.json (tools/mountain_anims.py); {@link #balls()} is how many balls it has (0
 * contained, curled up with its mouth shut; 1-3 out and growing), synced so the client draws the right mesh and box.
 */
public class Mountain extends PathfinderMob {
    public static final String[] ANIMS = {"idle", "restless", "walk", "bite", "roar", "slam", "sweep", "vomit", "grow", "shrink", "down"};
    public static final int IDLE = 0, RESTLESS = 1, WALK = 2, BITE = 3, ROAR = 4, SLAM = 5, SWEEP = 6, VOMIT = 7, GROW = 8, SHRINK = 9, DOWN = 10;
    private static final EntityDataAccessor<Byte> DATA_ANIM = SynchedEntityData.defineId(Mountain.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_LEVEL = SynchedEntityData.defineId(Mountain.class, EntityDataSerializers.BYTE);
    public int animStart;
    /** Its breach, while it's out (null contained: nothing touches it). */
    public MountainBreach breach;

    public Mountain(EntityType<? extends Mountain> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 96).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_ANIM, (byte) IDLE);
        b.define(DATA_LEVEL, (byte) 0);
    }

    public int anim() {
        return entityData.get(DATA_ANIM);
    }

    public void setAnim(int a) {
        entityData.set(DATA_ANIM, (byte) a);
        animStart = tickCount;
    }

    public int balls() {
        return entityData.get(DATA_LEVEL);
    }

    public void setBalls(int lv) {
        entityData.set(DATA_LEVEL, (byte) Math.max(0, Math.min(3, lv)));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ANIM.equals(key)) animStart = tickCount;
        if (DATA_LEVEL.equals(key)) refreshDimensions();
    }

    /**
     * Its box is the front ball only (curled up in its pit, a little lower): the balls it grows trail behind, and LobCorp's own
     * rule is that only the main body can be hurt. Narrow enough for the ruin's three-wide doorways.
     */
    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return balls() == 0 ? EntityDimensions.scalable(3.2f, 2.7f) : EntityDimensions.scalable(2.8f, 3.6f);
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
     * Contained, nothing touches it. Out, LobCorp's resistances (R 1.2 weak, W 0.8, B 0.8, P 0.5): plain blows a fifth more,
     * magic and withering a fifth less, armour-piercing half; one blow does at most the config's cap. It can't die: its breach
     * takes off a ball when it's hurt enough, and at its last, suppresses it.
     */
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource src, float amount) {
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (breach == null || src.getEntity() == this || breach.invulnerable()) return false;
        if (amount <= 0) return false;                                           // a snowball doesn't bring it to its last
        if (src.is(net.minecraft.world.damagesource.DamageTypes.MAGIC) || src.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)
                || src.is(net.minecraft.world.damagesource.DamageTypes.WITHER) || src.is(net.minecraft.world.damagesource.DamageTypes.WITHER_SKULL)) amount *= 0.8f;
        else if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)) amount *= 0.5f;
        else if (src.getEntity() != null) amount *= 1.2f;
        amount *= breach.damageFactor();
        amount = Math.min(amount, com.slop.projectminecraft.Config.MOUNTAIN_HIT_CAP.get().floatValue());
        amount = Math.min(amount, getHealth() - 1f);
        if (amount <= 0) {
            breach.atLast();
            return false;
        }
        boolean hit = super.hurt(src, amount);
        if (hit) breach.hurt(src);
        return hit;
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }
}
