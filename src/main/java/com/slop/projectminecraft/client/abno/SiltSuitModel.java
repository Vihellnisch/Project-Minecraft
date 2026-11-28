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
 * Blind Obsession's uniform, worn, in two layers (as Smile's): painted on the body a black shirt and a teal tie, black sleeves and
 * gloves; over it Ishmael's admiral's jacket, worn open over a black waistcoat, teal shirt, tie and chain, to the knees in four panels
 * that follow the legs, teal-fringed epaulettes on the shoulders. On the head the peaked cap: a teal band with its emblem, a wide black crown, a glossy brim tipped down.
 * Texture: models/armor/blind_obsession_layer_1.png (128x64 laid out, painted at 2x; tools/gen_silt_gear.py), and its glow copy.
 */
public class SiltSuitModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("blind_obsession_suit"), "main");
    public static final ModelLayerLocation SLIM = new ModelLayerLocation(ProjectMinecraft.id("blind_obsession_suit"), "slim");
    static final CubeDeformation SKIN = new CubeDeformation(0.03f), COAT = new CubeDeformation(0.55f), SLEEVE = new CubeDeformation(0.45f);
    private final ModelPart skirtBack, skirtFront, skirtRight, skirtLeft;

    public SiltSuitModel(ModelPart root) {
        super(root);
        skirtBack = body.getChild("skirt_back");
        skirtFront = body.getChild("skirt_front");
        skirtRight = body.getChild("skirt_right");
        skirtLeft = body.getChild("skirt_left");
    }

    public static LayerDefinition create(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // the cap, worn a little tilted: its band snug round the top of the head, the crown over it, the brim out front tipped down
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition cap = head.addOrReplaceChild("cap", CubeListBuilder.create(), PartPose.offsetAndRotation(0, -8, 0, -0.06f, 0, 0.11f));
        cap.addOrReplaceChild("cap_band", CubeListBuilder.create().texOffs(0, 44).addBox(-4, -1.1f, -4, 8, 2, 8, new CubeDeformation(0.25f)), PartPose.ZERO);
        cap.addOrReplaceChild("cap_top", CubeListBuilder.create().texOffs(40, 44).addBox(-5, -2.9f, -5.4f, 10, 2, 10, new CubeDeformation(0.0f)),
                PartPose.rotation(-0.06f, 0, 0));
        cap.addOrReplaceChild("cap_brim", CubeListBuilder.create().texOffs(84, 44).addBox(-4, 0, -3.6f, 8, 1, 4, new CubeDeformation(-0.12f)),
                PartPose.offsetAndRotation(0, 0.55f, -4.15f, 0.34f, 0, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, 0, -2, 8, 12, 4, SKIN), PartPose.ZERO);
        body.addOrReplaceChild("coat", CubeListBuilder.create().texOffs(24, 0).addBox(-4, 0, -2, 8, 12, 4, COAT), PartPose.ZERO);
        CubeDeformation thinZ = new CubeDeformation(0.55f, 0, -0.3f), thinX = new CubeDeformation(-0.3f, 0, 0.55f);
        body.addOrReplaceChild("skirt_back", CubeListBuilder.create().texOffs(0, 16).addBox(-4, 0, 0, 8, 8, 1, thinZ), PartPose.offset(0, 12, 1.85f));
        body.addOrReplaceChild("skirt_front", CubeListBuilder.create().texOffs(0, 32).addBox(-4, 0, 0, 8, 8, 1, thinZ), PartPose.offset(0, 12, -2.85f));
        body.addOrReplaceChild("skirt_right", CubeListBuilder.create().texOffs(24, 16).addBox(-1, 0, -2, 1, 8, 4, thinX), PartPose.offset(-3.85f, 12, 0));
        body.addOrReplaceChild("skirt_left", CubeListBuilder.create().texOffs(40, 16).addBox(0, 0, -2, 1, 8, 4, thinX), PartPose.offset(3.85f, 12, 0));
        int w = slim ? 3 : 4;
        float rx = slim ? -2 : -3;
        PartDefinition right = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(96, 0).addBox(rx, -2, -2, w, 12, 4, SKIN), PartPose.offset(-5, slim ? 2.5f : 2, 0));
        right.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(64, 0).addBox(rx, -2, -2, w, 10, 4, SLEEVE), PartPose.ZERO);
        // the epaulettes: a board on the shoulder, its fringe hanging over the outside of the arm
        right.addOrReplaceChild("epaulette", CubeListBuilder.create().texOffs(108, 32).addBox(rx - 0.6f, -3.1f, -2.5f, 5, 1, 5, new CubeDeformation(0.05f))
                .texOffs(108, 38).addBox(rx - 1.25f, -2.6f, -2.5f, 1, 3, 5, new CubeDeformation(0.02f)), PartPose.ZERO);
        PartDefinition left = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(96, 16).addBox(-1, -2, -2, w, 12, 4, SKIN), PartPose.offset(5, slim ? 2.5f : 2, 0));
        left.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(64, 16).addBox(-1, -2, -2, w, 10, 4, SLEEVE), PartPose.ZERO);
        left.addOrReplaceChild("epaulette", CubeListBuilder.create().texOffs(108, 32).mirror().addBox(-1 + w - 4.4f, -3.1f, -2.5f, 5, 1, 5, new CubeDeformation(0.05f))
                .texOffs(108, 38).mirror().addBox(-1 + w + 0.25f, -2.6f, -2.5f, 1, 3, 5, new CubeDeformation(0.02f)), PartPose.ZERO);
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
