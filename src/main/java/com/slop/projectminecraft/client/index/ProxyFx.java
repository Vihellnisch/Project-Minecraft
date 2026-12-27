package com.slop.projectminecraft.client.index;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.render.FxRenderTypes;
import com.slop.projectminecraft.index.IndexMob;
import com.slop.projectminecraft.index.Proselyte;
import com.slop.projectminecraft.index.Proxy;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import com.slop.projectminecraft.client.identity.IndexKitClient;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * What the Index's blades leave in the air. The trails are the blades' own: where each blade is through each clip is written beside
 * the clip (tools/gen_index_anim.py: "trail"), so what's drawn is exactly what was swept, where they stood as they swept it. Steel
 * with a gold edge; once unlocked, blue with a white one, and petals. Then what comes with a blow (Proxy.FX_*): bursts, rings, slams.
 */
public final class ProxyFx {
    private ProxyFx() {}

    /** Samples a tick in a trail; ticks a trail stays; how finely it's drawn. */
    private static final float RATE = 4, STAY = 5, FINE = 0.25f;

    // ------------------------------------------------------------------ blades

    private static final Map<String, Map<String, float[][]>> TRAILS = new HashMap<>();

    private record Stood(int t, Vec3 at, float yaw) {}

    /** Where each of them has been, tick by tick, latest first. */
    private static final Map<Entity, Deque<Stood>> BEEN = new WeakHashMap<>();

    /** Someone with a blade: whose clips, which one now (null: none) and since what age, how big they're drawn, how it burns; {@code writes}: letters come off it. */
    public record Who(LivingEntity e, String figure, @Nullable String clip, float start, float size, boolean blue, boolean writes) {}

    @Nullable
    private static Who who(Entity e) {
        if (e instanceof Proxy || e instanceof Proselyte) {
            IndexMob a = (IndexMob) e;
            return new Who(a, a.figure(), a.clip(a.state()), a.stateAt, FigureRenderer.size(a), FigureRenderer.unlocked(a), false);
        }
        return e instanceof AbstractClientPlayer p ? IndexKitClient.sweep(p) : null;
    }

    private static Map<String, float[][]> trails(String figure) {
        return TRAILS.computeIfAbsent(figure, f -> {
            Map<String, float[][]> out = new HashMap<>();
            String path = "/assets/" + ProjectMinecraft.MODID + "/models/entity/" + f + "_anim.json";
            try (var in = ProxyFx.class.getResourceAsStream(path)) {
                JsonObject o = in == null ? new JsonObject() : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("trail")) for (var e : o.getAsJsonObject("trail").entrySet()) {
                    var a = e.getValue().getAsJsonArray();
                    float[][] t = new float[a.size()][];
                    for (int i = 0; i < t.length; i++) {
                        var b = a.get(i).getAsJsonArray();
                        t[i] = new float[b.size()];
                        for (int j = 0; j < b.size(); j++) t[i][j] = b.get(j).getAsFloat();
                    }
                    out.put(e.getKey(), t);
                }
            } catch (Exception e) {
                ProjectMinecraft.LOGGER.error("Couldn't read {}", path, e);
            }
            return out;
        });
    }

    /** Point {@code k} (0 inner, 1 outer, then the next blade's) at {@code s} ticks into a clip, in the figure's units. */
    private static Vec3 point(float[][] t, float s, int k) {
        float f = Mth.clamp(s * RATE, 0, t.length - 1);
        int i = Math.min((int) f, t.length - 1), j = Math.min(i + 1, t.length - 1);
        float w = f - i;
        return new Vec3(Mth.lerp(w, t[i][k * 3], t[j][k * 3]), Mth.lerp(w, t[i][k * 3 + 1], t[j][k * 3 + 1]), Mth.lerp(w, t[i][k * 3 + 2], t[j][k * 3 + 2]));
    }

    /** How hard blade {@code b} is going, 0 to 1. */
    private static float haste(float[][] t, float s, int b) {
        double v = point(t, s + 0.25f, b * 2 + 1).distanceTo(point(t, s - 0.25f, b * 2 + 1)) * 2;
        return Mth.clamp((float) (v - 9) / 14, 0, 1);
    }

    /** ... in the world, with them standing where they stood {@code back} ticks before {@code age}. */
    private static Vec3 world(Vec3 v, Who w, float age) {
        LivingEntity a = w.e;
        Vec3 at = a.position();
        float yaw = a.yBodyRot;
        Deque<Stood> d = BEEN.get(w.e);
        if (d != null) {
            int n = Mth.floor(age);
            Stood hi = null, lo = null;
            for (Stood s : d) {
                if (s.t >= n) hi = s;
                if (s.t <= n - 1) {
                    lo = s;
                    break;
                }
            }
            if (lo == null) lo = hi;
            if (hi == null) hi = lo;
            if (hi != null) {
                at = lo.at.lerp(hi.at, age - n);
                yaw = Mth.rotLerp(age - n, lo.yaw, hi.yaw);
            }
        }
        return new Vec3(-v.x / 16, (24 - v.y) / 16, v.z / 16).scale(w.size).yRot((180 - yaw) * Mth.DEG_TO_RAD).add(at);
    }

    private static void blade(VertexConsumer vc, Matrix4f m, Who a, float partial, Vec3 cam, boolean light) {
        float[][] t = a.clip == null ? null : trails(a.figure).get(a.clip);
        if (t == null || t.length < 2) return;
        float age = a.e.tickCount + partial, since = age - a.start;
        if (since > t.length / RATE + STAY) return;
        boolean blue = a.blue, ink = a.writes && !blue, chains = a.figure.equals("gloria");
        float[] in = ink ? new float[]{0.01f, 0.01f, 0.03f} : blue ? new float[]{0.04f, 0.13f, 0.62f} : new float[]{0.55f, 0.56f, 0.6f}, out = ink ? new float[]{0.06f, 0.10f, 0.30f} : blue ? new float[]{0.45f, 0.75f, 1} : new float[]{0.98f, 0.93f, 0.78f},
                rim = ink || blue ? new float[]{0.35f, 0.65f, 1} : new float[]{1, 0.74f, 0.3f};
        for (int b = 0; b < t[0].length / 6; b++) {
            Vec3 i0 = null, o0 = null;
            float a0 = 0;
            for (float back = 0; back <= STAY; back += FINE) {
                float s = since - back;
                if (s < 0) break;
                float left = 1 - back / STAY, al = haste(t, s, b) * left * left;
                Vec3 i1 = world(point(t, s, b * 2), a, age - back).subtract(cam), o1 = world(point(t, s, b * 2 + 1), a, age - back).subtract(cam);
                if (i0 != null && (a0 > 0.01f || al > 0.01f)) {
                    Vec3 m0 = i0.lerp(o0, 0.72), m1 = i1.lerp(o1, 0.72);
                    if (!light) {
                        float k = chains ? 0.55f : 0.85f;
                        quad(vc, m, i0, m0, m1, i1, in, 0, a0 * k * 0.7f, al * k * 0.7f, 0);
                        quad2(vc, m, m0, o0, o1, m1, in, out, a0 * k * 0.7f, a0 * k, al * k, al * k * 0.7f);
                        FxRenderTypes.ribbon(vc, m, o0, o1, 0.07f, ink ? 0.45f : 1, ink ? 0.75f : 1, 1, a0 * 0.95f, al * 0.95f);
                    } else {
                        quad2(vc, m, m0, o0, o1, m1, rim, rim, 0, a0 * 0.5f, al * 0.5f, 0);
                        FxRenderTypes.ribbon(vc, m, o0, o1, 0.2f, rim[0], rim[1], rim[2], a0 * 0.4f, al * 0.4f);
                    }
                }
                i0 = i1;
                o0 = o1;
                a0 = al;
            }
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] col, float aa, float ab, float ac, float ad) {
        quad2(vc, m, a, b, c, d, col, col, aa, ab, ac, ad);
    }

    /** a and d in one colour, b and c in the other. */
    private static void quad2(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] in, float[] out, float aa, float ab, float ac, float ad) {
        FxRenderTypes.vertex(vc, m, a, in[0], in[1], in[2], aa);
        FxRenderTypes.vertex(vc, m, b, out[0], out[1], out[2], ab);
        FxRenderTypes.vertex(vc, m, c, out[0], out[1], out[2], ac);
        FxRenderTypes.vertex(vc, m, d, in[0], in[1], in[2], ad);
    }

    // ------------------------------------------------------------------ petals

    private static final class Petal {
        Vec3 at, was, v, up, side;
        float size, spin;
        int age, life, shade;
    }

    private static final List<Petal> PETALS = new ArrayList<>();
    private static final RandomSource R = RandomSource.create();
    private static final float[][] SHADES = {{0.10f, 0.22f, 0.85f}, {0.22f, 0.42f, 1}, {0.50f, 0.72f, 1}, {0.07f, 0.10f, 0.52f}, {0.84f, 0.93f, 1}};

    private static Vec3 any() {
        return new Vec3(R.nextGaussian(), R.nextGaussian(), R.nextGaussian()).normalize();
    }

    private static void petal(Vec3 at, Vec3 v, float size) {
        if (PETALS.size() > 900) return;
        Petal p = new Petal();
        p.at = p.was = at;
        p.v = v;
        p.up = any();
        p.side = p.up.cross(any()).normalize();
        p.size = size * (0.7f + R.nextFloat() * 0.6f);
        p.spin = (R.nextFloat() - 0.5f) * 0.7f;
        p.life = 16 + R.nextInt(18);
        p.shade = R.nextInt(SHADES.length);
        PETALS.add(p);
    }

    // ------------------------------------------------------------------ with a blow

    private static final class Fx {
        Vec3 at, dir;
        int what, age, life;
        float size;
        Vec3[] rays;
        float[] far;
    }

    private static final List<Fx> ALL = new ArrayList<>();

    public static void add(Vec3 at, Vec3 dir, int data) {
        Fx f = new Fx();
        f.at = at;
        f.dir = dir;
        f.what = data & 15;
        f.size = (data >> 4) / 10f;
        boolean slam = f.what == Proxy.FX_SLAM || f.what == Proxy.FX_SLAM_BLUE, hit = f.what == Proxy.FX_HIT || f.what == Proxy.FX_HIT_BLUE;
        f.life = hit ? 6 : f.what == Proxy.FX_GRIND ? 8 : 12;
        int n = hit ? 7 : slam ? 26 : f.what == Proxy.FX_GRIND ? 13 : f.what == Proxy.FX_BURST ? 10 : 0;
        f.rays = new Vec3[n];
        f.far = new float[n];
        for (int i = 0; i < n; i++) {
            Vec3 d = any();
            f.rays[i] = slam ? new Vec3(d.x, Math.abs(d.y) * 0.9 + 0.1, d.z).normalize() : d;
            f.far[i] = 0.5f + R.nextFloat() * 0.8f;
        }
        if (hit) f.rays[1] = f.rays[0].cross(any()).normalize();
        ALL.add(f);
        int petals = switch (f.what) {
            case Proxy.FX_BURST -> 26 + (int) (f.size * 12);
            case Proxy.FX_RING -> 40;
            case Proxy.FX_SLAM_BLUE -> 34;
            case Proxy.FX_HIT_BLUE -> 9;
            default -> 0;
        };
        for (int i = 0; i < petals; i++) {
            Vec3 d = any();
            if (f.what == Proxy.FX_RING) {
                Vec3 flat = new Vec3(d.x, 0, d.z).normalize();
                petal(at.add(flat.scale(f.size * (0.5 + R.nextFloat() * 0.5))), flat.cross(new Vec3(0, 1, 0)).scale(0.22).add(flat.scale(0.08)).add(0, 0.05, 0), 0.13f);
            } else petal(at.add(d.scale(0.25)), new Vec3(d.x, Math.abs(d.y) * 0.7, d.z).scale((0.12 + R.nextFloat() * 0.2) * (hit ? 0.7 : 0.5 + f.size * 0.25)), 0.13f);
        }
        var level = Minecraft.getInstance().level;
        if (f.what == Proxy.FX_GRIND && level != null)
            for (int i = 0; i < 16; i++) {
                Vec3 d = any();
                level.addParticle(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.55f, 0.02f, 0.03f), 1.1f), at.x + d.x * 0.3, at.y + d.y * 0.4, at.z + d.z * 0.3, d.x * 0.2, d.y * 0.2, d.z * 0.2);
            }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        ALL.removeIf(f -> ++f.age >= f.life);
        for (Petal p : PETALS) {
            p.was = p.at;
            p.at = p.at.add(p.v);
            p.v = p.v.scale(0.88).add(0, -0.006, 0);
            Vec3 u = p.up;
            p.up = u.scale(Math.cos(p.spin)).add(p.side.scale(Math.sin(p.spin)));
            p.side = p.side.scale(Math.cos(p.spin)).subtract(u.scale(Math.sin(p.spin)));
        }
        PETALS.removeIf(p -> ++p.age >= p.life);
        for (Letter l : LETTERS) {
            l.was = l.at;
            l.at = l.at.add(l.v);
            if (l.out != null && l.age == l.bursts) {
                l.v = l.out;
                l.life = l.age + 7;
            } else l.v = l.v.scale(0.86);
        }
        LETTERS.removeIf(l -> ++l.age >= l.life);
        for (Entity e : mc.level.entitiesForRendering()) {
            Who a = who(e);
            if (a == null) continue;
            Deque<Stood> d = BEEN.computeIfAbsent(e, k -> new ArrayDeque<>());
            if (d.isEmpty() || d.peekFirst().t != e.tickCount) d.addFirst(new Stood(e.tickCount, e.position(), a.e.yBodyRot));
            while (d.size() > 12) d.removeLast();
            String clip = a.clip;
            if (a.writes) {
                float[][] t = clip == null ? null : trails(a.figure).get(clip);
                if (t != null) write(a, t, e.tickCount - a.start);
                continue;
            }
            if (!a.blue) continue;
            float[][] t = trails(a.figure).get(clip == null ? "idle" : clip);
            if (t == null) continue;
            float s = clip == null ? 0 : e.tickCount - a.start;
            for (int b = 0; b < t[0].length / 6; b++) {
                float h = clip == null ? 0 : haste(t, s, b);
                int n = h > 0.3f ? t[0].length > 6 ? 1 : 4 : R.nextInt(5) == 0 && t[0].length == 6 ? 1 : 0;      // (a few always come off a burning blade)
                for (int i = 0; i < n; i++) {
                    float at = s - R.nextFloat();
                    Vec3 in = world(point(t, at, b * 2), a, e.tickCount), out = world(point(t, at, b * 2 + 1), a, e.tickCount), p = in.lerp(out, R.nextFloat());
                    petal(p, h > 0.3f ? any().scale(0.07) : new Vec3(0, 0.03, 0).add(any().scale(0.01)), h > 0.3f ? 0.12f : 0.07f);
                }
            }
        }
    }

    public static void clear() {
        ALL.clear();
        PETALS.clear();
        LETTERS.clear();
        BEEN.clear();
    }

    public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        List<Who> who = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            Who a = e.isInvisible() ? null : who(e);
            if (a != null) who.add(a);
        }
        if (who.isEmpty() && ALL.isEmpty() && PETALS.isEmpty() && LETTERS.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Matrix4f m = new Matrix4f();
        VertexConsumer vc = buffers.getBuffer(FxRenderTypes.SHADE);
        for (Who a : who) if (!mine(a)) blade(vc, m, a, partial, cam, false);
        for (Fx f : ALL) body(vc, m, f, f.at.subtract(cam), (f.age + partial) / f.life);
        for (Petal p : PETALS) {
            float t = (p.age + partial) / p.life, al = Math.min(1, (1 - t) * 2.2f);
            Vec3 c = p.was.lerp(p.at, partial).subtract(cam);
            float[] s = SHADES[p.shade], tip = {Math.min(1, s[0] + 0.3f), Math.min(1, s[1] + 0.3f), 1};
            Vec3 u = p.up.scale(p.size), w = p.side.scale(p.size * 0.45);
            FxRenderTypes.vertex(vc, m, c.subtract(u), s[0], s[1], s[2], al);
            FxRenderTypes.vertex(vc, m, c.add(w), s[0], s[1], s[2], al);
            FxRenderTypes.vertex(vc, m, c.add(u.scale(0.8)), tip[0], tip[1], tip[2], al);
            FxRenderTypes.vertex(vc, m, c.subtract(w), s[0], s[1], s[2], al);
        }
        buffers.endBatch(FxRenderTypes.SHADE);
        vc = buffers.getBuffer(FxRenderTypes.GLOW);
        for (Who a : who) {
            if (!mine(a)) blade(vc, m, a, partial, cam, true);
            if (a.writes && "brand".equals(a.clip)) stroke(vc, m, a, partial, cam);
        }
        for (Fx f : ALL) shine(vc, m, f, f.at.subtract(cam), (f.age + partial) / f.life);
        buffers.endBatch(FxRenderTypes.GLOW);
        if (!LETTERS.isEmpty()) letters(buffers, m, event.getCamera(), cam, partial);
    }

    /** Your own blade through your own eyes: the one in your hand is drawn elsewhere, so what it leaves would hang about on its own. */
    private static boolean mine(Who a) {
        Minecraft mc = Minecraft.getInstance();
        return a.e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    // ------------------------------------------------------------------ letters

    private static final class Letter {
        Vec3 at, was, v;
        float size, roll;
        int age, life, glyph, bursts;
        @Nullable Vec3 out;
    }

    private static final List<Letter> LETTERS = new ArrayList<>();
    private static final net.minecraft.resources.ResourceLocation LETTER = FigureRenderer.tex("fx_letters");

    /** A letter left in the air; {@code out}: where it goes, all at once, {@code bursts} ticks from now (null: it only fades). */
    public static void letter(Vec3 at, Vec3 v, float size, int life, @Nullable Vec3 out, int bursts) {
        if (LETTERS.size() > 700) return;
        Letter l = new Letter();
        l.at = l.was = at;
        l.v = v;
        l.size = size * (0.7f + R.nextFloat() * 0.6f);
        l.roll = (R.nextFloat() - 0.5f) * 0.9f;
        l.life = life;
        l.glyph = R.nextInt(16);
        l.out = out;
        l.bursts = bursts;
        LETTERS.add(l);
    }

    /** What an Index Messenger's blade writes as it goes: along its sweep, or (the brand) stroke by stroke off its point. */
    private static void write(Who a, float[][] t, float s) {
        if ("brand".equals(a.clip)) {
            if (s >= 3 && s <= 15) for (int i = 0; i < 2; i++) letter(world(point(t, s - R.nextFloat(), 1), a, a.e.tickCount).add(any().scale(0.12)), any().scale(0.006), 0.2f, (int) (22 - s) + R.nextInt(4), null, 0);
            return;
        }
        if (s > t.length / RATE + 1) return;
        for (int k = 0; k < 4; k++) {
            float at = s - k * 0.25f, h = haste(t, at, 0);
            if (h < 0.25f) continue;
            for (int i = 0; i < (a.blue ? 3 : 2); i++) {
                Vec3 in = world(point(t, at, 0), a, a.e.tickCount), out = world(point(t, at, 1), a, a.e.tickCount), p = in.lerp(out, 0.55 + R.nextFloat() * 0.55);
                letter(p.add(any().scale(0.1)), out.subtract(world(point(t, at - 0.25f, 1), a, a.e.tickCount)).scale(0.05).add(any().scale(0.01)), 0.24f, 9 + R.nextInt(9), null, 0);
            }
        }
    }

    /** The brand's strokes, as far as they've got: gone once it's been put to them. */
    private static void stroke(VertexConsumer vc, Matrix4f m, Who a, float partial, Vec3 cam) {
        float[][] t = trails(a.figure).get(a.clip);
        float age = a.e.tickCount + partial, s = age - a.start, left = Mth.clamp((21 - s) / 3, 0, 1);
        if (t == null || s < 3 || left <= 0) return;
        Vec3 last = null;
        for (float k = 3; k <= Math.min(s, 15); k += FINE) {
            Vec3 p = world(point(t, k, 1), a, age).subtract(cam);
            if (last != null) {
                FxRenderTypes.ribbon(vc, m, last, p, 0.34f, 0.1f, 0.35f, 1, 0.5f * left, 0.5f * left);
                FxRenderTypes.ribbon(vc, m, last, p, 0.09f, 0.75f, 0.92f, 1, left, left);
            }
            last = p;
        }
    }

    private static void letters(MultiBufferSource.BufferSource buffers, Matrix4f m, net.minecraft.client.Camera camera, Vec3 cam, float partial) {
        var type = net.minecraft.client.renderer.RenderType.entityTranslucent(LETTER);
        VertexConsumer vc = buffers.getBuffer(type);
        Vec3 left = new Vec3(camera.getLeftVector()), up = new Vec3(camera.getUpVector());
        for (Letter l : LETTERS) {
            float t = (l.age + partial) / l.life, al = Math.min(1, (1 - t) * 3) * Math.min(1, (l.age + partial) * 0.6f), c = Mth.cos(l.roll) * l.size, s = Mth.sin(l.roll) * l.size;
            Vec3 p = l.was.lerp(l.at, partial).subtract(cam), u = left.scale(-c).add(up.scale(s)), w = up.scale(c).add(left.scale(s));
            if (p.lengthSqr() < 1.2) continue;
            float u0 = l.glyph % 8 / 8f, v0 = l.glyph / 8 / 2f;
            put(vc, m, p.subtract(u).subtract(w), u0, v0 + 0.5f, al);
            put(vc, m, p.add(u).subtract(w), u0 + 0.125f, v0 + 0.5f, al);
            put(vc, m, p.add(u).add(w), u0 + 0.125f, v0, al);
            put(vc, m, p.subtract(u).add(w), u0, v0, al);
        }
        buffers.endBatch(type);
    }

    private static void put(VertexConsumer vc, Matrix4f m, Vec3 p, float u, float v, float a) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(1, 1, 1, a).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                .setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    /** A streak from the middle out: widest there, nothing at its end. */
    private static void spike(VertexConsumer vc, Matrix4f m, Vec3 from, Vec3 to, float w, float r, float g, float b, float a) {
        Vec3 side = to.subtract(from).cross(from.add(to));
        if (side.lengthSqr() < 1e-8) return;
        side = side.normalize().scale(w / 2);
        Vec3 mid = from.lerp(to, 0.25);
        FxRenderTypes.vertex(vc, m, from, r, g, b, a);
        FxRenderTypes.vertex(vc, m, mid.add(side), r, g, b, a);
        FxRenderTypes.vertex(vc, m, to, r, g, b, a * 0.6f);
        FxRenderTypes.vertex(vc, m, mid.subtract(side), r, g, b, a);
    }

    private static Vec3 round(double a) {
        return new Vec3(Math.cos(a), 0.12 * Math.sin(a + 0.8), Math.sin(a));
    }

    private static void body(VertexConsumer vc, Matrix4f m, Fx f, Vec3 c, float t) {
        float out = 1 - (1 - t) * (1 - t), fade = 1 - t;
        Vec3 up = new Vec3(0, 1, 0);
        switch (f.what) {
            case Proxy.FX_HIT, Proxy.FX_HIT_BLUE -> {
                boolean blue = f.what == Proxy.FX_HIT_BLUE;
                for (int i = 0; i < 2; i++) {
                    Vec3 d = f.rays[i].scale(0.5 + 0.7 * out);
                    spike(vc, m, c.subtract(d), c.add(d), 0.16f * fade, 1, 1, 1, fade);
                }
                for (int i = 2; i < f.rays.length; i++) {
                    Vec3 d = f.rays[i];
                    spike(vc, m, c.add(d.scale(0.2 + out * 0.5)), c.add(d.scale(0.3 + out * 0.9 * f.far[i])), 0.07f, blue ? 0.4f : 1, blue ? 0.7f : 0.8f, blue ? 1 : 0.4f, fade);
                }
            }
            case Proxy.FX_GRIND -> {
                for (int i = 0; i < f.rays.length; i++) {
                    Vec3 d = f.rays[i], to = c.add(d.scale((0.5 + f.far[i] * 0.8) * Math.min(1, t * 5)));
                    spike(vc, m, c.add(d.scale(0.1)), to, 0.26f * fade, 0.5f, 0, 0.02f, fade);
                    spike(vc, m, c.add(d.scale(0.1)), to, 0.15f * fade, 0.03f, 0, 0.01f, fade);
                }
            }
            case Proxy.FX_SLAM, Proxy.FX_SLAM_BLUE -> {
                boolean blue = f.what == Proxy.FX_SLAM_BLUE;
                float r = f.size * (0.3f + 0.9f * out), w = f.size * 0.5f * fade;
                FxRenderTypes.annulus(vc, m, c, up, Math.max(0, r - w), r, 40, blue ? 0.3f : 0.9f, blue ? 0.55f : 0.9f, blue ? 1 : 0.92f, 0, 0.8f * fade);
                FxRenderTypes.annulus(vc, m, c, up, r, r + 0.12f, 40, 1, 1, 1, 0.9f * fade, 0);
                for (int i = 0; i < f.rays.length; i++) {
                    Vec3 d = f.rays[i].scale(f.size * f.far[i]);
                    spike(vc, m, c.add(d.scale(out * 0.6)), c.add(d.scale(out)).subtract(0, t * t * 0.8, 0), 0.09f, blue ? 0.45f : 1, blue ? 0.75f : 0.55f, blue ? 1 : 0.1f, fade);
                }
            }
            case Proxy.FX_RING -> {
                // the sweep itself: brightest where the blade has got to, thinning behind it, never quite level
                float r = f.size * (0.8f + 0.25f * out);
                double head = Math.atan2(f.dir.z, f.dir.x) + out * 7.5;
                for (int i = 0; i < 64; i++) {
                    float u0 = i / 64f, u1 = (i + 1) / 64f, k0 = (1 - u0) * (1 - u0) * fade, k1 = (1 - u1) * (1 - u1) * fade;
                    Vec3 d0 = round(head - u0 * Mth.TWO_PI), d1 = round(head - u1 * Mth.TWO_PI);
                    float w0 = r * (0.12f + 0.34f * (1 - u0)), w1 = r * (0.12f + 0.34f * (1 - u1));
                    float[] deep = {0.05f, 0.16f, 0.75f}, pale = {0.45f, 0.75f, 1}, white = {1, 1, 1};
                    quad2(vc, m, c.add(d0.scale(r - w0)), c.add(d0.scale(r - w0 * 0.3)), c.add(d1.scale(r - w1 * 0.3)), c.add(d1.scale(r - w1)), deep, deep, 0, 0.7f * k0, 0.7f * k1, 0);
                    quad2(vc, m, c.add(d0.scale(r - w0 * 0.3)), c.add(d0.scale(r)), c.add(d1.scale(r)), c.add(d1.scale(r - w1 * 0.3)), deep, pale, 0.7f * k0, 0.95f * k0, 0.95f * k1, 0.7f * k1);
                    quad2(vc, m, c.add(d0.scale(r)), c.add(d0.scale(r + 0.09 * (1 - u0))), c.add(d1.scale(r + 0.09 * (1 - u1))), c.add(d1.scale(r)), white, white, k0, 0, 0, k1);
                }
            }
            default -> {
                for (int i = 0; i < f.rays.length; i++) {
                    Vec3 d = f.rays[i];
                    spike(vc, m, c.add(d.scale(out * f.size * 0.25)), c.add(d.scale(out * f.size * 0.6 * f.far[i])), 0.12f * fade, 0.75f, 0.9f, 1, fade);
                }
            }
        }
    }

    private static void shine(VertexConsumer vc, Matrix4f m, Fx f, Vec3 c, float t) {
        float out = 1 - (1 - t) * (1 - t), fade = (1 - t) * (1 - t);
        Vec3 look = c.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : c.normalize();
        switch (f.what) {
            case Proxy.FX_HIT -> FxRenderTypes.annulus(vc, m, c, look, 0, 0.7f, 14, 1, 0.8f, 0.45f, 0.6f * fade, 0);
            case Proxy.FX_HIT_BLUE -> FxRenderTypes.annulus(vc, m, c, look, 0, 0.9f, 14, 0.25f, 0.5f, 1, 0.8f * fade, 0);
            case Proxy.FX_GRIND -> FxRenderTypes.annulus(vc, m, c, look, 0, 0.8f, 14, 0.8f, 0.05f, 0.03f, 0.6f * fade, 0);
            case Proxy.FX_BURST -> {
                FxRenderTypes.annulus(vc, m, c, look, 0, f.size * 0.6f, 20, 0.3f, 0.55f, 1, 0.75f * fade, 0);
                float r = f.size * out;
                FxRenderTypes.annulus(vc, m, c, new Vec3(0, 1, 0), r * 0.7f, r, 40, 0.3f, 0.6f, 1, 0, 0.7f * fade);
            }
            case Proxy.FX_SLAM, Proxy.FX_SLAM_BLUE -> {
                boolean blue = f.what == Proxy.FX_SLAM_BLUE;
                FxRenderTypes.annulus(vc, m, c, look, 0, f.size * 0.6f, 20, blue ? 0.25f : 1, blue ? 0.5f : 0.6f, blue ? 1 : 0.25f, 0.6f * fade, 0);
            }
            default -> {
                float r = f.size * (0.8f + 0.25f * out);
                FxRenderTypes.annulus(vc, m, c, new Vec3(0, 1, 0), r * 0.7f, r, 56, 0.2f, 0.45f, 1, 0, 0.3f * fade);
            }
        }
    }
}
