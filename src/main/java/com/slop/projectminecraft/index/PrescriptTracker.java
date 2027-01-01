package com.slop.projectminecraft.index;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Watches whoever has a Prescript open, and tells it what they do, in {@link Reading}'s words. */
public final class PrescriptTracker {
    private PrescriptTracker() {}

    /** What's going on with one player (kept while the server runs; the Prescript itself is saved: {@link IndexData}). */
    public static final class Live {
        @Nullable public Prescript open;
        /** Somebody else's Prescript they're helping with: a Proselyte's. */
        @Nullable UUID helping;
        boolean read;
        int sinceDelivery, sinceRead;
        /** How the next one's to come (null: it isn't due), and how long that's taken; ticks with the blindfold off; torn up. */
        @Nullable String way;
        int waited, off;
        boolean torn;

        /** Whom they met first, what they met first, whom they greeted. */
        @Nullable UUID first, thing, greeted;
        /** Whom and what they've already done this step to (two villagers are two villagers). */
        final Set<Object> done = new HashSet<>();
        int stepWas;

        Set<String> place = Set.of(), facts = Set.of();
        @Nullable Vec3 at;
        float yaw, turned;
        final Sway nod = new Sway(), shake = new Sway();
        boolean crouched;
        int crouchAt = -100, waveAt = -100;
        final List<Tossed> tossed = new ArrayList<>();
        /** When they last shoved whoever it's about; how long that one's been gone from the server. */
        long shoved = -1000;
        int gone;
        /** What the tab at the edge of their screen last showed ({@link PrescriptTab}). */
        @Nullable IndexNet.Track tab;

        void forget() {
            first = thing = greeted = null;
            done.clear();
            stepWas = 0;
            sinceRead = sinceDelivery = 0;
            turned = 0;
            crouchAt = waveAt = -100;
            shoved = -1000;
            gone = 0;
            tossed.clear();
        }
    }

    record Tossed(ItemEntity it, Set<String> kinds, int count) {}

    /** There and back again: a nod, or a shake of the head. */
    static final class Sway {
        float from;
        int way;
        boolean half;

        boolean feed(float v, float reach) {
            if (way == 0 ? Math.abs(v - from) >= reach : (v - from) * way <= -reach) {
                way = v > from ? 1 : -1;
                from = v;
                half = !half;
                return !half;
            }
            if (way != 0 && (v - from) * way > 0) from = v;
            return false;
        }
    }

    static final Map<UUID, Live> LIVE = new HashMap<>();

    public static Live live(ServerPlayer p) {
        return LIVE.computeIfAbsent(p.getUUID(), u -> IndexData.load(p));
    }

    /** Theirs, if there's a Prescript running for them now. */
    @Nullable
    static Live running(@Nullable Entity e) {
        if (!(e instanceof ServerPlayer p)) return null;
        Live l = LIVE.get(p.getUUID());
        return l != null && l.open != null && l.open.open() && l.read && Members.counting(p, l) ? l : null;
    }

    static void did(ServerPlayer p, Live l, String act, Set<String> to, double amount, int times) {
        for (int i = 0; i < times && l.open != null && l.open.open(); i++) if (!l.open.offer(act, to, amount, l.facts)) break;
        moved(l);
    }

    static void did(ServerPlayer p, Live l, String act, Set<String> to) {
        did(p, l, act, to, 1, 1);
    }

    /** Done to somebody (or somewhere) that can only count once a step. */
    private static boolean once(ServerPlayer p, Live l, String act, Set<String> to, Object who) {
        if (l.done.contains(who)) return false;
        int at = l.open.at;
        double had = l.open.progress;
        l.open.offer(act, to, 1, l.facts);
        boolean counted = l.open.at != at || l.open.progress != had;
        if (counted && l.open.at == at) l.done.add(who);
        moved(l);
        return counted;
    }

    private static void moved(Live l) {
        if (l.open != null && l.open.at != l.stepWas) {
            l.stepWas = l.open.at;
            l.done.clear();
            l.turned = 0;
        }
    }

    // ------------------------------------------------------------------ every tick

    static void tick(ServerPlayer p, Live l) {
        int now = p.tickCount;
        if (now % 10 == 0 || l.place.isEmpty()) {
            l.place = Reading.place(p);
            meet(p, l);
        }
        Vec3 pos = p.position(), go = l.at == null ? Vec3.ZERO : pos.subtract(l.at);
        l.at = pos;
        double far = go.horizontalDistance();
        if (p.swinging) l.waveAt = now;
        l.facts = Reading.facts(p, l.place, now - l.waveAt < 14 && now >= l.waveAt, go.lengthSqr() < 1e-5);
        Prescript q = l.open;
        if (!q.who.isEmpty()) {
            Reading.friend(p, q.who, l.facts);
            ServerPlayer o = q.step() != null && q.step().act().equals(Prescript.PUSH) ? Reading.friend(p, q.who) : null;
            if (o != null && o.level() == p.level() && o.fallDistance < 1 && o.getBoundingBox().inflate(0.3).intersects(p.getBoundingBox())) l.shoved = p.level().getGameTime();
        }
        if (far > 0.005 && far < 1.6 && !p.isPassenger() && !p.getAbilities().flying) {
            Set<String> way = new HashSet<>();
            if (p.isInWater()) way.add("swim");
            else {
                if (p.isSprinting()) way.add("sprint");
                if (p.isCrouching()) way.add("crouched");
                if (go.multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, p.getYRot())) < -0.6) way.add("back");
            }
            did(p, l, Prescript.WALK, way, far, 1);
        }
        float turn = Mth.wrapDegrees(p.getYRot() - l.yaw);
        l.yaw = p.getYRot();
        if (Math.abs(turn) < 170) l.turned = l.turned * turn < 0 && Math.abs(turn) > 4 ? turn : l.turned + turn;
        if (Math.abs(l.turned) >= 350) {
            l.turned = 0;
            did(p, l, "spin", Set.of());
        }
        if (l.nod.feed(p.getXRot(), 12)) did(p, l, "nod", Set.of());
        if (l.shake.feed(l.shake.from + Mth.wrapDegrees(p.getYRot() - l.shake.from), 14)) did(p, l, "shake", Set.of());
        if (p.isCrouching() && !l.crouched) {
            did(p, l, "bow", Set.of());
            if (now - l.crouchAt < 30 && now > l.crouchAt) {
                greet(p, l);
                l.crouchAt = -100;
            } else l.crouchAt = now;
        }
        l.crouched = p.isCrouching();
        for (var it = l.tossed.iterator(); it.hasNext(); ) {
            Tossed t = it.next();
            if (t.it.isInLava() || t.it.isOnFire() || t.it.level().getBlockState(t.it.blockPosition()).getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock) {
                it.remove();
                did(p, l, "burn", t.kinds, 1, t.count);
            } else if (t.it.isRemoved() || t.it.getAge() > 1200) it.remove();
        }
        if (q.open()) {
            // (a moment to put the slip down before a ban counts)
            Set<String> f = l.facts;
            if (++l.sinceRead < (q.forbid.equals("near:friend") ? 600 : 60) && f.contains(q.forbid)) {
                f = new HashSet<>(f);
                f.remove(q.forbid);
            }
            q.tick(f);
            moved(l);
        }
    }

    /** The first person, the first living thing: whoever's nearest when they get to it, until they're gone. */
    private static void meet(ServerPlayer p, Live l) {
        l.first = still(p, l.first);
        l.thing = still(p, l.thing);
        Prescript.Step s = l.open.step();
        if (s == null || !(s.target().equals("first") && l.first == null || s.target().equals("thing") && l.thing == null)) return;
        boolean person = s.target().equals("first");
        LivingEntity e = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), x -> x != p && x.isAlive() && !x.isSpectator() && (!person || Reading.person(x)) && p.hasLineOfSight(x))
                .stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (e == null) return;
        if (person) l.first = e.getUUID();
        else l.thing = e.getUUID();
    }

    @Nullable
    private static UUID still(ServerPlayer p, @Nullable UUID u) {
        return u != null && p.serverLevel().getEntity(u) instanceof LivingEntity e && e.isAlive() && e.distanceTo(p) < 48 ? u : null;
    }

    /** They bow twice, or say hello: to whoever's before them. */
    static void greet(ServerPlayer p, Live l) {
        meet(p, l);
        Vec3 look = p.getLookAngle();
        List<LivingEntity> near = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6), e -> e != p && e.isAlive()
                && e.getEyePosition().subtract(p.getEyePosition()).normalize().dot(look) > 0.4 && p.hasLineOfSight(e));
        near.sort(Comparator.comparingDouble(p::distanceToSqr));
        for (LivingEntity e : near) if (once(p, l, "greet", Reading.kinds(e, p, l), e.getUUID())) {
            l.greeted = e.getUUID();
            return;
        }
    }

    // ------------------------------------------------------------------ what they do

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        Live l = running(e.getSource().getEntity());
        if (l != null && e.getEntity() != e.getSource().getEntity()) did((ServerPlayer) e.getSource().getEntity(), l, "kill", Reading.kinds(e.getEntity(), (ServerPlayer) e.getSource().getEntity(), l));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStrike(AttackEntityEvent e) {
        Live l = running(e.getEntity());
        if (l != null && e.getTarget() instanceof LivingEntity t) once((ServerPlayer) e.getEntity(), l, "strike", Reading.kinds(t, e.getEntity(), l), t.getUUID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTouch(PlayerInteractEvent.EntityInteract e) {
        Live l = running(e.getEntity());
        if (l == null || e.getHand() != InteractionHand.MAIN_HAND) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        ItemStack s = e.getItemStack();
        Set<String> k = Reading.kinds(e.getTarget(), p, l);
        if (e.getTarget() instanceof Animal a && a.isFood(s) && (a.isBaby() || a.getAge() == 0 && a.canFallInLove())) once(p, l, "feed", k, a.getUUID());
        if (e.getTarget() instanceof Sheep a && s.is(Items.SHEARS) && a.readyForShearing()) did(p, l, "shear", k);
        if (e.getTarget() instanceof Cow a && s.is(Items.BUCKET) && !a.isBaby()) did(p, l, "milk", k);
    }

    @SubscribeEvent
    public static void onTrade(TradeWithVillagerEvent e) {
        Live l = running(e.getEntity());
        if (l != null) did((ServerPlayer) e.getEntity(), l, "trade", Reading.kinds(e.getAbstractVillager(), e.getEntity(), l));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMount(EntityMountEvent e) {
        Live l = e.isMounting() ? running(e.getEntityMounting()) : null;
        if (l != null) did((ServerPlayer) e.getEntityMounting(), l, "mount", Reading.kinds(e.getEntityBeingMounted(), null, l));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTame(AnimalTameEvent e) {
        Live l = running(e.getTamer());
        if (l != null) did((ServerPlayer) e.getTamer(), l, "tame", Reading.kinds(e.getAnimal(), null, l));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreed(BabyEntitySpawnEvent e) {
        Live l = running(e.getCausedByPlayer());
        if (l != null) did((ServerPlayer) e.getCausedByPlayer(), l, "breed", Reading.kinds(e.getParentA(), null, l));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPelt(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Snowball || e.getProjectile() instanceof ThrownEgg) || !(e.getRayTraceResult() instanceof EntityHitResult h)) return;
        Live l = running(e.getProjectile().getOwner());
        if (l != null) once((ServerPlayer) e.getProjectile().getOwner(), l, "pelt", Reading.kinds(h.getEntity(), null, l), h.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onEaten(LivingEntityUseItemEvent.Finish e) {
        Live l = running(e.getEntity());
        if (l == null) return;
        ItemStack s = e.getItem();
        Set<String> k = Reading.kinds(s);
        did((ServerPlayer) e.getEntity(), l, s.getUseAnimation() == net.minecraft.world.item.UseAnim.DRINK && !k.contains("sweet") ? "drink" : "eat", k);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        Live l = running(e.getPlayer());
        if (l != null) did((ServerPlayer) e.getPlayer(), l, "break", Reading.kinds(e.getState(), (ServerPlayer) e.getPlayer(), e.getPos()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        Live l = running(e.getEntity());
        if (l != null) did((ServerPlayer) e.getEntity(), l, "place", Reading.kinds(e.getPlacedBlock(), null, null));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKnock(PlayerInteractEvent.LeftClickBlock e) {
        Live l = e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START ? running(e.getEntity()) : null;
        if (l != null) did((ServerPlayer) e.getEntity(), l, "knock", Reading.kinds(e.getLevel().getBlockState(e.getPos()), null, null));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        Live l = e.getHand() == InteractionHand.MAIN_HAND ? running(e.getEntity()) : null;
        if (l != null && !e.getEntity().isSecondaryUseActive()) once((ServerPlayer) e.getEntity(), l, "use", Reading.kinds(e.getLevel().getBlockState(e.getPos()), null, null), e.getPos().immutable());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onToss(ItemTossEvent e) {
        Live l = running(e.getPlayer());
        if (l == null) return;
        ServerPlayer p = (ServerPlayer) e.getPlayer();
        ItemStack s = e.getEntity().getItem();
        Set<String> k = Reading.kinds(s);
        int most = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) most = Math.max(most, Reading.worth(p.getInventory().getItem(i)));
        if (Reading.worth(s) >= most) k.add("prized");
        l.tossed.add(new Tossed(e.getEntity(), k, s.getCount()));
        int at = l.open.at;
        did(p, l, "drop", k, 1, s.getCount());
        if (l.open.at == at && !p.level().getEntitiesOfClass(AbstractVillager.class, p.getBoundingBox().inflate(4)).isEmpty()) did(p, l, "give", k, 1, s.getCount());
    }

    /** Whoever it's about picks up what they threw; or they pick up what that one did. */
    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Post e) {
        if (!(e.getPlayer() instanceof ServerPlayer p)) return;
        int n = e.getOriginalStack().getCount() - e.getCurrentStack().getCount();
        if (n <= 0) return;
        Live mine = running(p);
        if (mine != null && Reading.named(e.getItemEntity().getOwner(), mine.open.who)) did(p, mine, Prescript.TAKE, Set.of("friend"));
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            Live l = o == p ? null : running(o);
            if (l == null || !Reading.named(p, l.open.who)) continue;
            for (Tossed t : List.copyOf(l.tossed)) if (t.it == e.getItemEntity()) did(o, l, Prescript.GIFT, t.kinds, 1, n);
        }
    }

    @SubscribeEvent
    public static void onShove(LivingDamageEvent.Post e) {
        Live l = e.getEntity() instanceof ServerPlayer ? running(e.getSource().getEntity()) : null;
        if (l != null && Reading.named(e.getEntity(), l.open.who)) l.shoved = e.getEntity().level().getGameTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFish(ItemFishedEvent e) {
        Live l = running(e.getEntity());
        if (l == null) return;
        Set<String> k = new HashSet<>();
        for (ItemStack s : e.getDrops()) k.addAll(Reading.kinds(s));
        did((ServerPlayer) e.getEntity(), l, "fish", k);
    }

    /** (Morning came: not that they got up again.) */
    @SubscribeEvent
    public static void onWake(PlayerWakeUpEvent e) {
        if (e.wakeImmediately() || e.updateLevel()) return;
        if (e.getEntity() instanceof ServerPlayer p) Members.slept(p, live(p));
        Live l = running(e.getEntity());
        if (l != null) did((ServerPlayer) e.getEntity(), l, "sleep", Set.of());
    }

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        Live l = running(e.getEntity());
        if (l != null) did((ServerPlayer) e.getEntity(), l, "craft", Reading.kinds(e.getCrafting()), 1, Math.max(1, e.getCrafting().getCount()));
    }

    @SubscribeEvent
    public static void onSmelt(PlayerEvent.ItemSmeltedEvent e) {
        Live l = running(e.getEntity());
        if (l != null) did((ServerPlayer) e.getEntity(), l, "smelt", Reading.kinds(e.getSmelting()), 1, Math.max(1, e.getSmelting().getCount()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLoose(ArrowLooseEvent e) {
        Live l = e.hasAmmo() && e.getCharge() >= 5 && e.getEntity().getXRot() < -45 ? running(e.getEntity()) : null;
        if (l != null) did((ServerPlayer) e.getEntity(), l, "loose", Set.of());
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent e) {
        Live l = running(e.getEntity());
        if (l != null) did((ServerPlayer) e.getEntity(), l, "jump", Set.of());
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent e) {
        Live l = running(e.getEntity());
        if (l != null) did((ServerPlayer) e.getEntity(), l, Prescript.FALL, Set.of(), e.getDistance(), 1);
        if (!(e.getEntity() instanceof ServerPlayer o)) return;
        for (ServerPlayer p : o.server.getPlayerList().getPlayers()) {
            Live of = p == o ? null : running(p);
            if (of != null && Reading.named(o, of.open.who) && o.level().getGameTime() - of.shoved < 200) did(p, of, Prescript.PUSH, Set.of("friend"), e.getDistance(), 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        String said = e.getRawText();
        p.server.execute(() -> {
            Live l = running(p);
            if (l == null) return;
            Prescript.Step s = l.open.step();
            String plain = plain(said);
            did(p, l, "say", s != null && s.act().equals("say") && plain.contains(plain(PrescriptGrammar.line(s.target(), l.open.who))) ? Set.of(s.target()) : Set.of());
            if (l.open.open() && (" " + plain + " ").matches(".* (hello|hi|hey|greetings|good (morning|day|evening)) .*")) greet(p, l);
        });
    }

    private static String plain(String s) {
        return s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z ]", "").replaceAll(" +", " ").strip();
    }

    public static void clearSpawns() {
        IndexSpawns.clearStatics();
    }

    public static void clearStatics() {
        HuntDirector.clearStatics();
        LIVE.clear();
    }
}
