package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.EnumMap;
import java.util.List;

/**
 * Der Fluchschütze's drops and his E.G.O, made in the Extraction machine from them:
 * <ul>
 * <li>from him: Spent Fell Cartridges, Scorched Uniform Scraps, Crimson Flame Wisps, a Torn Memory; from his soldiers (only
 * if you killed them): G Corp. Dog Tags; and one or both of his trinkets, the Pendant of Nostalgia and the Torn Bandolier
 * (gifts, worn in the gift slots, {@link GiftSlots});</li>
 * <li>his E.G.O: the Fell Bullet rifle ({@link FellBulletRifle}) and the Fell Bullet suit (the flame head and the coat with
 * its torn cape; the rules are in {@link FellGear}).</li>
 * </ul>
 */
public final class FellItems {
    private FellItems() {}

    /** The Fell Bullet suit: diamond-level armour (its rules are in FellGear: less from bullets and blasts). */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SUIT_MATERIAL = AbnoItems.MATERIALS.register("fell_bullet", () -> new ArmorMaterial(
            new EnumMap<>(java.util.Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3, ArmorItem.Type.BODY, 8)),
            12, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.EMPTY,
            List.of(new ArmorMaterial.Layer(ProjectMinecraft.id("fell_bullet"))), 2.0f, 0.0f));

    static Item.Properties epic() {
        return new Item.Properties().stacksTo(1).rarity(Rarity.EPIC);
    }

    /** A material with a line of lore under its name. */
    static DeferredItem<Item> material(String id, Rarity rarity, String lore) {
        return ModItems.ITEMS.register(id, () -> new Item(new Item.Properties().rarity(rarity)) {
            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal(lore).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static final DeferredItem<Item> CARTRIDGE = material("spent_fell_cartridge", Rarity.UNCOMMON, "Still warm. It found someone.");
    public static final DeferredItem<Item> UNIFORM_SCRAP = material("scorched_uniform_scrap", Rarity.UNCOMMON, "Khaki, burnt at the edges, smelling of smoke.");
    public static final DeferredItem<Item> FLAME_WISP = material("crimson_flame_wisp", Rarity.RARE, "A tongue of his fire that won't go out.");
    public static final DeferredItem<Item> TORN_MEMORY = material("torn_memory", Rarity.EPIC, "A face you almost remember.");
    public static final DeferredItem<Item> DOG_TAG = material("gcorp_dog_tag", Rarity.UNCOMMON, "A name, worn off. Summoned to be killed.");

    /** A trinket: a gift, worn in a gift slot (use it, or click a slot with it). */
    static DeferredItem<Item> trinket(String id, String effect, String lore) {
        return ModItems.ITEMS.register(id, () -> new Item(epic()) {
            @Override
            public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
                ItemStack stack = p.getItemInHand(hand);
                if (p instanceof ServerPlayer sp) GiftSlots.insert(sp, stack);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }

            @Override
            public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
                tip.add(Component.literal("Gift: " + effect).withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal(lore).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static final DeferredItem<Item> PENDANT = trinket("pendant_of_nostalgia",
            "+10% crit chance for the first 10 s of a fight", "He wouldn't open it. You might.");
    public static final DeferredItem<Item> BANDOLIER = trinket("torn_bandolier",
            "+1 rifle damage; an empty magazine refills itself (once per 30 s)", "Seven loops. One is always empty.");

    public static final DeferredItem<Item> FELL_BULLET = ModItems.ITEMS.register("fell_bullet", FellBulletRifle::new);
    public static final DeferredItem<Item> HELMET = ModItems.ITEMS.register("fell_bullet_helmet",
            () -> new ArmorItem((Holder<ArmorMaterial>) SUIT_MATERIAL, ArmorItem.Type.HELMET, epic().durability(ArmorItem.Type.HELMET.getDurability(37))));
    public static final DeferredItem<Item> COAT = ModItems.ITEMS.register("fell_bullet_coat",
            () -> new ArmorItem((Holder<ArmorMaterial>) SUIT_MATERIAL, ArmorItem.Type.CHESTPLATE, epic().durability(ArmorItem.Type.CHESTPLATE.getDurability(37))));

    public static final List<DeferredItem<Item>> ALL = List.of(FELL_BULLET, HELMET, COAT, PENDANT, BANDOLIER, CARTRIDGE, UNIFORM_SCRAP, FLAME_WISP, TORN_MEMORY, DOG_TAG);

    /** Loads the class (its items register into ModItems.ITEMS, its material into AbnoItems.MATERIALS). */
    public static void init() {}
}
