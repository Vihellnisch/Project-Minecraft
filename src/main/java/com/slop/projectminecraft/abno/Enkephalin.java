package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.network.EnkephalinPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The world's Enkephalin (PE): one amount for the whole world, shown by every tank and spent at every terminal. Also each
 * abnormality's observation (works done on it, the whole world's together) and how many Requests each player has made.
 * Kept on the Overworld; every change is sent to all players.
 */
public final class Enkephalin extends SavedData {
    private int pe;
    private final Map<String, Integer> works = new HashMap<>();
    private final Map<UUID, Integer> requests = new HashMap<>();
    private final java.util.Set<UUID> pipes = new java.util.HashSet<>();
    private final java.util.Set<String> beaten = new java.util.HashSet<>();
    /** The facility upgrades bought at the PCs (id -> level), the facility log (newest last), and every PC known (for Recall). */
    private final Map<String, Integer> upgrades = new HashMap<>();
    private final java.util.List<String> log = new java.util.ArrayList<>();
    private final java.util.List<net.minecraft.core.GlobalPos> pcs = new java.util.ArrayList<>();
    /** The Enkephalin Tank upgrade's level, for {@link #capacity()} (static: everything asks it without a server at hand). */
    private static int tankLevel;
    public static final int LOG_SIZE = 12;

    public static void clearStatics() {
        tankLevel = 0;
    }

    public Enkephalin() {
        tankLevel = 0;
    }

    public static Enkephalin get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Enkephalin::new, Enkephalin::load, null), "projectminecraft_enkephalin");
    }

    public static Enkephalin get(ServerLevel level) {
        return get(level.getServer());
    }

    /** The tanks' capacity: the config's, +25% for each level of the Enkephalin Tank upgrade. */
    public static int capacity() {
        return (int) Math.round(Config.PE_CAPACITY.get() * (1 + 0.25 * tankLevel));
    }

    public int upgrade(String id) {
        return upgrades.getOrDefault(id, 0);
    }

    public void setUpgrade(MinecraftServer server, String id, int level) {
        if (level <= 0) upgrades.remove(id);
        else upgrades.put(id, level);
        tankLevel = upgrade("enkephalin_tank");
        setDirty();
        sync(server);
    }

    public java.util.List<String> log() {
        return log;
    }

    /** A line in the facility log (the day it happened in front), the oldest dropped past {@link #LOG_SIZE}. */
    public void log(MinecraftServer server, String line) {
        log.add("Day " + (server.overworld().getDayTime() / 24000L + 1) + "  " + line);
        while (log.size() > LOG_SIZE) log.remove(0);
        setDirty();
    }

    public java.util.List<net.minecraft.core.GlobalPos> pcs() {
        return pcs;
    }

    public void addPc(net.minecraft.core.GlobalPos at) {
        if (!pcs.contains(at)) {
            pcs.add(at);
            setDirty();
        }
    }

    public void removePc(net.minecraft.core.GlobalPos at) {
        if (pcs.remove(at)) setDirty();
    }

    public int amount() {
        return pe;
    }

    /** Adds (or with a negative amount takes) PE, kept within 0..capacity; returns how much actually moved. */
    public int add(MinecraftServer server, int amount) {
        int before = pe;
        pe = Math.max(0, Math.min(capacity(), pe + amount));
        if (pe != before) {
            setDirty();
            sync(server);
        }
        return pe - before;
    }

    /** Spends PE if there is enough. */
    public boolean spend(MinecraftServer server, int amount) {
        if (pe < amount) return false;
        add(server, -amount);
        return true;
    }

    public int works(String abno) {
        return works.getOrDefault(abno, 0);
    }

    public void addWorks(String abno, int n) {
        works.merge(abno, n, Integer::sum);
        setDirty();
    }

    /** Observation level 0..4 from the works done (2, 5, 9 and 14 works). */
    public int observation(String abno) {
        int w = works(abno);
        int lvl = 0;
        while (lvl < 4 && w >= OBSERVATION_WORKS[lvl + 1]) lvl++;
        return lvl;
    }

    /** The works each observation level needs (index = level). */
    public static final int[] OBSERVATION_WORKS = {0, 2, 5, 9, 14};

    /** Operators: sets the works done to exactly what observation level {@code level} (0..4) needs. */
    public void setObservation(String abno, int level) {
        works.put(abno, OBSERVATION_WORKS[Math.max(0, Math.min(4, level))]);
        setDirty();
    }

    /** Operators: marks it suppressed once (or not). */
    public void setBeaten(String abno, boolean b) {
        if (b ? beaten.add(abno) : beaten.remove(abno)) setDirty();
    }

    public int requests(UUID player) {
        return requests.getOrDefault(player, 0);
    }

    public int addRequest(UUID player) {
        setDirty();
        return requests.merge(player, 1, Integer::sum);
    }

    /** Whether this abnormality has been suppressed at least once (the display egg unlocks). */
    public boolean beaten(String abno) {
        return beaten.contains(abno);
    }

    public void markBeaten(String abno) {
        if (beaten.add(abno)) setDirty();
    }

    /** Whether this player is owed his pipe (only once each); true marks it given. */
    public boolean givePipe(UUID player) {
        if (!pipes.add(player)) return false;
        setDirty();
        return true;
    }

    public void sync(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(new EnkephalinPayload(pe, capacity()));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        tag.putInt("PE", pe);
        CompoundTag w = new CompoundTag();
        works.forEach(w::putInt);
        tag.put("Works", w);
        CompoundTag r = new CompoundTag();
        requests.forEach((k, v) -> r.putInt(k.toString(), v));
        tag.put("Requests", r);
        net.minecraft.nbt.ListTag pl = new net.minecraft.nbt.ListTag();
        for (UUID u : pipes) pl.add(net.minecraft.nbt.StringTag.valueOf(u.toString()));
        tag.put("Pipes", pl);
        net.minecraft.nbt.ListTag bt = new net.minecraft.nbt.ListTag();
        for (String b : beaten) bt.add(net.minecraft.nbt.StringTag.valueOf(b));
        tag.put("Beaten", bt);
        CompoundTag up = new CompoundTag();
        upgrades.forEach(up::putInt);
        tag.put("Upgrades", up);
        net.minecraft.nbt.ListTag lg = new net.minecraft.nbt.ListTag();
        for (String l : log) lg.add(net.minecraft.nbt.StringTag.valueOf(l));
        tag.put("Log", lg);
        net.minecraft.nbt.ListTag pc = new net.minecraft.nbt.ListTag();
        for (var g : pcs) {
            CompoundTag t = new CompoundTag();
            t.putString("Dim", g.dimension().location().toString());
            t.putLong("Pos", g.pos().asLong());
            pc.add(t);
        }
        tag.put("Pcs", pc);
        return tag;
    }

    static Enkephalin load(CompoundTag tag, HolderLookup.Provider reg) {
        Enkephalin e = new Enkephalin();
        e.pe = tag.getInt("PE");
        CompoundTag w = tag.getCompound("Works");
        for (String k : w.getAllKeys()) e.works.put(k, w.getInt(k));
        CompoundTag r = tag.getCompound("Requests");
        for (String k : r.getAllKeys()) e.requests.put(UUID.fromString(k), r.getInt(k));
        for (net.minecraft.nbt.Tag t : tag.getList("Pipes", net.minecraft.nbt.Tag.TAG_STRING)) e.pipes.add(UUID.fromString(t.getAsString()));
        for (net.minecraft.nbt.Tag t : tag.getList("Beaten", net.minecraft.nbt.Tag.TAG_STRING)) e.beaten.add(t.getAsString());
        CompoundTag up = tag.getCompound("Upgrades");
        for (String k : up.getAllKeys()) e.upgrades.put(k, up.getInt(k));
        tankLevel = e.upgrade("enkephalin_tank");
        for (net.minecraft.nbt.Tag t : tag.getList("Log", net.minecraft.nbt.Tag.TAG_STRING)) e.log.add(t.getAsString());
        for (net.minecraft.nbt.Tag t : tag.getList("Pcs", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            var dim = net.minecraft.resources.ResourceLocation.tryParse(c.getString("Dim"));
            if (dim != null) e.pcs.add(net.minecraft.core.GlobalPos.of(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dim), BlockPos.of(c.getLong("Pos"))));
        }
        return e;
    }

    /** A joining player learns the amount. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) PacketDistributor.sendToPlayer(sp, new EnkephalinPayload(get(sp.server).pe, capacity()));
    }
}
