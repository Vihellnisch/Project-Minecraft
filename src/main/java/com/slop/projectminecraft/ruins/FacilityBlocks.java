package com.slop.projectminecraft.ruins;

import com.mojang.serialization.MapCodec;
import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/** The records room's desk: the facility PC (LC-OS) and the Enkephalin tap beside it. Both break and drop themselves. */
public final class FacilityBlocks {
    private FacilityBlocks() {}

    static final DustParticleOptions PE = new DustParticleOptions(new Vector3f(0.4f, 0.95f, 0.8f), 0.7f);

    /** The facility PC: opens LC-OS, and joins the network for Emergency Recall when it's switched on or put down. */
    public static class Pc extends LCorpBlocks.Facing {
        public static final MapCodec<LCorpBlocks.Facing> CODEC = simpleCodec(Pc::new);
        static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 9, 16), Block.box(1, 9, 1, 15, 16, 15));

        public Pc(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                level.playSound(null, pos, ModSounds.PC_BOOT.get(), SoundSource.BLOCKS, 0.6f, 1.0f);
                Facility.open(sp, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        protected void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moving) {
            super.onPlace(s, level, pos, old, moving);
            if (level instanceof ServerLevel sl && !old.is(this)) Enkephalin.get(sl).addPc(GlobalPos.of(sl.dimension(), pos.immutable()));
        }

        @Override
        protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moving) {
            if (level instanceof ServerLevel sl && !now.is(this)) Enkephalin.get(sl).removePc(GlobalPos.of(sl.dimension(), pos.immutable()));
            super.onRemove(s, level, pos, now, moving);
        }

        /** The screen flickers now and then (a green mote off it). */
        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
            if (r.nextInt(5) != 0) return;
            Direction f = s.getValue(FACING);
            double x = pos.getX() + 0.5 + f.getStepX() * 0.55 + (r.nextDouble() - 0.5) * 0.5, z = pos.getZ() + 0.5 + f.getStepZ() * 0.55 + (r.nextDouble() - 0.5) * 0.5;
            level.addParticle(new DustParticleOptions(new Vector3f(0.45f, 1.0f, 0.55f), 0.35f), x, pos.getY() + 1.1 + r.nextDouble() * 0.5, z, 0, 0.005, 0);
        }
    }

    /** The Enkephalin tap: a glass bottle and the world's PE make a bottle of it. */
    public static class Tap extends LCorpBlocks.Facing {
        public static final MapCodec<LCorpBlocks.Facing> CODEC = simpleCodec(Tap::new);

        public Tap(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!stack.is(Items.GLASS_BOTTLE)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
                int cost = Facility.tapCost(sl.getServer());
                if (!Enkephalin.get(sl).spend(sl.getServer(), cost)) {
                    sp.displayClientMessage(Component.literal("Not enough Enkephalin: a bottle takes " + cost + " PE.").withStyle(ChatFormatting.RED), true);
                    sl.playSound(null, pos, ModSounds.PC_DENY.get(), SoundSource.BLOCKS, 0.6f, 1.2f);
                    return ItemInteractionResult.CONSUME;
                }
                if (!sp.getAbilities().instabuild) stack.shrink(1);
                ItemStack out = new ItemStack(Intoxication.BOTTLE.get());
                if (!sp.getInventory().add(out)) sp.drop(out, false);
                Direction f = s.getValue(FACING);
                sl.sendParticles(PE, pos.getX() + 0.5 + f.getStepX() * 0.3, pos.getY() + 1.15, pos.getZ() + 0.5 + f.getStepZ() * 0.3, 12, 0.03, 0.15, 0.03, 0);
                sl.playSound(null, pos, ModSounds.TAP_POUR.get(), SoundSource.BLOCKS, 0.8f, 1.0f);
                sp.displayClientMessage(Component.literal("Bottled Enkephalin  -" + cost + " PE").withStyle(ChatFormatting.AQUA), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level instanceof ServerLevel sl)
                player.displayClientMessage(Component.literal("Use a glass bottle on the tap: a bottle takes " + Facility.tapCost(sl.getServer()) + " PE.")
                        .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        /** A drop of Enkephalin from the spout now and then. */
        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
            if (r.nextInt(6) != 0) return;
            Direction f = s.getValue(FACING);
            level.addParticle(PE, pos.getX() + 0.5 + f.getStepX() * 0.3, pos.getY() + 1.12, pos.getZ() + 0.5 + f.getStepZ() * 0.3, 0, -0.04, 0);
        }
    }
}
