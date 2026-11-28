package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The world's Enkephalin and the tanks' capacity (for the terminal and console screens). */
public record EnkephalinPayload(int pe, int capacity) implements CustomPacketPayload {
    public static final Type<EnkephalinPayload> TYPE = new Type<>(ProjectMinecraft.id("enkephalin"));
    public static final StreamCodec<ByteBuf, EnkephalinPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EnkephalinPayload::pe, ByteBufCodecs.VAR_INT, EnkephalinPayload::capacity, EnkephalinPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
