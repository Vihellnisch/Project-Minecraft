package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The Ring Fauvist Docent's kit, to clients: the move just begun (RingKit.S_*), the tier; to the player themselves the cooldowns. */
public record RingKitPayload(int entity, byte skill, byte tier, int cdPrimary, int cdBrutal, int cdBurst, int cdGuard) implements CustomPacketPayload {
    public static final Type<RingKitPayload> TYPE = new Type<>(ProjectMinecraft.id("ring_kit"));
    public static final StreamCodec<ByteBuf, RingKitPayload> CODEC = new StreamCodec<>() {
        @Override
        public RingKitPayload decode(ByteBuf b) {
            return new RingKitPayload(ByteBufCodecs.VAR_INT.decode(b), b.readByte(), b.readByte(), ByteBufCodecs.VAR_INT.decode(b),
                    ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b));
        }

        @Override
        public void encode(ByteBuf b, RingKitPayload p) {
            ByteBufCodecs.VAR_INT.encode(b, p.entity);
            b.writeByte(p.skill);
            b.writeByte(p.tier);
            ByteBufCodecs.VAR_INT.encode(b, p.cdPrimary);
            ByteBufCodecs.VAR_INT.encode(b, p.cdBrutal);
            ByteBufCodecs.VAR_INT.encode(b, p.cdBurst);
            ByteBufCodecs.VAR_INT.encode(b, p.cdGuard);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
