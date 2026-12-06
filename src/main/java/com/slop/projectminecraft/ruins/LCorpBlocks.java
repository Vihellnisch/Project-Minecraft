package com.slop.projectminecraft.ruins;

import com.mojang.serialization.MapCodec;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The L Corp ruins' blocks. The facility pieces (walls, floors, lamps...) break like stone; the parts the abnormality
 * work runs on (the containment door, the observation window, the work console, the Enkephalin tank and the
 * Extraction terminal) can't be broken.
 */
public final class LCorpBlocks {
    private LCorpBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ProjectMinecraft.MODID);
    /** Every block with an item, in creative-tab order. */
    public static final List<DeferredBlock<? extends Block>> ALL = new ArrayList<>();

    static BlockBehaviour.Properties metal(MapColor c) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(3.0f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    static BlockBehaviour.Properties sealed(MapColor c) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.METAL).isValidSpawn((s, l, p, t) -> false);
    }

    // ------------------------------------------------------------------ the facility (Control Team: beige, copper, green glass)
    public static final DeferredBlock<Block> WALL = cube("lc_wall", metal(MapColor.SAND));
    public static final DeferredBlock<Block> WALL_CRACKED = cube("lc_wall_cracked", metal(MapColor.SAND));
    public static final DeferredBlock<Block> WALL_TRIM = cube("lc_wall_trim", metal(MapColor.COLOR_BROWN));
    public static final DeferredBlock<Block> CEILING = cube("lc_ceiling", metal(MapColor.COLOR_GRAY));
    public static final DeferredBlock<Block> FLOOR = cube("lc_floor", metal(MapColor.COLOR_GRAY));
    public static final DeferredBlock<Block> HAZARD = cube("lc_hazard", metal(MapColor.COLOR_ORANGE));
    public static final DeferredBlock<Block> MONITOR = cube("lc_monitor", metal(MapColor.COLOR_LIGHT_GREEN).lightLevel(s -> 6).sound(SoundType.GLASS));
    public static final DeferredBlock<Block> LAMP = cube("lc_lamp", metal(MapColor.SAND).lightLevel(s -> 15).sound(SoundType.GLASS));
    public static final DeferredBlock<Block> LAMP_BROKEN = cube("lc_lamp_broken", metal(MapColor.COLOR_GRAY).sound(SoundType.GLASS));
    /** A lamp gone blue in a suppression (no item: the fight puts them in and takes them out again). */
    public static final DeferredBlock<BlueLamp> LAMP_BLUE = BLOCKS.register("lc_lamp_blue",
            () -> new BlueLamp(metal(MapColor.COLOR_BLUE).lightLevel(s -> s.getValue(BlueLamp.EMERGENCY) ? 7 : 12).sound(SoundType.GLASS)));
    public static final DeferredBlock<Block> EMERGENCY_LAMP = cube("lc_emergency_lamp", metal(MapColor.COLOR_RED).lightLevel(s -> 8).sound(SoundType.GLASS));
    // ------------------------------------------------------------------ the containment units (mint panels)
    public static final DeferredBlock<Block> CELL_WALL = cube("lc_cell_wall", metal(MapColor.COLOR_LIGHT_GREEN));
    public static final DeferredBlock<Block> CELL_WALL_CRACKED = cube("lc_cell_wall_cracked", metal(MapColor.COLOR_LIGHT_GREEN));
    public static final DeferredBlock<Block> CELL_FLOOR = cube("lc_cell_floor", metal(MapColor.COLOR_LIGHT_GREEN));
    public static final DeferredBlock<Block> VENT = cube("lc_vent", metal(MapColor.COLOR_LIGHT_GREEN));
    public static final DeferredBlock<Block> CYLINDER = reg("lc_cylinder", p -> new TransparentBlock(p),
            metal(MapColor.COLOR_CYAN).noOcclusion().lightLevel(s -> 4).sound(SoundType.GLASS));
    public static final DeferredBlock<Facing> UNIT_NUMBER = reg("lc_unit_number", Number::new, metal(MapColor.COLOR_LIGHT_GREEN));
    public static final DeferredBlock<Facing> POSTER = reg("lc_sephirot_poster", Poster::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.8f).sound(SoundType.WOOL));
    // ------------------------------------------------------------------ the work (sealed)
    public static final DeferredBlock<DoorBlock> CONTAINMENT_DOOR = BLOCKS.register("containment_door",
            () -> new DoorBlock(BlockSetType.IRON, sealed(MapColor.COLOR_BROWN).noOcclusion()));
    public static final DeferredBlock<Block> OBSERVATION_WINDOW = reg("observation_window", p -> new TransparentBlock(p),
            sealed(MapColor.NONE).noOcclusion().sound(SoundType.GLASS));
    public static final DeferredBlock<WorkConsole> WORK_CONSOLE = reg("work_console", WorkConsole::new, sealed(MapColor.COLOR_GRAY).lightLevel(s -> 5));
    public static final DeferredBlock<Terminal> EXTRACTION_TERMINAL = reg("extraction_terminal", Terminal::new, sealed(MapColor.SAND).lightLevel(s -> 7));
    public static final DeferredBlock<Block> TANK_BASE = cube("enkephalin_tank_base", sealed(MapColor.COLOR_GRAY));
    public static final DeferredBlock<Block> TANK_CAP = cube("enkephalin_tank_cap", sealed(MapColor.COLOR_GRAY));
    public static final DeferredBlock<TankGlass> TANK_GLASS = reg("enkephalin_tank_glass", TankGlass::new,
            sealed(MapColor.COLOR_CYAN).noOcclusion().sound(SoundType.GLASS).lightLevel(s -> s.getValue(TankGlass.FILL) * 3));

    // ------------------------------------------------------------------ the records room's desk: the facility PC and the Enkephalin tap (they break and drop)
    public static final DeferredBlock<FacilityBlocks.Pc> FACILITY_PC = reg("facility_pc", FacilityBlocks.Pc::new,
            metal(MapColor.SAND).noOcclusion().lightLevel(s -> 7));
    public static final DeferredBlock<FacilityBlocks.Tap> ENKEPHALIN_TAP = reg("enkephalin_tap", FacilityBlocks.Tap::new,
            metal(MapColor.COLOR_GRAY).noOcclusion().lightLevel(s -> 4));

    // ------------------------------------------------------------------ the Extraction Department: the machine (drawn by its renderer, no item) and its sign
    public static final DeferredBlock<com.slop.projectminecraft.abno.Extractor.Core> EXTRACTOR = BLOCKS.register("extractor",
            () -> new com.slop.projectminecraft.abno.Extractor.Core(sealed(MapColor.SAND).noOcclusion().lightLevel(s -> 6)));
    public static final DeferredBlock<com.slop.projectminecraft.abno.Extractor.Part> EXTRACTOR_PART = BLOCKS.register("extractor_part",
            () -> new com.slop.projectminecraft.abno.Extractor.Part(sealed(MapColor.SAND).noOcclusion()));
    public static final DeferredBlock<Facing> EXTRACTION_SIGN = reg("lc_extraction_sign", Sign::new, metal(MapColor.SAND).lightLevel(s -> 10).sound(SoundType.GLASS));

    // ------------------------------------------------------------------ the abnormalities' eggs: the one in the cell (sealed) and the display one
    public static final DeferredBlock<Egg> FREISCHUTZ_EGG = reg("freischutz_egg", Egg::new, sealed(MapColor.COLOR_BLUE).noOcclusion().lightLevel(s -> 6));
    public static final DeferredBlock<Egg> FREISCHUTZ_EGG_DISPLAY = reg("freischutz_egg_display", Egg::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1.5f, 6.0f).noOcclusion().lightLevel(s -> 6).sound(SoundType.AMETHYST));

    static {
        // the door carries its own item (it's two blocks tall)
        ModItems.ITEMS.register("containment_door", () -> new DoubleHighBlockItem(CONTAINMENT_DOOR.get(), new Item.Properties()));
    }

    private static DeferredBlock<Block> cube(String id, BlockBehaviour.Properties p) {
        return reg(id, Block::new, p);
    }

    private static <B extends Block> DeferredBlock<B> reg(String id, Function<BlockBehaviour.Properties, B> make, BlockBehaviour.Properties p) {
        DeferredBlock<B> b = BLOCKS.register(id, () -> make.apply(p));
        ModItems.ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties()));
        ALL.add(b);
        return b;
    }

    /** A blue lamp remembers whether it was an emergency lamp, to go back to it. */
    public static class BlueLamp extends Block {
        public static final BooleanProperty EMERGENCY = BooleanProperty.create("emergency");

        public BlueLamp(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(EMERGENCY, false));
        }

        @Override
        protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> b) {
            b.add(EMERGENCY);
        }
    }

    /** An abnormality's egg: a sealed shell, smaller than a block. */
    public static class Egg extends Facing implements net.minecraft.world.level.block.EntityBlock {
        public static final MapCodec<Facing> CODEC = simpleCodec(Egg::new);
        static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

        public Egg(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new com.slop.projectminecraft.abno.EggBlockEntity(pos, s);
        }

        /** Drawn by its renderer only (FreischutzEggRenderer). */
        @Override
        protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState s) {
            return net.minecraft.world.level.block.RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s, net.minecraft.world.level.BlockGetter l, BlockPos pos,
                net.minecraft.world.phys.shapes.CollisionContext ctx) {
            return SHAPE;
        }

        static final net.minecraft.core.particles.DustParticleOptions FOG =
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.06f, 0.06f, 0.09f), 1.4f);
        static final net.minecraft.core.particles.DustParticleOptions GLINT =
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.45f, 0.75f, 1.0f), 0.6f);

        /** Dark fog seeps off it; now and then the gem glints. */
        @Override
        public void animateTick(BlockState s, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.util.RandomSource r) {
            for (int i = 0; i < 2; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = 0.3 + r.nextDouble() * 0.25;
                level.addParticle(FOG, pos.getX() + 0.5 + Math.cos(a) * d, pos.getY() + 0.2 + r.nextDouble() * 0.9, pos.getZ() + 0.5 + Math.sin(a) * d, 0, 0.02, 0);
            }
            if (r.nextInt(4) == 0) level.addParticle(GLINT, pos.getX() + 0.5 + (r.nextDouble() - 0.5) * 0.3, pos.getY() + 0.48 + (r.nextDouble() - 0.5) * 0.3,
                    pos.getZ() + 0.5 + (r.nextDouble() - 0.5) * 0.3, 0, 0.01, 0);
        }
    }

    /** A block that faces the one who placed it (its front texture toward them). */
    public static class Facing extends HorizontalDirectionalBlock {
        public static final MapCodec<Facing> CODEC = simpleCodec(Facing::new);

        public Facing(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }
    }

    /** A painted unit number, one digit per block. */
    public static class Number extends Facing {
        public static final IntegerProperty DIGIT = IntegerProperty.create("digit", 0, 9);

        public Number(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(DIGIT, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING, DIGIT);
        }
    }

    /** The Sephirot tree poster, two wide and three tall: part = row * 2 + column, from the top left. */
    public static class Poster extends Facing {
        public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);

        public Poster(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(PART, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING, PART);
        }
    }

    /** The lit EXTRACTION sign over the department's door, three wide: part = column, from the left. */
    public static class Sign extends Facing {
        public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2);

        public Sign(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(PART, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING, PART);
        }
    }

    /**
     * The Enkephalin tank's glass, showing how full it is (0 empty, 4 full). Panes side by side join up: the brass posts
     * only stand on the tank's outer corners (where neither neighbour on that corner is tank glass), so a 3x3 block of
     * these reads as one glass tank.
     */
    /** The work console: it holds a {@link com.slop.projectminecraft.abno.WorkConsoleBlockEntity} that runs its unit. */
    public static class WorkConsole extends Facing implements net.minecraft.world.level.block.EntityBlock {
        public static final MapCodec<Facing> CODEC = simpleCodec(WorkConsole::new);

        public WorkConsole(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new com.slop.projectminecraft.abno.WorkConsoleBlockEntity(pos, s);
        }

        /** Opens its screen. */
        @Override
        protected net.minecraft.world.InteractionResult useWithoutItem(BlockState s, net.minecraft.world.level.Level level, BlockPos pos,
                net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
            if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp
                    && level.getBlockEntity(pos) instanceof com.slop.projectminecraft.abno.WorkConsoleBlockEntity be) be.sendState(sp, true);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
                net.minecraft.world.level.Level level, BlockState s, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
            if (level.isClientSide || type != com.slop.projectminecraft.abno.AbnoBlockEntities.WORK_CONSOLE.get()) return null;
            return (l, p, st, be) -> com.slop.projectminecraft.abno.WorkConsoleBlockEntity.serverTick(l, p, st, (com.slop.projectminecraft.abno.WorkConsoleBlockEntity) be);
        }
    }

    /** The Extraction terminal: opens its screen (the world's PE buys E.G.O). */
    public static class Terminal extends Facing {
        public static final MapCodec<Facing> CODEC = simpleCodec(Terminal::new);

        public Terminal(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected net.minecraft.world.InteractionResult useWithoutItem(BlockState s, net.minecraft.world.level.Level level, BlockPos pos,
                net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
            if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp) com.slop.projectminecraft.abno.Extraction.send(sp, pos, true);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static class TankGlass extends TransparentBlock {
        public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 4);
        public static final BooleanProperty NORTH = BlockStateProperties.NORTH, EAST = BlockStateProperties.EAST,
                SOUTH = BlockStateProperties.SOUTH, WEST = BlockStateProperties.WEST;
        /** A full block whose liquid ends at its top (nothing fills the block above) shows the surface there. */
        public static final BooleanProperty SURFACE = BooleanProperty.create("surface");

        public TankGlass(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FILL, 0).setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false).setValue(SURFACE, true));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FILL, NORTH, EAST, SOUTH, WEST, SURFACE);
        }

        /** Bubbles of Enkephalin rising through the liquid, popping at its surface. */
        @Override
        public void animateTick(BlockState s, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.util.RandomSource r) {
            int fill = s.getValue(FILL);
            if (fill == 0 || r.nextInt(3) != 0) return;
            boolean surface = fill < 4 || s.getValue(SURFACE);
            double top = pos.getY() + fill * 0.25 - 0.05;
            double x = pos.getX() + 0.15 + r.nextDouble() * 0.7, z = pos.getZ() + 0.15 + r.nextDouble() * 0.7;
            // where it pops: this block's surface, or (in a full block under more liquid) the top of the block
            level.addParticle(com.slop.projectminecraft.registry.ModParticles.ENKEPHALIN_BUBBLE.get(), x, pos.getY() + 0.05 + r.nextDouble() * 0.2, z, 0,
                    surface ? top : pos.getY() + 1.0, 0);
        }

        public static BooleanProperty side(Direction d) {
            return switch (d) {
                case NORTH -> NORTH;
                case EAST -> EAST;
                case SOUTH -> SOUTH;
                default -> WEST;
            };
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            BlockState s = defaultBlockState();
            for (Direction d : Direction.Plane.HORIZONTAL) s = s.setValue(side(d), ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d)).is(this));
            return s;
        }

        @Override
        protected BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return d.getAxis().isHorizontal() ? s.setValue(side(d), other.is(this)) : s;
        }

        @Override
        protected BlockState rotate(BlockState s, Rotation r) {
            BlockState out = s;
            for (Direction d : Direction.Plane.HORIZONTAL) out = out.setValue(side(r.rotate(d)), s.getValue(side(d)));
            return out;
        }

        @Override
        protected BlockState mirror(BlockState s, Mirror m) {
            BlockState out = s;
            for (Direction d : Direction.Plane.HORIZONTAL) out = out.setValue(side(m.mirror(d)), s.getValue(side(d)));
            return out;
        }
    }
}
