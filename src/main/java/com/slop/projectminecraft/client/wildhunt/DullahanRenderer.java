package com.slop.projectminecraft.client.wildhunt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.abno.DreamingMesh;
import com.slop.projectminecraft.wildhunt.Dullahan;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Dullahan (tools/gen_dullahan.py, animations by tools/dullahan_anims.py): idle, walk and gallop by its speed, the charge,
 * rearing and rising from the mist. Model px, y up from its hooves, its front (the stump) toward -z.
 */
public class DullahanRenderer extends EntityRenderer<Dullahan> {
    static final ResourceLocation TEXTURE = ProjectMinecraft.id("textures/entity/dullahan.png");
    static final float SCALE = 1.0f;
    static final Vector3f SEAT = new Vector3f(0, 38.5f, 1.0f);

    public DullahanRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 1.0f;
    }

    @Override
    public ResourceLocation getTextureLocation(Dullahan d) {
        return TEXTURE;
    }

    /** Its animation now: name and time (s). */
    static String anim(Dullahan d) {
        return switch (d.anim()) {
            case Dullahan.A_CHARGE -> "charge";
            case Dullahan.A_REAR -> "rear";
            case Dullahan.A_SUMMON -> "summon";
            default -> {
                double v = Math.sqrt(Math.pow(d.getX() - d.xo, 2) + Math.pow(d.getZ() - d.zo, 2));
                yield v > 0.22 ? "gallop" : v > 0.02 ? "walk" : "idle";
            }
        };
    }

    static float time(Dullahan d, float partial) {
        byte a = d.anim();
        if (a == Dullahan.A_REAR || a == Dullahan.A_SUMMON) return (d.tickCount - d.clientAnimStart + partial) / 20f;
        return (d.tickCount + partial) / 20f;
    }

    /** How far its animation has moved the seat from where it sits at rest (model px, y up). */
    static Vector3f seatOffset(Dullahan d, float partial) {
        DreamingMesh mesh = DreamingMesh.named("dullahan");
        if (mesh == null) return new Vector3f();
        Vector3f now = mesh.bone(anim(d), time(d, partial), "body").transformPosition(new Vector3f(SEAT));
        Vector3f rest = mesh.bone("", 0, "body").transformPosition(new Vector3f(SEAT));
        return now.sub(rest);
    }

    @Override
    public void render(Dullahan d, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        DreamingMesh mesh = DreamingMesh.named("dullahan");
        if (mesh != null) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partial, d.yBodyRotO, d.yBodyRot)));
            pose.scale(SCALE / 16f, SCALE / 16f, SCALE / 16f);
            boolean ghost = GhostLayer.GHOSTS.contains(d.getId());
            RenderType rt = ghost ? GhostRenderTypes.GREY.apply(TEXTURE) : RenderType.entityCutoutNoCull(TEXTURE);
            mesh.render(pose, buffers.getBuffer(rt), light, LivingEntityRenderer.getOverlayCoords(d, 0), anim(d), time(d, partial));
            pose.popPose();
        }
        super.render(d, yaw, partial, pose, buffers, light);
    }
}
