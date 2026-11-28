package com.slop.projectminecraft.abno.dreaming;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Ecstasy's candy bubbles: two per use (the second a moment after the first), out of the shark's mouth along the shooter's
 * look, a block and a quarter a tick for 10 blocks (LobCorp's range); a wall pops one, the first creature it touches takes
 * White damage. A hit has a 1 in 4 chance to leave Candy (1 in 5 of those Grape); a Candy target takes 50% more from the
 * bubbles, Grape 100%. Passives: every 5th bubble a player fires is a Grape (sure to leave Grape Candy), every 6th
 * leaves a Rainbow Sea where it ends; Seeing the Ocean bends them toward whatever is ahead; in resonance 5% curse what they
 * hit and bless the shooter.
 */
public final class EcstasyShots {
    private EcstasyShots() {
    }

    public static final float DAMAGE = 5f;
    static final double SPEED = 1.25;
    static final int LIFE = 8, SECOND = 4;

    static final class Shot {
        final ServerLevel level;
        final UUID owner;
        Vec3 pos;
        Vec3 vel;
        int life = LIFE, delay;
        boolean grape, sea, blessed;

        Shot(ServerLevel level, UUID owner, Vec3 pos, Vec3 vel, int delay) {
            this.level = level;
            this.owner = owner;
            this.pos = pos;
            this.vel = vel;
            this.delay = delay;
        }
    }

    static final List<Shot> SHOTS = new ArrayList<>();
    /** Tours: hits so far (and the last damage dealt). */
    public static int hits;
    public static float lastDamage;

    /** Bubbles each player has fired (Grape Day and Rainbow Sea count them). */
    static final java.util.Map<UUID, Integer> COUNT = new java.util.HashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        SHOTS.clear();
        COUNT.clear();
    }
    public static float BLESS_CHANCE = 0.05f;   // (tours raise it)

    public static void fire(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
        Vec3 mouth = p.getEyePosition().add(look.scale(0.9)).add(side.scale(0.25)).add(0, -0.25, 0);
        boolean res = DreamingGear.resonating(p);
        for (int k = 0; k < 2; k++) {
            Shot s = new Shot(p.serverLevel(), p.getUUID(), mouth, look.scale(SPEED), k == 0 ? 0 : SECOND);
            int n = COUNT.merge(p.getUUID(), 1, Integer::sum);
            s.grape = n % 5 == 0;
            s.sea = n % 6 == 0;
            s.blessed = res && p.getRandom().nextFloat() < BLESS_CHANCE;
            SHOTS.add(s);
        }
        p.level().playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ECSTASY_SHOT.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || SHOTS.isEmpty()) return;
        for (var it = SHOTS.iterator(); it.hasNext(); ) {
            Shot s = it.next();
            if (s.level != level) continue;
            if (s.delay > 0) {
                // the second bubble waits, then leaves from where the shooter's mouth is now
                if (--s.delay == 0) {
                    if (!(level.getEntity(s.owner) instanceof ServerPlayer p) || !p.isAlive()) {
                        it.remove();
                        continue;
                    }
                    Vec3 look = p.getLookAngle();
                    Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
                    s.pos = p.getEyePosition().add(look.scale(0.9)).add(side.scale(0.25)).add(0, -0.25, 0);
                    s.vel = look.scale(SPEED);
                    level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ECSTASY_SHOT.get(), SoundSource.PLAYERS, 0.9f, 1.15f);
                }
                continue;
            }
            if (step(level, s)) it.remove();
        }
    }

    /** One tick of a bubble; true when it's done. */
    static boolean step(ServerLevel level, Shot s) {
        if (--s.life < 0) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, s.pos.x, s.pos.y, s.pos.z, 6, 0.15, 0.15, 0.15, 0.04);
            if (s.sea) DreamingGear.pools(level, s.pos, 1, DreamingGear.SEA_TICKS);
            return true;
        }
        LivingEntity shooter = level.getEntity(s.owner) instanceof LivingEntity le0 ? le0 : null;
        if (shooter != null && shooter.hasEffect(DreamingBlocks.OCEAN)) {
            // Seeing the Ocean: the bubble bends toward the nearest creature ahead
            LivingEntity aim = null;
            double bd = 100;
            Vec3 dir = s.vel.normalize();
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.pos, s.pos).inflate(8), v -> v != shooter && v.isAlive() && !v.isSpectator()
                    && !(v instanceof net.minecraft.world.entity.player.Player))) {
                Vec3 to = v.getBoundingBox().getCenter().subtract(s.pos);
                double d = to.lengthSqr();
                if (d < bd && to.normalize().dot(dir) > 0.4) {
                    bd = d;
                    aim = v;
                }
            }
            if (aim != null) s.vel = dir.scale(0.55).add(aim.getBoundingBox().getCenter().subtract(s.pos).normalize().scale(0.45)).normalize().scale(SPEED);
        }
        Vec3 next = s.pos.add(s.vel);
        // walls pop it (checked along the way, so it can't skip through a thin one)
        var clip = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new net.minecraft.world.level.ClipContext(s.pos, next, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        Vec3 end = clip.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? next : clip.getLocation();
        LivingEntity owner = level.getEntity(s.owner) instanceof LivingEntity le ? le : null;
        LivingEntity hit = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.pos, end).inflate(0.5), v -> v != owner && v.isAlive() && !v.isSpectator()
                && !(v instanceof net.minecraft.world.entity.decoration.ArmorStand) && !(v instanceof net.minecraft.world.entity.player.Player pl && pl.isCreative()))) {
            var r = v.getBoundingBox().inflate(0.3).clip(s.pos, end);
            if (r.isPresent() && r.get().distanceToSqr(s.pos) < best) {
                best = r.get().distanceToSqr(s.pos);
                hit = v;
            }
        }
        // the bubble's trail: rainbow dust and a pop or two
        for (int i = 0; i < 3; i++) {
            Vec3 p = s.pos.lerp(end, i / 3.0);
            int rgb = s.grape ? 0x8A3FD0 : Mth.hsvToRgb((float) ((level.getGameTime() / 20.0 + i / 6.0) % 1.0), 0.45f, 1f);
            level.sendParticles(new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), s.grape ? 2.0f : 1.3f), p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0);
        }
        if (s.blessed) level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 1, 0.05, 0.05, 0.05, 0.01);
        level.sendParticles(ParticleTypes.BUBBLE_POP, end.x, end.y, end.z, 1, 0.05, 0.05, 0.05, 0);
        if (hit != null) {
            MobEffectInstance candy = hit.getEffect(DreamingBlocks.CANDY);
            float dmg = DAMAGE * (candy == null ? 1f : candy.getAmplifier() >= 1 ? 2f : 1.5f);
            int frames = hit.invulnerableTime;
            hit.invulnerableTime = 0;
            if (!hit.hurt(owner != null ? level.damageSources().indirectMagic(owner, owner) : level.damageSources().magic(), dmg)) {
                hit.invulnerableTime = frames;
                level.sendParticles(ParticleTypes.BUBBLE_POP, end.x, end.y, end.z, 8, 0.2, 0.2, 0.2, 0.05);
                return true;
            }
            hits++;
            lastDamage = dmg;
            if (s.grape) {
                hit.addEffect(new MobEffectInstance(DreamingBlocks.CANDY, 300, 1));
                level.playSound(null, BlockPos.containing(end), com.slop.projectminecraft.registry.ModSounds.ECSTASY_GRAPE.get(), SoundSource.PLAYERS, 1.1f, 1.0f);
                level.sendParticles(new DustParticleOptions(new Vector3f(0.55f, 0.25f, 0.82f), 2.2f), end.x, end.y, end.z, 14, 0.35, 0.35, 0.35, 0);
            } else if (level.random.nextFloat() < 0.25f) {
                hit.addEffect(new MobEffectInstance(DreamingBlocks.CANDY, 200, level.random.nextFloat() < 0.2f ? 1 : 0));
                level.playSound(null, BlockPos.containing(end), com.slop.projectminecraft.registry.ModSounds.ECSTASY_MARK.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
            }
            if (s.blessed && owner != null) DreamingGear.bless(level, owner, hit);
            if (s.sea) DreamingGear.pools(level, end, 1, DreamingGear.SEA_TICKS);
            level.sendParticles(ParticleTypes.BUBBLE_POP, end.x, end.y, end.z, 16, 0.3, 0.3, 0.3, 0.1);
            level.playSound(null, BlockPos.containing(end), com.slop.projectminecraft.registry.ModSounds.DREAM_POP.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
            return true;
        }
        if (clip.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, end.x, end.y, end.z, 8, 0.2, 0.2, 0.2, 0.05);
            if (s.sea) DreamingGear.pools(level, end, 1, DreamingGear.SEA_TICKS);
            return true;
        }
        s.pos = next;
        return false;
    }
}
