package com.slop.projectminecraft.registry;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.arsenal.ArsenalEvents;
import com.slop.projectminecraft.item.ArsenalItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ProjectMinecraft.MODID);

    public static final DeferredItem<Item> SOLEMN_LAMENT = ITEMS.register("solemn_lament", () -> new ArsenalItems.Ego(ArsenalEvents.SOLEMN, 20));
    public static final DeferredItem<Item> MAGIC_BULLET = ITEMS.register("magic_bullet", com.slop.projectminecraft.abno.MagicBulletRifle::new);
    public static final DeferredItem<Item> FOURTH_MATCH_FLAME = ITEMS.register("fourth_match_flame", () -> new ArsenalItems.Ego(ArsenalEvents.MATCH_FLAME, 20));
    public static final DeferredItem<Item> BLACK_SILENCE = ITEMS.register("black_silence", ArsenalItems.BlackSilence::new);
    public static final DeferredItem<Item> LIBRARY_INVITATION = ITEMS.register("library_invitation", com.slop.projectminecraft.item.LibraryInvitation::new);
    public static final DeferredItem<Item> BLACK_SILENCE_MASK = ITEMS.register("black_silence_mask", com.slop.projectminecraft.item.BlackSilenceMask::new);
    public static final DeferredItem<Item> ROLAND_SPAWN_EGG = ITEMS.register("roland_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.ROLAND, 0x111111, 0xD8D8D8, new Item.Properties()));

    // the Claw
    public static final DeferredItem<Item> BLACK_SILENCE_BOOK = ITEMS.register("black_silence_book", com.slop.projectminecraft.item.BlackSilenceBook::new);
    public static final DeferredItem<Item> CLAW_MASK = ITEMS.register("claw_mask", com.slop.projectminecraft.item.ClawItems.Mask::new);
    public static final DeferredItem<Item> BROKEN_CLAW = part("broken_claw", net.minecraft.world.item.Rarity.RARE);
    public static final DeferredItem<Item> BROKEN_SERUM_K = part("broken_serum_k", net.minecraft.world.item.Rarity.RARE);
    public static final DeferredItem<Item> BROKEN_SERUM_R = part("broken_serum_r", net.minecraft.world.item.Rarity.RARE);
    public static final DeferredItem<Item> BROKEN_SERUM_W = part("broken_serum_w", net.minecraft.world.item.Rarity.RARE);
    public static final DeferredItem<Item> CLAW_ARM = part("claw_arm", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> SERUM_K = part("serum_k", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> SERUM_R = part("serum_r", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> SERUM_W = part("serum_w", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> HANDMADE_CLAW = ITEMS.register("handmade_claw", com.slop.projectminecraft.item.ClawItems.HandmadeClaw::new);
    public static final DeferredItem<Item> CLAW_SPAWN_EGG = ITEMS.register("claw_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.CLAW, 0x1A1A1C, 0x3A6CFF, new Item.Properties()));

    // Vergilius
    public static final DeferredItem<Item> HITLIST = ITEMS.register("hitlist", com.slop.projectminecraft.item.Hitlist::new);
    public static final DeferredItem<Item> WHITE_HOT_GLADIUS = ITEMS.register("white_hot_gladius", com.slop.projectminecraft.item.WhiteHotGladius::new);
    public static final DeferredItem<Item> VERGILIUS_EYES = ITEMS.register("vergilius_eyes", com.slop.projectminecraft.item.VergiliusEyes::new);
    public static final DeferredItem<Item> VERGILIUS_SPAWN_EGG = ITEMS.register("vergilius_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.VERGILIUS, 0x2A2A2E, 0xC81C22, new Item.Properties()));

    // the Wild Hunt (1.4): Thread, for upties (Erlking Heathcliff's reward)
    public static final DeferredItem<Item> WILD_HUNT_THREAD = ITEMS.register("wild_hunt_thread",
            () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE)));

    // ---- the Middle (1.5): its chain links, the tattoo ink, Ricardo's hair coupons, the Book of Vengeance, its Thread
    public static final DeferredItem<Item> GOLD_CHAIN_LINK = ITEMS.register("gold_chain_link", () -> new com.slop.projectminecraft.middle.MiddleItems.ChainLink(new Item.Properties()));
    public static final DeferredItem<Item> ENHANCEMENT_INK = ITEMS.register("enhancement_ink",
            () -> new com.slop.projectminecraft.middle.MiddleItems.Ink(new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<Item> HAIR_COUPON = ITEMS.register("hair_coupon",
            () -> new com.slop.projectminecraft.middle.MiddleItems.Coupon(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<Item> BOOK_OF_VENGEANCE = ITEMS.register("book_of_vengeance",
            () -> new com.slop.projectminecraft.middle.MiddleItems.Book(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<Item> MIDDLE_THREAD = ITEMS.register("middle_thread",
            () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<Item> MIDDLE_SIBLING_SPAWN_EGG = ITEMS.register("middle_sibling_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.MIDDLE_SIBLING, 0x6A2A86, 0xE0AE3E, new Item.Properties()));
    public static final DeferredItem<Item> RICARDO_SPAWN_EGG = ITEMS.register("ricardo_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.RICARDO, 0xE8338A, 0x8A2FA8, new Item.Properties()));

    // ---- the Thumb (1.5): rank badges, the Soldato's rifle, Lei Heng's rounds, its Thread
    public static final DeferredItem<com.slop.projectminecraft.thumb.ThumbBadge> THUMB_BADGE_1 = ITEMS.register("thumb_badge_1", () -> new com.slop.projectminecraft.thumb.ThumbBadge(1, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<com.slop.projectminecraft.thumb.ThumbBadge> THUMB_BADGE_2 = ITEMS.register("thumb_badge_2", () -> new com.slop.projectminecraft.thumb.ThumbBadge(2, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<com.slop.projectminecraft.thumb.ThumbBadge> THUMB_BADGE_3 = ITEMS.register("thumb_badge_3", () -> new com.slop.projectminecraft.thumb.ThumbBadge(3, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<com.slop.projectminecraft.thumb.ThumbBadge> THUMB_BADGE_CAPO = ITEMS.register("thumb_badge_capo", () -> new com.slop.projectminecraft.thumb.ThumbBadge(4, new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<com.slop.projectminecraft.thumb.ThumbGear.SoldatoRifle> SOLDATO_RIFLE = ITEMS.register("soldato_rifle",
            () -> new com.slop.projectminecraft.thumb.ThumbGear.SoldatoRifle(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    public static final DeferredItem<Item> TIGERMARK_ROUND = ITEMS.register("tigermark_round", () -> new com.slop.projectminecraft.thumb.ThumbGear.TigermarkRound(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<Item> THUMB_THREAD = ITEMS.register("thumb_thread", () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<Item> THUMB_SOLDATO_SPAWN_EGG = ITEMS.register("thumb_soldato_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.THUMB_SOLDATO, 0x1D1A1F, 0x8A1D2E, new Item.Properties()));
    public static final DeferredItem<Item> LEI_HENG_SPAWN_EGG = ITEMS.register("lei_heng_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ModEntities.LEI_HENG, 0x8A1D2E, 0xE2B04A, new Item.Properties()));

    // ---- Identities (1.4): the bus card, the LCB-PDA, the ID cards, their bound weapons
    public static final DeferredItem<Item> BUS_CARD = ITEMS.register("bus_card", com.slop.projectminecraft.identity.IdentityItems.BusCard::new);
    public static final DeferredItem<Item> LCB_PDA = ITEMS.register("lcb_pda", com.slop.projectminecraft.identity.IdentityItems.Pda::new);
    public static final DeferredItem<Item> KEPT_SLOT = ITEMS.register("kept_slot", com.slop.projectminecraft.identity.IdentityItems.KeptSlot::new);
    public static final DeferredItem<Item> WILD_HUNT_CARD = ITEMS.register("wild_hunt_card",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Card(com.slop.projectminecraft.identity.Identity.WILD_HUNT));
    public static final DeferredItem<Item> WILD_HUNT_GREATSWORD = ITEMS.register("wild_hunt_greatsword",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Bound(com.slop.projectminecraft.identity.Identity.WILD_HUNT, 5, -3.0f));
    public static final DeferredItem<Item> MIDDLE_CARD = ITEMS.register("middle_card",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Card(com.slop.projectminecraft.identity.Identity.MIDDLE));
    public static final DeferredItem<Item> MIDDLE_KNUCKLES = ITEMS.register("middle_knuckles",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Bound(com.slop.projectminecraft.identity.Identity.MIDDLE, 3, -1.0f));
    public static final DeferredItem<Item> THUMB_CARD = ITEMS.register("thumb_card",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Card(com.slop.projectminecraft.identity.Identity.THUMB));
    public static final DeferredItem<Item> TIANTUI_BLADE = ITEMS.register("tiantui_blade",
            () -> new com.slop.projectminecraft.identity.IdentityItems.Bound(com.slop.projectminecraft.identity.Identity.THUMB, 5, -2.6f));

    private static DeferredItem<Item> part(String id, net.minecraft.world.item.Rarity rarity) {
        return ITEMS.register(id, () -> new com.slop.projectminecraft.item.ClawItems.Part(id, rarity));
    }

    static {
        // these lived in Random Slop (effectslop) before Project Minecraft: keep them in old worlds
        for (String id : new String[]{"solemn_lament", "magic_bullet", "fourth_match_flame", "black_silence", "library_invitation", "black_silence_mask", "roland_spawn_egg"}) {
            ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath("effectslop", id), ProjectMinecraft.id(id));
        }
    }
}
