package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.network.MirrorPayload;
import com.slop.projectminecraft.network.Network;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Yan, the Messenger, on his feet (and see {@link YanDistorted}). */
public class Yan extends IndexMob {
    /** Drawn with the ink risen up the cloak (how the Identity looks). */
    public boolean inked;

    public Yan(EntityType<? extends Yan> type, Level level) {
        super(type, level);
    }

    @Override
    public String figure() {
        return inked ? "yan_battle" : "yan";
    }

    public static final int GIVE_UP = 1, DISTORT = 2, KNEEL = 3;
    private static final String[] CLIPS = {null, "give_up", "distort", "kneel"};

    @Override
    public String clip(int state) {
        return state < CLIPS.length ? CLIPS[state] : null;
    }

    // ------------------------------------------------------------------ after it

    /** Ticks he has left, himself again (0: it isn't that). */
    private int left;
    static final int LAST = 197;

    /** Whom the Mirror shows his world to, when he's gone (they've beaten him for the first time). */
    final List<UUID> shows = new ArrayList<>();

    void last() {
        left = LAST;
        setState(KNEEL);
    }

    private void lasts() {
        if (left == LAST - 48) Loom.say((ServerLevel) level(), getEyePosition(), Loom.YAN, 17);
        if (left == LAST - 125) Loom.say((ServerLevel) level(), getEyePosition(), Loom.YAN, 18);
        if (--left > 0) return;
        for (UUID u : shows) if (((ServerLevel) level()).getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p) Network.sendTo(p, MirrorPayload.showVision(Identity.INDEX));
        ink();
        discard();
    }

    // ------------------------------------------------------------------ bringing a slip

    /** Whom he has one for, and how long he's stood there. */
    @Nullable private UUID to;
    private int stood;

    /** He's before them, at {@code at}, with a Prescript; he hands it over and goes. */
    void deliver(ServerPlayer p, Vec3 at) {
        to = p.getUUID();
        float yaw = (float) (Mth.atan2(p.getZ() - at.z, p.getX() - at.x) * Mth.RAD_TO_DEG) - 90;
        moveTo(at.x, at.y, at.z, yaw, 0);
        yBodyRot = yHeadRot = yaw;
        setInvulnerable(true);
        p.level().addFreshEntity(this);
        ink();
    }

    private void ink() {
        ((ServerLevel) level()).sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1, getZ(), 24, 0.35, 0.8, 0.35, 0.02);
        playSound(ModSounds.INDEX_INK.get(), 1, 0.9f);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (left > 0) lasts();
        if (to == null) return;
        stood++;
        ServerPlayer p = ((ServerLevel) level()).getServer().getPlayerList().getPlayer(to);
        if (p == null || p.level() != level() || stood > 130) {
            ink();
            discard();
            return;
        }
        getLookControl().setLookAt(p, 20, 20);
        if (stood == 25)
            p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.says", getDisplayName(), Component.translatable("msg.projectminecraft.index.yan_brings" + random.nextInt(5)))
                    .withStyle(ChatFormatting.WHITE));
        PrescriptTracker.Live l = PrescriptTracker.live(p);
        if (stood == 55 && l.open == null && "yan_here".equals(l.way)) Members.arrive(p, l, "yan", null);
    }

    /** (One who's only here to bring something isn't kept.) */
    @Override
    public boolean shouldBeSaved() {
        return to == null && super.shouldBeSaved();
    }
}
