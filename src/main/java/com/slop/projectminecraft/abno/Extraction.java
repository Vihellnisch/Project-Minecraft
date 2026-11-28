package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.network.ExtractorStatePayload;
import com.slop.projectminecraft.network.TerminalStatePayload;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.ruins.LCorpBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The Extraction terminal, facing each unit's Enkephalin tank: it makes the display figures and eggs (the recipes whose
 * result is a {@code _display}, ExtractionRecipes.terminal()), each needing what its recipe says (observation, or the
 * abnormality beaten once), its materials out of your inventory and its PE out of the world's tanks, at once. The E.G.O gear
 * and weapons are made in the Extraction machine ({@link ExtractorBlockEntity}).
 */
public final class Extraction {
    private Extraction() {}

    static int count(ServerPlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    static void take(ServerPlayer p, Item item, int n) {
        for (ItemStack s : p.getInventory().items) {
            if (n <= 0) return;
            if (!s.is(item)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
    }

    public static void send(ServerPlayer p, BlockPos terminal, boolean open) {
        List<ExtractorStatePayload.Row> rows = new ArrayList<>();
        for (ExtractionRecipes.Recipe r : ExtractionRecipes.terminal()) {
            List<ItemStack> inputs = new ArrayList<>();
            List<Integer> have = new ArrayList<>();
            for (ExtractionRecipes.Input in : r.inputs()) {
                inputs.add(new ItemStack(in.item(), in.count()));
                have.add(count(p, in.item()));
            }
            String why = ExtractorBlockEntity.lock(p, r);
            rows.add(new ExtractorStatePayload.Row(r.id(), r.result().copy(), inputs, have, r.pe(), why == null ? "" : why, r.abno()));
        }
        PacketDistributor.sendToPlayer(p, new TerminalStatePayload(terminal, open, Enkephalin.get(p.server).amount(), rows));
    }

    public static void buy(ServerPlayer p, BlockPos terminal, int index) {
        List<ExtractionRecipes.Recipe> list = ExtractionRecipes.terminal();
        if (index < 0 || index >= list.size() || p.distanceToSqr(terminal.getCenter()) > 64
                || !p.level().getBlockState(terminal).is(LCorpBlocks.EXTRACTION_TERMINAL.get())) return;
        ExtractionRecipes.Recipe r = list.get(index);
        Enkephalin e = Enkephalin.get(p.server);
        String fail = ExtractorBlockEntity.lock(p, r);
        if (fail == null && e.amount() < r.pe()) fail = "Needs " + r.pe() + " PE in the tanks";
        if (fail != null) {
            p.displayClientMessage(Component.literal(fail + ".").withStyle(ChatFormatting.RED), true);
            p.level().playSound(null, terminal, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.6f, 0.5f);
        } else {
            for (ExtractionRecipes.Input in : r.inputs()) take(p, in.item(), in.count());
            e.spend(p.server, r.pe());
            ItemStack out = r.result().copy();
            Component name = out.getHoverName();                                   // before add(): it empties the stack it takes
            if (!p.getInventory().add(out)) p.drop(out, false);
            p.displayClientMessage(Component.literal("Extracted: ").withStyle(ChatFormatting.GOLD).append(name), true);
            p.level().playSound(null, terminal, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.9f, 1.3f);
        }
        send(p, terminal, false);
    }
}
