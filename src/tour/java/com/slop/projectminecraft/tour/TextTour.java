package com.slop.projectminecraft.tour;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.middle.MiddleTexts;
import com.slop.projectminecraft.pinky.PinkyTexts;
import com.slop.projectminecraft.ring.RingTexts;
import com.slop.projectminecraft.thumb.ThumbTexts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * What's written for the Middle, the Thumb, the Ring or the Pinky (-DtourTexts=middle ...; one a run): every tooltip, every command and
 * what it answers, every advancement given by what it's for, and its tab with every one pointed at. Logs "TOUR texts ok/BAD ...",
 * screenshots tour_(finger)_texts_*. (The Index's: index/TextScenes.) Delete run-tour/saves/texts_(finger) first.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID, value = Dist.CLIENT)
public final class TextTour {
    static final String FINGER = System.getProperty("projectminecraft.tour.texts", "");
    static final boolean ENABLED = Boolean.getBoolean("projectminecraft.tour") && !FINGER.isEmpty();

    private static boolean opened;
    private static int ticks = -1, quitting = -1;
    private static Tab tab;

    // ------------------------------------------------------------------ the script

    private record Step(String what, int after, Consumer<ServerPlayer> act, Predicate<ServerPlayer> until, Consumer<Minecraft> client) {}

    private static final List<Step> STEPS = new ArrayList<>();
    private static int at, t;
    private static volatile boolean came;

    /** After {@code wait} ticks. */
    public static void then(int wait, Consumer<ServerPlayer> act) {
        STEPS.add(new Step("", wait, act, null, null));
    }

    /** Once it's so (BAD if it isn't within {@code most} ticks). */
    public static void until(String what, int most, Predicate<ServerPlayer> so) {
        STEPS.add(new Step(what, most, null, so, null));
    }

    public static void client(int wait, Consumer<Minecraft> act) {
        STEPS.add(new Step("", wait, null, null, act));
    }

    public static void shot(int wait, String name) {
        client(wait, mc -> grab(mc, name));
    }

    static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "tour_" + FINGER + "_texts_" + name + ".png", mc.getMainRenderTarget(), m -> {});
    }

    public static void log(String s) {
        ProjectMinecraft.LOGGER.info("TOUR texts " + s);
    }

    public static void check(String what, boolean ok) {
        log((ok ? "ok  " : "BAD ") + what);
    }

    static void on(MinecraftServer server, String what, Consumer<ServerPlayer> act) {
        server.execute(() -> {
            if (server.getPlayerList().getPlayers().isEmpty()) return;
            try {
                act.accept(server.getPlayerList().getPlayers().get(0));
            } catch (Exception e) {
                ProjectMinecraft.LOGGER.error("TOUR texts BAD step {} {}", at, what, e);
            }
        });
    }

    // ------------------------------------------------------------------ what the scenes ask

    static String[] all = {};

    public static boolean has(ServerPlayer p, String n) {
        var a = p.server.getAdvancements().get(ProjectMinecraft.id(n.indexOf('/') < 0 ? FINGER + "/" + n : n));
        return a != null && p.getAdvancements().getOrStartProgress(a).isDone();
    }

    static String got(ServerPlayer p) {
        return String.join(" ", Arrays.stream(all).filter(n -> has(p, n)).toList());
    }

    /** {@code n} has just been given; none of {@code yet} has. */
    public static void only(ServerPlayer p, String n, String... yet) {
        check(n + " given, by what it's for", has(p, n) && Arrays.stream(yet).noneMatch(b -> has(p, b)));
    }

    /** A command of the Finger's: that it works, or that it's refused. */
    public static void run(ServerPlayer p, boolean works, String c) {
        int n;
        String said = "";
        try {
            n = p.server.getCommands().getDispatcher().execute("projectminecraft " + FINGER + (c.isEmpty() ? "" : " " + c), p.createCommandSourceStack().withPermission(2));
        } catch (Exception e) {
            n = 0;
            said = " (" + e.getMessage() + ")";
        }
        check("/" + FINGER + " " + c + (works ? "" : " is refused") + said, n > 0 == works);
    }

    /** Several, one every few ticks; one starting with "!" is one that's refused. */
    public static void commands(String... all) {
        for (String c : all) then(3, p -> run(p, !c.startsWith("!"), c.startsWith("!") ? c.substring(1) : c));
    }

    public static void quiet(ServerPlayer p) {
        p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(120)).forEach(net.minecraft.world.entity.Entity::discard);
        p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(120)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    /** Something to hit, {@code far} blocks ahead of them, that stands there. */
    public static <M extends Mob> M foe(ServerPlayer p, net.minecraft.world.entity.EntityType<M> type, double far) {
        M m = type.create(p.serverLevel());
        var at = p.position().add(net.minecraft.world.phys.Vec3.directionFromRotation(0, p.getYRot()).scale(far));
        m.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
        m.setPersistenceRequired();
        if (m.getAttribute(Attributes.KNOCKBACK_RESISTANCE) != null) m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        if (m.getAttribute(Attributes.MAX_HEALTH) != null) m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        m.setHealth(1000);
        if (m.getAttribute(Attributes.ATTACK_DAMAGE) != null) m.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
        if (m.getAttribute(Attributes.MOVEMENT_SPEED) != null) m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        p.serverLevel().addFreshEntity(m);
        return m;
    }

    /** As a hand would use it. */
    public static void use(ServerPlayer p, ItemStack s) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
        p.getCooldowns().removeCooldown(s.getItem());
        s.use(p.level(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    public static ItemStack item(String id) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ProjectMinecraft.id(id)));
    }

    /** The tooltips, a sheet of two columns at a time. */
    @SafeVarargs
    public static void tooltips(java.util.function.Supplier<List<List<ItemStack>>>... sheets) {
        for (int i = 0; i < sheets.length; i++) {
            var s = sheets[i];
            client(2, mc -> mc.setScreen(new Tips(s.get())));
            shot(10, "tooltips" + (i == 0 ? "" : "_" + (i + 1)));
        }
        client(2, mc -> mc.setScreen(null));
    }

    public static void helpList() {
        client(4, mc -> {
            mc.gui.getChat().clearMessages(false);
        });
        commands("");
        client(6, mc -> mc.setScreen(new ChatScreen("")));
        shot(10, "help");
        client(2, mc -> mc.setScreen(null));
    }

    // ------------------------------------------------------------------ running it

    static {
        if (ENABLED) {
            then(0, p -> {
                p.server.setDifficulty(Difficulty.NORMAL, true);
                p.setGameMode(GameType.SURVIVAL);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 3600, 3, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 20 * 3600, 0, false, false));
                p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
                p.setHealth(400);
                quiet(p);
                p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withSuppressedOutput(), "advancement revoke @s everything");
            });
            then(5, p -> check("none to begin with: " + got(p), all.length > 10 && got(p).isEmpty()));
            switch (FINGER) {
                case "middle" -> all = MiddleTexts.script();
                case "thumb" -> all = ThumbTexts.script();
                case "ring" -> all = RingTexts.script();
                case "pinky" -> all = PinkyTexts.script();
                default -> throw new IllegalArgumentException(FINGER);
            }
            then(20, p -> {
                quiet(p);
                check("every one earned: missing [" + String.join(" ", Arrays.stream(all).filter(n -> !has(p, n)).toList()) + "]", got(p).split(" ").length == all.length);
                // (the sheets show the tab whole whatever was missed; that's been said above)
                for (String n : all) com.slop.projectminecraft.finger.FingerAdvancements.grant(p, FINGER + "/" + n);
            });
            client(20, mc -> mc.setScreen(tab = new Tab(mc)));
            for (String n : all) {
                client(2, mc -> tab.look(n));
                shot(3, "tab_" + n);
            }
            client(2, mc -> tab.look(null));
            shot(3, "tab");
            client(2, mc -> mc.setScreen(null));
            commands("reset", "status");
        }
    }



    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (event.getScreen() instanceof DeathScreen) {
            check("they died", false);
            if (mc.player != null) mc.player.respawn();
            return;
        }
        if (opened || !(event.getScreen() instanceof TitleScreen)) return;
        opened = true;
        mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0D);
        mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
        Config.IMPACT_FRAMES.set(false);
        mc.options.pauseOnLostFocus = false;
        if (!mc.getWindow().isFullscreen()) mc.getWindow().toggleFullScreen();
        String world = "texts_" + FINGER;
        LevelSettings settings = new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(world, settings, new WorldOptions(20261227L, false, false),
                ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), event.getScreen());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (quitting >= 0) {
            if (++quitting == 40 && mc.level != null) {
                mc.level.disconnect();
                mc.disconnect();
            }
            if (quitting > 40 && mc.level == null && mc.getSingleplayerServer() == null) mc.stop();
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || mc.level == null || server == null) return;
        if (++ticks == 1) on(server, "rules", p -> {
            var r = p.serverLevel().getGameRules();
            r.getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            r.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            p.serverLevel().setDayTime(6000);
        });
        if (ticks < 40) return;
        if (at >= STEPS.size()) {
            log("done, " + ticks / 20 + "s");
            quitting = 0;
            return;
        }
        Step s = STEPS.get(at);
        int now = t++;
        if (s.until != null) {
            if (came || now >= s.after) {
                check(s.what + " (after " + now + " ticks)", came);
                came = false;
                next();
            } else if (now % 5 == 0) {
                int mine = at;
                on(server, s.what, p -> {
                    if (at == mine && s.until.test(p)) came = true;
                });
            }
            return;
        }
        if (now < s.after) return;
        next();
        if (s.act != null) on(server, "", s.act);
        else s.client.accept(mc);
    }

    static void next() {
        at++;
        t = 0;
        came = false;
    }

    // ------------------------------------------------------------------ the sheets

    /** Every tooltip as the game draws it, one under the other. */
    private static final class Tips extends Screen {
        final List<List<ItemStack>> columns;
        boolean said;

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
                    List<Component> l = getTooltipFromItem(minecraft, i);
                    int wide = l.stream().mapToInt(font::width).max().orElse(0);
                    if (wide > 330 && !said) check("too wide (" + wide + "): " + i.getHoverName().getString(), false);
                    g.fill(x + 18, y - 16, x + 26 + wide, y - 10 + l.size() * 10, 0xF0100010);
                    for (int n = 0; n < l.size(); n++) g.drawString(font, l.get(n), x + 22, y - 12 + n * 10, -1);
                    y += l.size() * 10 + 14;
                }
                if (y * s > height && !said) check("the column runs off the sheet", false);
            }
            g.pose().popPose();
            said = true;
        }
    }

    /** The advancements, with the mouse where it's told. */
    private static final class Tab extends AdvancementsScreen {
        int mx, my;

        Tab(Minecraft mc) {
            super(mc.player.connection.getAdvancements());
        }

        @Override
        protected void init() {
            super.init();
            AdvancementNode root = minecraft.player.connection.getAdvancements().getTree().get(ResourceLocation.fromNamespaceAndPath(ProjectMinecraft.MODID, FINGER + "/root"));
            if (root != null) minecraft.player.connection.getAdvancements().setSelectedTab(root.holder(), true);
        }

        DisplayInfo of(String n) {
            AdvancementNode a = minecraft.player.connection.getAdvancements().getTree().get(ProjectMinecraft.id(FINGER + "/" + n));
            return a == null ? null : a.advancement().display().orElse(null);
        }

        void look(String n) {
            mx = my = 0;
            mouseDragged(0, 0, 0, 4000, 4000);
            if (n == null) return;
            DisplayInfo d = of(n);
            check("the client has " + n, d != null);
            if (d == null) return;
            float right = 0, down = 0;
            for (String o : all) if (of(o) instanceof DisplayInfo q) {
                right = Math.max(right, q.getX() * 28 + 28);
                down = Math.max(down, q.getY() * 27 + 27);
            }
            // (a tab narrower or lower than its window sits in the middle of it, and can't be dragged that way)
            double bx = right > 234 ? Math.min(Math.max(0, d.getX() * 28 - 100), right - 234) : 0, by = down > 113 ? Math.min(Math.max(0, d.getY() * 27 - 40), down - 113) : 0;
            mouseDragged(0, 0, 0, -bx, -by);
            mx = (int) ((width - 252) / 2 + 9 + (right > 234 ? -bx : 117 - right / 2) + d.getX() * 28 + 16);
            my = (int) ((height - 140) / 2 + 18 + (down > 113 ? -by : 56 - down / 2) + d.getY() * 27 + 13);
        }

        @Override
        public void render(GuiGraphics g, int x, int y, float partial) {
            minecraft.getToasts().clear();
            super.render(g, mx, my, partial);
        }
    }
}
