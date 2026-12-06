package com.slop.projectminecraft.wildhunt;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.Bleed;
import com.slop.projectminecraft.abno.siltcurrent.SiltEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Wild Hunt's ghosts that Erlking Heathcliff calls up at each turn of the fight (_ref/wildhunt_ghosts, the wiki's 6-44
 * pattern): Sharp Dead Rabbits henchmen, Josephine, Linton and Hindley of the Wild Hunt, and The Reaved Lamenter. Each has the
 * hunt's ghost look and an emotion (Explosive Gloom, Envy or Wrath): kill the one whose emotion matches Erlking's and his own
 * breaks (Spreading Emotions, in ErlkingHeathcliff). Like him they go for you and for Heathcliff both.
 * <ul>
 * <li>Henchman: a nail-studded club. Josephine: three quick slashes of her pale blade (the last makes you bleed). Linton: a
 * fleche, a dashing lunge from a few blocks off, or a thrust up close. Hindley: a sweeping blow of his cane that knocks you
 * back. The Reaved Lamenter: a great pounce (sinking) or a claw.</li>
 * </ul>
 */
public class WildHuntGhost extends Monster {
    public static final byte HENCHMAN = 0, JOSEPHINE = 1, LINTON = 2, HINDLEY = 3, LAMENTER = 4;
    public static final byte NONE = 0, GLOOM = 1, ENVY = 2, WRATH = 3;
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(WildHuntGhost.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_EMOTION = SynchedEntityData.defineId(WildHuntGhost.class, EntityDataSerializers.BYTE);
    static final float[] HEALTH = {20, 30, 30, 34, 60};
    static final float[] DAMAGE = {4, 3, 6, 5, 7};

    int cooldown = 20, attack = -1, combo;
    boolean enraged, onHeath;
    @Nullable Vec3 dash;

    public WildHuntGhost(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        addTag(WildHuntEvent.HUNTER_TAG);
        xpReward = 4;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_VARIANT, HENCHMAN).define(DATA_EMOTION, NONE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    public byte variant() {
        return entityData.get(DATA_VARIANT);
    }

    public byte emotion() {
        return entityData.get(DATA_EMOTION);
    }

    /** Sets it up as {@code variant} with {@code emotion}: health by kind (times the config's hunter health). */
    public void setup(byte variant, byte emotion) {
        entityData.set(DATA_VARIANT, variant);
        entityData.set(DATA_EMOTION, emotion);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH[variant] * Config.HUNTER_HEALTH.get());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(variant == LAMENTER ? 0.36 : variant == LINTON ? 0.33 : 0.3);
        setHealth(getMaxHealth());
        onHeath = random.nextFloat() < 0.2f;
    }

    /** Whom it can hurt: not the hunt, not a downed Heathcliff. */
    boolean foe(LivingEntity e) {
        return e != this && e.isAlive() && !e.getTags().contains(WildHuntEvent.HUNTER_TAG) && !(e instanceof Dullahan)
                && !(e instanceof HeathcliffNpc h && h.downed()) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    @Nullable
    LivingEntity pick(ServerLevel level) {
        LivingEntity player = null, heath = null;
        double pd = 40 * 40, hd = 40 * 40;
        for (ServerPlayer p : level.players())
            if (foe(p) && distanceToSqr(p) < pd) {
                pd = distanceToSqr(p);
                player = p;
            }
        for (HeathcliffNpc h : level.getEntitiesOfClass(HeathcliffNpc.class, getBoundingBox().inflate(40), this::foe))
            if (distanceToSqr(h) < hd) {
                hd = distanceToSqr(h);
                heath = h;
            }
        if (onHeath && heath != null) return heath;
        return player != null ? player : heath;
    }

    void hit(LivingEntity e, float k, int sinking, int bleed, Vec3 push) {
        if (!foe(e)) return;
        if (e.hurt(damageSources().mobAttack(this), DAMAGE[variant()] * k)) {
            SiltEffects.sink(e, sinking, this);
            if (bleed > 0) Bleed.add(e, bleed, Bleed.MAX, 300);
            e.push(push.x, push.y, push.z);
            e.hurtMarked = true;
        }
    }

    @Override
    protected void customServerAiStep() {
        ServerLevel level = (ServerLevel) level();
        LivingEntity t = pick(level);
        setTarget(t);
        if (tickCount % 200 == 0) onHeath = random.nextFloat() < 0.2f;
        if (tickCount % 4 == 0) {
            double c = emotion() == GLOOM ? 0.3 : 0.6;
            level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.0, getZ(), 1, 0.25, 0.4, 0.25, 0.0);
        }
        if (cooldown > 0) cooldown--;
        if (t == null) return;
        getLookControl().setLookAt(t, 30, 30);
        double d = distanceTo(t);
        byte v = variant();
        if (attack >= 0) {
            attack++;
            switch (v) {
                case JOSEPHINE -> {
                    // three quick slashes
                    if (attack == 2 || attack == 7 || attack == 12) {
                        swing(InteractionHand.MAIN_HAND);
                        level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 0.8f, 1.3f);
                        if (d < 2.9) {
                            if (attack > 2) t.invulnerableTime = 0;   // a combo: each slash lands
                            hit(t, 1, 0, attack == 12 ? 1 : 0, Vec3.ZERO);
                        }
                    }
                    if (attack > 14) end(40);
                }
                case LINTON -> {
                    if (dash != null) {
                        // the fleche: a straight dashing lunge
                        setDeltaMovement(dash.x * 1.1, getDeltaMovement().y, dash.z * 1.1);
                        if (d < 1.8) {
                            hit(t, 1.2f, 0, 1, dash.scale(0.6));
                            dash = null;
                        }
                        if (attack > 8 || horizontalCollision) dash = null;
                        if (dash == null) end(50);
                    } else if (attack == 4) {
                        swing(InteractionHand.MAIN_HAND);
                        if (d < 3.0) hit(t, 0.8f, 0, 0, Vec3.ZERO);
                        end(36);
                    }
                }
                case HINDLEY -> {
                    if (attack == 5) {
                        swing(InteractionHand.MAIN_HAND);
                        level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1f, 0.8f);
                        Vec3 f = Vec3.directionFromRotation(0, getYRot());
                        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3, 1, 3), this::foe)) {
                            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
                            if (to.length() < 3.2 && (to.lengthSqr() < 0.3 || to.normalize().dot(f) > 0.1)) hit(e, 1, 0, 0, to.normalize().scale(0.9).add(0, 0.3, 0));
                        }
                        end(40);
                    }
                }
                case LAMENTER -> {
                    if (dash != null) {
                        // mid-pounce: lands on whoever it reaches
                        if (d < 3.4) {
                            hit(t, 1.2f, 2, 0, dash.scale(0.5).add(0, 0.3, 0));
                            dash = null;
                            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WOLF_GROWL, SoundSource.HOSTILE, 1.2f, 0.5f);
                        }
                        if (dash == null || attack > 16 || onGround() && attack > 4) {
                            dash = null;
                            end(60);
                        }
                    } else if (attack == 4) {
                        swing(InteractionHand.MAIN_HAND);
                        if (d < 4.2) hit(t, 0.85f, 1, 0, Vec3.ZERO);
                        end(30);
                    }
                }
                default -> {
                    if (attack == 4) {
                        swing(InteractionHand.MAIN_HAND);
                        level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 0.8f, 0.8f);
                        if (d < 2.8) hit(t, 1, 0, 0, Vec3.ZERO);
                        end(30);
                    }
                }
            }
            return;
        }
        // approach, then attack when ready
        if (cooldown <= 0) {
            if (v == LINTON && d > 3.2 && d < 8) {
                dash = t.position().subtract(position()).multiply(1, 0, 1).normalize();
                attack = 0;
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 0.7f, 1.4f);
                return;
            }
            if (v == LAMENTER && d > 4.5 && d < 12) {
                dash = t.position().subtract(position()).multiply(1, 0, 1).normalize();
                setDeltaMovement(dash.x * 1.15, 0.6, dash.z * 1.15);
                attack = 0;
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.WOLF_GROWL, SoundSource.HOSTILE, 1.2f, 0.6f);
                return;
            }
            if (d < (v == LAMENTER ? 3.9 : 2.6)) {
                attack = 0;
                getNavigation().stop();
                return;
            }
        }
        if (tickCount % 6 == 0 && d > (v == LAMENTER ? 3.2 : 2.0)) getNavigation().moveTo(t, 1.1);
    }

    void end(int cd) {
        attack = -1;
        cooldown = cd + random.nextInt(10);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        Entity by = src.getEntity();
        if (by != null && by != this && (by.getTags().contains(WildHuntEvent.HUNTER_TAG) || by instanceof Dullahan)) return false;
        if (src.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) return false;
        // Excruciating Rage: the enraged henchmen of the last turn take double from those who strike them
        if (enraged && by instanceof Player) amount *= 2;
        return super.hurt(src, amount);
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
