package com.slop.projectminecraft.ring;

import static com.slop.projectminecraft.finger.Fingers.give;
import static com.slop.projectminecraft.finger.Fingers.no;
import static com.slop.projectminecraft.finger.Fingers.ok;

import com.slop.projectminecraft.finger.Fingers;
import com.slop.projectminecraft.identity.Identity;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /projectminecraft ring ...: for trying it out ({@link #HELP} has all of it; ring help lists it in chat, each one there to click). */
public final class RingCommands {
    private RingCommands() {}

    /** What there is, and what it does; "" starts another heading. */
    static final String[][] HELP = {
            {"", "You and the Ring"},
            {"status", "where you stand with them"},
            {"coils <0-3>", "Student, Docent, Maestro"},
            {"crack <0|1>", "your ring cracked, or whole"},
            {"pieces <0-9>", "new pieces for Rufo (1, then 2)"},
            {"fails <0-2>", "F's in a row; the third is the last"},
            {"reset", "the Ring has never heard of you"},
            {"gear", "brush, easel, canvases, suit, passes"},
            {"", "Critiques"},
            {"critique", "the Students come for your signed Canvas now"},
            {"students", "a pair of them, out for a walk near you"},
            {"", "The Corridor"},
            {"corridor", "in, or back out"},
            {"door", "a white door, on what you're looking at"},
            {"vandal", "the alarm, in your wing"},
            {"", "Rufo"},
            {"hunt", "she comes for you, as if invited"},
            {"rufo <move>", "one of her moves (Tab lists them)"},
            {"rufo fight", "she's let loose on you"},
            {"rufo hp", "she's at 36%"},
            {"rufo win", "she's beaten"},
            {"", "The Docent"},
            {"docent [1-3]", "the ID, worn, at that uptie"},
            {"docent ready", "its skills are off cooldown"},
    };

    static final java.util.List<String> MOVES = java.util.List.of("fight", "hp", "dash", "primary", "overpaint", "primal", "critique", "mask", "burst", "death");

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Fingers.node("ring", HELP)
                .then(Commands.literal("gear").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    give(p, new net.minecraft.world.item.ItemStack(Ring.BLOOD_BRUSH.get()), new net.minecraft.world.item.ItemStack(Ring.EASEL.get()), new net.minecraft.world.item.ItemStack(Ring.CANVAS_ITEM.get(), 8),
                            new net.minecraft.world.item.ItemStack(Ring.CORRIDOR_PASS.get(), 4), new net.minecraft.world.item.ItemStack(Ring.GALLERY_INVITATION.get(), 4));
                    Ring.suitPieces().forEach(i -> give(p, new net.minecraft.world.item.ItemStack(i.get())));
                    return ok(c, "A Blood Brush, an Easel, Canvases, the suit, passes and invitations.");
                }))
                .then(Fingers.identity("docent", "The Ring Fauvist Docent", Identity.RING, com.slop.projectminecraft.identity.RingKit::tourReady))
                .then(Commands.literal("status").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return ok(c, "Ring: coils " + Membership.coils(p) + (Membership.cracked(p) ? " (cracked)" : "") + ", fails " + Membership.fails(p) + "/"
                            + Membership.FAILS_TO_DIE + ", member pieces " + Membership.pieces(p) + ", wearing the ring " + Membership.wearing(p));
                }))
                .then(Commands.literal("critique").executes(c -> {
                    int n = Critique.hurry(c.getSource().getPlayerOrException());
                    return n == 0 ? no(c, "No signed Canvas of yours is waiting.") : ok(c, n + " critique(s) brought forward: the Students come within a second (stay near the canvas).");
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
                    return ok(c, Corridor.inCorridor(p.level()) ? "The Corridor." : "Back out.");
                }))
                .then(Commands.literal("door").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    net.minecraft.world.phys.HitResult hit = p.pick(6, 1, false);
                    if (!(hit instanceof net.minecraft.world.phys.BlockHitResult b) || hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS)
                        return no(c, "Look at a block face within 6 blocks.");
                    return Corridor.openDoor(p.serverLevel(), b.getBlockPos(), b.getDirection(), p) != null ? ok(c, "A Corridor door, open.") : no(c, "No room for a door there.");
                }))
                .then(Commands.literal("vandal").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int slot = CorridorBuild.wingOf(p.blockPosition());
                    if (!Corridor.inCorridor(p.level()) || slot < 0) return no(c, "Stand in your wing of the Corridor first.");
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
                    String why = RufoHunt.refusal(p);
                    if (why != null) return no(c, Component.translatable(why).getString());
                    RufoHunt.call(p, 1);
                    return ok(c, "Rufo's door opens on you.");
                }))
                .then(Commands.literal("students").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return RingSpawns.pair(p.serverLevel(), p) ? ok(c, "A pair of Students is out nearby.") : no(c, "Nowhere for them to stand there; try again.");
                }))
                .then(Commands.literal("rufo").then(Commands.literal("win").executes(c -> Rufo.win(c.getSource().getPlayerOrException()) ? ok(c, "Rufo falls.") : no(c, "No Rufo near you to beat (ring hunt).")))
                        .then(Commands.argument("move", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests((c, sb) -> net.minecraft.commands.SharedSuggestionProvider.suggest(MOVES, sb)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String m = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "move");
                    if (!MOVES.contains(m)) return no(c, "One of " + String.join(", ", MOVES) + ".");
                    var l = p.serverLevel().getEntitiesOfClass(Rufo.class, p.getBoundingBox().inflate(32), Rufo::isAlive);
                    if (l.isEmpty()) return no(c, "No Rufo within 32 blocks.");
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
}
