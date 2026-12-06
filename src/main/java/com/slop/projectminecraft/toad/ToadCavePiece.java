package com.slop.projectminecraft.toad;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The toad's cave, as one piece in world coordinates round its centre (cx, cy, cz: the first free block over the middle of its
 * floor). After its battle map: a dark dome, flat in the middle (where it sits), its floor rising into rocky slopes at the edge,
 * the walls and ceiling of faceted gloom rock with dark-blue root veins and streaks of resin; strings of resin hanging from the
 * ceiling (five reaching the floor as pillars), puddles of it over the floor, rock ledges with resin pooled on them; all sealed in
 * a shell of rock (no water or lava gets in). From one side a winding tunnel climbs to the surface (its mouth framed in glowing
 * resin, the blue-lit opening at the back of the map), coming out in a hole whose rim is crusted with resin.
 */
public class ToadCavePiece extends StructurePiece {
    /** The dome's base radius and height (a boss's arena: ~52 across, 20 high); rock left over its top; how far the tunnel may run. */
    public static final int RW = 26, H = 20, COVER = 10, MAX_RUN = 46;
    private final int cx, cy, cz, run;
    private final long salt;
    private final float yaw, slope;
    /** The tunnel's path: x, z, floor y every half block. */
    private final float[] px, pz, py;
    private WorldGenLevel level;
    private BoundingBox clip;
    /** For a live placement: the ground under every column before anything changed (null: read the heightmap). */
    java.util.function.IntBinaryOperator liveGround;

    private ToadCavePiece(int cx, int cy, int cz, long salt, float yaw, float slope, int run) {
        super(ToadCave.PIECE.get(), 0, new BoundingBox(cx, cy, cz, cx, cy, cz));
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        this.salt = salt;
        this.yaw = yaw;
        this.slope = slope;
        this.run = run;
        int n = run * 2 + 1;
        px = new float[n];
        pz = new float[n];
        py = new float[n];
        path(cx, cy, cz, salt, yaw, slope, px, pz, py);
        boundingBox = box();
    }

    public ToadCavePiece(CompoundTag tag) {
        super(ToadCave.PIECE.get(), tag);
        cx = tag.getInt("CX");
        cy = tag.getInt("CY");
        cz = tag.getInt("CZ");
        salt = tag.getLong("Salt");
        yaw = tag.getFloat("Yaw");
        slope = tag.getFloat("Slope");
        run = tag.getInt("Run");
        int n = run * 2 + 1;
        px = new float[n];
        pz = new float[n];
        py = new float[n];
        path(cx, cy, cz, salt, yaw, slope, px, pz, py);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putInt("CX", cx);
        tag.putInt("CY", cy);
        tag.putInt("CZ", cz);
        tag.putLong("Salt", salt);
        tag.putFloat("Yaw", yaw);
        tag.putFloat("Slope", slope);
        tag.putInt("Run", run);
    }

    /** The tunnel from the dome's wall outward, winding, level for its first blocks, then climbing at {@code slope}. */
    static void path(int cx, int cy, int cz, long salt, float yaw, float slope, float[] px, float[] pz, float[] py) {
        float phase = (salt & 0xFFFF) / 65536f * Mth.TWO_PI;
        float x = cx + Mth.cos(yaw) * (RW - 3), z = cz + Mth.sin(yaw) * (RW - 3);
        for (int i = 0; i < px.length; i++) {
            float t = i * 0.5f;
            px[i] = x;
            pz[i] = z;
            py[i] = cy + slope * Math.max(0, t - 4);
            float head = yaw + 0.55f * Mth.sin(t / 7f + phase);
            x += Mth.cos(head) * 0.5f;
            z += Mth.sin(head) * 0.5f;
        }
    }

    BoundingBox box() {
        int x0 = cx - RW - 5, x1 = cx + RW + 5, z0 = cz - RW - 5, z1 = cz + RW + 5, y1 = cy + H + 5;
        for (int i = 0; i < px.length; i++) {
            x0 = Math.min(x0, (int) px[i] - 7);
            x1 = Math.max(x1, (int) px[i] + 7);
            z0 = Math.min(z0, (int) pz[i] - 7);
            z1 = Math.max(z1, (int) pz[i] + 7);
            y1 = Math.max(y1, (int) py[i] + 9);
        }
        return new BoundingBox(x0, cy - 6, z0, x1, y1, z1);
    }

    /**
     * Under land (the biome checked first, cheap, so a /locate passing over the sea doesn't sample terrain everywhere): the dome
     * DEPTH under the lowest ground round it; the tunnel turned to a random side, climbing just steeply enough to reach the
     * surface within MAX_RUN blocks.
     */
    static ToadCavePiece create(Structure.GenerationContext ctx) {
        ChunkPos cp = ctx.chunkPos();
        int x = cp.getMiddleBlockX(), z = cp.getMiddleBlockZ();
        var sampler = ctx.randomState().sampler();
        int sea = ctx.chunkGenerator().getSeaLevel();
        for (int k = -1; k < 4; k++) {
            int dx = k < 0 ? 0 : (k % 2 == 0 ? (k == 0 ? 24 : -24) : 0), dz = k < 0 ? 0 : (k % 2 == 1 ? (k == 1 ? 24 : -24) : 0);
            var biome = ctx.biomeSource().getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(x + dx), net.minecraft.core.QuartPos.fromBlock(sea + 8),
                    net.minecraft.core.QuartPos.fromBlock(z + dz), sampler);
            if (!ctx.validBiome().test(biome)) return null;
        }
        java.util.function.IntBinaryOperator ground = (gx, gz) -> ctx.chunkGenerator().getBaseHeight(gx, gz, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        return plan(x, z, ground, ctx.random(), ctx.heightAccessor().getMinBuildHeight(), sea);
    }

    /** Lays the cave out under (x, z), reading the ground with {@code ground}; null if it doesn't fit (sea, or too steep a climb). */
    static ToadCavePiece plan(int x, int z, java.util.function.IntBinaryOperator ground, RandomSource random, int minY, int sea) {
        int lo = Integer.MAX_VALUE;
        for (int k = -1; k < 8; k++) {
            int dx = k < 0 ? 0 : Math.round(Mth.cos(k * Mth.HALF_PI / 2) * (RW + 4)), dz = k < 0 ? 0 : Math.round(Mth.sin(k * Mth.HALF_PI / 2) * (RW + 4));
            lo = Math.min(lo, ground.applyAsInt(x + dx, z + dz));
        }
        if (lo <= sea) return null;   // sea, a river or a lake in reach (water would pour down the tunnel)
        int cy = Math.max(minY + 10, lo - COVER - H);
        long salt = random.nextLong();
        float yaw = random.nextFloat() * Mth.TWO_PI;
        for (float slope : new float[]{0.55f, 0.7f, 0.85f, 1.0f}) {
            int n = MAX_RUN * 2 + 1;
            float[] px = new float[n], pz = new float[n], py = new float[n];
            path(x, cy, z, salt, yaw, slope, px, pz, py);
            for (int i = 8; i < n; i += 4) {
                int g = ground.applyAsInt(Mth.floor(px[i]), Mth.floor(pz[i]));
                if (g <= sea) break;   // the tunnel would come up in water
                if (py[i] + 3 >= g) {
                    boolean dry = true;   // nor any water round the hole
                    for (int a = 0; a < 8 && dry; a++)
                        dry = ground.applyAsInt(Mth.floor(px[i] + Mth.cos(a * Mth.PI / 4) * 7), Mth.floor(pz[i] + Mth.sin(a * Mth.PI / 4) * 7)) > sea;
                    if (!dry) break;
                    return new ToadCavePiece(x, cy, z, salt, yaw, slope, Math.min(MAX_RUN, i / 2 + 4));
                }
            }
        }
        return null;
    }

    /** A cave carved under {@code at} into a finished world (the command, the tour), reading the live ground. */
    public static ToadCavePiece at(net.minecraft.server.level.ServerLevel level, BlockPos at) {
        java.util.function.IntBinaryOperator ground = (gx, gz) -> {
            level.getChunk(gx >> 4, gz >> 4);
            return level.getHeight(Heightmap.Types.WORLD_SURFACE, gx, gz);
        };
        // laid out on the terrain noise (no chunks loaded, so a refused spot costs nothing), carved on the live ground
        var gen = level.getChunkSource().getGenerator();
        var rs = level.getChunkSource().randomState();
        java.util.function.IntBinaryOperator noise = (gx, gz) -> gen.getBaseHeight(gx, gz, Heightmap.Types.WORLD_SURFACE_WG, level, rs);
        ToadCavePiece p = plan(at.getX(), at.getZ(), noise, level.getRandom(), level.getMinBuildHeight(), Math.min(level.getSeaLevel(), at.getY() - 1));
        if (p != null) p.liveGround = ground;
        return p;
    }

    public BlockPos centre() {
        return new BlockPos(cx, cy, cz);
    }

    /** Where the tunnel comes out (its last floor point). */
    public BlockPos entrance() {
        int i = px.length - 1;
        return new BlockPos(Mth.floor(px[i]), Mth.floor(py[i]), Mth.floor(pz[i]));
    }

    /** A point along the tunnel, {@code f} of the way from the dome (0) to the surface (1). */
    public net.minecraft.world.phys.Vec3 tunnel(float f) {
        int i = Mth.clamp(Math.round(f * (px.length - 1)), 0, px.length - 1);
        return new net.minecraft.world.phys.Vec3(px[i], py[i], pz[i]);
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

    BlockState get(int x, int y, int z) {
        return level.getBlockState(new BlockPos(x, y, z));
    }

    static BlockState st(net.neoforged.neoforge.registries.DeferredBlock<?> b) {
        return b.get().defaultBlockState();
    }

    /** The ground's top block here, before the cave changed it. */
    int surface(int x, int z) {
        if (liveGround != null) return liveGround.applyAsInt(x, z) - 1;
        boolean done = level.getChunk(x >> 4, z >> 4).getPersistedStatus().isOrAfter(net.minecraft.world.level.chunk.status.ChunkStatus.FULL);
        return level.getHeight(done ? Heightmap.Types.WORLD_SURFACE : Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
    }

    // ------------------------------------------------------------------ the dome

    float r(int x, int z) {
        int dx = x - cx, dz = z - cz;
        return Mth.sqrt(dx * dx + dz * dz);
    }

    /** The wall's radius in this column's direction (lumpy). */
    float rw(int x, int z) {
        return RW + (noise(x, z, 6, 1) - 0.5f) * 5;
    }

    /** A rock ledge here (four round the edge, away from the tunnel): how high it stands over the floor. */
    int ledge(int x, int z) {
        for (int i = 0; i < 4; i++) {
            float a = yaw + Mth.PI * 0.5f + i * Mth.PI * 0.34f + (roll(i, 1, 0, 20) - 0.5f) * 0.3f;
            float lx = cx + Mth.cos(a) * RW * 0.76f, lz = cz + Mth.sin(a) * RW * 0.76f, br = 4.5f + roll(i, 2, 0, 21) * 2.5f;
            float d = Mth.sqrt((x - lx) * (x - lx) + (z - lz) * (z - lz));
            if (d < br) return Math.round((3 + roll(i, 3, 0, 22) * 4f) * Mth.sqrt(1 - (d / br) * (d / br)) + (noise(x, z, 2f, 23) - 0.5f) * 1.5f);
        }
        return 0;
    }

    /** The floor's top block here. */
    int floorY(int x, int z) {
        float f = r(x, z) / rw(x, z);
        int y = cy - 1;
        if (f > 0.72f) y += Math.round((f - 0.72f) * 18 + (noise(x, z, 3.5f, 2) - 0.5f) * 2.5f);
        else if (f > 0.3f && noise(x, z, 4, 3) > 0.78f) y += 1;   // a few low humps away from the middle
        return y + ledge(x, z);
    }

    /** The ceiling's last free block here (at or under the floor: solid). */
    int ceilY(int x, int z) {
        float f = r(x, z) / rw(x, z);
        if (f >= 1) return Integer.MIN_VALUE;
        return cy + (int) (H * Math.sqrt(1 - Math.pow(f, 2.6))) + Math.round((noise(x, z, 4, 4) - 0.5f) * 4);
    }

    /** The seven resin pillars, floor to ceiling (none on the tunnel's side). */
    boolean pillar(int x, int z) {
        for (int i = 0; i < 7; i++) {
            float a = yaw + 0.7f + i * (Mth.TWO_PI - 1.4f) / 6f;
            float rr = RW * (0.45f + roll(i, 0, 1, 24) * 0.2f);
            int qx = Math.round(cx + Mth.cos(a) * rr), qz = Math.round(cz + Mth.sin(a) * rr);
            if (x == qx && z == qz) return true;
            if (i % 2 == 0 && (x == qx + 1 && z == qz || x == qx && z == qz + 1 || x == qx + 1 && z == qz + 1)) return true;   // some thick
        }
        return false;
    }

    // ------------------------------------------------------------------ the tunnel

    /** The nearest point of the tunnel to this column: {index, distance * 100} (index -1: none within 6). */
    int[] nearest(int x, int z) {
        int best = -1;
        float bd = 36;
        for (int i = 0; i < px.length; i++) {
            float dx = x + 0.5f - px[i], dz = z + 0.5f - pz[i], d = dx * dx + dz * dz;
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        return new int[]{best, (int) (Mth.sqrt(bd) * 100)};
    }

    float tubeR(int x, int z) {
        return 2.4f + (noise(x, z, 2, 30) - 0.5f) * 0.8f;
    }

    // ------------------------------------------------------------------ the layout

    @Override
    public synchronized void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        this.level = level;
        this.clip = box;
        // remembered with the world as it's carved (/place structure keeps no record of a structure: this is how it's known)
        if (box.isInside(centre())) ToadServer.remember(level.getLevel(), centre());
        int ix0 = Math.max(box.minX(), boundingBox.minX()), ix1 = Math.min(box.maxX(), boundingBox.maxX());
        int iz0 = Math.max(box.minZ(), boundingBox.minZ()), iz1 = Math.min(box.maxZ(), boundingBox.maxZ());
        for (int x = ix0; x <= ix1; x++)
            for (int z = iz0; z <= iz1; z++) {
                int top = surface(x, z);
                int[] nb = nearest(x, z);
                rim(x, z, top, nb);
                if (r(x, z) <= rw(x, z) + 3) dome(x, z);
                if (nb[0] >= 0) tunnel(x, z, top, nb[0], nb[1] / 100f);
            }
        for (int x = ix0; x <= ix1; x++)
            for (int z = iz0; z <= iz1; z++)
                if (r(x, z) < rw(x, z)) dress(x, z);
    }

    void dome(int x, int z) {
        float r = r(x, z), rw = rw(x, z);
        int fl = floorY(x, z), ce = ceilY(x, z);
        int top = cy + H + 3;
        if (r >= rw || ce <= fl + 1) {
            // the wall: solid rock, all the way up the dome's height
            for (int y = cy - 4; y <= top; y++) set(x, y, z, wallRock(x, y, z));
            return;
        }
        for (int y = cy - 4; y <= fl; y++) set(x, y, z, y == fl ? st(ToadBlocks.FLOOR) : st(ToadBlocks.ROCK));
        for (int y = fl + 1; y <= ce; y++) set(x, y, z, Blocks.AIR.defaultBlockState());
        // the ceiling's skin: veins, resin streaks; then the shell over it
        for (int y = ce + 1; y <= Math.max(top, ce + 3); y++) set(x, y, z, y == ce + 1 ? ceilingRock(x, y, z) : wallRock(x, y, z));
    }

    BlockState wallRock(int x, int y, int z) {
        return roll(x, y, z, 5) < 0.12f ? st(ToadBlocks.ROCK_VEINED) : st(ToadBlocks.ROCK);
    }

    BlockState ceilingRock(int x, int y, int z) {
        if (noise(x, z, 3.5f, 6) > 0.86f && roll(x, y, z, 17) < 0.7f) return st(ToadBlocks.RESIN);
        if (noise(x, z, 4, 7) > 0.58f) return st(ToadBlocks.ROCK_VEINED);
        return st(ToadBlocks.ROCK);
    }

    /** Resin hanging, pooled, streaked over the dome's insides. */
    void dress(int x, int z) {
        float r = r(x, z);
        int fl = floorY(x, z), ce = ceilY(x, z);
        if (ce <= fl + 1) return;
        // the toad sits in the middle: keep it clear but for a few puddles
        if (pillar(x, z) && r > 6) {
            for (int y = fl + 1; y <= ce; y++) set(x, y, z, st(ToadBlocks.STRAND));
            set(x, ce + 1, z, st(ToadBlocks.RESIN));
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int c2 = ceilY(x + d[0], z + d[1]);
                if (c2 > Integer.MIN_VALUE) set(x + d[0], c2 + 1, z + d[1], st(ToadBlocks.RESIN));
            }
            return;
        }
        boolean nearPillar = pillar(x + 1, z) || pillar(x - 1, z) || pillar(x, z + 1) || pillar(x, z - 1)
                || pillar(x + 1, z + 1) || pillar(x - 1, z - 1) || pillar(x + 1, z - 1) || pillar(x - 1, z + 1);
        int ledge = ledge(x, z);
        float t = roll(x, 0, z, 8);
        if (nearPillar || (ledge > 0 && t < 0.55f) || (r > 7 && noise(x, z, 4, 9) > 0.72f) || (r <= 7 && t < 0.04f))
            set(x, fl + 1, z, st(ToadBlocks.PUDDLE));
        else if (ledge > 1 && t < 0.7f) set(x, fl + 1, z, st(ToadBlocks.RESIN));
        // strings hanging from the ceiling, a drop at the end; longer over the ledges
        float hang = ledge > 0 ? 0.05f : 0.009f;
        if (roll(x, 1, z, 10) < hang && ce - fl > 4) {
            int len = 1 + (int) (roll(x, 2, z, 11) * roll(x, 3, z, 18) * Math.min(8, ce - fl - 3));
            for (int k = 0; k < len; k++) set(x, ce - k, z, st(k == len - 1 ? ToadBlocks.DRIP : ToadBlocks.STRAND));
        }
    }

    /** The tunnel: a winding tube, floored with slate, shelled in rock underground; resin drips light it now and then. */
    void tunnel(int x, int z, int top, int i, float d) {
        float tr = tubeR(x, z);
        float floorf = py[i] - 1;
        int fl = Mth.floor(floorf);
        boolean inDome = r(x, z) < rw(x, z) - 1 && fl < cy + 1;
        if (d < tr) {
            int ce = fl + 4 + Math.round((tr - d) * 0.6f);
            for (int y = fl - 2; y <= fl; y++) if (!inDome) set(x, y, z, y == fl ? st(ToadBlocks.FLOOR) : st(ToadBlocks.ROCK));
            for (int y = fl + 1; y <= ce; y++) set(x, y, z, Blocks.AIR.defaultBlockState());
            // the shell over it, but only underground (never a lump over the surface)
            for (int y = ce + 1; y <= ce + 2; y++) if (y <= top - 1) set(x, y, z, roofRock(x, y, z, i));
            if (i < 10 && d > tr - 1.2f) set(x, ce + 1, z, st(ToadBlocks.RESIN));          // the mouth's glowing arch
            if (roll(x, 3, z, 12) < 0.05f && i > 6 && ce + 1 <= top - 1) set(x, ce, z, st(ToadBlocks.DRIP));
            if (i > px.length - 12 && roll(x, 4, z, 13) < 0.15f && ce + 1 <= top) set(x, ce, z, st(ToadBlocks.STRAND));
        } else if (d < tr + 2) {
            // the tube's walls: seal what's there (not the open air over the ground)
            int ce = fl + 5;
            for (int y = fl - 2; y <= ce + 2; y++) {
                if (y > top) break;
                if (inDome && y <= cy + H) continue;
                BlockState s = get(x, y, z);
                if (y >= top - 1 && !inDome) continue;   // the grass and soil at the surface stay (no rock lumps over the ground)
                if (!s.isAir() || y < top - 2) set(x, y, z, i < 10 && roll(x, y, z, 14) < 0.35f ? st(ToadBlocks.RESIN) : wallRock(x, y, z));
            }
        }
    }

    BlockState roofRock(int x, int y, int z, int i) {
        return roll(x, y, z, 15) < 0.08f ? st(ToadBlocks.ROCK_VEINED) : st(ToadBlocks.ROCK);
    }

    /** Round the hole the tunnel comes out of: resin crusted over the ground, a few puddles. */
    void rim(int x, int z, int top, int[] nb) {
        if (nb[0] < px.length - 8) return;
        float d = nb[1] / 100f;
        if (d < tubeR(x, z) + 0.3f || d > 6) return;
        BlockState s = get(x, top, z);
        if (s.isAir() || !s.getFluidState().isEmpty()) return;
        float t = roll(x, 5, z, 16);
        if (d < 3.6f && t < 0.6f) set(x, top, z, st(ToadBlocks.RESIN));
        else if (t < 0.35f && get(x, top + 1, z).canBeReplaced()) set(x, top + 1, z, st(ToadBlocks.PUDDLE));
    }
}
