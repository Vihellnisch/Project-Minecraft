package com.slop.projectminecraft.middle;

import com.mojang.serialization.MapCodec;
import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Middle's blocks: its tag, sprayed on a wall near the bed of whoever it's got a grudge against. */
public final class MiddleBlocks {
    private MiddleBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ProjectMinecraft.MODID);

    public static final DeferredBlock<TagBlock> TAG = BLOCKS.register("middle_tag", () -> new TagBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_PURPLE).noCollission().noOcclusion().strength(0.3f).sound(SoundType.WOOL).noLootTable()
            .pushReaction(PushReaction.DESTROY).replaceable()));

    /**
     * Purple spray paint on a wall (tools/gen_middle.py middle_tag): an open book with a chain through it, tally strokes, drips.
     * FACING is the way it faces (out from its wall). Breaks with a tap; goes with its wall.
     */
    public static class TagBlock extends HorizontalDirectionalBlock {
        public static final MapCodec<TagBlock> CODEC = simpleCodec(TagBlock::new);
        static final VoxelShape NORTH = Block.box(0, 0, 15, 16, 16, 16), SOUTH = Block.box(0, 0, 0, 16, 16, 1),
                EAST = Block.box(0, 0, 0, 1, 16, 16), WEST = Block.box(15, 0, 0, 16, 16, 16);

        public TagBlock(BlockBehaviour.Properties p) {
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
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return switch (s.getValue(FACING)) {
                case SOUTH -> SOUTH;
                case EAST -> EAST;
                case WEST -> WEST;
                default -> NORTH;
            };
        }

        @Override
        protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
            Direction d = s.getValue(FACING);
            BlockPos wall = pos.relative(d.getOpposite());
            return level.getBlockState(wall).isFaceSturdy(level, wall, d);
        }

        @Override
        protected BlockState updateShape(BlockState s, Direction from, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return from == s.getValue(FACING).getOpposite() && !s.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : s;
        }
    }
}
