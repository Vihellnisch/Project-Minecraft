package com.slop.projectminecraft.abno.toad;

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
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3f;

/**
 * Cavernous Wailing's effects (Limbus Company's):
 * <ul>
 * <li><b>Tremor</b>: stacks (its amplifier is the stacks less one). It does nothing by itself; a <b>Tremor Burst</b> shakes it
 * loose, a blow of {@link #BURST_BASE} + {@link #BURST_PER} for each stack, and halves it.</li>
 * <li><b>Gloominess</b> (Hong Lu's burst leaves it): Offense and Defense Level Down, less armour and weaker blows.</li>
 * <li><b>Blubberbubble</b> (Sinclair's): a bubble of resin round you that takes blows for you (absorption, as vanilla's); while it
 * holds, whoever strikes you Sinks; when it pops, whoever popped it Sinks deeper (CavernousGear).</li>
 * </ul>
 */
public final class ToadEffects {
    private ToadEffects() {
    }

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final DeferredHolder<MobEffect, Tremor> TREMOR = EFFECTS.register("tremor", Tremor::new);
    public static final DeferredHolder<MobEffect, Gloominess> GLOOMINESS = EFFECTS.register("gloominess", Gloominess::new);
    public static final DeferredHolder<MobEffect, Blubberbubble> BLUBBERBUBBLE = EFFECTS.register("blubberbubble", Blubberbubble::new);
    public static final int MAX_TREMOR = 15, TREMOR_TICKS = 400;
    public static final float BURST_BASE = 3, BURST_PER = 1.5f;
    /** True while a Tremor Burst's own blow lands (so blows that add Tremor don't add it back). */
    static boolean bursting;

    /** Whether a Tremor Burst's own blow is landing right now. */
    public static boolean bursting() {
        return bursting;
    }
    static final DustParticleOptions RESIN = new DustParticleOptions(new Vector3f(0.24f, 0.38f, 0.88f), 1.3f);

    public static int tremor(LivingEntity e) {
        MobEffectInstance cur = e.getEffect(TREMOR);
        return cur == null ? 0 : cur.getAmplifier() + 1;
    }

    /** Adds {@code n} stacks of Tremor (up to {@link #MAX_TREMOR}, lasting {@link #TREMOR_TICKS} from now). */
    public static void addTremor(LivingEntity e, int n) {
        if (!(e.level() instanceof ServerLevel) || n <= 0 || !e.isAlive()) return;
        int stacks = Math.min(MAX_TREMOR, tremor(e) + n);
        e.addEffect(new MobEffectInstance(TREMOR, TREMOR_TICKS, stacks - 1, false, false, true));
    }

    /** A Tremor Burst on {@code e} (by {@code by}): a blow for its stacks, which it halves. Returns the damage dealt (0: no Tremor). */
    public static float tremorBurst(LivingEntity e, LivingEntity by) {
        return tremorBurst(e, by, 1);
    }

    /** ...its blow times {@code scale} (a move that sets off several in a row). */
    public static float tremorBurst(LivingEntity e, LivingEntity by, float scale) {
        if (!(e.level() instanceof ServerLevel sl) || !e.isAlive()) return 0;
        int stacks = tremor(e);
        if (stacks <= 0) return 0;
        float dmg = (BURST_BASE + BURST_PER * stacks) * scale;
        e.removeEffect(TREMOR);
        if (stacks / 2 > 0) e.addEffect(new MobEffectInstance(TREMOR, TREMOR_TICKS, stacks / 2 - 1, false, false, true));
        e.invulnerableTime = 0;
        bursting = true;
        try {
            e.hurt(by instanceof net.minecraft.world.entity.player.Player p ? sl.damageSources().playerAttack(p) : sl.damageSources().mobAttack(by), dmg);
        } finally {
            bursting = false;
        }
        ToadFx.tremorBurst(sl, e, stacks);
        sl.playSound(null, e.getX(), e.getY(), e.getZ(), com.slop.projectminecraft.registry.ModSounds.CW_TREMOR_BURST.get(), SoundSource.PLAYERS, 1.2f, 1f);
        if (by instanceof ServerPlayer p)
            p.displayClientMessage(Component.literal("Tremor Burst: " + stacks + " stacks, " + String.format("%.1f", dmg) + " damage").withStyle(ChatFormatting.BLUE), true);
        return dmg;
    }

    /** Tremor: nothing by itself, only shaking dust off you now and then. */
    public static final class Tremor extends MobEffect {
        Tremor() {
            super(MobEffectCategory.HARMFUL, 0x5E5C63);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amp) {
            return duration % 20 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amp) {
            if (e.level() instanceof ServerLevel sl)
                ToadFx.tremble(sl, e, 1 + amp / 4);
            return true;
        }
    }

    /** Gloominess: Offense and Defense Level Down. */
    public static final class Gloominess extends MobEffect {
        Gloominess() {
            super(MobEffectCategory.HARMFUL, 0x1A2E8F);
            addAttributeModifier(Attributes.ARMOR, ProjectMinecraft.id("gloominess_armor"), -4, AttributeModifier.Operation.ADD_VALUE);
            addAttributeModifier(Attributes.ATTACK_DAMAGE, ProjectMinecraft.id("gloominess_attack"), -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amp) {
            return duration % 12 == 0;
        }

        /** Resin weeps off its head. */
        @Override
        public boolean applyEffectTick(LivingEntity e, int amp) {
            if (e.level() instanceof ServerLevel sl)
                ToadFx.drops(sl, e.getX(), e.getY() + e.getBbHeight() * 0.95, e.getZ(), 1, e.getBbWidth() * 0.3, 0.05, e.getBbWidth() * 0.3, 0.01);
            return true;
        }
    }

    /** Blubberbubble: 4 absorption a level, gone when it's broken (as vanilla's Absorption). */
    public static final class Blubberbubble extends MobEffect {
        Blubberbubble() {
            super(MobEffectCategory.BENEFICIAL, 0x3C62E0);
            addAttributeModifier(Attributes.MAX_ABSORPTION, ProjectMinecraft.id("blubberbubble"), 4, AttributeModifier.Operation.ADD_VALUE);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amp) {
            return true;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amp) {
            if (e.level().isClientSide) return true;
            if (e.getAbsorptionAmount() <= 0) {
                CavernousGear.popped(e);
                return false;
            }
            if (e.tickCount % 8 == 0 && e.level() instanceof ServerLevel sl)
                ToadFx.bubbles(sl, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 2, e.getBbWidth() * 0.7, e.getBbHeight() * 0.5, e.getBbWidth() * 0.7);
            return true;
        }

        @Override
        public void onEffectStarted(LivingEntity e, int amp) {
            super.onEffectStarted(e, amp);
            e.setAbsorptionAmount(Math.max(e.getAbsorptionAmount(), 4 * (amp + 1)));
        }
    }
}
