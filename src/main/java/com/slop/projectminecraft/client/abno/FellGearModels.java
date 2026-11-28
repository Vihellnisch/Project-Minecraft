package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The Fell Bullet gear, as Yi Sang wears it in his N Corp. E.G.O (his identity's sprites are the reference):
 * <ul>
 * <li>the rifle: his long, dark-wooded rifle with a box magazine under the receiver and a suppressor on the muzzle, built
 * at 2x and run along +y from the grip, the bolt its own part (worked after every shot);</li>
 * <li>the scarf (the suit's head piece, {@link Scarf}): dark wool wound round the neck and up over the mouth, its tail
 * hanging down behind;</li>
 * <li>the greatcoat (the suit's body, {@link Coat}): long, dark brown and tattered, the collar turned up, open over a black
 * shirt and belt, a small red pendant on the chest, black gloves, dark trousers with a strap round the thigh and boots, the
 * skirts down to the calves following the legs;</li>
 * <li>the gifts worn: the pendant on its chain, the bandolier across the chest.</li>
 * </ul>
 * The suit's sheet is models/armor/fell_bullet_layer_1.png (128x64 laid out, painted at 256x128); the rifle's
 * entity/fluchschutze/fell_rifle.png (64x64 at 128x128). Both painted by tools/gen_fell_gear.py.
 */
public final class FellGearModels {
    private FellGearModels() {}

    public static final ModelLayerLocation RIFLE = new ModelLayerLocation(ProjectMinecraft.id("fell_bullet_rifle"), "main"),
            COAT = new ModelLayerLocation(ProjectMinecraft.id("fell_bullet_coat"), "main"),
            COAT_SLIM = new ModelLayerLocation(ProjectMinecraft.id("fell_bullet_coat"), "slim"),
            SCARF = new ModelLayerLocation(ProjectMinecraft.id("fell_bullet_helmet"), "main"),
            EMPTY = new ModelLayerLocation(ProjectMinecraft.id("fell_bullet_helmet"), "empty"),
            TRINKETS = new ModelLayerLocation(ProjectMinecraft.id("fell_trinkets"), "main");
    public static final ResourceLocation RIFLE_TEX = ProjectMinecraft.id("textures/entity/fluchschutze/fell_rifle.png"),
            TRINKETS_TEX = ProjectMinecraft.id("textures/entity/fluchschutze/trinkets.png");
    /** The rifle is built at 2x, like Magic Bullet: drawn at the same sizes. */
    public static final float ITEM_SCALE = 0.5f, BODY_SCALE = 0.33f;

    /**
     * His rifle along +y from the grip (y 0), at 2x, its sights facing -z: the butt and its plate, the wrist, the metal
     * receiver with the box magazine below it and the bolt on the right, the trigger guard, the long fore-end and the
     * handguard over the barrel, the bands, the barrel, the suppressor, the sights.
     */
    public static LayerDefinition createRifle() {
        MeshDefinition mesh = new MeshDefinition();
        CubeDeformation band = new CubeDeformation(0.15f);
        PartDefinition rifle = mesh.getRoot().addOrReplaceChild("rifle", CubeListBuilder.create()
                .texOffs(16, 0).addBox(-1.5f, -12, -1.6f, 3, 8, 3.5f)              // the wrist
                .texOffs(29, 0).addBox(-1.6f, -5, -2.2f, 3.2f, 10, 4)              // the receiver
                .texOffs(44, 0).addBox(-1.3f, -1, 1.8f, 2.6f, 5, 5)                // the box magazine
                .texOffs(44, 26).addBox(-0.5f, 4.2f, 1.8f, 1, 1, 3.4f)             // the trigger guard: front,
                .texOffs(44, 26).addBox(-0.5f, -3.6f, 1.8f, 1, 1, 3.4f)            // back
                .texOffs(0, 19).addBox(-1.5f, 5, -1.4f, 3, 26, 3.5f)               // the fore-end
                .texOffs(13, 19).addBox(-1.2f, 8, -2.6f, 2.4f, 18, 1.2f)           // the handguard over the barrel
                .texOffs(21, 19).addBox(-0.9f, 31, -2.2f, 1.8f, 14, 1.8f)          // the barrel
                .texOffs(29, 19).addBox(-1.5f, 45, -2.8f, 3, 12, 3)                // the suppressor
                .texOffs(41, 19).addBox(-1.7f, 10, -2.8f, 3.4f, 1, 4.6f, band)     // the bands
                .texOffs(41, 19).addBox(-1.7f, 24, -2.8f, 3.4f, 1, 4.6f, band)
                .texOffs(41, 19).addBox(-1.7f, 30, -2.6f, 3.4f, 1, 4.4f, band)
                .texOffs(52, 26).addBox(-0.5f, 43, -4, 1, 1.4f, 1.2f)              // the front sight
                .texOffs(52, 26).addBox(-1, 3, -3.6f, 2, 2, 1.4f),                 // the rear sight
                PartPose.ZERO);
        // the butt drops away from the wrist, its plate black
        rifle.addOrReplaceChild("butt", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1.5f, -14, -1.8f, 3, 14, 5)
                .texOffs(41, 34).addBox(-1.6f, -15, -1.9f, 3.2f, 1, 5.2f), PartPose.offsetAndRotation(0, -12, 0, -0.14f, 0, 0));
        // the bolt: its handle out to the right of the receiver
        rifle.addOrReplaceChild("bolt", CubeListBuilder.create()
                .texOffs(44, 32).addBox(0, -0.5f, -0.5f, 3.2f, 1, 1)
                .texOffs(52, 32).addBox(2.8f, -0.9f, -0.9f, 1.8f, 1.8f, 1.8f), PartPose.offset(1.4f, -2.5f, -1.2f));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** Works the bolt: {@code k} 0 home, 1 turned up and drawn fully back. */
    public static void bolt(ModelPart root, float k) {
        ModelPart b = root.getChild("rifle").getChild("bolt");
        b.y = -2.5f - 4.5f * Math.max(0, k * 1.4f - 0.4f);
        b.yRot = 0;
        b.zRot = 0;
        b.xRot = 0;
        b.zRot = -1.3f * Math.min(1, k * 2.5f);
    }

    /** The scarf, as a helmet: wound round the lower face and the neck, its tail down the back. */
    public static LayerDefinition createScarf() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-4.5f, -3.6f, -4.5f, 9, 3.6f, 9, new CubeDeformation(0.42f, 0.2f, 0.42f))
                .texOffs(36, 32).addBox(-3.5f, -0.2f, -3.5f, 7, 1.8f, 7, new CubeDeformation(0.25f)), PartPose.ZERO);
        head.addOrReplaceChild("scarf_tail", CubeListBuilder.create().texOffs(96, 32).addBox(-1.25f, 0, -0.4f, 2.5f, 7, 0.8f),
                PartPose.offsetAndRotation(1.6f, -1.2f, 5.0f, 0.18f, 0, -0.08f));
        for (String part : new String[]{"hat", "body", "right_arm", "left_arm", "right_leg", "left_leg"})
            root.addOrReplaceChild(part, CubeListBuilder.create(), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** Nothing: the helmet's own armour model (the scarf is drawn by FellGearClient.ScarfLayer, following the head). */
    public static LayerDefinition createEmpty() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        for (String part : new String[]{"head", "hat", "body", "right_arm", "left_arm", "right_leg", "left_leg"})
            root.addOrReplaceChild(part, CubeListBuilder.create(), PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16);
    }

    /** Swings the scarf's tail back as you move and against the head's tilt. */
    public static void scarfTail(ModelPart scarfHead, float headPitch) {
        scarfHead.getChild("scarf_tail").xRot = 0.18f + Coat.swing * 0.9f - headPitch * 0.8f + Mth.sin(Coat.flutter * 1.2f) * 0.05f;
    }

    /** The pendant (its chain round the neck, the locket on the chest) and the bandolier (front and back straps, its loops). */
    public static LayerDefinition createTrinkets() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition pendant = root.addOrReplaceChild("pendant", CubeListBuilder.create(), PartPose.ZERO);
        pendant.addOrReplaceChild("chain_r", CubeListBuilder.create().texOffs(0, 0).addBox(-0.2f, 0, -0.2f, 0.4f, 5.2f, 0.4f), PartPose.offsetAndRotation(-2.2f, -0.1f, -2.75f, 0, 0, -0.42f));
        pendant.addOrReplaceChild("chain_l", CubeListBuilder.create().texOffs(0, 0).addBox(-0.2f, 0, -0.2f, 0.4f, 5.2f, 0.4f), PartPose.offsetAndRotation(2.2f, -0.1f, -2.75f, 0, 0, 0.42f));
        pendant.addOrReplaceChild("chain_back", CubeListBuilder.create().texOffs(0, 0).addBox(-2.6f, -0.2f, -0.2f, 5.2f, 0.4f, 0.4f), PartPose.offset(0, -0.1f, 2.6f));
        pendant.addOrReplaceChild("locket", CubeListBuilder.create()
                .texOffs(4, 0).addBox(-1.1f, 0, -0.35f, 2.2f, 2.6f, 0.7f)
                .texOffs(4, 6).addBox(-0.6f, -0.6f, -0.2f, 1.2f, 0.6f, 0.4f), PartPose.offset(0, 4.6f, -2.95f));
        PartDefinition band = root.addOrReplaceChild("bandolier", CubeListBuilder.create(), PartPose.ZERO);
        float ang = 0.59f;
        PartDefinition front = band.addOrReplaceChild("strap_front", CubeListBuilder.create().texOffs(0, 10).addBox(-0.9f, -7.4f, -0.3f, 1.8f, 14.8f, 0.6f),
                PartPose.offsetAndRotation(0.2f, 6, -2.75f, 0, 0, -ang));
        band.addOrReplaceChild("strap_back", CubeListBuilder.create().texOffs(8, 10).addBox(-0.9f, -7.4f, -0.3f, 1.8f, 14.8f, 0.6f),
                PartPose.offsetAndRotation(0.2f, 6, 2.75f, 0, 0, ang));
        for (int i = 0; i < 7; i++) {
            if (i == 4) continue;
            front.addOrReplaceChild("round" + i, CubeListBuilder.create().texOffs(16, 10).addBox(-0.45f, -0.75f, -0.5f, 0.9f, 1.5f, 0.45f),
                    PartPose.offset(0, -5.4f + i * 1.75f, 0));
        }
        front.addOrReplaceChild("buckle", CubeListBuilder.create().texOffs(16, 14).addBox(-1.2f, -0.7f, -0.55f, 2.4f, 1.4f, 0.4f), PartPose.offset(0, 6.4f, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    /**
     * His greatcoat, as an armour model. On the skin: the black shirt, the belt, the dark trousers with the thigh strap and
     * boots; over it the coat (open down the middle of the chest), the turned-up collar, the red pendant, the sleeves with
     * their ragged cuffs and black gloves, and the long skirts (front, sides, back) down to the calves, torn at the hem.
     */
    public static class Coat extends HumanoidModel<LivingEntity> {
        /** How far the skirts swing out behind (radians), set before each player is drawn (FellGearClient). */
        public static float swing = 0.1f, flutter;
        private final ModelPart skirtBack, skirtRight, skirtLeft, frontRight, frontLeft;

        public Coat(ModelPart root) {
            super(root);
            skirtBack = body.getChild("skirt_back");
            skirtRight = body.getChild("skirt_right");
            skirtLeft = body.getChild("skirt_left");
            frontRight = body.getChild("skirt_front_right");
            frontLeft = body.getChild("skirt_front_left");
        }

        static final CubeDeformation SKIN = new CubeDeformation(0.02f), COAT = new CubeDeformation(0.32f), SLEEVE = new CubeDeformation(0.3f);

        public static LayerDefinition create(boolean slim) {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
            root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
            PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4, 0, -2, 8, 12, 4, SKIN)
                    .texOffs(24, 0).addBox(-4, 0, -2, 8, 12, 4, COAT), PartPose.ZERO);
            // the collar turned up round the neck, the red pendant on the left breast
            body.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(48, 0).addBox(-4.5f, -2.2f, -3, 9, 3, 6, new CubeDeformation(0.1f, 0, 0.1f)), PartPose.ZERO);
            body.addOrReplaceChild("brooch", CubeListBuilder.create().texOffs(78, 0).addBox(-0.5f, -0.7f, -0.3f, 1, 1.4f, 0.6f), PartPose.offset(2.2f, 3.4f, -2.45f));
            // the skirts: below the waist, close to the legs, down to the calves
            CubeDeformation thinZ = new CubeDeformation(0.12f, 0, -0.3f);
            body.addOrReplaceChild("skirt_back", CubeListBuilder.create().texOffs(0, 16).addBox(-4.5f, 0, 0, 9, 11, 1, thinZ), PartPose.offset(0, 12, 2.05f));
            body.addOrReplaceChild("skirt_front_right", CubeListBuilder.create().texOffs(20, 16).addBox(-4.45f, 0, 0, 2.6f, 11, 1, thinZ), PartPose.offset(0, 12, -2.95f));
            body.addOrReplaceChild("skirt_front_left", CubeListBuilder.create().texOffs(28, 16).addBox(1.85f, 0, 0, 2.6f, 11, 1, thinZ), PartPose.offset(0, 12, -2.95f));
            CubeDeformation thinX = new CubeDeformation(-0.3f, 0, 0.27f);
            body.addOrReplaceChild("skirt_right", CubeListBuilder.create().texOffs(36, 16).addBox(-1, 0, -2.7f, 1, 11, 5, thinX), PartPose.offset(-4.05f, 12, 0));
            body.addOrReplaceChild("skirt_left", CubeListBuilder.create().texOffs(48, 16).addBox(0, 0, -2.7f, 1, 11, 5, thinX), PartPose.offset(4.05f, 12, 0));
            // the sleeves (with the gloved hands painted below them) and their ragged cuffs
            int w = slim ? 3 : 4;
            CubeDeformation cuff = new CubeDeformation(0.45f, 0.05f, 0.45f);
            root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                    .texOffs(slim ? 96 : 64, 16).addBox(slim ? -2 : -3, -2, -2, w, 12, 4, SLEEVE)
                    .texOffs(slim ? 80 : 64, 32).addBox(slim ? -2 : -3, 5.2f, -2, w, 3, 4, cuff), PartPose.offset(-5, slim ? 2.5f : 2, 0));
            root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                    .texOffs(slim ? 110 : 80, 16).addBox(-1, -2, -2, w, 12, 4, SLEEVE)
                    .texOffs(slim ? 80 : 64, 32).addBox(-1, 5.2f, -2, w, 3, 4, cuff), PartPose.offset(5, slim ? 2.5f : 2, 0));
            // the trousers and boots on the skin, the strap round the right thigh
            root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 48).addBox(-2, 0, -2, 4, 12, 4, SKIN)
                    .texOffs(32, 48).addBox(-2, 2, -2, 4, 1.5f, 4, new CubeDeformation(0.25f)), PartPose.offset(-1.9f, 12, 0));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48).addBox(-2, 0, -2, 4, 12, 4, SKIN), PartPose.offset(1.9f, 12, 0));
            return LayerDefinition.create(mesh, 128, 64);
        }

        /** A chestplate that covers the legs too, the skirts following the legs and swinging out behind as you move. */
        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
            if (body.visible) {
                rightLeg.visible = true;
                leftLeg.visible = true;
            }
            float r = rightLeg.xRot, l = leftLeg.xRot;
            frontRight.xRot = Math.min(-0.03f, r);
            frontLeft.xRot = Math.min(-0.03f, l);
            skirtBack.xRot = Math.max(0.05f, Math.max(Math.max(r, l), swing * 0.7f)) + Mth.sin(flutter) * 0.03f * swing;
            skirtRight.xRot = r * 0.6f + swing * 0.3f;
            skirtLeft.xRot = l * 0.6f + swing * 0.3f;
            skirtRight.zRot = 0.04f;
            skirtLeft.zRot = -0.04f;
            super.renderToBuffer(pose, vc, light, overlay, color);
        }
    }
}
