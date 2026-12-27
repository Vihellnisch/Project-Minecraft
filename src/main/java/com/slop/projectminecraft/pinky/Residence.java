package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Where Jia Qiu lives in disguise, per world (saved on the Overworld): the village the first Mao Orders named (the nearest village
 * to where that pack fell). A noticed player who comes within {@link #NEAR} blocks of it finds the new teacher about the place
 * (spawned if he isn't), and the villagers gossip to them about him.
 */
public final class Residence extends SavedData {
    public static final int NEAR = 48, WANDER = 20, GOSSIP_EVERY = 600, GOSSIPS = 6;
    static final String ID = "projectminecraft_pinky";

    @Nullable BlockPos village;
    @Nullable UUID scholar;
    /** (Not saved: when each player last heard gossip.) */
    final Map<UUID, Long> heard = new HashMap<>();

    public static Residence get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Residence::new, Residence::load, null), ID);
    }

    static Residence load(CompoundTag t, HolderLookup.Provider reg) {
        Residence r = new Residence();
        if (t.contains("Village")) r.village = NbtUtils.readBlockPos(t, "Village").orElse(null);
        if (t.hasUUID("Scholar")) r.scholar = t.getUUID("Scholar");
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
        if (village != null) t.put("Village", NbtUtils.writeBlockPos(village));
        if (scholar != null) t.putUUID("Scholar", scholar);
        return t;
    }

    @Nullable
    public static BlockPos village(MinecraftServer server) {
        return get(server).village;
    }

    /** The residence, chosen now if it hasn't been: the nearest village to {@code near} (failing any, the world spawn). */
    public static BlockPos ensure(ServerLevel level, BlockPos near) {
        Residence r = get(level.getServer());
        if (r.village == null) {
            ServerLevel ow = level.getServer().overworld();
            BlockPos found = ow.findNearestMapStructure(StructureTags.VILLAGE, level.dimension() == Level.OVERWORLD ? near : ow.getSharedSpawnPos(), 100, false);
            r.village = found != null ? new BlockPos(found.getX(), 64, found.getZ()) : ow.getSharedSpawnPos();
            r.setDirty();
            ProjectMinecraft.LOGGER.info("Pinky: the residence is the village at {}{}", r.village.toShortString(), found == null ? " (none found: the world spawn)" : "");
        }
        return r.village;
    }

    /** (Commands and tours.) */
    public static void set(MinecraftServer server, @Nullable BlockPos pos) {
        Residence r = get(server);
        r.village = pos;
        r.scholar = null;
        r.setDirty();
    }

    static boolean near(BlockPos v, ServerPlayer p, int r) {
        double dx = p.getX() - v.getX() - 0.5, dz = p.getZ() - v.getZ() - 0.5;
        return dx * dx + dz * dz < r * r;
    }

    /** The scholar near the residence, if he's about (loaded). */
    @Nullable
    public static JiaQiuScholar scholar(ServerLevel ow, BlockPos v) {
        List<JiaQiuScholar> l = ow.getEntitiesOfClass(JiaQiuScholar.class, new net.minecraft.world.phys.AABB(v).inflate(NEAR * 2, 64, NEAR * 2), JiaQiuScholar::isAlive);
        return l.isEmpty() ? null : l.get(0);
    }

    /** Puts the new teacher in his village: by one of its villagers, or else on the ground at its middle. */
    @Nullable
    public static JiaQiuScholar spawnScholar(ServerLevel ow, BlockPos v) {
        List<Villager> vs = ow.getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(v).inflate(NEAR, 32, NEAR), Villager::isAlive);
        BlockPos at;
        if (!vs.isEmpty()) at = vs.get(ow.random.nextInt(vs.size())).blockPosition().offset(1, 0, 0);
        else at = ow.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, v);
        if (!ow.isLoaded(at)) return null;
        JiaQiuScholar s = Pinky.SCHOLAR.get().create(ow);
        if (s == null) return null;
        s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, ow.random.nextFloat() * 360, 0);
        s.finalizeSpawn(ow, ow.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        s.setHome(new BlockPos(v.getX(), at.getY(), v.getZ()));
        ow.addFreshEntity(s);
        Residence r = get(ow.getServer());
        r.scholar = s.getUUID();
        r.setDirty();
        ProjectMinecraft.LOGGER.info("Pinky: the new teacher is about, at {}", at.toShortString());
        return s;
    }

    /** Every second: noticed players near the residence find him there; now and then a villager talks about him. */
    static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel ow) || ow.dimension() != Level.OVERWORLD || ow.getGameTime() % 20 != 0) return;
        Residence r = get(ow.getServer());
        BlockPos v = r.village;
        if (v == null) return;
        // (while he's out of the robes, nobody's teaching)
        if (!ow.getEntitiesOfClass(JiaQiu.class, new net.minecraft.world.phys.AABB(v).inflate(NEAR * 2, 128, NEAR * 2)).isEmpty()) return;
        for (ServerPlayer p : ow.players()) {
            if (p.isSpectator() || !PinkyData.noticed(p) || PinkyData.beaten(p) || !near(v, p, NEAR)) continue;
            JiaQiuScholar s = scholar(ow, v);
            if (s == null) s = spawnScholar(ow, v);
            if (s != null && !s.revealed() && !PinkyData.found(p)) gossip(ow, r, p);
        }
    }

    /** He's yielded: the teacher left the village (it can take him on again for anyone else he hasn't heard yet). */
    static void yielded(net.minecraft.server.MinecraftServer server) {
        Residence r = get(server);
        r.scholar = null;
        r.setDirty();
    }

    /** A villager near them, talking about the new teacher. */
    static void gossip(ServerLevel ow, Residence r, ServerPlayer p) {
        long now = ow.getGameTime(), last = r.heard.getOrDefault(p.getUUID(), now - GOSSIP_EVERY + 100);
        if (!r.heard.containsKey(p.getUUID())) r.heard.put(p.getUUID(), last);
        if (now - last < GOSSIP_EVERY) return;
        List<Villager> vs = ow.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(14), v -> v.isAlive() && !v.isBaby());
        if (vs.isEmpty()) return;
        Villager v = vs.get(ow.random.nextInt(vs.size()));
        r.heard.put(p.getUUID(), now);
        com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "pinky/gossip");
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.pinky.gossip", v.getDisplayName(),
                Component.translatable("msg.projectminecraft.pinky.gossip." + ow.random.nextInt(GOSSIPS))).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        ow.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 1f, 1f);
        v.getLookControl().setLookAt(p);
    }
}
