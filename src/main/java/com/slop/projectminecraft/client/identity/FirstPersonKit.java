package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.abno.DreamingMesh;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.WildHuntKit;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Wild Hunt kit in first person: the greatsword in view swings for Beheading and the saddle's dash, bashes, sweeps and
 * points for Memorial Procession, slashes, rises and comes down for Requiem (the item's hand transform); and Requiem's coffin
 * out in the world with its chain from your hand, which your own body (not drawn in first person) would otherwise carry.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class FirstPersonKit {
    private FirstPersonKit() {}

    static float ease(float k) {
        k = Mth.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }

    // keyframes: {time 0..1, x, y, z (blocks), yaw, roll, pitch (degrees)}, eased between, over where vanilla holds it
    static final float[][] REST = {{0, 0, 0, 0, 0, 0, 0}, {1, 0, 0, 0, 0, 0, 0}};
    /**
     * Beheading: one big horizontal swing from right to left. Drawn back out to the right with the blade laid flat, then
     * swept hard across the middle of the view and out past the left edge, held a moment, and back.
     */
    static final float[][] SLASH = {{0, 0, 0, 0, 0, 0, 0}, {0.18f, 0.26f, 0.50f, 0.05f, -25, -90, 0}, {0.34f, 0.10f, 0.52f, -0.28f, 55, -90, -4},
            {0.48f, -0.16f, 0.50f, -0.34f, 125, -90, -4}, {0.6f, -0.40f, 0.44f, -0.16f, 195, -88, 0}, {0.7f, -0.42f, 0.42f, -0.14f, 200, -88, 0},
            {1, 0, 0, 0, 360, 0, 0}};
    /** The return stroke: from the left back across to the right. */
    static final float[][] BACKHAND = {{0, 0, 0, 0, 0, 0, 0}, {0.22f, -0.55f, 0.12f, -0.10f, -112, 32, -10}, {0.45f, 0.28f, -0.16f, -0.22f, 44, -38, -22},
            {0.6f, 0.32f, -0.20f, -0.22f, 48, -40, -22}, {1, 0, 0, 0, 0, 0, 0}};
    /** The saddle's dash: low and wide, the blade held out as the horse runs. */
    static final float[][] DASH = {{0, 0, 0, 0, 0, 0, 0}, {0.18f, 0.30f, -0.10f, 0.10f, 50, -20, 10}, {0.5f, -0.85f, -0.30f, -0.35f, -135, 15, -5},
            {0.7f, -0.90f, -0.32f, -0.35f, -140, 15, -5}, {1, 0, 0, 0, 0, 0, 0}};
    /** Pointed out after Dullahan's ghost: drawn back a little, then thrust ahead and held. */
    static final float[][] THRUST = {{0, 0, 0, 0, 0, 0, 0}, {0.25f, 0.06f, 0.02f, 0.20f, 0, 0, 12}, {0.45f, -0.20f, 0.06f, -0.48f, 0, 0, -62},
            {0.85f, -0.20f, 0.06f, -0.48f, 0, 0, -62}, {1, 0, 0, 0, 0, 0, 0}};
    /** Low behind the coffin as it bashes forward. */
    static final float[][] BASH = {{0, 0, 0, 0, 0, 0, 0}, {0.4f, 0.10f, -0.26f, 0.18f, 18, -12, 18}, {0.6f, 0.10f, -0.26f, 0.12f, 18, -12, 18}, {1, 0, 0, 0, 0, 0, 0}};
    /** Raised high, tip back over the head. */
    static final float[] RAISED = {-0.25f, 0.52f, 0.16f, 0, 16, -82};
    /** Brought down as hard as can be. */
    static final float[] SMASHED = {-0.22f, -0.32f, -0.38f, 0, 0, 62};

    static void keys(PoseStack pose, float k, float[][] K) {
        k = Mth.clamp(k, 0, 1);
        for (int i = 0; i < K.length - 1; i++)
            if (k <= K[i + 1][0] || i == K.length - 2) {
                float e = ease((k - K[i][0]) / Math.max(1e-4f, K[i + 1][0] - K[i][0]));
                float[] v = new float[6];
                for (int j = 0; j < 6; j++) v[j] = Mth.lerp(e, K[i][1 + j], K[i + 1][1 + j]);
                apply(pose, v);
                return;
            }
    }

    static void apply(PoseStack pose, float[] v) {
        pose.translate(v[0], v[1], v[2]);
        pose.mulPose(Axis.YP.rotationDegrees(v[3]));
        pose.mulPose(Axis.ZP.rotationDegrees(v[4]));
        pose.mulPose(Axis.XP.rotationDegrees(v[5]));
    }

    static void between(PoseStack pose, float[] a, float[] b, float k) {
        float e = ease(k);
        float[] v = new float[6];
        for (int j = 0; j < 6; j++) v[j] = Mth.lerp(e, a[j], b[j]);
        apply(pose, v);
    }

    static final float[] ZERO = {0, 0, 0, 0, 0, 0};
    static long shookAt = -1;

    /** The greatsword's first-person transform while a move runs (true: it replaced vanilla's). */
    public static boolean hand(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
        if (arm != HumanoidArm.RIGHT) return false;
        float[] st = KitClient.skill(player, partial);
        int sk = (int) st[0];
        float t = st[1];
        if (sk == 0) return false;
        KitClient.Kit kit = KitClient.of(player);
        boolean big = kit != null && kit.big;
        pose.translate(0.56f, -0.52f, -0.72f);    // where vanilla holds it, without the equip bob
        switch (sk) {
            case WildHuntKit.S_BEHEAD -> keys(pose, t / WildHuntKit.SLASH, SLASH);
            case WildHuntKit.S_DASH -> keys(pose, t / WildHuntKit.DASH, DASH);
            case WildHuntKit.S_PROCESSION -> {
                if (t < 10) keys(pose, t / 10f, BASH);
                else if (t < 21) keys(pose, (t - 10) / 11f, SLASH);
                else if (t < 32) keys(pose, (t - 21) / 11f, BACKHAND);
                else keys(pose, (t - 32) / 14f, THRUST);
            }
            case WildHuntKit.S_REQUIEM, WildHuntKit.S_LAMENT -> {
                if (!big) {
                    int R = WildHuntKit.R_HELD, S = WildHuntKit.R_SMASH, F = WildHuntKit.R_FREE;
                    if (t < WildHuntKit.R_THROW + 2) keys(pose, t / (WildHuntKit.R_THROW + 2f), BASH);
                    else if (t >= 16 && t < 24) keys(pose, (t - 16) / 8f, SLASH);
                    else if (t >= 24 && t < 31) keys(pose, (t - 24) / 7f, BACKHAND);
                    else if (t >= R && t < S - 2) between(pose, ZERO, RAISED, (t - R) / (S - 2f - R));
                    else if (t >= S - 2 && t < S) between(pose, RAISED, SMASHED, (t - (S - 2)) / 2f);
                    else if (t >= S && t < F) apply(pose, SMASHED);
                    else if (t >= F && t < F + 6) between(pose, SMASHED, ZERO, (t - F) / 6f);
                    if (t >= S && shake(player, S)) com.slop.projectminecraft.client.CameraShake.add(0.8f);
                } else {
                    int B = WildHuntKit.B_RAISED, L = WildHuntKit.B_SLAM;
                    if (t < WildHuntKit.B_SMACK + 4) keys(pose, t / (WildHuntKit.B_SMACK + 4f), SLASH);
                    else if (t >= B - 8 && t < L - 1) between(pose, ZERO, RAISED, (t - (B - 8)) / (L - 1f - (B - 8)));
                    else if (t >= L - 1 && t < L + 1) between(pose, RAISED, SMASHED, (t - (L - 1)) / 2f);
                    else if (t >= L + 1 && t < 54) apply(pose, SMASHED);
                    else if (t >= 54 && t < 60) between(pose, SMASHED, ZERO, (t - 54) / 6f);
                    if (t >= L && shake(player, L)) com.slop.projectminecraft.client.CameraShake.add(1.0f);
                }
            }
            default -> {}
        }
        return true;
    }

    /** Once per smash (the frame it first passes). */
    static boolean shake(LocalPlayer p, int at) {
        KitClient.Kit kit = KitClient.of(p);
        if (kit == null) return false;
        long key = kit.start * 1000 + at;
        if (shookAt == key) return false;
        shookAt = key;
        return true;
    }

    // ------------------------------------------------------------------ Requiem's coffin, seen from your own eyes

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || !mc.options.getCameraType().isFirstPerson() || IdentityClient.shown(p) != Identity.WILD_HUNT) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float[] st = KitClient.skill(p, partial);
        int sk = (int) st[0];
        float t = st[1];
        if (sk != WildHuntKit.S_REQUIEM && sk != WildHuntKit.S_LAMENT && sk != WildHuntKit.S_PROCESSION) return;
        KitClient.Kit kit = KitClient.of(p);
        if (kit == null) return;
        Vec3 at = p.getPosition(partial), hand = at.add(0, 1.2, 0), target = kit.at;
        Vec3 w;
        float tumble = 0;
        boolean bent = false;
        if (sk == WildHuntKit.S_PROCESSION) {
            // swung round from the back and bashed forward before you, then away again
            if (t >= 10) return;
            float k = t < 5 ? ease(t / 5f) : 1 - ease((t - 5) / 5f);
            Vec3 f = Vec3.directionFromRotation(0, p.getYRot()), left = new Vec3(f.z, 0, -f.x);
            w = at.add(left.scale(0.9 * (1 - k))).add(f.scale(Mth.lerp(k, -0.4, 1.5 + (t > 4 && t < 7 ? 0.4 : 0))));
        } else if (!kit.big) {
            if (t < WildHuntKit.R_THROW || t >= WildHuntKit.R_FREE) return;
            Vec3 front = WildHuntKit.front(p);
            w = WildHuntKit.coffinAt((int) t, hand, target, front).lerp(WildHuntKit.coffinAt((int) t + 1, hand, target, front), t - (int) t);
            if (t < WildHuntKit.R_CATCH) tumble = (t - WildHuntKit.R_THROW) * 0.7f;
            bent = t >= WildHuntKit.R_SMASH;
        } else if (t >= 2 && t < WildHuntKit.B_SMACK) {
            double u = ease((t - 2) / (WildHuntKit.B_SMACK - 2f));
            w = hand.lerp(target.add(0, 0.3, 0), u * 0.85).add(0, Math.sin(u * Math.PI) * 1.4, 0);
            tumble = t * 0.5f;
        } else if (t >= WildHuntKit.B_SMACK && t < WildHuntKit.B_BACK) {
            double u = ease((t - WildHuntKit.B_SMACK) / (float) (WildHuntKit.B_BACK - WildHuntKit.B_SMACK));
            w = target.add(0, 0.3, 0).lerp(hand, 0.15 + 0.85 * u);
        } else if (t >= WildHuntKit.B_RAISED && t < 58) {
            Vec3 over = at.add(0, 3.0, 0).add(Vec3.directionFromRotation(0, p.getYRot()).scale(0.6));
            w = over.lerp(target, ease((t - WildHuntKit.B_RAISED) / (float) (WildHuntKit.B_SLAM - WildHuntKit.B_RAISED)));
        } else return;
        Vec3 away = w.subtract(at).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4) away = Vec3.directionFromRotation(0, p.getYRot());
        away = away.normalize();
        Quaternionf turn = new Quaternionf().rotationTo(0, 0, -1, (float) away.x, 0, (float) away.z).rotateX(tumble);
        Camera cam = event.getCamera();
        Vec3 c = cam.getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(IdentityGearLayer.MESH_TEX));
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(w.add(0, 1, 0)));
        pose.pushPose();
        pose.translate(w.x - c.x, w.y - c.y, w.z - c.z);
        pose.mulPose(turn);
        pose.scale(IdentityGearLayer.COFFIN / 16f, IdentityGearLayer.COFFIN / 16f, IdentityGearLayer.COFFIN / 16f);
        if (bent && DreamingMesh.named("wh_coffin_bent", "none") != null) DreamingMesh.named("wh_coffin_bent", "none").render(pose, vc, light, OverlayTexture.NO_OVERLAY, null, 0);
        else for (String n : new String[]{"wh_coffin", "wh_coffin_l", "wh_coffin_r"}) {
            DreamingMesh m = DreamingMesh.named(n, "none");
            if (m != null) m.render(pose, vc, light, OverlayTexture.NO_OVERLAY, null, 0);
        }
        pose.popPose();
        // the chain, from just below and left of your eyes (your hand) to its head
        Vec3 eye = p.getEyePosition(partial), look = p.getViewVector(partial), left = new Vec3(look.z, 0, -look.x).normalize();
        Vec3 from = eye.add(look.scale(0.5)).add(left.scale(0.32)).add(0, -0.35, 0);
        Vector3f top = new Quaternionf(turn).transform(new Vector3f(0, 30 * IdentityGearLayer.COFFIN / 16f, 0)).add((float) w.x, (float) w.y, (float) w.z);
        pose.pushPose();
        pose.translate(-c.x, -c.y, -c.z);
        IdentityGearLayer.chain(pose, vc, light, new Vector3f((float) from.x, (float) from.y, (float) from.z), top);
        pose.popPose();
        buffers.endBatch(RenderType.entityCutoutNoCull(IdentityGearLayer.MESH_TEX));
    }
}
