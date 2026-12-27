package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * The Index Messenger's distorted form, to clients: which part of it (DistortForm.TURN...) and how long it's been that, the move and how
 * long it's been going, whom it's at (an entity; -1: nobody), ticks of the form left (with no form: till there can be one), till Compress
 * and Lock, Endure and the ending can be used; and where the scene is: their feet, or what the blade comes down on.
 */
public record DistortPayload(int entity, byte phase, int t, byte move, int moveT, int target, int left, int cdLock, int cdEndure, int toEnd, Vec3 spot) implements CustomPacketPayload {
    public static final Type<DistortPayload> TYPE = new Type<>(ProjectMinecraft.id("index_distort"));
    public static final StreamCodec<FriendlyByteBuf, DistortPayload> CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.entity);
        b.writeByte(p.phase);
        b.writeVarInt(p.t);
        b.writeByte(p.move);
        b.writeVarInt(p.moveT);
        b.writeInt(p.target);
        b.writeVarInt(p.left);
        b.writeVarInt(p.cdLock);
        b.writeVarInt(p.cdEndure);
        b.writeVarInt(p.toEnd);
        b.writeVec3(p.spot);
    }, b -> new DistortPayload(b.readVarInt(), b.readByte(), b.readVarInt(), b.readByte(), b.readVarInt(), b.readInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVec3()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
