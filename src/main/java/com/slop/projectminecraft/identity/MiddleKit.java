package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.middle.Middle;
import com.slop.projectminecraft.middle.MiddleSpawns;
import com.slop.projectminecraft.middle.Ricardo;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.MiddleKitPayload;
import com.slop.projectminecraft.network.Network;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The Middle Big Brother's kit (1.5): your own fists, chain-wrapped (the bound Big Brother's Knuckles). The swing is Kicking, a
 * jab, a straight kick, a fiery roundhouse; right-click is Watch Your Back! (two punches, a spin kick, a flying kick through them
 * to land behind, Weakness and Slowness); sneak + right-click MY HAIR COUPONS!!! (rooted, the power rising, the ground shattered in a
 * ring) or, with 15 Vengeance Tattoo at tier III, COMPLETE AND TOTAL EXTERMINATION!!! (up out of a vortex, down as a comet on
 * whoever's most marked); B is Payback, a guard: hits halved and more, a shield of your missing health, and a counter-kick
 * (a small HAIR COUPONS from 10 Tattoo).
 * <p>
 * Vengeance Tattoo (0-30): a kill +1 (+2 by HAIR COUPONS), an ally or pet dying near you +1; you start with one a tattoo you
 * own. Book stacks (0-30): a hit taken +1 (once a second), an ally dying +3; every 5 a little harder hitting and harder to
 * hurt, from 20 HAIR COUPONS and EXTERMINATION reach further. Tier II, The Book of Vengeance: whoever hits you is marked (+3%
 * your damage to them a mark) and kicked back for free. Your chain's stages (all six count here) hit harder and shield more.
 * Moves' beats are the client's keyframes (RicardoAnim) played at the player's speed: MiddleKitClient.
 */
public final class MiddleKit {
    private MiddleKit() {}

    public static final byte S_NONE = 0, S_JAB1 = 1, S_JAB2 = 2, S_KICK = 3, S_BACK = 4, S_COUPONS = 5, S_EXTERM = 6, S_DIVE = 7, S_LAND = 8,
            S_GUARD = 9, S_COUNTER = 10, S_MINI = 11;
    /** Beats (ticks), after the Big Brother's own skills on limbus-archive. Kicking: the jab (stepping in) and the spear kick land
     *  at 3, the swinging kick at 5. Watch Your Back! (P_BACK): punches 5 and 8, hauled over his shoulder 13, the purple-arc spin
     *  kick 17, the flying kick through them 20-26. HAIR COUPONS (P_COUPONS): the fist charging, the flash 22, the slam 25.
     *  EXTERMINATION: crouched charging the same way, the leap at 20, diving from 36. Payback's guard holds 30; the counter-kick
     *  lands at 5, the small HAIR COUPONS at 9. */
    public static final int JAB_T = 7, JAB_HIT = 3, KICK_T = 11, KICK_HIT = 5, BACK_T = 36, BK_P1 = 5, BK_P2 = 8, BK_HOIST = 13, BK_SPIN = 17, BK_LEAP = 20,
            BK_LAND = 26, COUPONS_T = 44, CP_FLASH = 22, CP_PUNCH = 25, CP_WAVE = 13, EX_LAUNCH = 20, EX_DIVE = 36, EX_MAX = 90, LAND_T = 22,
            GUARD_T = 30, COUNTER_T = 12, MINI_T = 18, MINI_HIT = 9;
    public static final int MAX = 30, EXTERM_AT = 15, COUNTER_AT = 10, WIDE_AT = 20, MAX_MARKS = 10;
    /** Cooldown slots. */
    static final int CD_BACK = 0, CD_COUPONS = 1, CD_EXTERM = 2, CD_GUARD = 3, CD_RETALIATE = 4;

    static final class State {
        byte skill;
        int t, combo, comboAt = -99, lastHurt = -99;
        final int[] ready = new int[5];
        @Nullable LivingEntity target;
        @Nullable Vec3 lock, from;
        boolean countered, shielded, shieldPending;
        /** A move pressed during a counter (1 swing, 2 right-click), done as soon as it ends; when it was pressed; sneaking then. */
        byte queued;
        int queuedAt;
        boolean queuedSneak;
        double waveR;
        final Set<UUID> hit = new HashSet<>();
        final List<Display.BlockDisplay> slabs = new ArrayList<>();
        /** The Book of Vengeance (tier II): who's hit them, how many marks each. */
        final Map<UUID, Integer> marks = new HashMap<>();
    }

    static final Map<UUID, State> STATES = new HashMap<>();
    /** Ground shards spawned tiny this tick, grown the next. */
    static final List<Display.BlockDisplay> GROW = new ArrayList<>();

    public static void clearStatics() {
        STATES.clear();
        GROW.clear();
    }

    static State state(Player p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    static int now(ServerPlayer p) {
        return p.server.getTickCount();
    }

    public static boolean wearing(Player p) {
        return Identity.active(p) == Identity.MIDDLE;
    }

    public static int tier(Player p) {
        return Identity.tier(p, Identity.MIDDLE);
    }

    // ------------------------------------------------------------------ Vengeance Tattoo and Book stacks

    public static int tattoo(Player p) {
        return Identity.data(p).getInt("m_tattoo");
    }

    public static int book(Player p) {
        return Identity.data(p).getInt("m_book");
    }

    static void setTattoo(ServerPlayer p, int v) {
        int was = tattoo(p);
        v = Math.max(0, Math.min(MAX, v));
        CompoundTag t = Identity.data(p).copy();
        t.putInt("m_tattoo", v);
        Identity.save(p, t);
        if (was < EXTERM_AT && v >= EXTERM_AT) {
            // the shades come down
            ServerLevel sl = p.serverLevel();
            sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_SHADES.get(), SoundSource.PLAYERS, 1.4f, 1.0f);
            sl.sendParticles(Ricardo.MARK, p.getX(), p.getY() + 1.6, p.getZ(), 20, 0.3, 0.2, 0.3, 0);
            p.displayClientMessage(Component.translatable("message.projectminecraft.middle_kit.shades").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        sync(p);
    }

    static void setBook(ServerPlayer p, int v) {
        CompoundTag t = Identity.data(p).copy();
        t.putInt("m_book", Math.max(0, Math.min(MAX, v)));
        Identity.save(p, t);
        sync(p);
    }

    /** Put on: a Tattoo for each one inked on you, the Book empty. */
    static void begin(ServerPlayer p) {
        CompoundTag t = Identity.data(p).copy();
        t.putInt("m_tattoo", Math.min(MAX, Integer.bitCount(Middle.tattoos(p))));
        t.putInt("m_book", 0);
        Identity.save(p, t);
        state(p).marks.clear();
    }

    /** Every 5 Book stacks: +3% damage dealt (and 3% less taken). */
    static float bookTier(Player p) {
        return book(p) / 5 * 0.03f;
    }

    /** Your marks on {@code e} (tier II): +3% each. */
    public static float markBonus(Player p, Entity e) {
        if (!wearing(p)) return 1f;
        State s = STATES.get(p.getUUID());
        Integer m = s == null ? null : s.marks.get(e.getUUID());
        return m == null ? 1f : 1f + 0.03f * m;
    }

    // ------------------------------------------------------------------ telling clients

    /** What the player sees of their own kit (cooldowns too); everyone else gets their look and move. */
    public static void sync(ServerPlayer p) {
        State s = state(p);
        int now = now(p);
        Network.sendTo(p, new MiddleKitPayload(p.getId(), s.skill, (byte) tattoo(p), (byte) book(p), (byte) tier(p),
                Math.max(0, s.ready[CD_BACK] - now), Math.max(0, s.ready[CD_COUPONS] - now), Math.max(0, s.ready[CD_EXTERM] - now),
                Math.max(0, s.ready[CD_GUARD] - now)));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(p, lookOf(p));
    }

    public static MiddleKitPayload lookOf(Player p) {
        State s = STATES.get(p.getUUID());
        return new MiddleKitPayload(p.getId(), s == null ? S_NONE : s.skill, (byte) tattoo(p), (byte) book(p), (byte) tier(p), 0, 0, 0, 0);
    }

    // ------------------------------------------------------------------ the controls

    static boolean ready(ServerPlayer p) {
        return wearing(p) && p.isAlive() && !p.isSpectator() && Identity.bound(p.getMainHandItem());
    }

    /** The swing: Kicking, one beat a swing (a jab, a jab, the fire-ring kick); a beat late and it starts over. */
    public static void swing(ServerPlayer p) {
        if (!ready(p)) return;
        State s = state(p);
        boolean chained = (s.skill == S_JAB1 || s.skill == S_JAB2) && s.t >= JAB_HIT + 1;
        if (busy(p, s, (byte) 1, false)) return;
        if (s.skill != S_NONE && !chained) return;
        if (!chained && now(p) - s.comboAt > 14) s.combo = 0;
        byte next = s.combo == 0 ? S_JAB1 : s.combo == 1 ? S_JAB2 : S_KICK;
        s.combo = (s.combo + 1) % 3;
        start(p, s, next);
    }

    /** Right-click: Watch Your Back!; sneaking: MY HAIR COUPONS!!!, or EXTERMINATION with 15 Tattoo at tier III. */
    public static void use(ServerPlayer p, boolean sneaking) {
        if (!ready(p)) return;
        State s = state(p);
        if (busy(p, s, (byte) 2, sneaking)) return;
        if (s.skill != S_NONE) return;
        int now = now(p);
        if (!sneaking) {
            if (now < s.ready[CD_BACK]) deny(p, s.ready[CD_BACK] - now);
            else start(p, s, S_BACK);
        } else if (tier(p) < 3) {
            // HAIR COUPONS and EXTERMINATION both come with the third uptie
            p.displayClientMessage(Component.translatable("message.projectminecraft.middle_kit.locked").withStyle(ChatFormatting.GRAY), true);
        } else if (tattoo(p) >= EXTERM_AT) {
            if (now < s.ready[CD_EXTERM]) deny(p, s.ready[CD_EXTERM] - now);
            else {
                setTattoo(p, tattoo(p) - EXTERM_AT);
                start(p, s, S_EXTERM);
                com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "middle/exterm");
            }
        } else if (now < s.ready[CD_COUPONS]) deny(p, s.ready[CD_COUPONS] - now);
        else start(p, s, S_COUPONS);
    }

    /** B: Payback, the guard. */
    public static void guard(ServerPlayer p) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill != S_NONE && s.skill != S_JAB1 && s.skill != S_JAB2) return;
        int now = now(p);
        if (now < s.ready[CD_GUARD]) {
            deny(p, s.ready[CD_GUARD] - now);
            return;
        }
        s.countered = s.shielded = s.shieldPending = false;
        start(p, s, S_GUARD);
        p.level().playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_GUARD.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
    }

    /**
     * A move pressed while guarding breaks the guard (it still costs its cooldown); one pressed mid-counter waits and goes the
     * moment the counter ends, instead of being lost. True if it was taken care of here (queued).
     */
    static boolean busy(ServerPlayer p, State s, byte move, boolean sneaking) {
        if (s.skill == S_GUARD) {
            finish(p, s, CD_GUARD, 140);
            return false;
        }
        if (s.skill == S_COUNTER || s.skill == S_MINI) {
            s.queued = move;
            s.queuedSneak = sneaking;
            s.queuedAt = now(p);
            return true;
        }
        return false;
    }

    static void deny(ServerPlayer p, int ticks) {
        p.displayClientMessage(Component.translatable("message.projectminecraft.middle_kit.cooldown", (ticks + 19) / 20).withStyle(ChatFormatting.GRAY), true);
    }

    static void start(ServerPlayer p, State s, byte skill) {
        s.skill = skill;
        s.t = 0;
        s.hit.clear();
        sync(p);
    }

    static void finish(ServerPlayer p, State s, int slot, int cooldownTicks) {
        if (slot >= 0 && cooldownTicks > 0) s.ready[slot] = now(p) + cooldownTicks;
        if (s.skill == S_JAB1 || s.skill == S_JAB2 || s.skill == S_KICK) s.comboAt = now(p);
        s.skill = S_NONE;
        s.t = 0;
        s.target = null;
        s.lock = null;
        for (Display.BlockDisplay d : s.slabs) d.discard();
        s.slabs.clear();
        s.shieldPending = false;
        sync(p);
    }

    /** Logged out mid-move: its crystals and the shield's room go with them (cooldowns stay, by UUID). */
    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        reset(p);
        shieldRoom(p, false);
    }

    /** Changed back (or died): nothing left going. */
    static void reset(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        if (s.skill != S_NONE) {
            // cut short (logout, a portal, changing back, dying): the move still costs its cooldown
            int slot = -1, cd = 0;
            switch (s.skill) {
                case S_BACK -> { slot = CD_BACK; cd = 160; }
                case S_COUPONS -> { slot = CD_COUPONS; cd = 400; }
                case S_EXTERM, S_DIVE, S_LAND -> { slot = CD_EXTERM; cd = 600; }
                case S_GUARD -> { slot = CD_GUARD; cd = 140; }
                case S_MINI -> { slot = CD_GUARD; cd = 200; }
                case S_COUNTER -> { if (s.countered) { slot = CD_GUARD; cd = 180; } }
                default -> { }
            }
            finish(p, s, slot, cd);
        }
        if (!wearing(p) || !p.isAlive()) shieldRoom(p, false);
        s.combo = 0;
        s.marks.clear();
        sync(p);
    }

    // ------------------------------------------------------------------ the moves

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null || s.skill == S_NONE) return;
        if (!wearing(p) || !p.isAlive()) {
            finish(p, s, -1, 0);
            return;
        }
        s.t++;
        p.resetFallDistance();
        ServerLevel sl = p.serverLevel();
        switch (s.skill) {
            case S_JAB1, S_JAB2 -> {
                if (s.t == 1) swish(sl, p, s.skill == S_JAB1 ? 1.4f : 1.55f);
                if (s.t == 1 && s.skill == S_JAB1) rush(p, 4.5);
                boolean spear = s.skill == S_JAB2;
                if (s.t == JAB_HIT) for (LivingEntity e : victims(p, p.position(), spear ? 3.7 : 3.3, 0.35)) if (strike(p, e, punch(p, spear ? 5f : 4.5f), spear ? 0.45 : 0.25, 0.05)) pop(sl, e, spear);
                if (s.t >= JAB_T) finish(p, s, -1, 0);
            }
            case S_KICK -> {
                if (s.t == 1) {
                    swish(sl, p, 0.7f);
                    rush(p, 3.5);
                }
                if (s.t == KICK_HIT) fireKick(p, sl, punch(p, 8f), 3.6);
                if (s.t >= KICK_T) finish(p, s, -1, 0);
            }
            case S_BACK -> back(p, s, sl);
            case S_COUPONS -> coupons(p, s, sl);
            case S_EXTERM, S_DIVE, S_LAND -> exterm(p, s, sl);
            case S_GUARD -> {
                if (s.t % 4 == 0) sl.sendParticles(Ricardo.MARK, p.getX(), p.getY() + 1.1, p.getZ(), 3, 0.35, 0.4, 0.35, 0);
                if (s.t >= GUARD_T) finish(p, s, CD_GUARD, 140);
            }
            case S_COUNTER -> {
                if (s.t == KICK_HIT) fireKick(p, sl, punch(p, 9f), 3.8);
                if (s.t >= COUNTER_T) finish(p, s, s.countered ? CD_GUARD : -1, 180);
            }
            case S_MINI -> {
                if (s.t == MINI_HIT) shatter(p, s, sl);
                if (s.t > MINI_HIT && s.t <= MINI_HIT + 6) wave(p, s, sl, 0.8, punch(p, 9f));
                if (s.t >= MINI_T) finish(p, s, CD_GUARD, 200);
            }
            default -> finish(p, s, -1, 0);
        }
        // a move pressed during the counter, now that it's over (if it wasn't pressed too long ago)
        if (s.skill == S_NONE && s.queued != 0) {
            byte q = s.queued;
            s.queued = 0;
            if (now(p) - s.queuedAt <= 20) {
                if (q == 1) swing(p);
                else use(p, s.queuedSneak);
            }
        }
    }

    /** A step in at whoever's ahead (up to {@code reach}), stopping just short of them. */
    static void rush(ServerPlayer p, double reach) {
        LivingEntity t = null;
        double best = reach;
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        for (LivingEntity e : victims(p, p.position(), reach, 0.5)) {
            double d = e.distanceTo(p);
            if (d < best) {
                best = d;
                t = e;
            }
        }
        if (t == null || best < 1.9) return;
        Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        double v = Math.min(0.75, (best - 1.6) * 0.42);
        p.setDeltaMovement(d.x * v, p.getDeltaMovement().y, d.z * v);
        p.hurtMarked = true;
    }

    /** Fists and kicks: their base, more for each chain stage (all six count here). */
    static float punch(Player p, float base) {
        return base + 0.8f * Middle.counted(p);
    }

    /**
     * Watch Your Back! (the Big Brother's S2 on limbus-archive): rushing in, a burning right and a purple left; hauled up over his
     * shoulder and the spinning purple-arc kick sends them off; then a flying side kick right through them, landing low past them
     * with his back to them. Whoever the flying kick passes: Weakness and Slowness.
     */
    static void back(ServerPlayer p, State s, ServerLevel sl) {
        int k = s.t;
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        if (k == 1) {
            s.target = nearest(p, 9);
            rush(p, 6);
            sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_COAT.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
        }
        if (k == BK_P1 || k == BK_P2) {
            swish(sl, p, k == BK_P1 ? 1.3f : 1.5f);
            Vec3 fist = p.position().add(0, 1.3, 0).add(f.scale(1.1));
            if (k == BK_P1) {
                sl.sendParticles(ParticleTypes.FLAME, fist.x, fist.y, fist.z, 14, 0.25, 0.25, 0.25, 0.06);
                sl.sendParticles(ParticleTypes.FLASH, fist.x, fist.y, fist.z, 1, 0, 0, 0, 0);
            } else sl.sendParticles(Ricardo.MARK, fist.x, fist.y, fist.z, 14, 0.3, 0.2, 0.3, 0);
            for (LivingEntity e : victims(p, p.position(), 3.3, 0.35)) if (strike(p, e, punch(p, 5f), 0.1, 0.05)) pop(sl, e, false);
        }
        if (k == BK_HOIST) {
            // up over his shoulder
            sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_HIT.get(), SoundSource.PLAYERS, 1.1f, 0.8f);
            for (LivingEntity e : victims(p, p.position(), 3.0, 0.35))
                if (strike(p, e, punch(p, 3f), 0, 0)) {
                    e.setDeltaMovement(e.getDeltaMovement().x * 0.2, 0.75, e.getDeltaMovement().z * 0.2);
                    e.hurtMarked = true;
                }
        }
        if (k == BK_SPIN) {
            swish(sl, p, 0.8f);
            Network.sendNear(sl, p.position(), 64, FxPayload.at(FxPayload.MIDDLE_ARC, p.position().add(0, 1.2, 0).add(f.scale(1.2))).to(f));
            sl.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.2, p.getZ(), 10, 0.8, 0.05, 0.8, 0.02);
            for (LivingEntity e : victims(p, p.position(), 3.4, -2)) if (strike(p, e, punch(p, 7f), 0.5, 0.25)) pop(sl, e, true);
        }
        if (k == BK_LEAP) {
            // the flying kick: low and fast, through them to just past them (or ahead with nobody there)
            LivingEntity t = here(s, sl) && s.target.distanceTo(p) < 10 ? s.target : null;
            Vec3 dir = t != null ? t.position().subtract(p.position()).multiply(1, 0, 1) : f;
            dir = dir.lengthSqr() < 1e-4 ? f : dir.normalize();
            Vec3 land = t != null ? t.position().add(dir.scale(1.8 + t.getBbWidth() / 2)) : p.position().add(f.scale(5));
            s.from = p.position();
            s.lock = MiddleSpawns.ground(sl, land);
            if (Math.abs(s.lock.y - p.getY()) > 3) s.lock = new Vec3(land.x, p.getY(), land.z);
            s.waveR = 0.6;       // (the arc's height)
            s.hit.clear();
            sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_LEAP.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        }
        if (k >= BK_LEAP && k < BK_LAND && s.lock != null) {
            double u = (k + 1 - BK_LEAP) / (double) (BK_LAND - BK_LEAP);
            Vec3 next = s.from.lerp(s.lock, u).add(0, 4 * s.waveR * u * (1 - u), 0);
            p.setDeltaMovement(next.subtract(p.position()));
            p.hurtMarked = true;
            sl.sendParticles(Ricardo.MARK, p.getX(), p.getY() + 0.9, p.getZ(), 4, 0.15, 0.15, 0.15, 0);
            Vec3 run = s.lock.subtract(s.from).multiply(1, 0, 1);
            for (LivingEntity e : victims(p, p.position(), 1.6, -2)) {
                if (!s.hit.add(e.getUUID())) continue;
                if (strike(p, e, punch(p, 8f), 0.5, 0.2)) {
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), p);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1), p);
                    pop(sl, e, true);
                    Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0);
                    Network.sendNear(sl, c, 64, FxPayload.at(FxPayload.MIDDLE_KICK, c).to(run.lengthSqr() < 1e-4 ? f : run.normalize()));
                }
            }
        }
        if (k == BK_LAND) {
            p.setDeltaMovement(0, -0.2, 0);
            p.hurtMarked = true;
            sl.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 12, 0.6, 0.05, 0.6, 0.03);
            sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_HIT_BIG.get(), SoundSource.PLAYERS, 0.9f, 1.15f);
        }
        if (k >= BACK_T) finish(p, s, CD_BACK, 160);
    }

    /** MY HAIR COUPONS!!!: rooted, the power rising (2 s), a purple flash, the punch into the ground and its ring of shattered stone. */
    static void coupons(ServerPlayer p, State s, ServerLevel sl) {
        int k = s.t;
        if (k == 1) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CP_PUNCH + 4, 6, false, false));
            sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_CHARGE.get(), SoundSource.PLAYERS, 1.3f, 1.0f);
        }
        if (k < CP_PUNCH && k % 3 == 0) {
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.1, p.getZ(), 8, 0.5, 0.8, 0.5, 0.25);
            sl.sendParticles(Ricardo.MARK, p.getX(), p.getY() + 1.1, p.getZ(), 6, 0.6, 0.8, 0.6, 0);
        }
        if (k >= 6 && k < CP_FLASH) {
            orb(sl, p, k - 6);
        }
        if (k == 10) sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_ZAP.get(), SoundSource.PLAYERS, 0.8f, 1.2f);
        if (k == CP_FLASH) {
            Network.sendNear(sl, p.position(), 40, FxPayload.at(FxPayload.MIDDLE_FLASH, p.position()));
            sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_FLASH.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
        }
        if (k == CP_PUNCH) shatter(p, s, sl);
        if (k > CP_PUNCH && k <= CP_PUNCH + CP_WAVE) wave(p, s, sl, book(p) >= WIDE_AT ? 1.0 : 0.75, punch(p, 12f));
        if (k == COUPONS_T - 6) for (Display.BlockDisplay d : s.slabs) Ricardo.shard(d, 0.01f, 5);
        if (k >= COUPONS_T) finish(p, s, CD_COUPONS, 400);
    }

    /** Their target's still alive, and still in this world. */
    static boolean here(State s, ServerLevel sl) {
        return s.target != null && s.target.isAlive() && s.target.level() == sl;
    }

    /** The ground under {@code at}, below {@code fromY}: under a roof (the Nether, a cave) not the roof's top. */
    static Vec3 floorBelow(ServerLevel sl, Vec3 at, double fromY) {
        Vec3 g = MiddleSpawns.ground(sl, at);
        if (g.y <= fromY + 1) return g;
        net.minecraft.core.BlockPos.MutableBlockPos b = net.minecraft.core.BlockPos.containing(at.x, fromY, at.z).mutable();
        for (int i = 0; i < 64 && b.getY() > sl.getMinBuildHeight(); i++, b.move(0, -1, 0)) {
            net.minecraft.core.BlockPos under = b.below();
            if (sl.getBlockState(b).getCollisionShape(sl, b).isEmpty() && !sl.getBlockState(under).getCollisionShape(sl, under).isEmpty())
                return new Vec3(at.x, b.getY(), at.z);
        }
        return new Vec3(at.x, fromY, at.z);
    }

    /** The power gathering in a ball at his drawn-back right fist, growing as it charges. */
    static void orb(ServerLevel sl, ServerPlayer p, int age) {
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot()), right = new Vec3(-f.z, 0, f.x);
        Vec3 o = p.position().add(0, 0.75, 0).add(right.scale(0.45)).subtract(f.scale(0.35));
        double r = 0.08 + Math.min(age, 16) * 0.012;
        sl.sendParticles(Ricardo.MARK, o.x, o.y, o.z, 5, r, r, r, 0);
        if (age % 4 == 0) sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, o.x, o.y, o.z, 3, r, r, r, 0.15);
    }

    static void shatter(ServerPlayer p, State s, ServerLevel sl) {
        s.waveR = 0.6;
        s.hit.clear();
        sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_SHATTER.get(), SoundSource.PLAYERS, 2.0f, 1.0f);
        sl.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.3, p.getZ(), 2, 0.6, 0.1, 0.6, 0);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.5, p.getZ(), 30, 1.0, 0.3, 1.0, 0.5);
        Network.sendNear(sl, p.position(), 64, FxPayload.at(FxPayload.MIDDLE_SHATTER, p.position()));
    }

    /** The ring racing out along the ground: whoever it passes is hit (unless they're in the air), stone bursting up behind it. */
    static void wave(ServerPlayer p, State s, ServerLevel sl, double speed, float dmg) {
        s.waveR += speed;
        BlockState g = Ricardo.groundAt(sl, p.position());
        Ricardo.ring(sl, new BlockParticleOption(ParticleTypes.BLOCK, g), p.position().add(0, 0.3, 0), s.waveR, (int) (s.waveR * 6), 0);
        for (LivingEntity e : victims(p, p.position(), s.waveR + 0.5, -2)) {
            double d = e.position().subtract(p.position()).multiply(1, 0, 1).length();
            boolean airborne = !e.onGround() && (e instanceof Player || Math.abs(e.getDeltaMovement().y) > 0.01);     // jumped it
            if (d < s.waveR - 1.2 || !s.hit.add(e.getUUID()) || airborne) continue;
            if (strike(p, e, dmg, 0.5, 0.7)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), p);
        }
        if (s.t % 2 == 0) {
            int n = 2 + (int) (s.waveR / 2.5);
            for (int i = 0; i < n; i++) {
                double a = i / (double) n * Math.PI * 2 + p.getRandom().nextDouble() * 0.6;
                Vec3 at = MiddleSpawns.ground(sl, p.position().add(Math.cos(a) * s.waveR, 0, Math.sin(a) * s.waveR));
                if (Math.abs(at.y - p.getY()) > 2.5) continue;
                int roll = p.getRandom().nextInt(4);       // purple crystal bursting up, with some of the ground
                BlockState st = roll == 0 ? g : roll == 1 ? Blocks.BUDDING_AMETHYST.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState();
                Display.BlockDisplay d = rock(sl, at, st, (float) a, 0.35f + p.getRandom().nextFloat() * 0.4f, 0.3f + p.getRandom().nextFloat() * 0.35f);
                if (d != null) s.slabs.add(d);
            }
        }
    }

    @Nullable
    static Display.BlockDisplay rock(ServerLevel sl, Vec3 at, BlockState state, float yaw, float tilt, float size) {
        Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(sl);
        if (d == null) return null;
        CompoundTag tag = d.saveWithoutId(new CompoundTag());
        tag.put("block_state", net.minecraft.nbt.NbtUtils.writeBlockState(state));
        d.load(tag);
        d.moveTo(at.x, at.y - 0.3, at.z, 0, 0);
        d.getPersistentData().putFloat("mid_yaw", yaw);
        d.getPersistentData().putFloat("mid_tilt", tilt);
        d.getPersistentData().putFloat("mid_size", size);
        d.addTag(ROCK_TAG);
        Ricardo.shard(d, 0.05f, 0);
        sl.addFreshEntity(d);
        GROW.add(d);
        return d;
    }

    /**
     * COMPLETE AND TOTAL EXTERMINATION!!!: crouched in a purple vortex, then up out of sight; down as a comet on whoever bears
     * your most marks (else the nearest, else ahead of you), and everyone round where you land is hit: more for their marks,
     * which are wiped.
     */
    static void exterm(ServerPlayer p, State s, ServerLevel sl) {
        int k = s.t;
        if (s.skill == S_EXTERM) {
            if (k >= 4 && k < EX_LAUNCH) orb(sl, p, k - 4);
            if (k == 1) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, EX_LAUNCH + 2, 6, false, false));
                sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_CHARGE.get(), SoundSource.PLAYERS, 1.8f, 0.85f);
                p.displayClientMessage(Component.translatable("message.projectminecraft.middle_kit.exterm").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
            if (k < EX_LAUNCH) {
                double r = 2.2 - k * 0.06;
                for (int i = 0; i < 8; i++) {
                    double a = k * 0.45 + i * Math.PI * 2 / 8;
                    sl.sendParticles(Ricardo.MARK, p.getX() + Math.cos(a) * r, p.getY() + 0.2 + (i % 4) * 0.4, p.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
                }
            }
            if (k == EX_LAUNCH) {
                p.setDeltaMovement(0, 1.9, 0);
                p.hurtMarked = true;
                sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_LAUNCH.get(), SoundSource.PLAYERS, 2.0f, 1.0f);
                sl.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.2, p.getZ(), 2, 0.4, 0.1, 0.4, 0);
                s.target = mostMarked(p, 18);
            }
            if (k > EX_LAUNCH) sl.sendParticles(Ricardo.MARK, p.getX(), p.getY() + 0.5, p.getZ(), 4, 0.3, 0.3, 0.3, 0);
            if (k == EX_DIVE) {
                s.lock = here(s, sl) ? s.target.position()
                        : floorBelow(sl, p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(8)), p.getY());
                s.from = p.position();
                s.skill = S_DIVE;
                s.t = 0;
                sl.playSound(null, s.lock.x, s.lock.y + 6, s.lock.z, com.slop.projectminecraft.registry.ModSounds.MID_DIVE.get(), SoundSource.PLAYERS, 2.5f, 1.0f);
                sync(p);
            }
            return;
        }
        if (s.skill == S_DIVE) {
            if (here(s, sl) && k < 4) s.lock = s.target.position();
            Ricardo.ring(sl, Ricardo.MARK, s.lock.add(0, 0.1, 0), 2.5 + (book(p) >= WIDE_AT ? 1.5 : 0), 20, k * 0.1);
            Vec3 to = s.lock.subtract(p.position());
            if (to.length() < 1.3 || (p.onGround() && k > 2) || k > EX_MAX - EX_DIVE) {
                land(p, s, sl);
                return;
            }
            Vec3 v = to.normalize().scale(Math.min(2.8, 1.0 + k * 0.25));
            p.setDeltaMovement(v);
            p.hurtMarked = true;
            sl.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 3, 0.2, 0.3, 0.2, 0.02);
            return;
        }
        if (k == LAND_T - 11) for (Display.BlockDisplay d : s.slabs) Ricardo.shard(d, 0.01f, 10);
        if (k >= LAND_T) finish(p, s, CD_EXTERM, 600);
    }

    static void land(ServerPlayer p, State s, ServerLevel sl) {
        s.skill = S_LAND;
        s.t = 0;
        p.setDeltaMovement(0, 0, 0);
        p.hurtMarked = true;
        p.resetFallDistance();
        Vec3 c = p.position();
        double r = book(p) >= WIDE_AT ? 7 : 5;
        sl.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_CRASH.get(), SoundSource.PLAYERS, 3.0f, 1.0f);
        sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 3, 1.0, 0.2, 1.0, 0);
        Network.sendNear(sl, c, 96, FxPayload.at(FxPayload.MIDDLE_CRASH, c));
        Network.sendNear(sl, c, 96, FxPayload.at(FxPayload.MIDDLE_SHATTER, c));
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 0.5, c.z, 40, 1.5, 0.4, 1.5, 0.6);
        BlockState g = Ricardo.groundAt(sl, c);
        for (int i = 0; i < 14; i++) {
            double a = i / 14.0 * Math.PI * 2 + p.getRandom().nextDouble() * 0.4, rr = 1.4 + p.getRandom().nextDouble() * (r - 2.2);
            Vec3 at = MiddleSpawns.ground(sl, c.add(Math.cos(a) * rr, 0, Math.sin(a) * rr));
            if (Math.abs(at.y - c.y) > 2.5) continue;
            BlockState st = i % 4 == 0 ? g : i % 3 == 0 ? Blocks.BUDDING_AMETHYST.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState();
            Display.BlockDisplay d = rock(sl, at, st, (float) a, 0.45f + p.getRandom().nextFloat() * 0.4f, 0.45f + p.getRandom().nextFloat() * 0.45f);
            if (d != null) s.slabs.add(d);
        }
        for (LivingEntity e : victims(p, c, r, -2)) {
            int marks = s.marks.getOrDefault(e.getUUID(), 0);
            if (strike(p, e, punch(p, 20f) + 3f * marks, 1.1, 0.6)) pop(sl, e, true);
            s.marks.remove(e.getUUID());
        }
        sync(p);
    }

    // ------------------------------------------------------------------ blows

    static void swish(ServerLevel sl, ServerPlayer p, float pitch) {
        sl.playSound(null, p.getX(), p.getY() + 1, p.getZ(), com.slop.projectminecraft.registry.ModSounds.MID_SWISH.get(), SoundSource.PLAYERS, 0.9f, pitch);
    }

    static void pop(ServerLevel sl, LivingEntity e, boolean big) {
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
        Ricardo.ring(sl, Ricardo.MARK, c, big ? 0.9 : 0.55, big ? 16 : 10, 0);
        sl.sendParticles(big ? ParticleTypes.CRIT : ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, big ? 12 : 5, 0.2, 0.2, 0.2, 0.2);
        sl.playSound(null, c.x, c.y, c.z, (big ? com.slop.projectminecraft.registry.ModSounds.MID_HIT_BIG : com.slop.projectminecraft.registry.ModSounds.MID_HIT).get(), SoundSource.PLAYERS, 1.1f, big ? 1.0f : 0.9f + sl.random.nextFloat() * 0.2f);
    }

    static void fireKick(ServerPlayer p, ServerLevel sl, float dmg, double r) {
        for (LivingEntity e : victims(p, p.position(), r, -2)) if (strike(p, e, dmg, 0.8, 0.3)) e.igniteForSeconds(3);
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 c = p.position().add(0, 1.1, 0).add(f.scale(1.4));
        upright(sl, ParticleTypes.FLAME, c, f, 1.1, 26);
        sl.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        sl.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.MID_FIRE_KICK.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
        Network.sendNear(sl, c, 64, FxPayload.at(FxPayload.MIDDLE_KICK, c).to(f));
    }

    /** Particles round an upright ring facing {@code n} (horizontal). */
    static void upright(ServerLevel sl, net.minecraft.core.particles.ParticleOptions type, Vec3 c, Vec3 n, double r, int count) {
        Vec3 side = new Vec3(-n.z, 0, n.x);
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            Vec3 q = c.add(side.scale(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0);
            sl.sendParticles(type, q.x, q.y, q.z, 1, 0, 0, 0, 0.01);
        }
    }

    /** Foes within {@code r} of {@code c}; in front of them only when {@code cone} > -1 (the look's cosine). */
    static List<LivingEntity> victims(ServerPlayer p, Vec3 c, double r, double cone) {
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r, 3, r), e -> WildHuntKit.foeOf(p, e))) {
            Vec3 d = e.position().subtract(c).multiply(1, 0, 1);
            double len = d.length();
            if (len > r + e.getBbWidth() / 2) continue;
            if (cone > -1 && len > 0.6 && d.scale(1 / len).dot(f) < cone) continue;
            out.add(e);
        }
        return out;
    }

    static boolean strike(ServerPlayer p, LivingEntity e, float base, double push, double up) {
        e.invulnerableTime = 0;
        float dmg = base * Config.ID_DAMAGE.get().floatValue() * (1 + bookTier(p));
        if (!e.hurt(p.damageSources().playerAttack(p), dmg)) return false;
        // every one of his blows leaves them bleeding and burning (as in the game: Bleed and Burn on nearly every coin)
        com.slop.projectminecraft.abno.Bleed.add(e, base >= 12 ? 2 : 1, 5, 120);
        com.slop.projectminecraft.thumb.ThumbEffects.burn(e, base >= 12 ? 3 : 1, base >= 12 ? 2 : 1);
        Vec3 d = e.position().subtract(p.position()).multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : d.normalize();
        e.push(d.x * push, up, d.z * push);
        e.hurtMarked = true;
        return true;
    }

    @Nullable
    static LivingEntity nearest(ServerPlayer p, double r) {
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        for (LivingEntity e : victims(p, p.position(), r, -2)) {
            Vec3 d = e.position().subtract(p.position());
            double score = d.length() - d.normalize().dot(f) * 3;     // ahead of them first
            if (score < bd) {
                bd = score;
                best = e;
            }
        }
        return best;
    }

    /** Promised Suffering: the one with the most marks (yours, then their stacks in your Book), else the nearest. */
    @Nullable
    static LivingEntity mostMarked(ServerPlayer p, double r) {
        State s = state(p);
        LivingEntity best = null;
        int bm = 0;
        for (LivingEntity e : victims(p, p.position(), r, -2)) {
            int m = s.marks.getOrDefault(e.getUUID(), 0) + com.slop.projectminecraft.middle.VengeanceBook.stacks(p, e);
            if (m > bm) {
                bm = m;
                best = e;
            }
        }
        return best != null ? best : nearest(p, r);
    }

    // ------------------------------------------------------------------ the events

    /** Taking a hit as the Big Brother: less with Book stacks, much less in Payback's guard (and its shield, and the counter). */
    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !wearing(p)) return;
        State s = state(p);
        float amount = event.getAmount() * (1 - bookTier(p));
        Entity by = event.getSource().getEntity();
        if (s.skill == S_GUARD) {
            amount *= 0.4f;
            // (a hit that i-frames will throw away anyway, or their own, earns no shield and no counter)
            boolean real = p.invulnerableTime <= 10 && by != p;
            if (real && !s.shielded) {
                s.shielded = true;
                s.shieldPending = true;
            }
            p.level().playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_BLOCK.get(), SoundSource.PLAYERS, 1.1f, 1.0f);
            if (real && !s.countered && by instanceof LivingEntity) {
                s.countered = true;
                s.target = (LivingEntity) by;
                start(p, s, tier(p) >= 3 && tattoo(p) >= COUNTER_AT ? S_MINI : S_COUNTER);
            }
        }
        event.setAmount(amount);
    }

    /** A hit landed on them: a Book stack (once a second); at tier II the one who did it is marked, and kicked back for free. */
    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !wearing(p) || !p.isAlive() || event.getNewDamage() <= 0) return;
        State s = state(p);
        int now = now(p);
        if (s.shieldPending) {
            // Payback's shield: a quarter of what's missing now, a little more
            s.shieldPending = false;
            shieldRoom(p, true);
            p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), (p.getMaxHealth() - p.getHealth()) * 0.25f + 2));
        }
        if (now - s.lastHurt >= 20) {
            s.lastHurt = now;
            setBook(p, book(p) + 1);
        }
        if (tier(p) < 2 || !(event.getSource().getEntity() instanceof LivingEntity by) || by == p || !WildHuntKit.foeOf(p, by)) return;
        s.marks.merge(by.getUUID(), 1, (a, b) -> Math.min(MAX_MARKS, a + b));
        p.serverLevel().sendParticles(Ricardo.MARK, by.getX(), by.getY() + by.getBbHeight() + 0.3, by.getZ(), 6, 0.2, 0.1, 0.2, 0);
        if (s.skill == S_NONE && now >= s.ready[CD_RETALIATE] && by.distanceTo(p) < 4.5) {
            s.ready[CD_RETALIATE] = now + 60;
            s.countered = false;
            s.target = by;
            start(p, s, S_COUNTER);
        }
    }

    static final net.minecraft.resources.ResourceLocation SHIELD = com.slop.projectminecraft.ProjectMinecraft.id("middle_payback");

    /** Room for Payback's shield (absorption is capped by its own attribute, 0 unless something raises it). */
    static void shieldRoom(ServerPlayer p, boolean on) {
        var a = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION);
        if (a == null) return;
        if (on && !a.hasModifier(SHIELD))
            a.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(SHIELD, 20, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        else if (!on && a.hasModifier(SHIELD)) a.removeModifier(SHIELD);
    }

    /** The shield's room goes once the shield's spent (or they're not the Big Brother any more). */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0 && (p.getAbsorptionAmount() <= 0 || !wearing(p))) shieldRoom(p, false);
    }

    /** Kills feed the Tattoo; an ally or pet dying near them feeds both. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) return;
        if (event.getSource().getEntity() instanceof ServerPlayer p && wearing(p) && dead != p) {
            State s = state(p);
            setTattoo(p, tattoo(p) + (s.skill == S_COUPONS || s.skill == S_MINI ? 2 : 1));
        }
        boolean friend = dead instanceof Player || dead instanceof OwnableEntity o && o.getOwnerUUID() != null;
        if (!friend) return;
        for (ServerPlayer p : ((ServerLevel) dead.level()).getPlayers(q -> q != dead && wearing(q) && q.distanceTo(dead) < 16)) {
            if (dead instanceof OwnableEntity o && !(dead instanceof Player) && !p.getUUID().equals(o.getOwnerUUID())) continue;
            setTattoo(p, tattoo(p) + 1);
            setBook(p, book(p) + 3);
        }
    }

    public static final String ROCK_TAG = "projectminecraft_kit_rock";

    /** A move's rocks saved with the world mid-move (a crash, the server stopping) don't come back. */
    @SubscribeEvent
    public static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.loadedFromDisk() && event.getEntity().getTags().contains(ROCK_TAG)) event.setCanceled(true);
    }

    /** The shards grow the tick after they're spawned (so clients see them burst up). */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (GROW.isEmpty()) return;
        for (Display.BlockDisplay d : GROW) if (d.isAlive()) Ricardo.shard(d, d.getPersistentData().getFloat("mid_size"), 3);
        GROW.clear();
    }

    // ------------------------------------------------------------------ tours

    public static String debug(ServerPlayer p) {
        State s = state(p);
        return "skill " + s.skill + " t " + s.t + " tattoo " + tattoo(p) + " book " + book(p) + " tier " + tier(p) + " marks " + s.marks.size();
    }

    public static byte skill(ServerPlayer p) {
        return state(p).skill;
    }

    public static void tourReady(ServerPlayer p) {
        java.util.Arrays.fill(state(p).ready, 0);
        sync(p);
    }

    /** (Commands: Vengeance Tattoo and Book stacks; -1 as they are.) */
    public static void stacks(ServerPlayer p, int tattoo, int book) {
        CompoundTag t = Identity.data(p);
        tourSetup(p, tier(p), tattoo < 0 ? t.getInt("m_tattoo") : tattoo, book < 0 ? t.getInt("m_book") : book);
    }

    public static void tourSetup(ServerPlayer p, int tier, int tattoo, int book) {
        CompoundTag t = Identity.data(p).copy();
        t.putInt("tier" + Identity.MIDDLE, tier);
        t.putInt("m_tattoo", tattoo);
        t.putInt("m_book", book);
        Identity.save(p, t);
        sync(p);
    }
}
