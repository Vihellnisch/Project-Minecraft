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
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ENKEPHALIN_BUBBLE = PARTICLES.register("enkephalin_bubble", () -> new SimpleParticleType(false));
}
