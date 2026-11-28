package com.slop.projectminecraft.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/**
 * The abyss round a Siltcurrent Reef, while you're there (the server says when): the sky and fog turn deep abyssal teal, as if
 * the island lay at the bottom of the sea; light comes down from the surface far above in slow swaying shafts; silt rises off
 * the ground, bubbles drift up, teal motes glow and dim; the sound goes underwater, with far-off whale-like calls. It all fades
 * in and out over a few seconds.
 */
public final class SiltAtmosphere {
    private SiltAtmosphere() {}

    static final DustParticleOptions SILT = new DustParticleOptions(new Vector3f(0.09f, 0.3f, 0.32f), 1.6f);
    static final DustParticleOptions BUBBLE = new DustParticleOptions(new Vector3f(0.75f, 0.95f, 1.0f), 0.55f);
    static final DustParticleOptions MOTE = new DustParticleOptions(new Vector3f(0.25f, 1.0f, 0.92f), 0.8f);

    static boolean inside, flood;
    static BlockPos centre = BlockPos.ZERO;
    static float k, kO, fk, fkO;
    static int nextCall = 200, nextBubbles = 40;
    static Loop loop;

    public static void set(boolean in, BlockPos c, boolean fl) {
        if (in != inside) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[silt] atmosphere {} at {}", in ? "on" : "off", c.toShortString());
        if (fl != flood) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[silt] flood {}", fl ? "in" : "out");
        inside = in;
        flood = in && fl;
        if (in) centre = c;
    }

    /** How deep the flood is, 0..1 (eased). */
    static float fk(float partial) {
        float v = Mth.lerp(partial, fkO, fk);
        return v * v * (3 - 2 * v);
    }

    /** How deep the abyss has closed in, 0..1 (eased). */
    public static float k(float partial) {
        float v = Mth.lerp(partial, kO, k);
        return v * v * (3 - 2 * v);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        kO = k;
        fkO = fk;
        if (mc.level == null || mc.player == null) {
            k = kO = fk = fkO = 0;
            inside = flood = false;
            return;
        }
        k = Mth.clamp(k + (inside ? 1 / 60f : -1 / 50f), 0, 1);
        fk = Mth.clamp(fk + (flood ? 1 / 20f : -1 / 30f), 0, 1);
        if (k > 0.02f && (loop == null || loop.isStopped()) && !mc.player.isUnderWater()) {
            loop = new Loop();
            mc.getSoundManager().play(loop);
        }
        if (k <= 0.05f || mc.isPaused()) return;
        RandomSource r = mc.level.random;
        Vec3 c = mc.gameRenderer.getMainCamera().getPosition();
        // teal motes hanging in the water, slowly rising
        for (int i = 0; i < (int) (3 * k + r.nextFloat()); i++) {
            double x = c.x + (r.nextDouble() - 0.5) * 28, y = c.y + r.nextDouble() * 12 - 4, z = c.z + (r.nextDouble() - 0.5) * 28;
            mc.level.addParticle(r.nextInt(3) == 0 ? ParticleTypes.GLOW : MOTE, x, y, z, 0, 0.01, 0);
        }
        // silt stirred off the ground by the current
        if (r.nextFloat() < 0.9f * k) {
            double a = r.nextDouble() * Math.PI * 2, d = 2 + r.nextDouble() * 16;
            double x = c.x + Math.cos(a) * d, z = c.z + Math.sin(a) * d;
            int ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            mc.level.addParticle(SILT, x, ground + 0.1 + r.nextDouble() * 0.6, z, 0.04, 0.02, 0.01);
        }
        // now and then a stream of bubbles rising out of the silt
        if (--nextBubbles <= 0) {
            double a = r.nextDouble() * Math.PI * 2, d = 3 + r.nextDouble() * 12;
            double x = c.x + Math.cos(a) * d, z = c.z + Math.sin(a) * d;
            int ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            for (int i = 0; i < 10; i++)
                mc.level.addParticle(BUBBLE, x + r.nextGaussian() * 0.15, ground + i * 0.35, z + r.nextGaussian() * 0.15, 0, 0.12, 0);
            nextBubbles = 15 + r.nextInt(40);
        }
        // the flood: water pouring down all round, bubbles streaming up past you
        if (fk > 0.05f) {
            for (int i = 0; i < (int) (14 * fk); i++) {
                double x = c.x + (r.nextDouble() - 0.5) * 20, y = c.y + 4 + r.nextDouble() * 8, z = c.z + (r.nextDouble() - 0.5) * 20;
                mc.level.addParticle(ParticleTypes.FALLING_WATER, x, y, z, 0, 0, 0);
            }
            for (int i = 0; i < (int) (8 * fk); i++) {
                double x = c.x + (r.nextDouble() - 0.5) * 12, y = c.y - 2 + r.nextDouble() * 5, z = c.z + (r.nextDouble() - 0.5) * 12;
                mc.level.addParticle(BUBBLE, x, y, z, 0, 0.15, 0);
            }
        }
        // far-off calls, like whales in the deep (placeholders until its own sounds)
        if (k > 0.5f && --nextCall <= 0) {
            double a = r.nextDouble() * Math.PI * 2;
            play(mc, r, com.slop.projectminecraft.registry.ModSounds.SILT_CALL.get(), 0.6f + r.nextFloat() * 0.3f, 0.85f + r.nextFloat() * 0.25f, c.add(Math.cos(a) * 28, -4, Math.sin(a) * 28));
            nextCall = 300 + r.nextInt(400);
        }
        if (k > 0.5f && r.nextFloat() < 0.012f)
            play(mc, r, SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS, 0.6f, 1, c);
    }

    static void play(Minecraft mc, RandomSource r, SoundEvent s, float vol, float pitch, Vec3 at) {
        mc.getSoundManager().play(new SimpleSoundInstance(s, SoundSource.AMBIENT, vol * k, pitch, r, at.x, at.y, at.z));
    }

    /** The underwater hum, following you, as loud as the abyss is deep. */
    static final class Loop extends AbstractTickableSoundInstance {
        Loop() {
            super(SoundEvents.AMBIENT_UNDERWATER_LOOP, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            volume = 0.01f;
        }

        @Override
        public void tick() {
            volume = Math.max(0.01f, k * 0.75f + fk * 0.25f);
            pitch = 0.85f - fk * 0.15f;
            Minecraft mc = Minecraft.getInstance();
            if (k <= 0 || mc.player == null || mc.player.isUnderWater()) stop();
        }
    }

    // ------------------------------------------------------------------ fog

    static final float FOG_R = 0.02f, FOG_G = 0.16f, FOG_B = 0.19f;

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        float v = k((float) e.getPartialTick());
        if (v <= 0) return;
        float f = fk((float) e.getPartialTick());
        e.setRed(Mth.lerp(v, e.getRed(), Mth.lerp(f, FOG_R, 0.0f)));
        e.setGreen(Mth.lerp(v, e.getGreen(), Mth.lerp(f, FOG_G, 0.09f)));
        e.setBlue(Mth.lerp(v, e.getBlue(), Mth.lerp(f, FOG_B, 0.16f)));
    }

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog e) {
        float v = k((float) e.getPartialTick());
        if (v <= 0 || e.getMode() != net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN) return;
        float f = fk((float) e.getPartialTick());
        e.setNearPlaneDistance(Mth.lerp(v, e.getNearPlaneDistance(), Mth.lerp(f, 2, 0)));
        e.setFarPlaneDistance(Mth.lerp(v, e.getFarPlaneDistance(), Math.min(e.getFarPlaneDistance(), Mth.lerp(f, 64, 26))));
        e.setCanceled(true);
    }

    // ------------------------------------------------------------------ the sky and the light shafts

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        boolean sky = e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY;
        if (!sky && e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float v = k(partial);
        if (v <= 0) return;
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.identity();
        RenderSystem.applyModelViewMatrix();
        Matrix4f m = new Matrix4f(e.getModelViewMatrix());
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        float t = (Minecraft.getInstance().level.getGameTime() + partial) / 20f;
        if (sky) {
            RenderSystem.disableDepthTest();
            RenderSystem.defaultBlendFunc();
            dome(m, v);
            rays(m, v, t);
        } else {
            RenderSystem.enableDepthTest();
            shafts(m, v, t, e.getCamera().getPosition());
        }
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        mv.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    /** The sky as seen from the sea floor: the surface's pale light overhead, deep teal toward the horizon, black below. */
    static void dome(Matrix4f m, float v) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int seg = 32;
        float[] el = {-90, -30, -8, 0, 10, 25, 45, 65, 80, 90};
        for (int i = 0; i < el.length - 1; i++)
            for (int j = 0; j < seg; j++) {
                float a0 = j / (float) seg * Mth.TWO_PI, a1 = (j + 1) / (float) seg * Mth.TWO_PI;
                vert(b, m, a0, el[i], v);
                vert(b, m, a1, el[i], v);
                vert(b, m, a1, el[i + 1], v);
                vert(b, m, a0, el[i + 1], v);
            }
        var built = b.build();
        if (built != null) BufferUploader.drawWithShader(built);
    }

    static void vert(BufferBuilder b, Matrix4f m, float yaw, float elev, float v) {
        float e = elev * Mth.DEG_TO_RAD, r = 100;
        float x = -Mth.sin(yaw) * Mth.cos(e) * r, y = Mth.sin(e) * r, z = Mth.cos(yaw) * Mth.cos(e) * r;
        float up = Mth.clamp(elev / 90f, 0, 1), u2 = up * up * up;
        float red = Mth.lerp(u2, FOG_R, 0.32f), green = Mth.lerp(u2, FOG_G, 0.7f), blue = Mth.lerp(u2, FOG_B, 0.68f);
        if (elev < 0) {
            float d = Mth.clamp(-elev / 30f, 0, 1);
            red = Mth.lerp(d, FOG_R, 0.005f);
            green = Mth.lerp(d, FOG_G, 0.04f);
            blue = Mth.lerp(d, FOG_B, 0.06f);
        }
        b.addVertex(m, x, y, z).setColor(red, green, blue, v);
    }

    /** Light from the surface: a fan of soft rays coming down from straight above, slowly swaying and breathing. */
    static void rays(Matrix4f m, float v, float t) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        int n = 14;
        for (int i = 0; i < n; i++) {
            float yaw = i / (float) n * Mth.TWO_PI + Mth.sin(t * 0.07f + i * 1.7f) * 0.18f;
            float w = 0.06f + 0.04f * Mth.sin(i * 2.3f);
            float a = v * (0.16f + 0.1f * Mth.sin(t * 0.35f + i * 2.1f));
            if (a <= 0.01f) continue;
            float e0 = 88 * Mth.DEG_TO_RAD, e1 = 12 * Mth.DEG_TO_RAD, r = 98;
            float tx = -Mth.sin(yaw) * Mth.cos(e0) * r, ty = Mth.sin(e0) * r, tz = Mth.cos(yaw) * Mth.cos(e0) * r;
            float lx = -Mth.sin(yaw - w) * Mth.cos(e1) * r, ly = Mth.sin(e1) * r, lz = Mth.cos(yaw - w) * Mth.cos(e1) * r;
            float rx = -Mth.sin(yaw + w) * Mth.cos(e1) * r, rz = Mth.cos(yaw + w) * Mth.cos(e1) * r;
            b.addVertex(m, tx, ty, tz).setColor(0.6f, 1f, 0.95f, a);
            b.addVertex(m, lx, ly, lz).setColor(0.3f, 0.8f, 0.8f, 0);
            b.addVertex(m, rx, ly, rz).setColor(0.3f, 0.8f, 0.8f, 0);
        }
        var built = b.build();
        if (built != null) BufferUploader.drawWithShader(built);
    }

    /**
     * Shafts of light standing over the island: slanted beams from high above down onto the silt, each fading in and out on
     * its own, a little brighter at the top. Drawn in the world (behind what stands in front of them), added onto it.
     */
    static void shafts(Matrix4f m, float v, float t, Vec3 cam) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        long seed = Mth.getSeed(centre.getX(), 0, centre.getZ());
        RandomSource r = RandomSource.create(seed);
        float slantX = 0.22f, slantZ = 0.1f;
        for (int i = 0; i < 16; i++) {
            float ang = r.nextFloat() * Mth.TWO_PI, d = 6 + r.nextFloat() * 38;
            float gx = centre.getX() + 0.5f + Mth.cos(ang) * d, gz = centre.getZ() + 0.5f + Mth.sin(ang) * d;
            float gy = centre.getY() + 1, h = 46;
            float w = 0.8f + r.nextFloat() * 1.6f;
            float phase = r.nextFloat() * 10, speed = 0.12f + r.nextFloat() * 0.1f;
            float a = v * Mth.clamp(0.1f + 0.2f * Mth.sin(t * speed + phase), 0, 0.3f);
            if (a <= 0.01f) continue;
            gx += Mth.sin(t * 0.05f + phase) * 0.6f;
            float bx = (float) (gx - cam.x), by = (float) (gy - cam.y), bz = (float) (gz - cam.z);
            float tx = bx + slantX * h, ty = by + h, tz = bz + slantZ * h;
            float mx = (bx + tx) / 2, my = (by + ty) / 2, mz = (bz + tz) / 2;
            for (int p = 0; p < 2; p++) {
                float ox = p == 0 ? w : 0, oz = p == 0 ? 0 : w;
                // the wide soft beam, widening upward, fading toward the ground
                b.addVertex(m, bx - ox, by, bz - oz).setColor(0.45f, 1f, 0.92f, a * 0.15f);
                b.addVertex(m, bx + ox, by, bz + oz).setColor(0.45f, 1f, 0.92f, a * 0.15f);
                b.addVertex(m, tx + ox * 1.6f, ty, tz + oz * 1.6f).setColor(0.7f, 1f, 0.97f, a * 0.4f);
                b.addVertex(m, tx - ox * 1.6f, ty, tz - oz * 1.6f).setColor(0.7f, 1f, 0.97f, a * 0.4f);
                // its bright core, over the lower half
                b.addVertex(m, bx - ox * 0.35f, by, bz - oz * 0.35f).setColor(0.6f, 1f, 0.95f, a * 0.45f);
                b.addVertex(m, bx + ox * 0.35f, by, bz + oz * 0.35f).setColor(0.6f, 1f, 0.95f, a * 0.45f);
                b.addVertex(m, mx + ox * 0.6f, my, mz + oz * 0.6f).setColor(0.6f, 1f, 0.95f, a * 0.2f);
                b.addVertex(m, mx - ox * 0.6f, my, mz - oz * 0.6f).setColor(0.6f, 1f, 0.95f, a * 0.2f);
            }
        }
        var built = b.build();
        if (built != null) BufferUploader.drawWithShader(built);
    }
}
