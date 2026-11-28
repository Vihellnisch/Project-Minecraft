package com.slop.projectminecraft.client.abno;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Dark Flame: a flicker of black fire with a blue rim; it licks upward, shrinks and fades. Its rim glows faintly. */
public class DarkFlame extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float start;

    DarkFlame(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z, xd, yd, zd);
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        friction = 0.92f;
        gravity = -0.02f;
        hasPhysics = false;
        lifetime = 26 + random.nextInt(20);
        start = quadSize = 0.28f + random.nextFloat() * 0.22f;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!removed) setSpriteFromAge(sprites);
        float t = (float) age / lifetime;
        quadSize = start * (1 - t * 0.6f);
        alpha = t < 0.7f ? 1 : 1 - (t - 0.7f) / 0.3f;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partial) {
        return 0xA000A0;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new DarkFlame(level, x, y, z, xd, yd, zd, sprites);
        }
    }
}
