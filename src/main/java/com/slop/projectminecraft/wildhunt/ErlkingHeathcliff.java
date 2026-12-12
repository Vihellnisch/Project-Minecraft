package com.slop.projectminecraft.wildhunt;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.Bleed;
import com.slop.projectminecraft.abno.siltcurrent.SiltEffects;
import com.slop.projectminecraft.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Erlking Heathcliff (1.4), the hunt's master, from his Limbus boss kit (_ref/erlking: enemies 8172 on foot, 8173 mounted).
 * <ul>
 * <li><b>Phase 1, on foot.</b> Fused Blade of Ruined Mirror Worlds (a slash, Sinking); Smackdown (overhead, Sinking and
 * Bleed); Resolving Grudges (the coffin pulled round and held up as a shield); Glass Shard of Wailing Sorrow (a lunging
 * thrust from behind the coffin); Withstand (the coffin up as a shield, a counter if it holds); The Nightmarish Vengeance,
 * Returned (an impact frame; the sword driven into the ground, a thorn blade bursting up under you; he leaps with the coffin
 * and slams it down: Sinking and Paralysis).</li>
 * <li><b>75%: Continuing Revenge.</b> He sheds half his ailments and calls Dullahan. <b>Phase 2, mounted:</b> Ride for Death,
 * Dullahan (charges, trampling); Greatsword Rend (a slash in passing); Hollow Coffin Mace (the coffin whirled round on its
 * chain); Heed My Call, Wuthering Heights (a ghost rider of the hunt); You'll Get Shoved In This Coffin Too (he and his
 * ghosts grow stronger).</li>
 * <li><b>35%</b>, again Continuing Revenge: Sorrow and Lament In The Erlking's Wake (the coffin whirled, four charging slashes,
 * impact frames, a last blow), and <b>Every Heathcliff Must Die...</b>: a long telegraphed execution at the Heathcliff he
 * hunts. Stand between them or right by him (it hits you instead, hard), or break his stance with enough damage; if it lands, Heathcliff
 * dies and the hunt is lost.</li>
 * </ul>
 * His blows and Dullahan don't hurt his ghosts or Heathcliff (save the execution). Health and damage from the config.
 */
public class ErlkingHeathcliff extends Monster {
    /** His pose, for the renderer; ACT counts ticks into it. */
    public static final byte P_IDLE = 0, P_READY = 1, P_SLASH = 2, P_OVERHEAD = 3, P_COFFIN = 4, P_THRUST = 5, P_GUARD = 6,
            P_VENGEANCE = 7, P_SUMMON = 8, P_MACE = 9, P_ULT = 10, P_EXEC = 11, P_ROAR = 12, P_STAGGER = 13;
    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(ErlkingHeathcliff.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(ErlkingHeathcliff.class, EntityDataSerializers.INT);
    /** Where the coffin is when it's off him in the world (over a victim, hanging on its chain), and how: COFFIN_* below. */
    private static final EntityDataAccessor<Vector3f> DATA_COFFIN_AT = SynchedEntityData.defineId(ErlkingHeathcliff.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Byte> DATA_COFFIN = SynchedEntityData.defineId(ErlkingHeathcliff.class, EntityDataSerializers.BYTE);
    /** The coffin: carried (the pose places it), flying out on its chain, stood over someone it has shut inside, hanging on its chain in front of him. */
    public static final byte COFFIN_CARRIED = 0, COFFIN_FLYING = 1, COFFIN_SHUT = 2, COFFIN_HANGING = 3, COFFIN_BENT = 4;
    /** The greatsword: in his hand, driven into the ground (Vengeance) or dropped (staggered); where, while it's out of his hand. */
    private static final EntityDataAccessor<Byte> DATA_SWORD = SynchedEntityData.defineId(ErlkingHeathcliff.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Vector3f> DATA_SWORD_AT = SynchedEntityData.defineId(ErlkingHeathcliff.class, EntityDataSerializers.VECTOR3);
    public static final byte SWORD_HELD = 0, SWORD_PLANTED = 1, SWORD_DROPPED = 2;

    /** Lengths (ticks) and when they land. */
    public static final int SLASH = 10, SLASH_HIT = 4, OVERHEAD = 14, OVERHEAD_HIT = 7, COFFIN = 30, THRUST = 18, THRUST_HIT = 9, GUARD = 40,
            VENGEANCE = 96, V_AIM = 3, V_THORN = 16, V_LEAP = 30, V_SLAM = 46, V_YANK = 64, V_FREE = 70, V_HOP = 72, V_LAND = 80, V_GRAB = 86,
            SUMMON = 22, MACE = 30, ULT = 170, U_FLING = 40, U_SHUT = 48, U_YANK = 60, U_HANG = 72, ULT_FLASH = 132, U_LAST = 140, U_FREE = 148,
            EXEC = 190, EXEC_SHUT = 12, EXEC_RAISE = 156, EXEC_HIT = 172,
            ROAR = 30, STAGGER = 60, S_FALL = 4, S_RISE = 44, S_GRAB = 52;
    /** Sorrow and Lament: his three swings at the coffin on Dullahan's neck (the fourth, the hardest, at U_LAST). */
    public static final int[] U_CUTS = {86, 100, 114};
    /** How much the players must deal to the coffin to break Heathcliff out of it (Every Heathcliff Must Die...). */
    static final float EXEC_COFFIN_HP = 48;
    enum Act { NONE, FUSED, SMACKDOWN, GRUDGES, GLASS, WITHSTAND, VENGEANCE, REVENGE, MOUNTED, REND, MACE, CALL, SHOVED, ULT, EXEC, STAGGER, DESOLATION }
    public static final int EVADE = 20, DESOLATE = 70, D_RIDE = 30;

    private final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.translatable("entity.projectminecraft.erlking_heathcliff"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10));
    /** The coffin Heathcliff is shut in (Every Heathcliff Must Die...): what's left of it. */
    private final ServerBossEvent coffinBar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.translatable("message.projectminecraft.erlking.coffin_bar"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
    /** Vengeance's leap: from where (the sword stays planted before it) to where he lands. */
    @Nullable Vec3 leapFrom, leapTo;
    /** Knocked off Dullahan by a stagger: he calls it back when he's up. */
    boolean thrown;
    float coffinTaken;
    Act act = Act.NONE;
    int actTick, wait = 30, phase = 1, charges, chargeGap, recent, recentAt;
    int vengeanceCd = 160, guardCd = 0, glassCd = 0, grudgesCd = 0, maceCd = 0, callCd = 120, shovedCd = 260, ultCd = 0, execCd = 0;
    boolean ultDone;
    @Nullable Vec3 strikeAt;
    @Nullable LivingEntity mark;
    final Set<Integer> hit = new HashSet<>();
    // ---- Explosive Emotions (the wiki's 6-44 phases): Gloom from the start, Envy below 75%, Wrath below 35%
    byte emotion = WildHuntGhost.NONE;
    /** Offense and Defense Level stacks gained when hit (they count from the next "turn": every 5 s), each 4% a stack. */
    int offense, defense, gainedOff, gainedDef, bereaved, gloomAt = -1, wrathTurn = -1, desolationLeft, desolationCd;
    boolean attackUp, focusHeath, wrathStaggerDue;
    /** The hunt's ghosts he called this phase (Spreading Emotions watches them). */
    final List<WildHuntGhost> summons = new ArrayList<>();
    /** Whoever the coffin has shut inside. */
    @Nullable LivingEntity shut;
    int lastMounted = -1;
    /** His ghosts (the rider): they crumble after {@link #GHOST_LIFE} ticks. */
    final List<Mob> raised = new ArrayList<>();
    static final int GHOST_LIFE = 600;
    /** (Client) the action's own clock, as Heathcliff's swing. */
    private int clientAct = -1;
    private byte clientPose = -1;

    public ErlkingHeathcliff(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 150;
        addTag(WildHuntEvent.HUNTER_TAG);
        coffinBar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 360).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ARMOR, 10)
                .add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_POSE, P_IDLE).define(DATA_ACT, 0).define(DATA_COFFIN_AT, new Vector3f()).define(DATA_COFFIN, COFFIN_CARRIED)
                .define(DATA_SWORD, SWORD_HELD).define(DATA_SWORD_AT, new Vector3f());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    // ------------------------------------------------------------------ synced state

    public byte bodyPose() {
        return entityData.get(DATA_POSE);
    }

    void setPose(byte p) {
        entityData.set(DATA_POSE, p);
        entityData.set(DATA_ACT, 0);
    }

    /** (Tours: freeze a pose at a tick for a still.) */
    public void pose(byte p, int tick) {
        entityData.set(DATA_POSE, p);
        entityData.set(DATA_ACT, tick);
    }

    /** Ticks into his pose for drawing it (the client's own count while it runs). */
    public int drawnAct() {
        return clientAct >= 0 ? clientAct : entityData.get(DATA_ACT);
    }

    public byte coffinMode() {
        return entityData.get(DATA_COFFIN);
    }

    /** The coffin's foot in the world, while it's off him. */
    public Vec3 coffinAt() {
        Vector3f v = entityData.get(DATA_COFFIN_AT);
        return new Vec3(v.x, v.y, v.z);
    }

    void coffin(byte mode, Vec3 at) {
        entityData.set(DATA_COFFIN, mode);
        entityData.set(DATA_COFFIN_AT, new Vector3f((float) at.x, (float) at.y, (float) at.z));
    }

    /** (Tours: the coffin out in the world for a still.) */
    public void coffinStill(byte mode, Vec3 at) {
        coffin(mode, at);
    }

    public byte swordMode() {
        return entityData.get(DATA_SWORD);
    }

    /** Where the sword is while it's out of his hand (its grip's foot on the ground). */
    public Vec3 swordAt() {
        Vector3f v = entityData.get(DATA_SWORD_AT);
        return new Vec3(v.x, v.y, v.z);
    }

    void sword(byte mode, Vec3 at) {
        entityData.set(DATA_SWORD, mode);
        entityData.set(DATA_SWORD_AT, new Vector3f((float) at.x, (float) at.y, (float) at.z));
    }

    /** (Tours: the sword out of his hand for a still.) */
    public void swordStill(byte mode, Vec3 at) {
        sword(mode, at);
    }

    /**
     * Where he is during The Nightmarish Vengeance, Returned: the leap ({@code from} to {@code land}, high), stood behind the
     * coffin, the hop back to his sword, and back where he started (tours drive a still copy of him with it too).
     */
    public static Vec3 vengeancePos(int k, Vec3 from, Vec3 land) {
        if (k >= V_LEAP && k < V_SLAM) {
            double u = (k - V_LEAP) / (double) (V_SLAM - V_LEAP);
            return from.lerp(land, u).add(0, Math.sin(u * Math.PI) * 3.2, 0);
        }
        if (k >= V_SLAM && k < V_HOP) return land;
        if (k >= V_HOP && k < V_LAND) {
            double u = (k - V_HOP) / (double) (V_LAND - V_HOP);
            return land.lerp(from, u).add(0, Math.sin(u * Math.PI) * 0.9, 0);
        }
        return from;
    }

    /** Where the coffin stands on Dullahan's neck stump (Sorrow and Lament), its foot (gen_dullahan: stump at 43.5 px, 28 forward). */
    public static Vec3 neckSpot(Vec3 horse, float yaw) {
        return horse.add(Vec3.directionFromRotation(0, yaw).scale(1.75)).add(0, 2.72, 0);
    }

    public boolean mounted() {
        return getVehicle() instanceof Dullahan;
    }

    /** (Tours: start one of his moves now; his own choice of the others is held off.) */
    public void tourForce(String move) {
        if (!(level() instanceof ServerLevel level)) return;
        vengeanceCd = guardCd = glassCd = grudgesCd = maceCd = callCd = shovedCd = ultCd = execCd = desolationCd = 100000;
        switch (move) {
            case "vengeance" -> {
                begin(Act.VENGEANCE);
                setPose(P_VENGEANCE);
            }
            case "grudges" -> {
                begin(Act.GRUDGES);
                setPose(P_COFFIN);
            }
            case "glass" -> {
                begin(Act.GLASS);
                setPose(P_THRUST);
            }
            case "withstand" -> {
                begin(Act.WITHSTAND);
                setPose(P_GUARD);
            }
            case "stagger" -> stagger(level);
            case "mount" -> {
                phase = 2;
                mount(level);
            }
            case "mace" -> {
                begin(Act.MACE);
                setPose(P_READY);
            }
            case "ult" -> {
                begin(Act.ULT);
                setPose(P_ULT);
            }
            case "exec" -> {
                begin(Act.EXEC);
                setPose(P_READY);
            }
            default -> {}
        }
    }

    /** (Tours: what he's doing.) */
    public String debugAct() {
        return act.name() + "/p" + phase;
    }

    // ------------------------------------------------------------------ damage

    float damage(float base) {
        float k = Config.WILD_HUNT_DAMAGE.get().floatValue() * (hasEffect(MobEffects.DAMAGE_BOOST) ? 1.25f : 1f) * (1 + 0.04f * offense);
        // Antagonism: harder against those holding up better than he is
        LivingEntity t = getTarget();
        if (t != null && t.getHealth() / t.getMaxHealth() > getHealth() / getMaxHealth()) k *= 1.2f;
        if (attackUp) k *= 1.2f;
        return base * k;
    }

    /** Whom his blows can land on: anyone but himself, his horse and his ghosts (Heathcliff too, Self-loathing; not while he's down). */
    boolean foe(LivingEntity e) {
        return e != this && e.isAlive() && !(e instanceof Dullahan) && !(e instanceof HeathcliffNpc h && h.downed()) && !e.getTags().contains(WildHuntEvent.HUNTER_TAG)
                && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    static void bleed(LivingEntity e, int n) {
        if (n > 0) Bleed.add(e, (n + 1) / 2, Bleed.MAX, 300);
    }

    void strike(LivingEntity e, float base, int sinking, int laceration, Vec3 push) {
        if (!foe(e)) return;
        if (e.hurt(damageSources().mobAttack(this), damage(base))) {
            SiltEffects.sink(e, sinking, this);
            bleed(e, laceration);
            attackUp = false;
            e.push(push.x, push.y, push.z);
            e.hurtMarked = true;
        }
    }

    /** Dullahan ran someone down. */
    void trample(LivingEntity e, Vec3 dir) {
        strike(e, 9, 2, 0, dir.scale(1.4).add(0, 0.55, 0));
        level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.2f, 0.7f);
    }

    /** Everyone in an arc in front (radius r, half-angle by cos), once each. */
    List<LivingEntity> arc(ServerLevel level, double r, double cos) {
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 1.5, r), this::foe)) {
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            if (to.length() > r + 0.4 || to.lengthSqr() > 0.25 && to.normalize().dot(f) < cos) continue;
            out.add(e);
        }
        return out;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        Entity by = src.getEntity();
        if (by instanceof Dullahan || by != null && by != this && by.getTags().contains(WildHuntEvent.HUNTER_TAG)) return false;
        if (src.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || src.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)) return false;
        if (act == Act.REVENGE) return false;   // the pattern changing: nothing gets through
        if (!level().isClientSide) {
            // Withstand: a backstep; for that moment nothing touches him
            if (act == Act.WITHSTAND && actTick < EVADE) {
                if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1, getZ(), 4, 0.3, 0.5, 0.3, 0.02);
                level().playSound(null, getX(), getY() + 1, getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.HOSTILE, 0.9f, 1.3f);
                return false;
            }
            if (shielded(by)) {
                level().playSound(null, getX(), getY() + 1, getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.0f, 0.6f);
                return false;
            }
            amount *= 1 + 0.04f * defense + (bereaved > 0 ? 0.25f : 0);
            if (act == Act.STAGGER) amount *= 1.3f;
        }
        boolean landed = super.hurt(src, amount);
        if (landed && !level().isClientSide) {
            // Explosive Emotions: what striking him does (only blows that land)
            if (by instanceof LivingEntity att && !(by instanceof HeathcliffNpc) && att != this) {
                if (emotion == WildHuntGhost.GLOOM) SiltEffects.sink(att, 1, this);
                if (emotion == WildHuntGhost.ENVY) Bleed.add(att, 1, Bleed.MAX, 200);
                if (emotion != WildHuntGhost.NONE && gainedOff < 9) gainedOff++;
                if ((emotion == WildHuntGhost.ENVY || emotion == WildHuntGhost.WRATH) && gainedDef < 9) gainedDef++;
            }
            if (tickCount - recentAt > 40) recent = 0;
            recent++;
            recentAt = tickCount;
        }
        return landed;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    // ------------------------------------------------------------------ the fight

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        byte p = bodyPose();
        int a = entityData.get(DATA_ACT);
        if (p != clientPose) {
            clientPose = p;
            clientAct = a;
        } else if (p == P_IDLE || p == P_READY) clientAct = -1;
        else if (clientAct < 0 || Math.abs(clientAct + 1 - a) > 2) clientAct = a;
        else clientAct = Math.min(clientAct + 1, 400);
    }

    @Override
    public void rideTick() {
        super.rideTick();
        if (getVehicle() instanceof Dullahan d) {
            yBodyRot = d.getYRot();
            yBodyRotO = d.yRotO;
        }
    }

    @Override
    protected void customServerAiStep() {
        ServerLevel level = (ServerLevel) level();
        LivingEntity t = pickTarget(level);
        setTarget(t);
        bar.setProgress(getHealth() / getMaxHealth());
        vengeanceCd--; guardCd--; glassCd--; grudgesCd--; maceCd--; callCd--; shovedCd--; ultCd--; execCd--;
        if (bodyPose() > P_READY) entityData.set(DATA_ACT, Math.min(400, entityData.get(DATA_ACT) + 1));
        actTick++;
        raised.removeIf(m -> {
            if (!m.isAlive()) return true;
            if (m.tickCount < GHOST_LIFE) return false;
            level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY() + 1, m.getZ(), 12, 0.3, 0.6, 0.3, 0.03);
            if (m.getVehicle() != null) m.getVehicle().discard();
            m.discard();
            return true;
        });
        if (t != null && act != Act.EXEC) getLookControl().setLookAt(t, 30, 30);
        // a "turn" every 5 s: the stacks gained when struck count from the next
        if (tickCount % 100 == 0) {
            offense = gainedOff;
            defense = gainedDef;
            gainedOff = gainedDef = 0;
        }
        if (bereaved > 0) bereaved--;
        desolationCd--;
        if (gloomAt > 0 && --gloomAt == 0) {
            setEmotion(level, WildHuntGhost.GLOOM);
            summon(level, true, new byte[][]{{WildHuntGhost.HENCHMAN, 0}, {WildHuntGhost.HENCHMAN, 0}, {WildHuntGhost.JOSEPHINE, WildHuntGhost.GLOOM}});
        }
        // Wrath's third turn: four enraged henchmen, the Desolation, and he staggers after
        if (wrathTurn > 0 && --wrathTurn == 0 && act != Act.EXEC && act != Act.ULT && act != Act.STAGGER && act != Act.REVENGE) {
            clearSummons(level);
            summon(level, false, new byte[][]{{WildHuntGhost.HENCHMAN, 0}, {WildHuntGhost.HENCHMAN, 0}, {WildHuntGhost.HENCHMAN, 0}, {WildHuntGhost.HENCHMAN, 0}});
            for (WildHuntGhost g : summons) g.enraged = true;
            begin(Act.DESOLATION);
            setPose(P_SUMMON);
            desolationLeft = 1;
            wrathStaggerDue = true;
            say(level, "desolation");
            wrathTurn = -1;
        } else if (wrathTurn == 0) wrathTurn = 1;   // (held until he's free)
        spreading(level);
        if (emotion != WildHuntGhost.NONE && tickCount % 5 == 0) {
            Vector3f c = emotion == WildHuntGhost.GLOOM ? new Vector3f(0.3f, 0.4f, 0.75f) : emotion == WildHuntGhost.ENVY ? new Vector3f(0.3f, 0.7f, 0.3f) : new Vector3f(0.85f, 0.15f, 0.1f);
            level.sendParticles(new DustParticleOptions(c, 1.0f), getX(), getY() + 1.2, getZ(), 2, 0.4, 0.7, 0.4, 0);
        }
        // Continuing Revenge: new patterns at 75% and 35%
        float hp = getHealth() / getMaxHealth();
        if (act != Act.REVENGE && act != Act.EXEC && (phase == 1 && hp <= 0.75f || phase == 2 && hp <= 0.35f)) {
            begin(Act.REVENGE);
            setPose(P_ROAR);
            say(level, phase == 1 ? "revenge" : "revenge2");
        }
        switch (act) {
            case FUSED -> fused(level, t);
            case SMACKDOWN -> smackdown(level, t);
            case GRUDGES -> grudges(level, t);
            case GLASS -> glass(level, t);
            case WITHSTAND -> withstand(level, t);
            case VENGEANCE -> vengeance(level, t);
            case REVENGE -> revenge(level);
            case MOUNTED -> riding(level, t);
            case REND -> rend(level, t);
            case MACE -> mace(level, t);
            case CALL -> call(level, t);
            case SHOVED -> shoved(level);
            case ULT -> ult(level, t);
            case EXEC -> exec(level);
            case DESOLATION -> desolation(level, t);
            case STAGGER -> {
                if (actTick % 6 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.6, getZ(), 6, 0.3, 0.1, 0.3, 0.05);
                if (actTick == S_FALL) level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.6f, 1.6f);
                if (actTick == S_GRAB) {
                    sword(SWORD_HELD, position());
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.HOSTILE, 1.0f, 0.6f);
                }
                if (actTick >= STAGGER) {
                    if (thrown && phase >= 2) {
                        thrown = false;
                        mount(level);
                    } else done(10);
                }
            }
            default -> choose(level, t);
        }
    }

    /** Self-loathing: each of his attacks is meant for you or for Heathcliff (focusHeath, chosen as each begins). */
    @Nullable
    LivingEntity pickTarget(ServerLevel level) {
        LivingEntity best = null, heath = null;
        double bd = 48 * 48;
        for (ServerPlayer p : level.players()) {
            if (!foe(p)) continue;
            double d = distanceToSqr(p);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        for (HeathcliffNpc h : level.getEntitiesOfClass(HeathcliffNpc.class, getBoundingBox().inflate(40), this::foe)) heath = h;
        if (focusHeath && heath != null && act != Act.EXEC) return heath;
        return best != null ? best : heath;
    }

    /** Staggered: he drops his sword and falls to his knees under the coffin (thrown off Dullahan first if he's riding). */
    void stagger(ServerLevel level) {
        boolean riding = mounted();
        thrown |= riding;
        if (riding) {
            stopRiding();
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 16, 0.5, 0.6, 0.5, 0.03);
        }
        begin(Act.STAGGER);
        setPose(P_STAGGER);
        say(level, "staggered");
        sword(SWORD_DROPPED, position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.3)));
    }

    void begin(Act a) {
        if (a != Act.MOUNTED && a != Act.REVENGE && a != Act.STAGGER && a != Act.EXEC) focusHeath = random.nextFloat() < 0.35f;
        act = a;
        actTick = 0;
        hit.clear();
        getNavigation().stop();
        tidy();
    }

    /** A move cut off (or over): no leap left hanging, the sword back in hand, the coffin back on him, whoever's in it out. */
    void tidy() {
        setNoGravity(false);
        leapFrom = leapTo = null;
        if (swordMode() != SWORD_HELD) sword(SWORD_HELD, position());
        freeTrapped();
        if (coffinMode() != COFFIN_CARRIED) coffin(COFFIN_CARRIED, position());
        shut = null;
    }

    /** Heathcliff out of the coffin (if it held him), its bar gone. */
    void freeTrapped() {
        if (shut instanceof HeathcliffNpc h) h.untrap();
        coffinBar.setVisible(false);
    }

    void done(int rest) {
        tidy();
        act = mounted() ? Act.MOUNTED : Act.NONE;
        actTick = 0;
        wait = rest;
        setPose(getTarget() != null ? P_READY : P_IDLE);
    }

    void face(@Nullable LivingEntity t) {
        if (t == null) return;
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return;
        setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    void lunge(@Nullable LivingEntity t, double keep, double k) {
        if (t == null) return;
        Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return;
        double go = Mth.clamp(d.length() - keep, 0, 4) * k;
        d = d.normalize();
        setDeltaMovement(d.x * go, 0.08, d.z * go);
    }

    void choose(ServerLevel level, @Nullable LivingEntity t) {
        if (mounted()) {
            begin(Act.MOUNTED);
            return;
        }
        if (bodyPose() != P_READY && bodyPose() != P_IDLE) setPose(t != null ? P_READY : P_IDLE);
        if (t == null) {
            setPose(P_IDLE);
            return;
        }
        if (wait > 0) {
            wait--;
            approach(t, 2.8);
            return;
        }
        double d = distanceTo(t);
        if (recent >= 3 && grudgesCd <= 0 && (guardCd > 0 || random.nextBoolean())) {
            begin(Act.GRUDGES);
            setPose(P_COFFIN);
            recent = 0;
        } else if (recent >= 3 && guardCd <= 0) {
            begin(Act.WITHSTAND);
            setPose(P_GUARD);
            recent = 0;
        } else if (vengeanceCd <= 0 && d < 10) {
            begin(Act.VENGEANCE);
            setPose(P_VENGEANCE);
            say(level, "vengeance");
        } else if (glassCd <= 0 && d > 3.5 && d < 8) {
            begin(Act.GLASS);
            setPose(P_THRUST);
        } else if (d < 3.6) {
            float r = random.nextFloat();
            if (r < 0.55f) {
                begin(Act.SMACKDOWN);
                setPose(P_OVERHEAD);
            } else {
                begin(Act.FUSED);
                setPose(P_SLASH);
            }
        } else approach(t, 2.8);
    }

    void approach(LivingEntity t, double near) {
        if (distanceTo(t) > near) {
            if (tickCount % 5 == 0) getNavigation().moveTo(t, 1.15);
        } else getNavigation().stop();
    }

    void swish(ServerLevel level, float pitch) {
        level.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.2f, pitch);
    }

    /** Fused Blade of Ruined Mirror Worlds: a lunging slash. */
    void fused(ServerLevel level, @Nullable LivingEntity t) {
        if (actTick == 1) {
            face(t);
            lunge(t, 2.0, 0.32);
            swish(level, 0.6f);
        }
        if (actTick == SLASH_HIT) {
            Vec3 c = position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.6)).add(0, 1, 0);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            for (LivingEntity e : arc(level, 3.6, 0.2)) strike(e, 9, 3, 0, e.position().subtract(position()).normalize().scale(0.5).add(0, 0.2, 0));
        }
        if (actTick >= SLASH + 2) done(22);
    }

    /** Smackdown: up over his head and down. */
    void smackdown(ServerLevel level, @Nullable LivingEntity t) {
        if (actTick == 1) face(t);
        if (actTick == OVERHEAD_HIT - 2) {
            lunge(t, 2.0, 0.3);
            swish(level, 0.5f);
        }
        if (actTick == OVERHEAD_HIT) {
            Vec3 c = position().add(Vec3.directionFromRotation(0, getYRot()).scale(2.0));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), c.x, c.y + 0.1, c.z, 20, 0.6, 0.1, 0.6, 0.15);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1.2f, 0.6f);
            for (LivingEntity e : arc(level, 3.4, 0.45)) strike(e, 11, 3, 3, new Vec3(0, -0.1, 0));
        }
        if (actTick >= OVERHEAD + 2) done(24);
    }

    /** Resolving Grudges: the coffin pulled round on its chain and held up as a shield; blows from in front of him don't land. */
    void grudges(ServerLevel level, @Nullable LivingEntity t) {
        face(t);
        if (actTick == 4) level.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.CHAIN_HIT, SoundSource.HOSTILE, 1.3f, 0.6f);
        if (actTick == 9) level.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.9f, 0.5f);
        if (actTick >= COFFIN + 2) {
            grudgesCd = 80;
            attackUp = true;
            done(16);
        }
    }

    /** Behind the coffin (Resolving Grudges, while it's up): a blow from in front of him. */
    boolean shielded(@Nullable Entity by) {
        if (act != Act.GRUDGES || actTick < 9 || actTick > 25 || by == null) return false;
        Vec3 to = by.position().subtract(position()).multiply(1, 0, 1);
        return to.lengthSqr() < 1e-4 || to.normalize().dot(Vec3.directionFromRotation(0, getYRot())) > 0.1;
    }

    /** Glass Shard of Wailing Sorrow: behind the coffin, a lunging thrust that runs through everything in a line. */
    void glass(ServerLevel level, @Nullable LivingEntity t) {
        if (actTick < THRUST_HIT - 2) face(t);
        if (actTick == THRUST_HIT - 2) {
            Vec3 f = Vec3.directionFromRotation(0, getYRot());
            setDeltaMovement(f.x * 1.25, 0.05, f.z * 1.25);
            swish(level, 1.1f);
        }
        if (actTick >= THRUST_HIT - 1 && actTick <= THRUST_HIT + 2) {
            Vec3 f = Vec3.directionFromRotation(0, getYRot());
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(f.scale(3.2)).inflate(0.8, 0.5, 0.8), this::foe)) {
                if (!hit.add(e.getId())) continue;
                strike(e, 10, 3, 3, f.scale(0.6).add(0, 0.15, 0));
            }
            Vec3 c = position().add(f.scale(2.4)).add(0, 1.2, 0);
            level.sendParticles(new DustParticleOptions(new Vector3f(0.75f, 0.05f, 0.06f), 1.3f), c.x, c.y, c.z, 10, 1.0, 0.05, 1.0, 0);
        }
        if (actTick >= THRUST + 2) {
            glassCd = 100;
            done(24);
        }
    }

    /** Withstand: a backstep; for a second nothing he's struck with lands. His next blow is the harder for it. */
    void withstand(ServerLevel level, @Nullable LivingEntity t) {
        if (actTick == 1) {
            Vec3 f = Vec3.directionFromRotation(0, getYRot());
            Vec3 back = t != null ? position().subtract(t.position()).multiply(1, 0, 1) : f.scale(-1);
            back = back.lengthSqr() < 1e-4 ? f.scale(-1) : back.normalize();
            setDeltaMovement(back.x * 0.85, 0.3, back.z * 0.85);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 0.7f, 1.6f);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 8, 0.3, 0.6, 0.3, 0.02);
        }
        face(t);
        if (actTick >= EVADE) {
            guardCd = 120;
            attackUp = true;
            done(6);
        }
    }

    /**
     * The Nightmarish Vengeance, Returned (his on-foot skill 3, as its frames run): the sword pointed at his foe (an impact frame,
     * on the client), raised and driven into the ground as he kneels, a thorn blade bursting up under them; then he leaves it
     * standing and leaps at them, hauls the coffin off his back in the air and slams it down over them: they're shut inside,
     * spikes burst round it. He heaves it back onto his back (they tumble out, sinking and paralysed), hops back to his sword
     * and pulls it out of the ground.
     */
    void vengeance(ServerLevel level, @Nullable LivingEntity t) {
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        if (actTick == 1) {
            face(t);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.7f, 1.4f);
        }
        if (actTick <= 8 && t != null) {
            face(t);
            strikeAt = t.position();
        }
        if (strikeAt != null && actTick > 8 && actTick < V_THORN && actTick % 2 == 0)
            level.sendParticles(new DustParticleOptions(new Vector3f(0.6f, 0.05f, 0.05f), 1.4f), strikeAt.x, strikeAt.y + 0.1, strikeAt.z, 10, 0.9, 0.02, 0.9, 0);
        if (actTick == 13) {
            // driven into the ground before him
            Vec3 s = position().add(f.scale(1.1));
            sword(SWORD_PLANTED, s);
            level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_SLAM.get(), SoundSource.HOSTILE, 1.0f, 1.0f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), s.x, s.y + 0.1, s.z, 16, 0.3, 0.05, 0.3, 0.1);
        }
        if (actTick == V_THORN && strikeAt != null) {
            Vec3 c = strikeAt;
            for (int i = 0; i < 12; i++)
                level.sendParticles(new DustParticleOptions(new Vector3f(0.55f, 0.04f, 0.05f), 2.0f), c.x, c.y + i * 0.35, c.z, 4, 0.25, 0.1, 0.25, 0);
            level.sendParticles(ParticleTypes.CRIT, c.x, c.y + 1.5, c.z, 30, 0.4, 1.5, 0.4, 0.2);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.TRIDENT_HIT, SoundSource.HOSTILE, 1.5f, 0.5f);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(1.8, 2, 1.8), this::foe))
                strike(e, 8, 2, 2, new Vec3(0, 0.6, 0));
        }
        if (actTick == V_LEAP - 2 && t != null) strikeAt = t.position();   // where it comes down: still dodgeable
        if (actTick == V_LEAP) {
            // the leap: up to 7 blocks, landing behind where the coffin comes down
            leapFrom = position();
            Vec3 to = strikeAt != null ? strikeAt : position().add(f.scale(5));
            Vec3 d = to.subtract(leapFrom).multiply(1, 0, 1);
            double len = d.length();
            Vec3 dir = len < 1e-3 ? f : d.scale(1 / len);
            leapTo = WildHuntEvent.ground(level, leapFrom.add(dir.scale(Mth.clamp(len - 1.5, 1.0, 7.0))));
            strikeAt = WildHuntEvent.ground(level, leapTo.add(dir.scale(1.5)));
            setNoGravity(true);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.2f, 0.4f);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.2, getZ(), 14, 0.5, 0.1, 0.5, 0.03);
        }
        if (actTick == V_LEAP + 6) level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.3f, 0.5f);
        if (leapFrom != null && leapTo != null && (actTick >= V_LEAP && actTick < V_SLAM || actTick >= V_HOP && actTick <= V_LAND)) {
            setPos(vengeancePos(actTick, leapFrom, leapTo));
            setDeltaMovement(Vec3.ZERO);
        }
        if (actTick == V_SLAM) {
            setNoGravity(false);
            shutIn(level, strikeAt, 12, 4);
        }
        if (actTick > V_SLAM && actTick < V_FREE) holdShut(level);
        // heaved up out of the ground and swung back onto his back
        if (actTick >= V_YANK && actTick < V_FREE && strikeAt != null) coffin(COFFIN_SHUT, strikeAt.add(0, (actTick - V_YANK) * 0.15, 0));
        if (actTick == V_YANK) level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1.5f, 0.5f);
        if (actTick == V_FREE) {
            if (shut != null && shut.isAlive()) {
                Vec3 away = shut.position().subtract(position()).multiply(1, 0, 1).normalize();
                shut.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));    // Paralysis
                SiltEffects.sink(shut, 4, this);
                shut.push(away.x * 0.6, 0.4, away.z * 0.6);
                shut.hurtMarked = true;
            }
            shut = null;
            coffin(COFFIN_CARRIED, position());
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.4, getZ(), 12, 0.4, 0.6, 0.4, 0.02);
        }
        if (actTick == V_HOP) {
            setNoGravity(true);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.HOSTILE, 0.9f, 0.7f);
        }
        if (actTick == V_LAND) setNoGravity(false);
        if (actTick == V_GRAB) {
            Vec3 s = swordAt();
            sword(SWORD_HELD, position());
            level.playSound(null, s.x, s.y, s.z, SoundEvents.TRIDENT_RETURN, SoundSource.HOSTILE, 1.2f, 0.6f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), s.x, s.y + 0.1, s.z, 12, 0.3, 0.05, 0.3, 0.1);
        }
        if (actTick >= VENGEANCE) {
            vengeanceCd = 440;
            strikeAt = null;
            done(30);
        }
    }

    /** Between {@code from} and {@code to} ticks: the coffin flies out on its chain in an arc from him to come down at {@code at}. */
    void coffinFlight(ServerLevel level, @Nullable Vec3 at, int from, int to) {
        if (at == null || actTick < from || actTick >= to) return;
        double k = (actTick - from) / (double) (to - from);
        Vec3 start = position().add(0, 2.4, 0);
        Vec3 p = start.lerp(at, k).add(0, Math.sin(k * Math.PI) * 4.5, 0);
        coffin(COFFIN_FLYING, p);
    }

    /** It comes down over {@code at}: whoever is nearest there (within reach) is shut inside; spikes burst round it. */
    void shutIn(ServerLevel level, @Nullable Vec3 at, float damage, int sinking) {
        if (at == null) return;
        coffin(COFFIN_SHUT, at);
        level.playSound(null, at.x, at.y, at.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_SLAM.get(), SoundSource.HOSTILE, 1.8f, 1.0f);
        level.playSound(null, at.x, at.y, at.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_CREAK.get(), SoundSource.HOSTILE, 1.4f, 1.0f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), at.x, at.y + 0.1, at.z, 50, 1.2, 0.1, 1.2, 0.2);
        for (int i = 0; i < 24; i++) {
            double a = i / 24.0 * Math.PI * 2, r = 1.6 + (i % 3) * 0.7;
            level.sendParticles(ParticleTypes.SQUID_INK, at.x + Math.cos(a) * r, at.y + 0.2, at.z + Math.sin(a) * r, 3, 0.05, 0.6, 0.05, 0.12);
        }
        LivingEntity best = null;
        double bd = 2.6;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.6, 2, 2.6), this::foe)) {
            double d = e.position().distanceTo(at);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        shut = best;
        if (best != null) strike(best, damage, sinking, 0, Vec3.ZERO);
        // the spikes round it catch the rest
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3.2, 2, 3.2), this::foe))
            if (e != best && e.position().distanceTo(at) < 3.4) strike(e, 7, 2, 0, e.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.5, 0));
    }

    /** Whoever is shut inside stays inside: kept at the coffin's foot, unable to move. */
    void holdShut(ServerLevel level) {
        if (shut == null) return;
        if (!shut.isAlive() || shut.level() != level) {
            shut = null;
            return;
        }
        if (shut.isPassenger()) shut.stopRiding();
        shut.resetFallDistance();
        Vec3 c = coffinAt();
        // (players keep their own view: only where they are is pinned)
        if (shut instanceof ServerPlayer sp) sp.connection.teleport(c.x, c.y + 0.05, c.z, 0, 0, java.util.Set.of(net.minecraft.world.entity.RelativeMovement.X_ROT, net.minecraft.world.entity.RelativeMovement.Y_ROT));
        else shut.teleportTo(c.x, c.y + 0.05, c.z);
        shut.setDeltaMovement(Vec3.ZERO);
        shut.hurtMarked = true;
        if (tickCount % 10 == 0) shut.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 6, false, false));
    }

    /** Continuing Revenge: a roar, half his ailments gone; at 75% Dullahan comes and he mounts, at 35% his last patterns. */
    void revenge(ServerLevel level) {
        if (actTick == 2) {
            if (phase == 1) {
                setEmotion(level, WildHuntGhost.ENVY);
                summon(level, true, new byte[][]{{WildHuntGhost.JOSEPHINE, WildHuntGhost.GLOOM}, {WildHuntGhost.LINTON, WildHuntGhost.ENVY}, {WildHuntGhost.HINDLEY, WildHuntGhost.WRATH}});
            } else {
                setEmotion(level, WildHuntGhost.WRATH);
                summon(level, true, new byte[][]{{WildHuntGhost.HINDLEY, WildHuntGhost.ENVY}, {WildHuntGhost.HINDLEY, WildHuntGhost.ENVY}, {WildHuntGhost.LAMENTER, WildHuntGhost.WRATH}});
                wrathTurn = 240;
            }
        }
        if (actTick == 1) {
            level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.WH_HORN.get(), SoundSource.HOSTILE, 4f, 1.0f);
            for (MobEffectInstance e : List.copyOf(getActiveEffects()))
                if (!e.getEffect().value().isBeneficial() && e.getAmplifier() > 0)
                    forceAddEffect(new MobEffectInstance(e.getEffect(), e.getDuration() / 2, e.getAmplifier() / 2), this);
            level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1, getZ(), 30, 1.2, 1.0, 1.2, 0.06);
        }
        if (phase == 1) {
            if (actTick == ROAR) setPose(P_SUMMON);
            if (actTick > ROAR && actTick % 2 == 0) level.sendParticles(ParticleTypes.SOUL, getX() + 1.5, getY() + 0.5, getZ(), 6, 1.2, 0.6, 1.8, 0.02);
            if (actTick >= ROAR + SUMMON) {
                phase = 2;
                mount(level);
            }
        } else if (actTick >= ROAR) {
            phase = 3;
            ultCd = 0;
            execCd = 200;
            if (!mounted()) {
                thrown = false;
                mount(level);
            }
            act = mounted() ? Act.MOUNTED : Act.NONE;
            actTick = 0;
            setPose(P_READY);
        }
    }

    void mount(ServerLevel level) {
        Dullahan d = ModEntities.DULLAHAN.get().create(level);
        if (d == null) {
            done(20);
            return;
        }
        d.moveTo(getX(), getY(), getZ(), getYRot(), 0);
        level.addFreshEntity(d);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.2, getZ(), 30, 0.8, 1.0, 1.6, 0.03);
        startRiding(d, true);
        d.rear();
        say(level, "ride");
        act = Act.MOUNTED;
        actTick = 0;
        charges = 0;
        chargeGap = 30;
        setPose(P_READY);
    }

    /** Called when he arrives (WildHuntEvent): on foot, out of the lightning, three Dead Rabbits henchmen with him; Gloom soon after. */
    public void arrive() {
        if (!(level() instanceof ServerLevel level)) return;
        phase = 1;
        act = Act.NONE;
        wait = 20;
        vengeanceCd = 160;
        summon(level, false, new byte[][]{{WildHuntGhost.HENCHMAN, 0}, {WildHuntGhost.HENCHMAN, 0}, {WildHuntGhost.HENCHMAN, 0}});
        gloomAt = 100;
    }

    /** Calls up the hunt's ghosts round him (clearing the last lot first if {@code clear}): each {variant, emotion}. */
    void summon(ServerLevel level, boolean clear, byte[][] who) {
        if (clear) clearSummons(level);
        for (byte[] w : who) {
            WildHuntGhost g = (w[0] == WildHuntGhost.LAMENTER ? ModEntities.REAVED_LAMENTER : ModEntities.WILD_HUNT_GHOST).get().create(level);
            if (g == null) continue;
            double a = random.nextDouble() * Math.PI * 2, r = 3 + random.nextDouble() * 3;
            Vec3 at = WildHuntEvent.ground(level, position().add(Math.cos(a) * r, 0, Math.sin(a) * r));
            g.moveTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
            g.setup(w[0], w[1]);
            level.addFreshEntity(g);
            WildHunt.makeGhost(g, -1);
            summons.add(g);
            level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 1, at.z, 20, 0.5, 0.9, 0.5, 0.05);
        }
        level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.WH_WISP.get(), SoundSource.HOSTILE, 0.8f, 1.0f);
    }

    void clearSummons(ServerLevel level) {
        for (WildHuntGhost g : summons)
            if (g.isAlive()) {
                level.sendParticles(ParticleTypes.SOUL, g.getX(), g.getY() + 1, g.getZ(), 10, 0.3, 0.6, 0.3, 0.04);
                g.discard();
            }
        summons.clear();
    }

    /** A new Explosive emotion (or none): the bar's colour, and word to those fighting him. */
    void setEmotion(ServerLevel level, byte e) {
        emotion = e;
        offense = defense = gainedOff = gainedDef = 0;
        bar.setColor(e == WildHuntGhost.GLOOM ? BossEvent.BossBarColor.BLUE : e == WildHuntGhost.ENVY ? BossEvent.BossBarColor.GREEN
                : e == WildHuntGhost.WRATH ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
        if (e == WildHuntGhost.NONE) return;
        String key = e == WildHuntGhost.GLOOM ? "gloom" : e == WildHuntGhost.ENVY ? "envy" : "wrath";
        for (ServerPlayer p : level.players())
            if (p.distanceTo(this) < 64) p.displayClientMessage(Component.translatable("message.projectminecraft.erlking.emotion_" + key)
                    .withStyle(e == WildHuntGhost.GLOOM ? ChatFormatting.BLUE : e == WildHuntGhost.ENVY ? ChatFormatting.GREEN : ChatFormatting.RED), true);
    }

    /**
     * Spreading Emotions: a ghost of his own emotion falls: his emotion breaks, the rest of his ghosts fall with it, he's left
     * bereaved (slower, and the more hurt), and those fighting him are spared the worst of it a while.
     */
    void spreading(ServerLevel level) {
        if (emotion == WildHuntGhost.NONE) return;
        for (WildHuntGhost g : summons) {
            if (!g.isDeadOrDying() || g.emotion() != emotion) continue;
            say(level, "bereaved");
            for (WildHuntGhost o : summons)
                if (o.isAlive()) {
                    level.sendParticles(ParticleTypes.SOUL, o.getX(), o.getY() + 1, o.getZ(), 12, 0.3, 0.6, 0.3, 0.05);
                    o.kill();
                }
            summons.clear();
            setEmotion(level, WildHuntGhost.NONE);
            bereaved = 200;
            addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
            for (ServerPlayer p : level.players())
                if (p.distanceTo(this) < 48) {
                    p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 400, 0));
                    p.displayClientMessage(Component.translatable("message.projectminecraft.erlking.spread").withStyle(ChatFormatting.AQUA), true);
                }
            level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.ID_SHATTER.get(), SoundSource.HOSTILE, 1.4f, 1.0f);
            return;
        }
    }

    /**
     * Wild Hunt of Desolation: ghost Dullahans stampede down lanes at his foe from behind him (the lanes marked first), harder
     * for every ghost of his still standing.
     */
    void desolation(ServerLevel level, @Nullable LivingEntity t) {
        if (actTick == 1) {
            level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.WH_HORN.get(), SoundSource.HOSTILE, 4f, 1.0f);
            strikeAt = t != null ? t.position() : position().add(Vec3.directionFromRotation(0, getYRot()).scale(6));
        }
        if (strikeAt == null) {
            done(20);
            return;
        }
        Vec3 dir = strikeAt.subtract(position()).multiply(1, 0, 1);
        dir = dir.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, getYRot()) : dir.normalize();
        // each wave comes at its own angle
        double turn = (desolationLeft % 3) * 0.7 - 0.7;
        dir = new Vec3(dir.x * Math.cos(turn) - dir.z * Math.sin(turn), 0, dir.x * Math.sin(turn) + dir.z * Math.cos(turn));
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        double[] lanes = {-4.5, -1.5, 1.5, 4.5};
        if (actTick > 4 && actTick < D_RIDE && actTick % 3 == 0)
            for (double l : lanes)
                for (int i = -10; i <= 10; i += 2) {
                    Vec3 p = strikeAt.add(side.scale(l)).add(dir.scale(i));
                    level.sendParticles(new DustParticleOptions(new Vector3f(0.55f, 0.35f, 0.75f), 1.2f), p.x, p.y + 0.15, p.z, 1, 0.1, 0, 0.1, 0);
                }
        if (actTick == D_RIDE) {
            int allies = (int) summons.stream().filter(LivingEntity::isAlive).count();
            float dmg = 7 * (1 + 0.25f * allies);
            for (double l : lanes) {
                Dullahan d = ModEntities.DULLAHAN.get().create(level);
                if (d == null) continue;
                Vec3 from = WildHuntEvent.ground(level, strikeAt.add(side.scale(l)).subtract(dir.scale(14)));
                d.moveTo(from.x, from.y, from.z, (float) Math.toDegrees(Math.atan2(-dir.x, dir.z)), 0);
                level.addFreshEntity(d);
                WildHunt.makeGhost(d, -1);
                d.stampede(this, dir, 28, dmg);
            }
            level.playSound(null, strikeAt.x, strikeAt.y, strikeAt.z, com.slop.projectminecraft.registry.ModSounds.WH_GALLOP.get(), SoundSource.HOSTILE, 2f, 1.0f);
        }
        if (actTick >= DESOLATE) {
            strikeAt = null;
            if (desolationLeft > 0) desolationLeft--;
            if (wrathStaggerDue) {
                wrathStaggerDue = false;
                stagger(level);
                return;
            }
            if (desolationLeft > 0) {
                begin(Act.DESOLATION);
                setPose(P_SUMMON);
                return;
            }
            desolationCd = 600;
            if (mounted()) mountedDone(30);
            else done(30);
        }
    }

    /**
     * Mounted: a mix of his moves (not charge after charge): Ride for Death (never twice running), Greatsword Rend and Hollow
     * Coffin Mace (he rides up to you first), his ghost rider and the coffin's blessing when ready, and (at 35%) his last two.
     */
    void riding(ServerLevel level, @Nullable LivingEntity t) {
        if (!(getVehicle() instanceof Dullahan d)) {
            act = Act.NONE;
            wait = 30;
            return;
        }
        if (d.charging()) {
            if (t != null && bodyPose() != P_SLASH && distanceTo(t) < 3.6) {
                setPose(P_SLASH);
                swish(level, 0.5f);
            }
            if (bodyPose() == P_SLASH && entityData.get(DATA_ACT) == SLASH_HIT && t != null && distanceTo(t) < 4.0) strike(t, 9, 2, 0, Vec3.ZERO);
            return;
        }
        if (bodyPose() == P_SLASH && entityData.get(DATA_ACT) >= SLASH) setPose(P_READY);
        if (d.rear >= 0 || t == null) return;
        if (--chargeGap > 0) {
            // between moves: keep a little way off, circling
            if (tickCount % 10 == 0 && distanceTo(t) > 8) d.getNavigation().moveTo(t, 1.1);
            return;
        }
        int ghosts = (int) raised.stream().filter(LivingEntity::isAlive).count();
        if (phase >= 3 && execCd <= 0) {
            begin(Act.EXEC);
            setPose(P_READY);
            say(level, "exec");
            return;
        }
        if (phase >= 3 && ultCd <= 0) {
            begin(Act.ULT);
            setPose(P_ULT);
            say(level, "ult");
            return;
        }
        if (phase >= 3 && desolationCd <= 0 && wrathTurn < 0) {
            begin(Act.DESOLATION);
            setPose(P_SUMMON);
            desolationLeft = 3;
            say(level, "desolation");
            return;
        }
        if (shovedCd <= 0) {
            begin(Act.SHOVED);
            setPose(P_ROAR);
            say(level, "shoved");
            return;
        }
        if (callCd <= 0 && ghosts == 0) {
            begin(Act.CALL);
            setPose(P_SUMMON);
            say(level, "call");
            return;
        }
        // the everyday three, weighted, the charge never twice running
        float rend = 4, mace = maceCd <= 0 ? 3 : 0, charge = lastMounted == 0 ? 0 : 3;
        float r = random.nextFloat() * (rend + mace + charge);
        if (r < charge) {
            lastMounted = 0;
            charges++;
            if (charges % 3 == 1) say(level, "charge");
            d.charge(t.position(), 7);
            chargeGap = 34;
        } else if (r < charge + mace) {
            lastMounted = 1;
            begin(Act.MACE);
            setPose(P_READY);
        } else {
            lastMounted = 2;
            begin(Act.REND);
            setPose(P_READY);
        }
    }

    /** Rides up to his foe (up to 3 s); true once close enough to strike. */
    boolean rideUp(@Nullable LivingEntity t, double near) {
        if (t == null || !(getVehicle() instanceof Dullahan d)) return true;
        if (distanceTo(t) <= near || actTick > 60) {
            d.getNavigation().stop();
            return true;
        }
        if (actTick % 4 == 1) d.getNavigation().moveTo(t, 1.5);
        return false;
    }

    /** Greatsword Rend: he rides up and slashes from the saddle. */
    void rend(ServerLevel level, @Nullable LivingEntity t) {
        if (bodyPose() != P_SLASH) {
            if (!rideUp(t, 3.4)) return;
            setPose(P_SLASH);
            swish(level, 0.55f);
            actTick = 0;
        }
        if (actTick == SLASH_HIT) for (LivingEntity e : arc(level, 4.0, 0.0)) strike(e, 10, 3, 0, e.position().subtract(position()).normalize().scale(0.5));
        if (actTick >= SLASH + 2) mountedDone(20);
    }

    void mountedDone(int gap) {
        tidy();
        act = Act.MOUNTED;
        actTick = 0;
        chargeGap = gap;
        setPose(P_READY);
    }

    /** Hollow Coffin Mace: he rides in close and whirls the coffin round on its chain, knocking everyone near away. */
    void mace(ServerLevel level, @Nullable LivingEntity t) {
        if (bodyPose() != P_MACE) {
            if (!rideUp(t, 4.2)) return;
            setPose(P_MACE);
            actTick = 0;
            hit.clear();
        }
        if (actTick == 4) level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.3f, 0.5f);
        if (actTick >= 8 && actTick <= 24) {
            if (actTick % 4 == 0) level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.0f, 0.4f);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4.6, 1.5, 4.6), this::foe)) {
                if (e.distanceTo(this) > 4.8 || !hit.add(e.getId())) continue;
                strike(e, 10, 3, 0, e.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.3).add(0, 0.45, 0));
            }
        }
        if (actTick >= MACE) {
            maceCd = 100;
            mountedDone(24);
        }
    }

    /** Heed My Call, Wuthering Heights: a ghost rider of the hunt comes out of the storm. */
    void call(ServerLevel level, @Nullable LivingEntity t) {
        if (actTick == 10) {
            level.playSound(null, getX(), getY(), getZ(), com.slop.projectminecraft.registry.ModSounds.WH_WHINNY.get(), SoundSource.HOSTILE, 1.5f, 1.0f);
            double a = random.nextDouble() * Math.PI * 2;
            Vec3 at = WildHuntEvent.ground(level, position().add(Math.cos(a) * 5, 0, Math.sin(a) * 5));
            net.minecraft.world.entity.animal.horse.SkeletonHorse horse = EntityType.SKELETON_HORSE.create(level);
            Mob rider = EntityType.SKELETON.create(level);
            if (horse != null && rider != null) {
                horse.moveTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
                horse.setTamed(true);
                horse.addTag(WildHuntEvent.HUNTER_TAG);
                horse.setPersistenceRequired();
                rider.moveTo(at.x, at.y, at.z, horse.getYRot(), 0);
                rider.finalizeSpawn(level, level.getCurrentDifficultyAt(rider.blockPosition()), MobSpawnType.EVENT, null);
                rider.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
                rider.addTag(WildHuntEvent.HUNTER_TAG);
                rider.setPersistenceRequired();
                level.addFreshEntity(horse);
                level.addFreshEntity(rider);
                rider.startRiding(horse, true);
                WildHunt.makeGhost(horse, -1);
                WildHunt.makeGhost(rider, -1);
                if (t != null) rider.setTarget(t);
                raised.add(rider);
                raised.add(horse);
                level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 1, at.z, 24, 0.6, 0.9, 0.6, 0.05);
            }
        }
        if (actTick >= SUMMON) {
            callCd = 600;
            mountedDone(20);
        }
    }

    /** You'll Get Shoved In This Coffin Too: he and his ghosts grow stronger for a while. */
    void shoved(ServerLevel level) {
        if (actTick == 6) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 0.8f, 1.2f);
            List<LivingEntity> them = new ArrayList<>(level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(20), m -> m.getTags().contains(WildHuntEvent.HUNTER_TAG)));
            for (LivingEntity e : them) {
                e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0));
                e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 0));
                level.sendParticles(ParticleTypes.WITCH, e.getX(), e.getY() + 1.2, e.getZ(), 12, 0.4, 0.6, 0.4, 0.05);
            }
        }
        if (actTick >= ROAR) {
            shovedCd = 500;
            mountedDone(20);
        }
    }

    /**
     * Sorrow and Lament In The Erlking's Wake (his mounted skill 3, as its frames run): Dullahan rears, the coffin swung wide off
     * his back on its chain and flung over his foe: shut inside; he hauls it in and stands it on Dullahan's neck stump, swings at
     * it three times, then (impact frames, on the client) once more as hard as he can: it bends, and they're flung out.
     */
    void ult(ServerLevel level, @Nullable LivingEntity t) {
        Dullahan d = getVehicle() instanceof Dullahan dd ? dd : null;
        if (actTick == 1 && d != null) d.rear();
        if (d != null) d.getNavigation().stop();
        if (actTick > 1 && actTick < U_HANG && t != null) face(t);
        if (actTick >= 10 && actTick < U_FLING && actTick % 5 == 0)
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.0f, 0.4f);
        if (actTick == U_FLING - 2) strikeAt = t != null ? t.position() : position().add(Vec3.directionFromRotation(0, getYRot()).scale(5));
        coffinFlight(level, strikeAt, U_FLING, U_SHUT);
        if (actTick == U_SHUT) shutIn(level, strikeAt, 8, 3);
        if (actTick > U_SHUT && actTick < U_YANK) holdShut(level);
        if (actTick == U_YANK) level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.5f, 0.5f);
        if (actTick >= U_YANK && actTick < U_FREE) {
            // hauled in on the chain and stood on Dullahan's neck before him
            Vec3 front = neckSpot(d != null ? d.position() : position(), getYRot());
            Vec3 from = strikeAt != null ? strikeAt : front;
            double k = Mth.clamp((actTick - U_YANK) / (double) (U_HANG - U_YANK), 0, 1);
            k = k * k * (3 - 2 * k);
            if (actTick < U_LAST) coffin(actTick < U_HANG ? COFFIN_SHUT : COFFIN_HANGING, from.lerp(front, k).add(0, Math.sin(k * Math.PI) * 1.2, 0));
            holdShut(level);
        }
        for (int i = 0; i < U_CUTS.length; i++) {
            int at = U_CUTS[i];
            if (actTick == at - 4) swish(level, 0.5f + i * 0.08f);
            if (actTick == at) {
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1.2f, 0.6f + i * 0.06f);
                if (shut != null) strike(shut, 7, 2, 2, Vec3.ZERO);
                Vec3 c = coffinAt().add(0, 1.0, 0);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), c.x, c.y, c.z, 14, 0.5, 0.6, 0.5, 0.1);
            }
        }
        if (actTick == ULT_FLASH) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.4f, 0.6f);
            Vec3 c = coffinAt();
            level.sendParticles(ParticleTypes.SCULK_SOUL, c.x, c.y + 1.6, c.z, 30, 1.4, 1.2, 1.4, 0.03);
        }
        if (actTick == U_LAST) {
            // the hardest of them: the coffin bends round the blow
            Vec3 c = coffinAt();
            coffin(COFFIN_BENT, c);
            level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_SLAM.get(), SoundSource.HOSTILE, 1.6f, 1.0f);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.4f, 0.6f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), c.x, c.y + 1, c.z, 40, 0.6, 0.8, 0.6, 0.2);
            if (shut != null) strike(shut, 16, 4, 4, Vec3.ZERO);
        }
        if (actTick == U_FREE) {
            Vec3 c = coffinAt();
            level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_CREAK.get(), SoundSource.HOSTILE, 1.5f, 1.0f);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1, c.z, 20, 0.5, 0.8, 0.5, 0.03);
            if (shut != null && shut.isAlive()) {
                // flung out of the burst coffin
                Vec3 f = Vec3.directionFromRotation(0, getYRot());
                shut.push(f.x * 1.9, 0.9, f.z * 1.9);
                shut.hurtMarked = true;
            }
            shut = null;
            coffin(COFFIN_CARRIED, position());
        }
        if (actTick >= ULT) {
            ultCd = 700;
            ultDone = true;
            strikeAt = null;
            mountedDone(30);
        }
    }

    /**
     * Every Heathcliff Must Die...: he rides up to the Heathcliff he hunts and shoves him into the coffin. While he's in it the
     * players' blows on it (on him: he's inside) wear it down (its own bar); broken open in time, Heathcliff is out and the
     * Erlking staggers. Otherwise he brings his sword down on it: a huge blow to Heathcliff inside.
     */
    void exec(ServerLevel level) {
        HeathcliffNpc h = mark instanceof HeathcliffNpc hh && hh.isAlive() && (shut == hh || !hh.downed()) ? hh : null;
        if (actTick == 1 && bodyPose() != P_EXEC) {
            h = level.getEntitiesOfClass(HeathcliffNpc.class, getBoundingBox().inflate(48), e -> e.isAlive() && !e.downed()).stream().findFirst().orElse(null);
            mark = h;
        }
        if (h == null) {
            execCd = 400;
            mountedDone(20);
            return;
        }
        Vec3 from = position().add(0, 1.6, 0), to = h.position().add(0, 1.0, 0);
        if (bodyPose() != P_EXEC) {
            // riding up to him, a red line between them
            if (actTick % 3 == 0)
                for (int i = 1; i < 12; i++) {
                    Vec3 p = from.lerp(to, i / 12.0);
                    level.sendParticles(new DustParticleOptions(new Vector3f(0.85f, 0.05f, 0.05f), 1.2f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
                }
            if (!rideUp(h, 3.0)) return;
            setPose(P_EXEC);
            actTick = 0;
            coffinTaken = 0;
        }
        if (actTick <= EXEC_SHUT) {
            Vec3 dd = h.position().subtract(position()).multiply(1, 0, 1);
            if (dd.lengthSqr() > 1e-4) {
                setYRot((float) Math.toDegrees(Math.atan2(-dd.x, dd.z)));
                yBodyRot = getYRot();
                if (getVehicle() instanceof Dullahan d) {
                    d.setYRot(getYRot());
                    d.yBodyRot = getYRot();
                    d.getNavigation().stop();
                }
            }
            getLookControl().setLookAt(h, 30, 30);
        }
        if (actTick == EXEC_SHUT - 4) level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 1.3f, 0.5f);
        if (actTick == EXEC_SHUT) {
            shut = h;
            h.trap(this);
            coffin(COFFIN_SHUT, h.position());
            level.playSound(null, h.getX(), h.getY(), h.getZ(), com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_CREAK.get(), SoundSource.HOSTILE, 1.6f, 1.0f);
            level.playSound(null, h.getX(), h.getY(), h.getZ(), com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_SLAM.get(), SoundSource.HOSTILE, 1.2f, 1.0f);
            coffinBar.setProgress(1);
            coffinBar.setVisible(true);
            for (ServerPlayer p : level.players())
                if (p.distanceTo(this) < 64) p.displayClientMessage(Component.translatable("message.projectminecraft.erlking.exec_hint").withStyle(ChatFormatting.RED), true);
        }
        if (actTick > EXEC_SHUT && actTick < EXEC_HIT && shut == h) {
            holdShut(level);
            coffinBar.setProgress(Mth.clamp(1 - coffinTaken / EXEC_COFFIN_HP, 0, 1));
            if (actTick % 20 == 0) level.playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.2f, 0.5f);
            if (coffinTaken >= EXEC_COFFIN_HP) {
                // broken open: Heathcliff's out, and the Erlking reels
                Vec3 c = coffinAt();
                level.playSound(null, c.x, c.y, c.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1.6f, 0.7f);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), c.x, c.y + 1, c.z, 50, 0.6, 0.9, 0.6, 0.25);
                say(level, "exec_broken");
                execCd = 500;
                stagger(level);
                return;
            }
        }
        if (actTick == EXEC_RAISE) level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.2f, 0.7f);
        if (actTick == EXEC_HIT) {
            Vec3 c = coffinAt();
            level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_SLAM.get(), SoundSource.HOSTILE, 1.8f, 1.0f);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 1.6f, 0.4f);
            freeTrapped();
            if (shut == h) {
                // the hunt's blows land on him at half: this one is 90% of his health
                h.invulnerableTime = 0;
                h.hurt(damageSources().mobAttack(this), h.getMaxHealth() * 1.8f);
                level.sendParticles(new DustParticleOptions(new Vector3f(0.7f, 0.02f, 0.04f), 2.0f), h.getX(), h.getY() + 1, h.getZ(), 50, 0.4, 0.8, 0.4, 0);
                say(level, "exec_crushed");
            }
            shut = null;
            coffin(COFFIN_BENT, c);
        }
        if (actTick == EXEC_HIT + 8) coffin(COFFIN_CARRIED, position());
        if (actTick >= EXEC) {
            execCd = 500;
            mountedDone(30);
        }
    }

    /** A player's blow on the coffin Heathcliff is shut in (HeathcliffNpc passes it on). */
    public void coffinHit(Player by, float amount) {
        if (act != Act.EXEC || !(shut instanceof HeathcliffNpc) || !(level() instanceof ServerLevel level)) return;
        coffinTaken += amount;
        Vec3 c = coffinAt();
        level.playSound(null, c.x, c.y, c.z, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.9f, 0.9f + random.nextFloat() * 0.3f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), c.x, c.y + 1.1, c.z, 8, 0.4, 0.6, 0.4, 0.1);
    }

    // ------------------------------------------------------------------ speech, bar

    void say(ServerLevel level, String key) {
        Component line = Component.translatable("message.projectminecraft.heathcliff.say",
                Component.translatable("entity.projectminecraft.erlking_heathcliff").withStyle(ChatFormatting.DARK_PURPLE),
                Component.translatable("message.projectminecraft.erlking." + key).withStyle(ChatFormatting.GRAY));
        for (ServerPlayer p : level.players()) if (p.distanceTo(this) < 64) p.displayClientMessage(line, false);
        level.playSound(null, getX(), getY() + 1.6, getZ(), com.slop.projectminecraft.registry.ModSounds.ERLKING_BARK.get(), SoundSource.HOSTILE, 2.0f, 0.95f + random.nextFloat() * 0.1f);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        bar.addPlayer(p);
        coffinBar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bar.removePlayer(p);
        coffinBar.removePlayer(p);
    }

    /** Health from the config, set when he arrives. */
    public void applyConfig() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Config.WILD_HUNT_HEALTH.get());
        setHealth(getMaxHealth());
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public void remove(RemovalReason reason) {
        freeTrapped();
        for (WildHuntGhost g : summons) if (g.isAlive()) g.discard();
        summons.clear();
        for (Mob m : raised) {
            if (m.getVehicle() != null) m.getVehicle().discard();
            if (m.isAlive()) m.discard();
        }
        raised.clear();
        super.remove(reason);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
