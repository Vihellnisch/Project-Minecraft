package com.slop.projectminecraft.abno.dreaming;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What Ecstasy's suit, gift and resonance do.
 * <ul>
 * <li>The suit, by LobCorp's numbers (Red, White and Black x0.8, Pale x1.5): each piece takes 10% off Red (what armour stops),
 * White (magic) and Black (wither) damage and adds 25% to Pale (what goes straight through).</li>
 * <li>Seeing the Ocean (suit and trousers both): a blow that would leave you under 30% health makes the suit dream, once every
 * 2 minutes: 5 s of half damage (that blow too), your bubbles bending toward what's ahead, a soft rainbow over your eyes; then
 * a crash (3 s slowed).</li>
 * <li>The gift (LobCorp: +6 mental): no Nausea, saturation slowly coming back.</li>
 * <li>Resonance (Ecstasy in hand, suit, trousers and gift): 5% of bubbles curse what they hit with a bad effect and bless you
 * with a good one; the ability key dashes you 5 blocks where you look, hitting everyone in the way, leaving a puddle.</li>
 * </ul>
 */
public final class DreamingGear {
    private DreamingGear() {
    }

    public static final int SEA_TICKS = 120, PUDDLE_TICKS = 160;
    public static final int OCEAN_TICKS = 100, OCEAN_COOLDOWN = 2400, DASH_COOLDOWN = 100, DASH_TICKS = 4;
    public static final float DASH_DAMAGE = 8f, DASH_LENGTH = 5f;

    static int pieces(LivingEntity e) {
        return (e.getItemBySlot(EquipmentSlot.CHEST).is(DreamingItems.COAT.get()) ? 1 : 0)
                + (e.getItemBySlot(EquipmentSlot.LEGS).is(DreamingItems.TROUSERS.get()) ? 1 : 0);
    }

    public static boolean suit(LivingEntity e) {
        return pieces(e) == 2;
    }

    /** E.G.O resonance: Ecstasy in hand, the suit and the trousers on, the gift worn. */
    public static boolean resonating(Player p) {
        return suit(p) && p.getMainHandItem().getItem() instanceof EcstasyWeapon && com.slop.projectminecraft.abno.GiftSlots.has(p, DreamingItems.GIFT.get());
    }

    static final Map<UUID, Long> OCEAN_READY = new HashMap<>(), DASH_READY = new HashMap<>();

    /** The server stopped (ServerReset): nothing of its world carries over. */
    public static void clearStatics() {
        OCEAN_READY.clear();
        DASH_READY.clear();
        DASHES.clear();
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        int n = pieces(v);
        if (n == 0) return;
        DamageSource src = e.getSource();
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypes.STARVE) || src.is(DamageTypes.DROWN)) return;
        boolean white = src.is(DamageTypes.MAGIC) || src.is(DamageTypes.INDIRECT_MAGIC);
        boolean black = src.is(DamageTypes.WITHER) || src.is(DamageTypes.WITHER_SKULL);
        boolean pale = !white && !black && src.is(DamageTypeTags.BYPASSES_ARMOR);
        float k = pale ? 1f + 0.25f * n : 1f - 0.10f * n;
        e.setAmount(e.getAmount() * k);
    }

    /** Seeing the Ocean, on the damage that will really be taken (after armour). */
    public static void onDamage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !suit(p) || e.getNewDamage() <= 0) return;
        if (e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (p.hasEffect(DreamingBlocks.OCEAN)) {
            e.setNewDamage(e.getNewDamage() * 0.5f);
            return;
        }
        long now = p.serverLevel().getGameTime();
        if (p.getHealth() - e.getNewDamage() < p.getMaxHealth() * 0.3f && now >= OCEAN_READY.getOrDefault(p.getUUID(), 0L)) {
            OCEAN_READY.put(p.getUUID(), now + OCEAN_COOLDOWN);
            p.addEffect(new MobEffectInstance(DreamingBlocks.OCEAN, OCEAN_TICKS, 0, false, true, true));
            e.setNewDamage(e.getNewDamage() * 0.5f);
            p.displayClientMessage(Component.literal("You see the ocean...").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC), true);
            p.serverLevel().playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ECSTASY_OCEAN.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
            p.serverLevel().sendParticles(ParticleTypes.BUBBLE_POP, p.getX(), p.getY() + 1, p.getZ(), 30, 0.5, 0.8, 0.5, 0.05);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.serverLevel();
        if (p.hasEffect(DreamingBlocks.DRUGGED)) {
            if (p.hasEffect(MobEffects.CONFUSION)) p.removeEffect(MobEffects.CONFUSION);
            if (p.hasEffect(MobEffects.DARKNESS)) p.removeEffect(MobEffects.DARKNESS);
        }
        if (com.slop.projectminecraft.abno.GiftSlots.has(p, DreamingItems.GIFT.get())) {
            if (p.hasEffect(MobEffects.CONFUSION)) p.removeEffect(MobEffects.CONFUSION);
            if (p.tickCount % 200 == 0) {
                var food = p.getFoodData();
                food.setSaturation(Math.min(food.getFoodLevel(), food.getSaturationLevel() + 1f));
            }
        }
        MobEffectInstance ocean = p.getEffect(DreamingBlocks.OCEAN);
        if (ocean != null) {
            if (p.tickCount % 4 == 0) level.sendParticles(ParticleTypes.BUBBLE, p.getX(), p.getY() + 1.2, p.getZ(), 2, 0.4, 0.6, 0.4, 0.02);
            if (ocean.getDuration() == 1) {
                // waking from it: the crash
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                level.playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ECSTASY_WAKE.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
                p.displayClientMessage(Component.literal("...and wake up.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
            }
        }
        // in resonance a few bubbles drift up round you
        if (p.tickCount % 10 == 0 && resonating(p)) {
            int rgb = Mth.hsvToRgb((p.tickCount / 80f) % 1f, 0.45f, 1f);
            level.sendParticles(new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), 0.9f),
                    p.getX(), p.getY() + 0.4 + p.getRandom().nextDouble() * 1.4, p.getZ(), 2, 0.45, 0.2, 0.45, 0);
            level.sendParticles(ParticleTypes.BUBBLE_POP, p.getX(), p.getY() + 1, p.getZ(), 1, 0.5, 0.5, 0.5, 0.01);
        }
        Dash d = DASHES.get(p.getUUID());
        if (d != null && dashStep(level, p, d)) DASHES.remove(p.getUUID());
    }

    // ------------------------------------------------------------------ the resonance

    static final List<Holder<MobEffect>> CURSES = List.of(MobEffects.POISON, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS, MobEffects.WITHER,
            MobEffects.BLINDNESS, MobEffects.GLOWING, MobEffects.LEVITATION);
    static final List<Holder<MobEffect>> BLESSINGS = List.of(MobEffects.REGENERATION, MobEffects.MOVEMENT_SPEED, MobEffects.DAMAGE_BOOST, MobEffects.ABSORPTION,
            MobEffects.DAMAGE_RESISTANCE, MobEffects.FIRE_RESISTANCE, MobEffects.JUMP);

    /** A blessed bubble struck: a random bad effect on what it hit, a random good one on the shooter. */
    static void bless(ServerLevel level, LivingEntity owner, LivingEntity hit) {
        var r = level.random;
        Holder<MobEffect> curse = CURSES.get(r.nextInt(CURSES.size()));
        hit.addEffect(new MobEffectInstance(curse, curse == MobEffects.LEVITATION ? 30 : curse == MobEffects.WITHER ? 60 : 100, 0), owner);
        Holder<MobEffect> gift = BLESSINGS.get(r.nextInt(BLESSINGS.size()));
        owner.addEffect(new MobEffectInstance(gift, gift == MobEffects.ABSORPTION ? 400 : 160, 0));
        level.sendParticles(ParticleTypes.END_ROD, hit.getX(), hit.getY() + hit.getBbHeight() / 2, hit.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, owner.getX(), owner.getY() + 1, owner.getZ(), 8, 0.4, 0.5, 0.4, 0);
        level.playSound(null, owner.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ECSTASY_BLESS.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
    }

    /** The push each dash tick (blocks a tick: 4 of them make its 5 blocks), and the speed it leaves you with. */
    public static final double DASH_SPEED = DASH_LENGTH / DASH_TICKS, DASH_EXIT = 0.6;
    /** Ticks after the push the server keeps following you (the glide: its trail and its hits). */
    static final int DASH_GLIDE = 6;

    static final class Dash {
        final Vec3 dir;
        int left = DASH_TICKS + DASH_GLIDE;
        Vec3 last;
        final Set<Integer> struck = new HashSet<>();

        Dash(Vec3 dir, Vec3 from) {
            this.dir = dir;
            this.last = from;
        }
    }

    static final Map<UUID, Dash> DASHES = new HashMap<>();

    /** The ability key, in resonance: a short dash where you look. */
    public static void dash(ServerPlayer p) {
        if (!resonating(p) || !p.isAlive() || p.isSpectator() || DASHES.containsKey(p.getUUID())) return;
        long now = p.serverLevel().getGameTime();
        long ready = DASH_READY.getOrDefault(p.getUUID(), 0L);
        if (now < ready) {
            p.displayClientMessage(Component.literal(String.format("Dash: %.1f s", (ready - now) / 20f)).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        DASH_READY.put(p.getUUID(), now + DASH_COOLDOWN);
        // flat, where you look (straight up or down: where you face)
        Vec3 look = p.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0, look.z);
        if (dir.lengthSqr() < 1e-4) dir = Vec3.directionFromRotation(0, p.getYRot());
        dir = dir.normalize();
        DASHES.put(p.getUUID(), new Dash(dir, p.position()));
        // your own client pushes you (it moves you: no lag, nothing fighting your walking)
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.slop.projectminecraft.network.FxPayload(
                com.slop.projectminecraft.network.FxPayload.DASH, 0, 0, 0, dir.x, 0, dir.z, DASH_TICKS));
        p.serverLevel().playSound(null, p.blockPosition(), com.slop.projectminecraft.registry.ModSounds.ECSTASY_DASH.get(), SoundSource.PLAYERS, 1.3f, 1.0f);
    }

    /**
     * One tick of a dash, following where you actually go (your client pushes you, DashClient): everyone you pass takes a
     * blow, once; Rainbow Sea on every block you cross; a rainbow wake. True when it's done (the push and the glide after).
     */
    static boolean dashStep(ServerLevel level, ServerPlayer p, Dash d) {
        Vec3 from = d.last, to = p.position();
        if (!p.isAlive() || p.isSpectator() || from.distanceToSqr(to) > 36) return true;
        p.fallDistance = 0;
        if (from.distanceToSqr(to) > 1e-4) {
            AABB swept = p.getBoundingBox().move(from.subtract(to)).minmax(p.getBoundingBox()).inflate(0.6);
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, swept, v -> v != p && v.isAlive() && !v.isSpectator()
                    && !(v instanceof net.minecraft.world.entity.decoration.ArmorStand) && !(v instanceof net.minecraft.world.entity.OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())))) {
                if (!d.struck.add(v.getId())) continue;
                v.hurt(level.damageSources().playerAttack(p), DASH_DAMAGE);
                v.knockback(0.5, -d.dir.x, -d.dir.z);
                level.sendParticles(ParticleTypes.BUBBLE_POP, v.getX(), v.getY() + v.getBbHeight() / 2, v.getZ(), 12, 0.3, 0.3, 0.3, 0.08);
            }
            int n = Math.max(1, (int) Math.ceil(from.distanceTo(to) * 2));
            BlockPos lastB = null;
            for (int i = 0; i <= n; i++) {
                Vec3 q = from.lerp(to, i / (double) n);
                BlockPos b2 = BlockPos.containing(q);
                if (!b2.equals(lastB)) pools(level, q, 0, PUDDLE_TICKS);
                lastB = b2;
                if (i % 2 == 0) {
                    int rgb = Mth.hsvToRgb((float) ((level.getGameTime() / 10.0 + i / 8.0) % 1.0), 0.5f, 1f);
                    level.sendParticles(new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), 1.6f),
                            q.x, q.y + 0.9, q.z, 2, 0.25, 0.4, 0.25, 0);
                }
            }
        }
        d.last = to;
        return --d.left <= 0;
    }

    // ------------------------------------------------------------------ Rainbow Sea

    /**
     * Pours Rainbow Sea round {@code at}: a (2r+1)-square, each cell on the first floor within a few blocks down (only into
     * air or plants, never over his breach pools); it dries up after {@code ticks}.
     */
    public static void pools(ServerLevel level, Vec3 at, int r, int ticks) {
        BlockPos c = BlockPos.containing(at);
        BlockState sea = DreamingBlocks.RAINBOW_SEA.get().defaultBlockState();
        boolean any = false;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                for (int dy = 1; dy >= -4; dy--) {
                    BlockPos q = c.offset(dx, dy, dz);
                    if (!level.isLoaded(q)) break;
                    BlockState here = level.getBlockState(q);
                    if (here.is(DreamingBlocks.RAINBOW_SEA.get())) {
                        level.scheduleTick(q, sea.getBlock(), ticks);
                        break;
                    }
                    if (!(here.isAir() || here.canBeReplaced() && here.getFluidState().isEmpty() && !here.is(DreamingBlocks.DREAM_POOL.get()))) continue;
                    if (!level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP)) continue;
                    level.setBlock(q, sea, 3);
                    level.scheduleTick(q, sea.getBlock(), ticks);
                    any = true;
                    break;
                }
        if (any) level.playSound(null, c, com.slop.projectminecraft.registry.ModSounds.DREAM_POOL.get(), SoundSource.PLAYERS, 0.9f, 1.0f);
    }
}
