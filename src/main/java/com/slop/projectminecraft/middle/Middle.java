package com.slop.projectminecraft.middle;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.MiddleLookPayload;
import com.slop.projectminecraft.network.Network;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The Middle (1.5), on the player: how far their gold chain is wound (stages, in CHAIN_STAGES order) and which of the
 * tattoo tree's nodes they've had inked (bits, TATTOOS order). Kept through death (an attachment). What shows on them goes to
 * everyone who can see them ({@link MiddleLookPayload}).
 */
public final class Middle {
    private Middle() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProjectMinecraft.MODID);
    public static final Supplier<AttachmentType<CompoundTag>> DATA = ATTACHMENTS.register("middle",
            () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());

    /**
     * The chain's stages, each the parts it shows (tools/gen_middle.py chain_parts): the left forearm, the right, the left
     * upper arm, the right (a Big Brother's full arms: as far as anyone gets alone), then with the Identity the shins and a
     * drape round the neck.
     */
    public static final String[][] CHAIN_STAGES = {{"chain_fore_l"}, {"chain_fore_r"}, {"chain_upper_l"}, {"chain_upper_r"},
            {"chain_shin_r", "chain_shin_l"}, {"chain_neck", "chain_drape"}};
    public static final int MAX_CHAINS = CHAIN_STAGES.length, SOLO_CHAINS = 4;
    /** Gold Chain Links to wind each stage (half back when it comes off). */
    public static final int[] CHAIN_COSTS = {4, 6, 8, 10, 12, 14};
    /**
     * The tattoo tree's nodes, three columns of three: Fists (the arms), Body (the torso), Vengeance (the neck and face). Node i
     * is column i / 3, row i % 3; a row needs the one above it in its column; ink costs 1, 2, 3 by row.
     */
    public static final String[] TATTOOS = {"forearm", "upper_arm", "shoulder", "ribs", "chest", "back", "neck", "cheek", "brow"};
    public static final int FOREARM = 0, UPPER_ARM = 1, SHOULDER = 2, RIBS = 3, CHEST = 4, BACK = 5, NECK = 6, CHEEK = 7, BROW = 8;
    static final net.minecraft.resources.ResourceLocation ARMOR_ID = ProjectMinecraft.id("middle_chains"), TOUGH_ID = ProjectMinecraft.id("middle_ribs");

    public static int inkCost(int node) {
        return node % 3 + 1;
    }

    /** Whether the node above this one in its column is inked (or it's a top row). */
    public static boolean open(int tattoos, int node) {
        return node % 3 == 0 || (tattoos & (1 << (node - 1))) != 0;
    }

    /** How far they can wind their chain: four stages alone, all six with the Middle's Identity on. */
    public static int maxChains(Player p) {
        return wearsIdentity(p) ? MAX_CHAINS : SOLO_CHAINS;
    }

    /** The stages that count (show, armour, punches): past the fourth only with the Identity. */
    public static int counted(Player p) {
        return Math.min(chains(p), maxChains(p));
    }

    /** (The Middle Big Brother Identity: 1.5 part 1, phase 5.) */
    public static boolean wearsIdentity(Player p) {
        return com.slop.projectminecraft.identity.Identity.active(p) == com.slop.projectminecraft.identity.Identity.MIDDLE;
    }

    static CompoundTag data(Player p) {
        return p.getData(DATA);
    }

    public static int chains(Player p) {
        return data(p).getInt("chains");
    }

    public static int tattoos(Player p) {
        return data(p).getInt("tattoos");
    }

    public static boolean inked(Player p, int node) {
        return (tattoos(p) & (1 << node)) != 0;
    }

    static void put(ServerPlayer p, String key, int v) {
        CompoundTag t = data(p).copy();
        t.putInt(key, v);
        p.setData(DATA, t);
        sync(p);
        refresh(p);
        com.slop.projectminecraft.finger.FingerAdvancements.middle(p);
    }

    /** Their chain's armour (+1 a stage that counts) and the Ribs tattoo's toughness. */
    public static void refresh(ServerPlayer p) {
        var armor = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        var tough = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
        if (armor != null) {
            armor.removeModifier(ARMOR_ID);
            int n = counted(p);
            if (n > 0) armor.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(ARMOR_ID, n,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }
        if (tough != null) {
            tough.removeModifier(TOUGH_ID);
            if (inked(p, RIBS)) tough.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(TOUGH_ID, 1,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }
    }

    /** From the Middle's screens: ink a tattoo, erase or write a name in the Book in their hand. */
    public static void action(ServerPlayer p, com.slop.projectminecraft.network.MiddleActionPayload a) {
        switch (a.action()) {
            case com.slop.projectminecraft.network.MiddleActionPayload.TATTOO -> {
                int node = a.arg(), have = tattoos(p);
                if (node < 0 || node >= TATTOOS.length || (have & (1 << node)) != 0 || !open(have, node)) return;
                int cost = inkCost(node);
                var ink = com.slop.projectminecraft.registry.ModItems.ENHANCEMENT_INK.get();
                if (!p.isCreative()) {
                    if (p.getInventory().countItem(ink) < cost) return;
                    int left = cost;
                    for (int i = 0; i < p.getInventory().getContainerSize() && left > 0; i++) {
                        var s = p.getInventory().getItem(i);
                        if (!s.is(ink)) continue;
                        int take = Math.min(left, s.getCount());
                        s.shrink(take);
                        left -= take;
                    }
                }
                setTattoos(p, have | (1 << node));
                p.level().playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_TATTOO.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.0f);
            }
            case com.slop.projectminecraft.network.MiddleActionPayload.ERASE, com.slop.projectminecraft.network.MiddleActionPayload.WRITE -> {
                var book = p.getMainHandItem().is(com.slop.projectminecraft.registry.ModItems.BOOK_OF_VENGEANCE.get()) ? p.getMainHandItem() : p.getOffhandItem();
                if (!book.is(com.slop.projectminecraft.registry.ModItems.BOOK_OF_VENGEANCE.get())) return;
                if (a.action() == com.slop.projectminecraft.network.MiddleActionPayload.ERASE) VengeanceBook.erase(book, a.arg());
                else VengeanceBook.writeByHand(p, book, a.text());
            }
            default -> {}
        }
    }

    public static void setChains(ServerPlayer p, int n) {
        put(p, "chains", Math.max(0, Math.min(MAX_CHAINS, n)));
    }

    public static void setTattoos(ServerPlayer p, int bits) {
        put(p, "tattoos", bits & ((1 << TATTOOS.length) - 1));
    }

    static MiddleLookPayload look(Player p) {
        return new MiddleLookPayload(p.getId(), chains(p), tattoos(p));
    }

    public static void sync(ServerPlayer p) {
        Network.sendTo(p, look(p));
        PacketDistributor.sendToPlayersTrackingEntity(p, look(p));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sync(sp);
            refresh(sp);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sync(sp);
            refresh(sp);
        }
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Player seen && event.getEntity() instanceof ServerPlayer viewer) Network.sendTo(viewer, look(seen));
    }
}
