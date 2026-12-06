package com.slop.projectminecraft.toad;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Blubbering Toad's cave (tools/gen_toad_cave.py): near-black faceted rock (some with dark-blue root veins), a flat dark slate
 * floor, and its gloom resin: glossy blocks of it (sticky as honey), strings hanging from the ceiling (stacked into pillars; a drip
 * at the end), and puddles of it on the floor, which drag at your feet and let the gloom seep in (Sinking).
 */
public final class ToadBlocks {
    private ToadBlocks() {
    }

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ProjectMinecraft.MODID);
    public static final List<DeferredBlock<? extends Block>> ALL = new ArrayList<>();

    static BlockBehaviour.Properties rock() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.8f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE);
    }

    static BlockBehaviour.Properties resin(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(0.4f).sound(SoundType.HONEY_BLOCK).lightLevel(s -> light);
    }

    public static final DeferredBlock<Block> ROCK = reg("gloom_rock", Block::new, rock());
    public static final DeferredBlock<Block> ROCK_VEINED = reg("gloom_rock_veined", Block::new, rock());
    public static final DeferredBlock<Block> FLOOR = reg("gloom_floor", Block::new, rock());
    public static final DeferredBlock<Block> RESIN = reg("gloom_resin_block", Block::new, resin(6).speedFactor(0.4f).jumpFactor(0.5f));
    public static final DeferredBlock<Strand> STRAND = reg("gloom_resin_strand", Strand::new, resin(5).noCollission().noOcclusion().instabreak());
    public static final DeferredBlock<Strand> DRIP = reg("gloom_resin_drip", Strand::new, resin(7).noCollission().noOcclusion().instabreak());
    public static final DeferredBlock<Puddle> PUDDLE = reg("gloom_resin_puddle", Puddle::new, resin(4).noCollission().noOcclusion().strength(0.2f));

    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE, ProjectMinecraft.MODID);
    /** The Blubbering Toad's egg: what it shrinks into when it's beaten, still crying, until it hatches again. */
    public static final DeferredBlock<Egg> EGG = BLOCKS.register("blubbering_toad_egg", () -> new Egg(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLUE).strength(-1.0f, 3600000.0f).noLootTable().noOcclusion().lightLevel(s -> 7).sound(SoundType.DEEPSLATE)
            .isValidSpawn((s, l, p, t) -> false)));
    /** Its display egg (from the Extraction terminal, once it's been beaten): the same egg, yours to place and break. */
    public static final DeferredBlock<Egg> EGG_DISPLAY = BLOCKS.register("blubbering_toad_egg_display", () -> new Egg(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BLUE).strength(1.5f, 6.0f).noOcclusion().lightLevel(s -> 7).sound(SoundType.DEEPSLATE)));
    public static final net.neoforged.neoforge.registries.DeferredItem<BlockItem> EGG_DISPLAY_ITEM = ModItems.ITEMS.register("blubbering_toad_egg_display",
            () -> new BlockItem(EGG_DISPLAY.get(), new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<EggEntity>> EGG_BE =
            BLOCK_ENTITIES.register("blubbering_toad_egg", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(EggEntity::new, EGG.get(), EGG_DISPLAY.get()).build(null));

    public static class Egg extends com.slop.projectminecraft.siltcurrent.SiltBlocks.Prop implements net.minecraft.world.level.block.EntityBlock {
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
        public void animateTick(BlockState s, Level level, BlockPos pos, net.minecraft.util.RandomSource r) {
            if (r.nextInt(3) == 0)
                level.addParticle(net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER, pos.getX() + 0.5 + r.nextGaussian() * 0.25, pos.getY() + 0.9,
                        pos.getZ() + 0.5 + r.nextGaussian() * 0.25, 0, 0, 0);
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

    /** A hanging string of resin: thin, no collision, now and then a drop falls off its end. */
    public static class Strand extends Block {
        static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);

        public Strand(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, net.minecraft.util.RandomSource r) {
            if (r.nextInt(18) == 0 && !level.getBlockState(pos.below()).is(this) && level.getBlockState(pos.below()).isAir())
                level.addParticle(net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER, pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5, 0, 0, 0);
        }
    }

    /**
     * A puddle of gloom resin: a thin layer on the floor. Wading through it is slow, and standing in it lets the gloom in (a stack of
     * Sinking every three seconds); the toad itself doesn't mind. Needs ground under it, like a carpet.
     */
    public static class Puddle extends Block {
        static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

        public Puddle(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        }

        @Override
        protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos np) {
            return !s.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(s, d, n, level, pos, np);
        }

        @Override
        protected void entityInside(BlockState s, Level level, BlockPos pos, Entity e) {
            if (!(e instanceof LivingEntity le) || e instanceof com.slop.projectminecraft.abno.toad.BlubberingToad) return;
            if (!pos.equals(e.blockPosition())) return;   // once per entity, not once per puddle it overlaps
            // a light drag only (makeStuckInBlock also zeroes your momentum every tick, so even 0.9 felt glued): you wade out easily
            e.setDeltaMovement(e.getDeltaMovement().multiply(0.85, 1.0, 0.85));
            if (!level.isClientSide && e.tickCount % 100 == 0 && !(e instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())))
                com.slop.projectminecraft.abno.siltcurrent.SiltEffects.sink(le, 1);
        }
    }
}
