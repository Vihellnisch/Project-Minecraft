package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.toad.BlubberingToad;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws the Blubbering Toad (tools/gen_toad_model.py: model px, its nose toward -z, its feet at 0): the rock lit as anything is,
 * its eyes, warts, lip and drool a second time at full brightness. Each eye flies out on a bundle of twisted resin cords drawn here
 * from deep in its socket to the back of the eye, however far the animation throws it (as Limbus's eye trail). A broken eye (and
 * its cords) is hidden and resin pours from the empty socket instead (the ooze groups, hidden while the eye is whole).
 */
public class BlubberingToadRenderer extends EntityRenderer<BlubberingToad> {
    public static final ResourceLocation TEXTURE = ProjectMinecraft.id("textures/entity/blubbering_toad.png");
    /** About 5 blocks wide, 4.5 tall and 7 long. */
    public static final float SCALE = 2.35f;
    /** gen_toad_model: the eyes' centres, their sockets' outward axes and their radius (model px). */
    private static final float[][] EYE_C = {{-12.32f, 23.02f, -12.16f}, {11.88f, 22.88f, -11.97f}};
    private static final float[][] AXIS = {{-0.884f, 0.283f, -0.371f}, {0.884f, 0.283f, -0.371f}};
    private static final float EYE_R = 5.6f;
    /** Cord colours: palette slots 0..3 of the toad's texture (RESIN_DD, RESIN_D, RESIN, CYAN; gen_toad_model.CORD_COLOURS). */
    private static final int[] STRAND_COLOUR = {0, 1, 0, 3, 1, 2, 0};
    private static final int SEGS = 18;
    /** Its egg (tools/gen_toad_egg.py, 20 px tall): about 1.4 blocks; left under the ink at the end of its death (BlubberingToad.HIDE_AT). */
    public static final ResourceLocation EGG_TEXTURE = ProjectMinecraft.id("textures/entity/blubbering_toad_egg.png");
    public static final float EGG_SCALE = 1.12f;
    /** Gloomy Slap's sweep reaches this far (blocks); Crying Slap and the grab reach their target (BlubberingToad.reach). */
    private static final float SWEEP_REACH = 6.5f;

    public BlubberingToadRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 2.8f;
    }

    @Override
    public ResourceLocation getTextureLocation(BlubberingToad e) {
        return TEXTURE;
    }

    @Override
    public void render(BlubberingToad e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        DreamingMesh mesh = DreamingMesh.named("blubbering_toad"), glow = DreamingMesh.named("blubbering_toad_glow", "blubbering_toad");
        if (mesh != null) {
            pose.pushPose();
            float yawNow = Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot);
            int anim = Mth.clamp(e.anim(), 0, BlubberingToad.ANIMS.length - 1);
            String a = BlubberingToad.ANIMS[anim];
            float t = e.animTime(partialTick);
            int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
            if (e.deathTime > 0) {
                // its death after its animation: Limbus's burst (ToadDeathFx); under the ink it's gone, and its egg is there when it clears
                float d = e.deathTime + partialTick;
                ToadDeathFx.render(e, d, partialTick, pose, buffers, entityRenderDispatcher.cameraOrientation());
                if (d >= BlubberingToad.HIDE_AT) {
                    net.minecraft.core.BlockPos ep = e.eggPos();
                    double ex = Mth.lerp(partialTick, e.xo, e.getX()), ey = Mth.lerp(partialTick, e.yo, e.getY()), ez = Mth.lerp(partialTick, e.zo, e.getZ());
                    pose.translate(ep.getX() + 0.5 - ex, ep.getY() - ey, ep.getZ() + 0.5 - ez);
                    pose.mulPose(Axis.YP.rotationDegrees(180f - e.eggYaw()));
                    float k = EGG_SCALE / 16f * 0.99f;   // just inside the egg block's own (drawn over it once it's down)
                    pose.scale(k, k, k);
                    drawEgg(pose, buffers, light, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                    super.render(e, yaw, partialTick, pose, buffers, light);
                    return;
                }
                // lit up by the splash for a moment
                float white = d >= BlubberingToad.FX_AT ? Mth.clamp(1 - (d - BlubberingToad.FX_AT) / 6f, 0, 1) : 0;
                overlay = OverlayTexture.pack(OverlayTexture.u(white), OverlayTexture.v(false));
                pose.mulPose(Axis.YP.rotationDegrees(180f - yawNow));
                pose.scale(SCALE / 16f, SCALE / 16f, SCALE / 16f);
            } else {
                pose.mulPose(Axis.YP.rotationDegrees(180f - yawNow));
                pose.scale(SCALE / 16f, SCALE / 16f, SCALE / 16f);
            }
            int b = e.broken();
            boolean bl = (b & BlubberingToad.EYE_L) != 0, br = (b & BlubberingToad.EYE_R) != 0;
            java.util.function.Predicate<String> skip = g -> switch (g) {
                case "eye_l" -> bl;
                case "eye_r" -> br;
                case "ooze_l" -> !bl;
                case "ooze_r" -> !br;
                default -> false;
            };
            DreamingMesh.Adjust adj = tongue(mesh, anim, a, anim == BlubberingToad.GLOOMY_SLAP ? SWEEP_REACH : e.reach());
            mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay, a, t, skip, adj);
            if (glow != null) glow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), LightTexture.FULL_BRIGHT, overlay, a, t, skip, adj);
            Matrix4f body = mesh.bone(a, t, "body");
            for (int side = 0; side < 2; side++) {
                if (side == 0 ? bl : br) continue;
                cords(pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), body, mesh.bone(a, t, side == 0 ? "eye_l" : "eye_r"), side, light, overlay);
            }
            pose.popPose();
        }
        super.render(e, yaw, partialTick, pose, buffers, light);
    }

    /** Its egg (model px, base at 0): the rock lit as anything is, the warts, the weeping eye and the puddle glowing. */
    public static void drawEgg(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        DreamingMesh egg = DreamingMesh.named("blubbering_toad_egg", "none"), eggGlow = DreamingMesh.named("blubbering_toad_egg_glow", "none");
        if (egg != null) egg.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(EGG_TEXTURE)), light, overlay, null, 0);
        if (eggGlow != null) eggGlow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(EGG_TEXTURE)), LightTexture.FULL_BRIGHT, overlay, null, 0);
    }

    /**
     * Its tongue stretched to reach {@code reach} blocks from its middle as it lashes out: the whole chain, curled as its animation
     * curls it, is drawn out along the jaw from the mouth (so it curls down onto the floor as it would, just further off), more the
     * further it has slid out (gen_toad_model: the tongue runs from z -3 to -17; the animations slide it out up to 11 px).
     */
    private static DreamingMesh.Adjust tongue(DreamingMesh mesh, int anim, String a, float reach) {
        if (reach <= 0 || anim != BlubberingToad.CRYING_SLAP && anim != BlubberingToad.TONGUE_GRAB && anim != BlubberingToad.GLOOMY_SLAP) return null;
        float full = Math.max(1f, (reach * 16f / SCALE - 14f) / 14f);
        return (g, m, tt) -> {
            if (!g.equals("tongue_1")) return;
            float[] p = mesh.pos(a, tt, "tongue_1");
            float f = p == null ? 0 : Mth.clamp(-p[2] / 11f, 0, 1);
            float s = 1 + (full - 1) * f * f;
            m.translate(0, 10.1f, -14f).scale(1, 1, s).translate(0, -10.1f, 14f);
        };
    }

    /**
     * One eye's cords: seven thin square tubes from deep in the socket (moving with the body) to the back of the eye (wherever it
     * is), pinched together in the middle, twisted round each other the more the longer they are, sagging under their weight.
     */
    private static void cords(PoseStack.Pose pose, VertexConsumer vc, Matrix4f body, Matrix4f eye, int side, int light, int overlay) {
        float[] c = EYE_C[side], ax = AXIS[side];
        Vector3f a = body.transformPosition(c[0] - ax[0] * (EYE_R + 2f), c[1] - ax[1] * (EYE_R + 2f), c[2] - ax[2] * (EYE_R + 2f), new Vector3f());
        Vector3f mouth = body.transformPosition(c[0], c[1], c[2], new Vector3f());     // the socket's opening: the cords leave it straight out
        Vector3f e = eye.transformPosition(c[0], c[1], c[2], new Vector3f());
        Vector3f back = new Vector3f(a).sub(e);
        if (back.lengthSquared() < 1e-4f) return;
        e.add(back.normalize().mul(EYE_R * 0.55f));
        Vector3f span = new Vector3f(e).sub(a);
        float len = span.length();
        if (len < 0.5f) return;
        Vector3f u = new Vector3f(span).div(len);
        Vector3f p = new Vector3f(u).cross(Math.abs(u.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)).normalize();
        Vector3f q = new Vector3f(u).cross(p);
        Vector3f sag = new Vector3f(0, -1, 0).sub(new Vector3f(u).mul(-u.y));
        float sagAmt = Math.min(len * 0.10f, 5f), pinch = 1.1f * Math.min(1f, len / 12f), twist = Math.min(len / 14f, 2.2f) * (float) Math.PI;
        // a quadratic curve: out of the socket along its axis first, then bending round to the eye
        Vector3f out = new Vector3f(mouth).sub(a).normalize();
        Vector3f ctl = new Vector3f(mouth).add(out.mul(Math.min(len * 0.3f, 9f)));
        float wob = 0.35f * Math.min(1f, len / 10f);
        Vector3f[] ring = new Vector3f[SEGS + 1];
        for (int i = 0; i < STRAND_COLOUR.length; i++) {
            float phase = (float) (i * 2 * Math.PI / STRAND_COLOUR.length) + side * 0.7f;
            float w = 0.75f + 0.6f * ((i * 37) % 7) / 6f;
            for (int k = 0; k <= SEGS; k++) {
                float s = k / (float) SEGS, sn = Mth.sin((float) Math.PI * s);
                float r = Mth.lerp(s, 2.7f, 2.3f) - pinch * sn + wob * Mth.sin(s * (float) Math.PI * 3 + i * 1.7f);
                float ang = phase + twist * s;
                float b0 = (1 - s) * (1 - s), b1 = 2 * s * (1 - s), b2 = s * s;
                ring[k] = new Vector3f(a).mul(b0).add(new Vector3f(ctl).mul(b1)).add(new Vector3f(e).mul(b2)).add(new Vector3f(sag).mul(sagAmt * sn))
                        .add(new Vector3f(p).mul(Mth.cos(ang) * r)).add(new Vector3f(q).mul(Mth.sin(ang) * r));
            }
            int slot = STRAND_COLOUR[i];
            tube(pose, vc, ring, w, (slot + 0.5f) / 64f, 0.5f / 64f, slot == 3 ? LightTexture.FULL_BRIGHT : light, overlay);
        }
    }

    /** A square tube of width {@code w} along the points, one flat colour (a palette texel). */
    private static void tube(PoseStack.Pose pose, VertexConsumer vc, Vector3f[] pts, float w, float tu, float tv, int light, int overlay) {
        int n = pts.length;
        Vector3f[][] corners = new Vector3f[n][4];
        Vector3f ref = new Vector3f(0, 1, 0);
        for (int k = 0; k < n; k++) {
            Vector3f t = new Vector3f(pts[Math.min(n - 1, k + 1)]).sub(pts[Math.max(0, k - 1)]);
            if (t.lengthSquared() < 1e-8f) t.set(0, 0, 1);
            t.normalize();
            Vector3f sa = new Vector3f(t).cross(Math.abs(t.dot(ref)) > 0.95f ? new Vector3f(1, 0, 0) : ref).normalize().mul(w / 2);
            Vector3f sb = new Vector3f(t).cross(sa).normalize().mul(w / 2);
            corners[k][0] = new Vector3f(pts[k]).add(sa).add(sb);
            corners[k][1] = new Vector3f(pts[k]).sub(sa).add(sb);
            corners[k][2] = new Vector3f(pts[k]).sub(sa).sub(sb);
            corners[k][3] = new Vector3f(pts[k]).add(sa).sub(sb);
        }
        for (int k = 0; k < n - 1; k++) {
            for (int f = 0; f < 4; f++) {
                Vector3f v0 = corners[k][f], v1 = corners[k][(f + 1) % 4], v2 = corners[k + 1][(f + 1) % 4], v3 = corners[k + 1][f];
                Vector3f nrm = new Vector3f(v1).add(v0).mul(0.5f).sub(pts[k]).normalize();
                for (Vector3f v : new Vector3f[]{v0, v1, v2, v3})
                    vc.addVertex(pose, v.x, v.y, v.z).setColor(-1).setUv(tu, tv).setOverlay(overlay).setLight(light).setNormal(pose, nrm.x, nrm.y, nrm.z);
            }
        }
    }
}
