package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/** The Extraction terminal as its screen shows it: the world's PE and each display and egg it makes (as the machine's rows). */
public record TerminalStatePayload(BlockPos pos, boolean open, int pe, List<ExtractorStatePayload.Row> rows) implements CustomPacketPayload {
    public static final Type<TerminalStatePayload> TYPE = new Type<>(ProjectMinecraft.id("terminal_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalStatePayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBlockPos(p.pos);
        buf.writeBoolean(p.open);
        buf.writeVarInt(p.pe);
        buf.writeVarInt(p.rows.size());
        for (ExtractorStatePayload.Row r : p.rows) {
            buf.writeResourceLocation(r.id());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.result());
            buf.writeVarInt(r.inputs().size());
            for (int i = 0; i < r.inputs().size(); i++) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.inputs().get(i));
                buf.writeVarInt(r.have().get(i));
            }
            buf.writeVarInt(r.pe());
            buf.writeUtf(r.lock());
            buf.writeUtf(r.abno());
        }
    }, buf -> {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        int pe = buf.readVarInt();
        int n = buf.readVarInt();
        List<ExtractorStatePayload.Row> rows = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            var id = buf.readResourceLocation();
            ItemStack result = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            int m = buf.readVarInt();
            List<ItemStack> inputs = new ArrayList<>();
            List<Integer> have = new ArrayList<>();
            for (int i = 0; i < m; i++) {
                inputs.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                have.add(buf.readVarInt());
            }
            rows.add(new ExtractorStatePayload.Row(id, result, inputs, have, buf.readVarInt(), buf.readUtf(), buf.readUtf()));
        }
        return new TerminalStatePayload(pos, open, pe, rows);
    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
