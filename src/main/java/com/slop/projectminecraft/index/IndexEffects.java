package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** <b>Erosion</b>: harm over time, and every hit hurts more, by its level. <b>Locked</b>: their next blow never lands. */
public final class IndexEffects {
    private IndexEffects() {}

    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final int MOST = 8, LASTS = 240;
    public static final float MORE = 0.05f;

    public static final DeferredHolder<MobEffect, MobEffect> EROSION = EFFECTS.register("erosion", () -> new MobEffect(MobEffectCategory.HARMFUL, 0x16306E, ParticleTypes.SQUID_INK) {
        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amp) {
            return duration % 40 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amp) {
            if (e.level() instanceof ServerLevel) e.hurt(e.damageSources().magic(), 0.5f + 0.25f * amp);
            return true;
        }
    });
    public static final DeferredHolder<MobEffect, MobEffect> LOCKED = EFFECTS.register("index_lock", () -> new MobEffect(MobEffectCategory.HARMFUL, 0xCDB468) {});

    public static int erosion(LivingEntity e) {
        MobEffectInstance i = e.getEffect(EROSION);
        return i == null ? 0 : i.getAmplifier() + 1;
    }

    public static void erode(LivingEntity e, int n) {
        if (n <= 0 || !e.isAlive() || e instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        e.addEffect(new MobEffectInstance(EROSION, LASTS, Math.min(MOST, erosion(e) + n) - 1));
    }

    /** {@code n} less of it. */
    static void ease(LivingEntity e, int n) {
        MobEffectInstance i = e.getEffect(EROSION);
        if (i == null) return;
        int left = i.getAmplifier() + 1 - n;
        e.removeEffect(EROSION);
        if (left > 0) e.addEffect(new MobEffectInstance(EROSION, i.getDuration(), left - 1));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingIncomingDamageEvent e) {
        LivingEntity t = e.getEntity();
        if (e.getSource().getEntity() instanceof LivingEntity by && by != t) {
            if (by.hasEffect(LOCKED)) {
                by.removeEffect(LOCKED);
                e.setCanceled(true);
                by.level().playSound(null, by.blockPosition(), ModSounds.INDEX_CHAIN_SNAP.get(), SoundSource.PLAYERS, 1.1f, 0.9f);
                if (by instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("msg.projectminecraft.index.locked").withStyle(ChatFormatting.GOLD), true);
                return;
            }
        }
        int n = erosion(t);
        if (n > 0 && e.getSource().getEntity() != null) e.setAmount(e.getAmount() * (1 + MORE * n));
    }
}
