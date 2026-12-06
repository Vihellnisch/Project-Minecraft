package com.slop.projectminecraft.abno.dreaming;

import com.slop.projectminecraft.abno.AbnoProfile;
import com.slop.projectminecraft.abno.WorkConsoleBlockEntity;
import com.slop.projectminecraft.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/**
 * The Dreaming Current (T-02-71, WAW), by LobCorp's numbers: Instinct is his best work, Attachment and Repression fair, and
 * Insight never takes (0% at every level). Qliphoth 2; a work costs a point when it ends Bad, when the worker finishes below 30%
 * health (LobCorp: the employee panicked) or starving (food 6 or less: our stand-in for Temperance 1). At 0 he breaches (the
 * breach itself is the next step; for now the unit shudders and the counter resets). Failed boxes hurt as White damage.
 * <p>Candy: hold one when you start Attachment work and he takes it: +15% success for the work (grape, his favourite: +30%,
 * and if the work doesn't end Bad his Qliphoth counter goes back up one). He doesn't speak; he shows it (bubbles, hearts).
 * Too much in a day (3) and he drifts off "seeing the ocean": the next works end after 8 boxes and he takes no more until the
 * next day.
 */
public final class DreamingProfile extends AbnoProfile {
    public static final DreamingProfile INSTANCE = new DreamingProfile();

    private DreamingProfile() {
        super("dreaming", "THE DREAMING CURRENT", "Ecstasy", "T-02-71", "WAW", 0xFF9A6AE8, "WHITE", 0xFFF2EEE2, 64, "3 - 6", 2,
                new Work(WorkConsoleBlockEntity.INSTINCT, "Instinct", 0xFFC42A3A, 0, 0, 0.55f, 1),
                new Work(WorkConsoleBlockEntity.INSIGHT, "Insight", 0xFFE8E2C4, 64, 0, 0f, 1),
                new Work(WorkConsoleBlockEntity.ATTACHMENT, "Attachment", 0xFF3C78E0, 0, 96, 0.45f, 1),
                new Work(WorkConsoleBlockEntity.REPRESSION, "Repression", 0xFF34B8A6, 192, 0, 0.45f, 3));
    }

    @Override
    public Supplier<? extends EntityType<?>> portrait() {
        return ModEntities.DREAMING_CURRENT;
    }

    @Override
    public float portraitScale() {
        return 13;
    }

    @Override
    public String[] workTooltip(byte action, int obs) {
        if (action == WorkConsoleBlockEntity.INSIGHT && obs >= 1) return new String[]{"He never takes to Insight work.", "Every box fails."};
        return null;
    }

    @Override
    public boolean lowersQliphoth(int result, ServerPlayer worker) {
        if (result == 0) return true;
        if (worker == null) return false;
        return worker.getHealth() < worker.getMaxHealth() * 0.3f || worker.getFoodData().getFoodLevel() <= 6;
    }

    @Override
    public void meltdown(WorkConsoleBlockEntity console, ServerLevel level) {
        DreamingBreach b = new DreamingBreach(console, level);
        if (b.start()) {
            console.startEvent(b);
            return;
        }
        // nowhere to go (a console outside the ruins): the unit only shudders
        com.slop.projectminecraft.ProjectMinecraft.LOGGER.warn("The Dreaming Current couldn't breach from the console at {}: no ruin halls known to it", console.getBlockPos());
        AABB cell = console.cell();
        level.playSound(null, console.home(), com.slop.projectminecraft.registry.ModSounds.DREAM_BREACH.get(), net.minecraft.sounds.SoundSource.HOSTILE, 1.2f, 1.2f);
        for (ServerPlayer sp : level.players())
            if (cell.inflate(24).contains(sp.position()))
                sp.displayClientMessage(Component.literal("Qliphoth meltdown: The Dreaming Current stirs in his unit.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /**
     * Good work earns things now and then: his gift (LobCorp's 3%: here 4%, 8% from observation 4, once observation is 2), a
     * Candy Wrapper (1 in 4), a Dream Bubble (1 in 16). Normal work: a wrapper now and then (1 in 8).
     */
    @Override
    public void giftRoll(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, int result, int obsBefore) {
        java.util.List<ItemStack> got = new java.util.ArrayList<>();
        if (giftLuck(p, "dreaming", result == 2 && obsBefore >= 2, obsBefore >= 4 ? 0.15f : 0.10f)) {
            got.add(new ItemStack(DreamingItems.GIFT.get()));
            p.sendSystemMessage(Component.literal("He blows you a bubble. It doesn't burst.").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        }
        if (result == 2 && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.25f) || result == 1 && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.125f)) got.add(new ItemStack(DreamingItems.WRAPPER.get()));
        if (result == 2 && level.random.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.0625f)) got.add(new ItemStack(DreamingItems.DREAM_BUBBLE.get()));
        for (ItemStack s : got) if (!p.getInventory().add(s)) p.drop(s, false);
    }

    @Override
    public void resumeEvent(WorkConsoleBlockEntity console, ServerLevel level, net.minecraft.nbt.CompoundTag tag) {
        DreamingBreach.tidy(console, level, tag);
    }

    static final int TOO_MUCH = 3, DRIFT_BOXES = 8;

    /** Candy fed today (reset when the day changes). */
    static int fedToday(WorkConsoleBlockEntity console, ServerLevel level) {
        long day = level.getDayTime() / 24000;
        if (console.data.getLong("FedDay") != day) {
            console.data.putLong("FedDay", day);
            console.data.putInt("Fed", 0);
        }
        return console.data.getInt("Fed");
    }

    @Override
    public float workStart(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action) {
        console.data.putBoolean("Grape", false);
        console.data.putBoolean("FedNow", false);
        if (action != WorkConsoleBlockEntity.ATTACHMENT) return 0;
        int fed = fedToday(console, level);
        InteractionHand hand = p.getMainHandItem().getItem() instanceof DreamingItems.Candy ? InteractionHand.MAIN_HAND
                : p.getOffhandItem().getItem() instanceof DreamingItems.Candy ? InteractionHand.OFF_HAND : null;
        if (hand == null) return 0;
        var f = facing(console);
        Vec3 mouth = Vec3.atBottomCenterOf(console.home()).add(f.getStepX() * 1.8, 3.0, f.getStepZ() * 1.8);
        if (fed >= TOO_MUCH) {
            // he's already far away; he doesn't even look at it
            p.displayClientMessage(Component.literal("He doesn't notice the candy. He's somewhere far away, seeing the ocean.").withStyle(ChatFormatting.AQUA), true);
            return 0;
        }
        ItemStack stack = p.getItemInHand(hand);
        boolean grape = stack.is(DreamingItems.GRAPE.get());
        if (!p.getAbilities().instabuild) stack.shrink(1);
        console.data.putInt("Fed", fed + 1);
        console.data.putBoolean("FedNow", true);
        console.data.putBoolean("Grape", grape);
        // he takes it: a happy bubble burst at his mouth (hearts for grape)
        level.playSound(null, mouth.x, mouth.y, mouth.z, com.slop.projectminecraft.registry.ModSounds.DREAM_CANDY.get(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        level.playSound(null, mouth.x, mouth.y, mouth.z, com.slop.projectminecraft.registry.ModSounds.DREAM_POP.get(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        level.sendParticles(ParticleTypes.BUBBLE_POP, mouth.x, mouth.y, mouth.z, 24, 0.8, 0.6, 0.8, 0.05);
        level.sendParticles(grape ? ParticleTypes.HEART : ParticleTypes.HAPPY_VILLAGER, mouth.x, mouth.y + 0.6, mouth.z, grape ? 7 : 5, 0.7, 0.4, 0.7, 0);
        p.displayClientMessage(Component.literal(grape ? "He takes the grape candy. His favourite." : "He takes the candy.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return grape ? 0.30f : 0.15f;
    }

    @Override
    public int workBoxes(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action) {
        // fed too much today: he drifts off partway (the feeding that reached the limit still gets its full work)
        return fedToday(console, level) >= TOO_MUCH && !console.data.getBoolean("FedNow") ? DRIFT_BOXES : WorkConsoleBlockEntity.BOXES;
    }

    @Override
    public void workEnd(WorkConsoleBlockEntity console, ServerLevel level, ServerPlayer p, byte action, int result) {
        if (console.data.getBoolean("Grape") && result >= 1) console.addQliphoth(1);
        if (console.workBoxes() < WorkConsoleBlockEntity.BOXES && p != null)
            p.displayClientMessage(Component.literal("He drifted off partway, seeing the ocean.").withStyle(ChatFormatting.AQUA), true);
        console.data.putBoolean("Grape", false);
        console.data.putBoolean("FedNow", false);
    }

    /**
     * The way he faces in his unit: toward the right-hand wall as seen through the window, so you see him side-on. The console
     * stands outside the window, so the longer way from his spot toward it is out through the front.
     */
    static net.minecraft.core.Direction facing(WorkConsoleBlockEntity console) {
        var home = console.home();
        int dx = console.getBlockPos().getX() - home.getX(), dz = console.getBlockPos().getZ() - home.getZ();
        net.minecraft.core.Direction front = Math.abs(dx) >= Math.abs(dz) ? (dx < 0 ? net.minecraft.core.Direction.WEST : net.minecraft.core.Direction.EAST)
                : (dz < 0 ? net.minecraft.core.Direction.NORTH : net.minecraft.core.Direction.SOUTH);
        // someone at the window looks the other way, into the unit; their right is that turned clockwise
        return front.getOpposite().getClockWise();
    }

    @Override
    public void keepInUnit(WorkConsoleBlockEntity console, ServerLevel level) {
        float yaw = facing(console).toYRot();
        var there = level.getEntitiesOfClass(DreamingCurrent.class, console.cell());
        if (!there.isEmpty()) {
            // he keeps to it (and one placed before this turns round)
            for (DreamingCurrent d : there)
                if (Math.abs(net.minecraft.util.Mth.wrapDegrees(d.getYRot() - yaw)) > 1) {
                    d.setYRot(yaw);
                    d.setYBodyRot(yaw);
                    d.setYHeadRot(yaw);
                }
            return;
        }
        DreamingCurrent d = ModEntities.DREAMING_CURRENT.get().create(level);
        if (d == null) return;
        var home = console.home();
        d.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, yaw, 0);
        d.setYBodyRot(yaw);
        d.setYHeadRot(yaw);
        d.setPersistenceRequired();
        level.addFreshEntity(d);
    }

    @Override
    public Class<? extends Entity> resident() {
        return DreamingCurrent.class;
    }
}
