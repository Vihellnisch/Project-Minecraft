package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A name card across the screen (an abnormality's title, or his bullet's name as it comes). */
public record AbnoBannerPayload(String title, String sub, int color) implements CustomPacketPayload {
    public static final Type<AbnoBannerPayload> TYPE = new Type<>(ProjectMinecraft.id("abno_banner"));
    public static final StreamCodec<ByteBuf, AbnoBannerPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, AbnoBannerPayload::title, ByteBufCodecs.STRING_UTF8, AbnoBannerPayload::sub, ByteBufCodecs.INT, AbnoBannerPayload::color, AbnoBannerPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
