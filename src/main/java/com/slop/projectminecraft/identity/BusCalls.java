package com.slop.projectminecraft.identity;

import com.slop.projectminecraft.boss.LimbusBus;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Limbus Company bus card: Mephistopheles pulls up beside whoever used it (outdoors), door open to them, and waits:
 * right-click it for Faust's Mirror terminal. It leaves when they walk away or after two minutes. One bus a player.
 */
public final class BusCalls {
    private BusCalls() {}

    static final int ARRIVE = 50, OPEN = 54, WAIT = 2400, LEAVE_AFTER = 24, GONE = 34;
    /** How long the card rests after a call (ticks). */
    public static final int CARD_COOLDOWN = 6000;

    static final class Call {
        final ServerLevel level;
        final LimbusBus bus;
        final Vec3 stop, lane;
        int t, leaving = -1;

        Call(ServerLevel level, LimbusBus bus, Vec3 stop, Vec3 lane) {
            this.level = level;
            this.bus = bus;
            this.stop = stop;
            this.lane = lane;
        }
    }

    static final Map<UUID, Call> CALLS = new HashMap<>();
    /** (Debug command: the terminal works for them anywhere, no bus, until the server stops.) */
    static final java.util.Set<UUID> ANYWHERE = new java.util.HashSet<>();

    public static void clearStatics() {
        CALLS.clear();
        ANYWHERE.clear();
    }

    /** The card used: true if the bus is on its way. */
    public static boolean call(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (CALLS.containsKey(p.getUUID())) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.bus.already").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (!level.canSeeSky(p.blockPosition().above())) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.bus.outdoors").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        // across in front of them, from their left, its door (the left flank) to them
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 lane = new Vec3(-f.z, 0, f.x);
        Vec3 stop = p.position().add(f.scale(3.7));
        LimbusBus bus = ModEntities.LIMBUS_BUS.get().create(level);
        if (bus == null) return false;
        Vec3 from = stop.subtract(lane.scale(46));
        bus.moveTo(from.x, stop.y, from.z, (float) Math.toDegrees(Math.atan2(-lane.x, lane.z)), 0);
        bus.setOwner(p.getUUID());
        level.addFreshEntity(bus);
        CALLS.put(p.getUUID(), new Call(level, bus, stop, lane));
        level.playSound(null, stop.x - lane.x * 30, stop.y + 1, stop.z - lane.z * 30, ModSounds.BUS_HORN.get(), SoundSource.NEUTRAL, 4.0f, 1.0f);
        return true;
    }

    /** (Tours: what their call is doing.) */
    public static String debug(ServerPlayer p) {
        Call c = CALLS.get(p.getUUID());
        return c == null ? "no call" : "t " + c.t + " leaving " + c.leaving + " dist " + String.format("%.1f", p.distanceTo(c.bus)) + " removed " + c.bus.isRemoved();
    }

    /** At their bus, with its door open (the terminal's actions need it). */
    public static boolean atBus(ServerPlayer p) {
        if (ANYWHERE.contains(p.getUUID())) return true;
        Call c = CALLS.get(p.getUUID());
        return c != null && c.leaving < 0 && c.t >= OPEN && p.level() == c.level && !c.bus.isRemoved() && p.distanceTo(c.bus) < 9;
    }

    /** The bus right-clicked: its caller gets the terminal (anyone else a word from Faust). */
    public static void interact(LimbusBus bus, ServerPlayer p) {
        Call c = CALLS.get(p.getUUID());
        if (c == null || c.bus != bus || c.t < OPEN || c.leaving >= 0) {
            p.displayClientMessage(Component.translatable("message.projectminecraft.bus.not_yours").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Identity.openTerminal(p);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        for (Iterator<Map.Entry<UUID, Call>> it = CALLS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Call> e = it.next();
            Call c = e.getValue();
            ServerPlayer p = c.level.getServer().getPlayerList().getPlayer(e.getKey());
            if (c.bus.isRemoved()) {
                it.remove();
                continue;
            }
            c.t++;
            // off when they walk away, leave the world, or after two minutes
            if (c.leaving < 0 && c.t > OPEN && (p == null || p.level() != c.level || p.distanceTo(c.bus) > LEAVE_AFTER || c.t > OPEN + WAIT)) {
                c.leaving = 0;
                if (p != null) Identity.sendTerminalClosed(p);
            }
            drive(c);
            if (c.leaving >= 0 && ++c.leaving > GONE) {
                c.bus.discard();
                it.remove();
            }
        }
    }

    static void drive(Call c) {
        Vec3 at;
        if (c.leaving >= 0) {
            float k = c.leaving / 20f;
            at = c.stop.add(c.lane.scale(k * k * 6));
            if (c.leaving < 6) c.bus.setDoor(1 - c.leaving / 5f);
            if (c.leaving == 0) c.level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_DOOR_CLOSE, SoundSource.NEUTRAL, 1.2f, 0.7f);
            if (c.leaving == 6) c.level.playSound(null, at.x, at.y, at.z, ModSounds.BUS_ENGINE.get(), SoundSource.NEUTRAL, 3.0f, 1.0f);
            if (c.leaving > 10) c.bus.setFade((c.leaving - 10) / (float) (GONE - 10));
        } else if (c.t <= ARRIVE) {
            float k = Mth.clamp(c.t / (float) ARRIVE, 0, 1);
            float e = 1 - (1 - k) * (1 - k) * (1 - k);
            at = c.stop.subtract(c.lane.scale(46 * (1 - e)));
            if (c.t > ARRIVE - 12 && c.t % 2 == 0) c.level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.2, at.z, 6, 1.4, 0.1, 1.4, 0.04);
            if (c.t == ARRIVE - 8) c.level.playSound(null, at.x, at.y, at.z, SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, 1.5f, 0.6f);
        } else {
            at = c.stop;
            if (c.t >= OPEN && c.t < OPEN + 6) c.bus.setDoor((c.t - OPEN) / 5f);
            if (c.t == OPEN) c.level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_DOOR_OPEN, SoundSource.NEUTRAL, 1.2f, 0.7f);
        }
        c.bus.setPos(at.x, at.y, at.z);
    }
}
