package com.slop.projectminecraft.client;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;

/** Two of the Fingers' bosses at once: the first one's theme plays, the other's waits for it to be over. */
public final class FingerMusic {
    private FingerMusic() {}

    @Nullable private static SoundInstance on;

    public static boolean free() {
        return on == null || !Minecraft.getInstance().getSoundManager().isActive(on);
    }

    public static <T extends SoundInstance> T play(T theme) {
        on = theme;
        Minecraft.getInstance().getSoundManager().play(theme);
        return theme;
    }
}
