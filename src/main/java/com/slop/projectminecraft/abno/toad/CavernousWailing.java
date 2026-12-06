package com.slop.projectminecraft.abno.toad;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

/**
 * Cavernous Wailing's maul: a long thin haft of the toad's rock, a great boulder at its head half swallowed by its resin.
 * <ul>
 * <li>Heavy, slow, long: each blow shakes Tremor into what it hits ({@link #TREMOR_PER_HIT}).</li>
 * <li>Right-click: Hong Lu's. It sobs; your next blow within {@link #PRIMED} ticks sets a bubble of resin on what you hit, the
 * toad's eye in it (WailingFx.BLOB); strike it again and it bursts: a Tremor Burst, and Gloominess (Offense and Defense Level
 * Down) and Weakness.</li>
 * <li>Sneak + right-click: Sinclair's. A swing all round you, and a bubble of resin swells round you and bursts outward
 * (WailingFx.BUBBLE): what's near is struck, Sinks and trembles; you and your allies near get a Blubberbubble.</li>
 * </ul>
 */
public class CavernousWailing extends Item {
    public static final int TREMOR_PER_HIT = 2, PRIMED = 60, CRY_COOLDOWN = 160, SLAM_COOLDOWN = 400;

    public CavernousWailing(Properties p) {
        super(p);
    }

    static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 12.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -3.3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(com.slop.projectminecraft.ProjectMinecraft.id("wailing_reach"), 1.0,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    static CompoundTag data(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    /** Hong Lu's sob is on: the next blow sets the bubble on what it hits. */
    public static boolean primed(ItemStack s, Level level) {
        return s.getItem() instanceof CavernousWailing && data(s).getLong("PrimedUntil") > level.getGameTime();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        ServerLevel sl = (ServerLevel) level;
        if (p.isShiftKeyDown()) {
            // Sinclair's: the swing all round, the bubble swelling round you
            p.getCooldowns().addCooldown(this, SLAM_COOLDOWN);
            p.swing(hand, true);
            ToadFx.drops(sl, p.getX(), p.getY() + 1.0, p.getZ(), 24, 1.6, 0.3, 1.6, 0.12);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), com.slop.projectminecraft.registry.ModSounds.CW_SLAM.get(), SoundSource.PLAYERS, 1.3f, 1f);
            WailingFx.start(sl, WailingFx.BUBBLE, p, p);
            return InteractionResultHolder.consume(stack);
        }
        // Hong Lu's: it sobs; the next blow sets the bubble
        p.getCooldowns().addCooldown(this, CRY_COOLDOWN);
        CompoundTag t = data(stack);
        t.putLong("PrimedUntil", level.getGameTime() + PRIMED);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        level.playSound(null, p.getX(), p.getY(), p.getZ(), com.slop.projectminecraft.registry.ModSounds.CW_SOB.get(), SoundSource.PLAYERS, 1.4f, 1f);
        ToadFx.bubbles(sl, p.getX(), p.getY() + 1.6, p.getZ(), 8, 0.3, 0.2, 0.3);
        ToadFx.drops(sl, p.getX(), p.getY() + 1.6, p.getZ(), 6, 0.2, 0.1, 0.2, 0.05);
        if (p instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.literal("It sobs: your next blow sets a bubble on what you hit").withStyle(ChatFormatting.BLUE), true);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof Player p && p.level() instanceof ServerLevel sl) {
            sl.playSound(null, target.getX(), target.getY(), target.getZ(), com.slop.projectminecraft.registry.ModSounds.CW_HIT.get(), SoundSource.PLAYERS, 1.0f, 0.9f + sl.random.nextFloat() * 0.2f);
            // only a full swing (a heavy maul: taps don't count), and nothing for the dead
            Float swing = CavernousGear.SWING.remove(p.getUUID());
            if (swing != null && swing < 0.9f || !target.isAlive()) return true;
            ToadEffects.addTremor(target, TREMOR_PER_HIT);
            WailingFx waiting = WailingFx.bubbleOn(target);
            if (waiting != null) waiting.hitAgain(p);   // the second blow bursts Hong Lu's bubble
            else if (primed(stack, sl)) {
                CompoundTag t = data(stack);
                t.remove("PrimedUntil");
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
                WailingFx.start(sl, WailingFx.BLOB, target, p);
            }
        }
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("\"Who will stop its cry from coming forth?\"").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        tip.add(Component.literal("Heavy and slow; each blow adds " + TREMOR_PER_HIT + " Tremor.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("[Right-click] Hong Lu's: your next blow sets a bubble of resin on what you hit;").withStyle(ChatFormatting.BLUE));
        tip.add(Component.literal(" strike it again to burst it: a Tremor Burst (" + (int) ToadEffects.BURST_BASE + " + " + ToadEffects.BURST_PER + " a stack),").withStyle(ChatFormatting.BLUE));
        tip.add(Component.literal(" Gloominess and Weakness (left " + WailingFx.BLOB_WAIT / 20 + " s, it bursts by itself). 8 s.").withStyle(ChatFormatting.BLUE));
        tip.add(Component.literal("[Sneak + right-click] Sinclair's: a bubble of resin swells round you and bursts outward:").withStyle(ChatFormatting.BLUE));
        tip.add(Component.literal(" what's near is struck, Sinks and trembles; you and allies near get a Blubberbubble. 20 s.").withStyle(ChatFormatting.BLUE));
    }
}
