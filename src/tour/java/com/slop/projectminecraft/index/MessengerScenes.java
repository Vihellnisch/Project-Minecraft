package com.slop.projectminecraft.index;

import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.IndexKit;
import com.slop.projectminecraft.identity.IndexSlips;
import com.slop.projectminecraft.registry.ModItems;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** The Index Messenger's human form: index_id_moves (each move from the side, then through your own eyes, and what it does), index_id_lock. */
public final class MessengerScenes {
    private MessengerScenes() {}

    static final Vec3 AT = new Vec3(0.5, -60, 0.5);
    static Husk dummy;
    static ArmorStand eye;
    static float before;

    static void check(String what, boolean ok) {
        IndexScenes.check(what, ok);
    }

    static void act(MinecraftServer s, byte a, int sneak) {
        IndexScenes.on(s, p -> Identity.action(p, a, sneak, 0));
    }

    static void become(ServerPlayer p) {
        p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);     // (a peaceful world has no husks)
        if (Identity.active(p) == Identity.INDEX) {                                // (already, from the last stop)
            dummy(p, 3);
            return;
        }
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(ModItems.LCB_PDA.get()));
        Identity.syncCard(p, new ItemStack(Index.INDEX_CARD.get()), Identity.INDEX);
        Identity.transform(p, Identity.INDEX);
        check("they're the Index Messenger", Identity.active(p) == Identity.INDEX && Identity.bound(p.getMainHandItem()));
        dummy(p, 3);
    }

    static void dummy(ServerPlayer p, double far) {
        if (dummy != null) dummy.discard();
        dummy = EntityType.HUSK.create(p.level());
        dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        dummy.getAttribute(Attributes.ARMOR).setBaseValue(0);
        dummy.setHealth(1000);
        dummy.setNoAi(true);
        dummy.setPersistenceRequired();
        dummy.moveTo(AT.x, AT.y, AT.z + far, 180, 0);
        dummy.setYBodyRot(180);
        dummy.setYHeadRot(180);
        p.serverLevel().addFreshEntity(dummy);
    }

    /** Back where it started, everything ready; the lock as given. */
    static void again(MinecraftServer s, double far, int kinds, boolean open) {
        IndexScenes.on(s, p -> {
            IndexKit.tourReady(p, kinds, open);
            p.setHealth(p.getMaxHealth());
            p.getFoodData().setFoodLevel(20);
            p.removeAllEffects();
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(p.serverLevel(), AT.x, AT.y, AT.z, 0, 0);
            dummy(p, far);
            before = 1000;
        });
    }

    static void look(Minecraft mc, double x, double y, double z, double tx, double ty, double tz) {
        if (eye == null || eye.level() != mc.level) eye = new ArmorStand(mc.level, 0, 0, 0);
        Vec3 from = AT.add(x, y, z), d = AT.add(tx, ty, tz).subtract(from);
        double ey = from.y - eye.getEyeHeight();
        eye.setPos(from.x, ey, from.z);
        eye.xo = eye.xOld = from.x;
        eye.yo = eye.yOld = ey;
        eye.zo = eye.zOld = from.z;
        eye.setYRot((float) Math.toDegrees(Mth.atan2(-d.x, d.z)));
        eye.setXRot((float) -Math.toDegrees(Mth.atan2(d.y, d.horizontalDistance())));
        eye.yRotO = eye.getYRot();
        eye.xRotO = eye.getXRot();
        eye.setYHeadRot(eye.getYRot());
        eye.yHeadRotO = eye.getYRot();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.options.hideGui = true;
        if (mc.getCameraEntity() != eye) mc.setCameraEntity(eye);
        // (seen through another's eyes, a player doesn't tell the server where they've got to)
        var p = mc.player;
        p.connection.send(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(), p.onGround()));
    }

    static void mine(Minecraft mc) {
        mc.setCameraEntity(mc.player);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.options.hideGui = false;
    }

    static final String[] TAKES = {"volition", "will", "brand", "blade", "faith"};
    static final int TAKE = 74, LOOKS = 170;
    public static final int MOVES = 60 + LOOKS + TAKE * TAKES.length * 2 + 10;

    public static void moves(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, MessengerScenes::become);
        if (w < 60) return;
        int s = w - 60;
        if (s < LOOKS) {
            // standing, from four sides; walking; running; other things in hand; crouched
            if (s == 0) again(server, 30, 0, false);
            if (s < 80) {
                double a = Math.toRadians(30 + s / 20 * 90);
                look(mc, Math.sin(a) * 3.4, 1.5, Math.cos(a) * 3.4, 0, 1, 0);
                if (s % 20 == 18) shot.accept("look_" + s / 20);
            } else if (s < 140) {
                boolean run = s >= 110;
                mc.player.setDeltaMovement(0, mc.player.getDeltaMovement().y, run ? 0.28 : 0.2);      // (nor do they hear their keys)
                mc.player.setSprinting(run);
                Vec3 v = mc.player.position().subtract(AT);
                look(mc, v.x - 3.4, v.y + 1.3, v.z + 1.6, v.x, v.y + 1, v.z);
                ProxyScenes.frame(mc, String.format("id_%s_%02d", run ? "run" : "walk", (s - 80) % 30));
            } else {
                Vec3 v = mc.player.position().subtract(AT);
                look(mc, v.x + 2.6, v.y + 1.4, v.z + 2.0, v.x, v.y + 1, v.z);
                mc.options.keyShift.setDown(s > 142 && s < 155);
                if (s == 152) shot.accept("crouched");
                if (s == 155) mc.player.getInventory().selected = 4;
                if (s == 165) shot.accept("empty_hand");
                if (s == 167) mc.player.getInventory().selected = 0;
            }
            return;
        }
        int n = (s - LOOKS) / TAKE, t = (s - LOOKS) % TAKE;
        boolean own = n >= TAKES.length;
        if (n >= TAKES.length * 2) {
            mine(mc);
            return;
        }
        String take = TAKES[n % TAKES.length];
        if (t == 0) again(server, take.equals("brand") ? 4.5 : take.equals("will") ? 6 : take.equals("blade") ? 5 : 3, 0, take.equals("blade"));
        if (t == 0) IndexScenes.on(server, p -> p.getInventory().selected = 0);
        if (t == 0) mc.player.getInventory().selected = 0;
        if (own) mine(mc);
        else if (take.equals("blade")) look(mc, 9, 3.2, 2.4, 0, 3.0, 2.4);
        else if (take.equals("faith")) look(mc, -4.0, 1.6, 4.4, 0, 1.3, 1.1);
        else look(mc, 4.9, 1.6, 1.6, 0, 1.35, 1.6);
        if (t < 8) return;
        int k = t - 8;
        switch (take) {
            case "volition" -> {
                if (k == 2 || k == 7 || k == 15) act(server, Identity.A_SKILL, 0);
            }
            case "will" -> {
                if (k == 2) act(server, Identity.A_USE, 0);
            }
            case "brand", "blade" -> {
                if (k == 2) act(server, Identity.A_USE, 1);
            }
            default -> {
                if (k == 2) act(server, Identity.A_MOUNT, 0);
                if (k == 16) IndexScenes.on(server, p -> p.hurt(p.damageSources().mobAttack(dummy), 10));
            }
        }
        if (k < 60) ProxyScenes.frame(mc, String.format("id_%s%s_%02d", own ? "own_" : "", take, k));
        if (k == 64) IndexScenes.on(server, p -> check(take + ": " + (before - dummy.getHealth()) + " damage, Erosion " + IndexEffects.erosion(dummy) + ", locked " + dummy.hasEffect(IndexEffects.LOCKED)
                + ", they're at " + p.getHealth() + "; kit " + java.util.Arrays.toString(IndexKit.tourState(p)), dummy.getHealth() < before));
    }

    // ------------------------------------------------------------------ the lock

    public static final int LOCK = 1300;
    static float shut;

    /** Kinds: how many there are now. */
    static int kinds(ServerPlayer p) {
        return Integer.bitCount((int) IndexKit.tourState(p)[1]);
    }

    public static void lock(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, MessengerScenes::become);
        if (w == 40) again(server, 2.6, 0, false);
        if (w == 45) act(server, Identity.A_SKILL, 0);
        if (w == 80) IndexScenes.on(server, p -> {
            check("a swing: one kind", kinds(p) == 1);
            shut = 1000 - dummy.getHealth();
        });
        if (w == 82) act(server, Identity.A_SKILL, 0);
        if (w == 110) IndexScenes.on(server, p -> {
            check("another swing: still one", kinds(p) == 1);
            dummy(p, 2.6);
            p.teleportTo(p.serverLevel(), AT.x, AT.y + 5, AT.z, 0, 0);
        });
        if (w == 113) act(server, Identity.A_SKILL, 0);
        if (w == 140) IndexScenes.on(server, p -> {
            check("one while falling: two", kinds(p) == 2);
            dummy(p, 2.6);
            dummy.setYRot(0);
            dummy.setYBodyRot(0);
            dummy.setYHeadRot(0);
        });
        if (w == 146) act(server, Identity.A_SKILL, 0);
        if (w == 175) IndexScenes.on(server, p -> check("one from behind: three (" + kinds(p) + ")", kinds(p) == 3));
        if (w == 176) shot.accept("three_off");
        if (w == 178) act(server, Identity.A_USE, 0);
        if (w == 194) IndexScenes.on(server, p -> {
            float[] k = IndexKit.tourState(p);
            check("the Will of the City: the fourth, and it's open for " + k[2], k[2] > 590 && k[2] <= 600);
        });
        if (w == 230) {
            shot.accept("open");
            IndexScenes.on(server, p -> {
                dummy(p, 2.6);
                p.teleportTo(p.serverLevel(), AT.x, AT.y, AT.z, 0, 0);
            });
        }
        if (w == 236) act(server, Identity.A_SKILL, 0);
        if (w == 262) IndexScenes.on(server, p -> check("open, the same swing: " + (1000 - dummy.getHealth()) + " against " + shut, Math.abs((1000 - dummy.getHealth()) / shut - 1.25f) < 0.01f));
        if (w == 264) IndexScenes.on(server, p -> {
            dummy(p, 2.6);
            dummy.setHealth(1000);
            IndexEffects.erode(dummy, 8);
            before = 1000;
        });
        if (w == 265) IndexScenes.on(server, p -> before = dummy.getHealth());
        if (w == 266) act(server, Identity.A_SKILL, 0);
        if (w == 285) IndexScenes.on(server, p -> IndexScenes.log("open, on all the Erosion there is (its own harm in it): " + (before - dummy.getHealth()) + " against " + shut));
        if (w == 300) IndexScenes.on(server, p -> dummy(p, 4));
        if (w == 304) act(server, Identity.A_USE, 1);
        if (w == 345) IndexScenes.on(server, p -> {
            check("the Distorted Blade: " + (1000 - dummy.getHealth()) + ", and it's shut again", dummy.getHealth() < 1000 && IndexKit.tourState(p)[2] == 0 && kinds(p) == 0);
            // open, and left: it shuts by itself
            IndexKit.tourReady(p, 0, true);
        });
        if (w == 940) IndexScenes.on(server, p -> check("nearly half a minute on it's still open", IndexKit.tourState(p)[2] > 0));
        if (w == 950) IndexScenes.on(server, p -> {
            check("and then it isn't", IndexKit.tourState(p)[2] == 0);
            IndexSlips.tourHold(p, true);                                                     // (one let go in all that time is Karma, and that's off the shield)
            IndexSlips.set(p, 0, 0);
            IndexKit.tourReady(p, 0, false);
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
        });
        // Blind Faith: 15% of what they have; half; the shield first; one answer
        if (w == 960) act(server, Identity.A_MOUNT, 0);
        if (w == 966) IndexScenes.on(server, p -> {
            float sh = IndexKit.tourState(p)[3], h = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(dummy), 4);
            check("a shield of " + sh + " takes half of 4 (less what any Identity shrugs off): " + IndexKit.tourState(p)[3] + " left, " + (h - p.getHealth()) + " lost", sh == p.getMaxHealth() * 0.15f && Math.abs(sh - 4 * (1 - Identity.HIDE_PROTECTION / 25f) / 2 - IndexKit.tourState(p)[3]) < 0.01f && h == p.getHealth());
            check("and it's answered", IndexKit.tourState(p)[0] == IndexKit.S_ANSWER);
        });
        // Baleful Brand: their next blow is no blow, and only that one
        if (w == 1000) IndexScenes.on(server, p -> dummy(p, 5));
        if (w == 1004) act(server, Identity.A_USE, 1);
        if (w == 1040) IndexScenes.on(server, p -> {
            check("branded: Erosion " + IndexEffects.erosion(dummy), dummy.hasEffect(IndexEffects.LOCKED) && IndexEffects.erosion(dummy) == 3);
            IndexKit.tourReady(p, 0, false);
            p.setHealth(p.getMaxHealth());
            p.invulnerableTime = 0;
            boolean one = p.hurt(p.damageSources().mobAttack(dummy), 3);
            p.invulnerableTime = 0;
            boolean two = p.hurt(p.damageSources().mobAttack(dummy), 3);
            check("their next blow does nothing, the one after does", !one && two);
        });
        if (w == 1060) IndexScenes.on(server, p -> {
            // the brand's cooling: not twice; then out of it with a blow that would have killed them
            IndexKit.tourReady(p, 5, false);
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(dummy), 500);
            check("knocked out of it: themselves again, alive, no sword", Identity.active(p) < 0 && p.isAlive() && p.getInventory().countItem(Index.LOCKED_GREATSWORD.get()) == 0);
            p.getInventory().add(new ItemStack(Index.LOCKED_GREATSWORD.get()));
        });
        if (w == 1070) IndexScenes.on(server, p -> check("a stray one crumbles", p.getInventory().countItem(Index.LOCKED_GREATSWORD.get()) == 0));
        if (w == 1072) shot.accept("self");
        // back in, a blindfold on: it stays, and the cloak that comes with it isn't worn over his
        if (w == 1290) IndexScenes.on(server, p -> {
            Identity.transform(p, Identity.INDEX);
            check("back in it", Identity.active(p) == Identity.INDEX);
        });
    }
}
