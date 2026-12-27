package com.slop.projectminecraft.middle;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * What the Middle's gear does for you (small things: the Identity is the big one).
 * <ul>
 * <li>Chain: +1 armour a stage (Middle.refresh), +0.5 to a bare-fisted punch a stage.</li>
 * <li>Fists: Forearm +1 to a punch; Upper Arm every third punch slows; Shoulder punches knock back harder.</li>
 * <li>Body: Ribs +1 toughness; Chest "Brush it Off" (after a big hit, a fifth less for 2 s; every 20 s); Back "Chains of Loyalty"
 * (your pet hit: a short Strength).</li>
 * <li>Vengeance: Neck +1% more a Book stack; Cheek hitting a name in your Book heals you a little; Brow a kill, a short Speed.</li>
 * <li>The Book of Vengeance, carried: writes down whoever hurts you (+1), kills your pet (+3), takes from a chest near your bed
 * (+3), breaks blocks near your bed (+1) or blows them up (+2, the creeper too); you hit them harder.</li>
 * </ul>
 */
public final class MiddlePowers {
    private MiddlePowers() {}

    static final int HOME = 16;

    /** Per player: punches thrown, Brush it Off's window and cooldown, the Back's and the Cheek's cooldowns. */
    static final class State {
        int punches;
        long brushUntil, brushReady, backReady, cheekReady;
        final Map<String, Long> wrote = new HashMap<>();
    }

    static final Map<UUID, State> STATE = new HashMap<>();
    static final Map<UUID, Map<Item, Integer>> OPENED = new HashMap<>();

    static State state(Player p) {
        return STATE.computeIfAbsent(p.getUUID(), u -> new State());
    }

    static boolean bareFisted(Player p) {
        return p.getMainHandItem().isEmpty();
    }

    /** Writes, at most once a second per culprit per book (so one fight isn't ten lines). */
    static void write(ServerPlayer owner, Entity culprit, int add) {
        if (culprit == null || culprit == owner || VengeanceBook.find(owner).isEmpty()) return;
        State s = state(owner);
        long now = owner.level().getGameTime();
        String k = VengeanceBook.key(culprit);
        if (now < s.wrote.getOrDefault(k, 0L)) return;
        s.wrote.put(k, now + 20);
        VengeanceBook.write(owner, culprit, add);
    }

    // ------------------------------------------------------------------ hits

    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        Entity by = event.getSource().getEntity();
        if (by instanceof ServerPlayer p && event.getSource().getDirectEntity() == p) {
            float amount = event.getAmount();
            if (bareFisted(p)) amount += 0.5f * Middle.counted(p) + (Middle.inked(p, Middle.FOREARM) ? 1f : 0f);
            // (the Book's bonus doubled while they wear the Big Brother; his own Vendetta Marks on top)
            float book = VengeanceBook.bonus(p, victim);
            if (Middle.wearsIdentity(p)) book = 1 + (book - 1) * 2;
            amount *= book * com.slop.projectminecraft.identity.MiddleKit.markBonus(p, victim);
            event.setAmount(amount);
        }
        if (victim instanceof ServerPlayer p && Middle.inked(p, Middle.CHEST) && p.level().getGameTime() < state(p).brushUntil)
            event.setAmount(event.getAmount() * 0.8f);
        // Vendetta Marks: the Middle hits you harder for each
        if (victim instanceof ServerPlayer p && (by instanceof Ricardo || by instanceof MiddleSibling)) event.setAmount(event.getAmount() * Ricardo.markBonus(p));
    }

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        Entity by = event.getSource().getEntity();
        if (victim instanceof MiddleSibling) Ricardo.brotherHurt(victim, by);
        // your punches
        if (by instanceof ServerPlayer p && event.getSource().getDirectEntity() == p && event.getNewDamage() > 0) {
            State s = state(p);
            if (bareFisted(p)) {
                s.punches++;
                if (Middle.inked(p, Middle.UPPER_ARM) && s.punches % 3 == 0) {
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), p);
                    level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getEyeY(), victim.getZ(), 6, 0.2, 0.2, 0.2, 0.1);
                }
                if (Middle.inked(p, Middle.SHOULDER)) victim.knockback(0.5, p.getX() - victim.getX(), p.getZ() - victim.getZ());
            }
            if (Middle.inked(p, Middle.CHEEK) && now >= s.cheekReady && VengeanceBook.stacks(p, victim) > 0) {
                p.heal(1f);
                s.cheekReady = now + 20;
            }
        }
        // hits on you
        if (victim instanceof ServerPlayer p) {
            State s = state(p);
            if (Middle.inked(p, Middle.CHEST) && event.getNewDamage() >= 6 && now >= s.brushReady) {
                s.brushUntil = now + 40;
                s.brushReady = now + 400;
                level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MID_BLOCK.get(), SoundSource.PLAYERS, 0.8f, 1.2f);
            }
            if (by instanceof LivingEntity) write(p, by, 1);
        }
        // your pet hit
        if (victim instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner && by != owner) {
            State s = state(owner);
            if (Middle.inked(owner, Middle.BACK) && now >= s.backReady) {
                owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 0), owner);
                s.backReady = now + 200;
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) return;
        Entity by = event.getSource().getEntity();
        if (by instanceof ServerPlayer p && Middle.inked(p, Middle.BROW)) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0), p);
        if (dead instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner && by != null && by != owner) write(owner, by, 3);
    }

    // ------------------------------------------------------------------ your home

    /** Whether {@code pos} is near the bed of a player carrying a book (not {@code culprit}); writes {@code culprit} in each. */
    static void nearHomes(Level level, BlockPos pos, Entity culprit, int add) {
        if (!(level instanceof ServerLevel sl) || culprit == null) return;
        for (ServerPlayer owner : sl.getServer().getPlayerList().getPlayers()) {
            if (owner == culprit || owner.getRespawnPosition() == null || owner.getRespawnDimension() != level.dimension()) continue;
            if (owner.getRespawnPosition().distSqr(pos) > HOME * HOME) continue;
            write(owner, culprit, add);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level l && !event.getPlayer().isCreative()) nearHomes(l, event.getPos(), event.getPlayer(), 1);
    }

    @SubscribeEvent
    public static void onExplode(ExplosionEvent.Detonate event) {
        Entity by = event.getExplosion().getIndirectSourceEntity();
        if (by == null) by = event.getExplosion().getDirectSourceEntity();
        if (by == null) return;
        if (!event.getAffectedBlocks().isEmpty()) nearHomes(event.getLevel(), BlockPos.containing(event.getExplosion().center()), by, 2);
    }

    /** What's in a chest (or any container but your own inventory) when you open it... */
    static Map<Item, Integer> contents(AbstractContainerMenu m, Player p) {
        Map<Item, Integer> c = new HashMap<>();
        for (Slot s : m.slots) if (s.container != p.getInventory() && s.hasItem()) c.merge(s.getItem().getItem(), s.getItem().getCount(), Integer::sum);
        return c;
    }

    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer p) OPENED.put(p.getUUID(), contents(event.getContainer(), p));
    }

    /** ...and when you close it: anything gone, near someone else's bed, and you're in their Book. */
    @SubscribeEvent
    public static void onClose(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Map<Item, Integer> before = OPENED.remove(p.getUUID());
        if (before == null || before.isEmpty()) return;
        Map<Item, Integer> after = contents(event.getContainer(), p);
        boolean took = before.entrySet().stream().anyMatch(e -> after.getOrDefault(e.getKey(), 0) < e.getValue());
        if (took) nearHomes(p.level(), p.blockPosition(), p, 3);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATE.remove(event.getEntity().getUUID());
        OPENED.remove(event.getEntity().getUUID());
    }
}
