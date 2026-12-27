package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** The Index: the Proselytes, the Proxies, the Weaver, Yan, and the blindfold that makes you one of them. */
public final class Index {
    private Index() {}

    public static final DeferredHolder<EntityType<?>, EntityType<Proselyte>> PROSELYTE = ModEntities.ENTITIES.register("index_proselyte",
            () -> EntityType.Builder.of(Proselyte::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build("index_proselyte"));
    public static final DeferredHolder<EntityType<?>, EntityType<Proxy>> ESTHER = proxy("esther", 0.6f, 1.95f, 1.62f);
    public static final DeferredHolder<EntityType<?>, EntityType<Proxy>> HUBERT = proxy("hubert", 0.6f, 1.95f, 1.62f);
    public static final DeferredHolder<EntityType<?>, EntityType<Proxy>> GLORIA = proxy("gloria", 1.3f, 2.95f, 2.3f);
    public static final DeferredHolder<EntityType<?>, EntityType<Moirai>> MOIRAI = ModEntities.ENTITIES.register("moirai",
            () -> EntityType.Builder.of(Moirai::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build("moirai"));
    public static final DeferredHolder<EntityType<?>, EntityType<Yan>> YAN = ModEntities.ENTITIES.register("yan",
            () -> EntityType.Builder.of(Yan::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(12).fireImmune().build("yan"));
    public static final DeferredHolder<EntityType<?>, EntityType<YanDistorted>> YAN_DISTORTED = ModEntities.ENTITIES.register("yan_distorted",
            () -> EntityType.Builder.of(YanDistorted::new, MobCategory.MONSTER).sized(1.3f, 3.9f).eyeHeight(3.1f).clientTrackingRange(12).fireImmune().build("yan_distorted"));
    public static final DeferredHolder<EntityType<?>, EntityType<YanHand>> YAN_HAND = ModEntities.ENTITIES.register("yan_hand",
            () -> EntityType.Builder.of(YanHand::new, MobCategory.MONSTER).sized(3.0f, 3.0f).eyeHeight(1.6f).clientTrackingRange(12).updateInterval(1).fireImmune().build("yan_hand"));

    public static final DeferredHolder<EntityType<?>, EntityType<NailedSlip>> NAILED_SLIP = ModEntities.ENTITIES.register("index_nailed_slip",
            () -> EntityType.Builder.<NailedSlip>of(NailedSlip::new, MobCategory.MISC).sized(0.5f, 0.7f).clientTrackingRange(8).updateInterval(20).fireImmune().build("index_nailed_slip"));

    public static final DeferredItem<Item> BLINDFOLD = ModItems.ITEMS.register("index_blindfold", () -> new Blindfold(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** What Prescripts come on. */
    public static final DeferredItem<Item> SLIP = ModItems.ITEMS.register("index_slip", () -> new Slip(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<EntityType<?>, EntityType<LoomWorks>> LOOM_WORKS = ModEntities.ENTITIES.register("index_loom",
            () -> EntityType.Builder.<LoomWorks>of(LoomWorks::new, MobCategory.MISC).sized(1, 1).clientTrackingRange(12).updateInterval(40).fireImmune().noSave().build("index_loom"));

    /** What Yan leaves behind him. */
    public static final DeferredItem<Item> LOCKED_GREATSWORD = ModItems.ITEMS.register("locked_greatsword", () -> new com.slop.projectminecraft.identity.IdentityItems.Bound(com.slop.projectminecraft.identity.Identity.INDEX, 5, -2.4f)),
            INDEX_THREAD = ModItems.ITEMS.register("index_thread", () -> new com.slop.projectminecraft.finger.Fingers.FingerThread("index_thread")),
            INDEX_CARD = ModItems.ITEMS.register("index_card", () -> new com.slop.projectminecraft.identity.IdentityItems.Card(com.slop.projectminecraft.identity.Identity.INDEX)),
            FORGERS_STAMP = ModItems.ITEMS.register("forgers_stamp", () -> new ForgerStamp(new Item.Properties().stacksTo(1).rarity(Rarity.RARE))),
            UNSENT_PRESCRIPT = ModItems.ITEMS.register("unsent_prescript", () -> new UnsentPrescript(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    static DeferredHolder<EntityType<?>, EntityType<Proxy>> proxy(String who, float w, float h, float eye) {
        return ModEntities.ENTITIES.register("index_" + who, () -> EntityType.Builder.<Proxy>of((t, l) -> new Proxy(t, l, who), MobCategory.MONSTER)
                .sized(w, h).eyeHeight(eye).clientTrackingRange(12).build("index_" + who));
    }

    static AttributeSupplier stats(double health, double speed, double armor, double damage) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ARMOR, armor)
                .add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.0).build();
    }

    public static void init(IEventBus modBus) {
        IndexData.init();
        IndexEffects.EFFECTS.register(modBus);
        modBus.addListener(IndexNet::register);
        NeoForge.EVENT_BUS.register(PrescriptTracker.class);
        NeoForge.EVENT_BUS.register(Members.class);
        NeoForge.EVENT_BUS.register(Loom.class);
        NeoForge.EVENT_BUS.register(IndexEffects.class);
        NeoForge.EVENT_BUS.addListener(Stairway::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Blades::onLevelTick);
        NeoForge.EVENT_BUS.addListener(IndexSpawns::onLevelTick);
        NeoForge.EVENT_BUS.addListener(HuntDirector::onLevelTick);
        NeoForge.EVENT_BUS.addListener(HuntDirector::onDeath);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(PROSELYTE.get(), stats(30, 0.3, 4, 5));
            e.put(ESTHER.get(), stats(160, 0.36, 8, 9));
            e.put(HUBERT.get(), stats(200, 0.32, 10, 11));
            e.put(GLORIA.get(), stats(220, 0.28, 12, 8));
            e.put(MOIRAI.get(), stats(100, 0.25, 0, 1));
            e.put(YAN.get(), stats(300, 0.3, 10, 10));
            e.put(YAN_DISTORTED.get(), stats(500, 0.3, 6, 12));
            e.put(YAN_HAND.get(), stats(YanHand.WHOLE, 0.4, 6, 12));
        });
    }
}
