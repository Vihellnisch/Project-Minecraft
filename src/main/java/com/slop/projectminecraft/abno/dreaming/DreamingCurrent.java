package com.slop.projectminecraft.abno.dreaming;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * The Dreaming Current (T-02-71, WAW): the little shark who sees the ocean through candy. For now his body and animations;
 * his unit, works and breach come next. {@link #ANIMS} are the names in assets/projectminecraft/animations/dreaming_current.json
 * (made by tools/gen_dreaming_model.py); the server picks one and the client plays it from the tick it changed.
 */
public class DreamingCurrent extends PathfinderMob {
    public static final String[] ANIMS = {"idle", "swim", "cast", "cast_dash", "dash", "delay", "dead"};
    public static final int IDLE = 0, SWIM = 1, CAST = 2, CAST_DASH = 3, DASH = 4, DELAY = 5, DEAD = 6;
    private static final EntityDataAccessor<Byte> DATA_ANIM = SynchedEntityData.defineId(DreamingCurrent.class, EntityDataSerializers.BYTE);
    /** Client: the tick the current animation started. */
    public int animStart;
    /** Server: the breach he's on (null when he's in his unit, where nothing can hurt him), and the Delay (double damage). */
    public DreamingBreach breach;
    public boolean delayed;

    public DreamingCurrent(EntityType<? extends DreamingCurrent> type, Level level) {
        super(type, level);
    }

    /** His armour (was 14 and 8: too hard to bring down). */
    public static final double ARMOR = 13, TOUGHNESS = 6;

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 600).add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ARMOR, ARMOR).add(Attributes.ARMOR_TOUGHNESS, TOUGHNESS).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_ANIM, (byte) IDLE);
    }

    public int anim() {
        return entityData.get(DATA_ANIM);
    }

    public void setAnim(int a) {
        entityData.set(DATA_ANIM, (byte) a);
        animStart = tickCount;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ANIM.equals(key)) animStart = tickCount;
    }

    /**
     * Contained, nothing touches him. Breached: weak to the body (melee and arrows x1.5), resistant to magic (x0.5), double in
     * the Delay, and no one hit above {@link com.slop.projectminecraft.Config#DREAM_HIT_CAP}; the blow that would kill him
     * suppresses him instead (belly up, then back to his unit).
     */
    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource src, float amount) {
        if (level().isClientSide) return false;
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (breach == null || breach.suppressed()) return false;
        if (src.is(net.minecraft.world.damagesource.DamageTypes.MAGIC) || src.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)) amount *= 0.5f;
        else if (src.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE) || src.getDirectEntity() instanceof net.minecraft.world.entity.LivingEntity) amount *= 1.5f;
        if (delayed) amount *= 2f;
        if (breach.penitent()) amount *= 1.5f;   // One Sin heard a confession
        amount = Math.min(amount, com.slop.projectminecraft.Config.DREAM_HIT_CAP.get().floatValue());
        if (getHealth() - amount <= 1f) {
            setHealth(1f);
            breach.suppress();
            return true;
        }
        return super.hurt(src, amount);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    /** His body doesn't shove what he swims through (ending a charge on you threw you back); only his hits and tongues do. */
    @Override
    protected void pushEntities() {
    }

    @Override
    public void tick() {
        // out of his unit he swims through the air, moved by his breach
        boolean out = breach != null || anim() != IDLE;
        setNoGravity(out || isNoGravity());
        noPhysics = out;
        super.tick();
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    /** Seconds into the current animation. */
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

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Anim", (byte) anim());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setAnim(tag.getByte("Anim"));
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return breach == null ? com.slop.projectminecraft.registry.ModSounds.DREAM_IDLE.get() : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource src) {
        return com.slop.projectminecraft.registry.ModSounds.DREAM_HURT.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return com.slop.projectminecraft.registry.ModSounds.DREAM_DEAD.get();
    }
}
