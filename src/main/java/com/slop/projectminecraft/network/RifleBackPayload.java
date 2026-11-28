package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Whether this player carries Magic Bullet slung on their back (on the hotbar, not in hand), so everyone sees it there. */
public record RifleBackPayload(int entity, boolean slung) implements CustomPacketPayload {
    public static final Type<RifleBackPayload> TYPE = new Type<>(ProjectMinecraft.id("rifle_back"));
    public static final StreamCodec<ByteBuf, RifleBackPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RifleBackPayload::entity, ByteBufCodecs.BOOL, RifleBackPayload::slung, RifleBackPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
