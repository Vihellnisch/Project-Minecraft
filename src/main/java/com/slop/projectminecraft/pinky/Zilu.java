package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Zilu, Mao Adept and Jia Qiu's student (tools/gen_pinky_models.py "zilu": her own blade in her right hand, the Butcherblade on her
 * back). She stands at his left and cuts at whoever he's fighting: a dash cut through them, and three quick cuts up close, each
 * leaving Rupture. In his second phase she steps back out of it; he calls her back now and then (Heed Me, Zilu), and for Answer
 * Me she can't be touched. She never stays without him.
 */
public class Zilu extends PathfinderMob {
    static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Zilu.class, EntityDataSerializers.BYTE);
    /** Her poses (client PinkyRenderers.ZiluModel). */
    public static final int IDLE = 0, WINDUP = 1, DASH = 2, COMBO = 3, LEAVE = 4;
    /** Her subtitles' speaker (client BossClient.SPEAKERS): projectminecraft.boss.zilu.line.N. */
    public static final int SPEAKER = 8, LINE_JOIN = 0, LINE_HEED = 1, LINE_BACK = 2;

    @Nullable public UUID master;
    public int life = -1;
    public boolean unkillable;
    int stateTicks, dashCd = 30, comboCd = 20, leaveTicks;
    @Nullable LivingEntity dashHit;
    Vec3 dashDir = Vec3.ZERO;
    /** (Tours: held still.) */
    public boolean tourHold;

    public Zilu(EntityType<? extends Zilu> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 160).add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.ARMOR, 6)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(STATE, (byte) IDLE);
    }

    public int state() {
        return entityData.get(STATE);
    }

    /** (Client: when her state last changed, in her ticks.) */
    public int stateAt;

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key)) stateAt = tickCount;
    }

    void setState(int s, int ticks) {
        entityData.set(STATE, (byte) s);
        stateTicks = ticks;
    }

    /** (Tours: held in a pose.) */
    public void tourPose(int s) {
        entityData.set(STATE, (byte) s);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /** Out of the shadows at his side: for {@code life} ticks (-1: as long as he wants her), maybe untouchable. */
    public static Zilu join(ServerLevel sl, JiaQiu q, @Nullable LivingEntity target, int life, boolean unkillable) {
        Zilu z = Pinky.ZILU.get().create(sl);
        if (z == null) return null;
        Vec3 side = Vec3.directionFromRotation(0, q.getYRot() - 90).scale(1.8);
        z.moveTo(q.getX() + side.x, q.getY(), q.getZ() + side.z, q.getYRot(), 0);
        z.master = q.getUUID();
        z.life = life;
        z.unkillable = unkillable;
        z.setTarget(target);
        sl.addFreshEntity(z);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, z.getX(), z.getY() + 1, z.getZ(), 14, 0.3, 0.7, 0.3, 0.02);
        sl.playSound(null, z.blockPosition(), ModSounds.PINKY_STEP.get(), SoundSource.HOSTILE, 1f, 0.9f);
        return z;
    }

    @Nullable
    JiaQiu qiu() {
        return master != null && level() instanceof ServerLevel sl && sl.getEntity(master) instanceof JiaQiu q && q.isAlive() ? q : null;
    }

    void say(ServerLevel sl, int line) {
        Network.sendNear(sl, position(), 96, FxPayload.at(FxPayload.BOSS_SAY, getEyePosition()).to(new Vec3(SPEAKER, 0, 0)).data(line));
    }

    /** Out of the fight: a word, back a few steps, gone in smoke. */
    public void leave(boolean word) {
        if (state() == LEAVE) return;
        if (word && level() instanceof ServerLevel sl) say(sl, LINE_BACK);
        setState(LEAVE, 0);
        leaveTicks = 0;
    }

    public void vanish() {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 18, 0.3, 0.7, 0.3, 0.02);
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.PINKY_SMOKE.get(), SoundSource.HOSTILE, 1f, 1f);
        }
        discard();
    }

    float dmg(float mult) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult;
    }

    boolean cut(LivingEntity t, float mult, int pot, int count) {
        t.invulnerableTime = 0;
        if (!t.hurt(damageSources().mobAttack(this), dmg(mult))) return false;
        PinkyEffects.rupture(t, pot, count);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY(0.6), t.getZ(), 1, 0, 0, 0, 0);
            sl.playSound(null, blockPosition(), ModSounds.PINKY_CUT_ZILU.get(), SoundSource.HOSTILE, 0.7f + 0.3f * mult, 0.95f + random.nextFloat() * 0.1f);
        }
        return true;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        JiaQiu boss = qiu();
        if (boss == null && state() != LEAVE) leave(false);
        if (life > 0 && --life == 0 && state() != LEAVE) leave(false);
        dashCd--;
        comboCd--;
        if (state() == LEAVE) {
            // a few steps back from the fight, then gone
            getNavigation().stop();
            Vec3 back = boss != null ? position().subtract(boss.position()).multiply(1, 0, 1) : getLookAngle().scale(-1).multiply(1, 0, 1);
            if (back.lengthSqr() < 0.01) back = new Vec3(1, 0, 0);
            back = back.normalize().scale(0.25);
            setDeltaMovement(back.x, getDeltaMovement().y, back.z);
            if (++leaveTicks > 14) vanish();
            return;
        }
        LivingEntity t = boss != null ? boss.foeNow() : getTarget();
        if (t != null && (!t.isAlive() || t.level() != level())) t = null;
        setTarget(t);
        setAggressive(t != null);
        if (tourHold) {
            getNavigation().stop();
            if (t != null) getLookControl().setLookAt(t);
            if (state() == IDLE) return;
        }
        switch (state()) {
            case WINDUP -> {
                getNavigation().stop();
                if (t != null) faceTo(t);
                if (--stateTicks <= 0) {
                    setState(DASH, 12);
                    dashHit = null;
                    sl.playSound(null, blockPosition(), ModSounds.PINKY_GLIDE.get(), SoundSource.HOSTILE, 1f, 1.35f);
                }
                return;
            }
            case DASH -> {
                setDeltaMovement(dashDir.x * 1.6, getDeltaMovement().y, dashDir.z * 1.6);
                hurtMarked = true;
                sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 1, 0.1, 0.05, 0.1, 0);
                if (t != null && dashHit == null && getBoundingBox().inflate(0.8).intersects(t.getBoundingBox())) {
                    dashHit = t;
                    swing(InteractionHand.MAIN_HAND);
                    cut(t, 1.0f, 1, 2);
                }
                if (--stateTicks <= 0) {
                    setDeltaMovement(getDeltaMovement().multiply(0.2, 1, 0.2));
                    setState(IDLE, 0);
                    dashCd = 60 + random.nextInt(30);
                }
                return;
            }
            case COMBO -> {
                getNavigation().stop();
                if (t != null) faceTo(t);
                int k = 20 - stateTicks;
                if (t != null && (k == 3 || k == 9 || k == 15) && distanceTo(t) < 3.4) {
                    swing(k == 9 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                    boolean hit = cut(t, k == 15 ? 0.85f : 0.6f, 1, 1);
                    if (hit && k == 15) {
                        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1).normalize();
                        t.setDeltaMovement(d.x * 0.6, 0.25, d.z * 0.6);
                        t.hurtMarked = true;
                    }
                    sl.playSound(null, blockPosition(), ModSounds.PINKY_BLADE.get(), SoundSource.HOSTILE, hit ? 0.6f : 1f, 0.85f + k * 0.015f);
                }
                if (--stateTicks <= 0) {
                    setState(IDLE, 0);
                    comboCd = 40 + random.nextInt(30);
                }
                return;
            }
            default -> {}
        }
        if (tourHold) return;
        if (t == null) {
            // at his left, a pace behind
            if (boss != null) {
                Vec3 at = boss.position().add(Vec3.directionFromRotation(0, boss.getYRot() - 90).scale(1.8));
                if (distanceToSqr(at) > 4 && tickCount % 10 == 0) getNavigation().moveTo(at.x, at.y, at.z, 1.0);
                getLookControl().setLookAt(boss.getX(), boss.getEyeY(), boss.getZ());
            }
            return;
        }
        getLookControl().setLookAt(t);
        double d = distanceTo(t);
        if (comboCd <= 0 && d < 2.8) {
            setState(COMBO, 20);
        } else if (dashCd <= 0 && d > 3.5 && d < 11) {
            faceTo(t);
            setState(WINDUP, 7);
        } else if (tickCount % 5 == 0) getNavigation().moveTo(t, 1.2);
    }

    void faceTo(LivingEntity t) {
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return;
        dashDir = d.normalize();
        float yaw = (float) (Mth.atan2(dashDir.z, dashDir.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
    }

    /** (Tours: a move now.) */
    public void force(int move) {
        dashCd = comboCd = 0;
        LivingEntity t = getTarget();
        if (move == DASH && t != null) {
            faceTo(t);
            setState(WINDUP, 7);
        } else if (move == COMBO) setState(COMBO, 20);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        Entity by = src.getEntity();
        if (state() == LEAVE || PinkyEffects.pinky(by)) return false;
        if (unkillable) {
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.2, getZ(), 6, 0.3, 0.3, 0.3, 0.2);
            playSound(ModSounds.PINKY_CLANG.get(), 0.6f, 0.9f);
            return false;
        }
        boolean ok = super.hurt(src, amount);
        // hurt badly: she falls back rather than fall (his student)
        if (ok && getHealth() < getMaxHealth() * 0.25f) {
            setHealth(Math.max(getHealth(), 1));
            leave(true);
            if (by instanceof net.minecraft.server.level.ServerPlayer p) com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "pinky/zilu");
        }
        return ok;
    }

    /** (Only there for one move: gone with a save.) */
    @Override
    public boolean shouldBeSaved() {
        return life < 0 && super.shouldBeSaved();
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (master != null) t.putUUID("Master", master);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.hasUUID("Master")) master = t.getUUID("Master");
        ProjectMinecraft.LOGGER.debug("Pinky: Zilu back from a save");
    }
}
