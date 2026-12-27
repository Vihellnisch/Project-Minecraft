package com.slop.projectminecraft.index;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The tour's scenes under the staircase: the way down, the talk, his distortion; every move of his; his orders; the whole fight and what it leaves. */
public final class LoomScenes {
    private LoomScenes() {}

    static void check(String what, boolean ok) {
        IndexScenes.check(what, ok);
    }

    static void frame(Minecraft mc, String name) {
        ProxyScenes.frame(mc, name);
    }

    static Loom.Room room(ServerPlayer p) {
        return Loom.ROOMS.get(Loom.slotAt(p.getX()));
    }

    static void at(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        Vec3 v = Loom.spot(Loom.slotAt(p.getX()), x, z);
        p.teleportTo(p.serverLevel(), v.x, v.y + y, v.z, yaw, pitch);
    }

    static void fly(ServerPlayer p, boolean on) {
        p.setGameMode(on ? GameType.CREATIVE : GameType.SURVIVAL);
        p.getAbilities().flying = on;
        p.onUpdateAbilities();
    }

    /** Hard to kill, for a while. */
    static void tough(ServerPlayer p) {
        fly(p, false);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        p.setHealth(400);
        p.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
    }

    // =================================================================== the way down, the talk, the distortion

    public static final int LOOM = 1660;
    static int karma;

    public static void loom(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.gamma().set(0.5);
        mc.options.fov().set(70);
        mc.options.hideGui = w < 26 || w > 100 && w < 250 || w > 254 + Loom.TALK_T;
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            p.setGameMode(GameType.SURVIVAL);
            p.serverLevel().setDayTime(6000);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
        });
        if (w == 6) IndexScenes.on(server, p -> {
            IndexScenes.none(p);
            IndexData.edit(p, t -> t.putInt("obeyed", Loom.OBEYED - 1));
            IndexData.setGrace(p, 8);
            PrescriptTracker.Live l = PrescriptTracker.live(p);
            Members.give(p, l, new Prescript(5, Prescript.Kind.PLAIN, "Leap.", List.of(IndexScenes.easy()), "", 2000, 1, false, false, false), "hand", null);
            l.open.state = Prescript.State.OBEYED;
            Members.settle(p, l);
            check("the fifth obeyed at nine Grace sends them down", p.getInventory().hasAnyMatching(Slip::leadsDown));
            IndexScenes.none(p);
        });
        if (w == 10) IndexScenes.on(server, p -> {
            Stairway.Open o = Stairway.open(p);
            check("a staircase opens", o != null && p.serverLevel().getBlockState(o.top).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK));
            Vec3 a = Vec3.atBottomCenterOf(o.top.relative(o.dir, -5));
            p.teleportTo(p.serverLevel(), a.x, a.y + 1, a.z, o.dir.toYRot(), 28);
        });
        if (w == 24) shot.accept("stairs");
        if (w == 26) IndexScenes.on(server, p -> {
            Stairway.Open o = Stairway.OPEN.get(0);
            Vec3 a = Vec3.atBottomCenterOf(o.top);
            p.teleportTo(p.serverLevel(), a.x, a.y + 1, a.z, o.dir.toYRot(), 20);
        });
        if (w == 40) IndexScenes.on(server, p -> check("a step on it, and they're in the vault", Loom.in(p.level())));
        if (w == 60) shot.accept("arrive");
        if (w == 100) IndexScenes.on(server, p -> {
            Loom.Room r = room(p);
            check("Moirai, Yan and the loom are there", r != null && r.moirai != null && r.yan != null && r.works != null && p.serverLevel().getEntity(r.works) instanceof LoomWorks);
            fly(p, true);
            at(p, 0, 3.2, 19, 180, -2);
        });
        if (w == 130) shot.accept("hall");
        if (w == 132) IndexScenes.on(server, p -> at(p, 0, 2.2, 3, 180, -8));
        if (w == 150) shot.accept("loom");
        if (w == 152) IndexScenes.on(server, p -> at(p, -13, 5, -9, -128, 12));
        if (w == 170) shot.accept("wheels");
        if (w == 172) IndexScenes.on(server, p -> at(p, 4.5, 1.2, -4.2, 180, -6));
        if (w == 190) shot.accept("deeds");
        if (w == 192) IndexScenes.on(server, p -> at(p, 13, 3, 12, -80, 0));
        if (w == 210) shot.accept("pipes");
        if (w == 212) IndexScenes.on(server, p -> at(p, 0, 11, 28, 180, 24));
        if (w == 230) shot.accept("above");
        if (w == 250) IndexScenes.on(server, p -> {
            tough(p);
            at(p, 0.4, 0, -1.2, 180, 0);
        });
        int s = w - 254;
        for (int i = 0; i < Loom.TALK.length; i++) if (s == Loom.TALK[i].at() + 44) shot.accept("talk" + i);
        int c = s - Loom.TALK_T;
        if (c >= 0 && c < Loom.S_LEN + 6 && c % 2 == 0) frame(mc, String.format("tour_index_loom_distort_%03d", c));
        if (c == Loom.S_LEN + 30) {
            shot.accept("fight");
            IndexScenes.on(server, p -> {
                Loom.Room r = room(p);
                check("he's distorted, his hands with him, and it's a fight", r.part == Loom.Part.FIGHT && p.serverLevel().getEntity(r.boss) instanceof YanDistorted y && y.phase == YanDistorted.Phase.APART && y.left != null
                        && y.right != null && r.yan != null && p.serverLevel().getEntity(r.yan) == null);
                p.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 7));
                p.kill();
            });
        }
        if (c == Loom.S_LEN + 120) IndexScenes.on(server, p -> {
            check("dying there keeps their things", !Loom.in(p.level()) && p.getInventory().countItem(Items.DIAMOND) == 7 && p.getInventory().hasAnyMatching(Slip::leadsDown));
            check("the vault's empty behind them", Loom.ROOMS.isEmpty());
        });
        if (c == Loom.S_LEN + 124) IndexScenes.on(server, p -> Loom.enter(p, p.getUUID(), p.position()));
        if (c == Loom.S_LEN + 170) IndexScenes.on(server, p -> {
            check("back again, and Yan's on his feet", Loom.in(p.level()) && p.serverLevel().getEntity(room(p).yan) instanceof Yan);
            check("and nothing of the last fight's: health " + p.getHealth(), p.getHealth() >= p.getMaxHealth() && p.serverLevel().getEntitiesOfClass(YanDistorted.class, p.getBoundingBox().inflate(64)).isEmpty());
            at(p, 0, 4, 36.5, 0, 0);
        });
        if (c == Loom.S_LEN + 220) IndexScenes.on(server, p -> check("up the steps and out", !Loom.in(p.level())));
    }

    // =================================================================== every move

    record Take(String name, int length, double cam, double high, Consumer<ServerPlayer> go) {}

    static YanDistorted y;
    static Husk mark;

    private static void still() {
        y.order = y.slip = y.blade = y.brand = y.lock = 1 << 20;
        for (YanHand h : new YanHand[]{y.right, y.left}) if (h != null) h.rest = 1 << 20;
    }

    static final List<Take> TAKES = List.of(
            new Take("fist", 46, 11, 1.5, p -> y.right.begin(YanHand.FIST, mark)),
            new Take("compress", 56, 11, 2.0, p -> y.left.begin(YanHand.COMPRESS, mark)),
            new Take("flurry", 60, 10, 1.5, p -> y.right.begin(YanHand.FLURRY, mark)),
            new Take("brand", 52, 11, 1.5, p -> y.left.begin(YanHand.BRAND, mark)),
            new Take("lock", 48, 11.5, 1.5, p -> y.right.begin(YanHand.LOCK, mark)),
            new Take("orders", 90, 11, 2.4, p -> y.order = 1),
            new Take("limp", 110, 11, 1.5, p -> y.right.hurt(p.damageSources().mobAttack(mark), 400)),
            new Take("merged", 150, 14, 2.2, p -> {
                y.right.hurt(p.damageSources().mobAttack(mark), 400);
                y.left.hurt(p.damageSources().mobAttack(mark), 400);
            }),
            new Take("split", 60, 13, 2.2, p -> y.hurt(p.damageSources().mobAttack(mark), 400)),
            new Take("bent", 110, 11, 1.5, p -> {
                y.right.hurt(p.damageSources().mobAttack(mark), 400);
                y.left.hurt(p.damageSources().mobAttack(mark), 400);
            }),
            new Take("end", 240, 9, 1.2, p -> y.setHealth(0)));
    static final int SET = 30;

    public static int moves() {
        return 90 + TAKES.stream().mapToInt(t -> t.length + SET).sum();
    }

    public static void moves(Minecraft mc, MinecraftServer server, int w) {
        mc.options.gamma().set(0.7);
        mc.options.fov().set(60);
        mc.options.hideGui = true;
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            fly(p, true);
            Loom.enter(p, p.getUUID(), p.position());
        });
        if (w == 30) IndexScenes.on(server, p -> {
            Loom.Room r = room(p);
            ServerLevel sl = p.serverLevel();
            if (r.yan != null && sl.getEntity(r.yan) != null) sl.getEntity(r.yan).discard();
            y = YanDistorted.born(sl, Loom.spot(r.slot, 0, 2), 0, Loom.spot(r.slot, 0, LoomBuild.FIELD_Z));
            r.boss = y.getUUID();
            r.part = Loom.Part.FIGHT;
            sl.getEntity(r.works).tickCount = 100;
            ((LoomWorks) sl.getEntity(r.works)).blue(true);
            mark = EntityType.HUSK.create(sl);
            mark.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            mark.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            mark.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
            mark.setPersistenceRequired();
            mark.addTag("index_mark");
            mark.setHealth(1000);
            Vec3 m = Loom.spot(r.slot, 0, 13);
            mark.moveTo(m.x, m.y, m.z, 180, 0);
            sl.addFreshEntity(mark);
        });
        if (w == 50) IndexScenes.on(server, p -> y.hands());
        if (w == 84) IndexScenes.on(server, p -> {
            y.fight();
            still();
        });
        int from = 90;
        for (Take t : TAKES) {
            int s = w - from;
            from += t.length + SET;
            if (s < 0 || s >= t.length + SET) continue;
            if (s == 0) IndexScenes.on(server, p -> {
                Vec3 m = Loom.spot(Loom.slotAt(p.getX()), 0, 13);
                mark.moveTo(m.x, m.y, m.z, 180, 0);
                mark.setHealth(1000);
                mark.setDeltaMovement(Vec3.ZERO);
                if (!t.name.equals("split")) for (YanHand h : new YanHand[]{y.right, y.left}) if (!h.isRemoved() && h.limp() && y.phase != YanDistorted.Phase.MERGED) {
                    h.rouse(YanHand.WHOLE);
                    y.bent = 0;
                }
                still();
            });
            if (s <= SET) IndexScenes.on(server, p -> {
                Vec3 mid = y.position().add(mark.position()).scale(0.5);
                p.teleportTo(p.serverLevel(), mid.x - t.cam, mid.y * 0 + Loom.FLOOR + 1 + t.high, mid.z + 3.5, -90, 0);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
            });
            if (s == SET) IndexScenes.on(server, t.go);
            if (t.name.equals("orders") && (s == SET + 30 || s == SET + 60)) IndexScenes.on(server, p -> y.order = 1);
            if (t.name.equals("merged") && s == SET + 24) IndexScenes.on(server, p -> y.blade = 20);
            if (t.name.equals("limp") && s == SET + 50) IndexScenes.on(server, p -> {
                y.right.slack = 999;
                y.order = 1;
            });
            aim(mc, s < SET);
            if (s >= SET - 2 && !(t.name.equals("end") && s < SET)) frame(mc, String.format("tour_index_yan_%s_%03d", t.name, s - SET + 2));
            if (s == t.length + SET - 1) IndexScenes.on(server, p -> {
                float lost = 1000 - mark.getHealth();
                switch (t.name) {
                    case "fist", "compress", "flurry", "brand" -> check(String.format("%s: %.1f off its mark, Erosion %d", t.name, lost, IndexEffects.erosion(mark)), lost > 0 && y.right.state() == IndexMob.IDLE && y.left.state() == IndexMob.IDLE);
                    case "lock" -> check(String.format("lock: %.1f off its mark, locked: %s", lost, mark.hasEffect(IndexEffects.LOCKED)), lost > 0 && mark.hasEffect(IndexEffects.LOCKED));
                    case "orders" -> check("orders: attack " + y.attack + ", protect " + y.protect + ", vigil " + y.vigil, y.attack + y.protect + y.vigil > 0);
                    case "limp" -> check("limp, and repaired: " + y.right.getHealth(), y.right.getHealth() >= YanHand.BACK - 8 && !y.right.limp());
                    case "merged" -> check(String.format("merged: the blade took %.1f off its mark", lost), y.phase == YanDistorted.Phase.MERGED && lost > 0);
                    case "split" -> check("split at " + y.getHealth() + ", the hands back at " + y.right.getHealth(), y.phase == YanDistorted.Phase.SPLIT && !y.right.limp() && !y.left.limp());
                    case "bent" -> check("both limp: he's bent double (" + y.bent + ")", y.bent > 0 && y.state() == YanDistorted.BENT);
                    default -> check("himself again, then gone", y.isRemoved());
                }
            });
        }
    }

    private static float yaw, pitch;

    private static void aim(Minecraft mc, boolean snap) {
        if (y == null || mark == null || mc.level == null || !(mc.level.getEntity(mark.getId()) instanceof LivingEntity m)) return;
        Vec3 a = m.position();
        if (mc.level.getEntity(y.getId()) instanceof LivingEntity l) a = a.add(l.position()).scale(0.5);
        Vec3 to = a.add(0, 2.2, 0).subtract(mc.player.getEyePosition());
        float ty = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90, tp = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        float k = snap ? 1 : 0.12f;
        yaw += net.minecraft.util.Mth.wrapDegrees(ty - yaw) * k;
        pitch += (tp - pitch) * k;
        mc.player.setYRot(yaw);
        mc.player.yRotO = yaw;
        mc.player.setXRot(pitch);
        mc.player.xRotO = pitch;
    }

    // =================================================================== his orders, kept and not

    static final int EACH = 156;
    public static final int ORDERS = 90 + 20 * EACH;
    private static float before;

    private static void keys(Minecraft mc, boolean go, boolean bow, boolean leap) {
        mc.options.keyUp.setDown(go);
        mc.options.keyShift.setDown(bow);
        mc.options.keyJump.setDown(leap);
    }

    private static void look(Minecraft mc, boolean at) {
        if (!(mc.level.getEntity(y.getId()) instanceof LivingEntity l)) return;
        Vec3 to = l.position().add(0, 2.3, 0).subtract(mc.player.getEyePosition());
        mc.player.setYRot((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90 + (at ? 0 : 150));
        mc.player.setXRot(at ? (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())) : 10);
    }

    public static void orders(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.hideGui = false;
        if (w < 84) {
            moves(mc, server, w);
            mc.options.hideGui = false;
            return;
        }
        if (w == 84) IndexScenes.on(server, p -> {
            y.fight();
            still();
            tough(p);
            mark.discard();
        });
        int i = (w - 90) / EACH, s = (w - 90) % EACH;
        if (w < 90 || i >= 20) return;
        int k = i / 2;
        boolean keep = i % 2 == 0;
        if (s == 0) IndexScenes.on(server, p -> {
            still();
            at(p, 0, 0, 15, 180, 0);
            p.removeEffect(IndexEffects.EROSION);
            p.setHealth(300);
            y.orders.last = -1;
        });
        if (s == 8) IndexScenes.on(server, p -> {
            p.setHealth(300);
            y.orders.give(p.serverLevel(), k);
        });
        if (s < 8) keys(mc, false, false, false);
        else {
            // what each asks, done or not
            boolean go = k == Orders.MOVE && keep || k == Orders.STILL && !keep, leap = k == Orders.LEAP && keep && s % 14 < 3;
            keys(mc, go, k == Orders.BOW && keep, leap);
            if (k == Orders.NO_LOOK) look(mc, !keep);
            else if (k == Orders.LOOK) look(mc, keep);
            else if (k == Orders.TURN && keep) mc.player.setYRot(mc.player.getYRot() + 12);
            else if (k == Orders.MOVE) mc.player.setYRot(mc.player.getYRot() + 9);
            if (k == Orders.INK && keep && s == 50) IndexScenes.on(server, p -> p.teleportTo(y.orders.ink.x, y.orders.ink.y, y.orders.ink.z));
            if (k == Orders.NO_STRIKE && !keep && s == 60 || k == Orders.STRIKE && keep && s == 40)
                IndexScenes.on(server, p -> y.left.hurt(p.damageSources().playerAttack(p), 4));
        }
        if (s == 30 && keep) shot.accept("order" + k);
        if (s == 30 && i == 1 || s == 60 && k == Orders.STRIKE) shot.accept("order" + k + (keep ? "_kept" : "_not"));
        if (s == EACH - 1) IndexScenes.on(server, p -> check("order " + k + (keep ? " kept" : " not kept") + ": health " + (p.getHealth() - 300) + ", Erosion " + IndexEffects.erosion(p),
                keep ? p.getHealth() >= 302 && IndexEffects.erosion(p) == 0 : IndexEffects.erosion(p) == 2));
    }

    // =================================================================== the whole of it

    public static final int FIGHT = 4400;
    private static int over = -1, phases;
    private static float worst;
    private static Husk dummy;

    public static void fight(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.hideGui = false;
        mc.options.gamma().set(0.5);
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            IndexData.edit(p, t -> t.putBoolean("loom_heard", true));
            tough(p);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
            IndexScenes.none(p);
            Loom.enter(p, p.getUUID(), p.position());
        });
        if (w == 40) IndexScenes.on(server, p -> at(p, 0, 0, -1, 180, 0));
        if (w < 480) return;
        if (w == 480) IndexScenes.on(server, p -> {
            Loom.Room r = room(p);
            y = r.boss != null && p.serverLevel().getEntity(r.boss) instanceof YanDistorted b ? b : null;
            check("those who've heard it get the short of it, and the fight's on", r.part == Loom.Part.FIGHT && y != null);
        });
        if (y == null) return;
        if (over < 0) {
            // up close to whatever can be hit, and hitting it, as a good player might
            if (w % 11 == 0) IndexScenes.on(server, p -> {
                if (!y.fighting() || p.isDeadOrDying()) return;
                LivingEntity at = y.phase == YanDistorted.Phase.APART ? y.right.limp() ? y.left : y.right : y.phase == YanDistorted.Phase.SPLIT && y.bent <= 0 && !(y.right.limp() && y.left.limp()) && w % 3 != 0 ? y.right.limp() ? y.left : y.right : y;
                Vec3 d = YanHand.flat(p.position().subtract(at.position()));
                if (p.distanceTo(at) > 4.5) p.setDeltaMovement(d.scale(-0.9).add(0, 0.1, 0));
                p.hurtMarked = true;
                if (p.distanceTo(at) < 6) at.hurt(p.damageSources().playerAttack(p), 11);
                worst = Math.max(worst, 400 - p.getHealth());
                if (y.fighting()) phases |= 1 << y.phase.ordinal();
                if (p.getHealth() < 60) p.setHealth(400);
            });
            LivingEntity c = mc.level.getEntity(y.getId()) instanceof LivingEntity l ? l : null;
            if (c != null && !com.slop.projectminecraft.client.CinematicCamera.active()) look(mc, true);
            if (w % 90 == 0) shot.accept("fight_" + w);
            if (y.isRemoved()) over = w;
            if (w == 3600) check("he's beaten in good time (he's at " + y.getHealth() + ", " + y.phase + ")", false);
            return;
        }
        int s = w - over;
        if (s == 1) IndexScenes.on(server, p -> {
            check("beaten after " + (over - 480) + " ticks; phases " + Integer.toBinaryString(phases) + "; the lowest " + (400 - worst) + " of 400", phases == (1 << 1 | 1 << 2 | 1 << 3));
            var l = p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(40));
            check("he leaves " + l.stream().map(i -> i.getItem().toString()).toList(), l.stream().noneMatch(i -> i.getItem().is(Index.LOCKED_GREATSWORD.get())) && l.stream().anyMatch(i -> i.getItem().is(Index.FORGERS_STAMP.get()))
                    && l.stream().anyMatch(i -> i.getItem().is(Index.UNSENT_PRESCRIPT.get())));
            check("and they've beaten him", Loom.beaten(p));
        });
        if (s == 70) shot.accept("kneel");
        if (s == 200) IndexScenes.on(server, p -> {
            check("he's gone", p.serverLevel().getEntitiesOfClass(Yan.class, p.getBoundingBox().inflate(50)).isEmpty());
            at(p, 5, 0, -8.6, 180, 0);
            IndexData.edit(p, t -> t.putBoolean("card", true));                          // (not her gift: index_id_mirror has that)
            IndexScenes.none(p);                                                          // (one may have come of itself before the fight: she'd not offer)
            if (room(p).moirai != null && p.serverLevel().getEntity(room(p).moirai) instanceof Moirai m) m.mobInteract(p, InteractionHand.MAIN_HAND);
        });
        if (s == 216) shot.accept("pick");
        if (s == 218) {
            check("three to pick from", mc.screen instanceof com.slop.projectminecraft.client.index.ChoiceScreen);
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new IndexNet.Pick(1));
            mc.setScreen(null);
        }
        if (s == 226) IndexScenes.on(server, p -> {
            check("hers is theirs", PrescriptTracker.live(p).open != null && !PrescriptTracker.live(p).open.forged);
            IndexScenes.none(p);
            karma = IndexData.karma(p);
            Choices.offer(p, true);
        });
        if (s == 240) shot.accept("forge");
        if (s == 242) {
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new IndexNet.Pick(0));
            mc.setScreen(null);
        }
        if (s == 250) IndexScenes.on(server, p -> {
            if (y.isRemoved()) check("a forged one: Karma " + karma + " to " + IndexData.karma(p), PrescriptTracker.live(p).open != null && PrescriptTracker.live(p).open.forged && IndexData.karma(p) == karma + Choices.FORGERY);
            IndexScenes.none(p);
        });
        if (s == 490) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            IndexScenes.on(server, p -> {
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Index.UNSENT_PRESCRIPT.get(), 2));
                at(p, 0, 0, 22, 180, 0);
                Index.UNSENT_PRESCRIPT.get().use(p.level(), p, InteractionHand.MAIN_HAND);
                check("an Unsent Prescript is used up", p.getMainHandItem().getCount() == 1);
            });
        }
        if (s == 530) IndexScenes.on(server, p -> check("and he's back", room(p).yan != null && p.serverLevel().getEntity(room(p).yan) instanceof Yan));
        if (s == 540) phases = -2;
    }

    /** (Everything's been seen.) */
    public static boolean fought() {
        return phases == -2;
    }
}
