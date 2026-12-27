package com.slop.projectminecraft.middle;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.network.MiddleGrudgePayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModItems;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Middle's grudge against a player (0 to 5, kept in {@link Middle#DATA}): killing a Little Brother adds 1, picking up a hair
 * coupon off the ground adds 2 (not one you dropped yourself), each in-game day with nothing new takes 1 off, but once you've
 * been written down it never drops below 1.
 * <p>
 * Ricardo comes for you right away at 5, or when you put 3 or more on it in one day; at 3 or 4 he comes at the next nightfall
 * (if you're still that high by then). Once you've beaten him ({@link #settled}) he never comes by himself again, and the grudge
 * stays at 0: the Little Brothers still turn up, but only fight back when hit. Each level
 * has its warning (a line in chat); at 3 the Middle's tag turns up sprayed on a wall near your bed.
 */
public final class Grudge {
    private Grudge() {}

    public static final int MAX = 5;

    static CompoundTag data(Player p) {
        return Middle.data(p);
    }

    public static int level(Player p) {
        return settled(p) ? 0 : data(p).getInt("grudge");       // square with the Big Brother: no grudge at all
    }

    public static boolean settled(Player p) {
        return data(p).getBoolean("settled");
    }

    /** Ricardo's due at the next nightfall. */
    public static boolean pending(Player p) {
        return data(p).getBoolean("nightPending");
    }

    static long day(Level level) {
        return level.getServer() == null ? 0 : level.getServer().overworld().getDayTime() / 24000L;
    }

    static boolean night(Level level) {
        long t = level.getServer().overworld().getDayTime() % 24000L;
        return t >= 13000 && t < 23000;
    }

    static void edit(ServerPlayer p, java.util.function.Consumer<CompoundTag> f) {
        CompoundTag t = data(p).copy();
        f.accept(t);
        p.setData(Middle.DATA, t);
        sync(p);
        com.slop.projectminecraft.finger.FingerAdvancements.middle(p);
    }

    public static void sync(ServerPlayer p) {
        CompoundTag t = data(p);
        Network.sendTo(p, new MiddleGrudgePayload(level(p), t.getBoolean("settled"), t.getBoolean("nightPending")));
    }

    static void say(ServerPlayer p, String key, ChatFormatting style) {
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.middle." + key).withStyle(style));
    }

    /** Puts {@code n} on the grudge (an offence today), with its warnings and Ricardo's arrival rules. */
    public static void offend(ServerPlayer p, int n, String why) {
        if (n <= 0) return;
        if (settled(p)) {
            // you beat Ricardo: the Middle doesn't hold the odd dead brother against you (only a coupon of yours calls him now)
            ProjectMinecraft.LOGGER.debug("Middle: no grudge for {} ({}): settled", p.getName().getString(), why);
            return;
        }
        long today = day(p.level());
        int before = level(p);
        edit(p, t -> {
            if (t.getLong("gainDay") != today) t.putInt("gainedToday", 0);
            int to = Math.min(MAX, before + n);
            t.putInt("gainedToday", t.getInt("gainedToday") + (to - before));
            t.putLong("gainDay", today);
            t.putLong("offenceDay", today);
            t.putLong("checkedDay", Math.max(t.getLong("checkedDay"), today));
            t.putInt("grudge", to);
        });
        int now = level(p);
        ProjectMinecraft.LOGGER.debug("Middle grudge {} -> {} for {} ({})", before, now, p.getName().getString(), why);
        for (int l = before + 1; l <= now; l++) warn(p, l);
        consider(p);
    }

    /** Sets the grudge outright (commands, tours): warnings for the levels it climbs through, no arrival yet. */
    public static void set(ServerPlayer p, int n) {
        int to = Math.max(0, Math.min(MAX, n)), before = level(p);
        long today = day(p.level());
        edit(p, t -> {
            t.putInt("grudge", to);
            t.putLong("checkedDay", today);
            if (to < 3) t.putBoolean("nightPending", false);
            if (to < before) t.putInt("gainedToday", 0);
        });
        for (int l = before + 1; l <= to; l++) warn(p, l);
    }

    public static void settle(ServerPlayer p, boolean settled) {
        edit(p, t -> {
            t.putBoolean("settled", settled);
            if (settled) {
                t.putInt("grudge", 0);
                t.putBoolean("nightPending", false);
                t.putInt("gainedToday", 0);
            }
        });
    }

    static void warn(ServerPlayer p, int level) {
        if (settled(p)) return;
        say(p, "grudge." + level, level >= 3 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.DARK_PURPLE);
        p.playNotifySound(com.slop.projectminecraft.registry.ModSounds.MID_BOOK.get(), SoundSource.HOSTILE, 1.0f, level >= 3 ? 0.8f : 1.0f);
        if (level == 3 && !data(p).getBoolean("tagged")) {
            if (sprayTag(p)) edit(p, t -> t.putBoolean("tagged", true));
        }
    }

    /** Ricardo's arrival rules, after the grudge goes up. */
    static void consider(ServerPlayer p) {
        if (settled(p) || !Config.RICARDO_ARRIVES.get()) return;
        int l = level(p);
        if (l >= MAX || data(p).getInt("gainedToday") >= 3) {
            if (MiddleSpawns.arrive(p)) edit(p, t -> {
                t.putBoolean("nightPending", false);
                t.putInt("gainedToday", 0);
            });
        } else if (l >= 3 && !pending(p)) {
            edit(p, t -> t.putBoolean("nightPending", true));
            say(p, "grudge.night", ChatFormatting.DARK_PURPLE);
        }
    }

    // ------------------------------------------------------------------ offences

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof MiddleSibling dead) || dead.level().isClientSide) return;
        dead.avenged();
        Entity killer = event.getSource().getEntity();
        Ricardo.brotherDied(dead, killer);
        // (a Little Brother out of the Mirror, in a Thread run, isn't one of theirs)
        if (killer instanceof ServerPlayer p && !p.isCreative() && !com.slop.projectminecraft.identity.ThreadRuns.ofRun(dead))
            offend(p, Config.GRUDGE_KILL.get(), "killed a Little Brother");
    }

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Post event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || !event.getOriginalStack().is(ModItems.HAIR_COUPON.get())) return;
        if (event.getItemEntity().getOwner() == p) return;                  // your own, dropped and picked back up
        p.playNotifySound(com.slop.projectminecraft.registry.ModSounds.MID_COUPON.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "middle/coupon");
        offend(p, Config.GRUDGE_COUPON.get(), "picked up a hair coupon");
    }

    // ------------------------------------------------------------------ time

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0) return;
        CompoundTag t = data(p);
        long today = day(p.level());
        long checked = t.getLong("checkedDay");
        if (today > checked) {
            // a day off the grudge for every day since with nothing new (never below 1 once written down)
            long quiet = (today - checked) - (t.getLong("offenceDay") >= checked && t.getInt("grudge") > 0 ? 1 : 0);
            int before = t.getInt("grudge");
            int to = before == 0 ? 0 : (int) Math.max(1, before - quiet);
            edit(p, e -> {
                e.putLong("checkedDay", today);
                e.putInt("grudge", to);
                e.putInt("gainedToday", 0);
                if (to < 3) e.putBoolean("nightPending", false);
            });
            if (to < before) say(p, "grudge.down", ChatFormatting.GRAY);
        }
        // he comes at nightfall, if you're still high enough
        if (pending(p) && night(p.level()) && level(p) >= 3 && !settled(p) && p.level().dimension() == Level.OVERWORLD) {
            if (MiddleSpawns.arrive(p)) edit(p, e -> e.putBoolean("nightPending", false));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) sync(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) sync(p);
    }

    // ------------------------------------------------------------------ the tag

    /** Sprays the Middle's tag on a wall near the player's bed (or near them, with no bed in this world). */
    public static boolean sprayTag(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos home = p.getRespawnPosition() != null && p.getRespawnDimension() == level.dimension() ? p.getRespawnPosition() : p.blockPosition();
        if (!level.hasChunksAt(home.offset(-6, 0, -6), home.offset(6, 0, 6))) home = p.blockPosition();        // (too far off to be there)
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos b : BlockPos.betweenClosed(home.offset(-6, -1, -6), home.offset(6, 2, 6))) spots.add(b.immutable());
        Collections.shuffle(spots, new java.util.Random(level.random.nextLong()));
        final BlockPos mid = home;
        spots.sort(java.util.Comparator.comparingInt(b -> (int) Math.sqrt(b.distSqr(mid))));   // near first, shuffled within each ring
        BlockState tag = MiddleBlocks.TAG.get().defaultBlockState();
        for (BlockPos at : spots) {
            if (at.distSqr(home) < 4 || !level.getBlockState(at).isAir()) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockState s = tag.setValue(MiddleBlocks.TagBlock.FACING, d.getOpposite());
                if (!s.canSurvive(level, at)) continue;
                level.setBlock(at, s, 3);
                level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.6f);
                say(p, "grudge.tag", ChatFormatting.DARK_PURPLE);
                com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "middle/tag");
                ProjectMinecraft.LOGGER.debug("Middle tag at {}", at);
                return true;
            }
        }
        return false;
    }
}
