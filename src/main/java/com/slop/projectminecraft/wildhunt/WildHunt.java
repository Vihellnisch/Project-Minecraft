package com.slop.projectminecraft.wildhunt;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.GhostPayload;
import com.slop.projectminecraft.network.Network;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Wild Hunt (1.4): its registry pieces and the per-player flags.
 * <ul>
 * <li>The ghost effect: the Wild Hunt's look (grey, violet-rimmed, smoking; GhostLayer) that any mob or player can wear. Mob
 * effects on mobs aren't synced to clients, so who wears it is sent ({@link GhostPayload}) to everyone tracking them.</li>
 * <li>Flags, kept on the player through death: met Limbus (the bus came for Vergilius while they were near) and the Wild Hunt
 * rescue done.</li>
 * </ul>
 */
public final class WildHunt {
    private WildHunt() {}

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final DeferredHolder<MobEffect, MobEffect> GHOST = EFFECTS.register("wild_hunt_ghost",
            () -> new MobEffect(MobEffectCategory.NEUTRAL, 0x8A5CC8, ParticleTypes.SMOKE) {});

    static final String MET_LIMBUS = "ProjectMinecraftMetLimbus", RESCUE_DONE = "ProjectMinecraftWildHuntDone";

    // ------------------------------------------------------------------ the ghost look

    public static boolean isGhost(LivingEntity e) {
        return e.hasEffect(GHOST);
    }

    /** Makes them a ghost of the hunt for {@code ticks} (-1: for good), and tells the clients that can see them. */
    public static void makeGhost(LivingEntity e, int ticks) {
        e.addEffect(new MobEffectInstance(GHOST, ticks, 0, false, true, false));
    }

    @SubscribeEvent
    public static void onAdded(MobEffectEvent.Added event) {
        if (is(event.getEffectInstance()) && !event.getEntity().level().isClientSide)
            Network.sendTracking(event.getEntity(), new GhostPayload(event.getEntity().getId(), true));
    }

    @SubscribeEvent
    public static void onRemoved(MobEffectEvent.Remove event) {
        if (is(event.getEffectInstance()) && !event.getEntity().level().isClientSide)
            Network.sendTracking(event.getEntity(), new GhostPayload(event.getEntity().getId(), false));
    }

    @SubscribeEvent
    public static void onExpired(MobEffectEvent.Expired event) {
        if (is(event.getEffectInstance()) && !event.getEntity().level().isClientSide)
            Network.sendTracking(event.getEntity(), new GhostPayload(event.getEntity().getId(), false));
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity e && isGhost(e) && event.getEntity() instanceof ServerPlayer sp)
            Network.sendTo(sp, new GhostPayload(e.getId(), true));
    }

    private static boolean is(MobEffectInstance i) {
        if (i == null) return false;
        Holder<MobEffect> h = i.getEffect();
        return h.is(GHOST.getKey());
    }

    // ------------------------------------------------------------------ flags

    static CompoundTag kept(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static boolean metLimbus(Player p) {
        return kept(p).getBoolean(MET_LIMBUS);
    }

    /** They've seen the bus (it came for Vergilius while they were near): the Wild Hunt can find them in a storm now. */
    public static void setMetLimbus(Player p) {
        if (!metLimbus(p)) ProjectMinecraft.LOGGER.debug("{} has met Limbus", p.getName().getString());
        kept(p).putBoolean(MET_LIMBUS, true);
    }

    public static boolean rescueDone(Player p) {
        return kept(p).getBoolean(RESCUE_DONE);
    }

    public static void setRescueDone(Player p, boolean done) {
        kept(p).putBoolean(RESCUE_DONE, done);
    }
}
