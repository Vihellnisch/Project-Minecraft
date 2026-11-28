package com.slop.projectminecraft.abno;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * An Old G Corp. soldier Der Fluchschütze calls up out of the mud in his second phase: one of the veterans (scythe arm, back
 * sickles) or the Head Manager. They fight for him, and he'd as soon shoot them as you: kill his marked soldier before he
 * does and it costs him. They climb out over a second and a half, and crumble to ash when he's gone.
 * <p>Also a Fell Bullet wearer's comrades ({@link #comrade}, Summon Targets in his E.G.O's resonance): they climb out beside
 * that player, fight their enemies for 30 s and crumble; they count as the player's own (loved ones), to be shot through.
 */
public class GCorpSoldier extends Monster implements net.minecraft.world.entity.OwnableEntity {
    public static final int HEAD_MANAGER = 9, RISE = 30;
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(GCorpSoldier.class, EntityDataSerializers.BYTE);
    UUID owner;
    int ownerMissing;
    /** A player's comrade (their owner is that player), not his soldier; how long it has stood. */
    boolean comrade;
    int life;
    public static final int COMRADE_LIFE = 600;

    public GCorpSoldier(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ARMOR, 4)
                .add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_VARIANT, (byte) 6);
    }

    public int variant() {
        return entityData.get(DATA_VARIANT);
    }

    public boolean headManager() {
        return variant() == HEAD_MANAGER;
    }

    void setup(int variant, Fluchschutze by) {
        entityData.set(DATA_VARIANT, (byte) variant);
        owner = by.getUUID();
        if (variant == HEAD_MANAGER) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(90);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(8);
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.22);
            getAttribute(Attributes.ARMOR).setBaseValue(8);
        }
        setHealth(getMaxHealth());
    }

    /** A player's comrade, risen beside them (Summon Targets): a veteran, fighting their enemies for 30 s. */
    public void setupComrade(int variant, Player by) {
        entityData.set(DATA_VARIANT, (byte) variant);
        owner = by.getUUID();
        comrade = true;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(30);
        setHealth(getMaxHealth());
        setPersistenceRequired();
    }

    public boolean comrade() {
        return comrade;
    }

    @Override
    public UUID getOwnerUUID() {
        return comrade ? owner : null;
    }

    /** A comrade sides with its player and that player's other comrades. */
    @Override
    public boolean isAlliedTo(net.minecraft.world.entity.Entity e) {
        if (comrade && owner != null && (owner.equals(e.getUUID()) || e instanceof GCorpSoldier g && g.comrade && owner.equals(g.owner))) return true;
        return super.isAlliedTo(e);
    }

    /** Who a comrade goes after: monsters (and him), never its own side. */
    boolean comradeTarget(LivingEntity e) {
        return e.isAlive() && (e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof Fluchschutze) && !isAlliedTo(e);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        // his soldiers strike back at whoever hurts them; a comrade never at its own player (who shoots through it on purpose)
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Fluchschutze.class, GCorpSoldier.class) {
            @Override
            public boolean canUse() {
                LivingEntity by = getLastHurtByMob();
                return !(comrade && by != null && isAlliedTo(by)) && super.canUse();
            }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                e -> comrade ? comradeTarget(e) : FellFight.isFighter(e)));
    }

    @Override
    public boolean shouldDespawnInPeaceful() {
        return !comrade;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return !comrade && super.removeWhenFarAway(d);
    }

    public boolean rising() {
        return tickCount < RISE;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        if (rising()) {
            // climbing out of the mud: held still, earth and ash thrown up round him
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (tickCount % 3 == 0)
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(blockPosition().below())), getX(), getY() + 0.1, getZ(), 6, 0.35, 0.05, 0.35, 0.1);
            if (tickCount % 6 == 0) sl.sendParticles(ParticleTypes.ASH, getX(), getY() + 1, getZ(), 10, 0.4, 0.6, 0.4, 0.02);
        }
        if (comrade && ++life >= COMRADE_LIFE) crumble();
        if (tickCount % 20 == 0) {
            boolean ok = owner != null && (comrade ? sl.getPlayerByUUID(owner) instanceof Player p && p.isAlive()
                    : sl.getEntity(owner) instanceof Fluchschutze f && f.isAlive());
            ownerMissing = ok ? 0 : ownerMissing + 20;
            if (ownerMissing > 100) crumble();
        }
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || rising();
    }

    /** He's gone (or the fight's over): the soldier falls apart into ash. */
    public void crumble() {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ASH, getX(), getY() + 1, getZ(), 60, 0.4, 0.9, 0.4, 0.03);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 14, 0.3, 0.7, 0.3, 0.02);
        }
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (rising() && source.getEntity() instanceof Player) amount *= 0.5f;
        return super.hurt(source, amount);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Variant", (byte) variant());
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Comrade", comrade);
        tag.putInt("Life", life);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_VARIANT, tag.getByte("Variant"));
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        comrade = tag.getBoolean("Comrade");
        life = tag.getInt("Life");
    }
}
