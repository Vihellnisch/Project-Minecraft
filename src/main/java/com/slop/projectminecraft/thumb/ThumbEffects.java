package com.slop.projectminecraft.thumb;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModDamageTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Thumb's effects. <b>Burn</b>, as Limbus Company has it: a potency (how hard it burns, the amplifier plus one) and a
 * count (how long, here one second a count). Each second it does {@link #PER_SEC} + {@link #PER_POT} per potency, through
 * armour. It isn't fire: water doesn't put it out and nothing is immune, but Fire Resistance halves it. Fresh Burn adds its
 * potency (up to {@link #MAX_POT}) and its count (up to {@link #MAX_COUNT}).
 */
public final class ThumbEffects {
    private ThumbEffects() {
    }

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final DeferredHolder<MobEffect, Burn> BURN = EFFECTS.register("burn", Burn::new);
    public static final int MAX_POT = 10, MAX_COUNT = 15;
    public static final float PER_SEC = 0.5f, PER_POT = 0.3f;

    public static int burn(LivingEntity e) {
        MobEffectInstance cur = e.getEffect(BURN);
        return cur == null ? 0 : cur.getAmplifier() + 1;
    }

    /** Adds {@code potency} Burn and {@code count} seconds of it to {@code e} (either may be 0, but not both). */
    public static void burn(LivingEntity e, int potency, int count) {
        if (!(e.level() instanceof ServerLevel) || !e.isAlive() || (potency <= 0 && count <= 0)) return;
        MobEffectInstance cur = e.getEffect(BURN);
        int pot = Math.min(MAX_POT, burn(e) + Math.max(0, potency));
        if (pot <= 0) return;                                            // count alone does nothing without a fire to feed
        int secs = Math.min(MAX_COUNT, (cur == null ? 0 : (cur.getDuration() + 19) / 20) + Math.max(cur == null ? 1 : 0, count));
        e.addEffect(new MobEffectInstance(BURN, secs * 20, pot - 1, false, true, true));
    }

    public static final class Burn extends MobEffect {
        Burn() {
            super(MobEffectCategory.HARMFUL, 0xE0561C);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amp) {
            return duration % 5 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amp) {
            if (!(e.level() instanceof ServerLevel sl)) return true;
            int d = e.getEffect(BURN) == null ? 0 : e.getEffect(BURN).getDuration();
            sl.sendParticles(ParticleTypes.SMALL_FLAME, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 1 + amp / 3,
                    e.getBbWidth() * 0.4, e.getBbHeight() * 0.3, e.getBbWidth() * 0.4, 0.01);
            if (d % 20 != 0) return true;
            float dmg = PER_SEC + PER_POT * (amp + 1);
            if (e.hasEffect(MobEffects.FIRE_RESISTANCE)) dmg *= 0.5f;
            sl.sendParticles(ParticleTypes.SMOKE, e.getX(), e.getY() + e.getBbHeight() * 0.8, e.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
            // (a tick of Burn neither waits out nor sets the i-frames: combos still land, and it still lands in combos)
            int frames = e.invulnerableTime;
            e.invulnerableTime = 0;
            e.hurt(ModDamageTypes.source(sl, ModDamageTypes.BURN, null, null), dmg);
            e.invulnerableTime = frames;
            return true;
        }
    }
}
