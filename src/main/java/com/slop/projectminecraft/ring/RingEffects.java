package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.abno.Bleed;
import com.slop.projectminecraft.abno.siltcurrent.SiltEffects;
import com.slop.projectminecraft.registry.ModDamageTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3f;

/**
 * The Ring's paint, as Limbus Company has it (Mauled Color and Couleurs Sauvages). Each is a visible effect whose level is its
 * stacks:
 * <ul>
 * <li><b>Rouge</b> (up to 9): every third stack opens a Bleed; at 4+ you take a tenth more from everything.</li>
 * <li><b>Bleu</b> (up to 9): every third stack drags you two Sinking deeper; at 5+ your limbs grow heavy (Slowness).</li>
 * <li>Both lose a stack every {@link #TURN} ticks (a Limbus "turn"), not all at once.</li>
 * <li><b>Touche Hardie</b>: Bleed opens twice as deep and Sinking drags twice as far, briefly.</li>
 * <li><b>Palette Vibrante</b> (up to 4): Rouge, Bleu and Touche Hardie together run into one: each stack is 5% more from the
 * Ring's members and 10% more from the Fauvists themselves (Rufo, her Students). Rufo's Critique feeds on it.</li>
 * </ul>
 */
public final class RingEffects {
    private RingEffects() {}

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ProjectMinecraft.MODID);
    public static final DeferredHolder<MobEffect, Paint> ROUGE = EFFECTS.register("rouge", () -> new Paint(0xC0202A));
    public static final DeferredHolder<MobEffect, Paint> BLEU = EFFECTS.register("bleu", () -> new Paint(0x2A4AC8));
    public static final DeferredHolder<MobEffect, Paint> TOUCHE = EFFECTS.register("touche_hardie", () -> new Paint(0xE8C060));
    public static final DeferredHolder<MobEffect, Paint> PALETTE = EFFECTS.register("palette_vibrante", () -> new Paint(0xE060C0));
    public static final int MAX = 9, PALETTE_MAX = 4, TURN = 100, TOUCHE_T = 120, PALETTE_T = 300;

    static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.75f, 0.12f, 0.16f), 1.2f),
            BLUE = new DustParticleOptions(new Vector3f(0.16f, 0.29f, 0.78f), 1.2f), GOLD = new DustParticleOptions(new Vector3f(1f, 0.8f, 0.35f), 1.3f);

    public static int stacks(LivingEntity e, DeferredHolder<MobEffect, Paint> fx) {
        MobEffectInstance i = e.getEffect(fx);
        return i == null ? 0 : i.getAmplifier() + 1;
    }

    /**
     * {@code n} Rouge (or Bleu) on {@code target}: each third stack crossed opens a Bleed (drags two Sinking deeper), twice over under
     * Touche Hardie. Then the palette checks whether it's run together.
     */
    public static void paint(LivingEntity target, boolean rouge, int n, LivingEntity by) {
        if (!(target.level() instanceof ServerLevel sl) || !target.isAlive() || n <= 0) return;
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        var fx = rouge ? ROUGE : BLEU;
        int had = stacks(target, fx), now = Math.min(MAX, had + n);
        target.addEffect(new MobEffectInstance(fx, TURN, now - 1));
        int thirds = now / 3 - had / 3;
        if (thirds > 0) {
            int k = target.hasEffect(TOUCHE) ? 2 : 1;
            if (rouge) Bleed.add(target, thirds * k, 4, 140);
            else SiltEffects.sink(target, 2 * thirds * k, by);
        }
        if (!rouge && now >= 5) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, false, false, true));
        sl.sendParticles(rouge ? RED : BLUE, target.getX(), target.getY(0.6), target.getZ(), 4 + 2 * n, 0.25, 0.3, 0.25, 0);
        palette(target);
    }

    /** Touche Hardie: a short while of the wounds cutting twice as deep. */
    public static void touche(LivingEntity target) {
        if (!(target.level() instanceof ServerLevel sl) || !target.isAlive()) return;
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) return;
        target.addEffect(new MobEffectInstance(TOUCHE, TOUCHE_T, 0));
        sl.sendParticles(GOLD, target.getX(), target.getY(0.7), target.getZ(), 14, 0.3, 0.4, 0.3, 0);
        palette(target);
    }

    /** Couleurs Sauvages: all three on at once run together into a stack of Palette Vibrante. */
    static void palette(LivingEntity e) {
        if (!e.hasEffect(ROUGE) || !e.hasEffect(BLEU) || !e.hasEffect(TOUCHE) || !(e.level() instanceof ServerLevel sl)) return;
        int n = Math.min(PALETTE_MAX, stacks(e, PALETTE) + 1);
        e.removeEffect(ROUGE);
        e.removeEffect(BLEU);
        e.removeEffect(TOUCHE);
        e.addEffect(new MobEffectInstance(PALETTE, PALETTE_T, n - 1));
        if (e.getKillCredit() instanceof ServerPlayer by && by != e) com.slop.projectminecraft.finger.FingerAdvancements.grant(by, "ring/palette");
        sl.sendParticles(RED, e.getX(), e.getY(0.6), e.getZ(), 16, 0.4, 0.5, 0.4, 0);
        sl.sendParticles(BLUE, e.getX(), e.getY(0.6), e.getZ(), 16, 0.4, 0.5, 0.4, 0);
        sl.sendParticles(GOLD, e.getX(), e.getY(0.6), e.getZ(), 16, 0.4, 0.5, 0.4, 0);
        sl.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.RING_PALETTE.get(), SoundSource.HOSTILE, 1f, 1f);
        if (e instanceof ServerPlayer p)
            p.displayClientMessage(Component.translatable("effect.projectminecraft.palette_vibrante.hint", n).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** How many kinds of harm are on {@code e} (Rodion's "debuff types"; Rufo's mask gives way to the variety). */
    public static int kinds(LivingEntity e) {
        int n = 0;
        // (Palette Vibrante is the three marks run together: it counts as the three it swallowed, not as one)
        for (MobEffectInstance i : e.getActiveEffects()) if (i.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) n += i.getEffect().is(PALETTE) ? 3 : 1;
        if (e.getRemainingFireTicks() > 0) n++;
        return n;
    }

    /** Whether {@code e} is a Fauvist (Rufo, a Student). */
    public static boolean fauvist(net.minecraft.world.entity.Entity e) {
        return e instanceof Rufo || e instanceof FauvistStudent;
    }

    // ------------------------------------------------------------------ events

    /** Palette Vibrante's extra, Rouge at 4+, and Touche Hardie's deeper Bleed. */
    static void onHurt(LivingIncomingDamageEvent e) {
        LivingEntity t = e.getEntity();
        float mult = 1;
        if (stacks(t, ROUGE) >= 4) mult += 0.1f;
        int pal = stacks(t, PALETTE);
        if (pal > 0) {
            var by = e.getSource().getEntity();
            // (wearing the Docent's Identity counts as one of theirs)
            if (fauvist(by) || by instanceof Player rp && com.slop.projectminecraft.identity.RingKit.wearing(rp)) mult += 0.10f * pal;
            else if (by instanceof Player p && Membership.member(p)) mult += 0.05f * pal;
        }
        if (t.hasEffect(TOUCHE) && e.getSource().is(ModDamageTypes.BLEED)) mult *= 2;
        if (mult != 1) e.setAmount(e.getAmount() * mult);
    }

    /** Rouge and Bleu fade a stack a turn (the next tick: not while the effects are being ticked). */
    static void onExpired(MobEffectEvent.Expired e) {
        MobEffectInstance i = e.getEffectInstance();
        if (i == null || i.getAmplifier() <= 0 || !(e.getEntity().level() instanceof ServerLevel sl)) return;
        if (!i.is(ROUGE) && !i.is(BLEU)) return;
        LivingEntity t = e.getEntity();
        var fx = i.getEffect();
        int amp = i.getAmplifier() - 1;
        sl.getServer().tell(new TickTask(sl.getServer().getTickCount() + 1, () -> {
            if (t.isAlive() && !t.hasEffect(fx)) t.addEffect(new MobEffectInstance(fx, TURN, amp));
        }));
    }

    public static final class Paint extends MobEffect {
        Paint(int colour) {
            super(MobEffectCategory.HARMFUL, colour);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amp) {
            return duration % 10 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity e, int amp) {
            if (!(e.level() instanceof ServerLevel sl)) return true;
            DustParticleOptions d = this == ROUGE.get() ? RED : this == BLEU.get() ? BLUE : GOLD;
            if (this == PALETTE.get()) {
                sl.sendParticles(RED, e.getX(), e.getY(0.5), e.getZ(), 1, 0.3, 0.4, 0.3, 0);
                sl.sendParticles(BLUE, e.getX(), e.getY(0.5), e.getZ(), 1, 0.3, 0.4, 0.3, 0);
            }
            sl.sendParticles(d, e.getX(), e.getY(0.5), e.getZ(), 1 + amp / 3, 0.3, 0.4, 0.3, 0);
            if (this == TOUCHE.get() && e.tickCount % 20 == 0) sl.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(0.7), e.getZ(), 3, 0.3, 0.3, 0.3, 0.1);
            return true;
        }
    }
}
