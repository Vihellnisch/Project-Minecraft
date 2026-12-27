package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.identity.PinkyKit;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A Heishou Adept at the word of whoever wears the Lord of Hongyuan (identity/PinkyKit): the hare, the horse, the rooster or the
 * snake, by turns. Each answers with a third skill of their own, made of blows at set ticks (the clips' HIT keys,
 * tools/gen_adept_anim.py):
 * <ul>
 * <li>Mao: out of the smoke on their far side, the long blade and the cased Butcherblade by turns, both whirled, both down.</li>
 * <li>Wu, the Vanguard Charge: a horse from the waist, clean through them at a gallop, reared over them and down, and back through.</li>
 * <li>You, the Bloodflame Massacre: out of the sky, the burning blade drawn, a second one of blood, four cuts through them on the
 * wing, a last one down.</li>
 * <li>Si, the Headserpent's Flurry: up out of the ground a few steps off, the spear's head flying out on its chain.</li>
 * </ul>
 * Then their part in the Carve, and a while on their own at your side.
 */
public class Adept extends PathfinderMob {
    public static final int MAO = 0, WU = 1, YOU = 2, SI = 3, KINDS = 4;
    public static final String[] NAMES = {"mao", "wu", "you", "si"};
    /** What they're doing (client pinky/AdeptAnim plays the clip of the same place in CLIPS); S3_ON: the third skill without the entrance; SCENE: the Carve's cutscene, by its script. */
    public static final int IDLE = 0, S3 = 1, CROSS = 2, POUNCE = 3, STRIKE = 4, PART = 5, LEAVE = 6, S3_ON = 7, SCENE = 8;
    public static final String[] CLIPS = {"idle", "s3", "cross", "pounce", "strike", "part", "leave", "s3", "scene"};
    /** The tick each kind's third skill picks up at without its entrance. */
    public static final int[] SKIP = {0, 0, 7, 6};
    static final int[] S3_LEN = {38, 42, 46, 46}, STRIKE_LEN = {28, 30, 28, 28};
    /** The third skill's blows: at which tick, and how hard (of an Adept's strength). */
    static final int[][] S3_HITS = {{5, 10, 14, 18, 25}, {6, 20, 30}, {10, 18, 22, 26, 30, 35}, {10, 14, 18, 23, 27, 33}};
    static final float[][] S3_MULT = {{0.35f, 0.4f, 0.35f, 0.45f, 0.7f}, {0.7f, 0.95f, 0.8f}, {0.35f, 0.3f, 0.3f, 0.3f, 0.4f, 0.7f}, {0.3f, 0.35f, 0.35f, 0.35f, 0.35f, 0.6f}};
    static final int[][] STRIKE_HITS = {{6, 12, 19}, {6, 13, 20}, {6, 12, 18}, {6, 12, 18}};
    static final float[] STRIKE_MULT = {0.5f, 0.45f, 0.7f};
    /** How many of the third skill's blows have to land for the two of you to go in together. */
    static final int[] NEED = {3, 2, 4, 4};
    static final int PART_T = 12, LEAVE_T = 14, SPOILED = 2;
    /** (WildHuntKit.ALLY: no Identity's blows land on them.) */
    static final String ALLY = "projectminecraft_erlking_ally";
    static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(Adept.class, EntityDataSerializers.BYTE);
    /** The state, and above it a count of changes (the same move twice is two moves). */
    static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Adept.class, EntityDataSerializers.INT);
    static final ParticleOptions[] DUST = {new DustParticleOptions(new Vector3f(0.9f, 0.78f, 0.12f), 1.2f), new DustParticleOptions(new Vector3f(0.75f, 0.77f, 0.8f), 1.2f),
            new DustParticleOptions(new Vector3f(0.95f, 0.25f, 0.08f), 1.3f), new DustParticleOptions(new Vector3f(0.55f, 0.16f, 0.9f), 1.3f)};

    @Nullable public UUID lord;
    /** How many of the third skill's blows landed; whether it was spoiled. */
    public int landed;
    public boolean broken;
    boolean combed;
    int struck, life = -1, k, dashLeft, strikeCd = 10, s3Cd = 160;
    float partBase;
    Vec3 dash = Vec3.ZERO;
    /** (Client:) when the state last changed, in their ticks; and AdeptAnim's own. */
    public int stateAt;
    @Nullable public Object anim;

    public Adept(EntityType<? extends Adept> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 160).add(Attributes.MOVEMENT_SPEED, 0.36).add(Attributes.ARMOR, 6)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(KIND, (byte) MAO);
        b.define(MOVE, IDLE);
    }

    /** (The tour: which of them this is.) */
    public void tourKind(int kind) {
        entityData.set(KIND, (byte) kind);
    }

    public int kind() {
        return Mth.clamp(entityData.get(KIND), 0, KINDS - 1);
    }

    public int state() {
        return entityData.get(MOVE) & 15;
    }

    /** (Client:) a number that changes with every move. */
    public int move() {
        return entityData.get(MOVE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MOVE.equals(key)) stateAt = tickCount;
    }

    void setState(int s) {
        entityData.set(MOVE, (entityData.get(MOVE) >> 4) + 1 << 4 | s);
        k = s == S3_ON ? SKIP[kind()] : 0;
        setNoGravity(s == SCENE);
        dashLeft = 0;
    }

    @Override
    protected Component getTypeName() {
        return name(kind());
    }

    public static Component name(int kind) {
        return Component.translatable("entity.projectminecraft." + NAMES[kind] + "_adept");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    // ------------------------------------------------------------------ answering

    /** The Adept {@code kind}, at the Lord's word, into their third skill on {@code t}. */
    @Nullable
    public static Adept answer(ServerLevel sl, ServerPlayer p, LivingEntity t, int kind) {
        Adept a = Pinky.ADEPT.get().create(sl);
        if (a == null) return null;
        a.entityData.set(KIND, (byte) kind);
        Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(1, 0, 1).normalize() : d.normalize();
        Vec3 at = place(sl, p, t, d, kind);
        a.moveTo(at.x, at.y, at.z, 0, 0);
        a.lord = p.getUUID();
        a.life = 20 * 20;
        a.setTarget(t);
        a.faceTo(t);
        a.setState(S3);
        sl.addFreshEntity(a);
        a.addTag(ALLY);     // (after they're in: WildHuntKit.onJoin turns away anything that arrives already tagged, a leftover)
        if (kind != YOU) a.smoke(sl, 18);
        a.sound(kind == MAO ? ModSounds.PINKY_STEP.get() : stride(kind), 1f, 1f);
        return a;
    }

    /** Where they step in: Wu far off to one side with a clear run, Si a few steps off, the others at {@code t}'s far side. */
    static Vec3 place(ServerLevel sl, ServerPlayer p, LivingEntity t, Vec3 d, int kind) {
        Vec3 side = new Vec3(-d.z, 0, d.x);
        double wide = t.getBbWidth() / 2;
        double[] far = switch (kind) {
            case WU -> new double[]{8, 6, 4.5, 3};
            case SI -> new double[]{3.8, 3, 2.2};
            case YOU -> new double[]{2.2, 1.7};
            default -> new double[]{1.7, 1.4};
        };
        Vec3[] ways = kind == WU || kind == SI ? new Vec3[]{side.add(d.scale(0.35)), side.scale(-1).add(d.scale(0.35)), side, side.scale(-1), d}
                : new Vec3[]{d.add(side.scale(0.5)), d.subtract(side.scale(0.5)), side, side.scale(-1), d};
        for (double r : far)
            for (Vec3 w : ways) {
                Vec3 at = stand(sl, t, t.position().add(w.normalize().scale(r + wide)));
                if (at != null) return at;
            }
        return p.position().add(side.scale(1.5));
    }

    /** {@code at} on the floor near {@code t}'s height, with room to stand and nothing between; or null. */
    @Nullable
    static Vec3 stand(ServerLevel sl, LivingEntity t, Vec3 at) {
        for (int dy : new int[]{0, 1, -1, 2, -2, -3}) {
            BlockPos under = BlockPos.containing(at.x, t.getY() + 0.01 + dy - 1, at.z);
            var shape = sl.getBlockState(under).getCollisionShape(sl, under);
            if (shape.isEmpty()) continue;
            Vec3 on = new Vec3(at.x, under.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), at.z);
            if (!sl.noCollision(Pinky.ADEPT.get().getDimensions().makeBoundingBox(on).deflate(0.01))) continue;
            if (sl.clip(new ClipContext(t.getEyePosition(), on.add(0, 1.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t)).getType() == HitResult.Type.MISS) return on;
        }
        return null;
    }

    // ------------------------------------------------------------------ the Lord's moves

    public boolean comboDone() {
        return combed;
    }

    /** Whether enough of the third skill landed for the Carve. */
    public boolean won() {
        return isAlive() && !broken && landed >= NEED[kind()];
    }

    /** Through {@code t} in {@code ticks} ticks (Si: lashed from where they stand); the cut itself is the kit's, two ticks in. */
    public void cross(LivingEntity t, int ticks) {
        setState(CROSS);
        if (kind() == SI) lashAt(t);
        else dash(t, kind() == WU ? 3.2 : 2.4, ticks);
        sound(stride(kind()), 0.8f, 1.1f);
    }

    /** Into the Carve's cutscene (identity/CarveScene moves them: {@link #sceneAt}); out of it, on their own again. */
    public void scene() {
        setState(SCENE);
        getNavigation().stop();
    }

    public void sceneAt(Vec3 at, float yaw) {
        if (state() != SCENE) return;
        setPos(at);
        setDeltaMovement(Vec3.ZERO);
        resetFallDistance();
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
    }

    public void sceneOver() {
        if (state() == SCENE) setState(IDLE);
    }

    /** Down on {@code t} as you come down on them, eight ticks on. */
    public void pounce(LivingEntity t) {
        setState(POUNCE);
        if (kind() == SI) lashAt(t);
        else dash(t, -1.7, 8);
    }

    /** Their weapon on {@code t} for {@code base}, and what it leaves in the air. */
    public boolean kitCut(LivingEntity t, float base, int pot, int count) {
        if (!land(t, base, pot, count)) return false;
        if (level() instanceof ServerLevel sl) PinkyKit.fxAt(sl, t.position().add(0, 1, 0), getLookAngle(), PinkyKit.adeptFx(kind()), 25, 200, 2.6);
        hit(1f);
        return true;
    }

    /** The turn's another's: one last cut through {@code t}, and gone. */
    public void part(LivingEntity t, float base) {
        setTarget(t);
        partBase = base;
        setState(PART);
    }

    /** Their part's done: they fight on their own for {@code ticks} ticks (what they're in the middle of, they finish). */
    public void linger(int ticks) {
        life = ticks;
        strikeCd = 10;
        s3Cd = 160;
        if (state() == CROSS) setState(IDLE);
    }

    /** Out of the fight: back a few steps, gone in smoke. */
    public void leave() {
        if (state() != LEAVE && state() != PART) setState(LEAVE);
    }

    public void vanish() {
        if (level() instanceof ServerLevel sl) {
            smoke(sl, 18);
            sound(ModSounds.PINKY_SMOKE.get(), 1f, 1f);
        }
        discard();
    }

    // ------------------------------------------------------------------ helpers

    @Nullable
    ServerPlayer master() {
        return lord != null && level() instanceof ServerLevel sl && sl.getEntity(lord) instanceof ServerPlayer p && p.isAlive() && PinkyKit.wearing(p) ? p : null;
    }

    void smoke(ServerLevel sl, int n) {
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), n, 0.3, 0.7, 0.3, 0.02);
        sl.sendParticles(DUST[kind()], getX(), getY() + 1, getZ(), n / 2, 0.4, 0.7, 0.4, 0);
    }

    /** What their cut sounds like (by {@link #kind}): short blades, the long one, feathers and fire, the chain. */
    public static SoundEvent swing(int kind) {
        return (kind == WU ? ModSounds.PINKY_GUANDAO_HEAVY : kind == YOU ? ModSounds.PINKY_EMBER : kind == SI ? ModSounds.PINKY_LASH : ModSounds.PINKY_BLADE).get();
    }

    /** That cut landing: the whole weight of it. */
    public static SoundEvent landing(int kind) {
        return (kind == WU ? ModSounds.PINKY_CUT_WU : kind == YOU ? ModSounds.PINKY_CUT_YOU : kind == SI ? ModSounds.PINKY_CUT_SI : ModSounds.PINKY_CUT_MAO).get();
    }

    void hit(float vol) {
        sound(landing(kind()), vol, 0.95f + random.nextFloat() * 0.1f);
    }

    /** And their going: hooves, wings, links, a rush. */
    public static SoundEvent stride(int kind) {
        return (kind == WU ? ModSounds.PINKY_HOOVES : kind == YOU ? ModSounds.PINKY_WINGS : kind == SI ? ModSounds.PINKY_CHAIN : ModSounds.PINKY_HARE_DASH).get();
    }

    void sound(SoundEvent e, float vol, float pitch) {
        level().playSound(null, getX(), getY() + 1, getZ(), e, SoundSource.PLAYERS, vol, pitch);
    }

    void faceTo(LivingEntity t) {
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return;
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
        setXRot(0);
    }

    /** Straight at {@code t} and {@code past} blocks beyond (or that far short), over {@code ticks} ticks. */
    void dash(LivingEntity t, double past, int ticks) {
        faceTo(t);
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        double far = d.length() + (past > 0 ? past + t.getBbWidth() / 2 : past - t.getBbWidth() / 2);
        if (far < 0.15 || d.lengthSqr() < 1e-4) return;
        dash = d.normalize().scale(Math.min(2.4, far / ticks));
        dashLeft = ticks;
    }

    /** Si keeps their distance: faced, and nearer only if the chain wouldn't reach. */
    void lashAt(LivingEntity t) {
        faceTo(t);
        if (distanceTo(t) > 6.5) dash(t, -5.5, 3);
    }

    /** One blow of a move: on {@code t} if it's within {@code reach}, or ({@code all}) on everyone who is. */
    boolean blow(ServerLevel sl, @Nullable ServerPlayer p, @Nullable LivingEntity t, float mult, double reach, boolean all, int roll, int sweep, double radius) {
        float amount = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult * 0.5f * Config.ID_DAMAGE.get().floatValue();
        boolean any = false;
        if (all && p != null) {
            List<LivingEntity> near = PinkyKit.foes(p, position(), reach);
            for (LivingEntity e : near) any |= land(e, amount, 1, 1);
        } else if (t != null && distanceTo(t) - t.getBbWidth() / 2 <= reach && Math.abs(t.getY() - getY()) < 4) any = land(t, amount, 1, 1);
        Vec3 at = all || t == null || kind() != SI && kind() != YOU ? position().add(getLookAngle().multiply(1, 0, 1).scale(0.6)) : t.position();
        PinkyKit.fxAt(sl, at.add(0, 1.1, 0), getLookAngle(), PinkyKit.adeptFx(kind()), roll, sweep, radius);
        sound(swing(kind()), any ? 0.5f : 0.9f, 0.92f + random.nextFloat() * 0.16f);
        if (any) hit(0.6f + 0.6f * mult);
        return any;
    }

    /** A blow of theirs landing, and what their Branch adds to it. */
    public boolean land(LivingEntity t, float amount, int pot, int count) {
        t.invulnerableTime = 0;
        ServerPlayer p = master();
        if (!t.hurt(p != null ? PinkyKit.by(p, this) : damageSources().mobAttack(this), amount)) return false;
        PinkyEffects.rupture(t, pot, count + (kind() == SI ? 1 : 0));
        if (kind() == WU) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), this);
        if (kind() == YOU) com.slop.projectminecraft.thumb.ThumbEffects.burn(t, 1, 1);     // (not real fire: its flames would hide the lot of you)
        if (level() instanceof ServerLevel sl) sl.sendParticles(DUST[kind()], t.getX(), t.getY(0.6), t.getZ(), 6, 0.3, 0.4, 0.3, 0);
        return true;
    }

    // ------------------------------------------------------------------ what they do

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl) || state() == SCENE) return;
        ServerPlayer p = master();
        if (p == null) leave();
        boolean driven = p != null && PinkyKit.drives(p, this);
        if (life > 0 && --life == 0) leave();
        strikeCd--;
        s3Cd--;
        k++;
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || t.level() != level())) t = null;
        if (p != null && state() != PART && (t == null || !driven)) t = PinkyKit.orders(p, this);
        setTarget(t);
        setAggressive(t != null);
        int st = state();
        if (st != IDLE) getNavigation().stop();
        switch (st) {
            case S3, S3_ON -> third(sl, p, t);
            case CROSS -> {
                if (k >= 10) setState(IDLE);
            }
            case POUNCE -> {
                if (k >= 19) setState(IDLE);
            }
            case STRIKE -> strike(sl, p, t);
            case PART -> parting(sl, t);
            case LEAVE -> {
                Vec3 back = p != null ? position().subtract(p.position()).multiply(1, 0, 1) : getLookAngle().multiply(-1, 0, -1);
                back = (back.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : back.normalize()).scale(0.2);
                setDeltaMovement(back.x, getDeltaMovement().y, back.z);
                if (k > LEAVE_T) vanish();
                return;
            }
            default -> idle(p, t, driven);
        }
        if (isRemoved() || st == IDLE && state() == IDLE) return;
        if (dashLeft > 0) {
            dashLeft--;
            setDeltaMovement(dash.x, getDeltaMovement().y, dash.z);
            sl.sendParticles(kind() == YOU ? ParticleTypes.FLAME : ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 2, 0.15, 0.1, 0.15, 0);
        } else setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    /** The third skill, by {@link #k}. */
    void third(ServerLevel sl, @Nullable ServerPlayer p, @Nullable LivingEntity t) {
        int kind = kind();
        if (t == null) {
            // no one left to land it on
            combed = true;
        } else switch (kind) {
            case MAO -> {
                if (k == 1 || k == 7 || k == 12) dash(t, -1.7, 3);
                if (k == 21) dash(t, -1.9, 4);
            }
            case WU -> {
                if (k == 1) dash(t, 4, 8);
                if (k == 10 || k == 13 || k == 25 || k == 36) faceTo(t);
                if (k == 15) {
                    dash(t, -1.6, 5);
                    sound(ModSounds.PINKY_NEIGH.get(), 0.9f, 1f);
                }
                if (k == 27) {
                    dash(t, 4.5, 6);
                    sound(ModSounds.PINKY_HOOVES.get(), 1f, 1f);
                }
            }
            case YOU -> {
                if (k == 1 || k == 20 || k == 24 || k == 37) faceTo(t);
                if (k == 8 || k == 28) dash(t, -1.7, 2);
                if (k == 17 || k == 21 || k == 25) dash(t, 2.4, 3);
                if (k == 32) dash(t, -1.7, 3);
            }
            default -> {
                if (k == 1 || k == 11 || k == 16 || k == 20 || k == 31) lashAt(t);
            }
        }
        if (kind == YOU && k == 6) {
            PinkyKit.fxAt(sl, position().add(0, 0.1, 0), getLookAngle(), PinkyKit.FX_RING, 0, 0, 2.6);
            smoke(sl, 16);
            sound(ModSounds.PINKY_STOMP.get(), 1f, 1f);
        }
        if (kind == YOU && (k == 9 || k == 16)) {
            sl.sendParticles(ParticleTypes.FLAME, getX(), getY() + 1.1, getZ(), 24, 0.5, 0.6, 0.5, 0.04);
            sound(k == 9 ? ModSounds.PINKY_EMBER.get() : ModSounds.PINKY_WINGS.get(), 0.9f, 1f);
        }
        if (kind == SI && k <= 5) sl.sendParticles(DUST[SI], getX(), getY() + 0.1, getZ(), 8, 0.6, 0.05, 0.6, 0);
        for (int i = 0; i < S3_HITS[kind].length; i++) {
            if (k != S3_HITS[kind][i]) continue;
            float m = S3_MULT[kind][i];
            boolean last = i == S3_HITS[kind].length - 1;
            boolean ok = switch (kind) {
                case MAO -> blow(sl, p, t, m, last ? 4.2 : 3.8, i >= 3, new int[]{80, 8, -12, 0, 90}[i], i == 3 ? 340 : 200, last ? 3.4 : 3.0);
                case WU -> blow(sl, p, t, m, i == 1 ? 4.0 : 4.2, true, i == 1 ? 90 : 10, 220, 3.8);
                case YOU -> blow(sl, p, t, m, 4.2, i == 4, new int[]{12, 25, -30, 40, 0, 85}[i], i == 4 ? 340 : 210, last ? 3.4 : 2.8);
                default -> blow(sl, p, t, m, i == 0 || i == 4 ? 5.6 : 7.5, i == 0 || i == 4, new int[]{0, 30, -35, 60, 5, 90}[i], i == 0 || i == 4 ? 320 : 170, i == 4 ? 4.6 : i == 0 ? 3.4 : 2.4);
            };
            if (ok) landed++;
            if (kind == WU && i == 1 || last && kind != WU) {
                Vec3 at = kind == SI && t != null ? t.position() : position().add(getLookAngle().multiply(1, 0, 1).scale(1.8));
                PinkyKit.fxAt(sl, at.add(0, 0.1, 0), getLookAngle(), PinkyKit.FX_RING, 0, 0, 2.6);
                BlockPos under = BlockPos.containing(at).below();
                sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(under)), at.x, at.y + 0.1, at.z, 20, 0.7, 0.1, 0.7, 0.15);
                sound(ModSounds.PINKY_BURST.get(), 0.8f, 1f);
            }
        }
        if (k >= S3_HITS[kind][S3_HITS[kind].length - 1] + 3) combed = true;
        if (k >= S3_LEN[kind]) {
            setState(IDLE);
            strikeCd = 20;
            s3Cd = 220 + random.nextInt(60);
        }
    }

    /** Three quick blows, on their own. */
    void strike(ServerLevel sl, @Nullable ServerPlayer p, @Nullable LivingEntity t) {
        int kind = kind();
        boolean si = kind == SI;
        if (t != null && (k == 1 || k == 8 || k == 14)) {
            if (si) faceTo(t);
            else dash(t, -1.7, 3);
        }
        for (int i = 0; i < 3; i++)
            if (k == STRIKE_HITS[kind][i]) blow(sl, p, t, STRIKE_MULT[i], si ? 5.2 : 3.8, false, new int[]{10, -20, 85}[i], 190, si ? 2.4 : 2.8);
        if (k >= STRIKE_LEN[kind]) {
            setState(IDLE);
            strikeCd = 30 + random.nextInt(30);
        }
    }

    void parting(ServerLevel sl, @Nullable LivingEntity t) {
        if (t != null && k == 1) {
            if (kind() == SI) lashAt(t);
            else dash(t, 4, 6);
        }
        if (t != null && k == 4) {
            kitCut(t, partBase, 2, 2);
            sound(swing(kind()), 0.6f, 1.05f);
        }
        if (k >= PART_T) vanish();
    }

    void idle(@Nullable ServerPlayer p, @Nullable LivingEntity t, boolean driven) {
        if (driven) {
            getNavigation().stop();
            if (t != null) faceTo(t);
            return;
        }
        if (t == null) {
            // at your left, a pace behind
            if (p == null) return;
            Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot() - 90).scale(1.8)).subtract(Vec3.directionFromRotation(0, p.getYRot()).scale(0.8));
            if (distanceToSqr(p) > 24 * 24) {
                if (p.onGround()) {
                    smoke((ServerLevel) level(), 12);
                    teleportTo(p.getX(), p.getY(), p.getZ());
                }
            } else if (distanceToSqr(at) > 4 && tickCount % 10 == 0) getNavigation().moveTo(at.x, at.y, at.z, 1.0);
            return;
        }
        getLookControl().setLookAt(t);
        double d = distanceTo(t) - t.getBbWidth() / 2;
        boolean si = kind() == SI;
        if (s3Cd <= 0 && d < (kind() == WU ? 9 : si ? 6.5 : 4.5) && hasLineOfSight(t)) setState(S3_ON);
        else if (strikeCd <= 0 && d < (si ? 4.6 : 3.4)) setState(STRIKE);
        else if (tickCount % 5 == 0) {
            if (d < (si ? 3.6 : 1.8)) getNavigation().stop();
            else getNavigation().moveTo(t, 1.2);
        }
    }

    // ------------------------------------------------------------------ being struck

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        Entity by = src.getEntity();
        if (state() == LEAVE || state() == PART || state() == SCENE || by == null || by.getUUID().equals(lord) || by instanceof Adept a && lord != null && lord.equals(a.lord)) return false;
        boolean ok = super.hurt(src, amount);
        // (one blow they shrug off; the second spoils the answer)
        if (ok && state() == S3 && !combed && ++struck >= SPOILED) broken = true;
        // hurt badly: they fall back rather than fall
        if (ok && getHealth() < getMaxHealth() * 0.25f) {
            setHealth(Math.max(getHealth(), 1));
            broken = true;
            leave();
        }
        return ok;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    /** (The rooster comes from far over where they stand; the snake's chain reaches well past them.) */
    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(5);
    }
}
