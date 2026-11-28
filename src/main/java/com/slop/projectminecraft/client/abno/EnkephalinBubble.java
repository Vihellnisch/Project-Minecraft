package com.slop.projectminecraft.client.abno;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A bubble of Enkephalin: it rises through the tank, wobbling, swells a little, and pops (a glint) at the surface. Glows. */
public class EnkephalinBubble extends TextureSheetParticle {
    private final double popAt;
    private final float wobble;

    EnkephalinBubble(ClientLevel level, double x, double y, double z, double popAt, SpriteSet sprites) {
        super(level, x, y, z);
        this.popAt = popAt;
        pickSprite(sprites);
        quadSize = 0.035f + random.nextFloat() * 0.04f;
        yd = 0.012 + random.nextDouble() * 0.014;
        xd = zd = 0;
        gravity = 0;
        hasPhysics = false;
        wobble = random.nextFloat() * 6.28f;
        lifetime = 400;
        alpha = 0.9f;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime || y >= popAt) {
            remove();
            return;
        }
        x += Mth.sin(age * 0.25f + wobble) * 0.004;
        z += Mth.cos(age * 0.2f + wobble) * 0.004;
        y += yd;
        quadSize *= 1.004f;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partial) {
        return 0xF000F0;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double popAt, double zd) {
            return new EnkephalinBubble(level, x, y, z, popAt, sprites);
        }
    }
}
