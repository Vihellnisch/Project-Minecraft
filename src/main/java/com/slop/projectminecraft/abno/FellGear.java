package com.slop.projectminecraft.abno;

import com.slop.projectminecraft.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Der Fluchschütze's gear and his drops:
 * <ul>
 * <li>the Fell Bullet suit: each piece takes 15% off bullets and blasts (30% for both); both together keep Torn Memory from
 * fading while you crouch (in cover);</li>
 * <li>the Pendant of Nostalgia: the first 10 s of a fight (from the first hit you take after 30 s of calm), your blows crit
 * 10% of the time (half again as hard);</li>
 * <li>the Fell Bullet buff: kill one of your own with the rifle and for 10 s its crits hit harder and every hit bleeds;</li>
 * <li>his drops, from the egg as it forms, and his soldiers' dog tags (only if you killed them).</li>
 * </ul>
 */
public final class FellGear {
    private FellGear() {}

    /** The Fell Bullet buff (after killing one of your own with the rifle). */
    public static final DeferredHolder<MobEffect, MobEffect> FELL_BULLET = DarkFlame.EFFECTS.register("fell_bullet",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xB0202A) {});

    /** Loads the class at mod construction, so the buff registers before the registries close. */
    public static void init() {}

    /** Designated Execution: a loved one killed in resonance: the bolt cycles twice as fast, the shots hit half again as hard, and you move faster. */
    public static final DeferredHolder<MobEffect, MobEffect> EXECUTION = DarkFlame.EFFECTS.register("designated_execution",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xE0302A) {}.addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,
                    com.slop.projectminecraft.ProjectMinecraft.id("designated_execution"), 0.3, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /**
     * E.G.O resonance: his scarf, his greatcoat and his rifle in hand, all at once. Then Torn Memory never fades, a fight
     * starts with 3 of it and every kill gives 2 more; Summon Targets is on the ability key; a loved one killed brings on
     * Designated Execution; and at 7 the Fell Bullet becomes Target Readjustment Fire.
     */
    public static boolean resonating(Player p) {
        return fullSuit(p) && p.getMainHandItem().getItem() instanceof FellBulletRifle;
    }

    /** The last moment each resonating player was in a fight (a blow given or taken). */
    static final Map<UUID, Long> LAST_FIGHT = new HashMap<>();
    /** When each player's Summon Targets is ready again. */
    static final Map<UUID, Long> SUMMON_READY = new HashMap<>();
    public static final int SUMMON_COOLDOWN = 1200;

    /** A fight begins (the first blow, given or taken, after 30 s of calm): resonating, you start it with 3 Torn Memory. */
    static void fight(ServerLevel level, Player p) {
        if (!resonating(p)) return;
        long now = level.getGameTime();
        if (now - LAST_FIGHT.getOrDefault(p.getUUID(), -10000L) > 600) {
            ItemStack rifle = p.getMainHandItem();
            if (FellBulletRifle.memory(rifle) < 3) FellBulletRifle.setMemory(rifle, 3);
        }
        LAST_FIGHT.put(p.getUUID(), now);
    }

    /**
     * Summon Targets (the ability key, in resonance; a minute between): two of his old comrades climb out of the ground beside
     * you and fight for you for 30 s. They're your own: shoot through them.
     */
    public static void summon(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level) || !resonating(p)) return;
        long now = level.getGameTime();
        long ready = SUMMON_READY.getOrDefault(p.getUUID(), 0L);
        if (now < ready) return; // the HUD's square shows how long
        // the ones still standing go back to the ground
        for (GCorpSoldier s : level.getEntitiesOfClass(GCorpSoldier.class, p.getBoundingBox().inflate(64), s -> s.comrade() && p.getUUID().equals(s.getOwnerUUID())))
            s.crumble();
        Vec3 fwd = Vec3.directionFromRotation(0, p.getYRot()), side = new Vec3(-fwd.z, 0, fwd.x);
        for (int i = -1; i <= 1; i += 2) {
            GCorpSoldier s = com.slop.projectminecraft.registry.ModEntities.GCORP_SOLDIER.get().create(level);
            if (s == null) continue;
            Vec3 at = p.position().add(side.scale(2.2 * i)).add(fwd.scale(1.2));
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, net.minecraft.util.Mth.floor(at.x), net.minecraft.util.Mth.floor(at.z));
            double sy = Math.abs(y - p.getY()) <= 3 ? y : p.getY();
            s.setupComrade(6 + level.random.nextInt(3), p);
            s.moveTo(at.x, sy, at.z, p.getYRot(), 0);
            level.addFreshEntity(s);
        }
        SUMMON_READY.put(p.getUUID(), now + SUMMON_COOLDOWN);
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.FELL_SUMMON.get(), net.minecraft.sounds.SoundSource.PLAYERS, 2f, 1f);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.slop.projectminecraft.network.FellGearFxPayload(
                com.slop.projectminecraft.network.FellGearFxPayload.SUMMON, p.getId(), SUMMON_COOLDOWN));
        p.displayClientMessage(Component.literal("Summon Targets").withStyle(ChatFormatting.DARK_RED), true);
    }

    public static boolean fullSuit(Player p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).is(FellItems.HELMET.get()) && p.getItemBySlot(EquipmentSlot.CHEST).is(FellItems.COAT.get());
    }

    /** The pendant's window: when each player was last hurt, and until when their blows can crit. */
    static final Map<UUID, Long> LAST_HURT = new HashMap<>(), CRIT_UNTIL = new HashMap<>();

    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        // the suit: less from bullets and blasts, per piece
        boolean shot = e.getSource().is(DamageTypeTags.IS_PROJECTILE) || e.getSource().is(DamageTypeTags.IS_EXPLOSION);
        if (shot) {
            float cut = (v.getItemBySlot(EquipmentSlot.HEAD).is(FellItems.HELMET.get()) ? 0.15f : 0) + (v.getItemBySlot(EquipmentSlot.CHEST).is(FellItems.COAT.get()) ? 0.15f : 0);
            if (cut > 0) e.setAmount(e.getAmount() * (1 - cut));
        }
        if (!(v.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        // resonance: a fight's first blow (given or taken) brings Torn Memory up to 3
        if (v instanceof ServerPlayer vp) fight(level, vp);
        if (e.getSource().getEntity() instanceof ServerPlayer ap && ap != v) fight(level, ap);
        // the pendant: a fight starts with the first hit you take after 30 s of calm
        if (v instanceof ServerPlayer p && GiftSlots.has(p, FellItems.PENDANT.get())) {
            if (now - LAST_HURT.getOrDefault(p.getUUID(), -10000L) > 600) {
                CRIT_UNTIL.put(p.getUUID(), now + 200);
                p.displayClientMessage(Component.literal("The pendant warms against your chest.").withStyle(ChatFormatting.GOLD), true);
            }
            LAST_HURT.put(p.getUUID(), now);
        }
        if (e.getSource().getEntity() instanceof ServerPlayer a && a != v && GiftSlots.has(a, FellItems.PENDANT.get())
                && now < CRIT_UNTIL.getOrDefault(a.getUUID(), 0L) && level.random.nextFloat() < 0.1f) {
            e.setAmount(e.getAmount() * 1.5f);
            Vec3 c = v.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.2);
        }
    }

    /** Killing one of your own with the rifle: the loved one's burst, and the Fell Bullet buff. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        if (!(p.getMainHandItem().getItem() instanceof FellBulletRifle)) return;
        // resonance: every kill gives 2 Torn Memory
        if (resonating(p) && e.getEntity() != p) {
            ItemStack rifle = p.getMainHandItem();
            FellBulletRifle.setMemory(rifle, FellBulletRifle.memory(rifle) + 2);
        }
        if (!Config.FELL_RIFLE_ALLIES.get() || !FellBulletRifle.ally(p, e.getEntity())) return;
        p.addEffect(new MobEffectInstance(FELL_BULLET, 200, 0));
        if (resonating(p)) {
            p.addEffect(new MobEffectInstance(EXECUTION, 200, 0));
        }
        if (FellBulletRifle.fellFiring) lovedOneBurst(level, p, e.getEntity());
    }

    static int rainIds;
    static final double RAIN_R = 2.5;

    /**
     * A loved one killed by a plain shot: a circle opens over the enemy ({@code on}), follows it half a second, stops, and
     * rains bullets for a second and a half on everything under it that isn't yours (4 + half a Torn Memory a bullet, every
     * 4 ticks, each one opening a Bleed).
     */
    public static void rain(ServerLevel level, ServerPlayer p, LivingEntity on, int memory) {
        int id = -(++rainIds);
        float perHit = 4 + 0.5f * memory;
        Vec3[] pos = {on.position().add(0, on.getBbHeight() + 4.5, 0)};
        double[] ground = {on.getY()};
        Runnable[] send = new Runnable[4];
        for (int ph = 0; ph < 4; ph++) {
            byte phase = (byte) ph;
            send[ph] = () -> net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(level, null, pos[0].x, pos[0].y, pos[0].z, 128,
                    new com.slop.projectminecraft.network.FellRainPayload(id, pos[0], (float) ground[0], phase));
        }
        level.playSound(null, pos[0].x, pos[0].y, pos[0].z, com.slop.projectminecraft.registry.ModSounds.FELL_AIM.get(), net.minecraft.sounds.SoundSource.PLAYERS, 2f, 1.6f);
        for (int t = 0; t < 10; t += 2) AbnoGear.later(level, t, () -> {
            if (on.isAlive()) {
                pos[0] = on.position().add(0, on.getBbHeight() + 4.5, 0);
                ground[0] = on.getY();
            }
            send[0].run();
        });
        AbnoGear.later(level, 10, () -> {
            var hit = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new net.minecraft.world.level.ClipContext(pos[0], pos[0].add(0, -16, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) ground[0] = hit.getLocation().y;
            send[1].run();
        });
        AbnoGear.later(level, 18, send[2]);
        for (int k = 0; k < 30; k += 2) {
            int kk = k;
            AbnoGear.later(level, 18 + k, () -> {
                double a = level.random.nextDouble() * Math.PI * 2, d = Math.sqrt(level.random.nextDouble()) * RAIN_R;
                Vec3 top = pos[0].add(Math.cos(a) * d, 0, Math.sin(a) * d);
                var hit = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new net.minecraft.world.level.ClipContext(top, top.add(0, -16, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, p));
                FellBulletRifle.tracer(level, top, hit.getLocation(), 0);
                if (kk % 4 != 0) return;
                level.playSound(null, pos[0].x, pos[0].y, pos[0].z, com.slop.projectminecraft.registry.ModSounds.FELL_SHOT.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 1.4f);
                var box = new net.minecraft.world.phys.AABB(pos[0].x - RAIN_R, ground[0] - 1, pos[0].z - RAIN_R, pos[0].x + RAIN_R, pos[0].y, pos[0].z + RAIN_R);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> x != p && x.isAlive() && !x.isSpectator() && !FellBulletRifle.ally(p, x)
                        && com.slop.projectminecraft.apocalypse.Destruction.canHit(p, x) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand)))
                    if (Math.hypot(e.getX() - pos[0].x, e.getZ() - pos[0].z) <= RAIN_R) {
                        e.invulnerableTime = 0;
                        e.hurt(level.damageSources().playerAttack(p), perHit);
                        Bleed.add(e, 1, Bleed.MAX, 300);
                    }
            });
        }
        AbnoGear.later(level, 50, send[3]);
    }

    static final double BURST = 9, SPRAY = 24;

    /**
     * Fell Bullet Deluge: a loved one killed by your rifle bursts, the bullet tearing out of them in every direction. Everything
     * within {@link #BURST} blocks that the burst can see takes 24 + the loved one's whole max health (less toward the edge),
     * bleeds deep and is thrown back; enemies out to {@link #SPRAY} blocks are found by the spray for 40% of it. Your other
     * loved ones it spares.
     */
    static void lovedOneBurst(ServerLevel level, ServerPlayer p, LivingEntity loved) {
        burst(level, p, loved, 24 + loved.getMaxHealth(), BURST, SPRAY,
                "Fell Bullet Deluge");
    }

    /**
     * The Fell Bullet kills an enemy: it bursts out of it, tearing into everything within 6.5 blocks it can see for 12 + 3 per
     * Torn Memory spent (less toward the edge), with a Bleed. Your loved ones it spares.
     */
    public static void killBurst(ServerLevel level, ServerPlayer p, LivingEntity dead, int memory) {
        burst(level, p, dead, 12 + 3 * memory, 6.5, 0, null);
    }

    /** A burst out of {@code from}: {@code dmg} to all it sees within {@code radius}, and 40% to enemies out to {@code spray}. */
    static void burst(ServerLevel level, ServerPlayer p, LivingEntity from, float dmg, double radius, double spray, String message) {
        LivingEntity loved = from;
        double BURST = radius, SPRAY = Math.max(radius, spray);
        Vec3 c = loved.getBoundingBox().getCenter();
        FellBulletRifle.tracer(level, c, c.add(0, 0.01, 0), 5);
        for (int i = 0; i < 18; i++) {
            Vec3 d = new Vec3(level.random.nextGaussian(), level.random.nextDouble() * 0.7, level.random.nextGaussian()).normalize();
            var hit = com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new net.minecraft.world.level.ClipContext(c, c.add(d.scale(BURST)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, loved));
            FellBulletRifle.tracer(level, c, hit.getLocation(), 1);
        }
        level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.FELL_SPREAD.get(), net.minecraft.sounds.SoundSource.PLAYERS, 5f, 0.5f);
        level.playSound(null, c.x, c.y, c.z, com.slop.projectminecraft.registry.ModSounds.FELL_SHOT.get(), net.minecraft.sounds.SoundSource.PLAYERS, 5f, 0.4f);
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, 0.6, 0.4, 0.6, 0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(SPRAY),
                x -> x != p && x != loved && x.isAlive() && !x.isSpectator() && !FellBulletRifle.ally(p, x)
                        && com.slop.projectminecraft.apocalypse.Destruction.canHit(p, x) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            Vec3 to = e.getBoundingBox().getCenter();
            double d = to.distanceTo(c);
            boolean near = d <= BURST;
            // the spray goes after enemies only; the burst takes everything it can see
            if (!near && !(e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof Player)) continue;
            if (d > SPRAY) continue;
            if (com.slop.projectminecraft.arsenal.WeaponMath.clip(level, new net.minecraft.world.level.ClipContext(c, to, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, loved)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
            FellBulletRifle.tracer(level, c, to, near ? 2 : 0);
            e.invulnerableTime = 0;
            e.hurt(level.damageSources().playerAttack(p), near ? dmg * (float) (1 - 0.35 * d / BURST) : dmg * 0.4f);
            Bleed.add(e, near ? 3 : 1, Bleed.MAX, 300);
            if (near) {
                Vec3 push = to.subtract(c).normalize().scale(0.9);
                e.push(push.x, 0.35, push.z);
                e.hurtMarked = true;
            }
        }
        if (message != null) p.displayClientMessage(Component.literal(message).withStyle(ChatFormatting.DARK_RED), true);
    }

    /** His soldiers drop their dog tags, but only to a player who killed them (not when he spends them). */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof GCorpSoldier s) || s.comrade() || !(e.getSource().getEntity() instanceof Player)) return;
        e.getDrops().add(new ItemEntity(s.level(), s.getX(), s.getY() + 0.5, s.getZ(), new ItemStack(FellItems.DOG_TAG.get())));
    }

    /**
     * His drops, burst out of the egg as it forms: cartridges, scraps, wisps, a Torn Memory (always the first time he's
     * beaten, else 35%), and his trinkets (the pendant alone if it was opened in the fight; otherwise both).
     */
    public static void drops(ServerLevel level, Vec3 at, boolean pendantOpened, boolean first) {
        RandomSource r = level.random;
        drop(level, at, new ItemStack(FellItems.CARTRIDGE.get(), 4 + r.nextInt(4)));
        drop(level, at, new ItemStack(FellItems.UNIFORM_SCRAP.get(), 2 + r.nextInt(3)));
        drop(level, at, new ItemStack(FellItems.FLAME_WISP.get(), 1 + r.nextInt(2)));
        if (first || r.nextFloat() < 0.35f) drop(level, at, new ItemStack(FellItems.TORN_MEMORY.get()));
        drop(level, at, new ItemStack(FellItems.PENDANT.get()));
        if (!pendantOpened) drop(level, at, new ItemStack(FellItems.BANDOLIER.get()));
    }

    static void drop(ServerLevel level, Vec3 at, ItemStack s) {
        ItemEntity it = new ItemEntity(level, at.x, at.y, at.z, s);
        RandomSource r = level.random;
        it.setDeltaMovement(r.nextGaussian() * 0.12, 0.3 + r.nextDouble() * 0.15, r.nextGaussian() * 0.12);
        it.setDefaultPickUpDelay();
        level.addFreshEntity(it);
    }
}
