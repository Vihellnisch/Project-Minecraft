package com.slop.projectminecraft.ring;

import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A canvas on a wall or an easel. Painting arrives from the painter's screen and is paid for in blood here. */
public class CanvasBlockEntity extends BlockEntity {
    CanvasData data = new CanvasData();
    /** Bumped each time new paint arrives, so the client remakes its texture. */
    public int version;

    public CanvasBlockEntity(BlockPos pos, BlockState state) {
        super(Ring.CANVAS_BE.get(), pos, state);
    }

    public CanvasData data() {
        return data;
    }

    public void setData(CanvasData d) {
        data = d;
        changed();
    }

    void changed() {
        version++;
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    static ItemStack brush(ServerPlayer p) {
        if (p.getMainHandItem().is(Ring.BLOOD_BRUSH.get())) return p.getMainHandItem();
        if (p.getOffhandItem().is(Ring.BLOOD_BRUSH.get())) return p.getOffhandItem();
        return ItemStack.EMPTY;
    }

    /**
     * New paint from the painter: erasing is free, every newly painted pixel costs a unit of that blood off the brush in hand (a
     * pixel the brush can't pay for stays as it was). Creative painters pay nothing but still only paint bloods on their brush.
     */
    public void paint(ServerPlayer p, int[] next) {
        if (data.signed || next.length != Grading.PIXELS) return;
        ItemStack brush = brush(p);
        List<Blood.Paint> paints = brush.isEmpty() ? List.of() : Blood.paints(brush);
        int[] left = new int[paints.size()];
        for (int k = 0; k < left.length; k++) left[k] = paints.get(k).units();
        boolean free = p.isCreative();
        int changedPx = 0;
        for (int i = 0; i < Grading.PIXELS; i++) {
            int c = next[i] & 0xFFFFFF, old = data.px[i];
            if (c == old) continue;
            if (c == 0) {
                data.px[i] = 0;
                changedPx++;
                continue;
            }
            int slot = -1;
            for (int k = 0; k < left.length && slot < 0; k++) if (paints.get(k).rgb() == c && (free || left[k] > 0)) slot = k;
            if (slot < 0) continue;
            if (!free) left[slot]--;
            data.px[i] = c;
            if (paints.get(slot).vivid()) data.vivid.add(c);
            changedPx++;
        }
        if (!free && !brush.isEmpty()) {
            List<Blood.Paint> after = new ArrayList<>();
            for (int k = 0; k < left.length; k++) after.add(new Blood.Paint(paints.get(k).rgb(), left[k], paints.get(k).vivid()));
            Blood.set(brush, after, Blood.selected(brush));
        }
        data.vivid.removeIf(v -> {
            for (int c : data.px) if (c == v) return false;
            return true;
        });
        if (changedPx > 0) changed();
    }

    /** Signs it: locks the paint and names it. Its judgement is worked out now and kept sealed until the Students come to see it. */
    public void sign(ServerPlayer p, String title) {
        if (data.signed || data.painted() == 0) return;
        data.signed = true;
        data.title = title.isBlank() ? Component.translatable("block.projectminecraft.blood_canvas.untitled").getString() : title.strip();
        data.author = p.getGameProfile().getName();
        Grading.Result r = Grading.judge(data.px, data.vivid);
        if (!Grading.Judged.get(p.server).remember(Grading.hash(data.px)))
            r = new Grading.Result(r.coverage(), r.colours(), r.structure(), r.rare(), true);
        data.result = r;
        data.judged = false;
        changed();
        level.playSound(null, worldPosition, ModSounds.RING_SIGN.get(), SoundSource.BLOCKS, 1f, 1f);
        p.sendSystemMessage(Component.translatable("block.projectminecraft.blood_canvas.signed", data.title).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "ring/signed");
        Critique.queue(p, (net.minecraft.server.level.ServerLevel) level, worldPosition);
    }

    /** The Students have judged it: the grade is out. */
    public void reveal() {
        data.judged = true;
        changed();
    }

    /** Signed and waiting for the Students. */
    public boolean awaiting() {
        return data.signed && !data.judged && data.result != null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("canvas", data.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        data = CanvasData.load(tag.getCompound("canvas"));
        version++;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        return saveWithoutMetadata(reg);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
