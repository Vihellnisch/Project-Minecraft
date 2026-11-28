package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The Dark Flame level burning on an entity (0: out), so everyone sees the black fire on it. */
public record DarkFlamePayload(int entity, int level) implements CustomPacketPayload {
    public static final Type<DarkFlamePayload> TYPE = new Type<>(ProjectMinecraft.id("dark_flame"));
    public static final StreamCodec<ByteBuf, DarkFlamePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DarkFlamePayload::entity, ByteBufCodecs.VAR_INT, DarkFlamePayload::level, DarkFlamePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
