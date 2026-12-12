package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the Middle has left on a player, to everyone who can see them: their chain's stages and their tattoos (bits). */
public record MiddleLookPayload(int entity, int chains, int tattoos) implements CustomPacketPayload {
    public static final Type<MiddleLookPayload> TYPE = new Type<>(ProjectMinecraft.id("middle_look"));
    public static final StreamCodec<ByteBuf, MiddleLookPayload> CODEC = new StreamCodec<>() {
        @Override
        public MiddleLookPayload decode(ByteBuf b) {
            return new MiddleLookPayload(ByteBufCodecs.VAR_INT.decode(b), b.readByte(), ByteBufCodecs.VAR_INT.decode(b));
        }

        @Override
        public void encode(ByteBuf b, MiddleLookPayload p) {
            ByteBufCodecs.VAR_INT.encode(b, p.entity);
            b.writeByte(p.chains);
            ByteBufCodecs.VAR_INT.encode(b, p.tattoos);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
