package com.slop.projectminecraft.abno.toad;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Cavernous Wailing's two bursts, as Limbus plays them (SkillViewEGO_2060611 and _2100611 on limbus-archive.com), each a short-lived
 * thing riding on whom it's about (the client draws it: ToadGearClient.FxRenderer):
 * <ul>
 * <li>{@link #BLOB} (Hong Lu's): a glossy bubble of resin swallows what you hit, the toad's yellow-slit eye opening in it, and
 * waits there; your next blow on it bursts it ({@link #hitAgain}): a Tremor Burst and Gloominess on it. Left alone {@link #BLOB_WAIT}
 * ticks, it bursts by itself.</li>
 * <li>{@link #BUBBLE} (Sinclair's): the same bubble swallows you, then sinks into a ring at your feet; at {@link #BURST_AT} it
 * blasts outward in a starburst of dark spines: everything hostile near you struck, Sinking and Tremor on it; you and your allies
 * near get a Blubberbubble.</li>
 * </ul>
 */
public class WailingFx extends Entity {
    public static final byte BLOB = 0, BUBBLE = 1;
    public static final int BURST_AT = 20, LIFE = 36, BLOB_WAIT = 100, AFTER = 16;
    public static final float SLAM_R = 5.0f, SLAM_DAMAGE = 8.0f, ALLY_R = 6.0f;
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(WailingFx.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_ON = SynchedEntityData.defineId(WailingFx.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(WailingFx.class, EntityDataSerializers.FLOAT);
    /** The tick it burst at (-1: not yet). */
    private static final EntityDataAccessor<Integer> DATA_BURST = SynchedEntityData.defineId(WailingFx.class, EntityDataSerializers.INT);
    private UUID owner;

    public WailingFx(EntityType<? extends WailingFx> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Starts a burst of {@code kind} on {@code on}, by {@code owner}. */
    public static void start(ServerLevel level, byte kind, LivingEntity on, Player owner) {
        WailingFx fx = com.slop.projectminecraft.registry.ModEntities.WAILING_FX.get().create(level);
        if (fx == null) return;
        fx.entityData.set(DATA_KIND, kind);
        fx.entityData.set(DATA_ON, on.getId());
        fx.entityData.set(DATA_SIZE, Math.max(on.getBbWidth(), on.getBbHeight() * 0.6f));
        fx.owner = owner.getUUID();
        fx.moveTo(on.getX(), on.getY(), on.getZ());
        level.addFreshEntity(fx);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(DATA_KIND, BLOB);
        b.define(DATA_ON, -1);
        b.define(DATA_SIZE, 1f);
        b.define(DATA_BURST, -1);
    }

    /** The tick it burst at, or -1. */
    public int burstAt() {
        return entityData.get(DATA_BURST);
    }

    /** Hong Lu's bubble waiting on {@code target} for its second blow, if there is one. */
    public static WailingFx bubbleOn(LivingEntity target) {
        for (WailingFx fx : target.level().getEntitiesOfClass(WailingFx.class, target.getBoundingBox().inflate(2)))
            if (fx.kind() == BLOB && fx.burstAt() < 0 && fx.entityData.get(DATA_ON) == target.getId() && fx.isAlive()) return fx;
        return null;
    }

    /** Hong Lu's second blow, on the bubble: it bursts. */
    public void hitAgain(Player p) {
        if (burstAt() >= 0 || !(level() instanceof ServerLevel level) || !(on() instanceof LivingEntity le)) return;
        entityData.set(DATA_BURST, tickCount);
        burstBlob(level, le, p);
    }

    public byte kind() {
        return entityData.get(DATA_KIND);
    }

    /** How big what it rides on is (blocks): Hong Lu.s bubble is sized to it. */
    public float size() {
        return entityData.get(DATA_SIZE);
    }

    public Entity on() {
        return level().getEntity(entityData.get(DATA_ON));
    }

    @Override
    public void tick() {
        super.tick();
        Entity on = on();
        if (on != null && on.isAlive()) setPos(on.getX(), on.getY(), on.getZ());
        if (level().isClientSide) return;
        ServerLevel level = (ServerLevel) level();
        Player p = owner == null ? null : level.getPlayerByUUID(owner);
        if (kind() == BLOB) {
            int b = burstAt();
            if (b < 0) {
                // it waits on what it swallowed, sobbing, for your second blow; left alone, it bursts by itself
                if (tickCount % 10 == 0)
                    level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.CW_BUBBLE_SOB.get(), SoundSource.PLAYERS, 0.8f, 0.92f + (tickCount % 30) * 0.005f);
                if (!(on instanceof LivingEntity le) || !le.isAlive() || p == null) {
                    discard();
                    return;
                }
                if (tickCount >= BLOB_WAIT) hitAgain(p);
            } else if (tickCount >= b + AFTER) discard();
            return;
        }
        if (tickCount % 5 == 0 && tickCount < BURST_AT - 6)
            level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.CW_BUBBLE_SOB.get(), SoundSource.PLAYERS, 0.8f, 0.9f + tickCount * 0.012f);   // its sob
        if (tickCount == BURST_AT && p != null) {
            entityData.set(DATA_BURST, tickCount);
            burstBubble(level, p);
        }
        if (tickCount >= LIFE || p == null) discard();
    }

    /** Hong Lu's: the bubble bursts on what it swallowed: a Tremor Burst, and Gloominess. */
    void burstBlob(ServerLevel level, LivingEntity on, Player p) {
        ToadFx.drops(level, getX(), getY() + on.getBbHeight() * 0.5, getZ(), 50, size() * 0.5, size() * 0.4, size() * 0.5, 0.3);
        ToadFx.bubbles(level, getX(), getY() + on.getBbHeight() * 0.6, getZ(), 12, size() * 0.5, size() * 0.4, size() * 0.5);
        level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.CW_BLOB_BURST.get(), SoundSource.PLAYERS, 1.6f, 1f);
        if (ToadEffects.tremor(on) <= 0) ToadEffects.addTremor(on, 1);
        ToadEffects.tremorBurst(on, p);
        on.addEffect(new MobEffectInstance(ToadEffects.GLOOMINESS, 160, 0, false, false, true), p);
        on.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0, false, false, true), p);
    }

    /** Sinclair's: the bubble bursts outward round its wielder. */
    void burstBubble(ServerLevel level, Player p) {
        ToadFx.drops(level, p.getX(), p.getY() + 1, p.getZ(), 70, SLAM_R * 0.35, 0.5, SLAM_R * 0.35, 0.3);
        ToadFx.ring(level, com.slop.projectminecraft.registry.ModParticles.CROAK_RING.get(), p.getX(), p.getY() + 0.05, p.getZ(), SLAM_R, 14, 1);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), com.slop.projectminecraft.registry.ModSounds.CW_GROUND_BURST.get(), SoundSource.PLAYERS, 1.8f, 1f);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(p.blockPosition()).inflate(SLAM_R), e -> e != p && e.isAlive()
                && e.distanceToSqr(p) < SLAM_R * SLAM_R && !CavernousGear.ally(p, e))) {
            e.hurt(level.damageSources().playerAttack(p), SLAM_DAMAGE);
            com.slop.projectminecraft.abno.siltcurrent.SiltEffects.sink(e, 2, p);
            ToadEffects.addTremor(e, 2);
            e.knockback(0.6, p.getX() - e.getX(), p.getZ() - e.getZ());
        }
        for (Player a : level.getEntitiesOfClass(Player.class, new AABB(p.blockPosition()).inflate(ALLY_R), a -> a.isAlive() && a.distanceToSqr(p) < ALLY_R * ALLY_R)) {
            a.addEffect(new MobEffectInstance(ToadEffects.BLUBBERBUBBLE, CavernousGear.BUBBLE_TICKS, 1, false, false, true), p);
            if (a instanceof ServerPlayer sp && a != p)
                sp.displayClientMessage(net.minecraft.network.chat.Component.literal(p.getName().getString() + "'s Blubberbubble holds you")
                        .withStyle(net.minecraft.ChatFormatting.BLUE), true);
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
