package com.slop.projectminecraft.thumb;

import static com.slop.projectminecraft.finger.Fingers.give;
import static com.slop.projectminecraft.finger.Fingers.no;
import static com.slop.projectminecraft.finger.Fingers.ok;

import com.slop.projectminecraft.finger.Fingers;
import com.slop.projectminecraft.identity.Identity;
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

/** /projectminecraft thumb ...: for trying it out ({@link #HELP} has all of it; thumb help lists it in chat, each one there to click). */
public final class ThumbCommands {
    private ThumbCommands() {}

    static final String NOT_HERE = "No Lei Heng near you to beat (thumb leiheng).";

    /** What there is, and what it does; "" starts another heading. */
    static final String[][] HELP = {
            {"", "You and the Thumb"},
            {"status", "where you stand with them"},
            {"infractions <0-5>", "your Infractions; nobody comes"},
            {"badge <1-4>", "a Thumb Badge of that rank (4: the Capo's)"},
            {"debt [true|false]", "Lei Heng owes you one, or doesn't"},
            {"reset", "the Thumb has never heard of you"},
            {"gear", "a rifle, the suit and 4 Tigermark Rounds"},
            {"", "Its people"},
            {"spawn [1-12] [1-3]", "Soldati (of that rank)"},
            {"brawl", "the Middle and the Thumb come to blows, near you"},
            {"leiheng", "he comes now"},
            {"leiheng win", "he goes down, and you finish him"},
            {"leiheng spare", "he goes down, and you walk away"},
            {"", "The Capo IIII"},
            {"capo [1-3]", "the ID, worn, at that uptie"},
            {"capo ready", "its skills are off cooldown"},
            {"capo savage", "12 rounds and 8 Savage rounds, loaded"},
    };

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Fingers.node("thumb", HELP)
                .then(Commands.literal("status").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return ok(c, "Thumb: Infractions " + Respect.infractions(p) + "/" + Respect.MAX + ", rank " + Respect.rank(p) + ", Lei Heng finished " + Respect.wins(p) + " time(s) and spared "
                            + Respect.data(p).getInt("spares") + (Respect.debt(p) ? ", owes you one" : ", owes you nothing"));
                }))
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.setData(Respect.DATA, new net.minecraft.nbt.CompoundTag());
                    ThumbSpawns.reset(p);
                    return ok(c, "The Thumb has never heard of you.");
                }))
                .then(Commands.literal("gear").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    give(p, new ItemStack(com.slop.projectminecraft.registry.ModItems.SOLDATO_RIFLE.get()), new ItemStack(com.slop.projectminecraft.registry.ModItems.TIGERMARK_ROUND.get(), 4));
                    ThumbGear.suitPieces().forEach(i -> give(p, new ItemStack(i.get())));
                    return ok(c, "A Soldato's Rifle, the suit and 4 Tigermark Rounds.");
                }))
                .then(Fingers.identity("capo", "The Thumb East Capo IIII", Identity.THUMB, com.slop.projectminecraft.identity.ThumbKit::tourReady)
                        .then(Commands.literal("savage").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            if (Identity.active(p) != Identity.THUMB) return no(c, "Be the Capo first (thumb capo).");
                            com.slop.projectminecraft.identity.ThumbKit.tourSetup(p, com.slop.projectminecraft.identity.ThumbKit.tier(p), com.slop.projectminecraft.identity.ThumbKit.ROUNDS,
                                    com.slop.projectminecraft.identity.ThumbKit.SAVAGE, true);
                            return ok(c, "Savage rounds, loaded" + (com.slop.projectminecraft.identity.ThumbKit.tier(p) < 3 ? " (the Flurry of Blades needs tier III)." : "."));
                        })))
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
                    return ThumbSpawns.arrive(p, true) ? ok(c, "Lei Heng's coming.") : no(c, "Lei Heng couldn't come (Peaceful, not the Overworld, or nowhere to stand, or he's about already).");
                }).then(Commands.literal("win").executes(c -> LeiHeng.win(c.getSource().getPlayerOrException(), true) ? ok(c, "You finish Lei Heng.") : no(c, NOT_HERE)))
                        .then(Commands.literal("spare").executes(c -> LeiHeng.win(c.getSource().getPlayerOrException(), false) ? ok(c, "You walk away from Lei Heng.") : no(c, NOT_HERE))))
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
                    return n > 0 ? ok(c, n + " came to blows.") : no(c, "No brawl (no room in front of you, or the Middle or the Thumb already about).");
                }));
    }

    static int spawn(CommandContext<CommandSourceStack> c, int n, int rank) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Vec3 at = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(6));
        var made = ThumbSpawns.squad(p.serverLevel(), at, n, null, null);
        if (rank > 0) made.forEach(s -> s.setRank(rank));
        return made.isEmpty() ? no(c, "Nowhere for them to stand.") : ok(c, made.size() + (made.size() == 1 ? " Soldato." : " Soldati."));
    }

    static int debt(CommandContext<CommandSourceStack> c, boolean owed) throws CommandSyntaxException {
        Respect.setDebt(c.getSource().getPlayerOrException(), owed);
        return ok(c, owed ? "Lei Heng owes you one." : "Lei Heng owes you nothing.");
    }
}
