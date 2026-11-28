package com.slop.projectminecraft.abno.siltcurrent;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3f;

/**
 * The Siltcurrent's effects. <b>Sinking</b> (Limbus Company's): you're dragged down, slower and weaker for each stack; at
 * {@link #BURST} stacks the depth closes over you, a burst of damage through armour, and it ends. Its blows and its flood
 * give it; the Blind Obsession anchor will too. <b>Fluorescence Shard</b>: a shard of its broken tubes' light, held to you:
 * you breathe in its flood, and your blows find their mark (a chance to strike half again as hard).
 */
public final class SiltEffects {
    private SiltEffects() {}

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final DeferredHolder<MobEffect, Sinking> SINKING = EFFECTS.register("sinking", Sinking::new);
    public static final DeferredHolder<MobEffect, Fluorescence> FLUORESCENCE = EFFECTS.register("fluorescence", Fluorescence::new);
    public static final int BURST = 5;
    static final DustParticleOptions DEEP = new DustParticleOptions(new Vector3f(0.05f, 0.25f, 0.35f), 1.2f);

    /** Adds {@code n} stacks of Sinking (lasting 10 s from now); at {@link #BURST} it bursts and ends. */
    public static void sink(LivingEntity e, int n) {
        sink(e, n, null);
    }

    /** {@code by}: who drags it down (the burst is theirs: kill credit, and it can hurt the Siltcurrent). */
    public static void sink(LivingEntity e, int n, @org.jetbrains.annotations.Nullable LivingEntity by) {
        if (!(e.level() instanceof ServerLevel sl) || n <= 0 || !e.isAlive()) return;
        if (e instanceof net.minecraft.world.entity.player.Player pl && (pl.isCreative() || pl.isSpectator())) return;
        MobEffectInstance cur = e.getEffect(SINKING);
        int stacks = (cur == null ? 0 : cur.getAmplifier() + 1) + n;
        if (stacks >= BURST) {
            e.removeEffect(SINKING);
            e.invulnerableTime = 0;
            e.hurt(by != null ? com.slop.projectminecraft.registry.ModDamageTypes.source(sl, net.minecraft.world.damagesource.DamageTypes.MAGIC, null, by) : sl.damageSources().magic(),
                    6 + e.getMaxHealth() * 0.08f);
            sl.sendParticles(DEEP, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 40, 0.4, 0.6, 0.4, 0.05);
            sl.sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + e.getBbHeight(), e.getZ(), 40, 0.5, 0.2, 0.5, 0.2);
            sl.playSound(null, e.getX(), e.getY(), e.getZ(), com.slop.projectminecraft.registry.ModSounds.SILT_DIVE.get(), SoundSource.HOSTILE, 0.8f, 1.5f);
            if (e instanceof ServerPlayer p)
                p.displayClientMessage(Component.literal("The depth closes over you (Sinking burst)").withStyle(ChatFormatting.DARK_AQUA), true);
            BlindResonance.burstNear(sl, e);
            return;
        }
        e.addEffect(new MobEffectInstance(SINKING, 200, stacks - 1));
        if (e instanceof ServerPlayer p)
            p.displayClientMessage(Component.literal("Sinking " + stacks + "/" + BURST + ": slowed and weakened; at " + BURST + " it bursts")
                    .withStyle(ChatFormatting.DARK_AQUA), true);
    }

    public static final class Sinking extends MobEffect {
        Sinking() {
            super(MobEffectCategory.HARMFUL, 0x1B4F6B);
            addAttributeModifier(Attributes.MOVEMENT_SPEED, ProjectMinecraft.id("effect.sinking.speed"), -0.08, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            addAttributeModifier(Attributes.ATTACK_DAMAGE, ProjectMinecraft.id("effect.sinking.damage"), -0.08, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 6 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amplifier) {
            if (e.level() instanceof ServerLevel sl)
                sl.sendParticles(DEEP, e.getX(), e.getY() + 0.2, e.getZ(), 1 + amplifier, 0.3, 0.1, 0.3, 0);
            return true;
        }
    }

    public static final class Fluorescence extends MobEffect {
        Fluorescence() {
            super(MobEffectCategory.BENEFICIAL, 0x3CFFEE);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 10 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amplifier) {
            if (e.level() instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.GLOW, e.getX(), e.getY() + e.getBbHeight() * 0.7, e.getZ(), 1, 0.3, 0.3, 0.3, 0);
            return true;
        }
    }

    /** Fluorescence: one blow in five lands half again as hard (Poise). */
    @SubscribeEvent
    public static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof LivingEntity a) || a == e.getEntity() || !a.hasEffect(FLUORESCENCE)) return;
        if (a.getRandom().nextFloat() >= 0.2f) return;
        e.setAmount(e.getAmount() * 1.5f);
        if (a.level() instanceof ServerLevel sl) {
            LivingEntity v = e.getEntity();
            sl.sendParticles(ParticleTypes.CRIT, v.getX(), v.getY() + v.getBbHeight() * 0.6, v.getZ(), 12, 0.4, 0.4, 0.4, 0.3);
            sl.playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.4f);
        }
    }
}
