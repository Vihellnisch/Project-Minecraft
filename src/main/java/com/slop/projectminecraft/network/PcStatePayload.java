package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The facility PC as its LC-OS screen shows it: the world's PE and capacity, each abnormality's file (works, observation,
 * beaten once, what it's doing now and its counter), the upgrades' levels and next costs, the facility log, the Recall
 * charge left (seconds) and how many PCs are on the network, and what a bottle costs at the tap.
 */
public record PcStatePayload(BlockPos pos, boolean open, int pe, int capacity, List<Abno> abnos, List<Integer> levels, List<Integer> costs,
                             List<String> log, int recall, int pcs, int tapCost) implements CustomPacketPayload {
    /** {@code cam}: where its cell's camera hangs and what it looks at (null with no console loaded). */
    public record Abno(String id, int works, int obs, boolean beaten, byte status, int qliphoth, int maxQliphoth, net.minecraft.world.phys.Vec3 cam,
                       net.minecraft.world.phys.Vec3 look) {
    }

    public static final Type<PcStatePayload> TYPE = new Type<>(ProjectMinecraft.id("pc_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PcStatePayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBlockPos(p.pos);
        buf.writeBoolean(p.open);
        buf.writeVarInt(p.pe);
        buf.writeVarInt(p.capacity);
        buf.writeVarInt(p.abnos.size());
        for (Abno a : p.abnos) {
            buf.writeUtf(a.id);
            buf.writeVarInt(a.works);
            buf.writeVarInt(a.obs);
            buf.writeBoolean(a.beaten);
            buf.writeByte(a.status);
            buf.writeVarInt(a.qliphoth);
            buf.writeVarInt(a.maxQliphoth);
            buf.writeBoolean(a.cam != null);
            if (a.cam != null) {
                buf.writeDouble(a.cam.x);
                buf.writeDouble(a.cam.y);
                buf.writeDouble(a.cam.z);
                buf.writeDouble(a.look.x);
                buf.writeDouble(a.look.y);
                buf.writeDouble(a.look.z);
            }
        }
        buf.writeVarInt(p.levels.size());
        for (int i = 0; i < p.levels.size(); i++) {
            buf.writeVarInt(p.levels.get(i));
            buf.writeInt(p.costs.get(i));
        }
        buf.writeVarInt(p.log.size());
        for (String l : p.log) buf.writeUtf(l);
        buf.writeVarInt(p.recall);
        buf.writeVarInt(p.pcs);
        buf.writeVarInt(p.tapCost);
    }, buf -> {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        int pe = buf.readVarInt(), cap = buf.readVarInt();
        List<Abno> abnos = new ArrayList<>();
        for (int n = buf.readVarInt(); n > 0; n--) {
            String id = buf.readUtf();
            int works = buf.readVarInt(), obs = buf.readVarInt();
            boolean beaten = buf.readBoolean();
            byte status = buf.readByte();
            int q = buf.readVarInt(), mq = buf.readVarInt();
            net.minecraft.world.phys.Vec3 cam = null, look = null;
            if (buf.readBoolean()) {
                cam = new net.minecraft.world.phys.Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
                look = new net.minecraft.world.phys.Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            }
            abnos.add(new Abno(id, works, obs, beaten, status, q, mq, cam, look));
        }
        List<Integer> levels = new ArrayList<>(), costs = new ArrayList<>();
        for (int n = buf.readVarInt(); n > 0; n--) {
            levels.add(buf.readVarInt());
            costs.add(buf.readInt());
        }
        List<String> log = new ArrayList<>();
        for (int n = buf.readVarInt(); n > 0; n--) log.add(buf.readUtf());
        return new PcStatePayload(pos, open, pe, cap, abnos, levels, costs, log, buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
