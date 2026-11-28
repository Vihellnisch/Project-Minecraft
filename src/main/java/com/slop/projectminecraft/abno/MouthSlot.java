package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.PipePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * The Darkflame Pipe, his gift: worn in one of the gift slots (GiftSlots). Worn, it gives 10% move and attack speed and takes
 * 2 max health (Lobotomy Corporation: +10/+10, -5 HP/-5 SP), and you're seen smoking it. (It once had a mouth slot of its own:
 * {@link #PIPE} is only read now, to move an old pipe into the gift slots.)
 */
public final class MouthSlot {
    private MouthSlot() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProjectMinecraft.MODID);
    public static final Supplier<AttachmentType<ItemStack>> PIPE = ATTACHMENTS.register("mouth_slot",
            () -> AttachmentType.builder(() -> ItemStack.EMPTY).serialize(ItemStack.OPTIONAL_CODEC).build());
    static final ResourceLocation SPEED = ProjectMinecraft.id("darkflame_pipe_speed"), ATTACK = ProjectMinecraft.id("darkflame_pipe_attack"),
            HEALTH = ProjectMinecraft.id("darkflame_pipe_health");

    public static boolean worn(Player p) {
        return GiftSlots.has(p, AbnoItems.DARKFLAME_PIPE.get());
    }

    public static boolean insert(ServerPlayer p, ItemStack stack) {
        return GiftSlots.insert(p, stack);
    }

    /** The pipe's effect on the player (on or off with it) and who can see it. */
    static void apply(ServerPlayer p) {
        boolean on = worn(p);
        modifier(p.getAttribute(Attributes.MOVEMENT_SPEED), SPEED, 0.1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, on);
        modifier(p.getAttribute(Attributes.ATTACK_SPEED), ATTACK, 0.1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, on);
        modifier(p.getAttribute(Attributes.MAX_HEALTH), HEALTH, -2, AttributeModifier.Operation.ADD_VALUE, on);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new PipePayload(p.getId(), on));
    }

    static void modifier(AttributeInstance a, ResourceLocation id, double v, AttributeModifier.Operation op, boolean on) {
        if (a == null) return;
        if (on) a.addOrUpdateTransientModifier(new AttributeModifier(id, v, op));
        else a.removeModifier(id);
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer other && e.getEntity() instanceof ServerPlayer viewer)
            PacketDistributor.sendToPlayer(viewer, new PipePayload(other.getId(), worn(other)));
    }
}
