package com.slop.projectminecraft.client.index;

import com.slop.projectminecraft.client.CinematicCamera;
import com.slop.projectminecraft.index.Loom;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The camera for Yan's giving up, and for what's left of him after (Loom.S_* are the beats). */
public final class YanScenes {
    private YanScenes() {}

    public static void play(int which, Vec3 at, Vec3 f) {
        Vec3 side = new Vec3(-f.z, 0, f.x);
        CinematicCamera.play(which == Loom.SCENE_DISTORT ? new CinematicCamera.Director() {
            @Override
            public int duration() {
                return Loom.S_LEN;
            }

            @Override
            public void frame(float t, CinematicCamera.Shot s) {
                if (t < 34) {
                    // from below his eyes, as he looks at his hands
                    Vec3 from = at.add(f.scale(3.4 - t * 0.012)).add(side.scale(1.3)).add(0, 1.15, 0);
                    s.lookAt(from, at.add(0, 1.3, 0));
                    s.fov = 46;
                } else if (t < Loom.S_DISTORT) {
                    float k = CinematicCamera.ease(t, 34, 100);
                    Vec3 from = at.add(f.scale(2.0 - 0.55 * k)).add(side.scale(0.55 - 0.45 * k)).add(0, 1.5, 0);
                    s.lookAt(from, at.add(0, 1.62, 0));
                    s.fov = 44;
                    if (t > 72) s.roll = 4 * CinematicCamera.ease(t, 72, 100);
                } else if (t < Loom.S_FLASH) {
                    float k = CinematicCamera.lin(t, Loom.S_DISTORT, Loom.S_FLASH), shake = 0.05f * k * k;
                    Vec3 from = at.add(f.scale(3.6 + k * 0.8)).subtract(side.scale(1.7)).add(Mth.sin(t * 5.1f) * shake, 0.35 + Mth.cos(t * 6.3f) * shake, 0);
                    s.lookAt(from, at.add(0, 1.35, 0));
                    s.fov = 48;
                    s.fadeColor = 0xBFE8FF;
                    s.fade = CinematicCamera.ease(t, Loom.S_FLASH - 4, Loom.S_FLASH);
                } else {
                    // low down before him, and back and back as he and then they come out of it
                    float k = CinematicCamera.ease(t, Loom.S_FLASH, Loom.S_BANNER), shake = 0.12f * (1 - CinematicCamera.lin(t, Loom.S_FLASH, Loom.S_FLASH + 30));
                    Vec3 from = at.add(f.scale(5.5 + 7.5 * k)).add(side.scale(1.2 - 3.4 * CinematicCamera.ease(t, Loom.S_HANDS, Loom.S_LEN))).add(Mth.sin(t * 4.7f) * shake, 0.7 + 0.9 * k + Mth.cos(t * 5.9f) * shake, 0);
                    s.lookAt(from, at.add(0, 2.3 + 0.5 * k, 0));
                    s.fov = 58;
                    s.fadeColor = 0xBFE8FF;
                    s.fade = 1 - CinematicCamera.ease(t, Loom.S_FLASH + 1, Loom.S_FLASH + 12);
                    CinematicCamera.returnToPlayer(s, t, Loom.S_LEN - 22, Loom.S_LEN);
                }
            }
        } : new CinematicCamera.Director() {
            static final int OPEN = 60, LEN = 186;

            @Override
            public int duration() {
                return LEN;
            }

            @Override
            public void frame(float t, CinematicCamera.Shot s) {
                if (t < OPEN) {
                    float k = CinematicCamera.ease(t, 0, OPEN);
                    s.lookAt(at.add(f.scale(7.5 - 3.2 * k)).add(side.scale(2.6 - 2 * k)).add(0, 1.2, 0), at.add(0, 2.4 - 0.7 * k, 0));
                    s.fov = 52;
                    s.fadeColor = 0xEAF7FF;
                    s.fade = CinematicCamera.ease(t, OPEN - 6, OPEN);
                } else {
                    // him, on his knees, on nobody's orders
                    float k = CinematicCamera.ease(t, OPEN, LEN - 20);
                    s.lookAt(at.add(f.scale(3.3 - 0.9 * k)).add(side.scale(1.5 - 0.6 * k)).add(0, 1.0, 0), at.add(0, 0.95, 0));
                    s.fov = 44;
                    s.fadeColor = 0xEAF7FF;
                    s.fade = 1 - CinematicCamera.ease(t, OPEN + 1, OPEN + 16);
                    CinematicCamera.returnToPlayer(s, t, LEN - 20, LEN);
                }
            }
        });
    }
}
