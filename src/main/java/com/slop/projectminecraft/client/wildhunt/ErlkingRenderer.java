package com.slop.projectminecraft.client.wildhunt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.abno.DreamingMesh;
import com.slop.projectminecraft.client.juice.ImpactFrame;
import com.slop.projectminecraft.wildhunt.Dullahan;
import com.slop.projectminecraft.wildhunt.ErlkingHeathcliff;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Erlking Heathcliff (tools/gen_heathcliff.py "erlking", gen_wildhunt_gear.py): the Wild Hunt's look without the eyepatch, a
 * chain across his chest, the thorn greatsword in blood red, and his own coffin (a chained six-sided casket with a glowing
 * slit). Arms with elbows; poses keyed per move (ErlkingHeathcliff.P_*); the coffin keyed too: on his back, up as a shield,
 * pulled round on its chain, up as a shield, swung wide on its chain, slammed down. The whole body leans, kneels and flips
 * (setupRotations); the sword can be left standing in the ground or dropped. Impact frames on the big moves. Mounted, he
 * rides Dullahan's back as it moves.
 */
public class ErlkingRenderer extends HumanoidMobRenderer<ErlkingHeathcliff, PlayerModel<ErlkingHeathcliff>> {
    static final ResourceLocation SKIN = ProjectMinecraft.id("textures/entity/heathcliff/erlking.png"),
            PARTS = ProjectMinecraft.id("textures/entity/heathcliff/erlking_parts.png"),
            GEAR = ProjectMinecraft.id("textures/entity/wildhunt_gear.png");
    public static final ModelLayerLocation PARTS_LAYER = new ModelLayerLocation(ProjectMinecraft.id("erlking_heathcliff"), "parts");
    static final float SWORD = 1.05f;
    /** This frame's entity-space matrices (feet at the origin, y up), for drawing the coffin where it lies in the world. */
    static final Matrix4f ENTITY = new Matrix4f();
    static final org.joml.Matrix3f ENTITY_N = new org.joml.Matrix3f();
    static final Vector3f ENTITY_AT = new Vector3f();
    /** The last action tick each one was drawn at, for firing impact frames once as they pass. */
    static final Map<Integer, int[]> SEEN = new HashMap<>();

    public ErlkingRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        addLayer(new Extras(this, new PartsModel("erlking", ctx.bakeLayer(PARTS_LAYER))));
    }

    @Override
    public ResourceLocation getTextureLocation(ErlkingHeathcliff h) {
        return SKIN;
    }

    @Override
    public void render(ErlkingHeathcliff h, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        impactFrames(h);
        // entity space (before the mount's bob), for the coffin out in the world
        ENTITY.set(pose.last().pose());
        ENTITY_N.set(pose.last().normal());
        ENTITY_AT.set((float) Mth.lerp(partial, h.xo, h.getX()), (float) Mth.lerp(partial, h.yo, h.getY()), (float) Mth.lerp(partial, h.zo, h.getZ()));
        pose.pushPose();
        if (h.getVehicle() instanceof Dullahan d) {
            Vector3f off = DullahanRenderer.seatOffset(d, partial);
            float dy = Mth.rotLerp(partial, d.yBodyRotO, d.yBodyRot);
            Vector3f o = new Vector3f(off).rotateY((float) Math.toRadians(180 - dy));
            pose.translate(o.x / 16f * DullahanRenderer.SCALE, o.y / 16f * DullahanRenderer.SCALE, o.z / 16f * DullahanRenderer.SCALE);
        }
        super.render(h, yaw, partial, pose, buffers, light);
        pose.popPose();
    }

    @Override
    protected void setupRotations(ErlkingHeathcliff h, PoseStack pose, float bob, float yaw, float partial, float scale) {
        super.setupRotations(h, pose, bob, yaw, partial, scale);
        float[] b = body(h.bodyPose(), h.drawnAct() + partial);
        if (b[0] != 0) pose.translate(0, -b[0], 0);
        if (b[1] != 0) {
            pose.translate(0, 0.75f, 0);
            pose.mulPose(Axis.XP.rotation(b[1]));
            pose.translate(0, -0.75f, 0);
        }
        if (b[2] != 0) {
            pose.translate(0, 1.0f, 0);
            pose.mulPose(Axis.XP.rotation(b[2]));
            pose.translate(0, -1.0f, 0);
        }
    }

    /**
     * The whole body at tick t of a pose: {sunk (blocks), lean (radians about his hips, + back), flip (radians about his
     * middle, - forward)}. Legs are set against the lean (Model.legs) so they stay on the ground.
     */
    static float[] body(byte p, float t) {
        float drop = 0, lean = 0, flip = 0;
        switch (p) {
            case ErlkingHeathcliff.P_GUARD -> {
                // Withstand: the backstep, leaning away
                float k = smooth(t / 3f) * (1 - smooth((t - 12) / 6f));
                lean = 0.32f * k;
                drop = 0.08f * k;
            }
            case ErlkingHeathcliff.P_THRUST -> {
                float k = t < 6 ? 0 : t < 9 ? smooth((t - 6) / 3f) : t < 14 ? 1 : 1 - smooth((t - 14) / 4f);
                float w = smooth(t / 6f) * (1 - k);
                lean = 0.1f * w - 0.3f * k;
                drop = 0.1f * w + 0.24f * k;
            }
            case ErlkingHeathcliff.P_VENGEANCE -> {
                if (t >= 10 && t < 14) drop = 0.38f * smooth((t - 10) / 4f);            // down on a knee as the sword goes in
                else if (t >= 14 && t < 26) drop = 0.38f;
                else if (t >= 26 && t < 30) drop = 0.38f + 0.1f * smooth((t - 26) / 4f);  // gathering for the leap
                else if (t >= 30 && t < ErlkingHeathcliff.V_SLAM) {
                    float u = (t - 30) / (ErlkingHeathcliff.V_SLAM - 30f);
                    flip = (float) (-Math.PI * 2) * smooth(u);
                    drop = 0.48f * (1 - smooth(u * 4));
                } else if (t >= ErlkingHeathcliff.V_SLAM && t < 52) drop = 0.1f + 0.3f * (1 - smooth((t - ErlkingHeathcliff.V_SLAM) / 6f));
                else if (t >= 52 && t < ErlkingHeathcliff.V_HOP) drop = 0.1f;
                else if (t >= ErlkingHeathcliff.V_HOP && t < ErlkingHeathcliff.V_LAND) {
                    drop = 0.1f * (1 - smooth((t - ErlkingHeathcliff.V_HOP) / 3f));
                    lean = 0.14f * (float) Math.sin((t - ErlkingHeathcliff.V_HOP) / 8f * Math.PI);
                } else if (t >= ErlkingHeathcliff.V_LAND) {
                    // bending to his sword, pulling it out, straightening
                    float k = t < 84 ? smooth((t - 80) / 4f) : t < 87 ? 1 : 1 - smooth((t - 87) / 7f);
                    lean = -0.6f * k;
                    drop = 0.15f * k;
                }
            }
            case ErlkingHeathcliff.P_STAGGER -> {
                // sword dropped, down on his knees, hands on the ground under the coffin; up, the sword picked up
                if (t < 4) lean = 0.15f * smooth(t / 4f);
                else if (t < 12) {
                    float k = smooth((t - 4) / 8f);
                    lean = Mth.lerp(k, 0.15f, -0.9f);
                    drop = 0.4f * k;
                } else if (t < ErlkingHeathcliff.S_RISE) {
                    lean = -0.9f;
                    drop = 0.4f;
                } else if (t < 50) {
                    float k = smooth((t - ErlkingHeathcliff.S_RISE) / 6f);
                    lean = Mth.lerp(k, -0.9f, -0.55f);
                    drop = Mth.lerp(k, 0.4f, 0.12f);
                } else if (t < 54) {
                    lean = -0.55f;
                    drop = 0.12f;
                } else {
                    float k = smooth((t - 54) / 6f);
                    lean = -0.55f * (1 - k);
                    drop = 0.12f * (1 - k);
                }
            }
            default -> {}
        }
        return new float[]{drop, lean, flip};
    }

    static float smooth(float k) {
        k = Mth.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** The big moves' impact frames, each fired once as its tick passes (only near him). */
    static void impactFrames(ErlkingHeathcliff h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.distanceTo(h) > 36) return;
        int p = h.bodyPose(), a = h.drawnAct();
        int[] seen = SEEN.computeIfAbsent(h.getId(), k -> new int[]{-1, -1});
        int last = seen[0] == p ? seen[1] : -1;
        seen[0] = p;
        seen[1] = a;
        if (a <= last) return;
        if (p == ErlkingHeathcliff.P_VENGEANCE && passed(last, a, ErlkingHeathcliff.V_AIM)) ImpactFrame.trigger(ImpactFrame.RED, 150);
        if (p == ErlkingHeathcliff.P_VENGEANCE && passed(last, a, ErlkingHeathcliff.V_SLAM)) ImpactFrame.trigger(ImpactFrame.RED, 110);
        if (p == ErlkingHeathcliff.P_ULT && passed(last, a, ErlkingHeathcliff.ULT_FLASH)) ImpactFrame.trigger(ImpactFrame.WHITE, 240);
        if (p == ErlkingHeathcliff.P_ULT && passed(last, a, ErlkingHeathcliff.U_LAST)) ImpactFrame.trigger(ImpactFrame.RED, 130);
        if (p == ErlkingHeathcliff.P_EXEC && passed(last, a, ErlkingHeathcliff.EXEC_HIT)) ImpactFrame.trigger(ImpactFrame.WHITE, 170);
    }

    static boolean passed(int last, int now, int at) {
        return last < at && now >= at;
    }

    /** Arms, elbows, the blade's direction (and roll), and where the coffin is, this frame. */
    static final class Model extends PlayerModel<ErlkingHeathcliff> {
        float rightElbow, leftElbow;
        final Vector3f blade = new Vector3f(0, 1, 0);
        Vector3f roll;
        /** The coffin: where (body px, its foot), how turned, whether still strapped to his back, whether on its chain. */
        final Vector3f coffinAt = new Vector3f();
        final Quaternionf coffinTurn = new Quaternionf();
        boolean onBack, chained;

        Model(ModelPart root) {
            super(root, false);
        }

        void apply(float[] a, int ao, float[] b, int bo, float k) {
            float[] p = new float[12];
            for (int i = 0; i < 12; i++) p[i] = Mth.lerp(k, a[ao + i], b[bo + i]);
            float by = p[0];
            body.yRot = by;
            rightArm.x = -Mth.cos(by) * 5;
            rightArm.z = Mth.sin(by) * 5;
            leftArm.x = Mth.cos(by) * 5;
            leftArm.z = -Mth.sin(by) * 5;
            rightArm.xRot = p[1];
            rightArm.yRot = p[2] + by;
            rightArm.zRot = p[3];
            rightElbow = p[4];
            leftArm.xRot = p[5];
            leftArm.yRot = p[6] + by;
            leftArm.zRot = p[7];
            leftElbow = p[8];
            blade.set(p[9], p[10], p[11]).normalize();
        }

        void row(float[] r) {
            apply(r, 0, r, 0, 0);
        }

        void swing(float k) {
            float[][] S = HeathcliffRenderer.SWING;
            k = Mth.clamp(k, 0, 1);
            for (int i = 0; i < S.length - 1; i++)
                if (k <= S[i + 1][0]) {
                    apply(S[i], 1, S[i + 1], 1, (k - S[i][0]) / (S[i + 1][0] - S[i][0]));
                    return;
                }
        }

        /** The right arm and blade set by hand (shoulder x y z, elbow, blade direction). */
        void right(float x, float y, float z, float el, float bx, float bY, float bz) {
            rightArm.xRot = x;
            rightArm.yRot = y + body.yRot;
            rightArm.zRot = z;
            rightElbow = el;
            blade.set(bx, bY, bz).normalize();
        }

        /** Between two hand-set right arms (each x y z elbow, bx by bz). */
        void right(float[] a, float[] b, float k) {
            k = smooth(k);
            right(Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2]), Mth.lerp(k, a[3], b[3]),
                    Mth.lerp(k, a[4], b[4]), Mth.lerp(k, a[5], b[5]), Mth.lerp(k, a[6], b[6]));
        }

        void left(float x, float y, float z, float el) {
            leftArm.xRot = x;
            leftArm.yRot = y + body.yRot;
            leftArm.zRot = z;
            leftElbow = el;
        }

        void shoulder() {
            blade.set(-0.166f, -0.469f, 0.867f).normalize();
            roll = new Vector3f(0, -1, 0);
        }

        // ---- coffin places (body px; its foot; y down): on his back (lid out behind), up as a shield (lid to the front)
        static final Quaternionf BEHIND = new Quaternionf().rotationX((float) Math.PI), AHEAD = new Quaternionf().rotationZ((float) Math.PI);
        static final float[] BACK = {0, 22, 5.7f, 0}, SHIELD = {2.5f, 23, -9, 0}, SIDE = {-15, 20, -5, 80}, FRONT = {0, 23, -15, 0},
                BASH = {0, 22, -19, 0}, OVER = {1, -12, 0, 0}, SLAM = {0, 24, -20, 0};

        void coffinOnBack() {
            onBack = true;
            coffinAt.set(BACK[0], BACK[1], BACK[2]);
            coffinTurn.set(BEHIND);
        }

        /** Between two off-the-back places (x y z yaw-degrees), turned lid-forward. */
        void coffinHeld(float[] a, float[] b, float k) {
            k = smooth(k);
            onBack = false;
            coffinAt.set(Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2]));
            coffinTurn.set(AHEAD).premul(new Quaternionf().rotationY((float) Math.toRadians(Mth.lerp(k, a[3], b[3]))));
        }

        /** Coming off his back to a place (k 0 on the back, 1 there): turned over from lid-behind to lid-forward. */
        void coffinFromBack(float[] to, float k) {
            k = smooth(k);
            if (k <= 0) {
                coffinOnBack();
                return;
            }
            onBack = false;
            coffinAt.set(Mth.lerp(k, BACK[0], to[0]), Mth.lerp(k, BACK[1], to[1]), Mth.lerp(k, BACK[2], to[2]));
            Quaternionf held = new Quaternionf(AHEAD).premul(new Quaternionf().rotationY((float) Math.toRadians(to[3])));
            new Quaternionf(BEHIND).slerp(held, k, coffinTurn);
        }

        /** Whirled overhead on its chain (angle a, radians), lying out flat. */
        void coffinWhirl(float a) {
            onBack = false;
            chained = true;
            coffinAt.set(Mth.sin(a) * 26, -22, Mth.cos(a) * 26);
            coffinTurn.rotationY(a).rotateX((float) (Math.PI / 2)).rotateZ((float) Math.PI);
        }

        /** Off his back, round his left side (angle a: 0 behind him, pi before him), at radius r: turned lid-out as it goes. */
        void coffinArc(float a, float r, float y, float xoff) {
            onBack = false;
            coffinAt.set(Mth.sin(a) * r + xoff, y, Mth.cos(a) * r);
            coffinTurn.set(AHEAD).premul(new Quaternionf().rotationY(a + (float) Math.PI));
        }

        /** Swung out flat on its chain (angle a round him, 0 behind, + by his left): its head toward him at radius rIn, lid up. */
        void coffinRadial(float a, float rIn, float y) {
            onBack = false;
            chained = true;
            radial(a, rIn, y, coffinAt, coffinTurn);
        }

        static void radial(float a, float rIn, float y, Vector3f at, Quaternionf turn) {
            float sx = Mth.sin(a), cz = Mth.cos(a);
            at.set(sx * (rIn + 35), y, cz * (rIn + 35));
            Vector3f yv = new Vector3f(-sx, 0, -cz), zv = new Vector3f(0, 1, 0), xv = new Vector3f(yv).cross(zv);
            turn.setFromNormalized(new org.joml.Matrix3f(xv, yv, zv));
        }

        /** Between his back and a place swung out on its chain (k 0 on his back). */
        void coffinBackToRadial(float a, float rIn, float y, float k) {
            k = smooth(k);
            if (k <= 0) {
                coffinOnBack();
                return;
            }
            onBack = false;
            chained = true;
            Vector3f at = new Vector3f();
            Quaternionf q = new Quaternionf();
            radial(a, rIn, y, at, q);
            coffinAt.set(Mth.lerp(k, BACK[0], at.x), Mth.lerp(k, BACK[1], at.y), Mth.lerp(k, BACK[2], at.z));
            new Quaternionf(BEHIND).slerp(q, k, coffinTurn);
        }

        /** The left arm pointed at a spot (model px), the elbow a little bent: on the chain to the coffin's head. */
        void aimLeft(Vector3f at, float elbow) {
            Vector3f d = new Vector3f(at).sub(leftArm.x, leftArm.y, leftArm.z);
            if (d.lengthSquared() < 1e-4f) return;
            d.normalize();
            float a = -(float) Math.acos(Mth.clamp(d.y, -1, 1)), sa = Mth.sin(a);
            leftArm.xRot = a;
            leftArm.yRot = Math.abs(sa) < 1e-3f ? 0 : (float) Math.atan2(d.x / sa, d.z / sa);
            leftArm.zRot = 0;
            leftElbow = elbow;
        }

        /** The coffin's head (its bracket, model px) where the pose has put it (off his back). */
        Vector3f coffinTop() {
            return coffinTurn.transform(new Vector3f(0, 35, 0)).add(coffinAt).add(body.x, body.y, body.z);
        }

        float[] readyArm() {
            float[][] P = HeathcliffRenderer.POSES;
            return new float[]{P[1][1], P[1][2], P[1][3], P[1][4], P[1][9], P[1][10], P[1][11]};
        }

        @Override
        public void setupAnim(ErlkingHeathcliff h, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(h, limb, limbAmount, age, headYaw, headPitch);
            float t = h.drawnAct() + (age - Mth.floor(age));
            float[][] P = HeathcliffRenderer.POSES;
            roll = null;
            chained = false;
            coffinOnBack();
            float walk = leftArm.xRot;
            row(P[HeathcliffRenderer.READY]);
            float[] ready = readyArm();
            switch (h.bodyPose()) {
                case ErlkingHeathcliff.P_READY -> {}
                case ErlkingHeathcliff.P_SLASH -> swing(t / ErlkingHeathcliff.SLASH);
                case ErlkingHeathcliff.P_OVERHEAD -> {
                    float[] up = {-3.0f, -0.1f, 0.15f, -1.3f, 0, -0.8f, 0.6f}, down = {-0.55f, 0, 0.05f, -0.15f, 0, 0.6f, -0.8f};
                    if (t < 6) right(ready, up, t / 6f);
                    else if (t < 8) right(up, down, (t - 6) / 2f);
                    else if (t < 11) right(down, down, 0);
                    else right(down, ready, (t - 11) / 3f);
                    left(-0.3f, 0.2f, -0.1f, -0.4f);
                }
                case ErlkingHeathcliff.P_COFFIN -> grudges(t);
                case ErlkingHeathcliff.P_THRUST -> {
                    // Glass Shard of Wailing Sorrow: drawn back low, then a long lunging stab, held
                    float[] back = {-1.05f, 0.6f, 0.2f, -1.6f, 0, -0.1f, -1}, out = {-1.85f, 0.05f, 0.05f, -0.02f, 0, -0.3f, -1};
                    if (t < 6) right(ready, back, t / 6f);
                    else if (t < 9) right(back, out, (t - 6) / 3f);
                    else if (t < 14) right(out, out, 0);
                    else right(out, ready, (t - 14) / 4f);
                    float k = t < 6 ? 0 : t < 9 ? smooth((t - 6) / 3f) : t < 14 ? 1 : 1 - smooth((t - 14) / 4f);
                    left(Mth.lerp(k, -0.2f, 0.75f), 0.1f, Mth.lerp(k, -0.1f, -0.45f), -0.3f);
                }
                case ErlkingHeathcliff.P_GUARD -> {
                    // Withstand: a backstep, the blade trailing low behind, his left arm up before him
                    float k = smooth(t / 3f) * (1 - smooth((t - 12) / 6f));
                    right(ready, new float[]{0.55f, 0, 0.35f, -0.15f, 0.3f, 1, 0.5f}, k);
                    left(-1.4f * k, -0.1f * k, -0.1f, -0.4f);
                }
                case ErlkingHeathcliff.P_VENGEANCE -> vengeance(t);
                case ErlkingHeathcliff.P_SUMMON -> {
                    float k = smooth(t / 6f);
                    right(ready, new float[]{-3.0f, -0.1f, 0.1f, -0.1f, 0.05f, -1, -0.15f}, k);
                }
                case ErlkingHeathcliff.P_ROAR -> {
                    float k = smooth(t / 6f);
                    right(Mth.lerp(k, P[1][1], -0.4f), 0, Mth.lerp(k, P[1][3], 1.1f), -0.3f, -0.6f, -0.6f, 0.2f);
                    left(-0.4f * k, 0, -1.1f * k, -0.3f);
                    head.xRot = -0.4f * k;
                }
                case ErlkingHeathcliff.P_MACE -> {
                    // Hollow Coffin Mace: pulled off over his left shoulder and swung out on its chain in a great flat sweep round
                    // the front to his right, low past the horse, and back again (his left arm on the chain all the way: never
                    // round behind him)
                    float a0 = 0.9f, a1 = 4.0f, a2 = 1.1f;
                    if (t < 6) coffinBackToRadial(a0, 16, 8, t / 6f);
                    else if (t < 18) coffinRadial(a0 + (a1 - a0) * smooth((t - 6) / 12f), 16, 8);
                    else if (t < 25) coffinRadial(a1 + (a2 - a1) * smooth((t - 18) / 7f), 16, 8);
                    else coffinBackToRadial(a2, 16, 8, 1 - (t - 25) / 5f);
                    if (!onBack) aimLeft(coffinTop(), -0.15f);
                }
                case ErlkingHeathcliff.P_ULT -> ult(t);
                case ErlkingHeathcliff.P_EXEC -> {
                    // Every Heathcliff Must Die...: the coffin shoved down over him; the sword raised over it at the end, brought down
                    float[] raised = {-2.7f, -0.1f, 0.1f, -0.4f, 0, -0.75f, -0.65f}, struck = {-0.7f, 0, 0.05f, -0.1f, 0, 0.55f, -0.85f};
                    int R = ErlkingHeathcliff.EXEC_RAISE, H = ErlkingHeathcliff.EXEC_HIT;
                    if (t < R) right(ready, ready, 0);
                    else if (t < R + 10) right(ready, raised, (t - R) / 10f);
                    else if (t < H - 4) right(raised, raised, 0);
                    else if (t < H) right(raised, struck, (t - H + 4) / 4f);
                    else if (t < H + 10) right(struck, struck, 0);
                    else right(struck, ready, (t - H - 10) / 8f);
                    if (t < ErlkingHeathcliff.EXEC_SHUT) {
                        coffinFromBack(SHOVE, t / ErlkingHeathcliff.EXEC_SHUT);
                        left(Mth.lerp(smooth(t / 10f), -0.3f, -1.6f), 0.1f, -0.1f, Mth.lerp(smooth(t / 10f), -1.2f, -0.1f));
                    } else left(-1.4f, 0.15f, -0.1f, -0.3f);
                }
                case ErlkingHeathcliff.P_STAGGER -> stagger(t);
                default -> {
                    row(P[HeathcliffRenderer.IDLE]);
                    leftArm.xRot = walk;
                    shoulder();
                }
            }
            if (riding && h.bodyPose() <= ErlkingHeathcliff.P_SLASH) left(-0.7f, 0.2f, 0, -0.8f);
            if (!riding) legs(h.bodyPose(), t);
            rightArm.visible = rightSleeve.visible = false;
            leftArm.visible = leftSleeve.visible = false;
            leftSleeve.copyFrom(leftArm);
            rightSleeve.copyFrom(rightArm);
            leftPants.copyFrom(leftLeg);
            rightPants.copyFrom(rightLeg);
            jacket.copyFrom(body);
            hat.copyFrom(head);
        }

        /**
         * The legs where the move puts them (on the ground, so set against the whole body's lean): kneeling, lunging, stepping
         * back, tucked in the flip. Each is (right, left) in the world's terms; no knees, so a kneel is a long low split.
         */
        void legs(byte p, float t) {
            float[] b = body(p, t);
            float r, l, spread = 0;
            switch (p) {
                case ErlkingHeathcliff.P_VENGEANCE -> {
                    if (t >= 30 && t < 44) {
                        float k = smooth((t - 30) / 3f) * (1 - smooth((t - 41) / 3f));
                        r = -1.3f * k;
                        l = -0.9f * k;
                    } else if (t >= ErlkingHeathcliff.V_HOP && t < ErlkingHeathcliff.V_LAND) {
                        float k = (float) Math.sin((t - ErlkingHeathcliff.V_HOP) / 8f * Math.PI);
                        r = -0.5f * k;
                        l = 0.35f * k;
                    } else {
                        float k = Mth.clamp(b[0] / 0.38f, 0, 1);
                        r = -1.0f * k;
                        l = 1.1f * k;
                    }
                }
                case ErlkingHeathcliff.P_THRUST -> {
                    float k = Mth.clamp(b[0] / 0.24f, 0, 1);
                    r = -0.8f * k;
                    l = 0.6f * k;
                }
                case ErlkingHeathcliff.P_GUARD -> {
                    float k = Mth.clamp(b[1] / 0.32f, 0, 1);
                    r = 0.55f * k;
                    l = -0.35f * k;
                }
                case ErlkingHeathcliff.P_STAGGER -> {
                    float k = Mth.clamp(b[0] / 0.4f, 0, 1);
                    r = 1.0f * k;
                    l = 1.1f * k;
                    spread = 0.15f * k;
                }
                default -> {
                    return;
                }
            }
            rightLeg.xRot = r + b[1];
            leftLeg.xRot = l + b[1];
            rightLeg.yRot = leftLeg.yRot = 0;
            rightLeg.zRot = spread;
            leftLeg.zRot = -spread;
        }

        // ---- more coffin places: shoved down over someone before him
        static final float[] SHOVE = {0, 26, -22, 0};

        /**
         * Resolving Grudges (his on-foot skill 4): his left hand to the chain on his chest, the coffin pulled off his back on
         * it and round his left side, held up before him as a shield (the sword low behind), and round onto his back again.
         */
        void grudges(float t) {
            float[] ready = readyArm();
            if (t < 4) {
                float k = smooth(t / 4f);
                left(Mth.lerp(k, -0.2f, -1.1f), Mth.lerp(k, 0.1f, -0.7f), -0.1f, Mth.lerp(k, -0.3f, -1.3f));
            } else if (t < 10) {
                float u = smooth((t - 4) / 6f);
                coffinArc((float) Math.PI * u, Mth.lerp(u, 5.7f, 9) + 13 * Mth.sin((float) Math.PI * u), Mth.lerp(u, 22, 23) - 8 * Mth.sin((float) Math.PI * u), 2.5f * u);
                chained = true;
                aimLeft(coffinTop(), -0.4f);
            } else if (t < 24) coffinHeld(SHIELD, SHIELD, 0);
            else {
                float u = 1 - smooth((t - 24) / 6f);
                if (u <= 0) coffinOnBack();
                else coffinArc((float) Math.PI * u, Mth.lerp(u, 5.7f, 9) + 7 * Mth.sin((float) Math.PI * u), Mth.lerp(u, 22, 23) - 5 * Mth.sin((float) Math.PI * u), 2.5f * u);
                if (u > 0) chained = true;
            }
            if (t >= 10 && t < 24) {
                // holding it up before him by its chain and side
                chained = true;
                aimLeft(coffinTop(), -1.1f);
            } else if (t >= 24 && !onBack) aimLeft(coffinTop(), -0.6f);
            // the sword kept low behind him while he hides behind the coffin
            float[] low = {0.35f, 0.1f, 0.3f, -0.2f, 0.25f, 1, 0.45f};
            if (t >= 4 && t < 10) right(ready, low, (t - 4) / 6f);
            else if (t >= 10 && t < 24) right(low, low, 0);
            else if (t >= 24) right(low, ready, (t - 24) / 6f);
        }

        /**
         * The Nightmarish Vengeance, Returned: the sword pointed (..4), raised (..10), driven into the ground as he kneels (..14),
         * held; let go (28), the leap and a forward flip (30..46) hauling the coffin off his back overhead and slamming it down
         * before him (it's then out in the world, his left hand on its chain); heaved over onto his back (64..74), the hop back
         * to the sword (72..80), and pulling it out of the ground (86).
         */
        void vengeance(float t) {
            float[] ready = readyArm();
            float[] point = {-1.5f, 0, 0.05f, -0.05f, 0, 0.02f, -1}, up = {-3.0f, -0.1f, 0.1f, -0.15f, 0.05f, -1, -0.1f};
            float[] planted = {-1.3f, 0.15f, 0.05f, -0.35f, 0, 1, -0.05f}, free = {0.2f, 0, 0.25f, -0.25f, 0, 1, 0};
            float[] overhead = {-2.9f, 0.1f, -0.1f, -0.25f, 0, -1, 0}, reach = {-1.3f, 0.05f, 0.1f, -0.2f, 0, 1, -0.25f};
            int L = ErlkingHeathcliff.V_LAND;
            if (t < 4) right(ready, point, t / 4f);
            else if (t < 10) right(point, up, (t - 4) / 6f);
            else if (t < 13) right(up, planted, (t - 10) / 3f);
            else if (t < 28) right(planted, planted, 0);
            else if (t < 30) right(planted, free, (t - 28) / 2f);
            else if (t < 34) right(free, overhead, (t - 30) / 4f);
            else if (t < 42) right(overhead, overhead, 0);
            else if (t < 46) right(overhead, free, (t - 42) / 4f);
            else if (t < L) right(free, free, 0);
            else if (t < 84) right(free, reach, (t - L) / 4f);
            else if (t < 87) right(reach, reach, 0);
            else right(reach, ready, (t - 87) / 7f);
            int S = ErlkingHeathcliff.V_SLAM;
            // the coffin: off his back in the air, overhead, swung down before him; at the slam it's out in the world
            if (t < 32) coffinOnBack();
            else if (t < 38) coffinFromBack(OVER, (t - 32) / 6f);
            else if (t < S) coffinHeld(OVER, SLAM, (t - 38) / (S - 38f));
            else if (t >= ErlkingHeathcliff.V_FREE && t < ErlkingHeathcliff.V_FREE + 4) coffinFromBack(OVER, 1 - (t - ErlkingHeathcliff.V_FREE) / 4f);
            if (t < 13) left(-0.2f, 0.1f, -0.1f, -0.3f);
            else if (t < 28) left(-1.3f, -0.15f, -0.05f, -0.35f);          // both hands on the hilt
            else if (t < 32) left(Mth.lerp(smooth((t - 28) / 4f), -1.3f, -2.9f), 0, -0.1f, -0.2f);
            else if (t < S) left(-2.9f, -0.1f, 0.1f, -0.2f);
            else if (t < ErlkingHeathcliff.V_YANK) left(-1.2f, 0.2f, -0.1f, -0.4f);   // on the chain, the coffin stood before him
            else if (t < ErlkingHeathcliff.V_FREE) left(Mth.lerp(smooth((t - ErlkingHeathcliff.V_YANK) / 6f), -1.2f, -2.8f), 0.1f, -0.1f, -0.3f);
            else if (t < ErlkingHeathcliff.V_FREE + 4) left(Mth.lerp(smooth((t - ErlkingHeathcliff.V_FREE) / 4f), -2.8f, -0.2f), 0.1f, -0.1f, -0.3f);
            else left(-0.2f, 0.1f, -0.1f, -0.3f);
        }

        /**
         * Sorrow and Lament: (rear) the coffin swung wide round him on its chain (10..40) and flung over his foe (then out in the
         * world, stood on Dullahan's neck); three swings at it, the sword raised (124..132) and the last, hardest stroke (140).
         */
        void ult(float t) {
            float[] ready = readyArm();
            // swung wide back and forth before him on its chain (behind-left to front-right), then flung
            float a0 = 0.9f;
            if (t >= 6 && t < 10) coffinBackToRadial(a0, 16, 6, (t - 6) / 4f);
            else if (t >= 10 && t < ErlkingHeathcliff.U_FLING) coffinRadial(2.45f - 1.55f * Mth.cos((t - 10) * 0.21f), 16, 6);
            if (!onBack) aimLeft(coffinTop(), -0.15f);
            else if (t >= ErlkingHeathcliff.U_FLING && t < ErlkingHeathcliff.U_FREE) left(-1.5f, 0.15f, -0.1f, -0.3f);
            else left(-0.7f, 0.2f, 0, -0.8f);
            for (int c : ErlkingHeathcliff.U_CUTS)
                if (t >= c - 5 && t < c + 5) swing((t - c + 5) / 10f);
            float[] raised = {-2.9f, -0.1f, 0.1f, -0.2f, 0.05f, -1, -0.2f}, down = {-0.55f, 0, 0.05f, -0.15f, 0, 0.6f, -0.8f};
            if (t >= 124 && t < 132) right(ready, raised, (t - 124) / 8f);
            else if (t >= 132 && t < 138) right(raised, raised, 0);
            else if (t >= 138 && t < 142) right(raised, down, (t - 138) / 4f);
            else if (t >= 142 && t < 150) right(down, down, 0);
            else if (t >= 150 && t < 160) right(down, ready, (t - 150) / 10f);
        }

        /** Staggered: the sword falls from his hand, down on his knees with his hands on the ground; up, the sword picked up. */
        void stagger(float t) {
            float[] ready = readyArm();
            float[] drop = {0.15f, 0, 0.2f, -0.2f, 0, 1, -0.2f}, reach = {-1.35f, 0.05f, 0.1f, -0.2f, 0, 1, -0.25f};
            float[] b = body(ErlkingHeathcliff.P_STAGGER, t);
            float lean = b[1];
            // hands planted on the ground ahead, holding him up (set against the lean, so they stay down)
            float[] planted = {-0.3f + lean, 0, 0.15f, -0.2f, 0, 1, 0};
            float[] leftDown = {-0.3f + lean, 0, -0.15f, -0.2f}, leftUp = {-0.3f, 0.1f, -0.2f, -0.6f};
            int R = ErlkingHeathcliff.S_RISE;
            if (t < 4) {
                right(ready, drop, t / 4f);
                left(0.1f, 0, -0.1f, -0.1f);
            } else if (t < R) {
                float k = smooth((t - 4) / 8f);
                right(drop, planted, (t - 4) / 8f);
                left(Mth.lerp(k, 0.1f, leftDown[0]), 0, Mth.lerp(k, -0.1f, leftDown[2]), Mth.lerp(k, -0.1f, leftDown[3]));
                head.xRot = 0.5f * k;
            } else {
                float k = smooth((t - R) / 6f);
                float[] from = {-1.2f, 0, 0.15f, -0.2f, 0, 1, 0};
                if (t < 50) right(from, reach, (t - R) / 6f);
                else if (t < 54) right(reach, reach, 0);
                else right(reach, ready, (t - 54) / 6f);
                left(Mth.lerp(k, -1.2f, leftUp[0]), Mth.lerp(k, 0, leftUp[1]), Mth.lerp(k, leftDown[2], leftUp[2]), Mth.lerp(k, leftDown[3], leftUp[3]));
                head.xRot = 0.5f * (1 - k);
            }
        }
    }

    static final class Extras extends RenderLayer<ErlkingHeathcliff, PlayerModel<ErlkingHeathcliff>> {
        final PartsModel parts;

        Extras(RenderLayerParent<ErlkingHeathcliff, PlayerModel<ErlkingHeathcliff>> parent, PartsModel parts) {
            super(parent);
            this.parts = parts;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, ErlkingHeathcliff h, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            if (h.isInvisible()) return;
            Model m = (Model) getParentModel();
            int ov = LivingEntityRenderer.getOverlayCoords(h, 0);
            Matrix4f root = new Matrix4f(pose.last().pose());
            VertexConsumer skin = buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN));
            BentArms.render(pose, skin, m.rightArm, false, m.rightElbow, 0, 40, 16, 0, 0.5f, light, ov, -1, 64, 64);
            BentArms.render(pose, skin, m.rightArm, false, m.rightElbow, 0, 40, 32, 0.25f, 0.5f, light, ov, -1, 64, 64);
            BentArms.render(pose, skin, m.leftArm, true, m.leftElbow, 0, 32, 48, 0, 0.5f, light, ov, -1, 64, 64);
            BentArms.render(pose, skin, m.leftArm, true, m.leftElbow, 0, 48, 48, 0.25f, 0.5f, light, ov, -1, 64, 64);
            parts.render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS)), light, ov, -1);
            VertexConsumer gear = buffers.getBuffer(RenderType.entityCutoutNoCull(GEAR));
            float t = h.drawnAct() + (age - Mth.floor(age));
            boolean dropping = h.bodyPose() == ErlkingHeathcliff.P_STAGGER && t < ErlkingHeathcliff.S_FALL;
            if (h.swordMode() == ErlkingHeathcliff.SWORD_HELD || dropping) sword(m, pose, gear, light);
            else worldSword(h, pose, gear, light, t);
            Vector3f top;
            if (h.coffinMode() == ErlkingHeathcliff.COFFIN_CARRIED) top = coffin(m, pose, buffers, gear, light, ov, root);
            else {
                top = worldCoffin(h, pose, buffers, gear, light, ov, root, age);
                m.chained = true;
            }
            if (m.chained && top != null) chain(pose, gear, light, root, hand(m, pose, root), top);
        }

        static void sword(Model m, PoseStack pose, VertexConsumer vc, int light) {
            DreamingMesh sw = DreamingMesh.named("erlking_sword", "none");
            if (sw == null) return;
            pose.pushPose();
            m.rightArm.translateAndRotate(pose);
            BentArms.forearm(pose, false, m.rightElbow, 0);
            BentArms.toHand(pose, false);
            Quaternionf arm = new Quaternionf().rotationZYX(m.rightArm.zRot, m.rightArm.yRot, m.rightArm.xRot).rotateX(m.rightElbow);
            Quaternionf inv = arm.conjugate(new Quaternionf());
            if (m.roll != null) {
                Vector3f y = new Vector3f(m.blade).normalize();
                Vector3f x = new Vector3f(m.roll).sub(new Vector3f(y).mul(m.roll.dot(y))).normalize();
                Vector3f z = new Vector3f(x).cross(y);
                pose.mulPose(inv.mul(new Quaternionf().setFromNormalized(new org.joml.Matrix3f(x, y, z)), new Quaternionf()));
            } else {
                Vector3f local = inv.transform(new Vector3f(m.blade));
                pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, local.x, local.y, local.z));
            }
            pose.scale(SWORD / 16f, SWORD / 16f, SWORD / 16f);
            sw.render(pose, vc, light, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }

        /**
         * The sword out of his hand, in entity space: standing in the ground point-down (Vengeance), or lying on it (staggered,
         * falling there first).
         */
        static void worldSword(ErlkingHeathcliff h, PoseStack pose, VertexConsumer vc, int light, float t) {
            DreamingMesh sw = DreamingMesh.named("erlking_sword", "none");
            if (sw == null) return;
            net.minecraft.world.phys.Vec3 at = h.swordAt();
            Vector3f d = new Vector3f((float) at.x - ENTITY_AT.x, (float) at.y - ENTITY_AT.y, (float) at.z - ENTITY_AT.z);
            Vector3f away = new Vector3f(d.x, 0, d.z);
            if (away.lengthSquared() < 1e-4f) away.set(0, 0, 1);
            away.normalize();
            Quaternionf face = new Quaternionf().rotationTo(0, 0, -1, away.x, 0, away.z);
            // standing: point down, its grip about as high as a kneeling man's hands (most of the blade in the ground)
            Quaternionf standing = new Quaternionf(face).rotateX((float) Math.PI);
            Vector3f up = new Vector3f(0, 1.25f, 0);
            Quaternionf q = standing;
            if (h.swordMode() == ErlkingHeathcliff.SWORD_DROPPED) {
                // lying flat across in front of him, its flat up
                Vector3f along = new Vector3f(-away.z, 0, away.x), z = new Vector3f(0, 1, 0), x = new Vector3f(along).cross(z);
                Quaternionf lying = new Quaternionf().setFromNormalized(new org.joml.Matrix3f(x, along, z));
                float k = h.bodyPose() == ErlkingHeathcliff.P_STAGGER ? smooth((t - ErlkingHeathcliff.S_FALL) / 4f) : 1;
                q = new Quaternionf(standing).slerp(lying, k);
                up.set(0, Mth.lerp(k, 1.0f, 0.12f), 0);
            }
            pose.pushPose();
            pose.last().pose().set(ENTITY).translate(d).translate(up).rotate(q);
            pose.last().normal().set(ENTITY_N).rotate(q);
            pose.scale(SWORD / 16f, SWORD / 16f, SWORD / 16f);
            sw.render(pose, vc, light, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }

        /** His coffin where the pose puts it; returns the top of its bracket (model px) for the chain. */
        static Vector3f coffin(Model m, PoseStack pose, MultiBufferSource buffers, VertexConsumer vc, int light, int ov, Matrix4f root) {
            DreamingMesh body = DreamingMesh.named("erlking_coffin", "none"), glow = DreamingMesh.named("erlking_coffin_glow", "none");
            if (body == null) return null;
            pose.pushPose();
            if (m.onBack) m.body.translateAndRotate(pose);
            else pose.translate(m.body.x / 16f, m.body.y / 16f, m.body.z / 16f);
            pose.translate(m.coffinAt.x / 16f, m.coffinAt.y / 16f, m.coffinAt.z / 16f);
            pose.mulPose(m.coffinTurn);
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            body.render(pose, vc, light, ov, null, 0);
            if (glow != null) glow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GEAR)), LightTexture.FULL_BRIGHT, ov, null, 0);
            Vector3f top = point(pose, root, 0, 35, 0);
            pose.popPose();
            return top;
        }

        /**
         * The coffin out in the world (flying on its chain, stood over someone, hanging before him): upright, its lid facing out,
         * rocking as it hangs, tumbling as it flies. Drawn in entity space; returns its bracket's top in model space.
         */
        static Vector3f worldCoffin(ErlkingHeathcliff h, PoseStack pose, MultiBufferSource buffers, VertexConsumer vc, int light, int ov, Matrix4f root, float age) {
            byte mode = h.coffinMode();
            boolean bent = mode == ErlkingHeathcliff.COFFIN_BENT;
            DreamingMesh body = DreamingMesh.named(bent ? "erlking_coffin_bent" : "erlking_coffin", "none"),
                    glow = DreamingMesh.named(bent ? "erlking_coffin_bent_glow" : "erlking_coffin_glow", "none");
            if (body == null) return null;
            net.minecraft.world.phys.Vec3 at = h.coffinAt();
            Vector3f d = new Vector3f((float) at.x - ENTITY_AT.x, (float) at.y - ENTITY_AT.y, (float) at.z - ENTITY_AT.z);
            // lid (-z) facing out, away from him (as in his frames: he stands behind it)
            Vector3f away = new Vector3f(d.x, 0, d.z);
            if (away.lengthSquared() < 1e-4f) away.set(0, 0, 1);
            away.normalize();
            Quaternionf turn = new Quaternionf().rotationTo(0, 0, -1, away.x, 0, away.z);
            if (mode == ErlkingHeathcliff.COFFIN_HANGING && h.bodyPose() == ErlkingHeathcliff.P_ULT) {
                // knocked back a little by each of his swings
                float a = h.drawnAct() + (age - Mth.floor(age)), since = 99;
                for (int c : ErlkingHeathcliff.U_CUTS) if (a >= c) since = a - c;
                if (since < 6) turn.rotateX(-0.22f * (1 - since / 6f));
            }
            if (mode == ErlkingHeathcliff.COFFIN_FLYING) turn.rotateX(age * 0.45f);
            pose.pushPose();
            pose.last().pose().set(ENTITY).translate(d).rotate(turn);
            pose.last().normal().set(ENTITY_N).rotate(turn);
            // stood or hanging: its middle at the spot's height + 1 (hung from its bracket); flying: centred on the spot
            pose.translate(0, mode == ErlkingHeathcliff.COFFIN_FLYING ? -1.0f : 0f, 0);
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            body.render(pose, vc, light, ov, null, 0);
            if (glow != null) glow.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GEAR)), LightTexture.FULL_BRIGHT, ov, null, 0);
            Vector3f topW = pose.last().pose().transformPosition(new Vector3f(0, 35, 0));
            pose.popPose();
            return new Matrix4f(root).invert().transformPosition(topW);
        }

        static Vector3f hand(Model m, PoseStack pose, Matrix4f root) {
            pose.pushPose();
            m.leftArm.translateAndRotate(pose);
            BentArms.forearm(pose, true, m.leftElbow, 0);
            BentArms.toHand(pose, true);
            Vector3f p = point(pose, root, 0, 0, 0);
            pose.popPose();
            return p;
        }

        /** Where a point of the current frame lies in the layer's own (model) space, in blocks. */
        static Vector3f point(PoseStack pose, Matrix4f root, float x, float y, float z) {
            Vector3f w = pose.last().pose().transformPosition(new Vector3f(x, y, z));
            return new Matrix4f(root).invert().transformPosition(w);
        }

        /** Links of chain from {@code a} to {@code b} (model space, blocks), one every 2 px, alternate ones turned. */
        static void chain(PoseStack pose, VertexConsumer vc, int light, Matrix4f root, Vector3f a, Vector3f b) {
            DreamingMesh link = DreamingMesh.named("wh_chain", "none");
            if (link == null) return;
            Vector3f d = new Vector3f(b).sub(a);
            float len = d.length();
            if (len < 1e-3f) return;
            d.div(len);
            int n = Math.max(1, (int) (len * 16 / 2.0f));
            Quaternionf along = new Quaternionf().rotationTo(0, 1, 0, d.x, d.y, d.z);
            for (int i = 0; i < n; i++) {
                Vector3f p = new Vector3f(a).add(new Vector3f(d).mul((i + 0.5f) / n * len));
                pose.pushPose();
                pose.last().pose().set(root);
                pose.translate(p.x, p.y, p.z);
                pose.mulPose(along);
                if (i % 2 == 1) pose.mulPose(new Quaternionf().rotationY((float) (Math.PI / 2)));
                pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
                link.render(pose, vc, light, OverlayTexture.NO_OVERLAY, null, 0);
                pose.popPose();
            }
        }
    }
}
