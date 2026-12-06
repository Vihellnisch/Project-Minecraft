package com.slop.projectminecraft.client.wildhunt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.abno.DreamingMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * A small secret: name any horse (or donkey, mule, skeleton or zombie horse) "Dullahan" and it wears the Wild Hunt's steed:
 * Dullahan's mesh in its place (sized so its seat is where the horse's rider sits), walking and galloping as it moves,
 * smoke curling off its back. Only the look: it's still the horse underneath.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class DullahanHorses {
    private DullahanHorses() {}

    public static boolean named(LivingEntity e) {
        return e instanceof AbstractHorse && !(e instanceof Llama) && !(e instanceof Camel) && e.hasCustomName()
                && "dullahan".equalsIgnoreCase(e.getCustomName().getString().trim());
    }

    @SubscribeEvent
    public static void onRender(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        if (!named(e)) return;
        DreamingMesh mesh = DreamingMesh.named("dullahan");
        if (mesh == null) return;
        event.setCanceled(true);
        float partial = event.getPartialTick();
        // its seat (38.5 px up) where this horse's rider's hips go: the passenger point, plus a player's 0.15 to the hips
        Vec3 seat = e.getDimensions(e.getPose()).attachments().get(EntityAttachment.PASSENGER, 0, 0);
        float scale = (float) Math.max(0.4, (seat.y + 0.15) / (38.5 / 16.0)) * (e.isBaby() ? 0.6f : 1f);
        double v = Math.sqrt(Math.pow(e.getX() - e.xo, 2) + Math.pow(e.getZ() - e.zo, 2));
        String anim = v > 0.22 ? "gallop" : v > 0.02 ? "walk" : "idle";
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot)));
        pose.scale(scale / 16f, scale / 16f, scale / 16f);
        mesh.render(pose, event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(DullahanRenderer.TEXTURE)), event.getPackedLight(),
                LivingEntityRenderer.getOverlayCoords(e, 0), anim, (e.tickCount + partial) / 20f);
        pose.popPose();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        for (AbstractHorse h : mc.level.getEntitiesOfClass(AbstractHorse.class, mc.player.getBoundingBox().inflate(48), DullahanHorses::named)) {
            if (h.tickCount % 3 != 0) continue;
            Vec3 seat = h.getDimensions(h.getPose()).attachments().get(EntityAttachment.PASSENGER, 0, 0);
            mc.level.addParticle(ParticleTypes.LARGE_SMOKE, h.getX() + (h.getRandom().nextDouble() - 0.5) * 0.6, h.getY() + seat.y + 0.2,
                    h.getZ() + (h.getRandom().nextDouble() - 0.5) * 0.6, 0, 0.04, 0);
        }
    }
}
