package com.slop.projectminecraft.thumb;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A Thumb Badge: carried anywhere in your inventory (or worn in a Curios charm slot), your best one is your rank in the Thumb's
 * eyes ({@link Respect#rank}).
 */
public class ThumbBadge extends Item {
    public final int rank;

    public ThumbBadge(int rank, Properties props) {
        super(props);
        this.rank = rank;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        com.slop.projectminecraft.finger.Fingers.how(lines, "thumb_badge.rank", rank);
        com.slop.projectminecraft.finger.Fingers.how(lines, "thumb_badge.how");
        com.slop.projectminecraft.finger.Fingers.note(lines, "thumb_badge.but", Respect.MAX);
        lines.add(Component.translatable("item.projectminecraft.thumb_badge.bonus", 4 * rank).withStyle(ChatFormatting.GOLD));
    }
}
