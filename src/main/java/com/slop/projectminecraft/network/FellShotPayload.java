package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** One of Der Fluchschütze's bullets, from his muzzle a to where it stopped b. {@code kind}: 0 a rifle round, 1 a pellet of the
 * spread, 2 Designated Target Fire, 3 Target Readjustment Fire, 4 See Through Defenses, 5 one of his soldiers bursting (at b). */
public record FellShotPayload(Vec3 a, Vec3 b, byte kind) implements CustomPacketPayload {
    public static final Type<FellShotPayload> TYPE = new Type<>(ProjectMinecraft.id("fell_shot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FellShotPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVec3(p.a);
        buf.writeVec3(p.b);
        buf.writeByte(p.kind);
    }, buf -> new FellShotPayload(buf.readVec3(), buf.readVec3(), buf.readByte()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
