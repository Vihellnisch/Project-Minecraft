package com.slop.projectminecraft.index;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The loom vault, built from code (positions from {@link Loom#center}; the floor's top is y = FLOOR): one long hall of dark stone, x
 * -26..26, z -34..30, twenty-six high. At its north end the loom stands on a round dais, with room about it for its fifty-seven wheels;
 * down both long walls run the numbered pipes; the south end is where the staircase comes in. Between, a floor with a gold ring let into
 * it, wide enough to be hunted on. The wheels, threads, pendulum and numbers are {@link LoomWorks}' (client/index/LoomRenderer).
 */
public final class LoomBuild {
    private LoomBuild() {}

    static final int FLOOR = Loom.FLOOR, X = 26, Z0 = -34, Z1 = 30, TOP = FLOOR + 26;
    /** The loom's middle, and the middle of the open floor. */
    public static final int LOOM_Z = -22, FIELD_Z = 9;
    /** Where the pipes stand: every so many blocks of each long wall. */
    public static final int PIPES = 9, PIPE_STEP = 7, PIPE_Z = -28;

    static final BlockState AIR = Blocks.AIR.defaultBlockState(), WALL = Blocks.POLISHED_DEEPSLATE.defaultBlockState(), TILE = Blocks.DEEPSLATE_TILES.defaultBlockState(),
            BRICK = Blocks.DEEPSLATE_BRICKS.defaultBlockState(), DARK = Blocks.DARK_PRISMARINE.defaultBlockState(), BLACK = Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
            BLACK_BRICK = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), GOLD = Blocks.GOLD_BLOCK.defaultBlockState(), GILDED = Blocks.GILDED_BLACKSTONE.defaultBlockState(),
            GLOW = Blocks.OCHRE_FROGLIGHT.defaultBlockState(), STONE = Blocks.BLACKSTONE.defaultBlockState(),
            BEAM = Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState(), VOID = Blocks.BLACK_CONCRETE.defaultBlockState();

    public static AABB box(int slot) {
        BlockPos c = Loom.center(slot);
        return new AABB(c.getX() - X - 3, FLOOR - 4, c.getZ() + Z0 - 3, c.getX() + X + 4, TOP + 3, c.getZ() + Z1 + 12);
    }

    /** A number that's always the same for a place. */
    private static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return (h ^ h >>> 16) & 0xFFFF;
    }

    static void build(ServerLevel level, int slot) {
        BlockPos c = Loom.center(slot);
        for (int cx = c.getX() - X - 3 >> 4; cx <= c.getX() + X + 3 >> 4; cx++) for (int cz = c.getZ() + Z0 - 3 >> 4; cz <= c.getZ() + Z1 + 12 >> 4; cz++) level.getChunk(cx, cz);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -X - 2; x <= X + 2; x++) for (int z = Z0 - 2; z <= Z1 + 2; z++) for (int y = FLOOR - 1; y <= TOP + 1; y++) {
            BlockState s = at(x, y, z);
            m.set(c.getX() + x, y, c.getZ() + z);
            if (level.getBlockState(m) != s) level.setBlock(m, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        // the way out: up steps at the south end, into the dark
        for (int i = 0; i < 9; i++) for (int x = -3; x <= 3; x++) for (int y = FLOOR; y <= FLOOR + 15; y++) {
            int z = Z1 + 1 + i, top = FLOOR + 1 + i;
            BlockState s = Math.abs(x) == 3 || y > top + 4 || i == 8 ? i == 8 && y > FLOOR + 6 ? VOID : BRICK
                    : y == top ? Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH) : y < top ? TILE : AIR;
            if (Math.abs(x) == 3 && y == top + 2 && i % 3 == 1) s = GLOW;
            m.set(c.getX() + x, y, c.getZ() + z);
            level.setBlock(m, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private static BlockState at(int x, int y, int z) {
        int ax = Math.abs(x), h = hash(x, y, z);
        double r = Math.hypot(x, z - LOOM_Z), f = Math.hypot(x, z - FIELD_Z);
        if (y < FLOOR) return VOID;
        if (y == FLOOR) {
            if (r < 12.4) return r < 2.6 ? GLOW : r > 11.5 ? GOLD : h % 5 == 0 ? GILDED : BLACK_BRICK;
            if (Math.abs(f - 17) < 0.55) return GOLD;
            if (Math.abs(f - 5) < 0.5) return BLACK_BRICK;
            if (ax <= 1 && f > 17 && z < FIELD_Z) return BLACK_BRICK;
            return f < 17 ? h % 11 == 0 ? STONE : BLACK : h % 6 == 0 ? STONE : BLACK_BRICK;
        }
        boolean wall = ax > X || z < Z0 || z > Z1;
        if (y > TOP) return VOID;
        if (wall) {
            if (ax > X + 1 || z < Z0 - 1 || z > Z1 + 1) return VOID;
            // old green stone, a dark course every five
            return y % 5 == 0 ? BLACK_BRICK : h % 7 == 0 ? BLACK : h % 5 == 0 ? STONE : DARK;
        }
        // the pipes: two thick, floor to roof, banded
        if (ax >= X - 1) for (int i = 0; i < PIPES; i++) {
            int pz = PIPE_Z + i * PIPE_STEP;
            if (z == pz || z == pz + 1) return y % 8 == 2 || y % 8 == 0 ? BLACK_BRICK : GOLD;
        }
        // the loom's dais, its two posts and its beam
        if (y == FLOOR + 1 && r < 4.3) return r < 2.2 ? GLOW : r > 3.4 ? BLACK_BRICK : GILDED;
        if (z == LOOM_Z && ax == 7 && y <= FLOOR + 17) return y == FLOOR + 1 || y == FLOOR + 17 ? GOLD : BEAM.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        if (z == LOOM_Z && ax < 7 && y == FLOOR + 17) return BEAM.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        // ribs across the roof
        if (y >= TOP - 1 && (Math.floorMod(z, 9) == 0 || y == TOP && ax % 13 == 0)) return BLACK_BRICK;
        // light enough to see by: warm at the loom's end, next to none along the walls
        if (y == FLOOR + 5 && x % 6 == 0 && Math.floorMod(z, 6) == 0) return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, r < 14 ? 13 : f < 17 ? 11 : 8);
        return AIR;
    }
}
