package com.slop.projectminecraft.toad;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.ToadPayload;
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

/**
 * The toad's caves: tells each player's client when they're down in one (the blue gloom comes on), and makes sure each cave has
 * its toad, asleep and crying in the middle, once someone has been down there a few seconds.
 */
public final class ToadServer {
    private ToadServer() {}

    /** How far round the centre the gloom reaches (the dome and the bottom of the tunnel). */
    public static final int REACH = 40;

    /** Caves placed with the command, kept with the world so the gloom still comes on after a reload. */
    public static final class Placed extends net.minecraft.world.level.saveddata.SavedData {
        final List<BlockPos> caves = new ArrayList<>();

        static Placed get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(Placed::new, Placed::load), "projectminecraft_toad_caves");
        }

        static Placed load(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            Placed p = new Placed();
            for (long l : tag.getLongArray("Caves")) p.caves.add(BlockPos.of(l));
            return p;
        }

        @Override
        public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            tag.putLongArray("Caves", caves.stream().mapToLong(BlockPos::asLong).toArray());
            return tag;
        }
    }

    /** Where the toad of each cave lies beaten (its egg), and the game time it hatches. */
    public static final class Graves extends net.minecraft.world.level.saveddata.SavedData {
        final Map<BlockPos, Long> at = new HashMap<>();
        final Map<BlockPos, BlockPos> egg = new HashMap<>();

        static Graves get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(Graves::new, Graves::load), "projectminecraft_toad_graves");
        }

        static Graves load(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            Graves g = new Graves();
            long[] p = tag.getLongArray("Cave"), t = tag.getLongArray("Time"), e = tag.getLongArray("Egg");
            for (int i = 0; i < Math.min(p.length, t.length); i++) {
                g.at.put(BlockPos.of(p[i]), t[i]);
                if (i < e.length) g.egg.put(BlockPos.of(p[i]), BlockPos.of(e[i]));
            }
            return g;
        }

        @Override
        public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            var keys = new ArrayList<>(at.keySet());
            tag.putLongArray("Cave", keys.stream().mapToLong(BlockPos::asLong).toArray());
            tag.putLongArray("Time", keys.stream().mapToLong(k -> at.get(k)).toArray());
            tag.putLongArray("Egg", keys.stream().mapToLong(k -> egg.getOrDefault(k, k).asLong()).toArray());
            return tag;
        }
    }

    /** It's beaten: its egg lies at {@code eggAt}, and it hatches again after the configured days. */
    public static void died(ServerLevel level, BlockPos cave, BlockPos eggAt) {
        Graves g = Graves.get(level);
        g.at.put(cave.immutable(), level.getGameTime() + com.slop.projectminecraft.Config.TOAD_RESPAWN_DAYS.get() * 24000L);
        g.egg.put(cave.immutable(), eggAt.immutable());
        g.setDirty();
    }

    /** Carves a cave under {@code at} into the finished world, and remembers it; null if the land there won't hold one. */
    public static ToadCavePiece place(ServerLevel level, BlockPos at) {
        ToadCavePiece piece = ToadCavePiece.at(level, at);
        if (piece == null) return null;
        var box = piece.getBoundingBox();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) level.getChunk(cx, cz);
        // the ground under every column, read once before anything is carved
        int x0 = box.minX(), z0 = box.minZ(), w = box.maxX() - x0 + 1, d = box.maxZ() - z0 + 1;
        int[] g = new int[w * d];
        for (int i = 0; i < w; i++)
            for (int j = 0; j < d; j++) g[i * d + j] = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x0 + i, z0 + j);
        piece.liveGround = (x, z) -> {
            int i = x - x0, j = z - z0;
            return i >= 0 && j >= 0 && i < w && j < d ? g[i * d + j] : level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
        };
        var gen = level.getChunkSource().getGenerator();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                var cp = new net.minecraft.world.level.ChunkPos(cx, cz);
                var clip = new net.minecraft.world.level.levelgen.structure.BoundingBox(cp.getMinBlockX(), box.minY(), cp.getMinBlockZ(), cp.getMaxBlockX(), box.maxY(), cp.getMaxBlockZ());
                piece.postProcess(level, level.structureManager(), gen, level.getRandom(), clip, cp, piece.centre());
            }
        remember(level, piece.centre());
        return piece;
    }

    /** A cave carved (by the command, worldgen or /place structure): kept with the world, on the server thread (worldgen runs off it). */
    static void remember(ServerLevel level, BlockPos centre) {
        BlockPos c = centre.immutable();
        level.getServer().execute(() -> {
            Placed p = Placed.get(level);
            if (p.caves.contains(c)) return;
            p.caves.add(c);
            p.setDirty();
        });
    }

    /** The cave this player is down in (its centre), or null. */
    public static BlockPos caveAt(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        for (BlockPos c : Placed.get(level).caves)
            if (near(c, pos)) return c;
        Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ProjectMinecraft.id("toad_cave"));
        if (s == null) return null;
        StructureStart start = level.structureManager().getStructureAt(pos, s);
        if (!start.isValid()) return null;
        for (StructurePiece piece : start.getPieces())
            if (piece instanceof ToadCavePiece tc && near(tc.centre(), pos)) return tc.centre();
        return null;
    }

    static boolean near(BlockPos c, BlockPos p) {
        double dx = p.getX() - c.getX(), dz = p.getZ() - c.getZ();
        return dx * dx + dz * dz < REACH * REACH && p.getY() >= c.getY() - 6 && p.getY() <= c.getY() + ToadCavePiece.H + 8;
    }

    private static final Map<UUID, BlockPos> AT = new HashMap<>();
    private static final Map<UUID, Integer> STAYED = new HashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        AT.clear();
        STAYED.clear();
    }

    /**
     * Someone's been down a few seconds: if the cave has no toad, one is there asleep in the middle (once its entities are loaded),
     * unless it lies beaten in its egg and its time hasn't come (then it hatches from the egg).
     */
    static void keep(ServerLevel level, BlockPos cave) {
        if (!level.isLoaded(cave)) return;
        int cx = cave.getX() >> 4, cz = cave.getZ() >> 4;
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(cx + dx, cz + dz))) return;
        var near = new net.minecraft.world.phys.AABB(cave).inflate(REACH, 24, REACH);
        if (!level.getEntitiesOfClass(com.slop.projectminecraft.abno.toad.BlubberingToad.class, near).isEmpty()) return;
        Graves g = Graves.get(level);
        Long when = g.at.get(cave);
        if (when != null) {
            if (level.getGameTime() < when) return;
            BlockPos egg = g.egg.getOrDefault(cave, cave);
            if (level.getBlockState(egg).is(ToadBlocks.EGG.get())) {
                level.destroyBlock(egg, false);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER, egg.getX() + 0.5, egg.getY() + 1, egg.getZ() + 0.5, 60, 1.5, 1, 1.5, 0);
            }
            g.at.remove(cave);
            g.egg.remove(cave);
            g.setDirty();
        }
        com.slop.projectminecraft.abno.toad.BlubberingToad.sleeping(level, cave);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        BlockPos cave = caveAt(p);
        boolean had = AT.containsKey(p.getUUID());
        BlockPos was = AT.get(p.getUUID());
        if (!had || !java.util.Objects.equals(was, cave) || (cave != null && p.tickCount % 200 == 0)) {
            AT.put(p.getUUID(), cave);
            if (cave != null || had) PacketDistributor.sendToPlayer(p, new ToadPayload(cave != null, cave != null ? cave : BlockPos.ZERO));
        }
        int stayed = cave == null ? 0 : STAYED.getOrDefault(p.getUUID(), 0) + 10;
        STAYED.put(p.getUUID(), stayed);
        if (cave != null && stayed >= 60 && p.tickCount % 40 == 0 && !p.isSpectator()) keep(p.serverLevel(), cave);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        AT.remove(e.getEntity().getUUID());
        STAYED.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (AT.containsKey(e.getEntity().getUUID()) && e.getEntity() instanceof ServerPlayer sp)
            PacketDistributor.sendToPlayer(sp, new ToadPayload(false, BlockPos.ZERO));
        AT.remove(e.getEntity().getUUID());
        STAYED.remove(e.getEntity().getUUID());
    }
}
