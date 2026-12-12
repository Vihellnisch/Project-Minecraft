package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Faust's Mirror terminal, opened (or refreshed): whether this is the first visit (the PDA just handed over), which worlds'
 * visions they've seen, extracted and synced IDs (bits), and by ID: Threads on them, whether they carry its card (bits), its
 * tier and the next uptie's cost; the PE there is and a Thread run's cost. Kind VISION instead plays the Wild Hunt's mirror vision (the Erlking fallen);
 * CLOSE shuts the terminal (a Thread run begun).
 */
public record MirrorPayload(byte kind, boolean first, int visions, int extracted, int synced, int[] threads, int cards,
                            int[] tier, int[] uptieCost, int pe, int runCost) implements CustomPacketPayload {
    static final int[] NONE = new int[0];

    static int[] readInts(ByteBuf b) {
        int[] a = new int[b.readByte()];
        for (int i = 0; i < a.length; i++) a[i] = ByteBufCodecs.VAR_INT.decode(b);
        return a;
    }

    static void writeInts(ByteBuf b, int[] a) {
        b.writeByte(a.length);
        for (int v : a) ByteBufCodecs.VAR_INT.encode(b, v);
    }

    public static final byte TERMINAL = 0, VISION = 1, CLOSE = 2;
    public static final Type<MirrorPayload> TYPE = new Type<>(ProjectMinecraft.id("mirror"));
    public static final StreamCodec<ByteBuf, MirrorPayload> CODEC = new StreamCodec<>() {
        @Override
        public MirrorPayload decode(ByteBuf b) {
            return new MirrorPayload(b.readByte(), b.readBoolean(), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                    readInts(b), ByteBufCodecs.VAR_INT.decode(b), readInts(b), readInts(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b));
        }

        @Override
        public void encode(ByteBuf b, MirrorPayload p) {
            b.writeByte(p.kind);
            b.writeBoolean(p.first);
            ByteBufCodecs.VAR_INT.encode(b, p.visions);
            ByteBufCodecs.VAR_INT.encode(b, p.extracted);
            ByteBufCodecs.VAR_INT.encode(b, p.synced);
            writeInts(b, p.threads);
            ByteBufCodecs.VAR_INT.encode(b, p.cards);
            writeInts(b, p.tier);
            writeInts(b, p.uptieCost);
            ByteBufCodecs.VAR_INT.encode(b, p.pe);
            ByteBufCodecs.VAR_INT.encode(b, p.runCost);
        }
    };

    public static MirrorPayload showVision() {
        return showVision(0);
    }

    /** The vision of world {@code id} (its bit in visions). */
    public static MirrorPayload showVision(int id) {
        return new MirrorPayload(VISION, false, 1 << id, 0, 0, NONE, 0, NONE, NONE, 0, 0);
    }

    public static MirrorPayload close() {
        return new MirrorPayload(CLOSE, false, 0, 0, 0, NONE, 0, NONE, NONE, 0, 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
