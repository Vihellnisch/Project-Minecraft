package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The Lord of Hongyuan's kit, to clients: the move just begun (PinkyKit.S_*), the tier; to the player themselves the cooldowns
 * (the Cleaver, the command, the guard, Tarnished Blood), their Poise (potency, count), Bolus Contamination and which
 * Adept answers next.
 */
public record PinkyKitPayload(int entity, byte skill, byte tier, int cdCleaver, int cdCommand, int cdGuard, int cdBlood, byte poise, byte poiseCount,
                              byte contamination, boolean hot, byte next) implements CustomPacketPayload {
    public static final Type<PinkyKitPayload> TYPE = new Type<>(ProjectMinecraft.id("pinky_kit"));
    public static final StreamCodec<ByteBuf, PinkyKitPayload> CODEC = new StreamCodec<>() {
        @Override
        public PinkyKitPayload decode(ByteBuf b) {
            return new PinkyKitPayload(ByteBufCodecs.VAR_INT.decode(b), b.readByte(), b.readByte(), ByteBufCodecs.VAR_INT.decode(b),
                    ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), b.readByte(), b.readByte(),
                    b.readByte(), b.readBoolean(), b.readByte());
        }

        @Override
        public void encode(ByteBuf b, PinkyKitPayload p) {
            ByteBufCodecs.VAR_INT.encode(b, p.entity);
            b.writeByte(p.skill);
            b.writeByte(p.tier);
            ByteBufCodecs.VAR_INT.encode(b, p.cdCleaver);
            ByteBufCodecs.VAR_INT.encode(b, p.cdCommand);
            ByteBufCodecs.VAR_INT.encode(b, p.cdGuard);
            ByteBufCodecs.VAR_INT.encode(b, p.cdBlood);
            b.writeByte(p.poise);
            b.writeByte(p.poiseCount);
            b.writeByte(p.contamination);
            b.writeBoolean(p.hot);
            b.writeByte(p.next);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
