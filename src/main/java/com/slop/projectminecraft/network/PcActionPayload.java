package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A click on the facility PC's screen ({@link com.slop.projectminecraft.ruins.Facility#BUY} upgrade {@code arg}, RECALL, REFRESH). */
public record PcActionPayload(BlockPos pos, byte action, int arg) implements CustomPacketPayload {
    public static final Type<PcActionPayload> TYPE = new Type<>(ProjectMinecraft.id("pc_action"));
    public static final StreamCodec<ByteBuf, PcActionPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PcActionPayload::pos, ByteBufCodecs.BYTE, PcActionPayload::action, ByteBufCodecs.VAR_INT, PcActionPayload::arg, PcActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
