package com.slop.projectminecraft.abno.scorched;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Scorched Girl (F-01-02, TETH), by LobCorp's numbers: Insight takes best, then Repression and Instinct; Attachment is worst and
 * gets worse the better you know her (LobCorp's table, read by observation level here). A failed box burns (Red, and you catch
 * fire for a moment). Qliphoth 2: a Normal result lowers it half the time, a Bad one 70% (her code). At 0 she breaches.
 * <ul>
 * <li>She hides in the back corner of her cell, her back to the walls, and cowers while someone works with her.</li>
 * <li>Her state (scribbles and flame) follows the counter: calm at 2, uneasy at 1, and the narration says so when it drops.</li>
 * </ul>
 * The work narration is LobCorp's, on the action bar.
 */
public final class ScorchedProfile extends AbnoProfile {
    public static final ScorchedProfile INSTANCE = new ScorchedProfile();
    /** Tours: every box of a work succeeds / fails. */
    public static boolean tourForce, tourFail;

    private ScorchedProfile() {
        super("scorched", "SCORCHED GIRL", "Fourth Match Flame", "F-01-02", "TETH", 0xFF3A8EE8, "RED", 0xFFD8323A, 80, "2 - 4", 2,
                new Work(WorkConsoleBlockEntity.INSTINCT, "Instinct", 0xFFC42A3A, 0, 0, 0.4f, 1),
                new Work(WorkConsoleBlockEntity.INSIGHT, "Insight", 0xFFE8E2C4, 64, 0, 0.6f, 1),
                new Work(WorkConsoleBlockEntity.ATTACHMENT, "Attachment", 0xFF3C78E0, 0, 96, 0.3f, 1),
                new Work(WorkConsoleBlockEntity.REPRESSION, "Repression", 0xFF34B8A6, 192, 0, 0.5f, 1));
    }

    /** LobCorp's rates by level, here by observation level (0-4); Attachment's negatives read as 0. */
    static final float[] INSIGHT = {0.6f, 0.6f, 0.5f, 0.5f, 0.5f}, ATTACHMENT = {0.3f, 0.15f, 0f, 0f, 0f}, REPRESSION = {0.5f, 0.5f, 0.4f, 0.4f, 0.4f};

    @Override
    public float rate(byte action, int obs) {
        int o = Math.max(0, Math.min(4, obs));
        float base = switch (action) {
            case WorkConsoleBlockEntity.INSTINCT -> 0.4f;
            case WorkConsoleBlockEntity.INSIGHT -> INSIGHT[o];
            case WorkConsoleBlockEntity.ATTACHMENT -> ATTACHMENT[o];
            case WorkConsoleBlockEntity.REPRESSION -> REPRESSION[o];
            default -> 0f;
        };
        if (base <= 0) return 0;
        return Math.min(0.95f, base + (obs >= 1 ? 0.05f : 0) + (obs >= 3 ? 0.05f : 0));
    }

    @Override
    public Supplier<? extends EntityType<?>> portrait() {
        return ModEntities.SCORCHED_GIRL;
    }

    @Override
    public float portraitScale() {
        return 36;
    }

    @Override
    public String[] workTooltip(byte action, int obs) {
        if (action == WorkConsoleBlockEntity.ATTACHMENT && obs >= 2) return new String[]{"Scorched Girl", "She wants no one near her. It only gets worse."};
        return new String[]{"Scorched Girl", "Normal or Bad work may lower her counter."};
    }

    /** Her code: a Normal result lowers the counter half the time, a Bad one 70%. */
    @Override
    public boolean lowersQliphoth(int result, ServerPlayer worker) {
        float r = worker != null ? worker.getRandom().nextFloat() : (float) Math.random();
        return result == 0 ? r < 0.7f : result == 1 && r < 0.5f;
    }

    /** The counter hit 0: the match is burnt out, she laughs, and breaches ({@link ScorchedBreach}). */
    @Override
    public void meltdown(WorkConsoleBlockEntity console, ServerLevel level) {
        Vec3 c = Vec3.atBottomCenterOf(console.home()).add(0, 1.2, 0);
        level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 60, 0.6, 0.8, 0.6, 0.05);
        for (ServerPlayer sp : inRuin(level, console))
            sp.sendSystemMessage(Component.literal("With the match completely burnt out, Scorched Girl laughs.").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        ScorchedBreach b = new ScorchedBreach(console, level);
        if (b.start()) {
            console.startEvent(b);
            return;
        }
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.warn("Scorched Girl couldn't breach from the console at {}: no ruin known to it", console.getBlockPos());
        level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_FLARE.get(), SoundSource.HOSTILE, 1.5f, 0.8f);
    }

    @Override
    public void resumeEvent(WorkConsoleBlockEntity console, ServerLevel level, net.minecraft.nbt.CompoundTag tag) {
        ScorchedBreach.tidy(console, level, tag);
    }

    // ------------------------------------------------------------------ working

    static final String[] START = {"Scorched Girl hides in the corner as soon as %s enters, her back to the walls.",
            "Scorched Girl stands motionless in the corner. Only the match burns, wildly.",
            "%s keeps their distance. Scorched Girl does not look up."};
    static final String[] MID1 = {"%s examines the remaining length of the match.", "The match crackles. Scorched Girl flinches from it."};
    static final String[] MID2 = {"There is nothing and nobody inside that flame.", "Even though there's nothing left to burn, the fire still doesn't extinguish."};
    static final String[] MID4 = {"She won't get any better. We can only try and keep her from getting worse.", "Like a ticking time bomb."};

    static void narrate(ServerPlayer p, String[] lines, ServerLevel level, ChatFormatting colour) {
        if (p == null) return;
        String l = lines[level.random.nextInt(lines.length)];
        p.displayClientMessage(Component.literal(l.contains("%s") ? String.format(l, p.getName().getString()) : l).withStyle(colour, ChatFormatting.ITALIC), true);
    }

    static ScorchedGirl her(WorkConsoleBlockEntity console, ServerLevel level) {
        List<ScorchedGirl> there = level.getEntitiesOfClass(ScorchedGirl.class, console.cell());
        return there.isEmpty() ? null : there.get(0);
    }

    @Override
    public float workStart(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action) {
        ScorchedGirl g = her(console, level);
        if (g != null) g.setAnim(ScorchedGirl.COWER);
        if (level.random.nextFloat() < 0.5f) level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_SOB.get(), SoundSource.NEUTRAL, 0.8f, 1.0f);
        narrate(p, START, level, ChatFormatting.GRAY);
        return tourForce ? 1f : tourFail ? -1f : 0f;
    }

    @Override
    public boolean forcesSuccess(WorkConsoleBlockEntity console) {
        return tourForce;
    }

    @Override
    public void workBox(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int box, boolean ok) {
        // a failed box burns: Red, and the worker catches fire for a moment
        if (!ok && p != null && p.isAlive() && p.level() == level && p.distanceToSqr(console.getBlockPos().getCenter()) <= 36) {
            p.igniteForSeconds(1);
            Vec3 c = Vec3.atBottomCenterOf(console.home()).add(0, 1.3, 0);
            level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 8, 0.3, 0.4, 0.3, 0.02);
            level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_FLARE.get(), SoundSource.NEUTRAL, 0.5f, 1.3f);
        }
        if (box == 4) narrate(p, MID1, level, ChatFormatting.GRAY);
        else if (box == 8) narrate(p, MID2, level, ChatFormatting.GRAY);
        else if (box == 12) narrate(p, MID4, level, ChatFormatting.GRAY);
    }

    @Override
    public void workEnd(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action, int result) {
        ScorchedGirl g = her(console, level);
        if (g != null) g.setAnim(ScorchedGirl.IDLE);
        if (result == 2) narrate(p, new String[]{"Scorched Girl stays in her corner. The flame settles, a little."}, level, ChatFormatting.GRAY);
        else if (result == 0) narrate(p, new String[]{"The match flares. Scorched Girl's sobbing grows louder."}, level, ChatFormatting.DARK_RED);
    }

    /**
     * What good work earns: her gift, the match in the mouth (LobCorp's 5%, on Good work from observation 2), and Burnt Matches
     * (Good: 3 in 10, Normal: 1 in 8).
     */
    @Override
    public void giftRoll(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int result, int obsBefore) {
        List<net.minecraft.world.item.ItemStack> got = new ArrayList<>();
        if (giftLuck(p, "scorched", result == 2 && obsBefore >= 2, GIFT_CHANCE)) {
            got.add(new net.minecraft.world.item.ItemStack(ScorchedItems.GIFT.get()));
            p.sendSystemMessage(Component.literal("A match is left on the floor of her unit, still burning.").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
        if (result == 2 && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.3f) || result == 1 && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.125f))
            got.add(new net.minecraft.world.item.ItemStack(ScorchedItems.BURNT_MATCH.get()));
        for (var s : got) if (!p.getInventory().add(s)) p.drop(s, false);
    }

    public static float GIFT_CHANCE = 0.10f;   // (LobCorp's 5% was too rare here; tours raise it)

    /** Everyone in the ruin (its two corners, generously), or near the console if it knows no ruin. */
    static List<ServerPlayer> inRuin(ServerLevel level, WorkConsoleBlockEntity console) {
        AABB box = console.ruinA() != null && console.ruinB() != null
                ? com.slop.projectminecraft.ruins.LCorpRuinsPiece.wholeRuin(console.ruinA(), console.ruinB())
                : new AABB(console.home()).inflate(48);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer sp : level.players()) if (box.contains(sp.position()) || sp.distanceToSqr(Vec3.atCenterOf(console.home())) < 12 * 12) out.add(sp);
        return out;
    }

    // ------------------------------------------------------------------ keeping her

    /** She faces out of her corner, toward the window. */
    static Direction facing(WorkConsoleBlockEntity console) {
        var home = console.home();
        int dx = console.getBlockPos().getX() - home.getX(), dz = console.getBlockPos().getZ() - home.getZ();
        return Math.abs(dx) >= Math.abs(dz) ? (dx < 0 ? Direction.WEST : Direction.EAST) : (dz < 0 ? Direction.NORTH : Direction.SOUTH);
    }

    @Override
    public void keepInUnit(WorkConsoleBlockEntity console, ServerLevel level) {
        float yaw = facing(console).toYRot();
        int state = console.qliphoth() >= 2 ? 0 : 1;
        // now and then, quietly, she cries in her corner (more when she's uneasy)
        if (level.random.nextFloat() < (state == 1 ? 0.05f : 0.02f))
            level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_SOB.get(), SoundSource.NEUTRAL, 0.5f, 1.0f);
        var there = level.getEntitiesOfClass(ScorchedGirl.class, console.cell());
        if (!there.isEmpty()) {
            for (ScorchedGirl g : there) {
                if (Math.abs(net.minecraft.util.Mth.wrapDegrees(g.getYRot() - yaw)) > 1) {
                    g.setYRot(yaw);
                    g.setYBodyRot(yaw);
                    g.setYHeadRot(yaw);
                }
                if (g.state() != state) {
                    if (state == 1)
                        for (ServerPlayer sp : inRuin(level, console))
                            sp.displayClientMessage(Component.literal("Only a small portion of the match lies unburnt now.").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
                    g.setState(state);
                }
            }
            return;
        }
        ScorchedGirl g = ModEntities.SCORCHED_GIRL.get().create(level);
        if (g == null) return;
        var home = console.home();
        g.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, yaw, 0);
        g.setYBodyRot(yaw);
        g.setYHeadRot(yaw);
        g.setState(state);
        level.addFreshEntity(g);
    }

    @Override
    public Class<? extends Entity> resident() {
        return ScorchedGirl.class;
    }
}
