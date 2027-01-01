package com.slop.projectminecraft.client;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.arsenal.ArsenalHud;
import com.slop.projectminecraft.client.arsenal.GloveClient;
import com.slop.projectminecraft.client.arsenal.GloveLayer;
import com.slop.projectminecraft.client.boss.BossClient;
import com.slop.projectminecraft.client.boss.ByproductModel;
import com.slop.projectminecraft.client.boss.RolandBeastModel;
import com.slop.projectminecraft.client.boss.RolandClient;
import com.slop.projectminecraft.client.boss.RolandKinRenderer;
import com.slop.projectminecraft.client.boss.RolandRenderer;
import com.slop.projectminecraft.registry.ModEntities;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = ProjectMinecraft.MODID, dist = Dist.CLIENT)
public class ProjectMinecraftClient {
    public ProjectMinecraftClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(ProjectMinecraftClient::onReloadListeners);
        modBus.addListener(ProjectMinecraftClient::onKeys);
        modBus.addListener(ProjectMinecraftClient::onGuiLayers);
        modBus.addListener(ProjectMinecraftClient::onLayerDefinitions);
        modBus.addListener(com.slop.projectminecraft.client.wildhunt.GhostRenderTypes::onRegisterShaders);
        modBus.addListener(ProjectMinecraftClient::onAddLayers);
        modBus.addListener(ProjectMinecraftClient::onAdditionalModels);
        modBus.addListener(ProjectMinecraftClient::onRenderers);
        com.slop.projectminecraft.client.ring.RingClient.register(modBus);
        com.slop.projectminecraft.client.pinky.PinkyClient.register(modBus);
        com.slop.projectminecraft.client.index.IndexClient.register(modBus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.slop.projectminecraft.client.thumb.ThumbGearClient::onRenderPlayer);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent e) -> {
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.ENKEPHALIN_BUBBLE.get(), com.slop.projectminecraft.client.abno.EnkephalinBubble.Provider::new);
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.DARK_FLAME.get(), com.slop.projectminecraft.client.abno.DarkFlame.Provider::new);
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.TREMOR_SPIKE.get(), com.slop.projectminecraft.client.abno.ToadParticles.SpikeP::new);
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.TREMOR_BURST.get(), com.slop.projectminecraft.client.abno.ToadParticles.BurstP::new);
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.TREMOR_WAVE.get(), com.slop.projectminecraft.client.abno.ToadParticles.WaveP::new);
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.STUN_STAR.get(), com.slop.projectminecraft.client.abno.ToadParticles.StarP::new);
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.CROAK_RING.get(), com.slop.projectminecraft.client.abno.ToadParticles.RingP::new);
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.CROAK_HIT.get(), com.slop.projectminecraft.client.abno.ToadParticles.HitP::new);
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.RESIN_DROP.get(), com.slop.projectminecraft.client.abno.ToadParticles.DropP::new);
            e.registerSpriteSet(com.slop.projectminecraft.registry.ModParticles.RESIN_BUBBLE.get(), com.slop.projectminecraft.client.abno.ToadParticles.BubbleP::new);
        });
        modBus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> {
            var egg = new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.FreischutzEggRenderer.Item();
                    return r;
                }
            };
            e.registerItem(egg, com.slop.projectminecraft.ruins.LCorpBlocks.FREISCHUTZ_EGG.get().asItem(), com.slop.projectminecraft.ruins.LCorpBlocks.FREISCHUTZ_EGG_DISPLAY.get().asItem());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.identity.IdentityRender.Greatsword();
                    return r;
                }

                @Override
                public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm,
                        net.minecraft.world.item.ItemStack stack, float partial, float equip, float swing) {
                    return com.slop.projectminecraft.client.identity.FirstPersonKit.hand(pose, player, arm, stack, partial, equip, swing);
                }
            }, com.slop.projectminecraft.registry.ModItems.WILD_HUNT_GREATSWORD.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.FallenSoldierRenderer.Item();
                    return r;
                }
            }, com.slop.projectminecraft.warzone.WarzoneBlocks.BODY.get().asItem());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.FluchschutzeEggRenderer.Item();
                    return r;
                }
            }, com.slop.projectminecraft.warzone.WarzoneBlocks.FELL_EGG.get().asItem(), com.slop.projectminecraft.warzone.WarzoneBlocks.FELL_EGG_DISPLAY.get().asItem());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.ToadEggRenderer.Item();
                    return r;
                }
            }, com.slop.projectminecraft.toad.ToadBlocks.EGG_DISPLAY_ITEM.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack) {
                    return com.slop.projectminecraft.client.abno.RifleAnim.armPose(entity, hand);
                }

                @Override
                public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm,
                        net.minecraft.world.item.ItemStack stack, float partial, float equip, float swing) {
                    return com.slop.projectminecraft.client.abno.RifleAnim.firstPerson(pose, player, arm, stack, partial, equip, swing);
                }

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.AbnoGearClient.RifleItem();
                    return r;
                }
            }, com.slop.projectminecraft.registry.ModItems.MAGIC_BULLET.get());
            e.registerItem(new com.slop.projectminecraft.client.pinky.StaffHold(), com.slop.projectminecraft.pinky.Pinky.TIANGANG_STAFF.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                com.slop.projectminecraft.client.abno.MagicBulletCoatModel coat, slim;

                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    var models = net.minecraft.client.Minecraft.getInstance().getEntityModels();
                    if (coat == null) coat = new com.slop.projectminecraft.client.abno.MagicBulletCoatModel(models.bakeLayer(com.slop.projectminecraft.client.abno.MagicBulletCoatModel.LAYER));
                    if (slim == null) slim = new com.slop.projectminecraft.client.abno.MagicBulletCoatModel(models.bakeLayer(com.slop.projectminecraft.client.abno.MagicBulletCoatModel.SLIM));
                    boolean thin = entity instanceof net.minecraft.client.player.AbstractClientPlayer pl && pl.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
                    return thin ? slim : coat;
                }
            }, com.slop.projectminecraft.abno.AbnoItems.MAGIC_BULLET_SUIT.get());
            // One Sin's E.G.O, Penitence: the mace, the suit (Ecstasy's plate model, its own textures), his figure
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.OneSinGearClient.MaceItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.onesin.OneSinItems.MACE.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    return com.slop.projectminecraft.client.abno.DreamingGearClient.armorModel(entity, slot, original);
                }
            }, com.slop.projectminecraft.abno.onesin.OneSinItems.COAT.get(), com.slop.projectminecraft.abno.onesin.OneSinItems.TROUSERS.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.OneSinGearClient.DisplayItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.onesin.OneSinBlocks.DISPLAY.get().asItem());
            // Scorched Girl's E.G.O, Fourth Match Flame: the cannon (on the shoulder, both hands), the suit (Ecstasy's plate model), her figure
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.InteractionHand hand,
                        net.minecraft.world.item.ItemStack stack) {
                    return net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD;
                }

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.ScorchedGearClient.CannonItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.scorched.ScorchedItems.CANNON.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    return com.slop.projectminecraft.client.abno.ScorchedGearClient.armorModel(entity, slot, original);
                }
            }, com.slop.projectminecraft.abno.scorched.ScorchedItems.COAT.get(), com.slop.projectminecraft.abno.scorched.ScorchedItems.TROUSERS.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.ScorchedGearClient.DisplayItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.scorched.ScorchedItems.DISPLAY.get().asItem());
            // The Mountain of Smiling Bodies' E.G.O, Smile: the hammer (its mouth opens through a swing), the suit, its figure
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.SmileClient.WeaponItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.mountain.MountainItems.WEAPON.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    return com.slop.projectminecraft.client.abno.SmileClient.armorModel(entity, slot, original);
                }
            }, com.slop.projectminecraft.abno.mountain.MountainItems.COAT.get(), com.slop.projectminecraft.abno.mountain.MountainItems.TROUSERS.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.SmileClient.DisplayItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.mountain.MountainItems.DISPLAY.get().asItem());
            // Old Faith and Promise, as an item: its orb and lizards
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.OldFaithRenderer.Item();
                    return r;
                }
            }, com.slop.projectminecraft.abno.tools.OldFaith.BLOCK.get().asItem(), com.slop.projectminecraft.abno.tools.OldFaith.PORTABLE.get().asItem());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.ClockRenderer.Item();
                    return r;
                }
            }, com.slop.projectminecraft.abno.tools.BackwardClock.BLOCK.get().asItem(), com.slop.projectminecraft.abno.tools.BackwardClock.PORTABLE.get().asItem());
            // The Capo IIII's Tiantui Star's Blade: the gear's dadao in 3D in first person (the icon in the GUI; the gear draws it in third)
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm,
                        net.minecraft.world.item.ItemStack stack, float partial, float equip, float swing) {
                    return com.slop.projectminecraft.client.identity.ThumbKitClient.firstPerson(pose, player, arm, partial, equip);
                }

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.identity.ThumbKitClient.BladeItem();
                    return r;
                }
            }, com.slop.projectminecraft.registry.ModItems.TIANTUI_BLADE.get());
            // The Lord of Hongyuan's guandao: its own model in first person, moved by his kit; in third the gear layer has it in the fist
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm,
                        net.minecraft.world.item.ItemStack stack, float partial, float equip, float swing) {
                    return com.slop.projectminecraft.client.identity.PinkyKitClient.firstPerson(pose, player, arm, partial, equip);
                }

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.identity.PinkyKitClient.GuandaoItem();
                    return r;
                }
            }, com.slop.projectminecraft.pinky.Pinky.LORD_GUANDAO.get());
            // The Thumb's gear: the Soldato's Rifle (3D in hand, held at the hip; the icon in the GUI) and the suit
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack) {
                    return com.slop.projectminecraft.client.thumb.ThumbGearClient.armPose(entity, hand);
                }

                @Override
                public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm,
                        net.minecraft.world.item.ItemStack stack, float partial, float equip, float swing) {
                    return com.slop.projectminecraft.client.thumb.ThumbGearClient.firstPerson(pose, player, arm, stack, partial, equip, swing);
                }

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.thumb.ThumbGearClient.RifleItem();
                    return r;
                }
            }, com.slop.projectminecraft.registry.ModItems.SOLDATO_RIFLE.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    return com.slop.projectminecraft.client.thumb.ThumbGearClient.armorModel(entity, slot, original);
                }
            }, com.slop.projectminecraft.thumb.ThumbGear.FEDORA.get(), com.slop.projectminecraft.thumb.ThumbGear.COAT.get(),
                    com.slop.projectminecraft.thumb.ThumbGear.TROUSERS.get(), com.slop.projectminecraft.thumb.ThumbGear.SHOES.get());
            // The Siltcurrent's E.G.O, Blind Obsession: the anchor (its teal lit at full Charge), the uniform and cap, its figure
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.SiltGearClient.WeaponItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.siltcurrent.SiltItems.ANCHOR.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    return com.slop.projectminecraft.client.abno.SiltGearClient.armorModel(entity, slot, original);
                }
            }, com.slop.projectminecraft.abno.siltcurrent.SiltItems.CAP.get(), com.slop.projectminecraft.abno.siltcurrent.SiltItems.COAT.get(), com.slop.projectminecraft.abno.siltcurrent.SiltItems.TROUSERS.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.SiltGearClient.DisplayItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.siltcurrent.SiltItems.DISPLAY.get().asItem());
            // The Blubbering Toad's E.G.O, Cavernous Wailing: the maul (its resin lit), the suit, crown, leggings and boots
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.ToadGearClient.WeaponItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.toad.ToadItems.MACE.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    return com.slop.projectminecraft.client.abno.ToadGearClient.armorModel(entity, slot, original);
                }
            }, com.slop.projectminecraft.abno.toad.ToadItems.CROWN.get(), com.slop.projectminecraft.abno.toad.ToadItems.SUIT.get(),
                    com.slop.projectminecraft.abno.toad.ToadItems.LEGGINGS.get(), com.slop.projectminecraft.abno.toad.ToadItems.BOOTS.get());
            // The Dreaming Current's E.G.O, Ecstasy: the weapon (his head as a hand cannon, held up in both hands), the suit, his figure
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.InteractionHand hand,
                        net.minecraft.world.item.ItemStack stack) {
                    return com.slop.projectminecraft.client.abno.DreamingGearClient.POSE.getValue();
                }

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.DreamingGearClient.WeaponItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.dreaming.DreamingItems.WEAPON.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    return com.slop.projectminecraft.client.abno.DreamingGearClient.armorModel(entity, slot, original);
                }
            }, com.slop.projectminecraft.abno.dreaming.DreamingItems.COAT.get(), com.slop.projectminecraft.abno.dreaming.DreamingItems.TROUSERS.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer r;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.DreamingGearClient.DisplayItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.dreaming.DreamingBlocks.DISPLAY.get().asItem());
            // Der Fluchschütze's E.G.O, as Yi Sang wears it: the rifle (held like Magic Bullet), the scarf, the greatcoat
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                com.slop.projectminecraft.client.abno.FellGearClient.RifleItem r;

                @Override
                public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.InteractionHand hand,
                        net.minecraft.world.item.ItemStack stack) {
                    return com.slop.projectminecraft.client.abno.RifleAnim.armPose(entity, hand);
                }

                @Override
                public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.player.LocalPlayer player, net.minecraft.world.entity.HumanoidArm arm,
                        net.minecraft.world.item.ItemStack stack, float partial, float equip, float swing) {
                    return com.slop.projectminecraft.client.abno.RifleAnim.firstPerson(pose, player, arm, stack, partial, equip, swing);
                }

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (r == null) r = new com.slop.projectminecraft.client.abno.FellGearClient.RifleItem();
                    return r;
                }
            }, com.slop.projectminecraft.abno.FellItems.FELL_BULLET.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                net.minecraft.client.model.HumanoidModel<net.minecraft.world.entity.LivingEntity> empty;

                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    // nothing here: the scarf is drawn on the player by FellGearClient.ScarfLayer
                    if (empty == null) empty = new net.minecraft.client.model.HumanoidModel<>(
                            net.minecraft.client.Minecraft.getInstance().getEntityModels().bakeLayer(com.slop.projectminecraft.client.abno.FellGearModels.EMPTY));
                    return empty;
                }
            }, com.slop.projectminecraft.abno.FellItems.HELMET.get());
            e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                com.slop.projectminecraft.client.abno.FellGearModels.Coat coat, slim;

                @Override
                public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> original) {
                    var models = net.minecraft.client.Minecraft.getInstance().getEntityModels();
                    if (coat == null) coat = new com.slop.projectminecraft.client.abno.FellGearModels.Coat(models.bakeLayer(com.slop.projectminecraft.client.abno.FellGearModels.COAT));
                    if (slim == null) slim = new com.slop.projectminecraft.client.abno.FellGearModels.Coat(models.bakeLayer(com.slop.projectminecraft.client.abno.FellGearModels.COAT_SLIM));
                    boolean thin = entity instanceof net.minecraft.client.player.AbstractClientPlayer pl && pl.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
                    return thin ? slim : coat;
                }
            }, com.slop.projectminecraft.abno.FellItems.COAT.get());
        });
        NeoForge.EVENT_BUS.register(ClientFx.class);
        NeoForge.EVENT_BUS.register(WarzoneClient.class);
        NeoForge.EVENT_BUS.register(SiltAtmosphere.class);
        NeoForge.EVENT_BUS.register(ToadAtmosphere.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.abno.DashClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.abno.SiltGearClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.abno.SnipeView.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.abno.AbnoGearClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.abno.FellGearClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.identity.InventoryPanel.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.abno.RifleAnim.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.abno.DarkFlameClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.arsenal.ArsenalClient.class);
        NeoForge.EVENT_BUS.register(BossClient.class);
        NeoForge.EVENT_BUS.register(RolandClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.arsenal.GloveHands.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.arsenal.FuriosoClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.boss.ClawClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.boss.ClawWarpClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.boss.ClawHands.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.boss.ClawEntrance.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.boss.VergiliusClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.boss.GladiusClient.class);
        NeoForge.EVENT_BUS.register(com.slop.projectminecraft.client.wildhunt.GhostRender.class);
    }

    /** The Black Silence's gloves (and Furioso's weapons), and the Handmade Claw, on every player model. */
    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) {
                pr.addLayer(new GloveLayer(pr, event.getEntityModels().bakeLayer(GloveLayer.LAYER)));
                {
                    boolean slim = skin == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
                    var models = event.getEntityModels();
                    pr.addLayer(new com.slop.projectminecraft.client.identity.IdentityGearLayer(pr,
                            new net.minecraft.client.model.PlayerModel<>(models.bakeLayer(slim ? com.slop.projectminecraft.client.identity.IdentityGearLayer.SLIM : com.slop.projectminecraft.client.identity.IdentityGearLayer.WIDE), slim),
                            new com.slop.projectminecraft.client.wildhunt.PartsModel("wild_hunt_gear", models.bakeLayer(com.slop.projectminecraft.client.identity.IdentityGearLayer.PARTS)), slim));
                }
                pr.addLayer(new com.slop.projectminecraft.client.middle.MiddleClient.GearLayer(pr,
                        new com.slop.projectminecraft.client.wildhunt.PartsModel("middle_chains", event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.middle.MiddleClient.CHAINS)),
                        new com.slop.projectminecraft.client.wildhunt.PartsModel("middle_gear", event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.middle.MiddleClient.GEAR)),
                        skin == net.minecraft.client.resources.PlayerSkin.Model.SLIM));
                pr.addLayer(new com.slop.projectminecraft.client.thumb.ThumbRenderers.GearLayer(pr, new com.slop.projectminecraft.client.wildhunt.PartsModel("thumb_gear", event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.thumb.ThumbRenderers.GEAR)),
                        skin == net.minecraft.client.resources.PlayerSkin.Model.SLIM));
                {
                    boolean slim = skin == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
                    pr.addLayer(new com.slop.projectminecraft.client.identity.RingKitClient.GearLayer(pr,
                            new com.slop.projectminecraft.client.wildhunt.PartsModel("rufo", event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.ring.RingRenderers.RUFO_PARTS)),
                            new net.minecraft.client.model.PlayerModel<>(event.getEntityModels().bakeLayer(slim ? com.slop.projectminecraft.client.identity.RingKitClient.SUIT_SLIM : com.slop.projectminecraft.client.identity.RingKitClient.SUIT_WIDE), slim), slim));
                    pr.addLayer(new com.slop.projectminecraft.client.identity.PinkyKitClient.GearLayer(pr,
                            new com.slop.projectminecraft.client.wildhunt.PartsModel("pinky_suit", event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.identity.PinkyKitClient.PARTS)),
                            new com.slop.projectminecraft.client.wildhunt.PartsModel("pinky_guandao", event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.identity.PinkyKitClient.GUANDAO)),
                            new net.minecraft.client.model.PlayerModel<>(event.getEntityModels().bakeLayer(slim ? com.slop.projectminecraft.client.identity.PinkyKitClient.SUIT_SLIM : com.slop.projectminecraft.client.identity.PinkyKitClient.SUIT_WIDE), slim), slim));
                }
                pr.addLayer(new com.slop.projectminecraft.client.boss.ClawHands.Layer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.RifleAnim.Layer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.FellGearClient.FireLayer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.FellGearClient.ScarfLayer(pr, event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.abno.FellGearModels.SCARF)));
                pr.addLayer(new com.slop.projectminecraft.client.abno.FellGearClient.TrinketLayer(pr, event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.abno.FellGearModels.TRINKETS)));
                pr.addLayer(new com.slop.projectminecraft.client.abno.AbnoGearClient.PipeLayer(pr, event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.abno.AbnoGearClient.PIPE_LAYER)));
                pr.addLayer(new com.slop.projectminecraft.client.abno.DreamingGearClient.BubbleLayer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.OneSinGearClient.CrownLayer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.ScorchedGearClient.MatchLayer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.SmileClient.MaskLayer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.SiltGearClient.TubesLayer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.SiltGearClient.GlowLayer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.ToadGearClient.GlowLayer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.abno.ToadGearClient.GiftLayer(pr));
                pr.addLayer(new com.slop.projectminecraft.client.boss.GladiusClient.Layer(pr, event.getEntityModels().bakeLayer(com.slop.projectminecraft.client.boss.VergiliusRenderer.EXTRAS_LAYER)));
                pr.addLayer(new com.slop.projectminecraft.client.wildhunt.GhostLayer<>(pr));
            }
        }
        // the Wild Hunt's ghost look, on any living thing
        for (net.minecraft.world.entity.EntityType<?> type : event.getEntityTypes())
            if (event.getRenderer(type) instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?> lr) addGhost(lr);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addGhost(net.minecraft.client.renderer.entity.LivingEntityRenderer lr) {
        lr.addLayer(new com.slop.projectminecraft.client.wildhunt.GhostLayer(lr));
    }

    /** Furioso's weapons have no item: load their models on their own. */
    private static void onAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (int w = 0; w < GloveLayer.MODELS; w++) {
            event.register(GloveLayer.location(w, false));
            event.register(GloveLayer.location(w, true));
        }
    }

    private static void onLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(GloveLayer.LAYER, GloveLayer::create);
        event.registerLayerDefinition(RolandBeastModel.LAYER, RolandBeastModel::create);
        event.registerLayerDefinition(ByproductModel.LAYER, ByproductModel::create);
        event.registerLayerDefinition(RolandKinRenderer.HAIR_LAYER, RolandKinRenderer::createHair);
        event.registerLayerDefinition(com.slop.projectminecraft.client.boss.ClawHands.LAYER, com.slop.projectminecraft.client.boss.ClawHands::create);
        event.registerLayerDefinition(com.slop.projectminecraft.client.boss.ClawRenderer.EXTRAS_LAYER, com.slop.projectminecraft.client.boss.ClawRenderer::createExtras);
        event.registerLayerDefinition(com.slop.projectminecraft.client.boss.VergiliusRenderer.EXTRAS_LAYER, com.slop.projectminecraft.client.boss.VergiliusRenderer::createExtras);
        event.registerLayerDefinition(com.slop.projectminecraft.client.boss.LimbusBusRenderer.LAYER, com.slop.projectminecraft.client.boss.LimbusBusRenderer::create);
        event.registerLayerDefinition(com.slop.projectminecraft.client.identity.IdentityGearLayer.WIDE, () -> com.slop.projectminecraft.client.identity.IdentityGearLayer.create(false));
        event.registerLayerDefinition(com.slop.projectminecraft.client.identity.IdentityGearLayer.SLIM, () -> com.slop.projectminecraft.client.identity.IdentityGearLayer.create(true));
        event.registerLayerDefinition(com.slop.projectminecraft.client.identity.RingKitClient.SUIT_WIDE, () -> com.slop.projectminecraft.client.identity.RingKitClient.suitLayer(false));
        event.registerLayerDefinition(com.slop.projectminecraft.client.identity.RingKitClient.SUIT_SLIM, () -> com.slop.projectminecraft.client.identity.RingKitClient.suitLayer(true));
        event.registerLayerDefinition(com.slop.projectminecraft.client.identity.PinkyKitClient.SUIT_WIDE, () -> com.slop.projectminecraft.client.identity.RingKitClient.suitLayer(false));
        event.registerLayerDefinition(com.slop.projectminecraft.client.identity.PinkyKitClient.SUIT_SLIM, () -> com.slop.projectminecraft.client.identity.RingKitClient.suitLayer(true));
        event.registerLayerDefinition(com.slop.projectminecraft.client.identity.PinkyKitClient.PARTS, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("pinky_suit"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.identity.PinkyKitClient.GUANDAO, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("pinky_guandao"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.identity.IdentityGearLayer.PARTS, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("wild_hunt_gear"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.wildhunt.HeathcliffRenderer.PARTS_LAYER, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("heathcliff"));
        for (int i = 0; i < 4; i++) {
            int k = i;
            event.registerLayerDefinition(com.slop.projectminecraft.client.wildhunt.WildHuntGhostRenderer.PARTS_LAYERS[i],
                    () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("ghost_" + new String[]{"henchman", "josephine", "linton", "hindley"}[k]));
        }
        event.registerLayerDefinition(com.slop.projectminecraft.client.middle.MiddleRenderers.RICARDO_PARTS, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("ricardo"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.middle.MiddleRenderers.SIBLING_A_PARTS, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("sibling_a"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.middle.MiddleRenderers.SIBLING_B_PARTS, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("sibling_b"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.middle.MiddleClient.CHAINS, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("middle_chains"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.middle.MiddleClient.GEAR, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("middle_gear"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.thumb.ThumbRenderers.KNEED, com.slop.projectminecraft.client.thumb.ThumbRenderers::kneed);
        event.registerLayerDefinition(com.slop.projectminecraft.client.thumb.ThumbRenderers.LEI_HENG_PARTS, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("lei_heng"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.thumb.ThumbRenderers.SOLDATO_A_PARTS, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("soldato_a"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.thumb.ThumbRenderers.SOLDATO_B_PARTS, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("soldato_b"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.thumb.ThumbRenderers.GEAR, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("thumb_gear"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.thumb.ThumbGearClient.RIFLE_ITEM, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("soldato_rifle_item"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.thumb.ThumbGearClient.SUIT, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("thumb_suit"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.thumb.ThumbGearClient.SUIT_BASE, com.slop.projectminecraft.client.thumb.ThumbGearClient::base);
        event.registerLayerDefinition(com.slop.projectminecraft.client.wildhunt.ErlkingRenderer.PARTS_LAYER, () -> com.slop.projectminecraft.client.wildhunt.PartsModel.create("erlking"));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FreischutzRenderer.LAYER, com.slop.projectminecraft.client.abno.FreischutzRenderer::create);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FluchschutzeRenderer.LAYER, com.slop.projectminecraft.client.abno.FluchschutzeMesh::create);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.GCorpSoldierModel.LAYER, com.slop.projectminecraft.client.abno.GCorpSoldierMesh::create);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FreischutzEggRenderer.LAYER, com.slop.projectminecraft.client.abno.FreischutzEggRenderer::create);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FluchschutzeEggRenderer.LAYER, com.slop.projectminecraft.client.abno.FluchschutzeEggRenderer::create);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.MagicBulletCoatModel.LAYER, com.slop.projectminecraft.client.abno.MagicBulletCoatModel::create);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.MagicBulletCoatModel.SLIM, com.slop.projectminecraft.client.abno.MagicBulletCoatModel::createSlim);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.AbnoGearClient.PIPE_LAYER, com.slop.projectminecraft.client.abno.AbnoGearClient::createPipe);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.AbnoGearClient.RIFLE_LAYER, com.slop.projectminecraft.client.abno.AbnoGearClient::createRifle);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FellGearModels.RIFLE, com.slop.projectminecraft.client.abno.FellGearModels::createRifle);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FellGearModels.TRINKETS, com.slop.projectminecraft.client.abno.FellGearModels::createTrinkets);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FellGearModels.SCARF, com.slop.projectminecraft.client.abno.FellGearModels::createScarf);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FellGearModels.EMPTY, com.slop.projectminecraft.client.abno.FellGearModels::createEmpty);
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FellGearModels.COAT, () -> com.slop.projectminecraft.client.abno.FellGearModels.Coat.create(false));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FellGearModels.COAT_SLIM, () -> com.slop.projectminecraft.client.abno.FellGearModels.Coat.create(true));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.DreamingGearClient.SUIT, () -> com.slop.projectminecraft.client.abno.DreamingGearClient.createSuit(false));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FourthMatchSuitModel.LAYER, () -> com.slop.projectminecraft.client.abno.FourthMatchSuitModel.create(false));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.FourthMatchSuitModel.SLIM, () -> com.slop.projectminecraft.client.abno.FourthMatchSuitModel.create(true));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.ScorchedGearClient.TROUSERS, () -> com.slop.projectminecraft.client.abno.ScorchedGearClient.createTrousers());
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.SmileSuitModel.LAYER, () -> com.slop.projectminecraft.client.abno.SmileSuitModel.create(false));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.SmileSuitModel.SLIM, () -> com.slop.projectminecraft.client.abno.SmileSuitModel.create(true));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.SiltSuitModel.LAYER, () -> com.slop.projectminecraft.client.abno.SiltSuitModel.create(false));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.SiltSuitModel.SLIM, () -> com.slop.projectminecraft.client.abno.SiltSuitModel.create(true));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.ToadSuitModel.LAYER, () -> com.slop.projectminecraft.client.abno.ToadSuitModel.create(false));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.ToadSuitModel.SLIM, () -> com.slop.projectminecraft.client.abno.ToadSuitModel.create(true));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.DreamingGearClient.SUIT_SLIM, () -> com.slop.projectminecraft.client.abno.DreamingGearClient.createSuit(true));
        event.registerLayerDefinition(com.slop.projectminecraft.client.abno.DreamingGearClient.TROUSERS, com.slop.projectminecraft.client.abno.DreamingGearClient::createTrousers);
    }

    private static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ROLAND.get(), RolandRenderer::new);
        event.registerEntityRenderer(ModEntities.HEATHCLIFF.get(), com.slop.projectminecraft.client.wildhunt.HeathcliffRenderer::new);
        event.registerEntityRenderer(ModEntities.ERLKING_HEATHCLIFF.get(), com.slop.projectminecraft.client.wildhunt.ErlkingRenderer::new);
        event.registerEntityRenderer(ModEntities.DULLAHAN.get(), com.slop.projectminecraft.client.wildhunt.DullahanRenderer::new);
        event.registerEntityRenderer(ModEntities.WILD_HUNT_GHOST.get(), com.slop.projectminecraft.client.wildhunt.WildHuntGhostRenderer::new);
        event.registerEntityRenderer(ModEntities.MIDDLE_SIBLING.get(), com.slop.projectminecraft.client.middle.MiddleRenderers.SiblingRenderer::new);
        event.registerEntityRenderer(ModEntities.RICARDO.get(), com.slop.projectminecraft.client.middle.MiddleRenderers.RicardoRenderer::new);
        event.registerEntityRenderer(ModEntities.THUMB_SOLDATO.get(), com.slop.projectminecraft.client.thumb.ThumbRenderers.SoldatoRenderer::new);
        event.registerEntityRenderer(ModEntities.LEI_HENG.get(), com.slop.projectminecraft.client.thumb.ThumbRenderers.LeiHengRenderer::new);
        event.registerEntityRenderer(ModEntities.REAVED_LAMENTER.get(), com.slop.projectminecraft.client.wildhunt.WildHuntGhostRenderer.Lamenter::new);
        event.registerEntityRenderer(ModEntities.DREAMING_CURRENT.get(), com.slop.projectminecraft.client.abno.DreamingCurrentRenderer::new);
        event.registerEntityRenderer(ModEntities.ONE_SIN.get(), com.slop.projectminecraft.client.abno.OneSinRenderer::new);
        event.registerEntityRenderer(ModEntities.SCORCHED_GIRL.get(), com.slop.projectminecraft.client.abno.ScorchedGirlRenderer::new);
        event.registerEntityRenderer(ModEntities.MOUNTAIN.get(), com.slop.projectminecraft.client.abno.MountainRenderer::new);
        event.registerEntityRenderer(ModEntities.REMAINS.get(), com.slop.projectminecraft.client.abno.RemainsRenderer::new);
        event.registerEntityRenderer(ModEntities.SILTCURRENT.get(), com.slop.projectminecraft.client.abno.SiltcurrentRenderer::new);
        event.registerEntityRenderer(ModEntities.BLUBBERING_TOAD.get(), com.slop.projectminecraft.client.abno.BlubberingToadRenderer::new);
        event.registerEntityRenderer(ModEntities.WAILING_FX.get(), com.slop.projectminecraft.client.abno.ToadGearClient.FxRenderer::new);
        event.registerEntityRenderer(com.slop.projectminecraft.registry.ModEntities.SILT_FLOTSAM.get(), com.slop.projectminecraft.client.abno.FlotsamRenderer::new);
        event.registerEntityRenderer(com.slop.projectminecraft.registry.ModEntities.ANCHOR_HOOK.get(), com.slop.projectminecraft.client.abno.SiltGearClient.HookRenderer::new);
        event.registerEntityRenderer(ModEntities.ROLAND_KIN.get(), RolandKinRenderer::new);
        event.registerEntityRenderer(ModEntities.CLAW.get(), com.slop.projectminecraft.client.boss.ClawRenderer::new);
        event.registerEntityRenderer(ModEntities.VERGILIUS.get(), com.slop.projectminecraft.client.boss.VergiliusRenderer::new);
        event.registerEntityRenderer(ModEntities.LIMBUS_BUS.get(), com.slop.projectminecraft.client.boss.LimbusBusRenderer::new);
        event.registerEntityRenderer(ModEntities.FREISCHUTZ.get(), com.slop.projectminecraft.client.abno.FreischutzRenderer::new);
        event.registerEntityRenderer(ModEntities.FLUCHSCHUTZE.get(), com.slop.projectminecraft.client.abno.FluchschutzeRenderer::new);
        event.registerEntityRenderer(ModEntities.GCORP_SOLDIER.get(), com.slop.projectminecraft.client.abno.GCorpSoldierRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.abno.AbnoBlockEntities.EGG.get(), com.slop.projectminecraft.client.abno.FreischutzEggRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.abno.AbnoBlockEntities.EXTRACTOR.get(), com.slop.projectminecraft.client.abno.ExtractorRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.abno.dreaming.DreamingBlocks.DISPLAY_BE.get(), com.slop.projectminecraft.client.abno.DreamingGearClient.DisplayRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.abno.onesin.OneSinBlocks.DISPLAY_BE.get(), com.slop.projectminecraft.client.abno.OneSinGearClient.DisplayRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.abno.scorched.ScorchedItems.DISPLAY_BE.get(), com.slop.projectminecraft.client.abno.ScorchedGearClient.DisplayRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.abno.mountain.MountainItems.DISPLAY_BE.get(), com.slop.projectminecraft.client.abno.SmileClient.DisplayRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.abno.siltcurrent.SiltItems.DISPLAY_BE.get(), com.slop.projectminecraft.client.abno.SiltGearClient.DisplayRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.warzone.WarzoneBlocks.FALLEN.get(), com.slop.projectminecraft.client.abno.FallenSoldierRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.warzone.WarzoneBlocks.FELL_EGG_BE.get(), com.slop.projectminecraft.client.abno.FluchschutzeEggRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.siltcurrent.SiltBlocks.EGG_BE.get(), com.slop.projectminecraft.client.abno.SiltEggRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.toad.ToadBlocks.EGG_BE.get(), com.slop.projectminecraft.client.abno.ToadEggRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.abno.tools.OldFaith.BE.get(), com.slop.projectminecraft.client.abno.OldFaithRenderer::new);
        event.registerBlockEntityRenderer(com.slop.projectminecraft.abno.tools.BackwardClock.BE.get(), com.slop.projectminecraft.client.abno.ClockRenderer::new);
    }

    private static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        // shaders are rebuilt lazily after F3+T / resource pack changes
        event.registerReloadListener((ResourceManagerReloadListener) rm -> PostFx.invalidate());
    }

    private static void onKeys(RegisterKeyMappingsEvent event) {
        event.register(GloveClient.WHEEL_KEY);
        event.register(com.slop.projectminecraft.client.identity.IdentityClient.WHEEL_KEY);
        event.register(com.slop.projectminecraft.client.index.PrescriptTabHud.FOLD);
    }

    private static void onGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ProjectMinecraft.id("hud"), ProjectMinecraftClient::renderHud);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ProjectMinecraft.id("arsenal_hud"), (g, t) -> ArsenalHud.render(g, t.getGameTimeDeltaPartialTick(true)));
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ProjectMinecraft.id("roland_fade"), RolandClient::render);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ProjectMinecraft.id("boss_subtitles"), BossClient::renderSubtitle);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ProjectMinecraft.id("claw_hud"), (g, t) -> com.slop.projectminecraft.client.boss.ClawClient.renderHud(g, t.getGameTimeDeltaPartialTick(true)));
        event.registerAboveAll(ProjectMinecraft.id("claw_warp"), com.slop.projectminecraft.client.boss.ClawWarpClient::render);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ProjectMinecraft.id("vergilius_hud"), com.slop.projectminecraft.client.boss.VergiliusClient::renderHud);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ProjectMinecraft.id("gladius_hud"), com.slop.projectminecraft.client.boss.GladiusClient::renderHud);
        event.registerBelow(VanillaGuiLayers.CROSSHAIR, ProjectMinecraft.id("drugged"), com.slop.projectminecraft.client.abno.DreamingClient::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, ProjectMinecraft.id("middle_grudge"), com.slop.projectminecraft.client.middle.GrudgeHud::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, ProjectMinecraft.id("thumb_rounds"), com.slop.projectminecraft.client.thumb.ThumbHud::render);
        event.registerAboveAll(ProjectMinecraft.id("thumb_flurry"), com.slop.projectminecraft.client.identity.ThumbFlurryClient::render);
        event.registerAboveAll(ProjectMinecraft.id("carve_scene"), com.slop.projectminecraft.client.identity.CarveClient::render);
        event.registerAboveAll(ProjectMinecraft.id("ring_burst"), com.slop.projectminecraft.client.identity.RingBurstClient::render);
        event.registerAboveAll(ProjectMinecraft.id("mirror_vision"), com.slop.projectminecraft.client.identity.MirrorVision::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, ProjectMinecraft.id("wild_hunt_kit"), com.slop.projectminecraft.client.identity.KitClient::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, ProjectMinecraft.id("middle_kit"), com.slop.projectminecraft.client.identity.MiddleKitClient::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, ProjectMinecraft.id("thumb_kit"), com.slop.projectminecraft.client.identity.ThumbKitClient::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, ProjectMinecraft.id("ring_kit"), com.slop.projectminecraft.client.identity.RingKitClient::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, ProjectMinecraft.id("pinky_kit"), com.slop.projectminecraft.client.identity.PinkyKitClient::render);
    }

    /** Cutscene letterbox, name cards and screen flashes. */
    private static void renderHud(GuiGraphics g, DeltaTracker t) {
        CinematicCamera.renderOverlay(g);
        BossClient.renderBanners(g, t);
        ScreenFlash.render(g, t.getGameTimeDeltaPartialTick(true));
    }
}
