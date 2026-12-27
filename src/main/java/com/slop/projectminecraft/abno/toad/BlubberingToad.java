package com.slop.projectminecraft.abno.toad;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Blubbering Toad (T-01-23-04, ZAYIN): a huge crying rock toad in a cave of blue resin. {@link #ANIMS} are the names in
 * assets/projectminecraft/animations/blubbering_toad.json (keyed in tools/blockbench/blubbering_toad.bbmodel). Its model:
 * tools/gen_toad_model.py. Its fight: {@link ToadFight}. Its two eyes are hitboxes of their own ({@link ToadEye}) that follow them
 * through every animation; each can be broken (then the renderer hides it and pours resin from its socket).
 */
public class BlubberingToad extends PathfinderMob {
    public static final String[] ANIMS = {"sleep", "idle", "wake", "crying_slap", "gloomy_slap", "tongue_grab", "melty_eyeball", "gushing_gloom",
            "eyeball_weight", "weight_fail", "croohoo", "eye_break_l", "eye_break_r", "wail", "stagger", "hop", "death"};
    public static final int SLEEP = 0, IDLE = 1, WAKE = 2, CRYING_SLAP = 3, GLOOMY_SLAP = 4, TONGUE_GRAB = 5, MELTY_EYEBALL = 6, GUSHING_GLOOM = 7,
            EYEBALL_WEIGHT = 8, WEIGHT_FAIL = 9, CROOHOO = 10, EYE_BREAK_L = 11, EYE_BREAK_R = 12, WAIL = 13, STAGGER = 14, HOP = 15, DEATH = 16;
    static final boolean[] LOOPS = {true, true, false, false, false, false, false, false, false, false, false, false, false, true, true, false, false};
    public static final String ABNO = "blubbering_toad";
    public static final int EYE_L = 1, EYE_R = 2;
    /** The renderer's scale (model px to blocks): BlubberingToadRenderer.SCALE / 16. */
    public static final double PX = 2.35 / 16;
    /**
     * Its death, in ticks of deathTime: its death animation plays out (2.6 s: it sags, the eyes slump out onto the floor), then at
     * {@link #FX_AT} Limbus's burst (client ToadDeathFx, after 8503_CryToad_Dead_Timeline): a splash of glowing blue resin; black ink
     * swallowing it from {@link #INK_AT}, a blue light swelling in it; under the ink ({@link #HIDE_AT}) it's gone and its egg is left
     * ({@link #EGG_AT}); the ink clears, the light glows out, ripples spread round the egg. It's removed at {@link #GONE_AT} (it draws its
     * egg under the block's until then, so the egg never blinks out).
     */
    public static final int FX_AT = 52, INK_AT = 62, HIDE_AT = 64, EGG_AT = 64, GONE_AT = 92;
    private static final EntityDataAccessor<Byte> DATA_ANIM = SynchedEntityData.defineId(BlubberingToad.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_BROKEN = SynchedEntityData.defineId(BlubberingToad.class, EntityDataSerializers.BYTE);
    /** How far (blocks, from its middle) its tongue reaches this lash: the renderer stretches it to there. */
    private static final EntityDataAccessor<Float> DATA_REACH = SynchedEntityData.defineId(BlubberingToad.class, EntityDataSerializers.FLOAT);
    public int animStart;
    private BlockPos home;
    public final ToadFight fight = new ToadFight(this);
    final ToadEye eyeL = new ToadEye(this, EYE_L), eyeR = new ToadEye(this, EYE_R);
    private final ToadEye[] parts = {eyeL, eyeR};

    public BlubberingToad(EntityType<? extends BlubberingToad> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        // its eyes' ids follow its own (as the Ender Dragon's parts)
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts == null) return;
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public net.neoforged.neoforge.entity.PartEntity<?>[] getParts() {
        return parts;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.ARMOR, 4).add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_ANIM, (byte) IDLE);
        b.define(DATA_BROKEN, (byte) 0);
        b.define(DATA_REACH, 0f);
    }

    public int anim() {
        return entityData.get(DATA_ANIM);
    }

    public void setAnim(int a) {
        entityData.set(DATA_ANIM, (byte) a);
        animStart = tickCount;
    }

    /** Which eyes are broken ({@link #EYE_L} | {@link #EYE_R}). */
    public int broken() {
        return entityData.get(DATA_BROKEN);
    }

    public boolean eyeBroken(int side) {
        return (broken() & side) != 0;
    }

    public void setBroken(int mask) {
        entityData.set(DATA_BROKEN, (byte) mask);
    }

    public float reach() {
        return entityData.get(DATA_REACH);
    }

    void setReach(float blocks) {
        entityData.set(DATA_REACH, blocks);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ANIM.equals(key)) animStart = tickCount;
    }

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

    /** Ticks into its current animation. */
    public int animTicks() {
        return tickCount - animStart;
    }

    /** A point of it (ToadPaths: EYE_L, EYE_R, TIP, MOUTH) where its current animation has it now, in the world. */
    public Vec3 point(int which) {
        int a = Mth.clamp(anim(), 0, ANIMS.length - 1);
        return model(ToadPaths.at(a, animTicks(), which, LOOPS[a]));
    }

    /** Model px (nose toward -z) to the world, as the renderer turns and scales it. */
    public Vec3 model(Vec3 px) {
        float y = yBodyRot * Mth.DEG_TO_RAD;
        double c = Mth.cos(y), s = Mth.sin(y);
        // the renderer turns it by 180 - yaw about y: model -z is its forward (-sin, cos)
        double x = px.x * PX, z = px.z * PX;
        return new Vec3(getX() - x * c + z * s, getY() + px.y * PX, getZ() - x * s - z * c);
    }

    /** A toad asleep and crying in the middle of its cave (centre: the first free block over the floor's middle). */
    public static BlubberingToad sleeping(ServerLevel level, BlockPos cave) {
        BlubberingToad t = com.slop.projectminecraft.registry.ModEntities.BLUBBERING_TOAD.get().create(level);
        if (t == null) return null;
        float yaw = level.random.nextFloat() * 360;
        t.moveTo(cave.getX() + 0.5, cave.getY(), cave.getZ() + 0.5, yaw, 0);
        t.setYBodyRot(yaw);
        t.setYHeadRot(yaw);
        t.setHome(cave);
        var hp = t.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(com.slop.projectminecraft.Config.TOAD_HEALTH.get());
        t.setHealth(t.getMaxHealth());
        level.addFreshEntity(t);
        t.setAnim(SLEEP);
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[toad] asleep in its cave at {}", cave.toShortString());
        return t;
    }

    public BlockPos home() {
        if (home == null) home = blockPosition();
        return home;
    }

    public void setHome(BlockPos p) {
        home = p.immutable();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // its eyes' hitboxes follow its eyes
        for (ToadEye e : parts) {
            Vec3 p = point(e.side == EYE_L ? ToadPaths.EYE_L : ToadPaths.EYE_R);
            e.xo = e.getX();
            e.yo = e.getY();
            e.zo = e.getZ();
            e.xOld = e.xo;
            e.yOld = e.yo;
            e.zOld = e.zo;
            e.setPos(p.x, p.y - 1.0, p.z);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && isAlive() && level() instanceof ServerLevel sl) fight.tick(sl);
    }

    @Override
    protected void customServerAiStep() {
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (level().isClientSide || src.getEntity() == null || src.getEntity() == this || !isAlive()) return false;
        if (invulnerableTime > 10) return false;
        float body = fight.onHurt((ServerLevel) level(), amount, src.getEntity(), 0);
        if (body <= 0) {
            invulnerableTime = 10;
            return false;
        }
        return super.hurt(src, body);
    }

    /** A blow on one of its eyes ({@link ToadEye}). */
    boolean hurtEye(int side, DamageSource src, float amount) {
        if (level().isClientSide || !isAlive() || amount <= 0 || src.getEntity() == null || src.getEntity() == this || eyeBroken(side)) return false;
        if (invulnerableTime > 10) return false;
        float body = fight.onHurt((ServerLevel) level(), amount, src.getEntity(), side);
        invulnerableTime = 20;
        hurtTime = hurtDuration = 10;
        level().broadcastEntityEvent(this, (byte) 2);
        if (body > 0) super.hurt(src, body);
        return true;
    }

    @Override
    public void die(DamageSource src) {
        if (level() instanceof ServerLevel sl) {
            fight.onDeath(sl);
            setAnim(DEATH);
        }
        super.die(src);
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (level() instanceof ServerLevel sl && !isRemoved()) {
            fight.deathTick(sl, deathTime);
            if (deathTime == EGG_AT) fight.toEgg(sl);
            if (deathTime >= GONE_AT) remove(RemovalReason.KILLED);
        }
    }

    /** Where its egg is left (both sides work it out alike: the renderer drifts it there as it shrinks): its block, or over what's there. */
    public BlockPos eggPos() {
        BlockPos at = BlockPos.containing(position());
        for (int i = 0; i < 3; i++) {
            var st = level().getBlockState(at);
            if (st.canBeReplaced() || st.is(com.slop.projectminecraft.toad.ToadBlocks.EGG.get()) || st.is(com.slop.projectminecraft.toad.ToadBlocks.PUDDLE.get())) break;
            at = at.above();
        }
        return at;
    }

    /** Which way its egg faces: the way it faced, squared to the block. */
    public float eggYaw() {
        return net.minecraft.core.Direction.fromYRot(yBodyRot).toYRot();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) fight.clearBars();
        super.remove(reason);
    }

    @Override
    public void onRemovedFromLevel() {
        if (!level().isClientSide) fight.clearBars();
        super.onRemovedFromLevel();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Home", NbtUtils.writeBlockPos(home()));
        tag.putByte("Broken", (byte) broken());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, "Home").ifPresent(this::setHome);
        setBroken(0);     // a reloaded toad has slept: its eyes are whole again
        setAnim(SLEEP);   // a reloaded toad wakes again when someone comes
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return null;   // its fight plays its last sob
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource src) {
        return com.slop.projectminecraft.registry.ModSounds.TOAD_HURT.get();
    }

    /** It never stops crying. */
    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return com.slop.projectminecraft.registry.ModSounds.TOAD_SOB.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 140;
    }

    @Override
    protected float getSoundVolume() {
        return 2.5f;
    }
}
