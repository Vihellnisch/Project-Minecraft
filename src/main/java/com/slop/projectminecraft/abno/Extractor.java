package com.slop.projectminecraft.abno;

import com.mojang.serialization.MapCodec;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * The Extraction machine, one multiblock: a 3x3 base with the input hatch on its front, the tall glass chamber over it, a cap,
 * and the PE pump standing at its right (as you face it), one block back from the front row. The {@link Core} (the middle
 * of the base) holds the {@link ExtractorBlockEntity} and draws everything; the rest is {@link Part}s that only give it a body
 * and pass clicks on. Offsets are in the machine's own frame: dx to the right, dz to the back (the front row is dz -1), dy up.
 */
public final class Extractor {
    private Extractor() {}

    /** Which part: (dx + 1) + 4 (dz + 1) + 12 dy, with dx -1..2, dz -1..1, dy 0..3. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 47);
    public static final int PUMP_DX = 2;

    public static int index(int dx, int dy, int dz) {
        return (dx + 1) + 4 * (dz + 1) + 12 * dy;
    }

    public static int dx(int i) {
        return i % 4 - 1;
    }

    public static int dz(int i) {
        return (i / 4) % 3 - 1;
    }

    public static int dy(int i) {
        return i / 12;
    }

    /** The machine's right, as you stand facing its front. */
    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static BlockPos at(BlockPos core, Direction facing, int dx, int dy, int dz) {
        return core.relative(right(facing), dx).relative(facing.getOpposite(), dz).above(dy);
    }

    /** Every part's offset (dx, dy, dz), the core's (0, 0, 0) first. */
    public static List<int[]> layout() {
        List<int[]> out = new ArrayList<>();
        out.add(new int[]{0, 0, 0});
        for (int dy = 0; dy <= 3; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++)
            if (dx != 0 || dy != 0 || dz != 0) out.add(new int[]{dx, dy, dz});
        out.add(new int[]{PUMP_DX, 0, 0});
        out.add(new int[]{PUMP_DX, 1, 0});
        return out;
    }

    /** Puts the whole machine down (only the blocks inside {@code clip}: worldgen hands it out chunk by chunk). */
    public static void build(LevelAccessor level, BlockPos core, Direction facing, BoundingBox clip) {
        for (int[] o : layout()) {
            BlockPos p = at(core, facing, o[0], o[1], o[2]);
            if (!clip.isInside(p)) continue;
            BlockState s = o[0] == 0 && o[1] == 0 && o[2] == 0
                    ? LCorpBlocks.EXTRACTOR.get().defaultBlockState().setValue(Core.FACING, facing)
                    : LCorpBlocks.EXTRACTOR_PART.get().defaultBlockState().setValue(Part.FACING, facing).setValue(PART, index(o[0], o[1], o[2]));
            level.setBlock(p, s, Block.UPDATE_CLIENTS);
        }
    }

    /** Takes the whole machine away (when a creative player breaks any of it). */
    static void dismantle(Level level, BlockPos core, Direction facing) {
        for (int[] o : layout()) {
            BlockPos p = at(core, facing, o[0], o[1], o[2]);
            BlockState s = level.getBlockState(p);
            if (s.is(LCorpBlocks.EXTRACTOR.get()) || s.is(LCorpBlocks.EXTRACTOR_PART.get()))
                level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    static InteractionResult use(Level level, BlockPos core, Player player, int dx, int dy, int dz) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(core) instanceof ExtractorBlockEntity be) be.use(sp, dx, dy, dz);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The middle of the base: the machine's block entity, drawn by its renderer. */
    public static class Core extends HorizontalDirectionalBlock implements EntityBlock {
        public static final MapCodec<Core> CODEC = simpleCodec(Core::new);

        public Core(BlockBehaviour.Properties p) {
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
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new ExtractorBlockEntity(pos, s);
        }

        @Override
        protected RenderShape getRenderShape(BlockState s) {
            return RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return use(level, pos, player, 0, 0, 0);
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
            if (!level.isClientSide) dismantle(level, pos, s.getValue(FACING));
            return super.playerWillDestroy(level, pos, s, player);
        }

        /** While it runs, motes of the recipe's light rise in the chamber. */
        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, net.minecraft.util.RandomSource r) {
            if (!(level.getBlockEntity(pos) instanceof ExtractorBlockEntity be) || be.state() != ExtractorBlockEntity.RUNNING) return;
            int c = be.color();
            var dust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), 0.7f);
            for (int i = 0; i < 3; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = r.nextDouble() * 0.85;
                level.addParticle(dust, pos.getX() + 0.5 + Math.cos(a) * d, pos.getY() + 1.3 + r.nextDouble() * 1.6, pos.getZ() + 0.5 + Math.sin(a) * d, 0, 0.05, 0);
            }
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
            if (type != AbnoBlockEntities.EXTRACTOR.get()) return null;
            return level.isClientSide ? null : (l, p, st, be) -> ((ExtractorBlockEntity) be).serverTick();
        }
    }

    /** The rest of the machine's body: passes clicks to the core (which part was clicked decides what happens). */
    public static class Part extends HorizontalDirectionalBlock {
        public static final MapCodec<Part> CODEC = simpleCodec(Part::new);

        public Part(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING, PART);
        }

        @Override
        protected RenderShape getRenderShape(BlockState s) {
            return RenderShape.INVISIBLE;
        }

        static BlockPos core(BlockPos pos, BlockState s) {
            int i = s.getValue(PART);
            Direction f = s.getValue(FACING);
            return pos.relative(right(f), -dx(i)).relative(f.getOpposite(), -dz(i)).below(dy(i));
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            int i = s.getValue(PART);
            return use(level, core(pos, s), player, dx(i), dy(i), dz(i));
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
            if (!level.isClientSide) dismantle(level, core(pos, s), s.getValue(FACING));
            return super.playerWillDestroy(level, pos, s, player);
        }

        /** The pump is slimmer than a block; the rest is solid. */
        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            if (dx(s.getValue(PART)) != PUMP_DX) return net.minecraft.world.phys.shapes.Shapes.block();
            return switch (s.getValue(FACING).getAxis()) {
                case X -> Block.box(3, 0, 2, 13, 16, 14);
                default -> Block.box(2, 0, 3, 14, 16, 13);
            };
        }
    }
}
