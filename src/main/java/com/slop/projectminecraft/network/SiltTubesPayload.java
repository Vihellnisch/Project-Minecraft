package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Fluorescent tubes on entity {@code entity} (Blind Obsession's resonance): {@link #GONE}, {@link #GROWING} or {@link #BROKEN}. */
public record SiltTubesPayload(int entity, byte state) implements CustomPacketPayload {
    public static final byte GONE = 0, GROWING = 1, BROKEN = 2;
    public static final Type<SiltTubesPayload> TYPE = new Type<>(ProjectMinecraft.id("silt_tubes"));
    public static final StreamCodec<ByteBuf, SiltTubesPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SiltTubesPayload::entity, ByteBufCodecs.BYTE, SiltTubesPayload::state, SiltTubesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
