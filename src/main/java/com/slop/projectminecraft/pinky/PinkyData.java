package com.slop.projectminecraft.pinky;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.registry.ModSounds;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * What the Pinky knows of a player, kept through death (an attachment): <b>noticed</b> (they emptied the Tiantui seat: finished
 * Lei Heng), <b>orders</b> (Mao Orders taken off a beaten pack), <b>found</b> (they've spoken with the new teacher), <b>visits</b>,
 * the <b>answers</b> they last gave him (one digit a round: 0 wisdom, 1 courage, 2 humanity), <b>beaten</b> (he's yielded to them).
 */
public final class PinkyData {
    private PinkyData() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProjectMinecraft.MODID);
    public static final Supplier<AttachmentType<CompoundTag>> DATA = ATTACHMENTS.register("pinky",
            () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());

    static CompoundTag data(Player p) {
        return p.getData(DATA);
    }

    static void edit(ServerPlayer p, Consumer<CompoundTag> f) {
        CompoundTag t = data(p).copy();
        f.accept(t);
        p.setData(DATA, t);
        com.slop.projectminecraft.finger.FingerAdvancements.pinky(p);
    }

    public static boolean noticed(Player p) {
        return data(p).getBoolean("noticed");
    }

    public static int orders(Player p) {
        return data(p).getInt("orders");
    }

    public static boolean found(Player p) {
        return data(p).getBoolean("found");
    }

    public static int visits(Player p) {
        return data(p).getInt("visits");
    }

    public static String answers(Player p) {
        return data(p).getString("answers");
    }

    public static boolean beaten(Player p) {
        return data(p).getBoolean("beaten");
    }

    /** The Pinky notices them (they finished Lei Heng): the Tiantui seat stands empty, and the hares start keeping watch. */
    public static void notice(ServerPlayer p) {
        if (noticed(p)) {
            // (Lei Heng finished again, still unfound: a reminder of what's coming)
            if (!found(p) && !beaten(p)) {
                p.sendSystemMessage(Component.translatable("msg.projectminecraft.pinky.noticed_again").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
                p.sendSystemMessage(Component.translatable("msg.projectminecraft.pinky.noticed_hint").withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
        }
        edit(p, t -> t.putBoolean("noticed", true));
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.pinky.noticed").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.pinky.noticed_hint").withStyle(ChatFormatting.DARK_GRAY));
        p.playNotifySound(ModSounds.PINKY_NOTICE.get(), SoundSource.PLAYERS, 1f, 1f);
        ProjectMinecraft.LOGGER.info("Pinky: {} is noticed (the Tiantui seat is empty)", p.getName().getString());
    }

    public static void setNoticed(ServerPlayer p, boolean on) {
        if (on) notice(p);
        else edit(p, t -> t.putBoolean("noticed", false));
    }

    public static void addOrders(ServerPlayer p) {
        edit(p, t -> t.putInt("orders", t.getInt("orders") + 1));
    }

    /** They've spoken with him: a visit when they heard him out to the end, and what they answered (if all of it). */
    public static void spoke(ServerPlayer p, String answers, boolean toTheEnd) {
        edit(p, t -> {
            t.putBoolean("found", true);
            if (toTheEnd) t.putInt("visits", t.getInt("visits") + 1);
            if (answers.length() == 3) t.putString("answers", answers);
        });
    }

    public static void setBeaten(ServerPlayer p, boolean on) {
        edit(p, t -> {
            t.putBoolean("beaten", on);
            if (!on) t.remove("geared");
        });
    }

    /** Whether they've had his staff and the bolus: only whoever did the most gets them, so having helped doesn't count. */
    static boolean geared(Player p) {
        return data(p).getBoolean("geared");
    }

    public static void reset(ServerPlayer p) {
        p.setData(DATA, new CompoundTag());
    }

    /** Worlds from before the Pinky: whoever already finished Lei Heng is noticed the first time they're about. */
    static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount < 200 || p.tickCount % 100 != 7 || noticed(p)) return;
        if (com.slop.projectminecraft.thumb.Respect.wins(p) > 0) notice(p);
    }
}
