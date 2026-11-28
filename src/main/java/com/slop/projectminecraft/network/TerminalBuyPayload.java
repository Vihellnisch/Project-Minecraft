package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Extract row {@code index} (ExtractionRecipes.terminal()) at the terminal. */
public record TerminalBuyPayload(BlockPos pos, int index) implements CustomPacketPayload {
    public static final Type<TerminalBuyPayload> TYPE = new Type<>(ProjectMinecraft.id("terminal_buy"));
    public static final StreamCodec<ByteBuf, TerminalBuyPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TerminalBuyPayload::pos, ByteBufCodecs.VAR_INT, TerminalBuyPayload::index, TerminalBuyPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
