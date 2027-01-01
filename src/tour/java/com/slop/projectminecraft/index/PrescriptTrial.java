package com.slop.projectminecraft.index;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.index.Prescript.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

/**
 * Each kind of act a Prescript can ask, really done (the client's own keys, clicks and chat wherever there are any), and it must be
 * obeyed; each left undone, and it must fail; each ban broken, and it must fail at once. Logs "TOUR trial ...".
 */
public final class PrescriptTrial {
    private PrescriptTrial() {}

    /** {@code set}: the server gets things ready; {@code act}: the client, every tick; {@code late}: the server, every tick. */
    record Trial(String name, List<Step> steps, String ban, boolean obeyed, int most, Consumer<ServerPlayer> set, BiConsumer<Minecraft, Integer> act, BiConsumer<ServerPlayer, Integer> late) {}

    static final List<Trial> ALL = new ArrayList<>();
    static Vec3 o = Vec3.ZERO;
    static BlockPos b = BlockPos.ZERO;
    static int at = -1, t;
    static volatile String result;
    static int good, bad, had;

    static Step step(String act, String to, int n, String... conds) {
        return new Step(act, to, n, List.of(conds));
    }

    static void add(String name, int most, Step s, Consumer<ServerPlayer> set, BiConsumer<Minecraft, Integer> act) {
        ALL.add(new Trial(name, List.of(s), "", true, most, set, act, (p, k) -> {}));
    }

    static void server(String name, int most, Step s, Consumer<ServerPlayer> set, BiConsumer<ServerPlayer, Integer> late) {
        ALL.add(new Trial(name, List.of(s), "", true, most, set, (m, k) -> {}, late));
    }

    static void ban(String ban, Consumer<ServerPlayer> set, BiConsumer<Minecraft, Integer> act) {
        ALL.add(new Trial("ban " + ban, List.of(step("keep", "any", 60)), ban, false, 130, set, act, (p, k) -> {}));
    }

    static <T extends Mob> T mob(ServerPlayer p, EntityType<T> type, double ahead) {
        T m = type.create(p.level());
        m.setNoAi(true);
        m.setPersistenceRequired();
        m.moveTo(o.x, o.y, o.z + ahead, 180, 0);
        if (m instanceof net.minecraft.world.entity.monster.Zombie) m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));     // (it's noon)
        p.level().addFreshEntity(m);
        return m;
    }

    static void hold(ServerPlayer p, ItemStack s) {
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
    }

    static void put(ServerPlayer p, int x, int y, int z, BlockState s) {
        p.level().setBlock(b.offset(x, y, z), s, 3);
    }

    static void look(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
    }

    /** The nearest creature to them, on the client. */
    static LivingEntity near(Minecraft mc) {
        LivingEntity best = null;
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(6)))
            if (e != mc.player && (best == null || e.distanceTo(mc.player) < best.distanceTo(mc.player))) best = e;
        return best;
    }

    static void hit(Minecraft mc) {
        if (near(mc) != null) mc.gameMode.attack(mc.player, near(mc));
        else ProjectMinecraft.LOGGER.info("TOUR trial: nobody to hit");
    }

    static void touch(Minecraft mc) {
        if (near(mc) != null) mc.gameMode.interact(mc.player, near(mc), InteractionHand.MAIN_HAND);
    }

    static void useOn(Minecraft mc, int x, int y, int z, Direction d) {
        BlockPos q = b.offset(x, y, z);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(q).relative(d, 0.5), d, q, false));
    }

    /** Bows at these ticks. */
    static void bows(Minecraft mc, int k, int... when) {
        for (int w : when) {
            if (k == w) mc.options.keyShift.setDown(true);
            if (k == w + 4) mc.options.keyShift.setDown(false);
        }
    }

    static final Consumer<ServerPlayer> NOTHING = p -> {};

    static {
        add("greet villager (bows)", 60, step("greet", "villager", 1, "on:grass"), p -> mob(p, EntityType.VILLAGER, 2.5), (m, k) -> bows(m, k, 14, 22));
        add("greet the first person (hello)", 60, step("greet", "first", 1), p -> mob(p, EntityType.VILLAGER, 2.5), (m, k) -> {
            if (k == 14) m.player.connection.sendChat("hello!");
        });
        add("kill zombie", 40, step("kill", "zombie", 1), p -> mob(p, EntityType.ZOMBIE, 2).setHealth(0.5f), (m, k) -> {
            if (k == 10) hit(m);
        });
        add("strike cow", 40, step("strike", "cow", 1, "barefoot"), p -> mob(p, EntityType.COW, 2), (m, k) -> {
            if (k == 10) hit(m);
        });
        add("feed cow", 40, step("feed", "cow", 1), p -> {
            mob(p, EntityType.COW, 2);
            hold(p, new ItemStack(Items.WHEAT, 4));
        }, (m, k) -> {
            if (k == 10) touch(m);
        });
        add("shear sheep", 40, step("shear", "sheep", 1), p -> {
            mob(p, EntityType.SHEEP, 2);
            hold(p, new ItemStack(Items.SHEARS));
        }, (m, k) -> {
            if (k == 10) touch(m);
        });
        add("milk cow", 40, step("milk", "cow", 1), p -> {
            mob(p, EntityType.COW, 2);
            hold(p, new ItemStack(Items.BUCKET));
        }, (m, k) -> {
            if (k == 10) touch(m);
        });
        server("trade", 30, step("trade", "villager", 1), NOTHING, (p, k) -> {
            if (k != 5) return;
            Villager v = mob(p, EntityType.VILLAGER, 2);
            v.setTradingPlayer(p);
            v.notifyTrade(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.BREAD), 4, 1, 1));
            v.setTradingPlayer(null);
        });
        add("mount horse", 40, step("mount", "horse", 1), p -> {
            Horse h = mob(p, EntityType.HORSE, 2);
            h.setTamed(true);
        }, (m, k) -> {
            if (k == 10) touch(m);
        });
        add("tame wolf", 160, step("tame", "wolf", 1), p -> {
            mob(p, EntityType.WOLF, 2);
            hold(p, new ItemStack(Items.BONE, 64));
        }, (m, k) -> {
            if (k >= 10 && k % 3 == 0) touch(m);
        });
        server("breed cows", 30, step("breed", "cow", 1), NOTHING, (p, k) -> {
            if (k != 5) return;
            Animal x = mob(p, EntityType.COW, 2), y = mob(p, EntityType.COW, 3.4);
            x.setInLove(p);
            y.setInLove(p);
            x.spawnChildFromBreeding(p.serverLevel(), y);
        });
        add("pelt cow", 60, step("pelt", "cow", 1), p -> {
            mob(p, EntityType.COW, 3);
            hold(p, new ItemStack(Items.SNOWBALL, 4));
        }, (m, k) -> {
            if (k == 8) look(m, 0, 14);
            if (k == 12) m.gameMode.useItem(m.player, InteractionHand.MAIN_HAND);
        });
        add("eat apple", 80, step("eat", "apple", 1), p -> hold(p, new ItemStack(Items.APPLE, 2)), PrescriptTrial::swallow);
        add("drink water", 80, step("drink", "water", 1), p -> hold(p, PotionContents.createItemStack(Items.POTION, Potions.WATER)), PrescriptTrial::swallow);
        add("break something red", 40, step("break", "red", 1), p -> put(p, 0, 0, 2, Blocks.POPPY.defaultBlockState()), (m, k) -> {
            if (k == 10) m.gameMode.startDestroyBlock(b.offset(0, 0, 2), Direction.UP);
        });
        server("break own bed", 30, step("break", "bed", 1), PrescriptTrial::bed, (p, k) -> {
            if (k == 8) p.gameMode.destroyBlock(b.offset(2, 0, 2));
        });
        server("break own house", 30, step("break", "house", 1), p -> {
            bed(p);
            put(p, 4, 0, 2, Blocks.STONE_BRICKS.defaultBlockState());
        }, (p, k) -> {
            if (k == 8) p.gameMode.destroyBlock(b.offset(4, 0, 2));
        });
        add("place something red", 40, step("place", "red", 1), p -> hold(p, new ItemStack(Items.RED_WOOL, 3)), (m, k) -> {
            if (k == 10) useOn(m, 0, -1, 2, Direction.UP);
        });
        add("drop flower", 40, step("drop", "flower", 1), p -> hold(p, new ItemStack(Items.POPPY)), (m, k) -> {
            if (k == 10) m.player.drop(true);
        });
        add("give to villager", 40, step("give", "flower", 1), p -> {
            mob(p, EntityType.VILLAGER, 2.5);
            hold(p, new ItemStack(Items.DANDELION));
        }, (m, k) -> {
            if (k == 10) m.player.drop(true);
        });
        add("burn the most precious thing", 80, step("burn", "prized", 1), p -> {
            for (int x = -1; x <= 1; x++) for (int z = 1; z <= 5; z++) put(p, x, -1, z, Blocks.LAVA.defaultBlockState());
            p.getInventory().add(new ItemStack(Items.DIRT, 5));
            p.getInventory().add(new ItemStack(Items.IRON_SWORD));
            hold(p, new ItemStack(Items.DIAMOND_SWORD));
        }, (m, k) -> {
            if (k == 8) look(m, 0, 20);
            if (k == 12) m.player.drop(true);
        });
        server("fish", 30, step("fish", "fish", 1), NOTHING, (p, k) -> {
            if (k == 8) NeoForge.EVENT_BUS.post(new ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1, new FishingHook(p, p.level(), 0, 0)));
        });
        ALL.add(new Trial("sleep till morning", List.of(step("sleep", "any", 1)), "", true, 200, p -> {
            bed(p);
            p.serverLevel().setDayTime(13500);
        }, (m, k) -> {
            if (k == 30) useOn(m, 2, 0, 2, Direction.UP);
        }, (p, k) -> {
            if (k == 5) p.serverLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(true, p.server);
        }));
        server("craft sticks", 30, step("craft", "stick", 3), NOTHING, (p, k) -> {
            if (k != 8) return;
            p.inventoryMenu.getSlot(1).set(new ItemStack(Items.OAK_PLANKS));
            p.inventoryMenu.getSlot(3).set(new ItemStack(Items.OAK_PLANKS));
            p.inventoryMenu.clicked(0, 0, ClickType.PICKUP, p);
        });
        server("smelt glass", 30, step("smelt", "glass", 2), NOTHING, (p, k) -> {
            if (k == 8) EventHooks.firePlayerSmeltedEvent(p, new ItemStack(Items.GLASS, 2));
        });
        add("loose an arrow", 70, step("loose", "any", 1), p -> {
            hold(p, new ItemStack(Items.BOW));
            p.getInventory().add(new ItemStack(Items.ARROW, 5));
        }, (m, k) -> {
            if (k == 8) look(m, 0, -80);
            if (k == 12) {
                m.options.keyUse.setDown(true);
                m.gameMode.useItem(m.player, InteractionHand.MAIN_HAND);
            }
            if (k == 36) {
                m.options.keyUse.setDown(false);
                m.gameMode.releaseUsingItem(m.player);
            }
        });
        add("knock three times", 60, step("knock", "door", 3), p -> door(p, 2), (m, k) -> {
            if (k == 10 || k == 18 || k == 26) m.gameMode.startDestroyBlock(b.offset(0, 0, 2), Direction.NORTH);
            if (k == 12 || k == 20 || k == 28) m.gameMode.stopDestroyBlock();
        });
        add("use two chests", 60, step("use", "chest", 2), p -> {
            put(p, 1, 0, 2, Blocks.CHEST.defaultBlockState());
            put(p, -1, 0, 2, Blocks.BARREL.defaultBlockState());
        }, (m, k) -> {
            if (k == 10) useOn(m, 1, 0, 2, Direction.NORTH);
            if (k == 18 || k == 30) m.player.closeContainer();
            if (k == 24) useOn(m, -1, 0, 2, Direction.NORTH);
        });
        add("say it", 40, step("say", "say_stairs", 1), NOTHING, (m, k) -> {
            if (k == 10) m.player.connection.sendChat("Forgive the stairs.");
        });
        add("jump twice", 60, step("jump", "any", 2), NOTHING, (m, k) -> m.options.keyJump.setDown(k >= 10));
        add("bow twice", 60, step("bow", "any", 2), NOTHING, (m, k) -> bows(m, k, 10, 20));
        add("turn around twice", 80, step("spin", "any", 2), NOTHING, (m, k) -> look(m, k * 18, 0));
        add("nod three times", 90, step("nod", "any", 3), NOTHING, (m, k) -> look(m, 0, 25 * (float) Math.sin(k * 0.4)));
        add("shake twice", 90, step("shake", "any", 2), NOTHING, (m, k) -> look(m, 30 * (float) Math.sin(k * 0.4), 0));
        server("fall five blocks", 80, step("fall", "any", 5), NOTHING, (p, k) -> {
            if (k == 5) p.teleportTo(p.serverLevel(), o.x, o.y + 7, o.z, 0, 0);
        });
        add("walk ten blocks", 120, step("walk", "any", 10), NOTHING, (m, k) -> m.options.keyUp.setDown(k > 5));
        add("walk backwards", 120, step("walk", "back", 6), NOTHING, (m, k) -> m.options.keyDown.setDown(k > 5));
        add("run", 120, step("walk", "sprint", 10), NOTHING, (m, k) -> {
            m.options.keyUp.setDown(k > 5);
            m.options.keySprint.setDown(k > 5);
        });
        add("creep", 120, step("walk", "crouched", 3), NOTHING, (m, k) -> {
            m.options.keyUp.setDown(k > 5);
            m.options.keyShift.setDown(k > 5);
        });
        add("swim", 120, step("walk", "swim", 4), p -> pool(p), (m, k) -> m.options.keyUp.setDown(k > 5));
        add("wave at 45 degrees", 100, step("keep", "wave45", 2), NOTHING, (m, k) -> {
            look(m, 0, -45);
            if (k % 5 == 0) m.player.swing(InteractionHand.MAIN_HAND);
        });
        add("look at the sun, unbroken", 90, step("keep", "look:sun", 2, "unbroken"), p -> p.serverLevel().setDayTime(6000), (m, k) -> look(m, 0, -90));
        add("look at the moon", 90, step("keep", "look:moon", 1), p -> p.serverLevel().setDayTime(18000), (m, k) -> look(m, 0, -90));
        add("stare at an animal", 90, step("keep", "look:animal", 1), p -> mob(p, EntityType.COW, 3), (m, k) -> look(m, 0, 14));
        add("stay beside a monster", 90, step("keep", "near:monster", 1), p -> mob(p, EntityType.ZOMBIE, 2.5), (m, k) -> {});
        add("stand still, holding a bone", 90, step("keep", "still", 2, "held:bone"), p -> hold(p, new ItemStack(Items.BONE)), (m, k) -> {});
        add("in a doorway, facing south", 90, step("keep", "doorway", 1, "look:south"), p -> {
            for (int y = 0; y < 3; y++) for (int x = -1; x <= 1; x++) if (x != 0 || y == 2) put(p, x, y, 0, Blocks.STONE.defaultBlockState());
        }, (m, k) -> {});
        add("under a tree, beside a fire, watched", 90, step("keep", "tree", 1, "watched"), p -> {
            put(p, 0, 4, 0, Blocks.OAK_LEAVES.defaultBlockState());
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) put(p, x, 5, z, Blocks.OAK_LEAVES.defaultBlockState());
            mob(p, EntityType.PIG, 3);
        }, (m, k) -> {});
        add("in water, wet", 90, step("keep", "water", 1), PrescriptTrial::pool, (m, k) -> {});
        add("go underground", 90, step("go", "underground", 1), NOTHING, (m, k) -> {});
        ALL.set(ALL.size() - 1, new Trial("go underground", List.of(step("go", "underground", 1)), "", true, 90, p -> {
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 0; y < 5; y++) if (Math.abs(x) == 3 || Math.abs(z) == 3 || y == 4) put(p, x, y, z, Blocks.STONE.defaultBlockState());
        }, (m, k) -> {}, (p, k) -> {}));
        ALL.add(new Trial("a road, the first person, then wave at the sky", List.of(step("go", "on:road", 1), step("greet", "first", 1), step("keep", "wave45", 2)), "", true, 220, p -> {
            for (int z = 2; z < 6; z++) put(p, 0, -1, z, Blocks.DIRT_PATH.defaultBlockState());
            mob(p, EntityType.VILLAGER, 6.5);
        }, (m, k) -> {
            m.options.keyUp.setDown(k > 8 && k < 26);
            bows(m, k, 50, 58);
            if (k > 70) {
                look(m, 0, -45);
                if (k % 5 == 0) m.player.swing(InteractionHand.MAIN_HAND);
            }
        }, (p, k) -> {}));
        ALL.add(new Trial("greet one, then kill the one greeted", List.of(step("greet", "villager", 1), step("kill", "greeted", 1)), "", true, 90, p -> mob(p, EntityType.VILLAGER, 2.2).setHealth(0.5f), (m, k) -> {
            bows(m, k, 14, 22);
            if (k == 40) hit(m);
        }, (p, k) -> {}));
        ALL.add(new Trial("the same villager twice is not two", List.of(step("greet", "villager", 2)), "", false, 100, p -> mob(p, EntityType.VILLAGER, 2.5), (m, k) -> bows(m, k, 14, 22, 40, 48), (p, k) -> {}));
        ALL.add(new Trial("a condition not met", List.of(step("greet", "villager", 1, "on:sand")), "", false, 60, p -> mob(p, EntityType.VILLAGER, 2.5), (m, k) -> bows(m, k, 14, 22), (p, k) -> {}));
        ban("jump", NOTHING, (m, k) -> m.options.keyJump.setDown(k > 70 && k < 76));
        ban("say", NOTHING, (m, k) -> {
            if (k == 70) m.player.connection.sendChat("what was that about?");
        });
        ban("sprint", NOTHING, (m, k) -> {
            m.options.keyUp.setDown(k > 70);
            m.options.keySprint.setDown(k > 70);
        });
        ban("sneaking", NOTHING, (m, k) -> m.options.keyShift.setDown(k > 70));
        ban("eat", p -> hold(p, new ItemStack(Items.APPLE, 2)), PrescriptTrial::swallow);
        ban("kill", p -> mob(p, EntityType.CHICKEN, 2).setHealth(0.5f), (m, k) -> {
            if (k == 70) hit(m);
        });
        ban("break", p -> put(p, 0, 0, 2, Blocks.POPPY.defaultBlockState()), (m, k) -> {
            if (k == 70) m.gameMode.startDestroyBlock(b.offset(0, 0, 2), Direction.UP);
        });
        ban("look:up", NOTHING, (m, k) -> {
            if (k == 70) look(m, 0, -90);
        });
        ban("water", NOTHING, (m, k) -> {});
        ALL.set(ALL.size() - 1, new Trial("ban water", List.of(step("keep", "any", 60)), "water", false, 130, PrescriptTrial::pool, (m, k) -> {}, (p, k) -> {}));
        // every act there is, not done
        for (String a : PrescriptGrammar.asked().keySet())
            if (!a.equals("cond") && !a.equals("forbid") && !java.util.Set.of(Prescript.PUSH, Prescript.GIFT, Prescript.TAKE).contains(a)) ALL.add(new Trial("undone " + a, List.of(step(a, PrescriptGrammar.asked().get(a).iterator().next(), 1)), "", false, 6, NOTHING, (m, k) -> {}, (p, k) -> {}));
    }

    /** The first of those about somebody else: {@code Second}, who stands before them ({@link TogetherScenes#join}). */
    public static final int FRIENDS = ALL.size();

    static ServerPlayer second(ServerPlayer p, double ahead) {
        ServerPlayer q = TogetherScenes.HERE.get("Second");
        if (q == null) q = TogetherScenes.join(p.server, "Second", o.add(0, 0, ahead), 180);
        q.teleportTo(p.serverLevel(), o.x, o.y, o.z + ahead, 180, 0);
        q.setYHeadRot(180);
        q.setHealth(20);
        q.getInventory().clearContent();
        q.invulnerableTime = 0;
        q.fallDistance = 0;
        return q;
    }

    static ServerPlayer second() {
        return TogetherScenes.HERE.get("Second");
    }

    private static void friends(String name, boolean obeyed, int most, Step s, String ban, Consumer<ServerPlayer> set, BiConsumer<Minecraft, Integer> act, BiConsumer<ServerPlayer, Integer> late) {
        ALL.add(new Trial("friend: " + name, List.of(s), ban, obeyed, most, set, act, late));
    }

    static {
        // (nobody can be hurt in their first three seconds in a world: so the one to be hit has been there a while)
        friends("greet", true, 60, step("greet", "friend", 1), "", p -> second(p, 2.5), (m, k) -> bows(m, k, 14, 22), (p, k) -> {});
        friends("pelt", true, 60, step("pelt", "friend", 1), "", p -> {
            second(p, 3);
            hold(p, new ItemStack(Items.SNOWBALL, 4));
        }, (m, k) -> {
            if (k == 12) m.gameMode.useItem(m.player, InteractionHand.MAIN_HAND);
        }, (p, k) -> {});
        friends("gift, picked up", true, 120, step("gift", "flower", 2), "", p -> {
            second(p, 3);
            hold(p, new ItemStack(Items.POPPY, 2));
        }, (m, k) -> {
            if (k == 10 || k == 14) m.player.drop(false);
        }, (p, k) -> {
            if (k == 40) for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8))) e.teleportTo(second().getX(), second().getY(), second().getZ());
        });
        friends("gift, left lying", false, 90, step("gift", "flower", 1), "", p -> {
            second(p, 7);
            hold(p, new ItemStack(Items.POPPY, 2));
        }, (m, k) -> {
            if (k == 10) m.player.drop(false);
        }, (p, k) -> {});
        friends("take", true, 120, step("take", "friend", 1), "", p -> second(p, 3).getInventory().add(new ItemStack(Items.DIRT, 3)), (m, k) -> {}, (p, k) -> {
            if (k == 10) second().drop(new ItemStack(Items.DIRT), false, true);
            if (k == 50) for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8))) e.teleportTo(p.getX(), p.getY(), p.getZ());
        });
        friends("take, but it's your own", false, 90, step("take", "friend", 1), "", p -> {
            second(p, 3);
            hold(p, new ItemStack(Items.DIRT, 3));
        }, (m, k) -> {
            if (k == 10) m.player.drop(false);
        }, (p, k) -> {
            if (k == 55) for (ItemEntity e : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8))) e.teleportTo(p.getX(), p.getY(), p.getZ());
        });
        friends("say", true, 60, step("say", "fr_cow", 1), "", p -> second(p, 3), (m, k) -> {
            if (k == 12) m.player.connection.sendChat("second OWES me a cow!!");
        }, (p, k) -> {});
        friends("stare", true, 90, step("keep", "look:friend", 2), "", p -> second(p, 6), (m, k) -> {}, (p, k) -> {});
        friends("stand close", true, 90, step("keep", "near:friend", 2), "", p -> second(p, 3), (m, k) -> {}, (p, k) -> {});
        friends("stand close, from far off", false, 90, step("keep", "near:friend", 2), "", p -> second(p, 8), (m, k) -> {}, (p, k) -> {});
        friends("stand behind", true, 90, step("keep", "behind:friend", 2), "", p -> second(p, 3), (m, k) -> {}, (p, k) -> {
            second().setYHeadRot(0);
        });
        friends("stand behind, but before", false, 90, step("keep", "behind:friend", 2), "", p -> second(p, 3), (m, k) -> {}, (p, k) -> second().setYHeadRot(180));
        friends("hide", true, 90, step("keep", "hidden:friend", 2), "", p -> {
            second(p, 5);
            for (int x = -3; x <= 3; x++) for (int y = 0; y <= 4; y++) put(p, x, y, 3, Blocks.STONE.defaultBlockState());
        }, (m, k) -> {}, (p, k) -> {});
        friends("hide, in the open", false, 90, step("keep", "hidden:friend", 2), "", p -> second(p, 5), (m, k) -> {}, (p, k) -> {});
        friends("punch", true, 60, step("strike", "friend", 1), "", p -> second(p, 2.5), (m, k) -> {
            if (k == 20) hit(m);
        }, (p, k) -> {});
        friends("push off something", true, 60, step("push", "friend", 4), "", p -> second(p, 2.5), (m, k) -> {
            if (k == 20) hit(m);
        }, (p, k) -> {
            if (k == 30) second().causeFallDamage(4.5f, 1, p.damageSources().fall());
        });
        friends("push, too low", false, 60, step("push", "friend", 4), "", p -> second(p, 2.5), (m, k) -> {
            if (k == 20) hit(m);
        }, (p, k) -> {
            if (k == 30) second().causeFallDamage(3, 1, p.damageSources().fall());
        });
        friends("they fell by themselves", false, 60, step("push", "friend", 4), "", p -> second(p, 4), (m, k) -> {}, (p, k) -> {
            if (k == 30) second().causeFallDamage(4.5f, 1, p.damageSources().fall());
        });
        friends("ban near, once the start's over", false, 130, step("keep", "any", 60), "near:friend", p -> second(p, 9), (m, k) -> {}, (p, k) -> {
            if (k == 5 && PrescriptTracker.live(p).open != null) PrescriptTracker.live(p).sinceRead = 590;
            if (k == 40) second().teleportTo(p.serverLevel(), o.x, o.y, o.z + 3, 180, 0);
        });
        friends("kill", true, 60, step("kill", "friend", 1), "", p -> second(p, 2.5), (m, k) -> {
            if (k == 20) hit(m);
        }, (p, k) -> {
            if (k == 15) second().setHealth(0.5f);
        });
    }

    static void swallow(Minecraft m, int k) {
        if (k == 10) {
            m.options.keyUse.setDown(true);
            m.gameMode.useItem(m.player, InteractionHand.MAIN_HAND);
        }
        if (k == 55) m.options.keyUse.setDown(false);
    }

    static void door(ServerPlayer p, int z) {
        BlockState d = Blocks.OAK_DOOR.defaultBlockState();
        put(p, 0, 0, z, d);
        put(p, 0, 1, z, d.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
    }

    static void pool(ServerPlayer p) {
        for (int x = -2; x <= 2; x++) for (int z = -1; z <= 8; z++) for (int y = 1; y <= 2; y++) put(p, x, -y, z, Blocks.WATER.defaultBlockState());
    }

    static void bed(ServerPlayer p) {
        BlockState s = Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH);
        p.level().setBlock(b.offset(2, 0, 2), s, 18);
        p.level().setBlock(b.offset(2, 0, 3), s.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 18);
        p.setRespawnPosition(p.level().dimension(), b.offset(2, 0, 3), 0, true, false);
    }

    /** The ground as it was, nobody about, nothing in their pockets, the blindfold on. */
    public static void fresh(ServerPlayer p) {
        if (o == Vec3.ZERO) {
            b = p.blockPosition();
            o = Vec3.atBottomCenterOf(b);
        }
        var l = p.serverLevel();
        p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        p.stopRiding();
        for (Entity e : l.getEntities(p, p.getBoundingBox().inflate(48), e -> !(e instanceof ServerPlayer))) e.discard();
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 10; z++) for (int y = -3; y <= 8; y++)
            l.setBlock(b.offset(x, y, z), (y >= 0 ? Blocks.AIR : y == -1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS);
        for (Entity e : l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(48))) e.discard();
        l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, l.getServer());
        l.setDayTime(6000);
        l.setWeatherParameters(6000, 0, false, false);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
        p.removeAllEffects();
        p.clearFire();
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(16);
        p.setDeltaMovement(Vec3.ZERO);
        p.teleportTo(l, o.x, o.y, o.z, 0, 0);
    }

    static void open(ServerPlayer p, List<Step> steps, String ban, int limit) {
        PrescriptTracker.Live l = PrescriptTracker.live(p);
        l.forget();
        l.helping = null;
        l.way = null;
        l.open = new Prescript(1000 + at, Prescript.Kind.PLAIN, "trial", steps, ban, limit, 1, false, false, false);
        if (ban.equals("near:friend") || steps.stream().anyMatch(s -> s.company() || s.target().startsWith("fr_"))) l.open.who = "Second";
        l.open.says = steps.stream().map(s -> PrescriptGrammar.plain(l.open, s)).toList();
        l.read = true;
        l.place = java.util.Set.of();
        IndexData.edit(p, d -> d.putInt("karma", 0));
        had = IndexData.obeyed(p);
    }

    static void release(Minecraft mc) {
        for (var k : List.of(mc.options.keyUp, mc.options.keyDown, mc.options.keyShift, mc.options.keyJump, mc.options.keySprint, mc.options.keyUse)) k.setDown(false);
        if (mc.screen != null) mc.setScreen(null);
        if (mc.player != null) look(mc, 0, 0);
    }

    /** Called every client tick; true once they're all done. {@code from}, {@code to}: which of them. */
    public static boolean run(Minecraft mc, MinecraftServer server, int from, int to) {
        to = Math.min(to, ALL.size());
        if (at < from) {
            at = from;
            t = -1;
        }
        if (at >= to) return true;
        Trial tr = ALL.get(at);
        t++;
        int k = t - 8, lim = tr.obeyed || !tr.ban.isEmpty() ? 4000 : tr.most;
        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
        if (t == 0) {
            release(mc);
            result = null;
            server.execute(() -> {
                PrescriptTracker.live(p).open = null;
                fresh(p);
                tr.set.accept(p);
            });
            return false;
        }
        if (k < 0) return false;
        if (k == 0) server.execute(() -> open(p, tr.steps, tr.ban, lim));
        tr.act.accept(mc, k);
        server.execute(() -> {
            tr.late.accept(p, k);
            PrescriptTracker.Live l = PrescriptTracker.live(p);
            if (k > 1 && result == null && l.open == null)
                result = IndexData.obeyed(p) > had ? "OBEYED" : "FAILED";
        });
        if (result != null || k > tr.most + 40) {
            String got = result == null ? "STILL OPEN " + status(p) : result, want = tr.obeyed ? "OBEYED" : "FAILED";
            if (got.equals(want)) good++;
            else bad++;
            ProjectMinecraft.LOGGER.info("TOUR trial {} {}: {} after {} ticks", got.equals(want) ? "ok " : "BAD", tr.name, got, k);
            at++;
            t = -1;
            release(mc);
            if (at >= to) server.execute(() -> TogetherScenes.leave(server, "Second"));
            if (at >= to) ProjectMinecraft.LOGGER.info("TOUR trials {} to {}: {} as they should be, {} not", from, to, good, bad);
        }
        return at >= to;
    }

    static String status(ServerPlayer p) {
        PrescriptTracker.Live l = PrescriptTracker.live(p);
        return l.open == null ? "none" : "step " + l.open.at + " progress " + l.open.progress + " facts " + new java.util.TreeSet<>(l.facts);
    }
}
