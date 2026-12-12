package com.slop.projectminecraft.client.middle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.middle.Middle;
import com.slop.projectminecraft.network.MiddleLookPayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * The Middle on players: what each one's been told about (their chain's stages and tattoos, {@link MiddleLookPayload}) and
 * the layer that draws it over their own skin: the tattoos as skin overlays (burning purple while they glow), the chain's
 * stages as parts on their arms and legs, and the Middle Big Brother Identity's coat, collar and shades.
 */
public final class MiddleClient {
    private MiddleClient() {}

    public static final ModelLayerLocation CHAINS = new ModelLayerLocation(ProjectMinecraft.id("middle_chains"), "parts"),
            GEAR = new ModelLayerLocation(ProjectMinecraft.id("middle_gear"), "parts");
    static final ResourceLocation CHAINS_TEX = ProjectMinecraft.id("textures/entity/middle/middle_chains_parts.png"),
            GEAR_TEX = ProjectMinecraft.id("textures/entity/middle/middle_gear_parts.png");
    static final ResourceLocation[] TATTOO = new ResourceLocation[Middle.TATTOOS.length], TATTOO_GLOW = new ResourceLocation[Middle.TATTOOS.length];

    static {
        for (int i = 0; i < TATTOO.length; i++) {
            TATTOO[i] = ProjectMinecraft.id("textures/entity/middle/tattoo_" + Middle.TATTOOS[i] + ".png");
            TATTOO_GLOW[i] = ProjectMinecraft.id("textures/entity/middle/tattoo_" + Middle.TATTOOS[i] + "_glow.png");
        }
    }

    /** entity id -> {chains, tattoos}. */
    static final Map<Integer, int[]> LOOKS = new HashMap<>();
    /** (Tours: wear the Identity's gear, its shades down, and how brightly tattoos burn.) */
    public static boolean tourGear, tourGlasses;
    /** (The Middle's mirror vision: whoever's drawn wears the Big Brother's gear, every chain.) */
    public static boolean preview;
    public static float tourGlow;

    /**
     * Ricardo coming down out of the sky on {@code at}: a white flash, a purple flare, a purple shockwave and a gold one along
     * the ground, the camera shaken by how close you are.
     */
    public static void crash(net.minecraft.world.phys.Vec3 at) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        double d = mc.player.position().distanceTo(at);
        if (d > 64) return;
        com.slop.projectminecraft.client.ScreenFlash.flash((float) Math.max(0.25, 0.95 - d / 60));
        net.minecraft.world.phys.Vec3 up = new net.minecraft.world.phys.Vec3(0, 1, 0), c = at.add(0, 0.15, 0);
        com.slop.projectminecraft.client.render.RingFx.flash(at.add(0, 1.2, 0), 6f, 9, 0.75f, 0.3f, 1f, 0.9f);
        com.slop.projectminecraft.client.render.RingFx.add(c, up, 0.5f, 11f, 14, 0.7f, 0.25f, 1f, 0.9f);
        com.slop.projectminecraft.client.render.RingFx.add(c.add(0, 0.05, 0), up, 0.3f, 7f, 11, 1f, 0.78f, 0.3f, 0.8f);
        com.slop.projectminecraft.client.render.RingFx.add(c.add(0, 0.1, 0), up, 0.2f, 16f, 22, 0.55f, 0.2f, 0.9f, 0.45f);
        com.slop.projectminecraft.client.CameraShake.addAt(d, 0.9f, 40);
    }

    /** MY HAIR COUPONS!!!: the screen goes purple, by how close you are. */
    public static void flash(net.minecraft.world.phys.Vec3 at) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        double d = mc.player.position().distanceTo(at);
        if (d < 40) com.slop.projectminecraft.client.ScreenFlash.flash((float) Math.max(0.35, 1.0 - d / 45), 0xA020F0);
    }

    /** ...the ground shattering: a gold shockwave and a purple one racing out, the camera shaken. */
    public static void shatter(net.minecraft.world.phys.Vec3 at) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        double d = mc.player.position().distanceTo(at);
        net.minecraft.world.phys.Vec3 up = new net.minecraft.world.phys.Vec3(0, 1, 0), c = at.add(0, 0.2, 0);
        com.slop.projectminecraft.client.render.RingFx.add(c, up, 0.5f, 10.5f, 13, 1f, 0.8f, 0.3f, 0.95f);
        com.slop.projectminecraft.client.render.RingFx.add(c.add(0, 0.05, 0), up, 0.3f, 8f, 11, 0.75f, 0.25f, 1f, 0.7f);
        com.slop.projectminecraft.client.render.RingFx.flash(at.add(0, 1.0, 0), 4f, 7, 1f, 0.85f, 0.5f, 0.9f);
        com.slop.projectminecraft.client.CameraShake.addAt(d, 0.85f, 32);
    }

    /** The fire-ring kick: an upright gold-orange ring where it lands, facing along the kick ({@code facing}; zero: flat round him). */
    public static void kick(net.minecraft.world.phys.Vec3 at, net.minecraft.world.phys.Vec3 facing) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        if (facing.lengthSqr() > 1e-4) {
            net.minecraft.world.phys.Vec3 n = facing.normalize();
            com.slop.projectminecraft.client.render.RingFx.add(at, n, 0.3f, 1.7f, 9, 1f, 0.72f, 0.18f, 0.95f);
            com.slop.projectminecraft.client.render.RingFx.add(at.add(n.scale(0.1)), n, 0.2f, 1.25f, 7, 1f, 0.9f, 0.45f, 0.85f);
            com.slop.projectminecraft.client.render.RingFx.flash(at, 1.8f, 5, 1f, 0.95f, 0.85f, 0.9f);
            com.slop.projectminecraft.client.CameraShake.addAt(mc.player.position().distanceTo(at), 0.35f, 14);
            return;
        }
        net.minecraft.world.phys.Vec3 up = new net.minecraft.world.phys.Vec3(0, 1, 0);
        com.slop.projectminecraft.client.render.RingFx.add(at, up, 0.6f, 3.8f, 9, 1f, 0.55f, 0.12f, 0.95f);
        com.slop.projectminecraft.client.render.RingFx.add(at.add(0, 0.25, 0), up, 0.4f, 3.0f, 7, 1f, 0.85f, 0.35f, 0.8f);
        com.slop.projectminecraft.client.render.RingFx.flash(at, 2.2f, 5, 1f, 0.95f, 0.85f, 0.9f);
        com.slop.projectminecraft.client.CameraShake.addAt(mc.player.position().distanceTo(at), 0.35f, 14);
    }

    public static void receive(MiddleLookPayload p) {
        if (p.chains() == 0 && p.tattoos() == 0) LOOKS.remove(p.entity());
        else LOOKS.put(p.entity(), new int[]{p.chains(), p.tattoos()});
    }

    public static void clear() {
        LOOKS.clear();
    }

    /** Whether they wear the Middle Big Brother Identity (its coat, collar, shades and the chain's last stages). */
    static boolean wearing(AbstractClientPlayer p) {
        return tourGear || preview || com.slop.projectminecraft.client.identity.IdentityClient.shown(p) == com.slop.projectminecraft.identity.Identity.MIDDLE;
    }

    static long nearAt = -1;
    static boolean near;

    /** Ricardo about (within 40 blocks): everyone's Middle tattoos burn while he's here. (Checked once a tick.) */
    static boolean ricardoNear(AbstractClientPlayer p) {
        long t = p.level().getGameTime();
        if (t != nearAt) {
            nearAt = t;
            near = !p.level().getEntitiesOfClass(com.slop.projectminecraft.middle.Ricardo.class, p.getBoundingBox().inflate(40)).isEmpty();
        }
        return near;
    }

    /** The coat's sway: off its resting pose, swung back as they move, a slow breath of wind. */
    static void sway(PartsModel m, float limbAmount, float age) {
        float walk = Math.min(1f, limbAmount) * 0.45f, breeze = 0.035f * Mth.sin(age * 0.09f);
        for (String n : new String[]{"cape_1", "cape_2"}) {
            if (!m.has(n)) continue;
            ModelPart c = m.part(n);
            c.resetPose();
            c.xRot += (n.equals("cape_1") ? walk : walk * 0.4f) + breeze;
        }
    }

    public static final class GearLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        final PartsModel chains, gear;
        final boolean slim;

        public GearLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, PartsModel chains, PartsModel gear, boolean slim) {
            super(parent);
            this.chains = chains;
            this.gear = gear;
            this.slim = slim;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbAmount, float partial,
                           float age, float headYaw, float headPitch) {
            int[] look = LOOKS.get(p.getId());
            boolean id = wearing(p);
            if ((look == null && !id) || p.isInvisible()) return;
            PlayerModel<AbstractClientPlayer> m = getParentModel();
            int ov = LivingEntityRenderer.getOverlayCoords(p, 0);
            int stages = look == null ? 0 : look[0], ink = look == null ? 0 : look[1];
            // the tattoos, on the skin itself; burning purple while they glow
            // (brighter the more of them there are, while they wear the Big Brother)
            float glow = id || ricardoNear(p) ? Math.max(tourGlow, 0.25f + 0.04f * Integer.bitCount(ink) + 0.25f * Mth.sin(age * 0.12f)) : tourGlow;
            for (int i = 0; i < TATTOO.length; i++) {
                if ((ink & (1 << i)) == 0) continue;
                m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(TATTOO[i])), light, ov, -1);
                if (glow > 0.01f) {
                    int g = (int) (glow * 255);
                    m.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(TATTOO_GLOW[i])), 0xF000F0, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, g, g, g));
                }
            }
            // the chain's stages (the last two only with the Identity); on slim arms, nearer the body
            if (preview) stages = Middle.MAX_CHAINS;
            int shown = id ? stages : Math.min(stages, Middle.SOLO_CHAINS);
            for (int s = 0; s < Middle.CHAIN_STAGES.length; s++)
                for (String n : Middle.CHAIN_STAGES[s])
                    if (chains.has(n)) {
                        ModelPart c = chains.part(n);
                        c.visible = s < shown;
                        c.x = !slim ? 0 : n.endsWith("_r") && n.contains("fore") || n.equals("chain_upper_r") ? 0.5f : n.equals("chain_fore_l") || n.equals("chain_upper_l") ? -0.5f : 0;
                    }
            if (shown > 0) chains.render(m, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CHAINS_TEX)), light, ov, -1);
            if (!id) return;
            // the Identity: the coat, its collar and the fur on the shoulders, the Book on the belt, the shades down or up
            boolean down = tourGlasses || com.slop.projectminecraft.client.identity.MiddleKitClient.tattoo(p.getId()) >= com.slop.projectminecraft.identity.MiddleKit.EXTERM_AT;
            if (gear.has("glasses")) gear.part("glasses").visible = down;
            if (gear.has("glasses_up")) gear.part("glasses_up").visible = !down;
            sway(gear, Math.max(limbAmount, com.slop.projectminecraft.client.identity.MiddleKitClient.flare(p, age)), age);
            for (String n : new String[]{"mantle_r", "mantle_l"})
                if (gear.has(n)) gear.part(n).x = !slim ? 0 : n.endsWith("_r") ? 0.5f : -0.5f;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(GEAR_TEX));
            gear.render(m, pose, vc, light, ov, -1);
        }
    }
}
