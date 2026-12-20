package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.abno.Bleed;
import com.slop.projectminecraft.abno.siltcurrent.SiltEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A Fauvist Student of the Ring (tools/gen_ring_models.py): variant 0/1 the bear builds (the clawed fur arm on the right, the cat
 * tail), 2/3 the bird builds (two wings, the goat-owl mask).
 * <p>
 * They come through a Corridor door to judge a signed canvas ({@link Critique}): walk up to it, study it, turn to the painter and
 * give the grade, then go back through. They fight only if they're attacked, when a painter fails a third time (the execution), or,
 * sometimes, at the sight of a cracked ring. Their moves, from their skills (the SD sheets, 91043/91045):
 * <ul>
 * <li>bear: Wildstroke (the paw raised, a low sweeping lunge, a rising swipe), Dessin Rapide (a shoulder dash, a thrust, an uppercut),
 * and Paint and Unfurl (a dash and slam, the arm raised as it swells red, a huge paw lunge through, a leap and a slam): Rouge, Bleed;</li>
 * <li>bird: Artwork Preparation (wings spread, a slash each way), Brisk Expression (a guard, two slashes, a third with Haste),
 * and Finishing Touch (two slashes, a dash through, wings raised, two low sweeps, the wings come down red): Bleu, Sinking, Haste.</li>
 * </ul>
 */
public class FauvistStudent extends PathfinderMob implements net.minecraft.world.item.trading.Merchant {
    public static final int VARIANTS = 4;
    static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(FauvistStudent.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Byte> ANIM = SynchedEntityData.defineId(FauvistStudent.class, EntityDataSerializers.BYTE);
    /** Their poses (client StudentAnim; timed from {@link #animAt}). */
    public static final int NONE = 0, STUDY = 1, POINT = 2, BEAR_S1 = 3, BEAR_S2 = 4, BEAR_S3 = 5, BIRD_S1 = 6, BIRD_S2 = 7, BIRD_S3 = 8;
    /** The moves' lengths (ticks). */
    public static final int S1_T = 30, S2_T = 34, BEAR_S3_T = 76, BIRD_S1_T = 28, BIRD_S2_T = 30, BIRD_S3_T = 66;
    /** Bear S3: the arm swells red from SWELL to LUNGE; bird S3: the wings go red from RED. */
    public static final int SWELL = 16, LUNGE = 44, RED = 52;
    static final DustParticleOptions ROUGE = new DustParticleOptions(new Vector3f(0.85f, 0.08f, 0.12f), 1.4f),
            BLEU = new DustParticleOptions(new Vector3f(0.15f, 0.3f, 0.85f), 1.4f), WHITE = new DustParticleOptions(new Vector3f(1f, 1f, 1f), 1.1f);

    enum Stage { NONE, ARRIVE, STUDY, VERDICT, LEAVE }

    // ---- client
    /** (Client: when their pose last changed, in their ticks; the pose they were in then; the pose last drawn.) */
    public int animAt;
    @Nullable public float[] blendFrom, shown;

    // ---- the critique
    Stage stage = Stage.NONE;
    int stageTick, delay, stuck;
    double lastD = 1e9;
    boolean lead;
    @Nullable BlockPos canvas;
    @Nullable UUID painter, door, partner;
    @Nullable Vec3 spot;
    /** Whom they've come to execute (a third fail). */
    @Nullable UUID executing;
    int executeTicks;

    // ---- fighting
    int move = NONE, moveTick, cd = 20, bigCd = 120, combo;
    /** Sent away (Rufo's mask, her death): ticks since, -1 for not; the door they leave by. */
    int retreat = -1;
    @Nullable UUID retreatDoor;
    Vec3 dashDir = Vec3.ZERO;
    final Set<UUID> struck = new HashSet<>();
    /** Out at night looking for canvases (they go with the day). */
    boolean roaming;
    /** (Tours: they only do what they're told.) */
    public boolean tourHold;
    /** The atelier's Student (a wing of the Corridor's): stays behind the counter and trades. */
    boolean atelier;

    /** A Student a Ring-wearer's blows pass by: the atelier's, or any while they're in good standing and this one isn't after them. */
    public static boolean spares(net.minecraft.world.entity.player.Player p, LivingEntity e) {
        return e instanceof FauvistStudent s && (s.atelier || Membership.ally(p) && s.getTarget() != p);
    }
    int wing = -1, gen;
    @Nullable Player trader;
    @Nullable net.minecraft.world.item.trading.MerchantOffers offers;

    public FauvistStudent(EntityType<? extends FauvistStudent> type, Level level) {
        super(type, level);
        xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.3).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FightGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                return stage == Stage.NONE && !tourHold && !atelier && super.canUse();
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, FauvistStudent.class).setAlertOthers());
        // a cracked ring: they despise you, and sometimes they show it
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 40, true, false,
                e -> e instanceof Player p && Membership.cracked(p) && stage == Stage.NONE && distanceToSqr(p) < 100));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(VARIANT, (byte) 0);
        b.define(ANIM, (byte) NONE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ANIM.equals(key)) {
            animAt = tickCount;
            blendFrom = shown == null ? null : shown.clone();
        }
    }

    public int variant() {
        return entityData.get(VARIANT);
    }

    public void setVariant(int v) {
        entityData.set(VARIANT, (byte) Math.floorMod(v, VARIANTS));
    }

    public int anim() {
        return entityData.get(ANIM);
    }

    public void setAnim(int a) {
        entityData.set(ANIM, (byte) a);
    }

    /** The bird builds (wings) rather than the bear (the fur arm). */
    public boolean bird() {
        return variant() >= 2;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance diff, MobSpawnType type, SpawnGroupData data) {
        setVariant(random.nextInt(VARIANTS));
        return super.finalizeSpawn(level, diff, type, data);
    }

    // ------------------------------------------------------------------ the critique

    /** Sent to judge a canvas: walk to {@code spot} (after {@code delay} ticks) and look at it; the lead gives the verdict. */
    public void critique(BlockPos canvas, UUID painter, UUID door, Vec3 spot, boolean lead, int delay) {
        this.canvas = canvas;
        this.painter = painter;
        this.door = door;
        this.spot = spot;
        this.lead = lead;
        this.delay = delay;
        stage = Stage.ARRIVE;
        stageTick = 0;
        setPersistenceRequired();
    }

    @Nullable
    ServerPlayer painterPlayer() {
        return painter == null || !(level() instanceof ServerLevel sl) ? null : sl.getServer().getPlayerList().getPlayer(painter);
    }

    @Nullable
    FauvistStudent partnerStudent() {
        return partner != null && level() instanceof ServerLevel sl && sl.getEntity(partner) instanceof FauvistStudent s && s.isAlive() ? s : null;
    }

    @Nullable
    CorridorDoor doorEntity() {
        return door != null && level() instanceof ServerLevel sl && sl.getEntity(door) instanceof CorridorDoor d ? d : null;
    }

    void face(Vec3 at) {
        getLookControl().setLookAt(at.x, at.y, at.z, 30, 30);
        double dx = at.x - getX(), dz = at.z - getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        yBodyRot = yHeadRot = yaw;
    }

    void critiqueTick() {
        stageTick++;
        if ((canvas == null || spot == null) && stage != Stage.LEAVE) {
            toStage(Stage.LEAVE);
            return;
        }
        Vec3 look = canvas == null ? position() : Vec3.atCenterOf(canvas);
        switch (stage) {
            case ARRIVE -> {
                if (stageTick < delay) return;
                if (stageTick == delay + 1 && lead) Critique.say(this, Critique.line(random, "arrive", 3));
                if (!walkTo(spot, 0.12, 0.75) && stageTick < 240 + delay) return;
                {
                    getNavigation().stop();
                    face(look);
                    toStage(Stage.STUDY);
                }
            }
            case STUDY -> {
                face(look);
                if (stageTick == 2) setAnim(STUDY);
                if (stageTick == 40 && !lead) Critique.say(this, Critique.line(random, "study", 5));
                if (stageTick == 75 && lead) Critique.say(this, Critique.line(random, "ponder", 4));
                if (stageTick >= 110) toStage(Stage.VERDICT);
            }
            case VERDICT -> {
                ServerPlayer p = painterPlayer();
                if (p != null) face(p.getEyePosition());
                if (stageTick == 2) setAnim(lead ? POINT : NONE);
                if (stageTick == 8 && lead) {
                    boolean execute = p != null && level().isLoaded(canvas) && level().getBlockEntity(canvas) instanceof CanvasBlockEntity be && be.awaiting()
                            && Critique.verdict(this, partnerStudent(), be, p);
                    if (execute) {
                        execute(p);
                        FauvistStudent other = partnerStudent();
                        if (other != null) other.execute(p);
                        return;
                    }
                }
                if (stageTick >= 80 && executing == null) toStage(Stage.LEAVE);
            }
            case LEAVE -> {
                if (stageTick == 1) {
                    setAnim(NONE);
                    if (lead) Critique.say(this, Critique.line(random, "leave", 3));
                }
                CorridorDoor d = doorEntity();
                if (d == null) {
                    if (stageTick > 60) vanish(null);
                    return;
                }
                if (walkTo(d.position(), 0.6, 0.75) || stageTick > 260) vanish(d);
            }
            default -> {}
        }
    }

    /**
     * Walks toward {@code to}: by the path finder while far, straight in once close (the path finder stops a block short of a spot
     * between blocks). True once there, or as near as they'll get (no closer for a second and a half, within two blocks).
     */
    boolean walkTo(Vec3 to, double near, double speed) {
        double d = position().distanceToSqr(to.x, getY(), to.z);
        if (d <= near) {
            getNavigation().stop();
            return true;
        }
        if (d < 6) {
            getNavigation().stop();
            getMoveControl().setWantedPosition(to.x, to.y, to.z, speed);
        } else if (stageTick % 10 == 1 || getNavigation().isDone()) getNavigation().moveTo(to.x, to.y, to.z, speed);
        stuck = lastD - d < 0.002 ? stuck + 1 : 0;
        lastD = d;
        return stuck > 30 && d < 4;
    }

    void toStage(Stage s) {
        stuck = 0;
        lastD = 1e9;
        stage = s;
        stageTick = 0;
    }

    /** Back through the door (the last one through shuts it). */
    void vanish(@Nullable CorridorDoor d) {
        if (level() instanceof ServerLevel sl) sl.sendParticles(WHITE, getX(), getY(1.0), getZ(), 12, 0.3, 0.6, 0.3, 0);
        FauvistStudent other = partnerStudent();
        if (d != null && (other == null || other.stage != Stage.LEAVE || other.isRemoved())) d.release();
        discard();
    }

    /** Sent away by Rufo: they break off, a door opens behind them, and they're gone through it. */
    public void retreat() {
        if (retreat >= 0) return;
        retreat = 0;
        executing = null;
        setTarget(null);
        move = NONE;
        setAnim(NONE);
        stage = Stage.NONE;
    }

    public boolean retreating() {
        return retreat >= 0;
    }

    void retreatTick(ServerLevel sl) {
        int k = ++retreat;
        setTarget(null);
        if (k == 6) {
            CorridorDoor d = Ring.CORRIDOR_DOOR.get().create(sl);
            if (d != null) {
                Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-1.6);
                d.moveTo(getX() + back.x, getY(), getZ() + back.z, getYRot(), 0);
                d.temporary = true;
                d.setOpen(true);
                sl.addFreshEntity(d);
                retreatDoor = d.getUUID();
                sl.playSound(null, d.blockPosition(), ModSounds.RING_DOOR_OPEN.get(), SoundSource.HOSTILE, 1f, 1f);
            }
        }
        CorridorDoor d = retreatDoor != null && sl.getEntity(retreatDoor) instanceof CorridorDoor cd ? cd : null;
        if (d != null && k > 8) getMoveControl().setWantedPosition(d.getX(), d.getY(), d.getZ(), 1.0);
        if (k > 8 && (d == null || distanceToSqr(d) < 0.8 || k > 50)) {
            sl.sendParticles(WHITE, getX(), getY(1.0), getZ(), 12, 0.3, 0.6, 0.3, 0);
            if (d != null && sl.getEntitiesOfClass(FauvistStudent.class, d.getBoundingBox().inflate(4), s -> s != this && s.retreatDoor != null
                    && s.retreatDoor.equals(retreatDoor)).isEmpty()) d.release();
            discard();
        }
    }

    /** A third fail: they've come to execute the painter. */
    void execute(ServerPlayer p) {
        executing = p.getUUID();
        executeTicks = 0;
        setTarget(p);
        setAnim(NONE);
        stage = Stage.NONE;
    }

    /** Sent through an alarm's door after a vandal (they go back through it once it's over). */
    void hunt(ServerPlayer p, UUID door) {
        this.door = door;
        setPersistenceRequired();
        execute(p);
    }

    /** Made the atelier's Student, in a wing of the Corridor. */
    void atelier(int wing, int gen) {
        atelier = true;
        this.wing = wing;
        this.gen = gen;
        setPersistenceRequired();
        setCustomName(net.minecraft.network.chat.Component.translatable("entity.projectminecraft.fauvist_student.atelier"));
    }

    // ------------------------------------------------------------------ the atelier

    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player p, net.minecraft.world.InteractionHand hand) {
        if (!atelier || !isAlive() || getTarget() != null || trader != null) return super.mobInteract(p, hand);
        if (!level().isClientSide) {
            if (Membership.cracked(p)) Critique.say(this, Critique.line(random, "atelier_refuse", 3), p.getDisplayName());
            else {
                setTradingPlayer(p);
                openTradingScreen(p, getDisplayName(), 1);
            }
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void setTradingPlayer(@Nullable Player p) {
        trader = p;
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return trader;
    }

    @Override
    public net.minecraft.world.item.trading.MerchantOffers getOffers() {
        if (offers == null) offers = Corridor.atelierOffers();
        return offers;
    }

    @Override
    public void overrideOffers(net.minecraft.world.item.trading.MerchantOffers o) {
        offers = o;
    }

    @Override
    public void notifyTrade(net.minecraft.world.item.trading.MerchantOffer o) {
        o.increaseUses();
        playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1f, 0.8f);
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public net.minecraft.sounds.SoundEvent getNotifyTradeSound() {
        return net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide;
    }

    @Override
    public void die(DamageSource src) {
        super.die(src);
        if (atelier && wing >= 0 && level() instanceof ServerLevel sl) Corridor.dirty(sl, wing);
    }

    // ------------------------------------------------------------------ the fight

    @Override
    public boolean canAttack(LivingEntity e) {
        // (a Thread run's are the Mirror's, not the Ring's: they fight whoever's in it, member or not)
        if (e instanceof Player p && Membership.ally(p) && !p.getUUID().equals(executing) && getLastHurtByMob() != p
                && !getTags().contains("projectminecraft_thread_run")) return false;
        return super.canAttack(e);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (wing >= 0 && tickCount % 40 == 0 && level() instanceof ServerLevel sl && Corridor.stale(sl, wing, gen)) {
            discard();
            return;
        }
        if (retreat >= 0 && level() instanceof ServerLevel rsl) {
            retreatTick(rsl);
            return;
        }
        if (tourHold) {
            if (move != NONE) moveTick();
            return;
        }
        if (stage != Stage.NONE) {
            if (getTarget() != null && getLastHurtByMob() == getTarget()) stage = Stage.NONE;     // hit mid-critique: they fight back
            else {
                critiqueTick();
                return;
            }
        }
        if (executing != null) {
            ServerPlayer p = level() instanceof ServerLevel sl ? sl.getServer().getPlayerList().getPlayer(executing) : null;
            if (p == null || !p.isAlive() || p.level() != level() || distanceToSqr(p) > 64 * 64 || ++executeTicks > 20 * 120) {
                executing = null;
                setTarget(null);
                CorridorDoor d = doorEntity();
                if (d != null) toStage(Stage.LEAVE);
            } else if (getTarget() != p) setTarget(p);
        }
        if (cd > 0) cd--;
        if (bigCd > 0) bigCd--;
        if (move != NONE) moveTick();
        // out at night: gone with the morning, if nobody's looking
        if (roaming && tickCount % 100 == 0 && level().isDay() && getTarget() == null && level().getNearestPlayer(this, 24) == null) discard();
    }

    class FightGoal extends Goal {
        FightGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive() && stage == Stage.NONE && !tourHold;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() || move != NONE;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null || move != NONE) return;
            getLookControl().setLookAt(t, 30, 30);
            double d = distanceToSqr(t);
            if (cd <= 0 && d < (bigCd <= 0 ? 25 : 9.5) && hasLineOfSight(t)) {
                getNavigation().stop();
                face(t.position());
                FauvistStudent.this.start(bigCd <= 0 ? (bird() ? BIRD_S3 : BEAR_S3) : (combo++ % 2 == 0 ? (bird() ? BIRD_S1 : BEAR_S1) : (bird() ? BIRD_S2 : BEAR_S2)));
            } else if (getNavigation().isDone() || tickCount % 10 == 0) getNavigation().moveTo(t, 1.05);
        }
    }

    /** Starts a move (tours call this directly). */
    public void start(int m) {
        move = m;
        moveTick = 0;
        struck.clear();
        setAnim(m);
        LivingEntity t = getTarget();
        Vec3 f = t != null ? t.position().subtract(position()).multiply(1, 0, 1) : Vec3.directionFromRotation(0, getYRot());
        dashDir = f.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, getYRot()) : f.normalize();
        if (m == BEAR_S3 || m == BIRD_S3) bigCd = 220 + random.nextInt(80);
        level().playSound(null, blockPosition(), bird() ? ModSounds.RING_WING.get() : ModSounds.RING_GROWL.get(), SoundSource.HOSTILE, bird() ? 0.8f : 0.6f, bird() ? 1.1f : 1.5f);
    }

    int length(int m) {
        return switch (m) {
            case BEAR_S1 -> S1_T;
            case BEAR_S2 -> S2_T;
            case BEAR_S3 -> BEAR_S3_T;
            case BIRD_S1 -> BIRD_S1_T;
            case BIRD_S2 -> BIRD_S2_T;
            case BIRD_S3 -> BIRD_S3_T;
            default -> 0;
        };
    }

    void moveTick() {
        int k = ++moveTick;
        LivingEntity t = getTarget();
        if (t != null && k < 6) face(t.position());
        if (t != null && k == 6) {
            Vec3 f = t.position().subtract(position()).multiply(1, 0, 1);
            if (f.lengthSqr() > 1e-4) dashDir = f.normalize();
        }
        switch (move) {
            case BEAR_S1 -> {
                if (k == 8) push(0.55);
                if (k == 10) arc(3.0, 120, 1.0, 1, 1, 0);
                if (k == 20) {
                    arc(3.0, 120, 1.0, 1, 0, 0);
                    lift(0.35);
                }
            }
            case BEAR_S2 -> {
                if (k == 6) push(0.75);
                if (k == 8) arc(2.6, 100, 0.8, 1, 0, 0);
                if (k == 14) {
                    push(0.35);
                    arc(3.0, 70, 0.8, 1, 0, 0);
                }
                if (k == 21) {
                    arc(2.8, 110, 1.0, 1, 2, 0);
                    lift(0.4);
                }
            }
            case BEAR_S3 -> {
                if (k == 2) push(0.9);
                if (k == 11) blast(2.6, 1.0, 1, 0, 0);
                if (k > SWELL && k < LUNGE && k % 3 == 0 && level() instanceof ServerLevel sl)
                    sl.sendParticles(ROUGE, getX() - Math.cos(Math.toRadians(getYRot())) * 0.4, getY(2.0), getZ() - Math.sin(Math.toRadians(getYRot())) * 0.4,
                            4, 0.35, 0.35, 0.35, 0);
                if (k == LUNGE - 2 && t != null) face(t.position());
                if (k == LUNGE) {
                    struck.clear();
                    if (t != null) dashDir = t.position().subtract(position()).multiply(1, 0, 1).normalize();
                    push(1.7);
                    level().playSound(null, blockPosition(), ModSounds.RING_PUNCH.get(), SoundSource.HOSTILE, 1f, 1.2f);
                }
                if (k >= LUNGE && k <= LUNGE + 7) {
                    path(2.0, 1.8, 2, 2);
                    streak(ROUGE);
                }
                if (k == 56 && t != null) {
                    // turned round on the far side: the leap comes back down on them
                    face(t.position());
                    Vec3 back = t.position().subtract(position()).multiply(1, 0, 1);
                    if (back.lengthSqr() > 1e-4) dashDir = back.normalize();
                }
                if (k == 58) {
                    double far = t == null ? 2 : Math.min(5, Math.sqrt(distanceToSqr(t)));
                    setDeltaMovement(dashDir.x * far * 0.16, 0.62, dashDir.z * far * 0.16);
                }
                if (k == 66) {
                    blast(3.2, 1.5, 2, 1, 0);
                    level().playSound(null, blockPosition(), ModSounds.RING_SLAM.get(), SoundSource.HOSTILE, 0.6f, 1.2f);
                }
            }
            case BIRD_S1 -> {
                if (k == 8) push(0.35);
                if (k == 10) arc(3.2, 150, 0.9, -1, 0, 0);
                if (k == 18) arc(3.2, 150, 0.9, -1, 0, 1);
            }
            case BIRD_S2 -> {
                if (k == 12) arc(3.0, 140, 0.8, -1, 0, 0);
                if (k == 18) arc(3.0, 140, 0.8, -1, 0, 0);
                if (k == 24 && hasEffect(MobEffects.MOVEMENT_SPEED)) arc(3.0, 160, 0.8, -1, 0, 1);
            }
            case BIRD_S3 -> {
                if (k == 8 || k == 14) arc(3.0, 140, 0.8, -1, 0, 0);
                if (k == 20) {
                    struck.clear();
                    push(1.45);
                    level().playSound(null, blockPosition(), ModSounds.RING_DASH.get(), SoundSource.HOSTILE, 1f, 1.2f);
                }
                if (k >= 20 && k <= 26) {
                    path(1.8, 1.0, -1, 2);
                    streak(WHITE);
                }
                if (k == 44 || k == 50) arc(3.5, 200, 1.0, -1, 0, 0);
                if (k == 58) {
                    blast(3.5, 1.6, -2, 0, 3);
                    level().playSound(null, blockPosition(), ModSounds.RING_CLAW.get(), SoundSource.HOSTILE, 1f, 1.1f);
                    addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 0));
                }
            }
            default -> {}
        }
        if (k >= length(move)) {
            move = NONE;
            setAnim(NONE);
            cd = 10 + random.nextInt(16);
        }
    }

    void push(double v) {
        setDeltaMovement(dashDir.x * v, getDeltaMovement().y, dashDir.z * v);
        hurtMarked = true;
    }

    void lift(double v) {
        LivingEntity t = getTarget();
        if (t != null && struck.contains(t.getUUID())) {
            t.setDeltaMovement(t.getDeltaMovement().add(0, v, 0));
            t.hurtMarked = true;
        }
    }

    void streak(DustParticleOptions dust) {
        if (level() instanceof ServerLevel sl) sl.sendParticles(dust, getX(), getY(0.5), getZ(), 6, 0.3, 0.3, 0.3, 0);
    }

    /** Whom their blows land on: who they're fighting, anyone fighting them, and (when they're out to kill) any non-member near. */
    boolean foe(LivingEntity e) {
        if (e == this || e instanceof FauvistStudent || !e.isAlive()) return false;
        if (e == getTarget()) return true;
        if (e instanceof Mob m && m.getTarget() == this) return true;
        return e instanceof Player p && !p.isCreative() && !p.isSpectator() && getTarget() != null && !Membership.ally(p);
    }

    /**
     * A cut in an arc ahead ({@code deg} wide): {@code mult} of their damage; paint +1 Rouge (bear) or -1 Bleu (bird), 2 for two;
     * plus {@code bleed} Bleed and {@code sink} Sinking.
     */
    void arc(double reach, double deg, double mult, int paint, int bleed, int sink) {
        Vec3 f = dashDir;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), this::foe)) {
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            double dist = to.length();
            if (dist > reach + e.getBbWidth() / 2) continue;
            if (dist > 0.6 && Math.toDegrees(Math.acos(Mth.clamp(to.normalize().dot(f), -1, 1))) > deg / 2) continue;
            hit(e, mult, paint, bleed, sink);
        }
        if (level() instanceof ServerLevel sl) {
            for (int i = -2; i <= 2; i++) {
                double a = Math.toRadians(i * deg / 5);
                Vec3 d = new Vec3(f.x * Math.cos(a) - f.z * Math.sin(a), 0, f.x * Math.sin(a) + f.z * Math.cos(a)).scale(reach * 0.7);
                sl.sendParticles(paint > 0 ? ROUGE : BLEU, getX() + d.x, getY(0.55), getZ() + d.z, 3, 0.15, 0.2, 0.15, 0);
            }
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + f.x * 1.4, getY(0.6), getZ() + f.z * 1.4, 1, 0, 0, 0, 0);
        }
        level().playSound(null, blockPosition(), ModSounds.RING_CLAW.get(), SoundSource.HOSTILE, 0.8f,
                bird() ? 1.25f : 0.95f);
    }

    /** All round them. */
    void blast(double r, double mult, int paint, int bleed, int sink) {
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r), this::foe))
            if (e.distanceToSqr(this) < r * r) hit(e, mult, paint, bleed, sink);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(paint > 0 ? ROUGE : BLEU, getX(), getY(0.2), getZ(), 40, r * 0.5, 0.2, r * 0.5, 0);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(0.3), getZ(), 1, 0, 0, 0, 0);
        }
    }

    /** Whatever they run through (once each per move). */
    void path(double r, double mult, int paint, int extra) {
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r * 0.6), this::foe))
            if (!struck.contains(e.getUUID())) hit(e, mult, paint, paint > 0 ? extra : 0, paint < 0 ? extra : 0);
    }

    void hit(LivingEntity e, double mult, int paint, int bleed, int sink) {
        float dmg = (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * mult);
        DamageSource src = damageSources().mobAttack(this);
        e.invulnerableTime = 0;                 // each cut of a combo lands
        if (!e.hurt(src, dmg)) return;
        struck.add(e.getUUID());
        for (int i = 0; i < Math.abs(paint); i++) Blood.mark(e, paint > 0, this);
        if (bleed > 0) Bleed.add(e, bleed, 4, 140);
        if (sink > 0) SiltEffects.sink(e, sink, this);
        e.knockback(0.35, -dashDir.x, -dashDir.z);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        boolean hurt = super.hurt(src, amount);
        // struck mid-critique: the scene's over, they turn on whoever did it
        if (hurt && stage != Stage.NONE && src.getEntity() instanceof LivingEntity by) {
            stage = Stage.NONE;
            setAnim(NONE);
            setTarget(by);
        }
        return hurt;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource src, boolean byPlayer) {
        super.dropCustomDeathLoot(level, src, byPlayer);
        if (byPlayer && random.nextFloat() < 0.06f) spawnAtLocation(new ItemStack(Ring.RING_THREAD.get()));
        if (byPlayer && !atelier && random.nextFloat() < 0.05f) spawnAtLocation(new ItemStack(Ring.GALLERY_INVITATION.get()));   // (her call)
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return roaming && stage == Stage.NONE && executing == null;
    }

    // ------------------------------------------------------------------ saving

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Variant", (byte) variant());
        tag.putBoolean("Roaming", roaming);
        if (atelier) tag.putBoolean("Atelier", true);
        if (wing >= 0) {
            tag.putInt("Wing", wing);
            tag.putInt("Gen", gen);
        }
        if (door != null && stage == Stage.NONE) tag.putUUID("HuntDoor", door);
        if (stage != Stage.NONE && canvas != null && spot != null && painter != null) {
            CompoundTag c = new CompoundTag();
            c.putString("stage", stage.name());
            c.put("canvas", NbtUtils.writeBlockPos(canvas));
            c.putUUID("painter", painter);
            if (door != null) c.putUUID("door", door);
            if (partner != null) c.putUUID("partner", partner);
            c.putDouble("sx", spot.x);
            c.putDouble("sy", spot.y);
            c.putDouble("sz", spot.z);
            c.putBoolean("lead", lead);
            tag.put("Critique", c);
        }
        if (executing != null) tag.putUUID("Executing", executing);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getByte("Variant"));
        roaming = tag.getBoolean("Roaming");
        atelier = tag.getBoolean("Atelier");
        wing = tag.contains("Wing") ? tag.getInt("Wing") : -1;
        gen = tag.getInt("Gen");
        if (tag.hasUUID("HuntDoor")) door = tag.getUUID("HuntDoor");
        if (tag.contains("Critique")) {
            CompoundTag c = tag.getCompound("Critique");
            canvas = NbtUtils.readBlockPos(c, "canvas").orElse(null);
            painter = c.getUUID("painter");
            door = c.hasUUID("door") ? c.getUUID("door") : null;
            partner = c.hasUUID("partner") ? c.getUUID("partner") : null;
            spot = new Vec3(c.getDouble("sx"), c.getDouble("sy"), c.getDouble("sz"));
            lead = c.getBoolean("lead");
            // back from a reload: they pick up where it makes sense (a verdict half-given starts over)
            Stage s;
            try {
                s = Stage.valueOf(c.getString("stage"));
            } catch (IllegalArgumentException ex) {
                s = Stage.NONE;
            }
            stage = s == Stage.VERDICT ? Stage.STUDY : s;
        }
        if (tag.hasUUID("Executing")) executing = tag.getUUID("Executing");
    }

    @Override
    public boolean isPushable() {
        return stage == Stage.NONE && super.isPushable();
    }

    @Override
    public void pushEntities() {
        if (move == NONE) super.pushEntities();
    }
}
