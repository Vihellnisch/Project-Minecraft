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
 * Smile's suit, worn, in two layers (as Fourth Match Flame's). Under it, painted on the body like a skin: the black suit of an L
 * Corp employee, the white shirt and the red tie, black sleeves and gloves. Over it, a heavy black coat of fused fibres studded
 * with familiar white faces: closed but for a V at the throat where the tie shows, its sleeves to the wrist, its skirt to the
 * knees in four panels that follow the legs. Texture: models/armor/smile_layer_1.png, laid out as 128x64 and painted at 256x128
 * (tools/gen_mountain_gear.py).
 */
public class SmileSuitModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("smile_suit"), "main");
    public static final ModelLayerLocation SLIM = new ModelLayerLocation(ProjectMinecraft.id("smile_suit"), "slim");
    static final CubeDeformation SKIN = new CubeDeformation(0.03f), COAT = new CubeDeformation(0.55f), SLEEVE = new CubeDeformation(0.45f);
    private final ModelPart skirtBack, skirtFront, skirtRight, skirtLeft;

    public SmileSuitModel(ModelPart root) {
        super(root);
        skirtBack = body.getChild("skirt_back");
        skirtFront = body.getChild("skirt_front");
        skirtRight = body.getChild("skirt_right");
        skirtLeft = body.getChild("skirt_left");
    }

    public static LayerDefinition create(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, 0, -2, 8, 12, 4, SKIN), PartPose.ZERO);
        body.addOrReplaceChild("coat", CubeListBuilder.create().texOffs(24, 0).addBox(-4, 0, -2, 8, 12, 4, COAT), PartPose.ZERO);
        // the skirt to the knees: panels flush with the coat above (its sides at x 4.55, its back and front at z 2.55)
        CubeDeformation thinZ = new CubeDeformation(0.55f, 0, -0.3f), thinX = new CubeDeformation(-0.3f, 0, 0.55f);
        body.addOrReplaceChild("skirt_back", CubeListBuilder.create().texOffs(0, 16).addBox(-4, 0, 0, 8, 8, 1, thinZ), PartPose.offset(0, 12, 1.85f));
        body.addOrReplaceChild("skirt_front", CubeListBuilder.create().texOffs(0, 32).addBox(-4, 0, 0, 8, 8, 1, thinZ), PartPose.offset(0, 12, -2.85f));
        body.addOrReplaceChild("skirt_right", CubeListBuilder.create().texOffs(24, 16).addBox(-1, 0, -2, 1, 8, 4, thinX), PartPose.offset(-3.85f, 12, 0));
        body.addOrReplaceChild("skirt_left", CubeListBuilder.create().texOffs(40, 16).addBox(0, 0, -2, 1, 8, 4, thinX), PartPose.offset(3.85f, 12, 0));
        int w = slim ? 3 : 4;
        float rx = slim ? -2 : -3;
        PartDefinition right = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(96, 0).addBox(rx, -2, -2, w, 12, 4, SKIN), PartPose.offset(-5, slim ? 2.5f : 2, 0));
        right.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(64, 0).addBox(rx, -2, -2, w, 10, 4, SLEEVE), PartPose.ZERO);
        PartDefinition left = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(96, 16).addBox(-1, -2, -2, w, 12, 4, SKIN), PartPose.offset(5, slim ? 2.5f : 2, 0));
        left.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(64, 16).addBox(-1, -2, -2, w, 10, 4, SLEEVE), PartPose.ZERO);
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** The skirt's panels follow the legs. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
        float r = rightLeg.xRot, l = leftLeg.xRot;
        skirtFront.xRot = Math.min(-0.03f, Math.min(r, l));
        skirtBack.xRot = Math.max(0.02f, Math.max(r, l));
        skirtRight.xRot = r * 0.6f;
        skirtLeft.xRot = l * 0.6f;
        super.renderToBuffer(pose, vc, light, overlay, color);
    }
}
