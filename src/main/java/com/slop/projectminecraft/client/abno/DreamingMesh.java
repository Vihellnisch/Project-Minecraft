package com.slop.projectminecraft.client.abno;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.DataInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * The Dreaming Current's baked mesh and animations, as tools/gen_dreaming_model.py writes them: groups (pivot, rest rotation,
 * parent) holding per-face UV quads in model px (y up, front -z), and keyframed rotation/position channels per group. Posing
 * is the same as tools/preview_dreaming.py (which made the GIFs): world = parent * T(pos) * T(pivot) * Rz*Ry*Rx * T(-pivot).
 */
public final class DreamingMesh {
    static final ResourceLocation MESH = ResourceLocation.fromNamespaceAndPath(ProjectMinecraft.MODID, "models/entity/dreaming_current.bin");
    static final ResourceLocation ANIMS = ResourceLocation.fromNamespaceAndPath(ProjectMinecraft.MODID, "animations/dreaming_current.json");
    static final ResourceLocation WEAPON = ResourceLocation.fromNamespaceAndPath(ProjectMinecraft.MODID, "models/entity/ecstasy_weapon.bin");
    private static DreamingMesh instance, weapon;
    private static boolean failed, weaponFailed;

    final String[] names;
    final int[] parents;
    final float[][] pivots, rests;
    final float[][] quads;       // per group: 20 floats per quad (x, y, z, u, v) * 4
    final float[][] normals;     // per group: 3 floats per quad, outward, model space
    final Map<String, Anim> anims = new HashMap<>();

    record Anim(float length, boolean loop, Map<String, float[][]> rot, Map<String, float[][]> pos) {
    }

    public static DreamingMesh get() {
        if (instance == null && !failed) {
            try {
                instance = new DreamingMesh();
            } catch (Exception e) {
                failed = true;
                ProjectMinecraft.LOGGER.error("Dreaming Current mesh failed to load", e);
            }
        }
        return instance;
    }

    private static final Map<String, DreamingMesh> NAMED = new HashMap<>();

    /**
     * Another baked mesh in the same format: models/entity/{id}.bin, with animations/{id}.json when there is one (One Sin, ...).
     * Loaded once; null (logged once) if it fails.
     */
    public static DreamingMesh named(String id) {
        return named(id, id);
    }

    /** A mesh with another mesh's animations (Scorched Girl's three states share one set). */
    public static DreamingMesh named(String id, String animId) {
        String key = id + "|" + animId;
        if (NAMED.containsKey(key)) return NAMED.get(key);
        DreamingMesh m = null;
        try {
            ResourceLocation anims = ResourceLocation.fromNamespaceAndPath(ProjectMinecraft.MODID, "animations/" + animId + ".json");
            boolean hasAnims = Minecraft.getInstance().getResourceManager().getResource(anims).isPresent();
            m = new DreamingMesh(ResourceLocation.fromNamespaceAndPath(ProjectMinecraft.MODID, "models/entity/" + id + ".bin"), hasAnims ? anims : null);
        } catch (Exception e) {
            ProjectMinecraft.LOGGER.error("Mesh {} failed to load", id, e);
        }
        NAMED.put(key, m);
        return m;
    }

    /** Ecstasy, the weapon (tools/gen_ecstasy_weapon.py): a still mesh in a 16-unit item box. */
    public static DreamingMesh weapon() {
        if (weapon == null && !weaponFailed) {
            try {
                weapon = new DreamingMesh(WEAPON, null);
            } catch (Exception e) {
                weaponFailed = true;
                ProjectMinecraft.LOGGER.error("Ecstasy weapon mesh failed to load", e);
            }
        }
        return weapon;
    }

    private DreamingMesh() throws Exception {
        this(MESH, ANIMS);
    }

    private DreamingMesh(ResourceLocation meshFile, ResourceLocation animFile) throws Exception {
        var rm = Minecraft.getInstance().getResourceManager();
        try (InputStream in = rm.getResource(meshFile).orElseThrow().open(); DataInputStream d = new DataInputStream(new java.io.BufferedInputStream(in))) {
            if (d.readInt() != 0x44524D43 || d.readInt() != 1) throw new IllegalStateException("bad mesh header");
            int n = d.readInt();
            names = new String[n];
            parents = new int[n];
            pivots = new float[n][3];
            rests = new float[n][3];
            quads = new float[n][];
            normals = new float[n][];
            for (int g = 0; g < n; g++) {
                names[g] = d.readUTF();
                parents[g] = d.readInt();
                for (int i = 0; i < 3; i++) pivots[g][i] = d.readFloat();
                for (int i = 0; i < 3; i++) rests[g][i] = d.readFloat();
                int q = d.readInt();
                quads[g] = new float[q * 20];
                normals[g] = new float[q * 3];
                for (int i = 0; i < q * 20; i++) quads[g][i] = d.readFloat();
                for (int k = 0; k < q; k++) {
                    // corners wind inward (TL, TR, BR, BL seen from outside), so the outward normal is (BL-TL) x (TR-TL)
                    float[] a = quads[g];
                    int o = k * 20;
                    Vector3f e1 = new Vector3f(a[o + 15] - a[o], a[o + 16] - a[o + 1], a[o + 17] - a[o + 2]);
                    Vector3f e2 = new Vector3f(a[o + 5] - a[o], a[o + 6] - a[o + 1], a[o + 7] - a[o + 2]);
                    Vector3f nrm = e1.cross(e2);
                    if (nrm.lengthSquared() > 1e-12f) nrm.normalize();
                    normals[g][k * 3] = nrm.x;
                    normals[g][k * 3 + 1] = nrm.y;
                    normals[g][k * 3 + 2] = nrm.z;
                }
            }
        }
        if (animFile == null) return;
        try (InputStream in = rm.getResource(animFile).orElseThrow().open()) {
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                JsonObject a = e.getValue().getAsJsonObject();
                Map<String, float[][]> rot = new HashMap<>(), pos = new HashMap<>();
                for (Map.Entry<String, JsonElement> b : a.getAsJsonObject("bones").entrySet()) {
                    JsonObject ch = b.getValue().getAsJsonObject();
                    if (ch.has("rot")) rot.put(b.getKey(), keys(ch.getAsJsonArray("rot")));
                    if (ch.has("pos")) pos.put(b.getKey(), keys(ch.getAsJsonArray("pos")));
                }
                anims.put(e.getKey(), new Anim(a.get("length").getAsFloat(), a.get("loop").getAsBoolean(), rot, pos));
            }
        }
    }

    private static float[][] keys(JsonArray arr) {
        float[][] k = new float[arr.size()][4];
        for (int i = 0; i < arr.size(); i++) {
            JsonArray kf = arr.get(i).getAsJsonArray();
            for (int j = 0; j < 4; j++) k[i][j] = kf.get(j).getAsFloat();
        }
        return k;
    }

    /** Linear sample of a channel (time in seconds); null when the group has no keys there. */
    private static float[] sample(float[][] ks, float t, float[] out) {
        if (ks == null) return null;
        if (t <= ks[0][0]) return set(out, ks[0]);
        for (int i = 0; i + 1 < ks.length; i++) {
            float[] a = ks[i], b = ks[i + 1];
            if (t <= b[0]) {
                float f = b[0] == a[0] ? 0 : (t - a[0]) / (b[0] - a[0]);
                out[0] = a[1] + (b[1] - a[1]) * f;
                out[1] = a[2] + (b[2] - a[2]) * f;
                out[2] = a[3] + (b[3] - a[3]) * f;
                return out;
            }
        }
        return set(out, ks[ks.length - 1]);
    }

    private static float[] set(float[] out, float[] k) {
        out[0] = k[1];
        out[1] = k[2];
        out[2] = k[3];
        return out;
    }

    /**
     * Where group {@code group} has been moved to by animation {@code anim} at {@code time} s: the matrix taking its rest-pose
     * points to their animated place (mesh px); identity for an unknown group. (Wild Hunt Heathcliff rides Dullahan's body by it.)
     */
    public Matrix4f bone(String anim, float time, String group) {
        Anim a = anims.get(anim);
        float t = 0;
        if (a != null) t = a.loop ? (time % a.length + a.length) % a.length : Math.min(time, a.length);
        Matrix4f[] world = new Matrix4f[names.length];
        float[] r = new float[3], p = new float[3];
        for (int g = 0; g < names.length; g++) {
            float rx = rests[g][0], ry = rests[g][1], rz = rests[g][2];
            Matrix4f m = g == 0 || parents[g] < 0 ? new Matrix4f() : new Matrix4f(world[parents[g]]);
            if (a != null && sample(a.pos.get(names[g]), t, p) != null) m.translate(p[0], p[1], p[2]);
            if (a != null && sample(a.rot.get(names[g]), t, r) != null) {
                rx += r[0];
                ry += r[1];
                rz += r[2];
            }
            float[] o = pivots[g];
            m.translate(o[0], o[1], o[2]);
            m.rotateZ((float) Math.toRadians(rz)).rotateY((float) Math.toRadians(ry)).rotateX((float) Math.toRadians(rx));
            m.translate(-o[0], -o[1], -o[2]);
            world[g] = m;
            if (names[g].equals(group)) return m;
        }
        return new Matrix4f();
    }

    /** The position channel of {@code group} in {@code anim} at {@code time} s (already clamped or wrapped), or null. */
    public float[] pos(String anim, float time, String group) {
        Anim a = anims.get(anim);
        return a == null ? null : sample(a.pos.get(group), time, new float[3]);
    }

    /** Draws him posed by animation {@code anim} at {@code time} s (looping ones wrap, the others hold their last frame). */
    public void render(PoseStack pose, VertexConsumer vc, int light, int overlay, String anim, float time) {
        render(pose, vc, light, overlay, anim, time, null);
    }

    /** As {@link #render}, leaving out the groups {@code skip} names (their children still follow them). */
    public void render(PoseStack pose, VertexConsumer vc, int light, int overlay, String anim, float time, java.util.function.Predicate<String> skip) {
        render(pose, vc, light, overlay, anim, time, skip, null);
    }

    /** A change to a group's place before its own animation is applied (in its parent's space): its children follow it. */
    public interface Adjust {
        void apply(String group, Matrix4f m, float time);
    }

    /** As {@link #render}, with {@code adjust} changing groups' places first (the Blubbering Toad's tongue stretched to reach). */
    public void render(PoseStack pose, VertexConsumer vc, int light, int overlay, String anim, float time, java.util.function.Predicate<String> skip, Adjust adjust) {
        Anim a = anims.get(anim);
        float t = 0;
        if (a != null) t = a.loop ? (time % a.length + a.length) % a.length : Math.min(time, a.length);
        Matrix4f[] world = new Matrix4f[names.length];
        float[] r = new float[3], p = new float[3];
        PoseStack.Pose base = pose.last();
        java.util.Set<String> shut = new java.util.HashSet<>(2);
        for (int g = 0; g < names.length; g++) {
            float rx = rests[g][0], ry = rests[g][1], rz = rests[g][2];
            Matrix4f m = g == 0 || parents[g] < 0 ? new Matrix4f() : new Matrix4f(world[parents[g]]);
            if (adjust != null) adjust.apply(names[g], m, t);
            // a "lid" group (the Mountain's shut mouths) is only drawn while its animation lifts it to y 1000 (shut), placed back down
            // ... and its "teeth" group (the open mouth's teeth) is hidden while that lid is shut
            if (names[g].startsWith("teeth") && shut.contains(names[g].substring(5))) {
                world[g] = m;
                continue;
            }
            if (names[g].startsWith("lid")) {
                if (a == null || sample(a.pos.get(names[g]), t, p) == null || p[1] < 500) {
                    world[g] = m;
                    continue;
                }
                shut.add(names[g].substring(3));
                p[1] -= 1000;
                m.translate(p[0], p[1], p[2]);
            } else if (a != null) {
                if (sample(a.pos.get(names[g]), t, p) != null) m.translate(p[0], p[1], p[2]);
            }
            if (a != null) {
                if (sample(a.rot.get(names[g]), t, r) != null) {
                    rx += r[0];
                    ry += r[1];
                    rz += r[2];
                }
            }
            float[] o = pivots[g];
            m.translate(o[0], o[1], o[2]);
            m.rotateZ((float) Math.toRadians(rz)).rotateY((float) Math.toRadians(ry)).rotateX((float) Math.toRadians(rx));
            m.translate(-o[0], -o[1], -o[2]);
            world[g] = m;
            if (skip != null && skip.test(names[g])) continue;

            Matrix4f full = new Matrix4f(base.pose()).mul(m);
            Matrix3f nmat = new Matrix3f(base.normal()).mul(new Matrix3f(m).invert().transpose());
            float[] q = quads[g], nr = normals[g];
            Vector3f v = new Vector3f(), n = new Vector3f();
            for (int k = 0; k * 20 < q.length; k++) {
                n.set(nr[k * 3], nr[k * 3 + 1], nr[k * 3 + 2]);
                nmat.transform(n);
                if (n.lengthSquared() > 1e-12f) n.normalize();
                for (int c = 0; c < 4; c++) {
                    int o2 = k * 20 + c * 5;
                    full.transformPosition(q[o2], q[o2 + 1], q[o2 + 2], v);
                    vc.addVertex(v.x, v.y, v.z).setColor(-1).setUv(q[o2 + 3], q[o2 + 4]).setOverlay(overlay).setLight(light).setNormal(n.x, n.y, n.z);
                }
            }
        }
    }
}
