package com.slop.projectminecraft.abno.dreaming;

import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * The Dreaming Current's items: the candy (six flavours, sugar and a dye; a quick sweet bite, and what he is given during
 * Attachment work; grape is his favourite), what he leaves (Candy Wrappers, Dream Bubbles, Bent Needles: the stuff of his
 * E.G.O at the Extraction machine), and his E.G.O, Ecstasy, as LobCorp has it: the weapon (his own head as a hand cannon that
 * spits candy bubbles), the suit (a child's costume in his colours, needle marks on a sleeve) and the gift (a rainbow bubble at
 * the mouth).
 */
public final class DreamingItems {
    private DreamingItems() {
    }

    /** A wrapped candy of one flavour. */
    public static class Candy extends Item {
        public final String flavour;
        final String lore;

        Candy(String flavour, String lore) {
            super(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.2f).fast().alwaysEdible().build()));
            this.flavour = flavour;
            this.lore = lore;
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal(lore).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            tip.add(Component.literal("Hold it when you start Attachment work on The Dreaming Current.").withStyle(ChatFormatting.GRAY));
        }
    }

    static DeferredItem<Candy> candy(String flavour, String lore) {
        return ModItems.ITEMS.register(flavour + "_candy", () -> new Candy(flavour, lore));
    }

    public static final DeferredItem<Candy> GRAPE = candy("grape", "Today's treat is grape. It's his favourite.");
    public static final DeferredItem<Candy> STRAWBERRY = candy("strawberry", "Sweet, and a little sour at the end.");
    public static final DeferredItem<Candy> LEMON = candy("lemon", "It makes your eyes water first.");
    public static final DeferredItem<Candy> LIME = candy("lime", "Green, like the sea near the shore.");
    public static final DeferredItem<Candy> BLUEBERRY = candy("blueberry", "The colour of deep water.");
    public static final DeferredItem<Candy> RAINBOW = candy("rainbow", "Every colour at once. The ocean is inside.");

    public static final List<DeferredItem<Candy>> CANDY = List.of(GRAPE, STRAWBERRY, LEMON, LIME, BLUEBERRY, RAINBOW);

    /** A material with a line of lore under its name. */
    static DeferredItem<Item> material(String id, net.minecraft.world.item.Rarity rarity, String lore) {
        return ModItems.ITEMS.register(id, () -> new Item(new Item.Properties().rarity(rarity)) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal(lore).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static final DeferredItem<Item> WRAPPER = material("candy_wrapper", net.minecraft.world.item.Rarity.UNCOMMON, "Saved, smoothed flat, every colour of it.");
    public static final DeferredItem<Item> DREAM_BUBBLE = material("dream_bubble", net.minecraft.world.item.Rarity.RARE, "A bubble that won't burst. There's a tiny ocean inside.");
    public static final DeferredItem<Item> NEEDLE = material("bent_needle", net.minecraft.world.item.Rarity.UNCOMMON, "Bent from too many times.");

    // ---- Ecstasy (his E.G.O)
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> SUIT_MATERIAL =
            com.slop.projectminecraft.abno.AbnoItems.MATERIALS.register("ecstasy", () -> new net.minecraft.world.item.ArmorMaterial(
                    new java.util.EnumMap<>(java.util.Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 2, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 7,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 5, net.minecraft.world.item.ArmorItem.Type.BOOTS, 2, net.minecraft.world.item.ArmorItem.Type.BODY, 7)),
                    15, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, () -> net.minecraft.world.item.crafting.Ingredient.of(DREAM_BUBBLE.get()),
                    List.of(new net.minecraft.world.item.ArmorMaterial.Layer(com.slop.projectminecraft.ProjectMinecraft.id("ecstasy"))), 1.0f, 0.0f));

    static Item.Properties epic() {
        return new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC);
    }

    @SuppressWarnings("unchecked")
    static DeferredItem<Item> suit(String id, net.minecraft.world.item.ArmorItem.Type type) {
        return ModItems.ITEMS.register(id, () -> new net.minecraft.world.item.ArmorItem((net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial>) (Object) SUIT_MATERIAL, type,
                epic().durability(type.getDurability(30))) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal("A colourful pattern, like a child's costume. A sleeve has sparse needle marks.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                tip.add(Component.literal("Each piece: -10% Red, White and Black damage; +25% Pale.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Seeing the Ocean (suit and trousers): a blow that would leave you under 30% health makes it dream, once every 2 minutes: 5 s of half damage and bubbles that bend toward what's ahead; then a short crash.").withStyle(ChatFormatting.LIGHT_PURPLE));
                tip.add(Component.literal("Resonance: with Ecstasy in hand and the gift worn.").withStyle(ChatFormatting.AQUA));
            }
        });
    }

    public static final DeferredItem<Item> COAT = suit("ecstasy_coat", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> TROUSERS = suit("ecstasy_trousers", net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<EcstasyWeapon> WEAPON = ModItems.ITEMS.register("ecstasy", () -> new EcstasyWeapon(epic()));
    public static final DeferredItem<Item> GIFT = ModItems.ITEMS.register("ecstasy_gift", () -> new Item(epic()) {
        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand hand) {
            ItemStack stack = p.getItemInHand(hand);
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.slop.projectminecraft.abno.GiftSlots.insert(sp, stack);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Gift (mouth). A rainbow bubble that never bursts.").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("Worn: immune to Nausea; slowly restores saturation.").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Resonance: with Ecstasy in hand and the suit and trousers on.").withStyle(ChatFormatting.AQUA));
        }
    });

    public static final List<DeferredItem<? extends Item>> GEAR = List.of(WEAPON, COAT, TROUSERS, GIFT, WRAPPER, DREAM_BUBBLE, NEEDLE);

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(DreamingGear::onIncomingDamage);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(DreamingGear::onDamage);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(DreamingGear::onPlayerTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EcstasyShots::onLevelTick);
    }
}
