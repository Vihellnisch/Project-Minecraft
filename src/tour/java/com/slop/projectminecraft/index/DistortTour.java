package com.slop.projectminecraft.index;

import com.slop.projectminecraft.identity.DistortForm;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.IndexKit;
import com.slop.projectminecraft.identity.IndexSlips;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** The Index Messenger distorted: index_id_form (both scenes, each move from the side and through your own eyes, frames), index_id_distort (its rules). */
public final class DistortTour {
    private DistortTour() {}

    static void check(String what, boolean ok) {
        IndexScenes.check(what, ok);
    }

    static int[] at(ServerPlayer p) {
        return DistortForm.tourState(p);
    }

    static void hit(ServerPlayer p, float n) {
        p.invulnerableTime = 0;
        p.hurt(p.damageSources().mobAttack(MessengerScenes.dummy), n);
    }

    /** Tier III, nine of Grace, able to, the slips held; {@code far}: where the husk stands. */
    static void ready(MinecraftServer s, double far) {
        MessengerScenes.again(s, far, 0, false);
        IndexScenes.on(s, p -> {
            IndexKit.tourTier(p, 3);
            IndexSlips.tourHold(p, true);
            IndexSlips.set(p, 9, 0);
            DistortForm.rested(p);
        });
    }

    // ------------------------------------------------------------------ how it looks

    static final String[] TAKES = {"fists", "lock", "endure"};
    static final int TAKE = 62, TURN = 60, STILLS = TURN + 110, MOVES = STILLS + 90, ENDING = MOVES + TAKE * 6, BEATEN = ENDING + 150;
    public static final int FORM = BEATEN + 170;

    public static void form(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, MessengerScenes::become);
        if (w == 30) ready(server, 6);
        if (w < 40) return;
        if (w < STILLS) {
            // the blow that should have been the last
            MessengerScenes.mine(mc);
            if (w == TURN - 2) IndexScenes.on(server, p -> hit(p, 500));
            if (w >= TURN && w < TURN + 98) ProxyScenes.frame(mc, String.format("dis_turn_%03d", w - TURN));
            return;
        }
        if (w < MOVES) {
            int t = w - STILLS;
            if (t < 64) {
                double a = Math.toRadians(25 + t / 16 * 90);
                MessengerScenes.look(mc, Math.sin(a) * 7, 2.2, Math.cos(a) * 7, 0, 1.8, 0);
                if (t % 16 == 14) shot.accept("look_" + t / 16);
            } else {
                MessengerScenes.mine(mc);
                if (t >= 76) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                if (t == 74) shot.accept("own");
                if (t == 88) shot.accept("behind");
            }
            return;
        }
        if (w < ENDING) {
            int n = (w - MOVES) / TAKE, t = (w - MOVES) % TAKE, k = t - 8;
            boolean own = n >= 3;
            String take = TAKES[n % 3];
            if (t == 0) IndexScenes.on(server, p -> {
                DistortForm.tourLeft(p, 780);
                p.teleportTo(p.serverLevel(), MessengerScenes.AT.x, MessengerScenes.AT.y, MessengerScenes.AT.z, 0, own ? 4 : 0);
                MessengerScenes.dummy(p, 5);
            });
            if (own) MessengerScenes.mine(mc);
            else MessengerScenes.look(mc, take.equals("endure") ? -6 : 9.4, 2.4, take.equals("endure") ? 6 : 2.4, 0, 1.8, take.equals("endure") ? 0.4 : 2.4);
            if (k < 0) return;
            if (take.equals("fists") && (k == 2 || k == 8 || k == 18)) MessengerScenes.act(server, Identity.A_SKILL, 0);
            if (take.equals("lock") && k == 2) MessengerScenes.act(server, Identity.A_USE, 0);
            if (take.equals("endure") && k == 2) MessengerScenes.act(server, Identity.A_MOUNT, 0);
            ProxyScenes.frame(mc, String.format("dis_%s%s_%02d", own ? "own_" : "", take, k));
            return;
        }
        if (w < BEATEN) {
            int t = w - ENDING;
            MessengerScenes.mine(mc);
            if (t == 0) IndexScenes.on(server, p -> {
                DistortForm.tourLeft(p, 500);
                p.teleportTo(p.serverLevel(), MessengerScenes.AT.x, MessengerScenes.AT.y, MessengerScenes.AT.z, 0, 0);
                MessengerScenes.dummy(p, 7);
            });
            if (t == 10) MessengerScenes.act(server, Identity.A_USE, 1);
            if (t >= 11 && t < 142) ProxyScenes.frame(mc, String.format("dis_ending_%03d", t - 11));
            return;
        }
        // beaten: no scene, seen from beside
        int t = w - BEATEN;
        if (t == 0) IndexScenes.on(server, p -> {
            DistortForm.rested(p);
            IndexSlips.set(p, 9, 0);
            MessengerScenes.dummy(p, 5);
            p.setHealth(p.getMaxHealth());
            hit(p, 500);
        });
        if (t < 105) {
            MessengerScenes.mine(mc);
            return;
        }
        MessengerScenes.look(mc, 4.6, 1.7, 5, 0, 1.4, 0);
        if (t == 118) IndexScenes.on(server, p -> hit(p, 500));
        if (t >= 112 && t < 164) ProxyScenes.frame(mc, String.format("dis_back_%02d", t - 112));
    }

    // ------------------------------------------------------------------ whose it is

    static final String[] SKINS = {"wide/steve", "slim/hat_skin", "wide/kai"};
    static final double[][] EYES = {{0.6, 2.4, 5.2, 1.9}, {-1.5, 3.2, 2.2, 3.05}, {1.5, 3.1, 2.1, 3.05}, {4.6, 2.6, 0.6, 1.9}, {-2.4, 2.8, -4.4, 1.9}};
    public static final int OWN = 170 + SKINS.length * 90;

    /** They're seen in one of the game's own skins from now on. */
    static void wear(Minecraft mc, String n) {
        try {
            var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            var f = net.minecraft.client.multiplayer.PlayerInfo.class.getDeclaredField("skinLookup");
            f.setAccessible(true);
            // (none of the game's own has anything on the outer layer of its head: hat_skin.png in the run folder has, and black gloves)
            var at = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/entity/player/" + n + ".png");
            java.nio.file.Path file = mc.gameDirectory.toPath().resolve(n.substring(5) + ".png");
            if (java.nio.file.Files.exists(file)) try (var in = java.nio.file.Files.newInputStream(file)) {
                mc.getTextureManager().register(at, new net.minecraft.client.renderer.texture.DynamicTexture(com.mojang.blaze3d.platform.NativeImage.read(in)));
            }
            var skin = new net.minecraft.client.resources.PlayerSkin(at, null, null, null,
                    n.startsWith("slim") ? net.minecraft.client.resources.PlayerSkin.Model.SLIM : net.minecraft.client.resources.PlayerSkin.Model.WIDE, true);
            f.set(info, (java.util.function.Supplier<net.minecraft.client.resources.PlayerSkin>) () -> skin);
        } catch (ReflectiveOperationException | java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** The same form on three of them: from near, and what they see of it themselves. */
    public static void own(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, MessengerScenes::become);
        if (w == 30) ready(server, 9);
        if (w < 40) return;
        if (w == 50) wear(mc, SKINS[0]);
        if (w == 58) IndexScenes.on(server, p -> hit(p, 500));
        if (w < 165) {
            MessengerScenes.mine(mc);
            if (w == 58 + 40) shot.accept("scream");
            if (w == 58 + 53) shot.accept("locked");
            return;
        }
        int n = Math.min((w - 165) / 90, SKINS.length - 1), t = w - 165 - n * 90;
        String s = SKINS[n].substring(5);
        if (t == 0) {
            wear(mc, SKINS[n]);
            IndexScenes.on(server, p -> DistortForm.tourLeft(p, 780));
        }
        if (t < 75) {
            double[] e = EYES[t / 15];
            MessengerScenes.look(mc, e[0], e[1], e[2], 0, e[3], 0);
            if (t % 15 == 13) shot.accept(s + "_" + t / 15);
        } else {
            MessengerScenes.mine(mc);
            if (t == 86) shot.accept(s + "_5");
        }
    }

    // ------------------------------------------------------------------ what it does

    public static final int LENGTH = 1330;
    static float was, plain;

    static void state(MinecraftServer s, String what, int phase) {
        IndexScenes.on(s, p -> check(what + " " + java.util.Arrays.toString(at(p)) + ", health " + p.getHealth(), at(p)[0] == phase));
    }

    /** Themselves again: the human Messenger, four hearts (and maybe the half every Identity gets back each 3 seconds), no Grace, the sword shut and in hand. */
    static void human(ServerPlayer p, String what) {
        check(what + ": the human Messenger, health " + p.getHealth() + ", Grace " + IndexSlips.grace(p), Identity.active(p) == Identity.INDEX && p.getHealth() <= 9.01f && p.getHealth() > 7 && IndexSlips.grace(p) == 0
                && IndexKit.tourState(p)[2] == 0 && p.getInventory().countItem(Index.LOCKED_GREATSWORD.get()) == 1);
    }

    static void switchable(ServerPlayer p) {
        var t = p.getData(Identity.DATA).copy();
        t.putLong("switched", -100000);
        p.setData(Identity.DATA, t);
    }

    static void distort(ServerPlayer p) {
        IndexKit.tourTier(p, 3);
        IndexSlips.tourHold(p, true);
        DistortForm.rested(p);
        IndexSlips.set(p, 9, 0);
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime = 0;
        hit(p, 500);
        check("nine of Grace: distorted instead, whole (" + p.getHealth() + ")", at(p)[0] == DistortForm.TURN && p.getHealth() == p.getMaxHealth() && IndexSlips.grace(p) == 0);
    }

    static void husk(ServerPlayer p, double far) {
        p.teleportTo(p.serverLevel(), MessengerScenes.AT.x, MessengerScenes.AT.y, MessengerScenes.AT.z, 0, 0);
        MessengerScenes.dummy(p, far);
        was = MessengerScenes.dummy.getHealth();
    }

    static float lost() {
        return was - MessengerScenes.dummy.getHealth();
    }

    public static void rules(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        MessengerScenes.mine(mc);
        if (w == 5) IndexScenes.on(server, p -> {
            if (Identity.active(p) == Identity.INDEX) return;
            MessengerScenes.become(p);
        });
        // eight isn't enough; nor nine at tier II
        if (w == 60) IndexScenes.on(server, p -> {
            DistortForm.clearForTour(p);
            husk(p, 5);
            p.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 7));
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
            IndexKit.tourTier(p, 3);
            IndexSlips.tourHold(p, true);
            IndexSlips.set(p, 8, 0);
            p.setHealth(p.getMaxHealth());
            hit(p, 500);
            check("eight of Grace: it breaks as it did", Identity.active(p) < 0 && p.isAlive() && at(p)[0] == 0);
            switchable(p);
            Identity.transform(p, Identity.INDEX);
            IndexKit.tourTier(p, 2);
            p.setHealth(p.getMaxHealth());
            plain = p.getHealth();
            hit(p, 10);
            plain -= p.getHealth();
            IndexSlips.set(p, 9, 0);
            hit(p, 500);
            check("nine at tier II: so does that", Identity.active(p) < 0 && at(p)[0] == 0);
            switchable(p);
            Identity.transform(p, Identity.INDEX);
            distort(p);
            hit(p, 500);
            check("nothing touches them in the scene", at(p)[0] == DistortForm.TURN && p.getHealth() == p.getMaxHealth());
        });
        if (w == 70) MessengerScenes.act(server, Identity.A_SKILL, 0);
        if (w == 74) state(server, "no moves in it", DistortForm.TURN);
        if (w == 162) IndexScenes.on(server, p -> {
            check("out: " + java.util.Arrays.toString(at(p)), at(p)[0] == DistortForm.OUT && at(p)[2] > 780);
            p.setHealth(p.getMaxHealth());
            float h = p.getHealth();
            hit(p, 10);
            float a = h - p.getHealth();
            check("a blow of 10 costs " + a + ", the human " + plain, a > 0 && a < plain * 0.75f);
            husk(p, 5);
        });
        if (w == 165 || w == 171 || w == 181) MessengerScenes.act(server, Identity.A_SKILL, 0);
        if (w == 215) IndexScenes.on(server, p -> {
            check("three fists: " + lost() + ", Erosion " + IndexEffects.erosion(MessengerScenes.dummy), lost() > 15 && IndexEffects.erosion(MessengerScenes.dummy) >= 1);
            husk(p, 5);
        });
        if (w == 218) MessengerScenes.act(server, Identity.A_USE, 0);
        if (w == 262) IndexScenes.on(server, p -> {
            check("Compress and Lock: " + lost() + ", Erosion " + IndexEffects.erosion(MessengerScenes.dummy), lost() > 10 && IndexEffects.erosion(MessengerScenes.dummy) == 3 && MessengerScenes.dummy.hasEffect(IndexEffects.LOCKED));
            float h = p.getHealth();
            hit(p, 6);
            boolean none = p.getHealth() == h;
            hit(p, 6);
            check("their next blow is no blow, the one after is", none && p.getHealth() < h);
            was = MessengerScenes.dummy.getHealth();
        });
        if (w == 264) MessengerScenes.act(server, Identity.A_USE, 0);
        if (w == 268) IndexScenes.on(server, p -> check("not twice at once", at(p)[1] == DistortForm.M_NONE));
        if (w == 270) MessengerScenes.act(server, Identity.A_USE, 1);
        if (w == 274) state(server, "no ending in the first ten seconds", DistortForm.OUT);
        if (w == 276) MessengerScenes.act(server, Identity.A_MOUNT, 0);
        if (w == 282) IndexScenes.on(server, p -> {
            p.setHealth(p.getMaxHealth());
            float h = p.getHealth();
            hit(p, 10);
            check("Endure: a blow of 10 costs " + (h - p.getHealth()), at(p)[1] == DistortForm.M_ENDURE && h - p.getHealth() < 1);
        });
        if (w == 342) IndexScenes.on(server, p -> check("three seconds of it", at(p)[1] == DistortForm.M_NONE));
        // the ending, chosen
        if (w == 344) IndexScenes.on(server, p -> {
            DistortForm.tourLeft(p, 590);
            husk(p, 7);
            IndexEffects.erode(MessengerScenes.dummy, 5);
        });
        if (w == 348) MessengerScenes.act(server, Identity.A_USE, 1);
        if (w == 352) state(server, "chosen after ten: the ending", DistortForm.ENDING);
        if (w == 356) IndexScenes.on(server, p -> {
            float h = p.getHealth();
            hit(p, 500);
            check("nothing touches them in that either", p.getHealth() == h && at(p)[0] == DistortForm.ENDING);
        });
        if (w == 436) IndexScenes.on(server, p -> {
            check("the blade on 5 of Erosion: " + lost(), lost() > 40);
            human(p, "after the ending");
            check("getting up: " + java.util.Arrays.toString(at(p)), at(p)[0] == DistortForm.BACK);
        });
        if (w == 480) IndexScenes.on(server, p -> {
            check("up; again in " + at(p)[3], at(p)[0] == 0 && at(p)[3] > 5400 && at(p)[3] < 5700);
            check("what they had is there", p.getInventory().getItem(20).is(Items.DIAMOND) || Identity.active(p) == Identity.INDEX);
            // too soon
            IndexSlips.set(p, 9, 0);
            p.invulnerableTime = 0;
            hit(p, 500);
            check("nine again within five minutes: it breaks", Identity.active(p) < 0 && at(p)[0] == 0);
            check("their things: " + p.getInventory().countItem(Items.DIAMOND) + " diamonds, a blindfold on", p.getInventory().countItem(Items.DIAMOND) == 7 && p.getItemBySlot(EquipmentSlot.HEAD).is(Index.BLINDFOLD.get()) && IndexData.member(p));
            switchable(p);
            Identity.transform(p, Identity.INDEX);
            distort(p);
        });
        // time out with a foe by
        if (w == 580) IndexScenes.on(server, p -> {
            husk(p, 6);
            MessengerScenes.dummy.setTarget(p);
            p.serverLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION).set(false, p.server);   // (only the Identity's own half a heart every 3 seconds)
            hit(p, 1);
            DistortForm.tourLeft(p, 6);
        });
        if (w == 592) state(server, "out of time, a foe by: the ending by itself", DistortForm.ENDING);
        if (w == 684) IndexScenes.on(server, p -> {
            human(p, "after it");
            p.serverLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION).set(true, p.server);
        });
        if (w == 720) IndexScenes.on(server, p -> {
            MessengerScenes.dummy.discard();
            husk(p, 5);
            distort(p);
        });
        // and with only a cow
        if (w == 820) IndexScenes.on(server, p -> {
            MessengerScenes.dummy.discard();
            Cow cow = EntityType.COW.create(p.level());
            cow.moveTo(MessengerScenes.AT.x, MessengerScenes.AT.y, MessengerScenes.AT.z + 5, 0, 0);
            p.serverLevel().addFreshEntity(cow);
            DistortForm.tourLeft(p, 6);
        });
        if (w == 830) IndexScenes.on(server, p -> {
            check("out of time, nobody but a cow: just back " + java.util.Arrays.toString(at(p)), at(p)[0] == DistortForm.BACK);
            human(p, "with no ending");
        });
        // beaten
        if (w == 880) IndexScenes.on(server, p -> {
            husk(p, 5);
            distort(p);
        });
        if (w == 980) IndexScenes.on(server, p -> {
            hit(p, 500);
            check("beaten in it: no ending " + java.util.Arrays.toString(at(p)), at(p)[0] == DistortForm.BACK);
            human(p, "beaten");
        });
        // another self, a log-out, a portal
        if (w == 1030) IndexScenes.on(server, p -> {
            distort(p);
            switchable(p);
            Identity.transform(p, -1);
            check("their own self chosen in it: " + p.getHealth(), Identity.active(p) < 0 && at(p)[0] == 0 && p.getHealth() <= 8 && at(p)[3] > 5900);
            p.invulnerableTime = 0;
            float h = p.getHealth();
            p.hurt(p.damageSources().generic(), 1);
            check("and they can be hurt", p.getHealth() < h);
            switchable(p);
            Identity.transform(p, Identity.INDEX);
            distort(p);
            IndexKit.onLogout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
            check("logged out in it: " + p.getHealth() + ", the wait stays " + at(p)[3], at(p)[0] == 0 && p.getHealth() <= 8 && at(p)[3] > 5900);
            distort(p);
        });
        if (w == 1130) IndexScenes.on(server, p -> {
            check("out before the portal", at(p)[0] == DistortForm.OUT);
            p.teleportTo(p.server.getLevel(Level.END), 100.5, 60, 0.5, 0, 0);
            check("a portal in it: " + java.util.Arrays.toString(at(p)) + ", health " + p.getHealth(), at(p)[0] == 0 && p.getHealth() <= 8 && Identity.active(p) == Identity.INDEX);
        });
        if (w == 1190) IndexScenes.on(server, p -> p.teleportTo(p.server.overworld(), MessengerScenes.AT.x, MessengerScenes.AT.y, MessengerScenes.AT.z, 0, 0));
        // /kill and the void
        if (w == 1220) IndexScenes.on(server, p -> {
            husk(p, 5);
            distort(p);
        });
        if (w == 1318) IndexScenes.on(server, p -> {
            check("out before the end", at(p)[0] == DistortForm.OUT);
            p.kill();
            check("/kill in it kills", !p.isAlive() || Identity.active(p) < 0);
            check("and nothing's left of it " + java.util.Arrays.toString(at(p)), at(p)[0] == 0);
        });
    }
}
