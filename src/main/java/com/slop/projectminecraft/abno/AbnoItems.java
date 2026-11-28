package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModItems;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Der Freischütz's gear and materials (the rifle is the existing Magic Bullet item). */
public final class AbnoItems {
    private AbnoItems() {}

    public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, ProjectMinecraft.MODID);
    /** The Magic Bullet suit: diamond-level armour (its real strength is its damage rule, in the gear code). */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MAGIC_BULLET_SUIT_MATERIAL = MATERIALS.register("magic_bullet", () -> new ArmorMaterial(
            new EnumMap<>(java.util.Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3, ArmorItem.Type.BODY, 8)),
            12, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.EMPTY,
            List.of(new ArmorMaterial.Layer(ProjectMinecraft.id("magic_bullet"))), 2.0f, 0.0f));

    public static final DeferredItem<Item> MAGIC_BULLET_SUIT = ModItems.ITEMS.register("magic_bullet_suit",
            () -> new ArmorItem((Holder<ArmorMaterial>) MAGIC_BULLET_SUIT_MATERIAL, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).durability(ArmorItem.Type.CHESTPLATE.getDurability(37))));
    public static final DeferredItem<Item> DARKFLAME_PIPE = ModItems.ITEMS.register("darkflame_pipe",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)) {
                /** Using it: into the mouth slot. */
                @Override
                public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(net.minecraft.world.level.Level level,
                        net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand hand) {
                    net.minecraft.world.item.ItemStack stack = p.getItemInHand(hand);
                    if (MouthSlot.worn(p)) return net.minecraft.world.InteractionResultHolder.fail(stack);
                    if (p instanceof net.minecraft.server.level.ServerPlayer sp) MouthSlot.insert(sp, stack);
                    return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
                }
            });
    public static final DeferredItem<Item> MAGIC_BULLET_SHELL = ModItems.ITEMS.register("magic_bullet_shell",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> DARK_FLAME_EMBER = ModItems.ITEMS.register("dark_flame_ember",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    public static final List<DeferredItem<Item>> ALL = List.of(MAGIC_BULLET_SUIT, DARKFLAME_PIPE, MAGIC_BULLET_SHELL, DARK_FLAME_EMBER);

    /** Loads the class (its items register into ModItems.ITEMS) and registers the armour material. */
    public static void init(net.neoforged.bus.api.IEventBus modBus) {
        MATERIALS.register(modBus);
    }
}
