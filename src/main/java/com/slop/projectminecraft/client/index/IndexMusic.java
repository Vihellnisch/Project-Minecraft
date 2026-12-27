package com.slop.projectminecraft.client.index;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.index.LoomWorks;
import com.slop.projectminecraft.index.YanDistorted;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.List;

/**
 * What the vault under the loom sounds like: the loom at work (the ambient slider) and its pendulum, each time it goes by; and once Yan's
 * come apart, his fight's own music (the music slider), till the padlock opens.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class IndexMusic {
    private IndexMusic() {}

    static final double RANGE = 64;
    static Loop music, room;
    static boolean fighting, near;
    private static int side;
    private static net.minecraft.world.level.Level in;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (music != null) mc.getSoundManager().stop(music);
            if (room != null) mc.getSoundManager().stop(room);
            music = room = null;
            fighting = near = false;
            side = 0;
            return;
        }
        if (in != mc.level) {                                                                       // (died, or gone through: whatever was going on is behind them)
            in = mc.level;
            fighting = near = false;
            side = 0;
        }
        // (the sound engine can drop them without telling them: stopAll on a reload, a slider at 0)
        if (music != null && (music.isStopped() || !mc.getSoundManager().isActive(music))) music = null;
        if (room != null && (room.isStopped() || !mc.getSoundManager().isActive(room))) room = null;
        if (mc.isPaused()) return;
        List<LoomWorks> works = mc.level.getEntitiesOfClass(LoomWorks.class, mc.player.getBoundingBox().inflate(RANGE));
        near = !works.isEmpty();
        if (mc.level.getGameTime() % 5 == 0) {
            fighting = false;
            for (YanDistorted y : mc.level.getEntitiesOfClass(YanDistorted.class, mc.player.getBoundingBox().inflate(RANGE))) 
                // (breaking out, or here a while: not one the vault's still clearing away)
                if (y.isAlive() && (y.state() == YanDistorted.BORN || y.tickCount > 40 && y.state() != YanDistorted.DOWN)) fighting = true;
        }
        if (fighting && music == null && com.slop.projectminecraft.client.FingerMusic.free() && mc.options.getSoundSourceVolume(SoundSource.MUSIC) > 0) music = com.slop.projectminecraft.client.FingerMusic.play(new Loop(ModSounds.INDEX_THEME.get(), SoundSource.MUSIC));
        if (near && room == null && mc.options.getSoundSourceVolume(SoundSource.AMBIENT) > 0) mc.getSoundManager().play(room = new Loop(ModSounds.INDEX_LOOM.get(), SoundSource.AMBIENT));
        if (music != null || near) mc.getMusicManager().stopPlaying();                              // (nothing over the top of it)
        if (!near) {
            side = 0;
            return;
        }
        // the pendulum's at the bottom of its swing (LoomRenderer has where it is); the music keeps its own time
        LoomWorks w = works.getFirst();
        int now = Mth.floor((w.tickCount + 10) * 0.045 / Math.PI);           // (its tock is half a second in)
        if (side != 0 && now != side && !fighting && w.blue <= 0)
            mc.level.playLocalSound(w.getX(), w.getY() + 7, w.getZ() + 3, ModSounds.INDEX_PENDULUM.get(), SoundSource.AMBIENT, 1.6f, now % 2 == 0 ? 1 : 0.94f, false);
        side = now;
    }

    static final class Loop extends AbstractTickableSoundInstance {
        private final boolean fight;
        private float level;

        Loop(SoundEvent e, SoundSource s) {
            super(e, s, SoundInstance.createUnseededRandom());
            fight = s == SoundSource.MUSIC;
            looping = true;
            delay = 0;
            relative = true;
            volume = 0.01f;
        }

        @Override
        public void tick() {
            float to = fight ? fighting ? 0.85f : 0 : near ? fighting ? 0.22f : 0.6f : 0;
            level = Mth.approach(level, to, level < to ? 1 / 30f : 1 / 60f);
            volume = Math.max(0.01f, level);
            if (level <= 0 && to <= 0) stop();
        }
    }
}
