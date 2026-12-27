package com.slop.projectminecraft.pinky;

import static com.slop.projectminecraft.finger.Fingers.give;
import static com.slop.projectminecraft.finger.Fingers.no;
import static com.slop.projectminecraft.finger.Fingers.ok;

import com.slop.projectminecraft.finger.Fingers;
import com.slop.projectminecraft.identity.Identity;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

/** /projectminecraft pinky ...: for trying it out ({@link #HELP} has all of it; pinky help lists it in chat, each one there to click). */
public final class PinkyCommands {
    private PinkyCommands() {}

    static final java.util.List<String> MOVES = java.util.List.of("question", "answer", "thunder", "impropriety", "mao", "ask_again", "ripple", "heed", "deluge", "answer_me", "form", "roaring", "entrance", "step", "yield");

    /** What there is, and what it does; "" starts another heading. */
    static final String[][] HELP = {
            {"", "You and the Pinky"},
            {"status", "what they know of you"},
            {"notice <0|1>", "they've noticed you, or not"},
            {"reset", "the Pinky has never heard of you"},
            {"", "The hares"},
            {"hares", "three shadow you"},
            {"ambush", "two on you, now"},
            {"orders", "the orders they carry"},
            {"", "The new teacher"},
            {"residence here", "he lives here"},
            {"residence find", "he lives in the nearest village"},
            {"residence tp", "go there"},
            {"residence clear", "nowhere yet: the next orders choose"},
            {"scholar", "he's there now, in his robes"},
            {"", "Jia Qiu"},
            {"qiu", "he comes to hear your answer"},
            {"qiu win", "he yields to you"},
            {"qiu move <name>", "one of his moves (Tab lists them)"},
            {"rupture <potency> <count>", "Rupture, on you"},
            {"rites <n>", "each Deathrite, on you"},
            {"", "What he leaves"},
            {"gear", "the staff, the bolus and 4 Questions"},
            {"bolus", "how it's grown in you"},
            {"bolus eaten <0|1>", "it's in you, or not"},
            {"virtue <zhi|yong|ren> <0-100>", "a virtue"},
            {"", "The Lord of Hongyuan"},
            {"lord [1-3]", "the ID, worn, at that uptie"},
            {"lord ready", "its skills are off cooldown"},
            {"lord contamination <n>", "2: the Carve in petals"},
    };

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Fingers.node("pinky", HELP)
                .then(Commands.literal("status").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    BlockPos v = Residence.village(p.server);
                    return ok(c, "Pinky: noticed " + PinkyData.noticed(p) + ", orders read " + PinkyData.orders(p) + ", found " + PinkyData.found(p)
                            + " (visits " + PinkyData.visits(p) + ", answers '" + PinkyData.answers(p) + "'), beaten " + PinkyData.beaten(p)
                            + "; residence " + (v == null ? "not chosen" : v.getX() + ", " + v.getZ()));
                }))
                .then(Commands.literal("notice").then(Commands.argument("on", IntegerArgumentType.integer(0, 1)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    PinkyData.setNoticed(p, IntegerArgumentType.getInteger(c, "on") == 1);
                    return ok(c, "Noticed: " + PinkyData.noticed(p) + ".");
                })))
                .then(Commands.literal("hares").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = PinkySpawns.pack(p.serverLevel(), p, 3, 20, false);
                    return n == 0 ? no(c, "Nowhere for them to stand.") : ok(c, n + " hare(s) shadowing you (they strike after " + MaoHare.AMBUSH_AFTER / 20 + "s, or if you come within 7 blocks).");
                }))
                .then(Commands.literal("ambush").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = PinkySpawns.pack(p.serverLevel(), p, 2, 8, true);
                    return n == 0 ? no(c, "Nowhere for them to stand.") : ok(c, n + " hare(s) on you now.");
                }))
                .then(Commands.literal("orders").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    BlockPos v = Residence.ensure(p.serverLevel(), p.blockPosition());
                    if (!p.getInventory().add(Pinky.orders(v))) p.drop(Pinky.orders(v), false);
                    return ok(c, "Orders naming the village at " + v.getX() + ", " + v.getZ() + ".");
                }))
                .then(Commands.literal("residence")
                        .then(Commands.literal("here").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            Residence.set(p.server, p.blockPosition());
                            return ok(c, "The residence is here now.");
                        }))
                        .then(Commands.literal("find").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            Residence.set(p.server, null);
                            BlockPos v = Residence.ensure(p.serverLevel(), p.blockPosition());
                            return ok(c, "The residence is the village at " + v.getX() + ", " + v.getZ() + ".");
                        }))
                        .then(Commands.literal("tp").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            BlockPos v = Residence.village(p.server);
                            if (v == null) return no(c, "No residence yet.");
                            var ow = p.server.overworld();
                            ow.getChunk(v);
                            BlockPos top = ow.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, v);
                            p.teleportTo(ow, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, p.getYRot(), p.getXRot());
                            return ok(c, "At the residence.");
                        }))
                        .then(Commands.literal("clear").executes(c -> {
                            Residence.set(c.getSource().getServer(), null);
                            return ok(c, "Residence cleared: the next orders choose again.");
                        })))
                .then(Commands.literal("scholar").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    var ow = p.server.overworld();
                    BlockPos v = Residence.village(p.server);
                    if (v == null || p.level() != ow) {
                        Residence.set(p.server, p.blockPosition());
                        v = p.blockPosition();
                    }
                    JiaQiuScholar old = Residence.scholar(ow, v);
                    if (old != null) old.discard();
                    JiaQiuScholar s = Residence.spawnScholar(ow, v);
                    return s == null ? no(c, "Couldn't place him (not loaded?).") : ok(c, "The new teacher is at " + s.blockPosition().toShortString() + ".");
                }))
                .then(Commands.literal("rupture").then(Commands.argument("potency", IntegerArgumentType.integer(1, PinkyEffects.MAX_POTENCY))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, PinkyEffects.MAX_COUNT)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            PinkyEffects.rupture(p, IntegerArgumentType.getInteger(c, "potency"), IntegerArgumentType.getInteger(c, "count"));
                            return ok(c, "Rupture " + PinkyEffects.potency(p) + " x" + PinkyEffects.count(p) + " on you.");
                        }))))
                .then(Commands.literal("qiu").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    JiaQiu q = Pinky.call(p.serverLevel(), p);
                    return q == null ? no(c, "He's already about.") : ok(c, "Jia Qiu comes to hear your answer.");
                }).then(Commands.literal("win").executes(c -> JiaQiu.win(c.getSource().getPlayerOrException()) ? ok(c, "Jia Qiu yields to you.") : no(c, "No Jia Qiu near you to beat (pinky qiu).")))
                        .then(Commands.literal("move").then(Commands.argument("name", StringArgumentType.word()).suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(MOVES, b)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    var qs = p.serverLevel().getEntitiesOfClass(JiaQiu.class, p.getBoundingBox().inflate(48));
                    if (qs.isEmpty()) return no(c, "No Jia Qiu near.");
                    String m = StringArgumentType.getString(c, "name");
                    if (!MOVES.contains(m)) return no(c, "One of " + String.join(", ", MOVES) + ".");
                    qs.get(0).force(m, p);
                    return ok(c, "Jia Qiu: " + m + " (" + qs.get(0).act() + "). He'll only do what he's told now.");
                }))))
                .then(Commands.literal("rites").then(Commands.argument("n", IntegerArgumentType.integer(1, PinkyEffects.MAX_RITE)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = IntegerArgumentType.getInteger(c, "n");
                    PinkyEffects.rite(p, PinkyEffects.HALT, n);
                    PinkyEffects.rite(p, PinkyEffects.IMPEDE, n);
                    PinkyEffects.rite(p, PinkyEffects.WANE, n);
                    return ok(c, "Deathrites on you: " + PinkyEffects.rites(p) + ".");
                })))
                .then(Commands.literal("bolus").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return ok(c, "Jin Gang: " + (JinGang.eaten(p) ? "tier " + JinGang.tier(p) : "not eaten") + ", Zhi " + JinGang.virtue(p, "zhi") + " Yong "
                            + JinGang.virtue(p, "yong") + " Ren " + JinGang.virtue(p, "ren") + ".");
                }).then(Commands.literal("eaten").then(Commands.argument("on", IntegerArgumentType.integer(0, 1)).executes(c -> {
                    JinGang.setEaten(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "on") == 1);
                    return ok(c, "Jin Gang eaten: " + (IntegerArgumentType.getInteger(c, "on") == 1) + ".");
                }))))
                .then(Commands.literal("virtue").then(Commands.argument("which", StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(JinGang.VIRTUES, b))
                        .then(Commands.argument("n", IntegerArgumentType.integer(0, JinGang.CAP)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            String v = StringArgumentType.getString(c, "which");
                            if (!java.util.Arrays.asList(JinGang.VIRTUES).contains(v)) return no(c, "zhi, yong or ren.");
                            JinGang.set(p, v, IntegerArgumentType.getInteger(c, "n"));
                            return ok(c, v + " " + JinGang.virtue(p, v) + "; Jin Gang tier " + JinGang.tier(p) + ".");
                        }))))
                .then(Fingers.identity("lord", "The Lord of Hongyuan", Identity.PINKY, com.slop.projectminecraft.identity.PinkyKit::tourReady)
                        .then(Commands.literal("contamination").then(Commands.argument("n", IntegerArgumentType.integer(0, 10)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            if (Identity.active(p) != Identity.PINKY) return no(c, "Be the Lord first (pinky lord).");
                            com.slop.projectminecraft.identity.PinkyKit.tourContamination(p, IntegerArgumentType.getInteger(c, "n"));
                            return ok(c, "Bolus Contamination " + com.slop.projectminecraft.identity.PinkyKit.contamination(p) + ".");
                        }))))
                .then(Commands.literal("gear").executes(c -> {
                    give(c.getSource().getPlayerOrException(), new net.minecraft.world.item.ItemStack(Pinky.TIANGANG_STAFF.get()), new net.minecraft.world.item.ItemStack(Pinky.JIN_GANG_BOLUS.get()),
                            new net.minecraft.world.item.ItemStack(Pinky.UNANSWERED_QUESTION.get(), 4));
                    return ok(c, "The staff, the bolus and 4 Unanswered Questions.");
                }))
                .then(Commands.literal("reset").executes(c -> {
                    PinkyData.reset(c.getSource().getPlayerOrException());
                    return ok(c, "Pinky standing wiped.");
                }));
    }
}
