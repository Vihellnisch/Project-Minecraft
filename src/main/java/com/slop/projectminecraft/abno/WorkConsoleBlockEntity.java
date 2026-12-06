package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.network.ConsoleStatePayload;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The work console beside a containment unit: it knows its abnormality, the unit (its corners and the spot he stands on), the
 * tank's glass, the Extraction terminal and the ruin's extent. All written when the ruin generates. While loaded it keeps him
 * in his unit (or reforms him from his egg when the time comes), keeps the tank's glass filled to the world's Enkephalin, and
 * runs the work done on him: 15 boxes, each a roll of the work's success rate; the result pays PE, Normal and Bad lower the
 * Qliphoth counter, and at 0 he fires a shot straight across the ruin.
 */
public class WorkConsoleBlockEntity extends BlockEntity {
    public static final byte CONTAINED = 0, EGG = 1;
    public static final byte INSTINCT = 1, INSIGHT = 2, REPRESSION = 3, TALK = 4, REQUEST = 5, SUPPRESS = 6, OPEN = 0, ATTACHMENT = 7;
    public static final int BOXES = 15;
    /**
     * Old worlds' one-time unit rebuilds (units 1, 3, 4, 5) from Der Freischütz's console. Off since the corridor was widened (the
     * units moved east): in a ruin generated before that they'd build off the old layout. Back on with the structure rework.
     */
    public static final boolean RETROFIT_UNITS = false;

    String abno = "freischutz";
    BlockPos cellA, cellB, home, terminal, ruinA, ruinB;
    final List<BlockPos> glass = new ArrayList<>();
    int qliphoth = 3;
    byte state = CONTAINED;

    /** What this console's abnormality is: its works, rates, Qliphoth rules and resident ({@link AbnoProfile}). */
    public AbnoProfile profile() {
        return AbnoProfile.get(abno);
    }
    long reformAt;
    /** The same moment by the day clock, so /time add (which moves only the day clock) brings him back sooner too. */
    long reformDayAt = Long.MAX_VALUE;

    /** Ticks until the egg reforms: game time or the day clock, whichever has gone further. */
    long reformLeft(ServerLevel level) {
        long byGame = reformAt - level.getGameTime();
        long byDay = reformDayAt == Long.MAX_VALUE ? byGame : reformDayAt - level.getDayTime();
        return Math.max(0, Math.min(byGame, byDay));
    }
    /** The fill last drawn on the glass (12 steps over 3 layers); -1 = draw it again. */
    private int drawn = -1;
    /** Whether the ruin has its Extraction Department (new ruins are built with it; old ones get it on the console's first run). */
    boolean extractRoom;
    /** Whether the ruin has The Dreaming Current's unit (the same: old ruins get it from Der Freischütz's console). */
    boolean dreamRoom;
    /** Whether One Sin's chapel has been built into this console's ruin (old worlds get it once). */
    boolean oneSinRoom, scorchedRoom, mountainRoom;
    /** Whether the records room has its PC and Enkephalin tap (old ruins get them in place of the lectern, from Der Freischütz's console). */
    boolean pcRoom;
    /** The abnormality's own saved state (its profile reads and writes it: candy fed today and such). */
    public final CompoundTag data = new CompoundTag();
    /** What the abnormality is doing outside its unit (a breach), run by this console; and one saved, to tidy up after on load. */
    ConsoleEvent event;
    private CompoundTag eventTag;
    /** The work under way: its rate bonus and how many boxes it runs (its profile sets them when it starts). */
    private float workBonus;
    private int workBoxes = BOXES;

    // the work under way (not saved: an unfinished work is lost with the chunk)
    private UUID worker;
    /** Everyone at work on a console right now (Scorched Girl never marks them). */
    public static final java.util.Set<UUID> WORKING = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private byte work;
    private int boxes, successes;
    private long nextBox, cooldownUntil;
    private byte lastResult = -1;
    private int lastPe;
    private long boxMask;
    /** A shot waiting to fire (Qliphoth meltdown): when, and its two ends. */
    private long shotAt = -1;
    private Vec3 shotA, shotB;
    private float shotDamage;
    private UUID shotSpares;
    /** The suppression under way (not saved: an unloaded chunk ends it), and the window to confirm one. */
    FreischutzFight fight;
    /** A fight saved with the console, picked up again on its first tick. */
    private CompoundTag fightTag;
    private long confirmUntil;
    /** A Request under way: who asked (they are looking through the scope), until when. */
    private UUID requester;
    private long requestUntil;

    public WorkConsoleBlockEntity(BlockPos pos, BlockState s) {
        super(AbnoBlockEntities.WORK_CONSOLE.get(), pos, s);
    }

    /** Written by the ruin as it generates. */
    public void setup(String abno, BlockPos cellA, BlockPos cellB, BlockPos home, BlockPos terminal, List<BlockPos> glass, BlockPos ruinA, BlockPos ruinB) {
        this.abno = abno;
        this.qliphoth = AbnoProfile.get(abno).maxQliphoth;
        this.cellA = cellA;
        this.cellB = cellB;
        this.home = home;
        this.terminal = terminal;
        this.ruinA = ruinA;
        this.ruinB = ruinB;
        this.glass.clear();
        this.glass.addAll(glass);
        this.extractRoom = true;
        this.dreamRoom = true;
        this.oneSinRoom = true;
        this.scorchedRoom = true;
        this.mountainRoom = true;
        this.pcRoom = true;
        setChanged();
    }

    public AABB cell() {
        return AABB.encapsulatingFullBlocks(cellA, cellB);
    }

    public String abno() {
        return abno;
    }

    public int qliphoth() {
        return qliphoth;
    }

    public byte state() {
        return state;
    }

    public BlockPos home() {
        return home;
    }

    public FreischutzFight fight() {
        return fight;
    }

    /** Consoles loaded in any world (the Backward Clock rewinds every breach in its world). */
    public static final java.util.Set<WorkConsoleBlockEntity> LOADED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) LOADED.add(this);
    }

    /**
     * The Backward Clock: a breach in progress here ends as if it never happened (its own "stopped" ending: home, counters
     * full, no reward); Der Freischuetz's fight too (he's gone from the ruin, and stands again in his unit). True if anything
     * was rewound.
     */
    public boolean rewind() {
        boolean any = false;
        if (fight != null) {
            var boss = fight.bossEntity();
            fight.doors(true);
            fight.lights(false);
            fight.abort();
            if (boss != null) boss.discard();
            fight = null;
            any = true;
        }
        if (event != null) {
            event.stop();
            event = null;
            any = true;
        }
        if (any) {
            resetQliphoth();
            setChanged();
        }
        return any;
    }

    /** Whether a breach (or Der Freischuetz's fight) is going on here. */
    public boolean breached() {
        return fight != null || event != null;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level == null || level.isClientSide) return;
        LOADED.remove(this);
        if (worker != null) WORKING.remove(worker);
        if (fight != null) {
            fight.abort();
            fight = null;
        }
        if (event != null) {
            // unloading: the chunk is saved already (its "Event" tag tidies up on the next load), so touch no blocks now
            if (unloading) event.unloaded();
            else event.stop();
            event = null;
        }
    }

    /** Set when the chunk unloads (then setRemoved must not touch blocks: neighbours may be unloading too). */
    private boolean unloading;

    @Override
    public void onChunkUnloaded() {
        unloading = true;
        super.onChunkUnloaded();
    }

    /** The first tick after loading, for {@link #entitiesReady}. */
    private long firstTick = -1;

    /**
     * Whether a saved fight or breach can be tidied up yet: the block entity ticks before the chunks' entities are in, and
     * tidying then can't find the one that was out (it's left stranded and a second one spawns in the unit). Waits for the
     * unit's entities and two seconds (the rest of the ruin's), at most 20 seconds.
     */
    boolean entitiesReady(ServerLevel sl) {
        long now = sl.getGameTime();
        if (firstTick < 0) firstTick = now;
        long waited = now - firstTick;
        return waited > 400 || (waited >= 40 && sl.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(home)));
    }

    /** Starts something outside the unit (a breach). */
    public void startEvent(ConsoleEvent e) {
        if (event != null) event.stop();
        else if (level instanceof ServerLevel sl) Enkephalin.get(sl).log(sl.getServer(), profile().name + " breached containment.");
        event = e;
        setChanged();
    }

    public ConsoleEvent event() {
        return event;
    }

    /** Qliphoth back to full (a breach is over). */
    public void resetQliphoth() {
        qliphoth = profile().maxQliphoth;
        setChanged();
    }

    public BlockPos ruinA() {
        return ruinA;
    }

    public BlockPos ruinB() {
        return ruinB;
    }

    /** Boxes done well in the work under way (or the last one). */
    public int successes() {
        return successes;
    }

    public boolean working() {
        return worker != null;
    }

    /** Who is working here now (or null). */
    public UUID worker() {
        return worker;
    }

    /**
     * Something outside a work's result costs a Qliphoth point (the Mountain's: a hurt worker, a death): at 0 the counter is
     * back to full and the abnormality's meltdown runs.
     */
    public void lowerQliphoth(ServerLevel level) {
        if (event != null) return;
        qliphoth--;
        if (qliphoth <= 0) {
            qliphoth = profile().maxQliphoth;
            profile().meltdown(this, level);
        }
        setChanged();
    }

    /** Beaten: he leaves only his egg on his spot, and stands again after {@code ticks}. */
    public void toEgg(ServerLevel level, long ticks) {
        for (Freischutz f : level.getEntitiesOfClass(Freischutz.class, cell())) f.discard();
        // the egg's gem faces the unit's front (the window and the door)
        int dx = cellA.getX() - home.getX(), dz = cellA.getZ() - home.getZ();
        net.minecraft.core.Direction front = Math.abs(dx) >= Math.abs(dz) ? (dx < 0 ? net.minecraft.core.Direction.WEST : net.minecraft.core.Direction.EAST)
                : (dz < 0 ? net.minecraft.core.Direction.NORTH : net.minecraft.core.Direction.SOUTH);
        level.setBlock(home, LCorpBlocks.FREISCHUTZ_EGG.get().defaultBlockState().setValue(LCorpBlocks.Facing.FACING, front), Block.UPDATE_ALL);
        state = EGG;
        reformAt = level.getGameTime() + ticks;
        reformDayAt = level.getDayTime() + ticks;
        setChanged();
    }

    // ------------------------------------------------------------------ the work

    /** Der Freischütz's success rate for one box (his profile's; other abnormalities use their own {@link #profile()}). */
    public static float rate(byte work, int obs) {
        return FreischutzProfile.INSTANCE.rate(work, obs);
    }

    /** Ticks between boxes: quicker at observation 1 and 3. */
    static int boxTicks(int obs) {
        return obs >= 3 ? 6 : obs >= 1 ? 8 : 10;
    }

    /** What a player asked of the console (from the screen). */
    public void action(ServerPlayer p, byte what) {
        if (!(level instanceof ServerLevel sl) || home == null) return;
        if (p.distanceToSqr(worldPosition.getCenter()) > 64) return;
        if (fight != null && what != OPEN && what != TALK) {
            p.displayClientMessage(Component.literal("He's being suppressed.").withStyle(ChatFormatting.RED), true);
            return;
        }
        AbnoProfile prof = profile();
        if (what == SUPPRESS && !prof.hasSuppress() || what == TALK && !prof.hasTalk()) return;
        if (event != null && what != OPEN) {
            p.displayClientMessage(Component.literal("It has breached. Suppress it first.").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (what == SUPPRESS && state == CONTAINED && worker == null) {
            if (sl.getGameTime() < confirmUntil) {
                confirmUntil = 0;
                p.closeContainer();
                Enkephalin.get(sl).log(sl.getServer(), "Suppression of " + prof.name + " began.");
                if (prof instanceof FreischutzProfile) {
                    fight = new FreischutzFight(this, sl);
                    fight.start();
                } else {
                    // let out on purpose: its breach, exactly as if the counter hit 0 (and its suppression pays the same)
                    com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("{}: breached on purpose by {}", abno, p.getGameProfile().getName());
                    qliphoth = prof.maxQliphoth;
                    prof.meltdown(this, sl);
                    setChanged();
                }
                return;
            }
            confirmUntil = sl.getGameTime() + 80;
            p.displayClientMessage(Component.literal(prof instanceof FreischutzProfile ? "Suppress Der Freischütz? Press Suppress again to begin."
                    : "Release " + prof.name + " to suppress it? Press Suppress again: it breaches.").withStyle(ChatFormatting.GOLD), true);
            sl.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.5f);
            return;
        }
        if (what == TALK) {
            FreischutzTalk.say(p, this, Enkephalin.get(sl));
        } else if (what == REQUEST && prof.work(REQUEST) != null && state == CONTAINED && worker == null && sl.getGameTime() >= cooldownUntil) {
            Enkephalin e = Enkephalin.get(sl);
            int cost = requestCost(e);
            if (e.amount() < cost) {
                p.displayClientMessage(Component.literal("Not enough Enkephalin: a Request costs " + cost + " PE.").withStyle(ChatFormatting.RED), true);
            } else {
                // he lends you his eye: the scope opens, and you have 30 seconds to name the target
                requester = p.getUUID();
                requestUntil = sl.getGameTime() + 600;
                PacketDistributor.sendToPlayer(p, new com.slop.projectminecraft.network.RequestScopePayload(worldPosition, cost));
                sl.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.7f, 0.7f);
                return;
            }
        } else if (what != REQUEST && prof.work(what) != null && state == CONTAINED && worker == null && sl.getGameTime() >= cooldownUntil) {
            worker = p.getUUID();
            WORKING.add(worker);
            work = what;
            workBonus = prof.workStart(this, sl, p, what);
            if (event != null || fight != null) {
                WORKING.remove(worker);
                worker = null;
                sendState(p, false);
                return;
            }
            workBoxes = Math.max(1, Math.min(BOXES, prof.workBoxes(this, sl, p, what)));
            boxes = successes = 0;
            boxMask = 0;
            lastResult = -1;
            nextBox = sl.getGameTime() + 10;
            sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6f, 1.6f);
        }
        sendState(p, what == OPEN);
    }

    void tickWork(ServerLevel level) {
        if (worker == null || level.getGameTime() < nextBox) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(worker);
        Enkephalin e = Enkephalin.get(level);
        int obs = e.observation(abno);
        // walking away (or leaving) fails what's left of the work
        boolean there = p != null && p.isAlive() && p.level() == level && p.distanceToSqr(worldPosition.getCenter()) <= 36;
        float r = profile().rate(work, obs);
        // the Work Accuracy upgrade: +4% a box for each level (a work that never takes still never takes)
        float acc = 0.04f * e.upgrade("work_accuracy");
        boolean ok = there && (profile().forcesSuccess(this) || level.random.nextFloat() < (r <= 0 ? 0 : Math.min(0.95f, r + workBonus + acc)));
        if (ok) {
            successes++;
            boxMask |= 1L << boxes;
            // a spark in his unit for each box done well
            Vec3 c = Vec3.atCenterOf(home).add(0, 1.2, 0);
            level.sendParticles(new DustParticleOptions(new Vector3f(0.4f, 0.75f, 1.0f), 1.2f), c.x, c.y, c.z, 6, 0.8, 0.8, 0.8, 0);
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.35f, 1.4f + boxes * 0.03f);
        } else if (there) {
            // a failed box hurts: his Black reaches body and mind
            p.hurt(level.damageSources().magic(), 1.0f);
            p.causeFoodExhaustion(1.5f);
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.4f, 0.6f);
        }
        profile().workBox(this, level, p, boxes, ok);
        boxes++;
        // the Work Speed upgrade: 15% quicker boxes for each level
        nextBox = level.getGameTime() + Math.max(3, Math.round(boxTicks(obs) * (1 - 0.15f * e.upgrade("work_speed"))));
        if (boxes >= workBoxes) finishWork(level, p, e);
        else if (p != null) sendState(p, false);
    }

    void finishWork(ServerLevel level, ServerPlayer p, Enkephalin e) {
        int obsBefore = e.observation(abno);
        lastResult = (byte) (successes >= 12 ? 2 : successes >= 7 ? 1 : 0);
        lastPe = successes * Config.WORK_PE.get();
        e.add(level.getServer(), lastPe);
        e.addWorks(abno, 1);
        if (worker != null) WORKING.remove(worker);
        worker = null;
        cooldownUntil = level.getGameTime() + 200;
        AbnoProfile prof = profile();
        String[] names = {"Bad", "Normal", "Good"};
        AbnoProfile.Work wk = prof.work(work);
        e.log(level.getServer(), (wk == null ? "Work" : wk.name() + " work") + " on " + prof.name + ": " + names[lastResult] + " (" + successes + "/" + workBoxes + ")");
        if (p != null) {
            // experience: one point a box done well, and a bonus for the result
            int xp = (int) Math.round((successes + (lastResult == 2 ? 8 : lastResult == 1 ? 3 : 0)) * Config.WORK_XP.get());
            if (xp > 0) p.giveExperiencePoints(xp);
            ChatFormatting[] colors = {ChatFormatting.RED, ChatFormatting.YELLOW, ChatFormatting.GREEN};
            p.displayClientMessage(Component.literal("Work result: " + names[lastResult] + " (" + successes + "/" + workBoxes + ")  +" + lastPe + " PE"
                    + (xp > 0 ? "  +" + xp + " XP" : "")).withStyle(colors[lastResult]), true);
        }
        prof.workEnd(this, level, p, work, lastResult);
        boolean lowers = event == null && fight == null && prof.lowersQliphoth(lastResult, p);
        // the Qliphoth Stabilizer upgrade: 25% a level that the counter holds
        if (lowers && level.random.nextFloat() < 0.25f * e.upgrade("qliphoth_stabilizer")) {
            lowers = false;
            if (p != null) p.sendSystemMessage(Component.literal("Qliphoth Stabilizer: the counter held.").withStyle(ChatFormatting.AQUA));
        }
        if (lowers) {
            qliphoth--;
            if (qliphoth <= 0) {
                qliphoth = prof.maxQliphoth;
                prof.meltdown(this, level);
            }
        }
        setChanged();
        if (p != null) {
            prof.giftRoll(this, level, p, lastResult, obsBefore);
            if (e.observation(abno) > obsBefore)
                p.sendSystemMessage(Component.literal("Observation level " + e.observation(abno) + " reached.").withStyle(ChatFormatting.AQUA));
            sendState(p, false);
        }
    }

    /** Raises (or lowers) the Qliphoth counter, kept within 1 and the abnormality's most. */
    public void addQliphoth(int n) {
        qliphoth = Math.max(1, Math.min(profile().maxQliphoth, qliphoth + n));
        setChanged();
    }

    /** Ready for the next work at once (tours). */
    public void resetCooldown() {
        cooldownUntil = 0;
    }

    /** A Request's price: a tenth of the world's Enkephalin, at least 10. */
    public static int requestCost(Enkephalin e) {
        return Math.max(10, e.amount() / 10);
    }

    /**
     * The Request is made (or called off): the asker named a target by looking at it through the scope. The bullet comes out
     * of a portal a few blocks short of the target and pierces straight on through it, along the asker's line of sight laid
     * flat, hitting everything on the way (the asker excepted). Every 7th Request a player makes goes where he pleases instead
     * (somewhere in the ruin) and costs a Qliphoth; a player's first 7th earns them his pipe.
     */
    public void requestFire(ServerPlayer p, boolean fire, Vec3 eye, Vec3 look) {
        if (!(level instanceof ServerLevel sl) || !p.getUUID().equals(requester)) return;
        if (!Double.isFinite(look.x) || !Double.isFinite(look.y) || !Double.isFinite(look.z) || look.lengthSqr() < 1e-6) look = p.getLookAngle();
        requester = null;
        if (!fire || sl.getGameTime() > requestUntil) {
            sendState(p, false);
            return;
        }
        Enkephalin e = Enkephalin.get(sl);
        int cost = requestCost(e);
        if (!e.spend(sl.getServer(), cost)) {
            p.displayClientMessage(Component.literal("Not enough Enkephalin: a Request costs " + cost + " PE.").withStyle(ChatFormatting.RED), true);
            return;
        }
        int n = e.addRequest(p.getUUID());
        e.addWorks(abno, 1);
        cooldownUntil = sl.getGameTime() + 200;
        float dmg = Config.REQUEST_DAMAGE.get().floatValue();
        if (n % 7 == 0) {
            Vec3[] line = randomLine(sl);
            if (line != null) aim(sl, line[0], line[1], 30, dmg, null, "The seventh bullet goes where he pleases.");
            // it costs a Qliphoth (at 0 it is back to 3: this shot was the meltdown)
            qliphoth = qliphoth - 1 <= 0 ? profile().maxQliphoth : qliphoth - 1;
            p.sendSystemMessage(Component.literal("Der Freischütz: ").withStyle(ChatFormatting.BLUE)
                    .append(Component.literal("\"Six were yours. This one is mine.\"").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
            if (e.givePipe(p.getUUID())) {
                ItemStack pipe = new ItemStack(AbnoItems.DARKFLAME_PIPE.get());
                if (!p.getInventory().add(pipe)) p.drop(pipe, false);
                p.sendSystemMessage(Component.literal("Der Freischütz: ").withStyle(ChatFormatting.BLUE)
                        .append(Component.literal("\"Seven deals, and you're still breathing. A smoke for the road.\"").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
            }
        } else {
            // what the asker was looking at: the first creature on their line of sight, else the block, else 96 blocks out
            Vec3 dir = look.normalize(), far = eye.add(dir.scale(128));
            net.minecraft.world.phys.BlockHitResult block = com.slop.projectminecraft.arsenal.WeaponMath.clip(sl, new net.minecraft.world.level.ClipContext(eye, far,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            Vec3 end = block.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? eye.add(dir.scale(96)) : block.getLocation();
            net.minecraft.world.phys.EntityHitResult hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(sl, p, eye, end,
                    new AABB(eye, end).inflate(1.0), en -> en instanceof LivingEntity && en.isAlive() && en != p, 0.3f);
            Vec3 target = hit != null ? hit.getEntity().position().add(0, hit.getEntity().getBbHeight() * 0.55, 0) : end;
            Vec3 flat = new Vec3(dir.x, 0, dir.z);
            flat = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : flat.normalize();
            aim(sl, target.subtract(flat.scale(6)), target.add(flat.scale(58)), 20, dmg, p.getUUID(), null);
        }
        p.displayClientMessage(Component.literal("Request made  -" + cost + " PE").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        setChanged();
    }

    /** A straight line across the ruin, along x or z, at chest height, either way. */
    Vec3[] randomLine(ServerLevel level) {
        if (ruinA == null) return null;
        AABB r = AABB.encapsulatingFullBlocks(ruinA, ruinB);
        double y = Math.min(r.minY, r.maxY) + 1.5;
        boolean alongX = level.random.nextBoolean();
        double cx = r.minX + 1 + level.random.nextDouble() * (r.getXsize() - 2), cz = r.minZ + 1 + level.random.nextDouble() * (r.getZsize() - 2);
        Vec3 a = alongX ? new Vec3(r.minX, y, cz) : new Vec3(cx, y, r.minZ), b = alongX ? new Vec3(r.maxX, y, cz) : new Vec3(cx, y, r.maxZ);
        return level.random.nextBoolean() ? new Vec3[]{a, b} : new Vec3[]{b, a};
    }

    /** Qliphoth meltdown: an alarm, and after a moment a shot straight across the ruin, along a line shown first. */
    public void meltdown(ServerLevel level) {
        if (ruinA == null) return;
        AABB r = AABB.encapsulatingFullBlocks(ruinA, ruinB);
        double y = Math.min(r.minY, r.maxY) + 1.5;
        boolean alongX = level.random.nextBoolean();
        double cx = r.minX + 1 + level.random.nextDouble() * (r.getXsize() - 2), cz = r.minZ + 1 + level.random.nextDouble() * (r.getZsize() - 2);
        shotA = alongX ? new Vec3(r.minX, y, cz) : new Vec3(cx, y, r.minZ);
        shotB = alongX ? new Vec3(r.maxX, y, cz) : new Vec3(cx, y, r.maxZ);
        if (level.random.nextBoolean()) {
            Vec3 t = shotA;
            shotA = shotB;
            shotB = t;
        }
        aim(level, shotA, shotB);
    }

    /** The meltdown's shot along a to b: the circles open, and in 2 seconds the bullet flies. */
    public void aim(ServerLevel level, Vec3 a, Vec3 b) {
        aim(level, a, b, 40, Config.SHOT_DAMAGE.get().floatValue(), null, "Qliphoth meltdown: Der Freischütz takes aim.");
    }

    /** A shot along a to b after {@code warm} ticks of circles opening; {@code spares} is never hit; {@code warn} is told to those in the ruin. */
    public void aim(ServerLevel level, Vec3 a, Vec3 b, int warm, float damage, UUID spares, String warn) {
        AABB r = ruinA == null ? new AABB(a, b) : AABB.encapsulatingFullBlocks(ruinA, ruinB);
        shotA = a;
        shotB = b;
        shotAt = level.getGameTime() + warm;
        shotDamage = damage;
        shotSpares = spares;
        Vec3 mid = shotA.add(shotB).scale(0.5);
        // the circles and the bullet are drawn by the clients (anyone in the ruin, or near the line)
        com.slop.projectminecraft.network.MagicShotPayload fx = new com.slop.projectminecraft.network.MagicShotPayload(shotA, shotB, warm, 6, 4);
        for (ServerPlayer sp : level.players())
            if (r.inflate(48).contains(sp.position()) || sp.position().distanceTo(mid) < 96) PacketDistributor.sendToPlayer(sp, fx);
        level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 3.0f, 0.5f);
        if (warn != null) for (ServerPlayer sp : level.players())
            if (r.inflate(8).contains(sp.position())) sp.displayClientMessage(Component.literal(warn).withStyle(ChatFormatting.RED), true);
    }

    void tickShot(ServerLevel level) {
        if (shotAt < 0) return;
        long t = level.getGameTime();
        Vec3 d = shotB.subtract(shotA);
        double len = d.length();
        Vec3 u = d.normalize();
        if (t < shotAt) {
            // a faint line shows where it will go (the circles are the clients')
            if (t % 6 == 0)
                for (double s = 0; s < len; s += 1.2)
                    level.sendParticles(new DustParticleOptions(new Vector3f(0.3f, 0.5f, 1.0f), 0.9f), shotA.x + u.x * s, shotA.y + u.y * s, shotA.z + u.z * s, 1, 0, 0, 0, 0);
            return;
        }
        shotAt = -1;
        level.playSound(null, shotA.x, shotA.y, shotA.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 2.5f, 1.6f);
        AABB along = new AABB(shotA, shotB).inflate(1.0);
        for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, along, v -> !(v instanceof Freischutz) && v.isAlive() && !v.getUUID().equals(shotSpares))) {
            Vec3 c = v.position().add(0, v.getBbHeight() / 2, 0);
            double along2 = c.subtract(shotA).dot(u);
            Vec3 near = shotA.add(u.scale(along2));
            if (c.distanceTo(near) < 0.9 + v.getBbWidth() / 2) v.hurt(level.damageSources().magic(), shotDamage);
        }
    }

    /** The screen's view of the console (and, with {@code open}, the screen opens). */
    public void sendState(ServerPlayer p, boolean open) {
        if (!(level instanceof ServerLevel sl)) return;
        Enkephalin e = Enkephalin.get(sl);
        int cooldown = (int) Math.max(0, cooldownUntil - sl.getGameTime());
        long reform = state == EGG ? reformLeft(sl) : 0;
        PacketDistributor.sendToPlayer(p, new ConsoleStatePayload(worldPosition, open, abno, qliphoth, e.works(abno), e.observation(abno), state,
                working() ? (worker.equals(p.getUUID()) ? work : (byte) -2) : 0, boxes, successes, boxMask, cooldown, lastResult, lastPe, e.amount(), (int) Math.min(Integer.MAX_VALUE, reform),
                working() ? profile().forcesSuccess(this) : profile().confessing(this, sl)));
    }

    // ------------------------------------------------------------------ ticking

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState s, WorkConsoleBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || be.home == null) return;
        be.tickWork(sl);
        be.tickShot(sl);
        boolean ready = (be.fightTag == null && be.eventTag == null) || be.entitiesReady(sl);
        if (be.fightTag != null && ready) {
            if (be.fight == null && be.state == CONTAINED) {
                // unloaded because everyone left (time passed while it was saved): the suppression failed, as if they'd
                // walked out. A world closed and opened again passes no time, so the fight goes on.
                long gone = sl.getGameTime() - be.fightTag.getLong("SavedAt");
                FreischutzFight f = FreischutzFight.resume(be, sl, be.fightTag);
                if (gone > 100) f.end(false);
                else be.fight = f;
            }
            be.fightTag = null;
        }
        if (be.fight != null && !be.fight.tick()) {
            be.fight = null;
            be.setChanged();
        }
        if (be.fight != null && level.getGameTime() % 20 == 0) be.setChanged();
        if (be.eventTag != null && ready) {
            be.profile().resumeEvent(be, sl, be.eventTag);
            be.eventTag = null;
        }
        if (be.event != null && !be.event.tick()) {
            be.event = null;
            be.setChanged();
        }
        if ((level.getGameTime() + pos.asLong()) % 20 != 0) return;
        if (!be.extractRoom && com.slop.projectminecraft.ruins.LCorpRuinsPiece.retrofit(sl, pos)) {
            be.extractRoom = true;
            be.setChanged();
        }
        if (RETROFIT_UNITS && !be.dreamRoom && "freischutz".equals(be.abno) && com.slop.projectminecraft.ruins.LCorpRuinsPiece.retrofitDreaming(sl, pos)) {
            be.dreamRoom = true;
            be.setChanged();
        }
        if (RETROFIT_UNITS && !be.oneSinRoom && "freischutz".equals(be.abno) && com.slop.projectminecraft.ruins.LCorpRuinsPiece.retrofitOneSin(sl, pos)) {
            be.oneSinRoom = true;
            be.setChanged();
        }
        if (RETROFIT_UNITS && !be.scorchedRoom && "freischutz".equals(be.abno) && com.slop.projectminecraft.ruins.LCorpRuinsPiece.retrofitScorched(sl, pos)) {
            be.scorchedRoom = true;
            be.setChanged();
        }
        if (RETROFIT_UNITS && be.scorchedRoom && !be.mountainRoom && "freischutz".equals(be.abno) && com.slop.projectminecraft.ruins.LCorpRuinsPiece.retrofitMountain(sl, pos)) {
            be.mountainRoom = true;
            be.setChanged();
        }
        if (!be.pcRoom && "freischutz".equals(be.abno) && com.slop.projectminecraft.ruins.LCorpRuinsPiece.retrofitPc(sl, pos)) {
            be.pcRoom = true;
            be.setChanged();
        }
        be.tickUnit(sl);
        be.drawTank(sl);
    }

    void tickUnit(ServerLevel level) {
        if (!level.isLoaded(home)) return;
        if (state == EGG) {
            if (reformLeft(level) > 0) return;
            // the egg cracks and he stands again
            if (level.getBlockState(home).is(LCorpBlocks.FREISCHUTZ_EGG.get())) level.destroyBlock(home, false);
            state = CONTAINED;
            qliphoth = profile().maxQliphoth;
            setChanged();
        }
        // the one already there learns whose he is (saved before consoles knew)
        // mid-fight he's out in the ruin somewhere: the fight keeps track of him
        if (fightTag != null || (fight != null && fight.bossEntity() != null)) return;
        if (event != null || eventTag != null) return;
        // only once the unit's saved entities are in (they load after the blocks): else it looks empty and gets a second one
        if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(home))) return;
        AABB cell = cell();
        // strays: one of its kind out in the ruin with nothing running here. A breach's chunk can load after this one has
        // tidied up (you died mid-breach and came back from the other side), so the tidy-up never found it and a fresh one
        // was put in the unit: the old one stood frozen where it was, one more every time. Checked every second, so it goes
        // as soon as its chunk is in (the unit gets a fresh one if it's empty).
        if (ruinA != null && ruinB != null) {
            AABB ruin = new AABB(Vec3.atLowerCornerOf(ruinA), Vec3.atLowerCornerOf(ruinB)).inflate(1, 0, 1).expandTowards(0, 8, 0).minmax(cell).inflate(4, 2, 4);
            // another unit of its kind close by (a neighbouring ruin, whose box overlaps this one) owns what's in its cell, and
            // its breach is out on purpose: neither is a stray (taking them made the two units fight over one every second and
            // ended that breach with nothing dropped)
            if (!kinBusy(level)) for (var stray : level.getEntitiesOfClass(profile().resident(), ruin, e -> e.isAlive() && !cell.contains(e.position()) && !inKinCell(level, e.position()))) {
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("{}: a stray out in its ruin at {}, removed", abno, stray.blockPosition().toShortString());
                stray.discard();
            }
        }
        var residents = level.getEntitiesOfClass(profile().resident(), cell);
        for (int i = 1; i < residents.size(); i++) residents.get(i).discard();   // one is enough (an old duplicate)
        // the ones that sit still: back on their spot if they're off it (left by the door when a breach was cut short)
        if (profile().staysPut() && !residents.isEmpty()) {
            var r = residents.get(0);
            Vec3 h = Vec3.atBottomCenterOf(home);
            double dx = r.getX() - h.x, dz = r.getZ() - h.z;
            if (dx * dx + dz * dz > 0.36 || Math.abs(r.getY() - h.y) > 1.5) {
                com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("{}: off its spot at {}, put back", abno, r.blockPosition().toShortString());
                r.moveTo(h.x, h.y, h.z, r.getYRot(), 0);
                r.setDeltaMovement(Vec3.ZERO);
            }
        }
        profile().keepInUnit(this, level);
    }

    /** Whether another loaded console of this abnormality has a breach or fight running (its resident is out on purpose). */
    boolean kinBusy(ServerLevel level) {
        for (WorkConsoleBlockEntity o : LOADED)
            if (o != this && !o.isRemoved() && o.getLevel() == level && abno.equals(o.abno) && (o.event != null || o.eventTag != null || o.fight != null || o.fightTag != null)) return true;
        return false;
    }

    /** Whether {@code at} is inside the unit of another loaded console of this abnormality. */
    boolean inKinCell(ServerLevel level, Vec3 at) {
        for (WorkConsoleBlockEntity o : LOADED)
            if (o != this && !o.isRemoved() && o.getLevel() == level && abno.equals(o.abno) && o.home != null && o.cell().contains(at)) return true;
        return false;
    }

    /** The glass fills from the bottom layer up: 4 steps a layer, 12 for a full tank. */
    /** Tours: redraw the tank now. */
    public void drawnReset() {
        drawn = -1;
    }

    public void drawTankNow(ServerLevel level) {
        drawTank(level);
    }

    void drawTank(ServerLevel level) {
        if (glass.isEmpty()) return;
        int pe = Enkephalin.get(level).amount();
        // any Enkephalin at all shows in the tank (rounding hid the first ~80 PE), full only when it's full
        int steps = pe <= 0 ? 0 : Math.min(12, Math.max(1, (int) Math.ceil(pe * 12.0 / Enkephalin.capacity())));
        if (steps == drawn) return;
        int base = Integer.MAX_VALUE, topLayer = Integer.MIN_VALUE;
        for (BlockPos g : glass) {
            base = Math.min(base, g.getY());
            topLayer = Math.max(topLayer, g.getY());
        }
        boolean all = true;
        for (BlockPos g : glass) {
            if (!level.isLoaded(g)) {
                all = false;
                continue;
            }
            BlockState gs = level.getBlockState(g);
            if (!gs.is(LCorpBlocks.TANK_GLASS.get())) continue;
            int layer = g.getY() - base;
            int fill = Math.max(0, Math.min(4, steps - layer * 4)), above = g.getY() >= topLayer ? 0 : Math.max(0, Math.min(4, steps - (layer + 1) * 4));
            BlockState want = gs.setValue(LCorpBlocks.TankGlass.FILL, fill).setValue(LCorpBlocks.TankGlass.SURFACE, above == 0);
            if (want != gs) level.setBlock(g, want, Block.UPDATE_CLIENTS);
        }
        if (all) drawn = steps;
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putString("Abno", abno);
        if (fight != null && level != null) {
            CompoundTag f = fight.save();
            f.putLong("SavedAt", level.getGameTime());
            tag.put("Fight", f);
        } else if (fightTag != null) tag.put("Fight", fightTag);
        if (home != null) {
            tag.putLong("CellA", cellA.asLong());
            tag.putLong("CellB", cellB.asLong());
            tag.putLong("Home", home.asLong());
            tag.putLong("Terminal", terminal.asLong());
        }
        if (ruinA != null) {
            tag.putLong("RuinA", ruinA.asLong());
            tag.putLong("RuinB", ruinB.asLong());
        }
        ListTag gl = new ListTag();
        for (BlockPos g : glass) gl.add(LongTag.valueOf(g.asLong()));
        tag.put("Glass", gl);
        tag.putInt("Qliphoth", qliphoth);
        tag.putByte("State", state);
        tag.putLong("ReformAt", reformAt);
        tag.putLong("ReformDayAt", reformDayAt);
        tag.putBoolean("ExtractRoom", extractRoom);
        tag.putBoolean("DreamRoom", dreamRoom);
        tag.putBoolean("OneSinRoom", oneSinRoom);
        tag.putBoolean("ScorchedRoom", scorchedRoom);
        tag.putBoolean("MountainRoom", mountainRoom);
        tag.putBoolean("PcRoom", pcRoom);
        if (event != null) tag.put("Event", event.save());
        else if (eventTag != null) tag.put("Event", eventTag);
        tag.put("ProfileData", data.copy());
    }

    /** Tours: forget the records room's PC was put in, as in a world from before it. */
    public void forgetPcRoom() {
        pcRoom = false;
    }

    /** Tours: forget the Extraction Department was built, as in a world from before it. */
    public void forgetExtractionRoom() {
        extractRoom = false;
    }

    /** Tours: forget The Dreaming Current's unit was built, as in a world from before it. */
    public void forgetDreamingRoom() {
        dreamRoom = false;
    }

    public int workBoxes() {
        return workBoxes;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        abno = tag.getString("Abno");
        fightTag = tag.contains("Fight") ? tag.getCompound("Fight") : null;
        if (tag.contains("Home")) {
            cellA = BlockPos.of(tag.getLong("CellA"));
            cellB = BlockPos.of(tag.getLong("CellB"));
            home = BlockPos.of(tag.getLong("Home"));
            terminal = BlockPos.of(tag.getLong("Terminal"));
        }
        if (tag.contains("RuinA")) {
            ruinA = BlockPos.of(tag.getLong("RuinA"));
            ruinB = BlockPos.of(tag.getLong("RuinB"));
        }
        glass.clear();
        for (Tag t : tag.getList("Glass", Tag.TAG_LONG)) glass.add(BlockPos.of(((LongTag) t).getAsLong()));
        qliphoth = tag.contains("Qliphoth") ? tag.getInt("Qliphoth") : AbnoProfile.get(abno).maxQliphoth;
        state = tag.getByte("State");
        reformAt = tag.getLong("ReformAt");
        reformDayAt = tag.contains("ReformDayAt") ? tag.getLong("ReformDayAt") : Long.MAX_VALUE;
        drawn = -1;
        extractRoom = tag.getBoolean("ExtractRoom");
        dreamRoom = tag.getBoolean("DreamRoom");
        oneSinRoom = tag.getBoolean("OneSinRoom");
        scorchedRoom = tag.getBoolean("ScorchedRoom");
        mountainRoom = tag.getBoolean("MountainRoom");
        pcRoom = tag.getBoolean("PcRoom");
        eventTag = tag.contains("Event") ? tag.getCompound("Event") : null;
        for (String k : java.util.List.copyOf(data.getAllKeys())) data.remove(k);
        data.merge(tag.getCompound("ProfileData"));
    }
}
