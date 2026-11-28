package com.slop.projectminecraft.network;

import com.slop.projectminecraft.ProjectMinecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The Extraction machine's hatch as its screen shows it: the machine's state (what's loaded, how much PE is pumped of how
 * much), the world's PE, and every recipe with its materials (and how many you have), its PE and why it's locked ("" if not).
 */
public record ExtractorStatePayload(BlockPos pos, boolean open, byte state, String loaded, int pumped, int need, int pe, List<Row> rows)
        implements CustomPacketPayload {
    public record Row(ResourceLocation id, ItemStack result, List<ItemStack> inputs, List<Integer> have, int pe, String lock, String abno) {}

    public static final Type<ExtractorStatePayload> TYPE = new Type<>(ProjectMinecraft.id("extractor_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ExtractorStatePayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeBlockPos(p.pos);
        buf.writeBoolean(p.open);
        buf.writeByte(p.state);
        buf.writeUtf(p.loaded);
        buf.writeVarInt(p.pumped);
        buf.writeVarInt(p.need);
        buf.writeVarInt(p.pe);
        buf.writeVarInt(p.rows.size());
        for (Row r : p.rows) {
            buf.writeResourceLocation(r.id);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.result);
            buf.writeVarInt(r.inputs.size());
            for (int i = 0; i < r.inputs.size(); i++) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.inputs.get(i));
                buf.writeVarInt(r.have.get(i));
            }
            buf.writeVarInt(r.pe);
            buf.writeUtf(r.lock);
            buf.writeUtf(r.abno);
        }
    }, buf -> {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        byte state = buf.readByte();
        String loaded = buf.readUtf();
        int pumped = buf.readVarInt(), need = buf.readVarInt(), pe = buf.readVarInt();
        int n = buf.readVarInt();
        List<Row> rows = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            ResourceLocation id = buf.readResourceLocation();
            ItemStack result = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            int m = buf.readVarInt();
            List<ItemStack> inputs = new ArrayList<>();
            List<Integer> have = new ArrayList<>();
            for (int i = 0; i < m; i++) {
                inputs.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                have.add(buf.readVarInt());
            }
            rows.add(new Row(id, result, inputs, have, buf.readVarInt(), buf.readUtf(), buf.readUtf()));
        }
        return new ExtractorStatePayload(pos, open, state, loaded, pumped, need, pe, rows);
    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
