package com.slop.projectminecraft.middle;

import com.slop.projectminecraft.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The names in a Book of Vengeance (kept on the book itself, so a lost book loses them): who's wronged its owner, and how many
 * times over (stacks, to {@link #MAX_STACKS}). A player is written by who they are, anything else by what it is ("Zombie");
 * a name written in by hand matches a player of that name or a creature of that kind. At most {@link #MAX_NAMES} names: a new one
 * pushes out the least written. Hits against a name in the book you carry do more ({@link #bonus}).
 */
public final class VengeanceBook {
    private VengeanceBook() {}

    public static final int MAX_STACKS = 10, MAX_NAMES = 20;

    /** One name: its key (p:uuid, t:entity type, n:hand-written), how it reads, its stacks. */
    public record Entry(String key, String name, int stacks) {}

    /** The first Book of Vengeance they carry (main inventory, offhand), or empty. */
    public static ItemStack find(Player p) {
        if (p.getOffhandItem().is(ModItems.BOOK_OF_VENGEANCE.get())) return p.getOffhandItem();
        for (ItemStack s : p.getInventory().items) if (s.is(ModItems.BOOK_OF_VENGEANCE.get())) return s;
        return ItemStack.EMPTY;
    }

    public static List<Entry> entries(ItemStack book) {
        List<Entry> out = new ArrayList<>();
        CustomData d = book.get(DataComponents.CUSTOM_DATA);
        if (d == null) return out;
        ListTag l = d.copyTag().getList("vengeance", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag e = l.getCompound(i);
            out.add(new Entry(e.getString("k"), e.getString("n"), e.getInt("s")));
        }
        return out;
    }

    static void save(ItemStack book, List<Entry> list) {
        ListTag l = new ListTag();
        for (Entry e : list) {
            CompoundTag t = new CompoundTag();
            t.putString("k", e.key);
            t.putString("n", e.name);
            t.putInt("s", e.stacks);
            l.add(t);
        }
        CustomData.update(DataComponents.CUSTOM_DATA, book, tag -> tag.put("vengeance", l));
    }

    public static String key(Entity e) {
        return e instanceof Player ? "p:" + e.getUUID() : "t:" + BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
    }

    /** Its entry in the book: by who or what it is, or by a name written in by hand. */
    @Nullable
    public static Entry lookup(ItemStack book, Entity e) {
        String k = key(e), hand = "n:" + (e instanceof Player ? e.getName().getString() : e.getType().getDescription().getString()).toLowerCase(java.util.Locale.ROOT);
        for (Entry x : entries(book)) if (x.key.equals(k) || x.key.equals(hand)) return x;
        return null;
    }

    public static int stacks(Player owner, Entity e) {
        ItemStack b = find(owner);
        if (b.isEmpty()) return 0;
        Entry x = lookup(b, e);
        return x == null ? 0 : x.stacks;
    }

    /** Damage against {@code e} for whoever carries the book: +2% a stack (+3% with the Neck tattoo). */
    public static float bonus(Player owner, Entity e) {
        int s = stacks(owner, e);
        if (s == 0) return 1f;
        return 1f + s * (Middle.inked(owner, Middle.NECK) ? 0.03f : 0.02f);
    }

    /** Writes {@code culprit} in the owner's book ({@code add} stacks); tells them on the action bar. False if they carry none. */
    public static boolean write(ServerPlayer owner, Entity culprit, int add) {
        if (culprit == owner) return false;
        ItemStack b = find(owner);
        if (b.isEmpty()) return false;
        Entry x = lookup(b, culprit);
        String name = culprit instanceof Player ? culprit.getName().getString() : culprit.getType().getDescription().getString();
        return put(owner, b, x != null ? x.key : key(culprit), x != null ? x.name : name, add);
    }

    /** Writes a name by hand (from the book's screen): a player's name, or a kind of creature. */
    public static boolean writeByHand(ServerPlayer owner, ItemStack b, String name) {
        String n = name.trim();
        if (n.isEmpty() || n.length() > 32) return false;
        String k = "n:" + n.toLowerCase(java.util.Locale.ROOT);
        for (Entry x : entries(b)) if (x.key.equals(k)) return false;
        return put(owner, b, k, n, 1);
    }

    static boolean put(ServerPlayer owner, ItemStack b, String key, String name, int add) {
        List<Entry> list = entries(b);
        int at = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).key.equals(key)) at = i;
        int stacks;
        if (at >= 0) {
            Entry old = list.get(at);
            stacks = Math.min(MAX_STACKS, old.stacks + add);
            if (stacks == old.stacks) return true;
            list.set(at, new Entry(key, old.name, stacks));
        } else {
            if (list.size() >= MAX_NAMES) {
                int low = 0;
                for (int i = 1; i < list.size(); i++) if (list.get(i).stacks < list.get(low).stacks) low = i;
                list.remove(low);
            }
            stacks = Math.min(MAX_STACKS, add);
            list.add(new Entry(key, name, stacks));
        }
        save(b, list);
        com.slop.projectminecraft.finger.FingerAdvancements.grant(owner, "middle/book");
        if (stacks >= MAX_STACKS) com.slop.projectminecraft.finger.FingerAdvancements.grant(owner, "middle/filled");
        owner.displayClientMessage(Component.translatable("msg.projectminecraft.middle.book.written", name, stacks).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        owner.level().playSound(null, owner.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_BOOK.get(), SoundSource.PLAYERS, 0.6f, 1.1f);
        return true;
    }

    public static void erase(ItemStack b, int index) {
        List<Entry> list = entries(b);
        if (index < 0 || index >= list.size()) return;
        list.remove(index);
        save(b, list);
    }
}
