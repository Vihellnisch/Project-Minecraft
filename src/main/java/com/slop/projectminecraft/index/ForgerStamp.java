package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Yan's own seal, not quite the Index's: an easy Prescript whenever they like, for the usual Grace. The City keeps count ({@link Karma}). */
public class ForgerStamp extends Item {
    public ForgerStamp(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player who, InteractionHand hand) {
        ItemStack s = who.getItemInHand(hand);
        if (who instanceof ServerPlayer p && Choices.may(p)) {
            Choices.offer(p, true);
            Members.sound(p, ModSounds.INDEX_WRITE.get(), 1f, 1f);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.projectminecraft.forgers_stamp.tip").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.projectminecraft.forgers_stamp.needs").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.projectminecraft.forgers_stamp.tip2", Choices.FORGERY).withStyle(ChatFormatting.DARK_AQUA));
        tip.add(Component.translatable("item.projectminecraft.forgers_stamp.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
