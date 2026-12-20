package com.slop.projectminecraft.ring;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A visitor's wing of the Corridor, built from code (positions relative to {@link Corridor#center}; the floor's top is y = FLOOR):
 * <ul>
 * <li>the white corridor (x -2..2, z 26..44): the way back at its south end, closed doors and paintings down both walls;</li>
 * <li>the gallery (x -15..15, z -14..24, twelve high): sculptures on plinths, the Students' canvases and paintings down the east
 * wall, the members' wall (the world's A-graded canvases) on the west, the atelier in the south-west corner;</li>
 * <li>Rufo's hall (x -10..10, z -36..-16): a dais at the north end, where she receives members.</li>
 * </ul>
 * The exhibits have a worth (see {@link #worth}); breaking them is vandalism.
 */
public final class CorridorBuild {
    private CorridorBuild() {}

    static final int FLOOR = Corridor.FLOOR;
    /** The wing's whole box, relative (for clearing and for telling which wing a block is in). */
    static final int X0 = -17, X1 = 17, Z0 = -38, Z1 = 46, Y1 = FLOOR + 15;
    /** The members' wall: 12 canvases, west wall of the gallery. */
    static final List<BlockPos> MEMBER_SLOTS = new ArrayList<>();

    static {
        for (int bay : new int[]{19, 13, 7}) for (int y : new int[]{FLOOR + 4, FLOOR + 2}) for (int dz : new int[]{1, 3})
            MEMBER_SLOTS.add(new BlockPos(-15, y, bay + dz));
    }

    static final BlockState AIR = Blocks.AIR.defaultBlockState(), WHITE = Blocks.WHITE_CONCRETE.defaultBlockState(),
            QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState(), BASE = Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
            PILLAR = Blocks.QUARTZ_PILLAR.defaultBlockState(), LAMP = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
            WARM = Blocks.OCHRE_FROGLIGHT.defaultBlockState(), CARPET = Blocks.RED_CARPET.defaultBlockState(),
            DIORITE = Blocks.POLISHED_DIORITE.defaultBlockState(), BLACK = Blocks.BLACK_CONCRETE.defaultBlockState(),
            GOLD = Blocks.GOLD_BLOCK.defaultBlockState(), COUNTER = Blocks.DARK_OAK_PLANKS.defaultBlockState(),
            COUNTER_TOP = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);

    /** What an exhibit is worth to the Ring (0: not an exhibit; the building itself is worth 1 a block but isn't counted toward the alarm). */
    static int worth(BlockState s, ServerLevel level, BlockPos pos) {
        Block b = s.getBlock();
        if (b == Ring.ART.get()) return 10;
        if (b == Ring.BONES.get() || b == Ring.HEADS.get()) return 8;
        if (b == Ring.PLINTH.get()) return 4;
        if (b == Ring.EASEL.get()) return 3;
        if (b == Ring.CANVAS.get()) return level.getBlockEntity(pos) instanceof CanvasBlockEntity be && be.data().signed ? 6 : 1;
        return 0;
    }

    static boolean building(BlockState s) {
        return !s.isAir() && s.getBlock() != Blocks.LIGHT;
    }

    // ------------------------------------------------------------------ building

    /** Builds (or rebuilds: everything in the box goes first) the wing; returns its exhibits' worth. */
    static int build(ServerLevel level, int slot) {
        BlockPos c = Corridor.center(slot);
        for (int cx = (c.getX() + X0) >> 4; cx <= (c.getX() + X1) >> 4; cx++)
            for (int cz = (c.getZ() + Z0) >> 4; cz <= (c.getZ() + Z1) >> 4; cz++) level.getChunk(cx, cz);
        B b = new B(level, c);
        b.fill(X0, FLOOR - 1, Z0, X1, Y1, Z1, AIR);
        corridor(b);
        gallery(b, slot);
        hall(b);
        // the ways through
        b.fill(-2, FLOOR + 1, 25, 2, FLOOR + 5, 25, AIR);
        b.fill(-3, FLOOR + 1, -15, 3, FLOOR + 7, -15, AIR);
        for (int z = -15; z <= 25; z++) for (int x = -1; x <= 1; x++) if (z <= -14 || z >= 24 || Math.abs(z - 4) > 2) b.set(x, FLOOR + 1, z, CARPET);
        lights(b);
        return b.worth;
    }

    /** The white corridor: carpet down the middle, lamps overhead, closed doors and paintings on the walls. */
    static void corridor(B b) {
        b.room(-2, 2, 26, 44, FLOOR, FLOOR + 6, QUARTZ, WHITE, WHITE);
        for (int z = 26; z <= 44; z++) for (int x = -1; x <= 1; x++) b.set(x, FLOOR + 1, z, CARPET);
        for (int z = 28; z <= 42; z += 4) b.set(0, FLOOR + 6, z, LAMP);
        for (int z = 26; z <= 44; z++) {
            b.set(-3, FLOOR + 1, z, BASE);
            b.set(3, FLOOR + 1, z, BASE);
        }
        for (int z : new int[]{31, 37}) {
            b.art(-2, FLOOR + 3, z, Direction.EAST);
            b.art(2, FLOOR + 3, z, Direction.WEST);
        }
    }

    /** The gallery: pillars, plinths and sculptures, the Students' canvases (east), the members' wall (west), the atelier. */
    static void gallery(B b, int slot) {
        b.room(-15, 15, -14, 24, FLOOR, FLOOR + 12, QUARTZ, WHITE, WHITE);
        for (int x = -15; x <= 15; x++) for (int z = -14; z <= 24; z++) if (Math.floorMod(x, 6) == 0 || Math.floorMod(z - 4, 6) == 0) b.set(x, FLOOR, z, DIORITE);
        for (int z = -14; z <= 24; z++) {
            b.set(-16, FLOOR + 1, z, BASE);
            b.set(16, FLOOR + 1, z, BASE);
        }
        for (int x = -15; x <= 15; x++) {
            b.set(x, FLOOR + 1, -15, BASE);
            b.set(x, FLOOR + 1, 25, BASE);
        }
        // pillars standing out of the long walls, a bay of wall between each pair
        for (int z = -12; z <= 24; z += 6) for (int y = FLOOR + 1; y < FLOOR + 12; y++) {
            b.set(-15, y, z, PILLAR);
            b.set(15, y, z, PILLAR);
        }
        for (int x : new int[]{-9, -3, 3, 9}) for (int z = -12; z <= 22; z += 4) b.set(x, FLOOR + 12, z, LAMP);
        // plinths down both sides, a sculpture on each
        int i = 0;
        for (int z : new int[]{20, 13, 6, -1, -8}) for (int x : new int[]{-7, 7}) {
            b.block(x, FLOOR + 1, z, Ring.PLINTH.get().defaultBlockState(), Direction.SOUTH);
            b.block(x, FLOOR + 2, z, ((i++ & 1) == 0 ? Ring.BONES : Ring.HEADS).get().defaultBlockState(), x < 0 ? Direction.EAST : Direction.WEST);
        }
        // the centrepiece: a totem of heads and bones on a black base
        b.fill(-1, FLOOR + 1, 3, 1, FLOOR + 1, 5, BASE);
        b.block(0, FLOOR + 2, 4, Ring.HEADS.get().defaultBlockState(), Direction.SOUTH);
        b.block(0, FLOOR + 3, 4, Ring.BONES.get().defaultBlockState(), Direction.SOUTH);
        b.block(0, FLOOR + 4, 4, Ring.HEADS.get().defaultBlockState(), Direction.NORTH);
        // the east wall: the Students' canvases at eye height, a painting above each bay
        RandomSource r = RandomSource.create(slot * 7919L + 17);
        for (int bay = -11; bay <= 19; bay += 6) {
            for (int dz : new int[]{1, 3}) b.canvas(15, FLOOR + 2, bay + dz, Direction.WEST, Fauvism.piece(r));
            b.art(15, FLOOR + 5, bay + 1, Direction.WEST);
        }
        // the members' wall: black, edged in gold
        for (int bay : new int[]{19, 13, 7}) {
            for (int z = bay; z <= bay + 4; z++) {
                for (int y = FLOOR + 2; y <= FLOOR + 5; y++) b.set(-16, y, z, BLACK);
                b.set(-16, FLOOR + 6, z, GOLD);
            }
        }
        // the west wall's other bays: a painting above the easels, the atelier at the end
        b.art(-15, FLOOR + 5, 1, Direction.EAST);
        b.art(-15, FLOOR + 5, -5, Direction.EAST);
        b.block(-13, FLOOR + 1, -4, Ring.EASEL.get().defaultBlockState(), Direction.EAST);
        b.block(-13, FLOOR + 1, -2, Ring.EASEL.get().defaultBlockState(), Direction.EAST);
        b.canvasData(-13, FLOOR + 1, -4, Fauvism.sketch(r));
        b.canvasData(-13, FLOOR + 1, -2, Fauvism.sketch(r));
        for (int z = -11; z <= -7; z++) {
            b.set(-12, FLOOR + 1, z, COUNTER);
            b.set(-12, FLOOR + 2, z, COUNTER_TOP);
        }
        for (int x = -14; x <= -13; x++) {
            b.set(x, FLOOR + 1, -7, COUNTER);
            b.set(x, FLOOR + 2, -7, COUNTER_TOP);
        }
        for (int z : new int[]{-10, -8}) b.canvas(-15, FLOOR + 3, z, Direction.EAST, null);
    }

    /** Rufo's hall: black floor, a carpet up to her dais, the great paintings behind it. */
    static void hall(B b) {
        b.room(-10, 10, -36, -16, FLOOR, FLOOR + 14, BASE, WHITE, WHITE);
        for (int z = -36; z <= -16; z++) {
            b.set(-11, FLOOR + 1, z, BASE);
            b.set(11, FLOOR + 1, z, BASE);
        }
        for (int z = -34; z <= -18; z += 4) for (int y = FLOOR + 1; y < FLOOR + 14; y++) {
            b.set(-10, y, z, PILLAR);
            b.set(10, y, z, PILLAR);
        }
        for (int x : new int[]{-5, 0, 5}) for (int z = -34; z <= -18; z += 4) b.set(x, FLOOR + 14, z, WARM);
        // the dais
        b.fill(-5, FLOOR + 1, -36, 5, FLOOR + 1, -32, QUARTZ);
        for (int x = -5; x <= 5; x++) b.set(x, FLOOR + 1, -31, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
        for (int z = -30; z <= -16; z++) for (int x = -1; x <= 1; x++) b.set(x, FLOOR + 1, z, CARPET);
        for (int x : new int[]{-4, -1, 2}) for (int y : new int[]{FLOOR + 4, FLOOR + 7}) b.art(x, y, -36, Direction.SOUTH);
        for (int x : new int[]{-8, 8}) {
            b.block(x, FLOOR + 1, -33, Ring.PLINTH.get().defaultBlockState(), Direction.SOUTH);
            b.block(x, FLOOR + 2, -33, Ring.BONES.get().defaultBlockState(), Direction.SOUTH);
        }
    }

    /** Hidden light over every room (only into air). */
    static void lights(B b) {
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
        for (int z = 27; z <= 43; z += 5) b.setAir(0, FLOOR + 4, z, light);
        for (int x = -12; x <= 12; x += 6) for (int z = -12; z <= 22; z += 6) b.setAir(x, FLOOR + 7, z, light);
        for (int x = -6; x <= 6; x += 6) for (int z = -34; z <= -18; z += 5) b.setAir(x, FLOOR + 7, z, light);
    }

    // ------------------------------------------------------------------ the entities

    /** The way back, the closed doors down the corridor, the atelier Student and (unless she's gone) Rufo on her dais. */
    static void people(ServerLevel level, int slot, int gen, boolean rufo) {
        BlockPos c = Corridor.center(slot);
        door(level, c, slot, gen, 0.5, 44.6, Direction.NORTH, CorridorDoor.EXIT);
        for (double z : new double[]{28.5, 34.5, 40.5}) {
            door(level, c, slot, gen, -1.6, z, Direction.EAST, CorridorDoor.DECOR);
            door(level, c, slot, gen, 2.6, z, Direction.WEST, CorridorDoor.DECOR);
        }
        FauvistStudent a = Ring.STUDENT.get().create(level);
        if (a != null) {
            a.moveTo(c.getX() - 13.5, FLOOR + 1, c.getZ() - 8.5, Direction.EAST.toYRot(), 0);
            a.finalizeSpawn(level, level.getCurrentDifficultyAt(a.blockPosition()), MobSpawnType.EVENT, null);
            a.atelier(slot, gen);
            level.addFreshEntity(a);
        }
        if (rufo) {
            Rufo r = Ring.RUFO.get().create(level);
            if (r != null) {
                Vec3 at = Corridor.dais(slot);
                r.moveTo(at.x, at.y, at.z, Direction.SOUTH.toYRot(), 0);
                r.hall(slot, gen);
                level.addFreshEntity(r);
            }
        }
    }

    static void door(ServerLevel level, BlockPos c, int slot, int gen, double x, double z, Direction facing, int kind) {
        CorridorDoor d = Ring.CORRIDOR_DOOR.get().create(level);
        if (d == null) return;
        d.moveTo(c.getX() + x, FLOOR + 1, c.getZ() + z, facing.toYRot(), 0);
        d.kind = kind;
        d.wing = slot;
        d.gen = gen;
        d.setOpen(kind == CorridorDoor.EXIT);
        level.addFreshEntity(d);
    }

    /** The members' wall: the player's own A-graded canvases first (newest first), then everyone else's. */
    static void members(ServerLevel level, int slot, java.util.UUID viewer) {
        BlockPos c = Corridor.center(slot);
        List<CanvasData> shown = Corridor.Members.get(level.getServer()).wall(viewer, MEMBER_SLOTS.size());
        for (int i = 0; i < MEMBER_SLOTS.size(); i++) {
            BlockPos m = MEMBER_SLOTS.get(i), at = new BlockPos(c.getX() + m.getX(), m.getY(), c.getZ() + m.getZ());
            if (i >= shown.size()) {
                level.setBlock(at, AIR, 2);
                continue;
            }
            level.setBlock(at, Ring.CANVAS.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST), 2);
            if (level.getBlockEntity(at) instanceof CanvasBlockEntity be) be.setData(shown.get(i).copy());
        }
    }

    /** Which wing a world position is in (-1: none). */
    public static int wingOf(BlockPos pos) {
        int slot = Math.floorDiv(pos.getX() + Corridor.SPACING / 2, Corridor.SPACING);
        BlockPos c = Corridor.center(slot);
        int dx = pos.getX() - c.getX(), dz = pos.getZ() - c.getZ();
        return slot >= 1 && dx >= X0 && dx <= X1 && dz >= Z0 && dz <= Z1 && pos.getY() >= FLOOR - 1 && pos.getY() <= Y1 ? slot : -1;
    }

    static AABB box(int slot) {
        BlockPos c = Corridor.center(slot);
        return new AABB(c.getX() + X0, FLOOR - 1, c.getZ() + Z0, c.getX() + X1 + 1, Y1 + 1, c.getZ() + Z1 + 1);
    }

    /** Places blocks relative to a wing's centre and adds up the exhibits' worth. */
    static final class B {
        final ServerLevel level;
        final BlockPos c;
        int worth;

        B(ServerLevel level, BlockPos c) {
            this.level = level;
            this.c = c;
        }

        BlockPos at(int x, int y, int z) {
            return new BlockPos(c.getX() + x, y, c.getZ() + z);
        }

        void set(int x, int y, int z, BlockState s) {
            level.setBlock(at(x, y, z), s, 2);
        }

        void setAir(int x, int y, int z, BlockState s) {
            if (level.getBlockState(at(x, y, z)).isAir()) set(x, y, z, s);
        }

        void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
            for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, s);
        }

        /** A room: floor at y0, ceiling at y1, walls round the interior x0..x1, z0..z1. */
        void room(int x0, int x1, int z0, int z1, int y0, int y1, BlockState floor, BlockState wall, BlockState ceil) {
            fill(x0 - 1, y0, z0 - 1, x1 + 1, y0, z1 + 1, floor);
            fill(x0 - 1, y1, z0 - 1, x1 + 1, y1, z1 + 1, ceil);
            fill(x0 - 1, y0 + 1, z0 - 1, x0 - 1, y1 - 1, z1 + 1, wall);
            fill(x1 + 1, y0 + 1, z0 - 1, x1 + 1, y1 - 1, z1 + 1, wall);
            fill(x0, y0 + 1, z0 - 1, x1, y1 - 1, z0 - 1, wall);
            fill(x0, y0 + 1, z1 + 1, x1, y1 - 1, z1 + 1, wall);
        }

        void block(int x, int y, int z, BlockState s, Direction facing) {
            if (s.hasProperty(HorizontalDirectionalBlock.FACING)) s = s.setValue(HorizontalDirectionalBlock.FACING, facing);
            set(x, y, z, s);
            worth += worth(s, level, at(x, y, z));
        }

        /** One of the museum's paintings (it hangs 2 x 2, up and along from here). */
        void art(int x, int y, int z, Direction facing) {
            block(x, y, z, Ring.ART.get().defaultBlockState().setValue(Ring.Art.ART, Math.floorMod(x * 31 + y * 7 + z * 13, 4)), facing);
        }

        /** A canvas hung on a wall (null data: blank). */
        void canvas(int x, int y, int z, Direction facing, CanvasData d) {
            set(x, y, z, Ring.CANVAS.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));
            canvasData(x, y, z, d);
        }

        void canvasData(int x, int y, int z, CanvasData d) {
            if (d != null && level.getBlockEntity(at(x, y, z)) instanceof CanvasBlockEntity be) be.setData(d);
            worth += worth(level.getBlockState(at(x, y, z)), level, at(x, y, z));
        }
    }
}
