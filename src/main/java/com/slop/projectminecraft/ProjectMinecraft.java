package com.slop.projectminecraft;

import com.mojang.logging.LogUtils;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.registry.ModLoot;
import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.registry.ModTabs;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(ProjectMinecraft.MODID)
public class ProjectMinecraft {
    public static final String MODID = "projectminecraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ProjectMinecraft(IEventBus modBus, ModContainer container) {
        ModSounds.SOUNDS.register(modBus);
        com.slop.projectminecraft.ruins.LCorpBlocks.BLOCKS.register(modBus);
        com.slop.projectminecraft.abno.AbnoBlockEntities.TYPES.register(modBus);
        com.slop.projectminecraft.abno.AbnoItems.init(modBus);
        com.slop.projectminecraft.abno.FellItems.init();
        com.slop.projectminecraft.abno.dreaming.DreamingItems.init();
        com.slop.projectminecraft.abno.dreaming.DreamingBlocks.init();
        com.slop.projectminecraft.abno.onesin.OneSinItems.init();
        com.slop.projectminecraft.abno.onesin.OneSinBlocks.init();
        com.slop.projectminecraft.abno.scorched.ScorchedItems.init();
        com.slop.projectminecraft.thumb.ThumbGear.init();
        com.slop.projectminecraft.ring.Ring.init(modBus);
        com.slop.projectminecraft.pinky.Pinky.init(modBus);
        com.slop.projectminecraft.index.Index.init(modBus);
        com.slop.projectminecraft.abno.mountain.MountainItems.init();
        com.slop.projectminecraft.abno.siltcurrent.SiltItems.init();
        com.slop.projectminecraft.abno.toad.ToadItems.init();
        com.slop.projectminecraft.abno.tools.OldFaith.init();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.slop.projectminecraft.abno.ServerReset::onStopped);
        com.slop.projectminecraft.abno.tools.BackwardClock.init();
        NeoForge.EVENT_BUS.addListener(com.slop.projectminecraft.abno.mountain.MountainProfile::onDeath);
        NeoForge.EVENT_BUS.addListener(com.slop.projectminecraft.abno.mountain.MountainProfile::onSpawn);
        com.slop.projectminecraft.abno.FellGear.init();
        com.slop.projectminecraft.abno.GiftSlots.init();
        ModItems.ITEMS.register(modBus);
        com.slop.projectminecraft.ruins.LCorpRuins.TYPES.register(modBus);
        com.slop.projectminecraft.ruins.LCorpRuins.PIECES.register(modBus);
        com.slop.projectminecraft.warzone.WarzoneBlocks.BLOCKS.register(modBus);
        com.slop.projectminecraft.warzone.WarzoneBlocks.BLOCK_ENTITIES.register(modBus);
        com.slop.projectminecraft.warzone.SmokeWarFront.TYPES.register(modBus);
        com.slop.projectminecraft.warzone.SmokeWarFront.PIECES.register(modBus);
        com.slop.projectminecraft.siltcurrent.SiltBlocks.BLOCKS.register(modBus);
        com.slop.projectminecraft.siltcurrent.SiltBlocks.BLOCK_ENTITIES.register(modBus);
        com.slop.projectminecraft.abno.siltcurrent.SiltEffects.EFFECTS.register(modBus);
        com.slop.projectminecraft.abno.toad.ToadEffects.EFFECTS.register(modBus);
        com.slop.projectminecraft.siltcurrent.SiltReef.TYPES.register(modBus);
        com.slop.projectminecraft.siltcurrent.SiltReef.PIECES.register(modBus);
        com.slop.projectminecraft.toad.ToadBlocks.BLOCKS.register(modBus);
        com.slop.projectminecraft.toad.ToadBlocks.BLOCK_ENTITIES.register(modBus);
        com.slop.projectminecraft.toad.ToadCave.TYPES.register(modBus);
        com.slop.projectminecraft.toad.ToadCave.PIECES.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        com.slop.projectminecraft.registry.ModParticles.PARTICLES.register(modBus);
        com.slop.projectminecraft.abno.DarkFlame.EFFECTS.register(modBus);
        com.slop.projectminecraft.wildhunt.WildHunt.EFFECTS.register(modBus);
        com.slop.projectminecraft.boss.BossFight.EFFECTS.register(modBus);
        com.slop.projectminecraft.thumb.ThumbEffects.EFFECTS.register(modBus);
        com.slop.projectminecraft.ring.RingEffects.EFFECTS.register(modBus);
        com.slop.projectminecraft.ruins.Intoxication.EFFECTS.register(modBus);
        ModLoot.MODIFIERS.register(modBus);
        ModTabs.TABS.register(modBus);
        com.slop.projectminecraft.arsenal.EyeSlot.ATTACHMENTS.register(modBus);
        com.slop.projectminecraft.identity.Identity.ATTACHMENTS.register(modBus);
        com.slop.projectminecraft.middle.Middle.ATTACHMENTS.register(modBus);
        com.slop.projectminecraft.thumb.Respect.ATTACHMENTS.register(modBus);
        com.slop.projectminecraft.middle.MiddleBlocks.BLOCKS.register(modBus);
        com.slop.projectminecraft.abno.MouthSlot.ATTACHMENTS.register(modBus);
        modBus.addListener(ModEntities::onAttributes);
        modBus.addListener(Network::register);
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) -> {
            if (com.slop.projectminecraft.arsenal.Gloves.CURIOS) e.enqueueWork(() -> com.slop.projectminecraft.compat.CuriosCompat.setup());
        });

        container.registerConfig(ModConfig.Type.COMMON, Config.COMMON_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);

        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.apocalypse.ApocalypseServer.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.apocalypse.Destruction.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.apocalypse.Stasis.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.arsenal.ArsenalServer.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.boss.LibraryArena.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.boss.RolandMoves.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.item.BlackSilenceMask.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.boss.ClawMoves.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.warp.ClawWarp.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.arsenal.ClawServer.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.quest.HitlistTrail.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.arsenal.EyeSlot.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.Identity.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.middle.Middle.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.middle.Grudge.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.middle.MiddlePowers.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.middle.MiddleSpawns.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.thumb.Respect.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.thumb.ThumbSpawns.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.BusCalls.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.WildHuntKit.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.ThreadRuns.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.MiddleKit.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.ThumbKit.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.RingKit.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.PinkyKit.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.IndexKit.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.DistortForm.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.identity.IndexSlips.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.ruins.Facility.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.ruins.Intoxication.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.arsenal.GladiusServer.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.command.ProjectMinecraftCommand.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.Enkephalin.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.ExtractionRecipes.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.FellGear.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.GiftSlots.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.MouthSlot.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.AbnoGear.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.DamageGuard.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.RifleSling.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.DarkFlame.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.Fragile.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.FreischutzFight.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.FellFight.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.Bleed.class);
        NeoForge.EVENT_BUS.addListener(com.slop.projectminecraft.abno.MagicBulletRifle::onAttributes);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.warzone.WarzoneServer.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.siltcurrent.SiltServer.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.toad.ToadServer.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.wildhunt.WildHunt.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.wildhunt.WildHuntEvent.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.abno.siltcurrent.SiltEffects.class);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
