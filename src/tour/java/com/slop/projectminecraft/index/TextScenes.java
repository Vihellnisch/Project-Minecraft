package com.slop.projectminecraft.index;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.identity.Identity;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** The tour of what's written: every tooltip, every command (what it answers, too), every advancement given by what it's for. */
public final class TextScenes {
    private TextScenes() {}

    public static final int LENGTH = 4000;
    static final String[] ALL = {"root", "favour", "worn", "obeyed", "unreadable", "cloak", "grace", "torn", "noticed", "atoned", "proxy", "pattern", "three", "loom", "yan", "again", "forged", "messenger", "lock",
            "distort"};
    private static boolean done;
    private static int part, since;

    public static boolean over() {
        return done;
    }

    static void check(String what, boolean ok) {
        IndexScenes.check(what, ok);
    }

    static boolean has(ServerPlayer p, String n) {
        var a = p.server.getAdvancements().get(ProjectMinecraft.id("index/" + n));
        return a != null && p.getAdvancements().getOrStartProgress(a).isDone();
    }

    /** Which they have, for the log. */
    public static String got(ServerPlayer p) {
        return String.join(" ", java.util.Arrays.stream(ALL).filter(n -> has(p, n)).toList());
    }

    static void only(ServerPlayer p, String n, String... before) {
        check(n + " given, by what it's for", has(p, n) && java.util.Arrays.stream(before).noneMatch(b -> has(p, b)));
    }

    static void run(ServerPlayer p, boolean works, String c) {
        int n;
        String said = "";
        try {
            n = p.server.getCommands().getDispatcher().execute("projectminecraft index" + c, p.createCommandSourceStack().withPermission(2));
        } catch (Exception e) {
            n = 0;
            said = " (" + e + ")";
        }
        check("/index" + c + (works ? "" : " is refused") + said, n > 0 == works);
    }

    static void quiet(ServerPlayer p) {
        IndexScenes.none(p);
        p.serverLevel().getEntitiesOfClass(IndexMob.class, p.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    static void step(int to) {
        part = to;
        since = 0;
    }

    public static void run(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (done) return;
        int t = since++;
        switch (part) {
            case 0 -> before(mc, server, t, shot);
            case 1 -> commands(mc, server, t, shot);
            case 2 -> hunted(server, t, shot);
            case 3, 4 -> yan(server, t, shot);
            case 5 -> after(mc, server, t, shot);
            default -> tab(mc, server, t, shot);
        }
    }

    // ------------------------------------------------------------------ up to the blindfold; the tooltips

    private static void before(Minecraft mc, MinecraftServer server, int t, Consumer<String> shot) {
        if (t == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            p.setData(IndexData.DATA, new net.minecraft.nbt.CompoundTag());
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withSuppressedOutput(), "advancement revoke @s everything");
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            p.setHealth(400);
        });
        if (t == 10) IndexScenes.on(server, p -> {
            check("none to begin with: " + got(p), got(p).isEmpty());
            p.getInventory().add(new ItemStack(Index.BLINDFOLD.get()));
        });
        if (t == 20) IndexScenes.on(server, p -> {
            only(p, "root", "worn");
            PrescriptTracker.Live l = PrescriptTracker.live(p);
            l.open = new Prescript(7, Prescript.Kind.PLAIN, "Leap.", List.of(IndexScenes.easy()), "", 2000, 1, false, false, false);
            l.helping = UUID.randomUUID();
            l.open.state = Prescript.State.OBEYED;
            Members.settle(p, l);
            only(p, "favour", "worn", "obeyed");
            p.getInventory().clearContent();
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
        });
        if (t == 50) IndexScenes.on(server, p -> {
            only(p, "worn", "obeyed", "noticed");
            quiet(p);
        });
        if (t == 56) mc.setScreen(new AdvancementsScreen(mc.player.connection.getAdvancements()));
        if (t == 66) shot.accept("tab_early");
        if (t == 68) IndexScenes.on(server, p -> {
            run(p, true, " grace 6");
            run(p, true, " karma 20");
            only(p, "noticed", "pattern", "grace");
        });
        if (t == 90) {
            ItemStack open = Slip.of(new Prescript(7, Prescript.Kind.PLAIN, "Leap.", List.of(IndexScenes.easy()), "", 6000, 1, false, false, false));
            mc.setScreen(new Tips(List.of(List.of(new ItemStack(Index.BLINDFOLD.get()), open, Slip.of(1, "", "", Slip.STAMPED, false), Slip.of(1, "", "", Slip.RUN, false), Slip.notice(""), Slip.down("You")),
                    List.of(new ItemStack(Index.LOCKED_GREATSWORD.get()), new ItemStack(Index.FORGERS_STAMP.get()), new ItemStack(Index.UNSENT_PRESCRIPT.get()), new ItemStack(Index.INDEX_THREAD.get()),
                            new ItemStack(Index.INDEX_CARD.get())))));
        }
        if (t == 100) shot.accept("tooltips");
        if (t == 102) {
            mc.setScreen(null);
            step(1);
        }
    }

    /** Every tooltip as the game draws it, one under the other. */
    private static final class Tips extends Screen {
        final List<List<ItemStack>> columns;

        Tips(List<List<ItemStack>> columns) {
            super(Component.literal("tips"));
            this.columns = columns;
        }

        @Override
        public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
            g.fill(0, 0, width, height, 0xFF4A4A4A);
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float partial) {
            super.render(g, mx, my, partial);
            float s = 0.62f;
            minecraft.getToasts().clear();
            g.pose().pushPose();
            g.pose().scale(s, s, 1);
            for (int c = 0; c < columns.size(); c++) {
                int y = 22, x = 4 + c * (int) (width / s / 2);
                for (ItemStack i : columns.get(c)) {
                    g.renderItem(i, x, y - 14);
                    // (straight lines: placed by the screen's real size, a scaled one would be pushed about)
                    List<Component> l = getTooltipFromItem(minecraft, i);
                    int wide = l.stream().mapToInt(font::width).max().orElse(0);
                    g.fill(x + 18, y - 16, x + 26 + wide, y - 10 + l.size() * 10, 0xF0100010);
                    for (int n = 0; n < l.size(); n++) g.drawString(font, l.get(n), x + 22, y - 12 + n * 10, -1);
                    y += l.size() * 10 + 14;
                }
            }
            g.pose().popPose();
        }
    }

    // ------------------------------------------------------------------ the commands

    private static final String[][] ORDER = {{"", " status"}, {"", " prescript plain"}, {"", " status"}, {"no", " prescript plain"}, {"", " obey"}, {"no", " obey"}, {"no", " fail"}, {"", " prescript muddled"}, {"", " fail"},
            {"", " prescript cryptic"}, {"", " fail"}, {"no", " prescript nonsense"}, {"", " prescript unreadable"}, {"", " obey"}, {"", " prescript atonement"}, {"", " obey"}, {"", " prescript forged"}, {"", " obey"},
            {"", " prescript"}, {"tear", ""}, {"no", " come nowhere"}, {"", " come chest"}, {"", " sample 5"}, {"", " obeyed 24"}, {"", " obeyed 25"}, {"", " grace 9"}, {"", " proselyte"}, {"", " procession"},
            {"", " procession stare"}, {"no", " procession nonsense"}, {"no", " hunt nobody"}, {"", " collect"}, {"clear", ""}, {"", " loom slip"}, {"", " loom again"}, {"no", " yan win"}, {"no", " messenger slip brand"}, {"", " help"}};

    private static void commands(Minecraft mc, MinecraftServer server, int t, Consumer<String> shot) {
        if (t % 4 == 0 && t / 4 < ORDER.length) {
            String[] o = ORDER[t / 4];
            IndexScenes.on(server, p -> {
                PrescriptTracker.Live l = PrescriptTracker.live(p);
                if (o[0].equals("tear")) {
                    Members.tear(p, l.open.id);
                    only(p, "torn", "cloak");
                } else if (o[0].equals("clear")) quiet(p);
                else run(p, o[0].isEmpty(), o[1]);
                if (o[1].equals(" loom slip")) check("the slip's theirs", p.getInventory().hasAnyMatching(Slip::leadsDown));
                if (o[1].equals(" come chest")) check("the next is due in a chest", "chest".equals(l.way));
                if (o[1].equals(" obeyed 24")) {
                    for (String n : new String[]{"obeyed", "unreadable", "atoned"}) only(p, n, "cloak");
                    quiet(p);
                }
                if (o[1].equals(" obeyed 25")) only(p, "cloak");
                if (o[1].equals(" grace 9")) only(p, "grace", "loom", "yan");
            });
        }
        int e = t - ORDER.length * 4;
        if (e == 2) mc.setScreen(new ChatScreen(""));
        if (e == 12) shot.accept("help");
        if (e == 14) {
            mc.setScreen(null);
            step(2);
        }
    }

    // ------------------------------------------------------------------ the hunt, and him, twice

    private static void hunted(MinecraftServer server, int t, Consumer<String> shot) {
        if (t == 0) IndexScenes.on(server, p -> {
            quiet(p);
            run(p, true, " karma 100");
            only(p, "pattern", "proxy", "three");
            run(p, true, " hunt");
        });
        if (t == 30) shot.accept("toasts");
        for (int i = 0; i < 3; i++) if (t == 30 + i * 8) {
            int k = i;
            IndexScenes.on(server, p -> {
                Proxy x = p.serverLevel().getEntitiesOfClass(Proxy.class, p.getBoundingBox().inflate(60), q -> q.isAlive() && q.prey != null).stream().findFirst().orElse(null);
                check("one of the three to fight", x != null);
                if (x != null) x.hurt(p.damageSources().playerAttack(p), 1000);
                if (k == 0) only(p, "proxy", "three");
                if (k == 1) check("two of them isn't three", !has(p, "three"));
                if (k == 2) only(p, "three", "loom");
                if (k == 2) check("and it's forgiven: Karma " + IndexData.karma(p), IndexData.karma(p) == 0);
            });
        }
        if (t == 60) IndexScenes.on(server, p -> {
            quiet(p);
            run(p, true, " hunt gloria");
        });
        if (t == 70) IndexScenes.on(server, TextScenes::quiet);
        if (t == 72) step(3);
    }

    private static boolean won;

    private static void yan(MinecraftServer server, int t, Consumer<String> shot) {
        boolean first = part == 3;
        if (t == 0) {
            won = false;
            IndexScenes.on(server, p -> {
                run(p, true, " yan");
                if (first) only(p, "loom", "yan");
                check("down there: ", Loom.in(p.level()));
            });
        }
        if (t == 120) IndexScenes.on(server, p -> run(p, false, " yan"));
        if (t >= 300 && t % 20 == 0 && !won) IndexScenes.on(server, p -> {
            if (won || !(LoomScenes.room(p) instanceof Loom.Room r) || r.boss == null || !(p.serverLevel().getEntity(r.boss) instanceof YanDistorted y) || !y.fighting()) return;
            run(p, true, " yan win");
            won = true;
            wonAt = t;
        });
        if (won && t == wonAt + 200) {
            IndexScenes.on(server, p -> {
                if (first) only(p, "yan", "again", "forged", "messenger");
                else only(p, "again", "forged");
                List<net.minecraft.world.entity.item.ItemEntity> left = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(40));
                java.util.function.ToIntFunction<net.minecraft.world.item.Item> n = i -> p.getInventory().countItem(i) + left.stream().filter(e -> e.getItem().is(i)).mapToInt(e -> e.getItem().getCount()).sum();
                check("his leavings: stamps " + n.applyAsInt(Index.FORGERS_STAMP.get()) + ", unsent " + n.applyAsInt(Index.UNSENT_PRESCRIPT.get()) + ", thread " + n.applyAsInt(Index.INDEX_THREAD.get()),
                        n.applyAsInt(Index.FORGERS_STAMP.get()) == 1 && n.applyAsInt(Index.UNSENT_PRESCRIPT.get()) == (first ? 2 : 4));
            });
        }
        if (won && t == wonAt + 420) step(part + 1);
        if (t == 1500) {
            check("he was never there to beat", false);
            step(part + 1);
        }
    }

    private static int wonAt;

    // ------------------------------------------------------------------ after him; the tab, full

    private static void after(Minecraft mc, MinecraftServer server, int t, Consumer<String> shot) {
        if (t == 0) IndexScenes.on(server, p -> {
            run(p, true, " loom");
            check("back up", !Loom.in(p.level()));
        });
        if (t == 60) IndexScenes.on(server, p -> {
            quiet(p);
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
        });
        if (t == 70) IndexScenes.on(server, p -> {
            IndexScenes.none(p);
            Choices.offer(p, true);
            Choices.pick(p, 0);
            only(p, "forged", "messenger");
            quiet(p);
        });
        if (t == 80) mc.setScreen(null);
        String[] c = {" messenger 3", " messenger grace 9", " messenger karma 10", " messenger slip brand", " messenger distort", " messenger distort ready"};
        if (t >= 90 && (t - 90) % 6 == 0 && (t - 90) / 6 < c.length) IndexScenes.on(server, p -> {
            run(p, true, c[(t - 90) / 6]);
            if (t == 90) {
                only(p, "messenger", "lock", "distort");
                check("the Messenger's worn", Identity.active(p) == Identity.INDEX);
            }
        });
        if (t == 140) IndexScenes.on(server, p -> {
            check("left for index_id_lock and index_id_distort: only lock and distort; has " + got(p), got(p).split(" ").length == ALL.length - 2);
            IndexAdvancements.grant(p, "lock");
            IndexAdvancements.grant(p, "distort");
        });
        if (t == 150) step(6);
    }

    private static Tab tab;

    private static void tab(Minecraft mc, MinecraftServer server, int t, Consumer<String> shot) {
        int i = t / 5, k = t % 5;
        if (t == 0) mc.setScreen(tab = new Tab(mc));
        if (i < ALL.length + 2) {
            if (k == 1) tab.look(i < ALL.length ? ALL[i] : null, i == ALL.length + 1);
            if (k == 4) shot.accept(i < ALL.length ? "tab_" + ALL[i] : i == ALL.length ? "tab_top" : "tab_bottom");
            return;
        }
        if (k == 0 && i == ALL.length + 2) {
            mc.setScreen(null);
            IndexScenes.on(server, p -> {
                run(p, true, " reset");
                check("reset: nothing left", IndexData.obeyed(p) == 0 && IndexData.grace(p) == 0 && !Loom.beaten(p) && PrescriptTracker.live(p).open == null);
            });
        }
        if (i == ALL.length + 3) done = true;
    }

    /** The advancements, with the mouse where it's told. */
    private static final class Tab extends AdvancementsScreen {
        int mx, my;

        Tab(Minecraft mc) {
            super(mc.player.connection.getAdvancements());
        }

        static net.minecraft.advancements.DisplayInfo of(Minecraft mc, String n) {
            AdvancementNode a = mc.player.connection.getAdvancements().getTree().get(ProjectMinecraft.id("index/" + n));
            return a == null ? null : a.advancement().display().orElse(null);
        }

        void look(String n, boolean bottom) {
            mx = my = 0;
            mouseDragged(0, 0, 0, 0, 4000);
            if (bottom) mouseDragged(0, 0, 0, 0, -4000);
            if (n == null) return;
            var d = of(minecraft, n);
            check("the client has " + n, d != null);
            if (d == null) return;
            float right = 0, down = 0;
            for (String o : ALL) if (of(minecraft, o) instanceof net.minecraft.advancements.DisplayInfo q) {
                right = Math.max(right, q.getX() * 28 + 28);
                down = Math.max(down, q.getY() * 27 + 27);
            }
            double by = Math.min(Math.max(0, d.getY() * 27 - 40), down - 113);
            mouseDragged(0, 0, 0, 0, -by);
            mx = (int) ((width - 252) / 2 + 9 + 117 - right / 2 + d.getX() * 28 + 16);
            my = (int) ((height - 140) / 2 + 18 + d.getY() * 27 - by + 13);
        }

        @Override
        public void render(GuiGraphics g, int x, int y, float partial) {
            minecraft.getToasts().clear();
            super.render(g, mx, my, partial);
        }
    }
}
