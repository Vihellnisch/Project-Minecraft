package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.network.RifleBackPayload;
import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Magic Bullet on the back: on the hotbar but not in either hand. Clients can't see each other's hotbars, so it's synced. */
public final class RifleSling {
    private RifleSling() {}

    static final Map<UUID, Boolean> SLUNG = new HashMap<>();

    public static boolean slung(Player p) {
        if (p.getMainHandItem().is(ModItems.MAGIC_BULLET.get()) || p.getOffhandItem().is(ModItems.MAGIC_BULLET.get())) return false;
        for (int i = 0; i < 9; i++) if (p.getInventory().getItem(i).is(ModItems.MAGIC_BULLET.get())) return true;
        return false;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 5 != 0) return;
        boolean now = slung(p);
        Boolean was = SLUNG.put(p.getUUID(), now);
        if (was == null ? now : was != now) PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new RifleBackPayload(p.getId(), now));
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer other)
            PacketDistributor.sendToPlayer(viewer, new RifleBackPayload(other.getId(), slung(other)));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        SLUNG.remove(e.getEntity().getUUID());
    }

    /** A fresh entity id after respawn or a dimension change: send it again on the next tick. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        SLUNG.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        SLUNG.remove(e.getEntity().getUUID());
    }
}
