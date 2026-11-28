package com.slop.projectminecraft.abno.siltcurrent;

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
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Blind Obsession's anchor: a huge black iron anchor, its flukes serrated with teal teeth.
 * <ul>
 * <li>A heavy swing: slow, long reach, and it sweeps through everything in a wide arc in front of you.</li>
 * <li>Right-click: Anchor Throw. It flies out on a teal chain ({@link AnchorHook}): it hooks the first creature it meets and
 * drags it to you, or bites into a block and pulls you to it.</li>
 * <li>Charge: each hit builds it (up to {@link #MAX}; out of a fight it drains away). Full, it bursts into light for a while:
 * every part of you that glows in its art lights up (the anchor's edges and teeth, the suit's trim, the tubes on your back),
 * and your swings hit harder and drag what they hit down (Sinking).</li>
 * </ul>
 * Charge and the glow are kept on the anchor itself (so everyone sees it lit).
 */
public class Anchor extends Item {
    public static final int MAX = 10, GLOW_TICKS = 400, THROW_COOLDOWN = 50, DRAIN_AFTER = 100;
    public static final float GLOW_DAMAGE = 1.3f;

    public Anchor(Properties p) {
        super(p);
    }

    static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 12.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -3.25, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(com.slop.projectminecraft.ProjectMinecraft.id("anchor_reach"), 1.5,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    // ------------------------------------------------------------------ Charge, kept on the stack

    static CompoundTag data(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    static void write(ItemStack s, CompoundTag t) {
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    public static int charge(ItemStack s) {
        return data(s).getInt("Charge");
    }

    /** Lit up: at full Charge, until the glow runs out. */
    public static boolean glowing(ItemStack s, Level level) {
        return s.getItem() instanceof Anchor && data(s).getLong("GlowUntil") > level.getGameTime();
    }

    /** Out on its chain (thrown, not yet reeled back in): not drawn in the hand meanwhile. Lapses after the throw's longest flight. */
    /** Each player's swing strength as their last attack began (BlindObsession.onAttack), read once by hurtEnemy. */
    static final java.util.Map<java.util.UUID, Float> SWING = new java.util.concurrent.ConcurrentHashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        SWING.clear();
    }

    public static boolean thrown(ItemStack s, Level level) {
        CompoundTag t = data(s);
        return s.getItem() instanceof Anchor && t.contains("ThrownAt") && level.getGameTime() - t.getLong("ThrownAt") < AnchorHook.MAX_AGE + 20;
    }

    /** Its hook is back (or gone): it's in the hand again. */
    static void reeledIn(Player p) {
        for (ItemStack s : p.getInventory().items) clearThrown(s);
        for (ItemStack s : p.getInventory().offhand) clearThrown(s);
    }

    static void clearThrown(ItemStack s) {
        if (!(s.getItem() instanceof Anchor)) return;
        CompoundTag t = data(s);
        if (!t.contains("ThrownAt")) return;
        t.remove("ThrownAt");
        write(s, t);
    }

    /** Someone holding it, lit up (its glow and the suit's trim). */
    public static boolean glowing(LivingEntity e) {
        return glowing(e.getMainHandItem(), e.level());
    }

    /** A hit landed: Charge builds; full, it bursts into light. */
    static void hit(ServerPlayer p, ItemStack s) {
        charge(p, s, 1);
    }

    /** {@code n} Charge (a hit, a tube broken); full, it bursts into light (and, resonating, the Temeritous Voyage). */
    static void charge(ServerPlayer p, ItemStack s, int n) {
        CompoundTag t = data(s);
        long now = p.level().getGameTime();
        t.putLong("LastHit", now);
        if (t.getLong("GlowUntil") > now) {
            write(s, t);
            return;
        }
        int c = Math.min(MAX, t.getInt("Charge") + n);
        if (c >= MAX) {
            t.putInt("Charge", 0);
            t.putLong("GlowUntil", now + GLOW_TICKS);
            ServerLevel level = p.serverLevel();
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.BLIND_CHARGE.get(), SoundSource.PLAYERS, 1.4f, 1f);
            level.sendParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1.1, p.getZ(), 60, 0.6, 0.9, 0.6, 0.2);
            p.displayClientMessage(Component.literal("Full Charge: all hands, full speed toward where the lights flicker").withStyle(ChatFormatting.AQUA), true);
            write(s, t);
            BlindResonance.voyage(p);
            return;
        } else {
            t.putInt("Charge", c);
            p.displayClientMessage(Component.literal("Charge " + c + "/" + MAX).withStyle(ChatFormatting.DARK_AQUA), true);
        }
        write(s, t);
    }

    /** Out of a fight a while, the Charge drains away, a point every two seconds. */
    @Override
    public void inventoryTick(ItemStack s, Level level, Entity holder, int slot, boolean selected) {
        if (level.isClientSide || level.getGameTime() % 40 != 0) return;
        CompoundTag t = data(s);
        long now = level.getGameTime();
        if (t.getInt("Charge") > 0 && t.getLong("GlowUntil") <= now && now - t.getLong("LastHit") > DRAIN_AFTER) {
            t.putInt("Charge", t.getInt("Charge") - 1);
            write(s, t);
        }
    }

    /** Charge changing isn't a new item: no re-equip bob. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack now, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(old, now);
    }

    // ------------------------------------------------------------------ the swing

    /** The blow sweeps on through everything in a wide arc in front (at a little less), and builds Charge. */
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel level && attacker instanceof ServerPlayer p) {
            Float swing = SWING.remove(p.getUUID());
            if (swing != null && swing < 0.8f) return true;                       // a hurried swing: no sweep, no Charge
            hit(p, stack);
            Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
            float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.7f;
            AABB box = p.getBoundingBox().inflate(4.5, 1.0, 4.5);
            for (LivingEntity o : level.getEntitiesOfClass(LivingEntity.class, box, o -> o != p && o != target && o.isAlive() && !o.isAlliedTo(p)
                    && !(o instanceof net.minecraft.world.entity.decoration.ArmorStand) && !(o instanceof Player pl && (pl.isCreative() || pl.isSpectator()))
                    && !(o instanceof net.minecraft.world.entity.OwnableEntity ow && p.getUUID().equals(ow.getOwnerUUID())))) {
                Vec3 to = o.position().subtract(p.position()).multiply(1, 0, 1);
                if (to.length() > 4.8 || to.normalize().dot(look) < 0.45) continue;     // about 125 degrees across
                o.hurt(level.damageSources().playerAttack(p), dmg);
                o.knockback(0.5, -look.x, -look.z);
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + look.x * 2, p.getY() + 1, p.getZ() + look.z * 2, 1, 0, 0, 0, 0);
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.BLIND_SWING.get(), SoundSource.PLAYERS, 1.0f, 0.9f + level.random.nextFloat() * 0.2f);
        }
        return true;
    }

    // ------------------------------------------------------------------ the throw

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (p.getCooldowns().isOnCooldown(this) || thrown(s, level)) return InteractionResultHolder.fail(s);
        if (!level.isClientSide) {
            AnchorHook hook = new AnchorHook(level, p, glowing(s, level));
            level.addFreshEntity(hook);
            CompoundTag t = data(s);
            t.putLong("ThrownAt", level.getGameTime());
            write(s, t);
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.BLIND_THROW.get(), SoundSource.PLAYERS, 1.2f, 1f);
        }
        p.getCooldowns().addCooldown(this, THROW_COOLDOWN);
        p.swing(hand, true);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("\"The waves... will lay waste to everything in our way.\"").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        tip.add(Component.literal("A heavy swing that sweeps through everything in a wide arc in front.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Right-click: Anchor Throw: hooks a creature and drags it to you, or bites into a block and pulls you to it.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Each hit builds Charge (" + charge(stack) + "/" + MAX + "). Full: for 20 s you light up, your swings hit harder").withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal(" and drag what they hit down (Sinking).").withStyle(ChatFormatting.AQUA));
    }
}
