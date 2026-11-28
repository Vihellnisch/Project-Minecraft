package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.registry.ModDamageTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Bleed, as Limbus Company has it: the wound doesn't hurt you standing still, it opens when you attack. Each swing that lands
 * costs you 1 HP plus half a heart per level above the first (through armour), then the wound closes by one level (Limbus
 * spends a Bleed count per trigger). Up to {@link #MAX} levels, so a full stack costs about five hearts if you swing it all
 * out. While it lasts you drip blood, and the action bar tells you what it is and how deep it is.
 */
public final class Bleed extends MobEffect {
    static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.55f, 0.02f, 0.02f), 1.0f);
    public static final int MAX = 5;
    /** The tick each attacker last bled, so a sweep that hits three mobs only opens the wound once. */
    static final Map<LivingEntity, Integer> LAST = new WeakHashMap<>();

    Bleed() {
        super(MobEffectCategory.HARMFUL, 0x7A0A0A);
    }

    /** Adds {@code levels} of Bleed (up to {@code cap}, never past {@link #MAX}), lasting at least {@code ticks}. */
    public static void add(LivingEntity e, int levels, int cap, int ticks) {
        MobEffectInstance cur = e.getEffect(DarkFlame.BLEED);
        int lvl = Math.min(Math.min(cap, MAX), (cur == null ? 0 : cur.getAmplifier() + 1) + levels);
        e.addEffect(new MobEffectInstance(DarkFlame.BLEED, Math.max(ticks, cur == null ? 0 : cur.getDuration()), lvl - 1));
        if (e instanceof ServerPlayer p) tell(p, lvl, cur == null);
    }

    static void tell(ServerPlayer p, int lvl, boolean fresh) {
        Component msg = lvl <= 0
                ? Component.translatable("effect.projectminecraft.bleed.closed").withStyle(ChatFormatting.GRAY)
                : Component.translatable(fresh ? "effect.projectminecraft.bleed.hint" : "effect.projectminecraft.bleed.level", lvl)
                .withStyle(ChatFormatting.RED);
        p.displayClientMessage(msg, true);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 8 == 0;
    }

    /** Drips blood while it lasts, so you can see you're bleeding. */
    @Override
    public boolean applyEffectTick(LivingEntity e, int amplifier) {
        if (e.level() instanceof ServerLevel sl)
            sl.sendParticles(BLOOD, e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 1 + amplifier / 2, 0.2, 0.3, 0.2, 0);
        return true;
    }

    @SubscribeEvent
    public static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof LivingEntity attacker) || attacker == e.getEntity()) return;
        if (e.getSource().getDirectEntity() != attacker) return; // only blows struck by hand (not their arrows or burns)
        MobEffectInstance b = attacker.getEffect(DarkFlame.BLEED);
        if (b == null || !(attacker.level() instanceof ServerLevel sl)) return;
        Integer last = LAST.put(attacker, attacker.tickCount);
        if (last != null && last == attacker.tickCount) return;
        int lvl = b.getAmplifier() + 1;
        attacker.hurt(ModDamageTypes.source(sl, ModDamageTypes.BLEED, null, null), 1 + 0.5f * (lvl - 1));
        sl.sendParticles(BLOOD, attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.6, attacker.getZ(), 8, 0.25, 0.3, 0.25, 0.02);
        sl.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, SoundSource.PLAYERS, 0.8f, 0.7f);
        // the wound spends a level each time it opens
        attacker.removeEffect(DarkFlame.BLEED);
        if (lvl > 1) attacker.addEffect(new MobEffectInstance(DarkFlame.BLEED, b.getDuration(), lvl - 2));
        if (attacker instanceof ServerPlayer p) tell(p, lvl - 1, false);
    }
}
