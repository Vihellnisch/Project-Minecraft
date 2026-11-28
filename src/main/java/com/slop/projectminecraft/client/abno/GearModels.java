package com.slop.projectminecraft.client.abno;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * The player's Magic Bullet rifle and Darkflame Pipe, each with its own texture (painted by tools/GenFreischutzTextures.java).
 * Both are built from whole-unit boxes at a larger scale and drawn scaled down, so every face gets fine pixels: the rifle at
 * 2x (drawn at 0.5), the pipe at 4x (drawn at 0.25).
 */
public final class GearModels {
    private GearModels() {}

    public static final ResourceLocation RIFLE = ProjectMinecraft.id("textures/entity/freischutz/rifle.png"),
            PIPE = ProjectMinecraft.id("textures/entity/freischutz/pipe.png"),
            PIPE_GLOW = ProjectMinecraft.id("textures/entity/freischutz/pipe_glow.png");
    public static final float RIFLE_SCALE = 0.5f, PIPE_SCALE = 0.25f;

    /**
     * The rifle along +y from the grip (y 0), at 2x: the blue stock with its gold buttplate and the wrist with the lever's tail
     * under it, the engraved gold receiver and the trigger guard loop, the blue fore-end, the long barrel with gold bands, the
     * sights. Up is -z.
     */
    public static LayerDefinition createRifle() {
        MeshDefinition mesh = new MeshDefinition();
        CubeDeformation band = new CubeDeformation(0.2f);
        PartDefinition rifle = mesh.getRoot().addOrReplaceChild("rifle", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-1.5f, -14, -2, 3, 9, 4)            // the wrist
                .texOffs(40, 0).addBox(-1.5f, -5, -2.5f, 3, 12, 5, new CubeDeformation(0.2f, 0, 0)) // the receiver
                .texOffs(24, 16).addBox(-0.5f, -0.5f, 2.7f, 1, 1, 3)        // the guard: back,
                .texOffs(32, 16).addBox(-0.5f, 0.5f, 4.7f, 1, 5, 1)         // bottom,
                .texOffs(24, 20).addBox(-0.5f, 5.5f, 2.7f, 1, 1, 3)         // front
                .texOffs(36, 16).addBox(-0.5f, -12, 2, 1, 11, 1)            // the lever's tail under the wrist
                .texOffs(24, 26).addBox(-0.5f, 1.5f, 2.7f, 1, 2, 1)         // the trigger
                .texOffs(60, 0).addBox(-1.5f, 7, -1.2f, 3, 14, 3)           // the fore-end
                .texOffs(0, 32).addBox(-1, 6, -2.2f, 2, 52, 2)              // the barrel
                .texOffs(76, 0).addBox(-1.5f, 20, -2.2f, 3, 1, 4, band)     // the band at the fore-end's tip
                .texOffs(76, 8).addBox(-1, 34, -2.2f, 2, 1, 2, band)        // barrel bands
                .texOffs(76, 8).addBox(-1, 54, -2.2f, 2, 1, 2, band)
                .texOffs(76, 12).addBox(-1, 9, -3.2f, 2, 2, 1)              // the rear sight
                .texOffs(76, 16).addBox(-0.5f, 55.5f, -3.2f, 1, 1, 1),      // the front sight
                PartPose.ZERO);
        // the butt drops away from the wrist
        rifle.addOrReplaceChild("butt", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1.5f, -11, -2.6f, 3, 11, 7)
                .texOffs(0, 20).addBox(-1.5f, -12, -2.6f, 3, 1, 7, new CubeDeformation(0.15f)),
                PartPose.offsetAndRotation(0, -14, 0, -0.16f, 0, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /**
     * The pipe in the head's space, at 4x: from the corner of the mouth, a black mouthpiece, the pale bone stem, a gold band, the
     * shank and the bowl turned up at its end (dark wood, gold rim, the Dark Flame burning blue inside).
     */
    public static LayerDefinition createPipe() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition stem = mesh.getRoot().addOrReplaceChild("stem", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1, -1, -4, 2, 2, 4)        // mouthpiece
                .texOffs(0, 8).addBox(-1.5f, -1.5f, -12, 3, 3, 8)  // stem
                .texOffs(24, 0).addBox(-2, -2, -14, 4, 4, 2)       // band
                .texOffs(24, 8).addBox(-1.5f, -1.5f, -16, 3, 3, 2), // shank
                PartPose.offsetAndRotation(5.2f, -6, -15.6f, 0.22f, -0.12f, 0));
        stem.addOrReplaceChild("bowl", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-3, -7, -3, 6, 9, 6)                                // the bowl, rounded:
                .texOffs(30, 42).addBox(-3.5f, -7, -2, 7, 9, 4)                            // wider side to side,
                .texOffs(0, 48).addBox(-2, -7, -3.5f, 4, 9, 7)                             // and front to back
                .texOffs(24, 56).addBox(-2.5f, 2, -2.5f, 5, 1, 5)                          // its foot
                .texOffs(30, 24).addBox(-3, -8, -3, 6, 1, 6, new CubeDeformation(0.4f))    // the gold rim
                .texOffs(30, 34).addBox(-2, -8.5f, -2, 4, 1, 4),                           // the flame inside
                PartPose.offsetAndRotation(0, 0, -19.5f, -0.22f, 0, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }
}
