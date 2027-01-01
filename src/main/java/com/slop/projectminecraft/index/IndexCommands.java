package com.slop.projectminecraft.index;

import static com.slop.projectminecraft.finger.Fingers.no;
import static com.slop.projectminecraft.finger.Fingers.ok;

import com.slop.projectminecraft.finger.Fingers;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.IndexSlips;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.slop.projectminecraft.index.PrescriptTracker.Live;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;

/** /projectminecraft index ...: for trying the Index out ({@link #HELP} has all of it; index help lists it in chat, each one there to click). */
public final class IndexCommands {
    private IndexCommands() {}

    /** What there is, and what it does; "" starts another heading. */
    private static final String[][] HELP = {
            {"", "You and the Index"},
            {"status", "where you stand, and what the open Prescript really asks"},
            {"grace <0-9>", "your Grace"},
            {"karma <0-100>", "your Karma (a level every 20)"},
            {"obeyed <n>", "how many you've obeyed (5, and 9 Grace: you're sent down; 3, 10, 25: the cloak)"},
            {"reset", "the Index has never heard of you"},
            {"", "Prescripts (blindfold on)"},
            {"prescript [kind]", "one now: plain, muddled, cryptic, unreadable, atonement, forged"},
            {"come <way>", "the next one, by chest, fish, door, zombie, villager or yan"},
            {"obey", "the open one is done"},
            {"fail", "the open one isn't"},
            {"sample <1-40>", "that many, in chat, to read"},
            {"", "Its people"},
            {"proselyte", "a lone one, with a favour to ask"},
            {"procession [errand]", "a Proxy and Proselytes out walking; about you: bow, stare, gift, blow, words"},
            {"collect", "three come for what you owe"},
            {"hunt [who]", "the Proxies come for you: esther, hubert, gloria, or all"},
            {"", "The loom"},
            {"loom", "down to it, or back up"},
            {"loom slip", "the slip that leads down"},
            {"loom again", "you've never met him"},
            {"yan", "straight to the fight"},
            {"yan win", "he's beaten, and it was you"},
            {"", "The Index Messenger"},
            {"messenger [1-3]", "be it, at that tier"},
            {"messenger grace <0-9>", "its own Grace"},
            {"messenger karma <0-50>", "its own Karma"},
            {"messenger slip <which>", "that slip, now"},
            {"messenger distort", "distorted, now"},
            {"messenger distort ready", "the wait for the next is over"}};

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        String[] kinds = {"plain", "muddled", "cryptic", "unreadable", "atonement", "forged", "friend"};
        return Fingers.node("index", HELP)
                .then(Commands.literal("status").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Live l = PrescriptTracker.live(p);
                    return ok(c, "Index: " + (IndexData.member(p) ? "a member" : "not a member") + ", Grace " + IndexData.grace(p) + ", Karma " + IndexData.karma(p) + " (level " + Karma.level(p) + "), obeyed "
                            + IndexData.obeyed(p) + ", failed " + IndexData.failed(p) + "; " + (l.open == null ? l.way != null ? "one is due (" + l.way + ")" : "next in " + IndexData.data(p).getInt("next") / 20 + "s"
                            : l.open.kind + ": " + PrescriptGrammar.plain(l.open) + " Step " + (l.open.at + 1) + " at " + (int) l.open.progress + " of "
                            + (l.open.step() == null ? "-" : (int) l.open.step().goal()) + ", " + (l.read ? PrescriptGrammar.limitWords(l.open.left) + " or less left (" + l.open.left / 20 + "s)" : "unread")));
                }))
                .then(Commands.literal("prescript").executes(c -> now(c, "")).then(Commands.argument("kind", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(kinds, b))
                        .executes(c -> now(c, StringArgumentType.getString(c, "kind")))))
                .then(Commands.literal("come").then(Commands.argument("way", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Members.WAYS, b)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String way = StringArgumentType.getString(c, "way");
                    if (!Arrays.asList(Members.WAYS).contains(way)) return no(c, "One of " + String.join(", ", Members.WAYS) + ".");
                    if (!Blindfold.worn(p)) return no(c, "Put the blindfold on first.");
                    Live l = PrescriptTracker.live(p);
                    if (l.open != null) return no(c, "There's one open already (index obey or index fail ends it).");
                    Members.due(p, l, way);
                    return ok(c, "The next comes by way of: " + way + ".");
                })))
                .then(Commands.literal("obey").executes(c -> end(c, Prescript.State.OBEYED)))
                .then(Commands.literal("fail").executes(c -> end(c, Prescript.State.FAILED)))
                .then(Commands.literal("karma").then(Commands.argument("n", IntegerArgumentType.integer(0, IndexData.MOST_KARMA)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Karma.set(p, IntegerArgumentType.getInteger(c, "n"));
                    return ok(c, "Karma " + IndexData.karma(p) + " (level " + Karma.level(p) + ").");
                })))
                .then(Commands.literal("grace").then(Commands.argument("n", IntegerArgumentType.integer(0, IndexData.MOST_GRACE)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    IndexData.setGrace(p, IntegerArgumentType.getInteger(c, "n"));
                    return ok(c, "Grace " + IndexData.grace(p) + ".");
                })))
                .then(Commands.literal("obeyed").then(Commands.argument("n", IntegerArgumentType.integer(0, 10000)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    IndexData.edit(p, t -> t.putInt("obeyed", IntegerArgumentType.getInteger(c, "n")));
                    IndexData.show(p);
                    return ok(c, "Obeyed " + IndexData.obeyed(p) + " (cloak " + IndexData.cloak(p) + " of 3).");
                })))
                .then(Commands.literal("yan").executes(c -> Loom.fight(c.getSource().getPlayerOrException()) ? ok(c, "Yan won't talk first.") : no(c, "He's at it already."))
                        .then(Commands.literal("win").executes(c -> Loom.win(c.getSource().getPlayerOrException()) ? ok(c, "The padlock opens.") : no(c, "There's no fight to win just now (index yan)."))))
                .then(Commands.literal("proselyte").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Proselyte q = IndexSpawns.lone(p.serverLevel(), p, 8);
                    return q == null ? no(c, "Nowhere for one to stand.") : ok(c, "A lone Proselyte, at " + q.blockPosition().toShortString() + ".");
                }))
                .then(Commands.literal("collect").executes(c -> {
                    int n = Karma.collect(c.getSource().getPlayerOrException(), 3);
                    return n == 0 ? no(c, "Nowhere for them to stand.") : ok(c, n + " Proselytes come to collect.");
                }))
                .then(Commands.literal("hunt").executes(c -> hunt(c, "")).then(Commands.argument("who", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Proxy.WHO, b))
                        .executes(c -> hunt(c, StringArgumentType.getString(c, "who")))))
                .then(Commands.literal("procession").executes(c -> walk(c, "")).then(Commands.argument("errand", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(Procession.NAMES, b))
                        .executes(c -> walk(c, StringArgumentType.getString(c, "errand")))))
                .then(Commands.literal("loom").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (Loom.in(p.level())) Loom.leave(p);
                    else Loom.enter(p, p.getUUID(), p.position());
                    return 1;
                }).then(Commands.literal("slip").executes(c -> {
                    Loom.send(c.getSource().getPlayerOrException());
                    return 1;
                })).then(Commands.literal("again").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    IndexData.edit(p, t -> {
                        t.remove("yan_beaten");
                        t.remove("stamped");
                        t.remove("loom_heard");
                    });
                    return ok(c, "Yan doesn't remember you.");
                })))
                .then(Commands.literal("sample").then(Commands.argument("n", IntegerArgumentType.integer(1, 40)).executes(c -> {
                    PrescriptGrammar.Ctx ctx = Reading.ctx(c.getSource().getPlayerOrException());
                    for (int i = 0; i < IntegerArgumentType.getInteger(c, "n"); i++) ok(c, (i + 1) + ". " + PrescriptGrammar.write(Members.DICE, ctx).text.replace('\n', ' '));
                    return 1;
                })))
                .then(Commands.literal("messenger").executes(c -> messenger(c, 1)).then(Commands.argument("tier", IntegerArgumentType.integer(1, 3)).executes(c -> messenger(c, IntegerArgumentType.getInteger(c, "tier"))))
                        .then(Commands.literal("grace").then(Commands.argument("n", IntegerArgumentType.integer(0, IndexSlips.GRACE)).executes(c -> {
                            IndexSlips.set(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "n"), -1);
                            return ok(c, "The Messenger's Grace: " + IntegerArgumentType.getInteger(c, "n") + ".");
                        })))
                        .then(Commands.literal("karma").then(Commands.argument("n", IntegerArgumentType.integer(0, IndexSlips.KARMA)).executes(c -> {
                            IndexSlips.set(c.getSource().getPlayerOrException(), -1, IntegerArgumentType.getInteger(c, "n"));
                            return ok(c, "The Messenger's Karma: " + IntegerArgumentType.getInteger(c, "n") + ".");
                        })))
                        .then(Commands.literal("distort").executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            messenger(c, 3);
                            if (Identity.active(p) != Identity.INDEX || com.slop.projectminecraft.identity.DistortForm.on(p)) return 0;
                            com.slop.projectminecraft.identity.DistortForm.begin(p);
                            return 1;
                        }).then(Commands.literal("ready").executes(c -> {
                            com.slop.projectminecraft.identity.DistortForm.rested(c.getSource().getPlayerOrException());
                            return ok(c, "The Distortion can come again.");
                        })))
                        .then(Commands.literal("slip").then(Commands.argument("which", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(IndexSlips.KINDS, b)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            int k = Arrays.asList(IndexSlips.KINDS).indexOf(StringArgumentType.getString(c, "which"));
                            if (k < 0) return no(c, "One of " + String.join(", ", IndexSlips.KINDS) + ".");
                            if (Identity.active(p) != Identity.INDEX) return no(c, "Be the Messenger first (index messenger).");
                            IndexSlips.write(p, k);
                            return 1;
                        }))))
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    HuntDirector.callOff(p);
                    Choices.OFFERED.remove(p.getUUID());
                    PrescriptTracker.LIVE.remove(p.getUUID());
                    p.setData(IndexData.DATA, new net.minecraft.nbt.CompoundTag());
                    IndexData.show(p);
                    return ok(c, "The Index has never heard of you.");
                }));
    }

    /** The Index Messenger synced and worn now, at {@code tier}. */
    private static int messenger(CommandContext<CommandSourceStack> c, int tier) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        final int id = Identity.INDEX;
        var t = p.getData(Identity.DATA).copy();
        t.putBoolean("pda", true);
        p.setData(Identity.DATA, t);
        var pda = com.slop.projectminecraft.registry.ModItems.LCB_PDA.get();
        if (p.getInventory().countItem(pda) == 0) p.getInventory().add(new net.minecraft.world.item.ItemStack(pda));
        Identity.markVision(p, id);
        Identity.syncCard(p, new net.minecraft.world.item.ItemStack(Index.INDEX_CARD.get()), id);
        if (Identity.active(p) != id) Identity.transform(p, id);
        com.slop.projectminecraft.identity.IndexKit.tourTier(p, tier);
        return ok(c, "The Index Messenger, uptie " + tier + (Identity.active(p) == id ? "." : ": synced, but couldn't be worn right now."));
    }

    /** Those due (or the one named, or all three) come now. */
    private static int hunt(CommandContext<CommandSourceStack> c, String who) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        int i = Arrays.asList(Proxy.WHO).indexOf(who);
        if (i < 0 && !who.isEmpty()) return no(c, "One of " + String.join(", ", Proxy.WHO) + ".");
        int n = HuntDirector.send(p, i >= 0 ? 1 << i : Karma.level(p) >= 4 ? HuntDirector.due(p) : 7);
        return n == 0 ? no(c, "Nowhere for them to stand.") : ok(c, n + " come for you" + (p.isCreative() ? " (they only fight you in Survival)." : "."));
    }

    /** A walk, close by; with orders about you, if one's named. */
    private static int walk(CommandContext<CommandSourceStack> c, String errand) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        int i = Arrays.asList(Procession.NAMES).indexOf(errand);
        if (i < 0 && !errand.isEmpty()) return no(c, "One of " + String.join(", ", Procession.NAMES) + ".");
        Proxy x = Procession.send(p.serverLevel(), p, p.getRandom().nextInt(3), errand.isEmpty() ? 24 : 10, 6);
        if (x != null && i >= 0) x.walk.start(x, p, i);
        return x == null ? no(c, "Nowhere for them to walk.") : ok(c, "Proxy " + x.who + " and " + x.walk.file.size() + " Proselytes, at " + x.blockPosition().toShortString() + (!IndexSpawns.about(p.serverLevel(), p.blockPosition()) ? " (by day, away from villages, they go at once)." : "."));
    }

    private static int now(CommandContext<CommandSourceStack> c, String kind) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!Blindfold.worn(p)) return no(c, "Put the blindfold on first.");
        Live l = PrescriptTracker.live(p);
        if (l.open != null) return no(c, "There's one open already (index obey or index fail ends it).");
        PrescriptGrammar.Ctx x = Reading.ctx(p);
        Prescript q = switch (kind) {
            case "" -> PrescriptGrammar.write(Members.DICE, x);
            case "atonement" -> PrescriptGrammar.write(Members.DICE, x, Prescript.Kind.PLAIN, 3, true, false);
            case "friend" -> PrescriptGrammar.about(Members.DICE, x);
            case "forged" -> PrescriptGrammar.write(Members.DICE, x, Prescript.Kind.PLAIN, 1, false, true);
            case "plain", "muddled", "cryptic", "unreadable" -> PrescriptGrammar.write(Members.DICE, x, Prescript.Kind.valueOf(kind.toUpperCase(Locale.ROOT)), 0, false, false);
            default -> null;
        };
        if (q == null) return no(c, kind.equals("friend") ? "There's nobody near enough to be told about." : "plain, muddled, cryptic, unreadable, atonement, forged or friend.");
        Members.give(p, l, q, "hand", null);
        return 1;
    }

    private static int end(CommandContext<CommandSourceStack> c, Prescript.State s) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Live l = PrescriptTracker.live(p);
        if (l.open == null) return no(c, "There's none open.");
        l.open.state = s;
        Members.settle(p, l);
        return ok(c, s + ".");
    }
}
