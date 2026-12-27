package com.slop.projectminecraft.ring;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A canvas hung on a wall, or the easel that holds one. Use it to paint (with a Blood Brush in hand to lay blood down). On an easel:
 * use a canvas item on a bare easel to put it up, sneak-use with an empty hand to take a painted one down.
 */
public class CanvasBlock extends Ring.Prop implements EntityBlock {
    static final MapCodec<CanvasBlock> CODEC = simpleCodec(p -> new CanvasBlock(p, null, true));
    /** Opens the painting screen on the client (set by the client; never touched on a server). */
    public static Consumer<BlockPos> openScreen = pos -> {};

    CanvasBlock(Properties p, VoxelShape shape, boolean wall) {
        super(p, shape, wall);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CanvasBlockEntity(pos, state);
    }

    boolean easel() {
        return !wall;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (easel() && stack.is(Ring.CANVAS_ITEM.get()) && level.getBlockEntity(pos) instanceof CanvasBlockEntity be && be.data().blank()) {
            if (!level.isClientSide) {
                CanvasData d = CanvasData.of(stack);
                if (d == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;      // (a blank one: the easel has one already)
                be.setData(d);
                if (be.awaiting() && player instanceof net.minecraft.server.level.ServerPlayer sp) Critique.queue(sp, (net.minecraft.server.level.ServerLevel) level, pos);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.playSound(null, pos, SoundEvents.PAINTING_PLACE, SoundSource.BLOCKS, 1f, 1f);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CanvasBlockEntity be)) return InteractionResult.PASS;
        if (easel() && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (be.data().blank() || Corridor.inCorridor(level)) return InteractionResult.PASS;  // (the museum's pieces stay hung)
            if (!level.isClientSide) {
                ItemStack item = be.data().toItem();
                if (!player.getInventory().add(item)) player.drop(item, false);
                be.setData(new CanvasData());
                level.playSound(null, pos, SoundEvents.PAINTING_BREAK, SoundSource.BLOCKS, 1f, 1.1f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) openScreen.accept(pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof CanvasBlockEntity be && !be.data().blank()) {
            if (easel()) drops.add(be.data().toItem());
            else drops.replaceAll(s -> s.is(Ring.CANVAS_ITEM.get()) ? be.data().toItem() : s);
        }
        return drops;
    }

    /** The canvas item: blank, or carrying its paint (and once signed its title, painter and grade). */
    public static class CanvasItem extends BlockItem {
        public CanvasItem(Block block, Properties p) {
            super(block, p);
        }

        @Override
        protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, @Nullable Player player, ItemStack stack, BlockState state) {
            CanvasData d = CanvasData.of(stack);
            if (d != null && !level.isClientSide && level.getBlockEntity(pos) instanceof CanvasBlockEntity be) {
                be.setData(d);
                if (be.awaiting() && player instanceof net.minecraft.server.level.ServerPlayer sp) Critique.queue(sp, (net.minecraft.server.level.ServerLevel) level, pos);
            }
            return super.updateCustomBlockEntityTag(pos, level, player, stack, state);
        }

        @Override
        public Component getName(ItemStack stack) {
            CanvasData d = CanvasData.of(stack);
            if (d != null && d.signed) return Component.literal("\u201C" + d.title + "\u201D");
            return super.getName(stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            CanvasData d = CanvasData.of(stack);
            if (d == null) {
                tip.add(Component.translatable("block.projectminecraft.blood_canvas.blank").withStyle(ChatFormatting.GRAY));
                tip.add(Component.translatable("block.projectminecraft.blood_canvas.sign").withStyle(ChatFormatting.DARK_GRAY));
                return;
            }
            if (!d.signed) {
                tip.add(Component.translatable("block.projectminecraft.blood_canvas.unsigned", d.painted()).withStyle(ChatFormatting.GRAY));
                return;
            }
            tip.add(Component.translatable("block.projectminecraft.blood_canvas.by", d.author).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            if (!d.judged) tip.add(Component.translatable("block.projectminecraft.blood_canvas.awaiting").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            else if (d.result != null) {
                int g = d.result.grade();
                tip.add(Component.translatable("block.projectminecraft.blood_canvas.grade",
                        Component.literal(Grading.GRADES[g]).withStyle(Grading.colour(g), ChatFormatting.BOLD)).withStyle(ChatFormatting.GRAY));
                tip.add(d.result.plagiarised()
                        ? Component.translatable("block.projectminecraft.blood_canvas.copy").withStyle(ChatFormatting.DARK_RED)
                        : Component.translatable("block.projectminecraft.blood_canvas.marks", d.result.coverage(), d.result.colours(),
                        d.result.structure(), d.result.rare(), d.result.total()).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    static Item.Properties itemProps() {
        return new Item.Properties().stacksTo(16);
    }
}
