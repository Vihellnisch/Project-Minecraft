package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.network.EnkephalinPayload;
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

    public static Enkephalin get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Enkephalin::new, Enkephalin::load, null), "projectminecraft_enkephalin");
    }

    public static Enkephalin get(ServerLevel level) {
        return get(level.getServer());
    }

    public static int capacity() {
        return Config.PE_CAPACITY.get();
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
        return e;
    }

    /** A joining player learns the amount. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) PacketDistributor.sendToPlayer(sp, new EnkephalinPayload(get(sp.server).pe, capacity()));
    }
}
