package com.slop.projectminecraft.siltcurrent;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.SiltPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tells each player's client when they're on (or near, or under) a Siltcurrent Reef, so it can turn the world abyssal. */
public final class SiltServer {
    private SiltServer() {}

    /** How far out from the centre the abyss reaches (a little past the island's shore). */
    public static final int REACH = 56;

    /** Reefs placed with the command, kept with the world so the atmosphere still comes on after a reload. */
    public static final class Placed extends net.minecraft.world.level.saveddata.SavedData {
        final List<BlockPos> reefs = new ArrayList<>();

        static Placed get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(Placed::new, Placed::load), "projectminecraft_silt_reefs");
        }

        static Placed load(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            Placed p = new Placed();
            for (long l : tag.getLongArray("Reefs")) p.reefs.add(BlockPos.of(l));
            return p;
        }

        @Override
        public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            tag.putLongArray("Reefs", reefs.stream().mapToLong(BlockPos::asLong).toArray());
            return tag;
        }
    }

    /** Raises a reef centred on {@code at} (at sea level, out of whatever is there), and remembers it. */
    public static BlockPos place(ServerLevel level, BlockPos at) {
        BlockPos centre = new BlockPos(at.getX(), level.getSeaLevel(), at.getZ());
        SiltReefPiece piece = SiltReefPiece.at(centre, level.getRandom().nextLong());
        var box = piece.getBoundingBox();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) level.getChunk(cx, cz);
        piece.measure(level);
        var gen = level.getChunkSource().getGenerator();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                var cp = new net.minecraft.world.level.ChunkPos(cx, cz);
                var clip = new net.minecraft.world.level.levelgen.structure.BoundingBox(cp.getMinBlockX(), box.minY(), cp.getMinBlockZ(), cp.getMaxBlockX(), box.maxY(), cp.getMaxBlockZ());
                piece.postProcess(level, level.structureManager(), gen, level.getRandom(), clip, cp, centre);
            }
        Placed p = Placed.get(level);
        p.reefs.add(centre);
        p.setDirty();
        return centre;
    }

    /** The reef this player is at (its centre), or null. */
    public static BlockPos reefAt(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        for (BlockPos c : Placed.get(level).reefs)
            if (near(c, pos)) return c;
        Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ProjectMinecraft.id("siltcurrent_reef"));
        if (s == null) return null;
        StructureStart start = level.structureManager().getStructureAt(pos, s);
        if (!start.isValid()) return null;
        for (StructurePiece piece : start.getPieces())
            if (piece instanceof SiltReefPiece sr && near(sr.centre(), pos)) return sr.centre();
        return null;
    }

    static boolean near(BlockPos c, BlockPos p) {
        double dx = p.getX() - c.getX(), dz = p.getZ() - c.getZ();
        return dx * dx + dz * dz < REACH * REACH && Math.abs(p.getY() - c.getY()) < 48;
    }

    private static final Map<UUID, BlockPos> AT = new HashMap<>();
    private static final Map<UUID, Boolean> FLOODED = new HashMap<>();
    private static final Map<UUID, Integer> STAYED = new HashMap<>();
    /** Reefs (their centres) whose arena is flooded, and the game time it drains. */
    static final Map<BlockPos, Long> FLOOD = new HashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        AT.clear();
        FLOODED.clear();
        STAYED.clear();
        FLOOD.clear();
    }

    /** The fight at {@code reef} flooded its arena until {@code until} (0: drained). */
    public static void flood(BlockPos reef, long until) {
        if (until <= 0) FLOOD.remove(reef);
        else FLOOD.put(reef.immutable(), until);
    }

    /** Whether this player stands in a Siltcurrent's flood. */
    public static boolean floodedAt(ServerPlayer p) {
        BlockPos reef = AT.get(p.getUUID());
        return reef != null && flooded(p.serverLevel(), reef);
    }

    static boolean flooded(ServerLevel level, BlockPos reef) {
        Long u = FLOOD.get(reef);
        return u != null && u > level.getGameTime();
    }

    /** Where the Siltcurrent of each reef lies beaten (its egg), and the game time it hatches. */
    public static final class Graves extends net.minecraft.world.level.saveddata.SavedData {
        final Map<BlockPos, Long> at = new HashMap<>();
        final Map<BlockPos, BlockPos> egg = new HashMap<>();

        static Graves get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(Graves::new, Graves::load), "projectminecraft_silt_graves");
        }

        static Graves load(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            Graves g = new Graves();
            long[] p = tag.getLongArray("Reef"), t = tag.getLongArray("Time"), e = tag.getLongArray("Egg");
            for (int i = 0; i < Math.min(p.length, t.length); i++) {
                g.at.put(BlockPos.of(p[i]), t[i]);
                if (i < e.length) g.egg.put(BlockPos.of(p[i]), BlockPos.of(e[i]));
            }
            return g;
        }

        @Override
        public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            var keys = new ArrayList<>(at.keySet());
            tag.putLongArray("Reef", keys.stream().mapToLong(BlockPos::asLong).toArray());
            tag.putLongArray("Time", keys.stream().mapToLong(k -> at.get(k)).toArray());
            tag.putLongArray("Egg", keys.stream().mapToLong(k -> egg.getOrDefault(k, k).asLong()).toArray());
            return tag;
        }
    }

    /** It's beaten: its egg lies at {@code eggAt}, and it hatches again after the configured days. */
    public static void died(ServerLevel level, BlockPos reef, BlockPos eggAt) {
        Graves g = Graves.get(level);
        g.at.put(reef.immutable(), level.getGameTime() + com.slop.projectminecraft.Config.SILT_RESPAWN_DAYS.get() * 24000L);
        g.egg.put(reef.immutable(), eggAt.immutable());
        g.setDirty();
    }

    /**
     * Someone's been on a reef a few seconds: if its Siltcurrent is beaten and its time has come, it hatches from its egg; if
     * there's none and no egg (a new reef), one is there asleep under the arena. Only once the reef's entities are loaded (so
     * one already there isn't doubled).
     */
    static void keep(ServerLevel level, BlockPos reef) {
        BlockPos stand = reef.above(4);
        if (!level.isLoaded(stand)) return;
        int cx = stand.getX() >> 4, cz = stand.getZ() >> 4;
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(cx + dx, cz + dz))) return;
        var near = new net.minecraft.world.phys.AABB(stand).inflate(SiltReefPiece.ARENA + 8, 24, SiltReefPiece.ARENA + 8);
        if (!level.getEntitiesOfClass(com.slop.projectminecraft.abno.siltcurrent.Siltcurrent.class, near).isEmpty()) return;
        Graves g = Graves.get(level);
        Long when = g.at.get(reef);
        if (when != null) {
            if (level.getGameTime() < when) return;
            BlockPos egg = g.egg.getOrDefault(reef, stand);
            if (level.getBlockState(egg).is(SiltBlocks.EGG.get())) {
                level.destroyBlock(egg, false);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW, egg.getX() + 0.5, egg.getY() + 2, egg.getZ() + 0.5, 80, 2, 2, 2, 0.1);
            }
            g.at.remove(reef);
            g.egg.remove(reef);
            g.setDirty();
        }
        com.slop.projectminecraft.abno.siltcurrent.Siltcurrent.sleeping(level, reef);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        BlockPos reef = reefAt(p);
        boolean fl = reef != null && flooded(p.serverLevel(), reef);
        boolean had = AT.containsKey(p.getUUID());
        BlockPos was = AT.get(p.getUUID());
        if (!had || !java.util.Objects.equals(was, reef) || FLOODED.getOrDefault(p.getUUID(), false) != fl || (reef != null && p.tickCount % 200 == 0)) {
            AT.put(p.getUUID(), reef);
            FLOODED.put(p.getUUID(), fl);
            if (reef != null || had) PacketDistributor.sendToPlayer(p, new SiltPayload(reef != null, reef != null ? reef : BlockPos.ZERO, fl));
        }
        int stayed = reef == null ? 0 : STAYED.getOrDefault(p.getUUID(), 0) + 10;
        STAYED.put(p.getUUID(), stayed);
        if (reef != null && stayed >= 60 && p.tickCount % 40 == 0) keep(p.serverLevel(), reef);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        AT.remove(e.getEntity().getUUID());
        FLOODED.remove(e.getEntity().getUUID());
        STAYED.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        // out of the reef's sky and fog at once (the next tick, elsewhere, no longer knows it was there)
        if (AT.containsKey(e.getEntity().getUUID()) && e.getEntity() instanceof ServerPlayer sp)
            PacketDistributor.sendToPlayer(sp, new SiltPayload(false, BlockPos.ZERO, false));
        AT.remove(e.getEntity().getUUID());
        FLOODED.remove(e.getEntity().getUUID());
        STAYED.remove(e.getEntity().getUUID());
    }
}
