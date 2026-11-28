package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Whether this player wears the Darkflame Pipe (so everyone sees it, and the smoke). */
public record PipePayload(int entity, boolean worn) implements CustomPacketPayload {
    public static final Type<PipePayload> TYPE = new Type<>(ProjectMinecraft.id("pipe"));
    public static final StreamCodec<ByteBuf, PipePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PipePayload::entity, ByteBufCodecs.BOOL, PipePayload::worn, PipePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
