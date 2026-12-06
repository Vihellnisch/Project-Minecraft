package com.slop.projectminecraft.client.wildhunt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.abno.DreamingMesh;
import com.slop.projectminecraft.wildhunt.WildHuntGhost;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Wild Hunt's ghosts (tools/gen_wildhunt_ghosts.py): the four in human shape on the player model with their own skins,
 * parts (Josephine's hair, the coat tails) and weapons (tools/gen_wildhunt_gear.py); the Reaved Lamenter on the wolf's body,
 * drawn big. The hunt's grey comes from the ghost effect (GhostRender) like every ghost of the hunt.
 */
public class WildHuntGhostRenderer extends HumanoidMobRenderer<WildHuntGhost, PlayerModel<WildHuntGhost>> {
    static final String[] NAMES = {"henchman", "josephine", "linton", "hindley"};
    static final String[] WEAPONS = {"ghost_club", "ghost_cloth", "ghost_rapier", "ghost_cane"};
    public static final ModelLayerLocation[] PARTS_LAYERS = new ModelLayerLocation[4];

    static {
        for (int i = 0; i < 4; i++) PARTS_LAYERS[i] = new ModelLayerLocation(ProjectMinecraft.id("ghost_" + NAMES[i]), "parts");
    }

    public WildHuntGhostRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        PartsModel[] parts = new PartsModel[4];
        for (int i = 0; i < 4; i++) parts[i] = new PartsModel("ghost_" + NAMES[i], ctx.bakeLayer(PARTS_LAYERS[i]));
        addLayer(new Gear(this, parts));
    }

    @Override
    public ResourceLocation getTextureLocation(WildHuntGhost g) {
        return ProjectMinecraft.id("textures/entity/wildhunt_ghosts/" + NAMES[Mth.clamp(g.variant(), 0, 3)] + ".png");
    }

    @Override
    protected void scale(WildHuntGhost g, PoseStack pose, float partial) {
        if (g.variant() == WildHuntGhost.LINTON) pose.scale(1.07f, 1.07f, 1.07f);    // tall and thin
    }

    static final class Gear extends RenderLayer<WildHuntGhost, PlayerModel<WildHuntGhost>> {
        final PartsModel[] parts;

        Gear(RenderLayerParent<WildHuntGhost, PlayerModel<WildHuntGhost>> parent, PartsModel[] parts) {
            super(parent);
            this.parts = parts;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, WildHuntGhost g, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            int v = Mth.clamp(g.variant(), 0, 3);
            PlayerModel<WildHuntGhost> m = getParentModel();
            int ov = LivingEntityRenderer.getOverlayCoords(g, 0);
            ResourceLocation ptex = ProjectMinecraft.id("textures/entity/wildhunt_ghosts/" + NAMES[v] + "_parts.png");
            parts[v].render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ptex)), light, ov, -1);
            // Josephine keeps her towel draped in front of her; a white cloth is in her hand only as she strikes
            if (v == WildHuntGhost.JOSEPHINE && g.getAttackAnim(partial) <= 0) return;
            DreamingMesh w = DreamingMesh.named(WEAPONS[v], "none");
            if (w == null) return;
            pose.pushPose();
            m.rightArm.translateAndRotate(pose);
            // in the fist, pointing forward from it (as a held item is)
            pose.translate(-1 / 16f, 10 / 16f, -0.5f / 16f);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            w.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HeathcliffRenderer.GEAR)), light, OverlayTexture.NO_OVERLAY, null, 0);
            pose.popPose();
        }
    }

    /**
     * Hindley, The Reaved Lamenter (tools/gen_lamenter.py): a hulking bipedal wolf in the rags of his clothes, drawn from its
     * mesh inside a layer (so the hurt flash, the death fall and the hunt's grey all apply); idle, knuckle-walking, a raking
     * claw (its swing) and the pounce (in the air).
     */
    public static class Lamenter extends MobRenderer<WildHuntGhost, LamenterModel> {
        static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/lamenter_mesh.png");
        static final float SIZE = 1.33f;

        public Lamenter(EntityRendererProvider.Context ctx) {
            super(ctx, new LamenterModel(), 1.1f);
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, WildHuntGhost g, float limb, float amount, float partial, float age, float headYaw, float headPitch) {
                    DreamingMesh mesh = DreamingMesh.named("lamenter");
                    if (mesh == null) return;
                    String anim;
                    float time;
                    float atk = g.getAttackAnim(partial);
                    double speed = Math.sqrt(Math.pow(g.getX() - g.xo, 2) + Math.pow(g.getZ() - g.zo, 2));
                    if (atk > 0) {
                        anim = "claw";
                        time = atk * 0.5f;
                    } else if (!g.onGround() && speed > 0.15) {
                        anim = "pounce";
                        time = 0.5f;
                    } else if (amount > 0.05f) {
                        anim = "walk";
                        time = limb * 0.09f;
                    } else {
                        anim = "idle";
                        time = age / 20f;
                    }
                    pose.pushPose();
                    // back from model space (y down) to the entity's own, feet at the origin
                    pose.translate(0, 1.501f, 0);
                    pose.scale(-1, -1, 1);
                    // about 1.75x a man's height even hunched, and broad (as he towers over the Sinners in game)
                    pose.scale(SIZE / 16f, SIZE / 16f, SIZE / 16f);
                    mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, LivingEntityRenderer.getOverlayCoords(g, 0), anim, time);
                    pose.popPose();
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(WildHuntGhost g) {
            return TEX;
        }
    }

    /** Nothing of its own: the Lamenter's mesh is drawn by its layer. */
    public static class LamenterModel extends EntityModel<WildHuntGhost> {
        @Override
        public void setupAnim(WildHuntGhost g, float limb, float amount, float age, float headYaw, float headPitch) {}

        @Override
        public void renderToBuffer(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vc, int light, int overlay, int color) {}
    }
}
