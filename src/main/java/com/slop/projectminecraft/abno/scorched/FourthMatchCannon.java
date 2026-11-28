package com.slop.projectminecraft.abno.scorched;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Fourth Match Flame, the weapon (LobCorp: a cannon, Red 20-30, very slow, very long range): carried on the shoulder in both
 * hands. Use it to fire one blazing match-shot down your aim ({@link ScorchedGear#fire}); then it takes {@link #RELOAD} ticks
 * to load the next.
 */
public class FourthMatchCannon extends Item {
    public static final int RELOAD = 60;
    /** The local player's last shot (client game time), for the recoil. */
    public static long lastShotClient = -1000;

    public FourthMatchCannon(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (p.getCooldowns().isOnCooldown(this) || MatchStrike.active(stack)) return InteractionResultHolder.fail(stack);
        if (level.isClientSide) lastShotClient = level.getGameTime();
        if (p instanceof ServerPlayer sp) {
            ScorchedGear.fire(sp);
            sp.push(-sp.getLookAngle().x * 0.25, 0.05, -sp.getLookAngle().z * 0.25);
            sp.hurtMarked = true;
        }
        p.getCooldowns().addCooldown(this, RELOAD);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity e, int slot, boolean selected) {
        // loaded again: the click of the next match going in
        if (!level.isClientSide && e instanceof Player p && p.getCooldowns().getCooldownPercent(this, 0) > 0.2f && p.getCooldowns().getCooldownPercent(this, 0) < 0.235f
                && level.getGameTime() % 2 == 0)
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.FMF_RELOAD.get(), SoundSource.PLAYERS, 0.8f, 1.0f);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack from, ItemStack to, boolean changed) {
        return changed && !from.is(to.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("The fire roars and burns like the first flame, and will not go out until it has burned away happiness, warmth, light.")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        tip.add(Component.literal("Use: one blazing match-shot down your aim (range 48). It bursts where it strikes: 16 Red to the target, 6 around it, all set alight.")
                .withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Reloads in 3 s.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Resonance (suit, trousers, gift):").withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal(" Mark of the Match: what you hit is marked: +30% from you; it bursts into fire if it dies marked.").withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal(" Warmth: no fire touches you; those near you are warmed.").withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal(" [B] Strike the Match: draw the burning match from the cannon and strike three times: Yi Sang's thrust, Rodion's crescent, Ryoshu's calligraphy.").withStyle(ChatFormatting.AQUA));
    }
}
