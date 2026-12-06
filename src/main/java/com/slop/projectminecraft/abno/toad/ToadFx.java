package com.slop.projectminecraft.abno.toad;

import com.slop.projectminecraft.registry.ModParticles;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/** Sends Cavernous Wailing's own particles (drawn by client/abno/ToadParticles). */
public final class ToadFx {
    private ToadFx() {
    }

    /** A flat ring rolling out to {@code radius} over {@code life} ticks ({@code strength} 0-1). */
    public static void ring(ServerLevel l, SimpleParticleType type, double x, double y, double z, double radius, int life, double strength) {
        l.sendParticles(type, x, y, z, 0, radius, life, strength, 1);
    }

    /** Resin flung out: {@code n} drops round a point. */
    public static void drops(ServerLevel l, double x, double y, double z, int n, double sx, double sy, double sz, double speed) {
        l.sendParticles(ModParticles.RESIN_DROP.get(), x, y, z, n, sx, sy, sz, speed);
    }

    public static void bubbles(ServerLevel l, double x, double y, double z, int n, double sx, double sy, double sz) {
        l.sendParticles(ModParticles.RESIN_BUBBLE.get(), x, y, z, n, sx, sy, sz, 0.02);
    }

    /** Tremor's spikes shaking off what trembles. */
    public static void tremble(ServerLevel l, LivingEntity e, int n) {
        l.sendParticles(ModParticles.TREMOR_SPIKE.get(), e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), n, e.getBbWidth() * 0.45, e.getBbHeight() * 0.25, e.getBbWidth() * 0.45, 0.02);
    }

    /** A Tremor Burst on {@code e}: the starburst, the amber wave along the ground, spikes flung off. */
    public static void tremorBurst(ServerLevel l, LivingEntity e, int stacks) {
        double cy = e.getY() + e.getBbHeight() * 0.55;
        l.sendParticles(ModParticles.TREMOR_BURST.get(), e.getX(), cy, e.getZ(), 0, Math.min(2.4, 0.9 + stacks * 0.1) * Math.max(1, e.getBbHeight() / 1.8), 0, 0, 1);
        ring(l, ModParticles.TREMOR_WAVE.get(), e.getX(), e.getY() + 0.05, e.getZ(), 1.3 + stacks * 0.15 + e.getBbWidth() * 0.5, 14, 1);
        l.sendParticles(ModParticles.TREMOR_SPIKE.get(), e.getX(), cy, e.getZ(), 4 + stacks / 2, e.getBbWidth() * 0.4, e.getBbHeight() * 0.3, e.getBbWidth() * 0.4, 0.12);
    }
}
