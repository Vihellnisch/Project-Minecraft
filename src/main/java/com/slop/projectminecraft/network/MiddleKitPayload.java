package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The Middle Big Brother's kit, to clients: the move just begun (MiddleKit.S_*), Tattoo, Book stacks, tier; to the player themselves the cooldowns. */
public record MiddleKitPayload(int entity, byte skill, byte tattoo, byte book, byte tier, int cdBack, int cdCoupons, int cdExterm, int cdGuard)
        implements CustomPacketPayload {
    public static final Type<MiddleKitPayload> TYPE = new Type<>(ProjectMinecraft.id("middle_kit"));
    public static final StreamCodec<ByteBuf, MiddleKitPayload> CODEC = new StreamCodec<>() {
        @Override
        public MiddleKitPayload decode(ByteBuf b) {
            return new MiddleKitPayload(ByteBufCodecs.VAR_INT.decode(b), b.readByte(), b.readByte(), b.readByte(), b.readByte(),
                    ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b));
        }

        @Override
        public void encode(ByteBuf b, MiddleKitPayload p) {
            ByteBufCodecs.VAR_INT.encode(b, p.entity);
            b.writeByte(p.skill);
            b.writeByte(p.tattoo);
            b.writeByte(p.book);
            b.writeByte(p.tier);
            ByteBufCodecs.VAR_INT.encode(b, p.cdBack);
            ByteBufCodecs.VAR_INT.encode(b, p.cdCoupons);
            ByteBufCodecs.VAR_INT.encode(b, p.cdExterm);
            ByteBufCodecs.VAR_INT.encode(b, p.cdGuard);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
