package com.slop.projectminecraft.ruins;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The whole ruin as one piece, laid out by hand in local coordinates (x east, z "forward", y up from the sub-floor);
 * the piece's orientation turns and mirrors it. Rooms are carved out of whatever stone is there.
 *
 * <pre>
 *  z  0 ┌──────── corridor ────────┬─ unit 1 (chapel) ─┐
 *     6 │ lobby ┌──── main room ───┤                   │
 *       │ shaft │  monitors        ├─ unit 2 (sealed) ─┤  &lt;- straight line: tank, corridor, his window
 *       │       │   [tank]  term.  │                   │
 *    28 │       └─ records ────────┼─ unit 3 (broken) ─┤
 *    37            corridor (on) ─┼─ unit 4 (Scorched Girl)
 *    52            corridor (on) ─┼─ unit 5 (the Mountain's pit, 8 deep)
 *  x    0      13                 35    45              57 59
 * The corridor is nine wide and eight tall inside (room for the big abnormalities when they break out), its doorway into the
 * main room seven by seven.
 * </pre>
 *
 * Local facing: a state facing NORTH faces local +z, SOUTH faces -z, EAST +x, WEST -x (how {@link StructurePiece}
 * turns states).
 */
public class LCorpRuinsPiece extends StructurePiece {
    public static final int WIDTH = 60, DEPTH = 36, ROOMS_HEIGHT = 10;
    /** The corridor: its west wall (the main room's east wall), the middle of it, its height (ceiling at y HALL_H). */
    public static final int HALL_W = 35, HALL_X = 40, HALL_H = 9;
    static final Direction PZ = Direction.NORTH, NZ = Direction.SOUTH, PX = Direction.EAST, NX = Direction.WEST;
    /** The shaft's inside (local), and the three containment units' centres along z; unit 2 is the sealed one. */
    static final int SHAFT_X = 5, SHAFT_Z = 16;
    public static final int[] UNIT_Z = {7, 17, 27};
    public static final int UNIT_FRONT = 45, UNIT_BACK = 57, SEALED_UNIT = 1;
    /** Unit 3 holds The Dreaming Current: rebuilt for him, its ceiling raised (he sits 4.9 blocks tall). */
    public static final int DREAMING_UNIT = 2, DREAM_H = 9, ONE_SIN_UNIT = 0;
    /** Unit 4, past unit 3 at the corridor's south end (beyond {@link #DEPTH}, which the consoles' ruin corners keep): Scorched Girl. */
    public static final int SCORCHED_Z = 37;
    /** Unit 5, past unit 4: the Mountain of Smiling Bodies' pit, its floor {@link #PIT} under the corridor's, its back wall at x 55. */
    public static final int MOUNTAIN_Z = 52, PIT = 8, MOUNTAIN_BACK = 59, BOX_DEPTH = 61;
    /** The tool rooms, west of the corridor's far stretch: Old Faith and Promise (unit 6) and the Backward Clock (unit 7); their west walls, centres along z, height. */
    public static final int TOOL_X0 = 24, FAITH_Z = 42, CLOCK_Z = 54, TOOL_H = 6, ORB_Y = 2;
    static final ResourceKey<LootTable> RECORDS_LOOT = ResourceKey.create(Registries.LOOT_TABLE, ProjectMinecraft.id("chests/lcorp_records"));

    /** The surface above the shaft (local y), and the salt for the wear and tear (so every chunk agrees on it). */
    private final int top;
    private final long salt;
    private WorldGenLevel level;
    private BoundingBox clip;

    private LCorpRuinsPiece(int x, int y, int z, Direction dir, int top, long salt) {
        super(LCorpRuins.PIECE.get(), 0, makeBoundingBox(x, y, z, dir, WIDTH, Math.max(ROOMS_HEIGHT, top + 3), BOX_DEPTH));
        setOrientation(dir);
        this.top = top;
        this.salt = salt;
    }

    public LCorpRuinsPiece(CompoundTag tag) {
        super(LCorpRuins.PIECE.get(), tag);
        top = tag.getInt("Top");
        salt = tag.getLong("Salt");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putInt("Top", top);
        tag.putLong("Salt", salt);
    }

    /** Places it in the chunk: a random turn, its floor 18+ blocks under the ground above the shaft (deeper is likelier). */
    static LCorpRuinsPiece create(Structure.GenerationContext ctx) {
        RandomSource r = ctx.random();
        ChunkPos cp = ctx.chunkPos();
        Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(r);
        int x = cp.getMinBlockX(), z = cp.getMinBlockZ();
        LCorpRuinsPiece probe = new LCorpRuinsPiece(x, 0, z, dir, 0, 0);
        int sx = probe.getWorldX(SHAFT_X + 1, SHAFT_Z + 1), sz = probe.getWorldZ(SHAFT_X + 1, SHAFT_Z + 1);
        int surface = ctx.chunkGenerator().getFirstOccupiedHeight(sx, sz, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        int floor = Math.min(surface - 18, r.nextIntBetweenInclusive(-30, 6));
        floor = Math.max(floor, ctx.heightAccessor().getMinBuildHeight() + 12);
        return new LCorpRuinsPiece(x, floor, z, dir, surface - floor, r.nextLong());
    }

    BlockPos origin() {
        return getWorldPos(SHAFT_X + 1, 1, SHAFT_Z + 1);
    }

    /** A spot in the ruin's own coordinates, in the world (the abnormality work and the tours find things with it). */
    public BlockPos world(int x, int y, int z) {
        return getWorldPos(x, y, z);
    }

    public int top() {
        return top;
    }

    // ------------------------------------------------------------------ helpers

    /** 0..1, the same for this spot in every chunk that draws it. */
    float roll(int x, int y, int z, int what) {
        long h = Mth.getSeed(getWorldX(x, z), getWorldY(y), getWorldZ(x, z)) ^ salt ^ (what * 0x9E3779B97F4A7C15L);
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    void set(int x, int y, int z, BlockState s) {
        placeBlock(level, s, x, y, z, clip);
    }

    void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, s);
    }

    /** A wall block, worn: cracked panels and the odd hole down to the rock. */
    BlockState worn(BlockState s, int x, int y, int z, float wear) {
        float f = roll(x, y, z, 1);
        if (f < wear * 0.25f) return f < wear * 0.12f ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.TUFF.defaultBlockState();
        if (f < wear) {
            if (s.is(LCorpBlocks.WALL.get())) return LCorpBlocks.WALL_CRACKED.get().defaultBlockState();
            if (s.is(LCorpBlocks.CELL_WALL.get())) return LCorpBlocks.CELL_WALL_CRACKED.get().defaultBlockState();
            if (s.is(LCorpBlocks.FLOOR.get()) || s.is(LCorpBlocks.CELL_FLOOR.get())) return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        }
        return s;
    }

    /** A room: walls, floor and ceiling worn by {@code wear}, the inside cleared. */
    void room(int x0, int z0, int x1, int z1, int h, BlockState wall, BlockState floor, BlockState ceiling, float wear) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = 0; y <= h; y++) {
            boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
            BlockState s = y == 0 ? floor : y == h ? ceiling : edge ? wall : Blocks.AIR.defaultBlockState();
            set(x, y, z, s.isAir() ? s : worn(s, x, y, z, wear));
        }
    }

    static BlockState state(net.neoforged.neoforge.registries.DeferredBlock<?> b) {
        return b.get().defaultBlockState();
    }

    BlockState facing(net.neoforged.neoforge.registries.DeferredBlock<? extends LCorpBlocks.Facing> b, Direction d) {
        return b.get().defaultBlockState().setValue(LCorpBlocks.Facing.FACING, d);
    }

    void lamp(int x, int y, int z) {
        float f = roll(x, y, z, 2);
        set(x, y, z, state(f < 0.55f ? LCorpBlocks.LAMP : f < 0.75f ? LCorpBlocks.EMERGENCY_LAMP : LCorpBlocks.LAMP_BROKEN));
    }

    void cobwebs(int x0, int y0, int z0, int x1, int y1, int z1, float chance) {
        // up under the ceiling only, a third as many as asked: they hang in corners, not in your face
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++)
            if (roll(x, y1, z, 3) < chance * 0.35f) set(x, y1, z, Blocks.COBWEB.defaultBlockState());
    }

    /** Fallen ceiling: a heap of rubble, highest in the middle, and the hole it left above. */
    void collapse(int cx, int cz, int r, int floorY, int ceilY) {
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
            float d = Mth.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz)) / r;
            if (d > 1) continue;
            int heap = (int) ((1 - d) * (r * 0.9f) + roll(x, 0, z, 4) * 1.5f);
            for (int y = floorY; y < floorY + heap && y < ceilY; y++) {
                float f = roll(x, y, z, 5);
                set(x, y, z, (f < 0.35f ? Blocks.GRAVEL : f < 0.6f ? Blocks.COBBLED_DEEPSLATE : f < 0.8f ? Blocks.TUFF
                        : f < 0.9f ? LCorpBlocks.WALL_CRACKED.get() : Blocks.DEEPSLATE).defaultBlockState());
            }
            if (d < 0.7f) for (int y = ceilY; y <= ceilY + 1 + (int) ((0.7f - d) * 3); y++) set(x, y, z, Blocks.CAVE_AIR.defaultBlockState());
        }
    }

    /** Two-wide art (the poster) whose columns read left to right for someone facing the wall, however the ruin is turned. */
    void poster(int x, int z, int dx, int dz, int y0, Direction face) {
        // the viewer looks against the poster's world facing; their right is that facing turned anticlockwise
        Direction worldFace = rotateLocal(face);
        Direction right = worldFace.getCounterClockWise();
        int ax = getWorldX(x, z), az = getWorldZ(x, z), bx = getWorldX(x + dx, z + dz), bz = getWorldZ(x + dx, z + dz);
        boolean aLeft = (bx - ax) * right.getStepX() + (bz - az) * right.getStepZ() > 0;
        for (int row = 0; row < 3; row++) {
            int y = y0 + 2 - row;
            set(x, y, z, facing(LCorpBlocks.POSTER, face).setValue(LCorpBlocks.Poster.PART, row * 2 + (aLeft ? 0 : 1)));
            set(x + dx, y, z + dz, facing(LCorpBlocks.POSTER, face).setValue(LCorpBlocks.Poster.PART, row * 2 + (aLeft ? 1 : 0)));
        }
    }

    /** Where a local facing points in the world (the same turn {@link StructurePiece#placeBlock} gives states). */
    Direction rotateLocal(Direction d) {
        Direction o = getOrientation();
        BlockState probe = Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, d);
        if (getMirror() != net.minecraft.world.level.block.Mirror.NONE) probe = probe.mirror(getMirror());
        if (getRotation() != net.minecraft.world.level.block.Rotation.NONE) probe = probe.rotate(getRotation());
        return o == null ? d : probe.getValue(net.minecraft.world.level.block.FurnaceBlock.FACING);
    }

    BlockState pipe(Direction d) {
        return Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, d);
    }

    // ------------------------------------------------------------------ the layout

    @Override
    public synchronized void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        this.level = level;
        this.clip = box;
        BlockState wall = state(LCorpBlocks.WALL), trim = state(LCorpBlocks.WALL_TRIM), floor = state(LCorpBlocks.FLOOR), ceil = state(LCorpBlocks.CEILING);
        BlockState cell = state(LCorpBlocks.CELL_WALL), cellFloor = state(LCorpBlocks.CELL_FLOOR), hazard = state(LCorpBlocks.HAZARD);

        // ---- the corridor, the main room, the lobby and the records room
        room(HALL_W, 0, UNIT_FRONT, 34, HALL_H, wall, floor, ceil, 0.14f);
        room(13, 6, 35, 28, 9, wall, floor, ceil, 0.12f);
        room(1, 10, 13, 24, 7, wall, floor, ceil, 0.2f);
        room(17, 28, 31, 35, 6, wall, floor, ceil, 0.18f);

        // ---- the main room (Control Team)
        for (int x = 14; x <= 34; x++) {
            // trim bands along the bottom and top of the walls
            for (int y : new int[]{1, 8}) {
                set(x, y, 6, trim);
                set(x, y, 28, trim);
            }
        }
        for (int z = 7; z <= 27; z++) for (int y : new int[]{1, 8}) {
            set(13, y, z, trim);
            set(35, y, z, trim);
        }
        // the monitor wall, framed by hazard stripes, and the Sephirot poster beside it
        for (int x = 17; x <= 30; x++) for (int y = 3; y <= 6; y++)
            set(x, y, 6, (x - 17) % 5 == 4 ? trim : roll(x, y, 6, 6) < 0.2f ? state(LCorpBlocks.WALL_CRACKED) : state(LCorpBlocks.MONITOR));
        for (int y = 2; y <= 7; y++) {
            set(16, y, 6, hazard);
            set(31, y, 6, hazard);
        }
        poster(32, 6, 1, 0, 3, PZ);
        // desks under the monitors
        for (int x = 17; x <= 30; x++) if ((x - 17) % 5 != 4) {
            set(x, 1, 9, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
            if (roll(x, 1, 10, 7) < 0.5f) set(x, 1, 10, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, PZ));
        }
        // the pillars
        for (int[] p : new int[][]{{18, 12}, {30, 12}, {18, 22}, {30, 22}}) fill(p[0], 1, p[1], p[0], 8, p[1], trim);
        // the Enkephalin tank, its hazard ring, the pipes to the ceiling, and the Extraction terminal facing it
        for (int x = 21; x <= 27; x++) for (int z = 14; z <= 20; z++) if (x == 21 || x == 27 || z == 14 || z == 20) set(x, 0, z, hazard);
        fill(23, 1, 16, 25, 1, 18, state(LCorpBlocks.TANK_BASE));
        // the glass knows its neighbours up front (local +x east, +z "north"), so the posts stand only on the outer corners
        for (int x = 23; x <= 25; x++) for (int z = 16; z <= 18; z++) {
            BlockState g = state(LCorpBlocks.TANK_GLASS).setValue(LCorpBlocks.TankGlass.EAST, x < 25).setValue(LCorpBlocks.TankGlass.WEST, x > 23)
                    .setValue(LCorpBlocks.TankGlass.NORTH, z < 18).setValue(LCorpBlocks.TankGlass.SOUTH, z > 16);
            fill(x, 2, z, x, 4, z, g);
        }
        fill(23, 5, 16, 25, 5, 18, state(LCorpBlocks.TANK_CAP));
        for (int[] p : new int[][]{{23, 16}, {25, 16}, {23, 18}, {25, 18}, {24, 17}}) fill(p[0], 6, p[1], p[0], 8, p[1], pipe(Direction.UP));
        set(24, 1, 21, facing(LCorpBlocks.EXTRACTION_TERMINAL, PZ));
        // lamps, the copper pipe along the back wall
        for (int x : new int[]{18, 24, 30}) for (int z : new int[]{10, 17, 24}) if (!(x == 24 && z == 17)) lamp(x, 9, z);
        for (int x = 14; x <= 34; x++) set(x, 7, 27, pipe(PX));
        for (int z = 7; z <= 27; z++) set(34, 7, z, pipe(PZ));
        // through: to the lobby, the corridor (in line with the sealed unit's window) and the records room
        fill(13, 1, 15, 13, 4, 18, Blocks.AIR.defaultBlockState());
        // the doorway into the corridor: seven by seven, for whatever breaks out
        fill(35, 1, 14, 35, 7, 20, Blocks.AIR.defaultBlockState());
        fill(23, 1, 28, 25, 3, 28, Blocks.AIR.defaultBlockState());
        cobwebs(14, 6, 7, 34, 8, 27, 0.025f);

        // ---- the lobby and the elevator shaft up to the surface
        int shaftTop = top;
        for (int y = 0; y <= shaftTop; y++) for (int x = SHAFT_X - 1; x <= SHAFT_X + 3; x++) for (int z = SHAFT_Z - 1; z <= SHAFT_Z + 3; z++) {
            boolean edge = x == SHAFT_X - 1 || x == SHAFT_X + 3 || z == SHAFT_Z - 1 || z == SHAFT_Z + 3;
            if (edge) set(x, y, z, y >= shaftTop - 1 ? trim : worn(y % 6 == 0 ? trim : wall, x, y, z, 0.3f));
            else if (y > 0) set(x, y, z, Blocks.AIR.defaultBlockState());
        }
        // the clear-out above the hatch, and a curb around it
        for (int x = SHAFT_X - 2; x <= SHAFT_X + 4; x++) for (int z = SHAFT_Z - 2; z <= SHAFT_Z + 4; z++) {
            boolean ring = x == SHAFT_X - 2 || x == SHAFT_X + 4 || z == SHAFT_Z - 2 || z == SHAFT_Z + 4;
            if (ring) {
                set(x, shaftTop - 1, z, trim);
                if (roll(x, shaftTop, z, 8) < 0.7f) set(x, shaftTop, z, Blocks.IRON_BARS.defaultBlockState());
            } else if (x == SHAFT_X - 1 || x == SHAFT_X + 3 || z == SHAFT_Z - 1 || z == SHAFT_Z + 3) {
                set(x, shaftTop, z, trim);
            }
            for (int y = shaftTop + 1; y <= shaftTop + 2; y++) if (!ring) set(x, y, z, Blocks.AIR.defaultBlockState());
        }
        // the ladder up the west side; the elevator doors torn open into the lobby; the car's wreck at the bottom
        for (int y = 1; y < shaftTop; y++) set(SHAFT_X, y, SHAFT_Z + 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, PX));
        fill(SHAFT_X + 3, 1, SHAFT_Z, SHAFT_X + 3, 3, SHAFT_Z + 2, Blocks.AIR.defaultBlockState());
        fill(SHAFT_X + 1, 1, SHAFT_Z, SHAFT_X + 2, 1, SHAFT_Z + 2, Blocks.IRON_TRAPDOOR.defaultBlockState());
        set(SHAFT_X + 2, 2, SHAFT_Z + 2, Blocks.IRON_BARS.defaultBlockState());
        for (int y = 4; y < Math.min(shaftTop, 12); y++) set(SHAFT_X + 2, y, SHAFT_Z, Blocks.CHAIN.defaultBlockState());
        // hazard stripes in front of the elevator, a bench, the lamps
        fill(SHAFT_X + 4, 0, SHAFT_Z, SHAFT_X + 5, 0, SHAFT_Z + 2, hazard);
        for (int z = 12; z <= 14; z++) set(12, 1, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, PX));
        lamp(10, 7, 13);
        lamp(10, 7, 21);
        collapse(3, 22, 3, 1, 7);
        cobwebs(2, 4, 11, 12, 6, 23, 0.04f);

        // ---- the records room: shelves, filing cabinets, and what's left in the chests
        for (int x = 18; x <= 30; x++) for (int y = 1; y <= 3; y++) if (roll(x, y, 34, 9) < 0.85f) set(x, y, 34, Blocks.BOOKSHELF.defaultBlockState());
        for (int z = 29; z <= 33; z++) for (int y = 1; y <= 2; y++) if (roll(18, y, z, 10) < 0.8f) set(18, y, z, Blocks.BARREL.defaultBlockState());
        for (int z = 29; z <= 33; z++) set(30, 1, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        pcCorner();
        createChest(level, box, random, 21, 1, 31, RECORDS_LOOT);
        createChest(level, box, random, 27, 1, 32, RECORDS_LOOT);
        lamp(24, 6, 31);
        cobwebs(18, 3, 29, 30, 5, 34, 0.08f);

        // ---- the corridor: lamps down the middle, the north end caved in
        for (int z = 3; z <= 31; z += 4) lamp(HALL_X, HALL_H, z);
        for (int z = 1; z <= 33; z++) set(HALL_W + 1, HALL_H - 1, z, pipe(PZ));
        collapse(HALL_X, 2, 3, 1, HALL_H);
        cobwebs(HALL_W + 1, HALL_H - 2, 1, UNIT_FRONT - 1, HALL_H - 1, 33, 0.03f);

        // ---- the containment units
        for (int i = 0; i < UNIT_Z.length; i++) unit(i, UNIT_Z[i], cell, cellFloor, hazard);
        scorchedWing();
        mountainWing();

        // ---- the Extraction Department, off the main room's west wall
        extraction();

        // ---- the tool rooms, off the corridor's far stretch (opposite units 4 and 5)
        toolRooms();
    }

    /** The Extraction Department's corners (local): the room west of the main room, south of the lobby. */
    static final int EX_X0 = 1, EX_Z0 = 25, EX_X1 = 12, EX_Z1 = 35, EX_H = 7, EX_DOOR_Z = 26;
    /** Where the machine's core stands (local), its front toward the door. */
    public static final int EX_CORE_X = 6, EX_CORE_Z = 30;

    /**
     * The two tool rooms, off the corridor's west wall opposite units 4 and 5 (tools have no work console: they're used in
     * place). Unit 6: Old Faith and Promise hangs from the middle of the ceiling over a hazard ring. Unit 7: the Backward Clock
     * on a dark plinth facing the door. Each with a containment door, its number and a hazard strip at the threshold.
     */
    /** A lever on the corridor side of a wall (facing away from it), opening the containment door beside it through the wall. */
    void lever(int x, int y, int z, Direction away) {
        set(x, y, z, Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                .setValue(net.minecraft.world.level.block.LeverBlock.FACING, away));
    }

    void toolRooms() {
        BlockState wall = state(LCorpBlocks.CELL_WALL), floor = state(LCorpBlocks.CELL_FLOOR), hazard = state(LCorpBlocks.HAZARD);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState door = LCorpBlocks.CONTAINMENT_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, NX).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        int[][] rooms = {{FAITH_Z, 6}, {CLOCK_Z, 7}};
        for (int[] r : rooms) {
            int c = r[0];
            room(TOOL_X0, c - 4, HALL_W, c + 4, TOOL_H, wall, floor, wall, 0.05f);
            // the door through the corridor's wall, the threshold striped, its number beside it on the corridor side
            set(HALL_W, 1, c - 2, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            set(HALL_W, 2, c - 2, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            lever(HALL_W + 1, 2, c - 1, PX);
            fill(HALL_W, 2, c, HALL_W, 4, c + 2, state(LCorpBlocks.OBSERVATION_WINDOW));
            set(HALL_W, 4, c + 3, facing(LCorpBlocks.UNIT_NUMBER, PX).setValue(LCorpBlocks.Number.DIGIT, r[1]));
            for (int z = c - 3; z <= c + 3; z++) set(HALL_W - 1, 0, z, hazard);
            // lights in the corners of the ceiling
            for (int x : new int[]{TOOL_X0 + 2, HALL_W - 2}) for (int z : new int[]{c - 2, c + 2}) set(x, TOOL_H, z, state(LCorpBlocks.LAMP));
        }
        // unit 6: Old Faith and Promise, hanging from the middle of the ceiling, a hazard ring under it
        int fx = (TOOL_X0 + HALL_W) / 2;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) set(fx + dx, 0, FAITH_Z + dz, hazard);
        set(fx, ORB_Y, FAITH_Z, state(com.slop.projectminecraft.abno.tools.OldFaith.BLOCK)
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, PX));                      // facing the door and window     // its ropes run up to the ceiling
        // unit 7: the Backward Clock on a plinth against the back wall, facing the door
        set(TOOL_X0 + 2, 1, CLOCK_Z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        set(TOOL_X0 + 2, 2, CLOCK_Z, com.slop.projectminecraft.abno.tools.BackwardClock.BLOCK.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, PX));
        for (int z = CLOCK_Z - 1; z <= CLOCK_Z + 1; z++) set(TOOL_X0 + 3, 0, z, hazard);
    }

    /**
     * The Extraction Department: a clean room (it was the one place still running) with the Extraction machine in the
     * middle facing the door, a hazard ring round it, the feed pipes along the ceiling, a monitor wall behind it, and the
     * lit EXTRACTION sign over the door on the main room's side.
     */
    void extraction() {
        BlockState wall = state(LCorpBlocks.WALL), trim = state(LCorpBlocks.WALL_TRIM), floor = state(LCorpBlocks.FLOOR), ceil = state(LCorpBlocks.CEILING);
        BlockState hazard = state(LCorpBlocks.HAZARD), air = Blocks.AIR.defaultBlockState();
        room(EX_X0, EX_Z0, EX_X1, EX_Z1, EX_H, wall, floor, ceil, 0.05f);
        for (int x = EX_X0 + 1; x < EX_X1; x++) for (int y : new int[]{1, 6}) {
            set(x, y, EX_Z0, trim);
            set(x, y, EX_Z1, trim);
        }
        for (int z = EX_Z0 + 1; z < EX_Z1; z++) for (int y : new int[]{1, 6}) {
            set(EX_X0, y, z, trim);
            set(EX_X1, y, z, trim);
        }
        // the door through both walls, hazard stripes across its floor, a frame of trim round it on the main room side
        fill(EX_X1, 1, EX_DOOR_Z, 13, 3, EX_DOOR_Z, air);
        set(EX_X1, 0, EX_DOOR_Z, hazard);
        set(13, 0, EX_DOOR_Z, hazard);
        for (int y = 1; y <= 3; y++) {
            set(13, y, EX_DOOR_Z - 1, trim);
            set(13, y, EX_DOOR_Z + 1, trim);
        }
        sign(13, EX_DOOR_Z - 1, 1, 4, PX);
        // the machine, the hazard ring round it, the pipes that feed it along the ceiling (both sides: the pump stands on
        // its right, whichever way the ruin turned)
        for (int x = EX_CORE_X - 2; x <= EX_CORE_X + 2; x++) for (int z = EX_CORE_Z - 3; z <= EX_CORE_Z + 3; z++)
            if (x == EX_CORE_X - 2 || x == EX_CORE_X + 2 || z == EX_CORE_Z - 3 || z == EX_CORE_Z + 3) set(x, 0, z, hazard);
        for (int x = EX_X0 + 1; x < EX_X1; x++) {
            set(x, 6, EX_CORE_Z - 2, pipe(PX));
            set(x, 6, EX_CORE_Z + 2, pipe(PX));
        }
        BlockPos core = world(EX_CORE_X, 1, EX_CORE_Z);
        com.slop.projectminecraft.abno.Extractor.build(level, core, rotateLocal(PX), clip);
        // the monitor wall behind it, a desk under it
        for (int z = EX_CORE_Z - 2; z <= EX_CORE_Z + 2; z++) for (int y = 2; y <= 4; y++)
            set(EX_X0, y, z, z == EX_CORE_Z - 2 || z == EX_CORE_Z + 2 ? trim : state(LCorpBlocks.MONITOR));
        for (int z = EX_CORE_Z - 1; z <= EX_CORE_Z + 1; z++) set(EX_X0 + 1, 1, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        // the stores: barrels in the corners, a lectern for the records
        for (int[] b : new int[][]{{2, 34}, {3, 34}, {2, 33}, {11, 34}, {10, 34}, {2, 26}})
            set(b[0], 1, b[1], Blocks.BARREL.defaultBlockState());
        set(3, 2, 34, Blocks.BARREL.defaultBlockState());
        set(10, 1, 27, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, NX));
        // the lights (all still working in here) and a little dust
        for (int[] l : new int[][]{{4, 27}, {4, 33}, {9, 27}, {9, 33}, {10, 30}}) set(l[0], EX_H, l[1], state(LCorpBlocks.LAMP));
        cobwebs(EX_X0 + 1, 5, EX_Z0 + 1, EX_X1 - 1, 6, EX_Z1 - 1, 0.02f);
    }

    /** The three-wide EXTRACTION sign, its letters reading left to right for someone facing it, however the ruin is turned. */
    void sign(int x, int z0, int dz, int y, Direction face) {
        Direction worldFace = rotateLocal(face);
        Direction right = worldFace.getCounterClockWise();
        int ax = getWorldX(x, z0), az = getWorldZ(x, z0), bx = getWorldX(x, z0 + dz), bz = getWorldZ(x, z0 + dz);
        boolean forward = (bx - ax) * right.getStepX() + (bz - az) * right.getStepZ() > 0;
        for (int i = 0; i < 3; i++)
            set(x, y, z0 + i * dz, facing(LCorpBlocks.EXTRACTION_SIGN, face).setValue(LCorpBlocks.Sign.PART, forward ? i : 2 - i));
    }

    /**
     * Old worlds: a ruin generated before the Extraction Department gets it built on the first time its work console runs
     * (once its chunks are loaded). True once done, or if there's no ruin to build it in.
     */
    public static boolean retrofit(net.minecraft.server.level.ServerLevel level, BlockPos console) {
        net.minecraft.world.level.levelgen.structure.StructureStart start = level.structureManager().getStructureWithPieceAt(console,
                h -> h.value() instanceof LCorpRuins);
        if (!start.isValid()) return true;
        for (StructurePiece p : start.getPieces()) {
            if (!(p instanceof LCorpRuinsPiece piece)) continue;
            BoundingBox area = BoundingBox.fromCorners(piece.world(EX_X0, 0, EX_Z0 - 1), piece.world(14, EX_H + 1, EX_Z1));
            for (int x : new int[]{area.minX(), area.maxX()}) for (int z : new int[]{area.minZ(), area.maxZ()})
                if (!level.isLoaded(new BlockPos(x, area.minY(), z))) return false;
            piece.level = level;
            piece.clip = piece.getBoundingBox();
            piece.extraction();
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Built the Extraction Department into the L Corp ruin at {}", piece.world(EX_CORE_X, 1, EX_CORE_Z));
            return true;
        }
        return true;
    }

    /** The records room's desk: the facility PC (LC-OS) where the lectern was, and the Enkephalin tap at its end, both facing the room. */
    void pcCorner() {
        set(PC_X, 1, PC_Z, state(LCorpBlocks.FACILITY_PC).setValue(LCorpBlocks.Facing.FACING, NX));
        set(PC_X, 1, TAP_Z, state(LCorpBlocks.ENKEPHALIN_TAP).setValue(LCorpBlocks.Facing.FACING, NX));
    }

    /** Where the PC and the tap stand (local). */
    public static final int PC_X = 30, PC_Z = 31, TAP_Z = 33;

    /**
     * Old worlds: the records room's lectern becomes the PC (and the tap goes in beside it), the first time Der Freischütz's
     * console runs with that spot loaded. Only while the lectern is still there. True once done, or if there's nothing to do.
     */
    public static boolean retrofitPc(net.minecraft.server.level.ServerLevel level, BlockPos console) {
        net.minecraft.world.level.levelgen.structure.StructureStart start = level.structureManager().getStructureWithPieceAt(console,
                h -> h.value() instanceof LCorpRuins);
        if (!start.isValid()) return true;
        for (StructurePiece p : start.getPieces()) {
            if (!(p instanceof LCorpRuinsPiece piece)) continue;
            BlockPos pc = piece.world(PC_X, 1, PC_Z), tap = piece.world(PC_X, 1, TAP_Z);
            if (!level.isLoaded(pc) || !level.isLoaded(tap)) return false;
            if (!level.getBlockState(pc).is(Blocks.LECTERN)) return true;
            piece.level = level;
            piece.clip = piece.getBoundingBox();
            piece.pcCorner();
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Put the facility PC into the L Corp ruin's records room at {}", pc);
            return true;
        }
        return true;
    }

    /** The Enkephalin tank's glass (local x 23..25, y 2..4, z 16..18), which a work console keeps filled. */
    java.util.List<BlockPos> tankGlass() {
        java.util.List<BlockPos> glass = new java.util.ArrayList<>();
        for (int x = 23; x <= 25; x++) for (int y = 2; y <= 4; y++) for (int z = 16; z <= 18; z++) glass.add(world(x, y, z));
        return glass;
    }

    /**
     * The Dreaming Current's unit (unit 3), rebuilt for him: the mint cell with its ceiling raised to 8 inside, a child's room
     * in it (an ocean mural across the back wall, a small bed, a picture book on a lectern, the candy jar, a light-blue rug where
     * he sits, sea lanterns for light), and outside the door, a tall observation window, the number and his work console.
     */
    void dreamingUnit(int c) {
        BlockState cell = state(LCorpBlocks.CELL_WALL), cellFloor = state(LCorpBlocks.CELL_FLOOR), hazard = state(LCorpBlocks.HAZARD);
        BlockState air = Blocks.AIR.defaultBlockState();
        // clear what the old broken unit left (rubble, webs), then the cell, taller than the rest
        fill(UNIT_FRONT + 1, 1, c - 4, UNIT_BACK - 1, DREAM_H - 1, c + 4, air);
        room(UNIT_FRONT, c - 5, UNIT_BACK, c + 5, DREAM_H, cell, cellFloor, cell, 0);
        // the ocean mural on the back wall: sky with clouds and a sun, the sea in bands with a wave line and foam, sand below
        for (int z = c - 4; z <= c + 4; z++) for (int y = 1; y < DREAM_H; y++) {
            int k = z - (c - 4), wave = 4 + ((k % 4 == 1 || k % 4 == 2) ? 1 : 0);
            Block b;
            if (y == 1) b = Blocks.SMOOTH_SANDSTONE;
            else if (y < wave - 1) b = Blocks.BLUE_CONCRETE;
            else if (y < wave) b = Blocks.CYAN_CONCRETE;
            else if (y == wave) b = (k % 4 == 1) ? Blocks.WHITE_CONCRETE : Blocks.LIGHT_BLUE_CONCRETE;
            else if (y == 7 && k == 7) b = Blocks.YELLOW_CONCRETE;
            else if ((y == 7 && (k == 1 || k == 2)) || (y == 6 && (k == 4 || k == 5))) b = Blocks.WHITE_CONCRETE;
            else b = Blocks.LIGHT_BLUE_TERRACOTTA;
            set(UNIT_BACK, y, z, b.defaultBlockState());
        }
        set(UNIT_BACK, DREAM_H - 1, c, facing(LCorpBlocks.UNIT_NUMBER, NX).setValue(LCorpBlocks.Number.DIGIT, DREAMING_UNIT + 1));
        // his corner of the room: a small bed, the picture book, the candy jar, the rug where he sits
        BlockState bed = Blocks.LIGHT_BLUE_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, PX);
        set(UNIT_BACK - 1, 1, c - 4, bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        set(UNIT_BACK - 2, 1, c - 4, bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
        set(UNIT_BACK - 1, 1, c + 4, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, NX)
                .setValue(net.minecraft.world.level.block.LecternBlock.HAS_BOOK, true));
        BlockPos lectern = world(UNIT_BACK - 1, 1, c + 4);
        if (clip.isInside(lectern) && level.getBlockEntity(lectern) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lb)
            lb.setBook(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOOK));
        set(UNIT_BACK - 1, 1, c + 2, Blocks.DECORATED_POT.defaultBlockState());
        fill(UNIT_FRONT + 4, 1, c - 2, UNIT_FRONT + 8, 1, c + 2, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
        // the light: sea lanterns let into the ceiling, and the hazard line before the window
        for (int x : new int[]{UNIT_FRONT + 3, UNIT_FRONT + 9}) for (int z : new int[]{c - 2, c + 2}) set(x, DREAM_H, z, Blocks.SEA_LANTERN.defaultBlockState());
        for (int z = c - 4; z <= c + 4; z++) set(UNIT_FRONT + 1, 0, z, hazard);
        // outside: the door, the tall window (to see all of him), the number beside it, the work console by the door
        BlockState door = LCorpBlocks.CONTAINMENT_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, PX).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        set(UNIT_FRONT, 1, c - 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(UNIT_FRONT, 2, c - 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        lever(UNIT_FRONT - 1, 2, c - 2, NX);
        fill(UNIT_FRONT, 2, c - 1, UNIT_FRONT, 5, c + 2, state(LCorpBlocks.OBSERVATION_WINDOW));
        set(UNIT_FRONT, 4, c + 4, facing(LCorpBlocks.UNIT_NUMBER, NX).setValue(LCorpBlocks.Number.DIGIT, DREAMING_UNIT + 1));
        set(UNIT_FRONT - 1, 1, c - 4, facing(LCorpBlocks.WORK_CONSOLE, NX));
        BlockPos console = world(UNIT_FRONT - 1, 1, c - 4);
        if (clip.isInside(console) && level.getBlockEntity(console) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be)
            be.setup("dreaming", world(UNIT_FRONT + 1, 1, c - 4), world(UNIT_BACK - 1, DREAM_H - 1, c + 4), world(UNIT_FRONT + 6, 1, c), world(24, 1, 21), tankGlass(),
                    world(1, 1, 0), world(UNIT_BACK, 1, DEPTH - 1));
    }

    /**
     * One Sin's unit (unit 1), rebuilt as a quiet chapel: dark wood floor, a red runner from the window to where he floats,
     * kneelers in two rows facing him, candles on the stands by the back wall, a golden stained-glass window lit from behind on
     * the back wall, the mint walls left as they are; and outside, the door, the observation window, the number, his console.
     */
    void oneSinUnit(int c) {
        BlockState cell = state(LCorpBlocks.CELL_WALL), cellFloor = state(LCorpBlocks.CELL_FLOOR), hazard = state(LCorpBlocks.HAZARD);
        BlockState air = Blocks.AIR.defaultBlockState();
        int h = 7;
        fill(UNIT_FRONT + 1, 1, c - 4, UNIT_BACK - 1, h - 1, c + 4, air);
        room(UNIT_FRONT, c - 5, UNIT_BACK, c + 5, h, cell, cellFloor, cell, 0);
        // the floor: dark oak, the runner down the middle to him
        fill(UNIT_FRONT + 1, 0, c - 4, UNIT_BACK - 1, 0, c + 4, Blocks.DARK_OAK_PLANKS.defaultBlockState());
        fill(UNIT_FRONT + 2, 1, c, UNIT_BACK - 2, 1, c, Blocks.RED_CARPET.defaultBlockState());
        // the kneelers: dark oak stairs in two rows either side of the runner, facing him (east)
        BlockState kneel = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, PX);
        for (int x : new int[]{UNIT_FRONT + 3, UNIT_FRONT + 5}) for (int z : new int[]{c - 3, c - 2, c + 2, c + 3}) set(x, 1, z, kneel);
        // the back wall: a stained-glass window, golden in the middle, lit from behind; candles on stands beside it
        for (int z = c - 2; z <= c + 2; z++) for (int y = 2; y <= 5; y++) {
            boolean mid = Math.abs(z - c) <= 1 && y >= 3 && y <= 4;
            set(UNIT_BACK, y, z, (mid ? Blocks.YELLOW_STAINED_GLASS : Math.abs(z - c) == 2 || y == 2 || y == 5 ? Blocks.ORANGE_STAINED_GLASS : Blocks.WHITE_STAINED_GLASS).defaultBlockState());
            set(UNIT_BACK + 1, y, z, Blocks.GLOWSTONE.defaultBlockState());
        }
        BlockState candles = Blocks.WHITE_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3)
                .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true);
        for (int z : new int[]{c - 4, c + 4}) {
            set(UNIT_BACK - 1, 1, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
            set(UNIT_BACK - 1, 2, z, candles);
            set(UNIT_FRONT + 2, 1, z, candles);
        }
        set(UNIT_BACK, 6, c, facing(LCorpBlocks.UNIT_NUMBER, NX).setValue(LCorpBlocks.Number.DIGIT, ONE_SIN_UNIT + 1));
        for (int z = c - 4; z <= c + 4; z++) set(UNIT_FRONT + 1, 0, z, hazard);
        // outside: the door, the window, the number, the work console
        BlockState door = LCorpBlocks.CONTAINMENT_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, PX).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        set(UNIT_FRONT, 1, c - 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(UNIT_FRONT, 2, c - 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        lever(UNIT_FRONT - 1, 2, c - 2, NX);
        fill(UNIT_FRONT, 2, c - 1, UNIT_FRONT, 4, c + 2, state(LCorpBlocks.OBSERVATION_WINDOW));
        set(UNIT_FRONT, 4, c + 4, facing(LCorpBlocks.UNIT_NUMBER, NX).setValue(LCorpBlocks.Number.DIGIT, ONE_SIN_UNIT + 1));
        set(UNIT_FRONT - 1, 1, c - 4, facing(LCorpBlocks.WORK_CONSOLE, NX));
        BlockPos console = world(UNIT_FRONT - 1, 1, c - 4);
        if (clip.isInside(console) && level.getBlockEntity(console) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be)
            be.setup("onesin", world(UNIT_FRONT + 1, 1, c - 4), world(UNIT_BACK - 1, h - 1, c + 4), world(UNIT_FRONT + 8, 1, c), world(24, 1, 21), tankGlass(),
                    world(1, 1, 0), world(UNIT_BACK, 1, DEPTH - 1));
    }

    /**
     * Unit 4 (Scorched Girl's), past unit 3: the corridor carried on south to it, then a bare, cold, scorched cell. A blackened
     * floor with ash drifted in it, soot climbing the walls in flame shapes round the back corner she hides in, a single
     * cold window high on the back wall, weak lamps; outside, the door, the observation window, the number 4, her console.
     */
    void scorchedWing() {
        BlockState wall = state(LCorpBlocks.WALL), floor = state(LCorpBlocks.FLOOR), ceil = state(LCorpBlocks.CEILING);
        BlockState cell = state(LCorpBlocks.CELL_WALL), cellFloor = state(LCorpBlocks.CELL_FLOOR), hazard = state(LCorpBlocks.HAZARD);
        BlockState air = Blocks.AIR.defaultBlockState();
        int c = SCORCHED_Z, h = 7;
        // the corridor on, through its old end wall
        room(HALL_W, 33, UNIT_FRONT, 43, HALL_H, wall, floor, ceil, 0.14f);
        fill(HALL_W + 1, 1, 33, UNIT_FRONT - 1, HALL_H - 1, 34, air);
        for (int z : new int[]{37, 41}) lamp(HALL_X, HALL_H, z);
        for (int z = 33; z <= 42; z++) set(HALL_W + 1, HALL_H - 1, z, pipe(PZ));
        cobwebs(HALL_W + 1, HALL_H - 2, 35, UNIT_FRONT - 1, HALL_H - 1, 42, 0.03f);
        // the cell
        fill(UNIT_FRONT + 1, 1, c - 4, UNIT_BACK - 1, h - 1, c + 4, air);
        room(UNIT_FRONT, c - 5, UNIT_BACK, c + 5, h, cell, cellFloor, cell, 0);
        // the floor: burnt black, ash drifted in, thickest round her corner (back, +z)
        int hx = UNIT_BACK - 2, hz = c + 3;
        for (int x = UNIT_FRONT + 1; x < UNIT_BACK; x++) for (int z = c - 4; z <= c + 4; z++) {
            float d = Mth.sqrt((x - hx) * (x - hx) + (z - hz) * (z - hz)), f = roll(x, 0, z, 21);
            set(x, 0, z, (f < 0.25f ? Blocks.COAL_BLOCK : f < 0.55f ? Blocks.BLACKSTONE : f < 0.8f ? Blocks.POLISHED_BLACKSTONE : Blocks.BLACK_CONCRETE).defaultBlockState());
            if (roll(x, 1, z, 22) < 0.4f - d * 0.04f) set(x, 1, z, (roll(x, 1, z, 23) < 0.8f ? Blocks.GRAY_CARPET : Blocks.LIGHT_GRAY_CARPET).defaultBlockState());
        }
        // soot: flame-shaped, climbing the walls round her corner, higher the closer
        for (int y = 1; y < h; y++) {
            for (int z = c - 4; z <= c + 4; z++) if (y <= 1 + (int) ((6 - Math.abs(z - hz)) * 0.9f + roll(UNIT_BACK, y, z, 24) * 2.2f))
                set(UNIT_BACK, y, z, (roll(UNIT_BACK, y, z, 25) < 0.6f ? Blocks.COAL_BLOCK : Blocks.BLACKSTONE).defaultBlockState());
            for (int x = UNIT_FRONT + 3; x < UNIT_BACK; x++) if (y <= 1 + (int) ((10 - (hx - x)) * 0.55f + roll(x, y, c + 5, 24) * 2.2f))
                set(x, y, c + 5, (roll(x, y, c + 5, 25) < 0.6f ? Blocks.COAL_BLOCK : Blocks.BLACKSTONE).defaultBlockState());
        }
        // the cold window: pale blue glass high on the back wall, cold light behind it
        for (int z = c - 2; z <= c - 1; z++) for (int y = 4; y <= 5; y++) {
            set(UNIT_BACK, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
            set(UNIT_BACK + 1, y, z, Blocks.SEA_LANTERN.defaultBlockState());
        }
        set(UNIT_BACK, 6, c - 3, facing(LCorpBlocks.UNIT_NUMBER, NX).setValue(LCorpBlocks.Number.DIGIT, 4));
        set(UNIT_FRONT + 6, h, c, state(LCorpBlocks.LAMP_BROKEN));
        set(UNIT_FRONT + 3, h, c - 2, state(LCorpBlocks.EMERGENCY_LAMP));
        for (int z = c - 4; z <= c + 4; z++) set(UNIT_FRONT + 1, 0, z, hazard);
        // outside: the door, the window, the number, her console
        BlockState door = LCorpBlocks.CONTAINMENT_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, PX).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        set(UNIT_FRONT, 1, c - 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(UNIT_FRONT, 2, c - 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        lever(UNIT_FRONT - 1, 2, c - 2, NX);
        fill(UNIT_FRONT, 2, c - 1, UNIT_FRONT, 4, c + 2, state(LCorpBlocks.OBSERVATION_WINDOW));
        set(UNIT_FRONT, 5, c + 4, facing(LCorpBlocks.UNIT_NUMBER, NX).setValue(LCorpBlocks.Number.DIGIT, 4));
        set(UNIT_FRONT - 1, 1, c - 4, facing(LCorpBlocks.WORK_CONSOLE, NX));
        BlockPos console = world(UNIT_FRONT - 1, 1, c - 4);
        if (clip.isInside(console) && level.getBlockEntity(console) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be)
            be.setup("scorched", world(UNIT_FRONT + 1, 1, c - 4), world(UNIT_BACK - 1, h - 1, c + 4), world(hx, 1, hz), world(24, 1, 21), tankGlass(),
                    world(1, 1, 0), world(UNIT_BACK, 1, DEPTH - 1));
    }

    /**
     * Old worlds: unit 4 and the corridor to it built past the old ruin's end (outside the box it was saved with), the first time
     * Der Freischütz's console runs with its chunks loaded. True once done, or if there's no ruin to build it in.
     */
    public static boolean retrofitScorched(net.minecraft.server.level.ServerLevel level, BlockPos console) {
        net.minecraft.world.level.levelgen.structure.StructureStart start = level.structureManager().getStructureWithPieceAt(console,
                h -> h.value() instanceof LCorpRuins);
        if (!start.isValid()) return true;
        for (StructurePiece p : start.getPieces()) {
            if (!(p instanceof LCorpRuinsPiece piece)) continue;
            BoundingBox area = BoundingBox.fromCorners(piece.world(35, 0, 32), piece.world(UNIT_BACK + 1, HALL_H, BOX_DEPTH - 1));
            for (int x : new int[]{area.minX(), area.maxX()}) for (int z : new int[]{area.minZ(), area.maxZ()})
                if (!level.isLoaded(new BlockPos(x, area.minY(), z))) return false;
            piece.level = level;
            BoundingBox b = piece.getBoundingBox();
            piece.clip = BoundingBox.fromCorners(new BlockPos(Math.min(b.minX(), area.minX()), Math.min(b.minY(), area.minY()), Math.min(b.minZ(), area.minZ())),
                    new BlockPos(Math.max(b.maxX(), area.maxX()), Math.max(b.maxY(), area.maxY()), Math.max(b.maxZ(), area.maxZ())));
            piece.scorchedWing();
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Built Scorched Girl's unit into the L Corp ruin at {}", piece.world(UNIT_FRONT + 6, 1, SCORCHED_Z));
            return true;
        }
        return true;
    }

    /**
     * Unit 5 (the Mountain of Smiling Bodies'), past unit 4: the corridor carried on south to a cell that is a pit, {@link #PIT}
     * deep. A small landing behind the door with a rail, a tall observation window beside it straight over the drop; below, a floor of old blood and
     * the bones of the ones it ate, the walls stained to the height it could reach, a lantern hung on a chain down the middle;
     * outside, the door, the window, the number 5, its console.
     */
    void mountainWing() {
        BlockState wall = state(LCorpBlocks.WALL), floor = state(LCorpBlocks.FLOOR), ceil = state(LCorpBlocks.CEILING);
        BlockState cell = state(LCorpBlocks.CELL_WALL), cellFloor = state(LCorpBlocks.CELL_FLOOR), hazard = state(LCorpBlocks.HAZARD);
        BlockState air = Blocks.AIR.defaultBlockState();
        int c = MOUNTAIN_Z, h = 8, x0 = UNIT_FRONT, x1 = MOUNTAIN_BACK, z0 = c - 7, z1 = c + 7, bottom = -PIT;
        // the corridor on, through unit 4's end wall
        room(HALL_W, 43, UNIT_FRONT, BOX_DEPTH - 1, HALL_H, wall, floor, ceil, 0.14f);
        fill(HALL_W + 1, 1, 43, UNIT_FRONT - 1, HALL_H - 1, 43, air);
        for (int z = 47; z < BOX_DEPTH - 1; z += 5) lamp(HALL_X, HALL_H, z);
        for (int z = 43; z < BOX_DEPTH - 1; z++) set(HALL_W + 1, HALL_H - 1, z, pipe(PZ));
        cobwebs(HALL_W + 1, HALL_H - 2, 44, UNIT_FRONT - 1, HALL_H - 1, BOX_DEPTH - 2, 0.03f);
        // the shell: walls from the pit's floor to the ceiling, the inside cleared
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = bottom - 1; y <= h; y++) {
            boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
            set(x, y, z, y == bottom - 1 || y == h ? cell : edge ? worn(cell, x, y, z, 0.1f) : air);
        }
        // the pit's floor: old blood, darkest where it lies (the middle), bones and skulls of the ones it ate
        int hx = (x0 + 1 + x1) / 2;
        for (int x = x0 + 1; x < x1; x++) for (int z = z0 + 1; z < z1; z++) {
            float d = Mth.sqrt((x - hx) * (x - hx) + (z - c) * (z - c)), f = roll(x, bottom, z, 31) + d * 0.09f;
            set(x, bottom, z, (f < 0.35f ? Blocks.NETHER_WART_BLOCK : f < 0.6f ? Blocks.RED_TERRACOTTA : f < 0.8f ? Blocks.BROWN_TERRACOTTA
                    : f < 0.95f ? Blocks.DEEPSLATE_TILES : LCorpBlocks.CELL_FLOOR.get()).defaultBlockState());
            float g = roll(x, bottom + 1, z, 32);
            if (d > 3.2f && g < 0.05f) set(x, bottom + 1, z, Blocks.BONE_BLOCK.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,
                    g < 0.025f ? Direction.Axis.X : Direction.Axis.Z));
            else if (d > 3.2f && g < 0.085f) set(x, bottom + 1, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION,
                    (int) (roll(x, 2, z, 33) * 16)));
            else if (d > 2.5f && g < 0.16f) set(x, bottom + 1, z, Blocks.RED_CARPET.defaultBlockState());
        }
        // the walls stained up to where it reaches, splashes thinning out higher up
        for (int y = bottom; y < 0; y++) {
            float reach = (y - bottom) / (float) PIT;
            for (int x = x0 + 1; x < x1; x++) for (int z : new int[]{z0, z1})
                if (roll(x, y, z, 34) < 0.55f - reach * 0.6f) set(x, y, z, (roll(x, y, z, 35) < 0.5f ? Blocks.RED_TERRACOTTA : Blocks.BROWN_TERRACOTTA).defaultBlockState());
            for (int z = z0 + 1; z < z1; z++)
                if (roll(x1, y, z, 34) < 0.55f - reach * 0.6f) set(x1, y, z, (roll(x1, y, z, 35) < 0.5f ? Blocks.RED_TERRACOTTA : Blocks.BROWN_TERRACOTTA).defaultBlockState());
        }
        // the landing behind the door (two by three, on a pillar), a hazard line and a rail round its edge; the rest is the drop,
        // so the window beside it looks straight down
        fill(x0 + 1, bottom, z0 + 1, x0 + 2, 0, c - 4, cell);
        fill(x0 + 1, 0, z0 + 1, x0 + 2, 0, c - 4, cellFloor);
        for (int z = z0 + 1; z <= c - 4; z++) {
            set(x0 + 2, 0, z, hazard);
            set(x0 + 2, 1, z, Blocks.IRON_BARS.defaultBlockState());
        }
        set(x0 + 1, 0, c - 4, hazard);
        set(x0 + 1, 1, c - 4, Blocks.IRON_BARS.defaultBlockState());
        // a lantern on a chain down the middle, lamps in the ceiling, the number on the back wall over the pit
        for (int y = 1; y < h; y++) set(hx, y, c, Blocks.CHAIN.defaultBlockState());
        set(hx, 0, c, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        for (int x : new int[]{x0 + 6, x1 - 3}) for (int z : new int[]{c - 4, c + 4}) set(x, h, z, state(roll(x, h, z, 36) < 0.7f ? LCorpBlocks.LAMP : LCorpBlocks.LAMP_BROKEN));
        set(x1, 3, c, facing(LCorpBlocks.UNIT_NUMBER, NX).setValue(LCorpBlocks.Number.DIGIT, 5));
        cobwebs(x0 + 1, h - 1, z0 + 1, x1 - 1, h - 1, z1 - 1, 0.06f);
        // outside: the door onto the ledge, the window over it, the number, its console
        BlockState door = LCorpBlocks.CONTAINMENT_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, PX).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        set(x0, 1, c - 5, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(x0, 2, c - 5, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        lever(x0 - 1, 2, c - 4, NX);
        fill(x0, 1, c - 2, x0, 4, c + 3, state(LCorpBlocks.OBSERVATION_WINDOW));
        set(x0, 4, c + 5, facing(LCorpBlocks.UNIT_NUMBER, NX).setValue(LCorpBlocks.Number.DIGIT, 5));
        set(x0 - 1, 1, c - 6, facing(LCorpBlocks.WORK_CONSOLE, NX));
        BlockPos console = world(x0 - 1, 1, c - 6);
        if (clip.isInside(console) && level.getBlockEntity(console) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be)
            be.setup("mountain", world(x0 + 1, bottom + 1, z0 + 1), world(x1 - 1, h - 1, z1 - 1), world(hx, bottom + 1, c), world(24, 1, 21), tankGlass(),
                    world(1, 1, 0), world(UNIT_BACK, 1, DEPTH - 1));
    }

    /**
     * Old worlds: unit 5 and the corridor to it built past the old ruin's end (and down, for the pit), the first time Der
     * Freischütz's console runs with its chunks loaded. True once done, or if there's no ruin to build it in.
     */
    public static boolean retrofitMountain(net.minecraft.server.level.ServerLevel level, BlockPos console) {
        net.minecraft.world.level.levelgen.structure.StructureStart start = level.structureManager().getStructureWithPieceAt(console,
                h -> h.value() instanceof LCorpRuins);
        if (!start.isValid()) return true;
        for (StructurePiece p : start.getPieces()) {
            if (!(p instanceof LCorpRuinsPiece piece)) continue;
            BoundingBox area = BoundingBox.fromCorners(piece.world(35, -PIT - 1, 43), piece.world(MOUNTAIN_BACK, HALL_H, BOX_DEPTH - 1));
            for (int x : new int[]{area.minX(), area.maxX()}) for (int z : new int[]{area.minZ(), area.maxZ()})
                if (!level.isLoaded(new BlockPos(x, area.minY(), z))) return false;
            piece.level = level;
            BoundingBox b = piece.getBoundingBox();
            piece.clip = BoundingBox.fromCorners(new BlockPos(Math.min(b.minX(), area.minX()), Math.min(b.minY(), area.minY()), Math.min(b.minZ(), area.minZ())),
                    new BlockPos(Math.max(b.maxX(), area.maxX()), Math.max(b.maxY(), area.maxY()), Math.max(b.maxZ(), area.maxZ())));
            piece.mountainWing();
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Built the Mountain of Smiling Bodies' unit into the L Corp ruin at {}", piece.world(UNIT_FRONT + 7, -PIT + 1, MOUNTAIN_Z));
            return true;
        }
        return true;
    }

    /** Old worlds: One Sin's chapel built over the broken unit 1, the first time Der Freischütz's console runs with it loaded. */
    public static boolean retrofitOneSin(net.minecraft.server.level.ServerLevel level, BlockPos console) {
        net.minecraft.world.level.levelgen.structure.StructureStart start = level.structureManager().getStructureWithPieceAt(console,
                h -> h.value() instanceof LCorpRuins);
        if (!start.isValid()) return true;
        int c = UNIT_Z[ONE_SIN_UNIT];
        for (StructurePiece p : start.getPieces()) {
            if (!(p instanceof LCorpRuinsPiece piece)) continue;
            BoundingBox area = BoundingBox.fromCorners(piece.world(UNIT_FRONT - 1, 0, c - 5), piece.world(UNIT_BACK, 7, c + 5));
            for (int x : new int[]{area.minX(), area.maxX()}) for (int z : new int[]{area.minZ(), area.maxZ()})
                if (!level.isLoaded(new BlockPos(x, area.minY(), z))) return false;
            piece.level = level;
            piece.clip = piece.getBoundingBox();
            piece.oneSinUnit(c);
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Built One Sin's chapel into the L Corp ruin at {}", piece.world(UNIT_FRONT + 8, 1, c));
            return true;
        }
        return true;
    }

    /**
     * Old worlds: a ruin generated before his unit gets it rebuilt (over the broken unit 3) the first time Der Freischütz's
     * console runs with its chunks loaded. True once done, or if there's no ruin to build it in.
     */
    public static boolean retrofitDreaming(net.minecraft.server.level.ServerLevel level, BlockPos console) {
        net.minecraft.world.level.levelgen.structure.StructureStart start = level.structureManager().getStructureWithPieceAt(console,
                h -> h.value() instanceof LCorpRuins);
        if (!start.isValid()) return true;
        int c = UNIT_Z[DREAMING_UNIT];
        for (StructurePiece p : start.getPieces()) {
            if (!(p instanceof LCorpRuinsPiece piece)) continue;
            BoundingBox area = BoundingBox.fromCorners(piece.world(UNIT_FRONT - 1, 0, c - 5), piece.world(UNIT_BACK, DREAM_H, c + 5));
            for (int x : new int[]{area.minX(), area.maxX()}) for (int z : new int[]{area.minZ(), area.maxZ()})
                if (!level.isLoaded(new BlockPos(x, area.minY(), z))) return false;
            piece.level = level;
            piece.clip = piece.getBoundingBox();
            piece.dreamingUnit(c);
            com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("Built The Dreaming Current's unit into the L Corp ruin at {}", piece.world(UNIT_FRONT + 6, 1, c));
            return true;
        }
        return true;
    }

    /**
     * The straight halls The Dreaming Current floods and charges down when he breaches (local x0, z0, x1, z1; three wide): the
     * corridor its whole clear length, and the main room across its south side and down its east side, clear of the pillars,
     * the desks and the tank.
     */
    static final int[][] DREAM_LANES = {{HALL_X, 8, HALL_X, 32}, {15, 25, 33, 25}, {32, 9, 32, 26}};

    /** The whole ruin's box (every wing, the pit, the rooms' full height, a little margin), from the consoles' two corners. */
    public static net.minecraft.world.phys.AABB wholeRuin(BlockPos ruinA, BlockPos ruinB) {
        int[] m = ruinTurn(ruinA, ruinB);
        if (m == null) return new net.minecraft.world.phys.AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(ruinA), net.minecraft.world.phys.Vec3.atLowerCornerOf(ruinB)).inflate(12, 10, 12);
        double x0 = Double.MAX_VALUE, z0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
        for (int lx : new int[]{0, WIDTH}) for (int lz : new int[]{0, BOX_DEPTH}) {
            double wx = ruinA.getX() + m[0] * (lx - 1) + m[1] * lz, wz = ruinA.getZ() + m[2] * (lx - 1) + m[3] * lz;
            x0 = Math.min(x0, wx);
            z0 = Math.min(z0, wz);
            x1 = Math.max(x1, wx);
            z1 = Math.max(z1, wz);
        }
        int floor = ruinA.getY() - 1;
        return new net.minecraft.world.phys.AABB(x0 - 2, floor - PIT - 2, z0 - 2, x1 + 3, floor + ROOMS_HEIGHT + 4, z1 + 3);
    }

    /**
     * How a ruin is turned (and mirrored), from the two corners its work consoles keep (local (1, 1, 0) and (UNIT_BACK, 1,
     * DEPTH - 1)): {m0, m1, m2, m3} with world x = ruinA.x + m0 * (lx - 1) + m1 * lz, world z = ruinA.z + m2 * (lx - 1) + m3 * lz.
     * Null without corners. Needs no structure record (a ruin put down with /place structure saves none).
     */
    public static int[] ruinTurn(BlockPos ruinA, BlockPos ruinB) {
        if (ruinA == null || ruinB == null) return null;
        int lx = UNIT_BACK - 1, lz = DEPTH - 1, wx = ruinB.getX() - ruinA.getX(), wz = ruinB.getZ() - ruinA.getZ();
        int[][] turns = {{1, 0, 0, 1}, {0, -1, 1, 0}, {-1, 0, 0, -1}, {0, 1, -1, 0}, {-1, 0, 0, 1}, {1, 0, 0, -1}, {0, 1, 1, 0}, {0, -1, -1, 0}};
        for (int[] t : turns) if (t[0] * lx + t[1] * lz == wx && t[2] * lx + t[3] * lz == wz) return t;
        return null;
    }

    /**
     * Those lanes in the world (floor level, each {start, end}), worked out from the two ruin corners the work consoles keep
     * (local (1, 1, 0) and (UNIT_BACK, 1, DEPTH - 1)): their offset says how the ruin is turned and mirrored. This needs no
     * structure record, so it works for a ruin put down with /place structure too (which saves none). Empty without corners.
     */
    public static java.util.List<net.minecraft.world.phys.Vec3[]> dreamingLanes(BlockPos ruinA, BlockPos ruinB) {
        java.util.List<net.minecraft.world.phys.Vec3[]> lanes = new java.util.ArrayList<>();
        int[] m = ruinTurn(ruinA, ruinB);
        if (m == null) return lanes;
        for (int[] l : DREAM_LANES) {
            net.minecraft.world.phys.Vec3[] lane = new net.minecraft.world.phys.Vec3[2];
            for (int e = 0; e < 2; e++) {
                int dx = l[e * 2] - 1, dz = l[e * 2 + 1];
                lane[e] = net.minecraft.world.phys.Vec3.atBottomCenterOf(new BlockPos(ruinA.getX() + m[0] * dx + m[1] * dz, ruinA.getY(), ruinA.getZ() + m[2] * dx + m[3] * dz));
            }
            lanes.add(lane);
        }
        return lanes;
    }

    /** A containment unit (mint panels, its number on the back wall, cyan cylinders, vents); only {@link #SEALED_UNIT} still holds. */
    void unit(int i, int c, BlockState cell, BlockState cellFloor, BlockState hazard) {
        if (i == DREAMING_UNIT) {
            dreamingUnit(c);
            return;
        }
        if (i == ONE_SIN_UNIT) {
            oneSinUnit(c);
            return;
        }
        boolean sealed = i == SEALED_UNIT;
        float wear = sealed ? 0 : 0.16f;
        room(UNIT_FRONT, c - 5, UNIT_BACK, c + 5, 7, cell, cellFloor, cell, wear);
        BlockState number = facing(LCorpBlocks.UNIT_NUMBER, NX).setValue(LCorpBlocks.Number.DIGIT, i + 1);
        // inside: the number over a hazard panel on the back wall, the cylinders, the vents, a screen on each side
        set(UNIT_BACK, 5, c, number);
        fill(UNIT_BACK, 1, c - 1, UNIT_BACK, 3, c + 1, hazard);
        for (int dz : new int[]{-3, 3}) {
            fill(UNIT_BACK - 1, 1, c + dz, UNIT_BACK - 1, 3, c + dz, state(LCorpBlocks.CYLINDER));
            set(UNIT_BACK - 1, 4, c + dz, Blocks.CUT_COPPER.defaultBlockState());
            fill(UNIT_BACK - 1, 5, c + dz, UNIT_BACK - 1, 6, c + dz, pipe(Direction.UP));
        }
        for (int x = UNIT_FRONT + 3; x <= UNIT_FRONT + 9; x += 2) {
            set(x, 5, c - 5, state(LCorpBlocks.VENT));
            set(x, 5, c + 5, state(LCorpBlocks.VENT));
        }
        set(UNIT_FRONT + 2, 3, c - 5, state(LCorpBlocks.MONITOR));
        set(UNIT_FRONT + 2, 3, c + 5, state(LCorpBlocks.MONITOR));
        for (int z = c - 4; z <= c + 4; z++) set(UNIT_BACK - 2, 0, z, hazard);
        // outside: the door, the observation window, the number above it, the work console beside the door
        set(UNIT_FRONT, 5, c, number.setValue(LCorpBlocks.Facing.FACING, NX));
        if (sealed) {
            // facing into the unit: shut, it sits flush with the corridor side of the wall
            BlockState door = LCorpBlocks.CONTAINMENT_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, PX).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
            set(UNIT_FRONT, 1, c - 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            set(UNIT_FRONT, 2, c - 3, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            lever(UNIT_FRONT - 1, 2, c - 2, NX);
            fill(UNIT_FRONT, 2, c - 1, UNIT_FRONT, 4, c + 1, state(LCorpBlocks.OBSERVATION_WINDOW));
            set(UNIT_FRONT - 1, 1, c - 4, facing(LCorpBlocks.WORK_CONSOLE, NX));
            // the console learns its unit, the tank and the terminal (in whichever chunk holds it)
            BlockPos console = world(UNIT_FRONT - 1, 1, c - 4);
            if (clip.isInside(console) && level.getBlockEntity(console) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be) {
                be.setup("freischutz", world(UNIT_FRONT + 1, 1, c - 4), world(UNIT_BACK - 1, 6, c + 4), world(UNIT_FRONT + 6, 1, c), world(24, 1, 21), tankGlass(),
                        world(1, 1, 0), world(UNIT_BACK, 1, DEPTH - 1));
            }
            set(UNIT_FRONT + 6, 7, c, state(LCorpBlocks.LAMP));
            return;
        }
        // broken open: the door gone, the window smashed, the console dead, the ceiling coming down
        fill(UNIT_FRONT, 1, c - 3, UNIT_FRONT, 2, c - 3, Blocks.AIR.defaultBlockState());
        for (int z = c - 1; z <= c + 1; z++) for (int y = 2; y <= 4; y++)
            set(UNIT_FRONT, y, z, roll(UNIT_FRONT, y, z, 11) < 0.7f ? Blocks.AIR.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState());
        set(UNIT_FRONT - 1, 1, c - 4, state(LCorpBlocks.WALL_CRACKED));
        lamp(UNIT_FRONT + 6, 7, c);
        collapse(UNIT_FRONT + 8 - i, c + (i == 0 ? 2 : -2), 3, 1, 7);
        cobwebs(UNIT_FRONT + 1, 3, c - 4, UNIT_FRONT + 11, 6, c + 4, 0.06f);
    }
}
