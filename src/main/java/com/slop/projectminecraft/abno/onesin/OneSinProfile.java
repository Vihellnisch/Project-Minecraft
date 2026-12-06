package com.slop.projectminecraft.abno.onesin;

import com.slop.projectminecraft.abno.AbnoProfile;
import com.slop.projectminecraft.abno.WorkConsoleBlockEntity;
import com.slop.projectminecraft.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * One Sin and Hundreds of Good Deeds (O-03-03, ZAYIN), by LobCorp's numbers: Attachment and Insight take best, Instinct and
 * Repression less as you come to know him (LobCorp's table, read by observation level here); a failed box hurts as White; no
 * Qliphoth counter, and he never breaches.
 * <ul>
 * <li>The benediction (LobCorp: SP back after Good work): a Good result cleanses the worker of what ails them (every harmful
 * effect) and soothes them (Regeneration); a perfect one (all 15 boxes) does it for everyone in the ruin, in a flash of gold.</li>
 * <li>Confess (LobCorp's hidden work while WhiteNight is out): while another abnormality is loose in the same ruin, his works
 * become Confess. It always succeeds, and finishing it purges the breach: the rainbow sea dries up and the breaching one is
 * weakened (Penitence: +50% damage taken for 30 s).</li>
 * <li>The level-3 sin (his experiment records): a perfect Insight work has a 2% chance to be a sin that should have stayed
 * buried: a blinding flash, every light in the ruin out for 2 minutes (Darkness), and the worker loses 6 levels ("six years
 * of memory").</li>
 * </ul>
 * He doesn't speak; the work narration is LobCorp's, on the action bar.
 */
public final class OneSinProfile extends AbnoProfile {
    public static final OneSinProfile INSTANCE = new OneSinProfile();
    public static float SIN_CHANCE = 0.02f;   // (tours raise it)
    /** Tours: every box of a work succeeds. */
    public static boolean tourForce;
    public static final int PENITENCE_TICKS = 600, BLACKOUT_TICKS = 2400;

    private OneSinProfile() {
        super("onesin", "ONE SIN", "Penitence", "O-03-03", "ZAYIN", 0xFF5CC85A, "WHITE", 0xFFF2EEE2, 64, "1 - 2", 0,
                new Work(WorkConsoleBlockEntity.INSTINCT, "Instinct", 0xFFC42A3A, 0, 0, 0.5f, 1),
                new Work(WorkConsoleBlockEntity.INSIGHT, "Insight", 0xFFE8E2C4, 64, 0, 0.7f, 1),
                new Work(WorkConsoleBlockEntity.ATTACHMENT, "Attachment", 0xFF3C78E0, 0, 96, 0.7f, 1),
                new Work(WorkConsoleBlockEntity.REPRESSION, "Repression", 0xFF34B8A6, 192, 0, 0.5f, 1));
    }

    /** LobCorp's rates by level, here by observation level (0-4), plus its observation bonus (+5% at levels 1 and 3). */
    static final float[] INSTINCT = {0.5f, 0.5f, 0.4f, 0.3f, 0.3f}, INSIGHT = {0.7f, 0.7f, 0.7f, 0.5f, 0.5f};

    @Override
    public float rate(byte action, int obs) {
        int o = Math.max(0, Math.min(4, obs));
        float base = switch (action) {
            case WorkConsoleBlockEntity.ATTACHMENT -> 0.7f;
            case WorkConsoleBlockEntity.INSIGHT -> INSIGHT[o];
            case WorkConsoleBlockEntity.INSTINCT, WorkConsoleBlockEntity.REPRESSION -> INSTINCT[o];
            default -> 0f;
        };
        if (base <= 0) return 0;
        return Math.min(0.95f, base + (obs >= 1 ? 0.05f : 0) + (obs >= 3 ? 0.05f : 0));
    }

    @Override
    public Supplier<? extends EntityType<?>> portrait() {
        return ModEntities.ONE_SIN;
    }

    @Override
    public float portraitScale() {
        return 20;
    }

    @Override
    public String[] workTooltip(byte action, int obs) {
        return new String[]{"One Sin and Hundreds of Good Deeds", "Good work: his benediction (cleansed, soothed)."};
    }

    @Override
    public boolean lowersQliphoth(int result, ServerPlayer worker) {
        return false;
    }

    @Override
    public void meltdown(WorkConsoleBlockEntity console, ServerLevel level) {
    }

    // ------------------------------------------------------------------ Confess

    /** Another abnormality loose in this ruin (the Dreaming Current's breach so far): his works become Confess. */
    @Override
    public boolean confessing(WorkConsoleBlockEntity console, ServerLevel level) {
        return !com.slop.projectminecraft.abno.dreaming.DreamingBreach.active(level, console.ruinA()).isEmpty()
                || !com.slop.projectminecraft.abno.scorched.ScorchedBreach.active(level, console.ruinA()).isEmpty()
                || !com.slop.projectminecraft.abno.mountain.MountainBreach.active(level, console.ruinA()).isEmpty();
    }

    // ------------------------------------------------------------------ working

    static final String[] START = {"%s is understandably terrified of entering the Containment Unit.",
            "Depending on the situation, One Sin and Hundreds of Good Deeds may have a positive effect on employees.",
            "It may be best to send an \"honest\" employee to tend to One Sin and Hundreds of Good Deeds.",
            "One Sin and Hundreds of Good Deeds can see straight through you."};
    static final String[] MID1 = {"One Sin and Hundreds of Good Deeds awaits humanity's sin.", "The sins of %s shall reach One Sin and Hundreds of Good Deeds soon.",
            "At times, One Sin and Hundreds of Good Deeds will menacingly click its teeth, but it's nothing to worry about.",
            "One Sin and Hundreds of Good Deeds floats gently in the air, moving sluggishly."};
    static final String[] MID2 = {"Although it has no eyes, One Sin and Hundreds of Good Deeds recognizes the presence of %s in the room.",
            "One Sin and Hundreds of Good Deeds is your punisher.", "%s witnesses the solemnity of One Sin and Hundreds of Good Deeds, and reveres it."};
    static final String[] MID4 = {"To be willing to bear pain is half the atonement.", "Only those who deceive themselves can live truly happy lives. Ignorance is bliss.",
            "Is it not possible to just once forgive an act of evil, as long as the intentions behind it were pure?"};
    static final String[] CONFESS = {"%s confesses about missing work.", "%s confesses about lying to their parents.", "%s confesses about being jealous of a friend.",
            "%s confesses about \"The Incident of Last July\"."};

    static void narrate(ServerPlayer p, String[] lines, ServerLevel level, ChatFormatting colour) {
        if (p == null) return;
        String l = lines[level.random.nextInt(lines.length)];
        p.displayClientMessage(Component.literal(l.contains("%s") ? String.format(l, p.getName().getString()) : l).withStyle(colour, ChatFormatting.ITALIC), true);
    }

    static OneSin him(WorkConsoleBlockEntity console, ServerLevel level) {
        List<OneSin> there = level.getEntitiesOfClass(OneSin.class, console.cell());
        return there.isEmpty() ? null : there.get(0);
    }

    @Override
    public float workStart(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action) {
        OneSin o = him(console, level);
        if (o != null) o.setAnim(OneSin.LISTENING);
        console.data.putBoolean("Confess", confessing(console, level));
        if (console.data.getBoolean("Confess")) {
            narrate(p, CONFESS, level, ChatFormatting.GOLD);
            level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.ONESIN_CONFESS.get(), SoundSource.NEUTRAL, 1.4f, 1.0f);
            return 0;
        }
        if (level.random.nextFloat() < 0.35f)   // "while working with him, sometimes Dies Irae plays"
            level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.ONESIN_DIES_IRAE.get(), SoundSource.NEUTRAL, 1.3f, 1.0f);
        narrate(p, START, level, ChatFormatting.GRAY);
        float bonus = 0;
        if (OneSinItems.wearsCrown(p)) bonus += 0.10f;   // LobCorp: +10% with the corresponding abnormality
        return bonus;
    }

    @Override
    public boolean forcesSuccess(WorkConsoleBlockEntity console) {
        return console.data.getBoolean("Confess") || tourForce;
    }

    @Override
    public void workBox(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int box, boolean ok) {
        if (console.data.getBoolean("Confess")) return;
        if (box == 4 || box == 10) level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.ONESIN_CLICK.get(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        if (box == 4) narrate(p, MID1, level, ChatFormatting.GRAY);
        else if (box == 8) narrate(p, MID2, level, ChatFormatting.GRAY);
        else if (box == 12) narrate(p, MID4, level, ChatFormatting.GRAY);
    }

    @Override
    public void workEnd(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action, int result) {
        OneSin o = him(console, level);
        boolean confess = console.data.getBoolean("Confess");
        console.data.putBoolean("Confess", false);
        boolean perfect = console.successes() >= WorkConsoleBlockEntity.BOXES;
        if (confess && result == 2) {
            int n = 0;
            for (var b : com.slop.projectminecraft.abno.dreaming.DreamingBreach.active(level, console.ruinA())) {
                b.confessed();
                n++;
            }
            for (var b : com.slop.projectminecraft.abno.scorched.ScorchedBreach.active(level, console.ruinA())) {
                b.confessed();
                n++;
            }
            for (var b : com.slop.projectminecraft.abno.mountain.MountainBreach.active(level, console.ruinA())) {
                b.confessed();
                n++;
            }
            if (o != null) o.setAnim(OneSin.BENEDICTION);
            flash(level, console, true);
            for (ServerPlayer sp : inRuin(level, console))
                sp.displayClientMessage(Component.literal(n > 0 ? "The confession is heard. Punishment rains down on what roams the ruin." : "The confession is heard.")
                        .withStyle(ChatFormatting.GOLD), true);
            return;
        }
        if (perfect && action == WorkConsoleBlockEntity.INSIGHT && level.random.nextFloat() < SIN_CHANCE) {
            levelThreeSin(console, level, p);
            if (o != null) o.setAnim(OneSin.BENEDICTION);
            return;
        }
        if (result == 2) {
            if (o != null) o.setAnim(OneSin.BENEDICTION);
            if (perfect) {
                flash(level, console, true);
                for (ServerPlayer sp : inRuin(level, console)) bless(level, sp);
                narrate(p, new String[]{"After the maximum number of boxes was produced, One Sin and Hundreds of Good Deeds restored the mental health of every employee in the facility."},
                        level, ChatFormatting.GOLD);
            } else {
                flash(level, console, false);
                if (p != null) {
                    bless(level, p);
                    p.displayClientMessage(Component.literal("You received his benediction. It feels refreshing.").withStyle(ChatFormatting.GOLD), true);
                }
            }
        } else if (o != null) {
            o.setAnim(result == 0 ? OneSin.INDIFFERENT : OneSin.IDLE);
            if (result == 0) level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.ONESIN_INDIFFERENT.get(), SoundSource.NEUTRAL, 1.2f, 1.0f);
            if (result == 0) narrate(p, new String[]{"%s has completed the task, but One Sin and Hundreds of Good Deeds was indifferent.",
                    "%s failed to elicit a response from One Sin and Hundreds of Good Deeds."}, level, ChatFormatting.DARK_GRAY);
        }
    }

    /**
     * What good work earns: his gift, the Crown of Thorns (LobCorp's 5%, on Good work from observation 1), a Spoken Sin (Good:
     * 3 in 10, Normal: 1 in 8), and from a perfect work a Thorn of the Crown (1 in 3).
     */
    @Override
    public void giftRoll(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int result, int obsBefore) {
        List<net.minecraft.world.item.ItemStack> got = new ArrayList<>();
        if (giftLuck(p, "onesin", result == 2 && obsBefore >= 1, 0.10f)) {
            got.add(new net.minecraft.world.item.ItemStack(OneSinItems.CROWN.get()));
            p.sendSystemMessage(Component.literal("A thorn of his crown has come loose. It wants to be worn.").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
        if (result == 2 && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.3f) || result == 1 && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.125f)) got.add(new net.minecraft.world.item.ItemStack(OneSinItems.SPOKEN_SIN.get()));
        if (console.successes() >= WorkConsoleBlockEntity.BOXES && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.34f)) got.add(new net.minecraft.world.item.ItemStack(OneSinItems.THORN.get()));
        for (var s : got) if (!p.getInventory().add(s)) p.drop(s, false);
    }

    /** The benediction on one player: every harmful effect lifted, a short Regeneration. */
    static void bless(ServerLevel level, ServerPlayer p) {
        List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> bad = new ArrayList<>();
        for (MobEffectInstance e : p.getActiveEffects()) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) bad.add(e.getEffect());
        bad.forEach(p::removeEffect);
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.2, p.getZ(), 20, 0.4, 0.7, 0.4, 0.02);
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ONESIN_CONFESS.get(), SoundSource.PLAYERS, 0.6f, 1.4f);
    }

    /** His golden light: a burst at the skull (bigger for a perfect work or a confession). */
    static void flash(ServerLevel level, WorkConsoleBlockEntity console, boolean big) {
        Vec3 c = Vec3.atBottomCenterOf(console.home()).add(0, 2.3, 0);
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, big ? 80 : 30, 0.9, 0.9, 0.9, big ? 0.12 : 0.05);
        level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.ONESIN_BENEDICTION.get(), SoundSource.NEUTRAL, big ? 1.8f : 1.2f, 1.0f);
    }

    /**
     * "A sin that should have stayed buried": a blinding flash seen outside the unit, the power out across the ruin for two
     * minutes, six years of the worker's memory gone (6 levels).
     */
    static void levelThreeSin(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer worker) {
        flash(level, console, true);
        level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.ONESIN_FLASH.get(), SoundSource.NEUTRAL, 2.5f, 1.0f);
        level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.ONESIN_BLACKOUT.get(), SoundSource.NEUTRAL, 2.5f, 1.0f);
        for (ServerPlayer sp : inRuin(level, console)) {
            sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0));
            sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, BLACKOUT_TICKS, 0, false, false, true));
            sp.removeEffect(MobEffects.NIGHT_VISION);
            sp.displayClientMessage(Component.literal("A blinding flash. The power fails across the facility.").withStyle(ChatFormatting.WHITE), true);
        }
        if (worker != null) {
            worker.giveExperienceLevels(-6);
            worker.sendSystemMessage(Component.literal("You confessed a sin that should have stayed buried. Six years of your memory are gone.")
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    /** Everyone in the ruin (its two corners, generously), or near the console if it knows no ruin. */
    static List<ServerPlayer> inRuin(ServerLevel level, WorkConsoleBlockEntity console) {
        AABB box = console.ruinA() != null && console.ruinB() != null
                ? com.slop.projectminecraft.ruins.LCorpRuinsPiece.wholeRuin(console.ruinA(), console.ruinB())
                : new AABB(console.home()).inflate(48);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer sp : level.players()) if (box.contains(sp.position()) || sp.distanceToSqr(Vec3.atCenterOf(console.home())) < 12 * 12) out.add(sp);
        return out;
    }

    // ------------------------------------------------------------------ keeping him

    /** He faces out through his window, toward whoever works with him. */
    static Direction facing(WorkConsoleBlockEntity console) {
        var home = console.home();
        int dx = console.getBlockPos().getX() - home.getX(), dz = console.getBlockPos().getZ() - home.getZ();
        return Math.abs(dx) >= Math.abs(dz) ? (dx < 0 ? Direction.WEST : Direction.EAST) : (dz < 0 ? Direction.NORTH : Direction.SOUTH);
    }

    @Override
    public void keepInUnit(WorkConsoleBlockEntity console, ServerLevel level) {
        float yaw = facing(console).toYRot();
        var there = level.getEntitiesOfClass(OneSin.class, console.cell());
        if (!there.isEmpty()) {
            for (OneSin o : there)
                if (Math.abs(net.minecraft.util.Mth.wrapDegrees(o.getYRot() - yaw)) > 1) {
                    o.setYRot(yaw);
                    o.setYBodyRot(yaw);
                    o.setYHeadRot(yaw);
                }
            return;
        }
        OneSin o = ModEntities.ONE_SIN.get().create(level);
        if (o == null) return;
        var home = console.home();
        o.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, yaw, 0);
        o.setYBodyRot(yaw);
        o.setYHeadRot(yaw);
        level.addFreshEntity(o);
    }

    @Override
    public Class<? extends Entity> resident() {
        return OneSin.class;
    }
}
