package com.slop.projectminecraft.index;

import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;

/** The tour's check that a night's sleep halves the wait for the next Prescript, and that the vault, come back to, has one of everybody. */
public final class WeaverScenes {
    private WeaverScenes() {}

    /** Ticks away before each time back. */
    private static final int[] AWAY = {40, 20, 70, 130, 300, 400};
    private static final int STAY = 90, FROM = 330;
    public static final int LENGTH = FROM + java.util.Arrays.stream(AWAY).sum() + AWAY.length * STAY + 20;
    private static int had;

    private static int next(ServerPlayer p) {
        return IndexData.data(p).getInt("next");
    }

    private static void bedtime(ServerPlayer p, int wait) {
        PrescriptTrial.bed(p);
        p.serverLevel().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, p.server);
        p.serverLevel().setDayTime(13500);
        IndexData.edit(p, t -> {
            t.putBoolean("joined", true);
            t.putBoolean("given", true);
            t.putInt("next", wait);
        });
    }

    public static void weaver(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.gamma().set(1.0);
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            // how many obeyed it takes to nine Grace, with what's really handed out
            Random r = new Random(7);
            var ctx = Reading.ctx(p);
            int runs = 300, total = 0, five = 0;
            for (int i = 0; i < runs; i++) {
                int g = 0, n = 0;
                while (g < IndexData.MOST_GRACE) {
                    g += PrescriptGrammar.write(r, ctx).grace;
                    n++;
                }
                total += n;
                if (n <= 5) five++;
            }
            IndexScenes.log("nine Grace takes " + total / (double) runs + " obeyed on average; five or fewer in " + five + " of " + runs);
        });
        // a night slept through; then one they only lay down in
        if (w == 10) IndexScenes.on(server, p -> bedtime(p, 12000));
        if (w == 40) PrescriptTrial.useOn(mc, 2, 0, 2, Direction.UP);
        if (w == 60) IndexScenes.on(server, p -> {
            IndexScenes.check("asleep", p.isSleeping());
            had = next(p);
        });
        if (w == 190) IndexScenes.on(server, p -> IndexScenes.check("slept till morning: the wait's " + had / 20 + " s before, " + next(p) / 20 + " s now", !p.isSleeping() && next(p) > 5000 && next(p) <= 6000));
        if (w == 192) IndexScenes.on(server, p -> {
            // (slept with one still open: it's the wait after that one that's shorter)
            var l = PrescriptTracker.live(p);
            int most = 0;
            for (int i = 0; i < 40; i++) {
                Members.give(p, l, new Prescript(50 + i, Prescript.Kind.PLAIN, "Leap.", java.util.List.of(IndexScenes.easy()), "", 2000, 1, false, false, false), "hand", null);
                Members.slept(p, l);
                l.open.state = Prescript.State.OBEYED;
                Members.settle(p, l);
                most = Math.max(most, next(p));
            }
            int mean = com.slop.projectminecraft.Config.PRESCRIPT_MINUTES.get() * 1200;
            IndexScenes.check("slept with one open: the wait after it " + most / 20 + " s at most", most <= mean * 0.67 && !IndexData.data(p).getBoolean("slept"));
            IndexScenes.none(p);
            bedtime(p, 12000);
        });
        if (w == 220) PrescriptTrial.useOn(mc, 2, 0, 2, Direction.UP);
        if (w == 250) IndexScenes.on(server, p -> {
            IndexScenes.check("asleep again", p.isSleeping());
            p.stopSleepInBed(false, true);
        });
        if (w == 270) IndexScenes.on(server, p -> IndexScenes.check("got up again at once: " + next(p) / 20 + " s", !p.isSleeping() && next(p) > 11000));
        if (w == 300) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            IndexScenes.none(p);
            IndexData.edit(p, t -> {
                t.putBoolean("yan_beaten", true);
                t.putInt("next", 1 << 20);
            });
        });
        int at = FROM;
        for (int i = 0; i < AWAY.length; i++) {
            final int k = i;
            at += AWAY[i];
            if (w == at) IndexScenes.on(server, p -> Loom.enter(p, p.getUUID(), p.position()));
            if (w > at && w < at + STAY && (w - at) % 29 == 0) IndexScenes.on(server, p -> {
                var box = LoomBuild.box(Loom.slotAt(p.getX()));
                int m = p.serverLevel().getEntitiesOfClass(Moirai.class, box).size(), l = p.serverLevel().getEntitiesOfClass(LoomWorks.class, box).size();
                IndexScenes.check("visit " + k + " (after " + AWAY[k] + " ticks away), " + (w - since(k)) + " ticks in: Moirai x" + m + ", loom x" + l, m <= 1 && l <= 1 && (w - since(k) < 40 || m == 1 && l == 1));      // (they may take a second or two to be there)
            });
            at += STAY;
            if (w == at) IndexScenes.on(server, Loom::leave);
        }
    }

    private static int since(int visit) {
        int at = FROM;
        for (int i = 0; i <= visit; i++) at += AWAY[i] + (i < visit ? STAY : 0);
        return at;
    }
}
