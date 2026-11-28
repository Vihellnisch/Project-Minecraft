package com.slop.projectminecraft.abno.onesin;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Penitence, the mace (LobCorp: White 5-7, short range, normal speed; Limbus: Ryōshū's "Skullface"): a heavy one-handed mace,
 * its blow mostly White (2 by the body, then 4-6 as magic). Each hit, and each blow taken with it in hand, builds Penitence
 * (to 20); at 7 a golden aura shows behind you, brighter at 15. A hit has LobCorp's 5% chance to lift one bad effect off you.
 * Use: Skullbuster ({@link OneSinGear#skullbuster}), an overhead smash that spends the Penitence on healing.
 */
public class PenitenceMace extends Item {
    public static final int SMASH_COOLDOWN = 60;

    public PenitenceMace(Properties p) {
        super(p);
    }

    static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 1.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -3.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel level && attacker instanceof Player p) {
            // the White part of the blow
            target.invulnerableTime = 0;
            target.hurt(level.damageSources().indirectMagic(p, p), 4 + level.random.nextInt(3));
            OneSinGear.addPenitence(p, 1);
            if (level.random.nextFloat() < 0.05f) OneSinGear.cleanseOne(p);
            level.playSound(null, target.blockPosition(), com.slop.projectminecraft.registry.ModSounds.PENITENCE_HIT.get(), net.minecraft.sounds.SoundSource.PLAYERS, 0.9f, 1.0f);
        }
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (p.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        p.getCooldowns().addCooldown(this, SMASH_COOLDOWN);
        p.swing(hand, true);
        if (p instanceof ServerPlayer sp) OneSinGear.skullbuster(sp);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public boolean canAttackBlock(net.minecraft.world.level.block.state.BlockState s, Level l, net.minecraft.core.BlockPos pos, Player p) {
        return !p.isCreative();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("The eye sockets of the hollow skull stare into sins, and the crown of thorns casts blame.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        tip.add(Component.literal("Heavy blows, mostly White. Hits, and blows taken with it in hand, build Penitence (to 20).").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("5% on hit: one bad effect lifted off you.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Use: Skullbuster. An overhead smash; spends Penitence to heal you and the most hurt ally near.").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.literal("At 15+: Serious Skullbuster (harder, heals everyone near, binds what it hits).").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.literal("Resonance (suit, trousers, crown): [B] Confession (3 hearts: Penitence full, allies cleansed; 60 s); Serious Skullbuster ends in a "
                + "great white flash (holy damage round you); whoever strikes you is a Sinner for 10 s (+30% from you).").withStyle(ChatFormatting.AQUA));
    }
}
