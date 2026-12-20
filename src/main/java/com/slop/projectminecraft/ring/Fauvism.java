package com.slop.projectminecraft.ring;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;

/**
 * The Students' own canvases for the gallery walls, made up from the mobs' bloods: a wash, a few big shapes, slashing strokes
 * and splatter. Titles and painters are our own.
 */
public final class Fauvism {
    private Fauvism() {}

    static final int N = Grading.N;
    static final String[] TITLES = {"Supper in Rouge", "The Unbandaged", "Garden After the Hunt", "Portrait of an Appetite", "Still Life, Still Warm",
            "Nocturne for Three Hounds", "The Patient Sea", "Laughter in Cobalt", "Study of an Opening", "Mother's Kitchen, Again",
            "Field of Opened Things", "The Docent's Breakfast", "Self-Portrait as Weather", "A Quiet Butchery", "Sunday in the Nest",
            "What the Lamb Saw", "Composition with Teeth", "Evening, Undressed", "The Last Model", "Hymn of the Brush"};
    static final String[] PAINTERS = {"Student Ilse", "Student Bartholo", "Student Nadja", "Student Corvin", "Student Esme", "Student Teodor",
            "Docent Aurelio", "Student Mirela", "Student Quill", "Docent Severine"};

    static int[] palette(RandomSource r, int n) {
        List<Integer> all = new ArrayList<>(Blood.COLOURS.values());
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = all.remove(r.nextInt(all.size()));
        return out;
    }

    /** A finished, signed and judged piece. */
    public static CanvasData piece(RandomSource r) {
        CanvasData d = new CanvasData();
        int[] pal = palette(r, 4 + r.nextInt(2));
        int vivid = Critique.RARE[r.nextInt(Critique.RARE.length)];
        int[] px = d.px;
        // the wash: one colour, or a horizon of two
        int horizon = r.nextBoolean() ? 10 + r.nextInt(12) : -1;
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) px[y * N + x] = horizon >= 0 && y > horizon + (int) (Math.sin(x * 0.4) * 1.5) ? pal[1] : pal[0];
        // big shapes
        int shapes = 2 + r.nextInt(3);
        for (int i = 0; i < shapes; i++) blob(px, r, 4 + r.nextInt(N - 8), 4 + r.nextInt(N - 8), 3 + r.nextInt(6), 2 + r.nextInt(5), pal[2 + r.nextInt(pal.length - 2)]);
        // strokes
        int strokes = 3 + r.nextInt(4);
        for (int i = 0; i < strokes; i++) stroke(px, r, pal[r.nextInt(pal.length)], 8 + r.nextInt(18));
        // the vivid accent, then splatter
        if (r.nextInt(3) == 0) {
            blob(px, r, 6 + r.nextInt(N - 12), 6 + r.nextInt(N - 12), 2, 2, vivid);
            d.vivid.add(vivid);
        }
        for (int i = 0; i < 26; i++) {
            int x = r.nextInt(N), y = r.nextInt(N);
            px[y * N + x] = pal[r.nextInt(pal.length)];
        }
        d.signed = true;
        d.judged = true;
        d.title = TITLES[r.nextInt(TITLES.length)];
        d.author = PAINTERS[r.nextInt(PAINTERS.length)];
        d.result = Grading.judge(px, d.vivid);
        return d;
    }

    /** A canvas on an easel, half begun (unsigned). */
    static CanvasData sketch(RandomSource r) {
        CanvasData d = new CanvasData();
        int[] pal = palette(r, 3);
        for (int i = 0; i < 3; i++) stroke(d.px, r, pal[i], 10 + r.nextInt(12));
        blob(d.px, r, 10 + r.nextInt(12), 10 + r.nextInt(12), 4, 3, pal[0]);
        return d;
    }

    /** A rough ellipse with a ragged edge. */
    static void blob(int[] px, RandomSource r, int cx, int cy, int rx, int ry, int colour) {
        for (int y = cy - ry - 1; y <= cy + ry + 1; y++) for (int x = cx - rx - 1; x <= cx + rx + 1; x++) {
            if (x < 0 || y < 0 || x >= N || y >= N) continue;
            double dx = (x - cx) / (double) rx, dy = (y - cy) / (double) ry;
            if (dx * dx + dy * dy <= 1.0 + (r.nextFloat() - 0.5) * 0.5) px[y * N + x] = colour;
        }
    }

    /** A thick wandering stroke. */
    static void stroke(int[] px, RandomSource r, int colour, int length) {
        double x = r.nextInt(N), y = r.nextInt(N), a = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < length; i++) {
            for (int oy = 0; oy < 2; oy++) for (int ox = 0; ox < 2; ox++) {
                int ix = (int) x + ox, iy = (int) y + oy;
                if (ix >= 0 && iy >= 0 && ix < N && iy < N) px[iy * N + ix] = colour;
            }
            a += (r.nextDouble() - 0.5) * 0.6;
            x += Math.cos(a);
            y += Math.sin(a);
        }
    }
}
