package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.Bleed;
import com.slop.projectminecraft.abno.siltcurrent.SiltEffects;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.network.RingKitPayload;
import com.slop.projectminecraft.ring.FauvistStudent;
import com.slop.projectminecraft.ring.Membership;
import com.slop.projectminecraft.ring.RingEffects;
import com.slop.projectminecraft.ring.Rufo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Ring Fauvist Docent's kit (Phase 6 of the Ring): Rufo's bear arm is the weapon (Rufo's Claw, bound, drawn as the arm itself),
 * and her own keyframes (RufoAnim) are played at the player's speed. After Rodion's Ring ID in Limbus (World of the Ring Fauvists):
 * <ul>
 * <li>Swing: Vehement Overpainting, a dash through them (Bleed, Sinking, Rouge); 4+ kinds of harm on them and it comes back through.</li>
 * <li>Right-click: Expression of Primary Colors, a rising claw (Bleed, Rouge), then down into the floor along to them (Sinking,
 * 3 Bleu; Touche Hardie at 5+ kinds).</li>
 * <li>Sneak + right-click: Le Fauvisme - Déchaînement Brutal, threads bitten into the arm, a giant punch, a spin, a dash through
 * with the paw out and a last rake. At tier III with 6+ kinds on them it's Burst Forth the Pulsing Crimson under Your Skin
 * instead: the wolf mask on, four dashes through everyone near, the last coin at all of them.</li>
 * <li>B: Trimming the Medium, a counter stance; struck, a leap and two cuts back (or Critique if they carry 3+ kinds: through
 * them, standing calm behind them as the cuts land late).</li>
 * </ul>
 * Couleurs Sauvages (RingEffects): Rouge, Bleu and Touche Hardie together run into Palette Vibrante, which your blows read. Tier II:
 * Mentorship, your tamed animals, allies and (a member in good standing) Students near you hit harder.
 */
public final class RingKit {
    private RingKit() {}

    public static final byte S_NONE = 0, S_OVERPAINT = 1, S_PRIMARY = 2, S_BRUTAL = 3, S_BURST = 4, S_GUARD = 5, S_TRIM = 6, S_CRITIQUE = 7;
    /** Each move: Rufo's anim keys it plays from and to, and its speed (a key at k lands {@code (k - from) / speed} ticks in). */
    public static final int OV_FROM = 8, OV_TO = 50, PR_FROM = 9, PR_TO = 52, BRUTAL_K = 78, TRIM_K = 34, CR_FROM = 6, CR_TO = 76, BU_TO = 166;
    public static final float SP_OV = 1.8f, SP_PR = 1.5f, SP_BRUTAL = 1.3f, SP_TRIM = 1.2f, SP_CR = 1.3f, SP_BU = 1.4f;
    /** Déchaînement Brutal's keys (RufoAnim.BRUTAL, after Rodion's S3): the threads to the swell, the punch, the spin, the dash, the rake. */
    public static final int BR_SWELL = 4, BR_GIANT = 20, BR_PUNCH = 28, BR_SPIN = 41, BR_DASH = 52, BR_LAST = 62;
    /** Trimming the Medium's (RufoAnim.TRIM, Rodion's S5): the leap, the cut down, the spinning cut. */
    public static final int TR_LEAP = 2, TR_HIT1 = 9, TR_HIT2 = 16;
    public static final int GUARD_T = 30;
    /** Kinds of harm on the foe for Burst Forth (Palette Vibrante counts three: Overpainting, Primary Colors, then Brutal's Touche gets there). */
    public static final int BURST_KINDS = 5;
    static final int CD_PRIMARY = 0, CD_BRUTAL = 1, CD_BURST = 2, CD_GUARD = 3;
    static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.82f, 0.06f, 0.1f), 1.5f),
            BLUE = new DustParticleOptions(new Vector3f(0.18f, 0.32f, 0.86f), 1.4f), WHITE = new DustParticleOptions(new Vector3f(1f, 1f, 1f), 1.4f),
            GOLD = new DustParticleOptions(new Vector3f(1f, 0.82f, 0.36f), 1.3f), THREAD = new DustParticleOptions(new Vector3f(0.9f, 0.08f, 0.12f), 0.6f);

    static final class State {
        byte skill;
        int t;
        final int[] ready = new int[4];
        @Nullable LivingEntity target;
        /** A dash under way: its velocity and the ticks left of it. */
        Vec3 fly = Vec3.ZERO;
        int flyLeft;
        boolean countered;
        final Set<UUID> hit = new HashSet<>();
        /** (Critique: everyone it passed through. Burst Forth: who's next for a dash.) */
        final List<UUID> marked = new ArrayList<>();
        /** Burst Forth's cutscene under way. */
        @Nullable RingBurst burst;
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
        return Identity.active(p) == Identity.RING;
    }

    public static int tier(Player p) {
        return Identity.tier(p, Identity.RING);
    }

    // ------------------------------------------------------------------ telling clients

    public static void sync(ServerPlayer p) {
        State s = state(p);
        int now = now(p);
        Network.sendTo(p, new RingKitPayload(p.getId(), s.skill, (byte) tier(p), Math.max(0, s.ready[CD_PRIMARY] - now),
                Math.max(0, s.ready[CD_BRUTAL] - now), Math.max(0, s.ready[CD_BURST] - now), Math.max(0, s.ready[CD_GUARD] - now)));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(p, lookOf(p));
    }

    public static RingKitPayload lookOf(Player p) {
        State s = STATES.get(p.getUUID());
        return new RingKitPayload(p.getId(), s == null ? S_NONE : s.skill, (byte) tier(p), 0, 0, 0, 0);
    }

    // ------------------------------------------------------------------ the controls

    static boolean ready(ServerPlayer p) {
        return wearing(p) && p.isAlive() && !p.isSpectator() && Identity.bound(p.getMainHandItem());
    }

    /** The swing: Vehement Overpainting. */
    public static void swing(ServerPlayer p) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill == S_GUARD) finish(p, s);
        if (s.skill != S_NONE) return;
        start(p, s, S_OVERPAINT);
    }

    /** Right-click: Expression of Primary Colors; sneaking, Déchaînement Brutal (Burst Forth at tier III on a well-painted foe). */
    public static void use(ServerPlayer p, boolean sneaking) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill == S_GUARD) finish(p, s);
        if (s.skill != S_NONE) return;
        int now = now(p);
        if (!sneaking) {
            if (now < s.ready[CD_PRIMARY]) deny(p, s.ready[CD_PRIMARY] - now);
            else {
                s.ready[CD_PRIMARY] = now + 100;
                start(p, s, S_PRIMARY);
            }
            return;
        }
        LivingEntity on = MiddleKit.nearest(p, 12);
        if (tier(p) >= 3 && on != null && RingEffects.kinds(on) >= BURST_KINDS && now >= s.ready[CD_BURST]) {
            s.ready[CD_BURST] = now + 600;
            s.ready[CD_BRUTAL] = Math.max(s.ready[CD_BRUTAL], now + 120);
            start(p, s, S_BURST);
            s.target = on;
            s.burst = RingBurst.begin(p, on);
            com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "ring/burst");
            p.displayClientMessage(Component.translatable("message.projectminecraft.ring_kit.burst").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (now < s.ready[CD_BRUTAL]) deny(p, s.ready[CD_BRUTAL] - now);
        else {
            s.ready[CD_BRUTAL] = now + 240;
            start(p, s, S_BRUTAL);
            s.target = on;
        }
    }

    /** B: Trimming the Medium, the counter stance. */
    public static void guard(ServerPlayer p) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill != S_NONE && s.skill != S_OVERPAINT) return;
        int now = now(p);
        if (now < s.ready[CD_GUARD]) {
            deny(p, s.ready[CD_GUARD] - now);
            return;
        }
        s.ready[CD_GUARD] = now + 140;
        s.countered = false;
        start(p, s, S_GUARD);
        sound(p, ModSounds.RING_COUNTER.get(), 1.2f, 0.8f);
    }

    static void deny(ServerPlayer p, int ticks) {
        p.displayClientMessage(Component.translatable("message.projectminecraft.middle_kit.cooldown", (ticks + 19) / 20).withStyle(ChatFormatting.GRAY), true);
    }

    static void start(ServerPlayer p, State s, byte skill) {
        s.skill = skill;
        s.t = 0;
        s.hit.clear();
        s.marked.clear();
        s.flyLeft = 0;
        if (skill != S_TRIM && skill != S_CRITIQUE) s.target = null;
        sync(p);
    }

    static void finish(ServerPlayer p, State s) {
        s.skill = S_NONE;
        s.t = 0;
        s.target = null;
        s.flyLeft = 0;
        s.marked.clear();
        if (s.burst != null) {
            RingBurst b = s.burst;
            s.burst = null;
            b.end(p, p.isAlive());
        }
        sync(p);
    }

    /** Changed back, died, logged out, a portal: nothing left going. */
    static void reset(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        finish(p, s);
    }

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) reset(p);
    }

    // ------------------------------------------------------------------ the moves

    /** Where key {@code key} of a move played from {@code from} at {@code speed} lands, in the player's ticks. */
    static int beat(int key, int from, float speed) {
        return Math.round((key - from) / speed);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        if (wearing(p) && p.isAlive() && tier(p) >= 2 && p.tickCount % 40 == 0) mentor(p);
        if (s.skill == S_NONE) return;
        if (!wearing(p) || !p.isAlive() || p.isSpectator()) {
            reset(p);
            return;
        }
        s.t++;
        if (s.target != null && (!s.target.isAlive() || s.target.level() != p.level())) s.target = null;
        p.resetFallDistance();
        ServerLevel sl = p.serverLevel();
        if (s.flyLeft > 0) {
            p.setDeltaMovement(s.fly.x, Math.min(p.getDeltaMovement().y, 0.02), s.fly.z);
            p.hurtMarked = true;
            if (--s.flyLeft == 0) {
                p.setDeltaMovement(p.getDeltaMovement().multiply(0.15, 1, 0.15));
                p.hurtMarked = true;
            }
        }
        switch (s.skill) {
            case S_OVERPAINT -> overpaint(p, s, sl);
            case S_PRIMARY -> primary(p, s, sl);
            case S_BRUTAL -> brutal(p, s, sl);
            case S_BURST -> burst(p, s, sl);
            case S_GUARD -> {
                if (s.t % 4 == 0) sl.sendParticles(GOLD, p.getX(), p.getY() + 1.1, p.getZ(), 2, 0.35, 0.4, 0.35, 0);
                if (s.t >= GUARD_T) finish(p, s);
            }
            case S_TRIM -> trim(p, s, sl);
            case S_CRITIQUE -> critique(p, s, sl);
            default -> finish(p, s);
        }
    }

    /** Vehement Overpainting (Rodion's S1): low, a dash clean through them, crouched past them; at 4+ kinds, turned and back through. */
    static void overpaint(ServerPlayer p, State s, ServerLevel sl) {
        int go = beat(15, OV_FROM, SP_OV), back = beat(36, OV_FROM, SP_OV);
        if (s.t == 1) s.target = MiddleKit.nearest(p, 7);
        if (s.t == go) {
            dashThrough(p, s, 2.5, 4, 7);
            sound(p, ModSounds.RING_DASH.get(), 1f, 1.1f);
        }
        if (s.t >= go && s.t <= go + 4) path(p, s, sl, 6, 0.05f, 0.15f, 1, 0, 1, 1, false);
        if (s.t == back - 2) {
            boolean again = s.target != null && RingEffects.kinds(s.target) >= 4;
            if (!again) {
                finish(p, s);           // (no coin to reuse: back to the stance, crouched past them)
                return;
            }
            face(p, s);
        }
        if (s.t == back) {
            s.hit.clear();
            dashThrough(p, s, 2.5, 4, 7);
            sound(p, ModSounds.RING_DASH.get(), 1f, 0.95f);
        }
        if (s.t >= back && s.t <= back + 4) path(p, s, sl, 6, 0.05f, 0.15f, 1, 0, 1, 1, false);
        if (s.t >= beat(OV_TO, OV_FROM, SP_OV)) finish(p, s);
    }

    /** Expression of Primary Colors (Rodion's S2): in low, the rising claw that throws them back, then down into the floor along to them. */
    static void primary(ServerPlayer p, State s, ServerLevel sl) {
        int rise = beat(21, PR_FROM, SP_PR), down = beat(34, PR_FROM, SP_PR);
        if (s.t == 1) {
            s.target = MiddleKit.nearest(p, 9);
            if (s.target != null && s.target.distanceTo(p) > 2.4) {
                Vec3 d = flat(s.target.position().subtract(p.position()));
                double far = s.target.distanceTo(p) - 2.0;
                fly(s, d.scale(far / 5), 5);
            }
            sound(p, ModSounds.RING_DASH.get(), 0.8f, 1.15f);
        }
        if (s.t == rise - 1) face(p, s);
        if (s.t == rise) {
            Vec3 f = look(p);
            for (LivingEntity e : MiddleKit.victims(p, p.position(), 3.6, 0.3))
                if (strike(p, e, 6, 0.2f, 0.6f, 1, 0, 2, 0, false, s)) Rufo.throwBack(e, f, 0.9, 0.3);
            arcFx(sl, p, 3.4, 130);
            sound(p, ModSounds.RING_CLAW.get(), 1.2f, 0.95f);
        }
        if (s.t == down - 1) face(p, s);
        if (s.t == down) {
            s.hit.clear();
            Vec3 f = s.target != null ? flat(s.target.position().subtract(p.position())) : look(p);
            for (int i = 1; i <= 9; i++) {
                Vec3 at = p.position().add(f.scale(i * 0.9));
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(1.0, 1.4, 1.0),
                        e -> WildHuntKit.foeOf(p, e)))
                    if (!s.hit.contains(e.getUUID())) {
                        boolean five = RingEffects.kinds(e) >= 5;
                        if (strike(p, e, 8, 0.2f, 0.6f, 0, 3, 0, 2, five, s)) {
                            Rufo.throwBack(e, f, 0.7, 0.18);
                            sl.sendParticles(ParticleTypes.FLASH, e.getX(), e.getY(0.5), e.getZ(), 1, 0, 0, 0, 0);
                        }
                    }
            }
            Vec3 bite = p.position().add(f.scale(1.6));
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), bite.x, p.getY() + 0.1, bite.z, 10, 0.3, 0.1, 0.3, 0.15);
            for (int i = 0; i <= 8; i++) {
                double a = Math.PI * i / 8;
                Vec3 at = p.position().add(f.scale(0.9 + 0.8 * Math.sin(a))).add(0, 0.15 + 2.4 * (1 - i / 8.0), 0);
                sl.sendParticles(WHITE, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
            }
            sound(p, ModSounds.RING_SLAM.get(), 1.2f, 1.1f);
        }
        // the red skid where they slide (the impact, along the floor under them)
        if (s.t > rise && s.t < down + 14 && s.t % 2 == 0)
            for (UUID u : s.hit)
                if (sl.getEntity(u) instanceof LivingEntity e && e.onGround() && e.getDeltaMovement().horizontalDistanceSqr() > 0.004)
                    sl.sendParticles(RED, e.getX(), e.getY() + 0.06, e.getZ(), 4, 0.2, 0.01, 0.2, 0);
        if (s.t >= beat(PR_TO, PR_FROM, SP_PR)) finish(p, s);
    }

    /**
     * Le Fauvisme - Déchaînement Brutal (Rodion's S3): threads pulled tight round the arm (it runs red, swells giant), a punch, a
     * spin, a dash clean through them with the paw out, a last rake as you skid to a stop.
     */
    static void brutal(ServerPlayer p, State s, ServerLevel sl) {
        int t = s.t;
        if (t == 1) sound(p, ModSounds.RING_THREADS.get(), 1.2f, 1f);
        if (t > beat(BR_SWELL, 0, SP_BRUTAL) && t < beat(BR_PUNCH, 0, SP_BRUTAL) && t % 2 == 0) threads(sl, p);
        if (t == beat(BR_GIANT, 0, SP_BRUTAL)) sound(p, ModSounds.RING_SWELL.get(), 0.8f, 1.1f);
        if (t == beat(BR_PUNCH, 0, SP_BRUTAL) - 2) {
            if (s.target == null) s.target = MiddleKit.nearest(p, 9);
            face(p, s);
            dashThrough(p, s, 1.0, 2, 4);
            sound(p, ModSounds.RING_PUNCH.get(), 1.3f, 1f);
        }
        if (t >= beat(BR_PUNCH, 0, SP_BRUTAL) - 1 && t <= beat(BR_PUNCH, 0, SP_BRUTAL) + 2) path(p, s, sl, 7, 0.2f, 0.6f, 1, 0, 2, 0, false);
        if (t == beat(BR_PUNCH, 0, SP_BRUTAL) + 2) {
            sl.sendParticles(ParticleTypes.EXPLOSION, p.getX() + look(p).x, p.getY(1.0), p.getZ() + look(p).z, 1, 0, 0, 0, 0);
            shake(sl, p, 16, 0.3);
        }
        if (t == beat(BR_SPIN, 0, SP_BRUTAL)) {
            s.hit.clear();
            for (LivingEntity e : MiddleKit.victims(p, p.position(), 3.4, -2)) strike(p, e, 6, 0.2f, 0.6f, 1, 0, 2, 0, false, s);
            arcFx(sl, p, 3.0, 360);
            sound(p, ModSounds.RING_CLAW.get(), 1.3f, 1.05f);
        }
        if (t == beat(BR_DASH, 0, SP_BRUTAL) - 1) {
            s.hit.clear();
            face(p, s);
            dashThrough(p, s, 3.5, 5, 8);
            sound(p, ModSounds.RING_DASH.get(), 1.2f, 0.95f);
        }
        if (t >= beat(BR_DASH, 0, SP_BRUTAL) - 1 && t <= beat(BR_DASH, 0, SP_BRUTAL) + 4) {
            path(p, s, sl, 6, 0.2f, 0.6f, 0, 3, 0, 2, false);
            sl.sendParticles(RED, p.getX(), p.getY(0.5), p.getZ(), 6, 0.5, 0.2, 0.5, 0);
        }
        if (t == beat(BR_LAST, 0, SP_BRUTAL)) {
            s.hit.clear();
            for (LivingEntity e : MiddleKit.victims(p, p.position(), 4.5, -2)) {
                boolean five = RingEffects.kinds(e) >= 5;
                if (strike(p, e, 8, 0.2f, 0.6f, 0, 0, 2, 0, true, s) && five) RingEffects.touche(e);
            }
            sl.sendParticles(RED, p.getX(), p.getY() + 0.06, p.getZ(), 30, 1.6, 0.02, 1.6, 0);
            sound(p, ModSounds.RING_SLAM.get(), 1.3f, 1f);
        }
        if (t >= beat(BRUTAL_K, 0, SP_BRUTAL)) finish(p, s);
    }

    /**
     * Burst Forth the Pulsing Crimson under Your Skin (Rodion's S6): the wolf mask on, threads out of its mouth, four dashes through
     * whoever's near (Unfocused Volley: a different one each time, if there are), the last at all of them, then a flip back.
     */
    static void burst(ServerPlayer p, State s, ServerLevel sl) {
        RingBurst b = s.burst;
        if (b == null || b.level != sl) {
            finish(p, s);
            return;
        }
        b.tick(p, s, s.t);
        if (s.t >= RingBurst.REAL_TOTAL) finish(p, s);
    }

    /** The volley's next one: whoever it hasn't dashed through lately, the nearest of those. */
    @Nullable
    static LivingEntity next(ServerPlayer p, State s, ServerLevel sl) {
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : MiddleKit.victims(p, p.position(), 10, -2)) {
            int i = s.marked.indexOf(e.getUUID());
            double d = e.distanceToSqr(p) + (i < 0 ? 0 : 400 + 100 * i);       // (the latest dashed through, the last pick)
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        if (best != null) {
            s.marked.remove(best.getUUID());
            s.marked.add(best.getUUID());       // (to the back of the line)
        }
        return best;
    }

    /** Trimming the Medium (Rodion's S5): leapt in, a claw down from the air, a spinning cut, landed crouched past them. */
    static void trim(ServerPlayer p, State s, ServerLevel sl) {
        if (s.t == 1) face(p, s);
        if (s.t == beat(TR_LEAP, 0, SP_TRIM)) {
            Vec3 d = s.target != null ? flat(s.target.position().subtract(p.position())) : look(p);
            double far = s.target != null ? Mth.clamp(s.target.distanceTo(p) - 1.0, 0.5, 5) : 1.5;
            p.setDeltaMovement(d.x * far * 0.18, 0.55, d.z * far * 0.18);
            p.hurtMarked = true;
            sound(p, ModSounds.RING_DASH.get(), 1f, 0.85f);
        }
        if (s.t == beat(TR_HIT1, 0, SP_TRIM)) {
            for (LivingEntity e : MiddleKit.victims(p, p.position(), 3.4, 0.2)) {
                boolean none = RingEffects.stacks(e, RingEffects.ROUGE) == 0;
                strike(p, e, 5, 0, 0.2f, none ? 2 : 1, 0, 1, 0, false, s);
            }
            arcFx(sl, p, 3.0, 110);
            sound(p, ModSounds.RING_CLAW.get(), 1.2f, 0.9f);
        }
        if (s.t == beat(TR_HIT2, 0, SP_TRIM)) {
            s.hit.clear();
            for (LivingEntity e : MiddleKit.victims(p, p.position(), 3.4, -2)) {
                boolean none = RingEffects.stacks(e, RingEffects.BLEU) == 0;
                strike(p, e, 6, 0, 0.2f, 0, none ? 2 : 1, 0, 1, false, s);
            }
            arcFx(sl, p, 3.0, 360);
            sound(p, ModSounds.RING_CLAW.get(), 1.2f, 1.05f);
        }
        if (s.t >= beat(TRIM_K, 0, SP_TRIM)) finish(p, s);
    }

    /** Critique (Rodion's S4): through them, standing calm behind them; the cuts land late, once more for every 3 kinds on them. */
    static void critique(ServerPlayer p, State s, ServerLevel sl) {
        int go = beat(12, CR_FROM, SP_CR);
        if (s.t == 1) p.displayClientMessage(Component.translatable("message.projectminecraft.ring_kit.critique").withStyle(ChatFormatting.GOLD), true);
        if (s.t == go - 1) face(p, s);
        if (s.t == go) {
            dashThrough(p, s, 3.0, 5, 4);
            sound(p, ModSounds.RING_DASH.get(), 1.2f, 1.15f);
        }
        if (s.t >= go && s.t <= go + 4) {
            for (LivingEntity e : MiddleKit.victims(p, p.position(), 1.6, -2))
                if (!s.marked.contains(e.getUUID())) s.marked.add(e.getUUID());
            sl.sendParticles(GOLD, p.getX(), p.getY(0.6), p.getZ(), 6, 0.6, 0.1, 0.6, 0);
        }
        if (s.t == beat(20, CR_FROM, SP_CR)) sound(p, ModSounds.RING_CRITIQUE.get(), 1f, 1f);
        int[] cuts = {beat(40, CR_FROM, SP_CR), beat(48, CR_FROM, SP_CR), beat(56, CR_FROM, SP_CR)};
        for (int c = 0; c < 3; c++) {
            if (s.t != cuts[c]) continue;
            for (UUID u : s.marked)
                if (sl.getEntity(u) instanceof LivingEntity e && e.isAlive()) {
                    int reuse = Math.min(2, RingEffects.kinds(e) / 3);
                    if (c > reuse) continue;
                    s.hit.remove(u);
                    boolean rouge = p.getRandom().nextBoolean();
                    int pal = RingEffects.stacks(e, RingEffects.PALETTE);
                    strike(p, e, 5, 0.1f, 0.4f, rouge ? 1 : 0, rouge ? 0 : 1, c == 0 ? 1 : 0, c == 0 ? 1 : 0, c == 2, s);
                    if (pal > 0) {
                        e.invulnerableTime = 0;                // (else the cut just before swallows it)
                        e.hurt(p.damageSources().playerAttack(p), 2f * pal);
                    }
                    Vec3 cc = e.position().add(0, e.getBbHeight() * 0.5, 0);
                    sl.sendParticles(ParticleTypes.SWEEP_ATTACK, cc.x, cc.y, cc.z, 2, 0.3, 0.3, 0.3, 0);
                    sl.sendParticles(RED, cc.x, e.getY() + 0.05, cc.z, 10, 0.9, 0.02, 0.9, 0);
                    if (c == 2) sl.sendParticles(ParticleTypes.FLASH, cc.x, cc.y, cc.z, 1, 0, 0, 0, 0);
                }
            sound(p, ModSounds.RING_SPLAT.get(), 1.2f, 0.9f + c * 0.1f);
        }
        if (s.t >= beat(CR_TO, CR_FROM, SP_CR)) finish(p, s);
    }

    // ------------------------------------------------------------------ helpers

    static Vec3 look(ServerPlayer p) {
        return Vec3.directionFromRotation(0, p.getYRot());
    }

    static Vec3 flat(Vec3 d) {
        Vec3 f = d.multiply(1, 0, 1);
        return f.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    /** A dash: {@code v} a tick for {@code ticks} ticks. */
    static void fly(State s, Vec3 v, int ticks) {
        s.fly = v;
        s.flyLeft = ticks;
    }

    /** At them and {@code past} blocks beyond (or {@code alone} ahead with no one), over {@code ticks} ticks, never more than {@code max}. */
    static void dashThrough(ServerPlayer p, State s, double past, double alone, int ticks) {
        Vec3 d = s.target != null ? flat(s.target.position().subtract(p.position())) : look(p);
        double far = s.target != null ? Math.min(10, s.target.distanceTo(p) + past) : alone;
        fly(s, d.scale(far / ticks), ticks);
        ServerLevel sl = p.serverLevel();
        sl.sendParticles(WHITE, p.getX(), p.getY(0.4), p.getZ(), 8, 0.3, 0.2, 0.3, 0);
    }

    /** Turned to face them (the client turns too). */
    static void face(ServerPlayer p, State s) {
        if (s.target != null) p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, s.target.getEyePosition());
    }

    /** Whatever the dash runs through (once each). */
    static void path(ServerPlayer p, State s, ServerLevel sl, float base, float perKind, float kindCap, int rouge, int bleu, int bleed, int sink,
                     boolean volley) {
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(1.3, 0.6, 1.3), e -> WildHuntKit.foeOf(p, e)))
            if (!s.hit.contains(e.getUUID()) && strike(p, e, base, perKind, kindCap, rouge, bleu, bleed, sink, false, s)) {
                Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
                sl.sendParticles(volley ? ParticleTypes.FLASH : ParticleTypes.CRIT, c.x, c.y, c.z, volley ? 1 : 8, 0.2, 0.2, 0.2, 0.2);
                sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            }
        sl.sendParticles(RED, p.getX(), p.getY(0.5), p.getZ(), 4, 0.4, 0.3, 0.4, 0);
        sl.sendParticles(WHITE, p.getX(), p.getY(0.5), p.getZ(), 2, 0.3, 0.2, 0.3, 0);
    }

    static void arcFx(ServerLevel sl, ServerPlayer p, double reach, double deg) {
        Vec3 f = look(p);
        int n = deg >= 360 ? 12 : 5;
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(deg >= 360 ? i * 30 : (i - 2) * deg / 5);
            Vec3 d = new Vec3(f.x * Math.cos(a) - f.z * Math.sin(a), 0, f.x * Math.sin(a) + f.z * Math.cos(a)).scale(reach * 0.7);
            sl.sendParticles(RED, p.getX() + d.x, p.getY(0.6), p.getZ() + d.z, 3, 0.1, 0.25, 0.1, 0);
        }
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + f.x * 1.6, p.getY(0.6), p.getZ() + f.z * 1.6, 2, 0.3, 0.1, 0.3, 0);
    }

    /** Red threads from your right hand drawn round the bear arm (your left). */
    static void threads(ServerLevel sl, ServerPlayer p) {
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)), fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 hand = p.position().add(right.scale(-0.3)).add(fwd.scale(0.3)).add(0, 1.25, 0);
        Vec3 arm = p.position().add(right.scale(-0.45)).add(0, 0.85, 0);
        for (int i = 0; i <= 8; i++) {
            Vec3 q = hand.lerp(arm, i / 8.0).add(0, Math.sin(i * 0.8 + p.tickCount * 0.5) * 0.05, 0);
            sl.sendParticles(THREAD, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
        sl.sendParticles(RED, arm.x, arm.y - 0.25, arm.z, 2, 0.15, 0.3, 0.15, 0);
    }

    static void sound(ServerPlayer p, SoundEvent e, float vol, float pitch) {
        p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), e, SoundSource.PLAYERS, vol, pitch);
    }

    static void shake(ServerLevel sl, ServerPlayer p, double r, double trauma) {
        for (ServerPlayer o : sl.getPlayers(o -> o.distanceToSqr(p) < r * r))
            Network.sendTo(o, FxPayload.at(FxPayload.SHAKE, p.position()).to(new Vec3(trauma, 0, 0)));
    }

    /**
     * A coin landing: {@code base}, harder by {@code perKind} for every kind of harm on them (up to {@code kindCap}) and 20% under
     * Palette Vibrante, the ID damage setting; then its Bleed, Sinking, Rouge, Bleu and (if {@code touche}) Touche Hardie. Once a
     * coin per foe ({@code s.hit}).
     */
    static boolean strike(ServerPlayer p, LivingEntity e, float base, float perKind, float kindCap, int rouge, int bleu, int bleed, int sink,
                          boolean touche, State s) {
        if (com.slop.projectminecraft.ring.FauvistStudent.spares(p, e) || !s.hit.add(e.getUUID())) return false;
        float mult = Config.ID_DAMAGE.get().floatValue() * (1 + Math.min(kindCap, perKind * RingEffects.kinds(e)));
        if (RingEffects.stacks(e, RingEffects.PALETTE) > 0) mult *= s.skill == S_BURST ? 1.4f : s.skill == S_CRITIQUE ? 1.3f : 1.2f;
        if (s.skill == S_PRIMARY && (e.hasEffect(RingEffects.ROUGE) ? 1 : 0) + (e.hasEffect(RingEffects.BLEU) ? 1 : 0) >= 2) mult *= 1.2f;
        e.invulnerableTime = 0;
        if (!e.hurt(p.damageSources().playerAttack(p), base * mult)) return false;
        if (bleed > 0) Bleed.add(e, bleed, 5, 140);
        if (sink > 0) SiltEffects.sink(e, sink, p);
        if (rouge > 0) RingEffects.paint(e, true, rouge, p);
        if (bleu > 0) RingEffects.paint(e, false, bleu, p);
        if (touche) RingEffects.touche(e);
        Vec3 d = flat(e.position().subtract(p.position()));
        Rufo.throwBack(e, d, 0.35, 0.12);
        return true;
    }

    /** Mentorship (tier II): Strength for a little while to your tamed animals, your allies and (in good standing) the Students near you. */
    static void mentor(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(12), e -> e != p && e.isAlive())) {
            boolean ours = e instanceof TamableAnimal ta && ta.isTame() && p.getUUID().equals(ta.getOwnerUUID())
                    || e instanceof Player o && p.isAlliedTo(o)
                    || e instanceof FauvistStudent && Membership.ally(p);
            if (!ours) continue;
            e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 0, true, true));
            if (p.tickCount % 200 == 0) sl.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY(1.0), e.getZ(), 4, 0.3, 0.4, 0.3, 0.01);
        }
    }

    // ------------------------------------------------------------------ the events

    /** In the stance: hits land at half, and the first real one is answered (Critique, if they carry 3+ kinds of harm). */
    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !wearing(p)) return;
        State s = state(p);
        if (s.skill == S_BURST) event.setAmount(event.getAmount() * 0.6f);
        if (s.skill != S_GUARD && s.skill != S_TRIM && s.skill != S_CRITIQUE) return;
        event.setAmount(event.getAmount() * 0.5f);
        if (s.skill != S_GUARD) return;
        Entity by = event.getSource().getEntity();
        boolean real = p.invulnerableTime <= 10 && by != p && event.getAmount() > 0;
        if (real && !s.countered && by instanceof LivingEntity le && le.isAlive() && le.level() == p.level() && le.distanceToSqr(p) <= 14 * 14) {
            s.countered = true;
            sound(p, ModSounds.RING_COUNTER.get(), 1f, 1f);
            boolean critique = RingEffects.kinds(le) >= 3;
            start(p, s, critique ? S_CRITIQUE : S_TRIM);
            s.target = le;
        }
    }

    // ------------------------------------------------------------------ tours

    public static String debug(ServerPlayer p) {
        State s = state(p);
        return "skill " + s.skill + " t " + s.t + " tier " + tier(p) + " target " + (s.target == null ? "-" : s.target.getName().getString());
    }

    public static byte skill(ServerPlayer p) {
        return state(p).skill;
    }

    public static void tourReady(ServerPlayer p) {
        java.util.Arrays.fill(state(p).ready, 0);
        sync(p);
    }

    public static void tourTier(ServerPlayer p, int tier) {
        var t = Identity.data(p).copy();
        t.putInt("tier" + Identity.RING, tier);
        Identity.save(p, t);
        sync(p);
    }
}
