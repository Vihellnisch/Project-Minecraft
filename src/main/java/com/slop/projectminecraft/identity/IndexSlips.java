package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.network.IndexSlipPayload;
import com.slop.projectminecraft.network.Network;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Prescript Delivered on Paper Slips: the Index Messenger's passive. In a fight a slip comes: a move, and whom to; or one of the odd ones.
 * Kept, Grace (more, on the one it marks) and a boon handed round (The Messenger, tier II); left or broken, Karma, which eats at Blind
 * Faith's shield. Both are the Identity's own, nothing to do with what the Index holds against the player (index/Karma).
 */
public final class IndexSlips {
    private IndexSlips() {}

    /** The first five name a move, and mark somebody; then the odd ones; then the one they write themselves. */
    public static final int VOLITION = 0, WILL = 1, BRAND = 2, BLADE = 3, FAITH = 4, UNSTRUCK = 5, BEHIND = 6, BOW = 7, AWAY = 8, WAIT = 9, AIR = 10, NOBODY = 11, TURN = 12, FORGED = 13;
    public static final String[] KINDS = {"volition", "will", "brand", "blade", "faith", "unstruck", "behind", "bow", "away", "wait", "air", "nobody", "turn", "forged"};
    static final int[] TICKS = {240, 240, 240, 240, 240, 140, 240, 240, 240, 240, 240, 130, 200, 240};
    public static final int GRACE = 9, KARMA = 50, BLOWS = 3, ANSWERS = 3, BIG = 6;
    /** Ticks: before the first of a fight, between them, at the start of one that can't be broken yet, a fight goes on for with nobody hurt. */
    static final int FIRST = 40, BETWEEN = 60, READ = 40, FIGHT = 200;
    static final int BOWED = 10, STILL = 50, FORGE = 15, BOON_T = 160, FADE_AFTER = 2400, FADE = 200;
    /** The Messenger's four. */
    public static final int STRENGTH = 1, PROTECTION = 2, SPEED = 3, HASTE = 4;
    public static final String[] BOONS = {null, "strength", "protection", "speed", "haste"};
    static final double REACH = 14;

    static final class One {
        int grace, karma, kind = -1, last = -1, t, wait = FIRST, count, marks, used = -1, settle = -1, still;
        boolean bowed, guarded;
        float turned, yaw;
        @Nullable LivingEntity mark;
        @Nullable Vec3 at;
        int fought = -100000, boon, boonUntil;
        /** What's landed since it was last looked at: moves by bit, on the marked one, from behind, off the ground, not looking. */
        int hits, onMark;
        boolean behind, air, away;
        /** (Tours: only when told.) */
        boolean held;
    }

    static final Map<UUID, One> ALL = new HashMap<>();

    static One one(Player p) {
        return ALL.computeIfAbsent(p.getUUID(), k -> new One());
    }

    public static int grace(Player p) {
        One o = ALL.get(p.getUUID());
        return o == null ? 0 : o.grace;
    }

    public static int karma(Player p) {
        One o = ALL.get(p.getUUID());
        return o == null ? 0 : o.karma;
    }

    // ------------------------------------------------------------------ what it does for the kit

    /** How much harder a blow of {@code skill}'s is, of 1: Grace, the slip that asks for it, and the boon. */
    static float harder(ServerPlayer p, int skill) {
        One o = one(p);
        return (o.grace >= GRACE ? 0.2f : 0.02f * o.grace) + (asks(o, skill) ? 0.2f : 0) + (o.boon == STRENGTH && IndexKit.now(p) < o.boonUntil ? 0.15f : 0);
    }

    private static boolean asks(One o, int skill) {
        return o.kind >= 0 && o.kind == of(skill) || o.kind == FORGED && of(skill) == VOLITION;
    }

    /** The slip that asks for this move. */
    static int of(int skill) {
        return switch (skill) {
            case IndexKit.S_CUT1, IndexKit.S_CUT2, IndexKit.S_CUT3 -> VOLITION;
            case IndexKit.S_WILL -> WILL;
            case IndexKit.S_BRAND -> BRAND;
            case IndexKit.S_BLADE -> BLADE;
            case IndexKit.S_GUARD, IndexKit.S_ANSWER -> FAITH;
            default -> -1;
        };
    }

    /** What Karma leaves of the shield, of 1. */
    static float shield(ServerPlayer p) {
        return 1 - one(p).karma / (float) KARMA;
    }

    /** What the boon leaves of a cooldown, of 1. */
    static float cooldown(ServerPlayer p) {
        One o = one(p);
        return o.boon == HASTE && IndexKit.now(p) < o.boonUntil ? 0.6f : 1;
    }

    /** Whether they mustn't be turned to who they strike (it says to look away). */
    static boolean looksAway(ServerPlayer p) {
        return one(p).kind == AWAY;
    }

    // ------------------------------------------------------------------ what the kit tells it

    /** A move begins. */
    static void began(ServerPlayer p, int skill) {
        One o = one(p);
        if (o.kind < 0 || of(skill) != o.kind) return;
        o.used = o.t;
        if (skill == IndexKit.S_GUARD) o.guarded = true;
    }

    /** A blow of {@code skill}'s has landed on {@code e}. */
    static void landed(ServerPlayer p, int skill, LivingEntity e, boolean air) {
        One o = one(p);
        if (quarrel(p, e)) o.fought = IndexKit.now(p);
        if (o.kind < 0) return;
        int bit = 1 << Math.max(0, of(skill));
        o.hits |= bit;
        if (e == o.mark) o.onMark |= bit;
        Vec3 d = e.position().subtract(p.position()).multiply(1, 0, 1);
        o.behind |= d.lengthSqr() > 1e-4 && Vec3.directionFromRotation(0, e.yBodyRot).dot(d.normalize()) > 0.5;
        o.air |= air && !p.onGround();
        o.away |= p.getLookAngle().dot(e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize()) < 0.7;
    }

    // ------------------------------------------------------------------ the fight

    /** Somebody to fight, not a cow that's been struck. */
    static boolean quarrel(ServerPlayer p, LivingEntity e) {
        return WildHuntKit.foeOf(p, e) && (e instanceof Enemy || e instanceof Mob m && m.getTarget() == p || e.getLastHurtByMob() == p && e.getMaxHealth() >= 40);
    }

    /** Whoever it could mark for {@code kind}: seen, and near enough for that move. */
    static List<LivingEntity> about(ServerPlayer p, int kind) {
        List<LivingEntity> l = new ArrayList<>();
        boolean far = kind == BRAND || kind == BLADE;
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(REACH), e -> quarrel(p, e))) {
            if (e.isInvulnerable() || e.distanceTo(p) > (far ? REACH : 12) || !far && Math.abs(e.getY() - p.getY()) > 2.6 || !p.hasLineOfSight(e)) continue;
            if (kind == FAITH && (!(e instanceof Mob m) || m.getTarget() != p)) continue;
            l.add(e);
        }
        return l;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        One o = ALL.get(p.getUUID());
        boolean wearing = IndexKit.wearing(p) && p.isAlive() && !p.isSpectator() && !DistortForm.on(p);      // (nobody orders what they turn into)
        if (o == null) {
            if (!wearing) return;
            o = one(p);
        }
        int now = IndexKit.now(p), quiet = now - o.fought;
        if (o.grace > 0 && quiet > FADE_AFTER && (quiet - FADE_AFTER) % FADE == 0) {
            o.grace--;
            IndexKit.sync(p);
        }
        if (!wearing) {
            if (o.kind >= 0) end(p, o, IndexSlipPayload.GONE, 0);
            return;
        }
        if (o.kind >= 0) going(p, o);
        else if (!o.held) {
            if (quiet > FIGHT) o.wait = Math.max(o.wait, FIRST);
            else if (--o.wait <= 0) {
                int k = choose(p, o);
                if (k < 0) o.wait = 20;
                else give(p, k);
            }
        }
        o.hits = o.onMark = 0;
        o.behind = o.air = o.away = false;
    }

    /** One they can keep as things stand: two in three a move, on somebody. -1: nobody's near enough for any. */
    static int choose(ServerPlayer p, One o) {
        IndexKit.State s = IndexKit.state(p);
        int now = IndexKit.now(p);
        RandomSource r = p.getRandom();
        List<LivingEntity> near = about(p, VOLITION);
        List<Integer> moves = new ArrayList<>(), odd = new ArrayList<>();
        if (!near.isEmpty()) moves.add(VOLITION);
        if (!near.isEmpty() && s.ready[IndexKit.CD_WILL] <= now) moves.add(WILL);
        boolean open = s.openUntil - now > 200, far = !about(p, BRAND).isEmpty();
        if (far && open) moves.add(BLADE);
        if (far && s.openUntil <= now && s.ready[IndexKit.CD_BRAND] <= now) moves.add(BRAND);
        if (s.ready[IndexKit.CD_GUARD] <= now && !about(p, FAITH).isEmpty()) moves.add(FAITH);
        if (moves.isEmpty()) return -1;
        odd.add(UNSTRUCK);
        odd.add(WAIT);
        odd.add(NOBODY);
        odd.add(TURN);
        if (!near.isEmpty()) {
            odd.add(BOW);
            odd.add(AWAY);
            if (!p.isInWater()) odd.add(AIR);
            // (somebody whose back can be got at)
            for (LivingEntity e : near)
                if (e instanceof Mob m && m.getTarget() != p || Vec3.directionFromRotation(0, e.yBodyRot).dot(e.position().subtract(p.position()).normalize()) > 0.3) {
                    odd.add(BEHIND);
                    break;
                }
        }
        moves.remove((Integer) o.last);
        odd.remove((Integer) o.last);
        if (moves.isEmpty() || r.nextInt(3) == 0) return odd.get(r.nextInt(odd.size()));
        if (o.grace >= BIG && r.nextInt(10) < 7) for (int k : new int[]{BLADE, BRAND, WILL}) if (moves.contains(k)) return k;
        return moves.get(r.nextInt(moves.size()));
    }

    static void give(ServerPlayer p, int kind) {
        One o = one(p);
        o.kind = o.last = kind;
        o.t = o.count = o.marks = o.still = o.hits = o.onMark = 0;
        o.used = o.settle = -1;
        o.bowed = o.guarded = o.behind = o.air = o.away = false;
        o.turned = 0;
        o.yaw = p.getYRot();
        o.at = null;
        o.mark = kind <= FAITH ? pick(p, kind) : null;
        tell(p, o, IndexSlipPayload.NEW, 0);
        own(p, ModSounds.INDEX_SLIP.get(), 1f, 1f);
    }

    /** As often the nearest as anybody. */
    @Nullable
    private static LivingEntity pick(ServerPlayer p, int kind) {
        List<LivingEntity> l = about(p, kind);
        if (l.isEmpty()) return null;
        if (p.getRandom().nextBoolean()) return l.stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).get();
        return l.get(p.getRandom().nextInt(l.size()));
    }

    /** The one that's open: kept yet, or broken, or past keeping. */
    private static void going(ServerPlayer p, One o) {
        IndexKit.State s = IndexKit.state(p);
        int now = IndexKit.now(p), k = o.kind, doing = of(s.skill);
        o.t++;
        boolean mine = (o.hits & 1 << (k <= FAITH ? k : VOLITION)) != 0, any = o.hits != 0;
        Vec3 went = o.at == null ? Vec3.ZERO : p.position().subtract(o.at);
        o.at = p.position();
        // whoever it marks is dead or gone: somebody else, or nothing to be done about it
        if (k <= FAITH && !mine && o.settle < 0 && (o.mark == null || !o.mark.isAlive() || o.mark.level() != p.level() || o.mark.distanceTo(p) > 24)) {
            o.mark = pick(p, k);
            if (o.mark == null) {
                if (doing != k) {
                    end(p, o, IndexSlipPayload.GONE, 0);
                    return;
                }
            } else tell(p, o, IndexSlipPayload.MORE, 0);
        }
        switch (k) {
            case VOLITION -> {
                if (mine) {
                    o.count++;
                    if ((o.onMark & 1) != 0) o.marks++;
                    if (o.count >= BLOWS) {
                        obey(p, o, o.marks >= BLOWS);
                        return;
                    }
                    tell(p, o, IndexSlipPayload.MORE, 0);
                }
            }
            case WILL, BRAND, BLADE -> {
                if ((o.onMark & 1 << k) != 0) {
                    obey(p, o, true);
                    return;
                }
                // (the letters may have them yet)
                if (mine && o.settle < 0) o.settle = o.t + (k == WILL ? 24 : 2);
                if (o.settle >= 0) {
                    if (o.t >= o.settle) obey(p, o, false);
                    return;
                }
                boolean spent = k == BLADE ? s.openUntil <= now : s.ready[k == WILL ? IndexKit.CD_WILL : IndexKit.CD_BRAND] - now > TICKS[k] - o.t || k == BRAND && s.openUntil > now;
                if (spent && doing != k && (o.used < 0 || o.t - o.used > 36)) {              // it missed, and there's no second one
                    end(p, o, IndexSlipPayload.GONE, 0);
                    return;
                }
            }
            case FAITH -> {
                if ((o.onMark & 1 << FAITH) != 0) {
                    obey(p, o, true);
                    return;
                }
                if (o.guarded && doing != FAITH) {
                    obey(p, o, false);
                    return;
                }
                if (!o.guarded && s.ready[IndexKit.CD_GUARD] - now > TICKS[k] - o.t) {
                    end(p, o, IndexSlipPayload.GONE, 0);
                    return;
                }
            }
            case BEHIND -> {
                if (o.behind) {
                    obey(p, o, false);
                    return;
                }
            }
            case AIR -> {
                if (o.air) {
                    obey(p, o, false);
                    return;
                }
            }
            case AWAY -> {
                if (o.away) {
                    obey(p, o, false);
                    return;
                }
            }
            case BOW -> {
                if (o.bowed && any) {
                    obey(p, o, false);
                    return;
                }
                if (!o.bowed) {
                    o.still = p.isCrouching() ? o.still + 1 : 0;
                    if (o.still >= BOWED) {
                        o.bowed = true;
                        o.count = 1;
                        tell(p, o, IndexSlipPayload.MORE, 0);
                    }
                }
            }
            case WAIT -> {
                o.still = s.skill != IndexKit.S_NONE || went.horizontalDistance() > 0.05 && p.hurtTime == 0 ? 0 : o.still + 1;
                if (o.still >= STILL) {
                    obey(p, o, false);
                    return;
                }
            }
            case NOBODY -> {
                if (any && o.t > READ) {
                    fail(p, o);
                    return;
                }
            }
            case TURN -> {
                o.turned += Mth.wrapDegrees(p.getYRot() - o.yaw);
                o.yaw = p.getYRot();
                if (Math.abs(o.turned) >= 340) {
                    obey(p, o, false);
                    return;
                }
            }
            case FORGED -> {
                if (mine) {
                    obey(p, o, false);
                    return;
                }
            }
            default -> {}
        }
        if (o.t < TICKS[k]) return;
        if (k == UNSTRUCK || k == NOBODY) {
            obey(p, o, false);
            return;
        }
        // begun in time is in time
        if (k <= FAITH && (doing == k || o.used >= 0 && o.t - o.used < 36) && o.t < TICKS[k] + 45) return;
        // and nobody's asked about it once there's no fight
        if (now - o.fought > FIGHT && about(p, VOLITION).isEmpty()) end(p, o, IndexSlipPayload.GONE, 0);
        else fail(p, o);
    }

    private static void obey(ServerPlayer p, One o, boolean onMark) {
        o.grace = Math.min(GRACE, o.grace + (onMark ? 2 : 1));
        o.karma = Math.max(0, o.karma - 5);
        int boon = IndexKit.tier(p) >= 2 ? 1 + p.getRandom().nextInt(4) : 0;
        own(p, ModSounds.INDEX_STAMP.get(), 1f, 1f);
        own(p, ModSounds.INDEX_GRACE.get(), 0.7f, 0.7f + 0.07f * o.grace);
        end(p, o, IndexSlipPayload.OBEYED, boon);
        if (boon > 0) hand(p, o, boon);
        IndexKit.sync(p);
    }

    private static void fail(ServerPlayer p, One o) {
        if (o.grace < GRACE) o.karma = Math.min(KARMA, o.karma + 10);
        own(p, ModSounds.INDEX_BLOT.get(), 1.1f, 1f);
        p.serverLevel().sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 0.15, p.getZ(), 10, 0.4, 0.05, 0.4, 0.01);     // (at their feet: in their eyes it's all they'd see)
        end(p, o, IndexSlipPayload.FAILED, 0);
        IndexKit.sync(p);
    }

    private static void end(ServerPlayer p, One o, byte state, int boon) {
        tell(p, o, state, boon);
        o.kind = -1;
        o.mark = null;
        o.wait = BETWEEN;
    }

    private static void tell(ServerPlayer p, One o, byte state, int boon) {
        Network.sendTo(p, new IndexSlipPayload((byte) o.kind, state, o.mark == null ? -1 : o.mark.getId(), TICKS[o.kind], Math.max(0, TICKS[o.kind] - o.t), (byte) o.count, (byte) boon));
    }

    /** (For their ears only: it's their slip.) */
    private static void own(ServerPlayer p, net.minecraft.sounds.SoundEvent e, float vol, float pitch) {
        p.playNotifySound(e, net.minecraft.sounds.SoundSource.PLAYERS, vol, pitch);
    }

    // ------------------------------------------------------------------ Forge

    /** Sneak + B: this one torn up, and one of their own written in its place. */
    static void forge(ServerPlayer p) {
        One o = one(p);
        String no = o.kind < 0 ? "none" : o.kind == FORGED ? "own" : o.karma + FORGE > KARMA ? "karma" : null;
        if (no != null) {
            IndexKit.say(p, Component.translatable("message.projectminecraft.index_kit.forge." + no).withStyle(ChatFormatting.GRAY));
            return;
        }
        o.karma += FORGE;
        tell(p, o, IndexSlipPayload.GONE, 0);
        give(p, FORGED);
        IndexKit.sound(p, ModSounds.INDEX_TEAR.get(), 1f, 1f);
        p.serverLevel().sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1.2, p.getZ(), 24, 0.3, 0.3, 0.3, 0.02);
        IndexKit.sync(p);
    }

    // ------------------------------------------------------------------ The Messenger

    /** One of the four, to them and every player and pet by them; only ever one at a time. */
    private static void hand(ServerPlayer p, One o, int boon) {
        o.boon = boon;
        o.boonUntil = IndexKit.now(p) + BOON_T;
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(12),
                e -> e.isAlive() && !e.isSpectator() && (e instanceof Player || e instanceof OwnableEntity q && q.getOwnerUUID() != null && !(e instanceof Enemy)))) {
            for (int i = 1; i < BOONS.length; i++) {
                MobEffectInstance had = e.getEffect(effect(i));
                // (ours, by how it's made: a potion's is left alone)
                if (i != boon && had != null && had.isAmbient() && !had.isVisible() && had.getDuration() <= BOON_T) e.removeEffect(effect(i));
            }
            e.addEffect(new MobEffectInstance(effect(boon), BOON_T, boon == SPEED ? 1 : 0, true, false, true));
            p.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT, e.getX(), e.getY(0.6), e.getZ(), 10, 0.3, 0.4, 0.3, 0.1);
        }
        if (boon == HASTE) {
            IndexKit.State s = IndexKit.state(p);
            int now = IndexKit.now(p);
            for (int i = 0; i < s.ready.length; i++) if (s.ready[i] > now) s.ready[i] = now + (int) ((s.ready[i] - now) * 0.6f);
        }
    }

    static Holder<MobEffect> effect(int boon) {
        return switch (boon) {
            case STRENGTH -> MobEffects.DAMAGE_BOOST;
            case PROTECTION -> MobEffects.DAMAGE_RESISTANCE;
            case SPEED -> MobEffects.MOVEMENT_SPEED;
            default -> MobEffects.DIG_SPEED;
        };
    }

    // ------------------------------------------------------------------ what's done to them

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !IndexKit.wearing(p) || !(e.getSource().getEntity() instanceof LivingEntity by) || by == p) return;
        One o = one(p);
        if (by instanceof Player || quarrel(p, by)) o.fought = IndexKit.now(p);
        if (o.kind == UNSTRUCK && o.t > READ && e.getNewDamage() > 0) fail(p, o);
    }

    /** With Grace enough the big moves aren't thrown off. */
    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !IndexKit.wearing(p) || grace(p) < BIG) return;
        int k = of(IndexKit.state(p).skill);
        if (k == WILL || k == BRAND || k == BLADE) e.setCanceled(true);
    }

    /** "Say nothing." */
    @SubscribeEvent
    public static void onChat(ServerChatEvent e) {
        One o = ALL.get(e.getPlayer().getUUID());
        if (o != null && o.kind == WAIT) fail(e.getPlayer(), o);
    }

    // ------------------------------------------------------------------ over

    /** The Identity's off, or they're elsewhere: the slip goes; Grace and Karma stay with it. */
    static void clear(ServerPlayer p) {
        One o = ALL.get(p.getUUID());
        if (o == null) return;
        if (o.kind >= 0) end(p, o, IndexSlipPayload.GONE, 0);
        o.wait = FIRST;
        o.boon = 0;
    }

    /** Broken out of it: no Grace left. */
    static void broken(ServerPlayer p) {
        One o = ALL.get(p.getUUID());
        if (o != null) o.grace = 0;
    }

    // ------------------------------------------------------------------ commands and tours

    public static void set(ServerPlayer p, int grace, int karma) {
        One o = one(p);
        if (grace >= 0) {
            o.grace = Math.min(GRACE, grace);
            o.fought = Math.max(o.fought, IndexKit.now(p) - FIGHT - 1);
        }
        if (karma >= 0) o.karma = Math.min(KARMA, karma);
        IndexKit.sync(p);
    }

    /** That one, now. */
    public static void write(ServerPlayer p, int kind) {
        One o = one(p);
        if (o.kind >= 0) end(p, o, IndexSlipPayload.GONE, 0);
        o.fought = IndexKit.now(p);
        give(p, kind);
    }

    /** (Tours: none come by themselves.) */
    public static void tourHold(ServerPlayer p, boolean held) {
        One o = one(p);
        if (o.kind >= 0) end(p, o, IndexSlipPayload.GONE, 0);
        o.held = held;
    }

    /** (Tours: as if they'd been out of a fight long enough for Grace to be about to go.) */
    public static void tourQuiet(ServerPlayer p) {
        one(p).fought = IndexKit.now(p) - FADE_AFTER - FADE + 5;
    }

    /** What it's at: the slip (-1: none), Grace, Karma, the boon, how long it's been open. */
    public static int[] tourState(ServerPlayer p) {
        One o = one(p);
        return new int[]{o.kind, o.grace, o.karma, IndexKit.now(p) < o.boonUntil ? o.boon : 0, o.t};
    }

    /** (Tours: what it would write now, any of them.) */
    public static int tourChoose(ServerPlayer p) {
        return choose(p, one(p));
    }

    @Nullable
    public static LivingEntity tourMark(ServerPlayer p) {
        return one(p).mark;
    }
}
