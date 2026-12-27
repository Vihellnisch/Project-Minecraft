package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * I Carve the Path of a Lord's cutscene beginning (identity/CarveScene): who (the caster, their Adept and its kind, the one it's on),
 * where each stood, and how much room there is (the passes' size, how far out for a wide foe, how high the leap).
 */
public record CarvePayload(int caster, int adept, int target, byte kind, Vec3 p0, Vec3 v0, Vec3 a0, float size, float wide, float high) implements CustomPacketPayload {
    public static final Type<CarvePayload> TYPE = new Type<>(ProjectMinecraft.id("carve_scene"));
    public static final StreamCodec<FriendlyByteBuf, CarvePayload> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.caster);
                b.writeVarInt(p.adept);
                b.writeVarInt(p.target);
                b.writeByte(p.kind);
                b.writeVec3(p.p0);
                b.writeVec3(p.v0);
                b.writeVec3(p.a0);
                b.writeFloat(p.size);
                b.writeFloat(p.wide);
                b.writeFloat(p.high);
            },
            b -> new CarvePayload(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByte(), b.readVec3(), b.readVec3(), b.readVec3(), b.readFloat(), b.readFloat(), b.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
