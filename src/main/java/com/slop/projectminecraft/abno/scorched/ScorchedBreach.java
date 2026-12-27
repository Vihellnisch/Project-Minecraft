package com.slop.projectminecraft.abno.scorched;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.ConsoleEvent;
import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.abno.WorkConsoleBlockEntity;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.ruins.LCorpRuinsPiece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Scorched Girl's breach (LobCorp's MatchGirl escape): she leaves her unit crying and marks someone in the ruin (a burning match
 * over their head, for everyone to see; never someone at work on a console), then walks slowly to them. About 6 blocks away she
 * stops and ignites for 5 s, then explodes: Red damage to everything in the blast (other loose abnormalities too), no blocks
 * broken. She reforms in her cell and the counter is full again. Her mark moves on if they leave the ruin or die; with no one to
 * mark she walks to the main room and explodes there.
 * <p>
 * Stopping her: she's frail (60 HP, magic and armour-piercing hurt her double, plain blows half). Suppressed, she crumbles to ash
 * and reforms in her unit (PE for the suppression). One Sin's Confess calms her: the mark drops and she goes back.
 */
public class ScorchedBreach implements ConsoleEvent {
    enum Phase {WALK, IGNITE, DONE}

    public static final int IGNITE_TICKS = 100, STOP_AT = 5, MAX_TICKS = 20 * 180;
    /** Breaches under way (One Sin's Confess and the tours look for one in a ruin). */
    static final java.util.Set<ScorchedBreach> ACTIVE = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    static final String[] LINES = {"People...", "Laughter...", "Happiness... Warmth...", "Fireplace...", "Cold..."};
    /** Tours: log as it goes. */
    public static boolean LOG;

    final WorkConsoleBlockEntity console;
    final ServerLevel level;
    final int[] turn;
    final BlockPos corner;
    final ServerBossEvent bar = com.slop.projectminecraft.boss.BossFight.track(new ServerBossEvent(Component.literal("Scorched Girl"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
    ScorchedGirl girl;
    UUID target;
    Phase phase = Phase.WALK;
    int t, phaseT, stuck;
    /** Still in her cell, walking to her door (the open iron door is too tight to path through: she steps through it). */
    boolean leaving = true;
    Vec3 lastPos = Vec3.ZERO;
    boolean over;
    /** What became of it (tours): "blast", "suppressed", "confessed", "stopped". */
    public String outcome = "";

    public ScorchedBreach(WorkConsoleBlockEntity console, ServerLevel level) {
        this.console = console;
        this.level = level;
        this.turn = LCorpRuinsPiece.ruinTurn(console.ruinA(), console.ruinB());
        this.corner = console.ruinA();
    }

    /** Breaches loose in the ruin with this corner (its consoles' ruinA), in this level. */
    public static List<ScorchedBreach> active(ServerLevel level, BlockPos ruinA) {
        List<ScorchedBreach> out = new ArrayList<>();
        if (ruinA == null) return out;
        for (ScorchedBreach b : ACTIVE) if (!b.over && b.level == level && ruinA.equals(b.console.ruinA())) out.add(b);
        return out;
    }

    /** A local floor spot (x, z) in the world, at standing height. */
    BlockPos world(int lx, int lz) {
        return new BlockPos(corner.getX() + turn[0] * (lx - 1) + turn[1] * lz, corner.getY(), corner.getZ() + turn[2] * (lx - 1) + turn[3] * lz);
    }

    /** Starts it: she leaves her unit, her door swings open, she marks someone. False if she isn't in a ruin. */
    public boolean start() {
        if (turn == null) return false;
        List<ScorchedGirl> there = level.getEntitiesOfClass(ScorchedGirl.class, console.cell());
        girl = there.isEmpty() ? ModEntities.SCORCHED_GIRL.get().create(level) : there.get(0);
        if (girl == null) return false;
        if (there.isEmpty()) {
            Vec3 h = Vec3.atBottomCenterOf(console.home());
            girl.moveTo(h.x, h.y, h.z, 0, 0);
            level.addFreshEntity(girl);
        }
        girl.breach = this;
        var maxHp = girl.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (maxHp != null) maxHp.setBaseValue(Config.SCORCHED_HEALTH.get());
        girl.setHealth(girl.getMaxHealth());
        girl.setState(2);
        girl.setAnim(ScorchedGirl.WALK);
        door(true);
        ACTIVE.add(this);
        retarget(true);
        level.playSound(null, girl.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_FLARE.get(), SoundSource.HOSTILE, 2.0f, 0.9f);
        return true;
    }

    /** Her unit's door (local x {@link LCorpRuinsPiece#UNIT_FRONT}, z SCORCHED_Z - 3), open while she's out. */
    void door(boolean open) {
        BlockPos d = world(LCorpRuinsPiece.UNIT_FRONT, LCorpRuinsPiece.SCORCHED_Z - 3);
        if (!level.isLoaded(d)) return;
        var s = level.getBlockState(d);
        if (s.getBlock() instanceof DoorBlock door && s.getValue(DoorBlock.OPEN) != open) door.setOpen(null, level, s, d, open);
    }

    /** Players she can mark: in the ruin, alive, playing, and not at work on a console. */
    List<ServerPlayer> candidates() {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer sp : ScorchedProfile.inRuin(level, console))
            if (sp.isAlive() && !sp.isSpectator() && sp.level() == level && !WorkConsoleBlockEntity.WORKING.contains(sp.getUUID())) out.add(sp);
        return out;
    }

    ServerPlayer targetPlayer() {
        ServerPlayer p = target == null ? null : level.getServer().getPlayerList().getPlayer(target);
        return p != null && p.level() == level && p.isAlive() ? p : null;
    }

    /** Keeps her mark on someone who can be marked; picks again (at random) if they can't. */
    void retarget(boolean announce) {
        ServerPlayer cur = targetPlayer();
        List<ServerPlayer> c = candidates();
        if (cur != null && c.contains(cur)) return;
        ServerPlayer next = c.isEmpty() ? null : c.get(level.random.nextInt(c.size()));
        if (!announce && cur == null && next == null && target == null) return;   // still nobody: on to the main room
        target = next == null ? null : next.getUUID();
        girl.setMark(next == null ? -1 : next.getId());
        for (ServerPlayer sp : ScorchedProfile.inRuin(level, console)) {
            String msg = next == null ? "Qliphoth meltdown: Scorched Girl has breached. She walks toward the main room."
                    : sp == next ? "Qliphoth meltdown: Scorched Girl has breached. She is coming for you."
                    : "Qliphoth meltdown: Scorched Girl has breached. She is coming for " + next.getName().getString() + ".";
            if (announce || sp == next) sp.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.RED), true);
        }
        if (LOG) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("TOUR scorched breach: marked {}", next == null ? "nobody (main room)" : next.getName().getString());
    }

    /** Where she's headed: her mark, or the main room by the tank. */
    Vec3 goal() {
        ServerPlayer p = targetPlayer();
        return p != null ? p.position() : Vec3.atBottomCenterOf(world(24, 23));
    }

    @Override
    public boolean tick() {
        if (over) return false;
        if (girl == null || !girl.isAlive()) {
            end("stopped");
            return false;
        }
        if (com.slop.projectminecraft.apocalypse.Stasis.held(girl)) {     // held still: so's the breach
            girl.still();
            bar.setProgress(Mth.clamp(girl.getHealth() / girl.getMaxHealth(), 0, 1));
            return true;
        }
        t++;
        phaseT++;
        bar.setProgress(Mth.clamp(girl.getHealth() / girl.getMaxHealth(), 0, 1));
        if (t % 20 == 0) {
            for (ServerPlayer sp : ScorchedProfile.inRuin(level, console)) bar.addPlayer(sp);
            for (ServerPlayer sp : new ArrayList<>(bar.getPlayers())) if (sp.level() != level || sp.distanceTo(girl) > 96) bar.removePlayer(sp);
        }
        // her match burns brighter; the flame drips embers as she goes
        if (t % 4 == 0) level.sendParticles(ParticleTypes.SMALL_FLAME, girl.getX(), girl.getY() + 1.0, girl.getZ(), 1, 0.2, 0.2, 0.2, 0.01);
        switch (phase) {
            case WALK -> walk();
            case IGNITE -> ignite();
            default -> {
            }
        }
        return !over;
    }

    void walk() {
        if (t % 20 == 0) retarget(false);
        if (t % 50 == 0) speak();
        if (t % 60 == 25) level.playSound(null, girl.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_SOB.get(), SoundSource.HOSTILE, 1.2f, 1.0f);
        if (!leaving && t % 9 == 0 && girl.getDeltaMovement().horizontalDistanceSqr() > 1e-4)
            level.playSound(null, girl.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_STEP.get(), SoundSource.HOSTILE, 0.7f, 0.9f + level.random.nextFloat() * 0.2f);
        if (leaving) {
            Vec3 in = Vec3.atBottomCenterOf(world(LCorpRuinsPiece.UNIT_FRONT + 1, LCorpRuinsPiece.SCORCHED_Z - 3));
            girl.getMoveControl().setWantedPosition(in.x, in.y, in.z, 1.0);
            if (girl.position().distanceToSqr(in) < 0.8 || t > 200) {
                Vec3 out = Vec3.atBottomCenterOf(world(LCorpRuinsPiece.UNIT_FRONT - 2, LCorpRuinsPiece.SCORCHED_Z - 3));
                girl.moveTo(out.x, out.y, out.z, girl.getYRot(), 0);
                level.sendParticles(ParticleTypes.SMOKE, out.x, out.y + 0.8, out.z, 12, 0.3, 0.5, 0.3, 0.01);
                leaving = false;
                lastPos = girl.position();
            }
            return;
        }
        Vec3 g = goal();
        double d = girl.position().distanceTo(g);
        ServerPlayer p = targetPlayer();
        boolean arrived = p != null ? d <= STOP_AT && girl.hasLineOfSight(p) : d <= 2.0;
        if (arrived || t >= MAX_TICKS) {
            girl.getNavigation().stop();
            girl.setAnim(ScorchedGirl.IGNITE);
            phase = Phase.IGNITE;
            phaseT = 0;
            for (ServerPlayer sp : ScorchedProfile.inRuin(level, console))
                sp.displayClientMessage(Component.literal("Only a small portion of the match lies unburnt now.").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
            level.playSound(null, girl.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_IGNITE.get(), SoundSource.HOSTILE, 2.5f, 1.0f);
            if (LOG) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("TOUR scorched breach: ignites {} blocks from her goal at t {}", String.format("%.1f", d), t);
            return;
        }
        if (t % 10 == 0) {
            if (!girl.getNavigation().moveTo(g.x, g.y, g.z, 1.0)) girl.getMoveControl().setWantedPosition(g.x, g.y, g.z, 1.0);
            // stuck (no path through the rubble): she pushes on straight at it
            if (girl.position().distanceToSqr(lastPos) < 0.04) stuck++;
            else stuck = 0;
            lastPos = girl.position();
            if (stuck >= 6) girl.getMoveControl().setWantedPosition(g.x, g.y, g.z, 1.0);
            if (stuck == 6 && LOG) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("TOUR scorched breach: stuck at {} heading for {}", girl.blockPosition(), BlockPos.containing(g));
        }
    }

    void speak() {
        String l = LINES[level.random.nextInt(LINES.length)];
        for (ServerPlayer sp : level.players())
            if (sp.distanceToSqr(girl) < 14 * 14) sp.displayClientMessage(Component.literal(l).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
        level.playSound(null, girl.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_LINE.get(), SoundSource.HOSTILE, 1.3f, 1.0f);
    }

    void ignite() {
        ServerPlayer p = targetPlayer();
        if (p != null) girl.getLookControl().setLookAt(p);
        girl.setDeltaMovement(0, girl.getDeltaMovement().y, 0);
        float f = phaseT / (float) IGNITE_TICKS;
        level.sendParticles(ParticleTypes.FLAME, girl.getX(), girl.getY() + 1.0, girl.getZ(), 2 + (int) (f * 10), 0.3 + f * 0.5, 0.5, 0.3 + f * 0.5, 0.02 + f * 0.04);
        if (phaseT >= IGNITE_TICKS) blast();
    }

    /** The blast: Red to everything in reach (her own kind loose in the ruin too), fire, ash; then she reforms in her unit. */
    void blast() {
        Vec3 c = girl.position().add(0, 0.8, 0);
        double r = Config.SCORCHED_BLAST_RADIUS.get();
        float dmg = Config.SCORCHED_BLAST_DAMAGE.get().floatValue();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 200, r * 0.35, 1.0, r * 0.35, 0.25);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 80, r * 0.3, 1.0, r * 0.3, 0.05);
        level.sendParticles(ParticleTypes.ASH, c.x, c.y + 1, c.z, 200, r * 0.4, 1.5, r * 0.4, 0.02);
        level.playSound(null, girl.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_EXPLODE.get(), SoundSource.HOSTILE, 4.0f, 1.0f);
        int n = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r + 2))) {
            AABB bb = e.getBoundingBox();
            double nx = Mth.clamp(c.x, bb.minX, bb.maxX) - c.x, ny = Mth.clamp(c.y, bb.minY, bb.maxY) - c.y, nz = Mth.clamp(c.z, bb.minZ, bb.maxZ) - c.z;
            if (e == girl || nx * nx + ny * ny + nz * nz > r * r || e instanceof net.minecraft.world.entity.decoration.ArmorStand) continue;
            if (e.isSpectator() || !e.hurt(level.damageSources().explosion(girl, girl), dmg)) continue;
            n++;
            e.igniteForSeconds(4);
        }
        if (LOG) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("TOUR scorched breach: blast hit {} things", n);
        end("blast");
    }

    /** Hit down to her last: she crumbles to ash and reforms in her unit; the suppression pays PE. */
    public void suppress() {
        if (over) return;
        Vec3 c = girl.position();
        level.sendParticles(ParticleTypes.ASH, c.x, c.y + 0.8, c.z, 120, 0.4, 0.6, 0.4, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 0.8, c.z, 30, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, girl.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SCORCHED_ASH.get(), SoundSource.HOSTILE, 2.0f, 1.0f);
        // what she leaves where she crumbled: the stuff of her E.G.O
        var r = level.random;
        java.util.List<net.minecraft.world.item.ItemStack> drops = new java.util.ArrayList<>();
        drops.add(new net.minecraft.world.item.ItemStack(ScorchedItems.BURNT_MATCH.get(), 2 + r.nextInt(2)));
        if (r.nextFloat() < com.slop.projectminecraft.ruins.Facility.yield(level, 0.35f)) drops.add(new net.minecraft.world.item.ItemStack(ScorchedItems.ASHES.get()));
        for (var st : drops) {
            var it = new net.minecraft.world.entity.item.ItemEntity(level, c.x, c.y + 0.5, c.z, st);
            it.setDeltaMovement((r.nextDouble() - 0.5) * 0.2, 0.25, (r.nextDouble() - 0.5) * 0.2);
            level.addFreshEntity(it);
        }
        int pe = Config.SCORCHED_SUPPRESS_PE.get();
        Enkephalin.get(level).add(level.getServer(), pe);
        Enkephalin.get(level).markBeaten(console.abno());
        for (ServerPlayer sp : ScorchedProfile.inRuin(level, console))
            sp.displayClientMessage(Component.literal("Scorched Girl crumbles to ash. She reforms in her unit.  +" + pe + " PE").withStyle(ChatFormatting.GREEN), true);
        end("suppressed");
    }

    /** One Sin heard a confession: she stops crying, the mark drops, she goes back to her unit. */
    public void confessed() {
        if (over) return;
        Vec3 c = girl.position();
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1, c.z, 40, 0.5, 0.7, 0.5, 0.05);
        for (ServerPlayer sp : ScorchedProfile.inRuin(level, console))
            sp.displayClientMessage(Component.literal("Scorched Girl stops crying. The flame settles; she goes back to her unit.").withStyle(ChatFormatting.GOLD), true);
        end("confessed");
    }

    public ScorchedGirl girl() {
        return girl;
    }

    public ServerPlayer marked() {
        return targetPlayer();
    }

    public String phaseName() {
        return phase.name();
    }

    /** It's over: the bar gone, her door shut, her back in her corner, calm, the counter full. */
    void end(String how) {
        if (over) return;
        over = true;
        outcome = how;
        phase = Phase.DONE;
        bar.removeAllPlayers();
        door(false);
        if (girl != null && girl.isAlive()) home(girl, console);
        console.resetQliphoth();
    }

    static void home(ScorchedGirl g, WorkConsoleBlockEntity console) {
        float yaw = ScorchedProfile.facing(console).toYRot();
        Vec3 h = Vec3.atBottomCenterOf(console.home());
        g.breach = null;
        g.setMark(-1);
        g.getNavigation().stop();
        g.moveTo(h.x, h.y, h.z, yaw, 0);
        g.setYBodyRot(yaw);
        g.setYHeadRot(yaw);
        g.setDeltaMovement(Vec3.ZERO);
        g.clearFire();
        g.setHealth(g.getMaxHealth());
        g.setState(0);
        g.setAnim(ScorchedGirl.IDLE);
    }

    @Override
    public void stop() {
        if (over) return;
        end("stopped");
    }

    @Override
    public void unloaded() {
        over = true;
        bar.removeAllPlayers();
        ACTIVE.remove(this);
    }

    @Override
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (girl != null) tag.putUUID("Girl", girl.getUUID());
        return tag;
    }

    /** A breach saved when the world closed: she's back in her unit, the door shut (the breach doesn't pick up again). */
    static void tidy(WorkConsoleBlockEntity console, ServerLevel level, CompoundTag tag) {
        if (tag.hasUUID("Girl") && level.getEntity(tag.getUUID("Girl")) instanceof ScorchedGirl g) home(g, console);
        ScorchedBreach b = new ScorchedBreach(console, level);
        if (b.turn != null) b.door(false);
        console.resetQliphoth();
    }
}
