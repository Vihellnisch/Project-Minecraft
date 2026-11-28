package com.slop.projectminecraft.abno.dreaming;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Ecstasy, the weapon (LobCorp: a special weapon, two White hits of 2-4 at range 10): his head worn on the hand as a
 * gauntlet. Use it to spit two candy bubbles ({@link EcstasyShots}); it holds {@link #MAGAZINE} breaths like a pistol's
 * magazine, a short gap between them, and when it's empty it needs {@link #RELOAD} ticks to fill again. Passives: every 5th
 * bubble is a Grape (Grape Day), every 6th leaves a Rainbow Sea where it lands.
 */
public class EcstasyWeapon extends Item {
    public static final int MAGAZINE = 6, GAP = 7, RELOAD = 50;
    /** The local player's last shot (client game time), for the gauntlet's kick. */
    public static long lastShotClient = -1000;

    public EcstasyWeapon(Properties p) {
        super(p);
    }

    public static int ammo(ItemStack s) {
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return t.contains("Ammo") ? t.getInt("Ammo") : MAGAZINE;
    }

    static void setAmmo(ItemStack s, int n) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putInt("Ammo", n));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (p.getCooldowns().isOnCooldown(this) || ammo(stack) <= 0) return InteractionResultHolder.fail(stack);
        if (level.isClientSide) lastShotClient = level.getGameTime();
        int left = ammo(stack) - 1;
        if (p instanceof ServerPlayer sp) {
            EcstasyShots.fire(sp);
            setAmmo(stack, left);
            if (left == 0) level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.DREAM_POP.get(), SoundSource.PLAYERS, 0.6f, 0.6f);
        }
        p.getCooldowns().addCooldown(this, left <= 0 ? RELOAD : GAP);
        return InteractionResultHolder.consume(stack);
    }

    /** Empty and breathed in again (the reload's cooldown over): full. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity e, int slot, boolean selected) {
        if (!level.isClientSide && e instanceof Player p && ammo(stack) <= 0 && !p.getCooldowns().isOnCooldown(this)) {
            setAmmo(stack, MAGAZINE);
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ECSTASY_RELOAD.get(), SoundSource.PLAYERS, 0.9f, 1.0f);
        }
    }

    @Override
    public boolean isBarVisible(ItemStack s) {
        return ammo(s) < MAGAZINE;
    }

    @Override
    public int getBarWidth(ItemStack s) {
        return Math.round(13f * ammo(s) / MAGAZINE);
    }

    @Override
    public int getBarColor(ItemStack s) {
        return 0xF070C8;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack from, ItemStack to, boolean changed) {
        return changed && !from.is(to.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("A colourful pattern, like a child's plaything.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        tip.add(Component.literal("Use: two candy bubbles (White, range 10). " + ammo(stack) + "/" + MAGAZINE + " breaths; empty, it takes 2.5 s to breathe in again.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Hits can leave Candy: your next bubbles hurt more (Grape: twice as much).").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Grape Day: every 5th bubble is a Grape, sure to leave Grape Candy.").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.literal("Rainbow Sea: every 6th bubble leaves a pool where it lands for 6 s. Enemies in it are Drugged; you and allies in it regain saturation.").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.literal("Resonance (suit, trousers, gift): 5% of bubbles curse what they hit and bless you; [B] dashes 5 blocks.").withStyle(ChatFormatting.AQUA));
    }
}
