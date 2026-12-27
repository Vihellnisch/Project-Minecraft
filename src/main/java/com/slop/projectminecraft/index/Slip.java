package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** A slip of paper with a Prescript on it: open, stamped (done) or run black (failed); or a notice about somebody's Karma. */
public class Slip extends Item {
    public static final int OPEN = 0, STAMPED = 1, RUN = 2, NOTICE = 3;

    public Slip(Properties p) {
        super(p);
    }

    public static ItemStack of(Prescript q) {
        return of(q.id, q.text, PrescriptGrammar.limitWords(q.limit), OPEN, q.forged);
    }

    static ItemStack of(long id, String text, String limit, int state, boolean forged) {
        ItemStack s = new ItemStack(Index.SLIP.get());
        CompoundTag t = new CompoundTag();
        t.putLong("id", id);
        t.putString("text", text);
        t.putString("limit", limit);
        t.putInt("state", state);
        t.putBoolean("forged", forged);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        return s;
    }

    /** What the Index has to say about them. */
    static ItemStack notice(String text) {
        return of(0, text, "", NOTICE, false);
    }

    /** The one that sends them down: read, and there's a staircase. As often as they like. */
    static ItemStack down(String name) {
        ItemStack s = of(0, name + ".\n\nGo down to where this was written.\n\nThere will be a staircase. There was not one before. Do not mention it to the ground.\n\nBring the hands you did it all with.", "", STAMPED, false);
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putBoolean("loom", true));
        return s;
    }

    static boolean leadsDown(ItemStack s) {
        return s.is(Index.SLIP.get()) && tag(s).getBoolean("loom");
    }

    static CompoundTag tag(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? new CompoundTag() : d.copyTag();
    }

    public static int state(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? OPEN : d.copyTag().getInt("state");
    }

    /** Their slip for {@code id}, wherever they carry it, stamped or run. */
    static void mark(ServerPlayer p, long id, int state) {
        for (int i = -1; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = i < 0 ? p.containerMenu.getCarried() : p.getInventory().getItem(i);
            if (s.is(Index.SLIP.get()) && tag(s).getLong("id") == id && state(s) == OPEN) CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putInt("state", state));
        }
    }

    static void open(ServerPlayer p, ItemStack s) {
        CompoundTag t = tag(s);
        PacketDistributor.sendToPlayer(p, new IndexNet.OpenSlip(t.getLong("id"), t.getString("text"), t.getString("limit"), t.getInt("state"), t.getBoolean("forged")));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (p instanceof ServerPlayer sp) {
            Members.read(sp, tag(s).getLong("id"));
            if (leadsDown(s) && !Loom.in(level)) Stairway.open(sp);
            open(sp, s);
            level.playSound(null, p.blockPosition(), ModSounds.INDEX_PAGE.get(), SoundSource.PLAYERS, 0.8f, 1.1f);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.projectminecraft.index_slip." + (leadsDown(s) ? "down" : "state" + state(s))).withStyle(ChatFormatting.GRAY));
        String limit = tag(s).getString("limit");
        if (state(s) != OPEN || limit.isEmpty()) return;
        tip.add(Component.translatable("item.projectminecraft.index_slip.limit", limit).withStyle(ChatFormatting.WHITE));
        tip.add(Component.translatable("item.projectminecraft.index_slip.tear").withStyle(ChatFormatting.DARK_GRAY));
    }
}
