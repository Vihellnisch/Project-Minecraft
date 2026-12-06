package com.slop.projectminecraft.abno.toad;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Cavernous Wailing's workings, worn and held:
 * <ul>
 * <li>The suit (crown, suit, leggings, boots), each piece: -15% White, -10% Red, -8% Black; Pale untouched.</li>
 * <li>Tear Film (the suit): while something shields you (absorption: a Blubberbubble, a golden apple), blows hurt you a quarter
 * less.</li>
 * <li>Blubberbubble: while it holds, whoever strikes you Sinks ({@link #BUBBLE_SINK}); whoever pops it Sinks deeper
 * ({@link #POP_SINK}).</li>
 * <li>The gift, Melted Eyeball (worn under your eye): a heavy blow on you, and you steel yourself (Resistance) while it weakens
 * and slows whoever struck it ({@link #GIFT_COOLDOWN}); and your blows add a Tremor.</li>
 * </ul>
 */
public final class CavernousGear {
    private CavernousGear() {
    }

    public static final int BUBBLE_TICKS = 400, BUBBLE_SINK = 1, POP_SINK = 3, GIFT_COOLDOWN = 200;
    public static final float TEAR_FILM = 0.75f, HEAVY = 5f;
    /** Who last struck each bubbled creature (they pop it). */
    static final Map<UUID, UUID> LAST_HIT = new java.util.concurrent.ConcurrentHashMap<>();
    static final Map<UUID, Long> GIFT_USED = new java.util.concurrent.ConcurrentHashMap<>();

    public static void clearStatics() {
        LAST_HIT.clear();
        GIFT_USED.clear();
        SWING.clear();
    }

    static int pieces(LivingEntity e) {
        return (e.getItemBySlot(EquipmentSlot.HEAD).is(ToadItems.CROWN.get()) ? 1 : 0) + (e.getItemBySlot(EquipmentSlot.CHEST).is(ToadItems.SUIT.get()) ? 1 : 0)
                + (e.getItemBySlot(EquipmentSlot.LEGS).is(ToadItems.LEGGINGS.get()) ? 1 : 0) + (e.getItemBySlot(EquipmentSlot.FEET).is(ToadItems.BOOTS.get()) ? 1 : 0);
    }

    /** Someone on your side (yourself, another player, what you've tamed): the bubble's burst spares them. */
    static boolean ally(Player p, LivingEntity e) {
        if (e == p || e instanceof Player) return true;
        return e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID());
    }

    public static boolean wearsGift(Player p) {
        return com.slop.projectminecraft.abno.GiftSlots.has(p, ToadItems.MELTED_EYEBALL.get());
    }

    /** A Blubberbubble broke: whoever broke it Sinks deeper. */
    static void popped(LivingEntity e) {
        if (!(e.level() instanceof ServerLevel sl)) return;
        ToadFx.drops(sl, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 30, e.getBbWidth() * 0.6, e.getBbHeight() * 0.4, e.getBbWidth() * 0.6, 0.22);
        ToadFx.bubbles(sl, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 10, e.getBbWidth() * 0.6, e.getBbHeight() * 0.4, e.getBbWidth() * 0.6);
        sl.playSound(null, e.getX(), e.getY(), e.getZ(), com.slop.projectminecraft.registry.ModSounds.CW_BUBBLE_POP.get(), SoundSource.PLAYERS, 1.6f, 1f);
        UUID by = LAST_HIT.remove(e.getUUID());
        if (by != null && sl.getEntity(by) instanceof LivingEntity a && a.isAlive())
            com.slop.projectminecraft.abno.siltcurrent.SiltEffects.sink(a, POP_SINK, e);
    }

    /** How charged a swing with the maul was (read in its hurtEnemy: by then the charge is spent). */
    static final Map<UUID, Float> SWING = new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    public static void onAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) {
        if (e.getEntity().getMainHandItem().getItem() instanceof CavernousWailing) SWING.put(e.getEntity().getUUID(), e.getEntity().getAttackStrengthScale(0.5f));
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        DamageSource src = e.getSource();
        if (v.level().isClientSide) return;
        // (this fires before i-frames and shields: what they'd stop does nothing here)
        boolean stopped = v.invulnerableTime > 10 && !src.is(DamageTypeTags.BYPASSES_COOLDOWN) || v.isDamageSourceBlocked(src);
        // the gift: your blows add a Tremor
        if (!stopped && src.getEntity() instanceof Player a && src.getDirectEntity() == a && a != v && !ToadEffects.bursting && wearsGift(a)) ToadEffects.addTremor(v, 1);
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypes.STARVE) || src.is(DamageTypes.DROWN)) return;
        if (stopped) return;
        if (src.getEntity() == null) LAST_HIT.remove(v.getUUID());
        // the bubble: whoever strikes it Sinks
        if (v.hasEffect(ToadEffects.BLUBBERBUBBLE) && src.getEntity() instanceof LivingEntity a && a != v) {
            LAST_HIT.put(v.getUUID(), a.getUUID());
            com.slop.projectminecraft.abno.siltcurrent.SiltEffects.sink(a, BUBBLE_SINK, v);
        }
        // the gift: a heavy blow, and you steel yourself; it weakens what struck you
        if (v instanceof ServerPlayer p && wearsGift(p) && e.getAmount() >= HEAVY && src.getEntity() instanceof LivingEntity a && a != p) {
            long now = p.level().getGameTime();
            Long last = GIFT_USED.get(p.getUUID());
            if (last == null || now - last >= GIFT_COOLDOWN) {
                GIFT_USED.put(p.getUUID(), now);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 0, false, false, true));
                a.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0, false, false, true), p);
                a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 0, false, false, true), p);
                ToadFx.drops((ServerLevel) p.level(), p.getX(), p.getEyeY(), p.getZ(), 8, 0.25, 0.2, 0.25, 0.06);
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.slop.projectminecraft.registry.ModSounds.CW_GIFT.get(), SoundSource.PLAYERS, 1.2f, 1f);
                e.setAmount(e.getAmount() * 0.8f);
            }
        }
        int n = pieces(v);
        if (n > 0) {
            boolean black = src.is(DamageTypes.WITHER) || src.is(DamageTypes.WITHER_SKULL);
            boolean white = src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC);
            boolean pale = !white && !black && src.is(DamageTypeTags.BYPASSES_ARMOR);
            float k = pale ? 1f : black ? 1f - 0.08f * n : white ? 1f - 0.15f * n : 1f - 0.10f * n;
            e.setAmount(e.getAmount() * k);
        }
        // Tear Film: shielded, you take a quarter less
        if (v.getItemBySlot(EquipmentSlot.CHEST).is(ToadItems.SUIT.get()) && v.getAbsorptionAmount() > 0) e.setAmount(e.getAmount() * TEAR_FILM);
    }
}
