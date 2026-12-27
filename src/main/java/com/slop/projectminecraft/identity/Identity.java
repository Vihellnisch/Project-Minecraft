package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.IdentityPayload;
import com.slop.projectminecraft.network.MirrorPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModItems;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Identities (1.4): the player's own Mirror World selves, drawn by Faust's Mirror terminal on the bus and worn through the
 * LCB-PDA. Kept on the player through death (an attachment): whether Faust has handed them the PDA, whether they've seen the
 * Wild Hunt's mirror (the vision when the Erlking falls), which IDs are extracted (a card printed) and synced into the PDA,
 * their uptie tiers, which one they wear now, and where their eyepatch sits (the editor). The server decides everything;
 * clients are told ({@link IdentityPayload}): their own state in full, everyone else's look.
 */
public final class Identity {
    private Identity() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProjectMinecraft.MODID);
    public static final Supplier<AttachmentType<CompoundTag>> DATA = ATTACHMENTS.register("identity",
            () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());

    /** The Identities there are (bit numbers). Wild Hunt Heathcliff first, then the Middle's Big Brother (1.5). */
    public static final int WILD_HUNT = 0, MIDDLE = 1, THUMB = 2, RING = 3, PINKY = 4, INDEX = 5, COUNT = 6;
    public static final String[] IDS = {"wild_hunt", "middle", "thumb", "ring", "pinky", "index"};
    /** What an ID is made of: its card, its Thread (extract and uptie), its bound weapon. */
    public record Kind(Supplier<? extends Item> card, Supplier<? extends Item> thread, Supplier<? extends Item> weapon) {}
    private static Kind[] kinds;

    public static Kind kind(int id) {
        if (kinds == null) kinds = new Kind[]{new Kind(ModItems.WILD_HUNT_CARD, ModItems.WILD_HUNT_THREAD, ModItems.WILD_HUNT_GREATSWORD),
                new Kind(ModItems.MIDDLE_CARD, ModItems.MIDDLE_THREAD, ModItems.MIDDLE_KNUCKLES),
                new Kind(ModItems.THUMB_CARD, ModItems.THUMB_THREAD, ModItems.TIANTUI_BLADE),
                new Kind(com.slop.projectminecraft.ring.Ring.RING_CARD, com.slop.projectminecraft.ring.Ring.RING_THREAD, com.slop.projectminecraft.ring.Ring.RUFO_CLAW),
                new Kind(com.slop.projectminecraft.pinky.Pinky.PINKY_CARD, com.slop.projectminecraft.pinky.Pinky.PINKY_THREAD, com.slop.projectminecraft.pinky.Pinky.LORD_GUANDAO),
                new Kind(com.slop.projectminecraft.index.Index.INDEX_CARD, com.slop.projectminecraft.index.Index.INDEX_THREAD, com.slop.projectminecraft.index.Index.LOCKED_GREATSWORD)};
        return kinds[id];
    }
    /** Changing who you are: how often (ticks). */
    public static final int SWITCH_COOLDOWN = 200;
    /** The eyepatch's default spot (face px on the 16 x 16 two-pixels-a-unit face, top-left): over the left eye. */
    public static final int PATCH_X = 9, PATCH_Y = 7, PATCH_W = 6, PATCH_H = 5;
    /** IdentityActionPayload actions. */
    public static final byte A_TRANSFORM = 0, A_EXTRACT = 1, A_PATCH = 2, A_PRINT = 3, A_SKILL = 4, A_UPTIE = 5, A_RUN = 6, A_MOUNT = 7, A_USE = 8;

    /** An Identity's name for this player: their own name in it ("Wild Hunt Steve"), as Limbus names Sinners' IDs. */
    public static Component name(int id, Player p) {
        return Component.translatable("identity.projectminecraft." + IDS[id], p.getName());
    }

    // ------------------------------------------------------------------ data

    static CompoundTag data(Player p) {
        return p.getData(DATA);
    }

    static void save(Player p, CompoundTag t) {
        p.setData(DATA, t);
    }

    public static boolean hasPda(Player p) {
        return data(p).getBoolean("pda");
    }

    public static boolean sawVision(Player p) {
        return data(p).getBoolean("vision");
    }

    /** Whether they've seen {@code id}'s mirror (the Wild Hunt's keeps its old flag; the others are bits). */
    public static boolean sawVision(Player p, int id) {
        return id == WILD_HUNT ? sawVision(p) : (data(p).getInt("visions") & (1 << id)) != 0;
    }

    static int visions(Player p) {
        int v = data(p).getInt("visions") & ~1;
        return sawVision(p) ? v | 1 : v;
    }

    /** An ID's uptie tier (1 to 3). */
    public static int tier(Player p, int id) {
        return Math.max(1, data(p).getInt("tier" + id));
    }

    public static int extracted(Player p) {
        return data(p).getInt("extracted");
    }

    public static int synced(Player p) {
        return data(p).getInt("synced");
    }

    /** Which ID they wear now (-1: themselves). */
    public static int active(Player p) {
        CompoundTag t = data(p);
        return t.contains("active") ? t.getInt("active") : -1;
    }

    public static int patchX(Player p) {
        CompoundTag t = data(p);
        return t.contains("px") ? t.getInt("px") : PATCH_X;
    }

    public static int patchY(Player p) {
        CompoundTag t = data(p);
        return t.contains("py") ? t.getInt("py") : PATCH_Y;
    }

    static void set(ServerPlayer p, String key, int v) {
        CompoundTag t = data(p).copy();
        t.putInt(key, v);
        save(p, t);
        sync(p);
    }

    static void setFlag(ServerPlayer p, String key) {
        CompoundTag t = data(p).copy();
        t.putBoolean(key, true);
        save(p, t);
        sync(p);
    }

    /** They saw the Wild Hunt's mirror crack (the Erlking fell): Faust's Mirror can find that world now. */
    public static void markVision(ServerPlayer p) {
        setFlag(p, "vision");
    }

    /** Who else beat a boss alongside {@code winner}: a tenth or more of the players' damage, alive and near. They get its vision and card too. */
    public static java.util.List<ServerPlayer> helpers(ServerLevel sl, java.util.Map<java.util.UUID, Float> dealt, @org.jetbrains.annotations.Nullable ServerPlayer winner,
                                                         net.minecraft.world.entity.Entity boss) {
        java.util.List<ServerPlayer> out = new java.util.ArrayList<>();
        float total = 0;
        for (var en : dealt.entrySet()) if (sl.getServer().getPlayerList().getPlayer(en.getKey()) != null) total += en.getValue();
        if (total <= 0) return out;
        for (var en : dealt.entrySet()) {
            ServerPlayer p = sl.getServer().getPlayerList().getPlayer(en.getKey());
            if (p == null || p == winner || !p.isAlive() || p.isSpectator() || p.level() != sl || p.distanceToSqr(boss) > 64 * 64) continue;
            if (en.getValue() >= total * 0.1f) out.add(p);
        }
        return out;
    }

    /** The Mirror shows them {@code id}'s world, the first time only (beating its boss again doesn't replay it). */
    public static boolean firstVision(ServerPlayer p, int id) {
        if (sawVision(p, id)) return false;
        markVision(p, id);
        Network.sendTo(p, id == WILD_HUNT ? MirrorPayload.showVision() : MirrorPayload.showVision(id));
        return true;
    }

    public static void markVision(ServerPlayer p, int id) {
        if (id == WILD_HUNT) markVision(p);
        else set(p, "visions", data(p).getInt("visions") | (1 << id));
    }

    // ------------------------------------------------------------------ telling clients

    /** Their own state to them, their look to everyone who can see them. */
    public static void sync(ServerPlayer p) {
        CompoundTag t = data(p);
        Network.sendTo(p, new IdentityPayload(p.getId(), active(p), patchX(p), patchY(p), t.getBoolean("pda"), t.getBoolean("vision"),
                extracted(p), synced(p), cooldownLeft(p), pdaSlotted(p)));
        // (to those tracking them only: their own copy above has the full state)
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(p, new IdentityPayload(p.getId(), active(p), patchX(p), patchY(p), false, false, 0, 0, 0, false));
    }

    static int cooldownLeft(ServerPlayer p) {
        if (!data(p).contains("switched")) return 0;     // never changed yet (a new world's clock starts at 0)
        long last = data(p).getLong("switched");
        return (int) Math.max(0, SWITCH_COOLDOWN - (p.level().getGameTime() - last));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sync(sp);
            WildHuntKit.sync(sp);
            MiddleKit.sync(sp);
            ThumbKit.sync(sp);
            RingKit.sync(sp);
            PinkyKit.sync(sp);
            IndexKit.sync(sp);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sync(sp);
            WildHuntKit.sync(sp);
            MiddleKit.sync(sp);
            ThumbKit.sync(sp);
            RingKit.sync(sp);
            PinkyKit.sync(sp);
            IndexKit.sync(sp);
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            WildHuntKit.reset(sp);
            MiddleKit.reset(sp);
            ThumbKit.reset(sp);
            RingKit.reset(sp);
            PinkyKit.reset(sp);
            IndexKit.reset(sp);
            sync(sp);
        }
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer seen && event.getEntity() instanceof ServerPlayer viewer) {
            Network.sendTo(viewer, new IdentityPayload(seen.getId(), active(seen), patchX(seen), patchY(seen), false, false, 0, 0, 0, false));
            Network.sendTo(viewer, new com.slop.projectminecraft.network.KitPayload(seen.getId(), (byte) 0, WildHuntKit.coffin(seen), WildHuntKit.tier(seen),
                    0, 0, 0, 0, 0, 0, false));
            Network.sendTo(viewer, MiddleKit.lookOf(seen));
            Network.sendTo(viewer, ThumbKit.lookOf(seen));
            Network.sendTo(viewer, RingKit.lookOf(seen));
            Network.sendTo(viewer, PinkyKit.lookOf(seen));
            Network.sendTo(viewer, IndexKit.lookOf(seen));
            Network.sendTo(viewer, DistortForm.look(seen));
        }
    }

    // ------------------------------------------------------------------ the PDA and its cards

    public static boolean carriesPda(Player p) {
        return pdaSlotted(p) || p.getInventory().countItem(ModItems.LCB_PDA.get()) > 0;
    }

    /** The PDA in its own slot (beside the inventory; kept through death with the rest of their Identity). */
    public static boolean pdaSlotted(Player p) {
        return data(p).getBoolean("pdaSlot");
    }

    /** The PDA slot clicked in the inventory: put the carried PDA in, or take it out into the cursor. */
    public static void clickPdaSlot(ServerPlayer p) {
        if (p.containerMenu != p.inventoryMenu || !p.isAlive() || p.isSpectator()) return;
        var menu = p.containerMenu;
        ItemStack carried = menu.getCarried();
        CompoundTag t = data(p).copy();
        if (pdaSlotted(p) && carried.isEmpty()) {
            menu.setCarried(new ItemStack(ModItems.LCB_PDA.get()));
            t.remove("pdaSlot");
        } else if (!pdaSlotted(p) && carried.is(ModItems.LCB_PDA.get())) {
            carried.shrink(1);
            menu.setCarried(carried);
            t.putBoolean("pdaSlot", true);
            p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.7f, 1.4f);
        } else return;
        save(p, t);
        sync(p);
        menu.broadcastChanges();
    }

    /** An ID card used: synced into the PDA (it has to be on them), the card spent. */
    public static boolean syncCard(ServerPlayer p, ItemStack card, int id) {
        if (!carriesPda(p)) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.identity.need_pda").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if ((synced(p) & (1 << id)) != 0) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.identity.already_synced").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        // (one Faust printed is for whoever it was printed for: reprints are free)
        var own = card.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (own != null && own.copyTag().hasUUID("printedFor") && !own.copyTag().getUUID("printedFor").equals(p.getUUID()) && !p.isCreative()) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.identity.not_yours").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        card.shrink(1);
        set(p, "synced", synced(p) | (1 << id));
        if ((extracted(p) & (1 << id)) == 0) set(p, "extracted", extracted(p) | (1 << id));
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 0.8f);
        p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.6f);
        com.slop.projectminecraft.finger.FingerAdvancements.synced(p);
        p.displayClientMessage(Component.translatable("message.projectminecraft.identity.synced", name(id, p))
                .withStyle(ChatFormatting.AQUA), false);
        return true;
    }

    // ------------------------------------------------------------------ becoming someone else

    /** From the ID wheel: wear {@code id} (-1: yourself again). */
    public static void transform(ServerPlayer p, int id) {
        int now = active(p);
        if (id == now || id < -1 || !p.isAlive() || p.isSpectator()) return;
        if (id >= 0 && (id >= COUNT || (synced(p) & (1 << id)) == 0)) return;
        if (!carriesPda(p)) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.identity.need_pda").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        int left = cooldownLeft(p);
        if (left > 0) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.identity.cooldown", (left + 19) / 20).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        CompoundTag t = data(p).copy();
        t.putInt("active", id);
        t.putLong("switched", p.level().getGameTime());
        save(p, t);
        takeWeapon(p);
        WildHuntKit.reset(p);
        MiddleKit.reset(p);
        ThumbKit.reset(p);
        RingKit.reset(p);
        PinkyKit.reset(p);
        IndexKit.reset(p);
        // becoming the ID: your own things put away (the PDA stays on you, and the Middle's Big Brother keeps his Book); yourself
        // again: they're back
        if (now < 0 && id >= 0) stash(p, id);
        else if (now >= 0 && id < 0) unstash(p);
        else if (now >= 0) {
            // one ID straight to another: put away again for this one (the Big Brother keeps his Book, the others don't)
            unstash(p);
            stash(p, id);
        }
        hide(p, id >= 0);
        t = data(p).copy();
        t.putInt("coffin", 0);
        t.putBoolean("erlking", false);
        save(p, t);
        if (id >= 0) giveWeapon(p, kind(id).weapon().get());
        if (id == MIDDLE) MiddleKit.begin(p);
        if (id == THUMB) ThumbKit.begin(p);
        if (id == RING) RingKit.sync(p);
        com.slop.projectminecraft.middle.Middle.refresh(p);       // the chain's last stages count (or don't) now
        com.slop.projectminecraft.middle.Middle.sync(p);
        WildHuntKit.sync(p);
        MiddleKit.sync(p);
        ThumbKit.sync(p);
        RingKit.sync(p);
        PinkyKit.sync(p);
        IndexKit.sync(p);
        // the glass shattering as the Identity overrides them, and the headache after
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ID_SHATTER.get(), SoundSource.PLAYERS, 1.4f, 1.0f);
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.2f, 0.6f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), p.getX(), p.getY() + 1.1, p.getZ(), 40, 0.4, 0.7, 0.4, 0.2);
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.1, p.getZ(), 12, 0.4, 0.7, 0.4, 0.04);
        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 70, 0, false, false));
        p.displayClientMessage(id < 0 ? Component.translatable("message.projectminecraft.identity.yourself").withStyle(ChatFormatting.GRAY)
                : Component.translatable("message.projectminecraft.identity.became", name(id, p)).withStyle(ChatFormatting.DARK_AQUA), true);
        sync(p);
    }

    /** The ID's weapon into their hand, bound to them. */
    static void giveWeapon(ServerPlayer p, Item weapon) {
        Inventory inv = p.getInventory();
        ItemStack w = new ItemStack(weapon);
        // into their hand: what was there moves to a free slot (the pack first); if there is none, the weapon takes a kept slot
        int slot = inv.selected;
        ItemStack held = kept(inv.getItem(slot)) ? ItemStack.EMPTY : inv.getItem(slot).copy();
        if (!held.isEmpty()) {
            int free = -1;
            for (int i = 9; free < 0 && i < 36; i++) if (inv.getItem(i).isEmpty()) free = i;
            for (int i = 0; free < 0 && i < 9; i++) if (inv.getItem(i).isEmpty()) free = i;
            if (free >= 0) inv.setItem(free, held);
            else {
                // full: the weapon takes one of your kept slots (the hotbar's first), and what's in your hand stays there
                for (int i = 0; i < 36; i++)
                    if (kept(inv.items.get(i))) {
                        inv.items.set(i, w);
                        return;
                    }
                p.drop(held, false);    // (not one kept slot either: a whole inventory of food)
            }
        }
        inv.setItem(slot, w);
    }

    static final net.minecraft.resources.ResourceLocation HIDE = ProjectMinecraft.id("identity_hide");
    /** An Identity's natural armour (your own is put away while you wear it): a full diamond suit's, Protection II on every piece. */
    public static final double HIDE_ARMOR = 20, HIDE_TOUGHNESS = 8;
    /** (Protection II x4 = 8 points; vanilla takes 4% a point off whatever doesn't bypass enchantments.) */
    public static final int HIDE_PROTECTION = 8;

    @SubscribeEvent
    public static void onIncoming(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && active(p) >= 0 && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_ENCHANTMENTS))
            e.setAmount(e.getAmount() * (1 - HIDE_PROTECTION / 25f));
    }

    /** The ID's armour on them while they wear it, off when they don't. */
    static void hide(ServerPlayer p, boolean on) {
        var armor = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        var tough = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
        if (armor == null || tough == null) return;
        if (on && !armor.hasModifier(HIDE)) {
            armor.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(HIDE, HIDE_ARMOR, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            tough.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(HIDE, HIDE_TOUGHNESS, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        } else if (!on && armor.hasModifier(HIDE)) {
            armor.removeModifier(HIDE);
            tough.removeModifier(HIDE);
        }
    }

    /** Every bound weapon gone from them (changed back, or died). */
    static void takeWeapon(Player p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (bound(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
        if (bound(p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
    }

    public static boolean bound(ItemStack s) {
        for (int i = 0; i < COUNT; i++) if (s.is(kind(i).weapon().get())) return true;
        return false;
    }

    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        // bound: it can't be thrown away (it goes back in the pack)
        ItemStack s = event.getEntity().getItem();
        if (kept(s)) {
            event.setCanceled(true);
            return;
        }
        if (!bound(s)) return;
        event.setCanceled(true);
        if (active(event.getPlayer()) >= 0) event.getPlayer().getInventory().add(s.copy());
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        // never on the ground, whatever put it there
        if (event.getEntity() instanceof ItemEntity it && (bound(it.getItem()) || kept(it.getItem()))) event.setCanceled(true);
    }

    /**
     * A blow that would kill you while you wear an ID: you don't die, it's knocked out of you. Back to yourself (your things
     * back), thrown back, weak and dizzy, but quick on your feet and mending. (Falling out of the world, or /kill, still kill:
     * you're yourself again first, so your things drop as they would.)
     */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || active(p) < 0) return;
        if (active(p) == PINKY && PinkyKit.tarnished(p, event.getSource())) {     // (Tarnished Blood: not yet)
            event.setCanceled(true);
            return;
        }
        if (active(p) == INDEX && DistortForm.denies(p, event.getSource())) {     // (nine of Grace: something else instead)
            event.setCanceled(true);
            return;
        }
        boolean unstoppable = event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
        kickOut(p);
        if (unstoppable) return;
        event.setCanceled(true);
        p.setHealth(Math.min(p.getMaxHealth(), 8));
        net.minecraft.world.entity.Entity by = event.getSource().getEntity();
        net.minecraft.world.phys.Vec3 away = by != null ? p.position().subtract(by.position()).multiply(1, 0, 1)
                : net.minecraft.world.phys.Vec3.directionFromRotation(0, p.getYRot()).scale(-1);
        away = away.lengthSqr() < 1e-4 ? new net.minecraft.world.phys.Vec3(0, 0, 1) : away.normalize();
        p.setDeltaMovement(away.x * 1.4, 0.55, away.z * 1.4);
        p.hurtMarked = true;
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 1));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
        p.invulnerableTime = 40;
        p.displayClientMessage(Component.translatable("message.projectminecraft.identity.knocked_out").withStyle(ChatFormatting.RED), true);
    }

    /** Out of the ID at once (no PDA or cooldown asked): the glass breaks, your things are back. */
    static void kickOut(ServerPlayer p) {
        if (active(p) == INDEX) IndexSlips.broken(p);
        hide(p, false);
        takeWeapon(p);
        WildHuntKit.reset(p);
        MiddleKit.reset(p);
        ThumbKit.reset(p);
        RingKit.reset(p);
        PinkyKit.reset(p);
        IndexKit.reset(p);
        unstash(p);
        CompoundTag t = data(p).copy();
        t.putInt("active", -1);
        t.putInt("coffin", 0);
        t.putLong("switched", p.level().getGameTime());
        save(p, t);
        com.slop.projectminecraft.middle.Middle.refresh(p);
        com.slop.projectminecraft.middle.Middle.sync(p);
        WildHuntKit.sync(p);
        MiddleKit.sync(p);
        ThumbKit.sync(p);
        RingKit.sync(p);
        PinkyKit.sync(p);
        IndexKit.sync(p);
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ID_SHATTER.get(), SoundSource.PLAYERS, 1.6f, 1.0f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), p.getX(), p.getY() + 1.1, p.getZ(), 50, 0.5, 0.8, 0.5, 0.25);
        sync(p);
    }

    /** Your own things put away while you're the ID (all but the PDA, which stays in the last hotbar slot; the Big Brother keeps his
     *  Book of Vengeance on him too, beside it). */
    static void stash(ServerPlayer p, int id) {
        Inventory inv = p.getInventory();
        ItemStack pda = ItemStack.EMPTY, book = ItemStack.EMPTY;
        int pdaFrom = -1, bookFrom = -1;        // (where they were: a main slot, or 150 for the offhand)
        if (id == MIDDLE)
            for (var list : java.util.List.of(inv.items, inv.offhand))
                for (int i = 0; i < list.size() && book.isEmpty(); i++)
                    if (list.get(i).is(ModItems.BOOK_OF_VENGEANCE.get())) {
                        book = list.get(i).copy();
                        list.set(i, ItemStack.EMPTY);
                        bookFrom = list == inv.items ? i : 150 + i;
                    }
        if (id == THUMB) {
            int best = -1, bi = -1;
            net.minecraft.core.NonNullList<ItemStack> bl = inv.items;
            for (var list : java.util.List.of(inv.items, inv.offhand))
                for (int i = 0; i < list.size(); i++)
                    if (list.get(i).getItem() instanceof com.slop.projectminecraft.thumb.ThumbBadge b && b.rank > best) {
                        best = b.rank;
                        bi = i;
                        bl = list;
                    }
            if (bi >= 0) {
                book = bl.get(bi).copy();
                bl.set(bi, ItemStack.EMPTY);
                bookFrom = bl == inv.items ? bi : 150 + bi;
            }
        }
        if (id == RING)     // (The Ring stays on you: the Students still know you)
            for (var list : java.util.List.of(inv.items, inv.offhand))
                for (int i = 0; i < list.size() && book.isEmpty(); i++)
                    if (list.get(i).is(com.slop.projectminecraft.ring.Ring.THE_RING.get())) {
                        book = list.get(i).copy();
                        list.set(i, ItemStack.EMPTY);
                        bookFrom = list == inv.items ? i : 150 + i;
                    }
        if (id == PINKY)    // (the Jin Gang Bolus's case: what it has earned goes on counting)
            for (var list : java.util.List.of(inv.items, inv.offhand))
                for (int i = 0; i < list.size() && book.isEmpty(); i++)
                    if (list.get(i).is(com.slop.projectminecraft.pinky.Pinky.JIN_GANG_CASE.get())) {
                        book = list.get(i).copy();
                        list.set(i, ItemStack.EMPTY);
                        bookFrom = list == inv.items ? i : 150 + i;
                    }
        // food and healing kept on you, each where it was (golden apples, potions, bread...)
        java.util.Map<Integer, ItemStack> food = new java.util.LinkedHashMap<>();
        for (int i = 0; i < inv.items.size(); i++)
            if (healing(inv.items.get(i))) {
                food.put(i, inv.items.get(i).copy());
                inv.items.set(i, ItemStack.EMPTY);
            }
        ItemStack offFood = healing(inv.offhand.get(0)) ? inv.offhand.get(0).copy() : ItemStack.EMPTY;
        if (!offFood.isEmpty()) inv.offhand.set(0, ItemStack.EMPTY);
        // (the main slots and the offhand only: never the armor slots, which other mods may redirect)
        for (var list : java.util.List.of(inv.items, inv.offhand)) {
            for (int i = 0; i < list.size() && pda.isEmpty(); i++)
                if (list.get(i).is(ModItems.LCB_PDA.get())) {
                    pda = list.get(i).copy();
                    list.set(i, ItemStack.EMPTY);
                    pdaFrom = list == inv.items ? i : 150 + i;
                }
        }
        net.minecraft.nbt.ListTag list = inv.save(new net.minecraft.nbt.ListTag());
        // every main slot something of yours was in is kept for it (the food's stay with the food)
        long keep = 0;
        for (net.minecraft.nbt.Tag tag : list) {
            int slot = ((CompoundTag) tag).getByte("Slot") & 255;
            if (slot < 36) keep |= 1L << slot;
        }
        if (pdaFrom >= 0 && pdaFrom < 36) keep |= 1L << pdaFrom;
        if (bookFrom >= 0 && bookFrom < 36) keep |= 1L << bookFrom;
        CompoundTag t = data(p).copy();
        t.put("stash", list);
        t.putLong("keptSlots", keep);
        t.putInt("pdaFrom", pdaFrom);
        t.putInt("bookFrom", bookFrom);
        t.put("stashExtra", ExtraArmorCompat.takeOff(p));     // Extra Armor Slots' columns too, if it's there
        save(p, t);
        inv.clearContent();
        // the food first, each in its own slot; then the PDA to the last hotbar slot and the Book beside it (or, if food's
        // there, back in their own slots: nothing is pushed out, so nothing drops however full you are)
        inv.offhand.set(0, offFood);
        for (var f : food.entrySet()) inv.items.set(f.getKey(), f.getValue());
        if (!pda.isEmpty() && !putAt(inv, 8, pda) && !putAt(inv, pdaFrom, pda) && !inv.add(pda)) p.drop(pda, false);
        if (!book.isEmpty() && !putAt(inv, 7, book) && !putAt(inv, bookFrom, book) && !inv.add(book)) p.drop(book, false);
        keepSlots(p, keep);
        p.inventoryMenu.broadcastChanges();
    }

    static boolean kept(ItemStack s) {
        return s.is(ModItems.KEPT_SLOT.get());
    }

    /** The Big Brother's Book, a Thumb badge, The Ring: what stash keeps on you for the ID. */
    static boolean ownBook(ItemStack s) {
        return s.is(ModItems.BOOK_OF_VENGEANCE.get()) || s.getItem() instanceof com.slop.projectminecraft.thumb.ThumbBadge
                || s.is(com.slop.projectminecraft.ring.Ring.THE_RING.get()) || s.is(com.slop.projectminecraft.pinky.Pinky.JIN_GANG_CASE.get());
    }

    /**
     * Your kept slots ({@code keep}: a bit for each main slot) each hold a KeptSlot while you're an ID, so nothing you pick up
     * or move lands in them; one anywhere else is taken away, and anything that got into one anyway (an inventory sorter, the
     * creative screen) is moved out to a free slot. What the ID itself put there (its weapon, the PDA, the Book) may stay.
     */
    static void keepSlots(ServerPlayer p, long keep) {
        Inventory inv = p.getInventory();
        var menu = p.containerMenu;
        if (kept(menu.getCarried())) menu.setCarried(ItemStack.EMPTY);
        for (net.minecraft.world.inventory.Slot slot : menu.slots)
            if (slot.container != inv && kept(slot.getItem())) slot.set(ItemStack.EMPTY);
        // (the armor and offhand lists themselves: never read through getItem, which other mods may redirect)
        for (var l : java.util.List.of(inv.armor, inv.offhand))
            for (int i = 0; i < l.size(); i++) if (kept(l.get(i))) l.set(i, ItemStack.EMPTY);
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (i >= 36 || (keep >> i & 1) == 0) {
                if (kept(s)) inv.items.set(i, ItemStack.EMPTY);
            } else if (s.isEmpty()) inv.items.set(i, new ItemStack(ModItems.KEPT_SLOT.get()));
            else if (!kept(s) && !bound(s) && !s.is(ModItems.LCB_PDA.get()) && !ownBook(s)) {
                out.add(s);
                inv.items.set(i, new ItemStack(ModItems.KEPT_SLOT.get()));
            }
        }
        for (ItemStack s : out) if (!inv.add(s)) p.drop(s, false);
    }

    @SubscribeEvent
    public static void onKeepSlots(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        long keep = data(p).getLong("keptSlots");
        if (keep != 0 || p.tickCount % 20 == 0) keepSlots(p, keep);
    }

    /** Nor swapped into your offhand (F). */
    @SubscribeEvent
    public static void onSwapHands(net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands event) {
        if (kept(event.getItemSwappedToMainHand()) || kept(event.getItemSwappedToOffHand())) event.setCanceled(true);
    }

    /** Whether {@code p} had {@code item} on (as armor) when they became the ID they are now. */
    public static boolean under(ServerPlayer p, net.minecraft.world.item.Item item) {
        CompoundTag t = data(p);
        if (!t.contains("stash")) return false;
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
        for (net.minecraft.nbt.Tag x : t.getList("stash", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            int slot = ((CompoundTag) x).getByte("Slot") & 255;
            if (slot >= 100 && slot < 104 && ((CompoundTag) x).getString("id").equals(id)) return true;
        }
        for (net.minecraft.nbt.Tag x : t.getList("stashExtra", net.minecraft.nbt.Tag.TAG_COMPOUND)) if (((CompoundTag) x).getCompound("item").getString("id").equals(id)) return true;
        return false;
    }

    /** Whether one of those is put away under their Identity, wherever it was. */
    public static boolean putAway(ServerPlayer p, net.minecraft.world.item.Item item) {
        CompoundTag t = data(p);
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
        for (net.minecraft.nbt.Tag x : t.getList("stash", net.minecraft.nbt.Tag.TAG_COMPOUND)) if (((CompoundTag) x).getString("id").equals(id)) return true;
        return false;
    }

    /** Who's dealt a boss what, kept through a save (so whoever helped still gets their share after it). */
    public static void saveDealt(CompoundTag t, java.util.Map<java.util.UUID, Float> dealt) {
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (var en : dealt.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("U", en.getKey());
            c.putFloat("D", en.getValue());
            l.add(c);
        }
        t.put("Dealt", l);
    }

    public static void loadDealt(CompoundTag t, java.util.Map<java.util.UUID, Float> dealt) {
        dealt.clear();
        for (net.minecraft.nbt.Tag x : t.getList("Dealt", net.minecraft.nbt.Tag.TAG_COMPOUND)) dealt.put(((CompoundTag) x).getUUID("U"), ((CompoundTag) x).getFloat("D"));
    }

    /** What an ID lets you keep: the Index's slips (they're still to be read, and stamped), anything you eat, and potions you drink or throw. (They come back with the rest: unstash keeps
     *  whatever you carry as the ID.) */
    static boolean healing(ItemStack s) {
        return !s.isEmpty() && (s.is(com.slop.projectminecraft.index.Index.SLIP.get()) || s.has(net.minecraft.core.component.DataComponents.FOOD) || s.is(net.minecraft.world.item.Items.POTION)
                || s.is(net.minecraft.world.item.Items.SPLASH_POTION) || s.is(net.minecraft.world.item.Items.LINGERING_POTION));
    }

    /** Your own things back (whatever you picked up as the ID kept too, the PDA with it; dropped if there's no room). */
    static void unstash(ServerPlayer p) {
        CompoundTag t = data(p);
        if (!t.contains("stash")) return;
        Inventory inv = p.getInventory();
        // what they carry as the ID, read through the inventory's own save: asking each slot (getItem) from here would
        // let mods that redirect armor reads (Extra Armor Slots shows other mods its extra column while the normal slot is
        // empty, as it is in an ID) hand us their armor too, and give it back as a copy while it stays worn
        net.minecraft.nbt.ListTag carried = inv.save(new net.minecraft.nbt.ListTag());
        inv.clearContent();
        inv.load(t.getList("stash", net.minecraft.nbt.Tag.TAG_COMPOUND));
        // your own things are back in their slots; what you picked up stays in the slot it's in (the kept ones were never
        // free for it), the PDA and the Book go back where they were, and anything with nowhere of its own finds room
        int pdaFrom = t.contains("pdaFrom") ? t.getInt("pdaFrom") : -1, bookFrom = t.contains("bookFrom") ? t.getInt("bookFrom") : -1;
        java.util.List<ItemStack> loose = new java.util.ArrayList<>();
        for (net.minecraft.nbt.Tag tag : carried) {
            int slot = ((CompoundTag) tag).getByte("Slot") & 255;
            ItemStack s = ItemStack.parse(p.registryAccess(), tag).orElse(ItemStack.EMPTY);
            if (s.isEmpty() || bound(s) || kept(s)) continue;
            int home = s.is(ModItems.LCB_PDA.get()) ? pdaFrom : ownBook(s) ? bookFrom : -1;
            if (home >= 0 && putAt(inv, home, s)) {
                if (home == pdaFrom) pdaFrom = -1;
                else bookFrom = -1;
            } else if (!putAt(inv, slot, s)) loose.add(s);
        }
        for (ItemStack s : loose) if (!inv.add(s)) p.drop(s, false);
        ExtraArmorCompat.putBack(p, t.getList("stashExtra", net.minecraft.nbt.Tag.TAG_COMPOUND));
        CompoundTag c = t.copy();
        c.remove("stash");
        c.remove("stashExtra");
        c.remove("keptSlots");
        c.remove("pdaFrom");
        c.remove("bookFrom");
        save(p, c);
        p.inventoryMenu.broadcastChanges();
    }

    /** {@code s} into slot {@code slot} as Inventory.save numbers them (main 0-35, armor 100+, offhand 150), if it's empty. */
    static boolean putAt(Inventory inv, int slot, ItemStack s) {
        if (slot < 0) return false;
        net.minecraft.core.NonNullList<ItemStack> l = slot < 36 ? inv.items : slot >= 150 ? inv.offhand : slot >= 100 ? inv.armor : null;
        int i = slot < 36 ? slot : slot >= 150 ? slot - 150 : slot - 100;
        if (l == null || i >= l.size() || !l.get(i).isEmpty()) return false;
        l.set(i, s);
        return true;
    }

    /** Nor hung in an item frame, or handed to an allay. */
    @SubscribeEvent
    public static void onInteract(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (bound(event.getItemStack()) && (event.getTarget() instanceof net.minecraft.world.entity.decoration.ItemFrame || event.getTarget() instanceof net.minecraft.world.entity.animal.allay.Allay))
            event.setCanceled(true);
    }

    /** Nor put on an armor stand. */
    @SubscribeEvent
    public static void onInteractAt(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific event) {
        if (bound(event.getItemStack()) && event.getTarget() instanceof net.minecraft.world.entity.decoration.ArmorStand) event.setCanceled(true);
    }

    /** Nor put in a decorated pot (bundles and shulker boxes ask the weapon itself). */
    @SubscribeEvent
    public static void onUseBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (bound(event.getItemStack()) && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof net.minecraft.world.level.block.DecoratedPotBlock)
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.FALSE);
    }

    /** Never left in a chest (or any container, their own 2x2 crafting grid too): it would be handed back and kept twice. */
    static void sweep(ServerPlayer p, net.minecraft.world.inventory.AbstractContainerMenu menu) {
        for (net.minecraft.world.inventory.Slot slot : menu.slots)
            if (slot.container != p.getInventory() && bound(slot.getItem())) slot.set(ItemStack.EMPTY);
    }

    /** (Shut before the next look at it.) */
    @SubscribeEvent
    public static void onClose(net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Close event) {
        if (event.getEntity() instanceof ServerPlayer p) sweep(p, event.getContainer());
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        int a = active(p);
        hide(p, a >= 0);
        boolean has = false;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) has |= bound(inv.getItem(i));
        has |= bound(p.containerMenu.getCarried());
        sweep(p, p.containerMenu);
        // every ID: a slow mend, half a heart every 3 s
        if (a >= 0 && p.isAlive() && p.tickCount % 60 == 0 && p.getHealth() < p.getMaxHealth()) p.heal(1);
        if (a < 0 && has) takeWeapon(p);
        else if (a >= 0 && a < COUNT && !has) giveWeapon(p, kind(a).weapon().get());
    }

    // ------------------------------------------------------------------ Faust's Mirror terminal

    /** The terminal opened (the bus's door): the PDA on their first visit, then the Mirror Worlds. */
    public static void openTerminal(ServerPlayer p) {
        boolean first = !hasPda(p);
        if (first) {
            setFlag(p, "pda");
            ItemStack pda = new ItemStack(ModItems.LCB_PDA.get());
            if (!p.getInventory().add(pda)) p.drop(pda, false);
            p.level().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 0.8f);
            p.displayClientMessage(Component.translatable("message.projectminecraft.faust.say", Component.translatable("message.projectminecraft.faust.pda").withStyle(ChatFormatting.GRAY)), false);
        }
        sendTerminal(p, first);
    }

    static void sendTerminal(ServerPlayer p, boolean first) {
        int[] threads = new int[COUNT], tiers = new int[COUNT], upties = new int[COUNT];
        int cards = 0;
        for (int id = 0; id < COUNT; id++) {
            threads[id] = p.getInventory().countItem(kind(id).thread().get());
            if (p.getInventory().countItem(kind(id).card().get()) > 0) cards |= 1 << id;
            tiers[id] = tier(p, id);
            upties[id] = tiers[id] == 1 ? com.slop.projectminecraft.Config.UPTIE_2.get() : tiers[id] == 2 ? com.slop.projectminecraft.Config.UPTIE_3.get() : 0;
        }
        int pe = com.slop.projectminecraft.abno.Enkephalin.get(p.serverLevel()).amount();
        Network.sendTo(p, new MirrorPayload(MirrorPayload.TERMINAL, first, visions(p), extracted(p), synced(p), threads, cards, tiers, upties, pe,
                com.slop.projectminecraft.Config.THREAD_RUN_COST.get()));
    }

    /** The terminal shut (a Thread run begun). */
    static void sendTerminalClosed(ServerPlayer p) {
        Network.sendTo(p, MirrorPayload.close());
    }

    /** Extract: needs the vision and a Thread; glass shatters and the card prints. */
    public static void extract(ServerPlayer p, int id) {
        if (id < 0 || id >= COUNT || !BusCalls.atBus(p)) return;
        if ((extracted(p) & (1 << id)) != 0 || !sawVision(p, id)) return;
        Inventory inv = p.getInventory();
        Item thread = kind(id).thread().get();
        if (inv.countItem(thread) < 1) return;
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(thread)) {
                inv.getItem(i).shrink(1);
                break;
            }
        set(p, "extracted", extracted(p) | (1 << id));
        printCard(p, id);
        p.level().playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ID_SHATTER.get(), SoundSource.PLAYERS, 1.3f, 1.0f);
        p.displayClientMessage(Component.translatable("message.projectminecraft.faust.say", Component.translatable("message.projectminecraft.faust.extracted").withStyle(ChatFormatting.GRAY)), false);
        sendTerminal(p, false);
    }

    /** A lost card (extracted, never synced, none on them): Faust prints another. */
    public static void reprint(ServerPlayer p, int id) {
        if (id < 0 || id >= COUNT || !BusCalls.atBus(p)) return;
        if ((extracted(p) & (1 << id)) == 0 || (synced(p) & (1 << id)) != 0) return;
        if (p.getInventory().countItem(kind(id).card().get()) > 0) return;
        printCard(p, id);
        sendTerminal(p, false);
    }

    static void printCard(ServerPlayer p, int id) {
        ItemStack card = new ItemStack(kind(id).card().get());
        CompoundTag own = new CompoundTag();
        own.putUUID("printedFor", p.getUUID());
        card.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(own));
        if (!p.getInventory().add(card)) p.drop(card, false);
        p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.2f, 0.7f);
    }

    /** The eyepatch moved (the editor): top-left on the face, kept inside it. */
    public static void setPatch(ServerPlayer p, int x, int y) {
        CompoundTag t = data(p).copy();
        t.putInt("px", Math.max(0, Math.min(16 - PATCH_W, x)));
        t.putInt("py", Math.max(0, Math.min(16 - PATCH_H, y)));
        save(p, t);
        sync(p);
    }

    /** Uptie at Faust's terminal: the ID's own Threads for its next tier. */
    static void uptie(ServerPlayer p, int id) {
        if (id < 0 || id >= COUNT || !BusCalls.atBus(p) || (synced(p) & (1 << id)) == 0) return;
        int tier = tier(p, id);
        if (tier >= 3) return;
        int cost = tier == 1 ? com.slop.projectminecraft.Config.UPTIE_2.get() : com.slop.projectminecraft.Config.UPTIE_3.get();
        Inventory inv = p.getInventory();
        Item thread = kind(id).thread().get();
        if (inv.countItem(thread) < cost) return;
        int left = cost;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (!st.is(thread)) continue;
            int n = Math.min(left, st.getCount());
            st.shrink(n);
            left -= n;
        }
        CompoundTag t = data(p).copy();
        t.putInt("tier" + id, tier + 1);
        save(p, t);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 0.8f);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 0.7f);
        p.displayClientMessage(Component.translatable("message.projectminecraft.faust.say",
                Component.translatable("message.projectminecraft.faust." + (id == WILD_HUNT ? "" : IDS[id] + "_") + "uptie" + (tier + 1)).withStyle(ChatFormatting.GRAY)), false);
        WildHuntKit.sync(p);
        MiddleKit.sync(p);
        ThumbKit.sync(p);
        RingKit.sync(p);
        PinkyKit.sync(p);
        IndexKit.sync(p);
        sync(p);
        sendTerminal(p, false);
    }

    /** What the client asked (the wheel, the terminal, the editor). */
    public static void action(ServerPlayer p, byte action, int a, int b) {
        switch (action) {
            case A_TRANSFORM -> transform(p, a);
            case A_EXTRACT -> extract(p, a);
            case A_PRINT -> reprint(p, a);
            case A_PATCH -> setPatch(p, a, b);
            case A_SKILL -> {
                if (active(p) == MIDDLE) MiddleKit.swing(p);
                else if (active(p) == THUMB) ThumbKit.swing(p);
                else if (active(p) == RING) RingKit.swing(p);
                else if (active(p) == PINKY) PinkyKit.swing(p);
                else if (active(p) == INDEX) IndexKit.swing(p);
                else WildHuntKit.swing(p);
            }
            case A_MOUNT -> {
                if (active(p) == MIDDLE) MiddleKit.guard(p);
                else if (active(p) == THUMB) ThumbKit.guard(p);
                else if (active(p) == RING) RingKit.guard(p);
                else if (active(p) == PINKY) PinkyKit.guard(p);
                else if (active(p) == INDEX) IndexKit.guard(p, a == 1);
                else WildHuntKit.mount(p);
            }
            case A_USE -> {
                if (active(p) == MIDDLE) MiddleKit.use(p, a == 1);
                else if (active(p) == THUMB) ThumbKit.use(p, a == 1);
                else if (active(p) == RING) RingKit.use(p, a == 1);
                else if (active(p) == PINKY) PinkyKit.use(p, a == 1);
                else if (active(p) == INDEX) IndexKit.use(p, a == 1);
                else WildHuntKit.useSword(p, a == 1);
            }
            case A_UPTIE -> uptie(p, a);
            case A_RUN -> ThreadRuns.start(p, a);
            default -> {}
        }
    }
}
