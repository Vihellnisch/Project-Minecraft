package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** You've walked into (or out of) a Smoke War Front; {@code glowYaw} is the horizon its fire burns on (degrees). */
public record WarzonePayload(boolean inside, float glowYaw) implements CustomPacketPayload {
    public static final Type<WarzonePayload> TYPE = new Type<>(ProjectMinecraft.id("warzone"));
    public static final StreamCodec<ByteBuf, WarzonePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, WarzonePayload::inside, ByteBufCodecs.FLOAT, WarzonePayload::glowYaw, WarzonePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
