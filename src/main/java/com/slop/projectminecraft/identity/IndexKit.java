package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.index.Blades;
import com.slop.projectminecraft.index.IndexEffects;
import com.slop.projectminecraft.index.Proxy;
import com.slop.projectminecraft.network.FxPayload;
import com.slop.projectminecraft.network.IndexKitPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Index Messenger's kit (the Index's Identity, after Yan in Ruina): his chained greatsword, and Erosion ({@link IndexEffects}).
 * How each move goes is tools/yan_moves.py's worn(), a tick to a tick.
 * <ul>
 * <li>Swing: Sword of Volition. Three blows, one a click: up, into the ground, through them.</li>
 * <li>Right-click: The Will of the City. The blade across him a moment, then in and round; what it writes hangs there, and bursts.</li>
 * <li>Sneak + right-click, the sword shut: Baleful Brand. Written on the air and put to them: Erosion, and their next blow is no blow.
 * Open: the Distorted Blade, down on them and whoever's by them; it shuts the lock.</li>
 * <li>B: Blind Faith. A shield, and the first blow that lands on it is answered. Sneak + B: Forge ({@link IndexSlips}).</li>
 * </ul>
 * At nine of Grace, the blow that would break it distorts them instead: {@link DistortForm}.
 * The lock: any four of six kinds of blow open it, and half a minute the sword hits a quarter harder.
 */
public final class IndexKit {
    private IndexKit() {}

    public static final byte S_NONE = 0, S_CUT1 = 1, S_CUT2 = 2, S_CUT3 = 3, S_WILL = 4, S_BRAND = 5, S_BLADE = 6, S_GUARD = 7, S_ANSWER = 8;
    /** Each move's clip, how long it holds them, and (the cuts) from when the next may take over. */
    public static final String[] CLIPS = {null, "cut1", "cut2", "cut3", "will", "brand", "blade", "guard", "answer"};
    static final int[] LASTS = {0, 14, 17, 20, 23, 29, 40, 30, 21};
    static final int[] LANDS = {0, 6, 7, 8, 11, 20, 28, 0, 4}, NEXT = {0, 9, 11, 14};
    static final int ANSWER_2 = 11, HANGS = 20, COMBO = 16, BLADE_CALL = LANDS[S_BLADE] - Blades.BLADE_T;
    /** The six kinds of blow, and how many open the lock. */
    public static final int SWING = 1, FALLING = 2, BEHIND = 4, WILL = 8, BRAND = 16, ANSWER = 32, NEED = 4, OPEN_T = 600;
    static final String[] KINDS = {"swing", "falling", "behind", "will", "brand", "answer"};
    static final int CD_WILL = 0, CD_BRAND = 1, CD_GUARD = 2;
    static final int[] COOLDOWN = {120, 280, 200};
    static final float SHIELD = 0.15f, OPEN = 0.25f;
    static final int SHIELD_T = 160;
    /** All that makes a blow harder at once (the lock, and what's on them) comes to no more than this. */
    static final float MOST = 1.55f;

    static final class State {
        byte skill;
        int t;
        final int[] ready = new int[3];
        @Nullable LivingEntity target;
        Vec3 fly = Vec3.ZERO;
        int flyLeft;
        /** Which of the three comes next, till when; another click already in; they were off the ground as it began. */
        int next, nextUntil;
        boolean queued, air, answered, behind;
        int kinds, openUntil;
        float shield;
        int shieldUntil;
        final Set<UUID> hit = new HashSet<>();
        int told;
    }

    static final Map<UUID, State> STATES = new HashMap<>();

    public static void clearStatics() {
        STATES.clear();
        IndexSlips.ALL.clear();
        DistortForm.clearStatics();
    }

    static State state(Player p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    static int now(ServerPlayer p) {
        return p.server.getTickCount();
    }

    public static boolean wearing(Player p) {
        return Identity.active(p) == Identity.INDEX;
    }

    public static int tier(Player p) {
        return Identity.tier(p, Identity.INDEX);
    }

    static boolean open(ServerPlayer p, State s) {
        return now(p) < s.openUntil;
    }

    // ------------------------------------------------------------------ telling clients

    public static void sync(ServerPlayer p) {
        State s = state(p);
        s.told = tally(p, s);
        int now = now(p);
        IndexKitPayload look = lookOf(p);
        Network.sendTo(p, new IndexKitPayload(p.getId(), s.skill, look.tier(), look.kinds(), look.open(), Math.max(0, s.ready[CD_WILL] - now), Math.max(0, s.ready[CD_BRAND] - now),
                Math.max(0, s.ready[CD_GUARD] - now), s.shield, look.grace(), (byte) IndexSlips.karma(p)));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(p, look);
        Network.sendTo(p, DistortForm.look(p));
    }

    static int tally(ServerPlayer p, State s) {
        return s.kinds | (open(p, s) ? 1 << 8 : 0) | Mth.ceil(s.shield * 2) << 9;
    }

    public static IndexKitPayload lookOf(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s == null ? new IndexKitPayload(p.getId(), S_NONE, (byte) tier(p), (byte) 0, 0, 0, 0, 0, 0, (byte) IndexSlips.grace(p), (byte) 0)
                : new IndexKitPayload(p.getId(), s.skill, (byte) tier(p), (byte) s.kinds, Math.max(0, s.openUntil - now(p)), 0, 0, 0, 0, (byte) IndexSlips.grace(p), (byte) 0);
    }

    // ------------------------------------------------------------------ the controls

    static boolean ready(ServerPlayer p) {
        return wearing(p) && p.isAlive() && !p.isSpectator() && Identity.bound(p.getMainHandItem());
    }

    /** The swing: Sword of Volition, whichever of the three is next. */
    public static void swing(ServerPlayer p) {
        if (DistortForm.on(p)) {
            DistortForm.swing(p);
            return;
        }
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill == S_GUARD) finish(p, s);
        if (s.skill >= S_CUT1 && s.skill <= S_CUT3) {
            s.queued = s.t >= 2;
            return;
        }
        if (s.skill == S_NONE) cut(p, s);
    }

    static void cut(ServerPlayer p, State s) {
        int n = now(p) < s.nextUntil ? s.next : 0;
        start(p, s, (byte) (S_CUT1 + n));
        s.next = (n + 1) % 3;
        s.target = MiddleKit.nearest(p, 6);
    }

    /** Right-click: The Will of the City; sneaking, Baleful Brand, or with the lock open the Distorted Blade. */
    public static void use(ServerPlayer p, boolean sneaking) {
        if (DistortForm.on(p)) {
            DistortForm.use(p, sneaking);
            return;
        }
        if (!ready(p)) return;
        State s = state(p);
        if (s.skill == S_GUARD || s.skill >= S_CUT1 && s.skill <= S_CUT3 && s.t >= NEXT[s.skill]) finish(p, s);
        if (s.skill != S_NONE) return;
        if (!sneaking) {
            if (!cool(p, s, CD_WILL)) return;
            start(p, s, S_WILL);
            s.target = MiddleKit.nearest(p, 9);
            return;
        }
        LivingEntity on = MiddleKit.nearest(p, 14);
        if (on == null || !p.hasLineOfSight(on)) {
            say(p, Component.translatable("message.projectminecraft.index_kit.nobody").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (open(p, s)) {
            start(p, s, S_BLADE);
            s.target = on;
        } else if (cool(p, s, CD_BRAND)) {
            start(p, s, S_BRAND);
            s.target = on;
        }
    }

    /** B: Blind Faith; sneaking, Forge. */
    public static void guard(ServerPlayer p, boolean sneaking) {
        if (DistortForm.on(p)) {
            DistortForm.endure(p);
            return;
        }
        if (!ready(p)) return;
        if (sneaking) {
            IndexSlips.forge(p);
            return;
        }
        State s = state(p);
        if (s.skill != S_NONE && s.skill > S_CUT3) return;
        if (!cool(p, s, CD_GUARD)) return;
        start(p, s, S_GUARD);
        s.answered = false;
        s.shield = p.getMaxHealth() * SHIELD * IndexSlips.shield(p);
        s.shieldUntil = now(p) + SHIELD_T;
        sound(p, ModSounds.INDEX_GUARD.get(), 1f, 0.95f);
        sync(p);
    }

    /** Whether it's ready again; if so it's used now. */
    static boolean cool(ServerPlayer p, State s, int cd) {
        int left = s.ready[cd] - now(p);
        if (left > 0) {
            say(p, Component.translatable("message.projectminecraft.middle_kit.cooldown", (left + 19) / 20).withStyle(ChatFormatting.GRAY));
            return false;
        }
        s.ready[cd] = now(p) + (int) (COOLDOWN[cd] * IndexSlips.cooldown(p));
        return true;
    }

    static void say(ServerPlayer p, Component c) {
        p.displayClientMessage(c, true);
    }

    static void start(ServerPlayer p, State s, byte skill) {
        s.skill = skill;
        s.t = 0;
        s.hit.clear();
        s.flyLeft = 0;
        s.target = null;
        s.queued = false;
        s.air = !p.onGround() && !p.isInWater() && !p.onClimbable();
        IndexSlips.began(p, skill);
        sync(p);
    }

    static void finish(ServerPlayer p, State s) {
        s.skill = S_NONE;
        s.t = 0;
        s.target = null;
        s.flyLeft = 0;
        s.queued = false;
        sync(p);
    }

    /** Changed back, died, logged out, a portal: nothing left going. */
    static void reset(ServerPlayer p) {
        DistortForm.clear(p);
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        s.kinds = s.openUntil = 0;
        s.shield = 0;
        s.nextUntil = 0;
        IndexSlips.clear(p);
        finish(p, s);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) reset(p);
    }

    // ------------------------------------------------------------------ the moves

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        if (!wearing(p) || !p.isAlive() || p.isSpectator()) {
            if (s.skill != S_NONE) reset(p);
            return;
        }
        if (s.shield > 0 && now(p) >= s.shieldUntil) s.shield = 0;
        if (s.told != tally(p, s)) sync(p);
        if (s.skill == S_NONE) return;
        s.t++;
        if (s.target != null && (!s.target.isAlive() || s.target.level() != p.level())) s.target = null;
        p.resetFallDistance();
        if (s.flyLeft > 0) {
            p.setDeltaMovement(s.fly.x, Math.min(p.getDeltaMovement().y, 0.02), s.fly.z);
            if (--s.flyLeft == 0) p.setDeltaMovement(p.getDeltaMovement().multiply(0.15, 1, 0.15));
            p.hurtMarked = true;
        }
        ServerLevel sl = p.serverLevel();
        switch (s.skill) {
            case S_CUT1 -> {
                if (s.t == 2) {
                    step(p, s, 2.4, 3);
                    sound(p, ModSounds.INDEX_SWING.get(), 0.95f, 1f);
                }
                if (s.t == LANDS[S_CUT1]) swung(p, s, blow(p, s, 3.9, 0.2, 4, 0, 0.35, 0.28));
            }
            case S_CUT2 -> {
                if (s.t == 3) {
                    step(p, s, 1.8, 3);
                    sound(p, ModSounds.INDEX_SWING_HEAVY.get(), 0.95f, 1f);
                }
                if (s.t == LANDS[S_CUT2]) {
                    swung(p, s, blow(p, s, 4.0, 0.3, 5, 0, 0.3, 0));
                    slam(p, sl, 2.6, 2.6);
                }
            }
            case S_CUT3 -> {
                if (s.t == 5) {
                    step(p, s, 3.2, 3);
                    sound(p, ModSounds.INDEX_THRUST.get(), 1f, 1f);
                }
                if (s.t == LANDS[S_CUT3]) swung(p, s, blow(p, s, 4.9, 0.75, 5, 1, 0.6, 0));
            }
            case S_WILL -> will(p, s, sl);
            case S_BRAND -> brand(p, s, sl);
            case S_BLADE -> blade(p, s, sl);
            case S_ANSWER -> {
                if (s.t == 1) step(p, s, 2.5, 3);
                if (s.t == 3 || s.t == 10) sound(p, ModSounds.INDEX_SWING.get(), 1f, s.t == 3 ? 1.12f : 0.95f);
                if (s.t == LANDS[S_ANSWER] && blow(p, s, 4.0, 0.0, answer(p, 5), 0, 0.2, 0)) learn(p, s, ANSWER);
                if (s.t == 9) step(p, s, 2.0, 2);
                if (s.t == ANSWER_2 && blow(p, s, 4.2, 0.0, answer(p, 6), 1, 0.6, 0)) learn(p, s, ANSWER);
            }
            default -> {}
        }
        if (s.skill == S_NONE) return;
        if (s.skill <= S_CUT3 && s.queued && s.t >= NEXT[s.skill]) {
            s.nextUntil = now(p) + 1;
            cut(p, s);
        } else if (s.t >= LASTS[s.skill]) {
            if (s.skill <= S_CUT3) s.nextUntil = now(p) + COMBO;
            finish(p, s);
        }
    }

    /** One of the three has landed: which kind of blow it was. (The odd ones first: a plain one's there any time.) */
    static void swung(ServerPlayer p, State s, boolean landed) {
        if (!landed) return;
        int could = 0;
        if (s.air && !p.onGround()) could |= FALLING;
        if (s.behind) could |= BEHIND;
        learn(p, s, (could & ~s.kinds) != 0 ? could : SWING);
    }

    /** The Will of the City: across him (to 5: half of what's coming is turned), in (to 10), round (11), and what it wrote (31). */
    static void will(ServerPlayer p, State s, ServerLevel sl) {
        if (s.t == 1) sound(p, ModSounds.INDEX_GUARD.get(), 0.7f, 1.1f);
        if (s.t == 6) {
            face(p, s);
            double far = s.target == null ? 3.5 : Math.min(7, s.target.distanceTo(p) - 1.9);
            if (far > 0.2) fly(s, (s.target == null ? look(p) : flat(s.target.position().subtract(p.position()))).scale(far / 4), 4);
            sl.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY(0.4), p.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
            sound(p, ModSounds.INDEX_DASH.get(), 1f, 1f);
        }
        if (s.t == 9) sound(p, ModSounds.INDEX_SWING_HEAVY.get(), 1.1f, 0.95f);
        if (s.t != LANDS[S_WILL]) return;
        if (blow(p, s, 4.4, -0.1, 7, 1, 0.25, 0)) learn(p, s, WILL);
        Vec3 at = p.position(), dir = look(p);
        Blades.fx(sl, Blades.FX_LETTERS, at.add(0, 1.0, 0), at.add(0, 1.0, 0).add(dir), 3.4);
        Blades.after(sl, HANGS, l -> {
            if (!p.isAlive() || p.level() != l || !wearing(p)) return;
            State now = state(p);
            boolean any = false;
            for (LivingEntity e : Blades.round(l, at, 4.6, 3, e -> WildHuntKit.foeOf(p, e))) {
                Vec3 d = e.position().subtract(at).multiply(1, 0, 1);
                if (d.length() > 1.2 && d.normalize().dot(dir) < -0.1) continue;
                any |= strike(p, now, e, 6, 1, S_WILL);
            }
            l.playSound(null, at.x, at.y + 1, at.z, ModSounds.INDEX_LETTERS.get(), SoundSource.PLAYERS, any ? 1f : 0.6f, 1f);
        });
    }

    /** Baleful Brand: written (to 16), and put to them wherever they've got to (20). */
    static void brand(ServerPlayer p, State s, ServerLevel sl) {
        if (s.target != null && s.t < LANDS[S_BRAND]) face(p, s);
        if (s.t == 1) {
            sound(p, ModSounds.INDEX_BRAND.get(), 1f, 1f);
            if (s.target != null) Blades.fx(sl, Blades.FX_BRAND, s.target.position(), s.target.position(), 1.6);
        }
        if (s.t >= 3 && s.t < 17 && s.t % 4 == 3) sound(p, ModSounds.INDEX_WRITE.get(), 0.9f, 0.9f + 0.015f * s.t);
        if (s.t != LANDS[S_BRAND] || s.target == null || s.target.distanceTo(p) > 20) return;
        LivingEntity e = s.target;
        s.hit.clear();
        if (!strike(p, s, e, 4, 3, S_BRAND)) return;
        e.addEffect(new MobEffectInstance(IndexEffects.LOCKED, 200));
        Vec3 c = e.getBoundingBox().getCenter();
        Blades.fx(sl, Proxy.FX_BURST, c, e.position(), 1.8);
        sound(p, ModSounds.INDEX_BRAND_BURST.get(), 1f, 1f);
        sl.playSound(null, e.blockPosition(), ModSounds.INDEX_LOCK.get(), SoundSource.PLAYERS, 1f, 1f);
        learn(p, s, BRAND);
    }

    /** The Distorted Blade: called (2), and down with his own (28). They're held where they are for it. */
    static void blade(ServerPlayer p, State s, ServerLevel sl) {
        if (s.target != null && s.t < LANDS[S_BLADE]) face(p, s);
        if (s.t == BLADE_CALL) {
            Vec3 from = s.target != null ? s.target.position().add(0, 0.5, 0) : p.position().add(look(p).scale(4)).add(0, 0.5, 0);
            Vec3 at = sl.clip(new ClipContext(from, from.subtract(0, 12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
            if (s.target != null) s.target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Blades.BLADE_T, 6, false, false));
            s.hit.clear();
            Blades.blade(sl, at, e -> WildHuntKit.foeOf(p, e), e -> {
                if (p.isAlive() && wearing(p)) strike(p, state(p), e, 18, 2, S_BLADE);
            });
        }
        if (s.t == LANDS[S_BLADE]) {
            slam(p, sl, 2.4, 2.2);
            s.openUntil = 0;
            s.kinds = 0;
            sound(p, ModSounds.INDEX_LOCK.get(), 0.8f, 0.9f);
            sync(p);
        }
    }

    // ------------------------------------------------------------------ the lock

    /** A kind of blow that's landed: a chain goes, if it's a new one. */
    static void learn(ServerPlayer p, State s, int could) {
        if (open(p, s) || s.skill == S_BLADE) return;
        int fresh = Integer.lowestOneBit(could & ~s.kinds);
        if (fresh == 0) return;
        s.kinds |= fresh;
        int n = Integer.bitCount(s.kinds);
        ServerLevel sl = p.serverLevel();
        if (n < NEED) {
            sound(p, ModSounds.INDEX_CHAIN_SNAP.get(), 0.8f, 0.9f + n * 0.08f);
            say(p, Component.translatable("message.projectminecraft.index_kit.chain", Component.translatable("message.projectminecraft.index_kit.kind." + KINDS[Integer.numberOfTrailingZeros(fresh)]), n, NEED));
        } else {
            s.kinds = 0;
            s.openUntil = now(p) + OPEN_T;
            com.slop.projectminecraft.index.IndexAdvancements.grant(p, "lock");
            sound(p, ModSounds.INDEX_UNLOCK.get(), 1f, 1f);
            sl.sendParticles(ParticleTypes.ENCHANTED_HIT, p.getX(), p.getY() + 1.1, p.getZ(), 40, 0.5, 0.6, 0.5, 0.4);
            Blades.fx(sl, Proxy.FX_BURST, p.position().add(0, 1.1, 0), p.position(), 2.5);
            say(p, Component.translatable("message.projectminecraft.index_kit.open").withStyle(ChatFormatting.AQUA));
        }
        sync(p);
    }

    // ------------------------------------------------------------------ helpers

    static Vec3 look(ServerPlayer p) {
        return Vec3.directionFromRotation(0, p.getYRot());
    }

    static Vec3 flat(Vec3 d) {
        return PinkyKit.flat(d);
    }

    static void fly(State s, Vec3 v, int ticks) {
        s.fly = v;
        s.flyLeft = ticks;
    }

    static void face(ServerPlayer p, State s) {
        if (s.target != null && !IndexSlips.looksAway(p)) p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, s.target.getEyePosition());
    }

    /** A step in at them, never closer than arm's length ({@code most} blocks over {@code ticks} ticks). */
    static void step(ServerPlayer p, State s, double most, int ticks) {
        if (s.target == null) return;
        face(p, s);
        double far = Math.min(most, s.target.distanceTo(p) - 2.2);
        if (far > 0.2) fly(s, flat(s.target.position().subtract(p.position())).scale(far / ticks), ticks);
    }

    /** Blind Faith's answer is harder with Grace to it. */
    static float answer(ServerPlayer p, float base) {
        return IndexSlips.grace(p) >= IndexSlips.ANSWERS ? base * 1.35f : base;
    }

    /** One blow on everyone in reach (cone by cosine): whether it landed on anyone. */
    static boolean blow(ServerPlayer p, State s, double reach, double cone, float base, int erosion, double push, double up) {
        s.hit.clear();
        s.behind = false;
        boolean any = false;
        Vec3 l = look(p);
        for (LivingEntity e : MiddleKit.victims(p, p.position(), reach, cone)) {
            boolean behind = Vec3.directionFromRotation(0, e.yBodyRot).dot(l) > 0.5;
            if (!strike(p, s, e, base, erosion, s.skill)) continue;
            any = true;
            s.behind |= behind;
            if (push > 0) com.slop.projectminecraft.ring.Rufo.throwBack(e, flat(e.position().subtract(p.position())), push, Math.max(0.08, up));
        }
        if (any) sound(p, (s.skill == S_ANSWER ? ModSounds.INDEX_CUT_QUICK : ModSounds.INDEX_CUT).get(), 1f, 0.95f + 0.1f * p.getRandom().nextFloat());
        return any;
    }

    /** {@code base}, by the ID damage setting, harder with the lock open and by what the slips give {@code what}; then its Erosion. Once a blow for each of them. */
    static boolean strike(ServerPlayer p, State s, LivingEntity e, float base, int erosion, int what) {
        if (com.slop.projectminecraft.ring.FauvistStudent.spares(p, e)) return false;
        float more = 1 + (open(p, s) || what == S_BLADE ? OPEN : 0) + IndexSlips.harder(p, what), theirs = 1 + IndexEffects.MORE * IndexEffects.erosion(e);
        more = Math.max(1, Math.min(more, MOST / theirs));
        e.invulnerableTime = 0;
        if (!e.hurt(p.damageSources().playerAttack(p), base * Config.ID_DAMAGE.get().floatValue() * more)) return false;
        IndexEffects.erode(e, erosion);
        p.setLastHurtMob(e);
        IndexSlips.landed(p, what, e, s.air);
        Blades.fx(p.serverLevel(), Proxy.FX_HIT_BLUE, e.getBoundingBox().getCenter(), e.position(), 1);
        return true;
    }

    /** His sword into the floor {@code ahead} of him. */
    static void slam(ServerPlayer p, ServerLevel sl, double ahead, double size) {
        Vec3 at = p.position().add(look(p).scale(ahead));
        Blades.fx(sl, Proxy.FX_SLAM_BLUE, at.add(0, 0.06, 0), at, size);
        sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(net.minecraft.core.BlockPos.containing(at).below())), at.x, at.y + 0.1, at.z, 22, 0.7, 0.1, 0.7, 0.15);
        sound(p, ModSounds.INDEX_SLAM.get(), 0.9f, 1f);
        for (ServerPlayer o : sl.getPlayers(o -> o.distanceToSqr(p) < 196)) Network.sendTo(o, FxPayload.at(FxPayload.SHAKE, at).to(new Vec3(0.28, 0, 0)));
    }

    static void sound(ServerPlayer p, SoundEvent e, float vol, float pitch) {
        p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(), e, SoundSource.PLAYERS, vol, pitch);
    }

    // ------------------------------------------------------------------ being hit

    /** Blind Faith (and the moment the Will of the City holds the blade across him): half, and what's left goes on the shield first. */
    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || !wearing(p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setAmount(event.getAmount() * DistortForm.through(p));
        State s = state(p);
        boolean real = p.invulnerableTime <= 10 && event.getAmount() > 0;
        if (s.skill == S_GUARD || s.skill == S_ANSWER || s.skill == S_WILL && s.t <= 10) event.setAmount(event.getAmount() * 0.5f);
        if (!real) return;
        if (s.shield > 0) {
            float takes = Math.min(s.shield, event.getAmount());
            s.shield -= takes;
            event.setAmount(event.getAmount() - takes);
            sound(p, ModSounds.INDEX_SHIELD.get(), 1f, s.shield > 0 ? 1.05f : 0.75f);
            if (event.getAmount() <= 0) {
                event.setCanceled(true);
                p.invulnerableTime = 20;
            }
        }
        if (s.skill == S_GUARD && !s.answered && event.getSource().getEntity() instanceof LivingEntity by && by != p && by.isAlive() && by.level() == p.level() && by.distanceToSqr(p) <= 144) {
            s.answered = true;
            sound(p, ModSounds.INDEX_PARRY.get(), 1.1f, 1f);
            start(p, s, S_ANSWER);
            s.target = by;
        }
    }

    // ------------------------------------------------------------------ tours

    /** Nothing cooling, the lock as given ({@code kinds}: how it stands; open: its half minute). */
    public static void tourReady(ServerPlayer p, int kinds, boolean open) {
        State s = state(p);
        java.util.Arrays.fill(s.ready, 0);
        s.nextUntil = 0;
        s.shield = 0;
        s.kinds = kinds;
        s.openUntil = open ? now(p) + OPEN_T : 0;
        finish(p, s);
    }

    public static void tourTier(ServerPlayer p, int tier) {
        var t = Identity.data(p).copy();
        t.putInt("tier" + Identity.INDEX, tier);
        Identity.save(p, t);
        sync(p);
    }

    /** What it's doing: skill, kinds, ticks the lock has left, the shield. */
    public static float[] tourState(ServerPlayer p) {
        State s = state(p);
        return new float[]{s.skill, s.kinds, Math.max(0, s.openUntil - now(p)), s.shield};
    }
}
