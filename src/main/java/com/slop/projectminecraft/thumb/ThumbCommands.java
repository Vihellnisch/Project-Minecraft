package com.slop.projectminecraft.thumb;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * /projectminecraft thumb ...: testing the Thumb. infractions [level], spawn [count] [rank], leiheng (he comes now), badge
 * &lt;1-4&gt;, debt [true|false], brawl (the Middle and the Thumb, here, now).
 */
public final class ThumbCommands {
    private ThumbCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("thumb")
                .then(Commands.literal("infractions")
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            return ok(c, "Infractions " + Respect.infractions(p) + "/" + Respect.MAX + ", rank " + Respect.rank(p)
                                    + (Respect.debt(p) ? ", Lei Heng owes you one" : "") + (Respect.beaten(p) ? ", beat Lei Heng" : ""));
                        })
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, Respect.MAX)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            Respect.set(p, IntegerArgumentType.getInteger(c, "level"));
                            return ok(c, "Infractions set to " + Respect.infractions(p) + ".");
                        })))
                .then(Commands.literal("spawn")
                        .executes(c -> spawn(c, 3, 0))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 12))
                                .executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "count"), 0))
                                .then(Commands.argument("rank", IntegerArgumentType.integer(1, ThumbSoldato.MAX_RANK))
                                        .executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "count"), IntegerArgumentType.getInteger(c, "rank"))))))
                .then(Commands.literal("leiheng").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    ThumbSpawns.reset(p);
                    return ThumbSpawns.arrive(p, true) ? ok(c, "Lei Heng's coming.") : fail(c, "Lei Heng couldn't come (Peaceful, not the Overworld, or nowhere to stand).");
                }))
                .then(Commands.literal("badge").then(Commands.argument("rank", IntegerArgumentType.integer(1, 4)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    ItemStack b = Respect.badge(IntegerArgumentType.getInteger(c, "rank"));
                    if (!p.getInventory().add(b)) p.drop(b, false);
                    return ok(c, "A Thumb Badge (rank " + IntegerArgumentType.getInteger(c, "rank") + ").");
                })))
                .then(Commands.literal("debt")
                        .executes(c -> debt(c, true))
                        .then(Commands.argument("owed", BoolArgumentType.bool()).executes(c -> debt(c, BoolArgumentType.getBool(c, "owed")))))
                .then(Commands.literal("brawl").executes(c -> {
                    int n = ThumbSpawns.brawl(c.getSource().getPlayerOrException());
                    return n > 0 ? ok(c, n + " came to blows.") : fail(c, "No brawl (no room in front of you, or the Middle or the Thumb already about).");
                }));
    }

    static int spawn(CommandContext<CommandSourceStack> c, int n, int rank) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(6));
        var made = ThumbSpawns.squad(p.serverLevel(), at, n, null, null);
        if (rank > 0) made.forEach(s -> s.setRank(rank));
        return ok(c, made.size() + " Soldati.");
    }

    static int debt(CommandContext<CommandSourceStack> c, boolean owed) throws CommandSyntaxException {
        Respect.setDebt(c.getSource().getPlayerOrException(), owed);
        return ok(c, owed ? "Lei Heng owes you one." : "Lei Heng owes you nothing.");
    }

    static int ok(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }

    static int fail(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendFailure(Component.literal(msg));
        return 0;
    }
}
