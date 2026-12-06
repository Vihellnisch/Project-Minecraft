package com.slop.projectminecraft.identity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Extra Armor Slots (modid extraarmor), if it's there: its extra armor columns are put away with the rest of your things
 * while you wear an Identity and given back after. Found by reflection, so neither mod needs the other.
 */
public final class ExtraArmorCompat {
    private ExtraArmorCompat() {}

    /** (GUI previews) Empties the extra columns on this (client) player for a frame; returns what to give back, or null. */
    public static ItemStack[] hide(Player p) {
        IItemHandlerModifiable h = store(p);
        if (h == null) return null;
        ItemStack[] was = new ItemStack[h.getSlots()];
        try {
            for (int i = 0; i < was.length; i++) {
                was[i] = h.getStackInSlot(i);
                if (!was[i].isEmpty()) h.setStackInSlot(i, ItemStack.EMPTY);
            }
        } catch (RuntimeException e) {
            restore(p, was);
            return null;
        }
        return was;
    }

    public static void restore(Player p, ItemStack[] was) {
        IItemHandlerModifiable h = was == null ? null : store(p);
        if (h == null) return;
        for (int i = 0; i < was.length && i < h.getSlots(); i++) if (was[i] != null && !was[i].isEmpty()) h.setStackInSlot(i, was[i]);
    }

    private static boolean looked;
    private static java.lang.reflect.Method inventory;

    /** Its armor store for this player (an ItemStackHandler), or null without the mod. */
    static IItemHandlerModifiable store(Player p) {
        if (!ModList.get().isLoaded("extraarmor")) return null;
        try {
            if (!looked) {
                looked = true;
                inventory = Class.forName("com.extraarmor.ExtraArmor").getMethod("inventory", Player.class);
            }
            if (inventory == null) return null;
            Object o = inventory.invoke(null, p);
            return o instanceof IItemHandlerModifiable h ? h : null;
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    /** Takes every extra armor piece off into a list ({Slot, item}); empty when there's nothing (or no mod). */
    static ListTag takeOff(ServerPlayer p) {
        ListTag out = new ListTag();
        IItemHandlerModifiable h = store(p);
        if (h == null) return out;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (s.isEmpty()) continue;
            CompoundTag t = new CompoundTag();
            t.putInt("Slot", i);
            t.put("item", s.save(p.registryAccess()));
            out.add(t);
            h.setStackInSlot(i, ItemStack.EMPTY);
        }
        return out;
    }

    /** Puts them back where they were; into the inventory (or dropped) if that slot is taken now or the mod is gone. */
    static void putBack(ServerPlayer p, ListTag list) {
        IItemHandlerModifiable h = store(p);
        for (Tag tag : list) {
            CompoundTag t = (CompoundTag) tag;
            ItemStack s = ItemStack.parse(p.registryAccess(), t.getCompound("item")).orElse(ItemStack.EMPTY);
            if (s.isEmpty()) continue;
            int i = t.getInt("Slot");
            if (h != null && i >= 0 && i < h.getSlots() && h.getStackInSlot(i).isEmpty()) h.setStackInSlot(i, s);
            else if (!p.getInventory().add(s)) p.drop(s, false);
        }
    }
}
