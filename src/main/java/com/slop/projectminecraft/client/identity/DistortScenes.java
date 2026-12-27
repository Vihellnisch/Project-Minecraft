package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.client.CinematicCamera;
import com.slop.projectminecraft.identity.DistortForm;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The camera for the Messenger's distortion and for what ends it (DistortForm.T_* and E_* are the beats; DistortClient draws them). */
final class DistortScenes {
    private DistortScenes() {}

    static final int FLASH = 0xBFE8FF;

    abstract static class Scene implements CinematicCamera.Director {
        Vec3 me;
        final Vec3 f, side;

        Scene(Vec3 me, Vec3 f) {
            this.me = me;
            this.f = f;
            side = new Vec3(-f.z, 0, f.x);
        }

        private Vec3 last = Vec3.ZERO;
        private int pick;

        /** Who a shot that looks there is of: what's before the camera starts at them, never at a point that may be past a ceiling. */
        Vec3 whose(Vec3 look) {
            return me;
        }

        /**
         * From there, as long as nothing's in the way. In a narrow place, where that would leave it in their face, from along it instead:
         * chosen once for each shot, so it doesn't jump about in one.
         */
        void shot(CinematicCamera.Shot s, Vec3 from, Vec3 look, float fov) {
            Vec3 at = clear(whose(look).add(0, 1, 0), look), off = from.subtract(look);
            double ahead = off.dot(f), up = Mth.clamp(off.y, -0.4, 0.4);
            Vec3[] ways = {from.subtract(at), f.scale(ahead).add(0, off.y, 0), f.scale(ahead).add(0, up, 0), f.scale(Math.max(ahead, 5)).add(0, up, 0)};
            if (from.distanceTo(last) > 1.5) {
                pick = 0;
                double most = clear(at, from).distanceTo(at);
                if (most < Math.min(3, 0.6 * ways[0].length())) for (int i = 1; i < ways.length; i++) {
                    double d = clear(at, at.add(ways[i])).distanceTo(at);
                    if (d > most + 0.5) {
                        most = d;
                        pick = i;
                    }
                }
            }
            last = from;
            s.lookAt(clear(at, at.add(ways[pick])), at);
            s.fov = fov;
        }

        /** As far as that from here, or this side of the wall there is between. */
        private static Vec3 clear(Vec3 here, Vec3 there) {
            var mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || here.distanceToSqr(there) < 1e-4) return there;
            var hit = mc.level.clip(new ClipContext(here, there, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() == HitResult.Type.MISS) return there;
            Vec3 back = here.subtract(hit.getLocation());
            return hit.getLocation().add(back.normalize().scale(Math.min(0.3, back.length() * 0.5)));
        }

        /** Over their shoulder, at what's before them, and into their eyes. */
        void over(CinematicCamera.Shot s, float t, float from, float to, double back, double up) {
            float k = CinematicCamera.ease(t, from, to);
            shot(s, on(me, -back + 0.8 * k, 0.9 - 0.9 * k, up), on(me, 7, 0, 1.2), 66);
            CinematicCamera.returnToPlayer(s, t, from + 5, to);
        }

        Vec3 on(Vec3 c, double ahead, double aside, double up) {
            return c.add(f.scale(ahead)).add(side.scale(aside)).add(0, up, 0);
        }
    }

    static final class Turn extends Scene {
        Turn(Vec3 me, Vec3 f) {
            super(me, f);
        }

        @Override
        public int duration() {
            return DistortForm.T_LEN;
        }

        @Override
        public void frame(float t, CinematicCamera.Shot s) {
            // (the blow pushes them back a little: with them, or they're half out of the picture)
            var p = Minecraft.getInstance().player;
            if (p != null && p.position().distanceToSqr(me) < 9) me = p.getPosition(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
            if (t < 13) {
                // it should have killed them
                float k = CinematicCamera.ease(t, 0, 13);
                shot(s, on(me, 3.4 - 0.5 * k, 1.5, 0.75), on(me, 0, 0, 1.0), 48);
            } else if (t < DistortForm.T_BURST) {
                float k = CinematicCamera.lin(t, 13, DistortForm.T_BURST), shake = 0.05f * k * k;
                shot(s, on(me, 2.7 + 0.5 * k, -0.9, 1.0).add(Mth.sin(t * 5.1f) * shake, Mth.cos(t * 6.3f) * shake, 0), on(me, 0, 0, 1.25), 46);
                s.roll = 5 * k;
                s.fadeColor = FLASH;
                s.fade = CinematicCamera.ease(t, DistortForm.T_BURST - 4, DistortForm.T_BURST);
            } else if (t < DistortForm.T_HANDS + 2) {
                // up at the face there is now, till the lock's on it
                float k = CinematicCamera.ease(t, DistortForm.T_BURST, DistortForm.T_LOCK), hit = t < DistortForm.T_LOCK ? 0 : 1 - CinematicCamera.lin(t, DistortForm.T_LOCK, DistortForm.T_LOCK + 5);
                shot(s, on(me, 4.5 - 0.9 * k + 0.35 * hit, 1.3 - 0.5 * k, 2.3 + 0.3 * k), on(me, 0, 0, 2.85 + 0.4 * k), 54 - 8 * k + 5 * hit);
                s.roll = 3 * hit * Mth.sin(t * 4);
                s.fadeColor = FLASH;
                s.fade = 1 - CinematicCamera.ease(t, DistortForm.T_BURST, DistortForm.T_BURST + 7);
            } else if (t < DistortForm.T_LEN - 15) {
                // from low down, and back, as the claws come up
                float k = CinematicCamera.ease(t, DistortForm.T_HANDS + 2, DistortForm.T_LEN - 15);
                shot(s, on(me, 6.0 + 2.6 * k, -1.8 + 1.2 * k, 0.55 + 0.5 * k), on(me, 0, 0, 1.9), 60);
            } else {
                over(s, t, DistortForm.T_LEN - 15, DistortForm.T_LEN, 6.5, 3.9);
            }
        }
    }

    static final class Ending extends Scene {
        final Vec3 at;
        final double far;

        Ending(Vec3 me, Vec3 at) {
            super(me, at.subtract(me).multiply(1, 0, 1).lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : at.subtract(me).multiply(1, 0, 1).normalize());
            this.at = at;
            far = at.subtract(me).horizontalDistance();
        }

        @Override
        Vec3 whose(Vec3 look) {
            return look.subtract(me).multiply(1, 0, 1).lengthSqr() < look.subtract(at).multiply(1, 0, 1).lengthSqr() ? me : at;
        }

        @Override
        public int duration() {
            return DistortForm.E_OFF + DistortForm.B_LEN;
        }

        @Override
        public void frame(float t, CinematicCamera.Shot s) {
            final int face = 20, over = 38, under = DistortForm.E_DROP + 3, wide = DistortForm.E_LAND + 2;
            s.fadeColor = FLASH;
            if (t < face) {
                // past whoever it is, as the claws shut on them
                float k = CinematicCamera.ease(t, 0, face);
                shot(s, on(at, 3.8 - 0.5 * k, 2.6 - 0.6 * k, 0.9), at.lerp(me, 0.4).add(0, 1.7, 0), 64);
            } else if (t < over) {
                // it calls
                float k = CinematicCamera.ease(t, face, over);
                shot(s, on(me, 3.7 - 0.6 * k, 1.3 - 0.5 * k, 2.7), on(me, 0, 0, 3.05), 48);
                s.roll = -4 * k;
            } else if (t < under) {
                // all of it: it, whoever it has, and what's coming through the ring over them
                float k = CinematicCamera.ease(t, over, under);
                shot(s, on(at, -4, 27 - 3 * k, 5), at.add(0, 14.5 - 1.5 * k, 0), 80);
            } else if (t < wide) {
                // and from the floor, looking up at it
                shot(s, on(at, -1.5, 7.5, 0.5), at.add(0, 5.5, 0), 74);
                s.fade = 0.85f * CinematicCamera.ease(t, DistortForm.E_LAND - 1, DistortForm.E_LAND + 1);
            } else if (t < DistortForm.E_OFF) {
                float k = CinematicCamera.ease(t, wide, DistortForm.E_OFF);
                shot(s, on(at, 3 + 2 * k, 13 + 4 * k, 2.2 + 3.2 * k), at.lerp(me, 0.25).add(0, 6 - 1.5 * k, 0), 66);
                s.fade = 0.85f * (1 - CinematicCamera.ease(t, wide, wide + 6)) + CinematicCamera.ease(t, DistortForm.E_OFF - 4, DistortForm.E_OFF);
            } else if (t >= DistortForm.E_OFF + DistortForm.B_LEN - 13) {
                over(s, t, DistortForm.E_OFF + DistortForm.B_LEN - 13, DistortForm.E_OFF + DistortForm.B_LEN, 4, 2.3);
            } else {
                // themselves, what's left of them
                float k = CinematicCamera.ease(t, DistortForm.E_OFF, DistortForm.E_OFF + 20);
                shot(s, on(me, Math.min(far * 0.75, 3.4 - 0.6 * k), -1.3, 1.0), on(me, 0, 0, 0.95), 46);
                s.fade = 1 - CinematicCamera.ease(t, DistortForm.E_OFF, DistortForm.E_OFF + 9);
            }
        }
    }
}
