package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Whether this entity wears the Wild Hunt's ghost look (mob effects on mobs aren't synced, so the clients are told). */
public record GhostPayload(int entity, boolean on) implements CustomPacketPayload {
    public static final Type<GhostPayload> TYPE = new Type<>(ProjectMinecraft.id("wild_hunt_ghost"));
    public static final StreamCodec<ByteBuf, GhostPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GhostPayload::entity, ByteBufCodecs.BOOL, GhostPayload::on, GhostPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
