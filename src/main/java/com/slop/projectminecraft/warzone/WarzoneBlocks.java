package com.slop.projectminecraft.warzone;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Smoke War Front's blocks: the churned mud of the plain (its cracked red-brown slabs and blood puddles, scorched
 * earth), the sandbag trenches, coils of concertina wire, the ruined towers' shelled concrete with red target circles,
 * and what's scattered over the field (torn flags, helmets, rifles stuck in the mud, the dead).
 */
public final class WarzoneBlocks {
    private WarzoneBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ProjectMinecraft.MODID);
    public static final List<DeferredBlock<? extends Block>> ALL = new ArrayList<>();

    static BlockBehaviour.Properties mud(MapColor c) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(0.6f).sound(SoundType.MUD);
    }

    static BlockBehaviour.Properties stone(MapColor c) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(1.8f, 6.0f).requiresCorrectToolForDrops().sound(SoundType.STONE);
    }

    static BlockBehaviour.Properties prop(MapColor c, SoundType s) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(0.5f).noOcclusion().sound(s);
    }

    // ------------------------------------------------------------------ the plain
    public static final DeferredBlock<Block> MUD = cube("war_mud", mud(MapColor.TERRACOTTA_BROWN));
    public static final DeferredBlock<Block> MUD_CRACKED = cube("war_mud_cracked", mud(MapColor.TERRACOTTA_RED));
    public static final DeferredBlock<Block> MUD_BLOOD = cube("war_mud_blood", mud(MapColor.COLOR_RED));
    public static final DeferredBlock<Block> SCORCHED = cube("war_scorched_earth", mud(MapColor.COLOR_BLACK).sound(SoundType.GRAVEL));
    // ------------------------------------------------------------------ the trenches
    public static final DeferredBlock<Block> SANDBAG = cube("war_sandbag", BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(1.0f).sound(SoundType.WOOL));
    public static final DeferredBlock<SlabBlock> SANDBAG_SLAB = reg("war_sandbag_slab", SlabBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(1.0f).sound(SoundType.WOOL));
    public static final DeferredBlock<RazorWire> RAZOR_WIRE = reg("war_razor_wire", RazorWire::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f).noCollission().noOcclusion().requiresCorrectToolForDrops().sound(SoundType.CHAIN));
    // ------------------------------------------------------------------ the ruined towers
    public static final DeferredBlock<Block> CONCRETE = cube("war_concrete", stone(MapColor.COLOR_GRAY));
    public static final DeferredBlock<Block> CONCRETE_CRACKED = cube("war_concrete_cracked", stone(MapColor.COLOR_GRAY));
    public static final DeferredBlock<Block> CONCRETE_BURNT = cube("war_concrete_burnt", stone(MapColor.COLOR_BLACK));
    public static final DeferredBlock<LCorpBlocks.Facing> TARGET = reg("war_target_concrete", LCorpBlocks.Facing::new, stone(MapColor.COLOR_RED));
    // ------------------------------------------------------------------ on the field
    public static final DeferredBlock<Prop> FLAG = reg("war_flag", p -> new Prop(p, Block.box(6, 0, 6, 10, 16, 10)), prop(MapColor.COLOR_RED, SoundType.WOOL));
    public static final DeferredBlock<Prop> GCORP_BANNER = reg("war_gcorp_banner", p -> new Prop(p, Block.box(6, 0, 6, 10, 16, 10)), prop(MapColor.COLOR_GREEN, SoundType.WOOL));
    public static final DeferredBlock<Prop> HELMET = reg("war_helmet", p -> new Prop(p, Block.box(4, 0, 4, 12, 5, 12)), prop(MapColor.COLOR_GREEN, SoundType.METAL));
    public static final DeferredBlock<Prop> RIFLE = reg("war_rifle_stake", p -> new Prop(p, Block.box(6, 0, 6, 10, 16, 10)), prop(MapColor.WOOD, SoundType.WOOD));
    public static final DeferredBlock<FallenSoldier> BODY = reg("war_body", FallenSoldier::new, prop(MapColor.TERRACOTTA_BLUE, SoundType.WOOL));
    public static final DeferredBlock<Prop> WRECKAGE = reg("war_wreckage", p -> new Prop(p, Block.box(0, 0, 0, 16, 10, 16)), prop(MapColor.METAL, SoundType.METAL));

    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE, ProjectMinecraft.MODID);
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<FallenSoldierEntity>> FALLEN =
            BLOCK_ENTITIES.register("war_body", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(FallenSoldierEntity::new, BODY.get()).build(null));

    /** Der Fluchschütze's egg: what he burns down to when he's beaten, sealed, until he stands again. */
    public static final DeferredBlock<FellEgg> FELL_EGG = reg("fluchschutze_egg", FellEgg::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(-1.0f, 3600000.0f).noLootTable().noOcclusion()
                    .lightLevel(s -> 7).sound(SoundType.AMETHYST).isValidSpawn((s, l, p, t) -> false));
    /** His display egg (from the Extraction machine, once he's been beaten): the same egg, yours to place and break. */
    public static final DeferredBlock<FellEgg> FELL_EGG_DISPLAY = reg("fluchschutze_egg_display", FellEgg::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5f, 6.0f).noOcclusion().lightLevel(s -> 7).sound(SoundType.AMETHYST));
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<FellEggEntity>> FELL_EGG_BE =
            BLOCK_ENTITIES.register("fluchschutze_egg", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(FellEggEntity::new, FELL_EGG.get(), FELL_EGG_DISPLAY.get()).build(null));

    private static DeferredBlock<Block> cube(String id, BlockBehaviour.Properties p) {
        return reg(id, Block::new, p);
    }

    private static <B extends Block> DeferredBlock<B> reg(String id, Function<BlockBehaviour.Properties, B> make, BlockBehaviour.Properties p) {
        DeferredBlock<B> b = BLOCKS.register(id, () -> make.apply(p));
        ModItems.ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties()));
        ALL.add(b);
        return b;
    }

    /** Something lying or standing on the field: faces the one who placed it, a small hitbox, no full face. */
    public static class Prop extends LCorpBlocks.Facing {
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

    /**
     * One of the Old G Corp. soldiers, dead: full size, two blocks long (his head and chest here, his legs in the block
     * behind his facing), drawn by its block entity's renderer. {@code soldier}: which of the nine (three faces through
     * three tiers of the insect augment); {@code pose}: how he fell.
     */
    public static class FallenSoldier extends Prop implements net.minecraft.world.level.block.EntityBlock {
        public static final net.minecraft.world.level.block.state.properties.IntegerProperty SOLDIER =
                net.minecraft.world.level.block.state.properties.IntegerProperty.create("soldier", 0, 8);
        public static final net.minecraft.world.level.block.state.properties.IntegerProperty POSE =
                net.minecraft.world.level.block.state.properties.IntegerProperty.create("pose", 0, 2);

        public FallenSoldier(BlockBehaviour.Properties p) {
            super(p, Block.box(0, 0, 0, 16, 5, 16));
            registerDefaultState(defaultBlockState().setValue(SOLDIER, 0).setValue(POSE, 0));
        }

        @Override
        protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(SOLDIER, POSE);
        }

        @Override
        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
            var r = ctx.getLevel().getRandom();
            return super.getStateForPlacement(ctx).setValue(SOLDIER, r.nextInt(9)).setValue(POSE, r.nextInt(3));
        }

        @Override
        protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState s) {
            return net.minecraft.world.level.block.RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new FallenSoldierEntity(pos, s);
        }
    }

    /** Der Fluchschütze's egg (FluchschutzeEggRenderer draws it): embers rise off it and smoke curls at its foot. */
    public static class FellEgg extends Prop implements net.minecraft.world.level.block.EntityBlock {
        static final net.minecraft.core.particles.DustParticleOptions EMBER =
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.75f, 0.06f, 0.05f), 0.8f);

        public FellEgg(BlockBehaviour.Properties p) {
            super(p, Block.box(2, 0, 2, 14, 16, 14));
        }

        @Override
        protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState s) {
            return net.minecraft.world.level.block.RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new FellEggEntity(pos, s);
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, net.minecraft.util.RandomSource r) {
            for (int i = 0; i < 2; i++)
                level.addParticle(EMBER, pos.getX() + 0.5 + r.nextGaussian() * 0.25, pos.getY() + 0.9 + r.nextDouble() * 0.6, pos.getZ() + 0.5 + r.nextGaussian() * 0.25, 0, 0.04, 0);
            if (r.nextInt(3) == 0)
                level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, pos.getX() + 0.5 + r.nextGaussian() * 0.35, pos.getY() + 0.15, pos.getZ() + 0.5 + r.nextGaussian() * 0.35, 0, 0.01, 0);
        }
    }

    public static class FellEggEntity extends net.minecraft.world.level.block.entity.BlockEntity {
        public FellEggEntity(BlockPos pos, BlockState s) {
            super(FELL_EGG_BE.get(), pos, s);
        }
    }

    /** Holds nothing: it's there so the soldier can be drawn as a model rather than a block. */
    public static class FallenSoldierEntity extends net.minecraft.world.level.block.entity.BlockEntity {
        public FallenSoldierEntity(BlockPos pos, BlockState s) {
            super(FALLEN.get(), pos, s);
        }
    }

    /**
     * Concertina wire: walking into it bogs you down like cobweb and the barbs cut you (more the faster you push through).
     */
    public static class RazorWire extends Block {
        public RazorWire(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected void entityInside(BlockState s, Level level, BlockPos pos, Entity e) {
            e.makeStuckInBlock(s, new Vec3(0.3, 0.2, 0.3));
            if (!level.isClientSide && e instanceof LivingEntity le && !(e instanceof com.slop.projectminecraft.abno.Fluchschutze)
                    && level.getGameTime() % 10 == 0) le.hurt(level.damageSources().cactus(), 1.5f);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext ctx) {
            return Block.box(0, 0, 0, 16, 12, 16);
        }
    }
}
