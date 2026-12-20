package com.slop.projectminecraft.ring;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /projectminecraft ring ...: status, critique (the Students come now), fails, coils, crack, reset, students (a roaming pair), corridor (in
 * or out), door (one where you look), vandal (the alarm, in your wing), pieces,
 * rufo (one of her moves at you, or fight/hp).
 */
public final class RingCommands {
    private RingCommands() {}

    static final java.util.List<String> MOVES = java.util.List.of("fight", "hp", "dash", "primary", "overpaint", "primal", "critique", "mask", "burst", "death");

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("ring")
                .then(Commands.literal("status").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return ok(c, "Ring: coils " + Membership.coils(p) + (Membership.cracked(p) ? " (cracked)" : "") + ", fails " + Membership.fails(p) + "/"
                            + Membership.FAILS_TO_DIE + ", member pieces " + Membership.pieces(p) + ", wearing the ring " + Membership.wearing(p));
                }))
                .then(Commands.literal("critique").executes(c -> {
                    int n = Critique.hurry(c.getSource().getPlayerOrException());
                    return ok(c, n == 0 ? "No signed canvas of yours is waiting." : n + " critique(s) brought forward: the Students come within a second (stay near the canvas).");
                }))
                .then(Commands.literal("fails").then(Commands.argument("n", IntegerArgumentType.integer(0, Membership.FAILS_TO_DIE - 1)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Membership.setFails(p, IntegerArgumentType.getInteger(c, "n"));
                    return ok(c, "Fails set to " + Membership.fails(p) + ".");
                })))
                .then(Commands.literal("coils").then(Commands.argument("n", IntegerArgumentType.integer(0, 3)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = IntegerArgumentType.getInteger(c, "n");
                    Membership.setCoils(p, n);
                    if (n > 0) Critique.give(p, Ring.ring(n));
                    return ok(c, "Coils set to " + n + (n > 0 ? "; here's a ring to match." : "."));
                })))
                .then(Commands.literal("crack").then(Commands.argument("on", IntegerArgumentType.integer(0, 1)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Membership.setCracked(p, IntegerArgumentType.getInteger(c, "on") == 1);
                    return ok(c, "Ring " + (Membership.cracked(p) ? "cracked." : "whole."));
                })))
                .then(Commands.literal("reset").executes(c -> {
                    Membership.reset(c.getSource().getPlayerOrException());
                    return ok(c, "Ring standing wiped.");
                }))
                .then(Commands.literal("corridor").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (Corridor.inCorridor(p.level())) Corridor.leave(p);
                    else Corridor.enter(p, null);
                    return 1;
                }))
                .then(Commands.literal("door").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    net.minecraft.world.phys.HitResult hit = p.pick(6, 1, false);
                    if (!(hit instanceof net.minecraft.world.phys.BlockHitResult b) || hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS)
                        return ok(c, "Look at a block face within 6 blocks.");
                    return Corridor.openDoor(p.serverLevel(), b.getBlockPos(), b.getDirection(), p) != null ? ok(c, "A Corridor door, open.") : ok(c, "No room for a door there.");
                }))
                .then(Commands.literal("vandal").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int slot = CorridorBuild.wingOf(p.blockPosition());
                    if (!Corridor.inCorridor(p.level()) || slot < 0) return ok(c, "Stand in your wing of the Corridor first.");
                    Corridor.alarm(p.serverLevel(), slot, p, null);
                    return ok(c, "The alarm goes.");
                }))
                .then(Commands.literal("pieces").then(Commands.argument("n", IntegerArgumentType.integer(0, 9)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = IntegerArgumentType.getInteger(c, "n");
                    while (Membership.pieces(p) < n) Membership.addPiece(p);
                    if (Membership.pieces(p) > n) Membership.setPieces(p, n);
                    return ok(c, "Member pieces: " + Membership.pieces(p) + ".");
                })))
                .then(Commands.literal("hunt").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    RufoHunt.call(p, 1);
                    return ok(c, "Rufo's door opens on you.");
                }))
                .then(Commands.literal("students").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return RingSpawns.pair(p.serverLevel(), p) ? ok(c, "A pair of Students is out nearby.") : ok(c, "Nowhere for them to stand there; try again.");
                }))
                .then(Commands.literal("rufo").then(Commands.argument("move", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests((c, sb) -> net.minecraft.commands.SharedSuggestionProvider.suggest(MOVES, sb)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String m = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "move");
                    var l = p.serverLevel().getEntitiesOfClass(Rufo.class, p.getBoundingBox().inflate(32), Rufo::isAlive);
                    if (l.isEmpty()) return ok(c, "No Rufo within 32 blocks.");
                    Rufo r = l.get(0);
                    if (m.equals("fight")) {
                        r.tourHold = false;
                        r.setTarget(p);
                        r.fight();
                        return ok(c, "Rufo fights you.");
                    }
                    if (m.equals("hp")) {
                        r.setHealth(r.getMaxHealth() * 0.36f);
                        return ok(c, "Rufo at 36%.");
                    }
                    r.force(m, p);
                    return ok(c, "Rufo: " + m + " (she holds still between moves; /projectminecraft ring rufo fight to let her loose).");
                })));
    }

    static int ok(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSuccess(() -> Component.literal(s), false);
        return 1;
    }
}
