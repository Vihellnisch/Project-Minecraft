package com.slop.projectminecraft.abno.siltcurrent;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The thrown anchor, on its teal chain back to whoever threw it: it flies out; the first creature it meets is hooked and dragged
 * to the thrower (anything too heavy to drag, the thrower is pulled to instead); a block it meets, it bites into and pulls the
 * thrower to. Out of reach or done, it reels back in.
 */
public class AnchorHook extends Projectile {
    static final int FLY = 0, DRAG = 1, PULL = 2, BACK = 3;
    static final double REACH = 26, SPEED = 2.0;
    public static final int MAX_AGE = 200;
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(AnchorHook.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_HOOKED = SynchedEntityData.defineId(AnchorHook.class, EntityDataSerializers.INT);
    boolean charged;
    int stateTicks;

    public AnchorHook(EntityType<? extends AnchorHook> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public AnchorHook(Level level, Player owner, boolean charged) {
        this(com.slop.projectminecraft.registry.ModEntities.ANCHOR_HOOK.get(), level);
        setOwner(owner);
        this.charged = charged;
        Vec3 eye = owner.getEyePosition();
        setPos(eye.x, eye.y - 0.25, eye.z);
        setDeltaMovement(owner.getLookAngle().scale(SPEED));
        setYRot(owner.getYRot());
        setXRot(owner.getXRot());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(DATA_STATE, (byte) FLY);
        b.define(DATA_HOOKED, -1);
    }

    public int state() {
        return entityData.get(DATA_STATE);
    }

    void state(int s) {
        entityData.set(DATA_STATE, (byte) s);
        stateTicks = 0;
    }

    public Entity hooked() {
        int id = entityData.get(DATA_HOOKED);
        return id < 0 ? null : level().getEntity(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        Entity owner = getOwner();
        if (!(owner instanceof Player p) || !p.isAlive() || p.level() != level() || tickCount > MAX_AGE) {
            discard();
            return;
        }
        stateTicks++;
        ServerLevel level = (ServerLevel) level();
        switch (state()) {
            case FLY -> {
                Vec3 v = getDeltaMovement().add(0, -0.03, 0);
                setDeltaMovement(v);
                HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
                if (hit.getType() == HitResult.Type.ENTITY && ((EntityHitResult) hit).getEntity() instanceof LivingEntity e) {
                    hookOn(level, p, e);
                    return;
                }
                // Sable ships report block hits in their far-off storage space: bring them back onto the ship, else ignore
                Vec3 at = hit.getLocation();
                if (hit.getType() == HitResult.Type.BLOCK && at.distanceTo(position()) > v.length() + 3) {
                    Vec3 real = com.slop.projectminecraft.arsenal.WeaponMath.subLevelToWorld(level, at);
                    at = real != null && real.distanceTo(position()) <= v.length() + 3 ? real : null;
                }
                if (hit.getType() == HitResult.Type.BLOCK && at != null) {
                    setPos(at.x, at.y, at.z);
                    setDeltaMovement(Vec3.ZERO);
                    state(PULL);
                    level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.BLIND_HOOK.get(), SoundSource.PLAYERS, 1.2f, 1f);
                    level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(((BlockHitResult) hit).getBlockPos())),
                            at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.1);
                    return;
                }
                setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
                if (distanceTo(p) > REACH) state(BACK);
            }
            case DRAG -> {
                Entity e = hooked();
                if (!(e instanceof LivingEntity le) || !le.isAlive() || stateTicks > 40) {
                    state(BACK);
                    return;
                }
                setPos(e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ());
                Vec3 to = p.position().subtract(e.position());
                if (to.length() < 2.5) {
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.3));
                    e.hurtMarked = true;
                    discard();
                    return;
                }
                Vec3 pull = to.normalize().scale(1.0);
                e.setDeltaMovement(pull.x, Math.max(pull.y, 0.12), pull.z);
                e.hurtMarked = true;
                e.fallDistance = 0;
            }
            case PULL -> {
                Entity e = hooked();
                if (e == null && entityData.get(DATA_HOOKED) >= 0) {
                    state(BACK);                                                      // what it hooked is gone
                    return;
                }
                if (e != null) {
                    if (!e.isAlive()) {
                        state(BACK);
                        return;
                    }
                    setPos(e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ());
                }
                Vec3 to = position().subtract(p.position().add(0, 0.9, 0));
                if (to.length() < 2.2 || stateTicks > 40) {
                    p.setDeltaMovement(p.getDeltaMovement().scale(0.4));
                    p.hurtMarked = true;
                    discard();
                    return;
                }
                Vec3 pull = to.normalize().scale(1.15);
                p.setDeltaMovement(pull.x, pull.y + 0.06, pull.z);
                p.hurtMarked = true;
                p.fallDistance = 0;
            }
            default -> {
                Vec3 to = p.getEyePosition().subtract(position());
                if (to.length() < 1.6) {
                    discard();
                    return;
                }
                Vec3 v = to.normalize().scale(Math.min(SPEED, to.length()));
                setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
            }
        }
    }

    /** It hooks {@code e}: a blow, and the drag (or, too heavy to drag, the thrower is pulled to it). */
    void hookOn(ServerLevel level, Player p, LivingEntity e) {
        e.invulnerableTime = 0;
        // thrown, not swung (so the lit anchor's own bonus isn't counted twice); nothing it can't hurt is dragged
        boolean hurt = e.hurt(level.damageSources().thrown(this, p), charged ? 8 * Anchor.GLOW_DAMAGE : 6);
        if (!hurt && !(e instanceof Siltcurrent)) {
            state(BACK);
            return;
        }
        entityData.set(DATA_HOOKED, e.getId());
        if (hurt) SiltEffects.sink(e, charged ? 2 : 1, p);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), com.slop.projectminecraft.registry.ModSounds.BLIND_HOOK.get(), SoundSource.PLAYERS, 1.2f, 0.9f);
        boolean heavy = e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.9 || e.getBbWidth() * e.getBbHeight() > 6 || e instanceof Siltcurrent;
        state(heavy ? PULL : DRAG);
        setDeltaMovement(Vec3.ZERO);
    }

    /** Gone (reeled in, or lost): the anchor is in the thrower's hand again. */
    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && getOwner() instanceof Player p) Anchor.reeledIn(p);
        super.remove(reason);
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && e != getOwner() && !(e instanceof AnchorHook) && !e.isSpectator() && !(e instanceof Player pl && pl.isCreative());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 96 * 96;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
