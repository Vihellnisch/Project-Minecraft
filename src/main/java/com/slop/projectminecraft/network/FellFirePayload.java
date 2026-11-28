package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A left-click while aimed down the Fell Bullet rifle's sights: the shot, or ({@code fell}, sneaking) the Fell Bullet. */
public record FellFirePayload(boolean fell) implements CustomPacketPayload {
    public static final Type<FellFirePayload> TYPE = new Type<>(ProjectMinecraft.id("fell_fire"));
    public static final StreamCodec<ByteBuf, FellFirePayload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, FellFirePayload::fell, FellFirePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
