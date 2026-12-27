package com.slop.projectminecraft.client.identity;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.CameraShake;
import com.slop.projectminecraft.client.CinematicCamera;
import com.slop.projectminecraft.client.juice.ImpactFrame;
import com.slop.projectminecraft.client.render.ArcFx;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import com.slop.projectminecraft.identity.ThumbFlurry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

import static com.slop.projectminecraft.identity.ThumbFlurry.*;

/**
 * The Flurry's cutscene on the client (identity/ThumbFlurry has the script): your body driven along it, the camera cutting with it
 * (the charge from the side, low along each dash, a frozen close-up on you with the name of it, round them through the spin, up
 * at you over them, the slam close and slow, then back to you), the cut-in's caption, the white flash, shakes on the cuts. Anyone
 * else watching sees your body posed by the same script (ThumbKitClient).
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class ThumbFlurryClient {
    private ThumbFlurryClient() {}

    static final class Run {
        final int caster;
        final ThumbFlurry s;
        final float height;
        int age;
        /** The server's done with it: you're where it set you down (the camera may still be on its way back). */
        boolean over;
        double last = -1;
        /** (Where the blade's flame trail last left off.) */
        @Nullable Vec3 lastTip, lastMid;

        Run(int caster, ThumbFlurry s, float height) {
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

    public static void start(int caster, Vec3 p0, Vec3 v0) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        check(mc);
        float h = 1.8f;
        LivingEntity best = null;
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(v0, v0).inflate(1.5, 9, 1.5), e -> e.getId() != caster))
            if (best == null || e.distanceToSqr(v0) < best.distanceToSqr(v0)) best = e;
        if (best != null) h = best.getBbHeight();
        Run r = new Run(caster, new ThumbFlurry(p0, v0), h);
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

    public static boolean active(int caster) {
        return RUNS.containsKey(caster);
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
            if (mine) {
                for (Hit h : HITS)
                    if (h.time() > r.last && h.time() <= now) {
                        CameraShake.add(h.coin() == 3 ? 0.9f : h.coin() > 0 ? 0.45f : 0.22f);
                        if (h.coin() > 0) ImpactFrame.trigger(ImpactFrame.RED, h.coin() == 3 ? 140 : 70);
                    }
                if (r.last < GO1 && now >= GO1 || r.last < GO2 && now >= GO2 || r.last < GO3 && now >= GO3) CameraShake.add(0.3f);
            }
            fx(mc.level, r, now);
            r.last = now;
        }
        RUNS.values().removeIf(r -> r.age > REAL_TOTAL + 2);
    }

    // ------------------------------------------------------------------ the fire

    static boolean in(double t, double a, double b) {
        return t >= a && t < b;
    }

    static boolean dashing(double t) {
        return in(t, GO1, PAST1) || in(t, BACK0, BACK1) || in(t, GO2, PAST2) || in(t, FIN0, FIN1) || in(t, SLAM0, SLAM + 1);
    }

    /** How hard the dadao's tubes fire at t: flat out off each Blast, full through the dashes and cuts, a flicker while charging. */
    static float jet(double t) {
        if (vanished(t)) return 0;
        for (int go : new int[]{GO1, BACK0, GO2, GO3}) if (in(t, go, go + 2)) return 2;
        if (dashing(t) || in(t, SPIN0, SPIN1) || in(t, IMPACT - 2, FIN0)) return 1;
        if (in(t, CROUCH, GO1) || in(t, SLIDE1 + 4, GO3) || in(t, BACK1, GO2) || in(t, APPEAR, SLAM0)) return 0.35f;
        return 0;
    }

    /** The blade's cutting (its flame trail drawn). */
    static boolean cutting(double t) {
        if (vanished(t) || in(t, CUTIN, SWING)) return false;
        if (dashing(t) || in(t, SPIN0, SPIN1) || in(t, IMPACT - 2, FIN1) || in(t, 42, BACK0)) return true;
        return false;
    }

    /** (ThumbKitClient.recordBlade, every frame it's drawn: the flame trail off its edge, laid down as it moves.) */
    static void bladeDrawn(int caster, ThumbKitClient.Blade b, float partial) {
        Run r = RUNS.get(caster);
        if (r == null) return;
        Vec3 mid = b.base.lerp(b.tip, 0.45);
        if (!cutting(r.st(partial)) || r.lastTip == null || r.lastMid == null) {
            r.lastTip = b.tip;
            r.lastMid = mid;
            return;
        }
        double moved = r.lastTip.distanceToSqr(b.tip);
        if (moved < 0.09) return;
        if (moved < 36) {
            ArcFx.addBeam(r.lastTip, b.tip, 7, 1.7f, 1f, 0.3f, 0.05f, false);
            ArcFx.addBeam(r.lastMid, mid, 6, 1.2f, 1f, 0.72f, 0.25f, false);
        }
        r.lastTip = b.tip;
        r.lastMid = mid;
    }

    static void puff(ClientLevel lv, ParticleOptions o, Vec3 at, Vec3 v) {
        lv.addParticle(o, at.x, at.y, at.z, v.x, v.y, v.z);
    }

    static Vec3 rnd(RandomSource rs, double s) {
        return new Vec3(rs.nextGaussian() * s, rs.nextGaussian() * s, rs.nextGaussian() * s);
    }

    /** One tick of the show at script time {@code now} (everyone near sees it). */
    static void fx(ClientLevel lv, Run r, double now) {
        RandomSource rs = lv.random;
        ThumbFlurry s = r.s;
        Entity who = lv.getEntity(r.caster);
        ThumbKitClient.Blade b = ThumbKitClient.blade(r.caster);
        boolean fresh = b != null && who != null && who.tickCount - b.tick <= 2 && b.mouth[0] != null;
        Vec3 P = s.player(now), fc = s.facing(now), V = s.v0.add(0, r.height * 0.55, 0), G = s.v0.add(0, 0.1, 0);
        // the tubes on the blade's back roaring
        float j = jet(now);
        if (fresh && j > 0)
            for (int i = 0; i < 6; i++) {
                if (rs.nextFloat() > j * 0.85f) continue;
                Vec3 m = b.mouth[i], d = b.jet[i];
                double sp = 0.1 + 0.12 * j;
                puff(lv, ParticleTypes.FLAME, m, d.scale(sp).add(rnd(rs, 0.015)));
                if (j >= 1) puff(lv, ParticleTypes.FLAME, m.add(d.scale(0.15)), d.scale(sp * 1.7).add(rnd(rs, 0.02)));
                if (j >= 2 || rs.nextFloat() < 0.08f * j) puff(lv, ParticleTypes.LAVA, m, Vec3.ZERO);
                if (rs.nextFloat() < 0.25f) puff(lv, ParticleTypes.SMOKE, m.add(d.scale(0.3)), d.scale(0.04));
            }
        // the body's flame trail through every dash, the ground left burning
        Vec3 was = s.player(r.last >= 0 ? r.last : now);
        if (dashing(now) && was.distanceToSqr(P) > 0.04 && !vanished(now)) {
            ArcFx.addBeam(was.add(0, 0.95, 0), P.add(0, 0.95, 0), 11, 3.4f, 1f, 0.36f, 0.06f, false);
            ArcFx.addBeam(was.add(0, 1.05, 0), P.add(0, 1.05, 0), 7, 1.3f, 1f, 0.85f, 0.4f, false);
            for (int k = 0; k < 4; k++) {
                Vec3 q = was.lerp(P, k / 4.0).add(rs.nextGaussian() * 0.25, 0.05, rs.nextGaussian() * 0.25);
                puff(lv, ParticleTypes.FLAME, q, new Vec3(0, 0.02 + rs.nextDouble() * 0.03, 0));
                if (k % 2 == 0) puff(lv, ParticleTypes.SMALL_FLAME, q.add(0, 0.6, 0), fc.scale(-0.08));
            }
        }
        // charging: embers spiralling in to you
        if (in(now, CROUCH, GO1) || in(now, SLIDE1, GO3))
            for (int k = 0; k < 3; k++) {
                double a = r.age * 0.45 + k * 2.09, rad = 2.8 - ((r.age * 0.12 + k * 0.33) % 1) * 2.3;
                Vec3 q = P.add(Math.cos(a) * rad, 0.15 + rs.nextDouble() * 0.4, Math.sin(a) * rad);
                puff(lv, ParticleTypes.FLAME, q, P.add(0, 0.6, 0).subtract(q).scale(0.06));
            }
        java.util.function.DoublePredicate at = t -> t > r.last && t <= now;
        // each Blast: a cone of fire out behind, a flash, the dust thrown out round your feet
        for (int go : new int[]{GO1, BACK0, GO2, GO3})
            if (at.test(go)) {
                Vec3 from = fresh ? b.base : P.add(0, 1.1, 0), back = s.facing(go).scale(-1);
                for (int k = 0; k < 30; k++) puff(lv, ParticleTypes.FLAME, from, back.scale(0.3 + rs.nextDouble() * 0.45).add(rnd(rs, 0.09)));
                for (int k = 0; k < 6; k++) puff(lv, ParticleTypes.LAVA, from, Vec3.ZERO);
                puff(lv, ParticleTypes.FLASH, from, Vec3.ZERO);
                for (int k = 0; k < 16; k++) {
                    Vec3 d = new Vec3(Math.cos(k * Math.PI / 8), 0, Math.sin(k * Math.PI / 8));
                    puff(lv, ParticleTypes.POOF, P.add(d.scale(0.4)).add(0, 0.1, 0), d.scale(0.28));
                }
            }
        // gone in a column of smoke and fire; back high over them in a burst of it
        if (at.test(GO3 + 1))
            for (int k = 0; k < 30; k++) {
                puff(lv, ParticleTypes.LARGE_SMOKE, P.add(rnd(rs, 0.35)).add(0, 1, 0), new Vec3(0, 0.15 + rs.nextDouble() * 0.2, 0));
                puff(lv, ParticleTypes.FLAME, P.add(rnd(rs, 0.3)).add(0, 0.5, 0), new Vec3(0, 0.25 + rs.nextDouble() * 0.35, 0));
            }
        if (at.test(APPEAR)) {
            for (int k = 0; k < 28; k++) puff(lv, ParticleTypes.FLAME, P.add(0, 1, 0), rnd(rs, 0.18));
            puff(lv, ParticleTypes.FLASH, P.add(0, 1, 0), Vec3.ZERO);
        }
        // every cut: a red crescent across them, sparks
        for (Hit h : HITS) {
            if (!at.test(h.time())) continue;
            Vec3 hf = s.facing(h.time());
            ArcFx.addColoredSlash(V, hf.yRot((rs.nextFloat() - 0.5f) * 1.2f), rs.nextFloat() * (float) Math.PI, 1f, 0.22f, 0.05f);
            if (h.coin() > 0) ArcFx.addColoredSlash(V, hf.yRot((rs.nextFloat() - 0.5f) * 1.2f), rs.nextFloat() * (float) Math.PI, 1f, 0.72f, 0.2f);
            for (int k = 0; k < 16; k++) puff(lv, ParticleTypes.FLAME, V, rnd(rs, 0.16));
            for (int k = 0; k < 8; k++) puff(lv, ParticleTypes.CRIT, V, rnd(rs, 0.5));
            for (int k = 0; k < 3; k++) puff(lv, ParticleTypes.LAVA, V, Vec3.ZERO);
            if (h.coin() != 3) continue;
            // the slam: a wall of red cuts, a pillar of fire, fire running out along the ground, a ring of it burning
            for (int k = 0; k < 9; k++)
                ArcFx.addColoredSlash(V.add(rnd(rs, 0.5)), new Vec3(rs.nextGaussian(), rs.nextGaussian() * 0.4, rs.nextGaussian()), rs.nextFloat() * 6.28f,
                        1f, 0.12f + rs.nextFloat() * 0.25f, 0.04f);
            for (int k = 0; k < 60; k++)
                puff(lv, ParticleTypes.FLAME, G.add(rs.nextGaussian() * 0.45, rs.nextDouble() * 0.5, rs.nextGaussian() * 0.45), new Vec3(0, 0.3 + rs.nextDouble() * 0.6, 0));
            for (int k = 0; k < 16; k++) {
                Vec3 d = new Vec3(Math.cos(k * Math.PI / 8 + 0.2), 0, Math.sin(k * Math.PI / 8 + 0.2));
                ArcFx.addBeam(G.add(d.scale(0.6)), G.add(d.scale(4.8)), 16, 2.2f, 1f, 0.42f, 0.08f, false);
            }
            for (int k = 0; k < 48; k++) {
                Vec3 d = new Vec3(Math.cos(k * Math.PI / 24), 0, Math.sin(k * Math.PI / 24));
                puff(lv, ParticleTypes.FLAME, G.add(d.scale(4.6)), d.scale(0.06).add(0, 0.05, 0));
                if (k % 3 == 0) puff(lv, ParticleTypes.LARGE_SMOKE, G.add(d.scale(4.2)).add(0, 0.3, 0), d.scale(0.12));
            }
            for (int k = 0; k < 14; k++) puff(lv, ParticleTypes.LAVA, G, Vec3.ZERO);
        }
    }

    /** Your body along the script (as FuriosoClient drives it). */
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

    /** Gone in the smoke: not drawn. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderPlayer(RenderPlayerEvent.Pre e) {
        Run r = RUNS.get(e.getEntity().getId());
        if (r != null && vanished(r.st(e.getPartialTick()))) e.setCanceled(true);
    }

    // ------------------------------------------------------------------ the cut-in's caption

    public static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Run r = RUNS.get(mc.player.getId());
        if (r == null) return;
        float partial = dt.getGameTimeDeltaPartialTick(true);
        // real ticks since the cut-in froze, for an even slide whatever the slowing
        caption(g, r.age + partial - realOf(CUTIN), Component.translatable("gui.projectminecraft.mirror.thumb.skill.flurry.key").getString(),
                Component.translatable("gui.projectminecraft.mirror.thumb.skill.flurry.name").getString(), 0xD02818, 0xF0C040);
    }

    /** A cut-in's caption, {@code since} ticks after it froze: a line in {@code gold}, the move's name big under it, a {@code red} bar. */
    static void caption(GuiGraphics g, float since, String top, String name, int red, int gold) {
        if (since < 0 || since > 34) return;
        Font font = Minecraft.getInstance().font;
        int w = g.guiWidth(), h = g.guiHeight();
        float k = since / 34f;
        int a = (int) (255 * Math.min(Mth.clamp(k * 8, 0, 1), Mth.clamp((1 - k) * 4, 0, 1)));
        if (a <= 8) return;
        top = top.toUpperCase();
        int y = (int) (h * 0.72f), slide = (int) ((1 - Mth.clamp(k * 6, 0, 1)) * -140);
        int bw = Math.max(font.width(top), font.width(name) * 2) + 24;
        g.fill(24 + slide, y - 4, 24 + slide + Math.min(bw, w - 40), y + 30, Math.min(200, a) << 24);
        g.fill(24 + slide, y - 4, 27 + slide, y + 30, (a << 24) | red);
        g.drawString(font, top, 34 + slide, y, (a << 24) | gold, false);
        g.pose().pushPose();
        g.pose().translate(34 + slide, y + 10, 0);
        float sc = font.width(name) * 2 > w - 80 ? (w - 80f) / font.width(name) : 2;
        g.pose().scale(sc, sc, 1);
        g.drawString(font, name, 0, 0, (a << 24) | 0xFFFFFF, false);
        g.pose().popPose();
    }

    static int realOf(int script) {
        int real = 0;
        while (scriptTime(real) < script && real < REAL_TOTAL) real++;
        return real;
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
            ThumbFlurry s = r.s;
            Vec3 f = s.f, side = s.r, up = new Vec3(0, 1, 0);
            Vec3 P = s.player(t).add(0, 1.2, 0), V = s.v0.add(0, r.height * 0.55, 0), mid = P.lerp(V, 0.5), fc = s.facing(t);
            float ft = (float) t;
            shot.letterbox = 1;
            shot.fov = 70;
            if (t < GO1) {
                // the charge: from the side, pushing in on you
                float k = CinematicCamera.ease(ft, 0, GO1);
                shot.lookAt(P.add(side.scale(5.5 - 2.5 * k)).subtract(f.scale(1.5 - 0.8 * k)).add(up.scale(0.5 - 0.3 * k)), P.lerp(V, 0.2));
                shot.fov = 62;
            } else if (t < CUTIN) {
                track(shot, P, fc, side, 1);
            } else if (t < SWING) {
                // the cut-in: close on your face, frozen, a red cast
                shot.lookAt(P.add(fc.scale(2.4)).add(side.scale(0.7)).add(0, 0.2, 0), P.add(0, 0.2, 0));
                shot.fov = 50;
                shot.roll = -8;
                shot.fadeColor = 0x400000;
                shot.fade = 0.25f;
            } else if (t < BACK0) {
                shot.lookAt(mid.add(side.scale(5)).add(0, 0.8, 0), mid);
                shot.fov = 66;
            } else if (t < BACK1) {
                track(shot, P, fc, side, -1);
            } else if (t < GO2) {
                // aimed over your shoulder at them
                shot.lookAt(P.subtract(fc.scale(1.7)).add(side.scale(0.9)).add(0, 0.45, 0), V);
                shot.fov = 55;
            } else if (t < PAST2) {
                track(shot, P, fc, side, 1);
            } else if (t < SPIN1) {
                // round them with you, the other way
                double ang = Math.toDegrees(Math.atan2(f.z, f.x)) + 120 - (t - SPIN0) * 14;
                shot.lookAt(CinematicCamera.orbit(V, 5.2, 1.0, ang), V);
                shot.fov = 72;
            } else if (t < FIN1) {
                shot.lookAt(V.add(side.scale(3.4)).subtract(f.scale(0.6)).add(0, -0.3, 0), mid);
                shot.fov = 62;
            } else if (t < GO3) {
                // slid back and crouched again: pulled out wide
                float k = CinematicCamera.ease(ft, FIN1, BURST);
                shot.lookAt(P.add(side.scale(4 + 3 * k)).subtract(f.scale(1 + 1.5 * k)).add(0, 0.6 + 0.9 * k, 0), P.lerp(V, 0.4));
                shot.fov = 64;
            } else if (t < FLASH) {
                // up over them: from low by them, looking up at you
                shot.lookAt(V.add(side.scale(4.2)).subtract(f.scale(2.2)).add(0, 1.2, 0), t < APPEAR ? V.add(0, 3, 0) : P.lerp(V, 0.25));
                shot.fov = 70;
            } else if (t < LAND) {
                // the slam, close and slow
                shot.lookAt(V.add(side.scale(3.0)).add(f.scale(0.4)).add(0, -0.1, 0), P.lerp(V, 0.5));
                shot.fov = 58;
                shot.roll = 5;
            } else {
                // landed past them, your back to it
                shot.lookAt(P.add(f.scale(3.6)).add(side.scale(0.6)).add(0, 0.1, 0), P.lerp(V, 0.35));
                shot.fov = 60;
            }
            if (slow(t) && t >= FLASH - 1) {
                shot.fadeColor = 0x300000;
                shot.fade = 0.15f;
            }
            if (t >= FLASH && t < FLASH + 2.5) {
                shot.fadeColor = 0xFFFFFF;
                shot.fade = (float) (1 - (t - FLASH) / 2.5);
            }
            CinematicCamera.returnToPlayer(shot, realT, REAL_TOTAL - 16, REAL_TOTAL);
        }

        /** Low along a dash: behind you and to the side, looking where you go. */
        static void track(CinematicCamera.Shot shot, Vec3 P, Vec3 fc, Vec3 side, int sgn) {
            shot.lookAt(P.subtract(fc.scale(3.2)).add(side.scale(1.3 * sgn)).add(0, 0.15, 0), P.add(fc.scale(2.5)));
            shot.fov = 86;
        }
    }
}
