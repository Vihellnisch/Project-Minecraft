package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3f;

/**
 * The Pinky's marks, as Limbus Company has them. <b>Rupture</b>: a potency (the effect's level) and a count (kept on the entity).
 * Every hit taken while it lasts tears it open: a little more damage per potency, and one count used up; at no count left it's
 * gone. Fresh Rupture adds to both.
 * <p>Jia Qiu's <b>Deathrites</b> are counted marks (the effect's level is the count) that tick down by one whenever Rupture tears
 * open on whoever bears them: <b>Halt</b> (勿動): more harm taken from the Pinky; <b>Impede</b> (掣肘): less harm dealt to them;
 * <b>Wane</b>: each tick of it bleeds a little life away. His Deathrite Deluge cashes them all in at once. <b>Bind</b>: slower
 * feet and a slower arm.
 */
public final class PinkyEffects {
    private PinkyEffects() {}

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final DeferredHolder<MobEffect, Mark> RUPTURE = EFFECTS.register("rupture", () -> new Mark(0xD8406A));
    public static final DeferredHolder<MobEffect, Mark> HALT = EFFECTS.register("halt", () -> new Mark(0xC42228)),
            IMPEDE = EFFECTS.register("impede", () -> new Mark(0xD2A032)), WANE = EFFECTS.register("wane", () -> new Mark(0x7A1018));
    public static final DeferredHolder<MobEffect, MobEffect> BIND = EFFECTS.register("bind", () -> new MobEffect(MobEffectCategory.HARMFUL, 0xB0202A) {}
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, ProjectMinecraft.id("bind_speed"), -0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.ATTACK_SPEED, ProjectMinecraft.id("bind_arm"), -0.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** Halt: more taken from the Pinky; Impede: less dealt to them; per Wane tick, this much life lost. */
    public static final float HALT_MORE = 0.15f, IMPEDE_LESS = 0.2f, WANE_BLEED = 1.5f;
    public static final int MAX_RITE = 5, RITE_LASTS = 20 * 40;

    public static final int MAX_POTENCY = 10, MAX_COUNT = 10, LASTS = 20 * 30;
    /** Damage a trigger adds, per potency. */
    public static final float PER_POTENCY = 0.5f;
    static final String COUNT = "pm_rupture_count";
    static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(0.85f, 0.25f, 0.42f), 0.7f),
            SEAL = new DustParticleOptions(new Vector3f(0.86f, 0.66f, 0.2f), 0.8f);

    public static int potency(LivingEntity e) {
        MobEffectInstance i = e.getEffect(RUPTURE);
        return i == null ? 0 : i.getAmplifier() + 1;
    }

    public static int count(LivingEntity e) {
        return e.hasEffect(RUPTURE) ? e.getPersistentData().getInt(COUNT) : 0;
    }

    /** {@code potency} and {@code count} more Rupture on {@code target} (both capped). */
    public static void rupture(LivingEntity target, int potency, int count) {
        if (!(target.level() instanceof ServerLevel sl) || !target.isAlive() || potency <= 0 && count <= 0) return;
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        int pot = Math.min(MAX_POTENCY, potency(target) + Math.max(0, potency)), cnt = Math.min(MAX_COUNT, count(target) + Math.max(1, count));
        target.getPersistentData().putInt(COUNT, cnt);
        target.addEffect(new MobEffectInstance(RUPTURE, LASTS, Math.max(0, pot - 1)));
        sl.sendParticles(PINK, target.getX(), target.getY(0.6), target.getZ(), 3 + potency, 0.3, 0.4, 0.3, 0);
    }

    // ------------------------------------------------------------------ Poise

    /**
     * Poise: yours, not theirs. A potency (the effect's level) and a count; every blow of the Lord of Hongyuan's kit has a 5% chance
     * per potency to be a crit, and a crit uses up a count.
     */
    public static final DeferredHolder<MobEffect, MobEffect> POISE = EFFECTS.register("poise", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x6FC7D8) {});
    public static final int MAX_POISE = 14;
    public static final float CRIT = 1.4f;
    static final String POISE_COUNT = "pm_poise_count";

    public static int poise(LivingEntity e) {
        MobEffectInstance i = e.getEffect(POISE);
        return i == null ? 0 : i.getAmplifier() + 1;
    }

    public static int poiseCount(LivingEntity e) {
        return e.hasEffect(POISE) ? e.getPersistentData().getInt(POISE_COUNT) : 0;
    }

    public static void poise(LivingEntity e, int potency, int count) {
        int pot = Math.min(MAX_POISE, poise(e) + potency), cnt = Math.min(MAX_COUNT, poiseCount(e) + Math.max(1, count));
        e.getPersistentData().putInt(POISE_COUNT, cnt);
        e.addEffect(new MobEffectInstance(POISE, LASTS, Math.max(0, pot - 1), false, false, true));
    }

    /** Whether this blow of {@code e}'s is a crit (a count gone if so; at none, the Poise is too). */
    public static boolean crit(LivingEntity e) {
        int pot = poise(e);
        if (pot <= 0 || e.getRandom().nextFloat() >= 0.05f * pot) return false;
        int left = poiseCount(e) - 1;
        if (left <= 0) {
            e.getPersistentData().remove(POISE_COUNT);
            e.removeEffect(POISE);
        } else e.getPersistentData().putInt(POISE_COUNT, left);
        return true;
    }

    // ------------------------------------------------------------------ Deathrites

    /** The Deathrite's count on {@code e} (0: none). */
    public static int rite(LivingEntity e, DeferredHolder<MobEffect, Mark> rite) {
        MobEffectInstance i = e.getEffect(rite);
        return i == null ? 0 : i.getAmplifier() + 1;
    }

    /** All the Deathrites' counts on {@code e}, added up. */
    public static int rites(LivingEntity e) {
        return rite(e, HALT) + rite(e, IMPEDE) + rite(e, WANE);
    }

    /** {@code n} more of a Deathrite on {@code e} (capped at MAX_RITE). */
    public static void rite(LivingEntity e, DeferredHolder<MobEffect, Mark> rite, int n) {
        if (n <= 0 || !e.isAlive() || e instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        int c = Math.min(MAX_RITE, rite(e, rite) + n);
        e.addEffect(new MobEffectInstance(rite, RITE_LASTS, c - 1));
        if (e.level() instanceof ServerLevel sl) sl.sendParticles(SEAL, e.getX(), e.getY(1.05), e.getZ(), 6, 0.25, 0.15, 0.25, 0);
    }

    /** Down by one (or gone). */
    static void tick(LivingEntity e, DeferredHolder<MobEffect, Mark> rite) {
        MobEffectInstance i = e.getEffect(rite);
        if (i == null) return;
        e.removeEffect(rite);
        if (i.getAmplifier() > 0) e.addEffect(new MobEffectInstance(rite, i.getDuration(), i.getAmplifier() - 1));
    }

    /** Every Deathrite off {@code e} (the Deluge has cashed them in). */
    public static void clearRites(LivingEntity e) {
        e.removeEffect(HALT);
        e.removeEffect(IMPEDE);
        e.removeEffect(WANE);
    }

    /** Whether {@code e} is one of the Pinky's own (Jia Qiu, Zilu, the hares). */
    public static boolean pinky(@org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity e) {
        return e instanceof JiaQiu || e instanceof Zilu || e instanceof MaoHare;
    }

    /** A hit tears Rupture open (more damage by potency, a count used up, and every Deathrite ticks down); Halt and Impede bend it. */
    static void onHurt(LivingIncomingDamageEvent e) {
        LivingEntity t = e.getEntity();
        var by = e.getSource().getEntity();
        if (pinky(by) && t.hasEffect(HALT)) e.setAmount(e.getAmount() * (1 + HALT_MORE * rite(t, HALT)));
        if (pinky(t) && by instanceof LivingEntity le && le.hasEffect(IMPEDE)) e.setAmount(e.getAmount() * (1 - IMPEDE_LESS));
        int pot = potency(t);
        if (pot <= 0 || e.getAmount() <= 0) return;
        e.setAmount(e.getAmount() + PER_POTENCY * pot);
        if (t.hasEffect(WANE)) {
            // the Wane's tick: a little more life gone with the blow
            e.setAmount(e.getAmount() + WANE_BLEED);
        }
        tick(t, HALT);
        tick(t, IMPEDE);
        tick(t, WANE);
        int left = t.getPersistentData().getInt(COUNT) - 1;
        if (t.level() instanceof ServerLevel sl) sl.sendParticles(PINK, t.getX(), t.getY(0.6), t.getZ(), 4, 0.3, 0.4, 0.3, 0.02);
        if (left <= 0) {
            t.getPersistentData().remove(COUNT);
            t.removeEffect(RUPTURE);
        } else t.getPersistentData().putInt(COUNT, left);
    }

    static void onExpired(MobEffectEvent.Expired e) {
        if (e.getEffectInstance() != null && e.getEffectInstance().is(RUPTURE)) e.getEntity().getPersistentData().remove(COUNT);
    }

    public static final class Mark extends MobEffect {
        Mark(int colour) {
            super(MobEffectCategory.HARMFUL, colour);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amp) {
            return duration % 15 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amp) {
            if (e.level() instanceof ServerLevel sl) sl.sendParticles(PINK, e.getX(), e.getY(0.5), e.getZ(), 1, 0.3, 0.4, 0.3, 0);
            return true;
        }
    }
}
