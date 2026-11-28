package com.slop.projectminecraft.abno.scorched;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Fourth Match Flame's effects: the suit's resistances (LobCorp: R 0.6, W 1, B 1.2, P 2 across the two pieces; and half damage
 * from fire with the coat on, since "no one knows whether it is actually fireproof"), the gift's two hearts, and the cannon's
 * shot ({@link #fire}).
 */
public final class ScorchedGear {
    private ScorchedGear() {
    }

    public static final ResourceLocation GIFT_HEALTH = com.slop.projectminecraft.ProjectMinecraft.id("fourth_match_gift_health");
    /** Mark of the Match (resonance): struck by the cannon or the match, it takes +30% from the one who wears her E.G.O; it bursts into fire if it dies marked. */
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.effect.MobEffect, net.minecraft.world.effect.MobEffect> MATCH_MARK =
            com.slop.projectminecraft.abno.DarkFlame.EFFECTS.register("match_mark", () -> new net.minecraft.world.effect.MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0xE8642C) {});
    /** Loads the class at mod construction, so the effect registers in time. */
    public static void init() {
    }

    public static final float MARK_BONUS = 1.3f;
    public static final int MARK_TICKS = 200;
    /** The cannon's shot: reach, damage to what it strikes, the burst around it (radius, damage). */
    public static final double RANGE = 48, BURST_R = 2.5;
    public static final float DAMAGE = 16f, BURST = 6f;
    /** Tours: the last shot's hit and its damage. */
    public static String lastHit = "";
    /** Tours: the suit's last damage factor. */
    public static float lastK = 1f;

    static int pieces(LivingEntity v) {
        int n = 0;
        if (v.getItemBySlot(EquipmentSlot.CHEST).is(ScorchedItems.COAT.get())) n++;
        if (v.getItemBySlot(EquipmentSlot.LEGS).is(ScorchedItems.TROUSERS.get())) n++;
        return n;
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        DamageSource src = e.getSource();
        // resonance: the marked take more from her E.G.O's wearer; Warmth: no fire touches the wearer
        if (src.getEntity() instanceof Player hitter && v.hasEffect(MATCH_MARK) && wearsAll(hitter)) e.setAmount(e.getAmount() * MARK_BONUS);
        if (v instanceof Player w && wearsAll(w) && src.is(DamageTypeTags.IS_FIRE)) {
            lastK = 0;
            e.setCanceled(true);
            return;
        }
        int n = pieces(v);
        if (n == 0 || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypes.STARVE) || src.is(DamageTypes.DROWN)) return;
        if (src.is(DamageTypeTags.IS_FIRE)) {
            lastK = v.getItemBySlot(EquipmentSlot.CHEST).is(ScorchedItems.COAT.get()) ? 0.5f : 1f;
            e.setAmount(e.getAmount() * lastK);
            return;
        }
        boolean white = src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC);
        boolean black = src.is(DamageTypes.WITHER) || src.is(DamageTypes.WITHER_SKULL);
        boolean pale = !white && !black && src.is(DamageTypeTags.BYPASSES_ARMOR);
        float k = pale ? 1f + 0.5f * n : black ? 1f + 0.1f * n : white ? 1f : 1f - 0.2f * n;
        lastK = k;
        e.setAmount(e.getAmount() * k);
    }

    /** All three worn (the suit, the trousers, the gift): her E.G.O resonates. */
    public static boolean wearsAll(Player p) {
        return pieces(p) == 2 && ScorchedItems.wearsGift(p);
    }

    /** Mark of the Match: a burning match over it for a while (the breach's mark). */
    public static void mark(LivingEntity e) {
        e.addEffect(new net.minecraft.world.effect.MobEffectInstance(MATCH_MARK, MARK_TICKS, 0, false, true, true));
    }

    /** A marked thing died: it bursts into a small fire explosion. */
    public static void onDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) {
        LivingEntity v = e.getEntity();
        if (!v.hasEffect(MATCH_MARK) || !(v.level() instanceof ServerLevel level)) return;
        Vec3 c = v.position().add(0, v.getBbHeight() * 0.5, 0);
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 50, 0.7, 0.7, 0.7, 0.1);
        level.playSound(null, v.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_FLARE.get(), SoundSource.PLAYERS, 1.2f, 1.1f);
        Player owner = e.getSource().getEntity() instanceof Player pl ? pl : null;
        for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(2.8))) {
            if (le == v || le == owner || !le.isAlive() || le.isSpectator() || le instanceof net.minecraft.world.entity.decoration.ArmorStand) continue;
            le.invulnerableTime = 0;
            if (le.hurt(owner != null ? level.damageSources().explosion(owner, owner) : level.damageSources().onFire(), 6f)) le.igniteForSeconds(3);
        }
    }

    /** The gift: +2 hearts while it's worn (a transient modifier, kept in step every second); Warmth; the match strike. */
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        MatchStrike.tick(p);
        if (wearsAll(p)) {
            if (p.isOnFire()) p.clearFire();
            if (p.tickCount % 40 == 0) warmth(p);
        }
        if (p.tickCount % 20 != 0) return;
        var hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        boolean wears = ScorchedItems.wearsGift(p), has = hp.hasModifier(GIFT_HEALTH);
        if (wears && !has) hp.addPermanentModifier(new AttributeModifier(GIFT_HEALTH, 4, AttributeModifier.Operation.ADD_VALUE));
        else if (!wears && has) {
            hp.removeModifier(GIFT_HEALTH);
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
    }

    /**
     * The cannon fires: one blazing match-shot straight down your aim (up to {@link #RANGE} blocks), a line of fire behind it. It
     * bursts where it strikes: {@link #DAMAGE} Red to what it hit, {@link #BURST} to the rest within {@link #BURST_R}, all set
     * alight; no blocks broken.
     */
    public static void fire(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), dir = p.getLookAngle();
        Vec3 end = eye.add(dir.scale(RANGE));
        HitResult block = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult ent = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, p, eye, stop,
                new AABB(eye, stop).inflate(1), x -> x instanceof LivingEntity && x.isAlive() && !x.isSpectator() && x != p && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand), 0.3f);
        Vec3 hit = ent != null ? ent.getLocation() : stop;
        // the trail: fire down the line from the muzzle
        Vec3 muzzle = eye.add(dir.scale(1.2)).add(0, -0.25, 0);
        double len = hit.distanceTo(muzzle);
        for (double d = 0; d < len; d += 0.6) {
            Vec3 q = muzzle.add(dir.scale(d));
            level.sendParticles(ParticleTypes.FLAME, q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0.005);
            if (((int) (d / 0.6)) % 4 == 0) level.sendParticles(ParticleTypes.SMOKE, q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0.005);
        }
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.FMF_SHOT.get(), SoundSource.PLAYERS, 1.6f, 1.0f);
        // the burst
        level.sendParticles(ParticleTypes.EXPLOSION, hit.x, hit.y, hit.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, hit.x, hit.y, hit.z, 40, 0.6, 0.6, 0.6, 0.08);
        level.sendParticles(ParticleTypes.LAVA, hit.x, hit.y, hit.z, 6, 0.3, 0.3, 0.3, 0);
        level.playSound(null, net.minecraft.core.BlockPos.containing(hit), com.slop.projectminecraft.registry.ModSounds.SCORCHED_EXPLODE.get(), SoundSource.PLAYERS, 1.0f, 1.5f);
        DamageSource src = level.damageSources().explosion(p, p);
        Entity direct = ent != null ? ent.getEntity() : null;
        lastHit = direct == null ? "nothing" : direct.getType().toShortString();
        if (direct instanceof LivingEntity le) {
            le.invulnerableTime = 0;
            if (le.hurt(src, DAMAGE)) {
                le.igniteForSeconds(4);
                if (wearsAll(p)) mark(le);
            }
        }
        for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, new AABB(hit, hit).inflate(BURST_R))) {
            if (le == p || le == direct || le.distanceToSqr(hit) > BURST_R * BURST_R * 2) continue;
            if (!le.isAlive() || le.isSpectator() || le instanceof net.minecraft.world.entity.decoration.ArmorStand) continue;
            le.invulnerableTime = 0;
            if (le.hurt(src, BURST)) le.igniteForSeconds(3);
        }
    }

    /** Warmth: those near the wearer are warmed (no frost, a little healing), embers drifting round them. */
    static void warmth(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (Player o : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(6), o -> o.isAlive() && !o.isSpectator())) {
            o.setTicksFrozen(0);
            o.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 50, 0, true, false, true));
            if (o != p) level.sendParticles(ParticleTypes.SMALL_FLAME, o.getX(), o.getY() + 1.0, o.getZ(), 3, 0.3, 0.5, 0.3, 0.01);
        }
        level.sendParticles(ParticleTypes.SMALL_FLAME, p.getX(), p.getY() + 0.9, p.getZ(), 4, 0.5, 0.6, 0.5, 0.01);
    }

    public static boolean wearsAny(Player p) {
        return pieces(p) > 0;
    }
}
