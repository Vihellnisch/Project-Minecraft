package com.slop.projectminecraft.client.index;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.pinky.AdeptAnim;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.index.IndexMob;
import com.slop.projectminecraft.index.Proxy;
import com.slop.projectminecraft.index.YanDistorted;
import com.slop.projectminecraft.index.YanHand;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Everyone of the Index (tools/gen_index_models.py for the looks, tools/gen_index_anim.py for the clips). Those with a face are a
 * player's head and body with their clothes on it; Gloria, distorted Yan and his claws are all their own parts.
 */
public class FigureRenderer extends MobRenderer<IndexMob, PlayerModel<IndexMob>> {
    static final String[] NAMES = {"yan", "yan_battle", "yan_distorted", "yan_hand_r", "yan_hand_l", "proselyte_a", "proselyte_b", "proselyte_c", "esther", "hubert", "gloria", "moirai", "index_id", "index_id_distorted"};
    static final Set<String> SKINLESS = Set.of("gloria", "yan_distorted", "yan_hand_r", "yan_hand_l"), GLOWS = Set.of("yan_battle", "yan_distorted", "gloria");
    /** Clips that go round and round till the next. */
    static final Set<String> LOOPS = Set.of("shield", "limp", "bent");
    /** Steps per block walked, against the game's own legs: these strides are shorter. */
    static final float PACE = 1.5f;

    public static ModelLayerLocation layer(String n) {
        return new ModelLayerLocation(ProjectMinecraft.id(n), "parts");
    }

    public static ResourceLocation tex(String n) {
        return ProjectMinecraft.id("textures/entity/index/" + n + ".png");
    }

    /** One figure's model, clips and textures. */
    static final class Figure {
        final PartsModel parts;
        final AdeptAnim anim;
        final ResourceLocation skin, sheet, glow, lit;
        /** The top of each cloak panel. */
        final List<ModelPart> train = new ArrayList<>();
        @Nullable final ModelPart neck;

        Figure(EntityRendererProvider.Context ctx, String n) {
            parts = new PartsModel(n, ctx.bakeLayer(layer(n)));
            anim = new AdeptAnim(n);
            skin = tex(n);
            sheet = tex(n + "_parts");
            glow = GLOWS.contains(n) ? tex(n + "_glow") : null;
            lit = n.equals("esther") || n.equals("hubert") ? tex(n + "_lit") : null;
            parts.all().forEach((k, m) -> {
                if (k.startsWith("cape_") && k.endsWith("_1")) train.add(m);
            });
            neck = parts.has("skull") ? parts.part("skull") : parts.has("neck") ? parts.part("neck") : null;
        }
    }

    /** What a figure was last drawn as, and what it's blending from. */
    static final class Track {
        int move = -1;
        @Nullable AdeptAnim.Pose shown, from;
    }

    static class Model extends PlayerModel<IndexMob> {
        final EntityRendererProvider.Context ctx;
        final Map<String, Figure> figures = new HashMap<>();
        Figure fig;
        AdeptAnim.Pose now = new AdeptAnim.Pose();

        Model(EntityRendererProvider.Context ctx) {
            super(ctx.bakeLayer(ModelLayers.PLAYER), false);
            this.ctx = ctx;
        }

        Figure figure(String n) {
            return figures.computeIfAbsent(n, k -> new Figure(ctx, k));
        }

        void limb(ModelPart m, String n) {
            m.resetPose();
            Quaternionf q = now.rot.get(n);
            if (q != null) AdeptAnim.turn(m, q);
            Vector3f at = now.at.get(n);
            if (at != null) m.setPos(at.x, at.y, at.z);
        }

        @Override
        public void setupAnim(IndexMob a, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            limb(head, "head");
            limb(body, "body");
            limb(rightArm, "right_arm");
            limb(leftArm, "left_arm");
            limb(rightLeg, "right_leg");
            limb(leftLeg, "left_leg");
            boolean still = a.clip(a.state()) == null;
            float go = Math.min(1, limbAmount * 1.6f), b = Mth.sin(age * 0.08f) * 0.025f;
            fig.anim.apply(now, fig.parts.all(), age, still ? go * 1.6f : 2f);
            if (unlocked(a)) fig.parts.all().forEach((n, m) -> {
                if (n.startsWith("sword_chain") || n.startsWith("sc_chain")) m.visible = false;      // (off with the lock)
            });
            trail(fig.train, go * (a.figure().equals("gloria") ? 0.04f : 0.16f + 0.03f * Mth.sin(age * 0.35f)));      // (Gloria is hollow)
            if (still) {
                // breathing, and an eye on whoever it is
                float yaw = Mth.clamp(headYaw, -45, 45) * Mth.DEG_TO_RAD, pitch = Mth.clamp(headPitch, -25, 25) * Mth.DEG_TO_RAD;
                head.yRot += yaw;
                head.xRot += pitch + b * 0.6f;
                if (a.figure().startsWith("yan") && go < 0.1f) b *= 0.25f;       // (the blade's point is on the ground)
                rightArm.xRot += b;
                leftArm.xRot -= b;
                if (fig.neck != null) {
                    fig.neck.yRot += yaw * 0.7f;
                    fig.neck.xRot += pitch * 0.7f;
                }
            }
            hat.copyFrom(head);
            jacket.copyFrom(body);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            leftPants.copyFrom(leftLeg);
        }
    }

    /** A cloak carried back by {@code by} (radians) as one sheet: every panel the same way, less toward its open front. */
    public static void trail(Iterable<ModelPart> panels, float by) {
        if (by < 0.002f) return;
        for (ModelPart m : panels) {
            float w = Mth.clamp((m.z + 4) / 5, 0, 1);
            AdeptAnim.turn(m, new Quaternionf().rotationX(by * w).mul(new Quaternionf().rotationZYX(m.zRot, m.yRot, m.xRot)));
        }
    }

    /** How much bigger than their model they stand. */
    static float size(IndexMob a) {
        return switch (a.figure()) {
            case "gloria" -> Proxy.GLORIA_SIZE;
            case "hubert" -> Proxy.HUBERT_SIZE;
            case "esther" -> Proxy.ESTHER_SIZE;
            case "yan_hand_r", "yan_hand_l" -> YanHand.SIZE;
            default -> 1;
        };
    }

    static boolean unlocked(IndexMob a) {
        return a instanceof Proxy p && p.unlocked();
    }

    final ModelPart link, hook;
    public static final ResourceLocation LINK = tex("yan_link_parts"), HOOK = tex("gloria_hook_parts"), HOOK_LIT = tex("gloria_hook_lit");

    public FigureRenderer(EntityRendererProvider.Context ctx, float shadow) {
        super(ctx, new Model(ctx), shadow);
        link = new PartsModel("yan_link", ctx.bakeLayer(layer("yan_link"))).part("link");
        hook = new PartsModel("gloria_hook", ctx.bakeLayer(layer("gloria_hook"))).part("hook");
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, IndexMob a, float limb, float limbAmount, float partial, float age,
                               float headYaw, float headPitch) {
                if (a.isInvisible()) return;
                Figure f = ((Model) getParentModel()).fig;
                f.parts.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(f.sheet)), light, LivingEntityRenderer.getOverlayCoords(a, 0), -1);
                if (f.lit != null && unlocked(a)) f.parts.render(getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(f.lit)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
                if (f.glow != null) f.parts.render(getParentModel(), pose, buffers.getBuffer(RenderType.eyes(f.glow)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
            }
        });
    }

    /** {@code a}'s pose now, taking over from whatever they were last doing. */
    static AdeptAnim.Pose pose(AdeptAnim an, IndexMob a, float partial) {
        Track tr = a.anim instanceof Track had ? had : new Track();
        a.anim = tr;
        float age = a.tickCount + partial, since = Math.max(0, age - a.stateAt);
        if (tr.move != a.move()) {
            tr.from = tr.move == -1 ? null : tr.shown;
            tr.move = a.move();
        }
        String clip = a.clip(a.state());
        AdeptAnim.Pose p;
        if (clip == null) {
            float len = an.length("idle"), sp = a.walkAnimation.speed(partial), ph = a.walkAnimation.position(partial) * 0.6662f / Mth.TWO_PI * PACE;
            p = an.at("idle", len > 0 ? (age + a.getId() * 13) % len : 0);
            float go = Mth.clamp(sp * 3, 0, 1), run = Mth.clamp((sp - 0.45f) / 0.4f, 0, 1);
            ph -= Mth.floor(ph);
            if (go > 0.02f) p = AdeptAnim.mix(p, run <= 0 ? an.at("walk", ph) : AdeptAnim.mix(an.at("walk", ph), an.at("run", ph), run, false), go, false);
        } else {
            float len = an.length(clip);
            p = an.at(clip, len > 0 && LOOPS.contains(clip) ? since % len : since);
        }
        if (tr.from != null) {
            if (since < AdeptAnim.BLEND) p = AdeptAnim.mix(tr.from, p, Mth.clamp((since + 0.5f) / AdeptAnim.BLEND, 0, 1), true);
            else tr.from = null;
        }
        tr.shown = p;
        return p;
    }

    /** The whole figure's turn and place (about the hips, in the model's own space: LivingEntityRenderer moves up into it after this). */
    @Override
    protected void scale(IndexMob a, PoseStack pose, float partial) {
        Model m = (Model) model;
        m.fig = m.figure(a.figure());
        m.now = pose(m.fig.anim, a, partial);
        super.scale(a, pose, partial);
        pose.scale(size(a), size(a), size(a));                                               // (about the feet)
        pose.translate(0, -1.501f, 0);
        pose.translate(m.now.pos.x / 16, (m.now.pos.y + 12) / 16, m.now.pos.z / 16);
        pose.mulPose(m.now.root);
        pose.translate(0, -12 / 16f, 0);
        pose.translate(0, 1.501f, 0);
    }

    // ------------------------------------------------------------------ the chains

    /** A point of the model (its own units, y down from 24 at the feet) in the world, about the feet. */
    public static Vec3 out(float x, float y, float z, AdeptAnim.Pose p, float yaw) {
        Vector3f v = p.root.transform(new Vector3f(x, y - 12, z)).add(p.pos.x, p.pos.y + 12, p.pos.z);
        return new Vec3(-v.x / 16, (24 - v.y) / 16, v.z / 16).yRot((180 - yaw) * Mth.DEG_TO_RAD);
    }

    @Override
    public void render(IndexMob a, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        // (their own eyes inside one of the hands: there'd be nothing else to see)
        boolean inside = a instanceof YanHand && a.level() != null && net.minecraft.client.Minecraft.getInstance().options.getCameraType().isFirstPerson()
                && a.getBoundingBox().inflate(0.5).contains(entityRenderDispatcher.camera.getPosition());
        if (!inside) super.render(a, yaw, partial, pose, buffers, light);
        if (a.figure().equals("gloria") && !a.isInvisible()) {
            pose.pushPose();
            pose.scale(size(a), size(a), size(a));
            chains(a, partial, pose, buffers, light);
            pose.popPose();
            return;
        }
        if (!(a instanceof YanHand h) || a.isInvisible() || !(h.owner() instanceof LivingEntity y)) return;
        Model m = (Model) model;
        int sx = h.left() ? 1 : -1;
        AdeptAnim.Pose his = y instanceof YanDistorted ? pose(m.figure("yan_distorted").anim, (IndexMob) y, partial) : new AdeptAnim.Pose();
        Vec3 from = y.getPosition(partial).subtract(a.getPosition(partial)).add(out(sx * 8.8f, -13f, 0.6f, his, Mth.rotLerp(partial, y.yBodyRotO, y.yBodyRot)));
        Vec3 to = out(0, 12, 12, m.now, Mth.rotLerp(partial, a.yBodyRotO, a.yBodyRot)).scale(size(a));
        double far = from.distanceTo(to), sag = Mth.clamp((7 - far) * 0.22, 0.12, 1.2);
        int n = Mth.clamp((int) Math.ceil((far + sag * 0.8) / 0.25), 2, 160);
        var vc = buffers.getBuffer(RenderType.entityCutoutNoCull(LINK));
        Vec3 last = from;
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            Vec3 next = from.lerp(to, t).subtract(0, sag * 4 * t * (1 - t), 0);
            lay(link, last, next, i % 2 * 90, 1.5f, pose, vc, light);
            last = next;
        }
    }

    /** {@code part}, its length down y, from one point to the next, turned about itself. */
    static void lay(ModelPart part, Vec3 last, Vec3 next, float about, PoseStack pose, VertexConsumer vc, int light) {
        lay(part, last, next, about, 1, pose, vc, light);
    }

    public static void lay(ModelPart part, Vec3 last, Vec3 next, float about, float size, PoseStack pose, VertexConsumer vc, int light) {
        Vector3f d = next.subtract(last).toVector3f();
        if (d.lengthSquared() < 1e-8f) return;
        pose.pushPose();
        pose.translate((last.x + next.x) / 2, (last.y + next.y) / 2, (last.z + next.z) / 2);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), d.normalize()));
        pose.mulPose(Axis.YP.rotationDegrees(about));
        pose.scale(size, size, size);
        part.render(pose, vc, light, OverlayTexture.NO_OVERLAY, -1);
        pose.popPose();
    }

    /** Gloria's: from each hand they're out of, by way of the bend, to the hook (tools/index_moves.py says where). */
    private void chains(IndexMob a, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        AdeptAnim.Pose p = ((Model) model).now;
        float turn = Mth.rotLerp(partial, a.yBodyRotO, a.yBodyRot);
        for (int j = 0; j < 6; j++) {
            String n = (j < 3 ? "r" : "l") + j % 3;
            Vector3f c = p.move.get("chain_" + n), b = p.move.get("bend_" + n);
            Quaternionf u = p.rot.get("arm_" + n), v = p.rot.get("arm_" + n + "_b"), h = p.rot.get("arm_" + n + "_h");
            if (c == null || u == null || v == null || h == null || c.length() < 3) continue;
            Quaternionf q = new Quaternionf(u);
            Vector3f at = new Vector3f(j < 3 ? -2.6f : 2.6f, new float[]{0.5f, 6, 11.5f}[j % 3], -5.4f).add(q.transform(new Vector3f(0, 5.2f, 0)));
            at.add(q.mul(v).transform(new Vector3f(0, 8, 0)));
            at.add(q.mul(h).transform(new Vector3f(0, 1.5f, 0)));
            Vector3f m = b == null ? new Vector3f(c).mul(0.5f) : b;
            int k = Mth.clamp((int) Math.ceil((m.length() + new Vector3f(c).sub(m).length() + c.length()) / 2 / 2.75f), 2, 120);
            Vec3 last = out(at.x, at.y, at.z, p, turn), before = last;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(LINK));
            for (int i = 1; i <= k; i++) {
                float t = i / (float) k, w = 2 * t * (1 - t);
                Vec3 next = out(at.x + w * m.x + t * t * c.x, at.y + w * m.y + t * t * c.y, at.z + w * m.z + t * t * c.z, p, turn);
                lay(link, last, next, i % 2 * 90, pose, vc, light);
                before = last;
                last = next;
            }
            Vec3 on = last.add(last.subtract(before).normalize().scale(0.05));
            lay(hook, last, on, j * 60, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HOOK)), light);
            if (unlocked(a)) lay(hook, last, on, j * 60, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HOOK_LIT)), LightTexture.FULL_BRIGHT);
        }
    }

    @Nullable
    @Override
    protected RenderType getRenderType(IndexMob a, boolean visible, boolean translucent, boolean glowing) {
        return SKINLESS.contains(a.figure()) ? null : super.getRenderType(a, visible, translucent, glowing);
    }

    @Override
    public ResourceLocation getTextureLocation(IndexMob a) {
        return tex(a.figure());
    }
}
