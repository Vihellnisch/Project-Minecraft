package com.slop.projectminecraft.index;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** The tour's check of how often the Index turns up (the real rolls, one after another), where and when; and of helping one from afar. */
public final class SpawnScenes {
    private SpawnScenes() {}

    public static final int LENGTH = 330;

    private static void clear(ServerPlayer p) {
        p.serverLevel().getEntitiesOfClass(IndexMob.class, p.getBoundingBox().inflate(120)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    /** Rolls till something comes, {@code times} over; the mean number of rolls it took for each kind. */
    private static double[] mean(ServerPlayer p, int times, int most) {
        double[] n = new double[2];
        for (int kind = 0; kind < 2; kind++) for (int i = 0; i < times; i++) {
            clear(p);
            IndexSpawns.clearStatics();
            int r = 0;
            while (r < most && (kind == 0 ? IndexSpawns.WALK_NEXT : IndexSpawns.LONE_NEXT).isEmpty()) {
                IndexSpawns.roll(p.serverLevel());
                r++;
            }
            n[kind] += (double) r / times;
        }
        return n;
    }

    public static void run(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.gamma().set(1.0);
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            p.serverLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(true, p.server);
            p.setData(IndexData.DATA, new net.minecraft.nbt.CompoundTag());
        });
        if (w == 20) IndexScenes.on(server, p -> {
            double[] n = mean(p, 1, 300);
            IndexScenes.check("by day, no village: nobody in 300 rolls", n[0] == 300 && n[1] == 300);
            p.serverLevel().setDayTime(14000);
        });
        if (w == 40) IndexScenes.on(server, p -> {
            double[] n = mean(p, 60, 400);
            IndexScenes.check(String.format("by night: a walk after %.0f s, a lone one after %.0f s, on average", n[0] * 10, n[1] * 10), n[0] > 8 && n[0] < 28 && n[1] > 6 && n[1] < 22);
            clear(p);
            ServerLevel l = p.serverLevel();
            BlockPos b = p.blockPosition().offset(3, 0, 3);
            l.setBlockAndUpdate(b, Blocks.BELL.defaultBlockState());
        });
        if (w == 60) IndexScenes.on(server, p -> {
            ServerLevel l = p.serverLevel();
            l.getPoiManager().take(h -> h.is(PoiTypes.MEETING), (h, b) -> true, p.blockPosition(), 16);
            l.setDayTime(6000);
        });
        if (w == 80) IndexScenes.on(server, p -> {
            boolean village = p.serverLevel().isVillage(p.blockPosition());
            double[] n = mean(p, 60, 400);
            IndexScenes.check(String.format("by day in a village (%s): a walk after %.0f s, a lone one after %.0f s", village, n[0] * 10, n[1] * 10), village && n[0] > 8 && n[0] < 28 && n[1] > 6 && n[1] < 22);
            clear(p);
            IndexSpawns.clearStatics();
            for (int i = 0; i < 400 && IndexSpawns.WALK_NEXT.isEmpty(); i++) IndexSpawns.roll(p.serverLevel());
        });
        if (w == 180) IndexScenes.on(server, p -> {
            var l = p.serverLevel().getEntitiesOfClass(Proxy.class, p.getBoundingBox().inflate(60));
            IndexScenes.check("the walk's still there by day in a village", !l.isEmpty());
            if (!l.isEmpty()) {
                var to = l.get(0).position().subtract(p.position());
                p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90, 4);
            }
        });
        if (w == 190) shot.accept("village");
        if (w == 200) IndexScenes.on(server, p -> {
            clear(p);
            // helped, from a long way off
            Proselyte q = IndexSpawns.lone(p.serverLevel(), p, 8);
            q.mobInteract(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            var live = PrescriptTracker.live(p);
            IndexScenes.check("a lone one asks for help", live.helping != null);
            p.teleportTo(p.getX() + 60, p.getY(), p.getZ());
            live.open.state = Prescript.State.OBEYED;
            Members.settle(p, live);
            IndexScenes.check("helped from 60 blocks off, and there's a blindfold", p.getInventory().countItem(Index.BLINDFOLD.get()) == 1);
        });
        if (w == 205) mc.setScreen(null);
    }

    // ------------------------------------------------------------------ the first slip, and the blindfold under an ID

    public static final int ID = 1010;
    private static int came;

    private static void state(ServerPlayer p, String when) {
        IndexScenes.check(when + ": still a member, never left", IndexData.member(p) && Blindfold.worn(p) && PrescriptTracker.live(p).off == 0);
    }

    public static void id(Minecraft mc, MinecraftServer server, int w, Consumer<String> shot) {
        mc.options.gamma().set(1.0);
        if (w == 0) IndexScenes.on(server, p -> {
            PrescriptTrial.fresh(p);
            p.setData(IndexData.DATA, new net.minecraft.nbt.CompoundTag());
            PrescriptTracker.LIVE.remove(p.getUUID());
            came = -1;
            var t = new net.minecraft.nbt.CompoundTag();
            t.putBoolean("pda", true);
            t.putInt("synced", 31);
            t.putInt("active", -1);
            p.setData(com.slop.projectminecraft.identity.Identity.DATA, t);
            com.slop.projectminecraft.identity.Identity.sync(p);
            p.getInventory().setItem(8, new ItemStack(com.slop.projectminecraft.registry.ModItems.LCB_PDA.get()));
        });
        if (w > 5 && came < 0) IndexScenes.on(server, p -> {
            if (came < 0 && IndexScenes.slips(p, Slip.OPEN) == 1) came = w;
        });
        if (w == 480) IndexScenes.on(server, p -> {
            IndexScenes.check("the first Prescript's in their hands " + came / 20 + " s after the blindfold", came > 0 && came < 470);
            com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.PINKY);
        });
        if (w == 700) IndexScenes.on(server, p -> {
            IndexScenes.check("they're the Pinky's ID, no helmet on", com.slop.projectminecraft.identity.Identity.active(p) == com.slop.projectminecraft.identity.Identity.PINKY && p.getInventory().armor.get(3).isEmpty());
            state(p, "11 s as an ID");
            IndexScenes.check("the slip's on them still", IndexScenes.slips(p, Slip.OPEN) == 1);
            var l = PrescriptTracker.live(p);
            l.open.state = Prescript.State.OBEYED;
            Members.settle(p, l);
            IndexScenes.check("obeyed as the ID: stamped, and Grace", IndexScenes.slips(p, Slip.STAMPED) == 1 && IndexData.grace(p) > 0);
            Members.due(p, l, "hand");
        });
        if (w == 705) IndexScenes.on(server, p -> IndexScenes.check("another comes to the ID", IndexScenes.slips(p, Slip.OPEN) == 1));
        if (w == 710) IndexScenes.on(server, p -> com.slop.projectminecraft.identity.Identity.transform(p, com.slop.projectminecraft.identity.Identity.THUMB));
        if (w == 720) mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        if (w == 740) shot.accept("under");
        if (w == 742) mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        if (w == 915) IndexScenes.on(server, p -> {
            state(p, "10 s as another ID");
            com.slop.projectminecraft.identity.Identity.transform(p, -1);
        });
        if (w == 925) IndexScenes.on(server, p -> {
            state(p, "themselves again");
            IndexScenes.check("the blindfold's back on, and both slips there", p.getItemBySlot(EquipmentSlot.HEAD).is(Index.BLINDFOLD.get()) && IndexScenes.slips(p, Slip.OPEN) == 1 && IndexScenes.slips(p, Slip.STAMPED) == 1);
            // taken off for real, with nothing open and one due: out; and on again, it's not forgotten
            IndexScenes.none(p);
            Members.due(p, PrescriptTracker.live(p), "fish");
            IndexData.edit(p, t -> t.putInt("next", 0));
            PrescriptTracker.live(p).off = Members.OFF - 5;
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        });
        if (w == 940) IndexScenes.on(server, p -> {
            IndexScenes.check("taken off for real: out", !IndexData.member(p));
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Index.BLINDFOLD.get()));
        });
        if (w == 945) IndexScenes.on(server, p -> IndexScenes.check("on again: the next is " + IndexData.data(p).getInt("next") / 20 + " s off", IndexData.member(p) && IndexData.data(p).getInt("next") <= Members.AGAIN));
    }
}
