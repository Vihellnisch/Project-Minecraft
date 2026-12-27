package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.network.PinkyKitPayload;
import com.slop.projectminecraft.pinky.Adept;
import com.slop.projectminecraft.pinky.MaoHare;
import com.slop.projectminecraft.pinky.PinkyEffects;
import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ring.Rufo;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Lord of Hongyuan's kit (the Pinky's Identity, after Hong Lu's in Limbus): a wrapped guandao, Rupture on them, Poise on you
 * ({@link PinkyEffects}), and the Heishou Packs at your word. His motions are LordAnim's (tools/gen_lord_anim.py): the key times
 * here are that script's.
 * <ul>
 * <li>Swing: I Wish to Open the Path. The butt driven in, a sweep, a whirl and a sweep: Rupture, Poise, and whoever's with you
 * near by takes less harm for a while.</li>
 * <li>Right-click: Tarnished Blood's Absolute Cleaver. A sweep, a whirled sweep, a leap and a slam; harder by the Rupture on them and
 * your Poise, and the slam hardest of all.</li>
 * <li>Sneak + right-click: Answer Me, Heishou Packs. A cut clean through them, then the guandao planted: a Heishou Adept answers
 * with a third skill of their own ({@link Adept}: Mao, Wu, You and Si, by turns). If most of it lands you both go in: I Carve the Path
 * of a Lord. If it's beaten off, or they get away from it, it's Lonesome Stand, alone.</li>
 * <li>B: Heishou Keenclaw, a counter: struck, a slam, a rising cut, and the guandao planted in a red pillar.</li>
 * </ul>
 * Tarnished Blood: a blow that would kill you doesn't, once in five minutes, and for a while after you hit harder. The
 * Adept stays half a minute after, or till you call the next; from tier II they go with a last cut as the next one comes. Tier III: every
 * answer that lands leaves Bolus Contamination on you,
 * and the Carve grows by it (at 2 and more, in petals: a cutscene, {@link CarveScene}).
 */
public final class PinkyKit {
    private PinkyKit() {}

    public static final byte S_NONE = 0, S_PATH = 1, S_CLEAVE = 2, S_COMMAND = 3, S_CARVE = 4, S_LONESOME = 5, S_GUARD = 6, S_KEEN = 7, S_SCENE = 8;
    /** Each move's speed (key {@code k} of LordAnim lands {@code k / speed} ticks in) and its last key, by skill. */
    public static final float[] SPEED = {1, 1.7f, 1.5f, 1.4f, 1.4f, 1.4f, 1, 1.4f, 1};
    static final int[] KEYS = {0, 40, 56, 60, 62, 66, 30, 48, 400};
    public static final int GUARD_T = 30, BLOOD_CD = 20 * 300, HOT_T = 20 * 30, SAFE_T = 40, LINGER = 20 * 30;
    public static final int MAX_CONTAMINATION = 5, CONTAMINATION_LASTS = 20 * 120, ENHANCED_AT = 2;
    static final int CD_CLEAVER = 0, CD_COMMAND = 1, CD_GUARD = 2, CD_BLOOD = 3;
    static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.86f, 0.05f, 0.09f), 1.4f),
            BLACK = new DustParticleOptions(new Vector3f(0.05f, 0.02f, 0.04f), 1.5f), EMBER = new DustParticleOptions(new Vector3f(1f, 0.45f, 0.12f), 1.1f);
    /** FxPayload.LORD_FX styles: a red crescent, the Adept's yellow one, a red pillar, an orange impact ring. */
    public static final int FX_RED = 0, FX_YELLOW = 1, FX_PILLAR = 2, FX_RING = 3, FX_WU = 4, FX_YOU = 5, FX_SI = 6;
    /** How long the command waits, planted, for an Adept's third skill. */
    static final int ANSWER_T = 55;

    static final class State {
        byte skill;
        int t;
        final int[] ready = new int[4];
        @Nullable LivingEntity target;
        Vec3 fly = Vec3.ZERO;
        int flyLeft;
        boolean countered;
        final Set<UUID> hit = new HashSet<>();
        /** The Adept at your word now, and whose turn it is next (Adept.MAO..). */
        @Nullable Adept adept;
        int next;
        /** Tarnished Blood: nothing can kill you until; you hit harder until. */
        int safeUntil, hotUntil;
        int contamination, contaminationUntil;
        /** The Heishou still about from the last command: gone when the next is given. */
        final java.util.List<Adept> called = new java.util.ArrayList<>();
        /** The Carve as a cutscene (S_SCENE). */
        @Nullable CarveScene scene;
        /** (What the player was last told of their Poise and the rest.) */
        int told;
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
        return Identity.active(p) == Identity.PINKY;
    }

    public static int tier(Player p) {
        return Identity.tier(p, Identity.PINKY);
    }

    // ------------------------------------------------------------------ telling clients

    public static void sync(ServerPlayer p) {
        State s = state(p);
        int now = now(p);
        s.told = tally(p, s);
        Network.sendTo(p, new PinkyKitPayload(p.getId(), s.skill, (byte) tier(p), left(s, CD_CLEAVER, now), left(s, CD_COMMAND, now), left(s, CD_GUARD, now),
                left(s, CD_BLOOD, now), (byte) PinkyEffects.poise(p), (byte) PinkyEffects.poiseCount(p), (byte) s.contamination, now < s.hotUntil, (byte) s.next));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(p, lookOf(p));
    }

    static int left(State s, int cd, int now) {
        return Math.max(0, s.ready[cd] - now);
    }

    static int tally(ServerPlayer p, State s) {
        return PinkyEffects.poise(p) | PinkyEffects.poiseCount(p) << 6 | s.contamination << 12 | (now(p) < s.hotUntil ? 1 << 18 : 0);
    }

    public static PinkyKitPayload lookOf(Player p) {
        State s = STATES.get(p.getUUID());
        return new PinkyKitPayload(p.getId(), s == null ? S_NONE : s.skill, (byte) tier(p), 0, 0, 0, 0, (byte) 0, (byte) 0, (byte) 0, false, (byte) 0);
    }

    // ------------------------------------------------------------------ the controls

    static boolean ready(ServerPlayer p) {
        return wearing(p) && p.isAlive() && !p.isSpectator() && Identity.bound(p.getMainHandItem());
    }

    /** The swing: I Wish to Open the Path. */
    public static void swing(ServerPlayer p) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill == S_GUARD) finish(p, s);
        if (s.skill != S_NONE) return;
        start(p, s, S_PATH);
        s.target = MiddleKit.nearest(p, 6);
    }

    /** Right-click: Tarnished Blood's Absolute Cleaver; sneaking, Answer Me, Heishou Packs. */
    public static void use(ServerPlayer p, boolean sneaking) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill == S_GUARD) finish(p, s);
        if (s.skill != S_NONE) return;
        int now = now(p);
        if (!sneaking) {
            if (now < s.ready[CD_CLEAVER]) deny(p, s.ready[CD_CLEAVER] - now);
            else {
                s.ready[CD_CLEAVER] = now + 120;
                start(p, s, S_CLEAVE);
                s.target = MiddleKit.nearest(p, 7);
            }
            return;
        }
        if (now < s.ready[CD_COMMAND]) {
            deny(p, s.ready[CD_COMMAND] - now);
            return;
        }
        LivingEntity on = MiddleKit.nearest(p, 12);
        if (on == null) {
            say(p, "nobody", ChatFormatting.GRAY);
            return;
        }
        s.ready[CD_COMMAND] = now + 320;
        start(p, s, S_COMMAND);
        s.target = on;
    }

    /** B: Heishou Keenclaw, the counter stance. */
    public static void guard(ServerPlayer p) {
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill != S_NONE && s.skill != S_PATH) return;
        int now = now(p);
        if (now < s.ready[CD_GUARD]) {
            deny(p, s.ready[CD_GUARD] - now);
            return;
        }
        s.ready[CD_GUARD] = now + 140;
        s.countered = false;
        start(p, s, S_GUARD);
        sound(p, ModSounds.PINKY_GUARD.get(), 1f, 1f);
    }

    static void deny(ServerPlayer p, int ticks) {
        p.displayClientMessage(Component.translatable("message.projectminecraft.middle_kit.cooldown", (ticks + 19) / 20).withStyle(ChatFormatting.GRAY), true);
    }

    static void say(ServerPlayer p, String key, ChatFormatting... how) {
        p.displayClientMessage(Component.translatable("message.projectminecraft.pinky_kit." + key).withStyle(how), true);
    }

    static void start(ServerPlayer p, State s, byte skill) {
        s.skill = skill;
        s.t = 0;
        s.hit.clear();
        s.flyLeft = 0;
        if (skill == S_PATH || skill == S_CLEAVE || skill == S_COMMAND || skill == S_GUARD) s.target = null;
        sync(p);
    }

    static void finish(ServerPlayer p, State s) {
        s.skill = S_NONE;
        s.t = 0;
        s.target = null;
        s.flyLeft = 0;
        if (s.scene != null) {
            // (cut short: they're let go where they are)
            s.scene.end(p, false);
            s.scene = null;
        }
        if (s.adept != null) {
            // they stay a while and fight on their own, till the next command
            if (wearing(p) && p.isAlive() && !s.adept.broken) s.adept.linger(LINGER);
            else s.adept.leave();
            s.adept = null;
        }
        sync(p);
    }

    static void contaminate(ServerPlayer p, int n) {
        state(p).contamination = Mth.clamp(n, 0, MAX_CONTAMINATION);
        state(p).contaminationUntil = now(p) + CONTAMINATION_LASTS;
    }

    /** The turn's another's: whoever answered last goes, from tier II with a cut through {@code on}. */
    static void dismiss(ServerPlayer p, State s, @Nullable LivingEntity on) {
        for (Adept a : s.called) {
            if (!a.isAlive()) continue;
            if (tier(p) >= 2 && on != null && a.level() == on.level() && a.distanceToSqr(on) < 16 * 16) a.part(on, 5 * Config.ID_DAMAGE.get().floatValue());
            else a.leave();
        }
        s.called.clear();
    }

    /** Changed back, died, logged out, a portal: nothing left going. */
    static void reset(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        s.adept = null;
        s.contamination = 0;
        for (Adept a : s.called) if (a.isAlive()) a.vanish();
        s.called.clear();
        s.hotUntil = s.safeUntil = 0;
        p.removeEffect(PinkyEffects.POISE);
        finish(p, s);
    }

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) reset(p);
    }

    // ------------------------------------------------------------------ the moves

    /** Where key {@code key} of a move lands, in the player's ticks. */
    static int beat(byte skill, int key) {
        return Math.round(key / SPEED[skill]);
    }

    static boolean at(State s, int key) {
        return s.t == beat(s.skill, key);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        boolean on = wearing(p) && p.isAlive() && !p.isSpectator();
        if (!on) {
            if (s.skill != S_NONE) reset(p);
            return;
        }
        if (s.contamination > 0 && now(p) >= s.contaminationUntil) s.contamination = 0;
        if (s.told != tally(p, s)) sync(p);
        ServerLevel sl = p.serverLevel();
        if (now(p) < s.hotUntil && p.tickCount % 6 == 0) sl.sendParticles(RED, p.getX(), p.getY(0.12), p.getZ(), 1, 0.35, 0.1, 0.35, 0);     // (low: not in your own eyes)
        if (s.skill == S_NONE) return;
        s.t++;
        if (s.target != null && (!s.target.isAlive() || s.target.level() != p.level())) s.target = null;
        p.resetFallDistance();
        if (s.flyLeft > 0) {
            p.setDeltaMovement(s.fly.x, Math.min(p.getDeltaMovement().y, 0.02), s.fly.z);
            p.hurtMarked = true;
            if (--s.flyLeft == 0) {
                p.setDeltaMovement(p.getDeltaMovement().multiply(0.15, 1, 0.15));
                p.hurtMarked = true;
            }
        }
        switch (s.skill) {
            case S_PATH -> path(p, s, sl);
            case S_CLEAVE -> cleave(p, s, sl);
            case S_COMMAND -> command(p, s, sl);
            case S_CARVE -> carve(p, s, sl);
            case S_LONESOME -> lonesome(p, s, sl);
            case S_SCENE -> scene(p, s);
            case S_GUARD -> {
                if (s.t % 4 == 0) sl.sendParticles(RED, p.getX(), p.getY() + 1.1, p.getZ(), 2, 0.4, 0.5, 0.4, 0);
            }
            case S_KEEN -> keen(p, s, sl);
            default -> finish(p, s);
        }
        if (s.skill != S_NONE && s.t >= (s.skill == S_GUARD ? GUARD_T : s.skill == S_COMMAND && s.adept != null ? beat(S_COMMAND, 29) + ANSWER_T : beat(s.skill, KEYS[s.skill]))) finish(p, s);
    }

    /** I Wish to Open the Path (his S1): the shaft upright, the butt driven into them, a flat sweep, a whirl and the last sweep. */
    static void path(ServerPlayer p, State s, ServerLevel sl) {
        if (s.t == 1) {
            step(p, s, 2.2, 4);
            sound(p, ModSounds.PINKY_STEP.get(), 0.6f, 0.9f);
        }
        if (at(s, 9)) {
            boolean hit = blow(p, s, 3.6, 0.45, 3, 1, 1, 0.45, 0, null);
            fx(sl, p, FX_RING, 0, 0, 1.0);
            sound(p, hit ? ModSounds.PINKY_BUTT.get() : ModSounds.PINKY_GUANDAO.get(), hit ? 1f : 0.7f, hit ? 1f : 1.2f);
        }
        if (at(s, 19)) {
            blow(p, s, 4.0, 0.1, 3, 0, 1, 0.2, 0);
            fx(sl, p, FX_RED, 6, 200, 3.4);
            sound(p, ModSounds.PINKY_GUANDAO.get(), 0.8f, 1.05f);
        }
        if (at(s, 28)) {
            boolean hit = blow(p, s, 4.0, -2, 4, 1, 2, 0.45, 0);
            fx(sl, p, FX_RED, -8, 300, 3.6);
            sound(p, ModSounds.PINKY_GUANDAO_HEAVY.get(), 0.8f, 1f);
            if (hit) PinkyEffects.poise(p, 2, 2);
            shield(p, sl);
        }
    }

    /** Whoever's with you near by: less harm for a while. */
    static void shield(ServerPlayer p, ServerLevel sl) {
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), e -> e != p && e.isAlive() && withYou(p, e))) {
            e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 0, true, true));
            sl.sendParticles(EMBER, e.getX(), e.getY(0.6), e.getZ(), 6, 0.35, 0.5, 0.35, 0);
        }
    }

    static boolean withYou(ServerPlayer p, LivingEntity e) {
        return e instanceof Player o && !o.isSpectator() || e instanceof OwnableEntity pet && p.getUUID().equals(pet.getOwnerUUID())
                || e instanceof Adept a && p.getUUID().equals(a.lord) || e instanceof MaoHare h && p.getUUID().equals(h.master);
    }

    /** Tarnished Blood's Absolute Cleaver (his S2): a sweep, a whirled sweep, crouched under the coat, a leap, the slam. */
    static void cleave(ServerPlayer p, State s, ServerLevel sl) {
        if (at(s, 7)) step(p, s, 2.4, 3);
        if (at(s, 10)) {
            if (blow(p, s, 4.2, 0.1, 5, 1, 1, 0.25, 0)) PinkyEffects.poise(p, 2, 1);
            fx(sl, p, FX_RED, 8, 200, 3.6);
            sound(p, ModSounds.PINKY_GUANDAO.get(), 0.8f, 1f);
        }
        if (at(s, 19)) {
            if (blow(p, s, 4.2, -2, 5, 1, 1, 0.2, 0)) PinkyEffects.poise(p, 2, 1);
            fx(sl, p, FX_RED, -6, 330, 3.8);
            sound(p, ModSounds.PINKY_GUANDAO_HEAVY.get(), 0.8f, 1f);
        }
        if (at(s, 26)) leap(p, s, 5);
        if (at(s, 35)) drop(p);
        if (at(s, 36)) slam(p, s, sl, 9, 2, 2, 0.5f, 4.2);
    }

    /** Answer Me, Heishou Packs (his S3's opening): cut clean through them, the twirl overhead, the guandao planted; whoever's turn it is answers. */
    static void command(ServerPlayer p, State s, ServerLevel sl) {
        int call = beat(S_COMMAND, 29);
        if (at(s, 4)) {
            face(p, s);
            dashThrough(p, s, 2.6, 5);
            sound(p, ModSounds.PINKY_GUANDAO.get(), 0.8f, 1f);
        }
        if (s.t >= beat(S_COMMAND, 4) && s.t <= beat(S_COMMAND, 4) + 5) {
            boolean first = s.hit.isEmpty(), hit = false;
            for (LivingEntity e : MiddleKit.victims(p, p.position(), 2.0, -2)) hit |= strike(p, e, 6, 2, 2, 0.2, 0, s);
            if (hit) sound(p, first ? ModSounds.PINKY_CUT.get() : ModSounds.PINKY_CUT_QUICK.get(), first ? 1f : 0.7f, vary(p));
            if (at(s, 7)) fx(sl, p, FX_RED, 0, 220, 3.6);
        }
        if (at(s, 14) && !s.hit.isEmpty()) PinkyEffects.poise(p, 3, 2);     // (the cut through them landed)
        if (at(s, 20)) face(p, s);
        if (s.t == call) {
            fx(sl, p, FX_PILLAR, 0, 0, 3.2);
            sl.sendParticles(BLACK, p.getX(), p.getY() + 0.1, p.getZ(), 26, 1.2, 0.05, 1.2, 0);
            sound(p, ModSounds.PINKY_ANSWER.get(), 1.1f, 1f);
            say(p, "answer", ChatFormatting.RED, ChatFormatting.ITALIC);
            if (s.target == null) s.target = MiddleKit.nearest(p, 12);
            if (s.target == null) {
                finish(p, s);
                return;
            }
            // the last one goes, through them, as the next one comes
            dismiss(p, s, s.target);
            s.adept = Adept.answer(sl, p, s.target, s.next);
            if (s.adept != null) {
                s.called.add(s.adept);
                answered(p, s.adept.kind());
                s.next = (s.next + 1) % Adept.KINDS;
                sync(p);
            }
        }
        if (s.t <= call) return;
        Adept z = s.adept;
        boolean over = z == null || !z.isAlive() || z.broken || z.comboDone();
        if (!over && s.t < call + ANSWER_T - 1) return;
        // judged: most of their blows landed, and you go in together; or they were beaten off, or the foe got away from them
        boolean landed = z != null && z.won();
        LivingEntity on = s.target != null ? s.target : MiddleKit.nearest(p, 8);
        if (landed && tier(p) >= 3) {
            contaminate(p, s.contamination + 1);
        }
        if (on == null) {
            finish(p, s);
            return;
        }
        if (!landed && z != null) {
            z.leave();
            s.adept = null;
        }
        // in petals, it's a cutscene (where there's the room for one)
        s.scene = landed && tier(p) >= 3 && s.contamination >= ENHANCED_AT ? CarveScene.begin(p, z, on) : null;
        if (s.scene != null) com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "pinky/carve");
        start(p, s, s.scene != null ? S_SCENE : landed ? S_CARVE : S_LONESOME);
        s.target = on;
        if (s.scene != null) return;     // (its cut-in says the name)
        say(p, landed ? "carve" : "lonesome", ChatFormatting.RED, ChatFormatting.BOLD);
    }

    /** I Carve the Path of a Lord (his S3): you and the Adept through them by turns, a leap together, the slam. */
    static void carve(ServerPlayer p, State s, ServerLevel sl) {
        boolean petals = s.contamination >= ENHANCED_AT;
        float more = path(p, s) * (1 + 0.1f * s.contamination);
        Adept z = s.adept;
        if (at(s, 2) || at(s, 12)) {
            face(p, s);
            dashThrough(p, s, 2.4, 4);
            sound(p, ModSounds.PINKY_GUANDAO.get(), 0.8f, 1f);
        }
        if (at(s, 5) || at(s, 15)) {
            blow(p, s, 4.0, -2, 4 * more, 1, 1, 0.05, 0);
            fx(sl, p, FX_RED, at(s, 5) ? 12 : -14, 220, 3.6);
        }
        if (z != null && s.target != null && (at(s, 7) || at(s, 17))) z.cross(s.target, 5);
        if (z != null && s.target != null && (at(s, 10) || at(s, 20))) {
            z.kitCut(s.target, 3 * more, 1, 1);
            sound(p, Adept.swing(z.kind()), 0.6f, 1.05f);
        }
        if (at(s, 24)) face(p, s);
        if (at(s, 27)) {
            leap(p, s, 5);
            if (z != null && s.target != null) z.pounce(s.target);
        }
        if (at(s, 37)) drop(p);
        if (at(s, 38)) {
            slam(p, s, sl, 10 * more, 2, 3, 0, 4.4);
            if (z != null && s.target != null) fxAt(sl, s.target.position().add(0, 1, 0), z.getLookAngle(), adeptFx(z.kind()), 80, 200, 2.8);
        }
        if (petals) {
            if (s.t % 2 == 0) {
                sl.sendParticles(RED, p.getX(), p.getY(0.6), p.getZ(), 5, 1.6, 0.8, 1.6, 0.02);
                sl.sendParticles(BLACK, p.getX(), p.getY(0.6), p.getZ(), 3, 1.6, 0.8, 1.6, 0.02);
            }
            for (int i = 0; i < 3; i++)
                if (at(s, 42 + i * 4)) {
                    if (!blow(p, s, 5.0, -2, 3 * more, 1, 1, 0.02, 0, ModSounds.PINKY_CUT_QUICK.get())) sound(p, ModSounds.PINKY_GUANDAO.get(), 0.8f, 1.2f + i * 0.1f);
                    Vec3 c = s.target != null ? s.target.position() : p.position().add(look(p).scale(2));
                    fxAt(sl, c.add(0, 1, 0), look(p), FX_RED, 50 - i * 55, 240, 3.4);
                }
        }
    }

    /** The same in petals, as a cutscene (CarveScene). */
    static void scene(ServerPlayer p, State s) {
        CarveScene c = s.scene;
        if (c == null || c.world != p.level()) {
            finish(p, s);
            return;
        }
        c.tick(p, s, s.t, path(p, s) * (1 + 0.1f * s.contamination));
        if (s.t >= c.script.real()) {
            s.scene = null;
            c.end(p, true);
            finish(p, s);
        }
    }

    /** Lonesome Stand (his S3, alone): through them, back, a whirl, a long leap, the slam with cuts everywhere. */
    static void lonesome(ServerPlayer p, State s, ServerLevel sl) {
        float more = path(p, s);
        if (at(s, 7) || at(s, 15)) {
            face(p, s);
            dashThrough(p, s, 2.4, 4);
            sound(p, ModSounds.PINKY_GUANDAO.get(), 0.8f, 0.95f);
        }
        if (at(s, 10) || at(s, 17)) {
            blow(p, s, 4.0, -2, 4 * more, 1, 1, 0.05, 0);
            fx(sl, p, FX_RED, at(s, 10) ? 10 : -10, 220, 3.6);
        }
        if (at(s, 24)) face(p, s);
        if (at(s, 26)) {
            blow(p, s, 4.0, -2, 4 * more, 1, 1, 0.2, 0);
            fx(sl, p, FX_RED, 0, 330, 3.8);
            sound(p, ModSounds.PINKY_GUANDAO_HEAVY.get(), 0.8f, 1f);
        }
        if (at(s, 32)) leap(p, s, 8);
        if (at(s, 43)) drop(p);
        if (at(s, 44)) {
            slam(p, s, sl, 9 * more, 2, 2, 0, 4.4);
            for (int i = 0; i < 4; i++) fxAt(sl, p.position().add(look(p).scale(2)).add(0, 1.1, 0), look(p), FX_RED, i * 45 + 20, 170, 2.6);
        }
    }

    /**
     * What the Carve and the Stand are worth: 1% more for every 1% of health you and they have lost (up to 50%), 10% for every two
     * kinds of harm on them.
     */
    static float path(ServerPlayer p, State s) {
        float lost = 1 - p.getHealth() / p.getMaxHealth();
        int harm = 0;
        if (s.target != null) {
            lost += 1 - s.target.getHealth() / s.target.getMaxHealth();
            for (MobEffectInstance i : s.target.getActiveEffects()) if (i.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) harm++;
        }
        return 1 + Mth.clamp(lost, 0, 0.5f) + 0.1f * (harm / 2);
    }

    /** Heishou Keenclaw (his counter): the overhead slam, a rising whirl, the guandao planted and the red pillar. */
    static void keen(ServerPlayer p, State s, ServerLevel sl) {
        if (s.t == 1) face(p, s);
        if (at(s, 5)) slam(p, s, sl, 6, 1, 2, 0, 3.8);
        if (at(s, 16)) {
            blow(p, s, 4.0, -2, 5, 1, 1, 0.15, 0.45);
            fx(sl, p, FX_RED, 60, 260, 3.4);
            sound(p, ModSounds.PINKY_GUANDAO_HEAVY.get(), 0.8f, 1.12f);
        }
        if (at(s, 26)) {
            if (blow(p, s, 4.6, -2, 5, 1, 2, 0.3, 0)) PinkyEffects.poise(p, 2, 2);
            fx(sl, p, FX_PILLAR, 0, 0, 4.2);
            fx(sl, p, FX_RING, 0, 0, 3.4);
            sound(p, ModSounds.PINKY_PLANTED.get(), 1f, 1f);
            shake(sl, p, 14, 0.25);
        }
    }

    // ------------------------------------------------------------------ helpers

    static Vec3 look(ServerPlayer p) {
        return Vec3.directionFromRotation(0, p.getYRot());
    }

    static Vec3 flat(Vec3 d) {
        Vec3 f = d.multiply(1, 0, 1);
        return f.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    static void fly(State s, Vec3 v, int ticks) {
        s.fly = v;
        s.flyLeft = ticks;
    }

    /** A step in at them, never closer than arm's length ({@code most} blocks over {@code ticks} ticks). */
    static void step(ServerPlayer p, State s, double most, int ticks) {
        if (s.target == null) return;
        face(p, s);
        double far = Math.min(most, s.target.distanceTo(p) - 2.0);
        if (far > 0.2) fly(s, flat(s.target.position().subtract(p.position())).scale(far / ticks), ticks);
    }

    /** At them and {@code past} blocks beyond (or that far ahead with no one), over {@code ticks} ticks. */
    static void dashThrough(ServerPlayer p, State s, double past, int ticks) {
        Vec3 d = s.target != null ? flat(s.target.position().subtract(p.position())) : look(p);
        double far = s.target != null ? Math.min(12, s.target.distanceTo(p) + past) : past;
        fly(s, d.scale(far / ticks), ticks);
        p.serverLevel().sendParticles(BLACK, p.getX(), p.getY(0.4), p.getZ(), 8, 0.3, 0.3, 0.3, 0);
    }

    /** Up, and over at them (stopping short of them). */
    static void leap(ServerPlayer p, State s, double most) {
        face(p, s);
        double far = s.target != null ? Mth.clamp(s.target.distanceTo(p) - 1.8, 0, most) : 1.5;
        Vec3 d = (s.target != null ? flat(s.target.position().subtract(p.position())) : look(p)).scale(far * 0.14);
        p.setDeltaMovement(d.x, 0.5, d.z);
        p.hurtMarked = true;
        sound(p, ModSounds.PINKY_LEAP.get(), 0.9f, 1f);
    }

    static void drop(ServerPlayer p) {
        p.setDeltaMovement(p.getDeltaMovement().x * 0.3, -0.9, p.getDeltaMovement().z * 0.3);
        p.hurtMarked = true;
    }

    /** Turned to face them (the client turns too). */
    static void face(ServerPlayer p, State s) {
        if (s.target != null) p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, s.target.getEyePosition());
    }

    static boolean blow(ServerPlayer p, State s, double reach, double cone, float base, int pot, int count, double push, double up) {
        return blow(p, s, reach, cone, base, pot, count, push, up, ModSounds.PINKY_CUT.get());
    }

    /** One coin on everyone in reach (cone by cosine; -2: all round); whether it landed on anyone, and then it sounds like it ({@code on}). */
    static boolean blow(ServerPlayer p, State s, double reach, double cone, float base, int pot, int count, double push, double up, @Nullable SoundEvent on) {
        s.hit.clear();
        boolean any = false;
        for (LivingEntity e : MiddleKit.victims(p, p.position(), reach, cone)) {
            if (!strike(p, e, base, pot, count, push, 0, s)) continue;
            any = true;
            if (up > 0) Rufo.throwBack(e, flat(e.position().subtract(p.position())), 0.1, up);
        }
        if (any && on != null) sound(p, on, 1f, vary(p));
        return any;
    }

    /** The guandao down into the floor ahead: everyone near where it lands ({@code last}: the Cleaver's last coin, harder). */
    static void slam(ServerPlayer p, State s, ServerLevel sl, float base, int pot, int count, float last, double reach) {
        s.hit.clear();
        boolean any = false;
        for (LivingEntity e : MiddleKit.victims(p, p.position(), reach, -0.3)) any |= strike(p, e, base, pot, count, 0.5, last, s);
        if (any) sound(p, ModSounds.PINKY_CUT.get(), 0.7f, 0.85f);
        Vec3 at = p.position().add(look(p).scale(2.2));
        fx(sl, p, FX_RED, 90, 210, 3.4);
        fxAt(sl, at.add(0, 0.1, 0), look(p), FX_RING, 0, 0, 2.8);
        sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(net.minecraft.core.BlockPos.containing(at).below())),
                at.x, at.y + 0.1, at.z, 24, 0.8, 0.1, 0.8, 0.15);
        sl.sendParticles(EMBER, at.x, at.y + 0.2, at.z, 14, 0.8, 0.1, 0.8, 0);
        sound(p, ModSounds.PINKY_SLAM.get(), 1f, 1f);
        shake(sl, p, 16, 0.35);
    }

    static void fx(ServerLevel sl, ServerPlayer p, int style, int roll, int sweep, double radius) {
        boolean floor = style == FX_RING || style == FX_PILLAR;
        fxAt(sl, p.position().add(0, floor ? 0.08 : 1.15, 0), look(p), style, roll, sweep, radius);
    }

    /** A crescent (rolled {@code roll} degrees out of level, {@code sweep} wide), pillar or ring, for everyone near (LordFx). */
    public static void fxAt(ServerLevel sl, Vec3 at, Vec3 dir, int style, int roll, int sweep, double radius) {
        Network.sendNear(sl, at, 64, FxPayload.at(FxPayload.LORD_FX, at).to(dir).data(fxData(style, roll, sweep, radius)));
    }

    /** (As LordFx reads it.) */
    public static int fxData(int style, int roll, int sweep, double radius) {
        return style | (roll + 180 & 511) << 4 | Math.min(sweep, 511) << 13 | (int) Math.min(radius * 10, 127) << 22;
    }

    /** No two blows quite alike. */
    static float vary(ServerPlayer p) {
        return 0.95f + 0.1f * p.getRandom().nextFloat();
    }

    static void sound(ServerPlayer p, SoundEvent e, float vol, float pitch) {
        p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), e, SoundSource.PLAYERS, vol, pitch);
    }

    static void shake(ServerLevel sl, ServerPlayer p, double r, double trauma) {
        for (ServerPlayer o : sl.getPlayers(o -> o.distanceToSqr(p) < r * r))
            Network.sendTo(o, FxPayload.at(FxPayload.SHAKE, p.position()).to(new Vec3(trauma, 0, 0)));
    }

    /**
     * A coin landing: {@code base}, the ID damage setting, a quarter more while Tarnished Blood runs hot; the Cleaver's harder by the
     * Rupture on them and your Poise (up to 40%), its last coin ({@code last}) by that much more and its crits too. Your Poise may
     * make it a crit. Then its Rupture. Once a coin per foe ({@code s.hit}).
     */
    static boolean strike(ServerPlayer p, LivingEntity e, float base, int pot, int count, double push, float last, State s) {
        if (com.slop.projectminecraft.ring.FauvistStudent.spares(p, e) || !s.hit.add(e.getUUID())) return false;
        float mult = Config.ID_DAMAGE.get().floatValue() * (now(p) < s.hotUntil ? 1.25f : 1);
        if (s.skill == S_CLEAVE) mult *= 1 + Math.min(0.4f, 0.02f * (PinkyEffects.potency(e) + PinkyEffects.count(e) + PinkyEffects.poise(p)));
        mult *= 1 + last;
        boolean crit = PinkyEffects.crit(p);
        if (crit) mult *= PinkyEffects.CRIT + last;
        e.invulnerableTime = 0;
        if (!e.hurt(p.damageSources().playerAttack(p), base * mult)) return false;
        if (crit) {
            p.serverLevel().sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(0.6), e.getZ(), 14, 0.3, 0.4, 0.3, 0.3);
            sound(p, ModSounds.PINKY_CRIT.get(), 0.8f, 1f);
        }
        PinkyEffects.rupture(e, pot, count);
        p.setLastHurtMob(e);     // (whom your Heishou go for: orders)
        if (push > 0) Rufo.throwBack(e, flat(e.position().subtract(p.position())), push, 0.1);
        return true;
    }

    /** Whom your Heishou go for: whoever you last struck, else whoever's after you or them. */
    @Nullable
    public static LivingEntity orders(ServerPlayer p, Mob who) {
        LivingEntity last = p.getLastHurtMob();
        if (last != null && last.isAlive() && last.level() == p.level() && p.tickCount - p.getLastHurtMobTimestamp() < 200 && last.distanceToSqr(p) < 400
                && WildHuntKit.foeOf(p, last)) return last;
        LivingEntity best = null;
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(14), m -> m.getTarget() == p || m.getTarget() == who))
            if (WildHuntKit.foeOf(p, m) && (best == null || m.distanceToSqr(who) < best.distanceToSqr(who))) best = m;
        return best;
    }

    /** A blow by one of your Heishou: yours, as far as anyone's concerned. */
    public static DamageSource by(ServerPlayer p, Mob who) {
        return new DamageSource(p.damageSources().playerAttack(p).typeHolder(), who, p);
    }

    /** An Adept's crescents, in their Branch's colour. */
    public static int adeptFx(int kind) {
        return kind == Adept.MAO ? FX_YELLOW : FX_WU + kind - 1;
    }

    /** Everyone of {@code p}'s foes within {@code r} of {@code at}. */
    public static java.util.List<LivingEntity> foes(ServerPlayer p, Vec3 at, double r) {
        return MiddleKit.victims(p, at, r, -2);
    }

    /** Whether they're in one of your moves right now (else they're free, or on their way out). */
    public static boolean drives(ServerPlayer p, Adept z) {
        State s = STATES.get(p.getUUID());
        return s != null && s.adept == z && (s.skill == S_COMMAND || s.skill == S_CARVE || s.skill == S_SCENE);
    }

    // ------------------------------------------------------------------ the events

    /** In the stance: hits land at half, and the first real one is answered. Tarnished Blood just spent: nothing touches you. */
    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !wearing(p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        State s = state(p);
        if (now(p) < s.safeUntil) {
            event.setCanceled(true);
            return;
        }
        if (s.skill == S_CARVE || s.skill == S_LONESOME || s.skill == S_COMMAND) event.setAmount(event.getAmount() * 0.7f);
        if (s.skill != S_GUARD && s.skill != S_KEEN) return;
        boolean real = p.invulnerableTime <= 10 && event.getAmount() > 0;
        event.setAmount(event.getAmount() * 0.5f);
        if (s.skill == S_GUARD && real && !s.countered && event.getSource().getEntity() instanceof LivingEntity le && le != p && le.isAlive()
                && le.level() == p.level() && le.distanceToSqr(p) <= 14 * 14) {
            s.countered = true;
            sound(p, ModSounds.PINKY_PARRY.get(), 1.1f, 0.9f);
            start(p, s, S_KEEN);
            s.target = le;
            if (le.distanceTo(p) > 3) dashThrough(p, s, -1.8, 3);
        }
    }

    /** Which packs have answered them (all four, and it's remarked on). */
    static void answered(ServerPlayer p, int kind) {
        var t = Identity.data(p).copy();
        t.putInt("p_answered", t.getInt("p_answered") | 1 << kind);
        Identity.save(p, t);
        if (t.getInt("p_answered") == (1 << Adept.KINDS) - 1) com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "pinky/four");
    }

    /** Tarnished Blood: whether the blow that would have killed you doesn't (once in {@link #BLOOD_CD} ticks). Identity.onDeath asks. */
    static boolean tarnished(ServerPlayer p, DamageSource by) {
        if (!wearing(p) || by.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        State s = state(p);
        int now = now(p);
        if (now < s.safeUntil) {
            p.setHealth(Math.max(1, p.getHealth()));
            return true;
        }
        if (now < s.ready[CD_BLOOD]) return false;
        s.ready[CD_BLOOD] = now + BLOOD_CD;
        com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "pinky/blood");
        s.safeUntil = now + SAFE_T;
        s.hotUntil = now + HOT_T;
        p.setHealth(1);
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 2));
        ServerLevel sl = p.serverLevel();
        fx(sl, p, FX_PILLAR, 0, 0, 4.2);
        fx(sl, p, FX_RING, 0, 0, 3.4);
        sl.sendParticles(RED, p.getX(), p.getY(0.5), p.getZ(), 60, 0.7, 0.9, 0.7, 0.05);
        sl.sendParticles(BLACK, p.getX(), p.getY(0.5), p.getZ(), 30, 0.7, 0.9, 0.7, 0.05);
        sound(p, ModSounds.PINKY_TARNISHED.get(), 1.1f, 1f);
        say(p, "tarnished", ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        sync(p);
        return true;
    }

    // ------------------------------------------------------------------ tours

    public static String debug(ServerPlayer p) {
        State s = state(p);
        return "skill " + s.skill + " t " + s.t + " tier " + tier(p) + " poise " + PinkyEffects.poise(p) + "/" + PinkyEffects.poiseCount(p) + " contamination "
                + s.contamination + " adept " + (s.adept == null ? "-" : Adept.NAMES[s.adept.kind()] + " landed " + s.adept.landed) + " next " + Adept.NAMES[s.next] + " target "
                + (s.target == null ? "-" : s.target.getName().getString() + " " + s.target.getHealth() + " rupture " + PinkyEffects.potency(s.target) + "/" + PinkyEffects.count(s.target));
    }

    public static byte skill(ServerPlayer p) {
        return state(p).skill;
    }

    public static void tourReady(ServerPlayer p) {
        java.util.Arrays.fill(state(p).ready, 0);
        sync(p);
    }

    /** (Tours: whose turn it is.) */
    public static void tourNext(ServerPlayer p, int kind) {
        state(p).next = kind;
        sync(p);
    }

    /** (Tours: their answer spoiled, for Lonesome Stand.) */
    public static void tourBreak(ServerPlayer p) {
        if (state(p).adept != null) state(p).adept.broken = true;
    }

    public static int contamination(ServerPlayer p) {
        return state(p).contamination;
    }

    public static void tourContamination(ServerPlayer p, int n) {
        contaminate(p, n);
    }

    public static void tourTier(ServerPlayer p, int tier) {
        var t = Identity.data(p).copy();
        t.putInt("tier" + Identity.PINKY, tier);
        Identity.save(p, t);
        sync(p);
    }
}
