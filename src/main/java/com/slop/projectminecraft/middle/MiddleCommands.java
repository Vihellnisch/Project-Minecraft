package com.slop.projectminecraft.middle;

import static com.slop.projectminecraft.finger.Fingers.give;
import static com.slop.projectminecraft.finger.Fingers.no;
import static com.slop.projectminecraft.finger.Fingers.ok;

import com.slop.projectminecraft.finger.Fingers;
import com.slop.projectminecraft.identity.Identity;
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

/** /projectminecraft middle ...: for trying it out ({@link #HELP} has all of it; middle help lists it in chat, each one there to click). */
public final class MiddleCommands {
    private MiddleCommands() {}

    /** What there is, and what it does; "" starts another heading. */
    static final String[][] HELP = {
            {"", "You and the Middle"},
            {"status", "where you stand with them"},
            {"grudge <0-5>", "their grudge; nobody comes yet"},
            {"grudge offend <1-5>", "a wrong done them; he may come"},
            {"settle [true|false]", "square with Ricardo, or not"},
            {"reset", "the Middle has never heard of you"},
            {"", "What they wear"},
            {"gear", "64 links, 18 Enhancement Ink, a coupon and a Book"},
            {"chains <0-6>", "chain (5 and 6: the Big Brother's)"},
            {"tattoos <all|none>", "your tattoos"},
            {"", "Its people"},
            {"spawn [1-12]", "Little Brothers, ahead of you"},
            {"tag", "their tag, on a wall by your bed"},
            {"ricardo", "he comes now"},
            {"ricardo win", "he yields to you"},
            {"", "The Big Brother"},
            {"brother [1-3]", "the ID, worn, at that uptie"},
            {"brother ready", "its skills are off cooldown"},
            {"brother tattoo <0-30>", "15: EXTERMINATION"},
            {"brother book <0-30>", "Book stacks"},
    };

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Fingers.node("middle", HELP)
                .then(Commands.literal("status").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return ok(c, "Middle: grudge " + Grudge.level(p) + "/" + Grudge.MAX + (Grudge.pending(p) ? ", Ricardo due at nightfall" : "") + (Grudge.settled(p) ? ", settled" : "") + ", Ricardo beaten "
                            + Middle.data(p).getInt("beaten") + " time(s), chain " + Middle.chains(p) + " of " + Middle.maxChains(p) + " stages, tattoos " + Integer.bitCount(Middle.tattoos(p)) + " of "
                            + Middle.TATTOOS.length + ", names in your Book " + (VengeanceBook.find(p).isEmpty() ? "(none carried)" : VengeanceBook.entries(VengeanceBook.find(p)).size()));
                }))
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.setData(Middle.DATA, new net.minecraft.nbt.CompoundTag());
                    Middle.sync(p);
                    Middle.refresh(p);
                    Grudge.sync(p);
                    MiddleSpawns.reset(p);
                    return ok(c, "The Middle has never heard of you (no grudge, chain or tattoos).");
                }))
                .then(Commands.literal("gear").executes(c -> {
                    give(c.getSource().getPlayerOrException(), new ItemStack(ModItems.GOLD_CHAIN_LINK.get(), 64), new ItemStack(ModItems.ENHANCEMENT_INK.get(), 18), new ItemStack(ModItems.HAIR_COUPON.get()),
                            new ItemStack(ModItems.BOOK_OF_VENGEANCE.get()));
                    return ok(c, "Chain, ink, a coupon and a Book of Vengeance.");
                }))
                .then(Fingers.identity("brother", "The Middle Big Brother", Identity.MIDDLE, com.slop.projectminecraft.identity.MiddleKit::tourReady)
                        .then(Commands.literal("tattoo").then(Commands.argument("n", IntegerArgumentType.integer(0, 30)).executes(c -> stacks(c, IntegerArgumentType.getInteger(c, "n"), -1))))
                        .then(Commands.literal("book").then(Commands.argument("n", IntegerArgumentType.integer(0, 30)).executes(c -> stacks(c, -1, IntegerArgumentType.getInteger(c, "n"))))))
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
                .then(Commands.literal("ricardo").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    MiddleSpawns.reset(p);
                    return MiddleSpawns.arrive(p) ? ok(c, "Ricardo's coming.") : no(c, "Ricardo couldn't come (Peaceful, not the Overworld, or nowhere to stand, or he's about already).");
                }).then(Commands.literal("win").executes(c -> Ricardo.win(c.getSource().getPlayerOrException()) ? ok(c, "Ricardo yields to you.")
                        : no(c, "No Ricardo near you to beat (middle ricardo; and he has to have landed)."))))
                .then(Commands.literal("settle")
                        .executes(c -> settle(c, true))
                        .then(Commands.argument("settled", BoolArgumentType.bool()).executes(c -> settle(c, BoolArgumentType.getBool(c, "settled")))))
                .then(Commands.literal("tag").executes(c -> Grudge.sprayTag(c.getSource().getPlayerOrException()) ? ok(c, "Tagged.")
                        : no(c, "No wall near your bed to spray.")));
    }

    static int spawn(CommandContext<CommandSourceStack> c, int n) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(6));
        int made = MiddleSpawns.group(p.serverLevel(), at, n, null);
        return made == 0 ? no(c, "Nowhere for them to stand.") : ok(c, made + " Little Brother(s).");
    }

    /** The Big Brother's stacks (-1: as they are). */
    static int stacks(CommandContext<CommandSourceStack> c, int tattoo, int book) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!Middle.wearsIdentity(p)) return no(c, "Be the Big Brother first (middle brother).");
        com.slop.projectminecraft.identity.MiddleKit.stacks(p, tattoo, book);
        return ok(c, tattoo >= 0 ? "Vengeance Tattoo " + tattoo + "." : "Book stacks " + book + ".");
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
}
