package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** You've come onto (or left) a Siltcurrent Reef whose centre is {@code centre}; {@code flood}: its arena is flooded. */
public record SiltPayload(boolean inside, BlockPos centre, boolean flood) implements CustomPacketPayload {
    public static final Type<SiltPayload> TYPE = new Type<>(ProjectMinecraft.id("silt_reef"));
    public static final StreamCodec<ByteBuf, SiltPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SiltPayload::inside, BlockPos.STREAM_CODEC, SiltPayload::centre, ByteBufCodecs.BOOL, SiltPayload::flood, SiltPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
