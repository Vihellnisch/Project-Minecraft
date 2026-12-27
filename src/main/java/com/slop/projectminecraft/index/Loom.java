package com.slop.projectminecraft.index;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModSounds;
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
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The loom vault (dimension projectminecraft:loom), one to each player, under a staircase that wasn't there before ({@link Stairway}).
 * Obey five Prescripts and reach nine Grace, and a slip sends you down. Moirai, who minds the loom, explains it; Yan hears her out, gives
 * up, and distorts ({@link YanDistorted}). Dying down there keeps your things, and he'll be back on his feet the next time you come. Once
 * he's beaten she'll let you pick your own Prescript, one of three; an {@link UnsentPrescript} calls him back.
 */
public final class Loom {
    private Loom() {}

    public static final ResourceKey<Level> LOOM = ResourceKey.create(Registries.DIMENSION, ProjectMinecraft.id("loom"));
    public static final int FLOOR = 64, SPACING = 1024;
    /** What it takes to be sent down. */
    public static final int OBEYED = 5;
    static final String RETURN = "projectminecraft_loom_return", KEPT = "projectminecraft_loom_kept";
    /** Subtitles' speakers (client BossClient.SPEAKERS): projectminecraft.boss.&lt;yan, moirai&gt;.line.N. */
    public static final int YAN = 9, MOIRAI = 10;
    /** FxPayload.YAN_SCENE's: he comes apart; it's over. And the ticks in them that matter. */
    public static final int SCENE_DISTORT = 0, SCENE_END = 1, S_DISTORT = 112, S_FLASH = 138, S_HANDS = 150, S_BANNER = 182, S_LEN = 236;

    public static boolean in(Level level) {
        return level.dimension() == LOOM;
    }

    public static BlockPos center(int slot) {
        return new BlockPos(slot * SPACING, FLOOR, 0);
    }

    static int slotAt(double x) {
        return (int) Math.round(x / SPACING);
    }

    static Vec3 spot(int slot, double x, double z) {
        return new Vec3(slot * SPACING + 0.5 + x, FLOOR + 1, 0.5 + z);
    }

    @Nullable
    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(LOOM);
    }

    // =================================================================== being sent down

    /** Whether it's time they were (or were again: they've lost the slip). */
    static boolean calls(ServerPlayer p) {
        if (IndexData.obeyed(p) < OBEYED || IndexData.grace(p) < IndexData.MOST_GRACE || beaten(p) || Karma.level(p) >= 4) return false;
        return !p.getInventory().hasAnyMatching(Slip::leadsDown);
    }

    static boolean beaten(Player p) {
        return IndexData.data(p).getBoolean("yan_beaten");
    }

    /** The slip that sends them: read, it opens the staircase; and it goes on doing so. */
    static void send(ServerPlayer p) {
        ItemStack s = Slip.down(p.getName().getString());
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.loom_slip").withStyle(ChatFormatting.WHITE), true);
        Members.sound(p, ModSounds.INDEX_NOTICE.get(), 1f, 1f);
        ProjectMinecraft.LOGGER.info("Index: {} is sent down to the loom", p.getName().getString());
    }

    // =================================================================== in and out

    static CompoundTag persisted(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /** Down into {@code owner}'s vault (back out to {@code out}). */
    public static void enter(ServerPlayer p, UUID owner, Vec3 out) {
        ServerLevel to = level(p.server);
        if (to == null || in(p.level())) return;
        IndexAdvancements.grant(p, "loom");
        CompoundTag back = new CompoundTag();
        back.putString("Dim", p.level().dimension().location().toString());
        back.putDouble("X", out.x);
        back.putDouble("Y", out.y);
        back.putDouble("Z", out.z);
        back.putFloat("Yaw", p.getYRot());
        persisted(p).put(RETURN, back);
        Vaults v = Vaults.get(to);
        int slot = v.slotOf(owner);
        if (v.built.add(slot)) {
            LoomBuild.build(to, slot);
            v.setDirty();
        }
        Room r = ROOMS.computeIfAbsent(slot, Room::new);
        r.owner = owner;
        Vec3 at = spot(slot, 0, 27);
        p.teleportTo(to, at.x, at.y, at.z, 180, 0);
        p.setPortalCooldown(60);
        p.resetFallDistance();
        to.playSound(null, at.x, at.y, at.z, ModSounds.INDEX_ARRIVE.get(), SoundSource.PLAYERS, 1.2f, 1f);
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.loom_arrive").withStyle(ChatFormatting.WHITE), true);
    }

    /** Back up, to where the staircase was (or to world spawn). */
    public static void leave(ServerPlayer p) {
        MinecraftServer server = p.server;
        CompoundTag back = persisted(p).getCompound(RETURN);
        ResourceLocation dim = back.contains("Dim") ? ResourceLocation.tryParse(back.getString("Dim")) : null;
        ServerLevel to = dim == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        Vec3 out = null;
        if (to != null && !in(to)) for (int up = 0; up <= 6 && out == null; up++) {
            Vec3 q = new Vec3(back.getDouble("X"), back.getDouble("Y") + up, back.getDouble("Z"));
            if (to.noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(q))) out = q;
        }
        if (out == null) {
            to = server.overworld();
            BlockPos s = to.getSharedSpawnPos();
            out = new Vec3(s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
        }
        p.teleportTo(to, out.x, out.y, out.z, back.getFloat("Yaw"), 0);
        persisted(p).remove(RETURN);
        p.setPortalCooldown(80);
        p.resetFallDistance();
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.loom_leave").withStyle(ChatFormatting.WHITE), true);
    }

    // =================================================================== what goes on down there

    enum Part { WAITING, TALK, SCENE, FIGHT, OVER }

    /** One vault, with somebody in it. */
    static final class Room {
        final int slot;
        @Nullable UUID owner, yan, moirai, works, boss;
        Part part = Part.WAITING;
        int t, empty, k;
        /** When Moirai's pleased with them, once it's over. */
        int praise = Yan.LAST + 10;
        /** He's wanted back; they've heard it all before. */
        boolean called, heard;
        /** No talk first: he's to fight as soon as he's on his feet. */
        boolean now;
        /** Whoever was still there from the time before is gone (they can't be seen, or cleared away, till the vault's awake). */
        boolean swept;

        Room(int slot) {
            this.slot = slot;
        }
    }

    static final Map<Integer, Room> ROOMS = new HashMap<>();

    record Line(int at, int who, int line) {}

    /** What's said, and when; the shorter one is for those who've been. */
    static final Line[] TALK = {new Line(0, MOIRAI, 0), new Line(85, MOIRAI, 1), new Line(200, MOIRAI, 2), new Line(310, MOIRAI, 3), new Line(420, YAN, 0), new Line(490, MOIRAI, 4),
            new Line(575, YAN, 1), new Line(685, MOIRAI, 5), new Line(790, YAN, 2)},
            AGAIN = {new Line(0, MOIRAI, 6), new Line(80, YAN, 3)};
    static final int TALK_T = 870, AGAIN_T = 150;

    static void say(ServerLevel sl, Vec3 at, int who, int line) {
        Network.sendNear(sl, at, 48, FxPayload.at(FxPayload.BOSS_SAY, at).to(new Vec3(who, 0, 0)).data(line));
    }

    static List<ServerPlayer> players(ServerLevel sl, int slot) {
        return sl.getPlayers(p -> slotAt(p.getX()) == slot);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel sl) || !in(sl)) return;
        for (ServerPlayer p : List.copyOf(sl.players())) {
            Room r = ROOMS.computeIfAbsent(slotAt(p.getX()), Room::new);
            if (r.owner == null) r.owner = Vaults.get(sl).ownerOf(r.slot);
            if (p.isAlive() && !p.isSpectator() && !p.isOnPortalCooldown() && p.getZ() > LoomBuild.Z1 + 5.5 && r.part != Part.SCENE) leave(p);
            // (nobody falls out of it)
            else if (p.getY() < FLOOR - 6) p.teleportTo(spot(r.slot, 0, 27).x, FLOOR + 1, spot(r.slot, 0, 27).z);
        }
        ROOMS.values().removeIf(r -> !tick(sl, r));
    }

    /** False once nobody's been there for a while. */
    private static boolean tick(ServerLevel sl, Room r) {
        List<ServerPlayer> here = players(sl, r.slot);
        here.removeIf(p -> !p.isAlive());
        if (here.isEmpty()) {
            if (++r.empty < 60) return true;
            clear(sl, r.slot);
            return false;
        }
        r.empty = 0;
        r.k++;
        boolean awake = awake(sl, r.slot);
        if (!r.swept) {
            if (!awake) return true;
            clear(sl, r.slot);
            r.swept = true;
            r.k = 1;
        }
        if (awake && r.k % 20 == 1) people(sl, r, here.get(0));
        Yan yan = r.yan != null && sl.getEntity(r.yan) instanceof Yan y ? y : null;
        Moirai m = r.moirai != null && sl.getEntity(r.moirai) instanceof Moirai q ? q : null;
        switch (r.part) {
            case WAITING -> {
                if (yan == null) return true;
                if (r.now) {
                    r.now = false;
                    begin(sl, r, yan, here);
                    return true;
                }
                for (ServerPlayer p : here) if (!p.isSpectator() && p.distanceToSqr(yan) < 9 * 9) {
                    r.heard = IndexData.data(p).getBoolean("loom_heard");
                    IndexData.edit(p, t -> t.putBoolean("loom_heard", true));
                    go(r, Part.TALK);
                    return true;
                }
            }
            case TALK -> {
                if (yan == null || m == null) {
                    go(r, Part.WAITING);
                    return true;
                }
                for (Line l : r.heard ? AGAIN : TALK) if (l.at == r.t) {
                    say(sl, (l.who == YAN ? yan : m).getEyePosition(), l.who, l.line);
                    if (l.who == MOIRAI) m.setState(Moirai.TALK);
                }
                if (++r.t >= (r.heard ? AGAIN_T : TALK_T)) begin(sl, r, yan, here);
            }
            case SCENE -> scene(sl, r, yan);
            case FIGHT -> {
                if (r.boss == null || sl.getEntity(r.boss) == null) go(r, Part.OVER);
            }
            case OVER -> {
                if (r.t++ == 0 && works(sl, r) != null) works(sl, r).blue(false);
                // (once he's said all he had to; not over somebody who's with her already)
                if (r.t == r.praise && m != null && m.state() != Moirai.TALK && sl.getNearestPlayer(m, 4) == null) {
                    say(sl, m.getEyePosition(), MOIRAI, 7);
                    m.setState(Moirai.TALK);
                }
                if (r.called) go(r, Part.WAITING);
            }
        }
        return true;
    }

    /** Whether everybody's places are loaded and running: before that nobody there can be found, and they'd be put there twice. */
    private static boolean awake(ServerLevel sl, int slot) {
        for (Vec3 v : new Vec3[]{spot(slot, 0, LoomBuild.LOOM_Z), spot(slot, 3.2, -7.5), spot(slot, -2.6, -6.2), spot(slot, 0, LoomBuild.FIELD_Z)}) if (!sl.isPositionEntityTicking(BlockPos.containing(v))) return false;
        return true;
    }

    private static void go(Room r, Part p) {
        r.part = p;
        r.t = 0;
    }

    @Nullable
    private static LoomWorks works(ServerLevel sl, Room r) {
        return r.works != null && sl.getEntity(r.works) instanceof LoomWorks w ? w : null;
    }

    /** (Everybody there, and the loom; Yan only if he's still to be met, or he's been called.) */
    private static void people(ServerLevel sl, Room r, ServerPlayer p) {
        ServerPlayer owner = r.owner == null ? null : sl.getServer().getPlayerList().getPlayer(r.owner);
        if (works(sl, r) == null) {
            LoomWorks w = Index.LOOM_WORKS.get().create(sl);
            Vec3 at = spot(r.slot, 0, LoomBuild.LOOM_Z);
            w.moveTo(at.x, at.y, at.z, 0, 0);
            w.deeds(deeds(owner == null ? p : owner));
            sl.addFreshEntity(w);
            r.works = w.getUUID();
        }
        if (r.moirai == null || sl.getEntity(r.moirai) == null) r.moirai = stand(sl, Index.MOIRAI.get().create(sl), spot(r.slot, 3.2, -7.5), 18).getUUID();
        boolean wanted = r.called || owner != null && !beaten(owner);
        if (wanted && r.part == Part.WAITING && (r.yan == null || sl.getEntity(r.yan) == null)) {
            r.yan = stand(sl, Index.YAN.get().create(sl), spot(r.slot, -2.6, -6.2), -14).getUUID();
            r.called = false;
        }
    }

    static <T extends Mob> T stand(ServerLevel sl, T m, Vec3 at, float yaw) {
        m.moveTo(at.x, at.y, at.z, yaw, 0);
        m.yBodyRot = m.yHeadRot = m.yBodyRotO = m.yHeadRotO = yaw;
        m.setInvulnerable(true);
        m.setPersistenceRequired();
        if (m instanceof IndexMob x) x.kept = false;
        sl.addFreshEntity(m);
        return m;
    }

    /** An {@link UnsentPrescript} used down here. */
    static boolean call(ServerPlayer p) {
        Room r = ROOMS.get(slotAt(p.getX()));
        if (r == null || r.part != Part.OVER && (r.part != Part.WAITING || r.yan != null && p.serverLevel().getEntity(r.yan) != null)) return false;
        r.called = true;
        go(r, Part.WAITING);
        r.k = 0;
        Vec3 at = spot(r.slot, -2.6, -6.2);
        p.serverLevel().sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1, at.z, 40, 0.4, 0.8, 0.4, 0.03);
        return true;
    }

    /** (index yan: down to him, and straight to the fight, beaten before or not.) False if it's going already. */
    static boolean fight(ServerPlayer p) {
        if (!in(p.level())) enter(p, p.getUUID(), p.position());
        Room r = ROOMS.get(slotAt(p.getX()));
        if (r == null || r.part == Part.SCENE || r.part == Part.FIGHT) return false;
        r.now = true;
        r.called = r.yan == null || p.serverLevel().getEntity(r.yan) == null;
        if (r.part == Part.TALK || r.part == Part.OVER) go(r, Part.WAITING);
        return true;
    }

    /** (index yan win.) */
    static boolean win(ServerPlayer p) {
        return in(p.level()) && ROOMS.get(slotAt(p.getX())) instanceof Room r && r.boss != null && p.serverLevel().getEntity(r.boss) instanceof YanDistorted y && y.give(p);
    }

    private static void begin(ServerLevel sl, Room r, Yan yan, List<ServerPlayer> here) {
        go(r, Part.SCENE);
        yan.setState(Yan.GIVE_UP);
        Vec3 f = Vec3.directionFromRotation(0, yan.getYRot());
        for (ServerPlayer p : here) Network.sendTo(p, FxPayload.at(FxPayload.YAN_SCENE, yan.position()).to(f).data(SCENE_DISTORT));
    }

    /** He gives up, and what's inside comes out. (The camera's client/index/YanScenes.) */
    private static void scene(ServerLevel sl, Room r, @Nullable Yan yan) {
        int t = r.t++;
        YanDistorted boss = r.boss != null && sl.getEntity(r.boss) instanceof YanDistorted b ? b : null;
        if (t < S_FLASH && yan == null) {
            go(r, Part.WAITING);
            return;
        }
        if (t == 34) say(sl, yan.getEyePosition(), YAN, 4);
        if (t == 74) say(sl, yan.getEyePosition(), YAN, 5);
        if (t == S_DISTORT) {
            yan.setState(Yan.DISTORT);
            sl.playSound(null, yan.blockPosition(), ModSounds.INDEX_UNRAVEL.get(), SoundSource.HOSTILE, 1.6f, 1f);
        }
        if (t > S_DISTORT && t < S_FLASH) {
            double a = t * 0.9;
            sl.sendParticles(ParticleTypes.SQUID_INK, yan.getX() + Math.cos(a) * 1.1, yan.getY() + 0.2, yan.getZ() + Math.sin(a) * 1.1, 5, 0.2, 0.3, 0.2, 0.05);
            if (t % 6 == 0) sl.playSound(null, yan.blockPosition(), ModSounds.INDEX_CHAIN_SNAP.get(), SoundSource.HOSTILE, 0.7f, 0.8f + (t - S_DISTORT) * 0.01f);
        }
        if (t == S_FLASH) {
            boss = YanDistorted.born(sl, yan.position(), yan.getYRot(), spot(r.slot, 0, LoomBuild.FIELD_Z));
            r.boss = boss.getUUID();
            yan.discard();
            boss.place(9.5, 3.2);
            if (works(sl, r) != null) works(sl, r).blue(true);
        }
        if (boss == null) {
            if (t > S_FLASH) go(r, Part.OVER);           // (he's gone, mid-scene)
            return;
        }
        if (t == S_HANDS) boss.hands();
        if (t == S_BANNER) Network.sendNear(sl, boss.position(), 64, FxPayload.at(FxPayload.BOSS_SAY, boss.getEyePosition()).to(new Vec3(YAN, 0, 0)).data(com.slop.projectminecraft.boss.Roland.BANNER));
        if (t >= S_LEN) {
            boss.fight();
            go(r, Part.FIGHT);
            // (she steps back to the loom)
            if (r.moirai != null && sl.getEntity(r.moirai) instanceof Moirai m) m.moveTo(spot(r.slot, 5, -11).x, FLOOR + 1, spot(r.slot, 5, -11).z, 20, 0);
        }
    }

    /** One from a fight that's over (they died, or left, and the vault was put to sleep with him in it): not to have another go at whoever comes back. */
    static boolean stray(YanDistorted y) {
        if (!in(y.level())) return false;
        Room r = ROOMS.get(slotAt(y.getX()));
        return r == null || !y.getUUID().equals(r.boss);
    }

    /** Nobody left: whoever's down there goes back to where they were. */
    static void clear(ServerLevel sl, int slot) {
        for (Entity e : sl.getEntitiesOfClass(Entity.class, LoomBuild.box(slot), e -> e instanceof IndexMob || e instanceof LoomWorks)) e.discard();
    }

    // =================================================================== what's on the threads

    /** Everything they've done, as the pendulum has it. */
    static String deeds(ServerPlayer p) {
        ServerStatsCounter s = p.getStats();
        long broken = 0, eaten = 0;
        for (Stat<net.minecraft.world.level.block.Block> b : Stats.BLOCK_MINED) broken += s.getValue(b);
        for (Stat<net.minecraft.world.item.Item> i : Stats.ITEM_USED) if (i.getValue().components().has(net.minecraft.core.component.DataComponents.FOOD)) eaten += s.getValue(i);
        List<String> l = new ArrayList<>();
        long[] n = {broken, s.getValue(Stats.CUSTOM.get(Stats.MOB_KILLS)), s.getValue(Stats.CUSTOM.get(Stats.DEATHS)), s.getValue(Stats.CUSTOM.get(Stats.WALK_ONE_CM)) / 100, s.getValue(Stats.CUSTOM.get(Stats.JUMP)),
                eaten, s.getValue(Stats.CUSTOM.get(Stats.TALKED_TO_VILLAGER)), s.getValue(Stats.CUSTOM.get(Stats.SLEEP_IN_BED)), s.getValue(Stats.CUSTOM.get(Stats.OPEN_CHEST)), IndexData.obeyed(p), IndexData.failed(p),
                s.getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 72000};
        for (int i = 0; i < n.length; i++) l.add(i + ":" + n[i]);
        return String.join("\n", l);
    }

    // =================================================================== dying down there; leaving it as it was

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !in(p.level())) return;
        ListTag list = new ListTag();
        for (ItemEntity it : e.getDrops()) if (!it.getItem().isEmpty()) list.add(it.getItem().save(p.registryAccess()));
        e.setCanceled(true);
        persisted(p).put(KEPT, list);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !persisted(p).contains(KEPT)) return;
        ListTag list = persisted(p).getList(KEPT, Tag.TAG_COMPOUND);
        persisted(p).remove(KEPT);
        persisted(p).remove(RETURN);
        for (int i = 0; i < list.size(); i++) ItemStack.parse(p.registryAccess(), list.getCompound(i)).ifPresent(s -> {
            if (!p.getInventory().add(s)) p.drop(s, false);
        });
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.loom_lost").withStyle(ChatFormatting.WHITE), true);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel l && in(l) && !e.getPlayer().isCreative()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getLevel() instanceof ServerLevel l && in(l) && !(e.getEntity() instanceof Player p && p.isCreative())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onDetonate(ExplosionEvent.Detonate e) {
        if (in(e.getLevel())) e.getAffectedBlocks().clear();
    }

    public static void clearStatics() {
        ROOMS.clear();
        Stairway.OPEN.clear();
        Blades.FALLING.clear();
        Choices.OFFERED.clear();
    }

    /** Whose vault is where, and which are built. */
    static final class Vaults extends SavedData {
        final Map<UUID, Integer> slots = new HashMap<>();
        final Set<Integer> built = new HashSet<>();

        static Vaults get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Vaults::new, Vaults::load, null), "projectminecraft_loom");
        }

        int slotOf(UUID id) {
            return slots.computeIfAbsent(id, k -> {
                setDirty();
                return slots.size() + 1;
            });
        }

        @Nullable
        UUID ownerOf(int slot) {
            for (var e : slots.entrySet()) if (e.getValue() == slot) return e.getKey();
            return null;
        }

        static Vaults load(CompoundTag t, HolderLookup.Provider lookup) {
            Vaults v = new Vaults();
            CompoundTag m = t.getCompound("Slots");
            for (String k : m.getAllKeys()) v.slots.put(UUID.fromString(k), m.getInt(k));
            for (int b : t.getIntArray("Built")) v.built.add(b);
            return v;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider lookup) {
            CompoundTag m = new CompoundTag();
            slots.forEach((k, s) -> m.putInt(k.toString(), s));
            t.put("Slots", m);
            t.putIntArray("Built", built.stream().mapToInt(Integer::intValue).toArray());
            return t;
        }
    }
}
