package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The Ring's packets, to the server: a canvas's new paint (and signing it), and turning the brush's colour. */
public final class RingNet {
    private RingNet() {}

    /** The whole canvas as the painter left it; sign = sign it with this title too. */
    public record Paint(BlockPos pos, int[] px, boolean sign, String title) implements CustomPacketPayload {
        public static final Type<Paint> TYPE = new Type<>(ProjectMinecraft.id("ring_paint"));
        static final StreamCodec<ByteBuf, int[]> PIXELS = StreamCodec.of((buf, a) -> {
            for (int i = 0; i < Grading.PIXELS; i++) buf.writeMedium(a[i] & 0xFFFFFF);
        }, buf -> {
            int[] a = new int[Grading.PIXELS];
            for (int i = 0; i < Grading.PIXELS; i++) a[i] = buf.readUnsignedMedium();
            return a;
        });
        public static final StreamCodec<ByteBuf, Paint> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Paint::pos, PIXELS, Paint::px,
                ByteBufCodecs.BOOL, Paint::sign, ByteBufCodecs.stringUtf8(40), Paint::title, Paint::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Sneak-scroll with the brush: the next (dir > 0) or previous blood. */
    public record Select(int dir) implements CustomPacketPayload {
        public static final Type<Select> TYPE = new Type<>(ProjectMinecraft.id("ring_brush_select"));
        public static final StreamCodec<ByteBuf, Select> CODEC = ByteBufCodecs.VAR_INT.map(Select::new, Select::dir);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Paint.TYPE, Paint.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || !sp.level().isLoaded(p.pos())
                    || sp.distanceToSqr(p.pos().getCenter()) > 64 || Corridor.inCorridor(sp.level()) || !sp.level().mayInteract(sp, p.pos())
                    || !(sp.level().getBlockEntity(p.pos()) instanceof CanvasBlockEntity be)) return;
            be.paint(sp, p.px());
            if (p.sign()) be.sign(sp, p.title());
        }));
        r.playToServer(Select.TYPE, Select.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) Blood.select(sp, p.dir());
        }));
    }
}
