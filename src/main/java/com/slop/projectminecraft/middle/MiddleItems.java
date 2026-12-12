package com.slop.projectminecraft.middle;

import com.slop.projectminecraft.registry.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** The Middle's items that do something: the chain link (winds your chain), the ink (your tattoos), the Book of Vengeance. */
public final class MiddleItems {
    private MiddleItems() {}

    /**
     * Gold Chain Link: use with enough of them to wind the next stage of your chain round your arms (4, 6, 8, 10 links; past the
     * fourth only with the Identity); sneak and use to unwind the last stage (half its links back).
     */
    public static class ChainLink extends Item {
        public ChainLink(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (!(p instanceof ServerPlayer sp)) return InteractionResultHolder.success(s);
            int now = Middle.chains(sp);
            if (p.isShiftKeyDown()) {
                if (now == 0) return InteractionResultHolder.fail(s);
                Middle.setChains(sp, now - 1);
                ItemStack back = new ItemStack(ModItems.GOLD_CHAIN_LINK.get(), Middle.CHAIN_COSTS[now - 1] / 2);
                if (!p.getInventory().add(back)) p.drop(back, false);
                level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_CHAIN_BREAK.get(), SoundSource.PLAYERS, 0.7f, 1.25f);
                sp.displayClientMessage(Component.translatable("msg.projectminecraft.middle.chain.off", now - 1).withStyle(ChatFormatting.GOLD), true);
                return InteractionResultHolder.consume(s);
            }
            if (now >= Middle.maxChains(sp)) {
                sp.displayClientMessage(Component.translatable(now >= Middle.MAX_CHAINS ? "msg.projectminecraft.middle.chain.full"
                        : "msg.projectminecraft.middle.chain.alone").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(s);
            }
            int cost = Middle.CHAIN_COSTS[now];
            if (s.getCount() < cost && !p.isCreative()) {
                sp.displayClientMessage(Component.translatable("msg.projectminecraft.middle.chain.need", cost).withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(s);
            }
            if (!p.isCreative()) s.shrink(cost);
            Middle.setChains(sp, now + 1);
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_CHAIN_WRAP.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
            sp.displayClientMessage(Component.translatable("msg.projectminecraft.middle.chain.on", now + 1).withStyle(ChatFormatting.GOLD), true);
            return InteractionResultHolder.consume(s);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.projectminecraft.gold_chain_link.desc").withStyle(ChatFormatting.GRAY));
        }
    }

    /** A Stingray Portship hair salon coupon (his): wave it about and Ricardo comes for it, today, grudge or no grudge. */
    public static class Coupon extends Item {
        public Coupon(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (!(p instanceof ServerPlayer sp)) return InteractionResultHolder.success(s);
            if (!MiddleSpawns.arrive(sp, true)) {
                sp.displayClientMessage(Component.translatable("msg.projectminecraft.middle.coupon.nobody").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(s);
            }
            if (!p.isCreative()) s.shrink(1);
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_COUPON.get(), SoundSource.PLAYERS, 1f, 0.9f);
            sp.sendSystemMessage(Component.translatable("msg.projectminecraft.middle.coupon.call").withStyle(ChatFormatting.LIGHT_PURPLE));
            return InteractionResultHolder.consume(s);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.projectminecraft.hair_coupon.desc").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Enhancement Ink: opens your tattoo chart, where it buys the Middle's tattoos (1, 2 or 3 bottles, row by row). */
    public static class Ink extends Item {
        public Ink(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            if (level.isClientSide) com.slop.projectminecraft.client.middle.MiddleScreens.tattoos();
            return InteractionResultHolder.success(p.getItemInHand(hand));
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.projectminecraft.enhancement_ink.desc").withStyle(ChatFormatting.GRAY));
        }
    }

    /** The Book of Vengeance: carried, it writes down whoever wrongs you; opened, you read it, erase names, write some in. */
    public static class Book extends Item {
        public Book(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            if (level.isClientSide) com.slop.projectminecraft.client.middle.MiddleScreens.book(hand);
            level.playSound(p, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_BOOK.get(), SoundSource.PLAYERS, 1f, 1.0f);
            return InteractionResultHolder.success(p.getItemInHand(hand));
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            int n = VengeanceBook.entries(s).size();
            lines.add(Component.translatable("item.projectminecraft.book_of_vengeance.desc").withStyle(ChatFormatting.GRAY));
            if (n > 0) lines.add(Component.translatable("item.projectminecraft.book_of_vengeance.names", n).withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        @Override
        public boolean isFoil(ItemStack s) {
            return !VengeanceBook.entries(s).isEmpty();
        }
    }
}
