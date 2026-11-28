package com.slop.projectminecraft.abno.mountain;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Smile's effects: the suit's resistances (LobCorp: R 0.5, W 0.5, B 0.2, P 1 across the two pieces), the coat eating remains
 * underfoot (10% health back, and the Mountain can't have them), the gift (+2 hearts, a little food now and then), and the
 * hammer's kills (each one: half a heart and half a point of damage, up to ten a day).
 */
public final class MountainGear {
    private MountainGear() {
    }

    public static final ResourceLocation GIFT_HEALTH = com.slop.projectminecraft.ProjectMinecraft.id("smile_gift_health");
    public static final ResourceLocation KILL_HEALTH = com.slop.projectminecraft.ProjectMinecraft.id("smile_kill_health");
    public static final ResourceLocation KILL_DAMAGE = com.slop.projectminecraft.ProjectMinecraft.id("smile_kill_damage");
    public static final int MAX_KILLS = 10;
    /** Tours: the suit's last damage factor, the remains eaten. */
    public static float lastK = 1f;
    public static int eaten;

    static int pieces(LivingEntity v) {
        int n = 0;
        if (v.getItemBySlot(EquipmentSlot.CHEST).is(MountainItems.COAT.get())) n++;
        if (v.getItemBySlot(EquipmentSlot.LEGS).is(MountainItems.TROUSERS.get())) n++;
        return n;
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        DamageSource src = e.getSource();
        int n = pieces(v);
        if (n == 0 || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypes.STARVE) || src.is(DamageTypes.DROWN)) return;
        boolean black = src.is(DamageTypes.WITHER) || src.is(DamageTypes.WITHER_SKULL);
        boolean white = src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC);
        boolean pale = !white && !black && src.is(DamageTypeTags.BYPASSES_ARMOR);
        float k = pale ? 1f : black ? 1f - 0.4f * n : 1f - 0.25f * n;
        lastK = k;
        e.setAmount(e.getAmount() * k);
    }

    /** Kills made with the hammer today (a new day starts the count again). */
    public static int kills(Player p) {
        var tag = p.getPersistentData();
        long day = p.level().getDayTime() / 24000;
        return tag.getLong("SmileDay") == day ? tag.getInt("SmileKills") : 0;
    }

    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !p.getMainHandItem().is(MountainItems.WEAPON.get())) return;
        // in resonance it eats what it kills: a corpse consumed, 5% health back
        if (SmileResonance.resonating(p)) {
            p.heal(p.getMaxHealth() * 0.05f);
            SmileResonance.consumed(p, "kill");
        }
        int k = Math.min(MAX_KILLS, kills(p) + 1);
        p.getPersistentData().putLong("SmileDay", p.level().getDayTime() / 24000);
        p.getPersistentData().putInt("SmileKills", k);
        if (p.level() instanceof ServerLevel level) {
            var c = e.getEntity().position().add(0, e.getEntity().getBbHeight() * 0.5, 0);
            level.sendParticles(new DustParticleOptions(new Vector3f(0.6f, 0.04f, 0.07f), 1.6f), c.x, c.y, c.z, 30, 0.4, 0.4, 0.4, 0);
            level.playSound(null, e.getEntity().blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_EAT.get(), SoundSource.PLAYERS, 1.0f, 1.2f);
        }
        stacks(p);
    }

    /** The kills' worth: half a heart and half a point of damage each (transient, kept in step every second). */
    static void stacks(ServerPlayer p) {
        int k = kills(p);
        var hp = p.getAttribute(Attributes.MAX_HEALTH);
        var dmg = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (hp != null) {
            var cur = hp.getModifier(KILL_HEALTH);
            if (cur == null || cur.amount() != k) {
                hp.removeModifier(KILL_HEALTH);
                if (k > 0) hp.addTransientModifier(new AttributeModifier(KILL_HEALTH, k, AttributeModifier.Operation.ADD_VALUE));
                if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
            }
        }
        if (dmg != null) {
            var cur = dmg.getModifier(KILL_DAMAGE);
            if (cur == null || cur.amount() != k * 0.5) {
                dmg.removeModifier(KILL_DAMAGE);
                if (k > 0) dmg.addTransientModifier(new AttributeModifier(KILL_DAMAGE, k * 0.5, AttributeModifier.Operation.ADD_VALUE));
            }
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        SmileResonance.tick(p);
        // the coat eats the remains it walks over: 10% health back each
        if (p.tickCount % 5 == 0 && p.getItemBySlot(EquipmentSlot.CHEST).is(MountainItems.COAT.get()) && p.isAlive()) {
            for (Remains r : p.level().getEntitiesOfClass(Remains.class, p.getBoundingBox().inflate(0.4, 0.6, 0.4))) {
                r.discard();
                eaten++;
                p.heal(p.getMaxHealth() * 0.1f);
                SmileResonance.consumed(p, "remains");
                var level = p.serverLevel();
                level.sendParticles(new DustParticleOptions(new Vector3f(0.6f, 0.04f, 0.07f), 1.4f), r.getX(), r.getY() + 0.3, r.getZ(), 20, 0.3, 0.2, 0.3, 0);
                level.playSound(null, r.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_EAT.get(), SoundSource.PLAYERS, 1.0f, 1.2f);
                if (level.random.nextFloat() < 0.25f) level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SMILE_MOAN.get(), SoundSource.PLAYERS, 0.8f, 1.0f);
            }
        }
        if (p.tickCount % 20 != 0) return;
        stacks(p);
        var hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        boolean wears = MountainItems.wearsGift(p), has = hp.hasModifier(GIFT_HEALTH);
        if (wears && !has) hp.addTransientModifier(new AttributeModifier(GIFT_HEALTH, 4, AttributeModifier.Operation.ADD_VALUE));
        else if (!wears && has) {
            hp.removeModifier(GIFT_HEALTH);
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
        if (wears && p.tickCount % 600 == 0) p.getFoodData().eat(1, 0.5f);
        // the coat, rarely: a painful moan
        if (p.getItemBySlot(EquipmentSlot.CHEST).is(MountainItems.COAT.get()) && p.getRandom().nextFloat() < 0.004f)
            p.level().playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SMILE_MOAN.get(), SoundSource.PLAYERS, 0.6f, 1.0f);
    }
}
