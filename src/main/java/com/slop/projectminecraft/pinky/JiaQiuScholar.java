package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.EnumSet;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * Jia Qiu in disguise: the village's new teacher, in plain black robes with his hair down, a scar on his cheek and a talisman strip
 * at his belt for those who know to look. He can't be hurt this way. To someone the Pinky hasn't noticed he's only a teacher; to
 * one it has, he asks his questions ({@link PinkyNet.Ask}: the Question screen) and, at the end, lets them challenge him for the
 * Tiantui seat: then the disguise drops (the hair goes up, the long coat sweeps on, the staff is in his hand) and the villagers run
 * for their homes.
 */
public class JiaQiuScholar extends PathfinderMob {
    static final EntityDataAccessor<Boolean> REVEALED = SynchedEntityData.defineId(JiaQiuScholar.class, EntityDataSerializers.BOOLEAN);
    public static final int IDLE_LINES = 4, STRUCK_LINES = 3;
    static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.7f, 0.08f, 0.06f), 1.4f);
    /** How long he waits on someone in his questions before he goes back to his walk. */
    static final int PATIENCE = 20 * 90;

    @Nullable BlockPos home;
    @Nullable UUID talkingTo;
    int talkTicks, saidAt = -999;

    public JiaQiuScholar(EntityType<? extends JiaQiuScholar> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 16);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(REVEALED, false);
    }

    public boolean revealed() {
        return entityData.get(REVEALED);
    }

    /** (Tours: shown as himself, on a sheet.) */
    public void tourReveal() {
        entityData.set(REVEALED, true);
    }

    public void setHome(BlockPos pos) {
        home = pos;
        restrictTo(pos, Residence.WANDER);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AttendGoal());
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    void say(ServerPlayer p, String key, ChatFormatting style) {
        p.displayClientMessage(Component.translatable(key).withStyle(style), true);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || revealed()) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        getNavigation().stop();
        getLookControl().setLookAt(sp);
        if (!PinkyData.noticed(sp) || PinkyData.beaten(sp)) {
            // only a teacher, to someone the Pinky hasn't noticed
            if (tickCount - saidAt > 40) {
                saidAt = tickCount;
                say(sp, "msg.projectminecraft.pinky.scholar.idle." + random.nextInt(IDLE_LINES), ChatFormatting.GRAY);
                playSound(ModSounds.PINKY_PAGE.get(), 0.8f, 1f);
            }
            return InteractionResult.CONSUME;
        }
        talkingTo = sp.getUUID();
        talkTicks = PATIENCE;
        PinkyNet.ask(sp, this);
        return InteractionResult.CONSUME;
    }

    /** From the Question screen: their answers, and whether they challenge him or leave. */
    public void answered(ServerPlayer sp, String answers, int choice) {
        talkingTo = null;
        boolean challenge = choice == PinkyNet.Answer.CHALLENGED;
        PinkyData.spoke(sp, answers, choice != PinkyNet.Answer.WALKED);
        ProjectMinecraft.LOGGER.info("Pinky: {} answered the teacher ({}) and {}", sp.getName().getString(), answers.isEmpty() ? "-" : answers,
                challenge ? "challenges him" : "leaves");
        if (!challenge) {
            say(sp, choice == PinkyNet.Answer.LEFT ? "msg.projectminecraft.pinky.scholar.leave" : "msg.projectminecraft.pinky.scholar.walked", ChatFormatting.GRAY);
            return;
        }
        reveal();
        sp.sendSystemMessage(Component.translatable("msg.projectminecraft.pinky.challenge").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        Pinky.challenged((ServerLevel) level(), this, sp);
    }

    /** The disguise drops: the hair up, the coat on, the staff in his hand; the villagers flee for their homes. */
    public void reveal() {
        if (!(level() instanceof ServerLevel sl)) return;
        entityData.set(REVEALED, true);
        getNavigation().stop();
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 24, 0.35, 0.7, 0.35, 0.03);
        sl.sendParticles(RED, getX(), getY() + 1.2, getZ(), 30, 0.5, 0.8, 0.5, 0);
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.PINKY_REVEAL.get(), SoundSource.HOSTILE, 1.3f, 1f);
        // (as a bell rung in alarm: every villager about runs home and hides)
        for (Villager v : sl.getEntitiesOfClass(Villager.class, getBoundingBox().inflate(40), Villager::isAlive))
            v.getBrain().setMemory(MemoryModuleType.HEARD_BELL_TIME, sl.getGameTime());
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        // not like this: a blow at a teacher in his robes only gets a look
        if (!level().isClientSide && src.getEntity() instanceof ServerPlayer p && tickCount - saidAt > 30) {
            saidAt = tickCount;
            getLookControl().setLookAt(p);
            say(p, "msg.projectminecraft.pinky.scholar.struck." + random.nextInt(STRUCK_LINES), ChatFormatting.DARK_GRAY);
        }
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (home != null) t.put("Home", NbtUtils.writeBlockPos(home));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        NbtUtils.readBlockPos(t, "Home").ifPresent(this::setHome);
    }

    /** While someone's in his questions he stands and faces them. */
    class AttendGoal extends Goal {
        AttendGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return talkingTo != null || revealed();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            getNavigation().stop();
            Player p = talkingTo == null ? null : level().getPlayerByUUID(talkingTo);
            if (p != null) getLookControl().setLookAt(p, 30, 30);
            if (talkingTo != null && (--talkTicks <= 0 || p == null || p.distanceTo(JiaQiuScholar.this) > 12)) talkingTo = null;
        }
    }
}
