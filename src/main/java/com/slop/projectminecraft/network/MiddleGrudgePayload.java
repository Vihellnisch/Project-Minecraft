package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The Middle's grudge against you, for the Book on your HUD: its level, whether Ricardo's settled with you, whether he's due tonight. */
public record MiddleGrudgePayload(int level, boolean settled, boolean pending) implements CustomPacketPayload {
    public static final Type<MiddleGrudgePayload> TYPE = new Type<>(ProjectMinecraft.id("middle_grudge"));
    public static final StreamCodec<ByteBuf, MiddleGrudgePayload> CODEC = new StreamCodec<>() {
        @Override
        public MiddleGrudgePayload decode(ByteBuf b) {
            int l = b.readByte(), f = b.readByte();
            return new MiddleGrudgePayload(l, (f & 1) != 0, (f & 2) != 0);
        }

        @Override
        public void encode(ByteBuf b, MiddleGrudgePayload p) {
            b.writeByte(p.level);
            b.writeByte((p.settled ? 1 : 0) | (p.pending ? 2 : 0));
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
