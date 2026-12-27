package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One of distorted Yan's claws, chained to his shoulder. He gives the orders ({@link YanDistorted}); how each blow goes is here. It can't
 * be killed, only left limp. Hit hard enough while it's winding up, it loses its grip on what it was doing.
 */
public class YanHand extends IndexMob {
    /** How much bigger than its model it is. */
    public static final float SIZE = 2.2f;
    public static final int FIST = 1, COMPRESS = 2, SHIELD = 3, FLURRY = 4, BRAND = 5, LOCK = 6, LIMP = 7, FALL = 8, RISE = 9, HURT = 10;
    static final String[] CLIPS = {null, "fist", "compress", "shield", "flurry", "brand", "lock", "limp", "fall", "rise", "hurt"};
    /** Ticks a move takes (tools/yan_moves.py); and until when a blow can still break it. */
    static final int[] LENGTH = {0, 36, 46, 0, 50, 44, 40, 0, 18, 32, 12}, WINDUP = {0, 12, 20, 0, 8, 24, 16, 0, 0, 0, 0};
    static final float WHOLE = 150, SLACK = 24, BACK = 60, BREAK = 14;
    static final double CHAIN = 12;

    static final EntityDataAccessor<Boolean> LEFT = SynchedEntityData.defineId(YanHand.class, EntityDataSerializers.BOOLEAN);
    static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(YanHand.class, EntityDataSerializers.INT);

    /** Ticks into the move; till it may start another; how long it's been limp; what it's taken this windup. */
    int t, rest, slack;
    float taken;
    @Nullable LivingEntity mark;
    Vec3 aim = new Vec3(0, 0, 1), spot = Vec3.ZERO;
    private final Set<Integer> struck = new HashSet<>();

    public YanHand(EntityType<? extends YanHand> type, Level level) {
        super(type, level);
        noCulling = true;
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LEFT, false);
        b.define(OWNER, -1);
    }

    public YanHand of(@Nullable Entity owner, boolean left) {
        entityData.set(LEFT, left);
        entityData.set(OWNER, owner == null ? -1 : owner.getId());
        return this;
    }

    public boolean left() {
        return entityData.get(LEFT);
    }

    @Nullable
    public Entity owner() {
        int id = entityData.get(OWNER);
        return id < 0 ? null : level().getEntity(id);
    }

    @Override
    public String figure() {
        return left() ? "yan_hand_l" : "yan_hand_r";
    }

    @Override
    public String clip(int state) {
        return state < CLIPS.length ? CLIPS[state] : null;
    }

    boolean limp() {
        return state() == LIMP || state() == FALL;
    }

    boolean busy() {
        return state() != IDLE && state() != SHIELD;
    }

    // =================================================================== its moves

    void begin(int move, @Nullable LivingEntity at) {
        setState(move);
        t = 0;
        taken = 0;
        mark = at;
        struck.clear();
        if (at != null) aim = flat(at.position().subtract(position()));
    }

    static Vec3 flat(Vec3 v) {
        Vec3 f = v.multiply(1, 0, 1);
        return f.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    /** Toward {@code to}, {@code k} of the way, no faster than {@code most} a tick. */
    void glide(Vec3 to, double k, double most) {
        Vec3 d = to.subtract(position()).scale(k);
        if (d.length() > most) d = d.normalize().scale(most);
        setPos(position().add(d));
    }

    void face(Vec3 dir, float most) {
        float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.approachDegrees(getYRot(), yaw, most));
        yBodyRot = yHeadRot = getYRot();
    }

    private void sound(net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
        level().playSound(null, getX(), getY() + 1, getZ(), s, net.minecraft.sounds.SoundSource.HOSTILE, vol, pitch);
    }

    /** A tick of it, as {@code y}'s hand ({@code home}: where it waits). */
    void drive(YanDistorted y, Vec3 home) {
        ServerLevel sl = (ServerLevel) level();
        double floor = y.floor();
        t++;
        if (rest > 0) rest--;
        switch (state()) {
            case IDLE, SHIELD, HURT -> {
                glide(home, 0.18, 0.7);
                LivingEntity e = y.nearest(position());
                face(state() == SHIELD ? y.front() : e == null ? y.front() : flat(e.position().subtract(position())), 9);
            }
            case FALL, LIMP -> {
                glide(new Vec3(getX(), floor, getZ()), 0.35, 0.8);
                slack++;
                if (state() == LIMP && t % 14 == 0) sl.sendParticles(ParticleTypes.SQUID_INK, getX(), floor + 0.3, getZ(), 3, 0.9, 0.1, 0.9, 0.01);
            }
            case RISE -> glide(home, 0.1, 0.4);
            default -> strike(y, sl, floor);
        }
        if (state() == IDLE || state() == SHIELD || state() == RISE) for (net.minecraft.server.level.ServerPlayer p : sl.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class, getBoundingBox().inflate(1), q -> !q.isSpectator())) {
            // (nobody stands inside one)
            Vec3 d = p.position().subtract(position()).multiply(1, 0, 1);
            if (d.length() > 1.9) continue;
            p.push(flat(d).x * 0.16, 0, flat(d).z * 0.16);
            p.hurtMarked = true;
        }
        int len = LENGTH[state()];
        if (len == 0 || t < len) return;
        if (state() == FALL) {
            setState(LIMP);
            t = 0;
        } else {
            setState(IDLE);
            t = 0;
            rest = Math.max(rest, y.pause());
        }
    }

    private void strike(YanDistorted y, ServerLevel sl, double floor) {
        if (mark == null || !mark.isAlive() || mark.level() != level()) mark = y.nearest(position());
        Vec3 to = mark == null ? position().add(aim.scale(6)) : mark.position();
        switch (state()) {
            case FIST -> {
                if (t <= 11) {
                    aim = flat(to.subtract(position()));
                    face(aim, 24);
                    glide(new Vec3(to.x, floor + 0.2, to.z).subtract(aim.scale(6.5)), 0.22, 0.9);
                }
                if (t == 12) sound(ModSounds.INDEX_FIST.get(), 1.4f, 1f);
                if (t >= 13 && t <= 17) {
                    setPos(position().add(aim.scale(t < 17 ? 1.7 : 0.7)));
                    for (LivingEntity e : Blades.round(sl, position().add(aim.scale(1.6)), 2.0, 3.4, y::foe)) if (struck.add(e.getId())) y.land(this, e, 1.2f, 0, aim.scale(1.3).add(0, 0.35, 0));
                }
                if (t == 15) boom(sl, position().add(aim.scale(3)), floor, 0.3, false);
            }
            case COMPRESS -> {
                if (t <= 15) {
                    face(flat(to.subtract(y.position())), 14);
                    Vec3 f = Vec3.directionFromRotation(0, getYRot());
                    glide(new Vec3(to.x, floor, to.z).subtract(f.scale(0.6)), 0.4, 1.3);
                }
                if (t == 8) sound(ModSounds.INDEX_HANDS.get(), 1.2f, 1.1f);
                if (t == 21) {
                    Vec3 at = new Vec3(getX(), floor, getZ()).add(Vec3.directionFromRotation(0, getYRot()).scale(0.6));
                    boom(sl, at, floor, 0.55, true);
                    for (LivingEntity e : Blades.round(sl, at, 2.8, 3.5, y::foe)) {
                        if (!y.land(this, e, 1.3f, 0, new Vec3(0, -0.2, 0))) continue;
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 6), this);
                        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 1), this);
                    }
                }
            }
            case FLURRY -> {
                if (t < 30 && t != 9 && t != 19) {
                    aim = flat(to.subtract(position()));
                    face(aim, 12);
                    if (to.subtract(position()).horizontalDistance() > 3.6) glide(new Vec3(to.x, floor + 0.2, to.z).subtract(aim.scale(3.4)), 0.3, 0.75);
                }
                if (t == 7 || t == 17 || t == 29) sound(ModSounds.INDEX_FIST.get(), 1.2f, t == 29 ? 0.9f : 1.15f);
                if (t == 9 || t == 19 || t == 31) {
                    boolean last = t == 31;
                    Vec3 at = position().add(aim.scale(last ? 2.4 : 2.7));
                    for (LivingEntity e : Blades.round(sl, at, last ? 2.6 : 2.2, 3.4, y::foe)) y.land(this, e, 0.7f, 0, last ? aim.scale(0.5).add(0, 0.42, 0) : aim.scale(0.25));
                    if (last) boom(sl, at, floor, 0.4, true);
                }
            }
            case BRAND -> {
                aim = flat(to.subtract(position()));
                face(aim, 14);
                double far = to.subtract(position()).horizontalDistance();
                if (t < 8 && (far > 9 || far < 5)) glide(new Vec3(to.x, floor + 0.8, to.z).subtract(aim.scale(7)), 0.2, 0.6);
                if (t >= 8 && t < 24 && t % 4 == 0) sound(ModSounds.INDEX_WRITE.get(), 1.3f, 0.8f);
                if (t == 9) Blades.brand(sl, new Vec3(to.x, floor, to.z), y::foe, e -> y.land(this, e, 0.6f, 2, new Vec3(0, 0.3, 0)));
            }
            case LOCK -> {
                if (t <= 12) {
                    aim = flat(to.subtract(position()));
                    face(aim, 20);
                    glide(new Vec3(getX(), floor + 0.4, getZ()), 0.3, 0.5);
                }
                if (t == 13) {
                    Blades.fx(sl, Blades.FX_CHAIN, position().add(0, 1.6, 0), position().add(aim.scale(CHAIN)).add(0, 1.1, 0), 0.5);
                    sound(ModSounds.INDEX_GLORIA_SWING.get(), 1.4f, 0.8f);
                }
                if (t == 18) {
                    sound(ModSounds.INDEX_CHAIN.get(), 1.4f, 0.8f);
                    for (LivingEntity e : Blades.round(sl, position().add(aim.scale(CHAIN / 2)), CHAIN / 2 + 1, 4, y::foe)) {
                        Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
                        double along = d.dot(aim);
                        if (along < 0 || along > CHAIN || d.subtract(aim.scale(along)).length() > 0.7 + e.getBbWidth() / 2 || !y.land(this, e, 0.4f, 0, aim.scale(-0.35))) continue;
                        e.addEffect(new MobEffectInstance(IndexEffects.LOCKED, 100), this);
                        level().playSound(null, e.blockPosition(), ModSounds.INDEX_LOCK.get(), net.minecraft.sounds.SoundSource.HOSTILE, 1.4f, 1f);
                    }
                }
            }
            default -> {}
        }
    }

    /** The floor feels it. */
    private void boom(ServerLevel sl, Vec3 at, double floor, double trauma, boolean ring) {
        sound(ModSounds.INDEX_PALM.get(), ring ? 1.6f : 1.1f, ring ? 0.95f : 1.15f);
        Blades.shake(sl, at, 16, trauma);
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(BlockPos.containing(at.x, floor - 0.5, at.z))), at.x, floor + 0.1, at.z, ring ? 60 : 24, 1.1, 0.15, 1.1, 0.25);
        if (ring) Blades.fx(sl, Proxy.FX_SLAM, new Vec3(at.x, floor + 0.05, at.z), at, 2.8);
    }

    // =================================================================== being hit

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (!(owner() instanceof YanDistorted y) || !y.fighting() || !(src.getEntity() instanceof LivingEntity by) || by instanceof IndexMob) return false;
        return y.handHit(this, by, src, amount);
    }

    /** What {@link YanDistorted#handHit} lets through. */
    boolean take(DamageSource src, float amount) {
        float had = getHealth();
        invulnerableTime = 0;
        if (!super.hurt(src, amount)) return false;
        float lost = had - getHealth();
        if (state() > 0 && state() < WINDUP.length && t < WINDUP[state()] && (taken += lost) >= BREAK && owner() instanceof YanDistorted y && !y.vigil()) {
            setState(HURT);
            t = 0;
            rest = 30;
            sound(ModSounds.INDEX_PARRY.get(), 1.2f, 0.85f);
            ((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.6, getZ(), 20, 0.7, 0.6, 0.7, 0.4);
        }
        if (getHealth() <= SLACK && !limp()) {
            begin(FALL, null);
            slack = 0;
            sound(ModSounds.INDEX_HAND_FALL.get(), 1.8f, 1f);
        }
        return true;
    }

    /** Back up, with {@code hp}. */
    void rouse(float hp) {
        setHealth(hp);
        begin(RISE, null);
        slack = 0;
        rest = 34;
        sound(ModSounds.INDEX_HANDS.get(), 1.4f, 1f);
    }

    /** (It's never less than limp, whatever hits it.) */
    @Override
    public void setHealth(float h) {
        super.setHealth(owner() instanceof YanDistorted && !isRemoved() ? Math.max(1, h) : h);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && !isNoAi() && !(owner() instanceof YanDistorted) && tickCount > 40) discard();
    }

    @Override
    public void travel(Vec3 v) {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {}

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    protected void playHurtSound(DamageSource src) {
        playSound(ModSounds.INDEX_HAND_HURT.get(), 1f, 0.95f + random.nextFloat() * 0.1f);
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    /** (It's turned as he turns it, no lag.) */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new Turned(this);
    }

    static final class Turned extends BodyRotationControl {
        private final net.minecraft.world.entity.Mob m;

        Turned(net.minecraft.world.entity.Mob m) {
            super(m);
            this.m = m;
        }

        @Override
        public void clientTick() {
            m.yBodyRot = m.yHeadRot = m.getYRot();
        }
    }
}
