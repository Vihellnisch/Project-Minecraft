package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.siltcurrent.SiltEffects;
import com.slop.projectminecraft.network.KitPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.wildhunt.Dullahan;
import com.slop.projectminecraft.wildhunt.HeathcliffNpc;
import com.slop.projectminecraft.wildhunt.WildHunt;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Wild Hunt Identity's kit, as Limbus's Wild Hunt Heathcliff fights (the user's clips of each skill):
 * <ul>
 * <li><b>On foot.</b> The greatsword's swing is Beheading (a lunge and a slash; Sinking). Right-click: Memorial Procession
 * (the coffin bashed forward, two great sweeps, and a ghost of Dullahan stampedes through them). Sneak + right-click:
 * Requiem (tier III: the coffin flung over whoever's in front: caught inside, slashed, hauled back on its chain and smashed with the
 * sword till it bends, and they're thrown out; one too big for it is struck with the coffin, which is raised and slammed
 * down, purple thunder falling on them). Requiem gives a Coffin, and two more if it kills.</li>
 * <li><b>B:</b> Dullahan, ridden like a horse (B again to get down; sneaking doesn't). In the saddle: the swing is a dash and a
 * slash, right-click Memorial Procession, and sneak + right-click Requiem becomes Lament, Mourn, and Despair (tier III).</li>
 * <li><b>Coffin</b> (0 to 10, a kill each) feeds the Erlking (tier II, always on): an ally about to die near you is saved,
 * an enemy you kill rises as a ghost to fight for you a while: two Coffin each.</li>
 * </ul>
 * The client asks; this decides. What each player is doing goes to everyone who sees them ({@link KitPayload}).
 */
public final class WildHuntKit {
    private WildHuntKit() {}

    public static final byte S_NONE = 0, S_BEHEAD = 1, S_PROCESSION = 2, S_REQUIEM = 3, S_LAMENT = 4, S_DASH = 5;
    /** Lengths (ticks) and when they land. */
    public static final int SLASH = 12, SLASH_HIT = 5, DASH = 14, DASH_HIT = 6, MAX_COFFIN = 10,
            PROCESSION = 46, P_BASH = 6, P_SWEEP1 = 14, P_SWEEP2 = 26, P_GHOST = 34,
            REQUIEM = 68, R_THROW = 6, R_CATCH = 14, R_SLASH1 = 20, R_SLASH2 = 27, R_HAUL = 32, R_HELD = 42, R_SMASH = 52, R_FREE = 60,
            BIG = 66, B_SMACK = 12, B_BACK = 22, B_RAISED = 34, B_SLAM = 38;
    public static final int[] B_THUNDER = {38, 44, 50, 56};
    static final String ALLY = "projectminecraft_erlking_ally";
    /** The first five Coffin are held back: only what's above them raises the dead (two a time), never below five. */
    public static final int RAISE_AT = 5, RAISE_COST = 2;

    static final class State {
        byte skill;
        int t;
        final int[] ready = new int[8];
        /** Requiem's: whom it's thrown at, where the coffin comes down, whether they're too big for it, whether caught. */
        @Nullable LivingEntity target;
        @Nullable Vec3 at;
        boolean big, caught;
        @Nullable Dullahan mount;
        /** Struck already in this dash. */
        final java.util.Set<Integer> hit = new java.util.HashSet<>();
        /** Getting down by the B key (sneaking alone keeps you on, so sneak + right-click works in the saddle). */
        boolean letDown;
    }

    static final Map<UUID, State> STATES = new HashMap<>();
    /** The Erlking's risen ghosts: who they fight for, and when they crumble (server ticks). */
    static final Map<UUID, long[]> ALLIES = new HashMap<>();
    static final Map<UUID, UUID> ALLY_OWNER = new HashMap<>();

    /** Cooldown clock: the server's tick count (a player's own tickCount starts over on respawn and relog). */
    static int now(ServerPlayer p) {
        return p.server.getTickCount();
    }

    /** Leaving the world: nothing kept for the next one. */
    public static void clearStatics() {
        STATES.clear();
        ALLIES.clear();
        ALLY_OWNER.clear();
    }

    static State state(Player p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    // ------------------------------------------------------------------ the data: Coffin, tier

    public static int coffin(Player p) {
        return Identity.data(p).getInt("coffin");
    }

    static void setCoffin(ServerPlayer p, int c) {
        CompoundTag t = Identity.data(p).copy();
        t.putInt("coffin", Math.max(0, Math.min(MAX_COFFIN, c)));
        Identity.save(p, t);
        sync(p);
    }

    /** The Erlking answers at tier II. */
    public static boolean erlking(Player p) {
        return tier(p) >= 2;
    }

    /** The Wild Hunt's tier (1 on extraction, up to 3 by uptie). */
    public static int tier(Player p) {
        return Math.max(1, Identity.data(p).getInt("tier0"));
    }

    public static boolean wearing(Player p) {
        return Identity.active(p) == Identity.WILD_HUNT;
    }

    static void sync(ServerPlayer p) {
        State s = state(p);
        int now = now(p);
        Vec3 at = s.at == null ? Vec3.ZERO : s.at;
        Network.sendTo(p, new KitPayload(p.getId(), s.skill, coffin(p), tier(p), Math.max(0, s.ready[S_PROCESSION] - now),
                Math.max(0, s.ready[S_REQUIEM] - now), Math.max(0, s.ready[0] - now), (float) at.x, (float) at.y, (float) at.z, s.big));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(p, new KitPayload(p.getId(), s.skill, coffin(p), tier(p), 0, 0, 0,
                (float) at.x, (float) at.y, (float) at.z, s.big));
    }

    // ------------------------------------------------------------------ the controls

    /** The greatsword's swing (the client asks: it never lands a plain hit): Beheading, or in the saddle a dash and a slash. */
    public static void swing(ServerPlayer p) {
        if (!wearing(p) || !p.isAlive() || p.isSpectator() || !Identity.bound(p.getMainHandItem())) return;
        State s = state(p);
        if (s.skill != S_NONE) return;
        start(p, s, p.getVehicle() instanceof Dullahan ? S_DASH : S_BEHEAD);
    }

    /** The greatsword used: Memorial Procession, or (sneaking) Requiem; in the saddle Requiem is Lament, Mourn, and Despair. */
    public static void useSword(ServerPlayer p, boolean sneaking) {
        if (!wearing(p) || !p.isAlive() || p.isSpectator() || !Identity.bound(p.getMainHandItem())) return;
        State s = state(p);
        if (s.skill != S_NONE) return;
        boolean riding = p.getVehicle() instanceof Dullahan;
        if (!sneaking) {
            if (s.ready[S_PROCESSION] > now(p)) return;
            start(p, s, S_PROCESSION);
            return;
        }
        // Requiem and Lament (S3 and S3-2) both come with the third uptie, as in Limbus
        if (tier(p) < 3) {
            deny(p, "message.projectminecraft.kit.tier", 3);
            return;
        }
        if (s.ready[S_REQUIEM] > now(p)) return;
        // whom it's for: the nearest in front within reach (or it comes down on the ground ahead)
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        LivingEntity best = null;
        double bd = 9;
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(9, 3, 9), e -> foe(p, e))) {
            Vec3 to = e.position().subtract(p.position()).multiply(1, 0, 1);
            double d = to.length();
            if (d < bd && (d < 1.2 || to.normalize().dot(f) > 0.45)) {
                bd = d;
                best = e;
            }
        }
        s.target = best;
        s.big = best != null && (best.getBbWidth() > 1.1 || best.getBbHeight() > 2.4);
        s.at = best != null ? best.position() : p.position().add(f.scale(4.5));
        s.caught = false;
        start(p, s, riding ? S_LAMENT : S_REQUIEM);
        setCoffin(p, coffin(p) + 1);     // a Coffin for its use
    }

    /** B: Dullahan up from the mist and into the saddle, or back down. */
    public static void mount(ServerPlayer p) {
        if (!wearing(p) || !p.isAlive() || p.isSpectator()) return;
        State s = state(p);
        if (p.getVehicle() instanceof Dullahan) {
            s.letDown = true;
            p.stopRiding();
            s.letDown = false;
            return;
        }
        if (s.skill != S_NONE || s.ready[0] > now(p) || p.isPassenger()) return;
        ServerLevel level = p.serverLevel();
        Dullahan d = ModEntities.DULLAHAN.get().create(level);
        if (d == null) return;
        d.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        d.forPlayer(p);
        level.addFreshEntity(d);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.2, p.getZ(), 30, 0.8, 1.0, 1.6, 0.03);
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.WH_WHINNY.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
        if (!p.startRiding(d, true)) {
            d.discard();
            return;
        }
        s.mount = d;
        sync(p);
    }

    static void deny(ServerPlayer p, String key, int n) {
        p.displayClientMessage(Component.translatable(key, n).withStyle(ChatFormatting.GRAY), true);
    }

    static void start(ServerPlayer p, State s, byte skill) {
        s.skill = skill;
        s.t = 0;
        sync(p);
    }

    static void finish(ServerPlayer p, State s, int cooldownTicks) {
        if (cooldownTicks > 0) s.ready[s.skill == S_LAMENT ? S_REQUIEM : s.skill] = now(p) + cooldownTicks;
        s.skill = S_NONE;
        s.t = 0;
        s.target = null;
        s.at = null;
        s.caught = false;
        sync(p);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        if (!wearing(p) || !p.isAlive()) {
            if (s.skill != S_NONE) finish(p, s, 0);
            if (s.mount != null) dismount(p, s);
            return;
        }
        if (s.mount != null && p.getVehicle() != s.mount) dismount(p, s);
        if (s.skill == S_NONE) return;
        s.t++;
        ServerLevel level = p.serverLevel();
        switch (s.skill) {
            case S_BEHEAD -> {
                if (s.t == 1) level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.1f, 0.6f);
                if (s.t == SLASH_HIT) arc(p, level, 7, 1, 3.8, 0.2);
                if (s.t >= SLASH) finish(p, s, 0);
            }
            case S_DASH -> {
                if (s.t == 1) {
                    s.hit.clear();
                    level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), com.slop.projectminecraft.registry.ModSounds.WH_GALLOP.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
                }
                if (s.t == DASH_HIT) {
                    level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, 0.5f);
                    arc(p, level, 0, 0, 5.6, -0.1);    // the sweep's look
                }
                // the blade along the whole run: whatever it passes, once
                if (s.t >= 2 && s.t <= DASH_HIT + 3 && p.getVehicle() instanceof Dullahan d) {
                    Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
                    AABB box = d.getBoundingBox().inflate(2.4, 1.0, 2.4).expandTowards(f.scale(2.5));
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> foe(p, e)))
                        if (s.hit.add(e.getId())) strike(p, e, 8, 1, f.scale(0.6).add(0, 0.25, 0));
                }
                if (s.t >= DASH) finish(p, s, 6);
            }
            case S_PROCESSION -> procession(p, s, level);
            case S_REQUIEM, S_LAMENT -> {
                if (s.big) requiemBig(p, s, level);
                else requiem(p, s, level);
            }
            default -> finish(p, s, 0);
        }
    }

    static void dismount(ServerPlayer p, State s) {
        Dullahan d = s.mount;
        s.mount = null;
        if (d != null) {
            s.letDown = true;
            try {
                if (p.getVehicle() == d) p.stopRiding();
                if (d.isAlive()) d.vanishNow();
            } finally {
                s.letDown = false;
            }
        }
        s.ready[0] = now(p) + 60;
        sync(p);
    }

    // ------------------------------------------------------------------ the skills

    static float damage(float base) {
        return base * Config.ID_DAMAGE.get().floatValue();
    }

    /** Whom the kit's blows land on: not you, other players, your pets, the Erlking's ghosts, Heathcliff, your horse. */
    static boolean foe(ServerPlayer p, LivingEntity e) {
        if (e == p || !e.isAlive() || e instanceof Player || e instanceof Dullahan || e instanceof HeathcliffNpc) return false;
        if (e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())) return false;
        return !e.getTags().contains(ALLY);
    }

    public static void strike(ServerPlayer p, LivingEntity e, float base, int sinking, Vec3 push) {
        if (!foe(p, e)) return;
        e.invulnerableTime = 0;
        if (e.hurt(p.damageSources().playerAttack(p), damage(base))) {
            if (sinking > 0) SiltEffects.sink(e, sinking, p);
            e.push(push.x, push.y, push.z);
            e.hurtMarked = true;
        }
    }

    public static boolean foeOf(ServerPlayer p, LivingEntity e) {
        return foe(p, e);
    }

    /** Everyone in an arc in front (radius r, half-angle by cos): a purple sweep where it passes. */
    static void arc(ServerPlayer p, ServerLevel level, float base, int sinking, double reach, double cos) {
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 side = new Vec3(-f.z, 0, f.x);
        double y = p.getY() + (p.getVehicle() instanceof Dullahan ? 2.6 : 1.1);
        for (int i = -6; i <= 6; i++) {
            double a = i / 6.0 * 1.2;
            Vec3 c = p.position().add(f.scale(Math.cos(a) * reach * 0.8)).add(side.scale(Math.sin(a) * reach * 0.8));
            level.sendParticles(new DustParticleOptions(new Vector3f(0.62f, 0.25f, 0.9f), 1.6f), c.x, y, c.z, 2, 0.1, 0.05, 0.1, 0);
        }
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + f.x * 1.8, y, p.getZ() + f.z * 1.8, 1, 0, 0, 0, 0);
        if (base <= 0) return;
        // from the saddle it reaches further and down to the ground (they're well below you up there)
        boolean saddle = p.getVehicle() instanceof Dullahan;
        double r = saddle ? reach + 1.6 : reach;
        Vec3 from = saddle ? p.getVehicle().position() : p.position();
        AABB box = saddle ? p.getVehicle().getBoundingBox().inflate(r, 1.5, r) : p.getBoundingBox().inflate(r, 2, r);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> foe(p, e))) {
            Vec3 to = e.position().subtract(from).multiply(1, 0, 1);
            if (to.length() > r + e.getBbWidth() / 2 || to.lengthSqr() > 0.2 && to.normalize().dot(f) < (saddle ? Math.min(cos, -0.1) : cos)) continue;
            strike(p, e, base, sinking, to.normalize().scale(0.5).add(0, 0.2, 0));
        }
    }

    /** Memorial Procession: the coffin bashed forward, two great sweeps, and Dullahan's ghost stampeding through them. */
    static void procession(ServerPlayer p, State s, ServerLevel level) {
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        if (s.t == 2) level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.3f, 0.6f);
        if (s.t == P_BASH) {
            level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.PLAYERS, 1.0f, 0.6f);
            Entity base = p.getVehicle() instanceof Dullahan d ? d : p;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, base.getBoundingBox().inflate(3, 1.5, 3), e -> foe(p, e)))
                if (e.position().subtract(base.position()).multiply(1, 0, 1).normalize().dot(f) > 0.3) strike(p, e, 5, 0, f.scale(0.9).add(0, 0.3, 0));
        }
        if (s.t == P_SWEEP1 || s.t == P_SWEEP2) {
            level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.3f, s.t == P_SWEEP1 ? 0.55f : 0.45f);
            arc(p, level, 7, 1, 4.4, -0.2);
        }
        if (s.t == P_GHOST) {
            // the horn, and Dullahan's ghost out of the mist behind, through everything ahead
            level.playSound(null, p.getX(), p.getY(), p.getZ(), com.slop.projectminecraft.registry.ModSounds.WH_HORN.get(), SoundSource.PLAYERS, 2.5f, 1.0f);
            // on foot one; in the saddle three, a triangle with the middle one a little ahead
            Vec3 side = new Vec3(-f.z, 0, f.x);
            double[][] spots = p.getVehicle() instanceof Dullahan ? new double[][]{{0, 1.6}, {-2.4, 0}, {2.4, 0}} : new double[][]{{0, 0}};
            for (double[] sp : spots) {
                Dullahan d = ModEntities.DULLAHAN.get().create(level);
                if (d == null) continue;
                Vec3 from = p.position().subtract(f.scale(3)).add(side.scale(sp[0])).add(f.scale(sp[1]));
                d.moveTo(from.x, p.getVehicle() instanceof Dullahan v ? v.getY() : p.getY(), from.z, p.getYRot(), 0);
                level.addFreshEntity(d);
                WildHunt.makeGhost(d, -1);
                d.kitStampede(p, f, 20, 8);
            }
        }
        if (s.t >= PROCESSION) finish(p, s, Config.ID_PROCESSION_CD.get() * 20);
    }

    /** Where Requiem's coffin is at tick k (the server holds whoever's caught there; the client draws it the same way). */
    public static Vec3 coffinAt(int k, Vec3 hand, Vec3 at, Vec3 front) {
        if (k < R_THROW) return hand;
        if (k < R_CATCH) {
            double u = (k - R_THROW) / (double) (R_CATCH - R_THROW);
            return hand.lerp(at, u).add(0, Math.sin(u * Math.PI) * 2.2, 0);
        }
        if (k < R_HAUL) return at;
        if (k < R_HELD) {
            double u = (k - R_HAUL) / (double) (R_HELD - R_HAUL);
            u = u * u * (3 - 2 * u);
            return at.lerp(front, u).add(0, Math.sin(u * Math.PI) * 0.8, 0);
        }
        return front;
    }

    /** Where it's hauled in to: just in front of them. */
    public static Vec3 front(Player p) {
        return p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(p.getVehicle() instanceof Dullahan ? 2.6 : 1.9));
    }

    /**
     * Requiem (and in the saddle Lament, Mourn, and Despair): the coffin flung on its chain over them, caught inside, two
     * slashes at it, hauled back, the sword raised and brought down on it as hard as can be: it bends, and they're flung out.
     */
    static void requiem(ServerPlayer p, State s, ServerLevel level) {
        Vec3 front = front(p);
        Vec3 c = coffinAt(s.t, p.position().add(0, 1.2, 0), s.at, front);
        if (s.t == 2) level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.3f, 0.5f);
        if (s.t == R_THROW) level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, 0.4f);
        if (s.t == R_CATCH) {
            level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_CREAK.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
            level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_SLAM.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), c.x, c.y + 0.1, c.z, 30, 0.8, 0.1, 0.8, 0.15);
            s.caught = s.target != null && s.target.isAlive() && s.target.position().distanceTo(s.at) < 3.5;
            if (s.caught) strike(p, s.target, 4, 1, Vec3.ZERO);
        }
        if (s.t == R_SLASH1 || s.t == R_SLASH2) {
            level.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, s.t == R_SLASH1 ? 0.6f : 0.5f);
            level.sendParticles(new DustParticleOptions(new Vector3f(0.62f, 0.25f, 0.9f), 1.8f), c.x, c.y + 1, c.z, 16, 0.7, 0.7, 0.7, 0);
            if (s.caught) strike(p, s.target, 3, 1, Vec3.ZERO);
        }
        if (s.t == R_HAUL) level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.5f, 0.5f);
        if (s.t == R_SMASH) {
            level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_SLAM.get(), SoundSource.PLAYERS, 1.8f, 1.0f);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.PLAYERS, 1.4f, 0.6f);
            level.sendParticles(new DustParticleOptions(new Vector3f(0.7f, 0.04f, 0.06f), 2.0f), c.x, c.y + 1, c.z, 40, 0.6, 0.8, 0.6, 0);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), c.x, c.y + 1, c.z, 30, 0.5, 0.8, 0.5, 0.2);
            if (s.caught) strike(p, s.target, 14, 2, Vec3.ZERO);
        }
        // whoever's inside stays inside (kept at its foot) until it bursts
        if (s.caught && s.t > R_CATCH && s.t < R_FREE) {
            if (!s.target.isAlive() || s.target.level() != level) s.caught = false;
            else {
                s.target.teleportTo(c.x, c.y, c.z);
                s.target.setDeltaMovement(Vec3.ZERO);
                s.target.hurtMarked = true;
            }
        }
        if (s.t == R_FREE) {
            level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_CREAK.get(), SoundSource.PLAYERS, 1.4f, 1.0f);
            if (s.caught && s.target.isAlive()) {
                Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
                s.target.push(f.x * 1.4, 0.6, f.z * 1.4);
                s.target.hurtMarked = true;
            }
            s.caught = false;
        }
        if (s.t >= REQUIEM) finish(p, s, (s.skill == S_LAMENT ? Config.ID_LAMENT_CD.get() : Config.ID_REQUIEM_CD.get()) * 20);
    }

    /** Requiem on one too big for the coffin: struck with it, pulled back, raised and slammed down, purple thunder on them. */
    static void requiemBig(ServerPlayer p, State s, ServerLevel level) {
        if (s.target != null && (s.target.level() != level || s.target.distanceTo(p) > 24)) s.target = null;
        Vec3 at = s.target != null && s.target.isAlive() ? s.target.position() : s.at;
        if (s.t == 2) level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.3f, 0.5f);
        if (s.t == B_SMACK) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.PLAYERS, 1.4f, 0.5f);
            if (s.target != null) strike(p, s.target, 5, 1, Vec3.ZERO);
        }
        if (s.t == B_BACK) level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.5f, 0.5f);
        if (s.t == B_SLAM) {
            level.playSound(null, at.x, at.y, at.z, com.slop.projectminecraft.registry.ModSounds.WH_COFFIN_SLAM.get(), SoundSource.PLAYERS, 1.8f, 1.0f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState()), at.x, at.y + 0.1, at.z, 50, 1.2, 0.1, 1.2, 0.2);
            if (s.target != null) strike(p, s.target, 9, 2, Vec3.ZERO);
        }
        for (int k : B_THUNDER)
            if (s.t == k) {
                // purple thunder: a jagged bolt down on them, a flash and smoke where it lands
                double ox = (level.random.nextDouble() - 0.5) * 1.6, oz = (level.random.nextDouble() - 0.5) * 1.6;
                double x = at.x + ox, z = at.z + oz, y = at.y;
                double px = x, pz = z;
                for (int i = 0; i < 22; i++) {
                    double h = 11 - i * 0.5;
                    px += (level.random.nextDouble() - 0.5) * 0.5;
                    pz += (level.random.nextDouble() - 0.5) * 0.5;
                    level.sendParticles(new DustParticleOptions(new Vector3f(0.78f, 0.45f, 1.0f), 2.2f), px, y + h, pz, 3, 0.03, 0.12, 0.03, 0);
                }
                level.sendParticles(ParticleTypes.END_ROD, x, y + 0.3, z, 12, 0.3, 0.1, 0.3, 0.08);
                level.sendParticles(new DustParticleOptions(new Vector3f(0.55f, 0.2f, 0.75f), 3.0f), x, y + 0.4, z, 24, 0.9, 0.3, 0.9, 0);
                level.sendParticles(ParticleTypes.EXPLOSION, x, y + 0.6, z, 1, 0, 0, 0, 0);
                level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.9f, 1.3f);
                if (s.target != null && s.target.isAlive()) strike(p, s.target, 1.5f, 0, Vec3.ZERO);
            }
        if (s.t >= BIG) finish(p, s, (s.skill == S_LAMENT ? Config.ID_LAMENT_CD.get() : Config.ID_REQUIEM_CD.get()) * 20);
    }

    // ------------------------------------------------------------------ Coffin, the Erlking

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide || !(dead.level() instanceof ServerLevel level)) return;
        // Call of the Erlking: an ally about to die near a Wild Hunt with it on (and 2 Coffin) is saved; never the Hunt themself
        if (allyOfSomeone(dead) && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            for (ServerPlayer p : level.players()) {
                if (p == dead || !p.isAlive() || p.isSpectator() || !wearing(p) || !erlking(p) || coffin(p) < 2 || p.distanceTo(dead) > 16 || !allyOf(p, dead)) continue;
                event.setCanceled(true);
                dead.setHealth(dead.getMaxHealth() * 0.5f);
                WildHunt.makeGhost(dead, 100);
                level.sendParticles(ParticleTypes.SOUL, dead.getX(), dead.getY() + 1, dead.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
                level.playSound(null, dead.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 0.6f);
                setCoffin(p, coffin(p) - 2);
                p.displayClientMessage(Component.translatable("message.projectminecraft.kit.saved", dead.getDisplayName()).withStyle(ChatFormatting.AQUA), true);
                return;
            }
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || !wearing(p) || dead == p) return;
        State s = state(p);
        // a Coffin a kill; two more for one Requiem (or Lament) kills
        boolean requiem = s.skill == S_REQUIEM || s.skill == S_LAMENT;
        setCoffin(p, coffin(p) + (requiem ? 3 : 1));
        // an enemy killed rises as a ghost to fight for you, paid from the Coffin above the first five (5 -> 6 isn't enough;
        // reaching 7 raises it and drops back to 5); not the strong ones, nor bosses
        if (erlking(p) && coffin(p) - RAISE_COST >= RAISE_AT && dead instanceof Mob m && dead instanceof Enemy && !dead.getTags().contains(ALLY) && dead.getMaxHealth() <= 120) raise(p, m, level);
    }

    static boolean allyOfSomeone(LivingEntity e) {
        return e instanceof Player || e instanceof OwnableEntity o && o.getOwnerUUID() != null;
    }

    static boolean allyOf(ServerPlayer p, LivingEntity e) {
        return e instanceof Player || e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID());
    }

    static void raise(ServerPlayer p, Mob dead, ServerLevel level) {
        Entity made = dead.getType().create(level);
        if (!(made instanceof Mob m)) return;
        m.moveTo(dead.getX(), dead.getY(), dead.getZ(), dead.getYRot(), 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        // no jockeys: a rider or mount made with it wouldn't be one of ours
        m.getPassengers().forEach(Entity::discard);
        if (m.getVehicle() != null) {
            Entity v = m.getVehicle();
            m.stopRiding();
            v.discard();
        }
        m.addTag(ALLY);
        m.setPersistenceRequired();
        m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 60, 0, false, false));
        // how long by how strong: the weak a good while, the strong only a little (listed before it joins the world: the
        // check for ones left over from an old session turns away any risen it doesn't know)
        float hp = dead.getMaxHealth();
        int life = hp <= 30 ? 400 : hp <= 60 ? 300 : 180;
        ALLIES.put(m.getUUID(), new long[]{level.getGameTime() + life});
        ALLY_OWNER.put(m.getUUID(), p.getUUID());
        level.addFreshEntity(m);
        WildHunt.makeGhost(m, -1);
        setCoffin(p, coffin(p) - RAISE_COST);
        level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY() + 1, m.getZ(), 24, 0.4, 0.8, 0.4, 0.05);
        level.playSound(null, m.blockPosition(), com.slop.projectminecraft.registry.ModSounds.WH_WISP.get(), SoundSource.PLAYERS, 0.6f, 1.0f);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        long now = event.getServer().overworld().getGameTime();
        for (Iterator<Map.Entry<UUID, long[]>> it = ALLIES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, long[]> e = it.next();
            Entity ent = null;
            for (ServerLevel l : event.getServer().getAllLevels()) if ((ent = l.getEntity(e.getKey())) != null) break;
            if (!(ent instanceof Mob m) || !m.isAlive()) {
                it.remove();
                ALLY_OWNER.remove(e.getKey());
                continue;
            }
            ServerLevel level = (ServerLevel) m.level();
            if (level.getGameTime() >= e.getValue()[0]) {
                level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY() + 1, m.getZ(), 14, 0.3, 0.6, 0.3, 0.04);
                m.discard();
                it.remove();
                ALLY_OWNER.remove(e.getKey());
                continue;
            }
            // fights what's near its master
            if (m.tickCount % 10 == 0) {
                ServerPlayer owner = event.getServer().getPlayerList().getPlayer(ALLY_OWNER.get(e.getKey()));
                Vec3 c = owner != null && owner.level() == level ? owner.position() : m.position();
                LivingEntity best = null;
                double bd = 18 * 18;
                for (Mob o : level.getEntitiesOfClass(Mob.class, new AABB(c, c).inflate(18), o -> o instanceof Enemy && o.isAlive() && !o.getTags().contains(ALLY))) {
                    double d = o.distanceToSqr(m);
                    if (d < bd) {
                        bd = d;
                        best = o;
                    }
                }
                m.setTarget(best);
                if (best == null && owner != null && owner.level() == level && m.distanceTo(owner) > 6) m.getNavigation().moveTo(owner, 1.2);
            }
        }
    }

    /** The risen leave nothing behind (no loot, no XP, no slime splitting into new ones). */
    @SubscribeEvent
    public static void onAllyDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (event.getEntity().getTags().contains(ALLY)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAllyXp(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) {
        if (event.getEntity().getTags().contains(ALLY)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        // the risen never turn on players or each other
        LivingEntity t = event.getNewAboutToBeSetTarget();
        if (event.getEntity().getTags().contains(ALLY) && t != null && (t instanceof Player || t.getTags().contains(ALLY))) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        // one left over from an old session crumbles
        if (!event.getLevel().isClientSide && event.getEntity().getTags().contains(ALLY) && !ALLIES.containsKey(event.getEntity().getUUID())) event.setCanceled(true);
    }

    /** In the saddle you hit harder and are hit harder (Limbus's +Offense / -Defense). */
    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity hurt = event.getEntity();
        if (hurt instanceof ServerPlayer p && wearing(p) && p.getVehicle() instanceof Dullahan) event.setNewDamage(event.getNewDamage() * 1.25f);
        if (event.getSource().getEntity() instanceof ServerPlayer p && wearing(p) && hurt != p && p.getVehicle() instanceof Dullahan)
            event.setNewDamage(event.getNewDamage() * 1.25f);
    }

    /** The Erlking's risen never hurt their side: players, pets, each other (a slime's touch, a creeper's burst). */
    @SubscribeEvent
    public static void onAllyHit(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        Entity by = event.getSource().getEntity(), direct = event.getSource().getDirectEntity();
        boolean fromAlly = by != null && by.getTags().contains(ALLY) || direct != null && direct.getTags().contains(ALLY);
        if (!fromAlly) return;
        LivingEntity hurt = event.getEntity();
        if (hurt instanceof Player || hurt.getTags().contains(ALLY) || hurt instanceof OwnableEntity o && o.getOwnerUUID() != null || hurt instanceof Dullahan)
            event.setCanceled(true);
    }

    /**
     * A ghost that bursts (a creeper of the hunt's, or one risen for you): its effects cleared first, or the lingering
     * cloud it leaves would hand the ghost look (and whatever else) to whoever walks in.
     */
    @SubscribeEvent
    public static void onBurst(net.neoforged.neoforge.event.level.ExplosionEvent.Start event) {
        Entity src = event.getExplosion().getDirectSourceEntity();
        if (src instanceof net.minecraft.world.entity.monster.Creeper c && (WildHunt.isGhost(c) || c.getTags().contains(ALLY))) c.removeAllEffects();
    }

    /** Sneaking doesn't get you off Dullahan (sneak + right-click is Lament): B does, or anything that isn't you. */
    @SubscribeEvent
    public static void onDismount(net.neoforged.neoforge.event.entity.EntityMountEvent event) {
        if (!event.isDismounting() || !(event.getEntityMounting() instanceof ServerPlayer p) || !(event.getEntityBeingMounted() instanceof Dullahan d)) return;
        State s = STATES.get(p.getUUID());
        if (s == null || s.mount != d || s.letDown || !p.isAlive() || !wearing(p) || !d.isAlive()) return;
        if (p.isShiftKeyDown()) event.setCanceled(true);
    }

    /** Changed back (or died): nothing left going. */
    static void reset(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        if (s.mount != null) dismount(p, s);
        s.skill = S_NONE;
        s.t = 0;
        s.target = null;
        s.at = null;
        s.caught = false;
        s.big = false;
        s.hit.clear();
        sync(p);
    }

    /** (Tours: what they're doing.) */
    public static String debugSkill(ServerPlayer p) {
        State s = state(p);
        return "skill " + s.skill + (s.skill == S_LAMENT ? " (Lament)" : s.skill == S_REQUIEM ? " (Requiem)" : s.skill == S_PROCESSION ? " (Procession)" : "") + " riding " + (p.getVehicle() != null);
    }

    /** (Tours: every cooldown done.) */
    public static void tourReady(ServerPlayer p) {
        java.util.Arrays.fill(state(p).ready, 0);
        sync(p);
    }

    /** (Tours: a tier and some Coffin straight away.) */
    public static void tourSetup(ServerPlayer p, int tier, int coffin) {
        CompoundTag t = Identity.data(p).copy();
        t.putInt("tier0", tier);
        t.putInt("coffin", coffin);
        Identity.save(p, t);
        sync(p);
    }

    // ------------------------------------------------------------------ uptie

    /** Uptie at Faust's terminal: Threads for the next tier. */
    public static void uptie(ServerPlayer p) {
        if (!BusCalls.atBus(p) || (Identity.synced(p) & 1) == 0) return;
        int tier = tier(p);
        if (tier >= 3) return;
        int cost = tier == 1 ? Config.UPTIE_2.get() : Config.UPTIE_3.get();
        var inv = p.getInventory();
        if (inv.countItem(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get()) < cost) return;
        int left = cost;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            var st = inv.getItem(i);
            if (!st.is(com.slop.projectminecraft.registry.ModItems.WILD_HUNT_THREAD.get())) continue;
            int n = Math.min(left, st.getCount());
            st.shrink(n);
            left -= n;
        }
        CompoundTag t = Identity.data(p).copy();
        t.putInt("tier0", tier + 1);
        Identity.save(p, t);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4f, 0.8f);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 0.7f);
        p.displayClientMessage(Component.translatable("message.projectminecraft.faust.say",
                Component.translatable("message.projectminecraft.faust.uptie" + (tier + 1)).withStyle(ChatFormatting.GRAY)), false);
        sync(p);
        Identity.sync(p);
        Identity.sendTerminal(p, false);
    }
}
