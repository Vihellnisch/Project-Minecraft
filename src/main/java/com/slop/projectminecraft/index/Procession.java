package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * A Proxy walking somewhere at night with five or six Proselytes behind, two by two. They have orders of their own about whoever
 * they pass: they bow to them, or stare, or give them something, or strike them once, or tell them a word each. Then they go on.
 * They're gone by morning, but for round villages. Touch one of them and you've all of them to deal with.
 */
final class Procession {
    static final int BOW = 0, STARE = 1, GIFT = 2, BLOW = 3, WORDS = 4, ERRANDS = 5;
    static final String[] NAMES = {"bow", "stare", "gift", "blow", "words"};
    static final int WORDINGS = 4;
    /** Blocks: how near somebody must pass; how far they'll follow them about it. */
    static final double SEES = 15, LOSES = 28;

    final List<Proselyte> file = new ArrayList<>();
    /** Where the Proxy's been, latest first, half a block apart. */
    private final Deque<Vec3> path = new ArrayDeque<>();
    private float heading;
    private int cd = 80, stuck;
    @Nullable LivingEntity passer;
    @Nullable private UUID last;
    int what, t, began = -1;
    private int words;

    Procession(float heading) {
        this.heading = heading;
    }

    /** One led by {@code who}, {@code far} blocks from {@code p}, on a way that takes them past; null if there's no room. */
    @Nullable
    static Proxy send(ServerLevel sl, ServerPlayer p, int who, double far, int n) {
        for (int tries = 0; tries < 14; tries++) {
            double a = sl.random.nextDouble() * Math.PI * 2;
            BlockPos col = BlockPos.containing(p.getX() + Math.cos(a) * far, 0, p.getZ() + Math.sin(a) * far);
            if (!sl.isLoaded(col)) continue;
            BlockPos at = sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
            if (!sl.getFluidState(at).isEmpty() || !sl.getFluidState(at.below()).isEmpty()) continue;
            Proxy x = (switch (who) {
                case 0 -> Index.ESTHER;
                case 1 -> Index.HUBERT;
                default -> Index.GLORIA;
            }).get().create(sl);
            if (x == null) return null;
            float yaw = (float) Math.toDegrees(Math.atan2(p.getZ() - at.getZ(), p.getX() - at.getX())) - 90 + (sl.random.nextBoolean() ? 14 : -14);
            x.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
            if (!sl.noCollision(x)) continue;
            Procession w = new Procession(yaw);
            x.walk = w;
            sl.addFreshEntity(x);
            Vec3 back = Vec3.directionFromRotation(0, yaw).scale(-1), side = new Vec3(-back.z, 0, back.x);
            for (int i = 0; i < 30; i++) w.path.addLast(x.position().add(back.scale(i * 0.5)));
            for (int i = 0; i < n; i++) {
                Proselyte q = Index.PROSELYTE.get().create(sl);
                if (q == null) continue;
                Vec3 to = x.position().add(back.scale(1.8 + i / 2 * 1.5)).add(side.scale(i % 2 == 0 ? 0.75 : -0.75));
                BlockPos floor = sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(to));
                q.moveTo(to.x, Math.abs(floor.getY() - x.getY()) < 4 ? floor.getY() : x.getY(), to.z, yaw, 0);
                if (!sl.noCollision(q)) q.moveTo(x.getX(), x.getY(), x.getZ(), yaw, 0);
                q.finalizeSpawn(sl, sl.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
                q.setLook(i % Proselyte.LOOKS.length);
                q.band = x.getUUID();
                q.setPersistenceRequired();
                sl.addFreshEntity(q);
                w.file.add(q);
            }
            Proxy.log("Proxy " + x.who + " walks by " + p.getName().getString() + " with " + w.file.size() + " Proselytes, from " + at.toShortString());
            return x;
        }
        return null;
    }

    void tick(ServerLevel sl, Proxy x) {
        file.removeIf(q -> !q.isAlive() || q.isRemoved());
        Player near = sl.getNearestPlayer(x, 96);
        if (!x.told && x.tickCount % 20 == 0 && (!IndexSpawns.about(sl, x.blockPosition()) && !IndexSpawns.about(sl, near == null ? x.blockPosition() : near.blockPosition()) || near == null)) {
            for (Proselyte q : file) q.vanish(null);
            x.vanish();
            return;
        }
        if (path.isEmpty() || path.peekFirst().distanceToSqr(x.position()) > 0.25) {
            path.addFirst(x.position());
            while (path.size() > 40) path.removeLast();
        }
        if (passer != null) {
            errand(sl, x);
            return;
        }
        if (--cd <= 0 && x.tickCount % 10 == 0)
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, x.getBoundingBox().inflate(SEES, 5, SEES), this::passes))
                if (x.hasLineOfSight(e)) {
                    start(x, e, e instanceof Player ? sl.random.nextInt(ERRANDS) : sl.random.nextInt(WORDS));
                    return;
                }
        walk(x);
        follow(x);
    }

    private boolean passes(LivingEntity e) {
        if (!e.isAlive() || e.getUUID().equals(last)) return false;
        return e instanceof AbstractVillager || e instanceof ServerPlayer p && !p.isSpectator() && !p.isInvisible() && !IndexData.member(p) && !com.slop.projectminecraft.boss.BossFight.in(p);
    }

    private void walk(Proxy x) {
        if (!x.onGround() && !x.isInWater() || !x.getNavigation().isDone() && x.tickCount % 60 != 0) return;
        Vec3 to = null;
        for (int i = 0; i < 8 && to == null; i++) {
            Vec3 d = Vec3.directionFromRotation(0, heading + (x.getRandom().nextFloat() - 0.5f) * (12 + 34 * i)).scale(14);
            BlockPos b = x.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(x.position().add(d)));
            if (x.level().isLoaded(b) && x.level().getFluidState(b.below()).isEmpty()) to = Vec3.atBottomCenterOf(b);
        }
        if (to == null || !x.getNavigation().moveTo(to.x, to.y, to.z, 0.62) || ++stuck > 40 && x.walkAnimation.speed() < 0.05f) {
            heading += 70;
            stuck = 0;
        }
    }

    private void follow(Proxy x) {
        Vec3[] ps = path.toArray(new Vec3[0]);
        for (int i = 0; i < file.size(); i++) {
            Proselyte q = file.get(i);
            int back = Math.min(ps.length - 1, 4 + i / 2 * 3);
            Vec3 at = ps[back], on = Proxy.flat(ps[Math.max(0, back - 2)].subtract(ps[Math.min(ps.length - 1, back + 1)]));
            Vec3 to = at.add(new Vec3(-on.z, 0, on.x).scale(i % 2 == 0 ? 0.75 : -0.75));
            double d = q.position().distanceTo(to);
            q.post(to, d > 5 ? 1.25 : d > 1.6 ? 0.95 : 0.72, d > 0.5, null);
        }
    }

    // ------------------------------------------------------------------ their orders about whoever it is

    void start(Proxy x, LivingEntity e, int errand) {
        passer = e;
        what = errand;
        t = 0;
        began = -1;
        words = x.getRandom().nextInt(WORDINGS);
        x.getNavigation().stop();
        tell(x, "errand." + NAMES[what]);
        Proxy.log("they've orders about " + e.getName().getString() + ": " + NAMES[what]);
    }

    private void tell(IndexMob who, String line) {
        if (passer instanceof ServerPlayer p) p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.says", who.getDisplayName(), Component.translatable("msg.projectminecraft.index." + line)).withStyle(ChatFormatting.GRAY));
    }

    private void errand(ServerLevel sl, Proxy x) {
        LivingEntity e = passer;
        t++;
        if (!e.isAlive() || e.level() != sl || e.distanceTo(x) > LOSES || t > 700 || file.isEmpty()) {
            over();
            return;
        }
        x.getNavigation().stop();
        x.getLookControl().setLookAt(e);
        boolean ring = what == BOW || what == STARE || what == WORDS;
        int there = 0;
        for (int i = 0; i < file.size(); i++) {
            Proselyte q = file.get(i);
            if (!ring && i > 0) {
                q.post(q.position(), 1, false, e);
                continue;
            }
            Vec3 to;
            if (ring) {
                double a = i * Math.PI * 2 / file.size() + 0.4, r = what == STARE ? 2.1 : 2.7;
                to = e.position().add(Math.cos(a) * r, 0, Math.sin(a) * r);
            } else to = e.position().add(Proxy.flat(q.position().subtract(e.position())).scale(1.5));
            boolean here = q.position().subtract(to).multiply(1, 0, 1).length() < 1.3;
            if (here) there++;
            q.post(to, 1.1, !here && (began < 0 || what != GIFT && what != BLOW), e);
        }
        if (began < 0) {
            if (there >= (ring ? Math.max(1, file.size() - 1) : 1) || t > (ring ? 70 : 160)) began = t;
            return;
        }
        int s = t - began;
        Proselyte one = file.get(0);
        switch (what) {
            case BOW -> {
                if (s == 6 || s == 34 || s == 62) for (Proselyte q : file) q.setState(Proselyte.BOW);
                if (s == 86) tell(one, "errand_done.bow");
                if (s >= 90) over();
            }
            case STARE -> {
                if (s == 150) tell(one, "errand_done.stare");
                if (s >= 160) over();
            }
            case GIFT -> {
                if (s == 4) one.setState(Proselyte.BOW);
                if (s == 16) {
                    ItemStack g = gift(x);
                    ItemEntity it = new ItemEntity(sl, one.getX(), one.getY() + 1, one.getZ(), g);
                    it.setDeltaMovement(e.position().subtract(one.position()).scale(0.12).add(0, 0.12, 0));
                    it.setPickUpDelay(5);
                    sl.addFreshEntity(it);
                    one.playSound(ModSounds.INDEX_TAKE.get(), 0.8f, 1f);
                    tell(one, "errand_done.gift");
                }
                if (s >= 40) over();
            }
            case BLOW -> {
                if (s == 2) {
                    one.setState(Proselyte.STRIKE);
                    one.playSound(ModSounds.INDEX_CLUB.get(), 0.9f, 1f);
                }
                if (s == 2 + Proselyte.LANDS && one.distanceTo(e) < 3.6) e.hurt(one.damageSources().mobAttack(one), 2);
                if (s == 24) {
                    one.setState(Proselyte.BOW);
                    tell(one, "errand_done.blow");
                }
                if (s >= 48) over();
            }
            default -> {
                // a word each, round the ring
                int i = s / 14;
                if (s % 14 == 4 && i < 6) tell(file.get(i % file.size()), "errand_words." + words + "." + i);
                if (s >= 100) over();
            }
        }
    }

    private static ItemStack gift(Proxy x) {
        var odd = List.of(Items.POPPY, Items.BONE, Items.LEATHER_BOOTS, Items.EGG, Items.GOLD_NUGGET, Items.FEATHER, Items.CLOCK, Items.BOWL, Items.FLOWER_POT, Items.NAME_TAG, Items.SWEET_BERRIES, Items.PAPER);
        return new ItemStack(odd.get(x.getRandom().nextInt(odd.size())));
    }

    private void over() {
        if (passer != null) last = passer.getUUID();
        for (Proselyte q : file) if (q.state() == Proselyte.BOW || q.state() == Proselyte.STRIKE) q.setState(IndexMob.IDLE);
        passer = null;
        began = -1;
        cd = 500;
    }

    /** One of them's been struck: it's everybody's business now. */
    void struck(LivingEntity by) {
        if (by instanceof Player p && p.isCreative()) return;
        if (passer != null) over();
        for (Proselyte q : file) if (q.isAlive() && q.getTarget() == null) q.setTarget(by);
    }
}
