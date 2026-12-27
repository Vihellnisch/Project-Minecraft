package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Vector3f;

/**
 * What the distorted Messenger has of whoever it is, off their own skin (both its layers): the head, torn in two along the mouth and broken at
 * the brow; hair run out of it; the body, drawn long, its chest open; sleeves that come to nothing. Cut in half pixels.
 * tools/gen_index_distort.py makes what goes in and over it: S, TOP, GAP, the seam, the wound and the hinge are the same there.
 */
final class OwnSkin {
    private OwnSkin() {}

    private static final float S = 1.2f, TOP = -10.4f, GAP = 1.1f, HINGE_Y = TOP + S * 5.5f + 0.6f, HINGE_Z = 0.8f;
    private static final int WHOLE = 0xFFFFFFFF, TORN = 0xFF3A3440, INKED = 0xFF16141A;

    private record Quad(Vector3f[] at, float[] uv, Vector3f n, int color) {}

    /** What colour the skin's laid over with there (pixels: off the middle, down from the top, off the middle), 0: none of it. */
    private interface Cut {
        int at(char face, float x, float r, float z);
    }

    private static final Map<String, List<Quad>> MESHES = new HashMap<>();

    // ------------------------------------------------------------------ where it's cut

    private static float noise(int a, int b) {
        float f = Mth.sin(a * 127.1f + b * 311.7f) * 43758.547f;
        return f - Mth.floor(f);
    }

    /** The row of the head it's torn along. */
    private static float seam(float x, float back) {
        return 6.8f - 0.9f * (float) Math.pow(Math.min(Math.abs(x), 4) / 4, 1.5) - 0.1f * back;
    }

    private static boolean jaw(float x, float r, float z) {
        return z + 4 < 4.5f && r > seam(x, z + 4);
    }

    /** From where the brow's broken, over the face and round the side of it. */
    private static final float[][] FACE = {{2.6f, 2, 1.3f, 1.3f, 0.3f, 1.1f, -0.4f, 0}, {2.8f, 3, 3.7f, 4.1f, 3.2f, 5.2f, 3.8f, 6.2f}}, SIDE = {{1.6f, 2, 3, 2.9f, 4.2f, 2.3f, 6, 3.6f}, {3, 2.9f, 3.3f, 4.4f}};

    private static boolean near(float[][] lines, float a, float b) {
        for (float[] l : lines) for (int i = 0; i + 3 < l.length; i += 2) {
            float dx = l[i + 2] - l[i], dy = l[i + 3] - l[i + 1], t = Mth.clamp(((a - l[i]) * dx + (b - l[i + 1]) * dy) / (dx * dx + dy * dy), 0, 1);
            if (Mth.square(a - l[i] - t * dx) + Mth.square(b - l[i + 1] - t * dy) < 0.09f) return true;
        }
        return false;
    }

    private static boolean broken(char face, float x, float r, float z) {
        float rag = 0.5f * noise((int) (r * 2), 3);
        boolean row = r > 1 && r < 3.1f;
        return switch (face) {
            case 'f' -> row && x > 2.3f + rag || near(FACE, x, r);
            case 'l' -> row && z + 4 < 1.1f + rag || near(SIDE, z + 4, r);
            default -> false;
        };
    }

    /** Half how wide the chest's open, {@code y} down from the shoulders. */
    private static float wound(float y) {
        float k = (y - 6.6f) / (y < 6.6f ? 5.2f : 7.4f);
        return Math.abs(k) >= 1 ? 0 : 3.7f * (k < 0 ? Mth.sqrt(1 - k * k) : 1 - (float) Math.pow(k, 1.6));
    }

    private static final Cut HEAD = (f, x, r, z) -> f == 'b' ? z + 4 > 4.5f ? WHOLE : 0 : jaw(x, r, z) && f != 't' || broken(f, x, r, z) ? 0 : WHOLE,
            JAW = (f, x, r, z) -> f != 't' && f != 'k' && (f == 'b' ? z + 4 < 4.5f : jaw(x, r, z)) && !broken(f, x, r, z) ? WHOLE : 0,
            BODY = (f, x, r, z) -> f == 'f' && Math.abs(x) * S < wound(r * 1.45f) + 0.55f * (noise((int) (r * 2), x < 0 ? 1 : 2) - 0.4f) ? 0 : WHOLE,
            SLEEVE = (f, x, r, z) -> {
                if (f == 'b') return 0;
                int c = f == 'f' || f == 'k' ? (int) ((x + 4) * 2) + (f == 'f' ? 0 : 40) : (int) ((z + 4) * 2) + (f == 'l' ? 80 : 120);
                float end = 4.8f + 2.6f * noise(c, 5), k = Mth.clamp((r - end + 2.2f) / 2, 0, 1);
                return f != 't' && r > end ? 0 : lerp(k, WHOLE, INKED);
            };

    private static int lerp(float k, int a, int b) {
        int o = 0xFF000000;
        for (int s = 0; s < 24; s += 8) o |= (int) Mth.lerp(k, a >> s & 255, b >> s & 255) << s;
        return o;
    }

    // ------------------------------------------------------------------ the pieces

    /**
     * A box of the skin ({@code u}, {@code v}: its corner there; w, h, d pixels) by half pixels, {@code sx, sy, sz} units to one, its layer {@code out}
     * pixels proud, its top's middle at {@code at}.
     */
    private static List<Quad> box(int u, int v, int w, int h, int d, float sx, float sy, float sz, float out, Vector3f at, Cut cut) {
        List<Quad> q = new ArrayList<>();
        float gx = 1 + 2 * out / w, gy = 1 + 2 * out / h, gz = 1 + 2 * out / d;
        for (char f : new char[]{'f', 'k', 'l', 'r', 't', 'b'}) {
            boolean ends = f == 't' || f == 'b', sides = f == 'l' || f == 'r';
            int cols = 2 * (sides ? d : w), rows = 2 * (ends ? d : h);
            float u0 = switch (f) {
                case 'r' -> u;
                case 'f', 't' -> u + d;
                case 'l', 'b' -> u + d + w;
                default -> u + 2 * d + w;
            }, v0 = ends ? v : v + d;
            Vector3f n = switch (f) {
                case 'f' -> new Vector3f(0, 0, -1);
                case 'k' -> new Vector3f(0, 0, 1);
                case 'l' -> new Vector3f(1, 0, 0);
                case 'r' -> new Vector3f(-1, 0, 0);
                case 't' -> new Vector3f(0, -1, 0);
                default -> new Vector3f(0, 1, 0);
            };
            for (int i = 0; i < cols; i++) for (int j = 0; j < rows; j++) {
                float[] m = place(f, (i + 0.5f) / 2, (j + 0.5f) / 2, w, h, d);
                int c = cut.at(f, m[0], m[1], m[2]);
                if (c == 0) continue;
                if (!ends) for (int[] o : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                    int a = i + o[0], b = j + o[1];
                    if (a < 0 || b < 0 || a >= cols || b >= rows) continue;
                    float[] e = place(f, (a + 0.5f) / 2, (b + 0.5f) / 2, w, h, d);
                    if (cut.at(f, e[0], e[1], e[2]) == 0) c = TORN;
                }
                Vector3f[] p = new Vector3f[4];
                float[] uv = new float[8];
                for (int k = 0; k < 4; k++) {
                    float a = (i + (k == 1 || k == 2 ? 1 : 0)) / 2f, b = (j + (k > 1 ? 1 : 0)) / 2f;
                    float[] e = place(f, a, b, w, h, d);
                    p[k] = new Vector3f(e[0] * gx * sx, (e[1] * gy - out) * sy, e[2] * gz * sz).add(at);
                    uv[k * 2] = (u0 + a) / 64;
                    uv[k * 2 + 1] = (v0 + b) / 64;
                }
                q.add(new Quad(p, uv, n, c));
            }
        }
        return q;
    }

    /** Where a face's own column and row are on the box: off the middle, down from the top, off the middle. */
    private static float[] place(char f, float a, float b, int w, int h, int d) {
        return switch (f) {
            case 'f' -> new float[]{a - w / 2f, b, -d / 2f};
            case 'k' -> new float[]{w / 2f - a, b, d / 2f};
            case 'l' -> new float[]{w / 2f, b, a - d / 2f};
            case 'r' -> new float[]{-w / 2f, b, d / 2f - a};
            case 't' -> new float[]{a - w / 2f, 0, d / 2f - b};
            default -> new float[]{a - w / 2f, h, d / 2f - b};
        };
    }

    /** Their hair, run out from under the head: each lock down its own column of it, to ink. */
    private static List<Quad> hair(int u, float out) {
        List<Quad> q = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            // (the back's eight columns, and the four behind each ear)
            char f = i < 8 ? 'k' : i < 12 ? 'l' : 'r';
            float a = i < 8 ? i : i < 12 ? i - 4 : i - 12, L = 1.8f + 3.4f * noise(i, 9) * (f == 'k' ? 1 : 0.75f);
            float u0 = u + (f == 'r' ? 0 : f == 'l' ? 16 : 24) + a;
            Vector3f n = f == 'k' ? new Vector3f(0, 0, 1) : new Vector3f(f == 'l' ? 1 : -1, 0, 0);
            float[] mid = place(f, a + 0.5f, 0, 8, 8, 8);
            Vector3f side = f == 'k' ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
            float sign = f == 'l' ? 1 : -1;
            for (int j = 0; j < 4; j++) {
                Vector3f[] p = new Vector3f[4];
                float[] uv = new float[8];
                for (int k = 0; k < 4; k++) {
                    float t = (j + (k > 1 ? 1 : 0)) / 4f, wide = 0.5f * (t < 0.6f ? 1.05f : 1.05f - (t - 0.6f) * 1.9f), s = k == 1 || k == 2 ? 1 : -1;
                    float lift = out + 0.12f + 0.55f * Mth.sin(t * 2.6f) * (0.5f + noise(i, 2));
                    p[k] = new Vector3f(mid[0] * S, TOP + S * 6.4f + (S * 1.6f + L) * t, mid[2] * S).add(new Vector3f(n).mul(lift * S)).add(new Vector3f(side).mul(s * sign * wide * S));
                    uv[k * 2] = (u0 + 0.5f + s * 0.45f) / 64;
                    uv[k * 2 + 1] = (8 + 1.5f + 4.5f * t) / 64;
                }
                q.add(new Quad(p, uv, n, lerp(Mth.clamp((j - 0.6f) / 2.2f, 0, 1), WHOLE, INKED)));
            }
        }
        return q;
    }

    private static List<Quad> mesh(String n, boolean slim, boolean over) {
        return MESHES.computeIfAbsent(n + slim + over, k -> {
            Vector3f crown = new Vector3f(0, TOP, 0);
            int w = slim ? 3 : 4;
            return switch (n) {
                case "head" -> box(over ? 32 : 0, 0, 8, 8, 8, S, S, S, over ? 0.5f : 0, crown, HEAD);
                case "jaw" -> box(over ? 32 : 0, 0, 8, 8, 8, S, S, S, over ? 0.5f : 0, new Vector3f(0, TOP + GAP - HINGE_Y, -HINGE_Z), JAW);
                case "hair" -> hair(over ? 32 : 0, over ? 0.5f : 0);
                case "body" -> box(16, over ? 32 : 16, 8, 12, 4, S, 1.45f, 1.3f, over ? 0.25f : 0, new Vector3f(), BODY);
                case "right" -> box(40, over ? 32 : 16, w, 12, 4, S, 1.25f, S, over ? 0.25f : 0, new Vector3f(), SLEEVE);
                default -> box(over ? 48 : 32, 48, w, 12, 4, S, 1.25f, S, over ? 0.25f : 0, new Vector3f(), SLEEVE);
            };
        });
    }

    // ------------------------------------------------------------------ drawing it

    /** Each piece on its own part, the parts as posed: {@code body} > torso > skull > jaw, torso > the stumps. */
    static void draw(AbstractClientPlayer p, ModelPart body, java.util.function.Function<String, ModelPart> parts, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        PlayerSkin skin = p.getSkin();
        boolean slim = skin.model() == PlayerSkin.Model.SLIM;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(skin.texture()));
        pose.pushPose();
        body.translateAndRotate(pose);
        parts.apply("torso").translateAndRotate(pose);
        both("body", slim, p.isModelPartShown(PlayerModelPart.JACKET), pose, vc, light, overlay);
        for (boolean left : new boolean[]{false, true}) {
            pose.pushPose();
            parts.apply(left ? "stump_l" : "stump_r").translateAndRotate(pose);
            both(left ? "left" : "right", slim, p.isModelPartShown(left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE), pose, vc, light, overlay);
            pose.popPose();
        }
        boolean hat = p.isModelPartShown(PlayerModelPart.HAT);
        parts.apply("skull").translateAndRotate(pose);
        both("head", false, hat, pose, vc, light, overlay);
        both("hair", false, hat, pose, vc, light, overlay);
        parts.apply("jaw").translateAndRotate(pose);
        both("jaw", false, hat, pose, vc, light, overlay);
        pose.popPose();
    }

    private static void both(String n, boolean slim, boolean over, PoseStack pose, VertexConsumer vc, int light, int overlay) {
        put(mesh(n, slim, false), pose.last(), vc, light, overlay);
        if (over) put(mesh(n, slim, true), pose.last(), vc, light, overlay);
    }

    private static void put(List<Quad> quads, PoseStack.Pose pose, VertexConsumer vc, int light, int overlay) {
        for (Quad q : quads) for (int k = 0; k < 4; k++) {
            Vector3f v = q.at[k];
            vc.addVertex(pose, v.x / 16, v.y / 16, v.z / 16).setColor(q.color).setUv(q.uv[k * 2], q.uv[k * 2 + 1]).setOverlay(overlay).setLight(light).setNormal(pose, q.n.x, q.n.y, q.n.z);
        }
    }

    // ------------------------------------------------------------------ their colour

    private static final Map<ResourceLocation, Integer> TONES = new HashMap<>();

    /** The colour of their hands (of their face, if they've something dark on those): what shows where the claws' gloves have split. */
    static int tone(AbstractClientPlayer p) {
        ResourceLocation at = p.getSkin().texture();
        Integer had = TONES.get(at);
        if (had != null) return had;
        var tex = Minecraft.getInstance().getTextureManager().getTexture(at);
        tex.bind();
        int w = GlStateManager._getTexLevelParameter(3553, 0, 4096), h = GlStateManager._getTexLevelParameter(3553, 0, 4097);
        if (w < 64 || h != w) return 0xFFC69680;                                    // (not there yet)
        int tone;
        try (NativeImage img = new NativeImage(w, h, false)) {
            img.downloadTexture(0, false);
            tone = middle(img, w / 64, 44, 29, 47, 32);
            if (light(tone) < 60) tone = middle(img, w / 64, 9, 13, 15, 15);
        }
        TONES.put(at, tone);
        return tone;
    }

    private static int light(int c) {
        return ((c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255)) / 10;
    }

    /** The middle one of those pixels, by how light they are (the average of an odd lot is nobody's colour). */
    private static int middle(NativeImage img, int k, int x0, int y0, int x1, int y1) {
        List<Integer> all = new ArrayList<>();
        for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++) {
            int c = img.getPixelRGBA(x * k, y * k);                                 // (it's ABGR)
            all.add(0xFF000000 | (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255);
        }
        all.sort(java.util.Comparator.comparingInt(OwnSkin::light));
        return all.get(all.size() / 2);
    }

    static void clear() {
        TONES.clear();
    }
}
