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
import net.minecraft.world.entity.LivingEntity;

/**
 * Fourth Match Flame's suit, worn, in two layers (as the Magic Bullet suit). Under it, painted on the body like a skin: the
 * black suit of an L Corp employee, the white shirt and the red tie, black sleeves and black gloves. Over it, a thin white jacket
 * burnt with black and grey scribbles (thickest above the hands, round its edges and toward its hem, fading as they climb): open
 * down the front with lapels, its sleeves stopping at the wrist so the black hands show, and short panels below the waist that
 * follow the legs. Texture: models/armor/fourth_match_layer_1.png, laid out as 128x64 and painted at 256x128 (tools/gen_scorched_gear.py).
 */
public class FourthMatchSuitModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("fourth_match_suit"), "main");
    public static final ModelLayerLocation SLIM = new ModelLayerLocation(ProjectMinecraft.id("fourth_match_suit"), "slim");
    static final CubeDeformation SKIN = new CubeDeformation(0.03f), COAT = new CubeDeformation(0.3f), SLEEVE = new CubeDeformation(0.3f);
    /** Tours: false draws only the suit under the jacket. */
    public static boolean jacket = true;
    private final ModelPart jacketBody, lapels, skirtBack, skirtRight, skirtLeft, frontRight, frontLeft, sleeveRight, sleeveLeft;

    public FourthMatchSuitModel(ModelPart root) {
        super(root);
        jacketBody = body.getChild("jacket");
        lapels = body.getChild("lapels");
        skirtBack = body.getChild("skirt_back");
        skirtRight = body.getChild("skirt_right");
        skirtLeft = body.getChild("skirt_left");
        frontRight = body.getChild("skirt_front_right");
        frontLeft = body.getChild("skirt_front_left");
        sleeveRight = rightArm.getChild("sleeve");
        sleeveLeft = leftArm.getChild("sleeve");
    }

    public static LayerDefinition create(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        // the suit on the skin, and the jacket round it (its front see-through where it's open)
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, 0, -2, 8, 12, 4, SKIN), PartPose.ZERO);
        body.addOrReplaceChild("jacket", CubeListBuilder.create().texOffs(24, 0).addBox(-4, 0, -2, 8, 12, 4, COAT), PartPose.ZERO);
        CubeDeformation lapel = new CubeDeformation(0.05f, 0, -0.35f);
        body.addOrReplaceChild("lapels", CubeListBuilder.create()
                .texOffs(48, 0).addBox(-4.2f, -0.2f, 0, 2, 5, 1, lapel)
                .texOffs(56, 0).addBox(2.2f, -0.2f, 0, 2, 5, 1, lapel), PartPose.offset(0, 0, -3.0f));
        // the jacket below the waist: thin panels flush with the jacket above (its sides at x 4.3, its back and front at z 2.3)
        body.addOrReplaceChild("skirt_back", CubeListBuilder.create().texOffs(0, 16).addBox(-4, 0, 0, 8, 6, 1, new CubeDeformation(0.3f, 0, -0.3f)), PartPose.offset(0, 12, 1.6f));
        CubeDeformation thinZ = new CubeDeformation(0, 0, -0.3f);
        body.addOrReplaceChild("skirt_front_right", CubeListBuilder.create().texOffs(0, 32).addBox(-4.3f, 0, 0, 2, 6, 1, thinZ), PartPose.offset(0, 12, -2.6f));
        body.addOrReplaceChild("skirt_front_left", CubeListBuilder.create().texOffs(8, 32).addBox(2.3f, 0, 0, 2, 6, 1, thinZ), PartPose.offset(0, 12, -2.6f));
        CubeDeformation thinX = new CubeDeformation(-0.3f, 0, 0.3f);
        body.addOrReplaceChild("skirt_right", CubeListBuilder.create().texOffs(24, 16).addBox(-1, 0, -2, 1, 6, 4, thinX), PartPose.offset(-3.6f, 12, 0));
        body.addOrReplaceChild("skirt_left", CubeListBuilder.create().texOffs(40, 16).addBox(0, 0, -2, 1, 6, 4, thinX), PartPose.offset(3.6f, 12, 0));
        // the arms: the suit's sleeve and the black glove on the skin, the jacket's sleeve over it down to the wrist
        int w = slim ? 3 : 4;
        float rx = slim ? -2 : -3;
        PartDefinition right = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(96, 0).addBox(rx, -2, -2, w, 12, 4, SKIN), PartPose.offset(-5, slim ? 2.5f : 2, 0));
        right.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(64, 0).addBox(rx, -2, -2, w, 9, 4, SLEEVE), PartPose.ZERO);
        PartDefinition left = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(96, 16).addBox(-1, -2, -2, w, 12, 4, SKIN), PartPose.offset(5, slim ? 2.5f : 2, 0));
        left.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(64, 16).addBox(-1, -2, -2, w, 9, 4, SLEEVE), PartPose.ZERO);
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** The jacket's panels follow the legs. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
        float r = rightLeg.xRot, l = leftLeg.xRot;
        frontRight.xRot = Math.min(-0.03f, r);
        frontLeft.xRot = Math.min(-0.03f, l);
        skirtBack.xRot = Math.max(0.02f, Math.max(r, l));
        skirtRight.xRot = r * 0.6f;
        skirtLeft.xRot = l * 0.6f;
        skirtRight.zRot = 0.0f;
        skirtLeft.zRot = 0.0f;
        for (ModelPart p : new ModelPart[]{jacketBody, lapels, skirtBack, skirtRight, skirtLeft, frontRight, frontLeft, sleeveRight, sleeveLeft}) p.visible = jacket;
        super.renderToBuffer(pose, vc, light, overlay, color);
    }
}
