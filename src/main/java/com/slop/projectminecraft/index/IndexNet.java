package com.slop.projectminecraft.index;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The Index's packets: a slip held up to be read (to the client), and one torn up (to the server). */
public final class IndexNet {
    private IndexNet() {}

    /** (Set by the client: opens the slip.) */
    public static Consumer<OpenSlip> openSlip;

    public record OpenSlip(long id, String text, String limit, int state, boolean forged) implements CustomPacketPayload {
        public static final Type<OpenSlip> TYPE = new Type<>(ProjectMinecraft.id("index_slip"));
        public static final StreamCodec<ByteBuf, OpenSlip> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, OpenSlip::id, ByteBufCodecs.STRING_UTF8, OpenSlip::text, ByteBufCodecs.STRING_UTF8,
                OpenSlip::limit, ByteBufCodecs.VAR_INT, OpenSlip::state, ByteBufCodecs.BOOL, OpenSlip::forged, OpenSlip::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Tear(long id) implements CustomPacketPayload {
        public static final Type<Tear> TYPE = new Type<>(ProjectMinecraft.id("index_tear"));
        public static final StreamCodec<ByteBuf, Tear> CODEC = ByteBufCodecs.VAR_LONG.map(Tear::new, Tear::id);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** (Set by the client: shows an order of Yan's; offers a pick of slips.) */
    public static Consumer<Order> showOrder;
    public static Consumer<Offer> openOffer;

    /** One of Yan's mid-fight Prescripts: which, how many ticks, and what's become of it. */
    public record Order(int kind, int ticks, int state) implements CustomPacketPayload {
        public static final int NEW = 0, OBEYED = 1, FAILED = 2, GONE = 3;
        public static final Type<Order> TYPE = new Type<>(ProjectMinecraft.id("index_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Order::kind, ByteBufCodecs.VAR_INT, Order::ticks, ByteBufCodecs.VAR_INT, Order::state, Order::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Offer(java.util.List<String> texts, java.util.List<String> limits, boolean forged) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = new Type<>(ProjectMinecraft.id("index_offer"));
        public static final StreamCodec<ByteBuf, Offer> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Offer::texts, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),
                Offer::limits, ByteBufCodecs.BOOL, Offer::forged, Offer::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Pick(int which) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(ProjectMinecraft.id("index_pick"));
        public static final StreamCodec<ByteBuf, Pick> CODEC = ByteBufCodecs.VAR_INT.map(Pick::new, Pick::which);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** (Set by the client: the tab at the edge of the screen.) */
    public static Consumer<Track> showTrack;

    /**
     * How the open Prescript stands: each step in the slip's words, which they're on and how much of it is done ({@code goal}: 0 if it's
     * done all at once), ticks left of how many, what the margin lets on, and whether the step they're on
     * has been written over in plain words ({@link PrescriptHints}).
     */
    public record Track(int state, List<String> steps, int at, int have, int goal, int unit, int left, int limit, String ban, List<String> hints, boolean plainly) implements CustomPacketPayload {
        public static final int OPEN = 0, OBEYED = 1, FAILED = 2, GONE = 3;
        public static final int TIMES = 0, SECONDS = 1, BLOCKS = 2;
        public static final Type<Track> TYPE = new Type<>(ProjectMinecraft.id("index_track"));
        private static final StreamCodec<ByteBuf, List<String>> LINES = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());
        public static final StreamCodec<ByteBuf, Track> CODEC = StreamCodec.of((b, t) -> {
            for (int i : new int[]{t.state, t.at, t.have, t.goal, t.unit, t.left, t.limit}) ByteBufCodecs.VAR_INT.encode(b, i);
            LINES.encode(b, t.steps);
            ByteBufCodecs.STRING_UTF8.encode(b, t.ban);
            LINES.encode(b, t.hints);
            b.writeBoolean(t.plainly);
        }, b -> {
            int[] n = new int[7];
            for (int i = 0; i < 7; i++) n[i] = ByteBufCodecs.VAR_INT.decode(b);
            List<String> steps = LINES.decode(b);
            String ban = ByteBufCodecs.STRING_UTF8.decode(b);
            return new Track(n[0], steps, n[1], n[2], n[3], n[4], n[5], n[6], ban, LINES.decode(b), b.readBoolean());
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToClient(OpenSlip.TYPE, OpenSlip.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (openSlip != null) openSlip.accept(p);
        }));
        r.playToClient(Order.TYPE, Order.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (showOrder != null) showOrder.accept(p);
        }));
        r.playToClient(Track.TYPE, Track.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (showTrack != null) showTrack.accept(p);
        }));
        r.playToClient(Offer.TYPE, Offer.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (openOffer != null) openOffer.accept(p);
        }));
        r.playToServer(Pick.TYPE, Pick.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) Choices.pick(sp, p.which());
        }));
        r.playToServer(Tear.TYPE, Tear.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) Members.tear(sp, p.id());
        }));
    }
}
