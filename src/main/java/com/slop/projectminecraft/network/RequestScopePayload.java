package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A Request begins: look through his scope and name the target (the console, and what it will cost). */
public record RequestScopePayload(BlockPos console, int cost) implements CustomPacketPayload {
    public static final Type<RequestScopePayload> TYPE = new Type<>(ProjectMinecraft.id("request_scope"));
    public static final StreamCodec<ByteBuf, RequestScopePayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RequestScopePayload::console, ByteBufCodecs.VAR_INT, RequestScopePayload::cost, RequestScopePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
