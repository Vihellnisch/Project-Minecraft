package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Der Freischütz's shot from a to b: circles open over {@code warm} ticks, then the bullet flies the line in {@code fly} ticks. */
public record MagicShotPayload(Vec3 a, Vec3 b, int warm, int fly, int circles, float scale) implements CustomPacketPayload {
    public MagicShotPayload(Vec3 a, Vec3 b, int warm, int fly, int circles) {
        this(a, b, warm, fly, circles, 1f);
    }

    public static final Type<MagicShotPayload> TYPE = new Type<>(ProjectMinecraft.id("magic_shot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MagicShotPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVec3(p.a);
        buf.writeVec3(p.b);
        buf.writeVarInt(p.warm);
        buf.writeVarInt(p.fly);
        buf.writeVarInt(p.circles);
        buf.writeFloat(p.scale);
    }, buf -> new MagicShotPayload(buf.readVec3(), buf.readVec3(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
