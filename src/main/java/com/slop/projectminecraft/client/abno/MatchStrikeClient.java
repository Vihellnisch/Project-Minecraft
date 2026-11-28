package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.scorched.MatchStrike;
import com.slop.projectminecraft.client.render.FxRenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Strike the Match on the client: the burning blade in hand (its swings eased and overlapping, about its grip), the arms and
 * body in third person, and the strikes' fire in the world: Yi Sang's thrust leaves a streak of fire and a black smear of soot,
 * Rodion's crescent sweeps a wide arc of fire with a black trail outside it, Ryōshū's calligraphy writes the character stroke by
 * stroke before it ignites. The strikes land with camera shake, a hit-stop, an impact frame and a shockwave for the one striking.
 * Timing comes from the cannon's own data (MatchStrike), so it plays the same for everyone watching.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class MatchStrikeClient {
    private MatchStrikeClient() {
    }

    /** The blade's grip in the item box (tools/gen_scorched_gear.py prints it): the swings turn about it. */
    static final float GX = 8f, GY = 2.8f, GZ = 4.53f, LEN = 22f;

    /** What a strike began with, per player: the stage and tick, where they stood, which way they faced. */
    record Begin(int stage, long since, Vec3 pos, Vec3 fwd, Vec3 glyph) {
    }

    static final Map<Integer, Begin> BEGUN = new HashMap<>();
    static final Map<Integer, Integer> JUICED = new HashMap<>();

    // ------------------------------------------------------------------ easing

    static float clamp01(float x) {
        return Mth.clamp(x, 0, 1);
    }

    static float seg(float t, float a, float b) {
        return clamp01((t - a) / (b - a));
    }

    static float outCubic(float x) {
        float k = 1 - x;
        return 1 - k * k * k;
    }

    static float outQuint(float x) {
        float k = 1 - x;
        return 1 - k * k * k * k * k;
    }

    static float inOut(float x) {
        return x < 0.5f ? 4 * x * x * x : 1 - (float) Math.pow(-2 * x + 2, 3) / 2;
    }

    static float outBack(float x) {
        float c1 = 1.70158f, c3 = c1 + 1;
        return 1 + c3 * (float) Math.pow(x - 1, 3) + c1 * (float) Math.pow(x - 1, 2);
    }

    static float lerp(float k, float a, float b) {
        return a + (b - a) * k;
    }

    static float time(ItemStack s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        return mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(true) - MatchStrike.since(s);
    }

    /**
     * The blade's pose in a strike at time t (ticks): {tip up (deg), tip right (deg), roll (deg), dx, dy, dz (item units), scale}.
     * Between strikes (waiting for the next press) it rests a little raised, breathing.
     */
    static float[] bladePose(int stage, float t) {
        float up = 6, right = 0, roll = 0, dx = 0, dy = 0, dz = 0, sc = 1;
        int len = MatchStrike.LENGTH[stage];
        if (t > len) {
            // waiting: settle into a guard, the tip swaying a little
            float k = outCubic(seg(t, len, len + 6));
            up = lerp(k, 0, 8 + 2 * Mth.sin(t * 0.15f));
            right = lerp(k, 0, -4 + 2 * Mth.sin(t * 0.11f));
            return new float[]{up, right, 0, 0, 0, 0, 1};
        }
        switch (stage) {
            case 1 -> {
                // drawn out of the cannon in a flash, pulled back, then the lunge
                sc = lerp(outBack(seg(t, 0, 2.5f)), 0.5f, 1f);
                float back = outCubic(seg(t, 0, 3)), thrust = outQuint(seg(t, 3, 5)), ret = inOut(seg(t, 8, 12));
                dz = (1 - thrust) * 4 * back + thrust * (-11) * (1 - ret);
                up = lerp(back, 6, 12) * (1 - thrust) + thrust * (1 - ret) * (-2) + ret * 6;
                right = lerp(back, 0, 10) * (1 - thrust);
                roll = lerp(back, 0, -20) * (1 - thrust) + thrust * 15 * (1 - ret);
                dy = -1.5f * back * (1 - thrust);
            }
            case 2 -> {
                // wound up high to the right, then the wide sweep down to the left, then home
                float wind = outCubic(seg(t, 0, 4)), sweep = inOut(seg(t, 4, 8)), ret = inOut(seg(t, 9, 14));
                float r0 = lerp(wind, 0, 80), u0 = lerp(wind, 6, 55), roll0 = lerp(wind, 0, -35);
                right = lerp(sweep, r0, -95) * (1 - ret);
                up = lerp(sweep, u0, -25) * (1 - ret) + ret * 6;
                roll = lerp(sweep, roll0, 40) * (1 - ret);
                dy = (lerp(wind, 0, 3) * (1 - sweep) - 1.5f * sweep) * (1 - ret);
                dz = -3 * (float) Math.sin(sweep * Math.PI) * (1 - ret);
                dx = lerp(sweep, 2, -3) * wind * (1 - ret);
            }
            case 3 -> {
                // raised overhead, slammed down, held low and trembling while the character is written, kicked back by the blaze
                float raise = outCubic(seg(t, 0, 6)), slam = (float) Math.pow(seg(t, 6, 7.6f), 2), ign = outCubic(seg(t, 30, 33)), ret = inOut(seg(t, 34, 40));
                float shake = t > 8 && t < 30 ? 0.8f * Mth.sin(t * 2.7f) : 0;
                if (t < 7.6f) up = lerp(slam, lerp(raise, 6, 115), -50);
                else if (t < 30) up = -50 + shake;
                else up = ret > 0 ? lerp(ret, 20, 6) : lerp(ign, -50, 20);
                dy = lerp(raise, 0, 5) * (1 - slam) - 3 * slam * (1 - ign);
                dz = lerp(raise, 0, 3) * (1 - slam) - 2 * slam * (1 - ign) + 2.5f * ign * (1 - ret);
                roll = lerp(raise, 0, -10) * (1 - slam) + shake * 3;
                right = 6 * slam * (1 - ret);
            }
            default -> {
            }
        }
        return new float[]{up, right, roll, dx, dy, dz, sc};
    }

    /** Draws the blade for the cannon's item renderer (item space, 1 unit = 1/16), posed for the strike under way. */
    public static void renderBlade(ItemStack s, PoseStack pose, MultiBufferSource buffers, int light, int overlay, boolean firstPerson) {
        DreamingMesh mesh = DreamingMesh.named("fourth_match_blade");
        if (mesh == null) return;
        int stage = MatchStrike.stage(s);
        float t = time(s);
        float[] p = bladePose(stage, t);
        pose.pushPose();
        if (firstPerson) {
            // in your hand on screen: bigger and further in, so the swings read
            pose.translate(-3.0f, 1.2f, 1.5f);
            pose.translate(GX, GY, GZ);
            pose.scale(1.55f, 1.55f, 1.55f);
            pose.translate(-GX, -GY, -GZ);
        }
        pose.translate(GX + p[3], GY + p[4], GZ + p[5]);
        pose.mulPose(Axis.YP.rotationDegrees(-p[1]));
        pose.mulPose(Axis.XP.rotationDegrees(p[0]));
        pose.mulPose(Axis.ZP.rotationDegrees(p[2]));
        pose.scale(p[6], p[6], p[6]);
        pose.translate(-GX, -GY, -GZ);
        mesh.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ScorchedGearClient.TEX)), light, overlay, null, 0);
        // the fire along it: small tongues up its length, a bigger one at the point (crossed cards, full bright)
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(ScorchedGirlRenderer.FLAME));
        float time = t + (Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() % 1000 : 0);
        for (int i = 0; i < 6; i++) {
            float along = 0.25f + i * 0.14f;
            float flick = 1f + 0.25f * Mth.sin(time * 1.3f + i * 2.1f);
            float h = (i == 5 ? 4.2f : 1.6f + i * 0.35f) * flick, w = h * 0.38f;
            pose.pushPose();
            pose.translate(GX, GY + 0.2f, GZ - 1.4f - along * LEN);
            for (int k = 0; k < 2; k++) {
                pose.mulPose(Axis.YP.rotationDegrees(k == 0 ? 0 : 90));
                ScorchedGirlRenderer.flame(pose, vc, w, h);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    // ------------------------------------------------------------------ third person

    /** The arms and body in a strike (called after the humanoid model is set up). */
    public static void pose(HumanoidModel<?> m, LivingEntity e) {
        ItemStack s = e.getMainHandItem();
        if (!MatchStrike.active(s)) return;
        int stage = MatchStrike.stage(s);
        float t = time(s);
        int len = MatchStrike.LENGTH[stage];
        float rx = -0.9f, ry = -0.1f, rz = 0.05f, lx = -0.3f, ly = 0.2f, lz = -0.1f, by = 0, bx = 0;
        if (t <= len) switch (stage) {
            case 1 -> {
                float back = outCubic(seg(t, 0, 3)), thrust = outQuint(seg(t, 3, 5)), ret = inOut(seg(t, 8, 12));
                float k = (1 - ret);
                rx = lerp(back, -0.9f, -1.1f) * (1 - thrust) + thrust * (-1.62f * k + -0.9f * ret);
                ry = lerp(back, -0.1f, 0.35f) * (1 - thrust) + thrust * (-0.15f * k - 0.1f * ret);
                by = lerp(back, 0, 0.45f) * (1 - thrust) + thrust * (-0.35f * k);
                lx = lerp(thrust, -0.3f, 0.7f) * k + ret * -0.3f;
                bx = 0.15f * thrust * k;
            }
            case 2 -> {
                float wind = outCubic(seg(t, 0, 4)), sweep = inOut(seg(t, 4, 8)), ret = inOut(seg(t, 9, 14));
                float k = 1 - ret;
                rx = (lerp(wind, -0.9f, -2.7f) * (1 - sweep) + sweep * -1.0f) * k + ret * -0.9f;
                rz = (lerp(wind, 0.05f, 0.7f) * (1 - sweep) + sweep * -0.35f) * k + ret * 0.05f;
                ry = (lerp(sweep, 0.2f, -1.0f)) * wind * k - 0.1f * ret;
                by = (lerp(wind, 0, 0.55f) * (1 - sweep) + sweep * -0.6f) * k;
                lx = lerp(sweep, -0.6f, 0.5f) * k - 0.3f * ret;
                lz = lerp(sweep, -0.5f, -0.1f) * k;
            }
            case 3 -> {
                float raise = outCubic(seg(t, 0, 6)), slam = (float) Math.pow(seg(t, 6, 7.6f), 2), ret = inOut(seg(t, 34, 40));
                float k = 1 - ret;
                rx = (lerp(raise, -0.9f, -3.05f) * (1 - slam) + slam * -0.75f) * k + ret * -0.9f;
                lx = (lerp(raise, -0.3f, -2.95f) * (1 - slam) + slam * -0.8f) * k + ret * -0.3f;
                ly = (lerp(raise, 0.2f, -0.35f) * (1 - slam) + slam * -0.25f) * k;
                ry = (lerp(raise, -0.1f, 0.3f) * (1 - slam) + slam * 0.25f) * k;
                bx = (lerp(raise, 0, -0.12f) * (1 - slam) + slam * 0.38f) * k;
            }
            default -> {
            }
        }
        else {
            float k = outCubic(seg(t, len, len + 6));
            rx = lerp(k, rx, -1.0f + 0.04f * Mth.sin(t * 0.15f));
        }
        m.rightArm.xRot = rx;
        m.rightArm.yRot = ry;
        m.rightArm.zRot = rz;
        m.leftArm.xRot = lx;
        m.leftArm.yRot = ly;
        m.leftArm.zRot = lz;
        m.body.yRot = by;
        m.body.xRot = bx;
        // the arms ride on the turned body
        float c = Mth.cos(by), sn = Mth.sin(by);
        m.rightArm.x = -5 * c;
        m.rightArm.z = 5 * sn;
        m.leftArm.x = 5 * c;
        m.leftArm.z = -5 * sn;
        m.rightArm.yRot += by;
        m.leftArm.yRot += by;
    }

    // ------------------------------------------------------------------ the world

    static Vec3 flat(Player p) {
        Vec3 l = p.getLookAngle();
        Vec3 f = new Vec3(l.x, 0, l.z);
        return f.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            BEGUN.clear();
            return;
        }
        for (Player p : mc.level.players()) {
            ItemStack s = p.getMainHandItem();
            int st = MatchStrike.active(s) ? MatchStrike.stage(s) : 0;
            Begin b = BEGUN.get(p.getId());
            if (st == 0) {
                if (b != null) BEGUN.remove(p.getId());
                continue;
            }
            long since = MatchStrike.since(s);
            if (b == null || b.stage != st || b.since != since) {
                Vec3 f = flat(p);
                b = new Begin(st, since, p.position(), f, p.position().add(f.scale(3.6)).add(0, 1.7, 0));
                BEGUN.put(p.getId(), b);
            }
            int t = (int) (mc.level.getGameTime() - since);
            boolean mine = p == mc.player;
            // the blade's embers
            Vec3 tip = p.getEyePosition().add(p.getLookAngle().scale(1.4)).add(0, -0.3, 0);
            if (mc.level.random.nextFloat() < 0.6f)
                mc.level.addParticle(ParticleTypes.SMALL_FLAME, tip.x + (mc.level.random.nextDouble() - 0.5) * 0.4, tip.y, tip.z + (mc.level.random.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
            // the juice, once per beat
            int key = st * 1000 + t;
            if (!mine || JUICED.getOrDefault(p.getId(), -1) == key) continue;
            JUICED.put(p.getId(), key);
            if (st == 1 && t == MatchStrike.HIT[1]) com.slop.projectminecraft.client.CameraShake.add(0.3f);
            if (st == 2 && t == MatchStrike.HIT[2]) {
                com.slop.projectminecraft.client.CameraShake.add(0.45f);
                com.slop.projectminecraft.client.juice.HitStop.trigger(2);
            }
            if (st == 3 && t == MatchStrike.HIT[3]) com.slop.projectminecraft.client.CameraShake.add(0.6f);
            if (st == 3 && t > MatchStrike.HIT[3] && t < MatchStrike.IGNITE && (t - MatchStrike.HIT[3]) % 2 == 0) com.slop.projectminecraft.client.CameraShake.add(0.1f);
            if (st == 3 && t == MatchStrike.IGNITE) {
                com.slop.projectminecraft.client.juice.ImpactFrame.trigger(com.slop.projectminecraft.client.juice.ImpactFrame.RED, 160);
                com.slop.projectminecraft.client.juice.HitStop.trigger(3);
                com.slop.projectminecraft.client.CameraShake.add(0.9f);
                com.slop.projectminecraft.client.juice.Shockwaves.add(b.glyph, 12, 700, 2.0f);
                com.slop.projectminecraft.client.render.RingFx.flash(b.glyph, 4.5f, 8, 1.0f, 0.5f, 0.15f, 1.0f);
                com.slop.projectminecraft.client.render.RingFx.add(b.glyph, b.fwd, 0.5f, 8, 12, 1.0f, 0.35f, 0.1f, 1.0f);
            }
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || BEGUN.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Matrix4f m = new Matrix4f();
        VertexConsumer shade = buffers.getBuffer(FxRenderTypes.SHADE);
        draw(mc, null, shade, m, cam, partial);
        buffers.endBatch(FxRenderTypes.SHADE);
        VertexConsumer glow = buffers.getBuffer(FxRenderTypes.GLOW);
        draw(mc, glow, null, m, cam, partial);
        buffers.endBatch(FxRenderTypes.GLOW);
    }

    static void draw(Minecraft mc, VertexConsumer glow, VertexConsumer shade, Matrix4f m, Vec3 cam, float partial) {
        for (var en : BEGUN.entrySet()) {
            if (!(mc.level.getEntity(en.getKey()) instanceof Player p)) continue;
            Begin b = en.getValue();
            float t = mc.level.getGameTime() + partial - b.since;
            Vec3 now = p.getPosition(partial);
            switch (b.stage) {
                case 1 -> thrustFx(b, now, t, glow, shade, m, cam);
                case 2 -> crescentFx(b, now, t, glow, shade, m, cam);
                case 3 -> glyphFx(b, t, glow != null ? glow : shade, glow == null, m, cam);
                default -> {
                }
            }
        }
    }

    /** Yi Sang: a streak of fire down the lunge, a broad black smear of soot round it, both fading. */
    static void thrustFx(Begin b, Vec3 now, float t, VertexConsumer glow, VertexConsumer shade, Matrix4f m, Vec3 cam) {
        float hit = MatchStrike.HIT[1];
        if (t < hit || t > hit + 14) return;
        float fade = 1 - seg(t, hit + 5, hit + 14);
        Vec3 a = b.pos.add(0, 1.05, 0).subtract(cam), c = now.add(0, 1.05, 0).subtract(cam);
        if (a.distanceToSqr(c) < 0.04) return;
        // the tail catches up as it fades
        Vec3 tail = a.lerp(c, seg(t, hit + 3, hit + 14) * 0.85);
        if (shade != null) {
            FxRenderTypes.ribbon(shade, m, tail, c, 0.9f * (0.6f + 0.4f * fade), 0.05f, 0.045f, 0.05f, 0.0f, 0.32f * fade);
        }
        if (glow != null) {
            FxRenderTypes.ribbon(glow, m, tail, c, 0.55f, 1.0f, 0.3f, 0.06f, 0.0f, 0.6f * fade);
            FxRenderTypes.ribbon(glow, m, tail, c, 0.16f, 1.0f, 0.7f, 0.3f, 0.0f, 0.75f * fade);
        }
    }

    /** Rodion: the wide arc of fire sweeping from high right to low left, a black crescent trail outside it. */
    static void crescentFx(Begin b, Vec3 now, float t, VertexConsumer glow, VertexConsumer shade, Matrix4f m, Vec3 cam) {
        if (t < 3.5f || t > 18) return;
        float sweep = inOut(seg(t, 4, 8)), fade = 1 - seg(t, 8, 18);
        double a0 = Math.toRadians(80), a1 = Math.toRadians(-95);
        double head = a0 + (a1 - a0) * sweep;
        double tail = Math.max(a1, Math.min(a0, head + Math.toRadians(150) * (0.4 + 0.6 * (1 - seg(t, 8, 14)))));
        tail = Math.min(a0, tail);
        if (tail - head < 0.02) return;
        Vec3 c = now.add(0, 1.15, 0).subtract(cam);
        int n = 22;
        Vec3 prevIn = null, prevOut = null;
        for (int i = 0; i <= n; i++) {
            double a = tail + (head - tail) * i / n;
            float k = (float) i / n;                       // 0 at the tail, 1 at the head
            double norm = (a - a1) / (a0 - a1);            // 1 at the right, 0 at the left
            Vec3 dir = rot(b.fwd, -a);
            Vec3 pIn = c.add(dir.scale(3.0)).add(0, -0.9 + 1.9 * norm, 0);
            Vec3 pOut = c.add(dir.scale(3.8)).add(0, -0.95 + 2.1 * norm, 0);
            if (prevIn != null) {
                float al = fade * (0.15f + 0.85f * k);
                if (glow != null) {
                    FxRenderTypes.ribbon(glow, m, prevIn.lerp(prevOut, 0.5), pIn.lerp(pOut, 0.5), 0.9f, 0.9f, 0.22f, 0.04f, al * 0.45f, al * 0.45f);
                    FxRenderTypes.ribbon(glow, m, prevIn.lerp(prevOut, 0.5), pIn.lerp(pOut, 0.5), 0.4f, 1.0f, 0.45f, 0.1f, al * 0.6f, al * 0.6f);
                    FxRenderTypes.ribbon(glow, m, prevIn.lerp(prevOut, 0.5), pIn.lerp(pOut, 0.5), 0.12f, 1.0f, 0.78f, 0.35f, al * 0.7f, al * 0.7f);
                }
                if (shade != null) FxRenderTypes.ribbon(shade, m, prevOut.add(prevOut.subtract(c).normalize().scale(0.35)), pOut.add(pOut.subtract(c).normalize().scale(0.35)),
                        0.75f, 0.03f, 0.02f, 0.03f, al * 0.6f, al * 0.6f);
            }
            prevIn = pIn;
            prevOut = pOut;
        }
    }

    static Vec3 rot(Vec3 f, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(f.x * c - f.z * s, 0, f.x * s + f.z * c);
    }

    /** Ryōshū: the character written in fire before you, stroke by stroke, then it ignites and fades. */
    static void glyphFx(Begin b, float t, VertexConsumer glow, boolean ink, Matrix4f m, Vec3 cam) {
        if (glow == null) return;
        float s0 = MatchStrike.HIT[3] + 1, gap = (MatchStrike.IGNITE - s0) / 10f;
        if (t < s0 || t > MatchStrike.IGNITE + 22) return;
        float ignite = seg(t, MatchStrike.IGNITE, MatchStrike.IGNITE + 3), fade = 1 - seg(t, MatchStrike.IGNITE + 4, MatchStrike.IGNITE + 22);
        float size = 3.4f * (1 + 0.25f * ignite);
        Vec3 c = b.glyph.subtract(cam);
        Vec3 side = new Vec3(-b.fwd.z, 0, b.fwd.x).scale(-1);      // to the caster's right, as they face it
        float[][] strokes = com.slop.projectminecraft.client.arsenal.EgoClient.STROKES;
        for (int i = 0; i < strokes.length; i++) {
            float k = seg(t, s0 + i * gap, s0 + (i + 1) * gap);
            if (k <= 0) continue;
            float[] st = strokes[i];
            int pts = st.length / 2;
            double total = 0;
            for (int j = 1; j < pts; j++) total += Math.hypot(st[j * 2] - st[j * 2 - 2], st[j * 2 + 1] - st[j * 2 - 1]);
            double drawn = total * outCubic(k), acc = 0;
            for (int j = 1; j < pts && acc < drawn; j++) {
                float x0 = st[j * 2 - 2], y0 = st[j * 2 - 1], x1 = st[j * 2], y1 = st[j * 2 + 1];
                double len = Math.hypot(x1 - x0, y1 - y0);
                double part = Math.min(1, (drawn - acc) / len);
                acc += len;
                Vec3 a = c.add(side.scale((x0 - 0.5) * size)).add(0, (0.5 - y0) * size, 0);
                Vec3 e = c.add(side.scale((x0 + (x1 - x0) * part - 0.5) * size)).add(0, (0.5 - (y0 + (y1 - y0) * part)) * size, 0);
                float flick = 0.85f + 0.15f * Mth.sin(t * 2.3f + i * 1.7f + j);
                float w = (0.3f + 0.25f * ignite) * flick;
                if (ink) {
                    // the ink under the fire: dark brush strokes, so the character reads against a bright sky
                    FxRenderTypes.ribbon(glow, m, a, e, w * 2.1f, 0.05f, 0.03f, 0.03f, 0.7f * fade * (1 - ignite), 0.7f * fade * (1 - ignite));
                    continue;
                }
                FxRenderTypes.ribbon(glow, m, a, e, w * 1.9f, 0.9f, 0.16f, 0.03f, 0.4f * fade, 0.4f * fade);
                FxRenderTypes.ribbon(glow, m, a, e, w, 1.0f, 0.4f + 0.2f * ignite, 0.08f + 0.2f * ignite, 0.65f * fade, 0.65f * fade);
                FxRenderTypes.ribbon(glow, m, a, e, w * 0.35f, 1.0f, 0.72f, 0.32f, 0.6f * fade, 0.6f * fade);
            }
        }
        if (ignite > 0 && !ink) FxRenderTypes.sphere(glow, m, c, 2.6f * ignite * fade + 0.2f, 10, 14, 1.0f, 0.45f, 0.1f, 0.35f * fade);
    }
}
