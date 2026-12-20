package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The Thumb East Capo IIII's kit, to clients: the move just begun (ThumbKit.S_*), Tigermark and Savage rounds, tier, flags
 * (ThumbKit.F_*: the fedora burnt off, Overheated); to the player themselves the cooldowns.
 */
public record ThumbKitPayload(int entity, byte skill, byte rounds, byte savage, byte tier, byte flags, int cdTriple, int cdTangle, int cdFlurry, int cdGuard)
        implements CustomPacketPayload {
    public static final Type<ThumbKitPayload> TYPE = new Type<>(ProjectMinecraft.id("thumb_kit"));
    public static final StreamCodec<ByteBuf, ThumbKitPayload> CODEC = new StreamCodec<>() {
        @Override
        public ThumbKitPayload decode(ByteBuf b) {
            return new ThumbKitPayload(ByteBufCodecs.VAR_INT.decode(b), b.readByte(), b.readByte(), b.readByte(), b.readByte(), b.readByte(),
                    ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b));
        }

        @Override
        public void encode(ByteBuf b, ThumbKitPayload p) {
            ByteBufCodecs.VAR_INT.encode(b, p.entity);
            b.writeByte(p.skill);
            b.writeByte(p.rounds);
            b.writeByte(p.savage);
            b.writeByte(p.tier);
            b.writeByte(p.flags);
            ByteBufCodecs.VAR_INT.encode(b, p.cdTriple);
            ByteBufCodecs.VAR_INT.encode(b, p.cdTangle);
            ByteBufCodecs.VAR_INT.encode(b, p.cdFlurry);
            ByteBufCodecs.VAR_INT.encode(b, p.cdGuard);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
