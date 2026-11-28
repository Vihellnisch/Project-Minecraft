package com.slop.projectminecraft.abno.onesin;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * What Penitence does.
 * <ul>
 * <li>The suit, by LobCorp's numbers (R 0.9, W 0.8, B 0.9, P 2.0) halved per piece: each takes 5% off Red (what armour stops)
 * and Black (wither), 10% off White (magic), and adds 50% to Pale (what goes straight through). The coat: 5% chance, when hit
 * by Red or Black, to heal 2 hearts (LobCorp: SP back).</li>
 * <li>Penitence (the mace's stacks, shown as the effect's level): built by hitting and by being hit with it in hand, up to
 * 20; it fades after 30 s without a blow. A golden aura shows behind you at 7 (Periphery) and brighter at 15 (Confession).</li>
 * <li>Skullbuster (the mace's use): a beat, then an overhead smash 2.5 blocks ahead that hits everything within 2.5 for White
 * 5 + Penitence/2, spends the Penitence to heal you and the most hurt ally within 8 (Penitence/2 HP each, one bad effect lifted
 * per 5). At 15+: Serious Skullbuster, x1.6 damage, heals every ally within 8, and binds what it hits (Slowness IV, 2 s).</li>
 * <li>The gift, the Crown of Thorns (LobCorp: SP +2): half a heart every 5 s; +10% success with One Sin.</li>
 * <li>Resonance (the mace in hand, suit, trousers and crown): Confession on the ability key (3 hearts given up: Penitence full,
 * every ally within 8 cleansed; once a minute); Serious Skullbuster ends in a great white flash, holy (White) damage to every
 * enemy within 6 and a moment's blindness; and whoever strikes you is marked a Sinner for 10 s, taking +30% from you.</li>
 * </ul>
 */
public final class OneSinGear {
    private OneSinGear() {
    }

    public static final int MAX_STACKS = 20, PERIPHERY = 7, CONFESSION = 15, STACK_TICKS = 600, SMASH_DELAY = 6;
    public static final int CONFESS_COOLDOWN = 1200, SINNER_TICKS = 200;
    public static final float CONFESS_COST = 6f, SINNER_BONUS = 1.3f, FLASH_RADIUS = 6f, FLASH_DAMAGE = 10f;

    /** E.G.O resonance: the mace in hand, the suit and trousers on, the crown worn. */
    public static boolean resonating(Player p) {
        return pieces(p) == 2 && p.getMainHandItem().getItem() instanceof PenitenceMace && OneSinItems.wearsCrown(p);
    }

    static final java.util.Map<java.util.UUID, Long> CONFESS_READY = new java.util.HashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        CONFESS_READY.clear();
        SMASHES.clear();
    }

    /** Confession (the ability key, in resonance): three hearts given up; Penitence full; every ally near cleansed. */
    public static void confess(ServerPlayer p) {
        if (!resonating(p) || !p.isAlive() || p.isSpectator()) return;
        long now = p.serverLevel().getGameTime(), ready = CONFESS_READY.getOrDefault(p.getUUID(), 0L);
        if (now < ready) {
            p.displayClientMessage(Component.literal(String.format("Confession: %.0f s", (ready - now) / 20f)).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        CONFESS_READY.put(p.getUUID(), now + CONFESS_COOLDOWN);
        ServerLevel level = p.serverLevel();
        p.setHealth(Math.max(1f, p.getHealth() - CONFESS_COST));
        p.hurtMarked = true;
        addPenitence(p, MAX_STACKS);
        for (LivingEntity a : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), a -> a.isAlive() && (a == p || ally(p, a)))) {
            List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> bad = new ArrayList<>();
            for (MobEffectInstance m : a.getActiveEffects()) if (m.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) bad.add(m.getEffect());
            bad.forEach(a::removeEffect);
            level.sendParticles(ParticleTypes.END_ROD, a.getX(), a.getY() + 1.2, a.getZ(), 16, 0.35, 0.6, 0.35, 0.03);
        }
        level.sendParticles(new DustParticleOptions(new Vector3f(1.0f, 0.85f, 0.4f), 1.6f), p.getX(), p.getY() + 1.0, p.getZ(), 40, 0.6, 0.8, 0.6, 0);
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ONESIN_CONFESS.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
        String[] lines = {"You confess about missing work.", "You confess about lying to your parents.", "You confess about being jealous of a friend.",
                "You confess about \"The Incident of Last July\"."};
        p.displayClientMessage(Component.literal(lines[level.random.nextInt(lines.length)] + " To be willing to bear pain is half the atonement.")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC), true);
    }

    static int pieces(LivingEntity e) {
        return (e.getItemBySlot(EquipmentSlot.CHEST).is(OneSinItems.COAT.get()) ? 1 : 0)
                + (e.getItemBySlot(EquipmentSlot.LEGS).is(OneSinItems.TROUSERS.get()) ? 1 : 0);
    }

    public static int penitence(LivingEntity e) {
        MobEffectInstance m = e.getEffect(OneSinBlocks.PENITENCE);
        return m == null ? 0 : m.getAmplifier() + 1;
    }

    public static void addPenitence(LivingEntity e, int n) {
        int now = Math.min(MAX_STACKS, penitence(e) + n);
        if (now <= 0) return;
        int before = penitence(e);
        e.addEffect(new MobEffectInstance(OneSinBlocks.PENITENCE, STACK_TICKS, now - 1, false, false, true));
        if (e.level() instanceof ServerLevel level && (before < PERIPHERY && now >= PERIPHERY || before < CONFESSION && now >= CONFESSION))
            level.playSound(null, e.blockPosition(), com.slop.projectminecraft.registry.ModSounds.PENITENCE_STAGE.get(), SoundSource.PLAYERS, 1.0f, now >= CONFESSION ? 1.2f : 1.0f);
    }

    /** Lifts one bad effect (the longest) off this one. */
    static void cleanseOne(LivingEntity e) {
        MobEffectInstance worst = null;
        for (MobEffectInstance m : e.getActiveEffects())
            if (m.getEffect().value().getCategory() == MobEffectCategory.HARMFUL && (worst == null || m.getDuration() > worst.getDuration())) worst = m;
        if (worst != null) e.removeEffect(worst.getEffect());
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        DamageSource src = e.getSource();
        boolean lands = v.invulnerableTime <= 10 && !v.isDamageSourceBlocked(src);
        // resonance: Sinners take more from the one they struck; whoever strikes the wearer becomes one
        if (src.getEntity() instanceof Player hitter && v.hasEffect(OneSinBlocks.SINNER) && resonating(hitter)) e.setAmount(e.getAmount() * SINNER_BONUS);
        if (v instanceof Player wearer && resonating(wearer) && src.getEntity() instanceof LivingEntity att && att != wearer && e.getAmount() > 0 && lands) {
            att.addEffect(new MobEffectInstance(OneSinBlocks.SINNER, SINNER_TICKS, 0, false, true, true), wearer);
            if (wearer.level() instanceof ServerLevel level)
                level.sendParticles(new DustParticleOptions(new Vector3f(0.8f, 0.1f, 0.1f), 1.2f), att.getX(), att.getY() + att.getBbHeight() + 0.3, att.getZ(), 8, 0.2, 0.1, 0.2, 0);
        }
        if (v instanceof Player p && p.getMainHandItem().getItem() instanceof PenitenceMace && e.getAmount() > 0 && lands && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            addPenitence(p, 1);   // a blow taken with it in hand
        int n = pieces(v);
        if (n == 0 || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypes.STARVE) || src.is(DamageTypes.DROWN)) return;
        boolean white = src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC);
        boolean black = src.is(DamageTypes.WITHER) || src.is(DamageTypes.WITHER_SKULL);
        boolean pale = !white && !black && src.is(DamageTypeTags.BYPASSES_ARMOR);
        float k = pale ? 1f + 0.5f * n : white ? 1f - 0.10f * n : 1f - 0.05f * n;
        e.setAmount(e.getAmount() * k);
        if (!white && !pale && e.getAmount() > 0 && lands && v.getItemBySlot(EquipmentSlot.CHEST).is(OneSinItems.COAT.get()) && v.getRandom().nextFloat() < 0.05f) {
            v.heal(4f);
            if (v.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.END_ROD, v.getX(), v.getY() + 1.2, v.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.serverLevel();
        if (p.tickCount % 100 == 0 && OneSinItems.wearsCrown(p) && p.getHealth() < p.getMaxHealth()) p.heal(1f);
        int st = penitence(p);
        if (st >= PERIPHERY && p.tickCount % (st >= CONFESSION ? 3 : 6) == 0) {
            // the golden aura behind you (Periphery, then Confession)
            Vec3 back = p.getLookAngle().multiply(1, 0, 1).normalize().scale(-0.45);
            float b = st >= CONFESSION ? 1.0f : 0.8f;
            level.sendParticles(new DustParticleOptions(new Vector3f(1.0f, 0.82f * b, 0.35f * b), st >= CONFESSION ? 1.4f : 1.0f),
                    p.getX() + back.x, p.getY() + 1.2, p.getZ() + back.z, st >= CONFESSION ? 3 : 2, 0.35, 0.55, 0.35, 0);
            if (st >= CONFESSION) level.sendParticles(ParticleTypes.END_ROD, p.getX() + back.x, p.getY() + 1.4, p.getZ() + back.z, 1, 0.3, 0.4, 0.3, 0.01);
        }
    }

    // ------------------------------------------------------------------ Skullbuster

    record Smash(ServerPlayer p, Vec3 at, long when, int stacks) {
    }

    static final List<Smash> SMASHES = new ArrayList<>();

    /** The mace's use: winds up (the swing), and the blow lands a moment later. */
    static void skullbuster(ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 at = p.position().add(look.scale(2.5));
        SMASHES.add(new Smash(p, at, p.serverLevel().getGameTime() + SMASH_DELAY, penitence(p)));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.6f);
    }

    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || SMASHES.isEmpty()) return;
        for (var it = SMASHES.iterator(); it.hasNext(); ) {
            Smash s = it.next();
            if (!s.p.isAlive() || s.p.hasDisconnected()) {
                it.remove();
                continue;
            }
            if (level.getGameTime() < s.when) continue;
            if (s.p.serverLevel() != level) {
                if (s.p.serverLevel().getGameTime() >= s.when) it.remove();
                continue;
            }
            it.remove();
            land(level, s);
        }
    }

    /** Tours: what the last smash did. */
    public static String lastSmash = "";

    static void land(ServerLevel level, Smash s) {
        ServerPlayer p = s.p;
        int st = Math.max(s.stacks(), penitence(p));
        boolean serious = st >= CONFESSION;
        float dmg = (5f + st / 2f) * (serious ? 1.6f : 1f);
        int hit = 0;
        for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(2.5, 2, 2.5), v -> v != p && v.isAlive() && !ally(p, v) && !(v instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            v.invulnerableTime = 0;
            v.hurt(level.damageSources().indirectMagic(p, p), dmg);
            v.knockback(0.6, p.getX() - v.getX(), p.getZ() - v.getZ());
            if (serious) v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3), p);
            hit++;
        }
        // the heal: Penitence spent
        float heal = st / 2f;
        List<LivingEntity> healed = new ArrayList<>();
        if (st > 0) {
            List<LivingEntity> allies = new ArrayList<>();
            for (LivingEntity a : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), a -> a != p && a.isAlive() && ally(p, a))) allies.add(a);
            healed.add(p);
            if (serious) healed.addAll(allies);
            else allies.stream().min((a, b) -> Float.compare(a.getHealth() / a.getMaxHealth(), b.getHealth() / b.getMaxHealth())).ifPresent(healed::add);
            for (LivingEntity h : healed) {
                h.heal(heal);
                for (int i = 0; i < st / 5; i++) cleanseOne(h);
                level.sendParticles(ParticleTypes.END_ROD, h.getX(), h.getY() + 1.2, h.getZ(), 14, 0.35, 0.6, 0.35, 0.03);
            }
            p.removeEffect(OneSinBlocks.PENITENCE);
        }
        // the blow: a ring of dust and gold where it lands
        level.sendParticles(ParticleTypes.EXPLOSION, s.at.x, s.at.y + 0.3, s.at.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 24; i++) {
            double a = i / 24.0 * Math.PI * 2;
            level.sendParticles(new DustParticleOptions(new Vector3f(1.0f, 0.8f, 0.35f), serious ? 1.8f : 1.3f), s.at.x + Math.cos(a) * 2.2, s.at.y + 0.15, s.at.z + Math.sin(a) * 2.2, 1, 0, 0.05, 0, 0);
        }
        level.playSound(null, net.minecraft.core.BlockPos.containing(s.at), com.slop.projectminecraft.registry.ModSounds.PENITENCE_SMASH.get(), SoundSource.PLAYERS, serious ? 1.6f : 1.2f, serious ? 0.7f : 0.9f);
        if (serious) p.displayClientMessage(Component.literal("Serious Skullbuster.").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        int flashed = 0;
        if (serious && resonating(p)) {
            // resonance: a great white flash round you, holy damage to every enemy within its reach
            level.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1.2, p.getZ(), 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.2, p.getZ(), 120, FLASH_RADIUS / 2, 1.2, FLASH_RADIUS / 2, 0.15);
            for (int i = 0; i < 48; i++) {
                double a = i / 48.0 * Math.PI * 2;
                level.sendParticles(new DustParticleOptions(new Vector3f(1f, 1f, 0.9f), 2.0f), p.getX() + Math.cos(a) * FLASH_RADIUS, p.getY() + 0.3, p.getZ() + Math.sin(a) * FLASH_RADIUS, 1, 0, 0.1, 0, 0);
            }
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(FLASH_RADIUS, 3, FLASH_RADIUS),
                    v -> v != p && v.isAlive() && !ally(p, v) && !(v instanceof net.minecraft.world.entity.decoration.ArmorStand) && v.distanceToSqr(p) <= FLASH_RADIUS * FLASH_RADIUS)) {
                v.invulnerableTime = 0;
                v.hurt(level.damageSources().indirectMagic(p, p), FLASH_DAMAGE);
                v.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), p);
                flashed++;
            }
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.PENITENCE_FLASH.get(), SoundSource.PLAYERS, 1.6f, 1.0f);
        }
        lastSmash = "stacks " + st + " serious " + serious + " dmg " + dmg + " hit " + hit + " healed " + healed.size() + " by " + heal + " flash " + flashed;
    }

    /** Players, and animals tamed by anyone, are allies. */
    static boolean ally(Player p, LivingEntity e) {
        return e instanceof Player || e instanceof TamableAnimal t && t.isTame();
    }
}
