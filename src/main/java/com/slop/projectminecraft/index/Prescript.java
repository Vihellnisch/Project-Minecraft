package com.slop.projectminecraft.index;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * One Prescript: what the slip says, and what it really asks. It knows nothing of the game: {@link PrescriptTracker} tells it what
 * they do ({@link #offer}: an act, what it was done to, how much) and how things stand (facts: "noon", "on:road", "look:up"), and it
 * works out whether that's what was asked. Built by {@link PrescriptGrammar}.
 */
public final class Prescript {
    public enum Kind { PLAIN, MUDDLED, CRYPTIC, UNREADABLE }

    public enum State { OPEN, OBEYED, FAILED }

    /**
     * {@code act} done to {@code target}, {@code n} times (or for so many seconds: {@link #KEEP}; or so many blocks: {@link #WALK}; or
     * at least so much at once: {@link #FALL}), with every one of {@code conds} true as it's done.
     */
    public record Step(String act, String target, int n, List<String> conds) {
        /** How much {@link #progress} finishes it. */
        double goal() {
            return act.equals(KEEP) ? n * 20.0 : act.equals(FALL) ? 1 : n;
        }
    }

    /** Acts that aren't counted one by one: a fact kept true, ground covered, a fall. */
    public static final String KEEP = "keep", WALK = "walk", FALL = "fall", GO = "go";
    /** A condition of a {@link #KEEP}: let it slip and it starts over. */
    public static final String UNBROKEN = "unbroken";

    public final long id;
    public final Kind kind;
    public final String text;
    public final List<Step> steps;
    /** An act or fact that spoils it at once, or "". */
    public final String forbid;
    /** Ticks they have, of play. */
    public final int limit;
    public final int grace;
    public final boolean cruel, forged, atonement;

    public int at, left;
    public double progress;
    public State state = State.OPEN;

    public Prescript(long id, Kind kind, String text, List<Step> steps, String forbid, int limit, int grace, boolean cruel, boolean forged, boolean atonement) {
        this.id = id;
        this.kind = kind;
        this.text = text;
        this.steps = new ArrayList<>(steps);
        this.forbid = forbid;
        this.limit = left = limit;
        this.grace = grace;
        this.cruel = cruel;
        this.forged = forged;
        this.atonement = atonement;
    }

    public boolean open() {
        return state == State.OPEN;
    }

    public Step step() {
        return at < steps.size() ? steps.get(at) : null;
    }

    /** They did {@code act} to something that is all of {@code tags}, {@code amount} of it, as things stood ({@code facts}). True if it counted. */
    public boolean offer(String act, Set<String> tags, double amount, Set<String> facts) {
        if (!open()) return false;
        if (act.equals(forbid)) {
            state = State.FAILED;
            return false;
        }
        Step s = step();
        if (s == null || !s.act.equals(act) || !s.target.equals("any") && !tags.contains(s.target) || !holds(s, facts)) return false;
        if (act.equals(FALL) && amount < s.n) return false;
        progress += act.equals(WALK) ? amount : 1;
        settle();
        return true;
    }

    /** A tick of their time goes by. */
    public void tick(Set<String> facts) {
        if (!open()) return;
        if (!forbid.isEmpty() && facts.contains(forbid)) {
            state = State.FAILED;
            return;
        }
        Step s = step();
        if (s != null && s.act.equals(GO) && facts.contains(s.target) && holds(s, facts)) {
            progress = s.goal();
            settle();
        } else if (s != null && s.act.equals(KEEP)) {
            if ((s.target.equals("any") || facts.contains(s.target)) && holds(s, facts)) progress++;
            else progress = s.conds.contains(UNBROKEN) ? 0 : Math.max(0, progress - 0.5);
            settle();
        }
        if (open() && --left <= 0) state = State.FAILED;
    }

    static boolean holds(Step s, Set<String> facts) {
        for (String c : s.conds) if (!c.equals(UNBROKEN) && !facts.contains(c)) return false;
        return true;
    }

    private void settle() {
        Step s = step();
        if (s == null || progress < s.goal()) return;
        at++;
        progress = 0;
        if (at >= steps.size()) state = State.OBEYED;
    }
}
