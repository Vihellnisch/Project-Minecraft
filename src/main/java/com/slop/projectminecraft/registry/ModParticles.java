package com.slop.projectminecraft.registry;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModParticles {
    private ModParticles() {}

    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, ProjectMinecraft.MODID);

    /** A bubble of Enkephalin rising in a tank (its y speed is the height it pops at). */
    /** Dark Flame: black fire with a blue rim (the trail of his bullets). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DARK_FLAME = PARTICLES.register("dark_flame", () -> new SimpleParticleType(false));
    /** Cavernous Wailing's own (client/abno/ToadParticles; sprites by tools/gen_toad_fx.py). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TREMOR_SPIKE = PARTICLES.register("tremor_spike", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TREMOR_BURST = PARTICLES.register("tremor_burst", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TREMOR_WAVE = PARTICLES.register("tremor_wave", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STUN_STAR = PARTICLES.register("stun_star", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CROAK_RING = PARTICLES.register("croak_ring", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CROAK_HIT = PARTICLES.register("croak_hit", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> RESIN_DROP = PARTICLES.register("resin_drop", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> RESIN_BUBBLE = PARTICLES.register("resin_bubble", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ENKEPHALIN_BUBBLE = PARTICLES.register("enkephalin_bubble", () -> new SimpleParticleType(false));
}
