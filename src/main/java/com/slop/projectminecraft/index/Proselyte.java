package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.index.PrescriptTracker.Live;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * The Index's rank and file: blindfolded, in a short white cape, one of three looks. Alone at night, one stands about doing as it was
 * told ({@link #lone}): help it with that, or beat it, and its blindfold's yours. Sent for what somebody owes ({@link #collector}), it
 * beats them till it's got something of theirs, and makes off with it: catch it and it's yours again.
 */
public class Proselyte extends IndexMob {
    static final EntityDataAccessor<Byte> LOOK = SynchedEntityData.defineId(Proselyte.class, EntityDataSerializers.BYTE);
    public static final String[] LOOKS = {"proselyte_a", "proselyte_b", "proselyte_c"};
    public static final int STRIKE = 1, BOW = 2;
    /** Ticks: a blow lands so long after it starts; the next may start so long after. */
    static final int LANDS = 7, SWING = 14, AGAIN = 26;
    /** The senseless things one may be about: staring straight up, at its feet, turning round and round, nodding, facing a compass point and bowing. */
    static final int ODD = 5;
    static final double REACH = 2.9;

    /** What it's about when it's alone (-1: it isn't). */
    int odd = -1;
    /** Whom it's come to collect from; what it has of theirs; how long it's been running with it. */
    @Nullable UUID debtor;
    final List<ItemStack> taken = new ArrayList<>();
    int away = -1, stay;
    private int swing = -1, wait;
    private int blows;
    /** The Proxy it walks behind ({@link Procession} says where to be); whom it's looking at meanwhile; ticks left of a bow. */
    @Nullable UUID band;
    @Nullable private LivingEntity watch;
    private int bent, lost;

    public Proselyte(EntityType<? extends Proselyte> type, Level level) {
        super(type, level);
        xpReward = 6;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return odd < 0 && debtor == null && band == null && super.canUse();
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8) {
            @Override
            public boolean canUse() {
                return odd < 0 && super.canUse();
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return odd < 0 && super.canUse();
            }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this, IndexMob.class));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LOOK, (byte) 0);
    }

    @Override
    public String figure() {
        return LOOKS[Mth.clamp(entityData.get(LOOK), 0, LOOKS.length - 1)];
    }

    @Override
    public String clip(int state) {
        return state == STRIKE ? "strike" : state == BOW ? "bow" : null;
    }

    /** Behind their Proxy: where it's to be, and whom it's to look at. */
    void post(net.minecraft.world.phys.Vec3 at, double speed, boolean go, @Nullable LivingEntity look) {
        watch = look;
        if (getTarget() != null) return;
        if (!go) getNavigation().stop();
        else if (tickCount % 5 == getId() % 5) getNavigation().moveTo(at.x, at.y, at.z, speed);
    }

    public void setLook(int look) {
        entityData.set(LOOK, (byte) look);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group) {
        setLook(random.nextInt(LOOKS.length));
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    // ------------------------------------------------------------------ alone, about its own order

    public void lone(int what) {
        odd = what;
        setPersistenceRequired();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (odd < 0 || hand != InteractionHand.MAIN_HAND || getTarget() != null) return super.mobInteract(player, hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        Live l = PrescriptTracker.live(p);
        if (IndexData.member(p) || l.open != null) {
            say(p, IndexData.member(p) ? "lone_member" : "lone_wait");
            return InteractionResult.CONSUME;
        }
        Prescript e = PrescriptGrammar.write(Members.DICE, Reading.ctx(p), Prescript.Kind.PLAIN, 1, false, true);     // (as easy as a forged one, but it's real)
        Prescript q = new Prescript(e.id, e.kind, e.text, e.steps, e.forbid, e.limit, e.grace, e.cruel, false, false);
        q.who = e.who;
        q.says = e.says;
        ItemStack s = Slip.of(q);
        l.forget();
        l.open = q;
        l.helping = getUUID();
        l.read = true;
        IndexData.save(p, l);
        if (!p.getInventory().add(s.copy())) p.drop(s.copy(), false);
        say(p, "lone_ask");
        Slip.open(p, s);
        return InteractionResult.CONSUME;
    }

    void say(ServerPlayer p, String what) {
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.says", getDisplayName(), Component.translatable("msg.projectminecraft.index." + what)).withStyle(ChatFormatting.GRAY));
    }

    /** They did its order for it, or they didn't. */
    void helped(ServerPlayer p, boolean ok) {
        say(p, ok ? "lone_done" : "lone_failed");
        if (ok) spawnAtLocation(new ItemStack(Index.BLINDFOLD.get()), 0.8f);
        stay = 60;                                                                            // (then it goes)
        odd = -1;
    }

    /** (After everything else: looking about would undo it.) */
    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && odd >= 0 && isAlive()) senseless();
    }

    private void senseless() {
        float t = tickCount;
        getNavigation().stop();
        switch (odd) {
            case 0 -> setXRot(-88);
            case 1 -> setXRot(75);
            case 2 -> {
                setYRot(getYRot() + 6);
                setXRot(0);
            }
            case 3 -> setXRot(24 * Mth.sin(t * 0.25f));
            default -> {
                setYRot(180);
                setXRot(t % 60 < 16 ? 62 : 0);
            }
        }
        yHeadRot = yBodyRot = getYRot();
    }

    // ------------------------------------------------------------------ come to collect

    void collector(ServerPlayer p) {
        debtor = p.getUUID();
        setPersistenceRequired();
        setTarget(p);
    }

    void carry(List<ItemStack> what) {
        taken.addAll(what);
    }

    private void take(ServerPlayer p) {
        List<Integer> has = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.isEmpty() && !s.is(Index.SLIP.get()) && !s.is(Index.BLINDFOLD.get()) && !s.is(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get())
                    && !com.slop.projectminecraft.identity.Identity.bound(s)) has.add(i);
        }
        if (has.isEmpty()) return;
        ItemStack s = p.getInventory().removeItemNoUpdate(has.get(random.nextInt(has.size())));
        taken.add(s);
        away = 0;
        setTarget(null);
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.took", s.getHoverName()).withStyle(ChatFormatting.DARK_AQUA));
        playSound(ModSounds.INDEX_TAKE.get(), 1.2f, 1);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        boolean ok = super.hurt(src, amount);
        if (ok && !level().isClientSide && band != null && src.getEntity() instanceof LivingEntity by && !(by instanceof IndexMob)
                && ((ServerLevel) level()).getEntity(band) instanceof Proxy x && x.isAlive()) {
            if (by instanceof ServerPlayer p && !p.isCreative()) x.dealt.merge(p.getUUID(), 0.01f, Float::sum);
            if (!(by instanceof Player p && p.isCreative()) && x.getTarget() == null) x.setTarget(by);
            if (x.walk != null) x.walk.struck(by);
        }
        return ok;
    }

    /** (A walk ends with the night.) */
    @Override
    public boolean shouldBeSaved() {
        return band == null && super.shouldBeSaved();
    }

    @Override
    public boolean canAttack(LivingEntity t) {
        return !(t instanceof IndexMob) && super.canAttack(t);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel sl = (ServerLevel) level();
        if (odd >= 0 && tickCount % 100 == 0 && sl.getNearestPlayer(this, 80) == null) {
            vanish(null);                                                                     // (nobody took it up)
            return;
        }
        if (stay > 0 && --stay == 0) {
            vanish(null);
            return;
        }
        ServerPlayer d = debtor == null ? null : sl.getServer().getPlayerList().getPlayer(debtor);
        if (d == null && debtor != null && !taken.isEmpty()) {                                // (they're not here: it keeps their things till they are)
            setTarget(null);
            getNavigation().stop();
            return;
        }
        if (away >= 0) {
            if (d == null || ++away > 200 || distanceTo(d) > 40) {
                vanish(d);
                return;
            }
            if (away % 10 == 1) {
                var from = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(this, 16, 6, d.position());
                if (from != null) getNavigation().moveTo(from.x, from.y, from.z, 1.35);
            }
            return;
        }
        if (debtor != null && (d == null || !d.isAlive() || d.level() != level() || distanceTo(d) > 64)) {
            vanish(d);                                                                        // (it's lost them, or they've paid with their life)
            return;
        }
        if (d != null && !d.isCreative() && getTarget() == null) setTarget(d);
        LivingEntity t = getTarget();
        if (t != null) odd = -1;
        if (band != null) {
            Proxy lead = sl.getEntity(band) instanceof Proxy x && x.isAlive() ? x : null;
            if (t != null && (!t.isAlive() || distanceTo(t) > 40 || t instanceof Player q && (q.isCreative() || q.isSpectator()))) {
                setTarget(null);
                t = null;
            }
            if (lead == null && t == null && ++lost > 60 || t == null && lead != null && lead.gone()) {
                vanish(null);
                return;
            }
            if (t == null && lead != null && lead.getTarget() != null) setTarget(lead.getTarget());
        }
        if (state() == BOW && t == null) {
            if (++bent >= 22) {
                bent = 0;
                setState(IDLE);
            }
        } else bent = 0;
        if (state() == STRIKE && t == null && swing < 0 && ++bent > SWING) setState(IDLE);
        if (t == null && watch != null) getLookControl().setLookAt(watch, 40, 40);
        if (wait > 0) wait--;
        if (swing >= 0) {
            swing++;
            if (t != null) getLookControl().setLookAt(t, 40, 40);
            if (swing == LANDS && t != null && t.isAlive() && distanceTo(t) < REACH + 0.5 && doHurtTarget(t)) {
                blows++;
                if (t instanceof ServerPlayer p && t == d && blows >= 3 && Karma.maySteal() && random.nextInt(3) == 0) take(p);
            }
            if (swing >= SWING) {
                swing = -1;
                setState(IDLE);
            }
            return;
        }
        if (t == null || !t.isAlive()) return;
        getLookControl().setLookAt(t, 30, 30);
        if (tickCount % 5 == 0) getNavigation().moveTo(t, 1.15);
        if (wait == 0 && distanceTo(t) < REACH && hasLineOfSight(t)) {
            getNavigation().stop();
            swing = 0;
            wait = AGAIN + random.nextInt(10);
            setState(STRIKE);
            playSound(ModSounds.INDEX_CLUB.get(), 0.9f, 0.95f + random.nextFloat() * 0.1f);
        }
    }

    /** They're leaving: whatever's been taken off them goes with them, for the next one to have. */
    static void leaving(ServerPlayer p) {
        for (ServerLevel l : p.server.getAllLevels())
            for (var e : l.getAllEntities()) if (e instanceof Proselyte c && !c.taken.isEmpty() && p.getUUID().equals(c.debtor)) {
                for (ItemStack s : c.taken) Karma.taken(p, s);
                c.taken.clear();
            }
    }

    /** Gone, with whatever it had (the next one to come has it). */
    void vanish(@Nullable ServerPlayer from) {
        if (from != null) for (ItemStack s : taken) Karma.taken(from, s);
        else if (!taken.isEmpty()) for (ItemStack s : taken) spawnAtLocation(s);               // (nobody to keep it for)
        taken.clear();
        ((ServerLevel) level()).sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1, getZ(), 20, 0.3, 0.6, 0.3, 0.03);
        playSound(ModSounds.INDEX_INK.get(), 1, 1);
        discard();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource src, boolean byPlayer) {
        super.dropCustomDeathLoot(level, src, byPlayer);
        for (ItemStack s : taken) {
            ItemEntity it = spawnAtLocation(s);
            if (it != null) it.setUnlimitedLifetime();
        }
        taken.clear();
        if (byPlayer && (debtor == null || random.nextInt(6) == 0)) spawnAtLocation(new ItemStack(Index.BLINDFOLD.get()));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putByte("look", entityData.get(LOOK));
        t.putInt("odd", odd);
        t.putInt("away", away);
        if (debtor != null) t.putUUID("debtor", debtor);
        ListTag l = new ListTag();
        for (ItemStack s : taken) l.add(s.save(registryAccess(), new CompoundTag()));
        t.put("taken", l);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        setLook(t.getByte("look"));
        odd = t.contains("odd") ? t.getInt("odd") : -1;
        away = t.contains("away") ? t.getInt("away") : -1;
        debtor = t.hasUUID("debtor") ? t.getUUID("debtor") : null;
        taken.clear();
        for (Tag x : t.getList("taken", Tag.TAG_COMPOUND)) ItemStack.parse(registryAccess(), x).ifPresent(taken::add);
    }
}
