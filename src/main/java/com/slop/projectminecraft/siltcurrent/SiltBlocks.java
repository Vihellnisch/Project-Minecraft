package com.slop.projectminecraft.siltcurrent;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The Siltcurrent Reef's blocks (tools/gen_silt_island.py): blue-green abyssal silt (some glimmering), dark wet reef stone (some
 * veined with teal light), clusters of fluorescent shards, and fluorescent tubes driven into the ground, whole or broken.
 */
public final class SiltBlocks {
    private SiltBlocks() {
    }

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ProjectMinecraft.MODID);
    public static final List<DeferredBlock<? extends Block>> ALL = new ArrayList<>();

    static BlockBehaviour.Properties silt(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_NYLIUM).strength(0.5f).sound(SoundType.SAND).lightLevel(s -> light);
    }

    static BlockBehaviour.Properties stone(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1.6f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE).lightLevel(s -> light);
    }

    static BlockBehaviour.Properties glass(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.DIAMOND).strength(0.3f).noOcclusion().noCollission().sound(SoundType.GLASS).lightLevel(s -> light);
    }

    public static final DeferredBlock<Block> SILT = reg("silt_sand", Block::new, silt(0));
    public static final DeferredBlock<Block> SILT_GLIMMER = reg("silt_sand_glimmer", Block::new, silt(6));
    public static final DeferredBlock<Block> REEF = reg("reef_stone", Block::new, stone(0));
    public static final DeferredBlock<Block> REEF_VEINED = reg("reef_stone_veined", Block::new, stone(7));
    public static final DeferredBlock<Prop> SHARDS = reg("fluorescent_shards", p -> new Prop(p, Block.box(2, 0, 2, 14, 14, 14)), glass(9));
    public static final DeferredBlock<Prop> TUBE = reg("fluorescent_tube", p -> new Prop(p, Block.box(6, 0, 6, 10, 16, 10)), glass(12));
    public static final DeferredBlock<Prop> TUBE_BROKEN = reg("fluorescent_tube_broken", p -> new Prop(p, Block.box(6, 0, 6, 10, 10, 10)), glass(6));

    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE, ProjectMinecraft.MODID);
    /** The Siltcurrent's egg: what it curls up into when it's beaten, sealed, until it hatches again. */
    public static final DeferredBlock<Egg> EGG = BLOCKS.register("siltcurrent_egg", () -> new Egg(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_CYAN).strength(-1.0f, 3600000.0f).noLootTable().noOcclusion().lightLevel(s -> 9).sound(SoundType.AMETHYST)
            .isValidSpawn((s, l, p, t) -> false)));
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<EggEntity>> EGG_BE =
            BLOCK_ENTITIES.register("siltcurrent_egg", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(EggEntity::new, EGG.get()).build(null));

    public static class Egg extends Prop implements net.minecraft.world.level.block.EntityBlock {
        public Egg(BlockBehaviour.Properties p) {
            super(p, Block.box(1, 0, 1, 15, 16, 15));
        }

        @Override
        protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState s) {
            return net.minecraft.world.level.block.RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new EggEntity(pos, s);
        }

        @Override
        public void animateTick(BlockState s, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.util.RandomSource r) {
            if (r.nextInt(2) == 0)
                level.addParticle(net.minecraft.core.particles.ParticleTypes.GLOW, pos.getX() + 0.5 + r.nextGaussian() * 1.5, pos.getY() + 1 + r.nextDouble() * 5,
                        pos.getZ() + 0.5 + r.nextGaussian() * 1.5, 0, 0.02, 0);
        }
    }

    public static class EggEntity extends net.minecraft.world.level.block.entity.BlockEntity {
        public EggEntity(BlockPos pos, BlockState s) {
            super(EGG_BE.get(), pos, s);
        }
    }

    private static <B extends Block> DeferredBlock<B> reg(String id, Function<BlockBehaviour.Properties, B> make, BlockBehaviour.Properties p) {
        DeferredBlock<B> b = BLOCKS.register(id, () -> make.apply(p));
        ModItems.ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties()));
        ALL.add(b);
        return b;
    }

    /** Something standing on the ground: faces the one who placed it, a small hitbox, no full face. */
    public static class Prop extends com.slop.projectminecraft.ruins.LCorpBlocks.Facing {
        private final VoxelShape shape;

        public Prop(BlockBehaviour.Properties p, VoxelShape shape) {
            super(p);
            this.shape = shape;
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext ctx) {
            return shape;
        }
    }
}
