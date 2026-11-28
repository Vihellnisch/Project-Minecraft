package com.slop.projectminecraft.warzone;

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
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The front, as one piece in world coordinates round its centre: the land under it flattened to one level (cut down and
 * filled up) and repainted as the war's plain: olive mud cracked into red-brown slabs, blood puddles, scorched craters.
 * A ring of concertina wire with the dead caught in it; two broken, shelled tower stumps at the edges with red target
 * circles; zig-zag sandbag trench lines with helmets; ridges of wreckage; rifles in the mud, the fallen, torn faction flags
 * and a G Corp. banner; and at the centre a sandbag mound with flags, where he waits.
 */
public class SmokeWarPiece extends StructurePiece {
    /** The plain's radius and the wire ring's; the whole thing fits in a box this far out from the centre. */
    public static final int RADIUS = 46, WIRE_R = 41, REACH = 48;
    private final int cx, cy, cz;
    private final long salt;
    private WorldGenLevel level;
    private BoundingBox clip;

    private SmokeWarPiece(int cx, int cy, int cz, long salt) {
        super(SmokeWarFront.PIECE.get(), 0, new BoundingBox(cx - REACH, cy - 12, cz - REACH, cx + REACH, cy + 26, cz + REACH));
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        this.salt = salt;
    }

    public SmokeWarPiece(CompoundTag tag) {
        super(SmokeWarFront.PIECE.get(), tag);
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

    /** At the chunk's middle, the plain's level the average ground height round it; skipped over water or steep ground. */
    static SmokeWarPiece create(Structure.GenerationContext ctx) {
        ChunkPos cp = ctx.chunkPos();
        int x = cp.getMiddleBlockX(), z = cp.getMiddleBlockZ();
        int sum = 0, n = 0, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -36; dx <= 36; dx += 12)
            for (int dz = -36; dz <= 36; dz += 12) {
                int h = ctx.chunkGenerator().getFirstOccupiedHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
                int w = ctx.chunkGenerator().getFirstOccupiedHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
                if (w - h > 2) return null; // under water
                sum += h;
                n++;
                lo = Math.min(lo, h);
                hi = Math.max(hi, h);
            }
        if (hi - lo > 18) return null;
        return new SmokeWarPiece(x, sum / n, z, ctx.random().nextLong());
    }

    public static SmokeWarPiece at(BlockPos centre, long salt) {
        return new SmokeWarPiece(centre.getX(), centre.getY(), centre.getZ(), salt);
    }

    public BlockPos centre() {
        return new BlockPos(cx, cy, cz);
    }

    /** Where he stands: on top of the mound. */
    public BlockPos standSpot() {
        return new BlockPos(cx, cy + 3, cz);
    }

    // ------------------------------------------------------------------ helpers

    float roll(int x, int y, int z, int what) {
        long h = Mth.getSeed(x, y, z) ^ salt ^ (what * 0x9E3779B97F4A7C15L);
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Smooth value noise in the plain's own frame (a few blocks per cell), 0..1. */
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
        if (clip.isInside(p)) level.setBlock(p, s, 2 | 16); // no shape updates: cut plants don't pop off as items
    }

    BlockState get(int x, int y, int z) {
        return level.getBlockState(new BlockPos(x, y, z));
    }

    static BlockState st(net.neoforged.neoforge.registries.DeferredBlock<?> b) {
        return b.get().defaultBlockState();
    }

    BlockState facing(net.neoforged.neoforge.registries.DeferredBlock<?> b, int x, int z, int what) {
        Direction d = Direction.from2DDataValue((int) (roll(x, 0, z, what) * 4));
        return b.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
    }

    // ------------------------------------------------------------------ the layout

    @Override
    public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        this.level = level;
        this.clip = box;
        for (int x = box.minX(); x <= box.maxX(); x++)
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                int dx = x - cx, dz = z - cz;
                // a ragged round edge
                float r = Mth.sqrt(dx * dx + dz * dz), edge = RADIUS - 4 + noise(x, z, 7, 1) * 8;
                if (r > edge) continue;
                ground(x, z, r, edge);
            }
        for (int x = box.minX(); x <= box.maxX(); x++)
            for (int z = box.minZ(); z <= box.maxZ(); z++) field(x, z);
        buildMound();
        towers();
    }

    /**
     * The land's heights measured before a live placement (the command, the tours) changed anything; in world generation
     * the worldgen heightmap gives the same (it isn't kept on finished chunks, so it can't be used there).
     */
    int[] landCache;

    /** The land's own height here (its top solid block), before the front changed it. */
    int land(int x, int z) {
        int i = x - (cx - REACH), j = z - (cz - REACH), n = REACH * 2 + 1;
        if (landCache != null && i >= 0 && j >= 0 && i < n && j < n) return landCache[i * n + j];
        return level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
    }

    /** The measured land height (after {@link #measure}). */
    public int landAt(int x, int z) {
        int i = x - (cx - REACH), j = z - (cz - REACH), n = REACH * 2 + 1;
        return landCache[i * n + j];
    }

    /** For a live placement: the ground under every column of the front, ignoring trees and plants, before anything changes. */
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

    /** The plain's ground block here (its top), worked out the same way in every chunk; the props stand on it. */
    int groundY(int x, int z) {
        int dx = x - cx, dz = z - cz;
        float r = Mth.sqrt(dx * dx + dz * dz), edge = RADIUS - 4 + noise(x, z, 7, 1) * 8;
        int top = land(x, z);
        if (r > edge) return top;
        float blend = Mth.clamp((edge - r) / 8f, 0, 1);
        int y = Math.round(Mth.lerp(blend, top, cy));
        float crater = noise(x, z, 6, 2);
        if (crater > 0.86f && r < WIRE_R - 4 && r > 7) y -= 1 + (int) ((crater - 0.86f) * 20);
        return y;
    }

    /** One column of the plain: cut down or filled to the level (blending into the land at the edge), then repainted. */
    void ground(int x, int z, float r, float edge) {
        int top = land(x, z);
        int y = groundY(x, z);
        // shell craters: dips with scorched rims
        float crater = noise(x, z, 6, 2);
        boolean hole = crater > 0.86f && r < WIRE_R - 4 && r > 7;
        // clear above (trees, grass), fill below
        for (int yy = y + 1; yy <= Math.max(top, cy) + 14; yy++) {
            BlockState s = get(x, yy, z);
            if (!s.isAir()) set(x, yy, z, Blocks.AIR.defaultBlockState());
        }
        for (int yy = y - 4; yy <= y; yy++) set(x, yy, z, st(WarzoneBlocks.MUD));
        float slab = noise(x, z, 4, 3), sick = noise(x, z, 9, 4);
        BlockState surf = st(WarzoneBlocks.MUD);
        if (slab > 0.62f) surf = st(WarzoneBlocks.MUD_CRACKED);
        if (hole || (crater > 0.8f && r < WIRE_R - 2)) surf = st(WarzoneBlocks.SCORCHED);
        if (sick > 0.82f && !hole) surf = st(WarzoneBlocks.MUD_BLOOD);
        set(x, y, z, surf);
        // blood puddles: a sunken pool of blood-mud with red water standing in it... the mud itself, wet and shining
        if (!hole && noise(x, z, 5, 5) > 0.83f && r < WIRE_R - 3) set(x, y, z, st(WarzoneBlocks.MUD_BLOOD));
        // the deepest craters hold blood
        if (hole && crater > 0.93f) set(x, y, z, st(WarzoneBlocks.MUD_BLOOD));
        // the rim blends into the land: keep its grass off
        if (edge - r < 8 && get(x, y + 1, z).is(Blocks.SHORT_GRASS)) set(x, y + 1, z, Blocks.AIR.defaultBlockState());
    }

    /** The first free block above the plain's ground. */
    int surface(int x, int z) {
        return groundY(x, z) + 1;
    }

    static final int NONE = 0, WIRE = 1, BODY_WIRE = 2, TRENCH = 3, WRECK = 4, RIFLE = 5, BODY = 6, HELMET = 7, FLAG = 8, BUSH = 9, OUT = 10;

    /**
     * What stands on one spot of the field, worked out from the spot alone (the same in every chunk, so a fallen soldier
     * lying across a chunk border is agreed on by both). {@code bodies}: whether the dead can lie here (off when asking
     * whether a body's legs have room).
     */
    int plan(int x, int z, boolean bodies) {
        int dx = x - cx, dz = z - cz;
        float r = Mth.sqrt(dx * dx + dz * dz);
        if (r > RADIUS - 2) return OUT;
        int y = surface(x, z);
        float wr = Math.abs(r - WIRE_R - (noise(x, z, 9, 6) - 0.5f) * 3);
        float ang = (float) Math.atan2(dz, dx);
        boolean gap = Math.abs(Mth.wrapDegrees(ang * Mth.RAD_TO_DEG - 25)) < 7 || Math.abs(Mth.wrapDegrees(ang * Mth.RAD_TO_DEG + 155)) < 7;
        if (wr < 1.1f && !gap) return WIRE;
        if (wr < 2.4f && !gap && roll(x, y, z, 8) < 0.06f) return bodies && bodyFits(x, y, z, 9) ? BODY_WIRE : NONE;
        if (r > WIRE_R - 1 || r < 8) return OUT;
        for (int ring = 0; ring < 3; ring++) {
            float rr = 14 + ring * 8.5f + (float) Math.abs(((ang * (5 + ring) / Mth.PI) % 2 + 2) % 2 - 1) * 2.5f;
            if (Math.abs(r - rr) < 0.7f && noise(x, z, 5, 10 + ring) > 0.3f) return TRENCH;
        }
        float ridge = Math.abs(((dx * 0.8f + dz * 0.6f) / 23f) % 1);
        if (ridge < 0.04f && noise(x, z, 4, 13) > 0.45f && r > 10) return WRECK;
        float f = roll(x, y, z, 15);
        if (f < 0.012f) return RIFLE;
        if (f < 0.022f) return bodies && bodyFits(x, y, z, 17) ? BODY : NONE;
        if (f < 0.026f) return HELMET;
        if (f < 0.0285f) return FLAG;
        if (f < 0.036f) return BUSH;
        return NONE;
    }

    /** The way a fallen soldier here faces (his legs lie in the block behind). */
    Direction bodyFacing(int x, int z, int what) {
        return Direction.from2DDataValue((int) (roll(x, 0, z, what) * 4));
    }

    /** He's two blocks long: room only where the block behind him is bare ground at the same level. */
    boolean bodyFits(int x, int y, int z, int what) {
        Direction legs = bodyFacing(x, z, what).getOpposite();
        int lx = x + legs.getStepX(), lz = z + legs.getStepZ();
        return surface(lx, lz) == y && plan(lx, lz, false) == NONE;
    }

    /** Whether a fallen soldier next door has his legs on this spot (then it stays bare). */
    boolean underLegs(int x, int z) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int nx = x + d.getStepX(), nz = z + d.getStepZ();
            int p = plan(nx, nz, true);
            if (p != BODY && p != BODY_WIRE) continue;
            Direction legs = bodyFacing(nx, nz, p == BODY ? 17 : 9).getOpposite();
            if (nx + legs.getStepX() == x && nz + legs.getStepZ() == z) return true;
        }
        return false;
    }

    /** Puts down what {@link #plan} says goes on this spot. */
    void field(int x, int z) {
        int p = plan(x, z, true);
        if (p == OUT || underLegs(x, z)) return;
        int y = surface(x, z);
        switch (p) {
            case WIRE -> {
                set(x, y, z, st(WarzoneBlocks.RAZOR_WIRE));
                if (roll(x, y, z, 7) < 0.45f) set(x, y + 1, z, st(WarzoneBlocks.RAZOR_WIRE));
            }
            case BODY_WIRE, BODY -> set(x, y, z, WarzoneBlocks.BODY.get().defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, bodyFacing(x, z, p == BODY ? 17 : 9))
                    .setValue(WarzoneBlocks.FallenSoldier.SOLDIER, (int) (roll(x, 0, z, 21) * 9))
                    .setValue(WarzoneBlocks.FallenSoldier.POSE, (int) (roll(x, 0, z, 22) * 3)));
            case TRENCH -> {
                set(x, y, z, st(WarzoneBlocks.SANDBAG));
                float h = roll(x, y, z, 11);
                if (h < 0.5f) set(x, y + 1, z, st(WarzoneBlocks.SANDBAG_SLAB));
                else if (h < 0.58f) set(x, y + 1, z, facing(WarzoneBlocks.HELMET, x, z, 12));
                else if (h < 0.62f) set(x, y + 1, z, facing(WarzoneBlocks.FLAG, x, z, 12));
            }
            case WRECK -> set(x, y, z, facing(WarzoneBlocks.WRECKAGE, x, z, 14));
            case RIFLE -> set(x, y, z, facing(WarzoneBlocks.RIFLE, x, z, 16));
            case HELMET -> set(x, y, z, facing(WarzoneBlocks.HELMET, x, z, 18));
            case FLAG -> set(x, y, z, facing(roll(x, 0, z, 19) < 0.3f ? WarzoneBlocks.GCORP_BANNER : WarzoneBlocks.FLAG, x, z, 20));
            case BUSH -> set(x, y, z, Blocks.DEAD_BUSH.defaultBlockState());
            default -> {
            }
        }
    }

    /** The centre: a low mound of earth and sandbags, a ring of them round the top, flags; he stands on it. */
    void buildMound() {
        for (int dx = -7; dx <= 7; dx++)
            for (int dz = -7; dz <= 7; dz++) {
                float r = Mth.sqrt(dx * dx + dz * dz);
                if (r > 7.2f) continue;
                int h = r < 3 ? 2 : r < 5.5f ? 1 : 0;
                int x = cx + dx, z = cz + dz;
                for (int y = cy + 1; y <= cy + h; y++) set(x, y, z, st(r < 3 ? WarzoneBlocks.MUD : WarzoneBlocks.MUD_CRACKED));
                if (r > 2.4f && r < 3.4f) set(x, cy + 3, z, roll(x, 0, z, 21) < 0.7f ? st(WarzoneBlocks.SANDBAG_SLAB) : Blocks.AIR.defaultBlockState());
                if (r >= 6.5f && roll(x, 0, z, 22) < 0.5f) set(x, cy + 1, z, st(WarzoneBlocks.SANDBAG));
            }
        // him, waiting on the top (once: only the chunk holding the spot places him)
        BlockPos stand = standSpot();
        if (clip.isInside(stand) && level.getEntitiesOfClass(com.slop.projectminecraft.abno.Fluchschutze.class, new net.minecraft.world.phys.AABB(stand).inflate(8)).isEmpty()) {
            var f = com.slop.projectminecraft.registry.ModEntities.FLUCHSCHUTZE.get().create(level.getLevel());
            if (f != null) {
                f.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, roll(cx, 0, cz, 35) * 360, 0);
                f.setHome(stand);
                level.addFreshEntity(f);
            }
        }
        set(cx + 3, cy + 3, cz - 2, facing(WarzoneBlocks.FLAG, cx, cz, 23));
        set(cx - 3, cy + 3, cz + 1, facing(WarzoneBlocks.GCORP_BANNER, cx, cz, 24));
        set(cx - 1, cy + 3, cz - 3, facing(WarzoneBlocks.FLAG, cx, cz, 25));
    }

    /** Two shelled tower stumps on opposite edges: hollow shells, broken tops, burnt, red target circles on their faces. */
    void towers() {
        for (int k = 0; k < 2; k++) {
            float a = (float) (roll(k, 0, 0, 26) * Math.PI * 2);
            int tx = cx + Math.round(Mth.cos(a + k * Mth.PI) * (WIRE_R - 9)), tz = cz + Math.round(Mth.sin(a + k * Mth.PI) * (WIRE_R - 9));
            int w = 4 + (int) (roll(k, 0, 0, 27) * 2), d = 3 + (int) (roll(k, 0, 0, 28) * 2), hgt = 12 + (int) (roll(k, 0, 0, 29) * 10);
            for (int x = tx - w; x <= tx + w; x++)
                for (int z = tz - d; z <= tz + d; z++) {
                    boolean shell = x == tx - w || x == tx + w || z == tz - d || z == tz + d;
                    int base = groundY(x, z);
                    // broken top: each column stops at its own height, lower toward one corner
                    int top = cy + hgt - (int) (Math.abs(x - tx + z - tz) * 0.9f) - (int) (roll(x, 0, z, 30) * 4);
                    for (int y = base; y <= top; y++) {
                        if (!shell) {
                            if (y > base) set(x, y, z, Blocks.AIR.defaultBlockState());
                            continue;
                        }
                        float f = roll(x, y, z, 31);
                        if (f < 0.08f) continue; // shell holes
                        boolean window = (y - cy) % 4 == 2 && ((x + z) & 1) == 0 && y < top - 1;
                        if (window) {
                            set(x, y, z, Blocks.AIR.defaultBlockState());
                            continue;
                        }
                        BlockState s = y < cy + 3 ? st(WarzoneBlocks.CONCRETE_BURNT) : f < 0.3f ? st(WarzoneBlocks.CONCRETE_CRACKED) : st(WarzoneBlocks.CONCRETE);
                        set(x, y, z, s);
                    }
                    if (!shell) set(x, base, z, st(WarzoneBlocks.SCORCHED));
                }
            // the target circles: on the face toward the centre, at two heights
            int fx = Integer.signum(cx - tx), fz = Integer.signum(cz - tz);
            boolean alongX = Math.abs(cx - tx) > Math.abs(cz - tz);
            Direction face = alongX ? (fx > 0 ? Direction.EAST : Direction.WEST) : (fz > 0 ? Direction.SOUTH : Direction.NORTH);
            int wx = alongX ? tx + fx * w : tx, wz = alongX ? tz : tz + fz * d;
            for (int y : new int[]{cy + 4, cy + 8}) {
                set(wx, y, wz, WarzoneBlocks.TARGET.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, face));
            }
            // rubble at its foot
            for (int i = 0; i < 18; i++) {
                int rx = tx + (int) ((roll(k, i, 0, 32) - 0.5f) * (w * 2 + 8)), rz = tz + (int) ((roll(k, i, 1, 33) - 0.5f) * (d * 2 + 8));
                int ry = surface(rx, rz);
                if (get(rx, ry, rz).isAir())
                    set(rx, ry, rz, roll(k, i, 2, 34) < 0.5f ? st(WarzoneBlocks.CONCRETE_CRACKED) : WarzoneBlocks.SANDBAG_SLAB.get().defaultBlockState()
                            .setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            }
        }
    }
}
