package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The Index Messenger's paper slip, to whoever it's written to: which (IndexSlips.*), what's become of it, whom it marks (an entity; -1:
 * nobody), how long there is for it and how much of that is left, how much of it is done, and the boon that came of it (0: none).
 */
public record IndexSlipPayload(byte kind, byte state, int mark, int ticks, int left, byte count, byte boon) implements CustomPacketPayload {
    public static final byte NEW = 0, OBEYED = 1, FAILED = 2, GONE = 3, MORE = 4;
    public static final Type<IndexSlipPayload> TYPE = new Type<>(ProjectMinecraft.id("index_kit_slip"));
    public static final StreamCodec<ByteBuf, IndexSlipPayload> CODEC = new StreamCodec<>() {
        @Override
        public IndexSlipPayload decode(ByteBuf b) {
            return new IndexSlipPayload(b.readByte(), b.readByte(), b.readInt(), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), b.readByte(), b.readByte());
        }

        @Override
        public void encode(ByteBuf b, IndexSlipPayload p) {
            b.writeByte(p.kind);
            b.writeByte(p.state);
            b.writeInt(p.mark);
            ByteBufCodecs.VAR_INT.encode(b, p.ticks);
            ByteBufCodecs.VAR_INT.encode(b, p.left);
            b.writeByte(p.count);
            b.writeByte(p.boon);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
