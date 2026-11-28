package com.slop.projectminecraft.abno.onesin;

import com.slop.projectminecraft.abno.DarkFlame;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/** One Sin's blocks and effects: his display figure, and Penitence (the mace's stacks, shown as the effect's level). */
public final class OneSinBlocks {
    private OneSinBlocks() {
    }

    /** Penitence: the stacks the mace builds (level = stacks); Skullbuster spends them. */
    /** Sinner (Penitence's resonance): struck the wearer, so takes +30% from them for a while. */
    public static final DeferredHolder<MobEffect, MobEffect> SINNER = DarkFlame.EFFECTS.register("sinner", () -> new MobEffect(MobEffectCategory.HARMFUL, 0xB01E20) {});
    public static final DeferredHolder<MobEffect, MobEffect> PENITENCE = DarkFlame.EFFECTS.register("penitence", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xF0C850) {});

    public static final DeferredBlock<Display> DISPLAY = LCorpBlocks.BLOCKS.register("one_sin_display", () -> new Display(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.0f).noOcclusion().sound(SoundType.STONE)));

    static {
        com.slop.projectminecraft.registry.ModItems.ITEMS.register("one_sin_display", () -> new net.minecraft.world.item.BlockItem(DISPLAY.get(),
                new net.minecraft.world.item.Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE)));
    }

    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<DisplayEntity>> DISPLAY_BE =
            com.slop.projectminecraft.abno.AbnoBlockEntities.TYPES.register("one_sin_display",
                    () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(DisplayEntity::new, DISPLAY.get()).build(null));

    public static void init() {
    }

    /** The display: him in miniature over a small dark pedestal (turned to face whoever placed it); touch it for a low chime. */
    public static class Display extends net.minecraft.world.level.block.HorizontalDirectionalBlock implements net.minecraft.world.level.block.EntityBlock {
        static final com.mojang.serialization.MapCodec<Display> CODEC = simpleCodec(Display::new);
        static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 15, 13);

        Display(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
        }

        @Override
        protected com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new DisplayEntity(pos, state);
        }

        @Override
        protected net.minecraft.world.InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, net.minecraft.world.phys.BlockHitResult hit) {
            level.playSound(p, pos, com.slop.projectminecraft.registry.ModSounds.ONESIN_DISPLAY.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
            if (level.isClientSide)
                for (int i = 0; i < 6; i++)
                    level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.3 + level.random.nextDouble() * 0.4, pos.getY() + 0.7 + level.random.nextDouble() * 0.3,
                            pos.getZ() + 0.3 + level.random.nextDouble() * 0.4, 0, 0.02, 0);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static class DisplayEntity extends net.minecraft.world.level.block.entity.BlockEntity {
        public DisplayEntity(BlockPos pos, BlockState state) {
            super(DISPLAY_BE.get(), pos, state);
        }
    }
}
