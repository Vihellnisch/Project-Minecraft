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
 * The Magic Bullet suit, worn, in two layers. Under it, painted flat on the body like a skin: a white shirt, a black tie, a
 * grey waistcoat and a black belt with a gold buckle, and grey trousers (the wearer's own outer skin layer is hidden while
 * it's worn, see AbnoGearClient). Over it, a thin navy coat trimmed gold: open down the front with lapels, gold at the
 * shoulders, sleeves ending in gold-banded cuffs, and slim knee-length panels (front, sides, back) that follow the legs.
 * {@link #SLIM} is the same for slim-armed skins. Texture: models/armor/magic_bullet_layer_1.png, laid out as 128x64 but painted
 * at 256x128 (two pixels per unit) for the finer detail.
 */
public class MagicBulletCoatModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("magic_bullet_coat"), "main");
    public static final ModelLayerLocation SLIM = new ModelLayerLocation(ProjectMinecraft.id("magic_bullet_coat"), "slim");
    /** Under the coat: just over the skin. The coat: just over the skin's outer layer. */
    static final CubeDeformation SKIN = new CubeDeformation(0.02f), COAT = new CubeDeformation(0.3f), SLEEVE = new CubeDeformation(0.28f);
    private final ModelPart skirtBack, skirtRight, skirtLeft, frontRight, frontLeft;

    public MagicBulletCoatModel(ModelPart root) {
        super(root);
        skirtBack = body.getChild("skirt_back");
        skirtRight = body.getChild("skirt_right");
        skirtLeft = body.getChild("skirt_left");
        frontRight = body.getChild("skirt_front_right");
        frontLeft = body.getChild("skirt_front_left");
    }

    public static LayerDefinition create() {
        return create(false);
    }

    public static LayerDefinition createSlim() {
        return create(true);
    }

    static LayerDefinition create(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        // the waistcoat on the skin, and the coat round it (its front is see-through where it's open)
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, 0, -2, 8, 12, 4, SKIN)
                .texOffs(24, 0).addBox(-4, 0, -2, 8, 12, 4, COAT), PartPose.ZERO);
        // the lapels: thin triangles standing off the chest, wide at the shoulder, down to a point at the opening
        CubeDeformation lapel = new CubeDeformation(0.05f, 0, -0.35f);
        body.addOrReplaceChild("lapels", CubeListBuilder.create()
                .texOffs(48, 0).addBox(-4.2f, -0.2f, 0, 2, 5, 1, lapel)
                .texOffs(56, 0).addBox(2.2f, -0.2f, 0, 2, 5, 1, lapel), PartPose.offset(0, 0, -3.0f));
        // the coat below the waist: thin panels close to the legs
        CubeDeformation thinZ = new CubeDeformation(0.1f, 0, -0.3f);
        body.addOrReplaceChild("skirt_back", CubeListBuilder.create().texOffs(0, 16).addBox(-4.5f, 0, 0, 9, 8, 1, thinZ), PartPose.offset(0, 12, 2.0f));
        body.addOrReplaceChild("skirt_front_right", CubeListBuilder.create().texOffs(0, 32).addBox(-4.4f, 0, 0, 2, 8, 1, thinZ), PartPose.offset(0, 12, -2.9f));
        body.addOrReplaceChild("skirt_front_left", CubeListBuilder.create().texOffs(8, 32).addBox(2.4f, 0, 0, 2, 8, 1, thinZ), PartPose.offset(0, 12, -2.9f));
        CubeDeformation thinX = new CubeDeformation(-0.3f, 0, 0.25f);
        body.addOrReplaceChild("skirt_right", CubeListBuilder.create().texOffs(24, 16).addBox(-1, 0, -2.7f, 1, 8, 5, thinX), PartPose.offset(-4.0f, 12, 0));
        body.addOrReplaceChild("skirt_left", CubeListBuilder.create().texOffs(40, 16).addBox(0, 0, -2.7f, 1, 8, 5, thinX), PartPose.offset(4.0f, 12, 0));
        // the sleeves (the hand shows below the cuff)
        int w = slim ? 3 : 4, su = slim ? 88 : 64, cu = slim ? 104 : 64;
        CubeDeformation cuff = new CubeDeformation(0.42f, 0.1f, 0.42f), board = new CubeDeformation(0.3f, 0.05f, 0.3f);
        int bw = slim ? 4 : 5, bv = slim ? 56 : 48;
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(su, 0).addBox(slim ? -2 : -3, -2, -2, w, 9, 4, SLEEVE)
                .texOffs(cu, 32).addBox(slim ? -2 : -3, 4.5f, -2, w, 3, 4, cuff)
                .texOffs(64, bv).addBox(slim ? -2.5f : -3.5f, -2.55f, -2.5f, bw, 1, 5, board), PartPose.offset(-5, slim ? 2.5f : 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(su, 16).addBox(-1, -2, -2, w, 9, 4, SLEEVE)
                .texOffs(slim ? 104 : 84, slim ? 40 : 32).addBox(-1, 4.5f, -2, w, 3, 4, cuff)
                .texOffs(88, bv).addBox(-1.5f, -2.55f, -2.5f, bw, 1, 5, board), PartPose.offset(5, slim ? 2.5f : 2, 0));
        // the trousers, on the skin
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 48).addBox(-2, 0, -2, 4, 12, 4, SKIN), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48).addBox(-2, 0, -2, 4, 12, 4, SKIN), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** It is a chestplate, but the trousers and the coat's panels cover the legs: the legs are always drawn, and the panels follow them. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
        if (body.visible) {
            rightLeg.visible = true;
            leftLeg.visible = true;
        }
        float r = rightLeg.xRot, l = leftLeg.xRot;
        frontRight.xRot = Math.min(-0.03f, r);
        frontLeft.xRot = Math.min(-0.03f, l);
        skirtBack.xRot = Math.max(0.05f, Math.max(r, l));
        skirtRight.xRot = r * 0.6f;
        skirtLeft.xRot = l * 0.6f;
        skirtRight.zRot = 0.04f;
        skirtLeft.zRot = -0.04f;
        super.renderToBuffer(pose, vc, light, overlay, color);
    }
}
