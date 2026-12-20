package com.slop.projectminecraft.client.ring;

import com.slop.projectminecraft.ring.Blood;
import com.slop.projectminecraft.ring.CanvasBlockEntity;
import com.slop.projectminecraft.ring.CanvasData;
import com.slop.projectminecraft.ring.Grading;
import com.slop.projectminecraft.ring.Ring;
import com.slop.projectminecraft.ring.RingNet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Painting a canvas: left-drag paints with the blood picked, right-drag erases (free). Three brush sizes, an eyedropper, fill, undo,
 * clear. Each newly painted pixel will cost a unit of its blood from the brush in hand; the counts on the swatches show what's left.
 * The paint is sent when the screen closes; Sign (twice, to be sure) names it and locks it for judging.
 */
public class CanvasScreen extends Screen {
    static final int N = Grading.N, ERASER = 0;
    final BlockPos pos;
    final CanvasData shown;
    final int[] px, orig;
    final boolean readOnly;
    final Map<Integer, Integer> cost = new HashMap<>();
    final Deque<int[]> undo = new ArrayDeque<>();
    int colour = -1, size = 1, mode;                 // mode: 0 paint, 1 eyedropper, 2 fill
    int cell, cx0, cy0, lastX = -1, lastY = -1;
    boolean dirty, sent, armed;
    String note = "";
    EditBox titleBox;
    Button sign;

    public CanvasScreen(BlockPos pos) {
        super(Component.translatable("block.projectminecraft.blood_canvas"));
        this.pos = pos;
        Minecraft mc = Minecraft.getInstance();
        CanvasData d = mc.level != null && mc.level.getBlockEntity(pos) instanceof CanvasBlockEntity be ? be.data().copy() : new CanvasData();
        shown = d;
        px = d.px.clone();
        orig = d.px.clone();
        readOnly = d.signed || com.slop.projectminecraft.ring.Corridor.inCorridor(net.minecraft.client.Minecraft.getInstance().level);
        Blood.Paint cur = brush().isEmpty() ? null : Blood.current(brush());
        colour = cur == null ? ERASER : cur.rgb();
    }

    static ItemStack brush() {
        var p = Minecraft.getInstance().player;
        if (p == null) return ItemStack.EMPTY;
        if (p.getMainHandItem().is(Ring.BLOOD_BRUSH.get())) return p.getMainHandItem();
        if (p.getOffhandItem().is(Ring.BLOOD_BRUSH.get())) return p.getOffhandItem();
        return ItemStack.EMPTY;
    }

    List<Blood.Paint> paints() {
        ItemStack b = brush();
        return b.isEmpty() ? List.of() : Blood.paints(b);
    }

    boolean creative() {
        return Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
    }

    int units(int c) {
        for (Blood.Paint p : paints()) if (p.rgb() == c) return p.units();
        return -1;
    }

    int left(int c) {
        int u = units(c);
        if (u < 0) return 0;
        return creative() ? 999 : u - cost.getOrDefault(c, 0);
    }

    @Override
    protected void init() {
        cell = Math.max(4, Math.min(9, (height - 74) / N));
        cx0 = width / 2 - N * cell / 2 - 60;
        cy0 = 26;
        int rx = cx0 + N * cell + 14, by = cy0 + 118;
        if (readOnly) {
            addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(rx, cy0 + N * cell - 20, 120, 20).build());
            return;
        }
        for (int s = 1; s <= 3; s++) {
            int k = s;
            addRenderableWidget(Button.builder(Component.literal(k + "px"), b -> {
                size = k;
                mode = 0;
            }).bounds(rx + (s - 1) * 41, by, 38, 18).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.projectminecraft.canvas.pick"), b -> mode = mode == 1 ? 0 : 1).bounds(rx, by + 21, 59, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.projectminecraft.canvas.fill"), b -> mode = mode == 2 ? 0 : 2).bounds(rx + 62, by + 21, 59, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.projectminecraft.canvas.undo"), b -> undoOnce()).bounds(rx, by + 42, 59, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.projectminecraft.canvas.clear"), b -> {
            push();
            for (int i = 0; i < px.length; i++) set(i, 0);
        }).bounds(rx + 62, by + 42, 59, 18).build());
        int ty = Math.max(by + 68, cy0 + N * cell - 42);
        titleBox = new EditBox(font, rx, ty, 121, 18, Component.translatable("gui.projectminecraft.canvas.title"));
        titleBox.setMaxLength(32);
        titleBox.setHint(Component.translatable("gui.projectminecraft.canvas.title").withStyle(ChatFormatting.DARK_GRAY));
        addRenderableWidget(titleBox);
        sign = addRenderableWidget(Button.builder(Component.translatable("gui.projectminecraft.canvas.sign"), b -> signClicked()).bounds(rx, ty + 22, 121, 20).build());
    }

    void signClicked() {
        if (count() == 0) {
            note = Component.translatable("gui.projectminecraft.canvas.empty").getString();
            return;
        }
        if (!armed) {
            armed = true;
            sign.setMessage(Component.translatable("gui.projectminecraft.canvas.sign_sure").withStyle(ChatFormatting.GOLD));
            return;
        }
        PacketDistributor.sendToServer(new RingNet.Paint(pos, px, true, titleBox.getValue()));
        sent = true;
        onClose();
    }

    int count() {
        int n = 0;
        for (int c : px) if (c != 0) n++;
        return n;
    }

    void push() {
        undo.push(px.clone());
        while (undo.size() > 40) undo.removeLast();
    }

    void undoOnce() {
        if (undo.isEmpty()) return;
        int[] prev = undo.pop();
        System.arraycopy(prev, 0, px, 0, px.length);
        cost.clear();
        for (int i = 0; i < px.length; i++) if (px[i] != orig[i] && px[i] != 0) cost.merge(px[i], 1, Integer::sum);
        dirty = true;
    }

    /** Sets a pixel, keeping the blood owed in step; false if there's no blood left for it. */
    boolean set(int i, int c) {
        int a = px[i];
        if (a == c) return true;
        if (c != 0 && c != orig[i] && left(c) <= 0) return false;
        if (a != 0 && a != orig[i]) cost.merge(a, -1, Integer::sum);
        if (c != 0 && c != orig[i]) cost.merge(c, 1, Integer::sum);
        px[i] = c;
        dirty = true;
        return true;
    }

    void dab(int x, int y, int c) {
        int o = (size - 1) / 2;
        for (int dy = 0; dy < size; dy++)
            for (int dx = 0; dx < size; dx++) {
                int xx = x - o + dx, yy = y - o + dy;
                if (xx >= 0 && yy >= 0 && xx < N && yy < N && !set(yy * N + xx, c)) note = Component.translatable("gui.projectminecraft.canvas.dry").getString();
            }
    }

    void line(int x0, int y0, int x1, int y1, int c) {
        int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0), sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, err = dx + dy;
        while (true) {
            dab(x0, y0, c);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    void fill(int x, int y, int c) {
        int start = y * N + x, target = px[start];
        if (target == c) return;
        boolean[] seen = new boolean[px.length];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        q.add(start);
        seen[start] = true;
        while (!q.isEmpty()) {
            int i = q.poll();
            if (!set(i, c)) {
                note = Component.translatable("gui.projectminecraft.canvas.dry").getString();
                return;
            }
            int xx = i % N, yy = i / N;
            int[] nb = {xx > 0 ? i - 1 : -1, xx < N - 1 ? i + 1 : -1, yy > 0 ? i - N : -1, yy < N - 1 ? i + N : -1};
            for (int k : nb)
                if (k >= 0 && !seen[k] && px[k] == target) {
                    seen[k] = true;
                    q.add(k);
                }
        }
    }

    int cellX(double mx) {
        return (int) Math.floor((mx - cx0) / cell);
    }

    int cellY(double my) {
        return (int) Math.floor((my - cy0) / cell);
    }

    boolean onCanvas(int x, int y) {
        return x >= 0 && y >= 0 && x < N && y < N;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (readOnly) return false;
        // the swatches
        int rx = cx0 + N * cell + 14;
        List<Blood.Paint> paints = paints();
        for (int k = 0; k <= paints.size(); k++) {
            int sx = rx + (k % 4) * 31, sy = cy0 + 14 + (k / 4) * 30;
            if (mx >= sx && mx < sx + 26 && my >= sy && my < sy + 18) {
                colour = k == 0 ? ERASER : paints.get(k - 1).rgb();
                if (mode == 1) mode = 0;
                return true;
            }
        }
        int x = cellX(mx), y = cellY(my);
        if (!onCanvas(x, y)) return false;
        note = "";
        if (mode == 1) {
            int c = px[y * N + x];
            if (c != 0 && units(c) < 0) note = Component.translatable("gui.projectminecraft.canvas.not_on_brush").getString();
            else if (c != 0) colour = c;
            mode = 0;
            return true;
        }
        push();
        int c = button == 1 ? ERASER : colour;
        if (minecraft != null && c != ERASER)
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    com.slop.projectminecraft.registry.ModSounds.RING_BRUSH.get(), 0.9f + (float) Math.random() * 0.2f, 0.5f));
        if (mode == 2) fill(x, y, c);
        else {
            dab(x, y, c);
            lastX = x;
            lastY = y;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!readOnly && mode == 0 && lastX >= 0) {
            int x = Math.max(0, Math.min(N - 1, cellX(mx))), y = Math.max(0, Math.min(N - 1, cellY(my)));
            line(lastX, lastY, x, y, button == 1 ? ERASER : colour);
            lastX = x;
            lastY = y;
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        lastX = lastY = -1;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int w = N * cell;
        g.fill(cx0 - 4, cy0 - 4, cx0 + w + 4, cy0 + w + 4, 0xFF8A6A3A);
        g.fill(cx0 - 2, cy0 - 2, cx0 + w + 2, cy0 + w + 2, 0xFF3A2A1A);
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                int c = px[y * N + x];
                int argb = c == 0 ? (((x + y) & 1) == 0 ? 0xFFEDE6D6 : 0xFFE6DECC) : 0xFF000000 | c;
                g.fill(cx0 + x * cell, cy0 + y * cell, cx0 + (x + 1) * cell, cy0 + (y + 1) * cell, argb);
            }
        int hx = cellX(mx), hy = cellY(my);
        if (!readOnly && onCanvas(hx, hy)) {
            int s = mode == 0 ? size : 1, o = (s - 1) / 2;
            g.renderOutline(cx0 + (hx - o) * cell, cy0 + (hy - o) * cell, s * cell, s * cell, 0xC0FFFFFF);
        }
        int rx = cx0 + w + 14;
        g.drawString(font, shown.signed ? Component.literal("\u201C" + shown.title + "\u201D") : getTitle(), rx, cy0 - 12, 0xFFFFFF);
        if (readOnly) {
            renderJudgement(g, rx);
            return;
        }
        // swatches: the eraser, then each blood on the brush with what's left of it
        g.drawString(font, Component.translatable("gui.projectminecraft.canvas.bloods"), rx, cy0 + 2, 0xB0B0B0);
        List<Blood.Paint> paints = paints();
        for (int k = 0; k <= paints.size(); k++) {
            int sx = rx + (k % 4) * 31, sy = cy0 + 14 + (k / 4) * 30;
            int c = k == 0 ? ERASER : paints.get(k - 1).rgb();
            boolean picked = c == colour;
            g.fill(sx - 1, sy - 1, sx + 27, sy + 19, picked ? 0xFFFFFFFF : 0xFF202020);
            if (k == 0) {
                g.fill(sx, sy, sx + 26, sy + 18, 0xFFEDE6D6);
                g.drawCenteredString(font, "\u2715", sx + 13, sy + 5, 0x806040);
            } else {
                g.fill(sx, sy, sx + 26, sy + 18, 0xFF000000 | c);
                if (paints.get(k - 1).vivid()) g.drawString(font, "\u2726", sx + 2, sy + 1, 0xFFFFFF);
                String n = creative() ? "\u221E" : String.valueOf(left(c));
                g.drawString(font, n, sx + 13 - font.width(n) / 2, sy + 20, left(c) > 0 ? 0xE0E0E0 : 0xE04040);
            }
        }
        if (paints.isEmpty())
            g.drawWordWrap(font, Component.translatable(brush().isEmpty() ? "gui.projectminecraft.canvas.no_brush" : "gui.projectminecraft.canvas.dry_brush"),
                    rx + 31, cy0 + 16, 92, 0xC08080);
        String m = Component.translatable(mode == 1 ? "gui.projectminecraft.canvas.mode_pick" : mode == 2 ? "gui.projectminecraft.canvas.mode_fill"
                : "gui.projectminecraft.canvas.mode_paint", size).getString();
        g.drawString(font, m, rx, cy0 + 106, 0xD0C080);
        g.drawString(font, Component.translatable("gui.projectminecraft.canvas.painted", count(), Grading.PIXELS), cx0, cy0 + w + 8, 0xA0A0A0);
        if (!note.isEmpty()) g.drawString(font, note, cx0, cy0 + w + 20, 0xE06060);
        else g.drawString(font, Component.translatable("gui.projectminecraft.canvas.help"), cx0, cy0 + w + 20, 0x808080);
    }

    void renderJudgement(GuiGraphics g, int rx) {
        g.drawString(font, Component.translatable("block.projectminecraft.blood_canvas.by", shown.author), rx, cy0 + 2, 0xB0B0B0);
        Grading.Result r = shown.result;
        if (!shown.judged) {
            g.drawWordWrap(font, Component.translatable("block.projectminecraft.blood_canvas.awaiting"), rx, cy0 + 20, 120, 0xE0B040);
            return;
        }
        if (r == null) return;
        int gr = r.grade();
        g.pose().pushPose();
        g.pose().translate(rx, cy0 + 20, 0);
        g.pose().scale(3, 3, 1);
        g.drawString(font, Component.literal(Grading.GRADES[gr]).withStyle(Grading.colour(gr)), 0, 0, 0xFFFFFF);
        g.pose().popPose();
        if (r.plagiarised()) {
            g.drawWordWrap(font, Component.translatable("block.projectminecraft.blood_canvas.copy"), rx, cy0 + 52, 120, 0xC03030);
            return;
        }
        String[] keys = {"coverage", "colours", "structure", "rare"};
        int[] got = {r.coverage(), r.colours(), r.structure(), r.rare()}, of = {30, 20, 35, 15};
        for (int i = 0; i < 4; i++) {
            int y = cy0 + 52 + i * 12;
            g.drawString(font, Component.translatable("gui.projectminecraft.canvas." + keys[i]), rx, y, 0xA0A0A0);
            g.drawString(font, got[i] + "/" + of[i], rx + 92, y, 0xFFFFFF);
        }
        g.drawString(font, Component.translatable("gui.projectminecraft.canvas.total", r.total()), rx, cy0 + 104, 0xFFD060);
    }

    @Override
    public void removed() {
        if (!readOnly && !sent && dirty) PacketDistributor.sendToServer(new RingNet.Paint(pos, px, false, ""));
        sent = true;
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
