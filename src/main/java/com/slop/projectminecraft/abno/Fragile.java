package com.slop.projectminecraft.abno;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Fragile: takes 25% more damage for every level (from his Ruthless Bullets, and in his Dark Flame). */
public final class Fragile extends MobEffect {
    public static final DeferredHolder<MobEffect, Fragile> EFFECT = DarkFlame.FRAGILE;

    Fragile() {
        super(MobEffectCategory.HARMFUL, 0x7A6A8C);
    }

    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof Freischutz) return; // his fight counts it on the stagger bar (not twice)
        var i = e.getEntity().getEffect(EFFECT);
        if (i != null) e.setAmount(e.getAmount() * (1 + 0.25f * (i.getAmplifier() + 1)));
    }
}
