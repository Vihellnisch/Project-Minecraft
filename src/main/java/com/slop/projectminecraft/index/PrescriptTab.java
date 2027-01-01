package com.slop.projectminecraft.index;

import com.slop.projectminecraft.boss.BossFight;
import com.slop.projectminecraft.index.Prescript.Kind;
import com.slop.projectminecraft.index.Prescript.Step;
import com.slop.projectminecraft.index.PrescriptTracker.Live;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Keeps the tab at the edge of their screen up to date: where they are with the Prescript they've read, in its own words. */
final class PrescriptTab {
    private PrescriptTab() {}

    static void show(ServerPlayer p, Live l) {
        if (l.open != null && !l.open.open()) return;                                         // (it's about to be settled: over)
        IndexNet.Track t = l.open == null || !l.read || BossFight.in(p) ? null : of(l);
        if (t == null ? l.tab == null : t.equals(l.tab)) return;
        send(p, l, t == null ? gone(l.tab, IndexNet.Track.GONE) : t);
        l.tab = t;
    }

    /** It's done with, one way or the other. */
    static void over(ServerPlayer p, Live l, int state) {
        if (l.tab != null) send(p, l, gone(l.tab, state));
        l.tab = null;
    }

    private static void send(ServerPlayer p, Live l, IndexNet.Track t) {
        PacketDistributor.sendToPlayer(p, t);
    }

    private static IndexNet.Track gone(IndexNet.Track t, int state) {
        return new IndexNet.Track(state, t.steps(), state == IndexNet.Track.OBEYED ? t.steps().size() : t.at(), t.have(), t.goal(), t.unit(), t.left(), t.limit(), t.ban(), List.of(), false);
    }

    static IndexNet.Track of(Live l) {
        Prescript q = l.open;
        Step s = q.step();
        int unit = s == null ? 0 : s.act().equals(Prescript.KEEP) ? IndexNet.Track.SECONDS : s.act().equals(Prescript.WALK) ? IndexNet.Track.BLOCKS : IndexNet.Track.TIMES;
        int goal = s == null || s.goal() <= 1 ? 0 : s.n(), have = (int) (unit == IndexNet.Track.SECONDS ? q.progress / 20 : q.progress);
        // (one from before the steps' own words were kept: what it plainly says, unless that would give it away)
        List<String> says = q.says.size() == q.steps.size() ? PrescriptHints.steps(q) : q.steps.stream().map(x -> q.kind == Kind.PLAIN ? PrescriptGrammar.plain(q, x) : "...").toList();
        return new IndexNet.Track(IndexNet.Track.OPEN, says, q.at, have, goal, unit, (q.left + 19) / 20 * 20, q.limit, PrescriptGrammar.ban(q), PrescriptHints.of(q, l.facts), PrescriptHints.plainly(q));
    }
}
