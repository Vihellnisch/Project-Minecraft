package com.slop.projectminecraft.abno.toad;

import com.slop.projectminecraft.registry.ModItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * What the Blubbering Toad leaves behind (tools/gen_toad_items.py draws them) and its E.G.O, Cavernous Wailing, after Hong Lu's and
 * Sinclair's (tools/gen_toad_gear.py): the mace ({@link CavernousWailing}), the suit (crown, suit, leggings, boots) and the gift,
 * Melted Eyeball (one of its eyes, worn under yours). Their workings: {@link CavernousGear}.
 */
public final class ToadItems {
    private ToadItems() {
    }

    static DeferredItem<Item> material(String id, Rarity rarity, String lore) {
        return ModItems.ITEMS.register(id, () -> new Item(new Item.Properties().rarity(rarity)) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal(lore).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static final DeferredItem<Item> GLOOM_RESIN = material("gloom_resin", Rarity.COMMON, "Cold, blue, and it will not come off your fingers. It smells of tears.");
    public static final DeferredItem<Item> CRYSTAL_WART = material("crystal_wart", Rarity.UNCOMMON, "A blue crystal broken off its back. It hums when you hold it to your ear.");
    public static final DeferredItem<Item> VENOMOUS_SKIN = material("venomous_skin", Rarity.UNCOMMON, "A scrap of its hide: stone on the outside, wet on the inside.");
    /** The gift (its own drop; sitting with it gets you one too): worn under your eye, at the cheek. */
    public static final DeferredItem<Item> MELTED_EYEBALL = ModItems.ITEMS.register("melted_eyeball", () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)) {
        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand hand) {
            ItemStack stack = p.getItemInHand(hand);
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.slop.projectminecraft.abno.GiftSlots.insert(sp, stack);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("One of its eyes, soft and still weeping. It looks at you.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            tip.add(Component.literal("Gift (cheek). Worn under your eye, weeping.").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("A heavy blow on you: you steel yourself (Resistance, the blow lessened), and what struck you is weakened and slowed. 10 s.").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Your blows add a Tremor.").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Resonance (crown, suit, leggings, boots, the gift): Endless Croohoo: you croak; hostile things within 8").withStyle(ChatFormatting.AQUA));
            tip.add(Component.literal(" blocks get Mining Fatigue and move 15% slower. [B] Reverb: every Tremor within 10 bursts, and the croak").withStyle(ChatFormatting.AQUA));
            tip.add(Component.literal(" strikes them (true damage, more for each debuff), throws them up and stuns them 1.5 s. 30 s.").withStyle(ChatFormatting.AQUA));
        }
    });

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> SUIT_MATERIAL =
            com.slop.projectminecraft.abno.AbnoItems.MATERIALS.register("cavernous_wailing", () -> new net.minecraft.world.item.ArmorMaterial(
                    new java.util.EnumMap<>(java.util.Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 3, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 8,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 6, net.minecraft.world.item.ArmorItem.Type.BOOTS, 3, net.minecraft.world.item.ArmorItem.Type.BODY, 8)),
                    15, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE, () -> net.minecraft.world.item.crafting.Ingredient.of(VENOMOUS_SKIN.get()),
                    List.of(new net.minecraft.world.item.ArmorMaterial.Layer(com.slop.projectminecraft.ProjectMinecraft.id("cavernous_wailing"))), 2.0f, 0.1f));

    static Item.Properties egoProps() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC);
    }

    @SuppressWarnings("unchecked")
    static DeferredItem<Item> suit(String id, net.minecraft.world.item.ArmorItem.Type type) {
        return ModItems.ITEMS.register(id, () -> new net.minecraft.world.item.ArmorItem((net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial>) (Object) SUIT_MATERIAL, type,
                egoProps().durability(type.getDurability(33))) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal("\"It wept, and wept, and the cave filled.\"").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                tip.add(Component.literal("Each piece: -15% White, -10% Red, -8% Black; Pale untouched.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Tear Film (the suit): while something shields you (a Blubberbubble, absorption), blows hurt a quarter less.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Its little eyes and resin glow in the dark.").withStyle(ChatFormatting.BLUE));
                tip.add(Component.literal("Resonance (crown, suit, leggings, boots, the gift): Endless Croohoo: you croak; hostile things within 8").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal(" blocks get Mining Fatigue and move 15% slower. [B] Reverb: every Tremor within 10 bursts, and the croak").withStyle(ChatFormatting.AQUA));
                tip.add(Component.literal(" strikes them (true damage, more for each debuff), throws them up and stuns them 1.5 s. 30 s.").withStyle(ChatFormatting.AQUA));
            }
        });
    }

    public static final DeferredItem<Item> CROWN = suit("cavernous_wailing_crown", net.minecraft.world.item.ArmorItem.Type.HELMET);
    public static final DeferredItem<Item> SUIT = suit("cavernous_wailing_suit", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> LEGGINGS = suit("cavernous_wailing_leggings", net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<Item> BOOTS = suit("cavernous_wailing_boots", net.minecraft.world.item.ArmorItem.Type.BOOTS);
    public static final DeferredItem<CavernousWailing> MACE = ModItems.ITEMS.register("cavernous_wailing",
            () -> new CavernousWailing(egoProps().durability(1600).attributes(CavernousWailing.attributes())));

    public static final List<DeferredItem<? extends Item>> GEAR = List.of(MACE, CROWN, SUIT, LEGGINGS, BOOTS, MELTED_EYEBALL, GLOOM_RESIN, CRYSTAL_WART, VENOMOUS_SKIN);

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(CavernousGear.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(CroohooResonance.class);
    }
}
