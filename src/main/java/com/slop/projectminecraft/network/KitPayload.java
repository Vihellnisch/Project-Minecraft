package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A Wild Hunt Identity's kit, to clients: which skill they've just begun (WildHuntKit.S_*, for the animation), their Coffin,
 * their tier, where Requiem's coffin comes down (and whether the one it's for is too big for it); and to the player
 * themselves the cooldowns left (ticks: Memorial Procession, Requiem, Dullahan).
 */
public record KitPayload(int entity, byte skill, int coffin, int tier, int cdProcession, int cdRequiem, int cdMount, float tx, float ty, float tz, boolean big)
        implements CustomPacketPayload {
    public static final Type<KitPayload> TYPE = new Type<>(ProjectMinecraft.id("identity_kit"));
    public static final StreamCodec<ByteBuf, KitPayload> CODEC = new StreamCodec<>() {
        @Override
        public KitPayload decode(ByteBuf b) {
            return new KitPayload(ByteBufCodecs.VAR_INT.decode(b), b.readByte(), b.readByte(), b.readByte(), ByteBufCodecs.VAR_INT.decode(b),
                    ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), b.readFloat(), b.readFloat(), b.readFloat(), b.readBoolean());
        }

        @Override
        public void encode(ByteBuf b, KitPayload p) {
            ByteBufCodecs.VAR_INT.encode(b, p.entity);
            b.writeByte(p.skill);
            b.writeByte(p.coffin);
            b.writeByte(p.tier);
            ByteBufCodecs.VAR_INT.encode(b, p.cdProcession);
            ByteBufCodecs.VAR_INT.encode(b, p.cdRequiem);
            ByteBufCodecs.VAR_INT.encode(b, p.cdMount);
            b.writeFloat(p.tx);
            b.writeFloat(p.ty);
            b.writeFloat(p.tz);
            b.writeBoolean(p.big);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
