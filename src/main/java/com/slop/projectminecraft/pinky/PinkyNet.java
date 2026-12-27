package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The Pinky's packets: the teacher's questions (to the client: open the screen), and what they answered (to the server). */
public final class PinkyNet {
    private PinkyNet() {}

    /** (Set by the client: opens the Question screen.) */
    public static Consumer<Ask> openQuestion;

    /** He asks: the scholar's entity id, and how many times they've spoken with him before. */
    public record Ask(int entity, int visits) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(ProjectMinecraft.id("pinky_ask"));
        public static final StreamCodec<ByteBuf, Ask> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Ask::entity, ByteBufCodecs.VAR_INT, Ask::visits, Ask::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Their answers (a digit a round: 0 wisdom, 1 courage, 2 humanity; empty if he didn't ask) and how it ended: {@link #WALKED} off
     * partway, {@link #LEFT} at the end, or {@link #CHALLENGED} him.
     */
    public record Answer(int entity, String answers, int choice) implements CustomPacketPayload {
        public static final int WALKED = 0, LEFT = 1, CHALLENGED = 2;
        public static final Type<Answer> TYPE = new Type<>(ProjectMinecraft.id("pinky_answer"));
        public static final StreamCodec<ByteBuf, Answer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Answer::entity,
                ByteBufCodecs.stringUtf8(8), Answer::answers, ByteBufCodecs.VAR_INT, Answer::choice, Answer::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    static void ask(ServerPlayer sp, JiaQiuScholar s) {
        PacketDistributor.sendToPlayer(sp, new Ask(s.getId(), PinkyData.visits(sp)));
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToClient(Ask.TYPE, Ask.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (openQuestion != null) openQuestion.accept(p);
        }));
        r.playToServer(Answer.TYPE, Answer.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp) || !(sp.level().getEntity(p.entity()) instanceof JiaQiuScholar s)) return;
            if (s.revealed() || sp.distanceTo(s) > 12 || !PinkyData.noticed(sp) || !p.answers().chars().allMatch(c -> c >= '0' && c <= '2')) return;
            s.answered(sp, p.answers(), p.choice());
        }));
    }
}
