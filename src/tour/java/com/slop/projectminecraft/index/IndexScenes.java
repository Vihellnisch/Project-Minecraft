package com.slop.projectminecraft.index;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.arsenal.Gloves;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The tour's scenes of being a member: joining, the ways a slip comes, both slots, leaving; and each level of Karma. */
public final class IndexScenes {
    private IndexScenes() {}

    static void log(String s) {
        ProjectMinecraft.LOGGER.info("TOUR index " + s);
    }

    static void check(String what, boolean ok) {
        log((ok ? "ok  " : "BAD ") + what);
    }

    static void on(MinecraftServer s, Consumer<ServerPlayer> f) {
        s.execute(() -> f.accept(s.getPlayerList().getPlayers().get(0)));
    }

    static Prescript.Step easy() {
        return new Prescript.Step("jump", "any", 3, List.of());
    }

    static void none(ServerPlayer p) {
        PrescriptTracker.Live l = PrescriptTracker.live(p);
        l.open = null;
        l.helping = null;
        l.way = null;
        IndexData.edit(p, t -> t.putInt("next", 1 << 20));
    }

    static int slips(ServerPlayer p, int state) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(Index.SLIP.get()) && Slip.state(p.getInventory().getItem(i)) == state) n++;
        return n;
    }

    static Proselyte lone;
    static long gone;

    public static final int MEMBERS = 1010;

    /** {@code shot}: grabs a picture of that name. */
    public static void members(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.hideGui = false;
        if (w == 0) on(server, p -> {
            PrescriptTrial.fresh(p);
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            p.serverLevel().setDayTime(18000);
            for (int x = -3; x <= 3; x += 6) p.serverLevel().setBlock(PrescriptTrial.b.offset(x, 0, 4), Blocks.TORCH.defaultBlockState(), 3);
            lone = PrescriptTrial.mob(p, Index.PROSELYTE.get(), 3.2);
            lone.setNoAi(false);
            lone.lone(0);
        });
        if (w == 40) shot.accept("lone");
        if (w == 44) PrescriptTrial.touch(mc);
        if (w == 60) shot.accept("lone_slip");
        if (w == 64) mc.setScreen(null);
        if (w == 66) on(server, p -> {
            PrescriptTracker.Live l = PrescriptTracker.live(p);
            check("a Proselyte's favour is asked of somebody who isn't a member: " + (l.open == null ? "none" : l.open.text), l.open != null && l.helping != null && !IndexData.member(p));
            if (l.open != null) l.open.state = Prescript.State.OBEYED;
        });
        if (w == 100) shot.accept("lone_done");
        if (w == 110) on(server, p -> {
            boolean has = p.getInventory().contains(new ItemStack(Index.BLINDFOLD.get())) || !p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(8),
                    e -> e.getItem().is(Index.BLINDFOLD.get())).isEmpty();
            check("the blindfold for it", has);
            check("no Karma or Grace for a favour", IndexData.karma(p) == 0 && IndexData.grace(p) == 0);
            PrescriptTrial.fresh(p);
            p.serverLevel().setDayTime(6000);
        });
        if (w == 118) on(server, p -> {
            check("a member, worn as a helmet", IndexData.member(p));
            none(p);
            PrescriptTracker.Live l = PrescriptTracker.live(p);
            put(p, 2, Blocks.CHEST.defaultBlockState());
            Members.due(p, l, "chest");
        });
        if (w == 126) PrescriptTrial.useOn(mc, 0, 0, 2, net.minecraft.core.Direction.NORTH);
        if (w == 140) shot.accept("chest");
        if (w == 142) {
            mc.player.closeContainer();
            on(server, p -> {
                var c = (net.minecraft.world.level.block.entity.ChestBlockEntity) p.level().getBlockEntity(PrescriptTrial.b.offset(0, 0, 2));
                boolean in = false;
                for (int i = 0; i < c.getContainerSize(); i++) in |= c.getItem(i).is(Index.SLIP.get());
                check("a slip in the chest", in && PrescriptTracker.live(p).open != null && !PrescriptTracker.live(p).read);
                c.clearContent();
                none(p);
                put(p, 2, Blocks.AIR.defaultBlockState());
                PrescriptTrial.door(p, 3);
                Members.due(p, PrescriptTracker.live(p), "door");
            });
        }
        if (w == 150) PrescriptTrial.look(mc, 0, 6);
        if (w == 172) shot.accept("door");
        if (w == 176) on(server, p -> {
            var n = p.level().getEntitiesOfClass(NailedSlip.class, p.getBoundingBox().inflate(8));
            check("a slip nailed to the door", n.size() == 1);
            if (!n.isEmpty()) n.get(0).interact(p, InteractionHand.MAIN_HAND);
            check("and taken down", slips(p, Slip.OPEN) == 1);
            none(p);
            PrescriptTrial.fresh(p);
            Members.due(p, PrescriptTracker.live(p), "zombie");
            PrescriptTrial.mob(p, EntityType.ZOMBIE, 2).setHealth(0.5f);
        });
        if (w == 190) PrescriptTrial.hit(mc);
        if (w == 200) on(server, p -> {
            check("a slip off a zombie", PrescriptTracker.live(p).open != null);
            none(p);
            PrescriptTrial.fresh(p);
            Members.due(p, PrescriptTracker.live(p), "villager");
            PrescriptTrial.mob(p, EntityType.VILLAGER, 2.2);
        });
        if (w == 216) PrescriptTrial.touch(mc);
        if (w == 224) on(server, p -> {
            check("a slip from a villager", PrescriptTracker.live(p).open != null && slips(p, Slip.OPEN) == 1);
            none(p);
            PrescriptTrial.fresh(p);
            Members.due(p, PrescriptTracker.live(p), "fish");
        });
        if (w == 228) on(server, p -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.ItemFishedEvent(List.of(new ItemStack(Items.COD)), 1,
                new net.minecraft.world.entity.projectile.FishingHook(p, p.level(), 0, 0))));
        if (w == 232) on(server, p -> {
            check("a slip out of a fish", PrescriptTracker.live(p).open != null && slips(p, Slip.OPEN) == 1);
            none(p);
            PrescriptTrial.fresh(p);
            Members.due(p, PrescriptTracker.live(p), "yan");
        });
        if (w == 285) shot.accept("yan");
        if (w == 320) on(server, p -> check("a slip from Yan", PrescriptTracker.live(p).open != null && slips(p, Slip.OPEN) == 1));
        if (w == 390) on(server, p -> {
            check("Yan's gone again", p.level().getEntitiesOfClass(Yan.class, p.getBoundingBox().inflate(32)).isEmpty());
            none(p);
            PrescriptTrial.fresh(p);
            Prescript q = new Prescript(77, Prescript.Kind.PLAIN, "To the one with the cold hands:\nWalk to a road. Then greet the first person you meet. Afterwards, wave at the sky at forty-five degrees for thirty seconds, with nobody near to see it. "
                    + "Do not jump until it is done. It has already been decided how this ends.", List.of(easy()), "", 24000, 1, false, false, false);
            Members.give(p, PrescriptTracker.live(p), q, "hand", null);
            p.getInventory().selected = 0;
        });
        if (w == 396) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        if (w == 410) shot.accept("slip_open");
        if (w == 412) {
            mc.setScreen(null);
            mc.options.keyJump.setDown(true);
            on(server, p -> check("reading it starts the time", PrescriptTracker.live(p).read));
        }
        if (w == 470) {
            mc.options.keyJump.setDown(false);
            on(server, p -> check("three jumps: obeyed, stamped, Grace 1", IndexData.grace(p) == 1 && slips(p, Slip.STAMPED) == 1 && PrescriptTracker.live(p).open == null));
        }
        if (w == 474) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        if (w == 486) shot.accept("slip_stamped");
        if (w == 488) mc.setScreen(null);
        if (w == 490) on(server, p -> {
            PrescriptTrial.fresh(p);
            Prescript q = new Prescript(78, Prescript.Kind.CRYPTIC, "The loom hesitated here. Give the ceiling of the world your full attention, for thirty seconds, where the wind reads aloud.", List.of(easy()), "", 6000, 1, false, true, false);
            Members.give(p, PrescriptTracker.live(p), q, "hand", null);
        });
        if (w == 496) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        if (w == 510) shot.accept("slip_forged");
        if (w == 512) {
            mc.setScreen(null);
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new IndexNet.Tear(78));
        }
        if (w == 520) on(server, p -> {
            check("torn up: Karma 25, the slip's gone", IndexData.karma(p) == 25 && slips(p, Slip.OPEN) + slips(p, Slip.RUN) == 0);
            IndexData.edit(p, t -> t.putInt("karma", 0));
            PrescriptTrial.fresh(p);
            Members.give(p, PrescriptTracker.live(p), new Prescript(79, Prescript.Kind.PLAIN, "Jump three times.", List.of(easy()), "", 40, 1, false, false, false), "hand", null);
            Members.read(p, 79);
        });
        if (w == 566) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        if (w == 580) shot.accept("slip_run");
        if (w == 582) {
            mc.setScreen(null);
            on(server, p -> check("out of time: Karma 10, the ink's run", IndexData.karma(p) == 10 && slips(p, Slip.RUN) == 1));
        }
        // from the helmet slot to a Curios one, and it's not leaving
        if (w == 584) on(server, p -> {
            Members.give(p, PrescriptTracker.live(p), new Prescript(80, Prescript.Kind.PLAIN, "Jump three times.", List.of(easy()), "", 24000, 1, false, false, false), "hand", null);
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            if (!Gloves.CURIOS) log("Curios isn't here: helmet slot only");
        });
        if (w == 640) on(server, p -> {
            check("nothing on for a moment isn't leaving", IndexData.member(p) && PrescriptTracker.live(p).open != null);
            if (Gloves.CURIOS) wear(p);
            else p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
        });
        if (w == 650) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        if (w == 670) shot.accept("curios");
        if (w == 672) mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (w == 820) on(server, p -> {
            check("still a member after nine seconds, in " + (Gloves.CURIOS ? "a Curios slot (helmet slot empty: " + p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() + ")" : "the helmet slot"),
                    IndexData.member(p) && Blindfold.worn(p) && PrescriptTracker.live(p).open != null);
            gone = IndexData.karma(p);
            if (Gloves.CURIOS) bare(p);
            else p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        });
        if (w == 996) on(server, p -> check("off for good: not a member, the open one failed (Karma " + gone + " to " + IndexData.karma(p) + ")",
                !IndexData.member(p) && IndexData.karma(p) == gone + 10 && PrescriptTracker.live(p).open == null));
    }

    static void put(ServerPlayer p, int z, BlockState s) {
        PrescriptTrial.put(p, 0, 0, z, s);
    }

    static void wear(ServerPlayer p) {
        top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("head", 0, new ItemStack(Index.BLINDFOLD.get())));
        check("Curios lets it go in a head slot", top.theillusivec4.curios.api.CuriosApi.isStackValid(new top.theillusivec4.curios.api.SlotContext("head", p, 0, false, true), new ItemStack(Index.BLINDFOLD.get()))
                && !top.theillusivec4.curios.api.CuriosApi.isStackValid(new top.theillusivec4.curios.api.SlotContext("ring", p, 0, false, true), new ItemStack(Index.BLINDFOLD.get()))
                && top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).map(h -> h.getStacksHandler("head").isPresent()).orElse(false));
    }

    static void bare(ServerPlayer p) {
        top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p).ifPresent(h -> h.setEquippedCurio("head", 0, ItemStack.EMPTY));
    }

    public static final int KARMA = 1150;
    static int had;

    public static void karma(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.hideGui = false;
        if (w == 0) on(server, PrescriptTrial::fresh);
        for (int l = 1; l <= 5; l++) {
            int at = 20 + (l - 1) * 40, lev = l;
            if (w == at) on(server, p -> {
                none(p);
                p.getInventory().clearContent();
                p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
                p.setHealth(20);
                Karma.set(p, Karma.AT[lev - 1]);
                IndexData.edit(p, t -> {
                    t.putInt("cruelty", 1 << 20);
                    t.putInt("collect", 1 << 20);
                });
                check("Karma level " + lev + ", and word of it", Karma.level(p) == lev && slips(p, Slip.NOTICE) == 1);
                if (lev == 1) check("a slap on the wrist: health " + p.getHealth() + ", luck gone", p.getHealth() < 20 && p.hasEffect(net.minecraft.world.effect.MobEffects.UNLUCK));
            });
            if (w == at + 8) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            if (w == at + 24) shot.accept("notice_" + l);
            if (w == at + 26) mc.setScreen(null);
        }
        if (w == 230) on(server, p -> {
            PrescriptTrial.fresh(p);
            for (int i = 0; i < 9; i++) p.getInventory().setItem(i, new ItemStack(List.of(Items.STONE, Items.IRON_SWORD, Items.TORCH, Items.BREAD, Items.OAK_LOG, Items.BUCKET, Items.APPLE, Items.BOW, Items.DIRT).get(i), i == 3 ? 20 : 1));
            Karma.shuffle(p);
            check("the hotbar's moved, all of it there", !p.getInventory().getItem(0).is(Items.STONE) && java.util.stream.IntStream.range(0, 9).noneMatch(i -> p.getInventory().getItem(i).isEmpty()));
            p.getInventory().clearContent();
            p.getInventory().setItem(4, new ItemStack(Items.BREAD, 20));
            check("some bread to ash", Karma.ash(p) && p.getInventory().getItem(4).getCount() < 20 && p.getInventory().getItem(4).getCount() >= 16);
            var v = PrescriptTrial.mob(p, EntityType.VILLAGER, 2.2);
            v.setVillagerData(v.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
            check("villagers won't deal with them (this one has " + v.getOffers().size() + " trades)", Karma.shunned(p) && !v.getOffers().isEmpty());
        });
        if (w == 250) PrescriptTrial.touch(mc);
        if (w == 262) {
            log((mc.screen == null ? "ok  " : "BAD ") + "no trading screen opened");
            shot.accept("shunned");
        }
        // come to collect
        if (w == 266) on(server, p -> {
            PrescriptTrial.fresh(p);
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            p.serverLevel().setDayTime(12600);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 2000, 4, false, false));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 2000, 2, false, false));
            p.getInventory().setItem(3, new ItemStack(Items.GOLDEN_APPLE, 3));
            p.getInventory().setItem(5, new ItemStack(Items.DIAMOND_PICKAXE));
            had = 0;
            check("three come", Karma.collect(p, 3) == 3);
        });
        if (w == 270) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w > 270 && w < 400) {
            mc.options.hideGui = true;
            PrescriptTrial.look(mc, 62, 6);
        }
        if (w >= 276 && w < 372 && w % 2 == 0) shot.accept(String.format("collect_%02d", (w - 276) / 2));
        if (w > 300 && w < 900) on(server, p -> {
            var ps = p.level().getEntitiesOfClass(Proselyte.class, p.getBoundingBox().inflate(60));
            Proselyte thief = ps.stream().filter(q -> !q.taken.isEmpty()).findFirst().orElse(null);
            if (thief != null && had == 0 && w > 400) {
                had = 1;
                log("ok   one's made off with " + thief.taken + ", after the blows left " + p.getHealth() + " health");
                gone = p.level().getGameTime();
                for (Proselyte q : ps) if (q != thief) q.discard();
            }
            if (had == 1 && ps.isEmpty()) {
                had = 2;
                check("it got away, and it's written down", IndexData.data(p).getList("taken", 10).size() == 1);
                check("it's brought back by the next to come", Karma.collect(p, 1) == 1 && IndexData.data(p).getList("taken", 10).isEmpty());
                for (Proselyte q : p.level().getEntitiesOfClass(Proselyte.class, p.getBoundingBox().inflate(60))) q.hurt(p.damageSources().playerAttack(p), 500);
                check("and won back by killing it", !p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(40),
                        e -> e.getItem().is(Items.GOLDEN_APPLE) || e.getItem().is(Items.DIAMOND_PICKAXE)).isEmpty());
            }
        });
        if (w == 900) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            on(server, p -> {
                if (had != 2) check("the thief's whole way (got to " + had + ")", false);
                PrescriptTrial.fresh(p);
                for (int i = 0; i < 40; i++) {
                    none(p);
                    if (Members.arrive(p, PrescriptTracker.live(p), "hand", null).atonement) break;
                }
                Prescript q = PrescriptTracker.live(p).open;
                check("at 100 the next is the atonement: " + q.text, q.atonement && q.steps.size() == 3);
                q.state = Prescript.State.OBEYED;
            });
        }
        if (w == 910) on(server, p -> {
            check("atoned: Karma " + IndexData.karma(p), IndexData.karma(p) == 0);
            IndexData.setGrace(p, 9);
        });
        // dying with it on isn't leaving
        if (w == 940) on(server, p -> {
            check("Grace 9: health " + p.getMaxHealth() + ", armour " + p.getArmorValue(), p.getMaxHealth() == 24 && p.getArmorValue() >= 2);
            none(p);
            Members.give(p, PrescriptTracker.live(p), new Prescript(90, Prescript.Kind.PLAIN, "Jump three times.", List.of(easy()), "", 24000, 1, false, false, false), "hand", null);
            p.hurt(p.damageSources().genericKill(), 10000);
        });
        if (w == 1145) on(server, p -> check("died, up again without it for eight seconds and more: still a member, nothing failed", !Blindfold.worn(p) && IndexData.member(p) && IndexData.karma(p) == 0
                && PrescriptTracker.live(p).open != null));
    }

    /** What the game's own dice write for somebody in this world. */
    public static void samples(MinecraftServer server) {
        on(server, p -> {
            Random r = new Random(5);
            for (int i = 0; i < 5; i++) log("sample " + PrescriptGrammar.write(r, Reading.ctx(p)).text.replace('\n', ' '));
        });
    }
}
