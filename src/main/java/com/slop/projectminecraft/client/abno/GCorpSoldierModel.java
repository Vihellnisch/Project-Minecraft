package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

/**
 * The Old G Corp. soldiers' model (built by tools/gen_gcorp.py): which of the nine it is decides the parts shown (hair, the
 * jacket or the uniform, the insect claw, the mantis scythe, the back sickles) and the skin. For now they only lie dead on
 * the Smoke War Front; the fight's summoned soldiers will use the same model standing.
 */
public final class GCorpSoldierModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ProjectMinecraft.id("gcorp_soldier"), "main");
    private static final ResourceLocation[] SKINS = new ResourceLocation[GCorpSoldierMesh.NAMES.length];
    private static final String[] CONTAINERS = {"head", "body", "right_arm", "left_arm", "right_forearm", "left_forearm", "right_leg", "left_leg"};

    static {
        for (int i = 0; i < SKINS.length; i++) SKINS[i] = ProjectMinecraft.id("textures/entity/gcorp/" + GCorpSoldierMesh.NAMES[i] + ".png");
    }

    final ModelPart root;
    final ModelPart[] toggled = new ModelPart[GCorpSoldierMesh.TOGGLED.length];
    final ModelPart[] posed = new ModelPart[GCorpSoldierMesh.POSED.length];

    public GCorpSoldierModel(ModelPart root) {
        this.root = root;
        for (int i = 0; i < toggled.length; i++) toggled[i] = find(root, GCorpSoldierMesh.TOGGLED[i]);
        for (int i = 0; i < posed.length; i++) posed[i] = find(root, GCorpSoldierMesh.POSED[i]);
    }

    /** A part anywhere under {@code p}, looked for through the limbs and the body. */
    static ModelPart find(ModelPart p, String name) {
        if (p.hasChild(name)) return p.getChild(name);
        for (String c : CONTAINERS)
            if (p.hasChild(c)) {
                ModelPart f = find(p.getChild(c), name);
                if (f != null) return f;
            }
        return null;
    }

    public static int count() {
        return SKINS.length;
    }

    void show(int soldier) {
        boolean[] s = GCorpSoldierMesh.SHOWS[soldier];
        for (int i = 0; i < toggled.length; i++) toggled[i].visible = s[i];
    }

    public static ResourceLocation skin(int soldier) {
        return SKINS[Math.floorMod(soldier, SKINS.length)];
    }

    /**
     * Stands soldier {@code soldier} up for a living frame: walking (legs and the free arm swinging), the scythe or claw
     * arm raised and cut down as he attacks ({@code attack} 0..1), the head turned. The Head Manager keeps his hands on
     * his belt and just walks.
     */
    public void standing(int soldier, float limb, float amount, float attack, float yaw, float pitch, float age) {
        soldier = Math.floorMod(soldier, SKINS.length);
        show(soldier);
        root.getAllParts().forEach(ModelPart::resetPose);
        boolean manager = soldier == SKINS.length - 1;
        if (manager) {
            float[][] hm = GCorpSoldierMesh.HM_IDLE;
            for (int i = 0; i < posed.length; i++) {
                float[] v = hm[i];
                posed[i].x += v[0];
                posed[i].y += v[1];
                posed[i].z += v[2];
                posed[i].setRotation(v[3], v[4], v[5]);
            }
        }
        ModelPart head = posed[0], rArm = posed[1], rFore = posed[2], lArm = posed[3], lFore = posed[4], rLeg = posed[5], lLeg = posed[6];
        head.yRot = yaw * net.minecraft.util.Mth.DEG_TO_RAD;
        head.xRot = pitch * net.minecraft.util.Mth.DEG_TO_RAD;
        float sw = net.minecraft.util.Mth.cos(limb * 0.6662f) * 1.2f * amount;
        rLeg.xRot = sw;
        lLeg.xRot = -sw;
        if (!manager) {
            lArm.xRot = sw * 0.8f;
            lFore.xRot = -0.25f - Math.abs(sw) * 0.3f;
            // the insect arm held a little out and forward, ready; on attack it rises and cuts down across
            float breathe = net.minecraft.util.Mth.sin(age * 0.08f) * 0.05f;
            rArm.xRot = -sw * 0.5f - 0.25f + breathe;
            rArm.zRot = 0.18f;
            rFore.xRot = -0.35f;
            if (attack > 0) {
                float a = net.minecraft.util.Mth.sin(attack * net.minecraft.util.Mth.PI);
                float up = attack < 0.4f ? attack / 0.4f : 1 - (attack - 0.4f) / 0.6f;
                rArm.xRot = -2.4f * up + 0.4f * (1 - up) * a;
                rArm.yRot = 0.5f * a;
                rFore.xRot = -0.6f * up;
            }
        } else if (attack > 0) {
            float a = net.minecraft.util.Mth.sin(attack * net.minecraft.util.Mth.PI);
            rArm.xRot = -1.6f * a;
            rFore.xRot = -0.2f;
            rFore.zRot = -0.3f;
        }
    }

    /** Draws the stood-up soldier (after {@link #standing}) in model space. */
    public void renderStanding(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vc, int light, int overlay, int color) {
        root.render(pose, vc, light, overlay, color);
    }

    /** Draws soldier {@code soldier} dead in corpse pose {@code corpse}, in model space (y down, the floor at 24). */
    public void renderCorpse(PoseStack pose, MultiBufferSource buffers, int light, int overlay, int soldier, int corpse) {
        soldier = Math.floorMod(soldier, SKINS.length);
        float[][] c = GCorpSoldierMesh.CORPSE[Math.floorMod(corpse, GCorpSoldierMesh.CORPSE.length)];
        show(soldier);
        root.getAllParts().forEach(ModelPart::resetPose);
        for (int i = 0; i < posed.length; i++) {
            ModelPart p = posed[i];
            float[] v = c[i + 1];
            p.x += v[0];
            p.y += v[1];
            p.z += v[2];
            p.setRotation(v[3], v[4], v[5]);
        }
        float[] r = c[0];
        pose.pushPose();
        pose.translate(r[0] / 16f, r[1] / 16f, r[2] / 16f);
        pose.mulPose(new Quaternionf().rotationZYX(r[5], r[4], r[3]));
        root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SKINS[soldier])), light, overlay);
        pose.popPose();
    }
}
