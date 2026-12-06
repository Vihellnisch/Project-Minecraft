package com.slop.projectminecraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/**
 * The gloom down in the toad's cave, while you're there (the server says when): the dark closes in deep blue, motes of resin
 * hang in the air and drops fall from the ceiling; resin drips all round, and somewhere in the dark something sobs. It fades in
 * and out over a few seconds.
 */
public final class ToadAtmosphere {
    private ToadAtmosphere() {}

    static final DustParticleOptions MOTE = new DustParticleOptions(new Vector3f(0.2f, 0.32f, 0.95f), 0.7f);
    static final DustParticleOptions DROP = new DustParticleOptions(new Vector3f(0.12f, 0.2f, 0.75f), 1.0f);
    static final float FOG_R = 0.01f, FOG_G = 0.02f, FOG_B = 0.07f;

    static boolean inside;
    static BlockPos centre = BlockPos.ZERO;
    static float k, kO;
    static int nextSob = 160, nextDrip = 20;

    public static void set(boolean in, BlockPos c) {
        if (in != inside) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("[toad] gloom {} at {}", in ? "on" : "off", c.toShortString());
        inside = in;
        if (in) centre = c;
    }

    /** How deep the gloom has closed in, 0..1 (eased). */
    public static float k(float partial) {
        float v = Mth.lerp(partial, kO, k);
        return v * v * (3 - 2 * v);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        kO = k;
        if (mc.level == null || mc.player == null) {
            k = kO = 0;
            inside = false;
            return;
        }
        k = Mth.clamp(k + (inside ? 1 / 50f : -1 / 40f), 0, 1);
        if (k <= 0.05f || mc.isPaused()) return;
        RandomSource r = mc.level.random;
        Vec3 c = mc.gameRenderer.getMainCamera().getPosition();
        // resin motes hanging in the dark
        for (int i = 0; i < (int) (2 * k + r.nextFloat()); i++) {
            double x = c.x + (r.nextDouble() - 0.5) * 24, y = c.y + r.nextDouble() * 8 - 3, z = c.z + (r.nextDouble() - 0.5) * 24;
            mc.level.addParticle(r.nextInt(4) == 0 ? ParticleTypes.GLOW : MOTE, x, y, z, 0, -0.005, 0);
        }
        // drops falling from the ceiling
        if (r.nextFloat() < 0.5f * k) {
            double x = c.x + (r.nextDouble() - 0.5) * 20, z = c.z + (r.nextDouble() - 0.5) * 20;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(c.y), Mth.floor(z));
            for (int i = 0; i < 16 && mc.level.getBlockState(p).isAir(); i++) p.move(0, 1, 0);
            if (!mc.level.getBlockState(p).isAir()) mc.level.addParticle(ParticleTypes.DRIPPING_WATER, x, p.getY() - 0.05, z, 0, 0, 0);
        }
        // resin dripping all round
        if (--nextDrip <= 0) {
            double a = r.nextDouble() * Math.PI * 2, d = 3 + r.nextDouble() * 12;
            play(mc, r, com.slop.projectminecraft.registry.ModSounds.TOAD_DRIP.get(), 0.7f, 0.9f + r.nextFloat() * 0.2f, c.add(Math.cos(a) * d, 2, Math.sin(a) * d));
            nextDrip = 10 + r.nextInt(30);
        }
        // a sob somewhere in the dark
        if (k > 0.5f && --nextSob <= 0) {
            play(mc, r, com.slop.projectminecraft.registry.ModSounds.TOAD_CAVE.get(), 0.6f, 0.95f + r.nextFloat() * 0.1f, Vec3.atCenterOf(centre).add(0, 3, 0));
            nextSob = 260 + r.nextInt(300);
        }
    }

    static void play(Minecraft mc, RandomSource r, SoundEvent s, float vol, float pitch, Vec3 at) {
        mc.getSoundManager().play(new SimpleSoundInstance(s, SoundSource.AMBIENT, vol * k, pitch, r, at.x, at.y, at.z));
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        float v = k((float) e.getPartialTick());
        if (v <= 0) return;
        e.setRed(Mth.lerp(v, e.getRed(), FOG_R));
        e.setGreen(Mth.lerp(v, e.getGreen(), FOG_G));
        e.setBlue(Mth.lerp(v, e.getBlue(), FOG_B));
    }

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog e) {
        float v = k((float) e.getPartialTick());
        if (v <= 0 || e.getMode() != net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN) return;
        e.setNearPlaneDistance(Mth.lerp(v, e.getNearPlaneDistance(), 1));
        e.setFarPlaneDistance(Mth.lerp(v, e.getFarPlaneDistance(), Math.min(e.getFarPlaneDistance(), 40)));
        e.setCanceled(true);
    }
}
