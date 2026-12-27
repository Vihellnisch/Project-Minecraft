package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.boss.BossFight;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Proxies, sent about somebody. At Karma 80 the one who was told ({@link Karma#proxy}); at 100 all three, less whoever's been
 * beaten already. Once a night, in the Overworld, not on Peaceful, not on top of another boss. Beating the one takes them down to
 * the last level; beating all three clears it. The blindfold off, no more are sent (one that's out finishes); the slate clean
 * (atoned), those who are out go home.
 */
final class HuntDirector {
    private HuntDirector() {}

    /** Ticks from the warning to their coming; and into the night, at the earliest and latest. */
    static final int WARN = 100, FROM = 13400, SPREAD = 2400, DAWN = 22500;

    /** Who's been warned, and how long they have; who's out after whom. */
    static final Map<UUID, Integer> COMING = new HashMap<>();
    static final Map<UUID, List<Proxy>> OUT = new HashMap<>();

    static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        for (ServerPlayer p : level.players()) {
            UUID id = p.getUUID();
            List<Proxy> out = OUT.get(id);
            if (out != null) {
                out.removeIf(Proxy::gone);
                if (out.isEmpty()) OUT.remove(id);
                continue;
            }
            Integer left = COMING.get(id);
            if (left != null) {
                if (Karma.level(p) < 4) COMING.remove(id);
                else if (left > 0) COMING.put(id, left - 1);
                else if (ready(level, p) && send(p, due(p)) > 0) COMING.remove(id);
            } else if (p.tickCount % 20 == 5 && IndexData.member(p) && Blindfold.worn(p) && Karma.level(p) >= 4 && ready(level, p) && tonight(level, p)) {
                warn(p);
            }
        }
    }

    private static boolean ready(ServerLevel level, ServerPlayer p) {
        return level.getDifficulty() != Difficulty.PEACEFUL && p.isAlive() && !p.isCreative() && !p.isSpectator() && !BossFight.in(p);
    }

    /** Whether it's the hour, and they've not been out tonight. */
    private static boolean tonight(ServerLevel level, ServerPlayer p) {
        long day = level.getDayTime() / 24000, hour = level.getDayTime() % 24000;
        int at = FROM + Math.floorMod(p.getUUID().hashCode() * 31 + (int) day * 977, SPREAD);
        return hour >= at && hour < DAWN && IndexData.data(p).getLong("hunted") != day + 1;
    }

    static void warn(ServerPlayer p) {
        IndexData.edit(p, t -> t.putLong("hunted", p.serverLevel().getDayTime() / 24000 + 1));
        COMING.put(p.getUUID(), WARN);
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.hunt" + (Karma.level(p) >= 5 ? "_all" : "")).withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        Members.sound(p, ModSounds.INDEX_BELL.get(), 1f, 1f);
    }

    /** Which of the three (a bit each) are to come for them. */
    static int due(ServerPlayer p) {
        if (Karma.level(p) >= 5) return 7 & ~IndexData.data(p).getInt("beaten");
        String one = Karma.proxy(p);
        for (int i = 0; i < Karma.PROXIES.length; i++) if (Karma.PROXIES[i].equals(one)) return 1 << i;
        return 1;
    }

    /** Those of {@code which}, a dozen steps off, side by side. How many came. */
    static int send(ServerPlayer p, int which) {
        List<Proxy> out = new ArrayList<>();
        Vec3 mid = Members.spot(p, 12);
        if (mid == null) mid = Members.spot(p, 6);
        if (mid == null) return 0;
        Vec3 on = Proxy.flat(p.position().subtract(mid)), side = new Vec3(-on.z, 0, on.x);
        int n = Integer.bitCount(which), j = 0;
        for (int i = 0; i < 3; i++) {
            if ((which >> i & 1) == 0) continue;
            Proxy x = (switch (i) {
                case 0 -> Index.ESTHER;
                case 1 -> Index.HUBERT;
                default -> Index.GLORIA;
            }).get().create(p.level());
            if (x == null) continue;
            Vec3 at = mid.add(side.scale((j++ - (n - 1) / 2.0) * 2.6));
            x.moveTo(at.x, at.y, at.z, 0, 0);
            if (!p.level().noCollision(x)) x.moveTo(mid.x, mid.y, mid.z, 0, 0);
            x.hunt(p);
            p.level().addFreshEntity(x);
            x.ink();
            out.add(x);
        }
        if (out.isEmpty()) return 0;
        OUT.put(p.getUUID(), out);
        Proxy.log(out.stream().map(x -> x.who).toList() + " come for " + p.getName().getString() + " (Karma " + IndexData.karma(p) + ")");
        return out.size();
    }

    /** One of them's been beaten: if they'd been sent about somebody, that's to their credit, whoever struck last. */
    static void beaten(Proxy x) {
        if (x.prey == null || !(x.level() instanceof ServerLevel sl) || !(sl.getServer().getPlayerList().getPlayer(x.prey) instanceof ServerPlayer p)) return;
        int bit = 1 << List.of(Proxy.WHO).indexOf(x.who);
        Proxy.log("Proxy " + x.who + " beaten by " + p.getName().getString());
        IndexAdvancements.grant(p, "proxy");
        if (Karma.level(p) >= 5) {
            int all = IndexData.data(p).getInt("beaten") | bit;
            IndexData.edit(p, t -> t.putInt("beaten", all));
            if (all != 7) {
                p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.hunt_left", 3 - Integer.bitCount(all)).withStyle(ChatFormatting.DARK_AQUA));
                return;
            }
            IndexAdvancements.grant(p, "three");
            Karma.set(p, 0);
            p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.hunt_over").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
        } else if (Karma.level(p) == 4) {
            Karma.set(p, Karma.AT[2]);
            p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.hunt_one").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
        }
        IndexData.edit(p, t -> t.remove("proxy"));                                              // (the next word goes to another)
    }

    /** Their name's clear: whoever's out after them goes home, and nobody's counted as beaten any more. */
    static void callOff(ServerPlayer p) {
        COMING.remove(p.getUUID());
        IndexData.edit(p, t -> {
            t.remove("beaten");
            t.remove("proxy");
        });
        List<Proxy> out = OUT.remove(p.getUUID());
        if (out == null) return;
        for (Proxy x : out) if (!x.gone()) {
            x.say("off", 1);
            x.leave();
        }
    }

    /** They've fallen: that's what the Proxies came for. (Nobody's waited for where they wake.) */
    static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        for (Proxy x : p.serverLevel().getEntitiesOfClass(Proxy.class, p.getBoundingBox().inflate(80))) x.fell(p);
    }

    static void clearStatics() {
        COMING.clear();
        OUT.clear();
    }
}
