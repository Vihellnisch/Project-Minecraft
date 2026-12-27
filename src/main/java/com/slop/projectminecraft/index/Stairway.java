package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ProjectMinecraft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * A staircase where there was none, down to the {@link Loom}. The ground is never touched: whoever's near is only told that those blocks
 * are steps (and told the truth again when it shuts, a minute later), and is gone the moment they set foot on it.
 */
public final class Stairway {
    private Stairway() {}

    static final int LONG = 7, LASTS = 1200;

    static final class Open {
        final ServerLevel level;
        final UUID owner;
        final BlockPos top;
        final Direction dir;
        final Map<BlockPos, BlockState> shown;
        int age;

        Open(ServerLevel level, UUID owner, BlockPos top, Direction dir) {
            this.level = level;
            this.owner = owner;
            this.top = top;
            this.dir = dir;
            shown = steps(top, dir);
        }
    }

    static final List<Open> OPEN = new ArrayList<>();

    /** (x along {@code dir}, w across it, from the first step, whose block is {@code top}.) */
    private static BlockPos at(BlockPos top, Direction dir, int x, int w, int down) {
        return top.relative(dir, x).relative(dir.getClockWise(), w).below(down);
    }

    private static Map<BlockPos, BlockState> steps(BlockPos top, Direction dir) {
        Map<BlockPos, BlockState> m = new HashMap<>();
        BlockState step = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, dir.getOpposite()), wall = Blocks.DEEPSLATE_TILES.defaultBlockState(),
                rim = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), glow = Blocks.OCHRE_FROGLIGHT.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int x = -1; x <= LONG; x++) for (int w = -2; w <= 2; w++) for (int d = 0; d <= LONG; d++) {
            boolean in = x >= 0 && x < LONG && Math.abs(w) < 2;
            BlockState s = !in ? d == 0 ? rim : Math.abs(w) == 2 && d == Math.min(x, LONG - 1) - 1 && x % 2 == 1 ? glow : wall : d < x ? air : d == x ? step : wall;
            if (x == LONG && Math.abs(w) < 2 && d >= LONG - 3) s = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
            m.put(at(top, dir, x, w, d), s);
        }
        return m;
    }

    /** Whether the ground's whole there: open above, solid below, nothing in it that keeps anything. */
    private static boolean sound(ServerLevel l, BlockPos top, Direction dir) {
        for (int x = -1; x <= LONG; x++) for (int w = -2; w <= 2; w++) {
            BlockPos b = at(top, dir, x, w, 0);
            if (!l.isLoaded(b) || !l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty() || !l.getFluidState(b.above()).isEmpty()) return false;
            if (Math.abs(w) < 2 && !l.getBlockState(b.above(2)).getCollisionShape(l, b.above(2)).isEmpty()) return false;
            for (int d = 0; d <= LONG; d++) {
                BlockPos q = b.below(d);
                if (d < 3 && !l.getBlockState(q).isCollisionShapeFullBlock(l, q) || l.getBlockState(q).hasBlockEntity() || !l.getFluidState(q).isEmpty()) return false;
            }
        }
        return true;
    }

    /** Opens one near {@code p} (shutting any they had). Null: there's nowhere. */
    @Nullable
    static Open open(ServerPlayer p) {
        if (Loom.in(p.level())) return null;
        ServerLevel l = p.serverLevel();
        for (Open o : List.copyOf(OPEN)) if (o.owner.equals(p.getUUID())) shut(o);
        for (int far = 3; far <= 14; far++) for (int i = 0; i < 4; i++) {
            Direction dir = i == 0 ? p.getDirection() : i == 1 ? p.getDirection().getClockWise() : i == 2 ? p.getDirection().getCounterClockWise() : p.getDirection().getOpposite();
            for (int dy : new int[]{-1, 0, -2, 1, -3, 2, -4}) for (int w : new int[]{0, 3, -3, 6, -6}) {
                BlockPos top = p.blockPosition().above(dy).relative(dir, far).relative(dir.getClockWise(), w);
                if (!sound(l, top, dir)) continue;
                Open o = new Open(l, p.getUUID(), top, dir);
                OPEN.add(o);
                show(o, true);
                l.playSound(null, top, ModSounds.INDEX_STAIRS.get(), SoundSource.BLOCKS, 2f, 1f);
                ProjectMinecraft.LOGGER.info("Index: a staircase for {} at {} going {}", p.getName().getString(), top.toShortString(), dir);
                return o;
            }
        }
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.loom_nowhere").withStyle(ChatFormatting.WHITE), true);
        return null;
    }

    private static void show(Open o, boolean open) {
        for (ServerPlayer p : o.level.getPlayers(p -> p.distanceToSqr(Vec3.atCenterOf(o.top)) < 80 * 80))
            for (var e : o.shown.entrySet()) p.connection.send(new ClientboundBlockUpdatePacket(e.getKey(), open ? e.getValue() : o.level.getBlockState(e.getKey())));
    }

    static void shut(Open o) {
        OPEN.remove(o);
        show(o, false);
    }

    static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel l) || OPEN.isEmpty()) return;
        for (Open o : List.copyOf(OPEN)) {
            if (o.level != l) continue;
            if (++o.age >= LASTS) {
                shut(o);
                continue;
            }
            if (o.age % 40 == 0) show(o, true);                                              // (for whoever's come up since)
            if (o.age % 6 == 0) {
                Vec3 c = Vec3.atCenterOf(o.top.relative(o.dir, 3));
                l.sendParticles(ParticleTypes.WAX_ON, c.x, c.y + 0.2, c.z, 2, 1.0, 0.3, 1.0, 0.2);
            }
            for (ServerPlayer p : l.getPlayers(p -> p.isAlive() && !p.isSpectator())) {
                Vec3 d = p.position().subtract(Vec3.atBottomCenterOf(o.top));
                double along = d.x * o.dir.getStepX() + d.z * o.dir.getStepZ(), across = Math.abs(d.x * o.dir.getStepZ()) + Math.abs(d.z * o.dir.getStepX());
                if (along < -0.45 || along > LONG || across > 1.5 || d.y > 1.6 || d.y < -LONG) continue;
                Vec3 out = Vec3.atBottomCenterOf(at(o.top, o.dir, -2, 0, -1));
                for (var en : o.shown.entrySet()) p.connection.send(new ClientboundBlockUpdatePacket(en.getKey(), l.getBlockState(en.getKey())));
                Loom.enter(p, o.owner, out);
            }
        }
    }
}
