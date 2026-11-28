package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** The gifts a player wears, slot by slot (item ids, "" for an empty slot): for the inventory's gift slots and for drawing them on the player. */
public record GiftsPayload(int entity, List<String> gifts) implements CustomPacketPayload {
    public static final Type<GiftsPayload> TYPE = new Type<>(ProjectMinecraft.id("gift_slots"));
    public static final StreamCodec<ByteBuf, GiftsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GiftsPayload::entity, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), GiftsPayload::gifts, GiftsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
