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
 * Cavernous Wailing's suit, worn, in layers (as Blind Obsession's): painted on the body the black undersuit with the blue sash
 * wound round the chest and tied at the waist; over it a breastplate of the toad's rock plates (chest and shoulders, a ragged
 * edge), four rock tassets round the hips that follow the legs, rock vambraces, a rock pauldron of eyes on the right shoulder and a
 * blob of resin on the left, the sash's long tail down the right hip. On the head the crown, a ring of rock plates with eyes and
 * three plates standing up; on the feet rock boots splaying at the toes. Texture: models/armor/cavernous_wailing_layer_1.png
 * (128x64 laid out, painted at 2x; tools/gen_toad_gear.py), and its glow copy (the eyes, the resin).
 */
public class ToadSuitModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("cavernous_wailing_suit"), "main");
    public static final ModelLayerLocation SLIM = new ModelLayerLocation(ProjectMinecraft.id("cavernous_wailing_suit"), "slim");
    static final CubeDeformation SKIN = new CubeDeformation(0.03f), PLATE = new CubeDeformation(0.5f), SLEEVE = new CubeDeformation(0.42f);
    private final ModelPart tassetBack, tassetFront, tassetRight, tassetLeft, tail;

    public ToadSuitModel(ModelPart root) {
        super(root);
        tassetBack = body.getChild("tasset_back");
        tassetFront = body.getChild("tasset_front");
        tassetRight = body.getChild("tasset_right");
        tassetLeft = body.getChild("tasset_left");
        tail = body.getChild("sash_tail");
    }

    public static LayerDefinition create(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // the crown: a ring of plates round the head, three plates standing up out of it
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(0, 32).addBox(-4, -9.2f, -4, 8, 3, 8, new CubeDeformation(0.6f)), PartPose.ZERO);
        for (float[] sp : new float[][]{{-3.2f, -0.18f, -0.25f}, {-0.5f, 0, 0}, {2.2f, 0.18f, 0.25f}})
            head.addOrReplaceChild("spike_" + (int) (sp[0] * 10), CubeListBuilder.create().texOffs(32, 32).addBox(-1.5f, -3, -1, 3, 3, 2, new CubeDeformation(0.05f)),
                    PartPose.offsetAndRotation(sp[0] + 0.5f, -9.4f, -4.1f, -0.12f, sp[1], sp[2]));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, 0, -2, 8, 12, 4, SKIN), PartPose.ZERO);
        body.addOrReplaceChild("plates", CubeListBuilder.create().texOffs(24, 0).addBox(-4, 0, -2, 8, 12, 4, PLATE), PartPose.ZERO);
        CubeDeformation thinZ = new CubeDeformation(0.6f, 0, -0.3f), thinX = new CubeDeformation(-0.3f, 0, 0.6f);
        body.addOrReplaceChild("tasset_front", CubeListBuilder.create().texOffs(0, 16).addBox(-4, 0, 0, 8, 6, 1, thinZ), PartPose.offset(0, 11, -2.9f));
        body.addOrReplaceChild("tasset_back", CubeListBuilder.create().texOffs(0, 24).addBox(-4, 0, 0, 8, 6, 1, thinZ), PartPose.offset(0, 11, 1.9f));
        body.addOrReplaceChild("tasset_right", CubeListBuilder.create().texOffs(18, 16).addBox(-1, 0, -2, 1, 6, 4, thinX), PartPose.offset(-3.9f, 11, 0));
        body.addOrReplaceChild("tasset_left", CubeListBuilder.create().texOffs(28, 16).addBox(0, 0, -2, 1, 6, 4, thinX), PartPose.offset(3.9f, 11, 0));
        // the sash's tail, from the knot down the right hip
        body.addOrReplaceChild("sash_tail", CubeListBuilder.create().texOffs(110, 16).addBox(-1.5f, 0, -0.5f, 3, 10, 1, new CubeDeformation(-0.05f)),
                PartPose.offsetAndRotation(-2.6f, 10.5f, -3.0f, -0.05f, 0, 0.06f));
        int w = slim ? 3 : 4;
        float rx = slim ? -2 : -3;
        PartDefinition right = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(80, 0).addBox(rx, -2, -2, w, 12, 4, SKIN), PartPose.offset(-5, slim ? 2.5f : 2, 0));
        right.addOrReplaceChild("vambrace", CubeListBuilder.create().texOffs(48, 0).addBox(rx, -2, -2, w, 10, 4, SLEEVE), PartPose.ZERO);
        right.addOrReplaceChild("pauldron", CubeListBuilder.create().texOffs(70, 16).addBox(rx - 0.8f, -3.4f, -2.5f, 5, 3, 5, new CubeDeformation(0.1f)),
                PartPose.rotation(0, 0, 0.12f));
        PartDefinition left = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(96, 0).addBox(-1, -2, -2, w, 12, 4, SKIN), PartPose.offset(5, slim ? 2.5f : 2, 0));
        left.addOrReplaceChild("vambrace", CubeListBuilder.create().texOffs(64, 0).addBox(-1, -2, -2, w, 10, 4, SLEEVE), PartPose.ZERO);
        left.addOrReplaceChild("resin", CubeListBuilder.create().texOffs(90, 16).addBox(-1 + w - 4.2f, -3.0f, -2.5f, 5, 2, 5, new CubeDeformation(0.05f)),
                PartPose.rotation(0, 0, -0.1f));
        // the boots: rock round the shin and foot, splaying at the toes
        for (int side = 0; side < 2; side++) {
            PartDefinition leg = root.addOrReplaceChild(side == 0 ? "right_leg" : "left_leg", CubeListBuilder.create()
                    .texOffs(side == 0 ? 38 : 54, 16).addBox(-2, 6, -2, 4, 6, 4, new CubeDeformation(0.45f)), PartPose.offset(side == 0 ? -1.9f : 1.9f, 12, 0));
            leg.addOrReplaceChild("toe", CubeListBuilder.create().texOffs(42, 32).addBox(-2, 11, -3.6f, 4, 1, 6, new CubeDeformation(0.5f, 0.05f, 0.3f)), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** The tassets and the sash's tail follow the legs. */
    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
        float r = rightLeg.xRot, l = leftLeg.xRot;
        tassetFront.xRot = Math.min(-0.03f, Math.min(r, l));
        tassetBack.xRot = Math.max(0.02f, Math.max(r, l));
        tassetRight.xRot = r * 0.6f;
        tassetLeft.xRot = l * 0.6f;
        tail.xRot = Math.min(-0.05f, r * 0.8f);
        super.renderToBuffer(pose, vc, light, overlay, color);
    }
}
