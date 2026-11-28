package com.slop.projectminecraft.abno;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * His gear's rules: the Magic Bullet suit takes 30% less damage of every kind except damage that ignores armour, which hurts
 * 50% more (in Lobotomy Corporation it is weak to Pale); a Requested Target, killed by the one who asked, gives a bullet back
 * and drops twice over. Also a small delay queue for the rifle's seventh bullet.
 */
public final class AbnoGear {
    private AbnoGear() {}

    record Later(ServerLevel level, long at, Runnable run) {}

    /** The server stopped: what was waiting belonged to its world. */
    static void clearLater() {
        LATER.clear();
    }

    private static final List<Later> LATER = new ArrayList<>();

    public static void later(ServerLevel level, int ticks, Runnable run) {
        LATER.add(new Later(level, level.getGameTime() + ticks, run));
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        if (LATER.isEmpty()) return;
        List<Later> due = new ArrayList<>();
        LATER.removeIf(l -> {
            if (l.level().getGameTime() < l.at()) return false;
            due.add(l);
            return true;
        });
        due.forEach(l -> l.run().run());
    }

    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        if (!v.getItemBySlot(EquipmentSlot.CHEST).is(AbnoItems.MAGIC_BULLET_SUIT.get())) return;
        if (!e.getSource().is(com.slop.projectminecraft.registry.ModDamageTypes.DARK_FLAME)) e.setAmount(e.getAmount() * (e.getSource().is(DamageTypeTags.BYPASSES_ARMOR) ? 1.5f : 0.7f));
    }

    private static final List<UUID> DOUBLE_DROPS = new ArrayList<>();

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        UUID by = MagicBulletRifle.REQUESTED.remove(e.getEntity().getUUID());
        if (by == null || !(e.getSource().getEntity() instanceof ServerPlayer p) || !p.getUUID().equals(by)) return;
        // a bullet back: the round of seven steps back one
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(h);
            if (s.getItem() instanceof MagicBulletRifle) {
                MagicBulletRifle.setCount(s, Math.max(0, MagicBulletRifle.count(s) - 1));
                break;
            }
        }
        DOUBLE_DROPS.add(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (!DOUBLE_DROPS.remove(e.getEntity().getUUID())) return;
        List<ItemEntity> more = new ArrayList<>();
        for (ItemEntity it : e.getDrops()) more.add(new ItemEntity(it.level(), it.getX(), it.getY(), it.getZ(), it.getItem().copy()));
        e.getDrops().addAll(more);
    }
}
