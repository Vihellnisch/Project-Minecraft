package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A work console as its screen shows it. {@code work}: 0 none, 1-3 the work you are doing, -2 someone else is working.
 * {@code mask}: which boxes went well. {@code result}: -1 none yet, 0 Bad, 1 Normal, 2 Good. {@code reform}: ticks until the
 * egg reforms him.
 */
public record ConsoleStatePayload(BlockPos pos, boolean open, String abno, int qliphoth, int works, int observation, byte state, byte work, int boxes,
                                  int successes, long mask, int cooldown, byte result, int lastPe, int pe, int reform, boolean confess) implements CustomPacketPayload {
    public static final Type<ConsoleStatePayload> TYPE = new Type<>(ProjectMinecraft.id("console_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConsoleStatePayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBlockPos(p.pos);
        buf.writeBoolean(p.open);
        buf.writeUtf(p.abno);
        buf.writeVarInt(p.qliphoth);
        buf.writeVarInt(p.works);
        buf.writeVarInt(p.observation);
        buf.writeByte(p.state);
        buf.writeByte(p.work);
        buf.writeVarInt(p.boxes);
        buf.writeVarInt(p.successes);
        buf.writeLong(p.mask);
        buf.writeVarInt(p.cooldown);
        buf.writeByte(p.result);
        buf.writeVarInt(p.lastPe);
        buf.writeVarInt(p.pe);
        buf.writeVarInt(p.reform);
        buf.writeBoolean(p.confess);
    }, buf -> new ConsoleStatePayload(buf.readBlockPos(), buf.readBoolean(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
            buf.readByte(), buf.readByte(), buf.readVarInt(), buf.readVarInt(), buf.readLong(), buf.readVarInt(), buf.readByte(), buf.readVarInt(),
            buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
