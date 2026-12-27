package com.slop.projectminecraft.index;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.abno.Enkephalin;
import com.slop.projectminecraft.client.identity.MirrorScreen;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.IndexSlips;
import com.slop.projectminecraft.identity.ThreadRuns;
import com.slop.projectminecraft.registry.ModItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * index_id_mirror: how the Index Messenger's come by. Moirai's gift to those who've beaten Yan already (once), what he leaves (his card,
 * three Threads, the Mirror's sight of it once he's gone), then Faust's Mirror: extract, sync, both upties, every page, and a Thread run.
 */
public final class MirrorTour {
    private MirrorTour() {}

    static final int BOSS = 400, MIRROR = BOSS + 520, PAGES = MIRROR + 420, SMALL = PAGES + 190, RUN = SMALL + 190;
    public static final int LENGTH = RUN + 420;

    static void check(String what, boolean ok) {
        IndexScenes.check(what, ok);
    }

    static int has(ServerPlayer p, Item i) {
        return p.getInventory().countItem(i);
    }

    static int lies(ServerPlayer p, Item i) {
        return p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(60), e -> e.getItem().is(i)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    static void anew(ServerPlayer p, boolean beaten) {
        p.getInventory().clearContent();
        p.setData(Identity.DATA, new CompoundTag());
        p.getInventory().add(new ItemStack(ModItems.LCB_PDA.get()));
        Identity.sync(p);
        IndexData.edit(p, t -> {
            t.putBoolean("yan_beaten", beaten);
            t.putBoolean("loom_heard", true);
            t.remove("card");
        });
    }

    static void talk(ServerPlayer p) {
        if (LoomScenes.room(p).moirai != null && p.serverLevel().getEntity(LoomScenes.room(p).moirai) instanceof Moirai m) m.mobInteract(p, InteractionHand.MAIN_HAND);
        else check("Moirai's there", false);
    }

    static void run(ServerPlayer p, String command) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withSuppressedOutput(), command);
    }

    static void click(Minecraft mc, String what) {
        if (!(mc.screen instanceof MirrorScreen ms)) {
            check("the Mirror's open (" + what + ")", false);
            return;
        }
        float[] pt = ms.tourPoint(what);
        ms.mouseClicked(pt[0], pt[1], 0);
    }

    static void toIndex(Minecraft mc) {
        for (int i = 0; i < Identity.INDEX; i++) click(mc, "world");
    }

    private static int wave, seen;

    public static void mirror(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        Item card = Index.INDEX_CARD.get(), thread = Index.INDEX_THREAD.get();
        mc.options.hideGui = false;
        mc.options.gamma().set(0.6);
        // ---- Moirai's gift
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            LoomScenes.fly(p, false);
            anew(p, true);
            IndexScenes.none(p);
            Loom.enter(p, p.getUUID(), p.position());
        });
        if (w == 60) IndexScenes.on(server, p -> LoomScenes.at(p, 5, 0, -8.6, 135, 0));
        if (w > 62 && w < 90 && mc.level.getEntitiesOfClass(Moirai.class, mc.player.getBoundingBox().inflate(12)).stream().findFirst().orElse(null) instanceof Moirai m)
            mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, m.getEyePosition());
        if (w == 80) IndexScenes.on(server, p -> {
            talk(p);
            check("Moirai hands them the card: " + has(p, card) + ", the Mirror's sight of it " + Identity.sawVision(p, Identity.INDEX), has(p, card) == 1 && Identity.sawVision(p, Identity.INDEX));
        });
        if (w == 170) shot.accept("gift");
        if (w == 270) shot.accept("vision");
        if (w == 306) shot.accept("vision_shatters");
        if (w == 335) IndexScenes.on(server, p -> {
            talk(p);
            check("asked again with it on them: still " + has(p, card), has(p, card) == 1);
            p.getInventory().clearOrCountMatchingItems(s -> s.is(card), 9, p.inventoryMenu.getCraftSlots());
            talk(p);
            check("and she gives it only once: " + has(p, card), has(p, card) == 0);
        });
        // ---- what he leaves
        if (w == BOSS) IndexScenes.on(server, p -> {
            anew(p, false);
            LoomScenes.at(p, 0, 0, 10, 180, 0);
            Loom.Room r = LoomScenes.room(p);
            var sl = p.serverLevel();
            if (r.yan != null && sl.getEntity(r.yan) != null) sl.getEntity(r.yan).discard();
            LoomScenes.y = YanDistorted.born(sl, Loom.spot(r.slot, 0, 2), 0, Loom.spot(r.slot, 0, LoomBuild.FIELD_Z));
            r.boss = LoomScenes.y.getUUID();
            r.part = Loom.Part.FIGHT;
        });
        if (w == BOSS + 20) IndexScenes.on(server, p -> {
            LoomScenes.y.hands();
            LoomScenes.y.fight();
            LoomScenes.y.dealt.put(p.getUUID(), 500f);
            LoomScenes.y.phase = YanDistorted.Phase.DOWN;
            LoomScenes.y.t = 50;
        });
        if (w == BOSS + 50) IndexScenes.on(server, p -> {
            check("he leaves a card (" + (lies(p, card) + has(p, card)) + ") and three Threads (" + (lies(p, thread) + has(p, thread)) + ")", lies(p, card) + has(p, card) == 1 && lies(p, thread) + has(p, thread) == 3);
            check("his world's marked as seen", Identity.sawVision(p, Identity.INDEX));
        });
        if (w == BOSS + 105) shot.accept("yan_17");
        if (w == BOSS + 215) shot.accept("last_words");
        if (w == BOSS + 310) shot.accept("vision_after");
        if (w == BOSS + 460) shot.accept("praise");
        if (w == BOSS + 500) IndexScenes.on(server, Loom::leave);
        // ---- the Mirror: extract, sync, upties
        if (w == MIRROR) IndexScenes.on(server, p -> {
            anew(p, true);
            Identity.markVision(p, Identity.INDEX);
            p.getInventory().add(new ItemStack(thread, 1 + Config.UPTIE_2.get() + Config.UPTIE_3.get()));
            Enkephalin.get(p.serverLevel()).add(p.server, 1000);
            run(p, "projectminecraft identity terminal");
        });
        if (w == MIRROR + 20) toIndex(mc);
        if (w == MIRROR + 44) shot.accept("page_new");
        if (w == MIRROR + 46) click(mc, "extract");
        for (int k = 0; k < 6; k++) if (w == MIRROR + 52 + k * 11) shot.accept("extract_" + k);
        if (w == MIRROR + 130) IndexScenes.on(server, p -> {
            check("extracted: a card " + has(p, card) + ", Threads left " + has(p, thread), has(p, card) == 1 && has(p, thread) == Config.UPTIE_2.get() + Config.UPTIE_3.get());
            int at = p.getInventory().findSlotMatchingItem(new ItemStack(card));
            Identity.syncCard(p, p.getInventory().getItem(at), Identity.INDEX);
            check("synced", (Identity.synced(p) & 1 << Identity.INDEX) != 0 && has(p, card) == 0);
            Identity.sync(p);
            run(p, "projectminecraft identity terminal");
        });
        if (w == MIRROR + 150 && mc.screen instanceof MirrorScreen) {
            if (seen++ == 0) shot.accept("synced");
            click(mc, "uptie");
        }
        for (int k = 0; k < 4; k++) if (w == MIRROR + 156 + k * 14) shot.accept("uptie2_" + k);
        if (w == MIRROR + 260) IndexScenes.on(server, p -> check("uptie 2: tier " + Identity.tier(p, Identity.INDEX), Identity.tier(p, Identity.INDEX) == 2));
        if (w == MIRROR + 262) click(mc, "tab1");
        if (w == MIRROR + 264) click(mc, "skill3");
        if (w == MIRROR + 280) shot.accept("tier2_distortion_shut");
        if (w == MIRROR + 282) click(mc, "uptie");
        if (w == MIRROR + 400) IndexScenes.on(server, p -> check("uptie 3: tier " + Identity.tier(p, Identity.INDEX) + ", Threads left " + has(p, thread), Identity.tier(p, Identity.INDEX) == 3 && has(p, thread) == 0));
        // ---- its pages, worn
        if (w == PAGES - 10) IndexScenes.on(server, p -> {
            p.closeContainer();
            Identity.transform(p, Identity.INDEX);
            check("worn", Identity.active(p) == Identity.INDEX);
            IndexSlips.tourHold(p, true);
            IndexSlips.set(p, 6, 20);
            run(p, "projectminecraft identity terminal");
        });
        pages(mc, w - PAGES - 10, shot, "");
        if (w == SMALL - 10) {
            mc.setScreen(null);
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            IndexScenes.on(server, p -> run(p, "projectminecraft identity terminal"));
        }
        pages(mc, w - SMALL - 10, shot, "small_");
        // ---- a Thread run
        if (w == RUN - 6) {
            mc.setScreen(null);
            mc.options.guiScale().set(0);
            mc.resizeDisplay();
            IndexScenes.on(server, p -> run(p, "projectminecraft identity terminal"));
            wave = 0;
        }
        if (w == RUN + 14) toIndex(mc);
        if (w == RUN + 40) {
            click(mc, "run");
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        if (w > RUN + 60 && w < RUN + 400) IndexScenes.on(server, p -> {
            p.setHealth(p.getMaxHealth());
            List<Proselyte> l = p.serverLevel().getEntitiesOfClass(Proselyte.class, p.getBoundingBox().inflate(40), q -> q.isAlive() && ThreadRuns.ofRun(q));
            if (l.isEmpty() || l.get(0).tickCount < 60) return;
            check("wave " + (wave + 1) + ": " + l.size() + " Proselytes, after them: " + l.stream().filter(q -> q.getTarget() == p).count(), l.size() == wave + 2 && l.stream().allMatch(q -> q.getTarget() == p));
            wave++;
            for (Proselyte q : l) q.hurt(p.damageSources().playerAttack(p), 900);
        });
        if (w == RUN + 130) shot.accept("run");
        if (w == RUN + 405) IndexScenes.on(server, p -> {
            check("the run's won: " + has(p, thread) + " Index Thread, blindfolds left lying " + lies(p, Index.BLINDFOLD.get()) + ", Karma " + IndexData.karma(p),
                    wave == 3 && has(p, thread) == Config.THREAD_RUN_REWARD.get() && lies(p, Index.BLINDFOLD.get()) == 0 && IndexData.karma(p) == 0 && !ThreadRuns.running(p));
            IndexSlips.tourHold(p, false);
        });
        if (w == RUN + 410) mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    private static final String[] PAGE = {"tab0", "tab1", "skill1", "skill2", "skill3", "skill4", "tab2", "icon1"};

    private static void pages(Minecraft mc, int t, Consumer<String> shot, String pre) {
        if (t < 0 || t >= 30 + PAGE.length * 16) return;
        if (t == 12) toIndex(mc);
        int k = (t - 30) / 16, s = (t - 30) % 16;
        if (t < 30) return;
        if (s == 0) click(mc, PAGE[k]);
        if (s == 1 && k == 1) click(mc, "skill0");
        if (s == 14) shot.accept(pre + k + "_" + PAGE[k]);
        if (s == 15 && k == PAGE.length - 1) click(mc, "icon1");
    }
}
