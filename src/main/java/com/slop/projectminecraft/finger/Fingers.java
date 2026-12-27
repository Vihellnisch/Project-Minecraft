package com.slop.projectminecraft.finger;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.registry.ModItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

/** What the five Fingers' tooltips and commands share: what it does in grey, what it's worth in colour, the last word dark and slanted. */
public final class Fingers {
    private Fingers() {}

    // ------------------------------------------------------------------ tooltips

    static void line(List<Component> tip, String key, Object[] args, ChatFormatting... style) {
        tip.add(Component.translatable("item.projectminecraft." + key, args).withStyle(style));
    }

    /** What it does, and how. */
    public static void how(List<Component> tip, String key, Object... args) {
        line(tip, key, args, ChatFormatting.GRAY);
    }

    /** What it's worth. */
    public static void worth(List<Component> tip, String key, Object... args) {
        line(tip, key, args, ChatFormatting.GOLD);
    }

    /** Where it's from, or a small extra. */
    public static void note(List<Component> tip, String key, Object... args) {
        line(tip, key, args, ChatFormatting.DARK_GRAY);
    }

    public static void lore(List<Component> tip, String key) {
        line(tip, key, new Object[0], ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
    }

    /** A Finger's Thread: what it's for, who leaves it. */
    public static class FingerThread extends Item {
        final String name;

        public FingerThread(String name) {
            super(new Item.Properties().rarity(Rarity.RARE));
            this.name = name;
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            how(tip, name + ".how");
            note(tip, name + ".from");
        }
    }

    // ------------------------------------------------------------------ commands

    /** Lists them in chat, each there to click: {how it's typed, what it does}; {"", heading} starts another lot. */
    public static int help(CommandContext<CommandSourceStack> c, String finger, String[][] help) {
        for (String[] h : help) {
            if (h[0].isEmpty()) {
                c.getSource().sendSuccess(() -> Component.literal(h[1]).withStyle(ChatFormatting.AQUA), false);
                continue;
            }
            int arg = h[0].replace('[', '<').indexOf('<');
            String typed = "/projectminecraft " + finger + " " + (arg < 0 ? h[0] : h[0].substring(0, arg));
            c.getSource().sendSuccess(() -> Component.literal("  " + h[0]).withStyle(x -> x.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, typed))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(typed)))).append(Component.literal(": " + h[1]).withStyle(ChatFormatting.GRAY)), false);
        }
        return 1;
    }

    /** /projectminecraft (finger), with its list. */
    public static LiteralArgumentBuilder<CommandSourceStack> node(String finger, String[][] help) {
        return Commands.literal(finger).executes(c -> help(c, finger, help)).then(Commands.literal("help").executes(c -> help(c, finger, help)));
    }

    public static int ok(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSuccess(() -> Component.literal(s), false);
        return 1;
    }

    public static int no(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendFailure(Component.literal(s));
        return 0;
    }

    public static void give(ServerPlayer p, ItemStack... all) {
        for (ItemStack s : all) if (!p.getInventory().add(s)) p.drop(s, false);
    }

    /** (name) [tier], (name) ready: a Finger's Identity synced and worn now, at that uptie; {@code ready}: its skills off cooldown. */
    public static LiteralArgumentBuilder<CommandSourceStack> identity(String name, String title, int id, Consumer<ServerPlayer> ready) {
        return Commands.literal(name).executes(c -> wear(c, title, id, 1, ready))
                .then(Commands.argument("tier", IntegerArgumentType.integer(1, 3)).executes(c -> wear(c, title, id, IntegerArgumentType.getInteger(c, "tier"), ready)))
                .then(Commands.literal("ready").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (Identity.active(p) != id) return no(c, "You're not wearing " + title + ".");
                    ready.accept(p);
                    return ok(c, title + "'s skills are ready.");
                }));
    }

    static int wear(CommandContext<CommandSourceStack> c, String title, int id, int tier, Consumer<ServerPlayer> ready) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        CompoundTag t = p.getData(Identity.DATA).copy();
        t.putBoolean("pda", true);
        t.putInt("tier" + id, tier);
        t.remove("switched");       // (no waiting between two of them)
        p.setData(Identity.DATA, t);
        if (p.getInventory().countItem(ModItems.LCB_PDA.get()) == 0) give(p, new ItemStack(ModItems.LCB_PDA.get()));
        Identity.markVision(p, id);
        if ((Identity.synced(p) & 1 << id) == 0) Identity.syncCard(p, new ItemStack(Identity.kind(id).card().get()), id);
        if (Identity.active(p) != id) Identity.transform(p, id);
        if (Identity.active(p) != id) return no(c, title + ", tier " + tier + ": synced, but it can't be worn right now.");
        ready.accept(p);
        return ok(c, title + ", tier " + tier + ".");
    }
}
