package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.DarkFlamePayload;
import com.slop.projectminecraft.registry.ModDamageTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Dark Flame burn: burns like fire, a point of damage a second for every level (Dark Flame 5 burns 5 a second), and it burns
 * anything: the damage (data/projectminecraft/damage_type/dark_flame.json) is not fire, so nothing is immune, and it goes through
 * armour, enchantments and Resistance. Everyone sees it: the entity burns in black and blue flames (synced: DarkFlamePayload).
 */
public final class DarkFlame extends MobEffect {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final DeferredHolder<MobEffect, DarkFlame> EFFECT = EFFECTS.register("dark_flame", DarkFlame::new);
    /** Registered here so it's in before the registry closes (see Fragile). */
    public static final DeferredHolder<MobEffect, Fragile> FRAGILE = EFFECTS.register("fragile", Fragile::new);
    /** Der Fluchschütze's Bleed (see Bleed). */
    public static final DeferredHolder<MobEffect, Bleed> BLEED = EFFECTS.register("bleed", Bleed::new);

    DarkFlame() {
        super(MobEffectCategory.HARMFUL, 0x1E3A9A);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity e, int amplifier) {
        if (!e.level().isClientSide) e.hurt(ModDamageTypes.source(e.level(), ModDamageTypes.DARK_FLAME, null, burner(e)),
                (amplifier + 1) * com.slop.projectminecraft.Config.DF_DAMAGE.get().floatValue());
        return true;
    }

    static final String BY = "projectminecraft:dark_flame_by";

    /** Who lit it (credited with the kill), if they're still around. */
    static net.minecraft.world.entity.Entity burner(LivingEntity e) {
        var tag = e.getPersistentData();
        if (!tag.hasUUID(BY) || !(e.level() instanceof net.minecraft.server.level.ServerLevel sl)) return null;
        var by = sl.getEntity(tag.getUUID(BY));
        return by == e ? null : by;
    }

    /** As {@link #set(LivingEntity, int, int)}, {@code by} credited with what the burn does. */
    public static void set(LivingEntity e, int level, int ticks, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity by) {
        credit(e, by);
        set(e, level, ticks);
    }

    /** As {@link #stack(LivingEntity, int, int)}, {@code by} credited with what the burn does. */
    public static void stack(LivingEntity e, int cap, int ticks, @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity by) {
        credit(e, by);
        stack(e, cap, ticks);
    }

    static void credit(LivingEntity e, net.minecraft.world.entity.Entity by) {
        if (e.level().isClientSide) return;
        if (by == null || by == e) e.getPersistentData().remove(BY);
        else e.getPersistentData().putUUID(BY, by.getUUID());
    }

    /** The level burning on it now (0: none). */
    public static int level(LivingEntity e) {
        MobEffectInstance i = e.getEffect(EFFECT);
        return i == null ? 0 : i.getAmplifier() + 1;
    }

    /** At least this level, burning at least this long (a higher level already on it stays). */
    public static void set(LivingEntity e, int level, int ticks) {
        burn(e, Math.max(level(e), level), ticks);
    }

    /** One more level, up to {@code cap} (a higher level already on it stays). */
    public static void stack(LivingEntity e, int cap, int ticks) {
        int now = level(e);
        burn(e, Math.max(now, Math.min(cap, now + 1)), ticks);
    }

    static void burn(LivingEntity e, int level, int ticks) {
        if (e.level().isClientSide || level <= 0) return;
        MobEffectInstance old = e.getEffect(EFFECT);
        int t = Math.max(ticks, old == null ? 0 : old.getDuration());
        if (old != null) e.removeEffect(EFFECT);
        e.addEffect(new MobEffectInstance(EFFECT, t, Math.min(level, 255) - 1, false, true, true));
        sync(e, level);
    }

    static void sync(LivingEntity e, int level) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(e, new DarkFlamePayload(e.getId(), level));
    }

    @SubscribeEvent
    public static void onRemove(MobEffectEvent.Remove e) {
        if (e.getEffect().is(EFFECT.getKey()) && !e.getEntity().level().isClientSide) sync(e.getEntity(), 0);
    }

    @SubscribeEvent
    public static void onExpire(MobEffectEvent.Expired e) {
        if (e.getEffectInstance() != null && e.getEffectInstance().getEffect().is(EFFECT.getKey()) && !e.getEntity().level().isClientSide) sync(e.getEntity(), 0);
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof LivingEntity t && level(t) > 0)
            PacketDistributor.sendToPlayer(viewer, new DarkFlamePayload(t.getId(), level(t)));
    }
}
