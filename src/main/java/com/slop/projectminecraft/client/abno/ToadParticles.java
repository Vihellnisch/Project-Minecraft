package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import org.joml.Quaternionf;

/**
 * Cavernous Wailing's own particles (sprites: tools/gen_toad_fx.py). Sent with a count of 0, their speed carries what they need
 * (see abno/toad/ToadFx):
 * <ul>
 * <li>{@link Spike}: Tremor's amber seismograph spike, shaking as it rises off what trembles.</li>
 * <li>{@link Burst}: a Tremor Burst's starburst (x speed: its size), breaking into shards.</li>
 * <li>{@link Ring}: flat on the ground, rolling out (x: its radius, y: its life in ticks, z: how strong); the Tremor wave in amber,
 * the croak's ring in resin.</li>
 * <li>{@link Hit}: the croak's waves round what it strikes, facing you (x: size).</li>
 * <li>{@link Star}: stunned, amber stars twinkling round its head.</li>
 * <li>{@link Drop}: a drop of resin flung out; it falls and splats.</li>
 * <li>{@link Bubble}: a little resin bubble floating up, then popping.</li>
 * </ul>
 */
public final class ToadParticles {
    private ToadParticles() {
    }

    static final int BRIGHT = 0xF000F0;

    abstract static class Base extends TextureSheetParticle {
        final SpriteSet sprites;

        Base(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z);
            this.sprites = sprites;
            xd = yd = zd = 0;
            hasPhysics = false;
            gravity = 0;
            friction = 1;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        protected int getLightColor(float partial) {
            return BRIGHT;
        }

        float life() {
            return (float) age / lifetime;
        }

        void fadeAfter(float from) {
            float t = life();
            alpha = t < from ? 1 : Math.max(0, 1 - (t - from) / (1 - from));
        }
    }

    public static final class Spike extends Base {
        Spike(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, sprites);
            this.xd = xd * 0.4;
            this.yd = 0.025 + Math.abs(yd) * 0.4;
            this.zd = zd * 0.4;
            friction = 0.9f;
            lifetime = 12 + random.nextInt(6);
            quadSize = 0.24f + random.nextFloat() * 0.08f;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            if (removed) return;
            if (age % 2 == 0) pickSprite(sprites);
            // it shakes
            x += (random.nextFloat() - 0.5f) * 0.06f;
            fadeAfter(0.55f);
        }
    }

    public static final class Burst extends Base {
        final float size;

        Burst(ClientLevel level, double x, double y, double z, double xd, SpriteSet sprites) {
            super(level, x, y, z, sprites);
            size = xd > 0 ? (float) xd : 1f;
            lifetime = 12;
            quadSize = size * 0.75f;
            setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            if (!removed) setSpriteFromAge(sprites);
        }
    }

    public static final class Ring extends Base {
        final float radius, strength;
        final int frames;

        Ring(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, int frames) {
            super(level, x, y, z, sprites);
            radius = xd > 0 ? (float) xd : 2f;
            lifetime = yd > 0 ? (int) yd : 16;
            strength = zd > 0 ? (float) Math.min(1, zd) : 1f;
            this.frames = frames;
            quadSize = 0.2f;
            setSprite(sprites.get(0, Math.max(1, frames - 1)));
        }

        @Override
        public void tick() {
            super.tick();
            if (removed) return;
            float t = life();
            quadSize = 0.2f + (radius - 0.2f) * (1 - (1 - t) * (1 - t) * (1 - t));    // eases out
            if (frames > 1) setSprite(sprites.get((age / 2) % frames, frames - 1));
            fadeAfter(0.45f);
            alpha *= strength;
        }

        /** Flat on the ground, seen from above and below. */
        @Override
        public void render(VertexConsumer vc, Camera cam, float partial) {
            renderRotatedQuad(vc, cam, new Quaternionf().rotationX((float) (-Math.PI / 2)), partial);
            renderRotatedQuad(vc, cam, new Quaternionf().rotationX((float) (Math.PI / 2)), partial);
        }
    }

    public static final class Hit extends Base {
        final float size;

        Hit(ClientLevel level, double x, double y, double z, double xd, SpriteSet sprites) {
            super(level, x, y, z, sprites);
            size = xd > 0 ? (float) xd : 1f;
            lifetime = 10;
            quadSize = size * 0.6f;
            setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            if (removed) return;
            setSpriteFromAge(sprites);
            quadSize = size * (0.6f + 0.7f * life());
        }
    }

    public static final class Star extends Base {
        Star(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z, sprites);
            yd = 0.01;
            lifetime = 10;
            quadSize = 0.13f;
            setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            if (!removed) setSpriteFromAge(sprites);
        }
    }

    public static final class Drop extends Base {
        int landed = -1;

        Drop(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, sprites);
            this.xd = xd;
            this.yd = yd + 0.12;
            this.zd = zd;
            hasPhysics = true;
            gravity = 1.0f;
            friction = 0.98f;
            lifetime = 40 + random.nextInt(20);
            quadSize = 0.08f + random.nextFloat() * 0.06f;
            setSprite(sprites.get(1, 3));
        }

        @Override
        public void tick() {
            super.tick();
            if (removed) return;
            if (onGround && landed < 0) landed = age;
            if (landed >= 0) {
                int s = age - landed;
                setSprite(sprites.get(s < 5 ? 2 : 3, 3));
                quadSize = Math.max(quadSize, 0.13f);
                if (s > 10) remove();
            } else setSprite(sprites.get(yd < 0 ? 0 : 1, 3));
        }

        /** The resin glows a little in the dark. */
        @Override
        protected int getLightColor(float partial) {
            int base = net.minecraft.client.renderer.LevelRenderer.getLightColor(level, net.minecraft.core.BlockPos.containing(x, y, z));
            return (base & 0xFFFF0000) | Math.max(base & 0xFFFF, 0xA0);
        }
    }

    public static final class Bubble extends Base {
        final float phase;

        Bubble(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
            super(level, x, y, z, sprites);
            this.xd = xd * 0.3;
            this.yd = 0.015 + Math.abs(yd) * 0.3;
            this.zd = zd * 0.3;
            friction = 0.96f;
            lifetime = 18 + random.nextInt(14);
            quadSize = 0.09f + random.nextFloat() * 0.09f;
            phase = random.nextFloat() * 6.28f;
            setSprite(sprites.get(0, 3));
        }

        @Override
        public void tick() {
            super.tick();
            if (removed) return;
            x += Math.sin(age * 0.4 + phase) * 0.012;
            z += Math.cos(age * 0.4 + phase) * 0.012;
            int left = lifetime - age;
            setSprite(sprites.get(left <= 2 ? 3 : left <= 5 ? 2 : (age / 4) % 2, 3));
        }
    }

    // ------------------------------------------------------------------ providers

    public record SpikeP(SpriteSet s) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double xd, double yd, double zd) {
            return new Spike(l, x, y, z, xd, yd, zd, s);
        }
    }

    public record BurstP(SpriteSet s) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double xd, double yd, double zd) {
            return new Burst(l, x, y, z, xd, s);
        }
    }

    public record WaveP(SpriteSet s) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double xd, double yd, double zd) {
            return new Ring(l, x, y, z, xd, yd, zd, s, 3);
        }
    }

    public record RingP(SpriteSet s) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double xd, double yd, double zd) {
            return new Ring(l, x, y, z, xd, yd, zd, s, 2);
        }
    }

    public record HitP(SpriteSet s) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double xd, double yd, double zd) {
            return new Hit(l, x, y, z, xd, s);
        }
    }

    public record StarP(SpriteSet s) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double xd, double yd, double zd) {
            return new Star(l, x, y, z, s);
        }
    }

    public record DropP(SpriteSet s) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double xd, double yd, double zd) {
            return new Drop(l, x, y, z, xd, yd, zd, s);
        }
    }

    public record BubbleP(SpriteSet s) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double xd, double yd, double zd) {
            return new Bubble(l, x, y, z, xd, yd, zd, s);
        }
    }
}
