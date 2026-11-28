package com.slop.projectminecraft.client.abno;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.Extractor;
import com.slop.projectminecraft.abno.ExtractorBlockEntity;
import com.slop.projectminecraft.client.arsenal.EgoClient;
import com.slop.projectminecraft.client.render.FxRenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The Extraction machine, built in code (all sizes in pixels, sixteenths of a block) in its own frame: x to its right, y up,
 * z out of its front, the origin at the bottom middle of the core block. From the floor up:
 * <ul>
 * <li>the base: a hazard-striped plinth, beige panels with vents, the input hatch on the front (a shutter that rolls up when
 * materials go in) and a status lamp over it;</li>
 * <li>a copper collar and the emitter pad, then the glass chamber: eight panes on brass mullions (the front pane is a pair
 * of sliding doors), four hazard-banded corner pillars braced to it;</li>
 * <li>the cap: panels, a grille, the lit EXTRACTION plate, a second emitter facing down, stub pipes and a beacon on top;</li>
 * <li>the PE pump at its right: a gauge, a sight tube showing what's pumped, the lever (it pulls with every stroke), a
 * piston, and the hose up to the ceiling pipes, with Enkephalin running down it while you pump.</li>
 * </ul>
 * Inside the glass: Enkephalin rises as it's pumped; while it runs the liquid burns off into the recipe's light, a pillar of it
 * joins the two emitters, a magic circle turns on the pad (red for a red recipe, blue otherwise) and the E.G.O grows from a
 * spark in the middle; done, the doors slide open and it hangs there to be taken.
 */
public class ExtractorRenderer implements BlockEntityRenderer<ExtractorBlockEntity> {
    public static final ResourceLocation TEX = ProjectMinecraft.id("textures/entity/extractor.png");
    static final float U = 1 / 256f;
    /** The glass: an octagon this far (px) from the middle to each pane, its panes this wide; how far up it runs. */
    static final float APO = 17f, SIDE = (float) (2 * 17 * Math.tan(Math.PI / 8)), GLASS_Y0 = 19.5f, GLASS_Y1 = 51f;
    static final float LIQUID_TOP = 49f;

    public ExtractorRenderer(BlockEntityRendererProvider.Context ctx) {}

    // ------------------------------------------------------------------ a little mesher (box faces in pixels, UVs in layer px)

    static final class Mesh {
        final VertexConsumer vc;
        final PoseStack.Pose pose;
        int light;
        float r = 1, g = 1, b = 1, a = 1;

        Mesh(VertexConsumer vc, PoseStack.Pose pose, int light) {
            this.vc = vc;
            this.pose = pose;
            this.light = light;
        }

        Mesh tint(float r, float g, float b, float a) {
            this.r = r;
            this.g = g;
            this.b = b;
            this.a = a;
            return this;
        }

        void v(float x, float y, float z, float u, float vv, float nx, float ny, float nz) {
            vc.addVertex(pose, x / 16f, y / 16f, z / 16f).setColor(r, g, b, a).setUv(u * U, vv * U).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(pose, nx, ny, nz);
        }

        /** One face (0 -x, 1 +z, 2 +x, 3 -z, 4 +y, 5 -y) of the box, mapped onto rect (u, v, w, h). */
        void face(int f, float x0, float y0, float z0, float x1, float y1, float z1, float u, float v, float w, float h) {
            float u1 = u + w, v1 = v + h;
            switch (f) {
                case 0 -> quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u, v, u1, v1, -1, 0, 0);
                case 1 -> quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u, v, u1, v1, 0, 0, 1);
                case 2 -> quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u, v, u1, v1, 1, 0, 0);
                case 3 -> quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u, v, u1, v1, 0, 0, -1);
                case 4 -> quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u, v, u1, v1, 0, 1, 0);
                default -> quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u, v, u1, v1, 0, -1, 0);
            }
        }

        /** Corners bottom-left, bottom-right, top-right, top-left as seen from outside. */
        void quad(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                  float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
            v(ax, ay, az, u0, v1, nx, ny, nz);
            v(bx, by, bz, u1, v1, nx, ny, nz);
            v(cx, cy, cz, u1, v0, nx, ny, nz);
            v(dx, dy, dz, u0, v0, nx, ny, nz);
        }

        /** The four sides from a box-UV side row at (u, v): left d | front w | right d | back w, all h tall. */
        void sides(float x0, float y0, float z0, float x1, float y1, float z1, float u, float v) {
            float w = x1 - x0, h = y1 - y0, d = z1 - z0;
            face(0, x0, y0, z0, x1, y1, z1, u, v, d, h);
            face(1, x0, y0, z0, x1, y1, z1, u + d, v, w, h);
            face(2, x0, y0, z0, x1, y1, z1, u + d + w, v, d, h);
            face(3, x0, y0, z0, x1, y1, z1, u + 2 * d + w, v, w, h);
        }

        /** Every face (that {@code mask} allows, bit per face) stretched over one material rect. */
        void mat(float x0, float y0, float z0, float x1, float y1, float z1, float u, float v, float w, float h, int mask) {
            for (int f = 0; f < 6; f++) if ((mask >> f & 1) != 0) face(f, x0, y0, z0, x1, y1, z1, u, v, w, h);
        }

        /** The same mesher in a frame turned {@code deg} about the machine's middle (or moved, then turned about an axis). */
        Mesh turned(float deg) {
            PoseStack ps = copy();
            ps.mulPose(Axis.YP.rotationDegrees(deg));
            return new Mesh(vc, ps.last(), light).tint(r, g, b, a);
        }

        PoseStack copy() {
            PoseStack ps = new PoseStack();
            ps.last().pose().set(pose.pose());
            ps.last().normal().set(pose.normal());
            return ps;
        }

        void mat(float x0, float y0, float z0, float x1, float y1, float z1, float[] m) {
            mat(x0, y0, z0, x1, y1, z1, m[0], m[1], m[2], m[3], 0b111111);
        }
    }

    static final float[] BRASS = {200, 0, 16, 16}, COPPER = {216, 0, 16, 16}, DARK = {232, 0, 16, 16}, WHITE = {249, 1, 6, 6},
            RED = {248, 8, 8, 8}, PILLAR = {204, 16, 3, 40}, SIGHT = {232, 16, 4, 10}, AMBER = {240, 16, 8, 8}, BEIGE = {2, 6, 40, 9};
    static final int SIDES = 0b001111, ALL = 0b111111;

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(ExtractorBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        float now = level.getGameTime() + partial;
        Direction facing = be.facing();
        BlockPos pos = be.getBlockPos();
        int lit = LevelRenderer.getLightColor(level, pos.relative(facing, 2).above());
        byte state = be.state();
        int col = be.color();
        float cr = (col >> 16 & 255) / 255f, cg = (col >> 8 & 255) / 255f, cb = (col & 255) / 255f;
        float run = state == ExtractorBlockEntity.RUNNING ? Mth.clamp((now - be.runStart()) / Math.max(1f, be.runEnd() - be.runStart()), 0, 1) : state == ExtractorBlockEntity.DONE ? 1 : 0;
        float doors = state == ExtractorBlockEntity.DONE ? ease(Mth.clamp((now - be.stateAt()) / 14f, 0, 1)) : 0;
        float hatch = state == ExtractorBlockEntity.LOADED ? Mth.sin(Mth.PI * Mth.clamp((now - be.stateAt()) / 26f, 0, 1)) : 0;
        float pull = state == ExtractorBlockEntity.LOADED ? Mth.clamp(1 - (now - be.lastPump()) / 5f, 0, 1) : 0;
        float pumping = state == ExtractorBlockEntity.LOADED ? Mth.clamp(1 - (now - be.lastPump()) / 16f, 0, 1) : 0;
        float gauge = state == ExtractorBlockEntity.IDLE ? 0 : state == ExtractorBlockEntity.LOADED ? be.pumpedFraction() : 1;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        Mesh m = new Mesh(buffers.getBuffer(RenderType.entityCutout(TEX)), pose.last(), lit);
        body(m, now);
        // the hatch: its frame, and the shutter rolling up off the dark hole behind it
        m.sides(-9, 4, 23, 9, 13, 24, 40, 32);
        m.face(1, -9, 4, 23, 9, 13, 24, 41, 32, 18, 9);
        m.face(1, -7, 5, 24, 7, 12, 24.02f, 166, 52, 14, 7);
        float shutterBottom = 5 + 7 * hatch;
        if (shutterBottom < 11.9f) m.face(1, -7, shutterBottom, 24, 7, 12, 24.06f, 152, 52 + 7 * hatch, 14, 7 * (1 - hatch));
        // the status lamp over it
        int prev = m.light;
        m.light = LightTexture.FULL_BRIGHT;
        float blink = 0.6f + 0.4f * Mth.sin(now * 0.4f);
        switch (state) {
            case ExtractorBlockEntity.LOADED -> m.tint(1f, 0.62f * blink + 0.2f, 0.1f, 1);
            case ExtractorBlockEntity.RUNNING -> m.tint(cr * blink, cg * blink, cb * blink, 1);
            case ExtractorBlockEntity.DONE -> m.tint(0.3f, 1f, 0.4f, 1);
            default -> m.tint(0.35f, 0.28f, 0.12f, 1);
        }
        m.mat(-1.5f, 14, 24, 1.5f, 15.6f, 25, WHITE[0], WHITE[1], WHITE[2], WHITE[3], ALL);
        m.tint(1, 1, 1, 1);
        // the lit plate on the cap, the emitters (the pad, and the one under the cap)
        m.face(1, -15, 53.5f, 22, 15, 59.5f, 22.6f, 114, 52, 30, 6);
        m.face(4, -15, 19, -15, 15, 19.5f, 15, 84, 52, 30, 30);
        m.face(5, -12, 50.4f, -12, 12, 51, 12, 84, 52, 30, 30);
        m.light = prev;
        m.mat(-15, 53.5f, 22, 15, 59.5f, 22.6f, DARK[0], DARK[1], DARK[2], DARK[3], 0b111101);
        pump(m, pull, gauge);
        pose.popPose();

        // the glass (translucent), its doors sliding apart when it's done
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        Mesh gl = new Mesh(buffers.getBuffer(FxRenderTypes.entityGlass(TEX)), pose.last(), lit);
        for (int i = 0; i < 8; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 45));
            Mesh p = new Mesh(gl.vc, pose.last(), lit);
            if (i == 0) {
                float slide = SIDE / 2 * doors;
                p.face(1, -SIDE / 2 - slide, GLASS_Y0, APO - 0.4f, -slide, GLASS_Y1, APO + 0.15f, 114, 58, 7, 31);
                p.face(1, slide, GLASS_Y0, APO - 0.4f, SIDE / 2 + slide, GLASS_Y1, APO + 0.15f, 121, 58, 7, 31);
            } else {
                p.face(1, -SIDE / 2, GLASS_Y0, APO - 0.2f, SIDE / 2, GLASS_Y1, APO, 114, 58, 14, 31);
            }
            pose.popPose();
        }
        // the E.G.O in the chamber: grown from a spark while it runs, hanging there once it's done
        float grow = state == ExtractorBlockEntity.RUNNING ? smooth(Mth.clamp((run - 0.12f) / 0.8f, 0, 1)) : state == ExtractorBlockEntity.DONE ? 1 : 0;
        if (grow > 0.01f && !be.result().isEmpty()) {
            pose.pushPose();
            pose.translate(0, 35 / 16f + Mth.sin(now * 0.08f) * 0.04f, 0);
            float spin = state == ExtractorBlockEntity.RUNNING ? now * (6 - 4 * run) : now * 1.2f;
            pose.mulPose(Axis.YP.rotationDegrees(spin));
            float s = 0.95f * grow;
            pose.scale(s, s, s);
            Minecraft.getInstance().getItemRenderer().renderStatic(be.result(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    pose, buffers, level, (int) pos.asLong());
            pose.popPose();
        }
        pose.popPose();

        // the light: in camera space (the glow helpers face the camera from there)
        pose.pushPose();
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        pose.translate(cam.x - pos.getX(), cam.y - pos.getY(), cam.z - pos.getZ());
        Fx fx = new Fx(buffers.getBuffer(FxRenderTypes.GLOW), pose.last().pose(), pos, facing, cam);
        light(fx, be, state, now, run, grow, pumping, cr, cg, cb);
        pose.popPose();
    }

    /** The base, the collar, the pillars, the mullions and braces, the cap. */
    static void body(Mesh m, float now) {
        m.sides(-24, 0, -24, 24, 3, 24, 0, 0);
        m.face(4, -24, 0, -24, 24, 3, 24, BEIGE[0], BEIGE[1], BEIGE[2], BEIGE[3]);
        m.sides(-23, 3, -23, 23, 14, 23, 0, 5);
        m.sides(-24, 14, -24, 24, 16, 24, 0, 3);
        m.face(4, -24, 14, -24, 24, 16, 24, BEIGE[0], BEIGE[1], BEIGE[2], BEIGE[3]);
        // the copper collar and its top, round the pad
        m.sides(-20, 16, -20, 20, 19, 20, 0, 26);
        m.face(4, -20, 16, -20, 20, 19, 20, 44, 52, 40, 40);
        // the corner pillars and their braces to the glass
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
            float x0 = sx < 0 ? -24 : 21, z0 = sz < 0 ? -24 : 21;
            m.mat(x0, 16, z0, x0 + 3, 53, z0 + 3, PILLAR[0], PILLAR[1], PILLAR[2], PILLAR[3], SIDES);
        }
        for (int i = 0; i < 4; i++) {
            Mesh d = m.turned(45 + i * 90);
            for (float y : new float[]{23, 46}) d.mat(-0.8f, y, APO + 0.4f, 0.8f, y + 2, 31, BRASS);
        }
        // the mullions at the octagon's corners, brass bands round its top and bottom, the braces on the diagonals
        float rv = APO / Mth.cos(Mth.PI / 8);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 8 + i * Math.PI / 4;
            float x = (float) (Math.sin(a) * rv), z = (float) (Math.cos(a) * rv);
            m.mat(x - 0.8f, GLASS_Y0, z - 0.8f, x + 0.8f, GLASS_Y1, z + 0.8f, BRASS);
        }
        // the cap: its lip (dark underneath, it's the chamber's ceiling), its body, its top
        m.sides(-23, 51, -23, 23, 53, 23, 0, 16);
        m.face(5, -23, 51, -23, 23, 53, 23, DARK[0], DARK[1], DARK[2], DARK[3]);
        m.sides(-22, 53, -22, 22, 60, 22, 0, 18);
        m.face(4, -22, 53, -22, 22, 60, 22, 0, 52, 44, 44);
        // on top: the stub pipes, the vent, the beacon
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2)
            m.mat(sx * 13 - 1.5f, 60, sz * 13 - 1.5f, sx * 13 + 1.5f, 64, sz * 13 + 1.5f, COPPER);
        m.mat(-7, 60, -7, 7, 61.5f, 7, DARK);
        m.mat(-2, 60, 14, 2, 63, 18, AMBER);
    }

    /** The pump at the machine's right: body, gauge and needle, sight tube, lever, piston, the hose up to the ceiling. */
    static void pump(Mesh m, float pull, float gauge) {
        m.sides(26, 0, -6, 38, 3, 6, 40, 29);
        m.sides(27, 3, -5, 37, 25, 5, 0, 29);
        m.face(4, 27, 3, -5, 37, 25, 5, 180, 52, 10, 10);
        // the pipe into the base
        m.mat(23, 5, -1.5f, 27, 8, 1.5f, COPPER[0], COPPER[1], COPPER[2], COPPER[3], 0b011010 | 0b000101);
        // the gauge (lit) and its needle
        int prev = m.light;
        m.light = LightTexture.FULL_BRIGHT;
        m.face(1, 29, 15, 5, 35, 21, 5.4f, 144, 52, 8, 8);
        m.light = prev;
        m.mat(29, 15, 4.9f, 35, 21, 5.3f, DARK[0], DARK[1], DARK[2], DARK[3], 0b111101);
        PoseStack ps = m.copy();
        ps.translate(32 / 16f, 18 / 16f, 5.5f / 16f);
        float phi = -210 + 240 * gauge;
        ps.mulPose(Axis.ZP.rotationDegrees(-phi));
        Mesh n = new Mesh(m.vc, ps.last(), LightTexture.FULL_BRIGHT).tint(0.9f, 0.12f, 0.1f, 1);
        n.mat(-0.5f, -0.25f, 0, 2.6f, 0.25f, 0.3f, WHITE);
        // the sight tube: its frame, and the Enkephalin in it (lit)
        m.face(1, 35.2f, 4, 5, 36.8f, 13, 5.3f, SIGHT[0], SIGHT[1], SIGHT[2], SIGHT[3]);
        if (gauge > 0.01f) {
            Mesh l = new Mesh(m.vc, m.pose, LightTexture.FULL_BRIGHT).tint(0.5f, 0.95f, 0.8f, 1);
            l.face(1, 35.6f, 4.5f, 5, 36.4f, 4.5f + 8 * gauge, 5.35f, WHITE[0], WHITE[1], WHITE[2], WHITE[3]);
        }
        // the lever: pulled down with each stroke
        ps = m.copy();
        ps.translate(30 / 16f, 9 / 16f, 5.4f / 16f);
        ps.mulPose(Axis.XP.rotationDegrees(30 + 115 * pull));
        Mesh lv = new Mesh(m.vc, ps.last(), m.light);
        lv.mat(-0.75f, 0, -0.75f, 0.75f, 9, 0.75f, DARK);
        lv.mat(-1.6f, 8, -1.6f, 1.6f, 11.2f, 1.6f, RED);
        m.mat(28.5f, 7.5f, 5, 31.5f, 10.5f, 6.2f, BRASS);
        // the piston (rides up and down with the lever) and the hose up to the ceiling pipe
        float rod = 25 + 4 * (1 - pull);
        m.mat(31, 25, 0.5f, 33, rod, 2.5f, BRASS);
        m.mat(30, rod, -0.5f, 34, rod + 1.5f, 3.5f, DARK);
        m.mat(30, 25, -4.5f, 34, 28, -0.5f, BRASS);
        m.mat(30.5f, 28, -4, 33.5f, 84, -1, 200, 16, 4, 64, SIDES);
        m.mat(30, 84, -4.5f, 34, 88, -0.5f, BRASS);
    }

    // ------------------------------------------------------------------ the light inside

    /** Points in the machine's frame (px) turned into camera space. */
    static final class Fx {
        final VertexConsumer vc;
        final Matrix4f m;
        final Vec3 origin, right, front, cam;

        Fx(VertexConsumer vc, Matrix4f m, BlockPos pos, Direction facing, Vec3 cam) {
            this.vc = vc;
            this.m = m;
            this.origin = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            Direction r = Extractor.right(facing);
            this.right = new Vec3(r.getStepX(), 0, r.getStepZ());
            this.front = new Vec3(facing.getStepX(), 0, facing.getStepZ());
            this.cam = cam;
        }

        Vec3 at(double x, double y, double z) {
            return origin.add(right.scale(x / 16)).add(0, y / 16, 0).add(front.scale(z / 16)).subtract(cam);
        }

        Vec3 dir(double x, double z) {
            return right.scale(x).add(front.scale(z)).normalize();
        }
    }

    static final float EK_R = 0.5f, EK_G = 0.92f, EK_B = 0.78f;

    static void light(Fx fx, ExtractorBlockEntity be, byte state, float now, float run, float grow, float pumping, float cr, float cg, float cb) {
        Vec3 up = new Vec3(0, 1, 0);
        // the Enkephalin in the chamber: rising as it's pumped, burning off into the recipe's light as it runs
        float level = state == ExtractorBlockEntity.LOADED ? be.pumpedFraction() : state == ExtractorBlockEntity.RUNNING ? 1 - smooth(Mth.clamp(run / 0.85f, 0, 1)) : 0;
        float shift = state == ExtractorBlockEntity.RUNNING ? Mth.clamp(run / 0.25f, 0, 1) : 0;
        float lr = Mth.lerp(shift, EK_R, cr), lg = Mth.lerp(shift, EK_G, cg), lb = Mth.lerp(shift, EK_B, cb);
        if (level > 0.01f) {
            float top = GLASS_Y0 + 0.3f + (LIQUID_TOP - GLASS_Y0) * level + Mth.sin(now * 0.2f) * 0.25f;
            float ap = APO - 0.8f, hs = SIDE / 2 - 0.4f;
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                Vec3 t = fx.dir(Math.cos(a), -Math.sin(a));
                Vec3 c0 = fx.at(Math.sin(a) * ap, GLASS_Y0 + 0.3f, Math.cos(a) * ap), c1 = fx.at(Math.sin(a) * ap, top, Math.cos(a) * ap);
                Vec3 h = t.scale(hs / 16);
                glowQuad(fx, c0.subtract(h), c0.add(h), c1.add(h), c1.subtract(h), lr, lg, lb, 0.22f, 0.12f);
            }
            FxRenderTypes.annulus(fx.vc, fx.m, fx.at(0, top, 0), up, 0, (APO - 0.8f) / 16, 24, lr, lg, lb, 0.3f, 0.22f);
        }
        // the hose: Enkephalin running down it while you pump
        if (pumping > 0.01f) {
            for (int i = 0; i < 6; i++) {
                float y = 86 - ((now * 3 + i * 10) % 58);
                Vec3 a = fx.at(32, y, -0.9), b = fx.at(32, y - 4, -0.9);
                FxRenderTypes.tube(fx.vc, fx.m, a, b, 0.07f, 0.04f, 6, EK_R, EK_G, EK_B, 0.6f * pumping, 0.1f * pumping);
            }
        }
        if (state == ExtractorBlockEntity.RUNNING) {
            float in = Mth.clamp(run / 0.08f, 0, 1), pulse = 0.8f + 0.2f * Mth.sin(now * 0.5f);
            // the pillar of light between the emitters, and its glow
            Vec3 a = fx.at(0, 19.6, 0), b = fx.at(0, 50.4, 0);
            FxRenderTypes.tube(fx.vc, fx.m, a, b, 0.05f + 0.05f * pulse * in, 0.05f + 0.05f * pulse * in, 10, cr, cg, cb, 0.85f * in, 0.85f * in);
            FxRenderTypes.tube(fx.vc, fx.m, a, b, 0.22f * in, 0.22f * in, 14, cr, cg, cb, 0.18f * in, 0.18f * in);
            // the circle on the pad, and two rings turning round the forming E.G.O
            float r = 0.85f * in;
            boolean red = cr > cb + 0.2f;
            if (red) FellFx.circle(fx.vc, fx.m, fx.at(0, 19.8, 0), up, r, now * 0.04f, 0.9f * in);
            else EgoClient.magicCircle(fx.vc, fx.m, fx.at(0, 19.8, 0), up, r, now * 0.04f, 0.9f * in);
            Vec3 c = fx.at(0, 35, 0);
            for (int k = 0; k < 2; k++) {
                double ang = now * (k == 0 ? 0.05 : -0.07) + k * 1.2;
                Vec3 n = fx.dir(Math.cos(ang), Math.sin(ang)).add(0, k == 0 ? 0.35 : -0.35, 0).normalize();
                FxRenderTypes.annulus(fx.vc, fx.m, c, n, 0.48f + 0.05f * k, 0.52f + 0.05f * k, 36, cr, cg, cb, 0.7f * in, 0.7f * in);
            }
            // the spark it grows from (fading as the E.G.O takes shape)
            float spark = (1 - grow) * in;
            if (spark > 0.02f) {
                Vec3 toCam = c.scale(-1).normalize();
                FxRenderTypes.annulus(fx.vc, fx.m, c, toCam, 0, 0.12f + 0.04f * Mth.sin(now * 0.9f), 16, 1, 1, 1, 0.95f * spark, 0);
                FxRenderTypes.annulus(fx.vc, fx.m, c, toCam, 0, 0.45f, 20, cr, cg, cb, 0.5f * spark, 0);
            }
            // the emitters glow
            FxRenderTypes.annulus(fx.vc, fx.m, fx.at(0, 19.7, 0), up, 0, 0.9f, 28, cr, cg, cb, 0.35f * in * pulse, 0);
            FxRenderTypes.annulus(fx.vc, fx.m, fx.at(0, 50.3, 0), up, 0, 0.75f, 28, cr, cg, cb, 0.3f * in * pulse, 0);
            // the beacon on top
            FxRenderTypes.annulus(fx.vc, fx.m, fx.at(0, 64, 16), up, 0, 0.35f, 16, 1f, 0.7f, 0.2f, 0.6f * pulse, 0);
        } else if (state == ExtractorBlockEntity.DONE) {
            Vec3 c = fx.at(0, 35, 0);
            FxRenderTypes.annulus(fx.vc, fx.m, fx.at(0, 19.7, 0), up, 0, 0.8f, 28, cr, cg, cb, 0.3f, 0);
            FxRenderTypes.annulus(fx.vc, fx.m, c, c.scale(-1).normalize(), 0, 0.7f, 24, cr, cg, cb, 0.22f, 0);
        }
    }

    static void glowQuad(Fx fx, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float r, float g, float bl, float alphaLow, float alphaHigh) {
        fx.vc.addVertex(fx.m, (float) a.x, (float) a.y, (float) a.z).setColor(r, g, bl, alphaLow);
        fx.vc.addVertex(fx.m, (float) b.x, (float) b.y, (float) b.z).setColor(r, g, bl, alphaLow);
        fx.vc.addVertex(fx.m, (float) c.x, (float) c.y, (float) c.z).setColor(r, g, bl, alphaHigh);
        fx.vc.addVertex(fx.m, (float) d.x, (float) d.y, (float) d.z).setColor(r, g, bl, alphaHigh);
    }

    static float ease(float k) {
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    static float smooth(float k) {
        return k * k * (3 - 2 * k);
    }

    @Override
    public AABB getRenderBoundingBox(ExtractorBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 3, p.getY(), p.getZ() - 3, p.getX() + 4, p.getY() + 7, p.getZ() + 4);
    }
}
