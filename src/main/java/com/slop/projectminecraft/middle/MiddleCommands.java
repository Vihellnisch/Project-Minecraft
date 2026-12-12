package com.slop.projectminecraft.middle;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.slop.projectminecraft.registry.ModItems;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * /projectminecraft middle ...: testing the Middle. grudge [level], spawn [count], chains [stages], tattoos [bits | all | none],
 * book, ricardo (he comes now), settle [true|false], tag (sprays the tag near your bed).
 */
public final class MiddleCommands {
    private MiddleCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("middle")
                .then(Commands.literal("grudge")
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            return ok(c, "Grudge " + Grudge.level(p) + "/" + Grudge.MAX + (Grudge.pending(p) ? ", Ricardo due at nightfall" : "")
                                    + (Grudge.settled(p) ? ", settled with Ricardo" : ""));
                        })
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, Grudge.MAX)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            Grudge.set(p, IntegerArgumentType.getInteger(c, "level"));
                            return ok(c, "Grudge set to " + Grudge.level(p) + ".");
                        }))
                        .then(Commands.literal("offend").then(Commands.argument("amount", IntegerArgumentType.integer(1, Grudge.MAX)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            Grudge.offend(p, IntegerArgumentType.getInteger(c, "amount"), "command");
                            return ok(c, "Grudge now " + Grudge.level(p) + ".");
                        }))))
                .then(Commands.literal("spawn")
                        .executes(c -> spawn(c, 3))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 12)).executes(c -> spawn(c, IntegerArgumentType.getInteger(c, "count")))))
                .then(Commands.literal("chains").then(Commands.argument("stages", IntegerArgumentType.integer(0, Middle.MAX_CHAINS)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Middle.setChains(p, IntegerArgumentType.getInteger(c, "stages"));
                    return ok(c, "Chains: " + Middle.chains(p) + " stages.");
                })))
                .then(Commands.literal("tattoos")
                        .then(Commands.literal("all").executes(c -> tattoos(c, (1 << Middle.TATTOOS.length) - 1)))
                        .then(Commands.literal("none").executes(c -> tattoos(c, 0)))
                        .then(Commands.argument("bits", IntegerArgumentType.integer(0, (1 << Middle.TATTOOS.length) - 1))
                                .executes(c -> tattoos(c, IntegerArgumentType.getInteger(c, "bits")))))
                .then(Commands.literal("book").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (!p.getInventory().add(new ItemStack(ModItems.BOOK_OF_VENGEANCE.get()))) p.drop(new ItemStack(ModItems.BOOK_OF_VENGEANCE.get()), false);
                    return ok(c, "A Book of Vengeance.");
                }))
                .then(Commands.literal("ricardo").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    MiddleSpawns.reset(p);
                    return MiddleSpawns.arrive(p) ? ok(c, "Ricardo's coming.") : fail(c, "Ricardo couldn't come (Peaceful, not the Overworld, or nowhere to stand).");
                }))
                .then(Commands.literal("settle")
                        .executes(c -> settle(c, true))
                        .then(Commands.argument("settled", BoolArgumentType.bool()).executes(c -> settle(c, BoolArgumentType.getBool(c, "settled")))))
                .then(Commands.literal("tag").executes(c -> Grudge.sprayTag(c.getSource().getPlayerOrException()) ? ok(c, "Tagged.")
                        : fail(c, "No wall near your bed to spray.")));
    }

    static int spawn(CommandContext<CommandSourceStack> c, int n) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(6));
        return ok(c, MiddleSpawns.group(p.serverLevel(), at, n, null) + " Little Brothers.");
    }

    static int tattoos(CommandContext<CommandSourceStack> c, int bits) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Middle.setTattoos(p, bits);
        return ok(c, "Tattoos: " + Integer.bitCount(Middle.tattoos(p)) + " of " + Middle.TATTOOS.length + ".");
    }

    static int settle(CommandContext<CommandSourceStack> c, boolean settled) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Grudge.settle(p, settled);
        return ok(c, settled ? "Settled with Ricardo: he won't come by himself again." : "Not settled: Ricardo can come for you again.");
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
