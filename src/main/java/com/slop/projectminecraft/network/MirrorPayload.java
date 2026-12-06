package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Faust's Mirror terminal, opened (or refreshed): whether this is the first visit (the PDA just handed over), the vision,
 * extracted and synced IDs, Wild Hunt Threads on them, whether they carry the Wild Hunt card, its tier and the uptie's cost,
 * the PE there is and a Thread run's cost. Kind VISION instead plays the Wild Hunt's mirror vision (the Erlking fallen);
 * CLOSE shuts the terminal (a Thread run begun).
 */
public record MirrorPayload(byte kind, boolean first, boolean vision, int extracted, int synced, int threads, boolean card,
                            int tier, int uptieCost, int pe, int runCost) implements CustomPacketPayload {
    public static final byte TERMINAL = 0, VISION = 1, CLOSE = 2;
    public static final Type<MirrorPayload> TYPE = new Type<>(ProjectMinecraft.id("mirror"));
    public static final StreamCodec<ByteBuf, MirrorPayload> CODEC = new StreamCodec<>() {
        @Override
        public MirrorPayload decode(ByteBuf b) {
            return new MirrorPayload(b.readByte(), b.readBoolean(), b.readBoolean(), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                    ByteBufCodecs.VAR_INT.decode(b), b.readBoolean(), b.readByte(), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                    ByteBufCodecs.VAR_INT.decode(b));
        }

        @Override
        public void encode(ByteBuf b, MirrorPayload p) {
            b.writeByte(p.kind);
            b.writeBoolean(p.first);
            b.writeBoolean(p.vision);
            ByteBufCodecs.VAR_INT.encode(b, p.extracted);
            ByteBufCodecs.VAR_INT.encode(b, p.synced);
            ByteBufCodecs.VAR_INT.encode(b, p.threads);
            b.writeBoolean(p.card);
            b.writeByte(p.tier);
            ByteBufCodecs.VAR_INT.encode(b, p.uptieCost);
            ByteBufCodecs.VAR_INT.encode(b, p.pe);
            ByteBufCodecs.VAR_INT.encode(b, p.runCost);
        }
    };

    public static MirrorPayload showVision() {
        return new MirrorPayload(VISION, false, true, 0, 0, 0, false, 1, 0, 0, 0);
    }

    public static MirrorPayload close() {
        return new MirrorPayload(CLOSE, false, false, 0, 0, 0, false, 1, 0, 0, 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
