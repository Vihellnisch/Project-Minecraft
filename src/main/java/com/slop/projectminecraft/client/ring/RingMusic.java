package com.slop.projectminecraft.client.ring;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.BossFight;
import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ring.Rufo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Rufo's fight has its own music (our Ring waltz, on the music slider): it comes in while you're on her boss bar (the boss-fight
 * effect) and she's near, and fades once she's bursting into paint or gone. Her peaceful critique sessions stay quiet.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class RingMusic {
    private RingMusic() {}

    static final double RANGE = 56;
    static Loop loop;
    static boolean fighting;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (loop != null) mc.getSoundManager().stop(loop);
            loop = null;
            fighting = false;
            return;
        }
        // (the sound engine can drop it without telling it: stopAll on a reload, the music slider at 0)
        if (loop != null && (loop.isStopped() || !mc.getSoundManager().isActive(loop))) loop = null;
        if (mc.isPaused()) return;
        if (mc.level.getGameTime() % 10 == 0) {
            fighting = false;
            if (mc.player.hasEffect(BossFight.EFFECT))
                for (Rufo r : mc.level.getEntitiesOfClass(Rufo.class, mc.player.getBoundingBox().inflate(RANGE)))
                    if (r.isAlive() && r.isFighting() && r.anim() != Rufo.DEATH) fighting = true;
        }
        if (fighting && loop == null && com.slop.projectminecraft.client.FingerMusic.free() && mc.options.getSoundSourceVolume(SoundSource.MUSIC) > 0) {
            loop = com.slop.projectminecraft.client.FingerMusic.play(new Loop());
        }
        if (loop != null) mc.getMusicManager().stopPlaying();      // nothing over the top of it
    }

    static final class Loop extends AbstractTickableSoundInstance {
        float level;

        Loop() {
            super(ModSounds.RING_THEME.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            volume = 0.01f;
        }

        @Override
        public void tick() {
            level = fighting ? Math.min(1, level + 1 / 30f) : level - 1 / 50f;
            volume = Math.max(0.01f, level * 0.85f);
            if (level <= 0) stop();
        }
    }
}
