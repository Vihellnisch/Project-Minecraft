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

/** One he wrote and never delivered. Read at the loom, it calls him back; read anywhere else, it opens the way down to it. */
public class UnsentPrescript extends Item {
    public UnsentPrescript(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player who, InteractionHand hand) {
        ItemStack s = who.getItemInHand(hand);
        if (!(who instanceof ServerPlayer p)) return InteractionResultHolder.success(s);
        if (!Loom.in(level)) {
            Stairway.open(p);
            Members.sound(p, ModSounds.INDEX_PAGE.get(), 1f, 1f);
        } else if (Loom.call(p)) {
            s.consume(1, p);
            Members.sound(p, ModSounds.INDEX_PAGE.get(), 1f, 0.8f);
            p.displayClientMessage(Component.translatable("msg.projectminecraft.index.yan_called").withStyle(ChatFormatting.WHITE), true);
        } else p.displayClientMessage(Component.translatable("msg.projectminecraft.index.yan_here").withStyle(ChatFormatting.WHITE), true);
        p.getCooldowns().addCooldown(this, 40);
        return InteractionResultHolder.success(s);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.projectminecraft.unsent_prescript.tip").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.projectminecraft.unsent_prescript.tip2").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.projectminecraft.unsent_prescript.desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
