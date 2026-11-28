package com.slop.projectminecraft.siltcurrent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The reef, as one piece in world coordinates round its centre (at sea level): built up from the sea floor in reef stone,
 * topped with blue silt. A flat arena in the middle ringed with glimmering silt (where it sleeps); round it a low raised ring
 * sloping down into the sea, dark reef outcrops veined with teal light, tide pools at sea level with fluorescent shards on
 * their rims, cracked fluorescent tubes stuck in the silt (some broken short), and the ribs of a wrecked ship on one side.
 */
public class SiltReefPiece extends StructurePiece {
    /** The island's rough radius; everything fits within REACH of the centre. */
    public static final int RADIUS = 40, ARENA = 22, REACH = 48, DOWN = 52, UP = 16;
    private final int cx, cy, cz;
    private final long salt;
    private WorldGenLevel level;
    private BoundingBox clip;
    int[] landCache;

    private SiltReefPiece(int cx, int cy, int cz, long salt) {
        super(SiltReef.PIECE.get(), 0, new BoundingBox(cx - REACH, cy - DOWN, cz - REACH, cx + REACH, cy + UP, cz + REACH));
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        this.salt = salt;
    }

    public SiltReefPiece(CompoundTag tag) {
        super(SiltReef.PIECE.get(), tag);
        cx = tag.getInt("CX");
        cy = tag.getInt("CY");
        cz = tag.getInt("CZ");
        salt = tag.getLong("Salt");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putInt("CX", cx);
        tag.putInt("CY", cy);
        tag.putInt("CZ", cz);
        tag.putLong("Salt", salt);
    }

    /**
     * At the chunk's middle, at sea level; only out in open water (at least 4 deep all round, no shore near). The cheap biome
     * check comes first, so a search (/locate, a map) passing over land doesn't sample the terrain at every spot; then the
     * floor's depth at the centre and eight points round the edge.
     */
    static SiltReefPiece create(Structure.GenerationContext ctx) {
        ChunkPos cp = ctx.chunkPos();
        int x = cp.getMiddleBlockX(), z = cp.getMiddleBlockZ();
        int sea = ctx.chunkGenerator().getSeaLevel();
        var sampler = ctx.randomState().sampler();
        for (int k = -1; k < 8; k++) {
            int dx = k < 0 ? 0 : Math.round(Mth.cos(k * Mth.HALF_PI / 2) * 44), dz = k < 0 ? 0 : Math.round(Mth.sin(k * Mth.HALF_PI / 2) * 44);
            var biome = ctx.biomeSource().getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x + dx), net.minecraft.core.QuartPos.fromBlock(sea),
                    net.minecraft.core.QuartPos.fromBlock(z + dz), sampler);
            if (!ctx.validBiome().test(biome)) return null;
        }
        for (int k = -1; k < 8; k++) {
            int dx = k < 0 ? 0 : Math.round(Mth.cos(k * Mth.HALF_PI / 2) * 44), dz = k < 0 ? 0 : Math.round(Mth.sin(k * Mth.HALF_PI / 2) * 44);
            int floor = ctx.chunkGenerator().getFirstOccupiedHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
            if (sea - floor < 4) return null;
        }
        return new SiltReefPiece(x, sea, z, ctx.random().nextLong());
    }

    public static SiltReefPiece at(BlockPos centre, long salt) {
        return new SiltReefPiece(centre.getX(), centre.getY(), centre.getZ(), salt);
    }

    public BlockPos centre() {
        return new BlockPos(cx, cy, cz);
    }

    /** The arena's floor (the first free block above it), where it sleeps. */
    public BlockPos arena() {
        return new BlockPos(cx, cy + 4, cz);
    }

    // ------------------------------------------------------------------ helpers

    float roll(int x, int y, int z, int what) {
        long h = Mth.getSeed(x, y, z) ^ salt ^ (what * 0x9E3779B97F4A7C15L);
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    float noise(int x, int z, float cell, int what) {
        float fx = x / cell, fz = z / cell;
        int x0 = Mth.floor(fx), z0 = Mth.floor(fz);
        float tx = fx - x0, tz = fz - z0;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        float a = roll(x0, 0, z0, what), b = roll(x0 + 1, 0, z0, what), c = roll(x0, 0, z0 + 1, what), d = roll(x0 + 1, 0, z0 + 1, what);
        return Mth.lerp(tz, Mth.lerp(tx, a, b), Mth.lerp(tx, c, d));
    }

    void set(int x, int y, int z, BlockState s) {
        BlockPos p = new BlockPos(x, y, z);
        if (clip.isInside(p)) level.setBlock(p, s, 2 | 16);
    }

    static BlockState st(net.neoforged.neoforge.registries.DeferredBlock<?> b) {
        return b.get().defaultBlockState();
    }

    BlockState facing(net.neoforged.neoforge.registries.DeferredBlock<?> b, int x, int z, int what) {
        Direction d = Direction.from2DDataValue((int) (roll(x, 0, z, what) * 4));
        return b.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
    }

    /** The sea floor here (its top solid block), before the reef changed it. */
    int land(int x, int z) {
        int i = x - (cx - REACH), j = z - (cz - REACH), n = REACH * 2 + 1;
        if (landCache != null && i >= 0 && j >= 0 && i < n && j < n) return landCache[i * n + j];
        // the worldgen heightmap is only kept while a chunk generates; on a finished chunk (/place structure) the live one
        boolean done = level.getChunk(x >> 4, z >> 4).getPersistedStatus().isOrAfter(net.minecraft.world.level.chunk.status.ChunkStatus.FULL);
        return level.getHeight(done ? Heightmap.Types.OCEAN_FLOOR : Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
    }

    /** For a live placement: the floor under every column (water, kelp and seagrass don't count), before anything changes. */
    public void measure(net.minecraft.server.level.ServerLevel level) {
        int n = REACH * 2 + 1;
        landCache = new int[n * n];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                int x = cx - REACH + i, z = cz - REACH + j;
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                while (y > level.getMinBuildHeight()) {
                    BlockState s = level.getBlockState(p.set(x, y, z));
                    if (s.blocksMotion() && !s.is(net.minecraft.tags.BlockTags.LOGS) && !s.is(net.minecraft.tags.BlockTags.LEAVES)) break;
                    y--;
                }
                landCache[i * n + j] = y;
            }
    }

    // ------------------------------------------------------------------ the shape

    float r(int x, int z) {
        int dx = x - cx, dz = z - cz;
        return Mth.sqrt(dx * dx + dz * dz);
    }

    float edge(int x, int z) {
        return RADIUS + (noise(x, z, 8, 1) - 0.5f) * 10;
    }

    /** A reef outcrop here: how high it stands above the silt (0 = none). */
    int outcrop(int x, int z) {
        float r = r(x, z), o = noise(x, z, 3.5f, 3);
        if (r < ARENA + 3 || r > edge(x, z) - 3 || o < 0.7f) return 0;
        return 1 + (int) ((o - 0.7f) * 16);
    }

    /** A tide pool here (at sea level), and how deep below it. */
    int pool(int x, int z) {
        float r = r(x, z), p = noise(x, z, 3, 5);
        if (r < ARENA + 4 || r > edge(x, z) - 4 || p < 0.76f || outcrop(x, z) > 0) return 0;
        return 1 + (int) ((p - 0.76f) * 12);
    }

    /** The island's top block here. */
    int top(int x, int z) {
        float r = r(x, z), edge = edge(x, z);
        float h;
        if (r < ARENA) h = 3;
        else if (r < ARENA + 4) h = 3 + (r - ARENA) / 4 * 1.5f;
        else h = 4.5f - (r - ARENA - 4) / Math.max(1, edge - ARENA - 4) * 7f;
        if (r >= ARENA) h += (noise(x, z, 5, 2) - 0.5f) * 2.5f * Mth.clamp((r - ARENA) / 4, 0, 1);
        int y = cy + Math.round(h);
        int pool = pool(x, z);
        if (pool > 0) y = Math.min(y, cy - 1 - pool);
        return y;
    }

    /** The wreck's frame: along its keel (u) and across (v), or null if this column is nowhere near it. */
    float[] wreck(int x, int z) {
        float yaw = roll(0, 1, 0, 40) * Mth.TWO_PI;
        float wx = cx + Mth.cos(yaw) * (ARENA + 9), wz = cz + Mth.sin(yaw) * (ARENA + 9);
        float dx = x - wx, dz = z - wz;
        float u = dx * -Mth.sin(yaw) + dz * Mth.cos(yaw), v = dx * Mth.cos(yaw) + dz * Mth.sin(yaw);
        if (Math.abs(u) > 7 || Math.abs(v) > 3.5f) return null;
        return new float[]{u, v};
    }

    // ------------------------------------------------------------------ the layout

    @Override
    public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        this.level = level;
        this.clip = box;
        for (int x = box.minX(); x <= box.maxX(); x++)
            for (int z = box.minZ(); z <= box.maxZ(); z++)
                if (r(x, z) <= edge(x, z)) ground(x, z);
        for (int x = box.minX(); x <= box.maxX(); x++)
            for (int z = box.minZ(); z <= box.maxZ(); z++)
                if (r(x, z) <= edge(x, z)) dress(x, z);
    }

    void ground(int x, int z) {
        int floor = land(x, z), y = top(x, z);
        float r = r(x, z);
        // up from the floor: reef stone, silt on top; above it the sea (to sea level) and open air
        for (int yy = Math.min(floor + 1, y - 3); yy <= y; yy++) {
            BlockState s = st(SiltBlocks.REEF);
            if (yy >= y - 1) s = st(SiltBlocks.SILT);
            else if (roll(x, yy, z, 8) < 0.06f) s = st(SiltBlocks.REEF_VEINED);
            set(x, yy, z, s);
        }
        boolean ring = Math.abs(r - ARENA) < 0.75f;
        if (ring || noise(x, z, 3, 6) > 0.75f || (r < ARENA && roll(x, 0, z, 9) < 0.04f)) set(x, y, z, st(SiltBlocks.SILT_GLIMMER));
        for (int yy = y + 1; yy <= cy + UP; yy++)
            set(x, yy, z, yy < cy ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState()); // the sea's top water is at sea level - 1
        // a reef outcrop standing out of the silt
        int o = outcrop(x, z);
        for (int k = 1; k <= o; k++)
            set(x, y + k, z, roll(x, y + k, z, 10) < 0.22f ? st(SiltBlocks.REEF_VEINED) : st(SiltBlocks.REEF));
    }

    void dress(int x, int z) {
        int y = top(x, z), up = y + 1 + outcrop(x, z);
        float r = r(x, z);
        float[] w = wreck(x, z);
        if (w != null && y >= cy) {
            wreckColumn(x, y, z, w[0], w[1]);
            return;
        }
        if (y < cy || outcrop(x, z) > 0 || pool(x, z) > 0) return;
        float t = roll(x, 0, z, 11);
        boolean byPool = pool(x + 1, z) > 0 || pool(x - 1, z) > 0 || pool(x, z + 1) > 0 || pool(x, z - 1) > 0;
        boolean byRock = outcrop(x + 1, z) > 0 || outcrop(x - 1, z) > 0 || outcrop(x, z + 1) > 0 || outcrop(x, z - 1) > 0;
        if (r < ARENA) return; // the arena is kept clear: it sleeps under it
        if (t < 0.03f) set(x, up, z, facing(SiltBlocks.TUBE, x, z, 12));
        else if (t < 0.05f) set(x, up, z, facing(SiltBlocks.TUBE_BROKEN, x, z, 12));
        else if ((byPool || byRock) && t < 0.2f) set(x, up, z, facing(SiltBlocks.SHARDS, x, z, 13));
        else if (Math.abs(r - ARENA - 1.5f) < 0.6f && t < 0.18f) set(x, up, z, facing(SiltBlocks.TUBE, x, z, 14)); // tubes round the arena
    }

    /** The wreck: a half-sunk hull, its ribs standing broken out of the silt, a mast stump with a chain hanging off it. */
    void wreckColumn(int x, int y, int z, float u, float v) {
        float half = 3.2f * Mth.sqrt(Math.max(0, 1 - (u * u) / 49f));
        if (Math.abs(v) > half + 0.5f) return;
        boolean hull = Math.abs(Math.abs(v) - half) < 0.8f;
        boolean rib = hull || (Math.abs(u - Math.round(u / 2.5f) * 2.5f) < 0.5f && Math.abs(v) > half - 1.5f);
        BlockState plank = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        set(x, y, z, roll(x, 0, z, 30) < 0.3f ? st(SiltBlocks.SILT) : plank); // the deck, half buried
        if (rib) {
            int h = 1 + (int) (noise(x, z, 2, 31) * 3) - (u > 3 ? 1 : 0);
            for (int k = 1; k <= h; k++) set(x, y + k, z, k == h && roll(x, k, z, 32) < 0.5f ? Blocks.DARK_OAK_FENCE.defaultBlockState() : plank);
        }
        if (Math.abs(u + 1) < 0.5f && Math.abs(v) < 0.5f) { // the mast stump
            for (int k = 1; k <= 5; k++)
                set(x, y + k, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
            set(x + 1, y + 5, z, Blocks.CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            for (int k = 2; k <= 4; k++) set(x + 1, y + k, z, Blocks.CHAIN.defaultBlockState());
        }
    }
}
