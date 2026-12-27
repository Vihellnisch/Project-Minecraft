package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.CameraShake;
import com.slop.projectminecraft.client.CinematicCamera;
import com.slop.projectminecraft.client.juice.ImpactFrame;
import com.slop.projectminecraft.client.render.ArcFx;
import com.slop.projectminecraft.identity.RingBurst;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

import static com.slop.projectminecraft.identity.RingBurst.*;

/**
 * Burst Forth's cutscene on the client (identity/RingBurst has the script): your body driven along it, the camera cutting with it
 * (close on the mask going on, round you through the threads, low behind you into the punch, alongside each dash, pulled out wide
 * on the coil, a frozen close-up of the mask with the name of it, the last dash from past them coming at the lens in slow motion,
 * the backflip from the side, then back to you), the caption, red streaks off the dashes, gold cuts on them, shakes on the coins.
 * Anyone else watching sees your body posed by the same script (RingKitClient).
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class RingBurstClient {
    private RingBurstClient() {}

    static final class Run {
        final int caster;
        final RingBurst s;
        final float height;
        int age;
        /** The server's done with it: you're where it set you down (the camera may still be on its way back). */
        boolean over;
        double last = -1;

        Run(int caster, RingBurst s, float height) {
            this.caster = caster;
            this.s = s;
            this.height = height;
        }

        double st(float partial) {
            return scriptTime(age + partial);
        }
    }

    static final Map<Integer, Run> RUNS = new HashMap<>();
    @Nullable static Object lastLevel;
    static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.82f, 0.06f, 0.1f), 1.6f),
            THREAD = new DustParticleOptions(new Vector3f(0.9f, 0.08f, 0.12f), 0.6f);

    public static void start(int caster, Vec3 p0, Vec3 v0) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        check(mc);
        float h = 1.8f;
        LivingEntity best = null;
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(v0, v0).inflate(1.5, 9, 1.5), e -> e.getId() != caster))
            if (best == null || e.distanceToSqr(v0) < best.distanceToSqr(v0)) best = e;
        if (best != null) h = best.getBbHeight();
        Run r = new Run(caster, new RingBurst(p0, v0), h);
        RUNS.put(caster, r);
        if (mc.player != null && mc.player.getId() == caster) CinematicCamera.play(new Cam(r));
    }

    /** The server's done with it (or cut it short): an early end takes the camera back now. */
    static void ended(int caster) {
        Run r = RUNS.get(caster);
        if (r == null) return;
        r.over = true;
        if (r.age < REAL_TOTAL - 20) {
            RUNS.remove(caster);
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getId() == caster) CinematicCamera.stop();
        }
    }

    /** The script's key for whoever's in it (their pose), or -1. */
    static float key(int caster, float partial) {
        Run r = RUNS.get(caster);
        return r == null || r.age > REAL_TOTAL ? -1 : (float) r.st(partial);
    }

    static void check(Minecraft mc) {
        if (mc.level == lastLevel) return;
        lastLevel = mc.level;
        if (mc.player != null && RUNS.containsKey(mc.player.getId())) CinematicCamera.stop();
        RUNS.clear();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        check(mc);
        for (Run r : RUNS.values()) {
            r.age++;
            double now = r.st(0);
            boolean mine = mc.player != null && mc.player.getId() == r.caster;
            java.util.function.DoublePredicate at = t -> t > r.last && t <= now;
            if (mine) {
                for (Hit h : HITS)
                    if (at.test(h.time())) {
                        CameraShake.add(h.time() == FIN_HIT ? 0.9f : h.time() == PUNCH ? 0.6f : 0.3f);
                        ImpactFrame.trigger(ImpactFrame.RED, h.time() == FIN_HIT ? 140 : h.time() == PUNCH ? 90 : 50);
                    }
                if (at.test(ALL)) CameraShake.add(0.6f);
                if (at.test(MASK_ON)) CameraShake.add(0.25f);
            }
            fx(mc.level, r, now, at);
            r.last = now;
        }
        RUNS.values().removeIf(r -> r.age > REAL_TOTAL + 2);
    }

    static boolean in(double t, double a, double b) {
        return t >= a && t < b;
    }

    static boolean dashing(double t) {
        for (int x : CROSS) if (in(t, x, x + 4)) return true;
        return in(t, STEP, STEP + 4) || in(t, FINAL, FINAL + 4);
    }

    static Vec3 rnd(RandomSource rs, double s) {
        return new Vec3(rs.nextGaussian() * s, rs.nextGaussian() * s, rs.nextGaussian() * s);
    }

    static void puff(ClientLevel lv, net.minecraft.core.particles.ParticleOptions o, Vec3 at, Vec3 v) {
        lv.addParticle(o, at.x, at.y, at.z, v.x, v.y, v.z);
    }

    /** One tick of the show at script time {@code now} (everyone near sees it). */
    static void fx(ClientLevel lv, Run r, double now, java.util.function.DoublePredicate at) {
        RandomSource rs = lv.random;
        RingBurst s = r.s;
        Vec3 P = s.player(now), V = s.v0.add(0, r.height * 0.55, 0), G = s.v0.add(0, 0.05, 0), head = P.add(0, 1.6, 0);
        // the mask going on: a burst of red round the head
        if (at.test(MASK_ON)) {
            for (int k = 0; k < 10; k++) puff(lv, RED, head.add(rnd(rs, 0.25)), rnd(rs, 0.12));
        }
        // the threads out of the mouth, drawn longer
        if (in(now, MASK_ON + 2, 28)) {
            Vec3 fc = s.facing(now);
            double len = 0.3 + (now - MASK_ON) * 0.05;
            for (int k = 0; k < 6; k++) {
                double q = k / 5.0;
                puff(lv, THREAD, head.add(0, -0.15 - q * 0.4, 0).add(fc.scale(0.3 + q * len)).add(rnd(rs, 0.02)), Vec3.ZERO);
            }
        }
        // the red streak off each dash, laid along its path
        Vec3 was = s.player(r.last >= 0 ? r.last : now);
        if (dashing(now) && was.distanceToSqr(P) > 0.04) {
            boolean fin = in(now, FINAL, FINAL + 4);
            ArcFx.addBeam(was.add(0, 0.7, 0), P.add(0, 0.7, 0), fin ? 18 : 12, fin ? 3.6f : 2.6f, 0.85f, 0.06f, 0.1f, false);
            ArcFx.addBeam(was.add(0, 0.8, 0), P.add(0, 0.8, 0), 8, 1.0f, 1f, 0.55f, 0.5f, false);
            ArcFx.addBeam(was.add(0, 0.05, 0), P.add(0, 0.05, 0), 30, 1.4f, 0.6f, 0.02f, 0.05f, false);
            for (int k = 0; k < 4; k++) puff(lv, RED, was.lerp(P, k / 4.0).add(rnd(rs, 0.2)).add(0, 0.7, 0), Vec3.ZERO);
        }
        // coiled: paint gathering round her feet
        if (in(now, COIL, FINAL))
            for (int k = 0; k < 2; k++) {
                double a = rs.nextDouble() * Math.PI * 2, rad = 1.6 + rs.nextDouble();
                Vec3 q = P.add(Math.cos(a) * rad, 0.1, Math.sin(a) * rad);
                puff(lv, RED, q, P.add(0, 0.5, 0).subtract(q).scale(0.08));
            }
        // each coin: a gold cut and a red one across them, paint thrown off
        for (Hit h : HITS) {
            if (!at.test(h.time())) continue;
            Vec3 hf = s.facing(h.time());
            ArcFx.addColoredSlash(V, hf.yRot((rs.nextFloat() - 0.5f) * 1.2f), rs.nextFloat() * (float) Math.PI, 1f, 0.82f, 0.36f);
            ArcFx.addColoredSlash(V, hf.yRot((rs.nextFloat() - 0.5f) * 1.2f), rs.nextFloat() * (float) Math.PI, 0.85f, 0.08f, 0.1f);
            for (int k = 0; k < 20; k++) puff(lv, RED, V, rnd(rs, 0.25));
            for (int k = 0; k < 6; k++) puff(lv, ParticleTypes.CRIT, V, rnd(rs, 0.5));
            if (h.time() == PUNCH) {
                puff(lv, ParticleTypes.FLASH, V, Vec3.ZERO);
                for (int k = 0; k < 24; k++) puff(lv, ParticleTypes.CLOUD, G.add(rnd(rs, 0.3)), rnd(rs, 0.15).add(0, 0.05, 0));
            }
            if (h.time() != FIN_HIT) continue;
            // the last: a fan of gold claw marks, a streak of red along the floor, a burst of paint
            puff(lv, ParticleTypes.FLASH, V, Vec3.ZERO);
            for (int k = 0; k < 7; k++)
                ArcFx.addColoredSlash(V.add(rnd(rs, 0.4)), new Vec3(rs.nextGaussian(), rs.nextGaussian() * 0.3, rs.nextGaussian()), rs.nextFloat() * 6.28f,
                        1f, 0.7f + rs.nextFloat() * 0.2f, 0.3f);
            for (int k = 0; k < 60; k++) puff(lv, RED, V, rnd(rs, 0.45));
        }
        if (at.test(ALL))
            for (int k = 0; k < 40; k++) {
                Vec3 d = new Vec3(Math.cos(k * Math.PI / 20), 0, Math.sin(k * Math.PI / 20));
                puff(lv, RED, G.add(d.scale(1.5 + rs.nextDouble() * 6)).add(0, 0.2, 0), d.scale(0.05).add(0, 0.05, 0));
            }
    }

    /** Your body along the script. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof LocalPlayer p) || p != Minecraft.getInstance().player) return;
        Run r = RUNS.get(p.getId());
        if (r == null || r.over || r.age > REAL_TOTAL) return;
        double t = scriptTime(r.age + 1);
        Vec3 to = r.s.player(t);
        p.setPos(to.x, to.y, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        float yaw = yaw(r.s.facing(t));
        p.setYRot(yaw);
        p.yBodyRot = yaw;
        p.yHeadRot = yaw;
    }

    // ------------------------------------------------------------------ the cut-in's caption

    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Run r = RUNS.get(mc.player.getId());
        if (r == null) return;
        float partial = dt.getGameTimeDeltaPartialTick(true);
        float since = r.age + partial - realOf(CUTIN), len = 40;
        if (since < 0 || since > len) return;
        Font font = mc.font;
        int w = g.guiWidth(), h = g.guiHeight();
        float k = since / len;
        int a = (int) (255 * Math.min(Mth.clamp(k * 8, 0, 1), Mth.clamp((1 - k) * 4, 0, 1)));
        if (a <= 8) return;
        String top = Component.translatable("gui.projectminecraft.ring_burst.cutin").getString().toUpperCase();
        String name = Component.translatable("gui.projectminecraft.mirror.ring.skill.burst_forth.name").getString();
        float sc = font.width(name) * 2 > w - 80 ? (w - 80f) / font.width(name) : 2;
        int y = (int) (h * 0.72f), slide = (int) ((1 - Mth.clamp(k * 6, 0, 1)) * -140);
        int bw = (int) Math.max(font.width(top), font.width(name) * sc) + 24;
        int red = 0xD02818, white = 0xE4E2DC;
        g.fill(24 + slide, y - 4, 24 + slide + Math.min(bw, w - 40), y + 30, Math.min(200, a) << 24);
        g.fill(24 + slide, y - 4, 27 + slide, y + 30, (a << 24) | red);
        g.drawString(font, top, 34 + slide, y, (a << 24) | white, false);
        g.pose().pushPose();
        g.pose().translate(34 + slide, y + 10, 0);
        g.pose().scale(sc, sc, 1);
        g.drawString(font, name, 0, 0, (a << 24) | 0xF03028, false);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ the camera

    static final class Cam implements CinematicCamera.Director {
        final Run r;

        Cam(Run r) {
            this.r = r;
        }

        @Override
        public int duration() {
            return REAL_TOTAL;
        }

        @Override
        public void frame(float realT, CinematicCamera.Shot shot) {
            double t = scriptTime(realT);
            RingBurst s = r.s;
            Vec3 f = s.f, side = s.r;
            Vec3 feet = s.player(t), P = feet.add(0, 1.1, 0), head = feet.add(0, 1.6, 0), V = s.v0.add(0, r.height * 0.55, 0), mid = P.lerp(V, 0.5),
                    fc = s.facing(t);
            float ft = (float) t;
            shot.letterbox = 1;
            shot.fov = 70;
            if (t < 20) {
                // the mask going on: close on the face, from the front
                float k = CinematicCamera.ease(ft, 0, 20);
                shot.lookAt(head.add(fc.scale(2.6 - 0.8 * k)).add(side.scale(0.5)).add(0, 0.05, 0), head.add(0, -0.05, 0));
                shot.fov = 50;
            } else if (t < STEP) {
                // the threads: round her slowly, low, on the arm
                double ang = Math.toDegrees(Math.atan2(f.z, f.x)) + 60 - (t - 20) * 3.5;
                shot.lookAt(CinematicCamera.orbit(P, 3.0, -0.2, ang), P.add(0, 0.1, 0));
                shot.fov = 58;
            } else if (t < PUNCH - 1) {
                // in low behind her, the giant paw drawn back
                shot.lookAt(P.subtract(f.scale(2.6)).add(side.scale(1.4)).add(0, -0.1, 0), P.lerp(V, 0.6));
                shot.fov = 66;
            } else if (t < X1) {
                // the punch from the side
                shot.lookAt(mid.add(side.scale(4.2)).add(0, 0.3, 0), mid);
                shot.fov = 62;
                shot.roll = -4;
            } else if (t < TURN) {
                // the four dashes: alongside, then wide from the other side, behind, high
                int i = t < X2 ? 0 : t < X3 ? 1 : t < X4 ? 2 : 3;
                switch (i) {
                    case 0 -> track(shot, P, fc, side, 1);
                    case 1 -> shot.lookAt(V.subtract(side.scale(6.5)).add(0, 1.2, 0), V.lerp(P, 0.3));
                    case 2 -> track(shot, P, fc, side, -1);
                    default -> shot.lookAt(CinematicCamera.orbit(V, 5.5, 3.6, Math.toDegrees(Math.atan2(side.z, side.x)) + 25), V);
                }
                if (i % 2 == 1) shot.fov = 72;
            } else if (t < CUTIN) {
                // coiled: pulled out wide, pushing back in on her
                float k = CinematicCamera.ease(ft, TURN, CUTIN);
                shot.lookAt(P.add(side.scale(6 - 2.5 * k)).subtract(f.scale(1.2)).add(0, 1.0 - 0.6 * k, 0), P.lerp(V, 0.3));
                shot.fov = 64;
            } else if (t < FINAL) {
                // the cut-in: the mask, frozen, a red cast (crouched: her head's low and forward)
                Vec3 mask = feet.add(0, 0.95, 0).add(fc.scale(0.45));
                shot.lookAt(mask.add(fc.scale(2.1)).add(side.scale(0.6)).add(0, 0.15, 0), mask.add(0, 0.05, 0));
                shot.fov = 44;
                shot.roll = -8;
                shot.fadeColor = 0x400000;
                shot.fade = 0.25f;
            } else if (t < 126) {
                // the last dash: from past them, low, coming at the lens
                shot.lookAt(s.v0.add(f.scale(9.5)).add(side.scale(1.8)).add(0, 1.6, 0), P);
                shot.fov = 60;
            } else if (t < FLIP0 - 2) {
                shot.lookAt(mid.add(side.scale(6)).add(0, 1.0, 0), P.lerp(V, 0.3));
                shot.fov = 64;
            } else {
                // the backflip from the side
                shot.lookAt(P.add(side.scale(5.2)).subtract(f.scale(1.0)).add(0, 0.4, 0), P);
                shot.fov = 62;
            }
            if (slow(t) && t >= FINAL) {
                shot.fadeColor = 0x300000;
                shot.fade = 0.15f;
            }
            if (t >= FIN_HIT && t < FIN_HIT + 2) {
                shot.fadeColor = 0xFFFFFF;
                shot.fade = (float) (1 - (t - FIN_HIT) / 2);
            }
            CinematicCamera.returnToPlayer(shot, realT, REAL_TOTAL - 14, REAL_TOTAL);
        }

        /** Low along a dash: behind her and to the side, looking where she goes. */
        static void track(CinematicCamera.Shot shot, Vec3 P, Vec3 fc, Vec3 side, int sgn) {
            shot.lookAt(P.subtract(fc.scale(3.0)).add(side.scale(1.4 * sgn)).add(0, 0.1, 0), P.add(fc.scale(2.5)));
            shot.fov = 84;
        }
    }
}
