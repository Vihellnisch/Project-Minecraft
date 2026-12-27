package com.slop.projectminecraft.middle;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.Roland;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Big Brother Ricardo of the Middle (tools/gen_middle.py ricardo): pink spikes, purple shades, the leopard coat on his
 * shoulders, gold chains wound round his forearms and shins, the Book of Vengeance on his belt. His tattoos burn purple when
 * he means it ({@link #glow}).
 * <p>
 * He comes for you by his COMPLETE AND TOTAL EXTERMINATION ({@link #dropIn}): a purple ring closes on the ground in front of
 * you, he roars the name of it from somewhere up in the sky, comes down on the ring as a purple comet and punches the ground
 * open, gets up, points at you and tells you what's coming. Then his Little Brothers come running and the fight starts.
 * <p>
 * The fight (moves after the real ones on limbus-archive): a jab-jab-rush combo; a spinning kick that leaves a ring of fire
 * and ends with his back to you; Watch Your Back! (the coat flares, two punches, a spinning kick, then he leaps over you and
 * lands behind); a grab, up over his shoulder and slammed down; an uppercut that launches you; Payback (a guard: hit him in it
 * and he kicks back). Test of the Big Brother: he binds himself and takes triple damage for 6 s; break him and he's stunned,
 * fail and he hits harder for the rest of the fight. Assemble: he whistles in two more brothers when his are gone. MY HAIR
 * COUPONS!!!: back turned, purple lightning, the screen goes purple, then a punch that shatters the ground in a widening ring
 * (jump it or be far away). Below half: COMPLETE AND TOTAL EXTERMINATION again, as a move (he's gone into the sky, a circle
 * follows you, he comes down on it; it hurts more the more Vendetta Marks you carry, and wipes them).
 * <p>
 * His passives: hitting him or his brothers puts Vendetta Marks on you (+3% damage from the Middle each, up to 10); every
 * brother you kill makes him hit 6% harder (up to 5); hits under 2.5 he shrugs off (Domineer), unless his Weakness made them that weak. At 10% he yields: down on one
 * knee, he leaves you his loot, the grudge is over, his Book glints like a mirror (the World of the Middle's vision), and he
 * walks off swearing it isn't.
 */
public class Ricardo extends Monster {
    static final EntityDataAccessor<Float> GLOW = SynchedEntityData.defineId(Ricardo.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Byte> ANIM = SynchedEntityData.defineId(Ricardo.class, EntityDataSerializers.BYTE);
    /** A head taller than most: drawn and sized this much larger. */
    public static final float SCALE = 1.18f;
    /** His poses (client RicardoModel; timed from {@link #animAt}). */
    public static final int NONE = 0, COMET = 1, SLAM = 2, THREAT = 3, JAB = 4, KICK = 5, FLARE = 6, GRAB = 7, UPPER = 8, GUARD = 9, TEST = 10,
            WHISTLE = 11, CHARGE = 12, VORTEX = 13, KNEEL = 14, STUN = 15, COUNTER = 16;
    /** His subtitles' speaker (client BossClient.SPEAKERS); his lines are projectminecraft.boss.ricardo.line.N. */
    public static final int SPEAKER = 4, LINE_EXTERMINATION = 0, THREATS = 5, LINE_COUPONS = 6, LINE_ENOUGH = 7, LINE_TEST = 8, LINE_BROKEN = 9,
            LINE_PASSED = 10, LINE_ASSEMBLE = 11, LINE_HAIR = 12, LINE_BROTHER = 13, LINE_YIELD = 14, LINE_LEAVE = 15, LINE_GLOAT = 16, LINE_BACK = 17,
            LINE_TESTS = 18, LINE_PROMISED = 19;
    /** The entrance, in ticks from its start: the dive, the impact, getting up, the shards going, done. */
    public static final int DIVE = 30, IMPACT = 40, RISE = 64, SHRINK = 92, DONE = 112;
    /** The moves' lengths and beats (ticks). */
    public static final int COMBO_T = 28, KICK_T = 30, KICK_HIT = 10, BACK_T = 46, B_LEAP = 22, B_LAND = 32, GRAB_T = 40, G_TAKE = 6, G_SLAM = 24,
            UPPER_T = 22, U_HIT = 7, PAYBACK_T = 50, TEST_T = 120, STUN_T = 80, ASSEMBLE_T = 30, COUPONS_T = 76, C_PUNCH = 40, C_WAVE = 13,
            EXTERM_T = 104, E_LAUNCH = 20, E_GONE = 30, E_LOCK = 74, E_DIVE = 76, E_HIT = 84, E_SHRINK = 96, YIELD_T = 170, LEAVE_T = 100;
    public static final int MAX_MARKS = 10, MAX_VENGEANCE = 5;
    /** Hits under this he shrugs off; how much of his health a Test takes to break; when he yields. */
    static final float DOMINEER = 2.5f, TEST_BREAK = 0.12f, YIELD_AT = 0.1f;
    static final double HEIGHT = 45, SKY = 30, X_REACH = 4.5;
    /** EXTERMINATION's marker stops following its target here (26 ticks before the hit). */
    static final int E_TRACK = 58;
    public static final DustParticleOptions MARK = new DustParticleOptions(new Vector3f(0.75f, 0.2f, 1.0f), 1.6f),
            TRAIL = new DustParticleOptions(new Vector3f(0.6f, 0.15f, 0.95f), 3.0f),
            GOLD = new DustParticleOptions(new Vector3f(1.0f, 0.78f, 0.25f), 1.4f);

    enum Act { NONE, COMBO, KICK, BACK, PROMISED, TESTS, PAYBACK, TEST, STUN, ASSEMBLE, COUPONS, EXTERM, YIELD, LEAVE }

    /** The player he's come for (his grudge), if any: he goes for no one else unless they hit him. */
    @Nullable
    public UUID hunting;
    /** Ticks into his entrance (-1: not making one), and where he comes down. */
    int entrance = -1;
    Vec3 land = Vec3.ZERO;
    final List<Display.BlockDisplay> shards = new ArrayList<>(), slabs = new ArrayList<>(), growNext = new ArrayList<>();
    /** (Client: when his pose last changed, in his ticks; the pose he was in then, to blend from; the pose last drawn.) */
    public int animAt;
    @Nullable public float[] blendFrom, shown;

    Act act = Act.NONE;
    int actTick, wait, idle, recent, recentAt;
    /** Times he's whistled his brothers in this fight (twice at most). */
    int assembles;
    static final int MAX_ASSEMBLES = 2;
    int kickCd = 40, backCd = 120, grabCd = 100, upperCd = 60;
    /** His own Test has been through once (No More Tests from then on). */
    boolean tested;
    int paybackCd = 160, testCd = 400, assembleCd = 300, couponsCd = 240, extermCd = 120;
    /** Brothers killed in front of him (Vengeance Tattoo); passed his own Test; past half health; said his piece over you. */
    int vengeance;
    boolean empowered, phase2, gloated;
    float testTaken;
    int counterAt = -1;
    @Nullable LivingEntity counterOn, grabbed;
    Vec3 from = Vec3.ZERO, lock = Vec3.ZERO;
    double waveR;
    final Set<UUID> waved = new HashSet<>();
    final Map<UUID, Integer> marks = new HashMap<>();
    /** Player → damage dealt him (helpers in co-op get his vision and card too). */
    final Map<UUID, Float> dealt = new HashMap<>();
    final Map<UUID, Long> markedAt = new HashMap<>();
    @Nullable UUID winner;
    int waited;
    /** (Tours: he only does what he's told.) */
    public boolean tourHold;

    private final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.translatable("projectminecraft.boss.ricardo.bar"), BossEvent.BossBarColor.PINK,
            BossEvent.BossBarOverlay.NOTCHED_10));
    private final ServerBossEvent testBar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.translatable("projectminecraft.boss.ricardo.test"), BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.PROGRESS));

    public Ricardo(EntityType<? extends Ricardo> type, Level level) {
        super(type, level);
        xpReward = 120;
        setPersistenceRequired();
        testBar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 320).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ARMOR, 8)
                .add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(GLOW, 0f);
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

    /** How brightly his tattoos burn (0 to 1). */
    public float glow() {
        return entityData.get(GLOW);
    }

    public void setGlow(float g) {
        entityData.set(GLOW, Math.max(0f, Math.min(1f, g)));
    }

    public int anim() {
        return entityData.get(ANIM);
    }

    void setAnim(int a) {
        entityData.set(ANIM, (byte) a);
        animAt = tickCount;
    }

    /** Ticks into his entrance, or -1. */
    public int entrance() {
        return entrance;
    }

    /** (Tours and logs.) */
    public String act() {
        return act.name().toLowerCase(java.util.Locale.ROOT);
    }

    public int vengeance() {
        return vengeance;
    }

    public boolean empowered() {
        return empowered;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    // ------------------------------------------------------------------ the entrance

    /** Starts his entrance: up in the sky over {@code at}, coming down on it. (Add him to the level after.) */
    public void dropIn(Vec3 at, @Nullable ServerPlayer target) {
        land = at;
        entrance = 0;
        if (target != null) hunting = target.getUUID();
        setNoAi(true);
        setInvulnerable(true);
        moveTo(at.x, at.y + HEIGHT, at.z, 0, 0);
        float yaw = target == null ? getYRot() : yawTo(target.position());
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
        setAnim(COMET);
        setGlow(1f);
    }

    float yawTo(Vec3 v) {
        return (float) Math.toDegrees(Math.atan2(v.z - getZ(), v.x - getX())) - 90f;
    }

    @Nullable
    ServerPlayer huntee() {
        return hunting != null && level() instanceof ServerLevel sl && sl.getEntity(hunting) instanceof ServerPlayer p ? p : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel sl) {
            if (!growNext.isEmpty()) {
                for (Display.BlockDisplay d : growNext) shard(d, d.getPersistentData().getFloat("mid_size"), 3);
                growNext.clear();
            }
            if (entrance >= 0) entrance(sl);
            else {
                float floor = empowered || phase2 ? 0.45f : 0f;
                if (glow() > floor && act == Act.NONE) setGlow(glow() - 0.01f);
            }
        }
    }

    void entrance(ServerLevel sl) {
        int t = entrance++;
        ServerPlayer p = huntee();
        // the ring closing on the spot
        if (t <= IMPACT && t % 2 == 0) {
            double r = Mth.lerp(t / (double) IMPACT, 4.0, 1.2);
            ring(sl, MARK, land.add(0, 0.1, 0), r, 28, t * 0.08);
            sl.sendParticles(ParticleTypes.WITCH, land.x, land.y + 0.2, land.z, 3, 0.4, 0, 0.4, 0);
        }
        if (t == 0) sl.playSound(null, land.x, land.y, land.z, com.slop.projectminecraft.registry.ModSounds.MID_CHARGE.get(), SoundSource.HOSTILE, 2.5f, 0.8f);
        if (t == IMPACT + 6) say(sl, Roland.BANNER);         // his name card, as the dust clears
        if (t == 12) {
            say(sl, LINE_EXTERMINATION);
            sl.playSound(null, land.x, land.y + 20, land.z, com.slop.projectminecraft.registry.ModSounds.MID_TAUNT.get(), SoundSource.HOSTILE, 3.0f, 0.9f);
        }
        if (t < DIVE) {
            // a purple star, high up
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1, getZ(), 2, 0.4, 0.4, 0.4, 0.02);
            sl.sendParticles(TRAIL, getX(), getY() + 1, getZ(), 3, 0.6, 0.6, 0.6, 0);
        } else if (t < IMPACT) {
            if (t == DIVE) sl.playSound(null, land.x, land.y + 10, land.z, com.slop.projectminecraft.registry.ModSounds.MID_DIVE.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
            dive(sl, (t + 1 - DIVE) / (double) (IMPACT - DIVE), HEIGHT);
        } else if (t == IMPACT) impact(sl);
        if (t > IMPACT && t < RISE && t % 3 == 0) {
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, land.x, land.y + 0.3, land.z, 2, 1.2, 0.1, 1.2, 0.01);
            sl.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1, getZ(), 2, 0.4, 0.6, 0.4, 0);
        }
        if (t == RISE) {
            setAnim(THREAT);
            int line = p != null && p.getInventory().contains(new ItemStack(ModItems.HAIR_COUPON.get())) ? LINE_COUPONS : 1 + random.nextInt(THREATS);
            say(sl, line);
            if (p != null) {
                tell(p, line);
                // and his Little Brothers come running
                Vec3 at = MiddleSpawns.hiddenSpot(sl, p, 16, 26);
                MiddleSpawns.group(sl, at != null ? at : land.add(-3, 0, -3), 1, p);
            }
        }
        if (t >= RISE && p != null) face(p);
        if (t == SHRINK) growShards(false);
        if (t >= RISE) setGlow(Mth.lerp((t - RISE) / (float) (DONE - RISE), 1f, 0.5f));
        if (t >= DONE) {
            shards.forEach(Entity::discard);
            shards.clear();
            entrance = -1;
            setNoAi(false);
            setInvulnerable(false);
            setAnim(NONE);
            if (p != null) setTarget(p);
        }
    }

    /** The comet coming down on {@link #land} from {@code height}, faster and faster ({@code k} 0 to 1), its trail behind. */
    void dive(ServerLevel sl, double k, double height) {
        double y0 = getY(), y = land.y + height * (1 - k * k);
        setPos(land.x, y, land.z);
        setDeltaMovement(Vec3.ZERO);
        for (double d = y; d < y0 + 0.01; d += 0.7) {
            sl.sendParticles(TRAIL, land.x, d + 1.2, land.z, 2, 0.35, 0.2, 0.35, 0);
            sl.sendParticles(ParticleTypes.DRAGON_BREATH, land.x, d + 1.2, land.z, 1, 0.25, 0.2, 0.25, 0.01);
        }
    }

    /** Down on the ring: the crash, the flash, the shockwave, amethyst out of the ground, everyone near thrown back. */
    void impact(ServerLevel sl) {
        setPos(land.x, land.y, land.z);
        setAnim(SLAM);
        sl.playSound(null, land.x, land.y, land.z, com.slop.projectminecraft.registry.ModSounds.MID_CRASH.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
        BlockState ground = groundAt(sl, land);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, land.x, land.y + 0.5, land.z, 1, 0, 0, 0, 0);
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), land.x, land.y + 0.3, land.z, 140, 2.2, 0.4, 2.2, 0.6);
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), land.x, land.y + 0.8, land.z, 90, 1.4, 0.8, 1.4, 0.8);
        sl.sendParticles(ParticleTypes.DRAGON_BREATH, land.x, land.y + 0.5, land.z, 120, 1.5, 0.3, 1.5, 0.12);
        sl.sendParticles(ParticleTypes.END_ROD, land.x, land.y + 1, land.z, 50, 0.5, 0.5, 0.5, 0.35);
        sl.sendParticles(TRAIL, land.x, land.y + 0.4, land.z, 80, 3.0, 0.2, 3.0, 0);
        Network.sendNear(sl, land, 96, FxPayload.at(FxPayload.MIDDLE_CRASH, land));
        for (Player o : sl.getEntitiesOfClass(Player.class, getBoundingBox().inflate(10))) {
            Vec3 d = o.position().subtract(land).multiply(1, 0, 1);
            double dist = Math.max(0.5, d.length());
            double k = 0.4 + 1.2 * (1 - Math.min(1, dist / 10));
            o.push(d.x / dist * k, 0.35 + 0.3 * k, d.z / dist * k);
            o.hurtMarked = true;
        }
        // amethyst, bursting up round the crater (small now, grown next tick)
        for (int i = 0; i < 11; i++) {
            double a = i / 11.0 * Math.PI * 2 + random.nextDouble() * 0.4, r = 1.3 + random.nextDouble() * 2.2;
            Vec3 at = MiddleSpawns.ground(sl, land.add(Math.cos(a) * r, 0, Math.sin(a) * r));
            if (Math.abs(at.y - land.y) > 2) continue;
            BlockState s = i % 3 == 0 ? Blocks.AMETHYST_BLOCK.defaultBlockState() : Blocks.AMETHYST_CLUSTER.defaultBlockState();
            Display.BlockDisplay d = rock(sl, at, s, (float) a, 0.45f + random.nextFloat() * 0.5f, 0.55f + random.nextFloat() * 0.75f);
            if (d != null) shards.add(d);
        }
    }

    public static BlockState groundAt(ServerLevel sl, Vec3 v) {
        BlockState g = sl.getBlockState(BlockPos.containing(v.x, v.y - 0.5, v.z));
        return g.isAir() ? Blocks.DIRT.defaultBlockState() : g;
    }

    /** A block bursting out of the ground at {@code at}, leaning out along {@code yaw}: tiny now, grown to {@code size} next tick. */
    @Nullable
    Display.BlockDisplay rock(ServerLevel sl, Vec3 at, BlockState state, float yaw, float tilt, float size) {
        Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(sl);
        if (d == null) return null;
        CompoundTag tag = d.saveWithoutId(new CompoundTag());
        tag.put("block_state", NbtUtils.writeBlockState(state));
        d.load(tag);
        d.moveTo(at.x, at.y - 0.3, at.z, 0, 0);
        d.getPersistentData().putFloat("mid_yaw", yaw);
        d.getPersistentData().putFloat("mid_tilt", tilt);
        d.getPersistentData().putFloat("mid_size", size);
        shard(d, 0.05f, 0);
        d.addTag(com.slop.projectminecraft.identity.MiddleKit.ROCK_TAG);      // (one left by a save doesn't come back)
        sl.addFreshEntity(d);
        growNext.add(d);
        return d;
    }

    /** The shards grow out of the ground in a blink, or shrink back into it. */
    void growShards(boolean grow) {
        for (Display.BlockDisplay d : shards) shard(d, grow ? d.getPersistentData().getFloat("mid_size") : 0.01f, grow ? 3 : 14);
    }

    /** Leans a shard out from the crater at its size, its block centred on its foot. */
    public static void shard(Display.BlockDisplay d, float size, int over) {
        float yaw = d.getPersistentData().getFloat("mid_yaw"), tilt = d.getPersistentData().getFloat("mid_tilt");
        Quaternionf q = new Quaternionf().rotateY(-yaw + (float) Math.PI / 2).rotateX(tilt);
        Vector3f off = new Vector3f(-0.5f * size, 0, -0.5f * size);
        q.transform(off);
        CompoundTag t = d.saveWithoutId(new CompoundTag());
        CompoundTag tr = new CompoundTag();
        tr.put("left_rotation", floats(q.x, q.y, q.z, q.w));
        tr.put("right_rotation", floats(0, 0, 0, 1));
        tr.put("translation", floats(off.x, off.y, off.z));
        tr.put("scale", floats(size, size * 1.35f, size));
        t.put("transformation", tr);
        t.putInt("interpolation_duration", over);
        t.putInt("start_interpolation", 0);
        t.putFloat("view_range", 2.0f);
        CompoundTag light = new CompoundTag();                  // lit from within (they'd be black, half in the ground)
        light.putInt("block", 15);
        light.putInt("sky", 15);
        t.put("brightness", light);
        d.load(t);
    }

    static ListTag floats(float... v) {
        ListTag l = new ListTag();
        for (float f : v) l.add(FloatTag.valueOf(f));
        return l;
    }

    void say(ServerLevel sl, int line) {
        Network.sendNear(sl, position(), 96, FxPayload.at(FxPayload.BOSS_SAY, getEyePosition()).to(new Vec3(SPEAKER, 0, 0)).data(line));
    }

    /** His line in their chat too (the ones that matter). */
    static void tell(ServerPlayer p, int line) {
        p.sendSystemMessage(Component.translatable("entity.projectminecraft.ricardo").append(": \"")
                .append(Component.translatable("projectminecraft.boss.ricardo.line." + line)).append("\"").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    public static void ring(ServerLevel sl, ParticleOptions o, Vec3 c, double r, int n, double spin) {
        for (int i = 0; i < n; i++) {
            double a = i / (double) n * Math.PI * 2 + spin;
            sl.sendParticles(o, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ the fight

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel sl = (ServerLevel) level();
        bar.setProgress(getHealth() / getMaxHealth());
        if (entrance >= 0) return;
        kickCd--; backCd--; grabCd--; upperCd--; paybackCd--; testCd--; assembleCd--; couponsCd--; extermCd--;
        if (tickCount - recentAt > 60) recent = 0;
        if (grabbed != null && (!grabbed.isAlive() || grabbed.level() != sl)) grabbed = null;
        if (act == Act.YIELD) {
            yieldTick(sl);
            return;
        }
        if (act == Act.LEAVE) {
            leaveTick(sl);
            return;
        }
        LivingEntity t = pick(sl);
        setTarget(t);
        if (!phase2 && getHealth() < getMaxHealth() * 0.5f && act == Act.NONE) {
            phase2 = true;
            say(sl, LINE_ENOUGH);
            setGlow(1);
            extermCd = 30;
            couponsCd = Math.min(couponsCd, 120);
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_TAUNT.get(), SoundSource.HOSTILE, 2.0f, 0.95f);
            sl.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1.2, getZ(), 40, 0.6, 0.9, 0.6, 0.05);
        }
        if (act != Act.NONE) {
            actTick++;
            run(sl, t);
            return;
        }
        if (t == null) {
            getNavigation().stop();
            if (!tourHold && ++idle > 600) leave(sl);
            return;
        }
        idle = 0;
        if (tourHold) {
            getNavigation().stop();
            getLookControl().setLookAt(t);
            return;
        }
        choose(sl, t);
    }

    /** Who he's fighting: whoever he's at, else the one he came for, else whoever last hit him. */
    @Nullable
    LivingEntity pick(ServerLevel sl) {
        ServerPlayer h = huntee();
        if (h != null && h.isDeadOrDying() && !gloated) {
            say(sl, LINE_GLOAT);
            ServerPlayer next = next(sl, h);
            if (next == null) {
                gloated = true;
                leave(sl);
                return null;
            }
            hunting = next.getUUID();                 // (someone else is still at him)
            setTarget(next);
            return next;
        }
        LivingEntity t = getTarget();
        if (fair(t)) return t;
        if (fair(h)) return h;
        LivingEntity last = getLastHurtByMob();
        if (fair(last)) return last;
        return null;
    }

    /** Whoever else has been at him the most and still is. */
    @Nullable
    ServerPlayer next(ServerLevel sl, ServerPlayer dead) {
        ServerPlayer best = null;
        for (UUID u : dealt.keySet())
            if (sl.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p && p != dead && fair(p) && (best == null || dealt.get(u) > dealt.get(best.getUUID()))) best = p;
        return best;
    }

    boolean fair(@Nullable LivingEntity e) {
        return e != null && e.isAlive() && e.level() == level() && !middle(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())) && distanceToSqr(e) < 48 * 48;
    }

    static boolean middle(Entity e) {
        return e instanceof Ricardo || e instanceof MiddleSibling;
    }

    void choose(ServerLevel sl, LivingEntity t) {
        getLookControl().setLookAt(t);
        if (wait > 0) {
            wait--;
            approach(t, 2.4);
            return;
        }
        double d = distanceTo(t);
        boolean alone = sl.getEntitiesOfClass(MiddleSibling.class, getBoundingBox().inflate(32), Entity::isAlive).isEmpty();
        if (alone && assembleCd <= 0 && assembles < MAX_ASSEMBLES) begin(Act.ASSEMBLE, WHISTLE);
        else if (phase2 && extermCd <= 0 && d < 28) begin(Act.EXTERM, VORTEX);
        else if (couponsCd <= 0 && d < 9) begin(Act.COUPONS, CHARGE);
        else if (testCd <= 0 && getHealth() < getMaxHealth() * 0.85f) begin(Act.TEST, TEST);
        else if (recent >= 4 && paybackCd <= 0) begin(Act.PAYBACK, GUARD);
        else if (backCd <= 0 && d < 6 && d > 1.5) begin(Act.BACK, FLARE);
        else if (grabCd <= 0 && mostMarked(sl, 12, 3) != null) begin(Act.PROMISED, GRAB);
        else if ((tested || phase2) && upperCd <= 0 && d < 3.4 && random.nextFloat() < 0.4f) begin(Act.TESTS, UPPER);
        else if (kickCd <= 0 && d < 3.4 && random.nextBoolean()) begin(Act.KICK, KICK);
        else if (d < 3.0) begin(Act.COMBO, JAB);
        else approach(t, 2.2);
    }

    void begin(Act a, int pose) {
        act = a;
        actTick = 0;
        counterAt = -1;
        counterOn = null;
        setAnim(pose);
        getNavigation().stop();
        switch (a) {
            case KICK -> kickCd = cd(90);
            case BACK -> backCd = cd(220);
            case PROMISED -> grabCd = cd(240);
            case TESTS -> upperCd = cd(200);
            case PAYBACK -> paybackCd = cd(260);
            case TEST -> testCd = cd(900);
            case ASSEMBLE -> {
                assembleCd = cd(700);
                assembles++;
            }
            case COUPONS -> couponsCd = cd(420);
            case EXTERM -> extermCd = cd(560);
            default -> {}
        }
    }

    int cd(int base) {
        return phase2 ? base * 7 / 10 : base;
    }

    void end() {
        act = Act.NONE;
        setAnim(NONE);
        setNoGravity(false);
        grabbed = null;
        wait = 6 + random.nextInt(12);
    }

    /** (Tours: where EXTERMINATION's coming down.) */
    public Vec3 landing() {
        return lock == null ? position() : lock;
    }

    /** (Tours: start one of his moves now, at {@code t}.) */
    public void force(String move, @Nullable LivingEntity t) {
        tourHold = true;
        if (t != null) setTarget(t);
        switch (move) {
            case "combo" -> begin(Act.COMBO, JAB);
            case "kick" -> begin(Act.KICK, KICK);
            case "back" -> begin(Act.BACK, FLARE);
            case "grab", "promised" -> begin(Act.PROMISED, GRAB);
            case "upper", "tests" -> begin(Act.TESTS, UPPER);
            case "payback" -> begin(Act.PAYBACK, GUARD);
            case "test" -> begin(Act.TEST, TEST);
            case "assemble" -> begin(Act.ASSEMBLE, WHISTLE);
            case "coupons" -> begin(Act.COUPONS, CHARGE);
            case "exterm" -> begin(Act.EXTERM, VORTEX);
            default -> {}
        }
    }

    void run(ServerLevel sl, @Nullable LivingEntity t) {
        switch (act) {
            case COMBO -> combo(sl, t);
            case KICK -> kick(sl, t);
            case BACK -> back(sl, t);
            case PROMISED -> promised(sl, t);
            case TESTS -> noMoreTests(sl, t);
            case PAYBACK -> payback(sl, t);
            case TEST -> test(sl);
            case STUN -> stun(sl);
            case ASSEMBLE -> assemble(sl, t);
            case COUPONS -> coupons(sl, t);
            case EXTERM -> exterm(sl, t);
            default -> end();
        }
    }

    void approach(LivingEntity t, double near) {
        if (distanceTo(t) > near) {
            if (tickCount % 5 == 0) getNavigation().moveTo(t, 1.15);
        } else getNavigation().stop();
    }

    void face(@Nullable LivingEntity t) {
        if (t == null) return;
        float yaw = yawTo(t.position());
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
        getLookControl().setLookAt(t);
    }

    void lunge(@Nullable LivingEntity t, double k) {
        if (t == null) return;
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-3) return;
        d = d.normalize();
        setDeltaMovement(d.x * k, 0.1, d.z * k);
        hasImpulse = true;
    }

    Vec3 ahead(double by) {
        return position().add(Vec3.directionFromRotation(0, getYRot()).scale(by));
    }

    /** His punches and kicks: hit harder for every brother you've killed, his Test passed, past half; more for your Marks (MiddlePowers). */
    float dmg(float base) {
        return base * 0.75f * (1 + 0.06f * vengeance) * (empowered ? 1.2f : 1f) * (phase2 ? 1.1f : 1f) * Config.RICARDO_DAMAGE.get().floatValue();
    }

    boolean strike(LivingEntity e, float base, double push, double lift) {
        e.invulnerableTime = 0;
        if (!e.hurt(damageSources().mobAttack(this), dmg(base))) return false;
        Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() > 1e-4) d = d.normalize();
        e.push(d.x * push, lift, d.z * push);
        e.hurtMarked = true;
        return true;
    }

    /** Who's in reach: within {@code r}, in front of him by {@code cone} (dot; below -1, all round). Never his own, never villagers. */
    List<LivingEntity> victims(Vec3 c, double r, double cone) {
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r + 2), e -> {
            if (e == this || !e.isAlive() || middle(e) || e instanceof net.minecraft.world.entity.npc.AbstractVillager
                    || e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
            Vec3 d = e.position().subtract(c).multiply(1, 0, 1);
            if (d.length() > r + e.getBbWidth() / 2 || Math.abs(e.getY() - c.y) > 3) return false;
            return cone < -1 || d.lengthSqr() < 0.04 || d.normalize().dot(f) >= cone;
        });
    }

    List<LivingEntity> victims(double r, double cone) {
        return victims(position(), r, cone);
    }

    void swish(ServerLevel sl, float pitch) {
        sl.playSound(null, getX(), getY() + 1, getZ(), com.slop.projectminecraft.registry.ModSounds.MID_SWISH.get(), SoundSource.HOSTILE, 1.0f, pitch);
    }

    /** A punch landing: a purple ring where it hit. */
    void pop(ServerLevel sl, LivingEntity e, boolean big) {
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
        ring(sl, MARK, c, big ? 0.9 : 0.55, big ? 16 : 10, 0);
        sl.sendParticles(big ? ParticleTypes.CRIT : ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, big ? 12 : 5, 0.2, 0.2, 0.2, 0.2);
        sl.playSound(null, c.x, c.y, c.z, (big ? com.slop.projectminecraft.registry.ModSounds.MID_HIT_BIG : com.slop.projectminecraft.registry.ModSounds.MID_HIT).get(), SoundSource.HOSTILE, 1.2f, big ? 0.95f : 0.85f + random.nextFloat() * 0.2f);
    }

    /** Punching: a jab, another, then a rushing body blow with his chest tattoos flaring. */
    void combo(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1 || k == 7 || k == 13) face(t);
        if (k == 2 || k == 8) swish(sl, 1.4f);
        if (k == 5 || k == 11) for (LivingEntity e : victims(3.2, 0.3)) if (strike(e, 5, 0.2, 0.05)) pop(sl, e, false);
        if (k == 13) {
            lunge(t, 0.9);
            setGlow(1);
            swish(sl, 0.8f);
        }
        if (k == 18) for (LivingEntity e : victims(3.4, 0.2)) if (strike(e, 9, 0.7, 0.25)) pop(sl, e, true);
        if (k >= COMBO_T) end();
    }

    /** Kicking: in coat-first, a spinning high kick that leaves a ring of fire round him; he ends with his back to you. */
    void kick(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            face(t);
            lunge(t, 0.7);
            swish(sl, 0.6f);
        }
        if (k == KICK_HIT) fireKick(sl, 10);
        if (k >= KICK_T) end();
    }

    void fireKick(ServerLevel sl, float base) {
        for (LivingEntity e : victims(3.6, -2)) if (strike(e, base, 0.9, 0.3)) e.igniteForSeconds(3);
        Vec3 c = position().add(0, 1.0, 0);
        ring(sl, ParticleTypes.FLAME, c, 2.6, 36, 0);
        ring(sl, ParticleTypes.SMALL_FLAME, c.add(0, 0.2, 0), 3.2, 24, 0.1);
        sl.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        sl.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.MID_FIRE_KICK.get(), SoundSource.HOSTILE, 1.4f, 0.95f);
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        Network.sendNear(sl, c, 64, FxPayload.at(FxPayload.MIDDLE_KICK, c.add(f.scale(1.6)).add(0, 0.2, 0)).to(f));
    }

    /** Watch Your Back!: the coat flares, two punches, a spinning kick with a purple arc, then over you to land behind (Weakness, Slowness). */
    void back(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            face(t);
            say(sl, LINE_BACK);
            sl.playSound(null, getX(), getY() + 1, getZ(), com.slop.projectminecraft.registry.ModSounds.MID_COAT.get(), SoundSource.HOSTILE, 1.5f, 1.0f);
            sl.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1.4, getZ(), 24, 0.8, 0.6, 0.8, 0.02);
            setGlow(1);
        }
        if (k == 6) {
            face(t);
            lunge(t, 0.6);
        }
        if (k == 8 || k == 12) {
            swish(sl, k == 8 ? 1.3f : 1.1f);
            for (LivingEntity e : victims(3.2, 0.3)) if (strike(e, 5, 0.15, 0.05)) pop(sl, e, false);
        }
        if (k == 18) {
            swish(sl, 0.7f);
            for (LivingEntity e : victims(3.8, -0.3)) if (strike(e, 9, 0.8, 0.3)) pop(sl, e, true);
            float yaw = getYRot();
            for (int i = 0; i <= 16; i++) {
                double a = Math.toRadians(yaw + 90 + (i - 8) * 13);
                Vec3 p = position().add(Math.cos(a) * 2.6, 1.1, Math.sin(a) * 2.6);
                sl.sendParticles(MARK, p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0);
                sl.sendParticles(ParticleTypes.DRAGON_BREATH, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
            }
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundAt(sl, position())), getX(), getY() + 0.2, getZ(), 30, 1.2, 0.1, 1.2, 0.2);
        }
        if (k == B_LEAP) {
            from = position();
            Vec3 to = t != null ? t.position() : ahead(4);
            Vec3 dir = to.subtract(from).multiply(1, 0, 1);
            dir = dir.lengthSqr() < 1e-3 ? Vec3.directionFromRotation(0, getYRot()) : dir.normalize();
            lock = MiddleSpawns.ground(sl, to.add(dir.scale(2.5)));
            if (Math.abs(lock.y - from.y) > 3) lock = to;
            setNoGravity(true);
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_LEAP.get(), SoundSource.HOSTILE, 1.5f, 0.95f);
        }
        if (k > B_LEAP && k <= B_LAND) {
            double q = (k - B_LEAP) / (double) (B_LAND - B_LEAP);
            Vec3 p = from.lerp(lock, q).add(0, Math.sin(q * Math.PI) * 2.8, 0);
            setPos(p.x, p.y, p.z);
            setDeltaMovement(Vec3.ZERO);
            sl.sendParticles(MARK, p.x, p.y + 1, p.z, 2, 0.3, 0.3, 0.3, 0);
            if (k == B_LAND) {
                setNoGravity(false);
                face(t);
                for (LivingEntity e : victims(3.0, -2)) {
                    if (!strike(e, 4, 0.3, 0.2)) continue;
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0), this);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0), this);
                }
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundAt(sl, lock)), lock.x, lock.y + 0.2, lock.z, 40, 1.0, 0.1, 1.0, 0.2);
                sl.playSound(null, lock.x, lock.y, lock.z, com.slop.projectminecraft.registry.ModSounds.MID_HIT_BIG.get(), SoundSource.HOSTILE, 1.2f, 0.9f);
            }
        }
        if (k >= BACK_T) end();
    }

    /** Whoever carries the most of his Vendetta Marks within {@code r} (at least {@code min}), if anyone. */
    @Nullable
    ServerPlayer mostMarked(ServerLevel sl, double r, int min) {
        ServerPlayer best = null;
        int bm = min - 1;
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(r), this::fair))
            if (marks(p) > bm) {
                bm = marks(p);
                best = p;
            }
        return best;
    }

    /**
     * Promised Suffering (the Intervallo's skill, on his S7 haul): straight for whoever carries the most Vendetta Marks, hauled up
     * over his shoulder (Fragile, twice over) and dragged down through the ground, every Mark cashed in for 3 more damage, and wiped.
     */
    void promised(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            ServerPlayer m = mostMarked(sl, 14, 1);
            if (m != null) t = m;
            setTarget(t);
            say(sl, LINE_PROMISED);
            face(t);
            if (t != null && distanceTo(t) > 1.8) lunge(t, 1.0);
        }
        if (k == G_TAKE) {
            for (LivingEntity e : victims(2.8, 0.2)) {
                grabbed = e;
                e.addEffect(new MobEffectInstance(com.slop.projectminecraft.abno.Fragile.EFFECT, 160, 1), this);
                sl.playSound(null, e.getX(), e.getY(), e.getZ(), com.slop.projectminecraft.registry.ModSounds.MID_HIT.get(), SoundSource.HOSTILE, 1.3f, 0.8f);
                break;
            }
        }
        if (grabbed != null && k > G_TAKE && k < G_SLAM) {
            hold(grabbed, ahead(0.3).add(0, 2.35, 0));
            grabbed.fallDistance = 0;
        }
        if (k == G_SLAM && grabbed != null) {
            Vec3 at = MiddleSpawns.ground(sl, ahead(1.6));
            if (Math.abs(at.y - getY()) > 2) at = position();
            hold(grabbed, at);
            grabbed.invulnerableTime = 0;
            int owed = grabbed instanceof ServerPlayer sp ? marks(sp) : 0;
            if (grabbed.hurt(damageSources().mobAttack(this), dmg(13) + 3 * owed))
                grabbed.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), this);
            if (grabbed instanceof ServerPlayer sp) clearMarks(sp);
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundAt(sl, at)), at.x, at.y + 0.2, at.z, 60, 0.8, 0.1, 0.8, 0.3);
            sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 1, 0, 0, 0, 0);
            sl.playSound(null, at.x, at.y, at.z, com.slop.projectminecraft.registry.ModSounds.MID_SHATTER.get(), SoundSource.HOSTILE, 1.2f, 1.3f);
            if (grabbed instanceof ServerPlayer sp) Network.sendTo(sp, FxPayload.at(FxPayload.SHAKE, at).to(new Vec3(0.6, 0, 0)));
            grabbed = null;
        }
        if (grabbed == null && k > G_TAKE + 12 && k < G_SLAM) end();      // missed
        if (k >= GRAB_T) end();
    }

    static void hold(LivingEntity e, Vec3 v) {
        e.teleportTo(v.x, v.y, v.z);
        e.setDeltaMovement(Vec3.ZERO);
        e.hurtMarked = true;
    }

    /**
     * No More Tests (the Intervallo's skill; once his Test has been through): one huge uppercut across up to three in front of
     * him, Bound (Slowness) where they land, and his blows hit harder for a while after.
     */
    void noMoreTests(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) {
            say(sl, LINE_TESTS);
            face(t);
            lunge(t, 0.6);
        }
        if (k == U_HIT) {
            swish(sl, 0.8f);
            addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120, 0, false, true));
            int n = 0;
            for (LivingEntity e : victims(3.6, -0.1)) {
                if (n >= 3 || !strike(e, 10, 0.2, 0)) continue;
                n++;
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2), this);
                e.setDeltaMovement(e.getDeltaMovement().x, 0.9, e.getDeltaMovement().z);
                e.hurtMarked = true;
                pop(sl, e, true);
                for (double y = 0; y < 3.5; y += 0.35) sl.sendParticles(MARK, e.getX(), e.getY() + y, e.getZ(), 2, 0.2, 0.1, 0.2, 0);
            }
        }
        if (k >= UPPER_T) end();
    }

    /** Payback: his guard up; hit him in it (a third gets through) and he kicks back, fire and all. */
    void payback(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1) sl.playSound(null, getX(), getY() + 1, getZ(), com.slop.projectminecraft.registry.ModSounds.MID_GUARD.get(), SoundSource.HOSTILE, 1.4f, 1.0f);
        getNavigation().stop();
        if (counterAt < 0 && t != null) getLookControl().setLookAt(t);
        if (k == counterAt) {
            face(counterOn);
            setAnim(COUNTER);
            swish(sl, 0.7f);
        }
        if (counterAt >= 0 && k == counterAt + 5) {
            fireKick(sl, 10);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 2, 0.6, 0.4, 0.6, 0);
        }
        if (counterAt >= 0 ? k >= counterAt + 14 : k >= PAYBACK_T) end();
    }

    /** Test of the Big Brother: bound in his own chains for 6 s, taking triple; break him or he hits harder from here on. */
    void test(ServerLevel sl) {
        int k = actTick;
        float need = getMaxHealth() * TEST_BREAK;
        if (k == 1) {
            tested = true;
            say(sl, LINE_TEST);
            setGlow(1);
            testTaken = 0;
            testBar.setProgress(1);
            testBar.setVisible(true);
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_CHAIN_WRAP.get(), SoundSource.HOSTILE, 1.5f, 1.0f);
        }
        if (k == 4 || k == 8) sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_CHAIN.get(), SoundSource.HOSTILE, 1.5f, 0.9f + k * 0.03f);
        getNavigation().stop();
        if (k % 4 == 0) {
            ring(sl, GOLD, position().add(0, 0.9, 0), 0.75, 12, k * 0.2);
            ring(sl, GOLD, position().add(0, 1.5, 0), 0.7, 12, -k * 0.2);
        }
        testBar.setProgress(Mth.clamp(1 - testTaken / need, 0, 1));
        if (testTaken >= need) {
            testBar.setVisible(false);
            say(sl, LINE_BROKEN);
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_CHAIN_BREAK.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
            sl.sendParticles(GOLD, getX(), getY() + 1.2, getZ(), 40, 0.6, 0.6, 0.6, 0);
            begin(Act.STUN, STUN);
            setGlow(0.2f);
            return;
        }
        if (k >= TEST_T) {
            testBar.setVisible(false);
            empowered = true;
            say(sl, LINE_PASSED);
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_TAUNT.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 2.2, getZ(), 6, 0.4, 0.2, 0.4, 0);
            end();
        }
    }

    void stun(ServerLevel sl) {
        getNavigation().stop();
        if (actTick % 4 == 0) sl.sendParticles(ParticleTypes.CRIT, getX(), getEyeY() + 0.5, getZ(), 3, 0.3, 0.05, 0.3, 0.02);
        if (actTick >= STUN_T) end();
    }

    /** Assemble: a whistle, and two more brothers come running. */
    void assemble(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        getNavigation().stop();
        if (k == 2) say(sl, LINE_ASSEMBLE);
        if (k == 6) sl.playSound(null, getX(), getY() + 2, getZ(), com.slop.projectminecraft.registry.ModSounds.MID_WHISTLE.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
        if (k == 18) {
            ServerPlayer p = t instanceof ServerPlayer sp ? sp : huntee();
            Vec3 at = p != null ? MiddleSpawns.hiddenSpot(sl, p, 10, 18) : null;
            if (at == null) at = MiddleSpawns.ground(sl, position().add(random.nextInt(9) - 4, 0, random.nextInt(9) - 4));
            MiddleSpawns.group(sl, at, phase2 ? 2 : 1, p);
        }
        if (k >= ASSEMBLE_T) end();
    }

    /**
     * MY HAIR COUPONS!!!: back turned, purple lightning gathering (2 s), the screen flashes purple, then a punch into the ground:
     * it shatters outward in a widening ring, stone bursting up as it goes. Anyone on the ground when it reaches them is hit and
     * thrown; jump it, or be out past 10 blocks.
     */
    void coupons(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        getNavigation().stop();
        if (k == 1) {
            say(sl, LINE_HAIR);
            face(t);
            setGlow(1);
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_CHARGE.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
        }
        if (k < C_PUNCH) {
            if (t != null) face(t);
            if (k % 3 == 0) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.2, getZ(), 10, 0.7, 1.0, 0.7, 0.3);
                sl.sendParticles(MARK, getX(), getY() + 1.2, getZ(), 8, 0.8, 1.0, 0.8, 0);
            }
            if (k == 16 || k == 30) sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_ZAP.get(), SoundSource.HOSTILE, 1.0f, 1.1f);
            if (k >= 10 && k % 4 == 0) ring(sl, MARK, position().add(0, 0.15, 0), 10, 60, k * 0.05);
        }
        if (k == C_PUNCH - 4) {
            Network.sendNear(sl, position(), 40, FxPayload.at(FxPayload.MIDDLE_FLASH, position()));
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_FLASH.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
        }
        if (k == C_PUNCH) {
            waveR = 0.6;
            waved.clear();
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_SHATTER.get(), SoundSource.HOSTILE, 2.5f, 1.0f);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 3, 0.8, 0.1, 0.8, 0);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 40, 1.2, 0.3, 1.2, 0.6);
            Network.sendNear(sl, position(), 64, FxPayload.at(FxPayload.MIDDLE_SHATTER, position()));
        }
        if (k > C_PUNCH && k <= C_PUNCH + C_WAVE) {
            waveR += 0.75;
            BlockState g = groundAt(sl, position());
            ring(sl, new BlockParticleOption(ParticleTypes.BLOCK, g), position().add(0, 0.3, 0), waveR, (int) (waveR * 6), 0);
            for (LivingEntity e : victims(waveR + 0.5, -2)) {
                double d = e.position().subtract(position()).multiply(1, 0, 1).length();
                boolean airborne = !e.onGround() && (e instanceof Player || Math.abs(e.getDeltaMovement().y) > 0.01);   // jumped it
                if (d < waveR - 1.2 || waved.contains(e.getUUID()) || airborne) continue;
                waved.add(e.getUUID());
                if (strike(e, 15, 0.6, 0.75)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
            }
            if (k % 2 == 1) {
                int n = 3 + (int) (waveR / 2);
                for (int i = 0; i < n; i++) {
                    double a = i / (double) n * Math.PI * 2 + random.nextDouble() * 0.5;
                    Vec3 at = MiddleSpawns.ground(sl, position().add(Math.cos(a) * waveR, 0, Math.sin(a) * waveR));
                    if (Math.abs(at.y - getY()) > 2.5) continue;
                    BlockState s = random.nextInt(3) == 0 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : random.nextBoolean() ? g : Blocks.STONE.defaultBlockState();
                    Display.BlockDisplay d = rock(sl, at, s, (float) a, 0.35f + random.nextFloat() * 0.45f, 0.35f + random.nextFloat() * 0.4f);
                    if (d != null) slabs.add(d);
                }
            }
        }
        if (k == C_PUNCH + 24) for (Display.BlockDisplay d : slabs) shard(d, 0.01f, 10);
        if (k >= COUPONS_T) {
            slabs.forEach(Entity::discard);
            slabs.clear();
            end();
        }
    }

    /**
     * COMPLETE AND TOTAL EXTERMINATION!!!: crouched in a purple vortex, up into the sky as a comet and gone; a circle follows you
     * along the ground, stops, and he comes down on it. Everyone in it is hit, more for every Vendetta Mark they carry (wiped).
     */
    void exterm(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        getNavigation().stop();
        if (k == 1) {
            say(sl, LINE_EXTERMINATION);
            setGlow(1);
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_CHARGE.get(), SoundSource.HOSTILE, 2.5f, 0.85f);
        }
        if (k < E_LAUNCH) {
            double r = 2.4 - k * 0.06;
            for (int i = 0; i < 10; i++) {
                double a = k * 0.45 + i * Math.PI * 2 / 10;
                sl.sendParticles(MARK, getX() + Math.cos(a) * r, getY() + 0.2 + (i % 4) * 0.4, getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
            sl.sendParticles(ParticleTypes.WITCH, getX(), getY() + 0.5, getZ(), 3, 0.5, 0.2, 0.5, 0);
        }
        if (k == E_LAUNCH) {
            from = position();
            lock = position();
            setNoGravity(true);
            setInvulnerable(true);
            sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_LAUNCH.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 2, 0.4, 0.1, 0.4, 0);
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundAt(sl, from)), getX(), getY() + 0.2, getZ(), 50, 1.0, 0.1, 1.0, 0.3);
        }
        if (k > E_LAUNCH && k <= E_GONE) {
            setPos(from.x, from.y + (k - E_LAUNCH) * 3.0, from.z);
            setDeltaMovement(Vec3.ZERO);
            for (int i = 0; i < 4; i++) sl.sendParticles(TRAIL, getX(), getY() - i * 0.7, getZ(), 2, 0.3, 0.2, 0.3, 0);
        }
        if (k == E_GONE) setInvisible(true);
        if (k > E_GONE && k <= E_LOCK) {
            // it follows you, then settles 1.3 s before he lands: that's your window to get out of the ring
            if (k <= E_TRACK && t != null && t.isAlive() && t.level() == sl) lock = MiddleSpawns.ground(sl, t.position());
            if (k == E_TRACK + 1) sl.playSound(null, lock.x, lock.y, lock.z, com.slop.projectminecraft.registry.ModSounds.MID_CHAIN.get(), SoundSource.HOSTILE, 2.0f, 0.7f);
            double r = Mth.lerp((k - E_GONE) / (double) (E_LOCK - E_GONE), 3.0, 1.2);
            if (k % 2 == 0) ring(sl, MARK, lock.add(0, 0.12, 0), r, 26, k * 0.1);
            if (k > E_TRACK && k % 2 == 0) ring(sl, ParticleTypes.ELECTRIC_SPARK, lock.add(0, 0.15, 0), X_REACH, 40, -k * 0.05);
            if (k % 6 == 0) sl.sendParticles(ParticleTypes.WITCH, lock.x, lock.y + 0.2, lock.z, 4, 0.4, 0, 0.4, 0);
            setPos(lock.x, lock.y + SKY, lock.z);
            setDeltaMovement(Vec3.ZERO);
            if (k == 60) sl.playSound(null, lock.x, lock.y, lock.z, com.slop.projectminecraft.registry.ModSounds.MID_ZAP.get(), SoundSource.HOSTILE, 2.0f, 0.9f);
        }
        if (k == E_DIVE) {
            land = lock;
            setInvisible(false);
            setAnim(COMET);
            sl.playSound(null, lock.x, lock.y + 10, lock.z, com.slop.projectminecraft.registry.ModSounds.MID_DIVE.get(), SoundSource.HOSTILE, 3.0f, 1.0f);
        }
        if (k > E_DIVE && k < E_HIT) dive(sl, (k - E_DIVE) / (double) (E_HIT - E_DIVE), SKY);
        if (k == E_HIT) {
            land = lock;
            setNoGravity(false);
            setInvulnerable(false);
            for (LivingEntity e : victims(lock, X_REACH, -2)) {
                double d = e.position().distanceTo(lock);
                float base = (float) Math.max(5, 14 * (1 - d / 8));
                if (e instanceof ServerPlayer sp) {
                    base *= 1 + 0.08f * marks(sp);
                    clearMarks(sp);
                }
                // a shove and a hop, not a launch: no fall damage on top
                if (strike(e, base, 0.55, 0.25)) e.resetFallDistance();
            }
            impact(sl);
        }
        if (k == E_SHRINK) growShards(false);
        if (k >= EXTERM_T) {
            shards.forEach(Entity::discard);
            shards.clear();
            end();
        }
    }

    // ------------------------------------------------------------------ taking hits

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (entrance >= 0 || act == Act.YIELD || act == Act.LEAVE || isInvulnerable()) return false;
        Entity by = src.getEntity();
        if (by != null && middle(by)) return false;
        if (act == Act.TEST) amount *= 3f;
        else if (act == Act.STUN) amount *= 1.5f;
        else if (by instanceof LivingEntity le && !le.hasEffect(MobEffects.WEAKNESS) && amount < DOMINEER) {     // (not while his own Weakness is on them)
            // Domineer: that tickled
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ENCHANTED_HIT, getX(), getY() + 1.4, getZ(), 6, 0.3, 0.3, 0.3, 0.1);
                sl.playSound(null, getX(), getY() + 1, getZ(), com.slop.projectminecraft.registry.ModSounds.MID_CHAIN.get(), SoundSource.HOSTILE, 0.8f, 1.2f);
            }
            return false;
        }
        if (act == Act.PAYBACK) {
            amount *= 0.33f;
            if (counterAt < 0 && by instanceof LivingEntity le && distanceTo(le) < 5) {
                counterAt = actTick + 1;
                counterOn = le;
            }
        }
        boolean ok = super.hurt(src, amount);
        if (ok) {
            if (act == Act.TEST) testTaken += amount;
            recent++;
            recentAt = tickCount;
            if (by instanceof ServerPlayer sp && !sp.isCreative()) markFrom(sp);
        }
        return ok;
    }

    /** At a tenth of his health he yields (never dies to a fight: /kill still works). */
    @Override
    protected void actuallyHurt(DamageSource src, float amount) {
        if (!level().isClientSide && src.getEntity() instanceof ServerPlayer sp) dealt.merge(sp.getUUID(), Math.min(amount, getHealth()), Float::sum);
        super.actuallyHurt(src, amount);
        float floor = getMaxHealth() * YIELD_AT;
        if (!level().isClientSide && getHealth() <= floor && act != Act.YIELD && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            setHealth(floor);
            startYield((ServerLevel) level(), src.getEntity());
        }
    }

    // ------------------------------------------------------------------ Vendetta Marks, his brothers

    public int marks(Player p) {
        return marks.getOrDefault(p.getUUID(), 0);
    }

    void mark(ServerPlayer p, int n) {
        int m = Math.min(MAX_MARKS, marks(p) + n);
        if (m == marks(p)) return;
        marks.put(p.getUUID(), m);
        Network.sendTo(p, FxPayload.at(FxPayload.MIDDLE_MARKS, position()).data(m));
    }

    /** One Mark for a hit on him or his (at most one a half-second). */
    void markFrom(ServerPlayer p) {
        long now = level().getGameTime();
        if (now < markedAt.getOrDefault(p.getUUID(), 0L)) return;
        markedAt.put(p.getUUID(), now + 10);
        mark(p, 1);
    }

    void clearMarks(ServerPlayer p) {
        if (marks.remove(p.getUUID()) != null) Network.sendTo(p, FxPayload.at(FxPayload.MIDDLE_MARKS, position()).data(0));
    }

    /** The Ricardo near {@code e}, if one is. */
    @Nullable
    public static Ricardo near(Entity e, double r) {
        List<Ricardo> l = e.level().getEntitiesOfClass(Ricardo.class, e.getBoundingBox().inflate(r), Entity::isAlive);
        return l.isEmpty() ? null : l.get(0);
    }

    /** What the Middle's hits on {@code p} are multiplied by, for the Marks they carry. */
    public static float markBonus(ServerPlayer p) {
        Ricardo r = near(p, 64);
        return r == null ? 1f : 1f + 0.02f * r.marks(p);
    }

    /** One of his brothers hit: a Mark on whoever did it. */
    public static void brotherHurt(LivingEntity brother, @Nullable Entity by) {
        if (!(by instanceof ServerPlayer sp) || sp.isCreative()) return;
        Ricardo r = near(brother, 40);
        if (r != null) r.markFrom(sp);
    }

    /** One of his brothers killed: he hits harder (Vengeance Tattoo), and the killer carries two more Marks. */
    public static void brotherDied(LivingEntity brother, @Nullable Entity by) {
        Ricardo r = near(brother, 40);
        if (r == null || r.entrance >= 0 || r.act == Act.YIELD || !(r.level() instanceof ServerLevel sl)) return;
        if (r.vengeance < MAX_VENGEANCE) {
            r.vengeance++;
            r.setGlow(1);
            if (r.vengeance == 1 || r.random.nextInt(3) == 0) r.say(sl, LINE_BROTHER);
            sl.playSound(null, r.getX(), r.getY(), r.getZ(), com.slop.projectminecraft.registry.ModSounds.MID_TAUNT.get(), SoundSource.HOSTILE, 1.2f, 1.1f);
            sl.sendParticles(ParticleTypes.WITCH, r.getX(), r.getY() + 1.2, r.getZ(), 20, 0.4, 0.7, 0.4, 0.03);
        }
        if (by instanceof ServerPlayer sp && !sp.isCreative()) r.mark(sp, 2);
    }

    // ------------------------------------------------------------------ yielding, leaving

    /** (Commands: he yields to them now.) False with none near, or while he's coming or going. */
    static boolean win(ServerPlayer p) {
        Ricardo r = near(p, 64);
        if (r == null || r.entrance >= 0 || r.act == Act.YIELD || r.act == Act.LEAVE) return false;
        r.dealt.merge(p.getUUID(), r.getHealth(), Float::sum);
        r.setHealth(r.getMaxHealth() * YIELD_AT);
        r.startYield(p.serverLevel(), p);
        return true;
    }

    void startYield(ServerLevel sl, @Nullable Entity by) {
        testBar.setVisible(false);
        slabs.forEach(Entity::discard);
        slabs.clear();
        grabbed = null;
        act = Act.YIELD;
        actTick = 0;
        setAnim(KNEEL);
        setInvulnerable(true);
        setNoGravity(false);
        setInvisible(false);
        getNavigation().stop();
        setTarget(null);
        ServerPlayer w = huntee();
        if (w == null || !w.isAlive() || w.distanceToSqr(this) > 64 * 64) w = by instanceof ServerPlayer sp ? sp : getLastHurtByMob() instanceof ServerPlayer sp ? sp : null;
        winner = w != null ? w.getUUID() : null;
        say(sl, LINE_YIELD);
        if (w != null) tell(w, LINE_YIELD);
        setGlow(0.3f);
        sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_CHAIN.get(), SoundSource.HOSTILE, 1.2f, 0.8f);
        for (MiddleSibling s : sl.getEntitiesOfClass(MiddleSibling.class, getBoundingBox().inflate(40))) {
            s.setTarget(null);
            s.setLastHurtByMob(null);
        }
        ProjectMinecraft.LOGGER.info("Middle: Ricardo yields to {}", w == null ? "nobody" : w.getName().getString());
    }

    void yieldTick(ServerLevel sl) {
        ServerPlayer w = winner != null && sl.getEntity(winner) instanceof ServerPlayer p ? p : null;
        // (they're not back yet, after a save: he waits a while)
        if (w == null && winner != null && actTick == 9 && ++waited < 1200) return;
        int k = ++actTick;
        if (k < 90) {
            getNavigation().stop();
            if (w != null) getLookControl().setLookAt(w);
        }
        if (k == 10 && w != null) loot(sl, w);
        if (k == 16 && w != null) {
            // his Book glints like a mirror: a glimpse of them in his gear
            Middle.put(w, "vision", 1);
            com.slop.projectminecraft.identity.Identity.firstVision(w, com.slop.projectminecraft.identity.Identity.MIDDLE);
            for (ServerPlayer h : com.slop.projectminecraft.identity.Identity.helpers(sl, dealt, w, this)) {
                Middle.put(h, "vision", 1);
                com.slop.projectminecraft.identity.Identity.firstVision(h, com.slop.projectminecraft.identity.Identity.MIDDLE);
            }
        }
        if (k == 60) {
            say(sl, LINE_LEAVE);
            if (w != null) tell(w, LINE_LEAVE);
        }
        if (k == 70 && w != null && Middle.data(w).getInt("carded") == 0) {
            Middle.put(w, "carded", 1);
            if (!w.getInventory().contains(new ItemStack(ModItems.BUS_CARD.get()))) give(sl, w, ModItems.BUS_CARD.get(), 1);
        }
        if (k == 70)
            for (ServerPlayer h : com.slop.projectminecraft.identity.Identity.helpers(sl, dealt, w, this))
                if (Middle.data(h).getInt("carded") == 0) {
                    Middle.put(h, "carded", 1);
                    if (!h.getInventory().contains(new ItemStack(ModItems.BUS_CARD.get()))) give(sl, h, ModItems.BUS_CARD.get(), 1);
                }
        if (k == 90) walkOff(sl, w);
        if (k >= YIELD_T) poof(sl, true);
    }

    /** What he leaves the one who beat him: Thread (3 the first time), his Book if they've none, chain, ink. The grudge is over. */
    void loot(ServerLevel sl, ServerPlayer w) {
        int beaten = Middle.data(w).getInt("beaten");
        give(sl, w, ModItems.MIDDLE_THREAD.get(), beaten == 0 ? 3 : 1);
        if (VengeanceBook.find(w).isEmpty()) give(sl, w, ModItems.BOOK_OF_VENGEANCE.get(), 1);
        give(sl, w, ModItems.GOLD_CHAIN_LINK.get(), 6 + random.nextInt(5));
        give(sl, w, ModItems.ENHANCEMENT_INK.get(), 2 + random.nextInt(2));
        Middle.put(w, "beaten", beaten + 1);
        Grudge.settle(w, true);
        clearMarks(w);
        sl.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.MID_TATTOO.get(), SoundSource.HOSTILE, 1.2f, 0.9f);
        ProjectMinecraft.LOGGER.info("Middle: {} beat Ricardo ({} times now)", w.getName().getString(), beaten + 1);
    }

    /** Dropped at his feet, tossed their way: theirs alone to pick up. */
    void give(ServerLevel sl, ServerPlayer w, Item item, int n) {
        ItemEntity e = new ItemEntity(sl, getX(), getY() + 0.8, getZ(), new ItemStack(item, n));
        Vec3 d = w.position().subtract(position()).multiply(1, 0, 1);
        double dist = Math.min(8, d.length());
        d = dist < 1e-3 ? Vec3.ZERO : d.normalize().scale(dist / 15);       // lands about at their feet (some 15 ticks in the air)
        e.setDeltaMovement(d.x + (random.nextDouble() - 0.5) * 0.04, 0.3, d.z + (random.nextDouble() - 0.5) * 0.04);
        e.setTarget(w.getUUID());
        e.setPickUpDelay(15);
        sl.addFreshEntity(e);
    }

    void walkOff(ServerLevel sl, @Nullable LivingEntity from) {
        setAnim(NONE);
        Vec3 away = from == null ? ahead(-20) : position().add(position().subtract(from.position()).multiply(1, 0, 1).normalize().scale(24));
        getNavigation().moveTo(away.x, away.y, away.z, 1.0);
        for (MiddleSibling s : sl.getEntitiesOfClass(MiddleSibling.class, getBoundingBox().inflate(40))) s.getNavigation().moveTo(away.x, away.y, away.z, 1.1);
    }

    /** He's done with them for now (nobody to fight, or he got them): off he goes, the grudge as it was. */
    void leave(ServerLevel sl) {
        act = Act.LEAVE;
        actTick = 0;
        testBar.setVisible(false);
        setNoGravity(false);
        setInvisible(false);
        setInvulnerable(true);
        walkOff(sl, getTarget() != null ? getTarget() : huntee());
        setTarget(null);
    }

    void leaveTick(ServerLevel sl) {
        if (++actTick >= LEAVE_T) poof(sl, false);
    }

    /** Gone in a puff of purple (his brothers with him if it's over). */
    void poof(ServerLevel sl, boolean brothers) {
        sl.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1, getZ(), 30, 0.4, 0.8, 0.4, 0.02);
        sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        if (brothers) for (MiddleSibling s : sl.getEntitiesOfClass(MiddleSibling.class, getBoundingBox().inflate(48))) {
            sl.sendParticles(ParticleTypes.CLOUD, s.getX(), s.getY() + 1, s.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
            s.discard();
        }
        discard();
    }

    // ------------------------------------------------------------------ the bars, leaving the world, saving

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        bar.addPlayer(p);
        testBar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bar.removePlayer(p);
        testBar.removePlayer(p);
    }

    @Override
    public void remove(RemovalReason why) {
        shards.forEach(Entity::discard);
        shards.clear();
        slabs.forEach(Entity::discard);
        slabs.clear();
        bar.removeAllPlayers();
        testBar.removeAllPlayers();
        if (level() instanceof ServerLevel sl)
            for (UUID u : new ArrayList<>(marks.keySet())) if (sl.getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p) clearMarks(p);
        super.remove(why);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (hunting != null) t.putUUID("Hunting", hunting);
        t.putInt("Vengeance", vengeance);
        t.putBoolean("Empowered", empowered);
        t.putInt("Assembles", assembles);
        com.slop.projectminecraft.identity.Identity.saveDealt(t, dealt);
        if (act == Act.YIELD) {
            t.putInt("Yielding", actTick);
            if (winner != null) t.putUUID("Winner", winner);
        }
        if (act == Act.LEAVE) t.putBoolean("Leaving", true);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        hunting = t.hasUUID("Hunting") ? t.getUUID("Hunting") : null;
        vengeance = t.getInt("Vengeance");
        empowered = t.getBoolean("Empowered");
        assembles = t.getInt("Assembles");
        // an entrance or a move cut short by a save: he's simply here
        setNoAi(false);
        setInvulnerable(false);
        setNoGravity(false);
        setInvisible(false);
        com.slop.projectminecraft.identity.Identity.loadDealt(t, dealt);
        winner = t.hasUUID("Winner") ? t.getUUID("Winner") : null;
        if (t.contains("Yielding")) {
            // on his knees: it goes on from there (what he's left already, he doesn't leave again)
            act = Act.YIELD;
            actTick = t.getInt("Yielding");
            setAnim(KNEEL);
            setInvulnerable(true);
        } else if (t.getBoolean("Leaving")) {
            act = Act.LEAVE;
            actTick = LEAVE_T - 1;
            setInvulnerable(true);
        }
    }
}
