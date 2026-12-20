package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Rufo out in the world, when you ask for her: break the seal on a {@link Ring#GALLERY_INVITATION} (her rematch, as Ricardo's
 * coupon and Lei Heng's Tigermark Round are theirs) and a white door opens a few steps ahead of you, and she comes through it, claw
 * first. Killing her Students never brings her. Overworld only, not on Peaceful, not if she's already near; if you're in another
 * boss fight she waits for it to end. If she wins, or you get away, she leaves through a door of her own.
 */
public final class RufoHunt {
    private RufoHunt() {}

    /** Ticks from the seal broken to her door. */
    public static final int DELAY = 50;

    /** Player → game time her door opens. */
    static final Map<UUID, Long> PENDING = new HashMap<>();
    /** Player → the coming (door, then her), while it plays. */
    static final Map<UUID, Coming> COMING = new HashMap<>();

    static final class Coming {
        int t;
        @Nullable UUID door, rufo;
    }

    /** Why she can't be called here: null if she can, else the message key. */
    @Nullable
    public static String refusal(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return "msg.projectminecraft.ring.invite_nowhere";
        if (level.getDifficulty() == Difficulty.PEACEFUL) return "msg.projectminecraft.ring.invite_peaceful";
        if (PENDING.containsKey(p.getUUID()) || COMING.containsKey(p.getUUID())
                || !level.getEntitiesOfClass(Rufo.class, p.getBoundingBox().inflate(64), Rufo::isAlive).isEmpty())
            return "msg.projectminecraft.ring.invite_here";
        return null;
    }

    /** Her door opens on them in {@code delay} ticks. */
    public static void call(ServerPlayer p, int delay) {
        PENDING.put(p.getUUID(), p.serverLevel().getGameTime() + delay);
    }

    static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;                              // (she waits until it isn't)
        if (!PENDING.isEmpty()) {
            long now = level.getGameTime();
            for (var it = PENDING.entrySet().iterator(); it.hasNext(); ) {
                var en = it.next();
                if (now < en.getValue()) continue;
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(en.getKey());
                if (p == null || p.level() != level || !p.isAlive()) continue;                // (she waits for them to come back)
                if (p.hasEffect(com.slop.projectminecraft.boss.BossFight.EFFECT)) {             // (not on top of another boss)
                    en.setValue(now + 200);
                    continue;
                }
                it.remove();
                if (!level.getEntitiesOfClass(Rufo.class, p.getBoundingBox().inflate(64), Rufo::isAlive).isEmpty()) continue;
                COMING.put(p.getUUID(), new Coming());
            }
        }
        if (COMING.isEmpty()) return;
        for (var it = COMING.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(en.getKey());
            if (p == null || p.level() != level) {
                if (en.getValue().rufo == null) PENDING.put(en.getKey(), level.getGameTime() + DELAY);   // (gone before she came: she'll come later)
                it.remove();
            } else if (!tick(level, p, en.getValue())) it.remove();
        }
    }

    /** One tick of her coming; false once it's played out. */
    static boolean tick(ServerLevel level, ServerPlayer p, Coming c) {
        c.t++;
        if (c.t == 1) {
            CorridorDoor d = door(level, p);
            if (d == null) {
                ProjectMinecraft.LOGGER.info("Ring: nowhere for Rufo's door by {}", p.getName().getString());
                PENDING.put(p.getUUID(), level.getGameTime() + 100);                          // (try again in a moment)
                return false;
            }
            c.door = d.getUUID();
            p.sendSystemMessage(Component.translatable("msg.projectminecraft.ring.hunt").withStyle(ChatFormatting.DARK_AQUA));
        }
        if (c.t == 11 && c.door != null && level.getEntity(c.door) instanceof CorridorDoor d) {
            Rufo r = Ring.RUFO.get().create(level);
            if (r == null) return false;
            r.moveTo(d.getX(), d.getY(), d.getZ(), d.getYRot(), 0);
            r.hunt = true;
            r.saidIntro = true;                                                            // (her Corridor greeting doesn't fit out here: the hunt line does)
            r.setPersistenceRequired();
            level.addFreshEntity(r);
            r.entrance(p);
            c.rufo = r.getUUID();
            ProjectMinecraft.LOGGER.info("Ring: Rufo comes for {}", p.getName().getString());
        }
        if (c.t == 17 && c.rufo != null && level.getEntity(c.rufo) instanceof Rufo r) {
            r.swipe(p);
            Corridor.rufoSay(r, Critique.line(r.getRandom(), "rufo_hunt", 3), p.getDisplayName());
        }
        if (c.t == 60 && c.door != null && level.getEntity(c.door) instanceof CorridorDoor d) d.release();
        return c.t < 60;
    }

    /** A white door a few steps ahead of them (or to a side), facing them; null if there's no floor for it. */
    @Nullable
    static CorridorDoor door(ServerLevel level, ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
        look = look.normalize();
        float base = (float) Math.atan2(look.z, look.x);
        for (int i = 0; i < 12; i++) {
            float ang = base + (i % 2 == 0 ? 1 : -1) * (i / 2) * 0.5f;
            for (double dist = 4.5; dist >= 2.5; dist -= 1) {
                BlockPos at = BlockPos.containing(p.getX() + Math.cos(ang) * dist, Mth.floor(p.getY() + 0.3), p.getZ() + Math.sin(ang) * dist);
                for (int dy : new int[]{0, 1, -1}) {
                    BlockPos q = at.above(dy);
                    if (!Corridor.free(level, q) || !Corridor.free(level, q.above()) || !Corridor.free(level, q.above(2)) || Corridor.free(level, q.below()))
                        continue;
                    CorridorDoor door = Ring.CORRIDOR_DOOR.get().create(level);
                    if (door == null) return null;
                    double dx = p.getX() - (q.getX() + 0.5), dz = p.getZ() - (q.getZ() + 0.5);
                    door.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90, 0);
                    door.temporary = true;
                    door.setOpen(true);
                    level.addFreshEntity(door);
                    level.playSound(null, q, ModSounds.RING_DOOR_OPEN.get(), SoundSource.HOSTILE, 1.4f, 0.9f);
                    return door;
                }
            }
        }
        return null;
    }

    /** (ServerReset, tours: nothing pending carries into the next world.) */
    public static void reset() {
        PENDING.clear();
        COMING.clear();
    }
}
