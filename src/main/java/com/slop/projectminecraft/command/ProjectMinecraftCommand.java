package com.slop.projectminecraft.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.arsenal.ClawServer;
import net.minecraft.commands.SharedSuggestionProvider;
import com.slop.projectminecraft.arsenal.GladiusServer;
import com.slop.projectminecraft.arsenal.GloveServer;
import com.slop.projectminecraft.registry.ModItems;
import java.util.Collection;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /projectminecraft cooldowns [players] (operators): everything of the mod's ready again, for the players given (or
 * yourself): the gloves' weapons, the Handmade Claw's serums, the gladius's skills and its E.G.O skills, and the item
 * cooldowns (the E.G.O weapons, the book, the invitation).
 * <p>For testing the abnormalities without doing the work:
 * <ul>
 * <li>/projectminecraft observation &lt;abno&gt; [0-4]: shows or sets its observation level (as the works done on it);</li>
 * <li>/projectminecraft enkephalin [set &lt;n&gt; | add &lt;n&gt; | fill]: shows or changes the world's PE (every tank follows);</li>
 * <li>/projectminecraft suppressed &lt;abno&gt; true|false: whether it counts as suppressed once (for its display egg).</li>
 * </ul>
 */
public final class ProjectMinecraftCommand {
    private ProjectMinecraftCommand() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
        com.slop.projectminecraft.identity.IdentityCommands.register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("projectminecraft").requires(s -> s.hasPermission(2))
                .then(Commands.literal("smokewar").executes(c -> {
                    // lays a Smoke War Front down centred where you stand (testing): the war's sky comes on inside it
                    var p = c.getSource().getPlayerOrException();
                    var centre = com.slop.projectminecraft.warzone.WarzoneServer.place(p.serverLevel(), p.blockPosition());
                    c.getSource().sendSuccess(() -> Component.literal("Smoke War Front laid down at " + centre.toShortString()
                            + ". He waits on the mound in the middle."), true);
                    return 1;
                }))
                .then(Commands.literal("siltreef").executes(c -> {
                    // raises a Siltcurrent Reef out of the sea centred where you stand (testing): the abyss comes on round it
                    var p = c.getSource().getPlayerOrException();
                    var centre = com.slop.projectminecraft.siltcurrent.SiltServer.place(p.serverLevel(), p.blockPosition());
                    c.getSource().sendSuccess(() -> Component.literal("Siltcurrent Reef raised at " + centre.toShortString() + "."), true);
                    return 1;
                }))
                .then(Commands.literal("toadcave").executes(c -> {
                    // carves a Blubbering Toad's cave under where you stand (testing): its tunnel comes up beside you
                    var p = c.getSource().getPlayerOrException();
                    var cave = com.slop.projectminecraft.toad.ToadServer.place(p.serverLevel(), p.blockPosition());
                    if (cave == null) {
                        c.getSource().sendFailure(Component.literal("The land here won't hold the toad's cave (it needs dry land over it)."));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.literal("The toad's cave lies under " + cave.centre().toShortString()
                            + "; its tunnel comes up at " + cave.entrance().toShortString() + "."), true);
                    return 1;
                }))
                .then(Commands.literal("cooldowns")
                        .executes(c -> reset(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(c -> reset(c.getSource(), EntityArgument.getPlayers(c, "players")))))
                // testing the abnormalities without the work: observation level, the world's PE, suppressed once
                .then(Commands.literal("observation")
                        .then(Commands.argument("abno", StringArgumentType.word()).suggests(ABNOS)
                                .executes(c -> observation(c.getSource(), StringArgumentType.getString(c, "abno"), -1))
                                .then(Commands.argument("level", IntegerArgumentType.integer(0, 4))
                                        .executes(c -> observation(c.getSource(), StringArgumentType.getString(c, "abno"), IntegerArgumentType.getInteger(c, "level"))))))
                .then(Commands.literal("enkephalin")
                        .executes(c -> enkephalin(c.getSource(), 0, false))
                        .then(Commands.literal("set").then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                .executes(c -> enkephalin(c.getSource(), IntegerArgumentType.getInteger(c, "amount"), true))))
                        .then(Commands.literal("add").then(Commands.argument("amount", IntegerArgumentType.integer())
                                .executes(c -> enkephalin(c.getSource(), IntegerArgumentType.getInteger(c, "amount"), false))))
                        .then(Commands.literal("fill").executes(c -> enkephalin(c.getSource(), Enkephalin.capacity(), true))))
                .then(Commands.literal("suppressed")
                        .then(Commands.argument("abno", StringArgumentType.word()).suggests(ABNOS)
                                .then(Commands.argument("value", BoolArgumentType.bool())
                                        .executes(c -> suppressed(c.getSource(), StringArgumentType.getString(c, "abno"), BoolArgumentType.getBool(c, "value")))))));
    }

    /** The abnormalities with a containment unit or E.G.O to extract. */
    static final SuggestionProvider<CommandSourceStack> ABNOS = (c, b) -> {
        java.util.Set<String> ids = new java.util.TreeSet<>(List.of("freischutz"));
        for (var r : com.slop.projectminecraft.abno.ExtractionRecipes.all()) if (!r.abno().isEmpty()) ids.add(r.abno());
        return SharedSuggestionProvider.suggest(ids, b);
    };

    static int observation(CommandSourceStack src, String abno, int level) {
        Enkephalin e = Enkephalin.get(src.getServer());
        if (level >= 0) e.setObservation(abno, level);
        int now = e.observation(abno), works = e.works(abno);
        src.sendSuccess(() -> Component.literal((level >= 0 ? "Set " : "") + abno + ": observation Lv " + now + " (" + works + " works done)"), level >= 0);
        return now;
    }

    static int enkephalin(CommandSourceStack src, int amount, boolean set) {
        Enkephalin e = Enkephalin.get(src.getServer());
        if (set) e.add(src.getServer(), amount - e.amount());
        else if (amount != 0) e.add(src.getServer(), amount);
        int now = e.amount();
        boolean changed = set || amount != 0;
        src.sendSuccess(() -> Component.literal("Enkephalin in the tanks: " + now + " / " + Enkephalin.capacity() + " PE"), changed);
        return now;
    }

    static int suppressed(CommandSourceStack src, String abno, boolean value) {
        Enkephalin.get(src.getServer()).setBeaten(abno, value);
        src.sendSuccess(() -> Component.literal(abno + (value ? " counts as suppressed once (its display egg can be extracted)" : " no longer counts as suppressed")), true);
        return 1;
    }

    static int reset(CommandSourceStack src, Collection<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            GloveServer.resetCooldowns(p);
            ClawServer.resetCooldowns(p);
            GladiusServer.resetCooldowns(p);
            for (var item : ModItems.ITEMS.getEntries()) p.getCooldowns().removeCooldown(item.get());
        }
        int n = players.size();
        src.sendSuccess(() -> n == 1 ? Component.translatable("commands.projectminecraft.cooldowns.one", players.iterator().next().getDisplayName())
                : Component.translatable("commands.projectminecraft.cooldowns.many", n), true);
        return n;
    }
}
