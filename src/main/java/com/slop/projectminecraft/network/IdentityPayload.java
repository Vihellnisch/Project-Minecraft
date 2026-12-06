package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A player's Identity, to clients: who they wear and where their eyepatch sits (everyone who can see them), and to the
 * player themselves their PDA, vision, extracted and synced IDs and the switch cooldown left.
 */
public record IdentityPayload(int entity, int active, int patchX, int patchY, boolean pda, boolean vision, int extracted, int synced, int cooldown, boolean slotted)
        implements CustomPacketPayload {
    public static final Type<IdentityPayload> TYPE = new Type<>(ProjectMinecraft.id("identity"));
    public static final StreamCodec<ByteBuf, IdentityPayload> CODEC = new StreamCodec<>() {
        @Override
        public IdentityPayload decode(ByteBuf b) {
            return new IdentityPayload(ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b) - 1, b.readByte(), b.readByte(), b.readBoolean(),
                    b.readBoolean(), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), b.readBoolean());
        }

        @Override
        public void encode(ByteBuf b, IdentityPayload p) {
            ByteBufCodecs.VAR_INT.encode(b, p.entity);
            ByteBufCodecs.VAR_INT.encode(b, p.active + 1);
            b.writeByte(p.patchX);
            b.writeByte(p.patchY);
            b.writeBoolean(p.pda);
            b.writeBoolean(p.vision);
            ByteBufCodecs.VAR_INT.encode(b, p.extracted);
            ByteBufCodecs.VAR_INT.encode(b, p.synced);
            ByteBufCodecs.VAR_INT.encode(b, p.cooldown);
            b.writeBoolean(p.slotted);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
