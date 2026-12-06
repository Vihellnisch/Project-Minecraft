package com.slop.projectminecraft.abno;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.function.Supplier;

/**
 * What a work console needs to know about the abnormality in its unit: the panel (name, code, risk, attack, portrait), its
 * works and their rates, its Qliphoth rules, the gift for good work, its meltdown, and keeping it in its unit. One per
 * abnormality, picked by the console's {@code abno} string in {@link #get} (Freischütz, Dreaming Current); both sides
 * use it (the screen draws from it, the console runs by it).
 */
public abstract class AbnoProfile {
    /** One work on the panel: the console action it sends, its name, colour and icon (on work_panel.png), base rate, and the
     * observation level that reveals its rate. A base of 0 never succeeds (no observation bonus either). */
    public record Work(byte action, String name, int color, int iconU, int iconV, float base, int reveal) {
    }

    /** The profile for a console's abnormality (unknown ids fall back to Der Freischütz, the first and the default). */
    public static AbnoProfile get(String id) {
        return switch (id == null ? "" : id) {
            case "dreaming" -> com.slop.projectminecraft.abno.dreaming.DreamingProfile.INSTANCE;
            case "onesin" -> com.slop.projectminecraft.abno.onesin.OneSinProfile.INSTANCE;
            case "scorched" -> com.slop.projectminecraft.abno.scorched.ScorchedProfile.INSTANCE;
            case "mountain" -> com.slop.projectminecraft.abno.mountain.MountainProfile.INSTANCE;
            default -> FreischutzProfile.INSTANCE;
        };
    }

    public final String id, name, subtitle, code, risk, attack, attackRange;
    public final int riskColor, attackColor, attackIconU, maxQliphoth;
    public final Work[] works;

    protected AbnoProfile(String id, String name, String subtitle, String code, String risk, int riskColor, String attack, int attackColor,
                          int attackIconU, String attackRange, int maxQliphoth, Work... works) {
        this.id = id;
        this.name = name;
        this.subtitle = subtitle;
        this.code = code;
        this.risk = risk;
        this.riskColor = riskColor;
        this.attack = attack;
        this.attackColor = attackColor;
        this.attackIconU = attackIconU;
        this.attackRange = attackRange;
        this.maxQliphoth = maxQliphoth;
        this.works = works;
    }

    public Work work(byte action) {
        for (Work w : works) if (w.action == action) return w;
        return null;
    }

    /** A work's success rate for one box: its base plus the observation bonus (+5% at levels 2 and 4), at most 95%. */
    public float rate(byte action, int obs) {
        Work w = work(action);
        if (w == null || w.base <= 0) return 0;
        return Math.min(0.95f, w.base + (obs >= 2 ? 0.05f : 0) + (obs >= 4 ? 0.05f : 0));
    }

    /** Good works in a row without its gift after which the next one is sure to bring it. */
    public static final int GIFT_PITY = 15;

    /**
     * A gift roll for a work that could earn it ({@code eligible}: Good, and observed enough): {@code chance}, or for certain
     * once this player has gone {@link #GIFT_PITY} such works without it (counted per player and abnormality, reset by a gift).
     */
    public static boolean giftLuck(ServerPlayer p, String abno, boolean eligible, float chance) {
        if (!eligible) return false;
        // kept in the part of the player's data that survives death
        var root = p.getPersistentData();
        if (!root.contains(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)) root.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, new net.minecraft.nbt.CompoundTag());
        var kept = root.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        String key = "pmGiftDry_" + abno;
        int dry = kept.getInt(key) + 1;
        if (p.getRandom().nextFloat() < chance || dry >= GIFT_PITY) {
            kept.remove(key);
            return true;
        }
        kept.putInt(key, dry);
        return false;
    }

    /** The rate shown to a worker of this XP level (most ignore it; the Mountain goes by it). */
    public float rateFor(byte action, int obs, int xpLevel) {
        return rate(action, obs);
    }

    public boolean hasTalk() {
        return false;
    }

    /** A Suppress button on its console: anything with a counter can be let out on purpose, for its suppression's rewards. */
    public boolean hasSuppress() {
        return maxQliphoth > 0;
    }

    /** The panel's portrait (and how many pixels a block). */
    public abstract Supplier<? extends EntityType<?>> portrait();

    public float portraitScale() {
        return 30;
    }

    /** A hint on hover over a work, or null. */
    public String[] workTooltip(byte action, int obs) {
        return null;
    }

    // ---- the server side

    /** Whether this finished work costs a Qliphoth point (result 0 Bad, 1 Normal, 2 Good; the worker may have left). */
    public abstract boolean lowersQliphoth(int result, ServerPlayer worker);

    /** The counter hit 0. */
    public abstract void meltdown(WorkConsoleBlockEntity console, ServerLevel level);

    /** A work starts: returns a bonus to its success rate (for every box). */
    public float workStart(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action) {
        return 0;
    }

    /** How many boxes this work runs before it ends (15 normally; fewer ends it early). Asked right after {@link #workStart}. */
    public int workBoxes(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action) {
        return WorkConsoleBlockEntity.BOXES;
    }

    /** Whether its works are Confess right now (One Sin while another abnormality is loose): the screen names them so. */
    public boolean confessing(WorkConsoleBlockEntity console, ServerLevel level) {
        return false;
    }

    /** Whether every box of the work under way succeeds (a Confess). */
    public boolean forcesSuccess(WorkConsoleBlockEntity console) {
        return false;
    }

    /** A box just finished (0-based; ok: it went well; the worker may be gone). */
    public void workBox(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int box, boolean ok) {
    }

    /** A work ended (before the Qliphoth check; result 0 Bad, 1 Normal, 2 Good; the worker may be gone). */
    public void workEnd(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action, int result) {
    }

    /** A console reloaded with an event saved mid-way (a breach when the world closed): tidy up after it. */
    public void resumeEvent(WorkConsoleBlockEntity console, ServerLevel level, net.minecraft.nbt.CompoundTag tag) {
    }

    /** A finished work's gift roll (observation level from before the work). */
    public void giftRoll(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int result, int obsBefore) {
    }

    /** Keeps the abnormality in its unit: the one there learns its console, a missing one is put back. */
    public abstract void keepInUnit(WorkConsoleBlockEntity console, ServerLevel level);

    /** Class of the unit's resident (shots and such leave it alone). */
    public abstract Class<? extends Entity> resident();

    /** Whether it sits on its spot in the unit (put back if it's found off it); Der Freischuetz walks about his. */
    public boolean staysPut() {
        return true;
    }
}
