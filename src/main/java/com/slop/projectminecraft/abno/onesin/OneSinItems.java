package com.slop.projectminecraft.abno.onesin;

import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * One Sin's items: what working with him earns (Spoken Sins, Thorns of the Crown) and his E.G.O, Penitence, as LobCorp and
 * Limbus have it: the mace (the cross and skull on a long haft), the suit (grey coat, dark red panels, navy sleeves) and the
 * gift (the Crown of Thorns, worn on the head). His display figure is in {@link OneSinBlocks}.
 */
public final class OneSinItems {
    private OneSinItems() {
    }

    static DeferredItem<Item> material(String id, Rarity rarity, String lore) {
        return ModItems.ITEMS.register(id, () -> new Item(new Item.Properties().rarity(rarity)) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal(lore).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static final DeferredItem<Item> SPOKEN_SIN = material("spoken_sin", Rarity.UNCOMMON, "A confession, folded small. It feels lighter than when it was written.");
    public static final DeferredItem<Item> THORN = material("crown_thorn", Rarity.RARE, "A thorn from his crown. It casts blame.");

    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> SUIT_MATERIAL =
            com.slop.projectminecraft.abno.AbnoItems.MATERIALS.register("penitence", () -> new net.minecraft.world.item.ArmorMaterial(
                    new java.util.EnumMap<>(java.util.Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 2, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 6,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 5, net.minecraft.world.item.ArmorItem.Type.BOOTS, 2, net.minecraft.world.item.ArmorItem.Type.BODY, 6)),
                    15, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, () -> net.minecraft.world.item.crafting.Ingredient.of(SPOKEN_SIN.get()),
                    List.of(new net.minecraft.world.item.ArmorMaterial.Layer(com.slop.projectminecraft.ProjectMinecraft.id("penitence"))), 0.5f, 0.0f));

    static Item.Properties egoProps() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC);
    }

    @SuppressWarnings("unchecked")
    static DeferredItem<Item> suit(String id, net.minecraft.world.item.ArmorItem.Type type) {
        return ModItems.ITEMS.register(id, () -> new net.minecraft.world.item.ArmorItem((net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial>) (Object) SUIT_MATERIAL, type,
                egoProps().durability(type.getDurability(25))) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal("Results varied depending on the observer.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                tip.add(Component.literal("Each piece: -5% Red and Black, -10% White; +50% Pale.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("Wearing the coat: 5% chance to heal 2 hearts when hit by Red or Black damage.").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    public static final DeferredItem<Item> COAT = suit("penitence_coat", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> TROUSERS = suit("penitence_trousers", net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<PenitenceMace> MACE = ModItems.ITEMS.register("penitence", () -> new PenitenceMace(egoProps().attributes(PenitenceMace.attributes())));
    public static final DeferredItem<Item> CROWN = ModItems.ITEMS.register("penitence_gift", () -> new Item(egoProps()) {
        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, Player p, net.minecraft.world.InteractionHand hand) {
            ItemStack stack = p.getItemInHand(hand);
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) com.slop.projectminecraft.abno.GiftSlots.insert(sp, stack);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Gift (head). The Crown of Thorns.").withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(Component.literal("Worn: slowly heals; +10% work success with One Sin and Hundreds of Good Deeds.").withStyle(ChatFormatting.GRAY));
        }
    });

    public static final List<DeferredItem<? extends Item>> GEAR = List.of(MACE, COAT, TROUSERS, CROWN, SPOKEN_SIN, THORN);

    /** Whether this player wears his gift, the Crown of Thorns (+10% success working with him). */
    public static boolean wearsCrown(Player p) {
        return com.slop.projectminecraft.abno.GiftSlots.has(p, CROWN.get());
    }

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OneSinGear::onIncomingDamage);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OneSinGear::onPlayerTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(OneSinGear::onLevelTick);
    }
}
