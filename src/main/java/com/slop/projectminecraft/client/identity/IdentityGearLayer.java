package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.abno.DreamingMesh;
import com.slop.projectminecraft.client.wildhunt.BentArms;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.WildHuntKit;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * An Identity worn (Wild Hunt Heathcliff): the player keeps their own skin, the ID's gear layered over it
 * (tools/gen_heathcliff.wild_hunt_gear: the greatcoat, the fur and the tattered scarf, the coat's skirts, and the eyepatch
 * where they put it), the iron-maiden coffin on their back, the greatsword in hand. Their arms are drawn in two halves at the
 * elbow (their skin and the gear's sleeves), the vanilla arms hidden (IdentityRender). The sword's holds: point down at the
 * right side gripped high when standing, over the right shoulder when moving (_ref/wildhunt/sword_holds.json); a swing plays
 * from the vanilla arm.
 */
public class IdentityGearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation WIDE = new ModelLayerLocation(ProjectMinecraft.id("identity_gear"), "wide"),
            SLIM = new ModelLayerLocation(ProjectMinecraft.id("identity_gear"), "slim"),
            PARTS = new ModelLayerLocation(ProjectMinecraft.id("identity_gear"), "parts");
    static final ResourceLocation PARTS_TEX = ProjectMinecraft.id("textures/entity/heathcliff/wild_hunt_gear_parts.png"),
            MESH_TEX = ProjectMinecraft.id("textures/entity/wildhunt_gear.png");
    static final float INNER = 0.3f, OUTER = 0.55f, SWORD = 1.05f, COFFIN = 1.1f;
    /** How far into the shoulder hold each player is (0 standing, 1 moving), eased per frame. */
    static final Map<Integer, float[]> HOLD = new HashMap<>();
    /** (Tours: show the moving hold without walking.) */
    public static boolean tourMoving;

    final PlayerModel<AbstractClientPlayer> gear;
    final PartsModel parts;
    final boolean slim;

    public IdentityGearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, PlayerModel<AbstractClientPlayer> gear, PartsModel parts, boolean slim) {
        super(parent);
        this.gear = gear;
        this.parts = parts;
        this.slim = slim;
    }

    public static LayerDefinition create(boolean slim) {
        return LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(INNER), slim), 64, 64);
    }

    public static boolean wearing(AbstractClientPlayer p) {
        return IdentityClient.shown(p) == Identity.WILD_HUNT;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial,
                       float age, float headYaw, float headPitch) {
        if (!wearing(p) || p.isInvisible()) return;
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        int ov = LivingEntityRenderer.getOverlayCoords(p, 0);
        int[] patch = IdentityClient.patch(p);
        ResourceLocation tex = IdentityClient.gearTexture(patch[0], patch[1]);
        // the coat and the eyepatch: the gear's own player model, posed as theirs (its arms drawn bent, below)
        m.copyPropertiesTo(gear);
        gear.jacket.copyFrom(m.body);
        gear.leftPants.copyFrom(m.leftLeg);
        gear.rightPants.copyFrom(m.rightLeg);
        gear.hat.copyFrom(m.head);
        gear.leftArm.visible = gear.rightArm.visible = gear.leftSleeve.visible = gear.rightSleeve.visible = false;
        gear.head.visible = false;
        gear.hat.visible = gear.body.visible = gear.jacket.visible = gear.leftLeg.visible = gear.rightLeg.visible = gear.leftPants.visible = gear.rightPants.visible = true;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
        gear.renderToBuffer(pose, vc, light, ov, -1);
        parts.render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PARTS_TEX)), light, ov, -1);

        // the arms, with elbows: their skin (and its sleeve layer), the coat's sleeves over them
        Arms a = arms(p, m, limbAmount, partial);
        skill(p, m, a, partial);
        if (a.worldAt != null) aimLeftAt(m, a, coffinTop(a));
        PlayerSkin skin = p.getSkin();
        VertexConsumer sv = buffers.getBuffer(RenderType.entityTranslucent(skin.texture()));
        float w = slim ? 3 : 4;
        BentArms.render(pose, sv, a.right, false, a.rightElbow, 0, 40, 16, 0, 0.5f, light, ov, -1, 64, 64, w);
        BentArms.render(pose, sv, a.right, false, a.rightElbow, 0, 40, 32, 0.25f, 0.5f, light, ov, -1, 64, 64, w);
        BentArms.render(pose, sv, a.left, true, a.leftElbow, 0, 32, 48, 0, 0.5f, light, ov, -1, 64, 64, w);
        BentArms.render(pose, sv, a.left, true, a.leftElbow, 0, 48, 48, 0.25f, 0.5f, light, ov, -1, 64, 64, w);
        // (each buffer fetched just before it's used: switching render types can end the last one's batch)
        vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
        BentArms.render(pose, vc, a.right, false, a.rightElbow, 0, 40, 16, INNER, 1.5f, light, ov, -1, 64, 64, w);
        BentArms.render(pose, vc, a.right, false, a.rightElbow, 0, 40, 32, OUTER, 1.5f, light, ov, -1, 64, 64, w);
        BentArms.render(pose, vc, a.left, true, a.leftElbow, 0, 32, 48, INNER, 1.5f, light, ov, -1, 64, 64, w);
        BentArms.render(pose, vc, a.left, true, a.leftElbow, 0, 48, 48, OUTER, 1.5f, light, ov, -1, 64, 64, w);

        VertexConsumer mv = buffers.getBuffer(RenderType.entityCutoutNoCull(MESH_TEX));
        coffin(m, pose, mv, light, ov, a);
        if (a.worldAt != null) chain(pose, mv, light, hand(pose, a), coffinTop(a));
        if (Identity.bound(p.getMainHandItem()) || IdentityClient.preview >= 0 || a.blade != null) sword(pose, mv, light, a);
    }

    /** The arms this frame: the vanilla pose, or the greatsword's holds (blended by how fast they're moving). */
    static final class Arms {
        ModelPart right, left;
        float rightElbow = -0.2f, leftElbow = -0.15f;
        /** 0 standing (planted), 1 moving (on the shoulder); -1 no hold (the vanilla arm, the blade out of the fist). */
        float k = -1;
        /** A skill's pose: the blade's direction (model space) and roll, the coffin's state (0 on the back, 1 overhead, 2 slammed
         * down in front), how far it's stood before them (the iron maiden), how far its doors are open. */
        Vector3f blade, roll;
        float coffin, stood, doors, shield;
        /** Requiem's coffin out in the world: where (model blocks, its foot) and how turned; bent once smashed. */
        Vector3f worldAt;
        Quaternionf worldTurn;
        boolean bent;
    }

    static float smooth(float k) {
        k = Mth.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }

    static ModelPart armAt(ModelPart like, float x, float y, float z) {
        ModelPart arm = new ModelPart(java.util.List.of(), java.util.Map.of());
        arm.x = like.x;
        arm.y = like.y;
        arm.z = like.z;
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
        return arm;
    }

    /** Model space (blocks, y down, from the model's root) for a point in the world, and the turn from the world's frame. */
    static Vector3f toModel(AbstractClientPlayer p, float partial, net.minecraft.world.phys.Vec3 w) {
        net.minecraft.world.phys.Vec3 at = p.getPosition(partial);
        float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
        Vector3f d = new Vector3f((float) (w.x - at.x), (float) (w.y - at.y), (float) (w.z - at.z));
        new Quaternionf().rotationY((float) Math.toRadians(-(180 - yaw))).transform(d);
        return new Vector3f(-d.x, -d.y + 1.501f, d.z);
    }

    static Quaternionf turnToModel(AbstractClientPlayer p, float partial, Quaternionf world) {
        float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
        return new Quaternionf().rotationZ((float) Math.PI).mul(new Quaternionf().rotationY((float) Math.toRadians(-(180 - yaw)))).mul(world);
    }

    /** Requiem's coffin in the world at tick t (as WildHuntKit.coffinAt: thrown, down over them, hauled in), its lid away from them. */
    static void worldCoffin(AbstractClientPlayer p, float partial, Arms a, float t, net.minecraft.world.phys.Vec3 target) {
        net.minecraft.world.phys.Vec3 at = p.getPosition(partial);
        net.minecraft.world.phys.Vec3 hand = at.add(0, 1.2, 0), front = at.add(net.minecraft.world.phys.Vec3.directionFromRotation(0, p.getYRot())
                .scale(p.getVehicle() instanceof com.slop.projectminecraft.wildhunt.Dullahan ? 2.6 : 1.9));
        net.minecraft.world.phys.Vec3 w = WildHuntKit.coffinAt((int) t, hand, target, front);
        net.minecraft.world.phys.Vec3 w2 = WildHuntKit.coffinAt((int) t + 1, hand, target, front);
        w = w.lerp(w2, t - (int) t);
        net.minecraft.world.phys.Vec3 away = w.subtract(at).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4) away = net.minecraft.world.phys.Vec3.directionFromRotation(0, p.getYRot());
        away = away.normalize();
        Quaternionf q = new Quaternionf().rotationTo(0, 0, -1, (float) away.x, 0, (float) away.z);
        if (t < WildHuntKit.R_CATCH) q.rotateX((t - WildHuntKit.R_THROW) * 0.7f);     // tumbling through the air
        a.worldAt = toModel(p, partial, w);
        a.worldTurn = turnToModel(p, partial, q);
        a.bent = t >= WildHuntKit.R_SMASH;
    }

    /**
     * A Wild Hunt move's pose over the holds (KitClient: which, how far in), after the user's clips of each: Beheading and
     * the saddle's dash (the solved swing); Memorial Procession (the coffin bashed forward, two sweeps, the sword pointed as
     * Dullahan's ghost goes by); Requiem / Lament (the coffin thrown on its chain, out in the world, two slashes at it, hauled
     * back, the sword raised and brought down; or for one too big, swung, pulled back, raised and slammed down). In the
     * saddle with nothing on, the shoulder hold and the free hand forward on the reins.
     */
    static void skill(AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> m, Arms a, float partial) {
        float[] st = KitClient.skill(p, partial);
        int sk = (int) st[0];
        float t = st[1];
        boolean riding = p.getVehicle() instanceof com.slop.projectminecraft.wildhunt.Dullahan;
        if (riding && sk == 0) {
            a.k = 1;
            a.right = armAt(m.rightArm, SHOULDER[0], SHOULDER[1], SHOULDER[2]);
            a.rightElbow = SHOULDER[3];
            a.left = armAt(m.leftArm, -0.7f, 0.2f, 0);
            a.leftElbow = -0.8f;
            return;
        }
        if (sk == 0) return;
        if (sk == WildHuntKit.S_BEHEAD) {
            slash(m, a, t / WildHuntKit.SLASH);
            return;
        }
        if (sk == WildHuntKit.S_DASH) {
            slash(m, a, (t - 2) / (WildHuntKit.DASH - 3f));
            return;
        }
        if (sk == WildHuntKit.S_PROCESSION) {
            // the coffin up and bashed forward (..10), two sweeps (10..20, 21..31), the sword pointed after the ghost (32..)
            a.shield = t < 4 ? smooth(t / 4f) : t < 6 ? 1 + 0.4f * smooth((t - 4) / 2f) : t < 10 ? 1.4f * (1 - smooth((t - 6) / 4f)) : 0;
            if (a.shield > 0) {
                a.left = armAt(m.leftArm, -1.3f * Math.min(1, a.shield), 0.2f, -0.1f);
                a.leftElbow = -0.9f;
            }
            if (t >= 10 && t < 20) slash(m, a, (t - 10) / 10f);
            else if (t >= 21 && t < 31) slash(m, a, (t - 21) / 10f);
            else if (t >= 32) {
                float k = smooth((t - 32) / 4f) * (1 - smooth((t - 42) / 4f));
                a.right = armAt(m.rightArm, Mth.lerp(k, -0.3f, -1.55f), 0.05f, Mth.lerp(k, 0.14f, 0.05f));
                a.rightElbow = Mth.lerp(k, -0.85f, -0.05f);
                a.blade = new Vector3f(0, Mth.lerp(k, 1, -0.05f), Mth.lerp(k, 0.1f, -1)).normalize();
                a.roll = new Vector3f(0, -1, 0);
            }
            return;
        }
        if (sk == WildHuntKit.S_REQUIEM || sk == WildHuntKit.S_LAMENT) {
            KitClient.Kit kit = KitClient.of(p);
            boolean big = kit != null && kit.big;
            net.minecraft.world.phys.Vec3 target = kit == null ? p.position() : kit.at;
            if (!big) requiemPose(p, m, a, t, partial, target);
            else requiemBigPose(p, m, a, t, partial, target);
        }
    }

    /** One slash of the solved swing (k 0..1). */
    static void slash(PlayerModel<AbstractClientPlayer> m, Arms a, float k) {
        float[][] S = com.slop.projectminecraft.client.wildhunt.HeathcliffRenderer.SWING;
        k = Mth.clamp(k, 0, 1);
        for (int i = 0; i < S.length - 1; i++)
            if (k <= S[i + 1][0]) {
                float f = (k - S[i][0]) / (S[i + 1][0] - S[i][0]);
                float[] v = new float[12];
                for (int j = 0; j < 12; j++) v[j] = Mth.lerp(f, S[i][1 + j], S[i + 1][1 + j]);
                a.right = armAt(a.right, v[1], v[2] + v[0], v[3]);
                a.rightElbow = v[4];
                a.left = armAt(a.left, v[5], v[6] + v[0], v[7]);
                a.leftElbow = v[8];
                a.blade = new Vector3f(v[9], v[10], v[11]).normalize();
                a.roll = null;
                a.k = -1;
                return;
            }
    }

    static void raisedSword(PlayerModel<AbstractClientPlayer> m, Arms a, float up, float down) {
        // up over the head (up 0..1), then brought down hard (down 0..1)
        float x = Mth.lerp(down, Mth.lerp(up, -0.3f, -2.9f), -0.6f);
        a.right = armAt(m.rightArm, x, Mth.lerp(up, 0.05f, -0.1f), 0.1f);
        a.rightElbow = Mth.lerp(down, Mth.lerp(up, -0.85f, -0.25f), -0.15f);
        a.blade = new Vector3f(0, Mth.lerp(down, Mth.lerp(up, 1, -1), 0.65f), Mth.lerp(down, Mth.lerp(up, 0.1f, -0.15f), -0.75f)).normalize();
        a.roll = new Vector3f(1, 0, 0);
        a.k = -1;
    }

    static void requiemPose(AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> m, Arms a, float t, float partial, net.minecraft.world.phys.Vec3 target) {
        if (t < WildHuntKit.R_THROW) {
            // off the back over the shoulder, swung up to be thrown
            a.coffin = smooth(t / WildHuntKit.R_THROW);
            a.left = armAt(m.leftArm, -3.0f * a.coffin, 0.1f, -0.15f);
            a.leftElbow = -0.3f;
        } else if (t < WildHuntKit.R_FREE) {
            worldCoffin(p, partial, a, t, target);
            a.leftElbow = -0.3f;
        }
        if (t >= 16 && t < 24) slash(m, a, (t - 16) / 8f);
        else if (t >= 24 && t < 31) slash(m, a, (t - 24) / 7f);
        else if (t >= WildHuntKit.R_HELD && t < WildHuntKit.R_FREE + 6)
            raisedSword(m, a, smooth((t - WildHuntKit.R_HELD) / 8f), smooth((t - (WildHuntKit.R_SMASH - 2)) / 2f) * (1 - smooth((t - WildHuntKit.R_FREE) / 6f)));
    }

    static void requiemBigPose(AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> m, Arms a, float t, float partial, net.minecraft.world.phys.Vec3 target) {
        // swung out at them on the chain (..12), pulled back (..22), up over the head (..34), slammed down before him (..38)
        if (t < WildHuntKit.B_SMACK) {
            net.minecraft.world.phys.Vec3 at = p.getPosition(partial), hand = at.add(0, 1.2, 0);
            double u = smooth(Math.max(0, t - 2) / (WildHuntKit.B_SMACK - 2f));
            net.minecraft.world.phys.Vec3 w = hand.lerp(target.add(0, 0.3, 0), u * 0.85).add(0, Math.sin(u * Math.PI) * 1.4, 0);
            placeWorld(p, partial, a, w, t * 0.5f);
        } else if (t < WildHuntKit.B_BACK) {
            net.minecraft.world.phys.Vec3 at = p.getPosition(partial), hand = at.add(0, 1.2, 0);
            double u = smooth((t - WildHuntKit.B_SMACK) / (float) (WildHuntKit.B_BACK - WildHuntKit.B_SMACK));
            placeWorld(p, partial, a, target.add(0, 0.3, 0).lerp(hand, 0.15 + 0.85 * u), 0);
        } else if (t >= WildHuntKit.B_RAISED && t < 58) {
            // brought down from overhead onto them, and left there as the thunder falls
            net.minecraft.world.phys.Vec3 at = p.getPosition(partial), over = at.add(0, 3.0, 0).add(net.minecraft.world.phys.Vec3.directionFromRotation(0, p.getYRot()).scale(0.6));
            double u = smooth((t - WildHuntKit.B_RAISED) / (float) (WildHuntKit.B_SLAM - WildHuntKit.B_RAISED));
            placeWorld(p, partial, a, over.lerp(target, u), 0);
            a.right = armAt(m.rightArm, -0.25f, 0, 0.55f);
            a.rightElbow = -0.25f;
            a.blade = new Vector3f(-0.55f, 0.75f, -0.35f).normalize();
            a.roll = null;
            a.k = -1;
        } else {
            float up = smooth((t - WildHuntKit.B_BACK) / (float) (WildHuntKit.B_RAISED - WildHuntKit.B_BACK));
            float back = smooth((t - 58) / 8f);
            a.coffin = t >= 58 ? 1 - back : up;
            a.left = armAt(m.leftArm, Mth.lerp(up, 0, -3.0f) * (1 - back), 0.1f, -0.15f);
            a.leftElbow = -0.3f;
            a.right = armAt(m.rightArm, -0.25f, 0, 0.55f);
            a.rightElbow = -0.25f;
            a.blade = new Vector3f(-0.55f, 0.75f, -0.35f).normalize();
            a.roll = null;
            a.k = -1;
        }
    }

    static void placeWorld(AbstractClientPlayer p, float partial, Arms a, net.minecraft.world.phys.Vec3 w, float tumble) {
        net.minecraft.world.phys.Vec3 at = p.getPosition(partial);
        net.minecraft.world.phys.Vec3 away = w.subtract(at).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4) away = net.minecraft.world.phys.Vec3.directionFromRotation(0, p.getYRot());
        away = away.normalize();
        Quaternionf q = new Quaternionf().rotationTo(0, 0, -1, (float) away.x, 0, (float) away.z).rotateX(tumble);
        a.worldAt = toModel(p, partial, w);
        a.worldTurn = turnToModel(p, partial, q);
    }

    /** The coffin's head in model space (blocks): its bracket, for the chain. */
    static Vector3f coffinTop(Arms a) {
        return new Quaternionf(a.worldTurn).transform(new Vector3f(0, 30 * COFFIN / 16f, 0)).add(a.worldAt);
    }

    /** The left arm reaching toward a point (model blocks): on the chain. */
    static void aimLeftAt(PlayerModel<?> m, Arms a, Vector3f at) {
        Vector3f d = new Vector3f(at).mul(16).sub(m.leftArm.x, m.leftArm.y, m.leftArm.z);
        if (d.lengthSquared() < 1e-4f) return;
        d.normalize();
        float x = -(float) Math.acos(Mth.clamp(d.y, -1, 1)), sa = Mth.sin(x);
        float y = Math.abs(sa) < 1e-3f ? 0 : (float) Math.atan2(d.x / sa, d.z / sa);
        a.left = armAt(m.leftArm, x, y, 0);
        a.leftElbow = -0.25f;
    }

    /** The left hand (model blocks). */
    static Vector3f hand(PoseStack pose, Arms a) {
        PoseStack hs = new PoseStack();
        a.left.translateAndRotate(hs);
        BentArms.forearm(hs, true, a.leftElbow, 0);
        BentArms.toHand(hs, true);
        return hs.last().pose().transformPosition(new Vector3f());
    }

    /** Links of chain from {@code from} to {@code to} (model blocks), one every 2 px, alternate ones turned. */
    static void chain(PoseStack pose, VertexConsumer vc, int light, Vector3f from, Vector3f to) {
        DreamingMesh link = DreamingMesh.named("wh_chain", "none");
        if (link == null) return;
        Vector3f d = new Vector3f(to).sub(from);
        float len = d.length();
        if (len < 1e-3f) return;
        d.div(len);
        int n = Math.max(1, (int) (len * 16 / 2.0f));
        Quaternionf along = new Quaternionf().rotationTo(0, 1, 0, d.x, d.y, d.z);
        for (int i = 0; i < n; i++) {
            Vector3f q = new Vector3f(from).add(new Vector3f(d).mul((i + 0.5f) / n * len));
            pose.pushPose();
            pose.translate(q.x, q.y, q.z);
            pose.mulPose(along);
            if (i % 2 == 1) pose.mulPose(new Quaternionf().rotationY((float) (Math.PI / 2)));
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            link.render(pose, vc, light, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }
    }

    // the standing hold (model px, y down; the ground at 24): planted point-down at the right side, a little in front, the
    // tip a few pixels into the ground, the fist round the handle above the guard (about eye level)
    static final float PLANT_X = -7.5f, PLANT_Z = -4.2f, BURY = 6, TIP = 32.6f, GRIP = -1.3f;
    // the moving hold: over the right shoulder, the flat past the coffin (_ref/wildhunt/sword_holds.json "shoulder")
    static final float[] SHOULDER = {-0.55f, 0.05f, 0.12f, -1.55f};
    static final Vector3f SHOULDER_BLADE = new Vector3f(-0.166f, -0.469f, 0.867f).normalize(), SHOULDER_ROLL = new Vector3f(0, -1, 0);

    static float plantY() {
        return 24 + BURY - TIP * SWORD;
    }

    Arms arms(AbstractClientPlayer p, PlayerModel<AbstractClientPlayer> m, float limbAmount, float partial) {
        Arms a = new Arms();
        a.left = m.leftArm;
        a.right = m.rightArm;
        if (!p.getOffhandItem().isEmpty()) a.leftElbow = 0;
        boolean sword = Identity.bound(p.getMainHandItem()) || IdentityClient.preview >= 0;
        if (!sword || p.getMainArm() != HumanoidArm.RIGHT) return a;
        float[] h = HOLD.computeIfAbsent(p.getId(), k -> new float[1]);
        float target = limbAmount > 0.3f || p.isSprinting() || tourMoving ? 1 : 0;
        h[0] = Mth.lerp(0.12f, h[0], target);
        float swing = p.getAttackAnim(partial);
        if (swing > 0 && IdentityClient.preview < 0) return a;    // the vanilla swing (blade out of the fist)
        a.k = h[0] * h[0] * (3 - 2 * h[0]);
        float[] plant = reach(m.rightArm, new Vector3f(PLANT_X, plantY() + GRIP * SWORD, PLANT_Z));
        ModelPart arm = new ModelPart(java.util.List.of(), java.util.Map.of());
        arm.x = m.rightArm.x;
        arm.y = m.rightArm.y;
        arm.z = m.rightArm.z;
        arm.xRot = Mth.lerp(a.k, plant[0], SHOULDER[0]);
        arm.yRot = Mth.lerp(a.k, plant[1], SHOULDER[1]);
        arm.zRot = Mth.lerp(a.k, plant[2], SHOULDER[2]);
        a.right = arm;
        a.rightElbow = Mth.lerp(a.k, plant[3], SHOULDER[3]);
        return a;
    }

    /**
     * The right arm reaching a point (model px): the elbow from the two lengths (shoulder to elbow 4, elbow to hand 6), the
     * shoulder turned so the bent arm's hand lands on it. {xRot, yRot, zRot, elbow}.
     */
    static float[] reach(ModelPart shoulder, Vector3f at) {
        Vector3f d = new Vector3f(at).sub(shoulder.x, shoulder.y, shoulder.z);
        float len = Mth.clamp(d.length(), 3.0f, 9.9f);
        float e = -(float) Math.acos(Mth.clamp((len * len - 52) / 48f, -1, 1));
        Vector3f hand = new Vector3f(0, 4 + 6 * Mth.cos(e), 6 * Mth.sin(e)).normalize();
        Quaternionf q = new Quaternionf().rotationTo(hand, d.normalize());
        Vector3f eul = q.getEulerAnglesZYX(new Vector3f());
        return new float[]{eul.x, eul.y, eul.z, e};
    }

    /**
     * The greatsword: planted at the right side (standing) or over the shoulder (moving), blended as they start and stop
     * (in model space: place and turn eased between the two); or straight out of the fist (a swing).
     */
    static void sword(PoseStack pose, VertexConsumer vc, int light, Arms a) {
        DreamingMesh sw = DreamingMesh.named("wh_sword", "none");
        if (sw == null) return;
        pose.pushPose();
        if (a.blade != null) {
            // a skill's blade, given in model space: turned into the hand's own
            a.right.translateAndRotate(pose);
            BentArms.forearm(pose, false, a.rightElbow, 0);
            BentArms.toHand(pose, false);
            Quaternionf arm = new Quaternionf().rotationZYX(a.right.zRot, a.right.yRot, a.right.xRot).rotateX(a.rightElbow);
            Quaternionf inv = arm.conjugate(new Quaternionf());
            if (a.roll != null) {
                Vector3f y = new Vector3f(a.blade), x = new Vector3f(a.roll).sub(new Vector3f(y).mul(a.roll.dot(y)));
                if (x.lengthSquared() < 1e-4f) x.set(1, 0, 0);
                x.normalize();
                pose.mulPose(inv.mul(new Quaternionf().setFromNormalized(new Matrix3f(x, y, new Vector3f(x).cross(y))), new Quaternionf()));
            } else {
                Vector3f local = inv.transform(new Vector3f(a.blade));
                pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, local.x, local.y, local.z));
            }
        } else if (a.k < 0) {
            a.right.translateAndRotate(pose);
            BentArms.forearm(pose, false, a.rightElbow, 0);
            BentArms.toHand(pose, false);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
        } else {
            // planted: blade straight down (mesh +y is down here), its flat to the front, the tip in the ground
            Vector3f pa = new Vector3f(PLANT_X / 16f, plantY() / 16f, PLANT_Z / 16f);
            Quaternionf qa = new Quaternionf().rotationZ(0.05f);
            // on the shoulder: where the shoulder hold's hand is, along its blade
            ModelPart arm = new ModelPart(java.util.List.of(), java.util.Map.of());
            arm.x = a.right.x;
            arm.y = a.right.y;
            arm.z = a.right.z;
            arm.xRot = SHOULDER[0];
            arm.yRot = SHOULDER[1];
            arm.zRot = SHOULDER[2];
            PoseStack hs = new PoseStack();
            arm.translateAndRotate(hs);
            BentArms.forearm(hs, false, SHOULDER[3], 0);
            BentArms.toHand(hs, false);
            Vector3f pb = hs.last().pose().transformPosition(new Vector3f());
            Vector3f y = new Vector3f(SHOULDER_BLADE), x = new Vector3f(SHOULDER_ROLL).sub(new Vector3f(y).mul(SHOULDER_ROLL.dot(y))).normalize();
            Quaternionf qb = new Quaternionf().setFromNormalized(new Matrix3f(x, y, new Vector3f(x).cross(y)));
            pose.translate(Mth.lerp(a.k, pa.x, pb.x), Mth.lerp(a.k, pa.y, pb.y), Mth.lerp(a.k, pa.z, pb.z));
            pose.mulPose(new Quaternionf(qa).slerp(qb, a.k));
        }
        pose.scale(SWORD / 16f, SWORD / 16f, SWORD / 16f);
        sw.render(pose, vc, light, OverlayTexture.NO_OVERLAY, null, 0);
        pose.popPose();
    }

    /**
     * The iron maiden (doors to -z, y up from its foot): on their back (lid out behind, its foot just off the ground);
     * overhead and slammed down in front (Requiem); stood before them, doors swinging open (Lament).
     */
    static void coffin(PlayerModel<?> m, PoseStack pose, VertexConsumer vc, int light, int ov, Arms a) {
        DreamingMesh body = DreamingMesh.named("wh_coffin", "none"), dl = DreamingMesh.named("wh_coffin_l", "none"), dr = DreamingMesh.named("wh_coffin_r", "none");
        if (body == null) return;
        pose.pushPose();
        Vector3f back = new Vector3f(0, 22, 5.9f), over = new Vector3f(5, -11, -1), slam = new Vector3f(2, 24, -22), front = new Vector3f(0, 24, -28.8f);
        Quaternionf behind = new Quaternionf().rotationX((float) Math.PI), ahead = new Quaternionf().rotationZ((float) Math.PI);
        Vector3f at = new Vector3f();
        Quaternionf turn = new Quaternionf();
        float c = a.coffin;
        if (a.worldAt != null) {
            DreamingMesh mesh = a.bent ? DreamingMesh.named("wh_coffin_bent", "none") : null;
            pose.translate(a.worldAt.x, a.worldAt.y, a.worldAt.z);
            pose.mulPose(a.worldTurn);
            pose.scale(COFFIN / 16f, COFFIN / 16f, COFFIN / 16f);
            if (mesh != null) mesh.render(pose, vc, light, ov, null, 0);
            else {
                body.render(pose, vc, light, ov, null, 0);
                if (dl != null) door(pose, dl, vc, light, ov, -1, 0);
                if (dr != null) door(pose, dr, vc, light, ov, 1, 0);
            }
            pose.popPose();
            return;
        }
        if (a.shield > 0) {
            Vector3f sh = new Vector3f(2, 23, -10 - 4 * Math.max(0, a.shield - 1));
            back.lerp(sh, Math.min(1, a.shield), at);
            behind.slerp(ahead, Math.min(1, a.shield), turn);
        } else if (a.stood > 0) {
            back.lerp(front, a.stood, at);
            behind.slerp(ahead, a.stood, turn);
        } else if (c <= 1) {
            back.lerp(over, c, at);
            behind.slerp(ahead, c, turn);
        } else {
            over.lerp(slam, c - 1, at);
            turn.set(ahead);
        }
        if (c <= 0 && a.stood <= 0 && a.shield <= 0) m.body.translateAndRotate(pose);
        else pose.translate(m.body.x / 16f, m.body.y / 16f, m.body.z / 16f);    // off the back: with the whole of them, not their twist
        pose.translate(at.x / 16f, at.y / 16f, at.z / 16f);
        pose.mulPose(turn);
        pose.scale(COFFIN / 16f, COFFIN / 16f, COFFIN / 16f);
        body.render(pose, vc, light, ov, null, 0);
        float open = a.doors * 1.9f;
        if (dl != null) door(pose, dl, vc, light, ov, -1, open);
        if (dr != null) door(pose, dr, vc, light, ov, 1, open);
        pose.popPose();
    }

    static void door(PoseStack pose, DreamingMesh d, VertexConsumer vc, int light, int ov, int side, float open) {
        pose.pushPose();
        // hinged at its outer edge (x -/+7, z -3.2), swinging out to the front
        pose.translate(7 * side, 0, -3.2f);
        pose.mulPose(new Quaternionf().rotationY(-side * open));
        pose.translate(-7 * side, 0, 3.2f);
        d.render(pose, vc, light, ov, null, 0);
        pose.popPose();
    }
}
