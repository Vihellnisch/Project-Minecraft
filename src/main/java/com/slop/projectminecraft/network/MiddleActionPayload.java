package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The Middle's screens, to the server: ink a tattoo (arg = node), erase a name from the Book in your hand (arg = its index), write
 * one in (text). Checked again on the server.
 */
public record MiddleActionPayload(int action, int arg, String text) implements CustomPacketPayload {
    public static final int TATTOO = 0, ERASE = 1, WRITE = 2;
    public static final Type<MiddleActionPayload> TYPE = new Type<>(ProjectMinecraft.id("middle_action"));
    public static final StreamCodec<ByteBuf, MiddleActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MiddleActionPayload::action, ByteBufCodecs.VAR_INT, MiddleActionPayload::arg,
            ByteBufCodecs.stringUtf8(32), MiddleActionPayload::text, MiddleActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
