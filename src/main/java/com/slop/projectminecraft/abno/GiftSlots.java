package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.network.GiftsPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The abnormalities' gifts (Lobotomy Corporation's E.G.O gifts): worn in a few gift slots (the inventory shows them beside
 * it; giftSlots in the config, 2 by default). Each gift sits on a part of the body (the mouth, the neck, the chest...) and
 * only one gift can sit on each part, as in the game: two from the same abnormality are fine if they're on different parts
 * (his pendant at the neck, his bandolier across the chest). Put one on
 * by using it or by clicking an empty slot with it; take it off by clicking it empty-handed. Their effects live with their
 * abnormality (MouthSlot for the pipe, FellGear and the Fell Bullet rifle for his trinkets). Dropped on death like the rest
 * of your things.
 */
public final class GiftSlots {
    private GiftSlots() {}

    public static final Supplier<AttachmentType<List<ItemStack>>> GIFTS = MouthSlot.ATTACHMENTS.register("gift_slots",
            () -> AttachmentType.<List<ItemStack>>builder(() -> new ArrayList<>())
                    .serialize(ItemStack.OPTIONAL_CODEC.listOf().xmap(l -> (List<ItemStack>) new ArrayList<>(l), l -> l)).build());

    /** Loads the class at mod construction, so the attachment registers before the registries close. */
    public static void init() {}

    /** Which part of the body each gift is worn on (one gift per part). */
    static Map<Item, String> gifts() {
        return Map.of(AbnoItems.DARKFLAME_PIPE.get(), "mouth", FellItems.PENDANT.get(), "neck", FellItems.BANDOLIER.get(), "chest",
                com.slop.projectminecraft.abno.dreaming.DreamingItems.GIFT.get(), "mouth", com.slop.projectminecraft.abno.onesin.OneSinItems.CROWN.get(), "head",
                com.slop.projectminecraft.abno.scorched.ScorchedItems.GIFT.get(), "mouth", com.slop.projectminecraft.abno.mountain.MountainItems.GIFT.get(), "eye",
                com.slop.projectminecraft.abno.siltcurrent.SiltItems.GIFT.get(), "back", com.slop.projectminecraft.abno.toad.ToadItems.MELTED_EYEBALL.get(), "cheek");
    }

    public static boolean isGift(ItemStack s) {
        return !s.isEmpty() && gifts().containsKey(s.getItem());
    }

    public static int max() {
        return Config.GIFT_SLOTS.get();
    }

    /** The worn gifts, a slot each (empty stacks for empty slots), as many as the config allows. */
    public static List<ItemStack> worn(Player p) {
        List<ItemStack> l = new ArrayList<>(p.getData(GIFTS));
        while (l.size() < max()) l.add(ItemStack.EMPTY);
        return l;
    }

    /**
     * The gifts each player wears, as the server last told this client (GiftsPayload, by entity id). The slots themselves
     * are kept only on the server, so on the client {@link #has} reads these: else every ability key that needs a gift
     * (Smile's screech, Confession, Ecstasy's dash, Strike the Match) would think none is worn and never fire.
     */
    public static final java.util.Map<Integer, List<String>> SYNCED = new java.util.concurrent.ConcurrentHashMap<>();

    public static boolean has(Player p, Item item) {
        if (p.level().isClientSide) {
            List<String> l = SYNCED.get(p.getId());
            return l != null && l.contains(BuiltInRegistries.ITEM.getKey(item).toString());
        }
        for (ItemStack s : p.getData(GIFTS)) if (s.is(item)) return true;
        return false;
    }

    static void set(ServerPlayer p, List<ItemStack> l) {
        p.setData(GIFTS, new ArrayList<>(l));
        changed(p);
    }

    /** Why this gift can't go on now (null: it can). */
    static String refuse(Player p, ItemStack stack) {
        if (!isGift(stack)) return "That isn't a gift.";
        if (max() <= 0) return "Gifts can't be worn (giftSlots is 0).";
        String part = gifts().get(stack.getItem());
        for (ItemStack s : worn(p)) if (!s.isEmpty() && part.equals(gifts().get(s.getItem())))
            return "Something is already worn there (" + s.getHoverName().getString() + ", at the " + part + ").";
        if (worn(p).stream().noneMatch(ItemStack::isEmpty)) return "Your gift slots are full (" + max() + ").";
        return null;
    }

    /** Puts on a gift (using it), in the first free slot. */
    public static boolean insert(ServerPlayer p, ItemStack stack) {
        return insert(p, stack, -1);
    }

    static boolean insert(ServerPlayer p, ItemStack stack, int slot) {
        String why = refuse(p, stack);
        List<ItemStack> l = worn(p);
        if (why == null && slot >= 0 && slot < l.size() && !l.get(slot).isEmpty()) why = "That slot is taken.";
        if (why != null) {
            p.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        int at = slot >= 0 && slot < l.size() ? slot : l.indexOf(ItemStack.EMPTY);
        for (int i = 0; i < l.size() && at < 0; i++) if (l.get(i).isEmpty()) at = i;
        l.set(at, stack.split(1));
        set(p, l);
        ItemStack on = l.get(at);
        p.level().playSound(null, p.blockPosition(), on.is(AbnoItems.DARKFLAME_PIPE.get()) ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.ARMOR_EQUIP_CHAIN.value(),
                SoundSource.PLAYERS, 0.8f, on.is(AbnoItems.DARKFLAME_PIPE.get()) ? 0.7f : 1.0f);
        return true;
    }

    /** Gift slot {@code i} was clicked in the inventory: take it off into the cursor, or put the carried gift in. */
    public static void click(ServerPlayer p, int i) {
        if (p.containerMenu != p.inventoryMenu || !p.isAlive() || p.isSpectator()) return;
        var menu = p.containerMenu;
        List<ItemStack> l = worn(p);
        if (i < 0 || i >= l.size()) return;
        ItemStack carried = menu.getCarried(), in = l.get(i);
        if (carried.isEmpty() && !in.isEmpty()) {
            menu.setCarried(in);
            l.set(i, ItemStack.EMPTY);
            set(p, l);
        } else if (in.isEmpty() && !carried.isEmpty()) {
            insert(p, carried, i);
            menu.setCarried(carried);
        } else return;
        menu.broadcastChanges();
    }

    /** After any change: the gifts' effects on you, and who sees what you wear. */
    static void changed(ServerPlayer p) {
        MouthSlot.apply(p);
        List<String> ids = new ArrayList<>();
        for (ItemStack s : p.getData(GIFTS)) ids.add(s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new GiftsPayload(p.getId(), ids));
    }

    /**
     * On joining: the pipe from the old mouth slot moves into the gift slots, and gifts beyond the slots the config now
     * allows (or a second on the same part of the body) come off into the inventory.
     */
    static void settle(ServerPlayer p) {
        List<ItemStack> l = new ArrayList<>(p.getData(GIFTS));
        ItemStack old = p.getData(MouthSlot.PIPE);
        if (!old.isEmpty()) {
            l.add(old.copy());
            p.setData(MouthSlot.PIPE, ItemStack.EMPTY);
        }
        List<ItemStack> keep = new ArrayList<>();
        java.util.Set<String> parts = new java.util.HashSet<>();
        for (ItemStack s : l) {
            if (s.isEmpty()) continue;
            boolean fits = isGift(s) && keep.size() < max() && parts.add(gifts().get(s.getItem()));
            if (fits) keep.add(s);
            else if (!p.getInventory().add(s)) p.drop(s, false);
        }
        set(p, keep);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        for (ItemStack s : p.getData(GIFTS))
            if (!s.isEmpty()) e.getDrops().add(new ItemEntity(p.level(), p.getX(), p.getY() + 1, p.getZ(), s.copy()));
        p.setData(GIFTS, new ArrayList<>());
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        Player was = e.getOriginal();
        if (!e.isWasDeath() || was.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            List<ItemStack> l = new ArrayList<>();
            for (ItemStack s : was.getData(GIFTS)) l.add(s.copy());
            e.getEntity().setData(GIFTS, l);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) settle(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) changed(p);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) changed(p);
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer other && e.getEntity() instanceof ServerPlayer viewer) {
            List<String> ids = new ArrayList<>();
            for (ItemStack s : other.getData(GIFTS)) ids.add(s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
            PacketDistributor.sendToPlayer(viewer, new GiftsPayload(other.getId(), ids));
        }
    }
}
