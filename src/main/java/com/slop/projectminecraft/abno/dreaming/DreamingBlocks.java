package com.slop.projectminecraft.abno.dreaming;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.DarkFlame;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.joml.Vector3f;

/**
 * The Dreaming Current's breach: the Rainbow Sea (the shimmering pools he floods the halls with; LobCorp's SharkDrugFilter)
 * and Drugged, what standing in them does (LobCorp's SharkDruggedBuf): movement to 40%, and every 2 seconds 2-3 damage while it
 * feels good (a bite of food back, Nausea and Darkness washed away). The client tints the screen in moving rainbow colours.
 */
public final class DreamingBlocks {
    private DreamingBlocks() {
    }

    public static final DeferredHolder<MobEffect, MobEffect> DRUGGED = DarkFlame.EFFECTS.register("drugged", Drugged::new);

    public static final DeferredBlock<DreamPool> DREAM_POOL = LCorpBlocks.BLOCKS.register("dream_pool", () -> new DreamPool(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).noCollission().noOcclusion().instabreak().noLootTable()
                    .lightLevel(s -> 7).sound(SoundType.AMETHYST_CLUSTER).pushReaction(PushReaction.DESTROY).replaceable()));

    /** Candy, left by Ecstasy's bubbles: the next ones hurt it 50% more (amplifier 1, Grape-flavoured: 100% more). */
    /** Seeing the Ocean (Ecstasy's suit): half damage, the bubbles bending, a soft rainbow; then a crash. */
    public static final DeferredHolder<MobEffect, MobEffect> OCEAN = DarkFlame.EFFECTS.register("seeing_the_ocean", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x60C8F0) {});
    /** Rainbow Sea (Ecstasy): a short-lived pool; enemies in it are Drugged, players and pets regain saturation. */
    public static final DeferredBlock<RainbowSea> RAINBOW_SEA = LCorpBlocks.BLOCKS.register("rainbow_sea", () -> new RainbowSea(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).noCollission().noOcclusion().instabreak().noLootTable()
                    .lightLevel(s -> 6).sound(SoundType.AMETHYST_CLUSTER).pushReaction(PushReaction.DESTROY).replaceable()));
    public static final DeferredHolder<MobEffect, MobEffect> CANDY = DarkFlame.EFFECTS.register("candy", () -> new MobEffect(MobEffectCategory.HARMFUL, 0xF070C8) {});

    /** His display figure: him in miniature on a pedestal, sitting and swaying (DreamingGearClient draws him). */
    public static final DeferredBlock<Display> DISPLAY = LCorpBlocks.BLOCKS.register("dreaming_current_display", () -> new Display(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.0f).noOcclusion().sound(SoundType.WOOL)));
    static {
        com.slop.projectminecraft.registry.ModItems.ITEMS.register("dreaming_current_display", () -> new net.minecraft.world.item.BlockItem(DISPLAY.get(), new net.minecraft.world.item.Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE)));
    }
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<DisplayEntity>> DISPLAY_BE =
            com.slop.projectminecraft.abno.AbnoBlockEntities.TYPES.register("dreaming_current_display",
                    () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(DisplayEntity::new, DISPLAY.get()).build(null));

    public static void init() {
    }

    /** The display: a pedestal he sits on (turned to face whoever placed it); a squeak and bubbles when you touch him. */
    public static class Display extends net.minecraft.world.level.block.HorizontalDirectionalBlock implements net.minecraft.world.level.block.EntityBlock {
        static final com.mojang.serialization.MapCodec<Display> CODEC = simpleCodec(Display::new);
        static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 14, 14);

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
            level.playSound(p, pos, com.slop.projectminecraft.registry.ModSounds.DREAM_SQUEAK.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
            if (level.isClientSide)
                for (int i = 0; i < 8; i++)
                    level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + 0.3 + level.random.nextDouble() * 0.4, pos.getY() + 0.7 + level.random.nextDouble() * 0.4,
                            pos.getZ() + 0.3 + level.random.nextDouble() * 0.4, 0, 0.05, 0);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static class DisplayEntity extends net.minecraft.world.level.block.entity.BlockEntity {
        public DisplayEntity(BlockPos pos, BlockState state) {
            super(DISPLAY_BE.get(), pos, state);
        }
    }

    /** Drugged: slowed to 40%; every 2 s, 2-3 damage, +1 food, Nausea and Darkness cleared. */
    public static class Drugged extends MobEffect {
        Drugged() {
            super(MobEffectCategory.HARMFUL, 0xC07CF0);
            addAttributeModifier(Attributes.MOVEMENT_SPEED, ProjectMinecraft.id("drugged_slow"), -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 40 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amplifier) {
            if (e.level() instanceof ServerLevel sl && !(e instanceof DreamingCurrent)) {
                // LobCorp: Red damage (its own type: armour counts, so the suits read it as Red, not Pale)
                e.hurt(com.slop.projectminecraft.registry.ModDamageTypes.source(sl, com.slop.projectminecraft.registry.ModDamageTypes.DRUGGED, null, null), 2 + sl.random.nextInt(2));
                if (e instanceof Player p) p.getFoodData().eat(1, 0.1f);
            }
            return true;
        }
    }

    /** One square of the Rainbow Sea: a thin shimmering film on the floor, walked through, that drugs whoever stands in it. */
    /** Ecstasy's Rainbow Sea: drugs enemies, feeds players and tamed animals; dries up on its scheduled tick. */
    public static class RainbowSea extends DreamPool {
        RainbowSea(Properties p) {
            super(p);
        }

        @Override
        protected void entityInside(BlockState s, Level level, BlockPos pos, Entity e) {
            if (level.isClientSide || !(e instanceof LivingEntity le) || e instanceof DreamingCurrent) return;
            boolean ally = e instanceof Player || e instanceof net.minecraft.world.entity.TamableAnimal t && t.isTame();
            if (ally) {
                if (e instanceof Player p && !p.isSpectator() && level.getGameTime() % 20 == 0) {
                    var food = p.getFoodData();
                    food.setSaturation(Math.min(food.getFoodLevel(), food.getSaturationLevel() + 0.5f));
                }
                return;
            }
            MobEffectInstance now = le.getEffect(DRUGGED);
            if (now == null || now.getDuration() < 30) le.addEffect(new MobEffectInstance(DRUGGED, 60, 0, false, true, true));
        }

        @Override
        protected void tick(BlockState s, net.minecraft.server.level.ServerLevel level, BlockPos pos, RandomSource r) {
            level.removeBlock(pos, false);
        }
    }

    public static class DreamPool extends Block {
        static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

        DreamPool(Properties p) {
            super(p);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        protected void entityInside(BlockState s, Level level, BlockPos pos, Entity e) {
            if (!level.isClientSide && e instanceof LivingEntity le && !(e instanceof DreamingCurrent) && !(e instanceof Player p && p.isSpectator())) {
                MobEffectInstance now = le.getEffect(DRUGGED);
                if (now == null || now.getDuration() < 30) le.addEffect(new MobEffectInstance(DRUGGED, 60, 0, false, true, true));
            }
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
            if (r.nextInt(5) != 0) return;
            float h = (level.getGameTime() % 120) / 120f + r.nextFloat() * 0.2f;
            int rgb = Mth.hsvToRgb(h % 1f, 0.55f, 1f);
            level.addParticle(new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), 0.7f),
                    pos.getX() + r.nextDouble(), pos.getY() + 0.12, pos.getZ() + r.nextDouble(), 0, 0.02, 0);
            if (r.nextInt(4) == 0) level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + r.nextDouble(), pos.getY() + 0.1, pos.getZ() + r.nextDouble(), 0, 0.03, 0);
        }
    }
}
