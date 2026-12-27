package com.slop.projectminecraft.client.identity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.client.CinematicCamera;
import com.slop.projectminecraft.client.arsenal.GloveClient;
import com.slop.projectminecraft.client.index.FigureRenderer;
import com.slop.projectminecraft.client.index.ProxyFx;
import com.slop.projectminecraft.client.index.YanFx;
import com.slop.projectminecraft.client.pinky.AdeptAnim;
import com.slop.projectminecraft.client.render.FxRenderTypes;
import com.slop.projectminecraft.client.wildhunt.PartsModel;
import com.slop.projectminecraft.identity.DistortForm;
import com.slop.projectminecraft.network.DistortPayload;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Index Messenger distorted, client side (identity/DistortForm has the rules): what's left of Yan drawn in the player's place, his two
 * claws loose beside them on their chains (drawn in your own eyes too), what bursts out and what comes down in the scenes, and the HUD.
 * The claws go after where they should be, tick by tick, the quicker the harder they strike.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class DistortClient {
    private DistortClient() {}

    /** How big the body and a claw are drawn, how high it floats, how much bigger than Yan's own the last sword is. */
    static final float BODY = 0.95f, CLAW = 1.3f, FLOATS = 0.2f, GREAT = 11;
    /** What it wears (the rest of it is their own: OwnSkin), and whose moves it has. */
    static final String FIGURE = "index_id_distorted", MOVES = "yan_distorted";
    static final String[] CLAWS = {"yan_hand_r", "yan_hand_l"};

    static final class Claw {
        Vec3 at, was;
        float yaw, yawWas;
        String clip = "";
        @Nullable AdeptAnim.Pose shown, from;
        float since;
    }

    static final class Run {
        byte phase, move;
        long start, moveAt, until, lockAt, endureAt, endAt, again;
        int target = -1;
        Vec3 spot = Vec3.ZERO;
        final Claw[] claws = {new Claw(), new Claw()};
        /** What the body's doing, and what it's blending from. */
        long mode = -1;
        float since;
        @Nullable AdeptAnim.Pose shown, from;
    }

    static final Map<Integer, Run> RUNS = new HashMap<>();
    static long ticks;
    @Nullable private static Object lastLevel, lastPlayer;

    private record Figure(PartsModel parts, AdeptAnim anim, ResourceLocation sheet, @Nullable ResourceLocation glow, @Nullable ResourceLocation torn) {}

    private static final Map<String, Figure> FIGURES = new HashMap<>();
    @Nullable private static PlayerModel<AbstractClientPlayer> doll;
    @Nullable private static ModelPart link;

    static Figure figure(String n) {
        return FIGURES.computeIfAbsent(n, k -> new Figure(new PartsModel(k, Minecraft.getInstance().getEntityModels().bakeLayer(FigureRenderer.layer(k))), new AdeptAnim(k.equals(FIGURE) ? MOVES : k),
                FigureRenderer.tex(k + "_parts"), k.equals(FIGURE) ? FigureRenderer.tex(k + "_glow") : null, k.equals(FIGURE) ? null : FigureRenderer.tex(k + "_torn")));
    }

    // ------------------------------------------------------------------ what it's told

    private static void check(Minecraft mc) {
        if (mc.level == lastLevel && mc.player == lastPlayer) return;
        lastLevel = mc.level;
        lastPlayer = mc.player;
        RUNS.clear();
        OwnSkin.clear();
    }

    public static void receive(DistortPayload p) {
        Minecraft mc = Minecraft.getInstance();
        check(mc);
        Run r = RUNS.get(p.entity());
        boolean mine = mc.player != null && mc.player.getId() == p.entity();
        if (r == null) {
            if (p.phase() == DistortForm.NONE && !mine) return;
            RUNS.put(p.entity(), r = new Run());
        }
        boolean fresh = r.phase != p.phase();
        r.phase = p.phase();
        r.start = ticks - p.t();
        r.move = p.move();
        r.moveAt = ticks - p.moveT();
        r.target = p.target();
        r.spot = p.spot();
        r.until = ticks + p.left();
        r.lockAt = ticks + p.cdLock();
        r.endureAt = ticks + p.cdEndure();
        r.endAt = ticks + p.toEnd();
        r.again = p.phase() == DistortForm.NONE ? ticks + p.left() : 0;
        if (!fresh || !mine) return;
        if (p.phase() == DistortForm.TURN && p.t() < 10) CinematicCamera.play(new DistortScenes.Turn(mc.player.position(), facing(mc.player)));
        if (p.phase() == DistortForm.ENDING && p.t() < 10) CinematicCamera.play(new DistortScenes.Ending(mc.player.position(), p.spot()));
        // (cut short: another Identity, a portal)
        if (p.phase() == DistortForm.NONE && CinematicCamera.running() instanceof DistortScenes.Scene) CinematicCamera.stop();
    }

    static Vec3 facing(Entity e) {
        return Vec3.directionFromRotation(0, e.getYRot());
    }

    /** They're in it (not yet up after it): the controls and the HUD are its own. */
    public static boolean on(Entity e) {
        Run r = RUNS.get(e.getId());
        return r != null && r.phase != DistortForm.NONE && r.phase != DistortForm.BACK;
    }

    /** Whether there's nothing of the human left to see. */
    static boolean gone(@Nullable Run r, float partial) {
        return r != null && (r.phase == DistortForm.OUT || r.phase == DistortForm.ENDING || r.phase == DistortForm.TURN && ticks + partial - r.start >= DistortForm.T_BURST);
    }

    /** The human's own part in it: bent double before, on a knee after. Null: neither. */
    @Nullable
    static Human human(Entity e, float partial) {
        Run r = RUNS.get(e.getId());
        if (r == null || r.phase != DistortForm.TURN && r.phase != DistortForm.BACK) return null;
        return new Human(r.phase == DistortForm.TURN ? "distort" : "back", ticks + partial - r.start, r.start);
    }

    record Human(String clip, float t, long start) {}

    /** Ticks till it can happen again (0: now). */
    static long wait(Entity e) {
        Run r = RUNS.get(e.getId());
        return r == null ? 0 : Math.max(0, r.again - ticks);
    }

    // ------------------------------------------------------------------ every tick

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            RUNS.clear();
            lastLevel = lastPlayer = null;
            return;
        }
        check(mc);
        if (mc.isPaused()) return;
        ticks++;
        RUNS.forEach((id, r) -> {
            if (!(mc.level.getEntity(id) instanceof AbstractClientPlayer p) || r.phase == DistortForm.NONE) return;
            float t = ticks - r.start;
            RandomSource rs = p.getRandom();
            if (r.phase == DistortForm.BACK || r.phase == DistortForm.TURN && t > 6) p.hurtTime = 0;      // (four hearts isn't a blow)
            if (gone(r, 0)) {
                p.yBodyRot = Mth.rotLerp(0.5f, p.yBodyRot, p.getYRot());
                if (ticks % 4 == 0) mc.level.addParticle(ParticleTypes.SQUID_INK, p.getX() + (rs.nextFloat() - 0.5) * 0.9, p.getY() + 0.1, p.getZ() + (rs.nextFloat() - 0.5) * 0.9, 0, -0.01, 0);
            }
            boolean claws = claws(r, t);
            for (int i = 0; i < 2; i++) {
                Claw c = r.claws[i];
                if (!claws) {
                    if (c.at != null && r.phase == DistortForm.BACK) ink(mc, c.at.add(0, 0.8, 0), rs);
                    c.at = null;
                } else follow(p, r, i, t);
            }
            if (r.phase == DistortForm.TURN && t >= DistortForm.T_HANDS && t < DistortForm.T_HANDS + 14) for (Claw c : r.claws) if (c.at != null)
                mc.level.addParticle(ParticleTypes.SQUID_INK, c.at.x + (rs.nextFloat() - 0.5) * 1.6, p.getY() + 0.1, c.at.z + (rs.nextFloat() - 0.5) * 1.6, 0, 0.12, 0);
            if (r.phase == DistortForm.TURN && t > 8 && t < 40 && t % 2 == 0) letters(p.position().add(0, 1.2, 0), 2, 0.1, rs);
            if (r.phase == DistortForm.ENDING && t > DistortForm.E_CALL && t < DistortForm.E_LAND) letters(r.spot.add(0, 0.3, 0), 4, 0.22, rs);
            if (r.phase == DistortForm.ENDING && t == DistortForm.E_LAND) {
                letters(r.spot.add(0, 1, 0), 60, 0.5, rs);
                if (p.distanceToSqr(mc.player) < 1024) com.slop.projectminecraft.client.juice.ImpactFrame.trigger(com.slop.projectminecraft.client.juice.ImpactFrame.CYAN, 120);
            }
        });
        RUNS.entrySet().removeIf(en -> mc.level.getEntity(en.getKey()) == null);
    }

    private static void ink(Minecraft mc, Vec3 at, RandomSource rs) {
        for (int i = 0; i < 26; i++) mc.level.addParticle(ParticleTypes.SQUID_INK, at.x + rs.nextGaussian() * 0.6, at.y + rs.nextGaussian() * 0.4, at.z + rs.nextGaussian() * 0.6, 0, 0.02, 0);
    }

    private static void letters(Vec3 at, int n, double speed, RandomSource rs) {
        for (int i = 0; i < n; i++) {
            Vec3 d = new Vec3(rs.nextGaussian(), Math.abs(rs.nextGaussian()) * 0.8, rs.nextGaussian()).normalize();
            ProxyFx.letter(at.add(d.scale(0.6)), d.scale(speed), 0.28f, 26, null, 0);
        }
    }

    private static boolean claws(Run r, float t) {
        return r.phase == DistortForm.OUT || r.phase == DistortForm.ENDING || r.phase == DistortForm.TURN && t >= DistortForm.T_HANDS;
    }

    // ------------------------------------------------------------------ where the claws are

    /** Which clip a claw's at, and how far in: each of them a stretch of Yan's own, quicker. */
    private record Act(String clip, float t) {}

    /** {@code t} by {from, to, from, to...}: straight between them, held at the ends. */
    static float warp(float t, float... k) {
        if (t <= k[0]) return k[1];
        for (int i = 2; i < k.length; i += 2) if (t < k[i]) return Mth.lerp((t - k[i - 2]) / (k[i] - k[i - 2]), k[i - 1], k[i + 1]);
        return k[k.length - 1];
    }

    private static Act act(Run r, int i, float t, float m, float age) {
        if (r.phase == DistortForm.TURN) return new Act("rise", warp(t - DistortForm.T_HANDS, 0, 0, 5, 7, 12, 16, 20, 21, 30, 32));
        if (r.phase == DistortForm.ENDING) return t < DistortForm.E_LAND - 1 ? new Act("seize", warp(t, 0, 4, 10, 20, DistortForm.E_HELD, 24, 18, 27)) : new Act("hurt", t - DistortForm.E_LAND + 1);
        boolean mine = r.move == DistortForm.M_BOTH || r.move == (i == 0 ? DistortForm.M_RIGHT : DistortForm.M_LEFT);
        if (mine && r.move == DistortForm.M_BOTH) return new Act("flurry", warp(m, 0, 22, 5, 27, 8, 29, 10, 31, 15, 37, 24, 50));
        if (mine) return new Act("fist", warp(m, 0, 2, 4, 10, 7, 15, 10, 21, 15, 36));
        if (r.move == DistortForm.M_LOCK) return i == 0 ? new Act("compress", warp(m, 0, 4, 8, 16, 12, 21, 27, 33, 38, 46)) : new Act("seize", m);
        if (r.move == DistortForm.M_ENDURE) return new Act("shield", age % 60);
        return new Act("idle", (age + i * 35) % 70);
    }

    /** One tick nearer where it should be. */
    private static void follow(AbstractClientPlayer p, Run r, int i, float t) {
        Claw c = r.claws[i];
        Minecraft mc = Minecraft.getInstance();
        boolean own = p == mc.player && !outside(mc);
        float m = ticks - r.moveAt;
        Vec3 me = p.position(), f = facing(p), side = new Vec3(-f.z, 0, f.x).scale(i == 0 ? 1 : -1), dir = f;
        double bob = Math.sin((ticks + i * 40) * 0.08) * 0.1;
        Vec3 rest = me.add(f.scale(own ? 2.3 : 1.7)).add(side.scale(own ? 2.6 : 2.0)).add(0, (own ? 0.1 : 0.45) + bob, 0), to = rest;
        double k = 0.4;
        Entity on = r.target < 0 ? null : mc.level.getEntity(r.target);
        Vec3 at = on != null ? on.position() : me.add(f.scale(4.2)), d = at.subtract(me).multiply(1, 0, 1).normalize();
        double wide = on == null ? 0.4 : on.getBbWidth() / 2;
        if (r.phase == DistortForm.TURN) {
            to = rest.subtract(0, 3.2 * (1 - Mth.clamp((t - DistortForm.T_HANDS) / 14, 0, 1)), 0);
            k = 1;
        } else if (r.phase == DistortForm.ENDING) {
            // on either side of whoever it is, till the blade's there; then flung off by it
            Vec3 a = r.spot.subtract(me).multiply(1, 0, 1).normalize(), s = new Vec3(-a.z, 0, a.x).scale(i == 0 ? 1 : -1);
            boolean shut = t >= DistortForm.E_HELD - 3;
            to = r.spot.add(s.scale(t >= DistortForm.E_LAND - 1 ? 5.2 : shut ? 1.45 + wide : 3.2 + wide)).add(0, t >= DistortForm.E_LAND - 1 ? 0.8 : 0.1, 0);
            dir = s.scale(-1);
            k = shut ? 0.6 : 0.35;
        } else if (r.move == DistortForm.M_BOTH || r.move == (i == 0 ? DistortForm.M_RIGHT : DistortForm.M_LEFT)) {
            boolean both = r.move == DistortForm.M_BOTH;
            int land = DistortForm.LANDS[r.move];
            Vec3 strike = at.subtract(d.scale(1.5 + wide)).add(both ? side.scale(0.85) : Vec3.ZERO).add(0, 0.1, 0);
            if (m < land - 3) {
                to = both ? strike.add(0, 0.9, 0).subtract(d.scale(0.8)) : rest.subtract(f.scale(0.7)).add(0, 0.3, 0);
                k = 0.5;
            } else if (m < land + 4) {
                to = strike;
                k = 0.8;
            }
            dir = d;
        } else if (r.move == DistortForm.M_LOCK) {
            Vec3 across = new Vec3(-d.z, 0, d.x).scale(-1);
            if (i == 0 && m < 28) {
                to = at.subtract(d.scale(0.8));
                k = 0.5;
                dir = d;
            } else if (i == 1 && m < 34) {
                boolean shut = m >= DistortForm.SHUTS - 4;
                to = at.add(across.scale(shut ? 1.5 + wide : 3.2 + wide)).add(0, 0.35, 0);
                k = shut ? 0.7 : 0.4;
                dir = across.scale(-1);
            }
        } else if (r.move == DistortForm.M_ENDURE) {
            to = me.add(f.scale(own ? 1.9 : 1.3)).add(side.scale(own ? 2.0 : 0.8)).add(0, 0.2, 0);
            k = 0.5;
        }
        float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90;
        if (c.at == null || c.at.distanceToSqr(me) > 1600) {
            c.at = c.was = to;
            c.yaw = c.yawWas = yaw;
            c.clip = "";
        }
        c.was = c.at;
        c.yawWas = c.yaw;
        c.at = c.at.lerp(to, k);
        c.yaw = Mth.rotLerp((float) Math.min(1, k + 0.1), c.yaw, yaw);
    }

    // ------------------------------------------------------------------ the poses

    private static AdeptAnim.Pose clawPose(Run r, int i, float partial) {
        Claw c = r.claws[i];
        float now = ticks + partial;
        Act a = act(r, i, now - r.start, now - r.moveAt, now);
        AdeptAnim.Pose p = figure(CLAWS[i]).anim.at(a.clip, a.t);
        if (!a.clip.equals(c.clip)) {
            c.from = c.clip.isEmpty() ? null : c.shown;
            c.clip = a.clip;
            c.since = now;
        }
        if (c.from != null) {
            float in = now - c.since;
            if (in < AdeptAnim.BLEND) p = AdeptAnim.mix(c.from, p, Mth.clamp((in + 0.5f) / AdeptAnim.BLEND, 0, 1), true);
            else c.from = null;
        }
        return c.shown = p;
    }

    private static AdeptAnim.Pose bodyPose(AbstractClientPlayer p, Run r, float partial) {
        AdeptAnim an = figure(FIGURE).anim;
        float now = ticks + partial, t = now - r.start, m = now - r.moveAt;
        AdeptAnim.Pose o;
        long mode;
        if (r.phase == DistortForm.TURN) {
            // (the scream, till the lock shuts it)
            o = an.at("born", warp(t - DistortForm.T_BURST, 0, 8, 6, 18, 11, 26, 21, 36, 23, 48, 30, 56));
            mode = 1;
        } else if (r.phase == DistortForm.ENDING) {
            o = an.at("blade", warp(t, 0, 0, 14, 8, 22, 14, 28, 17, 34, 20, 40, 17, 46, 20, DistortForm.E_DROP + 3, 23, DistortForm.E_LAND, 26, 74, 32, 90, 36));
            mode = 2;
        } else if (r.move == DistortForm.M_ENDURE) {
            o = an.at("shield", now % 60);
            mode = 3;
        } else if (r.move != DistortForm.M_NONE) {
            int land = DistortForm.LANDS[r.move];
            o = an.at("order", warp(m, 0, 0, land - 3, 4, land, 8, DistortForm.LAST[r.move], 26));
            mode = 1000 + r.moveAt;
        } else {
            float sp = p.walkAnimation.speed(partial), ph = p.walkAnimation.position(partial) * 0.6662f / Mth.TWO_PI, go = Mth.clamp(sp * 2.4f, 0, 1);
            o = an.at("idle", now % 90);
            if (go > 0.02f) o = AdeptAnim.mix(o, an.at("walk", ph - Mth.floor(ph)), go, false);
            mode = 0;
        }
        if (mode != r.mode) {
            r.from = r.mode < 0 ? null : r.shown;
            r.mode = mode;
            r.since = now;
        }
        if (r.from != null) {
            float in = now - r.since;
            if (in < 5) o = AdeptAnim.mix(r.from, o, Mth.clamp((in + 0.5f) / 5, 0, 1), true);
            else r.from = null;
        }
        return r.shown = o;
    }

    // ------------------------------------------------------------------ drawing it

    private static void put(PoseStack pose, float yaw, float size, AdeptAnim.Pose o) {
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(-size, -size, size);
        pose.translate(0, -1.501f, 0);
        pose.translate(o.pos.x / 16, (o.pos.y + 12) / 16, o.pos.z / 16);
        pose.mulPose(o.root);
        pose.translate(0, -12 / 16f, 0);
    }

    private static void draw(AbstractClientPlayer p, Figure f, AdeptAnim.Pose o, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (doll == null) doll = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        limb(o, "head", doll.head);
        limb(o, "body", doll.body);
        f.parts.render(doll, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(f.sheet)), light, overlay, -1);
        if (f.torn != null) f.parts.render(doll, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(f.torn)), light, overlay, OwnSkin.tone(p));
        else OwnSkin.draw(p, doll.body, f.parts::part, pose, buffers, light, overlay);
        if (f.glow != null) f.parts.render(doll, pose, buffers.getBuffer(RenderType.eyes(f.glow)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
    }

    private static void limb(AdeptAnim.Pose o, String n, ModelPart m) {
        m.resetPose();
        Quaternionf q = o.rot.get(n);
        if (q != null) AdeptAnim.turn(m, q);
        Vector3f at = o.at.get(n);
        if (at != null) m.setPos(at.x, at.y, at.z);
    }

    private static float floats(float partial) {
        return FLOATS + 0.06f * Mth.sin((ticks + partial) * 0.09f);
    }

    /** In the player's place (first of all who'd have a say in it: the rest never hear of it). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayer(RenderPlayerEvent.Pre e) {
        if (!(e.getEntity() instanceof AbstractClientPlayer p) || IdentityClient.preview >= 0) return;
        Run r = RUNS.get(p.getId());
        if (!gone(r, e.getPartialTick())) return;
        e.setCanceled(true);
        if (p.isInvisible()) return;
        if (p == Minecraft.getInstance().player && CinematicCamera.active()) {
            // (the camera on its way back into their eyes)
            Vec3 c = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            if (c.subtract(p.getPosition(e.getPartialTick())).horizontalDistanceSqr() < 1.2) return;
        }
        float partial = e.getPartialTick(), now = ticks + partial, t = now - r.start;
        AdeptAnim.Pose o = bodyPose(p, r, partial);
        Figure f = figure(FIGURE);
        f.anim.apply(o, f.parts.all(), now, r.move != DistortForm.M_NONE || r.phase != DistortForm.OUT ? 2 : Math.min(1, p.walkAnimation.speed(partial) * 1.6f) * 1.6f);
        ModelPart skull = f.parts.part("skull"), face = f.parts.part("face");
        if (r.phase == DistortForm.OUT) skull.xRot += Mth.clamp(p.getViewXRot(partial), -30, 40) * 0.7f * Mth.DEG_TO_RAD;
        boolean bare = r.phase == DistortForm.TURN && t < DistortForm.T_LOCK;
        if (bare) {
            // the padlock on its way to the face
            float in = Mth.clamp((t - (DistortForm.T_LOCK - 9)) / 9, 0, 1);
            face.visible = in > 0;
            face.z -= 26 * (1 - in * in);
            face.y += 5 * (1 - in);
            face.xRot += (1 - in) * 2.4f;
            face.zRot += (1 - in) * 0.9f;
        }
        f.parts.all().forEach((n, m) -> {
            if (n.startsWith("face_chain")) m.visible = !bare;
        });
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(0, floats(partial), 0);
        put(pose, Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), BODY, o);
        draw(p, f, o, pose, e.getMultiBufferSource(), e.getPackedLight(), LivingEntityRenderer.getOverlayCoords(p, 0));
        pose.popPose();
    }

    /** Whoever's between the camera and them in a scene isn't there: what would have killed them is always close by. */
    @SubscribeEvent
    public static void onOther(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> e) {
        Minecraft mc = Minecraft.getInstance();
        if (!(CinematicCamera.running() instanceof DistortScenes.Scene) || mc.player == null || e.getEntity() == mc.player) return;
        Run r = RUNS.get(mc.player.getId());
        if (r == null || r.phase == DistortForm.ENDING && r.target == e.getEntity().getId()) return;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition(), to = mc.player.position().subtract(cam).multiply(1, 0, 1), it = e.getEntity().position().subtract(cam).multiply(1, 0, 1);
        double u = to.lengthSqr() < 0.01 ? 0 : it.dot(to) / to.lengthSqr();
        if (u > -0.3 && u < 0.8 && it.subtract(to.scale(u)).length() < 1.4 + e.getEntity().getBbWidth() / 2) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent e) {
        if (RUNS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        boolean solid = e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        if (!solid && e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mc.level == null) return;
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Vec3 cam = e.getCamera().getPosition();
        RUNS.forEach((id, r) -> {
            if (!(mc.level.getEntity(id) instanceof AbstractClientPlayer p) || r.phase == DistortForm.NONE || p.isInvisible()) return;
            if (solid) {
                if (claws(r, ticks - r.start)) for (int i = 0; i < 2; i++) if (r.claws[i].at != null) claw(p, r, i, partial, cam, buffers);
            } else scenery(p, r, ticks + partial - r.start, partial, cam, buffers);
        });
        buffers.endBatch();
    }

    private static void claw(AbstractClientPlayer p, Run r, int i, float partial, Vec3 cam, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        Claw c = r.claws[i];
        Figure f = figure(CLAWS[i]);
        AdeptAnim.Pose o = clawPose(r, i, partial);
        f.anim.apply(o, f.parts.all(), ticks + partial, r.move == DistortForm.M_NONE ? 0.4f : 2);
        Vec3 at = c.was.lerp(c.at, partial), rel = at.subtract(cam);
        float yaw = Mth.rotLerp(partial, c.yawWas, c.yaw);
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(at.x, Math.max(at.y, p.getY()) + 1, at.z));
        PoseStack pose = new PoseStack();
        pose.pushPose();
        pose.translate(rel.x, rel.y, rel.z);
        put(pose, yaw, CLAW, o);
        draw(p, f, o, pose, buffers, light, LivingEntityRenderer.getOverlayCoords(p, 0));
        pose.popPose();
        // its chain, from the shoulder it's off
        AdeptAnim.Pose his = r.shown == null ? new AdeptAnim.Pose() : r.shown;
        if (r.shown == null || p == mc.player && !outside(mc)) his = figure(FIGURE).anim.at("idle", 0);
        Vec3 from = p.getPosition(partial).subtract(cam).add(0, floats(partial), 0).add(FigureRenderer.out(i == 0 ? -8.8f : 8.8f, -13f, 0.6f, his, Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot)).scale(BODY));
        Vec3 to = rel.add(FigureRenderer.out(0, 12, 12, o, yaw).scale(CLAW));
        if (link == null) link = new PartsModel("yan_link", mc.getEntityModels().bakeLayer(FigureRenderer.layer("yan_link"))).part("link");
        double far = from.distanceTo(to), sag = Mth.clamp((6 - far) * 0.2, 0.1, 0.9);
        float size = p == mc.player && !outside(mc) ? 0.7f : 1.15f;
        int n = Mth.clamp((int) Math.ceil((far + sag * 0.8) / (0.174 * size)), 2, 200);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(FigureRenderer.LINK));
        Vec3 last = from;
        for (int k = 1; k <= n; k++) {
            double t = k / (double) n;
            Vec3 next = from.lerp(to, t).subtract(0, sag * 4 * t * (1 - t), 0);
            if (next.lengthSqr() > 0.6) FigureRenderer.lay(link, last, next, k % 2 * 90, size, pose, vc, light);      // (never through your own eye)
            last = next;
        }
    }

    /** Whether they see themselves from outside. */
    private static boolean outside(Minecraft mc) {
        return mc.getCameraEntity() != mc.player || !mc.options.getCameraType().isFirstPerson() || CinematicCamera.active();
    }

    // ------------------------------------------------------------------ what comes out of them, and down

    private static final Vec3[] THREADS = new Vec3[30];

    static {
        RandomSource rs = RandomSource.create(9);
        for (int i = 0; i < THREADS.length; i++) THREADS[i] = new Vec3(rs.nextGaussian(), rs.nextGaussian() * 0.8 + 0.25, rs.nextGaussian()).normalize();
    }

    private static void scenery(AbstractClientPlayer p, Run r, float t, float partial, Vec3 cam, MultiBufferSource.BufferSource buffers) {
        Matrix4f m = new Matrix4f();
        if (r.phase == DistortForm.TURN && t > 12 && t < DistortForm.T_LOCK) {
            // the threads at the chest: a few get out, then all of them, and they wind back round whatever's there now
            Vec3 c = p.getPosition(partial).subtract(cam).add(0, t < DistortForm.T_BURST ? 1.15 : 2.1, 0);
            float out = t < DistortForm.T_BURST ? Mth.clamp((t - 12) / 16, 0, 1) : 1, all = Mth.clamp((t - 20) / 8, 0.25f, 1), wind = CinematicCamera.ease(t, DistortForm.T_BURST + 3, DistortForm.T_LOCK - 4);
            float a = 1 - CinematicCamera.lin(t, DistortForm.T_LOCK - 8, DistortForm.T_LOCK);
            VertexConsumer vc = buffers.getBuffer(FxRenderTypes.GLOW);
            for (int i = 0; i < THREADS.length * all; i++) {
                Vec3 d = THREADS[i], side = d.cross(new Vec3(0, 1, 0)).normalize();
                double far = (1.4 + (i % 5) * 0.55) * out * out * (t < DistortForm.T_BURST ? 0.55 + 0.45 * all : 1.25);
                Vec3 last = c;
                for (int k = 1; k <= 12; k++) {
                    double u = k / 12.0, w = Math.sin(u * 7 + t * 0.7 + i) * 0.16 * u;
                    Vec3 free = c.add(d.scale(far * u)).add(side.scale(w)).add(0, w * 0.6, 0);
                    double g = i * 2.4 + u * 5 + t * 0.25;
                    Vec3 round = c.add(Math.cos(g) * 0.5, (i / (double) THREADS.length - 0.6) * 2.2 + u * 0.3, Math.sin(g) * 0.5), next = free.lerp(round, wind);
                    float b0 = a * (float) (1 - u * 0.5 * (1 - wind));
                    FxRenderTypes.ribbon(vc, m, last, next, 0.13f, 0.1f, 0.4f, 1, b0 * 0.55f, b0 * 0.5f);
                    FxRenderTypes.ribbon(vc, m, last, next, 0.035f, 0.75f, 0.95f, 1, b0, b0);
                    last = next;
                }
            }
        }
        if (r.phase == DistortForm.ENDING || r.phase == DistortForm.BACK && !r.spot.equals(Vec3.ZERO)) great(r, r.phase == DistortForm.ENDING ? t : t + DistortForm.E_OFF, cam, buffers, m);
    }

    /** What the last ending came down on (it stands there a while after they're themselves again). */
    static Vec3 fell = Vec3.ZERO;
    static long fellAt = -999;

    /** The great blade: through a ring up there (E_CALL), hung over them, down (E_DROP to E_LAND), stood in the floor, gone. */
    private static void great(Run r, float t, Vec3 cam, MultiBufferSource.BufferSource buffers, Matrix4f m) {
        if (r.phase == DistortForm.ENDING) {
            fell = r.spot;
            fellAt = r.start;
        } else if (ticks - fellAt > DistortForm.E_OFF + DistortForm.B_LEN + 4) return;
        final float high = 17, stands = 92, over = 106;
        if (t < DistortForm.E_CALL - 4 || t > over) return;
        Vec3 c = fell.subtract(cam);
        float in = CinematicCamera.ease(t, DistortForm.E_CALL - 4, DistortForm.E_CALL + 8), fall = CinematicCamera.lin(t, DistortForm.E_DROP, DistortForm.E_LAND), sink = CinematicCamera.lin(t, stands, over);
        float out = CinematicCamera.ease(t, DistortForm.E_CALL, DistortForm.E_DROP - 4);
        double up = Mth.lerp(fall * fall, high, 0) - sink * sink * (YanFx.REACH * GREAT + 1);
        VertexConsumer glow = buffers.getBuffer(FxRenderTypes.GLOW);
        // the mark under them, and the ring it comes through
        float left = 1 - CinematicCamera.lin(t, DistortForm.E_LAND + 6, DistortForm.E_LAND + 24);
        YanFx.lie(buffers, YanFx.BLOT, m, c.add(0, 0.03, 0), (float) DistortForm.BLADE_R * (t < DistortForm.E_LAND ? 0.95f * in : 1.25f), 20, new float[]{0.03f, 0.05f, 0.16f}, 0.85f * in * (1 - sink), false);
        YanFx.lie(buffers, YanFx.RING, m, c.add(0, 0.06, 0), (float) DistortForm.BLADE_R, t * 1.6f, new float[]{0.35f, 0.75f, 1}, in * left, true);
        YanFx.lie(buffers, YanFx.BRAND, m, c.add(0, 0.08, 0), (float) DistortForm.BLADE_R * 0.6f, -t, new float[]{0.6f, 0.9f, 1}, 0.8f * in * left, true);
        Vec3 gate = c.add(0, high + YanFx.REACH * GREAT * 0.45, 0);
        float g = in * (1 - CinematicCamera.lin(t, DistortForm.E_DROP + 2, DistortForm.E_LAND));
        if (g > 0) {
            YanFx.lie(buffers, YanFx.RING, m, gate, 5.5f * in, -t * 2, new float[]{0.35f, 0.75f, 1}, g, true);
            YanFx.lie(buffers, YanFx.RING, m, gate.add(0, 0.8, 0), 7.5f * in, t * 1.4f, new float[]{0.15f, 0.4f, 1}, g * 0.8f, true);
        }
        if (out <= 0) return;
        YanFx.sword(buffers, c.add(0, YanFx.REACH * GREAT - 3 + up + (1 - out) * 6, 0), 90 + yaw(r), GREAT * (0.25f + 0.75f * out), t < DistortForm.E_LAND + 10);
        float streak = fall * (1 - CinematicCamera.lin(t, DistortForm.E_LAND, DistortForm.E_LAND + 8));
        if (streak > 0) {
            Vec3 lo = c.add(0, Math.max(0, up - 2), 0), hi = c.add(0, up + 34, 0);
            FxRenderTypes.ribbon(buffers.getBuffer(FxRenderTypes.GLOW), m, lo, hi, 5f, 0.15f, 0.4f, 1, 0.6f * streak, 0);
            FxRenderTypes.ribbon(buffers.getBuffer(FxRenderTypes.GLOW), m, lo, hi, 1f, 0.8f, 0.95f, 1, 0.9f * streak, 0);
        }
        // the floor breaks open round it
        float k = CinematicCamera.lin(t, DistortForm.E_LAND, DistortForm.E_LAND + 16);
        if (k > 0 && k < 1) {
            float w = 1 - (1 - k) * (1 - k);
            FxRenderTypes.annulus(buffers.getBuffer(FxRenderTypes.GLOW), m, c.add(0, 0.12, 0), new Vec3(0, 1, 0), 15 * w * 0.82f, 15 * w, 72, 0.3f, 0.65f, 1, 0, 0.9f * (1 - k));
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6 + 0.2;
                Vec3 b = c.add(Math.cos(a) * 6 * w, 0, Math.sin(a) * 6 * w);
                FxRenderTypes.ribbon(buffers.getBuffer(FxRenderTypes.GLOW), m, b, b.add(Math.cos(a) * 1.2, (5 + i % 3 * 1.6) * (1 - k * 0.5), Math.sin(a) * 1.2), 0.7f, 0.25f, 0.6f, 1, 0.8f * (1 - k), 0);
            }
        }
    }

    private static float yaw(Run r) {
        return (Float.floatToIntBits((float) fell.x) >> 12) % 360;
    }

    // ------------------------------------------------------------------ your own eyes, and the HUD

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && on(mc.player)) e.setCanceled(true);
    }

    /** Twice as tall, seen from half as far again. */
    @SubscribeEvent
    public static void onDistance(CalculateDetachedCameraDistanceEvent e) {
        if (e.getCamera().getEntity() instanceof AbstractClientPlayer p && on(p)) e.setDistance(e.getDistance() * 1.7f);
    }

    /** In place of the kit's own: how long there is left, and the four moves. */
    static void hud(GuiGraphics g, Minecraft mc, float partial) {
        Run r = RUNS.get(mc.player.getId());
        if (r == null || r.phase != DistortForm.OUT) return;
        int w = g.guiWidth(), h = g.guiHeight(), px = w / 2 - 91 - 8 - 74, py = h - 24;
        if (!mc.player.getOffhandItem().isEmpty() && mc.options.mainHand().get() == HumanoidArm.RIGHT) px -= 29;
        long left = Math.max(0, r.until - ticks);
        boolean last = left < 160 && ticks / 5 % 2 == 0;
        g.fill(px, py, px + 74, py + 22, 0xC0060A18);
        g.fill(px, py, px + 1, py + 22, 0xFF3F9CFF);
        PinkyKitClient.small(g, mc, Component.translatable("gui.projectminecraft.kit.distort"), px + 4, py + 4, 0xFF8FD4FF);
        Component s = Component.literal((left + 19) / 20 + " s");
        PinkyKitClient.small(g, mc, s, px + 56, py + 4, last ? 0xFFFFFFFF : 0xFFE8E6E2);
        g.fill(px + 4, py + 13, px + 70, py + 17, 0xFF101A2C);
        g.fill(px + 4, py + 13, px + 4 + (int) (66 * Math.min(1, left / (float) DistortForm.LASTS)), py + 17, last ? 0xFFDDF3FF : 0xFF3F9CFF);
        String[][] moves = {{"LMB", "fists"}, {"RMB", "compress"}, {"Sh+R", "ending"}, {GloveClient.WHEEL_KEY.getTranslatedKeyMessage().getString(), "endure"}};
        long[] ready = {0, r.lockAt, r.endAt, r.endureAt};
        int sx = w / 2 + 96, sy = h - 22;
        for (int i = 0; i < 4; i++) {
            int bx = sx + i * 30;
            long wait = ready[i] - ticks;
            boolean lit = i == 2 && wait <= 0;
            g.fill(bx, sy, bx + 28, sy + 20, lit ? 0xC0123A70 : 0xC0060A18);
            if (lit) g.fill(bx, sy + 19, bx + 28, sy + 20, 0xFF8FD4FF);
            if (wait > 0) g.fill(bx, sy, bx + 28, sy + 20, 0x90000000);
            g.drawCenteredString(mc.font, moves[i][0], bx + 14, sy + 2, 0xFFE8E6E2);
            Component name = wait > 0 ? Component.literal(String.valueOf((wait + 19) / 20)) : Component.translatable("gui.projectminecraft.kit.index." + moves[i][1]);
            g.pose().pushPose();
            g.pose().translate(bx + 14, sy + 12, 0);
            float fit = Math.min(0.6f, 27f / mc.font.width(name));
            g.pose().scale(fit, fit, 1);
            g.drawCenteredString(mc.font, name, 0, 0, wait > 0 ? 0xFFE06060 : lit ? 0xFFB8E4FF : 0xFFCDB468);
            g.pose().popPose();
        }
    }
}
