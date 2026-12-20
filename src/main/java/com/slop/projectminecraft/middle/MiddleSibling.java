package com.slop.projectminecraft.middle;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModItems;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * A Little Brother of the Middle (tools/gen_middle.py sibling_a / sibling_b): a boxer in a palm-print shirt with a lump of
 * gold chain round his arm. Two looks (variants).
 * <p>
 * How he treats you goes by the Middle's {@link Grudge} against you: at 0 he leaves you be (hit him and his brothers all come
 * for you); at 1 or 2 he keeps his distance, stares, and writes you down in his Book; from 3 he comes for you on sight.
 * <p>
 * He boxes: jabs, every third one a Skull Crusher that leaves you sluggish ("Paralyze"). Hit him and he may put his guard up
 * (Ready to Write): hit him through it and he takes half and hits straight back (Multifold Retribution). Every brother who dies
 * near him puts a Vengeance Tattoo on him (to 5): he hits harder, and his tattoos burn.
 */
public class MiddleSibling extends Monster {
    static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(MiddleSibling.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(MiddleSibling.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Byte> VENGEANCE = SynchedEntityData.defineId(MiddleSibling.class, EntityDataSerializers.BYTE);
    public static final int VARIANTS = 2, IDLE = 0, GUARD = 1, WRITING = 2, MAX_VENGEANCE = 5;
    static final net.minecraft.resources.ResourceLocation HIT = ProjectMinecraft.id("sibling_hit");

    int jabs, guardTicks;
    /** Out of a Middle-vs-Thumb brawl (thumb/ThumbSpawns.brawl): he goes for the Thumb. */
    public boolean brawl;

    public MiddleSibling(EntityType<? extends MiddleSibling> type, Level level) {
        super(type, level);
        xpReward = 8;
        setDropChance(EquipmentSlot.OFFHAND, 0f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ARMOR, 2)
                .add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(VARIANT, (byte) 0);
        b.define(STATE, (byte) IDLE);
        b.define(VENGEANCE, (byte) 0);
    }

    public int variant() {
        return entityData.get(VARIANT);
    }

    public void setVariant(int v) {
        entityData.set(VARIANT, (byte) Math.floorMod(v, VARIANTS));
    }

    public int state() {
        return entityData.get(STATE);
    }

    public void setState(int s) {
        entityData.set(STATE, (byte) s);
        setItemSlot(EquipmentSlot.OFFHAND, s == WRITING ? new ItemStack(ModItems.BOOK_OF_VENGEANCE.get()) : ItemStack.EMPTY);
    }

    /** Puts his guard up for {@code ticks} (Ready to Write). */
    public void guard(int ticks) {
        setState(GUARD);
        guardTicks = ticks;
    }

    public int vengeance() {
        return entityData.get(VENGEANCE);
    }

    public void setVengeance(int v) {
        entityData.set(VENGEANCE, (byte) Math.max(0, Math.min(MAX_VENGEANCE, v)));
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new GuardGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false));
        goalSelector.addGoal(4, new WriteGoal());
        goalSelector.addGoal(5, new VisitGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, e -> e instanceof Player p && Grudge.level(p) >= 3));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, com.slop.projectminecraft.thumb.ThumbSoldato.class, 10, true, false, e -> brawl));
    }

    // ------------------------------------------------------------------ talking

    int saidAt = -999;

    /** A line of his to everyone near (over their hotbar): {@code kind} write / attack / avenge, one of three, now and then. */
    void shout(String kind) {
        if (!(level() instanceof ServerLevel sl) || tickCount - saidAt < 200) return;
        saidAt = tickCount;
        Component line = Component.translatable("entity.projectminecraft.middle_sibling").append(": \"")
                .append(Component.translatable("projectminecraft.sibling.line." + kind + "." + random.nextInt(3))).append("\"")
                .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE);
        for (net.minecraft.server.level.ServerPlayer p : sl.getPlayers(e -> e.distanceToSqr(this) < 16 * 16)) p.displayClientMessage(line, true);
    }

    @Override
    public void setTarget(@Nullable LivingEntity t) {
        LivingEntity was = getTarget();
        super.setTarget(t);
        if (was == null && getTarget() instanceof Player) shout("attack");
    }

    // ------------------------------------------------------------------ boxing

    /** A hit at {@code mult} times his punch (and his Vengeance Tattoos on top). */
    boolean strike(Entity target, float mult) {
        AttributeInstance a = getAttribute(Attributes.ATTACK_DAMAGE);
        float k = mult * (1 + 0.1f * vengeance()) * Config.SIBLING_DAMAGE.get().floatValue();
        a.addOrReplacePermanentModifier(new AttributeModifier(HIT, k - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        try {
            return super.doHurtTarget(target);
        } finally {
            a.removeModifier(HIT);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean crush = ++jabs % 3 == 0;
        boolean hit = strike(target, crush ? 1.5f : 1f);
        if (hit && crush && target instanceof LivingEntity le) {
            // Skull Crusher: a hook to the head that leaves you sluggish
            le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), this);
            playSound(com.slop.projectminecraft.registry.ModSounds.MID_HIT.get(), 1.0f, 1.0f);
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.CRIT, le.getX(), le.getEyeY(), le.getZ(), 10, 0.25, 0.2, 0.25, 0.2);
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide) return super.hurt(src, amount);
        Entity by = src.getEntity();
        if (state() == GUARD && by instanceof LivingEntity le && by != this && src.getDirectEntity() == by && distanceToSqr(by) < 16) {
            // Multifold Retribution: through his guard, half of it, and he hits straight back (only for a hit that lands)
            boolean r = super.hurt(src, amount * 0.5f);
            if (!r) return false;
            setState(IDLE);
            guardTicks = 0;
            if (isAlive()) {
                lookAt(le, 360, 360);
                swing(InteractionHand.MAIN_HAND);
                le.invulnerableTime = 0;                                // it lands, whatever hit you a moment ago
                if (strike(le, 1.2f)) le.knockback(0.8, getX() - le.getX(), getZ() - le.getZ());
                playSound(com.slop.projectminecraft.registry.ModSounds.MID_HIT.get(), 1.0f, 0.85f);
                ProjectMinecraft.LOGGER.debug("Little Brother counters {}", le.getName().getString());
            }
            return r;
        }
        boolean r = super.hurt(src, amount);
        if (r && isAlive() && by instanceof LivingEntity && state() != GUARD && random.nextFloat() < Config.SIBLING_GUARD_CHANCE.get()) {
            // Ready to Write: fists up
            setState(GUARD);
            guardTicks = 30;
            playSound(com.slop.projectminecraft.registry.ModSounds.MID_GUARD.get(), 1.0f, 1.1f);
        } else if (r && state() == WRITING) setState(IDLE);
        return r;
    }

    /** He died: each brother near him gets another Vengeance Tattoo. */
    void avenged() {
        boolean said = false;
        for (MiddleSibling s : level().getEntitiesOfClass(MiddleSibling.class, getBoundingBox().inflate(16), s -> s != this && s.isAlive())) {
            if (!said) {
                s.shout("avenge");
                said = true;
            }
            if (s.vengeance() >= MAX_VENGEANCE) continue;
            s.setVengeance(s.vengeance() + 1);
            s.heal(4);
            s.playSound(com.slop.projectminecraft.registry.ModSounds.MID_TATTOO.get(), 0.7f, 1.1f);
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.WITCH, s.getX(), s.getY() + 1.2, s.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource src, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, src, recentlyHit);
        if (!recentlyHit) return;
        spawnAtLocation(new ItemStack(ModItems.GOLD_CHAIN_LINK.get(), 1 + random.nextInt(3)));
        if (random.nextDouble() < Config.DROP_INK.get()) spawnAtLocation(ModItems.ENHANCEMENT_INK.get());
        if (random.nextDouble() < Config.DROP_COUPON.get()) spawnAtLocation(ModItems.HAIR_COUPON.get());
        if (random.nextDouble() < Config.DROP_BOOK.get()) spawnAtLocation(ModItems.BOOK_OF_VENGEANCE.get());
    }

    // ------------------------------------------------------------------ goals

    /** The player a new group's come to look at (not saved: after a reload they just stroll), and for how long more. */
    @Nullable Player visiting;
    int visitTicks;

    public void visit(Player p) {
        visiting = p;
        visitTicks = 20 * 45;
    }

    /** Nobody wanders off and vanishes while they're still on their way to you. */
    @Override
    public boolean removeWhenFarAway(double dist) {
        return visiting == null && super.removeWhenFarAway(dist);
    }

    /** A new group walks over to have a look at you (and then strolls about near you), so they're seen, not just there somewhere. */
    class VisitGoal extends Goal {
        int repath;

        VisitGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        boolean still() {
            if (visiting != null && (visitTicks <= 0 || !visiting.isAlive() || visiting.level() != level() || visiting.isSpectator())) visiting = null;
            return visiting != null && getTarget() == null && state() == IDLE;
        }

        @Override
        public boolean canUse() {
            return still();
        }

        @Override
        public boolean canContinueToUse() {
            return still() && distanceToSqr(visiting) > 6 * 6;
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void tick() {
            visitTicks--;
            if (--repath <= 0) {
                repath = 20;
                getNavigation().moveTo(visiting, 0.9);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            if (visiting != null && distanceToSqr(visiting) <= 6 * 6) visiting = null;     // here: had their look
        }
    }

    /** Fists up for a moment after a hit: he stands his ground, facing whoever hit him. */
    class GuardGoal extends Goal {
        GuardGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return state() == GUARD;
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget() != null ? getTarget() : getLastHurtByMob();
            if (t != null) getLookControl().setLookAt(t, 30, 30);
            if (--guardTicks <= 0) setState(IDLE);
        }

        @Override
        public void stop() {
            if (state() == GUARD) setState(IDLE);
        }
    }

    /**
     * Grudge 1 or 2 and nobody to fight: he keeps his distance from you, stares, and writes you down in his Book (pages
     * turning, a little ink).
     */
    class WriteGoal extends Goal {
        Player who;
        int ticks, cooldown = 40;

        WriteGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Nullable
        Player marked() {
            return level().getNearestPlayer(MiddleSibling.this.getX(), getY(), getZ(), 14,
                    e -> e instanceof Player p && !p.isCreative() && !p.isSpectator() && Grudge.level(p) >= 1 && Grudge.level(p) <= 2);
        }

        @Override
        public boolean canUse() {
            if (getTarget() != null || state() != IDLE || --cooldown > 0) return false;
            who = marked();
            return who != null;
        }

        @Override
        public boolean canContinueToUse() {
            return ticks > 0 && who != null && who.isAlive() && who.level() == level() && !who.isCreative() && !who.isSpectator() && getTarget() == null
                    && state() == WRITING && distanceToSqr(who) < 20 * 20;
        }

        @Override
        public void start() {
            ticks = 80 + random.nextInt(60);
            setState(WRITING);
            getNavigation().stop();
            shout("write");
            ProjectMinecraft.LOGGER.debug("Little Brother writes down {}", who.getName().getString());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            ticks--;
            getLookControl().setLookAt(who, 30, 30);
            if (distanceToSqr(who) < 36) {
                // a step back at a time, never turning his back on you
                getNavigation().stop();
                float yaw = (float) Math.toDegrees(Math.atan2(who.getZ() - getZ(), who.getX() - getX())) - 90;
                setYRot(yaw);
                yBodyRot = yaw;
                getMoveControl().strafe(-0.6f, 0f);
            }
            if (ticks % 20 == 0) playSound(com.slop.projectminecraft.registry.ModSounds.MID_BOOK.get(), 0.8f, 0.9f + random.nextFloat() * 0.2f);
            if (ticks % 6 == 0 && level() instanceof ServerLevel sl) {
                Vec3 hand = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.45)).add(0, 1.1, 0);
                sl.sendParticles(ParticleTypes.SQUID_INK, hand.x, hand.y, hand.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
        }

        @Override
        public void stop() {
            if (state() == WRITING) setState(IDLE);
            cooldown = 200 + random.nextInt(200);
            who = null;
        }
    }

    // ------------------------------------------------------------------ spawning, saving

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        setVariant(random.nextInt(VARIANTS));
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putByte("Variant", (byte) variant());
        t.putByte("Vengeance", (byte) vengeance());
        t.putBoolean("Brawl", brawl);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        setVariant(t.getByte("Variant"));
        setVengeance(t.getByte("Vengeance"));
        brawl = t.getBoolean("Brawl");
        setState(IDLE);            // (not mid-writing after a reload: the Book back out of his hand)
    }
}
