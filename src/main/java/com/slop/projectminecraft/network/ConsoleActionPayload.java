package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A button pressed on a work console's screen (see WorkConsoleBlockEntity's INSTINCT, INSIGHT, ...). */
public record ConsoleActionPayload(BlockPos pos, byte action) implements CustomPacketPayload {
    public static final Type<ConsoleActionPayload> TYPE = new Type<>(ProjectMinecraft.id("console_action"));
    public static final StreamCodec<ByteBuf, ConsoleActionPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ConsoleActionPayload::pos, ByteBufCodecs.BYTE, ConsoleActionPayload::action, ConsoleActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
