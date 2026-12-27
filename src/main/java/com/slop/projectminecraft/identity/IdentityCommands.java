package com.slop.projectminecraft.identity;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.network.MirrorPayload;
import com.slop.projectminecraft.network.Network;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.wildhunt.ErlkingHeathcliff;
import com.slop.projectminecraft.wildhunt.WildHunt;
import com.slop.projectminecraft.wildhunt.WildHuntEvent;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/**
 * Testing and debugging for 1.4 (all under /projectminecraft, op level 2):
 * <ul>
 * <li><b>identity</b> info | unlock [tier] | reset | become wild_hunt|yourself | tier &lt;1-3&gt; | coffin &lt;0-10&gt; | ready |
 * vision | give | terminal | raise | patch reset</li>
 * <li><b>wildhunt</b> info | unlock | start | boss | phase &lt;2|3&gt; | win | stop | done | reset</li>
 * <li><b>vergilius</b> defeated (counts as beaten: met Limbus, the Wild Hunt can find you)</li>
 * <li><b>bus</b> call (no card, no cooldown) | <b>threadrun</b> (here, now, no PE or bus)</li>
 * </ul>
 */
public final class IdentityCommands {
    private IdentityCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("projectminecraft").requires(s -> s.hasPermission(2))
                .then(identity())
                .then(wildhunt())
                .then(com.slop.projectminecraft.middle.MiddleCommands.node())
                .then(com.slop.projectminecraft.thumb.ThumbCommands.node())
                .then(com.slop.projectminecraft.ring.RingCommands.node())
                .then(com.slop.projectminecraft.pinky.PinkyCommands.node())
                .then(com.slop.projectminecraft.index.IndexCommands.node())
                .then(Commands.literal("vergilius").then(Commands.literal("defeated").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    WildHunt.setMetLimbus(p);
                    Enkephalin.get(p.server).markBeaten("vergilius");
                    return ok(c, "Vergilius counts as beaten: you've met Limbus (the Wild Hunt can find you in a storm now).");
                })))
                .then(Commands.literal("bus").then(Commands.literal("call").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return BusCalls.call(p) ? ok(c, "Mephistopheles is on its way.") : fail(c, "The bus couldn't come (already here, or no open sky).");
                })))
                .then(Commands.literal("threadrun").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (ThreadRuns.running(p)) return fail(c, "A Thread run is already going.");
                    ThreadRuns.force(p);
                    return ok(c, "Thread run started here (no PE, no bus).");
                })));
    }

    static int ok(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }

    static int fail(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendFailure(Component.literal(msg));
        return 0;
    }

    static ServerPlayer me(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return c.getSource().getPlayerOrException();
    }

    static void put(ServerPlayer p, java.util.function.Consumer<CompoundTag> edit) {
        CompoundTag t = Identity.data(p).copy();
        edit.accept(t);
        Identity.save(p, t);
        Identity.sync(p);
        WildHuntKit.sync(p);
    }

    static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    // ------------------------------------------------------------------ identity

    static LiteralArgumentBuilder<CommandSourceStack> identity() {
        return Commands.literal("identity")
                .then(Commands.literal("info").executes(c -> {
                    ServerPlayer p = me(c);
                    CompoundTag t = Identity.data(p);
                    return ok(c, "PDA " + t.getBoolean("pda") + ", vision " + t.getBoolean("vision") + ", extracted " + Identity.extracted(p) + ", synced " + Identity.synced(p)
                            + ", wearing " + (Identity.active(p) < 0 ? "yourself" : Identity.IDS[Identity.active(p)]) + ", tier " + WildHuntKit.tier(p)
                            + ", Coffin " + WildHuntKit.coffin(p) + ", eyepatch " + Identity.patchX(p) + "," + Identity.patchY(p)
                            + ", things put away " + t.contains("stash") + ", switch cooldown " + (Identity.cooldownLeft(p) + 19) / 20 + "s");
                }))
                .then(Commands.literal("unlock").executes(c -> unlock(c, 3))
                        .then(Commands.argument("tier", IntegerArgumentType.integer(1, 3)).executes(c -> unlock(c, IntegerArgumentType.getInteger(c, "tier")))))
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = me(c);
                    if (Identity.active(p) >= 0) Identity.kickOut(p);
                    Identity.save(p, new CompoundTag());
                    Identity.sync(p);
                    WildHuntKit.sync(p);
                    return ok(c, "Identity data cleared (no PDA, nothing extracted; you're yourself).");
                }))
                .then(Commands.literal("become")
                        .then(Commands.literal("wild_hunt").executes(c -> become(c, Identity.WILD_HUNT)))
                        .then(Commands.literal("yourself").executes(c -> become(c, -1))))
                .then(Commands.literal("tier").then(Commands.argument("tier", IntegerArgumentType.integer(1, 3)).executes(c -> {
                    int n = IntegerArgumentType.getInteger(c, "tier");
                    put(me(c), t -> t.putInt("tier0", n));
                    return ok(c, "Wild Hunt tier " + n + ".");
                })))
                .then(Commands.literal("coffin").then(Commands.argument("n", IntegerArgumentType.integer(0, WildHuntKit.MAX_COFFIN)).executes(c -> {
                    int n = IntegerArgumentType.getInteger(c, "n");
                    put(me(c), t -> t.putInt("coffin", n));
                    return ok(c, "Coffin " + n + ".");
                })))
                .then(Commands.literal("ready").executes(c -> {
                    ServerPlayer p = me(c);
                    put(p, t -> t.remove("switched"));
                    WildHuntKit.tourReady(p);
                    p.getCooldowns().removeCooldown(ModItems.BUS_CARD.get());
                    return ok(c, "Every cooldown done (skills, switching, the bus card).");
                }))
                .then(Commands.literal("vision").executes(c -> {
                    ServerPlayer p = me(c);
                    Identity.markVision(p);
                    Network.sendTo(p, MirrorPayload.showVision());
                    return ok(c, "The Wild Hunt's mirror (and it counts as seen).");
                }))
                .then(Commands.literal("give").executes(c -> {
                    ServerPlayer p = me(c);
                    give(p, new ItemStack(ModItems.LCB_PDA.get()));
                    give(p, new ItemStack(ModItems.WILD_HUNT_CARD.get()));
                    give(p, new ItemStack(ModItems.BUS_CARD.get()));
                    give(p, new ItemStack(ModItems.WILD_HUNT_THREAD.get(), 8));
                    return ok(c, "Given: LCB-PDA, Wild Hunt card, bus card, 8 Threads.");
                }))
                .then(Commands.literal("terminal").executes(c -> {
                    ServerPlayer p = me(c);
                    BusCalls.ANYWHERE.add(p.getUUID());
                    Identity.openTerminal(p);
                    return ok(c, "Faust's terminal, here (its buttons work without the bus until the server stops).");
                }))
                .then(Commands.literal("raise").executes(c -> {
                    ServerPlayer p = me(c);
                    Mob m = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(8),
                                    e -> e.isAlive() && !e.getTags().contains(WildHuntKit.ALLY) && !(e instanceof com.slop.projectminecraft.wildhunt.Dullahan))
                            .stream().min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
                    if (m == null) return fail(c, "No mob within 8 blocks.");
                    int before = WildHuntKit.coffin(p);
                    put(p, t -> t.putInt("coffin", WildHuntKit.MAX_COFFIN));
                    WildHuntKit.raise(p, m, p.serverLevel());
                    m.discard();
                    put(p, t -> t.putInt("coffin", before));
                    return ok(c, "Raised a ghost of the nearest " + m.getType().toShortString() + " to fight for you (no Coffin spent).");
                }))
                .then(Commands.literal("patch").then(Commands.literal("reset").executes(c -> {
                    Identity.setPatch(me(c), Identity.PATCH_X, Identity.PATCH_Y);
                    return ok(c, "Eyepatch back over the left eye.");
                })));
    }

    static int unlock(CommandContext<CommandSourceStack> c, int tier) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        put(p, t -> {
            t.putBoolean("pda", true);
            t.putBoolean("vision", true);
            t.putInt("extracted", t.getInt("extracted") | 1);
            t.putInt("synced", t.getInt("synced") | 1);
            t.putInt("tier0", tier);
        });
        if (!Identity.carriesPda(p)) give(p, new ItemStack(ModItems.LCB_PDA.get()));
        return ok(c, "Wild Hunt unlocked and synced, tier " + tier + " (press I, or use the PDA).");
    }

    static int become(CommandContext<CommandSourceStack> c, int id) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        if (id >= 0) put(p, t -> t.putInt("synced", t.getInt("synced") | (1 << id)));
        put(p, t -> t.remove("switched"));
        if (!Identity.carriesPda(p)) give(p, new ItemStack(ModItems.LCB_PDA.get()));
        Identity.transform(p, id);
        return ok(c, id < 0 ? "You're yourself." : "You're Wild Hunt.");
    }

    // ------------------------------------------------------------------ the Wild Hunt event

    static LiteralArgumentBuilder<CommandSourceStack> wildhunt() {
        return Commands.literal("wildhunt")
                .then(Commands.literal("info").executes(c -> {
                    ServerPlayer p = me(c);
                    ErlkingHeathcliff b = WildHuntEvent.bossOf(p);
                    return ok(c, "met Limbus " + WildHunt.metLimbus(p) + ", rescue done " + WildHunt.rescueDone(p) + ", event phase " + WildHuntEvent.phaseOf(p)
                            + " (0 placed, 1 greeting, 2 waves, 3 cleared, 4 failed, 5 over, 6 boss, 7 won, -1 none), wave " + WildHuntEvent.waveOf(p)
                            + (b == null ? "" : ", Erlking " + (int) b.getHealth() + "/" + (int) b.getMaxHealth() + " " + b.debugAct()));
                }))
                .then(Commands.literal("unlock").executes(c -> {
                    ServerPlayer p = me(c);
                    WildHunt.setMetLimbus(p);
                    WildHunt.setRescueDone(p, false);
                    return ok(c, "Met Limbus, Wild Hunt not done: it'll come in a storm (or /projectminecraft wildhunt start).");
                }))
                .then(Commands.literal("start").executes(c -> startHunt(c, false)))
                .then(Commands.literal("boss").executes(c -> startHunt(c, true)))
                .then(Commands.literal("phase").then(Commands.argument("phase", IntegerArgumentType.integer(2, 3)).executes(c -> {
                    ErlkingHeathcliff b = WildHuntEvent.bossOf(me(c));
                    if (b == null) return fail(c, "No Erlking in your hunt (use /projectminecraft wildhunt boss).");
                    int ph = IntegerArgumentType.getInteger(c, "phase");
                    b.setHealth(b.getMaxHealth() * (ph == 2 ? 0.74f : 0.34f));
                    return ok(c, "Erlking brought to " + (ph == 2 ? "74% (Dullahan, phase 2)" : "34% (his last patterns)") + ".");
                })))
                .then(Commands.literal("win").executes(c -> {
                    ServerPlayer p = me(c);
                    ErlkingHeathcliff b = WildHuntEvent.bossOf(p);
                    if (b == null) return fail(c, "No Erlking in your hunt.");
                    b.setInvulnerable(false);
                    b.hurt(p.damageSources().playerAttack(p), 100000);
                    return ok(c, "The Erlking falls (the mirror vision, the bus card, Thread).");
                }))
                .then(Commands.literal("stop").executes(c -> {
                    WildHuntEvent.stop(me(c));
                    return ok(c, "Your hunt is cleared away.");
                }))
                .then(Commands.literal("done").executes(c -> {
                    ServerPlayer p = me(c);
                    WildHunt.setRescueDone(p, true);
                    Identity.markVision(p);
                    return ok(c, "Wild Hunt counts as done (and its mirror seen).");
                }))
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = me(c);
                    WildHuntEvent.stop(p);
                    WildHunt.setRescueDone(p, false);
                    return ok(c, "Wild Hunt not done any more: it can come again.");
                }));
    }

    static int startHunt(CommandContext<CommandSourceStack> c, boolean boss) throws CommandSyntaxException {
        ServerPlayer p = me(c);
        WildHuntEvent.stop(p);
        WildHunt.setMetLimbus(p);
        WildHunt.setRescueDone(p, false);
        p.serverLevel().setWeatherParameters(0, 6000, true, true);
        if (!WildHuntEvent.start(p)) return fail(c, "No level, dry spot found 60-80 blocks out: try somewhere flatter.");
        if (boss) WildHuntEvent.skipToHunt(p);
        return ok(c, boss ? "The hunt is here, the waves skipped: the horn, and the Erlking rides in (look for the smoke)."
                : "The broken-down bus and Heathcliff are 60-80 blocks out (look for the smoke).");
    }
}
