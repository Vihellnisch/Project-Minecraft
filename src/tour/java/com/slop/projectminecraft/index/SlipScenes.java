package com.slop.projectminecraft.index;

import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.IndexKit;
import com.slop.projectminecraft.identity.IndexSlips;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Husk;

/** The Index Messenger's paper slips: index_id_slips (each by itself, one after another), index_id_fight (as they come). */
public final class SlipScenes {
    private SlipScenes() {}

    /** One slip: written, what's done about it tick by tick, and what it should have come to. */
    private record Case(String name, int kind, int length, int grace, int karma, Act act) {}

    private interface Act {
        void at(Minecraft mc, MinecraftServer s, int t);
    }

    private static final List<Case> CASES = new ArrayList<>();
    private static Husk other;
    private static float hurt;
    private static int[] was = new int[5];
    private static Wolf dog;

    private static void check(String what, boolean ok) {
        IndexScenes.check(what, ok);
    }

    private static void add(String name, int kind, int length, int grace, int karma, Act a) {
        CASES.add(new Case(name, kind, length, grace, karma, a));
    }

    private static void swing(MinecraftServer s) {
        MessengerScenes.act(s, Identity.A_SKILL, 0);
    }

    private static void struck(MinecraftServer s, float by) {
        IndexScenes.on(s, p -> {
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(MessengerScenes.dummy), by);
        });
    }

    static {
        // kept (Grace starts at 0 and Karma at 20 each time)
        add("volition, on the marked one", IndexSlips.VOLITION, 60, 2, 15, (mc, s, t) -> {
            if (t == 14 || t == 19 || t == 27) swing(s);
        });
        add("will, on the marked one", IndexSlips.WILL, 50, 2, 15, (mc, s, t) -> {
            if (t == 14) MessengerScenes.act(s, Identity.A_USE, 0);
        });
        add("brand, on the marked one", IndexSlips.BRAND, 55, 2, 15, (mc, s, t) -> {
            if (t == 14) MessengerScenes.act(s, Identity.A_USE, 1);
        });
        add("blade, on the marked one", IndexSlips.BLADE, 70, 2, 15, (mc, s, t) -> {
            if (t == 14) MessengerScenes.act(s, Identity.A_USE, 1);
        });
        add("faith, and answered on the marked one", IndexSlips.FAITH, 60, 2, 15, (mc, s, t) -> {
            if (t == 14) MessengerScenes.act(s, Identity.A_MOUNT, 0);
            if (t == 22) struck(s, 4);
        });
        add("faith, and nobody came", IndexSlips.FAITH, 60, 1, 15, (mc, s, t) -> {
            if (t == 14) MessengerScenes.act(s, Identity.A_MOUNT, 0);
        });
        add("will, on somebody else", IndexSlips.WILL, 80, 1, 15, (mc, s, t) -> {
            if (t == 1) far(s, IndexSlips.WILL);
            if (t == 14) MessengerScenes.act(s, Identity.A_USE, 0);
            if (t == 79) gone(s);
        });
        add("volition, on somebody else", IndexSlips.VOLITION, 60, 1, 15, (mc, s, t) -> {
            if (t == 1) far(s, IndexSlips.VOLITION);
            if (t == 14 || t == 19 || t == 27) swing(s);
            if (t == 59) gone(s);
        });
        add("the marked one dies: somebody else", IndexSlips.WILL, 60, 2, 15, (mc, s, t) -> {
            if (t == 1) far(s, IndexSlips.WILL);
            if (t == 8) gone(s);
            if (t == 12) IndexScenes.on(s, p -> check("marked anew", IndexSlips.tourMark(p) == MessengerScenes.dummy));
            if (t == 14) MessengerScenes.act(s, Identity.A_USE, 0);
        });
        add("not struck", IndexSlips.UNSTRUCK, 150, 1, 15, (mc, s, t) -> {});
        add("from behind", IndexSlips.BEHIND, 40, 1, 15, (mc, s, t) -> {
            if (t == 2) IndexScenes.on(s, p -> {
                MessengerScenes.dummy.setYRot(0);
                MessengerScenes.dummy.setYBodyRot(0);
                MessengerScenes.dummy.setYHeadRot(0);
            });
            if (t == 14) swing(s);
        });
        add("bowed, then struck", IndexSlips.BOW, 60, 1, 15, (mc, s, t) -> {
            mc.options.keyShift.setDown(t > 8 && t < 30);
            if (t == 34) swing(s);
        });
        add("looked away", IndexSlips.AWAY, 40, 1, 15, (mc, s, t) -> {
            if (t > 4) mc.player.setXRot(-80);
            if (t == 14) swing(s);
            if (t == 39) mc.player.setXRot(0);
        });
        add("stood and waited", IndexSlips.WAIT, 70, 1, 15, (mc, s, t) -> {});
        add("off the ground", IndexSlips.AIR, 50, 1, 15, (mc, s, t) -> {
            mc.options.keyJump.setDown(t > 10 && t < 14);
            if (t == 13) swing(s);
        });
        add("struck nobody", IndexSlips.NOBODY, 140, 1, 15, (mc, s, t) -> {});
        add("turned", IndexSlips.TURN, 50, 1, 15, (mc, s, t) -> {
            if (t > 5 && t < 26) mc.player.setYRot(mc.player.getYRot() + 18);
        });
        // and not
        add("will, let go", IndexSlips.WILL, 250, 0, 30, (mc, s, t) -> {});
        add("struck", IndexSlips.UNSTRUCK, 60, 0, 30, (mc, s, t) -> {
            if (t == 20 || t == 50) struck(s, 2);                                   // (the first's too soon to count)
            if (t == 30) IndexScenes.on(s, p -> check("it can't be broken before it's read", IndexSlips.tourState(p)[0] == IndexSlips.UNSTRUCK));
        });
        add("struck, but the shield had it", IndexSlips.UNSTRUCK, 150, 1, 15, (mc, s, t) -> {
            if (t == 46) MessengerScenes.act(s, Identity.A_MOUNT, 0);
            if (t == 52) struck(s, 3);
        });
        add("struck somebody", IndexSlips.NOBODY, 70, 0, 30, (mc, s, t) -> {
            if (t == 45) swing(s);
        });
        add("said something", IndexSlips.WAIT, 40, 0, 30, (mc, s, t) -> {
            if (t == 20) mc.player.connection.sendChat("no");
        });
        add("off the ground, but it was on it", IndexSlips.AIR, 40, 0, 20, (mc, s, t) -> {
            if (t == 14) swing(s);
        });
        add("nobody left to do it to", IndexSlips.BRAND, 40, 0, 20, (mc, s, t) -> {
            if (t == 10) IndexScenes.on(s, p -> MessengerScenes.dummy.discard());
        });
        // their own
        add("forged, and kept", IndexSlips.TURN, 60, 1, 30, (mc, s, t) -> {
            if (t == 12) MessengerScenes.act(s, Identity.A_MOUNT, 1);
            if (t == 16) IndexScenes.on(s, p -> check("Forge: their own, 15 Karma more (" + IndexSlips.karma(p) + "), no guard up", IndexSlips.tourState(p)[0] == IndexSlips.FORGED && IndexSlips.karma(p) == 35
                    && IndexKit.tourState(p)[0] == IndexKit.S_NONE));
            if (t == 26) MessengerScenes.act(s, Identity.A_MOUNT, 1);
            if (t == 30) IndexScenes.on(s, p -> check("not a second time", IndexSlips.karma(p) == 35));
            if (t == 32) swing(s);
        });
        add("nine of Grace: let go, no Karma", IndexSlips.BRAND, 250, 9, 20, (mc, s, t) -> {
            if (t == 1) IndexScenes.on(s, p -> IndexSlips.set(p, 9, 20));
        });
    }

    /** Somebody else, eleven blocks off, and that one marked. */
    private static void far(MinecraftServer s, int kind) {
        IndexScenes.on(s, p -> {
            other = EntityType.HUSK.create(p.level());
            other.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            other.setHealth(1000);
            other.setNoAi(true);
            other.moveTo(MessengerScenes.AT.x + 6, MessengerScenes.AT.y, MessengerScenes.AT.z + 9, 180, 0);
            p.serverLevel().addFreshEntity(other);
            for (int i = 0; i < 80 && IndexSlips.tourMark(p) != other; i++) IndexSlips.write(p, kind);
            check("the far one's marked", IndexSlips.tourMark(p) == other);
        });
    }

    private static void gone(MinecraftServer s) {
        IndexScenes.on(s, p -> other.discard());
    }

    private static final int START = 60, REST = 460;

    public static int length() {
        return START + CASES.stream().mapToInt(c -> c.length + 14).sum() + REST;
    }

    public static void slips(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, p -> {
            MessengerScenes.become(p);
            IndexSlips.tourHold(p, true);
        });
        if (w < START) return;
        MessengerScenes.mine(mc);
        int at = START, i = 0;
        for (Case c : CASES) {
            int t = w - at, len = c.length + 14;
            if (t < len) {
                String n = c.name.replaceAll("[^a-z]+", "_");
                if (t == 0) {
                    mc.options.keyShift.setDown(false);
                    mc.options.keyJump.setDown(false);
                    MessengerScenes.again(server, 3, 0, c.kind == IndexSlips.BLADE);
                    IndexScenes.on(server, p -> MessengerScenes.dummy.setTarget(p));
                }
                if (t == 3) IndexScenes.on(server, p -> {
                    IndexSlips.set(p, 0, 20);
                    IndexSlips.write(p, c.kind);
                });
                if (t >= 4) c.act.at(mc, server, t - 4);
                if (t == 15) shot.accept(n);
                if (t == len - 1) IndexScenes.on(server, p -> {
                    int[] o = IndexSlips.tourState(p);
                    boolean open = c.grace == 0 && c.karma == 20 && c.kind == IndexSlips.AIR;
                    check(c.name + ": Grace " + o[1] + ", Karma " + o[2] + (o[0] >= 0 ? ", still open" : ""), o[1] == c.grace && o[2] == c.karma && o[0] >= 0 == open);
                });
                return;
            }
            at += len;
            i++;
        }
        rest(mc, server, w - at, shot);
    }

    /** What Grace, Karma and the boons do. */
    private static void rest(Minecraft mc, MinecraftServer server, int t, Consumer<String> shot) {
        // one swing: plain; with the slip asking for it; with nine of Grace
        for (int i = 0; i < 4; i++) {
            final int k = i;
            if (t == i * 30) MessengerScenes.again(server, 3, 0, false);
            if (t == i * 30 + 3) IndexScenes.on(server, p -> {
                IndexSlips.tourHold(p, true);
                IndexSlips.set(p, k == 2 ? 5 : k == 3 ? 9 : 0, 0);
                if (k == 1) IndexSlips.write(p, IndexSlips.VOLITION);
            });
            if (t == i * 30 + 5) swing(server);
            if (t == i * 30 + 22) IndexScenes.on(server, p -> {
                float d = 1000 - MessengerScenes.dummy.getHealth(), want = new float[]{1, 1.2f, 1.1f, 1.2f}[k];
                if (k == 0) hurt = d;
                else check(new String[]{"", "the slip asks for it", "Grace 5", "Grace 9"}[k] + ": " + d + " against " + hurt, Math.abs(d / hurt - want) < 0.01f);
            });
        }
        // the shield, by Karma
        if (t == 124) IndexScenes.on(server, p -> {
            for (int k : new int[]{0, 20, 50}) {
                IndexKit.tourReady(p, 0, false);
                IndexSlips.set(p, 0, k);
                Identity.action(p, Identity.A_MOUNT, 0, 0);
                check("Karma " + k + ": a shield of " + IndexKit.tourState(p)[3], Math.abs(IndexKit.tourState(p)[3] - p.getMaxHealth() * 0.15f * (1 - k / 50f)) < 0.01f);
            }
            IndexSlips.write(p, IndexSlips.TURN);
            Identity.action(p, Identity.A_MOUNT, 1, 0);
            check("no forging at 50", IndexSlips.karma(p) == 50 && IndexSlips.tourState(p)[0] == IndexSlips.TURN);
        });
        if (t == 136) shot.accept("karma_50");
        // the answer, plain and with 3 of Grace; and nothing moves them out of the big ones with 6
        for (int i = 0; i < 2; i++) {
            final int k = i;
            if (t == 140 + i * 40) MessengerScenes.again(server, 2.5, 0, false);
            if (t == 143 + i * 40) IndexScenes.on(server, p -> {
                IndexSlips.tourHold(p, true);
                IndexSlips.set(p, k * 3, 0);
            });
            if (t == 145 + i * 40) MessengerScenes.act(server, Identity.A_MOUNT, 0);
            if (t == 150 + i * 40) struck(server, 4);
            if (t == 176 + i * 40) IndexScenes.on(server, p -> {
                float d = 1000 - MessengerScenes.dummy.getHealth();
                if (k == 0) hurt = d;
                else check("answered with Grace 3: " + d + " against " + hurt, d > hurt * 1.35f);
            });
        }
        for (int i = 0; i < 2; i++) {
            final int k = i;
            if (t == 220 + i * 40) MessengerScenes.again(server, 3, 0, false);
            if (t == 223 + i * 40) IndexScenes.on(server, p -> IndexSlips.set(p, 5 + k, 0));
            if (t == 225 + i * 40) MessengerScenes.act(server, Identity.A_USE, 1);
            if (t == 230 + i * 40) IndexScenes.on(server, p -> {
                p.setDeltaMovement(0, 0, 0);
                p.knockback(1, 0, 1);
                check("Grace " + (5 + k) + ", knocked as they write: " + p.getDeltaMovement().horizontalDistance(), k == 0 == p.getDeltaMovement().horizontalDistance() > 0.2);
            });
        }
        // tier II: a boon each, to them and theirs, one at a time
        if (t == 300) {
            MessengerScenes.again(server, 3, 0, false);
            IndexScenes.on(server, p -> {
                IndexKit.tourTier(p, 2);
                IndexSlips.set(p, 0, 0);
                dog = EntityType.WOLF.create(p.level());
                dog.tame(p);
                dog.moveTo(p.getX() - 2, p.getY(), p.getZ() - 1);
                p.serverLevel().addFreshEntity(dog);
            });
        }
        if (t >= 304 && t < 384 && (t - 304) % 8 == 0) IndexScenes.on(server, p -> {
            IndexKit.tourReady(p, 0, false);
            IndexSlips.write(p, IndexSlips.FORGED);
            Identity.action(p, Identity.A_SKILL, 0, 0);
        });
        if (t > 310 && t < 380 && t % 6 == 5) IndexScenes.on(server, p -> {
            for (LivingEntity e : new LivingEntity[]{p, dog}) {
                int n = (e.hasEffect(MobEffects.DAMAGE_BOOST) ? 1 : 0) + (e.hasEffect(MobEffects.DAMAGE_RESISTANCE) ? 1 : 0) + (e.hasEffect(MobEffects.MOVEMENT_SPEED) ? 1 : 0) + (e.hasEffect(MobEffects.DIG_SPEED) ? 1 : 0);
                was[n > 1 ? 4 : n]++;
                if (e == p) was[2] |= 1 << IndexSlips.tourState(p)[3];
            }
        });
        if (t == 384) shot.accept("boon");
        if (t == 386) IndexScenes.on(server, p -> {
            check("boons: none " + was[0] + ", one " + was[1] + ", more " + was[4] + " times; kinds seen " + Integer.toBinaryString(was[2]), was[1] > 0 && was[4] == 0 && Integer.bitCount(was[2]) > 1);
            check("the dog has it too", dog.getActiveEffects().size() == 1);
            dog.discard();
            IndexKit.tourTier(p, 1);
        });
        // what it would write: never what can't be done
        if (t == 390) MessengerScenes.again(server, 3, 0, false);
        if (t == 396) IndexScenes.on(server, p -> {
            IndexSlips.tourHold(p, true);
            IndexSlips.set(p, 0, 0);
            int[] n = many(p);
            int moves = n[0] + n[1] + n[2] + n[3] + n[4];
            check("everything ready, one husk that isn't after them: " + java.util.Arrays.toString(n), n[IndexSlips.BLADE] == 0 && n[IndexSlips.FAITH] == 0 && n[1] > 0 && n[2] > 0 && moves > 1100 && moves < 1500);
            IndexSlips.set(p, 6, 0);
            n = many(p);
            check("Grace 6, the big one more: " + java.util.Arrays.toString(n), n[IndexSlips.BRAND] > n[0] * 3);
            Identity.action(p, Identity.A_USE, 0, 0);
            n = many(p);
            check("the Will of the City cooling: " + java.util.Arrays.toString(n), n[IndexSlips.WILL] == 0);
            IndexKit.tourReady(p, 0, true);
            n = many(p);
            check("the lock open: " + java.util.Arrays.toString(n), n[IndexSlips.BRAND] == 0 && n[IndexSlips.BLADE] > 0);
            MessengerScenes.dummy.moveTo(p.getX(), p.getY() + 6, p.getZ() + 4);
            n = many(p);
            check("it's up in the air: " + java.util.Arrays.toString(n), n[IndexSlips.VOLITION] == 0 && n[IndexSlips.WILL] == 0 && n[IndexSlips.BLADE] > 0 && n[IndexSlips.BOW] == 0);
            MessengerScenes.dummy.discard();
            check("nobody about: none", IndexSlips.tourChoose(p) == -1);
            var cow = EntityType.COW.create(p.level());
            cow.moveTo(p.getX(), p.getY(), p.getZ() + 2);
            p.serverLevel().addFreshEntity(cow);
            cow.hurt(p.damageSources().playerAttack(p), 1);
            check("a cow: none", IndexSlips.tourChoose(p) == -1);
            cow.discard();
            IndexSlips.set(p, 9, 0);
        });
        if (t == 410) shot.accept("nine");
        if (t == 412) IndexScenes.on(server, IndexSlips::tourQuiet);
        if (t == 420) IndexScenes.on(server, p -> {
            check("long out of a fight, it goes: " + IndexSlips.grace(p), IndexSlips.grace(p) == 8);
            IndexSlips.set(p, 8, 10);
            IndexSlips.write(p, IndexSlips.TURN);
            p.invulnerableTime = 0;
            DamageSource by = p.damageSources().generic();
            p.hurt(by, 500);
            check("broken out of it: Grace " + IndexSlips.grace(p) + ", no slip", Identity.active(p) < 0 && IndexSlips.grace(p) == 0 && IndexSlips.tourState(p)[0] < 0);
        });
    }

    private static int[] many(ServerPlayer p) {
        int[] n = new int[IndexSlips.KINDS.length];
        for (int i = 0; i < 2000; i++) {
            int k = IndexSlips.tourChoose(p);
            if (k >= 0) n[k]++;
        }
        return n;
    }

    // ------------------------------------------------------------------ the commands

    private static void say(MinecraftServer s, String c) {
        IndexScenes.on(s, p -> s.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "projectminecraft index messenger" + c));
    }

    public static void commands(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, p -> {
            server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.getInventory().clearContent();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(Index.BLINDFOLD.get()));
        });
        if (w == 40) say(server, " 2");
        if (w == 60) IndexScenes.on(server, p -> {
            check("index messenger 2: worn, tier " + IndexKit.tier(p) + ", the sword in hand", Identity.active(p) == Identity.INDEX && IndexKit.tier(p) == 2 && p.getInventory().countItem(Index.LOCKED_GREATSWORD.get()) == 1);
            check("still a member under it", IndexData.member(p));
            MessengerScenes.dummy(p, 5);
        });
        if (w == 64) say(server, " grace 9");
        if (w == 66) say(server, " karma 25");
        if (w == 68) say(server, " slip brand");
        if (w == 74) IndexScenes.on(server, p -> {
            int[] o = IndexSlips.tourState(p);
            check("grace 9, karma 25, slip brand: " + java.util.Arrays.toString(o), o[0] == IndexSlips.BRAND && o[1] == 9 && o[2] == 25);
        });
        if (w == 80) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        if (w == 95) shot.accept("front");
        if (w == 97) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        if (w == 110) shot.accept("back");
        if (w == 112) mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
    }

    // ------------------------------------------------------------------ as they come

    public static final int FIGHT = 900;
    private static int seen, kinds, last = -1;

    public static void fight(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, p -> {
            MessengerScenes.become(p);
            MessengerScenes.dummy.discard();
        });
        if (w < 60) return;
        MessengerScenes.mine(mc);
        if (w == 60) IndexScenes.on(server, p -> {
            IndexKit.tourTier(p, 2);
            IndexSlips.tourHold(p, false);
            IndexSlips.set(p, 0, 0);
            for (int i = 0; i < 3; i++) {
                Husk h = EntityType.HUSK.create(p.level());
                h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600);
                h.setHealth(600);
                h.moveTo(p.getX() - 4 + i * 4, p.getY(), p.getZ() + 7, 180, 0);
                h.setTarget(p);
                p.serverLevel().addFreshEntity(h);
            }
        });
        // (somebody who does as they're told)
        mc.options.keyShift.setDown(last == IndexSlips.BOW && w % 40 < 16);
        mc.options.keyJump.setDown(last == IndexSlips.AIR && w % 30 < 3);
        if (last == IndexSlips.TURN) mc.player.setYRot(mc.player.getYRot() + 15);
        if (w > 70 && w % 5 == 0) IndexScenes.on(server, p -> {
            if (!p.isAlive() || Identity.active(p) != Identity.INDEX) return;
            p.setHealth(p.getMaxHealth());
            int[] o = IndexSlips.tourState(p);
            if (o[0] >= 0 && last != o[0]) {
                seen++;
                kinds |= 1 << o[0];
                IndexScenes.log("a slip: " + IndexSlips.KINDS[o[0]] + "; Grace " + o[1] + ", Karma " + o[2] + ", boon " + o[3]);
            }
            last = o[0];
            if (o[4] < 25 && o[0] >= 0 || o[0] == IndexSlips.WAIT || o[0] == IndexSlips.NOBODY || o[0] == IndexSlips.TURN || o[0] == IndexSlips.BOW && w % 40 < 16 || o[0] == IndexSlips.AIR && w % 30 != 0 && w % 30 != 5) return;
            switch (o[0]) {
                case IndexSlips.WILL -> Identity.action(p, Identity.A_USE, 0, 0);
                case IndexSlips.BRAND, IndexSlips.BLADE -> Identity.action(p, Identity.A_USE, 1, 0);
                case IndexSlips.FAITH -> Identity.action(p, Identity.A_MOUNT, 0, 0);
                default -> Identity.action(p, Identity.A_SKILL, 0, 0);
            }
        });
        if (w % 30 == 0 && w > 90) shot.accept("fight_" + w);
        if (w == FIGHT - 5) IndexScenes.on(server, p -> {
            int[] o = IndexSlips.tourState(p);
            check(seen + " slips in 40 seconds, kinds " + Integer.toBinaryString(kinds) + "; Grace " + o[1] + ", Karma " + o[2], seen >= 5 && o[1] > 0);
            p.serverLevel().getEntitiesOfClass(Husk.class, p.getBoundingBox().inflate(40)).forEach(Husk::discard);
            IndexKit.tourTier(p, 1);
        });
    }
}
