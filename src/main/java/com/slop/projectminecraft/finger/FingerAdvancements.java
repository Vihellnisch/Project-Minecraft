package com.slop.projectminecraft.finger;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.middle.Middle;
import com.slop.projectminecraft.pinky.JinGang;
import com.slop.projectminecraft.pinky.PinkyData;
import com.slop.projectminecraft.ring.Membership;
import com.slop.projectminecraft.ring.Ring;
import com.slop.projectminecraft.thumb.Respect;
import com.slop.projectminecraft.thumb.ThumbGear;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The five Fingers' advancements (data/projectminecraft/advancement/&lt;finger&gt;, written by tools/gen_finger_advancements.py), all given
 * from code. What a player's standing with a Finger says they've done is looked at whenever that changes and when they join, so whoever
 * did it before there were any gets it too; the rest when it happens. (The Index's own look: index/IndexAdvancements.)
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID)
public final class FingerAdvancements {
    private FingerAdvancements() {}

    /** "finger/name"; its tab comes with it. */
    public static void grant(ServerPlayer p, String what) {
        award(p, what.substring(0, what.indexOf('/')) + "/root");
        award(p, what);
    }

    public static void award(ServerPlayer p, String what) {
        AdvancementHolder a = p.server.getAdvancements().get(ProjectMinecraft.id(what));
        if (a != null) p.getAdvancements().award(a, "done");
    }

    static void grant(ServerPlayer p, boolean done, String what) {
        if (done) grant(p, what);
    }

    public static void middle(ServerPlayer p) {
        CompoundTag t = p.getData(Middle.DATA);
        int chains = t.getInt("chains"), inked = Integer.bitCount(t.getInt("tattoos")), beaten = t.getInt("beaten");
        grant(p, t.getInt("grudge") > 0, "middle/written");
        grant(p, t.getInt("grudge") >= 5, "middle/five");
        grant(p, beaten > 0, "middle/ricardo");
        grant(p, beaten > 1, "middle/again");
        grant(p, chains > 0, "middle/chain");
        grant(p, chains >= Middle.SOLO_CHAINS, "middle/full");
        grant(p, chains >= Middle.MAX_CHAINS, "middle/six");
        grant(p, inked > 0, "middle/ink");
        grant(p, inked >= Middle.TATTOOS.length, "middle/inked");
    }

    public static void thumb(ServerPlayer p) {
        CompoundTag t = p.getData(Respect.DATA);
        int n = Respect.infractions(p), wins = t.getInt("wins"), spares = t.getInt("spares");
        boolean beaten = Respect.beaten(p);                                          // (no Infractions to be had after that)
        grant(p, n > 0 || beaten, "thumb/slight");
        grant(p, n >= Respect.ON_SIGHT || beaten, "thumb/sight");
        grant(p, n >= Respect.MAX || beaten, "thumb/five");
        grant(p, wins > 0, "thumb/finish");
        grant(p, spares > 0, "thumb/spare");
        grant(p, wins + spares > 1, "thumb/round");
    }

    public static void ring(ServerPlayer p) {
        int coils = Membership.coils(p);
        grant(p, coils > 0, "ring/student");
        grant(p, coils > 1, "ring/docent");
        grant(p, coils > 2, "ring/maestro");
        grant(p, Membership.cracked(p), "ring/cracked");
    }

    public static void pinky(ServerPlayer p) {
        grant(p, PinkyData.noticed(p), "pinky/root");
        grant(p, PinkyData.orders(p) > 0, "pinky/orders");
        grant(p, PinkyData.found(p), "pinky/teacher");
        grant(p, PinkyData.visits(p) > 0, "pinky/heard");
        grant(p, PinkyData.beaten(p), "pinky/yield");
        grant(p, JinGang.eaten(p), "pinky/bolus");
        grant(p, JinGang.tier(p) >= JinGang.MAX_TIER, "pinky/jingang");
    }

    /** An Identity in their PDA. */
    public static void synced(ServerPlayer p) {
        int have = Identity.synced(p);
        grant(p, (have & 1 << Identity.MIDDLE) != 0, "middle/brother");
        grant(p, (have & 1 << Identity.THUMB) != 0, "thumb/capo");
        grant(p, (have & 1 << Identity.RING) != 0, "ring/teacher");
        grant(p, (have & 1 << Identity.PINKY) != 0, "pinky/lord");
        grant(p, (have & 1 << Identity.INDEX) != 0, "index/messenger");
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        middle(p);
        thumb(p);
        ring(p);
        pinky(p);
        synced(p);
    }

    @SubscribeEvent
    static void onEquip(LivingEquipmentChangeEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getSlot().isArmor()) return;
        if (ThumbGear.fullSuit(p)) grant(p, "thumb/suit");
        if (Ring.suitPieces().stream().allMatch(i -> p.getItemBySlot(i.get().getEquipmentSlot()).is(i.get()))) grant(p, "ring/suit");
    }
}
