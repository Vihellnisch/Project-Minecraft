package com.slop.projectminecraft.index;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The tour's scenes of the Proxies: every move of each, locked and unlocked, from the side; the walk with its errands; the hunt. */
public final class ProxyScenes {
    private ProxyScenes() {}

    static void log(String s) {
        IndexScenes.log(s);
    }

    static void check(String what, boolean ok) {
        IndexScenes.check(what, ok);
    }

    /** One take: the state, how far off its target is, how far off the camera. */
    record Take(String name, int state, boolean unlocked, double far, double cam, int length) {}

    static List<Take> takes(String who) {
        List<Take> l = new ArrayList<>();
        for (int u = 0; u < 2; u++) {
            boolean un = u == 1;
            if (un) l.add(new Take("unlock", Proxy.UNLOCK, false, 3.4, who.equals("gloria") ? 6.5 : 5, 40));
            switch (who) {
                case "esther" -> {
                    l.add(new Take("cut", Proxy.CUT, un, 2.8, 5.5, un ? 44 : 27));
                    l.add(new Take("thrust", Proxy.THRUST, un, 5.5, 7.5, 34));
                    l.add(new Take("guard", Proxy.GUARD, un, 2.4, 5.5, 36));
                    if (un) l.add(new Take("flower", Proxy.FLOWER, true, 3.6, 7, 64));
                }
                case "hubert" -> {
                    l.add(new Take("knuckles", Proxy.KNUCKLES, un, 2.8, 5.5, un ? 52 : 32));
                    l.add(new Take("sweep", Proxy.SWEEP, un, 3, 5.5, un ? 46 : 27));
                    l.add(new Take("ram", Proxy.RAM, un, 6.5, 8.5, 38));
                    l.add(new Take("slam", Proxy.SLAM, un, 3.6, 6.5, 46));
                    if (un) l.add(new Take("finish", Proxy.FINISH, true, 3, 8, 62));
                }
                default -> {
                    l.add(new Take("whip", Proxy.WHIP, un, 4.2, 8.5, un ? 48 : 27));
                    l.add(new Take("whirl", Proxy.WHIRL, un, 3.8, 9, un ? 48 : 27));
                    l.add(new Take("chains", Proxy.CHAINS, un, 8, 9.5, 66));
                    if (un) l.add(new Take("fan", Proxy.FAN, true, 7, 10, 48));
                }
            }
        }
        return l;
    }

    static final int SET = 14;

    public static int length(String who) {
        return 30 + takes(who).stream().mapToInt(t -> t.length + SET).sum();
    }

    static Proxy x;
    static final List<Husk> MARKS = new ArrayList<>();
    private static final List<net.minecraft.world.entity.Entity> LINE = new ArrayList<>();
    static float had;

    public static void moves(Minecraft mc, MinecraftServer server, int w, String who, String shot) {
        mc.options.hideGui = true;
        mc.options.fov().set(46);
        mc.options.gamma().set(1.0);
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            p.setGameMode(GameType.CREATIVE);
            x = (switch (who) {
                case "esther" -> Index.ESTHER;
                case "hubert" -> Index.HUBERT;
                default -> Index.GLORIA;
            }).get().create(p.level());
            x.told = true;
            x.setInvulnerable(true);                                                         // (the marks hit back)
            x.moveTo(PrescriptTrial.o.x, PrescriptTrial.o.y, PrescriptTrial.o.z, 0, 0);
            p.level().addFreshEntity(x);
            MARKS.clear();
            for (int i = 0; i < 3; i++) {
                Husk h = EntityType.HUSK.create(p.level());
                h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                h.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.75);
                h.setPersistenceRequired();
                h.moveTo(PrescriptTrial.o.x + 30 + i * 2, PrescriptTrial.o.y, PrescriptTrial.o.z, 180, 0);
                p.level().addFreshEntity(h);
                MARKS.add(h);
            }
        });
        // how tall she is beside the others
        if (who.equals("gloria") && w == 1) IndexScenes.on(server, p -> {
            p.serverLevel().setDayTime(6000);
            List<net.minecraft.world.entity.Mob> l = List.of(Index.PROSELYTE.get().create(p.level()), Index.ESTHER.get().create(p.level()), Index.HUBERT.get().create(p.level()), x);
            for (int i = 0; i < 4; i++) {
                var m = l.get(i);
                m.setNoAi(true);
                m.moveTo(PrescriptTrial.o.x + 2.4 - i * 1.7 - (i == 3 ? 0.6 : 0), PrescriptTrial.o.y, PrescriptTrial.o.z, 0, 0);
                m.setYBodyRot(0);
                m.setYHeadRot(0);
                if (m != x) {
                    p.level().addFreshEntity(m);
                    LINE.add(m);
                }
            }
            p.teleportTo(p.serverLevel(), PrescriptTrial.o.x - 0.5, PrescriptTrial.o.y, PrescriptTrial.o.z + 7.5, 180, 0);
        });
        if (who.equals("gloria") && w == 17) frame(mc, shot + "_lineup_00");
        if (who.equals("gloria") && w == 19) IndexScenes.on(server, p -> {
            LINE.forEach(net.minecraft.world.entity.Entity::discard);
            LINE.clear();
            x.setNoAi(false);
        });
        int at = 20;
        for (Take t : takes(who)) {
            int s = w - at;
            at += t.length + SET;
            if (s < 0 || s >= t.length + SET) continue;
            if (s == 0) IndexScenes.on(server, p -> {
                x.moveTo(PrescriptTrial.o.x, PrescriptTrial.o.y, PrescriptTrial.o.z, 0, 0);
                x.setDeltaMovement(Vec3.ZERO);
                p.serverLevel().setDayTime(t.unlocked || t.state == Proxy.UNLOCK ? 13150 : 6000);
                boolean three = t.name.equals("fan") || t.name.equals("whirl");
                for (int i = 0; i < 3; i++) {
                    Husk h = MARKS.get(i);
                    h.setHealth(1000);
                    h.setDeltaMovement(Vec3.ZERO);
                    double a = i == 0 ? 0 : Math.toRadians(i == 1 ? 26 : -26) * (t.name.equals("whirl") ? 4.6 : 1);
                    h.moveTo(PrescriptTrial.o.x + (i > 0 && !three ? 30 + i * 2 : Math.sin(a) * t.far), PrescriptTrial.o.y, PrescriptTrial.o.z + Math.cos(a) * t.far, 180, 0);
                    h.setYHeadRot(180);
                }
                x.setTarget(MARKS.get(0));
                // (from their sword side, a little ahead of them)
                double mid = PrescriptTrial.o.z + t.far * (t.cam > 7 ? 0.6 : 0.5), a = Math.toRadians(20);
                p.teleportTo(p.serverLevel(), PrescriptTrial.o.x - t.cam * Math.cos(a), PrescriptTrial.o.y, mid + t.cam * Math.sin(a), -90 - 20, 6);
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
            });
            if (s == SET) IndexScenes.on(server, p -> {
                had = x.getHealth();
                x.setTarget(MARKS.get(0));
                x.faceAt(MARKS.get(0));
                if (t.state == Proxy.UNLOCK) x.unlock();
                else x.begin(t.state);
            });
            if (t.name.equals("guard") && s == SET + 11) IndexScenes.on(server, p -> {
                boolean hurt = x.hurt(p.damageSources().mobAttack(MARKS.get(0)), 6);
                check(who + " parries and answers", !hurt && x.state() == Proxy.RIPOSTE && x.getHealth() == had);
            });
            aim(mc, s < SET);
            if (s >= SET - 2) frame(mc, String.format("%s_%s%s_%02d", shot, t.name, t.unlocked ? "2" : "", s - SET + 2));
            if (s == t.length + SET - 1) IndexScenes.on(server, p -> {
                float lost = 1000 - MARKS.get(0).getHealth(), side = 2000 - MARKS.get(1).getHealth() - MARKS.get(2).getHealth();
                if (t.state == Proxy.UNLOCK) check(who + " unlocks", x.unlocked());
                else check(String.format("%s %s%s: %.1f off its mark%s, idle again: %s", who, t.name, t.unlocked ? " unlocked" : "", lost, side > 0 ? String.format(", %.1f off those beside it", side) : "",
                        x.state() == IndexMob.IDLE), lost > 0 && x.state() == IndexMob.IDLE);
            });
        }
    }

    /** The camera on what's between them (and on nothing the mouse says). */
    static void aim(Minecraft mc, boolean snap) {
        if (x == null || MARKS.isEmpty() || !(mc.level.getEntity(x.getId()) instanceof LivingEntity a) || mc.level.getEntity(MARKS.get(0).getId()) == null) return;
        double k = x.state() == Proxy.UNLOCK ? 1 : 0.62;
        Vec3 b = mc.level.getEntity(MARKS.get(0).getId()).position(), to = a.position().scale(k).add(b.scale(1 - k)).subtract(mc.player.position());
        float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90;
        if (snap) yawNow = yaw;
        yawNow += net.minecraft.util.Mth.wrapDegrees(yaw - yawNow) * 0.22f;
        mc.player.setYRot(yawNow);
        mc.player.yRotO = yawNow;
        mc.player.setXRot(6);
    }

    private static float yawNow;

    /** A frame for a GIF, half size. */
    static void frame(Minecraft mc, String name) {
        var im = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        net.minecraft.Util.ioPool().execute(() -> {
            try (im; var out = new com.mojang.blaze3d.platform.NativeImage(im.getWidth() / 2, im.getHeight() / 2, false)) {
                im.resizeSubRectTo(0, 0, im.getWidth(), im.getHeight(), out);
                java.io.File d = new java.io.File(mc.gameDirectory, "frames");
                d.mkdirs();
                out.writeToFile(new java.io.File(d, name + ".png"));
            } catch (Exception e) {
                log("BAD frame " + name + ": " + e);
            }
        });
    }

    // ------------------------------------------------------------------ the walk

    public static final int WALK = 1560;
    static int[] seen = new int[8];
    static LivingEntity villager;

    public static void walk(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.hideGui = w < 170;
        mc.options.gamma().set(1.0);
        w -= 60;                                                                              // (the world's still settling)
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            p.setGameMode(GameType.CREATIVE);                                                 // (blindfold on: one of theirs is let by)
            p.serverLevel().setDayTime(13050);
            x = null;
            for (int i = 0; i < 20 && x == null; i++) x = Procession.send(p.serverLevel(), p, 0, 22, 6);
            check("a Proxy and six behind", x != null && x.walk.file.size() == 6);
            // along the z axis, past the camera
            Vec3 o = PrescriptTrial.o;
            var file = List.copyOf(x.walk.file);
            x.walk = new Procession(0);
            x.walk.file.addAll(file);
            x.moveTo(o.x - 5, o.y, o.z - 9, 0, 0);
            for (int i = 0; i < 6; i++) file.get(i).moveTo(o.x - 5 + (i % 2 == 0 ? 0.75 : -0.75), o.y, o.z - 11 - i / 2 * 1.5, 0, 0);
            p.teleportTo(p.serverLevel(), o.x + 1.5, o.y + 0.4, o.z + 1, 105, 8);
        });
        // (going backwards before them)
        if (w > 1 && w < 104) IndexScenes.on(server, p -> p.teleportTo(p.serverLevel(), x.getX() - 4.2, x.getY() + 0.5, x.getZ() + 2.6, -128, 13));
        if (w >= 12 && w < 100 && w % 2 == 0) frame(mc, String.format("tour_index_walk_go_%02d", (w - 12) / 2));
        if (w == 12 || w == 98) IndexScenes.on(server, p -> log("the Proxy's at " + x.position()));
        // somebody in their way: it's their own idea what to do about them
        if (w == 110) IndexScenes.on(server, p -> {
            villager = EntityType.VILLAGER.create(p.level());
            Vec3 at = x.position().add(0, 0, 9);
            villager.moveTo(at.x + 2, at.y, at.z, 180, 0);
            villager.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            p.level().addFreshEntity(villager);
        });
        int at0 = w;
        if (w > 110 && w < 300) IndexScenes.on(server, p -> {
            if (x.walk.passer == villager && seen[0]++ == 0) log("ok   orders about a villager, by themselves, after " + (at0 - 110) + " ticks");
        });
        if (w == 300) IndexScenes.on(server, p -> {
            check("... had to do with the villager", seen[0] > 0);
            villager.discard();
        });
        for (int e = 0; e < Procession.ERRANDS; e++) {
            int at = 310 + e * 190, what = e;
            if (w == at) IndexScenes.on(server, p -> {
                p.setGameMode(GameType.SURVIVAL);
                p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                p.setHealth(20);
                p.getInventory().clearContent();
                p.teleportTo(p.serverLevel(), x.getX() + 3, x.getY(), x.getZ() + 3, 45, 10);
                x.walk.start(x, p, what);
            });
            if (w == at + 4) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (w >= at + 4 && w < at + 185) mc.player.setXRot(28);
            if (w >= at + 6 && w < at + 170 && w % 2 == 0 && (e == Procession.BOW || e == Procession.GIFT)) frame(mc, String.format("tour_index_walk_%s_%02d", Procession.NAMES[e], (w - at - 6) / 2));
            if (w == at + 90) shot.accept(Procession.NAMES[e]);
            if (w == at + 186) IndexScenes.on(server, p -> {
                boolean got = !p.getInventory().isEmpty() || !p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(5)).isEmpty();
                check("errand " + Procession.NAMES[what] + (what == Procession.GIFT ? ", something handed over: " + got : what == Procession.BLOW ? ", struck once: health " + p.getHealth() : ", over: " + (x.walk.passer == null)),
                        what == Procession.GIFT ? got : what == Procession.BLOW ? p.getHealth() < 20 && p.getHealth() >= 16 : x.walk.passer == null || what == Procession.STARE);
            });
        }
        if (w == 1262) IndexScenes.on(server, p -> {
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2000, 3, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 2000, 4, false, false));
            x.walk.file.get(2).hurt(p.damageSources().playerAttack(p), 3);
        });
        if (w == 1290) IndexScenes.on(server, p -> check("strike one and they're all at you", x.getTarget() == p && x.fighting() && x.walk.file.stream().allMatch(q -> q.getTarget() == p)));
        if (w == 1330) shot.accept("all");
        if (w == 1335) IndexScenes.on(server, p -> {
            p.setGameMode(GameType.CREATIVE);
            p.serverLevel().setDayTime(1000);
        });
        if (w == 1490) IndexScenes.on(server, p -> {
            check("let be, and by day they're gone", p.level().getEntitiesOfClass(IndexMob.class, p.getBoundingBox().inflate(80)).isEmpty());
            mc.execute(() -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        });
    }

    // ------------------------------------------------------------------ the hunt

    public static final int HUNT = 2300;
    static float took, last;
    static boolean unlockedOnce;

    private static List<Proxy> out(ServerPlayer p) {
        return HuntDirector.OUT.getOrDefault(p.getUUID(), List.of());
    }

    private static void ready(ServerPlayer p, int karma, long time) {
        IndexScenes.none(p);
        Karma.set(p, karma);
        IndexData.edit(p, t -> {
            t.putInt("cruelty", 1 << 20);
            t.putInt("collect", 1 << 20);
        });
        p.serverLevel().setDayTime(time);
        p.setHealth(p.getMaxHealth());
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100000, 3, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100000, 3, false, false));
    }

    /** ({@code w}: they're looked at, and struck now and then as a player would.) */
    private static void spar(Minecraft mc, MinecraftServer server, int w, int every, float hit) {
        IndexScenes.on(server, p -> {
            if (p.getHealth() < last) took += last - p.getHealth();
            last = p.getHealth();
            List<Proxy> l = out(p);
            if (l.isEmpty()) return;
            Proxy q = l.stream().filter(z -> !z.gone()).min(java.util.Comparator.comparingDouble(z -> z.distanceToSqr(p))).orElse(null);
            if (q == null) return;
            unlockedOnce |= q.unlocked();
            if (w % every == 0 && q.distanceTo(p) < 6) {
                q.invulnerableTime = 0;
                q.hurt(p.damageSources().playerAttack(p), hit);
            }
            Vec3 d = q.position().subtract(p.position());
            float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
            mc.execute(() -> {
                if (mc.player == null) return;
                mc.player.setYRot(mc.player.getYRot() + net.minecraft.util.Mth.wrapDegrees(yaw - mc.player.getYRot()) * 0.3f);
                mc.player.setXRot(8);
            });
        });
    }

    public static void hunt(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.hideGui = false;
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            IndexData.edit(p, t -> t.putInt("proxy", 1));
            ready(p, 80, 6000);
        });
        if (w == 60) IndexScenes.on(server, p -> {
            check("by day nobody's sent", HuntDirector.COMING.isEmpty() && out(p).isEmpty());
            p.server.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
            p.serverLevel().setDayTime(16000);
        });
        if (w == 100) IndexScenes.on(server, p -> {
            check("nor on Peaceful", HuntDirector.COMING.isEmpty() && out(p).isEmpty());
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        });
        if (w == 125) IndexScenes.on(server, p -> check("warned at night", HuntDirector.COMING.containsKey(p.getUUID())));
        if (w == 130) shot.accept("warned");
        if (w == 250) IndexScenes.on(server, p -> check("Karma 80: Hubert comes, whom the slip named, alone: " + out(p).stream().map(z -> z.who).toList(), out(p).size() == 1 && out(p).get(0).is("hubert")));
        if (w > 250 && w < 800) spar(mc, server, w, 14, w < 700 ? 6 : 30);
        if (w == 300) shot.accept("one");
        if (w == 520) shot.accept("one_later");
        if (w == 800) IndexScenes.on(server, p -> {
            log(String.format("Hubert took %.0f off them (after armour and resistance), unlocked: %s", took, unlockedOnce));
            check("he unlocked partway", unlockedOnce);
            check("they lived", Blindfold.worn(p));
            check("one beaten: Karma " + IndexData.karma(p), IndexData.karma(p) == 60 && out(p).stream().allMatch(Proxy::gone));
            for (Proxy q : p.level().getEntitiesOfClass(Proxy.class, p.getBoundingBox().inflate(80))) q.discard();
            ready(p, 80, 16000);
        });
        if (w == 940) IndexScenes.on(server, p -> {
            check("and no second one the same night", out(p).isEmpty() && !HuntDirector.COMING.containsKey(p.getUUID()));
            took = 0;
            ready(p, 100, 24000 + 16000);
        });
        if (w == 1080) IndexScenes.on(server, p -> check("Karma 100: all three: " + out(p).stream().map(z -> z.who).toList(), out(p).size() == 3));
        if (w > 1080 && w < 1500) spar(mc, server, w, 16, 3);
        if (w == 1130) shot.accept("three");
        if (w == 1280) shot.accept("three_later");
        if (w == 1500) IndexScenes.on(server, p -> {
            log(String.format("the three took %.0f off them in 21 seconds (after armour and resistance)", took));
            Proxy q = out(p).stream().filter(z -> z.is("esther")).findFirst().orElse(null);
            if (q != null) q.hurt(p.damageSources().playerAttack(p), 1000);
        });
        if (w == 1504) IndexScenes.on(server, p -> {
            // (she may have parried it)
            for (Proxy q : out(p)) if (q.is("esther") && q.isAlive()) q.hurt(p.damageSources().genericKill(), 10000);
        });
        if (w == 1510) IndexScenes.on(server, p -> {
            check("one of the three beaten: Karma still " + IndexData.karma(p) + ", crossed off: " + IndexData.data(p).getInt("beaten"), IndexData.karma(p) == 100 && IndexData.data(p).getInt("beaten") == 1);
            check("... so only two are due next time", HuntDirector.due(p) == 6);
            Karma.set(p, 0);
        });
        if (w == 1580) IndexScenes.on(server, p -> {
            check("atoned: the others go home", p.level().getEntitiesOfClass(Proxy.class, p.getBoundingBox().inflate(80)).isEmpty() && IndexData.data(p).getInt("beaten") == 0);
            ready(p, 100, 48000 + 16000);
        });
        if (w == 1720) IndexScenes.on(server, p -> {
            check("the next night, all three again", out(p).size() == 3);
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        });
        if (w == 1960) IndexScenes.on(server, p -> {
            check("the blindfold off, a hunt that's out goes on", !IndexData.member(p) && out(p).stream().filter(z -> !z.gone()).count() == 3);
            for (Proxy q : List.copyOf(out(p))) q.hurt(p.damageSources().genericKill(), 10000);
        });
        if (w == 1968) IndexScenes.on(server, p -> check("all three beaten: Karma " + IndexData.karma(p), IndexData.karma(p) == 0));
        if (w == 1980) shot.accept("over");
        if (w == 1985) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            // they fall, and whoever came for them goes
            ready(p, 100, 72000 + 16000);
        });
        if (w == 2120) IndexScenes.on(server, p -> {
            check("(sent again)", !out(p).isEmpty());
            p.removeAllEffects();
            p.hurt(p.damageSources().genericKill(), 10000);
        });
        if (w == 2290) IndexScenes.on(server, p -> check("they've fallen: the Proxies have gone, Karma still " + IndexData.karma(p), p.serverLevel().getEntitiesOfClass(Proxy.class, p.getBoundingBox().inflate(120)).isEmpty()
                && IndexData.karma(p) == 100));
    }
}
