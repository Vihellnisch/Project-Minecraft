package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** You've come down into (or left) the Blubbering Toad's cave whose centre is {@code centre}. */
public record ToadPayload(boolean inside, BlockPos centre) implements CustomPacketPayload {
    public static final Type<ToadPayload> TYPE = new Type<>(ProjectMinecraft.id("toad_cave"));
    public static final StreamCodec<ByteBuf, ToadPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, ToadPayload::inside, BlockPos.STREAM_CODEC, ToadPayload::centre, ToadPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
