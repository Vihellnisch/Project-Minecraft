package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.apocalypse.ApocalypseServer;
import com.slop.projectminecraft.apocalypse.Stasis;
import com.slop.projectminecraft.index.Blades;
import com.slop.projectminecraft.index.IndexEffects;
import com.slop.projectminecraft.index.Proxy;
import com.slop.projectminecraft.network.DistortPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Index Messenger distorted (tier III, after what's left of Yan in Ruina). At nine of Grace the blow that would have broken the
 * Identity does this instead, once in five minutes: a scene (TURN), then 40 seconds of it at full health (OUT), with no slips.
 * <ul>
 * <li>Swing: Flurry of Fists. The claws by turns: right, left, then both of them down.</li>
 * <li>Right-click: Compress and Lock. One palm has them flat, the other shuts on them: 3 Erosion, and their next blow is no blow.</li>
 * <li>B: Endure. Both hands shut round them, 3 seconds: hardly anything gets in.</li>
 * <li>Sneak + right-click, ten seconds in: the Distorted Blade, a scene (ENDING), by how eroded each of them is.</li>
 * </ul>
 * Out of time, the blade falls by itself if there's a foe by; beaten, it doesn't. Either way (BACK) they're the human Messenger again, with
 * four hearts, no Grace and the sword shut. How it's drawn, and both scenes' camera: client/identity/DistortClient, DistortScenes.
 */
public final class DistortForm {
    private DistortForm() {}

    public static final byte NONE = 0, TURN = 1, OUT = 2, ENDING = 3, BACK = 4;
    public static final byte M_NONE = 0, M_RIGHT = 1, M_LEFT = 2, M_BOTH = 3, M_LOCK = 4, M_ENDURE = 5;
    /** The change: when they've burst, when the padlock shuts on the face, when the hands come up out of the floor, the end. */
    public static final int T_BURST = 28, T_LOCK = 50, T_HANDS = 54, T_LEN = 90;
    /** The ending: the hands have them, the blade's called, it drops, it lands, the form's gone; and getting up after. */
    public static final int E_HELD = 14, E_CALL = 30, E_DROP = 52, E_LAND = 62, E_OFF = 84, B_LEN = 34;
    public static final int LASTS = 800, SOONEST = 200, AGAIN = 6000;
    /** Each move: how long, when it lands, from when the next may take over. */
    public static final int[] LAST = {0, 15, 15, 24, 38, 60}, LANDS = {0, 7, 7, 10, 12, 0};
    static final int[] NEXT = {0, 9, 9, 16};
    public static final int SHUTS = 24;
    static final int CD_LOCK = 140, CD_ENDURE = 240, COMBO = 16;
    static final double REACH = 7.5, FAR = 20;
    public static final double BLADE_R = 5.5;
    static final float HEARTS = 8, TOUGH = 0.7f, ENDURED = 0.08f;
    static final int NEED = IndexSlips.GRACE;

    static final class Form {
        byte phase, move;
        int t, m, left, lockAt, endureAt, next, nextUntil;
        boolean queued;
        @Nullable LivingEntity target;
        Vec3 spot = Vec3.ZERO;
    }

    static final Map<UUID, Form> ON = new HashMap<>();
    /** When it can happen to them again (server ticks). */
    static final Map<UUID, Integer> READY = new HashMap<>();

    static void clearStatics() {
        ON.clear();
        READY.clear();
    }

    /** Any part of it (getting up after it too). */
    public static boolean on(Player p) {
        return ON.containsKey(p.getUUID());
    }

    static int wait(ServerPlayer p) {
        return Math.max(0, READY.getOrDefault(p.getUUID(), 0) - IndexKit.now(p));
    }

    // ------------------------------------------------------------------ telling clients

    public static DistortPayload look(ServerPlayer p) {
        Form f = ON.get(p.getUUID());
        if (f == null) return new DistortPayload(p.getId(), NONE, 0, M_NONE, 0, -1, wait(p), 0, 0, 0, Vec3.ZERO);
        int now = IndexKit.now(p);
        return new DistortPayload(p.getId(), f.phase, f.t, f.move, f.m, f.target == null ? -1 : f.target.getId(), f.left, Math.max(0, f.lockAt - now), Math.max(0, f.endureAt - now),
                Math.max(0, f.left - (LASTS - SOONEST)), f.spot);
    }

    static void sync(ServerPlayer p) {
        Network.sendTracking(p, look(p));
    }

    // ------------------------------------------------------------------ into it

    /** A blow that would break them out of the Identity: false if it does. */
    static boolean denies(ServerPlayer p, DamageSource by) {
        if (by.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        Form f = ON.get(p.getUUID());
        if (f != null) {
            if (f.phase == OUT) {
                back(p, f);
                IndexKit.say(p, Component.translatable("message.projectminecraft.index_kit.beaten").withStyle(ChatFormatting.GRAY));
            } else p.setHealth(Math.max(1, p.getHealth()));
            return true;
        }
        if (IndexSlips.grace(p) < NEED || IndexKit.tier(p) < 3 || wait(p) > 0) return false;
        begin(p);
        com.slop.projectminecraft.index.IndexAdvancements.grant(p, "distort");
        return true;
    }

    public static void begin(ServerPlayer p) {
        IndexKit.tourReady(p, 0, false);                          // (whatever they were doing, and the lock)
        IndexSlips.broken(p);
        IndexSlips.clear(p);
        p.stopRiding();
        p.clearFire();
        p.setHealth(p.getMaxHealth());
        Form f = new Form();
        f.phase = TURN;
        f.left = LASTS;
        f.spot = p.position();
        ON.put(p.getUUID(), f);
        READY.put(p.getUUID(), IndexKit.now(p) + AGAIN);
        ApocalypseServer.protect(p, T_LEN + 10);
        IndexKit.sound(p, ModSounds.INDEX_UNRAVEL.get(), 1.6f, 1f);
        IndexKit.sync(p);
        sync(p);
    }

    private static void turning(ServerPlayer p, Form f, ServerLevel sl) {
        still(p);
        Vec3 at = p.position();
        if (f.t < T_BURST) {
            if (f.t % 5 == 0) IndexKit.sound(p, ModSounds.INDEX_CHAIN_SNAP.get(), 0.6f, 0.8f + f.t * 0.01f);
            double a = f.t * 0.9;
            sl.sendParticles(ParticleTypes.SQUID_INK, at.x + Math.cos(a) * 1.1, at.y + 0.15, at.z + Math.sin(a) * 1.1, 4, 0.2, 0.1, 0.2, 0.03);
        }
        if (f.t == T_BURST) {
            Blades.fx(sl, Blades.FX_FLASH, at.add(0, 1.4, 0), at, 4);
            Blades.shake(sl, at, 24, 0.7);
            IndexKit.sound(p, ModSounds.INDEX_BORN.get(), 1.6f, 1.05f);
            sl.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.4, at.z, 40, 0.9, 0.3, 0.9, 0.12);
            // (room to stand in: nobody's hurt by it)
            for (LivingEntity e : Blades.round(sl, at, 4.5, 4, e -> WildHuntKit.foeOf(p, e))) com.slop.projectminecraft.ring.Rufo.throwBack(e, PinkyKit.flat(e.position().subtract(at)), 1.1, 0.3);
        }
        if (f.t == T_LOCK) {
            IndexKit.sound(p, ModSounds.INDEX_PADLOCK.get(), 1.6f, 1f);
            Blades.shake(sl, at, 12, 0.35);
        }
        if (f.t == T_HANDS) IndexKit.sound(p, ModSounds.INDEX_HANDS.get(), 1.6f, 1f);
        if (f.t == T_HANDS + 12) {
            IndexKit.sound(p, ModSounds.INDEX_PALM.get(), 1.1f, 1f);
            Blades.shake(sl, at, 16, 0.4);
        }
        if (f.t < T_LEN) return;
        f.phase = OUT;
        f.t = 0;
        sync(p);
    }

    /** Nobody walks through a scene. */
    private static void still(ServerPlayer p) {
        Vec3 v = p.getDeltaMovement();
        if (v.horizontalDistanceSqr() < 1e-4) return;
        p.setDeltaMovement(0, Math.min(0, v.y), 0);
        p.hurtMarked = true;
    }

    // ------------------------------------------------------------------ the controls

    @Nullable
    private static Form ready(ServerPlayer p) {
        Form f = ON.get(p.getUUID());
        return f != null && f.phase == OUT && p.isAlive() && !p.isSpectator() ? f : null;
    }

    static void swing(ServerPlayer p) {
        Form f = ready(p);
        if (f == null) return;
        if (f.move == M_ENDURE) stop(p, f);
        if (f.move == M_NONE) fist(p, f);
        else if (f.move <= M_BOTH) f.queued = f.m >= 2;
    }

    private static void fist(ServerPlayer p, Form f) {
        int n = IndexKit.now(p) < f.nextUntil ? f.next : 0;
        start(p, f, (byte) (M_RIGHT + n), ahead(p, REACH));
        f.next = (n + 1) % 3;
        IndexKit.sound(p, ModSounds.INDEX_FIST.get(), 1f, n == 2 ? 0.95f : 1.15f);
    }

    static void use(ServerPlayer p, boolean sneaking) {
        Form f = ready(p);
        if (f == null) return;
        if (f.move == M_ENDURE || f.move != M_NONE && f.move <= M_BOTH && f.m >= NEXT[f.move]) stop(p, f);
        if (f.move != M_NONE) return;
        int now = IndexKit.now(p);
        if (sneaking) {
            int early = f.left - (LASTS - SOONEST);
            LivingEntity on = seen(p, MiddleKit.nearest(p, FAR));
            if (early > 0) cooling(p, early);
            else if (on == null) nobody(p);
            else ending(p, f, on);
            return;
        }
        if (f.lockAt > now) {
            cooling(p, f.lockAt - now);
            return;
        }
        LivingEntity on = seen(p, MiddleKit.nearest(p, 11));
        if (on == null) {
            nobody(p);
            return;
        }
        f.lockAt = now + CD_LOCK;
        start(p, f, M_LOCK, on);
        IndexKit.sound(p, ModSounds.INDEX_HANDS.get(), 1.1f, 1.15f);
    }

    static void endure(ServerPlayer p) {
        Form f = ready(p);
        if (f == null || f.move == M_LOCK || f.move == M_ENDURE) return;
        int now = IndexKit.now(p);
        if (f.endureAt > now) {
            cooling(p, f.endureAt - now);
            return;
        }
        f.endureAt = now + CD_ENDURE;
        start(p, f, M_ENDURE, null);
        IndexKit.sound(p, ModSounds.INDEX_ENDURE.get(), 1.3f, 1f);
        Blades.fx(p.serverLevel(), Proxy.FX_RING, p.position().add(0, 1.2, 0), p.position(), 2.2);
    }

    private static void cooling(ServerPlayer p, int left) {
        IndexKit.say(p, Component.translatable("message.projectminecraft.middle_kit.cooldown", (left + 19) / 20).withStyle(ChatFormatting.GRAY));
    }

    private static void nobody(ServerPlayer p) {
        IndexKit.say(p, Component.translatable("message.projectminecraft.index_kit.distort.nobody").withStyle(ChatFormatting.GRAY));
    }

    @Nullable
    private static LivingEntity seen(ServerPlayer p, @Nullable LivingEntity e) {
        return e != null && p.hasLineOfSight(e) ? e : null;
    }

    /** Whoever's before them, or right by them. */
    @Nullable
    private static LivingEntity ahead(ServerPlayer p, double r) {
        LivingEntity e = seen(p, MiddleKit.nearest(p, r));
        if (e == null) return null;
        Vec3 d = e.position().subtract(p.position()).multiply(1, 0, 1);
        return d.length() < 2.5 || d.normalize().dot(IndexKit.look(p)) > 0.2 ? e : null;
    }

    private static void start(ServerPlayer p, Form f, byte move, @Nullable LivingEntity target) {
        f.move = move;
        f.m = 0;
        f.queued = false;
        f.target = target;
        sync(p);
    }

    private static void stop(ServerPlayer p, Form f) {
        f.move = M_NONE;
        f.m = 0;
        f.queued = false;
        f.target = null;
        sync(p);
    }

    // ------------------------------------------------------------------ every tick

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Form f = ON.get(p.getUUID());
        if (f == null) return;
        if (!IndexKit.wearing(p) || !p.isAlive() || p.isSpectator()) {
            clear(p);
            return;
        }
        ServerLevel sl = p.serverLevel();
        p.resetFallDistance();
        f.t++;
        if (f.target != null && (!f.target.isAlive() || f.target.level() != sl)) f.target = null;
        switch (f.phase) {
            case TURN -> turning(p, f, sl);
            case OUT -> {
                f.left--;
                if (f.move != M_NONE) move(p, f, sl);
                if (f.left > 0 || f.move == M_LOCK && f.left > -LAST[M_LOCK]) return;
                LivingEntity on = null;
                for (LivingEntity e : MiddleKit.victims(p, p.position(), FAR, -2))
                    if (IndexSlips.quarrel(p, e) && p.hasLineOfSight(e) && (on == null || e.distanceToSqr(p) < on.distanceToSqr(p))) on = e;
                if (on != null) ending(p, f, on);
                else back(p, f);
            }
            case ENDING -> falling(p, f, sl);
            default -> {
                if (f.t >= B_LEN) {
                    ON.remove(p.getUUID());
                    sync(p);
                }
            }
        }
    }

    /** Where a fist goes: at them, or as far out as it goes with nobody there. */
    private static Vec3 at(ServerPlayer p, Form f) {
        if (f.target != null && f.target.distanceTo(p) < REACH + 3) return f.target.position();
        return p.position().add(IndexKit.look(p).scale(4.2));
    }

    private static void move(ServerPlayer p, Form f, ServerLevel sl) {
        f.m++;
        IndexKit.State s = IndexKit.state(p);
        if (f.m == LANDS[f.move] && f.move <= M_BOTH) {
            boolean both = f.move == M_BOTH;
            Vec3 at = at(p, f), dir = PinkyKit.flat(at.subtract(p.position()));
            boolean any = hit(p, s, sl, at, both ? 2.8 : 2.1, both ? 12 : 7, both ? 1 : 0, dir.scale(both ? 0.5 : 0.35), both ? 0.38 : 0.12);
            boom(p, sl, at, both ? 2.6 : 0, both ? 0.4 : 0.2);
            if (any) IndexKit.sound(p, ModSounds.INDEX_CLAW.get(), 1f, both ? 0.9f : 1.05f);
        }
        if (f.move == M_LOCK) {
            Vec3 at = at(p, f);
            if (f.m == LANDS[M_LOCK]) {
                hit(p, s, sl, at, 2.4, 6, 0, Vec3.ZERO, 0);
                boom(p, sl, at, 2.6, 0.45);
            }
            // (under the palm: they go nowhere)
            if (f.m >= LANDS[M_LOCK] && f.m < SHUTS && f.target != null) {
                f.target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 6, 6, false, false));
                f.target.setDeltaMovement(0, Math.min(0, f.target.getDeltaMovement().y), 0);
                f.target.hurtMarked = true;
            }
            if (f.m == SHUTS) {
                s.hit.clear();
                if (f.target != null && f.target.distanceTo(p) < 16 && IndexKit.strike(p, s, f.target, 10, 3, IndexKit.S_NONE)) {
                    f.target.addEffect(new MobEffectInstance(IndexEffects.LOCKED, 200));
                    Blades.fx(sl, Proxy.FX_BURST, f.target.getBoundingBox().getCenter(), at, 1.8);
                    sl.playSound(null, f.target.blockPosition(), ModSounds.INDEX_LOCK.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 1f);
                }
                IndexKit.sound(p, ModSounds.INDEX_CLAW.get(), 1.1f, 0.85f);
                Blades.shake(sl, at, 10, 0.3);
            }
        }
        if (f.move <= M_BOTH && f.queued && f.m >= NEXT[f.move]) {
            f.nextUntil = IndexKit.now(p) + 1;
            fist(p, f);
        } else if (f.m >= LAST[f.move]) {
            if (f.move <= M_BOTH) f.nextUntil = IndexKit.now(p) + COMBO;
            stop(p, f);
        }
    }

    /** Everyone by {@code at} they can see. */
    private static boolean hit(ServerPlayer p, IndexKit.State s, ServerLevel sl, Vec3 at, double r, float base, int erosion, Vec3 push, double up) {
        s.hit.clear();
        boolean any = false;
        for (LivingEntity e : Blades.round(sl, at, r, 3.4, e -> WildHuntKit.foeOf(p, e) && p.hasLineOfSight(e))) {
            if (!IndexKit.strike(p, s, e, base, erosion, IndexKit.S_NONE)) continue;
            any = true;
            if (push.lengthSqr() > 0) com.slop.projectminecraft.ring.Rufo.throwBack(e, push.normalize(), push.length(), up);
        }
        return any;
    }

    /** The floor feels it; {@code ring}: how far it cracks. */
    private static void boom(ServerPlayer p, ServerLevel sl, Vec3 at, double ring, double trauma) {
        sl.playSound(null, at.x, at.y, at.z, ModSounds.INDEX_PALM.get(), net.minecraft.sounds.SoundSource.PLAYERS, ring > 0 ? 1.3f : 0.7f, ring > 0 ? 1f : 1.2f);
        Blades.shake(sl, at, 14, trauma);
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z))), at.x, at.y + 0.1, at.z, ring > 0 ? 44 : 14, 0.9, 0.1, 0.9, 0.2);
        if (ring > 0) Blades.fx(sl, Proxy.FX_SLAM_BLUE, at.add(0, 0.06, 0), at, ring);
    }

    // ------------------------------------------------------------------ the ending

    private static void ending(ServerPlayer p, Form f, LivingEntity on) {
        ServerLevel sl = p.serverLevel();
        stop(p, f);
        f.phase = ENDING;
        f.t = 0;
        f.left = 0;
        f.target = on;
        Vec3 from = on.position().add(0, 0.5, 0);
        f.spot = sl.clip(new ClipContext(from, from.subtract(0, 12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, on)).getLocation();
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, on.getEyePosition());
        ApocalypseServer.protect(p, E_OFF + B_LEN + 10);
        Stasis.holdOne(sl, on, E_LAND + 2);
        IndexKit.sound(p, ModSounds.INDEX_HANDS.get(), 1.6f, 0.9f);
        sync(p);
    }

    private static void falling(ServerPlayer p, Form f, ServerLevel sl) {
        still(p);
        Vec3 at = f.spot;
        if (f.t == E_HELD) {
            IndexKit.sound(p, ModSounds.INDEX_LOCK.get(), 1.6f, 0.85f);
            Blades.shake(sl, at, 12, 0.3);
        }
        if (f.t == E_CALL) IndexKit.sound(p, ModSounds.INDEX_BRAND.get(), 1.6f, 0.9f);
        if (f.t == E_LAND - Blades.BLADE_T) sl.playSound(null, at.x, at.y + 4, at.z, ModSounds.INDEX_BLADE_CALL.get(), net.minecraft.sounds.SoundSource.PLAYERS, 2f, 1f);
        if (f.t == E_LAND) {
            if (f.target != null) Stasis.release(f.target);
            IndexKit.State s = IndexKit.state(p);
            s.hit.clear();
            List<LivingEntity> on = Blades.round(sl, at, BLADE_R, 7, e -> WildHuntKit.foeOf(p, e));
            if (f.target != null && !on.contains(f.target) && !(f.target instanceof Player)) on.add(f.target);
            for (LivingEntity e : on) {
                if (!IndexKit.strike(p, s, e, 30 + 4 * IndexEffects.erosion(e), 0, IndexKit.S_NONE)) continue;
                com.slop.projectminecraft.ring.Rufo.throwBack(e, PinkyKit.flat(e.position().subtract(at)), 0.7, 0.45);
            }
            sl.playSound(null, at.x, at.y, at.z, ModSounds.INDEX_BLADE_END.get(), net.minecraft.sounds.SoundSource.PLAYERS, 2.4f, 1f);
            Blades.shake(sl, at, 40, 1);
            Blades.fx(sl, Proxy.FX_SLAM_BLUE, at.add(0, 0.06, 0), at, BLADE_R);
            Blades.fx(sl, Blades.FX_FLASH, at.add(0, 1.2, 0), at, 5);
            sl.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.3, at.z, 90, 2.4, 0.3, 2.4, 0.16);
        }
        if (f.t >= E_OFF) back(p, f);
    }

    // ------------------------------------------------------------------ out of it

    /** The human Messenger again, on one knee: four hearts, no Grace, the sword shut. */
    private static void back(ServerPlayer p, Form f) {
        ServerLevel sl = p.serverLevel();
        boolean scene = f.phase == ENDING;
        if (f.target != null) Stasis.release(f.target);
        f.phase = BACK;
        f.move = M_NONE;
        f.t = f.m = f.left = 0;
        f.target = null;
        f.spot = p.position();
        p.setHealth(Math.min(p.getMaxHealth(), HEARTS));
        IndexSlips.broken(p);
        ApocalypseServer.protect(p, B_LEN + 10);
        if (!scene) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, B_LEN - 10, 5, false, false));
        Vec3 at = p.position();
        Blades.fx(sl, Blades.FX_FLASH, at.add(0, 1.2, 0), at, 2.5);
        sl.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.3, at.z, 30, 0.8, 0.2, 0.8, 0.06);
        IndexKit.sound(p, ModSounds.INDEX_PADLOCK_OPEN.get(), 1.5f, 1.1f);
        IndexKit.sync(p);
        sync(p);
    }

    /** Another Identity, their own self, a portal, logged out: gone at once, and nobody keeps the health it gave them. */
    static void clear(ServerPlayer p) {
        Form f = ON.remove(p.getUUID());
        if (f == null) return;
        if (f.target != null) Stasis.release(f.target);
        ApocalypseServer.unprotect(p);
        if (p.isAlive() && f.phase != BACK) p.setHealth(Math.min(p.getHealth(), HEARTS));
        sync(p);
    }

    // ------------------------------------------------------------------ being hit

    /** What gets through of a blow, of 1. */
    static float through(ServerPlayer p) {
        Form f = ON.get(p.getUUID());
        return f == null || f.phase != OUT ? 1 : f.move == M_ENDURE ? ENDURED : TOUGH;
    }

    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Form f = ON.get(p.getUUID());
        if (f == null) return;
        if (f.phase != OUT || f.move == M_ENDURE) e.setCanceled(true);
        else e.setStrength(e.getStrength() * 0.4f);
    }

    // ------------------------------------------------------------------ commands and tours

    /** It can happen again now. */
    public static void rested(ServerPlayer p) {
        READY.remove(p.getUUID());
        sync(p);
    }

    /** (Tours: out of it, whatever's left of it.) */
    public static void clearForTour(ServerPlayer p) {
        clear(p);
        rested(p);
    }

    /** (Tours: everything ready, so many ticks of it left.) */
    public static void tourLeft(ServerPlayer p, int left) {
        Form f = ON.get(p.getUUID());
        if (f == null) return;
        f.left = left;
        f.lockAt = f.endureAt = f.nextUntil = 0;
        if (f.phase == OUT) stop(p, f);
    }

    /** What it's at: the part, the move, ticks left, ticks till there can be another. */
    public static int[] tourState(ServerPlayer p) {
        Form f = ON.get(p.getUUID());
        return new int[]{f == null ? NONE : f.phase, f == null ? 0 : f.move, f == null ? 0 : f.left, wait(p)};
    }
}
