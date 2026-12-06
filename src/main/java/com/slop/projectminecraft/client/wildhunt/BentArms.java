package com.slop.projectminecraft.client.wildhunt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Arms with an elbow (the user's call: more natural than Minecraft's straight arm). An arm box is drawn in two halves split
 * halfway down (6 of its 12 units): the upper half on the shoulder, the forearm turned about the elbow. The texture is the
 * usual box UV, each half showing its own rows of the arm's sides; each half runs a little past the cut (overlap) and the cut
 * is capped, so a bend never opens a hole or shows what's under it. Same layout as tools/preview_humanoid.arm_texels.
 */
public final class BentArms {
    private BentArms() {}

    public static final float SPLIT = 6;

    /**
     * One arm: {@code arm} posed as the shoulder (its pivot and rotation), then the forearm bent by {@code elbow} (radians about
     * x; negative lifts the hand forward). {@code left}: the left arm's box (x -1..3) rather than the right's (x -3..1).
     * Draws the box at (u, v) inflated by {@code inflate}; {@code overlap} units past the cut on each half.
     */
    public static void render(PoseStack pose, VertexConsumer vc, ModelPart arm, boolean left, float elbow, float elbowYaw,
                              int u, int v, float inflate, float overlap, int light, int overlay, int color, int texW, int texH) {
        render(pose, vc, arm, left, elbow, elbowYaw, u, v, inflate, overlap, light, overlay, color, texW, texH, 4);
    }

    /** As above, for an arm {@code w} units wide (3: a slim player's). */
    public static void render(PoseStack pose, VertexConsumer vc, ModelPart arm, boolean left, float elbow, float elbowYaw,
                              int u, int v, float inflate, float overlap, int light, int overlay, int color, int texW, int texH, float w) {
        float x0 = left ? -1 : -(w - 1), y0 = -2, z0 = -2, h = 12, d = 4;
        pose.pushPose();
        arm.translateAndRotate(pose);
        half(pose, vc, u, v, x0, y0, z0, w, h, d, inflate, y0, y0 + SPLIT + overlap, true, false, light, overlay, color, texW, texH);
        forearm(pose, left, elbow, elbowYaw);
        half(pose, vc, u, v, x0, y0, z0, w, h, d, inflate, y0 + SPLIT - overlap, y0 + h, false, true, light, overlay, color, texW, texH);
        pose.popPose();
    }

    /** Moves the pose (already on the arm) onto the forearm: about the elbow. Items held in the hand go after this. */
    public static void forearm(PoseStack pose, boolean left, float elbow, float elbowYaw) {
        float ex = (left ? 1 : -1) / 16f, ey = (-2 + SPLIT) / 16f;
        pose.translate(ex, ey, 0);
        if (elbowYaw != 0) pose.mulPose(Axis.YP.rotation(elbowYaw));
        pose.mulPose(Axis.XP.rotation(elbow));
        pose.translate(-ex, -ey, 0);
    }

    /** The hand, in the forearm's space (units / 16): the middle of the arm box's bottom. */
    public static void toHand(PoseStack pose, boolean left) {
        pose.translate((left ? 1 : -1) / 16f, 10 / 16f, 0);
    }

    /**
     * The part of a box (x0..x0+w, y0..y0+h, z0..z0+d, units) between heights ya and yb, box UV at (u, v): its four sides
     * (each showing its rows ya..yb of the full side), the top face at ya if {@code top}, the bottom face at yb if
     * {@code bottom}. Vertex order and UV corners as vanilla's ModelPart.Cube.
     */
    static void half(PoseStack pose, VertexConsumer vc, float u, float v, float x0, float y0, float z0, float w, float h, float d,
                     float g, float ya, float yb, boolean top, boolean bottom, int light, int overlay, int color, int texW, int texH) {
        float X0 = (x0 - g) / 16, X1 = (x0 + w + g) / 16, Z0 = (z0 - g) / 16, Z1 = (z0 + d + g) / 16;
        float Ya = (ya - (ya <= y0 ? g : 0)) / 16, Yb = (yb + (yb >= y0 + h ? g : 0)) / 16;
        float f4 = u, f5 = u + d, f6 = f5 + w, f7 = f6 + w, f8 = f6 + d, f9 = f8 + w;
        float f10 = v, f11 = v + d;
        float va = f11 + (ya - y0), vb = f11 + (yb - y0);
        PoseStack.Pose last = pose.last();
        Matrix4f m = last.pose();
        // vertices, as vanilla names them (with this half's heights)
        float[] p0 = {X0, Ya, Z0}, p1 = {X1, Ya, Z0}, p2 = {X1, Yb, Z0}, p3 = {X0, Yb, Z0}, p4 = {X0, Ya, Z1}, p5 = {X1, Ya, Z1}, p6 = {X1, Yb, Z1}, p7 = {X0, Yb, Z1};
        if (top) quad(vc, last, p5, p4, p0, p1, f5, f10, f6, f11, 0, -1, 0, light, overlay, color, texW, texH);
        if (bottom) quad(vc, last, p2, p3, p7, p6, f6, f11, f7, f10, 0, 1, 0, light, overlay, color, texW, texH);
        quad(vc, last, p0, p4, p7, p3, f4, va, f5, vb, -1, 0, 0, light, overlay, color, texW, texH);
        quad(vc, last, p1, p0, p3, p2, f5, va, f6, vb, 0, 0, -1, light, overlay, color, texW, texH);
        quad(vc, last, p5, p1, p2, p6, f6, va, f8, vb, 1, 0, 0, light, overlay, color, texW, texH);
        quad(vc, last, p4, p5, p6, p7, f8, va, f9, vb, 0, 0, 1, light, overlay, color, texW, texH);
    }

    /** A polygon as vanilla's: corner 0 gets (u2, v1), 1 (u1, v1), 2 (u1, v2), 3 (u2, v2). */
    static void quad(VertexConsumer vc, PoseStack.Pose last, float[] a, float[] b, float[] c, float[] e, float u1, float v1, float u2, float v2,
                     float nx, float ny, float nz, int light, int overlay, int color, int texW, int texH) {
        Vector3f n = last.normal().transform(new Vector3f(nx, ny, nz));
        float[][] pts = {a, b, c, e};
        float[][] uvs = {{u2, v1}, {u1, v1}, {u1, v2}, {u2, v2}};
        for (int i = 0; i < 4; i++) {
            Vector3f q = last.pose().transformPosition(pts[i][0], pts[i][1], pts[i][2], new Vector3f());
            vc.addVertex(q.x, q.y, q.z, color, uvs[i][0] / texW, uvs[i][1] / texH, overlay, light, n.x, n.y, n.z);
        }
    }
}
