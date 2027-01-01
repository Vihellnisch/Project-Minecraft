package com.slop.projectminecraft.index;

import com.slop.projectminecraft.client.pinky.QuestionScreen;
import com.slop.projectminecraft.index.Prescript.Step;
import com.slop.projectminecraft.pinky.JiaQiuScholar;
import com.slop.projectminecraft.pinky.Pinky;
import com.slop.projectminecraft.thumb.Respect;
import com.slop.projectminecraft.thumb.ThumbSoldato;
import com.slop.projectminecraft.thumb.ThumbSpawns;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What 1.5.1 changed, to be looked at: the Prescript tab as the time runs out, Jia Qiu's event screen, and Soldati who give up. */
public final class PatchScenes {
    private PatchScenes() {}

    static final int TABS = 420, TALK = 470;
    public static final int CHASE = 720;
    public static final int LENGTH = TABS + TALK;

    public static void run(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w < TABS) tabs(mc, server, w, shot);
        else talk(mc, server, w - TABS, shot);
    }

    private static Prescript slip(Prescript.Kind kind, String ban, List<Step> steps, String... says) {
        Prescript q = new Prescript(500 + kind.ordinal(), kind, String.join(" ", says), steps, ban, 12000, 1, false, false, false);
        q.says = List.of(says);
        q.who = "Steve";
        return q;
    }

    private static void put(MinecraftServer s, Prescript q, double left) {
        IndexScenes.on(s, p -> {
            PrescriptTracker.Live l = PrescriptTracker.live(p);
            l.forget();
            l.helping = null;
            l.way = null;
            l.open = q;
            l.read = true;
            l.sinceRead = 100;
            q.left = (int) (q.limit * left);
        });
    }

    private static void left(MinecraftServer s, double left) {
        IndexScenes.on(s, p -> {
            Prescript q = PrescriptTracker.live(p).open;
            if (q != null) q.left = (int) (q.limit * left);
        });
    }

    private static void tabs(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 2) IndexScenes.on(server, PrescriptTrial::fresh);
        if (w == 20) put(server, slip(Prescript.Kind.MUDDLED, "say", List.of(new Step("jump", "any", 3, List.of()), new Step("keep", "look:sky45", 20, List.of("on:road")), new Step("strike", "cow", 1, List.of())),
                "Jump three times.", "Look at the sky at forty-five degrees for twenty seconds, where others only pass.", "Slap a cow."), 0.95);
        if (w == 40) shot.accept("tab_1_new");
        for (int j : new int[]{50, 62, 74}) {
            if (w == j) mc.options.keyJump.setDown(true);
            if (w == j + 2) mc.options.keyJump.setDown(false);
        }
        if (w == 66) shot.accept("tab_2_counting");
        if (w == 90) {
            shot.accept("tab_3_step");
            IndexScenes.on(server, p -> IndexScenes.check("three jumps are the first step", PrescriptTracker.live(p).open != null && PrescriptTracker.live(p).open.at == 1));
            left(server, 0.6);
        }
        if (w == 110) shot.accept("tab_4_amiss");
        if (w == 112) left(server, 0.38);
        if (w == 132) shot.accept("tab_5_plainly");
        if (w == 134) left(server, 0.15);
        if (w == 154) shot.accept("tab_6_counts");
        if (w == 156) com.slop.projectminecraft.client.index.PrescriptTabHud.FOLD.setDown(true);
        if (w == 156) net.minecraft.client.KeyMapping.click(com.slop.projectminecraft.client.index.PrescriptTabHud.FOLD.getKey());
        if (w == 262) shot.accept("tab_7_folded");
        if (w == 264) net.minecraft.client.KeyMapping.click(com.slop.projectminecraft.client.index.PrescriptTabHud.FOLD.getKey());
        if (w == 266) IndexScenes.on(server, p -> PrescriptTracker.live(p).open.state = Prescript.State.FAILED);
        if (w == 284) shot.accept("tab_8_failed");
        if (w == 330) put(server, slip(Prescript.Kind.PLAIN, "", List.of(new Step("jump", "any", 1, List.of())), "Jump once."), 0.7);
        if (w == 338) mc.options.keyJump.setDown(true);
        if (w == 342) mc.options.keyJump.setDown(false);
        if (w == 358) shot.accept("tab_9_obeyed");
        if (w == 400) IndexScenes.on(server, p -> {
            PrescriptTracker.Live l = PrescriptTracker.live(p);
            l.open = new Prescript(600, Prescript.Kind.UNREADABLE, "...", List.of(), "", 12000, 1, false, false, false);
            l.read = true;
        });
        if (w == 416) {
            shot.accept("tab_10_unreadable");
            IndexScenes.on(server, p -> PrescriptTracker.live(p).open = null);
        }
    }

    // ------------------------------------------------------------------ the talk

    static JiaQiuScholar teacher;

    private static void press(Minecraft mc, int i) {
        List<AbstractWidget> l = new ArrayList<>();
        if (mc.screen != null) mc.screen.children().forEach(c -> {
            if (c instanceof AbstractWidget b) l.add(b);
        });
        IndexScenes.check("talk: a button " + i + " of " + l.size(), i < l.size());
        if (i < l.size()) mc.screen.mouseClicked(l.get(i).getX() + l.get(i).getWidth() / 2.0, l.get(i).getY() + l.get(i).getHeight() / 2.0, 0);
    }

    private static void talk(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 2) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            teacher = Pinky.SCHOLAR.get().create(p.level());
            teacher.setNoAi(true);
            teacher.moveTo(p.getX(), p.getY(), p.getZ() + 3, 180, 0);
            p.level().addFreshEntity(teacher);
        });
        if (w == 20) mc.setScreen(new QuestionScreen(teacher.getId(), 0));
        if (w == 24) shot.accept("talk_0_falling");
        if (w == 50) shot.accept("talk_1_typing");
        if (w == 130) shot.accept("talk_2_choices");
        if (w == 132 && mc.screen != null && mc.screen.children().size() > 1) mc.screen.setFocused(mc.screen.children().get(1));
        if (w == 136) shot.accept("talk_3_pointed");
        if (w == 138) press(mc, 2);
        if (w == 160) shot.accept("talk_4_answered");
        if (w == 162) press(mc, 0);                                                           // (SKIP)
        if (w == 185) shot.accept("talk_5_second");
        if (w == 187) press(mc, 0);
        if (w == 195) press(mc, 0);
        if (w == 215) press(mc, 1);
        if (w == 225) press(mc, 0);
        if (w == 250) shot.accept("talk_6_final");
        if (w == 252) mc.screen.mouseScrolled(0, 0, 0, 12);
        if (w == 275) shot.accept("talk_7_scrolled");
        if (w == 280) gui(mc, 3);
        if (w == 290) shot.accept("talk_8_gui3");
        if (w == 292) gui(mc, 2);
        if (w == 302) shot.accept("talk_9_gui2");
        if (w == 304) gui(mc, 0);
        if (w == 320) press(mc, 1);
        if (w == 330) IndexScenes.check("talk: leaving shuts it", mc.screen == null);
        if (w == 340) mc.setScreen(new QuestionScreen(teacher.getId(), 1));
        if (w == 440) shot.accept("talk_10_again");
        if (w == 445 && mc.screen != null) mc.screen.onClose();
        if (w == 460) IndexScenes.on(server, p -> teacher.discard());
    }

    private static void gui(Minecraft mc, int n) {
        mc.options.guiScale().set(n);
        mc.resizeDisplay();
    }

    // ------------------------------------------------------------------ the chase

    static final List<ThumbSoldato> SQUAD = new ArrayList<>();
    static int struck = -1, freed = -1;

    private static void squad(ServerPlayer p, int infractions) {
        SQUAD.forEach(s -> s.discard());
        SQUAD.clear();
        Respect.setBeaten(p, false);
        Respect.set(p, infractions);
        p.setHealth(p.getMaxHealth());
        SQUAD.addAll(ThumbSpawns.squad(p.serverLevel(), p.position().add(0, 0, 4), 2, null, null));
        freed = struck = -1;
    }

    private static String after(ServerPlayer p) {
        return SQUAD.stream().map(s -> (s.isAlive() ? s.getTarget() == p ? "after you" : "not" : "dead") + String.format(" %.0f off", s.distanceTo(p))).toList().toString();
    }

    public static void chase(MinecraftServer server, int w) {
        if (w == 2) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 4000, 4));
            squad(p, 0);
        });
        // one blow, and off they run: 20 blocks away and staying there
        if (w == 20) IndexScenes.on(server, p -> {
            SQUAD.get(0).hurt(p.damageSources().playerAttack(p), 2);
            IndexScenes.log("chase: struck one: " + after(p) + ", infractions " + Respect.infractions(p));
            IndexScenes.check("the squad is after you", SQUAD.stream().allMatch(s -> s.getTarget() == p));
        });
        if (w > 20 && w < 440) IndexScenes.on(server, p -> {
            if (freed >= 0) return;
            // (a runner: always so far ahead of the nearest)
            double near = SQUAD.stream().mapToDouble(s -> s.distanceTo(p)).min().orElse(99);
            if (near < 18) p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ() - (18 - near), 0, 0);
            if (SQUAD.stream().noneMatch(s -> s.getTarget() == p)) {
                freed = server.getTickCount();
                IndexScenes.check("they let a runner go, " + (w - 20) + " ticks after the blow", w - 20 < 260);
            }
        });
        if (w == 440) IndexScenes.on(server, p -> IndexScenes.check("they stay gone: " + after(p), freed >= 0 && SQUAD.stream().noneMatch(s -> s.getTarget() == p)));
        // walking right back past them: nothing, for a while; hit one again and it's on again
        if (w == 442) IndexScenes.on(server, p -> p.teleportTo(p.serverLevel(), SQUAD.get(0).getX(), SQUAD.get(0).getY(), SQUAD.get(0).getZ() - 6, 0, 0));
        if (w == 500) IndexScenes.on(server, p -> {
            IndexScenes.check("back beside them, they let you be: " + after(p), SQUAD.stream().noneMatch(s -> s.getTarget() == p));
            SQUAD.get(0).invulnerableTime = 0;
            SQUAD.get(0).hurt(p.damageSources().playerAttack(p), 2);
        });
        if (w == 510) IndexScenes.on(server, p -> IndexScenes.check("hit again, they turn on you: " + after(p), SQUAD.get(0).getTarget() == p));
        // on sight, at three; a kill is one more, not two; and once Lei Heng's beaten, peace
        if (w == 520) IndexScenes.on(server, p -> {
            p.setHealth(p.getMaxHealth());
            squad(p, 3);
        });
        if (w == 600) IndexScenes.on(server, p -> {
            IndexScenes.check("on sight at three Infractions: " + after(p), SQUAD.stream().anyMatch(s -> s.getTarget() == p));
            Respect.set(p, 0);
            SQUAD.get(1).invulnerableTime = 0;
            SQUAD.get(1).hurt(p.damageSources().playerAttack(p), 1000);
            IndexScenes.check("a killing is " + Respect.infractions(p) + " Infractions", Respect.infractions(p) <= 2);
            Respect.set(p, 4);
            Respect.setBeaten(p, true);
            IndexScenes.check("Lei Heng beaten: no Infractions left", Respect.infractions(p) == 0);
            SQUAD.forEach(s -> s.discard());
            SQUAD.clear();
            SQUAD.addAll(ThumbSpawns.squad(p.serverLevel(), p.position().add(0, 0, 6), 2, null, null));
        });
        if (w == 700) IndexScenes.on(server, p -> {
            IndexScenes.check("and they leave you alone: " + after(p), SQUAD.stream().noneMatch(s -> s.getTarget() == p));
            SQUAD.get(0).hurt(p.damageSources().playerAttack(p), 1000);
            IndexScenes.check("killing one then costs nothing", Respect.infractions(p) == 0);
            SQUAD.forEach(s -> s.discard());
            Respect.setBeaten(p, false);
        });
    }
}
