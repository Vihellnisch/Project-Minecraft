package com.slop.projectminecraft.abno.mountain;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Smile's resonance (the suit, the trousers and the gift worn): its wearer grows as the Mountain does.
 * <ul>
 * <li><b>Three-stage evolution:</b> every 3 corpses consumed (remains the coat eats, kills Smile devours) is a stage, up to
 * three; each stage gives +2 hearts, +1.5 damage and +6% speed for the rest of the day, and more white faces wake on the coat.</li>
 * <li><b>It eats what it kills:</b> Smile devours what it leaves under 15% health; each kill heals 5% and leaves no remains.</li>
 * <li><b>Horrid Screech</b> (stage 2, the ability key): heavy Black to everything it can see within 12 blocks, slowed and
 * weakened (the Mountain's second form's roar).</li>
 * <li><b>Putrid Vomit</b> (stage 3, use the hammer): a wide cone of bile, a burst of Black, and pools on the floor that eat at
 * whatever stands in them.</li>
 * <li><b>Stage degradation:</b> at stage 2 or 3, a lethal blow takes a stage instead, at half health (as the Mountain loses a
 * ball).</li>
 * </ul>
 */
public final class SmileResonance {
    private SmileResonance() {
    }

    public static final ResourceLocation STAGE_HEALTH = com.slop.projectminecraft.ProjectMinecraft.id("smile_stage_health");
    public static final ResourceLocation STAGE_DAMAGE = com.slop.projectminecraft.ProjectMinecraft.id("smile_stage_damage");
    public static final ResourceLocation STAGE_SPEED = com.slop.projectminecraft.ProjectMinecraft.id("smile_stage_speed");
    public static final int PER_STAGE = 3, SCREECH_COOLDOWN = 400, VOMIT_COOLDOWN = 160;
    public static final float DEVOUR_BELOW = 0.15f, SCREECH = 14f, VOMIT = 20f, POOL = 2f;
    public static final double SCREECH_R = 12, VOMIT_R = 9;
    /** Tours: the last screech's and vomit's hits. */
    public static String last = "";

    public static boolean resonating(Player p) {
        return MountainGear.pieces(p) == 2 && MountainItems.wearsGift(p);
    }

    static long day(Player p) {
        return p.level().getDayTime() / 24000;
    }

    /** Corpses consumed today (a new day starts it over). */
    public static int corpses(Player p) {
        var tag = p.getPersistentData();
        return tag.getLong("SmileCorpseDay") == day(p) ? tag.getInt("SmileCorpses") : 0;
    }

    static void setCorpses(Player p, int n) {
        p.getPersistentData().putLong("SmileCorpseDay", day(p));
        p.getPersistentData().putInt("SmileCorpses", n);
    }

    public static int stage(Player p) {
        if (p.level().isClientSide) return resonating(p) ? coatStage(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)) : 0;
        return Math.min(3, corpses(p) / PER_STAGE);
    }

    /** One more corpse consumed (resonating only): every third is a stage. */
    public static void consumed(ServerPlayer p, String what) {
        if (!resonating(p)) return;
        int before = stage(p);
        setCorpses(p, Math.min(PER_STAGE * 3, corpses(p) + 1));
        int after = stage(p);
        if (after > before) {
            ServerLevel level = p.serverLevel();
            level.sendParticles(new DustParticleOptions(new Vector3f(0.92f, 0.9f, 0.88f), 1.6f), p.getX(), p.getY() + 1.2, p.getZ(), 40, 0.5, 0.7, 0.5, 0);
            level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_GROW.get(), SoundSource.PLAYERS, 1.2f, 1.2f);
            p.displayClientMessage(Component.literal(switch (after) {
                case 1 -> "More faces wake on your coat. They smile.";
                case 2 -> "Another body joins you. Horrid Screech: [B].";
                default -> "You are a mountain. Putrid Vomit: use Smile.";
            }).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
            apply(p);
        }
        if (MountainBreach.LOG) com.slop.projectminecraft.ProjectMinecraft.LOGGER.info("TOUR smile: consumed {} ({} corpses, stage {})", what, corpses(p), stage(p));
    }

    /** Every tick: the stage's worth kept in step every second, the bile pools. */
    public static void tick(ServerPlayer p) {
        if (p.tickCount % 20 == 0) apply(p);
        tickPools(p);
    }

    /** The stage's worth (health, damage, speed) as transient modifiers; and the coat shows it. */
    static void apply(ServerPlayer p) {
        sync(p);
        int st = resonating(p) ? stage(p) : 0;
        set(p, Attributes.MAX_HEALTH, STAGE_HEALTH, st * 4.0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.ATTACK_DAMAGE, STAGE_DAMAGE, st * 1.5, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.MOVEMENT_SPEED, STAGE_SPEED, st * 0.06, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    static void set(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, ResourceLocation id, double v, AttributeModifier.Operation op) {
        var a = p.getAttribute(attr);
        if (a == null) return;
        var cur = a.getModifier(id);
        if (cur != null && cur.amount() == v) return;
        a.removeModifier(id);
        if (v != 0) a.addTransientModifier(new AttributeModifier(id, v, op));
    }

    /** The coat carries its stage (its texture shows the faces that have woken; everyone sees it). */
    static void sync(ServerPlayer p) {
        ItemStack coat = p.getItemBySlot(EquipmentSlot.CHEST);
        if (!coat.is(MountainItems.COAT.get())) return;
        int st = resonating(p) ? stage(p) : 0;
        var data = coat.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (data.copyTag().getInt("SmileStage") == st) return;
        CustomData.update(DataComponents.CUSTOM_DATA, coat, t -> t.putInt("SmileStage", st));
    }

    public static int coatStage(ItemStack coat) {
        return coat.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("SmileStage");
    }

    // ------------------------------------------------------------------ it eats what it kills; degradation

    /** A blow left it under 15%: Smile devours it. */
    static void devour(ServerPlayer p, LivingEntity target) {
        if (!resonating(p) || !target.isAlive() || target.getHealth() > target.getMaxHealth() * DEVOUR_BELOW) return;
        ServerLevel level = p.serverLevel();
        Vec3 c = target.position().add(0, target.getBbHeight() * 0.5, 0);
        level.sendParticles(new DustParticleOptions(new Vector3f(0.6f, 0.04f, 0.07f), 2.0f), c.x, c.y, c.z, 50, 0.5, 0.5, 0.5, 0);
        level.playSound(null, target.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_EAT.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
        target.invulnerableTime = 0;
        target.hurt(SmileWeapon.black(level, p), target.getHealth() + 100f);
        last = "devoured " + target.getType().getDescriptionId();
    }

    /** At stage 2 or 3, a lethal blow takes a stage instead: back to half health. */
    public static void onWearerDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !resonating(p)) return;
        if (e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        int st = stage(p);
        if (st < 2) return;
        e.setCanceled(true);
        setCorpses(p, (st - 1) * PER_STAGE);
        apply(p);
        p.setHealth(p.getMaxHealth() * 0.5f);
        p.invulnerableTime = 40;
        ServerLevel level = p.serverLevel();
        level.sendParticles(new DustParticleOptions(new Vector3f(0.6f, 0.04f, 0.07f), 2.2f), p.getX(), p.getY() + 1, p.getZ(), 120, 0.7, 0.8, 0.7, 0);
        level.sendParticles(new DustParticleOptions(new Vector3f(0.92f, 0.9f, 0.88f), 1.4f), p.getX(), p.getY() + 1.2, p.getZ(), 30, 0.6, 0.6, 0.6, 0);
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.MOUNTAIN_SHRINK.get(), SoundSource.PLAYERS, 2.0f, 1.1f);
        p.displayClientMessage(Component.literal("A body tears loose from you. You go on.").withStyle(ChatFormatting.GOLD), true);
        last = "degraded to stage " + stage(p);
    }

    // ------------------------------------------------------------------ Horrid Screech

    static List<LivingEntity> foes(ServerPlayer p, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r))) {
            if (e == p || !e.isAlive() || e instanceof Player || e instanceof net.minecraft.world.entity.decoration.ArmorStand) continue;
            if (e instanceof TamableAnimal t && p.getUUID().equals(t.getOwnerUUID())) continue;
            if (e.distanceToSqr(p) <= r * r) out.add(e);
        }
        return out;
    }

    /** The ability key: at stage 2+, the screech; on cooldown or too small, it says so. */
    public static void screech(ServerPlayer p) {
        if (!resonating(p)) return;
        if (stage(p) < 2) {
            p.displayClientMessage(Component.literal("You haven't grown enough to scream (stage 2: " + corpses(p) + "/" + PER_STAGE * 2 + " corpses).").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        long now = p.level().getGameTime(), at = p.getPersistentData().getLong("SmileScreechAt");
        if (now < at) {
            p.displayClientMessage(Component.literal("Your throat is raw (" + (at - now + 19) / 20 + " s).").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        p.getPersistentData().putLong("SmileScreechAt", now + SCREECH_COOLDOWN);
        ServerLevel level = p.serverLevel();
        int n = 0;
        for (LivingEntity e : foes(p, SCREECH_R)) {
            if (!p.hasLineOfSight(e)) continue;
            e.invulnerableTime = 0;
            e.hurt(SmileWeapon.black(level, p), SCREECH);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 2));
            e.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100, 2));
            n++;
        }
        // the wave of dark breath
        var dark = new DustParticleOptions(new Vector3f(0.22f, 0.02f, 0.04f), 3.0f);
        var red = new DustParticleOptions(new Vector3f(0.6f, 0.05f, 0.08f), 2.0f);
        for (int ring = 0; ring < 4; ring++) {
            double r = 2 + ring * 3;
            for (int k = 0; k < 40; k++) {
                double a = k * Math.PI * 2 / 40;
                level.sendParticles(k % 3 == 0 ? red : dark, p.getX() + Math.cos(a) * r, p.getY() + 0.8 + level.random.nextDouble() * 1.4, p.getZ() + Math.sin(a) * r, 1, 0.1, 0.2, 0.1, 0);
            }
        }
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.8, p.getZ(), 25, 0.6, 0.4, 0.6, 0.06);
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SMILE_SCREECH.get(), SoundSource.PLAYERS, 2.5f, 1.0f);
        for (ServerPlayer sp : level.players()) if (sp.distanceToSqr(p) < 16 * 16) MountainBreach.shake(sp, sp == p ? 0.35f : 0.5f);
        last = "screech hit " + n;
    }

    // ------------------------------------------------------------------ Putrid Vomit

    record Pool(Vec3 at, int[] left) {
    }

    static final java.util.Map<java.util.UUID, List<Pool>> POOLS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        POOLS.clear();
    }

    /** Use the hammer at stage 3: a wide cone of bile (a burst of Black), and pools on the floor where it lands. */
    public static boolean vomit(ServerPlayer p) {
        if (!resonating(p) || stage(p) < 3) return false;
        ServerLevel level = p.serverLevel();
        Vec3 look = p.getLookAngle(), flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 eye = p.getEyePosition();
        int n = 0;
        for (LivingEntity e : foes(p, VOMIT_R + 1)) {
            Vec3 d = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            double len = d.length();
            if (len > VOMIT_R || len < 0.1 || d.normalize().dot(look) < 0.75 || !p.hasLineOfSight(e)) continue;
            e.invulnerableTime = 0;
            e.hurt(SmileWeapon.black(level, p), VOMIT);
            e.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
            n++;
        }
        // the stream: bile arcing out in a fan
        var bile = new DustParticleOptions(new Vector3f(0.55f, 0.78f, 0.12f), 2.0f);
        var dark = new DustParticleOptions(new Vector3f(0.3f, 0.45f, 0.06f), 1.6f);
        Vec3 mouth = eye.add(look.scale(0.8)).add(0, -0.4, 0);
        for (int k = 0; k < 140; k++) {
            double t = level.random.nextDouble() * VOMIT_R, spread = (level.random.nextDouble() - 0.5) * 1.4 * (t / VOMIT_R + 0.15);
            Vec3 side = new Vec3(-flat.z, 0, flat.x);
            Vec3 q = mouth.add(look.scale(t)).add(side.scale(spread * t)).add(0, -t * t * 0.03, 0);
            level.sendParticles(k % 3 == 0 ? dark : bile, q.x, q.y, q.z, 1, 0.08, 0.08, 0.08, 0);
        }
        level.sendParticles(ParticleTypes.SNEEZE, mouth.x, mouth.y, mouth.z, 20, 0.2, 0.2, 0.2, 0.2);
        level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.SMILE_VOMIT.get(), SoundSource.PLAYERS, 2.0f, 1.0f);
        // the pools where it lands
        List<Pool> pools = POOLS.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        for (double d : new double[]{3.0, 5.5, 8.0}) {
            Vec3 at = p.position().add(flat.scale(d));
            pools.add(new Pool(new Vec3(at.x, Math.floor(p.getY()) + 0.05, at.z), new int[]{120}));
        }
        last = "vomit hit " + n;
        return true;
    }

    /** Its bile pools: they eat at whatever stands in them (not its wearer) for 6 s. */
    static void tickPools(ServerPlayer p) {
        List<Pool> pools = POOLS.get(p.getUUID());
        if (pools == null || pools.isEmpty()) return;
        ServerLevel level = p.serverLevel();
        var bile = new DustParticleOptions(new Vector3f(0.5f, 0.72f, 0.1f), 1.5f);
        for (Pool pool : new ArrayList<>(pools)) {
            int left = --pool.left()[0];
            if (left <= 0) {
                pools.remove(pool);
                continue;
            }
            Vec3 c = pool.at();
            if (left % 4 == 0) level.sendParticles(bile, c.x, c.y + 0.1, c.z, 6, 1.0, 0.02, 1.0, 0);
            if (left % 20 == 0) level.sendParticles(ParticleTypes.BUBBLE_POP, c.x, c.y + 0.2, c.z, 4, 0.9, 0.05, 0.9, 0);
            if (left % 10 != 0) continue;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(2.5, 2, 2.5), x -> x != p && x.isAlive()
                    && !(x instanceof Player) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand) && !(x instanceof TamableAnimal t && p.getUUID().equals(t.getOwnerUUID())))) {
                if (Math.abs(e.getY() - c.y) > 1.5 || Math.hypot(e.getX() - c.x, e.getZ() - c.z) > 2.0) continue;
                e.invulnerableTime = 0;
                e.hurt(SmileWeapon.black(level, p), POOL);
                e.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0));
            }
        }
    }
}
