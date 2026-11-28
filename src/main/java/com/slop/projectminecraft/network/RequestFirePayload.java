package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** The target is named (fire) or the Request called off; where the asker's eye was and where they looked. */
public record RequestFirePayload(BlockPos console, boolean fire, Vec3 eye, Vec3 look) implements CustomPacketPayload {
    public static final Type<RequestFirePayload> TYPE = new Type<>(ProjectMinecraft.id("request_fire"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestFirePayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBlockPos(p.console);
        buf.writeBoolean(p.fire);
        buf.writeVec3(p.eye);
        buf.writeVec3(p.look);
    }, buf -> new RequestFirePayload(buf.readBlockPos(), buf.readBoolean(), buf.readVec3(), buf.readVec3()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
