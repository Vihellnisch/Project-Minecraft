package com.slop.projectminecraft.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/**
 * The Smoke War's sky, while you're inside a front (the server says when): the sky turns blood red with a white-hot glow on
 * one horizon; a ruined city's towers stand black against it all round, lit red from below; red fog closes in; ash, smoke
 * and low red mist drift past; far off, artillery booms and guns rattle. It all fades in and out over a few seconds.
 * After the game's own Smoke War battle map (see _ref/freischutz/SMOKE_WAR.md).
 */
public final class WarzoneClient {
    private WarzoneClient() {}

    static final ResourceLocation SKYLINE = ProjectMinecraft.id("textures/environment/warzone_skyline.png"),
            SKYLINE_FAR = ProjectMinecraft.id("textures/environment/warzone_skyline_far.png"),
            GLOW = ProjectMinecraft.id("textures/environment/warzone_glow.png");
    static final DustParticleOptions MIST = new DustParticleOptions(new Vector3f(0.5f, 0.08f, 0.06f), 3.0f);
    static final DustParticleOptions ASH_RED = new DustParticleOptions(new Vector3f(0.25f, 0.06f, 0.05f), 0.8f);

    static boolean inside;
    static float glowYaw, k, kO;
    static int nextBoom = 40, nextGun = 20;

    public static void set(boolean in, float yaw) {
        inside = in;
        if (in) glowYaw = yaw;
    }

    /** How far the war has closed in, 0..1 (eased). */
    static float k(float partial) {
        float v = Mth.lerp(partial, kO, k);
        return v * v * (3 - 2 * v);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        kO = k;
        if (mc.level == null || mc.player == null) {
            k = kO = 0;
            inside = false;
            return;
        }
        k = Mth.clamp(k + (inside ? 1 / 60f : -1 / 50f), 0, 1);
        if (k <= 0.05f || mc.isPaused()) return;
        RandomSource r = mc.level.random;
        Vec3 c = mc.gameRenderer.getMainCamera().getPosition();
        // ash falling and drifting, specks of glowing cinder
        for (int i = 0; i < (int) (6 * k); i++) {
            double x = c.x + (r.nextDouble() - 0.5) * 32, y = c.y + r.nextDouble() * 14 - 3, z = c.z + (r.nextDouble() - 0.5) * 32;
            mc.level.addParticle(r.nextInt(3) == 0 ? ASH_RED : ParticleTypes.ASH, x, y, z, 0.02, -0.01, 0.01);
        }
        // the low red mist rolling over the mud
        if (r.nextFloat() < 0.8f * k) {
            double a = r.nextDouble() * Math.PI * 2, d = 4 + r.nextDouble() * 18;
            double x = c.x + Math.cos(a) * d, z = c.z + Math.sin(a) * d;
            int ground = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            mc.level.addParticle(MIST, x, ground + 0.2 + r.nextDouble() * 1.2, z, 0.03, 0, 0.01);
        }
        // smoke: thin wisps nearby, and now and then a tall column rising off the field further out
        if (r.nextFloat() < 0.25f * k) {
            double a = r.nextDouble() * Math.PI * 2, d = 6 + r.nextDouble() * 14;
            double x = c.x + Math.cos(a) * d, z = c.z + Math.sin(a) * d;
            int ground = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            mc.level.addParticle(ParticleTypes.LARGE_SMOKE, x, ground + 0.3, z, 0.01, 0.05, 0.0);
        }
        if (r.nextFloat() < 0.04f * k) {
            double a = r.nextDouble() * Math.PI * 2, d = 18 + r.nextDouble() * 20;
            double x = c.x + Math.cos(a) * d, z = c.z + Math.sin(a) * d;
            int ground = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            mc.level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, x, ground + 0.5, z, 0, 0.07, 0);
        }
        // far-off artillery and gunfire, from all round
        if (k > 0.5f) {
            if (--nextBoom <= 0) {
                distant(mc, r, ModSounds.AMBIENT_ARTILLERY.get(), 0.7f + r.nextFloat() * 0.35f, 0.75f + r.nextFloat() * 0.3f);
                nextBoom = 60 + r.nextInt(160);
            }
            if (--nextGun <= 0) {
                distant(mc, r, ModSounds.AMBIENT_GUNFIRE.get(), 0.4f + r.nextFloat() * 0.3f, 0.85f + r.nextFloat() * 0.3f);
                nextGun = 50 + r.nextInt(120);
            }
        }
    }

    static void distant(Minecraft mc, RandomSource r, net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
        Vec3 c = mc.gameRenderer.getMainCamera().getPosition();
        double a = r.nextDouble() * Math.PI * 2;
        mc.getSoundManager().play(new SimpleSoundInstance(s, SoundSource.AMBIENT, vol * k, pitch, r, c.x + Math.cos(a) * 24, c.y + 6, c.z + Math.sin(a) * 24));
    }

    // ------------------------------------------------------------------ fog

    static final float FOG_R = 0.36f, FOG_G = 0.07f, FOG_B = 0.05f;

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        float v = k((float) e.getPartialTick());
        if (v <= 0) return;
        e.setRed(Mth.lerp(v, e.getRed(), FOG_R));
        e.setGreen(Mth.lerp(v, e.getGreen(), FOG_G));
        e.setBlue(Mth.lerp(v, e.getBlue(), FOG_B));
    }

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog e) {
        float v = k((float) e.getPartialTick());
        if (v <= 0 || e.getMode() != net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN) return;
        e.setNearPlaneDistance(Mth.lerp(v, e.getNearPlaneDistance(), 6));
        e.setFarPlaneDistance(Mth.lerp(v, e.getFarPlaneDistance(), Math.min(e.getFarPlaneDistance(), 80)));
        e.setCanceled(true);
    }

    // ------------------------------------------------------------------ the sky

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        float v = k(e.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (v <= 0) return;
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.identity();
        RenderSystem.applyModelViewMatrix();
        Matrix4f m = new Matrix4f(e.getModelViewMatrix());
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        float t = (Minecraft.getInstance().level.getGameTime() + e.getPartialTick().getGameTimeDeltaPartialTick(false)) / 20f;
        dome(m, v);
        glow(m, v, t);
        skyline(m, SKYLINE_FAR, 98, 9.5f, 1.5f, v * 0.85f, 0.37f);
        skyline(m, SKYLINE, 92, 14f, 0f, v, 0f);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        mv.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    /** The sky dome: blood red, darkest overhead, brightest at the horizon and toward the fire. */
    static void dome(Matrix4f m, float v) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int seg = 32;
        float[] el = {-35, -8, 0, 6, 15, 30, 50, 70, 90};
        float gy = glowYaw * Mth.DEG_TO_RAD;
        for (int i = 0; i < el.length - 1; i++)
            for (int j = 0; j < seg; j++) {
                float a0 = j / (float) seg * Mth.TWO_PI, a1 = (j + 1) / (float) seg * Mth.TWO_PI;
                vert(b, m, a0, el[i], gy, v);
                vert(b, m, a1, el[i], gy, v);
                vert(b, m, a1, el[i + 1], gy, v);
                vert(b, m, a0, el[i + 1], gy, v);
            }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    static void vert(BufferBuilder b, Matrix4f m, float yaw, float elev, float gy, float v) {
        float e = elev * Mth.DEG_TO_RAD, r = 100;
        float x = -Mth.sin(yaw) * Mth.cos(e) * r, y = Mth.sin(e) * r, z = Mth.cos(yaw) * Mth.cos(e) * r;
        float up = Mth.clamp(elev / 90f, 0, 1);
        float toward = Math.max(0, Mth.cos(yaw - gy)); // facing the fire
        float horizon = 1 - Math.min(1, Math.abs(elev) / 25f);
        float red = Mth.lerp(up, 0.62f, 0.16f) + toward * horizon * 0.35f;
        float green = Mth.lerp(up, 0.1f, 0.025f) + toward * toward * horizon * 0.18f;
        float blue = Mth.lerp(up, 0.06f, 0.02f) + toward * toward * horizon * 0.08f;
        if (elev < 0) {
            red *= 0.65f;
            green *= 0.65f;
            blue *= 0.65f;
        }
        b.addVertex(m, x, y, z).setColor(Math.min(1, red), Math.min(1, green), Math.min(1, blue), v * 0.94f);
    }

    /** The white-hot glow on one horizon, breathing slowly, two layers added together. */
    static void glow(Matrix4f m, float v, float t) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, GLOW);
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float gy = glowYaw * Mth.DEG_TO_RAD;
        Vector3f f = new Vector3f(-Mth.sin(gy), 0, Mth.cos(gy)), s = new Vector3f(Mth.cos(gy), 0, Mth.sin(gy));
        float pulse = 0.85f + 0.15f * Mth.sin(t * 0.6f);
        for (float[] layer : new float[][]{{110, 46, 0.9f}, {60, 20, 1.0f}}) {
            float w = layer[0], h = layer[1], a = layer[2] * v * pulse;
            float d = 95;
            float cx = f.x * d, cz = f.z * d, cy = 2;
            b.addVertex(m, cx - s.x * w, cy - h, cz - s.z * w).setUv(0, 1).setColor(1, 1, 1, a);
            b.addVertex(m, cx + s.x * w, cy - h, cz + s.z * w).setUv(1, 1).setColor(1, 1, 1, a);
            b.addVertex(m, cx + s.x * w, cy + h, cz + s.z * w).setUv(1, 0).setColor(1, 1, 1, a);
            b.addVertex(m, cx - s.x * w, cy + h, cz - s.z * w).setUv(0, 0).setColor(1, 1, 1, a);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.defaultBlendFunc();
    }

    /** A ring of ruined towers round the horizon: their tops {@code h} up at distance {@code r}, a dark base below. */
    static void skyline(Matrix4f m, ResourceLocation tex, float r, float h, float lift, float a, float uOff) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, tex);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        int seg = 48;
        float repeats = 3;
        for (int j = 0; j < seg; j++) {
            float a0 = j / (float) seg * Mth.TWO_PI, a1 = (j + 1) / (float) seg * Mth.TWO_PI;
            float u0 = j / (float) seg * repeats + uOff, u1 = (j + 1) / (float) seg * repeats + uOff;
            float x0 = -Mth.sin(a0) * r, z0 = Mth.cos(a0) * r, x1 = -Mth.sin(a1) * r, z1 = Mth.cos(a1) * r;
            float bottom = lift - 1.5f;
            b.addVertex(m, x0, bottom, z0).setUv(u0, 1).setColor(1, 1, 1, a);
            b.addVertex(m, x1, bottom, z1).setUv(u1, 1).setColor(1, 1, 1, a);
            b.addVertex(m, x1, lift + h, z1).setUv(u1, 0).setColor(1, 1, 1, a);
            b.addVertex(m, x0, lift + h, z0).setUv(u0, 0).setColor(1, 1, 1, a);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
        // the towers' feet, down into the fog
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder f = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int j = 0; j < seg; j++) {
            float a0 = j / (float) seg * Mth.TWO_PI, a1 = (j + 1) / (float) seg * Mth.TWO_PI;
            float x0 = -Mth.sin(a0) * r, z0 = Mth.cos(a0) * r, x1 = -Mth.sin(a1) * r, z1 = Mth.cos(a1) * r;
            float top = lift - 1.5f, low = -30;
            f.addVertex(m, x0, low, z0).setColor(FOG_R, FOG_G, FOG_B, a);
            f.addVertex(m, x1, low, z1).setColor(FOG_R, FOG_G, FOG_B, a);
            f.addVertex(m, x1, top, z1).setColor(0.45f, 0.1f, 0.06f, a);
            f.addVertex(m, x0, top, z0).setColor(0.45f, 0.1f, 0.06f, a);
        }
        BufferUploader.drawWithShader(f.buildOrThrow());
    }
}
