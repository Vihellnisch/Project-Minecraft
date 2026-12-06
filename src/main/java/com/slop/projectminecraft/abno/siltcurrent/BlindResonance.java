package com.slop.projectminecraft.abno.siltcurrent;

import com.slop.projectminecraft.network.SiltTubesPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Blind Obsession's resonance (the cap, coat and trousers, the gift, the anchor in hand), as designed:
 * <ul>
 * <li><b>Ishmael's E.G.O</b> (the ability key): fluorescent tubes burst out of every enemy round you; you haul the anchor back
 * (slowed while the light gathers) and bring it round in a heavy swing all about you. Small things' tubes ({@link #SMALL} health
 * or less) shatter on the swing; bulkier ones' hold a quarter of their health, chipped away by every blow until they break.
 * They grow out of them like an infection; while they're whole, heading for them you're faster. Broken, they're left as
 * shattered stubs a while; it turns Fragile (takes more) and weak, and you get Haste and Strength (the anchor 2 Charge).
 * Unbroken tubes fade after half a minute.</li>
 * <li><b>Temeritous Voyage</b>: at full Charge your allies near you (and you) get Haste, Strength and Fluorescence for the glow;
 * and a Sinking burst near you heals the allies by it a little.</li>
 * </ul>
 */
public final class BlindResonance {
    private BlindResonance() {}

    public static final int COOLDOWN = 600, WINDUP = 20, MARK_TICKS = 600, VOYAGE_R = 10;
    public static final double RADIUS = 10, SWING_R = 6;
    public static final float SMALL = 40;

    public static boolean resonating(Player p) {
        return BlindObsession.pieces(p) == 3 && SiltItems.wearsGift(p) && p.getItemBySlot(EquipmentSlot.MAINHAND).getItem() instanceof Anchor;
    }

    /** Someone the tubes take: anything hostile or wild, never a player, a pet, a villager, a golem or a beast of the field. */
    public static boolean enemy(LivingEntity e, Player p) {
        if (!e.isAlive() || e == p || e instanceof Player || e.isAlliedTo(p) || e instanceof net.minecraft.world.entity.decoration.ArmorStand) return false;
        if (e instanceof OwnableEntity o && o.getOwnerUUID() != null) return false;
        if (e instanceof AbstractVillager || e instanceof AbstractGolem || e instanceof Animal) return false;
        return e instanceof Mob;
    }

    // ------------------------------------------------------------------ the tubes on them

    static final class Mark {
        final UUID owner;
        float hp;
        final long until;

        Mark(UUID owner, float hp, long until) {
            this.owner = owner;
            this.hp = hp;
            this.until = until;
        }
    }

    static final Map<LivingEntity, Mark> MARKS = new WeakHashMap<>();
    static final Map<UUID, Long> READY = new HashMap<>();
    static final Map<UUID, Integer> WINDUPS = new HashMap<>();

    public static boolean marked(LivingEntity e) {
        return MARKS.containsKey(e);
    }

    static void show(LivingEntity e, byte state) {
        PacketDistributor.sendToPlayersTrackingEntity(e, new SiltTubesPayload(e.getId(), state));
    }

    /** The ability key: the tubes burst out of everything round you, and you haul the anchor back for the swing. */
    public static void press(ServerPlayer p) {
        if (!resonating(p) || WINDUPS.containsKey(p.getUUID())) return;
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime(), ready = READY.getOrDefault(p.getUUID(), 0L);
        if (now < ready) {
            p.displayClientMessage(Component.literal(String.format("Ishmael's E.G.O: %.0f s", (ready - now) / 20f)).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        READY.put(p.getUUID(), now + COOLDOWN);
        int n = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RADIUS), e -> enemy(e, p))) {
            if (e.distanceTo(p) > RADIUS) continue;
            MARKS.put(e, new Mark(p.getUUID(), Math.max(10, e.getMaxHealth() * 0.25f), now + MARK_TICKS));
            show(e, SiltTubesPayload.GROWING);
            level.sendParticles(ParticleTypes.GLOW, e.getX(), e.getY() + e.getBbHeight(), e.getZ(), 14, 0.3, 0.3, 0.3, 0.15);
            n++;
        }
        WINDUPS.put(p.getUUID(), WINDUP);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, WINDUP + 2, 3, false, false, true));
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.BLIND_RESO.get(), SoundSource.PLAYERS, 1.6f, 1f);
        for (LivingEntity g : MARKS.keySet()) if (g.level() == level && g.distanceTo(p) <= RADIUS + 1)
            level.playSound(null, g.getX(), g.getY(), g.getZ(), com.slop.projectminecraft.registry.ModSounds.BLIND_GROW.get(), SoundSource.PLAYERS, 1.0f, 0.9f + level.random.nextFloat() * 0.2f);
        p.displayClientMessage(Component.literal("All hands, full speed toward where the lights flicker (" + n + " lit)").withStyle(ChatFormatting.AQUA), true);
    }

    /** Hauled back, then brought round: a heavy blow to everything about you; small things' tubes shatter. */
    static void swing(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.5f;
        Vec3 c = p.position();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SWING_R, 2, SWING_R), e -> enemy(e, p))) {
            if (e.position().subtract(c).horizontalDistance() > SWING_R) continue;
            e.invulnerableTime = 0;
            Mark m = MARKS.get(e);
            if (m != null && e.getMaxHealth() <= SMALL) m.hp = 0;     // small: the swing shatters them outright
            e.hurt(level.damageSources().playerAttack(p), dmg);
            SiltEffects.sink(e, 2);
            Vec3 k = e.position().subtract(c).multiply(1, 0, 1);
            if (k.lengthSqr() < 0.01) k = p.getLookAngle();
            k = k.normalize();
            e.knockback(0.9, -k.x, -k.z);
            m = MARKS.get(e);
            if (m != null && m.hp <= 0) shatter(level, e, m, p);
        }
        for (int i = 0; i < 16; i++) {
            double a = i / 16.0 * Math.PI * 2;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x + Math.cos(a) * 3.5, c.y + 1.0, c.z + Math.sin(a) * 3.5, 1, 0, 0, 0, 0);
        }
        level.sendParticles(ParticleTypes.GLOW, c.x, c.y + 1, c.z, 60, 3, 0.5, 3, 0.2);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        PacketDistributor.sendToPlayer(p, new com.slop.projectminecraft.network.FxPayload(com.slop.projectminecraft.network.FxPayload.SHAKE, 0, 0, 0, 0.45, 0, 0, 0));
    }

    /** Its tubes break (left as shattered stubs a while): it turns Fragile (takes more) and weak; whoever broke them (and the one who
     *  grew them) gets Haste and Strength, and the anchor 2 Charge. */
    static void shatter(ServerLevel level, LivingEntity e, Mark m, LivingEntity by) {
        MARKS.remove(e);
        show(e, SiltTubesPayload.BROKEN);
        e.addEffect(new MobEffectInstance(com.slop.projectminecraft.abno.Fragile.EFFECT, 200, 0));
        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        level.sendParticles(ParticleTypes.GLOW, e.getX(), e.getY() + e.getBbHeight() * 0.7, e.getZ(), 30, 0.4, 0.4, 0.4, 0.25);
        level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + e.getBbHeight() * 0.7, e.getZ(), 10, 0.3, 0.3, 0.3, 0.12);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), com.slop.projectminecraft.registry.ModSounds.BLIND_SHATTER.get(), SoundSource.PLAYERS, 1.2f, 0.85f);
        java.util.Set<Player> rewarded = new java.util.HashSet<>();
        if (by instanceof Player bp) rewarded.add(bp);
        if (level.getPlayerByUUID(m.owner) instanceof Player op) rewarded.add(op);
        for (Player a : rewarded) {
            a.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 160, 0));
            a.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 160, 0));
        }
        if (level.getPlayerByUUID(m.owner) instanceof ServerPlayer owner) {
            var s = owner.getMainHandItem();
            if (s.getItem() instanceof Anchor) Anchor.charge(owner, s, 2);
        }
    }

    /** Every blow on it chips its tubes. */
    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post e) {
        LivingEntity v = e.getEntity();
        Mark m = MARKS.get(v);
        if (m == null || !(v.level() instanceof ServerLevel level)) return;
        m.hp -= e.getNewDamage();
        if (m.hp <= 0) shatter(level, v, m, e.getSource().getEntity() instanceof LivingEntity l ? l : null);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (p.tickCount % 5 == 0 && !MARKS.isEmpty() && resonating(p) && !p.isSpectator()) toward(p);
        Integer left = WINDUPS.get(p.getUUID());
        if (left == null) return;
        ServerLevel level = p.serverLevel();
        // the light gathers on the anchor as it's hauled back
        Vec3 c = p.position().add(0, 1.2, 0);
        for (int i = 0; i < 3; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, d = 1.5 + level.random.nextDouble();
            level.sendParticles(ParticleTypes.GLOW, c.x + Math.cos(a) * d, c.y + level.random.nextGaussian() * 0.4, c.z + Math.sin(a) * d, 0, -Math.cos(a), 0, -Math.sin(a), 0.12);
        }
        if (--left <= 0 || !p.isAlive()) {
            WINDUPS.remove(p.getUUID());
            if (p.isAlive() && resonating(p)) swing(p);
        } else WINDUPS.put(p.getUUID(), left);
    }

    /** Heading for something whose tubes are still whole: faster. */
    static final Map<UUID, Vec3> LAST_POS = new HashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        MARKS.clear();
        READY.clear();
        WINDUPS.clear();
        LAST_POS.clear();
    }

    static void toward(ServerPlayer p) {
        Vec3 was = LAST_POS.put(p.getUUID(), p.position());
        if (was == null) return;
        Vec3 move = p.position().subtract(was).multiply(1, 0, 1);       // over the last 5 ticks
        if (move.lengthSqr() < 0.04) return;
        Vec3 dir = move.normalize();
        for (LivingEntity v : MARKS.keySet()) {
            if (v.level() != p.level() || !v.isAlive() || v.distanceToSqr(p) > 24 * 24) continue;
            Vec3 to = v.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 1 && to.normalize().dot(dir) > 0.6) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 12, 1, true, false, true));
                return;
            }
        }
    }

    /** Unbroken tubes fade after half a minute (or when what bore them is gone). */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        if (MARKS.isEmpty() || e.getServer().getTickCount() % 20 != 0) return;
        for (LivingEntity v : new ArrayList<>(MARKS.keySet())) {
            Mark m = MARKS.get(v);
            if (m == null) continue;
            if (!v.isAlive() || v.isRemoved() || v.level().getGameTime() > m.until) {
                MARKS.remove(v);
                if (!v.isRemoved()) show(v, SiltTubesPayload.GONE);
            }
        }
    }

    // ------------------------------------------------------------------ Temeritous Voyage

    /** Full Charge, resonating: your allies near (and you) get Haste, Strength and Fluorescence for the glow. */
    static void voyage(ServerPlayer p) {
        if (!resonating(p)) return;
        ServerLevel level = p.serverLevel();
        for (Player a : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(VOYAGE_R), a -> a == p || a.isAlliedTo(p) || p.getTeam() == null)) {
            a.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, Anchor.GLOW_TICKS, 0));
            a.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, Anchor.GLOW_TICKS, 0));
            a.addEffect(new MobEffectInstance(SiltEffects.FLUORESCENCE, Anchor.GLOW_TICKS, 0));
            if (a != p) a.displayClientMessage(Component.literal("Temeritous Voyage: " + p.getName().getString() + " leads the way").withStyle(ChatFormatting.AQUA), true);
        }
    }

    /** A Sinking burst near someone resonating: the allies by it are healed a little. */
    static void burstNear(ServerLevel level, LivingEntity at) {
        Player res = null;
        for (Player p : level.getEntitiesOfClass(Player.class, at.getBoundingBox().inflate(12), p -> p.isAlive() && !p.isSpectator())) if (resonating(p)) res = p;
        if (res == null) return;
        Player lead = res;
        for (Player a : level.getEntitiesOfClass(Player.class, at.getBoundingBox().inflate(6), a -> a != at && a.isAlive() && !a.isSpectator()
                && (a == lead || a.isAlliedTo(lead) || lead.getTeam() == null))) {
            a.heal(3);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, a.getX(), a.getY() + 1.2, a.getZ(), 5, 0.3, 0.4, 0.3, 0);
        }
    }
}
