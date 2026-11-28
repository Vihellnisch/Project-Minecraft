package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.Config;
import com.slop.projectminecraft.apocalypse.Destruction;
import com.slop.projectminecraft.arsenal.WeaponMath;
import com.slop.projectminecraft.network.FellGearFxPayload;
import com.slop.projectminecraft.network.FellShotPayload;
import com.slop.projectminecraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Fell Bullet, Yi Sang's rifle in his N Corp. E.G.O (made in the Extraction machine). A bolt-action; every shot goes exactly
 * where you aim it, nothing picks targets for you.
 * <ul>
 * <li>Right-click (held): up on the sights. Left-click while aimed: the shot. Then the bolt is worked (0.7 s). Five rounds,
 * then a reload (2 s). The rounds are free: the bolt is the cost.</li>
 * <li>A shot hits the first enemy under your crosshair and goes on through it into the next one behind it (Punch Through);
 * it hurts more up close than far off, and on a crit (15%) opens a Bleed. Your loved ones in its way it goes through,
 * hurting them, and comes out harder for each; if one of them dies, bullets rain on the enemy it hit (FellGear).</li>
 * <li>Torn Memory (up to 7): every shot that hits gives one, and each adds damage. Stop firing for 5 s and they fade, one a
 * second (Volatilized Memory).</li>
 * <li>Sneak + left-click while aimed: the Fell Bullet. Every Torn Memory spent on one great shot at whatever is under your
 * crosshair, spraying the two beside it, and bursting out of whatever it kills. This one doesn't spare your own: through one of your loved ones it hits twice as hard, and
 * killing them bursts it out of them over everything around (FellGear: the loved one's burst).</li>
 * </ul>
 */
public class FellBulletRifle extends Item {
    public static final int MAG = 5, BOLT = 14, RELOAD = 40, MAX_MEMORY = 7, FADE_AFTER = 100, REFILL_CD = 600;
    public static final float CRIT = 0.15f;
    /** When each player's bandolier last refilled a magazine. */
    static final Map<UUID, Long> REFILLED = new HashMap<>();

    public FellBulletRifle() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_ID, 5,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_ID, -3.0,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE), net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                .build()));
    }

    // ------------------------------------------------------------------ state, kept on the rifle

    static CompoundTag tag(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    static void put(ItemStack s, CompoundTag t) {
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    /** Rounds left in the magazine. */
    public static int ammo(ItemStack s) {
        return MAG - tag(s).getInt("Fired");
    }

    public static int memory(ItemStack s) {
        return tag(s).getInt("Memory");
    }

    public static void setMemory(ItemStack s, int n) {
        CompoundTag t = tag(s);
        t.putInt("Memory", Math.max(0, Math.min(MAX_MEMORY, n)));
        put(s, t);
    }

    /** For the tour. */
    public static void setMemoryForTour(ItemStack s, int n) {
        setMemory(s, n);
    }

    /** Whether the rifle is mid-reload (its cooldown is the long one). */
    public static boolean reloading(ItemStack s) {
        return tag(s).getBoolean("Reloading");
    }

    /** Whether its shot may hit this: an enemy it can hurt, or (config on) a loved one, never a player PvP or creative spares. */
    static boolean mayHit(ServerPlayer p, LivingEntity e) {
        if (!ally(p, e)) return Destruction.canHit(p, e);
        return com.slop.projectminecraft.Config.FELL_RIFLE_ALLIES.get() && (!(e instanceof Player) || Destruction.canHit(p, e));
    }

    /** Whether a thing counts as one of yours (a loved one): a pet of yours, or someone on your team. */
    public static boolean ally(Player p, Entity e) {
        return e != p && (e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID()) || e.isAlliedTo(p));
    }

    // ------------------------------------------------------------------ using it

    /** Right-click (held): up on the sights. The shot is a left-click while aimed ({@link #fire}). */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    /** Whether this player is up on the rifle's sights now. */
    public static boolean aiming(Player p) {
        return p.isUsingItem() && p.getUsedItemHand() == InteractionHand.MAIN_HAND && p.getMainHandItem().getItem() instanceof FellBulletRifle;
    }

    /**
     * A left-click while aimed (FellFirePayload): the shot, or with sneak the Fell Bullet. Nothing if not aimed or while
     * the bolt is still being worked.
     */
    public static void fire(ServerPlayer p, boolean fell) {
        if (!(p.level() instanceof ServerLevel sl) || !aiming(p)) return;
        ItemStack stack = p.getMainHandItem();
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return;
        if (fell) fellBullet(sl, p, stack);
        else shoot(sl, p, stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
        return net.minecraft.world.item.UseAnim.NONE;
    }

    /** Volatilized Memory: 5 s without a shot and the Torn Memory fades, one a second (not while crouched in the full suit). */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity e, int slot, boolean selected) {
        if (!(level instanceof ServerLevel sl) || sl.getGameTime() % 20 != 0 || !(e instanceof Player p)) return;
        CompoundTag t = tag(stack);
        int mem = t.getInt("Memory");
        if (t.getBoolean("Reloading") && !p.getCooldowns().isOnCooldown(this)) {
            t.putBoolean("Reloading", false);
            put(stack, t);
        }
        if (mem <= 0 || sl.getGameTime() - t.getLong("LastShot") < FADE_AFTER) return;
        if (FellGear.fullSuit(p) && p.isCrouching()) return;
        if (FellGear.resonating(p)) return; // in resonance it never fades
        setMemory(stack, mem - 1);
    }

    // ------------------------------------------------------------------ the line of fire

    static Vec3 muzzle(Player p) {
        Vec3 eye = p.getEyePosition(), dir = p.getLookAngle();
        return eye.add(dir.scale(1.1)).add(new Vec3(-dir.z, 0, dir.x).normalize().scale(0.22)).add(0, -0.14, 0);
    }

    static Vec3 lineEnd(Level level, Player p, double range) {
        Vec3 eye = p.getEyePosition(), far = eye.add(p.getLookAngle().scale(range));
        HitResult block = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return block.getType() == HitResult.Type.MISS ? far : block.getLocation();
    }

    /** Everything the line of fire passes through (its hitbox, head to foot), up to the first block, nearest first. */
    static List<LivingEntity> onLine(Level level, Player p, Vec3 end) {
        Vec3 eye = p.getEyePosition();
        List<LivingEntity> hit = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.5),
                e -> e != p && e.isAlive() && !e.isSpectator() && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)
                        && box(e).clip(eye, end).isPresent()));
        hit.sort((a, b) -> Double.compare(box(a).clip(eye, end).get().distanceToSqr(eye), box(b).clip(eye, end).get().distanceToSqr(eye)));
        return hit;
    }

    /** A body's hitbox for the bullet: its own box, a hair bigger. */
    static AABB box(Entity e) {
        return e.getBoundingBox().inflate(0.1);
    }

    /** Where the line of fire enters a body (the bullet's mark), or its middle if it somehow doesn't. */
    static Vec3 hitAt(Entity e, Vec3 eye, Vec3 end) {
        return box(e).clip(eye, end).orElse(e.getBoundingBox().getCenter());
    }

    /** What's under your crosshair now (the HUD's warning, when it's one of yours at 7 Torn Memory). */
    public static LivingEntity underCrosshair(Level level, Player p) {
        List<LivingEntity> l = onLine(level, p, lineEnd(level, p, 64));
        return l.isEmpty() ? null : l.get(0);
    }

    /** Closer hurts more: full up to 8 blocks, down to 55% at 40. */
    static float falloff(double d) {
        return (float) (1 - 0.45 * Math.max(0, Math.min(1, (d - 8) / 32)));
    }

    static float base(ServerPlayer p, ItemStack stack) {
        return Config.FELL_RIFLE_DAMAGE.get().floatValue() + 0.8f * memory(stack) + (GiftSlots.has(p, FellItems.BANDOLIER.get()) ? 1 : 0);
    }

    /** One hit: the damage (and crit), the Bleed; true if it was a crit. */
    static boolean strike(ServerLevel level, ServerPlayer p, LivingEntity e, float damage, boolean critAllowed) {
        boolean buff = p.hasEffect(FellGear.FELL_BULLET);
        boolean crit = critAllowed && level.random.nextFloat() < CRIT;
        if (p.hasEffect(FellGear.EXECUTION)) damage *= 1.5f;
        if (crit) damage *= buff ? 1.5f + 0.03f * MAX_MEMORY : 1.5f;
        e.invulnerableTime = 0;
        e.hurt(level.damageSources().playerAttack(p), damage);
        if (crit) {
            Bleed.add(e, 2, Bleed.MAX, 300);
            Vec3 c = e.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.25);
        } else if (buff) Bleed.add(e, 1, Bleed.MAX, 300);
        return crit;
    }

    static void tracer(ServerLevel level, Vec3 a, Vec3 b, int kind) {
        PacketDistributor.sendToPlayersNear(level, null, a.x, a.y, a.z, 96, new FellShotPayload(a, b, (byte) kind));
    }

    // ------------------------------------------------------------------ the shots

    /**
     * A shot: the first enemy under the crosshair, then on into the next one behind it. Your loved ones in front of it don't
     * stop it: it goes through them (they're hurt) and comes out harder, half again and more for each; one of them killed by
     * it, and the bullets rain down on the enemy it hit (or the nearest one).
     */
    static void shoot(ServerLevel level, ServerPlayer p, ItemStack stack) {
        Vec3 eye = p.getEyePosition(), from = muzzle(p);
        Vec3 end = lineEnd(level, p, 64);
        List<LivingEntity> line = new ArrayList<>(onLine(level, p, end));
        line.removeIf(e -> !mayHit(p, e));
        float dmg = base(p, stack), boost = 1;
        LivingEntity target = null, behind = null, fallen = null;
        Vec3 fallenAt = null;
        for (LivingEntity e : line) {
            if (ally(p, e)) {
                if (target != null) continue;                  // behind the enemy: spared
                Vec3 at = hitAt(e, eye, end);
                strike(level, p, e, dmg * falloff(eye.distanceTo(at)), false);
                boost = Math.min(4f, boost * 1.6f);
                level.sendParticles(Bleed.BLOOD, at.x, at.y, at.z, 16, 0.25, 0.3, 0.25, 0.05);
                if (!e.isAlive() || e.isDeadOrDying()) {
                    fallen = e;
                    fallenAt = at;
                }
                continue;
            }
            if (target == null) target = e;
            else {
                behind = e;
                break;
            }
        }
        if (target != null) {
            Vec3 lineTo = end;
            Vec3 at = hitAt(target, eye, lineTo);
            strike(level, p, target, dmg * boost * falloff(eye.distanceTo(at)), true);
            end = at;
            if (behind != null) {
                // Punch Through: on into the next one on the line behind it
                Vec3 b = hitAt(behind, eye, lineTo);
                strike(level, p, behind, dmg * boost * 0.6f * falloff(eye.distanceTo(b)), true);
                tracer(level, at, b, boost > 1 ? 2 : 0);
            }
            CompoundTag t = tag(stack);
            t.putInt("Memory", Math.min(MAX_MEMORY, t.getInt("Memory") + 1));
            put(stack, t);
        }
        tracer(level, from, end, boost > 1 ? 2 : 0);
        level.playSound(null, eye.x, eye.y, eye.z, ModSounds.FELL_SHOT.get(), SoundSource.PLAYERS, 1.5f, 1.05f + level.random.nextFloat() * 0.1f);
        if (fallen != null) {
            LivingEntity on = target != null && target.isAlive() ? target : nearestEnemy(level, p, target != null ? end : fallenAt, 20);
            if (on != null) FellGear.rain(level, p, on, memory(stack));
        }
        chamber(level, p, stack, BOLT);
    }

    /** The nearest enemy to a spot: a monster, something hunting you, or a player not on your side. */
    static LivingEntity nearestEnemy(ServerLevel level, ServerPlayer p, Vec3 at, double range) {
        LivingEntity best = null;
        double bd = range * range;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range),
                x -> x != p && x.isAlive() && !x.isSpectator() && !ally(p, x) && Destruction.canHit(p, x)
                        && (x instanceof net.minecraft.world.entity.monster.Enemy || x instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p || x instanceof Player))) {
            double d = e.distanceToSqr(at);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    /** Set while the Fell Bullet strikes (a loved one it kills bursts: FellGear). */
    static boolean fellFiring;

    /**
     * Sneak + right-click: every Torn Memory on one great shot at whatever is under your crosshair, spraying the two nearest
     * it. Your loved ones it doesn't spare: through one of them it hits twice as hard (and killing them bursts it out of them).
     */
    static void fellBullet(ServerLevel level, ServerPlayer p, ItemStack stack) {
        int mem = memory(stack);
        if (mem <= 0) {
            p.displayClientMessage(Component.literal("No Torn Memory to spend: land some shots first.").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Vec3 from = muzzle(p), end = lineEnd(level, p, 64);
        List<LivingEntity> line = onLine(level, p, end);
        line.removeIf(e -> !mayHit(p, e));
        // Target Readjustment Fire: at 7 in resonance, his deadliest shot (the corridor of circles; below a quarter of its
        // health, whatever it hits is finished)
        boolean readjust = mem >= MAX_MEMORY && FellGear.resonating(p);
        float dmg = (14 + 4 * mem + (GiftSlots.has(p, FellItems.BANDOLIER.get()) ? 1 : 0)) * (readjust ? 1.3f : 1);
        int kind = readjust ? 3 : 4;
        level.playSound(null, from.x, from.y, from.z, ModSounds.FELL_SHOT.get(), SoundSource.PLAYERS, 3.0f, readjust ? 0.45f : 0.6f);
        setMemory(stack, 0);
        if (readjust) {
            level.playSound(null, from.x, from.y, from.z, ModSounds.FELL_AIM.get(), SoundSource.PLAYERS, 2.0f, 0.6f);
        }
        if (line.isEmpty()) {
            tracer(level, from, end, kind);
        } else {
            LivingEntity target = line.get(0);
            boolean mine = ally(p, target);
            Vec3 at = hitAt(target, p.getEyePosition(), end);
            tracer(level, from, at, kind);
            PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 64, new FellGearFxPayload(FellGearFxPayload.HEART, target.getId(), p.getId()));
            level.playSound(null, at.x, at.y, at.z, ModSounds.FELL_MARK.get(), SoundSource.PLAYERS, 1.6f, 0.8f);
            if (mine) p.sendSystemMessage(Component.literal("\"Be still. Through you, I shall fire.\"").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
            fellFiring = true;
            try {
                strike(level, p, target, mine ? dmg * 2 : dmg, true);
                // Readjustment: anything left under a quarter of its health is finished
                if (readjust && target.isAlive() && !target.isDeadOrDying() && target.getHealth() < target.getMaxHealth() * 0.25f) {
                    target.invulnerableTime = 0;
                    target.hurt(level.damageSources().playerAttack(p), target.getHealth() + 100);
                    Vec3 c = target.getBoundingBox().getCenter();
                    level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, c.x, c.y, c.z, 20, 0.3, 0.4, 0.3, 0.2);
                }
            } finally {
                fellFiring = false;
            }
            // whatever it kills, it bursts out of (a loved one's burst is greater: FellGear.onDeath)
            if (!mine && (!target.isAlive() || target.isDeadOrDying())) FellGear.killBurst(level, p, target, mem);
            // the second coin: it sprays the two nearest it (not your own)
            List<LivingEntity> near = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4),
                    e -> e != p && e != target && e.isAlive() && !e.isSpectator() && Destruction.canHit(p, e) && !ally(p, e)));
            near.sort((a, b) -> Double.compare(a.distanceToSqr(target), b.distanceToSqr(target)));
            for (int i = 0; i < Math.min(2, near.size()); i++) {
                LivingEntity e = near.get(i);
                tracer(level, at, e.getBoundingBox().getCenter(), 1);
                strike(level, p, e, dmg * 0.4f, false);
            }
        }
        chamber(level, p, stack, 30);
    }

    /** After a shot: the bolt worked, or the magazine empty and reloaded (the bandolier refills it at once, now and then). */
    static void chamber(ServerLevel level, ServerPlayer p, ItemStack stack, int boltTicks) {
        long now = level.getGameTime();
        CompoundTag t = tag(stack);
        t.putLong("LastShot", now);
        t.putBoolean("Reloading", false);                                       // a shot means the last reload is over
        int fired = t.getInt("Fired") + 1;
        boolean fast = p.hasEffect(FellGear.EXECUTION);
        int cd = fast ? boltTicks / 2 : boltTicks;
        if (fired >= MAG) {
            fired = 0;
            if (GiftSlots.has(p, FellItems.BANDOLIER.get()) && now - REFILLED.getOrDefault(p.getUUID(), -REFILL_CD * 2L) >= REFILL_CD) {
                REFILLED.put(p.getUUID(), now);
                p.displayClientMessage(Component.literal("The Torn Bandolier refills the magazine.").withStyle(ChatFormatting.GOLD), true);
                level.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 0.9f, 1.3f);
            } else {
                cd = fast ? RELOAD / 2 : RELOAD;
                t.putBoolean("Reloading", true);
                AbnoGear.later(level, 8, () -> level.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 0.9f, 0.8f));
                AbnoGear.later(level, RELOAD - 10, () -> level.playSound(null, p.blockPosition(), ModSounds.FELL_BOLT.get(), SoundSource.PLAYERS, 0.9f, 0.9f));
            }
        } else AbnoGear.later(level, 4, () -> level.playSound(null, p.blockPosition(), ModSounds.FELL_BOLT.get(), SoundSource.PLAYERS, 0.8f, 1.1f));
        t.putInt("Fired", fired);
        put(stack, t);
        p.getCooldowns().addCooldown(stack.getItem(), cd);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal(ammo(stack) + " / " + MAG + " rounds  ·  Torn Memory " + memory(stack) + " / " + MAX_MEMORY).withStyle(ChatFormatting.RED));
        tip.add(Component.literal("Right-click: aim  ·  Left-click while aimed: fire").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Sneak + left-click while aimed: the Fell Bullet (spends all Torn Memory)").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("The Fell Bullet spares no one: through a loved one it bursts").withStyle(ChatFormatting.DARK_RED));
        tip.add(Component.literal("Left-click, not aimed: butt-stroke").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("\"I shall feel the ponderous mass of the gun barrel rest upon my viscera.\"").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
