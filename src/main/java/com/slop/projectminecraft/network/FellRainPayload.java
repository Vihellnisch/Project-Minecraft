package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * One of Der Fluchschütze's raining circles (over someone too far from a soldier he burst): where it hangs, the ground under
 * it, and its phase (0 following them, 1 stopped, a warning, 2 raining, 3 gone).
 */
public record FellRainPayload(int id, Vec3 pos, float ground, byte phase) implements CustomPacketPayload {
    public static final Type<FellRainPayload> TYPE = new Type<>(ProjectMinecraft.id("fell_rain"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FellRainPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.id);
        buf.writeVec3(p.pos);
        buf.writeFloat(p.ground);
        buf.writeByte(p.phase);
    }, buf -> new FellRainPayload(buf.readVarInt(), buf.readVec3(), buf.readFloat(), buf.readByte()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
