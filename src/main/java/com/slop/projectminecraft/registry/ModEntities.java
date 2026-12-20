package com.slop.projectminecraft.registry;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.Roland;
import com.slop.projectminecraft.boss.RolandKin;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private ModEntities() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ProjectMinecraft.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Roland>> ROLAND = ENTITIES.register("roland",
            () -> EntityType.Builder.of(Roland::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(12).fireImmune().build("roland"));

    public static final DeferredHolder<EntityType<?>, EntityType<RolandKin>> ROLAND_KIN = ENTITIES.register("roland_kin",
            () -> EntityType.Builder.of(RolandKin::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(12).build("roland_kin"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.boss.Claw>> CLAW = ENTITIES.register("claw",
            () -> EntityType.Builder.of(com.slop.projectminecraft.boss.Claw::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(12).fireImmune().build("claw"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.boss.Vergilius>> VERGILIUS = ENTITIES.register("vergilius",
            () -> EntityType.Builder.of(com.slop.projectminecraft.boss.Vergilius::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(12).fireImmune().build("vergilius"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.boss.LimbusBus>> LIMBUS_BUS = ENTITIES.register("limbus_bus",
            () -> EntityType.Builder.<com.slop.projectminecraft.boss.LimbusBus>of(com.slop.projectminecraft.boss.LimbusBus::new, MobCategory.MISC).sized(3.2f, 4.0f)
                    .clientTrackingRange(16).updateInterval(1).noSave().noSummon().build("limbus_bus"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.wildhunt.HeathcliffNpc>> HEATHCLIFF = ENTITIES.register("heathcliff",
            () -> EntityType.Builder.of(com.slop.projectminecraft.wildhunt.HeathcliffNpc::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.62f)
                    .clientTrackingRange(12).build("heathcliff"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.wildhunt.ErlkingHeathcliff>> ERLKING_HEATHCLIFF = ENTITIES.register("erlking_heathcliff",
            () -> EntityType.Builder.of(com.slop.projectminecraft.wildhunt.ErlkingHeathcliff::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f)
                    .clientTrackingRange(12).updateInterval(1).fireImmune().build("erlking_heathcliff"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.wildhunt.WildHuntGhost>> WILD_HUNT_GHOST = ENTITIES.register("wild_hunt_ghost",
            () -> EntityType.Builder.of(com.slop.projectminecraft.wildhunt.WildHuntGhost::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f)
                    .clientTrackingRange(10).build("wild_hunt_ghost"));

    // the Middle (1.5)
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.middle.MiddleSibling>> MIDDLE_SIBLING = ENTITIES.register("middle_sibling",
            () -> EntityType.Builder.of(com.slop.projectminecraft.middle.MiddleSibling::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f)
                    .clientTrackingRange(10).build("middle_sibling"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.middle.Ricardo>> RICARDO = ENTITIES.register("ricardo",
            () -> EntityType.Builder.of(com.slop.projectminecraft.middle.Ricardo::new, MobCategory.MONSTER).sized(0.7f, 2.3f).eyeHeight(1.92f)
                    .clientTrackingRange(12).updateInterval(1).build("ricardo"));

    // the Thumb (1.5)
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.thumb.ThumbSoldato>> THUMB_SOLDATO = ENTITIES.register("thumb_soldato",
            () -> EntityType.Builder.of(com.slop.projectminecraft.thumb.ThumbSoldato::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f)
                    .clientTrackingRange(10).build("thumb_soldato"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.thumb.LeiHeng>> LEI_HENG = ENTITIES.register("lei_heng",
            () -> EntityType.Builder.of(com.slop.projectminecraft.thumb.LeiHeng::new, MobCategory.MONSTER).sized(0.72f, 2.34f).eyeHeight(1.95f)
                    .clientTrackingRange(12).updateInterval(1).build("lei_heng"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.wildhunt.WildHuntGhost>> REAVED_LAMENTER = ENTITIES.register("reaved_lamenter",
            () -> EntityType.Builder.of(com.slop.projectminecraft.wildhunt.WildHuntGhost::new, MobCategory.MONSTER).sized(2.4f, 3.4f).eyeHeight(2.6f)
                    .clientTrackingRange(10).build("reaved_lamenter"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.wildhunt.Dullahan>> DULLAHAN = ENTITIES.register("dullahan",
            () -> EntityType.Builder.of(com.slop.projectminecraft.wildhunt.Dullahan::new, MobCategory.MISC).sized(1.3f, 2.6f).eyeHeight(2.4f)
                    .clientTrackingRange(12).updateInterval(1).fireImmune().build("dullahan"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.Freischutz>> FREISCHUTZ = ENTITIES.register("freischutz",
            () -> EntityType.Builder.of(com.slop.projectminecraft.abno.Freischutz::new, MobCategory.MISC).sized(0.8f, 2.9f).eyeHeight(2.45f)
                    .clientTrackingRange(10).fireImmune().build("freischutz"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.Fluchschutze>> FLUCHSCHUTZE = ENTITIES.register("fluchschutze",
            () -> EntityType.Builder.of(com.slop.projectminecraft.abno.Fluchschutze::new, MobCategory.MONSTER).sized(0.8f, 2.85f).eyeHeight(2.45f)
                    .clientTrackingRange(12).fireImmune().build("fluchschutze"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.GCorpSoldier>> GCORP_SOLDIER = ENTITIES.register("gcorp_soldier",
            () -> EntityType.Builder.of(com.slop.projectminecraft.abno.GCorpSoldier::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.62f)
                    .clientTrackingRange(10).build("gcorp_soldier"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.siltcurrent.Siltcurrent>> SILTCURRENT = ENTITIES.register("siltcurrent",
            () -> EntityType.Builder.of(com.slop.projectminecraft.abno.siltcurrent.Siltcurrent::new, MobCategory.MISC).sized(8.0f, 8.0f).eyeHeight(5.0f)
                    .clientTrackingRange(12).build("siltcurrent"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.toad.BlubberingToad>> BLUBBERING_TOAD = ENTITIES.register("blubbering_toad",
            () -> EntityType.Builder.of(com.slop.projectminecraft.abno.toad.BlubberingToad::new, MobCategory.MISC).sized(5.0f, 4.2f).eyeHeight(3.2f)
                    .clientTrackingRange(12).build("blubbering_toad"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.siltcurrent.Flotsam>> SILT_FLOTSAM = ENTITIES.register("siltcurrent_flotsam",
            () -> EntityType.Builder.<com.slop.projectminecraft.abno.siltcurrent.Flotsam>of(com.slop.projectminecraft.abno.siltcurrent.Flotsam::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(1.8f, 1.4f).clientTrackingRange(10).build("siltcurrent_flotsam"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.siltcurrent.AnchorHook>> ANCHOR_HOOK = ENTITIES.register("anchor_hook",
            () -> EntityType.Builder.<com.slop.projectminecraft.abno.siltcurrent.AnchorHook>of(com.slop.projectminecraft.abno.siltcurrent.AnchorHook::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.7f, 0.7f).clientTrackingRange(8).updateInterval(1).build("anchor_hook"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.toad.WailingFx>> WAILING_FX = ENTITIES.register("wailing_fx",
            () -> EntityType.Builder.<com.slop.projectminecraft.abno.toad.WailingFx>of(com.slop.projectminecraft.abno.toad.WailingFx::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(8).updateInterval(1).noSave().build("wailing_fx"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.mountain.Remains>> REMAINS = ENTITIES.register("remains",
            () -> EntityType.Builder.<com.slop.projectminecraft.abno.mountain.Remains>of(com.slop.projectminecraft.abno.mountain.Remains::new, MobCategory.MISC).sized(0.9f, 0.35f)
                    .clientTrackingRange(8).build("remains"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.mountain.Mountain>> MOUNTAIN = ENTITIES.register("mountain",
            () -> EntityType.Builder.of(com.slop.projectminecraft.abno.mountain.Mountain::new, MobCategory.MISC).sized(2.8f, 3.6f).eyeHeight(2.7f)
                    .clientTrackingRange(10).build("mountain"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.scorched.ScorchedGirl>> SCORCHED_GIRL = ENTITIES.register("scorched_girl",
            () -> EntityType.Builder.of(com.slop.projectminecraft.abno.scorched.ScorchedGirl::new, MobCategory.MISC).sized(0.7f, 1.45f).eyeHeight(1.15f)
                    .clientTrackingRange(10).fireImmune().build("scorched_girl"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.onesin.OneSin>> ONE_SIN = ENTITIES.register("one_sin",
            () -> EntityType.Builder.of(com.slop.projectminecraft.abno.onesin.OneSin::new, MobCategory.MISC).sized(1.4f, 3.3f).eyeHeight(2.3f)
                    .clientTrackingRange(10).build("one_sin"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.slop.projectminecraft.abno.dreaming.DreamingCurrent>> DREAMING_CURRENT = ENTITIES.register("dreaming_current",
            () -> EntityType.Builder.of(com.slop.projectminecraft.abno.dreaming.DreamingCurrent::new, MobCategory.MISC).sized(2.4f, 4.9f).eyeHeight(3.9f)
                    .clientTrackingRange(10).build("dreaming_current"));

    static {
        for (String id : new String[]{"roland", "roland_kin"}) ENTITIES.addAlias(ResourceLocation.fromNamespaceAndPath("effectslop", id), ProjectMinecraft.id(id));
    }

    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ROLAND.get(), Roland.createAttributes().build());
        event.put(ROLAND_KIN.get(), RolandKin.createAttributes().build());
        event.put(CLAW.get(), com.slop.projectminecraft.boss.Claw.createAttributes().build());
        event.put(VERGILIUS.get(), com.slop.projectminecraft.boss.Vergilius.createAttributes().build());
        event.put(HEATHCLIFF.get(), com.slop.projectminecraft.wildhunt.HeathcliffNpc.createAttributes().build());
        event.put(ERLKING_HEATHCLIFF.get(), com.slop.projectminecraft.wildhunt.ErlkingHeathcliff.createAttributes().build());
        event.put(DULLAHAN.get(), com.slop.projectminecraft.wildhunt.Dullahan.createAttributes().build());
        event.put(WILD_HUNT_GHOST.get(), com.slop.projectminecraft.wildhunt.WildHuntGhost.createAttributes().build());
        event.put(REAVED_LAMENTER.get(), com.slop.projectminecraft.wildhunt.WildHuntGhost.createAttributes().build());
        event.put(MIDDLE_SIBLING.get(), com.slop.projectminecraft.middle.MiddleSibling.createAttributes().build());
        event.put(RICARDO.get(), com.slop.projectminecraft.middle.Ricardo.createAttributes().build());
        event.put(THUMB_SOLDATO.get(), com.slop.projectminecraft.thumb.ThumbSoldato.createAttributes().build());
        event.put(LEI_HENG.get(), com.slop.projectminecraft.thumb.LeiHeng.createAttributes().build());
        event.put(FREISCHUTZ.get(), com.slop.projectminecraft.abno.Freischutz.createAttributes().build());
        event.put(FLUCHSCHUTZE.get(), com.slop.projectminecraft.abno.Fluchschutze.createAttributes().build());
        event.put(GCORP_SOLDIER.get(), com.slop.projectminecraft.abno.GCorpSoldier.createAttributes().build());
        event.put(DREAMING_CURRENT.get(), com.slop.projectminecraft.abno.dreaming.DreamingCurrent.createAttributes().build());
        event.put(ONE_SIN.get(), com.slop.projectminecraft.abno.onesin.OneSin.createAttributes().build());
        event.put(SCORCHED_GIRL.get(), com.slop.projectminecraft.abno.scorched.ScorchedGirl.createAttributes().build());
        event.put(MOUNTAIN.get(), com.slop.projectminecraft.abno.mountain.Mountain.createAttributes().build());
        event.put(SILTCURRENT.get(), com.slop.projectminecraft.abno.siltcurrent.Siltcurrent.createAttributes().build());
        event.put(BLUBBERING_TOAD.get(), com.slop.projectminecraft.abno.toad.BlubberingToad.createAttributes().build());
    }
}
