package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** From the hatch's screen: Load recipe {@code recipe} ({@link #LOAD}), or Cancel what's loaded ({@link #CANCEL}). */
public record ExtractorActionPayload(BlockPos pos, byte action, String recipe) implements CustomPacketPayload {
    public static final byte LOAD = 0, CANCEL = 1;
    public static final Type<ExtractorActionPayload> TYPE = new Type<>(ProjectMinecraft.id("extractor_action"));
    public static final StreamCodec<ByteBuf, ExtractorActionPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ExtractorActionPayload::pos, ByteBufCodecs.BYTE, ExtractorActionPayload::action,
            ByteBufCodecs.STRING_UTF8, ExtractorActionPayload::recipe, ExtractorActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
