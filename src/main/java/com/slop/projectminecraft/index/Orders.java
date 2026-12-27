package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.ProjectMinecraft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** The Prescripts Yan writes in the middle of it: one line, a few seconds, everybody at once. Obeyed, it heals a little; failed, Erosion. */
final class Orders {
    /** The first four are broken by doing something; the rest are kept by it. (client/index/OrderHud has the words: order.0 and up.) */
    static final int NO_LOOK = 0, NO_STRIKE = 1, MOVE = 2, STILL = 3, INK = 4, BOW = 5, LEAP = 6, LOOK = 7, TURN = 8, STRIKE = 9, MANY = 10;
    static final int[] TICKS = {110, 90, 100, 60, 120, 80, 100, 90, 90, 140};
    /** Ticks at the start that don't count against them: it has to be read. */
    static final int READ = 34;
    static final double INK_R = 2.3;

    private static final class One {
        int count;
        float turned, yaw;
        @Nullable Vec3 at;
        boolean ground = true, done;
    }

    final YanDistorted yan;
    int kind = -1, t, last = -1;
    Vec3 ink = Vec3.ZERO;
    private final Map<UUID, One> who = new HashMap<>();

    Orders(YanDistorted yan) {
        this.yan = yan;
    }

    boolean none() {
        return kind < 0;
    }

    boolean holdsStill() {
        return kind == STILL;
    }

    void give(ServerLevel sl) {
        int k;
        do k = yan.getRandom().nextInt(MANY); while (k == last || k == NO_STRIKE && last == STRIKE || k == STRIKE && last == NO_STRIKE);
        give(sl, k);
    }

    void give(ServerLevel sl, int k) {
        List<ServerPlayer> l = yan.players();
        if (l.isEmpty()) return;
        kind = last = k;
        t = 0;
        who.clear();
        if (k == INK) {
            Vec3 c = l.get(0).position(), h = yan.position();
            double a = yan.getRandom().nextDouble() * Mth.TWO_PI;
            ink = new Vec3(c.x + Math.cos(a) * 7, yan.floor(), c.z + Math.sin(a) * 7);
            if (ink.distanceTo(new Vec3(h.x, yan.floor(), h.z)) < 4) ink = new Vec3(c.x - Math.cos(a) * 7, yan.floor(), c.z - Math.sin(a) * 7);
            Blades.fx(sl, Blades.FX_BLOT, ink, new Vec3(TICKS[INK], 0, 0), INK_R);
        }
        for (ServerPlayer p : l) {
            who.put(p.getUUID(), new One());
            PacketDistributor.sendToPlayer(p, new IndexNet.Order(k, TICKS[k], IndexNet.Order.NEW));
            Members.sound(p, ModSounds.INDEX_SLIP.get(), 1.2f, 1f);
        }
        ProjectMinecraft.LOGGER.info("Index: Yan Prescribes order {}", k);
    }

    void tick(ServerLevel sl) {
        if (kind < 0) return;
        t++;
        for (ServerPlayer p : yan.players()) {
            One o = who.get(p.getUUID());
            if (o == null || o.done) continue;
            Vec3 go = o.at == null ? Vec3.ZERO : p.position().subtract(o.at);
            boolean first = o.at == null;
            o.at = p.position();
            float turn = first ? 0 : Mth.wrapDegrees(p.getYRot() - o.yaw);
            o.yaw = p.getYRot();
            boolean counts = t > READ;
            switch (kind) {
                case NO_LOOK -> {
                    if (counts && looks(p) && ++o.count > 3) end(p, o, false);
                }
                case MOVE -> {
                    o.count = go.horizontalDistance() < 0.04 ? o.count + 1 : 0;
                    if (counts && o.count > 12) end(p, o, false);
                }
                case STILL -> {
                    if (counts && go.horizontalDistance() > 0.05 && ++o.count > 3) end(p, o, false);
                }
                case INK -> {
                    if (p.position().subtract(ink).horizontalDistance() < INK_R + 0.2 && ++o.count > 12) end(p, o, true);
                }
                case BOW -> {
                    if (p.isCrouching() && ++o.count > 24) end(p, o, true);
                }
                case LEAP -> {
                    if (o.ground && !p.onGround() && go.y > 0.1 && ++o.count >= 3) end(p, o, true);
                    o.ground = p.onGround();
                }
                case LOOK -> {
                    if (looks(p) && ++o.count > 34) end(p, o, true);
                }
                case TURN -> {
                    o.turned += turn;
                    if (Math.abs(o.turned) >= 340) end(p, o, true);
                }
                default -> {}
            }
        }
        if (t < TICKS[kind]) return;
        boolean kept = kind <= STILL;
        for (ServerPlayer p : yan.players()) {
            One o = who.get(p.getUUID());
            if (o != null && !o.done) end(p, o, kept);
        }
        kind = -1;
    }

    private boolean looks(ServerPlayer p) {
        Vec3 d = yan.position().add(0, yan.getBbHeight() * 0.6, 0).subtract(p.getEyePosition());
        return p.getLookAngle().dot(d.normalize()) > Math.max(0.9, 1 - 2.2 / Math.max(4, d.lengthSqr()));
    }

    /** {@code by} struck him, or a hand. */
    void struck(LivingEntity by, IndexMob what) {
        if (!(by instanceof ServerPlayer p) || kind != NO_STRIKE && kind != STRIKE) return;
        One o = who.get(p.getUUID());
        if (o == null || o.done) return;
        if (kind == STRIKE && what instanceof YanHand h && h.left()) end(p, o, true);
        if (kind == NO_STRIKE && t > READ) end(p, o, false);
    }

    private void end(ServerPlayer p, One o, boolean ok) {
        o.done = true;
        PacketDistributor.sendToPlayer(p, new IndexNet.Order(kind, 0, ok ? IndexNet.Order.OBEYED : IndexNet.Order.FAILED));
        if (ok) {
            p.heal(3);
            IndexEffects.ease(p, 1);
            Members.sound(p, ModSounds.INDEX_STAMP.get(), 1f, 1f);
        } else {
            IndexEffects.erode(p, 2);
            Members.sound(p, ModSounds.INDEX_BLOT.get(), 1.1f, 1f);
            p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.SQUID_INK, p.getX(), p.getY() + 0.15, p.getZ(), 14, 0.4, 0.05, 0.4, 0.01);     // (not in their eyes)
        }
        ProjectMinecraft.LOGGER.info("Index: {} {} order {}", p.getName().getString(), ok ? "obeys" : "fails", kind);
    }

    void clear() {
        for (UUID u : new ArrayList<>(who.keySet())) {
            if (yan.level().getServer() != null && kind >= 0 && !who.get(u).done && yan.level().getServer().getPlayerList().getPlayer(u) instanceof ServerPlayer p)
                PacketDistributor.sendToPlayer(p, new IndexNet.Order(kind, 0, IndexNet.Order.GONE));
        }
        who.clear();
        kind = -1;
    }
}
