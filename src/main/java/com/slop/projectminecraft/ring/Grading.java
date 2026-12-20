package com.slop.projectminecraft.ring;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * How the Students judge a canvas (32 x 32): out of 100,
 * <ul>
 * <li>coverage, up to 30: full marks at 40% of the canvas painted;</li>
 * <li>colours, up to 20: how many different bloods (close shades count once) make a patch of 6+ pixels somewhere;</li>
 * <li>structure, up to 35: shapes beat scribbles. Neighbouring pixels that agree, and real regions of colour, score; lone specks
 * cost;</li>
 * <li>rare blood, up to 15: a vivid blood (bosses, wardens, people) used on at least 20 pixels.</li>
 * </ul>
 * A copy of a piece already judged in this world is an F. Grades: F under 35, D, C-, C, C+, B-, B, B+ (72), A- (78), A, A+ (92).
 */
public final class Grading {
    private Grading() {}

    public static final int N = 32, PIXELS = N * N;
    public static final String[] GRADES = {"F", "D", "C-", "C", "C+", "B-", "B", "B+", "A-", "A", "A+"};
    static final int[] AT = {0, 35, 45, 50, 55, 60, 66, 72, 78, 85, 92};
    public static final int B_PLUS = 7, A_MINUS = 8;

    /** The four parts and the grade (an index into {@link #GRADES}); plagiarised marks a copy. */
    public record Result(int coverage, int colours, int structure, int rare, boolean plagiarised) {
        public int total() {
            return plagiarised ? 0 : coverage + colours + structure + rare;
        }

        public int grade() {
            int t = total(), g = 0;
            for (int i = 0; i < AT.length; i++) if (t >= AT[i]) g = i;
            return g;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("cov", coverage);
            t.putInt("col", colours);
            t.putInt("str", structure);
            t.putInt("rare", rare);
            t.putBoolean("copy", plagiarised);
            return t;
        }

        public static Result load(CompoundTag t) {
            return new Result(t.getInt("cov"), t.getInt("col"), t.getInt("str"), t.getInt("rare"), t.getBoolean("copy"));
        }
    }

    public static ChatFormatting colour(int grade) {
        return grade >= A_MINUS ? ChatFormatting.GOLD : grade >= B_PLUS ? ChatFormatting.GREEN : grade >= 4 ? ChatFormatting.YELLOW
                : grade >= 1 ? ChatFormatting.RED : ChatFormatting.DARK_RED;
    }

    /** Judges pixels (0 = bare linen, else 0xRRGGBB); vivid holds the vivid colours on it. */
    public static Result judge(int[] px, Set<Integer> vivid) {
        int painted = 0;
        for (int c : px) if (c != 0) painted++;
        int coverage = (int) Math.round(30 * Math.min(1.0, painted / (PIXELS * 0.40)));

        // colours: close shades merged
        List<Integer> shades = new ArrayList<>();
        int[] shadeOf = new int[PIXELS];
        java.util.Map<Integer, Integer> seen = new java.util.HashMap<>();
        for (int i = 0; i < PIXELS; i++) {
            int c = px[i];
            if (c == 0) {
                shadeOf[i] = -1;
                continue;
            }
            Integer s = seen.get(c);
            if (s == null) {
                s = -1;
                for (int k = 0; k < shades.size(); k++) if (Blood.dist(shades.get(k), c) < 28) s = k;
                if (s < 0) {
                    shades.add(c);
                    s = shades.size() - 1;
                }
                seen.put(c, s);
            }
            shadeOf[i] = s;
        }

        // structure: agreeing neighbours, regions of 8+ pixels, specks under 3
        int same = 0, pairs = 0;
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                int i = y * N + x;
                if (shadeOf[i] < 0) continue;
                if (x + 1 < N && shadeOf[i + 1] >= 0) {
                    pairs++;
                    if (shadeOf[i + 1] == shadeOf[i]) same++;
                } else if (x + 1 < N) pairs++;
                if (y + 1 < N && shadeOf[i + N] >= 0) {
                    pairs++;
                    if (shadeOf[i + N] == shadeOf[i]) same++;
                } else if (y + 1 < N) pairs++;
            }
        double agree = pairs == 0 ? 0 : (double) same / pairs;
        int regions = 0, specks = 0;
        Set<Integer> shaped = new HashSet<>();
        boolean[] done = new boolean[PIXELS];
        int[] stack = new int[PIXELS];
        for (int i = 0; i < PIXELS; i++) {
            if (done[i] || shadeOf[i] < 0) continue;
            int sp = 0, size = 0, s = shadeOf[i];
            stack[sp++] = i;
            done[i] = true;
            while (sp > 0) {
                int j = stack[--sp];
                size++;
                int x = j % N, y = j / N;
                int[] nb = {x > 0 ? j - 1 : -1, x < N - 1 ? j + 1 : -1, y > 0 ? j - N : -1, y < N - 1 ? j + N : -1};
                for (int k : nb)
                    if (k >= 0 && !done[k] && shadeOf[k] == s) {
                        done[k] = true;
                        stack[sp++] = k;
                    }
            }
            if (size >= 6) shaped.add(s);
            if (size >= 8) regions++;
            else if (size < 3) specks++;
        }
        // a blood only counts as a colour once it makes a patch of 6+ pixels somewhere (noise doesn't)
        int[] colourMarks = {0, 0, 8, 13, 17, 20};
        int colours = colourMarks[Math.min(5, shaped.size())];
        double structure = 20 * clamp((agree - 0.35) / 0.5) + 15 * Math.min(1.0, regions / 6.0) - Math.min(10, specks * 0.5);
        if (painted < 40) structure = Math.min(structure, painted / 4.0);

        // rare blood
        int rare = 0;
        for (int v : vivid) {
            int n = 0;
            for (int c : px) if (c == v) n++;
            if (n >= 20) rare += rare == 0 ? 10 : 5;
        }
        return new Result(coverage, colours, (int) Math.round(Math.max(0, structure)), Math.min(15, rare), false);
    }

    static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    public static long hash(int[] px) {
        long h = 1125899906842597L;
        for (int c : px) h = 31 * h + c;
        return h;
    }

    /** Every piece judged in this world, by its hash, so a copy is caught. */
    public static final class Judged extends SavedData {
        final Set<Long> hashes = new HashSet<>();

        public static Judged get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Judged::new, Judged::load, null), "projectminecraft_ring_judged");
        }

        static Judged load(CompoundTag t, HolderLookup.Provider p) {
            Judged j = new Judged();
            for (long h : t.getLongArray("h")) j.hashes.add(h);
            return j;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
            t.put("h", new LongArrayTag(hashes.stream().mapToLong(Long::longValue).toArray()));
            return t;
        }

        /** True if it's new (and now remembered), false if it's a copy. */
        public boolean remember(long h) {
            boolean fresh = hashes.add(h);
            if (fresh) setDirty();
            return fresh;
        }
    }
}
