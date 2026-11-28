package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The Fell Bullet rifle's sights: {@link #HEART} the Fell Bullet strikes {@code entity} (the chained flame heart over it;
 * {@code extra} is who fired), {@link #MARK} {@code entity} is your Designated Target for {@code extra} ticks, {@link #SUMMON}
 * your Summon Targets was used ({@code extra}: ticks until it's ready again).
 */
public record FellGearFxPayload(byte kind, int entity, int extra) implements CustomPacketPayload {
    public static final byte HEART = 0, MARK = 1, SUMMON = 2;
    public static final Type<FellGearFxPayload> TYPE = new Type<>(ProjectMinecraft.id("fell_gear_fx"));
    public static final StreamCodec<ByteBuf, FellGearFxPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, FellGearFxPayload::kind, ByteBufCodecs.VAR_INT, FellGearFxPayload::entity, ByteBufCodecs.VAR_INT, FellGearFxPayload::extra,
            FellGearFxPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
