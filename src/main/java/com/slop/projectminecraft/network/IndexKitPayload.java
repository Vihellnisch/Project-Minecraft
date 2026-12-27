package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The Index Messenger's kit, to clients: the move just begun (IndexKit.S_*), the tier, which chains are off the sword and how long it's
 * still open, and their Grace; to the player themselves the cooldowns (the Will of the City, Baleful Brand, Blind Faith) and what's left of the shield, and Karma.
 */
public record IndexKitPayload(int entity, byte skill, byte tier, byte kinds, int open, int cdWill, int cdBrand, int cdGuard, float shield, byte grace, byte karma) implements CustomPacketPayload {
    public static final Type<IndexKitPayload> TYPE = new Type<>(ProjectMinecraft.id("index_kit"));
    public static final StreamCodec<ByteBuf, IndexKitPayload> CODEC = new StreamCodec<>() {
        @Override
        public IndexKitPayload decode(ByteBuf b) {
            return new IndexKitPayload(ByteBufCodecs.VAR_INT.decode(b), b.readByte(), b.readByte(), b.readByte(), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                    ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), b.readFloat(), b.readByte(), b.readByte());
        }

        @Override
        public void encode(ByteBuf b, IndexKitPayload p) {
            ByteBufCodecs.VAR_INT.encode(b, p.entity);
            b.writeByte(p.skill);
            b.writeByte(p.tier);
            b.writeByte(p.kinds);
            ByteBufCodecs.VAR_INT.encode(b, p.open);
            ByteBufCodecs.VAR_INT.encode(b, p.cdWill);
            ByteBufCodecs.VAR_INT.encode(b, p.cdBrand);
            ByteBufCodecs.VAR_INT.encode(b, p.cdGuard);
            b.writeFloat(p.shield);
            b.writeByte(p.grace);
            b.writeByte(p.karma);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
