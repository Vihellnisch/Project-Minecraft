package com.slop.projectminecraft.index;

import com.slop.projectminecraft.registry.ModSounds;
import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.BossFight;
import com.slop.projectminecraft.index.PrescriptTracker.Live;
import java.util.List;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Being of the Index: the blindfold on makes you a member, off (for longer than a few seconds, and not by dying) and you're not. A
 * Prescript comes every so often, one at a time, by some odd way ({@link #WAYS}); its time runs once it's read, or a few minutes after
 * it came. Obeyed: Grace. Failed, or torn up: {@link Karma}.
 */
public final class Members {
    private Members() {}

    static final String[] WAYS = {"chest", "fish", "door", "zombie", "villager", "yan"};
    /** Ticks: the blindfold may be off so long; a slip may go unread; one may wait for its odd way; the first after joining, and one that was due when they left. */
    static final int OFF = 160, UNREAD = 3600, WAIT = 1200, FIRST = 400, AGAIN = 200;
    /** Ticks: whoever it's about may be off the server so long before it's taken back. */
    static final int GONE = 1200;
    static final Random DICE = new Random();

    /** What they've got from the Index, for being this good at it. */
    private static final AttributeModifier QUICK = new AttributeModifier(ProjectMinecraft.id("index_grace_3"), 0.05, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            HARD = new AttributeModifier(ProjectMinecraft.id("index_grace_6"), 2, AttributeModifier.Operation.ADD_VALUE),
            WHOLE = new AttributeModifier(ProjectMinecraft.id("index_grace_9"), 4, AttributeModifier.Operation.ADD_VALUE);

    // ------------------------------------------------------------------ every tick

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()) return;
        Live l = PrescriptTracker.live(p);
        boolean worn = Blindfold.worn(p), member = IndexData.member(p);
        if (worn && !member) join(p, l);
        if (member) {
            if (worn) {
                l.off = 0;
                if (IndexData.data(p).getBoolean("away")) IndexData.edit(p, t -> t.remove("away"));
            } else if (!IndexData.data(p).getBoolean("away") && ++l.off > OFF) {
                leave(p, l);
                return;
            }
        }
        if (p.tickCount % 20 == 0) {
            IndexData.show(p);
            boons(p, worn && member ? IndexData.grace(p) : 0);
        }
        if (p.tickCount % 5 == 0) PrescriptTab.show(p, l);
        if (BossFight.in(p)) return;                                                          // (it can all wait till the fight's over)
        if (member && worn) Karma.tick(p, l);
        if (l.open != null) {
            if (!counting(p, l)) return;
            if (l.open.company() && Reading.friend(p, l.open.who) == null) {
                if (++l.gone >= GONE) withdraw(p, l);
                return;                                                                       // (its time stands still meanwhile)
            }
            l.gone = 0;
            if (!l.read) {
                if (++l.sinceDelivery >= UNREAD) l.read = true;
            } else {
                PrescriptTracker.tick(p, l);
                murk(l);
            }
            if (!l.open.open()) settle(p, l);
            else if (p.tickCount % 100 == 0) IndexData.save(p, l);
        } else if (member && worn) {
            if (l.way == null) {
                if (p.tickCount % 20 == 0) IndexData.edit(p, t -> t.putInt("next", t.getInt("next") - 20));
                if (IndexData.data(p).getInt("next") <= 0) due(p, l, IndexData.data(p).getBoolean("given") ? WAYS[DICE.nextInt(WAYS.length)] : "hand");
            } else waiting(p, l);
        }
    }

    /** Whether time runs for what they've got open. */
    static boolean counting(ServerPlayer p, Live l) {
        return !p.isSpectator() && !BossFight.in(p) && (l.helping != null || Blindfold.worn(p));
    }

    /** An Unreadable makes up its own mind, some way through. */
    private static void murk(Live l) {
        Prescript q = l.open;
        if (q.kind == Prescript.Kind.UNREADABLE && q.open() && q.left < q.limit * (0.2 + 0.6 * ((q.id >>> 8 & 255) / 255.0))) q.state = (q.id & 1) == 0 ? Prescript.State.OBEYED : Prescript.State.FAILED;
    }

    private static void join(ServerPlayer p, Live l) {
        if (l.helping != null) {                                                              // (the Proselyte's own slip was only a favour)
            l.open = null;
            l.helping = null;
        }
        boolean first = !IndexData.data(p).getBoolean("joined");
        IndexData.edit(p, t -> {
            t.putBoolean("member", true);
            t.putBoolean("joined", true);
            if (t.getInt("next") <= 0 || first) t.putInt("next", first ? FIRST : AGAIN);
        });
        IndexData.save(p, l);
        IndexData.show(p);
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.join" + (first ? "" : "_again")).withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
        sound(p, ModSounds.INDEX_PAGE.get(), 1f, 1f);
        ProjectMinecraft.LOGGER.info("Index: {} puts the blindfold on", p.getName().getString());
    }

    /** The blindfold's off: they're out, and whatever they'd been told to do, they didn't. */
    private static void leave(ServerPlayer p, Live l) {
        l.off = 0;
        l.way = null;
        if (l.open != null) {
            l.open.state = Prescript.State.FAILED;
            settle(p, l);
        }
        IndexData.edit(p, t -> t.putBoolean("member", false));
        IndexData.show(p);
        boons(p, 0);
        p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.leave").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        ProjectMinecraft.LOGGER.info("Index: {} takes the blindfold off", p.getName().getString());
    }

    private static void boons(ServerPlayer p, int grace) {
        boon(p.getAttribute(Attributes.MOVEMENT_SPEED), QUICK, grace >= 3);
        boon(p.getAttribute(Attributes.ARMOR), HARD, grace >= 6);
        boon(p.getAttribute(Attributes.MAX_HEALTH), WHOLE, grace >= 9);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static void boon(@Nullable AttributeInstance a, AttributeModifier m, boolean on) {
        if (a == null || a.hasModifier(m.id()) == on) return;
        if (on) a.addTransientModifier(m);
        else a.removeModifier(m.id());
    }

    // ------------------------------------------------------------------ a slip turns up

    /** One's due: it comes by {@code way}, when that comes about (or to their feet, if it won't). */
    static void due(ServerPlayer p, Live l, String way) {
        l.way = way;
        l.waited = 0;
    }

    private static void waiting(ServerPlayer p, Live l) {
        if (l.way.equals("hand")) {                                                           // (their first: no odd way to wait for)
            arrive(p, l, "hand", null);
            return;
        }
        if (++l.waited > WAIT) {
            arrive(p, l, "feet", null);
            return;
        }
        if (l.waited % 20 != 1) return;
        if (l.way.equals("door")) {
            BlockPos d = door(p);
            if (d != null) arrive(p, l, "door", Vec3.atCenterOf(d));
        } else if (l.way.equals("yan") && !p.isInWater() && p.onGround()) {
            Vec3 at = spot(p, 4.5);
            Yan y = at == null ? null : Index.YAN.get().create(p.level());
            if (y == null) return;
            y.deliver(p, at);
            l.way = "yan_here";
        } else if (l.way.equals("yan_here") && l.waited > 400) arrive(p, l, "feet", null);
    }

    @Nullable
    private static BlockPos door(ServerPlayer p) {
        for (BlockPos b : BlockPos.withinManhattan(p.blockPosition(), 7, 2, 7)) if (p.level().getBlockState(b).is(BlockTags.WOODEN_DOORS)) return b.immutable();
        return null;
    }

    /** A place to stand {@code far} before them, or round about them. */
    @Nullable
    static Vec3 spot(ServerPlayer p, double far) {
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        for (int i = 0; i < 14; i++) {
            Vec3 d = look.yRot((i % 2 == 0 ? 1 : -1) * (i / 2) * 0.45f).scale(far);
            for (int dy : new int[]{0, 1, -1, 2, -2, -3}) {
                BlockPos b = BlockPos.containing(p.getX() + d.x, p.getY() + 0.2 + dy, p.getZ() + d.z);
                if (!p.level().isLoaded(b)) break;
                if (p.level().getBlockState(b).getCollisionShape(p.level(), b).isEmpty() && p.level().getBlockState(b.above()).getCollisionShape(p.level(), b.above()).isEmpty()
                        && p.level().getFluidState(b).isEmpty() && p.level().getBlockState(b.below()).isFaceSturdy(p.level(), b.below(), net.minecraft.core.Direction.UP))
                    return Vec3.atBottomCenterOf(b);
            }
        }
        return null;
    }

    /** The slip is there: {@code how} it came, and {@code at} where (null: it goes to them). */
    static Prescript arrive(ServerPlayer p, Live l, String how, @Nullable Vec3 at) {
        boolean atone = Karma.level(p) >= 5 || Karma.level(p) == 4 && DICE.nextInt(3) == 0;
        boolean forged = how.startsWith("yan") && !atone && DICE.nextInt(4) == 0;
        Prescript q = atone ? PrescriptGrammar.write(DICE, Reading.ctx(p), Prescript.Kind.PLAIN, 3, true, false)
                : forged ? PrescriptGrammar.write(DICE, Reading.ctx(p), Prescript.Kind.PLAIN, 1, false, true) : PrescriptGrammar.write(DICE, Reading.ctx(p));
        give(p, l, q, how, at);
        return q;
    }

    static void give(ServerPlayer p, Live l, Prescript q, String how, @Nullable Vec3 at) {
        ItemStack s = Slip.of(q);
        IndexData.edit(p, t -> t.putBoolean("given", true));
        l.forget();
        l.open = q;
        l.helping = null;
        l.read = false;
        l.way = null;
        if (at == null) {
            if (how.equals("feet")) drop(p, s, p.position().add(0, 0.2, 0));
            else if (!p.getInventory().add(s)) drop(p, s, p.position().add(0, 0.5, 0));
        } else if (how.equals("door")) {
            if (!NailedSlip.nail(p, BlockPos.containing(at), s)) drop(p, s, at);
            p.serverLevel().playSound(null, BlockPos.containing(at), ModSounds.INDEX_KNOCK.get(), SoundSource.NEUTRAL, 1.2f, 1f);
        } else drop(p, s, at);
        IndexData.save(p, l);
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.arrive." + how).withStyle(ChatFormatting.WHITE), true);
        sound(p, ModSounds.INDEX_NOTICE.get(), 1f, 1f);
        ProjectMinecraft.LOGGER.info("Index: a {} Prescript for {} ({}): {} {} within {} ticks{}", q.kind, p.getName().getString(), how, q.text.replace('\n', ' '), q.steps, q.limit, q.forged ? ", forged" : "");
    }

    private static void drop(ServerPlayer p, ItemStack s, Vec3 at) {
        ItemEntity it = new ItemEntity(p.level(), at.x, at.y, at.z, s, 0, 0, 0);
        it.setTarget(p.getUUID());
        it.setUnlimitedLifetime();
        it.setPickUpDelay(10);
        p.level().addFreshEntity(it);
    }

    private static boolean due(Entity e, String way) {
        return e instanceof ServerPlayer p && PrescriptTracker.LIVE.get(p.getUUID()) instanceof Live l && way.equals(l.way) && l.open == null && Blindfold.worn(p) && !BossFight.in(p);
    }

    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open e) {
        if (!due(e.getEntity(), "chest") || !(e.getContainer() instanceof ChestMenu || e.getContainer() instanceof ShulkerBoxMenu)) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        List<Slot> free = e.getContainer().slots.stream().filter(s -> s.container != p.getInventory() && !s.hasItem()).toList();
        if (free.isEmpty()) return;
        Live l = PrescriptTracker.live(p);
        Prescript q = arrive(p, l, "chest", null);
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {                       // (it's among the rest, not in their hand)
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(Index.SLIP.get()) && Slip.tag(s).getLong("id") == q.id) {
                free.get(DICE.nextInt(free.size())).set(p.getInventory().removeItemNoUpdate(i));
                return;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFish(ItemFishedEvent e) {
        if (due(e.getEntity(), "fish")) arrive((ServerPlayer) e.getEntity(), PrescriptTracker.live((ServerPlayer) e.getEntity()), "fish", null);
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (e.getEntity() instanceof Zombie z && due(e.getSource().getEntity(), "zombie"))
            arrive((ServerPlayer) e.getSource().getEntity(), PrescriptTracker.live((ServerPlayer) e.getSource().getEntity()), "zombie", z.position().add(0, 0.6, 0));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onVillager(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof AbstractVillager v) || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (due(p, "villager")) {
            arrive(p, PrescriptTracker.live(p), "villager", null);
            e.setCanceled(true);
        } else if (Karma.shunned(p)) {
            v.playSound(SoundEvents.VILLAGER_NO, 1, 1);
            p.displayClientMessage(Component.translatable("msg.projectminecraft.index.shunned").withStyle(ChatFormatting.GRAY), true);
            e.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ read, done, failed, torn

    /** They've read a slip: if it's the one that's open, the time starts. */
    static void read(ServerPlayer p, long id) {
        Live l = PrescriptTracker.live(p);
        if (l.open != null && l.open.id == id && !l.read) {
            l.read = true;
            l.sinceRead = 0;
            IndexData.save(p, l);
        }
    }

    /** They tear it up. */
    static void tear(ServerPlayer p, long id) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.is(Index.SLIP.get()) || Slip.tag(s).getLong("id") != id) continue;
            s.shrink(1);
            p.serverLevel().sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(net.minecraft.world.item.Items.PAPER)), p.getX(), p.getEyeY() - 0.3, p.getZ(), 14,
                    0.2, 0.1, 0.2, 0.06);
            sound(p, ModSounds.INDEX_TEAR.get(), 1f, 1f);
            Live l = PrescriptTracker.live(p);
            if (l.open == null || l.open.id != id) return;
            l.torn = true;
            l.open.state = Prescript.State.FAILED;
            settle(p, l);
            return;
        }
    }

    /** It's over, one way or the other. */
    static void settle(ServerPlayer p, Live l) {
        Prescript q = l.open;
        boolean ok = q.state == Prescript.State.OBEYED, torn = l.torn;
        l.torn = false;
        PrescriptTab.over(p, l, ok ? IndexNet.Track.OBEYED : IndexNet.Track.FAILED);
        l.open = null;
        // (they'll have wondered)
        if (ok && q.steps.stream().anyMatch(Prescript.Step::company) && Reading.friend(p, q.who) instanceof ServerPlayer o)
            o.sendSystemMessage(Component.translatable("msg.projectminecraft.index.friend", p.getDisplayName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        Slip.mark(p, q.id, ok ? Slip.STAMPED : Slip.RUN);
        ProjectMinecraft.LOGGER.info("Index: {} {} ({})", p.getName().getString(), ok ? "obeyed" : torn ? "tore it up" : "failed", q.steps);
        if (l.helping != null) {
            if (ok) IndexAdvancements.grant(p, "favour");
            if (p.serverLevel().getEntity(l.helping) instanceof Proselyte pr && pr.isAlive() && pr.distanceTo(p) < 24) pr.helped(p, ok);
            else if (ok) {
                // (it was a way off: what it promised comes to them all the same)
                ItemStack s = new ItemStack(Index.BLINDFOLD.get());
                if (!p.getInventory().add(s)) p.drop(s, false);
                p.sendSystemMessage(Component.translatable("msg.projectminecraft.index.lone_far").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                if (p.serverLevel().getEntity(l.helping) instanceof Proselyte pr) pr.vanish(null);
            }
            l.helping = null;
            IndexData.save(p, l);
            return;
        }
        int before = IndexData.karma(p);
        IndexData.edit(p, t -> {
            t.putInt(ok ? "obeyed" : "failed", t.getInt(ok ? "obeyed" : "failed") + 1);
            if (ok) t.putInt("grace", Math.min(IndexData.MOST_GRACE, t.getInt("grace") + q.grace));
            int mean = Config.PRESCRIPT_MINUTES.get() * 1200;
            t.putInt("next", (int) (mean * (0.67 + 0.66 * DICE.nextDouble()) * (t.getBoolean("slept") ? 0.5 : 1)));
            t.remove("slept");
        });
        IndexData.save(p, l);
        String how = ok ? q.atonement ? "atoned" : q.kind == Prescript.Kind.UNREADABLE ? "obeyed_why" : "obeyed" : torn ? "torn" : q.kind == Prescript.Kind.UNREADABLE ? "failed_why" : "failed";
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index." + how).withStyle(ok ? ChatFormatting.WHITE : ChatFormatting.DARK_AQUA), true);
        sound(p, (ok ? ModSounds.INDEX_STAMP : ModSounds.INDEX_BLOT).get(), 1f, 1f);
        if (ok && q.kind == Prescript.Kind.UNREADABLE) IndexAdvancements.grant(p, "unreadable");
        if (ok && q.atonement) IndexAdvancements.grant(p, "atoned");
        if (torn) IndexAdvancements.grant(p, "torn");
        if (ok) {
            p.serverLevel().sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1.2, p.getZ(), 24, 0.4, 0.5, 0.4, 0.4);
            Karma.set(p, q.atonement ? 0 : before - 5);
            if (Loom.calls(p)) Loom.send(p);
        } else {
            p.serverLevel().sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1.0, p.getZ(), 10, 0.25, 0.3, 0.25, 0.02);
            Karma.set(p, before + (torn ? 25 : q.atonement ? 20 : q.grace > 1 ? 15 : 10));
        }
    }

    /** Whoever it was about has left: it's nobody's fault, and there'll be another soon. */
    private static void withdraw(ServerPlayer p, Live l) {
        ProjectMinecraft.LOGGER.info("Index: {}'s Prescript is taken back, {} is gone", p.getName().getString(), l.open.who);
        PrescriptTab.over(p, l, IndexNet.Track.GONE);
        Slip.mark(p, l.open.id, Slip.RUN);
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.withdrawn", l.open.who).withStyle(ChatFormatting.WHITE), true);
        l.open = null;
        if (l.helping == null) IndexData.edit(p, t -> t.putInt("next", FIRST));
        l.helping = null;
        IndexData.save(p, l);
    }

    /** A night slept through: the wait for the next is half as long (or the one after what they've got now, if it's not done). */
    static void slept(ServerPlayer p, Live l) {
        if (!IndexData.member(p) || !Blindfold.worn(p) || l.way != null) return;
        boolean open = l.open != null;
        IndexData.edit(p, t -> {
            if (open) t.putBoolean("slept", true);
            else t.putInt("next", t.getInt("next") / 2);
        });
        p.displayClientMessage(Component.translatable("msg.projectminecraft.index.slept").withStyle(ChatFormatting.WHITE), true);
    }

    static void sound(ServerPlayer p, SoundEvent s, float vol, float pitch) {
        p.level().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, vol, pitch);
    }

    static void sound(ServerPlayer p, net.minecraft.core.Holder<SoundEvent> s, float vol, float pitch) {
        sound(p, s.value(), vol, pitch);
    }

    // ------------------------------------------------------------------ coming and going

    /** (Dying with it on isn't leaving: they're away till it's back on.) */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && IndexData.member(p)) IndexData.edit(p, t -> t.putBoolean("away", true));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Proselyte.leaving(p);
        if (e.getEntity() instanceof ServerPlayer p && PrescriptTracker.LIVE.remove(p.getUUID()) instanceof Live l) IndexData.save(p, l);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Live l = PrescriptTracker.live(p);
            l.at = null;
            l.place = java.util.Set.of();
            l.crouchAt = l.waveAt = -100;
            IndexData.show(p);
        }
    }
}
