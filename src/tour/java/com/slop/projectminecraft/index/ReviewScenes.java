package com.slop.projectminecraft.index;

import com.slop.projectminecraft.identity.CarveScene;
import com.slop.projectminecraft.identity.Identity;
import com.slop.projectminecraft.identity.RingBurst;
import com.slop.projectminecraft.identity.ThumbFlurry;
import com.slop.projectminecraft.middle.Grudge;
import com.slop.projectminecraft.middle.Ricardo;
import com.slop.projectminecraft.pinky.Adept;
import com.slop.projectminecraft.pinky.JiaQiu;
import com.slop.projectminecraft.pinky.MaoHare;
import com.slop.projectminecraft.pinky.Pinky;
import com.slop.projectminecraft.pinky.Zilu;
import com.slop.projectminecraft.registry.ModEntities;
import com.slop.projectminecraft.registry.ModItems;
import com.slop.projectminecraft.thumb.LeiHeng;
import com.slop.projectminecraft.thumb.Respect;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the whole-update review found, each tried once (index_review), and whether a real server puts up with the three scripted cutscenes' moves. */
public final class ReviewScenes {
    private ReviewScenes() {}

    public static final int LEN = 415;
    static final Vec3 AT = MessengerScenes.AT;

    static void check(String what, boolean ok) {
        IndexScenes.check(what, ok);
    }

    static Object get(Object o, Class<?> c, String name) {
        try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name, e);
        }
    }

    static void set(Object o, Class<?> c, String name, Object v) {
        try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            f.set(o, v);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name, e);
        }
    }

    static Object call(Object o, Class<?> c, String name, Object... a) {
        for (Method m : c.getDeclaredMethods()) if (m.getName().equals(name) && m.getParameterCount() == a.length) {
            try {
                m.setAccessible(true);
                return m.invoke(o, a);
            } catch (IllegalArgumentException e) {
                continue;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(name, e);
            }
        }
        throw new IllegalStateException("no " + name);
    }

    @SuppressWarnings("unchecked")
    static Map<UUID, Float> dealt(Object boss) {
        return (Map<UUID, Float>) get(boss, boss.getClass(), "dealt");
    }

    static int lying(ServerLevel sl, Item i) {
        int n = 0;
        for (ItemEntity e : sl.getEntitiesOfClass(ItemEntity.class, new AABB(AT, AT).inflate(60), e -> e.getItem().is(i))) n += e.getItem().getCount();
        return n;
    }

    static int had(ServerLevel sl, ServerPlayer p, Item i) {
        return lying(sl, i) + p.getInventory().countItem(i);
    }

    static void sweep(ServerLevel sl) {
        for (Entity e : sl.getEntitiesOfClass(Entity.class, new AABB(AT, AT).inflate(60), e -> !(e instanceof ServerPlayer))) e.discard();
    }

    static <T extends Entity> T put(ServerLevel sl, T e, double dx, double dz) {
        e.moveTo(AT.x + dx, AT.y, AT.z + dz, 180, 0);
        sl.addFreshEntity(e);
        return e;
    }

    /** Saved and loaded again, as a chunk would. */
    @SuppressWarnings("unchecked")
    static <T extends Entity> T again(ServerLevel sl, T e) {
        CompoundTag t = new CompoundTag();
        e.saveAsPassenger(t);
        e.discard();
        T n = (T) net.minecraft.world.entity.EntityType.loadEntityRecursive(t, sl, x -> x);
        n.setUUID(UUID.randomUUID());
        sl.addFreshEntity(n);
        return n;
    }

    static Ricardo ric;
    static LeiHeng lei;
    static JiaQiu qiu;
    static int before;

    // ---- the scripts, sent to the server the way a client would

    static Function<Double, Vec3> path;
    static int real, moved, wrong;
    static float air, mostAir;

    static void script(ServerPlayer q, String name, int length, Function<Double, Vec3> at, int k) {
        if (k == 0) {
            path = at;
            real = length;
            moved = wrong = 0;
            air = mostAir = 0;
        }
        if (k > real) return;
        Class<?> c = net.minecraft.server.network.ServerGamePacketListenerImpl.class;
        // (a client answers being put back at once)
        if (get(q.connection, c, "awaitingPositionFromClient") != null) {
            if (k > 0) wrong++;
            q.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket((int) get(q.connection, c, "awaitingTeleport")));
        }
        q.connection.resetPosition();
        Vec3 to = path.apply((double) k);
        q.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(to.x, to.y, to.z, 0, 0, false));
        moved++;
        air = (boolean) get(q.connection, c, "clientIsFloating") ? air + 1 : 0;
        mostAir = Math.max(mostAir, air);
        if (k == real) check(name + ": " + moved + " moves, put back " + wrong + " times, " + mostAir + " ticks floating at most (kicked at 80), " + String.format("%.2f", q.position().distanceTo(to)) + " off at the end",
                wrong == 0 && mostAir < 80 && q.position().distanceTo(to) < 0.1);
    }

    public static void review(Minecraft mc, MinecraftServer server, int w) {
        MessengerScenes.mine(mc);
        if (w == 5) IndexScenes.on(server, p -> {
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            TogetherScenes.messenger(p);
            ServerPlayer q = TogetherScenes.join(server, "Second", AT.add(4, 0, 0), 180);
            q.getInventory().add(new ItemStack(ModItems.LCB_PDA.get()));
        });
        if (w == 10) IndexScenes.on(server, p -> {
            ServerPlayer q = TogetherScenes.HERE.get("Second");
            // 1: the card Faust prints
            call(null, Identity.class, "printCard", p, Identity.THUMB);
            Item card = Identity.kind(Identity.THUMB).card().get();
            ItemStack s = ItemStack.EMPTY;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(card)) s = p.getInventory().getItem(i);
            check("a printed card is there", !s.isEmpty());
            check("somebody else can't sync it", !Identity.syncCard(q, s, Identity.THUMB) && s.getCount() == 1);
            check("a boss's card is anybody's", Identity.syncCard(q, new ItemStack(card), Identity.THUMB));
            check("whoever it was printed for can", Identity.syncCard(p, s, Identity.THUMB));
            // 2: the weapon in a chest, shut at once
            BlockPos at = BlockPos.containing(AT).offset(-3, 0, 0);
            p.serverLevel().setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) p.serverLevel().getBlockEntity(at);
            p.openMenu(chest);
            check("a chest is open", p.containerMenu instanceof ChestMenu);
            int slot = -1;
            for (int i = 0; i < p.containerMenu.slots.size(); i++) if (Identity.bound(p.containerMenu.slots.get(i).getItem())) slot = i;
            p.containerMenu.quickMoveStack(p, slot);
            boolean in = false;
            for (int i = 0; i < 27; i++) in |= Identity.bound(chest.getItem(i));
            p.closeContainer();
            boolean left = false;
            for (int i = 0; i < 27; i++) left |= Identity.bound(chest.getItem(i));
            check("the weapon went in (" + in + "), and isn't in it once it's shut", in && !left);
            p.serverLevel().removeBlock(at, false);
            check("no bundle, no shulker box", !new ItemStack(Identity.kind(Identity.INDEX).weapon().get()).canFitInsideContainerItems());
            // 10: what a Collector takes
            Proselyte c = Index.PROSELYTE.get().create(p.level());
            put(p.serverLevel(), c, 0, 6);
            set(c, Proselyte.class, "debtor", q.getUUID());
            q.getInventory().clearContent();
            q.getInventory().add(new ItemStack(ModItems.LCB_PDA.get()));
            q.getInventory().add(new ItemStack(Identity.kind(Identity.THUMB).weapon().get()));
            call(c, Proselyte.class, "take", q);
            check("a Collector leaves the PDA and the bound weapon", c.taken.isEmpty());
            q.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND));
            call(c, Proselyte.class, "take", q);
            check("and takes a diamond", c.taken.size() == 1);
            Proselyte.leaving(q);
            check("which goes with them when they log out", c.taken.isEmpty() && IndexData.data(q).getList("taken", Tag.TAG_COMPOUND).size() == 1);
            c.discard();
            // 13: what's only there for a move
            JiaQiu j = put(p.serverLevel(), Pinky.JIA_QIU.get().create(p.level()), 0, 10);
            check("a called hare isn't saved, a wild one is", !MaoHare.serve(p.serverLevel(), AT.add(0, 0, 9), j, p, 60, false).shouldBeSaved() && Pinky.MAO_HARE.get().create(p.level()).shouldBeSaved());
            check("Zilu is saved when she's there to stay", !Zilu.join(p.serverLevel(), j, p, 110, true).shouldBeSaved() && Zilu.join(p.serverLevel(), j, p, -1, false).shouldBeSaved());
            // 4: whoever helped can still earn his staff
            set(j, JiaQiu.class, "fighting", true);
            dealt(j).put(q.getUUID(), 200f);
            dealt(j).put(p.getUUID(), 100f);
            call(j, JiaQiu.class, "rewards", p.serverLevel());
            int one = lying(p.serverLevel(), Pinky.TIANGANG_STAFF.get());
            dealt(j).clear();
            dealt(j).put(p.getUUID(), 100f);
            call(j, JiaQiu.class, "rewards", p.serverLevel());
            int two = had(p.serverLevel(), p, Pinky.TIANGANG_STAFF.get());
            call(j, JiaQiu.class, "rewards", p.serverLevel());
            check("the staff: the winner's (" + one + "), then the helper's when they win (" + two + "), then no more", one == 1 && two == 2 && had(p.serverLevel(), p, Pinky.TIANGANG_STAFF.get()) == 2);
            sweep(p.serverLevel());
            // 16: a bed far away
            p.setRespawnPosition(Level.OVERWORLD, new BlockPos(100000, 64, 100000), 0, true, false);
            Grudge.sprayTag(p);
            check("a bed far off isn't loaded for a tag", !p.serverLevel().hasChunk(100000 >> 4, 100000 >> 4));
            p.setRespawnPosition(Level.OVERWORLD, null, 0, false, false);
            // 25: gone in the middle of the scene
            Loom.Room r = new Loom.Room(900);
            r.part = Loom.Part.SCENE;
            r.t = Loom.S_FLASH + 1;
            call(null, Loom.class, "scene", p.serverLevel(), r, null);
            check("Yan gone mid-scene: it's over, not stuck (" + r.part + ")", r.part == Loom.Part.OVER);
        });
        // 20: the badge under another Identity
        if (w == 14) IndexScenes.on(server, p -> {
            DistortReset.ready(p);
            Identity.transform(p, -1);
            p.getInventory().add(new ItemStack(ModItems.THUMB_BADGE_3.get()));
            int was = Respect.rank(p);
            DistortReset.ready(p);
            Identity.transform(p, Identity.INDEX);
            check("a badge counts under the Index (" + was + ", " + Respect.rank(p) + ")", was == 3 && Respect.rank(p) == 3 && Identity.active(p) == Identity.INDEX);
        });
        // 14: no room for Jia Qiu, then some
        if (w == 18) IndexScenes.on(server, p -> {
            BlockPos b = BlockPos.containing(AT);
            for (BlockPos x : BlockPos.betweenClosed(b.offset(-2, 0, -2), b.offset(2, 3, 9))) p.serverLevel().setBlockAndUpdate(x, Blocks.STONE.defaultBlockState());
            for (BlockPos x : BlockPos.betweenClosed(b, b.offset(0, 1, 1))) p.serverLevel().setBlockAndUpdate(x, Blocks.AIR.defaultBlockState());
            p.teleportTo(p.serverLevel(), AT.x, AT.y, AT.z, 0, 0);
            check("nowhere to stand: he doesn't come", Pinky.call(p.serverLevel(), p) == null);
            for (BlockPos x : BlockPos.betweenClosed(b, b.offset(0, 2, 7))) p.serverLevel().setBlockAndUpdate(x, Blocks.AIR.defaultBlockState());
            JiaQiu q = Pinky.call(p.serverLevel(), p);
            check("a tunnel: he's in it, " + (q == null ? "nowhere" : q.position()), q != null && p.serverLevel().noCollision(q));
            for (BlockPos x : BlockPos.betweenClosed(b.offset(-2, 0, -2), b.offset(2, 3, 9))) p.serverLevel().setBlockAndUpdate(x, Blocks.AIR.defaultBlockState());
            sweep(p.serverLevel());
            q = Pinky.call(p.serverLevel(), p);
            check("in the open: a dozen blocks ahead, " + (q == null ? "nowhere" : q.distanceTo(p)), q != null && Math.abs(q.distanceTo(p) - 12) < 0.5);
            sweep(p.serverLevel());
            // 8: lava where the scene would end
            ThumbFlurry fl = (ThumbFlurry) make(ThumbFlurry.class, p, AT.add(0, 0, 6));
            Vec3 end = fl.player(ThumbFlurry.END);
            check("room to land", (boolean) call(fl, ThumbFlurry.class, "clear", p, end));
            BlockPos l = BlockPos.containing(end);
            for (BlockPos x : BlockPos.betweenClosed(l.offset(-2, -1, -2), l.offset(2, -1, 2))) p.serverLevel().setBlockAndUpdate(x, Blocks.LAVA.defaultBlockState());
            check("not in lava", !(boolean) call(fl, ThumbFlurry.class, "clear", p, end));
            check("the Carve scene keeps out of it, at this size", CarveScene.room(p, AT, AT.add(0, 0, 6), AT.add(2, 0, 0), Adept.MAO, 0, 6) == null || !lavaOn(p, l));
            for (BlockPos x : BlockPos.betweenClosed(l.offset(-3, -1, -3), l.offset(3, 0, 3))) p.serverLevel().setBlockAndUpdate(x, x.getY() < l.getY() ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
        });
        // 3: Ricardo saved on his knees, before and after what he leaves
        if (w == 40) IndexScenes.on(server, p -> {
            ric = put(p.serverLevel(), ModEntities.RICARDO.get().create(p.level()), 0, 5);
            set(ric, Ricardo.class, "entrance", -1);
            set(ric, Ricardo.class, "hunting", p.getUUID());
            dealt(ric).put(p.getUUID(), 100f);
            before = had(p.serverLevel(), p, ModItems.MIDDLE_THREAD.get());
            call(ric, Ricardo.class, "startYield", p.serverLevel(), p);
        });
        if (w == 45) IndexScenes.on(server, p -> ric = again(p.serverLevel(), ric));
        if (w == 65) IndexScenes.on(server, p -> {
            int n = had(p.serverLevel(), p, ModItems.MIDDLE_THREAD.get()) - before;
            check("saved before he's left anything: he leaves it after (" + n + " Thread)", n == 3);
            ric = again(p.serverLevel(), ric);
            check("still on his knees, can't be hit", !ric.hurt(p.damageSources().playerAttack(p), 50));
        });
        if (w == 100) IndexScenes.on(server, p -> {
            int n = had(p.serverLevel(), p, ModItems.MIDDLE_THREAD.get()) - before;
            check("saved after: nothing twice (" + n + ")", n == 3);
        });
        if (w == 240) IndexScenes.on(server, p -> {
            check("and he's gone", ric.isRemoved());
            sweep(p.serverLevel());
            // 11: Jia Qiu saved a moment into his yield
            qiu = put(p.serverLevel(), Pinky.JIA_QIU.get().create(p.level()), 0, 6);
            dealt(qiu).put(p.getUUID(), 100f);
            before = had(p.serverLevel(), p, Pinky.PINKY_THREAD.get());
            call(qiu, JiaQiu.class, "startYield", p.serverLevel());
        });
        if (w == 255) IndexScenes.on(server, p -> qiu = again(p.serverLevel(), qiu));
        if (w == 305) IndexScenes.on(server, p -> {
            int n = had(p.serverLevel(), p, Pinky.PINKY_THREAD.get()) - before;
            check("Jia Qiu saved mid-yield still leaves it (" + n + " Thread)", n == 3);
            qiu = again(p.serverLevel(), qiu);
        });
        if (w == 330) IndexScenes.on(server, p -> {
            int n = had(p.serverLevel(), p, Pinky.PINKY_THREAD.get()) - before;
            check("once (" + n + "), and he's gone", n == 3 && qiu.isRemoved());
            sweep(p.serverLevel());
            // 12: the one he came for falls, another's still at him
            ServerPlayer q = TogetherScenes.HERE.get("Second");
            q.setHealth(0);
            ric = put(p.serverLevel(), ModEntities.RICARDO.get().create(p.level()), 0, 8);
            lei = put(p.serverLevel(), ModEntities.LEI_HENG.get().create(p.level()), 3, 8);
            for (Object o : new Object[]{ric, lei}) {
                set(o, o.getClass(), "hunting", q.getUUID());
                Entity next = (Entity) call(o, o.getClass(), "pick", p.serverLevel());
                check(o.getClass().getSimpleName() + ", nobody else at him: he goes (" + get(o, o.getClass(), "act") + ")", next == null && get(o, o.getClass(), "act").toString().equals("LEAVE"));
            }
            sweep(p.serverLevel());
            ric = put(p.serverLevel(), ModEntities.RICARDO.get().create(p.level()), 0, 8);
            lei = put(p.serverLevel(), ModEntities.LEI_HENG.get().create(p.level()), 3, 8);
            for (Object o : new Object[]{ric, lei}) {
                set(o, o.getClass(), "hunting", q.getUUID());
                dealt(o).put(p.getUUID(), 50f);
                Entity next = (Entity) call(o, o.getClass(), "pick", p.serverLevel());
                check(o.getClass().getSimpleName() + " goes on with whoever's left (" + get(o, o.getClass(), "act") + ")", next == p && !get(o, o.getClass(), "act").toString().equals("LEAVE"));
            }
            lei = again(p.serverLevel(), lei);
            check("Lei Heng remembers who hurt him through a save", dealt(lei).getOrDefault(p.getUUID(), 0f) == 50f);
            p.setInvulnerable(true);
        });
        // 26: both of them by you
        if (w == 400) {
            Object a = get(null, com.slop.projectminecraft.client.middle.MiddleMusic.class, "loop"), b = get(null, com.slop.projectminecraft.client.thumb.ThumbMusic.class, "loop");
            boolean fa = (boolean) get(null, com.slop.projectminecraft.client.middle.MiddleMusic.class, "fighting"), fb = (boolean) get(null, com.slop.projectminecraft.client.thumb.ThumbMusic.class, "fighting");
            check("two bosses (" + fa + ", " + fb + "), one theme: " + (a != null) + " " + (b != null) + ", music at " + mc.options.getSoundSourceVolume(net.minecraft.sounds.SoundSource.MUSIC), a == null || b == null);
        }
        if (w == 405) IndexScenes.on(server, p -> {
            sweep(p.serverLevel());
            p.setInvulnerable(false);
            TogetherScenes.leave(server, "Second");
        });
    }

    public static final int LEN2 = 430;
    static boolean camera;
    static com.slop.projectminecraft.thumb.ThumbSoldato sol;

    static Class<?> kit(String n) {
        try {
            return Class.forName("com.slop.projectminecraft." + n);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The guard up, then hit so; whether it's answered. */
    static boolean answered(ServerPlayer p, LivingEntity by, float amount) {
        Object st = call(null, kit("identity.ThumbKit"), "state", p);
        Class<?> c = kit("identity.ThumbKit$State");
        set(st, c, "skill", get(null, kit("identity.ThumbKit"), "S_GUARD"));
        set(st, c, "countered", false);
        p.invulnerableTime = 0;
        call(null, kit("identity.ThumbKit"), "onIncoming", new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p,
                new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().mobAttack(by), amount)));
        boolean yes = (boolean) get(st, c, "countered");
        set(st, c, "skill", (byte) -1);
        return yes;
    }

    public static void rest(Minecraft mc, MinecraftServer server, int w) {
        if (w == 5) IndexScenes.on(server, p -> {
            p.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            TogetherScenes.messenger(p);
            p.setInvulnerable(true);
        });
        if (w == 10) IndexScenes.on(server, p -> {
            ServerLevel sl = p.serverLevel();
            // 2: a decorated pot
            BlockPos at = BlockPos.containing(AT).offset(2, 0, 0);
            sl.setBlockAndUpdate(at, Blocks.DECORATED_POT.defaultBlockState());
            var pot = (net.minecraft.world.level.block.entity.DecoratedPotBlockEntity) sl.getBlockEntity(at);
            var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false);
            ItemStack blade = new ItemStack(Identity.kind(Identity.INDEX).weapon().get()), gem = new ItemStack(net.minecraft.world.item.Items.DIAMOND);
            ItemStack held = p.getMainHandItem();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, blade);
            p.gameMode.useItemOn(p, sl, blade, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            boolean none = pot.getTheItem().isEmpty();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, gem);
            p.gameMode.useItemOn(p, sl, gem, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            check("a pot takes a diamond, not the weapon", none && pot.getTheItem().is(net.minecraft.world.item.Items.DIAMOND));
            sl.removeBlock(at, false);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
            // 24: a wall where they'd be put, then a step
            YanDistorted y = put(sl, Index.YAN_DISTORTED.get().create(p.level()), 0, 0);
            set(y, YanDistorted.class, "home", y.position());
            Vec3 free = (Vec3) call(y, YanDistorted.class, "room", p, y.position().add(6, 0, 0));
            for (BlockPos x : BlockPos.betweenClosed(BlockPos.containing(AT).offset(5, 0, -2), BlockPos.containing(AT).offset(8, 5, 2))) sl.setBlockAndUpdate(x, Blocks.STONE.defaultBlockState());
            Vec3 wall = (Vec3) call(y, YanDistorted.class, "room", p, y.position().add(6, 0, 0));
            for (BlockPos x : BlockPos.betweenClosed(BlockPos.containing(AT).offset(5, 0, -2), BlockPos.containing(AT).offset(8, 5, 2))) sl.setBlockAndUpdate(x, Blocks.AIR.defaultBlockState());
            sl.setBlockAndUpdate(BlockPos.containing(AT).offset(6, 0, 0), Blocks.STONE.defaultBlockState());
            Vec3 step = (Vec3) call(y, YanDistorted.class, "room", p, y.position().add(6, 0, 0));
            sl.removeBlock(BlockPos.containing(AT).offset(6, 0, 0), false);
            check("stood in the open " + free.subtract(y.position()) + ", before a wall " + wall.subtract(y.position()) + ", up on a step " + step.subtract(y.position()),
                    free.distanceTo(y.position().add(6, 0, 0)) < 0.01 && wall.x - y.getX() < 4.8 && wall.x - y.getX() > 3 && step.y - y.getY() >= 1);
            sweep(sl);
            // 15: a blast whose blocks start far from the home that's near it
            ServerPlayer q = TogetherScenes.join(server, "Owner", AT.add(30, 0, 0), 0);
            q.setRespawnPosition(Level.OVERWORLD, BlockPos.containing(AT), 0, true, false);
            q.getInventory().add(new ItemStack(ModItems.BOOK_OF_VENGEANCE.get()));
            Entity cow = put(sl, net.minecraft.world.entity.EntityType.ZOMBIE.create(sl), 3, 3);
            int home = (int) (double) (((Number) get(null, kit("middle.MiddlePowers"), "HOME")).doubleValue());
            for (int[] d : new int[][]{{home - 2, 1}, {home + 20, 0}}) {
                String was = q.saveWithoutId(new CompoundTag()).toString();
                Vec3 c = AT.add(d[0], 0, 0);
                var ex = new net.minecraft.world.level.Explosion(sl, cow, c.x, c.y, c.z, 4, false, net.minecraft.world.level.Explosion.BlockInteraction.KEEP);
                // (its first block's on the far side)
                ex.getToBlow().add(BlockPos.containing(c.add(4, 0, 0)));
                net.neoforged.neoforge.event.EventHooks.onExplosionDetonate(sl, ex, new java.util.ArrayList<>(), 8);
                boolean wrote = !was.equals(q.saveWithoutId(new CompoundTag()).toString());
                check("a blast " + d[0] + " from a home (it counts within " + home + "): written down " + wrote, wrote == (d[1] == 1));
            }
            TogetherScenes.leave(server, "Owner");
            sweep(sl);
            // 20: his own Soldati, 19: what the guard answers
            ReviewScenes.DistortReset.ready(p);
            Identity.transform(p, -1);
            p.getInventory().add(new ItemStack(ModItems.THUMB_BADGE_3.get()));
            sol = put(sl, ModEntities.THUMB_SOLDATO.get().create(sl), 0, 3);
            sol.setNoAi(true);
            Class<?> hunt = kit("identity.WildHuntKit");
            boolean calm = (boolean) call(null, hunt, "foe", p, sol);
            sol.setTarget(p);
            boolean cross = (boolean) call(null, hunt, "foe", p, sol);
            check("a Soldato of theirs is let be, unless he's after them (" + calm + ", " + cross + ")", !calm && cross);
            ReviewScenes.DistortReset.ready(p);
            Identity.syncCard(p, new ItemStack(Identity.kind(Identity.THUMB).card().get()), Identity.THUMB);
            Identity.transform(p, Identity.THUMB);
            check("they're the Thumb's", Identity.active(p) == Identity.THUMB);
            LivingEntity near = put(sl, net.minecraft.world.entity.EntityType.ZOMBIE.create(sl), 0, 2), far = put(sl, net.minecraft.world.entity.EntityType.ZOMBIE.create(sl), 0, 30);
            check("the guard answers a blow, not a snowball, nor one from 30 blocks off", answered(p, near, 4) && !answered(p, near, 0) && !answered(p, far, 4));
            near.setHealth(0);
            check("nor the dead", !answered(p, near, 4));
            sweep(sl);
        });
        // 7: through a portal in the middle of a scene
        if (w == 40) com.slop.projectminecraft.client.identity.ThumbFlurryClient.start(mc.player.getId(), mc.player.position(), mc.player.position().add(0, 0, 6));
        if (w == 46) camera = com.slop.projectminecraft.client.CinematicCamera.active();
        if (w == 47) IndexScenes.on(server, p -> p.teleportTo(server.getLevel(Level.NETHER), 0.5, 200, 0.5, 0, 0));
        if (w == 130) {
            check("the scene had the camera (" + camera + "), and in the Nether (" + (mc.level.dimension() == Level.NETHER) + ") it's given back", camera && mc.level.dimension() == Level.NETHER && !com.slop.projectminecraft.client.CinematicCamera.active());
            // 23: the ending, and a portal
            IndexScenes.on(server, p -> {
                ReviewScenes.DistortReset.ready(p);
                Identity.transform(p, Identity.INDEX);
                com.slop.projectminecraft.identity.DistortForm.begin(p);
                Map<?, ?> on = (Map<?, ?>) get(null, com.slop.projectminecraft.identity.DistortForm.class, "ON");
                Object f = on.get(p.getUUID());
                set(f, f.getClass(), "phase", get(null, com.slop.projectminecraft.identity.DistortForm.class, "ENDING"));
                p.teleportTo(server.overworld(), AT.x, AT.y, AT.z, 0, 0);
                check("the ending doesn't follow them through a portal", !on.containsKey(p.getUUID()));
            });
        }
        // 6: does a server put up with it? (single player lets everybody fly: not here)
        if (w == 230) IndexScenes.on(server, p -> {
            server.setFlightAllowed(false);
            TogetherScenes.join(server, "Mover", AT, 0);
        });
        if (w == 250) IndexScenes.on(server, p -> {
            ServerPlayer q = TogetherScenes.HERE.get("Mover");
            Class<?> c = net.minecraft.server.network.ServerGamePacketListenerImpl.class;
            script(q, "", 9999, t -> AT.add(0, 6, t < 2 ? 0 : 25), 0);
            script(q, "", 9999, null, 1);
            check("(caught hanging in the air)", (boolean) get(q.connection, c, "clientIsFloating"));
            script(q, "", 9999, null, 2);
            check("(caught jumping 25 blocks)", get(q.connection, c, "awaitingPositionFromClient") != null);
        });
        if (w >= 260 && w < LEN2 - 10) IndexScenes.on(server, p -> {
            ServerPlayer q = TogetherScenes.HERE.get("Mover");
            Vec3 v = AT.add(0, 0, 6);
            for (int k = (w - 260) * 4; k < (w - 260) * 4 + 4; k++) {      // (four ticks of it in one)
                int a = ThumbFlurry.REAL_TOTAL + 5, b = a + RingBurst.REAL_TOTAL + 5;
                if (k == 0 || k == a || k == b) q.teleportTo(p.serverLevel(), AT.x, AT.y, AT.z, 0, 0);
                if (k < a) script(q, "the Flurry", ThumbFlurry.REAL_TOTAL, t -> new ThumbFlurry(AT, v).player(ThumbFlurry.scriptTime(t)), k);
                else if (k < b) script(q, "Burst Forth", RingBurst.REAL_TOTAL, t -> new RingBurst(AT, v).player(RingBurst.scriptTime(t)), k - a);
                else {
                    CarveScene c = new CarveScene(p.serverLevel(), AT, v, AT.add(2, 0, 0), Adept.MAO, 1, 0, 6);
                    Object s = get(c, CarveScene.class, "script");
                    script(q, "the Carve", (int) call(s, s.getClass(), "real"), t -> c.lord((double) call(s, s.getClass(), "time", t)), k - b);
                }
            }
        });
        if (w == LEN2 - 5) IndexScenes.on(server, p -> {
            TogetherScenes.leave(server, "Mover");
            server.setFlightAllowed(true);
            p.setInvulnerable(false);
        });
    }

    static boolean lavaOn(ServerPlayer p, BlockPos l) {
        CarveScene c = CarveScene.room(p, AT, AT.add(0, 0, 6), AT.add(2, 0, 0), Adept.MAO, 0, 6);
        Object s = get(c, CarveScene.class, "script");
        for (int t = 9; t <= (int) get(s, s.getClass(), "end"); t++) if (p.level().getFluidState(BlockPos.containing(c.lord(t))).is(net.minecraft.tags.FluidTags.LAVA)) return true;
        return false;
    }

    static Object make(Class<?> c, ServerPlayer p, Vec3 v0) {
        ThumbFlurry f = new ThumbFlurry(AT, v0);
        set(f, ThumbFlurry.class, "level", p.serverLevel());
        return f;
    }

    /** (No wait before the next change of Identity.) */
    static final class DistortReset {
        static void ready(ServerPlayer p) {
            var t = p.getData(Identity.DATA).copy();
            t.putLong("switched", -100000);
            p.setData(Identity.DATA, t);
        }
    }
}
