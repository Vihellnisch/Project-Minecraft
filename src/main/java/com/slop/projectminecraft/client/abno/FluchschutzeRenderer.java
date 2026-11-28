package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.Fluchschutze;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;

/**
 * Der Fluchschütze, built after the user's turnaround (tools/gen_fluchschutze.py makes the mesh and sheets): khaki camo,
 * the pouch belt and suspenders, the funnel collar, the torn olive cloak, black puttee boots, the Lee-Enfield. His head is
 * fire: a dark ember core inside tongues of flame that ripple up and stream back (FlameLayer), the slash glowing on it.
 * Poses: at ease (the rifle slung low across him, as in the turnaround's 3D view and the Limbus idle), walking, aiming
 * (shouldered along his gaze), firing (recoil, then he works the bolt), staggered.
 */
public class FluchschutzeRenderer extends MobRenderer<Fluchschutze, FluchschutzeRenderer.Model> {
    static final ResourceLocation SKIN = ProjectMinecraft.id("textures/entity/fluchschutze/fluchschutze.png"),
            FLAME = ProjectMinecraft.id("textures/entity/fluchschutze/fluchschutze_flame.png"),
            TORCH = ProjectMinecraft.id("textures/entity/fluchschutze/fluchschutze_torch.png"),
            TORCH_TIP = ProjectMinecraft.id("textures/entity/fluchschutze/fluchschutze_torch_tip.png");
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("fluchschutze"), "main");

    public FluchschutzeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.6f);
        addLayer(new FlameLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Fluchschutze f) {
        return SKIN;
    }

    @Override
    protected RenderType getRenderType(Fluchschutze f, boolean bodyVisible, boolean translucent, boolean glowing) {
        // the torn hems are cut out of the sheet
        return bodyVisible ? RenderType.entityCutoutNoCull(SKIN) : super.getRenderType(f, bodyVisible, translucent, glowing);
    }

    /** Dying, he doesn't tip over as mobs do: he sinks into his egg (the pose below; FellFx's flash hides the change). */
    @Override
    public void render(Fluchschutze f, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        int dt = f.deathTime;
        f.dying = dt > 0 ? dt + partial : 0;
        f.deathTime = 0;
        try {
            super.render(f, yaw, partial, pose, buffers, light);
        } finally {
            f.deathTime = dt;
        }
    }

    static float shotAge(Fluchschutze f, float partial) {
        return f.frozenShot >= 0 ? f.frozenShot : f.tickCount - f.shotTick + partial;
    }

    public static final class Model extends HierarchicalModel<Fluchschutze> {
        final ModelPart root, body, head, collar, rightLeg, leftLeg, rightArm, rightFore, leftArm, leftFore, rifle, bolt,
                cape, capeMid, capeLow, wingR, wingL, wingRLow, wingLLow, foldR, foldL, drapeR, drapeL;
        final ModelPart[] flaps = new ModelPart[10];
        /** For the flames: how much he's moving (they stream back harder). */
        float motion;

        Model(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            head = body.getChild("head");
            collar = body.getChild("collar");
            for (int i = 0; i < flaps.length; i++)
                flaps[i] = collar.getChild("collar_flap" + i).getChild("collar_flap" + i + "_top"); // the torn upper tier
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
            rightArm = body.getChild("right_arm");
            rightFore = rightArm.getChild("right_forearm");
            leftArm = body.getChild("left_arm");
            leftFore = leftArm.getChild("left_forearm");
            rifle = body.getChild("rifle");
            bolt = rifle.getChild("bolt");
            ModelPart cloak = body.getChild("cloak");
            cape = cloak.getChild("cape");
            capeMid = cape.getChild("cape_mid");
            capeLow = capeMid.getChild("cape_low");
            wingR = cloak.getChild("mantle_right").getChild("wing_right");
            wingL = cloak.getChild("mantle_left").getChild("wing_left");
            wingRLow = wingR.getChild("wing_right_low");
            wingLLow = wingL.getChild("wing_left_low");
            foldR = wingR.getChild("fold_right");
            foldL = wingL.getChild("fold_left");
            drapeR = cloak.getChild("drape_right");
            drapeL = cloak.getChild("drape_left");
        }

        @Override
        public ModelPart root() {
            return root;
        }

        static void set(ModelPart p, float[] a, float[] b, float t, boolean move) {
            if (move) {
                p.x = Mth.lerp(t, a[0], b[0]);
                p.y = Mth.lerp(t, a[1], b[1]);
                p.z = Mth.lerp(t, a[2], b[2]);
            }
            p.xRot = Mth.lerp(t, a[3], b[3]);
            p.yRot = Mth.lerp(t, a[4], b[4]);
            p.zRot = Mth.lerp(t, a[5], b[5]);
        }

        @Override
        public void setupAnim(Fluchschutze f, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            float partial = age - f.tickCount;
            float aim = Mth.lerp(partial, f.aimO, f.aim);
            float die = Mth.clamp(f.dying / Fluchschutze.EGG_AT, 0, 1);
            boolean stagger = f.bodyPose() == Fluchschutze.POSE_STAGGER || die > 0;
            motion = limbAmount;

            // at ease or levelled: the rifle and both arms blend between the two poses baked by the generator
            set(rifle, FluchschutzeMesh.IDLE_RIFLE, FluchschutzeMesh.AIM_RIFLE, aim, true);
            set(rightArm, FluchschutzeMesh.IDLE_RIGHT_ARM, FluchschutzeMesh.AIM_RIGHT_ARM, aim, false);
            set(rightFore, FluchschutzeMesh.IDLE_RIGHT_FOREARM, FluchschutzeMesh.AIM_RIGHT_FOREARM, aim, false);
            set(leftArm, FluchschutzeMesh.IDLE_LEFT_ARM, FluchschutzeMesh.AIM_LEFT_ARM, aim, false);
            set(leftFore, FluchschutzeMesh.IDLE_LEFT_FOREARM, FluchschutzeMesh.AIM_LEFT_FOREARM, aim, false);

            // breathing: the chest rises, the rifle with it, the cloak settles
            float breathe = Mth.sin(age * 0.07f);
            body.y += breathe * 0.25f;
            rifle.y += breathe * 0.15f * (1 - aim);
            cape.xRot += breathe * 0.015f;
            capeMid.xRot += Mth.sin(age * 0.06f + 0.9f) * 0.03f;
            capeLow.xRot += Mth.sin(age * 0.07f + 1.8f) * 0.05f;
            wingRLow.zRot += Mth.sin(age * 0.05f + 1.3f) * 0.04f;
            wingLLow.zRot -= Mth.sin(age * 0.05f + 2.4f) * 0.04f;
            foldR.yRot += Mth.sin(age * 0.045f) * 0.05f;
            foldL.yRot -= Mth.sin(age * 0.045f + 1.1f) * 0.05f;
            drapeR.xRot -= Mth.sin(age * 0.05f + 0.4f) * 0.02f;
            // the collar's cloth stirs in the heat rising off his fire
            for (int i = 0; i < flaps.length; i++)
                if (flaps[i] != null) flaps[i].xRot += Mth.sin(age * 0.11f + i * 1.3f) * 0.05f + Mth.sin(age * 0.23f + i * 2.1f) * 0.025f + limbAmount * 0.12f;
            drapeL.xRot -= Mth.sin(age * 0.05f + 2.0f) * 0.02f;

            // the head: a slow weave (the fire sways him), turned toward what he watches; down the sights when aiming
            head.yRot = headYaw * Mth.DEG_TO_RAD * (0.55f + 0.35f * aim);
            head.xRot = headPitch * Mth.DEG_TO_RAD * 0.6f + aim * 0.12f;
            head.zRot = Mth.sin(age * 0.045f) * 0.03f;
            if (aim > 0) {
                // the rifle follows his gaze
                rifle.yRot += head.yRot * aim;
                rifle.xRot += headPitch * Mth.DEG_TO_RAD * 0.6f * aim;
                rightArm.yRot += head.yRot * aim * 0.8f;
                leftArm.yRot += head.yRot * aim * 0.8f;
            }

            // walking: a heavy soldier's step, the cloak dragging behind
            float step = Mth.cos(limb * 0.6662f), swing = limbAmount;
            rightLeg.xRot = step * 0.9f * swing;
            leftLeg.xRot = -step * 0.9f * swing;
            body.y += Math.abs(Mth.sin(limb * 0.6662f)) * -0.6f * swing;
            body.zRot = Mth.sin(limb * 0.6662f) * 0.03f * swing;
            rifle.y += Math.abs(step) * 0.3f * swing;
            cape.xRot += swing * 0.35f;
            capeMid.xRot += swing * 0.15f + step * 0.04f * swing;
            capeLow.xRot += swing * 0.15f - step * 0.05f * swing;
            wingRLow.zRot += step * 0.05f * swing;
            wingLLow.zRot += step * 0.05f * swing;

            // firing: the kick (rifle and shoulders back, the head snaps), then he works the bolt: hand up to it, bolt
            // turned up and drawn back, pushed home, turned down, hand back to the wrist
            float s = shotAge(f, partial);
            if (s >= 0 && s < 26) {
                float kick = s < 5 ? (1 - s / 5f) : 0;
                kick = kick * kick;
                rifle.z += kick * 2.2f;
                rifle.xRot -= kick * 0.25f;
                body.xRot -= kick * 0.08f;
                head.xRot -= kick * 0.18f;
                rightArm.xRot -= kick * 0.15f;
                leftArm.xRot -= kick * 0.2f;
                float cyc = (s - 6) / 16f;
                if (cyc > 0 && cyc < 1) {
                    float reach = Mth.sin(cyc * Mth.PI);                     // hand to the bolt and back
                    float turn = Mth.clamp(cyc < 0.5f ? cyc * 5 : (1 - cyc) * 5, 0, 1);
                    float draw = Mth.clamp(cyc < 0.5f ? (cyc - 0.15f) * 4 : (0.85f - cyc) * 4, 0, 1);
                    bolt.zRot -= turn * 1.3f;
                    bolt.z += draw * 2.0f;
                    rightFore.xRot -= reach * 0.55f;
                    rightArm.xRot -= reach * 0.2f;
                    rightArm.zRot -= reach * 0.15f;
                    rifle.zRot += reach * 0.12f;
                }
            }

            if (stagger) {
                // bent double, the rifle hanging from his right hand, the fire guttering low
                body.xRot += 0.45f;
                head.xRot += 0.5f;
                head.y += 0.6f;
                rifle.xRot += 0.6f;
                rifle.y += 3.0f;
                leftArm.xRot += 0.9f;
                leftFore.xRot += 0.3f;
                rightLeg.xRot -= 0.2f;
                leftLeg.xRot += 0.15f;
                cape.xRot -= 0.25f;
            }
            if (die > 0) {
                // beaten: down onto his right knee, the rifle's butt grounded, the cloak pooling (his fire flares: FlameLayer)
                float k = 1 - (1 - die) * (1 - die);
                body.y += 5.5f * k;
                rightLeg.y += 0.5f * k;
                rightLeg.xRot -= 1.45f * k;
                leftLeg.xRot += 0.55f * k;
                leftLeg.y -= 0.2f * k;
                rifle.xRot -= 0.6f * k;
                rifle.y += 2.5f * k;
                capeLow.xRot -= 0.5f * k;
                head.xRot += 0.15f * k;
            }
        }
    }

    /**
     * His head is a torch: fire burning up out of the open collar, with nothing solid in it. Three nested flames, one
     * inside the other (a dark crimson outer flame, hotter ones within), each a closed teardrop of fire: narrow where it
     * leaves the collar, widest at his eyes, closing to a point that leans and sways back. Ripples run up their sides, the
     * skin scrolls upward so the fire climbs, and toward each tip the vertex alpha fades so only the strongest streaks of the
     * skin survive the cut-out: the tips fray into tongues that keep running up. Small licks break off the top and drift
     * back as they burn out. His two white eyes float in the front of it, white wisps streaming back off them.
     */
    static final class FlameLayer extends RenderLayer<Fluchschutze, Model> {
        /** One flame: widest radius, height, how far its tip leans back, base depth, brightness, timing. */
        record Flame(float radius, float height, float lean, float z, float heat, float phase, float speed) {
        }

        static final Flame[] FLAMES = {
                new Flame(5.8f, 12.0f, 8.5f, 0.3f, 0.62f, 0.0f, 1.0f),
                new Flame(4.6f, 11.5f, 8.0f, 0.5f, 0.8f, 2.1f, 1.15f),
                new Flame(3.2f, 10.5f, 7.5f, 0.6f, 1.0f, 4.3f, 1.3f)};

        /**
         * Free tongues of fire rising off the upper body of the flame, each swaying on its own, so the head's top is loose
         * fire and not one rounded lump: where they leave the outer flame (x, how far up it, z offset), their radius,
         * height, lean to the side and back, brightness, timing.
         */
        record Tongue(float x, float hn, float dz, float radius, float height, float side, float back, float heat, float phase) {
        }

        static final Tongue[] TONGUES = {
                new Tongue(-1.2f, 0.6f, 0.8f, 3.2f, 10.5f, -0.8f, 6.5f, 0.72f, 0.7f),
                new Tongue(3.0f, 0.55f, 0.6f, 2.4f, 7.0f, 2.6f, 5.5f, 0.68f, 2.2f),
                new Tongue(-3.0f, 0.5f, 1.2f, 2.0f, 5.5f, -1.6f, 4.0f, 0.7f, 3.9f),
                new Tongue(1.4f, 0.58f, 2.6f, 2.9f, 9.0f, 1.2f, 7.5f, 0.66f, 5.1f),
                new Tongue(0.6f, 0.66f, -0.4f, 2.0f, 7.0f, 0.6f, 4.0f, 0.85f, 1.4f)};

        /** A strand of his fire hair: root on the flame's skin, the way it streams, length, width, timing, a gold vein or not. */
        record Strand(float x, float y, float z, float fx, float fy, float fz, float len, float width, float phase, int column, boolean gold) {
        }

        static final Strand[] STRANDS = buildStrands();

        static Strand[] buildStrands() {
            RandomSource r = RandomSource.create(1222);
            java.util.List<Strand> out = new java.util.ArrayList<>();
            Flame fl = FLAMES[0];
            for (int i = 0; i < 20; i++) {
                // round the back half and the crown of the outer flame, streaming back almost level (the skill icons)
                float th = Mth.PI * (0.32f + 1.36f * r.nextFloat()), hn = 0.28f + r.nextFloat() * 0.6f;
                float rad = fl.radius * bowl(hn) * 0.92f;
                float x = Mth.sin(th) * rad * WIDTH, y = BASE_Y - hn * fl.height, z = fl.z + fl.lean * hn * hn - Mth.cos(th) * rad * 0.9f;
                Vector3f d = new Vector3f(Mth.sin(th) * 0.3f, -0.18f - hn * 0.3f, 1).normalize();
                out.add(new Strand(x, y, z, d.x, d.y, d.z, 8.0f + r.nextFloat() * 8.0f, 1.5f + r.nextFloat() * 1.4f, r.nextFloat() * 6.28f,
                        r.nextInt(7), i % 4 == 0));
            }
            return out.toArray(new Strand[0]);
        }
        static final int SIDES = 14, RINGS = 14, LICKS = 4;
        /** The fire is narrower side to side than front to back: slim from the front, full from the side. */
        static final float WIDTH = 0.78f;
        /**
         * Licks and dark streaks on his forehead, so the face isn't a flat wall: {x, root y (head space), length, width
         * (negative: a dark streak), phase}. Rooted above the eyes, running up the face and over the crown.
         */
        static final float[][] FOREHEAD = {
                {-0.6f, -6.2f, 7.5f, 1.8f, 0.3f}, {1.4f, -6.6f, 6.5f, 1.5f, 1.9f}, {-2.6f, -6.8f, 6.0f, 1.4f, 3.4f},
                {0.5f, -7.4f, 6.0f, -1.2f, 4.6f}, {3.0f, -7.0f, 5.0f, -1.0f, 5.5f}, {-1.8f, -5.6f, 4.5f, -0.9f, 2.6f},
                {2.2f, -5.4f, 3.5f, 1.0f, 0.9f}};

        /** The flame's base, inside the collar (head space; up is -y). */
        static final float BASE_Y = 1.2f;

        /**
         * One eye (his left; the right is the mirror): points along it from the inner end, {x, y (head space, up is -y),
         * width}. The first EYE_SLIT segments are the slit, slanting down toward the middle; the rest its tongue, turning
         * up and out off the outer end and closing to a point.
         */
        static final float[][] EYE = {
                {2.0f, -2.6f, 0.4f}, {2.55f, -2.8f, 0.6f}, {3.1f, -3.1f, 0.6f}, {3.55f, -3.4f, 0.45f},
                {4.15f, -3.85f, 0.4f}, {4.7f, -4.4f, 0.36f}, {5.1f, -5.0f, 0.3f}, {5.4f, -5.65f, 0.2f}, {5.55f, -6.3f, 0.0f}};
        static final int EYE_SLIT = 3;
        static final Vector3f Z = new Vector3f(0, 0, 1);

        /** The eye's colour at point i: the slit pure white, its tongue gold-white fading to a dim gold tip. */
        static int eyeCol(int i) {
            if (i <= EYE_SLIT) return 0xFFFFFFFF;
            float f = (i - EYE_SLIT) / (float) (EYE.length - 1 - EYE_SLIT);
            return FastColor.ARGB32.color(255, 255, (int) (240 - 70 * f), (int) (190 - 140 * f));
        }

        /**
         * A point on the outer flame's face at (x, y): the flame's own spine there (its lean and sway), and the front of its
         * surface at that height, just proud of it.
         */
        static void onFace(Vector3f out, float x, float y, float h, float lean, Flame fl, float t) {
            float hn = Mth.clamp((BASE_Y - y) / h, 0, 1);
            float r = fl.radius * bowl(hn);
            float cx = Mth.sin(t * 1.4f * fl.speed + fl.phase - hn * 2.0f) * 0.9f * hn * hn;
            float cz = fl.z + lean * hn * hn + Mth.sin(t * 1.1f * fl.speed + fl.phase * 1.7f) * 1.1f * hn * hn;
            float u = Mth.clamp(x / r, -0.92f, 0.92f);
            float depth = Mth.sqrt(Math.max(0, 1 - u * u)) * r * 0.95f * 1.03f; // the calm front still breathes 3%
            out.set(cx + u * r * WIDTH, y, cz - depth - 0.25f);
        }

        FlameLayer(RenderLayerParent<Fluchschutze, Model> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Fluchschutze f, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            if (f.isInvisible()) return;
            Model m = getParentModel();
            pose.pushPose();
            m.root.translateAndRotate(pose);
            m.body.translateAndRotate(pose);
            m.head.translateAndRotate(pose);
            float die = Mth.clamp(f.dying / Fluchschutze.EGG_AT, 0, 1);
            // staggered, his fire gutters; dying, it flares up to swallow him
            float low = die > 0 ? 0.6f + 1.1f * die * die : f.bodyPose() == Fluchschutze.POSE_STAGGER ? 0.6f : 1;
            drawFlame(pose, buffers, age, low, m.motion);
            pose.popPose();
        }

        /**
         * The whole flame head, in head space (the flame's base just under the head's pivot, up is -y): the nested flames,
         * the tongues and licks, the fire hair, the forehead licks and the eyes. {@code low} scales its height (guttering or
         * flaring), {@code motion} how far it streams back. Also worn: the Fell Bullet suit's helmet draws it on a player.
         */
        public static void drawFlame(PoseStack pose, MultiBufferSource buffers, float age, float low, float motion) {
            float t = age / 20f;
            PoseStack.Pose last = pose.last();
            Vector3f[][] ring = new Vector3f[RINGS + 1][SIDES + 1];
            for (Vector3f[] r : ring) for (int j = 0; j <= SIDES; j++) r[j] = new Vector3f();
            // two passes, one buffer at a time: the skins (lower halves), then the tongue tips (upper halves)
            for (int pass = 0; pass < 2; pass++) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(pass == 0 ? TORCH : TORCH_TIP));
                for (Flame fl : FLAMES) {
                    float h = fl.height * low * (1 + 0.06f * Mth.sin(t * 3.3f * fl.speed + fl.phase));
                    float lean = fl.lean * (1 + motion * 0.8f);
                    shell(ring, fl.radius, h, lean, fl.z, t, fl.phase, fl.speed, 1);
                    emit(vc, pass, last, ring, h, t * 0.9f * fl.speed + fl.phase * 0.37f, fl.heat, fl.phase, frame(age, fl.phase));
                }
                Flame outer = FLAMES[0];
                float oh = outer.height * low * (1 + 0.06f * Mth.sin(t * 3.3f * outer.speed + outer.phase));
                float olean = outer.lean * (1 + motion * 0.8f);
                for (Tongue tg : TONGUES) {
                    float th = tg.height * low * (1 + 0.12f * Mth.sin(t * 4.1f + tg.phase) + 0.06f * Mth.sin(t * 9.3f + tg.phase * 2));
                    shell(ring, tg.radius, th, tg.back * (1 + motion), 0, t, tg.phase, 1.25f, 0);
                    float rx = tg.x + Mth.sin(t * 1.4f + outer.phase - tg.hn * 2) * 0.9f * tg.hn * tg.hn;
                    float ry = BASE_Y - tg.hn * oh;
                    float rz = outer.z + olean * tg.hn * tg.hn + tg.dz;
                    for (int i = 0; i <= RINGS; i++) {
                        float hn = i / (float) RINGS;
                        // each leans off to its side, swaying on its own
                        float lean = (tg.side + Mth.sin(t * 2.6f + tg.phase) * 0.8f) * hn * hn;
                        for (Vector3f v : ring[i]) v.add(rx + lean, ry, rz);
                    }
                    emit(vc, pass, last, ring, th, t * 1.0f + tg.phase * 0.37f, tg.heat, tg.phase, frame(age, tg.phase));
                }
                // licks breaking off the top: each rises off the back of the crown, drifting back, shrinking as it burns out
                for (int i = 0; i < LICKS; i++) {
                    float life = (t * 0.55f + i / (float) LICKS) % 1f;
                    float ph = i * 1.9f;
                    float size = (1 - life) * low;
                    if (size < 0.08f) continue;
                    float x = Mth.sin(ph * 2.3f) * 1.8f, y = BASE_Y - 10.5f - life * 5.0f, z = 4.0f + life * 7.0f + Mth.cos(ph) * 0.8f;
                    shell(ring, 1.0f * size, 3.4f * size, 1.4f, 0, t, ph, 1.4f, 0);
                    for (Vector3f[] r : ring) for (Vector3f v : r) v.add(x, y + 3.4f * size * 0.5f, z);
                    emit(vc, pass, last, ring, 3.4f * size, t * 1.2f + ph, 0.75f * (0.6f + 0.4f * size), ph, frame(age, ph));
                }
            }
            // his fire hair: strands streaming back off the flame, waving like a flag, fraying at their ends
            int seg = 9;
            Vector3f[][] spines = new Vector3f[STRANDS.length][seg + 1];
            VertexConsumer hair = buffers.getBuffer(RenderType.entityCutoutNoCull(FLAME));
            Vector3f side = new Vector3f(), up = new Vector3f(), flow = new Vector3f();
            for (int k = 0; k < STRANDS.length; k++) {
                Strand st = STRANDS[k];
                flow.set(st.fx, st.fy, st.fz);
                side.set(-st.fz, 0, st.fx).normalize();
                flow.cross(side, up).normalize();
                float len = st.len * low * (1 + 0.1f * Mth.sin(t * 3.7f + st.phase)) * (1 + motion * 0.3f);
                for (int i = 0; i <= seg; i++) {
                    float sn = i / (float) seg, d = sn * len;
                    float wave = Mth.sin(t * 6.5f - sn * 5.5f + st.phase) * 1.1f * sn;
                    float lift = Mth.sin(t * 4.4f - sn * 4.0f + st.phase * 1.4f) * 0.9f * sn - sn * sn * 1.2f;
                    spines[k][i] = new Vector3f(st.x, st.y, st.z).add(flow.x * d, flow.y * d, flow.z * d)
                            .add(side.x * wave, side.y * wave, side.z * wave).add(up.x * lift, up.y * lift, up.z * lift);
                }
                ribbon(hair, last, spines[k], side, up, st.width, st.column / 8f, (st.column + 1) / 8f, len, t * 1.6f + st.phase, 0.55f, 0.92f, 0xFFFFFF, true);
            }
            {
                Flame face = FLAMES[0];
                float fh = face.height * low * (1 + 0.06f * Mth.sin(t * 3.3f * face.speed + face.phase));
                float flean = face.lean * (1 + motion * 0.8f);
                Vector3f[] lick = new Vector3f[seg + 1];
                for (int i = 0; i <= seg; i++) lick[i] = new Vector3f();
                for (float[] lk : FOREHEAD) {
                    float len = lk[2] * low * (1 + 0.15f * Mth.sin(t * 5.0f + lk[4]));
                    for (int i = 0; i <= seg; i++) {
                        float sn = i / (float) seg;
                        float x = lk[0] + Mth.sin(t * 4.0f + lk[4] - sn * 3.0f) * 0.5f * sn;
                        onFace(lick[i], x, lk[1] - sn * len, fh, flean, face, t);
                        // past the crown it lifts off and streams back
                        float over = Math.max(0, sn - 0.55f);
                        lick[i].add(0, -over * 1.5f, -0.15f * sn + over * over * len * 1.6f);
                    }
                    side.set(1, 0, 0);
                    up.set(0, 0, 1);
                    boolean dark = lk[3] < 0;
                    ribbon(hair, last, lick, side, up, Math.abs(lk[3]), 2 / 8f, 3 / 8f, len, t * 1.8f + lk[4],
                            dark ? 0.3f : 0.75f, dark ? 0.45f : 1.0f, 0xFFFFFF, true);
                }
            }
            VertexConsumer glow = buffers.getBuffer(RenderType.eyes(FLAME));
            float eu0 = 7 / 8f, eu1 = 1f;
            // gold veins along a few strands (the golden streaks in Yi Sang's E.G.O)
            for (int k = 0; k < STRANDS.length; k++)
                if (STRANDS[k].gold) {
                    Strand st = STRANDS[k];
                    side.set(-st.fz, 0, st.fx).normalize();
                    new Vector3f(st.fx, st.fy, st.fz).cross(side, up).normalize();
                    ribbon(glow, last, spines[k], side, up, 0.45f, eu0, eu1, st.len, t * 2.4f + st.phase, 0.25f, 0.6f, 0xFFC860, false);
                }
            // his eyes, drawn on the face of the outer flame so they ride it (it leans, sways and stretches; they follow):
            // each a white slit slanting down toward the middle that turns at its outer end into a gold-white tongue curling
            // up and out (the Stigmatize icon), mirrored exactly; white fire streams back off each along his head
            Flame face = FLAMES[0];
            float fh = face.height * low * (1 + 0.06f * Mth.sin(t * 3.3f * face.speed + face.phase));
            float flean = face.lean * (1 + motion * 0.8f);
            int eyeSeg = EYE.length - 1;
            Vector3f[] eye = new Vector3f[eyeSeg + 1];
            for (int i = 0; i <= eyeSeg; i++) eye[i] = new Vector3f();
            Vector3f[] spine = new Vector3f[seg + 1];
            for (int i = 0; i <= seg; i++) spine[i] = new Vector3f();
            for (int sx = -1; sx <= 1; sx += 2) {
                float ph = sx * 1.7f;
                for (int i = 0; i <= eyeSeg; i++) {
                    float[] e = EYE[i];
                    float flick = i >= EYE_SLIT ? (i - EYE_SLIT) / (float) (eyeSeg - EYE_SLIT) : 0;
                    // the tongue part sways and flickers; the slit holds still
                    float sway = flick * flick;
                    float ex = sx * (e[0] + sway * 0.35f * Mth.sin(t * 5.5f + ph - flick * 2)), ey = e[1] + sway * 0.45f * Mth.sin(t * 4.2f + ph * 2 - flick * 2.5f);
                    onFace(eye[i], ex, ey, fh, flean, face, t);
                }
                // the slit (solid white) and its tongue (gold, fading), one ribbon of varying width
                for (int i = 0; i < eyeSeg; i++) {
                    Vector3f a = eye[i], c = eye[i + 1];
                    Vector3f dir = new Vector3f(c).sub(a);
                    Vector3f across = new Vector3f(-dir.y, dir.x, 0).normalize(); // in the face's plane, across the line
                    float w0 = EYE[i][2] * 0.5f, w1 = EYE[i + 1][2] * 0.5f;
                    int c0 = eyeCol(i), c1 = eyeCol(i + 1);
                    boolean slit = i < EYE_SLIT;
                    float uu0 = slit ? 7.3f / 8f : eu0, uu1 = slit ? 7.7f / 8f : eu1; // the slit samples the solid middle of the white column
                    float v0 = slit ? 0.1f : i / 8f - t * 2.5f, v1 = slit ? 0.15f : (i + 1) / 8f - t * 2.5f;
                    quad(glow, last, a, c, across, w0, w1, uu0, uu1, v0, v1, c0, c1);
                    // a thin edge seen from the side
                    quad(glow, last, a, c, Z, w0 * 0.5f, w1 * 0.5f, uu0, uu1, v0, v1, c0, c1);
                }
                // white fire streaming back off the slit, from its outer end and its middle
                for (int k = 0; k < 2; k++) {
                    Vector3f root = eye[k == 0 ? eyeSeg - 1 : EYE_SLIT];
                    flow.set(sx * (0.5f - k * 0.15f), -0.2f - k * 0.1f, 1).normalize();
                    side.set(-flow.z, 0, flow.x).normalize();
                    flow.cross(side, up).normalize();
                    float len = (6.5f - k * 2.5f) * (1 + 0.15f * Mth.sin(t * 7.5f + ph + k)) * low;
                    for (int i = 0; i <= seg; i++) {
                        float sn = i / (float) seg, d = sn * len;
                        float wave = Mth.sin(t * 6.0f - sn * 4.0f + ph + k * 2) * 0.7f * sn;
                        float rise = Mth.sin(t * 4.2f - sn * 3.0f + ph * 1.3f) * 0.5f * sn - sn * sn * 0.8f;
                        spine[i].set(root).add(flow.x * d, flow.y * d, flow.z * d).add(side.x * wave, side.y * wave, side.z * wave)
                                .add(up.x * rise, up.y * rise, up.z * rise).add(0, 0, sn * sn * len * motion * 0.25f);
                    }
                    ribbon(glow, last, spine, side, up, 1.2f - k * 0.3f, eu0, eu1, len, t * 2.2f + ph + k, 0.95f, 0.2f, 0xFFF6E0, false);
                }
            }
        }

        /**
         * A ribbon along {@code spine}: two crossed strips (across {@code side} and {@code up}) tapering to its end, the
         * texture column scrolling along it, the brightness going from {@code b0} at the root to {@code b1} at the tip,
         * tinted {@code tint} (0xRRGGBB). {@code round}: full width most of the way (a flame strand) or straight taper.
         */
        static void ribbon(VertexConsumer vc, PoseStack.Pose last, Vector3f[] spine, Vector3f side, Vector3f up, float width, float u0, float u1,
                           float len, float scroll, float b0, float b1, int tint, boolean round) {
            int seg = spine.length - 1;
            float tr = (tint >> 16 & 255) / 255f, tg = (tint >> 8 & 255) / 255f, tb = (tint & 255) / 255f;
            for (int i = 0; i < seg; i++) {
                float s0 = i / (float) seg, s1 = (i + 1) / (float) seg;
                float w0 = width * 0.5f * (round ? Mth.sqrt(Math.max(0, 1 - s0 * s0)) : 1 - s0);
                float w1 = width * 0.5f * (round ? Mth.sqrt(Math.max(0, 1 - s1 * s1)) : 1 - s1);
                float v0 = s0 * len / 7f - scroll, v1 = s1 * len / 7f - scroll;
                float l0 = Mth.lerp(s0, b0, b1), l1 = Mth.lerp(s1, b0, b1);
                int c0 = FastColor.ARGB32.color(255, (int) (255 * l0 * tr), (int) (255 * l0 * tg), (int) (255 * l0 * tb));
                int c1 = FastColor.ARGB32.color(255, (int) (255 * l1 * tr), (int) (255 * l1 * tg), (int) (255 * l1 * tb));
                quad(vc, last, spine[i], spine[i + 1], side, w0, w1, u0, u1, v0, v1, c0, c1);
                quad(vc, last, spine[i], spine[i + 1], up, w0 * 0.75f, w1 * 0.75f, u0, u1, v0, v1, c0, c1);
            }
        }

        /**
         * One teardrop of fire into {@code ring}: rings up its height, each a wobbling ellipse round a spine that leans back
         * and sways. {@code base} 1 roots it in the collar; 0 centres it on the origin (the licks).
         */
        static void shell(Vector3f[][] ring, float radius, float h, float lean, float z0, float t, float phase, float speed, int base) {
            for (int i = 0; i <= RINGS; i++) {
                float hn = i / (float) RINGS;
                // narrow where it leaves the collar, widest about his eyes, closing to a point
                float r = radius * (base == 1 ? bowl(hn) : (float) Math.pow(Math.max(0, 1 - hn), 0.7) * (0.9f + 0.25f * Mth.sin(Mth.PI * Math.min(1, hn * 1.6f))));
                float cy = base == 1 ? BASE_Y - hn * h : -hn * h;
                float cx = Mth.sin(t * 1.4f * speed + phase - hn * 2.0f) * 0.9f * hn * hn;
                float cz = z0 + lean * hn * hn + Mth.sin(t * 1.1f * speed + phase * 1.7f) * 1.1f * hn * hn;
                for (int j = 0; j <= SIDES; j++) {
                    float th = j / (float) SIDES * Mth.TWO_PI;
                    // ripples climbing its sides
                    float band = Math.max(0, 1 - Math.abs(hn - 0.38f) / 0.16f); // the eyes' height
                    float calm = 1 - 0.85f * Math.max(0, Mth.cos(th)) * (base == 1 ? band : 1); // th 0 is his face
                    float wob = 1 + calm * (0.14f * Mth.sin(3 * th + t * 4.5f * speed - hn * 7 + phase) + 0.08f * Mth.sin(5 * th - t * 6.5f * speed + hn * 9 + phase * 2)
                            + 0.05f * Mth.sin(7 * th + t * 9 * speed - hn * 12));
                    ring[i][j].set(cx + Mth.sin(th) * r * wob * (base == 1 ? WIDTH : 1), cy, cz - Mth.cos(th) * r * wob * 0.95f);
                }
            }
        }

        /** Which tongue frame a flame shows now (each flame on its own clock, a new frame every few ticks). */
        /**
         * The flame's width up its height (times its radius): it leaves the collar at about half and flares out like a
         * bowl, fast at first and then nearly straight up, widest at its open top, where the tongue frames fray it.
         */
        static float bowl(float hn) {
            float k = 1 - hn;
            return 0.3f + 0.85f * (1 - k * k); // narrow inside the collar, so the cloth wraps it
        }

        static int frame(float age, float phase) {
            return Math.floorMod((int) (age / 2.5f + phase * 3), 4);
        }

        /**
         * The shell's quads. The lower half wears the skin, wrapping twice and scrolling up; the upper half the tongue
         * frame, opaque where it meets the skin and breaking into tongues toward the tip.
         */
        static void emit(VertexConsumer out, int pass, PoseStack.Pose last, Vector3f[][] ring, float h, float scroll, float heat, float phase, int frame) {
            int half = RINGS / 2;
            for (int i = pass == 0 ? 0 : half; i < (pass == 0 ? half : RINGS); i++) {
                float h0 = i / (float) RINGS, h1 = (i + 1) / (float) RINGS;
                int c0 = col(h0, heat), c1 = col(h1, heat);
                boolean top = i >= half;
                float v0 = top ? 1 - (i - half) / (float) (RINGS - half) : -(h0 * h / 9f + scroll);
                float v1 = top ? 1 - (i + 1 - half) / (float) (RINGS - half) : -(h1 * h / 9f + scroll);
                for (int j = 0; j < SIDES; j++) {
                    float u0, u1;
                    if (top) {
                        int k = j % (SIDES / 2);
                        u0 = (frame + k / (SIDES / 2f)) / 4f;
                        u1 = (frame + (k + 1) / (SIDES / 2f)) / 4f;
                    } else {
                        u0 = j / (float) SIDES * 2 + phase * 0.1f;
                        u1 = (j + 1) / (float) SIDES * 2 + phase * 0.1f;
                    }
                    v(out, last, ring[i][j], u0, v0, c0);
                    v(out, last, ring[i][j + 1], u1, v0, c0);
                    v(out, last, ring[i + 1][j + 1], u1, v1, c1);
                    v(out, last, ring[i + 1][j], u0, v1, c1);
                }
            }
        }

        /** Darker at the root, hotter up its body. */
        static int col(float hn, float heat) {
            int c = (int) (255 * Math.min(1, (0.55f + 0.45f * Mth.sin(Mth.PI * Math.min(1, hn * 1.4f))) * heat));
            return FastColor.ARGB32.color(255, c, c, c);
        }

        static void quad(VertexConsumer vc, PoseStack.Pose last, Vector3f a, Vector3f c, Vector3f across, float w0, float w1, float u0, float u1, float v0, float v1, int c0, int c1) {
            v(vc, last, a.x - across.x * w0, a.y - across.y * w0, a.z - across.z * w0, u0, v0, c0);
            v(vc, last, a.x + across.x * w0, a.y + across.y * w0, a.z + across.z * w0, u1, v0, c0);
            v(vc, last, c.x + across.x * w1, c.y + across.y * w1, c.z + across.z * w1, u1, v1, c1);
            v(vc, last, c.x - across.x * w1, c.y - across.y * w1, c.z - across.z * w1, u0, v1, c1);
        }

        static void v(VertexConsumer vc, PoseStack.Pose last, Vector3f p, float u, float v, int col) {
            v(vc, last, p.x, p.y, p.z, u, v, col);
        }

        static void v(VertexConsumer vc, PoseStack.Pose last, float x, float y, float z, float u, float v, int col) {
            vc.addVertex(last, x / 16f, y / 16f, z / 16f).setColor(col).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(last, 0, -1, 0);
        }
    }
}
