package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.middle.Ricardo;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.network.ThumbKitPayload;
import com.slop.projectminecraft.thumb.ThumbEffects;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Thumb East Capo IIII's kit (1.5): the Tiantui Star's Blade, Lei Heng's dadao, and his moves played at the player's speed
 * (his own keyframes, LeiHengAnim; ThumbKitClient). After the ID in Limbus (World of the Thumb):
 * <ul>
 * <li>Swing: Double Slash - Blast (a cut, then a Blast sweep); swing again as it ends for Triple Slash - Blast (a sweep, a spinning
 * cut, a dash past them with the Blast).</li>
 * <li>Right-click: Triple Slash - Blast on its own, leapt into from up to 9 blocks off.</li>
 * <li>Sneak + right-click (tier III): Tanglecleaver, three coins (two Blast dashes through them, a leap and a slam); with Savage
 * rounds loaded it's Savage Tigerslayer's Perfected Flurry of Blades instead (a cutscene on one foe: dashes, spins, a burning slam).</li>
 * <li>B: "I'm Burning Up.", a counter guard (harder still at 0 rounds), then a reload.</li>
 * </ul>
 * Chachihu: 12 Tigermark Rounds; Blasts spend them and Burn. Empty, the next move reloads first (1.5 s, hinge open). Once a fight
 * (the first reload, the first guard, or knocked under a third of your health) it's 8 Savage rounds as well (spent first), with Tiantui
 * Star (Strength, and a Tremor more a hit), and the fedora goes up in flames. Spending the last Savage round hits hardest, then you Overheat.
 * Tiantui Star's Blade: hits that spend a round +10%, a Savage round +30% and more Burn. Tier II, Savage Tiger's Lunge: up to
 * +15% for the speed you hit at. Your Thumb badge's rank counts (ThumbGear: it's a Thumb weapon), and the suit's resistance.
 */
public final class ThumbKit {
    private ThumbKit() {}

    public static final byte S_NONE = 0, S_DOUBLE = 1, S_TRIPLE = 2, S_LEAP = 3, S_TANGLE = 4, S_FLURRY = 5, S_GUARD = 6, S_COUNTER = 7, S_RELOAD = 8;
    /** Flags to clients: the fedora's burnt off; Overheated. */
    public static final byte F_HATLESS = 1, F_HOT = 2;
    /** Each move's speed against Lei Heng's own keys (client and server both): a key at k lands {@code k / speed} ticks in. */
    public static final float SP_DOUBLE = 1.6f, SP_TRIPLE = 1.6f, SP_LEAP = 1.25f, SP_TANGLE = 1.35f, SP_FLURRY = 1.35f, SP_GUARD = 1f, SP_COUNTER = 1.2f,
            SP_RELOAD = 1f;
    /** The moves' keys and lengths in Lei Heng's ticks (LeiHengAnim; LeiHeng's *_T). */
    public static final int[] DOUBLE_HITS = {12, 21}, TRIPLE_HITS = {7, 15, 26};
    public static final int DOUBLE_K = 30, TRIPLE_K = 34, LEAP_K = 11, GUARD_T = 30,
            COUNTER_K = 14, CT_HIT = 4, RELOAD_K = 30, RL_FED = 22;
    /** Tanglecleaver's three coins (S3, Meursault_LeiHeng_S3), in Lei Heng's keys: the crouch and the Blast through them (1), turned, aimed
     *  over the shoulder and the Blast back through (2), crouched again, gone in smoke, the leap and the slam (3). */
    public static final int TANGLE_K = 74, TG_GO = 24, TG_HIT = 27, TG_TURN = 32, TG_GO2 = 40, TG_HIT2 = 42, TG_TURN2 = 46, TG_LEAP = 52,
            TG_APEX = 57, TG_SLAM = 59, TG_HIT3 = 61;
    public static final int ROUNDS = 12, SAVAGE = 8;
    /** Tanglecleaver's slam: its Tremor Bursts' share. */
    static final float BURST_SCALE = 0.5f;
    /** Cooldown slots. */
    static final int CD_TRIPLE = 0, CD_TANGLE = 1, CD_FLURRY = 2, CD_GUARD = 3;
    /** A fight ends 30 s after the last blow either way (then the next Savage reload's ready again). */
    static final int FIGHT_GAP = 600, OVERHEAT_T = 60;
    static final double TANGLE_R = 6.5;
    static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0f, 0.78f, 0.25f), 1.6f),
            EMBER = new DustParticleOptions(new Vector3f(1.0f, 0.35f, 0.1f), 1.3f);

    static final class State {
        byte skill;
        int t, comboAt = -99, lastFight = -9999, hotUntil = -99;
        final int[] ready = new int[4];
        /** A swing pressed late in Double Slash: Triple Slash follows. */
        boolean chain;
        /** The Savage reload's been had this fight; one's owed (knocked low, the first guard). */
        boolean savageUsed, savageOwed;
        /** In the guard: struck (the counter's coming); at 0 rounds when it began. */
        boolean countered, empty;
        @Nullable LivingEntity target;
        @Nullable Vec3 dir;
        /** (Tanglecleaver: where you'll land, and how fast you fly there.) */
        @Nullable Vec3 land;
        double speed;
        final Set<UUID> hit = new HashSet<>();
        /** (The Flurry's cutscene, while it runs.) */
        @Nullable ThumbFlurry flurry;
    }

    static final Map<UUID, State> STATES = new HashMap<>();

    public static void clearStatics() {
        STATES.clear();
    }

    static State state(Player p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    static int now(ServerPlayer p) {
        return p.server.getTickCount();
    }

    public static boolean wearing(Player p) {
        return Identity.active(p) == Identity.THUMB;
    }

    public static int tier(Player p) {
        return Identity.tier(p, Identity.THUMB);
    }

    // ------------------------------------------------------------------ rounds

    public static int rounds(Player p) {
        return Identity.data(p).getInt("t_rounds");
    }

    public static int savage(Player p) {
        return Identity.data(p).getInt("t_savage");
    }

    public static boolean hatless(Player p) {
        return Identity.data(p).getBoolean("t_hatless");
    }

    static void setRounds(ServerPlayer p, int rounds, int savage) {
        CompoundTag t = Identity.data(p).copy();
        t.putInt("t_rounds", Mth.clamp(rounds, 0, ROUNDS));
        t.putInt("t_savage", Mth.clamp(savage, 0, SAVAGE));
        Identity.save(p, t);
        sync(p);
    }

    /** Put on: a full cylinder, no Savage rounds, the fedora on. */
    static void begin(ServerPlayer p) {
        CompoundTag t = Identity.data(p).copy();
        t.putInt("t_rounds", ROUNDS);
        t.putInt("t_savage", 0);
        t.putBoolean("t_hatless", false);
        Identity.save(p, t);
        State s = state(p);
        s.savageUsed = s.savageOwed = false;
        s.hotUntil = -99;
    }

    /** What a Blast spends: {@code n} rounds, the Savage ones first. Returns {all spent, Savage spent, the last Savage one went}. */
    static int[] spend(ServerPlayer p, int n) {
        int sv = savage(p), r = rounds(p);
        int fromSavage = Math.min(n, sv), fromRounds = Math.min(n - fromSavage, r);
        if (fromSavage + fromRounds == 0) return new int[]{0, 0, 0};
        boolean last = sv > 0 && sv - fromSavage == 0;
        setRounds(p, r - fromRounds, sv - fromSavage);
        if (last) overheat(p);
        return new int[]{fromSavage + fromRounds, fromSavage, last ? 1 : 0};
    }

    /** The last Savage round's gone: the blade smokes and drags (Slowness, no Tanglecleaver or Flurry) for 3 s. */
    static void overheat(ServerPlayer p) {
        State s = state(p);
        s.hotUntil = now(p) + OVERHEAT_T;
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, OVERHEAT_T, 1, false, false));
        sound(p, ModSounds.THUMB_HISS.get(), 1.2f, 1f);
        p.displayClientMessage(Component.translatable("message.projectminecraft.thumb_kit.overheat").withStyle(ChatFormatting.GOLD), true);
    }

    static boolean hot(ServerPlayer p) {
        return now(p) < state(p).hotUntil;
    }

    // ------------------------------------------------------------------ telling clients

    static byte flags(Player p, @Nullable State s) {
        int f = hatless(p) ? F_HATLESS : 0;
        if (s != null && p instanceof ServerPlayer sp && now(sp) < s.hotUntil) f |= F_HOT;
        return (byte) f;
    }

    public static void sync(ServerPlayer p) {
        State s = state(p);
        int now = now(p);
        Network.sendTo(p, new ThumbKitPayload(p.getId(), s.skill, (byte) rounds(p), (byte) savage(p), (byte) tier(p), flags(p, s),
                Math.max(0, s.ready[CD_TRIPLE] - now), Math.max(0, s.ready[CD_TANGLE] - now), Math.max(0, s.ready[CD_FLURRY] - now),
                Math.max(0, s.ready[CD_GUARD] - now)));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(p, lookOf(p));
    }

    public static ThumbKitPayload lookOf(Player p) {
        State s = STATES.get(p.getUUID());
        return new ThumbKitPayload(p.getId(), s == null ? S_NONE : s.skill, (byte) rounds(p), (byte) savage(p), (byte) tier(p), flags(p, s), 0, 0, 0, 0);
    }

    // ------------------------------------------------------------------ the controls

    static boolean ready(ServerPlayer p) {
        return wearing(p) && p.isAlive() && !p.isSpectator() && Identity.bound(p.getMainHandItem());
    }

    /** Out of rounds (Savage ones too): the move waits, the blade's reloaded first. True if it's reloading now. */
    static boolean reloadFirst(ServerPlayer p, State s) {
        if (rounds(p) > 0 || savage(p) > 0) return false;
        start(p, s, S_RELOAD);
        return true;
    }

    /** The swing: Double Slash - Blast; once more as its Blast lands (or just after) and it's Triple Slash - Blast. */
    public static void swing(ServerPlayer p) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill == S_GUARD) endGuard(p, s);
        if (s.skill == S_DOUBLE && s.t >= beat(DOUBLE_HITS[1], SP_DOUBLE) - 2) {
            s.chain = true;
            return;
        }
        if (s.skill != S_NONE || reloadFirst(p, s)) return;
        start(p, s, now(p) - s.comboAt <= 8 ? S_TRIPLE : S_DOUBLE);
    }

    /** Right-click: Triple Slash - Blast, leapt into; sneaking (tier III): Tanglecleaver, or the Flurry with Savage rounds in. */
    public static void use(ServerPlayer p, boolean sneaking) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill == S_GUARD) endGuard(p, s);
        if (s.skill != S_NONE) return;
        int now = now(p);
        if (!sneaking) {
            if (now < s.ready[CD_TRIPLE]) deny(p, s.ready[CD_TRIPLE] - now);
            else if (!reloadFirst(p, s)) {
                s.ready[CD_TRIPLE] = now + 100;
                start(p, s, S_LEAP);
            }
        } else if (tier(p) < 3) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.thumb_kit.locked").withStyle(ChatFormatting.GRAY), true);
        } else if (hot(p)) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.thumb_kit.hot").withStyle(ChatFormatting.GOLD), true);
        } else if (savage(p) > 0) {
            LivingEntity on = now < s.ready[CD_FLURRY] ? null : MiddleKit.nearest(p, 12);
            if (now < s.ready[CD_FLURRY]) deny(p, s.ready[CD_FLURRY] - now);
            else if (on == null)
                p.displayClientMessage(Component.translatable("message.projectminecraft.thumb_kit.flurry_none").withStyle(ChatFormatting.GRAY), true);
            else {
                s.ready[CD_FLURRY] = now + 400;
                start(p, s, S_FLURRY);
                s.target = on;
                s.flurry = ThumbFlurry.begin(p, on);
                com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "thumb/flurry");
            }
        } else if (now < s.ready[CD_TANGLE]) deny(p, s.ready[CD_TANGLE] - now);
        else if (!reloadFirst(p, s)) {
            s.ready[CD_TANGLE] = now + 240;
            start(p, s, S_TANGLE);
        }
    }

    /** B: "I'm Burning Up.", the counter guard. */
    public static void guard(ServerPlayer p) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill != S_NONE && s.skill != S_DOUBLE) return;
        int now = now(p);
        if (now < s.ready[CD_GUARD]) {
            deny(p, s.ready[CD_GUARD] - now);
            return;
        }
        s.ready[CD_GUARD] = now + 140;
        s.countered = false;
        s.empty = rounds(p) + savage(p) == 0;
        fight(p, s);
        // the first guard of a fight is the Savage reload's cue (once the guard's done)
        if (!s.savageUsed) s.savageOwed = true;
        start(p, s, S_GUARD);
        sound(p, ModSounds.THUMB_PARRY.get(), 1.2f, 0.9f);
    }

    static void deny(ServerPlayer p, int ticks) {
        p.displayClientMessage(Component.translatable("message.projectminecraft.middle_kit.cooldown", (ticks + 19) / 20).withStyle(ChatFormatting.GRAY), true);
    }

    static void start(ServerPlayer p, State s, byte skill) {
        s.skill = skill;
        s.t = 0;
        s.hit.clear();
        s.chain = false;
        if (skill != S_COUNTER) s.target = null;
        sync(p);
    }

    /** A move's over: a chained Triple Slash, a reload owed (empty, or the Savage one), or nothing. */
    static void finish(ServerPlayer p, State s) {
        byte was = s.skill;
        boolean chain = s.chain && was == S_DOUBLE;
        if (was == S_DOUBLE) s.comboAt = now(p);
        if (was == S_TRIPLE) s.comboAt = -99;
        s.skill = S_NONE;
        s.t = 0;
        s.chain = false;
        s.target = null;
        if (was != S_RELOAD && (s.savageOwed || (was == S_GUARD || was == S_COUNTER) && rounds(p) < ROUNDS)) {
            start(p, s, S_RELOAD);
            return;
        }
        if (chain && !reloadFirst(p, s)) {
            start(p, s, S_TRIPLE);
            return;
        }
        sync(p);
    }

    static void endGuard(ServerPlayer p, State s) {
        if (s.skill == S_GUARD) finish(p, s);
    }

    /** Changed back, died, logged out, a portal: nothing left going. */
    static void reset(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        s.skill = S_NONE;
        s.t = 0;
        s.chain = false;
        s.target = null;
        s.savageOwed = false;
        if (s.flurry != null) {
            ThumbFlurry fl = s.flurry;
            s.flurry = null;
            fl.end(p, p.isAlive());
        }
        sync(p);
    }

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) reset(p);
    }

    // ------------------------------------------------------------------ the moves

    /** Where a key of Lei Heng's lands in the player's ticks. */
    static int beat(int key, float speed) {
        return Math.round(key / speed);
    }

    static boolean at(State s, int key, float speed) {
        return s.t == beat(key, speed);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        int now = now(p);
        if (s.skill == S_NONE) {
            if (wearing(p) && s.hotUntil > 0 && now == s.hotUntil) sync(p);
            if (wearing(p) && now % 4 == 0 && now < s.hotUntil) smoke(p);
            if (wearing(p) && s.savageOwed && p.isAlive()) start(p, s, S_RELOAD);
            return;
        }
        if (!wearing(p) || !p.isAlive() || p.isSpectator()) {
            reset(p);
            return;
        }
        s.t++;
        if (s.target != null && (!s.target.isAlive() || s.target.level() != p.level())) s.target = null;
        p.resetFallDistance();
        ServerLevel sl = p.serverLevel();
        switch (s.skill) {
            case S_DOUBLE -> slashes(p, s, sl, DOUBLE_HITS, SP_DOUBLE, DOUBLE_K, new float[]{5, 7});
            case S_TRIPLE -> slashes(p, s, sl, TRIPLE_HITS, SP_TRIPLE, TRIPLE_K, new float[]{4, 5, 8});
            case S_LEAP -> leap(p, s, sl);
            case S_TANGLE -> tangle(p, s, sl);
            case S_FLURRY -> flurry(p, s, sl);
            case S_GUARD -> {
                if (s.t % 4 == 0) sl.sendParticles(s.empty ? EMBER : GOLD, p.getX(), p.getY() + 1.1, p.getZ(), 3, 0.35, 0.4, 0.35, 0);
                if (s.t >= GUARD_T) finish(p, s);
            }
            case S_COUNTER -> counter(p, s, sl);
            case S_RELOAD -> reload(p, s, sl);
            default -> finish(p, s);
        }
    }

    /** Double / Triple Slash - Blast: a step in each cut; the last one's the Blast (a round spent, Burn). */
    static void slashes(ServerPlayer p, State s, ServerLevel sl, int[] hits, float sp, int len, float[] dmg) {
        for (int i = 0; i < hits.length; i++) {
            boolean last = i == hits.length - 1;
            if (s.t == Math.max(1, beat(hits[i], sp) - 2)) {
                boolean launch = last || (i == 0 && hits.length == 3);
                if (launch) vent(sl, p, Vec3.directionFromRotation(0, p.getYRot()), last ? 0.8f : 0.5f);
                MiddleKit.rush(p, launch ? 6 : 4);
                sound(p, ModSounds.THUMB_CUT.get(), 1.0f, last ? 0.9f : 1f + 0.06f * i);
            }
            if (!at(s, hits[i], sp)) continue;
            Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
            int[] spent = last ? spend(p, 1) : new int[3];
            if (spent[0] > 0) blast(sl, p.position().add(0, 1.2, 0).add(f.scale(2)), spent[1] > 0 ? 1.2f : 1f);
            Network.sendNear(sl, p.position(), 64, FxPayload.at(FxPayload.MIDDLE_ARC, p.position().add(0, 1.2, 0).add(f.scale(1.3))).to(f));
            double r = spent[2] > 0 ? 4.8 : 3.8;
            for (LivingEntity e : MiddleKit.victims(p, p.position(), r, spent[2] > 0 ? -0.3 : 0.15))
                if (strike(p, e, dmg[i], spent, last ? 0.8 : 0.3, last ? 0.25 : 0.05)) {
                    cutFx(sl, e, spent[0] > 0);
                    if (last && s.skill == S_TRIPLE && com.slop.projectminecraft.abno.toad.ToadEffects.tremor(e) >= 3)
                        com.slop.projectminecraft.abno.toad.ToadEffects.tremorBurst(e, p);
                }
        }
        if (s.t >= beat(len, sp)) finish(p, s);
    }

    /** The leap in (Triple Slash's opening): low and flat at whoever's ahead, landing just short; then Triple Slash. */
    static void leap(ServerPlayer p, State s, ServerLevel sl) {
        if (s.t == 1) {
            s.target = MiddleKit.nearest(p, 9);
            Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
            Vec3 d = s.target == null ? f.scale(3) : s.target.position().subtract(p.position()).multiply(1, 0, 1);
            double dist = d.length();
            Vec3 dir = dist < 1e-3 ? f : d.normalize();
            s.dir = dir;
            s.speed = Mth.clamp((dist - 2.4) / 5.0, 0.3, 1.5);
            sound(p, ModSounds.THUMB_CUT.get(), 0.9f, 0.85f);
            sl.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 8, 0.4, 0.05, 0.4, 0.04);
        }
        // (a glide along the ground, not a hop: straight at them, stopping just short)
        if (s.t >= 2 && s.t < 7 && s.dir != null) {
            if (s.target != null && s.target.isAlive() && p.distanceTo(s.target) < 2.4) s.speed = 0;
            p.setDeltaMovement(s.dir.x * s.speed, Math.min(0, p.getDeltaMovement().y), s.dir.z * s.speed);
            p.hurtMarked = true;
            sl.sendParticles(ParticleTypes.CLOUD, p.getX() - s.dir.x * 0.8, p.getY() + 0.05, p.getZ() - s.dir.z * 0.8, 1, 0.15, 0, 0.15, 0.01);
        }
        if (s.t == 7) {
            p.setDeltaMovement(p.getDeltaMovement().multiply(0.2, 1, 0.2));
            p.hurtMarked = true;
        }
        if (s.t >= beat(LEAP_K, SP_LEAP)) {
            s.skill = S_NONE;
            start(p, s, S_TRIPLE);
        }
    }

    /**
     * Tanglecleaver, three coins as in the game, each spending a round: (1) the crouch while the gold ring charges, the Blast and a
     * cut through them, landing past; Tremor and Burn. (2) Turned on them, the blade aimed over the shoulder, the Blast and a cut
     * back through; their Counts. (3) Crouched again, gone in a puff of smoke, the leap up over them and the slam down into the big
     * cleave: +50% and a Tremor Burst three times (once with no round left). A coin with no round still lands, without its round's effects.
     */
    static void tangle(ServerPlayer p, State s, ServerLevel sl) {
        if (s.t == 1) {
            s.target = MiddleKit.nearest(p, 9);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, beat(TG_GO, SP_TANGLE), 6, false, false));
            sound(p, ModSounds.THUMB_MANG.get(), 1.4f, 1f);
            p.displayClientMessage(Component.translatable("message.projectminecraft.thumb_kit.tangle").withStyle(ChatFormatting.GOLD), true);
        }
        int go = beat(TG_GO, SP_TANGLE);
        if (s.t < go) {
            // charged crouched: the ring drawn round them (or ahead)
            aimAt(p, s, 2);
            if (s.t % 2 == 0) Ricardo.ring(sl, GOLD, ringAt(p, s).add(0, 0.15, 0), 2.6 * Math.min(1, 0.4 + s.t / 12.0), 24 + s.t, s.t * 0.05);
            if (s.t > 8) sl.sendParticles(EMBER, p.getX(), p.getY() + 0.05, p.getZ(), 2, 0.6, 0, 0.6, 0);
        }
        // coin 1: through them
        dashThrough(p, s, sl, TG_GO, TG_HIT + 3);
        if (at(s, TG_HIT, SP_TANGLE)) coin(p, s, sl, 1);
        // coin 2: turned on them, aimed over the shoulder, back through
        if (at(s, TG_TURN, SP_TANGLE)) {
            face(p, s);
            sound(p, ModSounds.THUMB_HINGE_CLOSE.get(), 1.2f, 1.1f);
        }
        if (s.t > beat(TG_TURN, SP_TANGLE) && s.t < beat(TG_GO2, SP_TANGLE) && s.t % 2 == 0) spikes(sl, p);
        if (at(s, TG_GO2, SP_TANGLE)) aimAt(p, s, 2);
        dashThrough(p, s, sl, TG_GO2, TG_HIT2 + 3);
        if (at(s, TG_HIT2, SP_TANGLE)) coin(p, s, sl, 2);
        // coin 3: crouched again, gone in smoke, up over them and down
        if (at(s, TG_TURN2, SP_TANGLE)) {
            face(p, s);
            sound(p, ModSounds.THUMB_MANG.get(), 1.2f, 1.15f);
        }
        if (s.t > beat(TG_TURN2, SP_TANGLE) && s.t < beat(TG_LEAP, SP_TANGLE)) {
            p.setDeltaMovement(p.getDeltaMovement().multiply(0.3, 1, 0.3));
            p.hurtMarked = true;
            if (s.t % 2 == 0) Ricardo.ring(sl, GOLD, ringAt(p, s).add(0, 0.15, 0), 3.0, 30, s.t * 0.05);
        }
        int leap = beat(TG_LEAP, SP_TANGLE), apex = beat(TG_APEX, SP_TANGLE), slam = beat(TG_SLAM, SP_TANGLE), hit3 = beat(TG_HIT3, SP_TANGLE);
        if (s.t == leap) {
            aimAt(p, s, -1.2);
            s.speed = s.land == null ? 0 : Math.sqrt(s.land.distanceToSqr(p.getX(), s.land.y, p.getZ())) / Math.max(1, apex - leap);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 24, 0.4, 0.6, 0.4, 0.03);
            sl.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
            vent(sl, p, s.dir == null ? Vec3.directionFromRotation(0, p.getYRot()) : s.dir, 1.0f);
        }
        if (s.t >= leap && s.t < apex && s.dir != null) {
            p.setDeltaMovement(s.dir.x * s.speed, 0.95 - 0.12 * (s.t - leap), s.dir.z * s.speed);
            p.hurtMarked = true;
        }
        if (s.t >= apex && s.t < slam) {
            p.setDeltaMovement(0, 0.03, 0);
            p.hurtMarked = true;
            sl.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1.4, p.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
        }
        if (s.t >= slam && s.t < hit3) {
            p.setDeltaMovement(0, -1.6, 0);
            p.hurtMarked = true;
        }
        if (s.t == hit3) {
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            p.hurtMarked = true;
            coin(p, s, sl, 3);
        }
        if (s.t >= beat(TANGLE_K, SP_TANGLE)) finish(p, s);
    }

    /** Where the ring's drawn: round them, or ahead if there's no one. */
    static Vec3 ringAt(ServerPlayer p, State s) {
        return s.target != null ? s.target.position() : p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(4));
    }

    /** Aimed at them (or straight ahead): the flight's direction, and where it lands, {@code past} blocks beyond them. */
    static void aimAt(ServerPlayer p, State s, double past) {
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        boolean on = s.target != null;
        Vec3 d = on ? s.target.position().subtract(p.position()).multiply(1, 0, 1) : f;
        double dist = on ? d.length() : 4;
        s.dir = d.lengthSqr() < 1e-3 ? f : d.normalize();
        s.land = p.position().add(s.dir.scale(Mth.clamp(dist + past, 2, 10)));
    }

    /** Turned to face them (the client turns too). */
    static void face(ServerPlayer p, State s) {
        if (s.target != null) p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, s.target.getEyePosition());
    }

    /** The Blast at key {@code go} and the flight through to {@code land}, landing at key {@code end}. */
    static void dashThrough(ServerPlayer p, State s, ServerLevel sl, int go, int end) {
        int a = beat(go, SP_TANGLE), b = beat(end, SP_TANGLE);
        if (s.t == a && s.dir != null && s.land != null) {
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            s.speed = Math.sqrt(s.land.distanceToSqr(p.getX(), s.land.y, p.getZ())) / Math.max(1, b - a);
            vent(sl, p, s.dir, 1.1f);
        }
        if (s.t >= a && s.t < b && s.dir != null) {
            p.setDeltaMovement(s.dir.x * s.speed, 0.02, s.dir.z * s.speed);
            p.hurtMarked = true;
            sl.sendParticles(ParticleTypes.FLAME, p.getX() - s.dir.x * 0.6, p.getY() + 0.6, p.getZ() - s.dir.z * 0.6, 6, 0.3, 0.3, 0.3, 0.02);
        }
        if (s.t == b) {
            p.setDeltaMovement(p.getDeltaMovement().multiply(0.1, 1, 0.1));
            p.hurtMarked = true;
        }
    }

    /** Red spikes of the charge jutting up round you (coin 2's aim). */
    static void spikes(ServerLevel sl, ServerPlayer p) {
        for (int i = 0; i < 3; i++) {
            double a = sl.random.nextDouble() * Math.PI * 2, r = 0.6 + sl.random.nextDouble() * 1.2;
            sl.sendParticles(EMBER, p.getX() + Math.cos(a) * r, p.getY() + 0.1, p.getZ() + Math.sin(a) * r, 4, 0.02, 0.5, 0.02, 0);
        }
    }

    /** One of Tanglecleaver's coins landing: a round spent each, and what that coin's round does. */
    static void coin(ServerPlayer p, State s, ServerLevel sl, int n) {
        int[] spent = spend(p, 1);
        boolean round = spent[0] > 0;
        Vec3 f = s.dir != null ? s.dir : Vec3.directionFromRotation(0, p.getYRot());
        if (n < 3) {
            if (round) blast(sl, p.position().add(0, 1, 0), 1.2f);
            sound(p, ModSounds.THUMB_CUT.get(), 1.4f, n == 1 ? 0.95f : 1.05f);
            Network.sendNear(sl, p.position(), 64, FxPayload.at(FxPayload.MIDDLE_ARC, p.position().add(0, 1.1, 0)).to(f));
            // cut through: whoever's about you now, and them whatever the distance the flight left
            java.util.Set<LivingEntity> cut = new java.util.LinkedHashSet<>(MiddleKit.victims(p, p.position(), 3.0, -2));
            if (s.target != null && s.target.distanceTo(p) < 5) cut.add(s.target);
            for (LivingEntity e : cut)
                if (strike(p, e, 7, spent, 0.5, 0.2)) {
                    cutFx(sl, e, round);
                    if (!round) continue;
                    if (n == 1) {
                        com.slop.projectminecraft.abno.toad.ToadEffects.addTremor(e, 3);
                        ThumbEffects.burn(e, 3, 0);
                    } else {
                        // the Counts: the Burn lasts longer
                        ThumbEffects.burn(e, 0, 3);
                    }
                }
            return;
        }
        // the slam: the big cleave round where you come down
        blast(sl, p.position().add(0, 0.6, 0), 2f);
        sound(p, ModSounds.THUMB_CLEAVE.get(), 1.6f, 1f);
        shake(sl, p, 24, 0.7);
        for (int i = 0; i < 24; i++) {
            Vec3 a = Vec3.directionFromRotation(0, i * 15f);
            for (double r = 1.0; r <= TANGLE_R; r += 1.4) {
                Vec3 c = p.position().add(a.scale(r));
                sl.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.3, c.z, 1, 0.1, 0.1, 0.1, 0.01);
            }
        }
        Ricardo.ring(sl, ParticleTypes.FLAME, p.position().add(0, 0.2, 0), TANGLE_R, 48, 0);
        for (LivingEntity e : MiddleKit.victims(p, p.position(), TANGLE_R, -2))
            if (strike(p, e, round ? 4 * 1.5f : 4, spent, 1.3, 0.45)) {
                ThumbEffects.burn(e, round ? 3 : 1, round ? 4 : 2);
                cutFx(sl, e, true);
                // the game's three Bursts, each at half (three full ones would outdo the Flurry)
                for (int b = 0; b < (round ? 3 : 1); b++)
                    if (com.slop.projectminecraft.abno.toad.ToadEffects.tremorBurst(e, p, BURST_SCALE) <= 0) break;
            }
    }

    /** Savage Tigerslayer's Perfected Flurry of Blades: the cutscene on the one you started it on (ThumbFlurry), to its end. */
    static void flurry(ServerPlayer p, State s, ServerLevel sl) {
        ThumbFlurry fl = s.flurry;
        if (fl == null || fl.level != sl) {
            reset(p);
            return;
        }
        if (s.t == 1) p.displayClientMessage(Component.translatable("message.projectminecraft.thumb_kit.flurry").withStyle(ChatFormatting.RED), true);
        fl.tick(p, s.t);
        if (s.t >= ThumbFlurry.REAL_TOTAL) {
            s.flurry = null;
            fl.end(p, true);
            finish(p, s);
        }
    }

    /** The propellant venting out behind you as you launch: fire and the bang. */
    static void vent(ServerLevel sl, ServerPlayer p, Vec3 dir, float size) {
        Vec3 b = p.position().add(0, 1.0, 0).subtract(dir.scale(0.9));
        sl.sendParticles(ParticleTypes.FLAME, b.x, b.y, b.z, (int) (12 * size), 0.25, 0.3, 0.25, 0.09);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, b.x, b.y, b.z, (int) (5 * size), 0.25, 0.25, 0.25, 0.04);
        sl.playSound(null, b.x, b.y, b.z, ModSounds.THUMB_BLAST.get(), SoundSource.PLAYERS, 0.7f + 0.5f * size, 0.95f + sl.random.nextFloat() * 0.1f);
    }

    /** The counter-cut out of the guard: a round spent if there is one, harder if the guard began empty. */
    static void counter(ServerPlayer p, State s, ServerLevel sl) {
        if (s.t == 1 && s.target != null) {
            // (the server can't just set a player's yaw: the client's next move packet takes it back; this tells the client)
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, s.target.getEyePosition());
        }
        if (s.t == 2) sound(p, ModSounds.THUMB_CUT.get(), 1.4f, 0.9f);
        if (at(s, CT_HIT, SP_COUNTER)) {
            if (s.target != null) {
                Vec3 d = s.target.position().subtract(p.position());
                p.setYRot((float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG));
            }
            int[] spent = spend(p, 1);
            Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
            if (spent[0] > 0) blast(sl, p.position().add(0, 1.2, 0).add(f.scale(2)), 1.2f);
            for (LivingEntity e : MiddleKit.victims(p, p.position(), 4.5, 0.0))
                if (strike(p, e, s.empty ? 11 : 8, spent, 1.2, 0.4)) {
                    ThumbEffects.burn(e, 3, 4);
                    cutFx(sl, e, true);
                }
        }
        if (s.t >= beat(COUNTER_K, SP_COUNTER)) finish(p, s);
    }

    /**
     * The reload: broken open on its hinge, a strip of rounds fed in, snapped shut. The fight's first (or one owed): 8 Savage
     * rounds as well, Tiantui Star, and the fedora bursts into flame.
     */
    static void reload(ServerPlayer p, State s, ServerLevel sl) {
        if (s.t == 1) sound(p, ModSounds.THUMB_HINGE_OPEN.get(), 1.2f, 1f);
        if (s.t == 10 || s.t == 14 || s.t == 18) sound(p, ModSounds.THUMB_CYLINDER.get(), 1.2f, 0.8f + s.t * 0.01f);
        if (at(s, RL_FED, SP_RELOAD)) {
            boolean savage = !s.savageUsed;
            s.savageUsed = true;
            s.savageOwed = false;
            setRounds(p, ROUNDS, savage ? SAVAGE : savage(p));
            sound(p, ModSounds.THUMB_HINGE_CLOSE.get(), 1.3f, 1f);
            if (savage) {
                fight(p, s);
                com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "thumb/savage");
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1200, 0, false, true));       // Tiantui Star
                sl.sendParticles(EMBER, p.getX(), p.getY() + 1.4, p.getZ(), 30, 0.5, 0.7, 0.5, 0);
                p.displayClientMessage(Component.translatable("message.projectminecraft.thumb_kit.savage").withStyle(ChatFormatting.RED), true);
                if (!hatless(p)) {
                    // the fedora goes up: a burst of flame off his head, and it's gone
                    CompoundTag t = Identity.data(p).copy();
                    t.putBoolean("t_hatless", true);
                    Identity.save(p, t);
                    Vec3 h = p.position().add(0, p.getBbHeight() + 0.15, 0);
                    sl.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, 26, 0.25, 0.12, 0.25, 0.05);
                    sl.sendParticles(ParticleTypes.LAVA, h.x, h.y, h.z, 5, 0.2, 0.1, 0.2, 0);
                    sl.sendParticles(ParticleTypes.LARGE_SMOKE, h.x, h.y + 0.2, h.z, 8, 0.2, 0.2, 0.2, 0.02);
                    sound(p, ModSounds.THUMB_HAT_BURN.get(), 1.2f, 1f);
                }
                sync(p);
            }
        }
        if (s.t >= beat(RELOAD_K, SP_RELOAD)) finish(p, s);
    }

    // ------------------------------------------------------------------ blows

    static void sound(ServerPlayer p, SoundEvent e, float vol, float pitch) {
        p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), e, SoundSource.PLAYERS, vol, pitch);
    }

    static void blast(ServerLevel sl, Vec3 at, float size) {
        sl.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, (int) (10 * size), 0.3 * size, 0.3 * size, 0.3 * size, 0.08);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, (int) (5 * size), 0.25 * size, 0.25 * size, 0.25 * size, 0.03);
        sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.THUMB_BLAST.get(), SoundSource.PLAYERS, 1.4f, 0.95f + sl.random.nextFloat() * 0.1f);
    }

    static void smoke(ServerPlayer p) {
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot()), right = new Vec3(-f.z, 0, f.x);
        Vec3 b = p.position().add(0, 0.9, 0).add(right.scale(0.45)).add(f.scale(0.4));
        p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, b.x, b.y, b.z, 2, 0.15, 0.2, 0.15, 0.02);
    }

    static void cutFx(ServerLevel sl, LivingEntity e, boolean big) {
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0);
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        sl.sendParticles(big ? ParticleTypes.CRIT : ParticleTypes.DAMAGE_INDICATOR, c.x, c.y, c.z, big ? 12 : 4, 0.25, 0.25, 0.25, 0.2);
    }

    static void shake(ServerLevel sl, ServerPlayer p, double r, double trauma) {
        for (ServerPlayer o : sl.getPlayers(o -> o.distanceToSqr(p) < r * r))
            Network.sendTo(o, FxPayload.at(FxPayload.SHAKE, p.position()).to(new Vec3(trauma, 0, 0)));
    }

    /**
     * A blow: its base, the Tiantui Star's Blade's bonus if it spent rounds (+10%; Savage +30% and Burn on top; the last Savage
     * round +50% more), Savage Tiger's Lunge at tier II (up to +15% for the speed you hit at), the ID damage setting.
     */
    static boolean strike(ServerPlayer p, LivingEntity e, float base, int[] spent, double push, double up) {
        float mult = Config.ID_DAMAGE.get().floatValue();
        if (spent[1] > 0) mult *= 1.3f;
        else if (spent[0] > 0) mult *= 1.1f;
        if (spent[2] > 0) mult *= 1.5f;
        if (tier(p) >= 2) {
            double speed = p.getDeltaMovement().horizontalDistance();
            mult *= 1 + (float) Mth.clamp(speed / 0.6, 0, 1) * 0.15f;
        }
        e.invulnerableTime = 0;
        if (!e.hurt(p.damageSources().playerAttack(p), base * mult)) return false;
        if (spent[0] > 0) ThumbEffects.burn(e, spent[1] > 0 ? 3 : 2, spent[1] > 0 ? 4 : 3);
        // every coin of his shakes them (the ones that spend a round harder), Tiantui Star's Tremor on top
        com.slop.projectminecraft.abno.toad.ToadEffects.addTremor(e, (spent[0] > 0 ? 2 : 1) + (p.hasEffect(MobEffects.DAMAGE_BOOST) ? 1 : 0));
        Vec3 d = e.position().subtract(p.position()).multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : d.normalize();
        e.push(d.x * push, up, d.z * push);
        e.hurtMarked = true;
        return true;
    }

    // ------------------------------------------------------------------ the events

    /** A blow dealt or taken: in a fight (a new fight after 30 s of quiet: the Savage reload's ready again). */
    static void fight(ServerPlayer p, State s) {
        int now = now(p);
        if (now - s.lastFight > FIGHT_GAP) s.savageUsed = false;
        s.lastFight = now;
    }

    /** In the guard: hits land soft (softer at 0 rounds), and the first real one is answered with the counter-cut. */
    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer by && wearing(by) && event.getEntity() != by) fight(by, state(by));
        if (!(event.getEntity() instanceof ServerPlayer p) || !wearing(p)) return;
        State s = state(p);
        Entity by = event.getSource().getEntity();
        if (by != null && by != p) fight(p, s);
        if (s.skill != S_GUARD && s.skill != S_COUNTER) return;
        event.setAmount(event.getAmount() * (s.empty ? 0.3f : 0.5f));
        if (s.skill != S_GUARD) return;
        sound(p, ModSounds.THUMB_PARRY.get(), 0.6f, 1.15f);
        boolean real = p.invulnerableTime <= 10 && by != p;
        if (real && !s.countered && event.getAmount() > 0 && by instanceof LivingEntity le && le.isAlive() && le.level() == p.level() && le.distanceToSqr(p) <= 14 * 14) {
            s.countered = true;
            s.target = le;
            start(p, s, S_COUNTER);
        }
    }

    /** Knocked under a third of your health in a fight: the Savage reload's owed (if it's not been had). */
    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !wearing(p) || !p.isAlive() || event.getNewDamage() <= 0) return;
        State s = state(p);
        if (!s.savageUsed && p.getHealth() < p.getMaxHealth() / 3) s.savageOwed = true;
    }

    // ------------------------------------------------------------------ tours

    public static String debug(ServerPlayer p) {
        State s = state(p);
        return "skill " + s.skill + " t " + s.t + " rounds " + rounds(p) + " savage " + savage(p) + " tier " + tier(p) + " hatless " + hatless(p)
                + " savageUsed " + s.savageUsed + " hot " + hot(p);
    }

    public static byte skill(ServerPlayer p) {
        return state(p).skill;
    }

    public static void tourReady(ServerPlayer p) {
        java.util.Arrays.fill(state(p).ready, 0);
        sync(p);
    }

    public static void tourSetup(ServerPlayer p, int tier, int rounds, int savage, boolean savageUsed) {
        CompoundTag t = Identity.data(p).copy();
        t.putInt("tier" + Identity.THUMB, tier);
        Identity.save(p, t);
        state(p).savageUsed = savageUsed;
        state(p).savageOwed = false;
        setRounds(p, rounds, savage);
    }
}
