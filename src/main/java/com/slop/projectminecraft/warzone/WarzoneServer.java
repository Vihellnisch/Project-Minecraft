package com.slop.projectminecraft.warzone;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.WarzonePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tells each player's client when they're inside a Smoke War Front, so it can turn the sky to the war's. */
public final class WarzoneServer {
    private WarzoneServer() {}

    /** Fronts placed by hand (the tours) rather than by world generation. */
    public static final List<BlockPos> EXTRA = new ArrayList<>();

    /** Fronts placed with the command, kept with the world so the war's sky still comes on after a reload. */
    public static final class Placed extends net.minecraft.world.level.saveddata.SavedData {
        final List<BlockPos> fronts = new ArrayList<>();

        static Placed get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(Placed::new, Placed::load), "projectminecraft_smoke_war_fronts");
        }

        static Placed load(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            Placed p = new Placed();
            for (long l : tag.getLongArray("Fronts")) p.fronts.add(BlockPos.of(l));
            return p;
        }

        @Override
        public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            tag.putLongArray("Fronts", fronts.stream().mapToLong(BlockPos::asLong).toArray());
            return tag;
        }
    }

    /** Lays a front down centred on {@code at} (on the ground there, whatever the land), and remembers it. */
    public static BlockPos place(ServerLevel level, BlockPos at) {
        int r = SmokeWarPiece.REACH;
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++)
            for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) level.getChunk(cx, cz);
        // the plain's level: the ground's average round the spot (trees and plants don't count)
        SmokeWarPiece probe = SmokeWarPiece.at(new BlockPos(at.getX(), at.getY(), at.getZ()), 0);
        probe.measure(level);
        long sum = 0;
        int n = 0;
        for (int dx = -30; dx <= 30; dx += 6)
            for (int dz = -30; dz <= 30; dz += 6) {
                sum += probe.landAt(at.getX() + dx, at.getZ() + dz);
                n++;
            }
        BlockPos centre = new BlockPos(at.getX(), (int) (sum / n), at.getZ());
        SmokeWarPiece piece = SmokeWarPiece.at(centre, level.getRandom().nextLong());
        piece.measure(level);
        var box = piece.getBoundingBox();
        var gen = level.getChunkSource().getGenerator();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                level.getChunk(cx, cz);
                var cp = new net.minecraft.world.level.ChunkPos(cx, cz);
                var clip = new net.minecraft.world.level.levelgen.structure.BoundingBox(cp.getMinBlockX(), box.minY(), cp.getMinBlockZ(), cp.getMaxBlockX(), box.maxY(), cp.getMaxBlockZ());
                piece.postProcess(level, level.structureManager(), gen, level.getRandom(), clip, cp, centre);
            }
        Placed p = Placed.get(level);
        p.fronts.add(centre);
        p.setDirty();
        return centre;
    }
    private static final Map<UUID, Boolean> INSIDE = new HashMap<>();

    /** Where Der Fluchschütze fell (his mound), the game time he stands again, and where his egg lies. */
    public static final class Graves extends net.minecraft.world.level.saveddata.SavedData {
        final Map<BlockPos, Long> at = new HashMap<>();
        final Map<BlockPos, BlockPos> egg = new HashMap<>();

        static Graves get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(Graves::new, Graves::load), "projectminecraft_fell_graves");
        }

        static Graves load(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            Graves g = new Graves();
            long[] p = tag.getLongArray("Pos"), t = tag.getLongArray("Time"), e = tag.getLongArray("Egg");
            for (int i = 0; i < Math.min(p.length, t.length); i++) {
                g.at.put(BlockPos.of(p[i]), t[i]);
                if (i < e.length) g.egg.put(BlockPos.of(p[i]), BlockPos.of(e[i]));
            }
            return g;
        }

        @Override
        public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider reg) {
            var keys = new java.util.ArrayList<>(at.keySet());
            tag.putLongArray("Pos", keys.stream().mapToLong(BlockPos::asLong).toArray());
            tag.putLongArray("Time", keys.stream().mapToLong(k -> at.get(k)).toArray());
            tag.putLongArray("Egg", keys.stream().mapToLong(k -> egg.getOrDefault(k, k).asLong()).toArray());
            return tag;
        }
    }

    /** He's beaten: his egg lies at {@code eggAt}, and he stands again from it after the configured days. */
    public static void fellDied(ServerLevel level, BlockPos home, BlockPos eggAt) {
        Graves g = Graves.get(level);
        g.at.put(home.immutable(), level.getGameTime() + com.slop.projectminecraft.Config.FELL_RESPAWN_DAYS.get() * 24000L);
        g.egg.put(home.immutable(), eggAt.immutable());
        g.setDirty();
    }

    /** Any of his graves near {@code p} whose time has come: he stands there again. */
    static void respawns(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Graves g = Graves.get(level);
        if (g.at.isEmpty()) return;
        long now = level.getGameTime();
        var it = g.at.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            BlockPos h = e.getKey();
            if (now < e.getValue() || h.distSqr(p.blockPosition()) > 96 * 96 || !level.isLoaded(h)) continue;
            BlockPos eggAt = g.egg.getOrDefault(h, h);
            if (level.getEntitiesOfClass(com.slop.projectminecraft.abno.Fluchschutze.class, new net.minecraft.world.phys.AABB(h).inflate(16)).isEmpty()) {
                // the egg cracks and he stands out of it (then walks back to his mound)
                if (level.getBlockState(eggAt).is(WarzoneBlocks.FELL_EGG.get())) {
                    level.destroyBlock(eggAt, false);
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, eggAt.getX() + 0.5, eggAt.getY() + 0.8, eggAt.getZ() + 0.5, 30, 0.4, 0.6, 0.4, 0.03);
                }
                var f = com.slop.projectminecraft.registry.ModEntities.FLUCHSCHUTZE.get().create(level);
                if (f != null) {
                    f.moveTo(eggAt.getX() + 0.5, eggAt.getY(), eggAt.getZ() + 0.5, 0, 0);
                    f.setHome(h);
                    level.addFreshEntity(f);
                }
            }
            g.egg.remove(h);
            it.remove();
            g.setDirty();
        }
    }

    /** Which horizon a front's fire burns on, the same every time for the same front. */
    public static float glowYaw(BlockPos centre) {
        return (Mth.getSeed(centre.getX(), 0, centre.getZ()) & 0xFFFF) / 65536f * 360f;
    }

    /** The front this player stands in (its centre), or null. */
    public static BlockPos frontAt(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        for (BlockPos c : EXTRA)
            if (near(c, pos)) return c;
        for (BlockPos c : Placed.get(level).fronts)
            if (near(c, pos)) return c;
        Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ProjectMinecraft.id("smoke_war_front"));
        if (s == null) return null;
        StructureStart start = level.structureManager().getStructureAt(pos, s);
        if (!start.isValid()) return null;
        for (StructurePiece piece : start.getPieces())
            if (piece instanceof SmokeWarPiece sw && near(sw.centre(), pos)) return sw.centre();
        return null;
    }

    static boolean near(BlockPos c, BlockPos p) {
        double dx = p.getX() - c.getX(), dz = p.getZ() - c.getZ();
        return dx * dx + dz * dz < SmokeWarPiece.RADIUS * SmokeWarPiece.RADIUS && Math.abs(p.getY() - c.getY()) < 60;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        if (p.tickCount % 200 == 0) respawns(p);
        BlockPos front = frontAt(p);
        boolean in = front != null;
        Boolean was = INSIDE.get(p.getUUID());
        // tell it when it changes, and again now and then while inside (a client that missed it catches up)
        if (was == null || was != in || (in && p.tickCount % 200 == 0)) {
            INSIDE.put(p.getUUID(), in);
            PacketDistributor.sendToPlayer(p, new WarzonePayload(in, in ? glowYaw(front) : 0));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        INSIDE.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        INSIDE.remove(e.getEntity().getUUID());
    }
}
