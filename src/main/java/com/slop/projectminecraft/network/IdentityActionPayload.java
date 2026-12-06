package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The client asks (Identity.A_*): transform into an ID (-1: yourself), extract or reprint a card, move the eyepatch (a, b). */
public record IdentityActionPayload(byte action, int a, int b) implements CustomPacketPayload {
    public static final Type<IdentityActionPayload> TYPE = new Type<>(ProjectMinecraft.id("identity_action"));
    public static final StreamCodec<ByteBuf, IdentityActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, IdentityActionPayload::action, ByteBufCodecs.INT, IdentityActionPayload::a, ByteBufCodecs.INT, IdentityActionPayload::b,
            IdentityActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
