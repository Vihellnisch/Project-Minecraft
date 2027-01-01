package com.slop.projectminecraft.thumb;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.toad.ToadEffects;
import com.slop.projectminecraft.middle.MiddleSibling;
import java.util.EnumSet;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * A Soldato of the Thumb (tools/gen_thumb_wear.py soldato_a / soldato_b): two looks, rank I to III (his badge's chevrons),
 * the bayonet rifle at port arms.
 * <p>
 * How he treats you goes by your {@link Respect}: polite at 0 (bow to him and he tips his hat; outrank him and he salutes),
 * at 1 or 2 he stands and watches you unless you've insulted him or his squad, from 3 he comes for you on sight (unless you
 * outrank him, short of 5). Insult one and he and his squad punish you on the spot.
 * <p>
 * He fights with the rifle: Concussive Stab (Tremor), every third a Burning Stab (Burn); from a few blocks off, Propulsion
 * Slice (a propellant-driven lunge through you that sets off your Tremor); after five stabs he stops to reload (and takes
 * more while he does). Every squadmate who falls near him angers him further (Regola Infranta, to 3): he hits harder.
 */
public class ThumbSoldato extends Monster {
    static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(ThumbSoldato.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Byte> RANK = SynchedEntityData.defineId(ThumbSoldato.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(ThumbSoldato.class, EntityDataSerializers.BYTE);
    public static final int VARIANTS = 2, MAX_RANK = 3, MAX_REGOLA = 3;
    /** What he's doing, for his pose: nothing in particular, tipping his hat, saluting, crouched for a lunge, lunging, reloading. */
    public static final int IDLE = 0, TIP = 1, SALUTE = 2, LUNGE = 3, DASH = 4, RELOAD = 5;
    static final int STABS_PER_RELOAD = 5;
    static final net.minecraft.resources.ResourceLocation HIT = ProjectMinecraft.id("soldato_hit");

    /** The player who insulted him (not saved), so the same fight isn't counted twice. */
    @Nullable UUID offended;
    /** Out of a Middle-vs-Thumb brawl: he goes for the Middle. */
    public boolean brawl;
    /** Called in by Lei Heng mid-fight: striking or killing it is no Infraction. */
    public boolean support;
    int regola, stabs, stateTicks, greetCooldown = 40, lungeCooldown = 60;
    /** Ticks since a blow landed either way, and out of reach or sight of whom he's after; till when he's had enough of them. */
    int chasing, lost, restUntil;
    /** From letting somebody go to minding them again, unless they hit him. */
    static final int REST = 1200;
    @Nullable Player greeted;

    public ThumbSoldato(EntityType<? extends ThumbSoldato> type, Level level) {
        super(type, level);
        xpReward = 8;
        if (!level.isClientSide) {
            setVariant(random.nextInt(VARIANTS));
            setRank(randomRank());
        }
    }

    int randomRank() {
        return random.nextFloat() < 0.6f ? 1 : random.nextFloat() < 0.75f ? 2 : 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 28).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ARMOR, 4)
                .add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(VARIANT, (byte) 0);
        b.define(RANK, (byte) 1);
        b.define(STATE, (byte) IDLE);
    }

    public int variant() {
        return entityData.get(VARIANT);
    }

    public void setVariant(int v) {
        entityData.set(VARIANT, (byte) Math.floorMod(v, VARIANTS));
    }

    public int rank() {
        return entityData.get(RANK);
    }

    public void setRank(int r) {
        entityData.set(RANK, (byte) Math.max(1, Math.min(MAX_RANK, r)));
    }

    /** (Client:) how he was last drawn, and what he's moving from, so he doesn't jump from one pose to the next. */
    public float[] posed, poseFrom;
    public float poseAt;
    public int poseKey;

    public int state() {
        return entityData.get(STATE);
    }

    public void setState(int s) {
        entityData.set(STATE, (byte) s);
    }

    /** Holds a pose for {@code ticks} (the tours, and his own hat tips, salutes and reloads). */
    public void hold(int state, int ticks) {
        setState(state);
        stateTicks = ticks;
    }

    public int regola() {
        return regola;
    }

    /** (Tours: greet and lunge again now, not after the cooldowns.) */
    public void tourReady() {
        greetCooldown = 0;
        lungeCooldown = 0;
    }

    // ------------------------------------------------------------------ who he fights

    /** Whether he comes for {@code p} on sight: from 3 Infractions, unless they outrank him (then only at 5). */
    public boolean hostileTo(Player p) {
        if (p.isCreative() || p.isSpectator()) return false;
        if (tickCount < restUntil) return false;
        int inf = Respect.infractions(p);
        return inf >= Respect.MAX || inf >= Respect.ON_SIGHT && Respect.rank(p) <= rank();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new StanceGoal());
        goalSelector.addGoal(2, new LungeGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(4, new WatchGoal());
        goalSelector.addGoal(5, new VisitGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, LeiHeng.class).setAlertOthers(LeiHeng.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, e -> e instanceof Player p && hostileTo(p)));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, MiddleSibling.class, 10, true, false, e -> brawl));
    }

    /** Insulted by {@code p}: he and his squad (Soldati near him) punish them on the spot. */
    public void punish(ServerPlayer p) {
        for (ThumbSoldato s : level().getEntitiesOfClass(ThumbSoldato.class, getBoundingBox().inflate(16), ThumbSoldato::isAlive)) {
            s.offended = p.getUUID();
            if (s.getTarget() == null || !(s.getTarget() instanceof Player)) s.setTarget(p);
        }
    }

    /** He fell: each Soldato near him takes it personally (Regola Infranta). */
    void fallen() {
        boolean said = false;
        for (ThumbSoldato s : level().getEntitiesOfClass(ThumbSoldato.class, getBoundingBox().inflate(16), s -> s != this && s.isAlive())) {
            if (!said) {
                s.shout("avenge", true);
                said = true;
            }
            if (s.regola >= MAX_REGOLA) continue;
            s.regola++;
            s.heal(4);
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, s.getX(), s.getY() + 2.1, s.getZ(), 3, 0.3, 0.1, 0.3, 0);
        }
    }

    // ------------------------------------------------------------------ talking

    int saidAt = -999;

    /** A line of his over the hotbar of everyone near: {@code kind} bow / salute / watch / attack / avenge, one of three. */
    void shout(String kind, boolean always) {
        if (!(level() instanceof ServerLevel sl) || (!always && tickCount - saidAt < 200)) return;
        saidAt = tickCount;
        Component line = Component.translatable("entity.projectminecraft.thumb_soldato").append(": \"")
                .append(Component.translatable("projectminecraft.soldato.line." + kind + "." + random.nextInt(3))).append("\"")
                .withStyle(kind.equals("bow") || kind.equals("salute") ? ChatFormatting.GOLD : ChatFormatting.RED);
        for (ServerPlayer p : sl.getPlayers(e -> e.distanceToSqr(this) < 16 * 16)) p.displayClientMessage(line, true);
    }

    @Override
    public void setTarget(@Nullable LivingEntity t) {
        LivingEntity was = getTarget();
        super.setTarget(t);
        if (was == null && getTarget() instanceof Player) shout("attack", false);
        if (was != getTarget()) chasing = lost = 0;
    }

    /** Somebody who runs for it gets away: too long with no blow landed, or too far off or out of sight (not with Lei Heng there to see). */
    private void tire() {
        if (!(getTarget() instanceof Player p) || support || brawl) return;
        chasing += 10;
        lost = distanceToSqr(p) > 16 * 16 || !hasLineOfSight(p) ? lost + 10 : Math.max(0, lost - 20);
        if (lost < 100 && chasing < Config.SOLDATO_CHASE.get() * 20 || com.slop.projectminecraft.identity.ThreadRuns.ofRun(this) || ThumbSpawns.near(this, 48) != null) return;
        for (ThumbSoldato s : level().getEntitiesOfClass(ThumbSoldato.class, getBoundingBox().inflate(16), s -> s.isAlive() && s.getTarget() == p && (s == this || s.chasing >= 60))) s.letGo();
        shout("leave", true);
        ProjectMinecraft.LOGGER.debug("Soldato lets {} go ({} ticks without a blow, {} out of reach)", p.getName().getString(), chasing, lost);
    }

    void letGo() {
        targetSelector.getAvailableGoals().forEach(g -> {
            if (g.isRunning()) g.stop();                                     // (or the goal hands him the same one back)
        });
        setTarget(null);
        setLastHurtByMob(null);
        offended = null;
        visiting = null;
        restUntil = tickCount + REST;
        getNavigation().stop();
    }

    // ------------------------------------------------------------------ the rifle

    /** A blow at {@code mult} times his stab (and Regola Infranta on top). */
    boolean strike(Entity target, float mult) {
        AttributeInstance a = getAttribute(Attributes.ATTACK_DAMAGE);
        float k = mult * (1 + 0.15f * regola) * Config.SOLDATO_DAMAGE.get().floatValue();
        a.addOrReplacePermanentModifier(new AttributeModifier(HIT, k - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        try {
            return super.doHurtTarget(target);
        } finally {
            a.removeModifier(HIT);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (state() != IDLE) return false;
        boolean burning = ++stabs % 3 == 0;
        boolean hit = strike(target, burning ? 1.2f : 1f);
        if (hit) chasing = lost = 0;
        if (hit && target instanceof LivingEntity le && level() instanceof ServerLevel sl) {
            if (burning) {
                // Burning Stab: the propellant lit as the bayonet goes in
                ThumbEffects.burn(le, 2, 3);
                sl.sendParticles(ParticleTypes.FLAME, le.getX(), le.getY() + le.getBbHeight() * 0.6, le.getZ(), 10, 0.2, 0.25, 0.2, 0.03);
                playSound(SoundEvents.BLAZE_SHOOT, 0.6f, 1.4f);
            } else {
                // Concussive Stab: the butt and bayonet rattle you
                ToadEffects.addTremor(le, 2);
                playSound(ModSounds.THUMB_STAB.get(), 0.9f, 1f);
            }
        }
        if (stabs >= STABS_PER_RELOAD) {
            stabs = 0;
            hold(RELOAD, 30);
            playSound(ModSounds.THUMB_HINGE_OPEN.get(), 1f, 1f);
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (!level().isClientSide && state() == RELOAD) amount *= 1.25f;            // caught with the cylinder open
        if (!level().isClientSide && (state() == TIP || state() == SALUTE) && src.getEntity() instanceof LivingEntity) setState(IDLE);
        boolean hurt = super.hurt(src, amount);
        if (hurt && src.getEntity() instanceof Player) chasing = lost = restUntil = 0;
        return hurt;
    }

    // ------------------------------------------------------------------ manners

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (stateTicks > 0 && --stateTicks == 0 && (state() == TIP || state() == SALUTE || state() == RELOAD)) {
            setState(IDLE);
            greeted = null;
        }
        if (state() == RELOAD && stateTicks % 8 == 4) playSound(ModSounds.THUMB_CYLINDER.get(), 0.8f, 1.2f);
        lungeCooldown--;
        if (tickCount % 10 == 0) tire();
        if (--greetCooldown > 0 || tickCount % 10 != 0 || state() != IDLE || getTarget() != null) return;
        Player p = level().getNearestPlayer(this, 6);
        if (p == null || p.isSpectator() || p.isCreative() && !Boolean.getBoolean("projectminecraft.tour")) return;
        int inf = Respect.infractions(p);
        Vec3 toMe = position().subtract(p.position()).normalize();
        if (inf == 0 && p.isCrouching() && distanceToSqr(p) < 25 && p.getLookAngle().dot(toMe) > 0.7) {
            // a bow, and he tips his hat
            greet(p, TIP, "bow", 400);
            playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 1.1f);
        } else if (inf < Respect.MAX && Respect.rank(p) > rank()) {
            greet(p, SALUTE, "salute", 1200);
            playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1f, 1.2f);
        }
    }

    void greet(Player p, int pose, String line, int cooldown) {
        greeted = p;
        hold(pose, 30);
        greetCooldown = cooldown;
        shout(line, true);
        if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.slop.projectminecraft.finger.FingerAdvancements.grant(sp, "thumb/" + line);
        ProjectMinecraft.LOGGER.debug("Soldato {} to {}", line, p.getName().getString());
    }

    // ------------------------------------------------------------------ drops, spawning, saving

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource src, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, src, recentlyHit);
        if (!recentlyHit) return;
        spawnAtLocation(new ItemStack(Items.GOLD_NUGGET, 1 + random.nextInt(3)));
        if (random.nextInt(2) == 0) spawnAtLocation(new ItemStack(Items.GUNPOWDER, 1 + random.nextInt(2)));     // spent propellant
        if (random.nextDouble() < Config.DROP_BADGE.get() * (1 + 0.5 * (rank() - 1))) spawnAtLocation(Respect.badge(rank()));
        if (random.nextDouble() < Config.DROP_RIFLE.get()) {
            ItemStack rifle = new ItemStack(com.slop.projectminecraft.registry.ModItems.SOLDATO_RIFLE.get());
            rifle.setDamageValue(random.nextInt(rifle.getMaxDamage() / 2));                     // (well used)
            spawnAtLocation(rifle);
        }
        if (random.nextDouble() < Config.DROP_SUIT.get()) {
            var pieces = com.slop.projectminecraft.thumb.ThumbGear.suitPieces();
            spawnAtLocation(new ItemStack(pieces.get(random.nextInt(pieces.size())).get()));
        }
        // (once you've beaten Lei Heng he only comes when called: his Soldati keep the odd Tigermark Round for you to do it with)
        if (src.getEntity() instanceof net.minecraft.world.entity.player.Player p && Respect.beaten(p) && random.nextFloat() < 0.05f)
            spawnAtLocation(new ItemStack(com.slop.projectminecraft.registry.ModItems.TIGERMARK_ROUND.get()));
    }

    /** The player a new squad's come to look at (not saved), and for how long more. */
    @Nullable Player visiting;
    int visitTicks;

    public void visit(Player p) {
        visiting = p;
        visitTicks = 20 * 45;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return visiting == null && super.removeWhenFarAway(dist);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        setVariant(random.nextInt(VARIANTS));
        setRank(randomRank());
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Variant", (byte) variant());
        tag.putByte("Rank", (byte) rank());
        tag.putByte("Regola", (byte) regola);
        tag.putBoolean("Brawl", brawl);
        tag.putBoolean("Support", support);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getByte("Variant"));
        setRank(tag.getByte("Rank"));
        regola = tag.getByte("Regola");
        brawl = tag.getBoolean("Brawl");
        support = tag.getBoolean("Support");
        if (support) setNoAi(false);           // (saved while he held them still)
        setState(IDLE);
    }

    // ------------------------------------------------------------------ goals

    /** Hat tipped, saluting, or reloading: he stands where he is (facing whoever he greets, or fights). */
    class StanceGoal extends Goal {
        StanceGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return state() == TIP || state() == SALUTE || state() == RELOAD;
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
            LivingEntity at = greeted != null ? greeted : getTarget();
            if (at != null) getLookControl().setLookAt(at, 30, 30);
        }
    }

    /**
     * Propulsion Slice: a few blocks off, he crouches with the rifle back (the propellant hissing), then the charge goes off
     * behind him and he drives through you, bayonet first; it sets off your Tremor.
     */
    class LungeGoal extends Goal {
        int ticks;
        boolean landed;

        LungeGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            if (t == null || state() != IDLE || lungeCooldown > 0 || !onGround()) return false;
            double d = distanceToSqr(t);
            return d > 4 * 4 && d < 10 * 10 && hasLineOfSight(t);
        }

        @Override
        public boolean canContinueToUse() {
            return ticks > 0 && getTarget() != null && getTarget().isAlive() && getTarget().level() == level() && (state() == LUNGE || state() == DASH);
        }

        @Override
        public void start() {
            setState(LUNGE);
            ticks = 14 + 10;
            landed = false;
            setAggressive(true);
            getNavigation().stop();
            playSound(ModSounds.THUMB_HISS.get(), 0.7f, 1.2f);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null || !t.isAlive() || t.level() != level()) {
                ticks = 0;
                return;
            }
            ticks--;
            getLookControl().setLookAt(t, 60, 60);
            if (!(level() instanceof ServerLevel sl)) return;
            Vec3 dir = t.position().subtract(position()).multiply(1, 0, 1).normalize();
            if (state() == LUNGE) {
                setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
                yBodyRot = getYRot();
                if (ticks % 3 == 0) sl.sendParticles(ParticleTypes.SMOKE, getX() - dir.x * 0.5, getY() + 1.0, getZ() - dir.z * 0.5, 2, 0.1, 0.1, 0.1, 0.01);
                if (ticks == 10) {
                    // the charge goes off
                    setState(DASH);
                    setDeltaMovement(dir.scale(1.3).add(0, 0.18, 0));
                    hasImpulse = true;
                    playSound(ModSounds.THUMB_BLAST.get(), 1.2f, 1.1f);
                    sl.sendParticles(ParticleTypes.POOF, getX() - dir.x, getY() + 1, getZ() - dir.z, 12, 0.2, 0.2, 0.2, 0.05);
                    sl.sendParticles(ParticleTypes.FLAME, getX() - dir.x, getY() + 1, getZ() - dir.z, 8, 0.15, 0.15, 0.15, 0.04);
                }
                return;
            }
            sl.sendParticles(ParticleTypes.FLAME, getX() - dir.x * 0.6, getY() + 1.0, getZ() - dir.z * 0.6, 1, 0.05, 0.05, 0.05, 0.0);
            if (!landed && getBoundingBox().inflate(0.7).intersects(t.getBoundingBox())) {
                landed = true;
                swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                t.invulnerableTime = 0;
                if (strike(t, 1.6f)) {
                    chasing = lost = 0;
                    ToadEffects.addTremor(t, 1);
                    ToadEffects.tremorBurst(t, ThumbSoldato.this);
                    t.knockback(0.6, -dir.x, -dir.z);
                }
                setDeltaMovement(getDeltaMovement().scale(0.3));
                ProjectMinecraft.LOGGER.debug("Soldato Propulsion Slice lands on {}", t.getName().getString());
            }
        }

        @Override
        public void stop() {
            if (state() == LUNGE || state() == DASH) setState(IDLE);
            lungeCooldown = 120 + random.nextInt(60);
        }
    }

    /**
     * 1 or 2 Infractions and nobody to fight: he stops what he's doing to watch you, keeping a few paces off, and lets you know
     * he's watching.
     */
    class WatchGoal extends Goal {
        Player who;
        int ticks, cooldown = 40;

        WatchGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Nullable
        Player marked() {
            return tickCount < restUntil ? null : level().getNearestPlayer(getX(), getY(), getZ(), 14, e -> e instanceof Player p && !p.isCreative() && !p.isSpectator()
                    && Respect.infractions(p) >= 1 && Respect.infractions(p) < Respect.ON_SIGHT);
        }

        @Override
        public boolean canUse() {
            if (getTarget() != null || state() != IDLE || --cooldown > 0) return false;
            who = marked();
            return who != null;
        }

        @Override
        public boolean canContinueToUse() {
            return ticks > 0 && who != null && who.isAlive() && who.level() == level() && getTarget() == null && state() == IDLE && distanceToSqr(who) < 20 * 20;
        }

        @Override
        public void start() {
            ticks = 80 + random.nextInt(60);
            getNavigation().stop();
            shout("watch", false);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            ticks--;
            getLookControl().setLookAt(who, 30, 30);
            if (distanceToSqr(who) < 25) {
                getNavigation().stop();
                float yaw = (float) Math.toDegrees(Math.atan2(who.getZ() - getZ(), who.getX() - getX())) - 90;
                setYRot(yaw);
                yBodyRot = yaw;
                getMoveControl().strafe(-0.5f, 0f);
            }
        }

        @Override
        public void stop() {
            cooldown = 200 + random.nextInt(200);
            who = null;
        }
    }

    /** A new squad walks over to have a look at you, so they're seen, not just there somewhere. */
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
            if (visiting != null && distanceToSqr(visiting) <= 6 * 6) visiting = null;
        }
    }
}
