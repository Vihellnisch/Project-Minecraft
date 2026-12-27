package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Jia Qiu, the Tiangang Star of the Pinky, out of his teacher's robes (tools/gen_pinky_models.py "jia_qiu": the wrapped talisman
 * staff in his right hand). The fight is a conversation: he Questions, they answer, and once their answer satisfies him he yields
 * (at half his health; he does not die in the story). His moves, after his own clips (limbus-archive 1137 S1-S11; _ref/jiaqiu/
 * RESEARCH.md "Motion notes"):
 * <ul>
 * <li><b>Question</b> (問, S6): the staff levelled and driven straight out, a long thrust down a line (Rupture).</li>
 * <li><b>Answer</b> (答, S2): left palm out, the staff raised upright and spun, a sweeping cut, and a red wave along the ground.</li>
 * <li><b>Thunderstrike</b> (S3): a blur up to them, the staff high, slammed down: fire erupts (Wane).</li>
 * <li><b>Act Not With Impropriety</b> (S4): crouched, the staff overhead, a red burst close in (Bind, Halt).</li>
 * <li><b>Cut Them Down, Mao</b> (S1/S5): he points; two hares come out of nowhere and cut through them (Impede).</li>
 * </ul>
 * He opens holding back (<b>A Sliver of Anticipation</b>: less dealt and taken, until 85%). At 60% Zilu steps back and the second
 * phase adds <b>I Ask Again</b> (S7), <b>Thunderstrike - Ripple</b> (up to three of them), <b>Heed Me, Zilu</b>, <b>Deathrite
 * Deluge</b> (S9: every Deathrite on them cashed in at once; he heals by them), <b>Answer Me</b> (S11: three hares and Zilu who can't be
 * touched), <b>Like a Roaring Storm</b> (S8: the Mao Branch at everyone else) and <b>Tiangang Star - Form</b> (S10: the fire wave, a
 * spin, a leap and a slam).
 */
public class JiaQiu extends PathfinderMob {
    public static final float SCALE = 1.1f;
    static final EntityDataAccessor<Byte> ANIM = SynchedEntityData.defineId(JiaQiu.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Boolean> FIGHTING = SynchedEntityData.defineId(JiaQiu.class, EntityDataSerializers.BOOLEAN);

    /** His poses (client JiaQiuAnim; timed from {@link #animAt}). */
    public static final int NONE = 0, QUESTION = 1, ANSWER = 2, THUNDER = 3, IMPROPRIETY = 4, CUT_DOWN = 5, ASK_AGAIN = 6, RIPPLE = 7, HEED = 8,
            DELUGE = 9, ANSWER_ME = 10, FORM = 11, ROARING = 12, YIELD = 13, ENTRANCE = 14, STEP = 15;
    /** The moves' lengths (ticks). */
    public static final int QUESTION_T = 56, ANSWER_T = 64, THUNDER_T = 60, IMPROPRIETY_T = 52, CUT_DOWN_T = 56, ASK_AGAIN_T = 76, RIPPLE_T = 70,
            HEED_T = 36, DELUGE_T = 72, ANSWER_ME_T = 96, FORM_T = 124, ROARING_T = 72, YIELD_T = 100, ENTRANCE_T = 30, STEP_T = 14;
    /** The beats the client times its look by. */
    public static final int Q_THRUST = 16, A_STRIKE = 32, T_DASH = 8, T_SLAM = 26, I_BURST = 16, AA_LUNGE = 18, AA_BLAST = 42, D_BURST = 46,
            F_SLAM = 34, F_LEAP = 64, F_SLAM2 = 82, R_SWEEP = 18, AM_SWEEP = 22;
    /** His subtitles' speaker (client BossClient.SPEAKERS): projectminecraft.boss.jia_qiu.line.N (never 9: Roland.BANNER). */
    public static final int SPEAKER = 7, LINE_INTRO = 0, LINE_SLIVER = 1, LINE_QUESTION = 2, LINE_ANSWER = 3, LINE_MAO = 4, LINE_PHASE = 5,
            LINE_HEED = 6, LINE_DELUGE = 7, LINE_ANSWER_ME = 8, LINE_FORM = 14, LINE_ROARING = 10, LINE_YIELD = 11, LINE_GLOAT = 12, LINE_LEAVE = 13,
            LINE_ASK_AGAIN = 22, LINE_KILL = 23, LINE_FORM_GO = 24;
    /** "Answer me, (them)": the plain one first, then his other questions (lines 15-21; %1$s their name, %2$s the game's version). */
    public static final int[] ANSWER_ME_POOL = {15, 16, 17, 18, 19, 20, 21};
    /** A Sliver of Anticipation: dealt and taken while it lasts (until 85%). Phase two at 60%; he yields at 50%. */
    public static final float SLIVER = 0.65f, SLIVER_UNTIL = 0.85f, PHASE_TWO = 0.6f, YIELD_AT = 0.5f;

    static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.86f, 0.1f, 0.12f), 1.5f),
            EMBER = new DustParticleOptions(new Vector3f(1f, 0.5f, 0.12f), 1.2f), GOLD = new DustParticleOptions(new Vector3f(1f, 0.82f, 0.3f), 1.1f);

    enum Act { IDLE, QUESTION, ANSWER, THUNDER, IMPROPRIETY, CUT_DOWN, ASK_AGAIN, RIPPLE, HEED, DELUGE, ANSWER_ME, FORM, ROARING, YIELD, ENTRANCE, STEP }

    /** (Client: when his pose last changed, in his ticks; the pose he was in then, to blend from; the pose last drawn.) */
    public int animAt;
    @Nullable public float[] blendFrom, shown;
    /** (Tours: he only does what he's told.) */
    public boolean tourHold;
    /** Called by an Unanswered Question: once nobody's left to fight, he goes. */
    public boolean hunt;

    Act act = Act.IDLE;
    int actTick, wait, idle, qCd, thunderCd = 60, improprietyCd = 120, maoCd = 160, rippleCd, heedCd = 200, delugeCd = 100, answerMeCd = 120,
            formCd = 240, roaringCd = 200, combo;
    boolean fighting, sliver = true, phaseTwo, saidIntro, yielded, askedOnce;
    @Nullable LivingEntity lockOn;
    Vec3 dashDir = Vec3.ZERO;
    @Nullable Vec3 dashDest;
    int dashLeft;
    float faceYaw;
    final Set<UUID> struck = new HashSet<>();
    /** The hardest blow that landed this tick, and on whom: heard once, however many it hit. */
    float landed;
    @Nullable
    LivingEntity landedOn;
    final Map<UUID, Float> dealt = new HashMap<>();
    @Nullable UUID zilu;
    /** Thunderstrike - Ripple's other marks; Form's wave, travelling. */
    final List<Vec3> marks = new ArrayList<>();

    private final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(
            Component.translatable("projectminecraft.boss.jia_qiu.bar"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10));

    public JiaQiu(EntityType<? extends JiaQiu> type, Level level) {
        super(type, level);
        xpReward = 100;
        bar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.95).add(Attributes.ARMOR, 10).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ANIM, (byte) NONE);
        b.define(FIGHTING, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ANIM.equals(key)) {
            animAt = tickCount;
            blendFrom = shown == null ? null : shown.clone();
        }
    }

    public int anim() {
        return entityData.get(ANIM);
    }

    void setAnim(int a) {
        entityData.set(ANIM, (byte) a);
        animAt = tickCount;
    }

    public boolean isFighting() {
        return entityData.get(FIGHTING);
    }

    /** (Tours and logs.) */
    public String act() {
        return act.name().toLowerCase(java.util.Locale.ROOT);
    }

    public boolean phaseTwo() {
        return phaseTwo;
    }

    public boolean sliver() {
        return sliver;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    // ------------------------------------------------------------------ talking, sounds

    /** A subtitle, said to whom he's at (lines may name them). */
    void say(ServerLevel sl, int line) {
        LivingEntity to = lockOn != null ? lockOn : getTarget();
        Network.sendNear(sl, position(), 96, FxPayload.at(FxPayload.BOSS_SAY, getEyePosition()).to(new Vec3(SPEAKER, to == null ? 0 : to.getId(), 0)).data(line));
    }

    void tell(ServerLevel sl, int line) {
        LivingEntity to = lockOn != null ? lockOn : getTarget();
        Component c = Component.translatable("entity.projectminecraft.jia_qiu").withStyle(ChatFormatting.RED).append(": ")
                .append(Component.translatable("projectminecraft.boss.jia_qiu.line." + line, to != null ? to.getName() : Component.literal("..."),
                        net.minecraft.SharedConstants.getCurrentVersion().getName()).withStyle(ChatFormatting.WHITE));
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(this) < 48 * 48)) p.sendSystemMessage(c);
    }

    void sound(SoundEvent s, float vol, float pitch) {
        level().playSound(null, getX(), getY() + 1, getZ(), s, SoundSource.HOSTILE, vol, pitch);
    }

    void shake(ServerLevel sl, double r, double trauma) {
        for (ServerPlayer p : sl.getPlayers(p -> p.distanceToSqr(this) < r * r))
            Network.sendTo(p, FxPayload.at(FxPayload.SHAKE, position()).to(new Vec3(trauma, 0, 0)));
    }

    // ------------------------------------------------------------------ the fight: whom

    /** The challenge taken up: the bar, his name, Zilu at his side. */
    public void challenge(ServerPlayer by) {
        setTarget(by);
        lockOn = by;
        fight();
        begin(Act.ENTRANCE, ENTRANCE);
    }

    public void fight() {
        if (fighting || !(level() instanceof ServerLevel sl)) return;
        fighting = true;
        bar.setVisible(true);
        Network.sendNear(sl, position(), 96, FxPayload.at(FxPayload.BOSS_SAY, getEyePosition()).to(new Vec3(SPEAKER, 0, 0))
                .data(com.slop.projectminecraft.boss.Roland.BANNER));
        if (!saidIntro) {
            saidIntro = true;
            say(sl, LINE_INTRO);
            tell(sl, LINE_INTRO);
        }
        if (!phaseTwo && zilu(sl) == null) {
            Zilu z = Zilu.join(sl, this, getTarget(), -1, false);
            if (z != null) {
                zilu = z.getUUID();
                z.say(sl, Zilu.LINE_JOIN);
            }
        }
        ProjectMinecraft.LOGGER.info("Pinky: Jia Qiu fights {}", getTarget() == null ? "nobody" : getTarget().getName().getString());
    }

    @Nullable
    Zilu zilu(ServerLevel sl) {
        return zilu != null && sl.getEntity(zilu) instanceof Zilu z && z.isAlive() && z.state() != Zilu.LEAVE ? z : null;
    }

    /** Whom he's at now (Zilu and his hares cut at the same). */
    @Nullable
    public LivingEntity foeNow() {
        LivingEntity t = lockOn != null && lockOn.isAlive() ? lockOn : getTarget();
        return act == Act.YIELD || t == null || !t.isAlive() ? null : t;
    }

    /** Whom his blows land on: the one he's at, anyone fighting him or his. Never the Pinky's own, never villagers. */
    boolean foe(LivingEntity e) {
        if (e == this || !e.isAlive() || PinkyEffects.pinky(e) || e instanceof AbstractVillager) return false;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (e == getTarget() || dealt.containsKey(e.getUUID())) return true;
        return e instanceof Mob m && PinkyEffects.pinky(m.getTarget());
    }

    boolean fair(@Nullable LivingEntity e) {
        return e != null && e.isAlive() && e.level() == level() && foe(e) && distanceToSqr(e) < 48 * 48;
    }

    @Nullable
    LivingEntity pick() {
        LivingEntity t = getTarget();
        if (fair(t)) return t;
        LivingEntity last = getLastHurtByMob();
        if (fair(last)) return last;
        for (var en : dealt.entrySet())
            if (level() instanceof ServerLevel sl && sl.getEntity(en.getKey()) instanceof LivingEntity e && fair(e)) return e;
        return null;
    }

    List<LivingEntity> foes(ServerLevel sl, double r) {
        return sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r), e -> foe(e) && e.distanceToSqr(this) < r * r);
    }

    float hp() {
        return getHealth() / getMaxHealth();
    }

    static float yawOf(Vec3 d) {
        return (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
    }

    void face(float yaw) {
        faceYaw = yaw;
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
    }

    void faceAt(@Nullable LivingEntity t) {
        if (t == null) return;
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return;
        dashDir = d.normalize();
        face(yawOf(dashDir));
    }

    void dashTo(Vec3 dest, int ticks) {
        dashDest = dest;
        dashLeft = Math.max(1, ticks);
        getNavigation().stop();
    }

    /** {@code by} blocks short of (< 0) or past (> 0) the target along his facing. */
    Vec3 along(@Nullable LivingEntity t, double by) {
        Vec3 at = t != null ? t.position() : position().add(dashDir.scale(3));
        return new Vec3(at.x + dashDir.x * by, getY(), at.z + dashDir.z * by);
    }

    // ------------------------------------------------------------------ his turn

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        if (entityData.get(FIGHTING) != fighting) entityData.set(FIGHTING, fighting);
        if (dashLeft > 0 && dashDest != null) {
            Vec3 d = dashDest.subtract(position()).multiply(1, 0, 1).scale(1.0 / dashLeft);
            setDeltaMovement(d.x, getDeltaMovement().y, d.z);
            hurtMarked = true;
            if (--dashLeft == 0) dashDest = null;
        }
        if (act == Act.YIELD) {
            actTick++;
            yieldScene(sl);
            return;
        }
        if (!fighting) {
            // called by a slip and nobody to answer him: he goes the way he came
            if (hunt && ++idle > 60) leave(sl, LINE_LEAVE);
            return;
        }
        bar.setProgress(hp());
        qCd--;
        thunderCd--;
        improprietyCd--;
        maoCd--;
        rippleCd--;
        heedCd--;
        delugeCd--;
        answerMeCd--;
        formCd--;
        roaringCd--;
        LivingEntity t = act == Act.IDLE ? pick() : lockOn != null && lockOn.isAlive() && lockOn.level() == sl ? lockOn : pick();
        setTarget(t);
        if (act != Act.IDLE) {
            actTick++;
            face(faceYaw);
            run(sl, t);
            return;
        }
        if (t == null) {
            getNavigation().stop();
            if (++wait > 100) calm(sl);
            return;
        }
        if (tourHold) {
            getNavigation().stop();
            getLookControl().setLookAt(t);
            return;
        }
        choose(sl, t);
    }

    /** Nobody left to answer him. */
    void calm(ServerLevel sl) {
        fighting = false;
        wait = 0;
        idle = 0;
        bar.setVisible(false);
        say(sl, LINE_GLOAT);
        setTarget(null);
        lockOn = null;
        Zilu z = zilu(sl);
        if (z != null) z.leave(false);
    }

    void choose(ServerLevel sl, LivingEntity t) {
        getLookControl().setLookAt(t);
        double d = distanceTo(t);
        if (wait > 0) {
            wait--;
            if (d > 4) {
                if (tickCount % 5 == 0) getNavigation().moveTo(t, phaseTwo ? 1.25 : 1.1);
            } else getNavigation().stop();
            return;
        }
        lockOn = t;
        if (d > 11) {
            begin(Act.STEP, STEP);
            return;
        }
        if (!phaseTwo) {
            if (maoCd <= 0) begin(Act.CUT_DOWN, CUT_DOWN);
            else if (improprietyCd <= 0 && d < 4.5) begin(Act.IMPROPRIETY, IMPROPRIETY);
            else if (thunderCd <= 0 && d > 4) begin(Act.THUNDER, THUNDER);
            else if (d > 4.5 && qCd <= 0) begin(Act.QUESTION, QUESTION);
            else begin(combo++ % 2 == 0 ? Act.ANSWER : Act.QUESTION, 0);
            return;
        }
        int foes = foes(sl, 16).size();
        if (formCd <= 0) begin(Act.FORM, FORM);
        else if (answerMeCd <= 0) begin(Act.ANSWER_ME, ANSWER_ME);
        else if (delugeCd <= 0 && PinkyEffects.rites(t) >= 3) begin(Act.DELUGE, DELUGE);
        else if (roaringCd <= 0 && (foes > 1 || random.nextInt(3) == 0)) begin(Act.ROARING, ROARING);
        else if (heedCd <= 0 && zilu(sl) == null) begin(Act.HEED, HEED);
        else if (rippleCd <= 0 && d > 3.5) begin(Act.RIPPLE, RIPPLE);
        else if (improprietyCd <= 0 && d < 4.5) begin(Act.IMPROPRIETY, IMPROPRIETY);
        else {
            Act[] base = {Act.ASK_AGAIN, Act.ANSWER, Act.QUESTION};
            begin(base[combo++ % base.length], 0);
        }
    }

    /** At 60%: Zilu steps back out of it, and he stops holding anything back. */
    void phaseTwo(ServerLevel sl) {
        phaseTwo = true;
        sliver = false;
        say(sl, LINE_PHASE);
        tell(sl, LINE_PHASE);
        Zilu z = zilu(sl);
        if (z != null) z.leave(true);
        zilu = null;
        formCd = 160;
        answerMeCd = 60;
        rippleCd = 0;
        heedCd = 260;
        roaringCd = 200;
        delugeCd = 40;
        ProjectMinecraft.LOGGER.info("Pinky: Jia Qiu's second phase");
        begin(Act.IMPROPRIETY, IMPROPRIETY);
    }

    void begin(Act a, int pose) {
        act = a;
        actTick = 0;
        struck.clear();
        marks.clear();
        pose = switch (a) {
            case QUESTION -> QUESTION;
            case ANSWER -> ANSWER;
            case THUNDER -> THUNDER;
            case IMPROPRIETY -> IMPROPRIETY;
            case CUT_DOWN -> CUT_DOWN;
            case ASK_AGAIN -> ASK_AGAIN;
            case RIPPLE -> RIPPLE;
            case HEED -> HEED;
            case DELUGE -> DELUGE;
            case ANSWER_ME -> ANSWER_ME;
            case FORM -> FORM;
            case ROARING -> ROARING;
            case YIELD -> YIELD;
            case ENTRANCE -> ENTRANCE;
            case STEP -> STEP;
            default -> pose;
        };
        setAnim(pose);
        getNavigation().stop();
        faceAt(lockOn);
        switch (a) {
            case QUESTION -> qCd = 50;
            case THUNDER -> thunderCd = 140;
            case IMPROPRIETY -> improprietyCd = phaseTwo ? 160 : 200;
            case CUT_DOWN -> maoCd = 300;
            case RIPPLE -> rippleCd = 180;
            case HEED -> heedCd = 360;
            case DELUGE -> delugeCd = 260;
            case ANSWER_ME -> answerMeCd = 520;
            case FORM -> formCd = 600;
            case ROARING -> roaringCd = 400;
            default -> {}
        }
    }

    void end() {
        act = Act.IDLE;
        setAnim(NONE);
        dashLeft = 0;
        dashDest = null;
        marks.clear();
        wait = phaseTwo ? 8 + random.nextInt(12) : 14 + random.nextInt(16);
    }

    /** (Tours: one of his moves now, at {@code t}.) */
    public void force(String move, @Nullable LivingEntity t) {
        tourHold = true;
        if (t != null) {
            setTarget(t);
            lockOn = t;
        }
        if (!fighting) {
            fighting = true;
            saidIntro = true;
            bar.setVisible(true);
        }
        Act a = switch (move) {
            case "question" -> Act.QUESTION;
            case "answer" -> Act.ANSWER;
            case "thunder" -> Act.THUNDER;
            case "impropriety" -> Act.IMPROPRIETY;
            case "mao" -> Act.CUT_DOWN;
            case "ask_again" -> Act.ASK_AGAIN;
            case "ripple" -> Act.RIPPLE;
            case "heed" -> Act.HEED;
            case "deluge" -> Act.DELUGE;
            case "answer_me" -> Act.ANSWER_ME;
            case "form" -> Act.FORM;
            case "roaring" -> Act.ROARING;
            case "entrance" -> Act.ENTRANCE;
            case "step" -> Act.STEP;
            case "yield" -> Act.YIELD;
            default -> null;
        };
        if (a == Act.YIELD) startYield((ServerLevel) level());
        else if (a != null) begin(a, 0);
    }

    void run(ServerLevel sl, @Nullable LivingEntity t) {
        switch (act) {
            case ENTRANCE -> {
                if (actTick == 6) sound(ModSounds.PINKY_GLIDE.get(), 1f, 0.9f);
                if (actTick >= ENTRANCE_T) end();
            }
            case STEP -> step(sl, t);
            case QUESTION -> question(sl, t);
            case ANSWER -> answer(sl, t);
            case THUNDER -> thunder(sl, t, false);
            case RIPPLE -> thunder(sl, t, true);
            case IMPROPRIETY -> impropriety(sl, t);
            case CUT_DOWN -> cutDown(sl, t);
            case ASK_AGAIN -> askAgain(sl, t);
            case HEED -> heed(sl, t);
            case DELUGE -> deluge(sl, t);
            case ANSWER_ME -> answerMe(sl, t);
            case FORM -> form(sl, t);
            case ROARING -> roaring(sl, t);
            default -> end();
        }
        if (landedOn != null) {
            // (the fires, the seal and the Deluge are blows enough: this one goes under them)
            boolean under = act == Act.THUNDER || act == Act.RIPPLE || act == Act.IMPROPRIETY || act == Act.DELUGE || act == Act.FORM;
            sl.playSound(null, landedOn.getX(), landedOn.getY() + 1, landedOn.getZ(), ModSounds.PINKY_STAFF_HIT.get(), SoundSource.HOSTILE,
                    under ? 0.55f : Math.min(1.1f, 0.6f + 0.4f * landed), 0.95f + random.nextFloat() * 0.1f);
            landedOn = null;
            landed = 0;
        }
    }

    // ------------------------------------------------------------------ hitting

    float dmg(float mult) {
        return (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * mult * 0.8 * (sliver ? SLIVER : 1f));
    }

    /** A blow on {@code e}: {@code mult} of his damage, Rupture {@code pot}/{@code count}, thrown {@code h} along {@code d}. */
    boolean strike(LivingEntity e, float mult, int pot, int count, Vec3 d, double h) {
        if (struck.contains(e.getUUID())) return false;
        e.invulnerableTime = 0;
        if (!e.hurt(damageSources().mobAttack(this), dmg(mult))) return false;
        struck.add(e.getUUID());
        if (mult > landed) {
            landed = mult;
            landedOn = e;
        }
        if (pot > 0 || count > 0) PinkyEffects.rupture(e, pot, count);
        if (h > 0) com.slop.projectminecraft.ring.Rufo.throwBack(e, d, h, 0.25);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(RED, e.getX(), e.getY(0.55), e.getZ(), 10, 0.3, 0.35, 0.3, 0);
            sl.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(0.55), e.getZ(), 6, 0.2, 0.2, 0.2, 0.25);
        }
        return true;
    }

    Vec3 away(LivingEntity e) {
        Vec3 d = e.position().subtract(position()).multiply(1, 0, 1);
        return d.lengthSqr() < 1e-4 ? dashDir : d.normalize();
    }

    /** An arc ahead, {@code deg} wide. */
    int arc(ServerLevel sl, double reach, double deg, float mult, int pot, int count) {
        int n = 0;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), this::foe)) {
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            double dist = to.length();
            if (dist > reach + e.getBbWidth() / 2 || Math.abs(e.getY() - getY()) > 3) continue;
            if (dist > 0.7 && Math.toDegrees(Math.acos(Mth.clamp(to.normalize().dot(dashDir), -1, 1))) > deg / 2) continue;
            if (strike(e, mult, pot, count, away(e), 0.6)) n++;
        }
        for (int i = -4; i <= 4; i++) {
            double a = Math.toRadians(i * deg / 9);
            Vec3 d = new Vec3(dashDir.x * Math.cos(a) - dashDir.z * Math.sin(a), 0, dashDir.x * Math.sin(a) + dashDir.z * Math.cos(a)).scale(reach * 0.8);
            sl.sendParticles(EMBER, getX() + d.x, getY(0.55), getZ() + d.z, 2, 0.12, 0.15, 0.12, 0);
            sl.sendParticles(RED, getX() + d.x * 0.85, getY(0.5), getZ() + d.z * 0.85, 1, 0.1, 0.1, 0.1, 0);
        }
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + dashDir.x * 1.8, getY(0.6), getZ() + dashDir.z * 1.8, 3, 0.5, 0.1, 0.5, 0);
        return n;
    }

    /** A straight line ahead, {@code len} long and {@code w} wide. */
    int line(ServerLevel sl, Vec3 from, Vec3 dir, double len, double w, float mult, int pot, int count) {
        int n = 0;
        for (double s = 0.5; s <= len; s += 0.6) {
            Vec3 at = from.add(dir.scale(s));
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(w / 2, 1.3, w / 2), this::foe))
                if (strike(e, mult, pot, count, dir, 0.9)) n++;
        }
        return n;
    }

    /** Fire out of the ground at {@code at}: everyone within {@code r}. */
    int erupt(ServerLevel sl, Vec3 at, double r, float mult, int pot, int count) {
        int n = 0;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r, 2.5, r), this::foe))
            if (e.distanceToSqr(at.x, e.getY(), at.z) < r * r && strike(e, mult, pot, count, e.position().subtract(at).multiply(1, 0, 1).normalize(), 0.5)) {
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.45, 0));
                e.hurtMarked = true;
                n++;
            }
        sl.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 40, r * 0.35, 0.2, r * 0.35, 0.12);
        sl.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.3, at.z, 10, r * 0.3, 0.1, r * 0.3, 0);
        sl.sendParticles(EMBER, at.x, at.y + 1.2, at.z, 30, r * 0.25, 1.0, r * 0.25, 0);
        sl.sendParticles(RED, at.x, at.y + 0.2, at.z, 20, r * 0.5, 0.05, r * 0.5, 0);
        sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.PINKY_ERUPTION.get(), SoundSource.HOSTILE, 1.1f, 1f);
        return n;
    }

    /** A red line drawn along the ground (a wave's trail). */
    void trail(ServerLevel sl, Vec3 from, Vec3 dir, double len) {
        for (double s = 0.5; s <= len; s += 0.4) {
            Vec3 at = from.add(dir.scale(s));
            sl.sendParticles(RED, at.x, getY() + 0.08, at.z, 1, 0.05, 0, 0.05, 0);
        }
    }

    // ------------------------------------------------------------------ his moves

    /** Closing in: a long glide toward them, the coat streaming. */
    void step(ServerLevel sl, @Nullable LivingEntity t) {
        if (actTick == 1) {
            faceAt(t);
            double d = t == null ? 5 : Math.min(12, distanceTo(t) - 3.5);
            dashTo(position().add(dashDir.scale(Math.max(1, d))), 8);
            sound(ModSounds.PINKY_GLIDE.get(), 0.9f, 1f);
        }
        if (actTick < 9) sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.4), getZ(), 1, 0.2, 0.2, 0.2, 0);
        if (actTick >= STEP_T) end();
    }

    /** Question (S6): drawn back at the hip, then driven straight out: everything down the line. */
    void question(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1 && random.nextInt(3) == 0) say(sl, LINE_QUESTION);
        if (k < Q_THRUST - 2) faceAt(t);
        if (k == Q_THRUST - 13) sound(ModSounds.PINKY_DRAW.get(), 0.8f, 1.1f);
        if (k == Q_THRUST) {
            dashTo(position().add(dashDir.scale(1.2)), 3);
            line(sl, position().add(0, 0, 0), dashDir, 7.5, 1.4, 1.3f, 2, 2);
            Vec3 tip = position().add(dashDir.scale(7.5));
            for (double s = 1; s <= 7.5; s += 0.35) {
                Vec3 at = position().add(dashDir.scale(s));
                sl.sendParticles(s % 1 < 0.5 ? EMBER : GOLD, at.x, getY(0.62), at.z, 1, 0.02, 0.02, 0.02, 0);
            }
            // the red ring where the tip stops
            for (int i = 0; i < 14; i++) {
                double a = i * Math.PI * 2 / 14;
                Vec3 side = new Vec3(-dashDir.z, 0, dashDir.x).scale(Math.cos(a) * 0.8);
                sl.sendParticles(RED, tip.x + side.x, getY(0.62) + Math.sin(a) * 0.8, tip.z + side.z, 1, 0, 0, 0, 0);
            }
            sound(ModSounds.PINKY_THRUST.get(), 1.2f, 1f);
        }
        if (k >= QUESTION_T) end();
    }

    /** Answer (S2): the staff upright and spun, a sweeping cut, and the red wave running along the ground to them. */
    void answer(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 1 && random.nextInt(3) == 0) say(sl, LINE_ANSWER);
        if (k < A_STRIKE - 3) faceAt(t);
        if (k > 6 && k < A_STRIKE && k % 4 == 0) {
            sound(ModSounds.PINKY_SPIN.get(), 0.7f, 0.8f + k * 0.01f);
            for (int i = 0; i < 8; i++) {
                double a = (k * 0.6 + i * Math.PI / 4);
                sl.sendParticles(EMBER, getX() + Math.cos(a) * 1.1, getY(1.3) + Math.sin(a) * 1.1, getZ() + Math.sin(a) * 0.3, 1, 0, 0, 0, 0);
            }
        }
        if (k == A_STRIKE) {
            arc(sl, 4.2, 170, 1.0f, 1, 3);
            sound(ModSounds.PINKY_SWEEP.get(), 1.2f, 1f);
        }
        // the wave: along the ground, a block and a half a tick
        if (k > A_STRIKE + 2 && k <= A_STRIKE + 8) {
            double from = (k - A_STRIKE - 3) * 1.5, to = from + 1.5;
            Vec3 o = position().add(dashDir.scale(from + 2));
            line(sl, o, dashDir, to - from, 1.6, 0.8f, 1, 1);
            trail(sl, o, dashDir, to - from);
            sl.sendParticles(EMBER, o.x, getY() + 0.3, o.z, 6, 0.4, 0.2, 0.4, 0.02);
        }
        if (k >= ANSWER_T) end();
    }

    /** Thunderstrike (S3), and Ripple: a blur to them, the staff high, slammed down into fire (Wane); Ripple strikes up to three. */
    void thunder(ServerLevel sl, @Nullable LivingEntity t, boolean ripple) {
        int k = actTick;
        if (k < T_DASH) faceAt(t);
        if (k == T_DASH) {
            dashTo(along(t, -1.6), 5);
            sound(ModSounds.PINKY_GLIDE.get(), 1f, 1.25f);
            if (ripple) {
                // whoever else stands near: the next two fires
                for (LivingEntity e : foes(sl, 14).stream().filter(e -> e != t).sorted(Comparator.comparingDouble(this::distanceToSqr)).limit(2).toList())
                    marks.add(e.position());
                while (t != null && marks.size() < 2) marks.add(t.position().add(dashDir.scale(2.5 * (marks.size() + 1))));
            }
        }
        if (k > T_DASH && k < T_DASH + 6) {
            sl.sendParticles(RED, getX(), getY(0.6), getZ(), 6, 0.3, 0.5, 0.3, 0);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 2, 0.2, 0.3, 0.2, 0);
        }
        if (k == T_SLAM - 13) sound(ModSounds.PINKY_DRAW.get(), 1f, 0.95f);
        if (k == T_SLAM) {
            Vec3 at = position().add(dashDir.scale(1.4));
            int n = erupt(sl, at, 2.6, 1.4f, 1, 1);
            for (LivingEntity e : foes(sl, 5)) if (struck.contains(e.getUUID())) PinkyEffects.rite(e, PinkyEffects.WANE, 2);
            shake(sl, 16, 0.5);
            if (n == 0 && t != null) faceAt(t);
        }
        if (ripple) {
            for (int i = 0; i < marks.size(); i++) {
                int at = T_SLAM + 10 * (i + 1);
                Vec3 m = marks.get(i);
                if (k == at - 6) sl.sendParticles(RED, m.x, m.y + 0.1, m.z, 30, 0.9, 0.02, 0.9, 0);
                if (k == at) {
                    struck.clear();
                    erupt(sl, m, 2.2, 1.1f, 1, 1);
                    for (LivingEntity e : foes(sl, 18)) if (struck.contains(e.getUUID())) PinkyEffects.rite(e, PinkyEffects.WANE, 1);
                    shake(sl, 16, 0.35);
                }
            }
        }
        if (k >= (ripple ? RIPPLE_T : THUNDER_T)) end();
    }

    /** Act Not With Impropriety (S4): crouched, the staff high on a diagonal, a red burst close in (Bind, Halt). */
    void impropriety(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k < I_BURST - 2) faceAt(t);
        if (k == 2) sl.sendParticles(RED, getX(), getY(1.0), getZ(), 20, 0.4, 0.6, 0.4, 0);
        if (k == I_BURST) {
            arc(sl, 4.0, 220, 1.0f, 1, 1);
            for (LivingEntity e : foes(sl, 5)) {
                if (!struck.contains(e.getUUID())) continue;
                e.addEffect(new MobEffectInstance(PinkyEffects.BIND, 20 * 6, 0));
                PinkyEffects.rite(e, PinkyEffects.HALT, 2);
            }
            Vec3 c = position().add(dashDir.scale(1.6));
            sl.sendParticles(RED, c.x, getY(1.0), c.z, 60, 1.0, 0.8, 1.0, 0);
            sl.sendParticles(ParticleTypes.FLASH, c.x, getY(1.0), c.z, 1, 0, 0, 0, 0);
            sound(ModSounds.PINKY_SEAL.get(), 1.2f, 1f);
        }
        if (k >= IMPROPRIETY_T) end();
    }

    /** Cut Them Down, Mao (S1/S5): he points, and two hares come out of nowhere at them (Impede on their cut). */
    void cutDown(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        faceAt(t);
        if (k == 4) {
            say(sl, LINE_MAO);
            sound(ModSounds.PINKY_POINT.get(), 1.1f, 1f);
        }
        if (k == 10 && t != null) {
            for (int s : new int[]{-1, 1}) {
                Vec3 side = new Vec3(-dashDir.z * s, 0, dashDir.x * s);
                Vec3 at = t.position().add(side.scale(5)).subtract(dashDir.scale(2));
                MaoHare h = MaoHare.serve(sl, at, this, t, 60, false);
                if (h != null) h.force(MaoHare.DASH);
            }
        }
        if (k >= CUT_DOWN_T) end();
    }

    /** I Ask Again (S7): a whirl, a lunge through them, and crouched with the coat flared: a red blast round him (Halt). */
    void askAgain(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k < AA_LUNGE) faceAt(t);
        if (k == 2 && random.nextInt(2) == 0) say(sl, LINE_ASK_AGAIN);
        if (k == 4) sound(ModSounds.PINKY_SPIN.get(), 0.9f, 0.8f);
        if (k == AA_LUNGE) {
            dashTo(along(t, 1.5), 6);
            sound(ModSounds.PINKY_GLIDE.get(), 1.1f, 1.3f);
        }
        if (k >= AA_LUNGE && k < AA_LUNGE + 7) {
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.6, 0.6, 1.6), this::foe))
                strike(e, 1.2f, 2, 2, dashDir, 0.4);
            sl.sendParticles(RED, getX(), getY(0.6), getZ(), 8, 0.4, 0.4, 0.4, 0);
        }
        if (k == AA_BLAST - 8) {
            faceAt(t);
            struck.clear();
        }
        if (k == AA_BLAST) {
            for (LivingEntity e : foes(sl, 3.8))
                if (strike(e, 1.0f, 1, 1, away(e), 0.8)) PinkyEffects.rite(e, PinkyEffects.HALT, 1);
            sl.sendParticles(EMBER, getX(), getY(0.6), getZ(), 60, 1.8, 0.4, 1.8, 0.05);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(0.6), getZ(), 2, 0.8, 0.2, 0.8, 0);
            sound(ModSounds.PINKY_SEAL.get(), 1.1f, 0.85f);
            shake(sl, 12, 0.4);
        }
        if (k >= ASK_AGAIN_T) end();
    }

    /** Heed Me, Zilu: his hand up; she's back for one round of it. */
    void heed(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        faceAt(t);
        if (k == 4) {
            say(sl, LINE_HEED);
            Zilu z = Zilu.join(sl, this, t, 140, false);
            if (z != null) {
                z.say(sl, Zilu.LINE_HEED);
                z.force(Zilu.DASH);
            }
        }
        if (k >= HEED_T) end();
    }

    /** Deathrite Deluge (S9): a whirl, a spin with the coat fanned, and every Deathrite on them cashed in at once; he heals by them. */
    void deluge(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 2) {
            say(sl, LINE_DELUGE);
            tell(sl, LINE_DELUGE);
        }
        if (k > 10 && k < D_BURST && k % 3 == 0) {
            sl.sendParticles(RED, getX(), getY(0.7), getZ(), 6, 1.4, 0.4, 1.4, 0);
            if (k % 9 == 0) sound(ModSounds.PINKY_SPIN.get(), 0.8f, 0.7f + k * 0.01f);
        }
        if (k == D_BURST - 7) sound(ModSounds.PINKY_DELUGE.get(), 1.4f, 1f);     // (the rites falling, then the blow)
        if (k == D_BURST) {
            int cashed = 0;
            for (LivingEntity e : foes(sl, 9)) {
                int rites = PinkyEffects.rites(e), rup = PinkyEffects.potency(e) + PinkyEffects.count(e);
                float mult = 0.6f + 0.05f * (rites + rup) * 3;
                if (strike(e, Math.min(2.2f, mult), 0, 0, away(e), 0.6)) {
                    cashed += rites;
                    PinkyEffects.clearRites(e);
                    sl.sendParticles(PinkyEffects.SEAL, e.getX(), e.getY(1.0), e.getZ(), 12 + 4 * rites, 0.4, 0.6, 0.4, 0);
                }
            }
            // Infinite Song of Erudition: what he collects mends him
            if (cashed > 0) heal(3f * cashed);
            sl.sendParticles(RED, getX(), getY(0.5), getZ(), 80, 4, 0.3, 4, 0);
            shake(sl, 16, 0.45);
            ProjectMinecraft.LOGGER.info("Pinky: Jia Qiu's Deluge cashed in {} Deathrites", cashed);
        }
        if (k >= DELUGE_T) end();
    }

    /** Answer Me (S11): the Mao line steps out beside him (three hares and Zilu, none of whom can be touched), a red sweep, and on one knee. */
    void answerMe(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k < AM_SWEEP) faceAt(t);
        if (k == 2) {
            // the plain one first; after that he asks what else he's wondered
            int line = askedOnce ? ANSWER_ME_POOL[random.nextInt(ANSWER_ME_POOL.length)] : LINE_ANSWER_ME;
            askedOnce = true;
            say(sl, line);
            tell(sl, line);
        }
        if (k == 8 && t != null) {
            for (int i = 0; i < 3; i++) {
                double a = Math.toRadians(-50 + 50 * i);
                Vec3 d = new Vec3(dashDir.x * Math.cos(a) - dashDir.z * Math.sin(a), 0, dashDir.x * Math.sin(a) + dashDir.z * Math.cos(a));
                MaoHare.serve(sl, position().add(d.scale(2.5)), this, t, 110, true);
            }
            Zilu z = Zilu.join(sl, this, t, 110, true);
            if (z != null) z.force(Zilu.DASH);
        }
        if (k == AM_SWEEP) {
            arc(sl, 4.6, 200, 0.8f, 1, 2);
            sound(ModSounds.PINKY_SWEEP.get(), 1.3f, 0.95f);
        }
        if (k == AM_SWEEP + 14) {
            sl.sendParticles(GOLD, getX(), getY() + 0.1, getZ(), 40, 2.5, 0.02, 2.5, 0);
            sound(ModSounds.PINKY_PLANT.get(), 1f, 1f);
        }
        if (k >= ANSWER_ME_T) end();
    }

    /** Like a Roaring Storm (S8): a hand raised, a giant red sweep, and the Mao Branch on everyone but the one he's at. */
    void roaring(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k < R_SWEEP) faceAt(t);
        if (k == 2) say(sl, LINE_ROARING);
        if (k == R_SWEEP) {
            arc(sl, 5.2, 230, 1.0f, 1, 2);
            sound(ModSounds.PINKY_SWEEP.get(), 1.5f, 0.8f);
            shake(sl, 12, 0.3);
        }
        if (k == R_SWEEP + 4) {
            List<LivingEntity> others = foes(sl, 18).stream().filter(e -> e != t).limit(4).toList();
            List<LivingEntity> at = others.isEmpty() && t != null ? List.of(t, t) : others;
            for (LivingEntity e : at) {
                Vec3 off = new Vec3(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5).normalize().scale(5);
                MaoHare h = MaoHare.serve(sl, e.position().add(off), this, e, 70, false);
                if (h != null) h.force(MaoHare.DASH);
            }
        }
        if (k >= ROARING_T) end();
    }

    /** Tiangang Star - Form (S10): arms open, the staff high, a slam that floods fire forward, a spin, a leap, and the last slam. */
    void form(ServerLevel sl, @Nullable LivingEntity t) {
        int k = actTick;
        if (k == 2) {
            say(sl, LINE_FORM);
            tell(sl, LINE_FORM);
            sound(ModSounds.PINKY_FORM.get(), 1.3f, 1f);
        }
        if (k < F_SLAM - 4) faceAt(t);
        if (k == F_LEAP - 4) say(sl, LINE_FORM_GO);
        if (k == F_SLAM - 13) sound(ModSounds.PINKY_DRAW.get(), 1.2f, 0.8f);
        // the fire wave: three blocks wide, out ten, a block and a half a tick
        if (k >= F_SLAM && k < F_SLAM + 8) {
            double from = (k - F_SLAM) * 1.4;
            Vec3 o = position().add(dashDir.scale(from + 1));
            line(sl, o, dashDir, 1.4, 3.2, 1.5f, 3, 3);
            sl.sendParticles(ParticleTypes.FLAME, o.x, getY() + 0.4, o.z, 18, 1.2, 0.4, 1.2, 0.05);
            sl.sendParticles(EMBER, o.x, getY() + 1.0, o.z, 14, 1.2, 0.8, 1.2, 0);
            if (k % 2 == 0) sl.playSound(null, o.x, o.y, o.z, ModSounds.PINKY_FIRE_WAVE.get(), SoundSource.HOSTILE, 1f, 0.9f);
            if (k == F_SLAM) shake(sl, 20, 0.6);
        }
        if (k > F_SLAM + 10 && k < F_LEAP && k % 5 == 0) {
            sl.sendParticles(RED, getX(), getY(0.6), getZ(), 10, 1.2, 0.3, 1.2, 0);
            sound(ModSounds.PINKY_SPIN.get(), 0.8f, 0.9f);
        }
        if (k == F_LEAP) {
            struck.clear();
            faceAt(t);
            Vec3 dest = along(t, -1.2);
            dashTo(dest, 14);
            setDeltaMovement(getDeltaMovement().add(0, 0.9, 0));
            sound(ModSounds.PINKY_GLIDE.get(), 1.1f, 0.85f);
        }
        if (k == F_SLAM2) {
            Vec3 at = position().add(dashDir.scale(1.2));
            erupt(sl, at, 3.2, 1.3f, 2, 2);
            for (int i = 0; i < 16; i++) sl.sendParticles(RED, at.x, getY() + i * 0.3, at.z, 2, 0.08, 0.1, 0.08, 0);
            shake(sl, 20, 0.7);
        }
        if (k >= FORM_T) end();
    }

    // ------------------------------------------------------------------ the yield

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (act == Act.YIELD || yielded || PinkyEffects.pinky(src.getEntity())) return false;
        Entity by = src.getEntity();
        if (by instanceof LivingEntity le && !fighting) {
            setTarget(le);
            fight();
        }
        if (sliver) amount *= SLIVER;
        float before = hp();
        boolean ok = super.hurt(src, amount);
        if (ok && by instanceof LivingEntity le) dealt.merge(le.getUUID(), amount, Float::sum);
        if (ok && sliver && before > SLIVER_UNTIL && hp() <= SLIVER_UNTIL && level() instanceof ServerLevel sl) {
            // A Sliver of Anticipation ends: so they meant it
            sliver = false;
            say(sl, LINE_SLIVER);
            sl.sendParticles(RED, getX(), getY(1.0), getZ(), 40, 0.6, 0.8, 0.6, 0);
            ProjectMinecraft.LOGGER.info("Pinky: Jia Qiu stops holding back");
        }
        return ok;
    }

    @Override
    public boolean killedEntity(ServerLevel sl, LivingEntity dead) {
        if (dead instanceof Player) say(sl, LINE_KILL);
        return super.killedEntity(sl, dead);
    }

    /** He never drops: at half his health the answer has satisfied him, and he yields. */
    @Override
    protected void actuallyHurt(DamageSource src, float amount) {
        super.actuallyHurt(src, amount);
        if (level().isClientSide || act == Act.YIELD || yielded) return;
        if (!phaseTwo && getHealth() <= getMaxHealth() * PHASE_TWO) {
            // no blow skips the second half of the lesson: held at 55% until it's begun
            setHealth(Math.max(getHealth(), getMaxHealth() * (YIELD_AT + 0.05f)));
            phaseTwo((ServerLevel) level());
            return;
        }
        if (getHealth() <= getMaxHealth() * YIELD_AT) {
            setHealth(getMaxHealth() * YIELD_AT);
            startYield((ServerLevel) level());
        }
    }

    /** (Commands: he yields to them now.) False with none near to beat. */
    static boolean win(ServerPlayer p) {
        JiaQiu q = p.serverLevel().getEntitiesOfClass(JiaQiu.class, p.getBoundingBox().inflate(64), JiaQiu::isAlive).stream().findFirst().orElse(null);
        if (q == null || q.yielded || q.act == Act.YIELD) return false;
        q.dealt.merge(p.getUUID(), q.getHealth(), Float::sum);
        q.startYield(p.serverLevel());
        return true;
    }

    /** What he leaves has been left. */
    boolean rewarded;

    void startYield(ServerLevel sl) {
        yielded = true;
        if (getHealth() > getMaxHealth() * YIELD_AT) setHealth(getMaxHealth() * YIELD_AT);
        begin(Act.YIELD, YIELD);
        setInvulnerable(true);
        bar.setVisible(false);
        setTarget(null);
        say(sl, LINE_YIELD);
        tell(sl, LINE_YIELD);
        for (Zilu z : sl.getEntitiesOfClass(Zilu.class, getBoundingBox().inflate(40), z -> getUUID().equals(z.master))) z.leave(false);
        for (MaoHare h : sl.getEntitiesOfClass(MaoHare.class, getBoundingBox().inflate(40), h -> getUUID().equals(h.master))) h.vanish();
        ProjectMinecraft.LOGGER.info("Pinky: Jia Qiu yields");
    }

    /** The staff planted, his word, what he leaves them, and then he walks off into the crowd (smoke). */
    void yieldScene(ServerLevel sl) {
        int k = actTick;
        getNavigation().stop();
        if (k == 10) sound(ModSounds.PINKY_PLANT.get(), 1.1f, 0.9f);
        if (k == 40) rewards(sl);
        if (k == 64) {
            dashTo(position().subtract(dashDir.scale(3)), 30);
        }
        if (k >= YIELD_T) leave(sl, -1);
    }

    /** Gone, the way he came. */
    void leave(ServerLevel sl, int line) {
        if (line >= 0) say(sl, line);
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 30, 0.4, 0.9, 0.4, 0.03);
        sl.sendParticles(RED, getX(), getY() + 1, getZ(), 20, 0.4, 0.9, 0.4, 0);
        sound(ModSounds.PINKY_SMOKE.get(), 1f, 0.85f);
        bar.setVisible(false);
        for (Zilu z : sl.getEntitiesOfClass(Zilu.class, getBoundingBox().inflate(40), z -> getUUID().equals(z.master))) z.vanish();
        discard();
    }

    /**
     * What he leaves: to whoever did the most the first time, his staff and the Jin Gang Bolus; Unanswered Questions each time (to
     * call him again). Everyone who fought him (the co-op rule) has their answer heard: the Pinky is done hunting them.
     */
    void rewards(ServerLevel sl) {
        ServerPlayer best = null;
        float most = 0;
        for (var en : dealt.entrySet())
            if (sl.getServer().getPlayerList().getPlayer(en.getKey()) instanceof ServerPlayer p && en.getValue() > most) {
                most = en.getValue();
                best = p;
            }
        List<ServerPlayer> earned = new ArrayList<>(com.slop.projectminecraft.identity.Identity.helpers(sl, dealt, best, this));
        if (best != null) earned.add(0, best);
        Vec3 at = position().add(dashDir.scale(1.2)).add(0, 0.5, 0);
        rewarded = true;
        if (best != null && !PinkyData.geared(best)) {
            PinkyData.edit(best, t -> t.putBoolean("geared", true));
            drop(sl, at, new ItemStack(Pinky.TIANGANG_STAFF.get()), best);
            drop(sl, at, new ItemStack(Pinky.JIN_GANG_BOLUS.get()), best);
        }
        drop(sl, at, new ItemStack(Pinky.UNANSWERED_QUESTION.get(), 2 + random.nextInt(2)), best);
        for (ServerPlayer p : earned) {
            JinGang.add(p, "yong", 20, "Jia Qiu's yield");
            if (PinkyData.beaten(p)) com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "pinky/again");
            PinkyData.setBeaten(p, true);
            p.sendSystemMessage(Component.translatable("msg.projectminecraft.pinky.yielded").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
        // the Identity: its Threads, its card for everyone who fought him (the first time), and the Mirror shows them the world it's from
        drop(sl, at, new ItemStack(Pinky.PINKY_THREAD.get(), 3), best);
        int id = com.slop.projectminecraft.identity.Identity.PINKY;
        for (ServerPlayer p : earned) {
            if ((com.slop.projectminecraft.identity.Identity.extracted(p) & (1 << id)) == 0 && !p.getInventory().contains(new ItemStack(Pinky.PINKY_CARD.get())))
                drop(sl, at, new ItemStack(Pinky.PINKY_CARD.get()), p);
            com.slop.projectminecraft.identity.Identity.firstVision(p, id);
        }
        Residence.yielded(sl.getServer());
        ProjectMinecraft.LOGGER.info("Pinky: Jia Qiu yields to {}; {} heard", best == null ? "nobody" : best.getName().getString(), earned.size());
    }

    void drop(ServerLevel sl, Vec3 at, ItemStack s, @Nullable ServerPlayer to) {
        ItemEntity it = new ItemEntity(sl, at.x, at.y, at.z, s);
        if (to != null) it.setTarget(to.getUUID());
        it.setDefaultPickUpDelay();
        sl.addFreshEntity(it);
    }

    // ------------------------------------------------------------------ the bar, saving

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        bar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bar.removePlayer(p);
    }

    @Override
    public void remove(RemovalReason why) {
        bar.removeAllPlayers();
        super.remove(why);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Fighting", fighting);
        tag.putBoolean("PhaseTwo", phaseTwo);
        tag.putBoolean("Sliver", sliver);
        tag.putBoolean("Hunt", hunt);
        tag.putBoolean("Yielded", yielded);
        tag.putBoolean("Rewarded", rewarded);
        com.slop.projectminecraft.identity.Identity.saveDealt(tag, dealt);
        if (zilu != null) tag.putUUID("Zilu", zilu);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        phaseTwo = tag.getBoolean("PhaseTwo");
        sliver = !tag.contains("Sliver") || tag.getBoolean("Sliver");
        hunt = tag.getBoolean("Hunt");
        yielded = tag.getBoolean("Yielded");
        rewarded = tag.getBoolean("Rewarded");
        com.slop.projectminecraft.identity.Identity.loadDealt(tag, dealt);
        if (tag.hasUUID("Zilu")) zilu = tag.getUUID("Zilu");
        act = Act.IDLE;
        setInvulnerable(false);
        if (yielded) {
            // saved mid-yield: his word's given; he simply goes (what he leaves first, if he hadn't yet)
            act = Act.YIELD;
            actTick = rewarded ? YIELD_T - 1 : 0;
            setInvulnerable(true);
        } else if (tag.getBoolean("Fighting")) {
            fighting = true;
            bar.setVisible(true);
        }
    }
}
