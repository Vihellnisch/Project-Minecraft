package com.slop.projectminecraft.identity;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** The Identity items: the bus card, the LCB-PDA, the ID cards, and the IDs' bound weapons. */
public final class IdentityItems {
    private IdentityItems() {}

    /** As many lines as there are of it. */
    static void lines(List<Component> out, String key) {
        int n = 0;
        while (net.minecraft.locale.Language.getInstance().has(key + "." + n)) n++;
        lines(out, key, n);
    }

    static void lines(List<Component> out, String key, int n) {
        for (int i = 0; i < n; i++) out.add(Component.translatable(key + "." + i).withStyle(i == 0 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
    }

    /** Limbus Company's bus card (from Heathcliff, Faust's say-so): calls Mephistopheles to you, outdoors. */
    public static final class BusCard extends Item {
        public BusCard() {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack s = player.getItemInHand(hand);
            if (level.isClientSide) return InteractionResultHolder.success(s);
            if (BusCalls.call((ServerPlayer) player)) player.getCooldowns().addCooldown(this, BusCalls.CARD_COOLDOWN);
            return InteractionResultHolder.consume(s);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> out, TooltipFlag flag) {
            lines(out, "item.projectminecraft.bus_card.desc", 2);
        }
    }

    /** The LCB-PDA: where your Identities are kept. Use it for the ID wheel; sneak-use for the eyepatch editor. */
    /**
     * What fills a slot of yours while you're an ID (your own thing in it is put away): nothing to see, and nothing goes in
     * it, so what you pick up finds the empty slots and your things come back where they were. It never leaves that slot
     * (Identity.keepSlots takes it from anywhere else).
     */
    public static final class KeptSlot extends Item {
        public KeptSlot() {
            super(new Properties().stacksTo(1));
        }

        @Override
        public boolean overrideOtherStackedOnMe(ItemStack me, ItemStack other, net.minecraft.world.inventory.Slot slot,
                                                net.minecraft.world.inventory.ClickAction action, Player player, net.minecraft.world.entity.SlotAccess carried) {
            return true;
        }

        @Override
        public boolean overrideStackedOnOther(ItemStack me, net.minecraft.world.inventory.Slot slot, net.minecraft.world.inventory.ClickAction action, Player player) {
            return true;
        }

        @Override
        public boolean onDroppedByPlayer(ItemStack item, Player player) {
            return false;
        }
    }

    public static final class Pda extends Item {
        public Pda() {
            super(new Properties().stacksTo(1).rarity(Rarity.RARE));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack s = player.getItemInHand(hand);
            if (level.isClientSide) com.slop.projectminecraft.client.identity.IdentityClient.usePda(player.isShiftKeyDown());
            return InteractionResultHolder.success(s);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> out, TooltipFlag flag) {
            lines(out, "item.projectminecraft.lcb_pda.desc", 3);
        }
    }

    /** An Identity Card printed by the Mirror: use it to sync the ID into your PDA. */
    public static final class Card extends Item {
        final int id;

        public Card(int id) {
            super(new Properties().stacksTo(1).rarity(Rarity.EPIC));
            this.id = id;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack s = player.getItemInHand(hand);
            if (level.isClientSide) return InteractionResultHolder.success(s);
            return Identity.syncCard((ServerPlayer) player, s, id) ? InteractionResultHolder.consume(s) : InteractionResultHolder.fail(s);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> out, TooltipFlag flag) {
            lines(out, "item.projectminecraft." + Identity.IDS[id] + "_card.desc");
        }
    }

    /**
     * An Identity's weapon: only while you wear it (it comes and goes with the ID, can't be dropped, never lies on the
     * ground). Anyone else holding one (a stray left in a chest) sees it crumble.
     */
    public static final class Bound extends SwordItem {
        final int id;

        public Bound(int id, int damage, float speed) {
            super(Tiers.NETHERITE, new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()
                    .attributes(SwordItem.createAttributes(Tiers.NETHERITE, damage, speed)));
            this.id = id;
        }

        @Override
        public boolean isDamageable(ItemStack stack) {
            return false;
        }

        /** (No bundle, no shulker box.) */
        @Override
        public boolean canFitInsideContainerItems() {
            return false;
        }

        /** Right-click: Memorial Procession; sneaking: Requiem (in the saddle, Lament, Mourn, and Despair). */
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack s = player.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(s);
            if (!level.isClientSide && id == Identity.MIDDLE) MiddleKit.use((ServerPlayer) player, player.isShiftKeyDown());
            else if (!level.isClientSide && id == Identity.THUMB) ThumbKit.use((ServerPlayer) player, player.isShiftKeyDown());
            else if (!level.isClientSide && id == Identity.RING) RingKit.use((ServerPlayer) player, player.isShiftKeyDown());
            else if (!level.isClientSide && id == Identity.PINKY) PinkyKit.use((ServerPlayer) player, player.isShiftKeyDown());
            else if (!level.isClientSide && id == Identity.INDEX) IndexKit.use((ServerPlayer) player, player.isShiftKeyDown());
            else if (!level.isClientSide) WildHuntKit.useSword((ServerPlayer) player, player.isShiftKeyDown());
            return InteractionResultHolder.consume(s);
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity e, int slot, boolean selected) {
            if (!level.isClientSide && e instanceof Player p && Identity.active(p) != id) stack.setCount(0);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> out, TooltipFlag flag) {
            lines(out, getDescriptionId() + ".desc");
        }
    }
}
