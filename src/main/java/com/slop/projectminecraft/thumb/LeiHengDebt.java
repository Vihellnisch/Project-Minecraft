package com.slop.projectminecraft.thumb;

import com.slop.projectminecraft.ProjectMinecraft;
import com.slop.projectminecraft.boss.BossFight;
import com.slop.projectminecraft.registry.ModEntities;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The debt: spare Lei Heng and he owes you one help (never more than one, however often you spare him). The first of these
 * uses it up:
 * - a big boss fight (a vanilla Wither, Warden, Ender Dragon or Elder Guardian near you, or any boss bar of ours you're on):
 *   after 5 s he lands beside you, one Tanglecleaver at the boss (a fixed 45), a dig at you, and he's gone in smoke;
 * - a hit from a mob that kills you, when nothing else saved you (a totem, an Identity, a resonance: they all go first, and
 *   then he isn't wasted): the blow's taken back, you're yanked back out of it, and he comes in from behind you, dashes past and
 *   cuts down whatever dealt it (Burn on it), a word, and he's off.
 * Never in a fight with Lei Heng himself (the rematch included), and never against the Thumb.
 */
@EventBusSubscriber(modid = ProjectMinecraft.MODID)
public final class LeiHengDebt {
    private LeiHengDebt() {}

    /** How long a boss fight goes on before he shows (ticks); how near the boss must be (the Dragon flies wide). */
    static final int WAIT = 100;
    static final double NEAR = 24, DRAGON = 64;
    static final float CLEAVE = 45, SAVE_CUT = 16;

    /** Each owed player: how long they've been in a boss fight; their health before a blow that would kill them. */
    static final Map<UUID, Integer> FIGHTING = new HashMap<>();
    static final Map<UUID, Float> BEFORE = new HashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        BEFORE.remove(p.getUUID());                     // (a blow that didn't kill them after all)
        if (p.tickCount % 10 != 0) return;
        if (!Respect.debt(p) || !p.isAlive() || p.isSpectator() || p.isCreative() || himself(p)) {
            FIGHTING.remove(p.getUUID());
            return;
        }
        LivingEntity boss = boss(p);
        if (boss == null) {
            FIGHTING.remove(p.getUUID());
            return;
        }
        int t = FIGHTING.merge(p.getUUID(), 10, Integer::sum);
        if (t < WAIT) return;
        FIGHTING.remove(p.getUUID());
        Respect.setDebt(p, false);
        com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "thumb/debt");
        ServerLevel sl = p.serverLevel();
        LeiHeng l = ModEntities.LEI_HENG.get().create(sl);
        if (l == null) return;
        Vec3 d = p.position().subtract(boss.position()).multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : d.normalize();
        // in front of them, a few steps out towards the boss and to one side (where they'll see him)
        Vec3 side = new Vec3(-d.z, 0, d.x).scale(1.4), at = p.position().subtract(d.scale(Math.min(3.5, p.distanceTo(boss) * 0.4))).add(side);
        l.moveTo(at.x, p.getY() + 3.5, at.z, 0, 0);
        sl.addFreshEntity(l);
        l.help(sl, p, boss);
        ProjectMinecraft.LOGGER.info("Thumb: Lei Heng pays his debt to {} against {}", p.getName().getString(), boss.getName().getString());
    }

    /** (A blow about to kill them: how much health they had, to give back if he steps in.) */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre e) {
        if (e.getEntity() instanceof ServerPlayer p && Respect.debt(p) && e.getNewDamage() >= p.getHealth() + p.getAbsorptionAmount())
            BEFORE.put(p.getUUID(), p.getHealth());
    }

    /**
     * Dying, and nothing saved them: a totem's used before this, and an Identity or a resonance cancels it first (this comes
     * last and never sees a death already cancelled). Only a mob's blow, never the Thumb's, never in his own fight.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Float was = BEFORE.remove(p.getUUID());
        if (p.isCreative() || p.isSpectator() || !Respect.debt(p)) return;
        if (!(e.getSource().getEntity() instanceof Mob m) || LeiHeng.thumb(m) || !m.isAlive() || m.level() != p.level() || himself(p)) return;
        e.setCanceled(true);
        p.setHealth(Math.max(2, was == null ? 2 : was));
        p.invulnerableTime = 30;
        Respect.setDebt(p, false);
        com.slop.projectminecraft.finger.FingerAdvancements.grant(p, "thumb/debt");
        FIGHTING.remove(p.getUUID());
        ServerLevel sl = p.serverLevel();
        // yanked back out of it
        Vec3 d = m.position().subtract(p.position()).multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-3 ? Vec3.directionFromRotation(0, p.getYRot()) : d.normalize();
        p.setDeltaMovement(-d.x * 1.15, 0.35, -d.z * 1.15);
        p.hurtMarked = true;
        // and he comes from behind them, out of their sight
        LeiHeng l = ModEntities.LEI_HENG.get().create(sl);
        if (l == null) return;
        for (double back : new double[]{6, 4.5, 3, 1.5}) {
            Vec3 at = p.position().subtract(d.scale(back));
            l.moveTo(at.x, p.getY(), at.z, 0, 0);
            if (clear(sl, at)) break;
        }
        sl.addFreshEntity(l);
        l.rescue(sl, p, m);
        ProjectMinecraft.LOGGER.info("Thumb: Lei Heng pulls {} out from under {}", p.getName().getString(), m.getName().getString());
    }

    /** Room for him to stand (his feet, waist and head clear). */
    static boolean clear(ServerLevel sl, Vec3 at) {
        net.minecraft.core.BlockPos b = net.minecraft.core.BlockPos.containing(at.add(0, 0.1, 0));   // (feet a hair under the block line)
        for (int y = 0; y < 3; y++) if (!sl.getBlockState(b.above(y)).getCollisionShape(sl, b.above(y)).isEmpty()) return false;
        return true;
    }

    /** A monster, or one of our breaching Abnormalities (mobs, not Enemies); never a golem, a pet, an animal or a villager. */
    static boolean foe(LivingEntity e) {
        return e instanceof Enemy || e instanceof Mob m && !(m instanceof net.minecraft.world.entity.animal.AbstractGolem)
                && !(m instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwnerUUID() != null)
                && !(m instanceof net.minecraft.world.entity.animal.Animal) && !(m instanceof net.minecraft.world.entity.npc.Npc)
                && !(m instanceof com.slop.projectminecraft.wildhunt.HeathcliffNpc);
    }

    public static void clearStatics() {
        FIGHTING.clear();
        BEFORE.clear();
    }

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) {
        FIGHTING.remove(e.getEntity().getUUID());
        BEFORE.remove(e.getEntity().getUUID());
    }

    /** In a fight with him (his bar up near them, or him after them): no help from him then. */
    static boolean himself(ServerPlayer p) {
        return !p.serverLevel().getEntitiesOfClass(LeiHeng.class, p.getBoundingBox().inflate(64), l -> l.isAlive() && !l.helper()).isEmpty();
    }

    /** The boss they're up against: a vanilla one near them, or (on one of our bars) the toughest monster about. */
    @Nullable
    static LivingEntity boss(ServerPlayer p) {
        var near = p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(DRAGON), e -> e.isAlive() && !LeiHeng.thumb(e)
                && !e.isInvulnerable() && !(e instanceof WitherBoss w && w.getInvulnerableTicks() > 0)
                && (e instanceof EnderDragon || e.distanceToSqr(p) < NEAR * NEAR));
        for (LivingEntity e : near)
            if (e instanceof WitherBoss || e instanceof Warden || e instanceof EnderDragon || e instanceof ElderGuardian) return e;
        if (!BossFight.in(p)) return null;
        return near.stream().filter(e -> foe(e) && e.distanceToSqr(p) < NEAR * NEAR && e.getMaxHealth() >= 100)
                .max(Comparator.comparingDouble(LivingEntity::getMaxHealth)).orElse(null);
    }
}
