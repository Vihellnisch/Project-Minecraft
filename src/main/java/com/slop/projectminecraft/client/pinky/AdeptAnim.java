package com.slop.projectminecraft.client.pinky;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.pinky.Adept;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * An Adept's clips (models/entity/&lt;name&gt;_anim.json, tools/gen_adept_anim.py and gen_index_anim.py): keys of whole poses, each part's turn and place
 * and which parts show; between keys turns go the short way round, and a new move takes over from the last over a few ticks.
 */
public final class AdeptAnim {
    public static final float BLEND = 3;

    /** A pose: the whole figure's turn (about the hips) and place, and each part's. */
    public static final class Pose {
        public final Quaternionf root = new Quaternionf();
        public final Vector3f pos = new Vector3f();
        public final Map<String, Vector3f> at = new HashMap<>(), move = new HashMap<>();
        public final Map<String, Quaternionf> rot = new HashMap<>();
        Map<String, Boolean> show = Map.of();
        float t;
    }

    /** What an entity was last drawn as, and what it's blending from. */
    static final class Track {
        int move = -1;
        @Nullable Pose shown, from;
    }

    final Map<String, List<Pose>> clips = new HashMap<>();
    final Map<String, float[]> sway = new HashMap<>();
    final Set<String> hidden = new HashSet<>();

    /** {@code name}: the file, without _anim.json. */
    public AdeptAnim(String name) {
        String path = "/assets/" + ProjectMinecraft.MODID + "/models/entity/" + name + "_anim.json";
        try (InputStream in = AdeptAnim.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("missing " + path);
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement e : o.getAsJsonArray("hidden")) hidden.add(e.getAsString());
            for (var e : o.getAsJsonObject("sway").entrySet()) sway.put(e.getKey(), floats(e.getValue().getAsJsonArray()));
            for (var e : o.getAsJsonObject("clips").entrySet()) {
                List<Pose> keys = new ArrayList<>();
                for (JsonElement k : e.getValue().getAsJsonArray()) keys.add(key(k.getAsJsonObject()));
                clips.put(e.getKey(), keys);
            }
        } catch (Exception e) {
            throw new RuntimeException("Couldn't read " + path, e);
        }
    }

    static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    static Vector3f vec(JsonElement e) {
        float[] f = floats(e.getAsJsonArray());
        return new Vector3f(f[0], f[1], f[2]);
    }

    static Quaternionf quat(JsonElement e) {
        float[] f = floats(e.getAsJsonArray());
        return new Quaternionf(f[0], f[1], f[2], f[3]).normalize();
    }

    static Pose key(JsonObject o) {
        Pose p = new Pose();
        p.t = o.get("t").getAsFloat();
        p.root.set(quat(o.get("root")));
        p.pos.set(vec(o.get("pos")));
        for (var e : o.getAsJsonObject("at").entrySet()) p.at.put(e.getKey(), vec(e.getValue()));
        for (var e : o.getAsJsonObject("move").entrySet()) p.move.put(e.getKey(), vec(e.getValue()));
        for (var e : o.getAsJsonObject("rot").entrySet()) p.rot.put(e.getKey(), quat(e.getValue()));
        Map<String, Boolean> show = new HashMap<>();
        for (var e : o.getAsJsonObject("show").entrySet()) show.put(e.getKey(), e.getValue().getAsBoolean());
        p.show = show;
        return p;
    }

    /** {@code a} to {@code b} by {@code f}; a part only one of them turns is turned as that one has it. */
    public static Pose mix(Pose a, Pose b, float f, boolean showB) {
        Pose o = new Pose();
        a.root.slerp(b.root, f, o.root);
        a.pos.lerp(b.pos, f, o.pos);
        b.rot.forEach((n, q) -> {
            Quaternionf p = a.rot.get(n);
            o.rot.put(n, p == null ? q : p.slerp(q, f, new Quaternionf()));
        });
        a.rot.forEach(o.rot::putIfAbsent);
        mixAt(a.at, b.at, f, o.at);
        mixAll(a.move, b.move, f, o.move);
        o.show = showB ? b.show : a.show;
        return o;
    }

    private static final Vector3f ZERO = new Vector3f();

    /** Where the game has each limb (a key that doesn't say has it there). */
    private static final Map<String, Vector3f> HOME = Map.of("right_arm", new Vector3f(-5, 2, 0), "left_arm", new Vector3f(5, 2, 0), "right_leg", new Vector3f(-1.9f, 12, 0), "left_leg", new Vector3f(1.9f, 12, 0));

    private static void mixAt(Map<String, Vector3f> a, Map<String, Vector3f> b, float f, Map<String, Vector3f> out) {
        b.forEach((n, v) -> out.put(n, a.getOrDefault(n, HOME.getOrDefault(n, ZERO)).lerp(v, f, new Vector3f())));
        a.forEach((n, v) -> {
            if (!b.containsKey(n)) out.put(n, v.lerp(HOME.getOrDefault(n, ZERO), f, new Vector3f()));
        });
    }

    static void mixAll(Map<String, Vector3f> a, Map<String, Vector3f> b, float f, Map<String, Vector3f> out) {
        b.forEach((n, v) -> out.put(n, a.getOrDefault(n, ZERO).lerp(v, f, new Vector3f())));
        a.forEach((n, v) -> {
            if (!b.containsKey(n)) out.put(n, v.lerp(ZERO, f, new Vector3f()));
        });
    }

    /** The length of a clip. */
    public float length(String clip) {
        List<Pose> keys = clips.get(clip);
        return keys.get(keys.size() - 1).t;
    }

    public boolean has(String clip) {
        return clips.containsKey(clip);
    }

    public Pose at(String clip, float t) {
        List<Pose> keys = clips.get(clip);
        if (t <= keys.get(0).t || keys.size() == 1) return keys.get(0);
        for (int i = 1; i < keys.size(); i++) {
            Pose b = keys.get(i);
            if (t >= b.t) continue;
            Pose a = keys.get(i - 1);
            return mix(a, b, (t - a.t) / (b.t - a.t), false);
        }
        return keys.get(keys.size() - 1);
    }

    /** {@code a}'s pose now, taking over from whatever they were last doing. */
    Pose pose(Adept a, float partial) {
        Track tr = a.anim instanceof Track had ? had : new Track();
        a.anim = tr;
        float age = a.tickCount + partial, since = Math.max(0, age - a.stateAt);
        if (tr.move != a.move()) {
            tr.from = tr.move == -1 ? null : tr.shown;
            tr.move = a.move();
        }
        int st = a.state();
        Pose p;
        if (st == Adept.IDLE || st == Adept.LEAVE) {
            float walk = Mth.clamp(a.walkAnimation.speed(partial) * 1.3f, 0, 1), phase = a.walkAnimation.position(partial) * 0.6662f / Mth.TWO_PI;
            p = at("idle", 0);
            if (walk > 0.02f) p = mix(p, at("run", phase - Mth.floor(phase)), st == Adept.LEAVE ? walk * 0.4f : walk, false);
        } else if (st == Adept.SCENE) {
            float t = com.slop.projectminecraft.client.identity.CarveClient.adeptKey(a.getId(), partial);
            p = at(Adept.CLIPS[st], t >= 0 ? t : (float) com.slop.projectminecraft.identity.CarveScene.script(a.kind()).time(since));
        } else p = at(Adept.CLIPS[st], since + (st == Adept.S3_ON ? Adept.SKIP[a.kind()] : 0));
        if (tr.from != null) {
            if (since < BLEND) p = mix(tr.from, p, Mth.clamp((since + 0.5f) / BLEND, 0, 1), true);
            else tr.from = null;
        }
        tr.shown = p;
        return p;
    }

    // ------------------------------------------------------------------ onto the model

    /** A part turned by {@code q}, as the game turns its parts (z, then y, then x). */
    public static void turn(ModelPart m, Quaternionf q) {
        float x = q.x, y = q.y, z = q.z, w = q.w;
        float r20 = 2 * (x * z - w * y);
        if (Math.abs(r20) > 0.9999f) {
            m.zRot = 0;
            m.yRot = -Math.signum(r20) * Mth.HALF_PI;
            m.xRot = (float) Mth.atan2(-2 * (y * z - w * x), 1 - 2 * (x * x + z * z));
        } else {
            m.yRot = (float) Math.asin(-r20);
            m.xRot = (float) Mth.atan2(2 * (y * z + w * x), 1 - 2 * (x * x + y * y));
            m.zRot = (float) Mth.atan2(2 * (x * y + w * z), 1 - 2 * (y * y + z * z));
        }
    }

    /** The parts as {@code p} has them; what it doesn't name hangs as built, and cloth stirs ({@code wild}: how hard). */
    public void apply(Pose p, Map<String, ModelPart> parts, float age, float wild) {
        parts.forEach((n, m) -> {
            m.resetPose();
            m.visible = p.show.getOrDefault(n, !hidden.contains(n));
            if (!m.visible) return;
            Quaternionf q = p.rot.get(n);
            if (q != null) turn(m, q);
            Vector3f mv = p.move.get(n);
            if (mv != null) {
                m.x += mv.x;
                m.y += mv.y;
                m.z += mv.z;
            }
            float[] s = sway.get(n);
            if (s == null) return;
            float k = Mth.DEG_TO_RAD * (Mth.sin(age * 0.0785f - s[3]) + wild * Mth.sin(age * 0.6f - s[3] * 1.4f));
            m.xRot += s[0] * k;
            m.yRot += s[1] * k;
            m.zRot += s[2] * k;
        });
    }
}
