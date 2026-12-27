package com.slop.projectminecraft.index;

import com.mojang.authlib.GameProfile;
import com.slop.projectminecraft.client.CinematicCamera;
import com.slop.projectminecraft.identity.DistortForm;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.IndexKit;
import com.slop.projectminecraft.identity.IndexSlips;
import com.slop.projectminecraft.identity.PinkyKit;
import com.slop.projectminecraft.pinky.Adept;
import com.slop.projectminecraft.registry.ModItems;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * With others there (players the server has, though nobody's behind them: what's sent to them is written down). index_two_watch: somebody
 * else's distortion and ending, seen by you; index_two_carve: somebody else's Carve, then yours before them; index_two_yan: who gets what
 * off Yan; index_two_boons: whom the Messenger's boons reach. And alone: index_id_boss: slips, a Prescript and the distortion against a
 * boss that fights back; index_id_places: distorted in a tunnel, in water, logged out and in, and into the void.
 */
@EventBusSubscriber(modid = com.slop.projectminecraft.ProjectMinecraft.MODID)
public final class TogetherScenes {
    private TogetherScenes() {}

    static void check(String what, boolean ok) {
        IndexScenes.check(what, ok);
    }

    static final Vec3 AT = MessengerScenes.AT;

    // ------------------------------------------------------------------ somebody else

    /** Nobody at the other end: it counts what would have reached them. */
    static final class Heard extends Connection {
        final Map<String, Integer> got = new TreeMap<>();
        final List<Object> all = new ArrayList<>();

        Heard() {
            super(PacketFlow.SERVERBOUND);
        }

        @Override
        public void send(Packet<?> packet, @org.jetbrains.annotations.Nullable PacketSendListener l, boolean flush) {
            if (packet instanceof ClientboundBundlePacket b) b.subPackets().forEach(this::note);
            else note(packet);
        }

        private void note(Packet<?> packet) {
            if (!(packet instanceof ClientboundCustomPayloadPacket c)) return;
            got.merge(c.payload().type().id().getPath(), 1, Integer::sum);
            all.add(c.payload());
        }

        <T> List<T> of(Class<T> k) {
            return all.stream().filter(k::isInstance).map(k::cast).toList();
        }
    }

    static final Map<String, ServerPlayer> HERE = new TreeMap<>();
    static final Map<String, Heard> EARS = new TreeMap<>();

    static ServerPlayer join(MinecraftServer s, String name, Vec3 at, float yaw) {
        var who = new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
        Heard ears = new Heard();
        new EmbeddedChannel(ears);
        NetworkRegistry.configureMockConnection(ears);
        var cookie = CommonListenerCookie.createInitial(who, false);
        ServerPlayer q = new ServerPlayer(s, s.overworld(), who, cookie.clientInformation());
        s.getPlayerList().placeNewPlayer(ears, q, cookie);
        q.setGameMode(GameType.SURVIVAL);
        q.teleportTo(s.overworld(), at.x, at.y, at.z, yaw, 0);
        q.setYBodyRot(yaw);
        q.setYHeadRot(yaw);
        HERE.put(name, q);
        EARS.put(name, ears);
        return q;
    }

    static void leave(MinecraftServer s, String name) {
        ServerPlayer q = HERE.remove(name);
        EARS.remove(name);
        if (q != null) s.getPlayerList().remove(q);
    }

    /** (Their connection does this for a player who's really there.) */
    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        for (ServerPlayer q : List.copyOf(HERE.values())) if (!q.isRemoved()) q.doTick();
    }

    static void messenger(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        if (Identity.active(p) == Identity.INDEX) return;
        if (Identity.active(p) >= 0) {
            DistortTour.switchable(p);
            Identity.transform(p, -1);
        }
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(ModItems.LCB_PDA.get()));
        Identity.syncCard(p, new ItemStack(Index.INDEX_CARD.get()), Identity.INDEX);
        DistortTour.switchable(p);
        Identity.transform(p, Identity.INDEX);
        check(p.getScoreboardName() + " is the Index Messenger", Identity.active(p) == Identity.INDEX);
    }

    static void nine(ServerPlayer p) {
        IndexKit.tourTier(p, 3);
        IndexSlips.tourHold(p, true);
        DistortForm.rested(p);
        IndexSlips.set(p, 9, 0);
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime = 0;
        p.hurt(p.damageSources().mobAttack(MessengerScenes.dummy), 500);
    }

    /** Where they stand and look, theirs to see with. */
    static void stand(MinecraftServer s, double x, double z, double tx, double tz) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        IndexScenes.on(s, p -> p.teleportTo(p.server.overworld(), AT.x + x, AT.y, AT.z + z, yaw, -4));
    }

    static boolean taken;

    // ------------------------------------------------------------------ somebody else's distortion

    public static final int WATCH = 520;

    public static void watch(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, p -> {
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            if (Identity.active(p) >= 0) {
                DistortTour.switchable(p);
                Identity.transform(p, -1);
            }
            p.setGameMode(GameType.SURVIVAL);
            p.setHealth(p.getMaxHealth());
            ServerPlayer q = join(server, "Second", AT, 0);
            MessengerScenes.dummy(p, 6);
            messenger(q);
        });
        if (w < 30) return;
        MessengerScenes.mine(mc);
        if (w == 30) {
            taken = false;
            stand(server, 7.5, 3, 0, 1.5);
        }
        taken |= CinematicCamera.active() || mc.getCameraEntity() != mc.player;
        var other = mc.level.players().stream().filter(o -> o != mc.player).findFirst().orElse(null);
        if (w == 50) {
            check("the other's here to be seen", other != null);
            shot.accept("human");
        }
        if (w == 68) IndexScenes.on(server, p -> nine(HERE.get("Second")));       // (nobody's hurt in their first three seconds in a world)
        if (w >= 62 && w < 158 && w % 12 == 0) shot.accept("turn_" + (w - 60));
        if (w == 100) check("your client knows they're distorting", other != null && com.slop.projectminecraft.client.identity.DistortClient.on(other) && !com.slop.projectminecraft.client.identity.DistortClient.on(mc.player));
        if (w == 166) IndexScenes.on(server, p -> check("theirs is out " + Arrays.toString(DistortTour.at(HERE.get("Second"))) + ", you're not " + Arrays.toString(DistortTour.at(p)),
                DistortTour.at(HERE.get("Second"))[0] == DistortForm.OUT && DistortTour.at(p)[0] == 0));
        if (w == 170 || w == 180 || w == 190) IndexScenes.on(server, p -> Identity.action(HERE.get("Second"), Identity.A_SKILL, 0, 0));
        if (w == 178 || w == 188 || w == 201) shot.accept("fist_" + w);
        if (w == 230) IndexScenes.on(server, p -> Identity.action(HERE.get("Second"), Identity.A_USE, 0, 0));
        if (w == 246 || w == 258) shot.accept("lock_" + w);
        if (w == 285) IndexScenes.on(server, p -> {
            DistortForm.tourLeft(HERE.get("Second"), 500);
            p.teleportTo(p.serverLevel(), AT.x + 4, AT.y, AT.z + 5, 90, -4);                // (by the one it falls on)
            p.setHealth(p.getMaxHealth());
        });
        if (w == 290) IndexScenes.on(server, p -> Identity.action(HERE.get("Second"), Identity.A_USE, 1, 0));
        if (w >= 292 && w < 420 && w % 10 == 0) shot.accept("ending_" + (w - 290));
        if (w == 380) IndexScenes.on(server, p -> {
            check("their blade fell beside you: health " + p.getHealth() + "; on the husk: " + (1000 - MessengerScenes.dummy.getHealth()), p.getHealth() >= p.getMaxHealth() && MessengerScenes.dummy.getHealth() < 970);
            check("they're themselves again " + Arrays.toString(DistortTour.at(HERE.get("Second"))), DistortTour.at(HERE.get("Second"))[0] == DistortForm.BACK);
        });
        if (w == 480) {
            check("your own eyes stayed yours through both", !taken);
            check("and their form's gone for you", other != null && !com.slop.projectminecraft.client.identity.DistortClient.on(other));
            IndexScenes.on(server, p -> {
                MessengerScenes.dummy.discard();
                leave(server, "Second");
            });
        }
        if (w == 500) check("gone when they leave", mc.level.players().size() == 1);
    }

    // ------------------------------------------------------------------ somebody else's Carve, then yours

    public static final int CARVE = 640;
    static IronGolem bag;

    static void lord(ServerPlayer p, double x) {
        var l = p.server.overworld();
        if (bag != null) bag.discard();
        for (Adept a : l.getEntitiesOfClass(Adept.class, p.getBoundingBox().inflate(60))) a.discard();
        p.teleportTo(l, AT.x + x, AT.y, AT.z, 0, 0);
        bag = EntityType.IRON_GOLEM.create(l);
        bag.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600);
        bag.setHealth(600);
        bag.setNoAi(true);
        bag.moveTo(AT.x + x, AT.y, AT.z + 5, 180, 0);
        l.addFreshEntity(bag);
        if (Identity.active(p) != Identity.PINKY) {
            if (Identity.active(p) >= 0) {
                DistortTour.switchable(p);
                Identity.transform(p, -1);
            }
            p.getInventory().clearContent();
            p.getInventory().add(new ItemStack(ModItems.LCB_PDA.get()));
            DistortTour.switchable(p);
            p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2), "projectminecraft pinky lord 3");
        }
        check(p.getScoreboardName() + " is the Pinky's", Identity.active(p) == Identity.PINKY);
        PinkyKit.tourReady(p);
    }

    static void carve(ServerPlayer p, int kind) {
        PinkyKit.tourReady(p);
        PinkyKit.tourTier(p, 3);
        PinkyKit.tourContamination(p, 2);
        PinkyKit.tourNext(p, kind);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, bag.getEyePosition());
        PinkyKit.use(p, true);
    }

    public static void carve(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, p -> {
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            p.setGameMode(GameType.SURVIVAL);
            lord(join(server, "Second", AT, 0), 0);
        });
        if (w < 30) return;
        MessengerScenes.mine(mc);
        if (w == 30) {
            taken = false;
            stand(server, 9, 2, 0, 3);
        }
        if (w == 50) IndexScenes.on(server, p -> carve(HERE.get("Second"), Adept.WU));
        if (w > 50 && w < 280) {
            taken |= CinematicCamera.active();
            if (w % 14 == 0) shot.accept("theirs_" + (w - 50));
            if (w % 20 == 0) IndexScenes.on(server, p -> IndexScenes.log("their Carve +" + (w - 50) + ": " + PinkyKit.debug(HERE.get("Second")).replace('\n', ' ') + " bag " + bag.getHealth() + " you " + p.getHealth()));
        }
        if (w == 280) {
            check("your eyes stayed yours through their Carve", !taken);
            IndexScenes.on(server, p -> {
                check("it fell on the golem (" + bag.getHealth() + "), not on you (" + p.getHealth() + ")", bag.getHealth() < 560 && p.getHealth() >= p.getMaxHealth());
                HERE.get("Second").teleportTo(p.serverLevel(), AT.x + 9, AT.y, AT.z + 2, 90, 0);
                lord(p, 0);
            });
        }
        if (w == 320) IndexScenes.on(server, p -> {
            EARS.get("Second").all.clear();
            EARS.get("Second").got.clear();
            HERE.get("Second").setHealth(20);
            carve(p, Adept.SI);
        });
        if (w == 440) check("yours is a cutscene to you", CinematicCamera.active());
        if (w == 440) shot.accept("yours");
        if (w == 560) IndexScenes.on(server, p -> {
            var c = EARS.get("Second").of(com.slop.projectminecraft.network.CarvePayload.class);
            check("the other's told of yours: " + c.size() + " scene; heard " + EARS.get("Second").got, c.size() == 1);
            check("and isn't hurt by it: " + HERE.get("Second").getHealth(), HERE.get("Second").getHealth() >= 20);
            bag.discard();
            leave(server, "Second");
            DistortTour.switchable(p);
            Identity.transform(p, -1);
        });
    }

    // ------------------------------------------------------------------ what Yan leaves to each

    public static final int YAN = 700;

    static boolean owns(ServerPlayer p, ServerLevel l, net.minecraft.world.item.Item what) {
        if (p.getInventory().countItem(what) > 0) return true;
        for (ItemEntity i : l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(48))) {
            CompoundTag t = i.saveWithoutId(new CompoundTag());
            if (i.getItem().is(what) && t.hasUUID("Owner") && t.getUUID("Owner").equals(p.getUUID())) return true;
        }
        return false;
    }

    public static void yan(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 0) IndexScenes.on(server, p -> {
            join(server, "Second", p.position(), 0);
            join(server, "Third", p.position(), 0);
        });
        if (w == 0) LoomScenes.moves(mc, server, 0);
        if (w >= 70 && w < 130) LoomScenes.moves(mc, server, w - 40);           // (the vault takes a while to be there the first time)
        if (w == 10) IndexScenes.on(server, p -> {
            for (String n : new String[]{"Second", "Third"}) Loom.enter(HERE.get(n), p.getUUID(), p.position());
        });
        if (w == 131) IndexScenes.on(server, p -> {
            p.setGameMode(GameType.SURVIVAL);
            LoomScenes.tough(p);
            LoomScenes.mark.discard();
            int slot = Loom.slotAt(p.getX()), i = 0;
            for (ServerPlayer q : List.of(p, HERE.get("Second"), HERE.get("Third"))) {
                q.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2000, 4, false, false));
                Vec3 v = Loom.spot(slot, -4 + 4 * i++, 20);
                q.teleportTo(p.serverLevel(), v.x, v.y, v.z, 180, 0);
            }
            check("three of them in the one vault: " + p.serverLevel().players().size(), p.serverLevel().players().size() == 3);
        });
        if (w == 145) IndexScenes.on(server, p -> {
            YanDistorted y = LoomScenes.y;
            var ds = p.damageSources();
            for (int i = 0; i < 10; i++) {
                y.right.invulnerableTime = 0;
                y.right.hurt(ds.playerAttack(p), 14);
                y.right.invulnerableTime = 0;
                y.right.hurt(ds.playerAttack(HERE.get("Second")), 5);
            }
            y.right.invulnerableTime = 0;
            y.right.hurt(ds.playerAttack(HERE.get("Third")), 6);
            IndexScenes.log("dealt " + y.dealt + ", the hand at " + y.right.getHealth());
            HERE.get("Third").setHealth(20);
        });
        if (w == 175) IndexScenes.on(server, p -> {
            EARS.values().forEach(e -> e.got.clear());
            LoomScenes.y.setHealth(0);
        });
        if (w == 245) shot.accept("down");
        if (w == 600) IndexScenes.on(server, p -> {
            ServerLevel l = p.serverLevel();
            ServerPlayer q = HERE.get("Second"), r = HERE.get("Third");
            check("over: " + LoomScenes.y.isRemoved(), LoomScenes.y.isRemoved());
            check("the winner: card, stamp, Thread, seen", owns(p, l, Index.INDEX_CARD.get()) && owns(p, l, Index.FORGERS_STAMP.get()) && owns(p, l, Index.INDEX_THREAD.get()) && Identity.sawVision(p, Identity.INDEX) && Loom.beaten(p));
            check("the other, who did a quarter: card and vision " + EARS.get("Second").got, owns(q, l, Index.INDEX_CARD.get()) && Identity.sawVision(q, Identity.INDEX) && Loom.beaten(q) && !owns(q, l, Index.FORGERS_STAMP.get()));
            check("their Mirror was shown it", EARS.get("Second").got.getOrDefault("mirror", 0) > 0);
            check("the one who barely touched him: neither", !owns(r, l, Index.INDEX_CARD.get()) && !Identity.sawVision(r, Identity.INDEX) && !Loom.beaten(r));
            leave(server, "Second");
            leave(server, "Third");
        });
        if (w == 660) IndexScenes.on(server, Loom::leave);
    }

    // ------------------------------------------------------------------ the Messenger's boons

    public static final int BOONS = 230;
    static final Seen KINDS = new Seen();

    /** (What each had of ours, by kind.) */
    static final class Seen {
        int seen, same, other, tooMany, far, foe, times;
    }

    static int ours(LivingEntity e) {
        int n = 0;
        if (e.hasEffect(MobEffects.DAMAGE_BOOST)) n |= 1;
        if (e.hasEffect(MobEffects.DAMAGE_RESISTANCE)) n |= 2;
        if (e.hasEffect(MobEffects.MOVEMENT_SPEED)) n |= 4;
        if (e.hasEffect(MobEffects.DIG_SPEED)) n |= 8;
        return n;
    }

    static Wolf dog;

    public static void boons(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        MessengerScenes.mine(mc);
        if (w == 5) IndexScenes.on(server, p -> {
            messenger(p);
            MessengerScenes.dummy(p, 3);
            join(server, "Second", AT.add(4, 0, -2), 0);
            join(server, "Third", AT.add(24, 0, 0), 0);
            dog = EntityType.WOLF.create(p.level());
            dog.tame(HERE.get("Second"));
            dog.setOrderedToSit(true);
            dog.moveTo(AT.x - 3, AT.y, AT.z - 1);
            p.serverLevel().addFreshEntity(dog);
        });
        if (w == 30) MessengerScenes.again(server, 3, 0, false);
        if (w == 32) IndexScenes.on(server, p -> {
            IndexKit.tourTier(p, 2);
            IndexSlips.tourHold(p, true);
            IndexSlips.set(p, 0, 0);
        });
        if (w >= 40 && w < 200 && w % 16 == 8) IndexScenes.on(server, p -> {
            IndexKit.tourReady(p, 0, false);
            IndexSlips.write(p, IndexSlips.FORGED);
            Identity.action(p, Identity.A_SKILL, 0, 0);
        });
        if (w >= 56 && w < 200 && w % 16 == 6) IndexScenes.on(server, p -> {
            int a = ours(p), b = ours(HERE.get("Second"));
            KINDS.times++;
            KINDS.seen |= a;
            if (a != 0 && a == b && a == ours(dog)) KINDS.same++;
            if (Integer.bitCount(b) > 1) KINDS.tooMany++;
            if (ours(HERE.get("Third")) != 0) KINDS.far++;
            if (ours(MessengerScenes.dummy) != 0) KINDS.foe++;
        });
        if (w == 150) shot.accept("boon");
        if (w == 210) IndexScenes.on(server, p -> {
            check("each of " + KINDS.times + " the same for you, the other player and their dog: " + KINDS.same + "; kinds " + Integer.toBinaryString(KINDS.seen), KINDS.same == KINDS.times && KINDS.times >= 9 && Integer.bitCount(KINDS.seen) > 1);
            check("never two at once (" + KINDS.tooMany + "), never the one 24 blocks off (" + KINDS.far + "), never a foe (" + KINDS.foe + ")", KINDS.tooMany + KINDS.far + KINDS.foe == 0);
            dog.discard();
            leave(server, "Second");
            leave(server, "Third");
            IndexSlips.tourHold(p, false);
        });
    }

    // ------------------------------------------------------------------ a boss that fights back

    public static final int BOSS = 2600;
    static net.minecraft.world.entity.Mob boss;
    static final Map<String, float[]> DEALT = new TreeMap<>();
    static float took, tookForm;
    static int bossOver = -1, last = -1, slips, distortions, outAt = -1, humanTicks, formTicks;
    static float graceWas, karmaWas;
    static boolean prescribed;

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post e) {
        if (boss == null) return;
        if (e.getEntity() == boss && e.getSource().getEntity() instanceof ServerPlayer p) {
            int[] f = DistortTour.at(p);
            String k = f[0] == DistortForm.NONE || f[0] == DistortForm.BACK ? "human " + (int) IndexKit.tourState(p)[0] : f[0] == DistortForm.ENDING ? "ending" : "form " + f[1];
            float[] d = DEALT.computeIfAbsent(k, x -> new float[2]);
            d[0]++;
            d[1] += e.getNewDamage();
        }
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().getEntity() != null) {
            if (DistortTour.at(p)[0] == DistortForm.OUT) tookForm += e.getNewDamage();
            else took += e.getNewDamage();
        }
    }

    public static boolean bossDone() {
        return bossOver == -2;
    }

    public static void boss(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 0) MessengerScenes.mine(mc);
        if (w == 5) IndexScenes.on(server, p -> {
            messenger(p);
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            // (put on before the Identity, as they would)
            DistortTour.switchable(p);
            Identity.transform(p, -1);
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
            DistortTour.switchable(p);
            Identity.transform(p, Identity.INDEX);
            IndexScenes.none(p);
            PrescriptTracker.Live l = PrescriptTracker.live(p);
            Members.due(p, l, "chat");
        });
        if (w == 20) IndexScenes.on(server, p -> {
            check("a member under the Identity too", IndexData.member(p));
            PrescriptTracker.Live l = PrescriptTracker.live(p);
            // one that asks for something of its own, and takes the whole fight
            l.open = new Prescript(7, Prescript.Kind.values()[0], "Jump forty times.", List.of(new Prescript.Step("jump", "any", 40, List.of())), "", 72000, 1, false, false, false);
            l.read = true;
            graceWas = IndexData.grace(p);
            karmaWas = IndexData.karma(p);
        });
        if (w == 60) IndexScenes.on(server, p -> {
            IndexKit.tourTier(p, 3);
            IndexKit.tourReady(p, 0, false);
            IndexSlips.tourHold(p, false);
            IndexSlips.set(p, 0, 0);
            DistortForm.rested(p);
            p.setHealth(p.getMaxHealth());
            p.teleportTo(p.serverLevel(), AT.x, AT.y, AT.z, 0, 0);
            var l = com.slop.projectminecraft.registry.ModEntities.LEI_HENG.get().create(p.level());
            l.moveTo(AT.x, AT.y, AT.z + 8, 180, 0);
            l.setTarget(p);
            p.serverLevel().addFreshEntity(l);
            boss = l;
            IndexScenes.log("the boss: " + l.getHealth() + " health");
        });
        if (w < 64 || bossOver != -1) {
            if (bossOver > 0 && w == bossOver + 60) bossOver = -2;
            return;
        }
        MessengerScenes.mine(mc);
        LivingEntity c = boss == null || !(mc.level.getEntity(boss.getId()) instanceof LivingEntity x) ? null : x;
        boolean scene = CinematicCamera.active();
        if (c != null && !scene) {
            Vec3 d = c.getEyePosition().subtract(mc.player.getEyePosition());
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
            mc.options.keyUp.setDown(d.horizontalDistance() > 2.6 && last != IndexSlips.WAIT);
        } else mc.options.keyUp.setDown(false);
        mc.options.keyShift.setDown(last == IndexSlips.BOW && w % 40 < 16);
        mc.options.keyJump.setDown(last == IndexSlips.AIR && w % 30 < 3 || w % 60 < 2);
        if (last == IndexSlips.TURN) mc.player.setYRot(mc.player.getYRot() + 15 * (w % 24));
        if (w % 4 == 0) IndexScenes.on(server, p -> {
            if (bossOver != -1) return;
            int[] f = DistortTour.at(p);
            boolean out = f[0] == DistortForm.OUT;
            if (f[0] == DistortForm.NONE) humanTicks += 4;
            if (out) formTicks += 4;
            if (f[0] == DistortForm.TURN && outAt < 0) {
                distortions++;
                outAt = w;
                IndexScenes.log("distorted at " + w + "; the boss at " + boss.getHealth() + "; dealt so far " + told());
            }
            if (f[0] == DistortForm.BACK && outAt > 0) {
                IndexScenes.log("back at " + w + "; the boss at " + boss.getHealth() + ", you at " + p.getHealth() + "; dealt so far " + told());
                outAt = -1;
            }
            boolean done = !boss.isAlive() || boss.isRemoved() || w >= BOSS - 100;
            if (Identity.active(p) != Identity.INDEX && !done) {
                IndexScenes.log("broken out of it at " + w + ": the boss at " + boss.getHealth());
                done = true;
            }
            if (done) {
                bossOver = w;
                int[] o = IndexSlips.tourState(p);
                IndexScenes.log("boss at " + boss.getHealth() + " of " + boss.getMaxHealth() + " after " + (w - 60) + " ticks (human " + humanTicks + ", distorted " + formTicks + "); dealt " + told() + "; took " + took + " human, " + tookForm + " distorted");
                check(slips + " slips in it, distorted " + distortions + " time(s), Grace " + o[1] + ", Karma " + o[2], slips >= 5 && distortions == 1);
                PrescriptTracker.Live l = PrescriptTracker.live(p);
                check("the slips never touched the real ones: Grace " + IndexData.grace(p) + ", Karma " + IndexData.karma(p) + ", the Prescript " + (l.open == null ? "done" : "open at " + l.open.progress),
                        IndexData.karma(p) == karmaWas && IndexData.grace(p) == graceWas + (l.open == null ? 1 : 0));
                boss.discard();
                boss = null;
                return;
            }
            int[] o = IndexSlips.tourState(p);
            if (o[0] >= 0 && last != o[0]) slips++;
            last = o[0];
            if (out) {
                // as somebody would: lock when it's there, fists, the blade when it may
                if (f[2] < 620) Identity.action(p, Identity.A_USE, 1, 0);
                else if (w % 160 == 0) Identity.action(p, Identity.A_USE, 0, 0);
                else if (p.getHealth() < 8) Identity.action(p, Identity.A_MOUNT, 0, 0);
                else Identity.action(p, Identity.A_SKILL, 0, 0);
                return;
            }
            // (a bot can't dodge: it's kept up till it has the Grace, then left to it)
            if (o[1] < 9 && p.getHealth() < 9) {
                IndexScenes.log("held up at " + w + " (would have broken), Grace " + o[1]);
                p.setHealth(p.getMaxHealth());
            }
            if (o[4] < 25 && o[0] >= 0 || o[0] == IndexSlips.WAIT || o[0] == IndexSlips.NOBODY || o[0] == IndexSlips.TURN || o[0] == IndexSlips.BOW && w % 40 < 16 || o[0] == IndexSlips.AIR && w % 30 != 0 && w % 30 != 4) return;
            switch (o[0]) {
                case IndexSlips.WILL -> Identity.action(p, Identity.A_USE, 0, 0);
                case IndexSlips.BRAND, IndexSlips.BLADE -> Identity.action(p, Identity.A_USE, 1, 0);
                case IndexSlips.FAITH -> Identity.action(p, Identity.A_MOUNT, 0, 0);
                default -> Identity.action(p, Identity.A_SKILL, 0, 0);
            }
        });
        if (w % 100 == 0) shot.accept("boss_" + w);
    }

    static String told() {
        StringBuilder b = new StringBuilder();
        DEALT.forEach((k, v) -> b.append(k).append(": ").append((int) v[0]).append(" hits ").append(Math.round(v[1])).append("; "));
        return b.toString();
    }

    // ------------------------------------------------------------------ odd places

    public static final int PLACES = 1040;

    static void fill(ServerLevel l, int x0, int y0, int z0, int x1, int y1, int z1, net.minecraft.world.level.block.state.BlockState s) {
        for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(AT).offset(x0, y0, z0), BlockPos.containing(AT).offset(x1, y1, z1))) l.setBlock(b, s, 2);
    }

    public static void places(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        if (w == 5) IndexScenes.on(server, p -> {
            DistortForm.clearForTour(p);                    // (still in it, from the boss)
            messenger(p);
            MessengerScenes.dummy(p, 3);
        });
        if (w < 30) return;
        // a tunnel one wide and two high
        if (w == 30) {
            DistortTour.ready(server, 6);
            IndexScenes.on(server, p -> {
                fill(p.serverLevel(), -4, 0, -4, 4, 5, 12, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                fill(p.serverLevel(), 0, 0, -3, 0, 1, 11, Blocks.AIR.defaultBlockState());
                p.serverLevel().setBlock(BlockPos.containing(AT).offset(0, 2, 3), Blocks.SEA_LANTERN.defaultBlockState(), 2);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
            });
        }
        if (w < 420) MessengerScenes.mine(mc);
        if (w == 50) IndexScenes.on(server, p -> DistortTour.hit(p, 500));
        if (w > 50 && w < 142 && w % 15 == 0) shot.accept("tunnel_turn_" + (w - 50));
        if (w == 150) {
            shot.accept("tunnel_own");
            IndexScenes.on(server, p -> {
                check("distorted in a tunnel " + Arrays.toString(DistortTour.at(p)) + ", still in it: " + p.position(), DistortTour.at(p)[0] == DistortForm.OUT && p.serverLevel().noCollision(p) && !p.isInWall());
                DistortTour.husk(p, 6);
            });
        }
        if (w == 156 || w == 166 || w == 176) MessengerScenes.act(server, Identity.A_SKILL, 0);
        if (w == 164) shot.accept("tunnel_fist");
        if (w > 200 && w < 220) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (w == 218) shot.accept("tunnel_behind");
        if (w == 222) IndexScenes.on(server, p -> {
            check("fists in it: " + DistortTour.lost(), DistortTour.lost() > 10);
            DistortForm.tourLeft(p, 500);
        });
        if (w == 226) MessengerScenes.act(server, Identity.A_USE, 1);
        if (w > 226 && w < 320 && w % 12 == 0) shot.accept("tunnel_ending_" + (w - 226));
        if (w == 330) IndexScenes.on(server, p -> check("the ending in it: " + DistortTour.lost() + ", out of it whole: " + p.position() + " in a wall " + p.isInWall(),
                DistortTour.lost() > 40 && Identity.active(p) == Identity.INDEX && !p.isInWall()));
        // water, five deep
        if (w == 360) IndexScenes.on(server, p -> {
            fill(p.serverLevel(), -6, 0, -6, 6, 7, 20, Blocks.AIR.defaultBlockState());
            fill(p.serverLevel(), -6, -1, -6, 6, 5, 20, Blocks.GLASS.defaultBlockState());
            fill(p.serverLevel(), -5, 0, -5, 5, 5, 19, Blocks.WATER.defaultBlockState());
            p.teleportTo(p.serverLevel(), AT.x, AT.y + 2.5, AT.z - 3, 0, 0);
            MessengerScenes.dummy(p, 14);
            DistortForm.rested(p);
            IndexSlips.set(p, 9, 0);
            p.setHealth(p.getMaxHealth());
            DistortTour.hit(p, 500);
        });
        if (w == 440) shot.accept("water_turn");
        if (w >= 456 && w < 560) {
            mc.setCameraEntity(mc.player);
            mc.options.hideGui = false;
            mc.options.keyUp.setDown(w < 536);
            mc.options.keySprint.setDown(w < 536);
            mc.player.setYRot(w < 500 ? 0 : 180);
            mc.player.setXRot(0);
            mc.options.setCameraType(w < 480 ? CameraType.THIRD_PERSON_BACK : w < 500 ? CameraType.THIRD_PERSON_FRONT : w < 520 ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
            if (w == 476 || w == 494 || w == 516 || w == 530) {
                shot.accept("water_" + w);
                IndexScenes.log("in water: pose " + mc.player.getPose() + ", swimming " + mc.player.isVisuallySwimming());
            }
        }
        if (w == 562) {
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
            IndexScenes.on(server, p -> {
                check("out and breathing in water " + Arrays.toString(DistortTour.at(p)) + ", air " + p.getAirSupply(), DistortTour.at(p)[0] == DistortForm.OUT);
                DistortForm.clearForTour(p);
                fill(p.serverLevel(), -6, -1, -6, 6, 7, 20, Blocks.AIR.defaultBlockState());
                fill(p.serverLevel(), -6, -1, -6, 6, -1, 20, Blocks.GRASS_BLOCK.defaultBlockState());
                p.teleportTo(p.serverLevel(), AT.x, AT.y, AT.z, 0, 0);
            });
        }
        // logged out in it, and in again
        if (w == 590) IndexScenes.on(server, p -> {
            MessengerScenes.dummy(p, 5);
            ServerPlayer q = join(server, "Second", AT.add(3, 0, 0), 0);
            messenger(q);
            q.getInventory().setItem(20, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
        });
        if (w == 656) IndexScenes.on(server, p -> nine(HERE.get("Second")));
        if (w == 756) IndexScenes.on(server, p -> {
            check("the other's distorted " + Arrays.toString(DistortTour.at(HERE.get("Second"))), DistortTour.at(HERE.get("Second"))[0] == DistortForm.OUT);
            leave(server, "Second");
        });
        if (w == 770) IndexScenes.on(server, p -> {
            ServerPlayer q = join(server, "Second", AT.add(3, 0, 0), 0);
            check("in again: the human Messenger, health " + q.getHealth() + ", " + Arrays.toString(DistortTour.at(q)), Identity.active(q) == Identity.INDEX && DistortTour.at(q)[0] == 0 && q.getHealth() <= 8.5f && DistortTour.at(q)[3] > 5700);
            check("the sword once: " + q.getInventory().countItem(Index.LOCKED_GREATSWORD.get()), q.getInventory().countItem(Index.LOCKED_GREATSWORD.get()) == 1);
            DistortTour.switchable(q);
            Identity.transform(q, -1);
            check("and their things under it: " + q.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND), q.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 7);
            leave(server, "Second");
        });
        // the void
        if (w == 790) IndexScenes.on(server, p -> {
            p.removeAllEffects();
            messenger(p);
            MessengerScenes.dummy(p, 5);
            nine(p);
        });
        if (w == 892) IndexScenes.on(server, p -> {
            check("out before the fall " + Arrays.toString(DistortTour.at(p)), DistortTour.at(p)[0] == DistortForm.OUT);
            p.teleportTo(p.serverLevel(), AT.x, -140, AT.z, 0, 0);
        });
        if (w == 1010) IndexScenes.on(server, p -> {
            check("the void takes them out of it: " + p.position() + " health " + p.getHealth() + " " + Arrays.toString(DistortTour.at(p)), p.getY() > -70 && p.isAlive() && DistortTour.at(p)[0] == 0);
            MessengerScenes.dummy.discard();
        });
    }

    // ------------------------------------------------------------------ the ending on the Siltcurrent

    public static final int SILT = 400;
    static com.slop.projectminecraft.abno.siltcurrent.Siltcurrent silt;
    static Vec3 siltAt;
    static int siltMoved, siltHeld;
    static float hurtBy;

    public static void silt(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        MessengerScenes.mine(mc);
        if (w == 5) IndexScenes.on(server, p -> {
            messenger(p);
            MessengerScenes.dummy(p, 20);
            p.teleportTo(p.serverLevel(), AT.x, AT.y, AT.z, 0, 0);
            p.removeAllEffects();
            nine(p);
        });
        if (w == 90) IndexScenes.on(server, p -> {
            MessengerScenes.dummy.discard();
            silt = com.slop.projectminecraft.registry.ModEntities.SILTCURRENT.get().create(p.level());
            silt.moveTo(AT.x, AT.y, AT.z + 10, 180, 0);
            silt.setHome(BlockPos.containing(silt.position()));
            p.serverLevel().addFreshEntity(silt);
        });
        if (w >= 110 && w < 380) IndexScenes.on(server, p -> {
            // (while it's up and about, and theirs to end)
            if (siltHeld == 0 && DistortTour.at(p)[0] == DistortForm.OUT && w > 200) {
                DistortForm.tourLeft(p, 500);
                Identity.action(p, Identity.A_USE, 1, 0);
            }
            boolean held = com.slop.projectminecraft.apocalypse.Stasis.held(silt);
            if (held) {
                if (siltHeld++ == 0) siltAt = silt.position();
                if (silt.position().distanceTo(siltAt) > 0.01) siltMoved++;
            }
            if (w % 10 == 0 || held && siltHeld < 3) IndexScenes.log(String.format("silt +%d held %b anim %d into %.2f at %.2f %.2f hp %.0f; you %s", w, held, silt.anim(), silt.animTime(0), silt.getX(), silt.getZ(), silt.getHealth(), Arrays.toString(DistortTour.at(p))));
        });
        if (w > 200 && w < 330 && w % 20 == 0) shot.accept("" + w);
        if (w == 385) IndexScenes.on(server, p -> {
            check("the Siltcurrent stood still " + siltHeld + " ticks under the ending, moved in " + siltMoved, siltHeld > 50 && siltMoved == 0);
            silt.discard();
            DistortForm.clearForTour(p);
        });
    }
}
