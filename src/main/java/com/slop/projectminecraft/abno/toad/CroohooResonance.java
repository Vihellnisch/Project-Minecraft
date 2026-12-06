package com.slop.projectminecraft.abno.toad;

import com.slop.projectminecraft.registry.ModDamageTypes;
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
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Cavernous Wailing's resonance (crown, suit, leggings, boots and the gift), as designed:
 * <ul>
 * <li><b>Endless Croohoo</b> (always): you croak, slow and muffled; hostile things within {@link #AURA_R} blocks get Mining
 * Fatigue I and move 15% slower (Slowness I).</li>
 * <li><b>Amplitude Conversion: Reverb</b> (the ability key): a deep croak shakes loose every Tremor within {@link #REVERB_R}
 * blocks (a Tremor Burst on each), and the sound itself strikes them: true damage (through armour, enchantments and
 * Resistance), {@link #SONIC_BASE} + {@link #SONIC_PER} for each harmful effect on them; they're thrown up a little and stunned
 * {@link #STUN} ticks.</li>
 * </ul>
 */
public final class CroohooResonance {
    private CroohooResonance() {
    }

    public static final int COOLDOWN = 600, STUN = 30, CROAK_EVERY = 40;
    public static final double AURA_R = 8, REVERB_R = 10;
    public static final float SONIC_BASE = 2f, SONIC_PER = 2.5f;
    public static final int MAX_COUNTED = 8;
    /** Tours: the last Reverb's hits. */
    public static String last = "";

    static final Map<UUID, Long> READY = new HashMap<>();
    static final Map<LivingEntity, Long> STUNNED = new WeakHashMap<>();

    public static boolean resonating(Player p) {
        return CavernousGear.pieces(p) == 4 && CavernousGear.wearsGift(p);
    }

    /** Something hostile: a monster, or anything after you; never a player, nor what you've tamed. */
    static boolean hostile(LivingEntity e, Player p) {
        if (!e.isAlive() || e == p || e instanceof Player || e.isAlliedTo(p)) return false;
        if (e instanceof OwnableEntity o && o.getOwnerUUID() != null) return false;
        // monsters, anything after you, and the bosses that aren't Enemies (the toad itself, the Siltcurrent...)
        return e instanceof Enemy || e instanceof Mob m && m.getTarget() == p || com.slop.projectminecraft.abno.siltcurrent.BlindResonance.enemy(e, p) && !(e instanceof net.minecraft.world.entity.animal.Animal);
    }

    public static boolean stunned(LivingEntity e) {
        Long until = STUNNED.get(e);
        return until != null && e.level().getGameTime() < until;
    }

    public static void clearStatics() {
        READY.clear();
        STUNNED.clear();
        last = "";
    }

    // ------------------------------------------------------------------ Endless Croohoo

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive() || p.tickCount % 10 != 0 || !resonating(p)) return;
        ServerLevel level = p.serverLevel();
        for (LivingEntity m : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(AURA_R), m -> hostile(m, p))) {
            if (m.distanceTo(p) > AURA_R) continue;
            m.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 30, 0, true, false), p);
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0, true, false), p);
        }
        if (p.tickCount % CROAK_EVERY == 0) {
            // the croak, muffled, and its ripple along the ground
            level.playSound(null, p.getX(), p.getY(), p.getZ(), com.slop.projectminecraft.registry.ModSounds.CW_CROAK.get(), SoundSource.PLAYERS, 0.6f, 1f);
            ToadFx.ring(level, com.slop.projectminecraft.registry.ModParticles.CROAK_RING.get(), p.getX(), p.getY() + 0.05, p.getZ(), 2.6, 18, 0.4);
        }
    }

    // ------------------------------------------------------------------ Amplitude Conversion: Reverb

    /** The ability key: the croak bursts every Tremor near you and strikes what it shakes. */
    public static void press(ServerPlayer p) {
        if (!resonating(p) || !p.isAlive() || p.isSpectator()) return;
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime(), ready = READY.getOrDefault(p.getUUID(), 0L);
        if (now < ready) {
            p.displayClientMessage(Component.literal(String.format("Reverb: %.0f s", (ready - now) / 20f)).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        READY.put(p.getUUID(), now + COOLDOWN);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), com.slop.projectminecraft.registry.ModSounds.CW_REVERB.get(), SoundSource.PLAYERS, 2.2f, 1f);
        // the croak rolls out: rings of resin and a sonic wave
        Vec3 c = p.position();
        for (int i = 0; i < 3; i++) ToadFx.ring(level, com.slop.projectminecraft.registry.ModParticles.CROAK_RING.get(), c.x, c.y + 0.05 + i * 0.02, c.z, REVERB_R * (0.6 + i * 0.2), 14 + i * 5, 1);
        ToadFx.ring(level, com.slop.projectminecraft.registry.ModParticles.TREMOR_WAVE.get(), c.x, c.y + 0.1, c.z, 3.2, 12, 1);
        level.sendParticles(com.slop.projectminecraft.registry.ModParticles.CROAK_HIT.get(), c.x, c.y + 1.0, c.z, 0, 3.0, 0, 0, 1);
        StringBuilder log = new StringBuilder();
        int hit = 0;
        for (LivingEntity m : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(REVERB_R), m -> hostile(m, p))) {
            if (m.distanceTo(p) > REVERB_R) continue;
            int debuffs = 0;
            for (MobEffectInstance fx : m.getActiveEffects()) if (fx.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) debuffs++;
            int stacks = ToadEffects.tremor(m);
            float before = m.getHealth();
            float burst = ToadEffects.tremorBurst(m, p);
            float sonic = SONIC_BASE + SONIC_PER * Math.min(MAX_COUNTED, debuffs);
            m.invulnerableTime = 0;
            m.hurt(ModDamageTypes.source(level, ModDamageTypes.SONIC, null, p), sonic);
            if (m.isAlive()) {
                m.setDeltaMovement(m.getDeltaMovement().multiply(0.3, 0, 0.3).add(0, 0.38, 0));
                m.hurtMarked = true;
                STUNNED.put(m, now + STUN);
                if (m instanceof Mob mob) mob.getNavigation().stop();
            }
            level.sendParticles(com.slop.projectminecraft.registry.ModParticles.CROAK_HIT.get(), m.getX(), m.getY() + m.getBbHeight() * 0.5, m.getZ(), 0, Math.max(1.2, m.getBbHeight() * 0.9), 0, 0, 1);
            if (log.length() > 0) log.append(", ");
            log.append(String.format("%s: %d debuffs, Tremor %d -> burst %.1f + sonic %.1f, health %.1f -> %.1f",
                    m.getType().toShortString(), debuffs, stacks, burst, sonic, before, m.getHealth()));
            hit++;
        }
        last = log.toString();
        com.slop.projectminecraft.network.FxPayload shake = new com.slop.projectminecraft.network.FxPayload(com.slop.projectminecraft.network.FxPayload.SHAKE, 0, 0, 0, 0.5, 0, 0, 0);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, shake);
        p.displayClientMessage(Component.literal("Croohoo... (" + hit + " shaken)").withStyle(ChatFormatting.BLUE), true);
    }

    /** The stunned stand still, can't strike, and see stars. */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        if (STUNNED.isEmpty()) return;
        for (LivingEntity m : new ArrayList<>(STUNNED.keySet())) {
            if (!m.isAlive() || m.isRemoved() || !stunned(m)) {
                STUNNED.remove(m);
                continue;
            }
            Vec3 v = m.getDeltaMovement();
            m.setDeltaMovement(0, v.y, 0);
            if (m instanceof Mob mob) {
                mob.getNavigation().stop();
                mob.setTarget(null);
                if (mob instanceof Creeper cr) cr.setSwellDir(-1);
            }
            if (m.tickCount % 6 == 0 && m.level() instanceof ServerLevel sl) {
                double a = m.tickCount * 0.5;
                sl.sendParticles(com.slop.projectminecraft.registry.ModParticles.STUN_STAR.get(), m.getX() + Math.cos(a) * 0.4, m.getY() + m.getBbHeight() + 0.25, m.getZ() + Math.sin(a) * 0.4, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Stunned, its blows (and its arrows) do nothing. */
    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent e) {
        if (!STUNNED.isEmpty() && e.getSource().getEntity() instanceof LivingEntity a && stunned(a)) e.setCanceled(true);
    }
}
