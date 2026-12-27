package com.slop.projectminecraft.client.thumb;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.thumb.LeiHeng;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Lei Heng's fight has its own music (our Thumb tango loop, on the music slider): it comes in while his fight's counter is up and he's near, and fades once he kneels, is spared or leaves. */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class ThumbMusic {
    private ThumbMusic() {}

    static final double RANGE = 56;
    /** Lei Hengs that have knelt (by entity id, this level). */
    static final Set<Integer> DONE = new HashSet<>();
    static ClientLevel doneIn;
    static Loop loop;
    static boolean fighting;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (loop != null) mc.getSoundManager().stop(loop);
            loop = null;
            doneIn = null;
            DONE.clear();
            fighting = false;
            return;
        }
        if (doneIn != mc.level) {
            DONE.clear();
            doneIn = mc.level;
            fighting = false;
        }
        // (the sound engine can drop it without telling it: stopAll on a reload, the music slider at 0)
        if (loop != null && (loop.isStopped() || !mc.getSoundManager().isActive(loop))) loop = null;
        if (mc.isPaused()) return;
        if (mc.level.getGameTime() % 10 == 0) {
            fighting = false;
            for (LeiHeng r : mc.level.getEntitiesOfClass(LeiHeng.class, mc.player.getBoundingBox().inflate(RANGE))) {
                if (r.anim() == LeiHeng.KNEEL || r.anim() == LeiHeng.SPARED) DONE.add(r.getId());
                // (only his own fight: the counter's up for it; a visit to pay a debt has none)
                if (r.isAlive() && !DONE.contains(r.getId()) && ThumbHud.shown()) fighting = true;
            }
        }
        if (fighting && loop == null && com.slop.projectminecraft.client.FingerMusic.free() && mc.options.getSoundSourceVolume(SoundSource.MUSIC) > 0) {
            loop = com.slop.projectminecraft.client.FingerMusic.play(new Loop());
        }
        if (loop != null) mc.getMusicManager().stopPlaying();      // nothing over the top of it
    }

    static final class Loop extends AbstractTickableSoundInstance {
        float level;

        Loop() {
            super(ModSounds.THUMB_THEME.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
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
