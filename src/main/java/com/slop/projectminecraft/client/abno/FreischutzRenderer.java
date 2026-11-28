package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.Freischutz;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Der Freischütz, after the user's block-style turnaround of him (the head, hair, uniform, scarf and rifle) and the game's sprite
 * (the cape over his right shoulder, the legs of shadow turning to mist): a shadow in a grey military uniform (gold buttons, black belt
 * with a gold buckle, a gold chain), a blue scarf wrapped to the eyes and falling in a V over his chest, a blue cape
 * trimmed gold all round over his right shoulder and round his back, black hands, long legs of shadow turning to mist at the
 * shins, with curls of fog rising round his feet, a flame of black hair with navy glints, and two slanted,
 * burning blue eyes. He holds his long rifle (blue and gold) across his chest in his right hand; aiming, he levels it.
 *
 * Model space: the floor is at y 24, the hip at 0, the shoulders at -12, the head's top at -20, the hair's tips about -29.
 */
public class FreischutzRenderer extends MobRenderer<Freischutz, FreischutzRenderer.Model> {
    static final ResourceLocation SKIN = ProjectMinecraft.id("textures/entity/freischutz/freischutz.png"),
            EYES = ProjectMinecraft.id("textures/entity/freischutz/freischutz_eyes.png");
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("freischutz"), "main");

    public FreischutzRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(ctx.bakeLayer(LAYER)), 0.5f);
        addLayer(new Glow(this));
        addLayer(new RifleLayer(this, ctx.bakeLayer(AbnoGearClient.RIFLE_LAYER)));
    }

    @Override
    public ResourceLocation getTextureLocation(Freischutz f) {
        return SKIN;
    }

    // ------------------------------------------------------------------ the sheet (freischutz.png, 256x256)
    /*
     * Painted to the box layout where it matters (the torso: buttons, belt, buckle; the head: the eyes) and plain colour areas
     * elsewhere, so any box laid in them takes that colour: torso (0,0) for a 10x12x5 box; coat grey (30,0); shadow black
     * (64,0) 64x32; blue cloth (0,32) 64x32; gold for long edges (64,32) 8x48; gold for flat edges (72,32) 56x10; gun steel
     * (72,42) 4x48; gun gold (76,42) 12x16; the bullet's glow (104,42); mist fading downward (0,64) and upward (64,64); the head
     * (128,0) for an 8x8x8 box; hair (160,0) 96x48, black with navy glints; smoke
     * (128,48) 64x32, translucent shadow; haze (192,48) 64x32, fainter still; the egg's gem (128,80) 32x16, faceted blue.
     */
    static final int TORSO_U = 0, TORSO_V = 0, GREY_U = 30, GREY_V = 0, BLACK_U = 64, BLACK_V = 0, BLUE_U = 0, BLUE_V = 32,
            GOLD_U = 64, GOLD_V = 32, GOLDH_U = 72, GOLDH_V = 32, METAL_U = 72, METAL_V = 42, GG_U = 76, GG_V = 42, GLOW_U = 104, GLOW_V = 42,
            MIST_U = 0, MIST_V = 64, MISTUP_U = 64, MISTUP_V = 64, HEAD_U = 128, HEAD_V = 0, HAIR_U = 160, HAIR_V = 0,
            SMOKE_U = 128, SMOKE_V = 48, FAINT_U = 192, FAINT_V = 48, GEM_U = 128, GEM_V = 80, PALE_U = 160, PALE_V = 80;

    static CubeListBuilder box(int u, int v) {
        return CubeListBuilder.create().texOffs(u, v);
    }

    /** Where the rifle goes (along +y from the grip, up is -z): an empty part; RifleLayer draws the detailed rifle (GearModels) there. */
    static void rifle(PartDefinition parent, String name, PartPose pose) {
        parent.addOrReplaceChild(name, CubeListBuilder.create(), pose);
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // the legs: long shadow, thick and straight, the shins turning to mist that gathers round the ankles and pools on the floor
        root.addOrReplaceChild("right_leg", box(BLACK_U, BLACK_V).addBox(-1.9f, 0, -1.9f, 3.8f, 13.0f, 3.8f)
                .texOffs(MIST_U, MIST_V).addBox(-1.7f, 13.0f, -1.7f, 3.4f, 11.2f, 3.4f), PartPose.offset(-1.9f, 0, 0));
        root.addOrReplaceChild("left_leg", box(BLACK_U, BLACK_V).addBox(-1.9f, 0, -1.9f, 3.8f, 13.0f, 3.8f)
                .texOffs(MIST_U, MIST_V).addBox(-1.7f, 13.0f, -1.7f, 3.4f, 11.2f, 3.4f), PartPose.offset(1.9f, 0, 0));
        root.addOrReplaceChild("ankles", box(MIST_U, MIST_V).addBox(-3.6f, 16.5f, -2.4f, 7.2f, 4.0f, 4.8f)
                .texOffs(MIST_U, MIST_V).addBox(-4.6f, 20.0f, -3.2f, 9.2f, 3.4f, 6.4f), PartPose.ZERO);
        root.addOrReplaceChild("pool", box(MIST_U, MIST_V).addBox(-8.0f, 23.2f, -5.5f, 16, 0.8f, 11)
                .texOffs(BLACK_U, BLACK_V).addBox(-4.8f, 22.0f, -3.6f, 9.6f, 1.2f, 7.2f), PartPose.ZERO);
        // curls of fog rising round his feet: each a snaking column of shadow inside a fainter haze, thinning to its hook
        float[][] wisps = {{-7.6f, -2.6f, 0.4f, 1}, {7.4f, -2.2f, -0.5f, -1}, {-6.8f, 3.4f, 2.6f, -1}, {7.0f, 3.2f, -2.4f, 1}};
        float[][] curl = {{0, 0, 1.3f}, {0.6f, -1.1f, 1.1f}, {1.1f, -2.2f, 1.0f}, {0.9f, -3.3f, 0.9f}, {0.1f, -4.2f, 0.9f}, {-0.7f, -5.1f, 0.85f},
                {-1.0f, -6.2f, 0.8f}, {-0.6f, -7.2f, 0.75f}, {0.2f, -7.9f, 0.7f}, {1.0f, -7.8f, 0.65f}, {1.3f, -7.0f, 0.6f}};
        int n = 0;
        for (float[] w : wisps) {
            CubeListBuilder c = box(FAINT_U, FAINT_V).addBox(-2.0f, -1.2f, -1.8f, 4.0f, 1.2f, 3.6f);
            for (int i = 0; i < curl.length; i++) {
                float[] s = curl[i];
                float x = s[0] * w[3], sz = s[2], hz = sz * 1.8f;
                c.texOffs(i >= 8 ? FAINT_U : SMOKE_U, i >= 8 ? FAINT_V : SMOKE_V).addBox(x - sz / 2, s[1] - sz - 0.7f, -sz / 2, sz, sz + 0.25f, sz)
                        .texOffs(FAINT_U, FAINT_V).addBox(x - hz / 2, s[1] - sz / 2 - hz / 2 - 0.7f, -hz / 2, hz, hz, hz);
            }
            root.addOrReplaceChild("wisp" + n++, c, PartPose.offsetAndRotation(w[0], 24, w[1], 0, w[2], 0));
        }

        // the uniform: torso (hip at 0, shoulders at -12) and the coat's skirt, flaring a little, split at the front; the chain
        // looping from the belt down his right side
        PartDefinition body = root.addOrReplaceChild("body", box(TORSO_U, TORSO_V).addBox(-5, -12, -2.5f, 10, 12, 5)
                .texOffs(GREY_U, GREY_V).addBox(-5.2f, -0.5f, -2.7f, 10.4f, 3.0f, 5.4f)
                .texOffs(GREY_U, GREY_V).addBox(-5.6f, 2.5f, -2.9f, 11.2f, 3.6f, 5.8f)
                .texOffs(BLACK_U, BLACK_V).addBox(-0.15f, 0.2f, -3.0f, 0.3f, 5.9f, 0.2f), PartPose.ZERO);
        float[][] chain = {{-1.4f, -1.0f}, {-1.9f, -0.2f}, {-2.5f, 0.6f}, {-3.2f, 1.2f}, {-3.9f, 0.8f}, {-4.4f, 0.0f}, {-4.6f, -0.9f}};
        CubeListBuilder ch = box(GG_U, GG_V);
        for (float[] c : chain) ch.addBox(c[0] - 0.25f, c[1] - 0.25f, -0.2f, 0.5f, 0.5f, 0.35f);
        body.addOrReplaceChild("chain", ch, PartPose.offset(0, 0, -2.95f));

        // the head (a block, as big as the uniform is wide), the scarf wrapped up to the eyes, its collar on the shoulders
        PartDefinition head = body.addOrReplaceChild("head", box(HEAD_U, HEAD_V).addBox(-4, -8, -4, 8, 8, 8), PartPose.offset(0, -12, 0));
        head.addOrReplaceChild("scarf", box(BLUE_U, BLUE_V).addBox(-4.5f, -3.3f, -4.5f, 9.0f, 3.8f, 9.0f), PartPose.ZERO);

        // the hair: black flame. A cap and a ragged fringe over the brow, then tongues rising from the crown, leaning back and
        // licking outward at their tips; the ones behind lean back further, so from the side it sweeps back
        PartDefinition hair = head.addOrReplaceChild("hair", box(HAIR_U, HAIR_V).addBox(-4.4f, -9.2f, -4.4f, 8.8f, 2.4f, 8.8f)
                .texOffs(HAIR_U, HAIR_V).addBox(-4.0f, -12.0f, -3.4f, 8.0f, 3.2f, 7.6f)
                .texOffs(HAIR_U, HAIR_V).addBox(-3.2f, -14.2f, -2.2f, 6.4f, 2.4f, 6.4f)
                .texOffs(HAIR_U, HAIR_V).addBox(-4.4f, -7.0f, 3.6f, 8.8f, 5.6f, 1.0f)
                .texOffs(HAIR_U, HAIR_V).addBox(-4.6f, -7.2f, -3.2f, 0.8f, 3.4f, 7.0f)
                .texOffs(HAIR_U, HAIR_V).addBox(3.8f, -7.2f, -3.2f, 0.8f, 3.4f, 7.0f)
                .texOffs(HAIR_U, HAIR_V).addBox(-4.3f, -7.2f, -4.6f, 8.6f, 1.2f, 0.8f)
                .texOffs(HAIR_U, HAIR_V).addBox(-3.8f, -6.2f, -4.6f, 1.6f, 1.0f, 0.8f)
                .texOffs(HAIR_U, HAIR_V).addBox(-0.6f, -6.4f, -4.6f, 1.2f, 1.2f, 0.8f)
                .texOffs(HAIR_U, HAIR_V).addBox(2.2f, -6.1f, -4.6f, 1.6f, 0.9f, 0.8f), PartPose.ZERO);
        // tongues: {x, z, height, width, curl (tip toward + his left / - his right), lean back, roll}
        float[][] flames = {
                {0, -0.6f, 9.5f, 3.4f, 0.9f, -0.30f, 0},
                {-2.5f, -1.4f, 7.8f, 2.9f, -1.3f, -0.26f, -0.16f},
                {2.5f, -1.2f, 7.2f, 2.9f, 1.4f, -0.26f, 0.16f},
                {-1.3f, 1.6f, 8.4f, 3.1f, -0.7f, -0.48f, -0.05f},
                {1.6f, 1.8f, 7.8f, 3.1f, 1.0f, -0.52f, 0.05f},
                {-3.6f, 0.4f, 5.4f, 2.3f, -1.5f, -0.24f, -0.38f},
                {3.7f, 0.6f, 5.8f, 2.3f, 1.6f, -0.24f, 0.38f},
                {0.2f, 3.3f, 6.4f, 3.0f, 0.4f, -0.85f, 0},
                {-3.0f, 3.1f, 4.8f, 2.3f, -0.9f, -0.95f, -0.2f},
                {3.0f, 3.1f, 4.8f, 2.3f, 0.9f, -0.95f, 0.2f}};
        n = 0;
        for (float[] f : flames) {
            float h = f[2], w = f[3], cu = f[4];
            CubeListBuilder c = CubeListBuilder.create();
            float y = 0;
            for (int i = 0; i < 3; i++) {
                float seg = h * (i == 0 ? 0.42f : i == 1 ? 0.33f : 0.25f), sw = w * 1.35f * (1 - 0.3f * i), off = cu * (i * i) / 4f * 1.5f;
                c.texOffs(HAIR_U + i * 24, HAIR_V + (n % 3) * 14).addBox(off - sw / 2, y - seg, -sw / 2 + i * 0.2f, sw, seg + 0.6f, sw);
                y -= seg;
            }
            hair.addOrReplaceChild("flame" + n++, c, PartPose.offsetAndRotation(f[0], -8.6f, f[1], f[5], 0, f[6]));
        }

        // the scarf's ends falling over the chest in a V (gold along the lower edges), from each shoulder toward the middle
        body.addOrReplaceChild("drape_right", box(BLUE_U, BLUE_V).addBox(0, 0, 0, 6.8f, 2.8f, 0.9f)
                .texOffs(GOLD_U, GOLD_V).addBox(0, 2.8f, -0.05f, 6.8f, 0.5f, 1.0f), PartPose.offsetAndRotation(-5.6f, -12.2f, -3.35f, 0, 0, 0.52f));
        body.addOrReplaceChild("drape_left", box(BLUE_U, BLUE_V).addBox(-6.8f, 0, 0, 6.8f, 2.8f, 0.9f)
                .texOffs(GOLD_U, GOLD_V).addBox(-6.8f, 2.8f, -0.05f, 6.8f, 0.5f, 1.0f), PartPose.offsetAndRotation(5.6f, -12.2f, -3.35f, 0, 0, -0.52f));

        // the arms: grey sleeves, black hands (under the cape; the right comes out at the front to hold the rifle)
        PartDefinition rightArm = body.addOrReplaceChild("right_arm", box(GREY_U, GREY_V).addBox(-1.8f, -1, -1.8f, 3.6f, 9, 3.6f)
                .texOffs(BLACK_U, BLACK_V).addBox(-1.7f, 8, -1.7f, 3.4f, 3.4f, 3.4f), PartPose.offset(-6.6f, -11.2f, 0));
        PartDefinition leftArm = body.addOrReplaceChild("left_arm", box(GREY_U, GREY_V).addBox(-1.8f, -1, -1.8f, 3.6f, 9, 3.6f)
                .texOffs(BLACK_U, BLACK_V).addBox(-1.7f, 8, -1.7f, 3.4f, 3.4f, 3.4f), PartPose.offset(6.6f, -11.2f, 0));

        // the scarf's tail: a short mantle over the left shoulder, front and back, gold along its lower edge
        body.addOrReplaceChild("scarf_back", box(BLUE_U, BLUE_V).addBox(-3.0f, 0.0f, -0.5f, 7.0f, 5.5f, 1.0f)
                .texOffs(GOLDH_U, GOLDH_V).addBox(-3.0f, 5.5f, -0.55f, 7.0f, 0.5f, 1.1f), PartPose.offsetAndRotation(3.4f, -12.0f, 2.9f, 0.12f, 0, 0.14f));
        body.addOrReplaceChild("scarf_shoulder", box(BLUE_U, BLUE_V).addBox(-3.8f, -1.4f, -3.6f, 8.6f, 2.6f, 7.2f), PartPose.offsetAndRotation(4.0f, -12.2f, 0, 0, 0, 0.16f));

        // the cape over the right shoulder, one piece of cloth from a high collar (a gold clasp at its corner) down to the hem: it
        // sits on the shoulder and flares out in steps as it falls, its front edge one gold line from the collar to the hem, and it
        // carries on round his back; gold all round its edges, the hem and the back's end too. Pivot at the shoulder.
        PartDefinition cape = body.addOrReplaceChild("cape", box(BLUE_U, BLUE_V).addBox(-3.0f, -3.4f, -4.6f, 3.6f, 3.4f, 9.0f)
                .texOffs(BLUE_U, BLUE_V).addBox(-3.8f, -0.2f, -3.6f, 6.4f, 4.4f, 6.6f)
                .texOffs(GOLD_U, GOLD_V).addBox(2.4f, -0.4f, -3.75f, 0.7f, 4.6f, 0.8f)
                .texOffs(GOLD_U, GOLD_V).addBox(0.4f, -3.6f, -4.8f, 0.6f, 3.6f, 0.6f)
                .texOffs(GOLDH_U, GOLDH_V).addBox(-3.05f, -3.7f, -4.65f, 3.7f, 0.4f, 9.1f)
                .texOffs(GOLD_U, GOLD_V).addBox(0.1f, -3.0f, -5.0f, 1.1f, 1.1f, 0.6f)
                .texOffs(BLUE_U, BLUE_V).addBox(2.4f, -0.4f, 2.3f, 8.6f, 4.6f, 1.3f), PartPose.offset(-5.0f, -12.0f, 0));
        PartDefinition fall = cape.addOrReplaceChild("fall", box(BLUE_U, BLUE_V).addBox(-5.2f, 0, -3.7f, 7.8f, 6.0f, 6.8f)
                .texOffs(BLUE_U, BLUE_V).addBox(-6.6f, 6.0f, -3.8f, 9.2f, 6.0f, 7.0f)
                .texOffs(GOLD_U, GOLD_V).addBox(2.4f, 0, -3.85f, 0.7f, 6.0f, 0.8f)
                .texOffs(GOLD_U, GOLD_V).addBox(2.4f, 6.0f, -3.95f, 0.7f, 6.0f, 0.8f)
                .texOffs(BLUE_U, BLUE_V).addBox(2.4f, 0, 2.2f, 9.0f, 6.0f, 1.3f)
                .texOffs(BLUE_U, BLUE_V).addBox(2.4f, 6.0f, 2.3f, 9.6f, 6.0f, 1.4f)
                .texOffs(GOLD_U, GOLD_V).addBox(11.2f, 0, 2.15f, 0.4f, 6.0f, 1.4f)
                .texOffs(GOLD_U, GOLD_V).addBox(11.8f, 6.0f, 2.25f, 0.4f, 6.0f, 1.5f), PartPose.offset(0, 4.0f, 0));
        fall.addOrReplaceChild("hem", box(BLUE_U, BLUE_V).addBox(-7.8f, 0, -3.9f, 10.4f, 3.6f, 7.2f)
                .texOffs(GOLD_U, GOLD_V).addBox(2.4f, 0, -4.05f, 0.7f, 3.6f, 0.8f)
                .texOffs(BLUE_U, BLUE_V).addBox(2.4f, 0, 2.3f, 10.2f, 3.6f, 1.5f)
                .texOffs(GOLD_U, GOLD_V).addBox(12.4f, 0, 2.25f, 0.4f, 3.6f, 1.6f)
                .texOffs(GOLDH_U, GOLDH_V).addBox(-7.85f, 3.6f, -4.05f, 10.95f, 0.5f, 7.5f)
                .texOffs(GOLDH_U, GOLDH_V).addBox(2.4f, 3.6f, 2.25f, 10.4f, 0.5f, 1.6f), PartPose.offset(0, 12.0f, 0));

        // the rifle: held across the chest (muzzle up past the right shoulder, stock down by the left hip), or along the aiming arm
        rifle(body, "rifle_held", PartPose.offsetAndRotation(0.8f, -4.8f, -4.3f, -0.18f, 0.22f, 2.52f));
        rifle(rightArm, "rifle_aim", PartPose.offset(0, 10.5f, -0.4f));
        // a bullet glowing in the left hand (when he means to fire)
        leftArm.addOrReplaceChild("bullet", box(GLOW_U, GLOW_V).addBox(-0.5f, -0.5f, -0.5f, 1, 1, 1), PartPose.offset(0, 12.6f, -2.3f));
        return LayerDefinition.create(mesh, 256, 256);
    }

    public static final class Model extends HierarchicalModel<Freischutz> {
        final ModelPart root, body, head, rightArm, leftArm, cape, fall, hem, scarfBack, rifleHeld, rifleAim, bullet, pool, ankles;
        final List<ModelPart> wisps = new ArrayList<>();

        Model(ModelPart root) {
            super(RenderType::entityTranslucent);
            this.root = root;
            body = root.getChild("body");
            head = body.getChild("head");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            cape = body.getChild("cape");
            fall = cape.getChild("fall");
            hem = fall.getChild("hem");
            rifleHeld = body.getChild("rifle_held");
            rifleAim = rightArm.getChild("rifle_aim");
            bullet = leftArm.getChild("bullet");
            pool = root.getChild("pool");
            ankles = root.getChild("ankles");
            scarfBack = body.getChild("scarf_back");
            for (int i = 0; i < 4; i++) wisps.add(root.getChild("wisp" + i));
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Freischutz f, float limb, float limbAmount, float age, float headYaw, float headPitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            head.yRot = headYaw * Mth.DEG_TO_RAD * 0.8f;
            head.xRot = headPitch * Mth.DEG_TO_RAD;
            float breathe = Mth.sin(age * 0.05f);
            body.y += breathe * 0.25f;
            cape.zRot = 0.04f + breathe * 0.02f;
            fall.xRot = Mth.sin(age * 0.045f + 0.6f) * 0.03f;
            hem.xRot = Mth.sin(age * 0.05f + 1.4f) * 0.03f;
            scarfBack.xRot += Mth.sin(age * 0.06f + 1.0f) * 0.06f;
            // the smoke at his feet curls and sways
            for (int i = 0; i < wisps.size(); i++) {
                ModelPart w = wisps.get(i);
                w.zRot = Mth.sin(age * 0.07f + i * 1.7f) * 0.12f;
                w.yRot += Mth.sin(age * 0.03f + i) * 0.4f;
            }
            ankles.xScale = ankles.zScale = 1.0f + Mth.sin(age * 0.06f) * 0.08f;
            pool.xScale = pool.zScale = 1.0f + Mth.sin(age * 0.045f + 1.3f) * 0.07f;
            boolean aim = f.bodyPose() == Freischutz.POSE_AIM;
            rifleHeld.visible = !aim;
            rifleAim.visible = aim;
            bullet.visible = aim;
            switch (f.bodyPose()) {
                case Freischutz.POSE_AIM -> {
                    // levelled at the shoulder along his gaze; the left hand, bullet in it, toward the barrel
                    rightArm.xRot = -Mth.HALF_PI + head.xRot;
                    rightArm.yRot = head.yRot - 0.08f;
                    leftArm.xRot = -Mth.HALF_PI + head.xRot + 0.15f;
                    leftArm.yRot = head.yRot + 0.6f;
                    cape.zRot = 0.1f;
                }
                case Freischutz.POSE_STAGGER -> {
                    body.xRot = 0.35f;
                    head.xRot = 0.55f;
                    leftArm.xRot = -0.2f;
                }
                default -> {
                    // the right hand, out from under the cape, at his chest holding the rifle across him; the left hangs
                    rightArm.xRot = -0.72f + breathe * 0.02f;
                    rightArm.yRot = -0.98f;
                    leftArm.xRot = breathe * 0.02f;
                }
            }
        }
    }

    /** His rifle: the same detailed one the player extracts (GearModels), across his chest or along his aiming arm. */
    static final class RifleLayer extends RenderLayer<Freischutz, Model> {
        final ModelPart rifle;

        RifleLayer(RenderLayerParent<Freischutz, Model> parent, ModelPart rifle) {
            super(parent);
            this.rifle = rifle;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Freischutz f, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            if (f.isInvisible()) return;
            Model m = getParentModel();
            pose.pushPose();
            m.root.translateAndRotate(pose);
            m.body.translateAndRotate(pose);
            if (m.rifleAim.visible) {
                m.rightArm.translateAndRotate(pose);
                m.rifleAim.translateAndRotate(pose);
            } else m.rifleHeld.translateAndRotate(pose);
            pose.scale(GearModels.RIFLE_SCALE, GearModels.RIFLE_SCALE, GearModels.RIFLE_SCALE);
            rifle.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GearModels.RIFLE)), light, LivingEntityRenderer.getOverlayCoords(f, 0));
            pose.popPose();
        }
    }

    /** His eyes, burning (a slow flicker), and the bullet's glow in his hand (the eye sheet is dark everywhere else). */
    static final class Glow extends RenderLayer<Freischutz, Model> {
        Glow(RenderLayerParent<Freischutz, Model> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Freischutz f, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            if (f.isInvisible()) return;
            int a = (int) (255 * (0.85f + 0.15f * Mth.sin(age * 0.3f)));
            VertexConsumer eyes = buffers.getBuffer(RenderType.eyes(EYES));
            getParentModel().root().render(pose, eyes, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, a, a, a));
        }
    }
}
