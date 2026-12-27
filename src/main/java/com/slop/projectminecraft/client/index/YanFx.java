package com.slop.projectminecraft.client.index;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.client.render.FxRenderTypes;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.index.Blades;
import com.slop.projectminecraft.index.Proxy;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * What Yan's orders look like when they arrive (index/Blades.FX_*): the Distorted Blade, his own greatsword six times over, down on its
 * mark; the brand his claw writes; the Lock's chain; the line of writing an order goes along; the ink you're told to stand on.
 */
public final class YanFx {
    private YanFx() {}

    public static final ResourceLocation RING = FigureRenderer.tex("fx_ring"), BRAND = FigureRenderer.tex("fx_brand"), BLOT = FigureRenderer.tex("fx_blot"), SCRIPT = FigureRenderer.tex("fx_script"),
            SWORD = FigureRenderer.tex("greatsword_parts"), SWORD_LIT = FigureRenderer.tex("greatsword_lit");
    /** The blade: how much bigger than his, how far it goes in, how long it stands there, how long it takes to go. */
    private static final float BIG = 6, IN = 1.5f, STANDS = 18, GOES = 12;
    /** From the middle of its hilt to its point, blocks. */
    public static final float REACH = 35.4f / 16;
    private static final float[][] ORDERS = {{1, 0.32f, 0.2f}, {1, 0.78f, 0.3f}, {0.3f, 0.8f, 1}, {0.85f, 1, 0.9f}};

    private static final class Fx {
        Vec3 at, to;
        int what, age, life;
        float size, turn;
    }

    private static final List<Fx> ALL = new ArrayList<>();
    private static final RandomSource R = RandomSource.create();
    private static ModelPart sword, link;

    static ModelPart bake(String name, String part) {
        return new PartsModel(name, Minecraft.getInstance().getEntityModels().bakeLayer(FigureRenderer.layer(name))).part(part);
    }

    public static void add(Vec3 at, Vec3 to, int data) {
        Fx f = new Fx();
        f.at = at;
        f.to = to;
        f.what = data & 15;
        f.size = (data >> 4) / 10f;
        f.turn = R.nextFloat() * 360;
        f.life = switch (f.what) {
            case Blades.FX_BLADE -> (int) (Blades.BLADE_T + STANDS + GOES);
            case Blades.FX_BRAND -> Blades.BRAND_T + 10;
            case Blades.FX_CHAIN -> 18;
            case Blades.FX_BLOT -> (int) to.x + 8;
            case Blades.FX_FLASH -> 16;
            case Blades.FX_LETTERS -> 22;
            default -> 18;
        };
        ALL.add(f);
        if (f.what == Blades.FX_LETTERS) {
            // where the slash went, right round to the left, three lines of it: gone off all together at the end
            Vec3 d = to.subtract(at).normalize();
            for (int i = 0; i < 84; i++) {
                float a = (i / 84f - 0.5f) * 3.7f + (R.nextFloat() - 0.5f) * 0.05f;
                Vec3 o = d.yRot(a);
                ProxyFx.letter(at.add(o.scale(f.size * (0.72 + 0.32 * R.nextFloat()))).add(0, (i % 3 - 1) * 0.42 + (R.nextFloat() - 0.5) * 0.2, 0), o.scale(0.015), 0.3f, 40, o.scale(0.32).add(0, (R.nextFloat() - 0.4) * 0.3, 0), 19);
            }
        }
        if (f.what == Blades.FX_FLASH) {
            ProxyFx.add(at, new Vec3(1, 0, 0), Proxy.FX_BURST | (int) (f.size * 10) << 4);
            ProxyFx.add(at.subtract(0, 1, 0), new Vec3(1, 0, 0), Proxy.FX_SLAM_BLUE | (int) (f.size * 10) << 4);
        }
    }

    public static void clear() {
        ALL.clear();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        for (Fx f : ALL) {
            f.age++;
            if (f.what == Blades.FX_BLADE && f.age == Blades.BLADE_T) ProxyFx.add(f.at.add(0, 0.06, 0), new Vec3(1, 0, 0), Proxy.FX_SLAM_BLUE | (int) (f.size * 10) << 4);
            if (f.what == Blades.FX_LETTERS && f.age == 19) for (int i = -2; i <= 2; i++)
                ProxyFx.add(f.at.add(f.to.subtract(f.at).normalize().yRot(i * 0.72f).scale(f.size * 0.9)), new Vec3(1, 0, 0), (i % 2 == 0 ? Proxy.FX_HIT_BLUE | 18 << 4 : Proxy.FX_BURST | 9 << 4));
            if (f.what == Blades.FX_BRAND && f.age == Blades.BRAND_T) ProxyFx.add(f.at.add(0, 0.6, 0), new Vec3(1, 0, 0), Proxy.FX_BURST | (int) (f.size * 10) << 4);
            if (f.what == Blades.FX_BLADE && f.age > Blades.BLADE_T + STANDS && f.age % 2 == 0)
                for (int i = 0; i < 6; i++) mc.level.addParticle(ParticleTypes.SQUID_INK, f.at.x + (R.nextFloat() - 0.5) * 2, f.at.y + 0.2, f.at.z + (R.nextFloat() - 0.5) * 2, 0, 0.12, 0);
            if (f.what == Blades.FX_BLOT && f.age % 4 == 0) {
                double a = R.nextFloat() * Mth.TWO_PI;
                mc.level.addParticle(ParticleTypes.ENCHANT, f.at.x + Math.cos(a) * f.size, f.at.y + 1.2, f.at.z + Math.sin(a) * f.size, 0, -0.6, 0);
            }
        }
        ALL.removeIf(f -> f.age >= f.life);
    }

    /** A picture lying on the floor, {@code r} across from its middle. */
    public static void lie(MultiBufferSource buffers, ResourceLocation tex, Matrix4f m, Vec3 c, float r, float deg, float[] rgb, float a, boolean glow) {
        VertexConsumer vc = buffers.getBuffer(glow ? FxRenderTypes.texturedGlow(tex) : RenderType.entityTranslucent(tex));
        for (int i = 0; i < 4; i++) {
            double t = Math.toRadians(deg + 45 + 90 * i);
            float x = (float) (c.x + Math.cos(t) * r * Mth.SQRT_OF_TWO), z = (float) (c.z + Math.sin(t) * r * Mth.SQRT_OF_TWO), u = i == 0 || i == 3 ? 1 : 0, v = i < 2 ? 1 : 0;
            if (glow) vc.addVertex(m, x, (float) c.y, z).setUv(u, v).setColor(rgb[0], rgb[1], rgb[2], a);
            else vc.addVertex(m, x, (float) c.y, z).setColor(rgb[0], rgb[1], rgb[2], a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        }
    }

    public static void render(RenderLevelStageEvent event) {
        if (ALL.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (link == null) link = bake("yan_link", "link");
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Matrix4f m = new Matrix4f();
        PoseStack pose = new PoseStack();
        float[] cyan = {0.35f, 0.75f, 1}, deep = {0.03f, 0.05f, 0.16f}, white = {1, 1, 1};
        for (Fx f : ALL) {
            Vec3 c = f.at.subtract(cam);
            float t = f.age + partial;
            switch (f.what) {
                case Blades.FX_BLADE -> {
                    float in = Mth.clamp(t / 6, 0, 1), hot = Mth.clamp(t / Blades.BLADE_T, 0, 1), out = Mth.clamp((f.life - t) / GOES, 0, 1);
                    lie(buffers, BLOT, m, c.add(0, 0.03, 0), f.size * (t < Blades.BLADE_T ? 0.9f * in : 1.15f), f.turn, deep, 0.8f * in * out, false);
                    lie(buffers, RING, m, c.add(0, 0.05, 0), f.size * (1.35f - 0.35f * in), f.turn + t * 2, cyan, in * out, true);
                    if (t < Blades.BLADE_T) lie(buffers, RING, m, c.add(0, 0.06, 0), f.size * hot, f.turn - t * 3, white, 0.8f * hot, true);      // (closing on it: when they meet, it's there)
                    float fall = Mth.clamp((t - (Blades.BLADE_T - 7)) / 7, 0, 1), sink = Mth.clamp((t - Blades.BLADE_T - STANDS) / GOES, 0, 1);
                    if (t < 8) continue;
                    double up = (1 - fall * fall) * 19 - sink * sink * (REACH * BIG + 1);
                    sword(buffers, c.add(0, REACH * BIG - IN + up, 0), f.turn, BIG * Mth.clamp((t - 8) / 6, 0.05f, 1), t < Blades.BLADE_T + 6);
                    float streak = fall * Mth.clamp((Blades.BLADE_T + 5 - t) / 5, 0, 1);
                    if (streak > 0) {
                        Vec3 lo = c.add(0, Math.max(0, up - 1), 0), hi = c.add(0, up + 24, 0);
                        FxRenderTypes.ribbon(buffers.getBuffer(FxRenderTypes.GLOW), m, lo, hi, 2.6f, 0.15f, 0.4f, 1, 0.7f * streak, 0);
                        FxRenderTypes.ribbon(buffers.getBuffer(FxRenderTypes.GLOW), m, lo, hi, 0.6f, 0.8f, 0.95f, 1, 0.9f * streak, 0);
                    }
                }
                case Blades.FX_BRAND -> {
                    float in = Mth.clamp(t / 8, 0, 1), left = Mth.clamp((f.life - t) / 8, 0, 1), beat = t > Blades.BRAND_T ? 1 : 0.55f + 0.45f * Mth.sin(t * t * 0.045f);
                    lie(buffers, BLOT, m, c.add(0, 0.03, 0), f.size * in, f.turn, deep, 0.75f * left, false);
                    lie(buffers, BRAND, m, c.add(0, 0.06, 0), f.size * (0.5f + 0.5f * in), f.turn * 0.1f, cyan, in * left * beat, true);
                    lie(buffers, BRAND, m, c.add(0, 0.07, 0), f.size * (0.5f + 0.5f * in), f.turn * 0.1f, white, in * left * beat * 0.5f, true);
                    if (t >= Blades.BRAND_T) {
                        float k = left;
                        FxRenderTypes.ribbon(buffers.getBuffer(FxRenderTypes.GLOW), m, c, c.add(0, 5.5, 0), f.size * k, 0.2f, 0.5f, 1, 0.8f * k, 0);
                        FxRenderTypes.ribbon(buffers.getBuffer(FxRenderTypes.GLOW), m, c, c.add(0, 4.5, 0), f.size * 0.3f * k, 0.9f, 1, 1, 0.9f * k, 0);
                    }
                }
                case Blades.FX_CHAIN -> {
                    float far = Mth.clamp(t / 5, 0, 1) * (1 - Mth.clamp((t - 11) / 7, 0, 1));
                    Vec3 a = c, b = f.to.subtract(cam), d = b.subtract(a);
                    int n = (int) (d.length() * far / 0.3);
                    VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(FigureRenderer.LINK));
                    Vec3 last = a;
                    for (int i = 1; i <= n; i++) {
                        double u = i * 0.3 / d.length();
                        Vec3 next = a.add(d.scale(u)).add(0, Math.sin(u * 9 - t * 1.1) * 0.22 * (1 - u) * far, 0);
                        FigureRenderer.lay(link, last, next, i % 2 * 90, 1.8f, pose, vc, LightTexture.FULL_BRIGHT);
                        last = next;
                    }
                    FxRenderTypes.ribbon(buffers.getBuffer(FxRenderTypes.GLOW), m, a, last, 0.5f, 1, 0.75f, 0.25f, 0, 0.45f * far);
                }
                case Blades.FX_ORDER -> {
                    int which = Mth.clamp(Math.round(f.size * 10) - 1, 0, 3);
                    float[] rgb = ORDERS[which];
                    float head = Mth.clamp(t / 7, 0, 1), tail = Mth.clamp((t - 6) / 10, 0, 1);
                    Vec3 b = f.to.subtract(cam), d = b.subtract(c), side = d.cross(c.add(b)).normalize().scale(0.42);
                    VertexConsumer vc = buffers.getBuffer(FxRenderTypes.texturedGlow(SCRIPT));
                    int n = 14;
                    for (int i = 0; i < n; i++) {
                        float u0 = Mth.lerp(i / (float) n, tail, head), u1 = Mth.lerp((i + 1) / (float) n, tail, head);
                        Vec3 p = c.add(d.scale(u0)).add(0, Math.sin(u0 * Math.PI) * 1.2, 0), q = c.add(d.scale(u1)).add(0, Math.sin(u1 * Math.PI) * 1.2, 0);
                        float w = (float) d.length() / 14;
                        tex(vc, m, p.add(side), u0 * w, 0, rgb, 1);
                        tex(vc, m, p.subtract(side), u0 * w, 0.25f, rgb, 1);
                        tex(vc, m, q.subtract(side), u1 * w, 0.25f, rgb, 1);
                        tex(vc, m, q.add(side), u1 * w, 0, rgb, 1);
                    }
                    if (t > 6) FxRenderTypes.annulus(buffers.getBuffer(FxRenderTypes.GLOW), m, b, b.normalize(), (1.3f + tail * 1.7f) * 0.86f, 1.3f + tail * 1.7f, 32, rgb[0], rgb[1], rgb[2], 0, 0.85f * (1 - tail));
                }
                case Blades.FX_BLOT -> {
                    float in = Mth.clamp(t / 8, 0, 1), left = Mth.clamp((f.life - t) / 8, 0, 1);
                    lie(buffers, BLOT, m, c.add(0, 0.03, 0), f.size * 1.35f * in, f.turn, new float[]{0.06f, 0.12f, 0.42f}, left, false);
                    lie(buffers, BLOT, m, c.add(0, 0.04, 0), f.size * 1.35f * in, f.turn, new float[]{0.1f, 0.3f, 0.75f}, 0.45f * left * (0.7f + 0.3f * Mth.sin(t * 0.25f)), true);
                    FxRenderTypes.annulus(buffers.getBuffer(FxRenderTypes.GLOW), m, c.add(0, 0.08, 0), new Vec3(0, 1, 0), f.size, f.size + 0.18f, 44, 0.4f, 0.85f, 1, left * in, 0);
                }
                case Blades.FX_LETTERS -> {}
                default -> {
                    float k = t / f.life, out = 1 - (1 - k) * (1 - k), fade = (1 - k) * (1 - k);
                    VertexConsumer vc = buffers.getBuffer(FxRenderTypes.GLOW);
                    FxRenderTypes.annulus(vc, m, c, c.normalize(), 0, f.size * (0.6f + 0.5f * out), 36, 0.6f, 0.85f, 1, fade, 0);
                    FxRenderTypes.annulus(vc, m, c, new Vec3(0, 1, 0), f.size * 2 * out * 0.8f, f.size * 2 * out, 56, 0.3f, 0.6f, 1, 0, 0.9f * fade);
                }
            }
        }
        buffers.endBatch();
    }

    /** His sword, point down, the middle of its hilt at {@code c}. */
    public static void sword(MultiBufferSource buffers, Vec3 c, float turn, float size, boolean burns) {
        if (sword == null) sword = bake("greatsword", "greatsword");
        PoseStack pose = new PoseStack();
        pose.translate(c.x, c.y, c.z);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.mulPose(Axis.ZP.rotationDegrees(4));
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.scale(size, size, size);
        sword.resetPose();
        sword.setPos(0, 0, 0);
        sword.setRotation(0, 0, 0);
        sword.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SWORD)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        if (burns) sword.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SWORD_LIT)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
    }

    static void tex(VertexConsumer vc, Matrix4f m, Vec3 p, float u, float v, float[] rgb, float a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setUv(u, v).setColor(rgb[0], rgb[1], rgb[2], a);
    }
}
